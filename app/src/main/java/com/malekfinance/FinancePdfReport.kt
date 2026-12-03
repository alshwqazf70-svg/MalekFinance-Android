package com.malekfinance

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Landscape Arabic statement, repeated columns, and continuation-safe tall rows. */
internal object FinancePdfReport {
    fun write(output: OutputStream, wallet: FinanceWallet, rows: List<FinanceTransaction>, options: FinanceExportOptions) {
        val document = PdfDocument()
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; color = Color.rgb(25, 45, 40); typeface = Typeface.create("sans-serif", Typeface.NORMAL) }
        val rule = Paint().apply { color = Color.rgb(212, 224, 219); strokeWidth = .6f }
        val fill = Paint()
        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply { timeZone = FinanceTime.timeZone() }
        val summary = FinanceExportData.snapshot(wallet, rows, options.sort)
        fun money(value: java.math.BigInteger) = java.math.BigDecimal(value, 2).toPlainString()
        fun layout(value: String, width: Int, bold: Boolean = false, size: Float = 10f): StaticLayout {
            val paint = TextPaint(textPaint).apply { textSize = size; typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL) }
            return StaticLayout.Builder.obtain(value, 0, value.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setIncludePad(false).setLineSpacing(3f, 1f).build()
        }
        val widths = listOf(34, 112, 100, 110, 128, 298)
        val rightEdges = widths.runningFold(812) { right, width -> right - width }.dropLast(1)
        var page: PdfDocument.Page? = null
        var pageNumber = 0
        var y = 0
        fun draw(value: StaticLayout, x: Int, top: Int) {
            val canvas = page!!.canvas
            canvas.save(); canvas.translate(x.toFloat(), top.toFloat()); value.draw(canvas); canvas.restore()
        }
        fun newPage() {
            page?.let { document.finishPage(it) }; page = null
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(842, 595, pageNumber).create())
            val canvas = page!!.canvas
            canvas.drawColor(Color.WHITE)
            draw(layout("MK Finance — إدارة أموالك | كشف العمليات", 782, true, 16f), 30, 20)
            draw(layout("${wallet.name} · ${wallet.currencyCode} · ${rows.size} عملية · ${options.sort.label}", 782, true), 30, 47)
            draw(layout("الدخل ${money(summary.income)} | المصروف ${money(summary.expense)} | الصافي ${money(summary.net)} — الصافي ليس رصيد المحفظة", 782), 30, 64)
            // Full scope and interval appear below the table, without truncating the selected criteria.
            fill.color = Color.rgb(224, 240, 233)
            canvas.drawRect(30f, 88f, 812f, 117f, fill)
            listOf("تسلسل", "التاريخ", "نوع العملية", "المبلغ / العملة", "الحساب", "التصنيف / الوصف / رقم العملية").forEachIndexed { i, value -> draw(layout(value, widths[i] - 8, true), rightEdges[i] - widths[i] + 4, 94) }
            draw(layout("صفحة $pageNumber · ${date.format(Date(options.generatedAt))} · ${FinanceTime.ZONE_ID}", 782, size = 9f), 30, 572)
            y = 117
        }
        fun renderRow(values: List<String>, alternate: Boolean) {
            val layouts = values.mapIndexed { i, value -> layout(value, widths[i] - 10) }
            val nextLines = IntArray(layouts.size)
            while (layouts.indices.any { nextLines[it] < layouts[it].lineCount }) {
                if (552 - y < 32) newPage()
                val available = 552 - y - 10
                val ends = layouts.mapIndexed { i, item ->
                    val start = nextLines[i]
                    var end = start
                    if (start < item.lineCount) {
                        val top = item.getLineTop(start)
                        while (end < item.lineCount && item.getLineBottom(end) - top <= available) end++
                    }
                    end
                }
                val slice = layouts.indices.maxOf { i ->
                    if (ends[i] == nextLines[i]) 0 else layouts[i].getLineBottom(ends[i] - 1) - layouts[i].getLineTop(nextLines[i])
                } + 10
                val canvas = page!!.canvas
                fill.color = if (alternate) Color.rgb(245, 249, 247) else Color.WHITE
                canvas.drawRect(30f, y.toFloat(), 812f, (y + slice).toFloat(), fill)
                layouts.forEachIndexed { i, item ->
                    val left = rightEdges[i] - widths[i]
                    if (ends[i] > nextLines[i]) {
                        val top = item.getLineTop(nextLines[i])
                        val height = item.getLineBottom(ends[i] - 1) - top
                        canvas.save()
                        canvas.clipRect(left + 2, y + 5, rightEdges[i] - 2, y + 5 + height)
                        canvas.translate((left + 5).toFloat(), (y + 5 - top).toFloat())
                        item.draw(canvas); canvas.restore()
                    }
                    nextLines[i] = ends[i]
                    canvas.drawLine(left.toFloat(), y.toFloat(), left.toFloat(), (y + slice).toFloat(), rule)
                }
                y += slice
                canvas.drawLine(30f, y.toFloat(), 812f, y.toFloat(), rule)
                if (layouts.indices.any { nextLines[it] < layouts[it].lineCount }) newPage()
            }
        }
        try {
            newPage()
            if (rows.isEmpty()) renderRow(listOf("—", "—", "—", "—", "—", "لا توجد عمليات مطابقة للفلاتر المحددة"), false)
            rows.forEachIndexed { i, row ->
                val account = FinanceExportData.account(row, options.accounts)
                renderRow(listOf((i + 1).toString(), date.format(Date(row.createdAt)), FinanceTransactionLabels.arabic(row.kind),
                    java.math.BigDecimal.valueOf(row.amountMinor, 2).toPlainString() + " " + row.currencyCode,
                    FinanceExportData.accountLabel(row, options.accounts) + "\n" + FinanceExportData.accountType(account),
                    "${row.category}\n${row.note}\nرقم العملية: ${row.id}"), i % 2 == 1)
            }
            val interval = listOfNotNull(options.startInclusive?.let { "من ${date.format(Date(it))}" }, options.endExclusive?.let { "حتى ${date.format(Date(it - 1))}" }).joinToString(" · ")
            renderRow(listOf("", "", "نطاق التقرير", "", "", options.scopeDescription + "\n" + interval + "\nأصل الدين والادخار والتحويل الداخلي لا تدخل في إجمالي الدخل والمصروف."), false)
            page?.let { document.finishPage(it) }; page = null
            document.writeTo(output)
        } finally { page?.let { document.finishPage(it) }; document.close() }
    }
}
