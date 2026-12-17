package com.motoveyn.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServiceScheduleTest {
    private val bike = AppSettingsState(odometerKm = 12_000)
    private fun record(km: Int, type: ServiceType) =
        ServiceRecord("id-$km", type, "", 0L, km, 0.0, "")

    @Test fun noHistoryRequiresSetup() {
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
}
