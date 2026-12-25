package com.ragab.scannerphoto

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.ragab.scannerphoto.data.ScanStore
import com.ragab.scannerphoto.ui.AppTheme
import com.ragab.scannerphoto.ui.ScanOutcome
import com.ragab.scannerphoto.ui.ScannerApp
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var store: ScanStore

    private var outcome by mutableStateOf<ScanOutcome?>(null)
    private var scanning by mutableStateOf(false)
    private var errorText by mutableStateOf<String?>(null)
    private var askForBack by mutableStateOf(false)

    private var mode = Mode.DOCUMENT
    private var cardFrontUri: Uri? = null

    private enum class Mode { DOCUMENT, CARD_FRONT, CARD_BACK }

    private val scanLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        scanning = false
        if (result.resultCode != Activity.RESULT_OK) {
            resetCard()
            return@registerForActivityResult
        }
        val data = result.data
        if (data == null) {
            resetCard()
            return@registerForActivityResult
        }
        val scanned = GmsDocumentScanningResult.fromActivityResultIntent(data)
        if (scanned == null) {
            errorText = "مقدرناش نقرا نتيجة المسح. جرّب تاني."
            resetCard()
            return@registerForActivityResult
        }
        val pageUris = scanned.pages?.map { it.imageUri } ?: emptyList()
        when (mode) {
            Mode.DOCUMENT -> {
                val pdf = scanned.pdf
                if (pdf == null) {
                    errorText = "مقدرناش نجهّز ملف الـ PDF. جرّب تاني."
                    return@registerForActivityResult
                }
                val file = tempFile("doc")
                if (!copyTo(pdf.uri, file)) {
                    errorText = "مقدرناش نحفظ الصفحات. جرّب تاني."
                    return@registerForActivityResult
                }
                outcome = ScanOutcome(
                    file = file,
                    pageCount = pdf.pageCount,
                    isCard = false,
                    pages = pageUris
                )
            }

            Mode.CARD_FRONT -> {
                val page = pageUris.firstOrNull()
                if (page == null) {
                    errorText = "مقدرناش نقرا صورة البطاقة. جرّب تاني."
                    resetCard()
                    return@registerForActivityResult
                }
                cardFrontUri = page
                mode = Mode.DOCUMENT
                askForBack = true
            }

            Mode.CARD_BACK -> {
                val back = pageUris.firstOrNull()
                val front = cardFrontUri
                mode = Mode.DOCUMENT
                cardFrontUri = null
                finishCard(listOfNotNull(front, back))
            }
        }
    }

    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isEmpty()) return@registerForActivityResult
        val file = tempFile("gallery")
        if (!CardPdf.build(this, uris, file)) {
            errorText = "مقدرناش نجهّز الصور في ملف. جرّب تاني."
            return@registerForActivityResult
        }
        outcome = ScanOutcome(
            file = file,
            pageCount = uris.size,
            isCard = false,
            pages = uris
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = ScanStore(applicationContext)
        cleanTemp()
        setContent {
            AppTheme {
                ScannerApp(
                    store = store,
                    outcome = outcome,
                    scanning = scanning,
                    errorText = errorText,
                    askForBack = askForBack,
                    onStartScan = { startScan(Mode.DOCUMENT) },
                    onStartCard = { startScan(Mode.CARD_FRONT) },
                    onImportGallery = { galleryLauncher.launch("image/*") },
                    onBackYes = {
                        askForBack = false
                        startScan(Mode.CARD_BACK)
                    },
                    onBackNo = {
                        askForBack = false
                        val front = cardFrontUri
                        cardFrontUri = null
                        finishCard(listOfNotNull(front))
                    },
                    onErrorShown = { errorText = null },
                    onOutcomeHandled = { outcome = null }
                )
            }
        }
    }

    private fun startScan(next: Mode) {
        if (scanning) return
        errorText = null
        scanning = true
        mode = next
        val builder = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
        if (next == Mode.CARD_FRONT || next == Mode.CARD_BACK) {
            builder.setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            builder.setPageLimit(1)
        } else {
            builder.setResultFormats(
                GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
                GmsDocumentScannerOptions.RESULT_FORMAT_JPEG
            )
        }
        GmsDocumentScanning.getClient(builder.build())
            .getStartScanIntent(this)
            .addOnSuccessListener { sender ->
                scanLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }
            .addOnFailureListener { e ->
                scanning = false
                mode = Mode.DOCUMENT
                errorText = scanErrorMessage(e)
            }
    }

    private fun finishCard(pages: List<Uri>) {
        if (pages.isEmpty()) {
            errorText = "مفيش صورة للبطاقة. جرّب تاني."
            return
        }
        val file = tempFile("card")
        if (!CardPdf.build(this, pages, file)) {
            errorText = "مقدرناش نجهّز ملف البطاقة. جرّب تاني."
            return
        }
        outcome = ScanOutcome(file = file, pageCount = pages.size, isCard = true, pages = pages)
    }

    private fun resetCard() {
        mode = Mode.DOCUMENT
        cardFrontUri = null
        askForBack = false
    }

    private fun tempFile(prefix: String): File =
        File(cacheDir, "$prefix-${System.currentTimeMillis()}.pdf")

    private fun cleanTemp() {
        try {
            cacheDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(".pdf") && f.name.contains("-")) f.delete()
            }
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun copyTo(uri: Uri, target: File): Boolean = try {
        contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        target.exists() && target.length() > 0L
    } catch (t: Throwable) {
        false
    }

    private fun scanErrorMessage(e: Exception): String {
        val message = (e.message ?: "").lowercase()
        return if (message.contains("unsupported") || message.contains("1.7") || message.contains("ram")) {
            "الجهاز مش بيدعم الماسح. محتاج جهاز فيه خدمات جوجل بلاي وذاكرة 1.7 جيجا على الأقل."
        } else {
            "مقدرناش نفتح الماسح. اتأكد إن خدمات جوجل بلاي متحدّثة، وجرّب تاني."
        }
    }
}
