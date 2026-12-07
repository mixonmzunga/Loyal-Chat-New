package com.example.backend.services

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.backend.supabase.SupabaseClient
import com.example.backend.supabase.SupabaseJson
import com.example.config.BackendConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.adminVaultDataStore by preferencesDataStore(name = "loyalchat_admin_vault")

enum class AdminAuthMode {
    SIGN_IN_REQUIRED,
    ACCESS_DENIED,
    ENV_SECRET,
    CLAIMED_LOCAL,
    UNCLAIMED_SETUP
}

data class AdminAccessCheckResult(
    val isAuthorized: Boolean,
    val isClaimedByAnother: Boolean = false,
    val canClaimOwnership: Boolean = false,
    val reason: String? = null
)

data class AdminOverviewStats(
    val totalUsers: Int = 0,
    val onlineUsers: Int = 0,
    val verifiedUsers: Int = 0,
    val suspendedUsers: Int = 0,
    val totalPosts: Int = 0,
    val totalComments: Int = 0,
    val totalMessages: Int = 0,
    val totalGroups: Int = 0,
    val totalCalls: Int = 0,
    val pendingReports: Int = 0,
    val totalReports: Int = 0
)

data class AdminUserRecord(
    val id: String,
    val fullName: String,
    val username: String,
    val contact: String,
    val avatarUrl: String,
    val isActive: Boolean,
    val isOnline: Boolean,
    val isVerified: Boolean,
    val appRole: String,
    val createdAt: String
)

data class AdminReportRecord(
    val id: String,
    val reporterId: String,
    val reporterName: String,
    val targetType: String,
    val targetId: String,
    val reason: String,
    val description: String,
    val status: String,
    val createdAt: String
)

data class AdminAppSettings(
    val maintenanceMode: Boolean = false,
    val allowRegistrations: Boolean = true,
    val allowMediaUploads: Boolean = true,
    val allowCalls: Boolean = true,
    val announcementBanner: String = "",
    val updatedAt: String = ""
)

data class AdminAuditLogRecord(
    val id: String,
    val actorLabel: String,
    val action: String,
    val targetType: String,
    val targetId: String,
    val details: String,
    val createdAt: String
)

data class AdminGroupRecord(
    val id: String,
    val conversationId: String,
    val name: String,
    val description: String,
    val avatarUrl: String,
    val privacy: String,
    val createdAt: String
)

data class AdminDashboardSnapshot(
    val overview: AdminOverviewStats = AdminOverviewStats(),
    val users: List<AdminUserRecord> = emptyList(),
    val groups: List<AdminGroupRecord> = emptyList(),
    val reports: List<AdminReportRecord> = emptyList(),
    val appSettings: AdminAppSettings = AdminAppSettings(),
    val auditLogs: List<AdminAuditLogRecord> = emptyList(),
    val migrationRequired: Boolean = false,
    val warningMessage: String? = null
)

/**
 * Stores local first-run Super Admin credentials hashed with salted PBKDF2WithHmacSHA256.
 * When SUPER_ADMIN_USERNAME and SUPER_ADMIN_PASSWORD are provided via the Secrets panel
 * (BuildConfig), those environment credentials always take precedence.
 */
class LocalAdminCredentialStore(private val context: Context) {
    private val keyUsername = stringPreferencesKey("admin_username")
    private val keySalt = stringPreferencesKey("admin_salt_b64")
    private val keyPasswordHash = stringPreferencesKey("admin_hash_b64")
    private val keyOwnerUid = stringPreferencesKey("admin_owner_uid")
    private val keyOwnerEmail = stringPreferencesKey("admin_owner_email")

    val isClaimedFlow: Flow<Boolean> = context.adminVaultDataStore.data.map { prefs ->
        !prefs[keyUsername].isNullOrBlank() &&
            !prefs[keySalt].isNullOrBlank() &&
            !prefs[keyPasswordHash].isNullOrBlank()
    }

    suspend fun isClaimed(): Boolean = isClaimedFlow.first()

    suspend fun hasDifferentOwner(callerUid: String, callerEmail: String): Boolean {
        val prefs = context.adminVaultDataStore.data.first()
        val storedUid = prefs[keyOwnerUid]?.trim().orEmpty()
        val storedEmail = prefs[keyOwnerEmail]?.trim()?.lowercase().orEmpty()
        if (storedUid.isEmpty() && storedEmail.isEmpty()) return false
        val cleanUid = callerUid.trim()
        val cleanEmail = callerEmail.trim().lowercase()
        val uidMatches = storedUid.isNotEmpty() && cleanUid.isNotEmpty() && storedUid == cleanUid
        val emailMatches = storedEmail.isNotEmpty() && cleanEmail.isNotEmpty() && storedEmail == cleanEmail
        return !uidMatches && !emailMatches
    }

