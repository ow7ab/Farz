package com.farz.smartorganizer.engine

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Exact integer minor-unit currency utilities.
 * Uses BigDecimal solely for parsing/formatting boundaries; ALL totals and differences use Long minor units.
 */
object MoneyUtils {

    private val threeDecimalCurrencies = setOf("KWD", "BHD", "OMR", "JOD", "IQD", "TND")

    fun decimalsFor(currency: String?): Int =
        if (currency != null && threeDecimalCurrencies.contains(currency.uppercase(Locale.US))) 3 else 2

    fun parseToMinorUnits(raw: String?, currency: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val normalized = raw
            .trim()
            .replace("٬", "")
            .replace(",", "")
            .replace("٫", ".")
            .replace(" ", "")
        if (normalized.isEmpty()) return null
        return runCatching {
            val decimals = decimalsFor(currency)
            val bd = BigDecimal(normalized)
            if (bd.signum() < 0) return@runCatching null
            bd.setScale(decimals, RoundingMode.HALF_UP)
                .movePointRight(decimals)
                .longValueExact()
        }.getOrNull()
    }

    fun formatMinor(amountMinor: Long, decimals: Int = 2, currency: String? = null): String {
        val bd = BigDecimal.valueOf(amountMinor, decimals)
        val symbols = DecimalFormatSymbols(Locale.US)
        val pattern = if (decimals == 3) "#,##0.000" else "#,##0.00"
        val formatted = DecimalFormat(pattern, symbols).format(bd)
        return if (!currency.isNullOrBlank()) "$formatted ${currency.uppercase(Locale.US)}" else formatted
    }

    fun toExactDecimalString(amountMinor: Long, decimals: Int = 2): String =
        BigDecimal.valueOf(amountMinor, decimals).toPlainString()

    fun safeCsvCell(value: String?): String {
        val raw = value ?: ""
        val neutralized = if (raw.firstOrNull() in setOf('=', '+', '-', '@', '\t', '\r')) "'$raw" else raw
        return "\"${neutralized.replace("\"", "\"\"")}\""
    }
}
