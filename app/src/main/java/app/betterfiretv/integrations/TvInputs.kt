package app.betterfiretv.integrations

import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.os.Build

/** HDMI/AV inputs on TVs (TCL Fire TV). Opening an input hands off to the system player. */
object TvInputs {
    data class Input(val id: String, val label: String, val type: Int)

    fun list(context: Context): List<Input> {
        val tim = context.getSystemService(TvInputManager::class.java) ?: return emptyList()
        return runCatching {
            // Only inputs with a device attached (Fire TV reports unplugged HDMI ports too).
            tim.tvInputList.filter { it.isPassthroughInput && !it.isHidden(context) &&
                tim.getInputState(it.id) == TvInputManager.INPUT_STATE_CONNECTED }.map {
                val custom = if (Build.VERSION.SDK_INT >= 24) it.loadCustomLabel(context)?.toString() else null
                Input(it.id, custom?.takeIf(String::isNotBlank) ?: it.loadLabel(context).toString(), it.type)
            }.sortedBy { it.label }
        }.getOrDefault(emptyList())
    }

    fun intent(input: Input): Intent =
        Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(input.id))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun isHdmi(input: Input) = input.type == TvInputInfo.TYPE_HDMI
}
