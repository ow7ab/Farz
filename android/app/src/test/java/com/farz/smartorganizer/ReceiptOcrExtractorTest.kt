package com.farz.smartorganizer

import com.farz.smartorganizer.data.local.entity.ReceiptTemplateEntity
import com.farz.smartorganizer.data.local.entity.TransactionDirection
import com.farz.smartorganizer.engine.DefaultBankProfiles
import com.farz.smartorganizer.engine.ReceiptOcrExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReceiptOcrExtractorTest {

    @Test
    fun extractsArabicIncomingReceiptWithEasternDigits() {
        val text = """
            مصرف الراجحي
            حوالة واردة ناجحة
            المبلغ: ٤٬٨٥٠٫٥٠ ر.س
            التاريخ: 2026-12-20 09:42 صباحاً
            رقم المرجع: RJ202612200942
            من حساب: ****4821
        """.trimIndent()

        val result = ReceiptOcrExtractor.extract(text, null, DefaultBankProfiles.profiles)
        assertEquals("Al Rajhi Bank", result.bankName)
        assertEquals(485050L, result.amountMinor)
        assertEquals("SAR", result.currency)
        assertEquals("2026-12-20", result.transactionDate)
        assertEquals("09:42", result.transactionTime)
        assertEquals("RJ202612200942", result.referenceNumber)
        assertEquals(TransactionDirection.INCOMING, result.direction)
        assertEquals("COMPLETED", result.transactionStatus)
    }

    @Test
    fun extractsEnglishReceiptAndHonorsTemplateDirection() {
        val template = ReceiptTemplateEntity(
            id = "t1",
            name = "Outgoing Wire",
            bankName = "STC Pay",
            direction = TransactionDirection.OUTGOING
        )
        val text = "Transfer receipt\nAmount: 149.99 SAR\nDate: 22 Dec 2026\nRef: TXN998877\nCompleted"
        val result = ReceiptOcrExtractor.extract(text, template, DefaultBankProfiles.profiles)

        assertEquals("STC Pay", result.bankName)
        assertEquals(14999L, result.amountMinor)
        assertEquals("2026-12-22", result.transactionDate)
        assertEquals(TransactionDirection.OUTGOING, result.direction)
        assertEquals("TXN998877", result.referenceNumber)
    }

    @Test
    fun neverInventsMissingTransactionDateOrAmount() {
        val result = ReceiptOcrExtractor.extract("Hello world random image 12345", null, DefaultBankProfiles.profiles)
        assertNull(result.transactionDate)
        assertNull(result.amountMinor)
        assertEquals(TransactionDirection.UNKNOWN, result.direction)
    }
}
