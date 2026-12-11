package app.betterfiretv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.betterfiretv.data.AppsRepository
import app.betterfiretv.data.Demo
import app.betterfiretv.data.KnownApps
import app.betterfiretv.data.TvApp
import app.betterfiretv.data.WatchEntry
import app.betterfiretv.integrations.ArtworkCache
import app.betterfiretv.ui.theme.Ink
import app.betterfiretv.ui.theme.LocalAccent

val CardShape = RoundedCornerShape(14.dp)

/** Focusable surface with the launcher's focus language: lift, accent ring, soft glow. */
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    scale: Float = 1.07f,
    shape: RoundedCornerShape = CardShape,
    container: Color = Ink.surface,
    content: @Composable BoxScope.() -> Unit,
) {
    val accent = LocalAccent.current
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = container,
            focusedContainerColor = container,
            pressedContainerColor = container,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scale),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(3.dp, accent), shape = shape),
        ),
        glow = ClickableSurfaceDefaults.glow(focusedGlow = Glow(accent.copy(alpha = 0.55f), 18.dp)),
        content = content,
    )
}

@Composable
fun AppTile(
    app: TvApp,
    repo: AppsRepository,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 184.dp,
    onLongClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
) {
    val art by produceState<ImageBitmap?>(null, app.packageName) { value = repo.artwork(app) }
    val brand = KnownApps.service(app.packageName)
    FocusSurface(
        onClick = onClick, onLongClick = onLongClick,
        modifier = modifier.size(width, width * 9 / 16),
        container = brand?.let { Color(it.color).copy(alpha = 0.22f) } ?: Ink.surface,
    ) {
        val a = art
        when {
            a != null && app.hasBanner ->
                Image(a, app.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            a != null -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(a, null, Modifier.padding(top = 16.dp).size(width * 0.26f))
                Text(app.label, style = MaterialTheme.typography.bodyMedium, color = Ink.primary, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
            }
            else -> LabelTile(app.label)
        }
        if (highlighted) Box(Modifier.fillMaxSize().background(LocalAccent.current.copy(alpha = 0.25f)))
    }
}

@Composable
private fun LabelTile(label: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.titleLarge, color = Ink.primary, textAlign = TextAlign.Center,
            maxLines = 2, modifier = Modifier.padding(12.dp))
    }
}

/** Demo-mode placeholder for a streaming service that isn't installed on this emulator. */
@Composable
fun SampleAppTile(s: KnownApps.Service, modifier: Modifier = Modifier, width: Dp = 184.dp, onClick: () -> Unit = {}) {
    FocusSurface(onClick = onClick, modifier = modifier.size(width, width * 9 / 16),
        container = Color(s.color).copy(alpha = 0.85f)) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.35f)))))
        Text(s.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White,
            modifier = Modifier.align(Alignment.Center))
        SampleBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
    }
}

@Composable
fun SampleBadge(modifier: Modifier = Modifier) {
    Text("SAMPLE", style = MaterialTheme.typography.labelMedium, color = Color.Black,
        modifier = modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xFFFFD54F)).padding(horizontal = 6.dp, vertical = 2.dp))
}

@Composable
fun WatchCard(
    entry: WatchEntry,
    appLabel: String,
    cache: ArtworkCache,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 300.dp,
) {
    val art by produceState<ImageBitmap?>(null, entry.id, entry.artworkUrl) {
        value = if (Demo.isDemo(entry)) null else cache.load(entry.id, entry.artworkUrl)
    }
    Column(modifier.size(width, width * 9 / 16 + 52.dp)) {
        FocusSurface(onClick = onClick, onLongClick = onLongClick, modifier = Modifier.size(width, width * 9 / 16)) {
            EntryArtwork(entry, art, appLabel)
            ProgressBar(entry.progress, Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(12.dp))
            if (Demo.isDemo(entry)) SampleBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        Text(entry.title, style = MaterialTheme.typography.titleMedium, color = Ink.primary, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp, start = 2.dp))
        Text(listOfNotNull(appLabel, entry.subtitle).joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium,
            color = Ink.tertiary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 2.dp, top = 2.dp))
    }
}

@Composable
fun EntryArtwork(entry: WatchEntry, art: ImageBitmap?, appLabel: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        if (art != null) {
            Image(art, entry.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            // Typographic fallback: brand-tinted gradient with the title.
            val demo = Demo.art[entry.id]
            val c1 = demo?.let { Color(it.from) } ?: KnownApps.service(entry.packageName)?.let { Color(it.color).copy(alpha = 0.55f) } ?: Color(0xFF1B2030)
            val c2 = demo?.let { Color(it.to) } ?: Color(0xFF0C0E16)
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(c2, c1))))
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp).padding(bottom = 14.dp)) {
                Text(appLabel.uppercase(), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                Text(entry.title, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))))
    }
}

@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    if (progress <= 0f) return
    Box(modifier.height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f))) {
        Box(Modifier.fillMaxWidth(progress).height(4.dp).background(LocalAccent.current))
    }
}
