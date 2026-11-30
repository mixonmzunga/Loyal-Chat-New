-- ============================================================================
-- LoyalChat Row Level Security (RLS) Policies
-- Migration 002: Zero-Trust RLS for All 21 Exposed Tables
-- Identity anchored strictly to Firebase JWT sub claim (`auth.jwt()->>'sub'`)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- SECURITY DEFINER RLS Helpers (prevent policy infinite recursion)
-- ----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.is_conversation_member(p_conversation_id UUID)
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.conversation_members cm
        WHERE cm.conversation_id = p_conversation_id
          AND cm.user_id = public.current_profile_id()
    );
$$;

CREATE OR REPLACE FUNCTION public.is_conversation_admin(p_conversation_id UUID)
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.conversation_members cm
        WHERE cm.conversation_id = p_conversation_id
          AND cm.user_id = public.current_profile_id()
          AND cm.role IN ('owner', 'admin')
    );
$$;

CREATE OR REPLACE FUNCTION public.is_group_member(p_group_id UUID)
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.group_members gm
        WHERE gm.group_id = p_group_id
          AND gm.user_id = public.current_profile_id()
          AND gm.status = 'active'
    );
$$;

CREATE OR REPLACE FUNCTION public.is_group_admin_or_mod(p_group_id UUID)
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.group_members gm
        WHERE gm.group_id = p_group_id
          AND gm.user_id = public.current_profile_id()
          AND gm.status = 'active'
          AND gm.role IN ('owner', 'admin', 'moderator')
    );
$$;

CREATE OR REPLACE FUNCTION public.can_view_post(p_post_id UUID)
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.posts p
        WHERE p.id = p_post_id
          AND p.deleted_at IS NULL
          AND (
              p.user_id = public.current_profile_id()
              OR (
                  NOT public.is_blocked_between(public.current_profile_id(), p.user_id)
                  AND (
                      p.audience = 'public'
                      OR (
                          p.audience = 'followers'
                          AND EXISTS (
                              SELECT 1 FROM public.follows f
                              WHERE f.follower_id = public.current_profile_id()
                                AND f.following_id = p.user_id
                          )
                      )
                  )
              )
          )
    );
$$;

-- ----------------------------------------------------------------------------
-- Enable RLS on ALL 21 Tables
-- ----------------------------------------------------------------------------
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.conversation_members ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.message_receipts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.message_reactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.posts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_media ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_likes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.comment_likes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.follows ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.groups ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.group_members ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.saved_posts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.blocked_users ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.calls ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_devices ENABLE ROW LEVEL SECURITY;

-- Restrict direct SELECT of phone_number column on profiles to owner-only RPC/row checks:
-- Authenticated users only read their own full row directly from public.profiles;
-- other users' public fields are queried strictly through public.public_profiles view.
-- ============================================================================
-- A. profiles
-- ============================================================================
CREATE POLICY "profiles_select_own_full_row" ON public.profiles
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND firebase_uid = public.current_firebase_uid()
    );

CREATE POLICY "profiles_insert_own" ON public.profiles
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND firebase_uid = public.current_firebase_uid()
        AND is_verified = FALSE
    );

CREATE POLICY "profiles_update_own" ON public.profiles
    FOR UPDATE USING (
        public.is_trusted_firebase_user()
        AND firebase_uid = public.current_firebase_uid()
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND firebase_uid = public.current_firebase_uid()
    );

-- ============================================================================
-- B. user_settings
-- ============================================================================
CREATE POLICY "user_settings_owner_all" ON public.user_settings
    FOR ALL USING (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    );

-- ============================================================================
-- C. conversations
-- ============================================================================
CREATE POLICY "conversations_select_members" ON public.conversations
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND public.is_conversation_member(id)
    );

CREATE POLICY "conversations_insert_creator" ON public.conversations
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND created_by = public.current_profile_id()
    );

CREATE POLICY "conversations_update_admins" ON public.conversations
    FOR UPDATE USING (
        public.is_trusted_firebase_user()
        AND public.is_conversation_admin(id)
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND public.is_conversation_admin(id)
    );

-- ============================================================================
-- D. conversation_members
-- ============================================================================
CREATE POLICY "conversation_members_select_members" ON public.conversation_members
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND public.is_conversation_member(conversation_id)
    );

CREATE POLICY "conversation_members_insert_authorized" ON public.conversation_members
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND (
            user_id = public.current_profile_id()
            OR public.is_conversation_admin(conversation_id)
        )
    );

CREATE POLICY "conversation_members_update_own_prefs" ON public.conversation_members
    FOR UPDATE USING (
        public.is_trusted_firebase_user()
        AND (
            user_id = public.current_profile_id()
            OR public.is_conversation_admin(conversation_id)
        )
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND (
            user_id = public.current_profile_id()
            OR public.is_conversation_admin(conversation_id)
        )
    );

