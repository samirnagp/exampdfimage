package website.easypdf.app.engine

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import kotlin.math.min

data class PdfSheetItem(
    val label: String,
    val sublabel: String,
    val bitmap: Bitmap,
)

object PdfBuilder {
    // Standard A4 in PDF points (72 dpi)
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842

    fun buildPdfBytes(
        title: String,
        subtitle: String,
        items: List<PdfSheetItem>,
    ): ByteArray {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawColor(Color.WHITE)

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#16337A")
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#16337A")
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#434654")
            textSize = 10.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#737686")
            textSize = 8.5f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B1C30")
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C3C5D7")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EFF4FF")
        }
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        // Header
        canvas.drawText("EasyPDF", 48f, 54f, titlePaint)
        canvas.drawRect(48f, 64f, PAGE_WIDTH - 48f, 66.5f, navyPaint)
        canvas.drawText(title, 48f, 88f, bodyPaint)
        canvas.drawText(subtitle, 48f, 103f, mutedPaint)

        if (items.size == 1) {
            val item = items[0]
            val maxBoxW = 340f
            val maxBoxH = 400f
            val scale = min(maxBoxW / item.bitmap.width, maxBoxH / item.bitmap.height)
            val drawW = item.bitmap.width * scale
            val drawH = item.bitmap.height * scale
            val x = (PAGE_WIDTH - drawW) / 2f
            val y = 148f

            canvas.drawRect(x - 8f, y - 8f, x + drawW + 8f, y + drawH + 8f, borderPaint)
            canvas.drawBitmap(item.bitmap, null, RectF(x, y, x + drawW, y + drawH), bmpPaint)
            canvas.drawText(item.label, x, y + drawH + 30f, labelPaint)
            canvas.drawText(item.sublabel, x, y + drawH + 46f, bodyPaint)
        } else {
            val cardW = 236f
            val gap = 27f
            val startX = 48f
            val topY = 144f
            val cardH = 310f

            items.take(2).forEachIndexed { idx, item ->
                val cx = startX + idx * (cardW + gap)
                canvas.drawRect(cx, topY, cx + cardW, topY + cardH, cardFillPaint)
                canvas.drawRect(cx, topY, cx + cardW, topY + cardH, borderPaint)

                val innerMaxW = cardW - 36f
                val innerMaxH = cardH - 96f
                val scale = min(innerMaxW / item.bitmap.width, innerMaxH / item.bitmap.height)
                val drawW = item.bitmap.width * scale
                val drawH = item.bitmap.height * scale
                val ix = cx + (cardW - drawW) / 2f
                val iy = topY + 26f + (innerMaxH - drawH) / 2f

                val whitePaint = Paint().apply { color = Color.WHITE }
                canvas.drawRect(ix, iy, ix + drawW, iy + drawH, whitePaint)
                canvas.drawBitmap(item.bitmap, null, RectF(ix, iy, ix + drawW, iy + drawH), bmpPaint)

                canvas.drawText(item.label, cx + 18f, topY + cardH - 38f, labelPaint)
                canvas.drawText(item.sublabel, cx + 18f, topY + cardH - 22f, mutedPaint)
            }
        }

        canvas.drawText(
            "Generated on-device with EasyPDF (easypdf.website). Verify limits in your official exam notification.",
            48f,
            PAGE_HEIGHT - 42f,
            mutedPaint
        )

        doc.finishPage(page)

        val baos = ByteArrayOutputStream()
        doc.writeTo(baos)
        doc.close()
        return baos.toByteArray()
    }
}
