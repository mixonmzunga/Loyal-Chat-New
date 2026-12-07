package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.NewsCategoryTab
import com.example.model.NewsPost
import com.example.model.PostComment
import com.example.state.LoyalChatUiState
import com.example.ui.components.AppHeader
import com.example.ui.components.CategoryTabs
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.ui.components.CommentCard
import com.example.ui.components.CommentRepliesToggleRow
import com.example.ui.components.CommentSortOrder
import com.example.ui.components.ContactCard
import com.example.ui.components.DeletePostConfirmDialog
import com.example.ui.components.EditPostDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.GradientButton
import com.example.ui.components.InlineLoadingFooter
import com.example.ui.components.LoadingPlaceholder
import com.example.ui.components.LoyalErrorBanner
import com.example.ui.components.LoyalPullToRefreshBox
import com.example.ui.components.NewsPostCard
import com.example.ui.components.PostEditRequest
import com.example.ui.components.PostPhotoDraftGrid
import com.example.ui.components.PostVideoPreviewCard
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.QuickCommentDialog
import com.example.ui.components.SocialCommentBubble
import com.example.ui.components.SocialCommentComposerBar
import com.example.ui.components.TrendingTopicCard
import com.example.ui.components.adaptiveHorizontalPadding
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.LoyalChatAppBackground
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PaleBlue
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint

