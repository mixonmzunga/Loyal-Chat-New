package com.example.ui.components

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.audio.formatDurationMs
import com.example.backend.services.UploadService
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

internal suspend fun savePostedVideoToGallery(
    context: Context,
    postId: String,
    videoUrl: String
): Result<String> {
    val appContext = context.applicationContext
    val lower = videoUrl.substringBefore('?').lowercase()
    val ext = when {
        lower.endsWith(".mov") -> "mov"
        lower.endsWith(".webm") -> "webm"
        lower.endsWith(".mkv") -> "mkv"
        lower.endsWith(".3gp") -> "3gp"
        else -> "mp4"
    }
    val mime = when (ext) {
        "mov" -> "video/quicktime"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "3gp" -> "video/3gpp"
        else -> "video/mp4"
    }
    val localFile = when {
        videoUrl.startsWith("/") -> File(videoUrl).takeIf { it.exists() }
        videoUrl.startsWith("file://") -> File(videoUrl.removePrefix("file://")).takeIf { it.exists() }
        else -> null
    }
    val fileToSave = if (localFile != null) {
        Result.success(localFile)
    } else {
        UploadService.downloadToCacheFile(
            context = appContext,
            url = videoUrl,
            subdir = "saved_post_videos",
            preferredFileName = "post_${postId.take(12)}_${videoUrl.hashCode()}.$ext"
        )
    }
    return fileToSave.fold(
        onSuccess = { file ->
            UploadService.saveVideoToGallery(
                context = appContext,
                sourceFile = file,
                displayName = "LoyalChat_${System.currentTimeMillis()}.$ext",
                mimeType = mime
            )
        },
        onFailure = { err -> Result.failure(err) }
    )
}

