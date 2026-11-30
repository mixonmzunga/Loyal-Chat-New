package com.example.backend.services

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.backend.BackendException
import com.example.backend.firebase.AuthUserSession
import com.example.backend.firebase.FirebaseAuthService
import com.example.backend.firebase.PhoneAuthController
import com.example.backend.supabase.SupabaseClient
import com.example.backend.supabase.SupabaseJson
import com.example.backend.supabase.SupabaseRealtimeClient
import com.example.backend.validation.InputValidators
import com.example.backend.validation.StorageBucket
import com.example.backend.validation.ValidationResult
import com.example.config.BackendConfig
import com.example.model.AppearancePreferences
import com.example.model.NotificationPreferences
import com.example.model.PrivacyPreferences
import com.example.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID

private val Context.loyalChatDataStore by preferencesDataStore(name = "loyalchat_appearance")

class LocalAppearanceStore(private val context: Context) {
    private val keyDarkMode = booleanPreferencesKey("dark_mode")
    private val keyLanguage = stringPreferencesKey("app_language")

    val preferencesFlow: Flow<AppearancePreferences> = context.loyalChatDataStore.data.map { prefs ->
        AppearancePreferences(
            darkMode = prefs[keyDarkMode] ?: false,
            compactDensity = false,
            appLanguage = prefs[keyLanguage] ?: "English"
        )
    }

    suspend fun save(prefs: AppearancePreferences) {
        context.loyalChatDataStore.edit { mutable ->
            mutable[keyDarkMode] = prefs.darkMode
            mutable[keyLanguage] = prefs.appLanguage
        }
    }
}

data class UploadedMediaResult(
    val storageUrlOrPath: String,
    val mediaCategory: String, // "image", "video", "file"
    val mimeType: String
)

class UploadService(
    private val context: Context,
    private val supabase: SupabaseClient
) {
    suspend fun uploadUri(
        uri: Uri,
        bucket: StorageBucket,
        ownerScopeId: String,
        onProgress: (Float) -> Unit = {}
    ): UploadedMediaResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                MimeTypeMap.getFileExtensionFromUrl(uri.toString()).lowercase()
            )
            ?: "image/jpeg"

        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw BackendException.UploadFailedException("Could not read selected file.")

        val validMime = when (val v = InputValidators.validateUpload(bucket, rawMime, bytes.size.toLong())) {
            is ValidationResult.Valid -> v.value
            is ValidationResult.Invalid -> throw BackendException.ValidationException(v.message)
        }

        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(validMime)?.ifBlank { null }
            ?: when {
                validMime.startsWith("video/") -> "mp4"
                validMime.startsWith("audio/") -> "m4a"
                validMime == "application/pdf" -> "pdf"
                validMime.contains("png") -> "png"
                validMime.contains("webp") -> "webp"
                else -> "jpg"
            }

        val objectPath = "$ownerScopeId/${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext"
        val resultUrl = supabase.uploadStorage(
            bucket = bucket,
            objectPath = objectPath,
            bytes = bytes,
            mimeType = validMime,
            upsert = true,
            onProgress = onProgress
        )

        val category = when {
            validMime.startsWith("video/") -> "video"
            validMime.startsWith("image/") -> "image"
            else -> "file"
        }
        UploadedMediaResult(
            storageUrlOrPath = resultUrl,
            mediaCategory = category,
            mimeType = validMime
        )
    }
}

data class LoadedUserSettings(
    val privacy: PrivacyPreferences = PrivacyPreferences(),
    val notifications: NotificationPreferences = NotificationPreferences(),
    val appearance: AppearancePreferences = AppearancePreferences(),
    val blockedUserIds: Set<String> = emptySet(),
    val blockedUsers: List<UserProfile> = emptyList()
)

