package com.l0gic0l.larder.ai

import android.app.DownloadManager
import android.content.Context
import com.l0gic0l.larder.data.SettingsStore
import com.l0gic0l.tritomite.client.Jobs
import com.l0gic0l.tritomite.client.Tritomite
import com.l0gic0l.tritomite.client.TritomiteTrouble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.File

/** What becomes of the models that Larder kept for itself up to 1.2.0. */
sealed interface OldModel {
    data object None : OldModel
    /** There is one, and no Tritomite to give it to. */
    data class Waiting(val bytes: Long) : OldModel
    data class Moving(val done: Long, val total: Long) : OldModel
    data class Failed(val reason: String) : OldModel
}

/**
 * Hands the model that an older Larder downloaded or imported over to Tritomite, so nobody downloads it twice. Larder's
 * own copy goes only once Tritomite has the model.
 */
class OldModels(private val context: Context, private val settings: SettingsStore, private val line: Tritomite) {
    private class Kept(val part: String, val fileName: String, val atLeast: Long)
    private val kept = listOf(
        Kept(Jobs.PART_OWN_TEXT, "imported.litertlm", 0),
        // Nine tenths of its size: less is a download cut short by Larder 1.1.0 or older, which used the final name.
        Kept(Jobs.PART_TEXT, "gemma-4-E2B-it.litertlm", 2_588_147_712 / 10 * 9),
    )

    private val lock = Mutex()
    private val _state = MutableStateFlow<OldModel>(OldModel.None)
    val state: StateFlow<OldModel> = _state

    fun dir(): File = File(context.getExternalFilesDir(null), "models")
    private fun file(k: Kept) = File(dir(), k.fileName)
    private fun usable(k: Kept) = file(k).let { it.isFile && it.length() >= k.atLeast && isModel(it) }

    /** Moves what there is to move. After a failure only [again] makes another try. */
    suspend fun move(again: Boolean = false): Unit = withContext(Dispatchers.IO) {
        lock.withLock {
            if (!dir().exists() || (_state.value is OldModel.Failed && !again)) return@withLock
            val old = kept.filter(::usable)
            if (old.isNotEmpty() && !line.refresh().here) { _state.value = OldModel.Waiting(old.sumOf { file(it).length() }); return@withLock }
            try {
                for (k in old) {
                    _state.value = OldModel.Moving(0, file(k).length())
                    val name = if (k.part == Jobs.PART_OWN_TEXT) settings.current().importedModel.ifBlank { null } else null
                    line.move(k.part, listOf(file(k)), name) { done, total -> _state.value = OldModel.Moving(done, total) }
                }
                forget()
                _state.value = OldModel.None
            } catch (e: TritomiteTrouble) {
                _state.value = OldModel.Failed(e.message ?: "Tritomite could not take the model")
            }
        }
    }

    /** Throws Larder's own copy away. */
    suspend fun delete(): Unit = withContext(Dispatchers.IO) { lock.withLock { forget(); _state.value = OldModel.None } }

    /** Leaves nothing behind, a download that was still running included. */
    private suspend fun forget() {
        val download = settings.current().downloadId
        if (download >= 0) context.getSystemService(DownloadManager::class.java)?.remove(download)
        dir().deleteRecursively()
        settings.forgetModels()
    }

    private companion object {
        /** Every .litertlm file starts with these eight letters. */
        fun isModel(f: File): Boolean {
            val start = ByteArray(8)
            return runCatching { DataInputStream(f.inputStream()).use { it.readFully(start) } }.isSuccess && String(start, Charsets.US_ASCII) == "LITERTLM"
        }
    }
}
