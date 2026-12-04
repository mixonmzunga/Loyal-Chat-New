package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.audio.formatDurationMs
import com.example.model.ChatAttachmentMeta
import com.example.model.ChatMessage
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.IncomingBubbleBg
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class DraftVideoItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri
)

data class VideoPreviewMeta(
    val thumbnailFile: File? = null,
    val durationMs: Long? = null,
    val sizeBytes: Long? = null
)

private val videoMetaCache = ConcurrentHashMap<String, VideoPreviewMeta>()

suspend fun loadVideoPreviewMeta(
    context: Context,
    cacheKey: String,
    source: String
): VideoPreviewMeta = withContext(Dispatchers.IO) {
    videoMetaCache[cacheKey]?.let { cached ->
        if (cached.thumbnailFile == null || cached.thumbnailFile.exists()) return@withContext cached
    }

    val safeKey = cacheKey.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64)
    val dir = File(context.cacheDir, "video_thumbs").apply { mkdirs() }
    val thumbFile = File(dir, "$safeKey.jpg")
    val metaFile = File(dir, "$safeKey.dur")

    if (thumbFile.exists() && thumbFile.length() > 0L) {
        val dur = runCatching { metaFile.readText().trim().toLongOrNull() }.getOrNull()
        val info = VideoPreviewMeta(thumbnailFile = thumbFile, durationMs = dur, sizeBytes = queryLocalSize(context, source))
        videoMetaCache[cacheKey] = info
        return@withContext info
    }

    val sizeBytes = queryLocalSize(context, source)
    val extracted = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            when {
                source.startsWith("content://") -> retriever.setDataSource(context, Uri.parse(source))
                source.startsWith("file://") || source.startsWith("/") ->
                    retriever.setDataSource(source.removePrefix("file://"))
                else -> retriever.setDataSource(source, HashMap())
            }
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (frame != null) {
                val maxEdge = 720
                val scaled = if (frame.width > maxEdge || frame.height > maxEdge) {
                    val scale = maxEdge.toFloat() / maxOf(frame.width, frame.height).toFloat()
                    Bitmap.createScaledBitmap(
                        frame,
                        (frame.width * scale).toInt().coerceAtLeast(1),
                        (frame.height * scale).toInt().coerceAtLeast(1),
                        true
                    ).also { if (it !== frame) frame.recycle() }
                } else frame
                FileOutputStream(thumbFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 84, fos)
                }
                scaled.recycle()
            }
            if (durMs != null && durMs > 0L) {
                runCatching { metaFile.writeText(durMs.toString()) }
            }
            VideoPreviewMeta(
                thumbnailFile = thumbFile.takeIf { it.exists() && it.length() > 0L },
                durationMs = durMs,
                sizeBytes = sizeBytes
            )
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrElse { VideoPreviewMeta(sizeBytes = sizeBytes) }

    if (extracted.thumbnailFile != null || extracted.durationMs != null) {
        videoMetaCache[cacheKey] = extracted
    }
    extracted
}

private fun queryLocalSize(context: Context, source: String): Long? = runCatching {
    when {
        source.startsWith("file://") || source.startsWith("/") ->
            File(source.removePrefix("file://")).takeIf { it.exists() }?.length()
        source.startsWith("content://") -> {
            context.contentResolver.query(Uri.parse(source), arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0).takeIf { it > 0L } else null
            }
        }
        else -> null
    }
}.getOrNull()

internal fun meaningfulVideoCaption(text: String, fileName: String? = null): String? {
    val trimmed = text.trim()
    return trimmed.takeIf {
        it.isNotEmpty() &&
            it != "Video" &&
            it != "Shared an attachment" &&
            (fileName == null || it != fileName)
    }
}

