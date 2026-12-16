package com.simoesctt.pocketledger.data

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/** Renders [ChartData.reportLines] to a simple A4 PDF, entirely offline. */
object PdfReport {

    fun render(lines: List<String>): ByteArray {
        val pageWidth = 595 // A4 at 72dpi
        val pageHeight = 842
        val margin = 48f
        val lineHeight = 17f
        val titlePaint = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 19f }
        val bodyPaint = Paint().apply { typeface = Typeface.MONOSPACE; textSize = 10.5f }
        val footerPaint = Paint().apply { textSize = 8.5f; color = 0xFF666666.toInt() }

        val document = PdfDocument()
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var y = margin + 20f

        fun newPage() {
            page.canvas.drawText("PocketLedger · page $pageNumber", margin, pageHeight - 28f, footerPaint)
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            y = margin
        }

        lines.forEachIndexed { index, raw ->
            if (y > pageHeight - margin - lineHeight) newPage()
            val paint = if (index == 0) titlePaint else bodyPaint
            // Wrap long lines crudely at the page edge.
            var text = raw
            while (text.isNotEmpty()) {
                val count = paint.breakText(text, true, pageWidth - margin * 2, null).coerceAtLeast(1)
                page.canvas.drawText(text.substring(0, count), margin, y, paint)
                text = text.substring(count)
                y += if (index == 0) lineHeight + 8f else lineHeight
                if (text.isNotEmpty() && y > pageHeight - margin - lineHeight) newPage()
            }
            if (raw.isEmpty()) y += lineHeight * 0.6f
        }
        page.canvas.drawText("PocketLedger · page $pageNumber", margin, pageHeight - 28f, footerPaint)
        document.finishPage(page)

        val out = ByteArrayOutputStream()
        document.writeTo(out)
        document.close()
        return out.toByteArray()
    }
}
