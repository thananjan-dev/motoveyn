package com.motoveyn.app.data

import androidx.core.content.edit
import android.content.Context
import android.content.SharedPreferences
import com.motoveyn.app.model.AppSettingsState
import com.motoveyn.app.model.ClusterMode
import com.motoveyn.app.model.CurrencyOption
import com.motoveyn.app.model.FuelEntry
import com.motoveyn.app.model.NavProvider
import com.motoveyn.app.model.NavigationShortcut
import com.motoveyn.app.model.ParkingPin
import com.motoveyn.app.model.RecentDestination
import com.motoveyn.app.model.RepairTask
import com.motoveyn.app.model.RideTrip
import com.motoveyn.app.model.ServiceRecord
import com.motoveyn.app.model.ServiceType
import com.motoveyn.app.model.TyrePressureState
import com.motoveyn.app.model.VaultDocument
import com.motoveyn.app.model.recalculateMaintenance
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

/**
 * Real offline-first local persistence backed by SharedPreferences + JSON serialization.
 * Zero mock data: starts clean and persists every user setting, fuel log, repair task, and vault doc.
 */
class MotoveynRepository(context: Context) {
    private val ownProvider = "${context.packageName}.fileprovider"

    private val prefs = context.getSharedPreferences("motoveyn_store_v1", Context.MODE_PRIVATE)

    fun registerPrefsListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterPrefsListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun shortcutAddress(shortcut: NavigationShortcut): String =
        prefs.getString("shortcut_${shortcut.name}", null).orEmpty()

    fun saveShortcut(shortcut: NavigationShortcut, address: String) {
        val value = address.trim()
        require(NavigationShortcut.fromQuery(value) == null)
        prefs.edit { putString("shortcut_${shortcut.name}", value.ifBlank { null }) }
    }

    fun loadSettings(): AppSettingsState {
        return AppSettingsState(
            bikeModel = prefs.getString("bikeModel", "Bajaj Pulsar NS200 BS6 (2025)") ?: "Bajaj Pulsar NS200 BS6 (2025)",
            odometerKm = prefs.getInt("odometerKm", 0),
            tankLiters = prefs.getFloat("tankLiters", 12.0f).toDouble(),
            clusterMode = runCatching { ClusterMode.valueOf(prefs.getString("clusterMode", "SEGMENTED_LCD")!!) }.getOrDefault(ClusterMode.SEGMENTED_LCD),
            navProvider = runCatching { NavProvider.valueOf(prefs.getString("navProvider", "GOOGLE_MAPS")!!) }.getOrDefault(NavProvider.GOOGLE_MAPS),
            currency = runCatching { CurrencyOption.valueOf(prefs.getString("currency", "LKR")!!) }.getOrDefault(CurrencyOption.LKR),
            petrolPriceLkr = prefs.getFloat("petrolPriceLkr", CurrencyOption.LKR.defaultPetrolPrice.toFloat()).toDouble(),
            dynamicMaterialYou = prefs.getBoolean("dynamicMaterialYou", true),
            oledDarkMode = prefs.getBoolean("oledDarkMode", false),
            whatsappCallsEnabled = prefs.getBoolean("whatsappCallsEnabled", true),
            cellularCallerIdEnabled = prefs.getBoolean("cellularCallerIdEnabled", true),
            autoConnectOnIgnition = prefs.getBoolean("autoConnectOnIgnition", true),
            proximityBlinkUnder100m = prefs.getBoolean("proximityBlinkUnder100m", true),
            smsAlertsEnabled = prefs.getBoolean("smsAlertsEnabled", true),
            whatsappAlertsEnabled = prefs.getBoolean("whatsappAlertsEnabled", true),
            telegramAlertsEnabled = prefs.getBoolean("telegramAlertsEnabled", false),
            quietRideMode = prefs.getBoolean("quietRideMode", false),
            autoRideLoggingEnabled = prefs.getBoolean("autoRideLoggingEnabled", true),
            autoParkingPinEnabled = prefs.getBoolean("autoParkingPinEnabled", true),
            chainLubeKmSince = prefs.getInt("chainLubeKmSince", 0),
            engineOilKmSince = prefs.getInt("engineOilKmSince", 0),
            airFilterKmSince = prefs.getInt("airFilterKmSince", 0),
            purchaseDate = prefs.getString("purchaseDate", "").orEmpty(),
            // Existing installations can open setup from Garage without a first-run interruption.
            bikeSetupComplete = prefs.getBoolean("bikeSetupComplete", prefs.all.isNotEmpty()),
            serviceBaselineKm = prefs.getInt("serviceBaselineKm", -1),
            manualBaseline = prefs.getBoolean("manualBaseline", false),
            baselineWasFull = prefs.getBoolean("baselineWasFull", true),
            lastChainLubeOdoKm = prefs.getInt("lastChainLubeOdoKm", -1),
            lastEngineOilOdoKm = prefs.getInt("lastEngineOilOdoKm", -1),
            lastAirFilterOdoKm = prefs.getInt("lastAirFilterOdoKm", -1),
            fuelBaselineBars = prefs.getInt("fuelBaselineBars", -1),
            fuelBaselineLiters = prefs.getFloat("fuelBaselineLiters", -1.0f).toDouble(),
            fuelBaselineOdoKm = prefs.getInt("fuelBaselineOdoKm", -1),
            fuelBaselineSyncedByRefuel = prefs.getBoolean("fuelBaselineSyncedByRefuel", false)
        )
    }

