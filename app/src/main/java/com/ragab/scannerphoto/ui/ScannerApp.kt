package com.ragab.scannerphoto.ui

import android.net.Uri
import android.content.Intent
import android.content.ActivityNotFoundException
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ragab.scannerphoto.AdsBanner
import com.ragab.scannerphoto.R
import com.ragab.scannerphoto.data.Exporter
import com.ragab.scannerphoto.data.ScanDoc
import com.ragab.scannerphoto.data.OutputMath
import com.ragab.scannerphoto.data.OutputQuality
import com.ragab.scannerphoto.data.PdfPageSize
import com.ragab.scannerphoto.data.Printing
import com.ragab.scannerphoto.data.ScanStore
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What ML Kit hands back when the scan flow finishes. */
/** What the page leaves the app as: a PDF, the pages as pictures, or one long picture. */
enum class OutputFormat(val label: String, val hint: String) {
    PDF("PDF", "ملف واحد زي الأول"),
    IMAGES("صور", "كل صفحة صورة، والمعرض يشوفها"),
    LONG("صورة واحدة طويلة", "الصفحات فوق بعض في صورة واحدة")
}

data class ScanOutcome(
    val file: File,
    val pageCount: Int,
    val isCard: Boolean,
    val pages: List<Uri>,
    /** The two sides of a card, kept so a side can be turned on the ready screen. */
    val cardPages: List<PageEdit> = emptyList(),
    /** Both sides in one picture with a white border: what a card save writes by default. */
    val cardPair: Uri? = null
)

