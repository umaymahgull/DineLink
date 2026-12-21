package com.dinelink.guest;

import com.dinelink.core.data.AuthRepository;
import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Prefs;
import com.dinelink.guest.databinding.ActivityWelcomeBinding;
import com.dinelink.staff.StaffLaunchActivity;
import com.google.firebase.auth.FirebaseUser;

/**
 * Launcher screen of the one DineLink app. Three doors:
 *   Guest    : new in the restaurant, no account. Goes to "find your table".
 *   Customer : regular customers with an account (email or Google).
 *   Staff    : waiter, kitchen and owner (their accounts need the owner's approval).
 * The choice is remembered, so a returning person skips this screen. "Sign out" brings it back.
 */
public class WelcomeActivity extends AppCompatActivity {

    /** Pass true to always show the welcome screen (after sign out or "Switch sign in"). */
    public static final String EXTRA_FORCE = "forceWelcome";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!getIntent().getBooleanExtra(EXTRA_FORCE, false) && openRememberedDoor()) {
            finish();
            return;
        }

        ActivityWelcomeBinding b = ActivityWelcomeBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        Ui.applyInsets(this, R.color.pine_800, true);

        b.guestButton.setOnClickListener(v -> {
            Prefs.putString(this, Prefs.MODE, Prefs.MODE_GUEST);
            startActivity(new Intent(this, EntryActivity.class));
            finish();
        });
        b.customerButton.setOnClickListener(v -> startActivity(new Intent(this, CustomerAuthActivity.class)));
        b.staffButton.setOnClickListener(v -> startActivity(new Intent(this, StaffLaunchActivity.class)));
    }

    /** Returning person: go straight to where they belong. Returns true if a screen was opened. */
    private boolean openRememberedDoor() {
        String mode = Prefs.getString(this, Prefs.MODE);
        if (mode == null) return false;
        FirebaseUser user = AuthRepository.user();
        boolean signedIn = user != null && !user.isAnonymous();
        if (Prefs.MODE_STAFF.equals(mode) && signedIn) {
            startActivity(new Intent(this, StaffLaunchActivity.class));
            return true;
        }
        if (Prefs.MODE_CUSTOMER.equals(mode) && signedIn) {
            startActivity(new Intent(this, EntryActivity.class));
            return true;
        }
        if (Prefs.MODE_GUEST.equals(mode)) {
            startActivity(new Intent(this, EntryActivity.class));
            return true;
        }
        return false;
    }
}
