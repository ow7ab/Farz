package com.farz.smartorganizer.engine

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.farz.smartorganizer.R
import com.farz.smartorganizer.data.local.dao.ReceiptArchiveRow
import com.farz.smartorganizer.data.local.entity.RecognitionStatus
import com.farz.smartorganizer.data.local.entity.TransactionDirection
import com.farz.smartorganizer.util.LocaleHelper
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Offline report exporter writing localized CSV, multi-page PDF, and valid OOXML Excel (.xlsx) files
 * strictly inside cacheDir/exports/ (shared safely via scoped FileProvider).
 */
object ReportExporter {

    private const val STALE_EXPORT_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply {
            mkdirs()
            // Clean up stale cached report exports older than 24h
            val cutoff = System.currentTimeMillis() - STALE_EXPORT_MAX_AGE_MS
            listFiles()?.forEach { file ->
                if (file.isFile && file.lastModified() < cutoff) {
                    runCatching { file.delete() }
                }
            }
        }

    private fun directionLabel(lctx: Context, dir: TransactionDirection): String = when (dir) {
        TransactionDirection.INCOMING -> lctx.getString(R.string.dir_incoming)
        TransactionDirection.OUTGOING -> lctx.getString(R.string.dir_outgoing)
        TransactionDirection.UNKNOWN -> lctx.getString(R.string.dir_unknown)
    }

    private fun statusLabel(lctx: Context, status: RecognitionStatus): String = when (status) {
        RecognitionStatus.HIGH_CONFIDENCE -> lctx.getString(R.string.status_high)
        RecognitionStatus.REQUIRES_REVIEW -> lctx.getString(R.string.status_review)
        RecognitionStatus.NOT_RECOGNIZED -> lctx.getString(R.string.status_unrecognized)
    }

