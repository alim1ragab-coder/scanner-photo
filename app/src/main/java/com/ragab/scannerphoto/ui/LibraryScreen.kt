package com.ragab.scannerphoto.ui

import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ragab.scannerphoto.data.Exporter
import com.ragab.scannerphoto.data.ScanDoc
import com.ragab.scannerphoto.data.ScanStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * «الصور المحفوظة»: everything the app has captured, edited or exported, kept on the phone.
 * Thumbnail, name, full path, size, date, and a menu with share, rename, delete and open-with.
 */
@Composable
fun LibraryScreen(
    store: ScanStore,
    docs: List<ScanDoc>,
    onOpen: (ScanDoc) -> Unit,
    onShare: (ScanDoc) -> Unit,
    onShareImages: (ScanDoc) -> Unit,
    onRename: (ScanDoc) -> Unit,
    onDelete: (ScanDoc) -> Unit,
    onOpenWith: (ScanDoc) -> Unit
) {
    var menuFor by remember { mutableStateOf<String?>(null) }
    val dateFormat = remember { SimpleDateFormat("d MMM yyyy · h:mm a", Locale("ar", "EG")) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Text(
            "الصور المحفوظة",
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp)
        )
        Text(
            if (docs.isEmpty()) "لسه مفيش حاجة محفوظة." else "${docs.size} ملف على الجهاز · الصور والـ PDF في مكان واحد",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(docs, key = { it.id }) { doc ->
                val file = store.fileFor(doc.id)
                val thumb = rememberThumbnail(store.imagesFor(doc.id).firstOrNull())
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onOpen(doc) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF0E8E4)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb,
                                contentDescription = doc.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text("PDF", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            doc.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            "${pages(doc.pageCount)} · ${size(doc.sizeBytes)} · ${dateFormat.format(Date(doc.createdAt))}",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "محفوظ داخل التطبيق · جاهز للمشاركة",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            textAlign = TextAlign.Start
                        )
                    }
                    Box {
                        Text(
                            "⋮",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { menuFor = doc.id }
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                        DropdownMenu(
                            expanded = menuFor == doc.id,
                            onDismissRequest = { menuFor = null }
                        ) {
                            DropdownMenuItem(text = { Text("مشاركة") }, onClick = { menuFor = null; onShare(doc) })
                            DropdownMenuItem(text = { Text("مشاركة الصور") }, onClick = { menuFor = null; onShareImages(doc) })
                            DropdownMenuItem(text = { Text("فتح بواسطة") }, onClick = { menuFor = null; onOpenWith(doc) })
                            DropdownMenuItem(text = { Text("تغيير الاسم") }, onClick = { menuFor = null; onRename(doc) })
                            DropdownMenuItem(text = { Text("حذف") }, onClick = { menuFor = null; onDelete(doc) })
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun rememberThumbnail(file: File?): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, file?.absolutePath) {
        value = withContext(Dispatchers.IO) {
            val source = file ?: return@withContext null
            runCatching {
                PageEditor.load(context, Uri.fromFile(source), 240)?.asImageBitmap()
            }.getOrNull()
        }
    }
    return image
}

private fun size(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}

private fun pages(count: Int): String = when {
    count <= 1 -> "صفحة واحدة"
    count == 2 -> "صفحتان"
    else -> "$count صفحات"
}
