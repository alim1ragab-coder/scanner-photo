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
import com.ragab.scannerphoto.data.OutputMath
import com.ragab.scannerphoto.data.PdfPageSize
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Two families of looks: ordinary photographs (default), and documents. */
enum class PageMode(val label: String) { PHOTO("صورة"), DOCUMENT("مستند") }

/**
 * The looks, in the order they are offered inside each mode.
 * SMART and PHOTO_SMART are the one-tap "make it right" results; the rest are choices.
 */
enum class PageFilter(val label: String, val mode: PageMode) {
    SMART("ذكي", PageMode.DOCUMENT),
    MAGIC("سحري", PageMode.DOCUMENT),
    ORIGINAL("أصلي", PageMode.DOCUMENT),
    LIGHTEN("تفتيح", PageMode.DOCUMENT),
    TEXT("توضيح نص", PageMode.DOCUMENT),
    GRAY("رمادي", PageMode.DOCUMENT),
    BW("أبيض وأسود", PageMode.DOCUMENT),
    SHARPEN("حاد", PageMode.DOCUMENT),
    OUTLINE("مخطط", PageMode.DOCUMENT),
    PHOTO_SMART("ذكي", PageMode.PHOTO),
    PHOTO_NATURAL("طبيعي", PageMode.PHOTO),
    PHOTO_VIVID("حيوي", PageMode.PHOTO),
    PHOTO_WARM("دافي", PageMode.PHOTO),
    PHOTO_COOL("بارد", PageMode.PHOTO),
    PHOTO_BW("أبيض وأسود", PageMode.PHOTO);

