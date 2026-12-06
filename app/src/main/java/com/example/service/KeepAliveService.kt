package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.WaveLinkApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets

data class LanMeshMessage(
    val senderIp: String,
    val json: JSONObject
)

class KeepAliveService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    private var udpSocket: DatagramSocket? = null
    private var tcpServer: ServerSocket? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        acquireLocks()
        startLanListeners()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                serviceScope.launch { _disconnectRequests.emit(Unit) }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_NOTIFY_CALL -> {
                val fromName = intent.getStringExtra(EXTRA_CALL_FROM) ?: "Field Operator"
                showIncomingCallNotification(fromName)
            }
            else -> {
                val label = intent?.getStringExtra(EXTRA_CHANNEL_LABEL) ?: ""
                val notification = buildForegroundNotification(label)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val types = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    } else {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    }
                    runCatching {
                        startForeground(NOTIF_ID_SERVICE, notification, types)
                    }.onFailure {
                        startForeground(NOTIF_ID_SERVICE, notification)
                    }
                } else {
                    startForeground(NOTIF_ID_SERVICE, notification)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { udpSocket?.close() }
        runCatching { tcpServer?.close() }
        releaseLocks()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildForegroundNotification(channelLabel: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = Intent(this, KeepAliveService::class.java).apply {
            action = ACTION_DISCONNECT
        }
        val disconnectPi = PendingIntent.getService(
            this,
            1,
            disconnectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (channelLabel.isNotBlank()) {
            "WaveLink · $channelLabel"
        } else {
            getString(R.string.service_notification_title)
        }

        return NotificationCompat.Builder(this, WaveLinkApplication.CHANNEL_INTERCOM_SERVICE)
            .setContentTitle(title)
            .setContentText(getString(R.string.service_notification_text))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .addAction(0, getString(R.string.service_action_disconnect), disconnectPi)
            .build()
    }

    private fun showIncomingCallNotification(fromName: String) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            2,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, WaveLinkApplication.CHANNEL_INCOMING_CALL)
            .setContentTitle("WaveLink")
            .setContentText(fromName)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID_RING, notif)
    }

    private fun acquireLocks() {
        runCatching {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WaveLink::KeepAliveWakeLock").apply {
                setReferenceCounted(false)
                acquire(6 * 60 * 60 * 1000L)
            }
        }
        runCatching {
            val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            val lockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(lockMode, "WaveLink::WifiLock").apply {
                setReferenceCounted(false)
                acquire()
            }
            multicastLock = wm.createMulticastLock("WaveLink::MulticastLock").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
        runCatching { if (multicastLock?.isHeld == true) multicastLock?.release() }
    }

    private fun startLanListeners() {
        // UDP discovery & audio/signal listener on port 45678
        serviceScope.launch {
            runCatching {
                val sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(LAN_UDP_PORT))
                }
                udpSocket = sock
                val buf = ByteArray(65_507)
                while (isActive && !sock.isClosed) {
                    val packet = DatagramPacket(buf, buf.size)
                    sock.receive(packet)
                    val senderIp = packet.address?.hostAddress ?: continue
                    if (senderIp in getLocalIpv4Addresses()) continue
                    val raw = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                    val json = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                    _incomingLanMessages.emit(LanMeshMessage(senderIp = senderIp, json = json))
                }
            }
        }

        // TCP large encrypted payload / media transfer listener on port 45679
        serviceScope.launch {
            runCatching {
                val srv = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(LAN_TCP_PORT))
                }
                tcpServer = srv
                while (isActive && !srv.isClosed) {
                    val client = srv.accept()
                    serviceScope.launch {
                        client.use { s ->
                            s.soTimeout = 10_000
                            val senderIp = s.inetAddress?.hostAddress ?: return@use
                            val out = ByteArrayOutputStream()
                            val chunk = ByteArray(8192)
                            val input = s.getInputStream()
                            while (true) {
                                val n = input.read(chunk)
                                if (n <= 0) break
                                out.write(chunk, 0, n)
                                if (out.size() > 24 * 1024 * 1024) break
                            }
                            val raw = out.toString(StandardCharsets.UTF_8.name())
                            val json = runCatching { JSONObject(raw) }.getOrNull() ?: return@use
                            _incomingLanMessages.emit(LanMeshMessage(senderIp = senderIp, json = json))
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val LAN_UDP_PORT = 45678
        const val LAN_TCP_PORT = 45679
        const val ACTION_START = "com.example.action.KEEPALIVE_START"
        const val ACTION_DISCONNECT = "com.example.action.KEEPALIVE_DISCONNECT"
        const val ACTION_NOTIFY_CALL = "com.example.action.NOTIFY_CALL"
        const val EXTRA_CHANNEL_LABEL = "channel_label"
        const val EXTRA_CALL_FROM = "call_from"
        private const val NOTIF_ID_SERVICE = 4201
        private const val NOTIF_ID_RING = 4202

        private val _incomingLanMessages = MutableSharedFlow<LanMeshMessage>(extraBufferCapacity = 128)
        val incomingLanMessages: SharedFlow<LanMeshMessage> = _incomingLanMessages.asSharedFlow()

        private val _disconnectRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
        val disconnectRequests: SharedFlow<Unit> = _disconnectRequests.asSharedFlow()

        fun start(context: Context, channelLabel: String = "") {
            val intent = Intent(context, KeepAliveService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CHANNEL_LABEL, channelLabel)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, KeepAliveService::class.java))
        }

        fun notifyIncomingCall(context: Context, fromName: String) {
            val intent = Intent(context, KeepAliveService::class.java).apply {
                action = ACTION_NOTIFY_CALL
                putExtra(EXTRA_CALL_FROM, fromName)
            }
            runCatching { context.startService(intent) }
        }

        fun getLocalIpv4Addresses(): Set<String> {
            val ips = mutableSetOf<String>()
            runCatching {
                val ifaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
                while (ifaces.hasMoreElements()) {
                    val iface = ifaces.nextElement()
                    if (!iface.isUp || iface.isLoopback) continue
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            addr.hostAddress?.let { ips.add(it) }
                        }
                    }
                }
            }
            return ips
        }

        fun getBroadcastAddresses(): List<InetAddress> {
            val out = mutableListOf<InetAddress>()
            runCatching {
                val ifaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
                while (ifaces.hasMoreElements()) {
                    val iface = ifaces.nextElement()
                    if (!iface.isUp || iface.isLoopback) continue
                    iface.interfaceAddresses.forEach { ia ->
                        ia.broadcast?.let { out.add(it) }
                    }
                }
            }
            if (out.isEmpty()) {
                runCatching { out.add(InetAddress.getByName("255.255.255.255")) }
            }
            return out.distinct()
        }

        fun sendUdpBroadcast(payloadJson: String) {
            val bytes = payloadJson.toByteArray(StandardCharsets.UTF_8)
            if (bytes.size > 60_000) return
            runCatching {
                DatagramSocket().use { sock ->
                    sock.broadcast = true
                    for (bcast in getBroadcastAddresses()) {
                        runCatching {
                            sock.send(DatagramPacket(bytes, bytes.size, bcast, LAN_UDP_PORT))
                        }
                    }
                }
            }
        }

        fun sendUdpDirect(ip: String, payloadJson: String) {
            val bytes = payloadJson.toByteArray(StandardCharsets.UTF_8)
            if (bytes.size > 60_000) return
            runCatching {
                DatagramSocket().use { sock ->
                    val target = InetAddress.getByName(ip)
                    sock.send(DatagramPacket(bytes, bytes.size, target, LAN_UDP_PORT))
                }
            }
        }

        fun sendTcpDirect(ip: String, payloadJson: String): Boolean {
            return runCatching {
                val bytes = payloadJson.toByteArray(StandardCharsets.UTF_8)
                Socket().use { sock ->
                    sock.connect(InetSocketAddress(ip, LAN_TCP_PORT), 3500)
                    sock.getOutputStream().use { os ->
                        os.write(bytes)
                        os.flush()
                    }
                }
                true
            }.getOrDefault(false)
        }
    }
}
