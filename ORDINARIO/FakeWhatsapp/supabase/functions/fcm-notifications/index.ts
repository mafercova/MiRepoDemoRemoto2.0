import { createClient } from "npm:@supabase/supabase-js@2.49.1";
import { GoogleAuth } from "npm:google-auth-library@9.15.1";

type MessageRecord = {
  id: string;
  conversacion_id: string;
  remitente_id: string;
  contenido: string;
};

type DatabaseWebhook = {
  type?: string;
  table?: string;
  schema?: string;
  record?: MessageRecord;
};

function constantTimeEquals(left: string, right: string): boolean {
  if (left.length !== right.length) return false;
  let difference = 0;
  for (let index = 0; index < left.length; index++) {
    difference |= left.charCodeAt(index) ^ right.charCodeAt(index);
  }
  return difference === 0;
}

Deno.serve(async (request) => {
  if (request.method !== "POST") {
    return Response.json({ error: "Method not allowed" }, { status: 405 });
  }

  const webhookSecret = Deno.env.get("DATABASE_WEBHOOK_SECRET");
  const suppliedSecret = request.headers.get("x-webhook-secret") ?? "";
  if (!webhookSecret || !constantTimeEquals(suppliedSecret, webhookSecret)) {
    return Response.json({ error: "Unauthorized" }, { status: 401 });
  }

  let event: DatabaseWebhook;
  try {
    event = await request.json();
  } catch {
    return Response.json({ error: "Invalid JSON" }, { status: 400 });
  }

  if (event.type !== "INSERT" || event.schema !== "public" || event.table !== "mensajes") {
    return Response.json({ error: "Unexpected database event" }, { status: 400 });
  }

  const message = event.record;
  if (
    !message?.id || !message.conversacion_id || !message.remitente_id ||
    typeof message.contenido !== "string"
  ) {
    return Response.json({ error: "Missing message fields" }, { status: 400 });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const serviceAccountJson = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON");
  if (!supabaseUrl || !serviceRoleKey || !serviceAccountJson) {
    console.error("Missing server configuration for push delivery");
    return Response.json({ error: "Server configuration error" }, { status: 500 });
  }

  try {
    const admin = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    // La pertenencia a la conversación determina los destinatarios; se ignora
    // cualquier destinatario que el cliente pudiera incluir en el evento.
    const { data: members, error: membersError } = await admin
      .from("conversaciones_miembros")
      .select("perfil_id")
      .eq("conversacion_id", message.conversacion_id)
      .neq("perfil_id", message.remitente_id);
    if (membersError) throw membersError;

    const recipientIds = [...new Set((members ?? []).map((member) => member.perfil_id))];
    if (recipientIds.length === 0) {
      return Response.json({ sent: 0, reason: "No recipients" });
    }

    const [{ data: sender }, { data: devices, error: devicesError }] = await Promise.all([
      admin.from("perfiles").select("nombre").eq("id", message.remitente_id).maybeSingle(),
      admin.from("dispositivos").select("perfil_id,token_push")
        .in("perfil_id", recipientIds).not("token_push", "is", null),
    ]);
    if (devicesError) throw devicesError;

    const targets = (devices ?? []).filter((device) => Boolean(device.token_push));
    if (targets.length === 0) {
      return Response.json({ sent: 0, reason: "No registered devices" });
    }

    const serviceAccount = JSON.parse(serviceAccountJson);
    const auth = new GoogleAuth({
      credentials: serviceAccount,
      scopes: ["https://www.googleapis.com/auth/firebase.messaging"],
    });
    const tokenResponse = await auth.getAccessToken();
    const accessToken = typeof tokenResponse === "string"
      ? tokenResponse
      : tokenResponse?.token;
    if (!accessToken) throw new Error("Google OAuth did not return an access token");

    const title = (sender?.nombre || "Nuevo mensaje").slice(0, 80);
    const body = message.contenido.slice(0, 240);
    let sent = 0;
    const failures: string[] = [];

    for (const device of targets) {
      const response = await fetch(
        `https://fcm.googleapis.com/v1/projects/${serviceAccount.project_id}/messages:send`,
        {
          method: "POST",
          headers: {
            "Authorization": `Bearer ${accessToken}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            message: {
              token: device.token_push,
              data: {
                title,
                body,
                conversationId: message.conversacion_id,
                messageId: message.id,
              },
              android: { priority: "HIGH", ttl: "3600s" },
            },
          }),
        },
      );

      if (response.ok) {
        sent++;
      } else {
        // No registrar tokens, cuerpos ni credenciales en los logs.
        failures.push(`FCM responded with ${response.status}`);
      }
    }

    if (failures.length > 0) {
      console.error(`${failures.length} FCM delivery attempt(s) failed`);
    }
    return Response.json({ sent, failed: failures.length });
  } catch (error) {
    console.error("Push notification delivery failed", error instanceof Error ? error.message : "unknown error");
    return Response.json({ error: "Push notification delivery failed" }, { status: 500 });
  }
});
