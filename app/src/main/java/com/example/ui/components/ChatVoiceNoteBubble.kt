package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.VoicePlaybackState
import com.example.audio.formatDurationMs
import com.example.model.ChatMessage
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint
import kotlin.math.abs

@Composable
fun ChatVoiceNoteBubble(
    message: ChatMessage,
    fallbackDuration: String?,
    playbackState: VoicePlaybackState,
    uploadProgress: Float?,
    onPlayPause: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onCycleSpeed: () -> Unit,
    onRetryClick: (() -> Unit)?,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.35f || isSystemInDarkTheme()
    val isActive = playbackState.activeKey == message.id
    val isPlayingThis = isActive && playbackState.isPlaying
    val isLoadingThis = isActive && playbackState.isLoading
    val progress = if (isActive) playbackState.progress else 0f

    val displayDuration = when {
        message.isPending && uploadProgress != null -> "${(uploadProgress * 100).toInt().coerceIn(0, 100)}%"
        isActive && playbackState.durationMs > 0L -> {
            if (isPlayingThis) formatDurationMs(playbackState.positionMs)
            else formatDurationMs(playbackState.durationMs)
        }
        else -> message.voiceDuration ?: fallbackDuration ?: "0:04"
    }

    val bars = remember(message.id) { buildOrganicVoiceWaveform(message.id, count = 32) }

    // Soft pale-ice frosted pill matching the reference screenshot
    val pillBg = when {
        isDark && message.isFromMe -> Color(0xFF1F3448)
        isDark -> Color(0xFF1C2430)
        message.isFromMe -> Color(0xFFEAF6FD)
        else -> Color(0xFFF6FAFD)
    }
    val pillBorder = when {
        isDark -> PureWhite.copy(alpha = 0.14f)
        else -> PureWhite.copy(alpha = 0.90f)
    }
    val primaryInk = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0A1118)
    val unplayedBarColor = if (isDark) Color(0xFF64748B) else Color(0xFFA8B7C0)
    val speedPillBg = if (isDark) Color(0xFF0F172A) else PureWhite
    val speedPillText = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0A1118)

    Column(
        modifier = modifier,
        horizontalAlignment = if (message.isFromMe) Alignment.End else Alignment.Start
    ) {
        if (!message.replyToText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SoftBlueTint,
                border = BorderStroke(1.dp, BorderBlue),
                modifier = Modifier
                    .widthIn(max = 260.dp)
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

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = pillBg,
            border = BorderStroke(1.dp, pillBorder),
            shadowElevation = if (isDark) 2.dp else 3.dp,
            modifier = Modifier
                .widthIn(min = 264.dp, max = 312.dp)
                .pointerInput(message.id, message.sendFailed) {
                    detectTapGestures(
                        onTap = {
                            if (message.sendFailed && onRetryClick != null) onRetryClick()
                        },
                        onLongPress = { onLongPress() }
                    )
                }
                .testTag("chat_voice_pill_${message.id}")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Clean minimal Play / Pause button (no circle background, exact match to screenshot)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (message.sendFailed && onRetryClick != null) onRetryClick()
                                else onPlayPause()
                            }
                            .semantics {
                                contentDescription = if (isPlayingThis) "Pause voice note" else "Play voice note"
                            }
                            .testTag("voice_play_button_${message.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isLoadingThis -> {
                                CircularProgressIndicator(
                                    strokeWidth = 2.2.dp,
                                    color = primaryInk,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            isPlayingThis -> {
                                // Crisp rounded twin vertical pause bars matching reference image
                                Canvas(modifier = Modifier.size(width = 16.dp, height = 20.dp)) {
                                    val barW = size.width * 0.34f
                                    val radius = CornerRadius(barW / 2f, barW / 2f)
                                    drawRoundRect(
                                        color = primaryInk,
                                        topLeft = Offset(0f, 0f),
                                        size = Size(barW, size.height),
                                        cornerRadius = radius
                                    )
                                    drawRoundRect(
                                        color = primaryInk,
                                        topLeft = Offset(size.width - barW, 0f),
                                        size = Size(barW, size.height),
                                        cornerRadius = radius
                                    )
                                }
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = primaryInk,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(2.dp))

                    // Tall, dense symmetric rounded waveform with tap & drag scrubbing
                    PillVoiceWaveform(
                        amplitudes = bars,
                        progress = progress,
                        playedColor = primaryInk,
                        unplayedColor = unplayedBarColor,
                        onSeekFraction = onSeekFraction,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    )

                    Spacer(Modifier.width(12.dp))

                    // Right column: duration above crisp white "1x" speed pill
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = displayDuration,
                            color = primaryInk,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            onClick = onCycleSpeed,
                            shape = RoundedCornerShape(50),
                            color = speedPillBg,
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .height(25.dp)
                                .widthIn(min = 42.dp)
                                .testTag("voice_speed_button_${message.id}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = playbackState.speedLabel,
                                    color = speedPillText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (message.isPending) {
                    val mod = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 5.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                    if (uploadProgress != null) {
                        LinearProgressIndicator(
                            progress = { uploadProgress.coerceIn(0.04f, 1f) },
                            color = PrimaryBlue,
                            trackColor = unplayedBarColor.copy(alpha = 0.35f),
                            modifier = mod
                        )
                    } else {
                        LinearProgressIndicator(
                            color = PrimaryBlue,
                            trackColor = unplayedBarColor.copy(alpha = 0.35f),
                            modifier = mod
                        )
                    }
                }
            }
        }

        // Subtle timestamp + read receipt tucked cleanly under the floating pill
        Spacer(Modifier.height(3.dp))
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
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
                    contentDescription = if (message.sendFailed) "Failed" else "Sent",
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

@Composable
private fun PillVoiceWaveform(
    amplitudes: List<Float>,
    progress: Float,
    playedColor: Color,
    unplayedColor: Color,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onSeekFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        onSeekFraction((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
    ) {
        if (amplitudes.isEmpty()) return@Canvas
        val count = amplitudes.size
        val step = size.width / count.toFloat()
        val barWidth = (step * 0.48f).coerceIn(1.8.dp.toPx(), 3.2.dp.toPx())
        val minBarHeight = barWidth
        val maxBarHeight = size.height * 0.90f
        val centerY = size.height / 2f
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (i in 0 until count) {
            val frac = (i + 0.5f) / count.toFloat()
            val amp = amplitudes[i].coerceIn(0f, 1f)
            val barH = minBarHeight + (maxBarHeight - minBarHeight) * amp
            val x = i * step + (step - barWidth) / 2f
            val y = centerY - barH / 2f
            val isPlayed = progress > 0f && frac <= progress
            drawRoundRect(
                color = if (isPlayed) playedColor else unplayedColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = corner
            )
        }
    }
}

private fun buildOrganicVoiceWaveform(seedKey: String, count: Int): List<Float> {
    var seed = seedKey.hashCode().toLong()
    val raw = FloatArray(count) { i ->
        seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
        val rnd = (abs(seed) % 1000L) / 1000f
        when {
            i == 0 -> 0.04f
            i == 1 -> 0.14f
            i == count - 1 -> 0.32f
            i == count - 2 -> 0.50f
            else -> {
                // Smooth vocal envelope clusters (matches the natural rise-dip-rise look in screenshot)
                val envelope = 0.45f + 0.50f * kotlin.math.abs(kotlin.math.sin(i * 0.24)).toFloat()
                (envelope * (0.48f + 0.52f * rnd)).coerceIn(0.18f, 1f)
            }
        }
    }
    return raw.toList()
}