@Composable
fun NewsFeedScreen(
    state: LoyalChatUiState,
    onSelectCategory: (NewsCategoryTab) -> Unit,
    onSearchClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onTrendingClick: () -> Unit,
    onCreatePostClick: () -> Unit,
    onRefreshFeed: () -> Unit = {},
    onLoadMoreFeed: () -> Unit = {},
    onOpenPostDetails: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onSharePost: (String) -> Unit,
    onPollVote: (String, String) -> Unit,
    onEditPost: (String, String) -> Unit = { _, _ -> },
    onEditPostFull: (PostEditRequest, () -> Unit) -> Unit = { req, done -> onEditPost(req.postId, req.content); done() },
    onDeletePost: (String) -> Unit = {},
    onReportPost: (String, String) -> Unit = { _, _ -> },
    onQuickComment: (String, String) -> Unit = { _, _ -> },
    onDismissError: () -> Unit = {}
) {
    val visiblePosts = remember(state.newsPosts, state.selectedNewsCategory) {
        when (state.selectedNewsCategory) {
            NewsCategoryTab.FOR_YOU -> state.newsPosts
            NewsCategoryTab.FOLLOWING -> state.newsPosts.filter { it.isFollowingAuthor }
            NewsCategoryTab.TRENDING -> state.newsPosts.filter { it.isTrending || it.likesCount >= 250 }
            NewsCategoryTab.LATEST -> state.newsPosts
        }
    }

    var editingPost by remember { mutableStateOf<NewsPost?>(null) }
    var deleteConfirmPost by remember { mutableStateOf<NewsPost?>(null) }
    var reportTargetPost by remember { mutableStateOf<NewsPost?>(null) }
    var commentingPost by remember { mutableStateOf<NewsPost?>(null) }
    var reportReason by remember { mutableStateOf("Spam or inappropriate content") }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val hPad = adaptiveHorizontalPadding(maxWidth)
        val isNarrow = maxWidth < 360.dp

    Column(modifier = Modifier.fillMaxSize()) {
        // News Header
        Surface(
            color = MaterialTheme.colorScheme.background,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "News",
                    style = if (isNarrow) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRefreshFeed) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh news", tint = PrimaryBlue)
                }
                IconButton(onClick = onTrendingClick) {
                    Icon(Icons.Filled.TrendingUp, contentDescription = "Trending News", tint = PrimaryBlue)
                }
                IconButton(onClick = onSearchClick) {
                    Icon(Icons.Filled.Search, contentDescription = "Search news", tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(onClick = onNotificationsClick) {
                    BadgedBox(
                        badge = {
                            if (state.unreadNotificationsCount > 0) {
                                Badge(containerColor = PrimaryBlue, contentColor = PureWhite) {
                                    Text(
                                        text = if (state.unreadNotificationsCount > 9) "9+" else state.unreadNotificationsCount.toString(),
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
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

        LoyalPullToRefreshBox(
            isRefreshing = state.isRefreshingFeed,
            onRefresh = onRefreshFeed,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = hPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CategoryTabs(
                    items = NewsCategoryTab.entries,
                    selectedItem = state.selectedNewsCategory,
                    labelProvider = { it.label },
                    onSelect = onSelectCategory
                )
            }

            if (state.isRefreshingFeed) {
                item { InlineLoadingFooter("Refreshing feed...") }
            }

            // What's on your mind? composer card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onCreatePostClick)
                        .testTag("whats_on_mind_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProfileAvatar(
                                name = state.currentUser.fullName.ifBlank { "You" },
                                size = 42.dp,
                                photoRes = state.currentUser.photoRes,
                                avatarUrl = state.currentUser.avatarUrl,
                                isOnline = true
                            )
                            Spacer(Modifier.width(12.dp))
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = PaleBlue,
                                border = BorderStroke(1.dp, BorderBlue),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "What's on your mind, ${state.currentUser.fullName.substringBefore(" ").ifBlank { "friend" }}?",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SecondaryText,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ComposerShortcut(Icons.Filled.AddPhotoAlternate, "Photo", onCreatePostClick)
                            ComposerShortcut(Icons.Filled.Videocam, "Video", onCreatePostClick)
                            ComposerShortcut(Icons.Filled.Poll, "Poll", onCreatePostClick)
                        }
                    }
                }
            }

            if (state.isLoadingInitial && visiblePosts.isEmpty()) {
                item { LoadingPlaceholder() }
            } else if (visiblePosts.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Newspaper,
                        title = "No posts in this tab",
                        subtitle = "Create a post or follow people to see updates here.",
                        actionLabel = "Create Post",
                        onActionClick = onCreatePostClick
                    )
                }
            } else {
                items(visiblePosts, key = { it.id }) { post ->
                    val author = state.users.find { it.id == post.authorId }
                        ?: if (post.authorId == state.currentUser.id) state.currentUser else null
                    val isOwn = post.authorId == state.currentUser.id
                    NewsPostCard(
                        post = post,
                        author = author,
                        onPostClick = { onOpenPostDetails(post.id) },
                        onAuthorClick = {
                            if (!isOwn) onOpenUserProfile(post.authorId)
                        },
                        onLikeClick = { onToggleLike(post.id) },
                        onCommentClick = { commentingPost = post },
                        onViewCommentsClick = { onOpenComments(post.id) },
                        onShareClick = { onSharePost(post.id) },
                        onSaveClick = { onToggleSave(post.id) },
                        onPollVote = { optId -> onPollVote(post.id, optId) },
                        isOwnPost = isOwn,
                        onEditClick = if (isOwn) {
                            { editingPost = post }
                        } else null,
                        onDeleteClick = if (isOwn) {
                            { deleteConfirmPost = post }
                        } else null,
                        onReportClick = if (!isOwn) {
                            { reportTargetPost = post }
                        } else null
                    )
                }

                if (state.isLoadingMoreFeed) {
                    item { InlineLoadingFooter("Loading more posts...") }
                } else if (state.hasMoreFeedPosts) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            OutlinedButton(onClick = onLoadMoreFeed) {
                                Text("Load more posts", color = PrimaryBlue)
                            }
                        }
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
                onEditPostFull(req) { editingPost = null }
            }
        )
    }

    deleteConfirmPost?.let { target ->
        DeletePostConfirmDialog(
            onConfirm = {
                onDeletePost(target.id)
                deleteConfirmPost = null
            },
            onDismiss = { deleteConfirmPost = null }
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

    reportTargetPost?.let { target ->
        AlertDialog(
            onDismissRequest = { reportTargetPost = null },
            title = { Text("Report Post") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tell us why you are reporting this post:", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = reportReason,
                        onValueChange = { reportReason = it },
                        label = { Text("Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onReportPost(target.id, reportReason)
                        reportTargetPost = null
                    }
                ) {
                    Text("Submit Report", color = MissedCallRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { reportTargetPost = null }) {
                    Text("Cancel", color = PrimaryBlue)
                }
            }
        )
    }
}

@Composable
private fun ComposerShortcut(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

private data class PostAttachmentOption(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val selected: Boolean,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun CreatePostScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onDismissError: () -> Unit = {},
    onPublishPost: (
        content: String,
        mediaUris: List<Uri>,
        audience: String,
        locationTag: String?,
        feelingTag: String?,
        pollOptions: List<String>
    ) -> Unit
) {
    var content by remember { mutableStateOf("") }
    val selectedMediaUris = remember { mutableStateListOf<Uri>() }
    var isVideoMode by remember { mutableStateOf(false) }
    var selectedLocation by remember { mutableStateOf<String?>(null) }
    var selectedFeeling by remember { mutableStateOf<String?>(null) }
    var showPollEditor by remember { mutableStateOf(false) }
    var pollOpt1 by remember { mutableStateOf("Mobile & Social Tech") }
    var pollOpt2 by remember { mutableStateOf("Community Events") }
    var audience by remember { mutableStateOf("Public") }
    var audienceMenu by remember { mutableStateOf(false) }

    val maxPostPhotos = 10
    val multiPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxPostPhotos)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onDismissError()
            if (isVideoMode) {
                selectedMediaUris.clear()
                isVideoMode = false
            }
            val existing = selectedMediaUris.toSet()
            val remaining = (maxPostPhotos - selectedMediaUris.size).coerceAtLeast(0)
            uris.filterNot { it in existing }
                .take(remaining)
                .forEach { selectedMediaUris.add(it) }
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onDismissError()
            isVideoMode = true
            selectedMediaUris.clear()
            selectedMediaUris.add(uri)
        }
    }

    val isBusy = state.isUploadingMedia || state.isPublishingPost
    val hasValidPoll = showPollEditor && pollOpt1.trim().isNotEmpty() && pollOpt2.trim().isNotEmpty()
    val canPublish = !isBusy && (content.isNotBlank() || selectedMediaUris.isNotEmpty() || hasValidPoll)

    val audienceIcon = when (audience) {
        "Friends" -> Icons.Filled.People
        "Only Me" -> Icons.Filled.Lock
        else -> Icons.Filled.Public
    }

    val attachmentOptions = listOf(
        PostAttachmentOption(
            title = "Photo",
            subtitle = if (selectedMediaUris.isNotEmpty() && !isVideoMode) {
                "${selectedMediaUris.size} of $maxPostPhotos"
            } else {
                "Up to $maxPostPhotos photos"
            },
            icon = Icons.Filled.AddPhotoAlternate,
            selected = selectedMediaUris.isNotEmpty() && !isVideoMode,
            testTag = "add_photo_option",
            onClick = {
                multiPhotoLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        ),
        PostAttachmentOption(
            title = "Video",
            subtitle = if (isVideoMode) "Clip attached" else "Share a clip",
            icon = Icons.Filled.Videocam,
            selected = isVideoMode,
            testTag = "add_video_option",
            onClick = {
                videoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            }
        ),
        PostAttachmentOption(
            title = "Location",
            subtitle = selectedLocation ?: "Tag a place",
            icon = Icons.Filled.LocationOn,
            selected = selectedLocation != null,
            testTag = "add_location_option",
            onClick = {
                selectedLocation = if (selectedLocation == null) "Lilongwe, Malawi" else null
            }
        ),
        PostAttachmentOption(
            title = "Feeling",
            subtitle = selectedFeeling ?: "Share your mood",
            icon = Icons.Filled.Mood,
            selected = selectedFeeling != null,
            testTag = "add_feeling_option",
            onClick = {
                selectedFeeling = if (selectedFeeling == null) "Feeling Inspired" else null
            }
        ),
        PostAttachmentOption(
            title = "Poll",
            subtitle = if (showPollEditor) "Poll active" else "Ask a question",
            icon = Icons.Filled.Poll,
            selected = showPollEditor,
            testTag = "add_poll_option",
            onClick = { showPollEditor = !showPollEditor }
        )
    )

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "Create Post",
                subtitle = "Share an update with your community",
                onBackClick = onBackClick
            )

            if (isBusy) {
                LinearProgressIndicator(
                    progress = {
                        (state.uploadProgress ?: if (state.isPublishingPost) 0.85f else 0.3f).coerceIn(0f, 1f)
                    },
                    color = PrimaryBlue,
                    trackColor = SoftBlueTint,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                val isWide = maxWidth >= 520.dp

                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (!state.screenError.isNullOrBlank()) {
                        LoyalErrorBanner(
                            message = state.screenError,
                            onDismiss = onDismissError
                        )
                    }

                    // Unified Author + Composer Card
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp,
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProfileAvatar(
                                    name = state.currentUser.fullName.ifBlank { "You" },
                                    size = 48.dp,
                                    photoRes = state.currentUser.photoRes,
                                    avatarUrl = state.currentUser.avatarUrl,
                                    isOnline = true
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = state.currentUser.fullName.ifBlank { "LoyalChat User" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Box {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = SoftBlueTint,
                                            border = BorderStroke(1.dp, BorderBlue),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(20.dp))
                                                .clickable { audienceMenu = true }
                                                .testTag("post_audience_selector")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = audienceIcon,
                                                    contentDescription = "Audience",
                                                    tint = PrimaryBlue,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = audience,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = PrimaryBlue
                                                )
                                                Spacer(Modifier.width(2.dp))
                                                Icon(
                                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = PrimaryBlue,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = audienceMenu,
                                            onDismissRequest = { audienceMenu = false }
                                        ) {
                                            listOf("Public", "Friends", "Only Me").forEach { option ->
                                                DropdownMenuItem(
                                                    text = { Text(option) },
                                                    onClick = {
                                                        audience = option
                                                        audienceMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = content,
                                onValueChange = { content = it },
                                placeholder = {
                                    Text("What's on your mind? Share news, updates, or moments...")
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PrimaryBlue,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 136.dp)
                                    .testTag("create_post_input")
                            )

                            if (selectedLocation != null || selectedFeeling != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    selectedLocation?.let { loc ->
                                        FilterChip(
                                            selected = true,
                                            onClick = { selectedLocation = null },
                                            label = { Text(loc) },
                                            leadingIcon = {
                                                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            trailingIcon = {
                                                Icon(Icons.Filled.Close, contentDescription = "Remove location", modifier = Modifier.size(14.dp))
                                            }
                                        )
                                    }
                                    selectedFeeling?.let { feel ->
                                        FilterChip(
                                            selected = true,
                                            onClick = { selectedFeeling = null },
                                            label = { Text(feel) },
                                            leadingIcon = {
                                                Icon(Icons.Filled.Mood, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            trailingIcon = {
                                                Icon(Icons.Filled.Close, contentDescription = "Remove feeling", modifier = Modifier.size(14.dp))
                                            }
                                        )
                                    }
                                }
                            }

                            if (selectedMediaUris.isNotEmpty()) {
                                if (isVideoMode) {
                                    val videoUri = selectedMediaUris.first()
                                    PostVideoPreviewCard(
                                        videoUri = videoUri,
                                        onRemove = {
                                            selectedMediaUris.clear()
                                            isVideoMode = false
                                        },
                                        onReplace = {
                                            videoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                            )
                                        }
                                    )
                                } else {
                                    PostPhotoDraftGrid(
                                        uris = selectedMediaUris,
                                        maxPhotos = maxPostPhotos,
                                        isUploading = state.isUploadingMedia,
                                        uploadProgress = state.uploadProgress,
                                        onAddMore = {
                                            multiPhotoLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onRemoveAt = { idx ->
                                            if (idx in selectedMediaUris.indices) {
                                                selectedMediaUris.removeAt(idx)
                                            }
                                        },
                                        onClearAll = { selectedMediaUris.clear() }
                                    )
                                }
                            }
                        }
                    }

                    if (showPollEditor) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, BorderBlue),
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Poll,
                                            contentDescription = null,
                                            tint = PrimaryBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Poll Options",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = PrimaryBlue
                                        )
                                    }
                                    TextButton(onClick = { showPollEditor = false }) {
                                        Text("Remove", color = SecondaryText)
                                    }
                                }
                                OutlinedTextField(
                                    value = pollOpt1,
                                    onValueChange = { pollOpt1 = it },
                                    label = { Text("Option 1") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = pollOpt2,
                                    onValueChange = { pollOpt2 = it },
                                    label = { Text("Option 2") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Responsive "Add to your post" Card Grid — all options visible across every screen size
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = "Add to your post",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Attach photos, video, location, feeling, or a poll",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecondaryText
                                )
                            }

                            val primaryGridRows = attachmentOptions.take(4).chunked(2)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (isWide) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        attachmentOptions.take(3).forEach { opt ->
                                            PostAttachmentTile(
                                                option = opt,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        attachmentOptions.drop(3).forEach { opt ->
                                            PostAttachmentTile(
                                                option = opt,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                } else {
                                    primaryGridRows.forEach { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            rowItems.forEach { opt ->
                                                PostAttachmentTile(
                                                    option = opt,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                    PostAttachmentTile(
                                        option = attachmentOptions.last(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Publish Bar (not on top)
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                tonalElevation = 3.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        GradientButton(
                            text = when {
                                state.isUploadingMedia -> "Uploading media..."
                                state.isPublishingPost -> "Publishing post..."
                                else -> "Publish Post"
                            },
                            leadingIcon = Icons.AutoMirrored.Filled.Send,
                            enabled = canPublish,
                            height = 52.dp,
                            onClick = {
                                onDismissError()
                                val pollOpts = if (showPollEditor) {
                                    listOf(pollOpt1.trim(), pollOpt2.trim()).filter { it.isNotEmpty() }
                                } else emptyList()
                                onPublishPost(
                                    content,
                                    selectedMediaUris.toList(),
                                    audience,
                                    selectedLocation,
                                    selectedFeeling,
                                    pollOpts
                                )
                            },
                            testTag = "publish_post_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PostAttachmentTile(
    option: PostAttachmentOption,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (option.selected) SoftBlueTint else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(
            width = if (option.selected) 1.5.dp else 1.dp,
            color = if (option.selected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = option.onClick)
            .testTag(option.testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (option.selected) PrimaryBlue else SoftBlueTint,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = option.icon,
                        contentDescription = null,
                        tint = if (option.selected) PureWhite else PrimaryBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = option.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (option.selected) PrimaryBlue else SecondaryText,
                    maxLines = 1
                )
            }
            if (option.selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "${option.title} selected",
                    tint = PrimaryBlue,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun PostDetailsOrCommentsScreen(
    postId: String,
    isCommentsFocused: Boolean,
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onOpenAuthorProfile: (String) -> Unit,
    onTogglePostLike: () -> Unit,
    onTogglePostSave: () -> Unit,
    onSharePost: () -> Unit,
    onPollVote: (String) -> Unit,
    onAddComment: (text: String, parentCommentId: String?, replyToName: String?) -> Unit,
    onToggleCommentLike: (String) -> Unit,
    onEditComment: (commentId: String, newText: String) -> Unit = { _, _ -> },
    onDeleteComment: (commentId: String) -> Unit = {},
    onEditPost: (String) -> Unit = {},
    onEditPostFull: (PostEditRequest, () -> Unit) -> Unit = { req, done -> onEditPost(req.content); done() },
    onDeletePost: () -> Unit = {},
    onReportPost: (String) -> Unit = {},
    onDismissError: () -> Unit = {}
) {
    val post = state.newsPosts.find { it.id == postId } ?: return
    val author = state.users.find { it.id == post.authorId }
        ?: if (post.authorId == state.currentUser.id) state.currentUser else null
    val postComments = state.commentsByPostId[postId] ?: state.comments.filter { it.postId == postId }
    var commentDraft by remember { mutableStateOf("") }
    var replyTargetComment by remember { mutableStateOf<PostComment?>(null) }
    var editingComment by remember { mutableStateOf<PostComment?>(null) }
    var editCommentDraft by remember { mutableStateOf("") }
    var showEditPostDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var sortOrder by remember(postId) { mutableStateOf(CommentSortOrder.MOST_RELEVANT) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var expandedThreadIds by remember(postId) { mutableStateOf(setOf<String>()) }
    val commentFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val isOwnPost = post.authorId == state.currentUser.id

    // Group into top-level comments + child replies by parentCommentId
    val commentIds = remember(postComments) { postComments.map { it.id }.toSet() }
    val repliesByParent = remember(postComments, commentIds) {
        postComments
            .filter { !it.parentCommentId.isNullOrBlank() && it.parentCommentId in commentIds }
            .groupBy { it.parentCommentId!! }
    }
    val topLevelComments = remember(postComments, sortOrder, repliesByParent, commentIds) {
        val roots = postComments.filter { it.parentCommentId.isNullOrBlank() || it.parentCommentId !in commentIds }
        when (sortOrder) {
            CommentSortOrder.MOST_RELEVANT -> roots.sortedByDescending {
                it.likesCount * 2 + (repliesByParent[it.id]?.size ?: 0)
            }
            CommentSortOrder.NEWEST -> roots.sortedByDescending { it.rawCreatedAt.orEmpty() }
            CommentSortOrder.ALL_COMMENTS -> roots
        }
    }

    fun submitComment() {
        val clean = commentDraft.trim()
        if (clean.isEmpty()) return
        val parentId = replyTargetComment?.let { target ->
            if (!target.parentCommentId.isNullOrBlank() && target.parentCommentId in commentIds) {
                target.parentCommentId
            } else {
                target.id
            }
        }
        onAddComment(clean, parentId, replyTargetComment?.authorName)
        if (parentId != null) {
            expandedThreadIds = expandedThreadIds + parentId
        }
        commentDraft = ""
        replyTargetComment = null
        keyboardController?.hide()
    }

    LaunchedEffect(isCommentsFocused) {
        if (isCommentsFocused) {
            runCatching { listState.scrollToItem(1) }
            runCatching { commentFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = if (isCommentsFocused) "Comments" else "Post Details",
                subtitle = if (postComments.size == 1) "1 comment" else "${postComments.size} comments",
                onBackClick = onBackClick
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "post_header_card") {
                    NewsPostCard(
                        post = post,
                        author = author,
                        onPostClick = {},
                        onAuthorClick = {
                            if (!isOwnPost) onOpenAuthorProfile(post.authorId)
                        },
                        onLikeClick = onTogglePostLike,
                        onCommentClick = {
                            scope.launch {
                                listState.animateScrollToItem(1)
                                runCatching { commentFocusRequester.requestFocus() }
                                keyboardController?.show()
                            }
                        },
                        onViewCommentsClick = {
                            scope.launch { listState.animateScrollToItem(1) }
                        },
                        onShareClick = onSharePost,
                        onSaveClick = onTogglePostSave,
                        onPollVote = onPollVote,
                        isOwnPost = isOwnPost,
                        onEditClick = if (isOwnPost) { { showEditPostDialog = true } } else null,
                        onDeleteClick = if (isOwnPost) { { showDeleteConfirm = true } } else null,
                        onReportClick = if (!isOwnPost) { { onReportPost("Reported from post details") } } else null
                    )
                }

                // "Most Relevant ▾" sort dropdown + Inline pill comment composer (matching reference layout)
                item(key = "comments_sort_and_composer") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { sortMenuExpanded = true }
                                    .padding(horizontal = 4.dp, vertical = 3.dp)
                                    .testTag("comment_sort_dropdown")
                            ) {
                                Text(
                                    text = sortOrder.label,
                                    fontSize = 13.5.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                                )
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Sort comments",
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                CommentSortOrder.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                fontWeight = if (option == sortOrder) {
                                                    androidx.compose.ui.text.font.FontWeight.Bold
                                                } else {
                                                    androidx.compose.ui.text.font.FontWeight.Normal
                                                },
                                                color = if (option == sortOrder) PrimaryBlue else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            sortOrder = option
                                            sortMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        SocialCommentComposerBar(
                            currentUser = state.currentUser,
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            onSend = { submitComment() },
                            replyToName = replyTargetComment?.authorName,
                            onCancelReply = { replyTargetComment = null },
                            focusRequester = commentFocusRequester
                        )
                    }
                }

                if (topLevelComments.isEmpty()) {
                    item(key = "comments_empty") {
                        EmptyState(
                            icon = Icons.Filled.Newspaper,
                            title = "Be the first to comment",
                            subtitle = "Write a comment above to start the conversation."
                        )
                    }
                } else {
                    items(topLevelComments, key = { it.id }) { comment ->
                        val cAuthor = state.users.find { it.id == comment.authorId }
                            ?: if (comment.authorId == state.currentUser.id) state.currentUser else null
                        val isOwnComment = comment.authorId == state.currentUser.id
                        val replies = repliesByParent[comment.id].orEmpty()
                        val isExpanded = comment.id in expandedThreadIds

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SocialCommentBubble(
                                comment = comment,
                                author = cAuthor,
                                onLikeClick = { onToggleCommentLike(comment.id) },
                                onReplyClick = {
                                    replyTargetComment = comment
                                    scope.launch {
                                        listState.animateScrollToItem(1)
                                        runCatching { commentFocusRequester.requestFocus() }
                                        keyboardController?.show()
                                    }
                                },
                                isReply = false,
                                isOwnComment = isOwnComment,
                                onEditClick = if (isOwnComment) {
                                    {
                                        editingComment = comment
                                        editCommentDraft = comment.text
                                    }
                                } else null,
                                onDeleteClick = if (isOwnComment) {
                                    { onDeleteComment(comment.id) }
                                } else null
                            )

                            if (replies.isNotEmpty()) {
                                if (isExpanded) {
                                    replies.forEach { reply ->
                                        val rAuthor = state.users.find { it.id == reply.authorId }
                                            ?: if (reply.authorId == state.currentUser.id) state.currentUser else null
                                        val isOwnReply = reply.authorId == state.currentUser.id
                                        SocialCommentBubble(
                                            comment = reply,
                                            author = rAuthor,
                                            onLikeClick = { onToggleCommentLike(reply.id) },
                                            onReplyClick = {
                                                replyTargetComment = reply
                                                scope.launch {
                                                    listState.animateScrollToItem(1)
                                                    runCatching { commentFocusRequester.requestFocus() }
                                                    keyboardController?.show()
                                                }
                                            },
                                            isReply = true,
                                            isOwnComment = isOwnReply,
                                            onEditClick = if (isOwnReply) {
                                                {
                                                    editingComment = reply
                                                    editCommentDraft = reply.text
                                                }
                                            } else null,
                                            onDeleteClick = if (isOwnReply) {
                                                { onDeleteComment(reply.id) }
                                            } else null
                                        )
                                    }
                                }
                                CommentRepliesToggleRow(
                                    repliesCount = replies.size,
                                    expanded = isExpanded,
                                    onClick = {
                                        expandedThreadIds = if (isExpanded) {
                                            expandedThreadIds - comment.id
                                        } else {
                                            expandedThreadIds + comment.id
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingComment?.let { target ->
        AlertDialog(
            onDismissRequest = { editingComment = null },
            title = { Text("Edit Comment") },
            text = {
                OutlinedTextField(
                    value = editCommentDraft,
                    onValueChange = { editCommentDraft = it },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditComment(target.id, editCommentDraft)
                        editingComment = null
                    }
                ) {
                    Text("Save", color = PrimaryBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingComment = null }) {
                    Text("Cancel", color = SecondaryText)
                }
            }
        )
    }

    if (showEditPostDialog) {
        EditPostDialog(
            post = post,
            currentUser = state.currentUser,
            isBusy = state.isUploadingMedia || state.isPublishingPost,
            isUploadingMedia = state.isUploadingMedia,
            uploadProgress = state.uploadProgress,
            errorMessage = state.screenError,
            onDismissError = onDismissError,
            onDismiss = { showEditPostDialog = false },
            onSave = { req ->
                onEditPostFull(req) { showEditPostDialog = false }
            }
        )
    }

    if (showDeleteConfirm) {
        DeletePostConfirmDialog(
            onConfirm = {
                showDeleteConfirm = false
                onDeletePost()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
fun TrendingNewsScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onToggleFollowUser: (String) -> Unit,
    onTogglePostLike: (String) -> Unit,
    onTogglePostSave: (String) -> Unit,
    onSharePost: (String) -> Unit,
    onPollVote: (String, String) -> Unit,
    onOpenComments: (String) -> Unit = onOpenPostDetails,
    onQuickComment: (String, String) -> Unit = { _, _ -> },
    onEditPostFull: (PostEditRequest, () -> Unit) -> Unit = { _, done -> done() },
    onDeletePost: (String) -> Unit = {},
    onDismissError: () -> Unit = {}
) {
    val mostLiked = remember(state.newsPosts) {
        state.newsPosts.sortedByDescending { it.likesCount }.take(5)
    }
    var editingPost by remember { mutableStateOf<NewsPost?>(null) }
    var deletingPost by remember { mutableStateOf<NewsPost?>(null) }
    var commentingPost by remember { mutableStateOf<NewsPost?>(null) }
    val popularCreators = remember(state.users) {
        state.users.filter { it.isVerified || it.postsCount > 0 }.take(5)
    }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "Trending News",
                subtitle = "Topics, discussions & popular creators",
                onBackClick = onBackClick
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (state.trendingTopics.isNotEmpty()) {
                    item {
                        Text("Trending Topics", style = MaterialTheme.typography.titleMedium)
                    }
                    items(state.trendingTopics, key = { it.id }) { topic ->
                        TrendingTopicCard(topic = topic, onClick = {})
                    }
                }
                if (popularCreators.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text("Popular Creators", style = MaterialTheme.typography.titleMedium)
                    }
                    items(popularCreators, key = { "trend_u_${it.id}" }) { user ->
                        ContactCard(
                            user = user,
                            onProfileClick = { onOpenUserProfile(user.id) },
                            onActionClick = { onToggleFollowUser(user.id) },
                            actionLabel = if (user.isFollowing) "Following" else "Follow"
                        )
                    }
                }
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("Most Liked Posts", style = MaterialTheme.typography.titleMedium)
                }
                if (mostLiked.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.TrendingUp,
                            title = "No trending posts yet",
                            subtitle = "Trending community stories will appear as posts gain likes."
                        )
                    }
                } else {
                    items(mostLiked, key = { "trend_p_${it.id}" }) { post ->
                        val author = state.users.find { it.id == post.authorId }
                            ?: if (post.authorId == state.currentUser.id) state.currentUser else null
                        val isOwn = post.authorId == state.currentUser.id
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
                            onDeleteClick = if (isOwn) { { deletingPost = post } } else null
                        )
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
                onEditPostFull(req) { editingPost = null }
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
