package com.example.notifications

import android.util.Log
import com.example.model.CallType
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives high-priority Firebase Cloud Messaging (FCM) data payloads even when
 * LoyalChat is closed/backgrounded, triggering heads-up popups with tone + vibration
 * and full-screen voice/video call alerts over the lock screen and other apps.
 */
class LoyalChatFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
        NotificationPrefsCache.saveFcmToken(applicationContext, token)
        onTokenRefreshedCallback?.invoke(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        // Ensure high-importance channels exist even when woken from a completely terminated state
        LoyalChatNotificationManager.ensureChannels(applicationContext)
        val data = remoteMessage.data
        val type = data["type"].orEmpty().lowercase()

        when (type) {
            "call_invite" -> {
                val pm = applicationContext.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager
                val wakeLock = runCatching {
                    pm?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "LoyalChat:IncomingCallFCM")?.apply {
                        setReferenceCounted(false)
                        acquire(5_000L)
                    }
                }.getOrNull()
                try {
                    val callId = data["call_id"] ?: data["callId"] ?: return
                    val roomTopic = data["room_topic"] ?: data["roomTopic"] ?: "realtime:call_room:$callId"
                    val callerId = data["caller_id"] ?: data["callerId"] ?: ""
                    val callerName = data["caller_name"] ?: data["callerName"] ?: "LoyalChat Contact"
                    val callerAvatar = data["caller_avatar"] ?: data["callerAvatar"]
                    val callType = if ((data["call_type"] ?: data["callType"]).equals("video", ignoreCase = true)) {
                        CallType.VIDEO
                    } else {
                        CallType.VOICE
                    }
                    val payload = IncomingCallPayload(
                        callId = callId,
                        roomTopic = roomTopic,
                        callerId = callerId,
                        callerName = callerName,
                        callerAvatarUrl = callerAvatar,
                        callType = callType
                    )
                    LoyalChatNotificationManager.showIncomingCallNotification(
                        context = applicationContext,
                        payload = payload,
                        launchFullScreenImmediately = true
                    )
                    if (LoyalChatNotificationManager.isAppInForeground) {
                        NotificationIntentBus.emit(
                            PendingAppNotificationAction.IncomingCall(payload, autoAccept = false)
                        )
                    }
                } finally {
                    runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                }
            }

            "call_cancel", "call_ended", "call_decline" -> {
                val callId = data["call_id"] ?: data["callId"]
                LoyalChatNotificationManager.dismissIncomingCallNotification(applicationContext, callId)
            }

            "message" -> {
                val conversationId = data["conversation_id"] ?: data["conversationId"] ?: ""
                val messageId = data["message_id"] ?: data["messageId"] ?: ""
                val senderName = data["sender_name"] ?: data["senderName"] ?: remoteMessage.notification?.title ?: "New Message"
                val body = data["body"] ?: data["text"] ?: remoteMessage.notification?.body ?: "Sent you a message"
                val isGroup = (data["is_group"] ?: data["isGroup"]).equals("true", ignoreCase = true)
                val groupTitle = data["group_title"] ?: data["groupTitle"]
                LoyalChatNotificationManager.showMessageNotification(
                    context = applicationContext,
                    conversationId = conversationId,
                    senderName = senderName,
                    messageText = body,
                    dedupKey = if (messageId.isNotBlank()) "msg:$messageId" else "",
                    isGroup = isGroup,
                    groupTitle = groupTitle
                )
            }

            "notification", "alert", "broadcast" -> {
                val notifId = data["notification_id"] ?: data["id"] ?: System.currentTimeMillis().toString()
                val title = data["title"] ?: remoteMessage.notification?.title ?: "LoyalChat"
                val body = data["body"] ?: remoteMessage.notification?.body ?: "You have a new notification"
                val postId = data["post_id"] ?: data["postId"]
                LoyalChatNotificationManager.showActivityNotification(
                    context = applicationContext,
                    notificationId = notifId,
                    title = title,
                    body = body,
                    postId = postId
                )
            }

            else -> {
                val title = remoteMessage.notification?.title ?: data["title"] ?: return
                val body = remoteMessage.notification?.body ?: data["body"] ?: ""
                LoyalChatNotificationManager.showActivityNotification(
                    context = applicationContext,
                    notificationId = remoteMessage.messageId ?: System.currentTimeMillis().toString(),
                    title = title,
                    body = body
                )
            }
        }
    }

    companion object {
        private const val TAG = "LoyalChatFCM"

        @Volatile
        var onTokenRefreshedCallback: ((String) -> Unit)? = null
    }
}
