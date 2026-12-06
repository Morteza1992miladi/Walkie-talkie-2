package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.crypto.WaveLinkCrypto
import com.example.data.model.AppTab
import com.example.data.model.AudioQuality
import com.example.data.model.AudioSettings
import com.example.data.model.AuthUser
import com.example.data.model.CallHistoryEntry
import com.example.data.model.CameraResolutionPreset
import com.example.data.model.CameraSettings
import com.example.data.model.ChannelMessage
import com.example.data.model.ConnectionStatus
import com.example.data.model.FlashMode
import com.example.data.model.HotspotPairingPayload
import com.example.data.model.HotspotSubTab
import com.example.data.model.IncomingCallInvite
import com.example.data.model.IncomingTransferPreview
import com.example.data.model.LanguageCode
import com.example.data.model.LensMode
import com.example.data.model.MessageKind
import com.example.data.model.PeerInfo
import com.example.data.model.RadarPeer
import com.example.data.model.RearCameraSensor
import com.example.data.model.SavedSession
import com.example.data.model.ThemeConfig
import com.example.data.model.ThemeMode
import com.example.data.model.TorchPattern
import com.example.data.model.TransportMode
import com.example.data.model.TrustedContact
import com.example.data.preferences.WaveLinkPreferences
import com.example.media.AudioEngine
import com.example.media.TorchAndCameraHelper
import com.example.network.ApiResult
import com.example.network.MqttOverWebSocketClient
import com.example.network.Port443FallbackRelay
import com.example.network.ServerSignalingClient
import com.example.service.KeepAliveService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.spec.SecretKeySpec

data class IntercomUiState(
    val radarId: String = "",
    val activeTab: AppTab = AppTab.RADIO,
    val mode: TransportMode = TransportMode.INTERNET,
    val hotspotSubTab: HotspotSubTab = HotspotSubTab.DIRECT,
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val channelCode: String = "TOWER-01",
    val passcode: String = "",
    val deviceName: String = "دکل ۱ - تکنسین",
    val avatarBase64: String? = null,
    val language: LanguageCode = LanguageCode.FA,
    val themeConfig: ThemeConfig = ThemeConfig(),
    val audioSettings: AudioSettings = AudioSettings(),
    val cameraSettings: CameraSettings = CameraSettings(),
    val customServerUrl: String = "",
    val serverUrlSavedToast: Boolean = false,
    val authUser: AuthUser? = null,
    val authToken: String? = null,
    val authError: String? = null,
    val authBusy: Boolean = false,
    val internetOnline: Boolean = true,
    val relayConnected: Boolean = false,
    val relayBrokerCount: Int = 0,
    val localIps: List<String> = emptyList(),
    val peers: List<PeerInfo> = emptyList(),
    val activeSpeakerName: String? = null,
    val isTalking: Boolean = false,
    val openMic: Boolean = false,
    val videoCallActive: Boolean = false,
    val remoteVideoFrames: Map<String, ByteArray> = emptyMap(),
    val rttMs: Int? = null,
    val errorCode: String? = null,
    val callDurationSeconds: Long = 0L,
    val messages: List<ChannelMessage> = emptyList(),
    val targetPeerId: String? = null,
    val uploadProgress: Int? = null,
    val incomingPreviews: List<IncomingTransferPreview> = emptyList(),
    val remoteTypingName: String? = null,
    val customStatuses: List<String> = emptyList(),
    val radarPeers: List<RadarPeer> = emptyList(),
    val trustedContacts: List<TrustedContact> = emptyList(),
    val incomingCallInvite: IncomingCallInvite? = null,
    val ringSentToRadarId: String? = null,
    val offlinePairingCode: String = "",
    val callHistory: List<CallHistoryEntry> = emptyList(),
    val screenLocked: Boolean = false,
    val settingsOpen: Boolean = false,
    val sosAlertFrom: String? = null,
    val toastMessage: String? = null,
    val torchOn: Boolean = false,
    val torchBrightness: Int = 100,
    val torchPattern: TorchPattern = TorchPattern.STEADY,
    val manualFlashHeld: Boolean = false,
    val torchSupported: Boolean = false,
    val rearSensors: List<RearCameraSensor> = emptyList()
)

class IntercomViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = WaveLinkPreferences(appContext)
    private val audioEngine = AudioEngine(appContext)
    private val torchHelper = TorchAndCameraHelper(appContext)
    private val mqttClient = MqttOverWebSocketClient()
    private val ntfyRelay = Port443FallbackRelay()
    private val serverClient = ServerSignalingClient()

    private val _uiState = MutableStateFlow(IntercomUiState())
    val uiState: StateFlow<IntercomUiState> = _uiState.asStateFlow()
    val audioSpectrum: StateFlow<List<Float>> = audioEngine.spectrum

    private var aesKey: SecretKeySpec? = null
    private var mqttUnsubRoom: (() -> Unit)? = null
    private var mqttUnsubRadar: (() -> Unit)? = null
    private var ntfyUnsubRoom: (() -> Unit)? = null
    private var ntfyUnsubRadar: (() -> Unit)? = null
    private var heartbeatJob: Job? = null
    private var radarBeaconJob: Job? = null
    private var durationTimerJob: Job? = null
    private var uploadJob: Job? = null
    private var sessionStartMillis: Long = 0L
    private var sessionHadVideo: Boolean = false
    private val seenParticipants = LinkedHashSet<String>()
    @Volatile private var hasSeenNetworkCallback = false
    @Volatile private var lastImmediateBeaconAt = 0L
    @Volatile private var lastPresenceReplyAt = 0L

    // Chunk reassembly buffer: transferId -> ChunkAccumulator
    private class ChunkAccumulator(
        val senderId: String,
        val senderName: String,
        val kind: String,
        val mimeType: String,
        val fileName: String?,
        val caption: String?,
        val targetPeerId: String?,
        val targetPeerName: String?,
        val totalChunks: Int
    ) {
        val parts = ConcurrentHashMap<Int, String>()
    }

    private val incomingChunks = ConcurrentHashMap<String, ChunkAccumulator>()
    private val peerLastSeenMap = ConcurrentHashMap<String, PeerInfo>()
    private val radarPeersMap = ConcurrentHashMap<String, RadarPeer>()
    private val seenWireKeys = ConcurrentHashMap<String, Long>()
    private val seenInviteKeys = ConcurrentHashMap<String, Long>()
    private val networkCallback: ConnectivityManager.NetworkCallback

    init {
        viewModelScope.launch {
            val radarId = prefs.ensureRadarId()
            _uiState.update {
                it.copy(
                    radarId = radarId,
                    torchSupported = torchHelper.torchSupported.value,
                    rearSensors = torchHelper.enumerateRearSensors(),
                    localIps = KeepAliveService.getLocalIpv4Addresses().toList()
                )
            }
            prefs.stateFlow.collect { stored ->
                _uiState.update { cur ->
                    val shouldFillSession = cur.status == ConnectionStatus.DISCONNECTED &&
                        cur.channelCode == "TOWER-01" && stored.savedSession.channelCode.isNotBlank()
                    cur.copy(
                        radarId = stored.radarId,
                        language = stored.language,
                        themeConfig = stored.themeConfig,
                        deviceName = stored.deviceName,
                        avatarBase64 = stored.avatarBase64,
                        audioSettings = stored.audioSettings,
                        cameraSettings = stored.cameraSettings,
                        customServerUrl = stored.customServerUrl,
                        customStatuses = stored.customStatuses,
                        trustedContacts = stored.trustedContacts,
                        callHistory = stored.callHistory,
                        mode = if (shouldFillSession) stored.savedSession.mode else cur.mode,
                        channelCode = if (shouldFillSession) stored.savedSession.channelCode else cur.channelCode,
                        passcode = if (shouldFillSession) stored.savedSession.passcode else cur.passcode
                    )
                }
            }
        }

        // Observe service disconnect action
        viewModelScope.launch {
            KeepAliveService.disconnectRequests.collect { disconnect() }
        }

        // Observe LAN mesh messages
        viewModelScope.launch {
            KeepAliveService.incomingLanMessages.collect { msg ->
                handleLanMeshPacket(msg.senderIp, msg.json)
            }
        }

        // Observe relay connection state
        viewModelScope.launch {
            combine(
                mqttClient.connected,
                mqttClient.connectedBrokerCount,
                ntfyRelay.connected
            ) { mqttUp, mqttCount, ntfyUp ->
                val totalCount = mqttCount + if (ntfyUp) 1 else 0
                (mqttUp || ntfyUp) to totalCount
            }.collect { (connected, count) ->
                _uiState.update { it.copy(relayConnected = connected, relayBrokerCount = count) }
            }
        }

        mqttClient.onAnyBrokerConnected = { emitImmediateRadarAndPresence() }
        ntfyRelay.onConnected = { emitImmediateRadarAndPresence() }

        // Monitor network connectivity
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        _uiState.update { it.copy(internetOnline = checkInternetAvailable(cm)) }
        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                refreshNetworkStatus(cm)
                if (hasSeenNetworkCallback) {
                    mqttClient.reconnectAll()
                    ntfyRelay.reconnect()
                }
                hasSeenNetworkCallback = true
            }

            override fun onLost(network: Network) = refreshNetworkStatus(cm)
            override fun onCapabilitiesChanged(network: Network, nc: NetworkCapabilities) = refreshNetworkStatus(cm)
        }
        runCatching { cm.registerDefaultNetworkCallback(networkCallback) }

        startRadarDiscovery()
    }

    override fun onCleared() {
        super.onCleared()
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        runCatching { cm.unregisterNetworkCallback(networkCallback) }
        disconnect()
        mqttUnsubRadar?.invoke()
        ntfyUnsubRadar?.invoke()
        mqttClient.stop()
        ntfyRelay.stop()
        audioEngine.release()
        torchHelper.stopPatternAndTorch()
        KeepAliveService.stop(appContext)
    }

    private fun refreshNetworkStatus(cm: ConnectivityManager) {
        _uiState.update {
            it.copy(
                internetOnline = checkInternetAvailable(cm),
                localIps = KeepAliveService.getLocalIpv4Addresses().toList()
            )
        }
    }

    private fun checkInternetAvailable(cm: ConnectivityManager): Boolean {
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun checkConnectivityNow() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        refreshNetworkStatus(cm)
        mqttClient.reconnectAll()
        ntfyRelay.reconnect()
        emitImmediateRadarAndPresence(force = true)
    }

    fun refreshOnlineRadar() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        refreshNetworkStatus(cm)
        mqttClient.reconnectAll()
        ntfyRelay.reconnect()
        emitImmediateRadarAndPresence(force = true)
    }

    // Navigation & UI toggles
    fun selectTab(tab: AppTab) = _uiState.update { it.copy(activeTab = tab) }
    fun setMode(mode: TransportMode) = _uiState.update { it.copy(mode = mode, errorCode = null) }
    fun setHotspotSubTab(subTab: HotspotSubTab) = _uiState.update { it.copy(hotspotSubTab = subTab) }
    fun setChannelCode(value: String) = _uiState.update { it.copy(channelCode = value.uppercase().take(24), errorCode = null) }
    fun setPasscode(value: String) = _uiState.update { it.copy(passcode = value.take(32), errorCode = null) }
    fun setSettingsOpen(open: Boolean) = _uiState.update { it.copy(settingsOpen = open) }
    fun setScreenLocked(locked: Boolean) = _uiState.update { it.copy(screenLocked = locked) }
    fun dismissSosBanner() = _uiState.update { it.copy(sosAlertFrom = null) }
    fun dismissToast() = _uiState.update { it.copy(toastMessage = null) }
    fun setTargetPeerId(peerId: String?) = _uiState.update { it.copy(targetPeerId = peerId) }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
        viewModelScope.launch {
            delay(2800)
            _uiState.update { if (it.toastMessage == msg) it.copy(toastMessage = null) else it }
        }
    }

    // Preferences updates
    fun setLanguage(lang: LanguageCode) {
        _uiState.update { it.copy(language = lang) }
        viewModelScope.launch { prefs.setLanguage(lang) }
    }

    fun setThemeMode(mode: ThemeMode) {
        val next = _uiState.value.themeConfig.copy(mode = mode)
        _uiState.update { it.copy(themeConfig = next) }
        viewModelScope.launch { prefs.setThemeConfig(next) }
    }

    fun setThemeSchedule(lightStart: String, darkStart: String) {
        val next = _uiState.value.themeConfig.copy(mode = ThemeMode.SCHEDULE, lightStart = lightStart, darkStart = darkStart)
        _uiState.update { it.copy(themeConfig = next) }
        viewModelScope.launch { prefs.setThemeConfig(next) }
    }

    fun setDeviceName(name: String) {
        val clean = name.take(32)
        _uiState.update { it.copy(deviceName = clean) }
        viewModelScope.launch { prefs.setDeviceName(clean) }
    }

    fun setAvatarFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val b64 = TorchAndCameraHelper.compressAvatarUriToBase64(appContext, uri)
            if (b64 != null) {
                prefs.setAvatarBase64(b64)
            }
        }
    }

    fun removeAvatar() {
        viewModelScope.launch { prefs.setAvatarBase64(null) }
    }

    fun updateAudioSettings(transform: (AudioSettings) -> AudioSettings) {
        val next = transform(_uiState.value.audioSettings)
        _uiState.update { it.copy(audioSettings = next) }
        viewModelScope.launch { prefs.setAudioSettings(next) }
    }

    fun updateCameraSettings(transform: (CameraSettings) -> CameraSettings) {
        val next = transform(_uiState.value.cameraSettings)
        _uiState.update { it.copy(cameraSettings = next) }
        viewModelScope.launch { prefs.setCameraSettings(next) }
    }

    fun saveCustomServerUrl(url: String) {
        val cleaned = url.trim().trimEnd('/')
        _uiState.update { it.copy(customServerUrl = cleaned, serverUrlSavedToast = true) }
        viewModelScope.launch {
            prefs.setCustomServerUrl(cleaned)
            delay(2000)
            _uiState.update { it.copy(serverUrlSavedToast = false) }
        }
    }

    // Operator account (optional when serverUrl configured)
    fun authenticate(isRegister: Boolean, username: String, password: String) {
        val url = _uiState.value.customServerUrl
        if (url.isBlank()) {
            _uiState.update { it.copy(authError = "GENERIC") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            when (val res = serverClient.authLoginOrRegister(url, isRegister, username, password, _uiState.value.deviceName)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(authBusy = false, authToken = res.data.first, authUser = res.data.second)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(authBusy = false, authError = res.code)
                }
            }
        }
    }

    fun signOut() {
        _uiState.update { it.copy(authToken = null, authUser = null, authError = null) }
    }

    // Custom statuses
    fun addCustomStatus(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val next = (_uiState.value.customStatuses + clean).distinct().take(12)
        _uiState.update { it.copy(customStatuses = next) }
        viewModelScope.launch { prefs.setCustomStatuses(next) }
    }

    fun removeCustomStatus(text: String) {
        val next = _uiState.value.customStatuses.filterNot { it == text }
        _uiState.update { it.copy(customStatuses = next) }
        viewModelScope.launch { prefs.setCustomStatuses(next) }
    }

    // Flashlight signaling deck
    fun toggleTorch(enabled: Boolean) {
        _uiState.update { it.copy(torchOn = enabled) }
        torchHelper.startTorchPattern(enabled, _uiState.value.torchPattern, _uiState.value.torchBrightness)
    }

    fun setTorchBrightness(percent: Int) {
        val clamped = percent.coerceIn(10, 100)
        _uiState.update { it.copy(torchBrightness = clamped) }
        if (_uiState.value.torchOn || _uiState.value.manualFlashHeld) {
            torchHelper.startTorchPattern(true, _uiState.value.torchPattern, clamped)
        }
    }

    fun setTorchPattern(pattern: TorchPattern) {
        _uiState.update { it.copy(torchPattern = pattern) }
        if (_uiState.value.torchOn) {
            torchHelper.startTorchPattern(true, pattern, _uiState.value.torchBrightness)
        }
    }

    fun setManualFlashHold(held: Boolean) {
        _uiState.update { it.copy(manualFlashHeld = held) }
        if (held) {
            torchHelper.startTorchPattern(true, TorchPattern.STEADY, _uiState.value.torchBrightness)
        } else if (!_uiState.value.torchOn) {
            torchHelper.stopPatternAndTorch()
        } else {
            torchHelper.startTorchPattern(true, _uiState.value.torchPattern, _uiState.value.torchBrightness)
        }
    }

    // Channel Connect / Disconnect
    fun connectChannel(
        overrideMode: TransportMode? = null,
        overrideChannel: String? = null,
        overridePasscode: String? = null
    ) {
        val mode = overrideMode ?: _uiState.value.mode
        val channel = (overrideChannel ?: _uiState.value.channelCode).trim().uppercase()
        val pass = overridePasscode ?: _uiState.value.passcode

        if (channel.length < 2) {
            _uiState.update { it.copy(errorCode = "INVALID_CHANNEL") }
            return
        }
        if (pass.length < 4) {
            _uiState.update { it.copy(errorCode = "INVALID_PASSCODE") }
            return
        }

        disconnect(saveHistory = false)
        _uiState.update {
            it.copy(
                mode = mode,
                channelCode = channel,
                passcode = pass,
                status = ConnectionStatus.CONNECTING,
                errorCode = null,
                peers = emptyList(),
                messages = emptyList(),
                remoteVideoFrames = emptyMap(),
                callDurationSeconds = 0L
            )
        }

        viewModelScope.launch {
            prefs.setSavedSession(SavedSession(mode = mode, channelCode = channel, passcode = pass))

            val serverUrl = _uiState.value.customServerUrl
            if (mode == TransportMode.INTERNET && serverUrl.isNotBlank()) {
                val joinRes = serverClient.joinChannel(serverUrl, channel, pass, mode)
                if (joinRes is ApiResult.Error) {
                    _uiState.update { it.copy(status = ConnectionStatus.DISCONNECTED, errorCode = joinRes.code) }
                    return@launch
                }
            }

            val derivedKey = withContext(Dispatchers.Default) {
                WaveLinkCrypto.deriveAesKey(channel, pass)
            }
            aesKey = derivedKey
            sessionStartMillis = System.currentTimeMillis()
            sessionHadVideo = false
            seenParticipants.clear()
            peerLastSeenMap.clear()

            KeepAliveService.start(appContext, channel)

            if (mode == TransportMode.INTERNET) {
                val topic = WaveLinkCrypto.deriveMqttTopic(channel, pass)
                mqttUnsubRoom = mqttClient.subscribe(topic) { _, payload ->
                    handleRoomMqttBytes(payload)
                }
                ntfyUnsubRoom = ntfyRelay.subscribe(topic) { _, payload ->
                    handleRoomMqttBytes(payload)
                }
                if (serverUrl.isNotBlank()) {
                    serverClient.connectRoomWebSocket(
                        baseUrl = serverUrl,
                        onOpen = {
                            sendServerWsJoin(channel)
                        },
                        onJsonMessage = { obj ->
                            handleServerWsMessage(obj)
                        },
                        onClosed = { }
                    )
                }
            }

            _uiState.update { it.copy(status = ConnectionStatus.CONNECTED) }
            startChannelLoops()

            if (_uiState.value.audioSettings.openMic) {
                setOpenMic(true)
            }
        }
    }

    fun disconnect(saveHistory: Boolean = true) {
        val current = _uiState.value
        val wasConnected = current.status == ConnectionStatus.CONNECTED
        val duration = current.callDurationSeconds

        stopTalking()
        if (current.videoCallActive) {
            _uiState.update { it.copy(videoCallActive = false) }
        }
        uploadJob?.cancel()
        heartbeatJob?.cancel()
        durationTimerJob?.cancel()
        mqttUnsubRoom?.invoke()
        mqttUnsubRoom = null
        ntfyUnsubRoom?.invoke()
        ntfyUnsubRoom = null
        serverClient.closeRoomWebSocket()
        aesKey = null
        peerLastSeenMap.clear()
        incomingChunks.clear()
        seenWireKeys.clear()

        if (wasConnected && saveHistory && duration >= 1) {
            val participants = if (seenParticipants.isNotEmpty()) seenParticipants.toList() else listOf(current.channelCode)
            val entry = CallHistoryEntry(
                id = UUID.randomUUID().toString(),
                channelCode = current.channelCode,
                mode = current.mode,
                participants = participants,
                isGroup = participants.size > 1,
                durationSeconds = duration,
                hadVideo = sessionHadVideo,
                timestamp = System.currentTimeMillis(),
                trustedContactId = current.trustedContacts.firstOrNull { it.channelCode == current.channelCode }?.id
            )
            val nextHistory = (listOf(entry) + current.callHistory).take(60)
            viewModelScope.launch { prefs.setCallHistory(nextHistory) }
        }

        _uiState.update {
            it.copy(
                status = ConnectionStatus.DISCONNECTED,
                peers = emptyList(),
                activeSpeakerName = null,
                isTalking = false,
                openMic = false,
                videoCallActive = false,
                remoteVideoFrames = emptyMap(),
                rttMs = null,
                callDurationSeconds = 0L,
                uploadProgress = null,
                incomingPreviews = emptyList(),
                remoteTypingName = null
            )
        }
    }

    fun clearHistory() {
        viewModelScope.launch { prefs.setCallHistory(emptyList()) }
    }

    // Offline Hotspot QR pairing
    fun generateHostPairingCode() {
        val st = _uiState.value
        val ch = st.channelCode.ifBlank { "HOTSPOT-01" }
        val pass = st.passcode.ifBlank { WaveLinkCrypto.randomPasscode() }
        val localIp = KeepAliveService.getLocalIpv4Addresses().firstOrNull().orEmpty()
        val payload = HotspotPairingPayload(
            hostRadarId = st.radarId,
            hostName = st.deviceName,
            channelCode = ch,
            passcode = pass,
            lanIp = localIp,
            lanPort = KeepAliveService.LAN_TCP_PORT
        )
        val encoded = WaveLinkCrypto.encodeCompactPairing(payload)
        _uiState.update {
            it.copy(
                mode = TransportMode.HOTSPOT,
                channelCode = ch,
                passcode = pass,
                offlinePairingCode = encoded
            )
        }
    }

    fun applyPairingCodeAndConnect(rawCode: String): Boolean {
        val payload = WaveLinkCrypto.decodeCompactPairing(rawCode) ?: return false
        saveTrustedContact(
            radarId = payload.hostRadarId,
            deviceName = payload.hostName,
            avatar = null,
            channelCode = payload.channelCode,
            passcode = payload.passcode,
            mode = TransportMode.HOTSPOT
        )
        connectChannel(TransportMode.HOTSPOT, payload.channelCode, payload.passcode)
        return true
    }

    // Radar & Direct Call Request / Ringing
    private fun startRadarDiscovery() {
        mqttUnsubRadar = mqttClient.subscribe("wavelink/v2/radar-global") { _, payload ->
            runCatching {
                val obj = JSONObject(String(payload, Charsets.UTF_8))
                handleRadarJson(obj, transportHint = "internet", senderIp = null)
            }
        }
        ntfyUnsubRadar = ntfyRelay.subscribe("wavelink/v2/radar-global") { _, payload ->
            runCatching {
                val obj = JSONObject(String(payload, Charsets.UTF_8))
                handleRadarJson(obj, transportHint = "internet", senderIp = null)
            }
        }
        radarBeaconJob?.cancel()
        radarBeaconJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                broadcastRadarBeacon(includeNtfy = true)
                val cutoff = System.currentTimeMillis() - 25_000L
                radarPeersMap.entries.removeIf { it.value.lastSeen < cutoff }
                _uiState.update { it.copy(radarPeers = radarPeersMap.values.sortedByDescending { p -> p.lastSeen }) }
                delay(2800)
            }
        }
    }

    private fun buildRadarBeaconJson(): String? {
        val st = _uiState.value
        if (st.radarId.isBlank()) return null
        return JSONObject().apply {
            put("t", "radar_beacon")
            put("radarId", st.radarId)
            put("deviceName", st.deviceName)
            put("port", KeepAliveService.LAN_TCP_PORT)
            put("ts", System.currentTimeMillis())
        }.toString()
    }

    private fun broadcastRadarBeacon(includeNtfy: Boolean) {
        val beacon = buildRadarBeaconJson() ?: return
        KeepAliveService.sendUdpBroadcast(beacon)
        mqttClient.publish("wavelink/v2/radar-global", beacon, queueIfDisconnected = false)
        if (includeNtfy) {
            ntfyRelay.publish("wavelink/v2/radar-global", beacon, minIntervalMs = 5_500L)
        }
    }

    private fun emitImmediateRadarAndPresence(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastImmediateBeaconAt < 1_000L) return
        lastImmediateBeaconAt = now
        viewModelScope.launch(Dispatchers.IO) {
            broadcastRadarBeacon(includeNtfy = force)
            val st = _uiState.value
            if (st.status == ConnectionStatus.CONNECTED && st.mode == TransportMode.INTERNET) {
                broadcastEncryptedPacket(
                    "presence",
                    JSONObject().apply {
                        put("talking", st.isTalking)
                        put("hasVideo", st.videoCallActive)
                        put("avatar", st.avatarBase64 ?: "")
                        put("pingTs", System.currentTimeMillis())
                    }
                )
            }
        }
    }

    fun pairAndConnectRadarPeer(peer: RadarPeer, enteredPasscode: String? = null) {
        val st = _uiState.value
        val existing = st.trustedContacts.firstOrNull { it.radarId == peer.radarId }
        val channelCode = existing?.channelCode ?: run {
            val pairIds = listOf(st.radarId, peer.radarId).sorted()
            "PAIR-${WaveLinkCrypto.sha256Hex("${pairIds[0]}:${pairIds[1]}").take(6).uppercase()}"
        }
        val passcode = enteredPasscode?.takeIf { it.length >= 4 }
            ?: existing?.passcode
            ?: WaveLinkCrypto.randomPasscode()
        val mode = when {
            st.mode == TransportMode.HOTSPOT && peer.supportsLan -> TransportMode.HOTSPOT
            st.mode == TransportMode.INTERNET && peer.supportsInternet -> TransportMode.INTERNET
            peer.supportsInternet -> TransportMode.INTERNET
            peer.supportsLan -> TransportMode.HOTSPOT
            peer.transportHint == "lan" -> TransportMode.HOTSPOT
            else -> st.mode
        }

        saveTrustedContact(peer.radarId, peer.deviceName, peer.avatarBase64, channelCode, passcode, mode)
        sendCallRingInvite(peer, channelCode, passcode, mode)
        connectChannel(mode, channelCode, passcode)
    }

    fun sendCallRingInvite(peer: RadarPeer, channelCode: String, passcode: String, mode: TransportMode) {
        val st = _uiState.value
        val inviteId = UUID.randomUUID().toString()
        val inviteJson = JSONObject().apply {
            put("t", "call_invite")
            put("inviteId", inviteId)
            put("toRadarId", peer.radarId)
            put("fromRadarId", st.radarId)
            put("fromName", st.deviceName)
            put("channelCode", channelCode)
            put("passcode", passcode)
            put("mode", if (mode == TransportMode.HOTSPOT) "hotspot" else "internet")
            put("ts", System.currentTimeMillis())
        }.toString()
        viewModelScope.launch(Dispatchers.IO) {
            repeat(2) { attempt ->
                if (!peer.ipAddress.isNullOrBlank()) {
                    KeepAliveService.sendUdpDirect(peer.ipAddress, inviteJson)
                } else {
                    KeepAliveService.sendUdpBroadcast(inviteJson)
                }
                mqttClient.publish("wavelink/v2/radar-global", inviteJson, queueIfDisconnected = true)
                ntfyRelay.publish("wavelink/v2/radar-global", inviteJson)
                if (attempt == 0) delay(1_200L)
            }
        }
        _uiState.update { it.copy(ringSentToRadarId = peer.radarId) }
        viewModelScope.launch {
            delay(3500)
            _uiState.update { if (it.ringSentToRadarId == peer.radarId) it.copy(ringSentToRadarId = null) else it }
        }
    }

    fun reconnectTrustedContact(contact: TrustedContact) {
        val targetPeer = _uiState.value.radarPeers.firstOrNull { it.radarId == contact.radarId }
        if (targetPeer != null) {
            sendCallRingInvite(targetPeer, contact.channelCode, contact.passcode, contact.mode)
        }
        connectChannel(contact.mode, contact.channelCode, contact.passcode)
    }

    fun removeTrustedContact(id: String) {
        val next = _uiState.value.trustedContacts.filterNot { it.id == id }
        viewModelScope.launch { prefs.setTrustedContacts(next) }
    }

    fun acceptIncomingInvite() {
        val inv = _uiState.value.incomingCallInvite ?: return
        saveTrustedContact(inv.fromRadarId, inv.fromName, inv.fromAvatar, inv.channelCode, inv.passcode, inv.mode)
        _uiState.update { it.copy(incomingCallInvite = null) }
        connectChannel(inv.mode, inv.channelCode, inv.passcode)
    }

    fun declineIncomingInvite() {
        _uiState.update { it.copy(incomingCallInvite = null) }
    }

    private fun saveTrustedContact(
        radarId: String,
        deviceName: String,
        avatar: String?,
        channelCode: String,
        passcode: String,
        mode: TransportMode
    ) {
        val current = _uiState.value.trustedContacts.filterNot { it.radarId == radarId }
        val updated = listOf(
            TrustedContact(
                id = radarId,
                radarId = radarId,
                deviceName = deviceName,
                avatarBase64 = avatar,
                channelCode = channelCode,
                passcode = passcode,
                mode = mode,
                lastConnectedAt = System.currentTimeMillis()
            )
        ) + current
        viewModelScope.launch { prefs.setTrustedContacts(updated.take(24)) }
    }

    // PTT & Open Mic & Live Video Call
    fun startTalking() {
        val st = _uiState.value
        if (st.status != ConnectionStatus.CONNECTED || st.isTalking) return
        audioEngine.vibrateShort(35L)
        audioEngine.playPttStartCue()
        _uiState.update { it.copy(isTalking = true) }
        broadcastEncryptedPacket("ptt", JSONObject().apply { put("talking", true) })
        audioEngine.startCapture(st.audioSettings) { pcm, sampleRate ->
            val b64 = Base64.encodeToString(pcm, Base64.NO_WRAP)
            broadcastEncryptedPacket(
                "audio",
                JSONObject().apply {
                    put("sr", sampleRate)
                    put("pcm", b64)
                }
            )
        }
    }

    fun stopTalking() {
        val st = _uiState.value
        if (!st.isTalking) return
        audioEngine.stopCapture()
        _uiState.update { it.copy(isTalking = false) }
        if (st.status == ConnectionStatus.CONNECTED) {
            if (st.audioSettings.rogerBeep) audioEngine.playRogerBeep()
            broadcastEncryptedPacket("ptt", JSONObject().apply { put("talking", false) })
        }
    }

    fun setOpenMic(enabled: Boolean) {
        _uiState.update { it.copy(openMic = enabled) }
        updateAudioSettings { it.copy(openMic = enabled) }
        if (_uiState.value.status == ConnectionStatus.CONNECTED) {
            if (enabled) startTalking() else stopTalking()
        }
    }

    fun toggleVideoCall(enabled: Boolean) {
        if (_uiState.value.status != ConnectionStatus.CONNECTED && enabled) return
        if (enabled) sessionHadVideo = true
        _uiState.update { it.copy(videoCallActive = enabled) }
        broadcastEncryptedPacket("video_state", JSONObject().apply { put("active", enabled) })
    }

    fun sendLiveVideoFrame(jpegBytes: ByteArray) {
        if (!_uiState.value.videoCallActive || _uiState.value.status != ConnectionStatus.CONNECTED) return
        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        broadcastEncryptedPacket("video_frame", JSONObject().apply { put("jpg", b64) })
    }

    // Messaging, Quick Status, SOS, Chunked Media
    fun sendTextMessage(text: String) {
        val clean = text.trim()
        val st = _uiState.value
        if (clean.isEmpty() || st.status != ConnectionStatus.CONNECTED) return
        val targetName = st.peers.firstOrNull { it.peerId == st.targetPeerId }?.deviceName
        val msg = ChannelMessage(
            id = UUID.randomUUID().toString(),
            senderId = st.radarId,
            senderName = st.deviceName,
            senderAvatar = st.avatarBase64,
            kind = MessageKind.TEXT,
            text = clean,
            targetPeerId = st.targetPeerId,
            targetPeerName = targetName,
            isOwn = true
        )
        appendMessage(msg)
        broadcastEncryptedPacket(
            "chat",
            JSONObject().apply {
                put("msgId", msg.id)
                put("text", clean)
                put("targetPeerId", st.targetPeerId ?: "")
                put("targetPeerName", targetName ?: "")
            }
        )
    }

    fun notifyTypingPreview(text: String) {
        if (_uiState.value.status != ConnectionStatus.CONNECTED) return
        broadcastEncryptedPacket("typing", JSONObject().apply { put("preview", text.take(40)) })
    }

    fun sendQuickStatus(label: String) {
        val st = _uiState.value
        if (st.status != ConnectionStatus.CONNECTED) return
        val msg = ChannelMessage(
            id = UUID.randomUUID().toString(),
            senderId = st.radarId,
            senderName = st.deviceName,
            senderAvatar = st.avatarBase64,
            kind = MessageKind.STATUS,
            text = label,
            isOwn = true
        )
        appendMessage(msg)
        broadcastEncryptedPacket(
            "status",
            JSONObject().apply {
                put("msgId", msg.id)
                put("text", label)
            }
        )
    }

    fun sendSosAlert() {
        val st = _uiState.value
        if (st.status != ConnectionStatus.CONNECTED) return
        audioEngine.vibrateShort(200L)
        audioEngine.playSosAlertSound()
        val msg = ChannelMessage(
            id = UUID.randomUUID().toString(),
            senderId = st.radarId,
            senderName = st.deviceName,
            senderAvatar = st.avatarBase64,
            kind = MessageKind.SOS,
            text = "SOS EMERGENCY",
            isOwn = true
        )
        appendMessage(msg)
        broadcastEncryptedPacket("sos", JSONObject().apply { put("msgId", msg.id) })
    }

    fun sendMediaBytes(
        bytes: ByteArray,
        kind: MessageKind,
        mimeType: String,
        fileName: String?,
        caption: String? = null
    ) {
        val st = _uiState.value
        if (st.status != ConnectionStatus.CONNECTED) return
        val targetName = st.peers.firstOrNull { it.peerId == st.targetPeerId }?.deviceName
        val localMsg = ChannelMessage(
            id = UUID.randomUUID().toString(),
            senderId = st.radarId,
            senderName = st.deviceName,
            senderAvatar = st.avatarBase64,
            kind = kind,
            mediaBytes = bytes,
            mediaMimeType = mimeType,
            fileName = fileName,
            caption = caption?.takeIf { it.isNotBlank() },
            targetPeerId = st.targetPeerId,
            targetPeerName = targetName,
            isOwn = true
        )
        appendMessage(localMsg)

        uploadJob?.cancel()
        uploadJob = viewModelScope.launch(Dispatchers.IO) {
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val chunkSize = 24 * 1024
            val totalChunks = ((b64.length + chunkSize - 1) / chunkSize).coerceAtLeast(1)
            val transferId = localMsg.id
            val kindCode = when (kind) {
                MessageKind.IMAGE -> "image"
                MessageKind.VIDEO -> "video"
                MessageKind.AUDIO_FILE -> "audio_file"
                else -> "image"
            }

            for (i in 0 until totalChunks) {
                if (!isActive) break
                val start = i * chunkSize
                val end = minOf(b64.length, start + chunkSize)
                val slice = b64.substring(start, end)
                val body = JSONObject().apply {
                    put("transferId", transferId)
                    put("kind", kindCode)
                    put("mime", mimeType)
                    put("fileName", fileName ?: "")
                    put("caption", caption ?: "")
                    put("targetPeerId", st.targetPeerId ?: "")
                    put("targetPeerName", targetName ?: "")
                    put("index", i)
                    put("total", totalChunks)
                    put("data", slice)
                }
                broadcastEncryptedPacket("media_chunk", body, preferTcp = true)
                val pct = (((i + 1).toFloat() / totalChunks.toFloat()) * 100f).toInt().coerceIn(1, 100)
                _uiState.update { it.copy(uploadProgress = pct) }
                if (totalChunks > 1) delay(35)
            }
            _uiState.update { it.copy(uploadProgress = null) }
        }
    }

    fun cancelUpload() {
        uploadJob?.cancel()
        uploadJob = null
        _uiState.update { it.copy(uploadProgress = null) }
    }

    fun saveMessageMediaToDownloads(msg: ChannelMessage, toastLabel: String) {
        val bytes = msg.mediaBytes ?: return
        val mime = msg.mediaMimeType ?: "application/octet-stream"
        val ext = when {
            mime.contains("png") -> "png"
            mime.contains("mp4") -> "mp4"
            mime.contains("mp3") || mime.contains("mpeg") -> "mp3"
            mime.contains("wav") -> "wav"
            mime.contains("video") -> "mp4"
            mime.contains("audio") -> "mp3"
            else -> "jpg"
        }
        val name = msg.fileName?.takeIf { it.isNotBlank() } ?: "wavelink_${msg.timestamp}.$ext"
        viewModelScope.launch(Dispatchers.IO) {
            val ok = TorchAndCameraHelper.saveBytesToDownloads(appContext, bytes, name, mime)
            if (ok) showToast("$toastLabel · $name")
        }
    }

    // Internals: channel loops + packet handling
    private fun startChannelLoops() {
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive && _uiState.value.status == ConnectionStatus.CONNECTED) {
                val st = _uiState.value
                broadcastEncryptedPacket(
                    "presence",
                    JSONObject().apply {
                        put("talking", st.isTalking)
                        put("hasVideo", st.videoCallActive)
                        put("avatar", st.avatarBase64 ?: "")
                        put("pingTs", System.currentTimeMillis())
                    }
                )
                val cutoff = System.currentTimeMillis() - 14_000L
                peerLastSeenMap.entries.removeIf { it.value.lastSeen < cutoff }
                _uiState.update { cur ->
                    val list = peerLastSeenMap.values.sortedBy { it.deviceName }
                    val speaker = list.firstOrNull { it.isTalking }?.deviceName
                    cur.copy(peers = list, activeSpeakerName = speaker)
                }
                delay(3000)
            }
        }

        durationTimerJob?.cancel()
        durationTimerJob = viewModelScope.launch {
            while (isActive && _uiState.value.status == ConnectionStatus.CONNECTED) {
                delay(1000)
                val elapsed = ((System.currentTimeMillis() - sessionStartMillis) / 1000L).coerceAtLeast(0L)
                _uiState.update { it.copy(callDurationSeconds = elapsed) }
            }
        }
    }

    private fun broadcastEncryptedPacket(type: String, body: JSONObject, preferTcp: Boolean = false) {
        val key = aesKey ?: return
        val st = _uiState.value
        val inner = JSONObject().apply {
            put("type", type)
            put("senderId", st.radarId)
            put("senderName", st.deviceName)
            put("ts", System.currentTimeMillis())
            put("body", body)
        }.toString()
        val enc = WaveLinkCrypto.encryptString(key, inner)
        val wire = JSONObject().apply {
            put("t", "enc")
            put("ch", WaveLinkCrypto.sha256Hex(st.channelCode).take(12))
            put("from", st.radarId)
            put("iv", enc.iv)
            put("ct", enc.ciphertext)
        }.toString()

        if (st.mode == TransportMode.INTERNET) {
            val topic = WaveLinkCrypto.deriveMqttTopic(st.channelCode, st.passcode)
            val isRealtimeStream = type == "audio" || type == "video_frame" || type == "media_chunk"
            mqttClient.publish(topic, wire, queueIfDisconnected = !isRealtimeStream)
            if (!isRealtimeStream && wire.length <= 3_900) {
                val minGap = if (type == "presence" || type == "typing") 5_500L else 0L
                ntfyRelay.publish(topic, wire, minIntervalMs = minGap)
            }
            if (st.customServerUrl.isNotBlank()) {
                serverClient.sendRoomJson(
                    buildJsonObject {
                        put("type", "relay")
                        put("payload", wire)
                    }
                )
            }
        } else {
            if (preferTcp && wire.length > 12_000) {
                val lanPeers = radarPeersMap.values.mapNotNull { it.ipAddress }.distinct()
                var sentAny = false
                for (ip in lanPeers) {
                    if (KeepAliveService.sendTcpDirect(ip, wire)) sentAny = true
                }
                if (!sentAny) KeepAliveService.sendUdpBroadcast(wire)
            } else {
                KeepAliveService.sendUdpBroadcast(wire)
            }
        }
    }

    private fun handleRoomMqttBytes(payload: ByteArray) {
        val text = String(payload, Charsets.UTF_8)
        runCatching {
            val wire = JSONObject(text)
            if (wire.optString("t") == "enc") handleEncryptedWire(wire)
        }
    }

    private fun sendServerWsJoin(channelCode: String) {
        val st = _uiState.value
        serverClient.sendRoomJson(
            buildJsonObject {
                put("type", "join")
                put("channelCode", channelCode)
                put("deviceName", st.deviceName)
                put("peerId", st.radarId)
            }
        )
    }

    private fun handleServerWsMessage(obj: JsonObject) {
        val type = obj["type"]?.jsonPrimitive?.content ?: return
        if (type == "relay") {
            val raw = obj["payload"]?.jsonPrimitive?.content ?: return
            runCatching {
                val wire = JSONObject(raw)
                if (wire.optString("t") == "enc") handleEncryptedWire(wire)
            }
        }
    }

    private fun handleLanMeshPacket(senderIp: String, wire: JSONObject) {
        when (wire.optString("t")) {
            "radar_beacon", "call_invite" -> handleRadarJson(wire, transportHint = "lan", senderIp = senderIp)
            "enc" -> if (_uiState.value.mode == TransportMode.HOTSPOT) handleEncryptedWire(wire)
        }
    }

    private fun handleRadarJson(json: JSONObject, transportHint: String, senderIp: String?) {
        val myRadarId = _uiState.value.radarId
        when (json.optString("t")) {
            "radar_beacon" -> {
                val peerId = json.optString("radarId")
                if (peerId.isBlank() || peerId == myRadarId) return
                val now = System.currentTimeMillis()
                val existing = radarPeersMap[peerId]
                val isLan = transportHint == "lan"
                val isInternet = transportHint == "internet"
                val peer = RadarPeer(
                    radarId = peerId,
                    deviceName = json.optString("deviceName", existing?.deviceName ?: "WaveLink Unit"),
                    avatarBase64 = json.optString("avatar").takeIf { it.isNotBlank() } ?: existing?.avatarBase64,
                    transportHint = if (isInternet) "internet" else (existing?.transportHint ?: transportHint),
                    ipAddress = senderIp ?: existing?.ipAddress,
                    port = json.optInt("port", existing?.port ?: KeepAliveService.LAN_TCP_PORT),
                    supportsLan = isLan || (existing?.supportsLan ?: false),
                    supportsInternet = isInternet || (existing?.supportsInternet ?: false),
                    lastSeen = now
                )
                radarPeersMap[peerId] = peer
                _uiState.update { it.copy(radarPeers = radarPeersMap.values.sortedByDescending { p -> p.lastSeen }) }
                if (existing == null && (now - lastImmediateBeaconAt) > 1_500L) {
                    lastImmediateBeaconAt = now
                    viewModelScope.launch(Dispatchers.IO) {
                        broadcastRadarBeacon(includeNtfy = false)
                    }
                }
            }
            "call_invite" -> {
                val targetId = json.optString("toRadarId")
                if (targetId != myRadarId) return
                val fromId = json.optString("fromRadarId")
                val fromName = json.optString("fromName", "Field Operator")
                val channel = json.optString("channelCode")
                val pass = json.optString("passcode")
                val modeStr = json.optString("mode", "internet")
                if (channel.isBlank() || pass.isBlank()) return
                val inviteId = json.optString("inviteId").ifBlank { "$fromId:$channel:$pass" }
                val now = System.currentTimeMillis()
                val prevSeen = seenInviteKeys.putIfAbsent(inviteId, now)
                if (prevSeen != null && (now - prevSeen) < 15_000L) return
                if (seenInviteKeys.size > 100) {
                    seenInviteKeys.entries.removeIf { now - it.value > 60_000L }
                }

                val invite = IncomingCallInvite(
                    fromRadarId = fromId,
                    fromName = fromName,
                    channelCode = channel,
                    passcode = pass,
                    mode = if (modeStr == "hotspot") TransportMode.HOTSPOT else TransportMode.INTERNET,
                    fromAvatar = json.optString("fromAvatar").takeIf { it.isNotBlank() }
                )
                audioEngine.playCallInviteRingtone()
                audioEngine.vibrateShort(150L)
                KeepAliveService.notifyIncomingCall(appContext, fromName)
                _uiState.update { it.copy(incomingCallInvite = invite) }
            }
        }
    }

    private fun handleEncryptedWire(wire: JSONObject) {
        val st = _uiState.value
        val key = aesKey ?: return
        val from = wire.optString("from")
        if (from == st.radarId) return
        val expectedTag = WaveLinkCrypto.sha256Hex(st.channelCode).take(12)
        if (wire.optString("ch") != expectedTag) return

        val iv = wire.optString("iv")
        val ct = wire.optString("ct")
        val wireKey = "$from:$iv:${ct.take(16)}"
        val now = System.currentTimeMillis()
        val prevWire = seenWireKeys.putIfAbsent(wireKey, now)
        if (prevWire != null && (now - prevWire) < 25_000L) return
        if (seenWireKeys.size > 600) {
            seenWireKeys.entries.removeIf { now - it.value > 30_000L }
        }

        val plaintext = runCatching { WaveLinkCrypto.decryptString(key, iv, ct) }.getOrNull() ?: return
        val inner = runCatching { JSONObject(plaintext) }.getOrNull() ?: return

        val senderId = inner.optString("senderId", from)
        val senderName = inner.optString("senderName", "Peer")
        val type = inner.optString("type")
        val body = inner.optJSONObject("body") ?: JSONObject()
        val sentTs = inner.optLong("ts", System.currentTimeMillis())

        seenParticipants.add(senderName)
        val rtt = (System.currentTimeMillis() - sentTs).toInt().coerceIn(5, 999)
        _uiState.update { it.copy(rttMs = rtt) }

        val existingPeer = peerLastSeenMap[senderId]
        peerLastSeenMap[senderId] = PeerInfo(
            peerId = senderId,
            deviceName = senderName,
            avatarBase64 = body.optString("avatar").takeIf { it.isNotBlank() } ?: existingPeer?.avatarBase64,
            isTalking = if (type == "ptt") body.optBoolean("talking", false) else existingPeer?.isTalking ?: false,
            hasVideo = if (type == "video_state") body.optBoolean("active", false) else existingPeer?.hasVideo ?: false,
            lastSeen = System.currentTimeMillis()
        )
        if (existingPeer == null || type == "presence" || type == "video_state") {
            _uiState.update { cur ->
                val peers = peerLastSeenMap.values.sortedBy { it.deviceName }
                cur.copy(peers = peers, activeSpeakerName = peers.firstOrNull { it.isTalking }?.deviceName)
            }
        }
        if (existingPeer == null && (now - lastPresenceReplyAt) > 1_200L) {
            lastPresenceReplyAt = now
            viewModelScope.launch(Dispatchers.IO) {
                val cur = _uiState.value
                if (cur.status == ConnectionStatus.CONNECTED) {
                    broadcastEncryptedPacket(
                        "presence",
                        JSONObject().apply {
                            put("talking", cur.isTalking)
                            put("hasVideo", cur.videoCallActive)
                            put("avatar", cur.avatarBase64 ?: "")
                            put("pingTs", System.currentTimeMillis())
                        }
                    )
                }
            }
        }

        when (type) {
            "audio" -> {
                val sr = body.optInt("sr", 24000)
                val b64 = body.optString("pcm")
                if (b64.isNotEmpty()) {
                    val pcm = Base64.decode(b64, Base64.DEFAULT)
                    audioEngine.playRemotePcm(pcm, sr, _uiState.value.audioSettings.speakerGain)
                }
            }
            "ptt" -> {
                val talking = body.optBoolean("talking", false)
                if (!talking) {
                    if (_uiState.value.audioSettings.rogerBeep) audioEngine.playRogerBeep()
                    audioEngine.resetSpectrumAfterIdle()
                }
                _uiState.update { cur ->
                    val peers = peerLastSeenMap.values.sortedBy { it.deviceName }
                    cur.copy(peers = peers, activeSpeakerName = peers.firstOrNull { it.isTalking }?.deviceName)
                }
            }
            "video_frame" -> {
                val b64 = body.optString("jpg")
                if (b64.isNotEmpty()) {
                    sessionHadVideo = true
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    _uiState.update { cur ->
                        cur.copy(remoteVideoFrames = cur.remoteVideoFrames + (senderId to bytes))
                    }
                }
            }
            "video_state" -> {
                val active = body.optBoolean("active", false)
                if (!active) {
                    _uiState.update { cur -> cur.copy(remoteVideoFrames = cur.remoteVideoFrames - senderId) }
                }
            }
            "chat" -> {
                val targetId = body.optString("targetPeerId").takeIf { it.isNotBlank() }
                if (targetId != null && targetId != st.radarId) return
                val msg = ChannelMessage(
                    id = body.optString("msgId", UUID.randomUUID().toString()),
                    senderId = senderId,
                    senderName = senderName,
                    senderAvatar = peerLastSeenMap[senderId]?.avatarBase64,
                    kind = MessageKind.TEXT,
                    text = body.optString("text"),
                    targetPeerId = targetId,
                    targetPeerName = body.optString("targetPeerName").takeIf { it.isNotBlank() },
                    isOwn = false
                )
                appendMessage(msg)
                _uiState.update { it.copy(remoteTypingName = null) }
            }
            "typing" -> {
                val preview = body.optString("preview")
                _uiState.update {
                    it.copy(remoteTypingName = if (preview.isNotBlank()) "$senderName: $preview" else null)
                }
            }
            "status" -> {
                val msg = ChannelMessage(
                    id = body.optString("msgId", UUID.randomUUID().toString()),
                    senderId = senderId,
                    senderName = senderName,
                    senderAvatar = peerLastSeenMap[senderId]?.avatarBase64,
                    kind = MessageKind.STATUS,
                    text = body.optString("text"),
                    isOwn = false
                )
                appendMessage(msg)
            }
            "sos" -> {
                audioEngine.playSosAlertSound()
                audioEngine.vibrateShort(250L)
                _uiState.update { it.copy(sosAlertFrom = senderName) }
                val msg = ChannelMessage(
                    id = body.optString("msgId", UUID.randomUUID().toString()),
                    senderId = senderId,
                    senderName = senderName,
                    senderAvatar = peerLastSeenMap[senderId]?.avatarBase64,
                    kind = MessageKind.SOS,
                    text = "SOS EMERGENCY",
                    isOwn = false
                )
                appendMessage(msg)
            }
            "media_chunk" -> {
                val targetId = body.optString("targetPeerId").takeIf { it.isNotBlank() }
                if (targetId != null && targetId != st.radarId) return
                val transferId = body.optString("transferId")
                val total = body.optInt("total", 1).coerceAtLeast(1)
                val index = body.optInt("index", 0)
                val slice = body.optString("data")
                val kindStr = body.optString("kind", "image")
                val mime = body.optString("mime", "image/jpeg")
                val fileName = body.optString("fileName").takeIf { it.isNotBlank() }
                val caption = body.optString("caption").takeIf { it.isNotBlank() }
                val targetName = body.optString("targetPeerName").takeIf { it.isNotBlank() }

                val acc = incomingChunks.getOrPut(transferId) {
                    ChunkAccumulator(senderId, senderName, kindStr, mime, fileName, caption, targetId, targetName, total)
                }
                acc.parts[index] = slice
                val pct = ((acc.parts.size.toFloat() / acc.totalChunks.toFloat()) * 100f).toInt().coerceIn(1, 100)

                if (acc.parts.size >= acc.totalChunks) {
                    incomingChunks.remove(transferId)
                    val joinedB64 = buildString {
                        for (i in 0 until acc.totalChunks) append(acc.parts[i].orEmpty())
                    }
                    val bytes = runCatching { Base64.decode(joinedB64, Base64.DEFAULT) }.getOrNull()
                    if (bytes != null) {
                        val msgKind = when (acc.kind) {
                            "video" -> MessageKind.VIDEO
                            "audio_file" -> MessageKind.AUDIO_FILE
                            else -> MessageKind.IMAGE
                        }
                        appendMessage(
                            ChannelMessage(
                                id = transferId,
                                senderId = senderId,
                                senderName = senderName,
                                senderAvatar = peerLastSeenMap[senderId]?.avatarBase64,
                                kind = msgKind,
                                mediaBytes = bytes,
                                mediaMimeType = acc.mimeType,
                                fileName = acc.fileName,
                                caption = acc.caption,
                                targetPeerId = acc.targetPeerId,
                                targetPeerName = acc.targetPeerName,
                                isOwn = false
                            )
                        )
                    }
                    _uiState.update { cur ->
                        cur.copy(incomingPreviews = cur.incomingPreviews.filterNot { it.transferId == transferId })
                    }
                } else {
                    val preview = IncomingTransferPreview(transferId, senderId, senderName, kindStr, pct, null, fileName)
                    _uiState.update { cur ->
                        val others = cur.incomingPreviews.filterNot { it.transferId == transferId }
                        cur.copy(incomingPreviews = (others + preview).takeLast(4))
                    }
                }
            }
        }
    }

    private fun appendMessage(msg: ChannelMessage) {
        _uiState.update { cur ->
            if (cur.messages.any { it.id == msg.id }) cur
            else cur.copy(messages = (cur.messages + msg).takeLast(120))
        }
    }
}
