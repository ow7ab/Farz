package com.farz.smartorganizer

import com.farz.smartorganizer.data.local.dao.ReceiptArchiveRow
import com.farz.smartorganizer.data.local.entity.RecognitionStatus
import com.farz.smartorganizer.data.local.entity.TransactionDirection
import com.farz.smartorganizer.engine.BulkSelectionController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkSelectionControllerTest {

    private fun row(id: String, date: String, direction: TransactionDirection) = ReceiptArchiveRow(
        id, "r-$id", "i-$id", "content://$id", "$id.jpg", "h-$id", "0000000000000000", "t1",
        "Bank", "REF$id", 1000L, 2, "SAR", date, "10:00", "TRANSFER", direction,
        null, null, null, null, "COMPLETED", "", 0.9f, 0.9f, 0.9f, 0.9f, 0.9f,
        RecognitionStatus.HIGH_CONFIDENCE, false, true, false, false, "", false
    )

    @Test
    fun supportsDirectionDateRangeAndClear() {
        val controller = BulkSelectionController()
        val rows = listOf(
            row("1", "2026-12-01", TransactionDirection.INCOMING),
            row("2", "2026-12-15", TransactionDirection.OUTGOING),
            row("3", "2026-12-20", TransactionDirection.INCOMING)
        )

        controller.selectByDirection(rows, TransactionDirection.INCOMING)
        assertEquals(setOf("1", "3"), controller.selectedIds.value)

        controller.selectByDateRange(rows, "2026-12-10", "2026-12-19")
        assertEquals(setOf("2"), controller.selectedIds.value)

        controller.clear()
        assertTrue(controller.selectedIds.value.isEmpty())
    }
}
