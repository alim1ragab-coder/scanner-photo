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
}
