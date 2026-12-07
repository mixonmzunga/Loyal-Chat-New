-- ============================================================================
-- LoyalChat Super Admin Schema, App Controls, Audit Logs & Trusted RPCs
-- Run in Supabase SQL Editor (Project: feplvsxgwhtmurvhlecu)
-- ============================================================================

-- 1. Add app_role column to profiles
ALTER TABLE public.profiles
    ADD COLUMN IF NOT EXISTS app_role TEXT NOT NULL DEFAULT 'user'
    CHECK (app_role IN ('user', 'moderator', 'super_admin'));

-- 2. Allow owner email (victoriamzunga@gmail.com) or promoted super_admin profile
CREATE OR REPLACE FUNCTION public.is_super_admin()
RETURNS BOOLEAN
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid TEXT := public.current_firebase_uid();
    v_email TEXT := lower(COALESCE(auth.jwt() ->> 'email', ''));
    v_role TEXT;
BEGIN
    IF NOT public.is_trusted_firebase_user() OR v_uid IS NULL THEN
        RETURN FALSE;
    END IF;

    IF v_email = 'victoriamzunga@gmail.com' THEN
        RETURN TRUE;
    END IF;

    SELECT p.app_role INTO v_role
    FROM public.profiles p
    WHERE p.firebase_uid = v_uid
      AND p.is_active = TRUE
    LIMIT 1;

    RETURN v_role = 'super_admin';
END;
$$;

-- 3. Update protect_profile_columns trigger so SECURITY DEFINER admin RPCs can set is_verified / app_role
CREATE OR REPLACE FUNCTION public.protect_profile_columns()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF current_setting('role', TRUE) <> 'service_role'
       AND COALESCE(current_setting('app.admin_override', TRUE), 'false') <> 'true' THEN
        IF NEW.firebase_uid IS DISTINCT FROM OLD.firebase_uid THEN
            RAISE EXCEPTION 'Cannot modify firebase_uid';
        END IF;
        IF NEW.is_verified IS DISTINCT FROM OLD.is_verified THEN
            RAISE EXCEPTION 'Cannot modify verified status from client';
        END IF;
        IF NEW.app_role IS DISTINCT FROM OLD.app_role THEN
            RAISE EXCEPTION 'Cannot modify app_role from client';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

-- 4. Singleton global app settings table
CREATE TABLE IF NOT EXISTS public.app_admin_settings (
    id BOOLEAN PRIMARY KEY DEFAULT TRUE CHECK (id = TRUE),
    maintenance_mode BOOLEAN NOT NULL DEFAULT FALSE,
    allow_registrations BOOLEAN NOT NULL DEFAULT TRUE,
    allow_media_uploads BOOLEAN NOT NULL DEFAULT TRUE,
    allow_calls BOOLEAN NOT NULL DEFAULT TRUE,
    announcement_banner TEXT NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_by UUID REFERENCES public.profiles(id) ON DELETE SET NULL
);

INSERT INTO public.app_admin_settings (id) VALUES (TRUE)
ON CONFLICT (id) DO NOTHING;

ALTER TABLE public.app_admin_settings ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "app_settings_read_authenticated" ON public.app_admin_settings;
CREATE POLICY "app_settings_read_authenticated" ON public.app_admin_settings
    FOR SELECT USING (public.is_trusted_firebase_user());

DROP POLICY IF EXISTS "app_settings_write_super_admin" ON public.app_admin_settings;
CREATE POLICY "app_settings_write_super_admin" ON public.app_admin_settings
    FOR ALL USING (public.is_super_admin()) WITH CHECK (public.is_super_admin());

-- 5. Admin audit logs table
CREATE TABLE IF NOT EXISTS public.admin_audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_profile_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    actor_label TEXT NOT NULL DEFAULT 'Super Admin',
    action TEXT NOT NULL,
    target_type TEXT NOT NULL DEFAULT 'system',
    target_id TEXT,
    details TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_admin_audit_logs_created_at
    ON public.admin_audit_logs (created_at DESC);

ALTER TABLE public.admin_audit_logs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "admin_audit_logs_select_super_admin" ON public.admin_audit_logs;
CREATE POLICY "admin_audit_logs_select_super_admin" ON public.admin_audit_logs
    FOR SELECT USING (public.is_super_admin());

