package com.sensi.gamespace;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.*;

final class Ui {
    static final int RED = 0xFFFF1744, CARD = 0xFF120307;

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable box(Context c, int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(c, 12)); g.setStroke(dp(c, 2), stroke);
        return g;
    }

    static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setPadding(0, dp(c, 4), 0, dp(c, 4));
        return t;
    }

    static TextView title(Context c, String s) {
        TextView t = text(c, s, 18, RED);
        t.setTypeface(Typeface.DEFAULT_BOLD); t.setShadowLayer(12, 0, 0, RED);
        return t;
    }

    static Button button(Context c, String s, Runnable action) {
        Button b = new Button(c);
        b.setText(s); b.setTextColor(Color.WHITE); b.setBackground(box(c, CARD, RED));
        b.setOnClickListener(v -> {
            v.animate().scaleX(.94f).scaleY(.94f).setDuration(70)
                    .withEndAction(() -> v.animate().scaleX(1).scaleY(1).setDuration(70)).start();
            action.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(c, 4), 0, dp(c, 4));
        b.setLayoutParams(lp);
        return b;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    /** Borda RGB animada; para quando a view sai da tela. */
    static void rgb(View v) {
        GradientDrawable g = box(v.getContext(), 0xF0050000, RED);
        v.setBackground(g);
        ValueAnimator a = ValueAnimator.ofFloat(0, 360);
        a.setDuration(4000); a.setRepeatCount(ValueAnimator.INFINITE); a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(x -> g.setStroke(dp(v.getContext(), 2),
                Color.HSVToColor(new float[]{(Float) x.getAnimatedValue(), .9f, 1})));
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View x) { a.start(); }
            public void onViewDetachedFromWindow(View x) { a.cancel(); }
        });
        if (v.isAttachedToWindow()) a.start();
    }
}
