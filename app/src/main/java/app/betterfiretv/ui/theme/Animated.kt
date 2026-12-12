package app.betterfiretv.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.withFrameNanos
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Gentle animated backgrounds. Cheap by design: a few dozen shapes, ~30 fps, drawn in the
 * draw phase only (no recomposition), and the clock runs only while the launcher is on
 * screen — nothing animates behind apps or video.
 */
enum class Motion { SNOW, FIREFLIES, BUBBLES }

private class Particle(val x: Float, val y: Float, val size: Float, val speed: Float, val phase: Float)

private fun particles(n: Int, seed: Int) = Random(seed).let { r ->
    List(n) { Particle(r.nextFloat(), r.nextFloat(), r.nextFloat(), 0.5f + r.nextFloat(), r.nextFloat() * 2f * PI.toFloat()) }
}

@Composable
fun AnimatedLayer(motion: Motion, modifier: Modifier = Modifier) {
    val time = remember { mutableFloatStateOf(0f) } // seconds
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = 0L
            var start = -1L
            while (true) {
                withFrameNanos { now ->
                    if (start < 0) start = now - (time.floatValue * 1e9f).toLong()
                    if (now - last >= 33_000_000L) { last = now; time.floatValue = (now - start) / 1e9f }
                }
            }
        }
    }
    val parts = remember(motion) {
        when (motion) { Motion.SNOW -> particles(70, 7); Motion.FIREFLIES -> particles(34, 11); Motion.BUBBLES -> particles(26, 23) }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = time.floatValue
        when (motion) {
            Motion.SNOW -> snow(parts, t)
            Motion.FIREFLIES -> fireflies(parts, t)
            Motion.BUBBLES -> bubbles(parts, t)
        }
    }
}

private fun wrap(v: Float) = ((v % 1f) + 1f) % 1f

private fun DrawScope.snow(ps: List<Particle>, t: Float) {
    val w = size.width; val h = size.height
    for (p in ps) {
        val depth = 0.35f + p.size * 0.65f // nearer flakes are bigger, faster, brighter
        val y = wrap(p.y + t * 0.035f * p.speed * depth)
        val x = wrap(p.x + 0.018f * sin(t * 0.6f * p.speed + p.phase) + t * 0.004f)
        val r = (1.6f + 4.2f * depth) * (h / 1080f)
        drawCircle(Color.White.copy(alpha = 0.25f + 0.55f * depth), r, Offset(x * w, y * h * 1.04f - 0.02f * h))
    }
}

private fun DrawScope.fireflies(ps: List<Particle>, t: Float) {
    val w = size.width; val h = size.height
    for (p in ps) {
        val x = wrap(p.x + 0.03f * sin(t * 0.21f * p.speed + p.phase) + t * 0.002f * (p.speed - 1f))
        val y = 0.25f + 0.75f * wrap(p.y + 0.025f * sin(t * 0.17f * p.speed + p.phase * 1.7f))
        val pulse = (0.5f + 0.5f * sin(t * (0.8f + p.speed) + p.phase)).let { it * it }
        val c = Offset(x * w, y * h)
        val glow = (14f + 16f * p.size) * (h / 1080f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE27A).copy(alpha = 0.55f * pulse), Color.Transparent), c, glow), glow, c)
        drawCircle(Color(0xFFFFF4C2).copy(alpha = 0.35f + 0.65f * pulse), 2.2f * (h / 1080f), c)
    }
}

private val bubbleColors = listOf(Color(0xFFFFB3D9), Color(0xFFB8C6FF), Color(0xFFA8F0E0), Color(0xFFFFE0A8))

private fun DrawScope.bubbles(ps: List<Particle>, t: Float) {
    val w = size.width; val h = size.height
    ps.forEachIndexed { i, p ->
        val r = (18f + 46f * p.size) * (h / 1080f)
        val y = 1f - wrap(p.y + t * 0.018f * p.speed)
        val x = p.x + 0.02f * sin(t * 0.5f * p.speed + p.phase)
        val c = Offset(x * w, y * (h + 2 * r) - r)
        val col = bubbleColors[i % bubbleColors.size]
        drawCircle(col.copy(alpha = 0.10f), r, c)
        drawCircle(col.copy(alpha = 0.45f), r, c, style = Stroke(width = 2f * (h / 1080f)))
        drawCircle(Color.White.copy(alpha = 0.55f), r * 0.18f, Offset(c.x - r * 0.38f, c.y - r * 0.38f))
    }
}
