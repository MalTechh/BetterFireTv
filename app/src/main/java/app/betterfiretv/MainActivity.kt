package app.betterfiretv

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import app.betterfiretv.service.HomeRedirectService
import app.betterfiretv.ui.LauncherViewModel
import app.betterfiretv.ui.Root
import app.betterfiretv.ui.Screen

class MainActivity : ComponentActivity() {
    private val vm: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Root(vm) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Pressing Home while already in BetterFireTV returns to the main screen.
        if (intent.getBooleanExtra(EXTRA_FROM_HOME, false) || intent.hasCategory(Intent.CATEGORY_HOME)) {
            vm.screen.value = Screen.HOME
        }
    }

    override fun onResume() {
        super.onResume()
        HomeRedirectService.instance?.removeCover()
        vm.onResume()
    }

    companion object {
        const val EXTRA_FROM_HOME = "from_home"
    }
}