    companion object {
        fun ordered(mode: PageMode) = values().filter { it.mode == mode }
        fun firstOf(mode: PageMode) = if (mode == PageMode.PHOTO) PHOTO_SMART else SMART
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
    val filter: PageFilter = PageFilter.PHOTO_SMART,
    val quad: FloatArray = initialQuad(),
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val sharpen: Float = 0f,
    val card: Boolean = false,
    val id: String = java.util.UUID.randomUUID().toString()
) {
    fun with(
        rotation: Int = this.rotation,
        filter: PageFilter = this.filter,
        quad: FloatArray = this.quad,
        brightness: Float = this.brightness,
        contrast: Float = this.contrast,
        sharpen: Float = this.sharpen,
        card: Boolean = this.card,
        id: String = this.id
    ) = PageEdit(uri, rotation, filter, quad, brightness, contrast, sharpen, card, id)

    fun duplicate(): PageEdit = with(quad = quad.copyOf(), id = java.util.UUID.randomUUID().toString())

    /** True while the frame is still the untouched default, so detection may replace it. */
    fun hasInitialQuad(): Boolean {
        val base = initialQuad()
        for (i in quad.indices) if (abs(quad[i] - base[i]) > 0.005f) return false
        return true
    }

    /** True when the manual controls are doing anything. */
    val adjusted: Boolean get() = brightness != 0f || contrast != 0f || sharpen != 0f

    companion object {
        fun fullQuad() = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)

        /** A frame inset a little from the edges, so the review screen opens on a visible quad. */
        fun initialQuad() = floatArrayOf(0.03f, 0.03f, 0.97f, 0.03f, 0.97f, 0.97f, 0.03f, 0.97f)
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

    /**
     * Decodes a picked image at the smallest power-of-two subsample that still leaves [maxSide]
     * on its longest side, then scales it to exactly that. Returns null when the file cannot be
     * read at all, so a corrupt image becomes a message instead of a crash, and halves again if
     * a very large photo still cannot be allocated at the first sample.
     */
    fun load(context: Context, uri: Uri, maxSide: Int): Bitmap? {
        val size = boundsOf(context, uri) ?: return null
        var sample = OutputMath.decodeSample(size.first, size.second, maxSide)
        while (true) {
            val decoded = try {
                decodeAt(context, uri, sample)
            } catch (o: OutOfMemoryError) {
                null
            } catch (t: Throwable) {
                return null
            }
            if (decoded == null) {
                if (sample < 16) {
                    sample *= 2
                    continue
                }
                return null
            }
            return try {
                shrink(applyExif(context, uri, decoded), maxSide)
            } catch (t: Throwable) {
                decoded
            }
        }
    }

    /** Width and height as the file declares them, without decoding a single pixel. */
    fun boundsOf(context: Context, uri: Uri): Pair<Int, Int>? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth > 0 && bounds.outHeight > 0) bounds.outWidth to bounds.outHeight else null
    } catch (t: Throwable) {
        null
    }

    /** True when the file is an image we can open at all. */
    fun isReadable(context: Context, uri: Uri): Boolean = boundsOf(context, uri) != null

    private fun decodeAt(context: Context, uri: Uri, sample: Int): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }

    private fun applyExif(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                android.media.ExifInterface(stream).getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL
                )
            } ?: android.media.ExifInterface.ORIENTATION_NORMAL
            val matrix = Matrix()
            when (orientation) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                android.media.ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
                android.media.ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
                else -> return bitmap
            }
            val out = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (out != bitmap) bitmap.recycle()
            out
        } catch (t: Throwable) {
            bitmap
        }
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

    /** Rotated, filtered bitmap without the crop applied: what the crop screen draws. */
    fun previewBase(context: Context, page: PageEdit, maxSide: Int = 1100): Bitmap? {
        val loaded = load(context, page.uri, maxSide) ?: return null
        val rotated = rotate(loaded, page.rotation)
        return filter(rotated, page.filter)
    }

    /** Rotated, cropped, filtered bitmap: what the full-screen filter step draws. */
    fun previewCropped(context: Context, page: PageEdit, maxSide: Int = 1280): Bitmap? {
        if (!QuadMath.isUsable(page.quad)) return null
        val loaded = load(context, page.uri, maxSide) ?: return null
        val rotated = rotate(loaded, page.rotation)
        val cropped = warp(rotated, page.quad) ?: return null
        return filter(cropped, page.filter)
    }

    /** Full-size page, ready to print. */
    fun render(context: Context, page: PageEdit): Bitmap? {
        if (!QuadMath.isUsable(page.quad)) return null
        val loaded = load(context, page.uri, MAX_SIDE) ?: return null
        val rotated = rotate(loaded, page.rotation)
        val cropped = warp(rotated, page.quad) ?: return null
        val filtered = filter(cropped, page.filter)
        return adjust(filtered, page.brightness, page.contrast, page.sharpen)
    }

    // ---- crop -------------------------------------------------------------

    /** The default frame sits a hair inside the picture; that is still "no crop". */
    private fun isFullQuad(quad: FloatArray): Boolean =
        quad[0] <= 0.04f && quad[1] <= 0.04f &&
            quad[2] >= 0.96f && quad[3] <= 0.04f &&
            quad[4] >= 0.96f && quad[5] >= 0.96f &&
            quad[6] <= 0.04f && quad[7] >= 0.96f

    /**
     * Maps the crop quadrilateral onto a straight rectangle, so a photo taken at an angle
     * comes out like a flat page. No crop = the bitmap is returned untouched.
     */
    private fun warp(src: Bitmap, quad: FloatArray): Bitmap? {
        if (isFullQuad(quad)) return src
        // A degenerate quad (a corner dragged past its opposite, two corners on one point, a
        // handle at the frame edge) would ask for a zero-size bitmap and throw. Refuse it.
        if (!QuadMath.isUsable(quad)) return null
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
        // The caller owns src: recycling it here is what killed the preview after a drag.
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
            PageFilter.SMART -> smartDocument(source, w, h)
            PageFilter.MAGIC -> magic(source)
            PageFilter.LIGHTEN -> lighten(source)
            PageFilter.TEXT -> text(source)
            PageFilter.GRAY -> gray(source)
            PageFilter.BW -> blackAndWhite(source)
            PageFilter.SHARPEN -> sharpen(source, w, h)
            PageFilter.OUTLINE -> outline(source, w, h)
            PageFilter.PHOTO_SMART -> smartPhoto(source, w, h)
            PageFilter.PHOTO_NATURAL -> photoTone(source, 1.04f, 1.05f, 1f, 1f)
            PageFilter.PHOTO_VIVID -> photoTone(source, 1.10f, 1.38f, 1f, 1f)
            PageFilter.PHOTO_WARM -> photoTone(source, 1.05f, 1.12f, 1.06f, 0.95f)
            PageFilter.PHOTO_COOL -> photoTone(source, 1.05f, 1.12f, 0.95f, 1.07f)
            PageFilter.PHOTO_BW -> photoMono(source, 1.08f)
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

    // ---- smart enhancement ------------------------------------------------

    /** Paper brightness with the ink blurred away: the lighting, as the page would look blank. */
    private fun background(luma: FloatArray, w: Int, h: Int, blurFrac: Float): FloatArray {
        val f = 8
        val sw = max(1, w / f)
        val sh = max(1, h / f)
        val small = FloatArray(sw * sh)
        for (y in 0 until sh) {
            for (x in 0 until sw) {
                var sum = 0f
                var n = 0
                for (dy in 0 until f) {
                    val py = y * f + dy
                    if (py >= h) break
                    for (dx in 0 until f) {
                        val px = x * f + dx
                        if (px >= w) break
                        sum += luma[py * w + px]
                        n++
                    }
                }
                small[y * sw + x] = if (n > 0) sum / n else 0f
            }
        }
        val blurred = boxBlur(small, sw, sh, max(1, (min(sw, sh) * blurFrac).toInt()))
        val out = FloatArray(w * h)
        for (y in 0 until h) {
            val gy = (y + 0.5f) / f - 0.5f
            val y0 = floor(gy).toInt().coerceIn(0, sh - 1)
            val y1 = (y0 + 1).coerceAtMost(sh - 1)
            val fy = (gy - y0).coerceIn(0f, 1f)
            for (x in 0 until w) {
                val gx = (x + 0.5f) / f - 0.5f
                val x0 = floor(gx).toInt().coerceIn(0, sw - 1)
                val x1 = (x0 + 1).coerceAtMost(sw - 1)
                val fx = (gx - x0).coerceIn(0f, 1f)
                val top = blurred[y0 * sw + x0] * (1f - fx) + blurred[y0 * sw + x1] * fx
                val bottom = blurred[y1 * sw + x0] * (1f - fx) + blurred[y1 * sw + x1] * fx
                out[y * w + x] = top * (1f - fy) + bottom * fy
            }
        }
        return out
    }

    /**
     * Shadow removal: every pixel is raised by how much darker the paper around it is, and the same
     * amount is added to all three channels, so the page flattens without the colours going strange.
     */
    private fun flatten(src: IntArray, w: Int, h: Int, strength: Float, maxGain: Float, blurFrac: Float): IntArray {
        val luma = lumaChannel(src)
        val bg = background(luma, w, h, blurFrac)
        val out = IntArray(src.size)
        for (i in src.indices) {
            val gain = (255f / max(bg[i], 12f)).coerceIn(1f, maxGain)
            val delta = ((luma[i] * gain).coerceAtMost(255f) - luma[i]) * strength
            val p = src[i]
            out[i] = (0xFF shl 24) or
                (clamp(((p shr 16) and 0xFF) + delta) shl 16) or
                (clamp(((p shr 8) and 0xFF) + delta) shl 8) or
                clamp((p and 0xFF) + delta)
        }
        return out
    }

    /** 3x3 median on brightness only, carried back onto the colour: creases and grain go, edges stay. */
    private fun medianLuma(src: IntArray, w: Int, h: Int): IntArray {
        val luma = lumaChannel(src)
        val out = IntArray(src.size)
        val window = IntArray(9)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var n = 0
                for (dy in -1..1) {
                    val py = (y + dy).coerceIn(0, h - 1)
                    for (dx in -1..1) {
                        val px = (x + dx).coerceIn(0, w - 1)
                        window[n++] = luma[py * w + px].toInt()
                    }
                }
                window.sort()
                val delta = window[4] - luma[y * w + x]
                val p = src[y * w + x]
                out[y * w + x] = (0xFF shl 24) or
                    (clamp(((p shr 16) and 0xFF) + delta) shl 16) or
                    (clamp(((p shr 8) and 0xFF) + delta) shl 8) or
                    clamp((p and 0xFF) + delta)
            }
        }
        return out
    }

    /** How much fine detail the picture carries: a screen photo sits high, a paper page low. */
    private fun hfMetric(src: IntArray, w: Int, h: Int): Float {
        if (w < 3 || h < 3) return 0f
        val luma = lumaChannel(src)
        var sum = 0.0
        var n = 0
        var y = 1
        while (y < h - 1) {
            var x = 1
            while (x < w - 1) {
                val i = y * w + x
                sum += abs(4 * luma[i] - luma[i - 1] - luma[i + 1] - luma[i - w] - luma[i + w]).toDouble()
                n++
                x += 2
            }
            y += 2
        }
        return if (n == 0) 0f else (sum / n).toFloat()
    }

    /** Moiré: soften the fine grid a phone camera picks up off a monitor, brightness only. */
    private fun deperiod(src: IntArray, w: Int, h: Int, strength: Float): IntArray {
        val luma = lumaChannel(src)
        val blurred = boxBlur(luma, w, h, 1)
        val out = IntArray(src.size)
        for (i in src.indices) {
            val delta = (blurred[i] - luma[i]) * strength
            val p = src[i]
            out[i] = (0xFF shl 24) or
                (clamp(((p shr 16) and 0xFF) + delta) shl 16) or
                (clamp(((p shr 8) and 0xFF) + delta) shl 8) or
                clamp((p and 0xFF) + delta)
        }
        return out
    }

    /** Percentile stretch: paper to white, ink stays where it is. */
    private fun stretch(src: IntArray, pLo: Float, pHi: Float, maxGain: Float, target: Float): IntArray {
        val hist = IntArray(256)
        for (p in src) hist[lumaAt(p)]++
        val total = src.size
        val loTarget = (total * pLo / 100f).toInt()
        val hiTarget = (total * pHi / 100f).toInt()
        var lo = 0
        var hi = 255
        var acc = 0
        for (i in 0..255) {
            acc += hist[i]
            if (acc >= loTarget) {
                lo = i
                break
            }
        }
        acc = 0
        for (i in 0..255) {
            acc += hist[i]
            if (acc >= hiTarget) {
                hi = i
                break
            }
        }
        if (hi - lo < 2) return src
        val gain = min(maxGain, target / (hi - lo).toFloat())
        val out = IntArray(src.size)
        for (i in src.indices) {
            val p = src[i]
            out[i] = (0xFF shl 24) or
                (clamp((((p shr 16) and 0xFF) - lo) * gain) shl 16) or
                (clamp((((p shr 8) and 0xFF) - lo) * gain) shl 8) or
                clamp(((p and 0xFF) - lo) * gain)
        }
        return out
    }

    /** Unsharp mask on brightness only, so colours never fringe. */
    private fun unsharpLuma(src: IntArray, w: Int, h: Int, amount: Float): IntArray {
        val luma = lumaChannel(src)
        val blurred = boxBlur(luma, w, h, 1)
        val out = IntArray(src.size)
        for (i in src.indices) {
            val delta = (luma[i] - blurred[i]) * amount
            val p = src[i]
            out[i] = (0xFF shl 24) or
                (clamp(((p shr 16) and 0xFF) + delta) shl 16) or
                (clamp(((p shr 8) and 0xFF) + delta) shl 8) or
                clamp((p and 0xFF) + delta)
        }
        return out
    }

    private fun gammaLut(src: IntArray, gamma: Float): IntArray {
        val lut = IntArray(256) { clamp(255f * Math.pow(it / 255.0, gamma.toDouble()).toFloat()) }
        val out = IntArray(src.size)
        for (i in src.indices) {
            val p = src[i]
            out[i] = (0xFF shl 24) or (lut[(p shr 16) and 0xFF] shl 16) or
                (lut[(p shr 8) and 0xFF] shl 8) or lut[p and 0xFF]
        }
        return out
    }

    private fun saturateLut(src: IntArray, amount: Float): IntArray {
        val out = IntArray(src.size)
        for (i in src.indices) {
            val p = src[i]
            val r = ((p shr 16) and 0xFF).toFloat()
            val g = ((p shr 8) and 0xFF).toFloat()
            val b = (p and 0xFF).toFloat()
            val grey = (r * 0.299f + g * 0.587f + b * 0.114f)
            out[i] = (0xFF shl 24) or (clamp(grey + (r - grey) * amount) shl 16) or
                (clamp(grey + (g - grey) * amount) shl 8) or clamp(grey + (b - grey) * amount)
        }
        return out
    }

    /** Grey-world white balance: a grey wall photographed under a yellow lamp comes back grey. */
    private fun whiteBalance(src: IntArray): IntArray {
        var sr = 0.0
        var sg = 0.0
        var sb = 0.0
        for (p in src) {
            sr += (p shr 16) and 0xFF
            sg += (p shr 8) and 0xFF
            sb += p and 0xFF
        }
        val n = max(1, src.size).toDouble()
        val mean = (sr + sg + sb) / (3.0 * n)
        val gr = (mean / max(sr / n, 1.0)).coerceIn(0.88, 1.15).toFloat()
        val gg = (mean / max(sg / n, 1.0)).coerceIn(0.88, 1.15).toFloat()
        val gb = (mean / max(sb / n, 1.0)).coerceIn(0.88, 1.15).toFloat()
        val out = IntArray(src.size)
        for (i in src.indices) {
            val p = src[i]
            out[i] = (0xFF shl 24) or
                (clamp(((p shr 16) and 0xFF) * gr) shl 16) or
                (clamp(((p shr 8) and 0xFF) * gg) shl 8) or
                clamp((p and 0xFF) * gb)
        }
        return out
    }

    /** The one-tap page: shadows off, creases and grain off, moiré off, paper white, ink crisp. */
    private fun smartDocument(src: IntArray, w: Int, h: Int): IntArray {
        var out = flatten(src, w, h, 1f, 2.6f, 0.10f)
        out = medianLuma(out, w, h)
        if (hfMetric(out, w, h) > 20f) {
            out = deperiod(out, w, h, 0.40f)
            out = medianLuma(out, w, h)
        }
        out = stretch(out, 2f, 98f, 3.6f, 252f)
        out = gammaLut(out, 1.14f)
        out = unsharpLuma(out, w, h, 0.70f)
        return out
    }

    /** The one-tap photograph: even light, true colour, gentle noise and moiré control, a little bite. */
    private fun smartPhoto(src: IntArray, w: Int, h: Int): IntArray {
        var out = flatten(src, w, h, 0.75f, 1.9f, 0.12f)
        out = whiteBalance(out)
        if (hfMetric(out, w, h) > 18f) out = deperiod(out, w, h, 0.28f)
        out = saturateLut(out, 1.18f)
        out = stretch(out, 1f, 99f, 1.5f, 250f)
        out = gammaLut(out, 0.94f)
        out = unsharpLuma(out, w, h, 0.55f)
        return out
    }

    /** Photo looks: tone curve, saturation, and a warm or cool cast, all cheap LUT work. */
    private fun photoTone(src: IntArray, contrast: Float, saturation: Float, warm: Float, cool: Float): IntArray {
        val lut = IntArray(256) { clamp((it - 128) * contrast + 128f) }
        val out = IntArray(src.size)
        for (i in src.indices) {
            val p = src[i]
            out[i] = (0xFF shl 24) or
                (clamp(lut[(p shr 16) and 0xFF] * warm) shl 16) or
                (lut[(p shr 8) and 0xFF] shl 8) or
                clamp(lut[p and 0xFF] * cool)
        }
        return saturateLut(out, saturation)
    }

    private fun photoMono(src: IntArray, contrast: Float): IntArray {
        val out = IntArray(src.size)
        val lut = IntArray(256) { clamp((it - 128) * contrast + 128f) }
        for (i in src.indices) {
            val v = lut[lumaAt(src[i])]
            out[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        return out
    }

    /**
     * The manual controls on top of any look: brightness, contrast, sharpen.
     * Returns the same bitmap when nothing is set, so the preview never copies for nothing.
     */
    fun adjust(bitmap: Bitmap, brightness: Float, contrast: Float, sharpen: Float): Bitmap {
        if (brightness == 0f && contrast == 0f && sharpen == 0f) return bitmap
        val w = bitmap.width
        val h = bitmap.height
        val src = IntArray(w * h)
        bitmap.getPixels(src, 0, w, 0, 0, w, h)
        val factor = if (contrast >= 0f) 1f + contrast * 1.1f else 1f + contrast * 0.7f
        val offset = brightness * 70f
        val lut = IntArray(256) { clamp((it - 128) * factor + 128f + offset) }
        var out = IntArray(src.size)
        for (i in src.indices) {
            val p = src[i]
            out[i] = (0xFF shl 24) or (lut[(p shr 16) and 0xFF] shl 16) or
                (lut[(p shr 8) and 0xFF] shl 8) or lut[p and 0xFF]
        }
        if (sharpen > 0f) out = unsharpLuma(out, w, h, sharpen * 1.2f)
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(out, 0, w, 0, 0, w, h)
        return result
    }

    private fun lumaChannel(src: IntArray): FloatArray {
        val out = FloatArray(src.size)
        for (i in src.indices) out[i] = lumaAt(src[i]).toFloat()
        return out
    }

    private fun lumaAt(p: Int): Int =
        (((p shr 16) and 0xFF) * 77 + ((p shr 8) and 0xFF) * 150 + (p and 0xFF) * 29) shr 8

    /** Separable box blur with a running sum: O(n) whatever the radius. */
    private fun boxBlur(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        if (radius < 1) return src.copyOf()
        val k = radius * 2 + 1
        val tmp = FloatArray(w * h)
        val out = FloatArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            var sum = 0f
            for (x in -radius..radius) sum += src[row + x.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                tmp[row + x] = sum / k
                sum += src[row + (x + radius + 1).coerceIn(0, w - 1)] - src[row + (x - radius).coerceIn(0, w - 1)]
            }
        }
        for (x in 0 until w) {
            var sum = 0f
            for (y in -radius..radius) sum += tmp[y.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                out[y * w + x] = sum / k
                sum += tmp[(y + radius + 1).coerceIn(0, h - 1) * w + x] - tmp[(y - radius).coerceIn(0, h - 1) * w + x]
            }
        }
        return out
    }

    // ---- edge detection ---------------------------------------------------

    /**
     * Finds the paper in the picture so the review screen opens with the frame already on it.
     * Works on a small copy: the biggest bright blob, as four corners. Returns null when the
     * picture does not look like a page on a darker surface, and the caller keeps its default.
     */
    fun detectQuad(context: Context, uri: Uri, rotation: Int, targetAspect: Float = 0f): FloatArray? {
        val small = load(context, uri, 360) ?: return null
        return detectQuadFromBitmap(rotate(small, rotation), targetAspect)
    }

    /** The same detection the crop screen trusts, for a live camera frame or any bitmap. */
    fun detectQuadFromBitmap(bitmap: Bitmap, targetAspect: Float = 0f): FloatArray? = try {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        EdgeDetector.detect(pixels, w, h, targetAspect)
    } catch (t: Throwable) {
        null
    }

    private fun detectQuadBody(bitmap: Bitmap): FloatArray? {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 48 || h < 48) return null
        val src = IntArray(w * h)
        bitmap.getPixels(src, 0, w, 0, 0, w, h)
        val luma = boxBlur(lumaChannel(src), w, h, 2)
        val threshold = otsu(luma)
        val mask = BooleanArray(w * h) { luma[it] > threshold }
        val seen = BooleanArray(w * h)
        val queue = IntArray(w * h)

        var bestStart = -1
        var bestArea = 0
        var bestMinX = 0
        var bestMaxX = 0
        var bestMinY = 0
        var bestMaxY = 0
        for (start in 0 until w * h) {
            if (!mask[start] || seen[start]) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            seen[start] = true
            var area = 0
            var minX = w
            var maxX = 0
            var minY = h
            var maxY = 0
            while (head < tail) {
                val i = queue[head++]
                area++
                val x = i % w
                val y = i / w
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                if (x > 0 && mask[i - 1] && !seen[i - 1]) { seen[i - 1] = true; queue[tail++] = i - 1 }
                if (x < w - 1 && mask[i + 1] && !seen[i + 1]) { seen[i + 1] = true; queue[tail++] = i + 1 }
                if (y > 0 && mask[i - w] && !seen[i - w]) { seen[i - w] = true; queue[tail++] = i - w }
                if (y < h - 1 && mask[i + w] && !seen[i + w]) { seen[i + w] = true; queue[tail++] = i + w }
            }
            if (area > bestArea) {
                bestArea = area
                bestStart = start
                bestMinX = minX
                bestMaxX = maxX
                bestMinY = minY
                bestMaxY = maxY
            }
        }
        if (bestStart < 0) return null
        // The blob has to look like a page: a filled shape, not the surface around it.
        val frameArea = ((bestMaxX - bestMinX + 1).toFloat() * (bestMaxY - bestMinY + 1)) / (w * h).toFloat()
        val fill = bestArea / ((bestMaxX - bestMinX + 1).toFloat() * (bestMaxY - bestMinY + 1))
        var borders = 0
        if (bestMinX <= 1) borders++
        if (bestMaxX >= w - 2) borders++
        if (bestMinY <= 1) borders++
        if (bestMaxY >= h - 2) borders++
        if (borders >= 3 || fill < 0.55f || frameArea < 0.2f || frameArea > 0.9f) return null

        // walk that blob again, this time keeping its own pixels
        val blob = BooleanArray(w * h)
        var head = 0
        var tail = 0
        queue[tail++] = bestStart
        blob[bestStart] = true
        var sumMin = Int.MAX_VALUE
        var sumMax = Int.MIN_VALUE
        var diffMin = Int.MAX_VALUE
        var diffMax = Int.MIN_VALUE
        var tl = bestStart
        var tr = bestStart
        var br = bestStart
        var bl = bestStart
        while (head < tail) {
            val i = queue[head++]
            val x = i % w
            val y = i / w
            val sum = x + y
            val diff = x - y
            if (sum < sumMin) { sumMin = sum; tl = i }
            if (sum > sumMax) { sumMax = sum; br = i }
            if (diff > diffMax) { diffMax = diff; tr = i }
            if (diff < diffMin) { diffMin = diff; bl = i }
            if (x > 0 && mask[i - 1] && !blob[i - 1]) { blob[i - 1] = true; queue[tail++] = i - 1 }
            if (x < w - 1 && mask[i + 1] && !blob[i + 1]) { blob[i + 1] = true; queue[tail++] = i + 1 }
            if (y > 0 && mask[i - w] && !blob[i - w]) { blob[i - w] = true; queue[tail++] = i - w }
            if (y < h - 1 && mask[i + w] && !blob[i + w]) { blob[i + w] = true; queue[tail++] = i + w }
        }

        val corners = intArrayOf(tl, tr, br, bl)
        val quad = FloatArray(8)
        var cx = 0f
        var cy = 0f
        for (k in 0 until 4) {
            cx += (corners[k] % w) / 4f
            cy += (corners[k] / w) / 4f
        }
        for (k in 0 until 4) {
            val x = (corners[k] % w).toFloat()
            val y = (corners[k] / w).toFloat()
            // a hair outward, so the paper edge sits inside the frame rather than on it
            val nx = x + (x - cx) * 0.02f
            val ny = y + (y - cy) * 0.02f
            quad[k * 2] = (nx / w).coerceIn(0f, 1f)
            quad[k * 2 + 1] = (ny / h).coerceIn(0f, 1f)
        }
        val area = polygonArea(quad)
        if (area < 0.15f || area > 0.995f) return null
        return quad
    }

    private fun polygonArea(quad: FloatArray): Float {
        var sum = 0f
        for (i in 0 until 4) {
            val x1 = quad[i * 2]
            val y1 = quad[i * 2 + 1]
            val x2 = quad[((i + 1) % 4) * 2]
            val y2 = quad[((i + 1) % 4) * 2 + 1]
            sum += x1 * y2 - x2 * y1
        }
        return abs(sum) / 2f
    }

    /** Otsu's threshold on the brightness histogram. */
    private fun otsu(values: FloatArray): Float {
        val hist = IntArray(256)
        for (v in values) hist[v.toInt().coerceIn(0, 255)]++
        val total = values.size
        var sum = 0.0
        for (i in 0..255) sum += i.toDouble() * hist[i]
        var sumB = 0.0
        var wB = 0
        var best = 0.0
        var threshold = 128
        for (t in 0..255) {
            wB += hist[t]
            if (wB == 0) continue
            val wF = total - wB
            if (wF == 0) break
            sumB += t.toDouble() * hist[t]
            val mB = sumB / wB
            val mF = (sum - sumB) / wF
            val between = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (between > best) {
                best = between
                threshold = t
            }
        }
        return threshold.toFloat()
    }

    /** Stacks the pages into one long picture, the way a long receipt or a list reads. */
    fun mergeLong(pages: List<Bitmap>, gap: Int = 12): Bitmap? {
        if (pages.isEmpty()) return null
        val width = pages.maxOf { it.width }
        val heights = pages.map { bmp ->
            if (bmp.width == width) bmp.height else (bmp.height.toFloat() * width / bmp.width).roundToInt()
        }
        var total = gap * (pages.size - 1)
        heights.forEach { total += it }
        val maxHeight = 14000
        val shrink = if (total > maxHeight) maxHeight.toFloat() / total else 1f
        val outW = (width * shrink).roundToInt().coerceAtLeast(1)
        val outH = (total * shrink).roundToInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(android.graphics.Color.WHITE)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        var y = 0f
        pages.forEachIndexed { index, bmp ->
            val drawH = heights[index] * shrink
            canvas.drawBitmap(bmp, null, RectF(0f, y, outW.toFloat(), y + drawH), paint)
            y += drawH + gap * shrink
        }
        return out
    }

    /**
     * A long image straight from the page files: the sizes are read first, the strip is sized
     * once, then each page is decoded at the size it will be drawn at and dropped again. The old
     * version decoded every page at full size at once, which is how a long document ran a phone
     * out of memory.
     */
    fun mergeLongFiles(context: Context, pages: List<File>, gap: Int = 12): Bitmap? {
        if (pages.isEmpty()) return null
        val widths = IntArray(pages.size)
        val heights = IntArray(pages.size)
        pages.forEachIndexed { index, file ->
            val size = boundsOf(context, Uri.fromFile(file)) ?: return null
            widths[index] = size.first
            heights[index] = size.second
        }
        val layout = OutputMath.longLayout(widths, heights, gap) ?: return null
        val out = try {
            Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888)
        } catch (o: OutOfMemoryError) {
            return null
        } catch (t: Throwable) {
            return null
        }
        val canvas = Canvas(out)
        canvas.drawColor(android.graphics.Color.WHITE)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        var y = 0f
        pages.forEachIndexed { index, file ->
            val target = maxOf(layout.width, layout.rows[index])
            val bitmap = load(context, Uri.fromFile(file), target)
            if (bitmap == null) {
                out.recycle()
                return null
            }
            try {
                val bottom = y + layout.rows[index]
                canvas.drawBitmap(bitmap, null, RectF(0f, y, layout.width.toFloat(), bottom), paint)
                y = bottom + layout.gap
            } finally {
                bitmap.recycle()
            }
        }
        return out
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

    /**
     * Draws one page into an open document. The caller keeps the bitmap and may recycle it right
     * after, which is what lets a long export hold one page in memory instead of all of them.
     */
    fun addPdfPage(doc: PdfDocument, bitmap: Bitmap, pageSize: PdfPageSize, number: Int): Boolean = try {
        val (pageW, pageH) = OutputMath.pdfPage(pageSize, bitmap.width, bitmap.height)
        val page = doc.startPage(
            PdfDocument.PageInfo.Builder(pageW, pageH, number).create()
        )
        val availableW = pageW - MARGIN * 2
        val availableH = pageH - MARGIN * 2
        val scale = minOf(availableW / bitmap.width.toFloat(), availableH / bitmap.height.toFloat())
        val width = bitmap.width * scale
        val height = bitmap.height * scale
        val left = (pageW - width) / 2f
        val top = (pageH - height) / 2f
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        page.canvas.drawBitmap(bitmap, null, RectF(left, top, left + width, top + height), paint)
        doc.finishPage(page)
        true
    } catch (t: Throwable) {
        false
    }

    fun writePdf(doc: PdfDocument, outFile: File): Boolean = try {
        outFile.outputStream().use { doc.writeTo(it) }
        outFile.exists() && outFile.length() > 0L
    } catch (t: Throwable) {
        false
    }

    fun buildPdf(pages: List<Bitmap>, outFile: File, pageSize: PdfPageSize = PdfPageSize.A4): Boolean {
        if (pages.isEmpty()) return false
        val doc = PdfDocument()
        return try {
            var index = 0
            var ok = true
            while (index < pages.size && ok) {
                ok = addPdfPage(doc, pages[index], pageSize, index + 1)
                index++
            }
            ok && writePdf(doc, outFile)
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
