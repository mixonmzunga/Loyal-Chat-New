package com.example.ui.components

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.audio.formatDurationMs
import com.example.model.ChatAttachmentMeta
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.delay

@Composable
fun PostVideoPreviewCard(
    videoUri: Uri,
    onRemove: () -> Unit,
    onReplace: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var meta by remember(videoUri) { mutableStateOf(VideoPreviewMeta()) }
    var hasStarted by remember(videoUri) { mutableStateOf(false) }
    var isPlaying by remember(videoUri) { mutableStateOf(false) }
    var isBuffering by remember(videoUri) { mutableStateOf(false) }
    var isMuted by remember(videoUri) { mutableStateOf(false) }
    var showControls by remember(videoUri) { mutableStateOf(true) }
    var positionMs by remember(videoUri) { mutableLongStateOf(0L) }
    var durationMs by remember(videoUri) { mutableLongStateOf(0L) }
    var showFullscreen by remember { mutableStateOf(false) }

    var videoViewRef by remember(videoUri) { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(videoUri) { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(videoUri) {
        val loaded = loadVideoPreviewMeta(
            context = context.applicationContext,
            cacheKey = "post_draft_vid_${videoUri.hashCode()}",
            source = videoUri.toString()
        )
        meta = loaded
        if (durationMs <= 0L && (loaded.durationMs ?: 0L) > 0L) {
            durationMs = loaded.durationMs!!
        }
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

    // Auto-hide center button shortly after starting playback
    LaunchedEffect(isPlaying, showControls) {
        if (isPlaying && showControls) {
            delay(3200L)
            showControls = false
        }
    }

    DisposableEffect(videoUri) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    val durText = durationMs.takeIf { it > 0L }?.let(::formatDurationMs)
    val sizeText = ChatAttachmentMeta.formatFileSize(meta.sizeBytes)
    val badgeLabel = listOfNotNull(durText, sizeText.ifBlank { null }).joinToString(" • ").ifBlank { "Video" }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0B0F17),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(236.dp)
            .testTag("post_video_preview_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable {
                    if (!hasStarted) {
                        hasStarted = true
                        isBuffering = true
                        showControls = true
                    } else {
                        showControls = !showControls
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (hasStarted && !showFullscreen) {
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
                            setOnCompletionListener {
                                isPlaying = false
                                showControls = true
                                positionMs = 0L
                                runCatching { seekTo(0) }
                            }
                            setOnErrorListener { _, _, _ ->
                                isBuffering = false
                                isPlaying = false
                                showControls = true
                                true
                            }
                        }
                    },
                    update = { vv ->
                        videoViewRef = vv
                        if (vv.tag != videoUri.toString()) {
                            vv.tag = videoUri.toString()
                            isBuffering = true
                            vv.setVideoURI(videoUri)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val thumb = meta.thumbnailFile
                if (thumb != null && thumb.exists()) {
                    AsyncImage(
                        model = thumb,
                        contentDescription = "Selected video thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(listOf(Color(0xFF111827), Color(0xFF1E293B))))
                    )
                }
            }

            // Subtle top & bottom gradient scrim when controls are visible
            AnimatedVisibility(visible = showControls || !isPlaying, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.52f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                )
            }

            // Top bar: duration/size pill + optional Replace + Remove X
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(0.5.dp, PureWhite.copy(alpha = 0.22f))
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
                if (onReplace != null) {
                    Surface(
                        onClick = {
                            runCatching { videoViewRef?.pause() }
                            isPlaying = false
                            onReplace()
                        },
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.62f),
                        border = BorderStroke(0.5.dp, PureWhite.copy(alpha = 0.25f)),
                        modifier = Modifier.testTag("post_video_replace_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = "Change video", tint = PureWhite, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Change", color = PureWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Surface(
                    onClick = {
                        runCatching { videoViewRef?.stopPlayback() }
                        onRemove()
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.68f),
                    border = BorderStroke(0.5.dp, PureWhite.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("post_video_remove_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove video", tint = PureWhite, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Center Play / Pause / Buffering control
            if (isBuffering) {
                CircularProgressIndicator(
                    color = PureWhite,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(36.dp)
                )
            } else {
                AnimatedVisibility(visible = !isPlaying || showControls, enter = fadeIn(), exit = fadeOut()) {
                    Surface(
                        onClick = {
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
                        color = Color.Black.copy(alpha = 0.58f),
                        border = BorderStroke(1.2.dp, PureWhite.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("post_video_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause video preview" else "Play video preview",
                                tint = PureWhite,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
            }

            // Bottom interactive controls: scrub bar, elapsed/total, mute, fullscreen
            AnimatedVisibility(
                visible = showControls || !isPlaying,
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
                                if (hasStarted) {
                                    runCatching { videoViewRef?.seekTo(target.toInt()) }
                                }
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
                    Text(
                        text = durText ?: "0:00",
                        color = PureWhite.copy(alpha = 0.85f),
                        fontSize = 11.sp
                    )
                    IconButton(
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("post_video_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Unmute preview" else "Mute preview",
                            tint = if (isMuted) Color(0xFFFBBF24) else PureWhite,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching { videoViewRef?.pause() }
                            isPlaying = false
                            showFullscreen = true
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("post_video_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = "Fullscreen preview",
                            tint = PureWhite,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }

    if (showFullscreen) {
        FullscreenPostVideoDialog(
            videoUri = videoUri,
            initialPositionMs = positionMs,
            initialMuted = isMuted,
            onDismiss = { lastPos, muted ->
                positionMs = lastPos
                isMuted = muted
                showFullscreen = false
            }
        )
    }
}

@Composable
private fun FullscreenPostVideoDialog(
    videoUri: Uri,
    initialPositionMs: Long,
    initialMuted: Boolean,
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
                        Icon(Icons.Filled.Close, contentDescription = "Exit fullscreen", tint = PureWhite)
                    }
                    Text("Video Preview", color = PureWhite, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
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
                            Text(formatDurationMs(if (dragging) (dragFrac * durationMs).toLong() else positionMs), color = PureWhite, fontSize = 12.sp)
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
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                            )
                            Text(formatDurationMs(durationMs), color = PureWhite.copy(alpha = 0.8f), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
