package com.motoveyn.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServiceScheduleTest {
    private val bike = AppSettingsState(odometerKm = 12_000)
    private fun record(km: Int, type: ServiceType) =
        ServiceRecord("id-$km", type, "", 0L, km, 0.0, "")

    @Test fun noHistoryLeavesScheduleUnset() {
        assertNull(bike.nextService(emptyList()))
        assertNull(bike.nextService(listOf(record(10_000, ServiceType.ENGINE_OIL))))
    }

    @Test fun fullBaselineSchedulesNormalAtActualReadingPlus2500() {
        val setup = bike.copy(serviceBaselineKm = 10_125, baselineWasFull = true)
        assertEquals(NextService(ServiceType.NORMAL_SERVICE, 12_625, 625), setup.nextService(emptyList()))
    }

    @Test fun normalBaselineSchedulesFullEvenWhenOverdue() {
        val setup = bike.copy(serviceBaselineKm = 6_000, baselineWasFull = false)
        assertEquals(NextService(ServiceType.FULL_SERVICE, 8_500, -3_500), setup.nextService(emptyList()))
    }

    @Test fun completeCycleUsesLatestServiceAndIgnoresComponentWork() {
        val full = record(7_000, ServiceType.FULL_SERVICE)
        val normal = record(9_500, ServiceType.NORMAL_SERVICE)
        val records = listOf(normal, full, record(11_900, ServiceType.CHAIN_LUBE))
        assertEquals(NextService(ServiceType.FULL_SERVICE, 12_000, 0), bike.nextService(records))
        val updated = records + record(12_000, ServiceType.FULL_SERVICE)
        assertEquals(NextService(ServiceType.NORMAL_SERVICE, 14_500, 2_500), bike.nextService(updated))
    }

    @Test fun removingLatestLogRestoresBaseline() {
        val setup = bike.copy(serviceBaselineKm = 8_100)
        val older = record(7_000, ServiceType.NORMAL_SERVICE)
        val newer = record(10_700, ServiceType.NORMAL_SERVICE)
        assertEquals(13_200L, setup.nextService(listOf(older, newer))?.dueKm)
        assertEquals(10_600L, setup.nextService(listOf(older))?.dueKm)
    }

    @Test fun otherBikesKeepExistingSchedule() {
        assertNull(bike.copy(bikeModel = "N250", serviceBaselineKm = 0).nextService(emptyList()))
    }

    @Test fun manualCorrectionCanMoveBackAndDoesNotChangeHistory() {
        val history = listOf(record(9000, ServiceType.FULL_SERVICE))
        val corrected = bike.copy(serviceBaselineKm = 8000, baselineWasFull = false, manualBaseline = true)
        assertEquals(NextService(ServiceType.FULL_SERVICE, 10500, -1500), corrected.nextService(history))
        val older = record(8500, ServiceType.NORMAL_SERVICE)
        val chain = record(11500, ServiceType.CHAIN_LUBE)
        val records = history + older + chain
        val updated = corrected.afterServiceChange(history + older, null, older)
            .afterServiceChange(records, null, chain)
        assertEquals(10500L, updated.nextService(records)?.dueKm)
        assertEquals(500, updated.chainLubeKmSince)
        assertEquals(9000, history.single().odometerKm)
        val new = record(12000, ServiceType.FULL_SERVICE)
        val result = updated.afterServiceChange(records + new, null, new)
        assertEquals(NextService(ServiceType.NORMAL_SERVICE, 14500, 2500), result.nextService(records + new))
    }

    @Test fun editsAndDeletesRecalculateServiceAndComponentReminders() {
        val first = record(5000, ServiceType.NORMAL_SERVICE)
        val full = record(7500, ServiceType.FULL_SERVICE)
        val logged = bike.afterServiceChange(listOf(first, full), null, full)
        assertEquals(10000L, logged.nextService(listOf(first, full))?.dueKm)
        val oil = full.copy(type = ServiceType.ENGINE_OIL, odometerKm = 7200)
        val edited = logged.afterServiceChange(listOf(first, oil), full, oil)
        assertEquals(7500L, edited.nextService(listOf(first, oil))?.dueKm)
        assertEquals(-1, edited.lastChainLubeOdoKm)
        assertEquals(-1, edited.lastAirFilterOdoKm)
        assertEquals(7200, edited.lastEngineOilOdoKm)
        val deleted = edited.afterServiceChange(listOf(oil), first, null)
        assertNull(deleted.nextService(listOf(oil)))
        assertEquals(12000, deleted.odometerKm)
    }

    @Test fun equalReadingNewServiceCanReplaceManualType() {
        val manual = bike.copy(serviceBaselineKm = 12000, baselineWasFull = false, manualBaseline = true)
        val new = record(12000, ServiceType.FULL_SERVICE)
        val state = manual.afterServiceChange(listOf(new), null, new)
        assertEquals(ServiceType.NORMAL_SERVICE, state.nextService(listOf(new))?.type)
    }

    @Test fun legacyRestoreRecalculatesAllMaintenanceFromRestoredRecords() {
        val clean = AppSettingsState(odometerKm = 12_000, bikeSetupComplete = true)
        val records = listOf(
            record(10_000, ServiceType.FULL_SERVICE),
            record(11_200, ServiceType.ENGINE_OIL)
        )
        val recalculated = recalculateMaintenance(clean, records)
        assertEquals(10_000, recalculated.lastChainLubeOdoKm)
        assertEquals(2_000, recalculated.chainLubeKmSince)
        assertEquals(11_200, recalculated.lastEngineOilOdoKm)
        assertEquals(800, recalculated.engineOilKmSince)
        assertEquals(10_000, recalculated.lastAirFilterOdoKm)
        assertEquals(2_000, recalculated.airFilterKmSince)
    }
}
