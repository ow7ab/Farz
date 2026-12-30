package com.farz.smartorganizer.engine

import com.farz.smartorganizer.data.local.dao.ReceiptArchiveRow
import com.farz.smartorganizer.data.local.entity.RecognitionStatus
import com.farz.smartorganizer.data.local.entity.TransactionDirection
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class DateRangePreset {
    TODAY,
    YESTERDAY,
    LAST_7_DAYS,
    LAST_30_DAYS,
    THIS_MONTH,
    LAST_MONTH,
    THIS_YEAR,
    CUSTOM,
    ALL
}

enum class ReceiptSortOrder {
    NEWEST_FIRST,
    OLDEST_FIRST,
    HIGHEST_AMOUNT,
    LOWEST_AMOUNT,
    INCOMING_FIRST,
    OUTGOING_FIRST,
    BANK_NAME
}

data class ReceiptFilter(
    val preset: DateRangePreset = DateRangePreset.THIS_MONTH,
    val startDate: String? = null, // yyyy-MM-dd inclusive
    val endDate: String? = null,   // yyyy-MM-dd inclusive
    val bankName: String? = null,
    val direction: TransactionDirection? = null,
    val minAmountMinor: Long? = null,
    val maxAmountMinor: Long? = null,
    val currency: String? = null,
    val recognitionStatus: RecognitionStatus? = null,
    val searchQuery: String = "",
    val sortOrder: ReceiptSortOrder = ReceiptSortOrder.NEWEST_FIRST
)

data class CurrencySummary(
    val currency: String,
    val decimals: Int,
    val incomingMinor: Long,
    val outgoingMinor: Long,
    val netMinor: Long,
    val incomingCount: Int,
    val outgoingCount: Int
)

data class PeriodBreakdown(
    val periodKey: String, // yyyy-MM-dd, yyyy-MM, or yyyy
    val currency: String,
    val decimals: Int,
    val incomingMinor: Long,
    val outgoingMinor: Long,
    val netMinor: Long,
    val count: Int
)

data class AnalyticsSnapshot(
    val currencySummaries: List<CurrencySummary>,
    val confirmedReceiptCount: Int,
    val requiresReviewCount: Int,
    val duplicateExcludedCount: Int,
    val totalFilteredCount: Int
)

data class DayGroup(val day: String, val rows: List<ReceiptArchiveRow>)
data class MonthGroup(val month: String, val days: List<DayGroup>)
data class YearGroup(val year: String, val months: List<MonthGroup>)

/**
 * Pure financial analytics engine.
 * - Uses ONLY transactionDate (never file creation date).
 * - Uses ONLY exact Long minor currency units (never Float/Double).
 * - Never combines different currencies into a single total.
 * - Excludes unconfirmed/review-required and duplicate-excluded transactions from confirmed totals.
 */
object FinancialAnalyticsEngine {

    private val iso = DateTimeFormatter.ISO_LOCAL_DATE

    fun resolveDateBounds(preset: DateRangePreset, customStart: String?, customEnd: String?, today: LocalDate = LocalDate.now()): Pair<String?, String?> =
        when (preset) {
            DateRangePreset.TODAY -> today.format(iso) to today.format(iso)
            DateRangePreset.YESTERDAY -> {
                val y = today.minusDays(1).format(iso)
                y to y
            }
            DateRangePreset.LAST_7_DAYS -> today.minusDays(6).format(iso) to today.format(iso)
            DateRangePreset.LAST_30_DAYS -> today.minusDays(29).format(iso) to today.format(iso)
            DateRangePreset.THIS_MONTH -> {
                val ym = YearMonth.from(today)
                ym.atDay(1).format(iso) to ym.atEndOfMonth().format(iso)
            }
            DateRangePreset.LAST_MONTH -> {
                val ym = YearMonth.from(today).minusMonths(1)
                ym.atDay(1).format(iso) to ym.atEndOfMonth().format(iso)
            }
            DateRangePreset.THIS_YEAR -> LocalDate.of(today.year, 1, 1).format(iso) to LocalDate.of(today.year, 12, 31).format(iso)
            DateRangePreset.CUSTOM -> customStart to customEnd
            DateRangePreset.ALL -> null to null
        }

