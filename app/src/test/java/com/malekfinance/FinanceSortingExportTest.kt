package com.malekfinance

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class FinanceSortingExportTest {
    private val wallet = FinanceWallet(id = 1, name = "النقد", currencyCode = "YER")
    private fun row(id: Long, amount: Long = 100, time: Long = 1000, currency: String = "YER", kind: String = "EXPENSE", account: Long? = null) =
        FinanceTransaction(id = id, amountMinor = amount, kind = kind, createdAt = time, walletId = 1, currencyCode = currency, accountId = account, category = "طعام", note = "عملية $id")
    private fun unzip(bytes: ByteArray): Map<String, String> {
        val result = linkedMapOf<String, String>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) { val entry = zip.nextEntry ?: break; result[entry.name] = zip.readBytes().toString(Charsets.UTF_8) }
        }
        return result
    }
    private fun xlsx(rows: List<FinanceTransaction>, options: FinanceExportOptions = FinanceExportOptions()): Map<String, String> {
        val output = ByteArrayOutputStream()
        FinanceReportExporter.writeXlsx(output, wallet, rows, options = options)
        return unzip(output.toByteArray())
    }
    @Test fun equalDatesHaveStableIdOrder() {
        val rows = listOf(row(3), row(1), row(2))
        assertEquals(listOf(3L, 2L, 1L), FinanceTransactionOrdering.sort(rows, FinanceTransactionSort.NEWEST).map { it.id })
        assertEquals(listOf(1L, 2L, 3L), FinanceTransactionOrdering.sort(rows, FinanceTransactionSort.OLDEST).map { it.id })
    }
    @Test fun amountOrderingCannotOverflowAndSeparatesCurrencies() {
        val rows = listOf(row(1, Long.MAX_VALUE), row(2, Long.MIN_VALUE), row(3, 5, currency = "USD"))
        assertEquals(listOf(3L, 1L, 2L), FinanceTransactionOrdering.sort(rows, FinanceTransactionSort.AMOUNT_DESC).map { it.id })
        assertEquals(listOf(3L, 2L, 1L), FinanceTransactionOrdering.sort(rows, FinanceTransactionSort.AMOUNT_ASC).map { it.id })
    }
    @Test fun everyOrderingHasDeterministicTiesAndDoesNotMutateInput() {
        val rows = listOf(row(1), row(3), row(2))
        FinanceTransactionSort.values().filter { it != FinanceTransactionSort.OLDEST }.forEach {
            assertEquals(listOf(3L, 2L, 1L), FinanceTransactionOrdering.sort(rows, it).map { it.id })
        }
        assertEquals(listOf(1L, 3L, 2L), rows.map { it.id })
    }
    @Test fun combinedFiltersRespectExactAccountWalletCurrencyAndHalfOpenInterval() {
        val rows = listOf(row(1, time = 100, account = 8), row(2, time = 200, account = 8), row(3, time = 150, account = 9), row(4, time = 150, account = 8, currency = "USD"), row(5, time = 150, account = 8).copy(walletId = 2))
        val query = FinanceJournalQuery(accountId = 8, walletId = 1, currency = "YER", startInclusive = 100, endExclusive = 200, sort = FinanceTransactionSort.OLDEST)
        assertEquals(listOf(1L), FinanceJournal.filter(rows, query).map { it.id })
    }
    @Test fun unlinkedFilterDoesNotIncludeLinkedRows() {
        assertEquals(listOf(1L), FinanceJournal.filter(listOf(row(1), row(2, account = 2)), FinanceJournalQuery(unlinkedOnly = true)).map { it.id })
    }
    @Test fun arabicAmountSearchAndKindFilterWorkTogether() {
        val rows = listOf(row(1, 12345), row(2, 12345, kind = "INCOME"))
        assertEquals(listOf(1L), FinanceJournal.filter(rows, FinanceJournalQuery(text = "١٢٣٫٤٥", kind = "EXPENSE")).map { it.id })
    }
    @Test fun totalsUseArbitraryPrecisionAndExcludeDebtSavingsAndForeignWallets() {
        val summary = FinanceExportData.snapshot(wallet, listOf(row(1, Long.MAX_VALUE, kind = "INCOME"), row(2, Long.MAX_VALUE, kind = "INCOME"), row(3, 100), row(4, Long.MAX_VALUE, kind = "DEBT_RECEIVED"), row(5, Long.MAX_VALUE, kind = "SAVINGS_WITHDRAWAL"), row(6, Long.MAX_VALUE, kind = "INCOME", currency = "USD"), row(7, 500, kind = "INCOME").copy(walletId = 2)), FinanceTransactionSort.NEWEST)
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO), summary.income)
        assertEquals(BigInteger.valueOf(100), summary.expense)
        assertEquals(summary.income - summary.expense, summary.net)
        assertEquals(5, summary.rows.size)
    }
    @Test fun accountResolutionNeverGuessesByNameOrWrongCurrency() {
        val person = FinanceAccount(1, "محمد", "محمد", "YER", "PERSON")
        val business = FinanceAccount(2, "محمد", "محمد", "YER", "BUSINESS")
        val accounts = listOf(person, business)
        assertEquals(business, FinanceExportData.account(row(1, account = 2), accounts))
        assertNull(FinanceExportData.account(row(1, currency = "USD", account = 1), accounts))
        assertEquals("حساب #99", FinanceExportData.accountLabel(row(1, account = 99), accounts))
        assertEquals("دون حساب", FinanceExportData.accountLabel(row(1), accounts))
    }
    @Test fun xlsxIncludesRtlFreezeFilterStylesTableAndIndependentSummary() {
        val entries = xlsx(listOf(row(1)))
        val sheet = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("rightToLeft=\"1\""))
        assertTrue(sheet.contains("state=\"frozen\""))
        assertTrue(sheet.contains("<autoFilter ref=\"A1:J2\""))
        assertTrue(entries.containsKey("xl/styles.xml"))
        assertTrue(entries.getValue("xl/tables/table1.xml").contains("showRowStripes=\"1\""))
        assertTrue(entries.getValue("xl/worksheets/sheet2.xml").contains("الصافي ليس رصيد المحفظة"))
        entries.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.values.forEach {
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it.byteInputStream())
        }
    }
    @Test fun emptyXlsxHasHeadersAndSummaryButNoInvalidEmptyTable() {
        val entries = xlsx(emptyList())
        assertFalse(entries.containsKey("xl/tables/table1.xml"))
        assertTrue(entries.getValue("xl/worksheets/sheet1.xml").contains("A1:J1"))
        assertTrue(entries.getValue("xl/worksheets/sheet2.xml").contains("عدد العمليات"))
    }
    @Test fun exportsPreserveSameModeOrderAsPreviewForEverySortMode() {
        val rows = listOf(row(1, 500, 200).copy(category = "ب"), row(2, 100, 100, kind = "INCOME").copy(category = "أ"), row(3, 200, 100))
        FinanceTransactionSort.values().forEach { mode ->
            val options = FinanceExportOptions(sort = mode)
            val expected = FinanceJournal.filter(rows, FinanceJournalQuery(sort = mode)).map { it.id }
            val csvOutput = ByteArrayOutputStream()
            FinanceReportExporter.writeCsv(csvOutput, wallet, rows, options = options)
            val csv = csvOutput.toString(Charsets.UTF_8.name())
            val csvOrder = csv.lineSequence().drop(1).filter { it.isNotBlank() }.map { it.split(',')[8].trim('"').toLong() }.toList()
            assertEquals(expected, csvOrder)
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xlsx(rows, options).getValue("xl/worksheets/sheet1.xml").byteInputStream())
            val cells = document.getElementsByTagName("c")
            val ids = (0 until cells.length).map { cells.item(it) }.filter { it.attributes.getNamedItem("r").nodeValue.matches(Regex("I[2-9][0-9]*")) }.map { it.textContent.toLong() }
            assertEquals(expected, ids)
        }
    }
    @Test fun spreadsheetIdentityAndUserTextAreAlwaysLiteralNotFormulas() {
        val person = FinanceAccount(7, "=SUM(1,2)", "=sum(1,2)", "YER")
        val entries = xlsx(listOf(row(Long.MAX_VALUE, account = 7).copy(note = "=1+1")), FinanceExportOptions(accounts = listOf(person)))
        val sheet = entries.getValue("xl/worksheets/sheet1.xml")
        assertFalse(sheet.contains("<f>"))
        assertTrue(sheet.contains("9223372036854775807"))
        assertTrue(sheet.contains("=SUM(1,2)"))
        val output = ByteArrayOutputStream()
        FinanceReportExporter.writeCsv(output, wallet, listOf(row(1, account = 7)), options = FinanceExportOptions(accounts = listOf(person)))
        assertTrue(output.toString(Charsets.UTF_8.name()).contains("'=SUM(1,2)"))
    }
    @Test fun summaryContainsRequestedScopeIntervalAndSort() {
        val options = FinanceExportOptions(sort = FinanceTransactionSort.AMOUNT_ASC, scopeDescription = "الصيدلية فقط", startInclusive = 1000, endExclusive = 2000)
        val sheet = xlsx(listOf(row(1)), options).getValue("xl/worksheets/sheet2.xml")
        assertTrue(sheet.contains("الصيدلية فقط")); assertTrue(sheet.contains(FinanceTransactionSort.AMOUNT_ASC.label))
        assertTrue(sheet.contains("بداية الفترة المحددة")); assertTrue(sheet.contains("نهاية الفترة المحددة"))
    }
    @Test fun defaultExportOrderingIsNewestForCsvAndXlsx() {
        val rows = listOf(row(1, time = 100), row(2, time = 200))
        val output = ByteArrayOutputStream()
        FinanceReportExporter.writeCsv(output, wallet, rows)
        val csv = output.toString(Charsets.UTF_8.name())
        assertTrue(csv.indexOf("عملية 2") < csv.indexOf("عملية 1"))
        val sheet = xlsx(rows).getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet.indexOf("عملية 2") < sheet.indexOf("عملية 1"))
    }
}
