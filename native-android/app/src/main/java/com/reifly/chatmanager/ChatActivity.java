package com.reifly.chatmanager;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import okhttp3.Request;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

public class ChatActivity extends Activity {
    private static final int PICK_MEDIA = 12;
    private static final int PICK_VIDEO = 13;
    private static final int PICK_CIRCLE = 14;
    private static final int ADD_STICKER = 15;
    private int chatId;
    private final List<JSONObject> messages = new ArrayList<>();
    private MessageAdapter adapter;
    private WebSocket ws;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_chat);
        chatId = getIntent().getIntExtra("chatId", 0);
        String name = getIntent().getStringExtra("chatName");
        ((TextView) findViewById(R.id.chatTitle)).setText(name == null ? "Чат" : name);
        TextView av = findViewById(R.id.chatAvatar);
        av.setText(name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());

        ListView list = findViewById(R.id.messageListView);
        adapter = new MessageAdapter(this, messages, Api.userId(this));
        list.setAdapter(adapter);
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            JSONObject m = messages.get(pos);
            final int mid = m.optInt("id");
            boolean mine = m.optInt("user_id") == Api.userId(this);
            CharSequence[] opts = mine
                    ? new CharSequence[]{"Копировать", "Реакция", "Изменить", "Удалить"}
                    : new CharSequence[]{"Копировать", "Реакция"};
            Sheet.show(this, "Сообщение", opts, (d, which) -> {
                if (which == 0) {
                    android.content.ClipboardManager cb = (android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                    cb.setPrimaryClip(android.content.ClipData.newPlainText("message", m.optString("text")));
                    toast("Скопировано");
                } else if (which == 1) {
                    showReactionPicker(pos, m);
                } else if (which == 2 && mine) {
                    android.widget.EditText e = new android.widget.EditText(this);
                    e.setText(m.optString("text"));
                    new android.app.AlertDialog.Builder(this).setTitle("Изменить сообщение")
                            .setView(e)
                            .setPositiveButton("Сохранить", (dd, w) -> new Thread(() -> {
                                try {
                                    JSONObject body = new JSONObject().put("text", e.getText().toString());
                                    JSONObject updated = Api.call("PATCH", "/messages/" + mid + "/edit", body, this);
                                    runOnUiThread(() -> { messages.set(pos, updated); adapter.notifyDataSetChanged(); });
                                } catch (Exception ex) { final String mm = ex.getMessage(); runOnUiThread(() -> toast(mm)); }
                            }).start())
                            .setNegativeButton("Отмена", null).show();
                } else if (which == 3 && mine) {
                    new android.app.AlertDialog.Builder(this).setTitle("Удалить сообщение?")
                            .setPositiveButton("Удалить", (dd, w) -> new Thread(() -> {
                                try { Api.call("DELETE", "/messages/" + mid + "/delete", null, this); }
                                catch (Exception ex) {}
                                runOnUiThread(() -> { messages.remove(pos); adapter.notifyDataSetChanged(); });
                            }).start())
                            .setNegativeButton("Отмена", null).show();
                }
            });
            return true;
        });

        findViewById(R.id.backBtn).setOnClickListener(v -> finish());
        View chatInfoHeader = findViewById(R.id.chatTitle);
        chatInfoHeader.setOnClickListener(v -> openChatInfo());
        findViewById(R.id.chatAvatar).setOnClickListener(v -> openChatInfo());
        findViewById(R.id.chatMore).setOnClickListener(v -> {
            boolean group = getIntent().getBooleanExtra("isGroup", false);
            CharSequence[] opts = group
                    ? new CharSequence[]{"Участники", "Покинуть чат"}
                    : new CharSequence[]{"Участники"};
            Sheet.show(this, "Чат", opts, (d, w) -> {
                if (w == 0) {
                    new Thread(() -> {
                        try {
                            JSONObject info = Api.get("/chats/" + chatId + "/members", this);
                            final int n = info.getJSONArray("members").length();
                            runOnUiThread(() -> toast("Участников: " + n));
                        } catch (Exception e) { final String m = e.getMessage(); runOnUiThread(() -> toast(m)); }
                    }).start();
                } else {
                    new Thread(() -> {
                        try {
                            Api.post("/chats/" + chatId + "/leave", new JSONObject(), this);
                            runOnUiThread(() -> { toast("Вы покинули чат"); finish(); });
                        } catch (Exception e) { final String m = e.getMessage(); runOnUiThread(() -> toast(m)); }
                    }).start();
                }
            });
        });
        findViewById(R.id.attachBtn).setOnClickListener(v ->
            Sheet.show(this, "Прикрепить",
                new CharSequence[]{"🖼 Фото", "🎬 Видео со звуком", "⭕ Кружок", "😊 Стикер"}, (d, w) -> {
                    if (w == 0) pick(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*", PICK_MEDIA);
                    else if (w == 1) pick(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "video/*", PICK_VIDEO);
                    else if (w == 2) pick(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "video/*", PICK_CIRCLE);
                    else showStickerPicker();
                })
        );
        EditText input = findViewById(R.id.messageEdit);
        findViewById(R.id.sendBtn).setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (text.isEmpty()) return;
            input.setText("");
            new Thread(() -> {
                try {
                    JSONObject body = new JSONObject();
                    body.put("text", text);
                    JSONObject msg = Api.post("/chats/" + chatId + "/messages", body, this);
                    runOnUiThread(() -> { messages.add(msg); adapter.notifyDataSetChanged(); });
                } catch (Exception e) {
                    final String m = e.getMessage();
                    runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
                }
            }).start();
        });

        load();
        connectWs();
    }

    @Override protected void onDestroy() {
        if (ws != null) ws.close(1000, "exit");
        super.onDestroy();
    }

    private void load() {
        new Thread(() -> {
            try {
                JSONArray arr = Api.get("/chats/" + chatId + "/messages", this).getJSONArray("array");
                runOnUiThread(() -> {
                    messages.clear();
                    for (int i = 0; i < arr.length(); i++) messages.add(arr.optJSONObject(i));
                    adapter.notifyDataSetChanged();
                });
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
            }
        }).start();
    }

    private void connectWs() {
        String url = "wss://chat-manager.reifly231.workers.dev/ws?token=" + Api.token(this);
        ws = Api.CLIENT.newWebSocket(new Request.Builder().url(url).build(), new WebSocketListener() {
            @Override public void onMessage(WebSocket sock, String text) {
                try {
                    JSONObject d = new JSONObject(text);
                    if ("message:new".equals(d.optString("type"))) {
                        JSONObject m = d.getJSONObject("message");
                        if (m.optInt("chat_id") == chatId) runOnUiThread(() -> {
                            messages.add(m); adapter.notifyDataSetChanged();
                        });
                    }
                } catch (Exception ignored) {}
            }
        });
    }

    private void pick(android.net.Uri uri, String type, int code) {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType(type);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(i, "Выберите файл"), code);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            if (req == PICK_MEDIA || req == ADD_STICKER) {
                java.io.InputStream in = getContentResolver().openInputStream(data.getData());
                android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeStream(in);
                in.close();
                float scale = Math.min(1f, (req == ADD_STICKER ? 256 : 1280) / (float) Math.max(bm.getWidth(), bm.getHeight()));
                bm = android.graphics.Bitmap.createScaledBitmap(bm, (int)(bm.getWidth()*scale), (int)(bm.getHeight()*scale), true);
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                bm.compress(android.graphics.Bitmap.CompressFormat.PNG, 85, out);
                String dataUrl = "data:image/png;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.DEFAULT);
                if (req == ADD_STICKER) { saveSticker(dataUrl); toast("Стикер добавлен"); }
                else sendMedia(dataUrl, "image/png");
            } else if (req == PICK_VIDEO || req == PICK_CIRCLE) {
                java.io.InputStream in = getContentResolver().openInputStream(data.getData());
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192]; int n; int total = 0;
                while ((n = in.read(buf)) != -1) {
                    total += n;
                    if (total > 5 * 1024 * 1024) { toast("Видео слишком большое (максимум 5 МБ)"); return; }
                    out.write(buf, 0, n);
                }
                in.close();
                String dataUrl = "data:video/mp4;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.DEFAULT);
                sendMedia(dataUrl, req == PICK_CIRCLE ? "circle" : "video/mp4");
            }
        } catch (Exception e) { toast("Не удалось прочитать файл"); }
    }

    private void sendMedia(String dataUrl, String type) {
        JSONObject media = new JSONObject();
        try { media.put("data", dataUrl); media.put("type", type); } catch (Exception ignored) {}
        JSONObject body = new JSONObject();
        try { body.put("text", ""); body.put("media", media); } catch (Exception ignored) {}
        new Thread(() -> {
            try {
                JSONObject msg = Api.post("/chats/" + chatId + "/messages", body, this);
                runOnUiThread(() -> { messages.add(msg); adapter.notifyDataSetChanged(); });
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
            }
        }).start();
    }

    private static final String[][] STICKER_PACKS = {
        {"😀","😂","🥰","😎","🤔","😭","🔥","👍","🙏","💯"},
        {"❤️","💔","💖","💙","💚","💜","🧡","🖤","💝","💕"},
        {"🐶","🐱","🦊","🐻","🐼","🐨","🐯","🦁","🐸","🐵"}
    };
    private static final String[] PACK_NAMES = {"Смайлы", "Сердца", "Животные", "Мои стикеры", "＋ Создать стикер"};

    private void showStickerPicker() {
        Sheet.show(this, "Стикеры", PACK_NAMES, (d, w) -> {
            if (w < 3) {
                CharSequence[] pack = STICKER_PACKS[w];
                Sheet.show(this, PACK_NAMES[w], pack, (dd, ww) -> sendSticker(pack[ww].toString()));
            } else if (w == 3) {
                String[] mine = myStickers();
                if (mine.length == 0) { toast("Своих стикеров пока нет"); return; }
                Sheet.show(this, "Мои стикеры", mine, (dd, ww) -> sendMedia(mine[ww], "sticker"));
            } else {
                pick(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*", ADD_STICKER);
            }
        });
    }

    private String[] myStickers() {
        String raw = getSharedPreferences("chat", MODE_PRIVATE).getString("stickers", "[]");
        try {
            org.json.JSONArray arr = new org.json.JSONArray(raw);
            String[] out = new String[arr.length()];
            for (int i = 0; i < arr.length(); i++) out[i] = arr.getString(i);
            return out;
        } catch (Exception e) { return new String[0]; }
    }

    private void saveSticker(String dataUrl) {
        try {
            org.json.JSONArray arr = new org.json.JSONArray(getSharedPreferences("chat", MODE_PRIVATE)
                    .getString("stickers", "[]"));
            arr.put(dataUrl);
            getSharedPreferences("chat", MODE_PRIVATE).edit().putString("stickers", arr.toString()).apply();
        } catch (Exception e) { toast("Ошибка сохранения"); }
    }

    private void sendSticker(String emoji) {
        android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(256, 256, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(bm);
        android.graphics.Paint p = new android.graphics.Paint();
        p.setTextSize(150);
        p.setTextAlign(android.graphics.Paint.Align.CENTER);
        c.drawText(emoji, 128, 185, p);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        bm.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, out);
        sendMedia("data:image/png;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.DEFAULT), "sticker");
    }

    private void showReactionPicker(int pos, JSONObject msg) {
        final String[] emojis = {"👍", "🔥", "❤️", "😂", "😮", "😢", "🙏", "💯", "🥰", "👏", "🎉", "💪"};
        android.widget.LinearLayout row = new android.widget.LinearLayout(this);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER);
        int pad = (int) (10 * getResources().getDisplayMetrics().density);
        for (String e : emojis) {
            android.widget.Button b = new android.widget.Button(this);
            b.setText(e);
            b.setTextSize(22);
            b.setBackgroundResource(R.drawable.reaction_bg);
            b.setPadding(pad, pad, pad, pad);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            android.widget.LinearLayout.LayoutParams lp =
                    new android.widget.LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(4, 4, 4, 4);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                JSONObject body = new JSONObject();
                try { body.put("emoji", e); } catch (Exception ignored) {}
                new Thread(() -> {
                    try {
                        JSONObject updated = Api.post("/messages/" + msg.optInt("id") + "/react", body, this);
                        runOnUiThread(() -> { messages.set(pos, updated); adapter.notifyDataSetChanged(); });
                    } catch (Exception ex) {
                        final String mm = ex.getMessage();
                        runOnUiThread(() -> toast(mm == null ? "Ошибка" : mm));
                    }
                }).start();
                pickerDialog.dismiss();
            });
            row.addView(b);
        }
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
        scroll.addView(row);
        scroll.setPadding(pad, pad, pad, pad);
        pickerDialog = new android.app.AlertDialog.Builder(this)
                .setView(scroll)
                .create();
        android.view.Window w = pickerDialog.getWindow();
        if (w != null) {
            w.setGravity(android.view.Gravity.BOTTOM);
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            android.view.WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = android.view.WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = android.view.WindowManager.LayoutParams.WRAP_CONTENT;
            lp.y = 16;
            w.setAttributes(lp);
        }
        pickerDialog.show();
    }
    private android.app.AlertDialog pickerDialog;

    private void openChatInfo() {
        new Thread(() -> {
            try {
                JSONObject info = Api.get("/chats/" + chatId + "/members", this);
                JSONArray arr = info.getJSONArray("members");
                JSONObject me = Api.get("/me", this);
                int myId = me.optInt("id", Api.userId(this));
                if (arr.length() > 2) {
                    Intent i = new Intent(this, GroupInfoActivity.class);
                    i.putExtra("chatId", chatId);
                    i.putExtra("chatName", getIntent().getStringExtra("chatName"));
                    runOnUiThread(() -> startActivity(i));
                } else {
                    JSONObject peer = null;
                    for (int k = 0; k < arr.length(); k++) {
                        JSONObject u = arr.getJSONObject(k);
                        if (u.optInt("id") != myId) { peer = u; break; }
                    }
                    if (peer == null) return;
                    JSONObject full = Api.get("/users/" + peer.optInt("id"), this);
                    Intent i = new Intent(this, UserProfileActivity.class);
                    i.putExtra("userId", full.optInt("id"));
                    i.putExtra("username", full.optString("username"));
                    i.putExtra("displayName", full.optString("display_name", full.optString("username")));
                    i.putExtra("bio", full.optString("bio", ""));
                    i.putExtra("avatarColor", full.optString("avatar_color", "#4fa8f5"));
                    i.putExtra("avatar", full.optString("avatar", ""));
                    i.putExtra("publicKey", full.optString("public_key", ""));
                    runOnUiThread(() -> startActivity(i));
                }
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
            }
        }).start();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
