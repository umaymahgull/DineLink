package com.dinelink.core;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.dinelink.core.util.NotificationHelper;
import com.dinelink.core.util.Prefs;

/** Runs once when either app starts. */
public class DineLinkApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        NotificationHelper.createChannel(this);
        // Dark theme switch from the guest Account screen (default: follow the phone)
        String mode = Prefs.getString(this, Prefs.DARK_MODE);
        if ("on".equals(mode)) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        else if ("off".equals(mode)) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
    }
}
