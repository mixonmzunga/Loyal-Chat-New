package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneCallback
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CallDirection
import com.example.model.CallFilter
import com.example.model.CallType
import com.example.state.ActiveCallUiState
import com.example.state.LoyalChatUiState
import com.example.ui.components.AppHeader
import com.example.ui.components.CallHistoryItem
import com.example.ui.components.CategoryTabs
import com.example.ui.components.EmptyState
import com.example.ui.components.LoyalSearchBar
import com.example.ui.components.ProfileAvatar
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LoyalChatAppBackground
import com.example.ui.theme.LoyalChatCallGradient
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftBlueTint
import kotlinx.coroutines.delay

@Composable
fun CallHistoryScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterSelect: (CallFilter) -> Unit,
    onStartVoiceCall: (String, String) -> Unit,
    onStartVideoCall: (String, String) -> Unit,
    onPreviewIncomingCall: () -> Unit
) {
    val filteredCalls = remember(state.callHistory, state.selectedCallFilter, state.callSearchQuery) {
        state.callHistory.filter { call ->
            val matchesQuery = state.callSearchQuery.isBlank() ||
                call.contactName.contains(state.callSearchQuery, ignoreCase = true)
            val matchesFilter = when (state.selectedCallFilter) {
                CallFilter.ALL -> true
                CallFilter.MISSED -> call.direction == CallDirection.MISSED
                CallFilter.INCOMING -> call.direction == CallDirection.INCOMING
                CallFilter.OUTGOING -> call.direction == CallDirection.OUTGOING
            }
            matchesQuery && matchesFilter
        }
    }

    LoyalChatAppBackground(isDarkTheme = state.appearancePrefs.darkMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            AppHeader(
                title = "Calls",
                subtitle = "Recent voice & video call logs",
                onBackClick = onBackClick,
                actions = {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SoftBlueTint,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onPreviewIncomingCall)
                            .padding(end = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhoneCallback,
                                contentDescription = "Preview incoming call",
                                tint = PrimaryBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Incoming UI",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue
                            )
                        }
                    }
                }
            )

            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LoyalSearchBar(
                    query = state.callSearchQuery,
                    onQueryChange = onSearchChange,
                    placeholder = "Search call history..."
                )
                CategoryTabs(
                    items = CallFilter.entries,
                    selectedItem = state.selectedCallFilter,
                    labelProvider = { it.label },
                    onSelect = onFilterSelect
                )
            }

            if (filteredCalls.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.Call,
                    title = "No call logs found",
                    subtitle = "Switch filters or place a sample voice or video call from any chat."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredCalls, key = { it.id }) { call ->
                        val user = state.users.find { it.id == call.contactId }
                        CallHistoryItem(
                            record = call,
                            user = user,
                            onVoiceCallClick = { onStartVoiceCall(call.contactId, call.contactName) },
                            onVideoCallClick = { onStartVideoCall(call.contactId, call.contactName) }
                        )
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
fun ActiveCallOverlay(
    call: ActiveCallUiState,
    state: LoyalChatUiState,
    onAccept: () -> Unit,
    onEndCall: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleKeypad: () -> Unit
) {
    val contact = state.users.find { it.id == call.contactId }

    when {
        call.isIncoming -> IncomingCallScreen(
            call = call,
            contactPhotoRes = contact?.photoRes,
            onAccept = onAccept,
            onDecline = onEndCall
        )
        call.callType == CallType.VIDEO -> VideoCallScreen(
            call = call,
            contactPhotoRes = contact?.photoRes ?: R.drawable.img_social_portrait,
            currentUser = state.currentUser,
            onToggleMute = onToggleMute,
            onToggleCamera = onToggleCamera,
            onSwitchCamera = onSwitchCamera,
            onToggleSpeaker = onToggleSpeaker,
            onEndCall = onEndCall
        )
        else -> VoiceCallScreen(
            call = call,
            contactPhotoRes = contact?.photoRes,
            onToggleMute = onToggleMute,
            onToggleSpeaker = onToggleSpeaker,
            onToggleKeypad = onToggleKeypad,
            onEndCall = onEndCall
        )
    }
}

@Composable
fun VoiceCallScreen(
    call: ActiveCallUiState,
    contactPhotoRes: Int?,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleKeypad: () -> Unit,
    onEndCall: () -> Unit
) {
    var elapsedSeconds by remember(call.contactId) { mutableIntStateOf(12) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }
    val mins = (elapsedSeconds / 60).toString().padStart(2, '0')
    val secs = (elapsedSeconds % 60).toString().padStart(2, '0')

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LoyalChatCallGradient)
            .safeDrawingPadding()
            .padding(24.dp)
            .testTag("voice_call_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 24.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "LoyalChat Voice • UI Preview",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite.copy(alpha = 0.9f),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(180.dp)
                            .clip(CircleShape)
                            .background(SkyBlue.copy(alpha = 0.14f))
                    )
                    Box(
                        modifier = Modifier
                            .size(148.dp)
                            .clip(CircleShape)
                            .background(SkyBlue.copy(alpha = 0.24f))
                    )
                    ProfileAvatar(
                        name = call.contactName,
                        size = 118.dp,
                        photoRes = contactPhotoRes,
                        colorStart = PrimaryBlue,
                        colorEnd = SkyBlue
                    )
                }

                Spacer(Modifier.height(22.dp))
                Text(
                    text = call.contactName,
                    style = MaterialTheme.typography.displayMedium,
                    color = PureWhite
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${call.statusText} • $mins:$secs",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFBAE6FD)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CallRoundControl(
                        icon = if (call.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        label = if (call.isMuted) "Unmute" else "Mute",
                        active = call.isMuted,
                        onClick = onToggleMute
                    )
                    CallRoundControl(
                        icon = Icons.Filled.VolumeUp,
                        label = "Speaker",
                        active = call.isSpeakerOn,
                        onClick = onToggleSpeaker
                    )
                    CallRoundControl(
                        icon = Icons.Filled.Dialpad,
                        label = "Keypad",
                        active = call.showKeypad,
                        onClick = onToggleKeypad
                    )
                }

                Spacer(Modifier.height(28.dp))

                IconButton(
                    onClick = onEndCall,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(MissedCallRed)
                        .testTag("end_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = "End Call",
                        tint = PureWhite,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }

    if (call.showKeypad) {
        AlertDialog(
            onDismissRequest = onToggleKeypad,
            title = { Text("Keypad Preview") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("*", "0", "#")
                    ).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            row.forEach { key ->
                                Surface(
                                    shape = CircleShape,
                                    color = SoftBlueTint,
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(key, style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onToggleKeypad) {
                    Text("Hide", color = PrimaryBlue)
                }
            }
        )
    }
}

@Composable
fun IncomingCallScreen(
    call: ActiveCallUiState,
    contactPhotoRes: Int?,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LoyalChatCallGradient)
            .safeDrawingPadding()
            .padding(28.dp)
            .testTag("incoming_call_screen")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 36.dp)
            ) {
                Text(
                    text = "Incoming Voice Call",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFBAE6FD)
                )
                Spacer(Modifier.height(28.dp))
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .clip(CircleShape)
                            .background(SkyBlue.copy(alpha = 0.22f))
                    )
                    ProfileAvatar(
                        name = call.contactName,
                        size = 128.dp,
                        photoRes = contactPhotoRes,
                        colorStart = PrimaryBlue,
                        colorEnd = SkyBlue
                    )
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = call.contactName,
                    style = MaterialTheme.typography.displayMedium,
                    color = PureWhite
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "LoyalChat Audio • Preview",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureWhite.copy(alpha = 0.8f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 28.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onDecline,
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .background(MissedCallRed)
                            .testTag("decline_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = "Decline call",
                            tint = PureWhite,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Decline", color = PureWhite, style = MaterialTheme.typography.labelLarge)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onAccept,
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .background(LoyalChatPrimaryGradient)
                            .border(2.dp, PureWhite.copy(alpha = 0.7f), CircleShape)
                            .testTag("accept_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Accept call",
                            tint = PureWhite,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Accept", color = PureWhite, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun VideoCallScreen(
    call: ActiveCallUiState,
    contactPhotoRes: Int,
    currentUser: com.example.model.UserProfile,
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEndCall: () -> Unit
) {
    var elapsedSeconds by remember(call.contactId) { mutableIntStateOf(12) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }
    val mins = (elapsedSeconds / 60).toString().padStart(2, '0')
    val secs = (elapsedSeconds % 60).toString().padStart(2, '0')

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepNavy)
            .testTag("video_call_screen")
    ) {
        // Large remote participant visual
        Image(
            painter = painterResource(id = contactPhotoRes),
            contentDescription = "Video call participant ${call.contactName}",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Gradient scrims for legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(Brush.verticalGradient(listOf(DeepNavy.copy(alpha = 0.7f), Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, DeepNavy.copy(alpha = 0.85f))))
        )

        // Top Bar + Picture-in-Picture Self Preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DeepNavy.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "$mins:$secs",
                        color = PureWhite,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = call.contactName,
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (call.isCameraOn) "Video Preview Active" else "Your camera is paused",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFBAE6FD)
                )
            }

            // Picture-in-picture self preview
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = PrimaryBlue,
                border = BorderStroke(2.dp, PureWhite),
                shadowElevation = 6.dp,
                modifier = Modifier.size(width = 96.dp, height = 132.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LoyalChatCallGradient),
                    contentAlignment = Alignment.Center
                ) {
                    if (call.isCameraOn) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ProfileAvatar(
                                name = currentUser.fullName,
                                size = 54.dp,
                                photoRes = currentUser.photoRes,
                                colorStart = PrimaryBlue,
                                colorEnd = SkyBlue
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (call.isFrontCamera) "You (Front)" else "You (Back)",
                                color = PureWhite,
                                fontSize = 10.sp
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Filled.VideocamOff,
                            contentDescription = "Camera off",
                            tint = PureWhite.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        // Floating Control Dock
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = DeepNavy.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.2f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VideoDockButton(
                    icon = if (call.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    contentDesc = "Toggle microphone",
                    active = call.isMuted,
                    onClick = onToggleMute
                )
                VideoDockButton(
                    icon = if (call.isCameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                    contentDesc = "Toggle camera",
                    active = !call.isCameraOn,
                    onClick = onToggleCamera
                )
                VideoDockButton(
                    icon = Icons.Filled.Cameraswitch,
                    contentDesc = "Switch camera",
                    active = false,
                    onClick = onSwitchCamera
                )
                VideoDockButton(
                    icon = Icons.Filled.VolumeUp,
                    contentDesc = "Toggle speaker",
                    active = call.isSpeakerOn,
                    onClick = onToggleSpeaker
                )
                IconButton(
                    onClick = onEndCall,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MissedCallRed)
                        .testTag("video_end_call_button")
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = PureWhite)
                }
            }
        }
    }
}

@Composable
private fun CallRoundControl(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (active) PureWhite else PureWhite.copy(alpha = 0.16f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) PrimaryBlue else PureWhite,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PureWhite.copy(alpha = 0.9f)
        )
    }
}

@Composable
private fun VideoDockButton(
    icon: ImageVector,
    contentDesc: String,
    active: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(if (active) PrimaryBlue else PureWhite.copy(alpha = 0.16f))
    ) {
        Icon(icon, contentDescription = contentDesc, tint = PureWhite, modifier = Modifier.size(22.dp))
    }
}