@Composable
fun PostedVideoPlayerCard(
    postId: String,
    videoUrl: String?,
    authorName: String,
    fallbackDuration: String? = null,
    @DrawableRes fallbackImageRes: Int? = null,
    externalSaveTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasPlayableSource = !videoUrl.isNullOrBlank()
    val resolvedUri = remember(videoUrl) {
        videoUrl?.takeIf { it.isNotBlank() }?.let { raw ->
            if (raw.startsWith("/")) Uri.parse("file://$raw") else Uri.parse(raw)
        }
    }

    var meta by remember(videoUrl) { mutableStateOf(VideoPreviewMeta()) }
    var isLoadingThumb by remember(videoUrl) { mutableStateOf(hasPlayableSource) }
    var hasStarted by remember(videoUrl) { mutableStateOf(false) }
    var isPlaying by remember(videoUrl) { mutableStateOf(false) }
    var isBuffering by remember(videoUrl) { mutableStateOf(false) }
    var hasPlaybackError by remember(videoUrl) { mutableStateOf(false) }
    var isMuted by remember(videoUrl) { mutableStateOf(false) }
    var showControls by remember(videoUrl) { mutableStateOf(true) }
    var positionMs by remember(videoUrl) { mutableLongStateOf(0L) }
    var durationMs by remember(videoUrl) { mutableLongStateOf(0L) }
    var showFullscreen by remember { mutableStateOf(false) }

    var isSaving by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastIsError by remember { mutableStateOf(false) }

    var videoViewRef by remember(videoUrl) { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(videoUrl) { mutableStateOf<MediaPlayer?>(null) }

    fun triggerSave() {
        val url = videoUrl?.takeIf { it.isNotBlank() } ?: return
        if (isSaving) return
        isSaving = true
        scope.launch {
            val res = savePostedVideoToGallery(context, postId, url)
            isSaving = false
            res.onSuccess {
                toastIsError = false
                toastMessage = "Video saved"
            }.onFailure {
                toastIsError = true
                toastMessage = "Could not save video"
            }
        }
    }

    LaunchedEffect(externalSaveTrigger) {
        if (externalSaveTrigger > 0) {
            triggerSave()
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2000L)
            toastMessage = null
        }
    }

    LaunchedEffect(videoUrl) {
        if (videoUrl.isNullOrBlank()) {
            isLoadingThumb = false
            return@LaunchedEffect
        }
        isLoadingThumb = true
        val cacheKey = "post_vid_${postId}_${videoUrl.hashCode()}"
        val loaded = loadVideoPreviewMeta(
            context = context.applicationContext,
            cacheKey = cacheKey,
            source = videoUrl
        )
        meta = loaded
        if (durationMs <= 0L && (loaded.durationMs ?: 0L) > 0L) {
            durationMs = loaded.durationMs!!
        }
        isLoadingThumb = false
    }

    LaunchedEffect(isMuted, mediaPlayerRef) {
        runCatching {
            val vol = if (isMuted) 0f else 1f
            mediaPlayerRef?.setVolume(vol, vol)
        }
    }

    LaunchedEffect(hasStarted, isPlaying, showFullscreen) {
        while (hasStarted && isPlaying && !showFullscreen) {
            val vv = videoViewRef
            if (vv != null) {
                runCatching {
                    val pos = vv.currentPosition.toLong()
                    if (pos >= 0L) positionMs = pos
                    val dur = vv.duration.toLong()
                    if (dur > 0L) durationMs = dur
                }
            }
            delay(180L)
        }
    }

    LaunchedEffect(isPlaying, showControls) {
        if (isPlaying && showControls) {
            delay(3200L)
            showControls = false
        }
    }

    DisposableEffect(videoUrl) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    val durText = durationMs.takeIf { it > 0L }?.let(::formatDurationMs)
        ?: fallbackDuration?.takeIf { it.isNotBlank() }
    val badgeLabel = durText ?: "Video"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0B0F17))
            .clickable {
                if (!hasPlayableSource) return@clickable
                if (!hasStarted || hasPlaybackError) {
                    hasPlaybackError = false
                    hasStarted = true
                    isBuffering = true
                    showControls = true
                } else {
                    showControls = !showControls
                }
            }
            .testTag("posted_video_card_$postId"),
        contentAlignment = Alignment.Center
    ) {
        if (hasStarted && !showFullscreen && resolvedUri != null && !hasPlaybackError) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            mp.isLooping = false
                            val vol = if (isMuted) 0f else 1f
                            mp.setVolume(vol, vol)
                            durationMs = mp.duration.toLong().coerceAtLeast(0L)
                            if (positionMs > 0L && positionMs < durationMs) {
                                runCatching { seekTo(positionMs.toInt()) }
                            }
                            isBuffering = false
                            start()
                            isPlaying = true
                        }
                        setOnInfoListener { _, what, _ ->
                            when (what) {
                                MediaPlayer.MEDIA_INFO_BUFFERING_START -> isBuffering = true
                                MediaPlayer.MEDIA_INFO_BUFFERING_END,
                                MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> isBuffering = false
                            }
                            false
                        }
                        setOnCompletionListener {
                            isPlaying = false
                            showControls = true
                            positionMs = 0L
                            runCatching { seekTo(0) }
                        }
                        setOnErrorListener { _, _, _ ->
                            isBuffering = false
                            isPlaying = false
                            hasPlaybackError = true
                            showControls = true
                            true
                        }
                    }
                },
                update = { vv ->
                    videoViewRef = vv
                    val tagKey = resolvedUri.toString()
                    if (vv.tag != tagKey) {
                        vv.tag = tagKey
                        isBuffering = true
                        vv.setVideoURI(resolvedUri)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val thumb = meta.thumbnailFile
            when {
                thumb != null && thumb.exists() -> {
                    AsyncImage(
                        model = thumb,
                        contentDescription = "Video preview thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                fallbackImageRes != null -> {
                    Image(
                        painter = painterResource(id = fallbackImageRes),
                        contentDescription = "Video preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0F172A))
                                )
                            )
                    )
                }
            }
        }

        // Gradient scrim when paused or controls are visible
        AnimatedVisibility(visible = showControls || !isPlaying, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.50f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
        }

        // Top bar: duration pill + Save video button
        AnimatedVisibility(
            visible = showControls || !isPlaying,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(0.5.dp, PureWhite.copy(alpha = 0.24f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = badgeLabel,
                            color = PureWhite,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                if (hasPlayableSource) {
                    Surface(
                        onClick = { triggerSave() },
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.62f),
                        border = BorderStroke(0.5.dp, PureWhite.copy(alpha = 0.25f)),
                        modifier = Modifier.testTag("posted_video_save_$postId")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 1.8.dp,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = "Save video",
                                    tint = PureWhite,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isSaving) "Saving" else "Save",
                                color = PureWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Center Play / Pause / Buffering / Error
        when {
            isBuffering -> {
                CircularProgressIndicator(
                    color = PureWhite,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(38.dp)
                )
            }
            hasPlaybackError -> {
                Surface(
                    onClick = {
                        hasPlaybackError = false
                        hasStarted = true
                        isBuffering = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(0.8.dp, PureWhite.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFFCA5A5),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Tap to retry",
                            color = PureWhite,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            else -> {
                AnimatedVisibility(visible = !isPlaying || showControls, enter = fadeIn(), exit = fadeOut()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            onClick = {
                                if (!hasPlayableSource) return@Surface
                                if (!hasStarted) {
                                    hasStarted = true
                                    isBuffering = true
                                    showControls = true
                                } else {
                                    val vv = videoViewRef ?: return@Surface
                                    runCatching {
                                        if (vv.isPlaying) {
                                            vv.pause()
                                            isPlaying = false
                                            showControls = true
                                        } else {
                                            vv.start()
                                            isPlaying = true
                                        }
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.56f),
                            border = BorderStroke(1.3.dp, PureWhite.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .size(58.dp)
                                .testTag("posted_video_play_$postId")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause video" else "Play video",
                                    tint = PureWhite,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        if (isLoadingThumb && meta.thumbnailFile == null && fallbackImageRes == null && !hasStarted) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Loading preview...",
                                color = PureWhite.copy(alpha = 0.8f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Bottom control bar (shown once playback starts or if we have controls)
        AnimatedVisibility(
            visible = hasPlayableSource && (hasStarted && (showControls || !isPlaying)),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            var dragFrac by remember { mutableFloatStateOf(0f) }
            var isDragging by remember { mutableStateOf(false) }
            val progressFrac = if (isDragging) {
                dragFrac
            } else if (durationMs > 0L) {
                (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDurationMs(if (isDragging) (dragFrac * durationMs).toLong() else positionMs),
                    color = PureWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Slider(
                    value = progressFrac,
                    onValueChange = { f ->
                        isDragging = true
                        dragFrac = f
                        showControls = true
                    },
                    onValueChangeFinished = {
                        isDragging = false
                        if (durationMs > 0L) {
                            val target = (dragFrac * durationMs).toLong()
                            positionMs = target
                            runCatching { videoViewRef?.seekTo(target.toInt()) }
                        }
                    },
                    enabled = durationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = PureWhite,
                        activeTrackColor = PrimaryBlue,
                        inactiveTrackColor = PureWhite.copy(alpha = 0.34f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .padding(horizontal = 4.dp)
                )
                val remainingMs = (durationMs - if (isDragging) (dragFrac * durationMs).toLong() else positionMs).coerceAtLeast(0L)
                Text(
                    text = if (durationMs > 0L) "-${formatDurationMs(remainingMs)}" else (durText ?: "0:00"),
                    color = PureWhite.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                IconButton(
                    onClick = { isMuted = !isMuted },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("posted_video_mute_$postId")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute video" else "Mute video",
                        tint = if (isMuted) Color(0xFFFBBF24) else PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        runCatching { videoViewRef?.pause() }
                        isPlaying = false
                        showFullscreen = true
                    },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("posted_video_fullscreen_$postId")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = "Fullscreen video",
                        tint = PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Before playback starts, quick Fullscreen button on bottom-right
        AnimatedVisibility(
            visible = hasPlayableSource && !hasStarted,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        ) {
            Surface(
                onClick = {
                    hasStarted = true
                    showFullscreen = true
                },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.56f),
                border = BorderStroke(0.5.dp, PureWhite.copy(alpha = 0.25f)),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = "Open fullscreen video",
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Single auto-vanishing floating save confirmation pill (inline)
        AnimatedVisibility(
            visible = toastMessage != null && !showFullscreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (hasStarted) 44.dp else 14.dp)
        ) {
            SaveVideoStatusPill(message = toastMessage.orEmpty(), isError = toastIsError)
        }
    }

    if (showFullscreen && resolvedUri != null) {
        FullscreenPostedVideoDialog(
            videoUri = resolvedUri,
            authorName = authorName,
            initialPositionMs = positionMs,
            initialMuted = isMuted,
            isSaving = isSaving,
            toastMessage = toastMessage,
            toastIsError = toastIsError,
            onSaveClick = { triggerSave() },
            onDismiss = { lastPos, muted ->
                positionMs = lastPos
                isMuted = muted
                showFullscreen = false
            }
        )
    }
}

@Composable
private fun SaveVideoStatusPill(message: String, isError: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xE6111827),
        border = BorderStroke(
            0.8.dp,
            if (isError) Color(0xFFEF4444).copy(alpha = 0.6f) else Color(0xFF22C55E).copy(alpha = 0.55f)
        ),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = if (isError) Color(0xFFFCA5A5) else Color(0xFF22C55E),
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = message,
                color = PureWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun FullscreenPostedVideoDialog(
    videoUri: Uri,
    authorName: String,
    initialPositionMs: Long,
    initialMuted: Boolean,
    isSaving: Boolean,
    toastMessage: String?,
    toastIsError: Boolean,
    onSaveClick: () -> Unit,
    onDismiss: (lastPositionMs: Long, isMuted: Boolean) -> Unit
) {
    var isMuted by remember { mutableStateOf(initialMuted) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var showChrome by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(initialPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(isMuted, mediaPlayerRef) {
        runCatching {
            val vol = if (isMuted) 0f else 1f
            mediaPlayerRef?.setVolume(vol, vol)
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            val vv = videoViewRef
            if (vv != null) {
                runCatching {
                    val pos = vv.currentPosition.toLong()
                    if (pos >= 0L) positionMs = pos
                    val dur = vv.duration.toLong()
                    if (dur > 0L) durationMs = dur
                }
            }
            delay(180L)
        }
    }

    LaunchedEffect(isPlaying, showChrome) {
        if (isPlaying && showChrome) {
            delay(3200L)
            showChrome = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { runCatching { videoViewRef?.stopPlayback() } }
    }

    Dialog(
        onDismissRequest = { onDismiss(positionMs, isMuted) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable { showChrome = !showChrome },
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            mp.isLooping = true
                            val vol = if (isMuted) 0f else 1f
                            mp.setVolume(vol, vol)
                            durationMs = mp.duration.toLong().coerceAtLeast(0L)
                            if (initialPositionMs > 0L && initialPositionMs < durationMs) {
                                runCatching { seekTo(initialPositionMs.toInt()) }
                            }
                            isBuffering = false
                            start()
                            isPlaying = true
                        }
                        setOnInfoListener { _, what, _ ->
                            when (what) {
                                MediaPlayer.MEDIA_INFO_BUFFERING_START -> isBuffering = true
                                MediaPlayer.MEDIA_INFO_BUFFERING_END,
                                MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> isBuffering = false
                            }
                            false
                        }
                        setOnErrorListener { _, _, _ ->
                            isBuffering = false
                            isPlaying = false
                            true
                        }
                        setVideoURI(videoUri)
                    }
                },
                update = { vv -> videoViewRef = vv },
                modifier = Modifier.fillMaxSize()
            )

            if (isBuffering) {
                CircularProgressIndicator(color = PureWhite, strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
            } else if (showChrome || !isPlaying) {
                Surface(
                    onClick = {
                        val vv = videoViewRef ?: return@Surface
                        runCatching {
                            if (vv.isPlaying) {
                                vv.pause()
                                isPlaying = false
                            } else {
                                vv.start()
                                isPlaying = true
                            }
                        }
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.58f),
                    border = BorderStroke(1.2.dp, PureWhite.copy(alpha = 0.45f)),
                    modifier = Modifier.size(66.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = PureWhite,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }

            if (showChrome) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onDismiss(positionMs, isMuted) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close fullscreen", tint = PureWhite)
                    }
                    Text(
                        text = authorName.ifBlank { "Video" },
                        color = PureWhite,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onSaveClick, enabled = !isSaving) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = PureWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Save video to gallery",
                                tint = PureWhite
                            )
                        }
                    }
                    IconButton(onClick = { isMuted = !isMuted }) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Unmute" else "Mute",
                            tint = if (isMuted) Color(0xFFFBBF24) else PureWhite
                        )
                    }
                }

                if (durationMs > 0L) {
                    var dragFrac by remember { mutableFloatStateOf(0f) }
                    var dragging by remember { mutableStateOf(false) }
                    val shown = if (dragging) dragFrac else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatDurationMs(if (dragging) (dragFrac * durationMs).toLong() else positionMs),
                                color = PureWhite,
                                fontSize = 12.sp
                            )
                            Slider(
                                value = shown,
                                onValueChange = { f -> dragging = true; dragFrac = f },
                                onValueChangeFinished = {
                                    dragging = false
                                    val target = (dragFrac * durationMs).toInt()
                                    runCatching { videoViewRef?.seekTo(target) }
                                    positionMs = target.toLong()
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = PureWhite,
                                    activeTrackColor = PrimaryBlue,
                                    inactiveTrackColor = PureWhite.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                            )
                            Text(
                                text = formatDurationMs(durationMs),
                                color = PureWhite.copy(alpha = 0.8f),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Floating green-checkmark pill in fullscreen viewer
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 78.dp)
            ) {
                SaveVideoStatusPill(message = toastMessage.orEmpty(), isError = toastIsError)
            }
        }
    }
}
