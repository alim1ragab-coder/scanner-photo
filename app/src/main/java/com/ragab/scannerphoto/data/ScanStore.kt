package com.ragab.scannerphoto.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ScanDoc(
    val id: String,
    val name: String,
    val createdAt: Long,
    val pageCount: Int,
    val sizeBytes: Long
)

/**
 * Keeps the scanned PDFs in the app's private storage and their details in a small JSON index.
 * No database, no account: everything stays on the phone.
 */
class ScanStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("scans", Context.MODE_PRIVATE)
    private val dir: File = File(appContext.filesDir, "scans").apply { if (!exists()) mkdirs() }

    fun fileFor(id: String): File = File(dir, "$id.pdf")

    fun imageFileFor(id: String, index: Int): File = File(dir, "$id-$index.jpg")

    fun imagesFor(id: String): List<File> =
        (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && it.name.startsWith("$id-") && it.name.endsWith(".jpg") }
            .sortedBy { file ->
                file.name.removePrefix("$id-").removeSuffix(".jpg").toIntOrNull() ?: Int.MAX_VALUE
            }

    fun newId(): String = UUID.randomUUID().toString().replace("-", "")

    fun list(): List<ScanDoc> =
        readAll().filter { fileFor(it.id).exists() }.sortedByDescending { it.createdAt }

    fun add(doc: ScanDoc) {
        val kept = readAll().filter { it.id != doc.id }
        writeAll(listOf(doc) + kept)
    }

    fun rename(id: String, newName: String) {
        writeAll(readAll().map { if (it.id == id) it.copy(name = newName) else it })
    }

    fun delete(id: String) {
        fileFor(id).delete()
        imagesFor(id).forEach { it.delete() }
        writeAll(readAll().filter { it.id != id })
    }

    private fun readAll(): List<ScanDoc> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id", "")
                if (id.isEmpty()) return@mapNotNull null
                ScanDoc(
                    id = id,
                    name = o.optString("name", "مستند"),
                    createdAt = o.optLong("createdAt", 0L),
                    pageCount = o.optInt("pageCount", 0),
                    sizeBytes = o.optLong("size", 0L)
                )
            }
        } catch (t: Throwable) {
            emptyList()
        }
    }

    private fun writeAll(docs: List<ScanDoc>) {
        val arr = JSONArray()
        docs.forEach { d ->
            arr.put(
                JSONObject()
                    .put("id", d.id)
                    .put("name", d.name)
                    .put("createdAt", d.createdAt)
                    .put("pageCount", d.pageCount)
                    .put("size", d.sizeBytes)
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    private companion object {
        const val KEY = "docs_v1"
    }
}
