package com.dinelink.staff;

import com.dinelink.core.data.UserRepository;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.model.AppUser;
import com.dinelink.core.model.Role;
import com.dinelink.core.ui.BaseFragment;
import com.dinelink.core.ui.StatusChip;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.TimeFmt;
import com.dinelink.staff.databinding.FragmentOwnerListBinding;
import com.dinelink.staff.databinding.ItemStaffMemberBinding;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Owner: approve new staff accounts and change roles.
 * Only waiter, kitchen or pending can be set here. "owner" is set by hand in the Firebase console.
 */
public class StaffManagementFragment extends BaseFragment {

    private static final String ALL = "all";

    private FragmentOwnerListBinding b;
    private List<AppUser> staff = new ArrayList<>();
    private String filter = ALL;
    private final StaffAdapter adapter = new StaffAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentOwnerListBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        b.title.setText("Staff");
        Ui.show(b.filterChips, true);
        OwnerListHeader.hint(b, "The owner role can only be set in the Firebase console. Demoting someone moves them back to pending.");
        b.list.setLayoutManager(new LinearLayoutManager(getContext()));
        b.list.setAdapter(adapter);

        listen(UserRepository.observeStaff(list -> {
            staff = list;
            buildChips();
            render();
        }));
    }

    private int count(String role) {
        int n = 0;
        for (AppUser u : staff) if (role.equals(u.role)) n++;
        return n;
    }

    private void buildChips() {
        b.filterChips.removeAllViews();
        addChip(ALL, "All " + staff.size());
        addChip(Role.PENDING, "Pending " + count(Role.PENDING));
        addChip(Role.WAITER, "Waiters " + count(Role.WAITER));
        addChip(Role.KITCHEN, "Kitchen " + count(Role.KITCHEN));
    }

    private void addChip(String key, String label) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_filter_chip, b.filterChips, false);
        chip.setText(label);
        chip.setChecked(key.equals(filter));
        chip.setOnClickListener(v -> {
            filter = key;
            render();
        });
        b.filterChips.addView(chip);
    }

    private void render() {
        List<AppUser> shown = new ArrayList<>();
        // Pending accounts first, so new people are easy to spot
        for (AppUser u : staff) if (Role.PENDING.equals(u.role) && (ALL.equals(filter) || filter.equals(u.role))) shown.add(u);
        for (AppUser u : staff) if (!Role.PENDING.equals(u.role) && (ALL.equals(filter) || filter.equals(u.role))) shown.add(u);
        adapter.setStaff(shown);
        Ui.show(b.emptyView, shown.isEmpty());
        if (shown.isEmpty()) b.emptyView.set("Nobody here yet", "Staff create their account in the DineLink Staff app, then appear here as pending.");
    }

    /** "Assign role to Bilal Ahmed": Waiter / Kitchen (and Pending to remove access). */
    private void assignRole(AppUser u) {
        String[] labels = {"Waiter: floor map, orders and calls", "Kitchen: kitchen board only", "Pending: no access"};
        String[] roles = {Role.WAITER, Role.KITCHEN, Role.PENDING};
        int current = 0;
        for (int i = 0; i < roles.length; i++) if (roles[i].equals(u.role)) current = i;
        final int[] choice = {current};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Assign role to " + u.displayName)
                .setSingleChoiceItems(labels, current, (d, which) -> choice[0] = which)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save role", (d, w) -> UserRepository.setRole(u.uid, roles[choice[0]])
                        .addOnSuccessListener(v -> Ui.toast(getContext(), "Role saved. Their app switches by itself."))
                        .addOnFailureListener(e -> Ui.toast(getContext(), "Could not save the role.")))
                .show();
    }

    private class StaffAdapter extends RecyclerView.Adapter<StaffAdapter.Holder> {
        private List<AppUser> list = new ArrayList<>();

        void setStaff(List<AppUser> l) {
            list = l;
            notifyDataSetChanged();
        }

        class Holder extends RecyclerView.ViewHolder {
            final ItemStaffMemberBinding b;
            Holder(ItemStaffMemberBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemStaffMemberBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            AppUser u = list.get(position);
            h.b.avatar.setText(u.initials());
            h.b.name.setText(u.displayName == null || u.displayName.isEmpty() ? u.email : u.displayName);
            boolean pending = Role.PENDING.equals(u.role);
            h.b.detail.setText(u.email + (u.createdAt == null ? "" :
                    (pending ? ", registered " : ", since ") + TimeFmt.date(u.createdAt)));
            StatusChip.apply(h.b.roleChip, pending ? "pending" : u.role);
            h.b.roleButton.setText(pending ? "Assign role" : "Change role");
            h.b.roleButton.setOnClickListener(v -> assignRole(u));
        }

        @Override
        public int getItemCount() { return list.size(); }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
