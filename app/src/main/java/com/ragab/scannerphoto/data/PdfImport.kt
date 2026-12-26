package com.ragab.scannerphoto.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileOutputStream

/**
 * Turns a picked PDF into ordinary image pages, so an imported PDF goes through the same
 * crop / filter / enhance review as a photo instead of being handed off to another app.
 */
object PdfImport {

    /** Safety stop: a 300 page contract should not fill the phone's cache. */
    private const val MAX_PAGES = 40

    /** Wide enough for the smart enhancement to work on, small enough to stay fast on a mid-range phone. */
    private const val TARGET_WIDTH = 1800

    /** Renders the pages of [uri] to JPEG files in the cache and returns them in page order. */
    fun renderToImages(context: Context, uri: Uri): List<File> {
        val pages = ArrayList<File>()
        // PdfRenderer needs a seekable descriptor, and plenty of content providers are not one,
        // so copy the document into the cache first and render from that copy.
        val copy = File(context.cacheDir, "import-${System.currentTimeMillis()}.pdf")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(copy).use { output -> input.copyTo(output) }
            } ?: return pages
        } catch (t: Throwable) {
            copy.delete()
            return pages
        }

        try {
            ParcelFileDescriptor.open(copy, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count = minOf(renderer.pageCount, MAX_PAGES)
                    for (index in 0 until count) {
                        val file = renderPage(renderer, index, context.cacheDir) ?: continue
                        pages.add(file)
                    }
                }
            }
        } catch (t: Throwable) {
            // a broken or password-protected file: keep whatever pages did render
        } finally {
            copy.delete()
        }
        return pages
    }

    private fun renderPage(renderer: PdfRenderer, index: Int, dir: File): File? {
        return try {
            renderer.openPage(index).use { page ->
                val width = if (page.width >= TARGET_WIDTH) TARGET_WIDTH else page.width
                val height = maxOf(1, (page.height.toFloat() * width / page.width).toInt())
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                // PDF pages are transparent where the paper is white; paint the paper first.
                Canvas(bitmap).drawColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val file = File(dir, "import-${System.currentTimeMillis()}-$index.jpg")
                val ok = FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                bitmap.recycle()
                if (ok) file else { file.delete(); null }
            }
        } catch (t: Throwable) {
            null
        }
    }
}
