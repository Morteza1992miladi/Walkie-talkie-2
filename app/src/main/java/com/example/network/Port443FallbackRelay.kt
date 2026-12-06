package com.example.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Standard HTTPS / WSS (Port 443) fallback signaling relay via ntfy.sh.
 * Used alongside MQTT-over-WSS for low-frequency radar discovery, call invites,
 * presence, chat, quick statuses, and SOS so phones behind restrictive carrier
 * firewalls can always find each other online.
 */
class Port443FallbackRelay {
    private class HandlerHolder(val originalTopic: String) {
        val handlers = ConcurrentHashMap.newKeySet<(String, ByteArray) -> Unit>()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val textMedia = "text/plain; charset=utf-8".toMediaType()
    private val shouldRun = AtomicBoolean(false)

    // sanitizedTopic -> HandlerHolder
    private val subscriptions = ConcurrentHashMap<String, HandlerHolder>()
    private val lastPublishAtByTopic = ConcurrentHashMap<String, Long>()
    private val seenEventIds = ConcurrentHashMap<String, Long>()

    @Volatile private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var topicResubscribeJob: Job? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    @Volatile
    var onConnected: (() -> Unit)? = null

    fun subscribe(topic: String, onMessage: (String, ByteArray) -> Unit): () -> Unit {
        shouldRun.set(true)
        val safeTopic = sanitizeTopic(topic)
        val holder = subscriptions.getOrPut(safeTopic) { HandlerHolder(topic) }
        val wasEmpty = holder.handlers.isEmpty()
        holder.handlers.add(onMessage)
        if (wasEmpty) {
            scheduleSocketRefresh()
        }
        return {
            holder.handlers.remove(onMessage)
            if (holder.handlers.isEmpty()) {
                subscriptions.remove(safeTopic)
                scheduleSocketRefresh()
            }
        }
    }

    fun publish(topic: String, payload: String, minIntervalMs: Long = 0L) {
        if (payload.length > 3_900) return
        val safeTopic = sanitizeTopic(topic)
        val now = System.currentTimeMillis()
        if (minIntervalMs > 0L) {
            val prev = lastPublishAtByTopic[safeTopic] ?: 0L
            if (now - prev < minIntervalMs) return
        }
        lastPublishAtByTopic[safeTopic] = now

        val req = Request.Builder()
            .url("https://ntfy.sh/$safeTopic")
            .post(payload.toRequestBody(textMedia))
            .build()
        httpClient.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = Unit
            override fun onResponse(call: Call, response: Response) {
                response.close()
            }
        })
    }

    fun reconnect() {
        if (!shouldRun.get() || subscriptions.isEmpty()) return
        reconnectJob?.cancel()
        connectSocketNow()
    }

    fun stop() {
        shouldRun.set(false)
        reconnectJob?.cancel()
        topicResubscribeJob?.cancel()
        _connected.value = false
        webSocket?.close(1000, "relay stop")
        webSocket = null
    }

    private fun scheduleSocketRefresh() {
        topicResubscribeJob?.cancel()
        topicResubscribeJob = scope.launch {
            delay(250)
            if (!shouldRun.get() || subscriptions.isEmpty()) {
                webSocket?.close(1000, "no topics")
                webSocket = null
                _connected.value = false
            } else {
                connectSocketNow()
            }
        }
    }

    private fun connectSocketNow() {
        if (!shouldRun.get()) return
        val topics = subscriptions.keys.toList().sorted()
        if (topics.isEmpty()) return

        val url = "wss://ntfy.sh/${topics.joinToString(",")}/ws?since=8s"
        val req = Request.Builder().url(url).build()

        webSocket?.cancel()
        _connected.value = false

        val listener = object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                if (ws !== webSocket) return
                _connected.value = true
                onConnected?.invoke()
            }

            override fun onMessage(ws: WebSocket, text: String) {
                if (ws !== webSocket) return
                runCatching {
                    val obj = JSONObject(text)
                    val event = obj.optString("event")
                    if (event == "open") {
                        _connected.value = true
                        return
                    }
                    if (event != "message") return
                    val eventId = obj.optString("id")
                    val nowMs = System.currentTimeMillis()
                    if (eventId.isNotBlank()) {
                        val prev = seenEventIds.putIfAbsent(eventId, nowMs)
                        if (prev != null) return
                        if (seenEventIds.size > 400) {
                            seenEventIds.entries.removeIf { nowMs - it.value > 60_000L }
                        }
                    }
                    val eventTimeSec = obj.optLong("time", nowMs / 1000L)
                    if ((nowMs / 1000L) - eventTimeSec > 90L) return

                    val safeTopic = obj.optString("topic")
                    val message = obj.optString("message")
                    if (safeTopic.isBlank() || message.isBlank()) return

                    val holder = subscriptions[safeTopic] ?: return
                    val bytes = message.toByteArray(StandardCharsets.UTF_8)
                    holder.handlers.forEach { handler ->
                        runCatching { handler(holder.originalTopic, bytes) }
                    }
                }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (ws !== webSocket) return
                scheduleReconnect()
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (ws !== webSocket) return
                scheduleReconnect()
            }
        }
        webSocket = httpClient.newWebSocket(req, listener)
    }

    private fun scheduleReconnect() {
        _connected.value = false
        webSocket = null
        if (!shouldRun.get() || subscriptions.isEmpty()) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(3_000L)
            if (shouldRun.get() && subscriptions.isNotEmpty()) {
                connectSocketNow()
            }
        }
    }

    private fun sanitizeTopic(topic: String): String {
        val stripped = topic.removePrefix("wavelink/v2/").replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return "wavelink_v2_$stripped".take(64)
    }
}
