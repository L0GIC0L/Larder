package com.l0gic0l.larder.ai

import android.os.Bundle
import com.l0gic0l.larder.data.SettingsStore
import com.l0gic0l.tritomite.client.Jobs
import com.l0gic0l.tritomite.client.Tritomite
import com.l0gic0l.tritomite.client.TritomiteTrouble
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Has the language model in Tritomite answer, one request at a time. Without Tritomite, or without a model in it,
 * [isAvailable] is false and Larder gets by with its catalogue and rules.
 */
open class LlmService(private val settings: SettingsStore, private val line: Tritomite) {
    private val lock = Mutex()

    private val _loading = MutableStateFlow(false)
    /** True from a request until its first word: a model that rests takes a while to load. */
    val loading: StateFlow<Boolean> = _loading

    open suspend fun isAvailable(): Boolean = settings.current().useAi && line.refresh().writes

    /** For the scan log. */
    fun describe(): String = line.state.value.let { s ->
        when {
            !s.here -> "Tritomite isn't installed"
            !s.writes -> "Tritomite has no model"
            else -> "${s.model} in Tritomite" + (s.runsOn?.let { " on the $it" } ?: ", not loaded yet")
        }
    }

    /** The request being answered, so it can be stopped from elsewhere. */
    @Volatile private var active: Job? = null

    /** One-shot completion, capped at [maxTokens] of output. Cancelling the caller stops the model too. */
    open suspend fun complete(system: String, prompt: String, temperature: Double = 0.1, maxTokens: Int? = null): String = lock.withLock {
        coroutineScope {
            val work = async { ask(system, prompt, emptyList(), temperature, maxTokens) }
            active = work
            try {
                cleanup(work.await())
            } catch (c: CancellationException) {
                currentCoroutineContext().ensureActive()
                // Only this request was stopped, by [cancelCurrent].
                throw IllegalStateException("Stopped", c)
            } finally {
                active = null
            }
        }
    }

    /**
     * Asks about a [picture], which is only made ready when it can be sent. Without a Tritomite that looks at pictures, or a model
     * that can, the question is asked without it. [prompt] is told which of the two it is.
     */
    open suspend fun look(system: String, prompt: (Boolean) -> String, form: String, maxTokens: Int, picture: suspend () -> ByteArray?): String = lock.withLock {
        val seen = if (line.state.value.looks) picture() else null
        if (seen != null) try {
            return@withLock cleanup(ask(system, prompt(true), emptyList(), 0.1, maxTokens, form, seen))
        } catch (e: TritomiteTrouble) {
            // Somebody who stops it over there wants no second try.
            if (e.message?.startsWith("Stopped") == true) throw e
        }
        cleanup(ask(system, prompt(false), emptyList(), 0.1, maxTokens, form))
    }

    /** Stops whatever the model is generating right now; the caller sees an error and falls back. */
    fun cancelCurrent() { active?.cancel() }

    /** Streaming completion for chat. Emits the full text so far each time. */
    fun stream(system: String, history: List<Pair<String, String>>, prompt: String): Flow<String> = channelFlow {
        lock.withLock {
            val text = StringBuilder()
            // The pieces come one after another.
            send(cleanup(ask(system, prompt, history, 0.6, null) { text.append(it); trySend(cleanup(text.toString())) }))
        }
    }.buffer(kotlinx.coroutines.channels.Channel.UNLIMITED)

    private suspend fun ask(
        system: String, prompt: String, history: List<Pair<String, String>>, temperature: Double, maxTokens: Int?, form: String? = null, picture: ByteArray? = null,
        onPiece: (String) -> Unit = {},
    ): String {
        val ask = Bundle().apply {
            putString(Jobs.SYSTEM, system)
            putString(Jobs.PROMPT, prompt)
            putStringArray(Jobs.HISTORY, history.flatMap { listOf(it.first, it.second) }.toTypedArray())
            putDouble(Jobs.TEMPERATURE, temperature)
            maxTokens?.let { putInt(Jobs.MOST, it) }
            form?.let { putString(Jobs.FORM, it) }
        }
        _loading.value = true
        try {
            return line.work(if (picture != null) Jobs.LOOK else Jobs.WRITE, ask, picture?.let { p -> { to -> to.write(p) } }) { _loading.value = false; onPiece(it) }.getString(Jobs.TEXT).orEmpty()
        } finally {
            _loading.value = false
        }
    }

    private fun cleanup(s: String): String =
        s.replace(Regex("(?s)<think>.*?</think>"), "").replace("<think>", "").trim()
}
