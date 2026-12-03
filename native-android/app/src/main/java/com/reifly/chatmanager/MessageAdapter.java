package com.reifly.chatmanager;

import android.app.AlertDialog;
import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.VideoView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Base64;
import java.util.Iterator;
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
        TextView reactions = v.findViewById(R.id.messageReactions);
        ImageView image = v.findViewById(R.id.messageImage);
        int max = (int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.78f);
        text.setMaxWidth(max);
        image.setMaxWidth(max);

        String s = m.optString("text", "");
        if (s.startsWith("enc:v1:")) s = "🔒 Зашифрованное сообщение";
        String media = m.optString("media", "");
        String type = m.optString("media_type", "");

        image.setVisibility(View.GONE);
        text.setVisibility(View.VISIBLE);
        text.setBackgroundResource(mine ? R.drawable.bubble_out : R.drawable.bubble_in);

        if (media.startsWith("data:image")) {
            try {
                byte[] bytes = Base64.getDecoder().decode(media.substring(media.indexOf(',') + 1));
                android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                image.setImageBitmap(bm);
                image.setVisibility(View.VISIBLE);
                if (type.equals("sticker")) {
                    image.setBackground(null);
                    text.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
                }
                if (s.isEmpty()) text.setVisibility(View.GONE);
            } catch (Exception e) { image.setVisibility(View.GONE); }
        } else if (media.startsWith("data:video") || type.equals("circle") || type.equals("video/mp4")) {
            text.setText(type.equals("circle") ? "⭕ Кружок — нажмите" : "🎬 Видео — нажмите");
            text.setOnClickListener(vv -> playVideo(media));
        } else {
            text.setText(s);
        }

        TextView time = v.findViewById(R.id.messageTime);
        String created = m.optString("created_at", "");
        time.setText(created.length() >= 16 ? created.substring(11, 16) : "");
        String rs = formatReactions(m.optString("reactions", ""));
        reactions.setText(rs);
        reactions.setVisibility(rs.isEmpty() ? View.GONE : View.VISIBLE);

        LinearLayout root = (LinearLayout) v;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) text.getLayoutParams();
        lp.gravity = mine ? Gravity.RIGHT : Gravity.LEFT;
        text.setLayoutParams(lp);
        LinearLayout.LayoutParams ip = (LinearLayout.LayoutParams) image.getLayoutParams();
        ip.gravity = mine ? Gravity.RIGHT : Gravity.LEFT;
        image.setLayoutParams(ip);
        root.setGravity(mine ? Gravity.RIGHT : Gravity.LEFT);
        return v;
    }

    private String formatReactions(String json) {
        if (json.isEmpty() || json.equals("{}")) return "";
        StringBuilder out = new StringBuilder();
        try {
            JSONObject o = new JSONObject(json);
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String e = it.next();
                org.json.JSONArray arr = o.optJSONArray(e);
                int count = arr != null ? arr.length() : o.optInt(e, 0);
                out.append(e).append(' ').append(count).append("  ");
            }
        } catch (Exception ignored) {}
        return out.toString().trim();
    }

    private void playVideo(String dataUrl) {
        try {
            byte[] bytes = Base64.getDecoder().decode(dataUrl.substring(dataUrl.indexOf(',') + 1));
            File f = new File(ctx.getCacheDir(), "media_" + System.currentTimeMillis() + ".mp4");
            FileOutputStream out = new FileOutputStream(f);
            out.write(bytes); out.close();
            VideoView vv = new VideoView(ctx);
            vv.setVideoPath(f.getAbsolutePath());
            new AlertDialog.Builder(ctx).setView(vv)
                    .setPositiveButton("Закрыть", (d, w) -> vv.stopPlayback()).show();
            vv.start();
        } catch (Exception e) { Toast.makeText(ctx, "Не удалось открыть видео", Toast.LENGTH_SHORT).show(); }
    }
}
