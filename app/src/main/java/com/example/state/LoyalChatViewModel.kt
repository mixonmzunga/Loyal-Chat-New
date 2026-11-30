package com.example.state

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import com.example.R
import com.example.data.MockDataRepository
import com.example.model.AppearancePreferences
import com.example.model.AppNotification
import com.example.model.CallDirection
import com.example.model.CallFilter
import com.example.model.CallRecord
import com.example.model.CallType
import com.example.model.ChatConversation
import com.example.model.ChatFilterTab
import com.example.model.ChatMessage
import com.example.model.CountryCode
import com.example.model.MediaItem
import com.example.model.NewsCategoryTab
import com.example.model.NewsPost
import com.example.model.NotificationPreferences
import com.example.model.PollOption
import com.example.model.PostComment
import com.example.model.PostVisualType
import com.example.model.PrivacyPreferences
import com.example.model.TrendingTopic
import com.example.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ActiveCallUiState(
    val contactId: String,
    val contactName: String,
    val callType: CallType,
    val isIncoming: Boolean = false,
    val statusText: String = "Connected",
    val durationText: String = "00:12",
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraOn: Boolean = true,
    val isFrontCamera: Boolean = true,
    val showKeypad: Boolean = false
)

data class LoyalChatUiState(
    val currentUser: UserProfile = MockDataRepository.currentUser,
    val coverImageRes: Int = R.drawable.img_news_landscape,
    val users: List<UserProfile> = MockDataRepository.users,
    val selectedCountry: CountryCode = MockDataRepository.countries.first(),
    val authFullName: String = "Mixon Mzunga",
    val authPhoneNumber: String = "999 123 456",
    val conversations: List<ChatConversation> = MockDataRepository.conversations,
    val messagesByConversation: Map<String, List<ChatMessage>> = MockDataRepository.initialMessages,
    val chatSearchQuery: String = "",
    val selectedChatFilter: ChatFilterTab = ChatFilterTab.ALL,
    val selectedDesktopConversationId: String = "conv_alex",
    val callHistory: List<CallRecord> = MockDataRepository.callHistory,
    val selectedCallFilter: CallFilter = CallFilter.ALL,
    val callSearchQuery: String = "",
    val activeCall: ActiveCallUiState? = null,
    val newsPosts: List<NewsPost> = MockDataRepository.newsPosts,
    val selectedNewsCategory: NewsCategoryTab = NewsCategoryTab.FOR_YOU,
    val comments: List<PostComment> = MockDataRepository.comments,
    val notifications: List<AppNotification> = MockDataRepository.notifications,
    val showUnreadNotificationsOnly: Boolean = false,
    val trendingTopics: List<TrendingTopic> = MockDataRepository.trendingTopics,
    val sharedMedia: List<MediaItem> = MockDataRepository.sharedMedia,
    val searchDiscoverQuery: String = "",
    val privacyPrefs: PrivacyPreferences = PrivacyPreferences(),
    val notificationPrefs: NotificationPreferences = NotificationPreferences(),
    val appearancePrefs: AppearancePreferences = AppearancePreferences(),
    val blockedUserIds: Set<String> = emptySet(),
    val statusBannerMessage: String? = null
) {
    val totalUnreadChatsCount: Int
        get() = conversations.sumOf { it.unreadCount }

    val unreadNotificationsCount: Int
        get() = notifications.count { !it.isRead }
}

class LoyalChatViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(LoyalChatUiState())
    val uiState: StateFlow<LoyalChatUiState> = _uiState.asStateFlow()

    fun clearBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun showBanner(message: String) {
        _uiState.update { it.copy(statusBannerMessage = message) }
    }

    // --- Auth UI state (frontend demo only) ---
    fun selectCountry(country: CountryCode) {
        _uiState.update { it.copy(selectedCountry = country) }
    }

    fun updateAuthFullName(name: String) {
        _uiState.update { it.copy(authFullName = name) }
    }

    fun updateAuthPhone(phone: String) {
        _uiState.update { it.copy(authPhoneNumber = phone) }
    }

    // --- Chats ---
    fun updateChatSearch(query: String) {
        _uiState.update { it.copy(chatSearchQuery = query) }
    }

    fun selectChatFilter(tab: ChatFilterTab) {
        _uiState.update { it.copy(selectedChatFilter = tab) }
    }

    fun selectDesktopConversation(conversationId: String) {
        markConversationRead(conversationId)
        _uiState.update { it.copy(selectedDesktopConversationId = conversationId) }
    }

    fun markConversationRead(conversationId: String) {
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { conv ->
                    if (conv.id == conversationId) conv.copy(unreadCount = 0) else conv
                }
            )
        }
    }

    fun toggleFavoriteConversation(conversationId: String) {
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { conv ->
                    if (conv.id == conversationId) conv.copy(isFavorite = !conv.isFavorite) else conv
                }
            )
        }
    }

    fun toggleMuteConversation(conversationId: String) {
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { conv ->
                    if (conv.id == conversationId) conv.copy(isMuted = !conv.isMuted) else conv
                }
            )
        }
    }

    fun sendMessage(
        conversationId: String,
        text: String,
        @DrawableRes attachmentImageRes: Int? = null,
        isVoiceNote: Boolean = false
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && attachmentImageRes == null && !isVoiceNote) return

        val msgText = when {
            isVoiceNote -> "Voice message (0:14)"
            trimmed.isEmpty() && attachmentImageRes != null -> "Shared a photo"
            else -> trimmed
        }

        val newMessage = ChatMessage(
            id = "m_${System.currentTimeMillis()}",
            conversationId = conversationId,
            senderId = _uiState.value.currentUser.id,
            senderName = _uiState.value.currentUser.fullName,
            text = msgText,
            timestamp = "Just now",
            isFromMe = true,
            isRead = true,
            attachmentImageRes = attachmentImageRes,
            isVoiceNote = isVoiceNote,
            voiceDuration = if (isVoiceNote) "0:14" else null
        )

        _uiState.update { state ->
            val currentList = state.messagesByConversation[conversationId].orEmpty()
            val updatedMap = state.messagesByConversation.toMutableMap().apply {
                put(conversationId, currentList + newMessage)
            }
            val updatedConversations = state.conversations.map { conv ->
                if (conv.id == conversationId) {
                    conv.copy(lastMessage = msgText, timestamp = "Just now", unreadCount = 0)
                } else {
                    conv
                }
            }
            state.copy(
                messagesByConversation = updatedMap,
                conversations = updatedConversations
            )
        }
    }

    fun toggleMessageReaction(conversationId: String, messageId: String, emoji: String) {
        _uiState.update { state ->
            val messages = state.messagesByConversation[conversationId].orEmpty().map { msg ->
                if (msg.id == messageId) {
                    msg.copy(reaction = if (msg.reaction == emoji) null else emoji)
                } else {
                    msg
                }
            }
            state.copy(
                messagesByConversation = state.messagesByConversation + (conversationId to messages)
            )
        }
    }

    fun startOrOpenDirectChat(user: UserProfile): String {
        val existing = _uiState.value.conversations.find { !it.isGroup && it.primaryUserId == user.id }
        if (existing != null) {
            markConversationRead(existing.id)
            return existing.id
        }
        val newId = "conv_${user.id}"
        val newConv = ChatConversation(
            id = newId,
            title = user.fullName,
            subtitle = user.lastSeen,
            lastMessage = "Say hello to ${user.fullName.substringBefore(" ")}!",
            timestamp = "Now",
            unreadCount = 0,
            isGroup = false,
            isOnline = user.isOnline,
            participantIds = listOf(_uiState.value.currentUser.id, user.id),
            primaryUserId = user.id,
            avatarColorStart = user.avatarColorStart,
            avatarColorEnd = user.avatarColorEnd
        )
        val welcomeMsg = ChatMessage(
            id = "m_init_${System.currentTimeMillis()}",
            conversationId = newId,
            senderId = user.id,
            senderName = user.fullName,
            text = "Hi Mixon! Great connecting with you on LoyalChat.",
            timestamp = "Just now",
            isFromMe = false,
            dateSeparator = "Today"
        )
        _uiState.update { state ->
            state.copy(
                conversations = listOf(newConv) + state.conversations,
                messagesByConversation = state.messagesByConversation + (newId to listOf(welcomeMsg))
            )
        }
        return newId
    }

    fun createGroup(name: String, description: String, memberIds: List<String>): String {
        val groupId = "conv_group_${System.currentTimeMillis()}"
        val cleanName = name.trim().ifEmpty { "New LoyalChat Group" }
        val allMembers = (listOf(_uiState.value.currentUser.id) + memberIds).distinct()
        val newGroup = ChatConversation(
            id = groupId,
            title = cleanName,
            subtitle = "${allMembers.size} members • Online",
            lastMessage = "Group created by Mixon Mzunga",
            timestamp = "Just now",
            unreadCount = 0,
            isGroup = true,
            isFavorite = true,
            isOnline = true,
            participantIds = allMembers,
            groupDescription = description.trim().ifEmpty { "Shared community conversations and updates." },
            avatarColorStart = Color(0xFF087BF0),
            avatarColorEnd = Color(0xFF38BDF8)
        )
        val seedMsg = ChatMessage(
            id = "m_grp_${System.currentTimeMillis()}",
            conversationId = groupId,
            senderId = _uiState.value.currentUser.id,
            senderName = _uiState.value.currentUser.fullName,
            text = "Welcome everyone to $cleanName!",
            timestamp = "Just now",
            isFromMe = true,
            isRead = true,
            dateSeparator = "Today"
        )
        _uiState.update { state ->
            state.copy(
                conversations = listOf(newGroup) + state.conversations,
                messagesByConversation = state.messagesByConversation + (groupId to listOf(seedMsg))
            )
        }
        return groupId
    }

    // --- Calls (UI mockup only) ---
    fun selectCallFilter(filter: CallFilter) {
        _uiState.update { it.copy(selectedCallFilter = filter) }
    }

    fun updateCallSearch(query: String) {
        _uiState.update { it.copy(callSearchQuery = query) }
    }

    fun startCallMockup(contactId: String, contactName: String, callType: CallType, isIncoming: Boolean = false) {
        val record = CallRecord(
            id = "call_${System.currentTimeMillis()}",
            contactId = contactId,
            contactName = contactName,
            callType = callType,
            direction = if (isIncoming) CallDirection.INCOMING else CallDirection.OUTGOING,
            timestamp = "Just now",
            duration = if (isIncoming) null else "00:12"
        )
        _uiState.update { state ->
            state.copy(
                callHistory = if (isIncoming) state.callHistory else listOf(record) + state.callHistory,
                activeCall = ActiveCallUiState(
                    contactId = contactId,
                    contactName = contactName,
                    callType = callType,
                    isIncoming = isIncoming,
                    statusText = if (isIncoming) "Incoming ${if (callType == CallType.VIDEO) "video" else "voice"} call" else "Connected",
                    durationText = "00:12"
                )
            )
        }
    }

    fun acceptIncomingCall() {
        _uiState.update { state ->
            state.activeCall?.let { call ->
                state.copy(activeCall = call.copy(isIncoming = false, statusText = "Connected", durationText = "00:01"))
            } ?: state
        }
    }

    fun toggleCallMute() {
        _uiState.update { state ->
            state.copy(activeCall = state.activeCall?.copy(isMuted = !state.activeCall.isMuted))
        }
    }

    fun toggleCallSpeaker() {
        _uiState.update { state ->
            state.copy(activeCall = state.activeCall?.copy(isSpeakerOn = !state.activeCall.isSpeakerOn))
        }
    }

    fun toggleCallCamera() {
        _uiState.update { state ->
            state.copy(activeCall = state.activeCall?.copy(isCameraOn = !state.activeCall.isCameraOn))
        }
    }

    fun switchCallCamera() {
        _uiState.update { state ->
            state.copy(activeCall = state.activeCall?.copy(isFrontCamera = !state.activeCall.isFrontCamera))
        }
    }

    fun toggleCallKeypad() {
        _uiState.update { state ->
            state.copy(activeCall = state.activeCall?.copy(showKeypad = !state.activeCall.showKeypad))
        }
    }

    fun endCall() {
        _uiState.update { it.copy(activeCall = null) }
    }

    // --- News & Social Feed ---
    fun selectNewsCategory(tab: NewsCategoryTab) {
        _uiState.update { it.copy(selectedNewsCategory = tab) }
    }

    fun togglePostLike(postId: String) {
        _uiState.update { state ->
            state.copy(
                newsPosts = state.newsPosts.map { post ->
                    if (post.id == postId) {
                        val liked = !post.isLiked
                        post.copy(
                            isLiked = liked,
                            likesCount = if (liked) post.likesCount + 1 else (post.likesCount - 1).coerceAtLeast(0)
                        )
                    } else post
                }
            )
        }
    }

    fun togglePostSave(postId: String) {
        _uiState.update { state ->
            state.copy(
                newsPosts = state.newsPosts.map { post ->
                    if (post.id == postId) post.copy(isSaved = !post.isSaved) else post
                }
            )
        }
    }

    fun votePoll(postId: String, optionId: String) {
        _uiState.update { state ->
            state.copy(
                newsPosts = state.newsPosts.map { post ->
                    if (post.id == postId && post.selectedPollOptionId == null) {
                        post.copy(
                            selectedPollOptionId = optionId,
                            pollOptions = post.pollOptions.map { opt ->
                                if (opt.id == optionId) opt.copy(votes = opt.votes + 1) else opt
                            }
                        )
                    } else post
                }
            )
        }
    }

    fun sharePostPreview(postId: String) {
        _uiState.update { state ->
            state.copy(
                newsPosts = state.newsPosts.map { post ->
                    if (post.id == postId) post.copy(sharesCount = post.sharesCount + 1) else post
                },
                statusBannerMessage = "Post shared to your LoyalChat story preview"
            )
        }
    }

    fun createPost(
        content: String,
        @DrawableRes imageRes: Int? = null,
        isVideo: Boolean = false,
        locationTag: String? = null,
        feelingTag: String? = null,
        pollQuestionOptions: List<String> = emptyList()
    ) {
        val cleanContent = content.trim()
        if (cleanContent.isEmpty() && imageRes == null && pollQuestionOptions.isEmpty()) return

        val visualType = when {
            pollQuestionOptions.size >= 2 -> PostVisualType.POLL
            isVideo && imageRes != null -> PostVisualType.VIDEO_PREVIEW
            imageRes != null -> PostVisualType.DRAWABLE_IMAGE
            else -> PostVisualType.NONE
        }

        val newPost = NewsPost(
            id = "post_${System.currentTimeMillis()}",
            authorId = _uiState.value.currentUser.id,
            authorName = _uiState.value.currentUser.fullName,
            authorUsername = _uiState.value.currentUser.username,
            isVerified = _uiState.value.currentUser.isVerified,
            isFollowingAuthor = true,
            postedAt = "Just now",
            content = cleanContent.ifEmpty { "Sharing an update with my LoyalChat community!" },
            category = NewsCategoryTab.LATEST,
            visualType = visualType,
            imageRes = imageRes,
            videoDuration = if (isVideo) "00:32" else null,
            pollOptions = pollQuestionOptions.mapIndexed { idx, label ->
                PollOption("new_opt_$idx", label, 0)
            },
            likesCount = 1,
            commentsCount = 0,
            sharesCount = 0,
            locationTag = locationTag,
            feelingTag = feelingTag
        )

        _uiState.update { state ->
            state.copy(
                newsPosts = listOf(newPost) + state.newsPosts,
                currentUser = state.currentUser.copy(postsCount = state.currentUser.postsCount + 1),
                statusBannerMessage = "Your update is now visible in the feed!"
            )
        }
    }

    fun addComment(postId: String, text: String, replyToName: String? = null) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        val newComment = PostComment(
            id = "c_${System.currentTimeMillis()}",
            postId = postId,
            authorId = _uiState.value.currentUser.id,
            authorName = _uiState.value.currentUser.fullName,
            text = clean,
            timestamp = "Just now",
            likesCount = 0,
            replyToName = replyToName
        )

        _uiState.update { state ->
            state.copy(
                comments = state.comments + newComment,
                newsPosts = state.newsPosts.map { post ->
                    if (post.id == postId) post.copy(commentsCount = post.commentsCount + 1) else post
                }
            )
        }
    }

    fun toggleCommentLike(commentId: String) {
        _uiState.update { state ->
            state.copy(
                comments = state.comments.map { c ->
                    if (c.id == commentId) {
                        val liked = !c.isLiked
                        c.copy(isLiked = liked, likesCount = if (liked) c.likesCount + 1 else (c.likesCount - 1).coerceAtLeast(0))
                    } else c
                }
            )
        }
    }

    // --- Social & Discovery ---
    fun toggleFollowUser(userId: String) {
        _uiState.update { state ->
            val updatedUsers = state.users.map { user ->
                if (user.id == userId) user.copy(isFollowing = !user.isFollowing) else user
            }
            val nowFollowing = updatedUsers.find { it.id == userId }?.isFollowing ?: false
            val updatedPosts = state.newsPosts.map { post ->
                if (post.authorId == userId) post.copy(isFollowingAuthor = nowFollowing) else post
            }
            state.copy(users = updatedUsers, newsPosts = updatedPosts)
        }
    }

    fun updateDiscoverSearch(query: String) {
        _uiState.update { it.copy(searchDiscoverQuery = query) }
    }

    fun toggleBlockUser(userId: String) {
        _uiState.update { state ->
            val next = if (userId in state.blockedUserIds) state.blockedUserIds - userId else state.blockedUserIds + userId
            state.copy(blockedUserIds = next)
        }
    }

    // --- Profile Editing ---
    fun updateCurrentUserProfile(
        fullName: String,
        username: String,
        bio: String,
        location: String,
        @DrawableRes coverRes: Int,
        @DrawableRes avatarPhotoRes: Int?
    ) {
        _uiState.update { state ->
            val updated = state.currentUser.copy(
                fullName = fullName.trim().ifEmpty { state.currentUser.fullName },
                username = username.trim().let { if (it.startsWith("@")) it else "@$it" },
                bio = bio.trim(),
                location = location.trim().ifEmpty { "Malawi" },
                photoRes = avatarPhotoRes
            )
            state.copy(
                currentUser = updated,
                coverImageRes = coverRes,
                statusBannerMessage = "Profile changes saved"
            )
        }
    }

    // --- Notifications ---
    fun setNotificationsFilter(unreadOnly: Boolean) {
        _uiState.update { it.copy(showUnreadNotificationsOnly = unreadOnly) }
    }

    fun markNotificationRead(notificationId: String) {
        _uiState.update { state ->
            state.copy(
                notifications = state.notifications.map { n ->
                    if (n.id == notificationId) n.copy(isRead = true) else n
                }
            )
        }
    }

    fun markAllNotificationsRead() {
        _uiState.update { state ->
            state.copy(notifications = state.notifications.map { it.copy(isRead = true) })
        }
    }

    // --- Settings ---
    fun updatePrivacyPrefs(prefs: PrivacyPreferences) {
        _uiState.update { it.copy(privacyPrefs = prefs) }
    }

    fun updateNotificationPrefs(prefs: NotificationPreferences) {
        _uiState.update { it.copy(notificationPrefs = prefs) }
    }

    fun updateAppearancePrefs(prefs: AppearancePreferences) {
        _uiState.update { it.copy(appearancePrefs = prefs) }
    }
}
