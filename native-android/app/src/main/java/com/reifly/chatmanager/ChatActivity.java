package com.reifly.chatmanager;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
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
            CharSequence[] opts = m.optInt("user_id") == Api.userId(this)
                    ? new CharSequence[]{"Копировать", "Изменить", "Удалить"}
                    : new CharSequence[]{"Копировать"};
            new android.app.AlertDialog.Builder(this).setItems(opts, (d, which) -> {
                if (which == 0) {
                    android.content.ClipboardManager cb = (android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                    cb.setPrimaryClip(android.content.ClipData.newPlainText("message", m.optString("text")));
                    toast("Скопировано");
                } else if (which == 1) {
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
                } else if (which == 2) {
                    new android.app.AlertDialog.Builder(this).setTitle("Удалить сообщение?")
                            .setPositiveButton("Удалить", (dd, w) -> new Thread(() -> {
                                try { Api.call("DELETE", "/messages/" + mid + "/delete", null, this); }
                                catch (Exception ex) {}
                                runOnUiThread(() -> { messages.remove(pos); adapter.notifyDataSetChanged(); });
                            }).start())
                            .setNegativeButton("Отмена", null).show();
                }
            }).show();
            return true;
        });

        findViewById(R.id.backBtn).setOnClickListener(v -> finish());
        findViewById(R.id.attachBtn).setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_PICK, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            i.setType("image/*");
            startActivityForResult(i, PICK_MEDIA);
        });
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

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_MEDIA || res != RESULT_OK || data == null) return;
        try {
            java.io.InputStream in = getContentResolver().openInputStream(data.getData());
            android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeStream(in);
            in.close();
            float scale = Math.min(1f, 1280f / Math.max(bm.getWidth(), bm.getHeight()));
            bm = android.graphics.Bitmap.createScaledBitmap(bm, (int)(bm.getWidth()*scale), (int)(bm.getHeight()*scale), true);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 78, out);
            String dataUrl = "data:image/jpeg;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.DEFAULT);
            JSONObject media = new JSONObject().put("data", dataUrl).put("type", "image/jpeg");
            JSONObject body = new JSONObject().put("text", "").put("media", media);
            new Thread(() -> {
                try {
                    JSONObject msg = Api.post("/chats/" + chatId + "/messages", body, this);
                    runOnUiThread(() -> { messages.add(msg); adapter.notifyDataSetChanged(); });
                } catch (Exception e) {
                    final String m = e.getMessage();
                    runOnUiThread(() -> toast(m == null ? "Ошибка" : m));
                }
            }).start();
        } catch (Exception e) { toast("Не удалось прочитать фото"); }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
