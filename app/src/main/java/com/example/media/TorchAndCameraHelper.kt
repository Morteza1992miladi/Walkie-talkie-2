package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import com.example.data.model.LensMode
import com.example.data.model.RearCameraSensor
import com.example.data.model.TorchPattern
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class TorchAndCameraHelper(private val context: Context) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var patternJob: Job? = null

    private val _torchActive = MutableStateFlow(false)
    val torchActive: StateFlow<Boolean> = _torchActive.asStateFlow()

    private val _torchSupported = MutableStateFlow(false)
    val torchSupported: StateFlow<Boolean> = _torchSupported.asStateFlow()

    private var cachedTorchCameraId: String? = null

    init {
        refreshTorchSupport()
    }

    fun refreshTorchSupport(): String? {
        return runCatching {
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                val flashAvailable = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                if (facing == CameraCharacteristics.LENS_FACING_BACK && flashAvailable) {
                    cachedTorchCameraId = id
                    _torchSupported.value = true
                    return@runCatching id
                }
            }
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                if (chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) {
                    cachedTorchCameraId = id
                    _torchSupported.value = true
                    return@runCatching id
                }
            }
            _torchSupported.value = false
            null
        }.getOrNull()
    }

    fun setHardwareTorch(enabled: Boolean, brightnessPercent: Int = 100): Boolean {
        val camId = cachedTorchCameraId ?: refreshTorchSupport() ?: return false
        return runCatching {
            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val chars = cameraManager.getCameraCharacteristics(camId)
                val maxLevel = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                if (maxLevel > 1) {
                    val level = ((brightnessPercent.coerceIn(5, 100) / 100f) * maxLevel)
                        .roundToInt()
                        .coerceIn(1, maxLevel)
                    cameraManager.turnOnTorchWithStrengthLevel(camId, level)
                } else {
                    cameraManager.setTorchMode(camId, true)
                }
            } else {
                cameraManager.setTorchMode(camId, enabled)
            }
            _torchActive.value = enabled
            true
        }.getOrDefault(false)
    }

    fun startTorchPattern(enabled: Boolean, pattern: TorchPattern, brightnessPercent: Int) {
        patternJob?.cancel()
        if (!enabled) {
            setHardwareTorch(false, 0)
            return
        }
        if (pattern == TorchPattern.STEADY) {
            setHardwareTorch(true, brightnessPercent)
            return
        }
        patternJob = scope.launch {
            while (isActive) {
                when (pattern) {
                    TorchPattern.STEADY -> {
                        setHardwareTorch(true, brightnessPercent)
                        delay(1000)
                    }
                    TorchPattern.SLOW_BLINK -> {
                        setHardwareTorch(true, brightnessPercent)
                        delay(320)
                        setHardwareTorch(false, 0)
                        delay(680)
                    }
                    TorchPattern.CONTINUOUS_BLINK -> {
                        setHardwareTorch(true, brightnessPercent)
                        delay(110)
                        setHardwareTorch(false, 0)
                        delay(110)
                    }
                    TorchPattern.DOUBLE_PAUSE -> {
                        repeat(2) {
                            setHardwareTorch(true, brightnessPercent)
                            delay(130)
                            setHardwareTorch(false, 0)
                            delay(140)
                        }
                        delay(750)
                    }
                    TorchPattern.TRIPLE_PAUSE -> {
                        repeat(3) {
                            setHardwareTorch(true, brightnessPercent)
                            delay(120)
                            setHardwareTorch(false, 0)
                            delay(130)
                        }
                        delay(800)
                    }
                    TorchPattern.SOS -> {
                        // ... --- ...
                        val seq = listOf(
                            150L, 150L, 150L, 150L, 150L, 350L,
                            450L, 150L, 450L, 150L, 450L, 350L,
                            150L, 150L, 150L, 150L, 150L, 900L
                        )
                        var on = true
                        for (dur in seq) {
                            if (!isActive) break
                            setHardwareTorch(on, if (on) brightnessPercent else 0)
                            on = !on
                            delay(dur)
                        }
                    }
                }
            }
        }
    }

    fun stopPatternAndTorch() {
        patternJob?.cancel()
        patternJob = null
        setHardwareTorch(false, 0)
    }

    fun enumerateRearSensors(): List<RearCameraSensor> {
        val list = mutableListOf<RearCameraSensor>()
        runCatching {
            val all = mutableListOf<RearCameraSensor>()
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                if (chars.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_BACK) continue
                val focals = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                val focal = focals?.firstOrNull() ?: 4.0f
                val minFocus = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
                val flash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val zoomRange = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
                } else null
                val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                val largest = streamMap?.getOutputSizes(android.graphics.ImageFormat.JPEG)?.maxByOrNull { it.width * it.height }
                all.add(
                    RearCameraSensor(
                        id = id,
                        label = "Rear $id (${String.format("%.1f", focal)}mm)",
                        focalLength = focal,
                        minFocusDistance = minFocus,
                        maxWidth = largest?.width ?: 1920,
                        maxHeight = largest?.height ?: 1080,
                        minZoom = zoomRange?.lower ?: 1.0f,
                        maxZoom = zoomRange?.upper ?: (chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 4.0f),
                        hasTorch = flash,
                        role = LensMode.STANDARD
                    )
                )
            }
            if (all.isNotEmpty()) {
                val minFocal = all.minOf { it.focalLength }
                val stdSensor = all.filter { it.hasTorch }.maxByOrNull { it.maxWidth * it.maxHeight } ?: all.first()
                all.forEach { s ->
                    val role = when {
                        s.id != stdSensor.id && s.focalLength < minFocal + 0.6f && all.size > 1 -> LensMode.WIDE
                        s.id != stdSensor.id && s.minFocusDistance > 8f -> LensMode.MACRO
                        else -> LensMode.STANDARD
                    }
                    list.add(s.copy(role = role))
                }
            }
        }
        return list
    }

    companion object {
        fun compressBitmapToJpegBytes(bitmap: Bitmap, maxDimension: Int = 1920, quality: Int = 88): ByteArray {
            val scale = min(1f, maxDimension.toFloat() / max(bitmap.width, bitmap.height).toFloat())
            val w = max(1, (bitmap.width * scale).roundToInt())
            val h = max(1, (bitmap.height * scale).roundToInt())
            val scaled = if (w != bitmap.width || h != bitmap.height) {
                Bitmap.createScaledBitmap(bitmap, w, h, true)
            } else bitmap
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(40, 96), out)
            if (scaled !== bitmap) scaled.recycle()
            return out.toByteArray()
        }

        fun compressUriImageToJpegBytes(context: Context, uri: Uri, maxDimension: Int = 1920, quality: Int = 88): ByteArray? {
            return runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
                val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return@runCatching null
                val bytes = compressBitmapToJpegBytes(bmp, maxDimension, quality)
                bmp.recycle()
                bytes
            }.getOrNull()
        }

        fun compressAvatarUriToBase64(context: Context, uri: Uri): String? {
            return runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
                val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return@runCatching null
                val side = min(bmp.width, bmp.height)
                val sx = (bmp.width - side) / 2
                val sy = (bmp.height - side) / 2
                val cropped = Bitmap.createBitmap(bmp, sx, sy, side, side)
                val scaled = Bitmap.createScaledBitmap(cropped, 160, 160, true)
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                bmp.recycle()
                cropped.recycle()
                scaled.recycle()
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }.getOrNull()
        }

        fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
            return runCatching {
                val matrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
                val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
                for (x in 0 until sizePx) {
                    for (y in 0 until sizePx) {
                        bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                    }
                }
                bmp
            }.getOrNull()
        }

        fun saveBytesToDownloads(context: Context, bytes: ByteArray, fileName: String, mimeType: String): Boolean {
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, mimeType)
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/WaveLink")
                    }
                    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: return@runCatching false
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return@runCatching false
                } else {
                    val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "WaveLink")
                    if (!dir.exists()) dir.mkdirs()
                    val file = File(dir, fileName)
                    FileOutputStream(file).use { it.write(bytes) }
                }
                true
            }.getOrDefault(false)
        }
    }
}
