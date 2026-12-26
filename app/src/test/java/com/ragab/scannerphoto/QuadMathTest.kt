package com.ragab.scannerphoto

import com.ragab.scannerphoto.ui.QuadMath
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The awkward crop quads a thumb actually produces. Each of these used to reach the warp and
 * could ask for a zero-size bitmap, which is what closed the app mid-drag.
 */
class QuadMathTest {

    @Test
    fun aNormalQuadIsAccepted() {
        val quad = floatArrayOf(0.10f, 0.10f, 0.90f, 0.12f, 0.88f, 0.90f, 0.12f, 0.88f)
        assertTrue(QuadMath.isUsable(quad))
    }

    @Test
    fun aCornerDraggedAcrossTheOppositeEdgeIsRejected() {
        // corners 2 and 3 swapped: the two side edges cross in the middle, a bowtie
        val quad = floatArrayOf(0.10f, 0.10f, 0.90f, 0.10f, 0.10f, 0.90f, 0.90f, 0.90f)
        assertFalse("a self-intersecting quad must be refused", QuadMath.isUsable(quad))
        assertFalse(QuadMath.isSimple(quad))
    }

    @Test
    fun twoCornersDraggedOntoEachOtherAreRejected() {
        val quad = floatArrayOf(0.20f, 0.20f, 0.20f, 0.20f, 0.80f, 0.80f, 0.10f, 0.90f)
        assertFalse("a collapsed side must be refused", QuadMath.isUsable(quad))
        assertTrue(QuadMath.shortestSide(quad) < QuadMath.MIN_SIDE_FRACTION)
    }

    @Test
    fun aHandleDraggedToTheFrameEdgeIsStillAccepted() {
        val quad = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
        assertTrue("the whole frame is a valid crop", QuadMath.isUsable(quad))
    }

    @Test
    fun aZeroAreaQuadIsRejected() {
        val quad = floatArrayOf(0.30f, 0.50f, 0.60f, 0.50f, 0.90f, 0.50f, 0.10f, 0.50f)
        assertFalse("a flat quad has no area to warp", QuadMath.isUsable(quad))
        assertTrue(QuadMath.polygonArea(quad) < QuadMath.MIN_AREA_FRACTION)
    }

    @Test
    fun aQuadWithAWildValueIsRejected() {
        val quad = floatArrayOf(Float.NaN, 0.1f, 0.9f, 0.1f, 0.9f, 0.9f, 0.1f, 0.9f)
        assertFalse("NaN corners must never reach the maths", QuadMath.isUsable(quad))
        val outOfRange = floatArrayOf(0.1f, 0.1f, 0.9f, 0.1f, 0.9f, 0.9f, 0.1f, 9f)
        assertFalse(QuadMath.isUsable(outOfRange))
    }
}
