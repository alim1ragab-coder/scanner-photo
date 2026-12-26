package com.ragab.scannerphoto.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

/** Saving, sharing and opening the PDFs. No storage permission is ever requested. */
object Exporter {

    /**
     * The app's own folder, so nothing is ever loose among other downloads.
     * PDFs land in Download/Scan Photo Lite, pictures in Pictures/Scan Photo Lite
     * (that is the one the gallery indexes). Both are visible in any file manager.
     */
    const val FOLDER = "Scan Photo Lite"

    fun exportToDownloads(context: Context, source: File, displayName: String): Boolean =
        exportFile(context, source, displayName, "application/pdf", pictures = false) != null

    fun exportImage(context: Context, source: File, displayName: String): String? =
        exportFile(context, source, displayName, "image/jpeg", pictures = true)

    /** Copies [source] into the app's folder and returns the folder shown to the user, or null. */
    fun exportFile(
        context: Context,
        source: File,
        displayName: String,
        mime: String,
        pictures: Boolean
    ): String? {
        if (!source.exists()) return null
        val safeName = sanitizeWith(displayName, if (mime == "application/pdf") ".pdf" else ".jpg")
        val root = if (pictures) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOWNLOADS
        val relative = "$root/$FOLDER"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = if (pictures) {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(collection, values) ?: return null
                val wrote = resolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { it.copyTo(out) }
                    true
                } ?: false
                if (!wrote) {
                    resolver.delete(uri, null, null)
                    return null
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                relative
            } else {
                val base = if (pictures) {
                    context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                } else {
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                } ?: context.filesDir
                val dir = File(base, FOLDER)
                if (!dir.exists()) dir.mkdirs()
                source.copyTo(File(dir, safeName), overwrite = true)
                relative
            }
        } catch (t: Throwable) {
            null
        }
    }

    fun sharePdf(context: Context, file: File, displayName: String) {
        if (!file.exists()) return
        val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, displayName)
            putExtra(Intent.EXTRA_TITLE, displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "مشاركة المستند").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(chooser)
        } catch (t: Throwable) {
            // nothing to share with
        }
    }

    /** Shares the pages as pictures instead of a PDF. */
    fun shareImages(context: Context, files: List<File>, title: String) {
        if (files.isEmpty()) return
        val uris = ArrayList<Uri>()
        files.forEach { file ->
            if (file.exists()) {
                try {
                    uris.add(FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file))
                } catch (t: Throwable) {
                    // skip this one
                }
            }
        }
        if (uris.isEmpty()) return
        val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/jpeg"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "مشاركة الصور").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(chooser)
        } catch (t: Throwable) {
            // nothing to share with
        }
    }

    fun openPdf(context: Context, file: File): Boolean {
        if (!file.exists()) return false
        val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(view)
            true
        } catch (t: Throwable) {
            false
        }
    }

    /** A file name that is safe on every phone, always ending in .pdf. */
    fun sanitize(name: String): String = sanitizeWith(name, ".pdf")

    /** A file name that is safe on every phone, with the extension this output needs. */
    fun sanitizeWith(name: String, extension: String): String {
        val trimmed = name.trim().ifEmpty { "مستند" }
        val cleaned = trimmed.replace(Regex("[\\\\/:*?\"<>|\\n\\r\\t]"), "-").trim()
        var base = cleaned.ifEmpty { "مستند" }
        for (ext in listOf(".pdf", ".jpg", ".jpeg", ".png")) {
            if (base.endsWith(ext, ignoreCase = true)) base = base.dropLast(ext.length)
        }
        return base + extension
    }

    fun stripPdf(name: String): String =
        if (name.endsWith(".pdf", ignoreCase = true)) name.dropLast(4) else name
}
