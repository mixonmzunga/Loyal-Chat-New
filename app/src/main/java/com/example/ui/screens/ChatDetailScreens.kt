package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CallType
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.state.LoyalChatUiState
import com.example.ui.components.AppHeader
import com.example.ui.components.ContactCard
import com.example.ui.components.GradientButton
import com.example.ui.components.LoyalSearchBar
import com.example.ui.components.MessageBubble
import com.example.ui.components.MessageComposer
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SettingsItem
import com.example.ui.components.SettingsToggleItem
import com.example.ui.components.UserProfileHeader
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.LoyalChatAppBackground
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PaleBlue
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftBlueTint

@Composable
fun IndividualOrGroupChatScreen(
    conversationId: String,
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onSendMessage: (String, Int?, Boolean) -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onVoiceCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onOpenContactDetails: (String) -> Unit,
    onOpenGroupInfo: (String) -> Unit,
    onOpenSharedMedia: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleMute: () -> Unit
) {
    val conversation = state.conversations.find { it.id == conversationId } ?: return
    val messages = state.messagesByConversation[conversationId].orEmpty()

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            ChatConversationPane(
                conversation = conversation,
                messages = messages,
                state = state,
                showBackButton = true,
                onBackClick = onBackClick,
                onSendMessage = onSendMessage,
                onToggleReaction = onToggleReaction,
                onVoiceCallClick = onVoiceCallClick,
                onVideoCallClick = onVideoCallClick,
                onHeaderDetailsClick = {
                    if (conversation.isGroup) {
                        onOpenGroupInfo(conversation.id)
                    } else {
                        conversation.primaryUserId?.let(onOpenContactDetails)
                    }
                },
                onOpenSharedMedia = onOpenSharedMedia,
                onToggleFavorite = onToggleFavorite,
                onToggleMute = onToggleMute
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatConversationPane(
    conversation: ChatConversation,
    messages: List<ChatMessage>,
    state: LoyalChatUiState,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onSendMessage: (String, Int?, Boolean) -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onVoiceCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onHeaderDetailsClick: () -> Unit,
    onOpenSharedMedia: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleMute: () -> Unit
) {
    var draftText by remember(conversation.id) { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val photoRes = conversation.primaryUserId?.let { id ->
        state.users.find { it.id == id }?.photoRes
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Conversation Header
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onHeaderDetailsClick)
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileAvatar(
                        name = conversation.title,
                        size = 42.dp,
                        photoRes = photoRes,
                        isOnline = conversation.isOnline,
                        isGroup = conversation.isGroup,
                        colorStart = conversation.avatarColorStart,
                        colorEnd = conversation.avatarColorEnd
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = conversation.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = conversation.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (conversation.isOnline && !conversation.isGroup) PrimaryBlue else SecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onVoiceCallClick,
                    modifier = Modifier.testTag("chat_voice_call_button")
                ) {
                    Icon(Icons.Filled.Call, contentDescription = "Voice Call", tint = PrimaryBlue)
                }
                IconButton(
                    onClick = onVideoCallClick,
                    modifier = Modifier.testTag("chat_video_call_button")
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = "Video Call", tint = PrimaryBlue)
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (conversation.isGroup) "Group Info" else "Contact Details") },
                            onClick = {
                                menuExpanded = false
                                onHeaderDetailsClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Shared Media") },
                            onClick = {
                                menuExpanded = false
                                onOpenSharedMedia()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (conversation.isFavorite) "Remove Favorite" else "Mark Favorite") },
                            onClick = {
                                menuExpanded = false
                                onToggleFavorite()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (conversation.isMuted) "Unmute Notifications" else "Mute Notifications") },
                            onClick = {
                                menuExpanded = false
                                onToggleMute()
                            }
                        )
                    }
                }
            }
        }

        // Group member preview strip
        if (conversation.isGroup) {
            Surface(
                color = SoftBlueTint.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onHeaderDetailsClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Groups, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = conversation.groupDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text("Info", style = MaterialTheme.typography.labelSmall, color = PrimaryBlue)
                }
            }
        }

        // Messages list
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                MessageBubble(
                    message = msg,
                    showSenderName = conversation.isGroup,
                    onToggleReaction = { emoji -> onToggleReaction(msg.id, emoji) }
                )
            }
        }

        // Composer
        MessageComposer(
            text = draftText,
            onTextChange = { draftText = it },
            onSendClick = {
                onSendMessage(draftText, null, false)
                draftText = ""
            },
            onAttachmentClick = { showAttachmentSheet = true },
            onVoiceNoteClick = { onSendMessage("", null, true) }
        )
    }

    if (showAttachmentSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachmentSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Share Sample Media",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val samples = listOf(
                    "Sunrise" to R.drawable.img_news_sunrise,
                    "Workspace" to R.drawable.img_news_workspace,
                    "Mountain Lake" to R.drawable.img_news_landscape,
                    "Portrait" to R.drawable.img_social_portrait
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(samples) { (label, resId) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(110.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onSendMessage("Shared $label", resId, false)
                                    showAttachmentSheet = false
                                }
                        ) {
                            Image(
                                painter = painterResource(id = resId),
                                contentDescription = label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(86.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewChatScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onSelectUser: (com.example.model.UserProfile) -> Unit,
    onCreateGroupClick: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filteredUsers = remember(state.users, query) {
        state.users.filter { !it.isBrand }.filter {
            query.isBlank() || it.fullName.contains(query, ignoreCase = true) ||
                it.username.contains(query, ignoreCase = true)
        }
    }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "New Chat",
                subtitle = "Select a contact to message",
                onBackClick = onBackClick
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    LoyalSearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = "Search contacts..."
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.GroupAdd,
                        title = "Create New Group",
                        subtitle = "Start a group chat with multiple friends",
                        onClick = onCreateGroupClick
                    )
                }
                items(filteredUsers, key = { it.id }) { user ->
                    ContactCard(
                        user = user,
                        onProfileClick = { onSelectUser(user) },
                        onActionClick = { onSelectUser(user) },
                        actionLabel = "Message",
                        isActionPrimary = true
                    )
                }
            }
        }
    }
}

