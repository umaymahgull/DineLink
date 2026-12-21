package com.dinelink.staff;

import com.dinelink.core.data.AuthRepository;
import android.app.Activity;
import android.content.Intent;

import com.dinelink.core.model.AppUser;
import com.dinelink.core.model.Role;
import android.view.View;

import androidx.appcompat.widget.PopupMenu;

/**
 * Remembers who is signed in on this staff phone (filled by StaffLaunchActivity).
 * If Android killed the app in the background, "me" is null again, so each staff
 * screen calls {@link #requireStaff(Activity)} and goes back to the start screen.
 */
public final class StaffSession {
    private static final int MENU_GO_BACK = 1;
    private static final int MENU_SIGN_OUT = 2;
    private StaffSession() { }

    public static AppUser me;

    /** True for the owner, who may also use the waiter and kitchen screens. */
    public static boolean isOwner() {
        return me != null && Role.OWNER.equals(me.role);
    }

    public static String uid() {
        return me == null ? null : me.uid;
    }

    public static String name() {
        if (me == null) return "Staff";
        return me.displayName != null && !me.displayName.isEmpty() ? me.displayName : me.email;
    }

    /** First name only, for "Bilal, evening shift". */
    public static String firstName() {
        String n = name();
        int space = n.indexOf(' ');
        return space > 0 ? n.substring(0, space) : n;
    }

    /** Returns false (and restarts the app at the sign-in check) when nobody is signed in. */
    public static boolean requireStaff(Activity activity) {
        if (me != null && AuthRepository.user() != null) return true;
        Intent i = new Intent(activity, StaffLaunchActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(i);
        activity.finish();
        return false;
    }

    /** Signs out and goes back to the welcome screen (the app's launcher screen). */
    /**
     * Tap on the initials / menu button of the waiter and kitchen screens:
     * "Go back" (closes the screen) or "Sign out".
     *
     * @param activity the waiter or kitchen screen
     * @param anchor   the view the menu opens from
     */
    public static void showAccountMenu(Activity activity, View anchor) {
        PopupMenu menu = new PopupMenu(activity, anchor);
        menu.getMenu().add(0, MENU_GO_BACK, 0, "Go back");
        menu.getMenu().add(0, MENU_SIGN_OUT, 1, "Sign out");
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == MENU_GO_BACK) activity.finish();
            else signOut(activity);
            return true;
        });
        menu.show();
    }

    public static void signOut(Activity activity) {
        me = null;
        ReadyOrderNotifier.stop();
        AuthRepository.signOut();
        com.dinelink.core.util.Prefs.putString(activity, com.dinelink.core.util.Prefs.MODE, null);
        Intent i = activity.getPackageManager().getLaunchIntentForPackage(activity.getPackageName());
        if (i == null) i = new Intent(activity, StaffLaunchActivity.class);
        i.putExtra("forceWelcome", true);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(i);
        activity.finish();
    }
}
