-- ============================================================================
-- LoyalChat Storage Buckets, Storage RLS Policies & Realtime Publication
-- Migration 003
-- ============================================================================

-- 1. Create required storage buckets with MIME & file size limits
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES
    ('avatars', 'avatars', TRUE, 5242880, ARRAY['image/jpeg', 'image/png', 'image/webp']),
    ('covers', 'covers', TRUE, 8388608, ARRAY['image/jpeg', 'image/png', 'image/webp']),
    ('post-media', 'post-media', TRUE, 52428800, ARRAY['image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'video/quicktime', 'video/webm']),
    ('chat-attachments', 'chat-attachments', FALSE, 52428800, ARRAY['image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'audio/mpeg', 'audio/mp4', 'audio/ogg', 'application/pdf']),
    ('group-media', 'group-media', TRUE, 10485760, ARRAY['image/jpeg', 'image/png', 'image/webp'])
ON CONFLICT (id) DO UPDATE SET
    public = EXCLUDED.public,
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;

-- ============================================================================
-- Storage Object Access Policies
-- ============================================================================

-- Publicly readable profile avatars, covers, post-media, group-media
CREATE POLICY "storage_public_read_avatars_covers_posts"
ON storage.objects FOR SELECT
USING (bucket_id IN ('avatars', 'covers', 'post-media', 'group-media'));

-- User-scoped uploads: avatars/{firebase_uid}/*, covers/{firebase_uid}/*, post-media/{firebase_uid}/*
CREATE POLICY "storage_upload_own_user_folder"
ON storage.objects FOR INSERT
WITH CHECK (
    public.is_trusted_firebase_user()
    AND bucket_id IN ('avatars', 'covers', 'post-media')
    AND (storage.foldername(name))[1] = public.current_firebase_uid()
);

CREATE POLICY "storage_update_delete_own_user_folder"
ON storage.objects FOR UPDATE
USING (
    public.is_trusted_firebase_user()
    AND bucket_id IN ('avatars', 'covers', 'post-media')
    AND (storage.foldername(name))[1] = public.current_firebase_uid()
);

CREATE POLICY "storage_delete_own_user_folder"
ON storage.objects FOR DELETE
USING (
    public.is_trusted_firebase_user()
    AND bucket_id IN ('avatars', 'covers', 'post-media')
    AND (storage.foldername(name))[1] = public.current_firebase_uid()
);

-- Private chat attachments: chat-attachments/{conversation_id}/{file_name}
CREATE POLICY "storage_chat_attachments_read_members"
ON storage.objects FOR SELECT
USING (
    public.is_trusted_firebase_user()
    AND bucket_id = 'chat-attachments'
    AND (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}$'
    AND public.is_conversation_member(((storage.foldername(name))[1])::UUID)
);

CREATE POLICY "storage_chat_attachments_upload_members"
ON storage.objects FOR INSERT
WITH CHECK (
    public.is_trusted_firebase_user()
    AND bucket_id = 'chat-attachments'
    AND (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}$'
    AND public.is_conversation_member(((storage.foldername(name))[1])::UUID)
);

CREATE POLICY "storage_chat_attachments_delete_members"
ON storage.objects FOR DELETE
USING (
    public.is_trusted_firebase_user()
    AND bucket_id = 'chat-attachments'
    AND owner = auth.uid()
);

-- Group media: group-media/{conversation_id_or_group_id}/{file_name}
CREATE POLICY "storage_group_media_upload_admins"
ON storage.objects FOR INSERT
WITH CHECK (
    public.is_trusted_firebase_user()
    AND bucket_id = 'group-media'
    AND (storage.foldername(name))[1] ~* '^[0-9a-f-]{36}$'
    AND (
        public.is_conversation_admin(((storage.foldername(name))[1])::UUID)
        OR public.is_group_admin_or_mod(((storage.foldername(name))[1])::UUID)
    )
);

-- ============================================================================
-- Supabase Realtime Publication Configuration
-- ============================================================================
ALTER PUBLICATION supabase_realtime ADD TABLE public.messages;
ALTER PUBLICATION supabase_realtime ADD TABLE public.conversations;
ALTER PUBLICATION supabase_realtime ADD TABLE public.message_receipts;
ALTER PUBLICATION supabase_realtime ADD TABLE public.message_reactions;
ALTER PUBLICATION supabase_realtime ADD TABLE public.comments;
ALTER PUBLICATION supabase_realtime ADD TABLE public.post_likes;
ALTER PUBLICATION supabase_realtime ADD TABLE public.notifications;
ALTER PUBLICATION supabase_realtime ADD TABLE public.profiles;