@Composable
fun ScannerApp(
    store: ScanStore,
    outcome: ScanOutcome?,
    errorText: String?,
    cardAsk: Boolean,
    cardPreview: Boolean,
    cardFrontPage: PageEdit?,
    cardBackPage: PageEdit?,
    reviewDoneGate: () -> Boolean,
    onCardBoth: () -> Unit,
    onCardFrontOnly: () -> Unit,
    onCardPreviewDone: () -> Unit,
    reviewPages: List<PageEdit>?,
    reviewBusy: Boolean,
    cameraOpen: Boolean,
    flash: FlashMode,
    cameraTitle: String,
    cameraHint: String,
    onStartScan: () -> Unit,
    onStartCard: () -> Unit,
    onImportGallery: () -> Unit,
    onFiles: () -> Unit,
    onPdfFiles: () -> Unit,
    onStartPreset: (ToolPreset) -> Unit,
    quality: OutputQuality,
    pageSize: PdfPageSize,
    outputFormat: OutputFormat,
    onQualityChange: (OutputQuality) -> Unit,
    onPageSizeChange: (PdfPageSize) -> Unit,
    onFormatChange: (OutputFormat) -> Unit,
    onReviewChange: (List<PageEdit>) -> Unit,
    onReviewCancel: () -> Unit,
    onReviewAddMore: () -> Unit,
    onReviewShootMore: () -> Unit,
    onReviewDone: () -> Unit,
    onFlashChange: (FlashMode) -> Unit,
    onCaptured: (Uri) -> Unit,
    onCameraClose: () -> Unit,
    onCameraError: (String) -> Unit,
    onErrorShown: () -> Unit,
    onOutcomeHandled: () -> Unit,
    onRotateCardSide: (Int, Int) -> Unit
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var version by remember { mutableIntStateOf(0) }
    val docs = remember(version) { store.list() }

    var splashDone by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ScanDoc?>(null) }
    var deleteTarget by remember { mutableStateOf<ScanDoc?>(null) }
    var showAbout by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf("home") }
    var viewing by remember { mutableStateOf<ScanDoc?>(null) }
    var tab by remember { mutableStateOf("home") }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(950)
        splashDone = true
    }

    if (!splashDone) {
        SplashScreen()
        return
    }

    LaunchedEffect(errorText) {
        val message = errorText
        if (message != null) {
            snackbar.showSnackbar(message)
            onErrorShown()
        }
    }

    fun notify(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    var showFormatChooser by remember { mutableStateOf(false) }

    var saving by remember { mutableStateOf(false) }

    /** Copies the finished scan into the app's own storage, its pages included. */
    fun keepScan(scan: ScanOutcome, file: File, id: String): Boolean {
        val copied = try {
            scan.file.inputStream().use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            scan.file.delete()
            file.exists() && file.length() > 0L
        } catch (t: Throwable) {
            false
        }
        if (!copied) {
            file.delete()
            return false
        }
        // Keep every page as an image too, so the file can be shared as pictures.
        scan.pages.forEachIndexed { index, uri ->
            val target = store.imageFileFor(id, index + 1)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            } catch (t: Throwable) {
                target.delete()
            }
        }
        return true
    }

    /** The copy the user can see in a file manager, or null when it could not be written. */
    fun copyOut(
        scan: ScanOutcome,
        file: File,
        fullName: String,
        displayName: String,
        format: OutputFormat
    ): String? = when (format) {
        OutputFormat.PDF ->
            if (Exporter.exportToDownloads(context, file, fullName)) "Download/${Exporter.FOLDER}" else null

        OutputFormat.IMAGES -> {
            val pair = scan.cardPair
            if (scan.isCard && pair != null) {
                val source = pair.path?.let { File(it) }
                if (source != null && source.exists() &&
                    Exporter.exportImage(context, source, Exporter.sanitizeWith(displayName, ".jpg")) != null
                ) {
                    "Pictures/${Exporter.FOLDER}"
                } else {
                    null
                }
            } else {
                var saved = 0
            scan.pages.forEachIndexed { i, uri ->
                val source = uri.path?.let { File(it) }
                if (source != null && source.exists()) {
                    val pageName = Exporter.sanitizeWith("$displayName ${i + 1}", ".jpg")
                    if (Exporter.exportImage(context, source, pageName) != null) saved++
                }
            }
            if (saved > 0) "Pictures/${Exporter.FOLDER} ($saved ${if (saved == 1) "صورة" else "صور"})" else null
            }
        }

        OutputFormat.LONG -> {
            val files = scan.pages.mapNotNull { uri -> uri.path?.let { File(it) } }
            val merged = PageEditor.mergeLongFiles(context, files)
            if (merged == null) {
                null
            } else {
                val out = File(context.cacheDir, "long-${System.currentTimeMillis()}.jpg")
                val written = PageEditor.saveJpeg(merged, out, 92)
                merged.recycle()
                val label = if (written) {
                    Exporter.exportImage(context, out, Exporter.sanitizeWith(displayName, ".jpg"))
                } else {
                    null
                }
                out.delete()
                if (label != null) "Pictures/${Exporter.FOLDER}" else null
            }
        }
    }

    /**
     * Renders the pages with the settings as they stand and goes to the save screen. This is what
     * «التالي» does: he never sees the output options unless he asks for them.
     */
    fun commitReview() {
        runCatching { onReviewDone() }.onFailure {
            notify("حصلت مشكلة وإحنا بنجهّز الملف. جرّب تاني.")
        }
    }

    /**
     * Prints the finished document: the PDF as it was built, or the long image as one tall sheet.
     * The print dialog is Android's own, so the app never talks to a printer and needs no
     * permission for it.
     */
    fun printScan(scan: ScanOutcome, displayName: String) {
        scope.launch {
            val prepared = withContext(Dispatchers.IO) {
                if (outputFormat == OutputFormat.LONG) {
                    val files = scan.pages.mapNotNull { uri -> uri.path?.let { File(it) } }
                    val merged = PageEditor.mergeLongFiles(context, files)
                    if (merged == null) {
                        null
                    } else {
                        val pdf = File(context.cacheDir, "print-${System.currentTimeMillis()}.pdf")
                        val made = Printing.pdfForImage(merged, pdf)
                        merged.recycle()
                        if (made) pdf else null
                    }
                } else {
                    scan.file
                }
            }
            if (prepared == null) {
                notify("مقدرناش نجهّز الملف للطباعة.")
                return@launch
            }
            if (!Printing.printPdf(context, prepared, displayName)) {
                notify("مقدرناش نفتح الطباعة.")
            }
        }
    }

    /**
     * Writes the finished scan away: the PDF and its page images inside the app, the optional
     * copy in Download/Pictures, and the share sheet. The copying, the long-image merge and the
     * JPEG encoding all run on the IO dispatcher, so a five-page scan cannot freeze the screen
     * while it is being written, and a second tap while that is happening is ignored.
     */
    fun saveScan(scan: ScanOutcome, rawName: String, keepCopy: Boolean, shareAfter: Boolean) {
        if (saving) return
        saving = true
        val id = store.newId()
        val file = store.fileFor(id)
        val fullName = Exporter.sanitize(rawName)
        val displayName = Exporter.stripPdf(fullName)
        val format = outputFormat
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                when {
                    !keepScan(scan, file, id) -> SaveOutcome(false, null)
                    !keepCopy -> SaveOutcome(true, null)
                    else -> SaveOutcome(true, copyOut(scan, file, fullName, displayName, format))
                }
            }
            saving = false
            if (!saved.ok) {
                notify("مقدرناش نحفظ الملف. جرّب تاني.")
                return@launch
            }
            store.add(
                ScanDoc(
                    id = id,
                    name = displayName,
                    createdAt = System.currentTimeMillis(),
                    pageCount = scan.pageCount,
                    sizeBytes = file.length()
                )
            )
            version++
            onOutcomeHandled()
            if (keepCopy) {
                val where = saved.where
                if (where == null) {
                    notify("اتحفظ جوه التطبيق، بس مش قدرنا ننسخه في مجلد ${Exporter.FOLDER}.")
                } else {
                    notify("اتحفظ في $where")
                }
            }
            if (shareAfter) {
                Exporter.sharePdf(context, file, fullName)
            } else {
                val answer = snackbar.showSnackbar(
                    message = "تم حفظ «$displayName»",
                    actionLabel = "مشاركة",
                    withDismissAction = false,
                    duration = SnackbarDuration.Long
                )
                if (answer == SnackbarResult.ActionPerformed) {
                    Exporter.sharePdf(context, file, fullName)
                }
            }
        }
    }


    // The system back button follows the screen, so it never drops his pages by surprise.
    BackHandler(enabled = cameraOpen) { onCameraClose() }
    BackHandler(enabled = !cameraOpen && reviewPages != null) { onReviewCancel() }
    BackHandler(enabled = !cameraOpen && reviewPages == null && outcome == null && screen != "home") {
        screen = "home"
        tab = "home"
    }

    val showTabs = !cameraOpen && reviewPages == null && outcome == null
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (showTabs) {
                BottomTabs(current = tab, onSelect = { key ->
                    tab = key
                    screen = when (key) {
                        "tools" -> "tools"
                        "library" -> "library"
                        else -> "home"
                    }
                })
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            val scan = outcome
            val review = reviewPages
            val openDoc = viewing
            if (openDoc != null) {
                ViewerScreen(
                    doc = openDoc,
                    pages = store.imagesFor(openDoc.id),
                    onClose = { viewing = null },
                    onShare = { Exporter.sharePdf(context, store.fileFor(openDoc.id), openDoc.name + ".pdf") },
                    onSaveCopy = {
                        val ok = Exporter.exportToDownloads(context, store.fileFor(openDoc.id), openDoc.name + ".pdf")
                        notify(if (ok) "اتنسخ في التنزيلات" else "مقدرناش ننسخ في التنزيلات")
                    },
                    onDelete = {
                        viewing = null
                        deleteTarget = openDoc
                    }
                )
            } else if (cameraOpen) {
                CameraScreen(
                    flash = flash,
                    title = cameraTitle,
                    hint = cameraHint,
                    onFlashChange = onFlashChange,
                    onCaptured = onCaptured,
                    onClose = onCameraClose,
                    onError = onCameraError,
                    pageCount = review?.size ?: 0,
                    onFinish = onCameraClose
                )
            } else if (review != null && review.isNotEmpty()) {
                ReviewScreen(
                    pages = review,
                    busy = reviewBusy,
                    onPagesChange = onReviewChange,
                    onCancel = onReviewCancel,
                    onAddMore = onReviewAddMore,
                    onShootMore = onReviewShootMore,
                    onDone = { if (reviewDoneGate()) commitReview() },
                    settingsLine = outcomeLine(outputFormat, quality, pageSize),
                    onEditSettings = { showFormatChooser = true }
                )
            } else if (scan != null) {                ResultScreen(
                    outcome = scan,
                    format = outputFormat,
                    onCancel = onOutcomeHandled,
                    onRotateCard = { index, delta -> onRotateCardSide(index, delta) },
                    onSave = { name, keepCopy, shareAfter ->
                        saveScan(scan, name, keepCopy, shareAfter)
                    },
                    onPrint = { name ->
                        printScan(scan, Exporter.stripPdf(Exporter.sanitize(name)))
                    }
                )
            } else if (screen == "settings") {
                SettingsScreen(
                    onBack = { screen = "home" },
                    onAbout = { showAbout = true }
                )
            } else if (screen == "library") {
                LibraryScreen(
                    store = store,
                    docs = docs,
                    onOpen = { doc -> viewing = doc },
                    onShare = { doc -> Exporter.sharePdf(context, store.fileFor(doc.id), doc.name + ".pdf") },
                    onShareImages = { doc ->
                        val images = store.imagesFor(doc.id)
                        if (images.isEmpty()) notify("مفيش صور محفوظة للملف ده.")
                        else Exporter.shareImages(context, images, doc.name)
                    },
                    onRename = { doc -> renameTarget = doc },
                    onDelete = { doc -> deleteTarget = doc },
                    onOpenWith = { doc ->
                        if (!Exporter.openPdf(context, store.fileFor(doc.id))) {
                            notify("مفيش تطبيق على الجهاز بيفتح PDF.")
                        }
                    }
                )
            } else if (screen == "tools") {
                ToolsScreen(
                    onTool = { tool ->
                        when (tool) {
                            ToolAction.PAGE -> onStartPreset(ToolPreset.PLAIN)
                            ToolAction.ID_CARD -> onStartPreset(ToolPreset.CARD)
                            ToolAction.WHITEBOARD -> onStartPreset(ToolPreset.WHITEBOARD)
                            ToolAction.SLIDES -> onStartPreset(ToolPreset.SLIDES)
                            ToolAction.BOOKS -> onStartPreset(ToolPreset.BOOKS)
                            ToolAction.TIMESTAMP -> onStartPreset(ToolPreset.TIMESTAMP)
                            ToolAction.IMPORT_IMAGES -> onImportGallery()
                            ToolAction.IMPORT_FILES -> onPdfFiles()
                            ToolAction.PDF_TO_IMAGES, ToolAction.PDF_TO_LONG -> onPdfFiles()
                            else -> notify("قريبًا: الأدوات دي في التحديث الجاي.")
                        }
                    }
                )
            } else {
                HomeScreen(
                    docs = docs,
                    scanning = cameraOpen,
                    onScan = onStartScan,
                    onScanCard = onStartCard,
                    onImportGallery = onImportGallery,
                    onFiles = { screen = "library" },
                    onPdfFiles = onPdfFiles,
                    hasImages = { id -> store.imagesFor(id).isNotEmpty() },
                    onShareImages = { doc ->
                        val images = store.imagesFor(doc.id)
                        if (images.isEmpty()) {
                            notify("مفيش صور محفوظة للملف ده.")
                        } else {
                            Exporter.shareImages(context, images, doc.name)
                        }
                    },
                    onAbout = { showAbout = true },
                    onSettings = { screen = "settings" },
                    onOpen = { doc -> viewing = doc },
                    onShare = { doc ->
                        Exporter.sharePdf(context, store.fileFor(doc.id), doc.name + ".pdf")
                    },
                    onExport = { doc ->
                        val ok = Exporter.exportToDownloads(context, store.fileFor(doc.id), doc.name + ".pdf")
                        if (ok) version++  // keep the list in step with what was just exported
                        notify(if (ok) "اتنسخ في التنزيلات" else "مقدرناش ننسخ في التنزيلات")
                    },
                    onRename = { doc -> renameTarget = doc },
                    onDelete = { doc -> deleteTarget = doc }
                )
            }
        }
    }

    if (cardAsk) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("كفاية الوش بس، ولا الوش والضهر؟") },
            text = {
                Text(
                    "لو الوش والضهر، هنصوّر الضهر بعد كده، وتعدّل حدوده وفلتره، وبعدها نشوف الصفحة النهائية قبل الحفظ.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { onCardBoth() },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("الوش والضهر", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onCardFrontOnly()
                        commitReview()
                    }
                ) { Text("الوش بس", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }

    if (cardPreview) {
        CardPreviewDialog(
            front = cardFrontPage,
            back = cardBackPage,
            onDone = {
                onCardPreviewDone()
                commitReview()
            },
            onRetake = { onCardBoth() }
        )
    }

    if (showFormatChooser) {
            // What to put back if he cancels: the editor applies as he taps, like a settings sheet.
            val formatAtOpen = remember { outputFormat }
            val qualityAtOpen = remember { quality }
            val pageSizeAtOpen = remember { pageSize }
            AlertDialog(
                onDismissRequest = { showFormatChooser = false },
                // The title says what he is about to get, not what he is being asked.
                title = {
                    Column {
                        Text(
                            "إعدادات الحفظ",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            outcomeLine(outputFormat, quality, pageSize),
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                text = {
                    Column {
                        OutputFormat.values().forEach { format ->
                            val selected = format == outputFormat
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onFormatChange(format) }
                                    .padding(vertical = 12.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                        )
                                        .border(
                                            width = 1.5.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        format.label,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        format.hint,
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("الجودة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutputQuality.values().forEach { option ->
                                Pill(option.label, quality == option) { onQualityChange(option) }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("مقاس الصفحة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PdfPageSize.values().forEach { option ->
                                Pill(option.label, pageSize == option) { onPageSizeChange(option) }
                            }
                        }
                    }
                },
                // One full-width primary that commits what is on the screen, and «إلغاء» demoted
                // to a small text button under it. No row commits on a single tap any more.
                confirmButton = {
                    Button(
                        onClick = { showFormatChooser = false },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("تم", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            // «إلغاء» puts back what was set when the editor was opened.
                            onFormatChange(formatAtOpen)
                            onQualityChange(qualityAtOpen)
                            onPageSizeChange(pageSizeAtOpen)
                            showFormatChooser = false
                        }
                    ) {
                        Text("إلغاء", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        }
}

@Composable
private fun Pill(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun HomeScreen(
    docs: List<ScanDoc>,
    scanning: Boolean,
    onScan: () -> Unit,
    onScanCard: () -> Unit,
    onImportGallery: () -> Unit,
    onFiles: () -> Unit,
    onPdfFiles: () -> Unit,
    hasImages: (String) -> Boolean,
    onShareImages: (ScanDoc) -> Unit,
    onAbout: () -> Unit,
    onSettings: () -> Unit,
    onOpen: (ScanDoc) -> Unit,
    onShare: (ScanDoc) -> Unit,
    onExport: (ScanDoc) -> Unit,
    onRename: (ScanDoc) -> Unit,
    onDelete: (ScanDoc) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(docs, query) {
        val q = query.trim()
        if (q.isEmpty()) docs else docs.filter { normalizeArabic(it.name).contains(normalizeArabic(q)) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { HomeHeader(onAbout = onAbout, onSettings = onSettings) }
            item { Hero() }
            item {
                TileGrid(
                    onScan = onScan,
                    onImportGallery = onImportGallery,
                    onFiles = onFiles,
                    onPdfFiles = onPdfFiles,
                    onScanCard = onScanCard
                )
            }
            item { FilesHeader(count = shown.size) }
            item { SearchField(query = query, onQueryChange = { query = it }) }

            if (docs.isEmpty()) {
                item { EmptyCard() }
            } else if (shown.isEmpty()) {
                item {
                    Text(
                        "مفيش ملف اسمه فيه «${query.trim()}»",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                items(shown, key = { it.id }) { doc ->
                    DocRow(
                        doc = doc,
                        hasImages = hasImages(doc.id),
                        onOpen = { onOpen(doc) },
                        onShare = { onShare(doc) },
                        onShareImages = { onShareImages(doc) },
                        onExport = { onExport(doc) },
                        onRename = { onRename(doc) },
                        onDelete = { onDelete(doc) }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "كل المسح بيتم على جهازك — مفيش رفع لأي سيرفر",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        AdBanner()
    }
}

@Composable
private fun SplashScreen() {
    val entrance = remember { Animatable(0.86f) }
    val fade = remember { Animatable(0f) }
    val sweep = remember { Animatable(0f) }
    val nameFade = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { entrance.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing)) }
        launch { fade.animateTo(1f, tween(durationMillis = 300)) }
        launch {
            kotlinx.coroutines.delay(320)
            sweep.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
        launch {
            kotlinx.coroutines.delay(400)
            nameFade.animateTo(1f, tween(durationMillis = 300))
        }
    }
    Box(
        modifier = Modifier.fillMaxSize().background(Brand),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .scale(entrance.value)
                    .alpha(fade.value)
                    .clip(RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.app_icon),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(132.dp)
                )
                // light sweep across the lens
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(46.dp)
                        .offset(x = ((sweep.value * 2f - 1f) * 150f).dp)
                        .graphicsLayer { rotationZ = 18f }
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0f),
                                    Color.White.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0f)
                                )
                            )
                        )
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "ماسح المستندات",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.alpha(nameFade.value)
            )
        }
    }
}

@Composable
private fun HomeHeader(onAbout: () -> Unit, onSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.app_icon),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(40.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    "Scan Photo Lite",
                    fontSize = 18.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    "ماسح المستندات",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Surface(shape = RoundedCornerShape(999.dp), color = Color(0xFFDFF3E4)) {
            Text(
                "Offline",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1B6B3A),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
        IconButton(onClick = onSettings) {
            Icon(
                Icons.Filled.Settings,
                contentDescription = "الإعدادات",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onAbout) {
            Icon(
                Icons.Filled.Info,
                contentDescription = "عن التطبيق",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Hero() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "امسح مستنداتك بسهولة",
            fontSize = 25.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "حوّل أوراقك إلى ملفات PDF بجودة عالية وفي ثوانٍ.",
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TileGrid(
    onScan: () -> Unit,
    onImportGallery: () -> Unit,
    onFiles: () -> Unit,
    onPdfFiles: () -> Unit,
    onScanCard: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(R.drawable.art_scan_document, "امسح مستند", Modifier.weight(1f), onScan)
            Tile(R.drawable.art_import_gallery, "استيراد صور", Modifier.weight(1f), onImportGallery)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(R.drawable.art_pdf_share, "ملفات PDF", Modifier.weight(1f), onPdfFiles)
            Tile(R.drawable.art_files_list, "ملفاتي", Modifier.weight(1f), onFiles)
        }
        Tile(
            art = R.drawable.art_capture_card,
            description = "تصوير بطاقة",
            modifier = Modifier.fillMaxWidth().height(136.dp),
            onClick = onScanCard
        )
    }
}

/** One home tile: the picture plus a short caption under it. */
@Composable
private fun Tile(art: Int, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .height(162.dp)
            .raised(RoundedCornerShape(22.dp), base = MaterialTheme.colorScheme.surface)
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() }
    ) {
        Image(
            painter = painterResource(art),
            contentDescription = description,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        Text(
            text = description,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)
        )
    }
}

@Composable
private fun FilesHeader(count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("ملفاتك", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
                text = if (count == 0) "مفيش ملفات" else "$count ملفات",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}


@Composable
private fun ScanningOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(R.drawable.art_scan_screen),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(172.dp).clip(RoundedCornerShape(18.dp))
                )
                Spacer(Modifier.height(14.dp))
                Text("جاري فتح الماسح…", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "صوّر الورقة، والجهاز هيقص الحواف ويحسّن الوضوح لوحده.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Reserved room for a 320x50 banner (AdMob later).
 * No SDK, no network, no ad call: it only keeps the space so the files list is never covered.
 */
@Composable
private fun AdBanner() {
    // المساحة محجوزة بنفس الارتفاع دايماً، والبانر بيتملي جوّاها لو الإعلان اتحمّل.
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().height(56.dp)
    ) {
        AdsBanner(modifier = Modifier.fillMaxWidth().height(56.dp))
    }
}

@Composable
private fun EmptyCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.art_empty_state),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(132.dp).clip(RoundedCornerShape(18.dp))
        )
        Spacer(Modifier.height(12.dp))
        Text("مفيش ملفات لسه", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "اضغط «امسح مستند جديد» وهتلاقي ملفاتك هنا.",
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DocRow(
    doc: ScanDoc,
    hasImages: Boolean,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onShareImages: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 46.dp, height = 56.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "PDF",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f).clickable { onOpen() }) {
                Text(
                    doc.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "${pages(doc.pageCount)} · ${formatSize(doc.sizeBytes)} · ${whenTime(doc.createdAt)}",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "خيارات",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("فتح") },
                        onClick = { menuOpen = false; onOpen() }
                    )
                    DropdownMenuItem(
                        text = { Text("مشاركة") },
                        leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                        onClick = { menuOpen = false; onShare() }
                    )
                    if (hasImages) {
                        DropdownMenuItem(
                            text = { Text("مشاركة كصور") },
                            onClick = { menuOpen = false; onShareImages() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("إعادة تسمية") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = { menuOpen = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("حفظ نسخة في التنزيلات") },
                        onClick = { menuOpen = false; onExport() }
                    )
                    DropdownMenuItem(
                        text = { Text("حذف", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultScreen(
    outcome: ScanOutcome,
    format: OutputFormat,
    onCancel: () -> Unit,
    onRotateCard: (Int, Int) -> Unit,
    onSave: (String, Boolean, Boolean) -> Unit,
    onPrint: (String) -> Unit
) {
    var name by remember { mutableStateOf(if (outcome.isCard) cardName() else defaultName()) }
    var keepCopy by remember { mutableStateOf(true) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCancel) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "رجوع")
            }
            Text(
                "المستند جاهز",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (outcome.isCard) {
                    // Both sides of the card, the size he can judge, each turnable on its own.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf("الوش" to 0, "الضهر" to 1).forEach { (label, index) ->
                            val preview = rememberPagePreview(outcome.pages.getOrNull(index))
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(116.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (preview != null) {
                                        Image(
                                            bitmap = preview,
                                            contentDescription = label,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            "بنجهّز المعاينة…",
                                            fontSize = 10.5.sp,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    IconButton(onClick = { onRotateCard(index, -1) }) {
                                        Text("↺", fontSize = 20.sp)
                                    }
                                    Text(
                                        label,
                                        fontSize = 11.5.sp,
                                        modifier = Modifier.padding(top = 12.dp)
                                    )
                                    IconButton(onClick = { onRotateCard(index, 1) }) {
                                        Text("↻", fontSize = 20.sp)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val preview = rememberPagePreview(outcome.pages.firstOrNull())
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (preview != null) {
                            Image(
                                bitmap = preview,
                                contentDescription = "الصفحة",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                "بنجهّز المعاينة…",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(pages(outcome.pageCount), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    savedLine(format, outcome.isCard),
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            "اسم الملف",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        Spacer(Modifier.height(16.dp))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(saveCopyTitle(format, outcome.isCard), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        saveCopyDetail(format, outcome.isCard),
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = keepCopy, onCheckedChange = { keepCopy = it })
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            "الملف بيتحفظ على جهازك — مفيش رفع لأي سيرفر",
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.weight(1f))

        Button(
            onClick = { onSave(name, keepCopy, false) },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text("حفظ", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { onSave(name, keepCopy, true) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("مشاركة", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { onPrint(name) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("طباعة", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun RenameDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعادة تسمية") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun rememberPagePreview(uri: android.net.Uri?): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            uri?.let { runCatching { PageEditor.load(context, it, 480)?.asImageBitmap() }.getOrNull() }
        }
    }
    return image
}

/** What the save will actually write, said plainly: the shape, then the format. */
private fun savedLine(format: OutputFormat, isCard: Boolean): String {
    val what = when (format) {
        OutputFormat.PDF -> "ملف PDF"
        OutputFormat.IMAGES -> "صور JPEG"
        OutputFormat.LONG -> "صورة واحدة طويلة"
    }
    val shape = if (isCard) "الوش والضهر في صورة واحدة" else "مقصوصة على الحدود وواضحة"
    return shape + " · " + what
}

/** The switch has to name the format it copies, because that is what lands in the folder. */
private fun saveCopyTitle(format: OutputFormat, isCard: Boolean): String = when (format) {
    OutputFormat.PDF -> "حفظ ملف PDF في التنزيلات"
    OutputFormat.IMAGES -> if (isCard) "حفظ صورة واحدة في المعرض" else "حفظ صور JPEG في المعرض"
    OutputFormat.LONG -> "حفظ صورة طويلة في التنزيلات"
}

private fun saveCopyDetail(format: OutputFormat, isCard: Boolean): String = when (format) {
    OutputFormat.PDF -> "ملف PDF في مجلد Scan Photo Lite"
    OutputFormat.IMAGES -> if (isCard) {
        "صورة واحدة فيها الوش والضهر، بحدود بيضا"
    } else {
        "صور JPEG تظهر في المعرض وتطبيق الملفات"
    }
    OutputFormat.LONG -> "صورة JPEG واحدة تظهر في المعرض"
}

private fun defaultName(): String = OutputMath.defaultName(Date())

private fun cardName(): String {
    val fmt = SimpleDateFormat("dd-MM-yyyy", Locale.US)
    return "بطاقة — " + fmt.format(Date())
}

private fun pages(count: Int): String = when {
    count <= 0 -> "صفحة واحدة"
    count == 1 -> "صفحة واحدة"
    count == 2 -> "صفحتان"
    count <= 10 -> "$count صفحات"
    else -> "$count صفحة"
}

private fun formatSize(bytes: Long): String {
    val kb = bytes / 1024.0
    return if (kb < 1000) {
        "${kb.toInt().coerceAtLeast(1)} ك.ب"
    } else {
        String.format(Locale.US, "%.1f", kb / 1024.0) + " م.ب"
    }
}

private fun whenTime(millis: Long): String {
    val fmt = SimpleDateFormat("dd-MM HH:mm", Locale.US)
    return fmt.format(Date(millis))
}

private const val SUPPORT_EMAIL = "support@scanphoto.app"
private const val PRIVACY_URL = "https://alim1ragab-coder.github.io/scanner-photo/privacy.html"
private const val PLAY_URL = "https://play.google.com/store/apps/details?id=com.ragab.scannerphoto"

/** يوحّد الألف والتاء المربوطة والتشكيل عشان البحث بالعربي يلاقي. */
private fun normalizeArabic(text: String): String {
    val out = StringBuilder()
    for (ch in text) {
        when (ch) {
            'أ', 'إ', 'آ', 'ٱ' -> out.append('ا')
            'ى' -> out.append('ي')
            'ة' -> out.append('ه')
            'ؤ' -> out.append('و')
            'ئ' -> out.append('ي')
            in '\u064B'..'\u0652' -> Unit
            'ـ' -> Unit
            else -> out.append(ch)
        }
    }
    return out.toString().lowercase()
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = {
            Text("دوّر على ملف بالاسم", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        leadingIcon = {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        shape = RoundedCornerShape(14.dp),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
    )
}

@Composable
private fun SettingsScreen(onBack: () -> Unit, onAbout: () -> Unit) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 18.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.Filled.ArrowBack,
                    contentDescription = "رجوع",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("الإعدادات", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SettingsRow(
                    title = "عن التطبيق",
                    subtitle = "ماسح مستندات عربي بيشتغل على جهازك",
                    icon = Icons.Filled.Info,
                    onClick = onAbout
                )
            }
            item {
                SettingsRow(
                    title = "الإصدار",
                    subtitle = versionName(),
                    icon = Icons.Filled.Settings,
                    onClick = null
                )
            }
            item {
                SettingsRow(
                    title = "سياسة الخصوصية",
                    subtitle = "بتتفتح في المتصفح",
                    icon = Icons.Filled.Lock,
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)))
                        }
                    }
                )
            }
            item {
                SettingsRow(
                    title = "شارك التطبيق",
                    subtitle = "ابعت اللينك لأي حد",
                    icon = Icons.Filled.Share,
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Scan Photo Lite — ماسح مستندات: $PLAY_URL")
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, "شارك التطبيق")) }
                    }
                )
            }
            item {
                SettingsRow(
                    title = "قيّم التطبيق",
                    subtitle = "تقييمك بيفرق",
                    icon = Icons.Filled.Star,
                    onClick = {
                        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.ragab.scannerphoto"))
                        try {
                            context.startActivity(market)
                        } catch (missing: ActivityNotFoundException) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_URL))) }
                        }
                    }
                )
            }
            item {
                SettingsRow(
                    title = "تواصل معنا",
                    subtitle = SUPPORT_EMAIL,
                    icon = Icons.Filled.Email,
                    onClick = {
                        val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL")).apply {
                            putExtra(Intent.EXTRA_SUBJECT, "Scan Photo Lite ${versionName()}")
                        }
                        runCatching { context.startActivity(mail) }
                    }
                )
            }
            item {
                Text(
                    "كل المسح والمعالجة بيتموا على جهازك، ومفيش رفع لأي سيرفر.\n" +
                        "الإعلان الوحيد في التطبيق بانر صغير تحت الصفحة الرئيسية.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onClick != null) {
                Icon(
                    Icons.Filled.KeyboardArrowLeft,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun versionName(): String = com.ragab.scannerphoto.BuildConfig.VERSION_NAME


/** The four tabs under every screen: home, files, every tool, and the profile. */
@Composable
private fun BottomTabs(current: String, onSelect: (String) -> Unit) {
    val items = listOf(
        Triple("home", "الرئيسية", "home"),
        Triple("home", "الملفات", "files"),
        Triple("tools", "جميع الأدوات", "tools"),
        Triple("library", "الصور المحفوظة", "library")
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { (target, label, glyph) ->
                val active = current == glyph
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(target) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val tint = if (active) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                    Canvas(Modifier.size(22.dp)) { drawTabGlyph(glyph, tint) }
                    Text(
                        text = label,
                        fontSize = 10.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTabGlyph(kind: String, tint: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.10f)
    when (kind) {
        "home" -> {
            val roof = Path().apply {
                moveTo(w * 0.10f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.14f)
                lineTo(w * 0.90f, h * 0.50f)
            }
            drawPath(roof, tint, style = stroke)
            drawRoundRect(
                tint,
                topLeft = Offset(w * 0.22f, h * 0.46f),
                size = Size(w * 0.56f, h * 0.40f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.06f),
                style = stroke
            )
        }
        "files" -> {
            drawRoundRect(
                tint,
                topLeft = Offset(w * 0.10f, h * 0.26f),
                size = Size(w * 0.80f, h * 0.54f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.08f),
                style = stroke
            )
            drawLine(tint, Offset(w * 0.10f, h * 0.38f), Offset(w * 0.90f, h * 0.38f), w * 0.09f)
        }
        "tools" -> {
            val box = w * 0.34f
            listOf(0.10f to 0.10f, 0.56f to 0.10f, 0.10f to 0.56f, 0.56f to 0.56f).forEach { (x, y) ->
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * x, h * y),
                    size = Size(box, box),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.07f),
                    style = stroke
                )
            }
        }
        else -> {
            drawCircle(tint, radius = w * 0.17f, center = Offset(w * 0.5f, h * 0.32f), style = stroke)
            val body = Path().apply {
                moveTo(w * 0.18f, h * 0.88f)
                cubicTo(w * 0.18f, h * 0.60f, w * 0.82f, h * 0.60f, w * 0.82f, h * 0.88f)
            }
            drawPath(body, tint, style = stroke)
        }
    }
}

/** The finished card page, both sides on one sheet, shown before the output choice. */
@Composable
private fun CardPreviewDialog(
    front: PageEdit?,
    back: PageEdit?,
    onDone: () -> Unit,
    onRetake: () -> Unit
) {
    val context = LocalContext.current
    val frontImage by produceState<ImageBitmap?>(null, front) {
        value = withContext(Dispatchers.IO) {
            front?.let { PageEditor.render(context, it)?.asImageBitmap() }
        }
    }
    val backImage by produceState<ImageBitmap?>(null, back) {
        value = withContext(Dispatchers.IO) {
            back?.let { PageEditor.render(context, it)?.asImageBitmap() }
        }
    }

    AlertDialog(
        onDismissRequest = { },
        title = { Text("الصفحة النهائية") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    listOf(frontImage to "الوش", backImage to "الضهر").forEach { (image, label) ->
                        if (image != null) {
                            Image(
                                bitmap = image,
                                contentDescription = label,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .padding(vertical = 4.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "الوش فوق والضهر تحت، على صفحة واحدة.",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onDone() }) { Text("كمّل") }
        },
        dismissButton = {
            TextButton(onClick = { onRetake() }) { Text("صوّر الضهر تاني") }
        }
    )
}

/** What the save did: whether the scan was kept, and where a visible copy landed. */
private class SaveOutcome(val ok: Boolean, val where: String?)

/** What the current choices will produce, in one line, for the title of the output dialog. */
private fun outcomeLine(format: OutputFormat, quality: OutputQuality, pageSize: PdfPageSize): String =
    when (format) {
        OutputFormat.PDF -> "ملف PDF · جودة ${quality.label} · ورق ${pageSize.label}"
        OutputFormat.IMAGES -> "صور JPEG · جودة ${quality.label}"
        OutputFormat.LONG -> "صورة واحدة طويلة · جودة ${quality.label}"
    }
