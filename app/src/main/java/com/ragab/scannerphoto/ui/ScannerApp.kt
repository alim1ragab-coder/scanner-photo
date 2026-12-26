package com.ragab.scannerphoto.ui

import android.net.Uri
import android.content.Intent
import android.content.ActivityNotFoundException
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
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
    val pages: List<Uri>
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
    onQualityChange: (OutputQuality) -> Unit,
    onPageSizeChange: (PdfPageSize) -> Unit,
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
    onOutcomeHandled: () -> Unit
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
    var tab by remember { mutableStateOf("home") }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1450)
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

    var outputFormat by remember { mutableStateOf(OutputFormat.PDF) }
    var showFormatChooser by remember { mutableStateOf(false) }

    fun saveScan(scan: ScanOutcome, rawName: String, keepCopy: Boolean, shareAfter: Boolean) {
        val id = store.newId()
        val file = store.fileFor(id)
        val copied = try {
            scan.file.inputStream().use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            scan.file.delete()
            file.exists() && file.length() > 0L
        } catch (t: Throwable) {
            false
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
        if (!copied) {
            file.delete()
            notify("مقدرناش نحفظ الملف. جرّب تاني.")
            return
        }
        val fullName = Exporter.sanitize(rawName)
        val displayName = Exporter.stripPdf(fullName)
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

        scope.launch {
            if (keepCopy) {
                val where = withContext(Dispatchers.IO) {
                    when (outputFormat) {
                        OutputFormat.PDF ->
                            if (Exporter.exportToDownloads(context, file, fullName)) "Download/${Exporter.FOLDER}" else null

                        OutputFormat.IMAGES -> {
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

                        OutputFormat.LONG -> {
                            val bitmaps = scan.pages.mapNotNull { uri ->
                                uri.path?.let { path -> android.graphics.BitmapFactory.decodeFile(path) }
                            }
                            val merged = PageEditor.mergeLong(bitmaps)
                            bitmaps.forEach { it.recycle() }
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
                }
                if (where == null) {
                    notify("اتحفظ جوه التطبيق، بس مش قدرنا ننسخه في مجلد ${Exporter.FOLDER}.")
                } else {
                    notify("اتحفظ في $where")
                }
            }

            suspend fun shareCurrent() {
                when (outputFormat) {
                    OutputFormat.PDF -> Exporter.sharePdf(context, file, fullName)
                    OutputFormat.IMAGES -> {
                        val images = store.imagesFor(id)
                        if (images.isNotEmpty()) Exporter.shareImages(context, images, displayName)
                        else Exporter.sharePdf(context, file, fullName)
                    }
                    OutputFormat.LONG -> {
                        val longFile = withContext(Dispatchers.IO) {
                            val bitmaps = store.imagesFor(id).mapNotNull { f ->
                                android.graphics.BitmapFactory.decodeFile(f.absolutePath)
                            }
                            val merged = PageEditor.mergeLong(bitmaps)
                            bitmaps.forEach { it.recycle() }
                            if (merged == null) null else {
                                val out = File(context.cacheDir, "long-${System.currentTimeMillis()}.jpg")
                                val ok = PageEditor.saveJpeg(merged, out, 92)
                                merged.recycle()
                                if (ok) out else null
                            }
                        }
                        if (longFile != null) Exporter.shareImages(context, listOf(longFile), displayName)
                        else Exporter.sharePdf(context, file, fullName)
                    }
                }
            }

            if (shareAfter) {
                shareCurrent()
            } else {
                val answer = snackbar.showSnackbar(
                    message = "تم حفظ «$displayName»",
                    actionLabel = "مشاركة",
                    withDismissAction = false,
                    duration = SnackbarDuration.Long
                )
                if (answer == SnackbarResult.ActionPerformed) {
                    shareCurrent()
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
            if (cameraOpen) {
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
                    onDone = { if (reviewDoneGate()) showFormatChooser = true }
                )
            } else if (scan != null) {
                ResultScreen(
                    outcome = scan,
                    outputFormat = outputFormat,
                    onCancel = onOutcomeHandled,
                    onSave = { name, keepCopy, shareAfter ->
                        saveScan(scan, name, keepCopy, shareAfter)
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
                    onOpen = { doc ->
                        if (!Exporter.openPdf(context, store.fileFor(doc.id))) {
                            notify("مفيش تطبيق على الجهاز بيفتح PDF.")
                        }
                    },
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
                            ToolAction.PDF_TO_IMAGES -> {
                                outputFormat = OutputFormat.IMAGES
                                onPdfFiles()
                            }
                            ToolAction.PDF_TO_LONG -> {
                                outputFormat = OutputFormat.LONG
                                onPdfFiles()
                            }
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
                    onFiles = {
                        tab = "library"
                        screen = "library"
                        onFiles()
                    },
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
                    onOpen = { doc ->
                        if (!Exporter.openPdf(context, store.fileFor(doc.id))) {
                            notify("مفيش تطبيق على الجهاز بيفتح PDF.")
                        }
                    },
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
                TextButton(onClick = { onCardBoth() }) { Text("الوش والضهر") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onCardFrontOnly()
                        showFormatChooser = true
                    }
                ) { Text("الوش بس") }
            }
        )
    }

    if (cardPreview) {
        CardPreviewDialog(
            front = cardFrontPage,
            back = cardBackPage,
            onDone = {
                onCardPreviewDone()
                showFormatChooser = true
            },
            onRetake = { onCardBoth() }
        )
    }

    if (showFormatChooser) {
            AlertDialog(
                onDismissRequest = { showFormatChooser = false },
                title = { Text("تحب الملف يطلع إيه؟") },
                text = {
                    Column {
                        OutputFormat.values().forEach { format ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        outputFormat = format
                                        showFormatChooser = false
                                        runCatching { onReviewDone() }.onFailure {
                                            notify("حصلت مشكلة وإحنا بنجهّز الملف. جرّب تاني.")
                                        }
                                    }
                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    format.label,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    format.hint,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("الجودة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutputQuality.values().forEach { option ->
                                Pill(option.label, quality == option) { onQualityChange(option) }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("مقاس الصفحة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PdfPageSize.values().forEach { option ->
                                Pill(option.label, pageSize == option) { onPageSizeChange(option) }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showFormatChooser = false }) { Text("إلغاء") }
                }
            )
        }

    renameTarget?.let { target ->
        RenameDialog(
            initial = target.name,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                val clean = Exporter.stripPdf(Exporter.sanitize(newName))
                store.rename(target.id, clean)
                version++
                renameTarget = null
                notify("اتغيّر الاسم لـ «$clean»")
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف الملف؟") },
            text = {
                Text(
                    "هيتحذف «${target.name}» وصوره من التطبيق نهائيًا. متأكد؟",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        store.delete(target.id)
                        version++
                        deleteTarget = null
                        notify("اتحذف الملف")
                    }
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("إلغاء") }
            }
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.app_icon),
                        contentDescription = null,
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Scan Photo Lite", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "الإصدار ${versionName()}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                Text(
                    "ماسح مستندات عربي سريع بيشتغل بالكامل على جهازك بدون حسابات وبدون رفع لأي سيرفر.\n\n" +
                        "صوّر المستندات والبطاقات، عدّل الأركان، طبّق الفلاتر، واحفظ أو شارك كـ PDF أو صور.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text("تمام") }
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
    val entrance = remember { Animatable(0.84f) }
    val fade = remember { Animatable(0f) }
    val nameFade = remember { Animatable(0f) }
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "splashScan")
    val beam by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "beam"
    )
    LaunchedEffect(Unit) {
        launch { entrance.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing)) }
        launch { fade.animateTo(1f, tween(durationMillis = 320)) }
        launch {
            kotlinx.coroutines.delay(340)
            nameFade.animateTo(1f, tween(durationMillis = 340))
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Brand, BrandDeep))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .scale(entrance.value)
                    .alpha(fade.value)
                    .shadow(18.dp, RoundedCornerShape(30.dp), ambientColor = Color.Black.copy(alpha = 0.35f))
                    .clip(RoundedCornerShape(30.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.app_icon),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val y = size.height * beam
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF19C6A8).copy(alpha = 0f),
                                Color(0xFF19C6A8).copy(alpha = 0.30f),
                                Color(0xFF19C6A8).copy(alpha = 0f)
                            ),
                            startY = (y - 34f).coerceAtLeast(0f),
                            endY = (y + 34f).coerceAtMost(size.height)
                        )
                    )
                    drawLine(
                        color = Color(0xFF5CF6DF),
                        start = Offset(size.width * 0.10f, y),
                        end = Offset(size.width * 0.90f, y),
                        strokeWidth = 5f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "Scan Photo Lite",
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                modifier = Modifier.alpha(nameFade.value)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "ماسح المستندات الذكي",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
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
                    .shadow(6.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.app_icon),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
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
private fun AnimatedScannerBanner() {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "heroScanner")
    val progress by transition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "scanLine"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(22.dp), ambientColor = Brand.copy(alpha = 0.25f))
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(BrandDeep, Brand)))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(64.dp, 74.dp)) {
            val pad = 8f
            val docLeft = pad + 4f
            val docTop = pad + 2f
            val docW = size.width - (pad + 4f) * 2f
            val docH = size.height - (pad + 2f) * 2f

            // White document sheet
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(docLeft, docTop),
                size = Size(docW, docH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
            )
            // Subtle simulated document lines
            val lineColor = Color(0xFFDCD3CF)
            listOf(0.24f, 0.40f, 0.56f, 0.72f).forEachIndexed { idx, frac ->
                val endFrac = if (idx == 3) 0.58f else 0.80f
                drawLine(
                    color = lineColor,
                    start = Offset(docLeft + docW * 0.20f, docTop + docH * frac),
                    end = Offset(docLeft + docW * endFrac, docTop + docH * frac),
                    strokeWidth = 4f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            }
            // Corner viewfinder brackets (pulsing)
            val bCol = Color(0xFF5CF6DF).copy(alpha = pulse)
            val bLen = 12f
            val bw = 3.5f
            val r = docLeft + docW + 6f
            val l = docLeft - 6f
            val t = docTop - 6f
            val b = docTop + docH + 6f
            // TL
            drawLine(bCol, Offset(l, t), Offset(l + bLen, t), bw, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(bCol, Offset(l, t), Offset(l, t + bLen), bw, androidx.compose.ui.graphics.StrokeCap.Round)
            // TR
            drawLine(bCol, Offset(r, t), Offset(r - bLen, t), bw, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(bCol, Offset(r, t), Offset(r, t + bLen), bw, androidx.compose.ui.graphics.StrokeCap.Round)
            // BL
            drawLine(bCol, Offset(l, b), Offset(l + bLen, b), bw, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(bCol, Offset(l, b), Offset(l, b - bLen), bw, androidx.compose.ui.graphics.StrokeCap.Round)
            // BR
            drawLine(bCol, Offset(r, b), Offset(r - bLen, b), bw, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(bCol, Offset(r, b), Offset(r, b - bLen), bw, androidx.compose.ui.graphics.StrokeCap.Round)

            // Moving glowing laser line
            val ly = docTop + docH * progress
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF19C6A8).copy(alpha = 0f),
                        Color(0xFF19C6A8).copy(alpha = 0.35f),
                        Color(0xFF19C6A8).copy(alpha = 0f)
                    ),
                    startY = (ly - 14f).coerceAtLeast(docTop),
                    endY = (ly + 14f).coerceAtMost(docTop + docH)
                ),
                topLeft = Offset(docLeft, (ly - 14f).coerceAtLeast(docTop)),
                size = Size(docW, 28f.coerceAtMost(docH))
            )
            drawLine(
                color = Color(0xFF5CF6DF),
                start = Offset(docLeft - 3f, ly),
                end = Offset(docLeft + docW + 3f, ly),
                strokeWidth = 3.5f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "امسح مستنداتك بسهولة",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "حوّل أوراقك وبطاقاتك إلى PDF أو صور واضحة في ثوانٍ وبدون إنترنت.",
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = Color.White.copy(alpha = 0.88f)
            )
        }
    }
}

