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
        HeroBackdrop(vm, shownHero, ui)

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 36.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            item(key = "header") {
                Row(Modifier.fillMaxWidth().padding(horizontal = H_PAD), verticalAlignment = Alignment.Top) {
                    if (theme.showClock) Clock(theme.use24h) else Spacer(Modifier.height(1.dp))
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                        if (ui.inputs.isNotEmpty()) {
                            IconPill(R.drawable.ic_input, "Inputs", { showInputs = true })
                        }
                        IconPill(R.drawable.ic_apps, "Apps", { vm.screen.value = Screen.APPS })
                        IconPill(R.drawable.ic_settings, "Settings", { vm.screen.value = Screen.SETTINGS })
                    }
                }
            }

            item(key = "hero-info") {
                HeroInfo(shownHero, ui, Modifier.padding(horizontal = H_PAD))
            }

            item(key = "continue") {
                Column {
                    SectionTitle("Continue watching", Modifier.padding(horizontal = H_PAD, vertical = 10.dp))
                    if (ui.continueWatching.isEmpty()) {
                        EmptyContinue(perms, Modifier.padding(horizontal = H_PAD), firstFocus) { vm.screen.value = Screen.SETTINGS }
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = H_PAD),
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                        ) {
                            itemsIndexed(ui.continueWatching, key = { _, e -> e.id }) { i, e ->
                                WatchCard(
                                    entry = e,
                                    appLabel = appLabel(e, ui),
                                    cache = vm.artwork,
                                    onClick = { vm.resume(e) },
                                    onLongClick = { menuEntry = e },
                                    width = 272.dp,
                                    modifier = Modifier
                                        .onFocusChanged { if (it.isFocused) hero = e }
                                        .let { m -> if (i == 0) m.focusRequester(firstFocus) else m },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "apps") {
                Column {
                    SectionTitle("Your apps", Modifier.padding(horizontal = H_PAD, vertical = 10.dp),
                        trailing = if (moving != null) "◀ ▶ to move · OK to finish" else null)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = H_PAD),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        items(ui.favorites, key = { it.packageName }) { app ->
                            val isMoving = moving == app.packageName
                            AppTile(
                                app, vm.apps,
                                onClick = { if (isMoving) moving = null else vm.launch(app) },
                                onLongClick = { menuApp = app },
                                highlighted = isMoving,
                                width = 176.dp,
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
                        if (demo && ui.favorites.size < 6) {
                            items(Demo.sampleApps, key = { "sample-" + it.name }) { SampleAppTile(it, width = 176.dp) }
                        }
                        item(key = "add") {
                            FocusSurface(onClick = { vm.screen.value = Screen.APPS }, modifier = Modifier.size(176.dp, 99.dp)) {
                                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(androidx.compose.ui.res.painterResource(R.drawable.ic_add), null, Modifier.size(28.dp))
                                    Text("All apps", style = MaterialTheme.typography.bodyMedium, color = Ink.secondary)
                                }
                            }
                        }
                    }
                }
            }

            if (ui.inputs.size > 1) item(key = "inputs") {
                Column {
                    SectionTitle("Inputs", Modifier.padding(horizontal = H_PAD, vertical = 10.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = H_PAD), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(ui.inputs, key = { it.id }) { input ->
                            IconPill(R.drawable.ic_input, input.label, { vm.openInput(input) })
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(ui.loaded) { runCatching { firstFocus.requestFocus() } }

    menuEntry?.let { e ->
        ActionMenu(e.title, e.subtitle, listOf(
            MenuAction("Resume") { vm.resume(e) },
            MenuAction("Open ${appLabel(e, ui)}") {
                ui.allApps.firstOrNull { it.packageName == e.packageName }?.let(vm::launch)
            },
            MenuAction("Remove from Continue Watching") { vm.removeFromHistory(e) },
        ), onDismiss = { menuEntry = null })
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

/** Large, faded artwork of the focused item behind the top of the screen. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.HeroBackdrop(vm: LauncherViewModel, e: WatchEntry?, ui: HomeUi) {
    val art by produceState<ImageBitmap?>(null, e?.id) {
        value = if (e == null || Demo.isDemo(e)) null else vm.artwork.load(e.id, e.artworkUrl)
    }
    val a = art ?: return
    Box(Modifier.fillMaxWidth(0.62f).fillMaxHeight(0.62f).align(Alignment.TopEnd)) {
        Image(a, null, Modifier.fillMaxSize().graphicsLayer { alpha = 0.55f }, contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black, 0.45f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black)))
    }
}

@Composable
private fun HeroInfo(e: WatchEntry?, ui: HomeUi, modifier: Modifier) {
    Column(modifier.height(92.dp), verticalArrangement = Arrangement.Bottom) {
        if (e == null) return@Column
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(appLabel(e, ui).uppercase(), style = MaterialTheme.typography.labelLarge, color = LocalAccent.current)
            if (Demo.isDemo(e)) SampleBadge(Modifier.padding(start = 10.dp))
        }
        Text(e.title, style = MaterialTheme.typography.displayMedium, color = Ink.primary, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            val remaining = if (e.durationMs > 0) ((e.durationMs - e.positionMs) / 60_000).coerceAtLeast(1) else null
            Text(listOfNotNull(e.subtitle, remaining?.let { "$it min left" }).joinToString("   ·   "),
                style = MaterialTheme.typography.bodyLarge, color = Ink.secondary)
            if (e.progress > 0f) ProgressBar(e.progress, Modifier.padding(start = 16.dp).width(120.dp))
        }
    }
}

@Composable
private fun EmptyContinue(perms: Permissions, modifier: Modifier, focus: FocusRequester, openSettings: () -> Unit) {
    FocusSurface(onClick = openSettings, modifier = modifier.width(560.dp).height(140.dp).focusRequester(focus), scale = 1.03f) {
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
