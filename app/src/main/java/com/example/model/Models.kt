package com.example.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color

enum class AvatarStyle {
    PORTRAIT_PHOTO,
    ILLUSTRATED_PERSON,
    BRAND_LOGO,
    GROUP_BADGE
}

data class UserProfile(
    val id: String,
    val fullName: String,
    val username: String,
    val phone: String,
    val location: String,
    val bio: String,
    val isOnline: Boolean = false,
    val lastSeen: String = "Last seen recently",
    val isVerified: Boolean = false,
    val isFollowing: Boolean = false,
    val isFollower: Boolean = true,
    val postsCount: Int = 0,
    val followersCount: String = "0",
    val followingCount: String = "0",
    val avatarColorStart: Color = Color(0xFF087BF0),
    val avatarColorEnd: Color = Color(0xFF38BDF8),
    @DrawableRes val photoRes: Int? = null,
    val avatarUrl: String? = null,
    val coverImageUrl: String? = null,
    val profileVisibility: String = "Everyone",
    val isFemaleAvatar: Boolean = false,
    val isBrand: Boolean = false
)

data class CountryCode(
    val name: String,
    val code: String,
    val dialCode: String,
    val flagEmoji: String
)

enum class ChatFilterTab(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    PERSONAL("Personal"),
    GROUPS("Groups"),
    FAVORITES("Favorites")
}

data class ChatMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val timestamp: String,
    val isFromMe: Boolean,
    val isRead: Boolean = true,
    val dateSeparator: String? = null,
    val reaction: String? = null,
    @DrawableRes val attachmentImageRes: Int? = null,
    val attachmentUrl: String? = null,
    val attachmentType: String? = null,
    val attachmentName: String? = null,
    val attachmentSizeBytes: Long? = null,
    val stickerId: String? = null,
    val replyToMessageId: String? = null,
    val replyToText: String? = null,
    val isVoiceNote: Boolean = false,
    val voiceDuration: String? = null,
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val sendFailed: Boolean = false,
    val isPending: Boolean = false,
    val rawCreatedAt: String? = null
)

data class ParsedAttachmentMeta(
    val mimeType: String,
    val fileName: String? = null,
    val sizeBytes: Long? = null,
    val durationLabel: String? = null,
    val stickerId: String? = null,
    val stickerPack: String? = null,
    val stickerLabel: String? = null,
    val callType: String? = null,
    val callStatus: String? = null
) {
    val isCallEvent: Boolean
        get() = mimeType == ChatAttachmentMeta.CALL_EVENT_MIME
}

object ChatAttachmentMeta {
    const val CALL_EVENT_MIME = "application/x-loyalchat-call"

    fun encodeCallEvent(callType: CallType, status: String): String {
        val typeValue = if (callType == CallType.VIDEO) "video" else "voice"
        val cleanStatus = status.lowercase().trim().ifBlank { "missed" }
        return "$CALL_EVENT_MIME;call_type=$typeValue;call_status=$cleanStatus"
    }

    fun encode(
        mimeType: String,
        fileName: String? = null,
        sizeBytes: Long? = null,
        durationLabel: String? = null,
        stickerId: String? = null,
        stickerPack: String? = null,
        stickerLabel: String? = null
    ): String {
        val parts = mutableListOf(mimeType.substringBefore(';').trim().ifBlank { "application/octet-stream" })
        fileName?.replace(";", "_")?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += "name=$it" }
        if (sizeBytes != null && sizeBytes > 0L) parts += "size=$sizeBytes"
        durationLabel?.replace(";", "")?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += "dur=$it" }
        stickerId?.replace(";", "")?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += "id=$it" }
        stickerPack?.replace(";", "")?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += "pack=$it" }
        stickerLabel?.replace(";", "")?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += "label=$it" }
        return parts.joinToString(";")
    }

    fun parse(raw: String?): ParsedAttachmentMeta {
        if (raw.isNullOrBlank()) return ParsedAttachmentMeta(mimeType = "")
        val segments = raw.split(';').map { it.trim() }.filter { it.isNotEmpty() }
        val mime = segments.firstOrNull().orEmpty().lowercase()
        var fileName: String? = null
        var sizeBytes: Long? = null
        var durationLabel: String? = null
        var stickerId: String? = null
        var stickerPack: String? = null
        var stickerLabel: String? = null
        var callType: String? = null
        var callStatus: String? = null
        segments.drop(1).forEach { seg ->
            val eq = seg.indexOf('=')
            if (eq > 0) {
                val key = seg.substring(0, eq).trim().lowercase()
                val value = seg.substring(eq + 1).trim()
                when (key) {
                    "name" -> fileName = value
                    "size" -> sizeBytes = value.toLongOrNull()
                    "dur" -> durationLabel = value
                    "id" -> stickerId = value
                    "pack" -> stickerPack = value
                    "label" -> stickerLabel = value
                    "call_type" -> callType = value.lowercase()
                    "call_status" -> callStatus = value.lowercase()
                }
            }
        }
        return ParsedAttachmentMeta(
            mimeType = mime,
            fileName = fileName,
            sizeBytes = sizeBytes,
            durationLabel = durationLabel,
            stickerId = stickerId,
            stickerPack = stickerPack,
            stickerLabel = stickerLabel,
            callType = callType,
            callStatus = callStatus
        )
    }

    fun formatFileSize(bytes: Long?): String {
        if (bytes == null || bytes <= 0L) return ""
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${(bytes / 1024.0).let { if (it < 10) String.format(java.util.Locale.US, "%.1f", it) else it.toInt().toString() }} KB"
            else -> "${String.format(java.util.Locale.US, "%.1f", bytes / (1024.0 * 1024.0))} MB"
        }
    }
}

