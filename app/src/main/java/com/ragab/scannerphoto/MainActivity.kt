package com.ragab.scannerphoto

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.ragab.scannerphoto.data.OutputQuality
import com.ragab.scannerphoto.data.PdfImport
import com.ragab.scannerphoto.data.PdfPageSize
import com.ragab.scannerphoto.data.Stamper
import com.ragab.scannerphoto.data.ScanStore
import com.ragab.scannerphoto.ui.AppTheme
import com.ragab.scannerphoto.ui.FlashMode
import com.ragab.scannerphoto.ui.PageEdit
import com.ragab.scannerphoto.ui.OutputFormat
import com.ragab.scannerphoto.ui.QuadMath
import com.ragab.scannerphoto.ui.PageEditor
import com.ragab.scannerphoto.ui.PageFilter
import com.ragab.scannerphoto.ui.ScanOutcome
import com.ragab.scannerphoto.ui.ScannerApp
import com.ragab.scannerphoto.ui.ToolPreset
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private companion object {
        /** ISO/IEC 7810 ID-1: 85.60 x 53.98 mm, the shape every bank card has. */
        const val CARD_ASPECT = 1.585f
        const val KEY_REVIEW = "review-pages"
        const val KEY_CARD_FRONT = "card-front"
        const val KEY_CARD_BACK = "card-back"
        const val KEY_CARD_AWAITING_BACK = "card-awaiting-back"
        const val KEY_CARD_BACK_REVIEW = "card-back-review"
        const val KEY_ERROR = "review-error"
        const val PREFS = "output-defaults"
        const val KEY_FORMAT = "format"
        const val KEY_QUALITY = "quality"
        const val KEY_PAGE = "page-size"
    }


    private lateinit var store: ScanStore

    private var outcome by mutableStateOf<ScanOutcome?>(null)
    private var errorText by mutableStateOf<String?>(null)
    private var cardAsk by mutableStateOf(false)
    private var cardPreview by mutableStateOf(false)
    private var reviewPages by mutableStateOf<List<PageEdit>?>(null)
    private var reviewBusy by mutableStateOf(false)
    private var cameraOpen by mutableStateOf(false)
    private var flash by mutableStateOf(FlashMode.OFF)
    private var preset by mutableStateOf(ToolPreset.PLAIN)
    private var quality by mutableStateOf(OutputQuality.MEDIUM)
    private var pageSize by mutableStateOf(PdfPageSize.A4)
    // Saving makes one image by default: a card comes out as a single picture with both sides in
    // it, and a PDF is something he chooses, not something he discovers.
    private var format by mutableStateOf(OutputFormat.IMAGES)

    private var target = Target.SCAN
    private var cardFrontUri: Uri? = null
    private var cardFront: PageEdit? = null
    private var cardBack: PageEdit? = null
    private var cardAwaitingBack by mutableStateOf(false)
    private var cardBackReview by mutableStateOf(false)

    /** Where the next photo goes when the shutter is pressed. */
    private enum class Target { SCAN, REVIEW_PAGE, CARD_FRONT, CARD_BACK }

    private val cameraTitle: String
        get() = when (target) {
            Target.CARD_FRONT -> "صوّر وش البطاقة"
            Target.CARD_BACK -> "صوّر ضهر البطاقة"
            Target.REVIEW_PAGE -> "صفحة جديدة"
            Target.SCAN -> "صوّر الورقة كاملة جوه الكادر"
        }

    private val cameraHint: String
        get() = when (target) {
            Target.CARD_FRONT, Target.CARD_BACK -> "حط البطاقة على سطح مستوي، والإضاءة تكون من فوق."
            else -> "قرّب الورقة على قد ما تقدر، وبعدين تقدر تعدّل الأركان والفلتر."
        }

    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isEmpty()) return@registerForActivityResult
        val picked = uris.map { PageEdit(it) }
        val current = reviewPages
        // Picking more photos while reviewing adds pages instead of starting over.
        reviewPages = (current ?: emptyList()) + picked
    }

    private val pdfLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (t: Throwable) {
            // some providers do not offer a persistable grant; the copy we render from does not need it
        }
        importPdf(uri)
    }

    /** Renders the picked PDF's pages and opens them in the app's own review, never in another app. */
    private fun importPdf(uri: Uri) {
        if (reviewBusy) return
        reviewBusy = true
        lifecycleScope.launch {
            val files = withContext(Dispatchers.IO) { PdfImport.renderToImages(applicationContext, uri) }
            reviewBusy = false
            if (files.isEmpty()) {
                errorText = "معرفتش أفتح الـ PDF ده. جرّب ملف تاني."
                return@launch
            }
            val pages = files.map { PageEdit(Uri.fromFile(it)) }
            reviewPages = (reviewPages ?: emptyList()) + pages
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val pages = reviewPages
        if (pages != null) {
            outState.putStringArrayList(KEY_REVIEW, ArrayList(pages.map { encodePage(it) }))
        }
        errorText?.let { outState.putString(KEY_ERROR, it) }
        // The card flow lives in these four, and the review pages do not carry it: without them a
        // recreation between the two captures (the camera coming back, a rotation, low memory)
        // left cardFront null and the page was built from one picture.
        cardFront?.let { outState.putString(KEY_CARD_FRONT, encodePage(it)) }
        cardBack?.let { outState.putString(KEY_CARD_BACK, encodePage(it)) }
        outState.putBoolean(KEY_CARD_AWAITING_BACK, cardAwaitingBack)
        outState.putBoolean(KEY_CARD_BACK_REVIEW, cardBackReview)
    }

    private fun encodePage(page: PageEdit): String = listOf(
        page.uri.toString(),
        page.rotation.toString(),
        page.filter.name,
        page.quad.joinToString(","),
        page.brightness.toString(),
        page.contrast.toString(),
        page.sharpen.toString(),
        page.card.toString(),
        page.id
    ).joinToString("|")

    private fun decodePage(raw: String): PageEdit? = try {
        val parts = raw.split("|")
        val quad = parts[3].split(",").map { it.toFloat() }.toFloatArray()
        if (quad.size != 8) {
            null
        } else {
            PageEdit(
                uri = Uri.parse(parts[0]),
                rotation = parts[1].toInt(),
                filter = PageFilter.valueOf(parts[2]),
                quad = quad,
                brightness = parts[4].toFloat(),
                contrast = parts[5].toFloat(),
                sharpen = parts[6].toFloat(),
                card = parts.getOrNull(7)?.toBooleanStrictOrNull() ?: false,
                id = parts.getOrNull(8)?.takeIf { it.isNotBlank() } ?: java.util.UUID.randomUUID().toString()
            )
        }
    } catch (t: Throwable) {
        null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Coming back after a rotation or a process kill: put his pages back instead of starting over.
        savedInstanceState?.getStringArrayList(KEY_REVIEW)?.let { saved ->
            val restored = saved.mapNotNull { decodePage(it) }
            if (restored.isNotEmpty()) reviewPages = restored
        }
        savedInstanceState?.getString(KEY_ERROR)?.let { errorText = it }
        savedInstanceState?.getString(KEY_CARD_FRONT)?.let { cardFront = decodePage(it) }
        savedInstanceState?.getString(KEY_CARD_BACK)?.let { cardBack = decodePage(it) }
        savedInstanceState?.let {
            cardAwaitingBack = it.getBoolean(KEY_CARD_AWAITING_BACK, cardAwaitingBack)
            cardBackReview = it.getBoolean(KEY_CARD_BACK_REVIEW, cardBackReview)
        }
        runCatching { Ads.start(this) }
        loadOutputDefaults()
        enableEdgeToEdge()
        store = ScanStore(applicationContext)
        cleanTemp()
        setContent {
            AppTheme {
                ScannerApp(
                    store = store,
                    outcome = outcome,
                    errorText = errorText,
                    cardAsk = cardAsk,
                    cardPreview = cardPreview,
                    cardFrontPage = cardFront,
                    cardBackPage = cardBack,
                    reviewDoneGate = { reviewDoneGate() },
                    onCardBoth = {
                        cardAsk = false
                        openCamera(Target.CARD_BACK)
                    },
                    onCardFrontOnly = {
                        cardAsk = false
                        cardBack = null
                    },
                    onCardPreviewDone = { cardPreview = false },
                    reviewPages = reviewPages,
                    reviewBusy = reviewBusy,
                    cameraOpen = cameraOpen,
                    flash = flash,
                    cameraTitle = cameraTitle,
                    cameraHint = cameraHint,
                    onStartScan = { openCamera(Target.SCAN) },
                    onStartCard = { openCamera(Target.CARD_FRONT) },
                    onImportGallery = { galleryLauncher.launch("image/*") },
                    onFiles = { /* the files list is on the same screen */ },
                    onPdfFiles = { openPdfPicker() },
                    quality = quality,
                    pageSize = pageSize,
                    outputFormat = format,
                    onQualityChange = { quality = it; saveOutputDefaults() },
                    onPageSizeChange = { pageSize = it; saveOutputDefaults() },
                    onFormatChange = { format = it; saveOutputDefaults() },
                    onStartPreset = { chosen ->
                        preset = chosen
                        if (chosen.card) openCamera(Target.CARD_FRONT) else openCamera(Target.SCAN)
                    },
                    onReviewChange = { reviewPages = it },
                    onReviewCancel = {
                        reviewPages = null
                        resetCardFlow()
                    },
                    onReviewAddMore = { galleryLauncher.launch("image/*") },
                    onReviewShootMore = { openCamera(Target.REVIEW_PAGE) },
                    onReviewDone = { finishReview(reviewPages ?: emptyList()) },
                    onFlashChange = { flash = it },
                    onCaptured = { uri -> handleCapture(uri) },
                    onCameraClose = {
                        cameraOpen = false
                        preset = ToolPreset.PLAIN
                        if (target == Target.CARD_FRONT || target == Target.CARD_BACK) {
                            target = Target.SCAN
                        }
                    },
                    onCameraError = { message ->
                        cameraOpen = false
                        errorText = message
                    },
                    onErrorShown = { errorText = null },
                    onOutcomeHandled = { outcome = null },
                    onRotateCardSide = { index, delta -> rotateCardSide(index, delta) }
                )
            }
        }
    }

    private fun resetCardFlow() {
        cardFrontUri = null
        cardFront = null
        cardBack = null
        cardAwaitingBack = false
        cardBackReview = false
        cardAsk = false
        cardPreview = false
    }

    private fun openCamera(next: Target) {
        if (next == Target.SCAN) resetCardFlow()
        target = next
        errorText = null
        cameraOpen = true
    }

    private fun handleCapture(uri: Uri) {
        cameraOpen = false
        when (target) {
            Target.SCAN -> {
                val activePreset = preset
                if (activePreset.stamp) {
                    lifecycleScope.launch {
                        val picture = withContext(Dispatchers.IO) {
                            Stamper.stamp(applicationContext, uri) ?: uri
                        }
                        reviewPages = (reviewPages ?: emptyList()) + PageEdit(
                            picture,
                            filter = activePreset.filter ?: PageFilter.PHOTO_SMART
                        )
                    }
                } else {
                    // Close camera immediately so the user sees the captured photo full-screen right away.
                    val page = PageEdit(uri, filter = activePreset.filter ?: PageFilter.PHOTO_SMART)
                    reviewPages = (reviewPages ?: emptyList()) + page
                    // Find the paper now, on the captured photo, so the frame is already on its
                    // edges when the crop screen opens instead of sitting on the whole photo.
                    detectOnCapture(page, aspectFor(page))
                }
                target = Target.SCAN
            }

            Target.REVIEW_PAGE -> {
                reviewPages = (reviewPages ?: emptyList()) + PageEdit(uri, filter = PageFilter.PHOTO_SMART)
                target = Target.SCAN
            }

            Target.CARD_FRONT -> {
                // Card starts in Photo mode and goes through full-screen review -> Next asks front/both.
                cardFrontUri = uri
                cardAwaitingBack = true
                val page = PageEdit(uri, filter = PageFilter.PHOTO_SMART, card = true)
                reviewPages = listOf(page)
                detectOnCapture(page, CARD_ASPECT)
                target = Target.SCAN
            }

            Target.CARD_BACK -> {
                cardBackReview = true
                val page = PageEdit(uri, filter = PageFilter.PHOTO_SMART, card = true)
                reviewPages = listOf(page)
                detectOnCapture(page, CARD_ASPECT)
                target = Target.SCAN
            }
        }
    }

    /**
     * Looks for the paper (or the card) on the photo that was just taken and puts the frame on it,
     * so the crop screen opens on the edges he can nudge rather than on the whole photo.
     */
    private fun detectOnCapture(page: PageEdit, aspect: Float) {
        lifecycleScope.launch {
            val quad = withContext(Dispatchers.IO) {
                try {
                    PageEditor.detectQuad(this@MainActivity, page.uri, page.rotation, aspect)
                } catch (t: Throwable) {
                    null
                }
            } ?: return@launch
            // Only a page that is still untouched takes the detected frame.
            val current = reviewPages ?: return@launch
            reviewPages = current.map {
                if (it.id == page.id && it.hasInitialQuad()) it.with(quad = quad) else it
            }
        }
    }

    private fun aspectFor(page: PageEdit): Float = if (page.card) CARD_ASPECT else 0f

    private fun openPdfPicker() {
        try {
            pdfLauncher.launch(arrayOf("application/pdf", "application/octet-stream"))
        } catch (t: Throwable) {
            errorText = "مفيش تطبيق على الجهاز بيفتح PDF."
        }
    }

    /** Imported and photographed pages go through the same finish line: one PDF, a JPEG per page. */
    /** Called when «التالي» is pressed. Returns true when the normal output choice should open. */
    private fun reviewDoneGate(): Boolean {
        if (cardAwaitingBack) {
            cardFront = reviewPages?.firstOrNull()
            reviewPages = null
            cardAwaitingBack = false
            cardAsk = true
            return false
        }
        if (cardBackReview) {
            cardBack = reviewPages?.firstOrNull()
            reviewPages = null
            cardBackReview = false
            cardPreview = true
            return false
        }
        return true
    }

    private fun finishReview(pages: List<PageEdit>) {
        // The two sides live in cardFront/cardBack; a restored page that is marked as a card is
        // the fallback, so a card can never quietly be built as a one-sided document.
        val sides = listOfNotNull(cardFront, cardBack).ifEmpty { pages.filter { it.card } }
        val isCard = sides.isNotEmpty()
        val toRender = if (isCard) sides else pages
        if (toRender.isEmpty()) {
            reviewPages = null
            return
        }
        if (reviewBusy) return
        reviewBusy = true
        lifecycleScope.launch {
            val built = withContext(Dispatchers.IO) {
                if (isCard) {
                    renderCard(toRender)?.let { Triple(it.first, it.second, it.third) }
                } else {
                    renderPages(toRender)?.let { Triple(it.first, it.second, null as Uri?) }
                }
            }
            reviewBusy = false
            if (built == null) {
                errorText = "مقدرناش نجهّز الصور في ملف. جرّب تاني."
                return@launch
            }
            reviewPages = null
            cardFront = null
            cardBack = null
            cardPreview = false
            outcome = ScanOutcome(
                file = built.first,
                // A card is one page carrying two pictures: count pages, not images.
                pageCount = if (isCard) 1 else toRender.size,
                isCard = isCard,
                pages = built.second,
                cardPages = if (isCard) toRender else emptyList(),
                cardPair = built.third
            )
        }
    }

    /** Front and back composed onto one A4 page, plus the two page images for sharing. */
    private fun renderCard(pages: List<PageEdit>): Triple<File, List<Uri>, Uri?>? {
        if (pages.isEmpty()) return null
        return try {
            val uris = ArrayList<Uri>()
            pages.forEachIndexed { index, page ->
                val bitmap = PageEditor.render(this, page) ?: return null
                val jpeg = File(cacheDir, "page-${System.currentTimeMillis()}-card-$index.jpg")
                if (!PageEditor.saveJpeg(bitmap, jpeg, quality.jpeg)) return null
                uris.add(Uri.fromFile(jpeg))
            }
            val pdf = tempFile("card")
            if (!CardPdf.build(this, uris, pdf)) return null
            // One picture with both sides in it, which is what a save writes by default.
            val pair = File(cacheDir, "card-pair-${System.currentTimeMillis()}.jpg")
            val pairUri = if (CardPdf.buildImage(this, uris, pair)) Uri.fromFile(pair) else null
            Triple(pdf, uris, pairUri)
        } catch (t: Throwable) {
            null
        }
    }

    private fun renderPages(pages: List<PageEdit>): Pair<File, List<Uri>>? {
        // One page in memory at a time: each page is rendered, drawn into the PDF, saved as the
        // JPEG behind «مشاركة كصور», and recycled before the next one is decoded. Holding every
        // page at once is what made a long export run out of memory.
        val doc = PdfDocument()
        val uris = ArrayList<Uri>()
        return try {
            pages.forEachIndexed { index, page ->
                val bitmap = PageEditor.render(this, page) ?: return null
                try {
                    if (!PageEditor.addPdfPage(doc, bitmap, pageSize, index + 1)) return null
                    val jpeg = File(cacheDir, "page-${System.currentTimeMillis()}-$index.jpg")
                    if (!PageEditor.saveJpeg(bitmap, jpeg, quality.jpeg)) return null
                    uris.add(Uri.fromFile(jpeg))
                } finally {
                    bitmap.recycle()
                }
            }
            val pdf = tempFile("import")
            if (!PageEditor.writePdf(doc, pdf)) return null
            pdf to uris
        } catch (t: Throwable) {
            null
        } finally {
            try {
                doc.close()
            } catch (t: Throwable) {
                // ignore
            }
        }
    }

    private fun finishCard(uris: List<Uri>) {
        if (uris.isEmpty()) {
            errorText = "مفيش صورة للبطاقة. جرّب تاني."
            return
        }
        if (reviewBusy) return
        reviewBusy = true
        lifecycleScope.launch {
            // Each side goes through the same pipeline as a page: EXIF orientation, the card's
            // own edges found, and the crop taken to those edges - so what lands in the page is
            // the card and nothing of the table around it.
            val edits = withContext(Dispatchers.IO) {
                uris.map { uri ->
                    val quad = try {
                        PageEditor.detectQuad(this@MainActivity, uri, 0, CARD_ASPECT)
                    } catch (t: Throwable) {
                        null
                    }
                    PageEdit(uri, quad = quad ?: PageEdit.fullQuad(), card = true)
                }
            }
            val built = withContext(Dispatchers.IO) { renderCard(edits) }
            reviewBusy = false
            if (built == null) {
                errorText = "مقدرناش نجهّز ملف البطاقة. جرّب تاني."
                return@launch
            }
            outcome = ScanOutcome(
                file = built.first,
                pageCount = 1,
                isCard = true,
                pages = built.second,
                cardPages = edits,
                cardPair = built.third
            )
        }
    }

    /**
     * Turns one side of the finished card a quarter at a time and rebuilds the page, so a side
     * that came out the wrong way up can be fixed where he is looking at it.
     */
    fun rotateCardSide(index: Int, delta: Int) {
        val current = outcome ?: return
        if (!current.isCard || current.cardPages.isEmpty() || reviewBusy) return
        val page = current.cardPages.getOrNull(index) ?: return
        reviewBusy = true
        lifecycleScope.launch {
            val pages = current.cardPages.toMutableList()
            pages[index] = page.with(
                rotation = ((page.rotation + delta) % 4 + 4) % 4,
                quad = QuadMath.rotated(page.quad, delta)
            )
            val built = withContext(Dispatchers.IO) { renderCard(pages) }
            reviewBusy = false
            if (built == null) {
                errorText = "مقدرناش نلف الصفحة. جرّب تاني."
                return@launch
            }
            outcome = ScanOutcome(
                file = built.first,
                pageCount = 1,
                isCard = true,
                pages = built.second,
                cardPages = pages,
                cardPair = built.third
            )
        }
    }

    /**
     * His last choice of type, quality and paper is the default next time, so «حفظ» always has
     * something sensible to save with and he never has to pick the same things twice.
     */
    private fun loadOutputDefaults() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        format = prefs.getString(KEY_FORMAT, null)?.let { name ->
            OutputFormat.values().firstOrNull { it.name == name }
        } ?: OutputFormat.IMAGES
        quality = prefs.getString(KEY_QUALITY, null)?.let { name ->
            OutputQuality.values().firstOrNull { it.name == name }
        } ?: OutputQuality.MEDIUM
        pageSize = prefs.getString(KEY_PAGE, null)?.let { name ->
            PdfPageSize.values().firstOrNull { it.name == name }
        } ?: PdfPageSize.A4
    }

    private fun saveOutputDefaults() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString(KEY_FORMAT, format.name)
            .putString(KEY_QUALITY, quality.name)
            .putString(KEY_PAGE, pageSize.name)
            .apply()
    }

    private fun tempFile(prefix: String): File =
        File(cacheDir, "$prefix-${System.currentTimeMillis()}.pdf")

    private fun cleanTemp() {
        try {
            cacheDir.listFiles()?.forEach { f ->
                if (!f.isFile) return@forEach
                if (f.name.endsWith(".pdf") && f.name.contains("-")) f.delete()
                if (f.name.startsWith("page-") && f.name.endsWith(".jpg")) f.delete()
                if (f.name.startsWith("import-") && f.name.endsWith(".jpg")) f.delete()
                if (f.name.startsWith("shot-") && f.name.endsWith(".jpg")) f.delete()
                if (f.name.startsWith("stamp-") && f.name.endsWith(".jpg")) f.delete()
                if (f.name.startsWith("long-") && f.name.endsWith(".jpg")) f.delete()
            }
        } catch (t: Throwable) {
            // ignore
        }
    }
}