    fun saveSettings(s: AppSettingsState) {
        prefs.edit { writeSettings(s) }
    }

    private fun android.content.SharedPreferences.Editor.writeSettings(s: AppSettingsState) {
        putString("bikeModel", s.bikeModel)
        putInt("odometerKm", s.odometerKm)
        putFloat("tankLiters", s.tankLiters.toFloat())
        putString("clusterMode", s.clusterMode.name)
        putString("navProvider", s.navProvider.name)
        putString("currency", s.currency.name)
        putFloat("petrolPriceLkr", s.petrolPriceLkr.toFloat())
        putBoolean("dynamicMaterialYou", s.dynamicMaterialYou)
        putBoolean("oledDarkMode", s.oledDarkMode)
        putBoolean("whatsappCallsEnabled", s.whatsappCallsEnabled)
        putBoolean("cellularCallerIdEnabled", s.cellularCallerIdEnabled)
        putBoolean("autoConnectOnIgnition", s.autoConnectOnIgnition)
        putBoolean("proximityBlinkUnder100m", s.proximityBlinkUnder100m)
        putBoolean("smsAlertsEnabled", s.smsAlertsEnabled)
        putBoolean("whatsappAlertsEnabled", s.whatsappAlertsEnabled)
        putBoolean("telegramAlertsEnabled", s.telegramAlertsEnabled)
        putBoolean("quietRideMode", s.quietRideMode)
        putBoolean("autoRideLoggingEnabled", s.autoRideLoggingEnabled)
        putBoolean("autoParkingPinEnabled", s.autoParkingPinEnabled)
        putInt("chainLubeKmSince", s.chainLubeKmSince)
        putInt("engineOilKmSince", s.engineOilKmSince)
        putInt("airFilterKmSince", s.airFilterKmSince)
        putString("purchaseDate", s.purchaseDate)
        putBoolean("bikeSetupComplete", s.bikeSetupComplete)
        putInt("serviceBaselineKm", s.serviceBaselineKm)
        putBoolean("manualBaseline", s.manualBaseline)
        putBoolean("baselineWasFull", s.baselineWasFull)
        putInt("lastChainLubeOdoKm", s.lastChainLubeOdoKm)
        putInt("lastEngineOilOdoKm", s.lastEngineOilOdoKm)
        putInt("lastAirFilterOdoKm", s.lastAirFilterOdoKm)
        putInt("fuelBaselineBars", s.fuelBaselineBars)
        putFloat("fuelBaselineLiters", s.fuelBaselineLiters.toFloat())
        putInt("fuelBaselineOdoKm", s.fuelBaselineOdoKm)
        putBoolean("fuelBaselineSyncedByRefuel", s.fuelBaselineSyncedByRefuel)
    }