data class ChatConversation(
    val id: String,
    val title: String,
    val subtitle: String,
    val lastMessage: String,
    val timestamp: String,
    val unreadCount: Int = 0,
    val isGroup: Boolean = false,
    val isFavorite: Boolean = false,
    val isOnline: Boolean = false,
    val isMuted: Boolean = false,
    val participantIds: List<String> = emptyList(),
    val groupDescription: String = "",
    val avatarColorStart: Color = Color(0xFF087BF0),
    val avatarColorEnd: Color = Color(0xFF38BDF8),
    val primaryUserId: String? = null,
    val avatarUrl: String? = null,
    val groupId: String? = null,
    val createdById: String? = null
)

data class GroupMemberItem(
    val user: UserProfile,
    val role: String,
    val status: String = "active"
)

enum class CallType {
    VOICE,
    VIDEO
}

enum class CallDirection {
    INCOMING,
    OUTGOING,
    MISSED
}

enum class CallFilter(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing")
}

data class CallRecord(
    val id: String,
    val contactId: String,
    val contactName: String,
    val callType: CallType,
    val direction: CallDirection,
    val timestamp: String,
    val duration: String? = null
)

enum class NewsCategoryTab(val label: String) {
    FOR_YOU("For You"),
    FOLLOWING("Following"),
    TRENDING("Trending"),
    LATEST("Latest")
}

enum class PostVisualType {
    NONE,
    DRAWABLE_IMAGE,
    LOYALCHAT_PROMO,
    INSPIRATIONAL_CARD,
    VIDEO_PREVIEW,
    POLL
}

data class PollOption(
    val id: String,
    val text: String,
    val votes: Int
)

data class NewsPost(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorUsername: String,
    val isVerified: Boolean = false,
    val isFollowingAuthor: Boolean = true,
    val postedAt: String,
    val content: String,
    val category: NewsCategoryTab = NewsCategoryTab.FOR_YOU,
    val visualType: PostVisualType = PostVisualType.NONE,
    @DrawableRes val imageRes: Int? = null,
    val mediaUrl: String? = null,
    val mediaUrls: List<String> = emptyList(),
    val mediaType: String? = null,
    val audience: String = "public",
    val promoHeadline: String? = null,
    val videoDuration: String? = null,
    val pollOptions: List<PollOption> = emptyList(),
    val selectedPollOptionId: String? = null,
    val likesCount: Int,
    val commentsCount: Int,
    val sharesCount: Int,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val isTrending: Boolean = false,
    val locationTag: String? = null,
    val feelingTag: String? = null,
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val rawCreatedAt: String? = null
)

data class PostComment(
    val id: String,
    val postId: String,
    val authorId: String,
    val authorName: String,
    val text: String,
    val timestamp: String,
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
    val replyToName: String? = null,
    val parentCommentId: String? = null,
    val isEdited: Boolean = false,
    val rawCreatedAt: String? = null
)

enum class NotificationType {
    LIKE,
    COMMENT,
    FOLLOW,
    MENTION,
    MESSAGE,
    OFFICIAL
}

data class AppNotification(
    val id: String,
    val userId: String,
    val actorName: String,
    val message: String,
    val timestamp: String,
    val type: NotificationType,
    val isRead: Boolean = false,
    val targetPostId: String? = null,
    val targetConversationId: String? = null
)

data class TrendingTopic(
    val id: String,
    val tag: String,
    val category: String,
    val postsCountLabel: String,
    val summary: String
)

data class MediaItem(
    val id: String,
    val title: String,
    val senderName: String,
    val dateLabel: String,
    val isVideo: Boolean = false,
    val duration: String? = null,
    @DrawableRes val imageRes: Int,
    val mediaUrl: String? = null
)

data class PrivacyPreferences(
    val lastSeenVisibility: String = "Everyone",
    val profilePhotoVisibility: String = "Contacts",
    val readReceiptsEnabled: Boolean = true,
    val allowGroupInvites: String = "Everyone"
)

data class NotificationPreferences(
    val messageNotifications: Boolean = true,
    val callNotifications: Boolean = true,
    val newsNotifications: Boolean = true,
    val inAppSounds: Boolean = true
)

data class AppearancePreferences(
    val darkMode: Boolean = false,
    val compactDensity: Boolean = false,
    val appLanguage: String = "English"
)
