package com.example.backend.services

import android.content.Context
import android.util.Log
import com.example.backend.firebase.PhoneAuthController
import com.example.backend.supabase.SupabaseClient
import com.example.backend.supabase.SupabaseJson
import com.example.config.BackendConfig
import com.example.model.CallType
import com.example.notifications.NotificationPrefsCache
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class PushDispatchResult(
    val ok: Boolean,
    val httpCode: Int = 0,
    val sentCount: Int = 0,
    val message: String = ""
)

class PushNotificationService(
    private val appContext: Context,
    private val supabase: SupabaseClient,
    private val authService: PhoneAuthController
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun fetchCurrentFcmToken(): String? = suspendCancellableCoroutine { cont ->
        runCatching {
            FirebaseMessaging.getInstance().isAutoInitEnabled = true
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        NotificationPrefsCache.saveFcmToken(appContext, token)
                    }
                    if (cont.isActive) cont.resume(token?.takeIf { it.isNotBlank() })
                }
                .addOnFailureListener { err ->
                    Log.w(TAG, "Failed to fetch FCM token: ${err.message}")
                    if (cont.isActive) cont.resume(NotificationPrefsCache.getFcmToken(appContext))
                }
        }.onFailure { err ->
            Log.w(TAG, "FCM init error: ${err.message}")
            if (cont.isActive) cont.resume(NotificationPrefsCache.getFcmToken(appContext))
        }
    }

    suspend fun registerDeviceToken(profileId: String, explicitToken: String? = null): Boolean {
        if (!BackendConfig.isSupabaseConfigured || profileId.isBlank()) return false
        val token = explicitToken?.takeIf { it.isNotBlank() } ?: fetchCurrentFcmToken() ?: return false
        NotificationPrefsCache.saveFcmToken(appContext, token)
        return runCatching {
            supabase.insert(
                table = "user_devices",
                payload = mapOf(
                    "user_id" to profileId,
                    "device_token" to token,
                    "platform" to "android"
                ),
                upsert = true,
                onConflict = "user_id,device_token",
                returnRepresentation = false
            )
            true
        }.onFailure { err ->
            Log.w(TAG, "Failed to register FCM token in user_devices: ${err.message}")
        }.getOrDefault(false)
    }

    suspend fun unregisterDeviceToken(profileId: String) {
        if (!BackendConfig.isSupabaseConfigured || profileId.isBlank()) return
        val token = NotificationPrefsCache.getFcmToken(appContext) ?: return
        runCatching {
            supabase.delete(
                table = "user_devices",
                filterParams = mapOf(
                    "user_id" to "eq.$profileId",
                    "device_token" to "eq.$token"
                )
            )
        }
    }

    suspend fun dispatchMessagePush(
        recipientIds: List<String>,
        conversationId: String,
        messageId: String,
        senderName: String,
        previewText: String,
        isGroup: Boolean,
        groupTitle: String? = null
    ): PushDispatchResult {
        if (recipientIds.isEmpty()) return PushDispatchResult(ok = false, message = "No recipients")
        val data = buildMap<String, String> {
            put("type", "message")
            put("conversation_id", conversationId)
            put("message_id", messageId)
            put("sender_name", senderName)
            put("body", previewText)
            put("is_group", isGroup.toString())
            if (!groupTitle.isNullOrBlank()) put("group_title", groupTitle)
        }
        return postEdgePush(recipientIds = recipientIds, data = data)
    }

    suspend fun dispatchCallInvitePush(
        recipientIds: List<String>,
        callId: String,
        roomTopic: String,
        callerId: String,
        callerName: String,
        callerAvatarUrl: String?,
        callType: CallType
    ): PushDispatchResult {
        if (recipientIds.isEmpty()) return PushDispatchResult(ok = false, message = "No recipients")
        val data = buildMap<String, String> {
            put("type", "call_invite")
            put("call_id", callId)
            put("room_topic", roomTopic)
            put("caller_id", callerId)
            put("caller_name", callerName)
            put("call_type", if (callType == CallType.VIDEO) "video" else "voice")
            if (!callerAvatarUrl.isNullOrBlank()) put("caller_avatar", callerAvatarUrl)
        }
        return postEdgePush(recipientIds = recipientIds, data = data, ttlSeconds = 45)
    }

    suspend fun dispatchCallCancelPush(
        recipientIds: List<String>,
        callId: String
    ): PushDispatchResult {
        if (recipientIds.isEmpty()) return PushDispatchResult(ok = false, message = "No recipients")
        return postEdgePush(
            recipientIds = recipientIds,
            data = mapOf(
                "type" to "call_cancel",
                "call_id" to callId
            ),
            ttlSeconds = 30
        )
    }

    suspend fun dispatchActivityPush(
        recipientIds: List<String>,
        notificationId: String,
        title: String,
        body: String,
        postId: String? = null
    ): PushDispatchResult {
        if (recipientIds.isEmpty()) return PushDispatchResult(ok = false, message = "No recipients")
        val data = buildMap<String, String> {
            put("type", "notification")
            put("notification_id", notificationId)
            put("title", title)
            put("body", body)
            if (!postId.isNullOrBlank()) put("post_id", postId)
        }
        return postEdgePush(recipientIds = recipientIds, data = data)
    }

    /**
     * End-to-end closed-app push test: refreshes & saves the FCM token in Supabase,
     * then sends a real high-priority FCM push through the send-push Edge Function.
     */
    suspend fun sendSelfBackgroundPushTest(profileId: String, displayName: String): PushDispatchResult {
        if (!BackendConfig.isSupabaseConfigured) {
            return PushDispatchResult(ok = false, message = "Supabase backend is not configured.")
        }
        if (profileId.isBlank()) {
            return PushDispatchResult(ok = false, message = "Sign in first to test background push.")
        }
        val token = fetchCurrentFcmToken()
            ?: return PushDispatchResult(
                ok = false,
                message = "Could not get an FCM token. Ensure Google Play Services is enabled on this device."
            )
        val registered = registerDeviceToken(profileId, token)
        if (!registered) {
            return PushDispatchResult(
                ok = false,
                message = "Could not save device token to Supabase user_devices table."
            )
        }
        return postEdgePush(
            recipientIds = listOf(profileId),
            data = mapOf(
                "type" to "message",
                "conversation_id" to "test_bg_push",
                "message_id" to "bg_test_${System.currentTimeMillis()}",
                "sender_name" to "LoyalChat",
                "body" to "Closed-app push is active for $displayName!",
                "is_group" to "false"
            ),
            ttlSeconds = 120,
            allowSelf = true
        )
    }

    private suspend fun postEdgePush(
        recipientIds: List<String>,
        data: Map<String, String>,
        ttlSeconds: Int = 3600,
        allowSelf: Boolean = false
    ): PushDispatchResult = withContext(Dispatchers.IO) {
        if (!BackendConfig.isSupabaseConfigured) {
            return@withContext PushDispatchResult(ok = false, message = "Supabase not configured.")
        }
        val idToken = runCatching { authService.getIdToken(forceRefresh = false) }.getOrNull()
            ?: return@withContext PushDispatchResult(ok = false, message = "Not authenticated.")
        val payloadJson = SupabaseJson.toJson(
            mapOf(
                "recipient_ids" to recipientIds.distinct(),
                "data" to data,
                "ttl_seconds" to ttlSeconds,
                "allow_self" to allowSelf
            )
        )
        runCatching {
            val req = Request.Builder()
                .url("${BackendConfig.supabaseUrl}/functions/v1/send-push")
                .post(payloadJson.toRequestBody("application/json".toMediaType()))
                .addHeader("Authorization", "Bearer $idToken")
                .addHeader("apikey", BackendConfig.supabasePublishableKey)
                .build()
            httpClient.newCall(req).execute().use { res ->
                val rawBody = res.body?.string().orEmpty()
                val parsed = runCatching { SupabaseJson.parseObject(rawBody) }.getOrNull()
                if (!res.isSuccessful) {
                    val serverErr = parsed?.get("error") as? String
                    val friendly = when (res.code) {
                        404 -> "Push server (send-push) is not deployed on Supabase yet. Deploy supabase/functions/send-push to enable closed-app alerts."
                        401, 403 -> "Push server auth rejected (${res.code}). Deploy send-push with --no-verify-jwt."
                        500 -> serverErr?.takeIf { it.isNotBlank() }
                            ?: "Push server error (500). Check FIREBASE_SERVICE_ACCOUNT_JSON secret in Supabase."
                        else -> serverErr ?: "Push failed (HTTP ${res.code})."
                    }
                    Log.w(TAG, "send-push HTTP ${res.code}: $rawBody")
                    PushDispatchResult(ok = false, httpCode = res.code, message = friendly)
                } else {
                    val sent = (parsed?.get("sent") as? Number)?.toInt() ?: 0
                    val reason = parsed?.get("reason") as? String
                    val msg = when {
                        sent > 0 -> "Real FCM push sent to $sent device(s)! It works even when the app is completely closed."
                        reason == "no_registered_devices" -> "No FCM device token registered for recipient yet."
                        else -> "Push server responded OK (0 devices reached)."
                    }
                    PushDispatchResult(ok = sent > 0, httpCode = res.code, sentCount = sent, message = msg)
                }
            }
        }.getOrElse { err ->
            Log.w(TAG, "send-push network error: ${err.message}")
            PushDispatchResult(ok = false, message = "Network error reaching push server: ${err.message}")
        }
    }

    companion object {
        private const val TAG = "LoyalChatPush"
    }
}
