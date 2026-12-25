import { serveAuthedPost } from "../_shared/handler.ts";
import { HttpError } from "../_shared/firebaseAuth.ts";
import { enforceRateLimit, getSupabaseAdmin } from "../_shared/supabaseAdmin.ts";
import { isValidUuid, sanitizeBoundedText } from "../_shared/security.ts";

serveAuthedPost(async (_req, claims, body) => {
  await enforceRateLimit(`econtact:${claims.uid}`, 20, 3600);
  const admin = getSupabaseAdmin();
  const { data: user } = await admin
    .from("users")
    .select("family_id, role, revoked")
    .eq("firebase_uid", claims.uid)
    .maybeSingle();

  if (!user || user.revoked || !user.family_id || (user.role !== "PRIMARY_PARENT" && user.role !== "CO_PARENT")) {
    throw new HttpError(403, "Only authorized parents can manage emergency contacts.");
  }
  const familyId = String(user.family_id);

  if (body.deleteId !== undefined) {
    if (!isValidUuid(body.deleteId)) throw new HttpError(400, "Invalid contact ID.");
    const { error } = await admin
      .from("emergency_contacts")
      .delete()
      .eq("id", body.deleteId)
      .eq("family_id", familyId);
    if (error) throw new Error(error.message);
    return { ok: true };
  }

  const name = sanitizeBoundedText(body.name, 60, "");
  const phone = sanitizeBoundedText(body.phone, 24, "");
  const relationship = sanitizeBoundedText(body.relationship, 40, "");
  if (!name || phone.replace(/[^0-9+]/g, "").length < 3) {
    throw new HttpError(400, "Provide a contact name and valid phone number.");
  }

  const { data, error } = await admin
    .from("emergency_contacts")
    .insert({ family_id: familyId, name, phone, relationship })
    .select("id")
    .single();
  if (error) throw new Error(error.message);
  return { contactId: data.id };
});
