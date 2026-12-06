package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.PeerInfo
import com.example.i18n.AppStrings
import com.example.media.TorchAndCameraHelper
import com.example.ui.theme.WaveLinkColors
import java.util.concurrent.Executors

@Composable
fun LiveVideoCallStage(
    strings: AppStrings,
    localVideoActive: Boolean,
    remoteVideoFrames: Map<String, ByteArray>,
    peers: List<PeerInfo>,
    onSendFrame: (ByteArray) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    var useFront by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = WaveLinkColors.Slate900),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.videoCallTitle, color = Color.White, fontWeight = FontWeight.Bold)
                if (localVideoActive) {
                    IconButton(onClick = { useFront = !useFront }) {
                        Icon(Icons.Default.Cameraswitch, contentDescription = strings.switchCamera, tint = Color.White)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(Color.Black)
            ) {
                val firstRemote = remoteVideoFrames.entries.firstOrNull()
                if (firstRemote != null) {
                    val bmp = remember(firstRemote.value) {
                        BitmapFactory.decodeByteArray(firstRemote.value, 0, firstRemote.value.size)
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Remote video stream",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        val name = peers.firstOrNull { it.peerId == firstRemote.key }?.deviceName ?: firstRemote.key
                        Text(
                            text = name,
                            color = WaveLinkColors.EmeraldOnline,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .background(Color.Black.copy(alpha = 0.6f), MaterialTheme.shapes.small)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Text(
                        text = strings.waitingPeer,
                        color = WaveLinkColors.Slate400,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                // Local PiP Self-View & Frame Streamer
                if (localVideoActive) {
                    AndroidView(
                        factory = { ctx -> PreviewView(ctx) },
                        update = { pv ->
                            val future = ProcessCameraProvider.getInstance(context)
                            future.addListener({
                                val provider = runCatching { future.get() }.getOrNull() ?: return@addListener
                                val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                                val preview = Preview.Builder().build().also { it.surfaceProvider = pv.surfaceProvider }
                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                                    .build()
                                var lastSentTs = 0L
                                analysis.setAnalyzer(executor) { img ->
                                    val now = System.currentTimeMillis()
                                    if (now - lastSentTs >= 180L) {
                                        lastSentTs = now
                                        val plane = img.planes.firstOrNull()
                                        if (plane != null) {
                                            val bmp = Bitmap.createBitmap(img.width, img.height, Bitmap.Config.ARGB_8888)
                                            bmp.copyPixelsFromBuffer(plane.buffer)
                                            val jpg = TorchAndCameraHelper.compressBitmapToJpegBytes(bmp, 480, 62)
                                            bmp.recycle()
                                            onSendFrame(jpg)
                                        }
                                    }
                                    img.close()
                                }
                                provider.unbindAll()
                                runCatching {
                                    provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                                }
                            }, ContextCompat.getMainExecutor(context))
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(width = 96.dp, height = 128.dp)
                            .clip(MaterialTheme.shapes.small)
                    )
                }
            }
        }
    }
}
