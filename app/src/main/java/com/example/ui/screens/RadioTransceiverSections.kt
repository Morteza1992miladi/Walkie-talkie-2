package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.HotspotSubTab
import com.example.data.model.LensMode
import com.example.data.model.TorchPattern
import com.example.data.model.TransportMode
import com.example.i18n.AppStrings
import com.example.ui.components.RadarPanel
import com.example.ui.theme.WaveLinkColors
import com.example.ui.viewmodel.IntercomUiState
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ModeSelectorCards(
    strings: AppStrings,
    activeMode: TransportMode,
    onSelectMode: (TransportMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ModeCard(
            title = strings.internetTitle,
            desc = strings.internetDesc,
            icon = Icons.Default.Public,
            selected = activeMode == TransportMode.INTERNET,
            accent = WaveLinkColors.BlueAccent,
            activeBadge = strings.activeMode,
            testTag = "mode_internet_card",
            onClick = { onSelectMode(TransportMode.INTERNET) },
            modifier = Modifier.weight(1f)
        )
        ModeCard(
            title = strings.hotspotTitle,
            desc = strings.hotspotDesc,
            icon = Icons.Default.WifiTethering,
            selected = activeMode == TransportMode.HOTSPOT,
            accent = WaveLinkColors.OrangePrimary,
            activeBadge = strings.activeMode,
            testTag = "mode_hotspot_card",
            onClick = { onSelectMode(TransportMode.HOTSPOT) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ModeCard(
    title: String,
    desc: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    activeBadge: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = MaterialTheme.shapes.large
            )
            .testTag(testTag),
        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        tonalElevation = if (selected) 4.dp else 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
                if (selected) {
                    Surface(color = accent, shape = CircleShape) {
                        Text(
                            text = activeBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun InternetConnectionCard(
    strings: AppStrings,
    uiState: IntercomUiState,
    onCheckInternet: () -> Unit,
    onChannelChange: (String) -> Unit,
    onPasscodeChange: (String) -> Unit,
    onConnect: () -> Unit,
    onSwitchHotspot: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(strings.internetMenuTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            val statusAccent = when {
                !uiState.internetOnline -> WaveLinkColors.RedSos
                uiState.relayConnected -> WaveLinkColors.EmeraldOnline
                else -> WaveLinkColors.AmberSignal
            }
            val statusMessage = when {
                !uiState.internetOnline -> strings.internetOfflineStatus
                uiState.relayConnected -> "${strings.internetOnlineStatus} · ${strings.relayConnectedLabel} (${uiState.relayBrokerCount})"
                else -> strings.relayConnecting
            }
            Surface(
                color = statusAccent.copy(alpha = 0.14f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusAccent,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCheckInternet) {
                        Icon(Icons.Default.Refresh, contentDescription = strings.internetCheckBtn, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.internetCheckBtn)
                    }
                }
            }

            OutlinedTextField(
                value = uiState.channelCode,
                onValueChange = onChannelChange,
                label = { Text(strings.internetChannelLabel) },
                placeholder = { Text(strings.channelPlaceholder) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("internet_channel_input")
            )

            OutlinedTextField(
                value = uiState.passcode,
                onValueChange = onPasscodeChange,
                label = { Text(strings.internetPassLabel) },
                placeholder = { Text(strings.passcodePlaceholder) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("internet_passcode_input")
            )

            uiState.errorCode?.let { err ->
                Text(
                    text = resolveErrorText(strings, err),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = onConnect,
                colors = ButtonDefaults.buttonColors(containerColor = WaveLinkColors.BlueAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("internet_connect_button")
            ) {
                Text(strings.internetConnectBtn, fontWeight = FontWeight.Bold)
            }

            TextButton(
                onClick = onSwitchHotspot,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(strings.internetSwitchHotspotBtn)
            }
        }
    }
}

@Composable
fun HotspotConnectionCard(
    strings: AppStrings,
    uiState: IntercomUiState,
    onSelectSubTab: (HotspotSubTab) -> Unit,
    onChannelChange: (String) -> Unit,
    onPasscodeChange: (String) -> Unit,
    onConnectLan: () -> Unit,
    onRefreshRadar: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onPairAndConnect: (com.example.data.model.RadarPeer, String?) -> Unit,
    onReconnectTrusted: (com.example.data.model.TrustedContact) -> Unit,
    onRemoveTrusted: (String) -> Unit,
    onGenerateHostPairing: () -> Unit,
    onApplyPairingCode: (String) -> Boolean,
    onOpenQrScanner: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.hotspotMenuTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    strings.hotspotWifiRule,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TabRow(selectedTabIndex = if (uiState.hotspotSubTab == HotspotSubTab.DIRECT) 0 else 1) {
                    Tab(
                        selected = uiState.hotspotSubTab == HotspotSubTab.DIRECT,
                        onClick = { onSelectSubTab(HotspotSubTab.DIRECT) },
                        text = { Text(strings.hotspotTabDirect, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    Tab(
                        selected = uiState.hotspotSubTab == HotspotSubTab.LAN,
                        onClick = { onSelectSubTab(HotspotSubTab.LAN) },
                        text = { Text(strings.hotspotTabLanGroup, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }

                if (uiState.hotspotSubTab == HotspotSubTab.LAN) {
                    if (uiState.localIps.isNotEmpty()) {
                        Surface(
                            color = WaveLinkColors.EmeraldOnline.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${strings.hotspotLanReadyStatus}: ${uiState.localIps.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = WaveLinkColors.EmeraldOnline,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.channelCode,
                        onValueChange = onChannelChange,
                        label = { Text(strings.hotspotLanGroupLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lan_channel_input")
                    )

                    OutlinedTextField(
                        value = uiState.passcode,
                        onValueChange = onPasscodeChange,
                        label = { Text(strings.hotspotLanPinLabel) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lan_passcode_input")
                    )

                    uiState.errorCode?.let { err ->
                        Text(resolveErrorText(strings, err), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = onConnectLan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("lan_connect_button")
                    ) {
                        Text(strings.hotspotConnectLanBtn, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (uiState.hotspotSubTab == HotspotSubTab.DIRECT) {
            RadarPanel(
                strings = strings,
                radarPeers = uiState.radarPeers.filter { it.supportsLan || it.transportHint == "lan" }.ifEmpty { uiState.radarPeers },
                trustedContacts = uiState.trustedContacts,
                ringSentToRadarId = uiState.ringSentToRadarId,
                offlinePairingCode = uiState.offlinePairingCode,
                showWifiSettingsButton = true,
                isOnlineMode = false,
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
}

@Composable
fun PttTransceiverDeck(
    strings: AppStrings,
    uiState: IntercomUiState,
    spectrum: List<Float>,
    onStartTalking: () -> Unit,
    onStopTalking: () -> Unit,
    onToggleOpenMic: (Boolean) -> Unit,
    onToggleVideoCall: (Boolean) -> Unit,
    onSelectLens: (LensMode) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Status indicator + Speaker
            val statusColor = when {
                uiState.isTalking -> WaveLinkColors.OrangeBright
                uiState.activeSpeakerName != null -> WaveLinkColors.EmeraldOnline
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val statusLabel = when {
                uiState.isTalking -> strings.transmitting
                uiState.activeSpeakerName != null -> "${strings.receivingFrom} ${uiState.activeSpeakerName}"
                else -> strings.standby
            }
            Surface(
                color = statusColor.copy(alpha = 0.14f),
                shape = CircleShape
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            // 16-bar live audio spectrum canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            ) {
                val barCount = 16
                val spacing = 6f
                val barW = ((size.width - spacing * (barCount - 1)) / barCount).coerceAtLeast(4f)
                for (i in 0 until barCount) {
                    val level = spectrum.getOrElse(i) { 0f }.coerceIn(0.08f, 1f)
                    val barH = size.height * level
                    val x = i * (barW + spacing)
                    val y = (size.height - barH) / 2f
                    val col = when {
                        uiState.isTalking -> WaveLinkColors.OrangeBright
                        uiState.activeSpeakerName != null -> WaveLinkColors.EmeraldOnline
                        else -> WaveLinkColors.Slate700
                    }
                    drawRoundRect(
                        color = col,
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }

            // Concentric Ticked PTT Dial
            val dialRingColor = when {
                uiState.isTalking -> WaveLinkColors.OrangeBright
                uiState.activeSpeakerName != null -> WaveLinkColors.EmeraldOnline
                else -> WaveLinkColors.Slate700
            }
            Box(
                modifier = Modifier
                    .size(188.dp)
                    .clip(CircleShape)
                    .background(WaveLinkColors.Slate950)
                    .pointerInput(uiState.openMic) {
                        detectTapGestures(
                            onPress = {
                                if (!uiState.openMic) {
                                    onStartTalking()
                                    tryAwaitRelease()
                                    onStopTalking()
                                }
                            }
                        )
                    }
                    .testTag("ptt_dial_button"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(188.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val outerR = size.minDimension / 2f - 8f
                    drawCircle(color = dialRingColor.copy(alpha = 0.25f), radius = outerR, center = c, style = Stroke(width = 6f))
                    for (deg in 0 until 360 step 15) {
                        val rad = Math.toRadians(deg.toDouble())
                        val r1 = outerR - 10f
                        val r2 = outerR - 2f
                        drawLine(
                            color = dialRingColor,
                            start = Offset(c.x + (r1 * cos(rad)).toFloat(), c.y + (r1 * sin(rad)).toFloat()),
                            end = Offset(c.x + (r2 * cos(rad)).toFloat(), c.y + (r2 * sin(rad)).toFloat()),
                            strokeWidth = if (deg % 45 == 0) 3.5f else 1.5f
                        )
                    }
                    drawCircle(
                        color = if (uiState.isTalking) WaveLinkColors.OrangePrimary else WaveLinkColors.Slate800,
                        radius = outerR - 22f,
                        center = c
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = strings.holdToTalk,
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (uiState.openMic) strings.openMicOn else strings.holdToTalk,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Hands-Free 2-Way Call + Video Call Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onToggleOpenMic(!uiState.openMic) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.openMic) WaveLinkColors.EmeraldDark else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (uiState.openMic) Color.White else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("open_mic_toggle")
                ) {
                    Icon(Icons.Default.Call, contentDescription = strings.phoneCallLabel, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (uiState.openMic) strings.phoneCallActive else strings.phoneCallLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = { onToggleVideoCall(!uiState.videoCallActive) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.videoCallActive) WaveLinkColors.OrangePrimary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (uiState.videoCallActive) Color.White else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("video_call_toggle")
                ) {
                    Icon(
                        if (uiState.videoCallActive) Icons.Default.VideocamOff else Icons.Default.Videocam,
                        contentDescription = strings.videoCallStart,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (uiState.videoCallActive) strings.videoCallStop else strings.videoCallStart,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Quick Lens Switcher Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LensMode.entries.forEach { lm ->
                    val label = when (lm) {
                        LensMode.WIDE -> strings.lensWide
                        LensMode.STANDARD -> strings.lensStandard
                        LensMode.MACRO -> strings.lensMacro
                    }
                    FilterChip(
                        selected = uiState.cameraSettings.lensMode == lm,
                        onClick = { onSelectLens(lm) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NightTorchCard(
    strings: AppStrings,
    uiState: IntercomUiState,
    onToggleTorch: (Boolean) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onSelectPattern: (TorchPattern) -> Unit,
    onManualHold: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (uiState.torchOn || uiState.manualFlashHeld) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        contentDescription = strings.torchPanelTitle,
                        tint = WaveLinkColors.AmberSignal
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(strings.torchPanelTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { onToggleTorch(!uiState.torchOn) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.torchOn) WaveLinkColors.AmberSignal else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (uiState.torchOn) Color.Black else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("torch_toggle_button")
                ) {
                    Text(if (uiState.torchOn) strings.torchOffBtn else strings.torchOnBtn)
                }
            }

            if (!uiState.torchSupported) {
                Text(
                    strings.torchUnsupportedHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Brightness slider
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${strings.torchBrightnessLabel}: ${uiState.torchBrightness}%",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.width(140.dp)
                )
                Slider(
                    value = uiState.torchBrightness.toFloat(),
                    onValueChange = { onBrightnessChange(it.toInt()) },
                    valueRange = 10f..100f,
                    modifier = Modifier.weight(1f)
                )
            }

            // Holdable Manual Flash Key
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (uiState.manualFlashHeld) WaveLinkColors.AmberSignal else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onManualHold(true)
                                tryAwaitRelease()
                                onManualHold(false)
                            }
                        )
                    }
                    .testTag("torch_manual_hold_button")
            ) {
                Text(
                    text = strings.torchManualSignalBtn,
                    color = if (uiState.manualFlashHeld) Color.Black else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val patterns = listOf(
                    TorchPattern.STEADY to strings.torchPatternSteady,
                    TorchPattern.SLOW_BLINK to strings.torchPatternSlow,
                    TorchPattern.CONTINUOUS_BLINK to strings.torchPatternContinuous,
                    TorchPattern.DOUBLE_PAUSE to strings.torchPatternDouble,
                    TorchPattern.TRIPLE_PAUSE to strings.torchPatternTriple,
                    TorchPattern.SOS to strings.torchPatternSos
                )
                patterns.forEach { (pat, label) ->
                    FilterChip(
                        selected = uiState.torchPattern == pat,
                        onClick = { onSelectPattern(pat) },
                        label = { Text(label) }
                    )
                }
            }
        }
    }
}

fun resolveErrorText(strings: AppStrings, code: String): String = when (code) {
    "WRONG_PASSCODE" -> strings.errWrongPasscode
    "INVALID_CHANNEL" -> strings.errInvalidChannel
    "INVALID_PASSCODE" -> strings.errInvalidPasscode
    else -> strings.errGeneric
}
