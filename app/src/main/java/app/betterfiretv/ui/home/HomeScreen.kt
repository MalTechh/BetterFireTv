package app.betterfiretv.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.betterfiretv.R
import app.betterfiretv.data.Demo
import app.betterfiretv.data.KnownApps
import app.betterfiretv.data.TvApp
import app.betterfiretv.data.WatchEntry
import app.betterfiretv.ui.HomeUi
import app.betterfiretv.ui.LauncherViewModel
import app.betterfiretv.ui.Permissions
import app.betterfiretv.ui.Screen
import app.betterfiretv.ui.components.ActionMenu
import app.betterfiretv.ui.components.AppTile
import app.betterfiretv.ui.components.Clock
import app.betterfiretv.ui.components.FocusSurface
import app.betterfiretv.ui.components.IconPill
import app.betterfiretv.ui.components.MenuAction
import app.betterfiretv.ui.components.ProgressBar
import app.betterfiretv.ui.components.SampleAppTile
import app.betterfiretv.ui.components.SampleBadge
import app.betterfiretv.ui.components.SectionTitle
import app.betterfiretv.ui.components.WatchCard
import app.betterfiretv.ui.theme.Ink
import app.betterfiretv.ui.theme.LocalAccent

private val H_PAD = 48.dp
private val APP_W = 156.dp

@Composable
fun HomeScreen(vm: LauncherViewModel, ui: HomeUi, perms: Permissions) {
    val theme = ui.state.synced.theme.value
    val demo = ui.state.local.demoMode
    var hero by remember { mutableStateOf<WatchEntry?>(null) }
    var menuEntry by remember { mutableStateOf<WatchEntry?>(null) }
    var menuApp by remember { mutableStateOf<TvApp?>(null) }
    var moving by remember { mutableStateOf<String?>(null) }
    var showInputs by remember { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }
    val shownHero = hero ?: ui.continueWatching.firstOrNull()

    Box(Modifier.fillMaxSize()) {

        Column(Modifier.fillMaxSize().padding(top = 30.dp, bottom = 24.dp)) {
            // Top band: focused title on the left, clock + actions on the right.
            Row(Modifier.fillMaxWidth().padding(horizontal = H_PAD), verticalAlignment = Alignment.Top) {
                HeroInfo(shownHero, ui, Modifier.weight(1f).padding(top = 18.dp, end = 32.dp))
                Column(horizontalAlignment = Alignment.End) {
                    if (theme.showClock) Clock(theme.use24h)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                        val upd by vm.availableUpdate.collectAsState()
                        upd?.let { r -> IconPill(R.drawable.ic_add, "Update", { vm.installUpdate() }) }
                        homeIssue(vm, ui, perms)?.let { msg ->
                            WarningPill(msg) { vm.screen.value = Screen.SETTINGS }
                        }
                        if (ui.inputs.isNotEmpty()) IconPill(R.drawable.ic_input, "Inputs", { showInputs = true })
                        IconPill(R.drawable.ic_apps, "Apps", { vm.screen.value = Screen.APPS })
                        IconPill(R.drawable.ic_settings, "Settings", { vm.screen.value = Screen.SETTINGS })
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            SectionTitle("Continue watching", Modifier.padding(start = H_PAD, bottom = 12.dp))
            if (ui.continueWatching.isEmpty()) {
                EmptyContinue(perms, Modifier.padding(horizontal = H_PAD), firstFocus) { vm.screen.value = Screen.SETTINGS }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = H_PAD, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    itemsIndexed(ui.continueWatching, key = { _, e -> e.id }) { i, e ->
                        WatchCard(
                            entry = e,
                            appLabel = appLabel(e, ui),
                            cache = vm.artwork,
                            onClick = { vm.resume(e) },
                            onLongClick = { menuEntry = e },
                            width = 244.dp,
                            modifier = Modifier
                                .onFocusChanged { if (it.isFocused) hero = e }
                                .let { m -> if (i == 0) m.focusRequester(firstFocus) else m },
                        )
                    }
                }
            }

            SectionTitle("Your apps", Modifier.padding(start = H_PAD, top = 14.dp, bottom = 12.dp),
                trailing = if (moving != null) "◀ ▶ to move · OK to finish" else null)
            LazyRow(
                contentPadding = PaddingValues(horizontal = H_PAD, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(ui.favorites, key = { it.packageName }) { app ->
                    val isMoving = moving == app.packageName
                    AppTile(
                        app, vm.apps,
                        onClick = { if (isMoving) moving = null else vm.launch(app) },
                        onLongClick = { menuApp = app },
                        highlighted = isMoving,
                        width = APP_W,
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            if (!isMoving || ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (ev.key) {
                                Key.DirectionLeft -> { vm.moveFavorite(app, -1); true }
                                Key.DirectionRight -> { vm.moveFavorite(app, +1); true }
                                Key.Back, Key.Escape -> { moving = null; true }
                                Key.DirectionUp, Key.DirectionDown -> true
                                else -> false
                            }
                        },
                    )
                }
                if (ui.favorites.isEmpty() && !demo) {
                    item(key = "hint") {
                        Box(Modifier.size(APP_W * 2 + 16.dp, APP_W * 9 / 16), contentAlignment = Alignment.CenterStart) {
                            Text("Pin apps here: open All apps, hold OK on an app, choose \"Add to home\".",
                                style = MaterialTheme.typography.bodyMedium, color = Ink.tertiary, modifier = Modifier.padding(end = 8.dp))
                        }
                    }
                }
                if (demo && ui.favorites.size < 6) {
                    items(Demo.sampleApps, key = { "sample-" + it.name }) { SampleAppTile(it, width = APP_W) }
                }
                item(key = "add") {
                    FocusSurface(onClick = { vm.screen.value = Screen.APPS }, modifier = Modifier.size(APP_W, APP_W * 9 / 16)) {
                        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(androidx.compose.ui.res.painterResource(R.drawable.ic_add), null, Modifier.size(24.dp))
                            Text("All apps", style = MaterialTheme.typography.bodyMedium, color = Ink.secondary)
                        }
                    }
                }
            }
        }
    }

    // Land focus on the first card once content exists (and again when returning to Home).
    LaunchedEffect(ui.continueWatching.isNotEmpty(), ui.loaded) {
        repeat(5) { if (runCatching { firstFocus.requestFocus() }.isSuccess) return@LaunchedEffect; kotlinx.coroutines.delay(100) }
    }

    // Update ready: ask once (Later = 24 h), installing goes through Android's own installer screen.
    val update by vm.availableUpdate.collectAsState()
    val snoozed by vm.updatePromptSnoozedUntil.collectAsState()
    update?.let { r ->
        if (System.currentTimeMillis() > snoozed) {
            ActionMenu("Update available", "BetterFireTV ${r.versionName} is ready. Your layout and settings stay as they are.", listOf(
                MenuAction("Update now") { vm.installUpdate() },
                MenuAction("Later") { vm.snoozeUpdatePrompt() },
            ), onDismiss = { vm.snoozeUpdatePrompt() })
        }
    }
    if (showInputs) {
        ActionMenu("Inputs", null, ui.inputs.map { i -> MenuAction(i.label) { vm.openInput(i) } }, onDismiss = { showInputs = false })
    }
    menuApp?.let { app ->
        ActionMenu(app.label, app.packageName, listOf(
            MenuAction("Open") { vm.launch(app) },
            MenuAction("Move") { moving = app.packageName },
            MenuAction("Remove from home") { vm.toggleFavorite(app) },
            MenuAction("Hide app") { vm.setHidden(app, true) },
            MenuAction("App info") { vm.appInfo(app) },
            MenuAction("Uninstall") { vm.uninstall(app) },
        ), onDismiss = { menuApp = null })
    }
}

private fun appLabel(e: WatchEntry, ui: HomeUi): String =
    if (Demo.isDemo(e)) "Sample"
    else ui.allApps.firstOrNull { it.packageName == e.packageName }?.label
        ?: KnownApps.service(e.packageName)?.name ?: e.packageName

@Composable
private fun HeroInfo(e: WatchEntry?, ui: HomeUi, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Top) {
        if (e == null) return@Column
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (Demo.isDemo(e)) SampleBadge()
            else Text(appLabel(e, ui).uppercase(), style = MaterialTheme.typography.labelLarge, color = LocalAccent.current)
        }
        Text(e.title, style = MaterialTheme.typography.displayMedium, color = Ink.primary, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val remaining = if (e.durationMs > 0) ((e.durationMs - e.positionMs) / 60_000).coerceAtLeast(1) else null
            Text(listOfNotNull(e.subtitle, remaining?.let { "$it min left" }).joinToString("   ·   "),
                style = MaterialTheme.typography.bodyLarge, color = Ink.secondary, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (e.progress > 0f) ProgressBar(e.progress, Modifier.padding(start = 16.dp).width(120.dp))
        }
    }
}

