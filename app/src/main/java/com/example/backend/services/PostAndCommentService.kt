package com.example.backend.services

import com.example.backend.BackendException
import com.example.backend.supabase.PostgresChangeFilter
import com.example.backend.supabase.RealtimeDbEvent
import com.example.backend.supabase.SupabaseClient
import com.example.backend.supabase.SupabaseRealtimeClient
import com.example.model.NewsCategoryTab
import com.example.model.NewsPost
import com.example.model.PostComment
import com.example.model.UserProfile
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

class PostAndCommentService(
    private val supabase: SupabaseClient,
    private val realtime: SupabaseRealtimeClient,
    private val profileService: ProfileAndFollowService
) {
    suspend fun fetchFeedPosts(
        currentProfileId: String,
        category: NewsCategoryTab = NewsCategoryTab.FOR_YOU,
        authorIdFilter: String? = null,
        savedOnly: Boolean = false,
        searchQuery: String = "",
        limit: Int = 20,
        offset: Int = 0
    ): List<NewsPost> {
        val followingIds = profileService.getFollowingIds(currentProfileId)

        if (savedOnly) {
            val savedRows = supabase.select(
                table = "saved_posts",
                queryParams = mapOf(
                    "select" to "post_id",
                    "user_id" to "eq.$currentProfileId",
                    "order" to "created_at.desc",
                    "limit" to limit.toString(),
                    "offset" to offset.toString()
                )
            )
            val savedIds = savedRows.mapNotNull { SupabaseRowMapper.asStr(it, "post_id") }
            if (savedIds.isEmpty()) return emptyList()
            val postRows = supabase.select(
                table = "posts",
                queryParams = mapOf(
                    "id" to "in.(${savedIds.joinToString(",")})",
                    "deleted_at" to "is.null",
                    "order" to "created_at.desc"
                )
            )
            return enrichPosts(postRows, currentProfileId, followingIds)
        }

        val params = buildMap {
            put("deleted_at", "is.null")
            put("order", "created_at.desc")
            put("limit", limit.toString())
            put("offset", offset.toString())

            if (!authorIdFilter.isNullOrBlank()) {
                put("user_id", "eq.$authorIdFilter")
            } else if (category == NewsCategoryTab.FOLLOWING) {
                val ids = (followingIds + currentProfileId).distinct()
                put("user_id", "in.(${ids.joinToString(",")})")
            }

            val q = searchQuery.trim()
            if (q.isNotEmpty()) {
                put("content", "ilike.*$q*")
            }
        }

        val rows = supabase.select("posts", params)
        val enriched = enrichPosts(rows, currentProfileId, followingIds)
        return when (category) {
            NewsCategoryTab.TRENDING -> enriched.sortedByDescending { it.likesCount * 2 + it.commentsCount * 3 + it.sharesCount }
            else -> enriched
        }
    }

    private suspend fun enrichPosts(
        rows: List<Map<String, Any?>>,
        currentProfileId: String,
        followingIds: Set<String>
    ): List<NewsPost> {
        if (rows.isEmpty()) return emptyList()
        val postIds = rows.mapNotNull { SupabaseRowMapper.asStr(it, "id") }
        val postIdFilter = "in.(${postIds.joinToString(",")})"
        val authorIds = rows.mapNotNull { SupabaseRowMapper.asStr(it, "user_id") }.distinct()

        val authorsById = profileService.fetchProfilesByIds(authorIds, currentProfileId).toMutableMap()
        if (currentProfileId !in authorsById) {
            profileService.fetchProfileById(currentProfileId, currentProfileId)?.let {
                authorsById[currentProfileId] = it
            }
        }

        val mediaRows = supabase.select("post_media", mapOf("post_id" to postIdFilter))
        val likeRows = supabase.select(
            "post_likes",
            mapOf("select" to "post_id,user_id", "post_id" to postIdFilter)
        )
        val commentRows = supabase.select(
            "comments",
            mapOf(
                "select" to "id,post_id",
                "post_id" to postIdFilter,
                "deleted_at" to "is.null"
            )
        )
        val savedRows = supabase.select(
            "saved_posts",
            mapOf(
                "select" to "post_id",
                "user_id" to "eq.$currentProfileId",
                "post_id" to postIdFilter
            )
        )

        val mediaByPost = mediaRows.groupBy { SupabaseRowMapper.asStr(it, "post_id").orEmpty() }
        val likesByPost = likeRows.groupBy { SupabaseRowMapper.asStr(it, "post_id").orEmpty() }
        val commentsByPost = commentRows.groupBy { SupabaseRowMapper.asStr(it, "post_id").orEmpty() }
        val savedSet = savedRows.mapNotNull { SupabaseRowMapper.asStr(it, "post_id") }.toSet()

        return rows.map { row ->
            val pid = SupabaseRowMapper.asStr(row, "id").orEmpty()
            val uid = SupabaseRowMapper.asStr(row, "user_id").orEmpty()
            val postLikes = likesByPost[pid].orEmpty()
            val baseAuthor = authorsById[uid]
            val authorWithFollow = baseAuthor?.copy(isFollowing = uid in followingIds || uid == currentProfileId)
            SupabaseRowMapper.toNewsPost(
                row = row,
                author = authorWithFollow,
                mediaList = mediaByPost[pid].orEmpty(),
                likesCount = postLikes.size,
                commentsCount = commentsByPost[pid].orEmpty().size,
                isLiked = postLikes.any { SupabaseRowMapper.asStr(it, "user_id") == currentProfileId },
                isSaved = pid in savedSet
            )
        }
    }

    suspend fun createPost(
        author: UserProfile,
        content: String,
        uploadedMedia: List<Pair<String, String>> = emptyList(), // url to mediaType("image"|"video")
        audience: String = "public",
        locationTag: String? = null,
        feelingTag: String? = null,
        pollOptionLabels: List<String> = emptyList()
    ): NewsPost {
        val cleanContent = content.trim()
        val cleanPoll = pollOptionLabels.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanContent.isEmpty() && uploadedMedia.isEmpty() && cleanPoll.size < 2) {
            throw BackendException.ValidationException("Write something, attach media, or add at least 2 poll options.")
        }

        val firstMedia = uploadedMedia.firstOrNull()
        val mediaType = when {
            cleanPoll.size >= 2 -> "poll"
            firstMedia != null -> firstMedia.second
            else -> "none"
        }
        val pollJson = if (cleanPoll.size >= 2) {
            cleanPoll.mapIndexed { idx, label ->
                mapOf("id" to "opt_$idx", "text" to label, "votes" to 0)
            }
        } else null

        val normAudience = when (audience.lowercase()) {
            "friends", "followers" -> "followers"
            "only me", "private" -> "private"
            else -> "public"
        }

        val clientPostId = java.util.UUID.randomUUID().toString()
        val payload = buildMap<String, Any?> {
            put("id", clientPostId)
            put("user_id", author.id)
            put("content", cleanContent)
            put("media_type", mediaType)
            put("audience", normAudience)
            if (firstMedia != null) put("media_url", firstMedia.first)
            if (!locationTag.isNullOrBlank()) put("location", locationTag.trim())
            if (!feelingTag.isNullOrBlank()) put("feeling_tag", feelingTag.trim())
            if (pollJson != null) put("poll_options", pollJson)
        }

        // Use return=minimal to avoid PostgreSQL evaluating the STABLE can_view_post(id)
        // SELECT RLS policy during INSERT ... RETURNING * before the new row is visible.
        val returnedRow = supabase.insert(
            table = "posts",
            payload = payload,
            returnRepresentation = false
        ).firstOrNull()

        val created: Map<String, Any?> = returnedRow
            ?: runCatching {
                supabase.select(
                    "posts",
                    mapOf("id" to "eq.$clientPostId", "limit" to "1")
                ).firstOrNull()
            }.getOrNull()
            ?: (payload + ("created_at" to java.time.Instant.now().toString()))

        val postId = SupabaseRowMapper.asStr(created, "id").orEmpty().ifBlank { clientPostId }

        val mediaRows = coroutineScope {
            uploadedMedia.mapIndexed { idx, (url, type) ->
                async {
                    runCatching {
                        supabase.insert(
                            table = "post_media",
                            payload = mapOf(
                                "post_id" to postId,
                                "media_url" to url,
                                "media_type" to type,
                                "display_order" to idx
                            ),
                            returnRepresentation = false
                        ).firstOrNull()
                    }.getOrNull() ?: mapOf("media_url" to url, "media_type" to type, "display_order" to idx)
                }
            }.awaitAll()
        }

        return SupabaseRowMapper.toNewsPost(
            row = created,
            author = author.copy(isFollowing = true),
            mediaList = mediaRows,
            likesCount = 0,
            commentsCount = 0,
            isLiked = false,
            isSaved = false
        )
    }

    suspend fun editPost(postId: String, authorId: String, newContent: String) {
        val clean = newContent.trim()
        if (clean.isEmpty()) throw BackendException.ValidationException("Post content cannot be empty.")
        supabase.patch(
            table = "posts",
            filterParams = mapOf("id" to "eq.$postId", "user_id" to "eq.$authorId"),
            payload = mapOf("content" to clean),
            returnRepresentation = false
        )
    }

    suspend fun editPostFull(
        postId: String,
        authorId: String,
        newContent: String,
        mediaItems: List<Pair<String, String>>, // url to ("image" | "video")
        mediaChanged: Boolean,
        audience: String,
        locationTag: String?,
        feelingTag: String?,
        preservePoll: Boolean = false
    ) {
        val cleanContent = newContent.trim()
        if (cleanContent.isEmpty() && mediaItems.isEmpty() && !preservePoll) {
            throw BackendException.ValidationException("Write something or attach at least one photo or video.")
        }
        val normAudience = when (audience.lowercase()) {
            "friends", "followers" -> "followers"
            "only me", "private" -> "private"
            else -> "public"
        }
        val payload = buildMap<String, Any?> {
            put("content", cleanContent)
            put("audience", normAudience)
            put("location", locationTag?.trim()?.takeIf { it.isNotEmpty() })
            put("feeling_tag", feelingTag?.trim()?.takeIf { it.isNotEmpty() })
            if (mediaChanged && !preservePoll) {
                val first = mediaItems.firstOrNull()
                put("media_type", first?.second ?: "none")
                put("media_url", first?.first)
            }
        }
        supabase.patch(
            table = "posts",
            filterParams = mapOf("id" to "eq.$postId", "user_id" to "eq.$authorId"),
            payload = payload,
            returnRepresentation = false
        )
        if (mediaChanged && !preservePoll) {
            runCatching {
                supabase.delete(
                    table = "post_media",
                    filterParams = mapOf("post_id" to "eq.$postId")
                )
            }
            if (mediaItems.isNotEmpty()) {
                coroutineScope {
                    mediaItems.mapIndexed { idx, (url, type) ->
                        async {
                            runCatching {
                                supabase.insert(
                                    table = "post_media",
                                    payload = mapOf(
                                        "post_id" to postId,
                                        "media_url" to url,
                                        "media_type" to type,
                                        "display_order" to idx
                                    ),
                                    returnRepresentation = false
                                )
                            }
                        }
                    }.awaitAll()
                }
            }
        }
    }

    suspend fun softDeletePost(postId: String, authorId: String) {
        supabase.patch(
            table = "posts",
            filterParams = mapOf("id" to "eq.$postId", "user_id" to "eq.$authorId"),
            payload = mapOf("deleted_at" to SupabaseRowMapper.nowIsoUtc()),
            returnRepresentation = false
        )
    }

    suspend fun togglePostLike(postId: String, userId: String, currentlyLiked: Boolean) {
        if (currentlyLiked) {
            supabase.delete(
                "post_likes",
                mapOf("post_id" to "eq.$postId", "user_id" to "eq.$userId")
            )
        } else {
            supabase.insert(
                "post_likes",
                mapOf("post_id" to postId, "user_id" to userId),
                upsert = true,
                onConflict = "post_id,user_id"
            )
        }
    }

    suspend fun togglePostSave(postId: String, userId: String, currentlySaved: Boolean) {
        if (currentlySaved) {
            supabase.delete(
                "saved_posts",
                mapOf("post_id" to "eq.$postId", "user_id" to "eq.$userId")
            )
        } else {
            supabase.insert(
                "saved_posts",
                mapOf("post_id" to postId, "user_id" to userId),
                upsert = true,
                onConflict = "user_id,post_id"
            )
        }
    }

    suspend fun fetchComments(
        postId: String,
        currentProfileId: String,
        limit: Int = 50,
        offset: Int = 0
    ): List<PostComment> {
        val rows = supabase.select(
            table = "comments",
            queryParams = mapOf(
                "post_id" to "eq.$postId",
                "deleted_at" to "is.null",
                "order" to "created_at.asc",
                "limit" to limit.toString(),
                "offset" to offset.toString()
            )
        )
        if (rows.isEmpty()) return emptyList()

        val authorIds = rows.mapNotNull { SupabaseRowMapper.asStr(it, "user_id") }.distinct()
        val profiles = profileService.fetchProfilesByIds(authorIds, currentProfileId).toMutableMap()
        if (currentProfileId !in profiles) {
            profileService.fetchProfileById(currentProfileId, currentProfileId)?.let {
                profiles[currentProfileId] = it
            }
        }

        val commentIds = rows.mapNotNull { SupabaseRowMapper.asStr(it, "id") }
        val likeRows = supabase.select(
            "comment_likes",
            mapOf("comment_id" to "in.(${commentIds.joinToString(",")})")
        )
        val likesByComment = likeRows.groupBy { SupabaseRowMapper.asStr(it, "comment_id").orEmpty() }
        val authorByCommentId = rows.associate { row ->
            val cid = SupabaseRowMapper.asStr(row, "id").orEmpty()
            val uid = SupabaseRowMapper.asStr(row, "user_id").orEmpty()
            cid to profiles[uid]?.fullName
        }

        return rows.map { row ->
            val cid = SupabaseRowMapper.asStr(row, "id").orEmpty()
            val uid = SupabaseRowMapper.asStr(row, "user_id").orEmpty()
            val parentId = SupabaseRowMapper.asStr(row, "parent_comment_id")
            val likes = likesByComment[cid].orEmpty()
            SupabaseRowMapper.toPostComment(
                row = row,
                author = profiles[uid],
                likesCount = likes.size,
                isLiked = likes.any { SupabaseRowMapper.asStr(it, "user_id") == currentProfileId },
                replyToName = parentId?.let { authorByCommentId[it] }
            )
        }
    }

    suspend fun addComment(
        postId: String,
        author: UserProfile,
        text: String,
        parentCommentId: String? = null,
        replyToName: String? = null
    ): PostComment {
        val clean = text.trim()
        if (clean.isEmpty()) throw BackendException.ValidationException("Comment cannot be empty.")
        val payload = buildMap<String, Any?> {
            put("post_id", postId)
            put("user_id", author.id)
            put("content", clean)
            if (!parentCommentId.isNullOrBlank()) put("parent_comment_id", parentCommentId)
        }
        val row = supabase.insert("comments", payload).firstOrNull()
            ?: throw BackendException.ServerException("Comment could not be posted.")
        return SupabaseRowMapper.toPostComment(
            row = row,
            author = author,
            replyToName = replyToName
        )
    }

    suspend fun editComment(commentId: String, userId: String, newText: String) {
        val clean = newText.trim()
        if (clean.isEmpty()) throw BackendException.ValidationException("Comment cannot be empty.")
        supabase.patch(
            table = "comments",
            filterParams = mapOf("id" to "eq.$commentId", "user_id" to "eq.$userId"),
            payload = mapOf("content" to clean)
        )
    }

    suspend fun softDeleteComment(commentId: String, userId: String) {
        supabase.patch(
            table = "comments",
            filterParams = mapOf("id" to "eq.$commentId", "user_id" to "eq.$userId"),
            payload = mapOf("deleted_at" to SupabaseRowMapper.nowIsoUtc())
        )
    }

    suspend fun toggleCommentLike(commentId: String, userId: String, currentlyLiked: Boolean) {
        if (currentlyLiked) {
            supabase.delete(
                "comment_likes",
                mapOf("comment_id" to "eq.$commentId", "user_id" to "eq.$userId")
            )
        } else {
            supabase.insert(
                "comment_likes",
                mapOf("comment_id" to commentId, "user_id" to userId),
                upsert = true,
                onConflict = "comment_id,user_id"
            )
        }
    }

    fun subscribeFeedEvents(
        onReconnected: suspend () -> Unit
    ): Flow<RealtimeDbEvent> = realtime.subscribePostgresChanges(
        channelTopic = "realtime:social_feed",
        changes = listOf(
            PostgresChangeFilter(table = "posts"),
            PostgresChangeFilter(table = "comments"),
            PostgresChangeFilter(table = "post_likes")
        ),
        onReconnected = onReconnected
    )
}
