package com.dinelink.staff;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.model.Order;
import com.dinelink.core.ui.Ui;
import com.dinelink.staff.databinding.FragmentStaffListBinding;
import com.dinelink.staff.databinding.ItemStaffOrderBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * Waiter "Orders" tab:
 *   1. food the kitchen marked READY (green border, "Mark served" button) - on top
 *   2. new orders waiting to be accepted (Accept / Reject)
 */
public class OrderQueueFragment extends Fragment {

    private FragmentStaffListBinding b;
    private WaiterViewModel vm;
    private OrderCardActions actions;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentStaffListBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(WaiterViewModel.class);
        actions = new OrderCardActions(this, vm, o -> "Table " + o.tableNumber
                + " sees that the order was not accepted. Tell them why in person.");
        b.hint.setText("Accepting here needs the table to be open. Accepted orders go straight to the kitchen board.");
        OrderAdapter adapter = new OrderAdapter();
        b.list.setLayoutManager(new LinearLayoutManager(getContext()));
        b.list.setAdapter(adapter);

        vm.pendingOrders.observe(getViewLifecycleOwner(), list -> showOrders(adapter));
        vm.readyOrders.observe(getViewLifecycleOwner(), list -> showOrders(adapter));
    }

    /** Ready orders first, then pending ones. */
    private void showOrders(OrderAdapter adapter) {
        if (b == null) return;
        List<Order> all = new ArrayList<>();
        if (vm.readyOrders.getValue() != null) all.addAll(vm.readyOrders.getValue());
        if (vm.pendingOrders.getValue() != null) all.addAll(vm.pendingOrders.getValue());
        adapter.setOrders(all);
        Ui.show(b.emptyView, all.isEmpty());
        if (all.isEmpty()) b.emptyView.set("No orders waiting", "New orders and food ready to serve show up here.");
    }

    private class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.Holder> {
        private List<Order> orders = new ArrayList<>();

        void setOrders(List<Order> list) {
            orders = list;
            notifyDataSetChanged();
        }

        class Holder extends RecyclerView.ViewHolder {
            final ItemStaffOrderBinding b;
            Holder(ItemStaffOrderBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(StaffOrderCard.inflate(parent));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            StaffOrderCard.bind(h.b, orders.get(position), true, actions);
        }

        @Override
        public int getItemCount() { return orders.size(); }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
