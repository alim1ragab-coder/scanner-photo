@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.ragab.scannerphoto.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.ragab.scannerphoto.data.PageOrder
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * The review step for imported photos: see the page, drag the four corners onto the paper,
 * pick a filter, then export. Same destination as a scan (name → save → share).
 */
private const val CARD_ASPECT = 1.585f

/** What shape the tool expects: an ID card, or anything sane for a page. */
private fun aspectFor(page: PageEdit): Float = if (page.card) CARD_ASPECT else 0f

private enum class ReviewStep { FILTER, CROP }

@Composable
fun ReviewScreen(
    pages: List<PageEdit>,
    busy: Boolean,
    onPagesChange: (List<PageEdit>) -> Unit,
    onCancel: () -> Unit,
    onAddMore: () -> Unit,
    onShootMore: () -> Unit,
    onDone: () -> Unit,
    settingsLine: String = "",
    onEditSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(0) }
    val safeIndex = index.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val page = pages.getOrNull(safeIndex)
    // Start on CROP so the user always sees and adjusts the paper/photo boundaries first,
    // then moves straight to the full-screen FILTER preview -> Next (front/both or save).
    var step by remember { mutableStateOf(ReviewStep.CROP) }
    var adjustOpen by remember { mutableStateOf(false) }
    // A file we cannot decode at all: the screen says so instead of spinning forever.
    var unreadable by remember { mutableStateOf(false) }

    // The crop step draws the uncropped page, so a drag must not re-render anything: the quad
    // is deliberately not a key here. Only the filter step renders the cropped result.
    val base by produceState<android.graphics.Bitmap?>(
        null,
        step,
        page?.uri,
        page?.rotation,
        page?.filter,
        if (step == ReviewStep.FILTER) page?.quad?.contentHashCode() else 0
    ) {
        val current = page
        if (current == null) {
            value = null
            return@produceState
        }
        val bitmap = withContext(Dispatchers.IO) {
            if (step == ReviewStep.CROP) {
                PageEditor.previewBase(context, current)
            } else {
                PageEditor.previewCropped(context, current)
            }
        }
        unreadable = bitmap == null && !withContext(Dispatchers.IO) {
            PageEditor.isReadable(context, current.uri)
        }
        value = bitmap
    }
    val preview by produceState<ImageBitmap?>(null, base, page?.brightness, page?.contrast, page?.sharpen) {
        val bitmap = base
        value = when {
            bitmap == null -> null
            page == null -> bitmap.asImageBitmap()
            else -> withContext(Dispatchers.IO) {
                PageEditor.adjust(bitmap, page.brightness, page.contrast, page.sharpen).asImageBitmap()
            }
        }
    }

    val latestPages by rememberUpdatedState(pages)
    val latestPagesChange by rememberUpdatedState(onPagesChange)
    var detecting by remember { mutableStateOf(false) }
    LaunchedEffect(page?.id, page?.rotation) {
        val current = page ?: return@LaunchedEffect
        if (!current.hasInitialQuad()) return@LaunchedEffect
        detecting = true
        val detected = withContext(Dispatchers.IO) {
            PageEditor.detectQuad(context, current.uri, current.rotation, aspectFor(current))
        }
        detecting = false
        if (detected != null) {
            latestPagesChange(
                latestPages.map {
                    if (it.id == current.id && it.hasInitialQuad()) it.with(quad = detected) else it
                }
            )
        }
    }

    fun replace(next: PageEdit) {
        onPagesChange(pages.toMutableList().also { it[safeIndex] = next })
    }

    /** Moves a page to another slot. The list order is the export order, so this is the document. */
    fun movePage(from: Int, to: Int) {
        if (from == to || from !in pages.indices || to !in pages.indices) return
        onPagesChange(PageOrder.moved(pages.size, from, to).map { pages[it] })
        index = to
    }

    val scope = rememberCoroutineScope()
    var cropHint by remember { mutableStateOf<String?>(null) }

    fun rotatePage(deltaTurns: Int) {
        page?.let { current ->
            val next = ((current.rotation + deltaTurns) % 4 + 4) % 4
            // The frame turns with the picture, or the corners end up over something he never
            // framed. The quad lives in the picture's own normalised space, so it is the same
            // quarter-turn either way.
            replace(
                current.with(
                    rotation = next,
                    quad = QuadMath.rotated(current.quad, deltaTurns)
                )
            )
        }
    }

    fun fullCrop() {
        page?.let { replace(it.with(quad = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f))) }
        cropHint = null
    }

    fun autoCrop() {
        val current = page ?: return
        scope.launch {
            detecting = true
            cropHint = "بندوّر على حدود الورقة…"
            val detected = withContext(Dispatchers.IO) {
                PageEditor.detectQuad(context, current.uri, current.rotation, aspectFor(current))
            }
            detecting = false
            if (detected != null) {
                replace(current.with(quad = detected))
                cropHint = null
            } else {
                cropHint = "معرفناش نلاقي حدود واضحة. اسحب الأركان بنفسك."
            }
        }
    }

    // ---- STEP: CROP (dedicated full-screen edge adjustment like CamScanner) ----
    if (step == ReviewStep.CROP) {
        Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0B1418))) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 14.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCancel) {
                    Icon(Icons.Filled.Close, contentDescription = "إلغاء", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("حدد حدود الصورة", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text(
                        (if (detecting) "بندوّر على الحدود…" else cropHint ?: "اسحب الأركان على حدود الورقة أو الصورة"),
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            ForceLtr {
            CropCanvas(
                preview = preview,
                pageKey = page?.id ?: "",
                quad = page?.quad ?: PageEdit.initialQuad(),
                unreadable = unreadable,
                modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp),
                onQuadChange = { quad -> page?.let { replace(it.with(quad = quad)) } }
            )
            }

            PageStrip(
                pages = pages,
                index = safeIndex,
                onSelect = { index = it },
                onMove = { from, to -> movePage(from, to) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF15252C))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CropBarItem("↺", "يسار") { rotatePage(-1) }
                CropBarItem("↻", "يمين") { rotatePage(1) }
                CropBarItem("⛶", "تلقائي") { autoCrop() }
                CropBarItem("▣", "كامل") { fullCrop() }
                // A labelled primary action: he should never have to guess that a tick means
                // "next", and it must not look disabled while it is the only way forward.
                Surface(
                    shape = RoundedCornerShape(23.dp),
                    color = Color(0xFF19C6A8),
                    modifier = Modifier
                        .height(46.dp)
                        .clickable(enabled = !busy) { step = ReviewStep.FILTER }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color(0xFF062A2E),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "التالي",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF062A2E)
                        )
                    }
                }
            }
        }
        return
    }

    // ---- STEP: FILTER & FULL-SCREEN PREVIEW (clean CamScanner view) ----
    val mode = page?.filter?.mode ?: PageMode.PHOTO

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0B1418))) {
        // Minimal floating-style top bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { step = ReviewStep.CROP }) {
                Icon(Icons.Filled.Close, contentDescription = "رجوع للقص", tint = Color.White)
            }
            if (pages.size > 1) {
                Text(
                    "${safeIndex + 1} / ${pages.size}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
            Spacer(Modifier.weight(1f))
            // Compact actions tucked neatly out of the way of the photo
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.12f),
                modifier = Modifier.clickable { step = ReviewStep.CROP }
            ) {
                Text(
                    "قص",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.width(6.dp))
            IconButton(onClick = { rotatePage(1) }, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "تدوير",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = { adjustOpen = !adjustOpen }, modifier = Modifier.size(36.dp)) {
                Text(
                    "☀",
                    fontSize = 16.sp,
                    color = if (adjustOpen) Color(0xFF3FD6C3) else Color.White
                )
            }
            if (page != null && page.card.not()) {
                IconButton(onClick = onShootMore, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = "إضافة صفحة",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            if (pages.size > 1) {
                IconButton(
                    onClick = {
                        val next = pages.toMutableList().also { it.removeAt(safeIndex) }
                        index = safeIndex.coerceAtMost(next.lastIndex)
                        onPagesChange(next)
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "حذف الصفحة",
                        tint = Color(0xFFF28B82),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Full-screen clean photo canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            val image = preview
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = "معاينة الصورة",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                )
            } else if (unreadable) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    Text(
                        "مش قادرين نفتح الصورة دي",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "الملف تالف أو مش صورة. احذف الصفحة وجرّب صورة تانية.",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.75f),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = Color(0xFF3FD6C3),
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("بنجهّز الصورة…", fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Sleek bottom filter dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(top = 12.dp, bottom = 14.dp)
        ) {
            // Optional compact manual adjustment sliders
            if (adjustOpen && page != null) {
                AdjustSlider(
                    label = "الإضاءة",
                    value = page.brightness,
                    onChange = { v -> replace(page.with(brightness = v)) }
                )
                AdjustSlider(
                    label = "التباين",
                    value = page.contrast,
                    onChange = { v -> replace(page.with(contrast = v)) }
                )
                AdjustSlider(
                    label = "الحدة",
                    value = page.sharpen,
                    range = 0f..1f,
                    onChange = { v -> replace(page.with(sharpen = v)) }
                )
                Spacer(Modifier.height(4.dp))
            }

            // Photo mode FIRST, Document second
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModePill(
                    label = "صورة",
                    selected = mode == PageMode.PHOTO,
                    onClick = {
                        page?.let { p ->
                            if (p.filter.mode != PageMode.PHOTO) {
                                replace(p.with(filter = PageFilter.firstOf(PageMode.PHOTO)))
                            }
                        }
                    }
                )
                Spacer(Modifier.width(8.dp))
                ModePill(
                    label = "مستند",
                    selected = mode == PageMode.DOCUMENT,
                    onClick = {
                        page?.let { p ->
                            if (p.filter.mode != PageMode.DOCUMENT) {
                                replace(p.with(filter = PageFilter.firstOf(PageMode.DOCUMENT)))
                            }
                        }
                    }
                )
                Spacer(Modifier.weight(1f))
                if (pages.size > 1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            enabled = safeIndex > 0,
                            onClick = { index = safeIndex - 1 },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "السابقة", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            enabled = safeIndex < pages.lastIndex,
                            onClick = { index = safeIndex + 1 },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "التالية", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Clean horizontal filters strip
            // Every filter is visible at once: wrapped, not scrolled. A chip cut off at the
            // screen edge reads as a broken control, and in Arabic the rest of the row is off to
            // the left where he has no reason to look for it.
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PageFilter.ordered(mode).forEach { item ->
                    FilterChip(
                        selected = page?.filter == item,
                        onClick = { page?.let { replace(it.with(filter = item)) } },
                        label = { Text(item.label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = onDone,
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(52.dp)
                    .raised(RoundedCornerShape(16.dp), base = MaterialTheme.colorScheme.primary, elevation = 6.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent
                )
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    if (busy) "بنجهّز الملف…" else "التالي",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            // The settings are shown, not asked. «التالي» saves with these; whoever wants
            // something else opens the editor here and never sees a dialog otherwise.
            TextButton(
                onClick = onEditSettings,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "تعديل الإعدادات",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        settingsLine,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ModePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun AdjustSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float> = -1f..1f,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(46.dp)
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f).height(26.dp)
        )
        Text(
            when {
                range.start == 0f -> "${(value * 100).roundToInt()}%"
                value == 0f -> "٠"
                value > 0f -> "+${(value * 100).roundToInt()}"
                else -> "${(value * 100).roundToInt()}"
            },
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(38.dp),
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun AddTile(label: String, enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .size(width = 54.dp, height = 68.dp)
            .clickable(enabled = enabled) { onClick() }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            content()
            Spacer(Modifier.height(2.dp))
            Text(label, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val THUMB_W = 54.dp
private val THUMB_GAP = 8.dp

/**
 * The page strip: every page of the document in the order it will be exported. Tap a page to
 * work on it; hold a page and slide it to put it somewhere else. The number at the end is how
 * many pages there are, and it follows the app's direction, so in Arabic page one sits on the
 * right exactly like the «السابقة» arrow above it.
 */
@Composable
private fun PageStrip(
    pages: List<PageEdit>,
    index: Int,
    onSelect: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val slotWidth = with(density) { (THUMB_W + THUMB_GAP).toPx() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var dragging by remember { mutableIntStateOf(-1) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    val count = pages.size
    val state = rememberLazyListState()

    // Keep the page being edited in view when the arrows in the header change it.
    LaunchedEffect(index, count) {
        if (index in 0 until count) state.animateScrollToItem(index)
    }

    LazyRow(
        modifier = modifier,
        state = state,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(THUMB_GAP),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(pages, key = { _, page -> page.id }) { i, page ->
            val lifted = i == dragging
            Box(
                modifier = Modifier
                    .offset { IntOffset(if (lifted) offsetX.roundToInt() else 0, 0) }
                    .pointerInput(page.id, count) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                dragging = i
                                offsetX = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                offsetX += dragAmount.x
                            },
                            onDragEnd = {
                                val from = dragging
                                val steps = (offsetX / slotWidth).roundToInt() * (if (rtl) -1 else 1)
                                dragging = -1
                                offsetX = 0f
                                if (from >= 0) {
                                    val to = (from + steps).coerceIn(0, (count - 1).coerceAtLeast(0))
                                    if (to != from) onMove(from, to)
                                }
                            },
                            onDragCancel = {
                                dragging = -1
                                offsetX = 0f
                            }
                        )
                    }
            ) {
                PageThumb(page = page, selected = i == index, onClick = { onSelect(i) })
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.10f)
            ) {
                Text(
                    "$count",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun PageThumb(
    page: PageEdit,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, page.uri, page.rotation, page.filter) {
        value = withContext(Dispatchers.IO) {
            PageEditor.previewBase(context, page, 220)?.asImageBitmap()
        }
    }
    val border = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    Box(
        modifier = modifier
            .size(width = 54.dp, height = 68.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(2.dp, border, RoundedCornerShape(10.dp))
            .clickable { onClick() }
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * The page with four draggable corners on it. The corners are what the export uses to
 * straighten the page; the picture itself is not re-rendered while you drag.
 *
 * The picture sits in its own clipped box, but the corner handles are drawn on a layer above
 * that clip: a handle centred on the page edge is then never cut off by the rounded corner,
 * which is what made the handles invisible before.
 */
@Composable
private fun CropCanvas(
    preview: ImageBitmap?,
    pageKey: Any,
    quad: FloatArray,
    unreadable: Boolean = false,
    modifier: Modifier = Modifier,
    onQuadChange: (FloatArray) -> Unit
) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val handleSize = with(density) { 11.dp.toPx() }
    val touchRadius = with(density) { 30.dp.toPx() }
    val loupeRadius = with(density) { 55.dp.toPx() }
    val lineWidth = with(density) { 2.dp.toPx() }
    val teal = Color(0xFF19C6A8)

    val bitmapW = preview?.width ?: 1
    val bitmapH = preview?.height ?: 1

    // A different page starts from the whole picture, not from the last page's zoom and pan.
    var zoom by remember(pageKey, preview) { mutableFloatStateOf(1f) }
    var pan by remember(pageKey, preview) { mutableStateOf(Offset.Zero) }

    /**
     * The mapping for the state as it is at this moment. Drawing, hit-testing, the drag and the
     * magnifier all ask for it here, so none of them can keep using a mapping - or a fit rect -
     * from an earlier frame.
     */
    fun cropMapping(): CropMapping = CropMapping(
        boxWidth = box.width.toFloat(),
        boxHeight = box.height.toFloat(),
        bitmapWidth = bitmapW,
        bitmapHeight = bitmapH,
        zoom = zoom,
        panX = pan.x,
        panY = pan.y
    )

    val mapping = cropMapping()
    val fitW = mapping.fitWidth
    val fitH = mapping.fitHeight
    val left = mapping.left
    val top = mapping.top
    val centerX = box.width / 2f
    val centerY = box.height / 2f

    fun screenX(imageX: Float) = mapping.screenX(imageX)
    fun screenY(imageY: Float) = mapping.screenY(imageY)
    fun imageX(screen: Float) = mapping.imageX(screen)
    fun imageY(screen: Float) = mapping.imageY(screen)
    fun handleX(i: Int) = CropMapping.handleX(mapping, quad, i)
    fun handleY(i: Int) = CropMapping.handleY(mapping, quad, i)

    fun clampPan() {
        val maxX = (box.width * (zoom - 1f)) / 2f
        val maxY = (box.height * (zoom - 1f)) / 2f
        pan = Offset(pan.x.coerceIn(-maxX, maxX), pan.y.coerceIn(-maxY, maxY))
    }

    val latestQuad by rememberUpdatedState(quad)
    val latestChange by rememberUpdatedState(onQuadChange)
    var active by remember { mutableIntStateOf(-1) }

    Box(modifier = modifier.onSizeChanged { box = it }) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF141414))
        ) {
            if (preview == null) {
                Text(
                    if (unreadable) {
                        "مش قادرين نفتح الصورة دي. احذف الصفحة وجرّب صورة تانية."
                    } else {
                        "بنقرا الصورة…"
                    },
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(preview, pageKey, box) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Hit-test through a mapping and a quad read now, not the ones captured
                        // when this block was built: after one drag the captured quad is a frame
                        // behind, which put the handles where the corners used to be.
                        val live = cropMapping()
                        val grabbed = CropMapping.nearestHandle(
                            live,
                            latestQuad,
                            down.position.x,
                            down.position.y,
                            touchRadius
                        )
                        active = grabbed
                        if (grabbed >= 0) {
                            down.consume()
                            val startQuad = latestQuad.copyOf()
                            val startImageX = live.imageX(down.position.x)
                            val startImageY = live.imageY(down.position.y)
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                change.consume()
                                val now = cropMapping()
                                if (now.fitWidth <= 0f || now.fitHeight <= 0f) continue
                                val next = startQuad.copyOf()
                                if (grabbed < 4) {
                                    var nx = now.imageX(change.position.x).coerceIn(0f, 1f)
                                    var ny = now.imageY(change.position.y).coerceIn(0f, 1f)
                                    when (grabbed) {
                                        0 -> {
                                            nx = nx.coerceAtMost(next[2] - 0.05f).coerceAtLeast(0f)
                                            ny = ny.coerceAtMost(next[7] - 0.05f).coerceAtLeast(0f)
                                        }
                                        1 -> {
                                            nx = nx.coerceAtLeast(next[0] + 0.05f).coerceAtMost(1f)
                                            ny = ny.coerceAtMost(next[5] - 0.05f).coerceAtLeast(0f)
                                        }
                                        2 -> {
                                            nx = nx.coerceAtLeast(next[6] + 0.05f).coerceAtMost(1f)
                                            ny = ny.coerceAtLeast(next[3] + 0.05f).coerceAtMost(1f)
                                        }
                                        3 -> {
                                            nx = nx.coerceAtMost(next[4] - 0.05f).coerceAtLeast(0f)
                                            ny = ny.coerceAtLeast(next[1] + 0.05f).coerceAtMost(1f)
                                        }
                                    }
                                    next[grabbed * 2] = nx
                                    next[grabbed * 2 + 1] = ny
                                } else {
                                    // A midpoint drag slides the whole edge: both of its corners move together.
                                    val edge = grabbed - 4
                                    val dx = now.imageX(change.position.x) - startImageX
                                    val dy = now.imageY(change.position.y) - startImageY
                                    val a = edge
                                    val b = (edge + 1) % 4
                                    next[a * 2] = (startQuad[a * 2] + dx).coerceIn(0f, 1f)
                                    next[a * 2 + 1] = (startQuad[a * 2 + 1] + dy).coerceIn(0f, 1f)
                                    next[b * 2] = (startQuad[b * 2] + dx).coerceIn(0f, 1f)
                                    next[b * 2 + 1] = (startQuad[b * 2 + 1] + dy).coerceIn(0f, 1f)
                                }
                                latestChange(next)
                            }
                        }
                        active = -1
                    }
                }
                .pointerInput(zoom, pan, box) {
                    detectTransformGestures { _, panChange, zoomChange, _ ->
                        if (active >= 0) return@detectTransformGestures
                        val nextZoom = (zoom * zoomChange).coerceIn(1f, 6f)
                        zoom = nextZoom
                        pan = if (nextZoom <= 1.001f) Offset.Zero else pan + panChange
                        clampPan()
                    }
                }
                .pointerInput(preview, box) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            if (zoom > 1.05f) {
                                zoom = 1f
                                pan = Offset.Zero
                            } else {
                                val target = 2.5f
                                zoom = target
                                pan = Offset(
                                    (centerX - tap.x) * (target - 1f),
                                    (centerY - tap.y) * (target - 1f)
                                )
                                clampPan()
                            }
                        }
                    )
                }
        ) {
            val image = preview
            if (image == null || fitW <= 0f || fitH <= 0f) return@Canvas

            withTransform({
                scale(zoom, zoom, pivot = Offset(centerX, centerY))
                translate(pan.x / zoom, pan.y / zoom)
            }) {
                drawImage(
                    image = image,
                    dstOffset = IntOffset(left.toInt(), top.toInt()),
                    dstSize = IntSize(fitW.toInt(), fitH.toInt())
                )
            }

            val outline = Path().apply {
                moveTo(handleX(0), handleY(0))
                lineTo(handleX(1), handleY(1))
                lineTo(handleX(2), handleY(2))
                lineTo(handleX(3), handleY(3))
                close()
            }
            // A soft glow under a thin bright line, the way his reference draws the quad.
            drawPath(outline, teal.copy(alpha = 0.20f), style = Stroke(width = lineWidth * 5f))
            drawPath(outline, teal, style = Stroke(width = lineWidth))

            for (i in 0 until 8) {
                val hx = handleX(i)
                val hy = handleY(i)
                val half = if (i == active) handleSize * 0.75f else handleSize * 0.6f
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.35f),
                    topLeft = Offset(hx - half - 1.5f, hy - half - 1.5f),
                    size = Size(half * 2f + 3f, half * 2f + 3f),
                    cornerRadius = CornerRadius(3f)
                )
                drawRoundRect(
                    color = teal,
                    topLeft = Offset(hx - half, hy - half),
                    size = Size(half * 2f, half * 2f),
                    cornerRadius = CornerRadius(2.5f)
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(hx - half, hy - half),
                    size = Size(half * 2f, half * 2f),
                    cornerRadius = CornerRadius(2.5f),
                    style = Stroke(width = lineWidth)
                )
            }

            // Loupe: the corner under his finger, magnified, so he can land it on the paper edge.
            if (active >= 0) {
                val hx = handleX(active)
                val hy = handleY(active)
                val margin = loupeRadius + 6f
                val lx = hx.coerceIn(margin, (box.width - margin).coerceAtLeast(margin))
                val ly = (hy - loupeRadius * 2.1f).coerceIn(margin, (box.height - margin).coerceAtLeast(margin))
                val magnification = 2.4f
                // The loupe draws the very same picture, with the very same rectangle, that the
                // canvas draws, put through the very same zoom and pan, and then magnified about
                // the handle. So the crosshair stands on the corner itself - not on a corner
                // 1.4 magnifications away from it, and not on the unzoomed picture at 6x.
                val clip = Path().apply {
                    addOval(
                        Rect(
                            Offset(lx - loupeRadius, ly - loupeRadius),
                            Offset(lx + loupeRadius, ly + loupeRadius)
                        )
                    )
                }
                clipPath(clip) {
                    withTransform({
                        // Read bottom up: place the picture exactly as the canvas did, then blow
                        // it up about the handle and bring the handle to the middle of the loupe.
                        translate(lx - hx * magnification, ly - hy * magnification)
                        scale(magnification, magnification, pivot = Offset.Zero)
                        scale(zoom, zoom, pivot = Offset(centerX, centerY))
                        translate(pan.x / zoom, pan.y / zoom)
                    }) {
                        drawImage(
                            image = image,
                            dstOffset = IntOffset(left.toInt(), top.toInt()),
                            dstSize = IntSize(fitW.toInt(), fitH.toInt())
                        )
                    }
                }
                drawCircle(Color.White, loupeRadius, Offset(lx, ly), style = Stroke(width = lineWidth * 1.6f))
                drawLine(
                    Color.White.copy(alpha = 0.85f),
                    Offset(lx - loupeRadius * 0.32f, ly),
                    Offset(lx + loupeRadius * 0.32f, ly),
                    strokeWidth = lineWidth
                )
                drawLine(
                    Color.White.copy(alpha = 0.85f),
                    Offset(lx, ly - loupeRadius * 0.32f),
                    Offset(lx, ly + loupeRadius * 0.32f),
                    strokeWidth = lineWidth
                )
            }
        }
    }
}

@Composable
private fun CropBarItem(glyph: String, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(glyph, fontSize = 17.sp, color = Color.White)
        Text(label, fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f), maxLines = 1)
    }
}

/** Pins a spatial surface to LTR so the pointer space and the drawing space agree. */
@Composable
private fun ForceLtr(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { content() }
}