@Composable
fun ChatVideoPreviewDialog(
    items: List<DraftVideoItem>,
    initialCaption: String = "",
    recipientName: String = "",
    onUpdateItems: (List<DraftVideoItem>) -> Unit,
    onAddMoreVideos: () -> Unit,
    onDismiss: () -> Unit,
    onSend: (uris: List<Uri>, caption: String) -> Unit
) {
    if (items.isEmpty()) return
    val context = LocalContext.current
    var selectedIndex by remember { mutableIntStateOf(0) }
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val current = items[safeIndex]

    var caption by remember { mutableStateOf(initialCaption) }
    var isMuted by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember(current.id) { mutableLongStateOf(0L) }
    var durationMs by remember(current.id) { mutableLongStateOf(0L) }
    var isBuffering by remember(current.id) { mutableStateOf(true) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(current.id) { mutableStateOf<MediaPlayer?>(null) }

    var currentMeta by remember(current.id) { mutableStateOf(VideoPreviewMeta()) }
    LaunchedEffect(current.id, current.uri) {
        currentMeta = loadVideoPreviewMeta(context.applicationContext, "draft_vid_${current.uri.hashCode()}", current.uri.toString())
        if (durationMs <= 0L && (currentMeta.durationMs ?: 0L) > 0L) {
            durationMs = currentMeta.durationMs!!
        }
    }

    LaunchedEffect(items.size) {
        if (selectedIndex > items.lastIndex) selectedIndex = items.lastIndex.coerceAtLeast(0)
    }

    LaunchedEffect(isMuted, mediaPlayerRef) {
        runCatching {
            val vol = if (isMuted) 0f else 1f
            mediaPlayerRef?.setVolume(vol, vol)
        }
    }

    LaunchedEffect(current.id, isPlaying) {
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
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0D12))
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("chat_video_preview_dialog")
        ) {
            // Top bar: Close, duration/size pill, mute toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("video_preview_close_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close video preview", tint = PureWhite)
                }
                Spacer(Modifier.weight(1f))
                val durLabel = durationMs.takeIf { it > 0L }?.let(::formatDurationMs)
                val sizeLabel = ChatAttachmentMeta.formatFileSize(currentMeta.sizeBytes)
                val infoText = listOfNotNull(durLabel, sizeLabel.ifBlank { null }).joinToString(" • ")
                if (infoText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PureWhite.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, tint = PureWhite, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(text = infoText, color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { isMuted = !isMuted },
                    modifier = Modifier.testTag("video_preview_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute preview" else "Mute preview",
                        tint = if (isMuted) Color(0xFFFBBF24) else PureWhite
                    )
                }
            }

            // Center VideoView playback
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .clickable {
                        val vv = videoViewRef ?: return@clickable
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
                                isBuffering = false
                                start()
                                isPlaying = true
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
                        if (vv.tag != current.uri.toString()) {
                            vv.tag = current.uri.toString()
                            isBuffering = true
                            positionMs = 0L
                            vv.setVideoURI(current.uri)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (isBuffering) {
                    CircularProgressIndicator(color = PureWhite, strokeWidth = 2.5.dp, modifier = Modifier.size(36.dp))
                } else if (!isPlaying) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.62f),
                        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.35f)),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = PureWhite, modifier = Modifier.size(36.dp))
                        }
                    }
                }
            }

            // Sleek seek bar
            if (durationMs > 0L) {
                var sliderFrac by remember { mutableFloatStateOf(0f) }
                var isDragging by remember { mutableStateOf(false) }
                val shownFrac = if (isDragging) sliderFrac else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatDurationMs(if (isDragging) (sliderFrac * durationMs).toLong() else positionMs),
                        color = PureWhite.copy(alpha = 0.85f),
                        fontSize = 11.sp
                    )
                    Slider(
                        value = shownFrac,
                        onValueChange = { f ->
                            isDragging = true
                            sliderFrac = f
                        },
                        onValueChangeFinished = {
                            isDragging = false
                            val target = (sliderFrac * durationMs).toInt()
                            runCatching { videoViewRef?.seekTo(target) }
                            positionMs = target.toLong()
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = PureWhite,
                            activeTrackColor = PrimaryBlue,
                            inactiveTrackColor = PureWhite.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    Text(
                        text = formatDurationMs(durationMs),
                        color = PureWhite.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                }
            }

            // Bottom thumbnail filmstrip + Add More (+) tile
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                    val isSelected = index == safeIndex
                    var meta by remember(item.id) { mutableStateOf(VideoPreviewMeta()) }
                    LaunchedEffect(item.id, item.uri) {
                        meta = loadVideoPreviewMeta(context.applicationContext, "draft_vid_${item.uri.hashCode()}", item.uri.toString())
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1E2430))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) PureWhite else PureWhite.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedIndex = index }
                    ) {
                        if (meta.thumbnailFile != null) {
                            AsyncImage(
                                model = meta.thumbnailFile,
                                contentDescription = "Video ${index + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                Icons.Filled.Videocam,
                                contentDescription = "Video ${index + 1}",
                                tint = PureWhite.copy(alpha = 0.6f),
                                modifier = Modifier.align(Alignment.Center).size(22.dp)
                            )
                        }
                        meta.durationMs?.takeIf { it > 0L }?.let { d ->
                            Text(
                                text = formatDurationMs(d),
                                color = PureWhite,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(topEnd = 4.dp))
                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                            )
                        }
                        if (items.size > 1) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .clickable {
                                        val next = items.toMutableList().also { it.removeAt(index) }
                                        onUpdateItems(next)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove video", tint = PureWhite, modifier = Modifier.size(11.dp))
                            }
                        }
                    }
                }
                item(key = "add_more_video_tile") {
                    Surface(
                        onClick = onAddMoreVideos,
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1E2430),
                        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("video_preview_add_more_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Add, contentDescription = "Add more videos", tint = PureWhite)
                        }
                    }
                }
            }

            // Bottom Signal-style caption pill + Send FAB
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF1A202C),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.14f))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (caption.isEmpty()) {
                                Text(
                                    text = "Add a message...",
                                    color = PureWhite.copy(alpha = 0.52f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            BasicTextField(
                                value = caption,
                                onValueChange = { caption = it },
                                textStyle = TextStyle(color = PureWhite, fontSize = 15.sp),
                                cursorBrush = SolidColor(PrimaryBlue),
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("video_preview_caption_input")
                            )
                        }
                        if (recipientName.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "To: $recipientName",
                                color = PureWhite.copy(alpha = 0.45f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box(contentAlignment = Alignment.TopEnd) {
                    Surface(
                        onClick = {
                            runCatching { videoViewRef?.stopPlayback() }
                            onSend(items.map { it.uri }, caption.trim())
                        },
                        shape = CircleShape,
                        color = PrimaryBlue,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("video_preview_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send videos",
                                tint = PureWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (items.size > 1) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(PureWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = items.size.toString(),
                                color = PrimaryBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatVideoBubble(
    message: ChatMessage,
    fileName: String?,
    sizeLabel: String,
    fallbackDuration: String?,
    uploadProgress: Float?,
    onVideoClick: () -> Unit,
    onRetryClick: (() -> Unit)?,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val attachUrl = message.attachmentUrl.orEmpty()
    val cacheKey = remember(message.id, attachUrl) { "vid_${message.id}_${attachUrl.hashCode()}" }
    var meta by remember(cacheKey) { mutableStateOf(videoMetaCache[cacheKey] ?: VideoPreviewMeta()) }

    LaunchedEffect(cacheKey, attachUrl) {
        if (attachUrl.isNotBlank() && meta.thumbnailFile == null) {
            meta = loadVideoPreviewMeta(context.applicationContext, cacheKey, attachUrl)
        }
    }

    val captionText = remember(message.text, fileName) {
        meaningfulVideoCaption(message.text, fileName)
    }
    val durationBadge = remember(meta.durationMs, fallbackDuration, sizeLabel) {
        val dur = meta.durationMs?.takeIf { it > 0L }?.let(::formatDurationMs) ?: fallbackDuration
        listOfNotNull(dur, sizeLabel.ifBlank { null }).joinToString(" • ").ifBlank { "Video" }
    }

    Column(
        horizontalAlignment = if (message.isFromMe) Alignment.End else Alignment.Start,
        modifier = modifier.widthIn(max = 278.dp)
    ) {
        if (!message.replyToText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SoftBlueTint,
                border = BorderStroke(1.dp, BorderBlue),
                modifier = Modifier
                    .widthIn(max = 240.dp)
                    .padding(bottom = 4.dp)
            ) {
                Text(
                    text = "Replying to: ${message.replyToText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PrimaryBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Borderless rounded video card with ZERO bubble background color
        Box(
            modifier = Modifier
                .width(264.dp)
                .heightIn(min = 168.dp, max = 240.dp)
                .height(196.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(listOf(Color(0xFF111827), Color(0xFF1F2937)))
                )
                .pointerInput(message.id, message.sendFailed) {
                    detectTapGestures(
                        onTap = {
                            if (message.sendFailed && onRetryClick != null) onRetryClick()
                            else onVideoClick()
                        },
                        onLongPress = { onLongPress() }
                    )
                }
                .testTag("chat_video_bubble_${message.id}")
        ) {
            val thumb = meta.thumbnailFile
            if (thumb != null && thumb.exists()) {
                AsyncImage(
                    model = thumb,
                    contentDescription = captionText ?: "Video preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.35f)
                                )
                            )
                        )
                )
            }

            // Top-left frosted duration + size pill
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = durationBadge,
                        color = PureWhite,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Center state: Upload ring | Retry pill | Frosted Play button
            when {
                message.isPending -> {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(62.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (uploadProgress != null) {
                                CircularProgressIndicator(
                                    progress = { uploadProgress.coerceIn(0.04f, 1f) },
                                    color = PureWhite,
                                    trackColor = PureWhite.copy(alpha = 0.25f),
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(46.dp)
                                )
                                Text(
                                    text = "${(uploadProgress * 100).toInt().coerceIn(0, 100)}%",
                                    color = PureWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }
                }
                message.sendFailed -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MissedCallRed.copy(alpha = 0.92f),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = "Failed", tint = PureWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tap to retry", color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                else -> {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(1.2.dp, PureWhite.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play video",
                                tint = PureWhite,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
            }

            // Floating bottom-right translucent timestamp + read receipt pill
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            message.sendFailed -> "Failed"
                            message.isPending -> if (uploadProgress != null) "${(uploadProgress * 100).toInt()}%" else "Sending"
                            else -> message.timestamp
                        },
                        fontSize = 10.sp,
                        color = PureWhite
                    )
                    if (message.isFromMe && !message.isPending) {
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            imageVector = if (message.sendFailed) Icons.Filled.ErrorOutline else Icons.Filled.DoneAll,
                            contentDescription = if (message.sendFailed) "Failed" else "Sent",
                            tint = when {
                                message.sendFailed -> Color(0xFFFCA5A5)
                                message.isRead -> Color(0xFF93C5FD)
                                else -> PureWhite.copy(alpha = 0.78f)
                            },
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        if (captionText != null) {
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (message.isFromMe) PrimaryBlue else IncomingBubbleBg,
                modifier = Modifier.clickable(onClick = onLongPress)
            ) {
                Text(
                    text = captionText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isFromMe) PureWhite else Color(0xFF102A56),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
fun ChatVideoStackBubble(
    stack: ChatTimelineItem.VideoStack,
    showSenderName: Boolean,
    uploadingProgressByMsgId: Map<String, Float>,
    onOpenStack: (startIndex: Int) -> Unit,
    onRetryFailed: (List<ChatMessage>) -> Unit,
    onToggleReaction: (messageId: String, emoji: String) -> Unit,
    onReplyClick: ((ChatMessage) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val videos = stack.messages
    if (videos.isEmpty()) return

    var showReactionPicker by remember { mutableStateOf(false) }
    val pendingMsgs = remember(videos) { videos.filter { it.isPending } }
    val failedMsgs = remember(videos) { videos.filter { it.sendFailed } }
    val caption = stack.caption
    val primaryMsg = videos.first()

    val aggregateProgress = remember(pendingMsgs, uploadingProgressByMsgId) {
        if (pendingMsgs.isEmpty()) null
        else {
            val sum = videos.sumOf { msg ->
                when {
                    !msg.isPending && !msg.sendFailed -> 1.0
                    msg.isPending -> (uploadingProgressByMsgId[msg.id] ?: 0.08f).toDouble()
                    else -> 0.0
                }
            }
            (sum / videos.size.toDouble()).toFloat().coerceIn(0.04f, 1f)
        }
    }

    val stackHeight: Dp = if (videos.size >= 3) 204.dp else 188.dp
    val stackWidth: Dp = if (videos.size >= 3) 286.dp else 258.dp
    val captionOverlapTop: Dp = if (videos.size >= 3) 156.dp else 144.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (stack.isFromMe) Alignment.End else Alignment.Start
    ) {
        if (stack.dateSeparator != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(shape = RoundedCornerShape(12.dp), color = SoftBlueTint) {
                    Text(
                        text = stack.dateSeparator!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryBlue,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (showSenderName && !stack.isFromMe) {
            Text(
                text = stack.senderName,
                style = MaterialTheme.typography.labelSmall,
                color = PrimaryBlue,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
            )
        }

        Box(
            modifier = Modifier
                .widthIn(max = 296.dp)
                .pointerInput(stack.itemKey, failedMsgs.size) {
                    detectTapGestures(
                        onTap = {
                            if (failedMsgs.isNotEmpty() && pendingMsgs.isEmpty()) onRetryFailed(failedMsgs)
                            else onOpenStack(0)
                        },
                        onLongPress = { showReactionPicker = !showReactionPicker }
                    )
                }
                .testTag("chat_video_stack_${primaryMsg.id}")
        ) {
            Box(
                modifier = Modifier
                    .width(stackWidth)
                    .height(stackHeight)
                    .align(if (stack.isFromMe) Alignment.TopEnd else Alignment.TopStart)
            ) {
                if (videos.size >= 3) {
                    FannedVideoCard(
                        message = videos[0],
                        rotationDeg = -9.5f,
                        shadowDp = 8.dp,
                        onClick = { onOpenStack(0) },
                        modifier = Modifier
                            .width(114.dp)
                            .height(168.dp)
                            .align(Alignment.TopStart)
                            .offset(x = 10.dp, y = 20.dp)
                    )
                    FannedVideoCard(
                        message = videos[1],
                        rotationDeg = 2.0f,
                        shadowDp = 12.dp,
                        onClick = { onOpenStack(1) },
                        modifier = Modifier
                            .width(142.dp)
                            .height(172.dp)
                            .align(Alignment.TopCenter)
                            .offset(x = (-10).dp, y = 4.dp)
                    )
                    FannedVideoCard(
                        message = videos[2],
                        rotationDeg = 9.5f,
                        shadowDp = 16.dp,
                        onClick = { onOpenStack(2) },
                        modifier = Modifier
                            .width(146.dp)
                            .height(154.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = (-8).dp, y = 24.dp)
                    )
                } else {
                    FannedVideoCard(
                        message = videos[0],
                        rotationDeg = -7.5f,
                        shadowDp = 8.dp,
                        onClick = { onOpenStack(0) },
                        modifier = Modifier
                            .width(136.dp)
                            .height(164.dp)
                            .align(Alignment.TopStart)
                            .offset(x = 12.dp, y = 12.dp)
                    )
                    FannedVideoCard(
                        message = videos[1],
                        rotationDeg = 6.5f,
                        shadowDp = 14.dp,
                        onClick = { onOpenStack(1) },
                        modifier = Modifier
                            .width(142.dp)
                            .height(162.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = (-12).dp, y = 14.dp)
                    )
                }

                // Centered frosted count pill ("3 videos")
                val badgeBrush = if (failedMsgs.isNotEmpty() && pendingMsgs.isEmpty()) {
                    Brush.verticalGradient(listOf(MissedCallRed.copy(alpha = 0.88f), MissedCallRed.copy(alpha = 0.96f)))
                } else {
                    Brush.verticalGradient(listOf(Color(0x9E2B2B30), Color(0xC9141418)))
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.34f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(x = (-6).dp, y = 10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(badgeBrush)
                        .clickable {
                            if (failedMsgs.isNotEmpty() && pendingMsgs.isEmpty()) onRetryFailed(failedMsgs)
                            else onOpenStack(0)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (pendingMsgs.isNotEmpty() && aggregateProgress != null) {
                            CircularProgressIndicator(
                                progress = { aggregateProgress },
                                color = PureWhite,
                                trackColor = PureWhite.copy(alpha = 0.28f),
                                strokeWidth = 2.2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${(aggregateProgress * 100).toInt()}% • ${videos.size} videos",
                                color = PureWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        } else if (failedMsgs.isNotEmpty()) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry ${failedMsgs.size} failed", color = PureWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${videos.size} videos", color = PureWhite, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                if (caption == null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.56f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (pendingMsgs.isNotEmpty()) "Sending" else stack.latestTimestamp,
                                fontSize = 10.sp,
                                color = PureWhite
                            )
                            if (stack.isFromMe && pendingMsgs.isEmpty()) {
                                Spacer(Modifier.width(3.dp))
                                Icon(
                                    imageVector = if (failedMsgs.isNotEmpty()) Icons.Filled.ErrorOutline else Icons.Filled.DoneAll,
                                    contentDescription = null,
                                    tint = if (failedMsgs.isNotEmpty()) Color(0xFFFCA5A5) else if (stack.allRead) Color(0xFF93C5FD) else PureWhite.copy(alpha = 0.78f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (caption != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .padding(top = captionOverlapTop, start = 28.dp)
                        .widthIn(min = 176.dp, max = 264.dp)
                        .align(if (stack.isFromMe) Alignment.TopEnd else Alignment.TopStart)
                        .clickable { showReactionPicker = !showReactionPicker }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (pendingMsgs.isNotEmpty()) "Sending" else stack.latestTimestamp,
                                fontSize = 11.sp,
                                color = SecondaryText
                            )
                            if (stack.isFromMe && pendingMsgs.isEmpty()) {
                                Spacer(Modifier.width(3.dp))
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = "Sent",
                                    tint = if (stack.allRead) PrimaryBlue else SecondaryText,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showReactionPicker) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderBlue),
                shadowElevation = 4.dp,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("❤️", "👍", "😂", "👏", "🙏").forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 18.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    onToggleReaction(primaryMsg.id, emoji)
                                    showReactionPicker = false
                                }
                                .padding(4.dp)
                        )
                    }
                    if (onReplyClick != null) {
                        IconButton(
                            onClick = {
                                showReactionPicker = false
                                onReplyClick(primaryMsg)
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = "Reply", tint = PrimaryBlue, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FannedVideoCard(
    message: ChatMessage,
    rotationDeg: Float,
    shadowDp: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val url = message.attachmentUrl.orEmpty()
    val cacheKey = remember(message.id, url) { "vid_${message.id}_${url.hashCode()}" }
    var meta by remember(cacheKey) { mutableStateOf(videoMetaCache[cacheKey] ?: VideoPreviewMeta()) }
    LaunchedEffect(cacheKey, url) {
        if (url.isNotBlank() && meta.thumbnailFile == null) {
            meta = loadVideoPreviewMeta(context.applicationContext, cacheKey, url)
        }
    }
    val cardShape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .graphicsLayer {
                rotationZ = rotationDeg
                shadowElevation = shadowDp.toPx()
                shape = cardShape
                clip = true
            }
            .background(Color(0xFF1A2230))
            .clickable(onClick = onClick)
    ) {
        val thumb = meta.thumbnailFile
        if (thumb != null && thumb.exists()) {
            AsyncImage(
                model = thumb,
                contentDescription = "Stacked video thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Videocam,
                contentDescription = null,
                tint = PureWhite.copy(alpha = 0.5f),
                modifier = Modifier.align(Alignment.Center).size(28.dp)
            )
        }
    }
}
