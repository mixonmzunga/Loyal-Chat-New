package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.VoiceNotePlayer
import com.example.audio.VoiceNoteRecorder
import com.example.backend.services.UploadService
import com.example.model.CallType
import com.example.model.ChatAttachmentMeta
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.UserProfile
import com.example.state.LoyalChatUiState
import com.example.ui.components.AppHeader
import com.example.ui.components.ChatDoodleWallpaper
import com.example.ui.components.ChatHeaderVerticalWaveGradient
import com.example.ui.components.ChatImageViewerDialog
import com.example.ui.components.ChatOnlineGreen
import com.example.ui.components.curvedWaveHeaderShape
import com.example.ui.components.ChatMediaPreviewEditorDialog
import com.example.ui.components.ChatPhotoStackBubble
import com.example.ui.components.ChatTimelineItem
import com.example.ui.components.ChatVideoPreviewDialog
import com.example.ui.components.ChatVideoStackBubble
import com.example.ui.components.ChatVideoViewerDialog
import com.example.ui.components.ContactCard
import com.example.ui.components.DraftImageItem
import com.example.ui.components.DraftVideoItem
import com.example.ui.components.EmptyState
import com.example.ui.components.ForwardMessageSheet
import com.example.ui.components.GradientButton
import com.example.ui.components.groupMessagesIntoTimeline
import com.example.ui.components.InlineLoadingFooter
import com.example.ui.components.LoadingPlaceholder
import com.example.ui.components.LoyalSearchBar
import com.example.ui.components.LoyalSticker
import com.example.ui.components.MessageBubble
import com.example.ui.components.MessageComposer
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SettingsItem
import com.example.ui.components.SettingsToggleItem
import com.example.ui.components.TypingIndicatorBubble
import com.example.ui.components.UserProfileHeader
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LoyalChatAppBackground
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun IndividualOrGroupChatScreen(
    conversationId: String,
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onSendMessage: (text: String, imgRes: Int?, isVoice: Boolean, uri: Uri?, replyTo: ChatMessage?) -> Unit,
    onSendMediaBatch: (items: List<Pair<File, String>>, caption: String, replyTo: ChatMessage?) -> Unit = { _, _, _ -> },
    onSendVideoBatch: (uris: List<Uri>, caption: String, replyTo: ChatMessage?) -> Unit = { _, _, _ -> },
    onSendVoiceNote: (file: File, durationLabel: String, replyTo: ChatMessage?) -> Unit = { _, _, _ -> },
    onSendSticker: (sticker: LoyalSticker, replyTo: ChatMessage?) -> Unit = { _, _ -> },
    onForwardMessage: (targetConversationId: String, message: ChatMessage) -> Unit = { _, _ -> },
    onShareImage: (ChatMessage) -> Unit = {},
    onSaveImage: (ChatMessage) -> Unit = {},
    onOpenAttachment: (ChatMessage) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onEditMessage: (messageId: String, newText: String) -> Unit = { _, _ -> },
    onDeleteMessage: (messageId: String) -> Unit = {},
    onRetryMessage: (ChatMessage) -> Unit = {},
    onLoadMoreMessages: () -> Unit = {},
    onToggleReaction: (String, String) -> Unit,
    onVoiceCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onOpenContactDetails: (String) -> Unit,
    onOpenGroupInfo: (String) -> Unit,
    onOpenSharedMedia: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleMute: () -> Unit,
    onTypingChange: (Boolean) -> Unit = {}
) {
    val conversation = state.conversations.find { it.id == conversationId }
    val messages = state.messagesByConversation[conversationId].orEmpty()

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            if (conversation == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                ) {
                    AppHeader(title = "Conversation", onBackClick = onBackClick)
                    if (state.isLoadingInitial) {
                        LoadingPlaceholder()
                    } else {
                        EmptyState(
                            icon = Icons.Filled.Groups,
                            title = "Conversation unavailable",
                            subtitle = "This conversation could not be loaded or no longer exists."
                        )
                    }
                }
            } else {
                ChatConversationPane(
                    conversation = conversation,
                    messages = messages,
                    state = state,
                    showBackButton = true,
                    onBackClick = onBackClick,
                    onSendMessage = onSendMessage,
                    onSendMediaBatch = onSendMediaBatch,
                    onSendVideoBatch = onSendVideoBatch,
                    onSendVoiceNote = onSendVoiceNote,
                    onSendSticker = onSendSticker,
                    onForwardMessage = onForwardMessage,
                    onShareImage = onShareImage,
                    onSaveImage = onSaveImage,
                    onOpenAttachment = onOpenAttachment,
                    onShowMessage = onShowMessage,
                    onEditMessage = onEditMessage,
                    onDeleteMessage = onDeleteMessage,
                    onRetryMessage = onRetryMessage,
                    onLoadMoreMessages = onLoadMoreMessages,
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
                    onToggleMute = onToggleMute,
                    onTypingChange = onTypingChange
                )
            }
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
    onSendMessage: (text: String, imgRes: Int?, isVoice: Boolean, uri: Uri?, replyTo: ChatMessage?) -> Unit,
    onSendMediaBatch: (items: List<Pair<File, String>>, caption: String, replyTo: ChatMessage?) -> Unit = { _, _, _ -> },
    onSendVideoBatch: (uris: List<Uri>, caption: String, replyTo: ChatMessage?) -> Unit = { _, _, _ -> },
    onSendVoiceNote: (file: File, durationLabel: String, replyTo: ChatMessage?) -> Unit = { _, _, _ -> },
    onSendSticker: (sticker: LoyalSticker, replyTo: ChatMessage?) -> Unit = { _, _ -> },
    onForwardMessage: (targetConversationId: String, message: ChatMessage) -> Unit = { _, _ -> },
    onShareImage: (ChatMessage) -> Unit = {},
    onSaveImage: (ChatMessage) -> Unit = {},
    onOpenAttachment: (ChatMessage) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onEditMessage: (messageId: String, newText: String) -> Unit = { _, _ -> },
    onDeleteMessage: (messageId: String) -> Unit = {},
    onRetryMessage: (ChatMessage) -> Unit = {},
    onLoadMoreMessages: () -> Unit = {},
    onToggleReaction: (String, String) -> Unit,
    onVoiceCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onHeaderDetailsClick: () -> Unit,
    onOpenSharedMedia: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleMute: () -> Unit,
    onTypingChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draftText by remember(conversation.id) { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var replyTarget by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    var editingTarget by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var fullScreenViewerState by remember { mutableStateOf<Pair<List<ChatMessage>, Int>?>(null) }
    var fullScreenVideoViewerState by remember { mutableStateOf<Pair<List<ChatMessage>, Int>?>(null) }
    var forwardTargetMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var draftImageItems by remember(conversation.id) { mutableStateOf<List<DraftImageItem>>(emptyList()) }
    var draftVideoItems by remember(conversation.id) { mutableStateOf<List<DraftVideoItem>>(emptyList()) }
    var editorInitialCaption by remember(conversation.id) { mutableStateOf("") }
    var videoEditorInitialCaption by remember(conversation.id) { mutableStateOf("") }
    var isPreparingEditImage by remember { mutableStateOf(false) }
    val timelineItems = remember(messages) { groupMessagesIntoTimeline(messages) }
    val listState = rememberLazyListState()

    val recorder = remember(context) { VoiceNoteRecorder(context.applicationContext) }
    val voicePlayer = remember { VoiceNotePlayer() }
    val recordingState by recorder.state.collectAsStateWithLifecycle()
    val playbackState by voicePlayer.state.collectAsStateWithLifecycle()

    DisposableEffect(conversation.id) {
        onDispose {
            onTypingChange(false)
            recorder.release()
            voicePlayer.stop()
        }
    }

    LaunchedEffect(recordingState.error) {
        recordingState.error?.let { err ->
            onShowMessage(err)
            recorder.clearError()
        }
    }

    LaunchedEffect(playbackState.error) {
        playbackState.error?.let { err ->
            onShowMessage(err)
            voicePlayer.clearError()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voicePlayer.stop()
            recorder.startRecording()
        } else {
            onShowMessage("Microphone permission is required to record voice notes.")
        }
    }

    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            showAttachmentSheet = false
            if (draftImageItems.isEmpty()) {
                editorInitialCaption = draftText.trim()
            }
            val existingUris = draftImageItems.map { it.uri }.toSet()
            val added = uris.filterNot { it in existingUris }.map { DraftImageItem(uri = it) }
            draftImageItems = (draftImageItems + added).take(30)
        }
    }

    val multiVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            showAttachmentSheet = false
            if (draftVideoItems.isEmpty()) {
                videoEditorInitialCaption = draftText.trim()
            }
            val existingUris = draftVideoItems.map { it.uri }.toSet()
            val added = uris.filterNot { it in existingUris }.map { DraftVideoItem(uri = it) }
            draftVideoItems = (draftVideoItems + added).take(10)
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            showAttachmentSheet = false
            onSendMessage(draftText.trim(), null, false, uri, replyTarget)
            draftText = ""
            replyTarget = null
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            showAttachmentSheet = false
            onSendMessage(draftText.trim(), null, false, uri, replyTarget)
            draftText = ""
            replyTarget = null
        }
    }

    val typingUsers = state.typingUsersByConversation[conversation.id].orEmpty()

    LaunchedEffect(timelineItems.size, typingUsers.isNotEmpty()) {
        val total = timelineItems.size + if (typingUsers.isNotEmpty()) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    val contactUser = conversation.primaryUserId?.let { id ->
        state.users.find { it.id == id }
    }
    val isPeerOnline = contactUser?.isOnline ?: conversation.isOnline
    val onlineGroupMembersCount = remember(conversation.isGroup, conversation.participantIds, state.users) {
        if (!conversation.isGroup) 0
        else state.users.count { it.id in conversation.participantIds && it.isOnline }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ChatDoodleWallpaper(
            isDarkTheme = state.appearancePrefs.darkMode,
            modifier = Modifier.fillMaxSize()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Curved vibrant blue wave conversation header bleeding behind status bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(curvedWaveHeaderShape(26f))
                    .background(ChatHeaderVerticalWaveGradient)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 18.dp),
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
                                tint = PureWhite
                            )
                        }
                    } else {
                        Spacer(Modifier.width(12.dp))
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onHeaderDetailsClick)
                            .padding(vertical = 2.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .border(1.5.dp, PureWhite.copy(alpha = 0.88f), CircleShape)
                                .padding(1.5.dp)
                        ) {
                            ProfileAvatar(
                                name = conversation.title,
                                size = 44.dp,
                                photoRes = contactUser?.photoRes,
                                avatarUrl = contactUser?.avatarUrl ?: conversation.avatarUrl,
                                isOnline = if (conversation.isGroup) onlineGroupMembersCount > 0 else isPeerOnline,
                                isGroup = conversation.isGroup,
                                colorStart = conversation.avatarColorStart,
                                colorEnd = conversation.avatarColorEnd
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = conversation.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val statusDotColor: Color?
                            val statusText: String
                            val isStatusBold: Boolean

                            when {
                                typingUsers.isNotEmpty() -> {
                                    statusDotColor = Color(0xFFB3E5FC)
                                    statusText = when {
                                        !conversation.isGroup -> "typing..."
                                        typingUsers.size == 1 -> "${typingUsers.first().substringBefore(" ")} is typing..."
                                        else -> "${typingUsers.size} people are typing..."
                                    }
                                    isStatusBold = true
                                }
                                !conversation.isGroup && isPeerOnline -> {
                                    statusDotColor = null
                                    statusText = "Online"
                                    isStatusBold = false
                                }
                                !conversation.isGroup -> {
                                    statusDotColor = null
                                    val lastSeenRaw = (contactUser?.lastSeen ?: conversation.subtitle).trim()
                                    statusText = when {
                                        lastSeenRaw.isBlank() ||
                                            lastSeenRaw.equals("Online", ignoreCase = true) ||
                                            lastSeenRaw.equals("Recently", ignoreCase = true) -> "Offline"
                                        lastSeenRaw.startsWith("Offline", ignoreCase = true) -> lastSeenRaw
                                        else -> "Offline • $lastSeenRaw"
                                    }
                                    isStatusBold = false
                                }
                                else -> {
                                    statusDotColor = if (onlineGroupMembersCount > 0) ChatOnlineGreen else null
                                    statusText = if (onlineGroupMembersCount > 0) {
                                        "$onlineGroupMembersCount online • ${conversation.subtitle}"
                                    } else {
                                        conversation.subtitle
                                    }
                                    isStatusBold = onlineGroupMembersCount > 0
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (statusDotColor != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(statusDotColor)
                                    )
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = PureWhite.copy(alpha = if (typingUsers.isNotEmpty() || isPeerOnline) 0.96f else 0.82f),
                                    fontWeight = if (isStatusBold) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onVideoCallClick,
                        modifier = Modifier.testTag("chat_video_call_button")
                    ) {
                        Icon(
                            Icons.Filled.Videocam,
                            contentDescription = "Video Call",
                            tint = PureWhite,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    IconButton(
                        onClick = onVoiceCallClick,
                        modifier = Modifier.testTag("chat_voice_call_button")
                    ) {
                        Icon(
                            Icons.Filled.Call,
                            contentDescription = "Voice Call",
                            tint = PureWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = "More options",
                                tint = PureWhite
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
                        text = conversation.groupDescription.ifBlank { conversation.subtitle },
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

        if (state.isUploadingMedia) {
            LinearProgressIndicator(
                progress = { (state.uploadProgress ?: 0.5f).coerceIn(0f, 1f) },
                color = PrimaryBlue,
                trackColor = SoftBlueTint,
                modifier = Modifier.fillMaxWidth()
            )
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
            if (state.loadingMessagesForConv == conversation.id) {
                item {
                    InlineLoadingFooter("Loading messages...")
                }
            } else if (state.hasMoreMessagesByConv[conversation.id] == true) {
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = onLoadMoreMessages) {
                            Text("Load earlier messages", color = PrimaryBlue)
                        }
                    }
                }
            }

            if (messages.isEmpty() && state.loadingMessagesForConv != conversation.id) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Groups,
                        title = "No messages yet",
                        subtitle = "Say hello, drop a sticker, or send a voice note."
                    )
                }
            } else {
                items(timelineItems, key = { it.itemKey }) { timelineItem ->
                    when (timelineItem) {
                        is ChatTimelineItem.PhotoStack -> {
                            ChatPhotoStackBubble(
                                stack = timelineItem,
                                showSenderName = conversation.isGroup,
                                uploadingProgressByMsgId = state.uploadingProgressByMsgId,
                                onOpenStack = { startIdx ->
                                    fullScreenViewerState = timelineItem.messages to startIdx
                                },
                                onRetryFailed = { failedList ->
                                    failedList.forEach { onRetryMessage(it) }
                                },
                                onToggleReaction = { msgId, emoji ->
                                    onToggleReaction(msgId, emoji)
                                },
                                onReplyClick = { primaryMsg ->
                                    editingTarget = null
                                    replyTarget = primaryMsg
                                }
                            )
                        }
                        is ChatTimelineItem.VideoStack -> {
                            ChatVideoStackBubble(
                                stack = timelineItem,
                                showSenderName = conversation.isGroup,
                                uploadingProgressByMsgId = state.uploadingProgressByMsgId,
                                onOpenStack = { startIdx ->
                                    fullScreenVideoViewerState = timelineItem.messages to startIdx
                                },
                                onRetryFailed = { failedList ->
                                    failedList.forEach { onRetryMessage(it) }
                                },
                                onToggleReaction = { msgId, emoji ->
                                    onToggleReaction(msgId, emoji)
                                },
                                onReplyClick = { primaryMsg ->
                                    editingTarget = null
                                    replyTarget = primaryMsg
                                }
                            )
                        }
                        is ChatTimelineItem.Single -> {
                            val msg = timelineItem.message
                            MessageBubble(
                                message = msg,
                                showSenderName = conversation.isGroup,
                                isDownloadingAttachment = state.downloadingAttachmentId == msg.id,
                                uploadProgress = state.uploadingProgressByMsgId[msg.id],
                                playbackState = playbackState,
                                onPlayVoiceNote = {
                                    voicePlayer.togglePlayRemote(context.applicationContext, msg.id, msg.attachmentUrl)
                                },
                                onSeekVoiceNote = { frac ->
                                    if (playbackState.activeKey == msg.id) {
                                        voicePlayer.seekToFraction(frac)
                                    } else {
                                        voicePlayer.togglePlayRemote(context.applicationContext, msg.id, msg.attachmentUrl)
                                    }
                                },
                                onCycleVoiceSpeed = { voicePlayer.cyclePlaybackSpeed() },
                                onOpenAttachment = { onOpenAttachment(msg) },
                                onImageClick = { _ -> fullScreenViewerState = listOf(msg) to 0 },
                                onVideoClick = { fullScreenVideoViewerState = listOf(msg) to 0 },
                                onToggleReaction = { emoji -> onToggleReaction(msg.id, emoji) },
                                onReplyClick = {
                                    editingTarget = null
                                    replyTarget = msg
                                },
                                onEditClick = if (
                                    msg.isFromMe &&
                                    !msg.isVoiceNote &&
                                    msg.stickerId == null &&
                                    msg.attachmentUrl == null &&
                                    !ChatAttachmentMeta.parse(msg.attachmentType).isCallEvent &&
                                    !msg.isDeleted
                                ) {
                                    {
                                        replyTarget = null
                                        editingTarget = msg
                                        draftText = msg.text
                                    }
                                } else null,
                                onDeleteClick = if (msg.isFromMe && !msg.isDeleted) {
                                    { deleteConfirmTarget = msg }
                                } else null,
                                onRetryClick = if (msg.sendFailed) {
                                    { onRetryMessage(msg) }
                                } else null,
                                onForwardClick = { forwardTargetMessage = msg },
                                onCallBackClick = { callType ->
                                    if (callType == CallType.VIDEO) onVideoCallClick() else onVoiceCallClick()
                                }
                            )
                        }
                    }
                }
            }

            if (typingUsers.isNotEmpty()) {
                item(key = "typing_indicator_bubble") {
                    TypingIndicatorBubble(
                        typingUsers = typingUsers,
                        isGroup = conversation.isGroup
                    )
                }
            }
        }

        // Composer with Emoji/Sticker panel + Real Voice Recorder & Listen-Before-Sending Preview
        MessageComposer(
            text = draftText,
            onTextChange = { updated ->
                draftText = updated
                onTypingChange(updated.isNotBlank())
            },
            onSendClick = {
                onTypingChange(false)
                val edit = editingTarget
                if (edit != null) {
                    onEditMessage(edit.id, draftText)
                    editingTarget = null
                    draftText = ""
                } else {
                    onSendMessage(draftText, null, false, null, replyTarget)
                    draftText = ""
                    replyTarget = null
                }
            },
            onAttachmentClick = { showAttachmentSheet = true },
            onStartVoiceRecording = {
                val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                    voicePlayer.stop()
                    recorder.startRecording()
                } else {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            recordingState = recordingState,
            previewPlaybackState = playbackState,
            onStopToPreviewRecording = { recorder.stopForPreview() },
            onCancelVoiceRecording = {
                voicePlayer.stop()
                recorder.discardPreview()
            },
            onTogglePreviewPlayback = {
                val previewFile = recordingState.previewFile
                if (previewFile != null) {
                    voicePlayer.togglePlayLocal("composer_preview", previewFile)
                }
            },
            onSeekPreviewPlayback = { frac ->
                if (playbackState.activeKey == "composer_preview") {
                    voicePlayer.seekToFraction(frac)
                } else {
                    recordingState.previewFile?.let { f ->
                        voicePlayer.togglePlayLocal("composer_preview", f)
                    }
                }
            },
            onSendVoiceNotePreview = {
                voicePlayer.stop()
                recorder.consumePreviewFile()?.let { (file, durLabel) ->
                    onSendVoiceNote(file, durLabel, replyTarget)
                    replyTarget = null
                }
            },
            onStickerSelected = { sticker ->
                onSendSticker(sticker, replyTarget)
                replyTarget = null
            },
            replyingTo = replyTarget,
            editingMessage = editingTarget,
            onCancelReplyOrEdit = {
                if (editingTarget != null) draftText = ""
                editingTarget = null
                replyTarget = null
            },
            onCameraClick = {
                multiPhotoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            isSending = state.isSendingMessage,
            modifier = Modifier
                .navigationBarsPadding()
                .imePadding()
        )
        }
    }

    if (showAttachmentSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachmentSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Share in Chat",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AttachmentShareTile(
                        icon = Icons.Filled.AddPhotoAlternate,
                        title = "Photo",
                        subtitle = "Preview, edit & send",
                        accentColor = PrimaryBlue,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_photo_tile"),
                        onClick = {
                            multiPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                    AttachmentShareTile(
                        icon = Icons.Filled.Videocam,
                        title = "Video",
                        subtitle = "Preview & send clips",
                        accentColor = Color(0xFF7C3AED),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_video_tile"),
                        onClick = {
                            multiVideoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AttachmentShareTile(
                        icon = Icons.Filled.Description,
                        title = "Document",
                        subtitle = "PDF, Word, Excel, ZIP",
                        accentColor = Color(0xFFEA580C),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_document_tile"),
                        onClick = {
                            documentPickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.ms-excel",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/vnd.ms-powerpoint",
                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    "text/plain",
                                    "text/csv",
                                    "application/zip",
                                    "*/*"
                                )
                            )
                        }
                    )
                    AttachmentShareTile(
                        icon = Icons.Filled.AudioFile,
                        title = "Audio File",
                        subtitle = "MP3, M4A, WAV",
                        accentColor = Color(0xFF059669),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_audio_tile"),
                        onClick = {
                            documentPickerLauncher.launch(arrayOf("audio/*"))
                        }
                    )
                }
            }
        }
    }

    if (draftImageItems.isNotEmpty()) {
        ChatMediaPreviewEditorDialog(
            items = draftImageItems,
            initialCaption = editorInitialCaption,
            recipientName = conversation.title,
            onUpdateItems = { updated -> draftImageItems = updated },
            onAddMorePhotos = {
                multiPhotoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = {
                draftImageItems = emptyList()
                editorInitialCaption = ""
            },
            onSend = { exportedFiles, caption ->
                onSendMediaBatch(exportedFiles, caption, replyTarget)
                draftImageItems = emptyList()
                editorInitialCaption = ""
                draftText = ""
                replyTarget = null
            }
        )
    }

    fullScreenViewerState?.let { (viewerMessages, initialIdx) ->
        ChatImageViewerDialog(
            messages = viewerMessages,
            initialIndex = initialIdx,
            isPreparingEdit = isPreparingEditImage,
            statusMessage = state.statusBannerMessage,
            onDismiss = {
                if (!isPreparingEditImage) fullScreenViewerState = null
            },
            onForwardClick = { activeMsg ->
                forwardTargetMessage = activeMsg
                fullScreenViewerState = null
            },
            onShareClick = { activeMsg ->
                onShareImage(activeMsg)
            },
            onEditImageClick = { activeMsg ->
                val url = activeMsg.attachmentUrl ?: return@ChatImageViewerDialog
                if (isPreparingEditImage) return@ChatImageViewerDialog
                isPreparingEditImage = true
                scope.launch {
                    val result = UploadService.downloadToCacheFile(
                        context = context.applicationContext,
                        url = url,
                        subdir = "edited_media",
                        preferredFileName = "edit_${activeMsg.id}.jpg"
                    )
                    isPreparingEditImage = false
                    result.onSuccess { localFile ->
                        fullScreenViewerState = null
                        editorInitialCaption = ""
                        draftImageItems = listOf(DraftImageItem(uri = Uri.fromFile(localFile)))
                    }.onFailure { err ->
                        onShowMessage(err.message ?: "Could not load image for editing.")
                    }
                }
            },
            onSaveClick = { activeMsg ->
                onSaveImage(activeMsg)
            },
            onDeleteClick = { activeMsg ->
                deleteConfirmTarget = activeMsg
                fullScreenViewerState = null
            }
        )
    }

    if (draftVideoItems.isNotEmpty()) {
        ChatVideoPreviewDialog(
            items = draftVideoItems,
            initialCaption = videoEditorInitialCaption,
            recipientName = conversation.title,
            onUpdateItems = { updated -> draftVideoItems = updated },
            onAddMoreVideos = {
                multiVideoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            onDismiss = {
                draftVideoItems = emptyList()
                videoEditorInitialCaption = ""
            },
            onSend = { uris, caption ->
                onSendVideoBatch(uris, caption, replyTarget)
                draftVideoItems = emptyList()
                videoEditorInitialCaption = ""
                draftText = ""
                replyTarget = null
            }
        )
    }

    fullScreenVideoViewerState?.let { (viewerVideos, initialIdx) ->
        ChatVideoViewerDialog(
            messages = viewerVideos,
            initialIndex = initialIdx,
            statusMessage = state.statusBannerMessage,
            onDismiss = { fullScreenVideoViewerState = null },
            onForwardClick = { activeMsg ->
                forwardTargetMessage = activeMsg
                fullScreenVideoViewerState = null
            },
            onShareClick = { activeMsg ->
                onShareImage(activeMsg)
            },
            onSaveClick = { activeMsg ->
                onSaveImage(activeMsg)
            },
            onDeleteClick = { activeMsg ->
                deleteConfirmTarget = activeMsg
                fullScreenVideoViewerState = null
            }
        )
    }

    forwardTargetMessage?.let { msgToForward ->
        ForwardMessageSheet(
            conversations = state.conversations,
            onDismiss = { forwardTargetMessage = null },
            onSelectConversation = { targetConv ->
                onForwardMessage(targetConv.id, msgToForward)
                forwardTargetMessage = null
            }
        )
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete Message?") },
            text = { Text("This will remove the message text for everyone in the chat.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMessage(target.id)
                        deleteConfirmTarget = null
                    }
                ) {
                    Text("Delete", color = MissedCallRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) {
                    Text("Cancel", color = PrimaryBlue)
                }
            }
        )
    }
}

