package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.audio.VoicePlaybackState
import com.example.audio.VoiceRecordingState
import com.example.audio.formatDurationMs
import com.example.backend.services.UploadService
import com.example.model.CallDirection
import com.example.model.CallRecord
import com.example.model.CallType
import com.example.model.ChatAttachmentMeta
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.UserProfile
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.IncomingBubbleBg
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.OutgoingCallTeal
import com.example.ui.theme.PaleBlue
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint
import java.text.BreakIterator
import kotlin.math.abs

@Composable
fun ChatListItem(
    conversation: ChatConversation,
    photoRes: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatarUrl: String? = null,
    isSelected: Boolean = false
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("chat_item_${conversation.id}"),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) SoftBlueTint else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProfileAvatar(
                name = conversation.title,
                size = 52.dp,
                photoRes = photoRes,
                avatarUrl = avatarUrl ?: conversation.avatarUrl,
                isOnline = conversation.isOnline,
                isGroup = conversation.isGroup,
                colorStart = conversation.avatarColorStart,
                colorEnd = conversation.avatarColorEnd
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (conversation.isMuted) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsOff,
                            contentDescription = "Muted",
                            tint = SecondaryText,
                            modifier = Modifier
                                .size(14.dp)
                                .padding(end = 2.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    if (conversation.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Favorite",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = conversation.timestamp,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (conversation.unreadCount > 0) PrimaryBlue else SecondaryText,
                        fontWeight = if (conversation.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = conversation.lastMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (conversation.unreadCount > 0) MaterialTheme.colorScheme.onSurface else SecondaryText,
                        fontWeight = if (conversation.unreadCount > 0) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (conversation.unreadCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(PrimaryBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = conversation.unreadCount.toString(),
                                color = PureWhite,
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
fun MessageBubble(
    message: ChatMessage,
    showSenderName: Boolean,
    onToggleReaction: (String) -> Unit,
    modifier: Modifier = Modifier,
    isDownloadingAttachment: Boolean = false,
    uploadProgress: Float? = null,
    playbackState: VoicePlaybackState = VoicePlaybackState(),
    onPlayVoiceNote: () -> Unit = {},
    onSeekVoiceNote: (Float) -> Unit = {},
    onCycleVoiceSpeed: () -> Unit = {},
    onOpenAttachment: () -> Unit = {},
    onImageClick: (String) -> Unit = {},
    onVideoClick: () -> Unit = {},
    onReplyClick: (() -> Unit)? = null,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    onRetryClick: (() -> Unit)? = null,
    onForwardClick: (() -> Unit)? = null
) {
    var showReactionPicker by remember { mutableStateOf(false) }
    val parsedMeta = remember(message.attachmentType) {
        ChatAttachmentMeta.parse(message.attachmentType)
    }
    val resolvedSticker = remember(message.stickerId, parsedMeta.stickerId) {
        StickerCatalog.findById(message.stickerId ?: parsedMeta.stickerId)
    }
    val topAttachUrl = message.attachmentUrl
    val topMime = parsedMeta.mimeType
    val isBorderlessPhoto = !topAttachUrl.isNullOrBlank() &&
        !message.isDeleted &&
        !message.isVoiceNote &&
        resolvedSticker == null &&
        (topMime.startsWith("image/") || topMime.isBlank() || topMime == "image")
    val isBorderlessVideo = !topAttachUrl.isNullOrBlank() &&
        !message.isDeleted &&
        !message.isVoiceNote &&
        resolvedSticker == null &&
        topMime.startsWith("video/")
    val isDocumentAttachment = !topAttachUrl.isNullOrBlank() &&
        !message.isDeleted &&
        !message.isVoiceNote &&
        resolvedSticker == null &&
        !isBorderlessPhoto &&
        !isBorderlessVideo

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isFromMe) Alignment.End else Alignment.Start
    ) {
        if (message.dateSeparator != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SoftBlueTint
                ) {
                    Text(
                        text = message.dateSeparator,
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryBlue,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (showSenderName && !message.isFromMe) {
            Text(
                text = message.senderName,
                style = MaterialTheme.typography.labelSmall,
                color = PrimaryBlue,
                modifier = Modifier.padding(start = 8.dp, bottom = 3.dp)
            )
        }

        if (resolvedSticker != null && !message.isDeleted) {
            // Borderless WhatsApp-style floating sticker
            Column(
                horizontalAlignment = if (message.isFromMe) Alignment.End else Alignment.Start,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        if (message.sendFailed && onRetryClick != null) onRetryClick()
                        else showReactionPicker = !showReactionPicker
                    }
                    .padding(2.dp)
            ) {
                if (!message.replyToText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SoftBlueTint,
                        border = BorderStroke(1.dp, BorderBlue),
                        modifier = Modifier
                            .widthIn(max = 220.dp)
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
                LoyalStickerArtwork(sticker = resolvedSticker, size = 138.dp)
                Spacer(Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                message.sendFailed -> "Failed • Tap to retry"
                                message.isPending -> "Sending..."
                                else -> message.timestamp
                            },
                            fontSize = 10.sp,
                            color = if (message.sendFailed) MissedCallRed else SecondaryText
                        )
                        if (message.isFromMe) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = if (message.sendFailed) Icons.Filled.ErrorOutline else Icons.Filled.DoneAll,
                                contentDescription = null,
                                tint = when {
                                    message.sendFailed -> MissedCallRed
                                    message.isRead -> PrimaryBlue
                                    else -> SecondaryText
                                },
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        } else if (isBorderlessPhoto && topAttachUrl != null) {
            // Borderless Signal-style photo with ZERO background color
            val captionText = message.text.trim().takeIf {
                it.isNotEmpty() && it != "Photo" && it != "Shared an attachment"
            }
            Column(
                horizontalAlignment = if (message.isFromMe) Alignment.End else Alignment.Start,
                modifier = Modifier.widthIn(max = 278.dp)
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

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .pointerInput(message.id, message.sendFailed, topAttachUrl) {
                            detectTapGestures(
                                onTap = {
                                    if (message.sendFailed && onRetryClick != null) {
                                        onRetryClick()
                                    } else {
                                        onImageClick(topAttachUrl)
                                    }
                                },
                                onLongPress = {
                                    showReactionPicker = !showReactionPicker
                                }
                            )
                        }
                        .testTag("chat_photo_bubble_${message.id}")
                ) {
                    AsyncImage(
                        model = topAttachUrl,
                        contentDescription = captionText ?: "Shared photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .widthIn(min = 120.dp, max = 278.dp)
                            .heightIn(min = 90.dp, max = 360.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )

                    if (message.isPending) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.38f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.68f),
                                modifier = Modifier.size(60.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (uploadProgress != null) {
                                        CircularProgressIndicator(
                                            progress = { uploadProgress.coerceIn(0.04f, 1f) },
                                            color = PureWhite,
                                            trackColor = PureWhite.copy(alpha = 0.25f),
                                            strokeWidth = 3.dp,
                                            modifier = Modifier.size(44.dp)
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
                    } else if (message.sendFailed) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MissedCallRed.copy(alpha = 0.92f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = "Failed",
                                        tint = PureWhite,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Tap to retry",
                                        color = PureWhite,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // Floating translucent timestamp + read receipt pill (Signal style)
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
                        modifier = Modifier.clickable { showReactionPicker = !showReactionPicker }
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
        } else if (message.isVoiceNote && !message.isDeleted) {
            ChatVoiceNoteBubble(
                message = message,
                fallbackDuration = parsedMeta.durationLabel,
                playbackState = playbackState,
                uploadProgress = uploadProgress,
                onPlayPause = onPlayVoiceNote,
                onSeekFraction = onSeekVoiceNote,
                onCycleSpeed = onCycleVoiceSpeed,
                onRetryClick = onRetryClick,
                onLongPress = { showReactionPicker = !showReactionPicker }
            )
        } else if (isBorderlessVideo) {
            ChatVideoBubble(
                message = message,
                fileName = parsedMeta.fileName ?: message.attachmentName,
                sizeLabel = ChatAttachmentMeta.formatFileSize(parsedMeta.sizeBytes ?: message.attachmentSizeBytes),
                fallbackDuration = parsedMeta.durationLabel,
                uploadProgress = uploadProgress,
                onVideoClick = onVideoClick,
                onRetryClick = onRetryClick,
                onLongPress = { showReactionPicker = !showReactionPicker }
            )
        } else if (isDocumentAttachment) {
            ChatDocumentBubble(
                message = message,
                fileName = parsedMeta.fileName ?: message.attachmentName,
                mimeType = topMime,
                sizeLabel = ChatAttachmentMeta.formatFileSize(parsedMeta.sizeBytes ?: message.attachmentSizeBytes),
                isDownloading = isDownloadingAttachment,
                uploadProgress = uploadProgress,
                onOpenDocument = onOpenAttachment,
                onRetryClick = onRetryClick,
                onLongPress = { showReactionPicker = !showReactionPicker },
                onForwardClick = onForwardClick
            )
        } else {
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (message.isFromMe) 18.dp else 4.dp,
                            bottomEnd = if (message.isFromMe) 4.dp else 18.dp
                        )
                    )
                    .then(
                        if (message.isFromMe) {
                            Modifier.background(LoyalChatPrimaryGradient)
                        } else {
                            Modifier.background(IncomingBubbleBg)
                        }
                    )
                    .clickable {
                        if (message.sendFailed && onRetryClick != null) {
                            onRetryClick()
                        } else if (!message.isDeleted) {
                            showReactionPicker = !showReactionPicker
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column {
                    if (!message.replyToText.isNullOrBlank() && !message.isDeleted) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (message.isFromMe) PureWhite.copy(alpha = 0.18f) else SoftBlueTint,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Text(
                                text = "Replying to: ${message.replyToText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (message.isFromMe) PureWhite.copy(alpha = 0.92f) else PrimaryBlue,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    val attachUrl = message.attachmentUrl
                    val mime = parsedMeta.mimeType
                    val fileName = parsedMeta.fileName ?: message.attachmentName
                    val sizeLabel = ChatAttachmentMeta.formatFileSize(parsedMeta.sizeBytes ?: message.attachmentSizeBytes)
                    var hideDefaultCaption = false

                    if (!attachUrl.isNullOrBlank() && !message.isDeleted && !message.isVoiceNote) {
                        val isImage = mime.startsWith("image/") || mime.isBlank() || mime == "image"
                        val isVideo = mime.startsWith("video/")
                        when {
                            isImage -> {
                                AsyncImage(
                                    model = attachUrl,
                                    contentDescription = "Shared photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onImageClick(attachUrl) }
                                )
                                hideDefaultCaption = message.text == "Photo" || message.text == "Shared an attachment"
                            }
                            isVideo -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (message.isFromMe) PureWhite.copy(alpha = 0.16f) else SoftBlueTint,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onOpenAttachment)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (message.isFromMe) PureWhite else PrimaryBlue,
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (isDownloadingAttachment) {
                                                    CircularProgressIndicator(
                                                        strokeWidth = 2.dp,
                                                        color = if (message.isFromMe) PrimaryBlue else PureWhite,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Filled.PlayArrow,
                                                        contentDescription = "Open video",
                                                        tint = if (message.isFromMe) PrimaryBlue else PureWhite
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = fileName ?: "Video Attachment",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (message.isFromMe) PureWhite else Color(0xFF102A56),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = listOfNotNull(
                                                    sizeLabel.ifBlank { "Video" },
                                                    when {
                                                        message.isPending && uploadProgress != null -> "Uploading ${(uploadProgress * 100).toInt()}%"
                                                        message.isPending -> "Uploading..."
                                                        isDownloadingAttachment -> "Downloading..."
                                                        else -> "Tap to play"
                                                    }
                                                ).joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (message.isFromMe) PureWhite.copy(alpha = 0.8f) else SecondaryText
                                            )
                                            if (message.isPending) {
                                                Spacer(Modifier.height(5.dp))
                                                if (uploadProgress != null) {
                                                    LinearProgressIndicator(
                                                        progress = { uploadProgress.coerceIn(0.04f, 1f) },
                                                        color = if (message.isFromMe) PureWhite else PrimaryBlue,
                                                        trackColor = if (message.isFromMe) PureWhite.copy(alpha = 0.25f) else BorderBlue,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(3.dp)
                                                            .clip(RoundedCornerShape(2.dp))
                                                    )
                                                } else {
                                                    LinearProgressIndicator(
                                                        color = if (message.isFromMe) PureWhite else PrimaryBlue,
                                                        trackColor = if (message.isFromMe) PureWhite.copy(alpha = 0.25f) else BorderBlue,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(3.dp)
                                                            .clip(RoundedCornerShape(2.dp))
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                hideDefaultCaption = message.text == fileName || message.text == "Video" || message.text == "Shared an attachment"
                            }
                            else -> {
                                val docDisplayName = fileName ?: message.text.takeIf { it.isNotBlank() && it != "Shared an attachment" } ?: "Document"
                                val extLabel = (docDisplayName.substringAfterLast('.', "").takeIf { it.isNotBlank() && it.length <= 5 }
                                    ?: UploadService.extensionForMime(mime)).uppercase()
                                val badgeColor = when (extLabel) {
                                    "PDF" -> Color(0xFFDC2626)
                                    "DOC", "DOCX" -> Color(0xFF2563EB)
                                    "XLS", "XLSX", "CSV" -> Color(0xFF059669)
                                    "PPT", "PPTX" -> Color(0xFFEA580C)
                                    "ZIP" -> Color(0xFF7C3AED)
                                    "MP3", "M4A", "WAV", "OGG", "AAC" -> Color(0xFF0891B2)
                                    else -> Color(0xFF475569)
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (message.isFromMe) PureWhite.copy(alpha = 0.16f) else SoftBlueTint,
                                    border = BorderStroke(
                                        1.dp,
                                        if (message.isFromMe) PureWhite.copy(alpha = 0.25f) else BorderBlue
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(onClick = onOpenAttachment)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = badgeColor,
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (isDownloadingAttachment) {
                                                    CircularProgressIndicator(
                                                        strokeWidth = 2.dp,
                                                        color = PureWhite,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                } else {
                                                    Text(
                                                        text = extLabel.take(4),
                                                        color = PureWhite,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = docDisplayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (message.isFromMe) PureWhite else Color(0xFF102A56),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = listOfNotNull(
                                                    sizeLabel.ifBlank { "$extLabel file" },
                                                    when {
                                                        message.isPending && uploadProgress != null -> "Uploading ${(uploadProgress * 100).toInt()}%"
                                                        message.isPending -> "Uploading..."
                                                        isDownloadingAttachment -> "Opening..."
                                                        else -> "Tap to open"
                                                    }
                                                ).joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (message.isFromMe) PureWhite.copy(alpha = 0.82f) else SecondaryText
                                            )
                                            if (message.isPending) {
                                                Spacer(Modifier.height(5.dp))
                                                if (uploadProgress != null) {
                                                    LinearProgressIndicator(
                                                        progress = { uploadProgress.coerceIn(0.04f, 1f) },
                                                        color = if (message.isFromMe) PureWhite else PrimaryBlue,
                                                        trackColor = if (message.isFromMe) PureWhite.copy(alpha = 0.25f) else BorderBlue,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(3.dp)
                                                            .clip(RoundedCornerShape(2.dp))
                                                    )
                                                } else {
                                                    LinearProgressIndicator(
                                                        color = if (message.isFromMe) PureWhite else PrimaryBlue,
                                                        trackColor = if (message.isFromMe) PureWhite.copy(alpha = 0.25f) else BorderBlue,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(3.dp)
                                                            .clip(RoundedCornerShape(2.dp))
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Open document",
                                            tint = if (message.isFromMe) PureWhite.copy(alpha = 0.9f) else PrimaryBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                hideDefaultCaption = message.text == docDisplayName || message.text == "Document" || message.text == "Shared an attachment"
                            }
                        }
                        if (!hideDefaultCaption && message.text.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                        }
                    } else if (message.attachmentImageRes != null && !message.isDeleted) {
                        Image(
                            painter = painterResource(id = message.attachmentImageRes),
                            contentDescription = "Shared photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    if (message.isDeleted) {
                        Text(
                            text = "This message was deleted",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = if (message.isFromMe) PureWhite.copy(alpha = 0.78f) else SecondaryText
                        )
                    } else if (message.isVoiceNote) {
                        val isActive = playbackState.activeKey == message.id
                        val isPlayingThis = isActive && playbackState.isPlaying
                        val isLoadingThis = isActive && playbackState.isLoading
                        val progress = if (isActive) playbackState.progress else 0f
                        val durationText = if (isActive && playbackState.durationMs > 0L) {
                            "${formatDurationMs(playbackState.positionMs)} / ${formatDurationMs(playbackState.durationMs)}"
                        } else {
                            message.voiceDuration ?: parsedMeta.durationLabel ?: "0:05"
                        }
                        val patternBars = remember(message.id) { deterministicWaveform(message.id) }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.widthIn(min = 210.dp, max = 270.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (message.isFromMe) PureWhite else PrimaryBlue,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onPlayVoiceNote)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isLoadingThis) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = if (message.isFromMe) PrimaryBlue else PureWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isPlayingThis) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (isPlayingThis) "Pause voice message" else "Play voice message",
                                            tint = if (message.isFromMe) PrimaryBlue else PureWhite,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                WaveformScrubBar(
                                    amplitudes = patternBars,
                                    progress = progress,
                                    activeColor = if (message.isFromMe) PureWhite else PrimaryBlue,
                                    inactiveColor = if (message.isFromMe) PureWhite.copy(alpha = 0.36f) else BorderBlue,
                                    onSeekFraction = onSeekVoiceNote
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = durationText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (message.isFromMe) PureWhite.copy(alpha = 0.92f) else Color(0xFF102A56)
                                    )
                                    Text(
                                        text = if (message.isPending && uploadProgress != null) {
                                            "Uploading ${(uploadProgress * 100).toInt()}%"
                                        } else {
                                            "Voice Note"
                                        },
                                        fontSize = 10.sp,
                                        color = if (message.isFromMe) PureWhite.copy(alpha = 0.78f) else SecondaryText
                                    )
                                }
                                if (message.isPending && uploadProgress != null) {
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { uploadProgress.coerceIn(0.04f, 1f) },
                                        color = if (message.isFromMe) PureWhite else PrimaryBlue,
                                        trackColor = if (message.isFromMe) PureWhite.copy(alpha = 0.25f) else BorderBlue,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.5.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        }
                    } else if (!hideDefaultCaption && message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (message.isFromMe) PureWhite else Color(0xFF102A56)
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        if (message.isEdited && !message.isDeleted) {
                            Text(
                                text = "Edited • ",
                                fontSize = 10.sp,
                                color = if (message.isFromMe) PureWhite.copy(alpha = 0.78f) else SecondaryText
                            )
                        }
                        Text(
                            text = when {
                                message.sendFailed -> "Failed • Tap to retry"
                                message.isPending && uploadProgress != null -> "Uploading ${(uploadProgress * 100).toInt()}%"
                                message.isPending -> "Sending..."
                                else -> message.timestamp
                            },
                            fontSize = 10.sp,
                            color = when {
                                message.sendFailed -> Color(0xFFFEE2E2)
                                message.isFromMe -> PureWhite.copy(alpha = 0.85f)
                                else -> SecondaryText
                            }
                        )
                        if (message.isFromMe) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = if (message.sendFailed) Icons.Filled.ErrorOutline else Icons.Filled.DoneAll,
                                contentDescription = if (message.sendFailed) "Failed" else "Sent",
                                tint = if (message.sendFailed) Color(0xFFFEE2E2) else PureWhite.copy(alpha = if (message.isRead) 1f else 0.65f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        if (message.reaction != null && !message.isDeleted) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderBlue),
                shadowElevation = 2.dp,
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp)
            ) {
                Text(
                    text = message.reaction,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        AnimatedVisibility(visible = showReactionPicker && !message.isDeleted) {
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
                                    onToggleReaction(emoji)
                                    showReactionPicker = false
                                }
                                .padding(4.dp)
                        )
                    }
                    if (onReplyClick != null) {
                        IconButton(
                            onClick = {
                                showReactionPicker = false
                                onReplyClick()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = "Reply", tint = PrimaryBlue, modifier = Modifier.size(17.dp))
                        }
                    }
                    if (message.isFromMe && !message.isVoiceNote && resolvedSticker == null && message.attachmentUrl == null && onEditClick != null) {
                        IconButton(
                            onClick = {
                                showReactionPicker = false
                                onEditClick()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit message", tint = PrimaryBlue, modifier = Modifier.size(17.dp))
                        }
                    }
                    if (message.isFromMe && onDeleteClick != null) {
                        IconButton(
                            onClick = {
                                showReactionPicker = false
                                onDeleteClick()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete message", tint = MissedCallRed, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WaveformScrubBar(
    amplitudes: List<Float>,
    progress: Float,
    activeColor: Color,
    inactiveColor: Color,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val bars = remember(amplitudes) {
        if (amplitudes.isEmpty()) List(22) { 0.4f } else amplitudes.takeLast(26)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(bars.size) {
                detectTapGestures { offset ->
                    val frac = if (size.width > 0) (offset.x / size.width.toFloat()).coerceIn(0f, 1f) else 0f
                    onSeekFraction(frac)
                }
            },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        bars.forEachIndexed { idx, amp ->
            val barPos = idx.toFloat() / bars.size.coerceAtLeast(1).toFloat()
            val played = progress > 0f && barPos <= progress
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height((22f * amp.coerceIn(0.18f, 1f)).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (played) activeColor else inactiveColor)
            )
        }
    }
}

private fun deterministicWaveform(seed: String): List<Float> {
    val hash = seed.hashCode()
    return List(24) { idx ->
        val mix = abs((hash xor (idx * 73856093)) % 100)
        0.22f + (mix / 100f) * 0.78f
    }
}

@Composable
fun MessageComposer(
    text: String,
    onTextChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onAttachmentClick: () -> Unit,
    onStartVoiceRecording: () -> Unit,
    modifier: Modifier = Modifier,
    recordingState: VoiceRecordingState = VoiceRecordingState(),
    previewPlaybackState: VoicePlaybackState = VoicePlaybackState(),
    onStopToPreviewRecording: () -> Unit = {},
    onCancelVoiceRecording: () -> Unit = {},
    onTogglePreviewPlayback: () -> Unit = {},
    onSeekPreviewPlayback: (Float) -> Unit = {},
    onSendVoiceNotePreview: () -> Unit = {},
    onStickerSelected: (LoyalSticker) -> Unit = {},
    replyingTo: ChatMessage? = null,
    editingMessage: ChatMessage? = null,
    onCancelReplyOrEdit: () -> Unit = {},
    isSending: Boolean = false
) {
    var showEmojiStickerTray by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        if (replyingTo != null || editingMessage != null) {
            Surface(
                color = SoftBlueTint,
                border = BorderStroke(1.dp, BorderBlue),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (editingMessage != null) Icons.Filled.Edit else Icons.AutoMirrored.Filled.Reply,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (editingMessage != null) "Editing message" else "Replying to ${replyingTo?.senderName ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = editingMessage?.text ?: replyingTo?.text.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onCancelReplyOrEdit, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = SecondaryText, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        AnimatedVisibility(visible = showEmojiStickerTray && !recordingState.isRecording && !recordingState.hasPreview) {
            StickerAndEmojiPanel(
                onEmojiSelected = { emoji -> onTextChange(text + emoji) },
                onBackspace = {
                    if (text.isNotEmpty()) {
                        val bi = BreakIterator.getCharacterInstance()
                        bi.setText(text)
                        val start = bi.preceding(text.length)
                        if (start != BreakIterator.DONE) {
                            onTextChange(text.substring(0, start))
                        }
                    }
                },
                onStickerSelected = { sticker ->
                    showEmojiStickerTray = false
                    onStickerSelected(sticker)
                }
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            when {
                recordingState.isRecording -> {
                    val pulseTransition = rememberInfiniteTransition(label = "vn_rec_pulse")
                    val pulseAlpha by pulseTransition.animateFloat(
                        initialValue = 0.35f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(550),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "vn_rec_alpha"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onCancelVoiceRecording,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("vn_cancel_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Cancel recording", tint = MissedCallRed)
                        }
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = SoftBlueTint,
                            border = BorderStroke(1.dp, BorderBlue),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .alpha(pulseAlpha)
                                        .clip(CircleShape)
                                        .background(MissedCallRed)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = recordingState.formattedElapsed,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MissedCallRed,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(10.dp))
                                WaveformScrubBar(
                                    amplitudes = recordingState.amplitudes.ifEmpty { listOf(0.25f, 0.45f, 0.3f, 0.6f, 0.35f) },
                                    progress = 1f,
                                    activeColor = PrimaryBlue,
                                    inactiveColor = BorderBlue,
                                    onSeekFraction = {},
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = onStopToPreviewRecording,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(LoyalChatPrimaryGradient)
                                .testTag("vn_stop_preview_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Stop and listen to voice note",
                                tint = PureWhite
                            )
                        }
                    }
                }

                recordingState.hasPreview -> {
                    val isPlayingPreview = previewPlaybackState.activeKey == "composer_preview" && previewPlaybackState.isPlaying
                    val previewProgress = if (previewPlaybackState.activeKey == "composer_preview") previewPlaybackState.progress else 0f
                    val previewTimeLabel = if (previewPlaybackState.activeKey == "composer_preview" && previewPlaybackState.positionMs > 0L) {
                        "${formatDurationMs(previewPlaybackState.positionMs)} / ${recordingState.formattedPreviewDuration}"
                    } else {
                        recordingState.formattedPreviewDuration
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onCancelVoiceRecording,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("vn_discard_preview_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Discard voice note", tint = MissedCallRed)
                        }
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = PaleBlue,
                            border = BorderStroke(1.dp, BorderBlue),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = PrimaryBlue,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onTogglePreviewPlayback)
                                        .testTag("vn_preview_play_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlayingPreview) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (isPlayingPreview) "Pause preview" else "Listen before sending",
                                            tint = PureWhite,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    WaveformScrubBar(
                                        amplitudes = recordingState.amplitudes,
                                        progress = previewProgress,
                                        activeColor = PrimaryBlue,
                                        inactiveColor = BorderBlue,
                                        onSeekFraction = onSeekPreviewPlayback
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Listen before sending",
                                            fontSize = 10.sp,
                                            color = PrimaryBlue,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = previewTimeLabel,
                                            fontSize = 10.sp,
                                            color = SecondaryText
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = onSendVoiceNotePreview,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(LoyalChatPrimaryGradient)
                                .testTag("vn_send_preview_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send voice note",
                                tint = PureWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                showEmojiStickerTray = false
                                onAttachmentClick()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_attach_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add attachment",
                                tint = PrimaryBlue
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(22.dp),
                            color = PaleBlue,
                            border = BorderStroke(1.dp, BorderBlue)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (text.isEmpty()) {
                                        Text(
                                            text = if (editingMessage != null) "Edit message..." else "Type a message...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SecondaryText
                                        )
                                    }
                                    BasicTextField(
                                        value = text,
                                        onValueChange = onTextChange,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(PrimaryBlue),
                                        maxLines = 4,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("message_input")
                                    )
                                }
                                IconButton(
                                    onClick = { showEmojiStickerTray = !showEmojiStickerTray },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("emoji_sticker_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (showEmojiStickerTray) Icons.Filled.Keyboard else Icons.Filled.Mood,
                                        contentDescription = "Stickers and Emojis",
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(6.dp))

                        if (isSending) {
                            Box(
                                modifier = Modifier.size(44.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = PrimaryBlue,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else if (text.isBlank() && editingMessage == null) {
                            IconButton(
                                onClick = {
                                    showEmojiStickerTray = false
                                    onStartVoiceRecording()
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(SoftBlueTint)
                                    .testTag("record_voice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = "Record voice message",
                                    tint = PrimaryBlue
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    showEmojiStickerTray = false
                                    onSendClick()
                                },
                                enabled = text.isNotBlank(),
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(LoyalChatPrimaryGradient)
                                    .testTag("send_message_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = if (editingMessage != null) "Save edited message" else "Send message",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ContactCard(
    user: UserProfile,
    onProfileClick: () -> Unit,
    onActionClick: () -> Unit,
    actionLabel: String,
    isActionPrimary: Boolean = !user.isFollowing,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onProfileClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProfileAvatar(
                name = user.fullName,
                size = 50.dp,
                photoRes = user.photoRes,
                avatarUrl = user.avatarUrl,
                isOnline = user.isOnline,
                isBrand = user.isBrand,
                colorStart = user.avatarColorStart,
                colorEnd = user.avatarColorEnd
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = user.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (user.isVerified) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedBadge(size = 15.dp)
                    }
                }
                Text(
                    text = "${user.username} • ${user.location}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            if (isActionPrimary) {
                GradientButton(
                    text = actionLabel,
                    onClick = onActionClick,
                    height = 38.dp,
                    modifier = Modifier.widthIn(min = 90.dp)
                )
            } else {
                OutlinedButton(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderBlue),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryBlue),
                    modifier = Modifier.heightIn(min = 38.dp)
                ) {
                    Text(text = actionLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun CallHistoryItem(
    record: CallRecord,
    user: UserProfile?,
    onVoiceCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val directionColor = when (record.direction) {
        CallDirection.MISSED -> MissedCallRed
        CallDirection.INCOMING -> PrimaryBlue
        CallDirection.OUTGOING -> OutgoingCallTeal
    }
    val directionIcon = when (record.direction) {
        CallDirection.MISSED -> Icons.AutoMirrored.Filled.CallMissed
        CallDirection.INCOMING -> Icons.AutoMirrored.Filled.CallReceived
        CallDirection.OUTGOING -> Icons.AutoMirrored.Filled.CallMade
    }
    val directionLabel = when (record.direction) {
        CallDirection.MISSED -> "Missed"
        CallDirection.INCOMING -> "Incoming"
        CallDirection.OUTGOING -> "Outgoing"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                if (record.callType == CallType.VIDEO) onVideoCallClick() else onVoiceCallClick()
            },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProfileAvatar(
                name = record.contactName,
                size = 48.dp,
                photoRes = user?.photoRes,
                avatarUrl = user?.avatarUrl,
                isOnline = user?.isOnline ?: false,
                colorStart = user?.avatarColorStart ?: PrimaryBlue,
                colorEnd = user?.avatarColorEnd ?: PrimaryBlue
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.contactName,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (record.direction == CallDirection.MISSED) MissedCallRed else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = directionIcon,
                        contentDescription = directionLabel,
                        tint = directionColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    val typeText = if (record.callType == CallType.VIDEO) "Video Call" else directionLabel
                    val durationSuffix = if (record.duration != null) " (${record.duration})" else ""
                    Text(
                        text = "$typeText • ${record.timestamp}$durationSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                }
            }
            IconButton(
                onClick = if (record.callType == CallType.VIDEO) onVideoCallClick else onVoiceCallClick,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (record.callType == CallType.VIDEO) Icons.Filled.Videocam else Icons.Filled.Call,
                    contentDescription = if (record.callType == CallType.VIDEO) "Video call" else "Voice call",
                    tint = PrimaryBlue
                )
            }
        }
    }
}
