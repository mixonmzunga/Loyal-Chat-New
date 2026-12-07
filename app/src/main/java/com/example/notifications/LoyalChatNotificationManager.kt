package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.CallType
import com.example.model.NotificationPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

data class IncomingCallPayload(
    val callId: String,
    val roomTopic: String,
    val callerId: String,
    val callerName: String,
    val callerAvatarUrl: String? = null,
    val callType: CallType = CallType.VOICE
)

sealed interface PendingAppNotificationAction {
    data class OpenChat(val conversationId: String) : PendingAppNotificationAction
    data class OpenPost(val postId: String) : PendingAppNotificationAction
    data object OpenNotifications : PendingAppNotificationAction
    data class IncomingCall(
        val payload: IncomingCallPayload,
        val autoAccept: Boolean = false
    ) : PendingAppNotificationAction
    data class DeclineCall(
        val callId: String,
        val roomTopic: String
    ) : PendingAppNotificationAction
}

object NotificationIntentBus {
    private val _pendingAction = MutableStateFlow<PendingAppNotificationAction?>(null)
    val pendingAction: StateFlow<PendingAppNotificationAction?> = _pendingAction.asStateFlow()

    fun emit(action: PendingAppNotificationAction) {
        _pendingAction.value = action
    }

    fun consume() {
        _pendingAction.value = null
    }

    fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_ACTION_TYPE)
        if (action == null) {
            // Handle taps on FCM system-tray notifications rendered while the app was terminated
            val fcmType = intent.getStringExtra("type")?.lowercase().orEmpty()
            when (fcmType) {
                "message" -> {
                    val convId = intent.getStringExtra("conversation_id")
                        ?: intent.getStringExtra("conversationId")
                    if (!convId.isNullOrBlank()) {
                        emit(PendingAppNotificationAction.OpenChat(convId))
                    }
                    intent.removeExtra("type")
                }
                "notification", "alert", "broadcast" -> {
                    val postId = intent.getStringExtra("post_id")
                        ?: intent.getStringExtra("postId")
                    if (!postId.isNullOrBlank()) {
                        emit(PendingAppNotificationAction.OpenPost(postId))
                    } else {
                        emit(PendingAppNotificationAction.OpenNotifications)
                    }
                    intent.removeExtra("type")
                }
            }
            return
        }
        when (action) {
            LoyalChatNotificationManager.ACTION_OPEN_CHAT -> {
                val convId = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_CONVERSATION_ID)
                if (!convId.isNullOrBlank()) {
                    emit(PendingAppNotificationAction.OpenChat(convId))
                }
            }
            LoyalChatNotificationManager.ACTION_OPEN_POST -> {
                val postId = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_POST_ID)
                if (!postId.isNullOrBlank()) {
                    emit(PendingAppNotificationAction.OpenPost(postId))
                }
            }
            LoyalChatNotificationManager.ACTION_OPEN_NOTIFICATIONS -> {
                emit(PendingAppNotificationAction.OpenNotifications)
            }
            LoyalChatNotificationManager.ACTION_INCOMING_CALL,
            LoyalChatNotificationManager.ACTION_ANSWER_CALL -> {
                val payload = extractCallPayload(intent) ?: return
                emit(
                    PendingAppNotificationAction.IncomingCall(
                        payload = payload,
                        autoAccept = action == LoyalChatNotificationManager.ACTION_ANSWER_CALL
                    )
                )
            }
            LoyalChatNotificationManager.ACTION_DECLINE_CALL -> {
                val callId = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_CALL_ID).orEmpty()
                val roomTopic = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_ROOM_TOPIC).orEmpty()
                if (callId.isNotBlank()) {
                    emit(PendingAppNotificationAction.DeclineCall(callId, roomTopic))
                }
            }
        }
        // Clear so activity recreation doesn't replay the same action
        intent.removeExtra(LoyalChatNotificationManager.EXTRA_ACTION_TYPE)
    }

    fun extractCallPayload(intent: Intent): IncomingCallPayload? {
        val callId = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_CALL_ID)
            ?.takeIf { it.isNotBlank() } ?: return null
        val roomTopic = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_ROOM_TOPIC)
            ?.takeIf { it.isNotBlank() } ?: "realtime:call_room:$callId"
        val callerId = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_CALLER_ID).orEmpty()
        val callerName = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_CALLER_NAME)
            ?.takeIf { it.isNotBlank() } ?: "LoyalChat Contact"
        val callerAvatar = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_CALLER_AVATAR)
        val typeRaw = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_CALL_TYPE)
        val type = if (typeRaw.equals("video", ignoreCase = true)) CallType.VIDEO else CallType.VOICE
        return IncomingCallPayload(
            callId = callId,
            roomTopic = roomTopic,
            callerId = callerId,
            callerName = callerName,
            callerAvatarUrl = callerAvatar,
            callType = type
        )
    }
}

