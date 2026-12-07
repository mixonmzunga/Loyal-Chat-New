package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CallType
import com.example.model.ChatFilterTab
import com.example.model.ChatMessage
import com.example.state.LoyalChatUiState
import com.example.ui.components.CategoryTabs
import com.example.ui.components.ChatListItem
import com.example.ui.components.EmptyState
import com.example.ui.components.LoadingPlaceholder
import com.example.ui.components.LoyalChatLogo
import com.example.ui.components.LoyalChatWordmark
import com.example.ui.components.LoyalSearchBar
import com.example.ui.components.LoyalSticker
import com.example.ui.components.adaptiveHorizontalPadding
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.PrimaryBlue
import com.example.ui.components.LoyalPullToRefreshBox
import com.example.ui.theme.PureWhite
import java.io.File

@Composable
fun ChatsScreen(
    state: LoyalChatUiState,
    isWideScreen: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (ChatFilterTab) -> Unit,
    onOpenConversation: (String) -> Unit,
    onSelectDesktopConversation: (String) -> Unit,
    onNewChatClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onOpenCallHistoryClick: () -> Unit,
    onSendMessage: (String, String, Int?, Boolean, Uri?, ChatMessage?) -> Unit,
    onSendMediaBatch: (String, List<Pair<File, String>>, String, ChatMessage?) -> Unit = { _, _, _, _ -> },
    onSendVideoBatch: (String, List<Uri>, String, ChatMessage?) -> Unit = { _, _, _, _ -> },
    onSendVoiceNote: (String, File, String, ChatMessage?) -> Unit = { _, _, _, _ -> },
    onSendSticker: (String, LoyalSticker, ChatMessage?) -> Unit = { _, _, _ -> },
    onForwardMessage: (String, ChatMessage) -> Unit = { _, _ -> },
    onShareImage: (ChatMessage) -> Unit = {},
    onSaveImage: (ChatMessage) -> Unit = {},
    onOpenAttachment: (ChatMessage) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onEditMessage: (String, String, String) -> Unit = { _, _, _ -> },
    onDeleteMessage: (String, String) -> Unit = { _, _ -> },
    onRetryMessage: (String, ChatMessage) -> Unit = { _, _ -> },
    onLoadMoreMessages: (String) -> Unit = {},
    onToggleReaction: (String, String, String) -> Unit,
    onStartCall: (String, String, CallType, List<String>) -> Unit,
    onOpenContactDetails: (String) -> Unit,
    onOpenGroupInfo: (String) -> Unit,
    onOpenSharedMedia: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onRefresh: () -> Unit = {},
    onTypingChange: (String, Boolean) -> Unit = { _, _ -> }
) {
    var showSearchBar by remember { mutableStateOf(false) }

    val filteredConversations = remember(
        state.conversations,
        state.chatSearchQuery,
        state.selectedChatFilter
    ) {
        state.conversations.filter { conv ->
            val matchesQuery = state.chatSearchQuery.isBlank() ||
                conv.title.contains(state.chatSearchQuery, ignoreCase = true) ||
                conv.lastMessage.contains(state.chatSearchQuery, ignoreCase = true)
            val matchesTab = when (state.selectedChatFilter) {
                ChatFilterTab.ALL -> true
                ChatFilterTab.UNREAD -> conv.unreadCount > 0
                ChatFilterTab.PERSONAL -> !conv.isGroup
                ChatFilterTab.GROUPS -> conv.isGroup
                ChatFilterTab.FAVORITES -> conv.isFavorite
            }
            matchesQuery && matchesTab
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val showSplitPane = isWideScreen && maxWidth >= 700.dp
        val listPaneWidth = (maxWidth * 0.37f).coerceIn(290.dp, 390.dp)
        val hPad = adaptiveHorizontalPadding(maxWidth)
        val isCompactHeader = maxWidth < 360.dp

    if (showSplitPane) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left Pane: Chat List
            Column(
                modifier = Modifier
                    .width(listPaneWidth)
                    .fillMaxHeight()
            ) {
                ChatsHeaderBar(
                    horizontalPadding = 14.dp,
                    compact = listPaneWidth < 330.dp,
                    onSearchToggle = { showSearchBar = !showSearchBar },
                    onCallsClick = onOpenCallHistoryClick,
                    onCreateGroupClick = onCreateGroupClick,
                    onNewChatClick = onNewChatClick
                )
                ChatsListBody(
                    horizontalPadding = 14.dp,
                    showSearchBar = showSearchBar,
                    searchQuery = state.chatSearchQuery,
                    onSearchChange = onSearchChange,
                    selectedFilter = state.selectedChatFilter,
                    onSelectFilter = onSelectFilter,
                    conversations = filteredConversations,
                    selectedConversationId = state.selectedDesktopConversationId,
                    state = state,
                    onConversationClick = onSelectDesktopConversation,
                    onNewChatClick = onNewChatClick,
                    onRefresh = onRefresh
                )
            }

            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Right Pane: Active Conversation
            val activeConv = state.conversations.find { it.id == state.selectedDesktopConversationId }
                ?: state.conversations.firstOrNull()
            if (activeConv != null) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    ChatConversationPane(
                        conversation = activeConv,
                        messages = state.messagesByConversation[activeConv.id].orEmpty(),
                        state = state,
                        showBackButton = false,
                        onBackClick = {},
                        onSendMessage = { text, imgRes, voice, uri, replyTo ->
                            onSendMessage(activeConv.id, text, imgRes, voice, uri, replyTo)
                        },
                        onSendMediaBatch = { items, caption, replyTo ->
                            onSendMediaBatch(activeConv.id, items, caption, replyTo)
                        },
                        onSendVideoBatch = { uris, caption, replyTo ->
                            onSendVideoBatch(activeConv.id, uris, caption, replyTo)
                        },
                        onSendVoiceNote = { file, dur, replyTo ->
                            onSendVoiceNote(activeConv.id, file, dur, replyTo)
                        },
                        onSendSticker = { sticker, replyTo ->
                            onSendSticker(activeConv.id, sticker, replyTo)
                        },
                        onForwardMessage = onForwardMessage,
                        onShareImage = onShareImage,
                        onSaveImage = onSaveImage,
                        onOpenAttachment = onOpenAttachment,
                        onShowMessage = onShowMessage,
                        onEditMessage = { msgId, newText ->
                            onEditMessage(activeConv.id, msgId, newText)
                        },
                        onDeleteMessage = { msgId ->
                            onDeleteMessage(activeConv.id, msgId)
                        },
                        onRetryMessage = { msg ->
                            onRetryMessage(activeConv.id, msg)
                        },
                        onLoadMoreMessages = {
                            onLoadMoreMessages(activeConv.id)
                        },
                        onToggleReaction = { msgId, emoji ->
                            onToggleReaction(activeConv.id, msgId, emoji)
                        },
                        onVoiceCallClick = {
                            val targetId = activeConv.primaryUserId ?: activeConv.id
                            onStartCall(targetId, activeConv.title, CallType.VOICE, activeConv.participantIds)
                        },
                        onVideoCallClick = {
                            val targetId = activeConv.primaryUserId ?: activeConv.id
                            onStartCall(targetId, activeConv.title, CallType.VIDEO, activeConv.participantIds)
                        },
                        onHeaderDetailsClick = {
                            if (activeConv.isGroup) {
                                onOpenGroupInfo(activeConv.id)
                            } else {
                                activeConv.primaryUserId?.let(onOpenContactDetails)
                            }
                        },
                        onOpenSharedMedia = { onOpenSharedMedia(activeConv.id) },
                        onToggleFavorite = { onToggleFavorite(activeConv.id) },
                        onToggleMute = { onToggleMute(activeConv.id) },
                        onTypingChange = { typing -> onTypingChange(activeConv.id, typing) }
                    )
                }
            } else {
                Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Filled.ChatBubbleOutline,
                        title = "Select or start a chat",
                        subtitle = "Your conversations will appear here.",
                        actionLabel = "Start New Chat",
                        onActionClick = onNewChatClick
                    )
                }
            }
        }
    } else {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                ChatsHeaderBar(
                    horizontalPadding = hPad,
                    compact = isCompactHeader,
                    onSearchToggle = {
                        showSearchBar = !showSearchBar
                        if (!showSearchBar && state.chatSearchQuery.isNotEmpty()) {
                            onSearchChange("")
                        }
                    },
                    onCallsClick = onOpenCallHistoryClick,
                    onCreateGroupClick = onCreateGroupClick,
                    onNewChatClick = onNewChatClick
                )
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    ChatsListBody(
                        horizontalPadding = hPad,
                        showSearchBar = showSearchBar,
                        searchQuery = state.chatSearchQuery,
                        onSearchChange = onSearchChange,
                        selectedFilter = state.selectedChatFilter,
                        onSelectFilter = onSelectFilter,
                        conversations = filteredConversations,
                        selectedConversationId = null,
                        state = state,
                        onConversationClick = onOpenConversation,
                        onNewChatClick = onNewChatClick,
                        onRefresh = onRefresh
                    )
                    // Floating vibrant blue circular New Chat FAB (reference mockup style)
                    Surface(
                        onClick = onNewChatClick,
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 18.dp, bottom = 18.dp)
                            .size(58.dp)
                            .shadow(
                                elevation = 12.dp,
                                shape = CircleShape,
                                ambientColor = PrimaryBlue.copy(alpha = 0.45f),
                                spotColor = PrimaryBlue.copy(alpha = 0.50f)
                            )
                            .clip(CircleShape)
                            .background(LoyalChatPrimaryGradient)
                            .testTag("new_chat_fab")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.AddComment,
                                contentDescription = "New Conversation",
                                tint = PureWhite,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun ChatsHeaderBar(
    horizontalPadding: Dp = 16.dp,
    compact: Boolean = false,
    onSearchToggle: () -> Unit,
    onCallsClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onNewChatClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val iconTint = if (isDark) MaterialTheme.colorScheme.onSurface else Color(0xFF0F294A)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LoyalChatLogo(size = if (compact) 34.dp else 40.dp)
                Spacer(Modifier.width(10.dp))
                LoyalChatWordmark(
                    fontSize = if (compact) 21.sp else 25.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onSearchToggle,
                    modifier = Modifier.testTag("chats_search_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search chats",
                        tint = iconTint,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("chats_more_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More options",
                            tint = iconTint,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("New Chat") },
                            leadingIcon = { Icon(Icons.Filled.AddComment, contentDescription = null, tint = PrimaryBlue) },
                            onClick = {
                                menuExpanded = false
                                onNewChatClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("New Group") },
                            leadingIcon = { Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = PrimaryBlue) },
                            onClick = {
                                menuExpanded = false
                                onCreateGroupClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Call History") },
                            leadingIcon = { Icon(Icons.Filled.Call, contentDescription = null, tint = PrimaryBlue) },
                            onClick = {
                                menuExpanded = false
                                onCallsClick()
                            }
                        )
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.7.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            )
        }
    }
}

