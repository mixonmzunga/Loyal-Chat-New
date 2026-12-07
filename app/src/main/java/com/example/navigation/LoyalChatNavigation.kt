package com.example.navigation

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.model.CallType
import com.example.notifications.LoyalChatNotificationManager
import com.example.notifications.NotificationIntentBus
import com.example.notifications.PendingAppNotificationAction
import com.example.state.AuthNavigationTarget
import com.example.state.LoyalChatUiState
import com.example.state.LoyalChatViewModel
import com.example.ui.components.LoyalChatBottomBar
import com.example.ui.components.LoyalChatNavRail
import com.example.ui.components.MainTab
import com.example.ui.screens.AboutLoyalChatScreen
import com.example.ui.screens.AccountInfoScreen
import com.example.ui.screens.ActiveCallOverlay
import com.example.ui.screens.AppearanceSettingsScreen
import com.example.ui.screens.CallHistoryScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.CompleteProfileScreen
import com.example.ui.screens.ContactDetailsScreen
import com.example.ui.screens.CreateGroupScreen
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.EditProfileScreen
import com.example.ui.screens.EmailAuthScreen
import com.example.ui.screens.FollowersFollowingScreen
import com.example.ui.screens.GroupInfoScreen
import com.example.ui.screens.GroupMembersScreen
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IndividualOrGroupChatScreen
import com.example.ui.screens.LegalDocumentScreen
import com.example.ui.screens.MediaGalleryScreen
import com.example.ui.screens.NewChatScreen
import com.example.ui.screens.NewsFeedScreen
import com.example.ui.screens.NotificationSettingsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PhoneVerificationScreen
import com.example.ui.screens.PostDetailsOrCommentsScreen
import com.example.ui.screens.PrivacySettingsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SavedPostsScreen
import com.example.ui.screens.SearchDiscoverScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.SignUpScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SuperAdminScreen
import com.example.ui.screens.TrendingNewsScreen
import com.example.ui.screens.UserProfilePreviewScreen
import com.example.ui.theme.LoyalChatAppBackground
import com.example.ui.theme.LoyalChatTheme
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite

