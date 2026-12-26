package com.farz.smartorganizer.engine

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.farz.smartorganizer.data.local.dao.ReceiptArchiveRow
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Offline report exporter writing CSV, multi-page PDF, and valid OOXML Excel (.xlsx) files
 * strictly inside cacheDir/exports/ (shared safely via scoped FileProvider).
 */
object ReportExporter {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun exportCsv(
        context: Context,
        periodLabel: String,
        rows: List<ReceiptArchiveRow>,
        snapshot: AnalyticsSnapshot
    ): File {
        val out = File(exportsDir(context), "FARZ_Report_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        // UTF-8 BOM so Excel opens Arabic characters properly
        sb.append('\uFEFF')
        sb.appendLine("Report Period,${MoneyUtils.safeCsvCell(periodLabel)}")
        sb.appendLine("Currency,Incoming Total,Outgoing Total,Net Difference,Incoming Count,Outgoing Count")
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
        sb.appendLine("Date,Time,Bank,Direction,Amount,Currency,Reference,Sender,Recipient,Status,Confirmed,DuplicateExcluded")
        for (r in rows) {
            val amountStr = r.amountMinor?.let { MoneyUtils.toExactDecimalString(it, r.currencyDecimals) } ?: ""
            sb.appendLine(
                listOf(
                    MoneyUtils.safeCsvCell(r.transactionDate ?: "MISSING"),
                    MoneyUtils.safeCsvCell(r.transactionTime ?: ""),
                    MoneyUtils.safeCsvCell(r.bankName ?: ""),
                    MoneyUtils.safeCsvCell(r.direction.name),
                    amountStr,
                    MoneyUtils.safeCsvCell(r.currency ?: ""),
                    MoneyUtils.safeCsvCell(r.referenceNumber ?: ""),
                    MoneyUtils.safeCsvCell(r.senderName ?: ""),
                    MoneyUtils.safeCsvCell(r.recipientName ?: ""),
                    MoneyUtils.safeCsvCell(r.recognitionStatus.name),
                    r.isConfirmed.toString(),
                    r.isDuplicateExcluded.toString()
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
        snapshot: AnalyticsSnapshot
    ): File {
        val out = File(exportsDir(context), "FARZ_Report_${System.currentTimeMillis()}.pdf")
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val titlePaint = Paint().apply {
            color = Color.parseColor("#CA2851")
            textSize = 18f
            isFakeBoldText = true
        }
        val headerPaint = Paint().apply {
            color = Color.BLACK
            textSize = 11f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 9.5f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 44f

        canvas.drawText("FARZ - Financial Receipt Report", 32f, y, titlePaint)
        y += 20f
        canvas.drawText("Period: $periodLabel  |  Confirmed: ${snapshot.confirmedReceiptCount}  |  Review: ${snapshot.requiresReviewCount}", 32f, y, bodyPaint)
        y += 22f

        canvas.drawText("Totals Grouped by Currency (Exact Minor Units)", 32f, y, headerPaint)
        y += 16f
        for (s in snapshot.currencySummaries) {
            val inStr = MoneyUtils.formatMinor(s.incomingMinor, s.decimals, s.currency)
            val outStr = MoneyUtils.formatMinor(s.outgoingMinor, s.decimals, s.currency)
            val netStr = MoneyUtils.formatMinor(s.netMinor, s.decimals, s.currency)
            canvas.drawText("${s.currency}  |  In: $inStr (${s.incomingCount})  |  Out: $outStr (${s.outgoingCount})  |  Net: $netStr", 32f, y, bodyPaint)
            y += 14f
        }
        y += 14f
        canvas.drawText("Date | Bank | Direction | Amount | Ref | Status", 32f, y, headerPaint)
        y += 14f

        for (r in rows) {
            if (y > pageHeight - 40f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 40f
                canvas.drawText("FARZ Report (cont. page $pageNum)", 32f, y, headerPaint)
                y += 18f
            }
            val amt = r.amountMinor?.let { MoneyUtils.formatMinor(it, r.currencyDecimals, r.currency) } ?: "MISSING"
            val line = "${r.transactionDate ?: "NO-DATE"} | ${r.bankName ?: "-"} | ${r.direction.name} | $amt | ${r.referenceNumber ?: "-"} | ${r.recognitionStatus.name}"
            canvas.drawText(line.take(96), 32f, y, bodyPaint)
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
        snapshot: AnalyticsSnapshot
    ): File {
        val out = File(exportsDir(context), "FARZ_Report_${System.currentTimeMillis()}.xlsx")
        val sheetRows = mutableListOf<List<String>>()
        sheetRows.add(listOf("FARZ Financial Receipt Report", periodLabel))
        sheetRows.add(listOf("Currency", "Incoming Total", "Outgoing Total", "Net Difference", "Incoming Count", "Outgoing Count"))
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
        sheetRows.add(listOf("Date", "Time", "Bank", "Direction", "Amount", "Currency", "Reference", "Sender", "Recipient", "Status", "Confirmed"))
        for (r in rows) {
            sheetRows.add(
                listOf(
                    r.transactionDate ?: "MISSING",
                    r.transactionTime ?: "",
                    r.bankName ?: "",
                    r.direction.name,
                    r.amountMinor?.let { MoneyUtils.toExactDecimalString(it, r.currencyDecimals) } ?: "",
                    r.currency ?: "",
                    r.referenceNumber ?: "",
                    r.senderName ?: "",
                    r.recipientName ?: "",
                    r.recognitionStatus.name,
                    r.isConfirmed.toString()
                )
            )
        }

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
  <sheets><sheet name="FARZ Report" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            zip.writeTextEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            )
            zip.writeTextEntry("xl/worksheets/sheet1.xml", buildSheetXml(sheetRows))
        }
        return out
    }

    private fun buildSheetXml(rows: List<List<String>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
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
