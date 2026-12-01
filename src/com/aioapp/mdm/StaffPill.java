package com.aioapp.mdm;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * What the tablet shows while it is out of lock after a staff PIN (C, picked 1 Dec 2026 from
 * static/ux/lk/staff-mode.html): a thin coral frame round the whole screen, breathing slowly,
 * and a coral tab hanging from the top edge, "● Staff mode · Lock again". A tap on the tab
 * locks the host app again. The frame takes no touches, so every app works up to the edge.
 *
 * Two system windows the client adds itself: it runs as the system uid, which may add the
 * navigation-bar-panel type, the layer above the status bar (an app overlay sits under it, and
 * the status bar would take the tab's taps). Laid out in code like the other screens here.
 * (The class keeps its old name: it was the staff pill until 1.22.10.)
 */
final class StaffPill {
    private static final String TAG = "StaffPill";
    private static final int C_CORAL = Color.parseColor("#CF4529");

    private final Context ctx;
    private final Runnable onBack;
    /** Window and animator work happens here: config can arrive on a network thread. */
    private final Handler main = new Handler(Looper.getMainLooper());
    private View frame, tab;
    private ObjectAnimator breathe, pulse;

    StaffPill(Context ctx, Runnable onBack) {
        this.ctx = ctx;
        this.onBack = onBack;
    }

    /** Puts the frame and the tab up. Safe from any thread. */
    void show() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            main.post(this::show);
            return;
        }
        if (tab != null) return;
        WindowManager wm = ctx.getSystemService(WindowManager.class);
        try {
            View f = buildFrame();
            wm.addView(f, frameParams());
            frame = f;
        } catch (RuntimeException e) {
            Log.w(TAG, "can't add the staff frame: " + e.getMessage());
        }
        try {
            View t = buildTab();
            wm.addView(t, tabParams());
            tab = t;
            Log.i(TAG, "staff mode: frame up");
        } catch (RuntimeException e) {
            Log.w(TAG, "can't add the staff tab: " + e.getMessage());
            hide();
        }
    }

    /** Takes the frame and the tab down. Safe from any thread. */
    void hide() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            main.post(this::hide);
            return;
        }
        if (frame == null && tab == null) return;
        if (breathe != null) breathe.cancel();
        if (pulse != null) pulse.cancel();
        WindowManager wm = ctx.getSystemService(WindowManager.class);
        for (View v : new View[]{frame, tab}) {
            if (v == null) continue;
            try {
                wm.removeView(v);
            } catch (RuntimeException ignored) {
            }
        }
        frame = null;
        tab = null;
        Log.i(TAG, "staff mode: frame down");
    }

    private WindowManager.LayoutParams frameParams() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_NAVIGATION_BAR_PANEL,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.setFitInsetsTypes(0);
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        lp.setTitle("AioStaffFrame");
        return lp;
    }

    private WindowManager.LayoutParams tabParams() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_NAVIGATION_BAR_PANEL,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = 0; // hangs from the top edge, over the middle of the status bar
        lp.setFitInsetsTypes(0);
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        lp.setTitle("AioStaffTab");
        return lp;
    }

    private View buildFrame() {
        View f = new View(ctx);
        GradientDrawable border = new GradientDrawable();
        border.setColor(Color.TRANSPARENT);
        border.setStroke(dp(3), C_CORAL);
        f.setBackground(border);
        f.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        breathe = ObjectAnimator.ofFloat(f, View.ALPHA, 1f, 0.55f);
        breathe.setDuration(1500);
        breathe.setRepeatMode(ValueAnimator.REVERSE);
        breathe.setRepeatCount(ValueAnimator.INFINITE);
        breathe.start();
        return f;
    }

    private View buildTab() {
        LinearLayout t = new LinearLayout(ctx);
        t.setOrientation(LinearLayout.HORIZONTAL);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(14), 0, dp(14), 0);
        t.setMinimumHeight(dp(26));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_CORAL);
        float r = dp(12);
        bg.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r}); // square on top: it hangs from the edge
        t.setBackground(bg);
        t.setContentDescription("Staff mode. Lock again");
        t.setOnClickListener(x -> onBack.run());

        View dot = new View(ctx);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(Color.WHITE);
        dot.setBackground(d);
        t.addView(dot, new LinearLayout.LayoutParams(dp(6), dp(6)));
        pulse = ObjectAnimator.ofFloat(dot, View.ALPHA, 1f, 0.35f);
        pulse.setDuration(1000);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.start();

        t.addView(text("Staff mode", 1f), margins(dp(8), 0));
        t.addView(text("·", 0.55f), margins(dp(8), dp(8)));
        t.addView(text("Lock again", 1f), margins(0, 0));
        return t;
    }

    private TextView text(String s, float alpha) {
        TextView v = new TextView(ctx);
        v.setText(s);
        v.setTextColor(Color.WHITE);
        v.setAlpha(alpha);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        v.setTypeface(Typeface.create("aio-sans-medium", Typeface.NORMAL));
        v.setSingleLine(true);
        v.setIncludeFontPadding(false);
        return v;
    }

    private static LinearLayout.LayoutParams margins(int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = left;
        lp.rightMargin = right;
        return lp;
    }

    private int dp(int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }
}
