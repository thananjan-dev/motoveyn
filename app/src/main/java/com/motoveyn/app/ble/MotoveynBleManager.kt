package com.motoveyn.app.ble

import androidx.core.content.edit
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattConnectionSettings
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.telecom.TelecomManager
import com.motoveyn.app.data.RideDiagnostics
import com.motoveyn.app.tracking.RideAndParkingManager
import com.motoveyn.app.widget.MotoveynWidgetProvider
import com.motoveyn.app.model.DiscoveredBike
import com.motoveyn.app.model.Maneuver
import com.motoveyn.app.model.PacketLogEntry
import com.motoveyn.app.protocol.AlertType
import com.motoveyn.app.protocol.CallState
import com.motoveyn.app.protocol.OtcPacketBuilder
import com.motoveyn.app.service.BikeBleForegroundService
import com.motoveyn.app.service.MotoveynNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedDeque
import java.util.concurrent.atomic.AtomicLong

enum class BleLinkState { DISCONNECTED, SCANNING, CONNECTING, CONNECTED }

data class BleUiEvent(
    val id: Long,
    val message: String
)

private data class QueuedWrite(
    val characteristic: BluetoothGattCharacteristic,
    val data: ByteArray,
    val writeType: Int,
    var attempts: Int = 0,
    val priority: Boolean = false
)

private data class ActiveTbtState(
    val maneuver: Maneuver,
    val distanceMeters: Int,
    val totalDistanceMeters: Int,
    val etaHour12: Int,
    val etaMinute: Int,
    val isPm: Boolean,
    val streetName: String,
    val roundaboutExit: Int,
    val enableBlink: Boolean
)

@SuppressLint("MissingPermission")
class MotoveynBleManager private constructor(private val context: Application) {

