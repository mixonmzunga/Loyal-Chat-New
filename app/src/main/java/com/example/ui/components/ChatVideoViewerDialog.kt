package com.example.ui.components

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.audio.formatDurationMs
import com.example.model.ChatMessage
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatVideoViewerDialog(
    messages: List<ChatMessage>,
    initialIndex: Int = 0,
    statusMessage: String? = null,
    onDismiss: () -> Unit,
    onForwardClick: (ChatMessage) -> Unit,
    onShareClick: (ChatMessage) -> Unit,
    onSaveClick: (ChatMessage) -> Unit,
    onDeleteClick: ((ChatMessage) -> Unit)? = null
) {
    val validMessages = remember(messages) { messages.filter { !it.attachmentUrl.isNullOrBlank() } }
    if (validMessages.isEmpty()) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val safeInitial = initialIndex.coerceIn(0, validMessages.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { validMessages.size })
    val activeMessage = validMessages[pagerState.currentPage.coerceIn(0, validMessages.lastIndex)]

    var showChrome by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var saveRequested by remember { mutableStateOf(false) }
    var visibleToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(statusMessage, saveRequested) {
        if (saveRequested && !statusMessage.isNullOrBlank()) {
            visibleToast = statusMessage
            saveRequested = false
        }
    }

    LaunchedEffect(visibleToast) {
        if (!visibleToast.isNullOrBlank()) {
            delay(2000L)
            visibleToast = null
        }
    }

    val caption = remember(activeMessage.text, validMessages) {
        meaningfulVideoCaption(activeMessage.text, activeMessage.attachmentName)
            ?: if (validMessages.size > 1) {
                validMessages.firstNotNullOfOrNull { meaningfulVideoCaption(it.text, it.attachmentName) }.orEmpty()
            } else ""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("chat_video_viewer_dialog")
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val pageMsg = validMessages[page]
                val isCurrentPage = page == pagerState.currentPage
                VideoViewerPage(
                    videoUrl = pageMsg.attachmentUrl.orEmpty(),
                    isCurrentPage = isCurrentPage,
                    isMuted = isMuted,
                    showChrome = showChrome,
                    onToggleChrome = { showChrome = !showChrome }
                )
            }

            // Top translucent header bar
            if (showChrome) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("video_viewer_close_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close video viewer", tint = PureWhite)
                    }
                    Spacer(Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeMessage.isFromMe) "You" else activeMessage.senderName.ifBlank { "Video" },
                            color = PureWhite,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = listOfNotNull(
                            activeMessage.timestamp.takeIf { it.isNotBlank() },
                            if (validMessages.size > 1) "${pagerState.currentPage + 1} of ${validMessages.size}" else null
                        ).joinToString(" • ")
                        if (subtitle.isNotBlank()) {
                            Text(text = subtitle, color = PureWhite.copy(alpha = 0.76f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier.testTag("video_viewer_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Unmute video" else "Mute video",
                            tint = if (isMuted) Color(0xFFFBBF24) else PureWhite
                        )
                    }
                }
            }

            // Bottom caption + thumbnail strip + action bar
            if (showChrome) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
                        .navigationBarsPadding()
                        .padding(top = 12.dp, bottom = 12.dp, start = 8.dp, end = 8.dp)
                ) {
                    if (caption.isNotBlank()) {
                        Text(
                            text = caption,
                            color = PureWhite,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }

                    if (validMessages.size > 1) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                        ) {
                            itemsIndexed(validMessages, key = { _, m -> m.id }) { idx, m ->
                                val selected = idx == pagerState.currentPage
                                var meta by remember(m.id) { mutableStateOf(VideoPreviewMeta()) }
                                LaunchedEffect(m.id, m.attachmentUrl) {
                                    val u = m.attachmentUrl.orEmpty()
                                    if (u.isNotBlank()) {
                                        meta = loadVideoPreviewMeta(context.applicationContext, "vid_${m.id}_${u.hashCode()}", u)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(if (selected) 48.dp else 42.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF1F2937))
                                        .border(
                                            width = if (selected) 2.dp else 0.75.dp,
                                            color = if (selected) PureWhite else PureWhite.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { scope.launch { pagerState.animateScrollToPage(idx) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (meta.thumbnailFile != null) {
                                        AsyncImage(
                                            model = meta.thumbnailFile,
                                            contentDescription = "Video thumbnail ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Filled.Videocam, contentDescription = null, tint = PureWhite.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VideoViewerActionButton(
                            icon = Icons.AutoMirrored.Filled.Forward,
                            label = "Forward",
                            tag = "video_viewer_forward_button",
                            onClick = { onForwardClick(activeMessage) }
                        )
                        VideoViewerActionButton(
                            icon = Icons.Filled.Share,
                            label = "Share",
                            tag = "video_viewer_share_button",
                            onClick = { onShareClick(activeMessage) }
                        )
                        val isSaved = visibleToast?.startsWith("Video saved") == true
                        VideoViewerActionButton(
                            icon = if (isSaved) Icons.Filled.CheckCircle else Icons.Filled.Download,
                            label = when {
                                saveRequested -> "Saving"
                                isSaved -> "Saved"
                                else -> "Save"
                            },
                            tint = if (isSaved) Color(0xFF4ADE80) else PureWhite,
                            tag = "video_viewer_save_button",
                            loading = saveRequested,
                            onClick = {
                                saveRequested = true
                                visibleToast = null
                                onSaveClick(activeMessage)
                            }
                        )
                        if (onDeleteClick != null && activeMessage.isFromMe && !activeMessage.isDeleted) {
                            VideoViewerActionButton(
                                icon = Icons.Filled.DeleteOutline,
                                label = "Delete",
                                tint = Color(0xFFF87171),
                                tag = "video_viewer_delete_button",
                                onClick = { onDeleteClick(activeMessage) }
                            )
                        }
                    }
                }
            }

            // Single floating green-checkmark confirmation pill (auto-vanishes in 2s)
            AnimatedVisibility(
                visible = !visibleToast.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 116.dp, start = 24.dp, end = 24.dp)
            ) {
                val toastText = visibleToast.orEmpty()
                val isError = toastText.contains("failed", ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xE6181E29),
                    border = BorderStroke(
                        1.dp,
                        if (isError) Color(0xFFF87171).copy(alpha = 0.6f) else Color(0xFF4ADE80).copy(alpha = 0.6f)
                    ),
                    shadowElevation = 8.dp,
                    modifier = Modifier.testTag("video_viewer_save_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (isError) Color(0xFFF87171) else Color(0xFF4ADE80),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = toastText,
                            color = PureWhite,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoViewerPage(
    videoUrl: String,
    isCurrentPage: Boolean,
    isMuted: Boolean,
    showChrome: Boolean,
    onToggleChrome: () -> Unit
) {
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isBuffering by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isCurrentPage, videoViewRef) {
        val vv = videoViewRef ?: return@LaunchedEffect
        runCatching {
            if (!isCurrentPage && vv.isPlaying) {
                vv.pause()
                isPlaying = false
            }
        }
    }

    LaunchedEffect(isMuted, mediaPlayerRef) {
        runCatching {
            val vol = if (isMuted) 0f else 1f
            mediaPlayerRef?.setVolume(vol, vol)
        }
    }

    LaunchedEffect(isPlaying, isCurrentPage) {
        while (isPlaying && isCurrentPage) {
            val vv = videoViewRef
            if (vv != null) {
                runCatching {
                    val pos = vv.currentPosition.toLong()
                    if (pos >= 0L) positionMs = pos
                    val dur = vv.duration.toLong()
                    if (dur > 0L) durationMs = dur
                }
            }
            delay(200L)
        }
    }

    DisposableEffect(videoUrl) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onToggleChrome),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setOnPreparedListener { mp ->
                        mediaPlayerRef = mp
                        mp.isLooping = false
                        val vol = if (isMuted) 0f else 1f
                        mp.setVolume(vol, vol)
                        durationMs = mp.duration.toLong().coerceAtLeast(0L)
                        isBuffering = false
                        if (isCurrentPage) {
                            start()
                            isPlaying = true
                        }
                    }
                    setOnCompletionListener {
                        isPlaying = false
                        positionMs = 0L
                        runCatching { seekTo(0) }
                    }
                    setOnErrorListener { _, _, _ ->
                        isBuffering = false
                        isPlaying = false
                        true
                    }
                }
            },
            update = { vv ->
                videoViewRef = vv
                if (vv.tag != videoUrl && videoUrl.isNotBlank()) {
                    vv.tag = videoUrl
                    isBuffering = true
                    val parsedUri = if (videoUrl.startsWith("/")) Uri.parse("file://$videoUrl") else Uri.parse(videoUrl)
                    vv.setVideoURI(parsedUri)
                }
            },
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
                border = BorderStroke(1.2.dp, PureWhite.copy(alpha = 0.4f)),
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

        // Scrub bar positioned cleanly above bottom action bar
        if (showChrome && durationMs > 0L) {
            var dragFrac by remember { mutableFloatStateOf(0f) }
            var dragging by remember { mutableStateOf(false) }
            val shown = if (dragging) dragFrac else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 96.dp, start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDurationMs(if (dragging) (dragFrac * durationMs).toLong() else positionMs),
                    color = PureWhite,
                    fontSize = 11.sp
                )
                Slider(
                    value = shown,
                    onValueChange = { f ->
                        dragging = true
                        dragFrac = f
                    },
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
                    color = PureWhite.copy(alpha = 0.78f),
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun VideoViewerActionButton(
    icon: ImageVector,
    label: String,
    tag: String,
    tint: Color = PureWhite,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = !loading, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(tag)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(PureWhite.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                CircularProgressIndicator(color = tint, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            } else {
                Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(text = label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
