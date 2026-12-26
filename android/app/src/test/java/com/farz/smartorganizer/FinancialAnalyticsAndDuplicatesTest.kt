package com.farz.smartorganizer

import com.farz.smartorganizer.data.local.dao.ReceiptArchiveRow
import com.farz.smartorganizer.data.local.entity.RecognitionStatus
import com.farz.smartorganizer.data.local.entity.TransactionDirection
import com.farz.smartorganizer.engine.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FinancialAnalyticsAndDuplicatesTest {

    private fun sampleRow(
        id: String,
        date: String?,
        amountMinor: Long?,
        currency: String,
        direction: TransactionDirection,
        bank: String = "Al Rajhi Bank",
        ref: String? = "REF-$id",
        hash: String = "hash-$id",
        dHash: String = "0000000000000000",
        status: RecognitionStatus = RecognitionStatus.HIGH_CONFIDENCE,
        confirmed: Boolean = true,
        duplicateExcluded: Boolean = false
    ) = ReceiptArchiveRow(
        transactionId = id,
        receiptId = "r-$id",
        imageId = "img-$id",
        uriString = "content://media/$id",
        displayName = "$id.jpg",
        contentHash = hash,
        dHash = dHash,
        templateId = "tpl-1",
        bankName = bank,
        referenceNumber = ref,
        amountMinor = amountMinor,
        currencyDecimals = MoneyUtils.decimalsFor(currency),
        currency = currency,
        transactionDate = date,
        transactionTime = "10:00",
        transactionType = "TRANSFER",
        direction = direction,
        senderName = null,
        recipientName = null,
        senderAccount = null,
        recipientAccount = null,
        transactionStatus = "COMPLETED",
        rawOcrText = "",
        confidence = 0.9f,
        visualScore = 0.9f,
        hashScore = 0.9f,
        layoutScore = 0.9f,
        ocrScore = 0.9f,
        recognitionStatus = status,
        requiresReview = !confirmed,
        isConfirmed = confirmed,
        isDuplicateExcluded = duplicateExcluded,
        userCorrected = false,
        missingFieldsCsv = "",
        isMissingFromGallery = false
    )

    @Test
    fun calculatesCurrencySeparatedTotalsExcludingReviewAndDuplicates() {
        val rows = listOf(
            sampleRow("1", "2026-12-20", 100000L, "SAR", TransactionDirection.INCOMING),
            sampleRow("2", "2026-12-21", 25050L, "SAR", TransactionDirection.OUTGOING),
            sampleRow("3", "2026-12-21", 50000L, "SAR", TransactionDirection.INCOMING, duplicateExcluded = true),
            sampleRow("4", "2026-12-22", 12000L, "SAR", TransactionDirection.OUTGOING, status = RecognitionStatus.REQUIRES_REVIEW, confirmed = false),
            sampleRow("5", "2026-12-22", 5000L, "USD", TransactionDirection.INCOMING)
        )

        val snap = FinancialAnalyticsEngine.calculateSnapshot(rows)
        assertEquals(2, snap.currencySummaries.size)
        val sar = snap.currencySummaries.first { it.currency == "SAR" }
        assertEquals(100000L, sar.incomingMinor)
        assertEquals(25050L, sar.outgoingMinor)
        assertEquals(74950L, sar.netMinor)
        assertEquals(1, snap.duplicateExcludedCount)
        assertEquals(1, snap.requiresReviewCount)
        assertEquals(3, snap.confirmedReceiptCount)

        val usd = snap.currencySummaries.first { it.currency == "USD" }
        assertEquals(5000L, usd.incomingMinor)
    }

    @Test
    fun filtersByDateRangeAndGroupsChronologically() {
        val rows = listOf(
            sampleRow("1", "2026-12-26", 1000L, "SAR", TransactionDirection.INCOMING),
            sampleRow("2", "2026-11-10", 2000L, "SAR", TransactionDirection.OUTGOING),
            sampleRow("3", null, 3000L, "SAR", TransactionDirection.INCOMING, confirmed = false, status = RecognitionStatus.REQUIRES_REVIEW)
        )
        val filtered = FinancialAnalyticsEngine.applyFilter(
            rows,
            ReceiptFilter(preset = DateRangePreset.THIS_MONTH),
            today = LocalDate.of(2026, 12, 26)
        )
        assertEquals(1, filtered.size)
        assertEquals("1", filtered.first().transactionId)

        val hierarchy = FinancialAnalyticsEngine.groupChronologically(rows.take(2))
        assertEquals(1, hierarchy.size)
        assertEquals("2026", hierarchy.first().year)
        assertEquals(2, hierarchy.first().months.size)
    }

    @Test
    fun detectsDuplicateCandidatesByRefAndImageHash() {
        val rows = listOf(
            sampleRow("a", "2026-12-20", 10000L, "SAR", TransactionDirection.INCOMING, ref = "RJ999", hash = "h1"),
            sampleRow("b", "2026-12-20", 10000L, "SAR", TransactionDirection.INCOMING, ref = "RJ999", hash = "h2"),
            sampleRow("c", "2026-12-21", 20000L, "SAR", TransactionDirection.OUTGOING, ref = "RJ100", hash = "h1", dHash = "ffffffffffffffff")
        )
        val candidates = DuplicateDetector.detectCandidates(rows)
        assertTrue(candidates.any { it.matchReason == "SAME_REFERENCE_AND_BANK" })
        assertTrue(candidates.any { it.matchReason == "EXACT_IMAGE_HASH" })
    }
}
