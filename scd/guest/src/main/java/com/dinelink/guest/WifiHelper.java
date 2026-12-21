package com.dinelink.guest;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import com.dinelink.core.ui.Ui;

/** Wi-Fi card on the Orders screen: copies the table's Wi-Fi password to the clipboard. */
public final class WifiHelper {
    private WifiHelper() { }

    /** Puts the password on the clipboard so the guest can paste it in the phone's Wi-Fi settings. */
    public static void copyPassword(Context context, String password) {
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Wi-Fi password", password));
        }
        Ui.toast(context, "Password copied");
    }
}
