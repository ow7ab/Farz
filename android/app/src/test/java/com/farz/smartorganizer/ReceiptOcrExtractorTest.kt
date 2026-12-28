package com.farz.smartorganizer

import com.farz.smartorganizer.data.local.entity.ReceiptTemplateEntity
import com.farz.smartorganizer.data.local.entity.TransactionDirection
import com.farz.smartorganizer.engine.DefaultBankProfiles
import com.farz.smartorganizer.engine.ReceiptOcrExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertTrue(result.evidence.hasConfirmedReceiptEvidence)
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
        assertTrue(result.evidence.hasConfirmedReceiptEvidence)
    }

    @Test
    fun extractsCashiReferenceReceiptFullArabic() {
        val text = """
            Cashi
            كاشي
            عملية ناجحة
            اسم العميل مبارك حسن عثمان
            رقم حساب المستلم 200024090
            اسم الخدمة تغذية حساب كاشي من المندوب
            طريقه الدفع كاش
            مبلغ المعاملة 100,000.00 SDG
            تكلفة الخدمة 0.00 SDG
            المبلغ الكلي 100,000.00 SDG
            رقم حساب نقطة كاشي 2756506
            التاريخ 28/12/2026 17:48:48
            رقم كاشي المرجعي 1916462969-869000856
            نسخة الزبون
        """.trimIndent()

        val result = ReceiptOcrExtractor.extract(text, null, DefaultBankProfiles.profiles)
        assertEquals("Cashi", result.bankName)
        assertEquals("SDG", result.currency)
        assertEquals(10000000L, result.amountMinor)
        assertEquals(0L, result.feeMinor)
        assertEquals("2026-12-28", result.transactionDate)
        assertEquals("17:48", result.transactionTime)
        assertEquals("1916462969-869000856", result.referenceNumber)
        assertEquals("200024090", result.recipientAccount)
        assertEquals(TransactionDirection.INCOMING, result.direction)
        assertEquals("COMPLETED", result.transactionStatus)
        assertEquals(0, result.evidence.negativeContextHits)
        assertTrue(result.evidence.hasConfirmedReceiptEvidence)
    }

    @Test
    fun extractsCashiReceiptFromLatinOnlyMlKitOcr() {
        val latinOnlyText = """
            Cashi
            200024090
            100,000.00 SDG
            0.00 SDG
            100,000.00 SDG
            2756506
            28/12/2026 17:48:48
            1916462969-869000856
        """.trimIndent()

        val result = ReceiptOcrExtractor.extract(latinOnlyText, null, DefaultBankProfiles.profiles)
        assertEquals("Cashi", result.bankName)
        assertEquals("SDG", result.currency)
        assertEquals(10000000L, result.amountMinor)
        assertEquals("2026-12-28", result.transactionDate)
        assertEquals("17:48", result.transactionTime)
        assertEquals("1916462969-869000856", result.referenceNumber)
        assertTrue(result.evidence.hasConfirmedReceiptEvidence)
    }

    @Test
    fun extractsBankakMbokReferenceReceiptFullArabic() {
        val text = """
            تحويلات
            رقم العملية 20241497941
            التاريخ و الزمن 28-Dec-2026 17:17:01
            من حساب 0983 0162 3855 0001
            الى حساب 0483 0213 6681 0001
            إسم المرسل اليه Mujtaba Bakre Ahmed Abdelmadid
            رقم الموبايل 249 12 198 6868
            التعليق N/A
            المبلغ 2,500,000.00
            موافق
            تحميل طباعة مشاركة
            ©2025 بنك الخرطوم بنكك حساب
        """.trimIndent()

        val result = ReceiptOcrExtractor.extract(text, null, DefaultBankProfiles.profiles)
        assertEquals("Bank of Khartoum (Bankak)", result.bankName)
        assertEquals(250000000L, result.amountMinor)
        assertEquals("SDG", result.currency)
        assertEquals("2026-12-28", result.transactionDate)
        assertEquals("17:17", result.transactionTime)
        assertEquals("20241497941", result.transactionId)
        assertEquals("0983 0162 3855 0001", result.senderAccount)
        assertEquals("0483 0213 6681 0001", result.recipientAccount)
        assertEquals(TransactionDirection.OUTGOING, result.direction)
        assertEquals(0, result.evidence.negativeContextHits)
        assertTrue(result.evidence.hasConfirmedReceiptEvidence)
    }

    @Test
    fun extractsBankakMbokFromLatinOnlyMlKitOcr() {
        val latinOnlyText = """
            20241497941
            28-Dec-2026 17:17:01
            0983 0162 3855 0001
            0483 0213 6681 0001
            Mujtaba Bakre Ahmed
            Abdelmadid
            249 12 198 6868
            N/A
            2,500,000.00
        """.trimIndent()

        val result = ReceiptOcrExtractor.extract(latinOnlyText, null, DefaultBankProfiles.profiles)
        assertEquals(250000000L, result.amountMinor)
        assertEquals("2026-12-28", result.transactionDate)
        assertEquals("17:17", result.transactionTime)
        assertEquals("20241497941", result.transactionId)
        assertEquals("0983 0162 3855 0001", result.senderAccount)
        assertEquals("0483 0213 6681 0001", result.recipientAccount)
        assertTrue(result.evidence.hasConfirmedReceiptEvidence)
    }

    @Test
    fun generalizesToDifferentBanksAndAmounts() {
        val text = """
            Wise
            Online Transfer Successful
            Amount: 325.50 USD
            Fee: 2.15 USD
            Date: 04 Jan 2027 14:22
            Transaction ID: WS99118822
            To account: ****7710
            Completed
        """.trimIndent()

        val result = ReceiptOcrExtractor.extract(text, null, DefaultBankProfiles.profiles)
        assertEquals("Wise", result.bankName)
        assertEquals("USD", result.currency)
        assertEquals(32550L, result.amountMinor)
        assertEquals(215L, result.feeMinor)
        assertEquals("2027-01-04", result.transactionDate)
        assertEquals("14:22", result.transactionTime)
        assertEquals("WS99118822", result.transactionId)
        assertEquals(0, result.evidence.negativeContextHits)
        assertTrue(result.evidence.hasConfirmedReceiptEvidence)
    }

    @Test
    fun rejectsChatSocialAndDeveloperLogText() {
        val whatsapp = "WhatsApp\nOnline now\nTyping...\nUnread messages\nI sent 500 tomorrow"
        val social = "Instagram\n12,400 followers\nView all comments\nReels\nStories"
        val githubLog = "github.com\nChrome\nBUILD FAILED\norg.gradle.workers\nprocess completed with exit code 1"

        assertFalse(ReceiptOcrExtractor.extract(whatsapp, null, DefaultBankProfiles.profiles).evidence.hasMinimumReceiptEvidence)
        assertFalse(ReceiptOcrExtractor.extract(social, null, DefaultBankProfiles.profiles).evidence.hasMinimumReceiptEvidence)
        assertFalse(ReceiptOcrExtractor.extract(githubLog, null, DefaultBankProfiles.profiles).evidence.hasMinimumReceiptEvidence)
    }

    @Test
    fun doesNotMisdetectCurrencyInsideArabicWords() {
        val text = "إسم المرسل اليه\nرقم العملية\nخدمة عملاء\nموافقة"
        val result = ReceiptOcrExtractor.extract(text, null, DefaultBankProfiles.profiles)
        assertNull(result.currency)
    }

    @Test
    fun neverInventsMissingTransactionDateOrAmount() {
        val result = ReceiptOcrExtractor.extract("Hello world random image 12345", null, DefaultBankProfiles.profiles)
        assertNull(result.transactionDate)
        assertNull(result.amountMinor)
        assertEquals(TransactionDirection.UNKNOWN, result.direction)
        assertFalse(result.evidence.hasMinimumReceiptEvidence)
    }
}
