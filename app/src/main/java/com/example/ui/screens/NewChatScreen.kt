package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.UserProfile
import com.example.state.LoyalChatUiState
import com.example.ui.components.AdaptiveContentContainer
import com.example.ui.components.AppHeader
import com.example.ui.components.EmptyState
import com.example.ui.components.LoadingPlaceholder
import com.example.ui.components.LoyalPullToRefreshBox
import com.example.ui.components.LoyalSearchBar
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.adaptiveHorizontalPadding
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.LoyalChatAppBackground
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.PaleBlue
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint

private enum class NewChatFilter(val label: String, val tag: String) {
    ALL("All", "all"),
    ONLINE("Online", "online"),
    FOLLOWING("Following", "following"),
    VERIFIED("Verified", "verified")
}

private val ActiveStatusGreen = Color(0xFF16A34A)

@Composable
fun NewChatScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onSelectUser: (UserProfile) -> Unit,
    onCreateGroupClick: () -> Unit,
    onViewProfile: ((UserProfile) -> Unit)? = null,
    onRefresh: () -> Unit = {}
) {
    val isDark = state.appearancePrefs.darkMode
    var query by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf(NewChatFilter.ALL) }

    val allPeople = remember(state.users, state.currentUser.id) {
        state.users
            .filter { !it.isBrand && it.id != state.currentUser.id }
            .sortedWith(
                compareByDescending<UserProfile> { it.isOnline }
                    .thenByDescending { it.isFollowing }
                    .thenBy { it.fullName.lowercase() }
            )
    }

    val onlineCount = remember(allPeople) { allPeople.count { it.isOnline } }
    val followingCount = remember(allPeople) { allPeople.count { it.isFollowing } }
    val verifiedCount = remember(allPeople) { allPeople.count { it.isVerified } }

    val filteredUsers = remember(allPeople, query, activeFilter) {
        val trimmed = query.trim()
        allPeople
            .filter { user ->
                when (activeFilter) {
                    NewChatFilter.ALL -> true
                    NewChatFilter.ONLINE -> user.isOnline
                    NewChatFilter.FOLLOWING -> user.isFollowing
                    NewChatFilter.VERIFIED -> user.isVerified
                }
            }
            .filter { user ->
                trimmed.isBlank() ||
                    user.fullName.contains(trimmed, ignoreCase = true) ||
                    user.username.contains(trimmed, ignoreCase = true) ||
                    user.location.contains(trimmed, ignoreCase = true) ||
                    user.bio.contains(trimmed, ignoreCase = true) ||
                    user.phone.contains(trimmed, ignoreCase = true)
            }
    }

    val headerSubtitle = remember(allPeople.size, onlineCount) {
        when {
            allPeople.isEmpty() -> "Start a direct or group conversation"
            onlineCount > 0 -> "${allPeople.size} contacts • $onlineCount active now"
            else -> "${allPeople.size} ${if (allPeople.size == 1) "contact" else "contacts"} available"
        }
    }

    LoyalChatAppBackground(isDarkTheme = isDark) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                    )
                )
        ) {
            AppHeader(
                title = "New Chat",
                subtitle = headerSubtitle,
                onBackClick = onBackClick
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val hPad = adaptiveHorizontalPadding(maxWidth)
                AdaptiveContentContainer(
                    maxWidth = 760.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LoyalPullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding()
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                            ),
                        contentPadding = PaddingValues(
                            start = hPad,
                            end = hPad,
                            top = 12.dp,
                            bottom = 28.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Search Bar
                        item(key = "new_chat_search") {
                            LoyalSearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = "Search name, @username, city, or bio...",
                                modifier = Modifier.testTag("new_chat_search_input")
                            )
                        }

                        // Filter Chips Row
                        item(key = "new_chat_filters") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NewChatFilter.entries.forEach { filter ->
                                    val count = when (filter) {
                                        NewChatFilter.ALL -> allPeople.size
                                        NewChatFilter.ONLINE -> onlineCount
                                        NewChatFilter.FOLLOWING -> followingCount
                                        NewChatFilter.VERIFIED -> verifiedCount
                                    }
                                    NewChatFilterChip(
                                        label = "${filter.label} ($count)",
                                        selected = activeFilter == filter,
                                        showOnlineDot = filter == NewChatFilter.ONLINE && onlineCount > 0,
                                        isDark = isDark,
                                        onClick = { activeFilter = filter },
                                        testTag = "new_chat_filter_${filter.tag}"
                                    )
                                }
                            }
                        }

                        // Create New Group Featured Card
                        item(key = "new_chat_create_group") {
                            CreateGroupActionBanner(
                                isDark = isDark,
                                onClick = onCreateGroupClick
                            )
                        }

                        // Section Header
                        if (allPeople.isNotEmpty()) {
                            item(key = "new_chat_section_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = when {
                                            query.isNotBlank() -> "Matching People"
                                            activeFilter == NewChatFilter.ONLINE -> "Active Now"
                                            activeFilter == NewChatFilter.FOLLOWING -> "People You Follow"
                                            activeFilter == NewChatFilter.VERIFIED -> "Verified Accounts"
                                            else -> "All Contacts"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "${filteredUsers.size} shown",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SecondaryText
                                    )
                                }
                            }
                        }

                        // Content State
                        if (state.isLoadingInitial && state.users.isEmpty()) {
                            item(key = "new_chat_loading") { LoadingPlaceholder() }
                        } else if (filteredUsers.isEmpty()) {
                            item(key = "new_chat_empty") {
                                EmptyState(
                                    icon = Icons.Filled.Groups,
                                    title = when {
                                        query.isNotBlank() -> "No matching contacts"
                                        activeFilter != NewChatFilter.ALL -> "No ${activeFilter.label.lowercase()} contacts"
                                        else -> "No contacts yet"
                                    },
                                    subtitle = when {
                                        query.isNotBlank() -> "Try searching with a different name, @username, or location."
                                        activeFilter != NewChatFilter.ALL -> "Switch back to All to see everyone on LoyalChat."
                                        else -> "People will appear here as soon as more users join LoyalChat."
                                    },
                                    actionLabel = if (query.isNotBlank() || activeFilter != NewChatFilter.ALL) "Show All" else null,
                                    onActionClick = if (query.isNotBlank() || activeFilter != NewChatFilter.ALL) {
                                        {
                                            query = ""
                                            activeFilter = NewChatFilter.ALL
                                        }
                                    } else {
                                        null
                                    }
                                )
                            }
                        } else {
                            items(filteredUsers, key = { it.id }) { user ->
                                NewChatContactCard(
                                    user = user,
                                    isDark = isDark,
                                    onMessageClick = { onSelectUser(user) },
                                    onViewProfileClick = onViewProfile?.let { callback ->
                                        { callback(user) }
                                    }
                                )
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewChatFilterChip(
    label: String,
    selected: Boolean,
    showOnlineDot: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = when {
            selected -> PrimaryBlue
            isDark -> MaterialTheme.colorScheme.surface
            else -> PureWhite
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) PrimaryBlue else if (isDark) MaterialTheme.colorScheme.outlineVariant else BorderBlue
        ),
        modifier = Modifier
            .height(38.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showOnlineDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (selected) PureWhite else ActiveStatusGreen)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun CreateGroupActionBanner(
    isDark: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) MaterialTheme.colorScheme.surface else PaleBlue,
        border = BorderStroke(
            width = 1.dp,
            color = if (isDark) PrimaryBlue.copy(alpha = 0.35f) else BorderBlue
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("new_chat_create_group_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(LoyalChatPrimaryGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.GroupAdd,
                    contentDescription = "Create New Group",
                    tint = PureWhite,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Create New Group",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Bring multiple friends together in one conversation",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isDark) PrimaryBlue.copy(alpha = 0.2f) else SoftBlueTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewChatContactCard(
    user: UserProfile,
    isDark: Boolean,
    onMessageClick: () -> Unit,
    onViewProfileClick: (() -> Unit)?
) {
    val cleanHandle = remember(user.username) {
        val trimmed = user.username.trim()
        when {
            trimmed.isBlank() -> ""
            trimmed.startsWith("@") -> trimmed
            else -> "@$trimmed"
        }
    }

    val relationshipLabel = remember(user.isFollowing, user.isFollower) {
        when {
            user.isFollowing && user.isFollower -> "Mutual"
            user.isFollowing -> "Following"
            user.isFollower -> "Follows you"
            else -> null
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onMessageClick)
            .testTag("new_chat_user_card_${user.id}"),
        shape = RoundedCornerShape(22.dp),
        color = if (isDark) MaterialTheme.colorScheme.surface else PureWhite,
        border = BorderStroke(
            width = 1.dp,
            color = if (user.isOnline) {
                PrimaryBlue.copy(alpha = if (isDark) 0.38f else 0.28f)
            } else if (isDark) {
                MaterialTheme.colorScheme.outlineVariant
            } else {
                BorderBlue
            }
        ),
        shadowElevation = if (isDark) 0.dp else 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Identity Row (full width — never cramped by trailing action buttons)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                ProfileAvatar(
                    name = user.fullName,
                    size = 58.dp,
                    photoRes = user.photoRes,
                    avatarUrl = user.avatarUrl,
                    isOnline = user.isOnline,
                    isBrand = user.isBrand,
                    colorStart = user.avatarColorStart,
                    colorEnd = user.avatarColorEnd
                )

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = user.fullName.ifBlank { "LoyalChat User" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (user.isVerified) {
                            VerifiedBadge(size = 17.dp)
                        }
                    }

                    if (cleanHandle.isNotBlank()) {
                        Text(
                            text = cleanHandle,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = PrimaryBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Presence Status Line
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (user.isOnline) ActiveStatusGreen
                                    else SecondaryText.copy(alpha = 0.55f)
                                )
                        )
                        Text(
                            text = if (user.isOnline) {
                                "Active now"
                            } else {
                                user.lastSeen.ifBlank { "Offline" }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (user.isOnline) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (user.isOnline) ActiveStatusGreen else SecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Bio Preview
            if (user.bio.isNotBlank()) {
                Text(
                    text = user.bio.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
            }

            // Detailed Metadata Pills (Location, Relationship, Followers, Phone)
            val hasLocation = user.location.isNotBlank()
            val hasPhone = user.phone.isNotBlank() && !user.phone.contains("@")
            val hasFollowers = user.followersCount.isNotBlank() && user.followersCount != "0"

            if (hasLocation || relationshipLabel != null || hasFollowers || hasPhone || user.isVerified) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (hasLocation) {
                        ContactDetailPill(
                            icon = Icons.Filled.LocationOn,
                            text = user.location.trim(),
                            isDark = isDark
                        )
                    }
                    if (relationshipLabel != null) {
                        ContactDetailPill(
                            icon = Icons.Filled.People,
                            text = relationshipLabel,
                            tint = PrimaryBlue,
                            containerColor = if (isDark) PrimaryBlue.copy(alpha = 0.18f) else SoftBlueTint,
                            isDark = isDark
                        )
                    }
                    if (hasFollowers) {
                        ContactDetailPill(
                            icon = Icons.Filled.Groups,
                            text = "${user.followersCount} followers",
                            isDark = isDark
                        )
                    }
                    if (hasPhone) {
                        ContactDetailPill(
                            icon = Icons.Filled.Phone,
                            text = user.phone.trim(),
                            isDark = isDark
                        )
                    }
                    if (user.isVerified) {
                        ContactDetailPill(
                            icon = Icons.Filled.Verified,
                            text = "Verified",
                            tint = PrimaryBlue,
                            containerColor = if (isDark) PrimaryBlue.copy(alpha = 0.16f) else PaleBlue,
                            isDark = isDark
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.8.dp,
                color = if (isDark) MaterialTheme.colorScheme.outlineVariant else BorderBlue.copy(alpha = 0.85f)
            )

            // Action Buttons Row (48dp height for comfortable Android touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onViewProfileClick != null) {
                    OutlinedButton(
                        onClick = onViewProfileClick,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isDark) MaterialTheme.colorScheme.outlineVariant else BorderBlue
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .weight(1f)
                            .testTag("new_chat_profile_button_${user.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Profile",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                Button(
                    onClick = onMessageClick,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryBlue,
                        contentColor = PureWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .weight(if (onViewProfileClick != null) 1.35f else 1f)
                        .testTag("new_chat_message_button_${user.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "Message",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactDetailPill(
    icon: ImageVector,
    text: String,
    isDark: Boolean,
    tint: Color = SecondaryText,
    containerColor: Color = if (isDark) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f) else PaleBlue
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = if (tint == PrimaryBlue) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (tint == PrimaryBlue) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
