package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AudioSettings
import com.example.data.model.CameraResolutionPreset
import com.example.data.model.CameraSettings
import com.example.data.model.ThemeMode
import com.example.i18n.AppStrings
import com.example.ui.theme.WaveLinkColors
import com.example.ui.viewmodel.IntercomUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    strings: AppStrings,
    uiState: IntercomUiState,
    onDismiss: () -> Unit,
    onDeviceNameChange: (String) -> Unit,
    onPickAvatar: () -> Unit,
    onRemoveAvatar: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onThemeScheduleChange: (String, String) -> Unit,
    onUpdateAudio: ((AudioSettings) -> AudioSettings) -> Unit,
    onUpdateCamera: ((CameraSettings) -> CameraSettings) -> Unit,
    onSaveServerUrl: (String) -> Unit,
    onAuthenticate: (isRegister: Boolean, username: String, password: String) -> Unit,
    onSignOut: () -> Unit
) {
    var serverUrlDraft by remember(uiState.customServerUrl) { mutableStateOf(uiState.customServerUrl) }
    var lightStartDraft by remember(uiState.themeConfig.lightStart) { mutableStateOf(uiState.themeConfig.lightStart) }
    var darkStartDraft by remember(uiState.themeConfig.darkStart) { mutableStateOf(uiState.themeConfig.darkStart) }
    var authIsRegister by remember { mutableStateOf(false) }
    var authUserDraft by remember { mutableStateOf("") }
    var authPassDraft by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.accountTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("settings_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = strings.closeLabel)
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Profile Avatar & Device Name
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(strings.avatarTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                val avatarBmp = remember(uiState.avatarBase64) {
                                    uiState.avatarBase64?.let { b64 ->
                                        runCatching {
                                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        }.getOrNull()
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (avatarBmp != null) {
                                        Image(
                                            bitmap = avatarBmp.asImageBitmap(),
                                            contentDescription = "Avatar",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(28.dp))
                                    }
                                }
                                OutlinedButton(
                                    onClick = onPickAvatar,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(strings.avatarUploadBtn)
                                }
                                if (uiState.avatarBase64 != null) {
                                    OutlinedButton(
                                        onClick = onRemoveAvatar,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text(strings.avatarRemoveBtn)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = uiState.deviceName,
                                onValueChange = onDeviceNameChange,
                                label = { Text(strings.deviceName) },
                                placeholder = { Text(strings.devicePlaceholder) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = waveLinkInputColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_device_name_input")
                            )
                        }
                    }

                    // Audio DSP Settings (Screenshot 1000401039 exact match: Orange square checkboxes + Orange slider)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.VolumeUp,
                                    contentDescription = null,
                                    tint = WaveLinkColors.OrangePrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(strings.audioTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            OrangeCheckboxRow(strings.noiseSuppression, uiState.audioSettings.noiseSuppression) { v ->
                                onUpdateAudio { it.copy(noiseSuppression = v) }
                            }
                            OrangeCheckboxRow(strings.echoCancellation, uiState.audioSettings.echoCancellation) { v ->
                                onUpdateAudio { it.copy(echoCancellation = v) }
                            }
                            OrangeCheckboxRow(strings.autoGain, uiState.audioSettings.autoGainControl) { v ->
                                onUpdateAudio { it.copy(autoGainControl = v) }
                            }
                            OrangeCheckboxRow(strings.rogerBeep, uiState.audioSettings.rogerBeep) { v ->
                                onUpdateAudio { it.copy(rogerBeep = v) }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.speakerBoost, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${(uiState.audioSettings.speakerGain * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = uiState.audioSettings.speakerGain,
                                onValueChange = { g -> onUpdateAudio { it.copy(speakerGain = g) } },
                                valueRange = 0.3f..3.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = WaveLinkColors.OrangePrimary,
                                    activeTrackColor = WaveLinkColors.OrangePrimary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        }
                    }

                    // Operator Account (Screenshot 1000401039 exact match)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Security,
                                    contentDescription = null,
                                    tint = WaveLinkColors.OrangePrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(strings.accountTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(strings.accountDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                            if (uiState.authUser != null) {
                                Text("${strings.signedInAs} ${uiState.authUser.username}", fontWeight = FontWeight.Bold)
                                OutlinedButton(
                                    onClick = onSignOut,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(strings.signOutBtn)
                                }
                            } else {
                                // Segmented pill switcher (ورود | ثبت‌نام)
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            color = if (!authIsRegister) MaterialTheme.colorScheme.surface else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { authIsRegister = false }
                                        ) {
                                            Text(
                                                text = strings.loginTab,
                                                textAlign = TextAlign.Center,
                                                fontWeight = if (!authIsRegister) FontWeight.Bold else FontWeight.Medium,
                                                color = if (!authIsRegister) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(vertical = 10.dp)
                                            )
                                        }
                                        Surface(
                                            color = if (authIsRegister) MaterialTheme.colorScheme.surface else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { authIsRegister = true }
                                        ) {
                                            Text(
                                                text = strings.registerTab,
                                                textAlign = TextAlign.Center,
                                                fontWeight = if (authIsRegister) FontWeight.Bold else FontWeight.Medium,
                                                color = if (authIsRegister) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(vertical = 10.dp)
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = authUserDraft,
                                    onValueChange = { authUserDraft = it },
                                    placeholder = { Text(strings.username) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = waveLinkInputColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = authPassDraft,
                                    onValueChange = { authPassDraft = it },
                                    placeholder = { Text(strings.password) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = waveLinkInputColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = { onAuthenticate(authIsRegister, authUserDraft, authPassDraft) },
                                    enabled = !uiState.authBusy && uiState.customServerUrl.isNotBlank(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = WaveLinkColors.Slate900,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                ) {
                                    Text(if (authIsRegister) strings.signUpBtn else strings.signInBtn, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Theme & Schedule
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(strings.themeSectionTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val modes = listOf(
                                    ThemeMode.LIGHT to strings.themeLightMode,
                                    ThemeMode.DARK to strings.themeDarkMode,
                                    ThemeMode.SYSTEM to strings.themeSystemMode,
                                    ThemeMode.SCHEDULE to strings.themeScheduleMode
                                )
                                modes.forEach { (m, label) ->
                                    FilterChip(
                                        selected = uiState.themeConfig.mode == m,
                                        onClick = { onThemeModeChange(m) },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = WaveLinkColors.OrangePrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                            if (uiState.themeConfig.mode == ThemeMode.SCHEDULE) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = lightStartDraft,
                                        onValueChange = {
                                            lightStartDraft = it
                                            onThemeScheduleChange(it, darkStartDraft)
                                        },
                                        label = { Text(strings.themeLightStartLabel) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = waveLinkInputColors(),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = darkStartDraft,
                                        onValueChange = {
                                            darkStartDraft = it
                                            onThemeScheduleChange(lightStartDraft, it)
                                        },
                                        label = { Text(strings.themeDarkStartLabel) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = waveLinkInputColors(),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Camera Resolution Defaults
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(strings.cameraLensTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CameraResolutionPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = uiState.cameraSettings.resolutionPreset == preset,
                                        onClick = { onUpdateCamera { it.copy(resolutionPreset = preset) } },
                                        label = { Text(preset.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = WaveLinkColors.OrangePrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Server URL
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(strings.serverUrlLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(strings.serverUrlHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedTextField(
                                value = serverUrlDraft,
                                onValueChange = { serverUrlDraft = it },
                                placeholder = { Text("https://your-server-address") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = waveLinkInputColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onSaveServerUrl(serverUrlDraft) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WaveLinkColors.Slate900,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(if (uiState.serverUrlSavedToast) strings.serverUrlSaved else strings.serverUrlSave, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun OrangeCheckboxRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked) WaveLinkColors.OrangePrimary else MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    width = 1.5.dp,
                    color = if (checked) WaveLinkColors.OrangePrimary else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(6.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
