package com.motoveyn.app.data

import android.content.Context
import com.motoveyn.app.model.AppSettingsState
import com.motoveyn.app.model.ClusterMode
import com.motoveyn.app.model.CurrencyOption
import com.motoveyn.app.model.FuelEntry
import com.motoveyn.app.model.NavProvider
import com.motoveyn.app.model.RecentDestination
import com.motoveyn.app.model.RepairTask
import com.motoveyn.app.model.ServiceRecord
import com.motoveyn.app.model.ServiceType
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
            chainLubeKmSince = prefs.getInt("chainLubeKmSince", 0),
            engineOilKmSince = prefs.getInt("engineOilKmSince", 0),
            airFilterKmSince = prefs.getInt("airFilterKmSince", 0),
            lastChainLubeOdoKm = prefs.getInt("lastChainLubeOdoKm", -1),
            lastEngineOilOdoKm = prefs.getInt("lastEngineOilOdoKm", -1),
            lastAirFilterOdoKm = prefs.getInt("lastAirFilterOdoKm", -1)
        )
    }

    fun saveSettings(s: AppSettingsState) {
        prefs.edit()
            .putString("bikeModel", s.bikeModel)
            .putInt("odometerKm", s.odometerKm)
            .putFloat("tankLiters", s.tankLiters.toFloat())
            .putString("clusterMode", s.clusterMode.name)
            .putString("navProvider", s.navProvider.name)
            .putString("currency", s.currency.name)
            .putBoolean("dynamicMaterialYou", s.dynamicMaterialYou)
            .putBoolean("oledDarkMode", s.oledDarkMode)
            .putBoolean("whatsappCallsEnabled", s.whatsappCallsEnabled)
            .putBoolean("cellularCallerIdEnabled", s.cellularCallerIdEnabled)
            .putBoolean("autoConnectOnIgnition", s.autoConnectOnIgnition)
            .putBoolean("proximityBlinkUnder100m", s.proximityBlinkUnder100m)
            .putInt("chainLubeKmSince", s.chainLubeKmSince)
            .putInt("engineOilKmSince", s.engineOilKmSince)
            .putInt("airFilterKmSince", s.airFilterKmSince)
            .putInt("lastChainLubeOdoKm", s.lastChainLubeOdoKm)
            .putInt("lastEngineOilOdoKm", s.lastEngineOilOdoKm)
            .putInt("lastAirFilterOdoKm", s.lastAirFilterOdoKm)
            .apply()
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
        prefs.edit().putString("fuel_json", arr.toString()).apply()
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
        prefs.edit().putString("repairs_json", arr.toString()).apply()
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
                    uriString = o.optString("uriString").takeIf { it.isNotBlank() }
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
            })
        }
        prefs.edit().putString("vault_json", arr.toString()).apply()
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
        prefs.edit().putString("recents_json", arr.toString()).apply()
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
        prefs.edit().putString("service_records_json", arr.toString()).apply()
    }

    fun exportAllAsJson(): String {
        return JSONObject().apply {
            put("version", 1)
            put("fuel_json", prefs.getString("fuel_json", "[]"))
            put("service_records_json", prefs.getString("service_records_json", "[]"))
            put("repairs_json", prefs.getString("repairs_json", "[]"))
            put("vault_json", prefs.getString("vault_json", "[]"))
            put("recents_json", prefs.getString("recents_json", "[]"))
            put("currency", prefs.getString("currency", "LKR"))
            put("odometerKm", prefs.getInt("odometerKm", 0))
        }.toString()
    }
}
