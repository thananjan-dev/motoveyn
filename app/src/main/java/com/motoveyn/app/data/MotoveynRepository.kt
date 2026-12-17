package com.motoveyn.app.data

import androidx.core.content.edit
import android.content.Context
import com.motoveyn.app.model.AppSettingsState
import com.motoveyn.app.model.ClusterMode
import com.motoveyn.app.model.CurrencyOption
import com.motoveyn.app.model.FuelEntry
import com.motoveyn.app.model.NavProvider
import com.motoveyn.app.model.ParkingPin
import com.motoveyn.app.model.RecentDestination
import com.motoveyn.app.model.RepairTask
import com.motoveyn.app.model.RideTrip
import com.motoveyn.app.model.ServiceRecord
import com.motoveyn.app.model.ServiceType
import com.motoveyn.app.model.TyrePressureState
import com.motoveyn.app.model.VaultDocument
import org.json.JSONArray
import org.json.JSONObject

/**
 * Real offline-first local persistence backed by SharedPreferences + JSON serialization.
 * Zero mock data: starts clean and persists every user setting, fuel log, repair task, and vault doc.
 */
class MotoveynRepository(context: Context) {

    private val prefs = context.getSharedPreferences("motoveyn_store_v1", Context.MODE_PRIVATE)

    fun loadSettings(): AppSettingsState {
        return AppSettingsState(
            bikeModel = prefs.getString("bikeModel", "Bajaj Pulsar NS200 BS6 (2025)") ?: "Bajaj Pulsar NS200 BS6 (2025)",
            odometerKm = prefs.getInt("odometerKm", 0),
            tankLiters = prefs.getFloat("tankLiters", 12.0f).toDouble(),
            clusterMode = runCatching { ClusterMode.valueOf(prefs.getString("clusterMode", "SEGMENTED_LCD")!!) }.getOrDefault(ClusterMode.SEGMENTED_LCD),
            navProvider = runCatching { NavProvider.valueOf(prefs.getString("navProvider", "GOOGLE_MAPS")!!) }.getOrDefault(NavProvider.GOOGLE_MAPS),
            currency = runCatching { CurrencyOption.valueOf(prefs.getString("currency", "LKR")!!) }.getOrDefault(CurrencyOption.LKR),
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
            baselineWasFull = prefs.getBoolean("baselineWasFull", true),
            lastChainLubeOdoKm = prefs.getInt("lastChainLubeOdoKm", -1),
            lastEngineOilOdoKm = prefs.getInt("lastEngineOilOdoKm", -1),
            lastAirFilterOdoKm = prefs.getInt("lastAirFilterOdoKm", -1)
        )
    }

    fun saveSettings(s: AppSettingsState) {
        prefs.edit {
            putString("bikeModel", s.bikeModel)
            putInt("odometerKm", s.odometerKm)
            putFloat("tankLiters", s.tankLiters.toFloat())
            putString("clusterMode", s.clusterMode.name)
            putString("navProvider", s.navProvider.name)
            putString("currency", s.currency.name)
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
            putBoolean("baselineWasFull", s.baselineWasFull)
            putInt("lastChainLubeOdoKm", s.lastChainLubeOdoKm)
            putInt("lastEngineOilOdoKm", s.lastEngineOilOdoKm)
            putInt("lastAirFilterOdoKm", s.lastAirFilterOdoKm)
        }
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
                    shortCode = o.getString("shortCode"),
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

    fun loadServiceRecords(): List<ServiceRecord> {
        val raw = prefs.getString("service_records_json", null) ?: return emptyList()
        return runCatching {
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
    }

    fun saveServiceRecords(records: List<ServiceRecord>) {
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
        prefs.edit { putString("service_records_json", arr.toString()) }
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

    fun loadRideTrips(): List<RideTrip> {
        val raw = prefs.getString("ride_trips_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                RideTrip(
                    id = o.getString("id"),
                    dateLabel = o.getString("dateLabel"),
                    startMs = o.getLong("startMs"),
                    endMs = o.getLong("endMs"),
                    distanceKm = o.getDouble("distanceKm"),
                    durationMin = o.getInt("durationMin"),
                    avgSpeedKmh = o.getDouble("avgSpeedKmh"),
                    topSpeedKmh = o.getDouble("topSpeedKmh")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveRideTrips(trips: List<RideTrip>) {
        val arr = JSONArray()
        trips.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("dateLabel", t.dateLabel)
                put("startMs", t.startMs)
                put("endMs", t.endMs)
                put("distanceKm", t.distanceKm)
                put("durationMin", t.durationMin)
                put("avgSpeedKmh", t.avgSpeedKmh)
                put("topSpeedKmh", t.topSpeedKmh)
            })
        }
        prefs.edit { putString("ride_trips_json", arr.toString()) }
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

    fun exportAllAsJson(): String {
        return JSONObject().apply {
            put("version", 2)
            put("fuel_json", prefs.getString("fuel_json", "[]"))
            put("service_records_json", prefs.getString("service_records_json", "[]"))
            put("repairs_json", prefs.getString("repairs_json", "[]"))
            put("vault_json", prefs.getString("vault_json", "[]"))
            put("recents_json", prefs.getString("recents_json", "[]"))
            put("ride_trips_json", prefs.getString("ride_trips_json", "[]"))
            put("parking_pin_json", prefs.getString("parking_pin_json", ""))
            put("tyre_front_psi", prefs.getFloat("tyre_front_psi", 25.0f).toDouble())
            put("tyre_rear_psi", prefs.getFloat("tyre_rear_psi", 30.0f).toDouble())
            put("tyre_last_checked_ms", prefs.getLong("tyre_last_checked_ms", 0L))
            put("currency", prefs.getString("currency", "LKR"))
            put("purchaseDate", prefs.getString("purchaseDate", ""))
            put("serviceBaselineKm", prefs.getInt("serviceBaselineKm", -1))
            put("baselineWasFull", prefs.getBoolean("baselineWasFull", true))
            put("odometerKm", prefs.getInt("odometerKm", 0))
        }.toString()
    }

    fun importAllFromJson(jsonStr: String): Boolean {
        return runCatching {
            val o = JSONObject(jsonStr)
            prefs.edit {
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
                val cur = o.optString("currency", "LKR")
                if (cur == "LKR" || cur == "INR") putString("currency", cur)
                if (o.has("purchaseDate")) putString("purchaseDate", o.getString("purchaseDate"))
                putBoolean("bikeSetupComplete", true)
                putInt("serviceBaselineKm", o.optInt("serviceBaselineKm", -1))
                putBoolean("baselineWasFull", o.optBoolean("baselineWasFull", true))
                if (o.has("odometerKm")) putInt("odometerKm", o.getInt("odometerKm"))
            }
            true
        }.getOrDefault(false)
    }
}
