package com.dinelink.staff;

import com.dinelink.core.data.TableRepository;
import com.dinelink.core.data.OrderRepository;
import com.dinelink.core.data.MenuRepository;
import com.dinelink.core.data.KitchenRepository;
import com.dinelink.core.data.ConfigRepository;
import com.dinelink.core.data.CallRepository;
import com.dinelink.core.data.BillRepository;
import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.dinelink.core.model.Bill;
import com.dinelink.core.model.CallStatus;
import com.dinelink.core.model.DiningTable;
import com.dinelink.core.model.DishStat;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderItem;
import com.dinelink.core.model.OrderStatus;
import com.dinelink.core.model.PrivateConfig;
import com.dinelink.core.model.Restaurant;
import com.dinelink.core.model.ServiceCall;
import com.dinelink.core.exception.IllegalOrderTransitionException;
import com.dinelink.core.order.OrderLifecycle;
import com.dinelink.core.util.NotificationHelper;
import com.dinelink.core.util.PrepEstimator;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Everything the waiter screens show, loaded once for the whole WaiterActivity:
 * tables, pending orders, kitchen orders, calls and bills waiting for confirmation.
 * Also fires local notifications for new calls and for food that is ready to serve.
 */
public class WaiterViewModel extends AndroidViewModel {

    private static final Logger LOG = Logger.getLogger(WaiterViewModel.class.getName());
    /** Shown when the order changed on another phone before this tap arrived. */
    static final String MSG_MOVED_ON = "This order has already moved on. The list will refresh.";

    /** Result of an action, shown as a short message. */
    public interface Result {
        void done(boolean ok, String message);
    }

    public final MutableLiveData<List<DiningTable>> tables = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<Order>> pendingOrders = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<Order>> kitchenOrders = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<ServiceCall>> calls = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<Bill>> requestedBills = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<Restaurant> restaurant = new MutableLiveData<>(new Restaurant());
    /** Orders the kitchen marked READY: the waiter must carry them to the table and tap "Mark served". */
    public final MutableLiveData<List<Order>> readyOrders = new MutableLiveData<>(new ArrayList<>());
    /** A one-time message such as "Table 4: food is ready" (WaiterActivity shows it, then clears it). */
    public final MutableLiveData<String> readyAlert = new MutableLiveData<>();

    private PrivateConfig privateConfig = new PrivateConfig();
    private Map<String, DishStat> stats = new HashMap<>();
    private final Map<String, Integer> prepMinutes = new HashMap<>();

    // For notifications: what we have already seen, so we only notify about NEW things
    private final Set<String> seenCalls = new HashSet<>();
    private final Set<String> seenReady = new HashSet<>();
    private boolean callsLoaded = false;
    private boolean kitchenLoaded = false;

    private final List<ListenerRegistration> listeners = new ArrayList<>();

    public WaiterViewModel(@NonNull Application app) {
        super(app);
        listeners.add(TableRepository.observeTables(tables::setValue));
        listeners.add(OrderRepository.observePendingOrders(pendingOrders::setValue));
        listeners.add(OrderRepository.observeKitchenOrders(this::onKitchenOrders));
        listeners.add(CallRepository.observeActiveCalls(this::onCalls));
        listeners.add(BillRepository.observeRequestedBills(requestedBills::setValue));
        listeners.add(ConfigRepository.observeRestaurant(restaurant::setValue));
        listeners.add(ConfigRepository.observePrivate(cfg -> {
            if (cfg != null) privateConfig = cfg;
        }));
        listeners.add(KitchenRepository.observeStats(s -> stats = s));
        listeners.add(MenuRepository.observeMenuItems(items -> {
            prepMinutes.clear();
            for (MenuItem m : items) prepMinutes.put(m.id, m.prepMinutes);
        }));
    }

    private void onCalls(List<ServiceCall> list) {
        for (ServiceCall c : list) {
            boolean isNew = seenCalls.add(c.id + "_" + c.createdAt);
            if (isNew && callsLoaded && CallStatus.OPEN.equals(c.status)) {
                NotificationHelper.newCall(getApplication(), c.tableNumber, c.type);
            }
        }
        callsLoaded = true;
        calls.setValue(list);
    }

    /**
     * Kitchen orders changed. Picks out the READY ones for the Orders tab and, when an order has
     * just become ready, raises an in-app alert. (The phone notification is sent by ReadyOrderNotifier.)
     */
    private void onKitchenOrders(List<Order> list) {
        List<Order> ready = new ArrayList<>();
        for (Order o : list) {
            if (!OrderStatus.READY.equals(o.status)) continue;
            ready.add(o);
            boolean isNew = seenReady.add(o.id);
            if (isNew && kitchenLoaded) {
                readyAlert.setValue("Table " + o.tableNumber + ": food is ready to serve");
            }
        }
        kitchenLoaded = true;
        kitchenOrders.setValue(list);
        readyOrders.setValue(ready);
    }

