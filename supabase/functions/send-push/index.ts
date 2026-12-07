// Supabase Edge Function: send-push
// Sends high-priority Firebase Cloud Messaging (FCM) notifications to recipient devices
// stored in public.user_devices so messages, alerts, and incoming voice/video calls show
// heads-up popups with tone + vibration even when LoyalChat is completely closed/terminated.
//
// - For "message" & "notification" events: sends a HYBRID notification + data payload bound to
//   LoyalChat's high-importance channels so Google Play Services renders the heads-up banner
//   immediately even when the app process is killed or restricted by OEM battery managers.
// - For "call_invite" & "call_cancel" events: sends a high-priority data-only payload with
//   directBootOk so LoyalChatFirebaseMessagingService launches CallStyle + full-screen UI.
//
// Required server-side secrets:
//   SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, FIREBASE_SERVICE_ACCOUNT_JSON
// Deploy command:
//   supabase functions deploy send-push --no-verify-jwt --project-ref feplvsxgwhtmurvhlecu

import { createClient } from "npm:@supabase/supabase-js@2.49.1";
import { initializeApp, cert, getApps } from "npm:firebase-admin@13.0.1/app";
import { getAuth } from "npm:firebase-admin@13.0.1/auth";
import { getMessaging, type MulticastMessage } from "npm:firebase-admin@13.0.1/messaging";

const TRUSTED_FIREBASE_PROJECT_ID = "gen-lang-client-0598048525";
const CHANNEL_MESSAGES = "loyalchat_messages_v2";
const CHANNEL_NOTIFICATIONS = "loyalchat_notifications_v2";

function ensureFirebaseAdmin() {
  if (getApps().length === 0) {
    const rawServiceAccount = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON");
    if (!rawServiceAccount) {
      throw new Error("Missing FIREBASE_SERVICE_ACCOUNT_JSON server secret.");
    }
    initializeApp({ credential: cert(JSON.parse(rawServiceAccount)) });
  }
}

Deno.serve(async (req: Request) => {
  if (req.method === "GET") {
    const hasFirebaseSecret = Boolean(Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON"));
    return Response.json({
      ok: hasFirebaseSecret,
      service: "send-push",
      firebase_configured: hasFirebaseSecret,
    });
  }

  if (req.method !== "POST") {
    return Response.json({ error: "Method not allowed" }, { status: 405 });
  }

  try {
    const authHeader = req.headers.get("Authorization") ?? "";
    const idToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
    if (!idToken) {
      return Response.json({ error: "Unauthorized" }, { status: 401 });
    }

    ensureFirebaseAdmin();
    const decoded = await getAuth().verifyIdToken(idToken, true);
    if (decoded.aud !== TRUSTED_FIREBASE_PROJECT_ID) {
      return Response.json({ error: "Untrusted project" }, { status: 403 });
    }

    const body = await req.json();
    const recipientIds: string[] = Array.isArray(body?.recipient_ids)
      ? body.recipient_ids.filter((id: unknown): id is string => typeof id === "string" && id.length > 0)
      : [];
    const rawData: Record<string, unknown> = body?.data && typeof body.data === "object" ? body.data : {};
    const allowSelf = body?.allow_self === true;
    const ttlSeconds = typeof body?.ttl_seconds === "number"
      ? Math.max(10, Math.min(86400, Math.floor(body.ttl_seconds)))
      : 3600;

    if (recipientIds.length === 0) {
      return Response.json({ sent: 0, reason: "no_recipients" });
    }

    const data: Record<string, string> = {};
    for (const [k, v] of Object.entries(rawData)) {
      if (v !== null && v !== undefined) {
        data[k] = String(v);
      }
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
    const adminDb = createClient(supabaseUrl, serviceRoleKey);

    const { data: senderProfile } = await adminDb
      .from("profiles")
      .select("id")
      .eq("firebase_uid", decoded.uid)
      .maybeSingle();

    const filteredRecipients = allowSelf
      ? recipientIds
      : recipientIds.filter((id) => id !== senderProfile?.id);

    if (filteredRecipients.length === 0) {
      return Response.json({ sent: 0, reason: "only_self_filtered" });
    }

    const { data: devices, error } = await adminDb
      .from("user_devices")
      .select("id, device_token")
      .in("user_id", filteredRecipients);

    if (error) {
      return Response.json({ error: error.message }, { status: 500 });
    }

    const tokens = (devices ?? [])
      .map((d) => d.device_token)
      .filter((t): t is string => typeof t === "string" && t.length > 0);

    if (tokens.length === 0) {
      return Response.json({ sent: 0, reason: "no_registered_devices" });
    }

    const eventType = (data.type ?? "").toLowerCase();
    const isCallEvent =
      eventType === "call_invite" ||
      eventType === "call_cancel" ||
      eventType === "call_ended" ||
      eventType === "call_decline";

    const messagePayload: MulticastMessage = isCallEvent
      ? {
          tokens,
          data,
          android: {
            priority: "high",
            ttl: ttlSeconds * 1000,
            directBootOk: true,
          },
        }
      : buildHybridHeadsUpPayload(tokens, data, eventType, ttlSeconds);

    const response = await getMessaging().sendEachForMulticast(messagePayload);

    // Clean up stale/unregistered FCM tokens automatically
    const staleTokens: string[] = [];
    response.responses.forEach((res, idx) => {
      const code = res.error?.code;
      if (
        code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token"
      ) {
        staleTokens.push(tokens[idx]);
      }
    });
    if (staleTokens.length > 0) {
      await adminDb.from("user_devices").delete().in("device_token", staleTokens);
    }

    return Response.json({
      sent: response.successCount,
      failed: response.failureCount,
      device_count: tokens.length,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Push dispatch failed";
    return Response.json({ error: message }, { status: 500 });
  }
});

function buildHybridHeadsUpPayload(
  tokens: string[],
  data: Record<string, string>,
  eventType: string,
  ttlSeconds: number
): MulticastMessage {
  const isMessage = eventType === "message";
  const isGroup = data.is_group === "true";
  const title = isMessage
    ? isGroup && data.group_title
      ? `${data.group_title} • ${data.sender_name || "New message"}`
      : data.sender_name || "New Message"
    : data.title || "LoyalChat";
  const body = data.body || (isMessage ? "Sent you a message" : "You have a new notification");
  const channelId = isMessage ? CHANNEL_MESSAGES : CHANNEL_NOTIFICATIONS;
  const tag = isMessage
    ? `msg_${data.conversation_id || "general"}`
    : `notif_${data.notification_id || "general"}`;

  return {
    tokens,
    data,
    notification: {
      title,
      body,
    },
    android: {
      priority: "high",
      ttl: ttlSeconds * 1000,
      directBootOk: true,
      notification: {
        title,
        body,
        channelId,
        priority: "max",
        sound: "default",
        defaultSound: true,
        defaultVibrateTimings: true,
        visibility: "public",
        tag,
      },
    },
  };
}