@Composable
private fun EmptyContinue(perms: Permissions, modifier: Modifier, focus: FocusRequester, openSettings: () -> Unit) {
    FocusSurface(onClick = openSettings, modifier = modifier.width(520.dp).height(137.dp).focusRequester(focus), scale = 1.03f) {
        Column(Modifier.padding(24.dp).align(Alignment.CenterStart)) {
            Text("Nothing to continue yet", style = MaterialTheme.typography.titleLarge, color = Ink.primary)
            Text(
                if (perms.mediaSessions) "Start something in Netflix, YouTube, Plex and more — it will appear here."
                else "Playback capture is off. Open Settings to see how to enable it, or link Plex.",
                style = MaterialTheme.typography.bodyMedium, color = Ink.secondary, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** A short note when the Home button isn't working as intended; null when all is well. */
private fun homeIssue(vm: LauncherViewModel, ui: HomeUi, perms: Permissions): String? {
    val ctx = vm.getApplication<android.app.Application>()
    return when {
        !ui.state.local.homeRedirect -> null // user turned it off on purpose
        app.betterfiretv.service.HomeRedirect.isBackedOff(ctx) -> "Home button paused"
        !perms.homeRedirect && vm.platform != null && !isDefaultHome(ctx) -> "Home button not set up"
        else -> null
    }
}

/** True where the system lets us be the real HOME app (plain Android TV / emulators). */
private fun isDefaultHome(c: android.content.Context) = c.packageManager.resolveActivity(
    android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME),
    android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == c.packageName

@Composable
private fun WarningPill(text: String, onClick: () -> Unit) {
    FocusSurface(onClick = onClick, shape = RoundedCornerShape(50), scale = 1.1f, glow = false,
        container = Color(0x33F59E0B)) {
        Text("⚠  $text", style = MaterialTheme.typography.titleMedium, color = Color(0xFFFCD34D),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
    }
}
