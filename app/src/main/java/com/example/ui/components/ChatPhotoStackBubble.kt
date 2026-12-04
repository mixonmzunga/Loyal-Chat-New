package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.ChatAttachmentMeta
import com.example.model.ChatMessage
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint
import java.time.Instant
import java.time.OffsetDateTime
import kotlin.math.abs

private const val PHOTO_STACK_WINDOW_MS = 120_000L

sealed interface ChatTimelineItem {
    val itemKey: String

    data class Single(val message: ChatMessage) : ChatTimelineItem {
        override val itemKey: String get() = message.id
    }

    data class PhotoStack(val messages: List<ChatMessage>) : ChatTimelineItem {
        override val itemKey: String get() = "photo_stack_${messages.first().id}"
        val isFromMe: Boolean get() = messages.first().isFromMe
        val senderName: String get() = messages.first().senderName
        val dateSeparator: String? get() = messages.firstNotNullOfOrNull { it.dateSeparator }
        val latestTimestamp: String get() = messages.last().timestamp
        val allRead: Boolean get() = messages.all { it.isRead }
        val replyToText: String?
            get() = messages.firstNotNullOfOrNull { it.replyToText?.takeIf(String::isNotBlank) }
        val caption: String?
            get() = messages.firstNotNullOfOrNull { msg -> meaningfulPhotoCaption(msg.text) }
        val reaction: String?
            get() = messages.firstNotNullOfOrNull { it.reaction }
    }

    data class VideoStack(val messages: List<ChatMessage>) : ChatTimelineItem {
        override val itemKey: String get() = "video_stack_${messages.first().id}"
        val isFromMe: Boolean get() = messages.first().isFromMe
        val senderName: String get() = messages.first().senderName
        val dateSeparator: String? get() = messages.firstNotNullOfOrNull { it.dateSeparator }
        val latestTimestamp: String get() = messages.last().timestamp
        val allRead: Boolean get() = messages.all { it.isRead }
        val replyToText: String?
            get() = messages.firstNotNullOfOrNull { it.replyToText?.takeIf(String::isNotBlank) }
        val caption: String?
            get() = messages.firstNotNullOfOrNull { msg ->
                meaningfulVideoCaption(msg.text, ChatAttachmentMeta.parse(msg.attachmentType).fileName ?: msg.attachmentName)
            }
        val reaction: String?
            get() = messages.firstNotNullOfOrNull { it.reaction }
    }
}

internal fun meaningfulPhotoCaption(text: String): String? {
    val trimmed = text.trim()
    return trimmed.takeIf {
        it.isNotEmpty() && it != "Photo" && it != "Shared an attachment"
    }
}

internal fun isStandalonePhotoMessage(message: ChatMessage): Boolean {
    if (message.attachmentUrl.isNullOrBlank()) return false
    if (message.isDeleted || message.isVoiceNote) return false
    val meta = ChatAttachmentMeta.parse(message.attachmentType)
    if (message.stickerId != null || meta.stickerId != null) return false
    val mime = meta.mimeType
    return mime.startsWith("image/") || mime.isBlank() || mime == "image"
}

internal fun isStandaloneVideoMessage(message: ChatMessage): Boolean {
    if (message.attachmentUrl.isNullOrBlank()) return false
    if (message.isDeleted || message.isVoiceNote) return false
    val meta = ChatAttachmentMeta.parse(message.attachmentType)
    if (message.stickerId != null || meta.stickerId != null) return false
    return meta.mimeType.startsWith("video/")
}

private fun parseCreatedAtMillis(raw: String?): Long? {
    if (raw.isNullOrBlank()) return null
    return runCatching { Instant.parse(raw).toEpochMilli() }
        .recoverCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
        .getOrNull()
}

private fun arePhotosWithinStackWindow(prev: ChatMessage, next: ChatMessage): Boolean {
    if (prev.isPending && next.isPending) return true
    val t1 = parseCreatedAtMillis(prev.rawCreatedAt)
    val t2 = parseCreatedAtMillis(next.rawCreatedAt)
    if (t1 != null && t2 != null) {
        return abs(t2 - t1) <= PHOTO_STACK_WINDOW_MS
    }
    return prev.timestamp.isNotBlank() && prev.timestamp == next.timestamp
}

/**
 * Groups consecutive standalone photo messages into [ChatTimelineItem.PhotoStack]
 * and consecutive standalone video messages into [ChatTimelineItem.VideoStack] (2+ items).
 * Single items and all other message types remain [ChatTimelineItem.Single].
 */
