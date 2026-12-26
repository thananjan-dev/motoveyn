package com.motoveyn.app.model

import kotlin.math.roundToInt

const val NS200_FUEL_BAR_COUNT = 8
const val NS200_RESERVE_MIN_LITERS = 3.0
const val DEFAULT_NS200_MILEAGE_KM_PER_L = 42.0

data class FuelGaugeEstimate(
    val hasBaseline: Boolean,
    val bars: Int,
    val remainingLiters: Double,
    val dteKm: Int,
    val effectiveMileageKmPerL: Double,
    val usesRealMileage: Boolean,
    val isReserve: Boolean,
    val isFreshlySynced: Boolean,
    val syncedByRefuel: Boolean,
    val kmSinceAnchor: Int,
    val anchorOdoKm: Int
)

fun litersForBars(bars: Int, tankLiters: Double = 12.0): Double {
    val tank = tankLiters.coerceAtLeast(1.0)
    val clamped = bars.coerceIn(0, NS200_FUEL_BAR_COUNT)
    return tank * (clamped.toDouble() / NS200_FUEL_BAR_COUNT.toDouble())
}

fun barsForLiters(liters: Double, tankLiters: Double = 12.0): Int {
    val tank = tankLiters.coerceAtLeast(1.0)
    val clamped = liters.coerceIn(0.0, tank)
    if (clamped <= 0.05) return 0
    return ((clamped / tank) * NS200_FUEL_BAR_COUNT)
        .roundToInt()
        .coerceIn(1, NS200_FUEL_BAR_COUNT)
}

fun averageFuelMileage(entries: List<FuelEntry>): Double {
    val valid = entries.filter { it.mileageKmPerL > 0.0 && it.mileageKmPerL.isFinite() }
    return if (valid.isNotEmpty()) valid.map { it.mileageKmPerL }.average() else 0.0
}

fun estimateFuelGauge(
    settings: AppSettingsState,
    entries: List<FuelEntry>
): FuelGaugeEstimate {
    val tank = settings.tankLiters.coerceAtLeast(1.0)
    val realAvg = averageFuelMileage(entries)
    val usesRealMileage = realAvg > 0.0
    val effectiveMpg = if (usesRealMileage) realAvg else DEFAULT_NS200_MILEAGE_KM_PER_L

    val hasExplicitBars = settings.fuelBaselineBars in 0..NS200_FUEL_BAR_COUNT
    val hasExplicitLiters = settings.fuelBaselineLiters >= 0.0 && settings.fuelBaselineLiters.isFinite()
    val hasExplicitBaseline = hasExplicitBars || hasExplicitLiters

    val anchorLiters: Double
    val anchorOdoKm: Int
    val syncedByRefuel: Boolean
    val explicitBarsWhenFresh: Int?

    if (hasExplicitBaseline) {
        anchorLiters = if (hasExplicitLiters) {
            settings.fuelBaselineLiters.coerceIn(0.0, tank)
        } else {
            litersForBars(settings.fuelBaselineBars, tank)
        }
        anchorOdoKm = if (settings.fuelBaselineOdoKm >= 0) settings.fuelBaselineOdoKm else settings.odometerKm
        syncedByRefuel = settings.fuelBaselineSyncedByRefuel
        explicitBarsWhenFresh = if (hasExplicitBars) settings.fuelBaselineBars else null
    } else {
        val latestFull = entries
            .filter { it.isFullTank && it.odometerKm >= 0 }
            .maxWithOrNull(compareBy<FuelEntry> { it.odometerKm }.thenBy { it.timestampMs })
        if (latestFull == null) {
            return FuelGaugeEstimate(
                hasBaseline = false,
                bars = 0,
                remainingLiters = 0.0,
                dteKm = 0,
                effectiveMileageKmPerL = effectiveMpg,
                usesRealMileage = usesRealMileage,
                isReserve = false,
                isFreshlySynced = false,
                syncedByRefuel = false,
                kmSinceAnchor = 0,
                anchorOdoKm = -1
            )
        }
        anchorLiters = tank
        anchorOdoKm = latestFull.odometerKm
        syncedByRefuel = true
        explicitBarsWhenFresh = NS200_FUEL_BAR_COUNT
    }

    val kmSince = (settings.odometerKm - anchorOdoKm).coerceAtLeast(0)
    val remaining = (anchorLiters - (kmSince.toDouble() / effectiveMpg)).coerceIn(0.0, tank)
    val bars = if (kmSince == 0 && explicitBarsWhenFresh != null && !hasExplicitLiters) {
        explicitBarsWhenFresh.coerceIn(0, NS200_FUEL_BAR_COUNT)
    } else {
        barsForLiters(remaining, tank)
    }
    val dteKm = (remaining * effectiveMpg).roundToInt().coerceAtLeast(0)

    return FuelGaugeEstimate(
        hasBaseline = true,
        bars = bars,
        remainingLiters = remaining,
        dteKm = dteKm,
        effectiveMileageKmPerL = effectiveMpg,
        usesRealMileage = usesRealMileage,
        isReserve = bars <= 1,
        isFreshlySynced = kmSince == 0,
        syncedByRefuel = syncedByRefuel,
        kmSinceAnchor = kmSince,
        anchorOdoKm = anchorOdoKm
    )
}

