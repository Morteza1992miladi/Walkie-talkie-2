package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.model.AudioSettings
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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class AudioEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var recordJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var autoGain: AutomaticGainControl? = null

    private var audioTrack: AudioTrack? = null
    private var currentTrackSampleRate = 0
    private val trackLock = Any()

    private val _spectrum = MutableStateFlow(List(16) { 0f })
    val spectrum: StateFlow<List<Float>> = _spectrum.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startCapture(
        settings: AudioSettings,
        onPcmFrame: (pcmBytes: ByteArray, sampleRate: Int) -> Unit
    ) {
        stopCapture()
        val sampleRate = settings.audioQuality.sampleRate
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding).coerceAtLeast(2048)
        val frameSamples = (sampleRate / 25).coerceAtLeast(480) // 40ms frames for crisp real-time walkie-talkie
        val frameBytes = frameSamples * 2

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                channelConfig,
                encoding,
                max(minBuf, frameBytes * 4)
            )
        }.getOrNull() ?: return

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return
        }

        audioRecord = recorder
        val sessionId = recorder.audioSessionId
        if (settings.noiseSuppression && NoiseSuppressor.isAvailable()) {
            noiseSuppressor = runCatching {
                NoiseSuppressor.create(sessionId)?.apply { enabled = true }
            }.getOrNull()
        }
        if (settings.echoCancellation && AcousticEchoCanceler.isAvailable()) {
            echoCanceler = runCatching {
                AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
            }.getOrNull()
        }
        if (settings.autoGainControl && AutomaticGainControl.isAvailable()) {
            autoGain = runCatching {
                AutomaticGainControl.create(sessionId)?.apply { enabled = true }
            }.getOrNull()
        }

        recorder.startRecording()
        recordJob = scope.launch {
            val buf = ByteArray(frameBytes)
            while (isActive) {
                val read = recorder.read(buf, 0, buf.size)
                if (read > 0) {
                    val actual = if (read == buf.size) buf.copyOf() else buf.copyOf(read)
                    updateSpectrumFromPcm(actual)
                    onPcmFrame(actual, sampleRate)
                } else {
                    delay(10)
                }
            }
        }
    }

    fun stopCapture() {
        recordJob?.cancel()
        recordJob = null
        runCatching { noiseSuppressor?.release() }
        runCatching { echoCanceler?.release() }
        runCatching { autoGain?.release() }
        noiseSuppressor = null
        echoCanceler = null
        autoGain = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        _spectrum.value = List(16) { 0f }
    }

    fun playRemotePcm(pcmBytes: ByteArray, sampleRate: Int, speakerGain: Float) {
        if (pcmBytes.isEmpty()) return
        scope.launch {
            val boosted = applySoftClippedGain(pcmBytes, speakerGain)
            updateSpectrumFromPcm(boosted)
            synchronized(trackLock) {
                if (audioTrack == null || currentTrackSampleRate != sampleRate) {
                    releaseAudioTrackLocked()
                    currentTrackSampleRate = sampleRate
                    val minBuf = AudioTrack.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    ).coerceAtLeast(2048)
                    val track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setSampleRate(sampleRate)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(max(minBuf, boosted.size * 3))
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                    track.play()
                    audioTrack = track
                }
                runCatching {
                    audioTrack?.write(boosted, 0, boosted.size)
                }
            }
        }
    }

    fun resetSpectrumAfterIdle() {
        _spectrum.value = List(16) { 0f }
    }

    fun release() {
        stopCapture()
        synchronized(trackLock) { releaseAudioTrackLocked() }
    }

    private fun releaseAudioTrackLocked() {
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
        currentTrackSampleRate = 0
    }

    private fun applySoftClippedGain(pcm: ByteArray, gain: Float): ByteArray {
        val g = gain.coerceIn(0.2f, 3.0f)
        if (abs(g - 1.0f) < 0.05f) return pcm
        val out = ByteArray(pcm.size)
        val inBuf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val outBuf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        while (inBuf.hasRemaining()) {
            val s = inBuf.get().toFloat() * g
            val clamped = max(-32767f, min(32767f, s)).toInt().toShort()
            outBuf.put(clamped)
        }
        return out
    }

    private fun updateSpectrumFromPcm(pcm: ByteArray) {
        val count = pcm.size / 2
        if (count <= 0) return
        val shorts = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val bucketSize = max(1, count / 16)
        val bars = MutableList(16) { 0f }
        for (b in 0 until 16) {
            var sum = 0f
            var samples = 0
            val start = b * bucketSize
            val end = min(count, start + bucketSize)
            for (i in start until end) {
                sum += abs(shorts.get(i).toInt()) / 32768f
                samples++
            }
            val level = if (samples > 0) (sum / samples * 4.5f).coerceIn(0.05f, 1f) else 0.05f
            bars[b] = level
        }
        _spectrum.value = bars
    }

    fun playPttStartCue() {
        playToneSequence(listOf(ToneSegment(1180.0, 65, 0.14f)))
    }

    fun playRogerBeep() {
        playToneSequence(
            listOf(
                ToneSegment(1480.0, 55, 0.16f),
                ToneSegment(1920.0, 85, 0.16f)
            )
        )
    }

    fun playSosAlertSound() {
        val segs = mutableListOf<ToneSegment>()
        repeat(3) {
            segs.add(ToneSegment(880.0, 100, 0.25f))
            segs.add(ToneSegment(1320.0, 100, 0.25f))
            segs.add(ToneSegment(0.0, 45, 0f))
        }
        playToneSequence(segs)
    }

    fun playCallInviteRingtone() {
        playToneSequence(
            listOf(
                ToneSegment(660.0, 140, 0.2f),
                ToneSegment(0.0, 20, 0f),
                ToneSegment(880.0, 140, 0.2f),
                ToneSegment(0.0, 20, 0f),
                ToneSegment(1046.0, 180, 0.22f)
            )
        )
    }

    fun vibrateShort(durationMs: Long = 35L) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private data class ToneSegment(val freqHz: Double, val durationMs: Int, val volume: Float)

    private fun playToneSequence(segments: List<ToneSegment>) {
        scope.launch {
            runCatching {
                val sampleRate = 24000
                val totalSamples = segments.sumOf { (sampleRate * it.durationMs) / 1000 }
                if (totalSamples <= 0) return@runCatching
                val pcm = ShortArray(totalSamples)
                var idx = 0
                for (seg in segments) {
                    val segSamples = (sampleRate * seg.durationMs) / 1000
                    for (i in 0 until segSamples) {
                        val env = if (segSamples > 20) {
                            val fadeOut = (segSamples - i).toFloat() / min(segSamples, 120)
                            min(1f, fadeOut)
                        } else 1f
                        val value = if (seg.freqHz <= 0.0) 0.0
                        else sin(2.0 * PI * seg.freqHz * i / sampleRate) * seg.volume * env * 32767.0
                        pcm[idx++] = value.toInt().coerceIn(-32767, 32767).toShort()
                    }
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val totalMs = segments.sumOf { it.durationMs }.toLong()
                delay(totalMs + 120)
                track.stop()
                track.release()
            }
        }
    }
}
