package com.ragab.scannerphoto

import com.ragab.scannerphoto.ui.EdgeDetector
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Test

/**
 * Not an assertion: it prints what the shipping detector computes for every fixture, one line
 * each, so the CI log can be compared with the calibration table. Cheap to keep, and the next
 * time a fixture moves this says why.
 */
class EdgeDetectorDiagnosticsTest {

    private class Picture(val width: Int, val height: Int, val argb: IntArray)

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

    private val fixtures = listOf(
        Triple("card_fabric.bin", "card_fabric", 1.585f),
        Triple("page_aramex.bin", "page_aramex", 0f),
        Triple("page_dark_desk.bin", "page_dark_desk", 0f),
        Triple("book_cover.bin", "book_cover", 0f),
        Triple("blank_wall.bin", "blank_wall", 0f)
    )

    @Test
    fun printEveryGateForEveryFixture() {
        println("=== EdgeDetector gate table ===")
        for ((file, label, aspect) in fixtures) {
            val picture = load(file)
            val analysis = EdgeDetector.analyse(picture.argb, picture.width, picture.height, aspect)
            println(analysis.line(label))
        }
        println("=== end of table ===")
    }
}
