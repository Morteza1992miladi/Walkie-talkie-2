package com.example.network

import com.example.data.model.AuthUser
import com.example.data.model.SavedChannelItem
import com.example.data.model.TransportMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val code: String) : ApiResult<Nothing>()
}

class ServerSignalingClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private var roomSocket: WebSocket? = null
    private var radarSocket: WebSocket? = null

    private fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed
        else "https://$trimmed"
    }

    private fun toWsUrl(baseUrl: String, pathAndQuery: String): String {
        val normalized = normalizeBaseUrl(baseUrl)
        val wsBase = when {
            normalized.startsWith("https://") -> "wss://${normalized.removePrefix("https://")}"
            normalized.startsWith("http://") -> "ws://${normalized.removePrefix("http://")}"
            else -> return ""
        }
        return "$wsBase$pathAndQuery"
    }

    suspend fun joinChannel(
        baseUrl: String,
        channelCode: String,
        passcode: String,
        mode: TransportMode
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val cleanBase = normalizeBaseUrl(baseUrl)
        if (cleanBase.isEmpty()) return@withContext ApiResult.Success(Unit)
        try {
            val payload = buildJsonObject {
                put("channelCode", channelCode)
                put("passcode", passcode)
                put("mode", if (mode == TransportMode.HOTSPOT) "hotspot" else "internet")
            }.toString()
            val req = Request.Builder()
                .url("$cleanBase/api/channels/join")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    ApiResult.Success(Unit)
                } else {
                    val errCode = runCatching {
                        json.parseToJsonElement(text).jsonObject["error"]?.jsonPrimitive?.content
                    }.getOrNull() ?: "GENERIC"
                    ApiResult.Error(errCode)
                }
            }
        } catch (_: Exception) {
            ApiResult.Error("GENERIC")
        }
    }

    suspend fun authLoginOrRegister(
        baseUrl: String,
        isRegister: Boolean,
        username: String,
        password: String,
        displayName: String
    ): ApiResult<Pair<String, AuthUser>> = withContext(Dispatchers.IO) {
        val cleanBase = normalizeBaseUrl(baseUrl)
        if (cleanBase.isEmpty()) return@withContext ApiResult.Error("GENERIC")
        try {
            val endpoint = if (isRegister) "/api/auth/register" else "/api/auth/login"
            val payload = buildJsonObject {
                put("username", username)
                put("password", password)
                put("displayName", displayName)
            }.toString()
            val req = Request.Builder()
                .url("$cleanBase$endpoint")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val obj = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
                if (resp.isSuccessful && obj != null) {
                    val token = obj["token"]?.jsonPrimitive?.content.orEmpty()
                    val userObj = obj["user"]?.jsonObject
                    val user = parseAuthUser(userObj)
                    if (token.isNotEmpty() && user != null) {
                        ApiResult.Success(token to user)
                    } else {
                        ApiResult.Error("GENERIC")
                    }
                } else {
                    val errCode = obj?.get("error")?.jsonPrimitive?.content ?: "GENERIC"
                    ApiResult.Error(errCode)
                }
            }
        } catch (_: Exception) {
            ApiResult.Error("GENERIC")
        }
    }

    suspend fun saveChannelToAccount(
        baseUrl: String,
        token: String,
        channelCode: String,
        mode: TransportMode,
        label: String
    ): ApiResult<List<SavedChannelItem>> = withContext(Dispatchers.IO) {
        val cleanBase = normalizeBaseUrl(baseUrl)
        if (cleanBase.isEmpty() || token.isBlank()) return@withContext ApiResult.Error("GENERIC")
        try {
            val payload = buildJsonObject {
                put("channelCode", channelCode)
                put("mode", if (mode == TransportMode.HOTSPOT) "hotspot" else "internet")
                put("label", label)
            }.toString()
            val req = Request.Builder()
                .url("$cleanBase/api/auth/channels")
                .header("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val obj = json.parseToJsonElement(text).jsonObject
                    val arr = obj["savedChannels"]?.jsonArray ?: JsonArray(emptyList())
                    ApiResult.Success(parseSavedChannels(arr))
                } else {
                    ApiResult.Error("GENERIC")
                }
            }
        } catch (_: Exception) {
            ApiResult.Error("GENERIC")
        }
    }

    fun connectRoomWebSocket(
        baseUrl: String,
        onOpen: () -> Unit,
        onJsonMessage: (JsonObject) -> Unit,
        onClosed: () -> Unit
    ) {
        val wsUrl = toWsUrl(baseUrl, "/ws")
        if (wsUrl.isEmpty()) return
        roomSocket?.cancel()
        val req = Request.Builder().url(wsUrl).build()
        roomSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onOpen()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { json.parseToJsonElement(text).jsonObject }
                    .getOrNull()
                    ?.let(onJsonMessage)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onClosed()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onClosed()
            }
        })
    }

    fun sendRoomJson(obj: JsonObject) {
        roomSocket?.send(obj.toString())
    }

    fun closeRoomWebSocket() {
        roomSocket?.close(1000, "disconnect")
        roomSocket = null
    }

    fun connectRadarWebSocket(
        baseUrl: String,
        onOpen: () -> Unit,
        onJsonMessage: (JsonObject) -> Unit,
        onClosed: () -> Unit
    ) {
        val wsUrl = toWsUrl(baseUrl, "/ws?radar=1")
        if (wsUrl.isEmpty()) return
        radarSocket?.cancel()
        val req = Request.Builder().url(wsUrl).build()
        radarSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onOpen()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { json.parseToJsonElement(text).jsonObject }
                    .getOrNull()
                    ?.let(onJsonMessage)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onClosed()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onClosed()
            }
        })
    }

    fun sendRadarJson(obj: JsonObject) {
        radarSocket?.send(obj.toString())
    }

    fun closeRadarWebSocket() {
        radarSocket?.close(1000, "radar stop")
        radarSocket = null
    }

    private fun parseAuthUser(obj: JsonObject?): AuthUser? {
        if (obj == null) return null
        val id = obj["id"]?.jsonPrimitive?.content ?: return null
        val username = obj["username"]?.jsonPrimitive?.content ?: return null
        val displayName = obj["displayName"]?.jsonPrimitive?.content ?: username
        val channels = obj["savedChannels"]?.jsonArray?.let { parseSavedChannels(it) } ?: emptyList()
        return AuthUser(id = id, username = username, displayName = displayName, savedChannels = channels)
    }

    private fun parseSavedChannels(arr: JsonArray): List<SavedChannelItem> {
        return arr.mapNotNull { elem ->
            val o = elem.jsonObject
            val code = o["channelCode"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val modeStr = (o["mode"] as? JsonPrimitive)?.content ?: "internet"
            val mode = if (modeStr == "hotspot") TransportMode.HOTSPOT else TransportMode.INTERNET
            val label = (o["label"] as? JsonPrimitive)?.content ?: ""
            SavedChannelItem(channelCode = code, mode = mode, label = label)
        }
    }
}
