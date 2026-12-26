package com.motoveyn.app.model

import android.app.PendingIntent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

enum class Maneuver(val opcode: Byte, val label: String) {
    UNKNOWN(0, "Check Maps"),
    TURN_LEFT(73, "Turn Left"),
    TURN_RIGHT(74, "Turn Right"),
    TURN_SLIGHT_LEFT(67, "Slight Left"),
    TURN_SLIGHT_RIGHT(68, "Slight Right"),
    TURN_SHARP_LEFT(69, "Sharp Left"),
    TURN_SHARP_RIGHT(70, "Sharp Right"),
    STRAIGHT(71, "Continue Straight"),
    DESTINATION_REACHED(72, "Destination Reached"),
    ROUNDABOUT_RIGHT(78, "Roundabout Right"),
    ROUNDABOUT_LEFT(85, "Roundabout Left"),
    U_TURN_LEFT(79, "U-Turn Left"),
    U_TURN_RIGHT(80, "U-Turn Right"),
    KEEP_RIGHT(88, "Keep Right"),
    KEEP_LEFT(90, "Keep Left"),
}

enum class CurrencyOption(
    val code: String,
    val symbol: String,
    val displayName: String,
    val defaultPetrolPrice: Double,
    val sosNumber: String,
    val ambulanceNumber: String,
    val rsaNumber: String
) {
    LKR("LKR", "Rs.", "Sri Lankan", 394.0, "119", "1990", "1033"),
    INR("INR", "₹", "Indian Rupee", 104.5, "112", "108", "1033");

    fun formatAmount(amount: Double): String {
        return when (this) {
            LKR -> "Rs. ${"%,.0f".format(amount)}"
            INR -> "₹${"%,.0f".format(amount)}"
        }
    }

    fun formatPerKm(value: Double): String {
        return when (this) {
            LKR -> "Rs.${"%.1f".format(value)}"
            INR -> "₹${"%.2f".format(value)}"
        }
    }
}

enum class ClusterMode(val label: String, val subtitle: String) {
    SEGMENTED_LCD("Segmented LCD", "NS200"),
    AUTO_DETECT("Auto-Detect", "BLE Probe"),
    COLOR_TFT("Color TFT", "NS400Z")
}

enum class NavigationShortcut(val label: String) {
    HOME("Home"), WORK("Work");

    companion object {
        fun fromQuery(query: String) = entries.firstOrNull { it.label.equals(query.trim(), true) }
    }
}

enum class NavProvider(val label: String, val packageName: String) {
    GOOGLE_MAPS("Google Maps", "com.google.android.apps.maps"),
    WAZE("Waze", "com.waze")
}

enum class FuelSortMode(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    ODOMETER("Odometer"),
    EXPENSE("Fuel Expense"),
    EFFICIENCY("Fuel Efficiency (km/L)")
}

enum class CallSource { NONE, CELLULAR, WHATSAPP }

data class ActiveCallState(
    val isRinging: Boolean = false,
    val isActive: Boolean = false,
    val callerName: String = "",
    val callerNumber: String = "",
    val source: CallSource = CallSource.NONE,
    val answerIntent: PendingIntent? = null,
    val declineIntent: PendingIntent? = null,
    val isSimulated: Boolean = false
) {
    val hasCall: Boolean get() = isRinging || isActive
    val lcdDisplayName: String
        get() {
            if (callerName.isBlank()) return "IDLE"
            val first = callerName.trim().substringBefore(" ").uppercase().take(10)
            return if (source == CallSource.WHATSAPP) "$first (WA)" else first
        }
}

data class NavigationState(
    val isActive: Boolean = false,
    val maneuver: Maneuver = Maneuver.UNKNOWN,
    val distanceMeters: Int = 0,
    val streetName: String = "",
    val destinationName: String = "",
    val totalDistanceKm: Double = 0.0,
    val etaText: String = "",
    val roundaboutExit: Int = 0,
    val isBlinkingUnder100m: Boolean = false,
    val provider: NavProvider = NavProvider.GOOGLE_MAPS
)

data class MediaState(
    val hasActiveSession: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val sourceApp: String = "",
    val isPlaying: Boolean = false,
    val progress: Float = 0f
)

data class DiscoveredBike(
    val name: String,
    val address: String,
    val rssi: Int,
    val isSaved: Boolean = false,
    val clusterHint: String = "Segmented LCD"
)

internal fun LocalDate.recordLabel(): String = format(DateTimeFormatter.ofPattern("dd MMM yyyy"))

internal fun LocalDate.recordTimestamp(zone: ZoneId = ZoneId.systemDefault()): Long =
    atStartOfDay(zone).toInstant().toEpochMilli()

internal fun formatSosLocationMessage(lat: Double, lon: Double): String {
    val latStr = String.format(Locale.US, "%.6f", lat)
    val lonStr = String.format(Locale.US, "%.6f", lon)
    return "My live GPS location (Motoveyn SOS): https://maps.google.com/?q=$latStr,$lonStr ($latStr, $lonStr)"
}

