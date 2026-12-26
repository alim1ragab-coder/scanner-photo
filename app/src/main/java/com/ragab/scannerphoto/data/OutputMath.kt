package com.ragab.scannerphoto.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The arithmetic behind the output choices, kept pure so a JVM test can check it. */
object OutputMath {

    const val A4_W = 595
    const val A4_H = 842
    const val LETTER_W = 612
    const val LETTER_H = 792
    const val MARGIN = 22f

    /** Page dimensions in PDF points for a page size and the image that goes on it. */
    fun pdfPage(size: PdfPageSize, imageW: Int, imageH: Int): Pair<Int, Int> = when (size) {
        PdfPageSize.A4 -> A4_W to A4_H
        PdfPageSize.LETTER -> LETTER_W to LETTER_H
        PdfPageSize.FIT -> {
            val width = A4_W
            val height = (width * imageH.toFloat() / imageW.toFloat()).toInt()
                .coerceAtLeast((MARGIN * 2).toInt() + 1)
            width to height
        }
    }

    /** Where the image sits inside the page, centred, keeping its shape. */
    fun placement(
        pageW: Int,
        pageH: Int,
        imageW: Int,
        imageH: Int
    ): FloatArray {
        val availableW = pageW - MARGIN * 2
        val availableH = pageH - MARGIN * 2
        val scale = minOf(availableW / imageW.toFloat(), availableH / imageH.toFloat())
        val width = imageW * scale
        val height = imageH * scale
        val left = (pageW - width) / 2f
        val top = (pageH - height) / 2f
        return floatArrayOf(left, top, left + width, top + height)
    }

    /**
     * The power-of-two subsample for a decode that must still end at least [maxSide] on its
     * longest side. Halving on the longest side, instead of requiring both sides to stay above
     * the target, is what keeps a 12 MP photo from being decoded at full size and then scaled
     * down again: 4000x3000 for a 2000-pixel page decodes at 2000x1500, a quarter of the memory.
     */
    fun decodeSample(width: Int, height: Int, maxSide: Int): Int {
        if (width <= 0 || height <= 0 || maxSide <= 0) return 1
        val longest = max(width, height)
        var sample = 1
        while (longest / (sample * 2) >= maxSide) sample *= 2
        return sample
    }

    /**
     * A long image: the size of the whole strip, the gap between pages, and how tall each page
     * is drawn. Plain numbers, so the layout can be tested without a bitmap.
     */
    class LongLayout(val width: Int, val height: Int, val gap: Int, val rows: IntArray)

    /**
     * Lays out the long image: every page scaled to the widest one and stacked, then the whole
     * strip scaled down until it fits both [maxWidth] and a budget of [maxPixels]. The budget is
     * the real limit, because memory goes with width times height, not with either one alone:
     * 1400 x 16000 looks harmless and is 90 MB, which is why the height is derived from the
     * budget instead of being a number of its own. At 4 bytes a pixel, 12 million pixels is 48 MB.
     */
    fun longLayout(
        widths: IntArray,
        heights: IntArray,
        gap: Int = 12,
        maxWidth: Int = 1400,
        maxPixels: Int = 12_000_000
    ): LongLayout? {
        if (widths.isEmpty() || widths.size != heights.size) return null
        if (widths.any { it <= 0 } || heights.any { it <= 0 }) return null
        if (maxPixels <= 0) return null
        val widest = widths.maxOrNull() ?: return null
        val full = IntArray(widths.size) { i ->
            max(
                1,
                if (widths[i] == widest) heights[i]
                else (heights[i].toFloat() * widest / widths[i]).roundToInt()
            )
        }
        val total = full.sum() + gap * (full.size - 1)
        if (total <= 0) return null
        val widthFit = if (widest > maxWidth) maxWidth.toFloat() / widest else 1f
        // Area shrinks with the square of the scale, so the pixel budget gives its own scale.
        val pixelFit = kotlin.math.sqrt(maxPixels.toDouble() / (widest.toDouble() * total)).toFloat()
        val shrink = minOf(widthFit, pixelFit)
        val outW = max(1, (widest * shrink).roundToInt())
        // Whatever the rounding did to the width, the height can only use what is left.
        val outH = min(
            max(1, (total * shrink).roundToInt()),
            max(1, maxPixels / outW)
        )
        // Rows follow the height that was actually allowed, so the strip never draws past its end.
        val rowScale = outH.toFloat() / total
        return LongLayout(
            width = outW,
            height = outH,
            gap = max(1, (gap * rowScale).roundToInt()),
            rows = IntArray(full.size) { max(1, (full[it] * rowScale).roundToInt()) }
        )
    }

    /** The stacked size of a long image: every page on top of the next, capped in height. */
    fun longImageSize(sizes: List<Pair<Int, Int>>, maxHeight: Int = 14000): Pair<Int, Int> {
        if (sizes.isEmpty()) return 0 to 0
        val width = sizes.maxOf { it.first }
        var height = 0
        for ((w, h) in sizes) {
            val scaled = if (w == width) h else (h.toFloat() * width / w).toInt()
            height += scaled.coerceAtLeast(1)
            if (height >= maxHeight) return width to maxHeight
        }
        return width to height.coerceAtLeast(1)
    }