@Composable
private fun Hero() {
    AnimatedScannerBanner()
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
    outputFormat: OutputFormat,
    onCancel: () -> Unit,
    onSave: (String, Boolean, Boolean) -> Unit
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
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (outcome.isCard) {
                    Image(
                        painter = painterResource(R.drawable.art_card_front),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 76.dp, height = 98.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(width = 76.dp, height = 98.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            outputFormat.label,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(pages(outcome.pageCount), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(7.dp))
                    Text(
                        "اتحسّنت واتقصّت · ${outputFormat.label}",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                    Text("حفظ نسخة في التنزيلات", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "تظهر في تطبيق الملفات وعلى واتساب",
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


/** The three tabs under every screen: home, every tool, and the saved-images library. */
@Composable
private fun BottomTabs(current: String, onSelect: (String) -> Unit) {
    val items = listOf(
        Triple("home", "الرئيسية", "home"),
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
            // Photo/library stack icon
            drawRoundRect(
                tint,
                topLeft = Offset(w * 0.12f, h * 0.24f),
                size = Size(w * 0.76f, h * 0.60f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.10f),
                style = stroke
            )
            drawCircle(tint, radius = w * 0.075f, center = Offset(w * 0.34f, h * 0.44f))
            val mountain = Path().apply {
                moveTo(w * 0.18f, h * 0.74f)
                lineTo(w * 0.42f, h * 0.54f)
                lineTo(w * 0.58f, h * 0.68f)
                lineTo(w * 0.70f, h * 0.56f)
                lineTo(w * 0.82f, h * 0.74f)
            }
            drawPath(mountain, tint, style = stroke)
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
