package com.ragab.scannerphoto.ui

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Guard rails for the crop quad. Pure Kotlin, so the JVM tests can throw the awkward cases at
 * it: corners dragged across each other, two corners on the same point, a handle pushed to the
 * frame edge, a quad with no area at all. A quad that fails these is never warped - the caller
 * skips the preview instead of asking for a zero-size bitmap.
 */
object QuadMath {

    const val MIN_SIDE_FRACTION = 0.02f
    const val MIN_AREA_FRACTION = 0.005f

    fun isUsable(quad: FloatArray): Boolean {
        if (quad.size != 8) return false
        for (value in quad) if (value.isNaN() || value < -0.25f || value > 1.25f) return false
        if (polygonArea(quad) < MIN_AREA_FRACTION) return false
        if (!isSimple(quad)) return false
        return shortestSide(quad) >= MIN_SIDE_FRACTION
    }

    /** Shoelace area of the four corners, in normalised units. */
    fun polygonArea(quad: FloatArray): Float {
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

    fun shortestSide(quad: FloatArray): Float {
        var shortest = Float.MAX_VALUE
        for (i in 0 until 4) {
            val a = i
            val b = (i + 1) % 4
            val length = hypot(quad[b * 2] - quad[a * 2], quad[b * 2 + 1] - quad[a * 2 + 1])
            if (length < shortest) shortest = length
        }
        return shortest
    }

    /** True when no two edges cross, which is what a corner dragged past its opposite breaks. */
    fun isSimple(quad: FloatArray): Boolean {
        val a0 = Point(quad[0], quad[1])
        val a1 = Point(quad[2], quad[3])
        val a2 = Point(quad[4], quad[5])
        val a3 = Point(quad[6], quad[7])
        val edges = listOf(a0 to a1, a1 to a2, a2 to a3, a3 to a0)
        for (i in edges.indices) {
            for (j in i + 1 until edges.size) {
                if (j == i + 1 || (i == 0 && j == edges.size - 1)) continue
                if (segmentsCross(edges[i].first, edges[i].second, edges[j].first, edges[j].second)) {
                    return false
                }
            }
        }
        return true
    }

    private data class Point(val x: Float, val y: Float)

    private fun orientation(a: Point, b: Point, c: Point): Int {
        val value = (b.y - a.y) * (c.x - b.x) - (b.x - a.x) * (c.y - b.y)
        return when {
            value > 0.00001f -> 1
            value < -0.00001f -> -1
            else -> 0
        }
    }

    private fun segmentsCross(p1: Point, p2: Point, p3: Point, p4: Point): Boolean {
        val d1 = orientation(p1, p2, p3)
        val d2 = orientation(p1, p2, p4)
        val d3 = orientation(p3, p4, p1)
        val d4 = orientation(p3, p4, p2)
        return d1 != d2 && d3 != d4
    }
}
