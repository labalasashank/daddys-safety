-- Daddy's Safety — Milestone 4 Migration (Location Safety, Geofences, SOS & Parent FCM Tokens)
-- Run in Supabase Dashboard -> SQL Editor after 001_initial_schema.sql.

CREATE TABLE IF NOT EXISTS public.location_sharing (
    device_id uuid PRIMARY KEY REFERENCES public.devices(id) ON DELETE CASCADE,
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    child_id uuid NOT NULL REFERENCES public.children(id) ON DELETE CASCADE,
    enabled boolean NOT NULL DEFAULT false,
    latitude double precision CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    longitude double precision CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180),
    accuracy_meters real CHECK (accuracy_meters IS NULL OR accuracy_meters >= 0),
    retention_days integer NOT NULL DEFAULT 7 CHECK (retention_days BETWEEN 1 AND 30),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_location_sharing_family ON public.location_sharing(family_id);

CREATE TABLE IF NOT EXISTS public.geofences (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    child_id uuid NOT NULL REFERENCES public.children(id) ON DELETE CASCADE,
    name text NOT NULL CHECK (char_length(btrim(name)) BETWEEN 1 AND 60),
    latitude double precision NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude double precision NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    radius_meters real NOT NULL CHECK (radius_meters BETWEEN 50 AND 5000),
    notify_on_enter boolean NOT NULL DEFAULT true,
    notify_on_exit boolean NOT NULL DEFAULT true,
    created_by_uid text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_geofences_family_child ON public.geofences(family_id, child_id);

CREATE TABLE IF NOT EXISTS public.emergency_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    child_id uuid NOT NULL REFERENCES public.children(id) ON DELETE CASCADE,
    device_id uuid NOT NULL REFERENCES public.devices(id) ON DELETE CASCADE,
    triggered_at timestamptz NOT NULL DEFAULT now(),
    cancelled_at timestamptz,
    latitude double precision CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    longitude double precision CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180),
    delivery_status text NOT NULL DEFAULT 'PENDING'
);

CREATE INDEX IF NOT EXISTS idx_emergency_events_family_triggered ON public.emergency_events(family_id, triggered_at DESC);

CREATE TABLE IF NOT EXISTS public.parent_fcm_tokens (
    firebase_uid text PRIMARY KEY,
    family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
    fcm_token text NOT NULL CHECK (char_length(fcm_token) > 20),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_parent_fcm_tokens_family ON public.parent_fcm_tokens(family_id);

-- RLS Policies (strict Firebase JWT issuer/audience + sibling isolation)
ALTER TABLE public.location_sharing ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.geofences ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.emergency_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.parent_fcm_tokens ENABLE ROW LEVEL SECURITY;

CREATE POLICY restrict_firebase_project_location ON public.location_sharing AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_geofences ON public.geofences AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_sos ON public.emergency_events AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());
CREATE POLICY restrict_firebase_project_parent_fcm ON public.parent_fcm_tokens AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_valid_firebase_jwt());

CREATE POLICY location_sharing_select ON public.location_sharing FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT') OR device_id = public.current_user_device_id())
    );

CREATE POLICY geofences_select ON public.geofences FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT') OR child_id = public.current_user_child_id())
    );

CREATE POLICY emergency_events_select ON public.emergency_events FOR SELECT TO authenticated
    USING (
        family_id = public.current_user_family_id()
        AND (public.current_user_role() IN ('PRIMARY_PARENT', 'CO_PARENT') OR child_id = public.current_user_child_id())
    );

CREATE POLICY parent_fcm_tokens_select_self ON public.parent_fcm_tokens FOR SELECT TO authenticated
    USING (firebase_uid = public.current_firebase_uid());

REVOKE INSERT, UPDATE, DELETE ON public.location_sharing, public.geofences, public.emergency_events, public.parent_fcm_tokens FROM anon, authenticated;
