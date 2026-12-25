-- Daddy's Safety — Milestone 5 Migration (Time Requests, Visible Monitoring Sessions & Remote Lock Commands)
-- Run in Supabase Dashboard -> SQL Editor after 002_location_sos_fcm.sql.

CREATE TABLE IF NOT EXISTS public.time_requests (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    child_id uuid NOT NULL REFERENCES public.children(id) ON DELETE CASCADE,
    device_id uuid NOT NULL REFERENCES public.devices(id) ON DELETE CASCADE,
    requested_minutes integer NOT NULL CHECK (requested_minutes BETWEEN 5 AND 120),
    reason text NOT NULL DEFAULT '' CHECK (char_length(reason) <= 200),
    status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'DENIED')),
    responded_by_uid text,
    created_at timestamptz NOT NULL DEFAULT now(),
    responded_at timestamptz
);

CREATE INDEX IF NOT EXISTS idx_time_requests_family ON public.time_requests(family_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.monitoring_sessions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    child_id uuid NOT NULL REFERENCES public.children(id) ON DELETE CASCADE,
    device_id uuid NOT NULL REFERENCES public.devices(id) ON DELETE CASCADE,
    requested_by_uid text NOT NULL,
    type text NOT NULL CHECK (type IN ('SCREEN_SHARE', 'VIDEO_AUDIO_CALL')),
    state text NOT NULL CHECK (state IN ('REQUESTED', 'ACCEPTED', 'REJECTED', 'ACTIVE', 'ENDED', 'EXPIRED')),
    requested_at timestamptz NOT NULL DEFAULT now(),
    ended_at timestamptz
);

CREATE INDEX IF NOT EXISTS idx_monitoring_sessions_family ON public.monitoring_sessions(family_id, requested_at DESC);

CREATE TABLE IF NOT EXISTS public.device_commands (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    device_id uuid NOT NULL REFERENCES public.devices(id) ON DELETE CASCADE,
    issued_by_uid text NOT NULL,
    command text NOT NULL CHECK (command IN ('LOCK_NOW')),
    status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'EXECUTED', 'FAILED', 'UNSUPPORTED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    executed_at timestamptz
);

CREATE INDEX IF NOT EXISTS idx_device_commands_device ON public.device_commands(device_id, created_at DESC);

ALTER TABLE public.time_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.monitoring_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.device_commands ENABLE ROW LEVEL SECURITY;

CREATE POLICY restrict_firebase_project_time_requests ON public.time_requests AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_sessions ON public.monitoring_sessions AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_commands ON public.device_commands AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());

CREATE POLICY time_requests_select ON public.time_requests FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT') OR child_id = public.current_user_child_id())
    );

CREATE POLICY monitoring_sessions_select ON public.monitoring_sessions FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT') OR child_id = public.current_user_child_id())
    );

CREATE POLICY device_commands_select ON public.device_commands FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT') OR device_id = public.current_user_device_id())
    );

REVOKE INSERT, UPDATE, DELETE ON public.time_requests, public.monitoring_sessions, public.device_commands FROM anon, authenticated;
