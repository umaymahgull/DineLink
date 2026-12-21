package com.dinelink.guest;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import com.dinelink.core.model.OrderItem;
import com.dinelink.core.model.OrderStatus;
import com.dinelink.core.model.Session;
import com.dinelink.core.ui.LineViews;
import com.dinelink.core.ui.StatusChip;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.TimeFmt;
import com.dinelink.guest.databinding.FragmentOrdersBinding;
import com.dinelink.guest.databinding.ItemOrderGuestBinding;

import java.util.ArrayList;
import java.util.List;

/** Guest Orders tab: Wi-Fi card + every order of my table with live status (Section 8.2). */
public class OrdersFragment extends Fragment {

    private FragmentOrdersBinding b;
    private GuestViewModel vm;
    private final OrderAdapter adapter = new OrderAdapter();
    private boolean passwordVisible = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            adapter.notifyDataSetChanged(); // refresh "5 min ago" and ETAs
            handler.postDelayed(this, 30_000);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentOrdersBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        // Back arrow: return to the Menu tab
        b.backButton.setOnClickListener(v -> ((GuestMainActivity) requireActivity()).backToMenuTab());

        vm = new ViewModelProvider(requireActivity()).get(GuestViewModel.class);
        b.ordersList.setLayoutManager(new LinearLayoutManager(getContext()));
        b.ordersList.setAdapter(adapter);
        b.callButton.setOnClickListener(v -> ((GuestMainActivity) requireActivity()).openCallWaiter());
        b.tableChip.setText("Table " + vm.tableNumber());

        vm.table.observe(getViewLifecycleOwner(), t -> b.tableChip.setText("Table " + vm.tableNumber()));
        vm.session.observe(getViewLifecycleOwner(), this::renderWifi);
        vm.orders.observe(getViewLifecycleOwner(), list -> {
            adapter.setOrders(list);
            boolean empty = list == null || list.isEmpty();
            Ui.show(b.emptyView, empty);
            if (empty) {
                if (vm.getJoinedSessionId() == null) b.emptyView.set("Not joined yet", "Join your table to order and track your food here.");
                else b.emptyView.set("No orders yet", "Your orders and their status appear here.");
            }
        });
        if (vm.getJoinedSessionId() == null) {
            Ui.show(b.emptyView, true);
            b.emptyView.set("Not joined yet", "Join your table to order and track your food here.");
        }
    }

    private void renderWifi(Session s) {
        String ssid = s != null && s.wifi != null ? s.wifi.get("ssid") : null;
        String password = s != null && s.wifi != null ? s.wifi.get("password") : null;
        boolean has = ssid != null && !ssid.isEmpty();
        Ui.show(b.wifiCard, has);
        if (!has) return;
        b.wifiName.setText(ssid);
        b.wifiPassword.setText(passwordVisible ? password : "••••••••");
        b.showPasswordButton.setText(passwordVisible ? "Hide" : "Show");
        b.showPasswordButton.setOnClickListener(v -> { passwordVisible = !passwordVisible; renderWifi(vm.session.getValue()); });
        b.copyButton.setOnClickListener(v -> WifiHelper.copyPassword(requireContext(), password));
    }

    @Override
    public void onResume() {
        super.onResume();
        handler.postDelayed(tick, 30_000);
    }

    @Override
    public void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }

    /** One card per order (item_order). */
    private class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.VH> {
        private List<Order> orders = new ArrayList<>();

        void setOrders(List<Order> list) {
            orders = list == null ? new ArrayList<>() : list;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemOrderGuestBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Order o = orders.get(position);
            ItemOrderGuestBinding v = h.b;
            v.ticket.setText(o.ticket());
            StatusChip.apply(v.statusChip, o.status);
            v.time.setText(TimeFmt.relative(o.createdAt));
            v.itemsContainer.removeAllViews();
            for (OrderItem it : o.items) LineViews.addOrderItem(v.itemsContainer, it);
            v.stepper.setStatus(o.status);

            boolean pending = OrderStatus.PENDING.equals(o.status);
            boolean inKitchen = OrderStatus.ACCEPTED.equals(o.status) || OrderStatus.COOKING.equals(o.status);
            Ui.show(v.pendingRow, pending);
            Ui.show(v.etaBox, inKitchen && o.estimatedReadyAt != null);
            if (inKitchen && o.estimatedReadyAt != null) {
                String eta = TimeFmt.etaMinutes(o.estimatedReadyAt);
                v.etaText.setText(eta.startsWith("~") ? "Ready in about " + eta.substring(1) : eta);
            }

            v.infoText.setVisibility(View.GONE);
            if (OrderStatus.REJECTED.equals(o.status) || OrderStatus.CANCELLED.equals(o.status)) {
                v.infoText.setVisibility(View.VISIBLE);
                v.infoText.setTextColor(Ui.color(requireContext(), R.color.chili));
                v.infoText.setText(OrderStatus.REJECTED.equals(o.status)
                        ? "The waiter could not accept this order. Ask them about it."
                        : "This order was cancelled. You are not charged for it.");
            } else if (OrderStatus.READY.equals(o.status)) {
                v.infoText.setVisibility(View.VISIBLE);
                v.infoText.setTextColor(Ui.color(requireContext(), R.color.leaf));
                v.infoText.setText("Ready! Your waiter is bringing it now.");
            }

            v.cancelButton.setOnClickListener(btn -> vm.cancelOrder(o.id, (ok, msg) -> Ui.toast(getContext(), msg)));
        }

        @Override
        public int getItemCount() {
            return orders.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemOrderGuestBinding b;
            VH(ItemOrderGuestBinding b) { super(b.getRoot()); this.b = b; }
        }
    }
}
