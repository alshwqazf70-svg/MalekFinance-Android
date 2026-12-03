package com.malekfinance

import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FinanceReportExporter {
    private val headers = listOf("التاريخ", "النوع", "المبلغ", "العملة", "التصنيف", "الوصف", "الحساب", "نوع الحساب", "رقم العملية", "تسلسل")

    fun writeCsv(output: OutputStream, wallet: FinanceWallet, transactions: List<FinanceTransaction>, newestFirst: Boolean? = null, options: FinanceExportOptions? = null) {
        val rows = orderedRows(wallet, transactions, newestFirst, true, options)
        output.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        output.writer(StandardCharsets.UTF_8).use { writer ->
            // A rectangular, importable table, not summary rows interleaved with transactions.
            writer.write(headers.joinToString(",") + "\r\n")
            rows.forEachIndexed { index, row ->
                writer.write(cells(row, index, options?.accounts.orEmpty()).joinToString(",") { csvCell(it) } + "\r\n")
            }
        }
    }

    fun writeXlsx(output: OutputStream, wallet: FinanceWallet, transactions: List<FinanceTransaction>, newestFirst: Boolean? = null, options: FinanceExportOptions? = null) {
        val rows = orderedRows(wallet, transactions, newestFirst, true, options)
        val order = options?.sort ?: if (newestFirst != false) FinanceTransactionSort.NEWEST else FinanceTransactionSort.OLDEST
        val summary = FinanceExportData.snapshot(wallet, rows, order)
        val last = rows.size + 1
        ZipOutputStream(output).use { zip ->
            fun entry(name: String, text: String) {
                zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray(StandardCharsets.UTF_8)); zip.closeEntry()
            }
            val tableType = if (rows.isNotEmpty()) """<Override PartName="/xl/tables/table1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.table+xml"/>""" else ""
            entry("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>$tableType</Types>""")
            entry("_rels/.rels", """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            entry("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><bookViews><workbookView/></bookViews><sheets><sheet name="العمليات" sheetId="1" r:id="rId1"/><sheet name="ملخص التقرير" sheetId="2" r:id="rId2"/></sheets><definedNames><definedName name="_xlnm.Print_Titles" localSheetId="0">'العمليات'!$1:$1</definedName></definedNames></workbook>""")
            entry("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            entry("xl/styles.xml", styles)
            val sheet = buildString {
                append("""<?xml version="1.0" encoding="UTF-8"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><dimension ref="A1:J$last"/><sheetViews><sheetView rightToLeft="1" showGridLines="0" workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><sheetFormatPr defaultRowHeight="32"/><cols>""")
                listOf(24, 22, 23, 12, 24, 64, 30, 20, 18, 12).forEachIndexed { index, width -> append("<col min=\"${index + 1}\" max=\"${index + 1}\" width=\"$width\" customWidth=\"1\"/>") }
                append("</cols><sheetData><row r=\"1\" ht=\"30\" customHeight=\"1\">")
                headers.forEachIndexed { index, text -> append(textCell(columnName(index + 1) + "1", text, 1)) }
                append("</row>")
                rows.forEachIndexed { index, row ->
                    val number = index + 2
                    val lines = (row.note.split('\n').sumOf { (it.length / 65) + 1 } + row.category.length / 25).coerceAtLeast(2)
                    val rowHeight = (lines * 16).coerceIn(32, 409)
                    append("<row r=\"$number\" ht=\"$rowHeight\" customHeight=\"1\">")
                    cells(row, index, options?.accounts.orEmpty()).forEachIndexed { column, value ->
                        val reference = columnName(column + 1) + number
                        // IDs remain text: Excel's 15-digit precision must never corrupt identity.
                        append(if (column == 2) amountCell(reference, value) else textCell(reference, value, 2))
                    }
                    append("</row>")
                }
                append("""</sheetData><autoFilter ref="A1:J$last"/><printOptions horizontalCentered="1"/><pageMargins left="0.25" right="0.25" top="0.5" bottom="0.5" header="0.2" footer="0.2"/><pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="0"/>""")
                if (rows.isNotEmpty()) append("""<tableParts count="1"><tablePart r:id="rId1"/></tableParts>""")
                append("</worksheet>")
            }
            entry("xl/worksheets/sheet1.xml", sheet)
            if (rows.isNotEmpty()) {
                entry("xl/worksheets/_rels/sheet1.xml.rels", """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/table" Target="../tables/table1.xml"/></Relationships>""")
                entry("xl/tables/table1.xml", """<?xml version="1.0" encoding="UTF-8"?><table xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" id="1" name="Transactions" displayName="Transactions" ref="A1:J$last" totalsRowShown="0"><autoFilter ref="A1:J$last"/><tableColumns count="10">""" + headers.mapIndexed { i, value -> "<tableColumn id=\"${i + 1}\" name=\"${xmlEscape(value)}\"/>" }.joinToString("") + """</tableColumns><tableStyleInfo name="TableStyleMedium2" showFirstColumn="0" showLastColumn="0" showRowStripes="1" showColumnStripes="0"/></table>""")
            }
            val info = listOf(
                "التقرير" to "MK Finance — إدارة أموالك", "المحفظة" to wallet.name, "العملة" to wallet.currencyCode,
                "عدد العمليات" to rows.size.toString(), "ترتيب العمليات" to order.label,
                "نطاق البيانات" to (options?.scopeDescription ?: "السجلات المرسلة للتصدير"),
                "من سجل" to (summary.firstDate?.let { dateText(it) } ?: "—"), "إلى سجل" to (summary.lastDate?.let { dateText(it) } ?: "—"),
                "إجمالي الدخل" to decimalAmount(summary.income), "إجمالي المصروف" to decimalAmount(summary.expense),
                "صافي الدخل والمصروف" to decimalAmount(summary.net),
                "تنبيه" to "الصافي ليس رصيد المحفظة. أصل الدين والادخار والتحويل الداخلي ليست دخلاً أو مصروفاً.",
                "بداية الفترة المحددة" to (options?.startInclusive?.let { dateText(it) } ?: "غير محددة"),
                "نهاية الفترة المحددة" to (options?.endExclusive?.let { dateText(it - 1) } ?: "غير محددة"),
                "التوقيت" to FinanceTime.ZONE_ID,
                "وقت إنشاء التقرير" to dateText(options?.generatedAt ?: System.currentTimeMillis())
            )
            entry("xl/worksheets/sheet2.xml", buildString {
                append("""<?xml version="1.0" encoding="UTF-8"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView rightToLeft="1" showGridLines="0" workbookViewId="0"/></sheetViews><cols><col min="1" max="1" width="32" customWidth="1"/><col min="2" max="2" width="95" customWidth="1"/></cols><sheetData>""")
                info.forEachIndexed { i, (key, value) ->
                    append("<row r=\"${i + 1}\" ht=\"34\" customHeight=\"1\">")
                    append(textCell("A${i + 1}", key, 1))
                    append(if (i in 8..10) amountCell("B${i + 1}", value) else textCell("B${i + 1}", value, 2))
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            })
        }
    }

    fun writePdf(output: OutputStream, wallet: FinanceWallet, transactions: List<FinanceTransaction>, newestFirst: Boolean? = null, options: FinanceExportOptions? = null) {
        val order = options?.sort ?: if (newestFirst != false) FinanceTransactionSort.NEWEST else FinanceTransactionSort.OLDEST
        FinancePdfReport.write(output, wallet, orderedRows(wallet, transactions, newestFirst, true, options), options ?: FinanceExportOptions(sort = order))
    }

    private fun orderedRows(wallet: FinanceWallet, transactions: List<FinanceTransaction>, newestFirst: Boolean?, defaultNewestFirst: Boolean, options: FinanceExportOptions? = null): List<FinanceTransaction> =
        FinanceExportData.snapshot(wallet, transactions, options?.sort ?: if (newestFirst ?: defaultNewestFirst) FinanceTransactionSort.NEWEST else FinanceTransactionSort.OLDEST).rows

    private fun cells(row: FinanceTransaction, index: Int, accounts: List<FinanceAccount>): List<String> = listOf(
        dateText(row.createdAt), FinanceTransactionLabels.arabic(row.kind), decimalAmount(row.amountMinor), row.currencyCode,
        row.category, row.note, FinanceExportData.accountLabel(row, accounts), FinanceExportData.accountType(FinanceExportData.account(row, accounts)), row.id.toString(), (index + 1).toString()
    )
    private fun decimalAmount(minor: Long) = java.math.BigDecimal.valueOf(minor, 2).toPlainString()
    private fun decimalAmount(minor: java.math.BigInteger) = java.math.BigDecimal(minor, 2).toPlainString()
    private fun csvCell(value: String): String {
        val first = value.dropWhile { it.isWhitespace() || it == '\uFEFF' }.firstOrNull()
        val safe = if (first in listOf('=', '+', '-', '@')) "'$value" else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
    private fun dateText(timestamp: Long) = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply { timeZone = FinanceTime.timeZone() }.format(Date(timestamp))
    private fun xmlEscape(value: String): String = value
        .replace(Regex("[\u0000-\u0008\u000B\u000C\u000E-\u001F\uFFFE\uFFFF]"), "")
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
    private fun textCell(reference: String, value: String, style: Int): String = "<c r=\"$reference\" s=\"$style\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${xmlEscape(value)}</t></is></c>"
    private fun amountCell(reference: String, value: String): String {
        val amount = value.toBigDecimal()
        return if (amount.precision() <= 15) "<c r=\"$reference\" s=\"3\"><v>${amount.toPlainString()}</v></c>" else textCell(reference, value, 2)
    }
    private fun columnName(number: Int): String {
        var n = number
        val result = StringBuilder()
        while (n > 0) { result.insert(0, ('A'.code + (n - 1) % 26).toChar()); n = (n - 1) / 26 }
        return result.toString()
    }
    private val styles = """<?xml version="1.0" encoding="UTF-8"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Arial"/></font><font><b/><color rgb="FFFFFFFF"/><sz val="11"/><name val="Arial"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF145A4D"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="2"><border/><border><left style="hair"/><right style="hair"/><top style="hair"/><bottom style="hair"/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="4"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyAlignment="1"><alignment horizontal="right" vertical="center" wrapText="1" readingOrder="2"/></xf><xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyAlignment="1"><alignment horizontal="right" vertical="top" wrapText="1" readingOrder="2"/></xf><xf numFmtId="4" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyAlignment="1"><alignment horizontal="right" vertical="top" readingOrder="1"/></xf></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles><tableStyles count="0" defaultTableStyle="TableStyleMedium2" defaultPivotStyle="PivotStyleLight16"/></styleSheet>"""
}