    /**
     * The page for a picture printed on its own: A4 wide, as tall as the picture's own shape makes
     * it. A long image then prints as one tall sheet instead of being cut into pages.
     */
    fun imagePage(imageW: Int, imageH: Int, width: Int = A4_W): Pair<Int, Int> {
        if (imageW <= 0 || imageH <= 0) return width to A4_H
        val height = (width * imageH.toFloat() / imageW.toFloat()).roundToInt()
        return width to height.coerceIn(1, 14000)
    }

    /** ISO/IEC 7810 ID-1, the size of a bank card, in PDF points: 85.60 x 53.98 mm. */
    const val CARD_W = 242.6f
    const val CARD_H = 153.1f

    /**
     * No margin around a card pair: he decided the image is cropped to the exact size of the front
     * and the back, edge to edge. Kept as a named share rather than deleted, so the page, the
     * slots and the image all read their margin from one place.
     */
    const val CARD_BORDER_FRACTION = 0f

    /** The border in points for a card of [cardW] points. */
    fun cardBorder(cardW: Float = CARD_W): Float = cardW * CARD_BORDER_FRACTION

    /**
     * Where each side of a card goes on the page: side by side at the card's real physical size,
     * centred, front on the left. A card copy is worth something only if it comes out the size of
     * the card in his hand, so this is a fixed size and not a share of the page.
     */
    fun cardSlots(
        count: Int,
        pageW: Int = A4_W,
        pageH: Int = A4_H,
        gap: Float = 24f
    ): List<FloatArray> {
        if (count <= 0) return emptyList()
        val totalW = CARD_W * count + gap * (count - 1)
        val top = (pageH - CARD_H) / 2f
        val first = (pageW - totalW) / 2f
        return (0 until count).map { i ->
            val left = first + i * (CARD_W + gap)
            floatArrayOf(left, top, left + CARD_W, top + CARD_H)
        }
    }

    /**
     * Where each side of a card goes when the sides are stacked: the same width for both, one
     * directly on the next with no gap, centred on the page, and never taller than the page.
     * A pair that came out of two different captures has two different shapes; this is what makes
     * them one consistent page instead of two rectangles with white around them.
     */
    fun cardStack(
        widths: IntArray,
        heights: IntArray,
        pageW: Int = A4_W,
        pageH: Int = A4_H,
        cardW: Float = CARD_W,
        margin: Float = MARGIN
    ): List<FloatArray> {
        if (widths.isEmpty() || widths.size != heights.size) return emptyList()
        if (widths.any { it <= 0 } || heights.any { it <= 0 }) return emptyList()
        val full = widths.mapIndexed { i, w -> cardW * heights[i].toFloat() / w.toFloat() }
        val total = full.sum()
        if (total <= 0f) return emptyList()
        val room = pageH - margin * 2
        val scale = if (total > room) room / total else 1f
        val width = cardW * scale
        val left = (pageW - width) / 2f
        var top = (pageH - total * scale) / 2f
        return full.map { h ->
            val slot = floatArrayOf(left, top, left + width, top + h * scale)
            top += h * scale
            slot
        }
    }

    /**
     * The page for a card pair: exactly the two sides, one above the other, nothing else. A card
     * copy is the card, not an A4 sheet with a card floating in the middle of it, so the page is
     * as wide as one card and as tall as the two stacked. A4 stays for documents.
     */
    fun cardPage(
        widths: IntArray,
        heights: IntArray,
        cardW: Float = CARD_W,
        border: Float = cardBorder()
    ): Pair<Int, Int> {
        if (widths.isEmpty() || widths.size != heights.size) return A4_W to A4_H
        if (widths.any { it <= 0 } || heights.any { it <= 0 }) return A4_W to A4_H
        val total = widths.mapIndexed { i, w -> cardW * heights[i].toFloat() / w.toFloat() }.sum()
        if (total <= 0f) return A4_W to A4_H
        return (cardW + border * 2f).roundToInt().coerceAtLeast(1) to
            (total + border * 2f).roundToInt().coerceAtLeast(1)
    }

    /** The rectangle an image takes inside [rect] keeping its own shape, centred in it. */
    fun fitInside(rect: FloatArray, imageW: Int, imageH: Int): FloatArray {
        val boxW = rect[2] - rect[0]
        val boxH = rect[3] - rect[1]
        if (imageW <= 0 || imageH <= 0 || boxW <= 0f || boxH <= 0f) return rect
        val scale = minOf(boxW / imageW, boxH / imageH)
        val width = imageW * scale
        val height = imageH * scale
        val left = rect[0] + (boxW - width) / 2f
        val top = rect[1] + (boxH - height) / 2f
        return floatArrayOf(left, top, left + width, top + height)
    }

    /** Scan_2026-12-26_1432 */
    fun defaultName(date: Date, prefix: String = "Scan"): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US)
        return prefix + "_" + fmt.format(date)
    }
}
