// Supabase Edge Function: set-firebase-role
// Assigns the required `role: "authenticated"` custom claim on a verified Firebase user
// so Supabase Third-Party Auth accepts Firebase ID tokens for RLS-protected requests.
//
// Required server-side secret (set via `supabase secrets set`):
//   FIREBASE_SERVICE_ACCOUNT_JSON=<raw service account JSON>
// Never expose this secret in frontend / Android code.

import { initializeApp, cert, getApps } from "npm:firebase-admin@13.0.1/app";
import { getAuth } from "npm:firebase-admin@13.0.1/auth";

const TRUSTED_FIREBASE_PROJECT_ID = "gen-lang-client-0598048525";

function getFirebaseAdminAuth() {
  if (getApps().length === 0) {
    const rawServiceAccount = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON");
    if (!rawServiceAccount) {
      throw new Error("Missing FIREBASE_SERVICE_ACCOUNT_JSON server secret.");
    }
    const serviceAccount = JSON.parse(rawServiceAccount);
    initializeApp({ credential: cert(serviceAccount) });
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
      return Response.json({ error: "Missing Firebase Bearer token" }, { status: 401 });
    }

    const adminAuth = getFirebaseAdminAuth();
    const decoded = await adminAuth.verifyIdToken(idToken, true);

    if (decoded.aud !== TRUSTED_FIREBASE_PROJECT_ID) {
      return Response.json({ error: "Untrusted Firebase project" }, { status: 403 });
    }

    // Preserve safe existing claims while enforcing role = "authenticated" strictly server-side.
    const userRecord = await adminAuth.getUser(decoded.uid);
    const existingClaims = userRecord.customClaims ?? {};
    if (existingClaims.role !== "authenticated") {
      await adminAuth.setCustomUserClaims(decoded.uid, {
        ...existingClaims,
        role: "authenticated",
      });
    }

    return Response.json({
      ok: true,
      uid: decoded.uid,
      role: "authenticated",
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Failed to verify Firebase token";
    return Response.json({ error: message }, { status: 401 });
  }
});
