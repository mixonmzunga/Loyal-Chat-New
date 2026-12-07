package com.example.state

import com.example.R
import com.example.backend.firebase.PhoneVerificationState
import com.example.backend.services.AdminAppSettings
import com.example.backend.services.AdminAuditLogRecord
import com.example.backend.services.AdminAuthMode
import com.example.backend.services.AdminGroupRecord
import com.example.backend.services.AdminOverviewStats
import com.example.backend.services.AdminReportRecord
import com.example.backend.services.AdminUserRecord
import com.example.backend.services.SearchResultsBundle
import com.example.backend.supabase.RealtimeConnectionState
import com.example.config.BackendConfig
import com.example.data.MockDataRepository
import com.example.model.AppNotification
import com.example.model.AppearancePreferences
import com.example.model.CallFilter
import com.example.model.CallRecord
import com.example.model.CallType
import com.example.model.ChatConversation
import com.example.model.ChatFilterTab
import com.example.model.ChatMessage
import com.example.model.CountryCode
import com.example.model.GroupMemberItem
import com.example.model.MediaItem
import com.example.model.NewsCategoryTab
import com.example.model.NewsPost
import com.example.model.NotificationPreferences
import com.example.model.PostComment
import com.example.model.PrivacyPreferences
import com.example.model.TrendingTopic
import com.example.model.UserProfile

enum class CallConnectionState {
    DIALING,
    RINGING,
    CONNECTING,
    CONNECTED,
    ENDED
}

data class ActiveCallUiState(
    val callId: String = "",
    val roomTopic: String = "",
    val contactId: String,
    val contactName: String,
    val participantIds: List<String> = emptyList(),
    val conversationId: String? = null,
    val contactAvatarUrl: String? = null,
    val callType: CallType,
    val isIncoming: Boolean = false,
    val connectionState: CallConnectionState = CallConnectionState.DIALING,
    val statusText: String = "Calling...",
    val durationText: String = "00:00",
    val connectedAtMillis: Long? = null,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraOn: Boolean = true,
    val isFrontCamera: Boolean = true,
    val remoteMuted: Boolean = false,
    val remoteCameraOn: Boolean = true,
    val showKeypad: Boolean = false
)

enum class AuthNavigationTarget {
    NONE,
    VERIFY_CODE,
    COMPLETE_PROFILE,
    MAIN
}

data class SuperAdminUiState(
    val authMode: AdminAuthMode = AdminAuthMode.SIGN_IN_REQUIRED,
    val isGateReady: Boolean = false,
    val hasAdminAccess: Boolean = false,
    val accessDeniedReason: String? = null,
    val activeAccountLabel: String = "",
    val isUnlocked: Boolean = false,
    val claimedUsernameHint: String = "",
    val isLoading: Boolean = false,
    val isActionBusy: Boolean = false,
    val failedAttempts: Int = 0,
    val lockoutRemainingSeconds: Int = 0,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val migrationRequired: Boolean = false,
    val isCloudConnected: Boolean = false,
    val overview: AdminOverviewStats = AdminOverviewStats(),
    val users: List<AdminUserRecord> = emptyList(),
    val groups: List<AdminGroupRecord> = emptyList(),
    val reports: List<AdminReportRecord> = emptyList(),
    val appSettings: AdminAppSettings = AdminAppSettings(),
    val auditLogs: List<AdminAuditLogRecord> = emptyList()
)

data class LoyalChatUiState(
    val isBackendConfigured: Boolean = BackendConfig.isSupabaseConfigured,
    val isAuthChecking: Boolean = true,
    val isAuthenticated: Boolean = false,
    val needsProfileCompletion: Boolean = false,
    val authNavTarget: AuthNavigationTarget = AuthNavigationTarget.NONE,
    val currentUser: UserProfile = UserProfile(
        id = "",
        fullName = "",
        username = "",
        phone = "",
        location = "Malawi",
        bio = ""
    ),
    val coverImageRes: Int = R.drawable.img_news_landscape,
    val users: List<UserProfile> = emptyList(),
    val selectedCountry: CountryCode = MockDataRepository.countries.first(),
    val authFullName: String = "",
    val authEmail: String = "",
    val authPassword: String = "",
    val authPhoneNumber: String = "",
    val isAuthBusy: Boolean = false,
    val authErrorMessage: String? = null,
    val authInfoMessage: String? = null,
    val verificationState: PhoneVerificationState = PhoneVerificationState(),
    val isProfileSaving: Boolean = false,
    val isUsernameAvailable: Boolean? = null,
    val conversations: List<ChatConversation> = emptyList(),
    val messagesByConversation: Map<String, List<ChatMessage>> = emptyMap(),
    val typingUsersByConversation: Map<String, List<String>> = emptyMap(),
    val hasMoreMessagesByConv: Map<String, Boolean> = emptyMap(),
    val loadingMessagesForConv: String? = null,
    val isSendingMessage: Boolean = false,
    val downloadingAttachmentId: String? = null,
    val uploadingProgressByMsgId: Map<String, Float> = emptyMap(),
    val chatSearchQuery: String = "",
    val selectedChatFilter: ChatFilterTab = ChatFilterTab.ALL,
    val selectedDesktopConversationId: String = "",
    val groupMembersByGroupId: Map<String, List<GroupMemberItem>> = emptyMap(),
    val callHistory: List<CallRecord> = emptyList(),
    val selectedCallFilter: CallFilter = CallFilter.ALL,
    val callSearchQuery: String = "",
    val activeCall: ActiveCallUiState? = null,
    val newsPosts: List<NewsPost> = emptyList(),
    val selectedNewsCategory: NewsCategoryTab = NewsCategoryTab.FOR_YOU,
    val hasMoreFeedPosts: Boolean = false,
    val isLoadingMoreFeed: Boolean = false,
    val commentsByPostId: Map<String, List<PostComment>> = emptyMap(),
    val comments: List<PostComment> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val showUnreadNotificationsOnly: Boolean = false,
    val trendingTopics: List<TrendingTopic> = emptyList(),
    val sharedMedia: List<MediaItem> = emptyList(),
    val searchDiscoverQuery: String = "",
    val searchResults: SearchResultsBundle = SearchResultsBundle(),
    val isSearching: Boolean = false,
    val privacyPrefs: PrivacyPreferences = PrivacyPreferences(),
    val notificationPrefs: NotificationPreferences = NotificationPreferences(),
    val appearancePrefs: AppearancePreferences = AppearancePreferences(),
    val blockedUserIds: Set<String> = emptySet(),
    val blockedUsers: List<UserProfile> = emptyList(),
    val isLoadingInitial: Boolean = false,
    val isRefreshing: Boolean = false,
    val isRefreshingFeed: Boolean = false,
    val isPublishingPost: Boolean = false,
    val isUploadingMedia: Boolean = false,
    val uploadProgress: Float? = null,
    val screenError: String? = null,
    val statusBannerMessage: String? = null,
    val realtimeConnectionState: RealtimeConnectionState = RealtimeConnectionState.DISCONNECTED,
    val isDeletingAccount: Boolean = false,
    val superAdmin: SuperAdminUiState = SuperAdminUiState()
) {
    val totalUnreadChatsCount: Int
        get() = conversations.sumOf { it.unreadCount }

    val unreadNotificationsCount: Int
        get() = notifications.count { !it.isRead }
}
