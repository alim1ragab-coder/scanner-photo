package com.ragab.scannerphoto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.ragab.scannerphoto.data.OutputMath
import java.io.File

/**
 * Turns the two sides of a card into one A4 PDF with both sides at the card's real size, side by
 * side on white: the way an ID copy is printed, so it can be checked against the card in his hand.
 */
object CardPdf {

    private const val PAGE_W = OutputMath.A4_W
    private const val PAGE_H = OutputMath.A4_H
    private const val MAX_SIDE = 2200

    fun build(context: Context, images: List<Uri>, outFile: File): Boolean {
        if (images.isEmpty()) return false
        val doc = PdfDocument()
        return try {
            // Both sides the same way up, the same width, stacked flush: a pair of captures is
            // never two identical shapes, and a card copy that shows one side turned and narrower
            // than the other is worse than useless.
            val bitmaps = images.mapNotNull { decode(context, it) }.map { upright(it) }
            if (bitmaps.isEmpty()) return false
            // The page is the card pair itself: as wide as one card, as tall as both, flush.
            // No A4 sheet with a card floating in the middle of it.
            val widths = IntArray(bitmaps.size) { bitmaps[it].width }
            val heights = IntArray(bitmaps.size) { bitmaps[it].height }
            // An even white border around the whole pair, the same on all four sides, sized as a
            // share of the card so it looks the same at any resolution.
            val border = OutputMath.cardBorder()
            val size = OutputMath.cardPage(widths, heights, border = border)
            val page = doc.startPage(PdfDocument.PageInfo.Builder(size.first, size.second, 1).create())
            page.canvas.drawColor(android.graphics.Color.WHITE)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            val slots = OutputMath.cardStack(widths, heights, size.first, size.second, margin = border)
            bitmaps.forEachIndexed { index, bitmap ->
                val slot = slots.getOrNull(index)
                if (slot != null) {
                    // The slot is the side's own shape, so the card fills it edge to edge: no
                    // white bars and nothing of the table around it.
                    page.canvas.drawBitmap(bitmap, null, RectF(slot[0], slot[1], slot[2], slot[3]), paint)
                }
                bitmap.recycle()
            }
            doc.finishPage(page)
            outFile.outputStream().use { doc.writeTo(it) }
            outFile.exists() && outFile.length() > 0L
        } catch (t: Throwable) {
            false
        } finally {
            try {
                doc.close()
            } catch (t: Throwable) {
                // ignore
            }
        }
    }

    /**
     * The same page as one JPEG: both sides flush, an even white border around the pair. This is
     * what «حفظ» writes by default - one picture he can find in the gallery, not a PDF he has to
     * go looking for.
     */
    fun buildImage(context: Context, images: List<Uri>, outFile: File): Boolean {
        if (images.isEmpty()) return false
        val sides = images.mapNotNull { decode(context, it) }.map { upright(it) }
        if (sides.isEmpty()) return false
        return try {
            val widths = IntArray(sides.size) { sides[it].width }
            val heights = IntArray(sides.size) { sides[it].height }
            val cardW = widths.max().toFloat()
            val border = cardW * OutputMath.CARD_BORDER_FRACTION
            val size = OutputMath.cardPage(widths, heights, cardW = cardW, border = border)
            val slots = OutputMath.cardStack(widths, heights, size.first, size.second, cardW = cardW, margin = border)
            val page = Bitmap.createBitmap(size.first, size.second, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(page)
            canvas.drawColor(android.graphics.Color.WHITE)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            sides.forEachIndexed { index, bitmap ->
                val slot = slots.getOrNull(index)
                if (slot != null) {
                    canvas.drawBitmap(bitmap, null, RectF(slot[0], slot[1], slot[2], slot[3]), paint)
                }
            }
            sides.forEach { it.recycle() }
            val ok = java.io.FileOutputStream(outFile).use { out ->
                page.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            page.recycle()
            ok && outFile.exists() && outFile.length() > 0L
        } catch (t: Throwable) {
            false
        }
    }

    /** A card is wider than it is tall: a side captured the other way up is turned to match. */
    private fun upright(bitmap: Bitmap): Bitmap {
        if (bitmap.height <= bitmap.width) return bitmap
        val out = try {
            Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height,
                Matrix().apply { postRotate(90f) }, true
            )
        } catch (t: Throwable) {
            return bitmap
        }
        if (out != bitmap) bitmap.recycle()
        return out
    }

    private fun decode(context: Context, uri: Uri): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > MAX_SIDE || bounds.outHeight / sample > MAX_SIDE) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    } catch (t: Throwable) {
        null
    }
}
