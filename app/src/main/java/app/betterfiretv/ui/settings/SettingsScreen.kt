package app.betterfiretv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.betterfiretv.BuildConfig
import app.betterfiretv.data.Platform
import app.betterfiretv.data.PlexConfig
import app.betterfiretv.integrations.Plex
import app.betterfiretv.integrations.WatchNext
import app.betterfiretv.service.HomeRedirect
import app.betterfiretv.sync.Household
import app.betterfiretv.ui.HomeUi
import app.betterfiretv.ui.LauncherViewModel
import app.betterfiretv.ui.Permissions
import app.betterfiretv.ui.components.FocusSurface
import app.betterfiretv.ui.components.SectionTitle
import app.betterfiretv.ui.components.StatusDot
import app.betterfiretv.ui.theme.Accents
import app.betterfiretv.ui.theme.Backgrounds
import app.betterfiretv.ui.theme.CustomBackground
import app.betterfiretv.ui.theme.Ink
import app.betterfiretv.ui.theme.LocalAccent
import app.betterfiretv.ui.theme.presetFor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun SettingsScreen(vm: LauncherViewModel, ui: HomeUi, perms: Permissions) {
    val theme = ui.state.synced.theme.value
    val local = ui.state.local
    val tv = vm.platform?.label ?: "TV"
    val peers by vm.sync.peers.collectAsState()
    var dialog by remember { mutableStateOf<String?>(null) }
    val first = remember { FocusRequester() }
    var backedOff by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { backedOff = HomeRedirect.consumeBackedOff(vm.getApplication()) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 140.dp, end = 140.dp, top = 36.dp, bottom = 64.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text("Settings", style = MaterialTheme.typography.displayMedium, color = Ink.primary, modifier = Modifier.padding(bottom = 8.dp)) }

        item { Header("Appearance") }
        item {
            val ctx = vm.getApplication<android.app.Application>()
            val hasPhoto = CustomBackground.exists(ctx)
            val ids = Backgrounds.map { it.id } + if (hasPhoto) listOf(CustomBackground.ID) else emptyList()
            val name = if (theme.background == CustomBackground.ID && hasPhoto) "Your photo" else presetFor(theme.background).name
            Row_("Background", name + if (!hasPhoto) "  ·  add your own photo with tools/bftv background" else "",
                Modifier.focusRequester(first)) {
                val i = ids.indexOf(theme.background)
                val next = ids[(i + 1) % ids.size]
                vm.store.updateTheme { it.copy(background = next, customImage = if (next == CustomBackground.ID) CustomBackground.file(ctx).absolutePath else it.customImage) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)) {
                Text("Accent", style = MaterialTheme.typography.titleMedium, color = Ink.secondary, modifier = Modifier.width(120.dp))
                Accents.forEach { c ->
                    FocusSurface(onClick = { vm.store.updateTheme { it.copy(accent = c) } }, shape = RoundedCornerShape(50), scale = 1.2f,
                        modifier = Modifier.size(34.dp)) {
                        Box(Modifier.fillMaxSize().background(Color(c), CircleShape).let {
                            if (theme.accent == c) it.border(3.dp, Color.White, CircleShape) else it })
                    }
                }
            }
        }
        item {
            val levels = listOf(0.15f, 0.35f, 0.55f)
            val name = when { theme.dim < 0.25f -> "Light"; theme.dim < 0.45f -> "Medium"; else -> "Strong" }
            Row_("Background dimming", name) {
                val i = levels.indexOfFirst { kotlin.math.abs(it - theme.dim) < 0.05f }
                vm.store.updateTheme { it.copy(dim = levels[(i + 1) % levels.size]) }
            }
        }
        item { Row_("Clock", if (theme.showClock) "On" else "Off") { vm.store.updateTheme { it.copy(showClock = !it.showClock) } } }
        item { Row_("Time format", if (theme.use24h) "24-hour" else "12-hour") { vm.store.updateTheme { it.copy(use24h = !it.use24h) } } }

        item { Header("Home button") }
        item {
            Row_("Home button opens BetterFireTV",
                when {
                    !perms.homeRedirect -> "Not enabled — run 'tools/bftv setup' from your computer (see docs/INSTALL.md)"
                    backedOff -> "Paused after BetterFireTV failed to open repeatedly; it will retry automatically"
                    local.homeRedirect -> "Active"
                    else -> "Off"
                },
                status = perms.homeRedirect && local.homeRedirect,
            ) {
                vm.store.updateLocal { it.copy(homeRedirect = !it.homeRedirect) }
                (vm.getApplication<android.app.Application>() as app.betterfiretv.BftvApp).healAccessibility()
                vm.refreshPermissions()
            }
        }
        item { Row_("Open original $tv home", "${vm.platform?.vendor ?: "The TV"}'s launcher stays installed as a fallback") { vm.openStockHome() } }

        item { Header("Continue watching") }
        item {
            Row_("Capture what's playing",
                if (!perms.mediaSessions) "Needs notification access — run 'tools/bftv setup'"
                else if (local.captureMediaSessions) "On · stored only on your TVs" else "Off",
                status = perms.mediaSessions && local.captureMediaSessions,
            ) { vm.store.updateLocal { it.copy(captureMediaSessions = !it.captureMediaSessions) } }
        }
        item {
            val plex = local.plex
            Row_("Plex", if (plex?.serverName != null) "Linked to ${plex.serverName}" else "Not linked — select to link with plex.tv/link",
                status = if (plex?.serverName != null) true else null) { dialog = if (plex?.serverName != null) "plex-unlink" else "plex" }
        }
        item {
            Row_("Android TV Watch Next", when (perms.watchNext) {
                WatchNext.Status.AVAILABLE -> "Available"
                WatchNext.Status.NO_PERMISSION -> "Permission not granted"
                WatchNext.Status.UNSUPPORTED -> "Not supported on this TV"
            }, status = perms.watchNext == WatchNext.Status.AVAILABLE) { vm.refreshPermissions() }
        }
        item {
            val plexOnly = layoutFrom(vm).continueFrom == setOf(PLEX)
            Row_("Show continue watching from", if (plexOnly) "Plex only" else "All apps") {
                vm.setContinueFrom(if (plexOnly) emptySet() else setOf(PLEX))
            }
        }
        item { Row_("Clear viewing history", "Removes continue-watching on all synced TVs") { dialog = "clear" } }

        item { Header("Sync across TVs") }
        if (local.householdCode == null) {
            item { Row_("Create a household", "Start syncing from this TV") {
                vm.store.updateLocal { it.copy(householdCode = Household.newCode()) }; vm.sync.restart()
            } }
            item { Row_("Join a household", "Enter the code shown on another TV") { dialog = "join" } }
        } else {
            item {
                val ok = peers.count { it.error == null && it.lastSync > 0 }
                Row_("Household code ${local.householdCode}",
                    if (peers.isEmpty()) "No other TVs found on this network yet" else "$ok of ${peers.size} TVs synced" +
                        (peers.firstOrNull { it.error != null }?.let { " · ${it.name ?: it.serviceName}: ${it.error}" } ?: ""),
                    status = peers.isNotEmpty() && ok == peers.size) { vm.sync.syncAll() }
            }
            item { Row_("This TV", local.deviceName) {} }
            item { Row_("Leave household", "Stops syncing on this TV") {
                vm.store.updateLocal { it.copy(householdCode = null) }; vm.sync.stop()
            } }
        }

        item { Header("System") }
        item { Row_("$tv settings", "Network, display, sound, accessibility, and more") { vm.openSystemSettings() } }
        item { Row_("Get apps", if (vm.platform == Platform.FIRE_TV) "Opens Fire TV home — use Search or Apps there" else "Opens the Play Store") { vm.openStore() } }

        item { Header("About") }
        item {
            val status by vm.updateStatus.collectAsState()
            val available by vm.availableUpdate.collectAsState()
            Row_("Software update", status ?: "Version ${BuildConfig.VERSION_NAME} · select to check",
                status = null) {
                if (available != null) vm.installUpdate() else vm.checkForUpdate()
            }
        }
        item { Row_("Demo content", if (local.demoMode) "On — SAMPLE items are shown" else "Off") {
            vm.store.updateLocal { it.copy(demoMode = !it.demoMode) }
        } }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    when (dialog) {
        "plex" -> PlexLinkDialog(vm) { dialog = null }
        "plex-unlink" -> ConfirmDialog("Unlink Plex?", "Continue-watching from Plex will no longer appear.", "Unlink", { dialog = null }) {
            vm.store.updateLocal { it.copy(plex = null) }; vm.refreshPlex()
        }
        "clear" -> ConfirmDialog("Clear viewing history?", "This removes continue-watching entries on every synced TV.", "Clear", { dialog = null }) {
            vm.clearHistory()
        }
        "join" -> JoinDialog(vm) { dialog = null }
    }
}

