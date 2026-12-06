package com.example.data.model

import kotlinx.serialization.Serializable

enum class TransportMode {
    INTERNET,
    HOTSPOT
}

enum class HotspotSubTab {
    DIRECT,
    LAN
}

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

enum class AppTab {
    RADIO,
    HISTORY,
    LANGUAGE
}

enum class LanguageCode(val code: String, val nativeName: String, val englishName: String, val isRtl: Boolean) {
    FA("fa", "فارسی", "Persian", true),
    EN("en", "English", "English", false),
    AR("ar", "العربية", "Arabic", true),
    TR("tr", "Türkçe", "Turkish", false),
    RU("ru", "Русский", "Russian", false),
    ES("es", "Español", "Spanish", false),
    FR("fr", "Français", "French", false),
    DE("de", "Deutsch", "German", false),
    KU("ku", "کوردی (سۆرانی)", "Kurdish (Sorani)", true),
    UR("ur", "اردو", "Urdu", true),
    PS("ps", "پښتو", "Pashto", true),
    AZ("az", "Azərbaycan", "Azerbaijani", false),
    UZ("uz", "Oʻzbekcha", "Uzbek", false),
    HY("hy", "Հայերեն", "Armenian", false),
    KA("ka", "ქართული", "Georgian", false),
    ZH("zh", "简体中文", "Chinese (Simplified)", false),
    JA("ja", "日本語", "Japanese", false),
    KO("ko", "한국어", "Korean", false),
    HI("hi", "हिन्दी", "Hindi", false),
    BN("bn", "বাংলা", "Bengali", false),
    ID("id", "Bahasa Indonesia", "Indonesian", false),
    MS("ms", "Bahasa Melayu", "Malay", false),
    PT("pt", "Português", "Portuguese", false),
    IT("it", "Italiano", "Italian", false),
    NL("nl", "Nederlands", "Dutch", false),
    PL("pl", "Polski", "Polish", false),
    UK("uk", "Українська", "Ukrainian", false),
    SV("sv", "Svenska", "Swedish", false);

    companion object {
        fun fromCode(raw: String?): LanguageCode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: FA
    }
}

@Serializable
enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
    SCHEDULE
}

@Serializable
data class ThemeConfig(
    val mode: ThemeMode = ThemeMode.LIGHT,
    val lightStart: String = "07:00",
    val darkStart: String = "19:00"
)

@Serializable
enum class AudioQuality(val sampleRate: Int) {
    STANDARD(16000),
    HIGH(24000),
    ULTRA(32000)
}

@Serializable
data class AudioSettings(
    val noiseSuppression: Boolean = true,
    val echoCancellation: Boolean = true,
    val autoGainControl: Boolean = true,
    val rogerBeep: Boolean = true,
    val speakerGain: Float = 1.6f,
    val openMic: Boolean = false,
    val audioQuality: AudioQuality = AudioQuality.HIGH
)

@Serializable
enum class LensMode {
    WIDE,
    STANDARD,
    MACRO
}

@Serializable
enum class FlashMode {
    OFF,
    AUTO,
    ON_CAPTURE,
    ALWAYS_ON
}

@Serializable
enum class TorchPattern {
    STEADY,
    SLOW_BLINK,
    CONTINUOUS_BLINK,
    DOUBLE_PAUSE,
    TRIPLE_PAUSE,
    SOS
}

@Serializable
enum class CameraResolutionPreset(val width: Int, val height: Int, val label: String) {
    AUTO(1920, 1080, "Auto"),
    HD_720(1280, 720, "720p"),
    FHD_1080(1920, 1080, "1080p"),
    UHD_4K(3840, 2160, "4K")
}

@Serializable
data class CameraSettings(
    val lensMode: LensMode = LensMode.STANDARD,
    val zoomLevel: Float = 1.0f,
    val torchEnabled: Boolean = false,
    val flashMode: FlashMode = FlashMode.OFF,
    val highResVideo: Boolean = true,
    val resolutionPreset: CameraResolutionPreset = CameraResolutionPreset.AUTO,
    val customRearDeviceId: String? = null
)

data class RearCameraSensor(
    val id: String,
    val label: String,
    val focalLength: Float,
    val minFocusDistance: Float,
    val maxWidth: Int,
    val maxHeight: Int,
    val minZoom: Float,
    val maxZoom: Float,
    val hasTorch: Boolean,
    val role: LensMode
)

@Serializable
data class PeerInfo(
    val peerId: String,
    val deviceName: String,
    val avatarBase64: String? = null,
    val isTalking: Boolean = false,
    val hasVideo: Boolean = false,
    val lastSeen: Long = System.currentTimeMillis()
)

@Serializable
data class RadarPeer(
    val radarId: String,
    val deviceName: String,
    val avatarBase64: String? = null,
    val transportHint: String = "internet", // "lan" or "internet"
    val ipAddress: String? = null,
    val port: Int? = null,
    val supportsLan: Boolean = false,
    val supportsInternet: Boolean = false,
    val lastSeen: Long = System.currentTimeMillis()
)

@Serializable
data class TrustedContact(
    val id: String,
    val radarId: String,
    val deviceName: String,
    val avatarBase64: String? = null,
    val channelCode: String,
    val passcode: String,
    val mode: TransportMode = TransportMode.INTERNET,
    val lastConnectedAt: Long = System.currentTimeMillis()
)

@Serializable
data class IncomingCallInvite(
    val fromRadarId: String,
    val fromName: String,
    val channelCode: String,
    val passcode: String,
    val mode: TransportMode = TransportMode.INTERNET,
    val fromAvatar: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class CallHistoryEntry(
    val id: String,
    val channelCode: String,
    val mode: TransportMode,
    val participants: List<String>,
    val isGroup: Boolean,
    val durationSeconds: Long,
    val hadVideo: Boolean,
    val timestamp: Long,
    val trustedContactId: String? = null
)

enum class MessageKind {
    TEXT,
    IMAGE,
    VIDEO,
    AUDIO_FILE,
    STATUS,
    SOS
}

data class ChannelMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val senderAvatar: String? = null,
    val kind: MessageKind,
    val text: String = "",
    val mediaBytes: ByteArray? = null,
    val mediaMimeType: String? = null,
    val fileName: String? = null,
    val caption: String? = null,
    val targetPeerId: String? = null,
    val targetPeerName: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isOwn: Boolean = false
)

data class IncomingTransferPreview(
    val transferId: String,
    val senderId: String,
    val senderName: String,
    val kind: String,
    val progress: Int,
    val previewText: String? = null,
    val fileName: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class SavedChannelItem(
    val channelCode: String,
    val mode: TransportMode,
    val label: String = "",
    val passcode: String = ""
)

@Serializable
data class AuthUser(
    val id: String,
    val username: String,
    val displayName: String,
    val savedChannels: List<SavedChannelItem> = emptyList()
)

@Serializable
data class HotspotPairingPayload(
    val v: Int = 1,
    val hostRadarId: String,
    val hostName: String,
    val channelCode: String,
    val passcode: String,
    val lanIp: String = "",
    val lanPort: Int = 45679,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class SavedSession(
    val mode: TransportMode = TransportMode.INTERNET,
    val channelCode: String = "",
    val passcode: String = ""
)
