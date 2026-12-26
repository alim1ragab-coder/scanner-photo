package com.ragab.scannerphoto.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.File
import java.io.FileOutputStream

/**
 * Hands a finished document to Android's own print framework, so printing goes through the
 * system print dialog to a printer, a PDF file or a print service - the app never talks to a
 * printer itself and needs no permission for it.
 */
object Printing {

    /**
     * Prints [pdf] exactly as it was built: the framework reads the page sizes out of the file, so
     * a page built as A4 prints as A4, and a page built as one tall sheet prints as one tall sheet.
     */
    fun printPdf(context: Context, pdf: File, jobName: String): Boolean {
        if (!pdf.exists() || pdf.length() <= 0L) return false
        val manager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        return try {
            val attributes = PrintAttributes.Builder()
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
            manager.print(jobName, FilePrintAdapter(pdf), attributes)
            true
        } catch (t: Throwable) {
            false
        }
    }

    /**
     * Writes [image] as a single-page PDF at its own shape, for printing a long picture as one
     * sheet instead of a stack of pages.
     */
    fun pdfForImage(image: Bitmap, outFile: File): Boolean = try {
        val (width, height) = OutputMath.imagePage(image.width, image.height)
        val doc = PdfDocument()
        try {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(width, height, 1).create())
            page.canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            page.canvas.drawBitmap(image, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), paint)
            doc.finishPage(page)
            outFile.outputStream().use { doc.writeTo(it) }
        } finally {
            try {
                doc.close()
            } catch (t: Throwable) {
                // ignore
            }
        }
        outFile.exists() && outFile.length() > 0L
    } catch (t: Throwable) {
        false
    }

    /** Copies the file into whatever the print framework asks for. */
    private class FilePrintAdapter(private val file: File) : PrintDocumentAdapter() {

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder(file.name)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(pageCount(file))
                .build()
            callback.onLayoutFinished(info, newAttributes != oldAttributes)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            try {
                FileOutputStream(destination.fileDescriptor).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (t: Throwable) {
                callback.onWriteFailed(t.message)
            }
        }

        /** How many pages the file really has, so the print preview can show them. */
        private fun pageCount(file: File): Int = try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { it.pageCount }
            }
        } catch (t: Throwable) {
            PrintDocumentInfo.PAGE_COUNT_UNKNOWN
        }
    }
}
