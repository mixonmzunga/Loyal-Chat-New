-- ============================================================================
-- LoyalChat Migration 004: Expanded Document MIME Types & Call Status Updates
-- ============================================================================

UPDATE storage.buckets
SET allowed_mime_types = ARRAY[
    'image/jpeg', 'image/png', 'image/webp',
    'video/mp4', 'video/quicktime', 'video/webm',
    'audio/mpeg', 'audio/mp4', 'audio/aac', 'audio/ogg', 'audio/wav', 'audio/webm', 'audio/3gpp',
    'application/pdf',
    'application/msword',
    'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    'application/vnd.ms-excel',
    'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    'application/vnd.ms-powerpoint',
    'application/vnd.openxmlformats-officedocument.presentationml.presentation',
    'text/plain',
    'text/csv',
    'application/zip',
    'application/x-zip-compressed',
    'application/octet-stream'
]
WHERE id = 'chat-attachments';

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'calls' AND policyname = 'calls_update_participants'
    ) THEN
        CREATE POLICY "calls_update_participants" ON public.calls
            FOR UPDATE USING (
                public.is_trusted_firebase_user()
                AND (caller_id = public.current_profile_id() OR receiver_id = public.current_profile_id())
            )
            WITH CHECK (
                public.is_trusted_firebase_user()
                AND (caller_id = public.current_profile_id() OR receiver_id = public.current_profile_id())
            );
    END IF;
END $$;
