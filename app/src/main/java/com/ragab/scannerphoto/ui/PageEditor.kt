package com.ragab.scannerphoto.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The CamScanner-style filters, in the order they are offered. */
enum class PageFilter(val label: String) {
    MAGIC("سحري"),
    ORIGINAL("أصلي"),
    LIGHTEN("تفتيح"),
    TEXT("توضيح نص"),
    GRAY("رمادي"),
    BW("أبيض وأسود"),
    SHARPEN("حاد"),
    OUTLINE("مخطط");

    companion object {
        val ordered = listOf(MAGIC, ORIGINAL, LIGHTEN, TEXT, GRAY, BW, SHARPEN, OUTLINE)
    }
}

/**
 * One page on its way to a PDF: the picked image, its rotation, the four crop corners
 * (normalised 0..1 over the rotated image, order: top-left, top-right, bottom-right, bottom-left)
 * and the filter.
 */
class PageEdit(
    val uri: Uri,
    val rotation: Int = 0,
    val filter: PageFilter = PageFilter.MAGIC,
    val quad: FloatArray = fullQuad()
) {
    fun with(rotation: Int = this.rotation, filter: PageFilter = this.filter, quad: FloatArray = this.quad) =
        PageEdit(uri, rotation, filter, quad)

    companion object {
        fun fullQuad() = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
    }
}

/**
 * Turns a picked image into a page: rotate, straighten the crop corners, apply the filter,
 * then write the PDF (and the JPEGs behind «مشاركة كصور»).
 */
object PageEditor {

    private const val MAX_SIDE = 2000
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 22f

