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
}
