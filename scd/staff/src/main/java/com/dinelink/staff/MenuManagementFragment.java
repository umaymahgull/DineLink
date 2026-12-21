package com.dinelink.staff;

import com.dinelink.core.data.MenuRepository;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.model.Category;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.ui.BaseFragment;
import com.dinelink.core.ui.ImageLoader;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Money;
import com.dinelink.staff.databinding.FragmentOwnerMenuBinding;
import com.dinelink.staff.databinding.ItemOwnerMenuBinding;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Owner: every dish, with search, a category filter and a quick "available" switch. */
public class MenuManagementFragment extends BaseFragment {

    private static final String ALL = "all";

    private FragmentOwnerMenuBinding b;
    private List<MenuItem> items = new ArrayList<>();
    private List<Category> categories = new ArrayList<>();
    private String categoryFilter = ALL;
    private final ItemAdapter adapter = new ItemAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentOwnerMenuBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        OwnerActivity owner = (OwnerActivity) requireActivity();
        b.list.setLayoutManager(new LinearLayoutManager(getContext()));
        b.list.setAdapter(adapter);
        b.addButton.setOnClickListener(v -> owner.push(MenuItemEditFragment.newInstance(null)));
        b.importButton.setOnClickListener(v -> owner.push(new AdminImportFragment()));
        b.reorderButton.setOnClickListener(v -> owner.push(new CategoryManagementFragment()));
        b.searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { render(); }
            @Override public void afterTextChanged(Editable s) { }
        });

        listen(MenuRepository.observeCategories(list -> {
            categories = list;
            buildChips();
            render();
        }));
        listen(MenuRepository.observeMenuItems(list -> {
            items = list;
            b.searchInput.setHint("Search " + list.size() + " items");
            render();
        }));
    }

    private void buildChips() {
        b.categoryChips.removeAllViews();
        addChip(ALL, "All");
        for (Category c : categories) addChip(c.id, c.name);
    }

    private void addChip(String id, String label) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_filter_chip, b.categoryChips, false);
        chip.setText(label);
        chip.setChecked(id.equals(categoryFilter));
        chip.setOnClickListener(v -> {
            categoryFilter = id;
            render();
        });
        b.categoryChips.addView(chip);
    }

    private String categoryName(String id) {
        for (Category c : categories) if (c.id.equals(id)) return c.name;
        return "No category";
    }

    private void render() {
        if (b == null) return;
        String q = b.searchInput.getText().toString().trim().toLowerCase(Locale.US);
        List<MenuItem> shown = new ArrayList<>();
        for (MenuItem m : items) {
            if (!ALL.equals(categoryFilter) && !categoryFilter.equals(m.categoryId)) continue;
            if (!q.isEmpty() && (m.name == null || !m.name.toLowerCase(Locale.US).contains(q))) continue;
            shown.add(m);
        }
        adapter.setItems(shown);
        Ui.show(b.emptyView, shown.isEmpty());
        if (shown.isEmpty()) {
            if (items.isEmpty()) b.emptyView.set("No dishes yet", "Tap Add item, import from TheMealDB, or load the demo data in Settings.");
            else b.emptyView.set("Nothing matches", "Try another search or category.");
        }
    }

    private class ItemAdapter extends RecyclerView.Adapter<ItemAdapter.Holder> {
        private List<MenuItem> list = new ArrayList<>();

        void setItems(List<MenuItem> l) {
            list = l;
            notifyDataSetChanged();
        }

        class Holder extends RecyclerView.ViewHolder {
            final ItemOwnerMenuBinding b;
            Holder(ItemOwnerMenuBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemOwnerMenuBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            MenuItem m = list.get(position);
            ImageLoader.load(h.b.image, m.imageUrl);
            h.b.name.setText(m.name);
            Ui.show(h.b.warning, m.price <= 0);
            h.b.detail.setText(categoryName(m.categoryId) + ", " + Money.format(m.price) + ", "
                    + m.station + ", " + m.prepMinutes + " min"
                    + ("mealdb".equals(m.source) ? ", from TheMealDB" : ""));

            // Set the switch without triggering the listener
            h.b.availableSwitch.setOnCheckedChangeListener(null);
            h.b.availableSwitch.setChecked(m.isAvailable);
            h.b.availableSwitch.setOnCheckedChangeListener((sw, on) -> {
                if (on && m.price <= 0) {
                    sw.setChecked(false);
                    Ui.toast(getContext(), "Set a price before making it available.");
                    return;
                }
                MenuRepository.setAvailable(m.id, on)
                        .addOnFailureListener(e -> Ui.toast(getContext(), "Could not save. Check the internet."));
            });
            h.itemView.setOnClickListener(v ->
                    ((OwnerActivity) requireActivity()).push(MenuItemEditFragment.newInstance(m.id)));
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
