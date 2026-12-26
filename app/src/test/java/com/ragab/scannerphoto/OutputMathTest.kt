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
    fun aPicturePrintedAloneKeepsItsShapeOnThePage() {
        // a long image: A4 wide, as tall as its own proportions make it
        assertEquals(595 to 6800, OutputMath.imagePage(1400, 16000))
        // a square picture gets a square page
        assertEquals(595 to 595, OutputMath.imagePage(1000, 1000))
        // a page-shaped picture lands back on A4
        assertEquals(595 to 842, OutputMath.imagePage(1200, 1698))
        // nonsense falls back to A4 rather than a zero-height page
        assertEquals(595 to 842, OutputMath.imagePage(0, 0))
    }

    @Test
    fun bothSidesOfACardComeOutAtTheSizeOfTheCard() {
        val slots = OutputMath.cardSlots(2)
        assertEquals(2, slots.size)
        val front = slots[0]
        val back = slots[1]
        // a bank card is 85.60 x 53.98 mm, which is 242.6 x 153.1 points
        assertEquals(OutputMath.CARD_W, front[2] - front[0], 0.01f)
        assertEquals(OutputMath.CARD_H, front[3] - front[1], 0.01f)
        assertEquals(OutputMath.CARD_W, back[2] - back[0], 0.01f)
        // side by side, front on the left, the same height, never overlapping
        assertTrue("front must be left of the back", front[0] < back[0])
        assertEquals(front[1], back[1], 0.01f)
        assertTrue("the two cards must not overlap", front[2] <= back[0])
        // centred on the page, and inside it
        assertEquals(OutputMath.A4_W / 2f, (front[0] + back[2]) / 2f, 0.01f)
        assertTrue(front[0] > 0f && back[2] < OutputMath.A4_W)
        assertTrue(front[1] > 0f && front[3] < OutputMath.A4_H)
        // the card is not stretched to fill the page: it keeps its real height
        assertTrue("a card is far shorter than A4", front[3] - front[1] < OutputMath.A4_H / 3f)
    }

    @Test
    fun oneSideIsCentredAlone() {
        val slots = OutputMath.cardSlots(1)
        assertEquals(1, slots.size)
        assertEquals(OutputMath.A4_W / 2f, (slots[0][0] + slots[0][2]) / 2f, 0.01f)
        assertEquals(OutputMath.A4_H / 2f, (slots[0][1] + slots[0][3]) / 2f, 0.01f)
        assertEquals(emptyList<FloatArray>(), OutputMath.cardSlots(0))
    }

    @Test
    fun anImageKeepsItsShapeInsideItsCardSlot() {
        val slot = OutputMath.cardSlots(1)[0]
        // a photo in the card's own proportion fills the slot exactly
        val exact = OutputMath.fitInside(slot, 2426, 1531)
        assertEquals(slot[0], exact[0], 0.01f)
        assertEquals(slot[1], exact[1], 0.01f)
        assertEquals(slot[2], exact[2], 0.01f)
        assertEquals(slot[3], exact[3], 0.01f)
        // a square photo is centred and narrower than the card, never stretched
        val square = OutputMath.fitInside(slot, 1000, 1000)
        assertEquals(OutputMath.CARD_H, square[3] - square[1], 0.01f)
        assertEquals(OutputMath.CARD_H, square[2] - square[0], 0.01f)
        assertEquals((slot[0] + slot[2]) / 2f, (square[0] + square[2]) / 2f, 0.01f)
        assertEquals((slot[1] + slot[3]) / 2f, (square[1] + square[3]) / 2f, 0.01f)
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

    // ---- the two sides of a card, on one page ----

    @Test
    fun theSidesOfACardStackFlushAtTheSameWidth() {
        // a portrait side and a landscape side, the way two captures really come out
        val slots = OutputMath.cardStack(intArrayOf(1200, 1600), intArrayOf(900, 800))
        assertEquals(2, slots.size)
        assertEquals(
            "both sides the same width",
            slots[0][2] - slots[0][0],
            slots[1][2] - slots[1][0],
            0.01f
        )
        assertEquals("no gap between them", slots[0][3], slots[1][1], 0.01f)
        assertEquals(
            "the first side keeps its own shape",
            900f / 1200f,
            (slots[0][3] - slots[0][1]) / (slots[0][2] - slots[0][0]),
            0.001f
        )
        assertEquals(
            "the second side keeps its own shape",
            800f / 1600f,
            (slots[1][3] - slots[1][1]) / (slots[1][2] - slots[1][0]),
            0.001f
        )
    }

    @Test
    fun aTallCardPairStillFitsOnThePage() {
        val slots = OutputMath.cardStack(intArrayOf(600, 600), intArrayOf(1400, 1400))
        assertEquals(2, slots.size)
        assertTrue("the stack starts on the page", slots[0][1] >= -0.01f)
        assertTrue("the stack ends on the page", slots[1][3] <= OutputMath.A4_H + 0.01f)
        assertEquals("still flush when scaled", slots[0][3], slots[1][1], 0.01f)
        assertEquals(
            "still one width",
            slots[0][2] - slots[0][0],
            slots[1][2] - slots[1][0],
            0.01f
        )
    }

    @Test
    fun aCardPageIsExactlyThePairWithNoMargin() {
        val widths = intArrayOf(1200, 1600)
        val heights = intArrayOf(900, 800)
        val page = OutputMath.cardPage(widths, heights)
        val slots = OutputMath.cardStack(
            widths,
            heights,
            page.first,
            page.second,
            margin = OutputMath.cardBorder()
        )
        assertEquals(2, slots.size)
        assertEquals("no border", 0f, OutputMath.cardBorder(), 0.001f)
        // the pair starts at the corner of the page and ends at the far corner
        assertEquals("starts at the left edge", 0f, slots[0][0], 1f)
        assertEquals("starts at the top edge", 0f, slots[0][1], 1f)
        assertEquals("fills the page width", page.first.toFloat(), slots[0][2], 1f)
        assertEquals("ends at the bottom edge", page.second.toFloat(), slots[1][3], 1f)
        // and the two sides are still flush against each other
        assertEquals("flush between the sides", slots[0][3], slots[1][1], 0.01f)
        // the page is exactly one card wide and the two cards tall, nothing else
        assertEquals("one card wide", 243, page.first)
        assertEquals("two cards tall", 303, page.second)
    }

    @Test
    fun aTwoSidedCardPageHasASlotForEachSide() {
        // regression: a card page is built from both sides, never silently from one
        val widths = intArrayOf(1200, 1600)
        val heights = intArrayOf(900, 800)
        val page = OutputMath.cardPage(widths, heights)
        val slots = OutputMath.cardStack(
            widths,
            heights,
            page.first,
            page.second,
            margin = OutputMath.cardBorder()
        )
        assertEquals("one slot per side", widths.size, slots.size)
        for (slot in slots) {
            assertTrue("slot stays inside the page", slot[0] >= 0f && slot[1] >= 0f)
            assertTrue("slot stays inside the page", slot[2] <= page.first && slot[3] <= page.second)
        }
    }
}