    suspend fun bindOwnerIfMissing(ownerUid: String, ownerEmail: String) {
        val cleanUid = ownerUid.trim()
        val cleanEmail = ownerEmail.trim().lowercase()
        if (cleanUid.isEmpty() && cleanEmail.isEmpty()) return
        context.adminVaultDataStore.edit { prefs ->
            val claimed = !prefs[keyUsername].isNullOrBlank() &&
                !prefs[keySalt].isNullOrBlank() &&
                !prefs[keyPasswordHash].isNullOrBlank()
            if (claimed && prefs[keyOwnerUid].isNullOrBlank() && prefs[keyOwnerEmail].isNullOrBlank()) {
                if (cleanUid.isNotEmpty()) prefs[keyOwnerUid] = cleanUid
                if (cleanEmail.isNotEmpty()) prefs[keyOwnerEmail] = cleanEmail
            }
        }
    }

    suspend fun configuredMode(): AdminAuthMode {
        if (BackendConfig.hasConfiguredAdminSecret) return AdminAuthMode.ENV_SECRET
        return if (isClaimed()) AdminAuthMode.CLAIMED_LOCAL else AdminAuthMode.UNCLAIMED_SETUP
    }

    suspend fun getClaimedUsernameHint(): String {
        if (BackendConfig.hasConfiguredAdminSecret) return ""
        return context.adminVaultDataStore.data.first()[keyUsername].orEmpty()
    }

    suspend fun claimCredentials(
        rawUsername: String,
        rawPassword: String,
        ownerUid: String = "",
        ownerEmail: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (BackendConfig.hasConfiguredAdminSecret) {
                throw IllegalStateException(
                    "Super Admin credentials are already managed via Secrets configuration."
                )
            }
            val cleanOwnerUid = ownerUid.trim()
            val cleanOwnerEmail = ownerEmail.trim().lowercase()
            if (cleanOwnerUid.isEmpty() && cleanOwnerEmail.isEmpty()) {
                throw IllegalStateException("Sign in with an authorized account before claiming admin access.")
            }
            val username = validateUsername(rawUsername)
            validatePassword(rawPassword)

            val salt = generateSalt()
            val hash = pbkdf2(rawPassword, salt)
            var claimedNow = false

            context.adminVaultDataStore.edit { prefs ->
                val alreadySet = !prefs[keyUsername].isNullOrBlank() &&
                    !prefs[keySalt].isNullOrBlank() &&
                    !prefs[keyPasswordHash].isNullOrBlank()
                if (!alreadySet) {
                    prefs[keyUsername] = username
                    prefs[keySalt] = Base64.encodeToString(salt, Base64.NO_WRAP)
                    prefs[keyPasswordHash] = Base64.encodeToString(hash, Base64.NO_WRAP)
                    if (cleanOwnerUid.isNotEmpty()) prefs[keyOwnerUid] = cleanOwnerUid
                    if (cleanOwnerEmail.isNotEmpty()) prefs[keyOwnerEmail] = cleanOwnerEmail
                    claimedNow = true
                }
            }

            if (!claimedNow) {
                throw IllegalStateException(
                    "Super Admin credentials have already been claimed by another account."
                )
            }
        }
    }

    suspend fun verifyCredentials(
        rawUsername: String,
        rawPassword: String,
        callerUid: String = "",
        callerEmail: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanUser = rawUsername.trim().lowercase()
        if (cleanUser.isEmpty() || rawPassword.isEmpty()) return@withContext false

        if (BackendConfig.hasConfiguredAdminSecret) {
            val expectedUser = BackendConfig.superAdminUsername.trim().lowercase()
            val expectedPass = BackendConfig.superAdminPassword
            val userMatches = constantTimeEqualSha256(cleanUser, expectedUser)
            val passMatches = constantTimeEqualSha256(rawPassword, expectedPass)
            return@withContext userMatches && passMatches
        }

        if (hasDifferentOwner(callerUid, callerEmail)) {
            return@withContext false
        }

        val prefs = context.adminVaultDataStore.data.first()
        val storedUser = prefs[keyUsername]?.trim()?.lowercase().orEmpty()
        val storedSaltB64 = prefs[keySalt].orEmpty()
        val storedHashB64 = prefs[keyPasswordHash].orEmpty()
        if (storedUser.isEmpty() || storedSaltB64.isEmpty() || storedHashB64.isEmpty()) {
            return@withContext false
        }

        val salt = runCatching { Base64.decode(storedSaltB64, Base64.NO_WRAP) }.getOrNull()
            ?: return@withContext false
        val expectedHash = runCatching { Base64.decode(storedHashB64, Base64.NO_WRAP) }.getOrNull()
            ?: return@withContext false

        val candidateHash = pbkdf2(rawPassword, salt)
        val userMatches = constantTimeEqualSha256(cleanUser, storedUser)
        val passMatches = MessageDigest.isEqual(candidateHash, expectedHash)
        val matched = userMatches && passMatches
        if (matched && (callerUid.isNotBlank() || callerEmail.isNotBlank())) {
            bindOwnerIfMissing(callerUid, callerEmail)
        }
        matched
    }

    suspend fun updateCredentials(
        currentPassword: String,
        newRawUsername: String,
        newRawPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (BackendConfig.hasConfiguredAdminSecret) {
                throw IllegalStateException(
                    "Credentials are configured via Secrets panel. Update SUPER_ADMIN_USERNAME and SUPER_ADMIN_PASSWORD there."
                )
            }
            val prefs = context.adminVaultDataStore.data.first()
            val storedUser = prefs[keyUsername].orEmpty()
            if (storedUser.isBlank()) {
                throw IllegalStateException("No local Super Admin credentials exist yet.")
            }
            if (!verifyCredentials(storedUser, currentPassword)) {
                throw IllegalArgumentException("Current password is incorrect.")
            }

            val cleanNewUser = validateUsername(newRawUsername)
            validatePassword(newRawPassword)

            val salt = generateSalt()
            val hash = pbkdf2(newRawPassword, salt)

            context.adminVaultDataStore.edit { mutable ->
                mutable[keyUsername] = cleanNewUser
                mutable[keySalt] = Base64.encodeToString(salt, Base64.NO_WRAP)
                mutable[keyPasswordHash] = Base64.encodeToString(hash, Base64.NO_WRAP)
            }
            Unit
        }
    }

    private fun validateUsername(raw: String): String {
        val clean = raw.trim()
        if (clean.length !in 3..40) {
            throw IllegalArgumentException("Username must be between 3 and 40 characters.")
        }
        if (clean.any { it.isWhitespace() }) {
            throw IllegalArgumentException("Username cannot contain spaces.")
        }
        return clean
    }

    private fun validatePassword(raw: String) {
        if (raw.length < 8) {
            throw IllegalArgumentException("Password must be at least 8 characters.")
        }
        if (raw.length > 128) {
            throw IllegalArgumentException("Password is too long.")
        }
    }

    private fun generateSalt(): ByteArray {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return bytes
    }

    private fun pbkdf2(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun constantTimeEqualSha256(a: String, b: String): Boolean {
        val digestA = MessageDigest.getInstance("SHA-256").digest(a.toByteArray(Charsets.UTF_8))
        val digestB = MessageDigest.getInstance("SHA-256").digest(b.toByteArray(Charsets.UTF_8))
        return MessageDigest.isEqual(digestA, digestB)
    }

    companion object {
        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val PBKDF2_ITERATIONS = 120_000
        private const val HASH_BITS = 256
        private const val SALT_BYTES = 16
        private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
        private const val DIGITS = "23456789"
        private const val SYMBOLS = "@#$%&*!"
        private const val ALL_CHARS = UPPER + LOWER + DIGITS + SYMBOLS

        /** Generates a cryptographically random temporary password at runtime. */
        fun generateStrongPassword(length: Int = 12): String {
            val safeLen = length.coerceAtLeast(10)
            val rng = SecureRandom()
            val chars = MutableList(safeLen) { 'a' }
            chars[0] = UPPER[rng.nextInt(UPPER.length)]
            chars[1] = LOWER[rng.nextInt(LOWER.length)]
            chars[2] = DIGITS[rng.nextInt(DIGITS.length)]
            chars[3] = SYMBOLS[rng.nextInt(SYMBOLS.length)]
            for (i in 4 until safeLen) {
                chars[i] = ALL_CHARS[rng.nextInt(ALL_CHARS.length)]
            }
            for (i in chars.lastIndex downTo 1) {
                val j = rng.nextInt(i + 1)
                val tmp = chars[i]
                chars[i] = chars[j]
                chars[j] = tmp
            }
            return chars.joinToString("")
        }
    }
}