@Composable
private fun AttachmentShareTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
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
    val selectedIds = remember { mutableStateListOf<String>() }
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
                if (selectableUsers.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.Groups,
                            title = "No contacts available",
                            subtitle = "Add or discover friends first before creating a group."
                        )
                    }
                } else {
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
                                    avatarUrl = user.avatarUrl,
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
            }

            Box(modifier = Modifier.padding(16.dp)) {
                GradientButton(
                    text = "Create Group",
                    enabled = groupName.trim().length >= 2,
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
                        subtitle = if (isBlocked) "Contact is currently blocked" else "Prevent messages and calls",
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
    onToggleFavorite: () -> Unit,
    onUpdateGroupDetails: (groupId: String, name: String, description: String, avatarUri: Uri?) -> Unit = { _, _, _, _ -> },
    onLeaveGroup: (groupId: String) -> Unit = {}
) {
    val group = state.conversations.find { it.id == conversationId } ?: return
    val groupMembers = state.groupMembersByGroupId[group.groupId].orEmpty()
    val members = if (groupMembers.isNotEmpty()) {
        groupMembers.map { it.user }
    } else {
        group.participantIds.mapNotNull { id ->
            if (id == state.currentUser.id) state.currentUser else state.users.find { it.id == id }
        }
    }
    val amIAdmin = groupMembers.find { it.user.id == state.currentUser.id }?.role == "admin" ||
        group.createdById == state.currentUser.id

    var showEditDialog by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var editName by remember(group.title) { mutableStateOf(group.title) }
    var editDesc by remember(group.groupDescription) { mutableStateOf(group.groupDescription) }
    var selectedAvatarUri by remember { mutableStateOf<Uri?>(null) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedAvatarUri = uri
        }
    }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "Group Information",
                onBackClick = onBackClick,
                actions = {
                    if (amIAdmin && group.groupId != null) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Group", tint = PrimaryBlue)
                        }
                    }
                }
            )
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
                                avatarUrl = group.avatarUrl,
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
                                text = group.groupDescription.ifBlank { "Group discussion" },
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
                        subtitle = members.take(3).joinToString(", ") { it.fullName.substringBefore(" ") }
                            .ifBlank { "View members" },
                        onClick = onOpenGroupMembers
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "Shared Media",
                        subtitle = "${state.sharedMedia.size} items shared",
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
                if (group.groupId != null) {
                    item {
                        SettingsItem(
                            icon = Icons.AutoMirrored.Filled.ExitToApp,
                            title = "Leave Group",
                            subtitle = "Exit this group conversation",
                            tint = MissedCallRed,
                            onClick = { showLeaveDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog && group.groupId != null) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Group Info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            avatarPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (selectedAvatarUri != null) "New Group Photo Selected" else "Change Group Photo")
                    }
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Group Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editDesc,
                        onValueChange = { editDesc = it },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateGroupDetails(group.groupId, editName, editDesc, selectedAvatarUri)
                        showEditDialog = false
                    }
                ) {
                    Text("Save", color = PrimaryBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel", color = SecondaryText)
                }
            }
        )
    }

    if (showLeaveDialog && group.groupId != null) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text("Leave ${group.title}?") },
            text = { Text("You will no longer receive messages from this group unless re-added by an admin.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLeaveDialog = false
                        onLeaveGroup(group.groupId)
                    }
                ) {
                    Text("Leave", color = MissedCallRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) {
                    Text("Cancel", color = PrimaryBlue)
                }
            }
        )
    }
}

