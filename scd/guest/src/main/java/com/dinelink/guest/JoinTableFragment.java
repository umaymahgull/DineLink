package com.dinelink.guest;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.dinelink.core.data.AuthRepository;
import com.dinelink.core.model.DiningTable;
import com.dinelink.core.model.TableStatus;
import com.dinelink.core.ui.StatusChip;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.TimeFmt;
import com.dinelink.guest.databinding.FragmentJoinTableBinding;

import java.util.Locale;

/**
 * Join the table session (Section 8.2). States: loading, not found, closed (browse only),
 * open (name + PIN when required).
 */
public class JoinTableFragment extends Fragment {

    private FragmentJoinTableBinding b;
    private GuestViewModel vm;
    private boolean nameFilled = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentJoinTableBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(GuestViewModel.class);
        GuestMainActivity host = (GuestMainActivity) requireActivity();

        b.backButton.setOnClickListener(v -> host.findAnotherTable());
        b.findAnotherButton.setOnClickListener(v -> host.findAnotherTable());
        b.browseClosedButton.setOnClickListener(v -> host.showMainTabs(com.dinelink.guest.R.id.nav_menu));
        b.browseOnlyButton.setOnClickListener(v -> host.showMainTabs(com.dinelink.guest.R.id.nav_menu));
        b.joinButton.setOnClickListener(v -> join());

        vm.restaurant.observe(getViewLifecycleOwner(), r -> b.restaurantName.setText(r.name));
        vm.tableMissing.observe(getViewLifecycleOwner(), missing -> render());
        vm.table.observe(getViewLifecycleOwner(), t -> render());
        vm.me.observe(getViewLifecycleOwner(), u -> {
            if (!nameFilled && u != null && b.nameInput.getText() != null && b.nameInput.getText().length() == 0) {
                b.nameInput.setText(u.displayName != null ? u.displayName : AuthRepository.defaultGuestName(vm.getUid()));
                nameFilled = true;
            }
        });
    }

    private void render() {
        DiningTable t = vm.table.getValue();
        boolean missing = Boolean.TRUE.equals(vm.tableMissing.getValue());
        b.loading.setVisibility(t == null && !missing ? View.VISIBLE : View.GONE);
        Ui.show(b.notFoundPanel, missing);
        Ui.show(b.closedPanel, t != null && !t.isOpen());
        Ui.show(b.openPanel, t != null && t.isOpen());

        if (t == null) {
            b.tableNumberText.setText("--");
            return;
        }
        b.tableNumberText.setText(String.format(Locale.US, "%02d", t.number));
        b.seatsText.setText(t.seats + " seats");
        if (t.isOpen()) {
            StatusChip.apply(b.statusChip, TableStatus.OPEN);
            b.openedText.setText(t.openedAt != null ? "Opened " + TimeFmt.clock(t.openedAt) : "Open now");
        } else {
            StatusChip.apply(b.statusChip, TableStatus.CLOSED);
            b.openedText.setText("Not seated yet");
        }
        Ui.show(b.pinLayout, t.isOpen() && t.requirePin);
    }

    private void join() {
        DiningTable t = vm.table.getValue();
        String pin = Ui.text(b.pinInput);
        if (t != null && t.requirePin && pin.length() != 4) {
            b.pinLayout.setError("Enter the 4-digit PIN from your waiter.");
            return;
        }
        b.pinLayout.setError(null);
        b.joinButton.setEnabled(false);
        b.joinButton.setText("Joining...");
        vm.join(Ui.text(b.nameInput), pin, (ok, message) -> {
            if (b == null) return;
            b.joinButton.setEnabled(true);
            b.joinButton.setText("Join table");
            if (ok) {
                Ui.hideKeyboard(b.getRoot());
                ((GuestMainActivity) requireActivity()).showMainTabs(com.dinelink.guest.R.id.nav_menu);
            } else {
                b.pinLayout.setError(message);
                if (!b.pinLayout.isShown()) Ui.toast(getContext(), message);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