    fun loadFuelEntries(): List<FuelEntry> {
        val raw = prefs.getString("fuel_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                FuelEntry(
                    id = o.getString("id"),
                    dateLabel = o.getString("dateLabel"),
                    timestampMs = o.getLong("timestampMs"),
                    liters = o.getDouble("liters"),
                    expense = o.getDouble("expense"),
                    odometerKm = o.getInt("odometerKm"),
                    mileageKmPerL = o.getDouble("mileageKmPerL"),
                    isFullTank = o.optBoolean("isFullTank", true)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveFuelEntries(entries: List<FuelEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("dateLabel", e.dateLabel)
                put("timestampMs", e.timestampMs)
                put("liters", e.liters)
                put("expense", e.expense)
                put("odometerKm", e.odometerKm)
                put("mileageKmPerL", e.mileageKmPerL)
                put("isFullTank", e.isFullTank)
            })
        }
        prefs.edit { putString("fuel_json", arr.toString()) }
    }

    fun loadRepairTasks(): List<RepairTask> {
        val raw = prefs.getString("repairs_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                RepairTask(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    subtitle = o.getString("subtitle"),
                    isDone = o.getBoolean("isDone")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveRepairTasks(tasks: List<RepairTask>) {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("subtitle", t.subtitle)
                put("isDone", t.isDone)
            })
        }
        prefs.edit { putString("repairs_json", arr.toString()) }
    }

    fun loadVaultDocs(): List<VaultDocument> {
        val raw = prefs.getString("vault_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                VaultDocument(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    subtitle = o.getString("subtitle"),
                    uriString = o.optString("uriString").takeIf { it.isNotBlank() },
                    expiryEpochMs = o.optLong("expiryEpochMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveVaultDocs(docs: List<VaultDocument>) {
        val arr = JSONArray()
        docs.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("shortCode", d.shortCode)
                put("title", d.title)
                put("subtitle", d.subtitle)
                put("uriString", d.uriString ?: "")
                put("expiryEpochMs", d.expiryEpochMs)
            })
        }
        prefs.edit { putString("vault_json", arr.toString()) }
    }

    fun loadRecentDestinations(): List<RecentDestination> {
        val raw = prefs.getString("recents_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                RecentDestination(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    subtitle = o.getString("subtitle"),
                    isFavorite = o.optBoolean("isFavorite", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveRecentDestinations(list: List<RecentDestination>) {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("name", d.name)
                put("subtitle", d.subtitle)
                put("isFavorite", d.isFavorite)
            })
        }
        prefs.edit { putString("recents_json", arr.toString()) }
    }

    private fun parseServiceRecordsJson(raw: String): List<ServiceRecord> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ServiceRecord(
                id = o.getString("id"),
                type = runCatching { ServiceType.valueOf(o.getString("type")) }.getOrDefault(ServiceType.OTHER),
                dateLabel = o.getString("dateLabel"),
                timestampMs = o.getLong("timestampMs"),
                odometerKm = o.getInt("odometerKm"),
                cost = o.optDouble("cost", 0.0),
                notes = o.optString("notes", "")
            )
        }
    }.getOrDefault(emptyList())

    fun loadServiceRecords(): List<ServiceRecord> {
        val raw = prefs.getString("service_records_json", null) ?: return emptyList()
        return parseServiceRecordsJson(raw)
    }

    fun saveServiceRecords(records: List<ServiceRecord>, settings: AppSettingsState) {
        val arr = JSONArray()
        records.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("type", r.type.name)
                put("dateLabel", r.dateLabel)
                put("timestampMs", r.timestampMs)
                put("odometerKm", r.odometerKm)
                put("cost", r.cost)
                put("notes", r.notes)
            })
        }
        prefs.edit {
            putString("service_records_json", arr.toString())
            writeSettings(settings)
        }
    }

    fun loadParkingPin(): ParkingPin? {
        val raw = prefs.getString("parking_pin_json", null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            ParkingPin(
                lat = o.getDouble("lat"),
                lon = o.getDouble("lon"),
                timestampMs = o.getLong("timestampMs"),
                label = o.optString("label", "")
            )
        }.getOrNull()
    }

    fun saveParkingPin(pin: ParkingPin?) {
        if (pin == null) {
            prefs.edit { remove("parking_pin_json") }
            return
        }
        val o = JSONObject().apply {
            put("lat", pin.lat)
            put("lon", pin.lon)
            put("timestampMs", pin.timestampMs)
            put("label", pin.label)
        }
        prefs.edit { putString("parking_pin_json", o.toString()) }
    }

    private fun RideTrip.json() = JSONObject().apply {
        put("id", id)
        put("dateLabel", dateLabel)
        put("startMs", startMs)
        put("endMs", endMs)
        put("distanceKm", distanceKm)
        put("durationMin", durationMin)
        put("avgSpeedKmh", avgSpeedKmh)
        put("topSpeedKmh", topSpeedKmh)
    }

    private fun JSONObject.trip() = RideTrip(
        getString("id"), getString("dateLabel"), getLong("startMs"), getLong("endMs"),
        getDouble("distanceKm"), getInt("durationMin"), getDouble("avgSpeedKmh"), getDouble("topSpeedKmh")
    )

    fun loadRideTrips(): List<RideTrip> = runCatching {
        val arr = JSONArray(prefs.getString("ride_trips_json", "[]"))
        (0 until arr.length()).map { arr.getJSONObject(it).trip() }
    }.getOrDefault(emptyList())

    private fun encodeTrips(trips: List<RideTrip>) = JSONArray().apply {
        trips.forEach { put(it.json()) }
    }.toString()

    fun saveRideTrips(trips: List<RideTrip>) {
        prefs.edit { putString("ride_trips_json", encodeTrips(trips)) }
    }

    fun checkpoint(trip: RideTrip) {
        prefs.edit { putString("pending_ride", trip.json().toString()) }
    }

    fun pendingRide(): RideTrip? = prefs.getString("pending_ride", null)?.let {
        runCatching { JSONObject(it).trip() }.getOrNull()
    }

    // Retire the checkpoint, update maintenance and add the ride in one preferences transaction.
    fun completeRide(trip: RideTrip): List<RideTrip> {
        val trips = loadRideTrips()
        if (trips.any { it.id == trip.id }) {
            prefs.edit { remove("pending_ride") }
            return trips
        }
        val updated = (listOf(trip) + trips).take(50)
        val settings = loadSettings()
        val km = trip.distanceKm + prefs.getFloat("ride_km_remainder", 0f)
        val added = km.roundToInt().coerceAtLeast(0)
        val next = recalculateMaintenance(settings.copy(odometerKm = settings.odometerKm + added), loadServiceRecords())
        prefs.edit {
            remove("pending_ride")
            putString("ride_trips_json", encodeTrips(updated))
            putFloat("ride_km_remainder", (km - added).toFloat())
            writeSettings(next)
        }
        return updated
    }

    fun loadTyrePressure(): TyrePressureState {
        return TyrePressureState(
            frontPsi = prefs.getFloat("tyre_front_psi", 25.0f).toDouble(),
            rearPsi = prefs.getFloat("tyre_rear_psi", 30.0f).toDouble(),
            lastCheckedMs = prefs.getLong("tyre_last_checked_ms", 0L)
        )
    }

    fun saveTyrePressure(tp: TyrePressureState) {
        prefs.edit {
            putFloat("tyre_front_psi", tp.frontPsi.toFloat())
            putFloat("tyre_rear_psi", tp.rearPsi.toFloat())
            putLong("tyre_last_checked_ms", tp.lastCheckedMs)
        }
    }

    fun importAllFromJson(jsonStr: String): Boolean {
        return runCatching {
            val o = JSONObject(jsonStr)
            require(o.optInt("version", 1) in 1..2)
            require(o.has("vault_json") || o.has("fuel_json") || o.has("odometerKm"))
            if (o.has("vault_json")) {
                val docs = JSONArray(o.getString("vault_json"))
                for (i in 0 until docs.length()) {
                    val uri = android.net.Uri.parse(docs.getJSONObject(i).optString("uriString"))
                    require(uri == android.net.Uri.EMPTY || (uri.scheme == "content" &&
                        uri.authority != ownProvider))
                }
            }
            val serviceRecords = if (o.has("service_records_json")) {
                parseServiceRecordsJson(o.getString("service_records_json"))
            } else {
                emptyList()
            }
            val cur = o.optString("currency", "LKR")
            val currency = if (cur == "LKR" || cur == "INR") CurrencyOption.valueOf(cur) else CurrencyOption.LKR
            val baseSettings = AppSettingsState(
                odometerKm = if (o.has("odometerKm")) o.getInt("odometerKm") else 0,
                currency = currency,
                petrolPriceLkr = currency.defaultPetrolPrice,
                purchaseDate = if (o.has("purchaseDate")) o.getString("purchaseDate") else "",
                bikeSetupComplete = true,
                serviceBaselineKm = o.optInt("serviceBaselineKm", -1),
                manualBaseline = false,
                baselineWasFull = o.optBoolean("baselineWasFull", true),
                lastChainLubeOdoKm = -1,
                lastEngineOilOdoKm = -1,
                lastAirFilterOdoKm = -1,
                fuelBaselineBars = o.optInt("fuelBaselineBars", -1),
                fuelBaselineLiters = o.optDouble("fuelBaselineLiters", -1.0).takeIf { it.isFinite() } ?: -1.0,
                fuelBaselineOdoKm = o.optInt("fuelBaselineOdoKm", -1),
                fuelBaselineSyncedByRefuel = o.optBoolean("fuelBaselineSyncedByRefuel", false)
            )
            val recalculated = recalculateMaintenance(baseSettings, serviceRecords)
            prefs.edit(commit = true) {
                clear()
                writeSettings(recalculated)
                if (o.has("fuel_json")) putString("fuel_json", o.getString("fuel_json"))
                if (o.has("service_records_json")) putString("service_records_json", o.getString("service_records_json"))
                if (o.has("repairs_json")) putString("repairs_json", o.getString("repairs_json"))
                if (o.has("vault_json")) putString("vault_json", o.getString("vault_json"))
                if (o.has("recents_json")) putString("recents_json", o.getString("recents_json"))
                if (o.has("ride_trips_json")) putString("ride_trips_json", o.getString("ride_trips_json"))
                val pin = o.optString("parking_pin_json", "")
                if (pin.isNotBlank()) putString("parking_pin_json", pin)
                if (o.has("tyre_front_psi")) putFloat("tyre_front_psi", o.getDouble("tyre_front_psi").toFloat())
                if (o.has("tyre_rear_psi")) putFloat("tyre_rear_psi", o.getDouble("tyre_rear_psi").toFloat())
                if (o.has("tyre_last_checked_ms")) putLong("tyre_last_checked_ms", o.getLong("tyre_last_checked_ms"))
            }
            true
        }.getOrDefault(false)
    }
}
