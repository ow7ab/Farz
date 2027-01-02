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
    fun extractsBlueNileMashregReceiptFullAndLatinOnly() {
        val fullArabic = """
            qiiiip
            تمت المعاملة بنجاح
            تحويل بالجنيه السوداني
            معرف المعاملة FT26319PS9RQ
            المبلغ المرسل
            SDG 125,000.00
            November 14, 2026 • 7:46 PM
            الحساب المرسل منه 68977274
            إلى الحساب 69067204
            إسم المستفيد MOHAMED MUBARAK SAIDAHMED ABDALLA
            التعليق الاسبوع الثاني
            تحميل مشاركة
        """.trimIndent()

        val full = ReceiptOcrExtractor.extract(fullArabic, null, DefaultBankProfiles.profiles)
        assertEquals("Blue Nile Mashreg Bank (Mashreg)", full.bankName)
        assertEquals("SDG", full.currency)
        assertEquals(12500000L, full.amountMinor)
        assertEquals("2026-11-14", full.transactionDate)
        assertEquals("19:46", full.transactionTime)
        assertEquals("FT26319PS9RQ", full.referenceNumber)
        assertEquals("68977274", full.senderAccount)
        assertEquals("69067204", full.recipientAccount)
        assertEquals(TransactionDirection.OUTGOING, full.direction)
        assertEquals("COMPLETED", full.transactionStatus)
        assertTrue(full.evidence.hasConfirmedReceiptEvidence)

        val latinOnly = """
            qiiiip
            FT26319PS9RQ
            SDG 125,000.00
            November 14, 2026 • 7:46 PM
            68977274
            69067204
            MOHAMED MUBARAK SAIDAHMED ABDALLA
        """.trimIndent()

        val latin = ReceiptOcrExtractor.extract(latinOnly, null, DefaultBankProfiles.profiles)
        assertEquals("Blue Nile Mashreg Bank (Mashreg)", latin.bankName)
        assertEquals(12500000L, latin.amountMinor)
        assertEquals("2026-11-14", latin.transactionDate)
        assertEquals("19:46", latin.transactionTime)
        assertEquals("FT26319PS9RQ", latin.referenceNumber)
        assertTrue(latin.evidence.hasConfirmedReceiptEvidence)
    }

    @Test
    fun extractsFaisalFawryReceiptAndPrefersReceiptTimeOverStatusBar() {
        val fullArabic = """
            21:55
            فوري
            ناجح !
            من الحساب 14893800251374329
            00
            الى البطاقة رقم 24103465500001
            اسم المستفيد مجتبى بكرى احمد عبدالمجيد
            اسم البنك N/A
            رقم الهاتف 249963003301
            المبلغ 400000
            الرقم المرجعي 901004903107
            التاريخ 07/12/2026
            21:51:17
            التعليق N/A
            تم
        """.trimIndent()

        val result = ReceiptOcrExtractor.extract(fullArabic, null, DefaultBankProfiles.profiles)
        assertEquals("Faisal Islamic Bank (Fawry)", result.bankName)
        assertEquals("SDG", result.currency)
        assertEquals(40000000L, result.amountMinor)
        assertEquals("2026-12-07", result.transactionDate)
        assertEquals("21:51", result.transactionTime)
        assertEquals("901004903107", result.referenceNumber)
        assertEquals("1489380025137432900", result.senderAccount)
        assertEquals("24103465500001", result.recipientAccount)
        assertEquals(TransactionDirection.OUTGOING, result.direction)
        assertEquals("COMPLETED", result.transactionStatus)
        assertTrue(result.evidence.hasConfirmedReceiptEvidence)
    }

    @Test
    fun extractsFarmersMasrafkReceiptFullAndLatinOnly() {
        val fullArabic = """
            نجاح
            تحويل من حساب الي حساب
            الرقم المرجعي : FT2635780TQP
            نوع العملية : تحويل من حساب الي حساب
            التاريخ : 23-Dec-2026 08:53:51
            من حساب : xxxxxxxx741
            الى الحساب : 01000449577
            اسم العميل : شركة هايبر نوفا المحدودة
            المبلغ : 200,000 ج.س
            التعليق : 2756506
            مصرفك
            Masrafk
        """.trimIndent()

        val full = ReceiptOcrExtractor.extract(fullArabic, null, DefaultBankProfiles.profiles)
        assertEquals("Farmers Commercial Bank (Masrafk)", full.bankName)
        assertEquals("SDG", full.currency)
        assertEquals(20000000L, full.amountMinor)
        assertEquals("2026-12-23", full.transactionDate)
        assertEquals("08:53", full.transactionTime)
        assertEquals("FT2635780TQP", full.referenceNumber)
        assertEquals("xxxxxxxx741", full.senderAccount)
        assertEquals("01000449577", full.recipientAccount)
        assertEquals(TransactionDirection.OUTGOING, full.direction)
        assertEquals("COMPLETED", full.transactionStatus)
        assertTrue(full.evidence.hasConfirmedReceiptEvidence)

        val latinOnly = """
            FT2635780TQP
            23-Dec-2026 08:53:51
            xxxxxxxx741
            01000449577
            200,000
            2756506
            Masrafk
        """.trimIndent()

        val latin = ReceiptOcrExtractor.extract(latinOnly, null, DefaultBankProfiles.profiles)
        assertEquals("Farmers Commercial Bank (Masrafk)", latin.bankName)
        assertEquals("SDG", latin.currency)
        assertEquals(20000000L, latin.amountMinor)
        assertEquals("2026-12-23", latin.transactionDate)
        assertEquals("08:53", latin.transactionTime)
        assertEquals("FT2635780TQP", latin.referenceNumber)
        assertTrue(latin.evidence.hasConfirmedReceiptEvidence)
    }

    @Test
    fun extractsOmdurmanOcashReceiptFullAndLatinOnly() {
        val fullArabic = """
            اوو-كاش
            O-CASH
            تفاصيل الحركة
            رقم الحركة
            2612300848051306144
            تاريخ الحركة
            30/12/2026 08:48:05 AM
            نوع الحركة
            التحويل الى حساب مصرفي آخر
            من حساب
            024013061440013111000
            إلى الحساب
            023109436500013111000
            اسم العميل
            عمر عبدالوهاب
            رقم الهاتف المحمول
            -----
            تعليقات
            -----
            رسوم
            0 SDG
            المبلغ
            100,000 SDG
        """.trimIndent()

        val full = ReceiptOcrExtractor.extract(fullArabic, null, DefaultBankProfiles.profiles)
        assertEquals("Omdurman National Bank (O-CASH)", full.bankName)
        assertEquals("SDG", full.currency)
        assertEquals(10000000L, full.amountMinor)
        assertEquals(0L, full.feeMinor)
        assertEquals("2026-12-30", full.transactionDate)
        assertEquals("08:48", full.transactionTime)
        assertEquals("2612300848051306144", full.transactionId)
        assertEquals("024013061440013111000", full.senderAccount)
        assertEquals("023109436500013111000", full.recipientAccount)
        assertEquals(TransactionDirection.OUTGOING, full.direction)
        assertTrue(full.evidence.hasConfirmedReceiptEvidence)

        val latinOnly = """
            O-CASH
            2612300848051306144
            30/12/2026 08:48:05 AM
            024013061440013111000
            023109436500013111000
            -----
            0 SDG
            100,000 SDG
        """.trimIndent()

        val latin = ReceiptOcrExtractor.extract(latinOnly, null, DefaultBankProfiles.profiles)
        assertEquals("Omdurman National Bank (O-CASH)", latin.bankName)
        assertEquals(10000000L, latin.amountMinor)
        assertEquals("2026-12-30", latin.transactionDate)
        assertEquals("08:48", latin.transactionTime)
        assertEquals("2612300848051306144", latin.transactionId)
        assertTrue(latin.evidence.hasConfirmedReceiptEvidence)
    }

    @Test
    fun extractsSudaneseIslamicAmnPlusReceiptFullAndTemplateAssistedLatin() {
        val fullArabic = """
            البنك الإسلامي السوداني
            التحويل بين الحسابات
            تفاصيل المعاملة
            رقم المعاملة: 245106397
            وقت المعاملة: ٦:٣٦ ٢ يناير ٢٠٢٧
            الحالة: نجاح
            تحويل من حساب رقم: 225400022094101
            اسم المستلم: احمد خليل احمد خليل
            رقم حساب المستلم: 225400036426201
            المبلغ: 1,150,000
            الرسوم: 0
            الدمغة: 0
            ملاحظة المعاملة: -
        """.trimIndent()

        val full = ReceiptOcrExtractor.extract(fullArabic, null, DefaultBankProfiles.profiles)
        assertEquals("Sudanese Islamic Bank (Amn Plus)", full.bankName)
        assertEquals("SDG", full.currency)
        assertEquals(115000000L, full.amountMinor)
        assertEquals(0L, full.feeMinor)
        assertEquals("2027-01-02", full.transactionDate)
        assertEquals("06:36", full.transactionTime)
        assertEquals("245106397", full.transactionId)
        assertEquals("225400022094101", full.senderAccount)
        assertEquals("225400036426201", full.recipientAccount)
        assertEquals("احمد خليل احمد خليل", full.recipientName)
        assertEquals(TransactionDirection.OUTGOING, full.direction)
        assertEquals("COMPLETED", full.transactionStatus)
        assertTrue(full.evidence.hasConfirmedReceiptEvidence)

        val template = ReceiptTemplateEntity(
            id = "ref-tpl-amnplus",
            name = "Sudanese Islamic / Amn Plus (أمن بلس)",
            bankName = "Sudanese Islamic Bank (Amn Plus)",
            direction = TransactionDirection.OUTGOING
        )
        val latinOnly = """
            245106397
            225400022094101
            225400036426201
            1,150,000
            0
            0
        """.trimIndent()

        val latin = ReceiptOcrExtractor.extract(latinOnly, template, DefaultBankProfiles.profiles)
        assertEquals("Sudanese Islamic Bank (Amn Plus)", latin.bankName)
        assertEquals("SDG", latin.currency)
        assertEquals(115000000L, latin.amountMinor)
        assertEquals("245106397", latin.transactionId)
        assertNull(latin.transactionDate)
        assertEquals(TransactionDirection.OUTGOING, latin.direction)
        assertTrue(latin.evidence.hasConfirmedReceiptEvidence)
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
