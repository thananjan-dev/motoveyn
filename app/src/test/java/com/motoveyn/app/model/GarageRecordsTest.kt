package com.motoveyn.app.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class GarageRecordsTest {
    private val document = VaultDocument("id", "Policy", "File", "content://test/1", 123L)

    @Test fun renameKeepsFileAndExpiry() {
        val renamed = document.renamed("  Insurance  ")
        assertEquals(document.copy(title = "Insurance"), renamed)
        assertEquals("IN", renamed.shortCode)
        assertEquals(document, document.renamed("   "))
    }

    @Test fun backdateUsesLocalMidnight() {
        val date = LocalDate.of(2024, 2, 29)
        val record = ServiceRecord.logged(ServiceType.ENGINE_OIL, date, 500, 0.0, "", ZoneId.of("Asia/Colombo"))
        assertEquals(Instant.parse("2024-02-28T18:30:00Z").toEpochMilli(), record.timestampMs)
    }

    @Test fun optionalSetupDateStaysUnknown() {
        val record = ServiceRecord.logged(ServiceType.FULL_SERVICE, null, 500, 0.0, "")
        assertEquals("Date unknown", record.dateLabel)
        assertEquals(0L, record.timestampMs)
    }

    @Test fun backdatedFuelRefuelRecalculatesWholeChain() {
        assertEquals(emptyList<FuelEntry>(), recalculateFuelMileage(emptyList()))
        val single = FuelEntry("1", "01 Jan", 1000L, 10.0, 3940.0, 10_000, 42.0)
        assertEquals(0.0, recalculateFuelMileage(listOf(single)).single().mileageKmPerL, 0.0001)

        val jan1 = FuelEntry("a", "01 Jan", 1000L, 10.0, 3940.0, 10_000, 0.0)
        val jan15 = FuelEntry("c", "15 Jan", 3000L, 10.0, 3940.0, 10_400, 40.0)
        val jan8 = FuelEntry("b", "08 Jan", 2000L, 5.0, 1970.0, 10_200, 0.0)
        val middleResult = recalculateFuelMileage(listOf(jan8, jan15, jan1)).associateBy { it.id }
        assertEquals(0.0, middleResult.getValue("a").mileageKmPerL, 0.0001)
        assertEquals(40.0, middleResult.getValue("b").mileageKmPerL, 0.0001)
        assertEquals(20.0, middleResult.getValue("c").mileageKmPerL, 0.0001)

        // Backdating an older baseline before the first fill
        val earlier = FuelEntry("0", "20 Dec", 500L, 8.0, 3150.0, 9_800, 0.0)
        val baselineResult = recalculateFuelMileage(listOf(earlier, jan15, jan1, jan8)).associateBy { it.id }
        assertEquals(0.0, baselineResult.getValue("0").mileageKmPerL, 0.0001)
        assertEquals(20.0, baselineResult.getValue("a").mileageKmPerL, 0.0001)

        // Equal odometer readings yield 0.0 km/L
        val duplicateOdo = FuelEntry("d", "15 Jan", 3100L, 2.0, 788.0, 10_400, 99.0)
        val eqResult = recalculateFuelMileage(listOf(jan1, jan8, jan15, duplicateOdo)).associateBy { it.id }
        assertEquals(0.0, eqResult.getValue("d").mileageKmPerL, 0.0001)
    }

    @Test fun extendedExpiryAddsOneCalendarYearFromFutureOrNow() {
        val zone = ZoneId.of("UTC")
        val now = LocalDate.of(2026, 6, 15).atStartOfDay(zone).toInstant().toEpochMilli()

        val unset = document.copy(expiryEpochMs = 0L)
        assertEquals(
            LocalDate.of(2027, 6, 15).atStartOfDay(zone).toInstant().toEpochMilli(),
            unset.extendedExpiryByOneYear(now, zone)
        )

        val expired = document.copy(expiryEpochMs = LocalDate.of(2025, 1, 10).atStartOfDay(zone).toInstant().toEpochMilli())
        assertEquals(
            LocalDate.of(2027, 6, 15).atStartOfDay(zone).toInstant().toEpochMilli(),
            expired.extendedExpiryByOneYear(now, zone)
        )

        val future = document.copy(expiryEpochMs = LocalDate.of(2027, 6, 15).atStartOfDay(zone).toInstant().toEpochMilli())
        val twoYears = future.extendedExpiryByOneYear(now, zone)
        assertEquals(
            LocalDate.of(2028, 6, 15).atStartOfDay(zone).toInstant().toEpochMilli(),
            twoYears
        )

        // Leap day -> next non-leap year clamps to Feb 28
        val leapDoc = document.copy(expiryEpochMs = LocalDate.of(2028, 2, 29).atStartOfDay(zone).toInstant().toEpochMilli())
        assertEquals(
            LocalDate.of(2029, 2, 28).atStartOfDay(zone).toInstant().toEpochMilli(),
            leapDoc.extendedExpiryByOneYear(now, zone)
        )
    }
}