fun groupMessagesIntoTimeline(messages: List<ChatMessage>): List<ChatTimelineItem> {
    if (messages.isEmpty()) return emptyList()
    val result = mutableListOf<ChatTimelineItem>()
    val buffer = mutableListOf<ChatMessage>()
    var bufferKind = 0 // 0 = empty, 1 = photo, 2 = video

    fun flushBuffer() {
        when (buffer.size) {
            0 -> Unit
            1 -> result += ChatTimelineItem.Single(buffer.first())
            else -> result += if (bufferKind == 2) {
                ChatTimelineItem.VideoStack(buffer.toList())
            } else {
                ChatTimelineItem.PhotoStack(buffer.toList())
            }
        }
        buffer.clear()
        bufferKind = 0
    }

    for (msg in messages) {
        val kind = when {
            isStandalonePhotoMessage(msg) -> 1
            isStandaloneVideoMessage(msg) -> 2
            else -> 0
        }
        if (kind == 0) {
            flushBuffer()
            result += ChatTimelineItem.Single(msg)
            continue
        }
        val prev = buffer.lastOrNull()
        val hasOwnCaption = if (kind == 1) {
            meaningfulPhotoCaption(msg.text) != null
        } else {
            val fn = ChatAttachmentMeta.parse(msg.attachmentType).fileName ?: msg.attachmentName
            meaningfulVideoCaption(msg.text, fn) != null
        }
        val canMerge = prev != null &&
            bufferKind == kind &&
            prev.senderId == msg.senderId &&
            prev.isFromMe == msg.isFromMe &&
            msg.dateSeparator == null &&
            !hasOwnCaption &&
            arePhotosWithinStackWindow(prev, msg)

        if (canMerge) {
            buffer += msg
        } else {
            flushBuffer()
            buffer += msg
            bufferKind = kind
        }
    }
    flushBuffer()
    return result
}

