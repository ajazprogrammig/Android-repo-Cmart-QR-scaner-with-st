package com.cmart.billing.api;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public final class ApiCallHandler {

    private static final String PREFS_NAME = "cmart_login_prefs";
    private static final String KEY_LOGIN_ID = "login_id";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_TOKEN = "session_token";

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final Gson GSON = new Gson();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build();

    private ApiCallHandler() {}

    public interface JsonCallback {
        void onSuccess(JsonObject json);
        void onError(int statusCode, String message);
    }

    public static String getBaseUrl(Context ctx) {
        ServerConfig.init(ctx);
        return ServerConfig.getBaseUrlWithoutSlash(ctx);
    }

    public static void saveSession(Context ctx, long loginId, long userId, String token) {
        ServerConfig.init(ctx);
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        sp.edit()
                .putLong(KEY_LOGIN_ID, loginId)
                .putLong(KEY_USER_ID, userId)
                .putString(KEY_TOKEN, token)
                .apply();
    }

    public static void clearSession(Context ctx) {
        if (ctx == null) return;
        ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().clear().apply();
    }

    public static long getLoginId(Context ctx) {
        if (ctx == null) return -1L;
        return ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_LOGIN_ID, -1L);
    }

    public static long getUserId(Context ctx) {
        if (ctx == null) return 1L;
        return ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_USER_ID, 1L);
    }

    public static String getSessionToken(Context ctx) {
        if (ctx == null) return "";
        return ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_TOKEN, "");
    }

    public static String getLoginSessionJson(Context ctx) {
        return "{\"userid\":" + getUserId(ctx) + "}";
    }

    public static void logout(Context ctx, JsonCallback cb) {
        long loginId = getLoginId(ctx);
        String token = getSessionToken(ctx);
        HashMap<String, Object> body = new HashMap<>();
        if (loginId > 0) body.put("loginId", loginId);
        if (token != null && !token.isEmpty()) body.put("sessionToken", token);

        post(ctx, "/api/auth/logout", body, new JsonCallback() {
            @Override
            public void onSuccess(JsonObject json) {
                clearSession(ctx);
                if (cb != null) cb.onSuccess(json);
            }

            @Override
            public void onError(int statusCode, String message) {
                clearSession(ctx);
                if (cb != null) cb.onError(statusCode, message);
            }
        });
    }

    public static void sendLogoutOnClose(Context ctx) {
        if (ctx == null) return;
        long loginId = getLoginId(ctx);
        String token = getSessionToken(ctx);
        if (loginId <= 0 && (token == null || token.isEmpty())) return;

        String safeToken = token != null ? token.replace("\"", "") : "";
        String jsonBody = "{\"loginId\":" + loginId + ",\"sessionToken\":\"" + safeToken + "\"}";
        RequestBody body = RequestBody.create(JSON, jsonBody);
        Request req = new Request.Builder()
                .url(getBaseUrl(ctx) + "/api/auth/logout")
                .addHeader("X-Login-Session", getLoginSessionJson(ctx))
                .post(body)
                .build();

        CLIENT.newCall(req).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {}

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                response.close();
            }
        });
        clearSession(ctx);
    }

    public static void get(Context ctx, String path, JsonCallback cb) {
        Request req = baseRequestBuilder(ctx, path).get().build();
        execute(req, cb);
    }

    public static void post(Context ctx, String path, Map<String, Object> payload, JsonCallback cb) {
        String jsonBody = GSON.toJson(payload != null ? payload : Map.of());
        RequestBody body = RequestBody.create(JSON, jsonBody);
        Request req = baseRequestBuilder(ctx, path).post(body).build();
        execute(req, cb);
    }

    private static Request.Builder baseRequestBuilder(Context ctx, String path) {
        String normalized = path.startsWith("/") ? path : "/" + path;
        Request.Builder builder = new Request.Builder()
                .url(getBaseUrl(ctx) + normalized)
                .addHeader("X-Login-Session", getLoginSessionJson(ctx));
        String token = getSessionToken(ctx);
        if (token != null && !token.isEmpty()) {
            builder.addHeader("Authorization", "Bearer " + token);
        }
        return builder;
    }

    private static void execute(Request req, JsonCallback cb) {
        CLIENT.newCall(req).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                MAIN_HANDLER.post(() -> {
                    if (cb != null) cb.onError(-1, "Network error: " + e.getMessage());
                });
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                int code = response.code();
                String raw = response.body() != null ? response.body().string() : "";
                MAIN_HANDLER.post(() -> {
                    if (cb == null) return;
                    if (!response.isSuccessful()) {
                        cb.onError(code, extractMessage(raw, "Request failed (" + code + ")"));
                        return;
                    }
                    try {
                        JsonObject obj = raw.trim().startsWith("{")
                                ? JsonParser.parseString(raw).getAsJsonObject()
                                : new JsonObject();
                        obj.addProperty("_raw", raw);
                        cb.onSuccess(obj);
                    } catch (Exception ex) {
                        cb.onError(code, "Invalid JSON response");
                    }
                });
            }
        });
    }

    private static String extractMessage(String raw, String fallback) {
        if (raw == null || raw.trim().isEmpty()) return fallback;
        try {
            if (raw.trim().startsWith("{")) {
                JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
                if (obj.has("message") && !obj.get("message").isJsonNull()) {
                    return obj.get("message").getAsString();
                }
                if (obj.has("error") && !obj.get("error").isJsonNull()) {
                    return obj.get("error").getAsString();
                }
            }
        } catch (Exception ignored) {}
        return raw.trim();
    }
}