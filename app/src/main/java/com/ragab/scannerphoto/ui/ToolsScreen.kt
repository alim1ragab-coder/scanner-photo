package com.ragab.scannerphoto.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ragab.scannerphoto.R

/** Every tool on the «جميع الأدوات» tab. */
enum class ToolAction {
    PAGE,
    ID_CARD,
    ID_PHOTO,
    TEXT_EXTRACT,
    WHITEBOARD,
    SLIDES,
    BOOKS,
    IMAGE_TRANSLATE,
    TIMESTAMP,
    IMPORT_IMAGES,
    IMPORT_FILES,
    PDF_TO_IMAGES,
    PDF_TO_LONG,
    TO_WORD,
    TO_EXCEL,
    TO_PPT
}

/**
 * What the tool asks the rest of the app for. [filter] is the page filter the tool starts on;
 * null means the tool is not built yet and the screen shows «قريبًا».
 */
enum class ToolPreset(val filter: PageFilter?, val stamp: Boolean = false, val card: Boolean = false) {
    PLAIN(PageFilter.PHOTO_SMART),
    WHITEBOARD(PageFilter.MAGIC),
    SLIDES(PageFilter.OUTLINE),
    BOOKS(PageFilter.LIGHTEN),
    TIMESTAMP(PageFilter.PHOTO_SMART, stamp = true),
    CARD(PageFilter.PHOTO_SMART, card = true)
}

private data class ToolItem(
    val action: ToolAction,
    val label: String,
    val tint: Color,
    val art: Int
)

private val scanTools = listOf(
    ToolItem(ToolAction.PAGE, "الصفحة", Color(0xFF2FA98C), R.drawable.tool_page),
    ToolItem(ToolAction.ID_CARD, "بطاقة ID", Color(0xFF5B7CFA), R.drawable.tool_id_card),
    ToolItem(ToolAction.ID_PHOTO, "صانع الصور ID", Color(0xFF3FA9F5), R.drawable.tool_id_photo),
    ToolItem(ToolAction.TEXT_EXTRACT, "استخراج النص", Color(0xFF2FA98C), R.drawable.tool_text),
    ToolItem(ToolAction.WHITEBOARD, "سبورة بيضاء", Color(0xFF2F9BD6), R.drawable.tool_board),
    ToolItem(ToolAction.SLIDES, "الشرائح", Color(0xFFE8894A), R.drawable.tool_slides),
    ToolItem(ToolAction.BOOKS, "الكتب", Color(0xFF2FA98C), R.drawable.tool_book),
    ToolItem(ToolAction.IMAGE_TRANSLATE, "ترجمة الصورة", Color(0xFF7B7FE8), R.drawable.tool_translate),
    ToolItem(ToolAction.TIMESTAMP, "الطابع الزمني", Color(0xFF4A7DF0), R.drawable.tool_clock)
)

private val importTools = listOf(
    ToolItem(ToolAction.IMPORT_IMAGES, "استيراد صور", Color(0xFF2FA98C), R.drawable.tool_import_images),
    ToolItem(ToolAction.IMPORT_FILES, "استيراد ملفات", Color(0xFF4A7DF0), R.drawable.tool_import_files)
)

private val convertTools = listOf(
    ToolItem(ToolAction.PDF_TO_IMAGES, "إلى صور PDF", Color(0xFF2FA98C), R.drawable.tool_pdf_images),
    ToolItem(ToolAction.PDF_TO_LONG, "ملفات PDF إلى صور طويلة", Color(0xFF4A7DF0), R.drawable.tool_pdf_long),
    ToolItem(ToolAction.TO_WORD, "إلى Word", Color(0xFF4A7DF0), R.drawable.tool_word),
    ToolItem(ToolAction.TO_EXCEL, "إلى Excel", Color(0xFF21A05A), R.drawable.tool_excel),
    ToolItem(ToolAction.TO_PPT, "تحويل PPT إلى", Color(0xFFE8894A), R.drawable.tool_ppt)
)

