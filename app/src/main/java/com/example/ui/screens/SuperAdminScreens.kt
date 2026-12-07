package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.backend.services.AdminAppSettings
import com.example.backend.services.AdminAuthMode
import com.example.backend.services.AdminOverviewStats
import com.example.backend.services.AdminUserRecord
import com.example.backend.services.LocalAdminCredentialStore
import com.example.state.LoyalChatUiState
import com.example.state.SuperAdminUiState
import com.example.ui.components.AdaptiveContentContainer
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.GoldBadge
import com.example.ui.theme.LoyalChatHeroGradient
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.OutgoingCallTeal
import com.example.ui.theme.PaleBlue
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftBlueTint
import com.example.ui.theme.SoftRedSurface

internal enum class SuperAdminNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    OVERVIEW("Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "overview"),
    USERS("Users", Icons.Filled.People, Icons.Outlined.People, "users"),
    CONTENT("Content", Icons.AutoMirrored.Filled.Article, Icons.AutoMirrored.Outlined.Article, "posts"),
    REPORTS("Reports", Icons.Filled.Flag, Icons.Outlined.Flag, "reports"),
    SYSTEM("System", Icons.Filled.Settings, Icons.Outlined.Settings, "system")
}

internal data class PendingAdminConfirmation(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val isDestructive: Boolean = true,
    val onConfirm: () -> Unit
)

@Composable
internal fun isAdminDarkTheme(): Boolean = MaterialTheme.colorScheme.background.red < 0.2f

@Composable
internal fun adminCardBorder(): Color =
    if (isAdminDarkTheme()) MaterialTheme.colorScheme.outlineVariant else BorderBlue

@Composable
internal fun adminFieldFill(): Color =
    if (isAdminDarkTheme()) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f) else PaleBlue

@Composable
internal fun adminCardSurface(): Color =
    if (isAdminDarkTheme()) MaterialTheme.colorScheme.surface else PureWhite