@Composable
fun CreateGroupScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onCreateGroup: (String, String, List<String>) -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    var groupDesc by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf("user_alex", "user_sarah") }
    val selectableUsers = remember(state.users) { state.users.filter { !it.isBrand } }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "Create Group",
                subtitle = "${selectedIds.size} members selected",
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
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = groupName,
                                onValueChange = { groupName = it },
                                label = { Text("Group Name") },
                                placeholder = { Text("e.g. Weekend Builders") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PrimaryBlue,
                                    unfocusedBorderColor = BorderBlue
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = groupDesc,
                                onValueChange = { groupDesc = it },
                                label = { Text("Group Description") },
                                placeholder = { Text("What is this group about?") },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PrimaryBlue,
                                    unfocusedBorderColor = BorderBlue
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                item {
                    Text(
                        text = "Select Members",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(selectableUsers, key = { it.id }) { user ->
                    val checked = user.id in selectedIds
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (checked) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (checked) selectedIds.remove(user.id) else selectedIds.add(user.id)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileAvatar(
                                name = user.fullName,
                                size = 44.dp,
                                photoRes = user.photoRes,
                                isOnline = user.isOnline,
                                colorStart = user.avatarColorStart,
                                colorEnd = user.avatarColorEnd
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.fullName, style = MaterialTheme.typography.titleSmall)
                                Text(user.location, style = MaterialTheme.typography.bodySmall, color = SecondaryText)
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (checked) selectedIds.remove(user.id) else selectedIds.add(user.id)
                                },
                                colors = CheckboxDefaults.colors(checkedColor = PrimaryBlue)
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.padding(16.dp)) {
                GradientButton(
                    text = "Create Group",
                    leadingIcon = Icons.Filled.Check,
                    onClick = { onCreateGroup(groupName, groupDesc, selectedIds.toList()) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun ContactDetailsScreen(
    userId: String,
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onMessageClick: () -> Unit,
    onVoiceCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onOpenSharedMedia: () -> Unit,
    onToggleFollow: () -> Unit,
    onToggleBlock: () -> Unit
) {
    val user = state.users.find { it.id == userId } ?: return
    val isBlocked = userId in state.blockedUserIds

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = "Contact Details", onBackClick = onBackClick)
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
                            onClick = onVoiceCallClick,
                            height = 46.dp,
                            modifier = Modifier.weight(1f)
                        )
                        GradientButton(
                            text = "Video Call",
                            leadingIcon = Icons.Filled.Videocam,
                            onClick = onVideoCallClick,
                            height = 46.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "Shared Media & Files",
                        subtitle = "${state.sharedMedia.size} photos and videos",
                        onClick = onOpenSharedMedia
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Block,
                        title = if (isBlocked) "Unblock ${user.fullName}" else "Block ${user.fullName}",
                        subtitle = if (isBlocked) "Contact is currently blocked in preview" else "Prevent messages and calls",
                        tint = MissedCallRed,
                        onClick = onToggleBlock
                    )
                }
            }
        }
    }
}

