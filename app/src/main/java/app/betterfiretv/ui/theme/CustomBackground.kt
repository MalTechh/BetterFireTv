package app.betterfiretv.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/**
 * "Your photo" backgrounds. `tools/bftv background <image>` pushes a picture into the app's
 * external files dir; [import] downsizes it (max 1920 px wide) into private storage.
 * Each TV keeps its own copy at the same path, so the synced theme works everywhere.
 */
object CustomBackground {
    const val ID = "custom"

    fun file(c: Context) = File(c.filesDir, "background.jpg")
    fun exists(c: Context) = file(c).let { it.exists() && it.length() > 0 }

    /** Returns the stored path, or null if no importable image was found. */
    fun import(c: Context): String? {
        val src = c.getExternalFilesDir(null)?.listFiles()
            ?.firstOrNull { it.name.startsWith("background-import") } ?: return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(src.path, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 1920) sample *= 2
            val bmp = BitmapFactory.decodeFile(src.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
            val scale = minOf(1f, 1920f / bmp.width)
            val out = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
            val dest = file(c)
            dest.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            dest.absolutePath
        } finally {
            src.delete()
        }
    }

    fun remove(c: Context) { file(c).delete() }
}
