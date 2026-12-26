package com.farz.smartorganizer.engine

import com.farz.smartorganizer.data.local.entity.BankProfileEntity
import com.farz.smartorganizer.data.local.entity.ReceiptTemplateEntity
import com.farz.smartorganizer.data.local.entity.TransactionDirection
import java.util.Locale

object DefaultBankProfiles {
    val profiles = listOf(
        BankProfileEntity("bank-alrajhi", "alrajhi", "Al Rajhi Bank", "مصرف الراجحي", "al rajhi,alrajhi,مصرف الراجحي,الراجحي", defaultCurrency = "SAR"),
        BankProfileEntity("bank-snb", "snb", "SNB AlAhli", "البنك الأهلي السعودي", "snb,alahli,ncb,الأهلي السعودي,البنك الأهلي", defaultCurrency = "SAR"),
        BankProfileEntity("bank-riyad", "riyad", "Riyad Bank", "بنك الرياض", "riyad bank,بنك الرياض", defaultCurrency = "SAR"),
        BankProfileEntity("bank-alinma", "alinma", "Alinma Bank", "مصرف الإنماء", "alinma,مصرف الإنماء,الإنماء", defaultCurrency = "SAR"),
        BankProfileEntity("bank-albilad", "albilad", "Bank Albilad", "بنك البلاد", "albilad,بنك البلاد", defaultCurrency = "SAR"),
        BankProfileEntity("bank-stcpay", "stcpay", "STC Pay", "إس تي سي باي", "stc pay,stcpay,stc bank,إس تي سي باي", defaultCurrency = "SAR"),
        BankProfileEntity("bank-enbd", "enbd", "Emirates NBD", "بنك الإمارات دبي الوطني", "emirates nbd,enbd,الإمارات دبي الوطني", defaultCurrency = "AED"),
        BankProfileEntity("bank-adcb", "adcb", "ADCB", "بنك أبوظبي التجاري", "adcb,أبوظبي التجاري", defaultCurrency = "AED"),
        BankProfileEntity("bank-qnb", "qnb", "QNB", "بنك قطر الوطني", "qnb,قطر الوطني", defaultCurrency = "QAR"),
        BankProfileEntity("bank-kfh", "kfh", "Kuwait Finance House", "بيت التمويل الكويتي", "kfh,kuwait finance,بيت التمويل الكويتي", defaultCurrency = "KWD"),
        BankProfileEntity("bank-cib", "cib", "CIB Egypt", "البنك التجاري الدولي CIB", "cib,التجاري الدولي", defaultCurrency = "EGP"),
        BankProfileEntity("bank-nbe", "nbe", "National Bank of Egypt", "البنك الأهلي المصري", "nbe,national bank of egypt,الأهلي المصري", defaultCurrency = "EGP"),
        BankProfileEntity("bank-instapay", "instapay", "InstaPay", "إنستا باي", "instapay,إنستا باي,انستا باي", defaultCurrency = "EGP"),
        BankProfileEntity("bank-revolut", "revolut", "Revolut", "ريفولت", "revolut", defaultCurrency = "USD"),
        BankProfileEntity("bank-wise", "wise", "Wise", "وايز", "wise,transferwise", defaultCurrency = "USD")
    )
}

data class ExtractedReceiptData(
    val bankName: String?,
    val referenceNumber: String?,
    val amountMinor: Long?,
    val currencyDecimals: Int,
    val currency: String?,
    val transactionDate: String?, // ISO yyyy-MM-dd ONLY from receipt text, never image creation date
    val transactionTime: String?,
    val transactionType: String,
    val direction: TransactionDirection,
    val senderName: String?,
    val recipientName: String?,
    val senderAccount: String?,
    val recipientAccount: String?,
    val transactionStatus: String?,
    val rawOcrText: String,
    val missingFields: List<String>,
    val hasStrongReceiptSignals: Boolean
)

/**
 * Stage B financial OCR extractor.
 * Never fabricates missing amounts, currencies, or transaction dates.
 */
object ReceiptOcrExtractor {

