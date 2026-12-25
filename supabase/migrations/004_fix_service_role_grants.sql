-- Daddy's Safety — Fix Missing service_role EXECUTE Grants on RPC Functions
-- Root cause of "Rate limit check failed.":
--   001_initial_schema.sql ran REVOKE EXECUTE ... FROM PUBLIC, anon, authenticated;
--   which also removed PUBLIC's inherited EXECUTE grant from service_role!
-- Run this entire file once in Supabase Dashboard -> SQL Editor.

GRANT USAGE ON SCHEMA public TO service_role, authenticated;

-- Re-grant EXECUTE on all 13 privileged SECURITY DEFINER RPCs strictly to service_role.
GRANT EXECUTE ON FUNCTION public.check_rate_limit_tx(text, integer, integer) TO service_role;
GRANT EXECUTE ON FUNCTION public.create_family_tx(text, text, text, text) TO service_role;
GRANT EXECUTE ON FUNCTION public.create_pairing_session_tx(text, uuid, text, text, integer) TO service_role;
GRANT EXECUTE ON FUNCTION public.consume_pairing_token_tx(text, uuid, uuid, text, text, text, text, integer, text, boolean) TO service_role;
GRANT EXECUTE ON FUNCTION public.invite_co_parent_tx(text, uuid, text) TO service_role;
GRANT EXECUTE ON FUNCTION public.accept_co_parent_invite_tx(text, text, uuid) TO service_role;
GRANT EXECUTE ON FUNCTION public.authorize_co_parent_tx(text, uuid, uuid, text) TO service_role;
GRANT EXECUTE ON FUNCTION public.revoke_co_parent_invite_tx(text, uuid, uuid) TO service_role;
GRANT EXECUTE ON FUNCTION public.remove_co_parent_tx(text, uuid) TO service_role;
GRANT EXECUTE ON FUNCTION public.revoke_device_tx(text, uuid, uuid) TO service_role;
GRANT EXECUTE ON FUNCTION public.update_device_policy_tx(text, uuid, uuid, integer, integer, integer, integer, integer, integer, jsonb) TO service_role;
GRANT EXECUTE ON FUNCTION public.record_device_heartbeat_tx(text, integer, text, text, boolean) TO service_role;
GRANT EXECUTE ON FUNCTION public.submit_device_activity_tx(text, text, jsonb) TO service_role;

-- Ensure service_role has full access to all tables for Edge Functions.
GRANT ALL ON ALL TABLES IN SCHEMA public TO service_role;
GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO service_role;

-- Keep client writes and rate_limits completely locked down.
REVOKE INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public FROM anon, authenticated;
REVOKE ALL ON public.rate_limits FROM anon, authenticated;
REVOKE SELECT (token_hash) ON public.pairing_sessions FROM anon, authenticated;

-- Ensure authenticated role can SELECT via RLS policies (safe column list on pairing_sessions).
GRANT SELECT ON TABLE
    public.families,
    public.users,
    public.children,
    public.devices,
    public.co_parent_invitations,
    public.screen_time_policies,
    public.app_restrictions,
    public.app_usage,
    public.notifications,
    public.audit_logs,
    public.location_sharing,
    public.geofences,
    public.emergency_events,
    public.parent_fcm_tokens,
    public.time_requests,
    public.monitoring_sessions,
    public.device_commands
TO authenticated;

GRANT SELECT (
    id, family_id, created_by_uid, target_child_name,
    expires_at, consumed_at, consumed_by_device_id, consumed_by_auth_uid, created_at
) ON public.pairing_sessions TO authenticated;

-- Reload PostgREST schema & privilege cache immediately.
NOTIFY pgrst, 'reload schema';
