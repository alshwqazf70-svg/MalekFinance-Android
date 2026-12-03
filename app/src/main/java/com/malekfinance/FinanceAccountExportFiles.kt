package com.malekfinance

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.math.BigInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Creates real PDF and XLSX files from the same account-scoped ledger events used by sharing. */
object FinanceAccountExportFiles {
    private const val PDF_WIDTH = 595
    private const val PDF_HEIGHT = 842

    private data class ExportRow(
        val number: Int,
        val day: String,
        val date: String,
        val time: String,
        val type: String,
        val description: String,
        val amountMinor: Long,
        val balanceMinor: BigInteger
    )

    private data class ExportTotals(
        val owedToMe: BigInteger,
        val owedByMe: BigInteger,
        val cashIncome: BigInteger,
        val cashExpense: BigInteger,
        val balance: BigInteger
    )

    private fun rows(events: List<FinanceAccountEvent>): Pair<List<ExportRow>, ExportTotals> {
        val ordered = events.sortedWith(compareBy<FinanceAccountEvent> { it.timestamp }.thenBy { it.key })
        var balance = BigInteger.ZERO
        var owedToMe = BigInteger.ZERO
        var owedByMe = BigInteger.ZERO
        var cashIncome = BigInteger.ZERO
        var cashExpense = BigInteger.ZERO
        val result = ordered.mapIndexed { index, event ->
            val amount = BigInteger.valueOf(event.amountMinor)
            if (!event.cashMovement) {
                if (event.credit) balance += amount else balance -= amount
            }
            if (event.cashMovement && event.credit) cashIncome += amount
            if (event.cashMovement && !event.credit) cashExpense += amount
            if (!event.cashMovement && event.credit && !event.payment) owedToMe += amount
            if (!event.cashMovement && !event.credit && !event.payment) owedByMe += amount
            val stamp = FinancePersonStatements.dateTime(event.timestamp)
            val dateTime = stamp.substringAfter("|", stamp).trim()
            val direction = when {
                event.cashMovement && event.credit -> "دخل نقدي مسجل"
                event.cashMovement -> "مصروف نقدي مسجل"
                event.payment && event.credit -> "سداد مني"
                event.payment -> "سداد مستلم"
                event.purchase -> "شراء آجل / مبلغ مستحق"
                event.credit -> "مبلغ مستحق لي"
                else -> "مبلغ مستحق عليّ"
            }
            ExportRow(
                index + 1, stamp.substringBefore("|").trim(),
                dateTime.substringBefore(" "), dateTime.substringAfter(" ", ""),
                direction, event.description, event.amountMinor, balance
            )
        }
        return result to ExportTotals(owedToMe, owedByMe, cashIncome, cashExpense, balance)
    }

    fun createPdf(context: Context, account: FinanceAccount, events: List<FinanceAccountEvent>): File {
        val file = exportFile(context, account, "pdf")
        val report = FinanceAccountShareReport.build(account, events)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(30, 30, 34)
            textSize = 11f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val contentWidth = PDF_WIDTH - 72
        val layout = StaticLayout.Builder.obtain(report, 0, report.length, textPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(true)
            .setLineSpacing(4f, 1.12f)
            .build()
        val top = 48
        val bottom = 48
        val pageContentHeight = PDF_HEIGHT - top - bottom
        val pageCount = maxOf(1, (layout.height + pageContentHeight - 1) / pageContentHeight)
        val document = PdfDocument()
        try {
            for (pageNumber in 0 until pageCount) {
                val pageInfo = PdfDocument.PageInfo.Builder(PDF_WIDTH, PDF_HEIGHT, pageNumber + 1).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(android.graphics.Color.WHITE)
                val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(185, 143, 55)
                    strokeWidth = 2f
                }
                canvas.drawLine(36f, 28f, (PDF_WIDTH - 36).toFloat(), 28f, accent)
                canvas.save()
                canvas.clipRect(36, top, PDF_WIDTH - 36, PDF_HEIGHT - bottom)
                canvas.translate(36f, (top - pageNumber * pageContentHeight).toFloat())
                layout.draw(canvas)
                canvas.restore()
                val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.DKGRAY
                    textSize = 9f
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("MK Finance  •  ${pageNumber + 1} / $pageCount", PDF_WIDTH / 2f, (PDF_HEIGHT - 22).toFloat(), footer)
                document.finishPage(page)
            }
            FileOutputStream(file).use { document.writeTo(it) }
        } finally {
            document.close()
        }
        return file
    }

    fun createExcel(context: Context, account: FinanceAccount, events: List<FinanceAccountEvent>): File {
        val file = exportFile(context, account, "xlsx")
        FileOutputStream(file).use { output -> writeExcel(output, account, events) }
        return file
    }

    fun writeExcel(output: java.io.OutputStream, account: FinanceAccount, events: List<FinanceAccountEvent>) {
        val (rows, totals) = rows(events)
        ZipOutputStream(output).use { zip ->
            zip.writeEntry("[Content_Types].xml", contentTypes)
            zip.writeEntry("_rels/.rels", packageRels)
            zip.writeEntry("xl/workbook.xml", workbookXml)
            zip.writeEntry("xl/_rels/workbook.xml.rels", workbookRels)
            zip.writeEntry("xl/styles.xml", stylesXml)
            zip.writeEntry("xl/worksheets/sheet1.xml", sheetXml(account, rows, totals))
        }
    }