    companion object {
        val OTC_SERVICE_UUID: UUID = UUID.fromString("0010676e-6972-6565-6e69-676e4543544f")
        val TBT_NAV_CHAR_UUID: UUID = UUID.fromString("0110676e-6972-6565-6e69-676e4543544f")
        val GENERAL_CHAR_UUID: UUID = UUID.fromString("0210676e-6972-6565-6e69-676e4543544f")
        val MISSED_CALL_CHAR_UUID: UUID = UUID.fromString("0310676e-6972-6565-6e69-676e4543544f")
        val ALERTS_CHAR_UUID: UUID = UUID.fromString("0410676e-6972-6565-6e69-676e4543544f")
        val BUTTON_CONTROL_CHAR_UUID: UUID = UUID.fromString("0a10676e-6972-6565-6e69-676e4543544f")

        private const val CONNECT_TIMEOUT_MS = 15_000L
        private const val MTU_FALLBACK_TIMEOUT_MS = 2_500L
        private const val GEN_HEARTBEAT_PERIOD_MS = 5_000L
        private const val TBT_STREAM_CADENCE_MS = 800L
        private const val CTL_POLL_MS = 700L
        private const val ALERT_HOLD_MS = 6_000L
        private const val AUTO_SCAN_WINDOW_MS = 10_000L
        private const val AUTO_SCAN_PAUSE_MS = 15_000L
        private const val RECONNECT_BACKOFF_MS = 4_000L
        private const val MAX_LOG_ENTRIES = 200

        @Volatile
        private var instance: MotoveynBleManager? = null

        fun getInstance(context: Context): MotoveynBleManager =
            instance ?: synchronized(this) {
                instance ?: MotoveynBleManager(context.applicationContext as Application).also { instance = it }
            }
    }

    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
    private val adapter: BluetoothAdapter? get() = btManager?.adapter
    private val prefs = context.getSharedPreferences("motoveyn_ble", Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var activeGatt: BluetoothGatt? = null
    private var tbtChar: BluetoothGattCharacteristic? = null
    private var generalChar: BluetoothGattCharacteristic? = null
    private var missedCallChar: BluetoothGattCharacteristic? = null
    private var alertsChar: BluetoothGattCharacteristic? = null
    private var buttonChar: BluetoothGattCharacteristic? = null

    private val gattLock = Any()
    private var retryPending = false
    private val resumeWrites = Runnable {
        synchronized(gattLock) {
            retryPending = false
        }
        processNextWrite()
    }
    private val writeQueue = ConcurrentLinkedDeque<QueuedWrite>()
    @Volatile
    private var isWriting = false
    @Volatile
    private var ctlReadPending = false
    @Volatile
    private var isLinkReady = false
    @Volatile
    private var isScanningInternal = false
    @Volatile
    private var isAutoConnectScan = false
    @Volatile
    private var autoConnectLoopActive = false
    @Volatile
    private var userRequestedDisconnect = false
    private var alertHoldUntilMs = 0L

    // Handlebar M-button state (Characteristic 0a10676e)
    private var bootstrappedControls = false
    private var lastControlBytes: ByteArray? = null
    private var callAcceptCount = 0
    private var callRejectCount = 0

    // Optional callbacks for handlebar media control and ride/parking lifecycle hooks
    var onHandlebarShortPressNoCall: (() -> Unit)? = null
    var onHandlebarLongPressNoCall: (() -> Unit)? = null
    private val rides by lazy { RideAndParkingManager.getInstance(context) }

    private var currentCallState: CallState = CallState.NO_CALL
    private var currentCallerFormatted: String? = null
    private var missedCallCount: Int = 0
    private var lastWrittenOp: Int? = null
    private var activeTbt: ActiveTbtState? = null
    @Volatile
    private var activeTbtPacket: ByteArray? = null
    private var isTbtStreaming = false

    private val discoveredMap = LinkedHashMap<String, DiscoveredBike>()
    private val logSeq = AtomicLong(0L)
    private val eventSeq = AtomicLong(0L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    // ZERO fake connected state — always starts genuinely DISCONNECTED
    private val _linkState = MutableStateFlow(BleLinkState.DISCONNECTED)
    val linkState: StateFlow<BleLinkState> = _linkState.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow("")
    val connectedDeviceName: StateFlow<String> = _connectedDeviceName.asStateFlow()

    private val _connectedDeviceAddress = MutableStateFlow("")
    val connectedDeviceAddress: StateFlow<String> = _connectedDeviceAddress.asStateFlow()

    private val _negotiatedMtu = MutableStateFlow(23)
    val negotiatedMtu: StateFlow<Int> = _negotiatedMtu.asStateFlow()

    private val _otcReady = MutableStateFlow(false)
    val otcReady: StateFlow<Boolean> = _otcReady.asStateFlow()

    private val _isTbtActive = MutableStateFlow(false)
    val isTbtActive: StateFlow<Boolean> = _isTbtActive.asStateFlow()

    private val _uiEvent = MutableStateFlow<BleUiEvent?>(null)
    val uiEvent: StateFlow<BleUiEvent?> = _uiEvent.asStateFlow()

    // ZERO fake bikes — populated strictly from real BluetoothLeScanner results
    private val _discoveredBikes = MutableStateFlow<List<DiscoveredBike>>(emptyList())
    val discoveredBikes: StateFlow<List<DiscoveredBike>> = _discoveredBikes.asStateFlow()

    private val _packetLogs = MutableStateFlow<List<PacketLogEntry>>(emptyList())
    val packetLogs: StateFlow<List<PacketLogEntry>> = _packetLogs.asStateFlow()

    val isBluetoothEnabled: Boolean get() = adapter?.isEnabled == true
    val isAutoConnectLoopActive: Boolean get() = autoConnectLoopActive
    val isUserDisconnected: Boolean get() = userRequestedDisconnect
    val savedBikeAddress: String? get() = prefs.getString("saved_mac", null)
    val savedBikeName: String? get() = prefs.getString("saved_name", null)

    private val btStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                if (state == BluetoothAdapter.STATE_ON && autoConnectEnabled && !userRequestedDisconnect) {
                    logPacket("RX", "BT", "BLUETOOTH ON · STARTING AUTO-CONNECT", false)
                    startAutoConnectLoop()
                }
            }
        }
    }

    init {
        runCatching {
            context.registerReceiver(btStateReceiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED))
        }
    }

    var autoConnectEnabled: Boolean = true
        set(value) {
            field = value
            if (value) {
                startAutoConnectLoop()
            } else {
                stopAutoConnectLoop()
            }
        }

    private val connectTimeoutRunnable = Runnable {
        if (_linkState.value == BleLinkState.CONNECTING) {
            val name = _connectedDeviceName.value.ifBlank { "Bike" }
            logPacket("RX", "GATT", "CONNECT TIMEOUT ($name)", true)
            closeGattInternal()
            _linkState.value = BleLinkState.DISCONNECTED
            _connectedDeviceName.value = ""
            _connectedDeviceAddress.value = ""
            if (!rides.liveRide.value.isRecording) context.stopService(Intent(context, BikeBleForegroundService::class.java))
            emitUiEvent("Could not connect to $name — check ignition & retry")
            if (autoConnectEnabled && !userRequestedDisconnect) {
                scheduleNextAutoConnect(RECONNECT_BACKOFF_MS)
            }
        }
    }

    private val mtuFallbackRunnable = Runnable {
        if (!isLinkReady && activeGatt != null && _linkState.value == BleLinkState.CONNECTED) {
            logPacket("RX", "MTU", "MTU CALLBACK TIMEOUT · PROCEEDING", true)
            onLinkReady("mtu-fallback")
        }
    }

    private val writeTimeoutWatchdog = Runnable {
        var shouldAdvance = false
        synchronized(gattLock) {
            if (isWriting) {
                isWriting = false
                shouldAdvance = true
            }
        }
        if (shouldAdvance) processNextWrite()
    }

    private val ctlReadTimeoutWatchdog = Runnable {
        var shouldAdvance = false
        synchronized(gattLock) {
            if (ctlReadPending) {
                ctlReadPending = false
                shouldAdvance = true
            }
        }
        if (shouldAdvance) processNextWrite()
    }

    private val autoScanTimeoutRunnable = Runnable {
        stopScanInternal()
        if (_linkState.value == BleLinkState.SCANNING) {
            _linkState.value = BleLinkState.DISCONNECTED
        }
        if (autoConnectLoopActive && autoConnectEnabled && !userRequestedDisconnect && _linkState.value == BleLinkState.DISCONNECTED) {
            scheduleNextAutoConnect(AUTO_SCAN_PAUSE_MS)
        }
    }

    private val nextAutoConnectRunnable = Runnable {
        if (autoConnectLoopActive && autoConnectEnabled && !userRequestedDisconnect && _linkState.value == BleLinkState.DISCONNECTED) {
            executeAutoConnectScan()
        }
    }

    private val heartbeatRunnable = object : Runnable {
        override fun run() {
            if (isLinkReady && _linkState.value == BleLinkState.CONNECTED) {
                dispatchGeneralPacket(isCallUpdate = false)
                mainHandler.postDelayed(this, GEN_HEARTBEAT_PERIOD_MS)
            }
        }
    }

    private val ctlPollRunnable = object : Runnable {
        override fun run() {
            var reschedule = false
            synchronized(gattLock) {
                if (!isLinkReady || _linkState.value != BleLinkState.CONNECTED) return
                reschedule = true
                val gatt = activeGatt
                val ch = buttonChar
                if (gatt != null && ch != null && !isWriting && !ctlReadPending && !retryPending && writeQueue.isEmpty()) {
                    ctlReadPending = true
                    mainHandler.removeCallbacks(ctlReadTimeoutWatchdog)
                    mainHandler.postDelayed(ctlReadTimeoutWatchdog, 1500L)
                    val started = runCatching { gatt.readCharacteristic(ch) }.getOrDefault(false)
                    if (!started) {
                        ctlReadPending = false
                        mainHandler.removeCallbacks(ctlReadTimeoutWatchdog)
                    }
                }
            }
            if (reschedule) mainHandler.postDelayed(this, CTL_POLL_MS)
        }
    }

    private val tbtStreamRunnable = object : Runnable {
        override fun run() {
            val state = activeTbt
            if (!isTbtStreaming || state == null) return
            val packet = activeTbtPacket ?: OtcPacketBuilder.buildTbtPacket(
                maneuver = state.maneuver,
                distanceMeters = state.distanceMeters,
                totalDistanceMeters = state.totalDistanceMeters,
                etaHour12 = state.etaHour12,
                etaMinute = state.etaMinute,
                isPm = state.isPm,
                streetName = state.streetName,
                roundaboutExit = state.roundaboutExit,
                enableBlinkUnder100m = state.enableBlink
            ).also { activeTbtPacket = it }
            if (isLinkReady && System.currentTimeMillis() >= alertHoldUntilMs) {
                tbtChar?.let { ch -> enqueueWrite(ch, packet, priority = true) }
            }
            mainHandler.postDelayed(this, TBT_STREAM_CADENCE_MS)
        }
    }

    /**
     * Reads real Android phone battery percentage (0..100).
     * Uses sticky ACTION_BATTERY_CHANGED intent as reliable fallback if BatteryManager property returns <= 0.
     */
    fun readPhoneBatteryPct(): Int {
        val prop = runCatching {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        }.getOrNull()
        if (prop != null && prop in 1..100) return prop

        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        if (intent != null) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) {
                return ((level * 100) / scale).coerceIn(0, 100)
            }
        }
        return prop?.coerceIn(0, 100) ?: 100
    }

    private fun readMediaVolumeLevel(): Int {
        return runCatching {
            val mgr = audioManager ?: return 8
            val max = mgr.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val cur = mgr.getStreamVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(0)
            ((cur * 15) / max).coerceIn(0, 15)
        }.getOrDefault(8)
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val dev = result.device ?: return
            val name = try {
                dev.name ?: result.scanRecord?.deviceName
            } catch (_: SecurityException) {
                result.scanRecord?.deviceName
            } ?: savedBikeName.takeIf { dev.address == savedBikeAddress } ?: return
            if (name.isBlank()) return

            val isOtc = name.contains("BAJAJ", true) ||
                name.contains("PULSAR", true) ||
                name.contains("NS200", true) ||
                name.contains("NS160", true) ||
                name.contains("N250", true) ||
                name.contains("ROUSER", true) ||
                name.contains("DOMINAR", true) ||
                name.contains("OTC", true) ||
                result.scanRecord?.serviceUuids?.any { it.uuid == OTC_SERVICE_UUID } == true

            val bike = DiscoveredBike(
                name = name,
                address = dev.address,
                rssi = result.rssi,
                isSaved = dev.address == savedBikeAddress,
                clusterHint = if (isOtc) "OTC Cluster" else "BLE Device"
            )
            discoveredMap[dev.address] = bike
            _discoveredBikes.value = discoveredMap.values.sortedWith(
                compareByDescending<DiscoveredBike> { it.isSaved }
                    .thenByDescending { it.clusterHint == "OTC Cluster" }
                    .thenByDescending { it.rssi }
            )

            // Auto-connect immediately when saved bike advertises during auto-connect loop
            val matchesSaved = dev.address.equals(savedBikeAddress, ignoreCase = true) ||
                (!savedBikeName.isNullOrBlank() && name.equals(savedBikeName, ignoreCase = true))
            if (isAutoConnectScan && autoConnectEnabled && !userRequestedDisconnect &&
                matchesSaved && _linkState.value == BleLinkState.SCANNING
            ) {
                logPacket("RX", "AUTO", "SAVED BIKE $name IN RANGE (${result.rssi} dBm) · AUTO-CONNECTING", false)
                connectToBike(bike)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            isScanningInternal = false
            isAutoConnectScan = false
            if (_linkState.value == BleLinkState.SCANNING) {
                _linkState.value = BleLinkState.DISCONNECTED
            }
            logPacket("RX", "ERR", "BLE SCAN FAILED (code=$errorCode)", true)
            if (autoConnectLoopActive && autoConnectEnabled && !userRequestedDisconnect) {
                scheduleNextAutoConnect(AUTO_SCAN_PAUSE_MS)
            }
        }
    }

    fun startAutoConnectLoop() {
        if (!autoConnectEnabled || savedBikeAddress.isNullOrBlank()) return
        if (_linkState.value == BleLinkState.CONNECTED || _linkState.value == BleLinkState.CONNECTING) return
        userRequestedDisconnect = false
        autoConnectLoopActive = true
        mainHandler.removeCallbacks(nextAutoConnectRunnable)
        executeAutoConnectScan()
    }

    fun stopAutoConnectLoop() {
        autoConnectLoopActive = false
        mainHandler.removeCallbacks(nextAutoConnectRunnable)
        mainHandler.removeCallbacks(autoScanTimeoutRunnable)
        if (isAutoConnectScan) {
            stopScanInternal()
            if (_linkState.value == BleLinkState.SCANNING) {
                _linkState.value = BleLinkState.DISCONNECTED
            }
        }
    }

    private fun scheduleNextAutoConnect(delayMs: Long) {
        mainHandler.removeCallbacks(nextAutoConnectRunnable)
        mainHandler.postDelayed(nextAutoConnectRunnable, delayMs)
    }

    private fun executeAutoConnectScan() {
        val targetMac = savedBikeAddress ?: return
        if (!isBluetoothEnabled) {
            scheduleNextAutoConnect(AUTO_SCAN_PAUSE_MS)
            return
        }
        val scanner = adapter?.bluetoothLeScanner ?: return
        if (_linkState.value == BleLinkState.CONNECTED || _linkState.value == BleLinkState.CONNECTING) return

        stopScanInternal()
        isAutoConnectScan = true

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        // Use unfiltered scan (matching manual scan) because some Bajaj OTC clusters omit
        // the 128-bit OTC UUID in adverts and ColorOS/OPPO drops filtered MAC matches.
        try {
            scanner.startScan(null, settings, scanCallback)
            isScanningInternal = true
            _linkState.value = BleLinkState.SCANNING
            logPacket("RX", "AUTO", "AUTO-SCANNING FOR ${savedBikeName ?: targetMac}...", false)
            mainHandler.removeCallbacks(autoScanTimeoutRunnable)
            mainHandler.postDelayed(autoScanTimeoutRunnable, AUTO_SCAN_WINDOW_MS)
        } catch (_: SecurityException) {
            isScanningInternal = false
            isAutoConnectScan = false
        }
    }

    fun startScan(): Boolean {
        if (!isBluetoothEnabled) {
            logPacket("RX", "BT", "BLUETOOTH IS OFF — ENABLE BT FIRST", true)
            emitUiEvent("Turn on Bluetooth first")
            return false
        }
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) {
            logPacket("RX", "BT", "BLE SCANNER UNAVAILABLE", true)
            emitUiEvent("BLE scanner unavailable")
            return false
        }
        // Always stop any existing scan first so Android never throws SCAN_FAILED_ALREADY_STARTED (code=1)
        stopScanInternal()
        mainHandler.removeCallbacks(nextAutoConnectRunnable)
        isAutoConnectScan = false
        userRequestedDisconnect = false
        discoveredMap.clear()
        _discoveredBikes.value = emptyList()

        return try {
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            scanner.startScan(null, settings, scanCallback)
            isScanningInternal = true
            _linkState.value = BleLinkState.SCANNING
            logPacket("RX", "SCAN", "SCANNING NEARBY BLE DEVICES...", false)
            true
        } catch (_: SecurityException) {
            isScanningInternal = false
            _linkState.value = BleLinkState.DISCONNECTED
            logPacket("RX", "PERM", "GRANT BLUETOOTH_SCAN PERMISSION", true)
            emitUiEvent("Grant Bluetooth permission to scan")
            false
        }
    }

    private fun stopScanInternal() {
        mainHandler.removeCallbacks(autoScanTimeoutRunnable)
        if (isScanningInternal) {
            try {
                adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            } catch (_: Exception) {
            }
            isScanningInternal = false
            isAutoConnectScan = false
        }
    }

    fun stopScan() {
        stopScanInternal()
        if (_linkState.value == BleLinkState.SCANNING) {
            _linkState.value = BleLinkState.DISCONNECTED
        }
    }

    fun connectToBike(bike: DiscoveredBike) {
        stopScanInternal()
        mainHandler.removeCallbacks(nextAutoConnectRunnable)
        userRequestedDisconnect = false
        if (!isBluetoothEnabled) {
            logPacket("RX", "BT", "CANNOT CONNECT — BLUETOOTH OFF", true)
            emitUiEvent("Bluetooth is OFF")
            return
        }
        val btDevice: BluetoothDevice = try {
            adapter?.getRemoteDevice(bike.address)
        } catch (_: Exception) {
            null
        } ?: return

        prefs.edit { putString("saved_mac", bike.address).putString("saved_name", bike.name) }
        _connectedDeviceName.value = bike.name
        _connectedDeviceAddress.value = bike.address
        _linkState.value = BleLinkState.CONNECTING
        _otcReady.value = false
        logPacket("TX", "GATT", "CONNECTING ${bike.name} (${bike.rssi} dBm)", false)

        mainHandler.removeCallbacks(connectTimeoutRunnable)
        mainHandler.postDelayed(connectTimeoutRunnable, CONNECT_TIMEOUT_MS)

        mainHandler.post {
            try {
                closeGattInternal()
                activeGatt = if (Build.VERSION.SDK_INT >= 37) {
                    val options = BluetoothGattConnectionSettings.Builder()
                        .setTransport(BluetoothDevice.TRANSPORT_LE)
                        .setAutoConnectEnabled(false)
                        .setAutomaticMtuEnabled(false) // MTU negotiation runs in our connection callback.
                        .build()
                    btDevice.connectGatt(options, context.mainExecutor, gattCallback)
                } else {
                    @Suppress("DEPRECATION")
                    btDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE,
                        BluetoothDevice.PHY_LE_1M_MASK, mainHandler)
                }
                refreshRideService()
            } catch (_: SecurityException) {
                mainHandler.removeCallbacks(connectTimeoutRunnable)
                _linkState.value = BleLinkState.DISCONNECTED
                logPacket("RX", "PERM", "GRANT BLUETOOTH_CONNECT PERMISSION", true)
                emitUiEvent("Grant Bluetooth Connect permission")
            }
        }
    }

    fun refreshRideService() {
        if (_linkState.value !in listOf(BleLinkState.CONNECTING, BleLinkState.CONNECTED)) return
        runCatching { context.startForegroundService(Intent(context, BikeBleForegroundService::class.java)) }
            .onFailure {
                RideDiagnostics.record(context, "FGS start blocked ${it.javaClass.simpleName}")
                emitUiEvent("Open Motoveyn to start GPS ride logging")
            }
    }

    fun disconnect() {
        if (isLinkReady || rides.liveRide.value.isRecording) rides.onBikeDisconnected(immediate = true)
        userRequestedDisconnect = true
        stopAutoConnectLoop()
        stopScan()
        stopNavigation()
        mainHandler.removeCallbacks(connectTimeoutRunnable)
        closeGattInternal()
        _linkState.value = BleLinkState.DISCONNECTED
        _connectedDeviceName.value = ""
        _connectedDeviceAddress.value = ""
        try {
            context.stopService(Intent(context, BikeBleForegroundService::class.java))
        } catch (_: Exception) {
        }
        logPacket("RX", "GATT", "DISCONNECTED BY USER", false)
        emitUiEvent("Disconnected from bike")
    }

    private fun closeGattInternal() {
        val gattToClose: BluetoothGatt?
        synchronized(gattLock) {
            isLinkReady = false
            lastWrittenOp = null
            isTbtStreaming = false
            activeTbtPacket = null
            isWriting = false
            ctlReadPending = false
            bootstrappedControls = false
            lastControlBytes = null
            writeQueue.clear()
            mainHandler.removeCallbacks(resumeWrites)
            retryPending = false
            alertHoldUntilMs = 0L
            mainHandler.removeCallbacks(mtuFallbackRunnable)
            mainHandler.removeCallbacks(heartbeatRunnable)
            mainHandler.removeCallbacks(ctlPollRunnable)
            mainHandler.removeCallbacks(tbtStreamRunnable)
            mainHandler.removeCallbacks(writeTimeoutWatchdog)
            mainHandler.removeCallbacks(ctlReadTimeoutWatchdog)
            tbtChar = null
            generalChar = null
            missedCallChar = null
            alertsChar = null
            buttonChar = null
            gattToClose = activeGatt
            activeGatt = null
        }
        _otcReady.value = false
        _negotiatedMtu.value = 23
        gattToClose?.let { g ->
            try { g.disconnect() } catch (_: Exception) {}
            try { g.close() } catch (_: Exception) {}
        }
    }

    fun sendTurnByTurn(
        maneuver: Maneuver,
        distanceMeters: Int,
        streetName: String,
        roundaboutExit: Int = 0,
        enableBlink: Boolean = true,
        totalDistanceMeters: Int = distanceMeters,
        etaHour12: Int = 12,
        etaMinute: Int = 0,
        isPm: Boolean = false,
        continuousStream: Boolean = true
    ) {
        val state = ActiveTbtState(
            maneuver = maneuver,
            distanceMeters = distanceMeters.coerceAtLeast(0),
            totalDistanceMeters = totalDistanceMeters.coerceAtLeast(0),
            etaHour12 = etaHour12,
            etaMinute = etaMinute,
            isPm = isPm,
            streetName = streetName,
            roundaboutExit = roundaboutExit,
            enableBlink = enableBlink
        )
        // Maps frequently posts identical updates in pairs. The stream refreshes unchanged steps.
        if (continuousStream && isTbtStreaming && state == activeTbt) return
        activeTbt = state
        _isTbtActive.value = true

        val packet = OtcPacketBuilder.buildTbtPacket(
            maneuver = state.maneuver,
            distanceMeters = state.distanceMeters,
            totalDistanceMeters = state.totalDistanceMeters,
            etaHour12 = state.etaHour12,
            etaMinute = state.etaMinute,
            isPm = state.isPm,
            streetName = state.streetName,
            roundaboutExit = state.roundaboutExit,
            enableBlinkUnder100m = state.enableBlink
        )
        activeTbtPacket = packet

        val blinkFlag = if (enableBlink && distanceMeters in 0..99 && maneuver != Maneuver.DESTINATION_REACHED) 1 else 0
        val ch = tbtChar
        if (isLinkReady && ch != null) {
            if (continuousStream && System.currentTimeMillis() < alertHoldUntilMs && distanceMeters >= 100) {
                isTbtStreaming = true
                mainHandler.removeCallbacks(tbtStreamRunnable)
                mainHandler.postDelayed(tbtStreamRunnable, TBT_STREAM_CADENCE_MS)
                return
            }
            enqueueWrite(ch, packet, priority = true)
            if (continuousStream) {
                isTbtStreaming = true
                mainHandler.removeCallbacks(tbtStreamRunnable)
                mainHandler.postDelayed(tbtStreamRunnable, TBT_STREAM_CADENCE_MS)
            } else {
                isTbtStreaming = false
                mainHandler.removeCallbacks(tbtStreamRunnable)
            }
            logPacket(
                "TX",
                "0x0110",
                "ENQUEUED ${maneuver.name} ${distanceMeters}m [BLINK=$blinkFlag, OP=${packet[1].toInt() and 0xFF}]",
                blinkFlag == 1
            )
        } else {
            val reason = when {
                _linkState.value != BleLinkState.CONNECTED -> "NO BLE"
                !isLinkReady -> "MTU WAIT"
                else -> "NO TBT CHAR"
            }
            logPacket("TX", "0x0110", "QUEUED($reason) ${maneuver.name} ${distanceMeters}m [BLINK=$blinkFlag]", blinkFlag == 1)
        }
    }

    fun stopNavigation() {
        isTbtStreaming = false
        activeTbt = null
        activeTbtPacket = null
        _isTbtActive.value = false
        mainHandler.removeCallbacks(tbtStreamRunnable)
        val ch = tbtChar
        if (isLinkReady && ch != null) {
            enqueueWrite(ch, OtcPacketBuilder.buildStopNavPacket(), priority = true)
            logPacket("TX", "0x0110", "NAV STOP FRAME SENT", false)
        }
    }

    fun sendCallToCluster(state: CallState, callerName: String?, isWhatsApp: Boolean) {
        val formatted = if (!callerName.isNullOrBlank() && isWhatsApp) {
            "${callerName.substringBefore(" ").uppercase().take(10)} (WA)"
        } else {
            callerName
        }
        synchronized(gattLock) {
            writeQueue.removeAll { it.characteristic.uuid == GENERAL_CHAR_UUID }
        }
        currentCallState = state
        currentCallerFormatted = if (state == CallState.NO_CALL || state == CallState.END_CALL) null else formatted
        dispatchGeneralPacket(isCallUpdate = true)

        val tag = if (isWhatsApp) " (WA)" else ""
        logDiagnostic("NOTIF", "CALL$tag [${state.name}] ready=$isLinkReady", state == CallState.INCOMING_CALL)
    }

    fun sendMissedCall(callerName: String, callerNumber: String) {
        missedCallCount = (missedCallCount + 1).coerceAtMost(99)
        val packet = OtcPacketBuilder.buildMissedCallPacket(callerName, callerNumber)
        val ch = missedCallChar
        if (isLinkReady && ch != null) {
            enqueueWrite(ch, packet, priority = true)
            logPacket("TX", "0x0310", "MISSED CALL ENQUEUED (#$missedCallCount)", true)
        } else {
            logPacket("TX", "0x0310", "COUNT ONLY ready=$isLinkReady characteristic=${ch != null} (#$missedCallCount)", false)
        }
        dispatchGeneralPacket(isCallUpdate = false)
    }

    fun sendMessageAlert(sender: String, type: AlertType) {
        val packet = OtcPacketBuilder.buildAlertPacket(sender, type)
        val legacy = OtcPacketBuilder.buildAlertLegacyPacket(sender, type)
        val ch = alertsChar
        if (isLinkReady && ch != null) {
            alertHoldUntilMs = System.currentTimeMillis() + ALERT_HOLD_MS
            enqueueWrite(ch, packet, priority = true)
            enqueueWrite(ch, legacy, priority = true)
            logPacket("TX", "0x0410", "${type.name} MSG ENQUEUED", false)
        } else {
            logPacket("TX", "0x0410", "DROPPED ${type.name} MSG ready=$isLinkReady characteristic=${ch != null}", false)
        }
    }

    private fun dispatchGeneralPacket(isCallUpdate: Boolean) {
        val ch = generalChar ?: return
        if (!isLinkReady) return

        val batteryPct = readPhoneBatteryPct()
        val vol = readMediaVolumeLevel()
        if (isCallUpdate || currentCallState != CallState.NO_CALL) {
            val legacyPacket = OtcPacketBuilder.buildGeneralPacketLegacy(
                phoneBatteryPct = batteryPct,
                volumeLevel = vol,
                signalBars = 4,
                callState = currentCallState,
                callerDisplayName = currentCallerFormatted,
                callAcceptAck = callAcceptCount,
                callRejectAck = callRejectCount,
                missedCallCount = missedCallCount
            )
            enqueueWrite(ch, legacyPacket, priority = true)
        }

        // Finish with the same battery and call bit layout as the periodic heartbeat.
        val v2Packet = OtcPacketBuilder.buildGeneralPacketV2(
            phoneBatteryPct = batteryPct,
            volumeLevel = vol,
            signalBars = 4,
            callState = currentCallState,
            callerDisplayName = currentCallerFormatted,
            callAcceptAck = callAcceptCount,
            callRejectAck = callRejectCount,
            missedCallCount = missedCallCount
        )
        enqueueWrite(ch, v2Packet, priority = isCallUpdate)

        if (!isCallUpdate) {
            val bars = (v2Packet[1].toInt() ushr 4) and 3
            logPacket("TX", "0x0210", "HB BAT=$batteryPct% ($bars/3 bars) VOL=$vol MTU=${_negotiatedMtu.value}", false)
        }
    }

    private fun answerCellularViaTelecom(): Boolean {
        if (context.checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        val telecom = telecomManager ?: return false
        val ok = runCatching {
            @Suppress("DEPRECATION")
            telecom.acceptRingingCall()
            true
        }.getOrDefault(false)
        if (!ok) return false
        currentCallState = CallState.ACTIVE_CALL
        dispatchGeneralPacket(isCallUpdate = true)
        return true
    }

    private fun endCellularViaTelecom(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        if (context.checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        val telecom = telecomManager ?: return false
        val ok = runCatching {
            @Suppress("DEPRECATION")
            telecom.endCall()
        }.getOrDefault(false)
        if (!ok) return false
        currentCallState = CallState.NO_CALL
        currentCallerFormatted = null
        dispatchGeneralPacket(isCallUpdate = true)
        return true
    }

    private fun handleControlBytes(b: ByteArray) {
        if (b.size < 3) return
        val prev = lastControlBytes
        if (prev != null && prev.contentEquals(b)) return
        if (prev != null && bootstrappedControls) {
            val diffs = buildList {
                for (i in b.indices) {
                    val oldV = if (i < prev.size) prev[i].toInt() and 0xFF else -1
                    val newV = b[i].toInt() and 0xFF
                    if (oldV != newV) add("[$i]=$oldV->$newV")
                }
            }
            if (diffs.isNotEmpty() && (b[1].toInt() and 0xFF) == callAcceptCount && (b[2].toInt() and 0xFF) == callRejectCount) {
                logPacket("RX", "0x0A10", "CTL DIFF: ${diffs.joinToString(" ")}", false)
            }
        }
        lastControlBytes = b.clone()

        val accept = b[1].toInt() and 0xFF
        val reject = b[2].toInt() and 0xFF

        if (!bootstrappedControls) {
            bootstrappedControls = true
            callAcceptCount = accept
            callRejectCount = reject
            logPacket("RX", "0x0A10", "M-BTN BASELINE (short=$accept long=$reject len=${b.size})", false)
            return
        }

        if (accept != callAcceptCount) {
            val prevAccept = callAcceptCount
            callAcceptCount = accept
            // Ignore release/reset edge back to 0 (cluster sets 1 on press, then resets to 0)
            if (accept > 0 && accept != prevAccept) {
                logPacket("RX", "0x0A10", "HANDLEBAR SHORT-M ($accept) [call=${currentCallState.name}]", true)
                if (currentCallState == CallState.INCOMING_CALL) {
                    val live = MotoveynNotificationListener.liveCall.value
                    val answered = if (live.hasCall) {
                        MotoveynNotificationListener.answerLiveCall(context, this)
                    } else {
                        answerCellularViaTelecom()
                    }
                    emitUiEvent(
                        if (answered) "Handlebar M: Answered call"
                        else "Allow Phone access in Calls & messages to answer calls"
                    )
                } else {
                    onHandlebarShortPressNoCall?.invoke()
                }
            }
        }

        if (reject != callRejectCount) {
            val prevReject = callRejectCount
            callRejectCount = reject
            // Ignore release/reset edge back to 0
            if (reject > 0 && reject != prevReject) {
                logPacket("RX", "0x0A10", "HANDLEBAR LONG-M ($reject) [call=${currentCallState.name}]", true)
                if (currentCallState == CallState.INCOMING_CALL || currentCallState == CallState.ACTIVE_CALL) {
                    val live = MotoveynNotificationListener.liveCall.value
                    val declined = if (live.hasCall) {
                        MotoveynNotificationListener.declineLiveCall(context, this)
                    } else {
                        endCellularViaTelecom()
                    }
                    emitUiEvent(
                        if (declined) "Handlebar Hold-M: Declined call"
                        else "Allow Phone access in Calls & messages to decline calls"
                    )
                } else {
                    onHandlebarLongPressNoCall?.invoke()
                }
            }
        }
    }

    private fun enqueueWrite(char: BluetoothGattCharacteristic, payload: ByteArray, priority: Boolean = false) {
        val writeType = if ((char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else if ((char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        }

        synchronized(gattLock) {
            // Drop stale TBT writes so cluster always receives the freshest distance/maneuver
            if (priority && char.uuid == TBT_NAV_CHAR_UUID) {
                val iter = writeQueue.iterator()
                while (iter.hasNext()) {
                    if (iter.next().characteristic.uuid == TBT_NAV_CHAR_UUID) iter.remove()
                }
            }
            // A periodic heartbeat must never evict a call, missed call or message.
            if (!priority) writeQueue.removeAll { !it.priority && it.characteristic.uuid == char.uuid }
            writeQueue.add(QueuedWrite(char, payload, writeType, priority = priority))
        }
        processNextWrite()
    }

    private fun processNextWrite() {
        var diagMsg: String? = null
        var errorMsg: String? = null
        var retryNext = false
        synchronized(gattLock) {
            // Never overlap a GATT write with an in-flight write or M-button characteristic read
            if (isWriting || ctlReadPending || retryPending) return
            val gatt = activeGatt ?: return
            val item = writeQueue.poll() ?: return

            isWriting = true
            mainHandler.removeCallbacks(writeTimeoutWatchdog)
            mainHandler.postDelayed(writeTimeoutWatchdog, 1500L)

            val statusCode = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeCharacteristic(item.characteristic, item.data, item.writeType)
                } else {
                    item.characteristic.writeType = item.writeType
                    @Suppress("DEPRECATION")
                    item.characteristic.value = item.data
                    @Suppress("DEPRECATION")
                    if (gatt.writeCharacteristic(item.characteristic)) BluetoothGatt.GATT_SUCCESS else -1
                }
            } catch (_: Exception) {
                -1
            }

            if (item.characteristic.uuid == TBT_NAV_CHAR_UUID) {
                val op = item.data[1].toInt() and 255
                if (lastWrittenOp != op || statusCode != BluetoothGatt.GATT_SUCCESS) {
                    diagMsg = "GATT write op=$op status=$statusCode"
                    lastWrittenOp = op
                }
            }
            if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                isWriting = false
                mainHandler.removeCallbacks(writeTimeoutWatchdog)
                val maxRetries = if (statusCode == 201) 4 else 2
                val backoffMs = if (statusCode == 201) 250L else 150L
                if (item.attempts < maxRetries) {
                    item.attempts++
                    // Keep the retry visible to coalescing and disconnect cleanup.
                    writeQueue.addFirst(item)
                    retryPending = true
                    mainHandler.postDelayed(resumeWrites, backoffMs)
                } else {
                    errorMsg = "WRITE FAILED ${item.characteristic.uuid.toString().take(8)} (rc=$statusCode)"
                    retryNext = true
                }
            }
        }
        diagMsg?.let { RideDiagnostics.record(context, it) }
        errorMsg?.let { logPacket("TX", "ERR", it, true) }
        if (retryNext) processNextWrite()
    }

    private fun onLinkReady(reason: String) {
        if (isLinkReady) return
        isLinkReady = true
        _otcReady.value = true
        mainHandler.removeCallbacks(mtuFallbackRunnable)
        val bikeName = _connectedDeviceName.value.ifBlank { "NS200" }
        logPacket("RX", "READY", "OTC LINK READY ($reason · BAT=${readPhoneBatteryPct()}% · M-BTN=${buttonChar != null})", false)
        emitUiEvent("Connected to $bikeName · Cluster Ready")

        // Send initial battery/telemetry heartbeat immediately + start 5s periodic heartbeat
        dispatchGeneralPacket(isCallUpdate = false)
        mainHandler.removeCallbacks(heartbeatRunnable)
        mainHandler.postDelayed(heartbeatRunnable, GEN_HEARTBEAT_PERIOD_MS)

        // Start 700ms handlebar M-button polling on 0a10676e
        if (buttonChar != null) {
            mainHandler.removeCallbacks(ctlPollRunnable)
            mainHandler.postDelayed(ctlPollRunnable, CTL_POLL_MS)
        }

        // Notify Ride Logger / Parking Manager
        mainHandler.post {
            if (!isLinkReady) return@post
            RideDiagnostics.record(context, "BLE ready")
            rides.cancelPendingDisconnect()
            refreshRideService()
            MotoveynWidgetProvider.requestRefresh(context)
        }

        // If navigation was already running before bike connected, start streaming immediately
        if (activeTbt != null && !isTbtStreaming) {
            isTbtStreaming = true
            mainHandler.removeCallbacks(tbtStreamRunnable)
            mainHandler.postDelayed(tbtStreamRunnable, 250L)
        }
    }

    private fun emitUiEvent(message: String) {
        _uiEvent.value = BleUiEvent(eventSeq.incrementAndGet(), message)
    }

    fun logDiagnostic(tag: String, message: String, accent: Boolean = false) {
        logPacket("SYS", tag, message, accent)
    }

    @Synchronized
    private fun logPacket(dir: String, opcode: String, summary: String, accent: Boolean) {
        if (opcode in setOf("MAPS", "NOTIF", "0x0310", "0x0410", "0x0110", "WR_ERR", "ERR")) {
            RideDiagnostics.record(context, "$dir [$opcode] $summary")
        }
        val ts = timeFormat.format(Date())
        val next = PacketLogEntry(logSeq.incrementAndGet(), dir, opcode, "$ts · $summary", accent)
        _packetLogs.value = (listOf(next) + _packetLogs.value).take(MAX_LOG_ENTRIES)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (gatt !== activeGatt) return
            mainHandler.removeCallbacks(connectTimeoutRunnable)
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                _linkState.value = BleLinkState.CONNECTED
                logPacket("RX", "GATT", "CONNECTED · DISCOVERING OTC SERVICES...", false)
                try {
                    gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_BALANCED)
                } catch (_: Exception) {
                }
                mainHandler.postDelayed({
                    try {
                        gatt.discoverServices()
                    } catch (_: SecurityException) {
                    }
                }, 350L)
            } else {
                val wasConnecting = _linkState.value == BleLinkState.CONNECTING
                val wasConnected = isLinkReady
                val name = _connectedDeviceName.value.ifBlank { "Bike" }
                closeGattInternal()
                _linkState.value = BleLinkState.DISCONNECTED
                _connectedDeviceName.value = ""
                _connectedDeviceAddress.value = ""
                logPacket("RX", "GATT", "DISCONNECTED (status=$status state=$newState)", true)
                emitUiEvent(
                    if (wasConnecting) "Connection failed to $name (GATT $status)"
                    else "Disconnected from $name"
                )
                if (wasConnected) {
                    mainHandler.post {
                        rides.onBikeDisconnected()
                        MotoveynWidgetProvider.requestRefresh(context)
                    }
                } else if (!rides.liveRide.value.isRecording) {
                    context.stopService(Intent(context, BikeBleForegroundService::class.java))
                }
                if (!userRequestedDisconnect && autoConnectEnabled && !savedBikeAddress.isNullOrBlank()) {
                    autoConnectLoopActive = true
                    scheduleNextAutoConnect(RECONNECT_BACKOFF_MS)
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (gatt !== activeGatt) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                logPacket("RX", "GATT", "SERVICE DISCOVERY FAILED (status=$status)", true)
                emitUiEvent("Service discovery failed (status $status)")
                return
            }

            // Dump all exposed GATT services & characteristics (for clock sync / feature discovery)
            gatt.services.forEach { svc ->
                val chars = svc.characteristics.joinToString(", ") { ch ->
                    val p = ch.properties
                    val flags = buildString {
                        if ((p and BluetoothGattCharacteristic.PROPERTY_READ) != 0) append("R")
                        if ((p and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) append("W")
                        if ((p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) append("WN")
                        if ((p and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) append("N")
                        if ((p and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) append("I")
                    }
                    "${ch.uuid.toString().take(8)}[$flags]"
                }
                logPacket("RX", "GATT_SVC", "${svc.uuid.toString().take(8)}: $chars", false)
            }

            val service = gatt.getService(OTC_SERVICE_UUID)
            if (service != null) {
                tbtChar = service.getCharacteristic(TBT_NAV_CHAR_UUID)
                generalChar = service.getCharacteristic(GENERAL_CHAR_UUID)
                missedCallChar = service.getCharacteristic(MISSED_CALL_CHAR_UUID)
                alertsChar = service.getCharacteristic(ALERTS_CHAR_UUID)
                buttonChar = service.getCharacteristic(BUTTON_CONTROL_CHAR_UUID)

                logPacket(
                    "RX",
                    "OTC",
                    "FOUND OTC (TBT=${tbtChar != null} GEN=${generalChar != null} ALT=${alertsChar != null} BTN=${buttonChar != null}) · REQ MTU 256",
                    false
                )

                try {
                    val requested = gatt.requestMtu(256)
                    logPacket("TX", "MTU", "requestMtu(256) -> $requested", false)
                } catch (e: Exception) {
                    logPacket("TX", "MTU", "requestMtu ERR: ${e.message}", true)
                }

                mainHandler.removeCallbacks(mtuFallbackRunnable)
                mainHandler.postDelayed(mtuFallbackRunnable, MTU_FALLBACK_TIMEOUT_MS)
            } else {
                val foundUuids = gatt.services.joinToString(",") { it.uuid.toString().take(8) }
                logPacket("RX", "OTC", "NO OTC SERVICE FOUND (svcs=$foundUuids)", true)
                emitUiEvent("Connected, but OTC cluster service not found")
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (gatt !== activeGatt) return
            logPacket("RX", "MTU", "onMtuChanged mtu=$mtu status=$status", status != BluetoothGatt.GATT_SUCCESS)
            if (status == BluetoothGatt.GATT_SUCCESS) {
                _negotiatedMtu.value = mtu
                onLinkReady("mtu=$mtu")
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            synchronized(gattLock) {
                if (gatt !== activeGatt) return
                mainHandler.removeCallbacks(ctlReadTimeoutWatchdog)
                ctlReadPending = false
            }
            if (status == BluetoothGatt.GATT_SUCCESS && characteristic.uuid == BUTTON_CONTROL_CHAR_UUID) {
                handleControlBytes(value)
            }
            processNextWrite()
        }

        @Deprecated("Deprecated in Android BluetoothGattCallback")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
            val data: ByteArray?
            synchronized(gattLock) {
                if (gatt !== activeGatt) return
                mainHandler.removeCallbacks(ctlReadTimeoutWatchdog)
                ctlReadPending = false
                data = if (status == BluetoothGatt.GATT_SUCCESS && characteristic.uuid == BUTTON_CONTROL_CHAR_UUID) {
                    characteristic.value?.clone()
                } else null
            }
            data?.let { handleControlBytes(it) }
            processNextWrite()
        }

        @Deprecated("Deprecated in Android BluetoothGattCallback")
        @Suppress("DEPRECATION")
        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            synchronized(gattLock) {
                if (gatt !== activeGatt) return
                mainHandler.removeCallbacks(writeTimeoutWatchdog)
                isWriting = false
            }
            if (status != BluetoothGatt.GATT_SUCCESS) {
                logPacket("RX", "WR_ERR", "status=$status on ${characteristic.uuid.toString().take(8)}", true)
            }
            processNextWrite()
        }
    }
}
