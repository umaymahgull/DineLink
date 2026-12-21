package com.dinelink.staff;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.dinelink.core.ui.Ui;
import com.dinelink.staff.databinding.ActivityWaiterBinding;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.snackbar.Snackbar;

import java.util.Calendar;

/** The waiter app: Floor map, Orders queue and Calls, switched with the bottom tabs. */
public class WaiterActivity extends AppCompatActivity {

    private ActivityWaiterBinding b;
    private WaiterViewModel vm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!StaffSession.requireStaff(this)) return;
        b = ActivityWaiterBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        Ui.applyInsets(this, R.color.pine_800, true);

        vm = new ViewModelProvider(this).get(WaiterViewModel.class);

        b.subtitle.setText(StaffSession.firstName() + ", " + shiftName());
        b.avatar.setText(StaffSession.me.initials());
        b.avatar.setOnClickListener(v -> StaffSession.showAccountMenu(this, b.avatar));
        // Back arrow: same as the phone's back button (the owner returns to the owner screens)
        b.backButton.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        b.bottomNav.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });
        if (savedInstanceState == null) showTab(R.id.nav_floor);
        else updateTitle(b.bottomNav.getSelectedItemId());

        // Badges: pending orders and unanswered calls
        vm.pendingOrders.observe(this, list -> updateOrdersBadge());
        vm.readyOrders.observe(this, list -> updateOrdersBadge());

        // Kitchen marked food ready: show a message with a button that opens the Orders tab
        vm.readyAlert.observe(this, message -> {
            if (message == null) return;
            vm.readyAlert.setValue(null); // show it only once
            Snackbar.make(b.getRoot(), message, Snackbar.LENGTH_LONG)
                    .setAction("Serve", v -> b.bottomNav.setSelectedItemId(R.id.nav_orders))
                    .show();
        });
        vm.calls.observe(this, list -> setBadge(R.id.nav_calls, vm.openCallCount()));
    }

    private void showTab(int id) {
        Fragment f;
        if (id == R.id.nav_orders) f = new OrderQueueFragment();
        else if (id == R.id.nav_calls) f = new CallsFragment();
        else f = new FloorMapFragment();
        getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commit();
        updateTitle(id);
    }

    private void updateTitle(int id) {
        if (id == R.id.nav_orders) b.title.setText("Orders");
        else if (id == R.id.nav_calls) b.title.setText("Calls");
        else b.title.setText("Floor");
    }

    /** Orders tab badge = orders waiting to be accepted + food ready to serve. */
    private void updateOrdersBadge() {
        int pending = vm.pendingOrders.getValue() == null ? 0 : vm.pendingOrders.getValue().size();
        int ready = vm.readyOrders.getValue() == null ? 0 : vm.readyOrders.getValue().size();
        setBadge(R.id.nav_orders, pending + ready);
    }

    private void setBadge(int menuId, int count) {
        BadgeDrawable badge = b.bottomNav.getOrCreateBadge(menuId);
        badge.setVisible(count > 0);
        badge.setNumber(count);
        badge.setBackgroundColor(Ui.color(this, R.color.chili));
    }


    /** "morning shift", "afternoon shift" or "evening shift", from the phone clock. */
    private static String shiftName() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (h < 12) return "morning shift";
        if (h < 17) return "afternoon shift";
        return "evening shift";
    }
}
