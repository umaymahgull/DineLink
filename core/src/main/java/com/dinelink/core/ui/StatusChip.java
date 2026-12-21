package com.dinelink.core.ui;

import android.content.res.ColorStateList;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.dinelink.core.R;

/** Colours a small rounded label (uses @drawable/bg_pill) for an order, table or call status. */
public final class StatusChip {
    private StatusChip() { }

    public static void apply(TextView tv, String status) {
        int bg;
        int fg;
        String label;
        switch (status == null ? "" : status) {
            case "pending":           bg = R.color.saffron_soft; fg = R.color.saffron_dark; label = "Pending"; break;
            case "accepted":          bg = R.color.slate_soft;   fg = R.color.slate;        label = "Accepted"; break;
            case "cooking":           bg = R.color.chili_soft;   fg = R.color.chili;        label = "Cooking"; break;
            case "ready":             bg = R.color.leaf_soft;    fg = R.color.leaf;         label = "Ready"; break;
            case "served":            bg = R.color.tag_bg;       fg = R.color.ink_2;        label = "Served"; break;
            case "rejected":          bg = R.color.chili_soft;   fg = R.color.chili;        label = "Rejected"; break;
            case "cancelled":         bg = R.color.chili_soft;   fg = R.color.chili;        label = "Cancelled"; break;
            case "open":              bg = R.color.leaf_soft;    fg = R.color.leaf;         label = "Open"; break;
            case "closed":            bg = R.color.tag_bg;       fg = R.color.ink_2;        label = "Closed"; break;
            case "billing":
            case "payment_requested": bg = R.color.saffron_soft; fg = R.color.saffron_dark; label = "Billing"; break;
            case "paid":              bg = R.color.leaf_soft;    fg = R.color.leaf;         label = "Paid"; break;
            case "acknowledged":      bg = R.color.slate_soft;   fg = R.color.slate;        label = "On the way"; break;
            case "waiter":            bg = R.color.slate_soft;   fg = R.color.slate;        label = "Waiter"; break;
            case "kitchen":           bg = R.color.chili_soft;   fg = R.color.chili;        label = "Kitchen"; break;
            case "owner":             bg = R.color.leaf_soft;    fg = R.color.leaf;         label = "Owner"; break;
            case "guest":             bg = R.color.tag_bg;       fg = R.color.ink_2;        label = "Guest"; break;
            case "customer":          bg = R.color.saffron_soft; fg = R.color.saffron_dark; label = "Member"; break;
            default:                  bg = R.color.tag_bg;       fg = R.color.ink_2;        label = Ui.capitalize(status); break;
        }
        tv.setText(label);
        tv.setBackgroundResource(R.drawable.bg_pill);
        ViewCompat.setBackgroundTintList(tv, ColorStateList.valueOf(ContextCompat.getColor(tv.getContext(), bg)));
        tv.setTextColor(ContextCompat.getColor(tv.getContext(), fg));
    }
}
