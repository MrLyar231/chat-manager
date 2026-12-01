package com.reifly.chatmanager;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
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

        findViewById(R.id.backBtn).setOnClickListener(v -> finish());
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

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
