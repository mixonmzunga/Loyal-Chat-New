package com.example.backend.services

import androidx.compose.ui.graphics.Color
import com.example.model.AppearancePreferences
import com.example.model.AppNotification
import com.example.model.CallDirection
import com.example.model.CallRecord
import com.example.model.CallType
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.NewsCategoryTab
import com.example.model.NewsPost
import com.example.model.NotificationPreferences
import com.example.model.NotificationType
import com.example.model.PollOption
import com.example.model.PostComment
import com.example.model.PostVisualType
import com.example.model.PrivacyPreferences
import com.example.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object SupabaseRowMapper {
    private val avatarGradients = listOf(
        Color(0xFF087BF0) to Color(0xFF38BDF8),
        Color(0xFF0284C7) to Color(0xFF7DD3FC),
        Color(0xFF1D4ED8) to Color(0xFF60A5FA),
        Color(0xFF102A56) to Color(0xFF087BF0),
        Color(0xFF0369A1) to Color(0xFF00A8FF)
    )

    fun gradientForId(id: String): Pair<Color, Color> {
        val idx = abs(id.hashCode()) % avatarGradients.size
        return avatarGradients[idx]
    }

    fun asStr(map: Map<String, Any?>, key: String): String? =
        (map[key] as? String)?.takeIf { it != "null" }

    fun asBool(map: Map<String, Any?>, key: String, default: Boolean = false): Boolean =
        when (val v = map[key]) {
            is Boolean -> v
            is String -> v.equals("true", ignoreCase = true)
            is Number -> v.toInt() != 0
            else -> default
        }

    fun asInt(map: Map<String, Any?>, key: String, default: Int = 0): Int =
        when (val v = map[key]) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: default
            else -> default
        }

    @Suppress("UNCHECKED_CAST")
    fun asMap(value: Any?): Map<String, Any?>? = value as? Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    fun asListOfMaps(value: Any?): List<Map<String, Any?>> =
        (value as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()

    fun nowIsoUtc(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date())
    }

    fun parseIsoTimestampMillis(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim()
            .replace(Regex("([+\\-]\\d{2}):(\\d{2})$"), "$1$2")
            .replace("Z", "+0000")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSSZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd HH:mm:ss.SSSZ",
            "yyyy-MM-dd HH:mm:ssZ"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    fun formatRelativeTime(rawIso: String?): String {
        val millis = parseIsoTimestampMillis(rawIso)
        if (millis <= 0L) return "Recently"
        val now = System.currentTimeMillis()
        val diffSec = ((now - millis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "Just now"
            diffSec < 3600L -> "${diffSec / 60L}m ago"
            diffSec < 86_400L -> "${diffSec / 3600L}h ago"
            diffSec < 172_800L -> "Yesterday"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
        }
    }

    fun formatMessageTime(rawIso: String?): String {
        val millis = parseIsoTimestampMillis(rawIso)
        if (millis <= 0L) return "Now"
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))
    }

    fun formatDateSeparator(rawIso: String?): String {
        val millis = parseIsoTimestampMillis(rawIso)
        if (millis <= 0L) return "Today"
        val msgCal = Calendar.getInstance().apply { timeInMillis = millis }
        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        return when {
            msgCal.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                msgCal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) -> "Today"
            msgCal.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
                msgCal.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
            else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
        }
    }

    fun formatCompactCount(count: Int): String = when {
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000f).removeSuffix(".0M") + if (count % 1_000_000 == 0) "M" else ""
        count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000f).replace(".0K", "K")
        else -> count.toString()
    }

    fun toUserProfile(
        row: Map<String, Any?>,
        isFollowing: Boolean = false,
        isFollower: Boolean = false,
        postsCount: Int = 0,
        followersCount: Int = 0,
        followingCount: Int = 0
    ): UserProfile {
        val id = asStr(row, "id").orEmpty()
        val rawUsername = asStr(row, "username").orEmpty()
        val usernameDisplay = if (rawUsername.isBlank()) "@user" else if (rawUsername.startsWith("@")) rawUsername else "@$rawUsername"
        val isOnline = asBool(row, "is_online", false)
        val lastSeenRaw = asStr(row, "last_seen_at")
        val lastSeenLabel = when {
            isOnline -> "Online"
            lastSeenRaw != null -> "Last seen ${formatRelativeTime(lastSeenRaw)}"
            else -> "Last seen recently"
        }
        val (cStart, cEnd) = gradientForId(id)
        val visRaw = asStr(row, "profile_visibility") ?: "everyone"
        val visDisplay = visRaw.replaceFirstChar { it.uppercase() }

        return UserProfile(
            id = id,
            fullName = asStr(row, "full_name")?.ifBlank { usernameDisplay } ?: usernameDisplay,
            username = usernameDisplay,
            phone = asStr(row, "phone_number").orEmpty(),
            location = asStr(row, "location").orEmpty().ifBlank { "Malawi" },
            bio = asStr(row, "bio").orEmpty(),
            isOnline = isOnline,
            lastSeen = lastSeenLabel,
            isVerified = asBool(row, "is_verified", false),
            isFollowing = isFollowing,
            isFollower = isFollower,
            postsCount = postsCount,
            followersCount = formatCompactCount(followersCount),
            followingCount = formatCompactCount(followingCount),
            avatarColorStart = cStart,
            avatarColorEnd = cEnd,
            avatarUrl = asStr(row, "avatar_url"),
            coverImageUrl = asStr(row, "cover_image_url"),
            profileVisibility = visDisplay
        )
    }

    fun toChatMessage(
        row: Map<String, Any?>,
        currentProfileId: String,
        senderProfile: UserProfile?,
        reactionEmoji: String? = null,
        isReadByRecipient: Boolean = true,
        replyToText: String? = null,
        previousDateLabel: String? = null,
        resolvedAttachmentUrl: String? = null
    ): ChatMessage {
        val id = asStr(row, "id").orEmpty()
        val convId = asStr(row, "conversation_id").orEmpty()
        val senderId = asStr(row, "sender_id").orEmpty()
        val deletedAt = asStr(row, "deleted_at")
        val isDeleted = !deletedAt.isNullOrBlank()
        val createdAt = asStr(row, "created_at")
        val updatedAt = asStr(row, "updated_at")
        val msgType = asStr(row, "message_type") ?: "text"
        val dateLabel = formatDateSeparator(createdAt)
        val rawContent = asStr(row, "content").orEmpty()

        val rawAttachType = asStr(row, "attachment_type")
        val parsedMeta = com.example.model.ChatAttachmentMeta.parse(rawAttachType)
        val isVoice = msgType == "voice_note" && !isDeleted

        return ChatMessage(
            id = id,
            conversationId = convId,
            senderId = senderId,
            senderName = senderProfile?.fullName ?: "Member",
            text = if (isDeleted) "This message was deleted" else rawContent,
            timestamp = formatMessageTime(createdAt),
            isFromMe = senderId == currentProfileId,
            isRead = isReadByRecipient,
            dateSeparator = if (dateLabel != previousDateLabel) dateLabel else null,
            reaction = reactionEmoji,
            attachmentUrl = if (isDeleted) null else (resolvedAttachmentUrl ?: asStr(row, "attachment_url")),
            attachmentType = rawAttachType,
            attachmentName = if (isDeleted) null else parsedMeta.fileName,
            attachmentSizeBytes = if (isDeleted) null else parsedMeta.sizeBytes,
            stickerId = if (isDeleted) null else parsedMeta.stickerId,
            replyToMessageId = asStr(row, "reply_to_message_id"),
            replyToText = replyToText,
            isVoiceNote = isVoice,
            voiceDuration = if (isVoice) (parsedMeta.durationLabel ?: "0:14") else null,
            isEdited = !isDeleted && updatedAt != null && createdAt != null && updatedAt != createdAt,
            isDeleted = isDeleted,
            rawCreatedAt = createdAt
        )
    }

    fun toNewsPost(
        row: Map<String, Any?>,
        author: UserProfile?,
        mediaList: List<Map<String, Any?>> = emptyList(),
        likesCount: Int = 0,
        commentsCount: Int = 0,
        isLiked: Boolean = false,
        isSaved: Boolean = false,
        selectedPollOptionId: String? = null
    ): NewsPost {
        val id = asStr(row, "id").orEmpty()
        val userId = asStr(row, "user_id").orEmpty()
        val content = asStr(row, "content").orEmpty()
        val rawMediaUrl = asStr(row, "media_url")
        val mediaType = asStr(row, "media_type")
        val createdAt = asStr(row, "created_at")
        val updatedAt = asStr(row, "updated_at")
        val urls = mediaList
            .sortedBy { asInt(it, "display_order", 0) }
            .mapNotNull { asStr(it, "media_url") }
            .ifEmpty { listOfNotNull(rawMediaUrl) }

        val rawPoll = row["poll_options"] as? List<*>
        val pollOptions = rawPoll?.mapIndexedNotNull { idx, item ->
            val m = asMap(item) ?: return@mapIndexedNotNull null
            PollOption(
                id = asStr(m, "id") ?: "opt_$idx",
                text = asStr(m, "text").orEmpty(),
                votes = asInt(m, "votes", 0)
            )
        }.orEmpty()

        val visualType = when {
            pollOptions.size >= 2 || mediaType == "poll" -> PostVisualType.POLL
            mediaType == "video" && urls.isNotEmpty() -> PostVisualType.VIDEO_PREVIEW
            urls.isNotEmpty() || mediaType == "image" -> PostVisualType.DRAWABLE_IMAGE
            mediaType == "promo" -> PostVisualType.LOYALCHAT_PROMO
            mediaType == "quote" -> PostVisualType.INSPIRATIONAL_CARD
            else -> PostVisualType.NONE
        }

        val sharesCount = asInt(row, "shares_count", 0)
        val isTrending = likesCount >= 5 || commentsCount >= 3 || sharesCount >= 3

        return NewsPost(
            id = id,
            authorId = userId,
            authorName = author?.fullName ?: "LoyalChat User",
            authorUsername = author?.username ?: "@user",
            isVerified = author?.isVerified ?: false,
            isFollowingAuthor = author?.isFollowing ?: false,
            postedAt = formatRelativeTime(createdAt),
            content = content,
            category = when {
                isTrending -> NewsCategoryTab.TRENDING
                author?.isFollowing == true -> NewsCategoryTab.FOLLOWING
                else -> NewsCategoryTab.FOR_YOU
            },
            visualType = visualType,
            mediaUrl = urls.firstOrNull(),
            mediaUrls = urls,
            mediaType = mediaType,
            audience = asStr(row, "audience") ?: "public",
            likesCount = likesCount,
            commentsCount = commentsCount,
            sharesCount = sharesCount,
            isLiked = isLiked,
            isSaved = isSaved,
            isTrending = isTrending,
            locationTag = asStr(row, "location"),
            feelingTag = asStr(row, "feeling_tag"),
            isEdited = updatedAt != null && createdAt != null && updatedAt != createdAt,
            isDeleted = asStr(row, "deleted_at") != null,
            pollOptions = pollOptions,
            selectedPollOptionId = selectedPollOptionId,
            rawCreatedAt = createdAt
        )
    }

    fun toPostComment(
        row: Map<String, Any?>,
        author: UserProfile?,
        likesCount: Int = 0,
        isLiked: Boolean = false,
        replyToName: String? = null
    ): PostComment {
        val createdAt = asStr(row, "created_at")
        val updatedAt = asStr(row, "updated_at")
        return PostComment(
            id = asStr(row, "id").orEmpty(),
            postId = asStr(row, "post_id").orEmpty(),
            authorId = asStr(row, "user_id").orEmpty(),
            authorName = author?.fullName ?: "Member",
            text = asStr(row, "content").orEmpty(),
            timestamp = formatRelativeTime(createdAt),
            likesCount = likesCount,
            isLiked = isLiked,
            replyToName = replyToName,
            parentCommentId = asStr(row, "parent_comment_id"),
            isEdited = updatedAt != null && createdAt != null && updatedAt != createdAt,
            rawCreatedAt = createdAt
        )
    }

    fun toNotification(
        row: Map<String, Any?>,
        actor: UserProfile?
    ): AppNotification {
        val rawType = asStr(row, "type") ?: "account_update"
        val refType = asStr(row, "reference_type")
        val refId = asStr(row, "reference_id")
        val type = when (rawType) {
            "like" -> NotificationType.LIKE
            "comment", "comment_reply" -> NotificationType.COMMENT
            "follow" -> NotificationType.FOLLOW
            "mention" -> NotificationType.MENTION
            "message" -> NotificationType.MESSAGE
            else -> NotificationType.OFFICIAL
        }

        val actorName = actor?.fullName ?: asStr(row, "title") ?: "LoyalChat"
        val body = asStr(row, "body").orEmpty()
        val displayMsg = if (actor != null && body.startsWith(actor.fullName)) {
            body.removePrefix(actor.fullName).trimStart()
        } else body

        return AppNotification(
            id = asStr(row, "id").orEmpty(),
            userId = asStr(row, "actor_id") ?: asStr(row, "recipient_id").orEmpty(),
            actorName = actorName,
            message = displayMsg,
            timestamp = formatRelativeTime(asStr(row, "created_at")),
            type = type,
            isRead = asBool(row, "is_read", false),
            targetPostId = if (refType == "post") refId else null,
            targetConversationId = if (refType == "conversation") refId else null
        )
    }

    fun toCallRecord(
        row: Map<String, Any?>,
        currentProfileId: String,
        otherUser: UserProfile?
    ): CallRecord {
        val callerId = asStr(row, "caller_id").orEmpty()
        val receiverId = asStr(row, "receiver_id").orEmpty()
        val isOutgoing = callerId == currentProfileId
        val contactId = if (isOutgoing) receiverId else callerId
        val status = asStr(row, "status") ?: "missed"
        val direction = when {
            status == "missed" || status == "declined" -> CallDirection.MISSED
            isOutgoing -> CallDirection.OUTGOING
            else -> CallDirection.INCOMING
        }
        val durationSec = asInt(row, "duration_seconds", 0)
        val durationText = if (durationSec > 0) {
            String.format(Locale.US, "%02d:%02d", durationSec / 60, durationSec % 60)
        } else null

        return CallRecord(
            id = asStr(row, "id").orEmpty(),
            contactId = contactId,
            contactName = otherUser?.fullName ?: "LoyalChat Contact",
            callType = if (asStr(row, "call_type") == "video") CallType.VIDEO else CallType.VOICE,
            direction = direction,
            timestamp = formatRelativeTime(asStr(row, "started_at") ?: asStr(row, "created_at")),
            duration = durationText
        )
    }

    fun toPrivacyPrefs(row: Map<String, Any?>): PrivacyPreferences = PrivacyPreferences(
        lastSeenVisibility = asStr(row, "last_seen_visibility") ?: "Everyone",
        profilePhotoVisibility = asStr(row, "profile_visibility") ?: "Contacts",
        readReceiptsEnabled = asBool(row, "read_receipts_enabled", true),
        allowGroupInvites = asStr(row, "allow_group_invites") ?: "Everyone"
    )

    fun toNotificationPrefs(row: Map<String, Any?>): NotificationPreferences = NotificationPreferences(
        messageNotifications = asBool(row, "message_notifications", true),
        callNotifications = asBool(row, "call_notifications", true),
        newsNotifications = asBool(row, "news_notifications", true),
        inAppSounds = asBool(row, "in_app_sounds", true)
    )

    fun toAppearancePrefs(row: Map<String, Any?>): AppearancePreferences = AppearancePreferences(
        darkMode = asStr(row, "theme") == "dark",
        compactDensity = false,
        appLanguage = asStr(row, "language") ?: "English"
    )
}