object IncomingCallRinger {
    private val lock = Any()
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private val callVibrationPattern = longArrayOf(0L, 650L, 500L, 650L, 900L)

    fun start(context: Context, playSound: Boolean = true) {
        synchronized(lock) {
            stopLocked()
            val appCtx = context.applicationContext
            if (playSound) {
                runCatching {
                    val uri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val rt = RingtoneManager.getRingtone(appCtx, uri)
                    if (rt != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            rt.isLooping = true
                        }
                        rt.audioAttributes = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        rt.play()
                        ringtone = rt
                    }
                }
            }
            runCatching {
                val vib = resolveVibrator(appCtx)
                if (vib != null && vib.hasVibrator()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val attrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        @Suppress("DEPRECATION")
                        vib.vibrate(VibrationEffect.createWaveform(callVibrationPattern, 0), attrs)
                    } else {
                        @Suppress("DEPRECATION")
                        vib.vibrate(callVibrationPattern, 0)
                    }
                    vibrator = vib
                }
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            stopLocked()
        }
    }

    private fun stopLocked() {
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    fun resolveVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}

object NotificationPrefsCache {
    private const val PREFS_NAME = "loyalchat_notif_prefs_cache"
    private const val KEY_MESSAGES = "msg_enabled"
    private const val KEY_CALLS = "calls_enabled"
    private const val KEY_NEWS = "news_enabled"
    private const val KEY_SOUNDS = "sounds_enabled"
    private const val KEY_FCM_TOKEN = "cached_fcm_token"
    private const val KEY_SETUP_PROMPT_SHOWN = "alert_setup_prompt_shown"

    fun savePrefs(context: Context, prefs: NotificationPreferences) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MESSAGES, prefs.messageNotifications)
            .putBoolean(KEY_CALLS, prefs.callNotifications)
            .putBoolean(KEY_NEWS, prefs.newsNotifications)
            .putBoolean(KEY_SOUNDS, prefs.inAppSounds)
            .apply()
    }

    fun loadPrefs(context: Context): NotificationPreferences {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return NotificationPreferences(
            messageNotifications = sp.getBoolean(KEY_MESSAGES, true),
            callNotifications = sp.getBoolean(KEY_CALLS, true),
            newsNotifications = sp.getBoolean(KEY_NEWS, true),
            inAppSounds = sp.getBoolean(KEY_SOUNDS, true)
        )
    }

    fun saveFcmToken(context: Context, token: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FCM_TOKEN, token)
            .apply()
    }

    fun getFcmToken(context: Context): String? {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FCM_TOKEN, null)
            ?.takeIf { it.isNotBlank() }
    }

    fun hasCompletedAlertSetupPrompt(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SETUP_PROMPT_SHOWN, false)
    }

    fun markAlertSetupPromptShown(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SETUP_PROMPT_SHOWN, true)
            .apply()
    }
}

object LoyalChatNotificationManager {
    const val CHANNEL_MESSAGES = "loyalchat_messages_v2"
    const val CHANNEL_NOTIFICATIONS = "loyalchat_notifications_v2"
    const val CHANNEL_INCOMING_CALLS = "loyalchat_incoming_calls_v2"

