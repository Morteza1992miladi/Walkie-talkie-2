package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.AudioQuality
import com.example.data.model.ChannelMessage
import com.example.data.model.ConnectionStatus
import com.example.data.model.HotspotSubTab
import com.example.data.model.LensMode
import com.example.data.model.MessageKind
import com.example.data.model.RadarPeer
import com.example.data.model.TorchPattern
import com.example.data.model.TransportMode
import com.example.data.model.TrustedContact
import com.example.i18n.AppStrings
import com.example.ui.components.RadarPanel
import com.example.ui.theme.WaveLinkColors
import com.example.ui.viewmodel.IntercomUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadioTransceiverScreen(
    strings: AppStrings,
    uiState: IntercomUiState,
    spectrum: List<Float>,
    onSelectMode: (TransportMode) -> Unit,
    onSelectHotspotSubTab: (HotspotSubTab) -> Unit,
    onChannelChange: (String) -> Unit,
    onPasscodeChange: (String) -> Unit,
    onCheckInternet: () -> Unit,
    onRefreshRadar: () -> Unit,
    onInviteRadarPeer: (RadarPeer) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onPairAndConnect: (RadarPeer, String?) -> Unit,
    onReconnectTrusted: (TrustedContact) -> Unit,
    onRemoveTrusted: (String) -> Unit,
    onGenerateHostPairing: () -> Unit,
    onApplyPairingCode: (String) -> Boolean,
    onOpenQrScanner: () -> Unit,
    onStartTalking: () -> Unit,
    onStopTalking: () -> Unit,
    onToggleOpenMic: (Boolean) -> Unit,
    onToggleVideoCall: (Boolean) -> Unit,
    onSendLiveVideoFrame: (ByteArray) -> Unit,
    onSelectLens: (LensMode) -> Unit,
    onTargetPeerChange: (String?) -> Unit,
    onOpenCameraModal: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickMusicOrFile: () -> Unit,
    onCancelUpload: () -> Unit,
    onSendText: (String) -> Unit,
    onTypingPreview: (String) -> Unit,
    onSendStatus: (String) -> Unit,
    onAddCustomStatus: (String) -> Unit,
    onRemoveCustomStatus: (String) -> Unit,
    onSendSos: () -> Unit,
    onDownloadMedia: (ChannelMessage) -> Unit,
    onToggleTorch: (Boolean) -> Unit,
    onTorchBrightness: (Int) -> Unit,
    onTorchPattern: (TorchPattern) -> Unit,
    onTorchManualHold: (Boolean) -> Unit,
    onSpeakerGainChange: (Float) -> Unit,
    onAudioQualityChange: (AudioQuality) -> Unit,
    onWindFilterChange: (Boolean) -> Unit
) {
    var messageDraft by remember { mutableStateOf("") }
    var customStatusDraft by remember { mutableStateOf("") }
    var sosConfirmPending by remember { mutableStateOf(false) }
    var lightboxMessage by remember { mutableStateOf<ChannelMessage?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (uiState.status != ConnectionStatus.CONNECTED) {
            item {
                ModeSelectorCards(
                    strings = strings,
                    activeMode = uiState.mode,
                    onSelectMode = onSelectMode
                )
            }
            if (uiState.mode == TransportMode.INTERNET) {
                item {
                    InternetConnectionCard(
                        strings = strings,
                        uiState = uiState,
                        onCheckInternet = onCheckInternet,
                        onChannelChange = onChannelChange,
                        onPasscodeChange = onPasscodeChange,
                        onConnect = onConnect,
                        onSwitchHotspot = { onSelectMode(TransportMode.HOTSPOT) }
                    )
                }
                item {
                    RadarPanel(
                        strings = strings,
                        radarPeers = uiState.radarPeers.filter { it.supportsInternet || it.transportHint == "internet" },
                        trustedContacts = uiState.trustedContacts,
                        ringSentToRadarId = uiState.ringSentToRadarId,
                        offlinePairingCode = uiState.offlinePairingCode,
                        showWifiSettingsButton = false,
                        isOnlineMode = true,
                        internetOnline = uiState.internetOnline,
                        relayConnected = uiState.relayConnected,
                        relayBrokerCount = uiState.relayBrokerCount,
                        onRefreshRadar = onRefreshRadar,
                        onOpenWifiSettings = onOpenWifiSettings,
                        onPairAndConnect = onPairAndConnect,
                        onReconnectTrusted = onReconnectTrusted,
                        onRemoveTrusted = onRemoveTrusted,
                        onGenerateHostPairing = onGenerateHostPairing,
                        onApplyPairingCode = onApplyPairingCode,
                        onOpenQrScanner = onOpenQrScanner
                    )
                }
            } else {
                item {
                    HotspotConnectionCard(
                        strings = strings,
                        uiState = uiState,
                        onSelectSubTab = onSelectHotspotSubTab,
                        onChannelChange = onChannelChange,
                        onPasscodeChange = onPasscodeChange,
                        onConnectLan = onConnect,
                        onRefreshRadar = onRefreshRadar,
                        onOpenWifiSettings = onOpenWifiSettings,
                        onPairAndConnect = onPairAndConnect,
                        onReconnectTrusted = onReconnectTrusted,
                        onRemoveTrusted = onRemoveTrusted,
                        onGenerateHostPairing = onGenerateHostPairing,
                        onApplyPairingCode = onApplyPairingCode,
                        onOpenQrScanner = onOpenQrScanner
                    )
                }
            }
            item {
                PttTransceiverDeck(
                    strings = strings,
                    uiState = uiState,
                    spectrum = spectrum,
                    onStartTalking = onStartTalking,
                    onStopTalking = onStopTalking,
                    onToggleOpenMic = onToggleOpenMic,
                    onToggleVideoCall = onToggleVideoCall,
                    onOpenCameraModal = onOpenCameraModal,
                    onSelectLens = onSelectLens
                )
            }
            item {
                QuickStatusAndSosCard(
                    strings = strings,
                    uiState = uiState,
                    isConnected = false,
                    sosConfirmPending = sosConfirmPending,
                    customStatusDraft = customStatusDraft,
                    onCustomStatusDraftChange = { customStatusDraft = it },
                    onAddCustomStatus = onAddCustomStatus,
                    onRemoveCustomStatus = onRemoveCustomStatus,
                    onSendStatus = onSendStatus,
                    onSosClick = {
                        if (!sosConfirmPending) {
                            sosConfirmPending = true
                        } else {
                            sosConfirmPending = false
                            onSendSos()
                        }
                    }
                )
            }
            item {
                ConnectedPeersCard(
                    strings = strings,
                    uiState = uiState,
                    onInviteRadarPeer = onInviteRadarPeer
                )
            }
            item {
                NightTorchCard(
                    strings = strings,
                    uiState = uiState,
                    onToggleTorch = onToggleTorch,
                    onBrightnessChange = onTorchBrightness,
                    onSelectPattern = onTorchPattern,
                    onManualHold = onTorchManualHold
                )
            }
        } else {
            // CONNECTED STATE
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${strings.connected}: ${uiState.channelCode}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Lock, contentDescription = strings.e2eeActive, tint = WaveLinkColors.EmeraldOnline, modifier = Modifier.size(14.dp))
                                    Text(strings.e2eeActive, style = MaterialTheme.typography.labelSmall, color = WaveLinkColors.EmeraldOnline)
                                    uiState.rttMs?.let { rtt ->
                                        Text("· ${strings.rttLabel}: ${rtt}ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("· ${formatDurationSeconds(uiState.callDurationSeconds)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Button(
                                onClick = onDisconnect,
                                colors = ButtonDefaults.buttonColors(containerColor = WaveLinkColors.RedSos),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("disconnect_button")
                            ) {
                                Text(strings.disconnectBtn)
                            }
                        }
                        Surface(
                            color = if (uiState.mode == TransportMode.INTERNET && !uiState.relayConnected) {
                                WaveLinkColors.AmberSignal.copy(alpha = 0.14f)
                            } else {
                                WaveLinkColors.EmeraldOnline.copy(alpha = 0.12f)
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val badgeText = when {
                                uiState.mode == TransportMode.INTERNET && uiState.relayConnected ->
                                    "${strings.relayConnectedLabel} (${uiState.relayBrokerCount}) · ${strings.backgroundActiveBadge}"
                                uiState.mode == TransportMode.INTERNET ->
                                    strings.relayConnecting
                                else -> strings.backgroundActiveBadge
                            }
                            val badgeColor = if (uiState.mode == TransportMode.INTERNET && !uiState.relayConnected) {
                                WaveLinkColors.AmberSignal
                            } else {
                                WaveLinkColors.EmeraldOnline
                            }
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Live Remote Video Call Stage if active
            if (uiState.videoCallActive || uiState.remoteVideoFrames.isNotEmpty()) {
                item {
                    com.example.ui.components.LiveVideoCallStage(
                        strings = strings,
                        localVideoActive = uiState.videoCallActive,
                        remoteVideoFrames = uiState.remoteVideoFrames,
                        peers = uiState.peers,
                        onSendFrame = onSendLiveVideoFrame
                    )
                }
            }

            item {
                PttTransceiverDeck(
                    strings = strings,
                    uiState = uiState,
                    spectrum = spectrum,
                    onStartTalking = onStartTalking,
                    onStopTalking = onStopTalking,
                    onToggleOpenMic = onToggleOpenMic,
                    onToggleVideoCall = onToggleVideoCall,
                    onOpenCameraModal = onOpenCameraModal,
                    onSelectLens = onSelectLens
                )
            }

            // Target Recipient & Quick Media Buttons
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (uiState.peers.isNotEmpty()) {
                            Text(strings.recipientLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = uiState.targetPeerId == null,
                                    onClick = { onTargetPeerChange(null) },
                                    label = { Text(strings.sendToAllBtn) }
                                )
                                uiState.peers.forEach { p ->
                                    FilterChip(
                                        selected = uiState.targetPeerId == p.peerId,
                                        onClick = { onTargetPeerChange(p.peerId) },
                                        label = { Text(p.deviceName, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenCameraModal,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("open_camera_modal_button")
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = strings.quickCamera, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.quickCamera, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onPickPhoto,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("pick_photo_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = strings.uploadPhoto, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.uploadPhoto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onPickVideo,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.VideoFile, contentDescription = strings.uploadVideoBtn, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.uploadVideoBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onPickMusicOrFile,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.AudioFile, contentDescription = strings.sendMusicFileBtn, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.sendMusicFileBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        uiState.uploadProgress?.let { pct ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${strings.uploadingMediaProgress} ($pct%)", style = MaterialTheme.typography.labelMedium)
                                    TextButton(onClick = onCancelUpload) {
                                        Text(strings.cancelUploadBtn, color = WaveLinkColors.RedSos)
                                    }
                                }
                                LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                            }
                        }

                        uiState.incomingPreviews.forEach { prev ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${strings.incomingPreviewLabel} ${prev.senderName} (${prev.progress}%)", style = MaterialTheme.typography.labelSmall)
                                LinearProgressIndicator(progress = { prev.progress / 100f }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }

            // Encrypted Feed & Text Input
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.remoteTypingName?.let { typing ->
                            Text("${strings.typingPreviewLabel} $typing", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }

                        if (uiState.messages.isEmpty()) {
                            Text(
                                strings.emptyFeed,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            uiState.messages.reversed().take(25).forEach { msg ->
                                MessageFeedBubble(
                                    strings = strings,
                                    msg = msg,
                                    onOpenImage = { lightboxMessage = msg },
                                    onDownload = { onDownloadMedia(msg) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = messageDraft,
                                onValueChange = {
                                    messageDraft = it
                                    onTypingPreview(it)
                                },
                                placeholder = { Text(strings.messagePlaceholder) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = waveLinkInputColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_message_input")
                            )
                            Button(
                                onClick = {
                                    if (messageDraft.isNotBlank()) {
                                        onSendText(messageDraft)
                                        messageDraft = ""
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = WaveLinkColors.OrangePrimary),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("send_text_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.sendText)
                            }
                        }
                    }
                }
            }

            // Quick Field Statuses + SOS
            item {
                QuickStatusAndSosCard(
                    strings = strings,
                    uiState = uiState,
                    isConnected = true,
                    sosConfirmPending = sosConfirmPending,
                    customStatusDraft = customStatusDraft,
                    onCustomStatusDraftChange = { customStatusDraft = it },
                    onAddCustomStatus = onAddCustomStatus,
                    onRemoveCustomStatus = onRemoveCustomStatus,
                    onSendStatus = onSendStatus,
                    onSosClick = {
                        if (!sosConfirmPending) {
                            sosConfirmPending = true
                        } else {
                            sosConfirmPending = false
                            onSendSos()
                        }
                    }
                )
            }

            item {
                NightTorchCard(
                    strings = strings,
                    uiState = uiState,
                    onToggleTorch = onToggleTorch,
                    onBrightnessChange = onTorchBrightness,
                    onSelectPattern = onTorchPattern,
                    onManualHold = onTorchManualHold
                )
            }

            // Inline Audio Boost & Quality + Peers Online
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "${strings.audioVolumeLabel}: ${(uiState.audioSettings.speakerGain * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = uiState.audioSettings.speakerGain,
                            onValueChange = onSpeakerGainChange,
                            valueRange = 0.3f..3.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = WaveLinkColors.OrangePrimary,
                                activeTrackColor = WaveLinkColors.OrangePrimary
                            )
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            AudioQuality.entries.forEach { q ->
                                val label = when (q) {
                                    AudioQuality.STANDARD -> strings.audioQualityStd
                                    AudioQuality.HIGH -> strings.audioQualityHigh
                                    AudioQuality.ULTRA -> strings.audioQualityUltra
                                }
                                FilterChip(
                                    selected = uiState.audioSettings.audioQuality == q,
                                    onClick = { onAudioQualityChange(q) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = WaveLinkColors.OrangePrimary,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.windFilterShort, style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = uiState.audioSettings.noiseSuppression, onCheckedChange = onWindFilterChange)
                        }
                    }
                }
            }

            item {
                ConnectedPeersCard(
                    strings = strings,
                    uiState = uiState,
                    onInviteRadarPeer = onInviteRadarPeer
                )
            }
        }
    }

    // Photo Lightbox Dialog
    lightboxMessage?.let { msg ->
        val bytes = msg.mediaBytes
        val bmp = remember(bytes) {
            if (bytes != null) BitmapFactory.decodeByteArray(bytes, 0, bytes.size) else null
        }
        if (bmp != null) {
            Dialog(onDismissRequest = { lightboxMessage = null }) {
                Surface(shape = MaterialTheme.shapes.large, color = WaveLinkColors.Slate950) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Full photo",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { onDownloadMedia(msg) }) {
                                Icon(Icons.Default.Download, contentDescription = strings.downloadMedia, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.downloadMedia)
                            }
                            Button(onClick = { lightboxMessage = null }) {
                                Text(strings.closeLabel)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageFeedBubble(
    strings: AppStrings,
    msg: ChannelMessage,
    onOpenImage: () -> Unit,
    onDownload: () -> Unit
) {
    val bgColor = when {
        msg.kind == MessageKind.SOS -> WaveLinkColors.RedSos.copy(alpha = 0.2f)
        msg.isOwn -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = msg.senderName + (msg.targetPeerName?.let { " → $it (${strings.privateToBadge})" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                if (msg.mediaBytes != null) {
                    IconButton(onClick = onDownload, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Download, contentDescription = strings.downloadMedia, modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (msg.kind == MessageKind.IMAGE && msg.mediaBytes != null) {
                val bmp = remember(msg.mediaBytes) {
                    BitmapFactory.decodeByteArray(msg.mediaBytes, 0, msg.mediaBytes.size)
                }
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = msg.caption ?: "Photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(MaterialTheme.shapes.small)
                            .clickable(onClick = onOpenImage)
                    )
                }
                msg.caption?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            } else if ((msg.kind == MessageKind.VIDEO || msg.kind == MessageKind.AUDIO_FILE) && msg.mediaBytes != null) {
                Text(
                    text = msg.fileName ?: msg.mediaMimeType ?: "Media Attachment",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text(msg.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

fun formatDurationSeconds(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickStatusAndSosCard(
    strings: AppStrings,
    uiState: IntercomUiState,
    isConnected: Boolean,
    sosConfirmPending: Boolean,
    customStatusDraft: String,
    onCustomStatusDraftChange: (String) -> Unit,
    onAddCustomStatus: (String) -> Unit,
    onRemoveCustomStatus: (String) -> Unit,
    onSendStatus: (String) -> Unit,
    onSosClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.quickStatusTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onSosClick,
                    enabled = isConnected,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WaveLinkColors.RedSos,
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFFEF9A9A),
                        disabledContentColor = Color.White
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sos_button")
                ) {
                    Icon(Icons.Default.Warning, contentDescription = strings.sosButton, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (sosConfirmPending) strings.sosConfirm else strings.sosButton,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    strings.statusOnTower,
                    strings.statusPowerOff,
                    strings.statusRadioCheck,
                    strings.statusNeedBackup,
                    strings.statusAllClear
                ).forEach { label ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = isConnected) { onSendStatus(label) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
                uiState.customStatuses.forEach { custom ->
                    FilterChip(
                        selected = false,
                        onClick = { if (isConnected) onSendStatus(custom) },
                        label = { Text(custom) },
                        trailingIcon = {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Delete status",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onRemoveCustomStatus(custom) }
                            )
                        }
                    )
                }
            }

            if (isConnected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customStatusDraft,
                        onValueChange = onCustomStatusDraftChange,
                        placeholder = { Text("+ Status") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = waveLinkInputColors(),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (customStatusDraft.isNotBlank()) {
                                onAddCustomStatus(customStatusDraft)
                                onCustomStatusDraftChange("")
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add custom status")
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedPeersCard(
    strings: AppStrings,
    uiState: IntercomUiState,
    onInviteRadarPeer: (RadarPeer) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.People,
                        contentDescription = strings.peersOnline,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(strings.peersOnline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "${uiState.peers.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (uiState.peers.isEmpty()) {
                Text(
                    strings.noPeers,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val onlineRadar = if (uiState.mode == TransportMode.INTERNET) {
                    uiState.radarPeers.filter { it.supportsInternet || it.transportHint == "internet" }
                } else {
                    uiState.radarPeers
                }
                if (uiState.status == ConnectionStatus.CONNECTED && onlineRadar.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (uiState.mode == TransportMode.INTERNET) strings.onlineRadarTitle else strings.radarTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = WaveLinkColors.OrangePrimary
                    )
                    onlineRadar.forEach { rp ->
                        val isSent = uiState.ringSentToRadarId == rp.radarId
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rp.deviceName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(rp.radarId, style = MaterialTheme.typography.labelSmall, color = WaveLinkColors.EmeraldDark)
                                }
                                Button(
                                    onClick = { onInviteRadarPeer(rp) },
                                    colors = ButtonDefaults.buttonColors(containerColor = WaveLinkColors.OrangePrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = strings.radarSendCallReq, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isSent) strings.radarCallReqSent else strings.radarSendCallReq)
                                }
                            }
                        }
                    }
                }
            } else {
                uiState.peers.forEach { p ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(p.deviceName, fontWeight = FontWeight.SemiBold)
                            if (p.isTalking) {
                                Text(strings.talkingNow, color = WaveLinkColors.EmeraldDark, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
