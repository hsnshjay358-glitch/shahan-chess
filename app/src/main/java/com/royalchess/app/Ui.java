package com.royalchess.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.royalchess.theme.Theme;

/** Small helpers for building the right-to-left Persian UI in code. */
final class Ui {
    private Ui() {}

    private static Typeface regular, bold;

    static void init(Context c) {
        if (regular == null) {
            try {
                regular = Typeface.createFromAsset(c.getAssets(), "fonts/DejaVuSans.ttf");
                bold = Typeface.createFromAsset(c.getAssets(), "fonts/DejaVuSans-Bold.ttf");
            } catch (RuntimeException e) {
                regular = Typeface.DEFAULT;
                bold = Typeface.DEFAULT_BOLD;
            }
        }
    }

    static Typeface regular() { return regular; }
    static Typeface bold() { return bold; }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Forces right-to-left layout for the whole window. */
    static void rtl(Activity a) {
        a.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    }

    static GradientDrawable screenBackground(Theme t) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{t.bgTop, t.bgBottom});
    }

    static GradientDrawable rounded(int fill, float radiusPx, int strokeColor, int strokePx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        if (strokePx > 0) d.setStroke(strokePx, strokeColor);
        return d;
    }

    static TextView text(Context c, String s, float sp, int color, boolean isBold) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setTypeface(isBold ? bold : regular);
        tv.setTextDirection(View.TEXT_DIRECTION_RTL);
        tv.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        return tv;
    }

    /** Rounded button; primary = gold gradient, otherwise dark panel with gold outline. */
    static TextView button(Context c, Theme t, String label, boolean primary) {
        TextView b = new TextView(c);
        b.setText(label);
        b.setTypeface(bold);
        b.setTextSize(16);
        b.setGravity(Gravity.CENTER);
        b.setTextDirection(View.TEXT_DIRECTION_RTL);
        b.setClickable(true);
        b.setFocusable(true);
        float r = dp(c, 14);
        GradientDrawable bg;
        if (primary) {
            bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{t.gold, t.goldDark});
            bg.setCornerRadius(r);
            b.setTextColor(0xFF10142E);
        } else {
            bg = rounded(t.panel, r, t.panelBorder, Math.max(1, dp(c, 1.5f)));
            b.setTextColor(t.text);
        }
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), bg, null));
        int ph = dp(c, 14), pv = dp(c, 12);
        b.setPadding(ph, pv, ph, pv);
        return b;
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    static LinearLayout.LayoutParams lpMargins(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }

    static View spacer(Context c, int heightDp) {
        View v = new View(c);
        v.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, heightDp)));
        return v;
    }

    /** Segmented selector. Returns the row; selection changes are reported through the callback. */
    interface OnSelect { void onSelect(int index); }

    static LinearLayout segmented(final Context c, final Theme t, final String[] labels, int selected, final OnSelect cb) {
        final LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setBackground(rounded(t.panel, dp(c, 14), t.panelBorder, Math.max(1, dp(c, 1.5f))));
        row.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
        final TextView[] items = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView tv = new TextView(c);
            tv.setText(labels[i]);
            tv.setTypeface(bold);
            tv.setTextSize(14);
            tv.setGravity(Gravity.CENTER);
            tv.setTextDirection(View.TEXT_DIRECTION_RTL);
            tv.setPadding(dp(c, 4), dp(c, 11), dp(c, 4), dp(c, 11));
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    paintSegments(c, t, items, idx);
                    cb.onSelect(idx);
                }
            });
            items[i] = tv;
            row.addView(tv);
        }
        paintSegments(c, t, items, selected);
        return row;
    }

    private static void paintSegments(Context c, Theme t, TextView[] items, int selected) {
        for (int i = 0; i < items.length; i++) {
            boolean on = i == selected;
            items[i].setTextColor(on ? 0xFF10142E : t.text);
            GradientDrawable bg;
            if (on) {
                bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{t.gold, t.goldDark});
                bg.setCornerRadius(dp(c, 10));
            } else {
                bg = rounded(Color.TRANSPARENT, dp(c, 10), 0, 0);
            }
            items[i].setBackground(bg);
        }
    }

    /** Creates a themed modal panel. Fill {@code content} with views; add buttons yourself. */
    static Dialog panelDialog(Activity a, Theme t, String title, View content) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setBackground(rounded(t.bgTop, dp(a, 20), t.gold, Math.max(2, dp(a, 2))));
        int p = dp(a, 18);
        box.setPadding(p, p, p, p);
        if (title != null) {
            TextView tt = text(a, title, 19, t.gold, true);
            tt.setGravity(Gravity.CENTER);
            box.addView(tt, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            box.addView(spacer(a, 10));
        }
        if (content != null) box.addView(content, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            d.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            int w = (int) (a.getResources().getDisplayMetrics().widthPixels * 0.9f);
            d.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }

    /** Message dialog with up to two buttons. Pass null for the negative label to show one button. */
    static Dialog confirm(Activity a, Theme t, String title, String message,
                          String positive, final Runnable onPositive,
                          String negative, final Runnable onNegative) {
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        if (message != null) {
            TextView m = text(a, message, 16, t.text, false);
            m.setGravity(Gravity.CENTER);
            body.addView(m, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            body.addView(spacer(a, 16));
        }
        final Dialog d = panelDialog(a, t, title, body);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView pos = button(a, t, positive, true);
        pos.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                if (onPositive != null) onPositive.run();
            }
        });
        row.addView(pos, lpMargins(0, ViewGroup.LayoutParams.WRAP_CONTENT, dp(a, 4), 0, dp(a, 4), 0));
        ((LinearLayout.LayoutParams) pos.getLayoutParams()).weight = 1f;
        if (negative != null) {
            TextView neg = button(a, t, negative, false);
            neg.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    d.dismiss();
                    if (onNegative != null) onNegative.run();
                }
            });
            row.addView(neg, lpMargins(0, ViewGroup.LayoutParams.WRAP_CONTENT, dp(a, 4), 0, dp(a, 4), 0));
            ((LinearLayout.LayoutParams) neg.getLayoutParams()).weight = 1f;
        }
        body.addView(row, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return d;
    }

    static ScrollView scroll(Context c) {
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        return sv;
    }
}
