package com.reifly.chatmanager;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Нижняя панель в стиле Telegram вместо системного серого окна. */
public final class Sheet {
    private Sheet() {}

    public static AlertDialog show(Context c, String title, CharSequence[] items,
                                   DialogInterface.OnClickListener onPick) {
        int pad = (int) (14 * c.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.card_bg);
        box.setPadding(pad, pad, pad, pad);

        if (title != null && !title.isEmpty()) {
            TextView t = new TextView(c);
            t.setText(title);
            t.setTextColor(c.getResources().getColor(R.color.tg_text));
            t.setTextSize(15);
            t.setPadding(4, 0, 4, pad);
            box.addView(t);
        }

        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            Button b = new Button(c);
            b.setText(items[i]);
            b.setAllCaps(false);
            b.setTextSize(15);
            b.setBackgroundResource(android.R.color.transparent);
            b.setTextColor(String.valueOf(items[i]).contains("Удал") || String.valueOf(items[i]).contains("Выйти")
                    ? Color.parseColor("#FF6B6B")
                    : c.getResources().getColor(R.color.tg_text));
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setPadding(pad, 8, pad, 8);
            b.setOnClickListener(v -> { onPick.onClick(null, idx); });
            box.addView(b);
        }

        AlertDialog d = new AlertDialog.Builder(c).setView(box).create();
        Window w = d.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.y = 12;
            w.setAttributes(lp);
        }
        d.show();
        return d;
    }
}
