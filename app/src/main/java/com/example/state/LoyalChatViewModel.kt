package com.example.state

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.camera.core.ImageProxy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.backend.BackendException
import com.example.backend.firebase.AuthUserSession
import com.example.backend.firebase.OtpStatus
import com.example.backend.services.AdminAppSettings
import com.example.backend.services.AdminAuthMode
import com.example.backend.services.AdminDashboardSnapshot
import com.example.backend.services.AdminGroupRecord
import com.example.backend.services.AdminOverviewStats
import com.example.backend.services.AdminUserRecord
import com.example.backend.services.LocalAdminState
import com.example.backend.services.LoyalChatBackend
import com.example.backend.services.SearchResultsBundle
import com.example.backend.services.SuperAdminService
import com.example.backend.services.SupabaseRowMapper
import com.example.backend.services.UploadService
import com.example.backend.supabase.RealtimeBroadcastSession
import com.example.backend.validation.InputValidators
import com.example.backend.validation.StorageBucket
import com.example.backend.validation.ValidationResult
import com.example.calls.CallAudioController
import com.example.calls.CallLiveMediaEngine
import com.example.config.BackendConfig
import com.example.model.AppNotification
import com.example.model.AppearancePreferences
import com.example.model.CallDirection
import com.example.model.CallFilter
import com.example.model.CallRecord
import com.example.model.CallType
import com.example.model.ChatAttachmentMeta
import com.example.model.ChatFilterTab
import com.example.model.ChatMessage
import com.example.model.CountryCode
import com.example.model.MediaItem
import com.example.model.NewsCategoryTab
import com.example.model.NotificationPreferences
import com.example.model.NotificationType
import com.example.model.PostVisualType
import com.example.model.PrivacyPreferences
import com.example.model.UserProfile
import com.example.ui.components.LoyalSticker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.example.notifications.IncomingCallPayload
import com.example.notifications.LoyalChatFirebaseMessagingService
import com.example.notifications.LoyalChatNotificationManager
import com.example.notifications.NotificationPrefsCache
import java.io.File
import java.util.Locale
import java.util.UUID

class LoyalChatViewModel(application: Application) : AndroidViewModel(application) {

    private val backend = LoyalChatBackend(application.applicationContext)
    private val _uiState = MutableStateFlow(LoyalChatUiState())
    val uiState: StateFlow<LoyalChatUiState> = _uiState.asStateFlow()

    private val _remoteCallVideoFrame = MutableStateFlow<ImageBitmap?>(null)
    val remoteCallVideoFrame: StateFlow<ImageBitmap?> = _remoteCallVideoFrame.asStateFlow()

    private val callAudioController = CallAudioController(application.applicationContext)
    private val callMediaEngine = CallLiveMediaEngine(application.applicationContext)

    private var countdownJob: Job? = null
    private var globalRealtimeJobs: List<Job> = emptyList()
    private var activeChatRealtimeJob: Job? = null
    private var activeChatIdSubscribed: String? = null
    private var searchDebounceJob: Job? = null
    private var feedRefreshJob: Job? = null
    private var hydratedUid: String? = null
    private var callInboxSession: RealtimeBroadcastSession? = null
    private var activeCallRoomSession: RealtimeBroadcastSession? = null
    private var activeCallEventsJob: Job? = null
    private var activeCallTimerJob: Job? = null
    private var ringTimeoutJob: Job? = null
    private val loggedMissedCallIds = mutableSetOf<String>()
    private var adminLockoutJob: Job? = null
    private var presenceSession: RealtimeBroadcastSession? = null
    private var presenceHeartbeatJob: Job? = null
    private var activeTypingSession: RealtimeBroadcastSession? = null
    private var activeTypingJob: Job? = null
    private var typingStopJob: Job? = null
    private var lastTypingSentMs: Long = 0L
    private var lastTypingConvId: String? = null
    private val typingExpiryJobs = mutableMapOf<String, Job>()

    init {
        LoyalChatNotificationManager.ensureChannels(application.applicationContext)
        LoyalChatFirebaseMessagingService.onTokenRefreshedCallback = { newToken ->
            val uid = _uiState.value.currentUser.id
            if (uid.isNotBlank()) {
                viewModelScope.launch { backend.pushService.registerDeviceToken(uid, newToken) }
            }
        }
        viewModelScope.launch {
            backend.localAppearanceStore.preferencesFlow.collectLatest { prefs ->
                _uiState.update { it.copy(appearancePrefs = prefs) }
            }
        }
        viewModelScope.launch {
            backend.realtimeClient.connectionState.collectLatest { connState ->
                _uiState.update { it.copy(realtimeConnectionState = connState) }
            }
        }
        viewModelScope.launch {
            backend.authService.verificationState.collectLatest { verif ->
                _uiState.update { it.copy(verificationState = verif) }
            }
        }
        viewModelScope.launch {
            backend.authService.currentSession.collectLatest { session ->
                onAuthSessionChanged(session)
            }
        }
        viewModelScope.launch {
            val savedLocal = runCatching { backend.localAdminStateStore.load() }.getOrNull()
            if (savedLocal != null) {
                _uiState.update { state ->
                    state.copy(
                        superAdmin = state.superAdmin.copy(
                            appSettings = savedLocal.appSettings,
                            auditLogs = savedLocal.auditLogs
                        )
                    )
                }
            }
        }
        backend.authService.restoreSession()
    }

    private suspend fun onAuthSessionChanged(session: AuthUserSession?) {
        if (session == null) {
            stopAllRealtime()
            adminLockoutJob?.cancel()
            adminLockoutJob = null
            hydratedUid = null
            _uiState.update { prev ->
                LoyalChatUiState(
                    isBackendConfigured = BackendConfig.isSupabaseConfigured,
                    isAuthChecking = false,
                    isAuthenticated = false,
                    selectedCountry = prev.selectedCountry,
                    appearancePrefs = prev.appearancePrefs,
                    verificationState = prev.verificationState
                )
            }
            return
        }

        _uiState.update { it.copy(isAuthChecking = false, isAuthenticated = true) }

        if (!BackendConfig.isSupabaseConfigured) {
            val notConfiguredMsg = BackendException.NotConfiguredException().message
            _uiState.update {
                it.copy(
                    isLoadingInitial = false,
                    needsProfileCompletion = false,
                    screenError = notConfiguredMsg,
                    statusBannerMessage = notConfiguredMsg,
                    verificationState = it.verificationState.copy(
                        status = if (it.verificationState.status == OtpStatus.VERIFYING || it.verificationState.status == OtpStatus.VERIFIED) {
                            OtpStatus.ERROR
                        } else {
                            it.verificationState.status
                        },
                        errorMessage = notConfiguredMsg
                    )
                )
            }
            return
        }

        if (hydratedUid == session.firebaseUid && _uiState.value.currentUser.id.isNotBlank()) {
            return
        }

        loadAuthenticatedWorkspace(session)
    }

    private suspend fun loadAuthenticatedWorkspace(session: AuthUserSession) {
        _uiState.update { it.copy(isLoadingInitial = true, screenError = null) }
        try {
            val existing = backend.profileService.getMyProfile(session.firebaseUid)
            val fullNameCandidate = _uiState.value.verificationState.fullNameForSignUp
                .ifBlank { _uiState.value.authFullName }
                .ifBlank { session.displayName }
                .trim()

            val myProfile = existing ?: if (fullNameCandidate.length >= 2) {
                backend.profileService.ensureMyProfile(
                    phoneNumber = session.contactIdentifier,
                    fullName = fullNameCandidate
                )
            } else {
                null
            }

            if (myProfile == null || myProfile.fullName.isBlank() || myProfile.username.isBlank()) {
                _uiState.update {
                    it.copy(
                        isLoadingInitial = false,
                        needsProfileCompletion = true,
                        authNavTarget = AuthNavigationTarget.COMPLETE_PROFILE
                    )
                }
                return
            }

            hydratedUid = session.firebaseUid
            _uiState.update {
                it.copy(
                    currentUser = myProfile,
                    needsProfileCompletion = false,
                    authNavTarget = AuthNavigationTarget.MAIN
                )
            }
            viewModelScope.launch { refreshAllData(myProfile.id) }
            startGlobalRealtime(myProfile.id)
            viewModelScope.launch { runCatching { backend.profileService.setOnlineStatus(myProfile.id, true) } }
            viewModelScope.launch { backend.pushService.registerDeviceToken(myProfile.id) }
        } catch (t: Throwable) {
            val msg = userFacingMessage(t)
            _uiState.update {
                it.copy(
                    isLoadingInitial = false,
                    isAuthBusy = false,
                    authErrorMessage = msg,
                    screenError = msg,
                    statusBannerMessage = msg,
                    verificationState = it.verificationState.copy(
                        status = if (it.verificationState.status == OtpStatus.VERIFYING || it.verificationState.status == OtpStatus.VERIFIED) {
                            OtpStatus.CODE_SENT
                        } else {
                            it.verificationState.status
                        },
                        errorMessage = msg
                    )
                )
            }
        }
    }

    fun retryInitialSync() {
        val session = backend.authService.currentSession.value ?: return
        hydratedUid = null
        viewModelScope.launch { loadAuthenticatedWorkspace(session) }
    }

