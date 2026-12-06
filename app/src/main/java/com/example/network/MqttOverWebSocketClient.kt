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
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/**
 * Redundant multi-broker MQTT 3.1.1 over WSS client.
 * Connects simultaneously to all public brokers (including port 443 Eclipse WSS)
 * so peers never split across different brokers, and deduplicates incoming packets.
 */
class MqttOverWebSocketClient {
    companion object {
        private val BROKERS = listOf(
            "wss://mqtt.eclipseprojects.io:443/mqtt",
            "wss://broker.emqx.io:8084/mqtt",
            "wss://test.mosquitto.org:8081/mqtt",
            "wss://broker.hivemq.com:8884/mqtt"
        )
        private const val HANDSHAKE_TIMEOUT_MS = 7_500L
        private const val DEDUP_TTL_MS = 20_000L
        private const val MAX_DEDUP_ENTRIES = 600
        private const val MAX_PENDING_MESSAGES = 16
    }

    private class CopyOnWriteListLike {
        val handlers = ConcurrentHashMap.newKeySet<(String, ByteArray) -> Unit>()
    }

    private class BrokerSlot(val url: String) {
        @Volatile var webSocket: WebSocket? = null
        @Volatile var isMqttConnected: Boolean = false
        val rxBuffer = ByteArrayOutputStream()
        val rxLock = Any()
        var pingJob: Job? = null
        var handshakeJob: Job? = null
        var reconnectJob: Job? = null
        var failureCount: Int = 0
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val packetIdGen = AtomicInteger(1)
    private val subscriptions = ConcurrentHashMap<String, CopyOnWriteListLike>()
    private val slots = BROKERS.map { BrokerSlot(it) }
    private val shouldRun = AtomicBoolean(false)

    private val dedupLock = Any()
    private val seenHashes = LinkedHashMap<String, Long>(MAX_DEDUP_ENTRIES, 0.75f, true)

    private val pendingLock = Any()
    private val pendingQueue = ArrayDeque<Pair<String, ByteArray>>(MAX_PENDING_MESSAGES)

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _connectedBrokerCount = MutableStateFlow(0)
    val connectedBrokerCount: StateFlow<Int> = _connectedBrokerCount.asStateFlow()

    @Volatile
    var onAnyBrokerConnected: (() -> Unit)? = null

    fun start() {
        if (shouldRun.compareAndSet(false, true)) {
            slots.forEach { slot ->
                connectSlot(slot)
            }
        }
    }

    fun reconnectAll() {
        if (!shouldRun.get()) {
            start()
            return
        }
        slots.forEach { slot ->
            slot.reconnectJob?.cancel()
            slot.handshakeJob?.cancel()
            slot.pingJob?.cancel()
            slot.isMqttConnected = false
            slot.failureCount = 0
            slot.webSocket?.cancel()
            slot.webSocket = null
            synchronized(slot.rxLock) { slot.rxBuffer.reset() }
            connectSlot(slot)
        }
        recomputeConnectedState()
    }

    fun stop() {
        shouldRun.set(false)
        slots.forEach { slot ->
            slot.pingJob?.cancel()
            slot.handshakeJob?.cancel()
            slot.reconnectJob?.cancel()
            slot.isMqttConnected = false
            slot.webSocket?.close(1000, "client stop")
            slot.webSocket = null
            synchronized(slot.rxLock) { slot.rxBuffer.reset() }
        }
        synchronized(pendingLock) { pendingQueue.clear() }
        recomputeConnectedState()
    }

    fun subscribe(topic: String, onMessage: (String, ByteArray) -> Unit): () -> Unit {
        start()
        val holder = subscriptions.getOrPut(topic) { CopyOnWriteListLike() }
        val wasEmpty = holder.handlers.isEmpty()
        holder.handlers.add(onMessage)
        if (wasEmpty) {
            slots.forEach { slot ->
                if (slot.isMqttConnected) {
                    sendSubscribe(slot, topic)
                }
            }
        }
        return {
            holder.handlers.remove(onMessage)
            if (holder.handlers.isEmpty()) {
                subscriptions.remove(topic)
                slots.forEach { slot ->
                    if (slot.isMqttConnected) {
                        sendUnsubscribe(slot, topic)
                    }
                }
            }
        }
    }

    fun publish(topic: String, payload: String, queueIfDisconnected: Boolean = false) {
        publish(topic, payload.toByteArray(StandardCharsets.UTF_8), queueIfDisconnected)
    }

    fun publish(topic: String, payload: ByteArray, queueIfDisconnected: Boolean = false) {
        val pkt = encodePublish(topic, payload).toByteString()
        var sentCount = 0
        slots.forEach { slot ->
            val ws = slot.webSocket
            if (slot.isMqttConnected && ws != null) {
                if (ws.send(pkt)) {
                    sentCount++
                }
            }
        }
        if (sentCount == 0 && queueIfDisconnected && shouldRun.get()) {
            synchronized(pendingLock) {
                if (pendingQueue.size >= MAX_PENDING_MESSAGES) {
                    pendingQueue.removeFirst()
                }
                pendingQueue.addLast(topic to payload)
            }
        }
    }

