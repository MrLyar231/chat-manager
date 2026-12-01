package com.reifly.chatmanager;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.List;

public class ChatListAdapter extends BaseAdapter {
    private final Context ctx;
    private final List<JSONObject> chats;

    ChatListAdapter(Context c, List<JSONObject> chats) { this.ctx = c; this.chats = chats; }

    public int getCount() { return chats.size(); }
    public Object getItem(int p) { return chats.get(p); }
    public long getItemId(int p) { return p; }

    public View getView(int pos, View v, ViewGroup parent) {
        if (v == null) v = LayoutInflater.from(ctx).inflate(R.layout.item_chat, parent, false);
        JSONObject c = chats.get(pos);
        String name = c.optString("name");
        ((TextView) v.findViewById(R.id.chatAvatar)).setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
        ((TextView) v.findViewById(R.id.chatName)).setText(name);
        String last = c.optString("last_message", "");
        if (last.startsWith("enc:v1:")) last = "🔒 Зашифрованное сообщение";
        ((TextView) v.findViewById(R.id.chatPreview)).setText(last.isEmpty() ? "Сообщений пока нет" : last);
        String t = c.optString("last_time", "");
        ((TextView) v.findViewById(R.id.chatTime)).setText(t.length() >= 16 ? t.substring(11, 16) : "");
        return v;
    }
}
