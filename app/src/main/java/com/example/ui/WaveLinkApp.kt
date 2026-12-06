package com.example.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppTab
import com.example.data.model.ConnectionStatus
import com.example.i18n.AppTranslations
import com.example.ui.components.CameraDialog
import com.example.ui.components.CameraDialogMode
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LanguageScreen
import com.example.ui.screens.RadioTransceiverScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.formatDurationSeconds
import com.example.ui.theme.WaveLinkColors
import com.example.ui.theme.WaveLinkTheme
import com.example.ui.viewmodel.IntercomViewModel

@Composable
fun WaveLinkApp(
    viewModel: IntercomViewModel,
    onRequestMediaPermissions: (onGranted: () -> Unit) -> Unit,
    onPickAvatar: () -> Unit,
    onPickGalleryPhoto: () -> Unit,
    onPickGalleryVideo: () -> Unit,
    onPickMusicOrFile: () -> Unit,
    onOpenWifiSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val spectrum by viewModel.audioSpectrum.collectAsState()
    val strings = remember(uiState.language) { AppTranslations.forLanguage(uiState.language) }
    val layoutDir = if (uiState.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    var cameraDialogMode by remember { mutableStateOf<CameraDialogMode?>(null) }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        WaveLinkTheme(themeConfig = uiState.themeConfig, isRtl = uiState.language.isRtl) {
            BackHandler(enabled = uiState.activeTab != AppTab.RADIO) {
                viewModel.selectTab(AppTab.RADIO)
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 640.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.navigationBars,
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { viewModel.setSettingsOpen(true) }
                                            .padding(vertical = 2.dp, horizontal = 2.dp)
                                    ) {
                                        Text(
                                            text = strings.brand,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (uiState.status == ConnectionStatus.CONNECTED) {
                                            Spacer(Modifier.width(8.dp))
                                            Surface(
                                                color = WaveLinkColors.EmeraldOnline.copy(alpha = 0.14f),
                                                shape = CircleShape
                                            ) {
                                                Text(
                                                    text = "${uiState.channelCode} · ${formatDurationSeconds(uiState.callDurationSeconds)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = WaveLinkColors.EmeraldDark,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        val avatarBmp = remember(uiState.avatarBase64) {
                                            uiState.avatarBase64?.let { b64 ->
                                                runCatching {
                                                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                                }.getOrNull()
                                            }
                                        }
                                        if (avatarBmp != null) {
                                            Spacer(Modifier.width(8.dp))
                                            Image(
                                                bitmap = avatarBmp.asImageBitmap(),
                                                contentDescription = "Operator Avatar",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = WaveLinkColors.Slate900,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { viewModel.setScreenLocked(true) }
                                                .minimumInteractiveComponentSize()
                                                .testTag("lock_screen_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Lock,
                                                    contentDescription = strings.screenLock,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = strings.screenLock,
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { viewModel.setSettingsOpen(true) },
                                            modifier = Modifier.testTag("open_settings_button")
                                        ) {
                                            Icon(
                                                Icons.Default.Settings,
                                                contentDescription = strings.accountTitle,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    },
                    bottomBar = {
                        if (!isWide) {
                            Column {
                                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    val navColors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = WaveLinkColors.OrangePrimary,
                                        selectedTextColor = WaveLinkColors.OrangePrimary,
                                        indicatorColor = Color.Transparent,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    NavigationBarItem(
                                        selected = uiState.activeTab == AppTab.RADIO,
                                        onClick = { viewModel.selectTab(AppTab.RADIO) },
                                        icon = { Icon(Icons.Default.Radio, contentDescription = strings.tabRadio) },
                                        label = { Text(strings.tabRadio, fontWeight = if (uiState.activeTab == AppTab.RADIO) FontWeight.Bold else FontWeight.Medium) },
                                        colors = navColors,
                                        modifier = Modifier.testTag("nav_tab_radio")
                                    )
                                    NavigationBarItem(
                                        selected = uiState.activeTab == AppTab.HISTORY,
                                        onClick = { viewModel.selectTab(AppTab.HISTORY) },
                                        icon = { Icon(Icons.Default.History, contentDescription = strings.tabHistory) },
                                        label = { Text(strings.tabHistory, fontWeight = if (uiState.activeTab == AppTab.HISTORY) FontWeight.Bold else FontWeight.Medium) },
                                        colors = navColors,
                                        modifier = Modifier.testTag("nav_tab_history")
                                    )
                                    NavigationBarItem(
                                        selected = uiState.activeTab == AppTab.LANGUAGE,
                                        onClick = { viewModel.selectTab(AppTab.LANGUAGE) },
                                        icon = { Icon(Icons.Default.Language, contentDescription = strings.tabLanguage) },
                                        label = { Text(strings.tabLanguage, fontWeight = if (uiState.activeTab == AppTab.LANGUAGE) FontWeight.Bold else FontWeight.Medium) },
                                        colors = navColors,
                                        modifier = Modifier.testTag("nav_tab_language")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isWide) {
                            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                NavigationRailItem(
                                    selected = uiState.activeTab == AppTab.RADIO,
                                    onClick = { viewModel.selectTab(AppTab.RADIO) },
                                    icon = { Icon(Icons.Default.Radio, contentDescription = strings.tabRadio) },
                                    label = { Text(strings.tabRadio) }
                                )
                                NavigationRailItem(
                                    selected = uiState.activeTab == AppTab.HISTORY,
                                    onClick = { viewModel.selectTab(AppTab.HISTORY) },
                                    icon = { Icon(Icons.Default.History, contentDescription = strings.tabHistory) },
                                    label = { Text(strings.tabHistory) }
                                )
                                NavigationRailItem(
                                    selected = uiState.activeTab == AppTab.LANGUAGE,
                                    onClick = { viewModel.selectTab(AppTab.LANGUAGE) },
                                    icon = { Icon(Icons.Default.Language, contentDescription = strings.tabLanguage) },
                                    label = { Text(strings.tabLanguage) }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = 680.dp)
                                    .fillMaxWidth()
                            ) {
                                // Incoming Call Ring Banner
                                AnimatedVisibility(visible = uiState.incomingCallInvite != null) {
                                    uiState.incomingCallInvite?.let { inv ->
                                        Surface(
                                            color = WaveLinkColors.EmeraldDark,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Color.White)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        "${strings.radarIncomingTitle} ${inv.fromName}",
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    OutlinedButton(
                                                        onClick = { viewModel.declineIncomingInvite() }
                                                    ) {
                                                        Text(strings.radarIncomingDecline, color = Color.White)
                                                    }
                                                    Button(
                                                        onClick = { viewModel.acceptIncomingInvite() },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = WaveLinkColors.EmeraldDark)
                                                    ) {
                                                        Text(strings.radarIncomingAccept, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // SOS Banner
                                AnimatedVisibility(visible = uiState.sosAlertFrom != null) {
                                    uiState.sosAlertFrom?.let { sender ->
                                        Surface(color = WaveLinkColors.RedSos, modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("${strings.sosBanner} $sender", color = Color.White, fontWeight = FontWeight.Bold)
                                                }
                                                TextButton(onClick = { viewModel.dismissSosBanner() }) {
                                                    Text(strings.closeLabel, color = Color.White)
                                                }
                                            }
                                        }
                                    }
                                }

                                // Main Tab Content
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    when (uiState.activeTab) {
                                        AppTab.RADIO -> RadioTransceiverScreen(
                                            strings = strings,
                                            uiState = uiState,
                                            spectrum = spectrum,
                                            onSelectMode = viewModel::setMode,
                                            onSelectHotspotSubTab = viewModel::setHotspotSubTab,
                                            onChannelChange = viewModel::setChannelCode,
                                            onPasscodeChange = viewModel::setPasscode,
                                            onCheckInternet = viewModel::checkConnectivityNow,
                                            onRefreshRadar = viewModel::refreshOnlineRadar,
                                            onInviteRadarPeer = { peer ->
                                                viewModel.sendCallRingInvite(
                                                    peer = peer,
                                                    channelCode = uiState.channelCode,
                                                    passcode = uiState.passcode,
                                                    mode = uiState.mode
                                                )
                                            },
                                            onConnect = {
                                                onRequestMediaPermissions {
                                                    viewModel.connectChannel()
                                                }
                                            },
                                            onDisconnect = { viewModel.disconnect() },
                                            onOpenWifiSettings = onOpenWifiSettings,
                                            onPairAndConnect = { peer, pass ->
                                                onRequestMediaPermissions {
                                                    viewModel.pairAndConnectRadarPeer(peer, pass)
                                                }
                                            },
                                            onReconnectTrusted = { contact ->
                                                onRequestMediaPermissions {
                                                    viewModel.reconnectTrustedContact(contact)
                                                }
                                            },
                                            onRemoveTrusted = viewModel::removeTrustedContact,
                                            onGenerateHostPairing = viewModel::generateHostPairingCode,
                                            onApplyPairingCode = viewModel::applyPairingCodeAndConnect,
                                            onOpenQrScanner = {
                                                onRequestMediaPermissions {
                                                    cameraDialogMode = CameraDialogMode.QR_SCANNER
                                                }
                                            },
                                            onStartTalking = {
                                                onRequestMediaPermissions { viewModel.startTalking() }
                                            },
                                            onStopTalking = viewModel::stopTalking,
                                            onToggleOpenMic = { enabled ->
                                                onRequestMediaPermissions { viewModel.setOpenMic(enabled) }
                                            },
                                            onToggleVideoCall = { enabled ->
                                                onRequestMediaPermissions { viewModel.toggleVideoCall(enabled) }
                                            },
                                            onSendLiveVideoFrame = viewModel::sendLiveVideoFrame,
                                            onSelectLens = { lm ->
                                                viewModel.updateCameraSettings { it.copy(lensMode = lm) }
                                            },
                                            onTargetPeerChange = viewModel::setTargetPeerId,
                                            onOpenCameraModal = {
                                                onRequestMediaPermissions {
                                                    cameraDialogMode = CameraDialogMode.MEDIA_CAPTURE
                                                }
                                            },
                                            onPickPhoto = onPickGalleryPhoto,
                                            onPickVideo = onPickGalleryVideo,
                                            onPickMusicOrFile = onPickMusicOrFile,
                                            onCancelUpload = viewModel::cancelUpload,
                                            onSendText = viewModel::sendTextMessage,
                                            onTypingPreview = viewModel::notifyTypingPreview,
                                            onSendStatus = viewModel::sendQuickStatus,
                                            onAddCustomStatus = viewModel::addCustomStatus,
                                            onRemoveCustomStatus = viewModel::removeCustomStatus,
                                            onSendSos = viewModel::sendSosAlert,
                                            onDownloadMedia = { msg ->
                                                viewModel.saveMessageMediaToDownloads(msg, strings.downloadedToast)
                                            },
                                            onToggleTorch = viewModel::toggleTorch,
                                            onTorchBrightness = viewModel::setTorchBrightness,
                                            onTorchPattern = viewModel::setTorchPattern,
                                            onTorchManualHold = viewModel::setManualFlashHold,
                                            onSpeakerGainChange = { g -> viewModel.updateAudioSettings { it.copy(speakerGain = g) } },
                                            onAudioQualityChange = { q -> viewModel.updateAudioSettings { it.copy(audioQuality = q) } },
                                            onWindFilterChange = { w -> viewModel.updateAudioSettings { it.copy(noiseSuppression = w) } }
                                        )
                                        AppTab.HISTORY -> HistoryScreen(
                                            strings = strings,
                                            history = uiState.callHistory,
                                            trustedContacts = uiState.trustedContacts,
                                            onClearHistory = viewModel::clearHistory,
                                            onReconnectTrusted = { contact ->
                                                viewModel.selectTab(AppTab.RADIO)
                                                viewModel.reconnectTrustedContact(contact)
                                            }
                                        )
                                        AppTab.LANGUAGE -> LanguageScreen(
                                            strings = strings,
                                            currentLanguage = uiState.language,
                                            onSelectLanguage = viewModel::setLanguage
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Toast Notification
                uiState.toastMessage?.let { msg ->
                    Surface(
                        color = WaveLinkColors.Slate900,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 84.dp)
                            .clickable { viewModel.dismissToast() }
                    ) {
                        Text(
                            text = msg,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }

                // Pocket / Tower Screen Lock Overlay
                if (uiState.screenLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.94f))
                            .clickable(enabled = true) {},
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = strings.screenLock, tint = WaveLinkColors.AmberSignal, modifier = Modifier.size(56.dp))
                            Text(strings.screenLock, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(strings.unlockPrompt, color = WaveLinkColors.Slate400, textAlign = TextAlign.Center)
                            Button(
                                onClick = { viewModel.setScreenLocked(false) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("unlock_screen_button")
                            ) {
                                Icon(Icons.Default.LockOpen, contentDescription = strings.unlockScreen)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.unlockScreen)
                            }
                        }
                    }
                }

                // Settings Modal
                if (uiState.settingsOpen) {
                    SettingsDialog(
                        strings = strings,
                        uiState = uiState,
                        onDismiss = { viewModel.setSettingsOpen(false) },
                        onDeviceNameChange = viewModel::setDeviceName,
                        onPickAvatar = onPickAvatar,
                        onRemoveAvatar = viewModel::removeAvatar,
                        onThemeModeChange = viewModel::setThemeMode,
                        onThemeScheduleChange = viewModel::setThemeSchedule,
                        onUpdateAudio = viewModel::updateAudioSettings,
                        onUpdateCamera = viewModel::updateCameraSettings,
                        onSaveServerUrl = viewModel::saveCustomServerUrl,
                        onAuthenticate = viewModel::authenticate,
                        onSignOut = viewModel::signOut
                    )
                }

                // CameraX / QR Scanner Dialog
                cameraDialogMode?.let { mode ->
                    CameraDialog(
                        mode = mode,
                        strings = strings,
                        cameraSettings = uiState.cameraSettings,
                        onUpdateCameraSettings = viewModel::updateCameraSettings,
                        onSendPhoto = { bytes, caption ->
                            viewModel.sendMediaBytes(bytes, com.example.data.model.MessageKind.IMAGE, "image/jpeg", "photo.jpg", caption)
                            viewModel.showToast(strings.photoSent)
                        },
                        onSendVideoFile = { bytes, fileName, caption ->
                            viewModel.sendMediaBytes(bytes, com.example.data.model.MessageKind.VIDEO, "video/mp4", fileName, caption)
                        },
                        onPickGalleryPhoto = onPickGalleryPhoto,
                        onPickGalleryVideo = onPickGalleryVideo,
                        onQrScanned = { code ->
                            val ok = viewModel.applyPairingCodeAndConnect(code)
                            if (ok) cameraDialogMode = null
                        },
                        onDismiss = { cameraDialogMode = null }
                    )
                }
            }
        }
    }
}