@Composable
fun ToolsScreen(onTool: (ToolAction) -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Text(
                "جميع الأدوات",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)
            )
            Text(
                "كل أدوات المسح والاستيراد والتحويل في مكان واحد.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }
        group("المسح الضوئي", scanTools, onTool)
        group("استيراد", importTools, onTool)
        group("التحويل", convertTools, onTool)
        item { Spacer(Modifier.height(18.dp)) }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.group(
    title: String,
    items: List<ToolItem>,
    onTool: (ToolAction) -> Unit
) {
    item {
        Text(
            title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
        )
    }
    items.chunked(4).forEach { row ->
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    row.forEach { tool ->
                        ToolCell(tool, Modifier.weight(1f)) { onTool(tool.action) }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ToolCell(tool: ToolItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .raised(
                    CircleShape,
                    base = tool.tint.copy(alpha = 0.16f).compositeOver(MaterialTheme.colorScheme.surface),
                    elevation = 4.dp
                )
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(tool.art),
                contentDescription = tool.label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = tool.label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 13.sp,
            modifier = Modifier.padding(top = 7.dp, start = 2.dp, end = 2.dp)
        )
    }
}

/** Small literal glyphs, drawn rather than shipped as separate assets. */
private fun DrawScope.drawGlyph(kind: String, tint: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.085f)
    fun sheet(left: Float = 0.18f, top: Float = 0.10f, right: Float = 0.82f, bottom: Float = 0.90f) {
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * left, h * top),
            size = Size(w * (right - left), h * (bottom - top)),
            cornerRadius = CornerRadius(w * 0.08f),
            style = stroke
        )
    }
    fun lines(count: Int, from: Float, to: Float, y: Float) {
        val step = (to - from) / (count - 1).coerceAtLeast(1)
        repeat(count) { index ->
            val y0 = h * (y + index * step)
            drawLine(
                tint,
                Offset(w * 0.32f, y0),
                Offset(w * 0.68f, y0),
                strokeWidth = w * 0.075f
            )
        }
    }

    when (kind) {
        "page" -> {
            sheet()
            lines(3, 0f, 0f, 0.34f)
        }
        "idcard" -> {
            drawRoundRect(
                tint, Offset(w * 0.08f, h * 0.26f), Size(w * 0.84f, h * 0.48f),
                CornerRadius(w * 0.10f), style = stroke
            )
            drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.33f, h * 0.44f))
            drawLine(tint, Offset(w * 0.33f, h * 0.60f), Offset(w * 0.33f, h * 0.66f), w * 0.08f)
            drawLine(tint, Offset(w * 0.52f, h * 0.42f), Offset(w * 0.78f, h * 0.42f), w * 0.07f)
            drawLine(tint, Offset(w * 0.52f, h * 0.58f), Offset(w * 0.78f, h * 0.58f), w * 0.07f)
        }
        "idphoto" -> {
            drawCircle(tint, radius = w * 0.17f, center = Offset(w * 0.5f, h * 0.33f))
            drawRoundRect(
                tint, Offset(w * 0.24f, h * 0.56f), Size(w * 0.52f, h * 0.30f),
                CornerRadius(w * 0.14f), style = stroke
            )
        }
        "text" -> {
            sheet(0.10f, 0.14f, 0.90f, 0.86f)
            drawLine(tint, Offset(w * 0.28f, h * 0.34f), Offset(w * 0.72f, h * 0.34f), w * 0.10f)
            drawLine(tint, Offset(w * 0.28f, h * 0.52f), Offset(w * 0.72f, h * 0.52f), w * 0.10f)
            drawLine(tint, Offset(w * 0.28f, h * 0.70f), Offset(w * 0.56f, h * 0.70f), w * 0.10f)
        }
        "board" -> {
            drawRoundRect(
                tint, Offset(w * 0.06f, h * 0.16f), Size(w * 0.88f, h * 0.56f),
                CornerRadius(w * 0.08f), style = stroke
            )
            drawLine(tint, Offset(w * 0.30f, h * 0.86f), Offset(w * 0.70f, h * 0.86f), w * 0.09f)
            drawLine(tint, Offset(w * 0.22f, h * 0.34f), Offset(w * 0.52f, h * 0.34f), w * 0.08f)
            drawLine(tint, Offset(w * 0.22f, h * 0.52f), Offset(w * 0.62f, h * 0.52f), w * 0.08f)
        }
        "slides" -> {
            drawRoundRect(
                tint, Offset(w * 0.08f, h * 0.18f), Size(w * 0.84f, h * 0.52f),
                CornerRadius(w * 0.08f), style = stroke
            )
            drawRect(tint, Offset(w * 0.20f, h * 0.30f), Size(w * 0.28f, h * 0.26f))
            drawLine(tint, Offset(w * 0.56f, h * 0.32f), Offset(w * 0.80f, h * 0.32f), w * 0.07f)
            drawLine(tint, Offset(w * 0.56f, h * 0.46f), Offset(w * 0.74f, h * 0.46f), w * 0.07f)
        }
        "book" -> {
            drawRoundRect(
                tint, Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.72f),
                CornerRadius(w * 0.08f), style = stroke
            )
            drawLine(tint, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.84f), w * 0.08f)
            drawLine(tint, Offset(w * 0.24f, h * 0.34f), Offset(w * 0.42f, h * 0.34f), w * 0.06f)
            drawLine(tint, Offset(w * 0.58f, h * 0.34f), Offset(w * 0.76f, h * 0.34f), w * 0.06f)
        }
        "translate" -> {
            sheet(0.06f, 0.12f, 0.62f, 0.70f)
            drawLine(tint, Offset(w * 0.18f, h * 0.30f), Offset(w * 0.50f, h * 0.30f), w * 0.08f)
            drawLine(tint, Offset(w * 0.34f, h * 0.24f), Offset(w * 0.34f, h * 0.48f), w * 0.07f)
            drawLine(tint, Offset(w * 0.24f, h * 0.54f), Offset(w * 0.46f, h * 0.54f), w * 0.07f)
            val arrow = Path().apply {
                moveTo(w * 0.46f, h * 0.80f)
                lineTo(w * 0.82f, h * 0.80f)
                moveTo(w * 0.70f, h * 0.68f)
                lineTo(w * 0.84f, h * 0.80f)
                lineTo(w * 0.70f, h * 0.92f)
            }
            drawPath(arrow, tint, style = stroke)
        }
        "clock" -> {
            drawCircle(tint, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
            drawLine(tint, Offset(w * 0.5f, h * 0.30f), Offset(w * 0.5f, h * 0.52f), w * 0.08f)
            drawLine(tint, Offset(w * 0.5f, h * 0.52f), Offset(w * 0.66f, h * 0.60f), w * 0.08f)
        }
        "image" -> {
            drawRoundRect(
                tint, Offset(w * 0.10f, h * 0.20f), Size(w * 0.80f, h * 0.60f),
                CornerRadius(w * 0.10f), style = stroke
            )
            drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.32f, h * 0.38f))
            val hill = Path().apply {
                moveTo(w * 0.16f, h * 0.74f)
                lineTo(w * 0.40f, h * 0.50f)
                lineTo(w * 0.58f, h * 0.68f)
                lineTo(w * 0.70f, h * 0.56f)
                lineTo(w * 0.84f, h * 0.74f)
            }
            drawPath(hill, tint, style = stroke)
        }
        "file" -> {
            val shape = Path().apply {
                moveTo(w * 0.22f, h * 0.10f)
                lineTo(w * 0.62f, h * 0.10f)
                lineTo(w * 0.78f, h * 0.28f)
                lineTo(w * 0.78f, h * 0.90f)
                lineTo(w * 0.22f, h * 0.90f)
                close()
            }
            drawPath(shape, tint, style = stroke)
            drawLine(tint, Offset(w * 0.62f, h * 0.10f), Offset(w * 0.62f, h * 0.28f), w * 0.08f)
            drawLine(tint, Offset(w * 0.62f, h * 0.28f), Offset(w * 0.78f, h * 0.28f), w * 0.08f)
        }
        "pdf" -> {
            sheet(0.10f, 0.08f, 0.90f, 0.92f)
            drawLine(tint, Offset(w * 0.28f, h * 0.46f), Offset(w * 0.72f, h * 0.46f), w * 0.09f)
            drawLine(tint, Offset(w * 0.28f, h * 0.64f), Offset(w * 0.60f, h * 0.64f), w * 0.09f)
        }
        "long" -> {
            sheet(0.16f, 0.04f, 0.84f, 0.96f)
            drawLine(tint, Offset(w * 0.30f, h * 0.24f), Offset(w * 0.70f, h * 0.24f), w * 0.07f)
            drawLine(tint, Offset(w * 0.30f, h * 0.42f), Offset(w * 0.70f, h * 0.42f), w * 0.07f)
            drawLine(tint, Offset(w * 0.30f, h * 0.60f), Offset(w * 0.70f, h * 0.60f), w * 0.07f)
            drawLine(tint, Offset(w * 0.30f, h * 0.78f), Offset(w * 0.56f, h * 0.78f), w * 0.07f)
        }
        "word" -> {
            sheet(0.12f, 0.08f, 0.88f, 0.92f)
            val m = Path().apply {
                moveTo(w * 0.28f, h * 0.34f)
                lineTo(w * 0.38f, h * 0.70f)
                lineTo(w * 0.50f, h * 0.48f)
                lineTo(w * 0.62f, h * 0.70f)
                lineTo(w * 0.72f, h * 0.34f)
            }
            drawPath(m, tint, style = stroke)
        }
        "excel" -> {
            sheet(0.12f, 0.08f, 0.88f, 0.92f)
            drawLine(tint, Offset(w * 0.30f, h * 0.32f), Offset(w * 0.70f, h * 0.72f), w * 0.09f)
            drawLine(tint, Offset(w * 0.70f, h * 0.32f), Offset(w * 0.30f, h * 0.72f), w * 0.09f)
        }
        "ppt" -> {
            drawRoundRect(
                tint, Offset(w * 0.08f, h * 0.18f), Size(w * 0.84f, h * 0.56f),
                CornerRadius(w * 0.08f), style = stroke
            )
            drawRect(tint, Offset(w * 0.22f, h * 0.30f), Size(w * 0.22f, h * 0.32f))
            drawLine(tint, Offset(w * 0.54f, h * 0.34f), Offset(w * 0.78f, h * 0.34f), w * 0.07f)
            drawLine(tint, Offset(w * 0.54f, h * 0.50f), Offset(w * 0.70f, h * 0.50f), w * 0.07f)
        }
        else -> sheet()
    }
}