class SettingsService(
    private val supabase: SupabaseClient,
    private val profileService: ProfileAndFollowService,
    private val authService: PhoneAuthController,
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    suspend fun fetchUserSettings(currentProfileId: String): LoadedUserSettings {
        val settingsRow = supabase.select(
            table = "user_settings",
            queryParams = mapOf("user_id" to "eq.$currentProfileId", "limit" to "1")
        ).firstOrNull()

        val blockedRows = supabase.select(
            table = "blocked_users",
            queryParams = mapOf("blocker_id" to "eq.$currentProfileId")
        )
        val blockedIds = blockedRows.mapNotNull { SupabaseRowMapper.asStr(it, "blocked_id") }.toSet()
        val blockedProfiles = if (blockedIds.isNotEmpty()) {
            // Query profiles directly when blocked (public_profiles excludes blocked_users)
            supabase.select(
                table = "profiles",
                queryParams = mapOf(
                    "select" to "id,full_name,username,bio,avatar_url,cover_image_url,location,is_verified,is_online,last_seen_at,profile_visibility,created_at",
                    "id" to "in.(${blockedIds.joinToString(",")})"
                )
            ).map { SupabaseRowMapper.toUserProfile(it) }
        } else emptyList()

        return if (settingsRow != null) {
            LoadedUserSettings(
                privacy = SupabaseRowMapper.toPrivacyPrefs(settingsRow),
                notifications = SupabaseRowMapper.toNotificationPrefs(settingsRow),
                appearance = SupabaseRowMapper.toAppearancePrefs(settingsRow),
                blockedUserIds = blockedIds,
                blockedUsers = blockedProfiles
            )
        } else {
            LoadedUserSettings(
                blockedUserIds = blockedIds,
                blockedUsers = blockedProfiles
            )
        }
    }

    suspend fun savePrivacyPreferences(profileId: String, prefs: PrivacyPreferences) {
        supabase.insert(
            table = "user_settings",
            payload = mapOf(
                "user_id" to profileId,
                "last_seen_visibility" to prefs.lastSeenVisibility,
                "profile_visibility" to prefs.profilePhotoVisibility,
                "read_receipts_enabled" to prefs.readReceiptsEnabled,
                "allow_group_invites" to prefs.allowGroupInvites
            ),
            upsert = true,
            onConflict = "user_id"
        )
        supabase.patch(
            table = "profiles",
            filterParams = mapOf("id" to "eq.$profileId"),
            payload = mapOf("profile_visibility" to prefs.profilePhotoVisibility.lowercase())
        )
    }

    suspend fun saveNotificationPreferences(profileId: String, prefs: NotificationPreferences) {
        supabase.insert(
            table = "user_settings",
            payload = mapOf(
                "user_id" to profileId,
                "message_notifications" to prefs.messageNotifications,
                "call_notifications" to prefs.callNotifications,
                "news_notifications" to prefs.newsNotifications,
                "in_app_sounds" to prefs.inAppSounds
            ),
            upsert = true,
            onConflict = "user_id"
        )
    }

    suspend fun saveAppearancePreferences(profileId: String, prefs: AppearancePreferences) {
        supabase.insert(
            table = "user_settings",
            payload = mapOf(
                "user_id" to profileId,
                "theme" to if (prefs.darkMode) "dark" else "light",
                "language" to prefs.appLanguage
            ),
            upsert = true,
            onConflict = "user_id"
        )
    }

    suspend fun toggleBlockUser(currentProfileId: String, targetUserId: String, currentlyBlocked: Boolean) {
        if (currentlyBlocked) {
            supabase.delete(
                table = "blocked_users",
                filterParams = mapOf(
                    "blocker_id" to "eq.$currentProfileId",
                    "blocked_id" to "eq.$targetUserId"
                )
            )
        } else {
            supabase.insert(
                table = "blocked_users",
                payload = mapOf(
                    "blocker_id" to currentProfileId,
                    "blocked_id" to targetUserId
                ),
                upsert = true,
                onConflict = "blocker_id,blocked_id"
            )
        }
    }

    suspend fun submitReport(
        reporterId: String,
        targetType: String,
        targetId: String,
        reason: String,
        description: String? = null
    ) {
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) {
            throw BackendException.ValidationException("Provide a reason for your report.")
        }
        supabase.insert(
            table = "reports",
            payload = mapOf(
                "reporter_id" to reporterId,
                "target_type" to targetType,
                "target_id" to targetId,
                "reason" to cleanReason,
                "description" to description?.trim()
            )
        )
    }

    suspend fun deleteAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            supabase.ensureConfigured()
            val token = authService.getIdToken(forceRefresh = true)
                ?: throw BackendException.UnauthorizedException()
            val url = "${BackendConfig.supabaseUrl}/functions/v1/delete-account"
            val req = Request.Builder()
                .url(url)
                .post("{}".toRequestBody("application/json".toMediaType()))
                .addHeader("Authorization", "Bearer $token")
                .addHeader("apikey", BackendConfig.supabasePublishableKey)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val parsed = SupabaseJson.parseObject(body)
                    val msg = (parsed?.get("error") as? String)
                        ?: "Account deletion failed (${resp.code}). Ensure delete-account Edge Function is deployed."
                    throw BackendException.ServerException(msg)
                }
            }
            authService.signOut()
        }
    }
}

class LoyalChatBackend(
    appContext: Context
) {
    val authService: PhoneAuthController = FirebaseAuthService()

    val supabaseClient: SupabaseClient = SupabaseClient(
        accessTokenProvider = { forceRefresh -> authService.getIdToken(forceRefresh) }
    )

    val realtimeClient: SupabaseRealtimeClient = SupabaseRealtimeClient(
        accessTokenProvider = { forceRefresh -> authService.getIdToken(forceRefresh) }
    )

    val profileService = ProfileAndFollowService(supabaseClient)
    val chatService = ChatAndMessagingService(supabaseClient, realtimeClient, profileService)
    val groupService = GroupService(supabaseClient, profileService)
    val postService = PostAndCommentService(supabaseClient, realtimeClient, profileService)
    val discoveryService = NotificationAndDiscoveryService(
        supabaseClient, realtimeClient, profileService, groupService, postService
    )
    val uploadService = UploadService(appContext.applicationContext, supabaseClient)
    val settingsService = SettingsService(supabaseClient, profileService, authService)
    val localAppearanceStore = LocalAppearanceStore(appContext.applicationContext)

    fun currentSession(): AuthUserSession? = authService.currentSession.value
}
