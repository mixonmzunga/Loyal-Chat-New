-- ============================================================================
-- LoyalChat Single-Owner Super Admin Lock Migration
-- Ensures only ONE account controls the Super Admin console across all devices.
-- Run in Supabase SQL Editor (Project: feplvsxgwhtmurvhlecu)
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.app_admin_owner (
    id BOOLEAN PRIMARY KEY DEFAULT TRUE CHECK (id = TRUE),
    owner_firebase_uid TEXT NOT NULL UNIQUE,
    owner_email TEXT NOT NULL,
    claimed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.app_admin_owner ENABLE ROW LEVEL SECURITY;

-- Block all direct client table reads/writes; access is only via SECURITY DEFINER RPCs
DROP POLICY IF EXISTS "app_admin_owner_no_direct_access" ON public.app_admin_owner;
CREATE POLICY "app_admin_owner_no_direct_access" ON public.app_admin_owner
    FOR ALL USING (FALSE) WITH CHECK (FALSE);

-- Update is_super_admin() to honor the locked singleton owner once claimed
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
    v_owner_uid TEXT;
    v_owner_email TEXT;
    v_role TEXT;
BEGIN
    IF NOT public.is_trusted_firebase_user() OR v_uid IS NULL THEN
        RETURN FALSE;
    END IF;

    SELECT owner_firebase_uid, lower(owner_email)
    INTO v_owner_uid, v_owner_email
    FROM public.app_admin_owner
    WHERE id = TRUE
    LIMIT 1;

    -- Once an owner row is claimed, strictly match that owner (or explicitly promoted super_admin)
    IF v_owner_uid IS NOT NULL THEN
        IF v_uid = v_owner_uid OR (v_owner_email <> '' AND v_email = v_owner_email) THEN
            RETURN TRUE;
        END IF;

        SELECT p.app_role INTO v_role
        FROM public.profiles p
        WHERE p.firebase_uid = v_uid
          AND p.is_active = TRUE
        LIMIT 1;

        RETURN v_role = 'super_admin';
    END IF;

    -- Before explicit claim, only the primary owner email or existing super_admin is authorized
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

-- Atomically claim single-owner control (fails cleanly if another account already claimed it)
CREATE OR REPLACE FUNCTION public.claim_super_admin_owner()
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid TEXT := public.current_firebase_uid();
    v_email TEXT := lower(COALESCE(auth.jwt() ->> 'email', ''));
    v_existing_uid TEXT;
BEGIN
    IF NOT public.is_trusted_firebase_user() OR v_uid IS NULL THEN
        RETURN FALSE;
    END IF;

    -- Only an authorized owner/super_admin can claim the singleton lock
    IF NOT public.is_super_admin() THEN
        RETURN FALSE;
    END IF;

    INSERT INTO public.app_admin_owner (id, owner_firebase_uid, owner_email)
    VALUES (TRUE, v_uid, v_email)
    ON CONFLICT (id) DO NOTHING;

    SELECT owner_firebase_uid INTO v_existing_uid
    FROM public.app_admin_owner
    WHERE id = TRUE;

    RETURN v_existing_uid = v_uid;
END;
$$;

-- Returns whether an owner exists and whether the caller is authorized (never leaks owner email/UID)
CREATE OR REPLACE FUNCTION public.get_super_admin_access_status()
RETURNS JSONB
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid TEXT := public.current_firebase_uid();
    v_is_claimed BOOLEAN := FALSE;
    v_is_auth BOOLEAN := FALSE;
BEGIN
    IF NOT public.is_trusted_firebase_user() OR v_uid IS NULL THEN
        RETURN jsonb_build_object(
            'is_claimed', TRUE,
            'is_authorized', FALSE,
            'can_claim', FALSE
        );
    END IF;

    SELECT EXISTS (SELECT 1 FROM public.app_admin_owner WHERE id = TRUE) INTO v_is_claimed;
    v_is_auth := public.is_super_admin();

    RETURN jsonb_build_object(
        'is_claimed', v_is_claimed,
        'is_authorized', v_is_auth,
        'can_claim', (NOT v_is_claimed AND v_is_auth)
    );
END;
$$;

GRANT EXECUTE ON FUNCTION public.is_super_admin() TO authenticated;
GRANT EXECUTE ON FUNCTION public.claim_super_admin_owner() TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_super_admin_access_status() TO authenticated;
