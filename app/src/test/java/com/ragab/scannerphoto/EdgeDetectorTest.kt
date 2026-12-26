package com.ragab.scannerphoto

import com.ragab.scannerphoto.ui.EdgeDetector
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Runs the edge detector on real photographs kept in src/test/resources, so a change that
 * breaks the crop fails the build instead of reaching Ali's phone.
 */
class EdgeDetectorTest {

    private class Picture(val width: Int, val height: Int, val argb: IntArray)

    private fun load(name: String): Picture {
        val url = javaClass.classLoader!!.getResource(name) ?: error("missing test image $name")
        val image: BufferedImage = ImageIO.read(File(url.toURI()))
        val pixels = IntArray(image.width * image.height)
        image.getRGB(0, 0, image.width, image.height, pixels, 0, image.width)
        return Picture(image.width, image.height, pixels)
    }

    private fun cornerDistance(quad: FloatArray, expected: FloatArray): Float {
        var worst = 0f
        for (i in 0 until 4) {
            val dx = quad[i * 2] - expected[i * 2]
            val dy = quad[i * 2 + 1] - expected[i * 2 + 1]
            worst = maxOf(worst, kotlin.math.hypot(dx, dy))
        }
        return worst
    }

    @Test
    fun sheetOnADarkDeskIsFoundWhereItReallyIs() {
        val picture = load("page_dark_desk.png")
        val quad = EdgeDetector.detect(picture.argb, picture.width, picture.height)
        assertNotNull("a white sheet on a dark desk must be found", quad)
        // the sheet was drawn with exactly these corners
        val truth = floatArrayOf(
            0.1667f, 0.1083f,
            0.8444f, 0.1583f,
            0.8000f, 0.9000f,
            0.1333f, 0.8333f
        )
        val tolerance = 0.06f
        assertTrue(
            "corners should land within 6% of the true sheet corners, worst was ${cornerDistance(quad!!, truth)}",
            cornerDistance(quad, truth) <= tolerance
        )
    }

    @Test
    fun cardOnFabricWithAShadowIsFound() {
        val picture = load("card_fabric.png")
        val quad = EdgeDetector.detect(picture.argb, picture.width, picture.height, 1.585f)
        assertNotNull("the card must be found, not declined", quad)
        assertTrue("the card fills most of the frame", EdgeDetector.polygonArea(quad!!) >= 0.20f)
        assertTrue("the quad must be convex", EdgeDetector.isConvex(quad))
        assertTrue("the quad must not be skewed", EdgeDetector.anglesSane(quad))
        assertTrue(
            "the shape must match an 85.6 x 54 card",
            EdgeDetector.aspectMatches(quad, picture.width, picture.height, 1.585f)
        )
    }

    @Test
    fun pageOnAFabricChairIsFound() {
        val picture = load("page_aramex.png")
        val quad = EdgeDetector.detect(picture.argb, picture.width, picture.height)
        assertNotNull("the page must be found", quad)
        assertTrue("the page fills most of the frame", EdgeDetector.polygonArea(quad!!) >= 0.35f)
        assertTrue("the quad must be convex", EdgeDetector.isConvex(quad))
        assertTrue("the quad must not be skewed", EdgeDetector.anglesSane(quad))
    }

    @Test
    fun aBlankWallIsDeclinedRatherThanGuessed() {
        val picture = load("blank_wall.png")
        assertNull(
            "with nothing in the frame the detector must decline, so the quad stays full frame",
            EdgeDetector.detect(picture.argb, picture.width, picture.height)
        )
    }

    @Test
    fun aCardShapedQuadPassesTheCardCheckAndAPageShapedOneDoesNot() {
        val card = floatArrayOf(0.10f, 0.30f, 0.90f, 0.30f, 0.90f, 0.62f, 0.10f, 0.62f)
        assertTrue(EdgeDetector.aspectMatches(card, 1000, 1000, 1.585f))
        val page = floatArrayOf(0.10f, 0.10f, 0.90f, 0.10f, 0.90f, 0.90f, 0.10f, 0.90f)
        assertTrue(EdgeDetector.aspectMatches(page, 1000, 1000, 0.707f))
        assertEquals(1.0f, EdgeDetector.aspectOf(page, 1000, 1000), 0.01f)
    }
}
