package com.dinelink.staff;

import com.dinelink.core.data.OrderRepository;
import com.dinelink.core.data.KitchenRepository;
import com.dinelink.core.data.ConfigRepository;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.exception.IllegalOrderTransitionException;
import com.dinelink.core.model.Order;
import com.dinelink.core.order.OrderLifecycle;
import com.dinelink.core.model.OrderItem;
import com.dinelink.core.model.OrderStatus;
import com.dinelink.core.model.Station;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.TimeFmt;
import com.dinelink.staff.databinding.ActivityKitchenBinding;
import com.dinelink.staff.databinding.ItemKitchenTicketBinding;
import com.google.android.material.chip.Chip;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The kitchen board (Section 9.3). One Firestore listener gives every accepted, cooking and
 * ready ticket. Cooks press "Start cooking", then "Mark ready" (which also updates the
 * prep-time statistics). Tickets turn amber near their estimate and red when late.
 */
public class KitchenActivity extends AppCompatActivity {

    private static final Logger LOG = Logger.getLogger(KitchenActivity.class.getName());

    private static final String ALL = "all";

    private ActivityKitchenBinding b;
    private ListenerRegistration ordersListener;
    private ListenerRegistration restaurantListener;
    private List<Order> allOrders = new ArrayList<>();
    private String station = ALL;
    private final TicketAdapter accepted = new TicketAdapter();
    private final TicketAdapter cooking = new TicketAdapter();
    private final TicketAdapter ready = new TicketAdapter();
    private final Handler ticker = new Handler(Looper.getMainLooper());

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            b.clock.setText(TimeFmt.clock(new Date()));
            accepted.notifyDataSetChanged();
            cooking.notifyDataSetChanged();
            ready.notifyDataSetChanged();
            ticker.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!StaffSession.requireStaff(this)) return;
        b = ActivityKitchenBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        Ui.applyInsets(this, R.color.k_bg, true);

        setUpColumn(b.listAccepted, accepted);
        setUpColumn(b.listCooking, cooking);
        setUpColumn(b.listReady, ready);

        // Phone: one column at a time. Tablet: all three.
        boolean wide = getResources().getBoolean(R.bool.kitchen_wide);
        Ui.show(b.columnToggle, !wide);
        if (!wide) {
            b.columnToggle.check(R.id.showAccepted);
            b.columnToggle.addOnButtonCheckedListener((g, id, checked) -> { if (checked) showColumn(id); });
            showColumn(R.id.showAccepted);
        }

        b.menuButton.setOnClickListener(v -> StaffSession.showAccountMenu(this, b.menuButton));
        // Back arrow: same as the phone's back button (the owner returns to the owner screens)
        b.backButton.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        restaurantListener = ConfigRepository.observeRestaurant(r -> b.restaurantName.setText(r.name));
        ordersListener = OrderRepository.observeKitchenOrders(list -> {
            allOrders = list;
            render();
        });
    }

    private void setUpColumn(RecyclerView list, TicketAdapter adapter) {
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
    }

    private void showColumn(int id) {
        Ui.show(b.colAccepted, id == R.id.showAccepted);
        Ui.show(b.colCooking, id == R.id.showCooking);
        Ui.show(b.colReady, id == R.id.showReady);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ticker.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ticker.removeCallbacks(tick);
    }

    // ------------------------------------------------------------------ render

    private void render() {
        List<Order> a = new ArrayList<>();
        List<Order> c = new ArrayList<>();
        List<Order> r = new ArrayList<>();
        for (Order o : allOrders) {
            if (!ALL.equals(station) && !hasStation(o, station)) continue;
            if (OrderStatus.ACCEPTED.equals(o.status)) a.add(o);
            else if (OrderStatus.COOKING.equals(o.status)) c.add(o);
            else if (OrderStatus.READY.equals(o.status)) r.add(o);
        }
        // Oldest ticket first
        Collections.sort(a, (x, y) -> Long.compare(millis(x.acceptedAt), millis(y.acceptedAt)));
        Collections.sort(c, (x, y) -> Long.compare(millis(x.acceptedAt), millis(y.acceptedAt)));
        Collections.sort(r, (x, y) -> Long.compare(millis(x.readyAt), millis(y.readyAt)));
        accepted.setOrders(a);
        cooking.setOrders(c);
        ready.setOrders(r);

        b.headAccepted.setText("Accepted " + a.size());
        b.headCooking.setText("Cooking " + c.size());
        b.headReady.setText("Ready " + r.size());
        ((TextView) b.showAccepted).setText("Accepted " + a.size());
        ((TextView) b.showCooking).setText("Cooking " + c.size());
        ((TextView) b.showReady).setText("Ready " + r.size());
        b.activeCount.setText(allOrders.size() + " active tickets");
        buildStationChips();
    }

    private static long millis(Timestamp t) {
        return t == null ? Long.MAX_VALUE : t.toDate().getTime();
    }

    private static boolean hasStation(Order o, String st) {
        for (OrderItem it : o.items) if (st.equals(it.station)) return true;
        return false;
    }

    /** "All stations", "Grill 3", "Tandoor 1"... counts tickets that need that station. */
    private void buildStationChips() {
        b.stationChips.removeAllViews();
        addStationChip(ALL, "All stations");
        for (String st : Station.ALL) {
            int n = 0;
            for (Order o : allOrders) if (hasStation(o, st)) n++;
            addStationChip(st, Ui.capitalize(st) + " " + n);
        }
    }

    private void addStationChip(String key, String label) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_kitchen_chip, b.stationChips, false);
        chip.setText(label);
        chip.setChecked(key.equals(station));
        chip.setOnClickListener(v -> {
            station = key;
            render();
        });
        b.stationChips.addView(chip);
    }


    // ------------------------------------------------------------------ actions

    private void startCooking(Order o) {
        if (!canMove(o, OrderStatus.COOKING)) return;
        KitchenRepository.startCooking(o.id).addOnFailureListener(this::updateFailed);
    }

    private void markReady(Order o) {
        if (!canMove(o, OrderStatus.READY)) return;
        KitchenRepository.markReady(o.id).addOnFailureListener(this::updateFailed);
    }

    /** Precondition: the order's STATE must allow the change (see OrderLifecycle). */
    private boolean canMove(Order o, String next) {
        try {
            OrderLifecycle.requireTransition(o.status, next);
            return true;
        } catch (IllegalOrderTransitionException e) {
            LOG.log(Level.WARNING, "Kitchen status change refused", e); // message names both statuses
            Ui.toast(this, "This ticket has already moved on.");
            return false;
        }
    }

    private void updateFailed(Exception e) {
        LOG.log(Level.WARNING, "Kitchen ticket update failed", e);
        Ui.toast(this, "Could not update the ticket. Check the internet.");
    }

    // ------------------------------------------------------------------ adapter

    private class TicketAdapter extends RecyclerView.Adapter<TicketAdapter.Holder> {
        private List<Order> orders = new ArrayList<>();

        void setOrders(List<Order> list) {
            orders = list;
            notifyDataSetChanged();
        }

        class Holder extends RecyclerView.ViewHolder {
            final ItemKitchenTicketBinding b;
            Holder(ItemKitchenTicketBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemKitchenTicketBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            Order o = orders.get(position);
            h.b.ticket.setText(o.ticket());
            h.b.table.setText("Table " + o.tableNumber);
            h.b.waiter.setText(o.placedByName == null ? "" : o.placedByName);

            boolean isReady = OrderStatus.READY.equals(o.status);
            // Timer: since accepted (since ready for the Ready column)
            h.b.timer.setText(TimeFmt.countUp(isReady ? o.readyAt : o.acceptedAt));

            // Late colours, compared with the estimate the waiter's phone worked out
            int edge = R.color.k_line;
            String late = null;
            if (!isReady && o.estimatedReadyAt != null && o.acceptedAt != null) {
                long now = System.currentTimeMillis();
                long start = o.acceptedAt.toDate().getTime();
                long due = o.estimatedReadyAt.toDate().getTime();
                if (now > due) {
                    edge = R.color.chili;
                    late = ((now - due) / 60000 + 1) + " min late";
                } else if (now > start + (due - start) * 8 / 10) {
                    edge = R.color.saffron;
                }
            } else if (isReady) {
                edge = R.color.leaf;
            }
            h.b.edge.setBackgroundColor(Ui.color(h.itemView.getContext(), edge));
            Ui.show(h.b.lateLabel, late != null);
            h.b.lateLabel.setText(late);

            // Dishes. With a station filter, other stations' dishes are faded.
            h.b.itemsContainer.removeAllViews();
            for (OrderItem it : o.items) addDishRow(h.b.itemsContainer, it,
                    ALL.equals(station) || station.equals(it.station));

            if (isReady) {
                Ui.show(h.b.actionButton, false);
                Ui.show(h.b.waitingText, true);
                h.b.waiter.setText("Waiter notified");
            } else {
                Ui.show(h.b.actionButton, true);
                Ui.show(h.b.waitingText, false);
                boolean accepted = OrderStatus.ACCEPTED.equals(o.status);
                h.b.actionButton.setText(accepted ? "Start cooking" : "Mark ready");
                h.b.actionButton.setOnClickListener(v -> {
                    v.setEnabled(false); // avoid double taps; the list refreshes from Firestore
                    if (accepted) startCooking(o);
                    else markReady(o);
                });
                h.b.actionButton.setEnabled(true);
            }
        }

        /** "2x Garlic Naan", note "Extra butter", station "tandoor". */
        private void addDishRow(LinearLayout container, OrderItem it, boolean highlight) {
            View row = getLayoutInflater().inflate(R.layout.item_kitchen_dish, container, false);
            TextView qty = row.findViewById(R.id.qty);
            TextView name = row.findViewById(R.id.name);
            TextView note = row.findViewById(R.id.note);
            TextView st = row.findViewById(R.id.station);
            qty.setText(it.qty + "x");
            String size = it.sizeName == null || it.sizeName.isEmpty() ? "" : ", " + it.sizeName;
            name.setText(it.name + size);
            boolean hasNote = it.notes != null && !it.notes.isEmpty();
            Ui.show(note, hasNote);
            note.setText(it.notes);
            st.setText(it.station);
            row.setAlpha(highlight ? 1f : 0.4f);
            container.addView(row);
        }

        @Override
        public int getItemCount() { return orders.size(); }
    }

    @Override
    protected void onDestroy() {
        ticker.removeCallbacks(tick);
        if (ordersListener != null) ordersListener.remove();
        if (restaurantListener != null) restaurantListener.remove();
        super.onDestroy();
    }
}