-- Internal audit helper
CREATE OR REPLACE FUNCTION public.log_admin_action(
    p_action TEXT,
    p_target_type TEXT,
    p_target_id TEXT DEFAULT NULL,
    p_details TEXT DEFAULT ''
)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_me UUID := public.current_profile_id();
    v_label TEXT;
BEGIN
    SELECT COALESCE(NULLIF(full_name, ''), NULLIF(username, ''), 'Super Admin')
    INTO v_label
    FROM public.profiles
    WHERE id = v_me;

    INSERT INTO public.admin_audit_logs (actor_profile_id, actor_label, action, target_type, target_id, details)
    VALUES (v_me, COALESCE(v_label, 'Super Admin'), p_action, p_target_type, p_target_id, COALESCE(p_details, ''));
END;
$$;

-- 6. Overview metrics RPC
CREATE OR REPLACE FUNCTION public.admin_get_overview()
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    RETURN jsonb_build_object(
        'total_users', (SELECT COUNT(*) FROM public.profiles),
        'online_users', (SELECT COUNT(*) FROM public.profiles WHERE is_active = TRUE AND is_online = TRUE),
        'verified_users', (SELECT COUNT(*) FROM public.profiles WHERE is_verified = TRUE),
        'suspended_users', (SELECT COUNT(*) FROM public.profiles WHERE is_active = FALSE),
        'total_posts', (SELECT COUNT(*) FROM public.posts WHERE is_deleted = FALSE),
        'total_comments', (SELECT COUNT(*) FROM public.comments WHERE is_deleted = FALSE),
        'total_messages', (SELECT COUNT(*) FROM public.messages WHERE is_deleted = FALSE),
        'total_groups', (SELECT COUNT(*) FROM public.groups),
        'total_calls', (SELECT COUNT(*) FROM public.calls),
        'pending_reports', (SELECT COUNT(*) FROM public.reports WHERE status IN ('pending', 'reviewing')),
        'total_reports', (SELECT COUNT(*) FROM public.reports)
    );
END;
$$;

-- 7. List all users (including suspended)
CREATE OR REPLACE FUNCTION public.admin_list_users(
    p_search TEXT DEFAULT '',
    p_limit INT DEFAULT 100
)
RETURNS SETOF public.profiles
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_q TEXT := '%' || lower(trim(COALESCE(p_search, ''))) || '%';
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    RETURN QUERY
    SELECT *
    FROM public.profiles p
    WHERE v_q = '%%'
       OR lower(p.full_name) LIKE v_q
       OR lower(COALESCE(p.username, '')) LIKE v_q
       OR lower(p.phone_number) LIKE v_q
    ORDER BY p.created_at DESC
    LIMIT LEAST(GREATEST(p_limit, 1), 250);
END;
$$;

