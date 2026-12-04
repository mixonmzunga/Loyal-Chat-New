package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import com.example.backend.services.UploadService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

data class VoiceRecordingState(
    val isRecording: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitudes: List<Float> = emptyList(),
    val previewFile: File? = null,
    val previewDurationMs: Long = 0L,
    val error: String? = null
) {
    val hasPreview: Boolean get() = previewFile != null && !isRecording
    val formattedElapsed: String get() = formatDurationMs(elapsedMs)
    val formattedPreviewDuration: String get() = formatDurationMs(previewDurationMs)
}

data class VoicePlaybackState(
    val activeKey: String? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val error: String? = null
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val speedLabel: String
        get() = when {
            speed >= 1.9f -> "2x"
            speed >= 1.4f -> "1.5x"
            else -> "1x"
        }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

class VoiceNoteRecorder(
    private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recorder: MediaRecorder? = null
    private var activeOutputFile: File? = null
    private var tickerJob: Job? = null
    private var startedAtMs: Long = 0L

    private val _state = MutableStateFlow(VoiceRecordingState())
    val state: StateFlow<VoiceRecordingState> = _state.asStateFlow()

    fun startRecording(): Boolean {
        stopInternalRecorder(deleteFile = false)
        deletePreviewFile()

        return try {
            val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
            val outFile = File(dir, "vn_${System.currentTimeMillis()}.m4a")
            val mr = startMediaRecorderWithFallback(outFile)
            recorder = mr
            activeOutputFile = outFile
            startedAtMs = System.currentTimeMillis()
            _state.value = VoiceRecordingState(
                isRecording = true,
                elapsedMs = 0L,
                amplitudes = emptyList()
            )

            tickerJob?.cancel()
            tickerJob = scope.launch {
                while (_state.value.isRecording) {
                    delay(75L)
                    val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val normalized = (amp / 18000f).coerceIn(0.12f, 1f)
                    val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
                    _state.value = _state.value.copy(
                        elapsedMs = elapsed,
                        amplitudes = (_state.value.amplitudes + normalized).takeLast(40)
                    )
                    if (elapsed >= 180_000L) {
                        stopForPreview()
                        break
                    }
                }
            }
            true
        } catch (t: Throwable) {
            stopInternalRecorder(deleteFile = true)
            _state.value = VoiceRecordingState(
                error = t.localizedMessage ?: "Unable to access microphone on this device."
            )
            false
        }
    }

    fun stopForPreview(): File? {
        val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        val file = activeOutputFile
        val amps = _state.value.amplitudes
        stopInternalRecorder(deleteFile = false)

        if (file == null || !file.exists() || file.length() <= 512L) {
            runCatching { file?.delete() }
            _state.value = VoiceRecordingState(
                error = "Recording was too short. Hold or speak slightly longer."
            )
            return null
        }

        _state.value = VoiceRecordingState(
            isRecording = false,
            elapsedMs = elapsed,
            amplitudes = amps.ifEmpty { listOf(0.3f, 0.6f, 0.45f, 0.8f, 0.5f) },
            previewFile = file,
            previewDurationMs = elapsed.coerceAtLeast(1000L)
        )
        return file
    }

    fun discardPreview() {
        stopInternalRecorder(deleteFile = true)
        deletePreviewFile()
        _state.value = VoiceRecordingState()
    }

    fun consumePreviewFile(): Pair<File, String>? {
        val cur = _state.value
        val file = cur.previewFile ?: return null
        val durLabel = cur.formattedPreviewDuration
        activeOutputFile = null
        _state.value = VoiceRecordingState()
        return file to durLabel
    }

    private fun startMediaRecorderWithFallback(outFile: File): MediaRecorder {
        val configs = listOf(
            Triple(MediaRecorder.AudioSource.MIC, 44100, 96000),
            Triple(MediaRecorder.AudioSource.MIC, 16000, 64000),
            Triple(MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000, 64000),
            Triple(MediaRecorder.AudioSource.DEFAULT, 16000, 48000)
        )
        var lastError: Throwable? = null
        for ((source, sampleRate, bitRate) in configs) {
            val candidate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            try {
                if (outFile.exists()) outFile.delete()
                candidate.apply {
                    setAudioSource(source)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioSamplingRate(sampleRate)
                    setAudioEncodingBitRate(bitRate)
                    setOutputFile(outFile.absolutePath)
                    prepare()
                    start()
                }
                return candidate
            } catch (t: Throwable) {
                lastError = t
                runCatching { candidate.reset() }
                runCatching { candidate.release() }
            }
        }
        throw lastError ?: IllegalStateException("Unable to initialize microphone recorder.")
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    private fun stopInternalRecorder(deleteFile: Boolean) {
        tickerJob?.cancel()
        tickerJob = null
        val mr = recorder
        recorder = null
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.reset() }
            runCatching { mr.release() }
        }
        if (deleteFile) {
            runCatching { activeOutputFile?.delete() }
            activeOutputFile = null
        }
    }

    private fun deletePreviewFile() {
        runCatching { _state.value.previewFile?.delete() }
        activeOutputFile = null
    }

    fun release() {
        discardPreview()
    }
}

class VoiceNotePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var downloadJob: Job? = null

    private val _state = MutableStateFlow(VoicePlaybackState())
    val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

    fun togglePlayLocal(key: String, file: File) {
        val current = _state.value
        if (current.activeKey == key && mediaPlayer != null) {
            togglePauseResume()
            return
        }
        stop()
        if (!file.exists() || file.length() <= 0L) {
            _state.value = VoicePlaybackState(error = "Audio preview file is unavailable.")
            return
        }
        startMediaPlayerFromFile(key, file)
    }

    fun togglePlayRemote(context: Context, key: String, url: String?) {
        val current = _state.value
        if (current.activeKey == key && (mediaPlayer != null || current.isLoading)) {
            if (!current.isLoading) togglePauseResume()
            return
        }
        stop()
        if (url.isNullOrBlank()) {
            _state.value = VoicePlaybackState(error = "Voice message audio is unavailable.")
            return
        }
        if (url.startsWith("file://") || url.startsWith("/")) {
            val localFile = File(url.removePrefix("file://"))
            if (localFile.exists() && localFile.length() > 0L) {
                startMediaPlayerFromFile(key, localFile)
                return
            }
        }
        _state.value = VoicePlaybackState(activeKey = key, isLoading = true)
        downloadJob = scope.launch {
            val res = UploadService.downloadToCacheFile(
                context = context,
                url = url,
                subdir = "voice_notes",
                preferredFileName = "msg_${key.replace(Regex("[^A-Za-z0-9_-]"), "_")}.m4a"
            )
            res.onSuccess { cached ->
                if (_state.value.activeKey == key) {
                    startMediaPlayerFromFile(key, cached)
                }
            }.onFailure { err ->
                _state.value = VoicePlaybackState(
                    error = err.localizedMessage ?: "Failed to load voice message."
                )
            }
        }
    }

    private fun togglePauseResume() {
        val mp = mediaPlayer ?: return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                progressJob?.cancel()
                _state.value = _state.value.copy(isPlaying = false, positionMs = mp.currentPosition.toLong())
            } else {
                mp.start()
                _state.value = _state.value.copy(isPlaying = true)
                startProgressLoop()
            }
        }
    }

    fun seekToFraction(fraction: Float) {
        val mp = mediaPlayer ?: return
        val dur = _state.value.durationMs
        if (dur <= 0L) return
        val target = (dur * fraction.coerceIn(0f, 1f)).toInt()
        runCatching {
            mp.seekTo(target)
            _state.value = _state.value.copy(positionMs = target.toLong())
        }
    }

    fun cyclePlaybackSpeed() {
        val current = _state.value.speed
        val next = when {
            current < 1.25f -> 1.5f
            current < 1.75f -> 2f
            else -> 1f
        }
        _state.value = _state.value.copy(speed = next)
        val mp = mediaPlayer ?: return
        applySpeedToPlayer(mp, next, keepPaused = !_state.value.isPlaying)
    }

    private fun applySpeedToPlayer(mp: MediaPlayer, speed: Float, keepPaused: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params = mp.playbackParams
                params.speed = speed
                mp.playbackParams = params
                if (keepPaused && mp.isPlaying) {
                    mp.pause()
                }
            }
        }
    }

    private fun startMediaPlayerFromFile(key: String, file: File) {
        val desiredSpeed = _state.value.speed
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
            }
            mediaPlayer = mp
            val dur = mp.duration.toLong().coerceAtLeast(1L)
            mp.setOnCompletionListener {
                progressJob?.cancel()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    positionMs = 0L
                )
                runCatching { mp.seekTo(0) }
            }
            mp.start()
            if (desiredSpeed != 1f) {
                applySpeedToPlayer(mp, desiredSpeed, keepPaused = false)
            }
            _state.value = VoicePlaybackState(
                activeKey = key,
                isPlaying = true,
                isLoading = false,
                positionMs = 0L,
                durationMs = dur,
                speed = desiredSpeed
            )
            startProgressLoop()
        } catch (t: Throwable) {
            stop()
            _state.value = VoicePlaybackState(
                speed = desiredSpeed,
                error = t.localizedMessage ?: "Could not play audio file."
            )
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (mediaPlayer != null && _state.value.isPlaying) {
                val mp = mediaPlayer ?: break
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                _state.value = _state.value.copy(positionMs = pos)
                delay(80L)
            }
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    fun stop() {
        downloadJob?.cancel()
        downloadJob = null
        progressJob?.cancel()
        progressJob = null
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        val preservedSpeed = _state.value.speed
        _state.value = VoicePlaybackState(speed = preservedSpeed)
    }
}