internal fun recalculateFuelMileage(entries: List<FuelEntry>): List<FuelEntry> {
    if (entries.isEmpty()) return emptyList()
    val sorted = entries.sortedWith(
        compareBy<FuelEntry> { it.odometerKm }
            .thenBy { it.timestampMs }
            .thenBy { it.id }
    )
    val recomputed = HashMap<String, FuelEntry>(sorted.size)
    var prev: FuelEntry? = null
    for (entry in sorted) {
        val delta = if (prev != null && entry.odometerKm > prev.odometerKm) {
            entry.odometerKm - prev.odometerKm
        } else {
            0
        }
        val mpg = if (delta > 0 && entry.liters > 0.0) delta / entry.liters else 0.0
        recomputed[entry.id] = entry.copy(mileageKmPerL = mpg)
        prev = entry
    }
    return entries.map { recomputed[it.id] ?: it }
}

data class FuelEntry(
    val id: String,
    val dateLabel: String,
    val timestampMs: Long,
    val liters: Double,
    val expense: Double,
    val odometerKm: Int,
    val mileageKmPerL: Double,
    val isFullTank: Boolean = true
)

enum class ServiceType(val label: String, val shortCode: String, val defaultIntervalKm: Int) {
    CHAIN_LUBE("Chain Lube", "CL", 500),
    ENGINE_OIL("Engine Oil", "EO", 2500),
    AIR_FILTER("Air Filter", "AF", 10000),
    NORMAL_SERVICE("Normal Service", "NS", 2500),
    FULL_SERVICE("Full Service", "FS", 5000),
    OTHER("Other Service", "SV", 5000)
}

data class ServiceRecord(
    val id: String,
    val type: ServiceType,
    val dateLabel: String,
    val timestampMs: Long,
    val odometerKm: Int,
    val cost: Double,
    val notes: String
) {
    companion object {
        fun logged(
            type: ServiceType,
            date: LocalDate?,
            odometerKm: Int,
            cost: Double,
            notes: String,
            zone: ZoneId = ZoneId.systemDefault()
        ) = ServiceRecord(
            id = UUID.randomUUID().toString(),
            type = type,
            dateLabel = date?.recordLabel() ?: "Date unknown",
            timestampMs = date?.recordTimestamp(zone) ?: 0L,
            odometerKm = odometerKm,
            cost = cost.coerceAtLeast(0.0),
            notes = notes.trim()
        )
    }
}

data class RepairTask(
    val id: String,
    val title: String,
    val subtitle: String,
    val isDone: Boolean = false
)

data class VaultDocument(
    val id: String,
    val title: String,
    val subtitle: String,
    val uriString: String? = null,
    val expiryEpochMs: Long = 0L
) {
    val shortCode: String get() = title.take(2).uppercase().ifBlank { "DC" }

    fun renamed(name: String): VaultDocument {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return this
        return copy(title = trimmed)
    }

    fun extendedExpiryByOneYear(
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val baseDate = if (expiryEpochMs > nowMs) {
            Instant.ofEpochMilli(expiryEpochMs).atZone(zone).toLocalDate()
        } else {
            Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        }
        return baseDate.plusYears(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }
}

data class ParkingPin(
    val lat: Double,
    val lon: Double,
    val timestampMs: Long,
    val label: String = ""
)

data class RideTrip(
    val id: String,
    val dateLabel: String,
    val startMs: Long,
    val endMs: Long,
    val distanceKm: Double,
    val durationMin: Int,
    val avgSpeedKmh: Double,
    val topSpeedKmh: Double
)

data class TyrePressureState(
    val frontPsi: Double = 25.0,
    val rearPsi: Double = 30.0,
    val lastCheckedMs: Long = 0L
)

data class PacketLogEntry(
    val id: Long,
    val direction: String,
    val opcode: String,
    val summary: String,
    val isAccent: Boolean = false
)

data class RecentDestination(
    val id: String,
    val name: String,
    val subtitle: String,
    val isFavorite: Boolean = false
)

data class AppSettingsState(
    val bikeModel: String = "Bajaj Pulsar NS200 BS6 (2025)",
    val odometerKm: Int = 0,
    val tankLiters: Double = 12.0,
    val clusterMode: ClusterMode = ClusterMode.SEGMENTED_LCD,
    val navProvider: NavProvider = NavProvider.GOOGLE_MAPS,
    val currency: CurrencyOption = CurrencyOption.LKR,
    val petrolPriceLkr: Double = CurrencyOption.LKR.defaultPetrolPrice,
    val dynamicMaterialYou: Boolean = true,
    val oledDarkMode: Boolean = false,
    val whatsappCallsEnabled: Boolean = true,
    val cellularCallerIdEnabled: Boolean = true,
    val autoConnectOnIgnition: Boolean = true,
    val proximityBlinkUnder100m: Boolean = true,
    val smsAlertsEnabled: Boolean = true,
    val whatsappAlertsEnabled: Boolean = true,
    val telegramAlertsEnabled: Boolean = false,
    val quietRideMode: Boolean = false,
    val autoRideLoggingEnabled: Boolean = true,
    val autoParkingPinEnabled: Boolean = true,
    val chainLubeKmSince: Int = 0,
    val engineOilKmSince: Int = 0,
    val airFilterKmSince: Int = 0,
    val purchaseDate: String = "",
    val bikeSetupComplete: Boolean = false,
    val serviceBaselineKm: Int = -1,
    val baselineWasFull: Boolean = true,
    val manualBaseline: Boolean = false,
    val lastChainLubeOdoKm: Int = -1,
    val lastEngineOilOdoKm: Int = -1,
    val lastAirFilterOdoKm: Int = -1,
    val fuelBaselineBars: Int = -1,
    val fuelBaselineLiters: Double = -1.0,
    val fuelBaselineOdoKm: Int = -1,
    val fuelBaselineSyncedByRefuel: Boolean = false
)
