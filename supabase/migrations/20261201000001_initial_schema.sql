-- ============================================================================
-- LoyalChat Complete Database Schema
-- Migration 001: Tables, Relationships, Constraints, Indexes & Server Triggers
-- Target: Supabase PostgreSQL with Firebase Third-Party Auth
-- Trusted Firebase Project ID: gen-lang-client-0598048525
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ----------------------------------------------------------------------------
-- JWT / Identity Helper Functions
-- ----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.current_firebase_uid()
RETURNS TEXT
LANGUAGE SQL
STABLE
AS $$
    SELECT NULLIF(auth.jwt() ->> 'sub', '');
$$;

CREATE OR REPLACE FUNCTION public.is_trusted_firebase_user()
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
AS $$
    SELECT
        auth.role() = 'authenticated'
        AND NULLIF(auth.jwt() ->> 'sub', '') IS NOT NULL
        AND (
            NULLIF(auth.jwt() ->> 'aud', '') IS NULL
            OR auth.jwt() ->> 'aud' = 'gen-lang-client-0598048525'
        )
        AND (
            NULLIF(auth.jwt() ->> 'iss', '') IS NULL
            OR auth.jwt() ->> 'iss' = 'https://securetoken.google.com/gen-lang-client-0598048525'
        );
$$;

-- ----------------------------------------------------------------------------
-- Generic updated_at Trigger
-- ----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.set_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$;

-- ============================================================================
-- A. profiles
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    firebase_uid TEXT NOT NULL UNIQUE,
    phone_number TEXT NOT NULL UNIQUE,
    full_name TEXT NOT NULL DEFAULT '',
    username TEXT UNIQUE,
    bio TEXT NOT NULL DEFAULT '',
    avatar_url TEXT,
    cover_image_url TEXT,
    location TEXT NOT NULL DEFAULT 'Malawi',
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    is_online BOOLEAN NOT NULL DEFAULT FALSE,
    last_seen_at TIMESTAMPTZ DEFAULT NOW(),
    profile_visibility TEXT NOT NULL DEFAULT 'everyone'
        CHECK (profile_visibility IN ('everyone', 'contacts', 'nobody')),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT username_format_chk CHECK (
        username IS NULL OR username ~ '^[a-zA-Z0-9_.]{3,32}$'
    )
);

CREATE INDEX IF NOT EXISTS idx_profiles_firebase_uid ON public.profiles(firebase_uid);
CREATE INDEX IF NOT EXISTS idx_profiles_username ON public.profiles(LOWER(username));
CREATE INDEX IF NOT EXISTS idx_profiles_phone_number ON public.profiles(phone_number);
CREATE INDEX IF NOT EXISTS idx_profiles_is_online ON public.profiles(is_online) WHERE is_online = TRUE;
CREATE INDEX IF NOT EXISTS idx_profiles_created_at ON public.profiles(created_at DESC);

DROP TRIGGER IF EXISTS trg_profiles_updated_at ON public.profiles;
CREATE TRIGGER trg_profiles_updated_at
    BEFORE UPDATE ON public.profiles
    FOR EACH ROW
    EXECUTE FUNCTION public.set_updated_at();

-- Prevent client-side privilege escalation on firebase_uid, is_verified, phone_number ownership
CREATE OR REPLACE FUNCTION public.protect_profile_columns()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF current_setting('role', TRUE) <> 'service_role' THEN
        IF NEW.firebase_uid IS DISTINCT FROM OLD.firebase_uid THEN
            RAISE EXCEPTION 'Cannot modify firebase_uid';
        END IF;
        IF NEW.is_verified IS DISTINCT FROM OLD.is_verified THEN
            RAISE EXCEPTION 'Cannot modify verified status from client';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_protect_profile_columns ON public.profiles;
CREATE TRIGGER trg_protect_profile_columns
    BEFORE UPDATE ON public.profiles
    FOR EACH ROW
    EXECUTE FUNCTION public.protect_profile_columns();

CREATE OR REPLACE FUNCTION public.current_profile_id()
RETURNS UUID
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT id
    FROM public.profiles
    WHERE firebase_uid = public.current_firebase_uid()
      AND is_active = TRUE
    LIMIT 1;
$$;

