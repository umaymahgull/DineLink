package com.dinelink.staff;

import com.dinelink.core.data.ConfigRepository;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.dinelink.core.data.DemoDataSeeder;
import com.dinelink.core.model.PrivateConfig;
import com.dinelink.core.model.Restaurant;
import com.dinelink.core.ui.BaseFragment;
import com.dinelink.core.ui.Ui;
import com.dinelink.staff.databinding.FragmentSettingsBinding;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Owner settings. config/restaurant is readable by everyone (guests need tax and tips);
 * config/private (Wi-Fi, PIN switch) is staff only.
 */
public class SettingsFragment extends BaseFragment {

    private FragmentSettingsBinding b;
    private boolean restaurantLoaded = false;
    private boolean privateLoaded = false;
    private Restaurant latestRestaurant = new Restaurant();
    private PrivateConfig latestPrivate = new PrivateConfig();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentSettingsBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        b.saveButton.setOnClickListener(v -> save());
        b.seedButton.setOnClickListener(v -> confirmSeed());

        // Fill the form once (don't overwrite what the owner is typing on later updates)
        listen(ConfigRepository.observeRestaurant(r -> {
            latestRestaurant = r;
            if (restaurantLoaded || b == null) return;
            restaurantLoaded = true;
            fillRestaurant(r);
        }));
        listen(ConfigRepository.observePrivate(p -> {
            latestPrivate = p;
            if (privateLoaded || b == null) return;
            privateLoaded = true;
            fillPrivate(p);
        }));
    }

    private void fillPrivate(PrivateConfig p) {
        b.wifiNameInput.setText(p.wifiSsid);
        b.wifiPasswordInput.setText(p.wifiPassword);
        b.pinSwitch.setChecked(p.requirePin);
    }

    private void fillRestaurant(Restaurant r) {
        b.nameInput.setText(r.name);
        b.addressInput.setText(r.address);
        b.taxInput.setText(String.valueOf(r.taxPercent));
        b.serviceInput.setText(String.valueOf(r.serviceChargePercent));
        StringBuilder tips = new StringBuilder();
        for (Integer t : r.tipOptions) {
            if (tips.length() > 0) tips.append(", ");
            tips.append(t);
        }
        b.tipsInput.setText(tips.toString());
        b.bankInput.setText(r.bankDetails);
    }

    private void save() {
        String name = Ui.text(b.nameInput);
        int tax = Ui.parseInt(Ui.text(b.taxInput), -1);
        int service = Ui.parseInt(Ui.text(b.serviceInput), -1);
        if (name.isEmpty()) { Ui.toast(getContext(), "Enter the restaurant name."); return; }
        if (tax < 0 || tax > 50 || service < 0 || service > 50) {
            Ui.toast(getContext(), "Tax and service charge must be 0 to 50 %.");
            return;
        }
        List<Integer> tips = new ArrayList<>();
        for (String part : Ui.text(b.tipsInput).split(",")) {
            int t = Ui.parseInt(part.trim(), -1);
            if (t < 0 || t > 50) {
                Ui.toast(getContext(), "Tip presets must be numbers from 0 to 50, separated by commas.");
                return;
            }
            if (!tips.contains(t)) tips.add(t);
        }
        if (tips.isEmpty() || tips.size() > 4) {
            Ui.toast(getContext(), "Give 1 to 4 tip presets.");
            return;
        }

        Map<String, Object> restaurant = new HashMap<>();
        restaurant.put("name", name);
        restaurant.put("address", Ui.text(b.addressInput));
        restaurant.put("currency", "PKR");
        restaurant.put("taxPercent", tax);
        restaurant.put("serviceChargePercent", service);
        restaurant.put("tipOptions", tips);
        restaurant.put("bankDetails", Ui.text(b.bankInput));

        Map<String, Object> priv = new HashMap<>();
        priv.put("wifiSsid", Ui.text(b.wifiNameInput));
        priv.put("wifiPassword", Ui.text(b.wifiPasswordInput));
        priv.put("requirePin", b.pinSwitch.isChecked());

        b.saveButton.setEnabled(false);
        Tasks.whenAll(ConfigRepository.saveRestaurant(restaurant), ConfigRepository.savePrivate(priv))
                .addOnCompleteListener(t -> {
                    if (b != null) b.saveButton.setEnabled(true);
                    Ui.toast(getContext(), t.isSuccessful() ? "Settings saved." : "Could not save. Check the internet.");
                });
    }

    private void confirmSeed() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Load demo data?")
                .setMessage("This writes the Dera Kitchen demo: restaurant settings, 6 categories, 15 dishes, 12 tables and 3 deals. Dishes and deals with the same ids are reset.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Load", (d, w) -> {
                    b.seedButton.setEnabled(false);
                    DemoDataSeeder.seed().addOnCompleteListener(t -> {
                        if (b != null) {
                            b.seedButton.setEnabled(true);
                            // Show the demo settings that were just written
                            fillRestaurant(latestRestaurant);
                            fillPrivate(latestPrivate);
                        }
                        Ui.toast(getContext(), t.isSuccessful() ? "Demo data loaded." : "Could not load the demo data.");
                    });
                })
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