CREATE POLICY "conversation_members_delete_self_or_admin" ON public.conversation_members
    FOR DELETE USING (
        public.is_trusted_firebase_user()
        AND (
            user_id = public.current_profile_id()
            OR public.is_conversation_admin(conversation_id)
        )
    );

-- ============================================================================
-- E. messages
-- ============================================================================
CREATE POLICY "messages_select_members" ON public.messages
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND public.is_conversation_member(conversation_id)
        AND NOT public.is_blocked_between(public.current_profile_id(), sender_id)
    );

CREATE POLICY "messages_insert_sender_member" ON public.messages
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND sender_id = public.current_profile_id()
        AND public.is_conversation_member(conversation_id)
    );

CREATE POLICY "messages_update_own_only" ON public.messages
    FOR UPDATE USING (
        public.is_trusted_firebase_user()
        AND sender_id = public.current_profile_id()
        AND public.is_conversation_member(conversation_id)
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND sender_id = public.current_profile_id()
    );

CREATE POLICY "messages_delete_own_only" ON public.messages
    FOR DELETE USING (
        public.is_trusted_firebase_user()
        AND sender_id = public.current_profile_id()
    );

-- ============================================================================
-- F. message_receipts
-- ============================================================================
CREATE POLICY "message_receipts_select_participants" ON public.message_receipts
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND EXISTS (
            SELECT 1 FROM public.messages m
            WHERE m.id = message_id AND public.is_conversation_member(m.conversation_id)
        )
    );

CREATE POLICY "message_receipts_upsert_own" ON public.message_receipts
    FOR ALL USING (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
        AND EXISTS (
            SELECT 1 FROM public.messages m
            WHERE m.id = message_id AND public.is_conversation_member(m.conversation_id)
        )
    );

-- ============================================================================
-- G. message_reactions
-- ============================================================================
CREATE POLICY "message_reactions_select_participants" ON public.message_reactions
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND EXISTS (
            SELECT 1 FROM public.messages m
            WHERE m.id = message_id AND public.is_conversation_member(m.conversation_id)
        )
    );

CREATE POLICY "message_reactions_insert_own" ON public.message_reactions
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
        AND EXISTS (
            SELECT 1 FROM public.messages m
            WHERE m.id = message_id AND public.is_conversation_member(m.conversation_id)
        )
    );

CREATE POLICY "message_reactions_delete_own" ON public.message_reactions
    FOR DELETE USING (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    );

-- ============================================================================
-- H. posts
-- ============================================================================
CREATE POLICY "posts_select_visible" ON public.posts
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND public.can_view_post(id)
    );

CREATE POLICY "posts_insert_own" ON public.posts
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    );

CREATE POLICY "posts_update_own" ON public.posts
    FOR UPDATE USING (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    );

CREATE POLICY "posts_delete_own" ON public.posts
    FOR DELETE USING (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    );

-- ============================================================================
-- I. post_media
-- ============================================================================
CREATE POLICY "post_media_select_visible" ON public.post_media
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND public.can_view_post(post_id)
    );

CREATE POLICY "post_media_manage_own" ON public.post_media
    FOR ALL USING (
        public.is_trusted_firebase_user()
        AND EXISTS (
            SELECT 1 FROM public.posts p
            WHERE p.id = post_id AND p.user_id = public.current_profile_id()
        )
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND EXISTS (
            SELECT 1 FROM public.posts p
            WHERE p.id = post_id AND p.user_id = public.current_profile_id()
        )
    );

-- ============================================================================
-- J. post_likes
-- ============================================================================
CREATE POLICY "post_likes_select_visible" ON public.post_likes
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND public.can_view_post(post_id)
    );

CREATE POLICY "post_likes_insert_own" ON public.post_likes
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
        AND public.can_view_post(post_id)
    );

CREATE POLICY "post_likes_delete_own" ON public.post_likes
    FOR DELETE USING (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    );

-- ============================================================================
-- K. comments
-- ============================================================================
CREATE POLICY "comments_select_visible" ON public.comments
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND deleted_at IS NULL
        AND public.can_view_post(post_id)
        AND NOT public.is_blocked_between(public.current_profile_id(), user_id)
    );

CREATE POLICY "comments_insert_own" ON public.comments
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
        AND public.can_view_post(post_id)
    );

CREATE POLICY "comments_update_own" ON public.comments
    FOR UPDATE USING (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    );

CREATE POLICY "comments_delete_own" ON public.comments
    FOR DELETE USING (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    );

-- ============================================================================
-- L. comment_likes
-- ============================================================================
CREATE POLICY "comment_likes_select_visible" ON public.comment_likes
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND EXISTS (
            SELECT 1 FROM public.comments c
            WHERE c.id = comment_id AND public.can_view_post(c.post_id)
        )
    );