-- ============================================================================
-- B. user_settings
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.user_settings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES public.profiles(id) ON DELETE CASCADE,
    last_seen_visibility TEXT NOT NULL DEFAULT 'Everyone'
        CHECK (last_seen_visibility IN ('Everyone', 'Contacts', 'Nobody')),
    profile_visibility TEXT NOT NULL DEFAULT 'Contacts'
        CHECK (profile_visibility IN ('Everyone', 'Contacts', 'Nobody')),
    read_receipts_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    allow_group_invites TEXT NOT NULL DEFAULT 'Everyone'
        CHECK (allow_group_invites IN ('Everyone', 'Contacts', 'Nobody')),
    message_notifications BOOLEAN NOT NULL DEFAULT TRUE,
    call_notifications BOOLEAN NOT NULL DEFAULT TRUE,
    news_notifications BOOLEAN NOT NULL DEFAULT TRUE,
    in_app_sounds BOOLEAN NOT NULL DEFAULT TRUE,
    language TEXT NOT NULL DEFAULT 'English',
    theme TEXT NOT NULL DEFAULT 'light' CHECK (theme IN ('light', 'dark', 'system')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_user_settings_user_id ON public.user_settings(user_id);

DROP TRIGGER IF EXISTS trg_user_settings_updated_at ON public.user_settings;
CREATE TRIGGER trg_user_settings_updated_at
    BEFORE UPDATE ON public.user_settings
    FOR EACH ROW
    EXECUTE FUNCTION public.set_updated_at();

CREATE OR REPLACE FUNCTION public.create_default_user_settings()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    INSERT INTO public.user_settings (user_id)
    VALUES (NEW.id)
    ON CONFLICT (user_id) DO NOTHING;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_profile_default_settings ON public.profiles;
CREATE TRIGGER trg_profile_default_settings
    AFTER INSERT ON public.profiles
    FOR EACH ROW
    EXECUTE FUNCTION public.create_default_user_settings();

-- ============================================================================
-- R. blocked_users (placed early so helper functions can reference it cleanly)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.blocked_users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    blocker_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    blocked_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT blocked_no_self CHECK (blocker_id <> blocked_id),
    CONSTRAINT blocked_unique_pair UNIQUE (blocker_id, blocked_id)
);

CREATE INDEX IF NOT EXISTS idx_blocked_users_blocker ON public.blocked_users(blocker_id);
CREATE INDEX IF NOT EXISTS idx_blocked_users_blocked ON public.blocked_users(blocked_id);

CREATE OR REPLACE FUNCTION public.is_blocked_between(user_a UUID, user_b UUID)
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.blocked_users b
        WHERE (b.blocker_id = user_a AND b.blocked_id = user_b)
           OR (b.blocker_id = user_b AND b.blocked_id = user_a)
    );
$$;

-- ============================================================================
-- M. follows
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.follows (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    follower_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    following_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT follows_no_self CHECK (follower_id <> following_id),
    CONSTRAINT follows_unique_pair UNIQUE (follower_id, following_id)
);

CREATE INDEX IF NOT EXISTS idx_follows_follower_id ON public.follows(follower_id);
CREATE INDEX IF NOT EXISTS idx_follows_following_id ON public.follows(following_id);
CREATE INDEX IF NOT EXISTS idx_follows_created_at ON public.follows(created_at DESC);

-- ============================================================================
-- Safe Public Profiles View (never exposes phone_number publicly)
-- ============================================================================
CREATE OR REPLACE VIEW public.public_profiles
WITH (security_barrier = true) AS
SELECT
    p.id,
    p.full_name,
    p.username,
    p.bio,
    p.avatar_url,
    p.cover_image_url,
    p.location,
    p.is_verified,
    CASE
        WHEN p.id = public.current_profile_id() THEN p.is_online
        WHEN COALESCE(s.last_seen_visibility, 'Everyone') = 'Nobody' THEN FALSE
        WHEN COALESCE(s.last_seen_visibility, 'Everyone') = 'Contacts'
            AND NOT EXISTS (
                SELECT 1 FROM public.follows f
                WHERE f.follower_id = p.id AND f.following_id = public.current_profile_id()
            ) THEN FALSE
        ELSE p.is_online
    END AS is_online,
    CASE
        WHEN p.id = public.current_profile_id() THEN p.last_seen_at
        WHEN COALESCE(s.last_seen_visibility, 'Everyone') = 'Nobody' THEN NULL
        ELSE p.last_seen_at
    END AS last_seen_at,
    p.profile_visibility,
    p.created_at
