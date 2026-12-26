package com.ragab.scannerphoto.ui

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * The four-point transform behind the crop: the quad a person framed becomes a straight page.
 *
 * Pure Kotlin, so the JVM tests can prove the corners land exactly where they were framed and
 * that the page keeps the shape of the paper instead of the shape the camera angle gave it.
 * The crop step used to be talked about as if it took the axis-aligned bounds of the quad; the
 * tests here are what says whether that is true.
 */
object WarpMath {

    const val MIN_OUTPUT = 32
    const val MAX_OUTPUT = 2200

    /** The quad in source pixels: x0,y0, x1,y1, x2,y2, x3,y3. */
    fun sourcePoints(quad: FloatArray, width: Int, height: Int): FloatArray = floatArrayOf(
        quad[0] * width, quad[1] * height,
        quad[2] * width, quad[3] * height,
        quad[4] * width, quad[5] * height,
        quad[6] * width, quad[7] * height
    )

    /**
     * The size of the straight page: the average of each pair of opposite edges. A page shot at
     * an angle has one pair foreshortened, so neither the near nor the far edge is its real
     * length; the average is what keeps the result the shape the paper really is.
     */
    fun outputSize(quad: FloatArray, width: Int, height: Int): IntArray {
        val p = sourcePoints(quad, width, height)
        val top = hypot(p[2] - p[0], p[3] - p[1])
        val bottom = hypot(p[4] - p[6], p[5] - p[7])
        val left = hypot(p[6] - p[0], p[7] - p[1])
        val right = hypot(p[4] - p[2], p[5] - p[3])
        return intArrayOf(
            fit((top + bottom) / 2f),
            fit((left + right) / 2f)
        )
    }

    private fun fit(value: Float): Int = value.roundToInt().coerceIn(MIN_OUTPUT, MAX_OUTPUT)

    /**
     * The unit square (0,0)-(1,1) mapped onto the quad. Returns a, b, c, d, e, f, g, h with
     *
     *     sx = (a*u + b*v + c) / (g*u + h*v + 1)
     *     sy = (d*u + e*v + f) / (g*u + h*v + 1)
     *
     * so the four corners of the square land on the four corners of the quad exactly, and the
     * edges between them stay straight. A quad with no perspective in it gives g = h = 0, which
     * is the plain affine map.
     */
    fun transform(quad: FloatArray, width: Int, height: Int): FloatArray {
        val p = sourcePoints(quad, width, height)
        val x0 = p[0]
        val y0 = p[1]
        val x1 = p[2]
        val y1 = p[3]
        val x2 = p[4]
        val y2 = p[5]
        val x3 = p[6]
        val y3 = p[7]
        val dx1 = x1 - x2
        val dx2 = x3 - x2
        val dx3 = x0 - x1 + x2 - x3
        val dy1 = y1 - y2
        val dy2 = y3 - y2
        val dy3 = y0 - y1 + y2 - y3
        var g = 0f
        var h = 0f
        if (abs(dx3) > 0.0001f || abs(dy3) > 0.0001f) {
            val den = dx1 * dy2 - dx2 * dy1
            if (abs(den) > 0.000001f) {
                g = (dx3 * dy2 - dx2 * dy3) / den
                h = (dx1 * dy3 - dx3 * dy1) / den
            }
        }
        return floatArrayOf(
            x1 - x0 + g * x1,
            x3 - x0 + h * x3,
            x0,
            y1 - y0 + g * y1,
            y3 - y0 + h * y3,
            y0,
            g,
            h
        )
    }

    /** Where page point (u,v) comes from in the source picture. */
    fun sourceX(t: FloatArray, u: Float, v: Float): Float {
        val w = t[6] * u + t[7] * v + 1f
        if (abs(w) < 0.000001f) return -1f
        return (t[0] * u + t[1] * v + t[2]) / w
    }

    fun sourceY(t: FloatArray, u: Float, v: Float): Float {
        val w = t[6] * u + t[7] * v + 1f
        if (abs(w) < 0.000001f) return -1f
        return (t[3] * u + t[4] * v + t[5]) / w
    }
}