    const val EXTRA_ACTION_TYPE = "loyalchat_action_type"
    const val EXTRA_CONVERSATION_ID = "loyalchat_conversation_id"
    const val EXTRA_POST_ID = "loyalchat_post_id"
    const val EXTRA_CALL_ID = "loyalchat_call_id"
    const val EXTRA_ROOM_TOPIC = "loyalchat_room_topic"
    const val EXTRA_CALLER_ID = "loyalchat_caller_id"
    const val EXTRA_CALLER_NAME = "loyalchat_caller_name"
    const val EXTRA_CALLER_AVATAR = "loyalchat_caller_avatar"
    const val EXTRA_CALL_TYPE = "loyalchat_call_type"

    const val ACTION_OPEN_CHAT = "open_chat"
    const val ACTION_OPEN_POST = "open_post"
    const val ACTION_OPEN_NOTIFICATIONS = "open_notifications"
    const val ACTION_INCOMING_CALL = "incoming_call"
    const val ACTION_ANSWER_CALL = "answer_call"
    const val ACTION_DECLINE_CALL = "decline_call"

    const val BROADCAST_CALL_DISMISSED = "com.example.loyalchat.ACTION_CALL_DISMISSED"

    private const val INCOMING_CALL_NOTIF_BASE = 90_000
    private val MESSAGE_VIBRATION = longArrayOf(0L, 180L, 90L, 180L)
    private val ALERT_VIBRATION = longArrayOf(0L, 220L)
    private val CALL_VIBRATION = longArrayOf(0L, 650L, 500L, 650L)

    // Dedup recent alerts (e.g. when both FCM and Supabase Realtime deliver the same event)
    private val recentAlertTimestamps = ConcurrentHashMap<String, Long>()
    private const val DEDUP_WINDOW_MS = 12_000L

    @Volatile
    var activeCallNotificationId: Int? = null
        private set

