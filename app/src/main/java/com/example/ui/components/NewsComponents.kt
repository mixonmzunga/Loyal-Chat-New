package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.AppNotification
import com.example.model.NewsPost
import com.example.model.NotificationType
import com.example.model.PostComment
import com.example.model.PostVisualType
import com.example.model.TrendingTopic
import com.example.model.UserProfile
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LoyalChatHeroGradient
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PaleBlue
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftBlueTint

@Composable
fun NewsPostCard(
    post: NewsPost,
    author: UserProfile?,
    onPostClick: () -> Unit,
    onAuthorClick: () -> Unit,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onSaveClick: () -> Unit,
    onPollVote: (String) -> Unit,
    modifier: Modifier = Modifier,
    isOwnPost: Boolean = false,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    onReportClick: (() -> Unit)? = null
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onPostClick)
            .testTag("news_post_${post.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Author Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatar(
                    name = post.authorName,
                    size = 44.dp,
                    photoRes = author?.photoRes,
                    avatarUrl = author?.avatarUrl,
                    isOnline = author?.isOnline ?: false,
                    isBrand = author?.isBrand ?: false,
                    colorStart = author?.avatarColorStart ?: PrimaryBlue,
                    colorEnd = author?.avatarColorEnd ?: SkyBlue,
                    onClick = onAuthorClick
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onAuthorClick)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = post.authorName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (post.isVerified) {
                            Spacer(Modifier.width(4.dp))
                            VerifiedBadge(size = 15.dp)
                        }
                    }
                    Text(
                        text = "${post.authorUsername} • ${post.postedAt}" + if (post.isEdited) " • Edited" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = "Post options",
                            tint = SecondaryText
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (post.isSaved) "Remove from Saved" else "Save Post") },
                            onClick = {
                                menuExpanded = false
                                onSaveClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("View Profile") },
                            onClick = {
                                menuExpanded = false
                                onAuthorClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share Post") },
                            onClick = {
                                menuExpanded = false
                                onShareClick()
                            }
                        )
                        if (isOwnPost && onEditClick != null) {
                            DropdownMenuItem(
                                text = { Text("Edit Post") },
                                onClick = {
                                    menuExpanded = false
                                    onEditClick()
                                }
                            )
                        }
                        if (isOwnPost && onDeleteClick != null) {
                            DropdownMenuItem(
                                text = { Text("Delete Post", color = MissedCallRed) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteClick()
                                }
                            )
                        }
                        if (!isOwnPost && onReportClick != null) {
                            DropdownMenuItem(
                                text = { Text("Report Post", color = MissedCallRed) },
                                onClick = {
                                    menuExpanded = false
                                    onReportClick()
                                }
                            )
                        }
                    }
                }
            }

            if (post.locationTag != null || post.feelingTag != null) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (post.locationTag != null) {
                        Surface(shape = RoundedCornerShape(10.dp), color = PaleBlue) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(post.locationTag, style = MaterialTheme.typography.labelSmall, color = PrimaryBlue)
                            }
                        }
                    }
                    if (post.feelingTag != null) {
                        Surface(shape = RoundedCornerShape(10.dp), color = SoftBlueTint) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mood,
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(post.feelingTag, style = MaterialTheme.typography.labelSmall, color = PrimaryBlue)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = post.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Post Visual
            when (post.visualType) {
                PostVisualType.DRAWABLE_IMAGE -> {
                    val remoteUrls = post.mediaUrls.ifEmpty {
                        listOfNotNull(post.mediaUrl?.takeIf { it.isNotBlank() })
                    }
                    if (remoteUrls.size > 1) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            remoteUrls.forEach { url ->
                                AsyncImage(
                                    model = url,
                                    contentDescription = "Post photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(240.dp)
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                            }
                        }
                    } else if (remoteUrls.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        AsyncImage(
                            model = remoteUrls.first(),
                            contentDescription = "Post photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(205.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    } else if (post.imageRes != null) {
                        Spacer(Modifier.height(12.dp))
                        Image(
                            painter = painterResource(id = post.imageRes),
                            contentDescription = "Post visual",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                }
                PostVisualType.VIDEO_PREVIEW -> {
                    val hasRemote = !post.mediaUrl.isNullOrBlank()
                    if (hasRemote || post.imageRes != null) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(DeepNavy)
                        ) {
                            if (hasRemote) {
                                AsyncImage(
                                    model = post.mediaUrl,
                                    contentDescription = "Video preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize()
                                )
                            } else if (post.imageRes != null) {
                                Image(
                                    painter = painterResource(id = post.imageRes),
                                    contentDescription = "Video preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(DeepNavy.copy(alpha = 0.28f))
                            )
                            Surface(
                                shape = CircleShape,
                                color = PureWhite.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .size(54.dp)
                                    .align(Alignment.Center)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Play video",
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            if (post.videoDuration != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = DeepNavy.copy(alpha = 0.78f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = post.videoDuration,
                                        color = PureWhite,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                PostVisualType.LOYALCHAT_PROMO -> {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(LoyalChatHeroGradient)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = PureWhite,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                                    LoyalChatLogo(size = 44.dp, useWhiteBorder = true)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            LoyalChatWordmark(fontSize = 22.sp, lightModeOnDarkBg = true)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = post.promoHeadline ?: "Connect. Share. Grow Together.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PureWhite.copy(alpha = 0.92f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                PostVisualType.INSPIRATIONAL_CARD -> {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(DeepNavy, PrimaryBlue, SkyBlue)
                                )
                            )
                            .padding(22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "“${post.promoHeadline ?: post.content}”",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                PostVisualType.POLL -> {
                    Spacer(Modifier.height(12.dp))
                    val totalVotes = post.pollOptions.sumOf { it.votes }.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        post.pollOptions.forEach { option ->
                            val isSelected = post.selectedPollOptionId == option.id
                            val pct = ((option.votes * 100f) / totalVotes).toInt()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) SoftBlueTint else PaleBlue,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) PrimaryBlue else BorderBlue
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onPollVote(option.id) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = option.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (post.selectedPollOptionId != null) {
                                        Text(
                                            text = "$pct%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = PrimaryBlue
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                PostVisualType.NONE -> Unit
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(6.dp))

            // Actions Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onLikeClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("like_button_${post.id}")
                ) {
                    Icon(
                        imageVector = if (post.isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (post.isLiked) MissedCallRed else SecondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = post.likesCount.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (post.isLiked) MissedCallRed else SecondaryText
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCommentClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Comments",
                        tint = SecondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = post.commentsCount.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = SecondaryText
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onShareClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share",
                        tint = SecondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = post.sharesCount.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = SecondaryText
                    )
                }

                IconButton(
                    onClick = onSaveClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (post.isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = "Save post",
                        tint = if (post.isSaved) PrimaryBlue else SecondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CommentCard(
    comment: PostComment,
    author: UserProfile?,
    onLikeClick: () -> Unit,
    onReplyClick: () -> Unit,
    modifier: Modifier = Modifier,
    isOwnComment: Boolean = false,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            ProfileAvatar(
                name = comment.authorName,
                size = 38.dp,
                photoRes = author?.photoRes,
                avatarUrl = author?.avatarUrl,
                isOnline = author?.isOnline ?: false,
                colorStart = author?.avatarColorStart ?: PrimaryBlue,
                colorEnd = author?.avatarColorEnd ?: SkyBlue
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = comment.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = comment.timestamp + if (comment.isEdited) " • Edited" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryText
                    )
                }
                if (comment.replyToName != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Replying to ${comment.replyToName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryBlue
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = comment.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onLikeClick)
                            .padding(vertical = 2.dp, horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (comment.isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Like comment",
                            tint = if (comment.isLiked) MissedCallRed else SecondaryText,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = comment.likesCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (comment.isLiked) MissedCallRed else SecondaryText
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onReplyClick)
                            .padding(vertical = 2.dp, horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = "Reply",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Reply",
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryBlue
                        )
                    }
                    if (isOwnComment && onEditClick != null) {
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryBlue,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onEditClick)
                                .padding(vertical = 2.dp, horizontal = 4.dp)
                        )
                    }
                    if (isOwnComment && onDeleteClick != null) {
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelSmall,
                            color = MissedCallRed,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onDeleteClick)
                                .padding(vertical = 2.dp, horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationItem(
    notification: AppNotification,
    actor: UserProfile?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeIcon = when (notification.type) {
        NotificationType.LIKE -> Icons.Filled.Favorite
        NotificationType.COMMENT -> Icons.Filled.ChatBubble
        NotificationType.FOLLOW -> Icons.Filled.PersonAdd
        NotificationType.MENTION -> Icons.Filled.AlternateEmail
        NotificationType.MESSAGE -> Icons.Filled.ChatBubble
        NotificationType.OFFICIAL -> Icons.Filled.Campaign
    }
    val badgeColor = when (notification.type) {
        NotificationType.LIKE -> MissedCallRed
        else -> PrimaryBlue
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (!notification.isRead) SoftBlueTint.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (!notification.isRead) PrimaryBlue.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                ProfileAvatar(
                    name = notification.actorName,
                    size = 48.dp,
                    photoRes = actor?.photoRes,
                    avatarUrl = actor?.avatarUrl,
                    isBrand = actor?.isBrand ?: (notification.type == NotificationType.OFFICIAL),
                    colorStart = actor?.avatarColorStart ?: PrimaryBlue,
                    colorEnd = actor?.avatarColorEnd ?: SkyBlue
                )
                Surface(
                    shape = CircleShape,
                    color = badgeColor,
                    border = BorderStroke(1.5.dp, PureWhite),
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.BottomEnd)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${notification.actorName} ${notification.message}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (!notification.isRead) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = notification.timestamp,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (!notification.isRead) PrimaryBlue else SecondaryText
                )
            }
            if (!notification.isRead) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(PrimaryBlue)
                )
            }
        }
    }
}

@Composable
fun TrendingTopicCard(
    topic: TrendingTopic,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(shape = RoundedCornerShape(10.dp), color = SoftBlueTint) {
                    Text(
                        text = topic.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryBlue,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = topic.postsCountLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = SecondaryText
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = topic.tag,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = topic.summary,
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )
        }
    }
}