    fun load(context: Context, uri: Uri, maxSide: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth > 0 && bounds.outWidth / (sample * 2) >= maxSide &&
            bounds.outHeight / (sample * 2) >= maxSide
        ) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)
            ?.use { BitmapFactory.decodeStream(it, null, options) }
        decoded?.let { shrink(it, maxSide) }
    } catch (t: Throwable) {
        null
    }

    private fun shrink(bitmap: Bitmap, maxSide: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxSide) return bitmap
        val scale = maxSide.toFloat() / longest
        val out = Bitmap.createScaledBitmap(
            bitmap,
            max(1, (bitmap.width * scale).roundToInt()),
            max(1, (bitmap.height * scale).roundToInt()),
            true
        )
        if (out != bitmap) bitmap.recycle()
        return out
    }

    fun rotate(bitmap: Bitmap, quarterTurns: Int): Bitmap {
        val turns = ((quarterTurns % 4) + 4) % 4
        if (turns == 0) return bitmap
        val matrix = Matrix().apply { postRotate(90f * turns) }
        val out = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (out != bitmap) bitmap.recycle()
        return out
    }

    /** Rotated, filtered bitmap without the crop applied: what the review screen draws. */
    fun previewBase(context: Context, page: PageEdit, maxSide: Int = 1100): Bitmap? {
        val loaded = load(context, page.uri, maxSide) ?: return null
        val rotated = rotate(loaded, page.rotation)
        return filter(rotated, page.filter)
    }

    /** Full-size page, ready to print. */
    fun render(context: Context, page: PageEdit): Bitmap? {
        val loaded = load(context, page.uri, MAX_SIDE) ?: return null
        val rotated = rotate(loaded, page.rotation)
        val cropped = warp(rotated, page.quad)
        return filter(cropped, page.filter)
    }

    // ---- crop -------------------------------------------------------------

    private fun isFullQuad(quad: FloatArray): Boolean =
        quad[0] <= 0.002f && quad[1] <= 0.002f &&
            quad[2] >= 0.998f && quad[3] <= 0.002f &&
            quad[4] >= 0.998f && quad[5] >= 0.998f &&
            quad[6] <= 0.002f && quad[7] >= 0.998f

    /**
     * Maps the crop quadrilateral onto a straight rectangle, so a photo taken at an angle
     * comes out like a flat page. No crop = the bitmap is returned untouched.
     */
    private fun warp(src: Bitmap, quad: FloatArray): Bitmap {
        if (isFullQuad(quad)) return src
        val w = src.width.toFloat()
        val h = src.height.toFloat()
        val x0 = quad[0] * w
        val y0 = quad[1] * h
        val x1 = quad[2] * w
        val y1 = quad[3] * h
        val x2 = quad[4] * w
        val y2 = quad[5] * h
        val x3 = quad[6] * w
        val y3 = quad[7] * h

        val outW = max(hypot(x1 - x0, y1 - y0), hypot(x2 - x3, y2 - y3)).roundToInt().coerceIn(32, 2200)
        val outH = max(hypot(x3 - x0, y3 - y0), hypot(x2 - x1, y2 - y1)).roundToInt().coerceIn(32, 2200)

        // unit square -> quad, in source pixels
        val dx1 = x1 - x2
        val dx2 = x3 - x2
        val dx3 = x0 - x1 + x2 - x3
        val dy1 = y1 - y2
        val dy2 = y3 - y2
        val dy3 = y0 - y1 + y2 - y3
        val den = dx1 * dy2 - dx2 * dy1
        var g = 0f
        var hh = 0f
        if (abs(dx3) > 0.0001f || abs(dy3) > 0.0001f) {
            if (abs(den) > 0.000001f) {
                g = (dx3 * dy2 - dx2 * dy3) / den
                hh = (dx1 * dy3 - dx3 * dy1) / den
            }
        }
        val a = x1 - x0 + g * x1
        val b = x3 - x0 + hh * x3
        val c = x0
        val d = y1 - y0 + g * y1
        val e = y3 - y0 + hh * y3
        val f = y0

        val srcPixels = IntArray(src.width * src.height)
        src.getPixels(srcPixels, 0, src.width, 0, 0, src.width, src.height)
        val out = IntArray(outW * outH)
        val sw = src.width
        val sh = src.height
        for (py in 0 until outH) {
            val v = (py + 0.5f) / outH
            for (px in 0 until outW) {
                val u = (px + 0.5f) / outW
                val wgt = g * u + hh * v + 1f
                if (abs(wgt) < 0.000001f) continue
                val sx = (a * u + b * v + c) / wgt - 0.5f
                val sy = (d * u + e * v + f) / wgt - 0.5f
                if (sx < -1f || sy < -1f || sx > sw || sy > sh) continue
                out[py * outW + px] = sample(srcPixels, sw, sh, sx, sy)
            }
        }
        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(out, 0, outW, 0, 0, outW, outH)
        if (src != bitmap) src.recycle()
        return bitmap
    }

    private fun sample(pixels: IntArray, w: Int, h: Int, x: Float, y: Float): Int {
        val x0 = x.toInt().coerceIn(0, w - 1)
        val y0 = y.toInt().coerceIn(0, h - 1)
        val x1 = (x0 + 1).coerceAtMost(w - 1)
        val y1 = (y0 + 1).coerceAtMost(h - 1)
        val fx = (x - x0).coerceIn(0f, 1f)
        val fy = (y - y0).coerceIn(0f, 1f)
        val p00 = pixels[y0 * w + x0]
        val p10 = pixels[y0 * w + x1]
        val p01 = pixels[y1 * w + x0]
        val p11 = pixels[y1 * w + x1]
        val r = channel(p00, 16) * (1 - fx) * (1 - fy) + channel(p10, 16) * fx * (1 - fy) +
            channel(p01, 16) * (1 - fx) * fy + channel(p11, 16) * fx * fy
        val g = channel(p00, 8) * (1 - fx) * (1 - fy) + channel(p10, 8) * fx * (1 - fy) +
            channel(p01, 8) * (1 - fx) * fy + channel(p11, 8) * fx * fy
        val b = channel(p00, 0) * (1 - fx) * (1 - fy) + channel(p10, 0) * fx * (1 - fy) +
            channel(p01, 0) * (1 - fx) * fy + channel(p11, 0) * fx * fy
        return (0xFF shl 24) or
            ((r.toInt().coerceIn(0, 255)) shl 16) or
            ((g.toInt().coerceIn(0, 255)) shl 8) or
            b.toInt().coerceIn(0, 255)
    }

    private fun channel(pixel: Int, shift: Int) = ((pixel shr shift) and 0xFF).toFloat()

    // ---- filter -----------------------------------------------------------

    private fun filter(bitmap: Bitmap, filter: PageFilter): Bitmap {
        if (filter == PageFilter.ORIGINAL) return bitmap
        val w = bitmap.width
        val h = bitmap.height
        val source = IntArray(w * h)
        bitmap.getPixels(source, 0, w, 0, 0, w, h)
        val pixels = when (filter) {
            PageFilter.MAGIC -> magic(source)
            PageFilter.LIGHTEN -> lighten(source)
            PageFilter.TEXT -> text(source)
            PageFilter.GRAY -> gray(source)
            PageFilter.BW -> blackAndWhite(source)
            PageFilter.SHARPEN -> sharpen(source, w, h)
            PageFilter.OUTLINE -> outline(source, w, h)
            PageFilter.ORIGINAL -> source
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (out != bitmap) bitmap.recycle()
        return out
    }

    private fun clamp(value: Float): Int = value.roundToInt().coerceIn(0, 255)

    private fun luma(r: Int, g: Int, b: Int): Int = ((r * 77 + g * 150 + b * 29) shr 8).coerceIn(0, 255)

    private fun greyPixel(value: Int): Int = (0xFF shl 24) or (value shl 16) or (value shl 8) or value

    /** سحري: colours lifted and paper pushed to white, like CamScanner's auto mode. */
    private fun magic(pixels: IntArray): IntArray {
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val grey = luma(r, g, b).toFloat()
            var nr = grey + (r - grey) * 1.45f
            var ng = grey + (g - grey) * 1.45f
            var nb = grey + (b - grey) * 1.45f
            nr = (nr - 128f) * 1.16f + 128f + 10f
            ng = (ng - 128f) * 1.16f + 128f + 10f
            nb = (nb - 128f) * 1.16f + 128f + 10f
            pixels[i] = (0xFF shl 24) or (clamp(nr) shl 16) or (clamp(ng) shl 8) or clamp(nb)
        }
        return pixels
    }

    /** تفتيح: brighter paper without washing the ink out. */
    private fun lighten(pixels: IntArray): IntArray {
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val nr = (r - 128f) * 1.04f + 128f + 30f
            val ng = (g - 128f) * 1.04f + 128f + 30f
            val nb = (b - 128f) * 1.04f + 128f + 30f
            pixels[i] = (0xFF shl 24) or (clamp(nr) shl 16) or (clamp(ng) shl 8) or clamp(nb)
        }
        return pixels
    }

    /** توضيح نص: grey with a hard stretch so the letters stand out. */
    private fun text(pixels: IntArray): IntArray {
        for (i in pixels.indices) {
            val p = pixels[i]
            val grey = luma((p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF)
            pixels[i] = greyPixel(contrast(grey, 120f, 200f))
        }
        return pixels
    }

    private fun gray(pixels: IntArray): IntArray {
        for (i in pixels.indices) {
            val p = pixels[i]
            pixels[i] = greyPixel(luma((p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF))
        }
        return pixels
    }

    /** أبيض وأسود: a clean two-tone page. */
    private fun blackAndWhite(pixels: IntArray): IntArray {
        for (i in pixels.indices) {
            val p = pixels[i]
            val grey = luma((p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF)
            val t = ((grey - 138f) / 22f).coerceIn(0f, 1f)
            pixels[i] = greyPixel((t * 255f).roundToInt().coerceIn(0, 255))
        }
        return pixels
    }

    /** حاد: 5, -1, -1, -1, -1 convolution on every channel. */
    private fun sharpen(src: IntArray, w: Int, h: Int): IntArray {
        val out = IntArray(src.size)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                    out[i] = src[i]
                    continue
                }
                val p = src[i]
                val l = src[i - 1]
                val r = src[i + 1]
                val u = src[i - w]
                val d = src[i + w]
                val cr = 5 * ((p shr 16) and 0xFF) - ((l shr 16) and 0xFF) - ((r shr 16) and 0xFF) -
                    ((u shr 16) and 0xFF) - ((d shr 16) and 0xFF)
                val cg = 5 * ((p shr 8) and 0xFF) - ((l shr 8) and 0xFF) - ((r shr 8) and 0xFF) -
                    ((u shr 8) and 0xFF) - ((d shr 8) and 0xFF)
                val cb = 5 * (p and 0xFF) - (l and 0xFF) - (r and 0xFF) - (u and 0xFF) - (d and 0xFF)
                out[i] = (0xFF shl 24) or (clamp(cr.toFloat()) shl 16) or (clamp(cg.toFloat()) shl 8) or
                    clamp(cb.toFloat())
            }
        }
        return out
    }

    /** مخطط: white paper, black outlines (Sobel on the grey channel, inverted). */
    private fun outline(src: IntArray, w: Int, h: Int): IntArray {
        val grey = IntArray(src.size)
        for (i in src.indices) {
            val p = src[i]
            grey[i] = luma((p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF)
        }
        val out = IntArray(src.size)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                    out[i] = greyPixel(255)
                    continue
                }
                val gx = grey[i - w - 1] + 2 * grey[i - w] + grey[i - w + 1] -
                    grey[i + w - 1] - 2 * grey[i + w] - grey[i + w + 1]
                val gy = grey[i - w - 1] + 2 * grey[i - 1] + grey[i + w - 1] -
                    grey[i - w + 1] - 2 * grey[i + 1] - grey[i + w + 1]
                val magnitude = (abs(gx) + abs(gy)) / 4
                out[i] = greyPixel((255 - magnitude.coerceIn(0, 255)))
            }
        }
        return out
    }

    private fun contrast(value: Int, low: Float, high: Float): Int {
        val t = ((value - low) / (high - low)).coerceIn(0f, 1f)
        val smooth = t * t * (3f - 2f * t)
        return (smooth * 255f).roundToInt().coerceIn(0, 255)
    }

    // ---- output -----------------------------------------------------------

    fun saveJpeg(bitmap: Bitmap, out: File, quality: Int = 88): Boolean = try {
        FileOutputStream(out).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        }
        out.exists() && out.length() > 0L
    } catch (t: Throwable) {
        false
    }

    fun buildPdf(pages: List<Bitmap>, outFile: File): Boolean {
        if (pages.isEmpty()) return false
        val doc = PdfDocument()
        return try {
            pages.forEachIndexed { index, bitmap ->
                val page = doc.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, index + 1).create()
                )
                val availableW = PAGE_W - MARGIN * 2
                val availableH = PAGE_H - MARGIN * 2
                val scale = minOf(availableW / bitmap.width.toFloat(), availableH / bitmap.height.toFloat())
                val width = bitmap.width * scale
                val height = bitmap.height * scale
                val left = (PAGE_W - width) / 2f
                val top = (PAGE_H - height) / 2f
                val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                page.canvas.drawBitmap(bitmap, null, RectF(left, top, left + width, top + height), paint)
                doc.finishPage(page)
            }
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
}