@Composable
fun SuperAdminScreen(
    uiState: LoyalChatUiState,
    onBack: () -> Unit,
    onInitGate: () -> Unit,
    onClaimCredentials: (username: String, password: String, confirm: String) -> Unit,
    onUnlock: (username: String, password: String) -> Unit,
    onLock: () -> Unit,
    onUpdateCredentials: (current: String, newUser: String, newPass: String, confirm: String) -> Unit,
    onRefresh: (search: String) -> Unit,
    onToggleUserStatus: (userId: String, isActive: Boolean) -> Unit,
    onToggleUserVerified: (userId: String, isVerified: Boolean) -> Unit,
    onSetUserRole: (userId: String, role: String) -> Unit,
    onPurgeUserContent: (userId: String) -> Unit,
    onDeletePost: (postId: String) -> Unit,
    onTogglePostTrending: (postId: String, isTrending: Boolean) -> Unit,
    onDeleteGroup: (groupId: String) -> Unit,
    onUpdateReportStatus: (reportId: String, status: String) -> Unit,
    onSendBroadcast: (title: String, body: String) -> Unit,
    onSaveAppSettings: (AdminAppSettings) -> Unit,
    onDismissMessages: () -> Unit,
    onConnectAccount: (email: String, password: String) -> Unit = { _, _ -> }
) {
    val adminState = uiState.superAdmin
    var selectedTab by rememberSaveable { mutableStateOf(SuperAdminNavTab.OVERVIEW) }
    var contentSegment by rememberSaveable { mutableStateOf(0) } // 0 = Posts, 1 = Groups
    var pendingConfirm by remember { mutableStateOf<PendingAdminConfirmation?>(null) }
    var showConnectDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isAuthenticated, uiState.currentUser.id) {
        onInitGate()
    }

    LaunchedEffect(uiState.isAuthenticated, uiState.currentUser.id, adminState.isUnlocked, adminState.hasAdminAccess) {
        if (adminState.isUnlocked && adminState.hasAdminAccess && uiState.isAuthenticated) {
            onRefresh("")
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
            topBar = {
                SuperAdminTopBar(
                    isUnlocked = adminState.isUnlocked,
                    isCloudConnected = adminState.isCloudConnected,
                    isLocalMode = adminState.migrationRequired,
                    isBusy = adminState.isLoading || adminState.isActionBusy,
                    onBack = onBack,
                    onRefresh = { onRefresh("") },
                    onLock = onLock
                )
            },
            bottomBar = {
                if (adminState.isGateReady && adminState.isUnlocked && !useNavRail) {
                    SuperAdminBottomBar(
                        selectedTab = selectedTab,
                        pendingReportsCount = adminState.overview.pendingReports,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                if (!adminState.isGateReady) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PrimaryBlue)
                    }
                } else if (
                    adminState.authMode == AdminAuthMode.ACCESS_DENIED ||
                    adminState.authMode == AdminAuthMode.SIGN_IN_REQUIRED ||
                    !adminState.hasAdminAccess
                ) {
                    SuperAdminRestrictedView(
                        adminState = adminState,
                        onBack = onBack
                    )
                } else if (!adminState.isUnlocked) {
                    SuperAdminGateView(
                        adminState = adminState,
                        onClaimCredentials = onClaimCredentials,
                        onUnlock = onUnlock,
                        onDismissMessages = onDismissMessages
                    )
                } else {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useNavRail) {
                            SuperAdminNavRail(
                                selectedTab = selectedTab,
                                pendingReportsCount = adminState.overview.pendingReports,
                                onSelectTab = { selectedTab = it }
                            )
                            VerticalDivider(color = adminCardBorder())
                        }

                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            AnimatedVisibility(
                                visible = adminState.isLoading || adminState.isActionBusy,
                                enter = fadeIn(tween(150)),
                                exit = fadeOut(tween(150))
                            ) {
                                LinearProgressIndicator(
                                    color = PrimaryBlue,
                                    trackColor = SoftBlueTint,
                                    modifier = Modifier.fillMaxWidth().height(2.5.dp)
                                )
                            }

                            AdaptiveContentContainer(
                                maxWidth = 1000.dp,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    AdminFeedbackBanners(
                                        errorMessage = adminState.errorMessage,
                                        infoMessage = adminState.infoMessage,
                                        onDismiss = onDismissMessages
                                    )

                                    Crossfade(
                                        targetState = selectedTab,
                                        animationSpec = tween(180),
                                        label = "admin_tab_crossfade",
                                        modifier = Modifier.weight(1f)
                                    ) { tab ->
                                        when (tab) {
                                            SuperAdminNavTab.OVERVIEW -> AdminOverviewTab(
                                                adminState = adminState,
                                                isAuthenticated = uiState.isAuthenticated,
                                                adminLabel = adminState.claimedUsernameHint.ifBlank {
                                                    uiState.currentUser.fullName.ifBlank { "superadmin" }
                                                },
                                                onConnectClick = { showConnectDialog = true },
                                                onNavigateTab = { target ->
                                                    if (target == SuperAdminNavTab.CONTENT) contentSegment = 0
                                                    selectedTab = target
                                                },
                                                onNavigateGroups = {
                                                    contentSegment = 1
                                                    selectedTab = SuperAdminNavTab.CONTENT
                                                },
                                                onRefresh = { onRefresh("") }
                                            )

                                            SuperAdminNavTab.USERS -> AdminUsersTab(
                                                adminState = adminState,
                                                isAuthenticated = uiState.isAuthenticated,
                                                currentUserId = uiState.currentUser.id,
                                                onConnectClick = { showConnectDialog = true },
                                                onToggleStatus = { user, targetActive ->
                                                    if (!targetActive) {
                                                        pendingConfirm = PendingAdminConfirmation(
                                                            title = "Suspend ${user.fullName}?",
                                                            message = "Their account will be marked inactive and taken offline. You can reactivate them anytime.",
                                                            confirmLabel = "Suspend Account",
                                                            onConfirm = { onToggleUserStatus(user.id, false) }
                                                        )
                                                    } else {
                                                        onToggleUserStatus(user.id, true)
                                                    }
                                                },
                                                onToggleVerified = { user, target ->
                                                    onToggleUserVerified(user.id, target)
                                                },
                                                onSetRole = { user, role ->
                                                    onSetUserRole(user.id, role)
                                                },
                                                onPurgeContent = { user ->
                                                    pendingConfirm = PendingAdminConfirmation(
                                                        title = "Purge content by ${user.fullName}?",
                                                        message = "All posts and comments created by this user will be removed from LoyalChat.",
                                                        confirmLabel = "Purge All",
                                                        onConfirm = { onPurgeUserContent(user.id) }
                                                    )
                                                }
                                            )

                                            SuperAdminNavTab.CONTENT -> AdminContentHubTab(
                                                selectedSegment = contentSegment,
                                                onSegmentChange = { contentSegment = it },
                                                posts = uiState.newsPosts,
                                                groups = adminState.groups,
                                                isBusy = adminState.isActionBusy,
                                                onToggleTrending = onTogglePostTrending,
                                                onDeletePost = { post ->
                                                    pendingConfirm = PendingAdminConfirmation(
                                                        title = "Remove post?",
                                                        message = "This removes the post by ${post.authorName} from feeds.",
                                                        confirmLabel = "Remove Post",
                                                        onConfirm = { onDeletePost(post.id) }
                                                    )
                                                },
                                                onDeleteGroup = { group ->
                                                    pendingConfirm = PendingAdminConfirmation(
                                                        title = "Delete \"${group.name}\"?",
                                                        message = "This permanently removes the group and its chat thread.",
                                                        confirmLabel = "Delete Group",
                                                        onConfirm = { onDeleteGroup(group.id) }
                                                    )
                                                }
                                            )

                                            SuperAdminNavTab.REPORTS -> AdminReportsTab(
                                                reports = adminState.reports,
                                                isBusy = adminState.isActionBusy,
                                                onUpdateStatus = onUpdateReportStatus
                                            )

                                            SuperAdminNavTab.SYSTEM -> AdminSystemTab(
                                                adminState = adminState,
                                                onSendBroadcast = onSendBroadcast,
                                                onSaveAppSettings = onSaveAppSettings,
                                                onUpdateCredentials = onUpdateCredentials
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
    }

    pendingConfirm?.let { dialog ->
        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            shape = RoundedCornerShape(22.dp),
            containerColor = adminCardSurface(),
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (dialog.isDestructive) SoftRedSurface else SoftBlueTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = if (dialog.isDestructive) MissedCallRed else PrimaryBlue
                    )
                }
            },
            title = {
                Text(
                    text = dialog.title,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = dialog.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val action = dialog.onConfirm
                        pendingConfirm = null
                        action()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = if (dialog.isDestructive) {
                        ButtonDefaults.buttonColors(containerColor = MissedCallRed, contentColor = PureWhite)
                    } else {
                        ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite)
                    },
                    modifier = Modifier.testTag("super_admin_confirm_dialog_button")
                ) {
                    Text(dialog.confirmLabel, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirm = null }) {
                    Text("Cancel", fontWeight = FontWeight.Medium)
                }
            }
        )
    }
    if (showConnectDialog) {
        var emailInput by rememberSaveable { mutableStateOf(uiState.authEmail) }
        var passInput by rememberSaveable { mutableStateOf("") }
        var showPass by rememberSaveable { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showConnectDialog = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = adminCardSurface(),
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SoftBlueTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.CloudDone, contentDescription = null, tint = PrimaryBlue)
                }
            },
            title = {
                Text("Connect Live Database", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Sign in with your LoyalChat email and password to load all real users, posts, messages, groups, calls, and reports from Supabase.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email") },
                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth().testTag("super_admin_connect_email")
                    )
                    OutlinedTextField(
                        value = passInput,
                        onValueChange = { passInput = it },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    imageVector = if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPass) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth().testTag("super_admin_connect_password")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConnectDialog = false
                        onConnectAccount(emailInput, passInput)
                    },
                    enabled = emailInput.isNotBlank() && passInput.isNotBlank() && !adminState.isActionBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                    modifier = Modifier.testTag("super_admin_connect_submit")
                ) {
                    Text("Connect & Sync", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConnectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SuperAdminTopBar(
    isUnlocked: Boolean,
    isCloudConnected: Boolean,
    isLocalMode: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLock: () -> Unit
) {
    val dark = isAdminDarkTheme()
    Surface(
        color = MaterialTheme.colorScheme.background,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LoyalChatPrimaryGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Super Admin",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !isUnlocked -> GoldBadge
                                        isCloudConnected -> Color(0xFF22C55E)
                                        isLocalMode -> SkyBlue
                                        else -> Color(0xFF22C55E)
                                    }
                                )
                        )
                        Text(
                            text = when {
                                !isUnlocked -> "Locked • Verification required"
                                isCloudConnected && !isLocalMode -> "Full Cloud • Synced"
                                isCloudConnected -> "Live Data • Connected"
                                else -> "Offline • Connect to sync"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isUnlocked) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isBusy,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (dark) MaterialTheme.colorScheme.surfaceVariant else PaleBlue)
                            .testTag("super_admin_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh dashboard",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (dark) MissedCallRed.copy(alpha = 0.18f) else SoftRedSurface,
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onLock)
                            .testTag("super_admin_lock_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Lock console",
                                tint = MissedCallRed,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Lock",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MissedCallRed
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                }
            }
            HorizontalDivider(thickness = 1.dp, color = adminCardBorder().copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun SuperAdminBottomBar(
    selectedTab: SuperAdminNavTab,
    pendingReportsCount: Int,
    onSelectTab: (SuperAdminNavTab) -> Unit
) {
    Surface(
        color = adminCardSurface(),
        tonalElevation = 2.dp,
        shadowElevation = 6.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            HorizontalDivider(thickness = 0.8.dp, color = adminCardBorder().copy(alpha = 0.8f))
            NavigationBar(
                containerColor = adminCardSurface(),
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier.height(66.dp)
            ) {
                SuperAdminNavTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier.testTag("super_admin_tab_${tab.tag}"),
                        icon = {
                            if (tab == SuperAdminNavTab.REPORTS && pendingReportsCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = MissedCallRed, contentColor = PureWhite) {
                                            Text(if (pendingReportsCount > 9) "9+" else pendingReportsCount.toString())
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PrimaryBlue,
                            selectedTextColor = PrimaryBlue,
                            indicatorColor = if (isAdminDarkTheme()) PrimaryBlue.copy(alpha = 0.22f) else SoftBlueTint,
                            unselectedIconColor = SecondaryText,
                            unselectedTextColor = SecondaryText
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SuperAdminNavRail(
    selectedTab: SuperAdminNavTab,
    pendingReportsCount: Int,
    onSelectTab: (SuperAdminNavTab) -> Unit
) {
    NavigationRail(
        containerColor = adminCardSurface(),
        modifier = Modifier.fillMaxHeight().padding(top = 12.dp)
    ) {
        SuperAdminNavTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                modifier = Modifier.padding(vertical = 4.dp).testTag("super_admin_tab_${tab.tag}"),
                icon = {
                    if (tab == SuperAdminNavTab.REPORTS && pendingReportsCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = MissedCallRed, contentColor = PureWhite) {
                                    Text(if (pendingReportsCount > 9) "9+" else pendingReportsCount.toString())
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                        }
                    } else {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label
                        )
                    }
                },
                label = {
                    Text(
                        text = tab.label,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = PrimaryBlue,
                    selectedTextColor = PrimaryBlue,
                    indicatorColor = if (isAdminDarkTheme()) PrimaryBlue.copy(alpha = 0.22f) else SoftBlueTint,
                    unselectedIconColor = SecondaryText,
                    unselectedTextColor = SecondaryText
                )
            )
        }
    }
}

@Composable
private fun SuperAdminRestrictedView(
    adminState: SuperAdminUiState,
    onBack: () -> Unit
) {
    val isSignInRequired = adminState.authMode == AdminAuthMode.SIGN_IN_REQUIRED
    val dark = isAdminDarkTheme()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Foreground clear access-denied notice card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("super_admin_access_denied_card"),
                shape = RoundedCornerShape(24.dp),
                color = adminCardSurface(),
                border = BorderStroke(
                    1.dp,
                    if (isSignInRequired) adminCardBorder() else MissedCallRed.copy(alpha = 0.28f)
                ),
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSignInRequired) SecondaryText.copy(alpha = 0.14f)
                                else MissedCallRed.copy(alpha = if (dark) 0.22f else 0.10f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Restricted access",
                            tint = if (isSignInRequired) SecondaryText else MissedCallRed,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isSignInRequired) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MissedCallRed.copy(alpha = 0.12f)
                        }
                    ) {
                        Text(
                            text = if (isSignInRequired) "SIGN IN REQUIRED" else "RESTRICTED • NO ACCESS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = if (isSignInRequired) SecondaryText else MissedCallRed,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = if (isSignInRequired) {
                            "Admin Sign-In Required"
                        } else {
                            "No Access to Admin Panel"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = adminState.accessDeniedReason ?: if (isSignInRequired) {
                            "Please sign in with the authorized administrator account first to access the Super Admin panel."
                        } else {
                            "Another account currently controls the Super Admin panel. Only the authorized administrator can create credentials or open these controls."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText,
                        textAlign = TextAlign.Center
                    )

                    if (adminState.activeAccountLabel.isNotBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = SecondaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Signed in as ${adminState.activeAccountLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SecondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    Button(
                        onClick = onBack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("super_admin_denied_back_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryBlue,
                            contentColor = PureWhite
                        )
                    ) {
                        Text(
                            text = "Go Back",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Faded, non-interactive preview representing the locked admin console
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(0.32f),
                shape = RoundedCornerShape(20.dp),
                color = adminCardSurface(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = SecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Admin Console Locked",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SecondaryText
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf("Users", "Content", "Reports", "System").forEach { label ->
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SecondaryText,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Admin Setup & Login Disabled")
                    }
                }
            }
        }
    }
}

@Composable
private fun SuperAdminGateView(
    adminState: SuperAdminUiState,
    onClaimCredentials: (username: String, password: String, confirm: String) -> Unit,
    onUnlock: (username: String, password: String) -> Unit,
    onDismissMessages: () -> Unit
) {
    val isSetup = adminState.authMode == AdminAuthMode.UNCLAIMED_SETUP
    val clipboard = LocalClipboardManager.current
    val dark = isAdminDarkTheme()

    var username by rememberSaveable(adminState.claimedUsernameHint, isSetup) {
        mutableStateOf(if (isSetup) "superadmin" else adminState.claimedUsernameHint)
    }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var showConfirmPassword by rememberSaveable { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf(false) }

    val isLockedOut = adminState.lockoutRemainingSeconds > 0
    val strengthScore = remember(password) {
        var score = 0
        if (password.length >= 8) score++
        if (password.length >= 12) score++
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() } || password.any { !it.isLetterOrDigit() }) score++
        score
    }
    val submitAction: () -> Unit = {
        if (isSetup) onClaimCredentials(username, password, confirmPassword)
        else onUnlock(username, password)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = adminFieldFill(),
        unfocusedContainerColor = adminFieldFill(),
        disabledContainerColor = adminFieldFill().copy(alpha = 0.6f),
        focusedBorderColor = PrimaryBlue,
        unfocusedBorderColor = adminCardBorder(),
        cursorColor = PrimaryBlue
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Brand emblem & hero headline
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(PrimaryBlue.copy(alpha = if (dark) 0.2f else 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .shadow(10.dp, RoundedCornerShape(20.dp), ambientColor = PrimaryBlue, spotColor = PrimaryBlue)
                    .clip(RoundedCornerShape(20.dp))
                    .background(LoyalChatPrimaryGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = if (isSetup) "Setup Admin Console" else "Welcome Back, Admin",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = when (adminState.authMode) {
                AdminAuthMode.ENV_SECRET -> "Managed securely via project Secrets"
                AdminAuthMode.CLAIMED_LOCAL -> "Enter your credentials to unlock controls"
                AdminAuthMode.UNCLAIMED_SETUP -> "Create your administrator login (locked to your account)"
                AdminAuthMode.SIGN_IN_REQUIRED -> "Sign in with the authorized account first"
                AdminAuthMode.ACCESS_DENIED -> "You do not have access to this console"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText
        )

        Spacer(Modifier.height(20.dp))

        // Main Auth Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 450.dp)
                .shadow(
                    elevation = if (dark) 2.dp else 12.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = PrimaryBlue.copy(alpha = 0.08f),
                    spotColor = DeepNavy.copy(alpha = 0.12f)
                ),
            shape = RoundedCornerShape(24.dp),
            color = adminCardSurface(),
            border = BorderStroke(1.dp, adminCardBorder())
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                AdminFeedbackBanners(
                    errorMessage = adminState.errorMessage,
                    infoMessage = adminState.infoMessage,
                    onDismiss = onDismissMessages,
                    compact = true
                )

                // Username field
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "ADMIN USERNAME",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = SecondaryText
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = {
                            username = it
                            if (adminState.errorMessage != null) onDismissMessages()
                        },
                        placeholder = { Text(if (isSetup) "superadmin" else "Enter username") },
                        leadingIcon = {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                        },
                        singleLine = true,
                        enabled = !adminState.isActionBusy && !isLockedOut,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("super_admin_username_input")
                    )
                }

                // Password field + quick Generate / Copy pill for setup
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PASSWORD",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp,
                            color = SecondaryText
                        )
                        if (isSetup) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (dark) PrimaryBlue.copy(alpha = 0.22f) else SoftBlueTint,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val generated = LocalAdminCredentialStore.generateStrongPassword(12)
                                            password = generated
                                            confirmPassword = generated
                                            showPassword = true
                                            showConfirmPassword = true
                                            copiedNotice = false
                                            if (adminState.errorMessage != null) onDismissMessages()
                                        }
                                        .testTag("super_admin_generate_password_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.Key, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(13.dp))
                                        Text(
                                            text = "Generate",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryBlue
                                        )
                                    }
                                }
                                if (password.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (copiedNotice) Color(0xFF22C55E).copy(alpha = 0.16f) else adminFieldFill(),
                                        border = BorderStroke(1.dp, if (copiedNotice) Color(0xFF22C55E) else adminCardBorder()),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                clipboard.setText(AnnotatedString("Username: ${username.trim()}\nPassword: $password"))
                                                copiedNotice = true
                                            }
                                            .testTag("super_admin_copy_credentials_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (copiedNotice) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                                                contentDescription = "Copy credentials",
                                                tint = if (copiedNotice) Color(0xFF16A34A) else SecondaryText,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = if (copiedNotice) "Copied" else "Copy",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (copiedNotice) Color(0xFF16A34A) else SecondaryText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            copiedNotice = false
                            if (adminState.errorMessage != null) onDismissMessages()
                        },
                        placeholder = { Text(if (isSetup) "Minimum 8 characters" else "Enter password") },
                        leadingIcon = {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                        },
                        singleLine = true,
                        enabled = !adminState.isActionBusy && !isLockedOut,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                modifier = Modifier.testTag("super_admin_toggle_password")
                            ) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password",
                                    tint = SecondaryText
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = if (isSetup) ImeAction.Next else ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { if (!isSetup) submitAction() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("super_admin_password_input")
                    )

                    if (isSetup && password.isNotEmpty()) {
                        val barColor = when (strengthScore) {
                            0, 1 -> MissedCallRed
                            2 -> GoldBadge
                            3 -> SkyBlue
                            else -> Color(0xFF22C55E)
                        }
                        val strengthLabel = when (strengthScore) {
                            0, 1 -> "Weak"
                            2 -> "Fair"
                            3 -> "Good"
                            else -> "Strong"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            repeat(4) { idx ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(if (idx < strengthScore) barColor else adminCardBorder())
                                )
                            }
                            Text(
                                text = strengthLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = barColor
                            )
                        }
                    }
                }

                if (isSetup) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "CONFIRM PASSWORD",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp,
                            color = SecondaryText
                        )
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = {
                                confirmPassword = it
                                if (adminState.errorMessage != null) onDismissMessages()
                            },
                            placeholder = { Text("Re-enter password") },
                            leadingIcon = {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                            },
                            singleLine = true,
                            enabled = !adminState.isActionBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showConfirmPassword = !showConfirmPassword }) {
                                    Icon(
                                        imageVector = if (showConfirmPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showConfirmPassword) "Hide confirm password" else "Show confirm password",
                                        tint = SecondaryText
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitAction() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("super_admin_confirm_password_input")
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                // Gradient Primary CTA Button
                AdminGradientButton(
                    text = when {
                        isLockedOut -> "Locked (${adminState.lockoutRemainingSeconds}s)"
                        isSetup -> "Create & Unlock Console"
                        else -> "Unlock Console"
                    },
                    isLoading = adminState.isActionBusy,
                    enabled = !adminState.isActionBusy && !isLockedOut,
                    onClick = submitAction,
                    trailingIcon = if (!isLockedOut) Icons.AutoMirrored.Filled.ArrowForward else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("super_admin_unlock_button")
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Compact Security Trust Strip
        Row(
            modifier = Modifier.widthIn(max = 450.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            TrustPill(Icons.Filled.Security, "Salted Hash")
            TrustPill(Icons.Filled.Lock, "Auto-Lock")
            TrustPill(Icons.Filled.Shield, "5-Try Shield")
        }

        if (isSetup) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "You can update your username & password anytime inside System → Credentials.",
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryText,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun TrustPill(icon: ImageVector, label: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = adminFieldFill(),
        border = BorderStroke(0.8.dp, adminCardBorder())
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(13.dp))
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = SecondaryText)
        }
    }
}

