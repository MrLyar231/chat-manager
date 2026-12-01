package com.reifly.chatmanager;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.List;

public class MessageAdapter extends BaseAdapter {
    private final Context ctx;
    private final List<JSONObject> messages;
    private final int myId;

    MessageAdapter(Context c, List<JSONObject> messages, int myId) {
        this.ctx = c; this.messages = messages; this.myId = myId;
    }

    public int getCount() { return messages.size(); }
    public Object getItem(int p) { return messages.get(p); }
    public long getItemId(int p) { return p; }

    public View getView(int pos, View v, ViewGroup parent) {
        if (v == null) v = LayoutInflater.from(ctx).inflate(R.layout.item_message, parent, false);
        JSONObject m = messages.get(pos);
        boolean mine = m.optInt("user_id") == myId;
        TextView author = v.findViewById(R.id.messageAuthor);
        author.setVisibility(mine ? View.GONE : View.VISIBLE);
        author.setText("@" + m.optString("username", ""));
        TextView text = v.findViewById(R.id.messageText);
        android.widget.ImageView image = v.findViewById(R.id.messageImage);
        int max = (int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.78f);
        text.setMaxWidth(max);
        String s = m.optString("text", "");
        if (s.startsWith("enc:v1:")) s = "🔒 Зашифрованное сообщение";
        String media = m.optString("media", "");
        if (media.startsWith("data:image")) {
            try {
                byte[] bytes = android.util.Base64.decode(media.substring(media.indexOf(',') + 1), android.util.Base64.DEFAULT);
                android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                image.setImageBitmap(bm);
                image.setVisibility(android.view.View.VISIBLE);
                text.setVisibility(s.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
            } catch (Exception e) { image.setVisibility(android.view.View.GONE); }
        } else {
            image.setVisibility(android.view.View.GONE);
            text.setVisibility(android.view.View.VISIBLE);
        }
        text.setText(s);
        text.setBackgroundResource(mine ? R.drawable.bubble_out : R.drawable.bubble_in);

        LinearLayout root = (LinearLayout) v;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) text.getLayoutParams();
        lp.gravity = mine ? Gravity.RIGHT : Gravity.LEFT;
        text.setLayoutParams(lp);
        root.setGravity(mine ? Gravity.RIGHT : Gravity.LEFT);
        return v;
    }
}
