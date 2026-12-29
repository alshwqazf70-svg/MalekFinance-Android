package com.malekfinance

import android.content.Context
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.math.BigInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Creates real PDF and XLSX files from the same account-scoped ledger events used by sharing. */
object FinanceAccountExportFiles {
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

    private fun rows(events: List<FinanceAccountEvent>, balanceContext: List<FinanceAccountEvent> = events): Pair<List<ExportRow>, ExportTotals> {
        val ordered = events.sortedWith(compareBy<FinanceAccountEvent> { it.timestamp }.thenBy { it.key })
        val balancesAfterEvent = mutableMapOf<String, BigInteger>()
        var currentBalance = BigInteger.ZERO
        balanceContext.sortedWith(compareBy<FinanceAccountEvent> { it.timestamp }.thenBy { it.key }).forEach { event ->
            if (!event.cashMovement) {
                val amount = BigInteger.valueOf(event.amountMinor)
                currentBalance = if (event.credit) currentBalance + amount else currentBalance - amount
            }
            balancesAfterEvent[event.key] = currentBalance
        }
        var owedToMe = BigInteger.ZERO
        var owedByMe = BigInteger.ZERO
        var cashIncome = BigInteger.ZERO
        var cashExpense = BigInteger.ZERO
        val result = ordered.mapIndexed { index, event ->
            val amount = BigInteger.valueOf(event.amountMinor)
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
                direction, event.description, event.amountMinor, balancesAfterEvent[event.key] ?: BigInteger.ZERO
            )
        }
        return result to ExportTotals(owedToMe, owedByMe, cashIncome, cashExpense, currentBalance)
    }

    fun createPdf(context: Context, account: FinanceAccount, events: List<FinanceAccountEvent>, balanceContext: List<FinanceAccountEvent> = events): File {
        val file = exportFile(context, account, "pdf")
        try { file.outputStream().use { writePdf(it, account, events, balanceContext) } }
        catch (failure: Exception) { file.delete(); throw failure }
        return file
    }

    /** Same chronological running balances as Excel/text; cash does not create debt. */
    fun writePdf(output: java.io.OutputStream, account: FinanceAccount, events: List<FinanceAccountEvent>, balanceContext: List<FinanceAccountEvent> = events): Int =
        renderPdf(account,events,balanceContext) { title,metadata,columns,rows,summary,footer ->
            FinanceLandscapeTable.write(output,title,metadata,columns,rows,summary,footer)
        }

    internal fun renderPdf(account: FinanceAccount, events: List<FinanceAccountEvent>, balanceContext: List<FinanceAccountEvent> = events,
        render: (String,List<String>,List<FinanceLandscapeTable.Column>,List<List<String>>,List<String>,String) -> Int): Int {
        val (records, totals) = rows(events,balanceContext)
        fun money(value: BigInteger) = "\u2066${BigDecimal(value, 2).toPlainString()} ${account.currencyCode}\u2069"
        return render(
             "MK Finance — كشف حساب ${account.name}",
            listOf("${FinanceExportData.accountType(account)} · العملة: ${account.currencyCode} · عدد العمليات: ${records.size} · الأقدم أولاً",
                "المبالغ والرصيد بعملة الحساب؛ موجب = مستحق لي، سالب = مستحق عليّ. النقد المسدد لا يغيّر رصيد المستحقات."),
            listOf(
                FinanceLandscapeTable.Column("م", 28, true),
                FinanceLandscapeTable.Column("التاريخ / الوقت", 96, true),
                FinanceLandscapeTable.Column("النوع / اليوم", 110),
                FinanceLandscapeTable.Column("الوصف والتفاصيل", 300),
                FinanceLandscapeTable.Column("المبلغ", 120, true),
                FinanceLandscapeTable.Column("رصيد المستحقات", 128, true)),
            records.map { listOf(it.number.toString(), "${it.date}\n${it.time}", "${it.type.replace("شراء آجل / مبلغ مستحق", "شراء آجل")}\n${it.day}", it.description,
                BigDecimal.valueOf(it.amountMinor, 2).toPlainString(), BigDecimal(it.balanceMinor, 2).toPlainString()) },
            listOf(
                "الحركات التي أضافت مستحقاً لي: ${money(totals.owedToMe)}  |  مستحقاً عليّ: ${money(totals.owedByMe)}",
                "الدخل النقدي: ${money(totals.cashIncome)}  |  المصروف النقدي: ${money(totals.cashExpense)}",
                "صافي المستحقات بعد السداد: ${money(totals.balance)}",
                "كشف من السجلات المدخلة للمراجعة بين الطرفين، وليس إثباتاً مصرفياً."),
            "MK Finance · ${FinancePersonStatements.dateTime(System.currentTimeMillis())}")
    }

    fun createExcel(context: Context, account: FinanceAccount, events: List<FinanceAccountEvent>, balanceContext: List<FinanceAccountEvent> = events): File {
        val file = exportFile(context, account, "xlsx")
        try {
            FileOutputStream(file).use { output -> writeExcel(output, account, events, balanceContext) }
            return file
        } catch (failure: Exception) {
            // Never leave a truncated .xlsx that another app may mistake for a valid export.
            file.delete()
            throw failure
        }
    }

    fun writeExcel(output: java.io.OutputStream, account: FinanceAccount, events: List<FinanceAccountEvent>, balanceContext: List<FinanceAccountEvent> = events) {
        val (rows, totals) = rows(events,balanceContext)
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

    /** Escapes text and removes code points forbidden by XML 1.0 (including lone surrogates). */
    private fun xml(value: String): String = buildString {
        var index = 0
        while (index < value.length) {
            val first = value[index]
            val codePoint: Int
            val width: Int
            when {
                first.isHighSurrogate() && index + 1 < value.length && value[index + 1].isLowSurrogate() -> {
                    codePoint = Character.toCodePoint(first, value[index + 1])
                    width = 2
                }
                first.isSurrogate() -> {
                    index++
                    continue
                }
                else -> {
                    codePoint = first.code
                    width = 1
                }
            }
            val validXml10 = codePoint == 0x9 || codePoint == 0xA || codePoint == 0xD ||
                codePoint in 0x20..0xD7FF || codePoint in 0xE000..0xFFFD ||
                codePoint in 0x10000..0x10FFFF
            if (validXml10) {
                when (codePoint) {
                    '&'.code -> append("&amp;")
                    '<'.code -> append("&lt;")
                    '>'.code -> append("&gt;")
                    '"'.code -> append("&quot;")
                    '\''.code -> append("&apos;")
                    else -> appendCodePoint(codePoint)
                }
            }
            index += width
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
        fun add(vararg cells: String, height: Int = 30) {
            output.append("<row r=\"$row\" ht=\"$height\" customHeight=\"1\">").append(cells.joinToString("")).append("</row>")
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
            cell(row, 7, "رصيد المستحقات بعد الحركة (${account.currencyCode})", 1), height=46
        )
        val headerRow = row - 1
        rows.forEach { item ->
            add(
                numberCell(row, 0, item.number.toString(), 0),
                cell(row, 1, item.day), cell(row, 2, item.date), cell(row, 3, item.time),
                cell(row, 4, item.type), cell(row, 5, item.description),
                moneyCell(row, 6, BigDecimal.valueOf(item.amountMinor, 2)),
                moneyCell(row, 7, BigDecimal(item.balanceMinor, 2)),
                height = (item.description.split('\n').sumOf { (it.length + 37) / 38 }.coerceAtLeast(2) * 16).coerceAtMost(409)
            )
        }
        row++
        val summaryStart = row
        add(cell(row, 0, "الملخص النهائي — كشف من السجلات المدخلة للمراجعة بين الطرفين، وليس إثباتاً مصرفياً.", 1), height = 44)
        add(cell(row, 0, "إجمالي الحركات التي أضافت مستحقاً لي"), moneyCell(row, 6, BigDecimal(totals.owedToMe, 2)))
        add(cell(row, 0, "إجمالي الحركات التي أضافت مستحقاً عليّ"), moneyCell(row, 6, BigDecimal(totals.owedByMe, 2)))
        add(cell(row, 0, "إجمالي الدخل النقدي المسجل"), moneyCell(row, 6, BigDecimal(totals.cashIncome, 2)))
        add(cell(row, 0, "إجمالي المصروف النقدي المسجل"), moneyCell(row, 6, BigDecimal(totals.cashExpense, 2)))
        add(cell(row, 0, "صافي المستحقات الحالي بعد السداد"), moneyCell(row, 6, BigDecimal(totals.balance, 2)))
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<sheetPr><pageSetUpPr fitToPage="1"/></sheetPr>
<sheetViews><sheetView workbookViewId="0" rightToLeft="1"><pane ySplit="$headerRow" topLeftCell="A${headerRow+1}" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>
<cols>
<col min="1" max="1" width="13" customWidth="1"/><col min="2" max="2" width="18" customWidth="1"/>
<col min="3" max="3" width="15" customWidth="1"/><col min="4" max="4" width="13" customWidth="1"/>
<col min="5" max="5" width="25" customWidth="1"/><col min="6" max="6" width="42" customWidth="1"/>
<col min="7" max="8" width="23" customWidth="1"/>
</cols><sheetData>$output</sheetData>
<autoFilter ref="A$headerRow:H${headerRow+rows.size}"/>
<mergeCells count="17">${(1..6).joinToString("") { "<mergeCell ref=\"A$it:H$it\"/>" }}<mergeCell ref="A$summaryStart:H$summaryStart"/>${(summaryStart+1..summaryStart+5).joinToString("") { "<mergeCell ref=\"A$it:F$it\"/><mergeCell ref=\"G$it:H$it\"/>" }}</mergeCells>
<printOptions horizontalCentered="1"/><pageMargins left="0.25" right="0.25" top="0.4" bottom="0.4" header="0.15" footer="0.15"/>
<pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="0"/>
</worksheet>"""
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
<sheets><sheet name="كشف الحساب" sheetId="1" r:id="rId1"/></sheets>
<definedNames><definedName name="_xlnm.Print_Titles" localSheetId="0">'كشف الحساب'!${'$'}8:${'$'}8</definedName></definedNames></workbook>"""

    private val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="2"><font><sz val="11"/><name val="Arial"/></font><font><b/><sz val="12"/><color rgb="FF8B641F"/><name val="Arial"/></font></fonts>
<fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FFFFF4D9"/><bgColor indexed="64"/></patternFill></fill></fills>
<borders count="2"><border><left style="thin"><color rgb="FFD8C9A8"/></left><right style="thin"><color rgb="FFD8C9A8"/></right><top style="thin"><color rgb="FFD8C9A8"/></top><bottom style="thin"><color rgb="FFD8C9A8"/></bottom><diagonal/></border><border><left style="medium"><color rgb="FFB98F37"/></left><right style="medium"><color rgb="FFB98F37"/></right><top style="medium"><color rgb="FFB98F37"/></top><bottom style="medium"><color rgb="FFB98F37"/></bottom><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="3"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center" wrapText="1" readingOrder="2"/></xf><xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1" readingOrder="2"/></xf><xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center" readingOrder="1"/></xf></cellXfs>
<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>"""
}
