package com.ragab.scannerphoto.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    /** Scan_2026-12-26_1432 */
    fun defaultName(date: Date, prefix: String = "Scan"): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US)
        return prefix + "_" + fmt.format(date)
    }
}
