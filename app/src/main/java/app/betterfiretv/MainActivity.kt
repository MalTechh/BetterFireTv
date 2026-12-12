package app.betterfiretv

import android.content.Intent
import android.os.Build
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
        resumed = true
        // Slow Home switch measured → Android lost the Home-button service's launch allowance;
        // re-register the service (see BftvApp.rebindHomeService).
        if (Build.VERSION.SDK_INT >= 29 && app.betterfiretv.service.HomeRedirect.lastSwitchMs > 1500) {
            app.betterfiretv.service.HomeRedirect.lastSwitchMs = -1
            (application as BftvApp).rebindHomeService()
        }
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    companion object {
        @Volatile var resumed = false
        const val EXTRA_FROM_HOME = "from_home"
    }
}