@Composable
private fun Header(text: String) = SectionTitle(text, Modifier.padding(top = 18.dp, bottom = 2.dp, start = 4.dp))

@Composable
private fun Row_(title: String, value: String, modifier: Modifier = Modifier, status: Boolean? = null, onClick: () -> Unit) {
    FocusSurface(onClick = onClick, modifier = modifier.fillMaxWidth(), scale = 1.015f, shape = RoundedCornerShape(12.dp), glow = false) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (status != null) { StatusDot(status); Spacer(Modifier.width(12.dp)) }
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink.primary, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.bodyMedium, color = Ink.tertiary, maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.padding(start = 16.dp).widthIn(max = 380.dp))
        }
    }
}

@Composable
private fun DialogFrame(content: @Composable () -> Unit) {
    Column(Modifier.width(520.dp).background(Ink.scrim, RoundedCornerShape(20.dp)).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}

@Composable
private fun ConfirmDialog(title: String, body: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val f = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        DialogFrame {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = Ink.primary)
            Text(body, style = MaterialTheme.typography.bodyLarge, color = Ink.secondary)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button("Cancel", Modifier.focusRequester(f), onDismiss)
                Button(confirm) { onConfirm(); onDismiss() }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { f.requestFocus() } }
}

@Composable
private fun Button(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusSurface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(50), scale = 1.06f, glow = false) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = Ink.primary, modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp))
    }
}