@Composable
fun GroupMembersScreen(
    conversationId: String,
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onAddMember: (groupId: String, userId: String) -> Unit = { _, _ -> },
    onRemoveMember: (groupId: String, userId: String) -> Unit = { _, _ -> },
    onToggleAdminRole: (groupId: String, userId: String, currentRole: String) -> Unit = { _, _, _ -> }
) {
    val group = state.conversations.find { it.id == conversationId } ?: return
    val groupId = group.groupId
    val detailedMembers = groupId?.let { state.groupMembersByGroupId[it] }.orEmpty()
    val fallbackMembers = group.participantIds.mapNotNull { id ->
        val user = if (id == state.currentUser.id) state.currentUser else state.users.find { it.id == id }
        user?.let {
            com.example.model.GroupMemberItem(
                user = it,
                role = if (id == group.createdById || id == state.currentUser.id) "admin" else "member"
            )
        }
    }
    val members = detailedMembers.ifEmpty { fallbackMembers }
    val amIAdmin = members.find { it.user.id == state.currentUser.id }?.role == "admin" ||
        group.createdById == state.currentUser.id
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var manageMemberTarget by remember { mutableStateOf<com.example.model.GroupMemberItem?>(null) }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "Group Members",
                subtitle = "${group.title} • ${members.size} members",
                onBackClick = onBackClick,
                actions = {
                    if (amIAdmin && groupId != null) {
                        IconButton(onClick = { showAddMemberDialog = true }) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = "Add Member", tint = PrimaryBlue)
                        }
                    }
                }
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(members, key = { it.user.id }) { memberItem ->
                    val member = memberItem.user
                    val isMe = member.id == state.currentUser.id
                    val roleLabel = if (memberItem.role == "admin") "Admin" else "Member"
                    ContactCard(
                        user = member,
                        onProfileClick = {
                            if (!isMe) onOpenUserProfile(member.id)
                        },
                        onActionClick = {
                            if (amIAdmin && !isMe && groupId != null) {
                                manageMemberTarget = memberItem
                            } else if (!isMe) {
                                onOpenUserProfile(member.id)
                            }
                        },
                        actionLabel = if (amIAdmin && !isMe) "$roleLabel • Manage" else roleLabel,
                        isActionPrimary = memberItem.role == "admin"
                    )
                }
            }
        }
    }

    manageMemberTarget?.let { target ->
        if (groupId != null) {
            AlertDialog(
                onDismissRequest = { manageMemberTarget = null },
                title = { Text(target.user.fullName) },
                text = {
                    Text(
                        "Current role: ${target.role}. Choose an action for this group member.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onToggleAdminRole(groupId, target.user.id, target.role)
                            manageMemberTarget = null
                        }
                    ) {
                        Text(
                            if (target.role == "admin") "Demote to Member" else "Make Admin",
                            color = PrimaryBlue
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            onRemoveMember(groupId, target.user.id)
                            manageMemberTarget = null
                        }
                    ) {
                        Text("Remove Member", color = MissedCallRed)
                    }
                }
            )
        }
    }

    if (showAddMemberDialog && groupId != null) {
        val currentMemberIds = members.map { it.user.id }.toSet()
        val candidates = state.users.filter { !it.isBrand && it.id !in currentMemberIds }
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Add Member to ${group.title}") },
            text = {
                if (candidates.isEmpty()) {
                    Text("All available contacts are already in this group.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(candidates, key = { it.id }) { candidate ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SoftBlueTint,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddMember(groupId, candidate.id)
                                        showAddMemberDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ProfileAvatar(name = candidate.fullName, size = 36.dp, avatarUrl = candidate.avatarUrl)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(candidate.fullName, style = MaterialTheme.typography.titleSmall)
                                        Text(candidate.username, style = MaterialTheme.typography.bodySmall, color = SecondaryText)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddMemberDialog = false }) {
                    Text("Close", color = PrimaryBlue)
                }
            }
        )
    }
}
