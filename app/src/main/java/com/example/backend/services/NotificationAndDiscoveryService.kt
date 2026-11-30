package com.example.backend.services

import com.example.R
import com.example.backend.supabase.PostgresChangeFilter
import com.example.backend.supabase.RealtimeDbEvent
import com.example.backend.supabase.SupabaseClient
import com.example.backend.supabase.SupabaseRealtimeClient
import com.example.model.AppNotification
import com.example.model.CallRecord
import com.example.model.CallType
import com.example.model.ChatConversation
import com.example.model.MediaItem
import com.example.model.NewsPost
import com.example.model.TrendingTopic
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow

data class SearchResultsBundle(
    val people: List<UserProfile> = emptyList(),
    val groups: List<ChatConversation> = emptyList(),
    val posts: List<NewsPost> = emptyList(),
    val topics: List<TrendingTopic> = emptyList()
)

class NotificationAndDiscoveryService(
    private val supabase: SupabaseClient,
    private val realtime: SupabaseRealtimeClient,
    private val profileService: ProfileAndFollowService,
    private val groupService: GroupService,
    private val postService: PostAndCommentService
) {
    suspend fun fetchNotifications(
        currentProfileId: String,
        limit: Int = 50,
        offset: Int = 0
    ): List<AppNotification> {
        val rows = supabase.select(
            table = "notifications",
            queryParams = mapOf(
                "recipient_id" to "eq.$currentProfileId",
                "order" to "created_at.desc",
                "limit" to limit.toString(),
                "offset" to offset.toString()
            )
        )
        val actorIds = rows.mapNotNull { SupabaseRowMapper.asStr(it, "actor_id") }.distinct()
        val actors = profileService.fetchProfilesByIds(actorIds, currentProfileId)
        return rows.map { row ->
            val actorId = SupabaseRowMapper.asStr(row, "actor_id")
            SupabaseRowMapper.toNotification(row, actorId?.let { actors[it] })
        }
    }

    suspend fun markNotificationRead(notificationId: String, recipientId: String) {
        supabase.patch(
            table = "notifications",
            filterParams = mapOf(
                "id" to "eq.$notificationId",
                "recipient_id" to "eq.$recipientId"
            ),
            payload = mapOf("is_read" to true)
        )
    }

    suspend fun markAllNotificationsRead(recipientId: String) {
        supabase.patch(
            table = "notifications",
            filterParams = mapOf(
                "recipient_id" to "eq.$recipientId",
                "is_read" to "eq.false"
            ),
            payload = mapOf("is_read" to true)
        )
    }

    fun subscribeNotifications(
        currentProfileId: String,
        onReconnected: suspend () -> Unit
    ): Flow<RealtimeDbEvent> = realtime.subscribePostgresChanges(
        channelTopic = "realtime:notifs:$currentProfileId",
        changes = listOf(
            PostgresChangeFilter(
                table = "notifications",
                filter = "recipient_id=eq.$currentProfileId"
            )
        ),
        onReconnected = onReconnected
    )

    suspend fun searchAll(
        currentProfileId: String,
        query: String
    ): SearchResultsBundle {
        val people = profileService.fetchPublicProfiles(
            currentProfileId = currentProfileId,
            searchQuery = query,
            limit = 30
        )
        val groups = groupService.searchDiscoverableGroups(query)
        val posts = postService.fetchFeedPosts(
            currentProfileId = currentProfileId,
            searchQuery = query,
            limit = 25
        )
        val topics = buildTrendingTopics(posts, query)
        return SearchResultsBundle(
            people = people,
            groups = groups,
            posts = posts,
            topics = topics
        )
    }

    fun buildTrendingTopics(posts: List<NewsPost>, query: String = ""): List<TrendingTopic> {
        val hashtagRegex = Regex("#[A-Za-z0-9_]{2,30}")
        val counts = mutableMapOf<String, Int>()
        posts.forEach { post ->
            hashtagRegex.findAll(post.content).forEach { match ->
                val tag = match.value
                counts[tag] = (counts[tag] ?: 0) + 1
            }
        }
        return counts.entries
            .sortedByDescending { it.value }
            .filter { query.isBlank() || it.key.contains(query, ignoreCase = true) }
            .take(8)
            .mapIndexed { idx, (tag, count) ->
                TrendingTopic(
                    id = "topic_$idx",
                    tag = tag,
                    category = "Community",
                    postsCountLabel = "$count post${if (count == 1) "" else "s"}",
                    summary = "Active conversation in LoyalChat News around $tag"
                )
            }
    }

    suspend fun fetchCallHistory(currentProfileId: String): List<CallRecord> {
        val rows = supabase.select(
            table = "calls",
            queryParams = mapOf(
                "or" to "(caller_id.eq.$currentProfileId,receiver_id.eq.$currentProfileId)",
                "order" to "created_at.desc",
                "limit" to "40"
            )
        )
        val otherIds = rows.mapNotNull { r ->
            val caller = SupabaseRowMapper.asStr(r, "caller_id")
            val receiver = SupabaseRowMapper.asStr(r, "receiver_id")
            if (caller == currentProfileId) receiver else caller
        }.distinct()
        val profiles = profileService.fetchProfilesByIds(otherIds, currentProfileId)
        return rows.map { row ->
            val caller = SupabaseRowMapper.asStr(row, "caller_id")
            val receiver = SupabaseRowMapper.asStr(row, "receiver_id")
            val otherId = if (caller == currentProfileId) receiver else caller
            SupabaseRowMapper.toCallRecord(row, currentProfileId, otherId?.let { profiles[it] })
        }
    }

    suspend fun logCallRecord(
        callerId: String,
        receiverId: String,
        callType: CallType,
        status: String = "initiated",
        durationSeconds: Int = 0
    ): CallRecord? {
        if (callerId == receiverId || callerId.isBlank() || receiverId.isBlank()) return null
        val row = supabase.insert(
            table = "calls",
            payload = mapOf(
                "caller_id" to callerId,
                "receiver_id" to receiverId,
                "call_type" to if (callType == CallType.VIDEO) "video" else "voice",
                "status" to status,
                "duration_seconds" to durationSeconds
            )
        ).firstOrNull() ?: return null
        val profiles = profileService.fetchProfilesByIds(listOf(receiverId), callerId)
        return SupabaseRowMapper.toCallRecord(row, callerId, profiles[receiverId])
    }

    suspend fun fetchUserMediaGallery(currentProfileId: String): List<MediaItem> {
        val rows = supabase.select(
            table = "posts",
            queryParams = mapOf(
                "select" to "id,user_id,content,media_url,media_type,created_at",
                "deleted_at" to "is.null",
                "media_url" to "not.is.null",
                "order" to "created_at.desc",
                "limit" to "30"
            )
        )
        val userIds = rows.mapNotNull { SupabaseRowMapper.asStr(it, "user_id") }.distinct()
        val profiles = profileService.fetchProfilesByIds(userIds, currentProfileId)
        return rows.mapNotNull { row ->
            val url = SupabaseRowMapper.asStr(row, "media_url") ?: return@mapNotNull null
            val uid = SupabaseRowMapper.asStr(row, "user_id").orEmpty()
            val mediaType = SupabaseRowMapper.asStr(row, "media_type") ?: "image"
            MediaItem(
                id = SupabaseRowMapper.asStr(row, "id").orEmpty(),
                title = SupabaseRowMapper.asStr(row, "content").orEmpty().take(32).ifBlank { "Shared media" },
                senderName = profiles[uid]?.fullName ?: "LoyalChat Member",
                dateLabel = SupabaseRowMapper.formatRelativeTime(SupabaseRowMapper.asStr(row, "created_at")),
                isVideo = mediaType == "video",
                duration = if (mediaType == "video") "Video" else null,
                imageRes = R.drawable.img_news_landscape,
                mediaUrl = url
            )
        }
    }
}
