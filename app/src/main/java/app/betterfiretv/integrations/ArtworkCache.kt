package app.betterfiretv.integrations

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Tiny image pipeline (no third-party loader, to keep the APK and heap small):
 *  - captured media-session art -> files/art/<id>.jpg (480x270 max)
 *  - remote art (Plex)          -> cache/art/<sha1>.jpg
 * Decoded images are kept in a ~8 MB LRU.
 */
class ArtworkCache private constructor(context: Context) {
    private val artDir = File(context.filesDir, "art").apply { mkdirs() }
    private val remoteDir = File(context.cacheDir, "art").apply { mkdirs() }
    private val mem = object : LruCache<String, ImageBitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun save(id: String, bmp: Bitmap) {
        runCatching {
            val scaled = downscale(bmp, MAX_W, MAX_H)
            File(artDir, "$id.jpg").outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            mem.remove(id)
        }
    }

    fun delete(id: String) { File(artDir, "$id.jpg").delete(); mem.remove(id) }

    fun hasLocal(id: String) = File(artDir, "$id.jpg").exists()

    /** Local capture first, then remote URL. Returns null if neither is available. */
    suspend fun load(id: String, url: String?, headers: Map<String, String> = emptyMap()): ImageBitmap? {
        mem.get(id)?.let { return it }
        return withContext(Dispatchers.IO) {
            val local = File(artDir, "$id.jpg")
            val file = when {
                local.exists() -> local
                url != null -> fetch(url, headers)
                else -> null
            } ?: return@withContext null
            decode(file)?.asImageBitmap()?.also { mem.put(id, it) }
        }
    }

    private fun fetch(url: String, headers: Map<String, String>): File? {
        val f = File(remoteDir, sha1(url) + ".jpg")
        if (f.exists() && f.length() > 0) return f
        return runCatching {
            val c = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000; readTimeout = 8000
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                if (c.responseCode != 200) return null
                val bmp = c.inputStream.use { BitmapFactory.decodeStream(it) } ?: return null
                val scaled = downscale(bmp, MAX_W, MAX_H)
                f.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                f
            } finally { c.disconnect() }
        }.getOrNull()
    }

    private fun decode(f: File): Bitmap? = runCatching {
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 })
    }.getOrNull()

    /** Removes cached art for entries that no longer exist. */
    fun prune(liveIds: Set<String>) {
        artDir.listFiles()?.forEach { if (it.nameWithoutExtension !in liveIds) it.delete() }
        val files = remoteDir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        files.drop(120).forEach { it.delete() }
    }

    companion object {
        private const val MAX_W = 480
        private const val MAX_H = 270

        fun downscale(b: Bitmap, maxW: Int, maxH: Int): Bitmap {
            val s = minOf(maxW.toFloat() / b.width, maxH.toFloat() / b.height, 1f)
            return if (s >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * s).toInt(), (b.height * s).toInt(), true)
        }

        private fun sha1(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

        @Volatile private var instance: ArtworkCache? = null
        fun get(c: Context) = instance ?: synchronized(this) { instance ?: ArtworkCache(c.applicationContext).also { instance = it } }
    }
}
