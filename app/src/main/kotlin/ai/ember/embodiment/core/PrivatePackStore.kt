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
import java.io.File
import java.util.zip.ZipFile

data class PackInfo(val sizeBytes: Long, val entries: Int)

/**
 * Importer for the optional private asset pack: a user-chosen .zip streamed (1 MB chunks, never held in memory)
 * into filesDir/private-pack/pack.zip. Entry names are validated against zip-slip before the pack is accepted;
 * the zip stays a zip (consumers read entries with ZipFile and must reuse [isSafeEntryName]). Never logs names,
 * counts or events. The UI shows the importer only while the private gate is unlocked.
 */
class PrivatePackStore(private val context: Context, private val scope: CoroutineScope) {
    val dir: File get() = File(context.filesDir, "private-pack").also { it.mkdirs() }
    private val packFile: File get() = File(dir, "pack.zip")

    private val mutableState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = mutableState.asStateFlow()
    private val mutableInfo = MutableStateFlow(readInfo())
    val info: StateFlow<PackInfo?> = mutableInfo.asStateFlow()
    private var job: Job? = null

    private fun readInfo(): PackInfo? = packFile.takeIf { it.isFile }?.let { f ->
        val n = try { ZipFile(f).use { it.size() } } catch (e: Exception) { 0 }
        PackInfo(f.length(), n)
    }

    fun clearState() { mutableState.value = ImportState.Idle }
    fun cancel() { job?.cancel() }

    fun delete() {
        dir.listFiles()?.forEach { it.delete() }
        mutableInfo.value = null
        mutableState.value = ImportState.Idle
    }

    fun import(uri: Uri) {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            val partial = File(dir, "pack.zip.partial")
            try {
                var size = -1L
                var display = ""
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); val s = c.getColumnIndex(OpenableColumns.SIZE)
                        if (n >= 0) display = c.getString(n) ?: ""
                        if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
                    }
                }
                if (!display.lowercase().endsWith(".zip")) {
                    mutableState.value = ImportState.Failed("Choose a .zip file."); return@launch
                }
                if (size > 0 && dir.usableSpace < size + (64L shl 20)) {
                    mutableState.value = ImportState.Failed("Not enough free space."); return@launch
                }
                mutableState.value = ImportState.Copying("pack", 0, size)
                context.contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Could not open the file." }
                    partial.outputStream().use { out ->
                        val buf = ByteArray(1 shl 20)
                        var copied = 0L; var last = 0L
                        while (true) {
                            ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n); copied += n
                            if (copied - last >= (4 shl 20)) { last = copied; mutableState.value = ImportState.Copying("pack", copied, size) }
                        }
                    }
                }
                val problem = validate(partial)
                if (problem != null) { mutableState.value = ImportState.Failed(problem); return@launch }
                packFile.delete()
                check(partial.renameTo(packFile)) { "Could not save the pack." }
                mutableInfo.value = readInfo()
                mutableState.value = ImportState.Done("pack")
            } catch (e: kotlinx.coroutines.CancellationException) {
                mutableState.value = ImportState.Idle; throw e
            } catch (e: Exception) {
                mutableState.value = ImportState.Failed("Import failed.")
            } finally {
                partial.delete()
            }
        }
    }

    /** Returns null when the zip is acceptable, else a short reason. */
    fun validate(file: File): String? {
        try {
            ZipFile(file).use { zip ->
                if (zip.size() > MAX_ENTRIES) return "Too many files in the zip."
                val root = dir.canonicalFile
                var total = 0L
                val names = zip.entries()
                while (names.hasMoreElements()) {
                    val e = names.nextElement()
                    if (!isSafeEntryName(e.name)) return "The zip contains an unsafe path."
                    if (!File(root, e.name).canonicalPath.startsWith(root.path + File.separator)) return "The zip contains an unsafe path."
                    total += maxOf(e.size, 0)
                    if (total > MAX_UNCOMPRESSED) return "The zip is too large when unpacked."
                }
            }
        } catch (e: Exception) {
            return "That is not a valid zip file."
        }
        return null
    }

    companion object {
        const val MAX_ENTRIES = 20_000L
        const val MAX_UNCOMPRESSED = 3L shl 30

        /** Zip-slip guard: relative, no parent segments, no drive letters, no NUL, sane length. */
        fun isSafeEntryName(name: String): Boolean {
            if (name.isEmpty() || name.length > 512) return false
            if (name.startsWith("/") || name.startsWith("\\")) return false
            if (name.contains('\u0000') || name.contains(':')) return false
            return name.split('/', '\\').none { it == ".." }
        }
    }
}
