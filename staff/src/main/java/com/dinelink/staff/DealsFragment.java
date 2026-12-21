package com.dinelink.staff;

import com.dinelink.core.data.MenuRepository;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.model.Deal;
import com.dinelink.core.model.DealItem;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.ui.BaseFragment;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Money;
import com.dinelink.staff.databinding.DialogDealEditBinding;
import com.dinelink.staff.databinding.FragmentOwnerListBinding;
import com.dinelink.staff.databinding.ItemDealDishRowBinding;
import com.dinelink.staff.databinding.ItemDealOwnerBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import android.graphics.Paint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Owner: combo deals at a fixed price. They appear at the top of the guest menu. */
public class DealsFragment extends BaseFragment {

    private FragmentOwnerListBinding b;
    private List<Deal> deals = new ArrayList<>();
    private List<MenuItem> items = new ArrayList<>();
    private final DealAdapter adapter = new DealAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentOwnerListBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        b.title.setText("Deals");
        OwnerListHeader.primary(b, "New deal", v -> edit(null));
        OwnerListHeader.hint(b, "Deals appear at the top of the guest menu. The guest adds the whole deal to the cart at the deal price.");
        b.list.setLayoutManager(new LinearLayoutManager(getContext()));
        b.list.setAdapter(adapter);

        listen(MenuRepository.observeMenuItems(list -> {
            items = list;
            adapter.notifyDataSetChanged();
        }));
        listen(MenuRepository.observeDeals(list -> {
            deals = list;
            adapter.notifyDataSetChanged();
            Ui.show(b.emptyView, list.isEmpty());
            if (list.isEmpty()) b.emptyView.set("No deals yet", "Create a combo such as a family karahi with naan and drinks.");
        }));
    }

    private MenuItem findItem(String id) {
        for (MenuItem m : items) if (m.id.equals(id)) return m;
        return null;
    }

    /** Price of the dishes when bought one by one. */
    private int normalPrice(Map<String, Integer> qty) {
        int sum = 0;
        for (Map.Entry<String, Integer> e : qty.entrySet()) {
            MenuItem m = findItem(e.getKey());
            if (m != null) sum += m.price * e.getValue();
        }
        return sum;
    }

    private String dishList(Deal d) {
        StringBuilder sb = new StringBuilder();
        for (DealItem di : d.items) {
            MenuItem m = findItem(di.itemId);
            if (sb.length() > 0) sb.append(", ");
            sb.append(di.qty > 1 ? di.qty + " " : "").append(m == null ? "(deleted dish)" : m.name);
        }
        return sb.toString();
    }

    /** New deal (d == null) or edit. Each dish row has a 0..10 quantity. */
    private void edit(@Nullable Deal d) {
        DialogDealEditBinding v = DialogDealEditBinding.inflate(getLayoutInflater());
        Map<String, Integer> qty = new LinkedHashMap<>();
        if (d != null) {
            v.titleInput.setText(d.title);
            v.descriptionInput.setText(d.description);
            v.priceInput.setText(String.valueOf(d.dealPrice));
            for (DealItem di : d.items) qty.put(di.itemId, di.qty);
        }
        Runnable updateTotal = () -> v.normalTotal.setText("Normal price of these dishes: " + Money.format(normalPrice(qty)));
        for (MenuItem m : items) addDishRow(v, m, qty, updateTotal);
        updateTotal.run();

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(d == null ? "New deal" : "Edit deal")
                .setView(v.getRoot())
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, w) -> save(d, v, qty))
                .show();
    }

    /** Most of one dish allowed in a deal. */
    private static final int MAX_DISH_QTY_IN_DEAL = 10;

    /** One dish row with - / + buttons; qty holds dish id -> quantity (0 means not in the deal). */
    private void addDishRow(DialogDealEditBinding v, MenuItem m, Map<String, Integer> qty, Runnable updateTotal) {
        ItemDealDishRowBinding row = ItemDealDishRowBinding.inflate(getLayoutInflater(), v.dishRows, false);
        row.name.setText(m.name + ", " + Money.format(m.price));
        Integer q = qty.get(m.id);
        row.qty.setText(String.valueOf(q == null ? 0 : q));
        row.minusButton.setOnClickListener(x -> changeDishQty(qty, m.id, -1, row, updateTotal));
        row.plusButton.setOnClickListener(x -> changeDishQty(qty, m.id, +1, row, updateTotal));
        v.dishRows.addView(row.getRoot());
    }

    private static void changeDishQty(Map<String, Integer> qty, String itemId, int delta,
                                      ItemDealDishRowBinding row, Runnable updateTotal) {
        Integer cur = qty.get(itemId);
        int n = Math.max(0, Math.min(MAX_DISH_QTY_IN_DEAL, (cur == null ? 0 : cur) + delta));
        if (n == 0) qty.remove(itemId); else qty.put(itemId, n);
        row.qty.setText(String.valueOf(n));
        updateTotal.run();
    }

    /** "Save" in the deal dialog: checks the form and writes deals/{id}. */
    private void save(@Nullable Deal d, DialogDealEditBinding v, Map<String, Integer> qty) {
        String title = Ui.text(v.titleInput);
        int price = Ui.parseInt(Ui.text(v.priceInput), 0);
        if (title.isEmpty() || price <= 0 || qty.isEmpty()) {
            Ui.toast(getContext(), "A deal needs a title, a price and at least one dish.");
            return;
        }
        List<Map<String, Object>> dealItems = new ArrayList<>();
        for (Map.Entry<String, Integer> e : qty.entrySet()) {
            Map<String, Object> di = new HashMap<>();
            di.put("itemId", e.getKey());
            di.put("qty", e.getValue());
            dealItems.add(di);
        }
        Map<String, Object> m = new HashMap<>();
        m.put("title", title);
        m.put("description", Ui.text(v.descriptionInput));
        m.put("dealPrice", price);
        m.put("items", dealItems);
        m.put("isActive", d == null || d.isActive);
        MenuRepository.saveDeal(d == null ? null : d.id, m);
    }

    private class DealAdapter extends RecyclerView.Adapter<DealAdapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final ItemDealOwnerBinding b;
            Holder(ItemDealOwnerBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemDealOwnerBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            Deal d = deals.get(position);
            Map<String, Integer> qty = new HashMap<>();
            for (DealItem di : d.items) qty.put(di.itemId, di.qty);
            int normal = normalPrice(qty);

            h.b.title.setText(d.title);
            h.b.dishes.setText(dishList(d));
            h.b.dealPrice.setText(Money.format(d.dealPrice));
            h.b.normalPrice.setText(Money.format(normal));
            h.b.normalPrice.setPaintFlags(h.b.normalPrice.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            h.b.saves.setText(normal > d.dealPrice ? "Saves " + Money.format(normal - d.dealPrice) : "");

            h.b.activeSwitch.setOnCheckedChangeListener(null);
            h.b.activeSwitch.setChecked(d.isActive);
            h.b.activeSwitch.setOnCheckedChangeListener((sw, on) -> {
                Map<String, Object> m = new HashMap<>();
                m.put("isActive", on);
                MenuRepository.saveDeal(d.id, m);
            });
            h.b.editButton.setOnClickListener(v -> edit(d));
            h.b.deleteButton.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Delete " + d.title + "?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (x, w) -> MenuRepository.deleteDeal(d.id))
                    .show());
        }

        @Override
        public int getItemCount() { return deals.size(); }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
