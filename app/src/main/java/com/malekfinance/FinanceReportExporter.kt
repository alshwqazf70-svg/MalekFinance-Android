package com.malekfinance

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FinanceReportExporter {
    fun writeCsv(output: OutputStream, wallet: FinanceWallet, transactions: List<FinanceTransaction>, newestFirst: Boolean? = null) {
        output.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        output.writer(StandardCharsets.UTF_8).use { writer ->
            writer.appendLine("التاريخ,النوع,المبلغ,العملة,التصنيف,الوصف")
            orderedRows(wallet, transactions, newestFirst, defaultNewestFirst = false)
                .forEach { row ->
                    writer.appendLine(listOf(
                        dateText(row.createdAt),
                        kindLabel(row.kind),
                        decimalAmount(row.amountMinor),
                        row.currencyCode,
                        row.category,
                        row.note
                    ).joinToString(",") { csvCell(it) })
                }
            writer.flush()
        }
    }

    fun writeXlsx(output: OutputStream, wallet: FinanceWallet, transactions: List<FinanceTransaction>, newestFirst: Boolean? = null) {
        val rows = buildList {
            add(listOf("التاريخ", "النوع", "المبلغ", "العملة", "التصنيف", "الوصف"))
            orderedRows(wallet, transactions, newestFirst, defaultNewestFirst = false)
                .forEach { add(listOf(dateText(it.createdAt), kindLabel(it.kind), decimalAmount(it.amountMinor), it.currencyCode, it.category, it.note)) }
        }
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="العمليات" sheetId="1" r:id="rId1"/></sheets></workbook>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val xml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                rows.forEachIndexed { rowIndex, row ->
                    append("<row r=\"").append(rowIndex + 1).append("\">")
                    row.forEachIndexed { columnIndex, value ->
                        val cellRef = columnName(columnIndex + 1) + (rowIndex + 1)
                        // Excel stores numeric cells with only 15 significant digits.
                        // Keep larger exact monetary values as text instead of rounding money.
                        val numericAmount = if (rowIndex > 0 && columnIndex == 2) value.toBigDecimalOrNull() else null
                        if (numericAmount != null && numericAmount.precision() <= 15) {
                            val numeric = numericAmount
                            append("<c r=\"").append(cellRef).append("\"><v>")
                                .append(numeric.toPlainString()).append("</v></c>")
                        } else {
                            append("<c r=\"").append(cellRef)
                                .append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                                .append(xmlEscape(value)).append("</t></is></c>")
                        }
                    }
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            }
            zip.write(xml.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
        }
    }

    fun writePdf(output: OutputStream, wallet: FinanceWallet, transactions: List<FinanceTransaction>, newestFirst: Boolean? = null) {
        val rows = orderedRows(wallet, transactions, newestFirst, defaultNewestFirst = true)
        val lines = buildList {
            add("تقرير مالي — ${wallet.name} (${wallet.currencyCode})")
            add("عدد العمليات: ${rows.size}")
            add(" ")
            rows.forEach { add("${dateText(it.createdAt)} | ${kindLabel(it.kind)} | ${decimalAmount(it.amountMinor)} ${it.currencyCode} | ${it.category} | ${it.note}") }
        }
        val document = PdfDocument()
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = android.graphics.Color.BLACK }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 16f; color = android.graphics.Color.BLACK; isFakeBoldText = true }
        try {
            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
            var y = 40
            lines.forEachIndexed { index, line ->
                val paint = if (index == 0) titlePaint else textPaint
                val layout = StaticLayout.Builder.obtain(line, 0, line.length, paint, 535)
                    .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                    .setTextDirection(TextDirectionHeuristics.RTL)
                    .setIncludePad(false)
                    .build()
                // A single long note may exceed a whole page. Split at actual layout
                // line boundaries rather than moving it once and silently clipping it.
                var firstLine = 0
                while (firstLine < layout.lineCount) {
                    val top = layout.getLineTop(firstLine)
                    val firstHeight = layout.getLineBottom(firstLine) - top
                    if (y + firstHeight > 800 && y > 40) {
                        document.finishPage(page)
                        pageNumber += 1
                        page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                        y = 40
                    }
                    var lastLine = firstLine
                    while (lastLine + 1 < layout.lineCount && layout.getLineBottom(lastLine + 1) - top <= 800 - y) lastLine++
                    val height = layout.getLineBottom(lastLine) - top
                    page.canvas.save()
                    page.canvas.clipRect(30, y, 565, y + height)
                    page.canvas.translate(30f, (y - top).toFloat())
                    layout.draw(page.canvas)
                    page.canvas.restore()
                    y += height
                    firstLine = lastLine + 1
                }
                y += 8
            }
            document.finishPage(page)
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    private fun orderedRows(
        wallet: FinanceWallet,
        transactions: List<FinanceTransaction>,
        newestFirst: Boolean?,
        defaultNewestFirst: Boolean
    ): List<FinanceTransaction> {
        val descending = newestFirst ?: defaultNewestFirst
        val matching = transactions.filter { it.walletId == wallet.id && it.currencyCode == wallet.currencyCode }
        return if (descending) matching.sortedByDescending { it.createdAt } else matching.sortedBy { it.createdAt }
    }

    private fun kindLabel(kind: String): String = when (kind) {
        "INCOME" -> "دخل"
        "EXPENSE" -> "مصروف"
        "DEBT_ISSUED" -> "سلفة/دين دفعته"
        "DEBT_RECEIVED" -> "قرض/دين استلمته"
        "SAVINGS_CONTRIBUTION" -> "إيداع ادخار"
        "SAVINGS_WITHDRAWAL" -> "سحب من الادخار"
        else -> "عملية أخرى"
    }

    private fun decimalAmount(minor: Long) =
        java.math.BigDecimal.valueOf(minor, 2).toPlainString()

    private fun csvCell(value: String): String {
        // Ignore leading whitespace/control characters when detecting spreadsheet formulas.
        val firstMeaningful = value.dropWhile { it.isWhitespace() || it == '\uFEFF' }.firstOrNull()
        val formulaLike = firstMeaningful == '=' || firstMeaningful == '+' ||
            firstMeaningful == '-' || firstMeaningful == '@'
        val safe = if (formulaLike) "'$value" else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }

    private fun dateText(timestamp: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply { timeZone = FinanceTime.timeZone() }.format(Date(timestamp))

    // XML 1.0 forbids these code points even inside an escaped text node.
    private fun xmlEscape(value: String): String = value
        .replace(Regex("[\u0000-\u0008\u000B\u000C\u000E-\u001F\uFFFE\uFFFF]"), "")
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&apos;")

    private fun columnName(number: Int): String {
        var n = number
        val result = StringBuilder()
        while (n > 0) {
            val remainder = (n - 1) % 26
            result.insert(0, ('A'.code + remainder).toChar())
            n = (n - 1) / 26
        }
        return result.toString()
    }
}