@Composable
fun ChatPhotoStackBubble(
    stack: ChatTimelineItem.PhotoStack,
    showSenderName: Boolean,
    uploadingProgressByMsgId: Map<String, Float>,
    onOpenStack: (startIndex: Int) -> Unit,
    onRetryFailed: (List<ChatMessage>) -> Unit,
    onToggleReaction: (messageId: String, emoji: String) -> Unit,
    onReplyClick: ((ChatMessage) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val photos = stack.messages
    if (photos.isEmpty()) return

    var showReactionPicker by remember { mutableStateOf(false) }
    val pendingMsgs = remember(photos) { photos.filter { it.isPending } }
    val failedMsgs = remember(photos) { photos.filter { it.sendFailed } }
    val caption = stack.caption
    val primaryMsg = photos.first()

    val aggregateProgress = remember(pendingMsgs, uploadingProgressByMsgId) {
        if (pendingMsgs.isEmpty()) null
        else {
            val sum = photos.sumOf { msg ->
                when {
                    !msg.isPending && !msg.sendFailed -> 1.0
                    msg.isPending -> (uploadingProgressByMsgId[msg.id] ?: 0.08f).toDouble()
                    else -> 0.0
                }
            }
            (sum / photos.size.toDouble()).toFloat().coerceIn(0.04f, 1f)
        }
    }

    val stackHeight: Dp = if (photos.size >= 3) 204.dp else 188.dp
    val stackWidth: Dp = if (photos.size >= 3) 286.dp else 258.dp
    val captionOverlapTop: Dp = if (photos.size >= 3) 156.dp else 144.dp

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
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SoftBlueTint
                ) {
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

        if (!stack.replyToText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SoftBlueTint,
                border = BorderStroke(1.dp, BorderBlue),
                modifier = Modifier
                    .widthIn(max = 248.dp)
                    .padding(bottom = 4.dp)
            ) {
                Text(
                    text = "Replying to: ${stack.replyToText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PrimaryBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Layered fanned photo stack + overlapping floating caption card
        Box(
            modifier = Modifier
                .widthIn(max = 296.dp)
                .pointerInput(stack.itemKey, failedMsgs.size) {
                    detectTapGestures(
                        onTap = {
                            if (failedMsgs.isNotEmpty() && pendingMsgs.isEmpty()) {
                                onRetryFailed(failedMsgs)
                            } else {
                                onOpenStack(0)
                            }
                        },
                        onLongPress = { showReactionPicker = !showReactionPicker }
                    )
                }
                .testTag("chat_photo_stack_${primaryMsg.id}")
        ) {
            // Fanned overlapping photo cards (ZERO outer bubble background)
            Box(
                modifier = Modifier
                    .width(stackWidth)
                    .height(stackHeight)
                    .align(if (stack.isFromMe) Alignment.TopEnd else Alignment.TopStart)
            ) {
                if (photos.size >= 3) {
                    // Back-left card tilted counter-clockwise
                    FannedPhotoCard(
                        imageUrl = photos[0].attachmentUrl.orEmpty(),
                        rotationDeg = -9.5f,
                        shadowDp = 8.dp,
                        onClick = { onOpenStack(0) },
                        modifier = Modifier
                            .width(114.dp)
                            .height(168.dp)
                            .align(Alignment.TopStart)
                            .offset(x = 10.dp, y = 20.dp)
                    )
                    // Middle-center card slightly tilted clockwise, taller
                    FannedPhotoCard(
                        imageUrl = photos[1].attachmentUrl.orEmpty(),
                        rotationDeg = 2.0f,
                        shadowDp = 12.dp,
                        onClick = { onOpenStack(1) },
                        modifier = Modifier
                            .width(142.dp)
                            .height(172.dp)
                            .align(Alignment.TopCenter)
                            .offset(x = (-10).dp, y = 4.dp)
                    )
                    // Front-right card tilted clockwise
                    FannedPhotoCard(
                        imageUrl = photos[2].attachmentUrl.orEmpty(),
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
                    // 2-photo clean fan
                    FannedPhotoCard(
                        imageUrl = photos[0].attachmentUrl.orEmpty(),
                        rotationDeg = -7.5f,
                        shadowDp = 8.dp,
                        onClick = { onOpenStack(0) },
                        modifier = Modifier
                            .width(136.dp)
                            .height(164.dp)
                            .align(Alignment.TopStart)
                            .offset(x = 12.dp, y = 12.dp)
                    )
                    FannedPhotoCard(
                        imageUrl = photos[1].attachmentUrl.orEmpty(),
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

                // Centered dark frosted glass pill badge ("24 pictures")
                val badgeBrush = if (failedMsgs.isNotEmpty() && pendingMsgs.isEmpty()) {
                    Brush.verticalGradient(
                        listOf(MissedCallRed.copy(alpha = 0.88f), MissedCallRed.copy(alpha = 0.96f))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color(0x9E2B2B30), Color(0xC9141418))
                    )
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
                            if (failedMsgs.isNotEmpty() && pendingMsgs.isEmpty()) {
                                onRetryFailed(failedMsgs)
                            } else {
                                onOpenStack(0)
                            }
                        }
                        .testTag("photo_stack_count_badge_${primaryMsg.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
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
                                text = "${(aggregateProgress * 100).toInt()}% • ${photos.size} pictures",
                                color = PureWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        } else if (failedMsgs.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "Upload failed",
                                tint = PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Retry ${failedMsgs.size} failed",
                                color = PureWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = "${photos.size} pictures",
                                color = PureWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.1.sp
                            )
                        }
                    }
                }

                // If there is NO caption, place a compact translucent timestamp pill at bottom-right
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
                                text = when {
                                    failedMsgs.isNotEmpty() && pendingMsgs.isEmpty() -> "Failed"
                                    pendingMsgs.isNotEmpty() -> "Sending"
                                    else -> stack.latestTimestamp
                                },
                                fontSize = 10.sp,
                                color = PureWhite
                            )
                            if (stack.isFromMe && pendingMsgs.isEmpty()) {
                                Spacer(Modifier.width(3.dp))
                                Icon(
                                    imageVector = if (failedMsgs.isNotEmpty()) Icons.Filled.ErrorOutline else Icons.Filled.DoneAll,
                                    contentDescription = if (failedMsgs.isNotEmpty()) "Failed" else "Sent",
                                    tint = when {
                                        failedMsgs.isNotEmpty() -> Color(0xFFFCA5A5)
                                        stack.allRead -> Color(0xFF93C5FD)
                                        else -> PureWhite.copy(alpha = 0.78f)
                                    },
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Overlapping crisp rounded caption card beneath the fanned stack (matches reference)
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
                        .testTag("photo_stack_caption_${primaryMsg.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                lineHeight = 20.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = when {
                                    failedMsgs.isNotEmpty() && pendingMsgs.isEmpty() -> "Failed"
                                    pendingMsgs.isNotEmpty() -> "Sending"
                                    else -> stack.latestTimestamp
                                },
                                fontSize = 11.sp,
                                color = if (failedMsgs.isNotEmpty() && pendingMsgs.isEmpty()) MissedCallRed else SecondaryText
                            )
                            if (stack.isFromMe && pendingMsgs.isEmpty()) {
                                Spacer(Modifier.width(3.dp))
                                Icon(
                                    imageVector = if (failedMsgs.isNotEmpty()) Icons.Filled.ErrorOutline else Icons.Filled.DoneAll,
                                    contentDescription = if (failedMsgs.isNotEmpty()) "Failed" else "Sent",
                                    tint = when {
                                        failedMsgs.isNotEmpty() -> MissedCallRed
                                        stack.allRead -> PrimaryBlue
                                        else -> SecondaryText
                                    },
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (stack.reaction != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderBlue),
                shadowElevation = 2.dp,
                modifier = Modifier.padding(top = 3.dp, start = 8.dp, end = 8.dp)
            ) {
                Text(
                    text = stack.reaction!!,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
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
                            Icon(
                                Icons.AutoMirrored.Filled.Reply,
                                contentDescription = "Reply",
                                tint = PrimaryBlue,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FannedPhotoCard(
    imageUrl: String,
    rotationDeg: Float,
    shadowDp: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .graphicsLayer {
                rotationZ = rotationDeg
                shadowElevation = shadowDp.toPx()
                shape = cardShape
                clip = true
            }
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = imageUrl,
            contentDescription = "Stacked photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
