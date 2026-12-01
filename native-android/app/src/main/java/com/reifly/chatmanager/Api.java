package com.reifly.chatmanager;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class Api {
    // адрес сервера закодирован, чтобы не светить в интерфейсе
    private static final String BASE = new String(Base64.getDecoder().decode(
            "aHR0cHM6Ly9jaGF0LW1hbmFnZXIucmVpZmx5MjMxLndvcmtlcnMuZGV2"));

    static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build();
    static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    static String token(Context c) {
        SharedPreferences p = c.getSharedPreferences("chat", Context.MODE_PRIVATE);
        return p.getString("token", "");
    }

    static void saveToken(Context c, String value) {
        c.getSharedPreferences("chat", Context.MODE_PRIVATE).edit().putString("token", value).apply();
    }

    static void saveUsername(Context c, String value) {
        c.getSharedPreferences("chat", Context.MODE_PRIVATE).edit().putString("username", value).apply();
    }

    static String username(Context c) {
        return c.getSharedPreferences("chat", Context.MODE_PRIVATE).getString("username", "");
    }

    static void saveUserId(Context c, int id) {
        c.getSharedPreferences("chat", Context.MODE_PRIVATE).edit().putInt("userId", id).apply();
    }

    static int userId(Context c) {
        return c.getSharedPreferences("chat", Context.MODE_PRIVATE).getInt("userId", 0);
    }

    static JSONObject call(String method, String path, JSONObject body, Context c) throws Exception {
        Request.Builder r = new Request.Builder().url(BASE + "/api" + path);
        String t = c == null ? "" : token(c);
        if (!t.isEmpty()) r.header("Authorization", "Bearer " + t);
        RequestBody rb = null;
        if (body != null) rb = RequestBody.create(body.toString(), JSON);
        r.method(method, rb);
        try (Response resp = CLIENT.newCall(r.build()).execute()) {
            ResponseBody b = resp.body();
            String text = b == null ? "" : b.string();
            if (!resp.isSuccessful()) {
                String message = text;
                try { message = new JSONObject(text).optString("error", text); } catch (Exception ignored) {}
                throw new Exception(message);
            }
            if (text.trim().startsWith("[")) {
                return new JSONObject().put("array", new JSONArray(text));
            }
            return new JSONObject(text);
        }
    }

    static JSONObject get(String path, Context c) throws Exception { return call("GET", path, null, c); }
    static JSONObject post(String path, JSONObject body, Context c) throws Exception { return call("POST", path, body, c); }
}
