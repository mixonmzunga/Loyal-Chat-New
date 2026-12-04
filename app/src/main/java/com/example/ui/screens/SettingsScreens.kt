package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppearancePreferences
import com.example.model.NotificationPreferences
import com.example.model.PrivacyPreferences
import com.example.state.LoyalChatUiState
import com.example.ui.components.AppHeader
import com.example.ui.components.ContactCard
import com.example.ui.components.LoyalChatLogo
import com.example.ui.components.LoyalChatWordmark
import com.example.ui.components.LoyalSetupNoticeBanner
import com.example.ui.components.SettingsItem
import com.example.ui.components.SettingsToggleItem
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.LoyalChatAppBackground
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftRedSurface

@Composable
fun SettingsScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onAccountInfoClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    onNotificationSettingsClick: () -> Unit,
    onAppearanceClick: () -> Unit,
    onHelpSupportClick: () -> Unit,
    onAboutClick: () -> Unit,
    onTermsClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onLogoutConfirm: () -> Unit,
    onDeleteAccountConfirm: () -> Unit = {}
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = "Settings", onBackClick = onBackClick)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!state.isBackendConfigured) {
                    item {
                        LoyalSetupNoticeBanner(
                            message = "Supabase URL / publishable key is not configured in BuildConfig secrets."
                        )
                    }
                }
                item { SettingsSectionHeader("ACCOUNT") }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Edit,
                        title = "Edit Profile",
                        subtitle = "${state.currentUser.fullName} (${state.currentUser.username})",
                        onClick = onEditProfileClick
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Phone,
                        title = "Phone Number",
                        subtitle = state.currentUser.phone,
                        onClick = onAccountInfoClick
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Badge,
                        title = "Account Information",
                        subtitle = "Profile details & verification status",
                        onClick = onAccountInfoClick
                    )
                }

                item { SettingsSectionHeader("PRIVACY") }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Visibility,
                        title = "Last Seen",
                        subtitle = state.privacyPrefs.lastSeenVisibility,
                        onClick = onPrivacyClick
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Lock,
                        title = "Profile Visibility",
                        subtitle = state.privacyPrefs.profilePhotoVisibility,
                        onClick = onPrivacyClick
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Block,
                        title = "Blocked Users",
                        subtitle = "${state.blockedUserIds.size} blocked accounts",
                        onClick = onPrivacyClick
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Shield,
                        title = "Privacy Settings",
                        subtitle = "Manage read receipts & group invites",
                        onClick = onPrivacyClick
                    )
                }

                item { SettingsSectionHeader("NOTIFICATIONS") }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Notifications,
                        title = "Message, Call & News Notifications",
                        subtitle = "Configure alerts and sounds",
                        onClick = onNotificationSettingsClick
                    )
                }

                item { SettingsSectionHeader("APPEARANCE") }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Palette,
                        title = "Theme",
                        subtitle = if (state.appearancePrefs.darkMode) "Dark Navy" else "Sky Blue Light",
                        onClick = onAppearanceClick
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Language,
                        title = "App Language",
                        subtitle = state.appearancePrefs.appLanguage,
                        onClick = onAppearanceClick
                    )
                }

                item { SettingsSectionHeader("SUPPORT") }
                item {
                    SettingsItem(
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        title = "Help Center & Contact Support",
                        subtitle = "FAQs and feedback preview",
                        onClick = onHelpSupportClick
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Description,
                        title = "Terms of Service",
                        onClick = onTermsClick
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Policy,
                        title = "Privacy Policy",
                        onClick = onPrivacyPolicyClick
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Info,
                        title = "About LoyalChat",
                        subtitle = "Version 1.0.0",
                        onClick = onAboutClick
                    )
                }

                item {
                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LoyalChatLogo(size = 46.dp)
                        Spacer(Modifier.height(6.dp))
                        LoyalChatWordmark(fontSize = 18.sp)
                        Text(
                            text = "Version 1.0.0",
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryText
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = { showLogoutDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MissedCallRed.copy(alpha = 0.4f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = SoftRedSurface.copy(alpha = 0.6f),
                                contentColor = MissedCallRed
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("logout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Log Out", style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showDeleteAccountDialog = true },
                            enabled = !state.isDeletingAccount,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MissedCallRed.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MissedCallRed
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("delete_account_button")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.isDeletingAccount) "Deleting Account..." else "Delete Account",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Log Out of LoyalChat?") },
            text = { Text("Sign out of your LoyalChat account on this device?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogoutConfirm()
                    }
                ) {
                    Text("Log Out", color = MissedCallRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = PrimaryBlue)
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("Delete Account Permanently?") },
            text = {
                Text(
                    "This will remove your profile, messages, posts, comments, and media from LoyalChat and sign you out. This action cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccountConfirm()
                    }
                ) {
                    Text("Delete Account", color = MissedCallRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("Cancel", color = PrimaryBlue)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = PrimaryBlue,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
    )
}

@Composable
fun AccountInfoScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit
) {
    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = "Account Information", onBackClick = onBackClick)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SettingsItem(
                        icon = Icons.Filled.Badge,
                        title = "Full Name",
                        subtitle = state.currentUser.fullName,
                        onClick = {}
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Badge,
                        title = "Username",
                        subtitle = state.currentUser.username,
                        onClick = {}
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Phone,
                        title = "Registered Phone",
                        subtitle = state.currentUser.phone,
                        onClick = {}
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Language,
                        title = "Region",
                        subtitle = state.currentUser.location,
                        onClick = {}
                    )
                }
            }
        }
    }
}

