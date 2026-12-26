package com.ragab.scannerphoto.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes the date and time onto a captured photo, the way the «الطابع الزمني» tool promises.
 * The stamp is drawn into the picture itself, so it survives crop, filters and export.
 */
object Stamper {

    private const val MAX_SIDE = 2200

    /** Returns the stamped copy, or null when the picture could not be read. */
    fun stamp(context: Context, source: Uri): Uri? {
        val bitmap = com.ragab.scannerphoto.ui.PageEditor.load(context, source, MAX_SIDE)
            ?: return null

        // The stamped copy has no EXIF of its own, so the picture has to be upright before the
        // stamp goes on - otherwise a photo taken with the phone turned reaches the crop screen
        // lying on its side, with the frame and the detector working in the wrong space.
        val upright = oriented(context, source, bitmap)
        val stamped = try {
            draw(upright)
        } catch (t: Throwable) {
            null
        }
        upright.recycle()
        val result = stamped ?: return null

        val file = File(context.cacheDir, "stamp-${System.currentTimeMillis()}.jpg")
        val ok = try {
            FileOutputStream(file).use { out ->
                result.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
        } catch (t: Throwable) {
            false
        }
        result.recycle()
        return if (ok) Uri.fromFile(file) else null
    }

    /** The picture the right way up, whatever the phone's EXIF orientation says. */
    private fun oriented(context: Context, source: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = context.contentResolver.openInputStream(source)?.use { stream ->
                android.media.ExifInterface(stream).getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL
                )
            } ?: android.media.ExifInterface.ORIENTATION_NORMAL
            val matrix = Matrix()
            when (orientation) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                android.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.postScale(-1f, 1f)
                }
                android.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.postScale(-1f, 1f)
                }
                else -> return bitmap
            }
            val out = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (out != bitmap) bitmap.recycle()
            out
        } catch (t: Throwable) {
            bitmap
        }
    }

    private fun draw(source: Bitmap): Bitmap {
        val bitmap = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(bitmap)
        val height = bitmap.height.toFloat()
        val text = SimpleDateFormat("d MMM yyyy  •  h:mm a", Locale("ar", "EG")).format(Date())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = height * 0.032f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(height * 0.006f, 0f, height * 0.004f, Color.argb(190, 0, 0, 0))
        }
        val margin = height * 0.035f
        val width = paint.measureText(text)
        val padX = height * 0.022f
        val padY = height * 0.016f
        val barLeft = bitmap.width - width - margin - padX * 2f
        val barTop = bitmap.height - paint.textSize - margin - padY * 2f
        val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 0, 0, 0) }
        val radius = height * 0.018f
        canvas.drawRoundRect(
            barLeft, barTop,
            bitmap.width - margin, bitmap.height - margin,
            radius, radius, bar
        )
        canvas.drawText(text, barLeft + padX, bitmap.height - margin - padY - paint.descent(), paint)
        return bitmap
    }
}
