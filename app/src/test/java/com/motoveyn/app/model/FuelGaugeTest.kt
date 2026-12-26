package com.motoveyn.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelGaugeTest {

    @Test fun engineOilIntervalMatchesDpmc2500Km() {
        assertEquals(2500, ServiceType.ENGINE_OIL.defaultIntervalKm)
    }

    @Test fun litersAndBarsBoundaries() {
        assertEquals(0.0, litersForBars(0, 12.0), 0.0001)
        assertEquals(1.5, litersForBars(1, 12.0), 0.0001)
        assertEquals(7.5, litersForBars(5, 12.0), 0.0001)
        assertEquals(12.0, litersForBars(8, 12.0), 0.0001)
        assertEquals(12.0, litersForBars(12, 12.0), 0.0001)

        assertEquals(0, barsForLiters(0.0, 12.0))
        assertEquals(0, barsForLiters(0.05, 12.0))
        assertEquals(1, barsForLiters(0.3, 12.0))
        assertEquals(1, barsForLiters(1.5, 12.0))
        assertEquals(5, barsForLiters(7.5, 12.0))
        assertEquals(8, barsForLiters(12.0, 12.0))
    }

    @Test fun emptyStateWhenNoBaselineAndNoRefuels() {
        val est = estimateFuelGauge(AppSettingsState(odometerKm = 1500), emptyList())
        assertFalse(est.hasBaseline)
        assertEquals(0, est.bars)
        assertEquals(0.0, est.remainingLiters, 0.0001)
        assertEquals(0, est.dteKm)
        assertFalse(est.isReserve)
    }

    @Test fun upgradeContinuityDerivesBaselineFromLatestFullTankEntry() {
        val entries = listOf(
            FuelEntry("1", "01 Jan 2026", 1000L, 10.0, 3940.0, 10_000, 0.0, isFullTank = true),
            FuelEntry("2", "10 Jan 2026", 2000L, 8.0, 3152.0, 10_320, 40.0, isFullTank = true)
        )
        val settings = AppSettingsState(odometerKm = 10_480)
        val est = estimateFuelGauge(settings, entries)
        assertTrue(est.hasBaseline)
        assertTrue(est.usesRealMileage)
        assertEquals(40.0, est.effectiveMileageKmPerL, 0.0001)
        assertEquals(160, est.kmSinceAnchor)
        // 160 km / 40 km/L = 4.0 L consumed -> 8.0 L remaining (~5 bars)
        assertEquals(8.0, est.remainingLiters, 0.0001)
        assertEquals(5, est.bars)
        assertEquals(320, est.dteKm)
        assertFalse(est.isFreshlySynced)
        assertFalse(est.isReserve)
    }

    @Test fun explicitBarBaselineAndReserveThreshold() {
        val base = applyFuelBarBaseline(AppSettingsState(odometerKm = 5000), bars = 5)
        val fresh = estimateFuelGauge(base, emptyList())
        assertTrue(fresh.hasBaseline)
        assertTrue(fresh.isFreshlySynced)
        assertFalse(fresh.syncedByRefuel)
        assertEquals(5, fresh.bars)
        assertEquals(7.5, fresh.remainingLiters, 0.0001)
        assertFalse(fresh.isReserve)

        val twoBars = estimateFuelGauge(applyFuelBarBaseline(base, bars = 2), emptyList())
        assertEquals(2, twoBars.bars)
        assertFalse(twoBars.isReserve)

        val oneBar = estimateFuelGauge(applyFuelBarBaseline(base, bars = 1), emptyList())
        assertEquals(1, oneBar.bars)
        assertTrue(oneBar.isReserve)

        val zeroBars = estimateFuelGauge(applyFuelBarBaseline(base, bars = 0), emptyList())
        assertEquals(0, zeroBars.bars)
        assertTrue(zeroBars.isReserve)
    }

    @Test fun exactLitersBaselineOverridesBarsWhenFresh() {
        val base = applyFuelLitersBaseline(AppSettingsState(odometerKm = 4000), liters = 6.2)
        val est = estimateFuelGauge(base, emptyList())
        assertTrue(est.hasBaseline)
        assertEquals(6.2, est.remainingLiters, 0.0001)
        assertEquals(barsForLiters(6.2, 12.0), est.bars)
    }

    @Test fun fullTankRefuelAutoSyncsToEightBars() {
        val low = applyFuelBarBaseline(AppSettingsState(odometerKm = 8000), bars = 2)
        val synced = applyRefuelToSettings(
            settings = low,
            existingEntries = emptyList(),
            litersAdded = 9.0,
            refuelOdoKm = 8000,
            isFullTank = true
        )
        val est = estimateFuelGauge(synced, emptyList())
        assertEquals(8, est.bars)
        assertEquals(12.0, est.remainingLiters, 0.0001)
        assertTrue(est.isFreshlySynced)
        assertTrue(est.syncedByRefuel)
    }

    @Test fun partialFillAddsLitersAndClampsToTankCapacity() {
        val start = applyFuelBarBaseline(AppSettingsState(odometerKm = 9000), bars = 2) // 3.0 L
        val partial = applyRefuelToSettings(
            settings = start,
            existingEntries = emptyList(),
            litersAdded = 4.5,
            refuelOdoKm = 9000,
            isFullTank = false
        )
        val est = estimateFuelGauge(partial, emptyList())
        assertEquals(7.5, est.remainingLiters, 0.0001)
        assertEquals(5, est.bars)
        assertTrue(est.syncedByRefuel)

        val clamped = applyRefuelToSettings(
            settings = start,
            existingEntries = emptyList(),
            litersAdded = 20.0,
            refuelOdoKm = 9000,
            isFullTank = false
        )
        assertEquals(12.0, estimateFuelGauge(clamped, emptyList()).remainingLiters, 0.0001)
    }

    @Test fun backdatedRefuelDoesNotOverwriteCurrentFuelGauge() {
        val today = applyFuelBarBaseline(AppSettingsState(odometerKm = 12_000), bars = 3)
        val afterPastFill = applyRefuelToSettings(
            settings = today,
            existingEntries = emptyList(),
            litersAdded = 10.0,
            refuelOdoKm = 11_500,
            isFullTank = true
        )
        assertEquals(today, afterPastFill)
        assertEquals(3, estimateFuelGauge(afterPastFill, emptyList()).bars)
    }
}
