package com.ragab.scannerphoto.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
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

    /** Returns the stamped copy, or null when the picture could not be read. */
    fun stamp(context: Context, source: Uri): Uri? {
        val bitmap = try {
            context.contentResolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it) }
        } catch (t: Throwable) {
            null
        } ?: return null

        val stamped = try {
            draw(bitmap)
        } catch (t: Throwable) {
            null
        }
        bitmap.recycle()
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
