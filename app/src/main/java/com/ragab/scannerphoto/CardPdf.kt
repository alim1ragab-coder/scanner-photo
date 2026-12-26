package com.ragab.scannerphoto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import java.io.File

/** Turns the scanned page images into one A4 PDF, used by the card flow (front + back). */
object CardPdf {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 22f
    private const val MAX_SIDE = 2200

    fun build(context: Context, images: List<Uri>, outFile: File): Boolean {
        if (images.isEmpty()) return false
        val doc = PdfDocument()
        return try {
            // Both sides on one A4 page, front above back, the way an ID copy is filed.
            val bitmaps = images.mapNotNull { decode(context, it) }
            if (bitmaps.isEmpty()) return false
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
            val availableW = PAGE_W - MARGIN * 2
            val slotH = (PAGE_H - MARGIN * 2 - MARGIN) / bitmaps.size.coerceAtLeast(1)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            var top = MARGIN
            bitmaps.forEach { bitmap ->
                val scale = minOf(availableW / bitmap.width.toFloat(), slotH / bitmap.height.toFloat())
                val width = bitmap.width * scale
                val height = bitmap.height * scale
                val left = (PAGE_W - width) / 2f
                page.canvas.drawBitmap(
                    bitmap,
                    null,
                    RectF(left, top + (slotH - height) / 2f, left + width, top + (slotH - height) / 2f + height),
                    paint
                )
                top += slotH + MARGIN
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