@Composable
fun GroupInfoScreen(
    conversationId: String,
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onOpenGroupMembers: () -> Unit,
    onOpenSharedMedia: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val group = state.conversations.find { it.id == conversationId } ?: return
    val members = group.participantIds.mapNotNull { id ->
        if (id == state.currentUser.id) state.currentUser else state.users.find { it.id == id }
    }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = "Group Information", onBackClick = onBackClick)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ProfileAvatar(
                                name = group.title,
                                size = 84.dp,
                                isGroup = true,
                                colorStart = group.avatarColorStart,
                                colorEnd = group.avatarColorEnd
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(group.title, style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(group.subtitle, style = MaterialTheme.typography.bodySmall, color = PrimaryBlue)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = group.groupDescription,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SecondaryText
                            )
                        }
                    }
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Groups,
                        title = "Group Members (${members.size})",
                        subtitle = members.take(3).joinToString(", ") { it.fullName.substringBefore(" ") },
                        onClick = onOpenGroupMembers
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "Shared Media",
                        subtitle = "${state.sharedMedia.size} items shared in group",
                        onClick = onOpenSharedMedia
                    )
                }
                item {
                    SettingsToggleItem(
                        icon = Icons.Filled.NotificationsOff,
                        title = "Mute Group Notifications",
                        subtitle = "Silence alerts for new group messages",
                        checked = group.isMuted,
                        onCheckedChange = { onToggleMute() }
                    )
                }
                item {
                    SettingsToggleItem(
                        icon = Icons.Filled.Star,
                        title = "Pin to Favorites",
                        subtitle = "Keep this group in your Favorites tab",
                        checked = group.isFavorite,
                        onCheckedChange = { onToggleFavorite() }
                    )
                }
            }
        }
    }
}

@Composable
fun GroupMembersScreen(
    conversationId: String,
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onOpenUserProfile: (String) -> Unit
) {
    val group = state.conversations.find { it.id == conversationId } ?: return
    val members = group.participantIds.mapNotNull { id ->
        if (id == state.currentUser.id) state.currentUser else state.users.find { it.id == id }
    }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "Group Members",
                subtitle = "${group.title} • ${members.size} members",
                onBackClick = onBackClick
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(members, key = { it.id }) { member ->
                    val isAdmin = member.id == state.currentUser.id
                    ContactCard(
                        user = member,
                        onProfileClick = {
                            if (member.id != state.currentUser.id) onOpenUserProfile(member.id)
                        },
                        onActionClick = {
                            if (member.id != state.currentUser.id) onOpenUserProfile(member.id)
                        },
                        actionLabel = if (isAdmin) "Admin" else "View",
                        isActionPrimary = !isAdmin
                    )
                }
            }
        }
    }
}