    // ------------------------------------------------------------------ helpers for screens

    public PrivateConfig privateConfig() { return privateConfig; }

    public DiningTable findTable(String tableId) {
        List<DiningTable> list = tables.getValue();
        if (list != null) for (DiningTable t : list) if (t.id.equals(tableId)) return t;
        return null;
    }

    public boolean hasActiveCall(String tableId) {
        List<ServiceCall> list = calls.getValue();
        if (list != null) for (ServiceCall c : list) if (tableId.equals(c.tableId)) return true;
        return false;
    }

    public boolean isBilling(DiningTable t) {
        if (t.sessionId == null) return false;
        List<Bill> list = requestedBills.getValue();
        if (list != null) for (Bill b : list) if (t.sessionId.equals(b.id)) return true;
        return false;
    }

    /** Badge on the Calls tab: calls nobody answered yet. */
    public int openCallCount() {
        int n = 0;
        List<ServiceCall> list = calls.getValue();
        if (list != null) for (ServiceCall c : list) if (CallStatus.OPEN.equals(c.status)) n++;
        return n;
    }

    // ------------------------------------------------------------------ actions

    public void openTable(DiningTable t, int seats, String pin, Result r) {
        report(TableRepository.openTable(t, seats, privateConfig, pin,
                StaffSession.uid(), StaffSession.name()), "Table " + t.number + " is open.", r);
    }

    /**
     * Accepts an order and works out when it should be ready (Section 10.3):
     * the slowest dish, plus a delay when the same stations are already busy.
     */
    public void accept(Order o, Result r) {
        if (!canMove(o, OrderStatus.ACCEPTED, r)) return;
        DiningTable t = findTable(o.tableId);
        if (t == null || !t.isOpen() || !o.sessionId.equals(t.sessionId)) {
            r.done(false, "Accepting needs the table to be open.");
            return;
        }
        int busy = busyTicketsAtStations(o);
        Timestamp eta = PrepEstimator.estimateReadyAt(o, stats, prepMinutes, busy);
        report(OrderRepository.accept(o.id, StaffSession.uid(), eta),
                "Sent to the kitchen.", r);
    }

    /** How many accepted or cooking tickets share a kitchen station with this order. */
    private int busyTicketsAtStations(Order order) {
        Set<String> stations = new HashSet<>();
        for (OrderItem it : order.items) stations.add(it.station);
        List<Order> list = kitchenOrders.getValue();
        if (list == null) return 0;
        return (int) list.stream()
                .filter(k -> k.state().usesKitchenStation())
                .filter(k -> k.items.stream().anyMatch(it -> stations.contains(it.station)))
                .count();
    }

    /** Waiter rejects a pending order. */
    public void reject(Order o, Result r) {
        if (!canMove(o, OrderStatus.REJECTED, r)) return;
        report(OrderRepository.reject(o.id), "Order rejected.", r);
    }

    /** Waiter brought a ready order to the table. */
    public void markServed(Order o, Result r) {
        if (!canMove(o, OrderStatus.SERVED, r)) return;
        report(OrderRepository.markServed(o.id), "Marked as served.", r);
    }

    /**
     * Precondition for every status change: the STATE object must allow it. A refused change
     * means the list on this phone is out of date, so nothing is written to Firestore.
     */
    private static boolean canMove(Order o, String next, Result r) {
        try {
            OrderLifecycle.requireTransition(o.status, next);
            return true;
        } catch (IllegalOrderTransitionException e) {
            LOG.log(Level.WARNING, "Waiter status change refused", e); // message names both statuses
            r.done(false, MSG_MOVED_ON);
            return false;
        }
    }

    public void acknowledge(ServiceCall c, Result r) {
        report(CallRepository.acknowledge(c.id, StaffSession.uid()), "The guest sees you are on the way.", r);
    }

    public void resolve(ServiceCall c, Result r) {
        report(CallRepository.resolve(c.id), "Call closed.", r);
    }

    public void confirmPayment(DiningTable t, Result r) {
        report(BillRepository.confirmPayment(t.sessionId, t.id, StaffSession.uid()),
                "Payment confirmed. Table " + t.number + " is closed.", r);
    }

    public void closeTable(DiningTable t, String reason, Result r) {
        report(TableRepository.closeTable(t.id, t.sessionId, reason),
                "Table " + t.number + " is closed.", r);
    }

    private static void report(Task<Void> task, String okMessage, Result r) {
        task.addOnSuccessListener(v -> r.done(true, okMessage))
                .addOnFailureListener(e -> {
                    LOG.log(Level.WARNING, "Staff action failed", e);
                    r.done(false, "That did not work. Check the internet and try again.");
                });
    }

    @Override
    protected void onCleared() {
        for (ListenerRegistration l : listeners) l.remove();
        listeners.clear();
    }
}
