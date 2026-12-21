package com.dinelink.guest;

import com.dinelink.core.data.OrderRepository;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.model.Deal;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.model.Order;
import com.dinelink.core.ui.BaseFragment;
import com.dinelink.core.ui.StatusChip;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Money;
import com.dinelink.core.util.TimeFmt;
import com.dinelink.guest.databinding.FragmentListPageBinding;
import com.dinelink.guest.databinding.ItemHistoryBinding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * One simple page used for two things:
 *  - MODE_HISTORY: the guest's latest 50 orders (from any table, any visit)
 *  - MODE_FAVOURITES: dishes the guest marked with the heart
 */
public class HistoryFragment extends BaseFragment {

    public static final String MODE_HISTORY = "history";
    public static final String MODE_FAVOURITES = "favourites";
    private static final String ARG_MODE = "mode";

    private FragmentListPageBinding b;
    private GuestViewModel vm;

    public static HistoryFragment newInstance(String mode) {
        HistoryFragment f = new HistoryFragment();
        Bundle args = new Bundle();
        args.putString(ARG_MODE, mode);
        f.setArguments(args);
        return f;
    }

    private String mode() {
        return getArguments() == null ? MODE_HISTORY : getArguments().getString(ARG_MODE, MODE_HISTORY);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentListPageBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(GuestViewModel.class);
        b.backButton.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        b.list.setLayoutManager(new LinearLayoutManager(getContext()));

        if (MODE_FAVOURITES.equals(mode())) showFavourites();
        else showHistory();
    }

    // ------------------------------------------------------------------ history

    private void showHistory() {
        b.title.setText("Order history");
        HistoryAdapter adapter = new HistoryAdapter();
        b.list.setAdapter(adapter);
        b.footer.setText("Showing your latest 50 orders.");

        listen(OrderRepository.observeMyOrders(vm.getUid(), orders -> {
            if (b == null) return;
            List<Order> sorted = new ArrayList<>(orders);
            // Newest first
            Collections.sort(sorted, (x, y) -> Long.compare(y.createdMillis(), x.createdMillis()));
            adapter.setOrders(sorted);
            boolean empty = sorted.isEmpty();
            Ui.show(b.emptyView, empty);
            Ui.show(b.footer, !empty);
            if (empty) b.emptyView.set("No orders yet", "Orders you place at any table show up here.");
        }));
    }

    /** One card per order: date, table, dishes, total and status. */
    private static class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.Holder> {
        private List<Order> orders = new ArrayList<>();

        void setOrders(List<Order> list) {
            orders = list;
            notifyDataSetChanged();
        }

        static class Holder extends RecyclerView.ViewHolder {
            final ItemHistoryBinding b;
            Holder(ItemHistoryBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemHistoryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            Order o = orders.get(position);
            h.b.date.setText(o.createdAt == null ? "Just now" : TimeFmt.date(o.createdAt));
            h.b.table.setText("Table " + o.tableNumber);
            h.b.summary.setText(o.summary());
            h.b.total.setText(Money.format(o.subtotal));
            StatusChip.apply(h.b.statusChip, o.status);
        }

        @Override
        public int getItemCount() { return orders.size(); }
    }

    // ------------------------------------------------------------------ favourites

    private void showFavourites() {
        b.title.setText("Favourites");
        MenuAdapter adapter = new MenuAdapter(new MenuAdapter.Listener() {
            @Override
            public void onItemClick(MenuItem item) {
                ((GuestMainActivity) requireActivity()).openItem(item);
            }

            @Override
            public void onFavouriteClick(MenuItem item, boolean nowFavourite) {
                vm.setFavourite(item.id, nowFavourite);
            }

            @Override
            public void onDealAdd(Deal deal) { /* no deals on this page */ }

            @Override
            public void onDealClick(Deal deal) { /* no deals on this page */ }
        });
        b.list.setAdapter(adapter);

        // Re-draw when either the menu or the favourites change
        vm.menuItems.observe(getViewLifecycleOwner(), items -> renderFavourites(adapter));
        vm.favourites.observe(getViewLifecycleOwner(), favs -> renderFavourites(adapter));
    }

    private void renderFavourites(MenuAdapter adapter) {
        if (b == null) return;
        Set<String> favs = vm.favourites.getValue();
        List<MenuAdapter.Row> rows = new ArrayList<>();
        List<MenuItem> items = vm.menuItems.getValue();
        if (items != null && favs != null) {
            for (MenuItem m : items) {
                if (favs.contains(m.id)) rows.add(MenuAdapter.Row.item(m));
            }
        }
        adapter.setRows(rows, favs, vm.allergenAvoid(), vm.canOrder());
        Ui.show(b.emptyView, rows.isEmpty());
        if (rows.isEmpty()) b.emptyView.set("No favourites yet", "Tap the heart on a dish to keep it here.");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