-- 8. Suspend / Reactivate user
CREATE OR REPLACE FUNCTION public.admin_set_user_status(
    p_user_id UUID,
    p_is_active BOOLEAN
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    PERFORM set_config('app.admin_override', 'true', TRUE);
    UPDATE public.profiles
    SET is_active = p_is_active,
        is_online = CASE WHEN p_is_active = FALSE THEN FALSE ELSE is_online END,
        updated_at = NOW()
    WHERE id = p_user_id;

    PERFORM public.log_admin_action(
        CASE WHEN p_is_active THEN 'REACTIVATE_USER' ELSE 'SUSPEND_USER' END,
        'profile',
        p_user_id::TEXT,
        CASE WHEN p_is_active THEN 'User reactivated' ELSE 'User suspended' END
    );
    RETURN TRUE;
END;
$$;

-- 9. Verify / Unverify user badge
CREATE OR REPLACE FUNCTION public.admin_set_user_verified(
    p_user_id UUID,
    p_is_verified BOOLEAN
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    PERFORM set_config('app.admin_override', 'true', TRUE);
    UPDATE public.profiles
    SET is_verified = p_is_verified,
        updated_at = NOW()
    WHERE id = p_user_id;

    PERFORM public.log_admin_action(
        CASE WHEN p_is_verified THEN 'VERIFY_USER' ELSE 'UNVERIFY_USER' END,
        'profile',
        p_user_id::TEXT,
        CASE WHEN p_is_verified THEN 'Granted verified badge' ELSE 'Removed verified badge' END
    );
    RETURN TRUE;
END;
$$;

-- 10. Set user role (user / moderator / super_admin)
CREATE OR REPLACE FUNCTION public.admin_set_user_role(
    p_user_id UUID,
    p_role TEXT
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    IF p_role NOT IN ('user', 'moderator', 'super_admin') THEN
        RAISE EXCEPTION 'Invalid role: %', p_role;
    END IF;

    PERFORM set_config('app.admin_override', 'true', TRUE);
    UPDATE public.profiles
    SET app_role = p_role,
        updated_at = NOW()
    WHERE id = p_user_id;

    PERFORM public.log_admin_action('SET_USER_ROLE', 'profile', p_user_id::TEXT, 'Role set to ' || p_role);
    RETURN TRUE;
END;
$$;

-- 11. Soft-delete any post
CREATE OR REPLACE FUNCTION public.admin_delete_post(p_post_id UUID)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    UPDATE public.posts
    SET is_deleted = TRUE,
        updated_at = NOW()
    WHERE id = p_post_id;

    PERFORM public.log_admin_action('DELETE_POST', 'post', p_post_id::TEXT, 'Removed post via Super Admin');
    RETURN TRUE;
END;
$$;

-- 12. Toggle trending status on any post
CREATE OR REPLACE FUNCTION public.admin_toggle_post_trending(
    p_post_id UUID,
    p_is_trending BOOLEAN
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    UPDATE public.posts
    SET is_trending = p_is_trending,
        updated_at = NOW()
    WHERE id = p_post_id;

    PERFORM public.log_admin_action(
        CASE WHEN p_is_trending THEN 'FEATURE_POST' ELSE 'UNFEATURE_POST' END,
        'post',
        p_post_id::TEXT,
        CASE WHEN p_is_trending THEN 'Marked trending' ELSE 'Removed from trending' END
    );
    RETURN TRUE;
END;
$$;

-- 13. Purge all posts and comments by a user
CREATE OR REPLACE FUNCTION public.admin_purge_user_content(p_user_id UUID)
RETURNS INT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_posts INT := 0;
    v_comments INT := 0;
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    UPDATE public.posts SET is_deleted = TRUE, updated_at = NOW()
    WHERE author_id = p_user_id AND is_deleted = FALSE;
    GET DIAGNOSTICS v_posts = ROW_COUNT;

    UPDATE public.comments SET is_deleted = TRUE, updated_at = NOW()
    WHERE author_id = p_user_id AND is_deleted = FALSE;
    GET DIAGNOSTICS v_comments = ROW_COUNT;

    PERFORM public.log_admin_action(
        'PURGE_USER_CONTENT',
        'profile',
        p_user_id::TEXT,
        format('Removed %s posts and %s comments', v_posts, v_comments)
    );
    RETURN v_posts + v_comments;
END;
$$;

-- 14. Soft-delete any comment
CREATE OR REPLACE FUNCTION public.admin_delete_comment(p_comment_id UUID)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    UPDATE public.comments SET is_deleted = TRUE, updated_at = NOW()
    WHERE id = p_comment_id;

    PERFORM public.log_admin_action('DELETE_COMMENT', 'comment', p_comment_id::TEXT, 'Removed comment');
    RETURN TRUE;
END;
$$;

-- 15. Delete any group
CREATE OR REPLACE FUNCTION public.admin_delete_group(p_group_id UUID)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    DELETE FROM public.groups WHERE id = p_group_id;
    DELETE FROM public.conversations WHERE id = p_group_id AND is_group = TRUE;

    PERFORM public.log_admin_action('DELETE_GROUP', 'group', p_group_id::TEXT, 'Deleted group');
    RETURN TRUE;
END;
$$;

-- 16. List & moderate reports
CREATE OR REPLACE FUNCTION public.admin_list_reports(p_limit INT DEFAULT 100)
RETURNS TABLE (
    id UUID,
    reporter_id UUID,
    reporter_name TEXT,
    target_type TEXT,
    target_id UUID,
    reason TEXT,
    description TEXT,
    status TEXT,
    created_at TIMESTAMPTZ
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    RETURN QUERY
    SELECT
        r.id,
        r.reporter_id,
        COALESCE(NULLIF(p.full_name, ''), NULLIF(p.username, ''), 'User') AS reporter_name,
        r.target_type,
        r.target_id,
        r.reason,
        r.description,
        r.status,
        r.created_at
    FROM public.reports r
    LEFT JOIN public.profiles p ON p.id = r.reporter_id
    ORDER BY
        CASE r.status WHEN 'pending' THEN 0 WHEN 'reviewing' THEN 1 ELSE 2 END,
        r.created_at DESC
    LIMIT LEAST(GREATEST(p_limit, 1), 250);
END;
$$;

CREATE OR REPLACE FUNCTION public.admin_update_report_status(
    p_report_id UUID,
    p_status TEXT
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    IF p_status NOT IN ('pending', 'reviewing', 'resolved', 'dismissed') THEN
        RAISE EXCEPTION 'Invalid report status';
    END IF;

    UPDATE public.reports SET status = p_status WHERE id = p_report_id;
    PERFORM public.log_admin_action('UPDATE_REPORT', 'report', p_report_id::TEXT, 'Status set to ' || p_status);
    RETURN TRUE;
END;
$$;

-- 17. Broadcast global announcement notification to all active users
CREATE OR REPLACE FUNCTION public.admin_send_broadcast(
    p_title TEXT,
    p_body TEXT
)
RETURNS INT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_me UUID := public.current_profile_id();
    v_count INT := 0;
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    IF char_length(trim(COALESCE(p_title, ''))) = 0 OR char_length(trim(COALESCE(p_body, ''))) = 0 THEN
        RAISE EXCEPTION 'Broadcast title and message are required';
    END IF;

    INSERT INTO public.notifications (user_id, actor_id, type, title, body, is_read)
    SELECT p.id, v_me, 'system', trim(p_title), trim(p_body), FALSE
    FROM public.profiles p
    WHERE p.is_active = TRUE;
    GET DIAGNOSTICS v_count = ROW_COUNT;

    PERFORM public.log_admin_action('BROADCAST_ANNOUNCEMENT', 'system', NULL, format('"%s" sent to %s users', trim(p_title), v_count));
    RETURN v_count;
END;
$$;

-- 18. Update global app controls
CREATE OR REPLACE FUNCTION public.admin_update_app_settings(
    p_maintenance_mode BOOLEAN,
    p_allow_registrations BOOLEAN,
    p_allow_media_uploads BOOLEAN,
    p_allow_calls BOOLEAN,
    p_announcement_banner TEXT
)
RETURNS public.app_admin_settings
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_row public.app_admin_settings;
BEGIN
    IF NOT public.is_super_admin() THEN
        RAISE EXCEPTION 'Super Admin authorization required';
    END IF;

    UPDATE public.app_admin_settings
    SET maintenance_mode = p_maintenance_mode,
        allow_registrations = p_allow_registrations,
        allow_media_uploads = p_allow_media_uploads,
        allow_calls = p_allow_calls,
        announcement_banner = trim(COALESCE(p_announcement_banner, '')),
        updated_at = NOW(),
        updated_by = public.current_profile_id()
    WHERE id = TRUE
    RETURNING * INTO v_row;

    PERFORM public.log_admin_action(
        'UPDATE_APP_SETTINGS',
        'system',
        NULL,
        format('maintenance=%s, reg=%s, media=%s, calls=%s', p_maintenance_mode, p_allow_registrations, p_allow_media_uploads, p_allow_calls)
    );
    RETURN v_row;
END;
$$;

-- 19. Grant execute permissions to authenticated role (each RPC checks is_super_admin())
GRANT EXECUTE ON FUNCTION public.is_super_admin() TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_get_overview() TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_list_users(TEXT, INT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_set_user_status(UUID, BOOLEAN) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_set_user_verified(UUID, BOOLEAN) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_set_user_role(UUID, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_delete_post(UUID) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_toggle_post_trending(UUID, BOOLEAN) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_purge_user_content(UUID) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_delete_comment(UUID) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_delete_group(UUID) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_list_reports(INT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_update_report_status(UUID, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_send_broadcast(TEXT, TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_update_app_settings(BOOLEAN, BOOLEAN, BOOLEAN, BOOLEAN, TEXT) TO authenticated;
