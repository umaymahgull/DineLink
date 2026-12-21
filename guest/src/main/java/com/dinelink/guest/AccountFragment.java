package com.dinelink.guest;

import com.dinelink.core.data.UserRepository;
import com.dinelink.core.data.AuthRepository;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.dinelink.core.model.Allergen;
import com.dinelink.core.model.AppUser;
import com.dinelink.core.ui.StatusChip;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Prefs;
import com.dinelink.guest.databinding.FragmentAccountBinding;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.List;

/** Account tab: profile, Google link, allergens I avoid, history, favourites, dark theme, sign out. */
public class AccountFragment extends Fragment {

    private FragmentAccountBinding b;
    private GuestViewModel vm;
    private boolean chipsBuilt = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentAccountBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        // Back arrow: return to the Menu tab
        b.backButton.setOnClickListener(v -> ((GuestMainActivity) requireActivity()).backToMenuTab());

        vm = new ViewModelProvider(requireActivity()).get(GuestViewModel.class);
        GuestMainActivity host = (GuestMainActivity) requireActivity();

        b.historyRow.setOnClickListener(v -> host.openHistory());
        b.favouritesRow.setOnClickListener(v -> host.openFavourites());
        b.signOutRow.setOnClickListener(v -> confirmSignOut());
        b.googleButton.setOnClickListener(v -> linkGoogle());
        // Customer sign in (email or Google). EXTRA_UPGRADE keeps this guest's table and history.
        b.customerButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomerAuthActivity.class)
                .putExtra(CustomerAuthActivity.EXTRA_UPGRADE, true)));

        b.darkSwitch.setChecked(Ui.isNight(requireContext()));
        b.darkSwitch.setOnCheckedChangeListener((sw, on) -> {
            Prefs.putString(requireContext(), Prefs.DARK_MODE, on ? "on" : "off");
            AppCompatDelegate.setDefaultNightMode(on ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        });

        vm.me.observe(getViewLifecycleOwner(), this::render);
    }

    private void render(AppUser u) {
        FirebaseUser fu = AuthRepository.user();
        boolean linked = fu != null && !fu.isAnonymous();
        String name = u != null && u.displayName != null ? u.displayName : vm.myName();
        b.nameText.setText(name);
        b.avatar.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
        b.subText.setText(linked ? (fu.getEmail() != null ? fu.getEmail() : "Google account")
                : "Not signed in. Orders stay on this phone.");
        StatusChip.apply(b.accountChip, linked ? "customer" : "guest");
        Ui.show(b.googleCard, !linked);

        if (!chipsBuilt && u != null) {
            chipsBuilt = true;
            b.allergenChips.removeAllViews();
            for (String a : Allergen.ALL) {
                Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_filter_chip, b.allergenChips, false);
                chip.setText(Ui.capitalize(a));
                chip.setChecked(u.allergenAvoid != null && u.allergenAvoid.contains(a));
                chip.setOnCheckedChangeListener((c, checked) -> saveAllergens());
                chip.setTag(a);
                b.allergenChips.addView(chip);
            }
        }
    }

    private void saveAllergens() {
        List<String> avoid = new ArrayList<>();
        for (int i = 0; i < b.allergenChips.getChildCount(); i++) {
            Chip c = (Chip) b.allergenChips.getChildAt(i);
            if (c.isChecked()) avoid.add((String) c.getTag());
        }
        UserRepository.setAllergenAvoid(vm.getUid(), avoid);
    }

    private void linkGoogle() {
        GoogleSignInHelper.link(requireActivity(), new GoogleSignInHelper.Callback() {
            @Override
            public void onLinked(String name, String email) {
                Ui.toast(getContext(), "Google account linked. Your history is kept.");
                AuthRepository.becomeCustomer(name == null ? "Customer" : name, email == null ? "" : email);
                if (getContext() != null) Prefs.putString(getContext(), Prefs.MODE, Prefs.MODE_CUSTOMER);
                if (b != null) render(vm.me.getValue());
            }

            @Override
            public void onCollision(AuthCredential credential) {
                if (!isAdded()) return;
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Switch to this Google account?")
                        .setMessage("That account is already linked to another guest profile. We can switch you to it. "
                                + "You will need to join the table again. Orders you placed so far stay under your guest account.")
                        .setNegativeButton("Stay as guest", null)
                        .setPositiveButton("Switch account", (d, w) -> AuthRepository.auth()
                                .signInWithCredential(credential)
                                .addOnSuccessListener(r -> {
                                    AuthRepository.becomeCustomer(
                                            r.getUser() != null && r.getUser().getDisplayName() != null ? r.getUser().getDisplayName() : "Customer",
                                            r.getUser() != null && r.getUser().getEmail() != null ? r.getUser().getEmail() : "");
                                    if (getContext() != null) Prefs.putString(getContext(), Prefs.MODE, Prefs.MODE_CUSTOMER);
                                    restartAtTable();
                                })
                                .addOnFailureListener(e -> Ui.toast(getContext(), "Could not switch accounts.")))
                        .show();
            }

            @Override
            public void onError(String message) {
                Ui.toast(getContext(), message);
            }
        });
    }

    private void confirmSignOut() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Sign out?")
                .setMessage("You will return to the welcome screen.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Sign out", (d, w) -> {
                    AuthRepository.signOut();
                    Prefs.putString(requireContext(), Prefs.LAST_SESSION_ID, null);
                    Prefs.putString(requireContext(), Prefs.MODE, null);
                    Intent welcome = new Intent(requireContext(), WelcomeActivity.class);
                    welcome.putExtra(WelcomeActivity.EXTRA_FORCE, true);
                    welcome.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(welcome);
                })
                .show();
    }

    /** Starts over at the same table with the new account. */
    private void restartAtTable() {
        if (!isAdded()) return;
        Intent i = new Intent(requireContext(), EntryActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