    private fun connectSlot(slot: BrokerSlot) {
        if (!shouldRun.get()) return
        val req = Request.Builder()
            .url(slot.url)
            .header("Sec-WebSocket-Protocol", "mqtt")
            .build()

        synchronized(slot.rxLock) { slot.rxBuffer.reset() }
        slot.webSocket?.cancel()
        slot.isMqttConnected = false
        recomputeConnectedState()

        slot.handshakeJob?.cancel()
        slot.handshakeJob = scope.launch {
            delay(HANDSHAKE_TIMEOUT_MS)
            if (shouldRun.get() && !slot.isMqttConnected) {
                slot.webSocket?.cancel()
                handleSlotDisconnect(slot)
            }
        }

        val listener = object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                if (ws !== slot.webSocket) return
                val clientId = "wl_${Random.nextInt(10000000, 99999999)}"
                ws.send(encodeConnect(clientId).toByteString())
            }

            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                if (ws !== slot.webSocket) return
                processIncomingBytes(slot, ws, bytes.toByteArray())
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (ws !== slot.webSocket) return
                handleSlotDisconnect(slot)
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (ws !== slot.webSocket) return
                handleSlotDisconnect(slot)
            }
        }
        slot.webSocket = httpClient.newWebSocket(req, listener)
    }

    private fun handleSlotDisconnect(slot: BrokerSlot) {
        slot.handshakeJob?.cancel()
        slot.pingJob?.cancel()
        slot.isMqttConnected = false
        slot.webSocket = null
        recomputeConnectedState()

        if (!shouldRun.get()) return
        slot.reconnectJob?.cancel()
        slot.failureCount = (slot.failureCount + 1).coerceAtMost(6)
        val backoffMs = (1500L * (1 shl (slot.failureCount - 1).coerceAtMost(3))).coerceAtMost(12_000L)
        slot.reconnectJob = scope.launch {
            delay(backoffMs)
            if (shouldRun.get()) {
                connectSlot(slot)
            }
        }
    }

    private fun recomputeConnectedState() {
        val count = slots.count { it.isMqttConnected }
        _connectedBrokerCount.value = count
        _connected.value = count > 0
    }

    private fun flushPendingQueue(slot: BrokerSlot) {
        val ws = slot.webSocket ?: return
        if (!slot.isMqttConnected) return
        val items = synchronized(pendingLock) {
            if (pendingQueue.isEmpty()) emptyList()
            else pendingQueue.toList().also { pendingQueue.clear() }
        }
        items.forEach { (topic, payload) ->
            ws.send(encodePublish(topic, payload).toByteString())
        }
    }

    private fun processIncomingBytes(slot: BrokerSlot, ws: WebSocket, chunk: ByteArray) {
        val packets = mutableListOf<Pair<Int, ByteArray>>()
        synchronized(slot.rxLock) {
            slot.rxBuffer.write(chunk)
            val data = slot.rxBuffer.toByteArray()
            var offset = 0
            while (offset + 2 <= data.size) {
                val header = data[offset].toInt() and 0xFF
                var multiplier = 1
                var remainingLen = 0
                var idx = offset + 1
                var incomplete = false
                while (true) {
                    if (idx >= data.size) {
                        incomplete = true
                        break
                    }
                    val encodedByte = data[idx].toInt() and 0xFF
                    idx++
                    remainingLen += (encodedByte and 127) * multiplier
                    if ((encodedByte and 128) == 0) break
                    multiplier *= 128
                }
                if (incomplete || idx + remainingLen > data.size) break
                val body = data.copyOfRange(idx, idx + remainingLen)
                packets.add(header to body)
                offset = idx + remainingLen
            }
            if (offset > 0) {
                val rem = data.copyOfRange(offset, data.size)
                slot.rxBuffer.reset()
                slot.rxBuffer.write(rem)
            }
        }

        for ((header, body) in packets) {
            if (ws !== slot.webSocket) return
            val packetType = (header ushr 4) and 0x0F
            when (packetType) {
                2 -> { // CONNACK
                    if (body.size >= 2 && (body[1].toInt() and 0xFF) == 0) {
                        slot.handshakeJob?.cancel()
                        slot.failureCount = 0
                        slot.isMqttConnected = true
                        recomputeConnectedState()
                        subscriptions.keys.forEach { sendSubscribe(slot, it) }
                        startKeepAliveLoop(slot)
                        flushPendingQueue(slot)
                        onAnyBrokerConnected?.invoke()
                    } else {
                        handleSlotDisconnect(slot)
                    }
                }
                3 -> { // PUBLISH
                    val qos = (header ushr 1) and 0x03
                    if (body.size >= 2) {
                        val topicLen = ((body[0].toInt() and 0xFF) shl 8) or (body[1].toInt() and 0xFF)
                        if (2 + topicLen <= body.size) {
                            val topic = String(body, 2, topicLen, StandardCharsets.UTF_8)
                            var pos = 2 + topicLen
                            if (qos > 0 && pos + 2 <= body.size) {
                                pos += 2
                            }
                            val payload = body.copyOfRange(pos, body.size)
                            dispatchDeduplicated(topic, payload)
                        }
                    }
                }
                14 -> { // DISCONNECT
                    handleSlotDisconnect(slot)
                }
            }
        }
    }

    private fun dispatchDeduplicated(topic: String, payload: ByteArray) {
        val now = System.currentTimeMillis()
        val digestKey = computeDigestKey(topic, payload)
        val isDuplicate = synchronized(dedupLock) {
            val prev = seenHashes[digestKey]
            if (prev != null && (now - prev) < DEDUP_TTL_MS) {
                true
            } else {
                seenHashes[digestKey] = now
                if (seenHashes.size > MAX_DEDUP_ENTRIES) {
                    val iter = seenHashes.entries.iterator()
                    var removed = 0
                    while (iter.hasNext() && removed < 120) {
                        iter.next()
                        iter.remove()
                        removed++
                    }
                }
                false
            }
        }
        if (isDuplicate) return

        subscriptions[topic]?.handlers?.forEach { handler ->
            runCatching { handler(topic, payload) }
        }
    }

    private fun computeDigestKey(topic: String, payload: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(topic.toByteArray(StandardCharsets.UTF_8))
        md.update(0.toByte())
        md.update(payload)
        return md.digest().take(12).joinToString("") { "%02x".format(it) }
    }

    private fun startKeepAliveLoop(slot: BrokerSlot) {
        slot.pingJob?.cancel()
        slot.pingJob = scope.launch {
            while (slot.isMqttConnected && shouldRun.get()) {
                delay(22_000)
                if (slot.isMqttConnected) {
                    slot.webSocket?.send(byteArrayOf(0xC0.toByte(), 0x00).toByteString())
                }
            }
        }
    }

    private fun nextPacketId(): Int =
        packetIdGen.updateAndGet { cur -> if (cur >= 65_000) 1 else cur + 1 }

    private fun sendSubscribe(slot: BrokerSlot, topic: String) {
        val pkt = encodeSubscribe(nextPacketId(), topic)
        slot.webSocket?.send(pkt.toByteString())
    }

    private fun sendUnsubscribe(slot: BrokerSlot, topic: String) {
        val pkt = encodeUnsubscribe(nextPacketId(), topic)
        slot.webSocket?.send(pkt.toByteString())
    }

    private fun encodeConnect(clientId: String): ByteArray {
        val clientIdBytes = encodeMqttString(clientId)
        val variableHeader = byteArrayOf(
            0x00, 0x04, 'M'.code.toByte(), 'Q'.code.toByte(), 'T'.code.toByte(), 'T'.code.toByte(),
            0x04, // MQTT 3.1.1
            0x02, // Clean session
            0x00, 0x3C // Keep alive 60s
        )
        val body = variableHeader + clientIdBytes
        return buildPacket(0x10, body)
    }

    private fun encodeSubscribe(packetId: Int, topic: String): ByteArray {
        val topicBytes = encodeMqttString(topic)
        val body = ByteArrayOutputStream().apply {
            write((packetId ushr 8) and 0xFF)
            write(packetId and 0xFF)
            write(topicBytes)
            write(0x00) // QoS 0
        }.toByteArray()
        return buildPacket(0x82, body)
    }

    private fun encodeUnsubscribe(packetId: Int, topic: String): ByteArray {
        val topicBytes = encodeMqttString(topic)
        val body = ByteArrayOutputStream().apply {
            write((packetId ushr 8) and 0xFF)
            write(packetId and 0xFF)
            write(topicBytes)
        }.toByteArray()
        return buildPacket(0xA2, body)
    }

    private fun encodePublish(topic: String, payload: ByteArray): ByteArray {
        val topicBytes = encodeMqttString(topic)
        val body = ByteArrayOutputStream(topicBytes.size + payload.size).apply {
            write(topicBytes)
            write(payload)
        }.toByteArray()
        return buildPacket(0x30, body)
    }

    private fun encodeMqttString(s: String): ByteArray {
        val bytes = s.toByteArray(StandardCharsets.UTF_8)
        return byteArrayOf(((bytes.size ushr 8) and 0xFF).toByte(), (bytes.size and 0xFF).toByte()) + bytes
    }

    private fun buildPacket(headerByte: Int, body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(body.size + 5)
        out.write(headerByte)
        var x = body.size
        do {
            var encoded = x % 128
            x /= 128
            if (x > 0) encoded = encoded or 128
            out.write(encoded)
        } while (x > 0)
        out.write(body)
        return out.toByteArray()
    }
}
