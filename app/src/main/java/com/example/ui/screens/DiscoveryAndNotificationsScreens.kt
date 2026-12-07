package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.state.LoyalChatUiState
import com.example.ui.components.AdaptiveContentContainer
import com.example.ui.components.AppHeader
import com.example.ui.components.CategoryTabs
import com.example.ui.components.ChatListItem
import com.example.ui.components.ContactCard
import com.example.ui.components.EmptyState
import com.example.ui.components.InlineLoadingFooter
import com.example.ui.components.LoadingPlaceholder
import com.example.ui.components.LoyalSearchBar
import com.example.ui.components.NewsPostCard
import com.example.ui.components.NotificationItem
import com.example.ui.components.TrendingTopicCard
import com.example.ui.theme.LoyalChatAppBackground
import com.example.ui.theme.PrimaryBlue

@Composable
fun NotificationsScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onSelectUnreadOnly: (Boolean) -> Unit,
    onMarkAllRead: () -> Unit,
    onNotificationClick: (com.example.model.AppNotification) -> Unit
) {
    val visibleNotifications = remember(state.notifications, state.showUnreadNotificationsOnly) {
        if (state.showUnreadNotificationsOnly) state.notifications.filter { !it.isRead }
        else state.notifications
    }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "Notifications",
                subtitle = "${state.unreadNotificationsCount} unread",
                onBackClick = onBackClick,
                actions = {
                    TextButton(onClick = onMarkAllRead) {
                        Text("Mark all read", color = PrimaryBlue)
                    }
                }
            )
            AdaptiveContentContainer(maxWidth = 740.dp, modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        CategoryTabs(
                            items = listOf(false, true),
                            selectedItem = state.showUnreadNotificationsOnly,
                            labelProvider = { if (it) "Unread" else "All" },
                            onSelect = onSelectUnreadOnly
                        )
                    }
                    if (state.isLoadingInitial && state.notifications.isEmpty()) {
                        LoadingPlaceholder()
                    } else if (visibleNotifications.isEmpty()) {
                        EmptyState(
                            icon = Icons.Filled.NotificationsNone,
                            title = "All caught up!",
                            subtitle = "You have no unread notifications right now."
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(visibleNotifications, key = { it.id }) { notif ->
                                val actor = state.users.find { it.id == notif.userId }
                                NotificationItem(
                                    notification = notif,
                                    actor = actor,
                                    onClick = { onNotificationClick(notif) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

enum class DiscoverSectionTab(val label: String) {
    ALL("All"),
    PEOPLE("People"),
    GROUPS("Groups"),
    NEWS("News"),
    TOPICS("Topics")
}

@Composable
fun SearchDiscoverScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onTogglePostLike: (String) -> Unit,
    onTogglePostSave: (String) -> Unit,
    onSharePost: (String) -> Unit,
    onPollVote: (String, String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(DiscoverSectionTab.ALL) }
    val q = state.searchDiscoverQuery.trim()

    val people = remember(state.users, state.searchResults.people, q) {
        if (q.isNotEmpty() && state.searchResults.people.isNotEmpty()) {
            state.searchResults.people
        } else {
            state.users.filter {
                q.isEmpty() || it.fullName.contains(q, ignoreCase = true) ||
                    it.username.contains(q, ignoreCase = true) ||
                    it.location.contains(q, ignoreCase = true)
            }
        }
    }
    val groups = remember(state.conversations, state.searchResults.groups, q) {
        if (q.isNotEmpty() && state.searchResults.groups.isNotEmpty()) {
            state.searchResults.groups
        } else {
            state.conversations.filter { it.isGroup }.filter {
                q.isEmpty() || it.title.contains(q, ignoreCase = true) ||
                    it.groupDescription.contains(q, ignoreCase = true)
            }
        }
    }
    val posts = remember(state.newsPosts, state.searchResults.posts, q) {
        if (q.isNotEmpty() && state.searchResults.posts.isNotEmpty()) {
            state.searchResults.posts
        } else {
            state.newsPosts.filter {
                q.isEmpty() || it.content.contains(q, ignoreCase = true) ||
                    it.authorName.contains(q, ignoreCase = true)
            }
        }
    }
    val topics = remember(state.trendingTopics, q) {
        state.trendingTopics.filter {
            q.isEmpty() || it.tag.contains(q, ignoreCase = true) ||
                it.summary.contains(q, ignoreCase = true)
        }
    }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "Search & Discover",
                subtitle = "People, groups, news & trending topics",
                onBackClick = onBackClick
            )
            AdaptiveContentContainer(maxWidth = 740.dp, modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LoyalSearchBar(
                            query = state.searchDiscoverQuery,
                            onQueryChange = onSearchChange,
                            placeholder = "Search people, groups, or news..."
                        )
                        CategoryTabs(
                            items = DiscoverSectionTab.entries,
                            selectedItem = selectedTab,
                            labelProvider = { it.label },
                            onSelect = { selectedTab = it }
                        )
                        if (state.isSearching) {
                            InlineLoadingFooter(label = "Searching...")
                        }
                    }

                    if (people.isEmpty() && groups.isEmpty() && posts.isEmpty() && topics.isEmpty() && !state.isSearching) {
                        EmptyState(
                            icon = Icons.Filled.SearchOff,
                            title = "No matching results",
                            subtitle = "Try another keyword to discover people, groups, and trending posts."
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                    if ((selectedTab == DiscoverSectionTab.ALL || selectedTab == DiscoverSectionTab.PEOPLE) && people.isNotEmpty()) {
                        item {
                            Text(
                                text = if (q.isEmpty()) "Suggested Connections & Popular Accounts" else "People (${people.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(
                            items = if (selectedTab == DiscoverSectionTab.ALL) people.take(5) else people,
                            key = { "disc_u_${it.id}" }
                        ) { user ->
                            ContactCard(
                                user = user,
                                onProfileClick = { onOpenUserProfile(user.id) },
                                onActionClick = { onToggleFollow(user.id) },
                                actionLabel = if (user.isFollowing) "Following" else "Follow"
                            )
                        }
                    }

                    if ((selectedTab == DiscoverSectionTab.ALL || selectedTab == DiscoverSectionTab.GROUPS) && groups.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Text("Groups (${groups.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        items(
                            items = if (selectedTab == DiscoverSectionTab.ALL) groups.take(3) else groups,
                            key = { "disc_g_${it.id}" }
                        ) { group ->
                            ChatListItem(
                                conversation = group,
                                photoRes = null,
                                avatarUrl = group.avatarUrl,
                                onClick = { onOpenConversation(group.id) }
                            )
                        }
                    }

                    if ((selectedTab == DiscoverSectionTab.ALL || selectedTab == DiscoverSectionTab.TOPICS) && topics.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Text("Trending Topics", style = MaterialTheme.typography.titleMedium)
                        }
                        items(
                            items = if (selectedTab == DiscoverSectionTab.ALL) topics.take(3) else topics,
                            key = { "disc_t_${it.id}" }
                        ) { topic ->
                            TrendingTopicCard(topic = topic, onClick = {})
                        }
                    }

                    if ((selectedTab == DiscoverSectionTab.ALL || selectedTab == DiscoverSectionTab.NEWS) && posts.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Text("News & Stories (${posts.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        items(
                            items = if (selectedTab == DiscoverSectionTab.ALL) posts.take(4) else posts,
                            key = { "disc_p_${it.id}" }
                        ) { post ->
                            val author = state.users.find { it.id == post.authorId }
                                ?: if (post.authorId == state.currentUser.id) state.currentUser else null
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
        }
    }
}
