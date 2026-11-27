# Configuración de Supabase

## 1. Crear el proyecto

1. Entra a [supabase.com/dashboard](https://supabase.com/dashboard) e inicia sesión.
2. Selecciona **New project**, elige una organización, asigna un nombre y una contraseña de base de datos.
3. Espera a que termine el aprovisionamiento.
4. Abre **Project Settings > Data API** (o **API**) y copia:
   - **Project URL**.
   - **Publishable key**. En proyectos antiguos aparece como **anon public**.

La clave `publishable`/`anon public` puede usarse en la aplicación móvil. Nunca uses la clave `service_role`.

## 2. Configurar la app

Edita `local.properties` en la raíz del proyecto y completa los valores:

```properties
supabase.url=https://tu-proyecto.supabase.co
supabase.publishableKey=tu-clave-publica
```

`local.properties` está excluido de Git. Gradle expone esos valores como `BuildConfig.SUPABASE_URL` y `BuildConfig.SUPABASE_PUBLISHABLE_KEY`; `SupabaseProvider.client` crea el cliente y falla de forma explícita si falta alguna credencial.

## 3. Dependencias y red

El módulo `app` incluye los módulos de Auth, PostgREST, Realtime y Storage de `supabase-kt`, junto con el motor Ktor para Android. `AndroidManifest.xml` ya declara `android.permission.INTERNET`.

Después de guardar las credenciales, sincroniza Gradle y ejecuta la app. Para usar el cliente desde Java:

```java
SupabaseClient client = SupabaseProvider.INSTANCE.getClient();
```

## 4. Auth por correo

En el Dashboard abre **Authentication > Providers > Email** y verifica que el proveedor
esté habilitado. Si está activa la confirmación de correo, el registro mostrará un
mensaje para revisar el email antes de iniciar sesión.

En **Authentication > URL Configuration** configura la URL de redirección que usarás
para el enlace de recuperación. Para pruebas puedes usar la URL de desarrollo que
indique tu configuración de Android; para producción usa una URL HTTPS propia.

La app usa `signUpWith(Email)`, `signInWith(Email)`,
`resetPasswordForEmail` y `signOut`. El SDK guarda la sesión, expone el estado mediante
`sessionStatus` y renueva automáticamente el JWT. No guardes ni imprimas el access token
manualmente.

## 5. Realtime para mensajes

En Supabase abre **Database > Publications > supabase_realtime** y agrega la tabla
`public.mensajes` a la publicación. La app se suscribe a los eventos `INSERT` de esa
tabla y recarga el chat y la vista de conversaciones cuando llega un mensaje nuevo.

Para probarlo:

1. Instala la app en dos dispositivos o emuladores con usuarios distintos.
2. Inicia sesión en ambos, crea o abre la misma conversación y selecciona el chat.
3. Envía un mensaje desde un dispositivo; debe aparecer en el otro sin cerrar la pantalla.

Las políticas RLS deben permitir que cada usuario lea las conversaciones/mensajes donde
participa y que inserte mensajes como su propio `remitente_id`. Realtime no sustituye
esas políticas.

## 6. Estados, última conexión y escritura

Ejecuta `supabase/migrations/20261111180000_message_states.sql` en **SQL Editor**.
La migración agrega `recibido_en` y `leido_en` a `mensajes`, `ultimo_acceso` a
`dispositivos`, la tabla `escribiendo`, políticas RLS para miembros y la publicación
Realtime de mensajes.

La aplicación muestra `✓` cuando el mensaje fue enviado, `✓✓` cuando fue recibido y
`✓✓` azul cuando fue leído. Al abrir una conversación se marcan los mensajes entrantes
como recibidos y leídos. El indicador `escribiendo…` usa Broadcast Realtime y no guarda
el contenido del texto.

Para validar la fase con dos usuarios:

1. Ejecuta la migración. Sus políticas RLS permiten que los miembros de una
   conversación lean mensajes, inserten los propios y actualicen estados.
2. Abre la misma conversación en dos dispositivos y envía un mensaje: debe verse `✓`
   primero y `✓✓` cuando el otro dispositivo lo reciba.
3. Abre la conversación en el segundo dispositivo: el remitente debe ver `✓✓` azul.
4. Escribe sin enviar en uno de los dispositivos: el otro debe mostrar `escribiendo…`.

## 7. Firebase Cloud Messaging

1. Entra a [Firebase Console](https://console.firebase.google.com), crea un proyecto
   y selecciona **Agregar aplicación > Android**.
2. Usa el identificador de esta app:
   `com.example.fakewhatsapp`.
3. Descarga `google-services.json` y colócalo en:
   `app/google-services.json`.
4. Sincroniza Gradle y genera la aplicación. La app crea el canal `messages`, solicita
   permiso de notificaciones en Android 13 o posterior y obtiene el token FCM.
5. El token se guarda en `public.dispositivos.token_push`, asociado a `perfil_id` y
   al nombre del dispositivo. También se actualiza `ultimo_acceso`.

`FirebaseMessagingService` procesa mensajes de datos con los campos `title` y `body`,
crea una notificación y abre `MainActivity` al tocarla. Para enviar una prueba, usa
Firebase Console > **Messaging > Nueva campaña**, o envía un mensaje de datos desde
un servidor seguro. Nunca pongas credenciales de servidor FCM dentro de la aplicación.
