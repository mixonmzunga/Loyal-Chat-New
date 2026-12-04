package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CallDirection
import com.example.model.CallFilter
import com.example.model.CallType
import com.example.state.ActiveCallUiState
import com.example.state.CallConnectionState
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
import java.util.concurrent.Executors

@Composable
fun CallHistoryScreen(
    state: LoyalChatUiState,
    onBackClick: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterSelect: (CallFilter) -> Unit,
    onStartVoiceCall: (String, String) -> Unit,
    onStartVideoCall: (String, String) -> Unit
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
                subtitle = "${filteredCalls.size} recent voice & video logs",
                onBackClick = onBackClick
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
                    subtitle = "Switch filters or place a voice or video call from any chat."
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
    remoteVideoFrame: ImageBitmap? = null,
    onAccept: () -> Unit,
    onEndCall: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleKeypad: () -> Unit,
    onDtmfDigit: (Char) -> Unit = {},
    onSendVideoFrame: (ImageProxy) -> Unit = {}
) {
    val context = LocalContext.current
    val contact = state.users.find { it.id == call.contactId }

    var hasAudioPermission by remember(call.callId) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember(call.callId) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(call.callId, call.callType) {
        val needed = buildList {
            if (!hasAudioPermission) add(Manifest.permission.RECORD_AUDIO)
            if (call.callType == CallType.VIDEO && !hasCameraPermission) add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    when {
        call.isIncoming -> IncomingCallScreen(
            call = call,
            contactPhotoRes = contact?.photoRes,
            contactAvatarUrl = call.contactAvatarUrl ?: contact?.avatarUrl,
            onAccept = {
                val needed = buildList {
                    if (!hasAudioPermission) add(Manifest.permission.RECORD_AUDIO)
                    if (call.callType == CallType.VIDEO && !hasCameraPermission) add(Manifest.permission.CAMERA)
                }
                if (needed.isNotEmpty()) {
                    permissionLauncher.launch(needed.toTypedArray())
                }
                onAccept()
            },
            onDecline = onEndCall
        )
        call.callType == CallType.VIDEO -> VideoCallScreen(
            call = call,
            contactPhotoRes = contact?.photoRes ?: R.drawable.img_social_portrait,
            contactAvatarUrl = call.contactAvatarUrl ?: contact?.avatarUrl,
            currentUser = state.currentUser,
            remoteVideoFrame = remoteVideoFrame,
            hasCameraPermission = hasCameraPermission,
            hasAudioPermission = hasAudioPermission,
            onRequestCallPermissions = {
                val needed = buildList {
                    if (!hasAudioPermission) add(Manifest.permission.RECORD_AUDIO)
                    if (!hasCameraPermission) add(Manifest.permission.CAMERA)
                }
                if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
            },
            onToggleMute = onToggleMute,
            onToggleCamera = onToggleCamera,
            onSwitchCamera = onSwitchCamera,
            onToggleSpeaker = onToggleSpeaker,
            onSendVideoFrame = onSendVideoFrame,
            onEndCall = onEndCall
        )
        else -> VoiceCallScreen(
            call = call,
            contactPhotoRes = contact?.photoRes,
            contactAvatarUrl = call.contactAvatarUrl ?: contact?.avatarUrl,
            hasAudioPermission = hasAudioPermission,
            onRequestMicPermission = {
                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            },
            onToggleMute = onToggleMute,
            onToggleSpeaker = onToggleSpeaker,
            onToggleKeypad = onToggleKeypad,
            onDtmfDigit = onDtmfDigit,
            onEndCall = onEndCall
        )
    }
}

@Composable
fun VoiceCallScreen(
    call: ActiveCallUiState,
    contactPhotoRes: Int?,
    contactAvatarUrl: String? = null,
    hasAudioPermission: Boolean = true,
    onRequestMicPermission: () -> Unit = {},
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleKeypad: () -> Unit,
    onDtmfDigit: (Char) -> Unit = {},
    onEndCall: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "voice_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (call.connectionState == CallConnectionState.CONNECTED) 1.08f else 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_ring_scale"
    )
    val statusLine = remember(call.connectionState, call.statusText, call.durationText, call.remoteMuted) {
        val base = if (call.connectionState == CallConnectionState.CONNECTED) {
            "${call.statusText} • ${call.durationText}"
        } else {
            call.statusText
        }
        if (call.remoteMuted) "$base • Muted" else base
    }
    var dialedDigits by remember(call.callId) { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LoyalChatCallGradient)
            .safeDrawingPadding()
            .padding(24.dp)
            .testTag("voice_call_screen")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = Color(0xFFBAE6FD),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "LoyalChat HD Voice",
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite.copy(alpha = 0.94f)
                        )
                    }
                }
                if (!hasAudioPermission) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MissedCallRed.copy(alpha = 0.85f),
                        modifier = Modifier.clickable(onClick = onRequestMicPermission)
                    ) {
                        Text(
                            text = "Microphone permission needed • Tap to allow",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(182.dp)
                            .scale(pulseScale)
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
                        avatarUrl = contactAvatarUrl,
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
                    text = statusLine,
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
            title = { Text("Keypad") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SoftBlueTint,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = dialedDigits.ifBlank { "Tap digits to send DTMF tones" },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (dialedDigits.isBlank()) Color(0xFF64748B) else DeepNavy,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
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
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            dialedDigits = (dialedDigits + key).takeLast(18)
                                            key.firstOrNull()?.let(onDtmfDigit)
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = DeepNavy
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onToggleKeypad) {
                    Text("Close", color = PrimaryBlue)
                }
            }
        )
    }
}

