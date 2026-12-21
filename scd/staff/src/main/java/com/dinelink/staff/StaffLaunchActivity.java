package com.dinelink.staff;

import com.dinelink.core.data.UserRepository;
import com.dinelink.core.data.AuthRepository;
import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.dinelink.core.model.AppUser;
import com.dinelink.core.model.Role;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Prefs;
import com.dinelink.staff.databinding.ActivityStaffLaunchBinding;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;

/**
 * Start screen of the staff app. It watches users/{uid} and sends each role to its screen:
 * pending -> "Waiting for the owner", waiter -> floor map, kitchen -> kitchen board, owner -> admin.
 * The role is read live, so a pending account moves on by itself once the owner approves it.
 */
public class StaffLaunchActivity extends AppCompatActivity {

    private ListenerRegistration userListener;
    private String shownScreen = "";

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityStaffLaunchBinding b = ActivityStaffLaunchBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        Ui.applyInsets(this, R.color.pine_800, true);
        b.backButton.setOnClickListener(v -> backToWelcome());

        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
        route();
    }

    /** Called at start and after every sign in / registration. */
    public void route() {
        if (userListener != null) userListener.remove();
        FirebaseUser user = AuthRepository.user();
        if (user == null || user.isAnonymous()) {
            // Guest sessions do not belong in the staff app
            if (user != null) AuthRepository.signOut();
            show(new AuthFragment(), "auth");
            return;
        }
        userListener = UserRepository.observeUser(user.getUid(), this::onUser);
    }

    private void onUser(AppUser u) {
        if (u == null) {
            // Account exists in Auth but has no users doc (e.g. registration was interrupted)
            // Ask the server first, so a slow or offline cache never overwrites a real account.
            FirebaseUser fu = AuthRepository.user();
            if (fu == null) return;
            UserRepository.getUserFromServer(fu.getUid())
                    .addOnSuccessListener(doc -> {
                        if (!doc.exists()) {
                            String name = fu.getDisplayName() != null ? fu.getDisplayName() : "";
                            AuthRepository.createPendingDoc(name, fu.getEmail());
                        }
                    });
            return;
        }
        StaffSession.me = u;
        String role = u.role == null ? Role.PENDING : u.role;
        if (Role.WAITER.equals(role) || Role.KITCHEN.equals(role) || Role.OWNER.equals(role) || Role.PENDING.equals(role)) {
            Prefs.putString(this, Prefs.MODE, Prefs.MODE_STAFF);   // the welcome screen opens staff straight away next time
        }
        // Waiters and the owner get a phone notification whenever the kitchen marks food ready
        if (Role.WAITER.equals(role) || Role.OWNER.equals(role)) ReadyOrderNotifier.start(this);

        switch (role) {
            case Role.WAITER:
            case Role.KITCHEN:
            case Role.OWNER:
                open(StaffHomeActivity.class);   // choose Waiter / Kitchen / Owner dashboard
                break;
            case Role.PENDING:
                show(PendingFragment.newInstance(u.email), "pending");
                break;
            default:
                // A guest account signed in here: not allowed
                Ui.toast(this, "This account is not a staff account. Use Customer sign in instead.");
                StaffSession.me = null;
                AuthRepository.signOut();
                show(new AuthFragment(), "auth");
        }
    }

    private void show(Fragment f, String name) {
        if (name.equals(shownScreen) || isFinishing()) return;
        shownScreen = name;
        getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commitAllowingStateLoss();
    }

    private void open(Class<?> activity) {
        if (userListener != null) userListener.remove();
        userListener = null;
        startActivity(new Intent(this, activity));
        finish();
    }

    /** Back arrow: show the app's welcome screen again (the staff account stays signed in). */
    private void backToWelcome() {
        if (userListener != null) userListener.remove();
        userListener = null;
        Intent i = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (i != null) {
            i.putExtra("forceWelcome", true);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
        }
        finish();
    }

    /** Pending screen: "Sign out" returns to the welcome screen. */
    public void signOut() {
        if (userListener != null) userListener.remove();
        userListener = null;
        StaffSession.signOut(this);
    }

    @Override
    protected void onDestroy() {
        if (userListener != null) userListener.remove();
        super.onDestroy();
    }
}
