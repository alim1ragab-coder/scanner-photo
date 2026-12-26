package com.ragab.scannerphoto

import com.ragab.scannerphoto.ui.WarpMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * The crop has to behave like a scanner: the four corners a person framed become the four
 * corners of a straight page, and the page keeps the shape of the paper rather than the shape
 * the camera angle gave it. These run on the JVM because the transform is pure maths - the only
 * part a phone is needed for is the pixels themselves.
 */
class WarpMathTest {

    // A page photographed at an angle, in a 2000x1500 picture: the far edge is shorter and the
    // whole thing leans to the left, which is exactly the case that used to come out tilted.
    private val width = 2000
    private val height = 1500
    private val slanted = floatArrayOf(
        200f / width, 100f / height,
        800f / width, 100f / height,
        400f / width, 700f / height,
        100f / width, 700f / height
    )

    @Test
    fun everyCornerLandsExactlyWhereItWasFramed() {
        val t = WarpMath.transform(slanted, width, height)
        val corners = listOf(0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f)
        for (i in 0 until 4) {
            val (u, v) = corners[i]
            val wantX = slanted[i * 2] * width
            val wantY = slanted[i * 2 + 1] * height
            assertEquals("corner $i x", wantX, WarpMath.sourceX(t, u, v), 0.01f)
            assertEquals("corner $i y", wantY, WarpMath.sourceY(t, u, v), 0.01f)
        }
    }

    @Test
    fun thePageIsStraightAndNotTheBoundingBox() {
        val t = WarpMath.transform(slanted, width, height)
        // the middle of the page's top edge is the middle of the framed top edge, on the edge
        assertEquals(500f, WarpMath.sourceX(t, 0.5f, 0f), 0.01f)
        assertEquals(100f, WarpMath.sourceY(t, 0.5f, 0f), 0.01f)
        // the middle of the page's bottom edge is the middle of the framed bottom edge
        assertEquals(250f, WarpMath.sourceX(t, 0.5f, 1f), 0.01f)
        assertEquals(700f, WarpMath.sourceY(t, 0.5f, 1f), 0.01f)
        // and the top-left of the page is the framed corner, not the corner of its bounding box
        assertNotEquals(100f, WarpMath.sourceX(t, 0f, 0f), 1f)
        assertEquals(200f, WarpMath.sourceX(t, 0f, 0f), 0.01f)
        // the edges between the corners stay straight: the middle of the page's left edge sits
        // on the line from the framed top-left corner to the framed bottom-left corner
        val midLeftX = WarpMath.sourceX(t, 0f, 0.5f)
        val midLeftY = WarpMath.sourceY(t, 0f, 0.5f)
        val cross = (100f - 200f) * (midLeftY - 100f) - (700f - 100f) * (midLeftX - 200f)
        assertEquals("the left edge stays a straight line", 0f, cross, 0.5f)
        // and it is not the halfway point in pixels: under perspective one half of an edge is
        // shorter than the other, which is exactly what makes the page come out square
        assertTrue("the middle is not the Euclidean midpoint", abs(midLeftY - 400f) > 1f)
    }

    @Test
    fun theOutputTakesItsShapeFromTheAverageOfOppositeEdges() {
        val size = WarpMath.outputSize(slanted, width, height)
        val top = 600f
        val bottom = hypot(400f - 100f, 0f)
        val left = hypot(200f - 100f, 100f - 700f)
        val right = hypot(800f - 400f, 100f - 700f)
        assertEquals(((top + bottom) / 2f).roundToInt(), size[0])
        assertEquals(((left + right) / 2f).roundToInt(), size[1])
        // the far edge is shorter than the near one, and the page is neither of them
        assertTrue("average sits between the two edges", size[0] > bottom && size[0] < top)
    }

    @Test
    fun aPageFramedStraightKeepsItsOwnShape() {
        // a 400x600 page, upright, in a 1000x1000 picture
        val quad = floatArrayOf(0.3f, 0.2f, 0.7f, 0.2f, 0.7f, 0.8f, 0.3f, 0.8f)
        val size = WarpMath.outputSize(quad, 1000, 1000)
        assertEquals(400, size[0])
        assertEquals(600, size[1])
    }

    @Test
    fun aQuadWithNoPerspectiveIsAPlainAffineMap() {
        // a parallelogram: g and h must vanish, and the corners must still land exactly
        val quad = floatArrayOf(0.2f, 0.1f, 0.7f, 0.15f, 0.6f, 0.85f, 0.1f, 0.8f)
        val t = WarpMath.transform(quad, 1000, 1200)
        assertEquals(0f, t[6], 0.0001f)
        assertEquals(0f, t[7], 0.0001f)
        assertEquals(0.2f * 1000, WarpMath.sourceX(t, 0f, 0f), 0.01f)
        assertEquals(0.85f * 1200, WarpMath.sourceY(t, 1f, 1f), 0.01f)
    }

    @Test
    fun aFullFramePortraitPageFromATwelveMegapixelShot() {
        // what the app actually decodes: 4000x3000 at half size, portrait, page filling the frame
        val w = 1500
        val h = 2000
        val quad = floatArrayOf(0.05f, 0.02f, 0.95f, 0.02f, 0.95f, 0.98f, 0.05f, 0.98f)
        val size = WarpMath.outputSize(quad, w, h)
        assertEquals(1350, size[0])
        assertEquals(1920, size[1])
        // and that is an A4 page to within a percent, which is the whole point of the average
        val ratio = size[0].toFloat() / size[1].toFloat()
        assertEquals(595f / 842f, ratio, 0.01f)
    }
}