object LoyalChatRoutes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val SIGNUP = "signup"
    const val VERIFY = "verify"
    const val SIGNIN = "signin"
    const val COMPLETE_PROFILE = "complete_profile"
    const val MAIN = "main"
    const val CHAT = "chat/{conversationId}"
    const val NEW_CHAT = "new_chat"
    const val CREATE_GROUP = "create_group"
    const val CONTACT_DETAILS = "contact_details/{userId}"
    const val GROUP_INFO = "group_info/{conversationId}"
    const val GROUP_MEMBERS = "group_members/{conversationId}"
    const val CALL_HISTORY = "call_history"
    const val CREATE_POST = "create_post"
    const val POST_DETAILS = "post_details/{postId}"
    const val POST_COMMENTS = "post_comments/{postId}"
    const val TRENDING_NEWS = "trending_news"
    const val EDIT_PROFILE = "edit_profile"
    const val USER_PROFILE = "user_profile/{userId}"
    const val FOLLOWERS = "followers/{initialTab}"
    const val SAVED_POSTS = "saved_posts"
    const val MEDIA_GALLERY = "media_gallery/{title}"
    const val NOTIFICATIONS = "notifications"
    const val SEARCH_DISCOVER = "search_discover"
    const val SETTINGS = "settings"
    const val ACCOUNT_INFO = "account_info"
    const val PRIVACY_SETTINGS = "privacy_settings"
    const val NOTIFICATION_SETTINGS = "notification_settings"
    const val APPEARANCE_SETTINGS = "appearance_settings"
    const val HELP_SUPPORT = "help_support"
    const val ABOUT_LOYALCHAT = "about_loyalchat"
    const val TERMS_OF_SERVICE = "terms_of_service"
    const val PRIVACY_POLICY = "privacy_policy"
    const val SUPER_ADMIN = "super_admin"

    fun chat(conversationId: String) = "chat/$conversationId"
    fun contactDetails(userId: String) = "contact_details/$userId"
    fun groupInfo(conversationId: String) = "group_info/$conversationId"
    fun groupMembers(conversationId: String) = "group_members/$conversationId"
    fun postDetails(postId: String) = "post_details/$postId"
    fun postComments(postId: String) = "post_comments/$postId"
    fun userProfile(userId: String) = "user_profile/$userId"
    fun followers(initialTab: Int) = "followers/$initialTab"
    fun mediaGallery(title: String) = "media_gallery/$title"
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun LoyalChatApp(
    viewModel: LoyalChatViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val remoteVideoFrame by viewModel.remoteCallVideoFrame.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentMainTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var splashAnimationFinished by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val pendingNotifAction by NotificationIntentBus.pendingAction.collectAsStateWithLifecycle()
    var showAlertSetupPrompt by rememberSaveable { mutableStateOf(false) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, state.isAuthenticated, state.currentUser.id) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> viewModel.onAppForegrounded()
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.isAuthenticated, state.needsProfileCompletion, state.isLoadingInitial, currentRoute) {
        if (state.isAuthenticated &&
            !state.needsProfileCompletion &&
            !state.isLoadingInitial &&
            currentRoute == LoyalChatRoutes.MAIN &&
            !com.example.notifications.NotificationPrefsCache.hasCompletedAlertSetupPrompt(context)
        ) {
            val needsNotif = !LoyalChatNotificationManager.hasNotificationPermission(context)
            val needsFullScreen = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                !LoyalChatNotificationManager.canUseFullScreenIntent(context)
            val needsBattery = !LoyalChatNotificationManager.isBatteryUnrestricted(context)
            if (needsNotif || needsFullScreen || needsBattery) {
                kotlinx.coroutines.delay(500L)
                showAlertSetupPrompt = true
            } else {
                com.example.notifications.NotificationPrefsCache.markAlertSetupPromptShown(context)
            }
        }
    }

    LaunchedEffect(pendingNotifAction, state.isAuthenticated, state.currentUser.id) {
        val action = pendingNotifAction ?: return@LaunchedEffect
        when (action) {
            is PendingAppNotificationAction.DeclineCall -> {
                viewModel.declineIncomingCallFromNotification(action.callId, action.roomTopic)
                NotificationIntentBus.consume()
            }
            is PendingAppNotificationAction.IncomingCall -> {
                if (state.isAuthenticated) {
                    viewModel.handleIncomingCallFromNotification(action.payload, action.autoAccept)
                    NotificationIntentBus.consume()
                }
            }
            is PendingAppNotificationAction.OpenChat -> {
                if (state.isAuthenticated && state.currentUser.id.isNotBlank()) {
                    navController.navigate(LoyalChatRoutes.chat(action.conversationId)) {
                        launchSingleTop = true
                    }
                    NotificationIntentBus.consume()
                }
            }
            is PendingAppNotificationAction.OpenPost -> {
                if (state.isAuthenticated && state.currentUser.id.isNotBlank()) {
                    navController.navigate(LoyalChatRoutes.postDetails(action.postId)) {
                        launchSingleTop = true
                    }
                    NotificationIntentBus.consume()
                }
            }
            PendingAppNotificationAction.OpenNotifications -> {
                if (state.isAuthenticated && state.currentUser.id.isNotBlank()) {
                    navController.navigate(LoyalChatRoutes.NOTIFICATIONS) {
                        launchSingleTop = true
                    }
                    NotificationIntentBus.consume()
                }
            }
        }
    }

    LaunchedEffect(state.statusBannerMessage) {
        val msg = state.statusBannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    LaunchedEffect(splashAnimationFinished, state.isAuthChecking, currentRoute) {
        if (currentRoute == LoyalChatRoutes.SPLASH && splashAnimationFinished && !state.isAuthChecking) {
            val destination = when {
                state.isAuthenticated && state.needsProfileCompletion -> LoyalChatRoutes.COMPLETE_PROFILE
                state.isAuthenticated -> LoyalChatRoutes.MAIN
                else -> LoyalChatRoutes.ONBOARDING
            }
            navController.navigate(destination) {
                popUpTo(LoyalChatRoutes.SPLASH) { inclusive = true }
            }
        }
    }

    LaunchedEffect(state.authNavTarget) {
        when (state.authNavTarget) {
            AuthNavigationTarget.VERIFY_CODE -> {
                if (currentRoute != LoyalChatRoutes.VERIFY) {
                    navController.navigate(LoyalChatRoutes.VERIFY)
                }
                viewModel.consumeAuthNavigation()
            }
            AuthNavigationTarget.COMPLETE_PROFILE -> {
                navController.navigate(LoyalChatRoutes.COMPLETE_PROFILE) {
                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                }
                viewModel.consumeAuthNavigation()
            }
            AuthNavigationTarget.MAIN -> {
                if (currentRoute != LoyalChatRoutes.SUPER_ADMIN) {
                    currentMainTab = MainTab.HOME
                    navController.navigate(LoyalChatRoutes.MAIN) {
                        popUpTo(navController.graph.startDestinationId) { inclusive = true }
                    }
                }
                viewModel.consumeAuthNavigation()
            }
            AuthNavigationTarget.NONE -> Unit
        }
    }

    LaunchedEffect(state.isAuthChecking, state.isAuthenticated, state.needsProfileCompletion, currentRoute) {
        val publicRoutes = setOf(
            LoyalChatRoutes.SPLASH,
            LoyalChatRoutes.ONBOARDING,
            LoyalChatRoutes.SIGNUP,
            LoyalChatRoutes.VERIFY,
            LoyalChatRoutes.SIGNIN,
            LoyalChatRoutes.TERMS_OF_SERVICE,
            LoyalChatRoutes.PRIVACY_POLICY,
            LoyalChatRoutes.SUPER_ADMIN
        )
        if (!state.isAuthChecking && currentRoute != null && currentRoute !in publicRoutes) {
            if (!state.isAuthenticated) {
                navController.navigate(LoyalChatRoutes.SIGNIN) {
                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                }
            } else if (state.needsProfileCompletion && currentRoute != LoyalChatRoutes.COMPLETE_PROFILE) {
                navController.navigate(LoyalChatRoutes.COMPLETE_PROFILE) {
                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                }
            }
        }
    }

    LoyalChatTheme(darkTheme = state.appearancePrefs.darkMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = LoyalChatRoutes.SPLASH
            ) {
                composable(LoyalChatRoutes.SPLASH) {
                    SplashScreen(
                        onFinished = {
                            splashAnimationFinished = true
                        }
                    )
                }

                composable(LoyalChatRoutes.ONBOARDING) {
                    OnboardingScreen(
                        onComplete = {
                            navController.navigate(LoyalChatRoutes.SIGNUP) {
                                popUpTo(LoyalChatRoutes.ONBOARDING) { inclusive = true }
                            }
                        },
                        onSignInClick = {
                            navController.navigate(LoyalChatRoutes.SIGNIN)
                        }
                    )
                }

                composable(LoyalChatRoutes.SIGNUP) {
                    EmailAuthScreen(
                        initialIsRegister = true,
                        fullName = state.authFullName,
                        email = state.authEmail,
                        password = state.authPassword,
                        isBusy = state.isAuthBusy,
                        isSyncingWorkspace = state.isAuthenticated && state.isLoadingInitial,
                        errorMessage = state.authErrorMessage,
                        infoMessage = state.authInfoMessage,
                        onFullNameChange = viewModel::updateAuthFullName,
                        onEmailChange = viewModel::updateAuthEmail,
                        onPasswordChange = viewModel::updateAuthPassword,
                        onSignInClick = viewModel::signInWithEmail,
                        onRegisterClick = viewModel::signUpWithEmail,
                        onGoogleSignInClick = {
                            if (activity != null) {
                                viewModel.signInWithGoogle(activity)
                            } else {
                                viewModel.showBanner("Unable to launch Google Sign-In on this screen.")
                            }
                        },
                        onForgotPasswordSubmit = viewModel::sendPasswordResetEmail,
                        onClearMessages = viewModel::clearAuthMessages,
                        onOpenTerms = { navController.navigate(LoyalChatRoutes.TERMS_OF_SERVICE) },
                        onOpenPrivacy = { navController.navigate(LoyalChatRoutes.PRIVACY_POLICY) },
                        onOpenSuperAdmin = { navController.navigate(LoyalChatRoutes.SUPER_ADMIN) }
                    )
                }

                composable(LoyalChatRoutes.VERIFY) {
                    PhoneVerificationScreen(
                        dialCode = state.selectedCountry.dialCode,
                        phoneNumber = state.authPhoneNumber,
                        verificationState = state.verificationState,
                        onVerifyClick = { otpCode ->
                            viewModel.verifyOtpCode(otpCode)
                        },
                        onResendClick = {
                            if (activity != null) {
                                viewModel.startPhoneAuth(
                                    activity = activity,
                                    isSignUp = state.verificationState.isSignUp,
                                    isResend = true
                                )
                            }
                        },
                        onChangePhoneClick = {
                            viewModel.clearVerificationError()
                            navController.popBackStack()
                        },
                        onClearError = viewModel::clearVerificationError,
                        isSyncingWorkspace = state.isLoadingInitial
                    )
                }

                composable(LoyalChatRoutes.SIGNIN) {
                    EmailAuthScreen(
                        initialIsRegister = false,
                        fullName = state.authFullName,
                        email = state.authEmail,
                        password = state.authPassword,
                        isBusy = state.isAuthBusy,
                        isSyncingWorkspace = state.isAuthenticated && state.isLoadingInitial,
                        errorMessage = state.authErrorMessage,
                        infoMessage = state.authInfoMessage,
                        onFullNameChange = viewModel::updateAuthFullName,
                        onEmailChange = viewModel::updateAuthEmail,
                        onPasswordChange = viewModel::updateAuthPassword,
                        onSignInClick = viewModel::signInWithEmail,
                        onRegisterClick = viewModel::signUpWithEmail,
                        onGoogleSignInClick = {
                            if (activity != null) {
                                viewModel.signInWithGoogle(activity)
                            } else {
                                viewModel.showBanner("Unable to launch Google Sign-In on this screen.")
                            }
                        },
                        onForgotPasswordSubmit = viewModel::sendPasswordResetEmail,
                        onClearMessages = viewModel::clearAuthMessages,
                        onOpenTerms = { navController.navigate(LoyalChatRoutes.TERMS_OF_SERVICE) },
                        onOpenPrivacy = { navController.navigate(LoyalChatRoutes.PRIVACY_POLICY) },
                        onOpenSuperAdmin = { navController.navigate(LoyalChatRoutes.SUPER_ADMIN) }
                    )
                }

                composable(LoyalChatRoutes.COMPLETE_PROFILE) {
                    CompleteProfileScreen(
                        initialFullName = state.verificationState.fullNameForSignUp.ifBlank { state.authFullName },
                        phoneE164 = state.authEmail.ifBlank {
                            state.verificationState.phoneE164.ifBlank { state.currentUser.phone }
                        },
                        isSaving = state.isProfileSaving,
                        isUsernameAvailable = state.isUsernameAvailable,
                        onUsernameChangeCheck = viewModel::checkUsernameAvailability,
                        onSaveProfile = viewModel::completeProfileSetup
                    )
                }

                composable(LoyalChatRoutes.MAIN) {
                    MainShellScreen(
                        currentTab = currentMainTab,
                        onSelectTab = { currentMainTab = it },
                        state = state,
                        viewModel = viewModel,
                        onNavigate = { route -> navController.navigate(route) }
                    )
                }

                composable(
                    route = LoyalChatRoutes.CHAT,
                    arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val convId = backStackEntry.arguments?.getString("conversationId") ?: return@composable
                    val conv = state.conversations.find { it.id == convId }
                    LaunchedEffect(convId) { viewModel.openConversationSession(convId) }

                    IndividualOrGroupChatScreen(
                        conversationId = convId,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onSendMessage = { text, imgRes, voice, uri, replyTo ->
                            viewModel.sendMessage(convId, text, imgRes, voice, uri, replyTo)
                        },
                        onSendMediaBatch = { items, caption, replyTo ->
                            viewModel.sendMediaBatch(convId, items, caption, replyTo)
                        },
                        onSendVideoBatch = { uris, caption, replyTo ->
                            viewModel.sendVideoBatch(convId, uris, caption, replyTo)
                        },
                        onSendVoiceNote = { file, dur, replyTo ->
                            viewModel.sendMessage(
                                conversationId = convId,
                                text = "",
                                isVoiceNote = true,
                                voiceNoteFile = file,
                                voiceDurationLabel = dur,
                                replyToMessage = replyTo
                            )
                        },
                        onSendSticker = { sticker, replyTo ->
                            viewModel.sendMessage(
                                conversationId = convId,
                                text = "",
                                sticker = sticker,
                                replyToMessage = replyTo
                            )
                        },
                        onForwardMessage = { targetConvId, msg ->
                            viewModel.forwardMessageToConversation(context, targetConvId, msg)
                        },
                        onShareImage = { msg -> viewModel.shareChatImage(context, msg) },
                        onSaveImage = { msg -> viewModel.saveChatImageToGallery(context, msg) },
                        onOpenAttachment = { msg -> viewModel.openChatAttachment(context, msg) },
                        onShowMessage = { msg -> viewModel.showBanner(msg) },
                        onEditMessage = { msgId, newText ->
                            viewModel.editMessage(convId, msgId, newText)
                        },
                        onDeleteMessage = { msgId ->
                            viewModel.deleteMessage(convId, msgId)
                        },
                        onRetryMessage = { msg ->
                            viewModel.retryFailedMessage(convId, msg)
                        },
                        onLoadMoreMessages = {
                            viewModel.loadConversationMessages(convId, reset = false)
                        },
                        onToggleReaction = { msgId, emoji ->
                            viewModel.toggleMessageReaction(convId, msgId, emoji)
                        },
                        onVoiceCallClick = {
                            val targetId = conv?.primaryUserId ?: convId
                            val name = conv?.title ?: "LoyalChat Contact"
                            viewModel.startCall(targetId, name, CallType.VOICE, conv?.participantIds.orEmpty(), conversationId = convId)
                        },
                        onVideoCallClick = {
                            val targetId = conv?.primaryUserId ?: convId
                            val name = conv?.title ?: "LoyalChat Contact"
                            viewModel.startCall(targetId, name, CallType.VIDEO, conv?.participantIds.orEmpty(), conversationId = convId)
                        },
                        onOpenContactDetails = { userId ->
                            navController.navigate(LoyalChatRoutes.contactDetails(userId))
                        },
                        onOpenGroupInfo = { id ->
                            navController.navigate(LoyalChatRoutes.groupInfo(id))
                        },
                        onOpenSharedMedia = {
                            navController.navigate(LoyalChatRoutes.mediaGallery("Shared Media"))
                        },
                        onToggleFavorite = { viewModel.toggleFavoriteConversation(convId) },
                        onToggleMute = { viewModel.toggleMuteConversation(convId) },
                        onTypingChange = { typing -> viewModel.notifyTyping(convId, typing) }
                    )
                }

                composable(LoyalChatRoutes.NEW_CHAT) {
                    NewChatScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onSelectUser = { user ->
                            viewModel.startOrOpenDirectChat(user) { convId ->
                                navController.navigate(LoyalChatRoutes.chat(convId)) {
                                    popUpTo(LoyalChatRoutes.NEW_CHAT) { inclusive = true }
                                }
                            }
                        },
                        onCreateGroupClick = { navController.navigate(LoyalChatRoutes.CREATE_GROUP) },
                        onViewProfile = { user ->
                            navController.navigate(LoyalChatRoutes.userProfile(user.id))
                        },
                        onRefresh = viewModel::refreshWorkspace
                    )
                }

                composable(LoyalChatRoutes.CREATE_GROUP) {
                    CreateGroupScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onCreateGroup = { name, desc, memberIds ->
                            viewModel.createGroup(name, desc, memberIds) { groupConvId ->
                                navController.navigate(LoyalChatRoutes.chat(groupConvId)) {
                                    popUpTo(LoyalChatRoutes.CREATE_GROUP) { inclusive = true }
                                }
                            }
                        }
                    )
                }

                composable(
                    route = LoyalChatRoutes.CONTACT_DETAILS,
                    arguments = listOf(navArgument("userId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val userId = backStackEntry.arguments?.getString("userId") ?: return@composable
                    val user = state.users.find { it.id == userId }
                    ContactDetailsScreen(
                        userId = userId,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onMessageClick = {
                            user?.let {
                                viewModel.startOrOpenDirectChat(it) { convId ->
                                    navController.navigate(LoyalChatRoutes.chat(convId))
                                }
                            }
                        },
                        onVoiceCallClick = {
                            user?.let { viewModel.startCall(it.id, it.fullName, CallType.VOICE) }
                        },
                        onVideoCallClick = {
                            user?.let { viewModel.startCall(it.id, it.fullName, CallType.VIDEO) }
                        },
                        onOpenSharedMedia = {
                            navController.navigate(LoyalChatRoutes.mediaGallery("Shared Media"))
                        },
                        onToggleFollow = { viewModel.toggleFollowUser(userId) },
                        onToggleBlock = { viewModel.toggleBlockUser(userId) }
                    )
                }

                composable(
                    route = LoyalChatRoutes.GROUP_INFO,
                    arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val convId = backStackEntry.arguments?.getString("conversationId") ?: return@composable
                    LaunchedEffect(convId) {
                        state.conversations.find { it.id == convId }?.groupId?.let { viewModel.loadGroupMembers(it) }
                    }
                    GroupInfoScreen(
                        conversationId = convId,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onOpenGroupMembers = { navController.navigate(LoyalChatRoutes.groupMembers(convId)) },
                        onOpenSharedMedia = { navController.navigate(LoyalChatRoutes.mediaGallery("Shared Media")) },
                        onToggleMute = { viewModel.toggleMuteConversation(convId) },
                        onToggleFavorite = { viewModel.toggleFavoriteConversation(convId) },
                        onUpdateGroupDetails = { groupId, name, desc, avatarUri ->
                            viewModel.updateGroupDetails(convId, groupId, name, desc, avatarUri)
                        },
                        onLeaveGroup = { groupId ->
                            viewModel.leaveGroup(convId, groupId) {
                                navController.popBackStack(LoyalChatRoutes.MAIN, inclusive = false)
                            }
                        }
                    )
                }

                composable(
                    route = LoyalChatRoutes.GROUP_MEMBERS,
                    arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val convId = backStackEntry.arguments?.getString("conversationId") ?: return@composable
                    LaunchedEffect(convId) {
                        state.conversations.find { it.id == convId }?.groupId?.let { viewModel.loadGroupMembers(it) }
                    }
                    GroupMembersScreen(
                        conversationId = convId,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onOpenUserProfile = { userId ->
                            navController.navigate(LoyalChatRoutes.userProfile(userId))
                        },
                        onAddMember = viewModel::addGroupMember,
                        onRemoveMember = viewModel::removeGroupMember,
                        onToggleAdminRole = viewModel::toggleGroupAdminRole
                    )
                }

                composable(LoyalChatRoutes.CALL_HISTORY) {
                    CallHistoryScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onSearchChange = viewModel::updateCallSearch,
                        onFilterSelect = viewModel::selectCallFilter,
                        onStartVoiceCall = { id, name ->
                            viewModel.startCall(id, name, CallType.VOICE)
                        },
                        onStartVideoCall = { id, name ->
                            viewModel.startCall(id, name, CallType.VIDEO)
                        }
                    )
                }

                composable(LoyalChatRoutes.CREATE_POST) {
                    LaunchedEffect(Unit) { viewModel.clearScreenError() }
                    CreatePostScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onDismissError = viewModel::clearScreenError,
                        onPublishPost = { content, mediaUris, audience, loc, feel, poll ->
                            viewModel.createPost(
                                content = content,
                                selectedMediaUris = mediaUris,
                                audience = audience,
                                locationTag = loc,
                                feelingTag = feel,
                                pollQuestionOptions = poll,
                                onSuccess = {
                                    currentMainTab = MainTab.NEWS
                                    navController.popBackStack()
                                }
                            )
                        }
                    )
                }

                composable(
                    route = LoyalChatRoutes.POST_DETAILS,
                    arguments = listOf(navArgument("postId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val postId = backStackEntry.arguments?.getString("postId") ?: return@composable
                    LaunchedEffect(postId) { viewModel.loadPostComments(postId) }
                    PostDetailsOrCommentsScreen(
                        postId = postId,
                        isCommentsFocused = false,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onOpenAuthorProfile = { uid -> navController.navigate(LoyalChatRoutes.userProfile(uid)) },
                        onTogglePostLike = { viewModel.togglePostLike(postId) },
                        onTogglePostSave = { viewModel.togglePostSave(postId) },
                        onSharePost = { viewModel.sharePostPreview(postId) },
                        onPollVote = { optId -> viewModel.votePoll(postId, optId) },
                        onAddComment = { text, parentId, replyToName ->
                            viewModel.addComment(postId, text, parentId, replyToName)
                        },
                        onToggleCommentLike = viewModel::toggleCommentLike,
                        onEditComment = { cid, newText -> viewModel.editComment(postId, cid, newText) },
                        onDeleteComment = { cid -> viewModel.deleteComment(postId, cid) },
                        onEditPost = { newContent -> viewModel.editPost(postId, newContent) },
                        onEditPostFull = { req, done ->
                            viewModel.editPostFull(
                                postId = req.postId,
                                content = req.content,
                                keptMediaUrls = req.keptMediaUrls,
                                newMediaUris = req.newMediaUris,
                                isVideo = req.isVideo,
                                mediaChanged = req.mediaChanged,
                                audience = req.audience,
                                locationTag = req.locationTag,
                                feelingTag = req.feelingTag,
                                onSuccess = done
                            )
                        },
                        onDeletePost = {
                            viewModel.deletePost(postId)
                            navController.popBackStack()
                        },
                        onReportPost = { reason -> viewModel.submitReport("post", postId, reason) },
                        onDismissError = viewModel::clearScreenError
                    )
                }

                composable(
                    route = LoyalChatRoutes.POST_COMMENTS,
                    arguments = listOf(navArgument("postId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val postId = backStackEntry.arguments?.getString("postId") ?: return@composable
                    LaunchedEffect(postId) { viewModel.loadPostComments(postId) }
                    PostDetailsOrCommentsScreen(
                        postId = postId,
                        isCommentsFocused = true,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onOpenAuthorProfile = { uid -> navController.navigate(LoyalChatRoutes.userProfile(uid)) },
                        onTogglePostLike = { viewModel.togglePostLike(postId) },
                        onTogglePostSave = { viewModel.togglePostSave(postId) },
                        onSharePost = { viewModel.sharePostPreview(postId) },
                        onPollVote = { optId -> viewModel.votePoll(postId, optId) },
                        onAddComment = { text, parentId, replyToName ->
                            viewModel.addComment(postId, text, parentId, replyToName)
                        },
                        onToggleCommentLike = viewModel::toggleCommentLike,
                        onEditComment = { cid, newText -> viewModel.editComment(postId, cid, newText) },
                        onDeleteComment = { cid -> viewModel.deleteComment(postId, cid) },
                        onEditPost = { newContent -> viewModel.editPost(postId, newContent) },
                        onEditPostFull = { req, done ->
                            viewModel.editPostFull(
                                postId = req.postId,
                                content = req.content,
                                keptMediaUrls = req.keptMediaUrls,
                                newMediaUris = req.newMediaUris,
                                isVideo = req.isVideo,
                                mediaChanged = req.mediaChanged,
                                audience = req.audience,
                                locationTag = req.locationTag,
                                feelingTag = req.feelingTag,
                                onSuccess = done
                            )
                        },
                        onDeletePost = {
                            viewModel.deletePost(postId)
                            navController.popBackStack()
                        },
                        onReportPost = { reason -> viewModel.submitReport("post", postId, reason) },
                        onDismissError = viewModel::clearScreenError
                    )
                }

                composable(LoyalChatRoutes.TRENDING_NEWS) {
                    TrendingNewsScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onOpenPostDetails = { pid -> navController.navigate(LoyalChatRoutes.postDetails(pid)) },
                        onOpenUserProfile = { uid -> navController.navigate(LoyalChatRoutes.userProfile(uid)) },
                        onToggleFollowUser = viewModel::toggleFollowUser,
                        onTogglePostLike = viewModel::togglePostLike,
                        onTogglePostSave = viewModel::togglePostSave,
                        onSharePost = viewModel::sharePostPreview,
                        onPollVote = viewModel::votePoll,
                        onOpenComments = { pid -> navController.navigate(LoyalChatRoutes.postComments(pid)) },
                        onQuickComment = { pid, text -> viewModel.addComment(pid, text) },
                        onEditPostFull = { req, done ->
                            viewModel.editPostFull(
                                postId = req.postId,
                                content = req.content,
                                keptMediaUrls = req.keptMediaUrls,
                                newMediaUris = req.newMediaUris,
                                isVideo = req.isVideo,
                                mediaChanged = req.mediaChanged,
                                audience = req.audience,
                                locationTag = req.locationTag,
                                feelingTag = req.feelingTag,
                                onSuccess = done
                            )
                        },
                        onDeletePost = viewModel::deletePost,
                        onDismissError = viewModel::clearScreenError
                    )
                }

                composable(LoyalChatRoutes.EDIT_PROFILE) {
                    LaunchedEffect(Unit) { viewModel.clearScreenError() }
                    EditProfileScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onCheckUsername = viewModel::checkUsernameAvailability,
                        onDismissError = viewModel::clearScreenError,
                        onSaveChanges = { fullName, username, bio, location, avatarUri, coverUri ->
                            viewModel.updateCurrentUserProfile(
                                fullName = fullName,
                                username = username,
                                bio = bio,
                                location = location,
                                avatarUri = avatarUri,
                                coverUri = coverUri,
                                onSaved = { navController.popBackStack() }
                            )
                        }
                    )
                }

                composable(
                    route = LoyalChatRoutes.USER_PROFILE,
                    arguments = listOf(navArgument("userId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val userId = backStackEntry.arguments?.getString("userId") ?: return@composable
                    val user = state.users.find { it.id == userId }
                    UserProfilePreviewScreen(
                        userId = userId,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onToggleFollow = { viewModel.toggleFollowUser(userId) },
                        onMessageClick = {
                            user?.let {
                                viewModel.startOrOpenDirectChat(it) { convId ->
                                    navController.navigate(LoyalChatRoutes.chat(convId))
                                }
                            }
                        },
                        onStartCall = { type ->
                            user?.let { viewModel.startCall(it.id, it.fullName, type) }
                        },
                        onOpenPostDetails = { pid -> navController.navigate(LoyalChatRoutes.postDetails(pid)) },
                        onTogglePostLike = viewModel::togglePostLike,
                        onTogglePostSave = viewModel::togglePostSave,
                        onSharePost = viewModel::sharePostPreview,
                        onPollVote = viewModel::votePoll
                    )
                }

                composable(
                    route = LoyalChatRoutes.FOLLOWERS,
                    arguments = listOf(navArgument("initialTab") { type = NavType.IntType })
                ) { backStackEntry ->
                    val tab = backStackEntry.arguments?.getInt("initialTab") ?: 0
                    FollowersFollowingScreen(
                        initialTab = tab,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onOpenUserProfile = { uid -> navController.navigate(LoyalChatRoutes.userProfile(uid)) },
                        onToggleFollow = viewModel::toggleFollowUser
                    )
                }

                composable(LoyalChatRoutes.SAVED_POSTS) {
                    SavedPostsScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onOpenPostDetails = { pid -> navController.navigate(LoyalChatRoutes.postDetails(pid)) },
                        onOpenUserProfile = { uid -> navController.navigate(LoyalChatRoutes.userProfile(uid)) },
                        onTogglePostLike = viewModel::togglePostLike,
                        onTogglePostSave = viewModel::togglePostSave,
                        onSharePost = viewModel::sharePostPreview,
                        onPollVote = viewModel::votePoll
                    )
                }

                composable(
                    route = LoyalChatRoutes.MEDIA_GALLERY,
                    arguments = listOf(navArgument("title") { type = NavType.StringType })
                ) { backStackEntry ->
                    val title = backStackEntry.arguments?.getString("title") ?: "Media Gallery"
                    MediaGalleryScreen(
                        title = title,
                        state = state,
                        onBackClick = { navController.popBackStack() }
                    )
                }

                composable(LoyalChatRoutes.NOTIFICATIONS) {
                    NotificationsScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onSelectUnreadOnly = viewModel::setNotificationsFilter,
                        onMarkAllRead = viewModel::markAllNotificationsRead,
                        onNotificationClick = { notif ->
                            viewModel.markNotificationRead(notif.id)
                            when {
                                notif.targetPostId != null ->
                                    navController.navigate(LoyalChatRoutes.postDetails(notif.targetPostId))
                                notif.targetConversationId != null ->
                                    navController.navigate(LoyalChatRoutes.chat(notif.targetConversationId))
                                notif.userId.isNotBlank() ->
                                    navController.navigate(LoyalChatRoutes.userProfile(notif.userId))
                            }
                        }
                    )
                }

                composable(LoyalChatRoutes.SEARCH_DISCOVER) {
                    SearchDiscoverScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onSearchChange = viewModel::updateDiscoverSearch,
                        onOpenUserProfile = { uid -> navController.navigate(LoyalChatRoutes.userProfile(uid)) },
                        onToggleFollow = viewModel::toggleFollowUser,
                        onOpenConversation = { cid -> navController.navigate(LoyalChatRoutes.chat(cid)) },
                        onOpenPostDetails = { pid -> navController.navigate(LoyalChatRoutes.postDetails(pid)) },
                        onTogglePostLike = viewModel::togglePostLike,
                        onTogglePostSave = viewModel::togglePostSave,
                        onSharePost = viewModel::sharePostPreview,
                        onPollVote = viewModel::votePoll
                    )
                }

                composable(LoyalChatRoutes.SETTINGS) {
                    SettingsScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onEditProfileClick = { navController.navigate(LoyalChatRoutes.EDIT_PROFILE) },
                        onAccountInfoClick = { navController.navigate(LoyalChatRoutes.ACCOUNT_INFO) },
                        onPrivacyClick = { navController.navigate(LoyalChatRoutes.PRIVACY_SETTINGS) },
                        onNotificationSettingsClick = { navController.navigate(LoyalChatRoutes.NOTIFICATION_SETTINGS) },
                        onAppearanceClick = { navController.navigate(LoyalChatRoutes.APPEARANCE_SETTINGS) },
                        onHelpSupportClick = { navController.navigate(LoyalChatRoutes.HELP_SUPPORT) },
                        onAboutClick = { navController.navigate(LoyalChatRoutes.ABOUT_LOYALCHAT) },
                        onTermsClick = { navController.navigate(LoyalChatRoutes.TERMS_OF_SERVICE) },
                        onPrivacyPolicyClick = { navController.navigate(LoyalChatRoutes.PRIVACY_POLICY) },
                        onLogoutConfirm = {
                            viewModel.signOut()
                            navController.navigate(LoyalChatRoutes.SIGNIN) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = true }
                            }
                        },
                        onDeleteAccountConfirm = {
                            viewModel.deleteAccount {
                                navController.navigate(LoyalChatRoutes.SIGNIN) {
                                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                                }
                            }
                        },
                        onSuperAdminClick = { navController.navigate(LoyalChatRoutes.SUPER_ADMIN) }
                    )
                }

                composable(LoyalChatRoutes.SUPER_ADMIN) {
                    SuperAdminScreen(
                        uiState = state,
                        onBack = { navController.popBackStack() },
                        onInitGate = viewModel::initSuperAdminGate,
                        onClaimCredentials = viewModel::claimSuperAdmin,
                        onUnlock = viewModel::unlockSuperAdmin,
                        onLock = viewModel::lockSuperAdmin,
                        onUpdateCredentials = viewModel::updateSuperAdminCredentials,
                        onRefresh = viewModel::refreshSuperAdminDashboard,
                        onToggleUserStatus = viewModel::adminToggleUserStatus,
                        onToggleUserVerified = viewModel::adminToggleUserVerified,
                        onSetUserRole = viewModel::adminSetUserRole,
                        onPurgeUserContent = viewModel::adminPurgeUserContent,
                        onDeletePost = viewModel::adminDeletePost,
                        onTogglePostTrending = viewModel::adminTogglePostTrending,
                        onDeleteGroup = viewModel::adminDeleteGroup,
                        onUpdateReportStatus = viewModel::adminUpdateReportStatus,
                        onSendBroadcast = viewModel::adminSendBroadcast,
                        onSaveAppSettings = viewModel::adminSaveAppSettings,
                        onDismissMessages = viewModel::clearSuperAdminMessages,
                        onConnectAccount = viewModel::adminConnectFirebaseAccount
                    )
                }

                composable(LoyalChatRoutes.ACCOUNT_INFO) {
                    AccountInfoScreen(state = state, onBackClick = { navController.popBackStack() })
                }

                composable(LoyalChatRoutes.PRIVACY_SETTINGS) {
                    PrivacySettingsScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onUpdatePrefs = viewModel::updatePrivacyPrefs,
                        onToggleBlock = viewModel::toggleBlockUser
                    )
                }

                composable(LoyalChatRoutes.NOTIFICATION_SETTINGS) {
                    NotificationSettingsScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onUpdatePrefs = viewModel::updateNotificationPrefs,
                        onTestBackgroundPush = viewModel::testClosedAppPush
                    )
                }

                composable(LoyalChatRoutes.APPEARANCE_SETTINGS) {
                    AppearanceSettingsScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onUpdatePrefs = viewModel::updateAppearancePrefs
                    )
                }

                composable(LoyalChatRoutes.HELP_SUPPORT) {
                    HelpSupportScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onContactSupportClick = {
                            viewModel.showBanner("Support inquiry preview opened")
                        }
                    )
                }

                composable(LoyalChatRoutes.ABOUT_LOYALCHAT) {
                    AboutLoyalChatScreen(state = state, onBackClick = { navController.popBackStack() })
                }

                composable(LoyalChatRoutes.TERMS_OF_SERVICE) {
                    LegalDocumentScreen(
                        title = "Terms of Service",
                        bodyText = "Welcome to LoyalChat. These Terms of Service govern respectful community interactions, user-generated content ownership, reporting & moderation, and safe messaging across direct chats, group conversations, and the News feed.",
                        state = state,
                        onBackClick = { navController.popBackStack() }
                    )
                }

                composable(LoyalChatRoutes.PRIVACY_POLICY) {
                    LegalDocumentScreen(
                        title = "Privacy Policy",
                        bodyText = "LoyalChat authenticates your phone number with Firebase Authentication and stores your profile, messages, media, and News posts in Supabase PostgreSQL and Storage protected by Row Level Security. You control Last Seen visibility, Profile Visibility, Read Receipts, Blocked Users, and full Account Deletion in Settings.",
                        state = state,
                        onBackClick = { navController.popBackStack() }
                    )
                }
            }

            // Full-screen Calling UI Overlay (Live Audio, CameraX Video, Realtime Signaling & Call Logs)
            AnimatedVisibility(
                visible = state.activeCall != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val activeCall = state.activeCall
                if (activeCall != null) {
                    BackHandler { viewModel.endCall() }
                    ActiveCallOverlay(
                        call = activeCall,
                        state = state,
                        remoteVideoFrame = remoteVideoFrame,
                        onAccept = viewModel::acceptIncomingCall,
                        onEndCall = viewModel::endCall,
                        onToggleMute = viewModel::toggleCallMute,
                        onToggleSpeaker = viewModel::toggleCallSpeaker,
                        onToggleCamera = viewModel::toggleCallCamera,
                        onSwitchCamera = viewModel::switchCallCamera,
                        onToggleKeypad = viewModel::toggleCallKeypad,
                        onDtmfDigit = viewModel::sendDtmfDigit,
                        onSendVideoFrame = viewModel::sendCallVideoFrame
                    )
                }
            }

            if (showAlertSetupPrompt && state.isAuthenticated && state.activeCall == null) {
                com.example.ui.components.AlertSetupPromptDialog(
                    onDismiss = {
                        com.example.notifications.NotificationPrefsCache.markAlertSetupPromptShown(context)
                        showAlertSetupPrompt = false
                    }
                )
            }

            // Non-intrusive Status Banner
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
            ) { data ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PrimaryBlue,
                    contentColor = PureWhite,
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = data.visuals.message,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MainShellScreen(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    state: LoyalChatUiState,
    viewModel: LoyalChatViewModel,
    onNavigate: (String) -> Unit
) {
    if (currentTab != MainTab.HOME) {
        BackHandler { onSelectTab(MainTab.HOME) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
            if (isWideScreen) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    LoyalChatNavRail(
                        currentTab = currentMainTabOrDefault(currentTab),
                        unreadChatsCount = state.totalUnreadChatsCount,
                        onSelectTab = onSelectTab,
                        modifier = Modifier
                            .width(80.dp)
                            .fillMaxHeight()
                    )
                    VerticalDivider(
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val containerMod = when (currentTab) {
                            MainTab.CHATS -> Modifier.fillMaxSize()
                            MainTab.NEWS -> Modifier
                                .widthIn(max = 700.dp)
                                .fillMaxSize()
                            MainTab.HOME, MainTab.PROFILE -> Modifier
                                .widthIn(max = 780.dp)
                                .fillMaxSize()
                        }
                        Box(modifier = containerMod) {
                            MainTabContent(
                                currentTab = currentTab,
                                isWideScreen = true,
                                state = state,
                                viewModel = viewModel,
                                onSelectTab = onSelectTab,
                                onNavigate = onNavigate
                            )
                        }
                    }
                }
            } else {
                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    contentWindowInsets = WindowInsets.statusBars,
                    bottomBar = {
                        LoyalChatBottomBar(
                            currentTab = currentTab,
                            unreadChatsCount = state.totalUnreadChatsCount,
                            onSelectTab = onSelectTab
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        MainTabContent(
                            currentTab = currentTab,
                            isWideScreen = false,
                            state = state,
                            viewModel = viewModel,
                            onSelectTab = onSelectTab,
                            onNavigate = onNavigate
                        )
                    }
                }
            }
        }
    }
}

