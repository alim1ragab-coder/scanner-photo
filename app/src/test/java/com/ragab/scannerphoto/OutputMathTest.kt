package com.ragab.scannerphoto

import com.ragab.scannerphoto.data.OutputMath
import com.ragab.scannerphoto.data.PdfPageSize
import java.util.Calendar
import java.util.Locale
import org.junit.Assert.assertEquals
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
    fun theDefaultNameFollowsThePattern() {
        // same clock as OutputMath uses, so the assertion is about the pattern, not the zone
        val calendar = Calendar.getInstance(Locale.US)
        calendar.set(2026, Calendar.DECEMBER, 26, 14, 32, 0)
        val name = OutputMath.defaultName(calendar.time)
        assertTrue("expected Scan_2026-12-26_1432 but was $name", name.matches(Regex("Scan_\\d{4}-\\d{2}-\\d{2}_\\d{4}")))
        assertEquals("Scan_2026-12-26_1432", name)
    }
}
