package com.example.backend.services

import com.example.backend.BackendException
import com.example.backend.supabase.SupabaseClient
import com.example.backend.supabase.SupabaseJson
import com.example.backend.validation.InputValidators
import com.example.backend.validation.ValidationResult
import com.example.model.UserProfile
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class ProfileAndFollowService(
    private val supabase: SupabaseClient
) {
    suspend fun getMyProfile(firebaseUid: String): UserProfile? {
        val rows = supabase.select(
            table = "profiles",
            queryParams = mapOf(
                "firebase_uid" to "eq.$firebaseUid",
                "is_active" to "eq.true",
                "limit" to "1"
            )
        )
        val row = rows.firstOrNull() ?: return null
        val id = SupabaseRowMapper.asStr(row, "id").orEmpty()
        val counts = fetchProfileCounts(id)
        return SupabaseRowMapper.toUserProfile(
            row = row,
            postsCount = counts.posts,
            followersCount = counts.followers,
            followingCount = counts.following
        )
    }

    suspend fun ensureMyProfile(
        phoneNumber: String,
        fullName: String? = null,
        username: String? = null,
        location: String? = null
    ): UserProfile {
        val suggestedUsername = if (!fullName.isNullOrBlank() && username.isNullOrBlank()) {
            InputValidators.generateDefaultUsername(fullName, phoneNumber)
        } else {
            username?.removePrefix("@")?.lowercase()
        }

        val rpcBody = buildMap<String, Any?> {
            put("p_phone_number", phoneNumber)
            if (!fullName.isNullOrBlank()) put("p_full_name", fullName.trim())
            if (!suggestedUsername.isNullOrBlank()) put("p_username", suggestedUsername)
            if (!location.isNullOrBlank()) put("p_location", location.trim())
        }

        val rawResponse = try {
            supabase.rpc("upsert_my_profile", rpcBody)
        } catch (ex: BackendException.ConflictException) {
            // Retry once with random suffix if generated default username collided
            val fallback = "${suggestedUsername ?: "loyaluser"}_${(1000..9999).random()}".take(32)
            supabase.rpc(
                "upsert_my_profile",
                rpcBody + ("p_username" to fallback)
            )
        }

        val row = SupabaseJson.parseObject(rawResponse)
            ?: throw BackendException.ServerException("Profile provisioning did not return a profile.")
        val id = SupabaseRowMapper.asStr(row, "id").orEmpty()
        val counts = fetchProfileCounts(id)
        return SupabaseRowMapper.toUserProfile(
            row = row,
            postsCount = counts.posts,
            followersCount = counts.followers,
            followingCount = counts.following
        )
    }

    suspend fun updateMyProfile(
        profileId: String,
        fullName: String,
        usernameRaw: String,
        bio: String,
        location: String,
        avatarUrl: String? = null,
        coverImageUrl: String? = null,
        profileVisibility: String? = null
    ): UserProfile {
        val cleanName = when (val res = InputValidators.validateFullName(fullName)) {
            is ValidationResult.Valid -> res.value
            is ValidationResult.Invalid -> throw BackendException.ValidationException(res.message)
        }
        val cleanUsername = when (val res = InputValidators.normalizeAndValidateUsername(usernameRaw)) {
            is ValidationResult.Valid -> res.value
            is ValidationResult.Invalid -> throw BackendException.ValidationException(res.message)
        }

        val payload = buildMap<String, Any?> {
            put("full_name", cleanName)
            put("username", cleanUsername)
            put("bio", bio.trim().take(280))
            put("location", location.trim().ifBlank { "Malawi" }.take(80))
            if (avatarUrl != null) put("avatar_url", avatarUrl)
            if (coverImageUrl != null) put("cover_image_url", coverImageUrl)
            if (profileVisibility != null) {
                val lower = profileVisibility.lowercase()
                if (lower in setOf("everyone", "contacts", "nobody")) {
                    put("profile_visibility", lower)
                }
            }
        }

        val updated = supabase.patch(
            table = "profiles",
            filterParams = mapOf("id" to "eq.$profileId"),
            payload = payload
        ).firstOrNull() ?: throw BackendException.NotFoundException("Profile could not be updated.")

        val counts = fetchProfileCounts(profileId)
        return SupabaseRowMapper.toUserProfile(
            row = updated,
            postsCount = counts.posts,
            followersCount = counts.followers,
            followingCount = counts.following
        )
    }

    suspend fun checkUsernameAvailable(usernameRaw: String, currentProfileId: String?): Boolean {
        val clean = when (val res = InputValidators.normalizeAndValidateUsername(usernameRaw)) {
            is ValidationResult.Valid -> res.value
            is ValidationResult.Invalid -> return false
        }
        val params = buildMap {
            put("select", "id")
            put("username", "ilike.$clean")
            put("limit", "1")
            if (!currentProfileId.isNullOrBlank()) {
                put("id", "neq.$currentProfileId")
            }
        }
        val rows = supabase.select("public_profiles", params)
        return rows.isEmpty()
    }

    suspend fun setOnlineStatus(profileId: String, online: Boolean) {
        supabase.patch(
            table = "profiles",
            filterParams = mapOf("id" to "eq.$profileId"),
            payload = mapOf(
                "is_online" to online,
                "last_seen_at" to SupabaseRowMapper.nowIsoUtc()
            )
        )
    }

    suspend fun fetchPublicProfiles(
        currentProfileId: String,
        searchQuery: String = "",
        limit: Int = 50,
        offset: Int = 0
    ): List<UserProfile> = coroutineScope {
        val params = buildMap {
            put("select", "id,full_name,username,bio,avatar_url,cover_image_url,location,is_verified,is_online,last_seen_at,profile_visibility,created_at")
            put("id", "neq.$currentProfileId")
            put("order", "is_online.desc,created_at.desc")
            put("limit", limit.toString())
            put("offset", offset.toString())
            val q = searchQuery.trim()
            if (q.isNotEmpty()) {
                put("or", "(full_name.ilike.*$q*,username.ilike.*$q*,location.ilike.*$q*)")
            }
        }

        val rowsDeferred = async { supabase.select("public_profiles", params) }
        val followingDeferred = async { getFollowingIds(currentProfileId) }
        val followerDeferred = async { getFollowerIds(currentProfileId) }

        val rows = rowsDeferred.await()
        val followingIds = followingDeferred.await()
        val followerIds = followerDeferred.await()

        rows.map { row ->
            val id = SupabaseRowMapper.asStr(row, "id").orEmpty()
            SupabaseRowMapper.toUserProfile(
                row = row,
                isFollowing = id in followingIds,
                isFollower = id in followerIds
            )
        }
    }

    suspend fun fetchProfileById(
        targetProfileId: String,
        currentProfileId: String
    ): UserProfile? = coroutineScope {
        val rowsDeferred = async {
            supabase.select(
                table = "public_profiles",
                queryParams = mapOf("id" to "eq.$targetProfileId", "limit" to "1")
            )
        }
        val followingDeferred = async { getFollowingIds(currentProfileId) }
        val followerDeferred = async { getFollowerIds(currentProfileId) }
        val countsDeferred = async { fetchProfileCounts(targetProfileId) }

        val row = rowsDeferred.await().firstOrNull() ?: return@coroutineScope null
        val followingIds = followingDeferred.await()
        val followerIds = followerDeferred.await()
        val counts = countsDeferred.await()
        SupabaseRowMapper.toUserProfile(
            row = row,
            isFollowing = targetProfileId in followingIds,
            isFollower = targetProfileId in followerIds,
            postsCount = counts.posts,
            followersCount = counts.followers,
            followingCount = counts.following
        )
    }

    suspend fun fetchProfilesByIds(
        ids: Collection<String>,
        currentProfileId: String
    ): Map<String, UserProfile> = coroutineScope {
        val unique = ids.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return@coroutineScope emptyMap()
        val rowsDeferred = async {
            supabase.select(
                table = "public_profiles",
                queryParams = mapOf("id" to "in.(${unique.joinToString(",")})")
            )
        }
        val followingDeferred = async { getFollowingIds(currentProfileId) }
        val followerDeferred = async { getFollowerIds(currentProfileId) }

        val rows = rowsDeferred.await()
        val followingIds = followingDeferred.await()
        val followerIds = followerDeferred.await()
        rows.associate { row ->
            val id = SupabaseRowMapper.asStr(row, "id").orEmpty()
            id to SupabaseRowMapper.toUserProfile(
                row = row,
                isFollowing = id in followingIds,
                isFollower = id in followerIds
            )
        }
    }

    suspend fun followUser(currentProfileId: String, targetUserId: String) {
        if (currentProfileId == targetUserId) {
            throw BackendException.ValidationException("You cannot follow yourself.")
        }
        supabase.insert(
            table = "follows",
            payload = mapOf(
                "follower_id" to currentProfileId,
                "following_id" to targetUserId
            ),
            upsert = true,
            onConflict = "follower_id,following_id"
        )
    }

    suspend fun unfollowUser(currentProfileId: String, targetUserId: String) {
        supabase.delete(
            table = "follows",
            filterParams = mapOf(
                "follower_id" to "eq.$currentProfileId",
                "following_id" to "eq.$targetUserId"
            )
        )
    }

    suspend fun getFollowingIds(profileId: String): Set<String> {
        val rows = supabase.select(
            table = "follows",
            queryParams = mapOf(
                "select" to "following_id",
                "follower_id" to "eq.$profileId"
            )
        )
        return rows.mapNotNull { SupabaseRowMapper.asStr(it, "following_id") }.toSet()
    }

    suspend fun getFollowerIds(profileId: String): Set<String> {
        val rows = supabase.select(
            table = "follows",
            queryParams = mapOf(
                "select" to "follower_id",
                "following_id" to "eq.$profileId"
            )
        )
        return rows.mapNotNull { SupabaseRowMapper.asStr(it, "follower_id") }.toSet()
    }

    private data class ProfileCounts(
        val posts: Int,
        val followers: Int,
        val following: Int
    )

    private suspend fun fetchProfileCounts(profileId: String): ProfileCounts = coroutineScope {
        val postRowsDeferred = async {
            supabase.select(
                table = "posts",
                queryParams = mapOf(
                    "select" to "id",
                    "user_id" to "eq.$profileId",
                    "deleted_at" to "is.null"
                )
            )
        }
        val followerRowsDeferred = async {
            supabase.select(
                table = "follows",
                queryParams = mapOf("select" to "id", "following_id" to "eq.$profileId")
            )
        }
        val followingRowsDeferred = async {
            supabase.select(
                table = "follows",
                queryParams = mapOf("select" to "id", "follower_id" to "eq.$profileId")
            )
        }
        ProfileCounts(
            posts = postRowsDeferred.await().size,
            followers = followerRowsDeferred.await().size,
            following = followingRowsDeferred.await().size
        )
    }
}
