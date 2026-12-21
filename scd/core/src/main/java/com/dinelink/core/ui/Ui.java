package com.dinelink.core.ui;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/** Small UI helpers used everywhere. */
public final class Ui {
    private Ui() { }

    public static int dp(Context c, int dp) {
        return Math.round(dp * c.getResources().getDisplayMetrics().density);
    }

    public static void toast(Context c, String msg) {
        if (c != null) Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    }

    public static int color(Context c, int colorRes) {
        return ContextCompat.getColor(c, colorRes);
    }

    public static void show(View v, boolean visible) {
        v.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    public static void hideKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) v.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    /**
     * Android 15+ draws apps "edge to edge" (behind the status and navigation bars).
     * This pads the screen so nothing hides behind them, and also lifts it above the keyboard.
     *
     * @param barColorRes colour shown behind the status bar
     * @param darkBar     true when that colour is dark (so the clock and icons turn white)
     */
    public static void applyInsets(Activity activity, int barColorRes, boolean darkBar) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        View content = activity.findViewById(android.R.id.content);
        activity.getWindow().getDecorView().setBackgroundColor(color(activity, barColorRes));
        WindowInsetsControllerCompat ctl = WindowCompat.getInsetsController(activity.getWindow(),
                activity.getWindow().getDecorView());
        ctl.setAppearanceLightStatusBars(!darkBar);
        ctl.setAppearanceLightNavigationBars(!darkBar);
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });
    }

    /** True when the phone is in dark mode. */
    public static boolean isNight(Context c) {
        int mode = c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return mode == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    /** Reads an int from a text field; returns fallback when empty or not a number. */
    public static int parseInt(CharSequence text, int fallback) {
        if (text == null) return fallback;
        try {
            return Integer.parseInt(text.toString().replace(",", "").trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static String text(com.google.android.material.textfield.TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    /** "Dairy" from "dairy". */
    public static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.substring(0, 1).toUpperCase(java.util.Locale.US) + s.substring(1).replace('_', ' ');
    }
}
