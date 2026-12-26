package com.motoveyn.app.viewmodel

import java.time.LocalDate
import android.Manifest
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import androidx.core.net.toUri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.motoveyn.app.BuildConfig
import com.motoveyn.app.ble.BleLinkState
import com.motoveyn.app.ble.MotoveynBleManager
import com.motoveyn.app.data.MotoveynRepository
import com.motoveyn.app.data.MotoveynBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.motoveyn.app.media.RealMediaController
import com.motoveyn.app.model.ActiveCallState
import com.motoveyn.app.model.AppSettingsState
import com.motoveyn.app.model.CallSource
import com.motoveyn.app.model.ClusterMode
import com.motoveyn.app.model.CurrencyOption
import com.motoveyn.app.model.DiscoveredBike
import com.motoveyn.app.model.FuelEntry
import com.motoveyn.app.model.NS200_FUEL_BAR_COUNT
import com.motoveyn.app.model.applyFuelBarBaseline
import com.motoveyn.app.model.applyFuelLitersBaseline
import com.motoveyn.app.model.applyRefuelToSettings
import com.motoveyn.app.model.estimateFuelGauge
import com.motoveyn.app.model.recordLabel
import com.motoveyn.app.model.recordTimestamp
import com.motoveyn.app.model.FuelSortMode
import com.motoveyn.app.model.Maneuver
import com.motoveyn.app.model.MediaState
import com.motoveyn.app.model.NavProvider
import com.motoveyn.app.model.NavigationShortcut
import com.motoveyn.app.model.NavigationState
import com.motoveyn.app.model.PacketLogEntry
import com.motoveyn.app.model.ParkingPin
import com.motoveyn.app.model.RecentDestination
import com.motoveyn.app.model.RepairTask
import com.motoveyn.app.model.RideTrip
import com.motoveyn.app.model.ServiceRecord
import com.motoveyn.app.model.ServiceType
import com.motoveyn.app.model.TyrePressureState
import com.motoveyn.app.model.VaultDocument
import com.motoveyn.app.service.MotoveynNotificationListener
import com.motoveyn.app.service.ReminderNotifier
import com.motoveyn.app.tracking.LiveRideStatus
import com.motoveyn.app.tracking.RideAndParkingManager
import com.motoveyn.app.widget.MotoveynWidgetProvider
import com.motoveyn.app.model.afterServiceChange
import com.motoveyn.app.model.formatSosLocationMessage
import com.motoveyn.app.model.recalculateFuelMileage
import com.motoveyn.app.model.recalculateMaintenance
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class HardwareReadiness(
    val bluetoothOn: Boolean = false,
    val locationOn: Boolean = false,
    val locationPermissionGranted: Boolean = false,
    val notificationAccessGranted: Boolean = false,
    val phoneBatteryPct: Int = 100
)

