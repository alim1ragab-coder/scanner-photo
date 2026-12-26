package com.ragab.scannerphoto.ui

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ragab.scannerphoto.data.ScanDoc
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The app's own viewer. Opening a saved item stays inside Scan Photo Lite: full screen,
 * pinch to zoom, drag to pan, page arrows, and share / save a copy / delete right here.
 * Only an explicit «فتح بواسطة» leaves the app.
 */
@Composable
fun ViewerScreen(
    doc: ScanDoc,
    pages: List<File>,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onSaveCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(0) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val page = pages.getOrNull(index)
    val image by produceState<ImageBitmap?>(null, page?.absolutePath) {
        value = withContext(Dispatchers.IO) {
            val file = page ?: return@withContext null
            runCatching {
                PageEditor.load(context, Uri.fromFile(file), 2200)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0B1418))) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    doc.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    if (pages.size > 1) "صفحة ${index + 1} من ${pages.size}" else "صفحة واحدة",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Filled.Share, contentDescription = "مشاركة", tint = Color.White)
            }
            IconButton(onClick = onSaveCopy) {
                Text("نسخة", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = Color(0xFFFF8A8A))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            val shown = image
            if (shown == null) {
                Text("بنفتح الصفحة…", fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
            } else {
                val state = rememberTransformableState { zoomChange, panChange, _ ->
                    scale = (scale * zoomChange).coerceIn(1f, 6f)
                    offset = if (scale <= 1.001f) Offset.Zero else offset + panChange
                }
                Image(
                    bitmap = shown,
                    contentDescription = doc.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                        .transformable(state)
                )
            }
        }

        if (pages.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        index = (index - 1).coerceAtLeast(0)
                        scale = 1f
                        offset = Offset.Zero
                    },
                    enabled = index > 0
                ) {
                    Icon(
                        Icons.Filled.KeyboardArrowRight,
                        contentDescription = "السابقة",
                        tint = if (index > 0) Color.White else Color.White.copy(alpha = 0.3f)
                    )
                }
                Spacer(Modifier.width(18.dp))
                IconButton(
                    onClick = {
                        index = (index + 1).coerceAtMost(pages.lastIndex)
                        scale = 1f
                        offset = Offset.Zero
                    },
                    enabled = index < pages.lastIndex
                ) {
                    Icon(
                        Icons.Filled.KeyboardArrowLeft,
                        contentDescription = "التالية",
                        tint = if (index < pages.lastIndex) Color.White else Color.White.copy(alpha = 0.3f)
                    )
                }
            }
        } else {
            Spacer(Modifier.height(14.dp))
        }
    }
}
