import { serveAuthedPost } from "../_shared/handler.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";

/**
 * Single secure, role-scoped state loader for Daddy's Safety Parent & Kids apps.
 * Verifies Firebase RS256 ID tokens via Google JWKS (Spark Free compatible).
 */
serveAuthedPost(async (_req, claims, _body) => {
  await enforceRateLimit(`state:${claims.uid}`, 60, 60);

  const admin = getSupabaseAdmin();
  const { data: userRow } = await admin
    .from("users")
    .select("firebase_uid, family_id, email, display_name, role, child_id, device_id, revoked, co_parent_authorized_by_uid, created_at")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  // Check if this user has a pending invitation addressed to their email even before joining a family.
  const myPendingInvitesRes = claims.email
    ? await admin
        .from("co_parent_invitations")
        .select("id, family_id, email, status, accepted_by_uid, created_at, expires_at")
        .eq("email", claims.email.toLowerCase())
        .in("status", ["PENDING", "AWAITING_AUTHORIZATION"])
        .order("created_at", { ascending: false })
        .limit(10)
    : { data: [] };

  if (!userRow || userRow.revoked || !userRow.family_id) {
    return {
      userAccount: userRow && !userRow.revoked ? userRow : null,
      family: null,
      children: [],
      devices: [],
      auditLogs: [],
      coParentInvitations: myPendingInvitesRes.data ?? [],
      screenTimePolicies: [],
      appRestrictions: [],
      appUsage: [],
      locationSharing: [],
      locationHistory: [],
      geofences: [],
      notifications: [],
      emergencyEvents: [],
      emergencyContacts: [],
      notificationPreferences: null,
      timeRequests: [],
      monitoringSessions: [],
      deviceCommands: [],
      digitalSafetyPolicies: [],
      webFilterRules: [],
    };
  }

  const familyId = String(userRow.family_id);
  const role = String(userRow.role);
  const isParent = role === "PRIMARY_PARENT" || role === "CO_PARENT";
  const isPrimaryParent = role === "PRIMARY_PARENT";
  const selfChildId = userRow.child_id ? String(userRow.child_id) : null;
  const selfDeviceId = userRow.device_id ? String(userRow.device_id) : null;

  const { data: familyRow } = await admin
    .from("families")
    .select("id, name, primary_parent_uid, co_parent_uid, created_at")
    .eq("id", familyId)
    .maybeSingle();

  if (!familyRow) {
    return { userAccount: userRow, family: null, children: [], devices: [], auditLogs: [] };
  }

  const childrenQ = admin
    .from("children")
    .select("id, family_id, display_name, age_group, enrollment_mode, active")
    .eq("family_id", familyId);
  const devicesQ = admin
    .from("devices")
    .select("id, family_id, child_id, device_name, manufacturer, model, android_api_level, app_version, enrollment_mode, is_device_owner, battery_percent, online, last_seen_at, revoked_at")
    .eq("family_id", familyId);
  const policiesQ = admin
    .from("screen_time_policies")
    .select("child_id, family_id, daily_limit_minutes, warning_threshold_minutes, study_start_minute, study_end_minute, bedtime_start_minute, bedtime_end_minute, break_interval_minutes, break_duration_minutes, paused_until, override_active, updated_by_uid, updated_at")
    .eq("family_id", familyId);
  const restrictionsQ = admin
    .from("app_restrictions")
    .select("id, family_id, child_id, package_name, allowed, daily_limit_minutes, schedule_label, category")
    .eq("family_id", familyId);
  const usageQ = admin
    .from("app_usage")
    .select("id, device_id, child_id, package_name, app_label, date_key, foreground_millis")
    .eq("family_id", familyId)
    .order("date_key", { ascending: false })
    .order("foreground_millis", { ascending: false })
    .limit(250);
  const locQ = admin
    .from("location_sharing")
    .select("device_id, family_id, child_id, enabled, latitude, longitude, accuracy_meters, retention_days, updated_at")
    .eq("family_id", familyId);
  const locHistQ = admin
    .from("location_history")
    .select("id, family_id, child_id, device_id, latitude, longitude, accuracy_meters, recorded_at")
    .eq("family_id", familyId)
    .order("recorded_at", { ascending: false })
    .limit(100);
  const geoQ = admin
    .from("geofences")
    .select("id, family_id, child_id, name, latitude, longitude, radius_meters, place_type, notify_on_enter, notify_on_exit")
    .eq("family_id", familyId);
  const notifQ = admin
    .from("notifications")
    .select("id, family_id, child_id, category, title, body, priority, created_at, read")
    .eq("family_id", familyId)
    .order("created_at", { ascending: false })
    .limit(60);
  const sosQ = admin
    .from("emergency_events")
    .select("id, family_id, child_id, device_id, triggered_at, cancelled_at, latitude, longitude, delivery_status")
    .eq("family_id", familyId)
    .order("triggered_at", { ascending: false })
    .limit(25);
  const contactsQ = admin
    .from("emergency_contacts")
    .select("id, family_id, name, phone, relationship")
    .eq("family_id", familyId)
    .order("created_at", { ascending: true });
  const reqQ = admin
    .from("time_requests")
    .select("id, family_id, child_id, device_id, requested_minutes, reason, status, created_at")
    .eq("family_id", familyId)
    .order("created_at", { ascending: false })
    .limit(30);
  const sessionsQ = admin
    .from("monitoring_sessions")
    .select("id, family_id, child_id, device_id, requested_by_uid, type, state, requested_at, ended_at")
    .eq("family_id", familyId)
    .order("requested_at", { ascending: false })
    .limit(30);
  const commandsQ = admin
    .from("device_commands")
    .select("id, family_id, device_id, command, status, issued_by_uid, created_at, executed_at")
    .eq("family_id", familyId)
    .order("created_at", { ascending: false })
    .limit(20);
  const digitalQ = admin
    .from("digital_safety_policies")
    .select("id, family_id, child_id, platform_key, enabled, safe_browsing_mode, daily_limit_minutes, notes, updated_at")
    .eq("family_id", familyId);
  const webRulesQ = admin
    .from("web_filter_rules")
    .select("id, family_id, child_id, domain, action, created_at")
    .eq("family_id", familyId)
    .order("domain", { ascending: true });

  // Enforce sibling isolation for child accounts.
  if (!isParent) {
    if (selfChildId) {
      childrenQ.eq("id", selfChildId);
      policiesQ.eq("child_id", selfChildId);
      restrictionsQ.eq("child_id", selfChildId);
      geoQ.eq("child_id", selfChildId);
      notifQ.eq("child_id", selfChildId);
      sosQ.eq("child_id", selfChildId);
      reqQ.eq("child_id", selfChildId);
      sessionsQ.eq("child_id", selfChildId);
      digitalQ.eq("child_id", selfChildId);
      webRulesQ.eq("child_id", selfChildId);
    }
    if (selfDeviceId) {
      devicesQ.eq("id", selfDeviceId);
      usageQ.eq("device_id", selfDeviceId);
      locQ.eq("device_id", selfDeviceId);
      locHistQ.eq("device_id", selfDeviceId);
      commandsQ.eq("device_id", selfDeviceId).eq("status", "PENDING");
    }
  }

  const auditPromise = isParent
    ? admin
        .from("audit_logs")
        .select("id, family_id, actor_uid, actor_role, action, target_id, details, created_at")
        .eq("family_id", familyId)
        .order("created_at", { ascending: false })
        .limit(50)
    : Promise.resolve({ data: [] });

  const invitesPromise = isPrimaryParent
    ? admin
        .from("co_parent_invitations")
        .select("id, family_id, email, status, accepted_by_uid, created_at, expires_at")
        .eq("family_id", familyId)
        .order("created_at", { ascending: false })
        .limit(20)
    : Promise.resolve({ data: myPendingInvitesRes.data ?? [] });

  const prefsPromise = isParent
    ? admin
        .from("notification_preferences")
        .select("family_id, parent_uid, sos_enabled, geofence_enabled, screen_time_enabled, device_status_enabled, requests_enabled")
        .eq("family_id", familyId)
        .eq("parent_uid", claims.uid)
        .maybeSingle()
    : Promise.resolve({ data: null });

  const [
    childrenRes,
    devicesRes,
    auditRes,
    invitesRes,
    policiesRes,
    restrictionsRes,
    usageRes,
    locRes,
    locHistRes,
    geoRes,
    notifRes,
    sosRes,
    contactsRes,
    prefsRes,
    reqRes,
    sessionsRes,
    commandsRes,
    digitalRes,
    webRulesRes,
  ] = await Promise.all([
    childrenQ,
    devicesQ,
    auditPromise,
    invitesPromise,
    policiesQ,
    restrictionsQ,
    usageQ,
    locQ,
    locHistQ,
    geoQ,
    notifQ,
    sosQ,
    contactsQ,
    prefsPromise,
    reqQ,
    sessionsQ,
    commandsQ,
    digitalQ,
    webRulesQ,
  ]);

  return {
    userAccount: userRow,
    family: familyRow,
    children: childrenRes.data ?? [],
    devices: devicesRes.data ?? [],
    auditLogs: auditRes.data ?? [],
    coParentInvitations: invitesRes.data ?? [],
    screenTimePolicies: policiesRes.data ?? [],
    appRestrictions: restrictionsRes.data ?? [],
    appUsage: usageRes.data ?? [],
    locationSharing: locRes.data ?? [],
    locationHistory: locHistRes.data ?? [],
    geofences: geoRes.data ?? [],
    notifications: notifRes.data ?? [],
    emergencyEvents: sosRes.data ?? [],
    emergencyContacts: contactsRes.data ?? [],
    notificationPreferences: prefsRes.data ?? null,
    timeRequests: reqRes.data ?? [],
    monitoringSessions: sessionsRes.data ?? [],
    deviceCommands: commandsRes.data ?? [],
    digitalSafetyPolicies: digitalRes.data ?? [],
    webFilterRules: webRulesRes.data ?? [],
  };
});
