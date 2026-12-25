-- Daddy's Safety — Master Platform Migration (M2–M7)
-- Strictly compatible with Supabase Free tier (PostgreSQL + RLS + Edge Functions).
-- Run in Supabase Dashboard → SQL Editor after migrations 001–004.

-- M3: Screen time break reminders & parent override + app restriction category
ALTER TABLE public.screen_time_policies
  ADD COLUMN IF NOT EXISTS break_interval_minutes INTEGER NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS break_duration_minutes INTEGER NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS paused_until TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS override_active BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE public.app_restrictions
  ADD COLUMN IF NOT EXISTS category TEXT NOT NULL DEFAULT 'OTHER';

-- M4: Geofence place type + location history (auto-pruned by retention_days)
ALTER TABLE public.geofences
  ADD COLUMN IF NOT EXISTS place_type TEXT NOT NULL DEFAULT 'CUSTOM'
  CHECK (place_type IN ('HOME', 'SCHOOL', 'CUSTOM'));

CREATE TABLE IF NOT EXISTS public.location_history (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  child_id UUID NOT NULL REFERENCES public.children(id) ON DELETE CASCADE,
  device_id UUID NOT NULL REFERENCES public.devices(id) ON DELETE CASCADE,
  latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
  longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
  accuracy_meters DOUBLE PRECISION,
  recorded_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_location_history_family_time
  ON public.location_history (family_id, recorded_at DESC);
ALTER TABLE public.location_history ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.location_history FROM anon, authenticated;
GRANT ALL ON public.location_history TO service_role;

-- M5: Digital safety policies & web filter rules
CREATE TABLE IF NOT EXISTS public.digital_safety_policies (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  child_id UUID NOT NULL REFERENCES public.children(id) ON DELETE CASCADE,
  platform_key TEXT NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  safe_browsing_mode TEXT NOT NULL DEFAULT 'STANDARD'
    CHECK (safe_browsing_mode IN ('OFF', 'STANDARD', 'STRICT')),
  daily_limit_minutes INTEGER,
  notes TEXT NOT NULL DEFAULT '',
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (child_id, platform_key)
);
ALTER TABLE public.digital_safety_policies ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.digital_safety_policies FROM anon, authenticated;
GRANT ALL ON public.digital_safety_policies TO service_role;

CREATE TABLE IF NOT EXISTS public.web_filter_rules (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  child_id UUID NOT NULL REFERENCES public.children(id) ON DELETE CASCADE,
  domain TEXT NOT NULL,
  action TEXT NOT NULL CHECK (action IN ('ALLOW', 'BLOCK')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (child_id, domain)
);
ALTER TABLE public.web_filter_rules ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.web_filter_rules FROM anon, authenticated;
GRANT ALL ON public.web_filter_rules TO service_role;

-- M6: Alert priorities, emergency contacts & notification preferences
ALTER TABLE public.notifications
  ADD COLUMN IF NOT EXISTS priority TEXT NOT NULL DEFAULT 'NORMAL'
  CHECK (priority IN ('CRITICAL', 'HIGH', 'NORMAL'));

CREATE TABLE IF NOT EXISTS public.emergency_contacts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  name TEXT NOT NULL,
  phone TEXT NOT NULL,
  relationship TEXT NOT NULL DEFAULT '',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE public.emergency_contacts ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.emergency_contacts FROM anon, authenticated;
GRANT ALL ON public.emergency_contacts TO service_role;

CREATE TABLE IF NOT EXISTS public.notification_preferences (
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  parent_uid TEXT NOT NULL,
  sos_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  geofence_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  screen_time_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  device_status_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  requests_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (family_id, parent_uid)
);
ALTER TABLE public.notification_preferences ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.notification_preferences FROM anon, authenticated;
GRANT ALL ON public.notification_preferences TO service_role;

-- M7: WebRTC signaling records for visible, child-approved sessions
CREATE TABLE IF NOT EXISTS public.session_signals (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  session_id UUID NOT NULL REFERENCES public.monitoring_sessions(id) ON DELETE CASCADE,
  family_id UUID NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  sender_uid TEXT NOT NULL,
  signal_type TEXT NOT NULL CHECK (signal_type IN ('OFFER', 'ANSWER', 'ICE')),
  payload_json TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_session_signals_session_time
  ON public.session_signals (session_id, created_at ASC);
ALTER TABLE public.session_signals ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.session_signals FROM anon, authenticated;
GRANT ALL ON public.session_signals TO service_role;

-- Ensure PostgREST refreshes schema cache
NOTIFY pgrst, 'reload schema';