FROM public.profiles p
LEFT JOIN public.user_settings s ON s.user_id = p.id
WHERE p.is_active = TRUE
  AND (
      public.current_profile_id() IS NULL
      OR NOT public.is_blocked_between(public.current_profile_id(), p.id)
  )
  AND (
      p.id = public.current_profile_id()
      OR p.profile_visibility = 'everyone'
      OR (
          p.profile_visibility = 'contacts'
          AND EXISTS (
              SELECT 1 FROM public.follows f
              WHERE f.follower_id = p.id AND f.following_id = public.current_profile_id()
          )
      )
  );

-- ============================================================================
-- C. conversations
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.conversations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type TEXT NOT NULL CHECK (type IN ('direct', 'group')),
    title TEXT,
    description TEXT,
    avatar_url TEXT,
    direct_pair_key TEXT UNIQUE,
    created_by UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    last_message_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_conversations_last_message_at ON public.conversations(last_message_at DESC);
CREATE INDEX IF NOT EXISTS idx_conversations_created_by ON public.conversations(created_by);

DROP TRIGGER IF EXISTS trg_conversations_updated_at ON public.conversations;
CREATE TRIGGER trg_conversations_updated_at
    BEFORE UPDATE ON public.conversations
    FOR EACH ROW
    EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- D. conversation_members
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.conversation_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL REFERENCES public.conversations(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    role TEXT NOT NULL DEFAULT 'member'
        CHECK (role IN ('owner', 'admin', 'moderator', 'member')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_read_at TIMESTAMPTZ DEFAULT NOW(),
    is_muted BOOLEAN NOT NULL DEFAULT FALSE,
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    is_favorite BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT conv_member_unique UNIQUE (conversation_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_conv_members_conversation_id ON public.conversation_members(conversation_id);
CREATE INDEX IF NOT EXISTS idx_conv_members_user_id ON public.conversation_members(user_id);

-- ============================================================================
-- E. messages
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL REFERENCES public.conversations(id) ON DELETE CASCADE,
    sender_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    message_type TEXT NOT NULL DEFAULT 'text'
        CHECK (message_type IN ('text', 'image', 'video', 'file', 'voice_note', 'system')),
    content TEXT NOT NULL DEFAULT '',
    attachment_url TEXT,
    attachment_type TEXT,
    reply_to_message_id UUID REFERENCES public.messages(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_messages_conversation_created ON public.messages(conversation_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_messages_sender_id ON public.messages(sender_id);
CREATE INDEX IF NOT EXISTS idx_messages_created_at ON public.messages(created_at DESC);

DROP TRIGGER IF EXISTS trg_messages_updated_at ON public.messages;
CREATE TRIGGER trg_messages_updated_at
    BEFORE UPDATE ON public.messages
    FOR EACH ROW
    EXECUTE FUNCTION public.set_updated_at();

CREATE OR REPLACE FUNCTION public.touch_conversation_last_message()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    UPDATE public.conversations
    SET last_message_at = NEW.created_at, updated_at = NOW()
    WHERE id = NEW.conversation_id;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_touch_conversation_last_message ON public.messages;
CREATE TRIGGER trg_touch_conversation_last_message
    AFTER INSERT ON public.messages
    FOR EACH ROW
    EXECUTE FUNCTION public.touch_conversation_last_message();

-- ============================================================================
-- F. message_receipts
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.message_receipts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id UUID NOT NULL REFERENCES public.messages(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    delivered_at TIMESTAMPTZ DEFAULT NOW(),
    read_at TIMESTAMPTZ,
    CONSTRAINT message_receipt_unique UNIQUE (message_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_message_receipts_message_id ON public.message_receipts(message_id);
CREATE INDEX IF NOT EXISTS idx_message_receipts_user_id ON public.message_receipts(user_id);

-- ============================================================================
-- G. message_reactions
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.message_reactions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id UUID NOT NULL REFERENCES public.messages(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    emoji TEXT NOT NULL CHECK (char_length(emoji) BETWEEN 1 AND 16),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT message_reaction_unique UNIQUE (message_id, user_id, emoji)
);

CREATE INDEX IF NOT EXISTS idx_message_reactions_message_id ON public.message_reactions(message_id);
CREATE INDEX IF NOT EXISTS idx_message_reactions_user_id ON public.message_reactions(user_id);

-- ============================================================================
-- H. posts
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.posts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    content TEXT NOT NULL DEFAULT '',
    media_url TEXT,
    media_type TEXT CHECK (media_type IN ('none', 'image', 'video', 'poll', 'promo', 'quote') OR media_type IS NULL),
    audience TEXT NOT NULL DEFAULT 'public'
        CHECK (audience IN ('public', 'followers', 'private')),
    location TEXT,
    feeling_tag TEXT,
    poll_options JSONB,
    shares_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_posts_user_id ON public.posts(user_id);
CREATE INDEX IF NOT EXISTS idx_posts_created_at ON public.posts(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_posts_audience ON public.posts(audience) WHERE deleted_at IS NULL;

DROP TRIGGER IF EXISTS trg_posts_updated_at ON public.posts;
CREATE TRIGGER trg_posts_updated_at
    BEFORE UPDATE ON public.posts
    FOR EACH ROW
    EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- I. post_media
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.post_media (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    post_id UUID NOT NULL REFERENCES public.posts(id) ON DELETE CASCADE,
    media_url TEXT NOT NULL,
    media_type TEXT NOT NULL CHECK (media_type IN ('image', 'video', 'file')),
    display_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_post_media_post_id ON public.post_media(post_id, display_order);

-- ============================================================================
-- J. post_likes
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.post_likes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    post_id UUID NOT NULL REFERENCES public.posts(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT post_likes_unique UNIQUE (post_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_post_likes_post_id ON public.post_likes(post_id);
CREATE INDEX IF NOT EXISTS idx_post_likes_user_id ON public.post_likes(user_id);

-- ============================================================================
-- K. comments
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.comments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    post_id UUID NOT NULL REFERENCES public.posts(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    parent_comment_id UUID REFERENCES public.comments(id) ON DELETE CASCADE,
    content TEXT NOT NULL CHECK (char_length(trim(content)) > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_comments_post_id ON public.comments(post_id, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_comments_user_id ON public.comments(user_id);
CREATE INDEX IF NOT EXISTS idx_comments_parent_id ON public.comments(parent_comment_id);

DROP TRIGGER IF EXISTS trg_comments_updated_at ON public.comments;
CREATE TRIGGER trg_comments_updated_at
    BEFORE UPDATE ON public.comments
    FOR EACH ROW
    EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- L. comment_likes
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.comment_likes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    comment_id UUID NOT NULL REFERENCES public.comments(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT comment_likes_unique UNIQUE (comment_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_comment_likes_comment_id ON public.comment_likes(comment_id);
CREATE INDEX IF NOT EXISTS idx_comment_likes_user_id ON public.comment_likes(user_id);

-- ============================================================================
-- N. groups
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.groups (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID UNIQUE REFERENCES public.conversations(id) ON DELETE CASCADE,
    name TEXT NOT NULL CHECK (char_length(trim(name)) > 0),
    description TEXT NOT NULL DEFAULT '',
    avatar_url TEXT,
    cover_url TEXT,
    created_by UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    privacy TEXT NOT NULL DEFAULT 'private' CHECK (privacy IN ('public', 'private')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_groups_created_by ON public.groups(created_by);
CREATE INDEX IF NOT EXISTS idx_groups_privacy ON public.groups(privacy);
CREATE INDEX IF NOT EXISTS idx_groups_created_at ON public.groups(created_at DESC);

DROP TRIGGER IF EXISTS trg_groups_updated_at ON public.groups;
CREATE TRIGGER trg_groups_updated_at
    BEFORE UPDATE ON public.groups
    FOR EACH ROW
    EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- O. group_members
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.group_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL REFERENCES public.groups(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    role TEXT NOT NULL DEFAULT 'member'
        CHECK (role IN ('owner', 'admin', 'moderator', 'member')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    status TEXT NOT NULL DEFAULT 'active'
        CHECK (status IN ('active', 'invited', 'pending', 'removed')),
    CONSTRAINT group_member_unique UNIQUE (group_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_group_members_group_id ON public.group_members(group_id);
CREATE INDEX IF NOT EXISTS idx_group_members_user_id ON public.group_members(user_id);

-- ============================================================================
-- P. notifications
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    actor_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    type TEXT NOT NULL CHECK (type IN (
        'message', 'follow', 'like', 'comment', 'comment_reply',
        'group_invite', 'group_activity', 'account_update', 'mention'
    )),
    title TEXT NOT NULL,
    body TEXT NOT NULL,
    reference_type TEXT,
    reference_id UUID,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_notifications_recipient_created ON public.notifications(recipient_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_unread ON public.notifications(recipient_id, is_read) WHERE is_read = FALSE;

-- ============================================================================
-- Q. saved_posts
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.saved_posts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    post_id UUID NOT NULL REFERENCES public.posts(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT saved_posts_unique UNIQUE (user_id, post_id)
);

CREATE INDEX IF NOT EXISTS idx_saved_posts_user_id ON public.saved_posts(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_saved_posts_post_id ON public.saved_posts(post_id);

-- ============================================================================
-- S. calls (call-history records for existing Calls UI)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.calls (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    caller_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    receiver_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    call_type TEXT NOT NULL CHECK (call_type IN ('voice', 'video')),
    status TEXT NOT NULL DEFAULT 'missed'
        CHECK (status IN ('completed', 'missed', 'declined', 'initiated')),
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    ended_at TIMESTAMPTZ,
    duration_seconds INTEGER NOT NULL DEFAULT 0 CHECK (duration_seconds >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT calls_distinct_parties CHECK (caller_id <> receiver_id)
);

CREATE INDEX IF NOT EXISTS idx_calls_caller_id ON public.calls(caller_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_calls_receiver_id ON public.calls(receiver_id, created_at DESC);

-- ============================================================================
-- T. reports
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    target_type TEXT NOT NULL CHECK (target_type IN ('post', 'comment', 'message', 'group', 'profile')),
    target_id UUID NOT NULL,
    reason TEXT NOT NULL CHECK (char_length(trim(reason)) > 0),
    description TEXT,
    status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'reviewing', 'resolved', 'dismissed')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_reports_reporter_id ON public.reports(reporter_id);
CREATE INDEX IF NOT EXISTS idx_reports_created_at ON public.reports(created_at DESC);

-- ============================================================================
-- U. user_devices (prepared for future push notifications)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.user_devices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    device_token TEXT NOT NULL,
    platform TEXT NOT NULL CHECK (platform IN ('android', 'ios', 'web')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT user_devices_unique UNIQUE (user_id, device_token)
);

CREATE INDEX IF NOT EXISTS idx_user_devices_user_id ON public.user_devices(user_id);

DROP TRIGGER IF EXISTS trg_user_devices_updated_at ON public.user_devices;
CREATE TRIGGER trg_user_devices_updated_at
    BEFORE UPDATE ON public.user_devices
    FOR EACH ROW
    EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- Server-Side Notification Triggers (clients cannot forge notifications)
-- ============================================================================
CREATE OR REPLACE FUNCTION public.notify_on_follow()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    actor_name TEXT;
BEGIN
    SELECT COALESCE(NULLIF(full_name, ''), username, 'Someone') INTO actor_name
    FROM public.profiles WHERE id = NEW.follower_id;

    INSERT INTO public.notifications (recipient_id, actor_id, type, title, body, reference_type, reference_id)
    VALUES (
        NEW.following_id,
        NEW.follower_id,
        'follow',
        'New Follower',
        actor_name || ' started following you.',
        'profile',
        NEW.follower_id
    );
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_notify_on_follow ON public.follows;
CREATE TRIGGER trg_notify_on_follow
    AFTER INSERT ON public.follows
    FOR EACH ROW
    EXECUTE FUNCTION public.notify_on_follow();

CREATE OR REPLACE FUNCTION public.notify_on_post_like()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    post_owner UUID;
    actor_name TEXT;
BEGIN
    SELECT user_id INTO post_owner FROM public.posts WHERE id = NEW.post_id;
    IF post_owner IS NULL OR post_owner = NEW.user_id THEN
        RETURN NEW;
    END IF;
    SELECT COALESCE(NULLIF(full_name, ''), username, 'Someone') INTO actor_name
    FROM public.profiles WHERE id = NEW.user_id;

    INSERT INTO public.notifications (recipient_id, actor_id, type, title, body, reference_type, reference_id)
    VALUES (
        post_owner,
        NEW.user_id,
        'like',
        'New Like',
        actor_name || ' liked your post.',
        'post',
        NEW.post_id
    );
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_notify_on_post_like ON public.post_likes;
CREATE TRIGGER trg_notify_on_post_like
    AFTER INSERT ON public.post_likes
    FOR EACH ROW
    EXECUTE FUNCTION public.notify_on_post_like();

CREATE OR REPLACE FUNCTION public.notify_on_comment()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    post_owner UUID;
    parent_owner UUID;
    actor_name TEXT;
BEGIN
    SELECT COALESCE(NULLIF(full_name, ''), username, 'Someone') INTO actor_name
    FROM public.profiles WHERE id = NEW.user_id;

    IF NEW.parent_comment_id IS NOT NULL THEN
        SELECT user_id INTO parent_owner FROM public.comments WHERE id = NEW.parent_comment_id;
        IF parent_owner IS NOT NULL AND parent_owner <> NEW.user_id THEN
            INSERT INTO public.notifications (recipient_id, actor_id, type, title, body, reference_type, reference_id)
            VALUES (
                parent_owner,
                NEW.user_id,
                'comment_reply',
                'New Reply',
                actor_name || ' replied to your comment.',
                'post',
                NEW.post_id
            );
        END IF;
    END IF;

    SELECT user_id INTO post_owner FROM public.posts WHERE id = NEW.post_id;
    IF post_owner IS NOT NULL AND post_owner <> NEW.user_id AND post_owner IS DISTINCT FROM parent_owner THEN
        INSERT INTO public.notifications (recipient_id, actor_id, type, title, body, reference_type, reference_id)
        VALUES (
            post_owner,
            NEW.user_id,
            'comment',
            'New Comment',
            actor_name || ' commented on your post.',
            'post',
            NEW.post_id
        );
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_notify_on_comment ON public.comments;
CREATE TRIGGER trg_notify_on_comment
    AFTER INSERT ON public.comments
    FOR EACH ROW
    EXECUTE FUNCTION public.notify_on_comment();

CREATE OR REPLACE FUNCTION public.notify_on_message()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    actor_name TEXT;
BEGIN
    IF NEW.message_type = 'system' THEN
        RETURN NEW;
    END IF;

    SELECT COALESCE(NULLIF(full_name, ''), username, 'Someone') INTO actor_name
    FROM public.profiles WHERE id = NEW.sender_id;

    INSERT INTO public.notifications (recipient_id, actor_id, type, title, body, reference_type, reference_id)
    SELECT
        cm.user_id,
        NEW.sender_id,
        'message',
        'New Message',
        actor_name || ': ' || LEFT(COALESCE(NULLIF(NEW.content, ''), 'Sent an attachment'), 80),
        'conversation',
        NEW.conversation_id
    FROM public.conversation_members cm
    WHERE cm.conversation_id = NEW.conversation_id
      AND cm.user_id <> NEW.sender_id
      AND cm.is_muted = FALSE
      AND NOT public.is_blocked_between(cm.user_id, NEW.sender_id);

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_notify_on_message ON public.messages;
CREATE TRIGGER trg_notify_on_message
    AFTER INSERT ON public.messages
    FOR EACH ROW
    EXECUTE FUNCTION public.notify_on_message();

CREATE OR REPLACE FUNCTION public.notify_on_group_invite()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    grp_name TEXT;
    grp_creator UUID;
BEGIN
    SELECT name, created_by INTO grp_name, grp_creator FROM public.groups WHERE id = NEW.group_id;
    IF NEW.user_id <> grp_creator THEN
        INSERT INTO public.notifications (recipient_id, actor_id, type, title, body, reference_type, reference_id)
        VALUES (
            NEW.user_id,
            grp_creator,
            CASE WHEN NEW.status = 'invited' THEN 'group_invite' ELSE 'group_activity' END,
            COALESCE(grp_name, 'Group Update'),
            'You were added to ' || COALESCE(grp_name, 'a group') || '.',
            'group',
            NEW.group_id
        );
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_notify_on_group_invite ON public.group_members;
CREATE TRIGGER trg_notify_on_group_invite
    AFTER INSERT ON public.group_members
    FOR EACH ROW
    EXECUTE FUNCTION public.notify_on_group_invite();

-- ============================================================================
-- Trusted Atomic RPC Operations (Validate Auth via Trusted JWT Claims)
-- ============================================================================
CREATE OR REPLACE FUNCTION public.upsert_my_profile(
    p_phone_number TEXT,
    p_full_name TEXT DEFAULT NULL,
    p_username TEXT DEFAULT NULL,
    p_location TEXT DEFAULT NULL
)
RETURNS public.profiles
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid TEXT := public.current_firebase_uid();
    v_row public.profiles;
    v_clean_username TEXT;
BEGIN
    IF NOT public.is_trusted_firebase_user() OR v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;

    v_clean_username := NULLIF(regexp_replace(lower(COALESCE(p_username, '')), '^@', ''), '');

    INSERT INTO public.profiles (firebase_uid, phone_number, full_name, username, location, is_online, last_seen_at)
    VALUES (
        v_uid,
        trim(p_phone_number),
        COALESCE(NULLIF(trim(p_full_name), ''), ''),
        v_clean_username,
        COALESCE(NULLIF(trim(p_location), ''), 'Malawi'),
        TRUE,
        NOW()
    )
    ON CONFLICT (firebase_uid) DO UPDATE SET
        full_name = CASE
            WHEN NULLIF(trim(EXCLUDED.full_name), '') IS NOT NULL AND public.profiles.full_name = ''
            THEN EXCLUDED.full_name ELSE public.profiles.full_name END,
        location = CASE
            WHEN NULLIF(trim(EXCLUDED.location), '') IS NOT NULL AND public.profiles.location = ''
            THEN EXCLUDED.location ELSE public.profiles.location END,
        is_online = TRUE,
        last_seen_at = NOW(),
        updated_at = NOW()
    RETURNING * INTO v_row;

    RETURN v_row;
END;
$$;

CREATE OR REPLACE FUNCTION public.create_or_get_direct_conversation(p_target_user_id UUID)
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_me UUID := public.current_profile_id();
    v_pair_key TEXT;
    v_conv_id UUID;
BEGIN
    IF NOT public.is_trusted_firebase_user() OR v_me IS NULL THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;
    IF p_target_user_id IS NULL OR p_target_user_id = v_me THEN
        RAISE EXCEPTION 'Invalid target profile';
    END IF;
    IF public.is_blocked_between(v_me, p_target_user_id) THEN
        RAISE EXCEPTION 'Cannot message a blocked user';
    END IF;

    IF v_me::TEXT < p_target_user_id::TEXT THEN
        v_pair_key := v_me::TEXT || ':' || p_target_user_id::TEXT;
    ELSE
        v_pair_key := p_target_user_id::TEXT || ':' || v_me::TEXT;
    END IF;

    SELECT id INTO v_conv_id FROM public.conversations WHERE direct_pair_key = v_pair_key LIMIT 1;
    IF v_conv_id IS NOT NULL THEN
        RETURN v_conv_id;
    END IF;

    INSERT INTO public.conversations (type, direct_pair_key, created_by)
    VALUES ('direct', v_pair_key, v_me)
    RETURNING id INTO v_conv_id;

    INSERT INTO public.conversation_members (conversation_id, user_id, role)
    VALUES
        (v_conv_id, v_me, 'member'),
        (v_conv_id, p_target_user_id, 'member')
    ON CONFLICT (conversation_id, user_id) DO NOTHING;

    RETURN v_conv_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.create_group_conversation(
    p_name TEXT,
    p_description TEXT DEFAULT '',
    p_privacy TEXT DEFAULT 'private',
    p_member_ids UUID[] DEFAULT ARRAY[]::UUID[],
    p_avatar_url TEXT DEFAULT NULL
)
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_me UUID := public.current_profile_id();
    v_conv_id UUID;
    v_group_id UUID;
    v_member UUID;
BEGIN
    IF NOT public.is_trusted_firebase_user() OR v_me IS NULL THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;
    IF char_length(trim(COALESCE(p_name, ''))) = 0 THEN
        RAISE EXCEPTION 'Group name is required';
    END IF;

    INSERT INTO public.conversations (type, title, description, avatar_url, created_by)
    VALUES ('group', trim(p_name), COALESCE(trim(p_description), ''), p_avatar_url, v_me)
    RETURNING id INTO v_conv_id;

    INSERT INTO public.groups (conversation_id, name, description, avatar_url, created_by, privacy)
    VALUES (
        v_conv_id,
        trim(p_name),
        COALESCE(trim(p_description), ''),
        p_avatar_url,
        v_me,
        CASE WHEN p_privacy IN ('public', 'private') THEN p_privacy ELSE 'private' END
    )
    RETURNING id INTO v_group_id;

    INSERT INTO public.conversation_members (conversation_id, user_id, role)
    VALUES (v_conv_id, v_me, 'owner')
    ON CONFLICT DO NOTHING;

    INSERT INTO public.group_members (group_id, user_id, role, status)
    VALUES (v_group_id, v_me, 'owner', 'active')
    ON CONFLICT DO NOTHING;

    FOREACH v_member IN ARRAY COALESCE(p_member_ids, ARRAY[]::UUID[]) LOOP
        IF v_member IS NOT NULL AND v_member <> v_me AND NOT public.is_blocked_between(v_me, v_member) THEN
            INSERT INTO public.conversation_members (conversation_id, user_id, role)
            VALUES (v_conv_id, v_member, 'member')
            ON CONFLICT DO NOTHING;

            INSERT INTO public.group_members (group_id, user_id, role, status)
            VALUES (v_group_id, v_member, 'member', 'active')
            ON CONFLICT DO NOTHING;
        END IF;
    END LOOP;

    RETURN v_conv_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.manage_group_member(
    p_group_id UUID,
    p_target_user_id UUID,
    p_action TEXT,
    p_new_role TEXT DEFAULT 'member'
)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_me UUID := public.current_profile_id();
    v_my_role TEXT;
    v_target_role TEXT;
    v_conv_id UUID;
BEGIN
    IF NOT public.is_trusted_firebase_user() OR v_me IS NULL THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;

    SELECT conversation_id INTO v_conv_id FROM public.groups WHERE id = p_group_id;
    SELECT role INTO v_my_role FROM public.group_members
    WHERE group_id = p_group_id AND user_id = v_me AND status = 'active';

    IF v_my_role IS NULL THEN
        RAISE EXCEPTION 'Not a member of this group';
    END IF;

    IF p_action = 'leave' AND p_target_user_id = v_me THEN
        IF v_my_role = 'owner' THEN
            RAISE EXCEPTION 'Transfer group ownership before leaving';
        END IF;
        DELETE FROM public.group_members WHERE group_id = p_group_id AND user_id = v_me;
        IF v_conv_id IS NOT NULL THEN
            DELETE FROM public.conversation_members WHERE conversation_id = v_conv_id AND user_id = v_me;
        END IF;
        RETURN;
    END IF;

    IF v_my_role NOT IN ('owner', 'admin', 'moderator') THEN
        RAISE EXCEPTION 'Insufficient permissions';
    END IF;

    IF p_action = 'add' THEN
        IF public.is_blocked_between(v_me, p_target_user_id) THEN
            RAISE EXCEPTION 'Cannot add blocked user';
        END IF;
        INSERT INTO public.group_members (group_id, user_id, role, status)
        VALUES (p_group_id, p_target_user_id, 'member', 'active')
        ON CONFLICT (group_id, user_id) DO UPDATE SET status = 'active';

        IF v_conv_id IS NOT NULL THEN
            INSERT INTO public.conversation_members (conversation_id, user_id, role)
            VALUES (v_conv_id, p_target_user_id, 'member')
            ON CONFLICT DO NOTHING;
        END IF;
    ELSIF p_action = 'remove' THEN
        SELECT role INTO v_target_role FROM public.group_members WHERE group_id = p_group_id AND user_id = p_target_user_id;
        IF v_target_role = 'owner' THEN
            RAISE EXCEPTION 'Cannot remove group owner';
        END IF;
        IF v_my_role = 'moderator' AND v_target_role IN ('owner', 'admin', 'moderator') THEN
            RAISE EXCEPTION 'Moderators can only remove regular members';
        END IF;
        DELETE FROM public.group_members WHERE group_id = p_group_id AND user_id = p_target_user_id;
        IF v_conv_id IS NOT NULL THEN
            DELETE FROM public.conversation_members WHERE conversation_id = v_conv_id AND user_id = p_target_user_id;
        END IF;
    ELSIF p_action = 'role' THEN
        IF v_my_role NOT IN ('owner', 'admin') THEN
            RAISE EXCEPTION 'Only owner or admin can change roles';
        END IF;
        IF p_new_role NOT IN ('admin', 'moderator', 'member') THEN
            RAISE EXCEPTION 'Invalid role';
        END IF;
        UPDATE public.group_members
        SET role = p_new_role
        WHERE group_id = p_group_id AND user_id = p_target_user_id AND role <> 'owner';
        IF v_conv_id IS NOT NULL THEN
            UPDATE public.conversation_members
            SET role = p_new_role
            WHERE conversation_id = v_conv_id AND user_id = p_target_user_id AND role <> 'owner';
        END IF;
    ELSE
        RAISE EXCEPTION 'Unknown group action %', p_action;
    END IF;
END;
$$;
