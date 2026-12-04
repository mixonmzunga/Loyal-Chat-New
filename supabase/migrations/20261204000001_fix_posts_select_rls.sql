-- ============================================================================
-- Fix posts SELECT RLS policy so INSERT ... RETURNING * can see the author's
-- own newly inserted row without relying on STABLE can_view_post(id).
-- ============================================================================

DROP POLICY IF EXISTS "posts_select_visible" ON public.posts;
CREATE POLICY "posts_select_visible" ON public.posts
    FOR SELECT USING (
        public.is_trusted_firebase_user()
        AND (
            (user_id = public.current_profile_id() AND deleted_at IS NULL)
            OR public.can_view_post(id)
        )
    );