    @Volatile
    var isAppInForeground: Boolean = false

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val msgSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val msgAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val messageChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Heads-up popups, tones, and vibration for direct and group messages"
            enableVibration(true)
            vibrationPattern = MESSAGE_VIBRATION
            enableLights(true)
            lightColor = 0xFF087BF0.toInt()
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
            setSound(msgSound, msgAudioAttrs)
        }

        val alertAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val notifChannel = NotificationChannel(
            CHANNEL_NOTIFICATIONS,
            "Activity & Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Heads-up popups for likes, comments, follows, and announcements"
            enableVibration(true)
            vibrationPattern = ALERT_VIBRATION
            enableLights(true)
            lightColor = 0xFF087BF0.toInt()
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
            setSound(msgSound, alertAudioAttrs)
        }

        val callSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) ?: msgSound
        val callAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val callChannel = NotificationChannel(
            CHANNEL_INCOMING_CALLS,
            "Incoming Voice & Video Calls",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Full-screen ringing alerts for incoming voice and video calls"
            enableVibration(true)
            vibrationPattern = CALL_VIBRATION
            enableLights(true)
            lightColor = 0xFF16A34A.toInt()
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
            setShowBadge(true)
            setSound(callSound, callAudioAttrs)
        }

        mgr.createNotificationChannel(messageChannel)
        mgr.createNotificationChannel(notifChannel)
        mgr.createNotificationChannel(callChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            mgr?.canUseFullScreenIntent() == true
        } else {
            true
        }
    }

    fun buildAppNotificationSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildFullScreenIntentSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(
                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildAppNotificationSettingsIntent(context)
        }
    }

    fun buildAppDetailsSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun isBatteryUnrestricted(context: Context): Boolean {
        val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            ?: return false
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
    }

    private fun shouldSuppressDuplicate(dedupKey: String): Boolean {
        if (dedupKey.isBlank()) return false
        val now = System.currentTimeMillis()
        val prev = recentAlertTimestamps.put(dedupKey, now)
        if (recentAlertTimestamps.size > 120) {
            recentAlertTimestamps.entries.removeIf { now - it.value > DEDUP_WINDOW_MS * 3 }
        }
        return prev != null && (now - prev) < DEDUP_WINDOW_MS
    }

    fun playAlertToneAndVibrate(context: Context, isMessage: Boolean = true) {
        val prefs = NotificationPrefsCache.loadPrefs(context)
        if (prefs.inAppSounds) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val rt = RingtoneManager.getRingtone(context.applicationContext, uri)
                rt?.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                rt?.play()
            }
        }
        runCatching {
            val vib = IncomingCallRinger.resolveVibrator(context.applicationContext)
            if (vib != null && vib.hasVibrator()) {
                val pattern = if (isMessage) MESSAGE_VIBRATION else ALERT_VIBRATION
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(pattern, -1)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun showMessageNotification(
        context: Context,
        conversationId: String,
        senderName: String,
        messageText: String,
        dedupKey: String = "",
        isGroup: Boolean = false,
        groupTitle: String? = null
    ) {
        val prefs = NotificationPrefsCache.loadPrefs(context)
        if (!prefs.messageNotifications) return
        if (shouldSuppressDuplicate(dedupKey.ifBlank { "msg:$conversationId:$senderName:$messageText" })) return

        ensureChannels(context)
        if (!hasNotificationPermission(context)) {
            if (isAppInForeground) playAlertToneAndVibrate(context, isMessage = true)
            return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ACTION_TYPE, ACTION_OPEN_CHAT)
            putExtra(EXTRA_CONVERSATION_ID, conversationId)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            conversationId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isGroup && !groupTitle.isNullOrBlank()) "$groupTitle • $senderName" else senderName
        val safeBody = messageText.ifBlank { "Sent you a message" }
        val senderPerson = Person.Builder().setName(senderName.ifBlank { "LoyalChat User" }).build()
        val messagingStyle = NotificationCompat.MessagingStyle(senderPerson)
            .setConversationTitle(if (isGroup) groupTitle else null)
            .addMessage(safeBody, System.currentTimeMillis(), senderPerson)

        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(safeBody)
            .setStyle(messagingStyle)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
            .setVibrate(MESSAGE_VIBRATION)
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            .setAutoCancel(true)
            .setColor(0xFF087BF0.toInt())
            .setContentIntent(contentPending)
            .setGroup("loyalchat_messages_group")

        val notifId = (conversationId.hashCode() and 0x7FFF) + 10_000
        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }

    @SuppressLint("MissingPermission")
    fun showActivityNotification(
        context: Context,
        notificationId: String,
        title: String,
        body: String,
        postId: String? = null
    ) {
        val prefs = NotificationPrefsCache.loadPrefs(context)
        if (!prefs.newsNotifications) return
        if (shouldSuppressDuplicate("notif:$notificationId:$title:$body")) return

        ensureChannels(context)
        if (!hasNotificationPermission(context)) {
            if (isAppInForeground) playAlertToneAndVibrate(context, isMessage = false)
            return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!postId.isNullOrBlank()) {
                putExtra(EXTRA_ACTION_TYPE, ACTION_OPEN_POST)
                putExtra(EXTRA_POST_ID, postId)
            } else {
                putExtra(EXTRA_ACTION_TYPE, ACTION_OPEN_NOTIFICATIONS)
            }
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notificationId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_NOTIFICATIONS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "LoyalChat" })
            .setContentText(body.ifBlank { "You have a new notification" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.ifBlank { "You have a new notification" }))
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
            .setVibrate(ALERT_VIBRATION)
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            .setAutoCancel(true)
            .setColor(0xFF087BF0.toInt())
            .setContentIntent(contentPending)

        val notifId = (notificationId.hashCode() and 0x7FFF) + 40_000
        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }

    @SuppressLint("MissingPermission")
    fun showIncomingCallNotification(
        context: Context,
        payload: IncomingCallPayload,
        launchFullScreenImmediately: Boolean = true
    ) {
        val prefs = NotificationPrefsCache.loadPrefs(context)
        if (!prefs.callNotifications) return

        ensureChannels(context)
        wakeScreenBriefly(context)
        IncomingCallRinger.start(context, playSound = true)

        val fullScreenIntent = Intent(context, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putCallExtras(payload, ACTION_INCOMING_CALL)
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            payload.callId.hashCode() + 1,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val answerIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putCallExtras(payload, ACTION_ANSWER_CALL)
        }
        val answerPending = PendingIntent.getActivity(
            context,
            payload.callId.hashCode() + 2,
            answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, CallNotificationActionReceiver::class.java).apply {
            action = ACTION_DECLINE_CALL
            putCallExtras(payload, ACTION_DECLINE_CALL)
        }
        val declinePending = PendingIntent.getBroadcast(
            context,
            payload.callId.hashCode() + 3,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callerPerson = Person.Builder()
            .setName(payload.callerName.ifBlank { "LoyalChat Contact" })
            .setImportant(true)
            .build()

        val isVideo = payload.callType == CallType.VIDEO
        val callStyle = NotificationCompat.CallStyle.forIncomingCall(
            callerPerson,
            declinePending,
            answerPending
        ).setIsVideo(isVideo)

        val notifId = INCOMING_CALL_NOTIF_BASE + (payload.callId.hashCode() and 0x0FFF)
        activeCallNotificationId = notifId

        if (hasNotificationPermission(context)) {
            val builder = NotificationCompat.Builder(context, CHANNEL_INCOMING_CALLS)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(payload.callerName)
                .setContentText(if (isVideo) "Incoming video call..." else "Incoming voice call...")
                .setStyle(callStyle)
                .addPerson(callerPerson)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setTimeoutAfter(45_000L)
                .setColor(if (isVideo) 0xFF087BF0.toInt() else 0xFF16A34A.toInt())
                .setContentIntent(fullScreenPending)
                .setFullScreenIntent(fullScreenPending, true)
                .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
                .setVibrate(CALL_VIBRATION)

            val notification = builder.build().apply {
                flags = flags or Notification.FLAG_INSISTENT
            }
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }

        // Also attempt direct full-screen launch when permitted / waking from background
        if (launchFullScreenImmediately && !isAppInForeground) {
            runCatching { context.startActivity(fullScreenIntent) }
        }
    }

    fun dismissIncomingCallNotification(context: Context, callId: String? = null) {
        IncomingCallRinger.stop()
        val mgr = NotificationManagerCompat.from(context)
        if (!callId.isNullOrBlank()) {
            val notifId = INCOMING_CALL_NOTIF_BASE + (callId.hashCode() and 0x0FFF)
            mgr.cancel(notifId)
        }
        activeCallNotificationId?.let { mgr.cancel(it) }
        activeCallNotificationId = null
        // Tell IncomingCallActivity (if open) to close immediately
        val closeBroadcast = Intent(BROADCAST_CALL_DISMISSED).apply {
            setPackage(context.packageName)
            if (!callId.isNullOrBlank()) putExtra(EXTRA_CALL_ID, callId)
        }
        context.sendBroadcast(closeBroadcast)
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenBriefly(context: Context) {
        runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (!pm.isInteractive) {
                val wl = pm.newWakeLock(
                    PowerManager.FULL_WAKE_LOCK or
                        PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        PowerManager.ON_AFTER_RELEASE,
                    "loyalchat:incoming_call_wake"
                )
                wl.acquire(10_000L)
            }
        }
    }

    fun Intent.putCallExtras(payload: IncomingCallPayload, actionType: String) {
        putExtra(EXTRA_ACTION_TYPE, actionType)
        putExtra(EXTRA_CALL_ID, payload.callId)
        putExtra(EXTRA_ROOM_TOPIC, payload.roomTopic)
        putExtra(EXTRA_CALLER_ID, payload.callerId)
        putExtra(EXTRA_CALLER_NAME, payload.callerName)
        putExtra(EXTRA_CALLER_AVATAR, payload.callerAvatarUrl)
        putExtra(EXTRA_CALL_TYPE, if (payload.callType == CallType.VIDEO) "video" else "voice")
    }
}

class CallNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val callId = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_CALL_ID).orEmpty()
        val roomTopic = intent.getStringExtra(LoyalChatNotificationManager.EXTRA_ROOM_TOPIC).orEmpty()
        LoyalChatNotificationManager.dismissIncomingCallNotification(context, callId)
        if (callId.isNotBlank()) {
            NotificationIntentBus.emit(PendingAppNotificationAction.DeclineCall(callId, roomTopic))
        }
    }
}
