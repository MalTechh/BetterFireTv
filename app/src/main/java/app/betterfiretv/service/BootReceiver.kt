package app.betterfiretv.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import app.betterfiretv.data.StateStore

/**
 * Starts BetterFireTV after boot. On Android 10+ (Fire OS 8, Google TV) background activity starts
 * are restricted, so there the accessibility service performs the switch instead when
 * the stock home appears; this receiver is then a best-effort no-op.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!StateStore.get(context).state.value.local.homeRedirect) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            runCatching { HomeRedirect.launchSelf(context) }
        }
    }
}
