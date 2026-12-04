package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.NewsPost
import com.example.model.UserProfile
import com.example.state.LoyalChatUiState
import com.example.ui.components.ChatListItem
import com.example.ui.components.DeletePostConfirmDialog
import com.example.ui.components.EditPostDialog
import com.example.ui.components.LoadingPlaceholder
import com.example.ui.components.LoyalChatLogo
import com.example.ui.components.LoyalChatWordmark
import com.example.ui.components.LoyalErrorBanner
import com.example.ui.components.NewsPostCard
import com.example.ui.components.PostEditRequest
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.QuickCommentDialog
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.LoyalChatHeroGradient
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint

@Composable
fun HomeScreen(
    state: LoyalChatUiState,
    onProfileClick: () -> Unit,
    onSearchClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onNewChatClick: () -> Unit,
    onVoiceCallsClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onCreateNewsClick: () -> Unit,
    onSeeAllChatsClick: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onToggleFollowUser: (String) -> Unit,
    onOpenTrendingNews: () -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onTogglePostLike: (String) -> Unit,
    onTogglePostSave: (String) -> Unit,
    onSharePost: (String) -> Unit,
    onPollVote: (String, String) -> Unit,
    onOpenComments: (String) -> Unit = onOpenPostDetails,
    onQuickComment: (String, String) -> Unit = { _, _ -> },
    onEditPost: (PostEditRequest, () -> Unit) -> Unit = { _, done -> done() },
    onDeletePost: (String) -> Unit = {},
    onReportPost: (String, String) -> Unit = { _, _ -> },
    onRetrySync: () -> Unit = {},
    onDismissError: () -> Unit = {}
) {
    val onlineUsers = state.users.filter { it.isOnline && !it.isBrand }.take(5)
    val recentConversations = state.conversations.take(4)
    val suggestedFriends = state.users.filter { !it.isFollowing && !it.isBrand }.take(3)
    val trendingPosts = state.newsPosts.filter { it.isTrending }.ifEmpty { state.newsPosts }.take(3)
    var editingPost by remember { mutableStateOf<NewsPost?>(null) }
    var deletingPost by remember { mutableStateOf<NewsPost?>(null) }
    var commentingPost by remember { mutableStateOf<NewsPost?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Header
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LoyalChatLogo(size = 34.dp)
                    Spacer(Modifier.width(8.dp))
                    LoyalChatWordmark(fontSize = 21.sp, modifier = Modifier.weight(1f))

                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier.testTag("home_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search and discover",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onNotificationsClick,
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (state.unreadNotificationsCount > 0) {
                                    Badge(containerColor = PrimaryBlue, contentColor = PureWhite) {
                                        Text(state.unreadNotificationsCount.toString(), fontSize = 10.sp)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Notifications",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        if (!state.screenError.isNullOrBlank()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    LoyalErrorBanner(
                        message = state.screenError,
                        onRetry = onRetrySync,
                        onDismiss = onDismissError
                    )
                }
            }
        }

        // Welcome Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(LoyalChatHeroGradient)
                    .clickable(onClick = onProfileClick)
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileAvatar(
                        name = state.currentUser.fullName.ifBlank { "Friend" },
                        size = 56.dp,
                        photoRes = state.currentUser.photoRes,
                        avatarUrl = state.currentUser.avatarUrl,
                        isOnline = true,
                        colorStart = Color(0xFF102A56),
                        colorEnd = PrimaryBlue
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Welcome back, ${state.currentUser.fullName.substringBefore(" ").ifBlank { "Friend" }}!",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Stay connected with your friends and community.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite.copy(alpha = 0.9f)
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open profile",
                        tint = PureWhite
                    )
                }
            }
        }

        // Quick Actions
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = "Quick Actions",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Filled.EditNote,
                        label = "New Chat",
                        onClick = onNewChatClick,
                        modifier = Modifier.weight(1f),
                        testTag = "qa_new_chat"
                    )
                    QuickActionTile(
                        icon = Icons.Filled.Call,
                        label = "Voice Call",
                        onClick = onVoiceCallsClick,
                        modifier = Modifier.weight(1f),
                        testTag = "qa_voice_call"
                    )
                    QuickActionTile(
                        icon = Icons.Filled.Videocam,
                        label = "Video Call",
                        onClick = onVideoCallClick,
                        modifier = Modifier.weight(1f),
                        testTag = "qa_video_call"
                    )
                    QuickActionTile(
                        icon = Icons.Filled.Newspaper,
                        label = "Create News",
                        onClick = onCreateNewsClick,
                        modifier = Modifier.weight(1f),
                        testTag = "qa_create_news"
                    )
                }
            }
        }

        if (state.isLoadingInitial && state.users.isEmpty() && state.conversations.isEmpty()) {
            item { LoadingPlaceholder() }
        }

        // Online Friends
        item {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Online Friends",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${onlineUsers.size} active",
                        style = MaterialTheme.typography.labelMedium,
                        color = PrimaryBlue
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (onlineUsers.isEmpty()) {
                    Text(
                        text = "No friends currently online.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        val spacing = when {
                            maxWidth < 340.dp -> 4.dp
                            maxWidth < 460.dp -> 8.dp
                            else -> 12.dp
                        }
                        val slotWidth = (maxWidth - spacing * 4) / 5f
                        val avatarSize = (slotWidth - 8.dp).coerceIn(44.dp, 58.dp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                            verticalAlignment = Alignment.Top
                        ) {
                            onlineUsers.forEach { user ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onOpenUserProfile(user.id) }
                                        .padding(vertical = 4.dp)
                                ) {
                                    ProfileAvatar(
                                        name = user.fullName,
                                        size = avatarSize,
                                        photoRes = user.photoRes,
                                        avatarUrl = user.avatarUrl,
                                        isOnline = true,
                                        colorStart = user.avatarColorStart,
                                        colorEnd = user.avatarColorEnd
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = user.fullName.substringBefore(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Trending News
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Trending News",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Explore >",
                    style = MaterialTheme.typography.labelLarge,
                    color = PrimaryBlue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenTrendingNews)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        if (trendingPosts.isEmpty() && !state.isLoadingInitial) {
            item {
                Text(
                    text = "No news posts yet. Share an update in the News tab!",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            items(trendingPosts, key = { "home_${it.id}" }) { post ->
                val author = state.users.find { it.id == post.authorId }
                    ?: if (post.authorId == state.currentUser.id) state.currentUser else null
                val isOwn = post.authorId == state.currentUser.id
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    NewsPostCard(
                        post = post,
                        author = author,
                        onPostClick = { onOpenPostDetails(post.id) },
                        onAuthorClick = {
                            if (!isOwn) onOpenUserProfile(post.authorId)
                        },
                        onLikeClick = { onTogglePostLike(post.id) },
                        onCommentClick = { commentingPost = post },
                        onViewCommentsClick = { onOpenComments(post.id) },
                        onShareClick = { onSharePost(post.id) },
                        onSaveClick = { onTogglePostSave(post.id) },
                        onPollVote = { optId -> onPollVote(post.id, optId) },
                        isOwnPost = isOwn,
                        onEditClick = if (isOwn) { { editingPost = post } } else null,
                        onDeleteClick = if (isOwn) { { deletingPost = post } } else null,
                        onReportClick = if (!isOwn) { { onReportPost(post.id, "Reported from Home feed") } } else null
                    )
                }
            }
        }

        // Recent Chats
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Chats",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "See all >",
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onSeeAllChatsClick)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (recentConversations.isEmpty()) {
                    Text(
                        text = "Start a conversation using New Chat above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        recentConversations.forEach { conv ->
                            val contact = conv.primaryUserId?.let { id ->
                                state.users.find { it.id == id }
                            }
                            ChatListItem(
                                conversation = conv,
                                photoRes = contact?.photoRes,
                                avatarUrl = contact?.avatarUrl ?: conv.avatarUrl,
                                onClick = { onOpenConversation(conv.id) }
                            )
                        }
                    }
                }
            }
        }

        // Suggested Friends
        item {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Suggested Friends",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Discover >",
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onSearchClick)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (suggestedFriends.isEmpty()) {
                    Text(
                        text = "Discover more people in Search.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        val spacing = if (maxWidth < 360.dp) 8.dp else 12.dp
                        val isCompact = maxWidth < 380.dp
                        val avatarSize = if (maxWidth < 340.dp) 44.dp else if (isCompact) 48.dp else 56.dp

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                            verticalAlignment = Alignment.Top
                        ) {
                            suggestedFriends.forEach { friend ->
                                SuggestedFriendCard(
                                    user = friend,
                                    avatarSize = avatarSize,
                                    compact = isCompact,
                                    onCardClick = { onOpenUserProfile(friend.id) },
                                    onFollowClick = { onToggleFollowUser(friend.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingPost?.let { target ->
        EditPostDialog(
            post = target,
            currentUser = state.currentUser,
            isBusy = state.isUploadingMedia || state.isPublishingPost,
            isUploadingMedia = state.isUploadingMedia,
            uploadProgress = state.uploadProgress,
            errorMessage = state.screenError,
            onDismissError = onDismissError,
            onDismiss = { editingPost = null },
            onSave = { req ->
                onEditPost(req) { editingPost = null }
            }
        )
    }

    deletingPost?.let { target ->
        DeletePostConfirmDialog(
            onConfirm = {
                onDeletePost(target.id)
                deletingPost = null
            },
            onDismiss = { deletingPost = null }
        )
    }

    commentingPost?.let { target ->
        QuickCommentDialog(
            post = target,
            currentUser = state.currentUser,
            onDismiss = { commentingPost = null },
            onSendComment = { text -> onQuickComment(target.id, text) },
            onOpenAllComments = { onOpenComments(target.id) }
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = SoftBlueTint,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SuggestedFriendCard(
    user: UserProfile,
    avatarSize: Dp,
    compact: Boolean,
    onCardClick: () -> Unit,
    onFollowClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onCardClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 12.dp,
                vertical = if (compact) 12.dp else 14.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ProfileAvatar(
                name = user.fullName,
                size = avatarSize,
                photoRes = user.photoRes,
                avatarUrl = user.avatarUrl,
                isOnline = user.isOnline,
                colorStart = user.avatarColorStart,
                colorEnd = user.avatarColorEnd
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = user.fullName,
                    style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.isVerified) {
                    Spacer(Modifier.width(3.dp))
                    VerifiedBadge(size = 13.dp)
                }
            }
            Text(
                text = user.location,
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoyalChatPrimaryGradient)
                    .clickable(onClick = onFollowClick)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (user.isFollowing) "Following" else "Follow",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
