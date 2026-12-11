package app.betterfiretv.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.betterfiretv.ui.HomeUi
import app.betterfiretv.ui.Permissions
import app.betterfiretv.ui.components.FocusSurface
import app.betterfiretv.ui.components.StatusDot
import app.betterfiretv.ui.theme.Ink

/**
 * First-run welcome + setup checklist.
 *
 * REMOVABLE: this feature is self-contained. To remove it, delete this `onboarding` folder,
 * the `Onboarding` block in ui/Root.kt, and (optionally) `welcomeSeen` in data/Model.kt.
 * To disable without deleting, set [Onboarding.ENABLED] = false.
 */
object Onboarding {
    const val ENABLED = true
    fun shouldShow(ui: HomeUi) = ENABLED && ui.loaded && !ui.state.local.welcomeSeen
}

@Composable
fun WelcomeScreen(ui: HomeUi, perms: Permissions, onDone: () -> Unit, onSettings: () -> Unit) {
    val local = ui.state.local
    val start = remember { FocusRequester() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(640.dp).background(Ink.scrim, RoundedCornerShape(24.dp)).padding(36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Welcome to BetterFireTV", style = MaterialTheme.typography.displayMedium, color = Ink.primary)
            Text("Your new home screen. Here's what's set up on this TV:", style = MaterialTheme.typography.bodyLarge, color = Ink.secondary)
            Spacer(Modifier.padding(2.dp))
            Check(perms.homeRedirect && local.homeRedirect, "Home button opens BetterFireTV",
                if (perms.homeRedirect) "Ready" else "Run 'tools/bftv setup' from your computer")
            Check(perms.mediaSessions, "Continue watching",
                if (perms.mediaSessions) "Things you play will appear on Home" else "Run 'tools/bftv setup' from your computer")
            Check(if (local.plex?.serverName != null) true else null, "Plex (optional)",
                local.plex?.serverName?.let { "Linked to $it" } ?: "Link later in Settings › Continue watching")
            Check(if (local.householdCode != null) true else null, "Sync with your other TVs (optional)",
                if (local.householdCode != null) "Household ${local.householdCode}" else "Set up later in Settings › Sync")
            Text("Hold OK on any app or card for options. Press Home anytime to come back here.",
                style = MaterialTheme.typography.bodyMedium, color = Ink.tertiary, modifier = Modifier.padding(top = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                Pill("Get started", Modifier.focusRequester(start), onDone)
                Pill("Open Settings", onClick = onSettings)
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { start.requestFocus() } }
}

@Composable
private fun Check(ok: Boolean?, title: String, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusDot(ok)
        Column(Modifier.padding(start = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink.primary)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = Ink.tertiary)
        }
    }
}

@Composable
private fun Pill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusSurface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(50), scale = 1.06f, glow = false) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = Ink.primary, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
    }
}
