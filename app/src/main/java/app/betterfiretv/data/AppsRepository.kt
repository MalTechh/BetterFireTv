package app.betterfiretv.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TvApp(
    val packageName: String,
    val label: String,
    val activity: String,
    val hasBanner: Boolean,
    val isSystem: Boolean = false,
) {
    val isStreaming get() = KnownApps.isStreaming(packageName)
}

/**
 * Discovers launchable apps (Leanback first, then regular launcher activities) and serves
 * downscaled banner/icon bitmaps from a small LRU cache to keep memory low on slow TVs.
 */
class AppsRepository private constructor(private val context: Context) {
    private val pm = context.packageManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _apps = MutableStateFlow<List<TvApp>>(emptyList())
    val apps: StateFlow<List<TvApp>> = _apps

    // ~6 MB worth of 320x180 ARGB banners.
    private val art = object : LruCache<String, ImageBitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            i.data?.schemeSpecificPart?.let { art.remove(it) }
            refresh()
        }
    }
    private var registered = false

    fun start() {
        if (!registered) {
            val f = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            context.registerReceiver(receiver, f)
            registered = true
        }
        refresh()
    }

    fun refresh() {
        scope.launch { _apps.value = query() }
    }

    private fun query(): List<TvApp> {
        val seen = LinkedHashMap<String, TvApp>()
        fun add(category: String, banner: Boolean) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
            for (ri in pm.queryIntentActivities(intent, 0)) {
                val ai: ActivityInfo = ri.activityInfo ?: continue
                if (ai.packageName == context.packageName || ai.packageName in seen) continue
                if (!ai.enabled || !ai.applicationInfo.enabled) continue
                seen[ai.packageName] = TvApp(
                    packageName = ai.packageName,
                    label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { ai.packageName },
                    activity = ai.name,
                    hasBanner = banner && (ai.banner != 0 || ai.applicationInfo.banner != 0),
                    isSystem = ai.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0,
                )
            }
        }
        add(Intent.CATEGORY_LEANBACK_LAUNCHER, banner = true)
        add(Intent.CATEGORY_LAUNCHER, banner = false)
        return seen.values.sortedWith(compareBy<TvApp>({ KnownApps.priority(it.packageName) }, { it.label.lowercase() }))
    }

    /** Banner (16:9) if the app provides one, otherwise its icon. Off the main thread. */
    suspend fun artwork(app: TvApp): ImageBitmap? {
        art.get(app.packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val ai = pm.getActivityInfo(android.content.ComponentName(app.packageName, app.activity), 0)
                val d: Drawable = (if (app.hasBanner) ai.loadBanner(pm) else null) ?: ai.loadIcon(pm)
                val bmp = if (app.hasBanner) render(d, 320, 180) else render(d, 144, 144)
                bmp.asImageBitmap().also { art.put(app.packageName, it) }
            }.getOrNull()
        }
    }

    private fun render(d: Drawable, w: Int, h: Int): Bitmap {
        if (d is BitmapDrawable && d.bitmap != null && d.bitmap.width <= w * 2) {
            return Bitmap.createScaledBitmap(d.bitmap, w, h, true)
        }
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, w, h)
        d.draw(Canvas(b))
        return b
    }

    fun launchIntent(app: TvApp): Intent =
        pm.getLeanbackLaunchIntentForPackage(app.packageName)
            ?: pm.getLaunchIntentForPackage(app.packageName)
            ?: Intent(Intent.ACTION_MAIN).setClassName(app.packageName, app.activity)

    fun isInstalled(pkg: String) = runCatching { pm.getPackageInfo(pkg, 0); true }.getOrDefault(false)

    companion object {
        @Volatile private var instance: AppsRepository? = null
        fun get(context: Context) = instance ?: synchronized(this) {
            instance ?: AppsRepository(context.applicationContext).also { instance = it }
        }
    }
}
