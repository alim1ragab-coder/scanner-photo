package com.ragab.scannerphoto.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File

/** Flash: off, on for the whole session, or only at the moment of capture. */
enum class FlashMode(val label: String) {
    OFF("الفلاش مطفي"),
    ALWAYS("الفلاش شغال"),
    CAPTURE("فلاش وقت التصوير");

    fun next(): FlashMode = when (this) {
        OFF -> ALWAYS
        ALWAYS -> CAPTURE
        CAPTURE -> OFF
    }
}

/**
 * Our own camera: the shutter is pressed by hand, nothing is captured automatically,
 * and the photo goes straight into the same crop + filter review a gallery import gets.
 */
@Composable
fun CameraScreen(
    flash: FlashMode,
    title: String,
    hint: String,
    onFlashChange: (FlashMode) -> Unit,
    onCaptured: (Uri) -> Unit,
    onClose: () -> Unit,
    onError: (String) -> Unit,
    pageCount: Int = 0,
    onFinish: () -> Unit = onClose
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var capturing by remember { mutableStateOf(false) }
    var liveQuad by remember { mutableStateOf<FloatArray?>(null) }
    var liveBusy by remember { mutableStateOf(false) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
    }

    LaunchedEffect(Unit) {
        if (!granted) permission.launch(Manifest.permission.CAMERA)
    }

    if (!granted) {
        Column(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("التطبيق محتاج الكاميرا", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "من غير إذن الكاميرا مفيش تصوير. الإذن بيخص الكاميرا بس، ومفيش أي حاجة بتطلع من الجهاز.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) {
                Text("اسمح بالكاميرا")
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "إلغاء",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { onClose() }.padding(8.dp)
            )
        }
        return
    }

    val controller = remember { LifecycleCameraController(context) }
    val lifecycleOwner = LocalContext.current as? LifecycleOwner

    DisposableEffect(lifecycleOwner) {
        if (lifecycleOwner != null) controller.bindToLifecycle(lifecycleOwner)
        onDispose { controller.unbind() }
    }

    LaunchedEffect(flash) { applyFlash(controller, flash) }

    // Live edge detection: a few frames a second on a small copy. Any failure just leaves
    // the plain preview with no quad, and the shutter never waits for it.
    DisposableEffect(controller) {
        val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
        var frames = 0
        try {
            controller.setImageAnalysisAnalyzer(
                ContextCompat.getMainExecutor(context),
                androidx.camera.core.ImageAnalysis.Analyzer { image ->
                    frames++
                    if (liveBusy || frames % 6 != 0) {
                        image.close()
                        return@Analyzer
                    }
                    liveBusy = true
                    val rotation = image.imageInfo.rotationDegrees
                    val bitmap = try {
                        lumaBitmap(image, rotation)
                    } catch (t: Throwable) {
                        null
                    } finally {
                        image.close()
                    }
                    if (bitmap == null) {
                        liveBusy = false
                        return@Analyzer
                    }
                    executor.execute {
                        val found = try {
                            val width = 360
                            val height = (width * bitmap.height.toFloat() / bitmap.width.toFloat())
                                .toInt().coerceAtLeast(48)
                            val small = Bitmap.createScaledBitmap(bitmap, width, height, true)
                            try {
                                PageEditor.detectQuadFromBitmap(small)
                            } finally {
                                if (small != bitmap) small.recycle()
                            }
                        } catch (t: Throwable) {
                            null
                        } finally {
                            bitmap.recycle()
                        }
                        ContextCompat.getMainExecutor(context).execute {
                            liveQuad = found
                            liveBusy = false
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            liveQuad = null
        }
        onDispose {
            try {
                controller.clearImageAnalysisAnalyzer()
            } catch (t: Throwable) {
                // nothing to clean up
            }
            executor.shutdownNow()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    this.controller = controller
                }
            }
        )

        val quad = liveQuad
        if (quad != null) {
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(quad[0] * size.width, quad[1] * size.height)
                    lineTo(quad[2] * size.width, quad[3] * size.height)
                    lineTo(quad[4] * size.width, quad[5] * size.height)
                    lineTo(quad[6] * size.width, quad[7] * size.height)
                    close()
                }
                drawPath(path, Color(0xFF19C6A8).copy(alpha = 0.16f))
                drawPath(
                    path,
                    Color(0xFF19C6A8),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            if (pageCount > 0) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF19C6A8),
                    modifier = Modifier.clickable { onFinish() }.padding(end = 8.dp)
                ) {
                    Text(
                        (if (pageCount == 1) "صفحة واحدة" else "$pageCount صفحات") + " · تم",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier.clickable { onFlashChange(flash.next()) }
            ) {
                Text(
                    flash.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(top = 62.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.35f)) {
                Text(
                    title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                hint,
                fontSize = 11.5.sp,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 30.dp)
            )
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .border(4.dp, Color.White, CircleShape)
                    .clickable(enabled = !capturing) {
                        capturing = true
                        shoot(
                            context = context,
                            controller = controller,
                            onCaptured = { uri ->
                                capturing = false
                                onCaptured(uri)
                            },
                            onFailed = { message ->
                                capturing = false
                                onError(message)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(if (capturing) Color(0xFFF26D5B) else Color.White)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (capturing) "بناخد الصورة…" else "اضغط عشان تصوّر",
                fontSize = 11.5.sp,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

private fun applyFlash(controller: LifecycleCameraController, mode: FlashMode) {
    try {
        when (mode) {
            FlashMode.OFF -> {
                controller.imageCaptureFlashMode = ImageCapture.FLASH_MODE_OFF
                controller.cameraControl?.enableTorch(false)
            }
            FlashMode.ALWAYS -> {
                controller.imageCaptureFlashMode = ImageCapture.FLASH_MODE_OFF
                controller.cameraControl?.enableTorch(true)
            }
            FlashMode.CAPTURE -> {
                controller.cameraControl?.enableTorch(false)
                controller.imageCaptureFlashMode = ImageCapture.FLASH_MODE_ON
            }
        }
    } catch (t: Throwable) {
        // a device without a flash simply keeps the previous mode
    }
}

private fun shoot(
    context: Context,
    controller: LifecycleCameraController,
    onCaptured: (Uri) -> Unit,
    onFailed: (String) -> Unit
) {
    val file = File(context.cacheDir, "shot-${System.currentTimeMillis()}.jpg")
    val options = ImageCapture.OutputFileOptions.Builder(file).build()
    try {
        controller.takePicture(
            options,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    if (file.exists() && file.length() > 0L) {
                        onCaptured(Uri.fromFile(file))
                    } else {
                        onFailed("الصورة ما اتسجلتش. جرّب تاني.")
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    onFailed("مقدرناش ناخد الصورة. جرّب تاني.")
                }
            }
        )
    } catch (t: Throwable) {
        onFailed("الكاميرا مش جاهزة لسه. استنى ثانية وجرّب تاني.")
    }
}

/**
 * The brightness channel of a camera frame as a bitmap. Detection only needs luma, and this
 * avoids depending on any YUV conversion helper, so it works the same on every device.
 */
private fun lumaBitmap(image: androidx.camera.core.ImageProxy, rotationDegrees: Int): Bitmap? = try {
    val plane = image.planes[0]
    val width = image.width
    val height = image.height
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    if (width <= 0 || height <= 0 || rowStride <= 0) {
        null
    } else {
        val buffer = plane.buffer
        val row = ByteArray(rowStride)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val readable = minOf(rowStride, buffer.remaining())
            if (readable <= 0) break
            buffer.get(row, 0, readable)
            for (x in 0 until width) {
                val v = row[x * pixelStride].toInt() and 0xFF
                pixels[y * width + x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        val raw = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        if (rotationDegrees % 360 != 0) {
            val m = android.graphics.Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
            if (rotated != raw) raw.recycle()
            rotated
        } else {
            raw
        }
    }
} catch (t: Throwable) {
    null
}