    fun exportCsv(
        context: Context,
        periodLabel: String,
        rows: List<ReceiptArchiveRow>,
        snapshot: AnalyticsSnapshot,
        language: String = LocaleHelper.getSavedLanguage(context)
    ): File {
        val lctx = LocaleHelper.localizedContext(context, language)
        val out = File(exportsDir(context), "FARZ_Report_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        // UTF-8 BOM so Excel opens Arabic characters properly
        sb.append('\uFEFF')
        sb.appendLine("${MoneyUtils.safeCsvCell(lctx.getString(R.string.reports_col_period))},${MoneyUtils.safeCsvCell(periodLabel)}")
        sb.appendLine(
            listOf(
                lctx.getString(R.string.reports_col_currency),
                lctx.getString(R.string.reports_col_incoming),
                lctx.getString(R.string.reports_col_outgoing),
                lctx.getString(R.string.reports_col_net),
                lctx.getString(R.string.reports_col_in_count),
                lctx.getString(R.string.reports_col_out_count)
            ).joinToString(",") { MoneyUtils.safeCsvCell(it) }
        )
        for (s in snapshot.currencySummaries) {
            sb.appendLine(
                listOf(
                    MoneyUtils.safeCsvCell(s.currency),
                    MoneyUtils.toExactDecimalString(s.incomingMinor, s.decimals),
                    MoneyUtils.toExactDecimalString(s.outgoingMinor, s.decimals),
                    MoneyUtils.toExactDecimalString(s.netMinor, s.decimals),
                    s.incomingCount.toString(),
                    s.outgoingCount.toString()
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine(
            listOf(
                lctx.getString(R.string.reports_col_date),
                lctx.getString(R.string.reports_col_time),
                lctx.getString(R.string.reports_col_bank),
                lctx.getString(R.string.reports_col_direction),
                lctx.getString(R.string.reports_col_amount),
                lctx.getString(R.string.reports_col_currency),
                lctx.getString(R.string.reports_col_reference),
                lctx.getString(R.string.reports_col_sender),
                lctx.getString(R.string.reports_col_recipient),
                lctx.getString(R.string.reports_col_status),
                lctx.getString(R.string.reports_col_confirmed),
                lctx.getString(R.string.reports_col_duplicate)
            ).joinToString(",") { MoneyUtils.safeCsvCell(it) }
        )
        val yes = lctx.getString(R.string.reports_yes)
        val no = lctx.getString(R.string.reports_no)
        val missing = lctx.getString(R.string.reports_missing)
        for (r in rows) {
            val amountStr = r.amountMinor?.let { MoneyUtils.toExactDecimalString(it, r.currencyDecimals) } ?: ""
            sb.appendLine(
                listOf(
                    MoneyUtils.safeCsvCell(r.transactionDate ?: missing),
                    MoneyUtils.safeCsvCell(r.transactionTime ?: ""),
                    MoneyUtils.safeCsvCell(r.bankName ?: ""),
                    MoneyUtils.safeCsvCell(directionLabel(lctx, r.direction)),
                    amountStr,
                    MoneyUtils.safeCsvCell(r.currency ?: ""),
                    MoneyUtils.safeCsvCell(r.referenceNumber ?: ""),
                    MoneyUtils.safeCsvCell(r.senderName ?: ""),
                    MoneyUtils.safeCsvCell(r.recipientName ?: ""),
                    MoneyUtils.safeCsvCell(statusLabel(lctx, r.recognitionStatus)),
                    MoneyUtils.safeCsvCell(if (r.isConfirmed) yes else no),
                    MoneyUtils.safeCsvCell(if (r.isDuplicateExcluded) yes else no)
                ).joinToString(",")
            )
        }
        out.writeText(sb.toString(), Charsets.UTF_8)
        return out
    }

    fun exportPdf(
        context: Context,
        periodLabel: String,
        rows: List<ReceiptArchiveRow>,
        snapshot: AnalyticsSnapshot,
        language: String = LocaleHelper.getSavedLanguage(context)
    ): File {
        val lctx = LocaleHelper.localizedContext(context, language)
        val isArabic = LocaleHelper.normalizeLanguage(language) == LocaleHelper.LANG_AR
        val out = File(exportsDir(context), "FARZ_Report_${System.currentTimeMillis()}.pdf")
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val marginX = 32f
        val drawX = if (isArabic) pageWidth - marginX else marginX
        val align = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT

        // Unified FARZ master brand blue (#1D4ED8)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
            textSize = 18f
            isFakeBoldText = true
            textAlign = align
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            isFakeBoldText = true
            textAlign = align
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 9.5f
            textAlign = align
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 44f

        canvas.drawText(lctx.getString(R.string.reports_title_doc), drawX, y, titlePaint)
        y += 20f
        canvas.drawText(
            lctx.getString(R.string.reports_doc_summary, periodLabel, snapshot.confirmedReceiptCount, snapshot.requiresReviewCount),
            drawX,
            y,
            bodyPaint
        )
        y += 22f

        canvas.drawText(lctx.getString(R.string.reports_doc_totals_heading), drawX, y, headerPaint)
        y += 16f
        for (s in snapshot.currencySummaries) {
            val inStr = MoneyUtils.formatMinor(s.incomingMinor, s.decimals, s.currency)
            val outStr = MoneyUtils.formatMinor(s.outgoingMinor, s.decimals, s.currency)
            val netStr = MoneyUtils.formatMinor(s.netMinor, s.decimals, s.currency)
            val summaryLine = if (isArabic) {
                "${s.currency}  |  وارد: $inStr (${s.incomingCount})  |  صادر: $outStr (${s.outgoingCount})  |  صافي: $netStr"
            } else {
                "${s.currency}  |  In: $inStr (${s.incomingCount})  |  Out: $outStr (${s.outgoingCount})  |  Net: $netStr"
            }
            canvas.drawText(summaryLine, drawX, y, bodyPaint)
            y += 14f
        }
        y += 14f
        val colsHeader = listOf(
            lctx.getString(R.string.reports_col_date),
            lctx.getString(R.string.reports_col_bank),
            lctx.getString(R.string.reports_col_direction),
            lctx.getString(R.string.reports_col_amount),
            lctx.getString(R.string.reports_col_reference),
            lctx.getString(R.string.reports_col_status)
        ).joinToString(" | ")
        canvas.drawText(colsHeader, drawX, y, headerPaint)
        y += 14f

        val missing = lctx.getString(R.string.reports_missing)
        for (r in rows) {
            if (y > pageHeight - 40f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 40f
                canvas.drawText(lctx.getString(R.string.reports_doc_continued, pageNum), drawX, y, headerPaint)
                y += 18f
            }
            val amt = r.amountMinor?.let { MoneyUtils.formatMinor(it, r.currencyDecimals, r.currency) } ?: missing
            val line = "${r.transactionDate ?: missing} | ${r.bankName ?: "-"} | ${directionLabel(lctx, r.direction)} | $amt | ${r.referenceNumber ?: "-"} | ${statusLabel(lctx, r.recognitionStatus)}"
            canvas.drawText(line.take(96), drawX, y, bodyPaint)
            y += 13f
        }
        doc.finishPage(page)
        FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
        return out
    }

    /**
     * Generates a valid Office Open XML (.xlsx) workbook using pure Kotlin ZipOutputStream
     * (zero Apache POI bloat, fast CI builds, small APK size).
     */
    fun exportXlsx(
        context: Context,
        periodLabel: String,
        rows: List<ReceiptArchiveRow>,
        snapshot: AnalyticsSnapshot,
        language: String = LocaleHelper.getSavedLanguage(context)
    ): File {
        val lctx = LocaleHelper.localizedContext(context, language)
        val isArabic = LocaleHelper.normalizeLanguage(language) == LocaleHelper.LANG_AR
        val out = File(exportsDir(context), "FARZ_Report_${System.currentTimeMillis()}.xlsx")
        val sheetRows = mutableListOf<List<String>>()
        sheetRows.add(listOf(lctx.getString(R.string.reports_title_doc), periodLabel))
        sheetRows.add(
            listOf(
                lctx.getString(R.string.reports_col_currency),
                lctx.getString(R.string.reports_col_incoming),
                lctx.getString(R.string.reports_col_outgoing),
                lctx.getString(R.string.reports_col_net),
                lctx.getString(R.string.reports_col_in_count),
                lctx.getString(R.string.reports_col_out_count)
            )
        )
        for (s in snapshot.currencySummaries) {
            sheetRows.add(
                listOf(
                    s.currency,
                    MoneyUtils.toExactDecimalString(s.incomingMinor, s.decimals),
                    MoneyUtils.toExactDecimalString(s.outgoingMinor, s.decimals),
                    MoneyUtils.toExactDecimalString(s.netMinor, s.decimals),
                    s.incomingCount.toString(),
                    s.outgoingCount.toString()
                )
            )
        }
        sheetRows.add(emptyList())
        sheetRows.add(
            listOf(
                lctx.getString(R.string.reports_col_date),
                lctx.getString(R.string.reports_col_time),
                lctx.getString(R.string.reports_col_bank),
                lctx.getString(R.string.reports_col_direction),
                lctx.getString(R.string.reports_col_amount),
                lctx.getString(R.string.reports_col_currency),
                lctx.getString(R.string.reports_col_reference),
                lctx.getString(R.string.reports_col_sender),
                lctx.getString(R.string.reports_col_recipient),
                lctx.getString(R.string.reports_col_status),
                lctx.getString(R.string.reports_col_confirmed)
            )
        )
        val yes = lctx.getString(R.string.reports_yes)
        val no = lctx.getString(R.string.reports_no)
        val missing = lctx.getString(R.string.reports_missing)
        for (r in rows) {
            sheetRows.add(
                listOf(
                    r.transactionDate ?: missing,
                    r.transactionTime ?: "",
                    r.bankName ?: "",
                    directionLabel(lctx, r.direction),
                    r.amountMinor?.let { MoneyUtils.toExactDecimalString(it, r.currencyDecimals) } ?: "",
                    r.currency ?: "",
                    r.referenceNumber ?: "",
                    r.senderName ?: "",
                    r.recipientName ?: "",
                    statusLabel(lctx, r.recognitionStatus),
                    if (r.isConfirmed) yes else no
                )
            )
        }

        val sheetName = if (isArabic) "تقرير فرز" else "FARZ Report"
        ZipOutputStream(FileOutputStream(out)).use { zip ->
            zip.writeTextEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            )
            zip.writeTextEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            zip.writeTextEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="$sheetName" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            zip.writeTextEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            )
            zip.writeTextEntry("xl/worksheets/sheet1.xml", buildSheetXml(sheetRows, rightToLeft = isArabic))
        }
        return out
    }

    private fun buildSheetXml(rows: List<List<String>>, rightToLeft: Boolean): String {
        val sb = StringBuilder()
        val rtlAttr = if (rightToLeft) " rightToLeft=\"1\"" else ""
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView workbookViewId="0"$rtlAttr/></sheetViews><sheetData>""")
        rows.forEachIndexed { rowIdx, cols ->
            val rNum = rowIdx + 1
            sb.append("""<row r="$rNum">""")
            cols.forEachIndexed { colIdx, value ->
                val ref = "${colLetter(colIdx)}$rNum"
                val escaped = xmlEscape(value)
                sb.append("""<c r="$ref" t="inlineStr"><is><t>$escaped</t></is></c>""")
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        do {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        } while (n >= 0)
        return sb.toString()
    }

    private fun xmlEscape(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun ZipOutputStream.writeTextEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }
}
