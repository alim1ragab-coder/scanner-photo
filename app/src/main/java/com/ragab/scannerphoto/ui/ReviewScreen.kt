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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The review step for imported photos: see the page, drag the four corners onto the paper,
 * pick a filter, then export. Same destination as a scan (name → save → share).
 */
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

    val preview by produceState<ImageBitmap?>(null, page?.uri, page?.rotation, page?.filter) {
        value = page?.let {
            withContext(Dispatchers.IO) { PageEditor.previewBase(context, it)?.asImageBitmap() }
        }
    }

    fun replace(next: PageEdit) {
        onPagesChange(pages.toMutableList().also { it[safeIndex] = next })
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
                    if (pages.size == 1) "اسحب الأركان على حدود الورقة" else "صفحة ${safeIndex + 1} من ${pages.size} · اسحب الأركان على حدود الورقة",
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
            quad = page?.quad ?: PageEdit.fullQuad(),
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp),
            onQuadChange = { quad -> page?.let { replace(it.with(quad = quad)) } }
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("الفلتر", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            LazyRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(PageFilter.ordered) { _, item ->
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
            IconButton(onClick = { page?.let { replace(it.with(rotation = it.rotation + 1)) } }) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "تدوير الصفحة",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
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
                "إعادة ضبط",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { page?.let { replace(it.with(quad = PageEdit.fullQuad())) } }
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
                    modifier = Modifier.pointerInput(item.uri) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragAcc = 0f },
                            onDrag = { change, amount ->
                                change.consume()
                                dragAcc += amount.x
                                val steps = (dragAcc / slotPx).roundToInt()
                                if (steps != 0) {
                                    val from = livePages.indexOfFirst { it.uri == item.uri }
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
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
 */
@Composable
private fun CropCanvas(
    preview: ImageBitmap?,
    quad: FloatArray,
    modifier: Modifier = Modifier,
    onQuadChange: (FloatArray) -> Unit
) {
    var boxSize by remember { mutableIntStateOf(0) }
    var boxWidth by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val handle = with(density) { 30.dp.toPx() }

    val bitmapW = preview?.width ?: 1
    val bitmapH = preview?.height ?: 1
    val scale = if (boxWidth == 0 || boxSize == 0) {
        1f
    } else {
        min(boxWidth.toFloat() / bitmapW, boxSize.toFloat() / bitmapH)
    }
    val fitW = bitmapW * scale
    val fitH = bitmapH * scale
    val left = (boxWidth - fitW) / 2f
    val top = (boxSize - fitH) / 2f

    fun pointX(i: Int) = left + quad[i * 2] * fitW
    fun pointY(i: Int) = top + quad[i * 2 + 1] * fitH

    Box(
        modifier = modifier
            .onSizeChanged {
                boxWidth = it.width
                boxSize = it.height
            }
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF2C2426))
    ) {
        val image = preview
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (image == null) return@Canvas
            val color = Color(0xFFFFD9DB)
            val dark = Color(0xFF9D1923)
            for (i in 0 until 4) {
                val a = Offset(pointX(i), pointY(i))
                val b = Offset(pointX((i + 1) % 4), pointY((i + 1) % 4))
                drawLine(dark, a, b, strokeWidth = 5f, cap = StrokeCap.Round)
                drawLine(color, a, b, strokeWidth = 2.5f, cap = StrokeCap.Round)
            }
        }

        for (i in 0 until 4) {
            if (image == null) break
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (pointX(i) - handle / 2f).roundToInt(),
                            (pointY(i) - handle / 2f).roundToInt()
                        )
                    }
                    .size(30.dp)
                    .pointerInput(fitW, fitH) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            if (fitW <= 0f || fitH <= 0f) return@detectDragGestures
                            val next = quad.copyOf()
                            val dx = drag.x / fitW
                            val dy = drag.y / fitH
                            var nx = (next[i * 2] + dx).coerceIn(0f, 1f)
                            var ny = (next[i * 2 + 1] + dy).coerceIn(0f, 1f)
                            when (i) {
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
                            next[i * 2] = nx
                            next[i * 2 + 1] = ny
                            onQuadChange(next)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(2.dp, Color(0xFF9D1923), CircleShape)
                )
            }
        }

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
}
