package com.dinelink.staff;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.dinelink.core.model.Role;
import com.dinelink.core.ui.Ui;
import com.dinelink.staff.databinding.ActivityStaffHomeBinding;
import com.dinelink.staff.databinding.ItemStaffDashboardCardBinding;

/**
 * First screen after a staff member signs in: one big card per dashboard.
 *   Waiter         -> WaiterActivity  (floor map, orders, calls)
 *   Kitchen        -> KitchenActivity (cooking board)
 *   Owner / Admin  -> OwnerActivity   (menu, tables, staff, dashboard, deals, settings)
 *
 * Who may open what:
 *   owner   -> all three cards
 *   waiter  -> Waiter only
 *   kitchen -> Kitchen only
 * The other cards stay visible but greyed out with "Only for ..." so the person sees the whole app.
 * The owner's hamburger menu still offers "Waiter view" and "Kitchen view" as before.
 */
public class StaffHomeActivity extends AppCompatActivity {

    private ActivityStaffHomeBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!StaffSession.requireStaff(this)) return;
        b = ActivityStaffHomeBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        Ui.applyInsets(this, R.color.pine_800, true);

        String role = StaffSession.me.role;
        b.helloText.setText("Hello, " + StaffSession.firstName());
        b.roleText.setText("Signed in as " + Ui.capitalize(role));

        boolean isOwner = Role.OWNER.equals(role);
        boolean isWaiter = Role.WAITER.equals(role);
        boolean isKitchen = Role.KITCHEN.equals(role);

        setUpCard(b.waiterCard, R.drawable.ic_room_service, "Waiter",
                "Floor map, open tables, accept orders, serve food, answer calls",
                isOwner || isWaiter, "Only for waiters and the owner", WaiterActivity.class);
        setUpCard(b.kitchenCard, R.drawable.ic_cooking, "Kitchen",
                "Cooking board: start cooking and mark food ready",
                isOwner || isKitchen, "Only for kitchen staff and the owner", KitchenActivity.class);
        setUpCard(b.ownerCard, R.drawable.ic_bar_chart, "Owner / Admin",
                "Menu, tables and QR codes, staff, dashboard, deals, settings",
                isOwner, "Only for the owner", OwnerActivity.class);

        b.signOutButton.setOnClickListener(v -> StaffSession.signOut(this));
        b.backButton.setOnClickListener(v -> backToWelcome(this));
    }

    /** Fills one dashboard card and decides whether it can be opened. */
    private void setUpCard(ItemStaffDashboardCardBinding card, int iconRes, String title, String subtitle,
                           boolean allowed, String lockMessage, Class<? extends Activity> screen) {
        card.icon.setImageResource(iconRes);
        card.title.setText(title);
        card.subtitle.setText(subtitle);
        Ui.show(card.lockText, !allowed);
        card.lockText.setText(lockMessage);
        card.getRoot().setAlpha(allowed ? 1f : 0.5f);
        card.getRoot().setOnClickListener(v -> {
            if (allowed) startActivity(new Intent(this, screen));
            else Ui.toast(this, lockMessage + ".");
        });
    }

    /** Shows the app's welcome screen again (the staff account stays signed in). */
    static void backToWelcome(Activity activity) {
        Intent i = activity.getPackageManager().getLaunchIntentForPackage(activity.getPackageName());
        if (i != null) {
            i.putExtra("forceWelcome", true);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity.startActivity(i);
        }
        activity.finish();
    }
}
