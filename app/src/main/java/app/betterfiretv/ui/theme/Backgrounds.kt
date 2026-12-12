package app.betterfiretv.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import app.betterfiretv.data.ThemePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** A background preset: a base colour plus soft light "blooms" placed in unit coordinates. */
data class BackgroundPreset(
    val id: String,
    val name: String,
    val base: Color,
    val blooms: List<Triple<Offset, Float, Color>>,
    val motion: Motion? = null,
)

val Backgrounds = listOf(
    BackgroundPreset("aurora", "Aurora", Color(0xFF070A14), listOf(
        Triple(Offset(0.15f, 0.0f), 0.85f, Color(0xFF2B4BFF).copy(alpha = 0.55f)),
        Triple(Offset(0.85f, 0.2f), 0.7f, Color(0xFF8A3FFC).copy(alpha = 0.45f)),
        Triple(Offset(0.6f, 1.05f), 0.8f, Color(0xFF00C2A8).copy(alpha = 0.30f)),
    )),
    BackgroundPreset("ember", "Ember", Color(0xFF0E0807), listOf(
        Triple(Offset(0.1f, 0.1f), 0.8f, Color(0xFFFF6A3D).copy(alpha = 0.42f)),
        Triple(Offset(0.9f, 0.9f), 0.85f, Color(0xFFB0124F).copy(alpha = 0.40f)),
        Triple(Offset(0.7f, 0.0f), 0.5f, Color(0xFFFFC46B).copy(alpha = 0.22f)),
    )),
    BackgroundPreset("lagoon", "Lagoon", Color(0xFF041012), listOf(
        Triple(Offset(0.0f, 0.6f), 0.9f, Color(0xFF00A3A3).copy(alpha = 0.40f)),
        Triple(Offset(0.95f, 0.05f), 0.7f, Color(0xFF2E7CF6).copy(alpha = 0.38f)),
    )),
    BackgroundPreset("dusk", "Dusk", Color(0xFF0C0814), listOf(
        Triple(Offset(0.5f, 1.1f), 1.0f, Color(0xFFFF5E87).copy(alpha = 0.35f)),
        Triple(Offset(0.2f, 0.0f), 0.7f, Color(0xFF5B3BFF).copy(alpha = 0.40f)),
    )),
    BackgroundPreset("forest", "Forest", Color(0xFF060C08), listOf(
        Triple(Offset(0.2f, 0.9f), 0.9f, Color(0xFF1F8F4E).copy(alpha = 0.38f)),
        Triple(Offset(0.9f, 0.1f), 0.6f, Color(0xFFB6D36B).copy(alpha = 0.18f)),
    )),
    BackgroundPreset("graphite", "Graphite", Color(0xFF0B0C0F), listOf(
        Triple(Offset(0.5f, -0.1f), 1.1f, Color(0xFF9AA3B5).copy(alpha = 0.16f)),
    )),
    BackgroundPreset("black", "OLED Black", Color.Black, emptyList()),
    // Animated (only animate while the launcher is visible).
    BackgroundPreset("snow", "Snowfall (animated)", Color(0xFF0A1226), listOf(
        Triple(Offset(0.85f, 0.08f), 0.35f, Color(0xFFDDE6FF).copy(alpha = 0.22f)), // moon glow
        Triple(Offset(0.2f, 1.1f), 1.0f, Color(0xFF3B5BDB).copy(alpha = 0.30f)),
    ), Motion.SNOW),
    BackgroundPreset("fireflies", "Fireflies (animated)", Color(0xFF060E0C), listOf(
        Triple(Offset(0.5f, 1.15f), 1.0f, Color(0xFF1E6B4A).copy(alpha = 0.40f)),
        Triple(Offset(0.1f, 0.0f), 0.7f, Color(0xFF2B3A7A).copy(alpha = 0.30f)),
    ), Motion.FIREFLIES),
    BackgroundPreset("bubbles", "Bubbles (animated)", Color(0xFF1A1030), listOf(
        Triple(Offset(0.15f, 0.1f), 0.8f, Color(0xFFFF7EB6).copy(alpha = 0.30f)),
        Triple(Offset(0.9f, 0.9f), 0.8f, Color(0xFF7E8CFF).copy(alpha = 0.32f)),
    ), Motion.BUBBLES),
)

fun presetFor(id: String) = Backgrounds.firstOrNull { it.id == id } ?: Backgrounds.first()

@Composable
fun LauncherBackground(theme: ThemePrefs, modifier: Modifier = Modifier) {
    val stamp = theme.customImage?.let { File(it).lastModified() } ?: 0L
    val custom: ImageBitmap? by produceState<ImageBitmap?>(null, theme.customImage, stamp) {
        value = theme.customImage?.let { path ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(path)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(f.path, bounds)
                    var sample = 1
                    while (bounds.outWidth / (sample * 2) >= 1280) sample *= 2
                    BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply {
                        inSampleSize = sample; inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                    })?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    Box(modifier.fillMaxSize()) {
        val img = custom
        if (img != null && theme.background == CustomBackground.ID) {
            Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            val p = presetFor(theme.background)
            Canvas(Modifier.fillMaxSize().background(p.base)) {
                val d = maxOf(size.width, size.height)
                p.blooms.forEach { (o, r, c) ->
                    val center = Offset(o.x * size.width, o.y * size.height)
                    drawRect(Brush.radialGradient(listOf(c, Color.Transparent), center, r * d))
                }
            }
            p.motion?.let { AnimatedLayer(it) }
        }
        // Readability scrim: user-controlled dim plus a gentle bottom fade for rows.
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = theme.dim.coerceIn(0f, 0.9f))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color.Transparent, 0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))))
    }
}
