package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ConnectionStatus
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
    activeBadge: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(22.dp)
    val bgColor = if (selected) WaveLinkColors.Slate900 else MaterialTheme.colorScheme.surface
    val borderColor = if (selected) WaveLinkColors.Slate800 else MaterialTheme.colorScheme.outline
    val titleColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    val descColor = if (selected) WaveLinkColors.Slate300 else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = modifier
            .clip(cardShape)
            .clickable(onClick = onClick)
            .border(width = 1.dp, color = borderColor, shape = cardShape)
            .testTag(testTag),
        color = bgColor,
        shape = cardShape
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) WaveLinkColors.OrangePrimary
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = title,
                        tint = if (selected) Color.White else WaveLinkColors.OrangePrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                if (selected) {
                    Text(
                        text = activeBadge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = WaveLinkColors.OrangeBright
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = titleColor
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = descColor,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun waveLinkInputColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    focusedBorderColor = WaveLinkColors.OrangePrimary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
)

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
    var showPasscode by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.internetChannelLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = uiState.channelCode,
                    onValueChange = onChannelChange,
                    placeholder = { Text(strings.channelPlaceholder) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = waveLinkInputColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("internet_channel_input")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.internetPassLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = uiState.passcode,
                    onValueChange = onPasscodeChange,
                    placeholder = { Text(strings.passcodePlaceholder) },
                    visualTransformation = if (showPasscode) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPasscode = !showPasscode }) {
                            Icon(
                                if (showPasscode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = strings.passcode,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = waveLinkInputColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("internet_passcode_input")
                )
            }

            val statusAccent = when {
                !uiState.internetOnline -> WaveLinkColors.RedSos
                uiState.relayConnected -> WaveLinkColors.EmeraldDark
                else -> WaveLinkColors.AmberSignal
            }
            val statusMessage = when {
                !uiState.internetOnline -> strings.internetOfflineStatus
                uiState.relayConnected -> "${strings.internetOnlineStatus} · ${strings.relayConnectedLabel} (${uiState.relayBrokerCount})"
                else -> strings.relayConnecting
            }
            Surface(
                color = statusAccent.copy(alpha = 0.08f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusAccent,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onCheckInternet,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = strings.internetCheckBtn, modifier = Modifier.size(16.dp), tint = statusAccent)
                        Spacer(Modifier.width(4.dp))
                        Text(strings.internetCheckBtn, color = statusAccent, fontSize = 12.sp)
                    }
                }
            }

            uiState.errorCode?.let { err ->
                Surface(
                    color = WaveLinkColors.RedSoft,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, WaveLinkColors.RedSos.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = resolveErrorText(strings, err),
                        color = WaveLinkColors.RedSos,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Button(
                onClick = onConnect,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WaveLinkColors.OrangePrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("internet_connect_button")
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.internetConnectBtn, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }

            Button(
                onClick = onSwitchHotspot,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(strings.internetSwitchHotspotBtn, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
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
    var showPasscode by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.hotspotMenuTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    strings.hotspotWifiRule,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TabRow(
                    selectedTabIndex = if (uiState.hotspotSubTab == HotspotSubTab.DIRECT) 0 else 1,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp))
                ) {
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
                            color = WaveLinkColors.EmeraldOnline.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${strings.hotspotLanReadyStatus}: ${uiState.localIps.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = WaveLinkColors.EmeraldDark,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.channelCode,
                        onValueChange = onChannelChange,
                        label = { Text(strings.hotspotLanGroupLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = waveLinkInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lan_channel_input")
                    )

                    OutlinedTextField(
                        value = uiState.passcode,
                        onValueChange = onPasscodeChange,
                        label = { Text(strings.hotspotLanPinLabel) },
                        visualTransformation = if (showPasscode) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPasscode = !showPasscode }) {
                                Icon(
                                    if (showPasscode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = strings.passcode
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = waveLinkInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lan_passcode_input")
                    )

                    uiState.errorCode?.let { err ->
                        Surface(
                            color = WaveLinkColors.RedSoft,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                resolveErrorText(strings, err),
                                color = WaveLinkColors.RedSos,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onConnectLan,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WaveLinkColors.OrangePrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("lan_connect_button")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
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
    onOpenCameraModal: () -> Unit,
    onSelectLens: (LensMode) -> Unit,
    onDisconnectedTap: () -> Unit = {}
) {
    val isConnected = uiState.status == ConnectionStatus.CONNECTED
    val isLightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Pills Row: Live Channel Status + Quick Camera Pill + PTT/Open-Mic Toggle Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val statusTint = when {
                        uiState.isTalking -> WaveLinkColors.OrangePrimary
                        uiState.activeSpeakerName != null -> WaveLinkColors.EmeraldDark
                        isConnected -> WaveLinkColors.EmeraldDark
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Icon(
                        Icons.Default.Sensors,
                        contentDescription = null,
                        tint = statusTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            uiState.isTalking -> strings.transmitting
                            uiState.activeSpeakerName != null -> "${strings.receivingFrom} ${uiState.activeSpeakerName}"
                            else -> strings.standby
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (uiState.isTalking || uiState.activeSpeakerName != null) statusTint else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (isConnected) onOpenCameraModal() else onDisconnectedTap()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Default.PhotoCamera,
                                contentDescription = strings.quickCamera,
                                tint = WaveLinkColors.OrangePrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.quickCamera,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        color = if (uiState.openMic) WaveLinkColors.EmeraldDark else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (isConnected) onToggleOpenMic(!uiState.openMic) else onDisconnectedTap()
                            }
                            .testTag("open_mic_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                if (uiState.openMic) Icons.Default.Mic else Icons.Default.MicOff,
                                contentDescription = strings.phoneCallLabel,
                                tint = if (uiState.openMic) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (uiState.openMic) strings.openMicOn else strings.openMicOff,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (uiState.openMic) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Dark Slate900 rounded container around 16 pill-shaped spectrum bars
            Surface(
                color = WaveLinkColors.Slate900,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 22.dp)
                        .height(22.dp)
                ) {
                    val barCount = 16
                    val spacing = 10f
                    val barW = ((size.width - spacing * (barCount - 1)) / barCount).coerceAtLeast(6f)
                    for (i in 0 until barCount) {
                        val rawLevel = spectrum.getOrElse(i) { 0f }
                        val barH = if (uiState.isTalking || uiState.activeSpeakerName != null) {
                            (size.height * rawLevel.coerceIn(0.24f, 1f)).coerceAtLeast(7f)
                        } else {
                            7f
                        }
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
                            cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                        )
                    }
                }
            }

            // Concentric Ticked PTT Dial (light silver/slate in light mode, dark slate in dark mode, orange when talking)
            val dialRingColor = when {
                uiState.isTalking -> WaveLinkColors.OrangePrimary
                uiState.activeSpeakerName != null -> WaveLinkColors.EmeraldOnline
                isLightTheme -> WaveLinkColors.Slate300
                else -> WaveLinkColors.Slate700
            }
            val outerCircleFill = when {
                uiState.isTalking -> WaveLinkColors.OrangePrimary.copy(alpha = 0.10f)
                uiState.activeSpeakerName != null -> WaveLinkColors.EmeraldOnline.copy(alpha = 0.10f)
                isLightTheme -> Color.White
                else -> WaveLinkColors.Slate950
            }
            val innerCircleFill = when {
                uiState.isTalking -> WaveLinkColors.OrangePrimary
                uiState.activeSpeakerName != null -> WaveLinkColors.EmeraldDark
                isLightTheme -> WaveLinkColors.Slate200
                else -> WaveLinkColors.Slate800
            }
            val dialContentTint = when {
                uiState.isTalking || uiState.activeSpeakerName != null -> Color.White
                isLightTheme -> WaveLinkColors.Slate500
                else -> WaveLinkColors.Slate400
            }

            Box(
                modifier = Modifier
                    .size(194.dp)
                    .clip(CircleShape)
                    .background(outerCircleFill)
                    .pointerInput(isConnected, uiState.openMic) {
                        detectTapGestures(
                            onPress = {
                                if (!isConnected) {
                                    onDisconnectedTap()
                                } else if (!uiState.openMic) {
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
                Canvas(modifier = Modifier.size(194.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val outerR = size.minDimension / 2f - 4f
                    drawCircle(
                        color = dialRingColor,
                        radius = outerR,
                        center = c,
                        style = Stroke(width = 3.5f)
                    )
                    for (deg in 0 until 360 step 15) {
                        val rad = Math.toRadians(deg.toDouble())
                        val r1 = outerR - 14f
                        val r2 = outerR - 5f
                        drawLine(
                            color = dialRingColor,
                            start = Offset(c.x + (r1 * cos(rad)).toFloat(), c.y + (r1 * sin(rad)).toFloat()),
                            end = Offset(c.x + (r2 * cos(rad)).toFloat(), c.y + (r2 * sin(rad)).toFloat()),
                            strokeWidth = if (deg % 45 == 0) 3.5f else 2f,
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(
                        color = innerCircleFill,
                        radius = outerR - 22f,
                        center = c
                    )
                    drawCircle(
                        color = dialRingColor.copy(alpha = 0.7f),
                        radius = outerR - 22f,
                        center = c,
                        style = Stroke(width = 2.5f)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = strings.holdToTalk,
                        tint = if (uiState.isTalking || uiState.activeSpeakerName != null) Color.White else WaveLinkColors.Slate400,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (uiState.openMic) strings.openMicOn else strings.holdToTalk,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = dialContentTint,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (!isConnected) {
                Text(
                    text = strings.connectFirstHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            } else {
                // Hands-Free 2-Way Call + Video Call Row (only when connected)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onToggleOpenMic(!uiState.openMic) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.openMic) WaveLinkColors.EmeraldDark else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (uiState.openMic) Color.White else MaterialTheme.colorScheme.onSurface
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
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
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.videoCallActive) WaveLinkColors.OrangePrimary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (uiState.videoCallActive) Color.White else MaterialTheme.colorScheme.onSurface
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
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
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WaveLinkColors.Slate900,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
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
                        if (uiState.torchOn || uiState.manualFlashHeld) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        contentDescription = strings.torchPanelTitle,
                        tint = WaveLinkColors.OrangePrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(strings.torchPanelTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { onToggleTorch(!uiState.torchOn) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.torchOn) WaveLinkColors.OrangePrimary else WaveLinkColors.Slate900,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("torch_toggle_button")
                ) {
                    Text(if (uiState.torchOn) strings.torchOffBtn else strings.torchOnBtn, fontWeight = FontWeight.Bold)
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
                    colors = SliderDefaults.colors(
                        thumbColor = WaveLinkColors.OrangePrimary,
                        activeTrackColor = WaveLinkColors.OrangePrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

            // Holdable Manual Flash Key
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (uiState.manualFlashHeld) WaveLinkColors.OrangePrimary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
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
                    color = if (uiState.manualFlashHeld) Color.White else MaterialTheme.colorScheme.onSurface,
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
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WaveLinkColors.OrangePrimary,
                            selectedLabelColor = Color.White
                        )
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
