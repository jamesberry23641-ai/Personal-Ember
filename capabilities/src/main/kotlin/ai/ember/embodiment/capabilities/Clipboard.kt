package ai.ember.embodiment.capabilities

import ai.ember.embodiment.bridge.ActionSpec
import ai.ember.embodiment.bridge.ParamSpec
import ai.ember.embodiment.bridge.str
import ai.ember.embodiment.core.contracts.Result
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/** clipboard.read / clipboard.write. Android 10+ only lets the focused app read the clipboard, so reads work with the app in the foreground. */
class ClipboardCapability(deps: CapabilityDeps) : BaseCapability(deps) {
    override val name = "clipboard"
    override val requiredPermissions: List<String> = emptyList()
    override val actions = listOf(
        ActionSpec("clipboard.read", "Read the current clipboard text (app must be in the foreground). The content is not written to the action log.", timeoutMs = 5_000),
        ActionSpec("clipboard.write", "Replace the clipboard text.", listOf(ParamSpec("text", "string", "Text to copy (max 20000 chars).", true)), timeoutMs = 5_000),
    )
    override val blockedInAdultMode = true
    private val cm get() = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    override fun stopAll() {}

    override suspend fun run(action: String, params: JsonObject): Result = withContext(Dispatchers.Main) {
        if (action == "clipboard.write") {
            val t = params.str("text") ?: return@withContext err("bad_params:text")
            cm.setPrimaryClip(ClipData.newPlainText("Ember", t.take(20_000))); ok()
        } else {
            val clip = cm.primaryClip
            if (clip == null || clip.itemCount == 0) ok("text" to null, "note" to "empty or not readable (app not focused)")
            else ok("text" to clip.getItemAt(0).coerceToText(ctx)?.toString()?.take(20_000))
        }
    }
}
