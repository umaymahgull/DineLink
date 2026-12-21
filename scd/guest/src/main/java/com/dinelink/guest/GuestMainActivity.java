package com.dinelink.guest;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.dinelink.core.model.Deal;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.ui.Ui;
import com.dinelink.guest.databinding.ActivityGuestMainBinding;
import com.google.android.material.badge.BadgeDrawable;

/**
 * Hosts every guest screen. The bottom tabs swap fragments in "container".
 * Join, Cart, History and Favourites are full-screen pages without the tabs.
 */
public class GuestMainActivity extends AppCompatActivity {

    public static final String EXTRA_TABLE_ID = "tableId";

    private ActivityGuestMainBinding b;
    private GuestViewModel vm;
    private boolean firstScreenChosen = false;

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityGuestMainBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        Ui.applyInsets(this, R.color.pine_800, true);

        String tableId = getIntent().getStringExtra(EXTRA_TABLE_ID);
        if (tableId == null) {
            startActivity(new Intent(this, EntryActivity.class));
            finish();
            return;
        }

        vm = new ViewModelProvider(this).get(GuestViewModel.class);
        vm.start(tableId);

        b.bottomNav.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });
        b.bottomNav.setOnItemReselectedListener(item -> { });

        getSupportFragmentManager().addOnBackStackChangedListener(this::updateBottomNav);

        // Phone back button: close a full-screen page first, then go back to the Menu tab,
        // and only then leave the app.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
                    getSupportFragmentManager().popBackStack();
                } else if (b.bottomNav.getVisibility() == View.VISIBLE
                        && b.bottomNav.getSelectedItemId() != R.id.nav_menu) {
                    backToMenuTab();
                } else {
                    setEnabled(false);                          // let Android do the normal back
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        if (savedInstanceState != null) {
            firstScreenChosen = true; // fragments are restored by Android
            updateBottomNav();
        } else {
            // Wait until we know whether we already joined this table
            vm.membership.observe(this, state -> {
                if (firstScreenChosen || GuestViewModel.CHECKING.equals(state)) return;
                firstScreenChosen = true;
                if (GuestViewModel.MEMBER.equals(state)) showMainTabs(R.id.nav_menu);
                else showJoin();
            });
        }

        vm.orders.observe(this, list -> updateOrdersBadge());

        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    // ------------------------------------------------------------------ navigation

    private void showJoin() {
        getSupportFragmentManager().popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, new JoinTableFragment(), "join")
                .commit();
        b.bottomNav.setVisibility(View.GONE);
    }

    /** Called after joining, or for "Browse menu only". */
    public void showMainTabs(int tabId) {
        b.bottomNav.setVisibility(View.VISIBLE);
        if (b.bottomNav.getSelectedItemId() == tabId) showTab(tabId);
        else b.bottomNav.setSelectedItemId(tabId);
    }

    private void showTab(int itemId) {
        Fragment f;
        if (itemId == R.id.nav_orders) f = new OrdersFragment();
        else if (itemId == R.id.nav_bill) f = new BillFragment();
        else if (itemId == R.id.nav_account) f = new AccountFragment();
        else f = new MenuFragment();
        getSupportFragmentManager().popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commit();
        b.bottomNav.setVisibility(View.VISIBLE);
    }

    /** Opens a full-screen page on top (back returns to the tab). */
    private void push(Fragment f) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, f)
                .addToBackStack(null)
                .commit();
        b.bottomNav.setVisibility(View.GONE);
    }

    private void updateBottomNav() {
        boolean onPage = getSupportFragmentManager().getBackStackEntryCount() > 0;
        boolean onJoin = getSupportFragmentManager().findFragmentByTag("join") != null
                && getSupportFragmentManager().findFragmentByTag("join").isVisible();
        b.bottomNav.setVisibility(onPage || onJoin ? View.GONE : View.VISIBLE);
    }

    /** Back arrow on the Orders, Bill and Account tabs. */
    public void backToMenuTab() {
        showMainTabs(R.id.nav_menu);
    }

    public void openCart() { push(new CartFragment()); }
    public void openHistory() { push(HistoryFragment.newInstance(HistoryFragment.MODE_HISTORY)); }
    public void openFavourites() { push(HistoryFragment.newInstance(HistoryFragment.MODE_FAVOURITES)); }

    public void openItem(MenuItem item) {
        ItemDetailBottomSheet.newInstance(item.id).show(getSupportFragmentManager(), "item");
    }

    /** Opens the deal details sheet (tap on a deal card). */
    public void openDeal(Deal deal) {
        DealDetailBottomSheet.newInstance(deal.id).show(getSupportFragmentManager(), "deal");
    }

    public void openCallWaiter() {
        if (!vm.canOrder()) {
            Ui.toast(this, "Join your table to call the waiter.");
            return;
        }
        new CallWaiterBottomSheet().show(getSupportFragmentManager(), "call");
    }

    /** Back to "Find your table". */
    public void findAnotherTable() {
        Intent i = new Intent(this, EntryActivity.class);
        i.putExtra(EntryActivity.EXTRA_FIND_TABLE, true);
        startActivity(i);
        finish();
    }

    private void updateOrdersBadge() {
        int n = vm.activeOrderCount();
        BadgeDrawable badge = b.bottomNav.getOrCreateBadge(R.id.nav_orders);
        badge.setVisible(n > 0);
        badge.setNumber(n);
        badge.setBackgroundColor(Ui.color(this, R.color.saffron));
        badge.setBadgeTextColor(0xFF2A1A00);
    }
}
