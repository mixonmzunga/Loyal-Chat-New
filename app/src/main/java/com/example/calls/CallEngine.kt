package com.example.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.media.audiofx.AcousticEchoCanceler
import android.os.Build
import android.util.Base64
import androidx.camera.core.ImageProxy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.example.backend.supabase.RealtimeBroadcastSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean

class CallAudioController(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var toneGenerator: ToneGenerator? = null
    private var ringbackJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun configureAudioRouting(speakerOn: Boolean, isMuted: Boolean) {
        val am = audioManager ?: return
        runCatching {
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isMicrophoneMute = isMuted
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = am.availableCommunicationDevices
                val targetType = if (speakerOn) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val device = devices.firstOrNull { it.type == targetType }
                if (device != null) {
                    am.setCommunicationDevice(device)
                }
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = speakerOn
            }
        }
    }

    fun startRingbackTone(isIncoming: Boolean) {
        stopTones()
        ringbackJob = scope.launch {
            runCatching {
                val stream = if (isIncoming) AudioManager.STREAM_RING else AudioManager.STREAM_VOICE_CALL
                toneGenerator = ToneGenerator(stream, 60)
                while (isActive) {
                    val tone = if (isIncoming) ToneGenerator.TONE_SUP_RINGTONE else ToneGenerator.TONE_SUP_RINGTONE
                    toneGenerator?.startTone(tone, 1200)
                    delay(3200L)
                }
            }
        }
    }

    fun playDtmfDigit(digit: Char) {
        val tone = when (digit) {
            '0' -> ToneGenerator.TONE_DTMF_0
            '1' -> ToneGenerator.TONE_DTMF_1
            '2' -> ToneGenerator.TONE_DTMF_2
            '3' -> ToneGenerator.TONE_DTMF_3
            '4' -> ToneGenerator.TONE_DTMF_4
            '5' -> ToneGenerator.TONE_DTMF_5
            '6' -> ToneGenerator.TONE_DTMF_6
            '7' -> ToneGenerator.TONE_DTMF_7
            '8' -> ToneGenerator.TONE_DTMF_8
            '9' -> ToneGenerator.TONE_DTMF_9
            '*' -> ToneGenerator.TONE_DTMF_S
            '#' -> ToneGenerator.TONE_DTMF_P
            else -> return
        }
        runCatching {
            if (toneGenerator == null) {
                toneGenerator = ToneGenerator(AudioManager.STREAM_DTMF, 65)
            }
            toneGenerator?.startTone(tone, 160)
        }
    }

    fun stopTones() {
        ringbackJob?.cancel()
        ringbackJob = null
        runCatching {
            toneGenerator?.stopTone()
            toneGenerator?.release()
        }
        toneGenerator = null
    }

    fun reset() {
        stopTones()
        val am = audioManager ?: return
        runCatching {
            am.isMicrophoneMute = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = false
            }
            am.mode = AudioManager.MODE_NORMAL
        }
    }
}

class CallLiveMediaEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private var captureJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null

    @Volatile
    private var isMutedFlag = false

    @Volatile
    private var lastVideoFrameSentAt = 0L

    private val sampleRate = 8000

    fun setMuted(muted: Boolean) {
        isMutedFlag = muted
    }

    fun startAudioStream(roomSession: RealtimeBroadcastSession) {
        if (running.getAndSet(true)) return

        // Setup playback AudioTrack
        runCatching {
            val minPlayBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2560)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minPlayBuf * 2)
                .build()
            track.play()
            audioTrack = track
        }

        val hasMicPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPerm) return

        captureJob = scope.launch {
            runCatching {
                val minRecBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2560)
                val record = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minRecBuf * 2
                )
                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    record.release()
                    return@launch
                }
                audioRecord = record
                if (AcousticEchoCanceler.isAvailable()) {
                    echoCanceler = runCatching {
                        AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true }
                    }.getOrNull()
                }
                record.startRecording()

                val chunkBytes = 2560 // 160ms @ 8kHz 16-bit mono
                val buffer = ByteArray(chunkBytes)
                while (running.get() && isActive) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0 && !isMutedFlag) {
                        val b64 = Base64.encodeToString(buffer, 0, read, Base64.NO_WRAP)
                        roomSession.send(
                            event = "audio_chunk",
                            payload = mapOf("pcm" to b64)
                        )
                    }
                }
            }
        }
    }

    fun playIncomingAudioChunk(base64Pcm: String) {
        val track = audioTrack ?: return
        runCatching {
            val bytes = Base64.decode(base64Pcm, Base64.DEFAULT)
            if (bytes.isNotEmpty()) {
                track.write(bytes, 0, bytes.size, AudioTrack.WRITE_NON_BLOCKING)
            }
        }
    }

    fun sendCameraFrameIfDue(
        imageProxy: ImageProxy,
        isFrontCamera: Boolean,
        roomSession: RealtimeBroadcastSession?
    ) {
        val now = System.currentTimeMillis()
        if (roomSession == null || !roomSession.isJoined.value || now - lastVideoFrameSentAt < 160L) {
            imageProxy.close()
            return
        }
        lastVideoFrameSentAt = now
        try {
            val bitmap = imageProxy.toBitmap()
            val rotated = rotateAndScaleBitmap(
                bitmap = bitmap,
                rotationDegrees = imageProxy.imageInfo.rotationDegrees,
                mirror = isFrontCamera,
                maxEdge = 240
            )
            val out = ByteArrayOutputStream()
            rotated.compress(Bitmap.CompressFormat.JPEG, 42, out)
            if (rotated !== bitmap) rotated.recycle()
            bitmap.recycle()
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            roomSession.send(
                event = "video_frame",
                payload = mapOf("jpg" to b64)
            )
        } catch (_: Throwable) {
        } finally {
            imageProxy.close()
        }
    }

    fun decodeRemoteVideoFrame(base64Jpg: String): ImageBitmap? = runCatching {
        val bytes = Base64.decode(base64Jpg, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()

    private fun rotateAndScaleBitmap(
        bitmap: Bitmap,
        rotationDegrees: Int,
        mirror: Boolean,
        maxEdge: Int
    ): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
        val scale = (maxEdge.toFloat() / longest.toFloat()).coerceAtMost(1f)
        val matrix = Matrix().apply {
            if (rotationDegrees != 0) postRotate(rotationDegrees.toFloat())
            if (mirror) postScale(-1f, 1f)
            if (scale < 1f) postScale(scale, scale)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun stop() {
        running.set(false)
        captureJob?.cancel()
        captureJob = null
        runCatching { echoCanceler?.release() }
        echoCanceler = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
    }
}
