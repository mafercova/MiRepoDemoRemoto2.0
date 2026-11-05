package com.example.fakewhatsapp;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public final class SupabaseAuth {
    public interface Callback {
        void onSuccess(String message);

        void onError(String message);
    }

    private static final String PREFERENCES = "supabase_auth";
    private static final String USER_ID = "user_id";
    private static final String ACCESS_TOKEN = "access_token";
    private static final String REFRESH_TOKEN = "refresh_token";
    private static final String EXPIRES_AT = "expires_at";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final Context context;
    private final SharedPreferences preferences;
    private final OkHttpClient client;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public SupabaseAuth(Context context) {
        this.context = context.getApplicationContext();
        this.preferences = this.context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build();
    }

    public boolean hasSession() {
        return !preferences.getString(ACCESS_TOKEN, "").isEmpty();
    }

    public boolean hasValidSession() {
        return hasSession() && !isSessionExpired();
    }

    public void signIn(String email, String password, Callback callback) {
        requestToken("password", new JSONObjectBuilder()
                .put("email", email)
                .put("password", password)
                .build(), callback, "Inicio de sesión correcto");
    }

    public void signUp(String email, String password, Callback callback) {
        execute("auth/v1/signup", new JSONObjectBuilder()
                .put("email", email)
                .put("password", password)
                .build(), false, response -> {
            if (response.has("access_token")) {
                try {
                    saveSession(response);
                    callback.onSuccess("Registro correcto. Ya puedes usar la aplicación.");
                } catch (JSONException exception) {
                    callback.onError("La respuesta de autenticación no es válida.");
                }
            } else {
                try {
                    saveUserIdOnly(response);
                } catch (JSONException exception) {
                    callback.onError("La respuesta de registro no es válida.");
                    return;
                }
                callback.onSuccess("Registro correcto. Revisa tu correo para confirmar la cuenta.");
            }
        }, callback);
    }

    public void resetPassword(String email, Callback callback) {
        JSONObjectBuilder request = new JSONObjectBuilder().put("email", email);
        String redirectUrl = BuildConfig.SUPABASE_REDIRECT_URL.trim();
        if (!redirectUrl.isEmpty()) {
            request.put("redirect_to", redirectUrl);
        }
        execute("auth/v1/recover", request.build(), false,
                response -> callback.onSuccess("Si el correo existe, recibirás instrucciones para recuperar tu contraseña."),
                callback);
    }

    public void simulatePasswordRecovery(String email, String newPassword, Callback callback) {
        try {
            String hash = sha256(newPassword);
            preferences.edit()
                    .putString("demo_password_" + email.toLowerCase(), hash)
                    .apply();
            callback.onSuccess("Demostración: contraseña simulada actualizada para " + email + ".");
        } catch (NoSuchAlgorithmException exception) {
            callback.onError("No se pudo completar la demostración.");
        }
    }

    public void changePassword(String newPassword, Callback callback) {
        if (!hasValidSession()) {
            callback.onError("Inicia sesión antes de cambiar la contraseña.");
            return;
        }
        execute("auth/v1/user", new JSONObjectBuilder()
                        .put("password", newPassword)
                        .build(),
                true, "PUT",
                response -> callback.onSuccess("Contraseña actualizada correctamente."),
                callback);
    }

    public void signOut(Callback callback) {
        String token = preferences.getString(ACCESS_TOKEN, "");
        if (token.isEmpty()) {
            clearSession();
            callback.onSuccess("Sesión cerrada");
            return;
        }
        execute("auth/v1/logout", null, true,
                response -> {
                    clearSession();
                    callback.onSuccess("Sesión cerrada");
                },
                new Callback() {
                    @Override
                    public void onSuccess(String ignored) {
                    }

                    @Override
                    public void onError(String error) {
                        clearSession();
                        callback.onError(error);
                    }
                });
    }

    public String getAccessToken() {
        return preferences.getString(ACCESS_TOKEN, "");
    }

    public String getUserId() {
        return preferences.getString(USER_ID, "");
    }

    public boolean isSessionExpired() {
        return hasSession() && System.currentTimeMillis() >= preferences.getLong(EXPIRES_AT, 0L) - 60_000L;
    }

    public void refreshSession(Callback callback) {
        String refreshToken = preferences.getString(REFRESH_TOKEN, "");
        if (refreshToken.isEmpty()) {
            clearSession();
            callback.onError("La sesión expiró. Inicia sesión nuevamente.");
            return;
        }
        requestToken("refresh_token", new JSONObjectBuilder()
                .put("refresh_token", refreshToken)
                .build(), callback, "Sesión renovada");
    }

    private void requestToken(String grantType, JSONObject body, Callback callback, String successMessage) {
        execute("auth/v1/token?grant_type=" + grantType, body, false, response -> {
            try {
                saveSession(response);
                callback.onSuccess(successMessage);
            } catch (JSONException exception) {
                callback.onError("La respuesta de autenticación no es válida.");
            }
        }, callback);
    }

    private void execute(String path, JSONObject body, boolean authenticated,
                         ResponseHandler handler, Callback callback) {
        execute(path, body, authenticated, "POST", handler, callback);
    }

    private void execute(String path, JSONObject body, boolean authenticated, String method,
                         ResponseHandler handler, Callback callback) {
        if (authenticated && isSessionExpired()) {
            refreshSession(new Callback() {
                @Override
                public void onSuccess(String ignored) {
                    execute(path, body, true, method, handler, callback);
                }

                @Override
                public void onError(String error) {
                    callback.onError(error);
                }
            });
            return;
        }
        new Thread(() -> {
            try {
                String url = BuildConfig.SUPABASE_URL.trim();
                if (url.endsWith("/")) {
                    url = url.substring(0, url.length() - 1);
                }
                if (url.isEmpty() || BuildConfig.SUPABASE_ANON_KEY.trim().isEmpty()) {
                    throw new IOException("Configura supabase.url y supabase.anon.key en local.properties.");
                }

                Request.Builder requestBuilder = new Request.Builder()
                        .url(url + "/" + path)
                        .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                        .addHeader("Content-Type", "application/json");
                if (authenticated) {
                    requestBuilder.addHeader("Authorization",
                            "Bearer " + preferences.getString(ACCESS_TOKEN, ""));
                }
                RequestBody requestBody = body == null
                        ? RequestBody.create("", JSON)
                        : RequestBody.create(body.toString(), JSON);
                requestBuilder.method(method, requestBody);

                try (Response response = client.newCall(requestBuilder.build()).execute()) {
                    String responseBody = response.body() == null ? "" : response.body().string();
                    if (!response.isSuccessful()) {
                        throw new IOException(extractError(responseBody, response.message()));
                    }
                    JSONObject json = responseBody.isEmpty() ? new JSONObject() : new JSONObject(responseBody);
                    mainHandler.post(() -> handler.handle(json));
                }
            } catch (IOException | JSONException | IllegalArgumentException exception) {
                mainHandler.post(() -> callback.onError(exception.getMessage() == null
                        ? "No se pudo completar la solicitud." : exception.getMessage()));
            }
        }).start();
    }

    private void saveSession(JSONObject response) throws JSONException {
        String accessToken = response.getString("access_token");
        String refreshToken = response.optString("refresh_token",
                preferences.getString(REFRESH_TOKEN, ""));
        long expiresIn = response.optLong("expires_in", 3600);
        SharedPreferences.Editor editor = preferences.edit()
                .putString(ACCESS_TOKEN, accessToken)
                .putString(REFRESH_TOKEN, refreshToken)
                .putLong(EXPIRES_AT, System.currentTimeMillis() + expiresIn * 1000L);
        saveUserId(response, editor);
        editor.apply();
    }

    private void saveUserId(JSONObject response, SharedPreferences.Editor editor) throws JSONException {
        JSONObject user = response.optJSONObject("user");
        if (user != null && user.has("id")) {
            editor.putString(USER_ID, user.getString("id"));
        }
    }

    private void saveUserIdOnly(JSONObject response) throws JSONException {
        JSONObject user = response.optJSONObject("user");
        if (user != null && user.has("id")) {
            preferences.edit().putString(USER_ID, user.getString("id")).apply();
        }
    }

    private void clearSession() {
        preferences.edit().clear().apply();
    }

    private static String extractError(String body, String fallback) {
        try {
            JSONObject json = new JSONObject(body);
            String message = json.optString("msg", "");
            if (message.isEmpty()) {
                message = json.optString("message", "");
            }
            if (message.isEmpty()) {
                message = json.optString("error_description", "");
            }
            return message.isEmpty() ? fallback : message;
        } catch (JSONException ignored) {
            return fallback;
        }
    }

    private static String sha256(String value) throws NoSuchAlgorithmException {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();
        for (byte item : digest) {
            result.append(String.format("%02x", item));
        }
        return result.toString();
    }

    private interface ResponseHandler {
        void handle(JSONObject response);
    }

    private static final class JSONObjectBuilder {
        private final JSONObject object = new JSONObject();

        JSONObjectBuilder put(String key, String value) {
            try {
                object.put(key, value);
            } catch (JSONException exception) {
                throw new IllegalArgumentException("No se pudo crear la solicitud.", exception);
            }
            return this;
        }

        JSONObject build() {
            return object;
        }
    }
}
