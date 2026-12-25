package com.pg6114.island;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class Ui {
    public static final int PRIMARY = 0xFF3B6EF6;
    public static final int PRIMARY_DARK = 0xFF1E3A8A;
    public static final int ACCENT = 0xFFF59E0B;
    public static final int OK = 0xFF10B981;
    public static final int BAD = 0xFFEF4444;
    public static final int PURPLE = 0xFF8B5CF6;
    public static final int MUTED = 0xFF64748B;
    public static final int INK = 0xFF1E293B;
    public static final int CARD = 0xFFFFFFFF;
    public static final int BG = 0xFFF4F7FF;
    public static final int SOFT = 0xFFE8EFFF;

    private Ui() { }

    public static int dp(Context c, int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public static GradientDrawable round(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dpR(r));
        return g;
    }
    private static float dpR(int v) { return v * 3f; }

    public static TextView text(Context c, String s, int sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = col(c);
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        GradientDrawable g = round(CARD, 18);
        g.setStroke(dp(c, 1), 0xFFE6EDFF);
        l.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 12);
        l.setLayoutParams(lp);
        return l;
    }

    public static TextView button(Context c, String s, int color, View.OnClickListener fn) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setTextColor(Color.WHITE);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12));
        t.setMinHeight(dp(c, 50));
        t.setBackground(round(color, 14));
        t.setClickable(true);
        t.setFocusable(true);
        if (fn != null) t.setOnClickListener(fn);
        return t;
    }

    public static TextView tag(Context c, String s, int color) {
        TextView t = text(c, s, 12, color, true);
        int p = dp(c, 6);
        t.setPadding(dp(c, 10), p, dp(c, 10), p);
        GradientDrawable g = round(tint(color), 10);
        t.setBackground(g);
        return t;
    }
    static int tint(int color) {
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
        return Color.argb(28, r, g, b);
    }

    public static View stars(Context c, int n) {
        LinearLayout l = row(c);
        for (int i = 0; i < 3; i++) {
            TextView t = text(c, "★", 22, i < n ? ACCENT : 0xFFD7DEEA, false);
            t.setPadding(dp(c, 2), 0, dp(c, 2), 0);
            l.addView(t);
        }
        return l;
    }

    public static View dots(Context c, int done, int total) {
        LinearLayout l = row(c);
        for (int i = 0; i < total; i++) {
            View v = new View(c);
            int sz = dp(c, 10);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
            lp.setMargins(dp(c, 3), 0, dp(c, 3), 0);
            v.setLayoutParams(lp);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(i < done ? OK : (i == done ? ACCENT : 0xFFDDE5F5));
            v.setBackground(g);
            l.addView(v);
        }
        return l;
    }

    public static TextView banner(Context c, String msg, String kind) {
        int color = "ok".equals(kind) ? OK : ("bad".equals(kind) ? BAD : PRIMARY);
        TextView t = text(c, msg, 14, color, true);
        int p = dp(c, 12);
        t.setPadding(p, p, p, p);
        t.setBackground(round(tint(color), 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 10);
        t.setLayoutParams(lp);
        return t;
    }

    public static View rateBox(Context c, Scoring.Result r, String kind) {
        LinearLayout l = col(c);
        int p = dp(c, 12);
        l.setPadding(p, p, p, p);
        l.setBackground(round(tint(r.pass ? OK : ACCENT), 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 10);
        l.setLayoutParams(lp);
        l.addView(text(c, (kind.equals("en") ? "英文" : "中文") + "评分 " + r.score + " 分 · "
                + r.stars + " 星" + (r.pass ? " · 三星通过" : " · 未满 90 分"), 15, INK, true));
        l.addView(stars(c, r.stars));
        l.addView(text(c, "听到的是：" + (r.heard.isEmpty() ? "（未识别）" : r.heard)
                + "   标准：" + r.std, 12, MUTED, false));
        return l;
    }

    public static View space(Context c, int d) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, d)));
        return v;
    }

    public static ScrollView scroll(Context c, View child) {
        ScrollView s = new ScrollView(c);
        s.setFillViewport(true);
        s.addView(child, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        return s;
    }
}
