-- Daddy's Safety — Hybrid Backend Schema (Supabase Free PostgreSQL)
-- Single source of truth for all application data (Firebase Auth + FCM remain on Spark).
-- All mutations MUST occur via Edge Functions calling SECURITY DEFINER RPCs.
-- Client INSERT / UPDATE / DELETE are strictly denied on every table.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- Constants reflected in constraints:
-- • Exactly 1 primary parent per family (primary_parent_uid UNIQUE NOT NULL)
-- • Maximum 1 co-parent per family (co_parent_uid UNIQUE nullable + partial unique index on invites)
-- • Maximum 3 active child devices per family (enforced atomically inside consume_pairing_token_tx)
-- • Exact Firebase project issuer/audience check in restrictive RLS policies

CREATE TABLE IF NOT EXISTS public.families (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name text NOT NULL CHECK (char_length(btrim(name)) BETWEEN 2 AND 60),
    primary_parent_uid text NOT NULL UNIQUE,
    co_parent_uid text UNIQUE,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.users (
    firebase_uid text PRIMARY KEY,
    family_id uuid REFERENCES public.families(id) ON DELETE SET NULL,
    email text NOT NULL DEFAULT '',
    display_name text NOT NULL DEFAULT '',
    role text NOT NULL CHECK (role IN ('PRIMARY_PARENT', 'CO_PARENT', 'CHILD')),
    child_id uuid,
    device_id uuid,
    revoked boolean NOT NULL DEFAULT false,
    revoked_at timestamptz,
    co_parent_authorized_by_uid text,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_users_family ON public.users(family_id) WHERE family_id IS NOT NULL;

CREATE TABLE IF NOT EXISTS public.children (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    display_name text NOT NULL CHECK (char_length(btrim(display_name)) BETWEEN 1 AND 50),
    age_group text NOT NULL DEFAULT '',
    enrollment_mode text NOT NULL DEFAULT 'STANDARD_SUPERVISION'
        CHECK (enrollment_mode IN ('UNENROLLED', 'STANDARD_SUPERVISION', 'ADVANCED_SUPERVISION')),
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_children_family ON public.children(family_id);

CREATE TABLE IF NOT EXISTS public.devices (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    child_id uuid NOT NULL REFERENCES public.children(id) ON DELETE CASCADE,
    child_auth_uid text NOT NULL UNIQUE,
    device_name text NOT NULL DEFAULT 'Android Device',
    manufacturer text NOT NULL DEFAULT '',
    model text NOT NULL DEFAULT '',
    android_api_level integer NOT NULL DEFAULT 0 CHECK (android_api_level = 0 OR android_api_level BETWEEN 21 AND 40),
    app_version text NOT NULL DEFAULT '',
    enrollment_mode text NOT NULL DEFAULT 'STANDARD_SUPERVISION'
        CHECK (enrollment_mode IN ('STANDARD_SUPERVISION', 'ADVANCED_SUPERVISION')),
    is_device_owner boolean NOT NULL DEFAULT false,
    device_owner_attested boolean NOT NULL DEFAULT false,
    battery_percent integer CHECK (battery_percent IS NULL OR battery_percent BETWEEN 0 AND 100),
    online boolean NOT NULL DEFAULT true,
    last_seen_at timestamptz NOT NULL DEFAULT now(),
    revoked_at timestamptz,
    fcm_token text,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_devices_family_active ON public.devices(family_id) WHERE revoked_at IS NULL;

CREATE TABLE IF NOT EXISTS public.pairing_sessions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    created_by_uid text NOT NULL,
    token_hash text NOT NULL UNIQUE CHECK (token_hash ~ '^[a-f0-9]{64}$'),
    target_child_name text NOT NULL DEFAULT 'Child Device',
    expires_at timestamptz NOT NULL,
    consumed_at timestamptz,
    consumed_by_device_id uuid,
    consumed_by_auth_uid text,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_pairing_sessions_family ON public.pairing_sessions(family_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.co_parent_invitations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    email text NOT NULL CHECK (char_length(email) <= 254),
    invited_by_uid text NOT NULL,
    status text NOT NULL CHECK (status IN ('PENDING', 'AWAITING_AUTHORIZATION', 'AUTHORIZED', 'CANCELLED', 'EXPIRED')),
    expires_at timestamptz NOT NULL,
    accepted_by_uid text,
    accepted_at timestamptz,
    authorized_by_uid text,
    authorized_at timestamptz,
    cancelled_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);

-- Guarantees at most one active invitation per family at the database level.
CREATE UNIQUE INDEX IF NOT EXISTS idx_one_active_co_parent_invite
    ON public.co_parent_invitations(family_id)
    WHERE status IN ('PENDING', 'AWAITING_AUTHORIZATION');

CREATE TABLE IF NOT EXISTS public.screen_time_policies (
    child_id uuid PRIMARY KEY REFERENCES public.children(id) ON DELETE CASCADE,
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    daily_limit_minutes integer NOT NULL DEFAULT 120 CHECK (daily_limit_minutes BETWEEN 15 AND 1440),
    warning_threshold_minutes integer NOT NULL DEFAULT 15 CHECK (warning_threshold_minutes BETWEEN 0 AND 120),
    study_start_minute integer CHECK (study_start_minute IS NULL OR study_start_minute BETWEEN 0 AND 1439),
    study_end_minute integer CHECK (study_end_minute IS NULL OR study_end_minute BETWEEN 0 AND 1439),
    bedtime_start_minute integer CHECK (bedtime_start_minute IS NULL OR bedtime_start_minute BETWEEN 0 AND 1439),
    bedtime_end_minute integer CHECK (bedtime_end_minute IS NULL OR bedtime_end_minute BETWEEN 0 AND 1439),
    updated_by_uid text NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.app_restrictions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    child_id uuid NOT NULL REFERENCES public.children(id) ON DELETE CASCADE,
    package_name text NOT NULL CHECK (char_length(package_name) BETWEEN 3 AND 255),
    allowed boolean NOT NULL DEFAULT true,
    daily_limit_minutes integer CHECK (daily_limit_minutes IS NULL OR daily_limit_minutes BETWEEN 1 AND 1440),
    schedule_label text,
    updated_by_uid text NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (child_id, package_name)
);

CREATE INDEX IF NOT EXISTS idx_app_restrictions_family_child ON public.app_restrictions(family_id, child_id);

CREATE TABLE IF NOT EXISTS public.app_usage (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    device_id uuid NOT NULL REFERENCES public.devices(id) ON DELETE CASCADE,
    child_id uuid NOT NULL REFERENCES public.children(id) ON DELETE CASCADE,
    package_name text NOT NULL CHECK (char_length(package_name) BETWEEN 3 AND 255),
    app_label text NOT NULL DEFAULT '',
    date_key text NOT NULL CHECK (date_key ~ '^\d{4}-\d{2}-\d{2}$'),
    foreground_millis bigint NOT NULL CHECK (foreground_millis >= 0 AND foreground_millis <= 86400000),
    recorded_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (device_id, package_name, date_key)
);

CREATE INDEX IF NOT EXISTS idx_app_usage_device_date ON public.app_usage(device_id, date_key DESC);

CREATE TABLE IF NOT EXISTS public.notifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    child_id uuid REFERENCES public.children(id) ON DELETE SET NULL,
    category text NOT NULL,
    title text NOT NULL,
    body text NOT NULL,
    delivery_status text NOT NULL DEFAULT 'STORED',
    read boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_notifications_family_created ON public.notifications(family_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.audit_logs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    actor_uid text NOT NULL,
    actor_role text NOT NULL,
    action text NOT NULL,
    target_id text,
    details text NOT NULL DEFAULT '',
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_audit_logs_family_created ON public.audit_logs(family_id, created_at DESC);

-- Server-only rate limit buckets (no client access)
CREATE TABLE IF NOT EXISTS public.rate_limits (
    bucket_key text PRIMARY KEY,
    window_start timestamptz NOT NULL,
    hit_count integer NOT NULL DEFAULT 1
);

-- =====================================================================
-- HELPER FUNCTIONS FOR RESTRICTIVE RLS (Firebase Third-Party Auth JWTs)
-- =====================================================================

CREATE OR REPLACE FUNCTION public.is_valid_firebase_jwt()
RETURNS boolean
LANGUAGE sql
STABLE
AS $$
    SELECT
        coalesce((auth.jwt() ->> 'iss'), '') = 'https://securetoken.google.com/daddys-safety'
        AND coalesce((auth.jwt() ->> 'aud'), '') = 'daddys-safety'
        AND coalesce((auth.jwt() ->> 'sub'), '') <> '';
$$;

CREATE OR REPLACE FUNCTION public.current_firebase_uid()
RETURNS text
LANGUAGE sql
STABLE
AS $$
    SELECT auth.jwt() ->> 'sub';
$$;

CREATE OR REPLACE FUNCTION public.current_user_family_id()
RETURNS uuid
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT u.family_id
    FROM public.users u
    WHERE u.firebase_uid = (auth.jwt() ->> 'sub')
      AND u.revoked = false
    LIMIT 1;
$$;

CREATE OR REPLACE FUNCTION public.current_user_role()
RETURNS text
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT u.role
    FROM public.users u
    WHERE u.firebase_uid = (auth.jwt() ->> 'sub')
      AND u.revoked = false
    LIMIT 1;
$$;

CREATE OR REPLACE FUNCTION public.current_user_child_id()
RETURNS uuid
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT u.child_id
    FROM public.users u
    WHERE u.firebase_uid = (auth.jwt() ->> 'sub')
      AND u.revoked = false
      AND u.role = 'CHILD'
    LIMIT 1;
$$;

CREATE OR REPLACE FUNCTION public.current_user_device_id()
RETURNS uuid
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT u.device_id
    FROM public.users u
    WHERE u.firebase_uid = (auth.jwt() ->> 'sub')
      AND u.revoked = false
      AND u.role = 'CHILD'
    LIMIT 1;
$$;

-- =====================================================================
-- ENABLE & LOCK DOWN ROW LEVEL SECURITY ON EVERY TABLE
-- =====================================================================

ALTER TABLE public.families ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.users ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.children ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.devices ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.pairing_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.co_parent_invitations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.screen_time_policies ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.app_restrictions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.app_usage ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.rate_limits ENABLE ROW LEVEL SECURITY;

-- Restrictive baseline policy guarding exact Firebase project issuer/audience
CREATE POLICY restrict_firebase_project_families ON public.families AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_users ON public.users AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_children ON public.children AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_devices ON public.devices AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_pairing ON public.pairing_sessions AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_invites ON public.co_parent_invitations AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_policies ON public.screen_time_policies AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_restrictions ON public.app_restrictions AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_usage ON public.app_usage AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_notifications ON public.notifications AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_audit ON public.audit_logs AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());

-- SELECT policies (least privilege; NO client INSERT/UPDATE/DELETE policies exist anywhere)
CREATE POLICY families_select ON public.families FOR SELECT TO authenticated
    USING (id = public.current_user_family_id());

CREATE POLICY users_select ON public.users FOR SELECT TO authenticated
    USING (
        firebase_uid = public.current_firebase_uid()
        OR (
            family_id = public.current_user_family_id()
            AND public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT')
        )
    );

CREATE POLICY children_select ON public.children FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (
            public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT')
            OR id = public.current_user_child_id()
        )
    );

CREATE POLICY devices_select ON public.devices FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (
            public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT')
            OR id = public.current_user_device_id()
        )
    );

CREATE POLICY pairing_sessions_select ON public.pairing_sessions FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND public.current_user_role() = 'PRIMARY_PARENT'
    );

CREATE POLICY co_parent_invites_select ON public.co_parent_invitations FOR SELECT TO authenticated
    USING (
        (
            family_id = public.current_user_family_id()
            AND public.current_user_role() = 'PRIMARY_PARENT'
        )
        OR lower(email) = lower(coalesce(auth.jwt() ->> 'email', ''))
    );

CREATE POLICY screen_time_policies_select ON public.screen_time_policies FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (
            public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT')
            OR child_id = public.current_user_child_id()
        )
    );