data class LocalAdminState(
    val suspendedUserIds: Set<String> = emptySet(),
    val verifiedOverrides: Map<String, Boolean> = emptyMap(),
    val roleOverrides: Map<String, String> = emptyMap(),
    val deletedPostIds: Set<String> = emptySet(),
    val trendingOverrides: Map<String, Boolean> = emptyMap(),
    val deletedGroupIds: Set<String> = emptySet(),
    val reportStatusOverrides: Map<String, String> = emptyMap(),
    val appSettings: AdminAppSettings = AdminAppSettings(),
    val auditLogs: List<AdminAuditLogRecord> = emptyList()
)

private val Context.adminLocalStateDataStore by preferencesDataStore(name = "loyalchat_admin_local_state")

/**
 * Persists Super Admin changes locally on-device using DataStore so the entire console
 * works immediately without requiring manual Supabase SQL migration setup.
 */
class LocalAdminStateStore(private val context: Context) {
    private val keyStateJson = stringPreferencesKey("local_admin_state_json")

    suspend fun load(): LocalAdminState = withContext(Dispatchers.IO) {
        val raw = context.adminLocalStateDataStore.data.first()[keyStateJson].orEmpty()
        if (raw.isBlank()) return@withContext LocalAdminState()
        val map = runCatching { SupabaseJson.parseObject(raw) }.getOrNull() ?: return@withContext LocalAdminState()

        @Suppress("UNCHECKED_CAST")
        val suspended = (map["suspendedUserIds"] as? List<*>)?.mapNotNull { it as? String }?.toSet().orEmpty()

        @Suppress("UNCHECKED_CAST")
        val verified = (map["verifiedOverrides"] as? Map<*, *>)?.entries
            ?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val value = v as? Boolean ?: return@mapNotNull null
                key to value
            }?.toMap().orEmpty()

