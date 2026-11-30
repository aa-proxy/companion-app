package com.github.deadknight.aaproxycompanion.car.data

import com.github.deadknight.aaproxycompanion.ui.shared.extractTarGz
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.ResponseBody
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArraySet

class LogsRepository(
    private val scope: CoroutineScope,
    private val downloader: suspend () -> ResponseBody?,
    private val pollIntervalMs: Long = 4000L
) {
    enum class LogTab(val fileName: String, val title: String) {
        AA_PROXY("aa-proxy-rs.log", "AA Proxy"),
        MESSAGES("messages", "Messages")
    }

    private val listeners = CopyOnWriteArraySet<() -> Unit>()

    @Volatile
    private var aaProxyLines: List<String> = emptyList()

    @Volatile
    private var messageLines: List<String> = emptyList()

    private var pollJob: Job? = null

    fun start() {
        if (pollJob?.isActive == true) return

        pollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                runCatching { refreshOnce() }
                delay(pollIntervalMs)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
    }

    fun addListener(listener: () -> Unit) {
        listeners += listener
    }

    fun removeListener(listener: () -> Unit) {
        listeners -= listener
    }

    fun getLines(tab: LogTab): List<String> {
        return when (tab) {
            LogTab.AA_PROXY -> aaProxyLines
            LogTab.MESSAGES -> messageLines
        }
    }

    private suspend fun refreshOnce() {
        val body = downloader() ?: return

        val extracted = extractTarGzToMap(body)

        val newAaProxy = extracted["aa-proxy-rs.log"]
            ?.toString(StandardCharsets.UTF_8)
            ?.split('\n')
            ?.filter { it.isNotBlank() }
            ?.asReversed()
            ?: emptyList()

        val newMessages = extracted["messages"]
            ?.toString(StandardCharsets.UTF_8)
            ?.split('\n')
            ?.filter { it.isNotBlank() }
            ?.asReversed()
            ?: emptyList()

        val changed = newAaProxy != aaProxyLines || newMessages != messageLines
        if (!changed) return

        aaProxyLines = newAaProxy
        messageLines = newMessages

        listeners.forEach { it.invoke() }
    }

    private fun extractTarGzToMap(body: ResponseBody): Map<String, ByteArray> {
        val map = mutableMapOf<String, ByteArray>()

        body.extractTarGz { name, bytes ->
            map[name] = bytes
        }

        return map
    }
}