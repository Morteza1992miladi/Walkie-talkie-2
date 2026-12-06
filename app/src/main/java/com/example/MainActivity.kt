package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.data.model.MessageKind
import com.example.media.TorchAndCameraHelper
import com.example.ui.WaveLinkApp
import com.example.ui.viewmodel.IntercomViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: IntercomViewModel by viewModels()
    private var pendingPermissionCallback: (() -> Unit)? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.RECORD_AUDIO] == true ||
            results[Manifest.permission.CAMERA] == true
        ) {
            pendingPermissionCallback?.invoke()
        } else {
            pendingPermissionCallback?.invoke()
        }
        pendingPermissionCallback = null
    }

    private val avatarPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.setAvatarFromUri(it) }
    }

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { sendPickedImage(it) }
    }

    private val videoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { sendPickedBinary(it, MessageKind.VIDEO, "video/mp4", "video.mp4") }
    }

    private val docPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { sendPickedBinary(it, MessageKind.AUDIO_FILE, "application/octet-stream", "attachment") }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            WaveLinkApp(
                viewModel = viewModel,
                onRequestMediaPermissions = { onProceed ->
                    ensureRuntimePermissions(onProceed)
                },
                onPickAvatar = {
                    avatarPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onPickGalleryPhoto = {
                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onPickGalleryVideo = {
                    videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                },
                onPickMusicOrFile = {
                    docPickerLauncher.launch(arrayOf("audio/*", "*/*"))
                },
                onOpenWifiSettings = {
                    openSystemWifiSettings()
                }
            )
        }
    }

    private fun ensureRuntimePermissions(onProceed: () -> Unit) {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.CAMERA)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isEmpty()) {
            onProceed()
        } else {
            pendingPermissionCallback = onProceed
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun sendPickedImage(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            val bytes = TorchAndCameraHelper.compressUriImageToJpegBytes(this@MainActivity, uri) ?: return@launch
            val name = resolveDisplayName(uri) ?: "photo.jpg"
            viewModel.sendMediaBytes(bytes, MessageKind.IMAGE, "image/jpeg", name)
        }
    }

    private fun sendPickedBinary(uri: Uri, kind: MessageKind, fallbackMime: String, fallbackName: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val mime = contentResolver.getType(uri) ?: fallbackMime
            val name = resolveDisplayName(uri) ?: fallbackName
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
            viewModel.sendMediaBytes(bytes, kind, mime, name)
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun openSystemWifiSettings() {
        val panelIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        runCatching { startActivity(panelIntent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        }
    }
}
