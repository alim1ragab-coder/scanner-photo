package com.ragab.scannerphoto.data

/**
 * The order of the pages in a document, kept pure so a JVM test can check a move without a phone.
 * The list order is the export order: the strip in the review screen shows it, the PDF gets it.
 */
object PageOrder {

    /**
     * The new order after moving the page at [from] to [to], given as the old positions in their
     * new sequence. A move that would leave the document, or a drop back on the same slot, comes
     * back as the order it already had.
     */
    fun moved(count: Int, from: Int, to: Int): List<Int> {
        val unchanged = (0 until count.coerceAtLeast(0)).toList()
        if (from !in 0 until count || to !in 0 until count || from == to) return unchanged
        val order = unchanged.toMutableList()
        order.add(to, order.removeAt(from))
        return order
    }
}
