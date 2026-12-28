package com.farz.smartorganizer.engine

import com.farz.smartorganizer.data.local.entity.BankProfileEntity
import com.farz.smartorganizer.data.local.entity.ReceiptTemplateEntity
import com.farz.smartorganizer.data.local.entity.TransactionDirection
import java.util.Locale

object DefaultBankProfiles {
    val profiles = listOf(
        // Sudan wallets & banks (matching provided real reference receipts: Cashi & Bankak/mBOK)
        BankProfileEntity("bank-bok-bankak", "bankak", "Bank of Khartoum (Bankak)", "بنك الخرطوم (بنكك)", "bank of khartoum,bankak,mbok,bok,بنك الخرطوم,بنكك,حساب بنكك", defaultCurrency = "SDG"),
        BankProfileEntity("bank-cashi", "cashi", "Cashi", "كاشي", "cashi,كاشي,نقطة كاشي", defaultCurrency = "SDG"),
        BankProfileEntity("bank-fib-fawry", "fawry_sd", "Faisal Islamic Bank (Fawry)", "بنك فيصل الإسلامي (فوري)", "faisal islamic,fawry,بنك فيصل,فوري", defaultCurrency = "SDG"),
        BankProfileEntity("bank-onb", "onb", "Omdurman National Bank", "بنك أمدرمان الوطني", "omdurman national,onb,ocash,أمدرمان الوطني,أوكاش", defaultCurrency = "SDG"),
        BankProfileEntity("bank-syberpay", "syberpay", "SyberPay", "سايبر باي", "syberpay,سايبر باي", defaultCurrency = "SDG"),
        // Regional MENA & international banks/wallets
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
        BankProfileEntity("bank-zaincash", "zaincash", "Zain Cash", "زين كاش", "zain cash,zaincash,زين كاش", defaultCurrency = "JOD"),
        BankProfileEntity("bank-revolut", "revolut", "Revolut", "ريفولت", "revolut", defaultCurrency = "USD"),
        BankProfileEntity("bank-wise", "wise", "Wise", "وايز", "wise,transferwise", defaultCurrency = "USD")
    )
}

/**
 * Structured, independent financial evidence signals used to separate genuine
 * transfer receipts from ordinary photos, chat screenshots, ads, and random documents.
 */
data class FinancialEvidenceReport(
    val hasMonetaryAmount: Boolean,
    val hasCurrency: Boolean,
    val hasDate: Boolean,
    val hasTime: Boolean,
    val hasIdentifier: Boolean,
    val hasAccountOrParty: Boolean,
    val hasFeeField: Boolean,
    val hasStatusKeyword: Boolean,
    val hasBankOrWalletMatch: Boolean,
    val semanticCategoryCount: Int,
    val financialFieldCount: Int,
    val negativeContextHits: Int,
    val semanticScore: Float,
    val structureFieldScore: Float,
    val coherenceScore: Float,
    val hasMinimumReceiptEvidence: Boolean,
    val hasConfirmedReceiptEvidence: Boolean,
    val reviewReasons: List<String>
)

data class ExtractedReceiptData(
    val bankName: String?,
    val referenceNumber: String?,
    val transactionId: String? = null,
    val amountMinor: Long?,
    val feeMinor: Long? = null,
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
    val hasStrongReceiptSignals: Boolean,
    val evidence: FinancialEvidenceReport,
    val reviewReasons: List<String> = evidence.reviewReasons
)

/**
 * Multi-signal bilingual (Arabic + English) financial receipt OCR extractor and semantic evaluator.
 * Strictly preserves missing values as null — never invents amounts, currencies, dates, or names.
 */
object ReceiptOcrExtractor {