private fun currentMainTabOrDefault(tab: MainTab): MainTab = tab

@Composable
private fun MainTabContent(
    currentTab: MainTab,
    isWideScreen: Boolean,
    state: LoyalChatUiState,
    viewModel: LoyalChatViewModel,
    onSelectTab: (MainTab) -> Unit,
    onNavigate: (String) -> Unit
) {
    when (currentTab) {
        MainTab.HOME -> HomeScreen(
            state = state,
            onProfileClick = { onSelectTab(MainTab.PROFILE) },
            onSearchClick = { onNavigate(LoyalChatRoutes.SEARCH_DISCOVER) },
            onNotificationsClick = { onNavigate(LoyalChatRoutes.NOTIFICATIONS) },
            onNewChatClick = { onNavigate(LoyalChatRoutes.NEW_CHAT) },
            onVoiceCallsClick = { onNavigate(LoyalChatRoutes.CALL_HISTORY) },
            onVideoCallClick = {
                val target = state.users.firstOrNull { !it.isBrand }
                if (target != null) {
                    viewModel.startCall(target.id, target.fullName, CallType.VIDEO)
                } else {
                    onNavigate(LoyalChatRoutes.CALL_HISTORY)
                }
            },
            onCreateNewsClick = { onNavigate(LoyalChatRoutes.CREATE_POST) },
            onSeeAllChatsClick = { onSelectTab(MainTab.CHATS) },
            onOpenConversation = { cid -> onNavigate(LoyalChatRoutes.chat(cid)) },
            onOpenUserProfile = { uid -> onNavigate(LoyalChatRoutes.userProfile(uid)) },
            onToggleFollowUser = viewModel::toggleFollowUser,
            onOpenTrendingNews = { onNavigate(LoyalChatRoutes.TRENDING_NEWS) },
            onOpenPostDetails = { pid -> onNavigate(LoyalChatRoutes.postDetails(pid)) },
            onTogglePostLike = viewModel::togglePostLike,
            onTogglePostSave = viewModel::togglePostSave,
            onSharePost = viewModel::sharePostPreview,
            onPollVote = viewModel::votePoll,
            onOpenComments = { pid -> onNavigate(LoyalChatRoutes.postComments(pid)) },
            onQuickComment = { pid, text -> viewModel.addComment(pid, text) },
            onEditPost = { req, done ->
                viewModel.editPostFull(
                    postId = req.postId,
                    content = req.content,
                    keptMediaUrls = req.keptMediaUrls,
                    newMediaUris = req.newMediaUris,
                    isVideo = req.isVideo,
                    mediaChanged = req.mediaChanged,
                    audience = req.audience,
                    locationTag = req.locationTag,
                    feelingTag = req.feelingTag,
                    onSuccess = done
                )
            },
            onDeletePost = viewModel::deletePost,
            onReportPost = { pid, reason -> viewModel.submitReport("post", pid, reason) },
            onRetrySync = viewModel::retryInitialSync,
            onDismissError = viewModel::clearScreenError,
            onRefresh = viewModel::refreshWorkspace
        )

        MainTab.CHATS -> {
            val chatContext = LocalContext.current
            ChatsScreen(
                state = state,
                isWideScreen = isWideScreen,
                onSearchChange = viewModel::updateChatSearch,
                onSelectFilter = viewModel::selectChatFilter,
                onOpenConversation = { cid -> onNavigate(LoyalChatRoutes.chat(cid)) },
                onSelectDesktopConversation = viewModel::selectDesktopConversation,
                onNewChatClick = { onNavigate(LoyalChatRoutes.NEW_CHAT) },
                onCreateGroupClick = { onNavigate(LoyalChatRoutes.CREATE_GROUP) },
                onOpenCallHistoryClick = { onNavigate(LoyalChatRoutes.CALL_HISTORY) },
                onSendMessage = { cid, text, imgRes, voice, uri, replyTo ->
                    viewModel.sendMessage(cid, text, imgRes, voice, uri, replyTo)
                },
                onSendMediaBatch = { cid, items, caption, replyTo ->
                    viewModel.sendMediaBatch(cid, items, caption, replyTo)
                },
                onSendVideoBatch = { cid, uris, caption, replyTo ->
                    viewModel.sendVideoBatch(cid, uris, caption, replyTo)
                },
                onSendVoiceNote = { cid, file, dur, replyTo ->
                    viewModel.sendMessage(
                        conversationId = cid,
                        text = "",
                        isVoiceNote = true,
                        voiceNoteFile = file,
                        voiceDurationLabel = dur,
                        replyToMessage = replyTo
                    )
                },
                onSendSticker = { cid, sticker, replyTo ->
                    viewModel.sendMessage(
                        conversationId = cid,
                        text = "",
                        sticker = sticker,
                        replyToMessage = replyTo
                    )
                },
                onForwardMessage = { targetConvId, msg ->
                    viewModel.forwardMessageToConversation(chatContext, targetConvId, msg)
                },
                onShareImage = { msg -> viewModel.shareChatImage(chatContext, msg) },
                onSaveImage = { msg -> viewModel.saveChatImageToGallery(chatContext, msg) },
                onOpenAttachment = { msg -> viewModel.openChatAttachment(chatContext, msg) },
                onShowMessage = { msg -> viewModel.showBanner(msg) },
                onEditMessage = viewModel::editMessage,
                onDeleteMessage = viewModel::deleteMessage,
                onRetryMessage = viewModel::retryFailedMessage,
                onLoadMoreMessages = { cid -> viewModel.loadConversationMessages(cid, reset = false) },
                onToggleReaction = viewModel::toggleMessageReaction,
                onStartCall = { id, name, type, participants ->
                    viewModel.startCall(id, name, type, participants)
                },
                onOpenContactDetails = { uid -> onNavigate(LoyalChatRoutes.contactDetails(uid)) },
                onOpenGroupInfo = { cid -> onNavigate(LoyalChatRoutes.groupInfo(cid)) },
                onOpenSharedMedia = { onNavigate(LoyalChatRoutes.mediaGallery("Shared Media")) },
                onToggleFavorite = viewModel::toggleFavoriteConversation,
                onToggleMute = viewModel::toggleMuteConversation,
                onRefresh = viewModel::refreshWorkspace,
                onTypingChange = viewModel::notifyTyping
            )
        }

        MainTab.NEWS -> NewsFeedScreen(
            state = state,
            onSelectCategory = viewModel::selectNewsCategory,
            onSearchClick = { onNavigate(LoyalChatRoutes.SEARCH_DISCOVER) },
            onNotificationsClick = { onNavigate(LoyalChatRoutes.NOTIFICATIONS) },
            onTrendingClick = { onNavigate(LoyalChatRoutes.TRENDING_NEWS) },
            onCreatePostClick = { onNavigate(LoyalChatRoutes.CREATE_POST) },
            onRefreshFeed = viewModel::refreshFeedPosts,
            onLoadMoreFeed = viewModel::loadMoreFeedPosts,
            onOpenPostDetails = { pid -> onNavigate(LoyalChatRoutes.postDetails(pid)) },
            onOpenComments = { pid -> onNavigate(LoyalChatRoutes.postComments(pid)) },
            onOpenUserProfile = { uid -> onNavigate(LoyalChatRoutes.userProfile(uid)) },
            onToggleLike = viewModel::togglePostLike,
            onToggleSave = viewModel::togglePostSave,
            onSharePost = viewModel::sharePostPreview,
            onPollVote = viewModel::votePoll,
            onEditPost = viewModel::editPost,
            onEditPostFull = { req, done ->
                viewModel.editPostFull(
                    postId = req.postId,
                    content = req.content,
                    keptMediaUrls = req.keptMediaUrls,
                    newMediaUris = req.newMediaUris,
                    isVideo = req.isVideo,
                    mediaChanged = req.mediaChanged,
                    audience = req.audience,
                    locationTag = req.locationTag,
                    feelingTag = req.feelingTag,
                    onSuccess = done
                )
            },
            onDeletePost = viewModel::deletePost,
            onReportPost = { postId, reason -> viewModel.submitReport("post", postId, reason) },
            onQuickComment = { pid, text -> viewModel.addComment(pid, text) },
            onDismissError = viewModel::clearScreenError
        )

        MainTab.PROFILE -> ProfileScreen(
            state = state,
            onEditProfileClick = { onNavigate(LoyalChatRoutes.EDIT_PROFILE) },
            onSettingsClick = { onNavigate(LoyalChatRoutes.SETTINGS) },
            onOpenSavedPosts = { onNavigate(LoyalChatRoutes.SAVED_POSTS) },
            onOpenMediaGallery = { onNavigate(LoyalChatRoutes.mediaGallery("Media Gallery")) },
            onOpenFollowers = { tab -> onNavigate(LoyalChatRoutes.followers(tab)) },
            onOpenPostDetails = { pid -> onNavigate(LoyalChatRoutes.postDetails(pid)) },
            onTogglePostLike = viewModel::togglePostLike,
            onTogglePostSave = viewModel::togglePostSave,
            onSharePost = viewModel::sharePostPreview,
            onPollVote = viewModel::votePoll,
            onEditPost = viewModel::editPost,
            onEditPostFull = { req, done ->
                viewModel.editPostFull(
                    postId = req.postId,
                    content = req.content,
                    keptMediaUrls = req.keptMediaUrls,
                    newMediaUris = req.newMediaUris,
                    isVideo = req.isVideo,
                    mediaChanged = req.mediaChanged,
                    audience = req.audience,
                    locationTag = req.locationTag,
                    feelingTag = req.feelingTag,
                    onSuccess = done
                )
            },
            onDeletePost = viewModel::deletePost,
            onOpenComments = { pid -> onNavigate(LoyalChatRoutes.postComments(pid)) },
            onQuickComment = { pid, text -> viewModel.addComment(pid, text) },
            onDismissError = viewModel::clearScreenError
        )
    }
}
