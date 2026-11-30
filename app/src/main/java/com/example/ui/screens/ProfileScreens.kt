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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CallType
import com.example.state.LoyalChatUiState
import com.example.ui.components.AppHeader
import com.example.ui.components.CategoryTabs
import com.example.ui.components.ContactCard
import com.example.ui.components.EmptyState
import com.example.ui.components.GradientButton
import com.example.ui.components.NewsPostCard
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SettingsItem
import com.example.ui.components.UserProfileHeader
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LoyalChatAppBackground
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint

enum class ProfileMediaTab(val label: String) {
    POSTS("Posts"),
    PHOTOS("Photos"),
    VIDEOS("Videos")
}

@Composable
fun ProfileScreen(
    state: LoyalChatUiState,
    onEditProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onOpenSavedPosts: () -> Unit,
    onOpenMediaGallery: () -> Unit,
    onOpenFollowers: (Int) -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onTogglePostLike: (String) -> Unit,
    onTogglePostSave: (String) -> Unit,
    onSharePost: (String) -> Unit,
    onPollVote: (String, String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(ProfileMediaTab.POSTS) }
    val myPosts = remember(state.newsPosts, state.currentUser.id) {
        state.newsPosts.filter { it.authorId == state.currentUser.id }
    }
    val photos = remember(state.sharedMedia) { state.sharedMedia.filter { !it.isVideo } }
    val videos = remember(state.sharedMedia) { state.sharedMedia.filter { it.isVideo } }

    Column(modifier = Modifier.fillMaxSize()) {
        // Profile Header Bar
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
                    text = "Profile",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.testTag("profile_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Settings",
                        tint = PrimaryBlue
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                UserProfileHeader(
                    user = state.currentUser,
                    coverImageRes = state.coverImageRes,
                    isCurrentUser = true,
                    onPrimaryAction = onEditProfileClick,
                    onFollowersStatClick = { onOpenFollowers(0) },
                    onFollowingStatClick = { onOpenFollowers(1) }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsItem(
                        icon = Icons.Filled.Bookmark,
                        title = "Saved Posts",
                        subtitle = "${state.newsPosts.count { it.isSaved }} saved",
                        onClick = onOpenSavedPosts,
                        modifier = Modifier.weight(1f)
                    )
                    SettingsItem(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "Media Gallery",
                        subtitle = "${state.sharedMedia.size} items",
                        onClick = onOpenMediaGallery,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                CategoryTabs(
                    items = ProfileMediaTab.entries,
                    selectedItem = selectedTab,
                    labelProvider = { it.label },
                    onSelect = { selectedTab = it }
                )
            }

            when (selectedTab) {
                ProfileMediaTab.POSTS -> {
                    if (myPosts.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Filled.PhotoLibrary,
                                title = "No posts yet",
                                subtitle = "Share your first update from the News tab."
                            )
                        }
                    } else {
                        items(myPosts, key = { "prof_${it.id}" }) { post ->
                            NewsPostCard(
                                post = post,
                                author = state.currentUser,
                                onPostClick = { onOpenPostDetails(post.id) },
                                onAuthorClick = {},
                                onLikeClick = { onTogglePostLike(post.id) },
                                onCommentClick = { onOpenPostDetails(post.id) },
                                onShareClick = { onSharePost(post.id) },
                                onSaveClick = { onTogglePostSave(post.id) },
                                onPollVote = { optId -> onPollVote(post.id, optId) }
                            )
                        }
                    }
                }
                ProfileMediaTab.PHOTOS -> {
                    items(photos.chunked(2)) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { item ->
                                MediaTile(
                                    imageRes = item.imageRes,
                                    title = item.title,
                                    isVideo = false,
                                    duration = null,
                                    onClick = onOpenMediaGallery,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                ProfileMediaTab.VIDEOS -> {
                    items(videos.chunked(2)) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { item ->
                                MediaTile(
                                    imageRes = item.imageRes,
                                    title = item.title,
                                    isVideo = true,
                                    duration = item.duration,
                                    onClick = onOpenMediaGallery,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MediaTile(
    imageRes: Int,
    title: String,
    isVideo: Boolean,
    duration: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.1f)
        ) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DeepNavy.copy(alpha = 0.28f))
                )
                Surface(
                    shape = CircleShape,
                    color = PureWhite.copy(alpha = 0.9f),
                    modifier = Modifier
                        .size(40.dp)
                        .align(Alignment.Center)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Video", tint = PrimaryBlue)
                    }
                }
                if (duration != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = DeepNavy.copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = duration,
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EditProfileScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onSaveChanges: (
        fullName: String,
        username: String,
        bio: String,
        location: String,
        coverRes: Int,
        avatarPhotoRes: Int?
    ) -> Unit
) {
    var fullName by remember { mutableStateOf(state.currentUser.fullName) }
    var username by remember { mutableStateOf(state.currentUser.username) }
    var bio by remember { mutableStateOf(state.currentUser.bio) }
    var location by remember { mutableStateOf(state.currentUser.location) }
    var coverRes by remember { mutableIntStateOf(state.coverImageRes) }
    var avatarRes by remember { mutableStateOf(state.currentUser.photoRes) }

    val coverChoices = listOf(
        "Lake" to R.drawable.img_news_landscape,
        "Sunrise" to R.drawable.img_news_sunrise,
        "Studio" to R.drawable.img_news_workspace
    )

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = "Edit Profile", onBackClick = onBackClick)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            ProfileAvatar(
                                name = fullName,
                                size = 86.dp,
                                photoRes = avatarRes,
                                isOnline = true
                            )
                            Surface(
                                shape = CircleShape,
                                color = PrimaryBlue,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        avatarRes = if (avatarRes == null) R.drawable.img_social_portrait else null
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.CameraAlt,
                                        contentDescription = "Change profile picture",
                                        tint = PureWhite,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Tap camera icon to toggle sample avatar style",
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryText
                        )
                    }
                }

                Text("Cover Image", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    coverChoices.forEach { (label, resId) ->
                        val selected = coverRes == resId
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) PrimaryBlue else BorderBlue),
                            modifier = Modifier
                                .width(124.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { coverRes = resId }
                        ) {
                            Column {
                                Image(
                                    painter = painterResource(id = resId),
                                    contentDescription = label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(68.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) PrimaryBlue else SecondaryText,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PrimaryBlue, unfocusedBorderColor = BorderBlue),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PrimaryBlue, unfocusedBorderColor = BorderBlue),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PrimaryBlue, unfocusedBorderColor = BorderBlue),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PrimaryBlue, unfocusedBorderColor = BorderBlue),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.currentUser.phone,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Phone Number") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BorderBlue, unfocusedBorderColor = BorderBlue),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(modifier = Modifier.padding(16.dp)) {
                GradientButton(
                    text = "Save Changes",
                    leadingIcon = Icons.Filled.Check,
                    onClick = { onSaveChanges(fullName, username, bio, location, coverRes, avatarRes) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun UserProfilePreviewScreen(
    userId: String,
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onToggleFollow: () -> Unit,
    onMessageClick: () -> Unit,
    onStartCall: (CallType) -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onTogglePostLike: (String) -> Unit,
    onTogglePostSave: (String) -> Unit,
    onSharePost: (String) -> Unit,
    onPollVote: (String, String) -> Unit
) {
    val user = state.users.find { it.id == userId } ?: return
    val userPosts = state.newsPosts.filter { it.authorId == userId }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = user.fullName, subtitle = user.username, onBackClick = onBackClick)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    UserProfileHeader(
                        user = user,
                        coverImageRes = R.drawable.img_news_sunrise,
                        isCurrentUser = false,
                        onPrimaryAction = onToggleFollow,
                        onSecondaryAction = onMessageClick
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GradientButton(
                            text = "Voice Call",
                            leadingIcon = Icons.Filled.Call,
                            onClick = { onStartCall(CallType.VOICE) },
                            height = 44.dp,
                            modifier = Modifier.weight(1f)
                        )
                        GradientButton(
                            text = "Video Call",
                            leadingIcon = Icons.Filled.Videocam,
                            onClick = { onStartCall(CallType.VIDEO) },
                            height = 44.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Text("Recent Posts", style = MaterialTheme.typography.titleMedium)
                }
                if (userPosts.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.PhotoLibrary,
                            title = "No posts yet",
                            subtitle = "${user.fullName} hasn't shared public posts yet."
                        )
                    }
                } else {
                    items(userPosts, key = { "uprof_${it.id}" }) { post ->
                        NewsPostCard(
                            post = post,
                            author = user,
                            onPostClick = { onOpenPostDetails(post.id) },
                            onAuthorClick = {},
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
}

@Composable
fun FollowersFollowingScreen(
    initialTab: Int,
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onToggleFollow: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    val tabs = listOf("Followers", "Following")
    val listUsers = remember(state.users, selectedTab) {
        if (selectedTab == 0) state.users.filter { it.isFollower }
        else state.users.filter { it.isFollowing }
    }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = if (selectedTab == 0) "Followers" else "Following",
                subtitle = state.currentUser.fullName,
                onBackClick = onBackClick
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                CategoryTabs(
                    items = listOf(0, 1),
                    selectedItem = selectedTab,
                    labelProvider = { tabs[it] },
                    onSelect = { selectedTab = it }
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(listUsers, key = { "ff_${selectedTab}_${it.id}" }) { user ->
                    ContactCard(
                        user = user,
                        onProfileClick = { onOpenUserProfile(user.id) },
                        onActionClick = { onToggleFollow(user.id) },
                        actionLabel = if (user.isFollowing) "Following" else "Follow"
                    )
                }
            }
        }
    }
}

@Composable
fun SavedPostsScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onTogglePostLike: (String) -> Unit,
    onTogglePostSave: (String) -> Unit,
    onSharePost: (String) -> Unit,
    onPollVote: (String, String) -> Unit
) {
    val saved = remember(state.newsPosts) { state.newsPosts.filter { it.isSaved } }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "Saved Posts",
                subtitle = "${saved.size} bookmarked updates",
                onBackClick = onBackClick
            )
            if (saved.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.Bookmark,
                    title = "No saved posts",
                    subtitle = "Tap the bookmark icon on any News post to save it here."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(saved, key = { "saved_${it.id}" }) { post ->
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
}

@Composable
fun MediaGalleryScreen(
    title: String,
    state: LoyalChatUiState,
    onBackClick: () -> Unit
) {
    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = title,
                subtitle = "${state.sharedMedia.size} photos & videos",
                onBackClick = onBackClick
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.sharedMedia.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column {
                                    MediaTile(
                                        imageRes = item.imageRes,
                                        title = item.title,
                                        isVideo = item.isVideo,
                                        duration = item.duration,
                                        onClick = {}
                                    )
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${item.senderName} • ${item.dateLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SecondaryText
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
