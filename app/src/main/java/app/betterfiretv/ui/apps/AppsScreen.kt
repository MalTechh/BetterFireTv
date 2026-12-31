package app.betterfiretv.ui.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.betterfiretv.R
import app.betterfiretv.data.TvApp
import app.betterfiretv.data.hasApp
import app.betterfiretv.ui.HomeUi
import app.betterfiretv.ui.LauncherViewModel
import app.betterfiretv.ui.components.ActionMenu
import app.betterfiretv.ui.components.AppTile
import app.betterfiretv.ui.components.IconPill
import app.betterfiretv.ui.components.MenuAction
import app.betterfiretv.ui.components.SectionTitle
import app.betterfiretv.ui.theme.Ink

@Composable
fun AppsScreen(vm: LauncherViewModel, ui: HomeUi) {
    var menu by remember { mutableStateOf<TvApp?>(null) }
    var showHidden by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    val favorites = ui.state.synced.layout.value.favorites

    LazyVerticalGrid(
        columns = GridCells.Adaptive(168.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 36.dp, bottom = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("All apps", style = MaterialTheme.typography.displayMedium, color = Ink.primary)
                    Text("${ui.allApps.size} apps  ·  hold OK on an app for options", style = MaterialTheme.typography.bodyMedium, color = Ink.tertiary)
                }
                Spacer(Modifier.weight(1f))
                IconPill(R.drawable.ic_add, "Get apps", { vm.openStore() })
                Spacer(Modifier.width(12.dp))
                if (ui.hiddenApps.isNotEmpty()) {
                    IconPill(R.drawable.ic_apps, if (showHidden) "Hide hidden" else "Hidden (${ui.hiddenApps.size})", { showHidden = !showHidden })
                }
            }
        }
        items(ui.allApps, key = { it.packageName }) { app ->
            val idx = ui.allApps.indexOf(app)
            AppTile(app, vm.apps, onClick = { vm.launch(app) }, onLongClick = { menu = app }, width = 168.dp,
                modifier = if (idx == 0) Modifier.focusRequester(first) else Modifier)
        }
        if (showHidden) {
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Hidden apps", Modifier.padding(top = 12.dp)) }
            items(ui.hiddenApps, key = { "h-" + it.packageName }) { app ->
                AppTile(app, vm.apps, onClick = { vm.launch(app) }, onLongClick = { menu = app }, width = 168.dp)
            }
        }
    }
    LaunchedEffect(ui.allApps.isNotEmpty()) { runCatching { first.requestFocus() } }

    menu?.let { app ->
        val hidden = app in ui.hiddenApps
        ActionMenu(app.label, app.packageName, buildList {
            add(MenuAction("Open") { vm.launch(app) })
            if (!hidden) add(MenuAction(if (favorites.hasApp(app.packageName)) "Remove from home" else "Add to home") { vm.toggleFavorite(app) })
            add(MenuAction(if (hidden) "Unhide" else "Hide") { vm.setHidden(app, !hidden) })
            add(MenuAction("App info") { vm.appInfo(app) })
            add(MenuAction("Uninstall") { vm.uninstall(app) })
        }, onDismiss = { menu = null })
    }
}