@Composable
fun PrivacySettingsScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onUpdatePrefs: (PrivacyPreferences) -> Unit,
    onToggleBlock: (String) -> Unit
) {
    val prefs = state.privacyPrefs
    val visibilityOptions = listOf("Everyone", "Contacts", "Nobody")
    val blockedUsers = state.blockedUsers

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = "Privacy Settings", onBackClick = onBackClick)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SettingsItem(
                        icon = Icons.Filled.Visibility,
                        title = "Last Seen & Online",
                        subtitle = "${prefs.lastSeenVisibility} (Tap to cycle)",
                        onClick = {
                            val next = visibilityOptions[(visibilityOptions.indexOf(prefs.lastSeenVisibility) + 1) % visibilityOptions.size]
                            onUpdatePrefs(prefs.copy(lastSeenVisibility = next))
                        }
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Lock,
                        title = "Profile Visibility",
                        subtitle = "${prefs.profilePhotoVisibility} (Tap to cycle)",
                        onClick = {
                            val next = visibilityOptions[(visibilityOptions.indexOf(prefs.profilePhotoVisibility) + 1) % visibilityOptions.size]
                            onUpdatePrefs(prefs.copy(profilePhotoVisibility = next))
                        }
                    )
                }
                item {
                    SettingsToggleItem(
                        icon = Icons.Filled.Shield,
                        title = "Read Receipts",
                        subtitle = "Show blue checkmarks when messages are read",
                        checked = prefs.readReceiptsEnabled,
                        onCheckedChange = { onUpdatePrefs(prefs.copy(readReceiptsEnabled = it)) }
                    )
                }
                item {
                    SettingsSectionHeader("BLOCKED USERS (${blockedUsers.size})")
                }
                if (blockedUsers.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, BorderBlue),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "You haven't blocked any users.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SecondaryText,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(blockedUsers, key = { "blk_${it.id}" }) { user ->
                        ContactCard(
                            user = user,
                            onProfileClick = {},
                            onActionClick = { onToggleBlock(user.id) },
                            actionLabel = "Unblock",
                            isActionPrimary = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationSettingsScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onUpdatePrefs: (NotificationPreferences) -> Unit
) {
    val prefs = state.notificationPrefs

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = "Notification Preferences", onBackClick = onBackClick)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SettingsToggleItem(
                        icon = Icons.Filled.Notifications,
                        title = "Message Notifications",
                        subtitle = "Alert when friends or groups message you",
                        checked = prefs.messageNotifications,
                        onCheckedChange = { onUpdatePrefs(prefs.copy(messageNotifications = it)) }
                    )
                }
                item {
                    SettingsToggleItem(
                        icon = Icons.Filled.Call,
                        title = "Call Notifications",
                        subtitle = "Ring for incoming voice and video calls",
                        checked = prefs.callNotifications,
                        onCheckedChange = { onUpdatePrefs(prefs.copy(callNotifications = it)) }
                    )
                }
                item {
                    SettingsToggleItem(
                        icon = Icons.Filled.Newspaper,
                        title = "News Notifications",
                        subtitle = "Trending community stories & mentions",
                        checked = prefs.newsNotifications,
                        onCheckedChange = { onUpdatePrefs(prefs.copy(newsNotifications = it)) }
                    )
                }
            }
        }
    }
}