    private fun normalizeSearchDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0' + (ch - '٠')))
                in '۰'..'۹' -> sb.append(('0' + (ch - '۰')))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun applyFilter(rows: List<ReceiptArchiveRow>, filter: ReceiptFilter, today: LocalDate = LocalDate.now()): List<ReceiptArchiveRow> {
        val (startBound, endBound) = resolveDateBounds(filter.preset, filter.startDate, filter.endDate, today)
        val q = normalizeSearchDigits(filter.searchQuery.trim().lowercase(Locale.US))

        val filtered = rows.filter { row ->
            // Exclude rows with missing transactionDate when a bounded date filter is active,
            // EXCEPT when the user explicitly filters for REQUIRES_REVIEW so undated receipts stay reachable.
            if (startBound != null || endBound != null) {
                val d = row.transactionDate
                if (d.isNullOrBlank()) {
                    if (filter.recognitionStatus != RecognitionStatus.REQUIRES_REVIEW) {
                        return@filter false
                    }
                } else {
                    if (startBound != null && d < startBound) return@filter false
                    if (endBound != null && d > endBound) return@filter false
                }
            }

            if (!filter.bankName.isNullOrBlank() && !row.bankName.equals(filter.bankName, ignoreCase = true)) return@filter false
            if (filter.direction != null && row.direction != filter.direction) return@filter false
            if (!filter.currency.isNullOrBlank() && !row.currency.equals(filter.currency, ignoreCase = true)) return@filter false
            if (filter.recognitionStatus != null && row.recognitionStatus != filter.recognitionStatus) return@filter false

            if (filter.minAmountMinor != null) {
                val amt = row.amountMinor ?: return@filter false
                if (amt < filter.minAmountMinor) return@filter false
            }
            if (filter.maxAmountMinor != null) {
                val amt = row.amountMinor ?: return@filter false
                if (amt > filter.maxAmountMinor) return@filter false
            }

            if (q.isNotEmpty()) {
                val exactAmount = row.amountMinor?.let { MoneyUtils.toExactDecimalString(it, row.currencyDecimals) }
                val haystack = normalizeSearchDigits(
                    listOfNotNull(
                        row.bankName,
                        row.referenceNumber,
                        row.senderName,
                        row.recipientName,
                        row.senderAccount,
                        row.recipientAccount,
                        row.transactionStatus,
                        exactAmount,
                        row.currency,
                        row.transactionDate,
                        row.displayName,
                        row.rawOcrText
                    ).joinToString(" ").lowercase(Locale.US)
                )
                if (!haystack.contains(q)) return@filter false
            }
            true
        }

        return when (filter.sortOrder) {
            ReceiptSortOrder.NEWEST_FIRST -> filtered.sortedWith(
                compareByDescending<ReceiptArchiveRow> { it.transactionDate ?: "0000-00-00" }
                    .thenByDescending { it.transactionTime ?: "00:00" }
            )
            ReceiptSortOrder.OLDEST_FIRST -> filtered.sortedWith(
                compareBy<ReceiptArchiveRow> { it.transactionDate ?: "9999-99-99" }
                    .thenBy { it.transactionTime ?: "00:00" }
            )
            ReceiptSortOrder.HIGHEST_AMOUNT -> filtered.sortedByDescending { it.amountMinor ?: -1L }
            ReceiptSortOrder.LOWEST_AMOUNT -> filtered.sortedBy { it.amountMinor ?: Long.MAX_VALUE }
            ReceiptSortOrder.INCOMING_FIRST -> filtered.sortedBy {
                when (it.direction) {
                    TransactionDirection.INCOMING -> 0
                    TransactionDirection.OUTGOING -> 1
                    TransactionDirection.UNKNOWN -> 2
                }
            }
            ReceiptSortOrder.OUTGOING_FIRST -> filtered.sortedBy {
                when (it.direction) {
                    TransactionDirection.OUTGOING -> 0
                    TransactionDirection.INCOMING -> 1
                    TransactionDirection.UNKNOWN -> 2
                }
            }
            ReceiptSortOrder.BANK_NAME -> filtered.sortedBy { it.bankName?.lowercase(Locale.US) ?: "zzz" }
        }
    }

