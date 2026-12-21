package com.dinelink.staff;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.dinelink.core.ui.Ui;
import com.dinelink.staff.databinding.ActivityOwnerBinding;

/**
 * The owner's admin screens. The drawer switches between pages; sub-pages (edit a dish,
 * categories, import, QR codes) open on top and the back button returns.
 */
public class OwnerActivity extends AppCompatActivity {

    private ActivityOwnerBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!StaffSession.requireStaff(this)) return;
        if (!StaffSession.isOwner()) { // only the owner may be here
            StaffSession.signOut(this);
            return;
        }
        b = ActivityOwnerBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        Ui.applyInsets(this, R.color.pine_800, true);

        // Toolbar icon: hamburger (opens the drawer) on main pages, back arrow on sub-pages
        b.toolbar.setNavigationOnClickListener(v -> {
            if (getSupportFragmentManager().getBackStackEntryCount() > 0) back();
            else b.drawer.openDrawer(GravityCompat.START);
        });
        getSupportFragmentManager().addOnBackStackChangedListener(this::updateToolbarIcon);
        TextView avatar = b.navView.getHeaderView(0).findViewById(R.id.headerAvatar);
        TextView name = b.navView.getHeaderView(0).findViewById(R.id.headerName);
        avatar.setText(StaffSession.me.initials());
        name.setText(StaffSession.name());

        b.navView.setNavigationItemSelectedListener(this::onDrawerItem);

        // Back closes the drawer first
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (b.drawer.isDrawerOpen(GravityCompat.START)) {
                    b.drawer.closeDrawer(GravityCompat.START);
                } else if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
                    getSupportFragmentManager().popBackStack();
                } else {
                    finish();
                }
            }
        });

        if (savedInstanceState == null) {
            b.navView.setCheckedItem(R.id.nav_menu);
            showPage(new MenuManagementFragment(), "Menu");
        }
    }

    private boolean onDrawerItem(MenuItem item) {
        int id = item.getItemId();
        b.drawer.closeDrawer(GravityCompat.START);
        if (id == R.id.nav_waiter_view) {
            startActivity(new Intent(this, WaiterActivity.class));
            return false;
        } else if (id == R.id.nav_kitchen_view) {
            startActivity(new Intent(this, KitchenActivity.class));
            return false;
        } else if (id == R.id.nav_sign_out) {
            StaffSession.signOut(this);
            return false;
        }
        if (id == R.id.nav_tables) showPage(new TablesFragment(), "Tables");
        else if (id == R.id.nav_staff) showPage(new StaffManagementFragment(), "Staff");
        else if (id == R.id.nav_dashboard) showPage(new DashboardFragment(), "Dashboard");
        else if (id == R.id.nav_deals) showPage(new DealsFragment(), "Deals");
        else if (id == R.id.nav_settings) showPage(new SettingsFragment(), "Settings");
        else showPage(new MenuManagementFragment(), "Menu");
        return true;
    }

    /** A main page from the drawer (clears any sub-pages). */
    private void showPage(Fragment f, String title) {
        getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commit();
        b.toolbar.setTitle(title);
    }

    /** A sub-page on top of the current page. */
    public void push(Fragment f) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, f)
                .addToBackStack(null)
                .commit();
    }

    /** Closes the sub-page and returns to the page below it. */
    public void back() {
        getSupportFragmentManager().popBackStack();
    }

    /** Shows a back arrow while a sub-page is open, otherwise the hamburger (drawer) icon. */
    private void updateToolbarIcon() {
        boolean onSubPage = getSupportFragmentManager().getBackStackEntryCount() > 0;
        b.toolbar.setNavigationIcon(onSubPage ? R.drawable.ic_arrow_back : R.drawable.ic_menu);
        b.toolbar.setNavigationContentDescription(onSubPage ? "Back" : getString(R.string.drawer_open));
        b.toolbar.setNavigationIconTint(Ui.color(this, R.color.saffron));
    }
}
