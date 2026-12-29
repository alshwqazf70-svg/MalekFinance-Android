package com.malekfinance

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.OutputStream

/** A4 landscape points, RTL columns, full text wrapping and line-safe continuation.
 * No bitmap report, ellipsis, fixed-height records, or financial calculations here.
 */
internal object FinanceLandscapeTable {
    data class Column(val title: String, val width: Int, val numeric: Boolean = false)
    const val WIDTH = 842
    const val HEIGHT = 595
    private const val LEFT = 30
    private const val RIGHT = 812
    private const val BOTTOM = 552

    fun write(output: OutputStream, title: String, metadata: List<String>, columns: List<Column>,
              rows: List<List<String>>, summary: List<String>, footer: String): Int {
        val document = PdfDocument()
        var page: PdfDocument.Page? = null
        val sink = object : PageSink {
            override fun start(number: Int): Canvas {
                return document.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create()).also { page=it }.canvas
            }
            override fun finish() { page?.let { document.finishPage(it) }; page=null }
        }
        try {
            val count=render(title,metadata,columns,rows,summary,footer,sink)
            document.writeTo(output)
            return count
        } finally { sink.finish(); document.close() }
    }

    /** Layout can be exercised with real bitmap Canvases on JVM; PDF JNI requires a phone. */
    interface PageSink {
        fun start(number: Int): Canvas
        fun finish()
    }

    fun render(title: String, metadata: List<String>, columns: List<Column>, rows: List<List<String>>,
               summary: List<String>, footer: String, sink: PageSink): Int {
        require(columns.isNotEmpty() && columns.sumOf { it.width } == RIGHT - LEFT)
        require(columns.all { it.width >= 28 } && rows.all { it.size == columns.size })
        val fill = Paint()
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(222, 210, 185); strokeWidth = .5f }
        fun layout(text: String, width: Int, numeric: Boolean = false, bold: Boolean = false, size: Float = 10f): StaticLayout {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size; color = Color.rgb(42, 33, 22)
                typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setTextDirection(if (numeric) TextDirectionHeuristics.LTR else TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setAlignment(if (numeric) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false).setLineSpacing(2f, 1f).build()
        }
        val titleLayout = layout(title, 782, bold = true, size = 15f)
        val metaLayouts = metadata.map { layout(it, 782, size = 9f) }
        val headingLayouts = columns.map { layout(it.title, it.width - 10, bold = true, size = 9f) }
        val headerHeight = headingLayouts.maxOf { it.height } + 14
        val headerTop = 22 + titleLayout.height + 8 + metaLayouts.sumOf { it.height + 4 } + 6
        val bodyTop = headerTop + headerHeight
        require(bodyTop < BOTTOM - 80) { "Report heading leaves no room for records" }
        val rightEdges = columns.runningFold(RIGHT) { right, col -> right - col.width }.dropLast(1)
        var canvas: Canvas? = null
        var pageNumber = 0
        var y = bodyTop
        fun draw(item: StaticLayout, left: Int, top: Int) {
            canvas!!.apply { save(); translate(left.toFloat(), top.toFloat()); item.draw(this); restore() }
        }
        fun newPage() {
            if(canvas!=null) sink.finish()
            canvas=sink.start(++pageNumber)
            val canvas = canvas!!
            canvas.drawColor(Color.WHITE)
            draw(titleLayout, LEFT, 22)
            var top = 22 + titleLayout.height + 8
            metaLayouts.forEach { draw(it, LEFT, top); top += it.height + 4 }
            fill.color = Color.rgb(242, 230, 203)
            canvas.drawRect(LEFT.toFloat(), headerTop.toFloat(), RIGHT.toFloat(), bodyTop.toFloat(), fill)
            headingLayouts.forEachIndexed { i, item -> draw(item, rightEdges[i] - columns[i].width + 5, headerTop + 7) }
            // A fully ruled header makes the column structure visible in print and on mobile PDF viewers.
            canvas.drawLine(LEFT.toFloat(), headerTop.toFloat(), RIGHT.toFloat(), headerTop.toFloat(), rule)
            canvas.drawLine(LEFT.toFloat(), bodyTop.toFloat(), RIGHT.toFloat(), bodyTop.toFloat(), rule)
            canvas.drawLine(LEFT.toFloat(), headerTop.toFloat(), LEFT.toFloat(), bodyTop.toFloat(), rule)
            rightEdges.forEach { edge ->
                canvas.drawLine(edge.toFloat(), headerTop.toFloat(), edge.toFloat(), bodyTop.toFloat(), rule)
            }
            draw(layout("صفحة $pageNumber · $footer", 782, size = 8f), LEFT, 570)
            y = bodyTop
        }
        // A record that fits on a fresh page is kept together. Only genuinely oversized
        // records are split, always at complete text-line boundaries in every column.
        fun render(layouts: List<StaticLayout>, widths: List<Int>, edges: List<Int>, alternate: Boolean, bottomLimit: Int = BOTTOM) {
            val fullHeight = layouts.maxOf { it.height } + 10
            if (fullHeight <= bottomLimit - bodyTop && y + fullHeight > bottomLimit) newPage()
            val lines = IntArray(layouts.size)
            while (layouts.indices.any { lines[it] < layouts[it].lineCount }) {
                val minimum = layouts.indices.maxOf { i ->
                    if (lines[i] < layouts[i].lineCount) layouts[i].getLineBottom(lines[i]) - layouts[i].getLineTop(lines[i]) else 0
                } + 10
                if (bottomLimit - y < minimum) newPage()
                val available = bottomLimit - y - 10
                val ends = layouts.mapIndexed { i, item ->
                    var end = lines[i]
                    if (end < item.lineCount) {
                        val top = item.getLineTop(end)
                        while (end < item.lineCount && item.getLineBottom(end) - top <= available) end++
                    }
                    end
                }
                check(ends.indices.any { ends[it] > lines[it] }) { "No PDF pagination progress" }
                val height = layouts.indices.maxOf { i ->
                    if (ends[i] == lines[i]) 0 else layouts[i].getLineBottom(ends[i] - 1) - layouts[i].getLineTop(lines[i])
                } + 10
                val canvas = canvas!!
                fill.color = if (alternate) Color.rgb(250, 247, 239) else Color.WHITE
                canvas.drawRect(LEFT.toFloat(), y.toFloat(), RIGHT.toFloat(), (y + height).toFloat(), fill)
                layouts.forEachIndexed { i, item ->
                    val left = edges[i] - widths[i]
                    if (ends[i] > lines[i]) {
                        val top = item.getLineTop(lines[i])
                        val bottom = item.getLineBottom(ends[i] - 1)
                        canvas.save()
                        canvas.clipRect(left + 2, y + 5, edges[i] - 2, y + 5 + bottom - top)
                        canvas.translate((left + 5).toFloat(), (y + 5 - top).toFloat())
                        item.draw(canvas); canvas.restore()
                    }
                    lines[i] = ends[i]
                    canvas.drawLine(left.toFloat(), y.toFloat(), left.toFloat(), (y + height).toFloat(), rule)
                }
                canvas.drawLine(RIGHT.toFloat(), y.toFloat(), RIGHT.toFloat(), (y + height).toFloat(), rule)
                y += height
                canvas.drawLine(LEFT.toFloat(), y.toFloat(), RIGHT.toFloat(), y.toFloat(), rule)
                if (layouts.indices.any { lines[it] < layouts[it].lineCount }) newPage()
            }
        }
        try {
            newPage()
            val summaryLayouts = summary.map { layout(it, 772, bold = true, size = 9f) }
            val summaryHeight = summaryLayouts.sumOf { it.height + 10 }
            if (rows.isEmpty()) {
                render(listOf(layout("لا توجد عمليات مطابقة", 772)), listOf(782), listOf(RIGHT), false)
            }
            rows.forEachIndexed { index, row ->
                val isLastRecord = index == rows.lastIndex
                val reservedBottom = if (isLastRecord && summaryHeight < BOTTOM - bodyTop) BOTTOM - summaryHeight else BOTTOM
                render(row.mapIndexed { i, text -> layout(text, columns[i].width - 10, columns[i].numeric) },
                    columns.map { it.width }, rightEdges, index % 2 == 1, reservedBottom)
            }
            summaryLayouts.forEach { item ->
                render(listOf(item), listOf(782), listOf(RIGHT), true)
            }
            return pageNumber
        } finally { if(canvas!=null) sink.finish() }
    }
}
