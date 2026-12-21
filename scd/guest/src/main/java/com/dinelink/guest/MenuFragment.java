package com.dinelink.guest;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;

import com.dinelink.core.data.MenuRepository;
import com.dinelink.core.model.Category;
import com.dinelink.core.model.Deal;
import com.dinelink.core.model.DiningTable;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.ui.StatusChip;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Money;
import com.dinelink.guest.databinding.FragmentMenuBinding;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The guest menu (Section 8.2): search, category chips, filters (Vegetarian, Not spicy,
 * Avoid my allergens), dish cards, deals and the cart bar.
 */
public class MenuFragment extends Fragment implements MenuAdapter.Listener {

    private FragmentMenuBinding b;
    private GuestViewModel vm;
    private MenuAdapter adapter;
    private String selectedCategoryId = null;   // null = All
    private boolean avoidChipInitialised = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentMenuBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(GuestViewModel.class);
        GuestMainActivity host = (GuestMainActivity) requireActivity();

        adapter = new MenuAdapter(this);
        int columns = getResources().getInteger(R.integer.menu_columns);
        GridLayoutManager glm = new GridLayoutManager(getContext(), columns);
        glm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return adapter.isFullWidth(position) ? columns : 1;
            }
        });
        b.menuList.setLayoutManager(glm);
        b.menuList.setAdapter(adapter);

        b.backButton.setOnClickListener(v -> host.findAnotherTable()); // back to "Find your table"
        b.cartButton.setOnClickListener(v -> host.openCart());
        b.viewCartBar.setOnClickListener(v -> host.openCart());
        b.callButton.setOnClickListener(v -> host.openCallWaiter());

        b.searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int bf, int c) { refresh(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        b.vegChip.setOnCheckedChangeListener((c, checked) -> refresh());
        b.notSpicyChip.setOnCheckedChangeListener((c, checked) -> refresh());
        b.avoidChip.setOnCheckedChangeListener((c, checked) -> refresh());

        vm.restaurant.observe(getViewLifecycleOwner(), r -> b.restaurantName.setText(r.name));
        vm.table.observe(getViewLifecycleOwner(), t -> { renderHeader(); refresh(); });
        vm.session.observe(getViewLifecycleOwner(), s -> { renderHeader(); refresh(); });
        vm.categories.observe(getViewLifecycleOwner(), this::buildCategoryChips);
        vm.menuItems.observe(getViewLifecycleOwner(), list -> refresh());
        vm.deals.observe(getViewLifecycleOwner(), list -> refresh());
        vm.favourites.observe(getViewLifecycleOwner(), set -> refresh());
        vm.me.observe(getViewLifecycleOwner(), u -> {
            // Saved allergens become the default filter (Section 8.2)
            if (!avoidChipInitialised && u != null) {
                avoidChipInitialised = true;
                b.avoidChip.setChecked(u.allergenAvoid != null && !u.allergenAvoid.isEmpty());
            }
            refresh();
        });
        vm.cart.observe(getViewLifecycleOwner(), lines -> renderCart());
    }

    private void renderHeader() {
        DiningTable t = vm.table.getValue();
        b.tableTitle.setText(t != null ? "Table " + t.number : "Menu");
        boolean canOrder = vm.canOrder();
        if (canOrder) StatusChip.apply(b.tableStatus, "open");
        else {
            StatusChip.apply(b.tableStatus, "closed");
            b.tableStatus.setText("Browse only");
        }
        Ui.show(b.browseBanner, !canOrder);
        Ui.show(b.callButton, canOrder);
    }

    private void renderCart() {
        int count = vm.cartCount();
        Ui.show(b.cartBadge, count > 0);
        b.cartBadge.setText(String.valueOf(count));
        Ui.show(b.viewCartBar, count > 0);
        b.viewCartBar.setText(count + (count == 1 ? " item" : " items") + "  ·  View cart  ·  " + Money.format(vm.cartSubtotal()));
    }

    private void buildCategoryChips(List<Category> categories) {
        b.categoryChips.removeAllViews();
        addCategoryChip("All", null);
        for (Category c : categories) if (c.isActive) addCategoryChip(c.name, c.id);
        refresh();
    }

    private void addCategoryChip(String label, String categoryId) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_filter_chip, b.categoryChips, false);
        chip.setText(label);
        chip.setId(View.generateViewId());
        chip.setChecked(categoryId == null ? selectedCategoryId == null : categoryId.equals(selectedCategoryId));
        chip.setOnClickListener(v -> {
            selectedCategoryId = categoryId;
            refresh();
        });
        b.categoryChips.addView(chip);
    }

    /** Applies search, category and filter chips, then rebuilds the list. */
    private void refresh() {
        if (b == null || vm == null) return;
        List<Category> cats = vm.categories.getValue();
        List<MenuItem> all = MenuRepository.visibleItems(vm.menuItems.getValue(), cats);
        String q = b.searchInput.getText() == null ? "" : b.searchInput.getText().toString().trim().toLowerCase(Locale.US);
        List<String> avoid = vm.allergenAvoid();

        List<MenuAdapter.Row> rows = new ArrayList<>();

        // Deals at the top (only on "All" with no search)
        if (selectedCategoryId == null && q.isEmpty()) {
            List<Deal> deals = new ArrayList<>();
            List<Deal> source = vm.deals.getValue();
            if (source != null) for (Deal d : source) if (d.isActive) deals.add(d);
            if (!deals.isEmpty()) {
                rows.add(MenuAdapter.Row.header("Deals"));
                for (Deal d : deals) rows.add(MenuAdapter.Row.deal(d));
            }
        }

        int shown = 0;
        for (Category c : cats) {
            if (!c.isActive) continue;
            if (selectedCategoryId != null && !selectedCategoryId.equals(c.id)) continue;
            List<MenuAdapter.Row> section = new ArrayList<>();
            for (MenuItem m : all) {
                if (!c.id.equals(m.categoryId)) continue;
                if (!q.isEmpty() && !matches(m, q)) continue;
                if (b.vegChip.isChecked() && !m.isVegetarian()) continue;
                if (b.notSpicyChip.isChecked() && m.spiceLevel > 0) continue;
                if (b.avoidChip.isChecked() && m.containsAny(avoid)) continue;
                section.add(MenuAdapter.Row.item(m));
            }
            if (!section.isEmpty()) {
                rows.add(MenuAdapter.Row.header(c.name));
                rows.addAll(section);
                shown += section.size();
            }
        }
        adapter.setRows(rows, vm.favourites.getValue(), avoid, vm.canOrder());
        boolean empty = shown == 0;
        Ui.show(b.emptyView, empty);
        if (empty) {
            if (all.isEmpty()) b.emptyView.set("The menu is empty", "The owner has not added dishes yet.");
            else b.emptyView.set("No dishes match", "Try another search or turn off a filter.");
        }
    }

    private static boolean matches(MenuItem m, String q) {
        return (m.name != null && m.name.toLowerCase(Locale.US).contains(q))
                || (m.description != null && m.description.toLowerCase(Locale.US).contains(q));
    }

    // ---------------- MenuAdapter.Listener ----------------

    @Override
    public void onItemClick(MenuItem item) {
        ((GuestMainActivity) requireActivity()).openItem(item);
    }

    @Override
    public void onFavouriteClick(MenuItem item, boolean nowFavourite) {
        vm.setFavourite(item.id, nowFavourite);
    }

    @Override
    public void onDealAdd(Deal deal) {
        if (!vm.canOrder()) {
            Ui.toast(getContext(), "Join your table to order.");
            return;
        }
        vm.addDeal(deal);
        Ui.toast(getContext(), deal.title + " added to your cart");
    }

    @Override
    public void onDealClick(Deal deal) {
        ((GuestMainActivity) requireActivity()).openDeal(deal);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
