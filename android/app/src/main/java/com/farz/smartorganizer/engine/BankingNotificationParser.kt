package com.farz.smartorganizer.engine

import com.farz.smartorganizer.data.local.entity.BankApplicationEntity
import com.farz.smartorganizer.data.local.entity.TransactionType
import java.security.MessageDigest

object DefaultBankCatalog {
    val defaultApps = listOf(
        BankApplicationEntity("rule-alrajhi", "com.alrajhiretailapp", "Al Rajhi Bank", "مصرف الراجحي", "al rajhi,alrajhi,الراجحي"),
        BankApplicationEntity("rule-snb", "com.alahli.mobile", "SNB AlAhli", "البنك الأهلي السعودي", "snb,alahli,الأهلي السعودي,الأهلي"),
        BankApplicationEntity("rule-riyad", "com.riyadbank.mobile", "Riyad Bank", "بنك الرياض", "riyad bank,بنك الرياض"),
        BankApplicationEntity("rule-stcpay", "com.stc.pay", "STC Pay", "إس تي سي باي", "stc pay,stcpay,إس تي سي باي"),
        BankApplicationEntity("rule-enbd", "com.emiratesnbd.mobile", "Emirates NBD", "بنك الإمارات دبي الوطني", "emirates nbd,enbd,الإمارات دبي الوطني"),
        BankApplicationEntity("rule-cib", "eg.com.cib.mobile", "CIB Egypt", "البنك التجاري الدولي CIB", "cib,التجاري الدولي"),
        BankApplicationEntity("rule-qnb", "com.qnb.mobile", "QNB", "بنك قطر الوطني", "qnb,قطر الوطني"),
        BankApplicationEntity("rule-chase", "com.chase.sig.android", "Chase", "تشيس", "chase,jpmorgan"),
        BankApplicationEntity("rule-revolut", "com.revolut.revolut", "Revolut", "ريفولت", "revolut")
    )
}

data class ParsedBankingAlert(
    val blockedSensitive: Boolean,
    val sensitiveReason: String? = null,
    val bankName: String = "Unrecognized",
    val transactionType: TransactionType = TransactionType.UNKNOWN,
    val amount: Double? = null,
    val currency: String? = null,
    val date: String? = null,
    val time: String? = null,
    val sender: String? = null,
    val recipient: String? = null,
    val accountRef: String? = null,
    val referenceNumber: String? = null,
    val languageCode: String = "ar",
    val confidence: Float = 0f,
    val needsReview: Boolean = true,
    val missingFields: List<String> = emptyList(),
    val dedupKey: String = ""
)

object BankingNotificationParser {

