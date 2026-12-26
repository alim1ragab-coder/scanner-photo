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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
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

/**
 * The review step for imported photos: see the page, drag the four corners onto the paper,
 * pick a filter, then export. Same destination as a scan (name → save → share).
 */
private const val CARD_ASPECT = 1.585f

/** What shape the tool expects: an ID card, or anything sane for a page. */
private fun aspectFor(page: PageEdit): Float = if (page.card) CARD_ASPECT else 0f

@Composable
fun ReviewScreen(
    pages: List<PageEdit>,
    busy: Boolean,
    onPagesChange: (List<PageEdit>) -> Unit,
    onCancel: () -> Unit,
    onAddMore: () -> Unit,
    onShootMore: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(0) }
    val safeIndex = index.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val page = pages.getOrNull(safeIndex)

    // The look itself is the slow part, so it is computed once and cached; the three manual
    // controls are a lookup table plus a small sharpen, cheap enough to follow the sliders.
    val base by produceState<android.graphics.Bitmap?>(null, page?.uri, page?.rotation, page?.filter) {
        value = page?.let { withContext(Dispatchers.IO) { PageEditor.previewBase(context, it) } }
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
    var adjustOpen by remember { mutableStateOf(false) }

    // Ali expects the frame to land on the paper by itself; he only moves a corner if it is off.
    val latestPages by rememberUpdatedState(pages)
    val latestPagesChange by rememberUpdatedState(onPagesChange)
    var detecting by remember { mutableStateOf(false) }
    LaunchedEffect(page?.uri, page?.rotation) {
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

    val scope = rememberCoroutineScope()
    var cropHint by remember { mutableStateOf<String?>(null) }

    fun rotatePage(deltaTurns: Int) {
        page?.let { current ->
            val next = ((current.rotation + deltaTurns) % 4 + 4) % 4
            replace(current.with(rotation = next))
        }
    }

    fun duplicatePage() {
        val current = page ?: return
        val next = pages.toMutableList()
        next.add(safeIndex + 1, current.duplicate())
        onPagesChange(next)
        index = safeIndex + 1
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

    // Move a page to a new slot; the selected page follows it.
    fun movePage(from: Int, to: Int) {
        if (from == to || from !in pages.indices || to !in pages.indices) return
        onPagesChange(pages.toMutableList().also { it.add(to, it.removeAt(from)) })
        index = to
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 18.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCancel) {
                Icon(Icons.Filled.Close, contentDescription = "إلغاء", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("عدّل الصفحة", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    (if (pages.size == 1) "اسحب الأركان على حدود الورقة" else "صفحة ${safeIndex + 1} من ${pages.size} · اسحب الأركان على حدود الورقة") +
                        (if (detecting) " · بندوّر على الحدود…" else "") + (cropHint?.let { " · $it" } ?: ""),
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (pages.size > 1) {
                IconButton(onClick = {
                    val next = pages.toMutableList().also { it.removeAt(safeIndex) }
                    index = safeIndex.coerceAtMost(next.lastIndex)
                    onPagesChange(next)
                }) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "حذف الصفحة",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        CropCanvas(
            preview = preview,
            quad = page?.quad ?: PageEdit.initialQuad(),
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp),
            onQuadChange = { quad -> page?.let { replace(it.with(quad = quad)) } }
        )

        Spacer(Modifier.height(8.dp))

        // The crop bar: apply, rotate both ways, detect the edges again, or take the whole frame.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1C1C1E))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .raised(CircleShape, base = Color(0xFF19C6A8), elevation = 6.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !busy) { onDone() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Check, contentDescription = "تم", tint = Color.White)
            }
            CropBarItem("↺", "يسار") { rotatePage(-1) }
            CropBarItem("↻", "يمين") { rotatePage(1) }
            CropBarItem("⛶", "القص التلقائي") { autoCrop() }
            CropBarItem("▣", "القص الكامل") { fullCrop() }
        }

        Spacer(Modifier.height(10.dp))

        val mode = page?.filter?.mode ?: PageMode.DOCUMENT

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModePill(
                label = "مستند",
                selected = mode == PageMode.DOCUMENT,
                onClick = { page?.let { p -> if (p.filter.mode != PageMode.DOCUMENT) replace(p.with(filter = PageFilter.firstOf(PageMode.DOCUMENT))) } }
            )
            Spacer(Modifier.width(6.dp))
            ModePill(
                label = "صورة",
                selected = mode == PageMode.PHOTO,
                onClick = { page?.let { p -> if (p.filter.mode != PageMode.PHOTO) replace(p.with(filter = PageFilter.firstOf(PageMode.PHOTO))) } }
            )
            Spacer(Modifier.width(10.dp))
            Text(
                if (mode == PageMode.PHOTO) "تحسين صورة عادية" else "تحسين مستند",
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { page?.let { replace(it.with(rotation = it.rotation + 1)) } },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "تدوير الصفحة",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(PageFilter.ordered(mode)) { _, item ->
                FilterChip(
                    selected = page?.filter == item,
                    onClick = { page?.let { replace(it.with(filter = item)) } },
                    label = { Text(item.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (adjustOpen) "تحكم يدوي ▲" else "تحكم يدوي ▼",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { adjustOpen = !adjustOpen }
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            )
            Spacer(Modifier.weight(1f))
            if (page != null && page.adjusted) {
                Text(
                    "صفّر",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            page.let { replace(it.with(brightness = 0f, contrast = 0f, sharpen = 0f)) }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }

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
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "لو الأركان مش على الورقة، اسحبها لحد ما تغطيها كلها.",
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                "تكرار",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { duplicatePage() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Text(
                "إعادة ضبط",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { page?.let { replace(it.with(quad = PageEdit.initialQuad())) } }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }

        Spacer(Modifier.height(6.dp))

        val livePages by rememberUpdatedState(pages)
        val slotPx = with(LocalDensity.current) { 62.dp.toPx() }
        var dragAcc by remember { mutableFloatStateOf(0f) }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "اسحب الصفحة بالضغط المطوّل عشان تغيّر ترتيبها",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                enabled = !busy && safeIndex > 0,
                onClick = { movePage(safeIndex, safeIndex - 1) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowLeft,
                    contentDescription = "قدّم الصفحة",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                enabled = !busy && safeIndex < pages.lastIndex,
                onClick = { movePage(safeIndex, safeIndex + 1) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowRight,
                    contentDescription = "أخّر الصفحة",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(pages) { itemIndex, item ->
                val selected = itemIndex == safeIndex
                PageThumb(
                    page = item,
                    selected = selected,
                    onClick = { index = itemIndex },
                    modifier = Modifier.pointerInput(item.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragAcc = 0f },
                            onDrag = { change, amount ->
                                change.consume()
                                dragAcc += amount.x
                                val steps = (dragAcc / slotPx).roundToInt()
                                if (steps != 0) {
                                    val from = livePages.indexOfFirst { it.id == item.id }
                                    val to = (from + steps).coerceIn(0, livePages.lastIndex)
                                    if (from >= 0 && to != from) {
                                        onPagesChange(
                                            livePages.toMutableList().also { it.add(to, it.removeAt(from)) }
                                        )
                                        index = to
                                        dragAcc -= steps * slotPx
                                    }
                                }
                            },
                            onDragEnd = { dragAcc = 0f },
                            onDragCancel = { dragAcc = 0f }
                        )
                    }
                )
            }
            item {
                AddTile(label = "صور", enabled = !busy, onClick = onAddMore) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = "زوّد صور من المعرض",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                AddTile(label = "صوّر", enabled = !busy, onClick = onShootMore) {
                    Text("📷", fontSize = 17.sp)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Button(
            onClick = onDone,
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(54.dp)
                .raised(RoundedCornerShape(16.dp), base = MaterialTheme.colorScheme.primary, elevation = 8.dp),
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
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(Modifier.height(18.dp))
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
    quad: FloatArray,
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
    val fitScale = if (box.width == 0 || box.height == 0) {
        1f
    } else {
        min(box.width.toFloat() / bitmapW, box.height.toFloat() / bitmapH)
    }
    val fitW = bitmapW * fitScale
    val fitH = bitmapH * fitScale
    val left = (box.width - fitW) / 2f
    val top = (box.height - fitH) / 2f
    val centerX = box.width / 2f
    val centerY = box.height / 2f

    var zoom by remember(preview) { mutableFloatStateOf(1f) }
    var pan by remember(preview) { mutableStateOf(Offset.Zero) }

    fun screenX(imageX: Float) = centerX + (left + imageX * fitW - centerX) * zoom + pan.x
    fun screenY(imageY: Float) = centerY + (top + imageY * fitH - centerY) * zoom + pan.y
    fun imageX(screen: Float) = ((screen - pan.x - centerX) / zoom + centerX - left) / fitW
    fun imageY(screen: Float) = ((screen - pan.y - centerY) / zoom + centerY - top) / fitH

    fun handleX(i: Int): Float = if (i < 4) {
        screenX(quad[i * 2])
    } else {
        val a = i - 4
        screenX((quad[a * 2] + quad[((a + 1) % 4) * 2]) / 2f)
    }

    fun handleY(i: Int): Float = if (i < 4) {
        screenY(quad[i * 2 + 1])
    } else {
        val a = i - 4
        screenY((quad[a * 2 + 1] + quad[((a + 1) % 4) * 2 + 1]) / 2f)
    }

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
                    "بنقرا الصورة…",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(zoom, pan, fitW, fitH, box) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var grabbed = -1
                        var bestDistance = touchRadius
                        for (i in 0 until 8) {
                            val dx = down.position.x - handleX(i)
                            val dy = down.position.y - handleY(i)
                            val distance = hypot(dx, dy)
                            if (distance <= bestDistance) {
                                bestDistance = distance
                                grabbed = i
                            }
                        }
                        active = grabbed
                        if (grabbed >= 0) {
                            down.consume()
                            val startQuad = latestQuad.copyOf()
                            val startImageX = imageX(down.position.x)
                            val startImageY = imageY(down.position.y)
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                change.consume()
                                if (fitW <= 0f || fitH <= 0f) continue
                                val next = startQuad.copyOf()
                                if (grabbed < 4) {
                                    var nx = imageX(change.position.x).coerceIn(0f, 1f)
                                    var ny = imageY(change.position.y).coerceIn(0f, 1f)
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
                                    val dx = imageX(change.position.x) - startImageX
                                    val dy = imageY(change.position.y) - startImageY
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
                val shownW = (loupeRadius * 2f) / (fitScale * zoom * magnification)
                val shownH = (loupeRadius * 2f) / (fitScale * zoom * magnification)
                val imgCx = (if (active < 4) quad[active * 2] else (quad[(active - 4) * 2] + quad[((active - 3) % 4) * 2]) / 2f) * bitmapW
                val imgCy = (if (active < 4) quad[active * 2 + 1] else (quad[(active - 4) * 2 + 1] + quad[((active - 3) % 4) * 2 + 1]) / 2f) * bitmapH
                val srcX = (imgCx - shownW / 2f).coerceIn(0f, (bitmapW - shownW).coerceAtLeast(0f))
                val srcY = (imgCy - shownH / 2f).coerceIn(0f, (bitmapH - shownH).coerceAtLeast(0f))
                val clip = Path().apply {
                    addOval(
                        Rect(
                            Offset(lx - loupeRadius, ly - loupeRadius),
                            Offset(lx + loupeRadius, ly + loupeRadius)
                        )
                    )
                }
                clipPath(clip) {
                    drawImage(
                        image = image,
                        srcOffset = IntOffset(srcX.toInt(), srcY.toInt()),
                        srcSize = IntSize(shownW.toInt().coerceAtLeast(1), shownH.toInt().coerceAtLeast(1)),
                        dstOffset = IntOffset((lx - loupeRadius).toInt(), (ly - loupeRadius).toInt()),
                        dstSize = IntSize((loupeRadius * 2f).toInt(), (loupeRadius * 2f).toInt())
                    )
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
