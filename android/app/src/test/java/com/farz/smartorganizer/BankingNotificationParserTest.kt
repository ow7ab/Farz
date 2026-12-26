package com.farz.smartorganizer

import com.farz.smartorganizer.data.local.entity.TransactionType
import com.farz.smartorganizer.engine.BankingNotificationParser
import com.farz.smartorganizer.engine.DefaultBankCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BankingNotificationParserTest {

    @Test
    fun parsesArabicAlRajhiIncomingTransfer() {
        val text = "مصرف الراجحي: حوالة واردة بمبلغ 4,850.00 ر.س من شركة أفق التقنية إلى حسابك ****4821 بتاريخ 2026-12-20 09:42 صباحاً. المرجع: RJ202612200942"
        val res = BankingNotificationParser.parse(text, "com.alrajhiretailapp", DefaultBankCatalog.defaultApps)

        assertFalse(res.blockedSensitive)
        assertEquals("Al Rajhi Bank", res.bankName)
        assertEquals(TransactionType.INCOMING_TRANSFER, res.transactionType)
        assertEquals(4850.0, res.amount!!, 0.001)
        assertEquals("SAR", res.currency)
        assertEquals("RJ202612200942", res.referenceNumber)
        assertEquals("****4821", res.accountRef)
        assertFalse(res.needsReview)
    }

    @Test
    fun normalizesEasternArabicDigitsInBillPayment() {
        val text = "بنك الرياض: سداد فاتورة كهرباء بمبلغ ٤٢٦.٧٥ ر.س بتاريخ 2026-12-25 19:20. المرجع: RYB512098"
        val res = BankingNotificationParser.parse(text, "com.riyadbank.mobile", DefaultBankCatalog.defaultApps)

        assertEquals(426.75, res.amount!!, 0.001)
        assertEquals("SAR", res.currency)
        assertEquals(TransactionType.PAYMENT, res.transactionType)
    }

    @Test
    fun parsesEnglishChasePurchase() {
        val text = "Chase: POS purchase of \$149.99 at Daily Goods on 2026-12-22 14:15. Ref: CH884210"
        val res = BankingNotificationParser.parse(text, "com.chase.sig.android", DefaultBankCatalog.defaultApps)

        assertEquals("Chase", res.bankName)
        assertEquals(TransactionType.PURCHASE, res.transactionType)
        assertEquals(149.99, res.amount!!, 0.001)
        assertEquals("USD", res.currency)
        assertEquals("2026-12-22", res.date)
        assertEquals("14:15", res.time)
    }

    @Test
    fun blocksOtpAndSensitiveCodesInArabicAndEnglish() {
        val en = BankingNotificationParser.parse("Your OTP verification code is 482910", "com.chase.sig.android", DefaultBankCatalog.defaultApps)
        val ar = BankingNotificationParser.parse("رمز التحقق المؤقت الخاص بك هو 123456 لا تشارك الرمز", "com.alrajhiretailapp", DefaultBankCatalog.defaultApps)

        assertTrue(en.blockedSensitive)
        assertTrue(ar.blockedSensitive)
    }

    @Test
    fun doesNotFabricateMissingFieldsForUnknownFormat() {
        val res = BankingNotificationParser.parse("Account notice pending confirmation.", "unknown.pkg", DefaultBankCatalog.defaultApps)

        assertFalse(res.blockedSensitive)
        assertTrue(res.needsReview)
        assertEquals(TransactionType.UNKNOWN, res.transactionType)
        assertNull(res.amount)
        assertNull(res.currency)
    }

    @Test
    fun neutralizesCsvFormulaInjection() {
        assertEquals("\"'=SUM(A1:A2)\"", BankingNotificationParser.safeCsvCell("=SUM(A1:A2)"))
        assertEquals("\"'@cmd\"", BankingNotificationParser.safeCsvCell("@cmd"))
        assertEquals("\"Al Rajhi Bank\"", BankingNotificationParser.safeCsvCell("Al Rajhi Bank"))
    }
}
