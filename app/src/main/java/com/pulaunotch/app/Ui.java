package com.pulaunotch.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Bahan tampilan layar pengaturan: warna, kartu, teks, tombol. */
final class Ui {
    static final int BG = 0xFFF3F4F6;
    static final int CARD = 0xFFFFFFFF;
    static final int LINE = 0xFFE5E7EB;
    static final int INK = 0xFF111827;
    static final int MUTED = 0xFF6B7280;
    static final int ACCENT = 0xFF4F46E5;
    static final int ACCENT_SOFT = 0xFFEEF2FF;
    static final int OK = 0xFF047857;
    static final int OK_SOFT = 0xFFD1FAE5;
    static final int WARN = 0xFF92400E;
    static final int WARN_SOFT = 0xFFFEF3C7;

    static int dp(Context c, int value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable shape(Context c, int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** Menambah view selebar induknya dengan jarak atas tertentu. */
    static void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(parent.getContext(), top);
        parent.addView(child, lp);
    }

    static LinearLayout card(LinearLayout page, String title) {
        Context c = page.getContext();
        LinearLayout card = column(c);
        GradientDrawable d = shape(c, CARD, 20);
        d.setStroke(dp(c, 1), LINE);
        card.setBackground(d);
        int p = dp(c, 18);
        card.setPadding(p, p, p, p);
        card.addView(text(c, title, 17, INK, true));
        add(page, card, 14);
        return card;
    }

    static TextView text(Context c, String value, int sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    static Button button(Context c, String label, int background, int color, Runnable action) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(color);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setStateListAnimator(null);
        b.setMinimumHeight(dp(c, 44));
        b.setMinHeight(dp(c, 44));
        b.setMinimumWidth(dp(c, 44));
        b.setMinWidth(dp(c, 44));
        b.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        paint(b, background);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    static void paint(View v, int color) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),
                shape(v.getContext(), color, 14), null));
    }
}
