package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RadarPeer
import com.example.data.model.TrustedContact
import com.example.i18n.AppStrings
import com.example.media.TorchAndCameraHelper
import com.example.ui.theme.WaveLinkColors
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RadarPanel(
    strings: AppStrings,
    radarPeers: List<RadarPeer>,
    trustedContacts: List<TrustedContact>,
    ringSentToRadarId: String?,
    offlinePairingCode: String,
    showWifiSettingsButton: Boolean,
    isOnlineMode: Boolean = false,
    internetOnline: Boolean = true,
    relayConnected: Boolean = false,
    relayBrokerCount: Int = 0,
    onRefreshRadar: () -> Unit = {},
    onOpenWifiSettings: () -> Unit,
    onPairAndConnect: (RadarPeer, String?) -> Unit,
    onReconnectTrusted: (TrustedContact) -> Unit,
    onRemoveTrusted: (String) -> Unit,
    onGenerateHostPairing: () -> Unit,
    onApplyPairingCode: (String) -> Boolean,
    onOpenQrScanner: () -> Unit
) {
    var showQrFallback by remember { mutableStateOf(false) }
    var pasteCode by remember { mutableStateOf("") }
    var pairingError by remember { mutableStateOf(false) }
    var copiedFlag by remember { mutableStateOf(false) }
    var passPromptPeerId by remember { mutableStateOf<String?>(null) }
    var oneTimePass by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    val qrBitmap: Bitmap? = remember(offlinePairingCode) {
        if (offlinePairingCode.isNotBlank()) TorchAndCameraHelper.generateQrBitmap(offlinePairingCode, 400)
        else null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOnlineMode) strings.onlineRadarTitle else strings.radarTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isOnlineMode) strings.onlineRadarDesc else strings.radarScanning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onRefreshRadar,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_radar_button")
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = strings.radarRefreshBtn,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (showWifiSettingsButton) {
                        OutlinedButton(
                            onClick = onOpenWifiSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_wifi_settings_button")
                        ) {
                            Icon(Icons.Default.Wifi, contentDescription = strings.radarOpenWifiBtn, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.radarOpenWifiBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (isOnlineMode) {
                val pillColor = when {
                    !internetOnline -> WaveLinkColors.RedSos
                    relayConnected -> WaveLinkColors.EmeraldOnline
                    else -> WaveLinkColors.AmberSignal
                }
                val pillText = when {
                    !internetOnline -> strings.internetOfflineStatus
                    relayConnected -> "${strings.relayConnectedLabel} ($relayBrokerCount)"
                    else -> strings.relayConnecting
                }
                Surface(
                    color = pillColor.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelMedium,
                        color = pillColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Animated Radar Dish Canvas
            RadarSweepCanvas(peers = radarPeers, modifier = Modifier.align(Alignment.CenterHorizontally))

            // Discovered Radar Peers
            if (radarPeers.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.radarNoPeers,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                radarPeers.forEach { peer ->
                    val isRingSent = ringSentToRadarId == peer.radarId
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(WaveLinkColors.EmeraldOnline.copy(alpha = 0.2f))
                                            .border(1.dp, WaveLinkColors.EmeraldOnline, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = peer.deviceName.take(1).uppercase(),
                                            fontWeight = FontWeight.Bold,
                                            color = WaveLinkColors.EmeraldOnline
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = peer.deviceName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${peer.radarId} · ${peer.transportHint.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WaveLinkColors.EmeraldOnline
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (trustedContacts.any { it.radarId == peer.radarId }) {
                                            onPairAndConnect(peer, null)
                                        } else {
                                            passPromptPeerId = if (passPromptPeerId == peer.radarId) null else peer.radarId
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isRingSent) WaveLinkColors.EmeraldDark else WaveLinkColors.OrangePrimary,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("radar_pair_${peer.radarId}")
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = strings.radarSendCallReq, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isRingSent) strings.radarCallReqSent else strings.radarPairConnectBtn)
                                }
                            }

                            if (passPromptPeerId == peer.radarId) {
                                Text(
                                    text = strings.radarEnterPassOnce,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = oneTimePass,
                                        onValueChange = { oneTimePass = it },
                                        placeholder = { Text(strings.passcodePlaceholder) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            onPairAndConnect(peer, oneTimePass.ifBlank { null })
                                            passPromptPeerId = null
                                            oneTimePass = ""
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text(strings.connectBtn)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Trusted Contacts (1-Tap Reconnect)
            if (trustedContacts.isNotEmpty()) {
                Text(
                    text = strings.radarTrustedTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                trustedContacts.forEach { contact ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.deviceName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(contact.channelCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = { onReconnectTrusted(contact) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Link, contentDescription = strings.radarReconnectNoPass, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.radarReconnectNoPass)
                                }
                                IconButton(onClick = { onRemoveTrusted(contact.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove contact")
                                }
                            }
                        }
                    }
                }
            }

            if (!isOnlineMode) {
                // Collapsible QR / Manual Code Fallback for offline hotspot
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { showQrFallback = !showQrFallback }
                        .testTag("toggle_qr_fallback")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.QrCode2, contentDescription = strings.radarQrFallbackToggle)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.radarQrFallbackToggle, style = MaterialTheme.typography.labelLarge)
                        }
                        Icon(
                            if (showQrFallback) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null
                        )
                    }
                }

                AnimatedVisibility(visible = showQrFallback) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onGenerateHostPairing,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WaveLinkColors.OrangePrimary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("create_offline_host_button")
                            ) {
                                Text(strings.createOfflineHost, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = onOpenQrScanner,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("scan_qr_button")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanQrBtn, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.scanQrBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        if (qrBitmap != null && offlinePairingCode.isNotBlank()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Pairing QR Code",
                                    modifier = Modifier
                                        .size(180.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                        .padding(10.dp)
                                )
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(offlinePairingCode))
                                        copiedFlag = true
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = strings.copyCodeBtn, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (copiedFlag) strings.copied else strings.copyCodeBtn)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = pasteCode,
                            onValueChange = {
                                pasteCode = it
                                pairingError = false
                            },
                            label = { Text(strings.pasteCodePlaceholder) },
                            isError = pairingError,
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val ok = onApplyPairingCode(pasteCode)
                                if (!ok) pairingError = true else pasteCode = ""
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WaveLinkColors.Slate900,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text(strings.applyCodeBtn, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarSweepCanvas(
    peers: List<RadarPeer>,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )
    val ringColor = WaveLinkColors.EmeraldOnline

    Box(
        modifier = modifier.size(148.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(148.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f - 4f
            drawCircle(color = WaveLinkColors.Slate950, radius = maxR, center = center)
            for (frac in listOf(0.33f, 0.66f, 1.0f)) {
                drawCircle(
                    color = ringColor.copy(alpha = 0.35f),
                    radius = maxR * frac,
                    center = center,
                    style = Stroke(width = 1.5f)
                )
            }
            drawLine(ringColor.copy(alpha = 0.22f), Offset(center.x - maxR, center.y), Offset(center.x + maxR, center.y))
            drawLine(ringColor.copy(alpha = 0.22f), Offset(center.x, center.y - maxR), Offset(center.x, center.y + maxR))

            rotate(degrees = sweepAngle, pivot = center) {
                drawLine(
                    color = ringColor,
                    start = center,
                    end = Offset(center.x, center.y - maxR),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }

            peers.forEachIndexed { idx, p ->
                val hash = (p.radarId.hashCode() and 0xFFFF)
                val angleRad = Math.toRadians(((hash % 360) + idx * 35).toDouble())
                val distFrac = 0.35f + ((hash % 55) / 100f)
                val px = center.x + (maxR * distFrac * cos(angleRad)).toFloat()
                val py = center.y + (maxR * distFrac * sin(angleRad)).toFloat()
                drawCircle(color = WaveLinkColors.OrangeBright, radius = 6.5f, center = Offset(px, py))
            }
            drawCircle(color = ringColor, radius = 4.5f, center = center)
        }
    }
}