CREATE POLICY "comment_likes_insert_own" ON public.comment_likes
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
        AND EXISTS (
            SELECT 1 FROM public.comments c
            WHERE c.id = comment_id AND public.can_view_post(c.post_id)
        )
    );

CREATE POLICY "comment_likes_delete_own" ON public.comment_likes
    FOR DELETE USING (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    );

-- ============================================================================
-- M. follows
-- ============================================================================
CREATE POLICY "follows_select_authenticated" ON public.follows
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND NOT public.is_blocked_between(public.current_profile_id(), follower_id)
        AND NOT public.is_blocked_between(public.current_profile_id(), following_id)
    );

CREATE POLICY "follows_insert_own" ON public.follows
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND follower_id = public.current_profile_id()
        AND follower_id <> following_id
        AND NOT public.is_blocked_between(follower_id, following_id)
    );

CREATE POLICY "follows_delete_own" ON public.follows
    FOR DELETE USING (
        public.is_trusted_firebase_user()
        AND follower_id = public.current_profile_id()
    );

-- ============================================================================
-- N. groups
-- ============================================================================
CREATE POLICY "groups_select_public_or_member" ON public.groups
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND (
            privacy = 'public'
            OR created_by = public.current_profile_id()
            OR public.is_group_member(id)
        )
    );

CREATE POLICY "groups_insert_creator" ON public.groups
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND created_by = public.current_profile_id()
    );

CREATE POLICY "groups_update_admin" ON public.groups
    FOR UPDATE USING (
        public.is_trusted_firebase_user()
        AND public.is_group_admin_or_mod(id)
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND public.is_group_admin_or_mod(id)
    );

-- ============================================================================
-- O. group_members
-- ============================================================================
CREATE POLICY "group_members_select_members" ON public.group_members
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND (
            user_id = public.current_profile_id()
            OR public.is_group_member(group_id)
        )
    );

CREATE POLICY "group_members_insert_authorized" ON public.group_members
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND (
            public.is_group_admin_or_mod(group_id)
            OR (
                user_id = public.current_profile_id()
                AND role = 'member'
                AND EXISTS (
                    SELECT 1 FROM public.groups g
                    WHERE g.id = group_id AND g.privacy = 'public'
                )
            )
        )
    );

CREATE POLICY "group_members_update_admin" ON public.group_members
    FOR UPDATE USING (
        public.is_trusted_firebase_user()
        AND public.is_group_admin_or_mod(group_id)
    );

CREATE POLICY "group_members_delete_self_or_admin" ON public.group_members
    FOR DELETE USING (
        public.is_trusted_firebase_user()
        AND (
            (user_id = public.current_profile_id() AND role <> 'owner')
            OR public.is_group_admin_or_mod(group_id)
        )
    );

-- ============================================================================
-- P. notifications (no client-side INSERT allowed; created by server triggers/Edge Functions)
-- ============================================================================
CREATE POLICY "notifications_select_own" ON public.notifications
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND recipient_id = public.current_profile_id()
    );

CREATE POLICY "notifications_update_read_own" ON public.notifications
    FOR UPDATE USING (
        public.is_trusted_firebase_user()
        AND recipient_id = public.current_profile_id()
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND recipient_id = public.current_profile_id()
    );

-- ============================================================================
-- Q. saved_posts
-- ============================================================================
CREATE POLICY "saved_posts_owner_all" ON public.saved_posts
    FOR ALL USING (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
        AND public.can_view_post(post_id)
    );

-- ============================================================================
-- R. blocked_users
-- ============================================================================
CREATE POLICY "blocked_users_owner_all" ON public.blocked_users
    FOR ALL USING (
        public.is_trusted_firebase_user()
        AND blocker_id = public.current_profile_id()
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND blocker_id = public.current_profile_id()
        AND blocker_id <> blocked_id
    );

-- ============================================================================
-- S. calls
-- ============================================================================
CREATE POLICY "calls_select_participants" ON public.calls
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND (caller_id = public.current_profile_id() OR receiver_id = public.current_profile_id())
    );

CREATE POLICY "calls_insert_caller" ON public.calls
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND caller_id = public.current_profile_id()
        AND NOT public.is_blocked_between(caller_id, receiver_id)
    );

-- ============================================================================
-- T. reports
-- ============================================================================
CREATE POLICY "reports_select_own" ON public.reports
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND reporter_id = public.current_profile_id()
    );

CREATE POLICY "reports_insert_own" ON public.reports
    FOR INSERT WITH CHECK (
        public.is_trusted_firebase_user()
        AND reporter_id = public.current_profile_id()
    );

-- ============================================================================
-- U. user_devices
-- ============================================================================
CREATE POLICY "user_devices_owner_all" ON public.user_devices
    FOR ALL USING (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    )
    WITH CHECK (
        public.is_trusted_firebase_user()
        AND user_id = public.current_profile_id()
    );

-- View permissions
GRANT SELECT ON public.public_profiles TO authenticated;
