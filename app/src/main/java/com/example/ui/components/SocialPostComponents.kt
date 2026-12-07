package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.PostComment
import com.example.model.UserProfile
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SkyBlue
import java.util.Locale

enum class PostReaction(
    val label: String,
    val emoji: String,
    val accentColor: Color
) {
    LIKE("Like", "👍", Color(0xFF1877F2)),
    LOVE("Love", "❤️", Color(0xFFF33E58)),
    HAHA("Haha", "😆", Color(0xFFF7B125)),
    WOW("Wow", "😮", Color(0xFFF7B125)),
    SAD("Sad", "😢", Color(0xFFF7B125)),
    ANGRY("Angry", "😡", Color(0xFFE9710F))
}

enum class CommentSortOrder(val label: String) {
    MOST_RELEVANT("Most Relevant"),
    NEWEST("Newest"),
    ALL_COMMENTS("All Comments")
}

private val SocialBlueLight = Color(0xFF365899)
private val SocialCoralHighlight = Color(0xFFE0663E)
private val CommentBubbleBgLight = Color(0xFFF0F2F5)
private val ActionBarTextLight = Color(0xFF606770)
private val DividerGrayLight = Color(0xFFE4E6EB)

private val QuickCommentEmojis = listOf(
    "❤️", "🙌", "🔥", "👏", "🎉", "😊", "😆", "🙏",
    "👍", "💯", "😍", "😂", "🏆", "✨", "💪", "💐"
)

private val QuickCelebrateChips = listOf(
    "Congrats! 🎉",
    "Congratulations! 👏",
    "So proud of you! ❤️",
    "Amen! 🙏",
    "Awesome! 🔥"
)

private val HighlightTokenRegex = Regex(
    pattern = "(#[A-Za-z0-9_]+)|\\b(congrats|congratulations|awesome|blessed|hallelujah|amen)\\b",
    option = RegexOption.IGNORE_CASE
)

fun formatCompactSocialCount(count: Int): String = when {
    count >= 1_000_000 -> {
        val m = count / 1_000_000.0
        String.format(Locale.US, if (m >= 10) "%.0fM" else "%.1fM", m).replace(".0M", "M")
    }
    count >= 1_000 -> {
        val k = count / 1_000.0
        String.format(Locale.US, if (k >= 10) "%.0fK" else "%.1fK", k).replace(".0K", "K")
    }
    else -> count.toString()
}

