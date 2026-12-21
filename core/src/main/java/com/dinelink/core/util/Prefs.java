package com.dinelink.core.util;

import android.content.Context;
import android.content.SharedPreferences;

/** Small phone-only settings, stored in the "dinelink_prefs" file (Section 5). */
public final class Prefs {
    private Prefs() { }

    public static final String FILE = "dinelink_prefs";
    public static final String LAST_TABLE_ID = "lastTableId";
    public static final String LAST_SESSION_ID = "lastSessionId";
    public static final String REFERRER_HANDLED = "referrerHandled";
    public static final String CART_JSON = "cartJson";
    public static final String DARK_MODE = "darkMode";
    public static final String REVIEWED_PREFIX = "reviewed_";

    /** Which door the person chose on the welcome screen: guest, customer or staff. Cleared on sign out. */
    public static final String MODE = "appMode";
    public static final String MODE_GUEST = "guest";
    public static final String MODE_CUSTOMER = "customer";
    public static final String MODE_STAFF = "staff";

    public static SharedPreferences get(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static String getString(Context c, String key) {
        return get(c).getString(key, null);
    }

    public static void putString(Context c, String key, String value) {
        get(c).edit().putString(key, value).apply();
    }

    public static boolean getBool(Context c, String key) {
        return get(c).getBoolean(key, false);
    }

    public static void putBool(Context c, String key, boolean value) {
        get(c).edit().putBoolean(key, value).apply();
    }
}