CREATE POLICY app_restrictions_select ON public.app_restrictions FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (
            public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT')
            OR child_id = public.current_user_child_id()
        )
    );

CREATE POLICY app_usage_select ON public.app_usage FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (
            public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT')
            OR device_id = public.current_user_device_id()
        )
    );

CREATE POLICY notifications_select ON public.notifications FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (
            public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT')
            OR child_id = public.current_user_child_id()
        )
    );

CREATE POLICY audit_logs_select ON public.audit_logs FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT')
    );

-- Explicit safe projection so client queries never expose pairing token hashes
REVOKE SELECT (token_hash) ON public.pairing_sessions FROM authenticated, anon;

-- Explicitly block anon & direct client writes to server-only rate_limits
REVOKE ALL ON public.rate_limits FROM anon, authenticated;
REVOKE INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public FROM anon, authenticated;

-- =====================================================================
-- ATOMIC TRANSACTIONAL RPCs (CALLED ONLY BY EDGE FUNCTIONS / service_role)
-- =====================================================================

CREATE OR REPLACE FUNCTION public.check_rate_limit_tx(
    p_bucket_key text,
    p_max_hits integer,
    p_window_seconds integer
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_now timestamptz := now();
    v_window interval := make_interval(secs => p_window_seconds);
    v_rec public.rate_limits%ROWTYPE;
BEGIN
    SELECT * INTO v_rec FROM public.rate_limits WHERE bucket_key = p_bucket_key FOR UPDATE;
    IF NOT FOUND THEN
        INSERT INTO public.rate_limits(bucket_key, window_start, hit_count)
        VALUES (p_bucket_key, v_now, 1);
        RETURN true;
    END IF;

    IF v_now - v_rec.window_start >= v_window THEN
        UPDATE public.rate_limits
        SET window_start = v_now, hit_count = 1
        WHERE bucket_key = p_bucket_key;
        RETURN true;
    END IF;

    IF v_rec.hit_count >= p_max_hits THEN
        RETURN false;
    END IF;

    UPDATE public.rate_limits
    SET hit_count = hit_count + 1
    WHERE bucket_key = p_bucket_key;
    RETURN true;
END;
$$;

CREATE OR REPLACE FUNCTION public.create_family_tx(
    p_actor_uid text,
    p_email text,
    p_display_name text,
    p_family_name text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_existing public.users%ROWTYPE;
    v_family_id uuid;
BEGIN
    SELECT * INTO v_existing FROM public.users WHERE firebase_uid = p_actor_uid FOR UPDATE;
    IF FOUND THEN
        IF v_existing.revoked THEN
            RAISE EXCEPTION 'ACCOUNT_REVOKED' USING ERRCODE = '42501';
        END IF;
        IF v_existing.family_id IS NOT NULL THEN
            RAISE EXCEPTION 'FAMILY_ALREADY_EXISTS' USING ERRCODE = '23505';
        END IF;
    END IF;

    INSERT INTO public.families(name, primary_parent_uid)
    VALUES (btrim(p_family_name), p_actor_uid)
    RETURNING id INTO v_family_id;

    INSERT INTO public.users(firebase_uid, family_id, email, display_name, role, revoked)
    VALUES (p_actor_uid, v_family_id, lower(coalesce(p_email, '')), coalesce(p_display_name, ''), 'PRIMARY_PARENT', false)
    ON CONFLICT (firebase_uid) DO UPDATE
    SET family_id = EXCLUDED.family_id,
        email = EXCLUDED.email,
        display_name = EXCLUDED.display_name,
        role = 'PRIMARY_PARENT',
        revoked = false,
        revoked_at = NULL;

    INSERT INTO public.audit_logs(family_id, actor_uid, actor_role, action, target_id, details)
    VALUES (v_family_id, p_actor_uid, 'PRIMARY_PARENT', 'FAMILY_CREATED', v_family_id::text,
            format('Created family %L.', btrim(p_family_name)));

    RETURN jsonb_build_object('familyId', v_family_id, 'role', 'PRIMARY_PARENT');
END;
$$;

CREATE OR REPLACE FUNCTION public.create_pairing_session_tx(
    p_actor_uid text,
    p_family_id uuid,
    p_token_hash text,
    p_target_child_name text,
    p_ttl_seconds integer
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_user public.users%ROWTYPE;
    v_active_devices integer;
    v_session_id uuid;
    v_expires_at timestamptz := now() + make_interval(secs => LEAST(GREATEST(p_ttl_seconds, 60), 600));
BEGIN
    SELECT * INTO v_user FROM public.users WHERE firebase_uid = p_actor_uid;
    IF NOT FOUND OR v_user.revoked OR v_user.family_id <> p_family_id OR v_user.role <> 'PRIMARY_PARENT' THEN
        RAISE EXCEPTION 'FORBIDDEN_PRIMARY_PARENT_ONLY' USING ERRCODE = '42501';
    END IF;

    PERFORM 1 FROM public.families WHERE id = p_family_id FOR UPDATE;
    SELECT count(*) INTO v_active_devices
    FROM public.devices
    WHERE family_id = p_family_id AND revoked_at IS NULL;

    IF v_active_devices >= 3 THEN
        RAISE EXCEPTION 'MAX_CHILD_DEVICES_REACHED' USING ERRCODE = 'P0001';
    END IF;

    INSERT INTO public.pairing_sessions(family_id, created_by_uid, token_hash, target_child_name, expires_at)
    VALUES (p_family_id, p_actor_uid, p_token_hash, coalesce(NULLIF(btrim(p_target_child_name), ''), 'Child Device'), v_expires_at)
    RETURNING id INTO v_session_id;

    INSERT INTO public.audit_logs(family_id, actor_uid, actor_role, action, target_id, details)
    VALUES (p_family_id, p_actor_uid, 'PRIMARY_PARENT', 'PAIRING_SESSION_CREATED', v_session_id::text,
            format('Created single-use QR session for %L.', p_target_child_name));

    RETURN jsonb_build_object(
        'sessionId', v_session_id,
        'expiresAtEpochMs', (extract(epoch FROM v_expires_at) * 1000)::bigint
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.consume_pairing_token_tx(
    p_actor_uid text,
    p_session_id uuid,
    p_family_id uuid,
    p_token_hash text,
    p_device_name text,
    p_manufacturer text,
    p_model text,
    p_android_api_level integer,
    p_app_version text,
    p_is_device_owner boolean
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_existing public.users%ROWTYPE;
    v_session public.pairing_sessions%ROWTYPE;
    v_active_devices integer;
    v_child_id uuid;
    v_device_id uuid;
    v_mode text := CASE WHEN coalesce(p_is_device_owner, false) THEN 'ADVANCED_SUPERVISION' ELSE 'STANDARD_SUPERVISION' END;
    v_now timestamptz := now();
BEGIN
    SELECT * INTO v_existing FROM public.users WHERE firebase_uid = p_actor_uid FOR UPDATE;
    IF FOUND AND v_existing.family_id IS NOT NULL THEN
        RAISE EXCEPTION 'ACCOUNT_ALREADY_LINKED' USING ERRCODE = '23505';
    END IF;

    PERFORM 1 FROM public.families WHERE id = p_family_id FOR UPDATE;
    SELECT * INTO v_session FROM public.pairing_sessions WHERE id = p_session_id FOR UPDATE;
    IF NOT FOUND OR v_session.family_id <> p_family_id THEN
        RAISE EXCEPTION 'PAIRING_SESSION_NOT_FOUND' USING ERRCODE = 'P0002';
    END IF;
    IF v_session.consumed_at IS NOT NULL THEN
        RAISE EXCEPTION 'PAIRING_TOKEN_ALREADY_USED' USING ERRCODE = 'P0001';
    END IF;
    IF v_now >= v_session.expires_at THEN
        RAISE EXCEPTION 'PAIRING_TOKEN_EXPIRED' USING ERRCODE = 'P0003';
    END IF;
    -- Token hash equality already checked in constant time by Edge Function; double-checked here inside tx.
    IF v_session.token_hash <> p_token_hash THEN
        RAISE EXCEPTION 'PAIRING_TOKEN_INVALID' USING ERRCODE = '42501';
    END IF;

    SELECT count(*) INTO v_active_devices
    FROM public.devices
    WHERE family_id = p_family_id AND revoked_at IS NULL;
    IF v_active_devices >= 3 THEN
        RAISE EXCEPTION 'MAX_CHILD_DEVICES_REACHED' USING ERRCODE = 'P0001';
    END IF;

    INSERT INTO public.children(family_id, display_name, enrollment_mode, active)
    VALUES (p_family_id, v_session.target_child_name, v_mode, true)
    RETURNING id INTO v_child_id;

    INSERT INTO public.devices(
        family_id, child_id, child_auth_uid, device_name, manufacturer, model,
        android_api_level, app_version, enrollment_mode, is_device_owner, device_owner_attested
    )
    VALUES (
        p_family_id, v_child_id, p_actor_uid, coalesce(p_device_name, 'Android Device'),
        coalesce(p_manufacturer, ''), coalesce(p_model, ''), coalesce(p_android_api_level, 0),
        coalesce(p_app_version, ''), v_mode, coalesce(p_is_device_owner, false), false
    )
    RETURNING id INTO v_device_id;

    UPDATE public.pairing_sessions
    SET consumed_at = v_now, consumed_by_device_id = v_device_id, consumed_by_auth_uid = p_actor_uid
    WHERE id = p_session_id;

    INSERT INTO public.users(firebase_uid, family_id, email, display_name, role, child_id, device_id, revoked)
    VALUES (p_actor_uid, p_family_id, '', v_session.target_child_name, 'CHILD', v_child_id, v_device_id, false)
    ON CONFLICT (firebase_uid) DO UPDATE
    SET family_id = EXCLUDED.family_id,
        display_name = EXCLUDED.display_name,
        role = 'CHILD',
        child_id = EXCLUDED.child_id,
        device_id = EXCLUDED.device_id,
        revoked = false,
        revoked_at = NULL;

    INSERT INTO public.audit_logs(family_id, actor_uid, actor_role, action, target_id, details)
    VALUES (p_family_id, p_actor_uid, 'CHILD', 'DEVICE_ENROLLED', v_device_id::text,
            format('Enrolled child device %L via single-use QR.', v_session.target_child_name));

    RETURN jsonb_build_object(
        'childId', v_child_id,
        'deviceId', v_device_id,
        'childName', v_session.target_child_name,
        'enrolledAtEpochMs', (extract(epoch FROM v_now) * 1000)::bigint
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.invite_co_parent_tx(
    p_actor_uid text,
    p_family_id uuid,
    p_email text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_user public.users%ROWTYPE;
    v_family public.families%ROWTYPE;
    v_invite_id uuid;
    v_expires_at timestamptz := now() + interval '7 days';
BEGIN
    SELECT * INTO v_user FROM public.users WHERE firebase_uid = p_actor_uid;
    IF NOT FOUND OR v_user.revoked OR v_user.family_id <> p_family_id OR v_user.role <> 'PRIMARY_PARENT' THEN
        RAISE EXCEPTION 'FORBIDDEN_PRIMARY_PARENT_ONLY' USING ERRCODE = '42501';
    END IF;
    IF lower(v_user.email) = lower(p_email) THEN
        RAISE EXCEPTION 'SELF_INVITE_NOT_ALLOWED' USING ERRCODE = '22023';
    END IF;

    SELECT * INTO v_family FROM public.families WHERE id = p_family_id FOR UPDATE;
    IF v_family.co_parent_uid IS NOT NULL THEN
        RAISE EXCEPTION 'CO_PARENT_LIMIT_REACHED' USING ERRCODE = 'P0001';
    END IF;

    INSERT INTO public.co_parent_invitations(family_id, email, invited_by_uid, status, expires_at)
    VALUES (p_family_id, lower(p_email), p_actor_uid, 'PENDING', v_expires_at)
    RETURNING id INTO v_invite_id;

    INSERT INTO public.audit_logs(family_id, actor_uid, actor_role, action, target_id, details)
    VALUES (p_family_id, p_actor_uid, 'PRIMARY_PARENT', 'CO_PARENT_INVITED', v_invite_id::text,
            format('Invited co-parent %L.', lower(p_email)));

    RETURN jsonb_build_object(
        'invitationId', v_invite_id,
        'expiresAtEpochMs', (extract(epoch FROM v_expires_at) * 1000)::bigint
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.accept_co_parent_invite_tx(
    p_actor_uid text,
    p_actor_email text,
    p_invitation_id uuid
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_invite public.co_parent_invitations%ROWTYPE;
    v_family public.families%ROWTYPE;
    v_user public.users%ROWTYPE;
BEGIN
    SELECT * INTO v_user FROM public.users WHERE firebase_uid = p_actor_uid FOR UPDATE;
    IF FOUND AND (v_user.revoked OR v_user.family_id IS NOT NULL) THEN
        RAISE EXCEPTION 'ACCOUNT_CANNOT_ACCEPT' USING ERRCODE = '42501';
    END IF;

    SELECT * INTO v_invite FROM public.co_parent_invitations WHERE id = p_invitation_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'INVITATION_NOT_FOUND' USING ERRCODE = 'P0002';
    END IF;
    IF v_invite.status <> 'PENDING' THEN
        RAISE EXCEPTION 'INVITATION_NOT_PENDING' USING ERRCODE = 'P0001';
    END IF;
    IF now() >= v_invite.expires_at THEN
        UPDATE public.co_parent_invitations SET status = 'EXPIRED' WHERE id = p_invitation_id;
        RAISE EXCEPTION 'INVITATION_EXPIRED' USING ERRCODE = 'P0003';
    END IF;
    IF lower(v_invite.email) <> lower(coalesce(p_actor_email, '')) THEN
        RAISE EXCEPTION 'INVITATION_EMAIL_MISMATCH' USING ERRCODE = '42501';
    END IF;

    SELECT * INTO v_family FROM public.families WHERE id = v_invite.family_id FOR UPDATE;
    IF v_family.co_parent_uid IS NOT NULL THEN
        RAISE EXCEPTION 'CO_PARENT_LIMIT_REACHED' USING ERRCODE = 'P0001';
    END IF;

    UPDATE public.co_parent_invitations
    SET status = 'AWAITING_AUTHORIZATION', accepted_by_uid = p_actor_uid, accepted_at = now()
    WHERE id = p_invitation_id;

    INSERT INTO public.audit_logs(family_id, actor_uid, actor_role, action, target_id, details)
    VALUES (v_invite.family_id, p_actor_uid, 'CO_PARENT', 'CO_PARENT_INVITE_ACCEPTED', p_invitation_id::text,
            'Co-parent accepted invitation; awaiting primary parent authorization.');

    RETURN jsonb_build_object(
        'invitationId', p_invitation_id,
        'familyId', v_invite.family_id,
        'status', 'AWAITING_AUTHORIZATION'
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.authorize_co_parent_tx(
    p_actor_uid text,
    p_family_id uuid,
    p_invitation_id uuid,
    p_candidate_display_name text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_caller public.users%ROWTYPE;
    v_family public.families%ROWTYPE;
    v_invite public.co_parent_invitations%ROWTYPE;
    v_candidate public.users%ROWTYPE;
BEGIN
    SELECT * INTO v_caller FROM public.users WHERE firebase_uid = p_actor_uid;
    IF NOT FOUND OR v_caller.revoked OR v_caller.family_id <> p_family_id OR v_caller.role <> 'PRIMARY_PARENT' THEN
        RAISE EXCEPTION 'FORBIDDEN_PRIMARY_PARENT_ONLY' USING ERRCODE = '42501';
    END IF;

    SELECT * INTO v_family FROM public.families WHERE id = p_family_id FOR UPDATE;
    IF v_family.co_parent_uid IS NOT NULL THEN
        RAISE EXCEPTION 'CO_PARENT_LIMIT_REACHED' USING ERRCODE = 'P0001';
    END IF;

    SELECT * INTO v_invite FROM public.co_parent_invitations WHERE id = p_invitation_id FOR UPDATE;
    IF NOT FOUND OR v_invite.family_id <> p_family_id OR v_invite.status <> 'AWAITING_AUTHORIZATION' OR v_invite.accepted_by_uid IS NULL THEN
        RAISE EXCEPTION 'INVITATION_NOT_READY' USING ERRCODE = 'P0001';
    END IF;

    SELECT * INTO v_candidate FROM public.users WHERE firebase_uid = v_invite.accepted_by_uid FOR UPDATE;
    IF FOUND AND v_candidate.family_id IS NOT NULL THEN
        RAISE EXCEPTION 'CANDIDATE_ALREADY_LINKED' USING ERRCODE = '23505';
    END IF;

    UPDATE public.families SET co_parent_uid = v_invite.accepted_by_uid WHERE id = p_family_id;
    UPDATE public.co_parent_invitations
    SET status = 'AUTHORIZED', authorized_by_uid = p_actor_uid, authorized_at = now()
    WHERE id = p_invitation_id;

    INSERT INTO public.users(firebase_uid, family_id, email, display_name, role, revoked, co_parent_authorized_by_uid)
    VALUES (v_invite.accepted_by_uid, p_family_id, lower(v_invite.email), coalesce(p_candidate_display_name, ''),
            'CO_PARENT', false, p_actor_uid)
    ON CONFLICT (firebase_uid) DO UPDATE
    SET family_id = EXCLUDED.family_id,
        email = EXCLUDED.email,
        display_name = EXCLUDED.display_name,
        role = 'CO_PARENT',
        revoked = false,
        revoked_at = NULL,
        co_parent_authorized_by_uid = p_actor_uid;

    INSERT INTO public.audit_logs(family_id, actor_uid, actor_role, action, target_id, details)
    VALUES (p_family_id, p_actor_uid, 'PRIMARY_PARENT', 'CO_PARENT_AUTHORIZED', v_invite.accepted_by_uid,
            format('Authorized co-parent %L.', v_invite.email));

    RETURN jsonb_build_object('familyId', p_family_id, 'coParentUid', v_invite.accepted_by_uid, 'status', 'AUTHORIZED');
END;
$$;

CREATE OR REPLACE FUNCTION public.revoke_co_parent_invite_tx(
    p_actor_uid text,
    p_family_id uuid,
    p_invitation_id uuid
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_caller public.users%ROWTYPE;
    v_invite public.co_parent_invitations%ROWTYPE;
BEGIN
    SELECT * INTO v_caller FROM public.users WHERE firebase_uid = p_actor_uid;
    IF NOT FOUND OR v_caller.revoked OR v_caller.family_id <> p_family_id OR v_caller.role <> 'PRIMARY_PARENT' THEN
        RAISE EXCEPTION 'FORBIDDEN_PRIMARY_PARENT_ONLY' USING ERRCODE = '42501';
    END IF;

    SELECT * INTO v_invite FROM public.co_parent_invitations WHERE id = p_invitation_id FOR UPDATE;
    IF NOT FOUND OR v_invite.family_id <> p_family_id OR v_invite.status NOT IN ('PENDING', 'AWAITING_AUTHORIZATION') THEN
        RAISE EXCEPTION 'INVITATION_NOT_CANCELLABLE' USING ERRCODE = 'P0001';
    END IF;

    UPDATE public.co_parent_invitations SET status = 'CANCELLED', cancelled_at = now() WHERE id = p_invitation_id;
    INSERT INTO public.audit_logs(family_id, actor_uid, actor_role, action, target_id, details)
    VALUES (p_family_id, p_actor_uid, 'PRIMARY_PARENT', 'CO_PARENT_INVITE_CANCELLED', p_invitation_id::text,
            'Cancelled co-parent invitation.');

    RETURN jsonb_build_object('cancelled', true);
END;
$$;

CREATE OR REPLACE FUNCTION public.remove_co_parent_tx(
    p_actor_uid text,
    p_family_id uuid
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_caller public.users%ROWTYPE;
    v_family public.families%ROWTYPE;
BEGIN
    SELECT * INTO v_caller FROM public.users WHERE firebase_uid = p_actor_uid;
    IF NOT FOUND OR v_caller.revoked OR v_caller.family_id <> p_family_id OR v_caller.role <> 'PRIMARY_PARENT' THEN
        RAISE EXCEPTION 'FORBIDDEN_PRIMARY_PARENT_ONLY' USING ERRCODE = '42501';
    END IF;

    SELECT * INTO v_family FROM public.families WHERE id = p_family_id FOR UPDATE;
    IF v_family.co_parent_uid IS NULL THEN
        RAISE EXCEPTION 'NO_CO_PARENT_LINKED' USING ERRCODE = 'P0001';
    END IF;

    UPDATE public.families SET co_parent_uid = NULL WHERE id = p_family_id;
    UPDATE public.users
    SET revoked = true, family_id = NULL, revoked_at = now()
    WHERE firebase_uid = v_family.co_parent_uid;

    INSERT INTO public.audit_logs(family_id, actor_uid, actor_role, action, target_id, details)
    VALUES (p_family_id, p_actor_uid, 'PRIMARY_PARENT', 'CO_PARENT_REMOVED', v_family.co_parent_uid,
            'Removed authorized co-parent and revoked access.');

    RETURN jsonb_build_object('removed', true, 'coParentUid', v_family.co_parent_uid);
END;
$$;

CREATE OR REPLACE FUNCTION public.revoke_device_tx(
    p_actor_uid text,
    p_family_id uuid,
    p_device_id uuid
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_caller public.users%ROWTYPE;
    v_device public.devices%ROWTYPE;
    v_now timestamptz := now();
BEGIN
    SELECT * INTO v_caller FROM public.users WHERE firebase_uid = p_actor_uid;
    IF NOT FOUND OR v_caller.revoked OR v_caller.family_id <> p_family_id OR v_caller.role <> 'PRIMARY_PARENT' THEN
        RAISE EXCEPTION 'FORBIDDEN_PRIMARY_PARENT_ONLY' USING ERRCODE = '42501';
    END IF;

    SELECT * INTO v_device FROM public.devices WHERE id = p_device_id FOR UPDATE;
    IF NOT FOUND OR v_device.family_id <> p_family_id THEN
        RAISE EXCEPTION 'DEVICE_NOT_FOUND' USING ERRCODE = 'P0002';
    END IF;
    IF v_device.revoked_at IS NOT NULL THEN
        RAISE EXCEPTION 'DEVICE_ALREADY_REVOKED' USING ERRCODE = 'P0001';
    END IF;

    UPDATE public.devices SET revoked_at = v_now, online = false, fcm_token = NULL WHERE id = p_device_id;
    UPDATE public.children SET active = false WHERE id = v_device.child_id;
    UPDATE public.users
    SET revoked = true, family_id = NULL, child_id = NULL, device_id = NULL, revoked_at = v_now
    WHERE firebase_uid = v_device.child_auth_uid;

    INSERT INTO public.audit_logs(family_id, actor_uid, actor_role, action, target_id, details)
    VALUES (p_family_id, p_actor_uid, 'PRIMARY_PARENT', 'DEVICE_REVOKED', p_device_id::text,
            'Revoked child device and invalidated access.');

    RETURN jsonb_build_object('revoked', true, 'deviceId', p_device_id);
END;
$$;

CREATE OR REPLACE FUNCTION public.update_device_policy_tx(
    p_actor_uid text,
    p_family_id uuid,
    p_child_id uuid,
    p_daily_limit_minutes integer,
    p_warning_threshold_minutes integer,
    p_study_start_minute integer,
    p_study_end_minute integer,
    p_bedtime_start_minute integer,
    p_bedtime_end_minute integer,
    p_app_restrictions jsonb
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_caller public.users%ROWTYPE;
    v_child public.children%ROWTYPE;
    v_item jsonb;
BEGIN
    SELECT * INTO v_caller FROM public.users WHERE firebase_uid = p_actor_uid;
    IF NOT FOUND OR v_caller.revoked OR v_caller.family_id <> p_family_id
       OR v_caller.role NOT IN ('PRIMARY_PARENT', 'CO_PARENT') THEN
        RAISE EXCEPTION 'FORBIDDEN_PARENTS_ONLY' USING ERRCODE = '42501';
    END IF;

    SELECT * INTO v_child FROM public.children WHERE id = p_child_id;
    IF NOT FOUND OR v_child.family_id <> p_family_id THEN
        RAISE EXCEPTION 'CHILD_NOT_FOUND' USING ERRCODE = 'P0002';
    END IF;

    INSERT INTO public.screen_time_policies(
        child_id, family_id, daily_limit_minutes, warning_threshold_minutes,
        study_start_minute, study_end_minute, bedtime_start_minute, bedtime_end_minute,
        updated_by_uid, updated_at
    )
    VALUES (
        p_child_id, p_family_id, p_daily_limit_minutes, p_warning_threshold_minutes,
        p_study_start_minute, p_study_end_minute, p_bedtime_start_minute, p_bedtime_end_minute,
        p_actor_uid, now()
    )
    ON CONFLICT (child_id) DO UPDATE
    SET daily_limit_minutes = EXCLUDED.daily_limit_minutes,
        warning_threshold_minutes = EXCLUDED.warning_threshold_minutes,
        study_start_minute = EXCLUDED.study_start_minute,
        study_end_minute = EXCLUDED.study_end_minute,
        bedtime_start_minute = EXCLUDED.bedtime_start_minute,
        bedtime_end_minute = EXCLUDED.bedtime_end_minute,
        updated_by_uid = EXCLUDED.updated_by_uid,
        updated_at = now();

    IF p_app_restrictions IS NOT NULL AND jsonb_typeof(p_app_restrictions) = 'array' THEN
        FOR v_item IN SELECT * FROM jsonb_array_elements(p_app_restrictions)
        LOOP
            INSERT INTO public.app_restrictions(
                family_id, child_id, package_name, allowed, daily_limit_minutes, schedule_label, updated_by_uid
            )
            VALUES (
                p_family_id,
                p_child_id,
                btrim(v_item ->> 'packageName'),
                coalesce((v_item ->> 'allowed')::boolean, true),
                NULLIF(v_item ->> 'dailyLimitMinutes', '')::integer,
                NULLIF(btrim(v_item ->> 'scheduleLabel'), ''),
                p_actor_uid
            )
            ON CONFLICT (child_id, package_name) DO UPDATE
            SET allowed = EXCLUDED.allowed,
                daily_limit_minutes = EXCLUDED.daily_limit_minutes,
                schedule_label = EXCLUDED.schedule_label,
                updated_by_uid = EXCLUDED.updated_by_uid,
                updated_at = now();
        END LOOP;
    END IF;

    INSERT INTO public.audit_logs(family_id, actor_uid, actor_role, action, target_id, details)
    VALUES (p_family_id, p_actor_uid, v_caller.role, 'DEVICE_POLICY_UPDATED', p_child_id::text,
            format('Updated screen time limit (%s min/day) and restrictions.', p_daily_limit_minutes));

    RETURN jsonb_build_object('updated', true, 'childId', p_child_id);
END;
$$;

CREATE OR REPLACE FUNCTION public.record_device_heartbeat_tx(
    p_actor_uid text,
    p_battery_percent integer,
    p_fcm_token text,
    p_app_version text,
    p_is_device_owner boolean
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device public.devices%ROWTYPE;
    v_now timestamptz := now();
BEGIN
    SELECT * INTO v_device FROM public.devices WHERE child_auth_uid = p_actor_uid FOR UPDATE;
    IF NOT FOUND OR v_device.revoked_at IS NOT NULL THEN
        RAISE EXCEPTION 'DEVICE_NOT_ENROLLED_OR_REVOKED' USING ERRCODE = '42501';
    END IF;

    UPDATE public.devices
    SET online = true,
        last_seen_at = v_now,
        battery_percent = coalesce(p_battery_percent, battery_percent),
        fcm_token = coalesce(NULLIF(p_fcm_token, ''), fcm_token),
        app_version = coalesce(NULLIF(p_app_version, ''), app_version),
        is_device_owner = coalesce(p_is_device_owner, is_device_owner),
        enrollment_mode = CASE WHEN coalesce(p_is_device_owner, is_device_owner)
            THEN 'ADVANCED_SUPERVISION' ELSE 'STANDARD_SUPERVISION' END
    WHERE id = v_device.id;

    RETURN jsonb_build_object(
        'ok', true,
        'deviceId', v_device.id,
        'serverTimeEpochMs', (extract(epoch FROM v_now) * 1000)::bigint
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.submit_device_activity_tx(
    p_actor_uid text,
    p_date_key text,
    p_entries jsonb
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device public.devices%ROWTYPE;
    v_entry jsonb;
    v_count integer := 0;
BEGIN
    SELECT * INTO v_device FROM public.devices WHERE child_auth_uid = p_actor_uid;
    IF NOT FOUND OR v_device.revoked_at IS NOT NULL THEN
        RAISE EXCEPTION 'DEVICE_NOT_ENROLLED_OR_REVOKED' USING ERRCODE = '42501';
    END IF;

    IF p_entries IS NULL OR jsonb_typeof(p_entries) <> 'array' THEN
        RAISE EXCEPTION 'INVALID_ENTRIES' USING ERRCODE = '22023';
    END IF;

    FOR v_entry IN SELECT * FROM jsonb_array_elements(p_entries)
    LOOP
        v_count := v_count + 1;
        IF v_count > 150 THEN
            EXIT;
        END IF;
        INSERT INTO public.app_usage(
            family_id, device_id, child_id, package_name, app_label, date_key, foreground_millis, recorded_at
        )
        VALUES (
            v_device.family_id,
            v_device.id,
            v_device.child_id,
            btrim(v_entry ->> 'packageName'),
            left(coalesce(btrim(v_entry ->> 'appLabel'), ''), 80),
            p_date_key,
            LEAST(GREATEST(coalesce((v_entry ->> 'foregroundMillis')::bigint, 0), 0), 86400000),
            now()
        )
        ON CONFLICT (device_id, package_name, date_key) DO UPDATE
        SET app_label = EXCLUDED.app_label,
            foreground_millis = EXCLUDED.foreground_millis,
            recorded_at = now();
    END LOOP;

    RETURN jsonb_build_object('accepted', v_count, 'deviceId', v_device.id);
END;
$$;

-- Restrict execution of all privileged SECURITY DEFINER RPCs to service_role only.
REVOKE EXECUTE ON FUNCTION public.check_rate_limit_tx(text, integer, integer) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.create_family_tx(text, text, text, text) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.create_pairing_session_tx(text, uuid, text, text, integer) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.consume_pairing_token_tx(text, uuid, uuid, text, text, text, text, integer, text, boolean) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.invite_co_parent_tx(text, uuid, text) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.accept_co_parent_invite_tx(text, text, uuid) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.authorize_co_parent_tx(text, uuid, uuid, text) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.revoke_co_parent_invite_tx(text, uuid, uuid) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.remove_co_parent_tx(text, uuid) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.revoke_device_tx(text, uuid, uuid) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.update_device_policy_tx(text, uuid, uuid, integer, integer, integer, integer, integer, integer, jsonb) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.record_device_heartbeat_tx(text, integer, text, text, boolean) FROM PUBLIC, anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.submit_device_activity_tx(text, text, jsonb) FROM PUBLIC, anon, authenticated;