    fun shareIntent(context: Context, file: File, mimeType: String, subject: String): android.content.Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(android.content.Intent.EXTRA_SUBJECT, subject)
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newUri(context.contentResolver, file.name, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun exportFile(context: Context, account: FinanceAccount, extension: String): File {
        val directory = File(context.cacheDir, "account_exports").apply { mkdirs() }
        val safeName = account.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").trim('_').take(48).ifBlank { "account" }
        return File(directory, "MK_Finance_${safeName}_${System.currentTimeMillis()}.$extension")
    }

    private fun xml(value: String): String = buildString {
        value.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch == '\n' || ch == '\r' || ch == '\t' || ch.code >= 0x20) append(ch)
            }
        }
    }

    private fun column(index: Int): String {
        var n = index + 1
        val out = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            out.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return out.reverse().toString()
    }

    private fun cell(row: Int, col: Int, value: String, style: Int = 0): String =
        "<c r=\"${column(col)}$row\" s=\"$style\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${xml(value)}</t></is></c>"

    private fun numberCell(row: Int, col: Int, value: String, style: Int = 2): String =
        "<c r=\"${column(col)}$row\" s=\"$style\"><v>$value</v></c>"

    private fun moneyCell(row: Int, col: Int, value: BigDecimal): String {
        val normalized = value.stripTrailingZeros()
        return if (normalized.precision() <= 15) {
            numberCell(row, col, value.toPlainString())
        } else {
            cell(row, col, value.toPlainString())
        }
    }

    private fun sheetXml(account: FinanceAccount, rows: List<ExportRow>, totals: ExportTotals): String {
        val output = StringBuilder()
        var row = 1
        fun add(vararg cells: String) {
            output.append("<row r=\"$row\">").append(cells.joinToString("")).append("</row>")
            row++
        }
        add(cell(row, 0, "كشف حساب تفصيلي — MK Finance", 1))
        add(cell(row, 0, "اسم الحساب: ${account.name}", 1))
        add(cell(row, 0, "التصنيف: ${FinanceExportData.accountType(account)}"))
        add(cell(row, 0, "العملة: ${account.currencyCode}"))
        val generated = FinancePersonStatements.dateTime(System.currentTimeMillis())
        add(cell(row, 0, "تاريخ ووقت إعداد الكشف: $generated"))
        add(cell(row, 0, "عدد العمليات: ${rows.size}"))
        row++
        add(
            cell(row, 0, "رقم العملية", 1), cell(row, 1, "اليوم", 1),
            cell(row, 2, "التاريخ", 1), cell(row, 3, "الوقت", 1),
            cell(row, 4, "نوع العملية", 1), cell(row, 5, "الوصف والتفاصيل", 1),
            cell(row, 6, "المبلغ (${account.currencyCode})", 1),
            cell(row, 7, "رصيد المستحقات بعد الحركة (${account.currencyCode})", 1)
        )
        rows.forEach { item ->
            add(
                numberCell(row, 0, item.number.toString(), 0),
                cell(row, 1, item.day), cell(row, 2, item.date), cell(row, 3, item.time),
                cell(row, 4, item.type), cell(row, 5, item.description),
                moneyCell(row, 6, BigDecimal.valueOf(item.amountMinor, 2)),
                moneyCell(row, 7, BigDecimal(item.balanceMinor, 2))
            )
        }
        row++
        add(cell(row, 0, "الملخص النهائي", 1))
        add(cell(row, 0, "إجمالي الحركات التي أضافت مستحقاً لي"), moneyCell(row, 1, BigDecimal(totals.owedToMe, 2)))
        add(cell(row, 0, "إجمالي الحركات التي أضافت مستحقاً عليّ"), moneyCell(row, 1, BigDecimal(totals.owedByMe, 2)))
        add(cell(row, 0, "إجمالي الدخل النقدي المسجل"), moneyCell(row, 1, BigDecimal(totals.cashIncome, 2)))
        add(cell(row, 0, "إجمالي المصروف النقدي المسجل"), moneyCell(row, 1, BigDecimal(totals.cashExpense, 2)))
        add(cell(row, 0, "صافي المستحقات الحالي بعد السداد"), moneyCell(row, 1, BigDecimal(totals.balance, 2)))
        add(cell(row, 0, "كشف من السجلات المدخلة في التطبيق للمراجعة بين الطرفين، وليس إثباتاً مصرفياً."))
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<sheetViews><sheetView workbookViewId="0" rightToLeft="1"/></sheetViews>
<cols>
<col min="1" max="1" width="13" customWidth="1"/><col min="2" max="2" width="18" customWidth="1"/>
<col min="3" max="3" width="15" customWidth="1"/><col min="4" max="4" width="13" customWidth="1"/>
<col min="5" max="5" width="25" customWidth="1"/><col min="6" max="6" width="42" customWidth="1"/>
<col min="7" max="8" width="23" customWidth="1"/>
</cols><sheetData>$output</sheetData></worksheet>"""
    }

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private val packageRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="كشف الحساب" sheetId="1" r:id="rId1"/></sheets></workbook>"""

    private val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="2"><font><sz val="11"/><name val="Arial"/></font><font><b/><sz val="12"/><color rgb="FFB98F37"/><name val="Arial"/></font></fonts>
<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>
<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="3"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/><xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/></cellXfs>
<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>"""
}
