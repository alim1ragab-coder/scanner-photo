package com.ragab.scannerphoto

import com.ragab.scannerphoto.data.PageOrder
import org.junit.Assert.assertEquals
import org.junit.Test

/** Moving a page in the strip: the order it leaves behind is the order the PDF gets. */
class PageOrderTest {

    @Test
    fun aPageCanMoveForward() {
        assertEquals(listOf(1, 2, 0, 3), PageOrder.moved(4, 0, 2))
    }

    @Test
    fun aPageCanMoveBack() {
        assertEquals(listOf(0, 3, 1, 2), PageOrder.moved(4, 3, 1))
    }

    @Test
    fun theLastPageCanBecomeTheFirst() {
        assertEquals(listOf(3, 0, 1, 2), PageOrder.moved(4, 3, 0))
    }

    @Test
    fun droppingAPageBackOnItsOwnSlotChangesNothing() {
        assertEquals(listOf(0, 1, 2), PageOrder.moved(3, 1, 1))
    }

    @Test
    fun aMoveOutsideTheDocumentChangesNothing() {
        assertEquals(listOf(0, 1, 2), PageOrder.moved(3, -1, 5))
        assertEquals(listOf(0, 1, 2), PageOrder.moved(3, 0, 3))
        assertEquals(emptyList<Int>(), PageOrder.moved(0, 0, 0))
    }

    @Test
    fun everyPageAppearsExactlyOnce() {
        for (from in 0 until 5) {
            for (to in 0 until 5) {
                val order = PageOrder.moved(5, from, to)
                assertEquals("from=$from to=$to", listOf(0, 1, 2, 3, 4), order.sorted())
                assertEquals("the moved page lands on its slot", to, order.indexOf(from))
            }
        }
    }
}