        @Suppress("UNCHECKED_CAST")
        val roles = (map["roleOverrides"] as? Map<*, *>)?.entries
            ?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val value = v as? String ?: return@mapNotNull null
                key to value
            }?.toMap().orEmpty()

        val deletedPosts = (map["deletedPostIds"] as? List<*>)?.mapNotNull { it as? String }?.toSet().orEmpty()
        val trending = (map["trendingOverrides"] as? Map<*, *>)?.entries
            ?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val value = v as? Boolean ?: return@mapNotNull null
                key to value
            }?.toMap().orEmpty()

        val deletedGroups = (map["deletedGroupIds"] as? List<*>)?.mapNotNull { it as? String }?.toSet().orEmpty()
        val reportStatuses = (map["reportStatusOverrides"] as? Map<*, *>)?.entries
            ?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val value = v as? String ?: return@mapNotNull null
                key to value
            }?.toMap().orEmpty()

        @Suppress("UNCHECKED_CAST")
        val settingsMap = map["appSettings"] as? Map<String, Any?>
        val appSettings = if (settingsMap != null) {
            AdminAppSettings(
                maintenanceMode = settingsMap["maintenanceMode"] as? Boolean ?: false,
                allowRegistrations = settingsMap["allowRegistrations"] as? Boolean ?: true,
                allowMediaUploads = settingsMap["allowMediaUploads"] as? Boolean ?: true,
                allowCalls = settingsMap["allowCalls"] as? Boolean ?: true,
                announcementBanner = settingsMap["announcementBanner"] as? String ?: "",
                updatedAt = settingsMap["updatedAt"] as? String ?: ""
            )
        } else {
            AdminAppSettings()
        }

        val logs = (map["auditLogs"] as? List<*>)?.mapNotNull { item ->
            @Suppress("UNCHECKED_CAST")
            val row = item as? Map<String, Any?> ?: return@mapNotNull null
            AdminAuditLogRecord(
                id = row["id"] as? String ?: java.util.UUID.randomUUID().toString(),
                actorLabel = row["actorLabel"] as? String ?: "Super Admin",
                action = row["action"] as? String ?: "",
                targetType = row["targetType"] as? String ?: "system",
                targetId = row["targetId"] as? String ?: "",
                details = row["details"] as? String ?: "",
                createdAt = row["createdAt"] as? String ?: ""
            )
        }.orEmpty()

        LocalAdminState(
            suspendedUserIds = suspended,
            verifiedOverrides = verified,
            roleOverrides = roles,
            deletedPostIds = deletedPosts,
            trendingOverrides = trending,
            deletedGroupIds = deletedGroups,
            reportStatusOverrides = reportStatuses,
            appSettings = appSettings,
            auditLogs = logs
        )
    }

    suspend fun update(transform: (LocalAdminState) -> LocalAdminState): LocalAdminState =
        withContext(Dispatchers.IO) {
            val next = transform(load())
            val payload = mapOf(
                "suspendedUserIds" to next.suspendedUserIds.toList(),
                "verifiedOverrides" to next.verifiedOverrides,
                "roleOverrides" to next.roleOverrides,
                "deletedPostIds" to next.deletedPostIds.toList(),
                "trendingOverrides" to next.trendingOverrides,
                "deletedGroupIds" to next.deletedGroupIds.toList(),
                "reportStatusOverrides" to next.reportStatusOverrides,
                "appSettings" to mapOf(
                    "maintenanceMode" to next.appSettings.maintenanceMode,
                    "allowRegistrations" to next.appSettings.allowRegistrations,
                    "allowMediaUploads" to next.appSettings.allowMediaUploads,
                    "allowCalls" to next.appSettings.allowCalls,
                    "announcementBanner" to next.appSettings.announcementBanner,
                    "updatedAt" to next.appSettings.updatedAt
                ),
                "auditLogs" to next.auditLogs.take(100).map { log ->
                    mapOf(
                        "id" to log.id,
                        "actorLabel" to log.actorLabel,
                        "action" to log.action,
                        "targetType" to log.targetType,
                        "targetId" to log.targetId,
                        "details" to log.details,
                        "createdAt" to log.createdAt
                    )
                }
            )
            val json = SupabaseJson.toJson(payload)
            context.adminLocalStateDataStore.edit { prefs ->
                prefs[keyStateJson] = json
            }
            next
        }

    fun newLog(
        actorLabel: String,
        action: String,
        targetType: String,
        targetId: String = "",
        details: String = ""
    ): AdminAuditLogRecord {
        val timestamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
            .format(java.util.Date())
        return AdminAuditLogRecord(
            id = java.util.UUID.randomUUID().toString(),
            actorLabel = actorLabel.ifBlank { "Super Admin" },
            action = action,
            targetType = targetType,
            targetId = targetId,
            details = details,
            createdAt = timestamp
        )
    }
}

