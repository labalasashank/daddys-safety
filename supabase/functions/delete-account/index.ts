import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";

/**
 * Deletes the authenticated user's Supabase data according to their family role.
 * - PRIMARY_PARENT: deletes the entire family record (cascading child/device/usage/location/SOS data)
 *   and removes associated user profiles.
 * - CO_PARENT: detaches from the family, removes FCM token, and removes own user row.
 * - CHILD: cannot unilaterally delete supervised enrollment (parent must revoke device).
 *
 * Note: The Android client also deletes its Firebase Auth credential after this call succeeds.
 */
serveAuthedPost(async (_req, claims, _body) => {
  await enforceRateLimit(`del_acct:${claims.uid}`, 3, 3600);

  const admin = getSupabaseAdmin();
  const { data: userRow, error: userErr } = await admin
    .from("users")
    .select("firebase_uid, family_id, role")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (userErr) {
    throw new HttpError(500, "Failed to look up account.");
  }

  if (!userRow) {
    return { deleted: true, scope: "AUTH_ONLY" };
  }

  if (userRow.role === "CHILD") {
    throw new HttpError(
      403,
      "Child device enrollment must be revoked by the primary parent before account deletion."
    );
  }

  if (userRow.role === "PRIMARY_PARENT" && userRow.family_id) {
    const familyId = String(userRow.family_id);
    // Clear family references on member rows first, then delete the family (cascades all family tables).
    await admin.from("users").update({ family_id: null, revoked: true }).eq("family_id", familyId);
    const { error: famErr } = await admin.from("families").delete().eq("id", familyId);
    if (famErr) {
      throw new HttpError(500, "Failed to delete family records.");
    }
    await admin.from("users").delete().eq("firebase_uid", claims.uid);
    return { deleted: true, scope: "FAMILY_AND_PRIMARY_PARENT" };
  }

  if (userRow.role === "CO_PARENT" && userRow.family_id) {
    const familyId = String(userRow.family_id);
    await admin.from("families").update({ co_parent_uid: null }).eq("id", familyId);
    await admin.from("parent_fcm_tokens").delete().eq("firebase_uid", claims.uid);
    await admin.from("audit_logs").insert({
      family_id: familyId,
      actor_uid: claims.uid,
      actor_role: "CO_PARENT",
      action: "CO_PARENT_ACCOUNT_DELETED",
      target_id: claims.uid,
      details: "Co-parent deleted their own account and detached from family.",
    });
    await admin.from("users").delete().eq("firebase_uid", claims.uid);
    return { deleted: true, scope: "CO_PARENT" };
  }

  await admin.from("users").delete().eq("firebase_uid", claims.uid);
  return { deleted: true, scope: "USER_PROFILE" };
});
