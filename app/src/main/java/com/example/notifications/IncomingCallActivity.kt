package com.example.notifications

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.model.CallType
import com.example.notifications.LoyalChatNotificationManager.putCallExtras
import com.example.ui.components.ProfileAvatar
import com.example.ui.theme.LoyalChatCallGradient
import com.example.ui.theme.LoyalChatTheme
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite

class IncomingCallActivity : ComponentActivity() {

    private val payloadState = mutableStateOf<IncomingCallPayload?>(null)

    private val dismissReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val targetId = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_CALL_ID)
            val currentId = payloadState.value?.callId
            if (targetId.isNullOrBlank() || targetId == currentId) {
                finishAndRemoveTask()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        configureShowOverLockScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val payload = NotificationIntentBus.extractCallPayload(intent)
        if (payload == null) {
            finish()
            return
        }
        payloadState.value = payload

        ContextCompat.registerReceiver(
            this,
            dismissReceiver,
            IntentFilter(LoyalChatNotificationManager.BROADCAST_CALL_DISMISSED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        setContent {
            LoyalChatTheme(darkTheme = true) {
                val activePayload = payloadState.value
                if (activePayload != null) {
                    LockScreenIncomingCallView(
                        payload = activePayload,
                        onAccept = { handleAccept(activePayload) },
                        onDecline = { handleDecline(activePayload) }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NotificationIntentBus.extractCallPayload(intent)?.let {
            payloadState.value = it
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(dismissReceiver) }
        super.onDestroy()
    }

    private fun configureShowOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
    }

    private fun handleAccept(payload: IncomingCallPayload) {
        LoyalChatNotificationManager.dismissIncomingCallNotification(this, payload.callId)
        val launchMain = {
            val mainIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putCallExtras(payload, LoyalChatNotificationManager.ACTION_ANSWER_CALL)
            }
            startActivity(mainIntent)
            finishAndRemoveTask()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            if (km != null && km.isKeyguardLocked) {
                km.requestDismissKeyguard(
                    this,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() = launchMain()
                        override fun onDismissCancelled() = launchMain()
                        override fun onDismissError() = launchMain()
                    }
                )
                return
            }
        }
        launchMain()
    }

    private fun handleDecline(payload: IncomingCallPayload) {
        LoyalChatNotificationManager.dismissIncomingCallNotification(this, payload.callId)
        NotificationIntentBus.emit(
            PendingAppNotificationAction.DeclineCall(
                callId = payload.callId,
                roomTopic = payload.roomTopic
            )
        )
        finishAndRemoveTask()
    }
}

@Composable
private fun LockScreenIncomingCallView(
    payload: IncomingCallPayload,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val isVideo = payload.callType == CallType.VIDEO
    val infiniteTransition = rememberInfiniteTransition(label = "incoming_call_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LoyalChatCallGradient)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 36.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = PureWhite.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isVideo) "LoyalChat Video Call" else "LoyalChat Voice Call",
                        color = PureWhite,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(48.dp))

            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(PureWhite.copy(alpha = 0.14f))
                )
                Box(
                    modifier = Modifier
                        .size(138.dp)
                        .clip(CircleShape)
                        .background(PureWhite.copy(alpha = 0.22f))
                )
                ProfileAvatar(
                    name = payload.callerName,
                    size = 118.dp,
                    avatarUrl = payload.callerAvatarUrl,
                    isOnline = true
                )
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = payload.callerName,
                color = PureWhite,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = if (isVideo) "Incoming video call..." else "Incoming voice call...",
                color = PureWhite.copy(alpha = 0.85f),
                style = MaterialTheme.typography.titleMedium
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    onClick = onDecline,
                    shape = CircleShape,
                    color = MissedCallRed,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("lockscreen_call_decline")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = "Decline call",
                            tint = PureWhite,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Decline",
                    color = PureWhite.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.width(24.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    onClick = onAccept,
                    shape = CircleShape,
                    color = if (isVideo) PrimaryBlue else Color(0xFF16A34A),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("lockscreen_call_accept")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                            contentDescription = "Accept call",
                            tint = PureWhite,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (isVideo) "Accept Video" else "Accept",
                    color = PureWhite.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
