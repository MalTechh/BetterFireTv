package app.betterfiretv

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import app.betterfiretv.data.StateStore
import app.betterfiretv.service.HomeRedirectService
import app.betterfiretv.sync.SyncEngine

class BftvApp : Application() {
    override fun onCreate() {
        super.onCreate()
        StateStore.get(this)
        SyncEngine.get(this).start() // no-op unless a household has been set up
        Handler(Looper.getMainLooper()).postDelayed(::healAccessibility, 4000)
    }

    /**
     * Keeps the Home-button service enabled while the user wants it (Settings toggle on).
     * Android removes an app's accessibility service from the enabled list when the app is
     * force-stopped, and some Fire OS builds unbind it on update. Needs WRITE_SECURE_SETTINGS,
     * granted only by `tools/bftv setup` and revoked by `tools/bftv restore-stock`. Touches
     * only BetterFireTV's own entry.
     */
    fun healAccessibility() {
        if (HomeRedirectService.instance != null) return
        if (!StateStore.get(this).state.value.local.homeRedirect) return
        if (checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") != PackageManager.PERMISSION_GRANTED) return
        val me = ComponentName(this, HomeRedirectService::class.java).flattenToString()
        val cr = contentResolver
        val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.split(':')?.filter { it.isNotBlank() && it != "null" }.orEmpty()
        val updated = if (me in current) current else current + me
        runCatching {
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, updated.joinToString(":"))
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            Log.i("BFTV/Home", "restored Home-button service")
        }
    }
}
