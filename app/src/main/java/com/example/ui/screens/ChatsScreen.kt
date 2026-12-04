package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CallType
import com.example.model.ChatFilterTab
import com.example.model.ChatMessage
import com.example.state.LoyalChatUiState
import com.example.ui.components.CategoryTabs
import com.example.ui.components.ChatListItem
import com.example.ui.components.EmptyState
import com.example.ui.components.LoadingPlaceholder
import com.example.ui.components.LoyalSearchBar
import com.example.ui.components.LoyalSticker
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.PrimaryBlue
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
    onToggleMute: (String) -> Unit
) {
    var showSearchBar by remember { mutableStateOf(true) }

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

    if (isWideScreen) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left Pane: Chat List
            Column(
                modifier = Modifier
                    .width(370.dp)
                    .fillMaxHeight()
            ) {
                ChatsHeaderBar(
                    onSearchToggle = { showSearchBar = !showSearchBar },
                    onCallsClick = onOpenCallHistoryClick,
                    onCreateGroupClick = onCreateGroupClick,
                    onNewChatClick = onNewChatClick
                )
                ChatsListBody(
                    showSearchBar = showSearchBar,
                    searchQuery = state.chatSearchQuery,
                    onSearchChange = onSearchChange,
                    selectedFilter = state.selectedChatFilter,
                    onSelectFilter = onSelectFilter,
                    conversations = filteredConversations,
                    selectedConversationId = state.selectedDesktopConversationId,
                    state = state,
                    onConversationClick = onSelectDesktopConversation,
                    onNewChatClick = onNewChatClick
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
                        onToggleMute = { onToggleMute(activeConv.id) }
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
        Column(modifier = Modifier.fillMaxSize()) {
            ChatsHeaderBar(
                onSearchToggle = { showSearchBar = !showSearchBar },
                onCallsClick = onOpenCallHistoryClick,
                onCreateGroupClick = onCreateGroupClick,
                onNewChatClick = onNewChatClick
            )
            ChatsListBody(
                showSearchBar = showSearchBar,
                searchQuery = state.chatSearchQuery,
                onSearchChange = onSearchChange,
                selectedFilter = state.selectedChatFilter,
                onSelectFilter = onSelectFilter,
                conversations = filteredConversations,
                selectedConversationId = null,
                state = state,
                onConversationClick = onOpenConversation,
                onNewChatClick = onNewChatClick
            )
        }
    }
}

@Composable
private fun ChatsHeaderBar(
    onSearchToggle: () -> Unit,
    onCallsClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onNewChatClick: () -> Unit
) {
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
                text = "Chats",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onCallsClick,
                modifier = Modifier.testTag("chats_calls_button")
            ) {
                Icon(Icons.Filled.Call, contentDescription = "Call History", tint = PrimaryBlue)
            }
            IconButton(
                onClick = onCreateGroupClick,
                modifier = Modifier.testTag("chats_create_group_button")
            ) {
                Icon(Icons.Filled.GroupAdd, contentDescription = "Create Group", tint = PrimaryBlue)
            }
            IconButton(onClick = onSearchToggle) {
                Icon(Icons.Filled.Search, contentDescription = "Search chats", tint = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = onNewChatClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(LoyalChatPrimaryGradient)
                    .testTag("new_chat_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New Conversation", tint = PureWhite)
            }
        }
    }
}

@Composable
private fun ChatsListBody(
    showSearchBar: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedFilter: ChatFilterTab,
    onSelectFilter: (ChatFilterTab) -> Unit,
    conversations: List<com.example.model.ChatConversation>,
    selectedConversationId: String?,
    state: LoyalChatUiState,
    onConversationClick: (String) -> Unit,
    onNewChatClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showSearchBar) {
                LoyalSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchChange,
                    placeholder = "Search chats...",
                    testTag = "chats_search_bar"
                )
            }

            CategoryTabs(
                items = ChatFilterTab.entries,
                selectedItem = selectedFilter,
                labelProvider = { it.label },
                onSelect = onSelectFilter
            )
        }

        if (state.isLoadingInitial && state.conversations.isEmpty()) {
            LoadingPlaceholder()
        } else if (conversations.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.ChatBubbleOutline,
                title = "No conversations match",
                subtitle = "Try another filter tab or start a new conversation with friends.",
                actionLabel = "Start New Chat",
                onActionClick = onNewChatClick
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(conversations, key = { it.id }) { conv ->
                    val contact = conv.primaryUserId?.let { id ->
                        state.users.find { it.id == id }
                    }
                    ChatListItem(
                        conversation = conv,
                        photoRes = contact?.photoRes,
                        avatarUrl = contact?.avatarUrl ?: conv.avatarUrl,
                        isSelected = conv.id == selectedConversationId,
                        onClick = { onConversationClick(conv.id) }
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
