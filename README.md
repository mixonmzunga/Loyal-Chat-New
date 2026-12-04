# LoyalChat

LoyalChat is a modern Android social messaging, group chat, and community news application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Firebase Authentication**, and **Supabase** (PostgreSQL, Storage, Realtime, Row Level Security, and Edge Functions).

---

## LOYALCHAT BACKEND SETUP

Follow every step below before distributing or testing live SMS OTP & multi-user Supabase sync.

### 1. Create / Verify the Firebase Project (`gen-lang-client-0598048525`)
1. Open the [Firebase Console](https://console.firebase.google.com/) and select project **`gen-lang-client-0598048525`** (matching `app/google-services.json`).
2. Confirm Android app package name **`com.aistudio.loyalchat.xmzwqk`** is registered.
3. Add your debug and release **SHA-1** and **SHA-256** signing fingerprints under **Project Settings -> Your apps -> Android** so Play Integrity / SafetyNet SMS verification succeeds on real devices.

### 2. Enable Firebase Phone Authentication & Regions (`+265`)
1. In Firebase Console go to **Authentication -> Sign-in method -> Phone** and toggle **Enable**.
2. Go to **Authentication -> Settings -> SMS region policy** and verify **Malawi (`+265`)** and any other countries you want to support are allowed.
3. *(Required on emulators / recommended for QA)* Add test phone numbers + 6-digit verification codes under **Authentication -> Sign-in method -> Phone -> Phone numbers for testing** so testers on emulators without Play Integrity can sign in immediately without SMS quota or reCAPTCHA challenges.
   - **Troubleshooting `status code: 17006` / `ERROR_OPERATION_NOT_ALLOWED`**: This error means Phone Sign-In is still disabled in Firebase Console for `gen-lang-client-0598048525` (or the target country dial code is blocked in SMS region policy).
   - **Troubleshooting `Integrity API error (-9)` / `No Recaptcha Enterprise siteKey configured`**: Emulators without an active Play Store binding fall back from Play Integrity to browser reCAPTCHA or Firebase Console **Phone numbers for testing**; ensure SHA-1 & SHA-256 fingerprints are registered in Firebase Project Settings for physical devices.

### 3. Create the Supabase Project & Apply SQL Migrations
1. Create a Supabase project in the [Supabase Dashboard](https://supabase.com/dashboard).
2. Run the SQL migrations in exact chronological order via the Supabase SQL Editor or Supabase CLI (`supabase db push`):
   1. `supabase/migrations/20261201000001_initial_schema.sql`
   2. `supabase/migrations/20261201000002_rls_policies.sql`
   3. `supabase/migrations/20261201000003_storage_and_realtime.sql`
3. *(Optional demo data)* Run `supabase/seed.sql` only in staging/dev projects if you want demo community profiles, groups, and posts. Avoid seeding demo accounts in production.

### 4. Configure Supabase Third-Party Auth for Firebase
Supabase verifies incoming Firebase ID tokens via JWKS and authenticates RLS policies (`auth.jwt() ->> 'sub'`):
1. In **Supabase Dashboard -> Authentication -> Sign In / Providers -> Third-Party Auth**, add **Firebase**.
2. Set the Firebase Project ID to **`gen-lang-client-0598048525`**.
3. Ensure Firebase tokens carry `"role": "authenticated"` (either via a Firebase Auth Blocking Function or via the included Supabase Edge Function `set-firebase-role` below) so PostgreSQL grants authenticated role permissions to PostgREST and Storage requests.

### 5. Deploy Supabase Edge Functions
Two Deno Edge Functions are included under `supabase/functions/`:
- **`set-firebase-role`** (`supabase/functions/set-firebase-role/index.ts`): Optional helper to set the custom claim `{ role: "authenticated" }` on a verified Firebase user.
- **`delete-account`** (`supabase/functions/delete-account/index.ts`): Verifies the caller's Firebase ID token (`aud == gen-lang-client-0598048525`), deletes their Storage media and `profiles` row cleanly via server-side `SUPABASE_SERVICE_ROLE_KEY`, and deletes the Firebase user via `FIREBASE_SERVICE_ACCOUNT_JSON`.

Deploy with Supabase CLI and configure server-only secrets:
```bash
supabase functions deploy set-firebase-role --no-verify-jwt
supabase functions deploy delete-account --no-verify-jwt

supabase secrets set FIREBASE_PROJECT_ID=gen-lang-client-0598048525
supabase secrets set FIREBASE_SERVICE_ACCOUNT_JSON='<paste-firebase-admin-json-here>'
```
*(Note: `SUPABASE_URL` and `SUPABASE_SERVICE_ROLE_KEY` are injected automatically inside Supabase Edge Functions — never place either `SERVICE_ROLE` key or Firebase Admin JSON in Android app secrets.)*

### 6. Configure App Secrets (AI Studio Secrets Panel / `.env`)
Configure client build variables in the **AI Studio Secrets panel** (injected via Secrets Gradle Plugin into `BuildConfig`):
- `SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co`
- `SUPABASE_PUBLISHABLE_KEY=YOUR_SUPABASE_PUBLISHABLE_KEY`
- `SUPABASE_FIREBASE_CLAIM_FUNCTION_URL=` *(Optional: `https://YOUR_PROJECT_REF.supabase.co/functions/v1/set-firebase-role` if not using a Firebase Blocking Function)*

Security note:
- **`SUPABASE_PUBLISHABLE_KEY` (`anon` / publishable key)** is designed for mobile/client apps. Security is strictly enforced server-side by PostgreSQL **Row Level Security (`RLS`)** and Storage bucket policies.
- **NEVER** put `SUPABASE_SERVICE_ROLE_KEY` or Firebase Admin SDK private keys in `.env`, `.env.example`, or Android code.

### 7. Storage Buckets & Limits
Migration `20261201000003_storage_and_realtime.sql` creates:
- **`avatars`** (public, 5 MB, JPEG/PNG/WebP)
- **`covers`** (public, 8 MB, JPEG/PNG/WebP)
- **`post-media`** (public, 50 MB, JPEG/PNG/WebP, MP4/QuickTime/WebM)
- **`group-media`** (public, 10 MB, JPEG/PNG/WebP)
- **`chat-attachments`** (**private**, 50 MB, images/video/audio/PDF — accessed via short-lived signed URLs after verifying conversation membership)

### 8. Verify Supabase Realtime Publication
Confirm in **Supabase Dashboard -> Database -> Replication (`supabase_realtime`)** that these tables are published for live updates:
- `messages`
- `message_reactions`
- `conversation_members`
- `posts`
- `post_likes`
- `comments`
- `notifications`
- `profiles`

### 9. End-to-End 2-Account Verification Checklist
1. Install on two devices/emulators (Account A and Account B, e.g., `+265999111222` and `+265888333444`).
2. Complete SMS OTP sign-up on both and set unique `@username` handles in `CompleteProfileScreen`.
3. Account A searches Account B in **Search & Discover**, opens profile, taps **Follow** -> confirm follower notification appears on Account B.
4. Account A sends a text + photo attachment + reply + reaction to Account B -> confirm live Realtime updates and read checkmarks.
5. Account A creates a group with Account B -> edit group name/description, add/promote/leave member.
6. Account A publishes a post with photo/poll -> Account B likes, saves, and replies to a comment.
7. Test Sign Out, cold app restart (session restored directly to Home), Privacy Settings (blocking hides user & prevents chat), and Delete Account in Settings.

### 10. Current Scope Note (Calls & Push Notifications)
- **Voice & Video Calls**: `ActiveCallOverlay` provides an explicit in-app UI preview and logs outgoing call entries to `public.calls`, rather than connecting live WebRTC media streams.
- **Push Notifications**: In-app notifications sync in real time from `public.notifications` while open; background FCM push delivery is not wired in this build.
