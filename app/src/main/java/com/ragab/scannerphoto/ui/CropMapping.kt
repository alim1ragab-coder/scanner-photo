package com.ragab.scannerphoto.ui

import kotlin.math.hypot

/**
 * The one place that maps between the screen and the photo in the crop step.
 *
 * Everything that touches a coordinate - drawing the image, drawing the handles, hit-testing a
 * drag, moving a corner and sampling the magnifier - goes through this, so a change can never
 * make the picture and the finger disagree. Pure maths, so the JVM tests can check the direction
 * of a drag at any zoom on a letterboxed image.
 */
class CropMapping(
    val boxWidth: Float,
    val boxHeight: Float,
    val bitmapWidth: Int,
    val bitmapHeight: Int,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f
) {
    val fitScale: Float = if (boxWidth <= 0f || boxHeight <= 0f) {
        1f
    } else {
        minOf(boxWidth / bitmapWidth, boxHeight / bitmapHeight)
    }
    val fitWidth: Float = bitmapWidth * fitScale
    val fitHeight: Float = bitmapHeight * fitScale
    val left: Float = (boxWidth - fitWidth) / 2f
    val top: Float = (boxHeight - fitHeight) / 2f
    private val centerX = boxWidth / 2f
    private val centerY = boxHeight / 2f

    /** Image coordinates (0..1) to screen pixels. */
    fun screenX(imageX: Float): Float = centerX + (left + imageX * fitWidth - centerX) * zoom + panX
    fun screenY(imageY: Float): Float = centerY + (top + imageY * fitHeight - centerY) * zoom + panY

    /** Screen pixels back to image coordinates (0..1). The exact inverse of the two above. */
    fun imageX(screenX: Float): Float =
        ((screenX - panX - centerX) / zoom + centerX - left) / fitWidth

    fun imageY(screenY: Float): Float =
        ((screenY - panY - centerY) / zoom + centerY - top) / fitHeight

    /** How far a one-pixel screen drag moves the crop, in image units. */
    val pixelsPerImageX: Float get() = fitWidth * zoom
    val pixelsPerImageY: Float get() = fitHeight * zoom

    companion object {
        /**
         * The handle whose drawn position is closest to [x], [y] within [radius], or -1 when the
         * finger is not near one. It reads the quad it is given, so a caller that passes the quad
         * as it is now can never grab a handle where it used to be.
         */
        fun nearestHandle(
            mapping: CropMapping,
            quad: FloatArray,
            x: Float,
            y: Float,
            radius: Float
        ): Int {
            var best = -1
            var bestDistance = radius
            for (i in 0 until 8) {
                val distance = hypot(x - handleX(mapping, quad, i), y - handleY(mapping, quad, i))
                if (distance <= bestDistance) {
                    bestDistance = distance
                    best = i
                }
            }
            return best
        }

        /** Position of handle [index]: 0..3 corners, 4..7 the midpoint of edge index-4. */
        fun handleX(mapping: CropMapping, quad: FloatArray, index: Int): Float = if (index < 4) {
            mapping.screenX(quad[index * 2])
        } else {
            val edge = index - 4
            mapping.screenX((quad[edge * 2] + quad[((edge + 1) % 4) * 2]) / 2f)
        }

        fun handleY(mapping: CropMapping, quad: FloatArray, index: Int): Float = if (index < 4) {
            mapping.screenY(quad[index * 2 + 1])
        } else {
            val edge = index - 4
            mapping.screenY((quad[edge * 2 + 1] + quad[((edge + 1) % 4) * 2 + 1]) / 2f)
        }
    }
}
