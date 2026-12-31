package app.betterfiretv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.betterfiretv.ui.apps.AppsScreen
import app.betterfiretv.ui.home.HomeScreen
import app.betterfiretv.ui.settings.SettingsScreen
import app.betterfiretv.ui.theme.BftvTheme
import app.betterfiretv.ui.theme.LauncherBackground

@Composable
fun Root(vm: LauncherViewModel) {
    val ui by vm.ui.collectAsState()
    val perms by vm.permissions.collectAsState()
    val screen by vm.screen.collectAsState()
    val theme = ui.state.synced.theme.value

    BftvTheme(accent = Color(theme.accent)) {
        Box(Modifier.fillMaxSize()) {
            LauncherBackground(theme)
            // --- Onboarding (removable: see ui/onboarding/WelcomeScreen.kt) ---
            if (app.betterfiretv.ui.onboarding.Onboarding.shouldShow(ui)) {
                app.betterfiretv.ui.onboarding.WelcomeScreen(ui, perms,
                    onDone = { vm.store.updateLocal { it.copy(welcomeSeen = true) } },
                    onSettings = { vm.store.updateLocal { it.copy(welcomeSeen = true) }; vm.screen.value = Screen.SETTINGS })
                return@Box
            }
            // --- end onboarding ---
            AnimatedContent(
                targetState = screen,
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                label = "screen",
            ) { s ->
                when (s) {
                    Screen.HOME -> HomeScreen(vm, ui, perms)
                    Screen.APPS -> AppsScreen(vm, ui)
                    Screen.SETTINGS -> SettingsScreen(vm, ui, perms)
                }
            }
        }
        // As a launcher, Back on home does nothing (never exits to the stock home).
        BackHandler { vm.screen.value = Screen.HOME }
    }
}
