# Fase 10: notificaciones automáticas de mensajes

## Implementado en el repositorio

- `functions/fcm-notifications/index.ts` recibe el evento de inserción de Supabase.
- El handler exige un secreto en `x-webhook-secret`, determina destinatarios mediante
  `conversaciones_miembros` y consulta sus tokens en `dispositivos`.
- Obtiene un token OAuth de corta duración con la cuenta de servicio Google y envía un
  mensaje de datos de alta prioridad por FCM HTTP v1.
- La notificación contiene `conversationId`; Android abre ese chat al tocarla.
- `config.toml` desactiva la verificación JWT de la función porque el webhook no tiene
  un JWT de usuario. El handler autentica cada petición con el secreto compartido.

## Configuración necesaria en las consolas

1. En Firebase/Google Cloud, verifica que el proyecto sea `fakewhatsapp-36257`, que
   Cloud Messaging API esté habilitada y que la cuenta de servicio tenga el rol
   **Firebase Cloud Messaging API Admin** en ese proyecto. Descarga una clave JSON y
   guárdala de forma segura; no la agregues al repositorio ni a Android.
2. En Supabase **Project Settings > Edge Functions > Secrets**, configura:
   - `FCM_SERVICE_ACCOUNT_JSON`: contenido completo del JSON de la cuenta de servicio.
   - `DATABASE_WEBHOOK_SECRET`: una cadena aleatoria larga generada para este webhook.
   `SUPABASE_URL` y `SUPABASE_SERVICE_ROLE_KEY` deben estar disponibles como secretos
   del runtime de Supabase. El service role solo lo usa la Edge Function.
3. Vincula el CLI con el proyecto y despliega:
   `supabase link --project-ref nbpqidzphbbnliuxxqbq`
   `supabase functions deploy fcm-notifications`
4. En Supabase **Database > Webhooks**, crea un webhook de tipo **HTTP Request** para
   `public.mensajes`, evento **INSERT**, método POST. URL:
   `https://<project-ref>.supabase.co/functions/v1/fcm-notifications`
   Agrega el encabezado `x-webhook-secret` con el mismo valor de
   `DATABASE_WEBHOOK_SECRET` configurado como secreto. No envíes la clave service role
   en este encabezado.
5. Inicia sesión en dos dispositivos, confirma que el destinatario tenga `token_push`
   en `dispositivos` y envía un mensaje. Debe llegar una notificación y tocarla debe
   abrir la conversación correspondiente.

La función no envía mensajes al remitente: calcula los destinatarios con las membresías
de la conversación y descarta `remitente_id`. Los mensajes se envían como datos para que
`FirebaseMessagingService` construya la notificación con el canal existente.