@Composable
private fun ChatsListBody(
    horizontalPadding: Dp = 16.dp,
    showSearchBar: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedFilter: ChatFilterTab,
    onSelectFilter: (ChatFilterTab) -> Unit,
    conversations: List<com.example.model.ChatConversation>,
    selectedConversationId: String?,
    state: LoyalChatUiState,
    onConversationClick: (String) -> Unit,
    onNewChatClick: () -> Unit,
    onRefresh: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        AnimatedVisibility(visible = showSearchBar) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LoyalSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchChange,
                    placeholder = "Search chats...",
                    testTag = "chats_search_bar"
                )
                CategoryTabs(
                    items = ChatFilterTab.entries,
                    selectedItem = selectedFilter,
                    labelProvider = { it.label },
                    onSelect = onSelectFilter
                )
            }
        }

        if (!showSearchBar && selectedFilter != ChatFilterTab.ALL) {
            Box(modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 6.dp)) {
                CategoryTabs(
                    items = ChatFilterTab.entries,
                    selectedItem = selectedFilter,
                    labelProvider = { it.label },
                    onSelect = onSelectFilter
                )
            }
        }

        LoyalPullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            if (state.isLoadingInitial && state.conversations.isEmpty()) {
                LoadingPlaceholder()
            } else if (conversations.isEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 24.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.ChatBubbleOutline,
                            title = "No conversations match",
                            subtitle = "Try another filter tab or start a new conversation with friends.",
                            actionLabel = "Start New Chat",
                            onActionClick = onNewChatClick
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 88.dp)
                ) {
                    itemsIndexed(conversations, key = { _, it -> it.id }) { idx, conv ->
                        val contact = conv.primaryUserId?.let { id ->
                            state.users.find { it.id == id }
                        }
                        ChatListItem(
                            conversation = conv,
                            photoRes = contact?.photoRes,
                            avatarUrl = contact?.avatarUrl ?: conv.avatarUrl,
                            isSelected = conv.id == selectedConversationId,
                            typingUsers = state.typingUsersByConversation[conv.id].orEmpty(),
                            showDivider = idx < conversations.lastIndex,
                            onClick = { onConversationClick(conv.id) }
                        )
                    }
                }
            }
        }
    }
}