    fun refreshWorkspace() {
        val profileId = _uiState.value.currentUser.id
        if (profileId.isBlank()) {
            retryInitialSync()
            return
        }
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, screenError = null) }
            try {
                refreshAllData(profileId, showInitialLoader = false)
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private suspend fun refreshAllData(
        profileId: String,
        showInitialLoader: Boolean = true
    ) = coroutineScope {
        if (showInitialLoader) {
            _uiState.update { it.copy(isLoadingInitial = true, screenError = null) }
        }
        val profilesDef = async { runCatching { backend.profileService.fetchPublicProfiles(profileId) } }
        val convsDef = async { runCatching { backend.chatService.fetchMyConversations(profileId) } }
        val postsDef = async {
            runCatching {
                backend.postService.fetchFeedPosts(
                    currentProfileId = profileId,
                    category = _uiState.value.selectedNewsCategory,
                    limit = 20,
                    offset = 0
                )
            }
        }
        val notifsDef = async { runCatching { backend.discoveryService.fetchNotifications(profileId) } }
        val settingsDef = async { runCatching { backend.settingsService.fetchUserSettings(profileId) } }
        val callsDef = async { runCatching { backend.discoveryService.fetchCallHistory(profileId) } }
        val mediaDef = async { runCatching { backend.discoveryService.fetchUserMediaGallery(profileId) } }

        val profilesRes = profilesDef.await()
        val convsRes = convsDef.await()
        val postsRes = postsDef.await()
        val notifsRes = notifsDef.await()
        val settingsRes = settingsDef.await()
        val callsRes = callsDef.await()
        val mediaRes = mediaDef.await()

        val firstError = listOfNotNull(
            profilesRes.exceptionOrNull(),
            convsRes.exceptionOrNull(),
            postsRes.exceptionOrNull()
        ).firstOrNull()

        val posts = postsRes.getOrDefault(_uiState.value.newsPosts)
        val convs = convsRes.getOrDefault(_uiState.value.conversations)
        val settings = settingsRes.getOrNull()

        settings?.appearance?.let { remoteAppearance ->
            viewModelScope.launch { backend.localAppearanceStore.save(remoteAppearance) }
        }
        settings?.notifications?.let { remoteNotifPrefs ->
            NotificationPrefsCache.savePrefs(getApplication(), remoteNotifPrefs)
        }

        _uiState.update { state ->
            state.copy(
                isLoadingInitial = false,
                isRefreshing = false,
                users = profilesRes.getOrDefault(state.users),
                conversations = convs,
                selectedDesktopConversationId = state.selectedDesktopConversationId
                    .takeIf { id -> convs.any { it.id == id } }
                    ?: convs.firstOrNull()?.id.orEmpty(),
                newsPosts = posts,
                hasMoreFeedPosts = posts.size >= 20,
                trendingTopics = backend.discoveryService.buildTrendingTopics(posts),
                notifications = notifsRes.getOrDefault(state.notifications),
                callHistory = callsRes.getOrDefault(state.callHistory),
                sharedMedia = mediaRes.getOrDefault(state.sharedMedia),
                privacyPrefs = settings?.privacy ?: state.privacyPrefs,
                notificationPrefs = settings?.notifications ?: state.notificationPrefs,
                appearancePrefs = settings?.appearance ?: state.appearancePrefs,
                blockedUserIds = settings?.blockedUserIds ?: state.blockedUserIds,
                blockedUsers = settings?.blockedUsers ?: state.blockedUsers,
                screenError = firstError?.let(::userFacingMessage)
            )
        }

        // Hydrate desktop active conversation messages if needed
        _uiState.value.selectedDesktopConversationId.takeIf { it.isNotBlank() }?.let { cid ->
            loadConversationMessages(cid, reset = true)
        }

        // Pre-check Super Admin access so Settings accurately fades/locks restricted accounts
        initSuperAdminGate()
    }

    // --- Auth & Verification ---
    fun clearBanner() = _uiState.update { it.copy(statusBannerMessage = null) }
    fun clearScreenError() = _uiState.update { it.copy(screenError = null) }
    fun showBanner(message: String) = _uiState.update { it.copy(statusBannerMessage = message) }
    fun consumeAuthNavigation() = _uiState.update { it.copy(authNavTarget = AuthNavigationTarget.NONE) }
    fun selectCountry(country: CountryCode) = _uiState.update { it.copy(selectedCountry = country) }
    fun updateAuthFullName(name: String) = _uiState.update {
        it.copy(authFullName = name, authErrorMessage = null)
    }
    fun updateAuthEmail(email: String) = _uiState.update {
        it.copy(authEmail = email, authErrorMessage = null, authInfoMessage = null)
    }
    fun updateAuthPassword(password: String) = _uiState.update {
        it.copy(authPassword = password, authErrorMessage = null)
    }
    fun updateAuthPhone(phone: String) = _uiState.update { it.copy(authPhoneNumber = phone) }
    fun clearAuthMessages() = _uiState.update {
        it.copy(authErrorMessage = null, authInfoMessage = null)
    }

    fun signInWithEmail() {
        val state = _uiState.value
        if (state.isAuthBusy) return
        val emailCheck = InputValidators.validateEmail(state.authEmail)
        if (emailCheck is ValidationResult.Invalid) {
            _uiState.update { it.copy(authErrorMessage = emailCheck.message) }
            return
        }
        val passCheck = InputValidators.validatePassword(state.authPassword, isSignUp = false)
        if (passCheck is ValidationResult.Invalid) {
            _uiState.update { it.copy(authErrorMessage = passCheck.message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, authErrorMessage = null, authInfoMessage = null) }
            val result = backend.authService.signInWithEmail(
                email = (emailCheck as ValidationResult.Valid).value,
                password = (passCheck as ValidationResult.Valid).value
            )
            result.onSuccess {
                _uiState.update { it.copy(isAuthBusy = false, authPassword = "") }
            }.onFailure { err ->
                val msg = userFacingMessage(err)
                _uiState.update { it.copy(isAuthBusy = false, authErrorMessage = msg) }
            }
        }
    }

    fun signUpWithEmail() {
        val state = _uiState.value
        if (state.isAuthBusy) return
        if (!state.superAdmin.appSettings.allowRegistrations) {
            _uiState.update {
                it.copy(authErrorMessage = "New registrations are currently paused by the administrator.")
            }
            return
        }
        val nameCheck = InputValidators.validateFullName(state.authFullName)
        if (nameCheck is ValidationResult.Invalid) {
            _uiState.update { it.copy(authErrorMessage = nameCheck.message) }
            return
        }
        val emailCheck = InputValidators.validateEmail(state.authEmail)
        if (emailCheck is ValidationResult.Invalid) {
            _uiState.update { it.copy(authErrorMessage = emailCheck.message) }
            return
        }
        val passCheck = InputValidators.validatePassword(state.authPassword, isSignUp = true)
        if (passCheck is ValidationResult.Invalid) {
            _uiState.update { it.copy(authErrorMessage = passCheck.message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, authErrorMessage = null, authInfoMessage = null) }
            val result = backend.authService.signUpWithEmail(
                fullName = (nameCheck as ValidationResult.Valid).value,
                email = (emailCheck as ValidationResult.Valid).value,
                password = (passCheck as ValidationResult.Valid).value
            )
            result.onSuccess {
                _uiState.update { it.copy(isAuthBusy = false, authPassword = "") }
            }.onFailure { err ->
                val msg = userFacingMessage(err)
                _uiState.update { it.copy(isAuthBusy = false, authErrorMessage = msg) }
            }
        }
    }

    fun sendPasswordResetEmail(rawEmail: String = _uiState.value.authEmail) {
        if (_uiState.value.isAuthBusy) return
        val emailCheck = InputValidators.validateEmail(rawEmail)
        if (emailCheck is ValidationResult.Invalid) {
            _uiState.update { it.copy(authErrorMessage = emailCheck.message) }
            return
        }
        val cleanEmail = (emailCheck as ValidationResult.Valid).value
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, authErrorMessage = null, authInfoMessage = null) }
            val result = backend.authService.sendPasswordReset(cleanEmail)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isAuthBusy = false,
                        authInfoMessage = "If an account exists for $cleanEmail, a password reset link has been sent."
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isAuthBusy = false, authErrorMessage = userFacingMessage(err)) }
            }
        }
    }

    fun signInWithGoogle(activity: Activity) {
        if (_uiState.value.isAuthBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, authErrorMessage = null, authInfoMessage = null) }
            val result = backend.authService.signInWithGoogle(activity)
            result.onSuccess {
                _uiState.update { it.copy(isAuthBusy = false, authPassword = "") }
            }.onFailure { err ->
                val msg = userFacingMessage(err)
                _uiState.update { it.copy(isAuthBusy = false, authErrorMessage = msg) }
            }
        }
    }

    fun previewE164Phone(): String {
        val state = _uiState.value
        return when (val r = InputValidators.normalizeToE164(state.selectedCountry.dialCode, state.authPhoneNumber)) {
            is ValidationResult.Valid -> r.value
            is ValidationResult.Invalid -> "${state.selectedCountry.dialCode} ${state.authPhoneNumber}"
        }
    }

    fun startPhoneAuth(activity: Activity, isSignUp: Boolean, isResend: Boolean = false) {
        val state = _uiState.value
        val fullName = if (isSignUp) {
            when (val nameCheck = InputValidators.validateFullName(state.authFullName)) {
                is ValidationResult.Valid -> nameCheck.value
                is ValidationResult.Invalid -> {
                    _uiState.update {
                        it.copy(verificationState = it.verificationState.copy(errorMessage = nameCheck.message))
                    }
                    return
                }
            }
        } else {
            ""
        }

        val phoneE164 = when (
            val phoneCheck = InputValidators.normalizeToE164(state.selectedCountry.dialCode, state.authPhoneNumber)
        ) {
            is ValidationResult.Valid -> phoneCheck.value
            is ValidationResult.Invalid -> {
                _uiState.update {
                    it.copy(verificationState = it.verificationState.copy(errorMessage = phoneCheck.message))
                }
                return
            }
        }

        viewModelScope.launch {
            val result = backend.authService.sendOtp(
                activity = activity,
                phoneE164 = phoneE164,
                fullName = fullName,
                isSignUp = isSignUp,
                isResend = isResend
            )
            result.onSuccess {
                startResendTicker()
                val curVerif = backend.authService.verificationState.value
                if (!isResend && curVerif.status == OtpStatus.CODE_SENT) {
                    _uiState.update { it.copy(authNavTarget = AuthNavigationTarget.VERIFY_CODE) }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) }
            }
        }
    }

    fun verifyOtpCode(code: String) {
        viewModelScope.launch {
            val verif = _uiState.value.verificationState
            val existingSession = backend.authService.currentSession.value
            if (existingSession != null &&
                _uiState.value.currentUser.id.isBlank() &&
                verif.status == OtpStatus.VERIFIED &&
                existingSession.phoneNumber == verif.phoneE164
            ) {
                loadAuthenticatedWorkspace(existingSession)
                return@launch
            }
            val res = backend.authService.verifyOtp(code)
            res.onFailure { err ->
                _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) }
            }
        }
    }

    fun clearVerificationError() = backend.authService.clearVerificationError()

    fun completeProfileSetup(fullName: String, username: String, bio: String, location: String) {
        val session = backend.authService.currentSession.value ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProfileSaving = true, screenError = null) }
            try {
                val nameRes = InputValidators.validateFullName(fullName)
                if (nameRes is ValidationResult.Invalid) throw BackendException.ValidationException(nameRes.message)
                val userRes = InputValidators.normalizeAndValidateUsername(username)
                if (userRes is ValidationResult.Invalid) throw BackendException.ValidationException(userRes.message)

                val ensured = backend.profileService.ensureMyProfile(
                    phoneNumber = session.contactIdentifier,
                    fullName = (nameRes as ValidationResult.Valid).value,
                    username = (userRes as ValidationResult.Valid).value,
                    location = location.trim().ifBlank { "Malawi" }
                )
                val updated = if (bio.isNotBlank()) {
                    backend.profileService.updateMyProfile(
                        profileId = ensured.id,
                        fullName = ensured.fullName,
                        usernameRaw = ensured.username,
                        bio = bio,
                        location = ensured.location
                    )
                } else ensured

                hydratedUid = session.firebaseUid
                _uiState.update {
                    it.copy(
                        isProfileSaving = false,
                        currentUser = updated,
                        needsProfileCompletion = false,
                        authNavTarget = AuthNavigationTarget.MAIN
                    )
                }
                refreshAllData(updated.id)
                startGlobalRealtime(updated.id)
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(isProfileSaving = false, statusBannerMessage = userFacingMessage(t))
                }
            }
        }
    }

    private fun startResendTicker() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (backend.authService.verificationState.value.resendCountdownSeconds > 0) {
                delay(1000L)
                backend.authService.tickCountdown()
            }
        }
    }

    // --- Chats & Messaging ---
    fun updateChatSearch(query: String) = _uiState.update { it.copy(chatSearchQuery = query) }
    fun selectChatFilter(tab: ChatFilterTab) = _uiState.update { it.copy(selectedChatFilter = tab) }

    fun selectDesktopConversation(conversationId: String) {
        _uiState.update { it.copy(selectedDesktopConversationId = conversationId) }
        openConversationSession(conversationId)
    }

    fun openConversationSession(conversationId: String) {
        markConversationRead(conversationId)
        loadConversationMessages(conversationId, reset = true)
        subscribeActiveConversation(conversationId)
        val groupId = _uiState.value.conversations.find { it.id == conversationId }?.groupId
        if (!groupId.isNullOrBlank()) {
            loadGroupMembers(groupId)
        }
    }

    fun loadConversationMessages(conversationId: String, reset: Boolean = false) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val existing = if (reset) emptyList() else _uiState.value.messagesByConversation[conversationId].orEmpty()
        viewModelScope.launch {
            _uiState.update { it.copy(loadingMessagesForConv = conversationId) }
            try {
                val knownUsers = _uiState.value.users.associateBy { it.id } +
                    (_uiState.value.currentUser.id to _uiState.value.currentUser)
                val fetched = backend.chatService.fetchMessages(
                    conversationId = conversationId,
                    currentProfileId = myId,
                    knownUsers = knownUsers,
                    limit = 50,
                    offset = existing.size
                )
                _uiState.update { state ->
                    val combined = if (reset) {
                        fetched
                    } else {
                        val existingIds = state.messagesByConversation[conversationId].orEmpty().map { it.id }.toSet()
                        fetched.filter { it.id !in existingIds } + state.messagesByConversation[conversationId].orEmpty()
                    }
                    state.copy(
                        loadingMessagesForConv = null,
                        messagesByConversation = state.messagesByConversation + (conversationId to combined),
                        hasMoreMessagesByConv = state.hasMoreMessagesByConv + (conversationId to (fetched.size >= 50))
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(loadingMessagesForConv = null, statusBannerMessage = userFacingMessage(t))
                }
            }
        }
    }

    fun markConversationRead(conversationId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val incomingIds = _uiState.value.messagesByConversation[conversationId]
            .orEmpty()
            .filter { !it.isFromMe && !it.id.startsWith("local_") }
            .map { it.id }

        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { conv ->
                    if (conv.id == conversationId) conv.copy(unreadCount = 0) else conv
                }
            )
        }
        viewModelScope.launch {
            runCatching {
                backend.chatService.markConversationRead(conversationId, myId, incomingIds)
            }
        }
    }

    fun toggleFavoriteConversation(conversationId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val current = _uiState.value.conversations.find { it.id == conversationId } ?: return
        val nextVal = !current.isFavorite
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { c ->
                    if (c.id == conversationId) c.copy(isFavorite = nextVal) else c
                }
            )
        }
        viewModelScope.launch {
            runCatching {
                backend.chatService.updateConversationPreference(conversationId, myId, isFavorite = nextVal)
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        conversations = state.conversations.map { c ->
                            if (c.id == conversationId) c.copy(isFavorite = !nextVal) else c
                        },
                        statusBannerMessage = userFacingMessage(err)
                    )
                }
            }
        }
    }

    fun toggleMuteConversation(conversationId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val current = _uiState.value.conversations.find { it.id == conversationId } ?: return
        val nextVal = !current.isMuted
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { c ->
                    if (c.id == conversationId) c.copy(isMuted = nextVal) else c
                }
            )
        }
        viewModelScope.launch {
            runCatching {
                backend.chatService.updateConversationPreference(conversationId, myId, isMuted = nextVal)
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        conversations = state.conversations.map { c ->
                            if (c.id == conversationId) c.copy(isMuted = !nextVal) else c
                        },
                        statusBannerMessage = userFacingMessage(err)
                    )
                }
            }
        }
    }

    fun sendMessage(
        conversationId: String,
        text: String,
        @DrawableRes attachmentImageRes: Int? = null,
        isVoiceNote: Boolean = false,
        attachmentUri: Uri? = null,
        replyToMessage: ChatMessage? = null,
        voiceNoteFile: File? = null,
        voiceDurationLabel: String? = null,
        sticker: LoyalSticker? = null,
        localMediaFile: File? = null,
        localMediaMime: String? = null,
        hintMimeType: String? = null
    ) {
        val me = _uiState.value.currentUser
        if (me.id.isBlank()) {
            _uiState.update { it.copy(statusBannerMessage = "Your profile is still loading. Please try again.") }
            return
        }
        val trimmed = text.trim()
        val hasVoiceFile = voiceNoteFile != null && voiceNoteFile.exists() && voiceNoteFile.length() > 0L
        val hasLocalMediaFile = localMediaFile != null && localMediaFile.exists() && localMediaFile.length() > 0L
        if (isVoiceNote && !hasVoiceFile) {
            _uiState.update { it.copy(statusBannerMessage = "Voice recording file was empty. Please record again.") }
            return
        }
        if (trimmed.isEmpty() && attachmentUri == null && !hasVoiceFile && !hasLocalMediaFile && sticker == null) return

        val durLabel = voiceDurationLabel?.takeIf { it.isNotBlank() } ?: "0:05"
        val resolvedHintMime = when {
            hasLocalMediaFile -> localMediaMime ?: "image/jpeg"
            attachmentUri != null -> hintMimeType
                ?: runCatching { getApplication<Application>().contentResolver.getType(attachmentUri) }.getOrNull()
                ?: "application/octet-stream"
            else -> null
        }

        val initialMeta = when {
            sticker != null -> ChatAttachmentMeta.encode(
                mimeType = "sticker/loyalchat",
                stickerId = itOrEmpty(sticker.id),
                stickerPack = sticker.pack.name,
                stickerLabel = sticker.bannerText
            )
            hasVoiceFile -> ChatAttachmentMeta.encode(
                mimeType = "audio/mp4",
                fileName = voiceNoteFile?.name,
                sizeBytes = voiceNoteFile?.length(),
                durationLabel = durLabel
            )
            hasLocalMediaFile -> ChatAttachmentMeta.encode(
                mimeType = resolvedHintMime ?: "image/jpeg",
                fileName = localMediaFile?.name,
                sizeBytes = localMediaFile?.length()
            )
            attachmentUri != null -> ChatAttachmentMeta.encode(
                mimeType = resolvedHintMime ?: "application/octet-stream"
            )
            else -> null
        }

        val isPendingImage = resolvedHintMime?.startsWith("image/") == true
        val isPendingVideo = resolvedHintMime?.startsWith("video/") == true

        val msgText = when {
            sticker != null -> "${sticker.emoji} ${sticker.bannerText}"
            hasVoiceFile -> "Voice message ($durLabel)"
            trimmed.isEmpty() && isPendingImage -> "Photo"
            trimmed.isEmpty() && isPendingVideo -> "Video"
            trimmed.isEmpty() && (attachmentUri != null || hasLocalMediaFile) -> "Shared an attachment"
            else -> trimmed
        }
        if (me.id.isNotBlank()) {
            notifyTyping(conversationId, false)
        }
        val msgType = when {
            sticker != null -> "image"
            hasVoiceFile -> "voice_note"
            isPendingImage -> "image"
            isPendingVideo -> "video"
            attachmentUri != null || hasLocalMediaFile -> "file"
            else -> "text"
        }

        val optimisticUrl = when {
            hasVoiceFile -> voiceNoteFile?.toURI()?.toString()
            hasLocalMediaFile -> localMediaFile?.toURI()?.toString()
            attachmentUri != null -> attachmentUri.toString()
            else -> null
        }

        val tempId = "local_${UUID.randomUUID()}"
        val pendingMsg = ChatMessage(
            id = tempId,
            conversationId = conversationId,
            senderId = me.id,
            senderName = me.fullName,
            text = msgText,
            timestamp = "Just now",
            isFromMe = true,
            isRead = false,
            attachmentImageRes = attachmentImageRes,
            attachmentUrl = optimisticUrl,
            attachmentType = initialMeta,
            attachmentName = when {
                hasVoiceFile -> voiceNoteFile?.name
                hasLocalMediaFile -> localMediaFile?.name
                else -> null
            },
            attachmentSizeBytes = when {
                hasVoiceFile -> voiceNoteFile?.length()
                hasLocalMediaFile -> localMediaFile?.length()
                else -> null
            },
            stickerId = sticker?.id,
            replyToMessageId = replyToMessage?.id,
            replyToText = replyToMessage?.text,
            isVoiceNote = hasVoiceFile,
            voiceDuration = if (hasVoiceFile) durLabel else null,
            isPending = true
        )

        val needsUpload = attachmentUri != null || hasVoiceFile || hasLocalMediaFile
        _uiState.update { state ->
            val currentList = state.messagesByConversation[conversationId].orEmpty()
            val nextProgressMap = if (needsUpload) {
                state.uploadingProgressByMsgId + (tempId to 0.04f)
            } else {
                state.uploadingProgressByMsgId
            }
            state.copy(
                isSendingMessage = true,
                isUploadingMedia = nextProgressMap.isNotEmpty(),
                uploadProgress = if (needsUpload) 0.04f else state.uploadProgress,
                uploadingProgressByMsgId = nextProgressMap,
                messagesByConversation = state.messagesByConversation + (conversationId to (currentList + pendingMsg)),
                conversations = state.conversations.map { c ->
                    if (c.id == conversationId) c.copy(lastMessage = msgText, timestamp = "Just now", unreadCount = 0) else c
                }
            )
        }

        viewModelScope.launch {
            try {
                var uploadedPath: String? = null
                var encodedAttachType: String? = initialMeta
                var finalMsgType = msgType
                var finalContent = msgText

                val onChunkProgress: (Float) -> Unit = { pct ->
                    val clamped = pct.coerceIn(0.04f, 0.99f)
                    _uiState.update { st ->
                        val updatedMap = st.uploadingProgressByMsgId + (tempId to clamped)
                        val avg = if (updatedMap.isNotEmpty()) updatedMap.values.average().toFloat() else clamped
                        st.copy(
                            uploadingProgressByMsgId = updatedMap,
                            uploadProgress = avg,
                            isUploadingMedia = true
                        )
                    }
                }

                if (hasVoiceFile && voiceNoteFile != null) {
                    val uploaded = backend.uploadService.uploadLocalFile(
                        file = voiceNoteFile,
                        bucket = StorageBucket.CHAT_ATTACHMENTS,
                        ownerScopeId = conversationId,
                        mimeType = "audio/mp4",
                        onProgress = onChunkProgress
                    )
                    uploadedPath = uploaded.storageUrlOrPath
                    encodedAttachType = ChatAttachmentMeta.encode(
                        mimeType = uploaded.mimeType,
                        fileName = uploaded.fileName,
                        sizeBytes = uploaded.sizeBytes,
                        durationLabel = durLabel
                    )
                    finalMsgType = "voice_note"
                    finalContent = "Voice message ($durLabel)"
                } else if (hasLocalMediaFile && localMediaFile != null) {
                    val uploadMime = localMediaMime ?: "image/jpeg"
                    val uploaded = backend.uploadService.uploadLocalFile(
                        file = localMediaFile,
                        bucket = StorageBucket.CHAT_ATTACHMENTS,
                        ownerScopeId = conversationId,
                        mimeType = uploadMime,
                        onProgress = onChunkProgress
                    )
                    uploadedPath = uploaded.storageUrlOrPath
                    encodedAttachType = ChatAttachmentMeta.encode(
                        mimeType = uploaded.mimeType,
                        fileName = uploaded.fileName,
                        sizeBytes = uploaded.sizeBytes
                    )
                    finalMsgType = when (uploaded.mediaCategory) {
                        "video" -> "video"
                        "image" -> "image"
                        else -> "file"
                    }
                    if (trimmed.isEmpty()) {
                        finalContent = when (finalMsgType) {
                            "video" -> uploaded.fileName ?: "Video"
                            "image" -> "Photo"
                            else -> uploaded.fileName ?: "Document"
                        }
                    }
                } else if (attachmentUri != null) {
                    val uploaded = backend.uploadService.uploadUri(
                        uri = attachmentUri,
                        bucket = StorageBucket.CHAT_ATTACHMENTS,
                        ownerScopeId = conversationId,
                        onProgress = onChunkProgress
                    )
                    uploadedPath = uploaded.storageUrlOrPath
                    encodedAttachType = ChatAttachmentMeta.encode(
                        mimeType = uploaded.mimeType,
                        fileName = uploaded.fileName,
                        sizeBytes = uploaded.sizeBytes
                    )
                    finalMsgType = when (uploaded.mediaCategory) {
                        "video" -> "video"
                        "image" -> "image"
                        else -> "file"
                    }
                    if (trimmed.isEmpty()) {
                        finalContent = when (finalMsgType) {
                            "video" -> uploaded.fileName ?: "Video"
                            "image" -> "Photo"
                            else -> uploaded.fileName ?: "Document"
                        }
                    }
                }

                val saved = backend.chatService.sendMessage(
                    conversationId = conversationId,
                    senderId = me.id,
                    senderProfile = me,
                    text = finalContent,
                    messageType = finalMsgType,
                    attachmentPathOrUrl = uploadedPath,
                    attachmentMimeType = encodedAttachType,
                    replyToMessageId = replyToMessage?.id?.takeUnless { it.startsWith("local_") },
                    replyToText = replyToMessage?.text
                )

                if (hasVoiceFile) {
                    runCatching { voiceNoteFile?.delete() }
                }
                if (hasLocalMediaFile && localMediaFile?.parentFile?.name == "edited_media") {
                    runCatching { localMediaFile.delete() }
                }

                _uiState.update { state ->
                    val remainingUploads = state.uploadingProgressByMsgId - tempId
                    val current = state.messagesByConversation[conversationId].orEmpty()
                    val deduped = current
                        .filterNot { it.id == saved.id && it.id != tempId }
                        .map { if (it.id == tempId) saved else it }
                    state.copy(
                        isSendingMessage = remainingUploads.isNotEmpty(),
                        isUploadingMedia = remainingUploads.isNotEmpty(),
                        uploadProgress = if (remainingUploads.isNotEmpty()) remainingUploads.values.average().toFloat() else null,
                        uploadingProgressByMsgId = remainingUploads,
                        messagesByConversation = state.messagesByConversation + (conversationId to deduped),
                        conversations = state.conversations.map { c ->
                            if (c.id == conversationId) {
                                val preview = when {
                                    sticker != null -> "Sticker • ${sticker.bannerText}"
                                    hasVoiceFile -> "Voice message ($durLabel)"
                                    finalMsgType == "image" -> if (trimmed.isNotEmpty()) "Photo • $trimmed" else "Photo"
                                    finalMsgType == "video" -> if (trimmed.isNotEmpty()) "Video • $trimmed" else "Video"
                                    finalMsgType == "file" -> "Document • $finalContent"
                                    else -> finalContent
                                }
                                c.copy(lastMessage = preview, timestamp = "Just now")
                            } else c
                        }
                    )
                }

                // Dispatch high-priority FCM background push for recipients whose app is closed/backgrounded
                val targetConv = _uiState.value.conversations.find { it.id == conversationId }
                val recipientIds = targetConv?.participantIds
                    ?.filter { it != me.id && isValidUuid(it) }
                    ?.ifEmpty { listOfNotNull(targetConv.primaryUserId?.takeIf { it != me.id && isValidUuid(it) }) }
                    .orEmpty()
                if (recipientIds.isNotEmpty()) {
                    val pushPreview = when {
                        sticker != null -> "Sent a sticker"
                        hasVoiceFile -> "Voice message ($durLabel)"
                        finalMsgType == "image" -> if (trimmed.isNotEmpty()) "Photo: $trimmed" else "Sent a photo"
                        finalMsgType == "video" -> if (trimmed.isNotEmpty()) "Video: $trimmed" else "Sent a video"
                        finalMsgType == "file" -> "Sent a file: $finalContent"
                        else -> finalContent
                    }
                    viewModelScope.launch {
                        backend.pushService.dispatchMessagePush(
                            recipientIds = recipientIds,
                            conversationId = conversationId,
                            messageId = saved.id,
                            senderName = me.fullName.ifBlank { me.username.ifBlank { "LoyalChat User" } },
                            previewText = pushPreview,
                            isGroup = targetConv?.isGroup == true,
                            groupTitle = targetConv?.title?.takeIf { targetConv.isGroup }
                        )
                    }
                }
            } catch (t: Throwable) {
                _uiState.update { state ->
                    val remainingUploads = state.uploadingProgressByMsgId - tempId
                    val updated = state.messagesByConversation[conversationId].orEmpty().map { m ->
                        if (m.id == tempId) m.copy(isPending = false, sendFailed = true) else m
                    }
                    state.copy(
                        isSendingMessage = remainingUploads.isNotEmpty(),
                        isUploadingMedia = remainingUploads.isNotEmpty(),
                        uploadProgress = if (remainingUploads.isNotEmpty()) remainingUploads.values.average().toFloat() else null,
                        uploadingProgressByMsgId = remainingUploads,
                        messagesByConversation = state.messagesByConversation + (conversationId to updated),
                        statusBannerMessage = userFacingMessage(t)
                    )
                }
            }
        }
    }

    private fun itOrEmpty(value: String): String = value

    fun sendMediaBatch(
        conversationId: String,
        items: List<Pair<File, String>>,
        caption: String = "",
        replyToMessage: ChatMessage? = null
    ) {
        if (items.isEmpty()) return
        items.forEachIndexed { idx, (file, mime) ->
            sendMessage(
                conversationId = conversationId,
                text = if (idx == 0) caption else "",
                localMediaFile = file,
                localMediaMime = mime,
                replyToMessage = if (idx == 0) replyToMessage else null
            )
        }
    }

    fun sendVideoBatch(
        conversationId: String,
        uris: List<Uri>,
        caption: String = "",
        replyToMessage: ChatMessage? = null
    ) {
        if (uris.isEmpty()) return
        uris.forEachIndexed { idx, uri ->
            sendMessage(
                conversationId = conversationId,
                text = if (idx == 0) caption else "",
                attachmentUri = uri,
                replyToMessage = if (idx == 0) replyToMessage else null,
                hintMimeType = "video/mp4"
            )
        }
    }

    fun forwardMessageToConversation(
        context: Context,
        targetConversationId: String,
        message: ChatMessage
    ) {
        val targetConv = _uiState.value.conversations.find { it.id == targetConversationId }
        val url = message.attachmentUrl
        val caption = message.text.takeUnless {
            it == "Photo" || it == "Video" || it == "Shared an attachment" || it == "Document"
        }.orEmpty()

        if (url.isNullOrBlank()) {
            val sticker = com.example.ui.components.StickerCatalog.findById(message.stickerId)
            sendMessage(
                conversationId = targetConversationId,
                text = message.text,
                sticker = sticker
            )
            _uiState.update { it.copy(statusBannerMessage = "Forwarded to ${targetConv?.title ?: "chat"}") }
            return
        }

        val parsed = ChatAttachmentMeta.parse(message.attachmentType)
        val mime = parsed.mimeType.ifBlank { "image/jpeg" }
        val ext = UploadService.extensionForMime(mime)
        viewModelScope.launch {
            val res = UploadService.downloadToCacheFile(
                context = context.applicationContext,
                url = url,
                subdir = "edited_media",
                preferredFileName = "fwd_${System.currentTimeMillis()}.$ext"
            )
            res.onSuccess { cached ->
                if (message.isVoiceNote) {
                    sendMessage(
                        conversationId = targetConversationId,
                        text = "",
                        isVoiceNote = true,
                        voiceNoteFile = cached,
                        voiceDurationLabel = message.voiceDuration ?: parsed.durationLabel ?: "0:05"
                    )
                } else {
                    sendMessage(
                        conversationId = targetConversationId,
                        text = caption,
                        localMediaFile = cached,
                        localMediaMime = mime
                    )
                }
                _uiState.update { it.copy(statusBannerMessage = "Forwarded to ${targetConv?.title ?: "chat"}") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBannerMessage = "Forward failed: ${userFacingMessage(err)}") }
            }
        }
    }

    fun shareChatImage(context: Context, message: ChatMessage) {
        val url = message.attachmentUrl ?: return
        val parsed = ChatAttachmentMeta.parse(message.attachmentType)
        val mime = parsed.mimeType.ifBlank { "image/jpeg" }
        val ext = UploadService.extensionForMime(mime)
        val caption = message.text.takeUnless {
            it == "Photo" || it == "Video" || it == "Shared an attachment"
        }
        viewModelScope.launch {
            val res = UploadService.downloadToCacheFile(
                context = context.applicationContext,
                url = url,
                subdir = "shared_docs",
                preferredFileName = "share_${message.id.take(10)}.$ext"
            )
            res.onSuccess { file ->
                UploadService.shareFileWithIntent(context, file, mime, caption).onFailure {
                    _uiState.update { it.copy(statusBannerMessage = "No app available to share this file.") }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBannerMessage = "Could not prepare share: ${userFacingMessage(err)}") }
            }
        }
    }

    fun saveChatImageToGallery(context: Context, message: ChatMessage) {
        val url = message.attachmentUrl ?: return
        val appContext = context.applicationContext
        val parsed = ChatAttachmentMeta.parse(message.attachmentType)
        val mime = parsed.mimeType.ifBlank { "image/jpeg" }
        val isVideo = mime.startsWith("video/")
        val ext = UploadService.extensionForMime(mime).ifBlank { if (isVideo) "mp4" else "jpg" }
        val successLabel = if (isVideo) "Video saved" else "Image saved"
        _uiState.update { it.copy(statusBannerMessage = null) }
        viewModelScope.launch {
            val res = UploadService.downloadToCacheFile(
                context = appContext,
                url = url,
                subdir = "shared_docs",
                preferredFileName = "save_${message.id.take(10)}.$ext"
            )
            res.onSuccess { file ->
                val saveRes = if (isVideo) {
                    UploadService.saveVideoToGallery(
                        context = appContext,
                        sourceFile = file,
                        displayName = "LoyalChat_${System.currentTimeMillis()}.$ext",
                        mimeType = mime
                    )
                } else {
                    UploadService.saveImageToGallery(
                        context = appContext,
                        sourceFile = file,
                        displayName = "LoyalChat_${System.currentTimeMillis()}.$ext",
                        mimeType = mime
                    )
                }
                saveRes.onSuccess {
                    _uiState.update { it.copy(statusBannerMessage = successLabel) }
                    kotlinx.coroutines.delay(2200L)
                    _uiState.update { cur ->
                        if (cur.statusBannerMessage == successLabel) cur.copy(statusBannerMessage = null) else cur
                    }
                }.onFailure { err ->
                    val msg = "Save failed: ${userFacingMessage(err)}"
                    _uiState.update { it.copy(statusBannerMessage = msg) }
                }
            }.onFailure { err ->
                val msg = "Download failed: ${userFacingMessage(err)}"
                _uiState.update { it.copy(statusBannerMessage = msg) }
            }
        }
    }

    fun openChatAttachment(context: Context, message: ChatMessage) {
        val url = message.attachmentUrl
        if (url.isNullOrBlank()) {
            _uiState.update { it.copy(statusBannerMessage = "Attachment file link is unavailable.") }
            return
        }
        val parsed = ChatAttachmentMeta.parse(message.attachmentType)
        val mime = parsed.mimeType.ifBlank { "application/octet-stream" }
        val ext = UploadService.extensionForMime(mime)
        val fileName = (parsed.fileName ?: message.attachmentName ?: message.text)
            .takeIf { it.isNotBlank() && it != "Shared an attachment" }
            ?: "document_${message.id.take(8)}.$ext"

        viewModelScope.launch {
            _uiState.update { it.copy(downloadingAttachmentId = message.id) }
            val downloadRes = UploadService.downloadToCacheFile(
                context = context,
                url = url,
                subdir = "shared_docs",
                preferredFileName = fileName
            )
            _uiState.update { it.copy(downloadingAttachmentId = null) }

            downloadRes.onSuccess { file ->
                UploadService.openFileWithIntent(context, file, mime).onFailure {
                    _uiState.update {
                        it.copy(statusBannerMessage = "Saved to cache, but no viewer app is installed for $ext files.")
                    }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) }
            }
        }
    }

    fun retryFailedMessage(conversationId: String, failedMessage: ChatMessage) {
        _uiState.update { state ->
            val cleaned = state.messagesByConversation[conversationId].orEmpty().filterNot { it.id == failedMessage.id }
            state.copy(messagesByConversation = state.messagesByConversation + (conversationId to cleaned))
        }
        val url = failedMessage.attachmentUrl
        if (failedMessage.isVoiceNote && !url.isNullOrBlank() && (url.startsWith("file://") || url.startsWith("/"))) {
            val f = File(url.removePrefix("file://"))
            if (f.exists() && f.length() > 0L) {
                sendMessage(
                    conversationId = conversationId,
                    text = "",
                    isVoiceNote = true,
                    voiceNoteFile = f,
                    voiceDurationLabel = failedMessage.voiceDuration
                )
                return
            }
        }
        if (!url.isNullOrBlank() && (url.startsWith("file://") || url.startsWith("/"))) {
            val f = File(url.removePrefix("file://"))
            if (f.exists() && f.length() > 0L) {
                val parsed = ChatAttachmentMeta.parse(failedMessage.attachmentType)
                sendMessage(
                    conversationId = conversationId,
                    text = failedMessage.text.takeUnless { it == "Photo" || it == "Video" || it == "Shared an attachment" }.orEmpty(),
                    localMediaFile = f,
                    localMediaMime = parsed.mimeType.ifBlank { "image/jpeg" }
                )
                return
            }
        }
        if (!url.isNullOrBlank() && url.startsWith("content://")) {
            sendMessage(
                conversationId = conversationId,
                text = failedMessage.text.takeUnless { it == "Photo" || it == "Video" || it == "Shared an attachment" }.orEmpty(),
                attachmentUri = Uri.parse(url)
            )
            return
        }
        val sticker = com.example.ui.components.StickerCatalog.findById(failedMessage.stickerId)
        sendMessage(
            conversationId = conversationId,
            text = failedMessage.text,
            sticker = sticker
        )
    }

    fun editMessage(conversationId: String, messageId: String, newText: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val clean = newText.trim()
        if (clean.isEmpty()) return
        val previous = _uiState.value.messagesByConversation[conversationId].orEmpty()
        _uiState.update { state ->
            state.copy(
                messagesByConversation = state.messagesByConversation + (
                    conversationId to previous.map { m ->
                        if (m.id == messageId) m.copy(text = clean, isEdited = true) else m
                    }
                    )
            )
        }
        viewModelScope.launch {
            runCatching {
                backend.chatService.editMessage(messageId, myId, clean)
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        messagesByConversation = state.messagesByConversation + (conversationId to previous),
                        statusBannerMessage = userFacingMessage(err)
                    )
                }
            }
        }
    }

    fun deleteMessage(conversationId: String, messageId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val previous = _uiState.value.messagesByConversation[conversationId].orEmpty()
        _uiState.update { state ->
            state.copy(
                messagesByConversation = state.messagesByConversation + (
                    conversationId to previous.map { m ->
                        if (m.id == messageId) m.copy(isDeleted = true, text = "This message was deleted") else m
                    }
                    )
            )
        }
        viewModelScope.launch {
            runCatching {
                backend.chatService.softDeleteMessage(messageId, myId)
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        messagesByConversation = state.messagesByConversation + (conversationId to previous),
                        statusBannerMessage = userFacingMessage(err)
                    )
                }
            }
        }
    }

    fun toggleMessageReaction(conversationId: String, messageId: String, emoji: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        _uiState.update { state ->
            val messages = state.messagesByConversation[conversationId].orEmpty().map { msg ->
                if (msg.id == messageId) msg.copy(reaction = if (msg.reaction == emoji) null else emoji) else msg
            }
            state.copy(messagesByConversation = state.messagesByConversation + (conversationId to messages))
        }
        viewModelScope.launch {
            runCatching { backend.chatService.toggleReaction(messageId, myId, emoji) }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun startOrOpenDirectChat(user: UserProfile, onOpened: (String) -> Unit) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val existing = _uiState.value.conversations.find { !it.isGroup && it.primaryUserId == user.id }
        if (existing != null) {
            onOpened(existing.id)
            return
        }
        viewModelScope.launch {
            try {
                val convId = backend.chatService.startOrOpenDirectChat(user.id)
                val convs = backend.chatService.fetchMyConversations(myId)
                _uiState.update { it.copy(conversations = convs) }
                onOpened(convId)
            } catch (t: Throwable) {
                _uiState.update { it.copy(statusBannerMessage = userFacingMessage(t)) }
            }
        }
    }

    fun createGroup(name: String, description: String, memberIds: List<String>, onCreated: (String) -> Unit) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            try {
                val convId = backend.groupService.createGroup(name, description, memberIds)
                val convs = backend.chatService.fetchMyConversations(myId)
                _uiState.update { it.copy(conversations = convs, statusBannerMessage = "Group created") }
                onCreated(convId)
            } catch (t: Throwable) {
                _uiState.update { it.copy(statusBannerMessage = userFacingMessage(t)) }
            }
        }
    }

    fun loadGroupMembers(groupId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            runCatching { backend.groupService.fetchGroupMembers(groupId, myId) }
                .onSuccess { members ->
                    _uiState.update { it.copy(groupMembersByGroupId = it.groupMembersByGroupId + (groupId to members)) }
                }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun updateGroupDetails(
        conversationId: String,
        groupId: String,
        name: String,
        description: String,
        avatarUri: Uri? = null
    ) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            try {
                var avatarUrl: String? = null
                if (avatarUri != null) {
                    _uiState.update { it.copy(isUploadingMedia = true) }
                    avatarUrl = backend.uploadService.uploadUri(
                        uri = avatarUri,
                        bucket = StorageBucket.GROUP_MEDIA,
                        ownerScopeId = groupId
                    ).storageUrlOrPath
                }
                backend.groupService.updateGroupDetails(groupId, conversationId, name, description, avatarUrl)
                val convs = backend.chatService.fetchMyConversations(myId)
                _uiState.update {
                    it.copy(
                        isUploadingMedia = false,
                        conversations = convs,
                        statusBannerMessage = "Group info updated"
                    )
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isUploadingMedia = false, statusBannerMessage = userFacingMessage(t)) }
            }
        }
    }

    fun addGroupMember(groupId: String, targetUserId: String) {
        viewModelScope.launch {
            runCatching { backend.groupService.addMember(groupId, targetUserId) }
                .onSuccess {
                    loadGroupMembers(groupId)
                    _uiState.value.currentUser.id.takeIf { it.isNotBlank() }?.let { myId ->
                        runCatching { backend.chatService.fetchMyConversations(myId) }
                            .onSuccess { c -> _uiState.update { it.copy(conversations = c) } }
                    }
                    _uiState.update { it.copy(statusBannerMessage = "Member added") }
                }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun removeGroupMember(groupId: String, targetUserId: String) {
        viewModelScope.launch {
            runCatching { backend.groupService.removeMember(groupId, targetUserId) }
                .onSuccess {
                    loadGroupMembers(groupId)
                    _uiState.update { it.copy(statusBannerMessage = "Member removed") }
                }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun toggleGroupAdminRole(groupId: String, targetUserId: String, currentRole: String) {
        val nextRole = if (currentRole == "admin") "member" else "admin"
        viewModelScope.launch {
            runCatching { backend.groupService.updateMemberRole(groupId, targetUserId, nextRole) }
                .onSuccess {
                    loadGroupMembers(groupId)
                    _uiState.update { it.copy(statusBannerMessage = "Updated role to $nextRole") }
                }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun leaveGroup(conversationId: String, groupId: String, onLeft: () -> Unit) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            runCatching { backend.groupService.leaveGroup(groupId, myId) }
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            conversations = state.conversations.filterNot { it.id == conversationId },
                            statusBannerMessage = "You left the group"
                        )
                    }
                    onLeft()
                }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    // --- Calls (Real Realtime Signaling, Live Audio/Video Streaming & Supabase History) ---
    fun selectCallFilter(filter: CallFilter) = _uiState.update { it.copy(selectedCallFilter = filter) }
    fun updateCallSearch(query: String) = _uiState.update { it.copy(callSearchQuery = query) }

    fun startCall(
        contactId: String,
        contactName: String,
        callType: CallType,
        participantIds: List<String> = emptyList(),
        conversationId: String? = null
    ) {
        val me = _uiState.value.currentUser
        if (me.id.isBlank()) {
            _uiState.update { it.copy(statusBannerMessage = "Sign in to place calls.") }
            return
        }
        if (_uiState.value.activeCall != null) {
            _uiState.update { it.copy(statusBannerMessage = "Another call is already active.") }
            return
        }

        val recipients = participantIds
            .filter { it != me.id && isValidUuid(it) }
            .ifEmpty { listOf(contactId).filter { it != me.id && isValidUuid(it) } }
        val primaryRecipientId = recipients.firstOrNull() ?: contactId
        val contactAvatar = _uiState.value.users.find { it.id == primaryRecipientId }?.avatarUrl

        val callId = UUID.randomUUID().toString()
        val roomTopic = "realtime:call_room:$callId"
        val defaultSpeaker = callType == CallType.VIDEO

        tearDownCallMediaAndRoom()
        callAudioController.configureAudioRouting(speakerOn = defaultSpeaker, isMuted = false)
        callAudioController.startRingbackTone(isIncoming = false)

        _uiState.update { state ->
            state.copy(
                activeCall = ActiveCallUiState(
                    callId = callId,
                    roomTopic = roomTopic,
                    contactId = primaryRecipientId,
                    contactName = contactName,
                    participantIds = recipients,
                    conversationId = conversationId,
                    contactAvatarUrl = contactAvatar,
                    callType = callType,
                    isIncoming = false,
                    connectionState = CallConnectionState.DIALING,
                    statusText = "Calling...",
                    durationText = "00:00",
                    isSpeakerOn = defaultSpeaker,
                    isCameraOn = callType == CallType.VIDEO
                )
            )
        }

        openAndListenCallRoom(roomTopic = roomTopic, callId = callId)

        // Dispatch call invite to recipient(s) realtime inbox
        viewModelScope.launch {
            if (recipients.isNotEmpty()) {
                val roomReady = withTimeoutOrNull(4_000L) {
                    activeCallRoomSession?.isJoined?.first { it }
                } == true
                if (roomReady) {
                    _uiState.update { s ->
                        val cur = s.activeCall ?: return@update s
                        if (cur.callId == callId && cur.connectionState == CallConnectionState.DIALING) {
                            s.copy(activeCall = cur.copy(connectionState = CallConnectionState.RINGING, statusText = "Ringing..."))
                        } else s
                    }
                }
                recipients.forEach { recipientId ->
                    launch {
                        sendCallInviteBroadcast(
                            recipientId = recipientId,
                            callId = callId,
                            roomTopic = roomTopic,
                            callerProfile = me,
                            callType = callType
                        )
                    }
                }
                // Also send high-priority FCM push so recipient's phone rings even if closed or locked
                launch {
                    backend.pushService.dispatchCallInvitePush(
                        recipientIds = recipients,
                        callId = callId,
                        roomTopic = roomTopic,
                        callerId = me.id,
                        callerName = me.fullName.ifBlank { me.username.ifBlank { "LoyalChat Contact" } },
                        callerAvatarUrl = me.avatarUrl,
                        callType = callType
                    )
                }
            } else {
                _uiState.update { s ->
                    val cur = s.activeCall ?: return@update s
                    if (cur.callId == callId) {
                        s.copy(activeCall = cur.copy(connectionState = CallConnectionState.RINGING, statusText = "Waiting for recipient..."))
                    } else s
                }
            }
        }

        // Auto-timeout missed outgoing call after 40s if unanswered
        ringTimeoutJob?.cancel()
        ringTimeoutJob = viewModelScope.launch {
            delay(40_000L)
            val cur = _uiState.value.activeCall
            if (cur != null && cur.callId == callId && cur.connectedAtMillis == null) {
                activeCallRoomSession?.send("call_end", mapOf("reason" to "timeout", "senderId" to me.id))
                if (cur.participantIds.isNotEmpty()) {
                    launch { backend.pushService.dispatchCallCancelPush(cur.participantIds, cur.callId) }
                }
                finalizeCallRecord(cur, status = "missed", durationSec = 0)
                tearDownCallMediaAndRoom()
                _uiState.update { it.copy(activeCall = null, statusBannerMessage = "No answer from ${cur.contactName}") }
            }
        }
    }

    private suspend fun sendCallInviteBroadcast(
        recipientId: String,
        callId: String,
        roomTopic: String,
        callerProfile: UserProfile,
        callType: CallType
    ) {
        val inbox = backend.realtimeClient.openBroadcastSession("realtime:call_inbox:$recipientId")
        try {
            val joined = withTimeoutOrNull(5_000L) { inbox.isJoined.first { it } } == true
            if (joined) {
                val payload = mapOf(
                    "callId" to callId,
                    "roomTopic" to roomTopic,
                    "callerId" to callerProfile.id,
                    "callerName" to callerProfile.fullName.ifBlank { callerProfile.username },
                    "callerAvatar" to callerProfile.avatarUrl,
                    "callType" to if (callType == CallType.VIDEO) "video" else "voice"
                )
                inbox.send("call_invite", payload)
                delay(350L)
                inbox.send("call_invite", payload)
                delay(250L)
            }
        } finally {
            inbox.close()
        }
    }

    private fun openAndListenCallRoom(roomTopic: String, callId: String) {
        val session = backend.realtimeClient.openBroadcastSession(roomTopic)
        activeCallRoomSession = session
        activeCallEventsJob?.cancel()
        activeCallEventsJob = viewModelScope.launch {
            session.events.collect { evt ->
                val cur = _uiState.value.activeCall ?: return@collect
                if (cur.callId != callId) return@collect
                val senderId = evt.payload["senderId"] as? String
                if (senderId == _uiState.value.currentUser.id) return@collect

                when (evt.event) {
                    "call_ringing" -> {
                        if (cur.connectionState == CallConnectionState.DIALING) {
                            _uiState.update { s ->
                                s.copy(activeCall = s.activeCall?.copy(connectionState = CallConnectionState.RINGING, statusText = "Ringing..."))
                            }
                        }
                    }
                    "call_accept" -> {
                        ringTimeoutJob?.cancel()
                        callAudioController.stopTones()
                        val nowMs = System.currentTimeMillis()
                        _uiState.update { s ->
                            val c = s.activeCall ?: return@update s
                            s.copy(
                                activeCall = c.copy(
                                    isIncoming = false,
                                    connectionState = CallConnectionState.CONNECTED,
                                    statusText = "Connected",
                                    connectedAtMillis = c.connectedAtMillis ?: nowMs
                                )
                            )
                        }
                        callAudioController.configureAudioRouting(speakerOn = cur.isSpeakerOn, isMuted = cur.isMuted)
                        callMediaEngine.setMuted(cur.isMuted)
                        callMediaEngine.startAudioStream(session)
                        startActiveCallDurationTicker(callId)
                    }
                    "call_decline" -> {
                        ringTimeoutJob?.cancel()
                        finalizeCallRecord(cur, status = "declined", durationSec = 0)
                        tearDownCallMediaAndRoom()
                        _uiState.update {
                            it.copy(activeCall = null, statusBannerMessage = "${cur.contactName} declined the call")
                        }
                    }
                    "call_end" -> {
                        ringTimeoutJob?.cancel()
                        val durSec = cur.connectedAtMillis?.let { ((System.currentTimeMillis() - it) / 1000L).toInt().coerceAtLeast(1) } ?: 0
                        val finalStatus = if (cur.connectedAtMillis != null) "completed" else "missed"
                        if (!cur.isIncoming) {
                            finalizeCallRecord(cur, status = finalStatus, durationSec = durSec)
                        } else {
                            viewModelScope.launch {
                                _uiState.value.currentUser.id.takeIf { it.isNotBlank() }?.let { myId ->
                                    runCatching { backend.discoveryService.fetchCallHistory(myId) }
                                        .onSuccess { list -> _uiState.update { it.copy(callHistory = list) } }
                                    if (finalStatus == "missed") {
                                        delay(900L)
                                        runCatching { backend.chatService.fetchMyConversations(myId) }
                                            .onSuccess { convs -> _uiState.update { it.copy(conversations = convs) } }
                                        val openConvId = activeChatIdSubscribed
                                        if (!openConvId.isNullOrBlank()) {
                                            loadConversationMessages(openConvId, reset = true)
                                        }
                                    }
                                }
                            }
                        }
                        tearDownCallMediaAndRoom()
                        _uiState.update { it.copy(activeCall = null, statusBannerMessage = "Call ended") }
                    }
                    "media_state" -> {
                        val remoteMuted = evt.payload["muted"] as? Boolean ?: cur.remoteMuted
                        val remoteCam = evt.payload["cameraOn"] as? Boolean ?: cur.remoteCameraOn
                        if (!remoteCam) _remoteCallVideoFrame.value = null
                        _uiState.update { s ->
                            s.copy(activeCall = s.activeCall?.copy(remoteMuted = remoteMuted, remoteCameraOn = remoteCam))
                        }
                    }
                    "audio_chunk" -> {
                        val pcm = evt.payload["pcm"] as? String ?: return@collect
                        callMediaEngine.playIncomingAudioChunk(pcm)
                    }
                    "video_frame" -> {
                        val jpg = evt.payload["jpg"] as? String ?: return@collect
                        val bmp = withContext(Dispatchers.Default) {
                            callMediaEngine.decodeRemoteVideoFrame(jpg)
                        }
                        if (bmp != null) {
                            _remoteCallVideoFrame.value = bmp
                        }
                    }
                }
            }
        }
    }

    private fun startActiveCallDurationTicker(callId: String) {
        activeCallTimerJob?.cancel()
        activeCallTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val cur = _uiState.value.activeCall ?: break
                if (cur.callId != callId || cur.connectionState != CallConnectionState.CONNECTED) break
                val startMs = cur.connectedAtMillis ?: continue
                val totalSec = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L)
                val formatted = String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)
                _uiState.update { s ->
                    s.copy(activeCall = s.activeCall?.let { if (it.callId == callId) it.copy(durationText = formatted) else it })
                }
            }
        }
    }

    fun acceptIncomingCall() {
        val cur = _uiState.value.activeCall ?: return
        val myId = _uiState.value.currentUser.id
        ringTimeoutJob?.cancel()
        callAudioController.stopTones()
        LoyalChatNotificationManager.dismissIncomingCallNotification(getApplication(), cur.callId)
        callAudioController.configureAudioRouting(speakerOn = cur.isSpeakerOn, isMuted = cur.isMuted)

        val nowMs = System.currentTimeMillis()
        _uiState.update { s ->
            s.copy(
                activeCall = cur.copy(
                    isIncoming = false,
                    connectionState = CallConnectionState.CONNECTED,
                    statusText = "Connected",
                    connectedAtMillis = nowMs,
                    durationText = "00:00"
                )
            )
        }

        val session = activeCallRoomSession ?: backend.realtimeClient.openBroadcastSession(cur.roomTopic).also {
            activeCallRoomSession = it
        }
        viewModelScope.launch {
            withTimeoutOrNull(4_000L) { session.isJoined.first { it } }
            session.send("call_accept", mapOf("senderId" to myId, "callId" to cur.callId))
            callMediaEngine.setMuted(cur.isMuted)
            callMediaEngine.startAudioStream(session)
        }
        startActiveCallDurationTicker(cur.callId)
    }

    fun toggleCallMute() {
        val next = !(_uiState.value.activeCall?.isMuted ?: false)
        val speaker = _uiState.value.activeCall?.isSpeakerOn ?: false
        callMediaEngine.setMuted(next)
        callAudioController.configureAudioRouting(speakerOn = speaker, isMuted = next)
        _uiState.update { it.copy(activeCall = it.activeCall?.copy(isMuted = next)) }
        activeCallRoomSession?.send(
            "media_state",
            mapOf("senderId" to _uiState.value.currentUser.id, "muted" to next, "cameraOn" to (_uiState.value.activeCall?.isCameraOn ?: true))
        )
    }

    fun toggleCallSpeaker() {
        val next = !(_uiState.value.activeCall?.isSpeakerOn ?: false)
        val muted = _uiState.value.activeCall?.isMuted ?: false
        callAudioController.configureAudioRouting(speakerOn = next, isMuted = muted)
        _uiState.update { it.copy(activeCall = it.activeCall?.copy(isSpeakerOn = next)) }
    }

    fun toggleCallCamera() {
        val next = !(_uiState.value.activeCall?.isCameraOn ?: true)
        _uiState.update { it.copy(activeCall = it.activeCall?.copy(isCameraOn = next)) }
        activeCallRoomSession?.send(
            "media_state",
            mapOf("senderId" to _uiState.value.currentUser.id, "muted" to (_uiState.value.activeCall?.isMuted ?: false), "cameraOn" to next)
        )
    }

    fun switchCallCamera() {
        _uiState.update { it.copy(activeCall = it.activeCall?.copy(isFrontCamera = !it.activeCall.isFrontCamera)) }
    }

    fun toggleCallKeypad() {
        _uiState.update { it.copy(activeCall = it.activeCall?.copy(showKeypad = !it.activeCall.showKeypad)) }
    }

    fun sendDtmfDigit(digit: Char) {
        callAudioController.playDtmfDigit(digit)
    }

    fun sendCallVideoFrame(imageProxy: ImageProxy) {
        val cur = _uiState.value.activeCall
        if (cur != null && cur.callType == CallType.VIDEO && cur.isCameraOn && cur.connectionState == CallConnectionState.CONNECTED) {
            callMediaEngine.sendCameraFrameIfDue(
                imageProxy = imageProxy,
                isFrontCamera = cur.isFrontCamera,
                roomSession = activeCallRoomSession
            )
        } else {
            imageProxy.close()
        }
    }

    fun endCall() {
        val cur = _uiState.value.activeCall ?: return
        val myId = _uiState.value.currentUser.id
        ringTimeoutJob?.cancel()

        val signalEvent = if (cur.isIncoming && cur.connectedAtMillis == null) "call_decline" else "call_end"
        activeCallRoomSession?.send(signalEvent, mapOf("senderId" to myId, "callId" to cur.callId))

        if (!cur.isIncoming && cur.connectedAtMillis == null && cur.participantIds.isNotEmpty()) {
            val cancelTargets = cur.participantIds
            val cancelCallId = cur.callId
            viewModelScope.launch {
                backend.pushService.dispatchCallCancelPush(cancelTargets, cancelCallId)
            }
        }

        if (!cur.isIncoming) {
            val durSec = cur.connectedAtMillis?.let { ((System.currentTimeMillis() - it) / 1000L).toInt().coerceAtLeast(1) } ?: 0
            val status = if (cur.connectedAtMillis != null) "completed" else "missed"
            finalizeCallRecord(cur, status = status, durationSec = durSec)
        }

        tearDownCallMediaAndRoom()
        _uiState.update { it.copy(activeCall = null) }
    }

    fun handleIncomingCallFromNotification(payload: IncomingCallPayload, autoAccept: Boolean) {
        val existing = _uiState.value.activeCall
        if (existing != null && existing.callId == payload.callId) {
            if (autoAccept && existing.isIncoming) {
                acceptIncomingCall()
            }
            return
        }
        val profileId = _uiState.value.currentUser.id
        tearDownCallMediaAndRoom()
        callAudioController.configureAudioRouting(speakerOn = payload.callType == CallType.VIDEO, isMuted = false)
        if (!autoAccept) {
            callAudioController.startRingbackTone(isIncoming = true)
        }
        _uiState.update { s ->
            s.copy(
                activeCall = ActiveCallUiState(
                    callId = payload.callId,
                    roomTopic = payload.roomTopic,
                    contactId = payload.callerId,
                    contactName = payload.callerName,
                    participantIds = listOf(payload.callerId).filter { it.isNotBlank() },
                    contactAvatarUrl = payload.callerAvatarUrl,
                    callType = payload.callType,
                    isIncoming = true,
                    connectionState = CallConnectionState.RINGING,
                    statusText = if (payload.callType == CallType.VIDEO) "Incoming video call" else "Incoming voice call",
                    isSpeakerOn = payload.callType == CallType.VIDEO,
                    isCameraOn = payload.callType == CallType.VIDEO
                )
            )
        }
        openAndListenCallRoom(roomTopic = payload.roomTopic, callId = payload.callId)
        if (autoAccept) {
            acceptIncomingCall()
        } else if (profileId.isNotBlank()) {
            viewModelScope.launch {
                val joined = withTimeoutOrNull(3_000L) {
                    activeCallRoomSession?.isJoined?.first { it }
                } == true
                if (joined) {
                    activeCallRoomSession?.send("call_ringing", mapOf("senderId" to profileId, "callId" to payload.callId))
                }
            }
        }
    }

    fun declineIncomingCallFromNotification(callId: String, roomTopic: String) {
        LoyalChatNotificationManager.dismissIncomingCallNotification(getApplication(), callId)
        val cur = _uiState.value.activeCall
        if (cur != null && cur.callId == callId) {
            endCall()
            return
        }
        val myId = _uiState.value.currentUser.id
        if (roomTopic.isNotBlank() && myId.isNotBlank()) {
            val tempRoom = backend.realtimeClient.openBroadcastSession(roomTopic)
            viewModelScope.launch {
                withTimeoutOrNull(3_000L) { tempRoom.isJoined.first { it } }
                tempRoom.send("call_decline", mapOf("senderId" to myId, "callId" to callId))
                delay(250L)
                tempRoom.close()
            }
        }
    }

    private fun finalizeCallRecord(call: ActiveCallUiState, status: String, durationSec: Int) {
        val myId = _uiState.value.currentUser.id
        val durationFormatted = if (durationSec > 0) {
            String.format(Locale.US, "%d:%02d", durationSec / 60, durationSec % 60)
        } else null
        val localRecord = CallRecord(
            id = "call_${call.callId.ifBlank { System.currentTimeMillis().toString() }}",
            contactId = call.contactId,
            contactName = call.contactName,
            callType = call.callType,
            direction = when {
                call.isIncoming && status == "missed" -> CallDirection.MISSED
                call.isIncoming -> CallDirection.INCOMING
                else -> CallDirection.OUTGOING
            },
            timestamp = "Just now",
            duration = durationFormatted
        )
        _uiState.update { s ->
            s.copy(callHistory = listOf(localRecord) + s.callHistory)
        }
        if (myId.isNotBlank() && isValidUuid(call.contactId)) {
            viewModelScope.launch {
                runCatching {
                    backend.discoveryService.logCallRecord(
                        callerId = myId,
                        receiverId = call.contactId,
                        callType = call.callType,
                        status = status,
                        durationSeconds = durationSec
                    )
                }.onSuccess { saved ->
                    if (saved != null) {
                        _uiState.update { s ->
                            s.copy(callHistory = s.callHistory.map { if (it.id == localRecord.id) saved else it })
                        }
                    }
                }
            }
        }
        if (!call.isIncoming && (status == "missed" || status == "declined")) {
            postMissedCallToChat(call, status)
        }
    }

    private fun postMissedCallToChat(call: ActiveCallUiState, status: String) {
        val callKey = call.callId.ifBlank { "${call.contactId}_${System.currentTimeMillis() / 1000L}" }
        if (!loggedMissedCallIds.add(callKey)) return

        val me = _uiState.value.currentUser
        if (me.id.isBlank()) return

        val labelType = if (call.callType == CallType.VIDEO) "video call" else "voice call"
        val messageText = if (status == "declined") "Declined $labelType" else "Missed $labelType"
        val encodedMeta = ChatAttachmentMeta.encodeCallEvent(call.callType, status)

        viewModelScope.launch {
            val existingConv = _uiState.value.conversations.firstOrNull { conv ->
                when {
                    !call.conversationId.isNullOrBlank() -> conv.id == call.conversationId
                    call.participantIds.size > 1 -> conv.isGroup && call.participantIds.all { it in conv.participantIds }
                    else -> !conv.isGroup && (conv.primaryUserId == call.contactId || call.contactId in conv.participantIds)
                }
            }
            val targetConvId = existingConv?.id
                ?: call.conversationId?.takeIf { isValidUuid(it) }
                ?: call.contactId.takeIf { isValidUuid(it) }?.let { recipientId ->
                    runCatching { backend.chatService.startOrOpenDirectChat(recipientId) }.getOrNull()
                }
                ?: return@launch

            if (!isValidUuid(targetConvId)) return@launch

            runCatching {
                backend.chatService.sendMessage(
                    conversationId = targetConvId,
                    senderId = me.id,
                    senderProfile = me,
                    text = messageText,
                    messageType = "text",
                    attachmentMimeType = encodedMeta
                )
            }.onSuccess { savedMsg ->
                _uiState.update { s ->
                    val existingList = s.messagesByConversation[targetConvId].orEmpty()
                    val alreadyPresent = existingList.any { it.id == savedMsg.id }
                    val updatedList = if (alreadyPresent) existingList else existingList + savedMsg
                    val updatedConvs = s.conversations.map { conv ->
                        if (conv.id == targetConvId) {
                            conv.copy(lastMessage = messageText, timestamp = "Just now")
                        } else conv
                    }
                    s.copy(
                        messagesByConversation = s.messagesByConversation + (targetConvId to updatedList),
                        conversations = updatedConvs
                    )
                }
                if (existingConv == null) {
                    runCatching { backend.chatService.fetchMyConversations(me.id) }
                        .onSuccess { convs -> _uiState.update { it.copy(conversations = convs) } }
                }
                val pushTargets = call.participantIds.filter { it != me.id && isValidUuid(it) }
                    .ifEmpty { listOf(call.contactId).filter { it != me.id && isValidUuid(it) } }
                if (pushTargets.isNotEmpty()) {
                    runCatching {
                        backend.pushService.dispatchMessagePush(
                            recipientIds = pushTargets,
                            conversationId = targetConvId,
                            messageId = savedMsg.id,
                            senderName = me.fullName.ifBlank { me.username.ifBlank { "LoyalChat Contact" } },
                            previewText = messageText,
                            isGroup = existingConv?.isGroup == true,
                            groupTitle = existingConv?.takeIf { it.isGroup }?.title
                        )
                    }
                }
            }
        }
    }

    private fun tearDownCallMediaAndRoom() {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = null
        activeCallTimerJob?.cancel()
        activeCallTimerJob = null
        activeCallEventsJob?.cancel()
        activeCallEventsJob = null
        callMediaEngine.stop()
        callAudioController.reset()
        LoyalChatNotificationManager.dismissIncomingCallNotification(getApplication())
        activeCallRoomSession?.close()
        activeCallRoomSession = null
        _remoteCallVideoFrame.value = null
    }

    // --- News Feed & Posts ---
    fun selectNewsCategory(tab: NewsCategoryTab) {
        _uiState.update { it.copy(selectedNewsCategory = tab) }
        refreshFeedPosts()
    }

    fun refreshFeedPosts() {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingFeed = true) }
            runCatching {
                backend.postService.fetchFeedPosts(
                    currentProfileId = myId,
                    category = _uiState.value.selectedNewsCategory,
                    limit = 20,
                    offset = 0
                )
            }.onSuccess { posts ->
                val localAdmin = runCatching { backend.localAdminStateStore.load() }.getOrNull()
                val filteredPosts = if (localAdmin != null) {
                    posts.filterNot { it.id in localAdmin.deletedPostIds }.map { p ->
                        val trend = localAdmin.trendingOverrides[p.id]
                        if (trend != null) p.copy(isTrending = trend) else p
                    }
                } else {
                    posts
                }
                _uiState.update {
                    it.copy(
                        isRefreshingFeed = false,
                        newsPosts = filteredPosts,
                        hasMoreFeedPosts = posts.size >= 20,
                        trendingTopics = backend.discoveryService.buildTrendingTopics(filteredPosts)
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isRefreshingFeed = false, statusBannerMessage = userFacingMessage(err)) }
            }
        }
    }

    fun loadMoreFeedPosts() {
        val state = _uiState.value
        val myId = state.currentUser.id.takeIf { it.isNotBlank() } ?: return
        if (state.isLoadingMoreFeed || !state.hasMoreFeedPosts) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreFeed = true) }
            runCatching {
                backend.postService.fetchFeedPosts(
                    currentProfileId = myId,
                    category = state.selectedNewsCategory,
                    limit = 20,
                    offset = state.newsPosts.size
                )
            }.onSuccess { nextPage ->
                _uiState.update { s ->
                    val existingIds = s.newsPosts.map { it.id }.toSet()
                    val merged = s.newsPosts + nextPage.filter { it.id !in existingIds }
                    s.copy(
                        isLoadingMoreFeed = false,
                        newsPosts = merged,
                        hasMoreFeedPosts = nextPage.size >= 20
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoadingMoreFeed = false, statusBannerMessage = userFacingMessage(err)) }
            }
        }
    }

    fun createPost(
        content: String,
        selectedMediaUris: List<Uri> = emptyList(),
        audience: String = "Public",
        locationTag: String? = null,
        feelingTag: String? = null,
        pollQuestionOptions: List<String> = emptyList(),
        onSuccess: () -> Unit = {}
    ) {
        val me = _uiState.value.currentUser
        if (me.id.isBlank()) {
            val msg = "Your profile is still loading. Please try again in a moment."
            _uiState.update { it.copy(screenError = msg, statusBannerMessage = msg) }
            return
        }
        viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isPublishingPost = true,
                        isUploadingMedia = selectedMediaUris.isNotEmpty(),
                        uploadProgress = if (selectedMediaUris.isNotEmpty()) 0f else null,
                        screenError = null
                    )
                }
                val firebaseUid = currentFirebaseUidOrThrow()
                val uploadedMedia = mutableListOf<Pair<String, String>>()
                selectedMediaUris.forEachIndexed { idx, uri ->
                    val res = backend.uploadService.uploadUri(
                        uri = uri,
                        bucket = StorageBucket.POST_MEDIA,
                        ownerScopeId = firebaseUid,
                        onProgress = { pct ->
                            val overall = (idx + pct) / selectedMediaUris.size.coerceAtLeast(1)
                            _uiState.update { it.copy(uploadProgress = overall) }
                        }
                    )
                    uploadedMedia.add(res.storageUrlOrPath to if (res.mediaCategory == "video") "video" else "image")
                }

                _uiState.update { it.copy(isUploadingMedia = false) }

                val created = backend.postService.createPost(
                    author = me,
                    content = content,
                    uploadedMedia = uploadedMedia,
                    audience = audience,
                    locationTag = locationTag,
                    feelingTag = feelingTag,
                    pollOptionLabels = pollQuestionOptions
                )

                val newMediaItems = uploadedMedia.mapIndexed { idx, (url, type) ->
                    MediaItem(
                        id = "${created.id}_media_$idx",
                        title = created.content.take(36).ifBlank { "Shared post media" },
                        senderName = me.fullName.ifBlank { me.username },
                        dateLabel = "Just now",
                        isVideo = type == "video",
                        imageRes = R.drawable.img_news_landscape,
                        mediaUrl = url
                    )
                }

                _uiState.update { state ->
                    val updatedPosts = listOf(created) + state.newsPosts
                    state.copy(
                        isPublishingPost = false,
                        isUploadingMedia = false,
                        uploadProgress = null,
                        newsPosts = updatedPosts,
                        trendingTopics = backend.discoveryService.buildTrendingTopics(updatedPosts),
                        sharedMedia = newMediaItems + state.sharedMedia,
                        currentUser = state.currentUser.copy(postsCount = state.currentUser.postsCount + 1),
                        screenError = null,
                        statusBannerMessage = "Post published"
                    )
                }
                onSuccess()
            } catch (t: Throwable) {
                val msg = userFacingMessage(t)
                _uiState.update {
                    it.copy(
                        isPublishingPost = false,
                        isUploadingMedia = false,
                        uploadProgress = null,
                        screenError = msg,
                        statusBannerMessage = msg
                    )
                }
            }
        }
    }

    fun editPost(postId: String, newContent: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val clean = newContent.trim()
        if (clean.isEmpty()) return
        val previous = _uiState.value.newsPosts
        _uiState.update { s ->
            s.copy(newsPosts = s.newsPosts.map { if (it.id == postId) it.copy(content = clean, isEdited = true) else it })
        }
        viewModelScope.launch {
            runCatching { backend.postService.editPost(postId, myId, clean) }
                .onSuccess { _uiState.update { it.copy(statusBannerMessage = "Post updated") } }
                .onFailure { err ->
                    _uiState.update { it.copy(newsPosts = previous, statusBannerMessage = userFacingMessage(err)) }
                }
        }
    }

    fun editPostFull(
        postId: String,
        content: String,
        keptMediaUrls: List<String>,
        newMediaUris: List<Uri>,
        isVideo: Boolean,
        mediaChanged: Boolean,
        audience: String,
        locationTag: String?,
        feelingTag: String?,
        onSuccess: () -> Unit = {}
    ) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val existingPost = _uiState.value.newsPosts.find { it.id == postId } ?: return
        val preservePoll = existingPost.visualType == PostVisualType.POLL && existingPost.pollOptions.size >= 2
        val cleanContent = content.trim()
        if (cleanContent.isEmpty() && keptMediaUrls.isEmpty() && newMediaUris.isEmpty() && !preservePoll) {
            _uiState.update { it.copy(screenError = "Write something or attach a photo or video.") }
            return
        }
        val previous = _uiState.value.newsPosts
        viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isPublishingPost = true,
                        isUploadingMedia = newMediaUris.isNotEmpty(),
                        uploadProgress = if (newMediaUris.isNotEmpty()) 0f else null,
                        screenError = null
                    )
                }
                val finalMedia = mutableListOf<Pair<String, String>>()
                val mediaKind = if (isVideo) "video" else "image"
                keptMediaUrls.filter { it.isNotBlank() }.forEach { url ->
                    finalMedia.add(url to mediaKind)
                }
                if (newMediaUris.isNotEmpty()) {
                    val firebaseUid = currentFirebaseUidOrThrow()
                    newMediaUris.forEachIndexed { idx, uri ->
                        val res = backend.uploadService.uploadUri(
                            uri = uri,
                            bucket = StorageBucket.POST_MEDIA,
                            ownerScopeId = firebaseUid,
                            onProgress = { pct ->
                                val overall = (idx + pct) / newMediaUris.size.coerceAtLeast(1)
                                _uiState.update { it.copy(uploadProgress = overall) }
                            }
                        )
                        val uploadedKind = if (res.mediaCategory == "video" || isVideo) "video" else "image"
                        finalMedia.add(res.storageUrlOrPath to uploadedKind)
                    }
                }
                _uiState.update { it.copy(isUploadingMedia = false) }

                backend.postService.editPostFull(
                    postId = postId,
                    authorId = myId,
                    newContent = cleanContent,
                    mediaItems = finalMedia,
                    mediaChanged = mediaChanged,
                    audience = audience,
                    locationTag = locationTag,
                    feelingTag = feelingTag,
                    preservePoll = preservePoll
                )

                val normAudience = when (audience.lowercase()) {
                    "friends", "followers" -> "followers"
                    "only me", "private" -> "private"
                    else -> "public"
                }
                val finalUrls = finalMedia.map { it.first }
                val finalType = finalMedia.firstOrNull()?.second
                val cleanLoc = locationTag?.trim()?.takeIf { it.isNotEmpty() }
                val cleanFeel = feelingTag?.trim()?.takeIf { it.isNotEmpty() }

                _uiState.update { s ->
                    val updatedPosts = s.newsPosts.map { p ->
                        if (p.id != postId) p
                        else if (mediaChanged && !preservePoll) {
                            val newVisual = when {
                                finalUrls.isEmpty() -> PostVisualType.NONE
                                finalType == "video" -> PostVisualType.VIDEO_PREVIEW
                                else -> PostVisualType.DRAWABLE_IMAGE
                            }
                            p.copy(
                                content = cleanContent,
                                audience = normAudience,
                                locationTag = cleanLoc,
                                feelingTag = cleanFeel,
                                mediaUrl = finalUrls.firstOrNull(),
                                mediaUrls = finalUrls,
                                mediaType = finalType ?: "none",
                                visualType = newVisual,
                                imageRes = if (finalUrls.isEmpty()) null else p.imageRes,
                                isEdited = true
                            )
                        } else {
                            p.copy(
                                content = cleanContent,
                                audience = normAudience,
                                locationTag = cleanLoc,
                                feelingTag = cleanFeel,
                                isEdited = true
                            )
                        }
                    }
                    s.copy(
                        newsPosts = updatedPosts,
                        isPublishingPost = false,
                        isUploadingMedia = false,
                        uploadProgress = null,
                        statusBannerMessage = "Post updated"
                    )
                }
                onSuccess()
            } catch (err: Throwable) {
                val msg = userFacingMessage(err)
                _uiState.update {
                    it.copy(
                        newsPosts = previous,
                        isPublishingPost = false,
                        isUploadingMedia = false,
                        uploadProgress = null,
                        screenError = msg,
                        statusBannerMessage = msg
                    )
                }
            }
        }
    }

    fun deletePost(postId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val previous = _uiState.value.newsPosts
        _uiState.update { s -> s.copy(newsPosts = s.newsPosts.filterNot { it.id == postId }) }
        viewModelScope.launch {
            runCatching { backend.postService.softDeletePost(postId, myId) }
                .onSuccess { _uiState.update { it.copy(statusBannerMessage = "Post deleted") } }
                .onFailure { err ->
                    _uiState.update { it.copy(newsPosts = previous, statusBannerMessage = userFacingMessage(err)) }
                }
        }
    }

    fun togglePostLike(postId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val post = _uiState.value.newsPosts.find { it.id == postId } ?: return
        val prevLiked = post.isLiked
        _uiState.update { state ->
            state.copy(
                newsPosts = state.newsPosts.map { p ->
                    if (p.id == postId) {
                        val liked = !p.isLiked
                        p.copy(isLiked = liked, likesCount = if (liked) p.likesCount + 1 else (p.likesCount - 1).coerceAtLeast(0))
                    } else p
                }
            )
        }
        viewModelScope.launch {
            runCatching { backend.postService.togglePostLike(postId, myId, prevLiked) }
                .onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            newsPosts = state.newsPosts.map { p ->
                                if (p.id == postId) post else p
                            },
                            statusBannerMessage = userFacingMessage(err)
                        )
                    }
                }
        }
    }

    fun togglePostSave(postId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val post = _uiState.value.newsPosts.find { it.id == postId } ?: return
        val prevSaved = post.isSaved
        _uiState.update { state ->
            state.copy(newsPosts = state.newsPosts.map { p -> if (p.id == postId) p.copy(isSaved = !p.isSaved) else p })
        }
        viewModelScope.launch {
            runCatching { backend.postService.togglePostSave(postId, myId, prevSaved) }
                .onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            newsPosts = state.newsPosts.map { p -> if (p.id == postId) post else p },
                            statusBannerMessage = userFacingMessage(err)
                        )
                    }
                }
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
                newsPosts = state.newsPosts.map { p -> if (p.id == postId) p.copy(sharesCount = p.sharesCount + 1) else p },
                statusBannerMessage = "Post link ready to share"
            )
        }
    }

    fun loadPostComments(postId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            runCatching { backend.postService.fetchComments(postId, myId) }
                .onSuccess { list ->
                    _uiState.update { state ->
                        val others = state.comments.filterNot { it.postId == postId }
                        state.copy(
                            commentsByPostId = state.commentsByPostId + (postId to list),
                            comments = others + list
                        )
                    }
                }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun addComment(postId: String, text: String, parentCommentId: String? = null, replyToName: String? = null) {
        val me = _uiState.value.currentUser
        if (me.id.isBlank()) return
        viewModelScope.launch {
            runCatching { backend.postService.addComment(postId, me, text, parentCommentId, replyToName) }
                .onSuccess { saved ->
                    _uiState.update { state ->
                        val postList = state.commentsByPostId[postId].orEmpty() + saved
                        state.copy(
                            commentsByPostId = state.commentsByPostId + (postId to postList),
                            comments = state.comments + saved,
                            newsPosts = state.newsPosts.map { p ->
                                if (p.id == postId) p.copy(commentsCount = p.commentsCount + 1) else p
                            }
                        )
                    }
                }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun editComment(postId: String, commentId: String, newText: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val clean = newText.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            runCatching { backend.postService.editComment(commentId, myId, clean) }
                .onSuccess { loadPostComments(postId) }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            runCatching { backend.postService.softDeleteComment(commentId, myId) }
                .onSuccess {
                    _uiState.update { s ->
                        val updated = s.commentsByPostId[postId].orEmpty().filterNot { it.id == commentId }
                        s.copy(
                            commentsByPostId = s.commentsByPostId + (postId to updated),
                            comments = s.comments.filterNot { it.id == commentId },
                            newsPosts = s.newsPosts.map { p ->
                                if (p.id == postId) p.copy(commentsCount = (p.commentsCount - 1).coerceAtLeast(0)) else p
                            }
                        )
                    }
                }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun toggleCommentLike(commentId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val comment = _uiState.value.comments.find { it.id == commentId } ?: return
        val prevLiked = comment.isLiked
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
        viewModelScope.launch {
            runCatching { backend.postService.toggleCommentLike(commentId, myId, prevLiked) }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    // --- Social, Discovery, Profile, Notifications, Settings ---
    fun toggleFollowUser(userId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val target = _uiState.value.users.find { it.id == userId }
        val wasFollowing = target?.isFollowing ?: false
        val nowFollowing = !wasFollowing

        _uiState.update { state ->
            state.copy(
                users = state.users.map { if (it.id == userId) it.copy(isFollowing = nowFollowing) else it },
                newsPosts = state.newsPosts.map { if (it.authorId == userId) it.copy(isFollowingAuthor = nowFollowing) else it }
            )
        }
        viewModelScope.launch {
            val res = runCatching {
                if (wasFollowing) backend.profileService.unfollowUser(myId, userId)
                else backend.profileService.followUser(myId, userId)
            }
            res.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        users = state.users.map { if (it.id == userId) it.copy(isFollowing = wasFollowing) else it },
                        newsPosts = state.newsPosts.map { if (it.authorId == userId) it.copy(isFollowingAuthor = wasFollowing) else it },
                        statusBannerMessage = userFacingMessage(err)
                    )
                }
            }
        }
    }

    fun updateDiscoverSearch(query: String) {
        _uiState.update { it.copy(searchDiscoverQuery = query) }
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        searchDebounceJob?.cancel()
        searchDebounceJob = viewModelScope.launch {
            delay(320L)
            _uiState.update { it.copy(isSearching = true) }
            runCatching { backend.discoveryService.searchAll(myId, query) }
                .onSuccess { bundle -> _uiState.update { it.copy(isSearching = false, searchResults = bundle) } }
                .onFailure { err -> _uiState.update { it.copy(isSearching = false, statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun checkUsernameAvailability(username: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            val available = runCatching {
                backend.profileService.checkUsernameAvailable(username, myId)
            }.getOrNull()
            _uiState.update { it.copy(isUsernameAvailable = available) }
        }
    }

    fun updateCurrentUserProfile(
        fullName: String,
        username: String,
        bio: String,
        location: String,
        avatarUri: Uri? = null,
        coverUri: Uri? = null,
        onSaved: () -> Unit = {}
    ) {
        val me = _uiState.value.currentUser
        if (me.id.isBlank()) {
            val msg = "Your profile is still loading. Please try again in a moment."
            _uiState.update { it.copy(screenError = msg, statusBannerMessage = msg) }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProfileSaving = true,
                    isUploadingMedia = avatarUri != null || coverUri != null,
                    screenError = null
                )
            }
            try {
                val firebaseUid = currentFirebaseUidOrThrow()
                var newAvatarUrl = me.avatarUrl
                var newCoverUrl = me.coverImageUrl
                if (avatarUri != null) {
                    newAvatarUrl = backend.uploadService.uploadUri(
                        uri = avatarUri,
                        bucket = StorageBucket.AVATARS,
                        ownerScopeId = firebaseUid
                    ).storageUrlOrPath
                }
                if (coverUri != null) {
                    newCoverUrl = backend.uploadService.uploadUri(
                        uri = coverUri,
                        bucket = StorageBucket.COVERS,
                        ownerScopeId = firebaseUid
                    ).storageUrlOrPath
                }
                val saved = backend.profileService.updateMyProfile(
                    profileId = me.id,
                    fullName = fullName,
                    usernameRaw = username,
                    bio = bio,
                    location = location,
                    avatarUrl = newAvatarUrl,
                    coverImageUrl = newCoverUrl
                )
                _uiState.update {
                    it.copy(
                        isProfileSaving = false,
                        isUploadingMedia = false,
                        currentUser = saved,
                        screenError = null,
                        statusBannerMessage = "Profile saved"
                    )
                }
                onSaved()
            } catch (t: Throwable) {
                val msg = userFacingMessage(t)
                _uiState.update {
                    it.copy(
                        isProfileSaving = false,
                        isUploadingMedia = false,
                        screenError = msg,
                        statusBannerMessage = msg
                    )
                }
            }
        }
    }

    fun toggleBlockUser(userId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        val currentlyBlocked = userId in _uiState.value.blockedUserIds
        viewModelScope.launch {
            runCatching { backend.settingsService.toggleBlockUser(myId, userId, currentlyBlocked) }
                .onSuccess {
                    refreshAllData(myId)
                    _uiState.update { it.copy(statusBannerMessage = if (currentlyBlocked) "User unblocked" else "User blocked") }
                }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            runCatching { backend.settingsService.submitReport(myId, targetType, targetId, reason) }
                .onSuccess { _uiState.update { it.copy(statusBannerMessage = "Report submitted") } }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun setNotificationsFilter(unreadOnly: Boolean) = _uiState.update { it.copy(showUnreadNotificationsOnly = unreadOnly) }

    fun markNotificationRead(notificationId: String) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        _uiState.update { s ->
            s.copy(notifications = s.notifications.map { if (it.id == notificationId) it.copy(isRead = true) else it })
        }
        viewModelScope.launch { runCatching { backend.discoveryService.markNotificationRead(notificationId, myId) } }
    }

    fun markAllNotificationsRead() {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        _uiState.update { s -> s.copy(notifications = s.notifications.map { it.copy(isRead = true) }) }
        viewModelScope.launch { runCatching { backend.discoveryService.markAllNotificationsRead(myId) } }
    }

    fun updatePrivacyPrefs(prefs: PrivacyPreferences) {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        _uiState.update { it.copy(privacyPrefs = prefs) }
        viewModelScope.launch {
            runCatching { backend.settingsService.savePrivacyPreferences(myId, prefs) }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun updateNotificationPrefs(prefs: NotificationPreferences) {
        NotificationPrefsCache.savePrefs(getApplication(), prefs)
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        _uiState.update { it.copy(notificationPrefs = prefs) }
        viewModelScope.launch {
            runCatching { backend.settingsService.saveNotificationPreferences(myId, prefs) }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = userFacingMessage(err)) } }
        }
    }

    fun updateAppearancePrefs(prefs: AppearancePreferences) {
        _uiState.update { it.copy(appearancePrefs = prefs) }
        viewModelScope.launch {
            backend.localAppearanceStore.save(prefs)
            val myId = _uiState.value.currentUser.id
            if (myId.isNotBlank()) {
                runCatching { backend.settingsService.saveAppearancePreferences(myId, prefs) }
            }
        }
    }

    fun signOut() {
        val myId = _uiState.value.currentUser.id
        if (myId.isNotBlank()) {
            presenceSession?.send(
                "presence_update",
                mapOf("userId" to myId, "isOnline" to false)
            )
        }
        _uiState.update { it.copy(superAdmin = SuperAdminUiState()) }
        stopAllRealtime()
        viewModelScope.launch {
            if (myId.isNotBlank()) {
                runCatching { backend.pushService.unregisterDeviceToken(myId) }
                runCatching { backend.profileService.setOnlineStatus(myId, false) }
            }
            backend.authService.signOut()
        }
    }

    fun onAppForegrounded() {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            runCatching { backend.pushService.registerDeviceToken(myId) }
            runCatching { backend.profileService.setOnlineStatus(myId, true) }
            presenceSession?.send(
                "presence_update",
                mapOf(
                    "userId" to myId,
                    "isOnline" to true,
                    "fullName" to _uiState.value.currentUser.fullName
                )
            )
            // Refresh peers' live online status right on resume
            runCatching { backend.profileService.fetchPublicProfiles(myId) }
                .onSuccess { freshUsers -> syncUsersPresenceIntoState(freshUsers) }
        }
    }

    fun testClosedAppPush(onResult: (ok: Boolean, message: String) -> Unit) {
        val me = _uiState.value.currentUser
        viewModelScope.launch {
            val res = backend.pushService.sendSelfBackgroundPushTest(
                profileId = me.id,
                displayName = me.fullName.ifBlank { me.username.ifBlank { "you" } }
            )
            onResult(res.ok, res.message)
        }
    }

    fun onAppBackgrounded() {
        val myId = _uiState.value.currentUser.id.takeIf { it.isNotBlank() } ?: return
        lastTypingConvId?.let { notifyTyping(it, false) }
        presenceSession?.send(
            "presence_update",
            mapOf("userId" to myId, "isOnline" to false)
        )
        viewModelScope.launch {
            runCatching { backend.profileService.setOnlineStatus(myId, false) }
        }
    }

    fun notifyTyping(conversationId: String, isTyping: Boolean) {
        val me = _uiState.value.currentUser
        if (me.id.isBlank() || conversationId.isBlank()) return
        val senderName = me.fullName.ifBlank { me.username.ifBlank { "Someone" } }

        if (!isTyping) {
            typingStopJob?.cancel()
            typingStopJob = null
            if (lastTypingConvId == conversationId) {
                lastTypingConvId = null
                lastTypingSentMs = 0L
                val payload = mapOf(
                    "conversationId" to conversationId,
                    "senderId" to me.id,
                    "senderName" to senderName,
                    "isTyping" to false
                )
                activeTypingSession?.send("typing", payload)
                presenceSession?.send("typing", payload)
            }
            return
        }

        val now = System.currentTimeMillis()
        if (lastTypingConvId != conversationId || now - lastTypingSentMs >= 1_800L) {
            lastTypingConvId = conversationId
            lastTypingSentMs = now
            val payload = mapOf(
                "conversationId" to conversationId,
                "senderId" to me.id,
                "senderName" to senderName,
                "isTyping" to true
            )
            activeTypingSession?.send("typing", payload)
            presenceSession?.send("typing", payload)
        }

        typingStopJob?.cancel()
        typingStopJob = viewModelScope.launch {
            delay(3_200L)
            notifyTyping(conversationId, false)
        }
    }

    private fun handleIncomingTypingEvent(
        myId: String,
        conversationId: String,
        senderId: String,
        senderName: String,
        isTyping: Boolean
    ) {
        if (senderId == myId || conversationId.isBlank() || senderId.isBlank()) return
        val key = "$conversationId:$senderId"
        typingExpiryJobs.remove(key)?.cancel()

        val displayName = senderName.ifBlank {
            _uiState.value.users.find { it.id == senderId }?.fullName ?: "Someone"
        }

        if (isTyping) {
            // If someone is actively typing, they are definitely online right now
            applyRemotePresence(senderId, isOnline = true)
            _uiState.update { state ->
                val cur = state.typingUsersByConversation[conversationId].orEmpty()
                if (displayName in cur) state
                else state.copy(
                    typingUsersByConversation = state.typingUsersByConversation + (conversationId to (cur + displayName))
                )
            }
            typingExpiryJobs[key] = viewModelScope.launch {
                delay(4_500L)
                _uiState.update { state ->
                    val updated = state.typingUsersByConversation[conversationId].orEmpty().filterNot { it == displayName }
                    val nextMap = if (updated.isEmpty()) {
                        state.typingUsersByConversation - conversationId
                    } else {
                        state.typingUsersByConversation + (conversationId to updated)
                    }
                    state.copy(typingUsersByConversation = nextMap)
                }
                typingExpiryJobs.remove(key)
            }
        } else {
            _uiState.update { state ->
                val updated = state.typingUsersByConversation[conversationId].orEmpty().filterNot { it == displayName }
                val nextMap = if (updated.isEmpty()) {
                    state.typingUsersByConversation - conversationId
                } else {
                    state.typingUsersByConversation + (conversationId to updated)
                }
                state.copy(typingUsersByConversation = nextMap)
            }
        }
    }

    private fun applyRemotePresence(userId: String, isOnline: Boolean) {
        if (userId.isBlank() || userId == _uiState.value.currentUser.id) return
        val statusLabel = if (isOnline) "Online" else "Last seen just now"
        _uiState.update { state ->
            state.copy(
                users = state.users.map { u ->
                    if (u.id == userId) u.copy(isOnline = isOnline, lastSeen = statusLabel) else u
                },
                conversations = state.conversations.map { conv ->
                    if (!conv.isGroup && conv.primaryUserId == userId) {
                        conv.copy(isOnline = isOnline, subtitle = statusLabel)
                    } else conv
                }
            )
        }
    }

    private fun syncUsersPresenceIntoState(freshUsers: List<UserProfile>) {
        val byId = freshUsers.associateBy { it.id }
        _uiState.update { state ->
            state.copy(
                users = freshUsers,
                conversations = state.conversations.map { conv ->
                    val peer = if (!conv.isGroup) conv.primaryUserId?.let(byId::get) else null
                    if (peer != null) {
                        conv.copy(
                            isOnline = peer.isOnline,
                            subtitle = if (peer.isOnline) "Online" else peer.lastSeen.ifBlank { "Offline" }
                        )
                    } else conv
                }
            )
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        stopAllRealtime()
        viewModelScope.launch {
            _uiState.update { it.copy(isDeletingAccount = true) }
            val res = backend.settingsService.deleteAccount()
            res.onSuccess {
                _uiState.update { it.copy(isDeletingAccount = false, statusBannerMessage = "Account deleted") }
                onDeleted()
            }.onFailure { err ->
                _uiState.update { it.copy(isDeletingAccount = false, statusBannerMessage = userFacingMessage(err)) }
            }
        }
    }

    // --- Realtime Listeners ---
    private fun startGlobalRealtime(profileId: String) {
        stopAllRealtime()
        val chatsJob = viewModelScope.launch {
            backend.chatService.subscribeUserChats(profileId) {
                runCatching { backend.chatService.fetchMyConversations(profileId) }
                    .onSuccess { convs -> _uiState.update { it.copy(conversations = convs) } }
            }.collect { event ->
                val convId = SupabaseRowMapper.asStr(event.record, "conversation_id")
                    ?: SupabaseRowMapper.asStr(event.record, "id")
                val senderId = SupabaseRowMapper.asStr(event.record, "sender_id")
                val msgId = SupabaseRowMapper.asStr(event.record, "id").orEmpty()
                val msgBody = SupabaseRowMapper.asStr(event.record, "content").orEmpty()
                val msgType = SupabaseRowMapper.asStr(event.record, "message_type").orEmpty()

                val isIncomingMessage = event.table == "messages" &&
                    event.eventType.equals("INSERT", ignoreCase = true) &&
                    !senderId.isNullOrBlank() &&
                    senderId != profileId &&
                    senderId !in _uiState.value.blockedUserIds

                runCatching { backend.chatService.fetchMyConversations(profileId) }
                    .onSuccess { convs ->
                        _uiState.update { it.copy(conversations = convs) }
                        if (isIncomingMessage && convId != null) {
                            val conv = convs.find { it.id == convId }
                            val isMuted = conv?.isMuted == true
                            val isViewingThisChat = LoyalChatNotificationManager.isAppInForeground &&
                                convId == activeChatIdSubscribed
                            if (!isMuted && !isViewingThisChat) {
                                val senderName = _uiState.value.users.find { it.id == senderId }?.fullName
                                    ?: conv?.title
                                    ?: "New Message"
                                val preview = when {
                                    msgBody.isNotBlank() -> msgBody
                                    msgType == "voice_note" -> "Voice message"
                                    msgType == "image" -> "Sent a photo"
                                    msgType == "video" -> "Sent a video"
                                    msgType == "file" -> "Sent a file"
                                    else -> "Sent you a message"
                                }
                                LoyalChatNotificationManager.showMessageNotification(
                                    context = getApplication(),
                                    conversationId = convId,
                                    senderName = senderName,
                                    messageText = preview,
                                    dedupKey = if (msgId.isNotBlank()) "msg:$msgId" else "",
                                    isGroup = conv?.isGroup == true,
                                    groupTitle = conv?.title?.takeIf { conv.isGroup }
                                )
                            }
                        }
                    }
                if (convId != null && convId == activeChatIdSubscribed) {
                    loadConversationMessages(convId, reset = true)
                }
            }
        }

        val notifJob = viewModelScope.launch {
            backend.discoveryService.subscribeNotifications(profileId) {
                runCatching { backend.discoveryService.fetchNotifications(profileId) }
                    .onSuccess { list -> _uiState.update { it.copy(notifications = list) } }
            }.collect { event ->
                val previousIds = _uiState.value.notifications.map { it.id }.toSet()
                runCatching { backend.discoveryService.fetchNotifications(profileId) }
                    .onSuccess { list ->
                        _uiState.update { it.copy(notifications = list) }
                        if (event.eventType.equals("INSERT", ignoreCase = true)) {
                            val newest = list.firstOrNull { !it.isRead && it.id !in previousIds }
                            if (newest != null) {
                                LoyalChatNotificationManager.showActivityNotification(
                                    context = getApplication(),
                                    notificationId = newest.id,
                                    title = newest.actorName.ifBlank { "LoyalChat" },
                                    body = newest.message,
                                    postId = newest.targetPostId
                                )
                            }
                        }
                    }
            }
        }

        val feedJob = viewModelScope.launch {
            backend.postService.subscribeFeedEvents {
                scheduleDebouncedFeedRefresh()
            }.collect { event ->
                if (event.table == "posts" || event.table == "post_likes" || event.table == "comments") {
                    scheduleDebouncedFeedRefresh()
                }
            }
        }

        val inboxSession = backend.realtimeClient.openBroadcastSession("realtime:call_inbox:$profileId")
        callInboxSession = inboxSession
        val callInboxJob = viewModelScope.launch {
            inboxSession.events.collect { evt ->
                if (evt.event != "call_invite") return@collect
                val callId = evt.payload["callId"] as? String ?: return@collect
                val roomTopic = evt.payload["roomTopic"] as? String ?: return@collect
                val callerId = evt.payload["callerId"] as? String ?: return@collect
                if (callerId == profileId || callerId in _uiState.value.blockedUserIds) return@collect

                val callerName = (evt.payload["callerName"] as? String)?.ifBlank { null }
                    ?: _uiState.value.users.find { it.id == callerId }?.fullName
                    ?: "LoyalChat Contact"
                val callerAvatar = (evt.payload["callerAvatar"] as? String)
                    ?: _uiState.value.users.find { it.id == callerId }?.avatarUrl
                val type = if ((evt.payload["callType"] as? String) == "video") CallType.VIDEO else CallType.VOICE

                if (_uiState.value.activeCall != null) {
                    if (_uiState.value.activeCall?.callId != callId) {
                        val busyRoom = backend.realtimeClient.openBroadcastSession(roomTopic)
                        launch {
                            withTimeoutOrNull(3_000L) { busyRoom.isJoined.first { it } }
                            busyRoom.send("call_decline", mapOf("senderId" to profileId, "reason" to "busy"))
                            delay(250L)
                            busyRoom.close()
                        }
                    }
                    return@collect
                }

                tearDownCallMediaAndRoom()
                callAudioController.configureAudioRouting(speakerOn = true, isMuted = false)
                callAudioController.startRingbackTone(isIncoming = true)
                LoyalChatNotificationManager.showIncomingCallNotification(
                    context = getApplication(),
                    payload = IncomingCallPayload(
                        callId = callId,
                        roomTopic = roomTopic,
                        callerId = callerId,
                        callerName = callerName,
                        callerAvatarUrl = callerAvatar,
                        callType = type
                    ),
                    launchFullScreenImmediately = !LoyalChatNotificationManager.isAppInForeground
                )
                _uiState.update { s ->
                    s.copy(
                        activeCall = ActiveCallUiState(
                            callId = callId,
                            roomTopic = roomTopic,
                            contactId = callerId,
                            contactName = callerName,
                            participantIds = listOf(callerId),
                            contactAvatarUrl = callerAvatar,
                            callType = type,
                            isIncoming = true,
                            connectionState = CallConnectionState.RINGING,
                            statusText = if (type == CallType.VIDEO) "Incoming video call" else "Incoming voice call",
                            isSpeakerOn = type == CallType.VIDEO,
                            isCameraOn = type == CallType.VIDEO
                        )
                    )
                }
                openAndListenCallRoom(roomTopic = roomTopic, callId = callId)
                launch {
                    val joined = withTimeoutOrNull(3_000L) {
                        activeCallRoomSession?.isJoined?.first { it }
                    } == true
                    if (joined) {
                        activeCallRoomSession?.send("call_ringing", mapOf("senderId" to profileId, "callId" to callId))
                    }
                }
            }
        }

        val globalPresence = backend.realtimeClient.openBroadcastSession("realtime:loyalchat_presence")
        presenceSession = globalPresence
        val presenceJob = viewModelScope.launch {
            launch {
                val joined = withTimeoutOrNull(4_000L) { globalPresence.isJoined.first { it } } == true
                if (joined) {
                    globalPresence.send(
                        "presence_update",
                        mapOf(
                            "userId" to profileId,
                            "isOnline" to true,
                            "fullName" to _uiState.value.currentUser.fullName
                        )
                    )
                }
            }
            globalPresence.events.collect { evt ->
                when (evt.event) {
                    "presence_update" -> {
                        val uid = evt.payload["userId"] as? String ?: return@collect
                        val online = (evt.payload["isOnline"] as? Boolean) ?: true
                        applyRemotePresence(uid, online)
                    }
                    "typing" -> {
                        val cid = evt.payload["conversationId"] as? String ?: return@collect
                        val sid = evt.payload["senderId"] as? String ?: return@collect
                        val sname = (evt.payload["senderName"] as? String).orEmpty()
                        val typing = (evt.payload["isTyping"] as? Boolean) ?: false
                        handleIncomingTypingEvent(profileId, cid, sid, sname, typing)
                    }
                }
            }
        }

        presenceHeartbeatJob?.cancel()
        presenceHeartbeatJob = viewModelScope.launch {
            while (true) {
                delay(25_000L)
                if (LoyalChatNotificationManager.isAppInForeground) {
                    runCatching { backend.profileService.setOnlineStatus(profileId, true) }
                    globalPresence.send(
                        "presence_update",
                        mapOf("userId" to profileId, "isOnline" to true)
                    )
                    runCatching { backend.profileService.fetchPublicProfiles(profileId) }
                        .onSuccess { fresh -> syncUsersPresenceIntoState(fresh) }
                }
            }
        }

        globalRealtimeJobs = listOf(chatsJob, notifJob, feedJob, callInboxJob, presenceJob)
    }

    private fun scheduleDebouncedFeedRefresh() {
        feedRefreshJob?.cancel()
        feedRefreshJob = viewModelScope.launch {
            delay(400L)
            refreshFeedPosts()
        }
    }

    private fun subscribeActiveConversation(conversationId: String) {
        if (activeChatIdSubscribed == conversationId && activeChatRealtimeJob?.isActive == true) return
        activeChatRealtimeJob?.cancel()
        activeTypingJob?.cancel()
        activeTypingSession?.close()
        activeTypingSession = null
        activeChatIdSubscribed = conversationId

        val myId = _uiState.value.currentUser.id
        val typingSession = backend.realtimeClient.openBroadcastSession("realtime:chat_typing:$conversationId")
        activeTypingSession = typingSession
        activeTypingJob = viewModelScope.launch {
            typingSession.events.collect { evt ->
                if (evt.event != "typing") return@collect
                val cid = (evt.payload["conversationId"] as? String) ?: conversationId
                val sid = evt.payload["senderId"] as? String ?: return@collect
                val sname = (evt.payload["senderName"] as? String).orEmpty()
                val typing = (evt.payload["isTyping"] as? Boolean) ?: false
                handleIncomingTypingEvent(myId, cid, sid, sname, typing)
            }
        }

        activeChatRealtimeJob = viewModelScope.launch {
            backend.chatService.subscribeConversationEvents(conversationId) {
                loadConversationMessages(conversationId, reset = true)
            }.collect {
                loadConversationMessages(conversationId, reset = true)
            }
        }
    }

    private fun stopAllRealtime() {
        feedRefreshJob?.cancel()
        feedRefreshJob = null
        presenceHeartbeatJob?.cancel()
        presenceHeartbeatJob = null
        typingStopJob?.cancel()
        typingStopJob = null
        typingExpiryJobs.values.forEach { it.cancel() }
        typingExpiryJobs.clear()
        lastTypingConvId = null
        lastTypingSentMs = 0L
        globalRealtimeJobs.forEach { it.cancel() }
        globalRealtimeJobs = emptyList()
        presenceSession?.close()
        presenceSession = null
        activeTypingJob?.cancel()
        activeTypingJob = null
        activeTypingSession?.close()
        activeTypingSession = null
        callInboxSession?.close()
        callInboxSession = null
        tearDownCallMediaAndRoom()
        activeChatRealtimeJob?.cancel()
        activeChatRealtimeJob = null
        activeChatIdSubscribed = null
        _uiState.update { it.copy(typingUsersByConversation = emptyMap()) }
    }

    override fun onCleared() {
        countdownJob?.cancel()
        adminLockoutJob?.cancel()
        stopAllRealtime()
        super.onCleared()
    }

    // --- Super Admin Console ---

    fun initSuperAdminGate() {
        viewModelScope.launch {
            val session = backend.currentSession()
            val curUser = _uiState.value.currentUser
            if (session == null || !_uiState.value.isAuthenticated) {
                _uiState.update { state ->
                    state.copy(
                        superAdmin = SuperAdminUiState(
                            authMode = AdminAuthMode.SIGN_IN_REQUIRED,
                            isGateReady = true,
                            hasAdminAccess = false,
                            accessDeniedReason = "Sign in with the authorized administrator account to access this panel.",
                            activeAccountLabel = ""
                        )
                    )
                }
                return@launch
            }

            val accountEmail = session.email.trim().lowercase()
            val accountUid = session.firebaseUid.ifBlank { curUser.id }
            val accountLabel = session.email.ifBlank {
                curUser.username.takeIf { it.isNotBlank() } ?: curUser.fullName.ifBlank { "Signed-in account" }
            }

            val serverCheck = backend.superAdminService.verifyAccountAdminAccess(accountEmail)
            val differentLocalOwner = backend.localAdminCredentialStore.hasDifferentOwner(accountUid, accountEmail)

            if (!serverCheck.isAuthorized || differentLocalOwner) {
                _uiState.update { state ->
                    state.copy(
                        superAdmin = SuperAdminUiState(
                            authMode = AdminAuthMode.ACCESS_DENIED,
                            isGateReady = true,
                            hasAdminAccess = false,
                            isUnlocked = false,
                            claimedUsernameHint = "",
                            activeAccountLabel = accountLabel,
                            accessDeniedReason = serverCheck.reason
                                ?: "Another account currently controls the Super Admin panel. You do not have access to these controls."
                        )
                    )
                }
                return@launch
            }

            // Authorized owner: bind any legacy unclaimed-owner local vault to this account
            backend.localAdminCredentialStore.bindOwnerIfMissing(accountUid, accountEmail)

            val mode = backend.localAdminCredentialStore.configuredMode()
            val hint = if (mode == AdminAuthMode.CLAIMED_LOCAL) {
                backend.localAdminCredentialStore.getClaimedUsernameHint()
            } else {
                ""
            }
            _uiState.update { state ->
                state.copy(
                    superAdmin = state.superAdmin.copy(
                        authMode = mode,
                        hasAdminAccess = true,
                        accessDeniedReason = null,
                        activeAccountLabel = accountLabel,
                        claimedUsernameHint = hint,
                        isGateReady = true
                    )
                )
            }
            if (_uiState.value.superAdmin.isUnlocked) {
                refreshSuperAdminDashboard()
            }
        }
    }

    fun claimSuperAdmin(username: String, password: String, confirmPassword: String) {
        if (password != confirmPassword) {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(errorMessage = "Passwords do not match.", infoMessage = null))
            }
            return
        }
        val session = backend.currentSession()
        if (session == null || !_uiState.value.isAuthenticated) {
            _uiState.update {
                it.copy(
                    superAdmin = it.superAdmin.copy(
                        authMode = AdminAuthMode.SIGN_IN_REQUIRED,
                        hasAdminAccess = false,
                        isUnlocked = false,
                        errorMessage = "Sign in with the authorized administrator account first."
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(isActionBusy = true, errorMessage = null, infoMessage = null))
            }
            val accountEmail = session.email.trim().lowercase()
            val accountUid = session.firebaseUid.ifBlank { _uiState.value.currentUser.id }

            // Re-verify server & local single-owner authorization before permitting claim
            val serverCheck = backend.superAdminService.verifyAccountAdminAccess(accountEmail)
            val differentLocalOwner = backend.localAdminCredentialStore.hasDifferentOwner(accountUid, accountEmail)
            if (!serverCheck.isAuthorized || differentLocalOwner) {
                _uiState.update {
                    it.copy(
                        superAdmin = SuperAdminUiState(
                            authMode = AdminAuthMode.ACCESS_DENIED,
                            isGateReady = true,
                            hasAdminAccess = false,
                            isUnlocked = false,
                            claimedUsernameHint = "",
                            activeAccountLabel = session.email.ifBlank { _uiState.value.currentUser.fullName },
                            accessDeniedReason = serverCheck.reason
                                ?: "Another account already controls the Super Admin panel."
                        )
                    )
                }
                return@launch
            }

            // Lock single-owner slot on Supabase when migration RPC is present
            val serverClaim = backend.superAdminService.claimServerAdminOwner()
            if (serverClaim.isSuccess && serverClaim.getOrNull() == false) {
                _uiState.update {
                    it.copy(
                        superAdmin = SuperAdminUiState(
                            authMode = AdminAuthMode.ACCESS_DENIED,
                            isGateReady = true,
                            hasAdminAccess = false,
                            isUnlocked = false,
                            claimedUsernameHint = "",
                            activeAccountLabel = session.email.ifBlank { _uiState.value.currentUser.fullName },
                            accessDeniedReason = "Another account has already claimed control of the Super Admin panel."
                        )
                    )
                }
                return@launch
            }

            val result = backend.localAdminCredentialStore.claimCredentials(
                rawUsername = username,
                rawPassword = password,
                ownerUid = accountUid,
                ownerEmail = accountEmail
            )
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        superAdmin = it.superAdmin.copy(
                            authMode = AdminAuthMode.CLAIMED_LOCAL,
                            hasAdminAccess = true,
                            accessDeniedReason = null,
                            claimedUsernameHint = username.trim(),
                            isUnlocked = true,
                            isActionBusy = false,
                            failedAttempts = 0,
                            lockoutRemainingSeconds = 0,
                            infoMessage = "Super Admin account locked to your account and unlocked."
                        )
                    )
                }
                refreshSuperAdminDashboard()
            }.onFailure { err ->
                initSuperAdminGate()
                _uiState.update {
                    it.copy(
                        superAdmin = it.superAdmin.copy(
                            isActionBusy = false,
                            errorMessage = err.message ?: "Could not save Super Admin credentials."
                        )
                    )
                }
            }
        }
    }

    fun unlockSuperAdmin(username: String, password: String) {
        val current = _uiState.value.superAdmin
        if (!current.hasAdminAccess || current.authMode == AdminAuthMode.ACCESS_DENIED || current.authMode == AdminAuthMode.SIGN_IN_REQUIRED) {
            return
        }
        val session = backend.currentSession()
        if (session == null || !_uiState.value.isAuthenticated) {
            initSuperAdminGate()
            return
        }
        if (current.lockoutRemainingSeconds > 0) {
            _uiState.update {
                it.copy(
                    superAdmin = it.superAdmin.copy(
                        errorMessage = "Too many failed attempts. Try again in ${current.lockoutRemainingSeconds}s."
                    )
                )
            }
            return
        }
        if (username.isBlank() || password.isBlank()) {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(errorMessage = "Enter both username and password."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(isActionBusy = true, errorMessage = null, infoMessage = null))
            }
            val accountEmail = session.email.trim().lowercase()
            val accountUid = session.firebaseUid.ifBlank { _uiState.value.currentUser.id }

            val serverCheck = backend.superAdminService.verifyAccountAdminAccess(accountEmail)
            if (!serverCheck.isAuthorized) {
                _uiState.update {
                    it.copy(
                        superAdmin = SuperAdminUiState(
                            authMode = AdminAuthMode.ACCESS_DENIED,
                            isGateReady = true,
                            hasAdminAccess = false,
                            isUnlocked = false,
                            claimedUsernameHint = "",
                            activeAccountLabel = session.email.ifBlank { _uiState.value.currentUser.fullName },
                            accessDeniedReason = serverCheck.reason
                                ?: "You do not have access to the Super Admin panel."
                        )
                    )
                }
                return@launch
            }

            val valid = backend.localAdminCredentialStore.verifyCredentials(
                rawUsername = username,
                rawPassword = password,
                callerUid = accountUid,
                callerEmail = accountEmail
            )
            if (valid) {
                adminLockoutJob?.cancel()
                adminLockoutJob = null
                _uiState.update {
                    it.copy(
                        superAdmin = it.superAdmin.copy(
                            isUnlocked = true,
                            hasAdminAccess = true,
                            isActionBusy = false,
                            failedAttempts = 0,
                            lockoutRemainingSeconds = 0,
                            errorMessage = null
                        )
                    )
                }
                refreshSuperAdminDashboard()
            } else {
                val nextAttempts = _uiState.value.superAdmin.failedAttempts + 1
                if (nextAttempts >= MAX_ADMIN_LOGIN_ATTEMPTS) {
                    _uiState.update {
                        it.copy(
                            superAdmin = it.superAdmin.copy(
                                isActionBusy = false,
                                failedAttempts = 0,
                                lockoutRemainingSeconds = ADMIN_LOCKOUT_SECONDS,
                                errorMessage = "Too many failed attempts. Console locked for ${ADMIN_LOCKOUT_SECONDS}s."
                            )
                        )
                    }
                    startAdminLockoutTicker()
                } else {
                    val remaining = MAX_ADMIN_LOGIN_ATTEMPTS - nextAttempts
                    _uiState.update {
                        it.copy(
                            superAdmin = it.superAdmin.copy(
                                isActionBusy = false,
                                failedAttempts = nextAttempts,
                                errorMessage = "Invalid username or password ($remaining attempt${if (remaining == 1) "" else "s"} left)."
                            )
                        )
                    }
                }
            }
        }
    }

    private fun startAdminLockoutTicker() {
        adminLockoutJob?.cancel()
        adminLockoutJob = viewModelScope.launch {
            while (_uiState.value.superAdmin.lockoutRemainingSeconds > 0) {
                delay(1_000L)
                _uiState.update { state ->
                    val next = (state.superAdmin.lockoutRemainingSeconds - 1).coerceAtLeast(0)
                    state.copy(
                        superAdmin = state.superAdmin.copy(
                            lockoutRemainingSeconds = next,
                            errorMessage = if (next == 0) null else state.superAdmin.errorMessage
                        )
                    )
                }
            }
        }
    }

    fun lockSuperAdmin() {
        _uiState.update { state ->
            state.copy(
                superAdmin = state.superAdmin.copy(
                    isUnlocked = false,
                    isLoading = false,
                    isActionBusy = false,
                    errorMessage = null,
                    infoMessage = null
                )
            )
        }
    }

    fun updateSuperAdminCredentials(
        currentPassword: String,
        newUsername: String,
        newPassword: String,
        confirmNewPassword: String
    ) {
        if (!_uiState.value.superAdmin.isUnlocked) return
        if (newPassword != confirmNewPassword) {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(errorMessage = "New passwords do not match.", infoMessage = null))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(isActionBusy = true, errorMessage = null, infoMessage = null))
            }
            val result = backend.localAdminCredentialStore.updateCredentials(
                currentPassword = currentPassword,
                newRawUsername = newUsername,
                newRawPassword = newPassword
            )
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        superAdmin = it.superAdmin.copy(
                            isActionBusy = false,
                            claimedUsernameHint = newUsername.trim(),
                            infoMessage = "Super Admin credentials updated."
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        superAdmin = it.superAdmin.copy(
                            isActionBusy = false,
                            errorMessage = err.message ?: "Could not update credentials."
                        )
                    )
                }
            }
        }
    }

    private var lastDirectLiveSnapshot: AdminDashboardSnapshot? = null

    fun adminConnectFirebaseAccount(email: String, password: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(errorMessage = "Enter your LoyalChat email and password."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(isActionBusy = true, errorMessage = null, infoMessage = null))
            }
            val result = backend.authService.signInWithEmail(cleanEmail, password)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        superAdmin = it.superAdmin.copy(
                            isActionBusy = false,
                            infoMessage = "Verifying administrator permissions..."
                        )
                    )
                }
                initSuperAdminGate()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        superAdmin = it.superAdmin.copy(
                            isActionBusy = false,
                            errorMessage = userFacingMessage(err)
                        )
                    )
                }
            }
        }
    }

    fun refreshSuperAdminDashboard(userSearch: String = "") {
        val sa = _uiState.value.superAdmin
        if (!sa.isUnlocked || !sa.hasAdminAccess) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(isLoading = true, errorMessage = null))
            }
            if (!BackendConfig.isSupabaseConfigured) {
                lastDirectLiveSnapshot = null
                applyLocalAdminSnapshot(liveSnapshot = null, isCloudConnected = false)
                return@launch
            }
            if (!_uiState.value.isAuthenticated) {
                lastDirectLiveSnapshot = null
                applyLocalAdminSnapshot(liveSnapshot = null, isCloudConnected = false)
                return@launch
            }

            // Ensure posts feed is also hydrated for the Content → Posts tab
            val myId = _uiState.value.currentUser.id
            if (myId.isNotBlank() && _uiState.value.newsPosts.isEmpty()) {
                runCatching {
                    backend.postService.fetchFeedPosts(
                        currentProfileId = myId,
                        category = NewsCategoryTab.FOR_YOU,
                        limit = 50,
                        offset = 0
                    )
                }.onSuccess { fetchedPosts ->
                    _uiState.update { it.copy(newsPosts = fetchedPosts) }
                }
            }

            val result = backend.superAdminService.fetchDashboardSnapshot(userSearch)
            result.onSuccess { snapshot ->
                if (snapshot.migrationRequired) {
                    val direct = backend.superAdminService
                        .fetchDirectLiveSnapshot(userSearch = userSearch, requireAuth = true)
                        .getOrNull()
                    lastDirectLiveSnapshot = direct
                    applyLocalAdminSnapshot(liveSnapshot = direct, isCloudConnected = direct != null)
                } else {
                    lastDirectLiveSnapshot = null
                    _uiState.update { state ->
                        state.copy(
                            superAdmin = state.superAdmin.copy(
                                isLoading = false,
                                isActionBusy = false,
                                migrationRequired = false,
                                isCloudConnected = true,
                                overview = snapshot.overview,
                                users = snapshot.users,
                                groups = snapshot.groups,
                                reports = snapshot.reports,
                                appSettings = snapshot.appSettings,
                                auditLogs = snapshot.auditLogs
                            )
                        )
                    }
                }
            }.onFailure { err ->
                val direct = backend.superAdminService
                    .fetchDirectLiveSnapshot(userSearch = userSearch, requireAuth = true)
                    .getOrNull()
                if (direct != null) {
                    lastDirectLiveSnapshot = direct
                    applyLocalAdminSnapshot(liveSnapshot = direct, isCloudConnected = true)
                } else if (SuperAdminService.isMissingMigrationError(err)) {
                    applyLocalAdminSnapshot(liveSnapshot = null, isCloudConnected = false)
                } else {
                    _uiState.update { state ->
                        state.copy(
                            superAdmin = state.superAdmin.copy(
                                isLoading = false,
                                isActionBusy = false,
                                errorMessage = userFacingMessage(err)
                            )
                        )
                    }
                }
            }
        }
    }

    private suspend fun applyLocalAdminSnapshot(
        localOverride: LocalAdminState? = null,
        liveSnapshot: AdminDashboardSnapshot? = lastDirectLiveSnapshot,
        isCloudConnected: Boolean = liveSnapshot != null && _uiState.value.isAuthenticated
    ) {
        val local = localOverride ?: backend.localAdminStateStore.load()
        val state = _uiState.value

        // Merge direct Supabase public_profiles + in-memory profiles (deduplicated by id)
        val mergedUsersById = linkedMapOf<String, AdminUserRecord>()
        if (state.currentUser.id.isNotBlank()) {
            val me = state.currentUser
            mergedUsersById[me.id] = AdminUserRecord(
                id = me.id,
                fullName = me.fullName.ifBlank { me.username.ifBlank { "You" } },
                username = me.username,
                contact = me.phone.ifBlank { me.location },
                avatarUrl = me.avatarUrl.orEmpty(),
                isActive = true,
                isOnline = me.isOnline,
                isVerified = me.isVerified,
                appRole = "super_admin",
                createdAt = ""
            )
        }
        liveSnapshot?.users.orEmpty().forEach { u ->
            if (u.id.isNotBlank()) {
                val existing = mergedUsersById[u.id]
                mergedUsersById[u.id] = if (existing != null) {
                    u.copy(
                        contact = existing.contact.ifBlank { u.contact },
                        appRole = existing.appRole
                    )
                } else {
                    u
                }
            }
        }
        state.users.forEach { u ->
            if (u.id.isNotBlank() && u.id !in mergedUsersById) {
                mergedUsersById[u.id] = AdminUserRecord(
                    id = u.id,
                    fullName = u.fullName.ifBlank { u.username.ifBlank { "User" } },
                    username = u.username,
                    contact = u.phone.ifBlank { u.location },
                    avatarUrl = u.avatarUrl.orEmpty(),
                    isActive = true,
                    isOnline = u.isOnline,
                    isVerified = u.isVerified,
                    appRole = "user",
                    createdAt = ""
                )
            }
        }

        val mappedUsers = mergedUsersById.values.map { u ->
            val isActive = u.id !in local.suspendedUserIds
            val isVerified = local.verifiedOverrides[u.id] ?: u.isVerified
            val role = local.roleOverrides[u.id] ?: u.appRole
            u.copy(
                isActive = isActive,
                isOnline = if (isActive) u.isOnline else false,
                isVerified = isVerified,
                appRole = role
            )
        }

        val visiblePosts = state.newsPosts
            .filterNot { it.id in local.deletedPostIds }
            .map { p ->
                val trend = local.trendingOverrides[p.id]
                if (trend != null) p.copy(isTrending = trend) else p
            }

        val visibleConversations = state.conversations.filterNot { conv ->
            conv.isGroup && (conv.id in local.deletedGroupIds || (conv.groupId != null && conv.groupId in local.deletedGroupIds))
        }

        val visibleGroups = buildList {
            liveSnapshot?.groups.orEmpty()
                .filterNot { it.id in local.deletedGroupIds || it.conversationId in local.deletedGroupIds }
                .forEach { add(it) }
            visibleConversations.filter { it.isGroup }.forEach { conv ->
                val gid = conv.groupId ?: conv.id
                if (none { it.id == gid || it.conversationId == conv.id }) {
                    add(
                        AdminGroupRecord(
                            id = gid,
                            conversationId = conv.id,
                            name = conv.title,
                            description = conv.groupDescription.ifBlank { conv.subtitle },
                            avatarUrl = conv.avatarUrl.orEmpty(),
                            privacy = "private",
                            createdAt = conv.timestamp
                        )
                    )
                }
            }
        }

        val mappedReports = liveSnapshot?.reports.orEmpty().map { r ->
            val statusOverride = local.reportStatusOverrides[r.id]
            if (statusOverride != null) r.copy(status = statusOverride) else r
        }

        val totalPostsCount = maxOf(
            visiblePosts.size,
            ((liveSnapshot?.overview?.totalPosts ?: 0) - local.deletedPostIds.size).coerceAtLeast(0)
        )
        val totalLoadedMessages = maxOf(
            state.messagesByConversation.values.sumOf { it.size },
            liveSnapshot?.overview?.totalMessages ?: 0
        )
        val totalLoadedComments = maxOf(
            state.commentsByPostId.values.sumOf { it.size }.coerceAtLeast(state.comments.size),
            liveSnapshot?.overview?.totalComments ?: 0
        )
        val totalCallsCount = maxOf(
            state.callHistory.size,
            liveSnapshot?.overview?.totalCalls ?: 0
        )

        val stats = AdminOverviewStats(
            totalUsers = mappedUsers.size,
            onlineUsers = mappedUsers.count { it.isOnline },
            verifiedUsers = mappedUsers.count { it.isVerified },
            suspendedUsers = mappedUsers.count { !it.isActive },
            totalPosts = totalPostsCount,
            totalComments = totalLoadedComments,
            totalMessages = totalLoadedMessages,
            totalGroups = visibleGroups.size,
            totalCalls = totalCallsCount,
            pendingReports = mappedReports.count { it.status == "pending" || it.status == "reviewing" },
            totalReports = mappedReports.size
        )

        _uiState.update { prev ->
            prev.copy(
                newsPosts = visiblePosts,
                conversations = visibleConversations,
                superAdmin = prev.superAdmin.copy(
                    isLoading = false,
                    isActionBusy = false,
                    migrationRequired = true,
                    isCloudConnected = isCloudConnected,
                    overview = stats,
                    users = mappedUsers,
                    groups = visibleGroups,
                    reports = mappedReports,
                    appSettings = local.appSettings,
                    auditLogs = local.auditLogs
                )
            )
        }
    }

    private fun currentAdminActorLabel(): String {
        val state = _uiState.value
        return state.superAdmin.claimedUsernameHint.ifBlank {
            state.currentUser.fullName.ifBlank { "Super Admin" }
        }
    }

    private fun runLocalAdminUpdate(
        successMessage: String,
        action: String,
        targetType: String,
        targetId: String = "",
        details: String = "",
        transform: (LocalAdminState) -> LocalAdminState
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(isActionBusy = true, errorMessage = null, infoMessage = null))
            }
            val updated = backend.localAdminStateStore.update { current ->
                val mutated = transform(current)
                val logEntry = backend.localAdminStateStore.newLog(
                    actorLabel = currentAdminActorLabel(),
                    action = action,
                    targetType = targetType,
                    targetId = targetId,
                    details = details
                )
                mutated.copy(auditLogs = listOf(logEntry) + mutated.auditLogs)
            }
            applyLocalAdminSnapshot(updated)
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(infoMessage = successMessage))
            }
        }
    }

    private fun runSuperAdminAction(
        successMessage: String,
        refreshFeedAfter: Boolean = false,
        refreshChatsAfter: Boolean = false,
        localFallback: (() -> Unit)? = null,
        block: suspend () -> Result<Any?>
    ) {
        if (!_uiState.value.superAdmin.isUnlocked) return
        if (_uiState.value.superAdmin.migrationRequired && localFallback != null) {
            localFallback()
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(isActionBusy = true, errorMessage = null, infoMessage = null))
            }
            block().onSuccess {
                _uiState.update {
                    it.copy(superAdmin = it.superAdmin.copy(isActionBusy = false, infoMessage = successMessage))
                }
                refreshSuperAdminDashboard()
                if (refreshFeedAfter) refreshFeedPosts()
                if (refreshChatsAfter) {
                    val myId = _uiState.value.currentUser.id
                    if (myId.isNotBlank()) {
                        runCatching { backend.chatService.fetchMyConversations(myId) }
                            .onSuccess { convs -> _uiState.update { it.copy(conversations = convs) } }
                    }
                }
            }.onFailure { err ->
                if (SuperAdminService.isMissingMigrationError(err) && localFallback != null) {
                    localFallback()
                } else {
                    _uiState.update {
                        it.copy(
                            superAdmin = it.superAdmin.copy(
                                isActionBusy = false,
                                errorMessage = userFacingMessage(err)
                            )
                        )
                    }
                }
            }
        }
    }

    fun adminToggleUserStatus(userId: String, isActive: Boolean) {
        val label = if (isActive) "User reactivated." else "User suspended."
        runSuperAdminAction(
            successMessage = label,
            localFallback = {
                runLocalAdminUpdate(
                    successMessage = "$label (saved locally)",
                    action = if (isActive) "REACTIVATE_USER" else "SUSPEND_USER",
                    targetType = "profile",
                    targetId = userId,
                    details = if (isActive) "Reactivated user locally" else "Suspended user locally"
                ) { s ->
                    val nextSet = if (isActive) s.suspendedUserIds - userId else s.suspendedUserIds + userId
                    s.copy(suspendedUserIds = nextSet)
                }
            }
        ) {
            backend.superAdminService.setUserStatus(userId, isActive)
        }
    }

    fun adminToggleUserVerified(userId: String, isVerified: Boolean) {
        val label = if (isVerified) "Verified badge granted." else "Verified badge removed."
        runSuperAdminAction(
            successMessage = label,
            localFallback = {
                runLocalAdminUpdate(
                    successMessage = "$label (saved locally)",
                    action = if (isVerified) "VERIFY_USER" else "UNVERIFY_USER",
                    targetType = "profile",
                    targetId = userId,
                    details = if (isVerified) "Granted verified badge" else "Removed verified badge"
                ) { s ->
                    s.copy(verifiedOverrides = s.verifiedOverrides + (userId to isVerified))
                }
            }
        ) {
            backend.superAdminService.setUserVerified(userId, isVerified)
        }
    }

    fun adminSetUserRole(userId: String, role: String) {
        runSuperAdminAction(
            successMessage = "Role updated to $role.",
            localFallback = {
                runLocalAdminUpdate(
                    successMessage = "Role updated to $role (saved locally).",
                    action = "SET_USER_ROLE",
                    targetType = "profile",
                    targetId = userId,
                    details = "Role set to $role"
                ) { s ->
                    s.copy(roleOverrides = s.roleOverrides + (userId to role))
                }
            }
        ) {
            backend.superAdminService.setUserRole(userId, role)
        }
    }

    fun adminPurgeUserContent(userId: String) {
        if (!_uiState.value.superAdmin.isUnlocked) return
        if (_uiState.value.superAdmin.migrationRequired) {
            val matchingPostIds = _uiState.value.newsPosts.filter { it.authorId == userId }.map { it.id }.toSet()
            runLocalAdminUpdate(
                successMessage = "Removed ${matchingPostIds.size} post(s) locally.",
                action = "PURGE_USER_CONTENT",
                targetType = "profile",
                targetId = userId,
                details = "Removed ${matchingPostIds.size} post(s)"
            ) { s ->
                s.copy(deletedPostIds = s.deletedPostIds + matchingPostIds)
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(isActionBusy = true, errorMessage = null, infoMessage = null))
            }
            backend.superAdminService.purgeUserContent(userId).onSuccess { count ->
                _uiState.update {
                    it.copy(
                        superAdmin = it.superAdmin.copy(
                            isActionBusy = false,
                            infoMessage = "Removed $count post(s) and comment(s)."
                        )
                    )
                }
                refreshSuperAdminDashboard()
                refreshFeedPosts()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        superAdmin = it.superAdmin.copy(
                            isActionBusy = false,
                            errorMessage = userFacingMessage(err)
                        )
                    )
                }
            }
        }
    }

    fun adminDeletePost(postId: String) {
        runSuperAdminAction(
            successMessage = "Post removed.",
            refreshFeedAfter = true,
            localFallback = {
                viewModelScope.launch {
                    val syncedCloud = if (_uiState.value.isAuthenticated) {
                        backend.superAdminService.tryDirectDeletePost(postId)
                    } else false
                    runLocalAdminUpdate(
                        successMessage = if (syncedCloud) "Post deleted from database." else "Post hidden locally.",
                        action = "DELETE_POST",
                        targetType = "post",
                        targetId = postId,
                        details = if (syncedCloud) "Deleted on Supabase" else "Hidden from feed locally"
                    ) { s ->
                        s.copy(deletedPostIds = s.deletedPostIds + postId)
                    }
                }
            }
        ) {
            backend.superAdminService.deletePost(postId)
        }
    }

    fun adminTogglePostTrending(postId: String, isTrending: Boolean) {
        val label = if (isTrending) "Post featured in Trending." else "Post removed from Trending."
        runSuperAdminAction(
            successMessage = label,
            refreshFeedAfter = true,
            localFallback = {
                viewModelScope.launch {
                    val syncedCloud = if (_uiState.value.isAuthenticated) {
                        backend.superAdminService.tryDirectTogglePostTrending(postId, isTrending)
                    } else false
                    runLocalAdminUpdate(
                        successMessage = if (syncedCloud) "$label (synced)" else "$label (saved locally)",
                        action = if (isTrending) "FEATURE_POST" else "UNFEATURE_POST",
                        targetType = "post",
                        targetId = postId,
                        details = if (isTrending) "Marked trending" else "Removed from trending"
                    ) { s ->
                        s.copy(trendingOverrides = s.trendingOverrides + (postId to isTrending))
                    }
                }
            }
        ) {
            backend.superAdminService.togglePostTrending(postId, isTrending)
        }
    }

    fun adminDeleteGroup(groupId: String) {
        runSuperAdminAction(
            successMessage = "Group deleted.",
            refreshChatsAfter = true,
            localFallback = {
                viewModelScope.launch {
                    val syncedCloud = if (_uiState.value.isAuthenticated) {
                        backend.superAdminService.tryDirectDeleteGroup(groupId)
                    } else false
                    runLocalAdminUpdate(
                        successMessage = if (syncedCloud) "Group deleted from database." else "Group removed locally.",
                        action = "DELETE_GROUP",
                        targetType = "group",
                        targetId = groupId,
                        details = if (syncedCloud) "Deleted on Supabase" else "Removed locally"
                    ) { s ->
                        s.copy(deletedGroupIds = s.deletedGroupIds + groupId)
                    }
                }
            }
        ) {
            backend.superAdminService.deleteGroup(groupId)
        }
    }

    fun adminUpdateReportStatus(reportId: String, status: String) {
        runSuperAdminAction(
            successMessage = "Report marked as $status.",
            localFallback = {
                runLocalAdminUpdate(
                    successMessage = "Report marked as $status (saved locally).",
                    action = "UPDATE_REPORT",
                    targetType = "report",
                    targetId = reportId,
                    details = "Status set to $status"
                ) { s ->
                    s.copy(reportStatusOverrides = s.reportStatusOverrides + (reportId to status))
                }
            }
        ) {
            backend.superAdminService.updateReportStatus(reportId, status)
        }
    }

    fun adminSendBroadcast(title: String, body: String) {
        if (!_uiState.value.superAdmin.isUnlocked) return
        if (title.isBlank() || body.isBlank()) {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(errorMessage = "Enter both a title and announcement message."))
            }
            return
        }
        if (_uiState.value.superAdmin.migrationRequired) {
            val cleanTitle = title.trim()
            val cleanBody = body.trim()
            val notif = AppNotification(
                id = "local_broadcast_${UUID.randomUUID()}",
                userId = _uiState.value.currentUser.id.ifBlank { "local" },
                actorName = cleanTitle,
                message = cleanBody,
                timestamp = "Just now",
                type = NotificationType.OFFICIAL,
                isRead = false
            )
            _uiState.update { prev ->
                prev.copy(notifications = listOf(notif) + prev.notifications)
            }
            runLocalAdminUpdate(
                successMessage = "Announcement posted to notifications (saved locally).",
                action = "BROADCAST_ANNOUNCEMENT",
                targetType = "system",
                details = "\"$cleanTitle\" — $cleanBody"
            ) { it }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(superAdmin = it.superAdmin.copy(isActionBusy = true, errorMessage = null, infoMessage = null))
            }
            backend.superAdminService.sendBroadcast(title, body).onSuccess { count ->
                _uiState.update {
                    it.copy(
                        superAdmin = it.superAdmin.copy(
                            isActionBusy = false,
                            infoMessage = "Announcement delivered to $count active user(s)."
                        )
                    )
                }
                refreshSuperAdminDashboard()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        superAdmin = it.superAdmin.copy(
                            isActionBusy = false,
                            errorMessage = userFacingMessage(err)
                        )
                    )
                }
            }
        }
    }

    fun adminSaveAppSettings(settings: AdminAppSettings) {
        runSuperAdminAction(
            successMessage = "Global app controls saved.",
            localFallback = {
                runLocalAdminUpdate(
                    successMessage = "App controls saved locally.",
                    action = "UPDATE_APP_SETTINGS",
                    targetType = "system",
                    details = "maintenance=${settings.maintenanceMode}, reg=${settings.allowRegistrations}, media=${settings.allowMediaUploads}, calls=${settings.allowCalls}"
                ) { s ->
                    s.copy(appSettings = settings)
                }
            }
        ) {
            backend.superAdminService.updateAppSettings(settings)
        }
    }

    fun clearSuperAdminMessages() {
        _uiState.update {
            it.copy(superAdmin = it.superAdmin.copy(errorMessage = null, infoMessage = null))
        }
    }

    private fun currentFirebaseUidOrThrow(): String =
        backend.currentSession()?.firebaseUid?.takeIf { it.isNotBlank() }
            ?: hydratedUid?.takeIf { it.isNotBlank() }
            ?: throw BackendException.UnauthorizedException("Please sign in again to upload media.")

    private fun isValidUuid(value: String): Boolean =
        runCatching { UUID.fromString(value); true }.getOrDefault(false)

    private fun userFacingMessage(t: Throwable): String =
        (t as? BackendException)?.message ?: t.localizedMessage ?: "An unexpected error occurred."

    companion object {
        private const val MAX_ADMIN_LOGIN_ATTEMPTS = 5
        private const val ADMIN_LOCKOUT_SECONDS = 30
    }
}