    private val digitMap = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9',
        '٫' to '.', '٬' to ','
    )

    // Independent semantic categories (multiple categories required; one repeated word is NOT enough)
    private val categoryStatus = listOf(
        "عملية ناجحة", "تم التحويل بنجاح", "تحويل ناجح", "تم الدفع بنجاح", "ناجحة", "مكتملة", "تم التنفيذ",
        "successful transaction", "transfer successful", "payment successful", "transaction completed",
        "payment completed", "completed", "succeeded", "executed", "confirmed"
    )
    private val categoryTxType = listOf(
        "تحويلات", "تحويل", "حوالة", "تغذية حساب", "إيصال", "ايصال", "نسخة الزبون", "سداد", "إيداع", "سحب",
        "bank transfer", "transfer confirmation", "transfer receipt", "transaction receipt",
        "transfer", "receipt", "payment confirmation", "cash in", "top up", "wire", "deposit"
    )
    private val categoryIdentifiers = listOf(
        "رقم العملية", "رقم كاشي المرجعي", "رقم المرجع", "المرجع", "رقم الحوالة",
        "transaction id", "transaction number", "transaction ref", "transaction reference",
        "reference number", "reference no", "txn id", "ref no", "rrn", "utr", "receipt no"
    )
    private val categoryAmountFee = listOf(
        "مبلغ المعاملة", "المبلغ الكلي", "المبلغ", "مبلغ", "تكلفة الخدمة", "رسوم التحويل", "رسوم", "الإجمالي", "اجمالي",
        "transaction amount", "total amount", "amount", "service fee", "transfer fee", "fees", "fee", "total"
    )
    private val categoryAccountsParty = listOf(
        "من حساب", "الى حساب", "إلى حساب", "رقم حساب المستلم", "رقم حساب نقطة", "حساب المرسل", "حساب المستفيد",
        "اسم العميل", "إسم المرسل اليه", "اسم المرسل إليه", "اسم المرسل", "المستفيد", "المستلم", "المرسل",
        "from account", "to account", "source account", "destination account", "beneficiary",
        "sender", "receiver", "recipient", "customer name", "account number", "iban"
    )
    private val categoryDateTime = listOf(
        "التاريخ و الزمن", "التاريخ والوقت", "التاريخ", "الوقت", "الزمن",
        "date and time", "date & time", "transaction date", "date/time", "date", "time"
    )
    private val categoryControlsFooter = listOf(
        "طريقه الدفع", "طريقة الدفع", "اسم الخدمة", "خدمة عملاء", "لا تدفع أكثر من قيمة الإيصال",
        "تحميل", "طباعة", "مشاركة", "موافق", "رقم الموبايل", "التعليق",
        "payment method", "service name", "service description", "customer copy", "download", "print"
    )

    // Negative context cues indicating chat, social media, browser, developer logs, or unrelated apps
    private val negativeContextTerms = listOf(
        "whatsapp", "telegram", "snapchat", "instagram", "facebook", "tiktok", "youtube", "twitter",
        "typing...", "online now", "last seen", "forwarded", "unread messages", "sent a photo",
        "followers", "following", "retweet", "subscribe", "add a comment", "view all comments", "write a comment",
        "reels", "stories",
        "github.com", "github", "gradle", "build failed", "stack trace", "exception", "compiledebug",
        "org.gradle", "process completed with exit code", "workflow", "lockfile", "actions/upload",
        "chrome", "http://", "https://", "www.", "wi-fi", "bluetooth", "airplane mode",
        "متصل الآن", "يكتب الآن", "آخر ظهور", "رسائل غير مقروءة", "تمت إعادة التوجيه", "إعجاب",
        "أضف تعليق", "عرض كل التعليقات", "متابع"
    )

    private val receiptKeywords = (
        categoryStatus + categoryTxType + categoryIdentifiers + categoryAmountFee + categoryAccountsParty
        ).distinct()

    private fun arabicAbbr(a: String, b: String): String =
        "(?<![\\p{L}])$a(?:\\.[ \\t]*$b\\.?|[ \\t]+$b\\.?)(?![\\p{L}])"

    private val currencies = listOf(
        Regex("\\bSDG\\b|${arabicAbbr("ج", "س")}|(?<![\\p{L}])(?:جنيه[ \\t]*سوداني|سوداني)(?![\\p{L}])", RegexOption.IGNORE_CASE) to "SDG",
        Regex("\\bSAR\\b|${arabicAbbr("ر", "س")}|(?<![\\p{L}])(?:ريال[ \\t]*سعودي|ريال)(?![\\p{L}])", RegexOption.IGNORE_CASE) to "SAR",
        Regex("\\bAED\\b|${arabicAbbr("د", "إ")}|${arabicAbbr("د", "ا")}|(?<![\\p{L}])درهم(?![\\p{L}])", RegexOption.IGNORE_CASE) to "AED",
        Regex("\\bKWD\\b|${arabicAbbr("د", "ك")}|(?<![\\p{L}])دينار[ \\t]*كويتي(?![\\p{L}])", RegexOption.IGNORE_CASE) to "KWD",
        Regex("\\bBHD\\b|${arabicAbbr("د", "ب")}|(?<![\\p{L}])دينار[ \\t]*بحريني(?![\\p{L}])", RegexOption.IGNORE_CASE) to "BHD",
        Regex("\\bOMR\\b|${arabicAbbr("ر", "ع")}|(?<![\\p{L}])ريال[ \\t]*عماني(?![\\p{L}])", RegexOption.IGNORE_CASE) to "OMR",
        Regex("\\bJOD\\b|${arabicAbbr("د", "أ")}|${arabicAbbr("د", "ا")}|(?<![\\p{L}])دينار[ \\t]*أردني(?![\\p{L}])", RegexOption.IGNORE_CASE) to "JOD",
        Regex("\\bQAR\\b|${arabicAbbr("ر", "ق")}|(?<![\\p{L}])ريال[ \\t]*قطري(?![\\p{L}])", RegexOption.IGNORE_CASE) to "QAR",
        Regex("\\bEGP\\b|${arabicAbbr("ج", "م")}|(?<![\\p{L}])(?:جنيه[ \\t]*مصري|جنيه)(?![\\p{L}])", RegexOption.IGNORE_CASE) to "EGP",
        Regex("\\bIQD\\b|${arabicAbbr("د", "ع")}|(?<![\\p{L}])دينار[ \\t]*عراقي(?![\\p{L}])", RegexOption.IGNORE_CASE) to "IQD",
        Regex("\\bMAD\\b|${arabicAbbr("د", "م")}|(?<![\\p{L}])درهم[ \\t]*مغربي(?![\\p{L}])", RegexOption.IGNORE_CASE) to "MAD",
        Regex("\\bTND\\b|${arabicAbbr("د", "ت")}|(?<![\\p{L}])دينار[ \\t]*تونسي(?![\\p{L}])", RegexOption.IGNORE_CASE) to "TND",
        Regex("\\bLYD\\b|${arabicAbbr("د", "ل")}|(?<![\\p{L}])دينار[ \\t]*ليبي(?![\\p{L}])", RegexOption.IGNORE_CASE) to "LYD",
        Regex("\\bYER\\b|${arabicAbbr("ر", "ي")}|(?<![\\p{L}])ريال[ \\t]*يمني(?![\\p{L}])", RegexOption.IGNORE_CASE) to "YER",
        Regex("\\bUSD\\b|\\$|(?<![\\p{L}])دولار(?![\\p{L}])", RegexOption.IGNORE_CASE) to "USD",
        Regex("\\bEUR\\b|€|(?<![\\p{L}])يورو(?![\\p{L}])", RegexOption.IGNORE_CASE) to "EUR",
        Regex("\\bGBP\\b|£|(?<![\\p{L}])جنيه[ \\t]*استرليني(?![\\p{L}])", RegexOption.IGNORE_CASE) to "GBP"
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

    private val currencyCodeGroup = "SDG|SAR|AED|KWD|BHD|OMR|JOD|QAR|EGP|IQD|MAD|TND|LYD|YER|USD|EUR|GBP"

    fun normalizeDigits(text: String): String = buildString(text.length) {
        for (ch in text) append(digitMap[ch] ?: ch)
    }

    fun receiptKeywordScore(rawText: String): Float {
        if (rawText.isBlank()) return 0f
        val lower = normalizeDigits(rawText).lowercase(Locale.US)
        val categories = countSemanticCategories(lower)
        val hits = receiptKeywords.count { lower.contains(it) }
        val catScore = categories / 4f
        val hitScore = hits / 6f
        return (catScore * 0.65f + hitScore * 0.35f).coerceIn(0f, 1f)
    }

    private fun countSemanticCategories(lower: String): Int {
        var count = 0
        if (categoryStatus.any { lower.contains(it) }) count++
        if (categoryTxType.any { lower.contains(it) }) count++
        if (categoryIdentifiers.any { lower.contains(it) }) count++
        if (categoryAmountFee.any { lower.contains(it) }) count++
        if (categoryAccountsParty.any { lower.contains(it) }) count++
        if (categoryDateTime.any { lower.contains(it) }) count++
        if (categoryControlsFooter.any { lower.contains(it) }) count++
        return count
    }

    fun countNegativeContextHits(rawText: String): Int {
        if (rawText.isBlank()) return 0
        val lower = normalizeDigits(rawText).lowercase(Locale.US)
        return negativeContextTerms.count { lower.contains(it) }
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

        val detectedCurrency = currencies.firstOrNull { it.first.containsMatchIn(normalized) }?.second
        val currency = detectedCurrency
            ?: matchedProfile?.defaultCurrency?.takeIf { hasAmountHint(normalized) || extractAmountString(normalized) != null }
        val decimals = MoneyUtils.decimalsFor(currency)

        val amountStr = extractAmountString(normalized)
        val amountMinor = MoneyUtils.parseToMinorUnits(amountStr, currency)
        val feeStr = extractFeeString(normalized)
        val feeMinor = MoneyUtils.parseToMinorUnits(feeStr, currency)

        val extractedTxId = extractTransactionId(normalized)
        val extractedRef = extractReference(normalized)
        val referenceNumber = extractedRef ?: extractedTxId
        val transactionDate = extractDate(normalized)
        val transactionTime = extractTime(normalized)

        val spacedAccounts = extractSpaced16DigitAccounts(normalized)
        val senderAccount = extractLabeledAccount(
            normalized,
            listOf("from account", "source account", "sender account", "من حساب", "حساب المرسل")
        ) ?: spacedAccounts.getOrNull(0)
        val recipientAccount = extractLabeledAccount(
            normalized,
            listOf(
                "to account", "destination account", "beneficiary account", "recipient account",
                "إلى حساب", "الى حساب", "حساب المستفيد", "رقم حساب المستلم", "رقم حساب نقطة كاشي", "رقم حساب نقطة"
            )
        ) ?: spacedAccounts.getOrNull(1)
            ?: extractFallbackMaskedAccount(normalized)

        val senderName = extractLabeledValue(
            normalized,
            listOf("sender name", "sender", "customer name", "from", "اسم العميل", "المرسل", "اسم المرسل", "من")
        )
        val recipientName = extractLabeledValue(
            normalized,
            listOf(
                "recipient name", "recipient", "beneficiary", "receiver", "to",
                "إسم المرسل اليه", "اسم المرسل إليه", "اسم المرسل اليه", "المستفيد", "اسم المستفيد", "إلى", "الى"
            )
        )
        val status = extractStatus(normalized)
        val direction = detectDirection(lower, matchedTemplate, matchedProfile)
        val txType = detectTransactionType(lower)

        val missing = mutableListOf<String>()
        if (bankName.isNullOrBlank()) missing.add("bank")
        if (amountMinor == null) missing.add("amount")
        if (currency.isNullOrBlank()) missing.add("currency")
        if (transactionDate.isNullOrBlank()) missing.add("date")
        if (direction == TransactionDirection.UNKNOWN) missing.add("direction")

        // Build independent financial evidence report
        val semanticCategories = countSemanticCategories(lower)
        val negativeHits = countNegativeContextHits(normalized)
        val hasMonetaryAmount = amountMinor != null
        val hasCurrency = !currency.isNullOrBlank()
        val hasDate = !transactionDate.isNullOrBlank()
        val hasTime = !transactionTime.isNullOrBlank()
        val hasIdentifier = !referenceNumber.isNullOrBlank() || !extractedTxId.isNullOrBlank()
        val hasAccountOrParty = !senderAccount.isNullOrBlank() ||
            !recipientAccount.isNullOrBlank() ||
            !senderName.isNullOrBlank() ||
            !recipientName.isNullOrBlank()
        val hasFeeField = feeMinor != null
        val hasStatusKeyword = status != null
        val hasBankOrWalletMatch = matchedProfile != null ||
            (matchedTemplate != null && lower.contains(matchedTemplate.bankName.lowercase(Locale.US)))

        var fieldCount = 0
        if (hasMonetaryAmount) fieldCount++
        if (hasCurrency) fieldCount++
        if (hasDate) fieldCount++
        if (hasTime) fieldCount++
        if (hasIdentifier) fieldCount++
        if (hasAccountOrParty) fieldCount++
        if (hasFeeField) fieldCount++
        if (hasStatusKeyword) fieldCount++
        if (hasBankOrWalletMatch) fieldCount++

        val semanticScore = (
            (semanticCategories / 4f).coerceIn(0f, 1f) * 0.65f +
                (if (hasBankOrWalletMatch) 0.25f else 0f) +
                (if (hasStatusKeyword) 0.10f else 0f)
            ).coerceIn(0f, 1f)

        val structureFieldScore = (
            (if (hasMonetaryAmount) 0.28f else 0f) +
                (if (hasDate) 0.18f else 0f) +
                (if (hasIdentifier) 0.18f else 0f) +
                (if (hasAccountOrParty) 0.16f else 0f) +
                (if (hasCurrency) 0.12f else 0f) +
                (if (hasTime) 0.04f else 0f) +
                (if (hasFeeField) 0.04f else 0f)
            ).coerceIn(0f, 1f)

        val coherenceRaw = semanticScore * 0.45f + structureFieldScore * 0.55f
        val negMult = if (negativeHits >= 2) 0.25f else if (negativeHits == 1) 0.65f else 1.0f
        val coherenceScore = (coherenceRaw * negMult).coerceIn(0f, 1f)

        // Strict evidence gates (never accept a single number, single word, or social/code screenshot)
        val hasMinimumReceiptEvidence = negativeHits < 2 && (
            (hasMonetaryAmount && (hasDate || hasIdentifier || hasAccountOrParty || hasBankOrWalletMatch)) ||
                (semanticCategories >= 2 && (hasMonetaryAmount || hasIdentifier || hasDate)) ||
                (fieldCount >= 3 && (hasDate || hasIdentifier || hasAccountOrParty))
            )

        // Confirmed evidence supports BOTH full bilingual OCR AND Latin-ML-Kit-on-Arabic receipts
        // (e.g. Cashi: Cashi + 100,000.00 SDG + 28/12/2026 + 17:48:48 + 1916462969-869000856,
        //  Bankak: 20241497941 + 28-Dec-2026 + 17:17:01 + two 16-digit accounts + 2,500,000.00)
        val hasConfirmedReceiptEvidence = negativeHits < 2 && (
            (hasMonetaryAmount && (hasDate || hasIdentifier) && (hasAccountOrParty || hasBankOrWalletMatch || semanticCategories >= 2)) ||
                (hasMonetaryAmount && hasDate && hasTime && (hasIdentifier || hasAccountOrParty)) ||
                (fieldCount >= 4 && hasMonetaryAmount && hasCurrency)
            )

        val reviewReasons = mutableListOf<String>()
        if (negativeHits > 0) reviewReasons.add("negative_context_warning")
        if (!hasMonetaryAmount) reviewReasons.add("missing_amount")
        if (!hasCurrency) reviewReasons.add("missing_currency")
        if (!hasDate) reviewReasons.add("missing_date")
        if (!hasIdentifier) reviewReasons.add("missing_identifier")
        if (direction == TransactionDirection.UNKNOWN) reviewReasons.add("missing_direction")
        if (semanticCategories < 2 && hasMonetaryAmount && hasDate) reviewReasons.add("arabic_ocr_limited")
        if (!hasConfirmedReceiptEvidence && hasMinimumReceiptEvidence) reviewReasons.add("partial_financial_fields")

        val evidence = FinancialEvidenceReport(
            hasMonetaryAmount = hasMonetaryAmount,
            hasCurrency = hasCurrency,
            hasDate = hasDate,
            hasTime = hasTime,
            hasIdentifier = hasIdentifier,
            hasAccountOrParty = hasAccountOrParty,
            hasFeeField = hasFeeField,
            hasStatusKeyword = hasStatusKeyword,
            hasBankOrWalletMatch = hasBankOrWalletMatch,
            semanticCategoryCount = semanticCategories,
            financialFieldCount = fieldCount,
            negativeContextHits = negativeHits,
            semanticScore = semanticScore,
            structureFieldScore = structureFieldScore,
            coherenceScore = coherenceScore,
            hasMinimumReceiptEvidence = hasMinimumReceiptEvidence,
            hasConfirmedReceiptEvidence = hasConfirmedReceiptEvidence,
            reviewReasons = reviewReasons
        )

        return ExtractedReceiptData(
            bankName = bankName,
            referenceNumber = referenceNumber,
            transactionId = extractedTxId,
            amountMinor = amountMinor,
            feeMinor = feeMinor,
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
            hasStrongReceiptSignals = hasConfirmedReceiptEvidence,
            evidence = evidence,
            reviewReasons = reviewReasons
        )
    }

    private fun hasAmountHint(text: String): Boolean =
        Regex("(?:amount|total|مبلغ|المبلغ|إجمالي|مبلغ\\s*المعاملة|المبلغ\\s*الكلي)", RegexOption.IGNORE_CASE).containsMatchIn(text)

    private fun extractFeeString(text: String): String? {
        val patterns = listOf(
            Regex("(?:service[ \\t]*fee|transfer[ \\t]*fee|transaction[ \\t]*fee|fees?|تكلفة[ \\t]*الخدمة|رسوم[ \\t]*التحويل|الرسوم)[ \\t]*[:：]?[ \\t]*(?:$currencyCodeGroup|\\$|€|£)?[ \\t]*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,3})?|[0-9]+\\.[0-9]{2,3})", RegexOption.IGNORE_CASE),
            Regex("([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,3})?|[0-9]+\\.[0-9]{2,3})[ \\t]*(?:$currencyCodeGroup|${arabicAbbr("ر", "س")}|${arabicAbbr("ج", "س")})[ \\t]*(?:service[ \\t]*fee|fee|تكلفة[ \\t]*الخدمة|رسوم)", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val candidate = p.find(text)?.groupValues?.getOrNull(1) ?: continue
            if (candidate.isNotBlank()) return candidate
        }
        return null
    }

    private fun extractAmountString(text: String): String? {
        // 1. Explicitly labeled total/amount (highest priority; [ \t]* prevents matching across newlines)
        val labeled = listOf(
            Regex("(?:total[ \\t]*amount|transaction[ \\t]*amount|amount|total|value|المبلغ[ \\t]*الكلي|مبلغ[ \\t]*المعاملة|مبلغ|المبلغ|الإجمالي|اجمالي)[ \\t]*[:：]?[ \\t]*(?:$currencyCodeGroup|\\$|€|£)?[ \\t]*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,3})?|[0-9]+(?:\\.[0-9]{1,3})?)", RegexOption.IGNORE_CASE),
            Regex("(?:$currencyCodeGroup|\\$|€|£)[ \\t]*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,3})?|[0-9]+(?:\\.[0-9]{1,3})?)", RegexOption.IGNORE_CASE),
            Regex("([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,3})?|[0-9]+(?:\\.[0-9]{1,3})?)[ \\t]*(?:$currencyCodeGroup|${arabicAbbr("ر", "س")}|${arabicAbbr("د", "إ")}|${arabicAbbr("ج", "م")}|${arabicAbbr("ج", "س")}|(?<![\\p{L}])(?:ريال|درهم|جنيه|دينار)(?![\\p{L}]))", RegexOption.IGNORE_CASE)
        )
        val currencyMatches = mutableListOf<String>()
        for (i in labeled.indices) {
            if (i == 0) {
                val m = labeled[i].find(text)?.groupValues?.getOrNull(1)
                if (!m.isNullOrBlank()) return m
            } else {
                labeled[i].findAll(text).forEach { match ->
                    val v = match.groupValues.getOrNull(1)
                    if (!v.isNullOrBlank()) currencyMatches.add(v)
                }
            }
        }
        if (currencyMatches.isNotEmpty()) {
            // Prefer largest positive monetary value (so Cashi 100,000.00 beats fee 0.00)
            val nonZero = currencyMatches.filter {
                (it.replace(",", "").toDoubleOrNull() ?: 0.0) > 0.0
            }
            if (nonZero.isNotEmpty()) {
                return nonZero.maxByOrNull { it.replace(",", "").toDoubleOrNull() ?: 0.0 }
            }
            return currencyMatches.first()
        }

        // 2. Fallback for Arabic-label-only receipts read by Latin ML Kit (e.g. Bankak "2,500,000.00")
        val formattedStandalone = Regex("(?<!\\d)([1-9][0-9]{0,2}(?:,[0-9]{3})+\\.[0-9]{2,3})(?!\\d)")
            .findAll(text)
            .map { it.groupValues[1] }
            .toList()
        if (formattedStandalone.isNotEmpty()) {
            return formattedStandalone.maxByOrNull { it.replace(",", "").toDoubleOrNull() ?: 0.0 }
        }
        return null
    }

    private fun extractTransactionId(text: String): String? {
        val labeled = Regex("(?:txn(?:\\s*id)?|transaction\\s*(?:id|no|number)|رقم\\s*(?:العملية|الحوالة))\\s*[:：#]?\\s*([A-Z0-9-]{6,32})", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()
        if (!labeled.isNullOrBlank()) return labeled

        // Fallback: standalone 9–14 digit transaction number (e.g. Bankak 20241497941) when receipt has date or accounts
        val hasReceiptContext = extractDate(text) != null || extractSpaced16DigitAccounts(text).isNotEmpty()
        if (hasReceiptContext) {
            val candidates = Regex("(?<!\\d)(?!249|00249|01[0-9]|09[0-9])([0-9]{9,14})(?!\\d)")
                .findAll(text)
                .map { it.groupValues[1] }
                .toList()
            if (candidates.isNotEmpty()) return candidates.first()
        }
        return null
    }

    private fun extractReference(text: String): String? {
        val labeled = Regex("(?:ref(?:erence|\\.)?(?:\\s*(?:no|number|#))?|rrn|utr|المرجع|رقم\\s*(?:كاشي\\s*)?المرجعي?)\\s*[:：#]?\\s*([A-Z0-9-]{5,32})", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()
        if (!labeled.isNullOrBlank()) return labeled

        // Fallback: hyphenated long reference ID (e.g. Cashi "1916462969-869000856")
        val hyphenRef = Regex("(?<!\\d)([0-9]{6,14}-[0-9]{6,14})(?!\\d)")
            .find(text)?.groupValues?.getOrNull(1)?.trim()
        return hyphenRef
    }

    fun extractDate(text: String): String? {
        // yyyy-MM-dd or yyyy/MM/dd
        Regex("\\b(20\\d{2})[/-](0?[1-9]|1[0-2])[/-](0?[1-9]|[12]\\d|3[01])\\b").find(text)?.let { m ->
            return "${m.groupValues[1]}-${m.groupValues[2].padStart(2, '0')}-${m.groupValues[3].padStart(2, '0')}"
        }
        // dd-MM-yyyy or dd/MM/yyyy
        Regex("\\b(0?[1-9]|[12]\\d|3[01])[/-](0?[1-9]|1[0-2])[/-](20\\d{2})\\b").find(text)?.let { m ->
            return "${m.groupValues[3]}-${m.groupValues[2].padStart(2, '0')}-${m.groupValues[1].padStart(2, '0')}"
        }
        // dd MMM yyyy OR dd-MMM-yyyy (e.g., "28-Dec-2026" on Bankak/mBOK receipts!)
        Regex("\\b(0?[1-9]|[12]\\d|3[01])[\\s/-]+([A-Za-z\\u0600-\\u06FF]{3,12})[\\s/-]+(20\\d{2})\\b").find(text)?.let { m ->
            val month = monthMap[m.groupValues[2].lowercase(Locale.US)]
            if (month != null) {
                return "${m.groupValues[3]}-$month-${m.groupValues[1].padStart(2, '0')}"
            }
        }
        // MMM dd, yyyy (e.g., "Dec 28, 2026")
        Regex("\\b([A-Za-z]{3,9})\\s+(0?[1-9]|[12]\\d|3[01]),?\\s+(20\\d{2})\\b").find(text)?.let { m ->
            val month = monthMap[m.groupValues[1].lowercase(Locale.US)]
            if (month != null) {
                return "${m.groupValues[3]}-$month-${m.groupValues[2].padStart(2, '0')}"
            }
        }
        return null
    }

    private fun extractTime(text: String): String? {
        val m = Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)(?::[0-5]\\d)?(?:\\s*(AM|PM|صباحاً|صباحا|مساءً|مساء))?\\b", RegexOption.IGNORE_CASE).find(text)
            ?: return null
        var h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2]
        val mer = m.groupValues[3].lowercase(Locale.US)
        if ((mer == "pm" || mer.contains("مساء")) && h < 12) h += 12
        if ((mer == "am" || mer.contains("صباح")) && h == 12) h = 0
        return "${h.toString().padStart(2, '0')}:$min"
    }

    private fun extractStatus(text: String): String? = when {
        Regex("(completed|successful|succeeded|executed|paid|مكتملة|ناجحة|تم التنفيذ|تم التحويل|عملية ناجحة)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "COMPLETED"
        Regex("(pending|processing|قيد التنفيذ|قيد المعالجة)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "PENDING"
        Regex("(failed|rejected|cancelled|فشلت|مرفوضة|ملغاة)", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "FAILED"
        else -> null
    }

    private fun detectTransactionType(lower: String): String = when {
        Regex("(salary|راتب)").containsMatchIn(lower) -> "SALARY"
        Regex("(تغذية\\s*حساب|cash\\s*in|top\\s*up)").containsMatchIn(lower) -> "WALLET_TOPUP"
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
        if (template != null && template.direction != TransactionDirection.UNKNOWN) {
            return template.direction
        }

        val incomingRegex = Regex("(incoming\\s*transfer|money\\s*received|received\\s*from|credited|deposit|cash\\s*in|top\\s*up|تغذية\\s*حساب|حوالة\\s*واردة|تم\\s*استلام|استلام\\s*مبلغ|إضافة\\s*مبلغ|إيداع)", RegexOption.IGNORE_CASE)
        val outgoingRegex = Regex("(outgoing\\s*transfer|money\\s*sent|you\\s*sent|transfer\\s*to|paid\\s*to|debited|bill\\s*payment|purchase|حوالة\\s*صادرة|تم\\s*تحويل|تحويل\\s*إلى|تحويلات|سداد|شراء|خصم)", RegexOption.IGNORE_CASE)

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

    private fun extractSpaced16DigitAccounts(text: String): List<String> =
        Regex("(?<!\\d)(\\d{4}\\s\\d{4}\\s\\d{4}\\s\\d{4})(?!\\d)")
            .findAll(text)
            .map { it.groupValues[1].trim() }
            .distinct()
            .toList()

    private fun extractLabeledAccount(text: String, labels: List<String>): String? {
        for (label in labels) {
            val regex = Regex(
                "${Regex.escape(label)}\\s*[:：]?\\s*([A-Z]{2}[0-9]{2}[A-Z0-9]{8,28}|\\d{4}\\s\\d{4}\\s\\d{4}\\s\\d{4}|\\*{2,}[0-9]{3,8}|[0-9]{6,20})",
                RegexOption.IGNORE_CASE
            )
            val match = regex.find(text)?.groupValues?.getOrNull(1)?.trim()
            if (!match.isNullOrBlank()) return match
        }
        return null
    }

    private fun extractFallbackMaskedAccount(text: String): String? =
        Regex("(SA[0-9]{2}[0-9A-Z]{10,22}|\\*{2,}[0-9]{3,6}|x{2,}[0-9]{3,6})", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)
}
