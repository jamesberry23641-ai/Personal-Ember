package ai.ember.embodiment.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface ImportState {
    data object Idle : ImportState
    /** [total] is -1 when the provider does not report a size. */
    data class Copying(val name: String, val copied: Long, val total: Long) : ImportState
    data class Done(val name: String) : ImportState
    data class Failed(val message: String) : ImportState
}

enum class ModelSlot(val id: String, val label: String) {
    PRIMARY("primary", "Gemma 4 E2B (primary)"),
    FALLBACK("fallback", "Smaller fallback model");

    companion object {
        fun fromId(id: String): ModelSlot = entries.firstOrNull { it.id == id } ?: PRIMARY
    }
}

/**
 * Copies a user-picked model file (.task / .litertlm / .gguf) into app-private storage, one folder per slot:
 * filesDir/models/<slot>/<file>. Each slot holds at most one model. The file picker is the system
 * ACTION_OPEN_DOCUMENT, so no storage permission is needed. The copy streams in 1 MB chunks and never holds the
 * file in memory (the target phone has 4 GB RAM). Model files are never committed and never leave the phone.
 */
class ModelStore(private val context: Context, private val scope: CoroutineScope) {
    private val root: File get() = File(context.filesDir, "models")
    fun slotDir(slot: ModelSlot): File = File(root, slot.id).also { it.mkdirs() }

    private val mutable = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = mutable.asStateFlow()
    private val models = MutableStateFlow(listModels())
    /** The model file in each slot, or null when the slot is empty. */
    val installed: StateFlow<Map<ModelSlot, File?>> = models.asStateFlow()
    private var job: Job? = null

    private fun listModels(): Map<ModelSlot, File?> = ModelSlot.entries.associateWith { slot ->
        slotDir(slot).listFiles { f -> f.isFile && f.extension.lowercase() in ALLOWED }?.maxByOrNull { it.lastModified() }
    }

    /** The file for the active slot, if one is installed (what the on-device engine should load). */
    fun fileFor(slot: ModelSlot): File? = listModels()[slot]

    fun refresh() { models.value = listModels() }

    fun cancelImport() { job?.cancel() }

    fun delete(slot: ModelSlot) {
        slotDir(slot).listFiles()?.forEach { it.delete() }
        refresh()
    }

    fun import(slot: ModelSlot, uri: Uri, onImported: (String) -> Unit) {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            var partial: File? = null
            try {
                val (rawName, size) = query(uri)
                val name = safeName(rawName ?: "model")
                if (name.substringAfterLast('.', "").lowercase() !in ALLOWED) {
                    mutable.value = ImportState.Failed("Unsupported file type. Choose a .task, .litertlm or .gguf model.")
                    return@launch
                }
                val dir = slotDir(slot)
                // Space needed: the new file, while the old one in this slot still exists.
                if (size > 0 && dir.usableSpace < size + MARGIN) {
                    mutable.value = ImportState.Failed("Not enough free space for this model.")
                    return@launch
                }
                val target = File(dir, name)
                partial = File(dir, name + ".partial")
                mutable.value = ImportState.Copying(name, 0, size)
                context.contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Could not open the chosen file." }
                    partial.outputStream().use { out ->
                        val buf = ByteArray(1 shl 20)
                        var copied = 0L
                        var lastReport = 0L
                        while (true) {
                            ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            copied += n
                            if (copied - lastReport >= (4 shl 20)) {
                                lastReport = copied
                                mutable.value = ImportState.Copying(name, copied, size)
                            }
                        }
                    }
                }
                // Only now replace whatever was in the slot.
                dir.listFiles { f -> f.isFile && f != partial }?.forEach { it.delete() }
                check(partial.renameTo(target)) { "Could not finish saving the model." }
                partial = null
                refresh()
                mutable.value = ImportState.Done(name)
                onImported(name)
            } catch (e: kotlinx.coroutines.CancellationException) {
                mutable.value = ImportState.Idle
                throw e
            } catch (e: Exception) {
                mutable.value = ImportState.Failed(e.message ?: "Import failed.")
            } finally {
                partial?.delete()
                refresh()
            }
        }
    }

    private fun query(uri: Uri): Pair<String?, Long> {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val s = c.getColumnIndex(OpenableColumns.SIZE)
                return (if (n >= 0) c.getString(n) else null) to (if (s >= 0 && !c.isNull(s)) c.getLong(s) else -1L)
            }
        }
        return null to -1L
    }

    fun clearState() { mutable.value = ImportState.Idle }

    companion object {
        val ALLOWED = setOf("task", "litertlm", "gguf")
        private const val MARGIN = 64L shl 20
        /** Strip any path and odd characters so a hostile display name cannot escape filesDir/models. */
        fun safeName(raw: String): String =
            raw.substringAfterLast('/').substringAfterLast('\\').replace(Regex("[^A-Za-z0-9._-]"), "_").trimStart('.').ifEmpty { "model" }
    }
}
