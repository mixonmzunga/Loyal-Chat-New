package com.example.backend.services

import com.example.backend.BackendException
import com.example.backend.supabase.SupabaseClient
import com.example.model.ChatConversation
import com.example.model.GroupMemberItem

class GroupService(
    private val supabase: SupabaseClient,
    private val profileService: ProfileAndFollowService
) {
    suspend fun createGroup(
        name: String,
        description: String,
        memberIds: List<String>,
        privacy: String = "private",
        avatarUrl: String? = null
    ): String {
        val cleanName = name.trim()
        if (cleanName.length < 2) {
            throw BackendException.ValidationException("Group name must be at least 2 characters.")
        }
        val raw = supabase.rpc(
            "create_group_conversation",
            mapOf(
                "p_name" to cleanName,
                "p_description" to description.trim(),
                "p_privacy" to if (privacy == "public") "public" else "private",
                "p_member_ids" to memberIds.distinct(),
                "p_avatar_url" to avatarUrl
            )
        )
        return raw.trim().trim('"')
    }

    suspend fun fetchGroupMembers(
        groupId: String,
        currentProfileId: String
    ): List<GroupMemberItem> {
        val rows = supabase.select(
            table = "group_members",
            queryParams = mapOf(
                "group_id" to "eq.$groupId",
                "status" to "eq.active",
                "order" to "joined_at.asc"
            )
        )
        val userIds = rows.mapNotNull { SupabaseRowMapper.asStr(it, "user_id") }
        val profiles = profileService.fetchProfilesByIds(userIds, currentProfileId)
        val myProfile = profileService.fetchProfileById(currentProfileId, currentProfileId)

        return rows.mapNotNull { row ->
            val uid = SupabaseRowMapper.asStr(row, "user_id") ?: return@mapNotNull null
            val profile = profiles[uid] ?: if (uid == currentProfileId) myProfile else null
            profile ?: return@mapNotNull null
            GroupMemberItem(
                user = profile,
                role = SupabaseRowMapper.asStr(row, "role") ?: "member",
                status = SupabaseRowMapper.asStr(row, "status") ?: "active"
            )
        }
    }

    suspend fun updateGroupDetails(
        groupId: String,
        conversationId: String,
        name: String,
        description: String,
        avatarUrl: String? = null
    ) {
        val cleanName = name.trim()
        if (cleanName.length < 2) {
            throw BackendException.ValidationException("Group name must be at least 2 characters.")
        }
        val groupPayload = buildMap<String, Any?> {
            put("name", cleanName)
            put("description", description.trim())
            if (avatarUrl != null) put("avatar_url", avatarUrl)
        }
        supabase.patch(
            table = "groups",
            filterParams = mapOf("id" to "eq.$groupId"),
            payload = groupPayload
        )
        val convPayload = buildMap<String, Any?> {
            put("title", cleanName)
            put("description", description.trim())
            if (avatarUrl != null) put("avatar_url", avatarUrl)
        }
        supabase.patch(
            table = "conversations",
            filterParams = mapOf("id" to "eq.$conversationId"),
            payload = convPayload
        )
    }

    suspend fun addMember(groupId: String, targetUserId: String) {
        supabase.rpc(
            "manage_group_member",
            mapOf(
                "p_group_id" to groupId,
                "p_target_user_id" to targetUserId,
                "p_action" to "add"
            )
        )
    }

    suspend fun removeMember(groupId: String, targetUserId: String) {
        supabase.rpc(
            "manage_group_member",
            mapOf(
                "p_group_id" to groupId,
                "p_target_user_id" to targetUserId,
                "p_action" to "remove"
            )
        )
    }

    suspend fun updateMemberRole(groupId: String, targetUserId: String, newRole: String) {
        supabase.rpc(
            "manage_group_member",
            mapOf(
                "p_group_id" to groupId,
                "p_target_user_id" to targetUserId,
                "p_action" to "role",
                "p_new_role" to newRole
            )
        )
    }

    suspend fun leaveGroup(groupId: String, currentProfileId: String) {
        supabase.rpc(
            "manage_group_member",
            mapOf(
                "p_group_id" to groupId,
                "p_target_user_id" to currentProfileId,
                "p_action" to "leave"
            )
        )
    }

    suspend fun searchDiscoverableGroups(query: String): List<ChatConversation> {
        val params = buildMap {
            put("privacy", "eq.public")
            put("order", "created_at.desc")
            put("limit", "25")
            val q = query.trim()
            if (q.isNotEmpty()) {
                put("or", "(name.ilike.*$q*,description.ilike.*$q*)")
            }
        }
        val rows = supabase.select("groups", params)
        return rows.map { row ->
            val convId = SupabaseRowMapper.asStr(row, "conversation_id").orEmpty()
            val groupId = SupabaseRowMapper.asStr(row, "id").orEmpty()
            val (cStart, cEnd) = SupabaseRowMapper.gradientForId(groupId)
            ChatConversation(
                id = convId.ifBlank { groupId },
                groupId = groupId,
                title = SupabaseRowMapper.asStr(row, "name") ?: "Community Group",
                subtitle = "Public group",
                lastMessage = SupabaseRowMapper.asStr(row, "description").orEmpty().ifBlank { "Community group" },
                timestamp = SupabaseRowMapper.formatRelativeTime(SupabaseRowMapper.asStr(row, "created_at")),
                isGroup = true,
                isOnline = true,
                groupDescription = SupabaseRowMapper.asStr(row, "description").orEmpty(),
                avatarColorStart = cStart,
                avatarColorEnd = cEnd,
                avatarUrl = SupabaseRowMapper.asStr(row, "avatar_url"),
                createdById = SupabaseRowMapper.asStr(row, "created_by")
            )
        }
    }
}
