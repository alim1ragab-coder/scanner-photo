package com.ragab.scannerphoto

import com.ragab.scannerphoto.ui.CropMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screen and the photo must agree. These are the cases that bit him on a phone: a canvas
 * that changed height after the page strip appeared, a second page with another shape, and a
 * quad pulled far out of square. In every one, the point a handle is drawn at has to be the
 * point the finger grabs, at any zoom and after any pan.
 */
class CropMappingTest {

    private val quad = floatArrayOf(0.1f, 0.2f, 0.9f, 0.2f, 0.9f, 0.8f, 0.1f, 0.8f)
    private val skewed = floatArrayOf(0.05f, 0.28f, 0.82f, 0.04f, 0.97f, 0.62f, 0.12f, 0.95f)

    private fun handle(m: CropMapping, q: FloatArray, i: Int): Pair<Float, Float> =
        CropMapping.handleX(m, q, i) to CropMapping.handleY(m, q, i)

    @Test
    fun thePictureSitsExactlyWhereTheMappingSaysItDoes() {
        val m = CropMapping(boxWidth = 1000f, boxHeight = 800f, bitmapWidth = 1200, bitmapHeight = 900)
        assertEquals(m.left, m.screenX(0f), 0.001f)
        assertEquals(m.top, m.screenY(0f), 0.001f)
        assertEquals(m.left + m.fitWidth, m.screenX(1f), 0.001f)
        assertEquals(m.top + m.fitHeight, m.screenY(1f), 0.001f)
    }

    @Test
    fun aShorterCanvasMovesTheHandlesWithThePicture() {
        // The page strip took height from the canvas: same photo, same box width, less height.
        val before = CropMapping(boxWidth = 1000f, boxHeight = 900f, bitmapWidth = 1200, bitmapHeight = 900)
        val after = CropMapping(boxWidth = 1000f, boxHeight = 700f, bitmapWidth = 1200, bitmapHeight = 900)
        assertTrue(after.fitHeight < before.fitHeight)
        assertTrue(after.top > before.top)
        for (i in 0 until 8) {
            val (bx, by) = handle(before, quad, i)
            val (ax, ay) = handle(after, quad, i)
            assertEquals("handle $i must not move across the width", bx, ax, 0.001f)
            assertTrue("handle $i must follow the new height", ay != by)
            // and the finger at the new place still grabs it, not the old place
            assertEquals("handle $i after the resize", i, CropMapping.nearestHandle(after, quad, ax, ay, 30f))
        }
    }

    @Test
    fun theSecondPageIsHitCorrectlyEvenWithAnotherShape() {
        // a portrait page after a landscape one in the same canvas: what a reorder leaves behind
        val landscape = CropMapping(boxWidth = 1000f, boxHeight = 800f, bitmapWidth = 1100, bitmapHeight = 700)
        val portrait = CropMapping(boxWidth = 1000f, boxHeight = 800f, bitmapWidth = 700, bitmapHeight = 1100)
        assertTrue(portrait.fitWidth < landscape.fitWidth)
        for (m in listOf(landscape, portrait)) {
            for (i in 0 until 8) {
                val (x, y) = handle(m, quad, i)
                assertEquals("handle $i", i, CropMapping.nearestHandle(m, quad, x, y, 30f))
            }
        }
    }

    @Test
    fun everyHandleIsFoundAtOneXTwoXAndAfterAPan() {
        val cases = listOf(
            CropMapping(1000f, 800f, 1200, 900),
            CropMapping(1000f, 800f, 1200, 900, zoom = 2f),
            CropMapping(1000f, 800f, 1200, 900, zoom = 2.5f, panX = 120f, panY = -90f),
            CropMapping(1000f, 800f, 1200, 900, zoom = 1.4f, panX = -60f, panY = 40f)
        )
        for (m in cases) {
            for (i in 0 until 8) {
                val (x, y) = handle(m, quad, i)
                assertEquals(
                    "zoom=${m.zoom} pan=${m.panX},${m.panY} handle $i",
                    i,
                    CropMapping.nearestHandle(m, quad, x, y, 30f)
                )
            }
            assertEquals(-1, CropMapping.nearestHandle(m, quad, 2f, 2f, 1f))
        }
    }

    @Test
    fun aSkewedQuadIsStillGrabbedWhereItIsDrawn() {
        val m = CropMapping(boxWidth = 900f, boxHeight = 1300f, bitmapWidth = 900, bitmapHeight = 1600)
        for (i in 0 until 8) {
            val (x, y) = handle(m, skewed, i)
            assertEquals("skewed handle $i", i, CropMapping.nearestHandle(m, skewed, x, y, 30f))
        }
    }

    @Test
    fun theNearestHandleWinsWhenTwoAreClose() {
        val m = CropMapping(1000f, 800f, 1200, 900)
        val (x, y) = handle(m, quad, 0)
        assertEquals(0, CropMapping.nearestHandle(m, quad, x + 4f, y + 4f, 30f))
        // the same point with a radius smaller than the distance to anything finds nothing
        assertEquals(-1, CropMapping.nearestHandle(m, quad, x + 40f, y + 40f, 10f))
    }

    @Test
    fun aScreenPointMapsBackToTheImagePointItWasDrawnFrom() {
        val m = CropMapping(1000f, 800f, 1200, 900, zoom = 1.7f, panX = 33f, panY = -12f)
        for (u in listOf(0f, 0.13f, 0.5f, 0.87f, 1f)) {
            for (v in listOf(0f, 0.25f, 0.75f, 1f)) {
                assertEquals("u=$u", u, m.imageX(m.screenX(u)), 0.0001f)
                assertEquals("v=$v", v, m.imageY(m.screenY(v)), 0.0001f)
            }
        }
    }
}
