package com.malekfinance

import java.io.OutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Wallet report uses the same horizontal, continuation-safe table as account export. */
internal object FinancePdfReport {
    fun write(output: OutputStream, wallet: FinanceWallet, rows: List<FinanceTransaction>, options: FinanceExportOptions) {
        val snapshot = FinanceExportData.snapshot(wallet, rows, options.sort)
        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply { timeZone = FinanceTime.timeZone() }
        fun money(value: java.math.BigInteger) = "\u2066${BigDecimal(value, 2).toPlainString()} ${wallet.currencyCode}\u2069"
        FinanceLandscapeTable.write(output, "MK Finance — إدارة أموالك | كشف العمليات",
            listOf("${wallet.name} · ${wallet.currencyCode} · ${snapshot.rows.size} عملية · ${options.sort.label}",
                "الدخل ${money(snapshot.income)} | المصروف ${money(snapshot.expense)} | الصافي ${money(snapshot.net)} — ليس رصيد المحفظة"),
            listOf(FinanceLandscapeTable.Column("م", 28, true), FinanceLandscapeTable.Column("التاريخ / الوقت", 96, true),
                FinanceLandscapeTable.Column("نوع العملية", 90), FinanceLandscapeTable.Column("المبلغ / العملة", 116, true),
                FinanceLandscapeTable.Column("الحساب", 130), FinanceLandscapeTable.Column("التصنيف / الوصف / رقم العملية", 322)),
            snapshot.rows.mapIndexed { i, row -> listOf((i + 1).toString(), date.format(Date(row.createdAt)).replace(" ", "\n"),
                FinanceTransactionLabels.arabic(row.kind), BigDecimal.valueOf(row.amountMinor, 2).toPlainString() + "\n" + row.currencyCode,
                FinanceExportData.accountLabel(row, options.accounts), listOf(row.category, row.note, "رقم العملية: ${row.id}").filter { it.isNotBlank() }.joinToString("\n")) },
            listOf("نطاق التقرير: ${options.scopeDescription}",
                listOfNotNull(options.startInclusive?.let { "من ${date.format(Date(it))}" }, options.endExclusive?.let { "حتى ${date.format(Date(it - 1))}" }).joinToString(" · "),
                "أصل الدين والادخار والتحويل الداخلي لا تدخل في إجمالي الدخل والمصروف.").filter { it.isNotBlank() },
            "${date.format(Date(options.generatedAt))} · ${FinanceTime.ZONE_ID}")
    }
}