@Composable
fun AppearanceSettingsScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onUpdatePrefs: (AppearancePreferences) -> Unit
) {
    val prefs = state.appearancePrefs
    val languages = listOf("English", "Chichewa", "French", "Swahili")

    LoyalChatAppBackground(isDarkTheme = prefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = "Appearance & Display", onBackClick = onBackClick)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SettingsToggleItem(
                        icon = Icons.Filled.DarkMode,
                        title = "Dark Navy Theme",
                        subtitle = "Switch between Sky Blue Light and Dark Navy",
                        checked = prefs.darkMode,
                        onCheckedChange = { onUpdatePrefs(prefs.copy(darkMode = it)) }
                    )
                }
                item {
                    SettingsItem(
                        icon = Icons.Filled.Language,
                        title = "App Language",
                        subtitle = "${prefs.appLanguage} (Tap to switch)",
                        onClick = {
                            val next = languages[(languages.indexOf(prefs.appLanguage) + 1) % languages.size]
                            onUpdatePrefs(prefs.copy(appLanguage = next))
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun HelpSupportScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onContactSupportClick: () -> Unit
) {
    val faqs = listOf(
        "How do I start a group chat?" to "Open the Chats tab and tap the Group Add icon in the top bar or New Chat > Create New Group.",
        "Can I share photos and polls on News?" to "Yes! Tap 'What's on your mind?' on the News feed to upload photos, videos, locations, feelings, and polls.",
        "How does LoyalChat sync my data?" to "Phone sign-in uses Firebase Authentication, and profiles, chats, groups, and News posts sync via Supabase PostgreSQL, Storage, and Realtime. Voice/video call screens and push alerts are currently UI previews."
    )

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = "Help & Support", onBackClick = onBackClick)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SettingsItem(
                        icon = Icons.Filled.MailOutline,
                        title = "Contact Support",
                        subtitle = "support@loyalchat.example (UI Preview)",
                        onClick = onContactSupportClick
                    )
                }
                item { SettingsSectionHeader("FREQUENTLY ASKED QUESTIONS") }
                items(faqs) { (q, a) ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(q, style = MaterialTheme.typography.titleSmall, color = PrimaryBlue)
                            Spacer(Modifier.height(6.dp))
                            Text(a, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AboutLoyalChatScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit
) {
    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = "About LoyalChat", onBackClick = onBackClick)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                LoyalChatLogo(size = 96.dp)
                Spacer(Modifier.height(14.dp))
                LoyalChatWordmark(fontSize = 30.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Connect. Share. Grow Together.",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryBlue
                )
                Spacer(Modifier.height(18.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Application Version: 1.0.0", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "LoyalChat is a modern social messaging, calling, and community news experience crafted with a clean sky-blue and white design language.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LegalDocumentScreen(
    title: String,
    bodyText: String,
    state: LoyalChatUiState,
    onBackClick: () -> Unit
) {
    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(title = title, onBackClick = onBackClick)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(20.dp)
                )
            }
        }
    }
}