    private val digitMap = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
        '٫' to '.', '٬' to ','
    )

    private val sensitivePatterns = listOf(
        Regex("\\b(otp|one[- ]time[- ]password|verification code|security code|passcode|cvv|cvc)\\b", RegexOption.IGNORE_CASE),
        Regex("(رمز\\s*(التحقق|الدخول|الأمان|مؤقت)|كلمة\\s*(المرور|السر)|الرقم\\s*السري|لا تشارك الرمز)", RegexOption.IGNORE_CASE),
        Regex("\\bpin\\s*(code|is|:)", RegexOption.IGNORE_CASE)
    )

    private val currencies = listOf(
        Regex("\\bSAR\\b|ر\\.?\\s*س\\.?|ريال") to "SAR",
        Regex("\\bAED\\b|د\\.?\\s*إ\\.?|درهم") to "AED",
        Regex("\\bEGP\\b|ج\\.?\\s*م\\.?|جنيه") to "EGP",
        Regex("\\bKWD\\b|د\\.?\\s*ك\\.?|دينار\\s*كويتي") to "KWD",
        Regex("\\bQAR\\b|ر\\.?\\s*ق\\.?|ريال\\s*قطري") to "QAR",
        Regex("\\bUSD\\b|\\$|دولار") to "USD",
        Regex("\\bEUR\\b|€|يورو") to "EUR",
        Regex("\\bGBP\\b|£") to "GBP"
    )

    fun normalizeDigits(text: String): String = buildString(text.length) {
        for (ch in text) append(digitMap[ch] ?: ch)
    }

    fun parse(
        rawText: String,
        packageName: String,
        bankApps: List<BankApplicationEntity>,
        blockSensitive: Boolean = true
    ): ParsedBankingAlert {
        val trimmed = rawText.trim()
        val normalized = normalizeDigits(trimmed)

        if (blockSensitive && sensitivePatterns.any { it.containsMatchIn(normalized) }) {
            return ParsedBankingAlert(
                blockedSensitive = true,
                sensitiveReason = "Sensitive OTP/PIN/CVV/password pattern blocked"
            )
        }

        val matchedBank = bankApps.firstOrNull { it.enabled && it.packageName == packageName }
            ?: bankApps.firstOrNull { app ->
                app.enabled && app.keywordsCsv.split(",").any { kw ->
                    kw.isNotBlank() && normalized.contains(kw.trim(), ignoreCase = true)
                }
            }

        val txType = detectType(normalized)
        val currency = currencies.firstOrNull { it.first.containsMatchIn(normalized) }?.second
        val amount = extractAmount(normalized)
        val date = extractDate(normalized)
        val time = extractTime(normalized)
        val ref = extractReference(normalized)
        val accountRef = extractAccountRef(normalized)
        val (sender, recipient) = extractCounterparties(normalized, txType)

        val missing = mutableListOf<String>()
        if (matchedBank == null) missing += "bank"
        if (txType == TransactionType.UNKNOWN) missing += "type"
        if (amount == null) missing += "amount"
        if (currency == null) missing += "currency"
        if (date == null) missing += "date"

        var score = 0f
        if (matchedBank != null) score += 0.25f
        if (txType != TransactionType.UNKNOWN) score += 0.25f
        if (amount != null) score += 0.25f
        if (currency != null) score += 0.10f
        if (date != null || time != null) score += 0.05f
        if (sender != null || recipient != null) score += 0.05f
        if (ref != null || accountRef != null) score += 0.05f

        val needsReview = txType == TransactionType.UNKNOWN || amount == null || (currency == null && matchedBank == null)
        val hasArabic = trimmed.any { it in '\u0600'..'\u06FF' }
        val hasLatin = trimmed.any { it in 'A'..'Z' || it in 'a'..'z' }
        val lang = when {
            hasArabic && hasLatin -> "mixed"
            hasArabic -> "ar"
            else -> "en"
        }

        val dedupKey = sha256Hex("$packageName|$normalized")

        return ParsedBankingAlert(
            blockedSensitive = false,
            bankName = matchedBank?.displayName ?: "Unrecognized Bank",
            transactionType = txType,
            amount = amount,
            currency = currency,
            date = date,
            time = time,
            sender = sender,
            recipient = recipient,
            accountRef = accountRef,
            referenceNumber = ref,
            languageCode = lang,
            confidence = score.coerceIn(0f, 1f),
            needsReview = needsReview,
            missingFields = missing,
            dedupKey = dedupKey
        )
    }

    private fun detectType(text: String): TransactionType = when {
        Regex("(atm\\s*withdrawal|cash\\s*withdrawal|سحب\\s*نقدي|سحب\\s*صراف)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> TransactionType.WITHDRAWAL
        Regex("(cash\\s*deposit|إيداع\\s*نقدي|ايداع\\s*نقدي|تم\\s*إيداع)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> TransactionType.DEPOSIT
        Regex("(received|credited|incoming transfer|حوالة\\s*واردة|إضافة\\s*مبلغ|تم\\s*استلام|إيداع\\s*راتب)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> TransactionType.INCOMING_TRANSFER
        Regex("(you sent|outgoing transfer|حوالة\\s*صادرة|تم\\s*تحويل\\s*مبلغ|إرسال\\s*مبلغ)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> TransactionType.OUTGOING_TRANSFER
        Regex("(purchase|pos\\s*purchase|card purchase|شراء|نقاط\\s*البيع)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> TransactionType.PURCHASE
        Regex("(bill payment|sadad|payment of|سداد|دفع\\s*فاتورة)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> TransactionType.PAYMENT
        Regex("(available balance|current balance|الرصيد\\s*المتاح|رصيدك\\s*الحالي)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> TransactionType.BALANCE
        else -> TransactionType.UNKNOWN
    }

    private fun extractAmount(text: String): Double? {
        val patterns = listOf(
            Regex("(?:SAR|AED|EGP|KWD|QAR|USD|EUR|GBP|\\$|€|£)\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,3})?|[0-9]+(?:\\.[0-9]{1,3})?)", RegexOption.IGNORE_CASE),
            Regex("([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,3})?|[0-9]+(?:\\.[0-9]{1,3})?)\\s*(?:SAR|AED|EGP|KWD|QAR|USD|EUR|GBP|ر\\.?\\s*س\\.?|د\\.?\\s*إ\\.?|ج\\.?\\s*م\\.?|ريال|درهم|جنيه)", RegexOption.IGNORE_CASE),
            Regex("(?:amount|بمبلغ|مبلغ)\\s*[:：]?\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,3})?|[0-9]+(?:\\.[0-9]{1,3})?)", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val raw = p.find(text)?.groupValues?.getOrNull(1)?.replace(",", "") ?: continue
            val value = raw.toDoubleOrNull()
            if (value != null && value >= 0.0) return value
        }
        return null
    }

    private fun extractDate(text: String): String? {
        Regex("\\b(20\\d{2})[/-](0?[1-9]|1[0-2])[/-](0?[1-9]|[12]\\d|3[01])\\b").find(text)?.let { m ->
            return "${m.groupValues[1]}-${m.groupValues[2].padStart(2, '0')}-${m.groupValues[3].padStart(2, '0')}"
        }
        Regex("\\b(0?[1-9]|[12]\\d|3[01])[/-](0?[1-9]|1[0-2])[/-](20\\d{2})\\b").find(text)?.let { m ->
            return "${m.groupValues[3]}-${m.groupValues[2].padStart(2, '0')}-${m.groupValues[1].padStart(2, '0')}"
        }
        return null
    }

    private fun extractTime(text: String): String? {
        val m = Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)(?:\\s*(AM|PM|صباحاً|مساءً))?\\b", RegexOption.IGNORE_CASE).find(text)
            ?: return null
        var h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2]
        val mer = m.groupValues[3].lowercase()
        if ((mer == "pm" || mer.contains("مساء")) && h < 12) h += 12
        if ((mer == "am" || mer.contains("صباح")) && h == 12) h = 0
        return "${h.toString().padStart(2, '0')}:$min"
    }

    private fun extractReference(text: String): String? =
        Regex("(?:ref(?:\\.|erence)?|txn|rrn|المرجع|رقم\\s*(?:العملية|المرجع))\\s*[:：#]?\\s*([A-Z0-9-]{5,24})", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)

    private fun extractAccountRef(text: String): String? =
        Regex("(\\*{2,}[0-9]{3,6}|x{2,}[0-9]{3,6})", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)

    private fun extractCounterparties(text: String, type: TransactionType): Pair<String?, String?> {
        val fromMatch = Regex("(?:from|من)\\s+([^.,;\\n|]{2,36}?)(?=\\s+(?:to|on|via|إلى|بتاريخ|في|المرجع)|$)", RegexOption.IGNORE_CASE).find(text)?.groupValues?.getOrNull(1)?.trim()
        val toMatch = Regex("(?:to|at|إلى|لدى)\\s+([^.,;\\n|]{2,36}?)(?=\\s+(?:on|via|ref|بتاريخ|في|عبر|المرجع)|$)", RegexOption.IGNORE_CASE).find(text)?.groupValues?.getOrNull(1)?.trim()
        val sanitizedTo = toMatch?.takeUnless { Regex("^(?:your|account|حساب|حسابك|\\*{2,})", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        return when (type) {
            TransactionType.INCOMING_TRANSFER, TransactionType.DEPOSIT -> Pair(fromMatch, null)
            else -> Pair(null, sanitizedTo)
        }
    }

    fun safeCsvCell(value: String?): String {
        val raw = value ?: ""
        val neutralized = if (raw.firstOrNull() in setOf('=', '+', '-', '@', '\t', '\r')) "'$raw" else raw
        return "\"${neutralized.replace("\"", "\"\"")}\""
    }

    private fun sha256Hex(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
