// Supabase Edge Function: delete-account
// Handles deliberate account deactivation/anonymization & user storage cleanup.
// Required server-side secrets:
//   SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, FIREBASE_SERVICE_ACCOUNT_JSON

import { createClient } from "npm:@supabase/supabase-js@2.49.1";
import { initializeApp, cert, getApps } from "npm:firebase-admin@13.0.1/app";
import { getAuth } from "npm:firebase-admin@13.0.1/auth";

const TRUSTED_FIREBASE_PROJECT_ID = "gen-lang-client-0598048525";

function getFirebaseAdminAuth() {
  if (getApps().length === 0) {
    const rawServiceAccount = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON");
    if (!rawServiceAccount) {
      throw new Error("Missing FIREBASE_SERVICE_ACCOUNT_JSON server secret.");
    }
    initializeApp({ credential: cert(JSON.parse(rawServiceAccount)) });
  }
  return getAuth();
}

Deno.serve(async (req: Request) => {
  if (req.method !== "POST") {
    return Response.json({ error: "Method not allowed" }, { status: 405 });
  }

  try {
    const authHeader = req.headers.get("Authorization") ?? "";
    const idToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
    if (!idToken) {
      return Response.json({ error: "Unauthorized" }, { status: 401 });
    }

    const adminAuth = getFirebaseAdminAuth();
    const decoded = await adminAuth.verifyIdToken(idToken, true);
    if (decoded.aud !== TRUSTED_FIREBASE_PROJECT_ID) {
      return Response.json({ error: "Untrusted project" }, { status: 403 });
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
    const adminDb = createClient(supabaseUrl, serviceRoleKey);

    const { data: profile } = await adminDb
      .from("profiles")
      .select("id")
      .eq("firebase_uid", decoded.uid)
      .maybeSingle();

    if (profile?.id) {
      // Remove device tokens and deactivate profile while preserving referential integrity
      await adminDb.from("user_devices").delete().eq("user_id", profile.id);
      await adminDb
        .from("profiles")
        .update({
          is_active: false,
          is_online: false,
          full_name: "Deleted User",
          username: null,
          bio: "",
          avatar_url: null,
          cover_image_url: null,
          phone_number: `deleted_${profile.id}`,
        })
        .eq("id", profile.id);
    }

    await adminAuth.revokeRefreshTokens(decoded.uid);

    return Response.json({ ok: true, deactivated: true });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Account deletion failed";
    return Response.json({ error: message }, { status: 400 });
  }
});
