package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.notifications.LoyalChatNotificationManager
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint

private val SetupReadyGreen = Color(0xFF16A34A)

/**
 * Friendly one-time onboarding dialog shown after first sign-in so new users can
 * enable popup notifications, lock-screen full-screen calls (Android 14+), and
 * unrestricted background battery delivery in a single place.
 */
@Composable
fun AlertSetupPromptDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val showFullScreenStep = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    var hasNotifPerm by remember {
        mutableStateOf(LoyalChatNotificationManager.hasNotificationPermission(context))
    }
    var canFullScreen by remember {
        mutableStateOf(LoyalChatNotificationManager.canUseFullScreenIntent(context))
    }
    var isBatteryUnrestricted by remember {
        mutableStateOf(LoyalChatNotificationManager.isBatteryUnrestricted(context))
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted || LoyalChatNotificationManager.hasNotificationPermission(context)
    }

    // Re-check live permission states whenever the user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPerm = LoyalChatNotificationManager.hasNotificationPermission(context)
                canFullScreen = LoyalChatNotificationManager.canUseFullScreenIntent(context)
                isBatteryUnrestricted = LoyalChatNotificationManager.isBatteryUnrestricted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val allDone = hasNotifPerm && (!showFullScreenStep || canFullScreen) && isBatteryUnrestricted

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 430.dp)
                .testTag("alert_setup_prompt_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(LoyalChatPrimaryGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = "Enable alerts",
                        tint = PureWhite,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Never Miss a Message or Call",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "Turn on these quick permissions so heads-up popups, sound, vibration, and calls still arrive even when the app is closed or locked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(18.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AlertSetupStepRow(
                        icon = Icons.Filled.NotificationsActive,
                        title = "Popup Notifications",
                        subtitle = if (hasNotifPerm) {
                            "Enabled — heads-up tone & vibration ready"
                        } else {
                            "Show message & notification banners on top"
                        },
                        isReady = hasNotifPerm,
                        actionLabel = "Allow",
                        testTag = "setup_step_notifications",
                        onClick = {
                            if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                runCatching {
                                    context.startActivity(
                                        LoyalChatNotificationManager.buildAppNotificationSettingsIntent(context)
                                    )
                                }
                            }
                        }
                    )

                    if (showFullScreenStep) {
                        AlertSetupStepRow(
                            icon = Icons.Filled.PhoneInTalk,
                            title = "Full-Screen Calls",
                            subtitle = if (canFullScreen) {
                                "Enabled — rings over lock screen & apps"
                            } else {
                                "Show voice & video calls on locked screen"
                            },
                            isReady = canFullScreen,
                            actionLabel = "Enable",
                            testTag = "setup_step_fullscreen_calls",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        LoyalChatNotificationManager.buildFullScreenIntentSettingsIntent(context)
                                    )
                                }
                            }
                        )
                    }

                    AlertSetupStepRow(
                        icon = Icons.Filled.BatteryChargingFull,
                        title = "Background Delivery",
                        subtitle = if (isBatteryUnrestricted) {
                            "Unrestricted — delivers even when closed"
                        } else {
                            "Open Battery → set to Unrestricted"
                        },
                        isReady = isBatteryUnrestricted,
                        actionLabel = "Open",
                        testTag = "setup_step_battery",
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    LoyalChatNotificationManager.buildAppDetailsSettingsIntent(context)
                                )
                            }
                        }
                    )
                }

                Spacer(Modifier.height(20.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("alert_setup_done_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (allDone) SetupReadyGreen else PrimaryBlue,
                        contentColor = PureWhite
                    )
                ) {
                    Text(
                        text = if (allDone) "All Set, Continue" else "Done",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (!allDone) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("alert_setup_later_button")
                    ) {
                        Text(
                            text = "Maybe Later",
                            style = MaterialTheme.typography.labelLarge,
                            color = SecondaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertSetupStepRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isReady: Boolean,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = if (isReady) {
            SetupReadyGreen.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            1.dp,
            if (isReady) SetupReadyGreen.copy(alpha = 0.30f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isReady) SetupReadyGreen.copy(alpha = 0.16f) else SoftBlueTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isReady) SetupReadyGreen else PrimaryBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryText
                )
            }
            Spacer(Modifier.width(8.dp))
            if (isReady) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Enabled",
                    tint = SetupReadyGreen,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PrimaryBlue
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
