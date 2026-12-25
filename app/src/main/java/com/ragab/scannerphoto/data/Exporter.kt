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

    private const val FOLDER = "Scan Photo Lite"

    /** Copies [source] into the phone's Downloads folder under a readable name. */
    fun exportToDownloads(context: Context, source: File, displayName: String): Boolean {
        if (!source.exists()) return false
        val safeName = sanitize(displayName)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
                val wrote = resolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { it.copyTo(out) }
                    true
                } ?: false
                if (!wrote) {
                    resolver.delete(uri, null, null)
                    return false
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                val dir = File(base, FOLDER)
                if (!dir.exists()) dir.mkdirs()
                source.copyTo(File(dir, safeName), overwrite = true)
                true
            }
        } catch (t: Throwable) {
            false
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
    fun sanitize(name: String): String {
        val trimmed = name.trim().ifEmpty { "مستند" }
        val cleaned = trimmed.replace(Regex("[\\\\/:*?\"<>|\\n\\r\\t]"), "-").trim()
        val base = cleaned.ifEmpty { "مستند" }
        return if (base.endsWith(".pdf", ignoreCase = true)) base else "$base.pdf"
    }

    fun stripPdf(name: String): String =
        if (name.endsWith(".pdf", ignoreCase = true)) name.dropLast(4) else name
}