fun applyFuelBarBaseline(
    settings: AppSettingsState,
    bars: Int,
    syncedByRefuel: Boolean = false
): AppSettingsState {
    val clamped = bars.coerceIn(0, NS200_FUEL_BAR_COUNT)
    return settings.copy(
        fuelBaselineBars = clamped,
        fuelBaselineLiters = -1.0,
        fuelBaselineOdoKm = settings.odometerKm.coerceAtLeast(0),
        fuelBaselineSyncedByRefuel = syncedByRefuel
    )
}

fun applyFuelLitersBaseline(
    settings: AppSettingsState,
    liters: Double,
    syncedByRefuel: Boolean = false
): AppSettingsState {
    val tank = settings.tankLiters.coerceAtLeast(1.0)
    val clamped = liters.coerceIn(0.0, tank)
    return settings.copy(
        fuelBaselineBars = barsForLiters(clamped, tank),
        fuelBaselineLiters = clamped,
        fuelBaselineOdoKm = settings.odometerKm.coerceAtLeast(0),
        fuelBaselineSyncedByRefuel = syncedByRefuel
    )
}

fun applyRefuelToSettings(
    settings: AppSettingsState,
    existingEntries: List<FuelEntry>,
    litersAdded: Double,
    refuelOdoKm: Int,
    isFullTank: Boolean
): AppSettingsState {
    // Backdated refuels must not overwrite today's active tank gauge.
    if (refuelOdoKm < settings.odometerKm) {
        return settings
    }
    val tank = settings.tankLiters.coerceAtLeast(1.0)
    return if (isFullTank) {
        settings.copy(
            odometerKm = maxOf(settings.odometerKm, refuelOdoKm),
            fuelBaselineBars = NS200_FUEL_BAR_COUNT,
            fuelBaselineLiters = -1.0,
            fuelBaselineOdoKm = refuelOdoKm,
            fuelBaselineSyncedByRefuel = true
        )
    } else {
        val currentAtRefuel = estimateFuelGauge(
            settings.copy(odometerKm = maxOf(settings.odometerKm, refuelOdoKm)),
            existingEntries
        )
        val baseLiters = if (currentAtRefuel.hasBaseline) currentAtRefuel.remainingLiters else 0.0
        val nextLiters = (baseLiters + litersAdded.coerceAtLeast(0.0)).coerceIn(0.0, tank)
        settings.copy(
            odometerKm = maxOf(settings.odometerKm, refuelOdoKm),
            fuelBaselineBars = barsForLiters(nextLiters, tank),
            fuelBaselineLiters = nextLiters,
            fuelBaselineOdoKm = refuelOdoKm,
            fuelBaselineSyncedByRefuel = true
        )
    }
}
