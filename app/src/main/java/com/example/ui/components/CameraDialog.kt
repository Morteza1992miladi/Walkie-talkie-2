package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.MotionEvent
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.CameraResolutionPreset
import com.example.data.model.CameraSettings
import com.example.data.model.FlashMode
import com.example.data.model.LensMode
import com.example.i18n.AppStrings
import com.example.media.TorchAndCameraHelper
import com.example.ui.theme.WaveLinkColors
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.io.File
import java.util.concurrent.Executors

enum class CameraDialogMode {
    MEDIA_CAPTURE,
    QR_SCANNER
}

@Composable
fun CameraDialog(
    mode: CameraDialogMode,
    strings: AppStrings,
    cameraSettings: CameraSettings,
    onUpdateCameraSettings: ((CameraSettings) -> CameraSettings) -> Unit,
    onSendPhoto: (jpegBytes: ByteArray, caption: String) -> Unit,
    onSendVideoFile: (videoBytes: ByteArray, fileName: String, caption: String) -> Unit,
    onPickGalleryPhoto: () -> Unit,
    onPickGalleryVideo: () -> Unit,
    onQrScanned: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }

    var useFrontCamera by remember { mutableStateOf(false) }
    var capturedJpeg by remember { mutableStateOf<ByteArray?>(null) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var caption by remember { mutableStateOf("") }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var activeZoom by remember { mutableFloatStateOf(cameraSettings.zoomLevel) }
    var isRecording by remember { mutableStateOf(false) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCaptureRef by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
            executor.shutdown()
        }
    }

    LaunchedEffect(activeZoom, cameraSettings.flashMode, cameraRef) {
        val cam = cameraRef ?: return@LaunchedEffect
        val zRange = cam.cameraInfo.zoomState.value
        if (zRange != null) {
            val targetZoom = when (cameraSettings.lensMode) {
                LensMode.WIDE -> zRange.minZoomRatio
                LensMode.STANDARD -> activeZoom.coerceIn(zRange.minZoomRatio, zRange.maxZoomRatio)
                LensMode.MACRO -> activeZoom.coerceIn(maxOf(1.5f, zRange.minZoomRatio), zRange.maxZoomRatio)
            }
            cam.cameraControl.setZoomRatio(targetZoom)
        }
        cam.cameraControl.enableTorch(cameraSettings.flashMode == FlashMode.ALWAYS_ON)
        imageCaptureRef?.flashMode = when (cameraSettings.flashMode) {
            FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
            FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
            FlashMode.ON_CAPTURE, FlashMode.ALWAYS_ON -> ImageCapture.FLASH_MODE_ON
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = WaveLinkColors.Slate950
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(WaveLinkColors.Slate900)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (mode == CameraDialogMode.QR_SCANNER) strings.scanQrBtn else strings.liveCamera,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Row {
                        if (mode == CameraDialogMode.MEDIA_CAPTURE && capturedJpeg == null) {
                            IconButton(
                                onClick = { useFrontCamera = !useFrontCamera },
                                modifier = Modifier.testTag("camera_flip_button")
                            ) {
                                Icon(Icons.Default.Cameraswitch, contentDescription = strings.switchCamera, tint = Color.White)
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("camera_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = Color.White)
                        }
                    }
                }

                // Viewport (Camera Preview or Captured Image)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black)
                ) {
                    val previewBmp = capturedBitmap
                    if (previewBmp != null && capturedJpeg != null) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "Captured preview",
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).also { pv ->
                                    previewViewRef = pv
                                    pv.setOnTouchListener { view, event ->
                                        if (event.action == MotionEvent.ACTION_UP) {
                                            focusPoint = Offset(event.x, event.y)
                                            val factory = pv.meteringPointFactory
                                            val point = factory.createPoint(event.x, event.y)
                                            cameraRef?.cameraControl?.startFocusAndMetering(
                                                FocusMeteringAction.Builder(point).build()
                                            )
                                            view.performClick()
                                        }
                                        true
                                    }
                                }
                            },
                            update = { pv ->
                                val providerFuture = ProcessCameraProvider.getInstance(context)
                                providerFuture.addListener({
                                    val provider = runCatching { providerFuture.get() }.getOrNull() ?: return@addListener
                                    val selector = if (useFrontCamera) {
                                        CameraSelector.DEFAULT_FRONT_CAMERA
                                    } else {
                                        CameraSelector.DEFAULT_BACK_CAMERA
                                    }
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = pv.surfaceProvider
                                    }
                                    val imgCapture = ImageCapture.Builder()
                                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                                        .build()
                                    imageCaptureRef = imgCapture

                                    val quality = when (cameraSettings.resolutionPreset) {
                                        CameraResolutionPreset.UHD_4K -> Quality.UHD
                                        CameraResolutionPreset.FHD_1080 -> Quality.FHD
                                        else -> Quality.HD
                                    }
                                    val recorder = Recorder.Builder()
                                        .setQualitySelector(QualitySelector.from(quality))
                                        .build()
                                    val vidCapture = VideoCapture.withOutput(recorder)
                                    videoCaptureRef = vidCapture

                                    provider.unbindAll()
                                    if (mode == CameraDialogMode.QR_SCANNER) {
                                        val analyzer = ImageAnalysis.Builder()
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()
                                        val reader = MultiFormatReader()
                                        analyzer.setAnalyzer(executor) { image ->
                                            decodeQrFromProxy(reader, image)?.let { decoded ->
                                                ContextCompat.getMainExecutor(context).execute {
                                                    onQrScanned(decoded)
                                                }
                                            }
                                            image.close()
                                        }
                                        cameraRef = runCatching {
                                            provider.bindToLifecycle(lifecycleOwner, selector, preview, analyzer)
                                        }.getOrNull()
                                    } else {
                                        cameraRef = runCatching {
                                            provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCapture, vidCapture)
                                        }.getOrNull()
                                    }
                                }, ContextCompat.getMainExecutor(context))
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        focusPoint?.let { pt ->
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    color = WaveLinkColors.AmberSignal,
                                    radius = 42f,
                                    center = pt,
                                    style = Stroke(width = 3f)
                                )
                            }
                        }

                        if (mode == CameraDialogMode.MEDIA_CAPTURE) {
                            OutlinedButton(
                                onClick = {
                                    val pv = previewViewRef ?: return@OutlinedButton
                                    val pt = pv.meteringPointFactory.createPoint(pv.width / 2f, pv.height / 2f)
                                    cameraRef?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(pt).build())
                                    focusPoint = Offset(pv.width / 2f, pv.height / 2f)
                                },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 10.dp)
                            ) {
                                Icon(Icons.Default.CenterFocusStrong, contentDescription = strings.focusCenterBtn, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.focusCenterBtn, color = Color.White)
                            }
                        }
                    }
                }

                // Bottom Controls
                if (mode == CameraDialogMode.MEDIA_CAPTURE) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WaveLinkColors.Slate900)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (capturedJpeg != null) {
                            OutlinedTextField(
                                value = caption,
                                onValueChange = { caption = it },
                                placeholder = { Text(strings.captionPlaceholder) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        capturedJpeg = null
                                        capturedBitmap = null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Text(strings.retake, color = Color.White)
                                }
                                Button(
                                    onClick = {
                                        val data = capturedJpeg ?: return@Button
                                        onSendPhoto(data, caption)
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("send_captured_photo_button")
                                ) {
                                    Icon(Icons.Default.Send, contentDescription = strings.sendPhoto, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.sendPhoto)
                                }
                            }
                        } else {
                            // Lens & Flash Chips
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
                                        selected = cameraSettings.lensMode == lm,
                                        onClick = {
                                            activeZoom = when (lm) {
                                                LensMode.WIDE -> 0.6f
                                                LensMode.STANDARD -> 1.0f
                                                LensMode.MACRO -> 2.5f
                                            }
                                            onUpdateCameraSettings { it.copy(lensMode = lm, zoomLevel = activeZoom) }
                                        },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Flash + Resolution row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.FlashOn, contentDescription = strings.flashModeTitle, tint = WaveLinkColors.AmberSignal, modifier = Modifier.size(18.dp))
                                FlashMode.entries.forEach { fm ->
                                    val label = when (fm) {
                                        FlashMode.OFF -> strings.flashOff
                                        FlashMode.AUTO -> strings.flashAuto
                                        FlashMode.ON_CAPTURE -> strings.flashOnCapture
                                        FlashMode.ALWAYS_ON -> strings.flashAlwaysOn
                                    }
                                    FilterChip(
                                        selected = cameraSettings.flashMode == fm,
                                        onClick = { onUpdateCameraSettings { it.copy(flashMode = fm) } },
                                        label = { Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                                    )
                                }
                            }

                            // Zoom Slider
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${strings.cameraZoomLabel} ${String.format("%.1fx", activeZoom)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.width(120.dp)
                                )
                                Slider(
                                    value = activeZoom.coerceIn(1f, 6f),
                                    onValueChange = { z ->
                                        activeZoom = z
                                        onUpdateCameraSettings { it.copy(zoomLevel = z) }
                                    },
                                    valueRange = 1f..6f,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Primary Capture / Video Record / Gallery Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onPickGalleryPhoto()
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = strings.uploadPhoto, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.uploadPhoto, color = Color.White)
                                }

                                Button(
                                    onClick = {
                                        val ic = imageCaptureRef ?: return@Button
                                        val tempFile = File.createTempFile("wl_snap_", ".jpg", context.cacheDir)
                                        val output = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                                        ic.takePicture(
                                            output,
                                            ContextCompat.getMainExecutor(context),
                                            object : ImageCapture.OnImageSavedCallback {
                                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                                    val raw = runCatching { tempFile.readBytes() }.getOrNull()
                                                    tempFile.delete()
                                                    if (raw != null) {
                                                        val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size)
                                                        if (bmp != null) {
                                                            val maxDim = when (cameraSettings.resolutionPreset) {
                                                                CameraResolutionPreset.UHD_4K -> 3840
                                                                CameraResolutionPreset.FHD_1080 -> 1920
                                                                CameraResolutionPreset.HD_720 -> 1280
                                                                CameraResolutionPreset.AUTO -> 2560
                                                            }
                                                            capturedJpeg = TorchAndCameraHelper.compressBitmapToJpegBytes(bmp, maxDim, 90)
                                                            capturedBitmap = bmp
                                                        }
                                                    }
                                                }

                                                override fun onError(exception: ImageCaptureException) {}
                                            }
                                        )
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = WaveLinkColors.OrangeBright),
                                    modifier = Modifier
                                        .size(62.dp)
                                        .testTag("snap_photo_button")
                                ) {
                                    Icon(Icons.Default.PhotoCamera, contentDescription = strings.captureSend, tint = Color.White)
                                }

                                Button(
                                    onClick = {
                                        if (isRecording) {
                                            activeRecording?.stop()
                                            isRecording = false
                                        } else {
                                            val vc = videoCaptureRef ?: return@Button
                                            val vidFile = File.createTempFile("wl_vid_", ".mp4", context.cacheDir)
                                            val outOpts = FileOutputOptions.Builder(vidFile).build()
                                            isRecording = true
                                            activeRecording = vc.output.prepareRecording(context, outOpts)
                                                .start(ContextCompat.getMainExecutor(context)) { event ->
                                                    if (event is VideoRecordEvent.Finalize) {
                                                        isRecording = false
                                                        if (!event.hasError()) {
                                                            val bytes = runCatching { vidFile.readBytes() }.getOrNull()
                                                            vidFile.delete()
                                                            if (bytes != null) {
                                                                onSendVideoFile(bytes, "wavelink_video.mp4", caption)
                                                                onDismiss()
                                                            }
                                                        } else {
                                                            vidFile.delete()
                                                        }
                                                    }
                                                }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isRecording) WaveLinkColors.RedSos else WaveLinkColors.Slate700
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        if (isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                                        contentDescription = if (isRecording) strings.stopVideoBtn else strings.recordVideoBtn,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isRecording) strings.stopVideoBtn else strings.recordVideoBtn, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun decodeQrFromProxy(reader: MultiFormatReader, image: ImageProxy): String? {
    val plane = image.planes.firstOrNull() ?: return null
    val buffer = plane.buffer
    val data = ByteArray(buffer.remaining())
    buffer.get(data)
    return runCatching {
        val source = PlanarYUVLuminanceSource(
            data,
            image.width,
            image.height,
            0,
            0,
            image.width,
            image.height,
            false
        )
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decode(bitmap).text
    }.getOrNull()
}
