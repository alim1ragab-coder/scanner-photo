package com.ragab.scannerphoto

import com.ragab.scannerphoto.data.OutputMath
import com.ragab.scannerphoto.data.PdfPageSize
import java.util.Calendar
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The output arithmetic: PDF page sizes, the long image, and the file name pattern. */
class OutputMathTest {

    @Test
    fun a4AndLetterAreTheStandardSizes() {
        assertEquals(595 to 842, OutputMath.pdfPage(PdfPageSize.A4, 1200, 1600))
        assertEquals(612 to 792, OutputMath.pdfPage(PdfPageSize.LETTER, 1200, 1600))
    }

    @Test
    fun fitKeepsTheImageShape() {
        val (width, height) = OutputMath.pdfPage(PdfPageSize.FIT, 1000, 2000)
        assertEquals(595, width)
        assertTrue("a tall image gives a tall page", height in 1100..1200)
    }

    @Test
    fun theImageIsCentredInsideThePage() {
        val box = OutputMath.placement(595, 842, 1000, 500)
        assertTrue(box[0] > 0f && box[1] > 0f)
        assertTrue(box[2] < 595f && box[3] < 842f)
        assertEquals((box[0] + box[2]) / 2f, 595f / 2f, 0.5f)
        assertEquals((box[1] + box[3]) / 2f, 842f / 2f, 0.5f)
    }

    @Test
    fun aLongImageStacksEveryPageAndStopsAtTheCap() {
        val (width, height) = OutputMath.longImageSize(listOf(1000 to 1400, 1000 to 1400, 500 to 700))
        assertEquals(1000, width)
        assertEquals(1400 + 1400 + 1400, height)
        val capped = OutputMath.longImageSize(List(20) { 1000 to 1400 }, maxHeight = 14000)
        assertEquals(14000, capped.second)
    }

    @Test
    fun aBigPhotoIsDecodedAtAFractionOfItsSize() {
        // 12 MP for a 2000-pixel page: halve once instead of decoding 48 MB and scaling after.
        assertEquals(2, OutputMath.decodeSample(4000, 3000, 2000))
        assertEquals(4, OutputMath.decodeSample(8000, 6000, 2000))
        assertEquals(8, OutputMath.decodeSample(12000, 9000, 1100))
        assertEquals(1, OutputMath.decodeSample(0, 0, 2000))
    }

    @Test
    fun theDecodedSideNeverFallsBelowTheTarget() {
        val targets = intArrayOf(480, 1100, 2000, 2200)
        val widths = intArrayOf(600, 1000, 2000, 3000, 4000, 6000, 8000, 12000)
        val heights = intArrayOf(800, 1500, 3000, 6000, 9000)
        for (target in targets) {
            for (width in widths) {
                for (height in heights) {
                    val sample = OutputMath.decodeSample(width, height, target)
                    val longest = maxOf(width, height)
                    assertTrue(
                        "width=$width height=$height target=$target sample=$sample",
                        longest / sample >= target || longest < target
                    )
                    assertTrue("sample must stay a power of two", Integer.bitCount(sample) == 1)
                }
            }
        }
    }

    @Test
    fun aLongImageNeverCostsMoreThanItsPixelBudget() {
        // 12 million pixels is 48 MB at 4 bytes each, whatever the page count does to the shape.
        val budget = 12_000_000

        val one = OutputMath.longLayout(IntArray(1) { 2000 }, IntArray(1) { 1500 })!!
        assertEquals(1400, one.width)
        assertEquals(1050, one.height)
        assertTrue(one.width * one.height <= budget)

        val ten = OutputMath.longLayout(IntArray(10) { 2000 }, IntArray(10) { 1500 })!!
        assertTrue("width must stay under the ceiling, was ${ten.width}", ten.width <= 1400)
        assertTrue(
            "ten pages came out ${ten.width}x${ten.height} = ${ten.width * ten.height} px",
            ten.width * ten.height <= budget
        )

        val twenty = OutputMath.longLayout(IntArray(20) { 2000 }, IntArray(20) { 1500 })!!
        assertTrue("width must stay under the ceiling, was ${twenty.width}", twenty.width <= 1400)
        assertTrue(
            "twenty pages came out ${twenty.width}x${twenty.height} = ${twenty.width * twenty.height} px",
            twenty.width * twenty.height <= budget
        )

        val forty = OutputMath.longLayout(IntArray(40) { 2000 }, IntArray(40) { 1500 })!!
        assertTrue("width must stay under the ceiling, was ${forty.width}", forty.width <= 1400)
        assertTrue(forty.width * forty.height <= budget)

        // More pages means a smaller width, never a taller strip than the budget allows.
        assertTrue("twenty pages must be narrower than ten", twenty.width < ten.width)
        assertTrue("forty pages must be narrower than twenty", forty.width < twenty.width)

        assertNull(OutputMath.longLayout(IntArray(0), IntArray(0)))
    }

    @Test
    fun theDefaultNameFollowsThePattern() {
        // same clock as OutputMath uses, so the assertion is about the pattern, not the zone
        val calendar = Calendar.getInstance(Locale.US)
        calendar.set(2026, Calendar.DECEMBER, 26, 14, 32, 0)
        val name = OutputMath.defaultName(calendar.time)
        assertTrue("expected Scan_2026-12-26_1432 but was $name", name.matches(Regex("Scan_\\d{4}-\\d{2}-\\d{2}_\\d{4}")))
        assertEquals("Scan_2026-12-26_1432", name)
    }
}
