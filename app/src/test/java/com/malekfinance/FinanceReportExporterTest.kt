package com.malekfinance

import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceReportExporterTest {
    private val wallet = FinanceWallet(id = 1, name = "النقد", currencyCode = "YER")
    private val rows = listOf(
        FinanceTransaction(
            amountMinor = 12_345,
            kind = "EXPENSE",
            note = "مشتريات، منزل",
            category = "منزل",
            walletId = 1,
            currencyCode = "YER",
            createdAt = 1_700_000_000_000
        ),
        FinanceTransaction(
            amountMinor = 99_000,
            kind = "INCOME",
            note = "محفظة أخرى",
            walletId = 2,
            currencyCode = "YER"
        )
    )

    @Test
    fun csvContainsOnlySelectedWalletAndEscapesCommaCells() {
        val output = ByteArrayOutputStream()
        FinanceReportExporter.writeCsv(output, wallet, rows)
        val csv = output.toString(Charsets.UTF_8.name())
        assertTrue(csv.contains("\"مشتريات، منزل\""))
        assertTrue(csv.contains("123.45"))
        assertTrue(!csv.contains("محفظة أخرى"))
    }

    @Test
    fun csvEscapesFormulaPrefixesEvenAfterLeadingWhitespace() {
        val hostileRows = listOf(
            rows.first().copy(note = "=HYPERLINK(\"https://example.invalid\",\"click\")"),
            rows.first().copy(note = "  +SUM(1,2)"),
            rows.first().copy(note = "\t-10+20"),
            rows.first().copy(note = "\uFEFF@malicious")
        )
        val output = ByteArrayOutputStream()
        FinanceReportExporter.writeCsv(output, wallet, hostileRows)
        val csv = output.toString(Charsets.UTF_8.name())

        assertTrue(csv.contains("\"'=HYPERLINK(\"\"https://example.invalid\"\",\"\"click\"\")\""))
        assertTrue(csv.contains("\"'  +SUM(1,2)\""))
        assertTrue(csv.contains("\"'\t-10+20\""))
        assertTrue(csv.contains("\"'\uFEFF@malicious\""))
    }

    @Test
    fun xlsxIsAValidOpenXmlZipWithWorksheetAndArabicCells() {
        val output = ByteArrayOutputStream()
        FinanceReportExporter.writeXlsx(output, wallet, rows)
        val entries = mutableMapOf<String, String>()
        ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        val sheet = entries["xl/worksheets/sheet1.xml"].orEmpty()
        assertTrue(sheet.contains("مشتريات، منزل"))
        assertTrue(sheet.contains("<v>123.45</v>"))
        assertTrue(!sheet.contains("محفظة أخرى"))
    }

    @Test fun xlsxRemovesForbiddenXmlControlsFromUserText() {
        val output = ByteArrayOutputStream()
        FinanceReportExporter.writeXlsx(output, wallet, listOf(rows.first().copy(note = "a\u0000b\u000Bc & <d>")))
        var sheet = ""
        ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "xl/worksheets/sheet1.xml") sheet = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        assertTrue(sheet.contains("abc &amp; &lt;d&gt;"))
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(sheet.byteInputStream())
    }

    @Test fun xlsxPreservesAmountsBeyondExcelNumericPrecisionAsText() {
        val output = ByteArrayOutputStream()
        FinanceReportExporter.writeXlsx(output, wallet, listOf(rows.first().copy(amountMinor = Long.MAX_VALUE)))
        var sheet = ""
        ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "xl/worksheets/sheet1.xml") sheet = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        assertTrue(sheet.contains("<c r=\"C2\" t=\"inlineStr\"><is><t xml:space=\"preserve\">92233720368547758.07</t>"))
    }
    @Test
    fun csvHonorsNewestFirstAndOldestFirstExportSelection() {
        val older = rows.first().copy(createdAt = 1_600_000_000_000, note = "أقدم")
        val newer = rows.first().copy(createdAt = 1_700_000_000_000, note = "أحدث")
        val descending = ByteArrayOutputStream()
        FinanceReportExporter.writeCsv(descending, wallet, listOf(older, newer), newestFirst = true)
        val newestCsv = descending.toString(Charsets.UTF_8.name())
        assertTrue(newestCsv.indexOf("أحدث") < newestCsv.indexOf("أقدم"))

        val ascending = ByteArrayOutputStream()
        FinanceReportExporter.writeCsv(ascending, wallet, listOf(older, newer), newestFirst = false)
        val oldestCsv = ascending.toString(Charsets.UTF_8.name())
        assertTrue(oldestCsv.indexOf("أقدم") < oldestCsv.indexOf("أحدث"))
    }

    @Test
    fun xlsxHonorsNewestFirstAndOldestFirstExportSelection() {
        val older = rows.first().copy(createdAt = 1_600_000_000_000, note = "أقدم")
        val newer = rows.first().copy(createdAt = 1_700_000_000_000, note = "أحدث")

        fun worksheet(newestFirst: Boolean): String {
            val output = ByteArrayOutputStream()
            FinanceReportExporter.writeXlsx(output, wallet, listOf(older, newer), newestFirst)
            ZipInputStream(output.toByteArray().inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name == "xl/worksheets/sheet1.xml") {
                        return zip.readBytes().toString(Charsets.UTF_8)
                    }
                }
            }
            error("Worksheet not found")
        }

        val newestSheet = worksheet(newestFirst = true)
        assertTrue(newestSheet.indexOf("أحدث") < newestSheet.indexOf("أقدم"))

        val oldestSheet = worksheet(newestFirst = false)
        assertTrue(oldestSheet.indexOf("أقدم") < oldestSheet.indexOf("أحدث"))
    }

    @Test
    fun exportedDatesAndTransactionKindsUseDeviceLocalPresentation() {
        val original = java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
        try {
        val output = ByteArrayOutputStream()
        val row = rows.first().copy(
            createdAt = 1_700_001_000_000L,
            kind = "EXPENSE",
            note = "مشتريات"
        )
        FinanceReportExporter.writeCsv(output, wallet, listOf(row))
        val csv = output.toString(Charsets.UTF_8.name())
        assertTrue(csv.contains("التاريخ,النوع"))
        assertTrue(csv.contains("2023-11-14 22:30"))
        assertTrue(csv.contains("مصروف"))
        assertTrue(!csv.contains("EXPENSE"))
        assertTrue(csv.contains("2023-11-14 22:30"))
        } finally {
            java.util.TimeZone.setDefault(original)
        }
    }

}