@OptIn(ExperimentalCoroutinesApi::class)
class MotoveynViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = MotoveynRepository(application)
    val bleManager: MotoveynBleManager = MotoveynBleManager.getInstance(application)
    private val mediaController = RealMediaController(application)
    private val rideManager = RideAndParkingManager.getInstance(application)

    val bleLinkState: StateFlow<BleLinkState> = bleManager.linkState
    val connectedDeviceName: StateFlow<String> = bleManager.connectedDeviceName
    val connectedDeviceAddress: StateFlow<String> = bleManager.connectedDeviceAddress
    val negotiatedMtu: StateFlow<Int> = bleManager.negotiatedMtu
    val otcReady: StateFlow<Boolean> = bleManager.otcReady
    val isTbtActive: StateFlow<Boolean> = bleManager.isTbtActive
    val discoveredBikes: StateFlow<List<DiscoveredBike>> = bleManager.discoveredBikes
    val packetLogs: StateFlow<List<PacketLogEntry>> = bleManager.packetLogs
    val liveNav: StateFlow<NavigationState> = MotoveynNotificationListener.liveNav
    val liveCall: StateFlow<ActiveCallState> = MotoveynNotificationListener.liveCall
    val media: StateFlow<MediaState> = mediaController.mediaState
    val parkingPin: StateFlow<ParkingPin?> = rideManager.parkingPin
    val rideTrips: StateFlow<List<RideTrip>> = rideManager.rideTrips
    val liveRide: StateFlow<LiveRideStatus> = rideManager.liveRide

    private val _tyrePressure = MutableStateFlow(repo.loadTyrePressure())
    val tyrePressure: StateFlow<TyrePressureState> = _tyrePressure.asStateFlow()

    private val _hardware = MutableStateFlow(readHardwareReadiness())
    val hardware: StateFlow<HardwareReadiness> = _hardware.asStateFlow()

    private val _settings = MutableStateFlow(repo.loadSettings())
    val settings: StateFlow<AppSettingsState> = _settings.asStateFlow()

    private val _fuelSortMode = MutableStateFlow(FuelSortMode.NEWEST)
    val fuelSortMode: StateFlow<FuelSortMode> = _fuelSortMode.asStateFlow()

    private val _fuelEntries = MutableStateFlow(repo.loadFuelEntries())
    val fuelEntries: StateFlow<List<FuelEntry>> = _fuelEntries.asStateFlow()

    private val _serviceRecords = MutableStateFlow(repo.loadServiceRecords())
    val serviceRecords: StateFlow<List<ServiceRecord>> = _serviceRecords.asStateFlow()

    private val _repairTasks = MutableStateFlow(repo.loadRepairTasks())
    val repairTasks: StateFlow<List<RepairTask>> = _repairTasks.asStateFlow()

    private val _vaultDocs = MutableStateFlow(repo.loadVaultDocs())
    val vaultDocs: StateFlow<List<VaultDocument>> = _vaultDocs.asStateFlow()

    private val _recentDestinations = MutableStateFlow(repo.loadRecentDestinations())
    val recentDestinations: StateFlow<List<RecentDestination>> = _recentDestinations.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingSharedDestination = MutableStateFlow<String?>(null)
    val pendingSharedDestination: StateFlow<String?> = _pendingSharedDestination.asStateFlow()

    private val _foregroundActive = MutableStateFlow(true)
    private val prefsReloadChannel = Channel<Unit>(Channel.CONFLATED)

    // Strong reference required because Android holds SharedPreferences listeners weakly.
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        prefsReloadChannel.trySend(Unit)
    }

    init {
        repo.registerPrefsListener(prefsListener)
        // Wire handlebar M-button media controls when no call is active
        bleManager.onHandlebarShortPressNoCall = { togglePlayPause() }
        bleManager.onHandlebarLongPressNoCall = { skipNextTrack() }
        bleManager.autoConnectEnabled = _settings.value.autoConnectOnIgnition

        rideManager.onTripCompleted = { trip ->
            _settings.value = repo.loadSettings()
            MotoveynWidgetProvider.requestRefresh(getApplication())
            postBanner("Ride logged: ${"%.1f".format(trip.distanceKm)} km (${trip.durationMin} min)")
        }

        // Check local maintenance, tyre, and document expiry reminders on launch
        ReminderNotifier.checkAndNotify(getApplication(), _settings.value, _vaultDocs.value, _tyrePressure.value)
        MotoveynWidgetProvider.requestRefresh(getApplication())

        // Coalesce multi-key SharedPreferences writes into a single settings reload.
        viewModelScope.launch {
            prefsReloadChannel.consumeAsFlow().collect {
                val latest = withContext(Dispatchers.IO) { repo.loadSettings() }
                if (latest != _settings.value) _settings.value = latest
            }
        }
        // Poll real Android MediaSession + Hardware state off the main thread while foregrounded.
        viewModelScope.launch {
            _foregroundActive.collectLatest { active ->
                if (!active) return@collectLatest
                while (isActive) {
                    refreshLiveDeviceStateAsync()
                    delay(2000L)
                }
            }
        }
        // Surface real BLE connect/ready/disconnect/failure confirmations as floating banners
        viewModelScope.launch {
            bleManager.uiEvent.collect { evt ->
                if (evt != null) {
                    postBanner(evt.message)
                }
            }
        }
    }

    override fun onCleared() {
        repo.unregisterPrefsListener(prefsListener)
        super.onCleared()
    }

    fun hasFineLocationPermission(): Boolean =
        getApplication<Application>().checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasAnyLocationPermission(): Boolean {
        val ctx = getApplication<Application>()
        return ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    fun setPendingSharedDestination(query: String) {
        val cleaned = query.trim()
        if (cleaned.isNotEmpty()) _pendingSharedDestination.value = cleaned
    }

    fun clearPendingSharedDestination() {
        _pendingSharedDestination.value = null
    }

    fun setForegroundActive(active: Boolean) {
        _foregroundActive.value = active
    }

    fun refreshLiveDeviceState() {
        viewModelScope.launch { refreshLiveDeviceStateAsync() }
    }

    private suspend fun refreshLiveDeviceStateAsync() {
        val hw = withContext(Dispatchers.Default) {
            mediaController.refresh()
            readHardwareReadiness()
        }
        _hardware.value = hw
    }

    private fun readHardwareReadiness(): HardwareReadiness {
        val ctx = getApplication<Application>()
        val locMgr = ctx.getSystemService(LocationManager::class.java)
        val gpsOn = runCatching {
            locMgr?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                locMgr?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
        }.getOrDefault(false)
        val notifPkgs = NotificationManagerCompat.getEnabledListenerPackages(ctx)
        val notifOk = notifPkgs.contains(ctx.packageName)
        return HardwareReadiness(
            bluetoothOn = bleManager.isBluetoothEnabled,
            locationOn = gpsOn,
            locationPermissionGranted = hasFineLocationPermission(),
            notificationAccessGranted = notifOk,
            phoneBatteryPct = bleManager.readPhoneBatteryPct()
        )
    }

    // --- System Settings Deep Links ---
    fun openNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { getApplication<Application>().startActivity(intent) }
    }

    fun openBluetoothSettings() {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { getApplication<Application>().startActivity(intent) }
    }

    fun openLocationSettings() {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { getApplication<Application>().startActivity(intent) }
    }

    // --- Persisted Settings & Currency ---
    private fun updateSettings(transform: (AppSettingsState) -> AppSettingsState) {
        val next = transform(_settings.value)
        _settings.value = next
        repo.saveSettings(next)
        MotoveynWidgetProvider.requestRefresh(getApplication())
    }

    fun skipBikeSetup() = updateSettings { it.copy(bikeSetupComplete = true) }

    fun saveBikeSetup(
        purchaseDate: String,
        currentKm: Int,
        previousKm: Int?,
        previousType: ServiceType,
        previousDate: String
    ) {
        if (previousKm != null) {
            addServiceRecord(previousType, previousDate.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }, previousKm, 0.0, "")
        }
        updateSettings {
            recalculateMaintenance(
                it.copy(purchaseDate = purchaseDate, odometerKm = currentKm, bikeSetupComplete = true),
                _serviceRecords.value
            )
        }
        postBanner("Bike details saved")
    }

    fun setCurrency(currency: CurrencyOption) = updateSettings { it.copy(currency = currency) }
    fun setClusterMode(mode: ClusterMode) = updateSettings { it.copy(clusterMode = mode) }
    fun setNavProvider(provider: NavProvider) = updateSettings { it.copy(navProvider = provider) }
    fun toggleOledDarkMode() = updateSettings { it.copy(oledDarkMode = !it.oledDarkMode) }
    fun toggleDynamicMaterialYou() = updateSettings { it.copy(dynamicMaterialYou = !it.dynamicMaterialYou) }
    fun toggleWhatsappCalls() = updateSettings { it.copy(whatsappCallsEnabled = !it.whatsappCallsEnabled) }
    fun toggleCellularCalls() = updateSettings { it.copy(cellularCallerIdEnabled = !it.cellularCallerIdEnabled) }
    fun toggleAutoConnect() {
        updateSettings { it.copy(autoConnectOnIgnition = !it.autoConnectOnIgnition) }
        bleManager.autoConnectEnabled = _settings.value.autoConnectOnIgnition
    }
    fun toggleProximityBlink() = updateSettings { it.copy(proximityBlinkUnder100m = !it.proximityBlinkUnder100m) }
    fun toggleSmsAlerts() = updateSettings { it.copy(smsAlertsEnabled = !it.smsAlertsEnabled) }
    fun toggleWhatsappAlerts() = updateSettings { it.copy(whatsappAlertsEnabled = !it.whatsappAlertsEnabled) }
    fun toggleTelegramAlerts() = updateSettings { it.copy(telegramAlertsEnabled = !it.telegramAlertsEnabled) }
    fun toggleQuietRideMode() = updateSettings { it.copy(quietRideMode = !it.quietRideMode) }
    fun deleteRide(id: String) {
        rideManager.deleteRide(id)
        postBanner("Ride removed from history")
    }

    fun toggleAutoRideLogging() {
        updateSettings { it.copy(autoRideLoggingEnabled = !it.autoRideLoggingEnabled) }
        if (!_settings.value.autoRideLoggingEnabled) rideManager.finishRideIfRecording()
        bleManager.refreshRideService()
    }
    fun toggleAutoParkingPin() = updateSettings { it.copy(autoParkingPinEnabled = !it.autoParkingPinEnabled) }

    // --- Auto Parking Pin & Tyre Pressure ---
    fun pinBikeNow() {
        val pin = rideManager.captureParkingPin("Pinned manually")
        if (pin != null) {
            MotoveynWidgetProvider.requestRefresh(getApplication())
            postBanner("Parking spot saved!")
        } else {
            postBanner("Enable GPS/Location to save parking pin")
        }
    }

    fun openWalkBackToBike() {
        if (!rideManager.openWalkBackToBike()) {
            postBanner("No parking pin saved yet")
        }
    }

    fun clearParkingPin() {
        rideManager.clearParkingPin()
        MotoveynWidgetProvider.requestRefresh(getApplication())
        postBanner("Parking pin cleared")
    }

    fun updateTyrePressure(frontPsi: Double, rearPsi: Double) {
        val next = TyrePressureState(
            frontPsi = frontPsi.coerceIn(15.0, 50.0),
            rearPsi = rearPsi.coerceIn(15.0, 55.0),
            lastCheckedMs = System.currentTimeMillis()
        )
        _tyrePressure.value = next
        repo.saveTyrePressure(next)
        postBanner("Tyre pressure logged (${next.frontPsi.toInt()}F / ${next.rearPsi.toInt()}R PSI)")
    }

    fun updateOdometer(odoKm: Int) {
        if (odoKm >= 0) {
            updateSettings { s -> recalculateMaintenance(s.copy(odometerKm = odoKm), _serviceRecords.value) }
        }
    }

    fun resetMaintenanceCounter(type: String) {
        val currentOdo = _settings.value.odometerKm
        updateSettings { s ->
            val updated = when (type) {
                "chain" -> s.copy(lastChainLubeOdoKm = currentOdo, chainLubeKmSince = 0)
                "oil" -> s.copy(lastEngineOilOdoKm = currentOdo, engineOilKmSince = 0)
                "air" -> s.copy(lastAirFilterOdoKm = currentOdo, airFilterKmSince = 0)
                else -> s
            }
            recalculateMaintenance(updated, _serviceRecords.value)
        }
        postBanner("Maintenance interval reset")
    }

    fun saveServiceBaseline(km: Int, full: Boolean) {
        if (km !in 0.._settings.value.odometerKm) return
        updateSettings { it.copy(serviceBaselineKm = km, baselineWasFull = full, manualBaseline = true) }
        postBanner("Service baseline updated")
    }

    fun useServiceHistory() {
        updateSettings { it.copy(serviceBaselineKm = -1, manualBaseline = false) }
        postBanner("Using service history")
    }

    private fun changeService(removed: ServiceRecord?, added: ServiceRecord?) {
        val records = (listOfNotNull(added) + _serviceRecords.value.filterNot { it.id == removed?.id })
            .sortedByDescending { it.odometerKm }
        val settings = _settings.value.afterServiceChange(records, removed, added)
        repo.saveServiceRecords(records, settings)
        _serviceRecords.value = records
        _settings.value = settings
        MotoveynWidgetProvider.requestRefresh(getApplication())
    }

    fun addServiceRecord(
        type: ServiceType,
        serviceDate: LocalDate?,
        odometerKm: Int,
        cost: Double,
        notes: String,
        editingId: String? = null
    ) {
        if (odometerKm < 0 || cost < 0 || !cost.isFinite()) return
        val previous = editingId?.let { id -> _serviceRecords.value.firstOrNull { it.id == id } ?: return }
        val record = ServiceRecord.logged(type, serviceDate, odometerKm, cost, notes)
        changeService(previous, if (previous == null) record else record.copy(id = previous.id))
        postBanner(if (previous == null) "${type.label} logged at ${"%,d".format(odometerKm)} km" else "Service updated")
    }

    fun deleteServiceRecord(id: String) {
        val removed = _serviceRecords.value.firstOrNull { it.id == id } ?: return
        changeService(removed, null)
        postBanner("Service record removed")
    }

    // --- Real Persisted Fuel Logs ---
    fun setFuelSortMode(mode: FuelSortMode) {
        _fuelSortMode.value = mode
    }

    fun sortedFuelEntries(): List<FuelEntry> {
        val list = _fuelEntries.value
        return when (_fuelSortMode.value) {
            FuelSortMode.NEWEST -> list.sortedByDescending { it.timestampMs }
            FuelSortMode.OLDEST -> list.sortedBy { it.timestampMs }
            FuelSortMode.ODOMETER -> list.sortedByDescending { it.odometerKm }
            FuelSortMode.EXPENSE -> list.sortedByDescending { it.expense }
            FuelSortMode.EFFICIENCY -> list.sortedByDescending { it.mileageKmPerL }
        }
    }

    fun setFuelBarBaseline(bars: Int) {
        val clamped = bars.coerceIn(0, NS200_FUEL_BAR_COUNT)
        updateSettings { applyFuelBarBaseline(it, clamped, syncedByRefuel = false) }
        postBanner("Fuel gauge set to $clamped/$NS200_FUEL_BAR_COUNT bars")
    }

    fun setFuelLitersBaseline(liters: Double) {
        if (!liters.isFinite()) return
        val tank = _settings.value.tankLiters.coerceAtLeast(1.0)
        val clamped = liters.coerceIn(0.0, tank)
        updateSettings { applyFuelLitersBaseline(it, clamped, syncedByRefuel = false) }
        postBanner("Fuel gauge set to ${"%.1f".format(clamped)} L")
    }

    fun stepFuelBars(delta: Int) {
        val current = estimateFuelGauge(_settings.value, _fuelEntries.value)
        val baseBars = if (current.hasBaseline) current.bars else 0
        val nextBars = (baseBars + delta).coerceIn(0, NS200_FUEL_BAR_COUNT)
        if (current.hasBaseline && nextBars == current.bars) return
        updateSettings { applyFuelBarBaseline(it, nextBars, syncedByRefuel = false) }
    }

    fun markFullTankNow() {
        updateSettings { applyFuelBarBaseline(it, NS200_FUEL_BAR_COUNT, syncedByRefuel = true) }
        postBanner("Fuel gauge synced to full ($NS200_FUEL_BAR_COUNT/$NS200_FUEL_BAR_COUNT bars)")
    }

    fun addFuelEntry(
        refuelDate: LocalDate,
        liters: Double,
        expense: Double,
        odometerKm: Int,
        isFullTank: Boolean = true
    ): Boolean {
        if (!liters.isFinite() || liters <= 0.0 || !expense.isFinite() || expense < 0.0 || odometerKm <= 0) {
            postBanner("Enter valid litres, expense and odometer reading")
            return false
        }
        val previousEntries = _fuelEntries.value
        val previousOdo = _settings.value.odometerKm
        val entry = FuelEntry(
            id = UUID.randomUUID().toString(),
            dateLabel = refuelDate.recordLabel(),
            timestampMs = refuelDate.recordTimestamp(),
            liters = liters,
            expense = expense,
            odometerKm = odometerKm,
            mileageKmPerL = 0.0,
            isFullTank = isFullTank
        )
        val updated = recalculateFuelMileage(listOf(entry) + previousEntries)
        _fuelEntries.value = updated
        repo.saveFuelEntries(updated)

        updateSettings { s ->
            val withGauge = applyRefuelToSettings(s, previousEntries, liters, odometerKm, isFullTank)
            val nextOdo = maxOf(withGauge.odometerKm, odometerKm)
            recalculateMaintenance(withGauge.copy(odometerKm = nextOdo), _serviceRecords.value)
        }
        val savedMpg = updated.firstOrNull { it.id == entry.id }?.mileageKmPerL ?: 0.0
        val synced = odometerKm >= previousOdo
        val gaugeText = when {
            !synced -> ""
            isFullTank -> " · Gauge $NS200_FUEL_BAR_COUNT/$NS200_FUEL_BAR_COUNT"
            else -> " · Gauge updated"
        }
        postBanner(
            (if (savedMpg > 0) "Saved (${"%.1f".format(savedMpg)} km/L)" else "Baseline refuel saved") + gaugeText
        )
        return true
    }

    // --- Real Persisted Repair Checklist ---
    fun toggleRepairTask(id: String) {
        val updated = _repairTasks.value.map { if (it.id == id) it.copy(isDone = !it.isDone) else it }
        _repairTasks.value = updated
        repo.saveRepairTasks(updated)
    }

    fun addRepairTask(title: String, subtitle: String) {
        if (title.isBlank()) return
        val updated = listOf(RepairTask(UUID.randomUUID().toString(), title.trim(), subtitle.ifBlank { "NS200 task" }, false)) + _repairTasks.value
        _repairTasks.value = updated
        repo.saveRepairTasks(updated)
    }

    fun removeRepairTask(id: String) {
        val updated = _repairTasks.value.filterNot { it.id == id }
        _repairTasks.value = updated
        repo.saveRepairTasks(updated)
    }

    // --- Real Document Vault (SAF OpenDocument URI Persistence + Viewer + Expiry) ---
    fun addVaultDocument(title: String, subtitle: String, uri: Uri, expiryEpochMs: Long = 0L) {
        val ctx = getApplication<Application>()
        try {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            postBanner("Cannot keep access to this file. Choose another copy.")
            return
        }
        val doc = VaultDocument(UUID.randomUUID().toString(), title.trim(), subtitle, uri.toString(), expiryEpochMs)
        val updated = _vaultDocs.value + doc
        _vaultDocs.value = updated
        repo.saveVaultDocs(updated)
        ReminderNotifier.checkAndNotify(ctx, _settings.value, updated, _tyrePressure.value)
        postBanner("Stored '$title' in Document Vault")
    }

    fun editVaultDocument(docId: String, title: String, replacement: Uri?, expiryEpochMs: Long? = null) {
        if (title.isBlank()) return
        val existing = _vaultDocs.value.firstOrNull { it.id == docId } ?: return
        if (replacement != null) {
            try {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    replacement, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                return postBanner("Cannot keep access to this file. Choose another copy.")
            }
        }
        val updated = _vaultDocs.value.map {
            if (it.id == docId) {
                it.renamed(title).copy(
                    uriString = replacement?.toString() ?: it.uriString,
                    expiryEpochMs = expiryEpochMs ?: it.expiryEpochMs
                )
            } else it
        }
        _vaultDocs.value = updated
        repo.saveVaultDocs(updated)
        if (replacement != null && existing.uriString != null && existing.uriString != replacement.toString()) {
            cleanupUnusedVaultUri(existing.uriString, updated)
        }
        if (expiryEpochMs != null) {
            ReminderNotifier.checkAndNotify(getApplication(), _settings.value, updated, _tyrePressure.value)
        }
    }

    private fun cleanupUnusedVaultUri(uriString: String, remaining: List<VaultDocument>) {
        if (remaining.any { it.uriString == uriString }) return
        val ctx = getApplication<Application>()
        val uri = uriString.toUri()
        val ownAuthority = "${ctx.packageName}.fileprovider"
        if (uri.scheme == "content" && uri.authority == ownAuthority) {
            val rawPath = uri.path.orEmpty()
            val prefix = "/app_files/"
            if (rawPath.startsWith(prefix)) {
                runCatching {
                    val vaultRoot = File(ctx.filesDir, "vault").canonicalFile
                    val target = File(ctx.filesDir, rawPath.removePrefix(prefix)).canonicalFile
                    if (target.path.startsWith(vaultRoot.path + File.separator)) {
                        target.delete()
                        val parent = target.parentFile
                        if (parent != null && parent != vaultRoot && parent.list().isNullOrEmpty()) {
                            parent.delete()
                        }
                    }
                }
            }
        } else if (uri.scheme == "content") {
            runCatching {
                ctx.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun setDocumentExpiry(docId: String, expiryEpochMs: Long) {
        val updated = _vaultDocs.value.map { if (it.id == docId) it.copy(expiryEpochMs = expiryEpochMs) else it }
        _vaultDocs.value = updated
        repo.saveVaultDocs(updated)
        ReminderNotifier.checkAndNotify(getApplication(), _settings.value, updated, _tyrePressure.value)
        postBanner("Expiry reminder updated")
    }

    fun openVaultDocument(doc: VaultDocument) {
        val rawUri = doc.uriString ?: run {
            postBanner("No file linked to ${doc.title}")
            return
        }
        val uri = rawUri.toUri()
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, getApplication<Application>().contentResolver.getType(uri) ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            getApplication<Application>().startActivity(intent)
        }.onFailure {
            postBanner("No app installed to open ${doc.title}")
        }
    }

    fun removeVaultDocument(id: String) {
        val target = _vaultDocs.value.firstOrNull { it.id == id } ?: return
        val updated = _vaultDocs.value.filterNot { it.id == id }
        _vaultDocs.value = updated
        repo.saveVaultDocs(updated)
        target.uriString?.let { cleanupUnusedVaultUri(it, updated) }
        postBanner("Removed '${target.title}' from Document Vault")
    }

    private val _backupBusy = MutableStateFlow(false)
    val backupBusy = _backupBusy.asStateFlow()

    fun setPetrolPrice(price: Double) {
        if (price in 0.01..99999.99) updateSettings { it.copy(petrolPriceLkr = price) }
    }

    private fun backupTask(password: String, operation: suspend (Application) -> String) {
        if (password.length < 4) return postBanner("Enter a passphrase of at least 4 characters")
        if (!_backupBusy.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                postBanner(operation(getApplication()))
            } catch (missing: MotoveynBackup.MissingDocument) {
                postBanner("Backup stopped. Reattach ${missing.title} in the vault.")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                postBanner("Backup failed. Check the file, passphrase and free space.")
            } finally {
                _backupBusy.value = false
            }
        }
    }

    fun exportEncryptedBackup(password: String) = backupTask(password) { ctx ->
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val file = File(File(ctx.cacheDir, "logs"), "motoveyn_backup_$stamp.pnav")
        val saved = withContext(Dispatchers.IO) {
            file.parentFile?.mkdirs()
            try {
                file.outputStream().buffered().use { MotoveynBackup(ctx).export(it, password) }
            } catch (failure: Exception) {
                file.delete()
                throw failure
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) false else runCatching {
                val resolver = ctx.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.Downloads.RELATIVE_PATH, "Download/Motoveyn")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
                try {
                    checkNotNull(resolver.openOutputStream(uri)).use { out ->
                        file.inputStream().use { it.copyTo(out) }
                    }
                    check(resolver.update(uri, ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }, null, null) == 1)
                    true
                } catch (failure: Exception) {
                    resolver.delete(uri, null, null)
                    throw failure
                }
            }.getOrDefault(false)
        }
        val shared = runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(send, "Share encrypted backup").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }.isSuccess
        when {
            saved -> "Backup saved in Downloads/Motoveyn"
            shared -> "Choose where to save the backup"
            else -> "Could not save or share the backup"
        }
    }

    fun importEncryptedBackup(uri: Uri, password: String) = backupTask(password) { ctx ->
        if (liveRide.value.isRecording) return@backupTask "Finish your ride before restoring"
        val legacy = withContext(Dispatchers.IO) {
            checkNotNull(ctx.contentResolver.openInputStream(uri)).use {
                MotoveynBackup(ctx).restore(it, password) { !liveRide.value.isRecording }
            }
        }
        rideManager.reloadFromRepo()
        _settings.value = repo.loadSettings()
        _fuelEntries.value = repo.loadFuelEntries()
        _serviceRecords.value = repo.loadServiceRecords()
        _repairTasks.value = repo.loadRepairTasks()
        _vaultDocs.value = repo.loadVaultDocs()
        _recentDestinations.value = repo.loadRecentDestinations()
        _tyrePressure.value = repo.loadTyrePressure()
        bleManager.autoConnectEnabled = _settings.value.autoConnectOnIgnition
        MotoveynWidgetProvider.requestRefresh(ctx)
        if (legacy) "Restored older backup. Vault files may need relinking." else "Backup restored"
    }

    // --- Real Media Controls ---
    fun togglePlayPause() = mediaController.togglePlayPause()
    fun skipNextTrack() = mediaController.skipNext()
    fun skipPrevTrack() = mediaController.skipPrevious()

    // --- Real External Navigation Intents + Persisted History ---
    fun shortcutAddress(shortcut: NavigationShortcut) = repo.shortcutAddress(shortcut)

    fun saveShortcut(shortcut: NavigationShortcut, address: String) = repo.saveShortcut(shortcut, address)

    fun openGoogleMaps() {
        val app = getApplication<Application>()
        val launch = app.packageManager.getLaunchIntentForPackage(NavProvider.GOOGLE_MAPS.packageName)
        if (launch == null || runCatching { app.startActivity(launch) }.isFailure) {
            postBanner("Unable to open Google Maps")
        }
    }

    fun launchExternalNavigation(query: String) {
        val shortcut = NavigationShortcut.fromQuery(query)
        val q = shortcut?.let { shortcutAddress(it) } ?: query.trim()
        if (q.isBlank()) return
        val historyLabel = shortcut?.label ?: q
        val dest = RecentDestination(UUID.randomUUID().toString(), historyLabel, "Opened in ${_settings.value.navProvider.label}")
        val updatedRecents = (listOf(dest) + _recentDestinations.value.filterNot { it.name.equals(historyLabel, true) }).take(10)
        _recentDestinations.value = updatedRecents
        repo.saveRecentDestinations(updatedRecents)

        val encoded = Uri.encode(q)
        val uri = if (_settings.value.navProvider == NavProvider.WAZE) {
            "https://waze.com/ul?q=$encoded&navigate=yes".toUri()
        } else {
            "google.navigation:q=$encoded&mode=d".toUri()
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            getApplication<Application>().startActivity(intent)
        }.onFailure {
            postBanner("Install ${_settings.value.navProvider.label} to navigate")
        }
    }

    // --- Real Emergency Dialer & Live GPS Share ---
    fun dialEmergency(number: String) {
        val intent = Intent(Intent.ACTION_DIAL, "tel:$number".toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { getApplication<Application>().startActivity(intent) }
    }

    fun shareLiveLocation() {
        val ctx = getApplication<Application>()
        if (!hasAnyLocationPermission()) {
            postBanner("Allow Location access to share GPS coordinates")
            return
        }
        rideManager.requestCurrentLocation { loc ->
            if (loc == null) {
                postBanner("No GPS fix yet. Turn on Location and try again.")
                return@requestCurrentLocation
            }
            val msg = formatSosLocationMessage(loc.latitude, loc.longitude)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
                putExtra(Intent.EXTRA_SUBJECT, "Live GPS Location")
            }
            val chooser = Intent.createChooser(sendIntent, "Share live GPS location").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val shared = runCatching { ctx.startActivity(chooser); true }.getOrDefault(false)
            if (!shared) {
                val cb = ctx.getSystemService(ClipboardManager::class.java)
                cb?.setPrimaryClip(ClipData.newPlainText("GPS Location", msg))
                postBanner("Copied GPS coordinates to clipboard")
            }
        }
    }

    // --- Real PII-Redacted BLE Debug Log Export (Downloads + Share Sheet) ---
    fun exportDebugLog() {
        val ctx = getApplication<Application>()
        val logs = packetLogs.value
        val hw = _hardware.value
        val nav = liveNav.value
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "motoveyn_debug_log_$stamp.txt"

        val report = buildString {
            appendLine("=== Motoveyn Redacted BLE Debug Log ===")
            appendLine("Generated : ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())}")
            appendLine("App       : ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device    : ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine("BLE State : ${bleLinkState.value} | OTC Ready: ${otcReady.value} | MTU: ${negotiatedMtu.value}")
            appendLine("Bike      : ${connectedDeviceName.value.ifBlank { "None" }}")
            appendLine("Hardware  : BT=${hw.bluetoothOn} GPS=${hw.locationOn} NotifAccess=${hw.notificationAccessGranted} Bat=${hw.phoneBatteryPct}%")
            appendLine("Listener  : connected=${MotoveynNotificationListener.listenerConnected.value}")
            appendLine("Live Nav  : active=${nav.isActive} provider=${nav.provider.label} maneuver=${nav.maneuver.name} dist=${nav.distanceMeters}m blink=${nav.isBlinkingUnder100m}")
            appendLine("Settings  : cluster=${_settings.value.clusterMode.label} blink100m=${_settings.value.proximityBlinkUnder100m}")
            appendLine()
            appendLine("--- Saved ride and navigation diagnostics ---")
            com.motoveyn.app.data.RideDiagnostics.history(ctx).forEach { appendLine(it) }
            appendLine()
            appendLine("--- Captured BLE & Protocol Frames (${logs.size}) ---")
            if (logs.isEmpty()) {
                appendLine("(no frames captured yet)")
            } else {
                logs.reversed().forEach { entry ->
                    appendLine("${entry.direction} [${entry.opcode}] ${entry.summary}")
                }
            }
        }

        // 1. Save a persistent copy to Downloads (MediaStore on Android 10+)
        var savedToDownloads = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Motoveyn")
                }
                val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(report.toByteArray(Charsets.UTF_8))
                    }
                    savedToDownloads = true
                }
            }
        } else {
            runCatching {
                val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: ctx.filesDir
                File(dir, fileName).writeText(report, Charsets.UTF_8)
                savedToDownloads = true
            }
        }

        // 2. Write to cacheDir/logs/ and open Android Share sheet via FileProvider
        val shareOpened = runCatching {
            val cacheDir = File(ctx.cacheDir, "logs").apply { mkdirs() }
            val shareFile = File(cacheDir, fileName).apply { writeText(report, Charsets.UTF_8) }
            val shareUri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", shareFile)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, "Motoveyn BLE Debug Log ($stamp)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share Motoveyn Debug Log").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(chooser)
            true
        }.getOrDefault(false)

        val msg = when {
            savedToDownloads && shareOpened -> "Saved to Downloads/Motoveyn/$fileName"
            savedToDownloads -> "Saved to Downloads/Motoveyn/$fileName"
            shareOpened -> "Opened Share sheet for $fileName"
            else -> "Failed to export debug log"
        }
        postBanner(msg)
    }

    // --- Diagnostics Simulator (explicitly user-triggered test packets) ---
    fun simulateTurn(maneuver: Maneuver, meters: Int, exit: Int = 0) {
        bleManager.sendTurnByTurn(
            maneuver = maneuver,
            distanceMeters = meters,
            streetName = "Test Turn",
            roundaboutExit = exit,
            enableBlink = _settings.value.proximityBlinkUnder100m,
            totalDistanceMeters = meters,
            continuousStream = false
        )
        postBanner("Sent ${maneuver.label} (${meters}m) packet")
    }

    fun simulateWhatsAppCall() {
        MotoveynNotificationListener.simulateCall("Test Caller", CallSource.WHATSAPP, bleManager)
        postBanner("Sent test WhatsApp call packet")
    }

    fun stopNavigation() {
        bleManager.stopNavigation()
        MotoveynNotificationListener.clearLiveNav()
        postBanner("Navigation stopped · Cluster LCD cleared")
    }

    fun answerCall() {
        if (!MotoveynNotificationListener.answerLiveCall(getApplication(), bleManager)) {
            postBanner("Allow Phone access in Calls & messages to answer calls")
        }
    }

    fun declineCall() {
        if (!MotoveynNotificationListener.declineLiveCall(getApplication(), bleManager)) {
            postBanner("Allow Phone access in Calls & messages to decline calls")
        }
    }

    fun postBanner(msg: String) { _statusBanner.value = msg }
    fun clearBanner() { _statusBanner.value = null }
}