    fun calculateSnapshot(rows: List<ReceiptArchiveRow>): AnalyticsSnapshot {
        var confirmedCount = 0
        var reviewCount = 0
        var duplicateCount = 0

        data class Accumulator(var decimals: Int, var inMinor: Long = 0L, var outMinor: Long = 0L, var inCount: Int = 0, var outCount: Int = 0)
        val byCurrency = linkedMapOf<String, Accumulator>()

        for (row in rows) {
            if (row.isDuplicateExcluded) {
                duplicateCount++
                continue
            }
            if (row.requiresReview || !row.isConfirmed || row.recognitionStatus != RecognitionStatus.HIGH_CONFIDENCE) {
                reviewCount++
                continue
            }
            val amt = row.amountMinor
            val curr = row.currency?.uppercase(Locale.US)
            if (amt == null || curr.isNullOrBlank() || row.direction == TransactionDirection.UNKNOWN) {
                reviewCount++
                continue
            }

            confirmedCount++
            val acc = byCurrency.getOrPut(curr) { Accumulator(row.currencyDecimals) }
            when (row.direction) {
                TransactionDirection.INCOMING -> {
                    acc.inMinor += amt
                    acc.inCount++
                }
                TransactionDirection.OUTGOING -> {
                    acc.outMinor += amt
                    acc.outCount++
                }
                TransactionDirection.UNKNOWN -> Unit
            }
        }

        val summaries = byCurrency.entries.map { (currency, acc) ->
            CurrencySummary(
                currency = currency,
                decimals = acc.decimals,
                incomingMinor = acc.inMinor,
                outgoingMinor = acc.outMinor,
                netMinor = acc.inMinor - acc.outMinor,
                incomingCount = acc.inCount,
                outgoingCount = acc.outCount
            )
        }.sortedBy { it.currency }

        return AnalyticsSnapshot(
            currencySummaries = summaries,
            confirmedReceiptCount = confirmedCount,
            requiresReviewCount = reviewCount,
            duplicateExcludedCount = duplicateCount,
            totalFilteredCount = rows.size
        )
    }

    fun groupChronologically(rows: List<ReceiptArchiveRow>): List<YearGroup> {
        val byYear = rows.groupBy { row ->
            row.transactionDate?.take(4) ?: "Undated"
        }.toSortedMap(compareByDescending<String> { if (it == "Undated") "0000" else it })

        return byYear.map { (year, yearRows) ->
            val byMonth = yearRows.groupBy { row ->
                row.transactionDate?.take(7) ?: "Undated"
            }.toSortedMap(compareByDescending<String> { if (it == "Undated") "0000-00" else it })

            val monthGroups = byMonth.map { (month, monthRows) ->
                val byDay = monthRows.groupBy { row ->
                    row.transactionDate ?: "Undated"
                }.toSortedMap(compareByDescending<String> { if (it == "Undated") "0000-00-00" else it })

                MonthGroup(
                    month = month,
                    days = byDay.map { (day, dayRows) -> DayGroup(day, dayRows) }
                )
            }
            YearGroup(year = year, months = monthGroups)
        }
    }

    fun buildPeriodBreakdown(rows: List<ReceiptArchiveRow>, keyLength: Int): List<PeriodBreakdown> {
        data class Acc(var decimals: Int, var inMinor: Long = 0L, var outMinor: Long = 0L, var count: Int = 0)
        val map = linkedMapOf<Pair<String, String>, Acc>()

        for (row in rows) {
            if (row.isDuplicateExcluded || row.requiresReview || !row.isConfirmed) continue
            val date = row.transactionDate ?: continue
            if (date.length < keyLength) continue
            val curr = row.currency?.uppercase(Locale.US) ?: continue
            val amt = row.amountMinor ?: continue
            if (row.direction == TransactionDirection.UNKNOWN) continue

            val key = date.take(keyLength) to curr
            val acc = map.getOrPut(key) { Acc(row.currencyDecimals) }
            if (row.direction == TransactionDirection.INCOMING) acc.inMinor += amt else acc.outMinor += amt
            acc.count++
        }

        return map.entries
            .map { (key, acc) ->
                PeriodBreakdown(
                    periodKey = key.first,
                    currency = key.second,
                    decimals = acc.decimals,
                    incomingMinor = acc.inMinor,
                    outgoingMinor = acc.outMinor,
                    netMinor = acc.inMinor - acc.outMinor,
                    count = acc.count
                )
            }
            .sortedWith(compareByDescending<PeriodBreakdown> { it.periodKey }.thenBy { it.currency })
    }
}
