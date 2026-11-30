package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.NewsCategoryTab
import com.example.state.LoyalChatUiState
import com.example.ui.components.AppHeader
import com.example.ui.components.CategoryTabs
import com.example.ui.components.CommentCard
import com.example.ui.components.ContactCard
import com.example.ui.components.EmptyState
import com.example.ui.components.GradientButton
import com.example.ui.components.NewsPostCard
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.TrendingTopicCard
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.LoyalChatAppBackground
import com.example.ui.theme.LoyalChatPrimaryGradient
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
    onOpenPostDetails: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onSharePost: (String) -> Unit,
    onPollVote: (String, String) -> Unit
) {
    val visiblePosts = remember(state.newsPosts, state.selectedNewsCategory) {
        when (state.selectedNewsCategory) {
            NewsCategoryTab.FOR_YOU -> state.newsPosts
            NewsCategoryTab.FOLLOWING -> state.newsPosts.filter { it.isFollowingAuthor }
            NewsCategoryTab.TRENDING -> state.newsPosts.filter { it.isTrending || it.likesCount >= 250 }
            NewsCategoryTab.LATEST -> state.newsPosts
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // News Header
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
                Text(
                    text = "News",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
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

            // What's on your mind? composer card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onCreatePostClick)
                        .testTag("whats_on_mind_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProfileAvatar(
                                name = state.currentUser.fullName,
                                size = 42.dp,
                                photoRes = state.currentUser.photoRes,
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
                                    text = "What's on your mind, ${state.currentUser.fullName.substringBefore(" ")}?",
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

            if (visiblePosts.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Newspaper,
                        title = "No posts in this tab",
                        subtitle = "Follow more creators or switch back to For You."
                    )
                }
            } else {
                items(visiblePosts, key = { it.id }) { post ->
                    val author = state.users.find { it.id == post.authorId }
                        ?: if (post.authorId == state.currentUser.id) state.currentUser else null
                    NewsPostCard(
                        post = post,
                        author = author,
                        onPostClick = { onOpenPostDetails(post.id) },
                        onAuthorClick = {
                            if (post.authorId != state.currentUser.id) onOpenUserProfile(post.authorId)
                        },
                        onLikeClick = { onToggleLike(post.id) },
                        onCommentClick = { onOpenComments(post.id) },
                        onShareClick = { onSharePost(post.id) },
                        onSaveClick = { onToggleSave(post.id) },
                        onPollVote = { optId -> onPollVote(post.id, optId) }
                    )
                }
            }
        }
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

@Composable
fun CreatePostScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onPublishPost: (
        content: String,
        imageRes: Int?,
        isVideo: Boolean,
        locationTag: String?,
        feelingTag: String?,
        pollOptions: List<String>
    ) -> Unit
) {
    var content by remember { mutableStateOf("") }
    var selectedImageRes by remember { mutableStateOf<Int?>(null) }
    var isVideoMode by remember { mutableStateOf(false) }
    var selectedLocation by remember { mutableStateOf<String?>(null) }
    var selectedFeeling by remember { mutableStateOf<String?>(null) }
    var showPollEditor by remember { mutableStateOf(false) }
    var pollOpt1 by remember { mutableStateOf("Mobile & Social Tech") }
    var pollOpt2 by remember { mutableStateOf("Community Events") }
    var audience by remember { mutableStateOf("Public") }
    var audienceMenu by remember { mutableStateOf(false) }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "Create Post",
                onBackClick = onBackClick,
                actions = {
                    GradientButton(
                        text = "Post",
                        height = 38.dp,
                        onClick = {
                            val pollOpts = if (showPollEditor) {
                                listOf(pollOpt1.trim(), pollOpt2.trim()).filter { it.isNotEmpty() }
                            } else emptyList()
                            onPublishPost(
                                content,
                                selectedImageRes,
                                isVideoMode,
                                selectedLocation,
                                selectedFeeling,
                                pollOpts
                            )
                        },
                        testTag = "publish_post_button",
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProfileAvatar(
                        name = state.currentUser.fullName,
                        size = 48.dp,
                        photoRes = state.currentUser.photoRes,
                        isOnline = true
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(state.currentUser.fullName, style = MaterialTheme.typography.titleMedium)
                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SoftBlueTint,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { audienceMenu = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Public, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(audience, style = MaterialTheme.typography.labelSmall, color = PrimaryBlue)
                                }
                            }
                            DropdownMenu(expanded = audienceMenu, onDismissRequest = { audienceMenu = false }) {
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
                    placeholder = { Text("Share something with your community...") },
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryBlue,
                        unfocusedBorderColor = BorderBlue,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp)
                        .testTag("create_post_input")
                )

                // Selected Tags & Media Preview
                if (selectedLocation != null || selectedFeeling != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedLocation?.let { loc ->
                            FilterChip(
                                selected = true,
                                onClick = { selectedLocation = null },
                                label = { Text(loc) },
                                leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            )
                        }
                        selectedFeeling?.let { feel ->
                            FilterChip(
                                selected = true,
                                onClick = { selectedFeeling = null },
                                label = { Text(feel) },
                                leadingIcon = { Icon(Icons.Filled.Mood, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            )
                        }
                    }
                }

                if (selectedImageRes != null) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = selectedImageRes!!),
                            contentDescription = "Selected media preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )
                        if (isVideoMode) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PrimaryBlue,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "Video Clip Preview (00:32)",
                                    color = PureWhite,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                selectedImageRes = null
                                isVideoMode = false
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(PureWhite.copy(alpha = 0.9f))
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove media", tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (showPollEditor) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, BorderBlue)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Poll Options", style = MaterialTheme.typography.titleSmall, color = PrimaryBlue)
                                Text(
                                    text = "Remove",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SecondaryText,
                                    modifier = Modifier.clickable { showPollEditor = false }
                                )
                            }
                            OutlinedTextField(
                                value = pollOpt1,
                                onValueChange = { pollOpt1 = it },
                                label = { Text("Option 1") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = pollOpt2,
                                onValueChange = { pollOpt2 = it },
                                label = { Text("Option 2") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Interactive attachment options
                Text(
                    text = "Add to your post",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedImageRes != null && !isVideoMode,
                        onClick = {
                            isVideoMode = false
                            selectedImageRes = when (selectedImageRes) {
                                null -> R.drawable.img_news_landscape
                                R.drawable.img_news_landscape -> R.drawable.img_news_sunrise
                                R.drawable.img_news_sunrise -> R.drawable.img_news_workspace
                                else -> null
                            }
                        },
                        label = { Text("Add Photo") },
                        leadingIcon = { Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SoftBlueTint)
                    )
                    FilterChip(
                        selected = isVideoMode,
                        onClick = {
                            isVideoMode = !isVideoMode
                            selectedImageRes = if (isVideoMode) R.drawable.img_social_portrait else null
                        },
                        label = { Text("Add Video") },
                        leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SoftBlueTint)
                    )
                    FilterChip(
                        selected = selectedLocation != null,
                        onClick = {
                            selectedLocation = if (selectedLocation == null) "Lilongwe, Malawi" else null
                        },
                        label = { Text("Add Location") },
                        leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SoftBlueTint)
                    )
                    FilterChip(
                        selected = selectedFeeling != null,
                        onClick = {
                            selectedFeeling = if (selectedFeeling == null) "Feeling Inspired" else null
                        },
                        label = { Text("Add Feeling") },
                        leadingIcon = { Icon(Icons.Filled.Mood, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SoftBlueTint)
                    )
                    FilterChip(
                        selected = showPollEditor,
                        onClick = { showPollEditor = !showPollEditor },
                        label = { Text("Create Poll") },
                        leadingIcon = { Icon(Icons.Filled.Poll, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SoftBlueTint)
                    )
                }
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
    onAddComment: (String, String?) -> Unit,
    onToggleCommentLike: (String) -> Unit
) {
    val post = state.newsPosts.find { it.id == postId } ?: return
    val author = state.users.find { it.id == post.authorId }
        ?: if (post.authorId == state.currentUser.id) state.currentUser else null
    val postComments = state.comments.filter { it.postId == postId }
    var commentDraft by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<String?>(null) }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = if (isCommentsFocused) "Comments" else "Post Details",
                subtitle = "${postComments.size} comments",
                onBackClick = onBackClick
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    if (isCommentsFocused) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(post.authorName, style = MaterialTheme.typography.titleSmall, color = PrimaryBlue)
                                Spacer(Modifier.height(4.dp))
                                Text(post.content, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        NewsPostCard(
                            post = post,
                            author = author,
                            onPostClick = {},
                            onAuthorClick = {
                                if (post.authorId != state.currentUser.id) onOpenAuthorProfile(post.authorId)
                            },
                            onLikeClick = onTogglePostLike,
                            onCommentClick = {},
                            onShareClick = onSharePost,
                            onSaveClick = onTogglePostSave,
                            onPollVote = onPollVote
                        )
                    }
                }

                item {
                    Text(
                        text = "Comments (${postComments.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (postComments.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.Newspaper,
                            title = "Be the first to comment",
                            subtitle = "Share your thoughts with the community below."
                        )
                    }
                } else {
                    items(postComments, key = { it.id }) { comment ->
                        val cAuthor = state.users.find { it.id == comment.authorId }
                            ?: if (comment.authorId == state.currentUser.id) state.currentUser else null
                        CommentCard(
                            comment = comment,
                            author = cAuthor,
                            onLikeClick = { onToggleCommentLike(comment.id) },
                            onReplyClick = { replyTarget = comment.authorName }
                        )
                    }
                }
            }

            // Comment Composer
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (replyTarget != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Replying to $replyTarget",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue
                            )
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryText,
                                modifier = Modifier.clickable { replyTarget = null }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileAvatar(
                            name = state.currentUser.fullName,
                            size = 36.dp,
                            photoRes = state.currentUser.photoRes
                        )
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            placeholder = { Text("Write a comment...") },
                            singleLine = true,
                            shape = RoundedCornerShape(22.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryBlue,
                                unfocusedBorderColor = BorderBlue
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                onAddComment(commentDraft, replyTarget)
                                commentDraft = ""
                                replyTarget = null
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(LoyalChatPrimaryGradient)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post comment", tint = PureWhite)
                        }
                    }
                }
            }
        }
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
    onPollVote: (String, String) -> Unit
) {
    val mostLiked = remember(state.newsPosts) {
        state.newsPosts.sortedByDescending { it.likesCount }.take(5)
    }
    val popularCreators = remember(state.users) {
        state.users.filter { it.isVerified }.take(5)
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
                item {
                    Text("Trending Topics", style = MaterialTheme.typography.titleMedium)
                }
                items(state.trendingTopics, key = { it.id }) { topic ->
                    TrendingTopicCard(topic = topic, onClick = {})
                }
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
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("Most Liked Posts", style = MaterialTheme.typography.titleMedium)
                }
                items(mostLiked, key = { "trend_p_${it.id}" }) { post ->
                    val author = state.users.find { it.id == post.authorId }
                    NewsPostCard(
                        post = post,
                        author = author,
                        onPostClick = { onOpenPostDetails(post.id) },
                        onAuthorClick = { onOpenUserProfile(post.authorId) },
                        onLikeClick = { onTogglePostLike(post.id) },
                        onCommentClick = { onOpenPostDetails(post.id) },
                        onShareClick = { onSharePost(post.id) },
                        onSaveClick = { onTogglePostSave(post.id) },
                        onPollVote = { optId -> onPollVote(post.id, optId) }
                    )
                }
            }
        }
    }
}
