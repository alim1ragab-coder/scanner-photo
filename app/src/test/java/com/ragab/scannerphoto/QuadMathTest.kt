package com.ragab.scannerphoto

import com.ragab.scannerphoto.ui.CropMapping
import com.ragab.scannerphoto.ui.QuadMath
import org.junit.Assert.assertEquals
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

    // ---- the finger-to-photo mapping, which is what Ali says is inverted on his phone ----

    @Test
    fun aDragMovesTheCornerTheSameWayOnALetterboxedWidePhoto() {
        // 4000x2000 photo in a 1080x1200 box: letterboxed vertically
        val mapping = CropMapping(1080f, 1200f, 4000, 2000)
        val before = 0.30f
        val after = mapping.imageX(mapping.screenX(before) + 40f)
        assertTrue("dragging right must move the crop right", after > before)
        assertEquals(before + 40f / mapping.pixelsPerImageX, after, 0.0001f)
    }

    @Test
    fun aDragMovesTheCornerTheSameWayOnALetterboxedTallPhoto() {
        // 2000x4000 photo in a 1080x1200 box: letterboxed horizontally
        val mapping = CropMapping(1080f, 1200f, 2000, 4000)
        val before = 0.30f
        val after = mapping.imageX(mapping.screenX(before) + 40f)
        assertTrue("dragging right must move the crop right", after > before)
        assertEquals(before + 40f / mapping.pixelsPerImageX, after, 0.0001f)
    }

    @Test
    fun theMappingStillPointsTheRightWayAtThreeTimesZoom() {
        val mapping = CropMapping(1080f, 1200f, 4000, 3000, zoom = 3f, panX = -120f, panY = 60f)
        for (start in listOf(0.2f, 0.5f, 0.8f)) {
            val afterX = mapping.imageX(mapping.screenX(start) + 25f)
            val afterY = mapping.imageY(mapping.screenY(start) + 25f)
            assertTrue("x must follow the finger at 3x", afterX > start)
            assertTrue("y must follow the finger at 3x", afterY > start)
            assertEquals(start + 25f / mapping.pixelsPerImageX, afterX, 0.0001f)
            assertEquals(start + 25f / mapping.pixelsPerImageY, afterY, 0.0001f)
        }
    }

    @Test
    fun theMappingRoundTripsEverywhere() {
        val mapping = CropMapping(1080f, 1200f, 3000, 4000, zoom = 2.5f, panX = 40f, panY = -30f)
        for (value in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            assertEquals(value, mapping.imageX(mapping.screenX(value)), 0.0001f)
            assertEquals(value, mapping.imageY(mapping.screenY(value)), 0.0001f)
        }
    }

    // ---- turning the picture must turn the frame with it ----

    private val frame = floatArrayOf(0.1f, 0.2f, 0.9f, 0.2f, 0.9f, 0.8f, 0.1f, 0.8f)

    @Test
    fun aQuarterTurnPutsEveryCornerOnTheNextSide() {
        val turned = QuadMath.rotated(frame, 1)
        // what was the top-left corner is now the top-right one, and round the frame
        assertEquals(0.2f, turned[0], 0.001f)
        assertEquals(0.1f, turned[1], 0.001f)
        assertEquals(0.8f, turned[2], 0.001f)
        assertEquals(0.1f, turned[3], 0.001f)
        assertEquals(0.8f, turned[4], 0.001f)
        assertEquals(0.9f, turned[5], 0.001f)
        assertEquals(0.2f, turned[6], 0.001f)
        assertEquals(0.9f, turned[7], 0.001f)
        // corner 0 is still the top-left-most corner, so the drag rules keep their meaning
        var best = 0
        for (i in 0 until 4) {
            if (turned[i * 2] + turned[i * 2 + 1] < turned[best * 2] + turned[best * 2 + 1]) best = i
        }
        assertEquals(0, best)
        // the shape is the same shape
        assertEquals(QuadMath.polygonArea(frame), QuadMath.polygonArea(turned), 0.001f)
        assertTrue(QuadMath.isUsable(turned))
    }

    @Test
    fun aHalfTurnOfAnEvenFrameChangesNothing() {
        val turned = QuadMath.rotated(frame, 2)
        for (i in frame.indices) assertEquals("value $i", frame[i], turned[i], 0.001f)
    }

    @Test
    fun fourQuarterTurnsLeaveASkewedFrameWhereItWas() {
        val skewed = floatArrayOf(0.12f, 0.28f, 0.82f, 0.04f, 0.97f, 0.62f, 0.12f, 0.95f)
        var turned = skewed.copyOf()
        repeat(4) { turned = QuadMath.rotated(turned, 1) }
        for (i in skewed.indices) assertEquals("value $i", skewed[i], turned[i], 0.001f)
        // and two quarter turns are the same as one half turn
        val twice = QuadMath.rotated(QuadMath.rotated(skewed, 1), 1)
        val half = QuadMath.rotated(skewed, 2)
        for (i in skewed.indices) assertEquals("value $i", half[i], twice[i], 0.001f)
    }

    @Test
    fun aTurnedFrameIsStillAUsableFrame() {
        val skewed = floatArrayOf(0.12f, 0.28f, 0.82f, 0.04f, 0.97f, 0.62f, 0.12f, 0.95f)
        for (turns in intArrayOf(-3, -1, 0, 1, 2, 3, 4, 5)) {
            val turned = QuadMath.rotated(skewed, turns)
            assertTrue("turns=$turns must stay usable", QuadMath.isUsable(turned))
            for (value in turned) assertTrue("turns=$turns stayed in the frame", value in 0f..1f)
            assertEquals("turns=$turns keeps the area", QuadMath.polygonArea(skewed), QuadMath.polygonArea(turned), 0.001f)
        }
    }
}