class SuperAdminService(
    private val supabase: SupabaseClient
) {
    /**
     * Verifies whether the currently signed-in account is authorized to control the
     * Super Admin panel. Fails closed: if another account controls the console or the
     * signed-in user is not the designated owner / super_admin, access is denied.
     */
    suspend fun verifyAccountAdminAccess(currentEmail: String): AdminAccessCheckResult =
        withContext(Dispatchers.IO) {
            val cleanEmail = currentEmail.trim().lowercase()
            if (!BackendConfig.isSupabaseConfigured) {
                return@withContext if (cleanEmail == PRIMARY_OWNER_EMAIL) {
                    AdminAccessCheckResult(isAuthorized = true, canClaimOwnership = true)
                } else {
                    AdminAccessCheckResult(
                        isAuthorized = false,
                        isClaimedByAnother = true,
                        reason = DEFAULT_DENIED_REASON
                    )
                }
            }

            // 1. Prefer the strict single-owner server status RPC if installed
            val statusRpc = runCatching {
                val raw = supabase.rpc("get_super_admin_access_status", emptyMap())
                parseAccessStatusRpc(raw)
            }
            if (statusRpc.isSuccess && statusRpc.getOrNull() != null) {
                return@withContext statusRpc.getOrThrow()!!
            }

            // 2. Fallback to existing server-side public.is_super_admin() RPC
            val isAdminRpc = runCatching {
                val raw = supabase.rpc("is_super_admin", emptyMap()).trim().trim('"').lowercase()
                raw == "true"
            }
            if (isAdminRpc.isSuccess) {
                val allowed = isAdminRpc.getOrDefault(false)
                return@withContext if (allowed) {
                    AdminAccessCheckResult(isAuthorized = true, canClaimOwnership = true)
                } else {
                    AdminAccessCheckResult(
                        isAuthorized = false,
                        isClaimedByAnother = true,
                        reason = DEFAULT_DENIED_REASON
                    )
                }
            }

            // 3. If SQL RPC migration has not been applied yet, fail closed to primary app owner email only
            if (cleanEmail == PRIMARY_OWNER_EMAIL) {
                AdminAccessCheckResult(isAuthorized = true, canClaimOwnership = true)
            } else {
                AdminAccessCheckResult(
                    isAuthorized = false,
                    isClaimedByAnother = true,
                    reason = DEFAULT_DENIED_REASON
                )
            }
        }

    suspend fun claimServerAdminOwner(): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            if (!BackendConfig.isSupabaseConfigured) return@runCatching true
            val raw = supabase.rpc("claim_super_admin_owner", emptyMap()).trim().trim('"').lowercase()
            raw == "true"
        }
    }

    private fun parseAccessStatusRpc(raw: String): AdminAccessCheckResult? {
        val map = runCatching { SupabaseJson.parseObject(raw) }.getOrNull()
            ?: runCatching { SupabaseJson.parseObjectList(raw).firstOrNull() }.getOrNull()
            ?: return null
        val isClaimed = (map["is_claimed"] as? Boolean) ?: false
        val isAuthorized = (map["is_authorized"] as? Boolean) ?: false
        val canClaim = (map["can_claim"] as? Boolean) ?: false
        return if (isAuthorized) {
            AdminAccessCheckResult(
                isAuthorized = true,
                isClaimedByAnother = false,
                canClaimOwnership = canClaim
            )
        } else if (!isClaimed && canClaim) {
            AdminAccessCheckResult(
                isAuthorized = true,
                isClaimedByAnother = false,
                canClaimOwnership = true
            )
        } else {
            AdminAccessCheckResult(
                isAuthorized = false,
                isClaimedByAnother = true,
                canClaimOwnership = false,
                reason = DEFAULT_DENIED_REASON
            )
        }
    }

    suspend fun fetchDashboardSnapshot(userSearch: String = ""): Result<AdminDashboardSnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                supabase.ensureConfigured()
                val overview = try {
                    fetchOverviewInternal()
                } catch (t: Throwable) {
                    if (isMissingMigrationError(t)) {
                        return@runCatching AdminDashboardSnapshot(
                            migrationRequired = true,
                            warningMessage = MIGRATION_HINT
                        )
                    }
                    throw t
                }

                val users = listUsersInternal(search = userSearch, limit = 200)
                val groups = runCatching { listGroupsDirectInternal(requireAuth = true) }.getOrDefault(emptyList())
                val reports = runCatching { listReportsInternal(limit = 150) }.getOrDefault(emptyList())
                val settings = runCatching { fetchAppSettingsInternal() }.getOrDefault(AdminAppSettings())
                val logs = runCatching { listAuditLogsInternal(limit = 80) }.getOrDefault(emptyList())

                AdminDashboardSnapshot(
                    overview = overview,
                    users = users,
                    groups = groups,
                    reports = reports,
                    appSettings = settings,
                    auditLogs = logs,
                    migrationRequired = false
                )
            }
        }

    /**
     * Queries real Supabase REST tables directly (public_profiles, posts, comments,
     * messages, groups, calls, reports) when the optional admin_* SQL RPC migration
     * has not been applied yet. Never fabricates mock data.
     */
    suspend fun fetchDirectLiveSnapshot(
        userSearch: String = "",
        requireAuth: Boolean = true
    ): Result<AdminDashboardSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            supabase.ensureConfigured()
            coroutineScope {
                val profilesDef = async {
                    runCatching {
                        val params = buildMap {
                            put("select", "id,full_name,username,location,avatar_url,is_verified,is_online,created_at")
                            put("order", "is_online.desc,created_at.desc")
                            put("limit", "250")
                            val q = userSearch.trim()
                            if (q.isNotEmpty()) {
                                put("or", "(full_name.ilike.*$q*,username.ilike.*$q*,location.ilike.*$q*)")
                            }
                        }
                        supabase.select("public_profiles", params, requireAuth = requireAuth)
                    }.getOrDefault(emptyList())
                }
                val postsDef = async {
                    runCatching {
                        supabase.select(
                            table = "posts",
                            queryParams = mapOf(
                                "select" to "id,is_trending",
                                "is_deleted" to "eq.false",
                                "limit" to "500"
                            ),
                            requireAuth = requireAuth
                        )
                    }.getOrDefault(emptyList())
                }
                val commentsDef = async {
                    runCatching {
                        supabase.select(
                            table = "comments",
                            queryParams = mapOf(
                                "select" to "id",
                                "is_deleted" to "eq.false",
                                "limit" to "1000"
                            ),
                            requireAuth = requireAuth
                        )
                    }.getOrDefault(emptyList())
                }
                val messagesDef = async {
                    runCatching {
                        supabase.select(
                            table = "messages",
                            queryParams = mapOf(
                                "select" to "id",
                                "is_deleted" to "eq.false",
                                "limit" to "1000"
                            ),
                            requireAuth = requireAuth
                        )
                    }.getOrDefault(emptyList())
                }
                val groupsDef = async {
                    runCatching { listGroupsDirectInternal(requireAuth = requireAuth) }.getOrDefault(emptyList())
                }
                val callsDef = async {
                    runCatching {
                        supabase.select(
                            table = "calls",
                            queryParams = mapOf("select" to "id", "limit" to "500"),
                            requireAuth = requireAuth
                        )
                    }.getOrDefault(emptyList())
                }
                val reportsDef = async {
                    runCatching {
                        supabase.select(
                            table = "reports",
                            queryParams = mapOf(
                                "select" to "id,reporter_id,target_type,target_id,reason,description,status,created_at",
                                "order" to "created_at.desc",
                                "limit" to "200"
                            ),
                            requireAuth = requireAuth
                        )
                    }.getOrDefault(emptyList())
                }

                val profileRows = profilesDef.await()
                val nameById = profileRows.associate { row ->
                    row.strOf("id") to row.strOf("full_name").ifBlank { row.strOf("username").ifBlank { "User" } }
                }
                val users = profileRows.map { row ->
                    AdminUserRecord(
                        id = row.strOf("id"),
                        fullName = row.strOf("full_name").ifBlank { row.strOf("username").ifBlank { "User" } },
                        username = row.strOf("username"),
                        contact = row.strOf("location"),
                        avatarUrl = row.strOf("avatar_url"),
                        isActive = true,
                        isOnline = row.boolOf("is_online", default = false),
                        isVerified = row.boolOf("is_verified", default = false),
                        appRole = "user",
                        createdAt = row.strOf("created_at")
                    )
                }
                val postRows = postsDef.await()
                val commentRows = commentsDef.await()
                val messageRows = messagesDef.await()
                val groups = groupsDef.await()
                val callRows = callsDef.await()
                val reportRows = reportsDef.await().map { row ->
                    val reporterId = row.strOf("reporter_id")
                    AdminReportRecord(
                        id = row.strOf("id"),
                        reporterId = reporterId,
                        reporterName = nameById[reporterId] ?: "User",
                        targetType = row.strOf("target_type"),
                        targetId = row.strOf("target_id"),
                        reason = row.strOf("reason"),
                        description = row.strOf("description"),
                        status = row.strOf("status").ifBlank { "pending" },
                        createdAt = row.strOf("created_at")
                    )
                }

                val overview = AdminOverviewStats(
                    totalUsers = users.size,
                    onlineUsers = users.count { it.isOnline },
                    verifiedUsers = users.count { it.isVerified },
                    suspendedUsers = 0,
                    totalPosts = postRows.size,
                    totalComments = commentRows.size,
                    totalMessages = messageRows.size,
                    totalGroups = groups.size,
                    totalCalls = callRows.size,
                    pendingReports = reportRows.count { it.status == "pending" || it.status == "reviewing" },
                    totalReports = reportRows.size
                )

                AdminDashboardSnapshot(
                    overview = overview,
                    users = users,
                    groups = groups,
                    reports = reportRows,
                    migrationRequired = true
                )
            }
        }
    }

    private suspend fun listGroupsDirectInternal(requireAuth: Boolean): List<AdminGroupRecord> {
        val rows = supabase.select(
            table = "groups",
            queryParams = mapOf(
                "select" to "id,conversation_id,name,description,avatar_url,privacy,created_at",
                "order" to "created_at.desc",
                "limit" to "250"
            ),
            requireAuth = requireAuth
        )
        return rows.map { row ->
            AdminGroupRecord(
                id = row.strOf("id"),
                conversationId = row.strOf("conversation_id"),
                name = row.strOf("name").ifBlank { "Group" },
                description = row.strOf("description"),
                avatarUrl = row.strOf("avatar_url"),
                privacy = row.strOf("privacy").ifBlank { "private" },
                createdAt = row.strOf("created_at")
            )
        }
    }

    suspend fun tryDirectDeletePost(postId: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            supabase.patch(
                table = "posts",
                filterParams = mapOf("id" to "eq.$postId"),
                payload = mapOf("is_deleted" to true),
                returnRepresentation = true
            ).isNotEmpty()
        }.getOrDefault(false)
    }

    suspend fun tryDirectTogglePostTrending(postId: String, isTrending: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                supabase.patch(
                    table = "posts",
                    filterParams = mapOf("id" to "eq.$postId"),
                    payload = mapOf("is_trending" to isTrending),
                    returnRepresentation = true
                ).isNotEmpty()
            }.getOrDefault(false)
        }

    suspend fun tryDirectDeleteGroup(groupId: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            supabase.delete(
                table = "groups",
                filterParams = mapOf("id" to "eq.$groupId")
            )
            true
        }.getOrDefault(false)
    }

    suspend fun fetchOverview(): Result<AdminOverviewStats> = withContext(Dispatchers.IO) {
        runCatching { fetchOverviewInternal() }
    }

    suspend fun listUsers(search: String = "", limit: Int = 150): Result<List<AdminUserRecord>> =
        withContext(Dispatchers.IO) {
            runCatching { listUsersInternal(search, limit) }
        }

    suspend fun setUserStatus(userId: String, isActive: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                supabase.rpc(
                    functionName = "admin_set_user_status",
                    args = mapOf("p_user_id" to userId, "p_is_active" to isActive)
                )
                Unit
            }
        }

    suspend fun setUserVerified(userId: String, isVerified: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                supabase.rpc(
                    functionName = "admin_set_user_verified",
                    args = mapOf("p_user_id" to userId, "p_is_verified" to isVerified)
                )
                Unit
            }
        }

    suspend fun setUserRole(userId: String, role: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                supabase.rpc(
                    functionName = "admin_set_user_role",
                    args = mapOf("p_user_id" to userId, "p_role" to role)
                )
                Unit
            }
        }

    suspend fun purgeUserContent(userId: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = supabase.rpc(
                functionName = "admin_purge_user_content",
                args = mapOf("p_user_id" to userId)
            )
            raw.trim().toIntOrNull() ?: 0
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            supabase.rpc(
                functionName = "admin_delete_post",
                args = mapOf("p_post_id" to postId)
            )
            Unit
        }
    }

    suspend fun togglePostTrending(postId: String, isTrending: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                supabase.rpc(
                    functionName = "admin_toggle_post_trending",
                    args = mapOf("p_post_id" to postId, "p_is_trending" to isTrending)
                )
                Unit
            }
        }

    suspend fun deleteComment(commentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            supabase.rpc(
                functionName = "admin_delete_comment",
                args = mapOf("p_comment_id" to commentId)
            )
            Unit
        }
    }

    suspend fun deleteGroup(groupId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            supabase.rpc(
                functionName = "admin_delete_group",
                args = mapOf("p_group_id" to groupId)
            )
            Unit
        }
    }

    suspend fun listReports(limit: Int = 150): Result<List<AdminReportRecord>> =
        withContext(Dispatchers.IO) {
            runCatching { listReportsInternal(limit) }
        }

    suspend fun updateReportStatus(reportId: String, status: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                supabase.rpc(
                    functionName = "admin_update_report_status",
                    args = mapOf("p_report_id" to reportId, "p_status" to status)
                )
                Unit
            }
        }

    suspend fun sendBroadcast(title: String, body: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = supabase.rpc(
                    functionName = "admin_send_broadcast",
                    args = mapOf("p_title" to title.trim(), "p_body" to body.trim())
                )
                raw.trim().toIntOrNull() ?: 0
            }
        }

    suspend fun fetchAppSettings(): Result<AdminAppSettings> = withContext(Dispatchers.IO) {
        runCatching { fetchAppSettingsInternal() }
    }

    suspend fun updateAppSettings(settings: AdminAppSettings): Result<AdminAppSettings> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = supabase.rpc(
                    functionName = "admin_update_app_settings",
                    args = mapOf(
                        "p_maintenance_mode" to settings.maintenanceMode,
                        "p_allow_registrations" to settings.allowRegistrations,
                        "p_allow_media_uploads" to settings.allowMediaUploads,
                        "p_allow_calls" to settings.allowCalls,
                        "p_announcement_banner" to settings.announcementBanner.trim()
                    )
                )
                val map = SupabaseJson.parseObject(raw)
                if (map != null) parseAppSettings(map) else settings
            }
        }

    suspend fun listAuditLogs(limit: Int = 80): Result<List<AdminAuditLogRecord>> =
        withContext(Dispatchers.IO) {
            runCatching { listAuditLogsInternal(limit) }
        }

    private suspend fun fetchOverviewInternal(): AdminOverviewStats {
        val raw = supabase.rpc("admin_get_overview", emptyMap())
        val map = SupabaseJson.parseObject(raw).orEmpty()
        return AdminOverviewStats(
            totalUsers = map.intOf("total_users"),
            onlineUsers = map.intOf("online_users"),
            verifiedUsers = map.intOf("verified_users"),
            suspendedUsers = map.intOf("suspended_users"),
            totalPosts = map.intOf("total_posts"),
            totalComments = map.intOf("total_comments"),
            totalMessages = map.intOf("total_messages"),
            totalGroups = map.intOf("total_groups"),
            totalCalls = map.intOf("total_calls"),
            pendingReports = map.intOf("pending_reports"),
            totalReports = map.intOf("total_reports")
        )
    }

    private suspend fun listUsersInternal(search: String, limit: Int): List<AdminUserRecord> {
        val raw = supabase.rpc(
            functionName = "admin_list_users",
            args = mapOf("p_search" to search.trim(), "p_limit" to limit)
        )
        return SupabaseJson.parseObjectList(raw).map { row ->
            AdminUserRecord(
                id = row.strOf("id"),
                fullName = row.strOf("full_name").ifBlank { row.strOf("username").ifBlank { "User" } },
                username = row.strOf("username"),
                contact = row.strOf("phone_number"),
                avatarUrl = row.strOf("avatar_url"),
                isActive = row.boolOf("is_active", default = true),
                isOnline = row.boolOf("is_online", default = false),
                isVerified = row.boolOf("is_verified", default = false),
                appRole = row.strOf("app_role").ifBlank { "user" },
                createdAt = row.strOf("created_at")
            )
        }
    }

    private suspend fun listReportsInternal(limit: Int): List<AdminReportRecord> {
        val raw = supabase.rpc(
            functionName = "admin_list_reports",
            args = mapOf("p_limit" to limit)
        )
        return SupabaseJson.parseObjectList(raw).map { row ->
            AdminReportRecord(
                id = row.strOf("id"),
                reporterId = row.strOf("reporter_id"),
                reporterName = row.strOf("reporter_name").ifBlank { "User" },
                targetType = row.strOf("target_type"),
                targetId = row.strOf("target_id"),
                reason = row.strOf("reason"),
                description = row.strOf("description"),
                status = row.strOf("status").ifBlank { "pending" },
                createdAt = row.strOf("created_at")
            )
        }
    }

    private suspend fun fetchAppSettingsInternal(): AdminAppSettings {
        val rows = supabase.select(
            table = "app_admin_settings",
            queryParams = mapOf("select" to "*", "limit" to "1")
        )
        val row = rows.firstOrNull() ?: return AdminAppSettings()
        return parseAppSettings(row)
    }

    private suspend fun listAuditLogsInternal(limit: Int): List<AdminAuditLogRecord> {
        val rows = supabase.select(
            table = "admin_audit_logs",
            queryParams = mapOf(
                "select" to "id,actor_label,action,target_type,target_id,details,created_at",
                "order" to "created_at.desc",
                "limit" to limit.toString()
            )
        )
        return rows.map { row ->
            AdminAuditLogRecord(
                id = row.strOf("id"),
                actorLabel = row.strOf("actor_label").ifBlank { "Super Admin" },
                action = row.strOf("action"),
                targetType = row.strOf("target_type"),
                targetId = row.strOf("target_id"),
                details = row.strOf("details"),
                createdAt = row.strOf("created_at")
            )
        }
    }

    private fun parseAppSettings(row: Map<String, Any?>): AdminAppSettings = AdminAppSettings(
        maintenanceMode = row.boolOf("maintenance_mode", default = false),
        allowRegistrations = row.boolOf("allow_registrations", default = true),
        allowMediaUploads = row.boolOf("allow_media_uploads", default = true),
        allowCalls = row.boolOf("allow_calls", default = true),
        announcementBanner = row.strOf("announcement_banner"),
        updatedAt = row.strOf("updated_at")
    )

    private fun Map<String, Any?>.strOf(key: String): String =
        (this[key] as? String).orEmpty()

    private fun Map<String, Any?>.boolOf(key: String, default: Boolean): Boolean =
        when (val v = this[key]) {
            is Boolean -> v
            is String -> v.equals("true", ignoreCase = true)
            else -> default
        }

    private fun Map<String, Any?>.intOf(key: String): Int =
        when (val v = this[key]) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: 0
            else -> 0
        }

    companion object {
        const val PRIMARY_OWNER_EMAIL = "victoriamzunga@gmail.com"
        const val DEFAULT_DENIED_REASON =
            "Another account currently controls the Super Admin panel. You do not have access to these controls."
        const val MIGRATION_HINT =
            "Run supabase/migrations/20261205000001_super_admin_controls.sql in your Supabase SQL Editor to enable full cross-user server management, broadcasts, and audit logs. Showing live in-app metrics in read-only mode until applied."

        fun isMissingMigrationError(t: Throwable): Boolean {
            val msg = t.message.orEmpty().lowercase()
            return msg.contains("pgrst202") ||
                msg.contains("pgrst205") ||
                msg.contains("could not find the function") ||
                msg.contains("could not find the table") ||
                msg.contains("does not exist") ||
                msg.contains("404")
        }
    }
}
