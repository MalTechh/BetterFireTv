package app.betterfiretv.integrations

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import app.betterfiretv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Self-update from GitHub Releases. Safety: the downloaded APK must be signed with the
 * same certificate as the running app, and Android's installer always asks the user to
 * confirm. Rollback stays available via `tools/bftv rollback`.
 */
object Updater {
    data class Release(val versionName: String, val versionCode: Int, val apkUrl: String, val notes: String)

    private val json = Json { ignoreUnknownKeys = true }

    fun codeOf(v: String): Int? = runCatching {
        v.removePrefix("v").split(".").map { it.toInt() }.let { (a, b, c) -> a * 10000 + b * 100 + c }
    }.getOrNull()

    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val r = Http.request("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest",
            headers = mapOf("Accept" to "application/vnd.github+json", "User-Agent" to "BetterFireTV-updater"))
        if (r.code != 200) return@withContext null
        val o = json.parseToJsonElement(r.body).jsonObject
        val tag = o["tag_name"]?.jsonPrimitive?.content ?: return@withContext null
        val code = codeOf(tag) ?: return@withContext null
        val apk = o["assets"]?.jsonArray?.map { it.jsonObject }
            ?.firstOrNull { it["name"]?.jsonPrimitive?.content?.endsWith(".apk") == true }
            ?.get("browser_download_url")?.jsonPrimitive?.content ?: return@withContext null
        Release(tag.removePrefix("v"), code, apk, o["body"]?.jsonPrimitive?.content.orEmpty())
    }

    fun isNewer(r: Release) = r.versionCode > BuildConfig.VERSION_CODE

    /** Downloads and verifies; returns the APK file or throws with a user-readable message. */
    suspend fun download(context: Context, r: Release): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val f = File(dir, "BetterFireTV-${r.versionName}.apk")
        var url = r.apkUrl
        repeat(5) { // follow GitHub's redirects to the CDN
            val c = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false; connectTimeout = 8000; readTimeout = 30000
                setRequestProperty("User-Agent", "BetterFireTV-updater")
            }
            try {
                when (c.responseCode) {
                    in 300..399 -> { url = c.getHeaderField("Location") ?: error("Bad redirect") }
                    200 -> { c.inputStream.use { i -> f.outputStream().use { i.copyTo(it) } }; return@repeat }
                    else -> error("Download failed (${c.responseCode})")
                }
            } finally { c.disconnect() }
            if (f.exists() && f.length() > 0) return@repeat
        }
        check(f.length() > 0) { "Download failed" }
        verify(context, f)
        f
    }

    @Suppress("DEPRECATION")
    private fun verify(context: Context, apk: File) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val info = pm.getPackageArchiveInfo(apk.path, flags) ?: error("Not a valid APK")
        check(info.packageName == context.packageName) { "Update is for a different app" }
        fun certs(pi: android.content.pm.PackageInfo): Set<String> {
            val sigs = if (Build.VERSION.SDK_INT >= 28) pi.signingInfo?.apkContentsSigners else pi.signatures
            return sigs.orEmpty().map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).joinToString("") { b -> "%02x".format(b) } }.toSet()
        }
        val mine = certs(pm.getPackageInfo(context.packageName, flags))
        val theirs = runCatching { certs(info) }.getOrDefault(emptySet())
        // Some Android versions can't read certificates from an un-installed archive. The
        // system installer independently refuses updates signed with a different key, so an
        // empty read is not fatal; a readable mismatch is.
        if (theirs.isEmpty()) android.util.Log.i("BFTV/Update", "archive certs unreadable; relying on installer signature check")
        check(theirs.isEmpty() || theirs == mine) { "Update isn't signed with BetterFireTV's key — not installing" }
    }

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        @Suppress("DEPRECATION")
        val i = Intent(Intent.ACTION_INSTALL_PACKAGE).setData(uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(i)
    }
}
