package app.betterfiretv.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.betterfiretv.ui.theme.Ink
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Clock that recomposes once per minute (aligned to the minute boundary), not per second. */
@Composable
fun Clock(use24h: Boolean, modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - (System.currentTimeMillis() % 60_000) + 50)
            now = System.currentTimeMillis()
        }
    }
    val time = remember(now, use24h) { SimpleDateFormat(if (use24h) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now)) }
    val date = remember(now) { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(now)) }
    Column(modifier, horizontalAlignment = Alignment.End) {
        Text(time, style = MaterialTheme.typography.displayLarge, color = Ink.primary)
        Text(date.uppercase(), style = MaterialTheme.typography.labelLarge, color = Ink.secondary)
    }
}

@Composable
fun IconPill(@DrawableRes icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(50), scale = 1.1f, glow = false) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(icon), null, Modifier.size(18.dp), colorFilter = ColorFilter.tint(Ink.primary))
            Text(label, style = MaterialTheme.typography.titleMedium, color = Ink.primary, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, color = Ink.secondary)
        if (trailing != null) Text("   $trailing", style = MaterialTheme.typography.labelMedium, color = Ink.tertiary)
    }
}

data class MenuAction(val label: String, val onClick: () -> Unit)

/** Modal action sheet (long-press menus). Back dismisses. */
@Composable
fun ActionMenu(title: String, subtitle: String? = null, actions: List<MenuAction>, onDismiss: () -> Unit) {
    val first = remember { FocusRequester() }
    // The menu opens while OK is still held (long-press). Ignore OK until a fresh press,
    // otherwise the held key's repeats/release would "click" the first item.
    val armed = remember { booleanArrayOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.onPreviewKeyEvent { e ->
                val k = e.nativeKeyEvent
                val ok = k.keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER || k.keyCode == android.view.KeyEvent.KEYCODE_ENTER ||
                    k.keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                if (!ok) return@onPreviewKeyEvent false
                if (k.action == android.view.KeyEvent.ACTION_DOWN && k.repeatCount == 0) armed[0] = true
                !armed[0]
            }.width(420.dp).background(Ink.scrim, RoundedCornerShape(20.dp)).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = Ink.primary)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Ink.tertiary)
            Box(Modifier.size(8.dp))
            actions.forEachIndexed { i, a ->
                FocusSurface(
                    onClick = { onDismiss(); a.onClick() },
                    modifier = Modifier.fillMaxWidth().let { if (i == 0) it.focusRequester(first) else it },
                    shape = RoundedCornerShape(12.dp), scale = 1.02f, glow = false,
                ) {
                    Text(a.label, style = MaterialTheme.typography.titleMedium, color = Ink.primary,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp))
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

@Composable
fun StatusDot(ok: Boolean?, modifier: Modifier = Modifier) {
    val c = when (ok) {
        true -> androidx.compose.ui.graphics.Color(0xFF4ADE80)
        false -> androidx.compose.ui.graphics.Color(0xFFF87171)
        null -> androidx.compose.ui.graphics.Color(0x66FFFFFF) // optional / not set up
    }
    Box(modifier.size(10.dp).background(c, CircleShape))
}