@Composable
fun IncomingCallScreen(
    call: ActiveCallUiState,
    contactPhotoRes: Int?,
    contactAvatarUrl: String? = null,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val isVideo = call.callType == CallType.VIDEO
    val pulseTransition = rememberInfiniteTransition(label = "incoming_pulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "incoming_ring_scale"
    )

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
                    text = if (isVideo) "Incoming Video Call" else "Incoming Voice Call",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFBAE6FD)
                )
                Spacer(Modifier.height(28.dp))
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(168.dp)
                            .scale(ringScale)
                            .clip(CircleShape)
                            .background(SkyBlue.copy(alpha = 0.22f))
                    )
                    ProfileAvatar(
                        name = call.contactName,
                        size = 128.dp,
                        photoRes = contactPhotoRes,
                        avatarUrl = contactAvatarUrl,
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
                    text = if (isVideo) "LoyalChat HD Video" else "LoyalChat HD Audio",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureWhite.copy(alpha = 0.85f)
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
                            imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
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
    contactAvatarUrl: String? = null,
    currentUser: com.example.model.UserProfile,
    remoteVideoFrame: ImageBitmap? = null,
    hasCameraPermission: Boolean = true,
    hasAudioPermission: Boolean = true,
    onRequestCallPermissions: () -> Unit = {},
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onSendVideoFrame: (ImageProxy) -> Unit = {},
    onEndCall: () -> Unit
) {
    val hasRemoteStream = remoteVideoFrame != null &&
        call.remoteCameraOn &&
        call.connectionState == CallConnectionState.CONNECTED

    val statusBadgeText = if (call.connectionState == CallConnectionState.CONNECTED) {
        call.durationText
    } else {
        call.statusText
    }

    val subStatusText = when {
        call.connectionState != CallConnectionState.CONNECTED -> call.statusText
        !call.remoteCameraOn -> "${call.contactName} paused camera"
        call.remoteMuted -> "${call.contactName} muted microphone"
        !call.isCameraOn -> "Your camera is paused"
        else -> "Live HD Video"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepNavy)
            .testTag("video_call_screen")
    ) {
        // Remote participant video feed or clean avatar backdrop while connecting
        if (hasRemoteStream && remoteVideoFrame != null) {
            Image(
                bitmap = remoteVideoFrame,
                contentDescription = "Video feed from ${call.contactName}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LoyalChatCallGradient),
                contentAlignment = Alignment.Center
            ) {
                if (!contactAvatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = contactAvatarUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.28f,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ProfileAvatar(
                        name = call.contactName,
                        size = 116.dp,
                        photoRes = contactPhotoRes,
                        avatarUrl = contactAvatarUrl,
                        colorStart = PrimaryBlue,
                        colorEnd = SkyBlue
                    )
                    Text(
                        text = call.contactName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (call.connectionState == CallConnectionState.CONNECTED && !call.remoteCameraOn) {
                            "Camera paused"
                        } else {
                            call.statusText
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFBAE6FD)
                    )
                }
            }
        }

        // Gradient scrims for legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .background(Brush.verticalGradient(listOf(DeepNavy.copy(alpha = 0.72f), Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, DeepNavy.copy(alpha = 0.85f))))
        )

        // Top Bar + Real CameraX Picture-in-Picture Self Preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DeepNavy.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = statusBadgeText,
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
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subStatusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFBAE6FD)
                )
                if (!hasAudioPermission || !hasCameraPermission) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MissedCallRed.copy(alpha = 0.88f),
                        modifier = Modifier.clickable(onClick = onRequestCallPermissions)
                    ) {
                        Text(
                            text = "Tap to allow camera & mic",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Picture-in-picture live CameraX self preview
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = PrimaryBlue,
                border = BorderStroke(2.dp, PureWhite),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(width = 104.dp, height = 142.dp)
                    .clickable(onClick = {
                        if (!hasCameraPermission) onRequestCallPermissions() else onSwitchCamera()
                    })
                    .testTag("video_pip_preview")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LoyalChatCallGradient),
                    contentAlignment = Alignment.Center
                ) {
                    if (call.isCameraOn && hasCameraPermission) {
                        CameraXSelfPreview(
                            isFrontCamera = call.isFrontCamera,
                            onAnalyzeFrame = onSendVideoFrame,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = DeepNavy.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 6.dp)
                        ) {
                            Text(
                                text = if (call.isFrontCamera) "Front" else "Back",
                                color = PureWhite,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (!hasCameraPermission) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VideocamOff,
                                contentDescription = "Camera permission required",
                                tint = PureWhite.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "Allow Cam",
                                color = PureWhite,
                                fontSize = 10.sp
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ProfileAvatar(
                                name = currentUser.fullName,
                                size = 46.dp,
                                photoRes = currentUser.photoRes,
                                avatarUrl = currentUser.avatarUrl
                            )
                            Icon(
                                imageVector = Icons.Filled.VideocamOff,
                                contentDescription = "Camera off",
                                tint = PureWhite.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Floating Control Dock
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = DeepNavy.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.2f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 22.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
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
private fun CameraXSelfPreview(
    isFrontCamera: Boolean,
    onAnalyzeFrame: (ImageProxy) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
            analysisExecutor.shutdownNow()
        }
    }

    LaunchedEffect(isFrontCamera, lifecycleOwner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                runCatching {
                    val cameraProvider = providerFuture.get()
                    val preferred = if (isFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    val fallback = if (isFrontCamera) {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    } else {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                    val selector = when {
                        cameraProvider.hasCamera(preferred) -> preferred
                        cameraProvider.hasCamera(fallback) -> fallback
                        else -> return@runCatching
                    }

                    val preview = Preview.Builder().build().apply {
                        surfaceProvider = previewView.surfaceProvider
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .apply {
                            setAnalyzer(analysisExecutor) { imageProxy ->
                                onAnalyzeFrame(imageProxy)
                            }
                        }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                }
            },
            mainExecutor
        )
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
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
            .size(48.dp)
            .clip(CircleShape)
            .background(if (active) PrimaryBlue else PureWhite.copy(alpha = 0.16f))
    ) {
        Icon(icon, contentDescription = contentDesc, tint = PureWhite, modifier = Modifier.size(22.dp))
    }
}