    private val digitMap = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9',
        '٫' to '.', '٬' to ','
    )

    private val receiptKeywords = listOf(
        "transfer", "receipt", "transaction", "reference", "ref", "rrn", "iban", "beneficiary",
        "amount", "total", "status", "completed", "successful", "sender", "recipient", "from", "to",
        "حوالة", "إيصال", "ايصال", "عملية", "المرجع", "رقم العملية", "مبلغ", "المبلغ", "إجمالي",
        "تم التحويل", "ناجحة", "مكتملة", "المرسل", "المستفيد", "من حساب", "إلى حساب", "آيبان"
    )

    private val currencies = listOf(
        Regex("\\bSAR\\b|ر\\.?\\s*س\\.?|ريال\\s*سعودي|ريال", RegexOption.IGNORE_CASE) to "SAR",
        Regex("\\bAED\\b|د\\.?\\s*إ\\.?|درهم", RegexOption.IGNORE_CASE) to "AED",
        Regex("\\bKWD\\b|د\\.?\\s*ك\\.?|دينار\\s*كويتي", RegexOption.IGNORE_CASE) to "KWD",
        Regex("\\bBHD\\b|د\\.?\\s*ب\\.?|دينار\\s*بحريني", RegexOption.IGNORE_CASE) to "BHD",
        Regex("\\bOMR\\b|ر\\.?\\s*ع\\.?|ريال\\s*عماني", RegexOption.IGNORE_CASE) to "OMR",
        Regex("\\bJOD\\b|د\\.?\\s*أ\\.?|دينار\\s*أردني", RegexOption.IGNORE_CASE) to "JOD",
        Regex("\\bQAR\\b|ر\\.?\\s*ق\\.?|ريال\\s*قطري", RegexOption.IGNORE_CASE) to "QAR",
        Regex("\\bEGP\\b|ج\\.?\\s*م\\.?|جنيه", RegexOption.IGNORE_CASE) to "EGP",
        Regex("\\bUSD\\b|\\$|دولار", RegexOption.IGNORE_CASE) to "USD",
        Regex("\\bEUR\\b|€|يورو", RegexOption.IGNORE_CASE) to "EUR",
        Regex("\\bGBP\\b|£|جنيه\\s*استرليني", RegexOption.IGNORE_CASE) to "GBP"
    )

    private val monthMap = mapOf(
        "jan" to "01", "january" to "01", "يناير" to "01",
        "feb" to "02", "february" to "02", "فبراير" to "02",
        "mar" to "03", "march" to "03", "مارس" to "03",
        "apr" to "04", "april" to "04", "أبريل" to "04", "ابريل" to "04",
        "may" to "05", "مايو" to "05",
        "jun" to "06", "june" to "06", "يونيو" to "06",
        "jul" to "07", "july" to "07", "يوليو" to "07",
        "aug" to "08", "august" to "08", "أغسطس" to "08", "اغسطس" to "08",
        "sep" to "09", "sept" to "09", "september" to "09", "سبتمبر" to "09",
        "oct" to "10", "october" to "10", "أكتوبر" to "10", "اكتوبر" to "10",
        "nov" to "11", "november" to "11", "نوفمبر" to "11",
        "dec" to "12", "december" to "12", "ديسمبر" to "12"
    )

    fun normalizeDigits(text: String): String = buildString(text.length) {
        for (ch in text) append(digitMap[ch] ?: ch)
    }

    fun receiptKeywordScore(rawText: String): Float {
        if (rawText.isBlank()) return 0f
        val lower = normalizeDigits(rawText).lowercase(Locale.US)
        val hits = receiptKeywords.count { lower.contains(it) }
        return (hits / 5f).coerceIn(0f, 1f)
    }

    fun extract(
        rawOcrText: String,
        matchedTemplate: ReceiptTemplateEntity?,
        bankProfiles: List<BankProfileEntity>
    ): ExtractedReceiptData {
        val normalized = normalizeDigits(rawOcrText.trim())
        val lower = normalized.lowercase(Locale.US)

        val matchedProfile = bankProfiles.firstOrNull { profile ->
            profile.enabled && profile.keywordsCsv.split(",").any { kw ->
                kw.isNotBlank() && lower.contains(kw.trim().lowercase(Locale.US))
            }
        }
        val bankName = matchedTemplate?.bankName?.takeIf { it.isNotBlank() }
            ?: matchedProfile?.displayName

        val currency = currencies.firstOrNull { it.first.containsMatchIn(normalized) }?.second
            ?: matchedProfile?.defaultCurrency?.takeIf { hasAmountHint(normalized) }
        val decimals = MoneyUtils.decimalsFor(currency)
        val amountStr = extractAmountString(normalized)
        val amountMinor = MoneyUtils.parseToMinorUnits(amountStr, currency)
        val referenceNumber = extractReference(normalized)
        val transactionDate = extractDate(normalized)
        val transactionTime = extractTime(normalized)
        val senderAccount = extractLabeledAccount(normalized, listOf("from account", "sender account", "من حساب", "حساب المرسل"))
        val recipientAccount = extractLabeledAccount(normalized, listOf("to account", "beneficiary account", "recipient account", "إلى حساب", "الى حساب", "حساب المستفيد"))
            ?: extractFallbackMaskedAccount(normalized)
        val senderName = extractLabeledValue(normalized, listOf("sender", "from", "المرسل", "اسم المرسل", "من"))
        val recipientName = extractLabeledValue(normalized, listOf("recipient", "beneficiary", "to", "المستفيد", "اسم المستفيد", "إلى", "الى"))
        val status = extractStatus(normalized)
        val direction = detectDirection(lower, matchedTemplate, matchedProfile)
        val txType = detectTransactionType(lower)

        val missing = mutableListOf<String>()
        if (bankName.isNullOrBlank()) missing += "bank"
        if (amountMinor == null) missing += "amount"
        if (currency.isNullOrBlank()) missing += "currency"
        if (transactionDate.isNullOrBlank()) missing += "date"
        if (direction == TransactionDirection.UNKNOWN) missing += "direction"

        val keywordHits = receiptKeywords.count { lower.contains(it) }
        val hasStrongSignals = keywordHits >= 2 ||
            (amountMinor != null && (referenceNumber != null || bankName != null || transactionDate != null))

        return ExtractedReceiptData(
            bankName = bankName,
            referenceNumber = referenceNumber,
            amountMinor = amountMinor,
            currencyDecimals = decimals,
            currency = currency,
            transactionDate = transactionDate,
            transactionTime = transactionTime,
            transactionType = txType,
            direction = direction,
            senderName = senderName,
            recipientName = recipientName,
            senderAccount = senderAccount,
            recipientAccount = recipientAccount,
            transactionStatus = status,
            rawOcrText = rawOcrText,
            missingFields = missing,
            hasStrongReceiptSignals = hasStrongSignals
        )
    }

    private fun hasAmountHint(text: String): Boolean =
        Regex("(?:amount|total|المبلغ|مبلغ|إجمالي)", RegexOption.IGNORE_CASE).containsMatchIn(text)

    private fun extractAmountString(text: String): String? {
        val patterns = listOf(
            Regex("(?:amount|total|value|مبلغ|المبلغ|الإجمالي|اجمالي)\\s*[:：]?\\s*(?:SAR|AED|KWD|BHD|OMR|JOD|QAR|EGP|USD|EUR|GBP|\\$|€|£)?\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,3})?|[0-9]+(?:\\.[0-9]{1,3})?)", RegexOption.IGNORE_CASE),
            Regex("(?:SAR|AED|KWD|BHD|OMR|JOD|QAR|EGP|USD|EUR|GBP|\\$|€|£)\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,3})?|[0-9]+(?:\\.[0-9]{1,3})?)", RegexOption.IGNORE_CASE),
            Regex("([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,3})?|[0-9]+(?:\\.[0-9]{1,3})?)\\s*(?:SAR|AED|KWD|BHD|OMR|JOD|QAR|EGP|USD|EUR|GBP|ر\\.?\\s*س\\.?|د\\.?\\s*إ\\.?|ج\\.?\\s*م\\.?|ريال|درهم|جنيه|دينار)", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val candidate = p.find(text)?.groupValues?.getOrNull(1) ?: continue
            if (candidate.isNotBlank()) return candidate
        }
        return null
    }

    private fun extractReference(text: String): String? =
        Regex("(?:ref(?:erence|\\.)?(?:\\s*(?:no|number|#))?|txn(?:\\s*id)?|transaction\\s*(?:id|no)|rrn|المرجع|رقم\\s*(?:العملية|المرجع|الحوالة))\\s*[:：#]?\\s*([A-Z0-9-]{5,32})", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()

    fun extractDate(text: String): String? {
        // yyyy-MM-dd or yyyy/MM/dd
        Regex("\\b(20\\d{2})[/-](0?[1-9]|1[0-2])[/-](0?[1-9]|[12]\\d|3[01])\\b").find(text)?.let { m ->
            return "${m.groupValues[1]}-${m.groupValues[2].padStart(2, '0')}-${m.groupValues[3].padStart(2, '0')}"
        }
        // dd-MM-yyyy or dd/MM/yyyy
        Regex("\\b(0?[1-9]|[12]\\d|3[01])[/-](0?[1-9]|1[0-2])[/-](20\\d{2})\\b").find(text)?.let { m ->
            return "${m.groupValues[3]}-${m.groupValues[2].padStart(2, '0')}-${m.groupValues[1].padStart(2, '0')}"
        }
        // dd MMM yyyy (English/Arabic month names)
        Regex("\\b(0?[1-9]|[12]\\d|3[01])\\s+([A-Za-z\\u0600-\\u06FF]+)\\s+(20\\d{2})\\b").find(text)?.let { m ->
            val month = monthMap[m.groupValues[2].lowercase(Locale.US)]
            if (month != null) {
                return "${m.groupValues[3]}-$month-${m.groupValues[1].padStart(2, '0')}"
            }
        }
        return null
    }

    private fun extractTime(text: String): String? {
        val m = Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)(?:\\s*(AM|PM|صباحاً|صباحا|مساءً|مساء))?\\b", RegexOption.IGNORE_CASE).find(text)
            ?: return null
        var h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2]
        val mer = m.groupValues[3].lowercase(Locale.US)
        if ((mer == "pm" || mer.contains("مساء")) && h < 12) h += 12
        if ((mer == "am" || mer.contains("صباح")) && h == 12) h = 0
        return "${h.toString().padStart(2, '0')}:$min"
    }

    private fun extractStatus(text: String): String? = when {
        Regex("(completed|successful|executed|paid|مكتملة|ناجحة|تم التنفيذ|تم التحويل)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "COMPLETED"
        Regex("(pending|processing|قيد التنفيذ|قيد المعالجة)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "PENDING"
        Regex("(failed|rejected|cancelled|فشلت|مرفوضة|ملغاة)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "FAILED"
        else -> null
    }

    private fun detectTransactionType(lower: String): String = when {
        Regex("(salary|راتب)").containsMatchIn(lower) -> "SALARY"
        Regex("(sadad|bill|فاتورة|سداد)").containsMatchIn(lower) -> "BILL_PAYMENT"
        Regex("(purchase|pos|شراء)").containsMatchIn(lower) -> "PURCHASE"
        Regex("(deposit|إيداع|ايداع)").containsMatchIn(lower) -> "DEPOSIT"
        Regex("(withdraw|atm|سحب)").containsMatchIn(lower) -> "WITHDRAWAL"
        else -> "TRANSFER"
    }

    private fun detectDirection(
        lower: String,
        template: ReceiptTemplateEntity?,
        profile: BankProfileEntity?
    ): TransactionDirection {
        // Explicit user-configured template direction takes highest priority
        if (template != null && template.direction != TransactionDirection.UNKNOWN) {
            return template.direction
        }

        val incomingRegex = Regex("(incoming\\s*transfer|money\\s*received|received\\s*from|credited|deposit|حوالة\\s*واردة|تم\\s*استلام|استلام\\s*مبلغ|إضافة\\s*مبلغ|إيداع)", RegexOption.IGNORE_CASE)
        val outgoingRegex = Regex("(outgoing\\s*transfer|money\\s*sent|you\\s*sent|transfer\\s*to|paid\\s*to|debited|bill\\s*payment|purchase|حوالة\\s*صادرة|تم\\s*تحويل|تحويل\\s*إلى|سداد|شراء|خصم)", RegexOption.IGNORE_CASE)

        val hasIn = incomingRegex.containsMatchIn(lower) ||
            (profile?.incomingKeywordsCsv?.split(",")?.any { it.isNotBlank() && lower.contains(it.trim().lowercase(Locale.US)) } == true)
        val hasOut = outgoingRegex.containsMatchIn(lower) ||
            (profile?.outgoingKeywordsCsv?.split(",")?.any { it.isNotBlank() && lower.contains(it.trim().lowercase(Locale.US)) } == true)

        return when {
            hasIn && !hasOut -> TransactionDirection.INCOMING
            hasOut && !hasIn -> TransactionDirection.OUTGOING
            else -> TransactionDirection.UNKNOWN
        }
    }

    private fun extractLabeledValue(text: String, labels: List<String>): String? {
        for (label in labels) {
            val regex = Regex("(?:^|\\n|\\s)${Regex.escape(label)}\\s*[:：]\\s*([^\\n|;]{2,48})", RegexOption.IGNORE_CASE)
            val match = regex.find(text)?.groupValues?.getOrNull(1)?.trim()
            if (!match.isNullOrBlank()) return match
        }
        return null
    }

    private fun extractLabeledAccount(text: String, labels: List<String>): String? {
        for (label in labels) {
            val regex = Regex("${Regex.escape(label)}\\s*[:：]?\\s*([A-Z]{2}[0-9]{2}[A-Z0-9]{8,28}|\\*{2,}[0-9]{3,8}|[0-9]{6,20})", RegexOption.IGNORE_CASE)
            val match = regex.find(text)?.groupValues?.getOrNull(1)?.trim()
            if (!match.isNullOrBlank()) return match
        }
        return null
    }

    private fun extractFallbackMaskedAccount(text: String): String? =
        Regex("(SA[0-9]{2}[0-9A-Z]{10,22}|\\*{2,}[0-9]{3,6}|x{2,}[0-9]{3,6})", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)
}
