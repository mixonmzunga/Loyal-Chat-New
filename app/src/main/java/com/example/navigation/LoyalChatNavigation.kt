package com.example.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.model.CallType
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
import com.example.ui.screens.ContactDetailsScreen
import com.example.ui.screens.CreateGroupScreen
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.EditProfileScreen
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

@Composable
fun LoyalChatApp(
    viewModel: LoyalChatViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentMainTab by rememberSaveable { mutableStateOf(MainTab.HOME) }

    LaunchedEffect(state.statusBannerMessage) {
        val msg = state.statusBannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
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
                            navController.navigate(LoyalChatRoutes.ONBOARDING) {
                                popUpTo(LoyalChatRoutes.SPLASH) { inclusive = true }
                            }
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
                    SignUpScreen(
                        fullName = state.authFullName,
                        phoneNumber = state.authPhoneNumber,
                        selectedCountry = state.selectedCountry,
                        onFullNameChange = viewModel::updateAuthFullName,
                        onPhoneChange = viewModel::updateAuthPhone,
                        onCountrySelect = viewModel::selectCountry,
                        onContinueClick = { navController.navigate(LoyalChatRoutes.VERIFY) },
                        onSignInLinkClick = { navController.navigate(LoyalChatRoutes.SIGNIN) }
                    )
                }

                composable(LoyalChatRoutes.VERIFY) {
                    PhoneVerificationScreen(
                        dialCode = state.selectedCountry.dialCode,
                        phoneNumber = state.authPhoneNumber,
                        onVerifyClick = {
                            currentMainTab = MainTab.HOME
                            navController.navigate(LoyalChatRoutes.MAIN) {
                                popUpTo(LoyalChatRoutes.SIGNUP) { inclusive = true }
                            }
                        },
                        onChangePhoneClick = { navController.popBackStack() }
                    )
                }

                composable(LoyalChatRoutes.SIGNIN) {
                    SignInScreen(
                        selectedCountry = state.selectedCountry,
                        phoneNumber = state.authPhoneNumber,
                        onCountrySelect = viewModel::selectCountry,
                        onPhoneChange = viewModel::updateAuthPhone,
                        onContinueClick = { navController.navigate(LoyalChatRoutes.VERIFY) },
                        onSignUpLinkClick = {
                            if (!navController.popBackStack(LoyalChatRoutes.SIGNUP, inclusive = false)) {
                                navController.navigate(LoyalChatRoutes.SIGNUP)
                            }
                        }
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
                    val convId = backStackEntry.arguments?.getString("conversationId") ?: "conv_alex"
                    val conv = state.conversations.find { it.id == convId }
                    LaunchedEffect(convId) { viewModel.markConversationRead(convId) }

                    IndividualOrGroupChatScreen(
                        conversationId = convId,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onSendMessage = { text, imgRes, voice ->
                            viewModel.sendMessage(convId, text, imgRes, voice)
                        },
                        onToggleReaction = { msgId, emoji ->
                            viewModel.toggleMessageReaction(convId, msgId, emoji)
                        },
                        onVoiceCallClick = {
                            val targetId = conv?.primaryUserId ?: convId
                            val name = conv?.title ?: "LoyalChat Contact"
                            viewModel.startCallMockup(targetId, name, CallType.VOICE)
                        },
                        onVideoCallClick = {
                            val targetId = conv?.primaryUserId ?: convId
                            val name = conv?.title ?: "LoyalChat Contact"
                            viewModel.startCallMockup(targetId, name, CallType.VIDEO)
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
                        onToggleMute = { viewModel.toggleMuteConversation(convId) }
                    )
                }

                composable(LoyalChatRoutes.NEW_CHAT) {
                    NewChatScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onSelectUser = { user ->
                            val convId = viewModel.startOrOpenDirectChat(user)
                            navController.navigate(LoyalChatRoutes.chat(convId)) {
                                popUpTo(LoyalChatRoutes.NEW_CHAT) { inclusive = true }
                            }
                        },
                        onCreateGroupClick = { navController.navigate(LoyalChatRoutes.CREATE_GROUP) }
                    )
                }

                composable(LoyalChatRoutes.CREATE_GROUP) {
                    CreateGroupScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onCreateGroup = { name, desc, memberIds ->
                            val groupId = viewModel.createGroup(name, desc, memberIds)
                            navController.navigate(LoyalChatRoutes.chat(groupId)) {
                                popUpTo(LoyalChatRoutes.CREATE_GROUP) { inclusive = true }
                            }
                        }
                    )
                }

                composable(
                    route = LoyalChatRoutes.CONTACT_DETAILS,
                    arguments = listOf(navArgument("userId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val userId = backStackEntry.arguments?.getString("userId") ?: "user_alex"
                    val user = state.users.find { it.id == userId }
                    ContactDetailsScreen(
                        userId = userId,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onMessageClick = {
                            user?.let {
                                val convId = viewModel.startOrOpenDirectChat(it)
                                navController.navigate(LoyalChatRoutes.chat(convId))
                            }
                        },
                        onVoiceCallClick = {
                            user?.let { viewModel.startCallMockup(it.id, it.fullName, CallType.VOICE) }
                        },
                        onVideoCallClick = {
                            user?.let { viewModel.startCallMockup(it.id, it.fullName, CallType.VIDEO) }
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
                    val convId = backStackEntry.arguments?.getString("conversationId") ?: "conv_family"
                    GroupInfoScreen(
                        conversationId = convId,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onOpenGroupMembers = { navController.navigate(LoyalChatRoutes.groupMembers(convId)) },
                        onOpenSharedMedia = { navController.navigate(LoyalChatRoutes.mediaGallery("Shared Media")) },
                        onToggleMute = { viewModel.toggleMuteConversation(convId) },
                        onToggleFavorite = { viewModel.toggleFavoriteConversation(convId) }
                    )
                }

                composable(
                    route = LoyalChatRoutes.GROUP_MEMBERS,
                    arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val convId = backStackEntry.arguments?.getString("conversationId") ?: "conv_family"
                    GroupMembersScreen(
                        conversationId = convId,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onOpenUserProfile = { userId ->
                            navController.navigate(LoyalChatRoutes.userProfile(userId))
                        }
                    )
                }

                composable(LoyalChatRoutes.CALL_HISTORY) {
                    CallHistoryScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onSearchChange = viewModel::updateCallSearch,
                        onFilterSelect = viewModel::selectCallFilter,
                        onStartVoiceCall = { id, name ->
                            viewModel.startCallMockup(id, name, CallType.VOICE)
                        },
                        onStartVideoCall = { id, name ->
                            viewModel.startCallMockup(id, name, CallType.VIDEO)
                        },
                        onPreviewIncomingCall = {
                            viewModel.startCallMockup("user_sarah", "Sarah Johnson", CallType.VOICE, isIncoming = true)
                        }
                    )
                }

                composable(LoyalChatRoutes.CREATE_POST) {
                    CreatePostScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onPublishPost = { content, imgRes, isVideo, loc, feel, poll ->
                            viewModel.createPost(content, imgRes, isVideo, loc, feel, poll)
                            currentMainTab = MainTab.NEWS
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = LoyalChatRoutes.POST_DETAILS,
                    arguments = listOf(navArgument("postId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val postId = backStackEntry.arguments?.getString("postId") ?: "post_1"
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
                        onAddComment = { text, replyTo -> viewModel.addComment(postId, text, replyTo) },
                        onToggleCommentLike = viewModel::toggleCommentLike
                    )
                }

                composable(
                    route = LoyalChatRoutes.POST_COMMENTS,
                    arguments = listOf(navArgument("postId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val postId = backStackEntry.arguments?.getString("postId") ?: "post_1"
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
                        onAddComment = { text, replyTo -> viewModel.addComment(postId, text, replyTo) },
                        onToggleCommentLike = viewModel::toggleCommentLike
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
                        onPollVote = viewModel::votePoll
                    )
                }

                composable(LoyalChatRoutes.EDIT_PROFILE) {
                    EditProfileScreen(
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onSaveChanges = { fullName, username, bio, location, coverRes, avatarRes ->
                            viewModel.updateCurrentUserProfile(fullName, username, bio, location, coverRes, avatarRes)
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = LoyalChatRoutes.USER_PROFILE,
                    arguments = listOf(navArgument("userId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val userId = backStackEntry.arguments?.getString("userId") ?: "user_alex"
                    val user = state.users.find { it.id == userId }
                    UserProfilePreviewScreen(
                        userId = userId,
                        state = state,
                        onBackClick = { navController.popBackStack() },
                        onToggleFollow = { viewModel.toggleFollowUser(userId) },
                        onMessageClick = {
                            user?.let {
                                val convId = viewModel.startOrOpenDirectChat(it)
                                navController.navigate(LoyalChatRoutes.chat(convId))
                            }
                        },
                        onStartCall = { type ->
                            user?.let { viewModel.startCallMockup(it.id, it.fullName, type) }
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
                                else ->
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
                            navController.navigate(LoyalChatRoutes.SIGNIN) {
                                popUpTo(LoyalChatRoutes.MAIN) { inclusive = true }
                            }
                        }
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
                        onUpdatePrefs = viewModel::updateNotificationPrefs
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
                        bodyText = "Welcome to LoyalChat. These Terms of Service outline respectful community interaction, user content ownership, and safe communication across private chats, group discussions, and the social news feed. This is a UI presentation document for version 1.0.0.",
                        state = state,
                        onBackClick = { navController.popBackStack() }
                    )
                }

                composable(LoyalChatRoutes.PRIVACY_POLICY) {
                    LegalDocumentScreen(
                        title = "Privacy Policy",
                        bodyText = "LoyalChat values your privacy. Controls for Last Seen, Profile Visibility, Read Receipts, and Blocked Users are presented in Privacy Settings. In this frontend-only prototype, no data leaves your device.",
                        state = state,
                        onBackClick = { navController.popBackStack() }
                    )
                }
            }

            // Full-screen Calling UI Overlay (Voice / Video / Incoming)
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
                        onAccept = viewModel::acceptIncomingCall,
                        onEndCall = viewModel::endCall,
                        onToggleMute = viewModel::toggleCallMute,
                        onToggleSpeaker = viewModel::toggleCallSpeaker,
                        onToggleCamera = viewModel::toggleCallCamera,
                        onSwitchCamera = viewModel::switchCallCamera,
                        onToggleKeypad = viewModel::toggleCallKeypad
                    )
                }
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
    state: com.example.state.LoyalChatUiState,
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
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    LoyalChatNavRail(
                        currentTab = currentMainTabOrDefault(currentTab),
                        unreadChatsCount = state.totalUnreadChatsCount,
                        onSelectTab = onSelectTab,
                        modifier = Modifier.fillMaxHeight()
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val containerMod = if (currentTab == MainTab.CHATS) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .widthIn(max = 860.dp)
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
    state: com.example.state.LoyalChatUiState,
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
                viewModel.startCallMockup("user_sarah", "Sarah Johnson", CallType.VIDEO)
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
            onPollVote = viewModel::votePoll
        )

        MainTab.CHATS -> ChatsScreen(
            state = state,
            isWideScreen = isWideScreen,
            onSearchChange = viewModel::updateChatSearch,
            onSelectFilter = viewModel::selectChatFilter,
            onOpenConversation = { cid -> onNavigate(LoyalChatRoutes.chat(cid)) },
            onSelectDesktopConversation = viewModel::selectDesktopConversation,
            onNewChatClick = { onNavigate(LoyalChatRoutes.NEW_CHAT) },
            onCreateGroupClick = { onNavigate(LoyalChatRoutes.CREATE_GROUP) },
            onOpenCallHistoryClick = { onNavigate(LoyalChatRoutes.CALL_HISTORY) },
            onSendMessage = viewModel::sendMessage,
            onToggleReaction = viewModel::toggleMessageReaction,
            onStartCall = { id, name, type -> viewModel.startCallMockup(id, name, type) },
            onOpenContactDetails = { uid -> onNavigate(LoyalChatRoutes.contactDetails(uid)) },
            onOpenGroupInfo = { cid -> onNavigate(LoyalChatRoutes.groupInfo(cid)) },
            onOpenSharedMedia = { onNavigate(LoyalChatRoutes.mediaGallery("Shared Media")) },
            onToggleFavorite = viewModel::toggleFavoriteConversation,
            onToggleMute = viewModel::toggleMuteConversation
        )

        MainTab.NEWS -> NewsFeedScreen(
            state = state,
            onSelectCategory = viewModel::selectNewsCategory,
            onSearchClick = { onNavigate(LoyalChatRoutes.SEARCH_DISCOVER) },
            onNotificationsClick = { onNavigate(LoyalChatRoutes.NOTIFICATIONS) },
            onTrendingClick = { onNavigate(LoyalChatRoutes.TRENDING_NEWS) },
            onCreatePostClick = { onNavigate(LoyalChatRoutes.CREATE_POST) },
            onOpenPostDetails = { pid -> onNavigate(LoyalChatRoutes.postDetails(pid)) },
            onOpenComments = { pid -> onNavigate(LoyalChatRoutes.postComments(pid)) },
            onOpenUserProfile = { uid -> onNavigate(LoyalChatRoutes.userProfile(uid)) },
            onToggleLike = viewModel::togglePostLike,
            onToggleSave = viewModel::togglePostSave,
            onSharePost = viewModel::sharePostPreview,
            onPollVote = viewModel::votePoll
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
            onPollVote = viewModel::votePoll
        )
    }
}