@Composable
internal fun AdminGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null
) {
    val bgBrush = if (enabled) {
        LoyalChatPrimaryGradient
    } else {
        Brush.linearGradient(listOf(SecondaryText.copy(alpha = 0.35f), SecondaryText.copy(alpha = 0.35f)))
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(bgBrush)
            .clickable(enabled = enabled && !isLoading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(21.dp),
                strokeWidth = 2.4.dp,
                color = PureWhite
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(leadingIcon, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    color = PureWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (trailingIcon != null) {
                    Spacer(Modifier.width(8.dp))
                    Icon(trailingIcon, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
internal fun AdminFeedbackBanners(
    errorMessage: String?,
    infoMessage: String?,
    onDismiss: () -> Unit,
    compact: Boolean = false
) {
    val outerPadding = if (compact) PaddingValues(0.dp) else PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp)
    val dark = isAdminDarkTheme()

    if (!errorMessage.isNullOrBlank()) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(outerPadding),
            shape = RoundedCornerShape(14.dp),
            color = if (dark) MissedCallRed.copy(alpha = 0.18f) else SoftRedSurface,
            border = BorderStroke(1.dp, MissedCallRed.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = MissedCallRed, modifier = Modifier.size(18.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (dark) Color(0xFFFFB4AB) else MissedCallRed,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Dismiss error", tint = MissedCallRed, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
    if (!infoMessage.isNullOrBlank()) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(outerPadding),
            shape = RoundedCornerShape(14.dp),
            color = if (dark) PrimaryBlue.copy(alpha = 0.2f) else SoftBlueTint,
            border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                Text(
                    text = infoMessage,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (dark) SkyBlue else DeepNavy,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Dismiss notice", tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    adminState: SuperAdminUiState,
    isAuthenticated: Boolean,
    adminLabel: String,
    onConnectClick: () -> Unit,
    onNavigateTab: (SuperAdminNavTab) -> Unit,
    onNavigateGroups: () -> Unit,
    onRefresh: () -> Unit
) {
    val stats: AdminOverviewStats = adminState.overview
    val dark = isAdminDarkTheme()

    data class MetricTile(val label: String, val value: Int, val icon: ImageVector, val color: Color)
    val detailMetrics = listOf(
        MetricTile("Verified", stats.verifiedUsers, Icons.Filled.Verified, PrimaryBlue),
        MetricTile("Suspended", stats.suspendedUsers, Icons.Filled.Block, if (stats.suspendedUsers > 0) MissedCallRed else SecondaryText),
        MetricTile("Posts", stats.totalPosts, Icons.AutoMirrored.Filled.Article, OutgoingCallTeal),
        MetricTile("Comments", stats.totalComments, Icons.AutoMirrored.Filled.Chat, SkyBlue),
        MetricTile("Messages", stats.totalMessages, Icons.AutoMirrored.Filled.Chat, Color(0xFF6366F1)),
        MetricTile("Groups", stats.totalGroups, Icons.Filled.Groups, Color(0xFF0EA5E9)),
        MetricTile("Calls", stats.totalCalls, Icons.Filled.Call, Color(0xFF10B981)),
        MetricTile("All Reports", stats.totalReports, Icons.Filled.Flag, if (stats.pendingReports > 0) GoldBadge else SecondaryText)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 0. If opened before regular Firebase sign-in, offer one-tap live database connection
        if (!isAuthenticated) {
            item {
                ConnectLiveDatabaseCard(onConnectClick = onConnectClick)
            }
        }

        // 1. Hero Command Banner (Matches LoyalChat's flagship blue gradient banner)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = if (dark) 4.dp else 12.dp,
                        shape = RoundedCornerShape(24.dp),
                        ambientColor = PrimaryBlue,
                        spotColor = PrimaryBlue.copy(alpha = 0.45f)
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .background(LoyalChatHeroGradient)
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(
                        color = PureWhite.copy(alpha = 0.08f),
                        radius = size.height * 0.65f,
                        center = Offset(size.width * 0.92f, size.height * 0.15f)
                    )
                    drawCircle(
                        color = PureWhite.copy(alpha = 0.05f),
                        radius = size.height * 0.48f,
                        center = Offset(size.width * 0.12f, size.height * 0.95f)
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = PureWhite.copy(alpha = 0.18f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (adminState.isCloudConnected) Color(0xFF4ADE80) else Color(0xFFFDE047))
                                    )
                                    Text(
                                        text = when {
                                            adminState.isCloudConnected && !adminState.migrationRequired -> "Full Cloud Admin"
                                            adminState.isCloudConnected -> "Live Supabase Data"
                                            else -> "Not Signed In"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PureWhite
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Command Center",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = PureWhite
                            )
                            Text(
                                text = "Signed in as @$adminLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite.copy(alpha = 0.85f)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PureWhite.copy(alpha = 0.18f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !adminState.isLoading, onClick = onRefresh)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Sync", tint = PureWhite, modifier = Modifier.size(16.dp))
                                Text("Sync", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                            }
                        }
                    }

                    // Headline 3-Stat Strip
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PureWhite.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HeroMetricCell("Users", stats.totalUsers.toString(), Modifier.weight(1f))
                            Box(Modifier.width(1.dp).height(28.dp).background(PureWhite.copy(alpha = 0.25f)))
                            HeroMetricCell("Online", stats.onlineUsers.toString(), Modifier.weight(1f))
                            Box(Modifier.width(1.dp).height(28.dp).background(PureWhite.copy(alpha = 0.25f)))
                            HeroMetricCell("Reports", stats.pendingReports.toString(), Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 2. Quick Actions Row (4 Native Android Rounded Tiles)
        item {
            SectionTitleRow("Quick Actions")
            Spacer(Modifier.height(10.dp))
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useTwoByTwo = maxWidth < 360.dp
                if (useTwoByTwo) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuickTile("Users", Icons.Filled.People, PrimaryBlue, { onNavigateTab(SuperAdminNavTab.USERS) }, Modifier.weight(1f))
                            QuickTile("Posts", Icons.AutoMirrored.Filled.Article, OutgoingCallTeal, { onNavigateTab(SuperAdminNavTab.CONTENT) }, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuickTile("Groups", Icons.Filled.Groups, Color(0xFF0EA5E9), onNavigateGroups, Modifier.weight(1f))
                            QuickTile("Broadcast", Icons.Filled.Campaign, GoldBadge, { onNavigateTab(SuperAdminNavTab.SYSTEM) }, Modifier.weight(1f))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickTile("Users", Icons.Filled.People, PrimaryBlue, { onNavigateTab(SuperAdminNavTab.USERS) }, Modifier.weight(1f))
                        QuickTile("Posts", Icons.AutoMirrored.Filled.Article, OutgoingCallTeal, { onNavigateTab(SuperAdminNavTab.CONTENT) }, Modifier.weight(1f))
                        QuickTile("Groups", Icons.Filled.Groups, Color(0xFF0EA5E9), onNavigateGroups, Modifier.weight(1f))
                        QuickTile("Broadcast", Icons.Filled.Campaign, GoldBadge, { onNavigateTab(SuperAdminNavTab.SYSTEM) }, Modifier.weight(1f))
                    }
                }
            }
        }

        // 3. Activity Distribution Bar & Metric Grid
        item {
            SectionTitleRow("Platform Metrics")
            Spacer(Modifier.height(10.dp))

            val totalVolume = (stats.totalUsers + stats.totalPosts + stats.totalMessages + stats.totalGroups).coerceAtLeast(1)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = adminCardSurface(),
                border = BorderStroke(1.dp, adminCardBorder()),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Activity Mix",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(adminFieldFill()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val segments = listOf(
                            stats.totalUsers to PrimaryBlue,
                            stats.totalPosts to OutgoingCallTeal,
                            stats.totalMessages to Color(0xFF6366F1),
                            stats.totalGroups to Color(0xFF10B981)
                        ).filter { it.first > 0 }
                        if (segments.isEmpty()) {
                            Box(Modifier.fillMaxSize().background(adminCardBorder()))
                        } else {
                            segments.forEach { (count, color) ->
                                Box(
                                    modifier = Modifier
                                        .weight((count.toFloat() / totalVolume.toFloat()).coerceAtLeast(0.06f))
                                        .fillMaxHeight()
                                        .background(color)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        LegendDot("Users", PrimaryBlue)
                        LegendDot("Posts", OutgoingCallTeal)
                        LegendDot("Messages", Color(0xFF6366F1))
                        LegendDot("Groups", Color(0xFF10B981))
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cols = if (maxWidth >= 660.dp) 4 else 2
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    detailMetrics.chunked(cols).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { metric ->
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(18.dp),
                                    color = adminCardSurface(),
                                    border = BorderStroke(1.dp, adminCardBorder())
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(metric.color.copy(alpha = if (dark) 0.22f else 0.12f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(metric.icon, contentDescription = null, tint = metric.color, modifier = Modifier.size(20.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = metric.value.toString(),
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = metric.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SecondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        // 4. Live System Health Card
        item {
            SectionTitleRow(
                title = "System Health",
                actionLabel = "Configure",
                onAction = { onNavigateTab(SuperAdminNavTab.SYSTEM) }
            )
            Spacer(Modifier.height(10.dp))
            val s = adminState.appSettings
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = adminCardSurface(),
                border = BorderStroke(1.dp, adminCardBorder())
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HealthTile("Maintenance", if (s.maintenanceMode) "ON" else "OFF", s.maintenanceMode, Modifier.weight(1f))
                        HealthTile("Sign-Ups", if (s.allowRegistrations) "Open" else "Paused", !s.allowRegistrations, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HealthTile("Media", if (s.allowMediaUploads) "Active" else "Off", !s.allowMediaUploads, Modifier.weight(1f))
                        HealthTile("Calls", if (s.allowCalls) "Active" else "Off", !s.allowCalls, Modifier.weight(1f))
                    }
                    if (s.announcementBanner.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (dark) PrimaryBlue.copy(alpha = 0.18f) else PaleBlue,
                            border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Campaign, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                                Text(
                                    text = s.announcementBanner,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = PrimaryBlue,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Recent Audit Activity Preview
        if (adminState.auditLogs.isNotEmpty()) {
            item {
                SectionTitleRow(
                    title = "Recent Activity",
                    actionLabel = "View all",
                    onAction = { onNavigateTab(SuperAdminNavTab.SYSTEM) }
                )
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = adminCardSurface(),
                    border = BorderStroke(1.dp, adminCardBorder())
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        adminState.auditLogs.take(3).forEachIndexed { idx, log ->
                            if (idx > 0) HorizontalDivider(color = adminCardBorder().copy(alpha = 0.6f))
                            AuditLogCompactRow(log)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun HeroMetricCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = PureWhite
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            color = PureWhite.copy(alpha = 0.85f),
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun QuickTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isAdminDarkTheme()
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = adminCardSurface(),
        border = BorderStroke(1.dp, adminCardBorder()),
        shadowElevation = if (dark) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = if (dark) 0.22f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, fontSize = 11.5.sp, color = SecondaryText, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun HealthTile(label: String, status: String, warning: Boolean, modifier: Modifier = Modifier) {
    val dark = isAdminDarkTheme()
    val dotColor = if (warning) MissedCallRed else Color(0xFF22C55E)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = adminFieldFill()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = if (dark) MaterialTheme.colorScheme.onSurface else DeepNavy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                Text(
                    text = status,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (warning) MissedCallRed else Color(0xFF16A34A)
                )
            }
        }
    }
}

@Composable
internal fun SectionTitleRow(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = PrimaryBlue
                )
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminUsersTab(
    adminState: SuperAdminUiState,
    isAuthenticated: Boolean,
    currentUserId: String,
    onConnectClick: () -> Unit,
    onToggleStatus: (AdminUserRecord, Boolean) -> Unit,
    onToggleVerified: (AdminUserRecord, Boolean) -> Unit,
    onSetRole: (AdminUserRecord, String) -> Unit,
    onPurgeContent: (AdminUserRecord) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    var selectedUserForSheet by remember { mutableStateOf<AdminUserRecord?>(null) }

    // Keep sheet user synced if state updates while open
    val activeSheetUser = selectedUserForSheet?.let { sel ->
        adminState.users.find { it.id == sel.id } ?: sel
    }

    val filtered = remember(adminState.users, query, filter) {
        val q = query.trim().lowercase()
        adminState.users.filter { u ->
            val matchesFilter = when (filter) {
                "online" -> u.isOnline && u.isActive
                "verified" -> u.isVerified
                "suspended" -> !u.isActive
                "admins" -> u.appRole != "user"
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                u.fullName.lowercase().contains(q) ||
                u.username.lowercase().contains(q) ||
                u.contact.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AdminPillSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search name, @username, or email",
                testTag = "super_admin_users_search"
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "all" to "All (${adminState.users.size})",
                    "online" to "Online",
                    "verified" to "Verified",
                    "admins" to "Staff",
                    "suspended" to "Suspended"
                ).forEach { (key, label) ->
                    AdminFilterPill(
                        label = label,
                        selected = filter == key,
                        onClick = { filter = key }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        if (!isAuthenticated) {
            item {
                ConnectLiveDatabaseCard(onConnectClick = onConnectClick)
            }
        }

        if (filtered.isEmpty()) {
            item {
                AdminEmptyState(
                    icon = Icons.Filled.People,
                    title = if (isAuthenticated) "No users matched" else "Database not connected yet",
                    subtitle = if (isAuthenticated) "Try adjusting your search or filter pill."
                    else "Tap Connect Account above to load all real registered users."
                )
            }
        } else {
            items(filtered, key = { it.id }) { user ->
                AdminUserRowCard(
                    user = user,
                    isSelf = user.id == currentUserId,
                    onManageClick = { selectedUserForSheet = user }
                )
            }
        }
    }

    if (activeSheetUser != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val isSelf = activeSheetUser.id == currentUserId

        ModalBottomSheet(
            onDismissRequest = { selectedUserForSheet = null },
            sheetState = sheetState,
            containerColor = adminCardSurface(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AdminUserAvatar(activeSheetUser, size = 52.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = activeSheetUser.fullName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (activeSheetUser.isVerified) {
                                Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            text = buildString {
                                if (activeSheetUser.username.isNotBlank()) append("@${activeSheetUser.username}")
                                if (activeSheetUser.contact.isNotBlank()) {
                                    if (isNotEmpty()) append(" • ")
                                    append(activeSheetUser.contact)
                                }
                            }.ifBlank { activeSheetUser.id.take(10) },
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryText
                        )
                    }
                    AdminStatusChip(
                        text = if (activeSheetUser.isActive) "Active" else "Suspended",
                        containerColor = if (activeSheetUser.isActive) SoftBlueTint else SoftRedSurface,
                        contentColor = if (activeSheetUser.isActive) PrimaryBlue else MissedCallRed
                    )
                }

                HorizontalDivider(color = adminCardBorder())

                // Role segmented selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ACCOUNT ROLE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = SecondaryText
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(adminFieldFill())
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("user" to "User", "moderator" to "Moderator", "super_admin" to "Admin").forEach { (roleKey, label) ->
                            val isSelected = activeSheetUser.appRole == roleKey
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) PrimaryBlue else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isSelf && !adminState.isActionBusy) {
                                        if (!isSelected) onSetRole(activeSheetUser, roleKey)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) PureWhite else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Action tiles
                SheetActionTile(
                    icon = Icons.Filled.Verified,
                    tint = PrimaryBlue,
                    title = if (activeSheetUser.isVerified) "Remove Verified Badge" else "Grant Verified Badge",
                    subtitle = if (activeSheetUser.isVerified) "Revoke official blue checkmark" else "Display official blue checkmark on profile",
                    enabled = !adminState.isActionBusy,
                    onClick = {
                        onToggleVerified(activeSheetUser, !activeSheetUser.isVerified)
                        selectedUserForSheet = null
                    }
                )

                SheetActionTile(
                    icon = if (activeSheetUser.isActive) Icons.Filled.Block else Icons.Filled.CheckCircle,
                    tint = if (activeSheetUser.isActive) MissedCallRed else Color(0xFF16A34A),
                    title = if (activeSheetUser.isActive) "Suspend Account" else "Reactivate Account",
                    subtitle = if (isSelf) "You cannot suspend your own account"
                    else if (activeSheetUser.isActive) "Disable account activity and set offline"
                    else "Restore account access immediately",
                    enabled = !isSelf && !adminState.isActionBusy,
                    onClick = {
                        val target = !activeSheetUser.isActive
                        selectedUserForSheet = null
                        onToggleStatus(activeSheetUser, target)
                    }
                )

                SheetActionTile(
                    icon = Icons.Filled.DeleteSweep,
                    tint = MissedCallRed,
                    title = "Purge All Posts & Comments",
                    subtitle = "Remove all public content authored by this user",
                    enabled = !adminState.isActionBusy,
                    onClick = {
                        selectedUserForSheet = null
                        onPurgeContent(activeSheetUser)
                    }
                )

                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun SheetActionTile(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = adminFieldFill().copy(alpha = if (enabled) 1f else 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else SecondaryText
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText
                )
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = SecondaryText)
        }
    }
}

@Composable
private fun AdminUserRowCard(
    user: AdminUserRecord,
    isSelf: Boolean,
    onManageClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onManageClick),
        shape = RoundedCornerShape(18.dp),
        color = adminCardSurface(),
        border = BorderStroke(
            width = 1.dp,
            color = if (!user.isActive) MissedCallRed.copy(alpha = 0.4f) else adminCardBorder()
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AdminUserAvatar(user, size = 46.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = user.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (user.isVerified) {
                        Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                    }
                    if (isSelf) {
                        AdminStatusChip("You", SoftBlueTint, PrimaryBlue)
                    }
                }
                Text(
                    text = buildString {
                        if (user.username.isNotBlank()) append("@${user.username}")
                        if (user.contact.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(user.contact)
                        }
                    }.ifBlank { user.id.take(8) },
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!user.isActive) {
                        AdminStatusChip("Suspended", SoftRedSurface, MissedCallRed)
                    }
                    if (user.appRole != "user") {
                        AdminStatusChip(
                            text = if (user.appRole == "super_admin") "Super Admin" else "Moderator",
                            containerColor = GoldBadge.copy(alpha = 0.16f),
                            contentColor = Color(0xFFB45309)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(adminFieldFill()),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.MoreHoriz, contentDescription = "Manage ${user.fullName}", tint = PrimaryBlue, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun AdminUserAvatar(user: AdminUserRecord, size: Dp) {
    Box(modifier = Modifier.size(size)) {
        if (user.avatarUrl.isNotBlank()) {
            AsyncImage(
                model = user.avatarUrl,
                contentDescription = user.fullName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(LoyalChatPrimaryGradient),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = user.fullName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite
                )
            }
        }
        if (user.isOnline && user.isActive) {
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(Color(0xFF22C55E))
                    .border(2.dp, adminCardSurface(), CircleShape)
            )
        }
    }
}

@Composable
internal fun AdminPillSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = SecondaryText, fontSize = 14.sp) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(20.dp)) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = SecondaryText, modifier = Modifier.size(18.dp))
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(999.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = adminFieldFill(),
            unfocusedContainerColor = adminFieldFill(),
            focusedBorderColor = PrimaryBlue,
            unfocusedBorderColor = adminCardBorder(),
            cursorColor = PrimaryBlue
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
internal fun AdminFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) PrimaryBlue else adminCardSurface(),
        border = BorderStroke(1.dp, if (selected) PrimaryBlue else adminCardBorder()),
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun AdminStatusChip(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
internal fun AdminEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = RoundedCornerShape(22.dp),
        color = adminFieldFill(),
        border = BorderStroke(1.dp, adminCardBorder())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(PrimaryBlue.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )
        }
    }
}

@Composable
private fun ConnectLiveDatabaseCard(
    onConnectClick: () -> Unit
) {
    val dark = isAdminDarkTheme()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = adminCardSurface(),
        border = BorderStroke(1.dp, GoldBadge.copy(alpha = if (dark) 0.45f else 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(GoldBadge.copy(alpha = if (dark) 0.2f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = GoldBadge,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Connect to Load Live Data",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Sign in with your LoyalChat account to view and manage real users, posts, groups, messages, calls, and reports.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                }
            }

            Button(
                onClick = onConnectClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryBlue,
                    contentColor = PureWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("super_admin_connect_card_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudDone,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Connect Account",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

