package app.betterfiretv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.betterfiretv.data.Platform
import app.betterfiretv.data.StateStore
import app.betterfiretv.data.withoutApp
import app.betterfiretv.sync.Household
import app.betterfiretv.sync.SyncEngine
import java.io.File

/**
 * Automation hooks for the `tools/bftv` ADB script and tests. Protected by
 * android.permission.DUMP, which only the ADB shell and the system hold — normal apps
 * on the TV cannot send these.
 *
 *   am broadcast -a app.betterfiretv.ADMIN --es cmd demo --ez on true -p <pkg>
 */
class AdminReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = StateStore.get(context)
        val cmd = intent.getStringExtra("cmd")
        Log.i("BFTV/Admin", "cmd=$cmd")
        when (cmd) {
            "demo" -> store.updateLocal { it.copy(demoMode = intent.getBooleanExtra("on", true)) }
            "redirect" -> store.updateLocal { it.copy(homeRedirect = intent.getBooleanExtra("on", true)) }
            "household" -> {
                val raw = intent.getStringExtra("code")
                val code = if (raw == "new") Household.newCode() else raw?.let(Household::normalize)
                store.updateLocal { it.copy(householdCode = code) }
                SyncEngine.get(context).restart()
                resultData = code ?: "none"
            }
            "sync" -> SyncEngine.get(context).syncAll()
            "background" -> {
                intent.getStringExtra("preset")?.let { id ->
                    store.updateTheme { it.copy(background = id) }; resultData = id; return@let
                } ?: run {
                val path = app.betterfiretv.ui.theme.CustomBackground.import(context)
                if (path != null) store.updateTheme { it.copy(background = app.betterfiretv.ui.theme.CustomBackground.ID, customImage = path) }
                resultData = path ?: "no image found"
                }
            }
            "hide" -> intent.getStringExtra("pkg")?.let { pkg ->
                val on = intent.getBooleanExtra("on", true)
                store.updateLayout { l ->
                    if (on) l.copy(hidden = l.hidden + pkg, favorites = l.favorites.withoutApp(pkg)) else l.copy(hidden = l.hidden.withoutApp(pkg))
                }
            }
            "continue-from" -> store.updateLayout { l ->
                l.copy(continueFrom = intent.getStringExtra("pkgs").orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet())
            }
            "plex-probe" -> { // dev aid: non-secret metadata fields for one item (no tokens returned)
                val cfg = store.state.value.local.plex
                val key = intent.getStringExtra("key")
                if (cfg?.serverUrl != null && key != null) {
                    val pending = goAsync()
                    Thread {
                        val r = runCatching {
                            app.betterfiretv.integrations.Http.request(if (key == "hub") "${cfg.serverUrl}/hubs/continueWatching?count=5" else "${cfg.serverUrl}/library/metadata/$key",
                                headers = mapOf("Accept" to "application/json", "X-Plex-Token" to (cfg.serverToken ?: ""))).body
                        }.getOrDefault("")
                        val fields = Regex("\"(librarySectionUUID|librarySectionID|type|ratingKey|viewOffset|key|grandparentRatingKey)\":\\s*\"?([^\",]*)").findAll(r)
                            .joinToString(" ") { "${it.groupValues[1]}=${it.groupValues[2]}" }
                        pending.resultData = "serverId=${cfg.serverId} $fields"
                        pending.finish()
                    }.start()
                }
            }
            "name" -> intent.getStringExtra("name")?.trim()?.takeIf { it.isNotEmpty() }?.let { n ->
                store.updateLocal { it.copy(deviceName = n.take(40)) }
            }
            "welcome" -> store.updateLocal { it.copy(welcomeSeen = !intent.getBooleanExtra("on", true)) }
            "home-alias" -> {
                // Stock Android TV / emulator only: register as a real HOME app.
                val on = intent.getBooleanExtra("on", true)
                context.packageManager.setComponentEnabledSetting(
                    android.content.ComponentName(context, "app.betterfiretv.HomeAlias"),
                    if (on) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                    android.content.pm.PackageManager.DONT_KILL_APP,
                )
            }
            "export" -> {
                // Layout/theme only (no viewing history) — for backup before updates/rollback.
                store.flushNow()
                val s = store.state.value.synced
                val out = File(context.getExternalFilesDir(null), "layout-backup.json")
                out.writeText(StateStore.json.encodeToString(
                    app.betterfiretv.data.SyncedState.serializer(), s.copy(history = emptyMap())))
                resultData = out.absolutePath
            }
            "import" -> {
                val f = File(context.getExternalFilesDir(null), "layout-backup.json")
                if (f.exists()) store.mergeRemote(
                    StateStore.json.decodeFromString(app.betterfiretv.data.SyncedState.serializer(), f.readText()))
            }
            "status" -> resultData = buildString {
                val l = store.state.value.local
                append("device=${l.deviceName} platform=${Platform.current(context)?.name?.lowercase() ?: "unknown"} redirect=${l.homeRedirect} demo=${l.demoMode} ")
                append("household=${if (l.householdCode != null) "set" else "none"} ")
                append("history=${store.state.value.synced.history.values.count { !it.deleted }} ")
                append("plex=${l.plex?.serverName ?: "none"} bg=${store.state.value.synced.theme.value.background}")
            }
        }
    }
}