@Composable
private fun PlexLinkDialog(vm: LauncherViewModel, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("Contacting plex.tv…") }
    val f = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { f.requestFocus() }
        val cfg = vm.store.state.value.local.plex ?: PlexConfig(clientId = UUID.randomUUID().toString())
        val plex = Plex(cfg)
        try {
            val pin = plex.createPin()
            code = pin.code
            status = "Waiting for you to enter the code…"
            var token: String? = null
            repeat(200) { if (token == null) { delay(3000); token = runCatching { plex.pollPin(pin) }.getOrNull() } }
            val t = token ?: run { status = "Code expired. Close and try again."; return@LaunchedEffect }
            status = "Linked! Finding your server…"
            val server = plex.discoverServer(t)
            vm.store.updateLocal {
                it.copy(plex = cfg.copy(userToken = t, serverUrl = server?.url, serverToken = server?.token,
                    serverName = server?.name, serverId = server?.id))
            }
            if (server == null) { status = "Linked, but no reachable Plex server was found."; return@LaunchedEffect }
            vm.refreshPlex()
            onDismiss()
        } catch (e: Exception) {
            status = "Couldn't reach plex.tv (${e.javaClass.simpleName}). Check the network and try again."
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        DialogFrame {
            Text("Link Plex", style = MaterialTheme.typography.headlineMedium, color = Ink.primary)
            Text("On your phone or computer, go to", style = MaterialTheme.typography.bodyLarge, color = Ink.secondary)
            Text("plex.tv/link", style = MaterialTheme.typography.headlineMedium, color = LocalAccent.current)
            Text(code ?: "····", style = TextStyle(fontSize = 56.sp, letterSpacing = 12.sp), color = Ink.primary)
            Text(status, style = MaterialTheme.typography.bodyMedium, color = Ink.tertiary)
            Button("Cancel", Modifier.focusRequester(f), onDismiss)
        }
    }
}

@Composable
private fun JoinDialog(vm: LauncherViewModel, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val f = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = onDismiss) {
        DialogFrame {
            Text("Join a household", style = MaterialTheme.typography.headlineMedium, color = Ink.primary)
            Text("Enter the code shown under Settings › Sync on your other TV.", style = MaterialTheme.typography.bodyLarge, color = Ink.secondary)
            BasicTextField(
                value = text, onValueChange = { text = it.uppercase().take(9); error = null },
                singleLine = true,
                textStyle = TextStyle(fontSize = 36.sp, letterSpacing = 6.sp, color = Ink.primary),
                cursorBrush = SolidColor(LocalAccent.current),
                modifier = Modifier.fillMaxWidth().focusRequester(f)
                    .border(2.dp, LocalAccent.current, RoundedCornerShape(12.dp)).padding(16.dp),
            )
            error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFF87171)) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button("Join") {
                    val code = Household.normalize(text)
                    if (code == null) error = "That doesn't look like a household code (e.g. K7QM-2XPA)."
                    else scope.launch {
                        vm.store.updateLocal { it.copy(householdCode = code) }
                        vm.sync.restart()
                        onDismiss()
                    }
                }
                Button("Cancel", onClick = onDismiss)
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { f.requestFocus() } }
}

private const val PLEX = "com.plexapp.android"

@Composable
private fun layoutFrom(vm: app.betterfiretv.ui.LauncherViewModel) =
    vm.store.state.collectAsState().value.synced.layout.value
