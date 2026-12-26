package com.ragab.scannerphoto

import com.ragab.scannerphoto.ui.EdgeDetector
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    /**
     * Reads a raw dump written by tools/make_test_fixtures.py: width and height as
     * little-endian ints, then the ARGB pixels. Android unit tests have no AWT or ImageIO,
     * so the PNGs are the readable source and the dumps are what the test actually reads.
     */
    private fun load(name: String): Picture {
        val stream = javaClass.classLoader!!.getResourceAsStream(name)
            ?: error("missing test fixture $name - run tools/make_test_fixtures.py")
        val bytes = stream.use { it.readBytes() }
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val width = buffer.int
        val height = buffer.int
        val pixels = IntArray(width * height)
        for (i in pixels.indices) pixels[i] = buffer.int
        return Picture(width, height, pixels)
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
        val picture = load("page_dark_desk.bin")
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
        val picture = load("card_fabric.bin")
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
        val picture = load("page_aramex.bin")
        val quad = EdgeDetector.detect(picture.argb, picture.width, picture.height)
        assertNotNull("the page must be found", quad)
        assertTrue("the page fills most of the frame", EdgeDetector.polygonArea(quad!!) >= 0.35f)
        assertTrue("the quad must be convex", EdgeDetector.isConvex(quad))
        assertTrue("the quad must not be skewed", EdgeDetector.anglesSane(quad))
    }

    @Test
    fun aBookCoverOnADeskIsDeclinedRatherThanGuessedWrong() {
        // Ali's book: a printed cover with its own decorative border on a textured desk. The
        // detector must not hand back a confident skewed quad - it declines and leaves the
        // full frame, which he can drag himself.
        val picture = load("book_cover.bin")
        val quad = EdgeDetector.detect(picture.argb, picture.width, picture.height)
        assertNull("the book cover must be declined, not cropped wrongly", quad)
    }

    @Test
    fun aBlankWallIsDeclinedRatherThanGuessed() {
        val picture = load("blank_wall.bin")
        assertNull(
            "with nothing in the frame the detector must decline, so the quad stays full frame",
            EdgeDetector.detect(picture.argb, picture.width, picture.height)
        )
    }

    @Test
    fun aCardAndAPageAreToldApartByWhichShapeTheyAreCloserTo() {
        // 0.80 wide by 0.505 tall of a square frame: 85.6 : 54 (800 / 505 = 1.584)
        val card = floatArrayOf(0.10f, 0.2475f, 0.90f, 0.2475f, 0.90f, 0.7525f, 0.10f, 0.7525f)
        assertTrue("a flat card must pass the card check", EdgeDetector.aspectMatches(card, 1000, 1000, 1.585f))
        assertTrue(
            "a card must read as a card, not a page",
            EdgeDetector.closerTo(card, 1000, 1000, 1.585f, 1.414f)
        )

        // 0.80 wide by 0.566 tall: A4 / Letter proportions
        val page = floatArrayOf(0.10f, 0.20f, 0.90f, 0.20f, 0.90f, 0.766f, 0.10f, 0.766f)
        assertTrue("a flat page must pass the page check", EdgeDetector.aspectMatches(page, 1000, 1000, 1.414f))
        assertTrue(
            "a page must read as a page, not a card",
            EdgeDetector.closerTo(page, 1000, 1000, 1.414f, 1.585f)
        )

        // photographed at an angle, the same card reads as 1.75 wide: still a card
        val skewedCard = floatArrayOf(0.10f, 0.30f, 0.90f, 0.30f, 0.90f, 0.757f, 0.10f, 0.757f)
        assertTrue(
            "a card at an angle is still a card",
            EdgeDetector.aspectMatches(skewedCard, 1000, 1000, 1.585f)
        )
        assertTrue(
            "a card at an angle still reads closer to a card",
            EdgeDetector.closerTo(skewedCard, 1000, 1000, 1.585f, 1.414f)
        )
    }
}
