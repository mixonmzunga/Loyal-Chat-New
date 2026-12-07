package com.example.backend.services

import com.example.backend.BackendException
import com.example.backend.supabase.PostgresChangeFilter
import com.example.backend.supabase.RealtimeDbEvent
import com.example.backend.supabase.SupabaseClient
import com.example.backend.supabase.SupabaseRealtimeClient
import com.example.backend.validation.StorageBucket
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.ConcurrentHashMap

class ChatAndMessagingService(
    private val supabase: SupabaseClient,
    private val realtime: SupabaseRealtimeClient,
    private val profileService: ProfileAndFollowService
) {
    private val signedUrlCache = ConcurrentHashMap<String, String>()

    suspend fun fetchMyConversations(currentProfileId: String): List<ChatConversation> {
        val myMemberships = supabase.select(
            table = "conversation_members",
            queryParams = mapOf(
                "select" to "conversation_id,role,last_read_at,is_muted,is_archived,is_favorite",
                "user_id" to "eq.$currentProfileId"
            )
        )
        if (myMemberships.isEmpty()) return emptyList()

        val myMemByConv = myMemberships.associateBy {
            SupabaseRowMapper.asStr(it, "conversation_id").orEmpty()
        }
        val convIds = myMemByConv.keys.filter { it.isNotBlank() }
        if (convIds.isEmpty()) return emptyList()
        val idFilter = "in.(${convIds.joinToString(",")})"

        val convRows = supabase.select(
            table = "conversations",
            queryParams = mapOf(
                "id" to idFilter,
                "order" to "last_message_at.desc"
            )
        )

        val allMemberRows = supabase.select(
            table = "conversation_members",
            queryParams = mapOf(
                "select" to "conversation_id,user_id",
                "conversation_id" to idFilter
            )
        )
        val groupRows = supabase.select(
            table = "groups",
            queryParams = mapOf(
                "select" to "id,conversation_id",
                "conversation_id" to idFilter
            )
        )
        val groupIdByConv = groupRows.associate {
            SupabaseRowMapper.asStr(it, "conversation_id").orEmpty() to SupabaseRowMapper.asStr(it, "id")
        }

        // Latest message preview per conversation
        val latestMsgRows = supabase.select(
            table = "messages",
            queryParams = mapOf(
                "select" to "id,conversation_id,sender_id,content,message_type,attachment_type,attachment_url,created_at,deleted_at",
                "conversation_id" to idFilter,
                "order" to "created_at.desc",
                "limit" to (convIds.size * 6).coerceAtLeast(30).toString()
            )
        )

        val allParticipantIds = allMemberRows
            .mapNotNull { SupabaseRowMapper.asStr(it, "user_id") }
            .filter { it != currentProfileId }
            .distinct()
        val profilesById = profileService.fetchProfilesByIds(allParticipantIds, currentProfileId)

        val membersByConv = allMemberRows.groupBy { SupabaseRowMapper.asStr(it, "conversation_id").orEmpty() }
        val msgsByConv = latestMsgRows.groupBy { SupabaseRowMapper.asStr(it, "conversation_id").orEmpty() }

        return convRows.map { row ->
            val convId = SupabaseRowMapper.asStr(row, "id").orEmpty()
            val type = SupabaseRowMapper.asStr(row, "type") ?: "direct"
            val isGroup = type == "group"
            val myMem = myMemByConv[convId].orEmpty()
            val convMembers = membersByConv[convId].orEmpty()
                .mapNotNull { SupabaseRowMapper.asStr(it, "user_id") }
                .distinct()

            val primaryOtherId = if (!isGroup) {
                convMembers.firstOrNull { it != currentProfileId }
            } else null
            val otherProfile = primaryOtherId?.let { profilesById[it] }

            val lastReadMillis = SupabaseRowMapper.parseIsoTimestampMillis(
                SupabaseRowMapper.asStr(myMem, "last_read_at")
            )
            val convMsgs = msgsByConv[convId].orEmpty()
            val latestMsg = convMsgs.firstOrNull()
            val unreadCount = convMsgs.count { m ->
                val sender = SupabaseRowMapper.asStr(m, "sender_id")
                val created = SupabaseRowMapper.parseIsoTimestampMillis(SupabaseRowMapper.asStr(m, "created_at"))
                val deleted = SupabaseRowMapper.asStr(m, "deleted_at") != null
                sender != currentProfileId && !deleted && created > lastReadMillis
            }

            val msgType = latestMsg?.let { SupabaseRowMapper.asStr(it, "message_type") }
            val attachType = latestMsg?.let { SupabaseRowMapper.asStr(it, "attachment_type") }.orEmpty()
            val attachMeta = com.example.model.ChatAttachmentMeta.parse(attachType)
            val lastPreview = when {
                latestMsg == null -> if (isGroup) "Group conversation ready" else "Start a conversation"
                SupabaseRowMapper.asStr(latestMsg, "deleted_at") != null -> "Message deleted"
                msgType == "voice_note" -> "Voice message" + (attachMeta.durationLabel?.let { " ($it)" } ?: "")
                attachMeta.isCallEvent -> {
                    val labelType = if (attachMeta.callType == "video") "video call" else "voice call"
                    if (attachMeta.callStatus == "declined") "Declined $labelType" else "Missed $labelType"
                }
                attachMeta.stickerId != null -> "Sticker" + (attachMeta.stickerLabel?.let { " • $it" } ?: "")
                msgType == "file" -> attachMeta.fileName?.let { "Document • $it" } ?: "Document"
                !SupabaseRowMapper.asStr(latestMsg, "content").isNullOrBlank() ->
                    SupabaseRowMapper.asStr(latestMsg, "content").orEmpty()
                msgType == "video" -> "Video"
                msgType == "image" -> "Photo"
                else -> "Shared an attachment"
            }

            val title = if (isGroup) {
                SupabaseRowMapper.asStr(row, "title").orEmpty().ifBlank { "Group Chat" }
            } else {
                otherProfile?.fullName ?: "LoyalChat Member"
            }

            val subtitle = if (isGroup) {
                val onlineCount = convMembers.count { uid -> profilesById[uid]?.isOnline == true }
                "${convMembers.size} members" + if (onlineCount > 0) " • $onlineCount online" else ""
            } else {
                otherProfile?.lastSeen ?: "Recently"
            }

            val (cStart, cEnd) = SupabaseRowMapper.gradientForId(primaryOtherId ?: convId)

            ChatConversation(
                id = convId,
                title = title,
                subtitle = subtitle,
                lastMessage = lastPreview,
                timestamp = SupabaseRowMapper.formatRelativeTime(
                    SupabaseRowMapper.asStr(latestMsg ?: row, "created_at")
                        ?: SupabaseRowMapper.asStr(row, "last_message_at")
                ),
                unreadCount = unreadCount,
                isGroup = isGroup,
                isFavorite = SupabaseRowMapper.asBool(myMem, "is_favorite", false),
                isOnline = if (isGroup) true else (otherProfile?.isOnline ?: false),
                isMuted = SupabaseRowMapper.asBool(myMem, "is_muted", false),
                participantIds = convMembers,
                groupDescription = SupabaseRowMapper.asStr(row, "description").orEmpty(),
                avatarColorStart = cStart,
                avatarColorEnd = cEnd,
                primaryUserId = primaryOtherId,
                avatarUrl = if (isGroup) SupabaseRowMapper.asStr(row, "avatar_url") else otherProfile?.avatarUrl,
                groupId = groupIdByConv[convId],
                createdById = SupabaseRowMapper.asStr(row, "created_by")
            )
        }
    }

    suspend fun startOrOpenDirectChat(targetProfileId: String): String {
        val raw = supabase.rpc(
            "create_or_get_direct_conversation",
            mapOf("p_target_user_id" to targetProfileId)
        )
        return raw.trim().trim('"')
    }

    suspend fun updateConversationPreference(
        conversationId: String,
        profileId: String,
        isFavorite: Boolean? = null,
        isMuted: Boolean? = null
    ) {
        val payload = buildMap<String, Any?> {
            if (isFavorite != null) put("is_favorite", isFavorite)
            if (isMuted != null) put("is_muted", isMuted)
        }
        if (payload.isEmpty()) return
        supabase.patch(
            table = "conversation_members",
            filterParams = mapOf(
                "conversation_id" to "eq.$conversationId",
                "user_id" to "eq.$profileId"
            ),
            payload = payload
        )
    }

    suspend fun markConversationRead(
        conversationId: String,
        profileId: String,
        latestMessageIds: List<String> = emptyList()
    ) {
        val now = SupabaseRowMapper.nowIsoUtc()
        supabase.patch(
            table = "conversation_members",
            filterParams = mapOf(
                "conversation_id" to "eq.$conversationId",
                "user_id" to "eq.$profileId"
            ),
            payload = mapOf("last_read_at" to now)
        )

        // Update read_at receipts for incoming messages
        latestMessageIds.takeLast(30).forEach { msgId ->
            runCatching {
                supabase.insert(
                    table = "message_receipts",
                    payload = mapOf(
                        "message_id" to msgId,
                        "user_id" to profileId,
                        "delivered_at" to now,
                        "read_at" to now
                    ),
                    upsert = true,
                    onConflict = "message_id,user_id"
                )
            }
        }
    }

    suspend fun fetchMessages(
        conversationId: String,
        currentProfileId: String,
        knownUsers: Map<String, UserProfile>,
        limit: Int = 50,
        offset: Int = 0
    ): List<ChatMessage> {
        val rows = supabase.select(
            table = "messages",
            queryParams = mapOf(
                "conversation_id" to "eq.$conversationId",
                "order" to "created_at.desc",
                "limit" to limit.toString(),
                "offset" to offset.toString()
            )
        )
        if (rows.isEmpty()) return emptyList()

        val ascending = rows.reversed()
        val msgIds = ascending.mapNotNull { SupabaseRowMapper.asStr(it, "id") }
        val senderIds = ascending.mapNotNull { SupabaseRowMapper.asStr(it, "sender_id") }
            .filter { it !in knownUsers && it != currentProfileId }
            .distinct()
        val extraProfiles = if (senderIds.isNotEmpty()) {
            profileService.fetchProfilesByIds(senderIds, currentProfileId)
        } else emptyMap()
        val mergedUsers = knownUsers + extraProfiles

        val idListFilter = "in.(${msgIds.joinToString(",")})"
        val reactionRows = supabase.select(
            table = "message_reactions",
            queryParams = mapOf("message_id" to idListFilter)
        )
        val reactionsByMsg = reactionRows.groupBy { SupabaseRowMapper.asStr(it, "message_id").orEmpty() }

        val receiptRows = supabase.select(
            table = "message_receipts",
            queryParams = mapOf("message_id" to idListFilter)
        )
        val receiptsByMsg = receiptRows.groupBy { SupabaseRowMapper.asStr(it, "message_id").orEmpty() }

        val textById = ascending.associate {
            SupabaseRowMapper.asStr(it, "id").orEmpty() to SupabaseRowMapper.asStr(it, "content").orEmpty()
        }

        var prevDate: String? = null
        return ascending.map { row ->
            val msgId = SupabaseRowMapper.asStr(row, "id").orEmpty()
            val senderId = SupabaseRowMapper.asStr(row, "sender_id").orEmpty()
            val createdAt = SupabaseRowMapper.asStr(row, "created_at")
            val dateSep = SupabaseRowMapper.formatDateSeparator(createdAt)
            val reactions = reactionsByMsg[msgId].orEmpty()
            val activeEmoji = reactions.firstOrNull {
                SupabaseRowMapper.asStr(it, "user_id") == currentProfileId
            }?.let { SupabaseRowMapper.asStr(it, "emoji") }
                ?: reactions.firstOrNull()?.let { SupabaseRowMapper.asStr(it, "emoji") }

            val receipts = receiptsByMsg[msgId].orEmpty()
            val readByOther = receipts.any { r ->
                SupabaseRowMapper.asStr(r, "user_id") != currentProfileId &&
                    !SupabaseRowMapper.asStr(r, "read_at").isNullOrBlank()
            }

            val rawAttach = SupabaseRowMapper.asStr(row, "attachment_url")
            val resolvedAttach = if (rawAttach != null && rawAttach.startsWith("chat-attachments/")) {
                resolveAttachmentUrl(rawAttach)
            } else rawAttach

            val replyId = SupabaseRowMapper.asStr(row, "reply_to_message_id")
            val mapped = SupabaseRowMapper.toChatMessage(
                row = row,
                currentProfileId = currentProfileId,
                senderProfile = mergedUsers[senderId],
                reactionEmoji = activeEmoji,
                isReadByRecipient = readByOther || senderId == currentProfileId,
                replyToText = replyId?.let { textById[it] },
                previousDateLabel = prevDate,
                resolvedAttachmentUrl = resolvedAttach
            )
            prevDate = dateSep
            mapped
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        senderId: String,
        senderProfile: UserProfile,
        text: String,
        messageType: String = "text",
        attachmentPathOrUrl: String? = null,
        attachmentMimeType: String? = null,
        replyToMessageId: String? = null,
        replyToText: String? = null
    ): ChatMessage {
        val cleanText = text.trim()
        if (cleanText.isEmpty() && attachmentPathOrUrl.isNullOrBlank() && messageType == "text") {
            throw BackendException.ValidationException("Message cannot be empty.")
        }

        val payload = buildMap<String, Any?> {
            put("conversation_id", conversationId)
            put("sender_id", senderId)
            put("message_type", messageType)
            put("content", cleanText)
            if (!attachmentPathOrUrl.isNullOrBlank()) put("attachment_url", attachmentPathOrUrl)
            if (!attachmentMimeType.isNullOrBlank()) put("attachment_type", attachmentMimeType)
            if (!replyToMessageId.isNullOrBlank()) put("reply_to_message_id", replyToMessageId)
        }

        val row = supabase.insert("messages", payload).firstOrNull()
            ?: throw BackendException.ServerException("Message could not be saved.")

        val resolvedAttach = if (attachmentPathOrUrl != null && attachmentPathOrUrl.startsWith("chat-attachments/")) {
            resolveAttachmentUrl(attachmentPathOrUrl)
        } else attachmentPathOrUrl

        return SupabaseRowMapper.toChatMessage(
            row = row,
            currentProfileId = senderId,
            senderProfile = senderProfile,
            replyToText = replyToText,
            resolvedAttachmentUrl = resolvedAttach
        )
    }

    suspend fun editMessage(
        messageId: String,
        senderId: String,
        newText: String
    ) {
        val clean = newText.trim()
        if (clean.isEmpty()) throw BackendException.ValidationException("Message cannot be empty.")
        supabase.patch(
            table = "messages",
            filterParams = mapOf(
                "id" to "eq.$messageId",
                "sender_id" to "eq.$senderId"
            ),
            payload = mapOf("content" to clean)
        )
    }

    suspend fun softDeleteMessage(messageId: String, senderId: String) {
        supabase.patch(
            table = "messages",
            filterParams = mapOf(
                "id" to "eq.$messageId",
                "sender_id" to "eq.$senderId"
            ),
            payload = mapOf("deleted_at" to SupabaseRowMapper.nowIsoUtc())
        )
    }

    suspend fun toggleReaction(
        messageId: String,
        profileId: String,
        emoji: String
    ) {
        val existing = supabase.select(
            table = "message_reactions",
            queryParams = mapOf(
                "message_id" to "eq.$messageId",
                "user_id" to "eq.$profileId",
                "emoji" to "eq.$emoji"
            )
        )
        if (existing.isNotEmpty()) {
            supabase.delete(
                table = "message_reactions",
                filterParams = mapOf(
                    "message_id" to "eq.$messageId",
                    "user_id" to "eq.$profileId",
                    "emoji" to "eq.$emoji"
                )
            )
        } else {
            supabase.insert(
                table = "message_reactions",
                payload = mapOf(
                    "message_id" to messageId,
                    "user_id" to profileId,
                    "emoji" to emoji
                )
            )
        }
    }

    suspend fun resolveAttachmentUrl(storagePath: String): String? {
        if (storagePath.startsWith("http")) return storagePath
        signedUrlCache[storagePath]?.let { return it }
        return runCatching {
            val signed = supabase.createSignedUrl(
                bucket = StorageBucket.CHAT_ATTACHMENTS,
                objectPath = storagePath,
                expiresInSeconds = 3600
            )
            signedUrlCache[storagePath] = signed
            signed
        }.getOrNull()
    }

    fun subscribeConversationEvents(
        conversationId: String,
        onReconnected: suspend () -> Unit
    ): Flow<RealtimeDbEvent> = realtime.subscribePostgresChanges(
        channelTopic = "realtime:conv:$conversationId",
        changes = listOf(
            PostgresChangeFilter(table = "messages", filter = "conversation_id=eq.$conversationId"),
            PostgresChangeFilter(table = "message_reactions"),
            PostgresChangeFilter(table = "message_receipts")
        ),
        onReconnected = onReconnected
    )

    fun subscribeUserChats(
        currentProfileId: String,
        onReconnected: suspend () -> Unit
    ): Flow<RealtimeDbEvent> = realtime.subscribePostgresChanges(
        channelTopic = "realtime:user_chats:$currentProfileId",
        changes = listOf(
            PostgresChangeFilter(table = "messages"),
            PostgresChangeFilter(table = "conversations")
        ),
        onReconnected = onReconnected
    )
}
