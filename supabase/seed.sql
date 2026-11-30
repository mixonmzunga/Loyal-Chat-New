-- ============================================================================
-- LoyalChat Local Development Seed Data ONLY
-- DO NOT run in production accounts. Use only for local/staging Supabase testing.
-- ============================================================================

INSERT INTO public.profiles (id, firebase_uid, phone_number, full_name, username, bio, location, is_verified, is_online)
VALUES
    ('11111111-1111-1111-1111-111111111101', 'dev_firebase_uid_alex', '+265888214509', 'Alex Thompson', 'alexthompson', 'Product designer & coffee lover. Crafting clean human experiences.', 'Lilongwe, Malawi', TRUE, TRUE),
    ('11111111-1111-1111-1111-111111111102', 'dev_firebase_uid_sarah', '+265991458772', 'Sarah Johnson', 'sarahjohnson', 'Creative director & photographer. Turning everyday moments into stories.', 'Blantyre, Malawi', TRUE, TRUE),
    ('11111111-1111-1111-1111-111111111103', 'dev_firebase_uid_jordan', '+27825549012', 'Jordan Lee', 'jordanlee', 'Full-stack engineer | Building open-source tools for Africa.', 'Cape Town, South Africa', FALSE, TRUE),
    ('11111111-1111-1111-1111-111111111104', 'dev_firebase_uid_grace', '+265994812300', 'Grace Banda', 'gracebanda', 'Digital educator & youth mentor in northern Malawi.', 'Mzuzu, Malawi', TRUE, TRUE)
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.conversations (id, type, title, direct_pair_key, created_by)
VALUES
    ('22222222-2222-2222-2222-222222222201', 'direct', NULL, '11111111-1111-1111-1111-111111111101:11111111-1111-1111-1111-111111111102', '11111111-1111-1111-1111-111111111101')
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.conversation_members (conversation_id, user_id, role)
VALUES
    ('22222222-2222-2222-2222-222222222201', '11111111-1111-1111-1111-111111111101', 'member'),
    ('22222222-2222-2222-2222-222222222201', '11111111-1111-1111-1111-111111111102', 'member')
ON CONFLICT DO NOTHING;

INSERT INTO public.messages (id, conversation_id, sender_id, message_type, content)
VALUES
    ('33333333-3333-3333-3333-333333333301', '22222222-2222-2222-2222-222222222201', '11111111-1111-1111-1111-111111111101', 'text', 'Hey Sarah! Welcome to LoyalChat local dev seed.')
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.posts (id, user_id, content, media_type, audience, location)
VALUES
    ('44444444-4444-4444-4444-444444444401', '11111111-1111-1111-1111-111111111101', 'Good morning everyone! Wishing you a great week ahead.', 'none', 'public', 'Lilongwe, Malawi')
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.comments (id, post_id, user_id, content)
VALUES
    ('55555555-5555-5555-5555-555555555501', '44444444-4444-4444-4444-444444444401', '11111111-1111-1111-1111-111111111102', 'Have a wonderful week Alex!')
ON CONFLICT (id) DO NOTHING;