@Composable
fun ReactionBadgeStack(
    likesCount: Int,
    selectedReaction: PostReaction? = null,
    badgeSize: Dp = 19.dp,
    modifier: Modifier = Modifier
) {
    val ringColor = MaterialTheme.colorScheme.surface
    val badges = remember(likesCount, selectedReaction) {
        buildList {
            if (selectedReaction != null) add(selectedReaction)
            if (PostReaction.LIKE !in this) add(PostReaction.LIKE)
            if (likesCount >= 3 && PostReaction.LOVE !in this) add(PostReaction.LOVE)
            if (likesCount >= 10 && PostReaction.HAHA !in this) add(PostReaction.HAHA)
        }.take(3)
    }

    val overlapStep = badgeSize * 0.72f
    val totalWidth = badgeSize + overlapStep * (badges.size - 1).coerceAtLeast(0)

    Box(
        modifier = modifier
            .width(totalWidth)
            .height(badgeSize),
        contentAlignment = Alignment.CenterStart
    ) {
        badges.forEachIndexed { idx, reaction ->
            Box(
                modifier = Modifier
                    .offset(x = overlapStep * idx)
                    .zIndex((badges.size - idx).toFloat())
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(ringColor)
                    .padding(1.3.dp)
                    .clip(CircleShape)
                    .background(
                        when (reaction) {
                            PostReaction.LIKE -> Color(0xFF1877F2)
                            PostReaction.LOVE -> Color(0xFFF33E58)
                            else -> Color(0xFFFFDA6B)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when (reaction) {
                    PostReaction.LIKE -> Icon(
                        imageVector = Icons.Filled.ThumbUp,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(badgeSize * 0.54f)
                    )
                    PostReaction.LOVE -> Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(badgeSize * 0.54f)
                    )
                    else -> Text(
                        text = reaction.emoji,
                        fontSize = (badgeSize.value * 0.56f).sp,
                        lineHeight = (badgeSize.value * 0.62f).sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PostEngagementFooter(
    postId: String,
    likesCount: Int,
    commentsCount: Int,
    sharesCount: Int,
    isLiked: Boolean,
    isSaved: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onViewCommentsClick: () -> Unit,
    onShareClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedReaction by remember(postId) { mutableStateOf<PostReaction?>(if (isLiked) PostReaction.LIKE else null) }
    var showReactionPicker by remember(postId) { mutableStateOf(false) }

    val activeReaction = if (isLiked) (selectedReaction ?: PostReaction.LIKE) else null
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val dividerColor = if (isDark) MaterialTheme.colorScheme.outlineVariant else DividerGrayLight
    val mutedTextColor = if (isDark) SecondaryText else ActionBarTextLight

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isCompactCard = maxWidth < 316.dp
        val actionFontSize = if (isCompactCard) 11.5.sp else 13.sp
        val actionIconSize = if (isCompactCard) 17.dp else 19.dp
        val actionGap = if (isCompactCard) 3.dp else 5.dp
        val pickerEmojiBoxSize = if (isCompactCard) 32.dp else 38.dp
        val pickerEmojiFontSize = if (isCompactCard) 19.sp else 23.sp

        Column(modifier = Modifier.fillMaxWidth()) {
            // Stats Summary Row (overlapping reaction icons + count | Comments + Shares)
            if (likesCount > 0 || commentsCount > 0 || sharesCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (likesCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            ReactionBadgeStack(
                                likesCount = likesCount,
                                selectedReaction = activeReaction,
                                badgeSize = 19.dp
                            )
                            Text(
                                text = formatCompactSocialCount(likesCount),
                                fontSize = 12.5.sp,
                                color = mutedTextColor,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (commentsCount > 0) {
                            val label = if (commentsCount == 1) "1 Comment" else "${formatCompactSocialCount(commentsCount)} Comments"
                            Text(
                                text = label,
                                fontSize = 12.5.sp,
                                color = mutedTextColor,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onViewCommentsClick)
                                    .padding(horizontal = 2.dp, vertical = 1.dp)
                                    .testTag("view_comments_$postId")
                            )
                        }
                        if (sharesCount > 0) {
                            val label = if (sharesCount == 1) "1 Share" else "${formatCompactSocialCount(sharesCount)} Shares"
                            Text(
                                text = label,
                                fontSize = 12.5.sp,
                                color = mutedTextColor
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(10.dp))
            }

            HorizontalDivider(thickness = 0.8.dp, color = dividerColor)

            // 3-Column Facebook-style Action Row + compact Save bookmark
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Like (tap to toggle, long-press for 6-reaction picker)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .combinedClickable(
                            onClick = {
                                showReactionPicker = false
                                if (isLiked) {
                                    selectedReaction = null
                                    onLikeClick()
                                } else {
                                    selectedReaction = PostReaction.LIKE
                                    onLikeClick()
                                }
                            },
                            onLongClick = { showReactionPicker = true }
                        )
                        .padding(vertical = 8.dp)
                        .testTag("like_button_$postId")
                ) {
                    if (activeReaction != null && activeReaction != PostReaction.LIKE) {
                        Text(text = activeReaction.emoji, fontSize = if (isCompactCard) 14.sp else 16.sp)
                    } else {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = "Like",
                            tint = if (isLiked) PostReaction.LIKE.accentColor else mutedTextColor,
                            modifier = Modifier.size(actionIconSize)
                        )
                    }
                    Spacer(Modifier.width(actionGap))
                    Text(
                        text = activeReaction?.label ?: "Like",
                        fontSize = actionFontSize,
                        fontWeight = if (isLiked) FontWeight.SemiBold else FontWeight.Medium,
                        color = activeReaction?.accentColor ?: mutedTextColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Comment (opens typing keyboard immediately)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1.18f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            showReactionPicker = false
                            onCommentClick()
                        }
                        .padding(vertical = 8.dp)
                        .testTag("comment_button_$postId")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Comment",
                        tint = mutedTextColor,
                        modifier = Modifier.size(actionIconSize)
                    )
                    Spacer(Modifier.width(actionGap))
                    Text(
                        text = "Comment",
                        fontSize = actionFontSize,
                        fontWeight = FontWeight.Medium,
                        color = mutedTextColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Share
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(0.96f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            showReactionPicker = false
                            onShareClick()
                        }
                        .padding(vertical = 8.dp)
                        .testTag("share_button_$postId")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Share",
                        tint = mutedTextColor,
                        modifier = Modifier.size(actionIconSize + 1.dp)
                    )
                    Spacer(Modifier.width(actionGap))
                    Text(
                        text = "Share",
                        fontSize = actionFontSize,
                        fontWeight = FontWeight.Medium,
                        color = mutedTextColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Compact Save / Bookmark slot on far right
                IconButton(
                    onClick = {
                        showReactionPicker = false
                        onSaveClick()
                    },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("save_post_button_$postId")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = if (isSaved) "Saved" else "Save post",
                        tint = if (isSaved) PrimaryBlue else mutedTextColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Floating 6-reaction picker pill above the Like button on long-press
        AnimatedVisibility(
            visible = showReactionPicker,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(y = (-42).dp)
                .zIndex(10f)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, dividerColor),
                modifier = Modifier.shadow(10.dp, RoundedCornerShape(50))
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = if (isCompactCard) 6.dp else 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactCard) 2.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PostReaction.entries.forEach { reaction ->
                        Box(
                            modifier = Modifier
                                .size(pickerEmojiBoxSize)
                                .clip(CircleShape)
                                .clickable {
                                    selectedReaction = reaction
                                    showReactionPicker = false
                                    if (!isLiked) onLikeClick()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = reaction.emoji, fontSize = pickerEmojiFontSize)
                        }
                    }
                    IconButton(
                        onClick = { showReactionPicker = false },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close reactions",
                            tint = SecondaryText,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Facebook-style rounded gray comment bubble with inline bold blue author name,
 * optional "Top Fan" diamond micro-badge, auto-highlighted #hashtags and celebratory
 * words ("Congrats", "Congratulations"), floating bottom-right overlapping reaction pill,
 * and compact Like · Reply · Time action strip below.
 */
@Composable
fun SocialCommentBubble(
    comment: PostComment,
    author: UserProfile?,
    onLikeClick: () -> Unit,
    onReplyClick: () -> Unit,
    modifier: Modifier = Modifier,
    isReply: Boolean = false,
    isOwnComment: Boolean = false,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f || isSystemInDarkTheme() && MaterialTheme.colorScheme.surface.red < 0.2f
    val bubbleBg = if (isDark) MaterialTheme.colorScheme.surfaceVariant else CommentBubbleBgLight
    val nameColor = if (isDark) SkyBlue else SocialBlueLight
    val actionColor = if (isDark) SkyBlue else SocialBlueLight
    val bodyColor = MaterialTheme.colorScheme.onSurface
    val isTopFan = !isReply && (author?.isVerified == true || comment.likesCount >= 10)
    val avatarSize = if (isReply) 28.dp else 36.dp

    val annotatedComment = remember(comment.authorName, comment.text, comment.replyToName, nameColor, bodyColor) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = nameColor, fontWeight = FontWeight.Bold)) {
                append(comment.authorName)
            }
            append(" ")
            val replyTo = comment.replyToName
            if (!replyTo.isNullOrBlank() && isReply) {
                withStyle(SpanStyle(color = nameColor, fontWeight = FontWeight.SemiBold)) {
                    append(replyTo)
                }
                append(" ")
            }
            val raw = comment.text
            var cursor = 0
            HighlightTokenRegex.findAll(raw).forEach { match ->
                if (match.range.first > cursor) {
                    withStyle(SpanStyle(color = bodyColor)) {
                        append(raw.substring(cursor, match.range.first))
                    }
                }
                val token = match.value
                val style = if (token.startsWith("#")) {
                    SpanStyle(color = nameColor, fontWeight = FontWeight.Medium)
                } else {
                    SpanStyle(color = SocialCoralHighlight, fontWeight = FontWeight.SemiBold)
                }
                withStyle(style) { append(token) }
                cursor = match.range.last + 1
            }
            if (cursor < raw.length) {
                withStyle(SpanStyle(color = bodyColor)) {
                    append(raw.substring(cursor))
                }
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = if (isReply) 42.dp else 0.dp),
        verticalAlignment = Alignment.Top
    ) {
        ProfileAvatar(
            name = comment.authorName,
            size = avatarSize,
            photoRes = author?.photoRes,
            avatarUrl = author?.avatarUrl,
            isOnline = false,
            colorStart = author?.avatarColorStart ?: PrimaryBlue,
            colorEnd = author?.avatarColorEnd ?: SkyBlue
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = bubbleBg,
                    modifier = Modifier
                        .widthIn(min = 120.dp)
                        .padding(end = if (comment.likesCount > 0) 6.dp else 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = if (comment.likesCount > 0) 11.dp else 9.dp
                        )
                    ) {
                        if (isTopFan) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(bottom = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Diamond,
                                    contentDescription = null,
                                    tint = Color(0xFF606770),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Top Fan",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isDark) SecondaryText else Color(0xFF606770)
                                )
                            }
                        }
                        Text(
                            text = annotatedComment,
                            fontSize = 13.5.sp,
                            lineHeight = 18.5.sp
                        )
                    }
                }

                // Floating overlapping reaction pill at bottom-right of bubble
                if (comment.likesCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(y = 9.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            ReactionBadgeStack(
                                likesCount = if (comment.likesCount >= 5) 5 else 1,
                                badgeSize = 15.dp
                            )
                            Text(
                                text = formatCompactSocialCount(comment.likesCount),
                                fontSize = 11.sp,
                                color = if (isDark) SecondaryText else Color(0xFF606770),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(end = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (comment.likesCount > 0) 6.dp else 4.dp))

            // Compact action strip: Like · Reply · 3h · Edit · Delete
            Row(
                modifier = Modifier.padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (comment.isLiked) "Liked" else "Like",
                    fontSize = 12.sp,
                    fontWeight = if (comment.isLiked) FontWeight.Bold else FontWeight.Medium,
                    color = if (comment.isLiked) PostReaction.LIKE.accentColor else actionColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onLikeClick)
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                )
                Text("·", fontSize = 11.sp, color = SecondaryText)
                Text(
                    text = "Reply",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = actionColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onReplyClick)
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                )
                Text("·", fontSize = 11.sp, color = SecondaryText)
                Text(
                    text = comment.timestamp + if (comment.isEdited) " · Edited" else "",
                    fontSize = 11.5.sp,
                    color = SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isOwnComment && onEditClick != null) {
                    Text("·", fontSize = 11.sp, color = SecondaryText)
                    Text(
                        text = "Edit",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = actionColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onEditClick)
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                    )
                }
                if (isOwnComment && onDeleteClick != null) {
                    Text("·", fontSize = 11.sp, color = SecondaryText)
                    Text(
                        text = "Delete",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MissedCallRed,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onDeleteClick)
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CommentRepliesToggleRow(
    repliesCount: Int,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val linkColor = if (isDark) SkyBlue else SocialBlueLight
    Row(
        modifier = modifier
            .padding(start = 46.dp, top = 4.dp, bottom = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.SubdirectoryArrowRight,
            contentDescription = null,
            tint = linkColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = when {
                expanded -> "Hide replies"
                repliesCount == 1 -> "1 Reply"
                else -> "$repliesCount Replies"
            },
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = linkColor
        )
    }
}

/**
 * Clean Facebook-style rounded pill comment composer with working Emoji tray
 * and Quick Celebration / Sticker phrase picker.
 */
@Composable
fun SocialCommentComposerBar(
    currentUser: UserProfile,
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    replyToName: String? = null,
    onCancelReply: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val pillBg = if (isDark) MaterialTheme.colorScheme.surfaceVariant else Color(0xFFF2F3F5)
    val pillBorder = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFD8DADF)
    val iconTint = if (isDark) SecondaryText else Color(0xFF606770)

    var showEmojiTray by remember { mutableStateOf(false) }
    var showQuickChips by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!replyToName.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Replying to $replyToName",
                    fontSize = 12.sp,
                    color = PrimaryBlue,
                    fontWeight = FontWeight.Medium
                )
                if (onCancelReply != null) {
                    Text(
                        text = "Cancel",
                        fontSize = 12.sp,
                        color = SecondaryText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onCancelReply)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProfileAvatar(
                name = currentUser.fullName.ifBlank { "You" },
                size = 34.dp,
                photoRes = currentUser.photoRes,
                avatarUrl = currentUser.avatarUrl
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(pillBg)
                    .border(1.dp, pillBorder, RoundedCornerShape(24.dp))
                    .padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = if (replyToName != null) "Write a reply..." else "Write a comment...",
                            fontSize = 14.sp,
                            color = SecondaryText
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(PrimaryBlue),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Send
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (value.isNotBlank()) {
                                    showEmojiTray = false
                                    showQuickChips = false
                                    onSend()
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                            .testTag("social_comment_input")
                    )
                }

                IconButton(
                    onClick = {
                        showEmojiTray = !showEmojiTray
                        if (showEmojiTray) showQuickChips = false
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mood,
                        contentDescription = "Insert emoji",
                        tint = if (showEmojiTray) PrimaryBlue else iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = {
                        showQuickChips = !showQuickChips
                        if (showQuickChips) showEmojiTray = false
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EmojiEmotions,
                        contentDescription = "Quick reaction replies",
                        tint = if (showQuickChips) PrimaryBlue else iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (value.isNotBlank()) {
                    IconButton(
                        onClick = {
                            showEmojiTray = false
                            showQuickChips = false
                            onSend()
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("social_comment_send")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Post comment",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = showEmojiTray) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 42.dp, top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuickCommentEmojis.forEach { emoji ->
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(pillBg)
                            .clickable { onValueChange(value + emoji) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = emoji, fontSize = 18.sp)
                    }
                }
            }
        }

        AnimatedVisibility(visible = showQuickChips) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 42.dp, top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickCelebrateChips.forEach { phrase ->
                    Surface(
                        onClick = {
                            onValueChange(if (value.isBlank()) phrase else "$value $phrase")
                            showQuickChips = false
                        },
                        shape = RoundedCornerShape(50),
                        color = pillBg,
                        border = BorderStroke(0.8.dp, pillBorder)
                    ) {
                        Text(
                            text = phrase,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}
