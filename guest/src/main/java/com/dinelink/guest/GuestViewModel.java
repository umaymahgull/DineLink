package com.dinelink.guest;

import android.app.Application;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.dinelink.core.cart.Cart;
import com.dinelink.core.cart.CartAutoSaver;
import com.dinelink.core.cart.CartLineFactory;
import com.dinelink.core.cart.CartStore;
import com.dinelink.core.data.AuthRepository;
import com.dinelink.core.data.BillRepository;
import com.dinelink.core.data.CallRepository;
import com.dinelink.core.data.ConfigRepository;
import com.dinelink.core.data.MenuRepository;
import com.dinelink.core.data.OrderRepository;
import com.dinelink.core.data.SessionRepository;
import com.dinelink.core.data.TableRepository;
import com.dinelink.core.data.UserRepository;
import com.dinelink.core.exception.CartStorageException;
import com.dinelink.core.exception.OrderValidationException;
import com.dinelink.core.model.AppUser;
import com.dinelink.core.model.Bill;
import com.dinelink.core.model.CallStatus;
import com.dinelink.core.model.CartLine;
import com.dinelink.core.model.Category;
import com.dinelink.core.model.Deal;
import com.dinelink.core.model.DiningTable;
import com.dinelink.core.model.Member;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderStatus;
import com.dinelink.core.model.Restaurant;
import com.dinelink.core.model.ServiceCall;
import com.dinelink.core.model.Session;
import com.dinelink.core.model.SessionStatus;
import com.dinelink.core.order.OrderBuilder;
import com.dinelink.core.util.NotificationHelper;
import com.dinelink.core.util.Prefs;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;

import org.json.JSONException;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Shared state for the whole guest app (activity-scoped): the table, my session,
 * the menu, my orders, waiter calls, the bill and the cart.
 *
 * <p>MVC / OBSERVER: the fragments (VIEW) observe the LiveData below and call the action methods;
 * this class (CONTROLLER) turns those calls into changes on the MODEL ({@link Cart}, the
 * repositories). The cart logic itself lives in {@link Cart}, the file saving in
 * {@link CartStore} / {@link CartAutoSaver}, and building an order in {@link OrderBuilder}.</p>
 */
public class GuestViewModel extends AndroidViewModel {

    private static final Logger LOG = Logger.getLogger(GuestViewModel.class.getName());
    /** A guest may send one order every 20 seconds (stops double taps creating two orders). */
    static final long MIN_ORDER_GAP_MS = 20_000;
    private static final String CART_FILE = "cart.json";

    /** Am I a member of this table's current session? */
    public static final String CHECKING = "checking";
    public static final String MEMBER = "member";
    public static final String NOT_MEMBER = "not_member";

    /** Simple result callback for actions such as joining or placing an order. */
    public interface Result {
        void done(boolean ok, String message);
    }

    // ---- LiveData the screens observe ----
    public final MutableLiveData<DiningTable> table = new MutableLiveData<>();
    public final MutableLiveData<Boolean> tableMissing = new MutableLiveData<>(false);
    public final MutableLiveData<String> membership = new MutableLiveData<>(CHECKING);
    public final MutableLiveData<Restaurant> restaurant = new MutableLiveData<>(new Restaurant());
    public final MutableLiveData<List<Category>> categories = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<MenuItem>> menuItems = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<Deal>> deals = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<AppUser> me = new MutableLiveData<>();
    public final MutableLiveData<Set<String>> favourites = new MutableLiveData<>(new HashSet<>());
    public final MutableLiveData<Session> session = new MutableLiveData<>();
    public final MutableLiveData<List<Member>> members = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<Order>> orders = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<List<ServiceCall>> calls = new MutableLiveData<>(new ArrayList<>());
    public final MutableLiveData<Bill> bill = new MutableLiveData<>();
    public final MutableLiveData<List<CartLine>> cart = new MutableLiveData<>(new ArrayList<>());

    private String tableId;
    private String uid;
    private String joinedSessionId;      // the session I am a member of (may be closed later)
    private String checkedSessionId;     // last table session we checked membership for
    private long lastOrderAt = 0;        // for the "one order per 20 seconds" limit

    private final Cart cartModel = new Cart();
    private CartAutoSaver autoSaver;

    private final List<ListenerRegistration> baseListeners = new ArrayList<>();
    private final List<ListenerRegistration> sessionListeners = new ArrayList<>();
    private final Map<String, String> lastOrderStatus = new HashMap<>();
    private final Map<String, String> lastCallStatus = new HashMap<>();
    private boolean ordersLoadedOnce = false;
    private boolean callsLoadedOnce = false;

    public GuestViewModel(@NonNull Application app) {
        super(app);
    }

    // ===================================================================================
    // Start-up
    // ===================================================================================

    /** Called once by GuestMainActivity. Safe to call again (e.g. after rotation). */
    public void start(String tableId) {
        if (tableId == null || tableId.equals(this.tableId)) return;
        this.tableId = tableId;
        this.uid = AuthRepository.uid();
        loadCart();

        baseListeners.add(ConfigRepository.observeRestaurant(restaurant::setValue));
        baseListeners.add(MenuRepository.observeCategories(categories::setValue));
        baseListeners.add(MenuRepository.observeMenuItems(menuItems::setValue));
        baseListeners.add(MenuRepository.observeDeals(deals::setValue));
        if (uid != null) {
            baseListeners.add(UserRepository.observeUser(uid, me::setValue));
            baseListeners.add(UserRepository.observeFavourites(uid, favourites::setValue));
        }
        baseListeners.add(TableRepository.observeTable(tableId, this::onTable));

        // Reopening the app at the same table: try the last session we joined (e.g. to see the receipt)
        String lastTable = Prefs.getString(getApplication(), Prefs.LAST_TABLE_ID);
        String lastSession = Prefs.getString(getApplication(), Prefs.LAST_SESSION_ID);
        if (tableId.equals(lastTable) && lastSession != null && uid != null) {
            SessionRepository.getMyMembership(lastSession, uid).addOnSuccessListener(doc -> {
                if (doc.exists() && joinedSessionId == null) attachSession(lastSession);
            });
        }
    }

    private void onTable(DiningTable t) {
        if (t == null) {
            tableMissing.setValue(true);
            table.setValue(null);
            if (CHECKING.equals(membership.getValue())) membership.setValue(NOT_MEMBER);
            return;
        }
        tableMissing.setValue(false);
        table.setValue(t);

        String sid = t.isOpen() ? t.sessionId : null;
        if (sid == null) {
            checkedSessionId = null;
            if (!MEMBER.equals(membership.getValue()) || joinedSessionId == null) membership.setValue(NOT_MEMBER);
            return;
        }
        if (sid.equals(joinedSessionId)) {
            membership.setValue(MEMBER);
            return;
        }
        if (sid.equals(checkedSessionId)) return;
        checkedSessionId = sid;
        // Reading my own member document only works if I joined before
        SessionRepository.getMyMembership(sid, uid)
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        attachSession(sid);
                        membership.setValue(MEMBER);
                    } else {
                        membership.setValue(NOT_MEMBER);
                    }
                })
                .addOnFailureListener(e -> membership.setValue(NOT_MEMBER));
    }

    /** Starts listening to everything that belongs to my session. */
    private void attachSession(String sid) {
        if (sid.equals(joinedSessionId)) return;
        for (ListenerRegistration r : sessionListeners) r.remove();
        sessionListeners.clear();
        joinedSessionId = sid;
        ordersLoadedOnce = false;
        callsLoadedOnce = false;
        lastOrderStatus.clear();
        lastCallStatus.clear();

        Prefs.putString(getApplication(), Prefs.LAST_TABLE_ID, tableId);
        Prefs.putString(getApplication(), Prefs.LAST_SESSION_ID, sid);

        sessionListeners.add(SessionRepository.observeSession(sid, session::setValue));
        sessionListeners.add(SessionRepository.observeMembers(sid, members::setValue));
        sessionListeners.add(OrderRepository.observeSessionOrders(sid, this::onOrders));
        sessionListeners.add(CallRepository.observeSessionCalls(sid, this::onCalls));
        sessionListeners.add(BillRepository.observeBill(sid, bill::setValue));
    }

    /** Fires a local notification when one of our orders becomes ready (Section 13). */
    private void onOrders(List<Order> list) {
        for (Order o : list) {
            String before = lastOrderStatus.get(o.id);
            if (ordersLoadedOnce && OrderStatus.READY.equals(o.status) && !OrderStatus.READY.equals(before)) {
                NotificationHelper.orderReady(getApplication(), o.ticket(), o.tableNumber);
            }
            lastOrderStatus.put(o.id, o.status);
        }
        ordersLoadedOnce = true;
        orders.setValue(list);
    }

    private void onCalls(List<ServiceCall> list) {
        for (ServiceCall c : list) {
            String before = lastCallStatus.get(c.id);
            if (callsLoadedOnce && CallStatus.ACKNOWLEDGED.equals(c.status) && CallStatus.OPEN.equals(before)) {
                NotificationHelper.callAcknowledged(getApplication(), c.type);
            }
            lastCallStatus.put(c.id, c.status);
        }
        callsLoadedOnce = true;
        calls.setValue(list);
    }

    @Override
    protected void onCleared() {
        for (ListenerRegistration r : baseListeners) r.remove();
        for (ListenerRegistration r : sessionListeners) r.remove();
        if (autoSaver != null) autoSaver.shutdown(); // writes the last change, then stops the thread
        super.onCleared();
    }

    // ===================================================================================
    // Simple getters used by the screens
    // ===================================================================================

    public String getTableId() { return tableId; }
    public String getUid() { return uid; }
    public String getJoinedSessionId() { return joinedSessionId; }

    public int tableNumber() {
        DiningTable t = table.getValue();
        if (t != null) return t.number;
        try {
            return Integer.parseInt(tableId.replaceAll("[^0-9]", ""));
        } catch (NumberFormatException e) {
            LOG.log(Level.FINE, "Table id has no number", e); // the message holds the id
            return 0;
        }
    }

    /** Ordering is allowed only while the table is open for MY session. */
    public boolean canOrder() {
        DiningTable t = table.getValue();
        Session s = session.getValue();
        return t != null && t.isOpen() && joinedSessionId != null && joinedSessionId.equals(t.sessionId)
                && (s == null || SessionStatus.ACTIVE.equals(s.status));
    }

    public List<String> allergenAvoid() {
        AppUser u = me.getValue();
        return u != null && u.allergenAvoid != null ? u.allergenAvoid : new ArrayList<>();
    }

    /** My display name at this table (falls back to "Guest ABC"). */
    public String myName() {
        List<Member> list = members.getValue();
        if (list != null) for (Member m : list) if (m.uid != null && m.uid.equals(uid) && m.displayName != null) return m.displayName;
        AppUser u = me.getValue();
        if (u != null && u.displayName != null) return u.displayName;
        return AuthRepository.defaultGuestName(uid);
    }

    /** Finds a dish by its id in the loaded menu (null if not found). */
    public MenuItem findItem(String itemId) {
        List<MenuItem> list = menuItems.getValue();
        if (list == null) return null;
        return list.stream().filter(m -> m.id.equals(itemId)).findFirst().orElse(null);
    }

    /** Finds a deal by its id in the loaded deals (null if not found). */
    public Deal findDeal(String dealId) {
        List<Deal> list = deals.getValue();
        if (list == null) return null;
        return list.stream().filter(d -> d.id.equals(dealId)).findFirst().orElse(null);
    }

    /** Orders that are still moving (for the badge on the Orders tab); the STATE object decides. */
    public int activeOrderCount() {
        List<Order> list = orders.getValue();
        return list == null ? 0 : (int) list.stream().filter(Order::isActive).count();
    }

    // ===================================================================================
    // Actions
    // ===================================================================================

    /** JoinTableFragment: creates my member document. The rules check the PIN. */
    public void join(String name, String pin, Result result) {
        DiningTable t = table.getValue();
        if (t == null || !t.isOpen()) {
            result.done(false, "Table not open yet. Ask your waiter.");
            return;
        }
        String sid = t.sessionId;
        String cleanName = name == null || name.trim().isEmpty() ? AuthRepository.defaultGuestName(uid) : name.trim();
        SessionRepository.joinSession(sid, uid, cleanName, t.requirePin ? pin : null)
                .addOnSuccessListener(v -> {
                    attachSession(sid);
                    membership.setValue(MEMBER);
                    Map<String, Object> m = new HashMap<>();
                    m.put("lastTableId", tableId);
                    UserRepository.update(uid, m);
                    result.done(true, null);
                })
                .addOnFailureListener(e -> result.done(false, isPermissionDenied(e)
                        ? "Wrong PIN, or the table was closed. Check with your waiter."
                        : "Could not join. Check your internet and try again."));
    }

    public void callWaiter(String type, Result result) {
        DiningTable t = table.getValue();
        if (!canOrder() || t == null) {
            result.done(false, "Join your table first.");
            return;
        }
        CallRepository.callWaiter(joinedSessionId, t.id, t.number, type)
                .addOnSuccessListener(v -> result.done(true, "Waiter notified"))
                .addOnFailureListener(e -> result.done(false, "Could not call the waiter. Try again."));
    }

    public void cancelOrder(String orderId, Result result) {
        OrderRepository.cancel(orderId)
                .addOnSuccessListener(v -> result.done(true, "Order cancelled"))
                .addOnFailureListener(e -> result.done(false, "Too late to cancel: the waiter already accepted it."));
    }

    // ===================================================================================
    // Cart (the MODEL is Cart; it is saved to a JSON file by a background thread)
    // ===================================================================================

    /** Loads the saved cart and starts observing the cart model (OBSERVER pattern). */
    private void loadCart() {
        if (autoSaver != null) return; // already loaded: the cart in memory matches the file
        CartStore store = new CartStore(new File(getApplication().getFilesDir(), CART_FILE));
        cartModel.addListener(this::publishCart);
        cartModel.replaceAll(readSavedCart(store));
        autoSaver = new CartAutoSaver(store);
        cartModel.addListener(autoSaver); // added after loading, so loading does not re-save the file
    }

    /** Reads cart.json; carts saved by the old version (in SharedPreferences) are moved over once. */
    private List<CartLine> readSavedCart(CartStore store) {
        try {
            if (store.exists()) return store.load();
            String legacy = Prefs.getString(getApplication(), Prefs.CART_JSON);
            if (legacy == null) return new ArrayList<>();
            List<CartLine> lines = CartStore.fromJson(legacy);
            store.save(lines);
            Prefs.putString(getApplication(), Prefs.CART_JSON, null);
            return lines;
        } catch (CartStorageException | JSONException e) {
            LOG.log(Level.WARNING, "Saved cart could not be read; starting with an empty cart", e);
            return new ArrayList<>();
        }
    }

    /** Observer callback: pushes the new cart to the screens. */
    private void publishCart(List<CartLine> snapshot) {
        if (Looper.myLooper() == Looper.getMainLooper()) cart.setValue(snapshot);
        else cart.postValue(snapshot);
    }

    /** @return number of dishes in the cart */
    public int cartCount() {
        return cartModel.count();
    }

    /** @return price of everything in the cart */
    public int cartSubtotal() {
        return cartModel.subtotal();
    }

    /** Adds a line, or increases the quantity if the same dish/size/note is already there. */
    public void addToCart(CartLine line) {
        cartModel.add(line);
    }

    /** Builds a cart line for a dish (unit price includes the size delta). See {@link CartLineFactory}. */
    public static CartLine lineFor(MenuItem m, String sizeName, int sizeDelta, int qty, String notes, String source) {
        return CartLineFactory.fromMenuItem(m, sizeName, sizeDelta, qty, notes, source);
    }

    /** A deal goes in as one line at the deal price; the kitchen sees the dishes in the note. */
    public void addDeal(Deal d) {
        addToCart(CartLineFactory.fromDeal(d, this::findItem));
    }

    /** +1 / -1 on a cart row; going below 1 removes the row. */
    public void changeQty(int index, int delta) {
        cartModel.changeQty(index, delta);
    }

    /** Removes one cart row. */
    public void removeLine(int index) {
        cartModel.remove(index);
    }

    /** Empties the cart. */
    public void clearCart() {
        cartModel.clear();
    }

    // ===================================================================================
    // Place order (the ONLY way an order is created)
    // ===================================================================================

    /**
     * Checks the cart and the table, builds the order with {@link OrderBuilder} and sends it.
     *
     * @param note   the guest's note for the kitchen
     * @param result told whether it worked, with a message for the guest
     */
    public void placeOrder(String note, Result result) {
        DiningTable t = table.getValue();
        if (cartModel.isEmpty()) { result.done(false, OrderBuilder.MSG_EMPTY); return; }
        if (!canOrder() || t == null) { result.done(false, "This table is not open for ordering. Ask your waiter."); return; }
        long now = System.currentTimeMillis();
        if (now - lastOrderAt < MIN_ORDER_GAP_MS) { result.done(false, "Please wait a few seconds before ordering again."); return; }

        Map<String, Object> order;
        try {
            order = new OrderBuilder()
                    .session(joinedSessionId)
                    .table(t.id, t.number)
                    .placedBy(uid, myName())
                    .lines(cartModel.snapshot())
                    .note(note)
                    .dishAvailable(this::dishAvailable)
                    .dealActive(this::dealActive)
                    .build();
        } catch (OrderValidationException e) {
            LOG.log(Level.INFO, "Order not sent: {0}", e.getMessage());
            result.done(false, e.getMessage());
            return;
        }
        send(order, now, result);
    }

    private void send(Map<String, Object> order, long now, Result result) {
        lastOrderAt = now;
        OrderRepository.placeOrder(order)
                .addOnSuccessListener(v -> {
                    clearCart();
                    result.done(true, "Order sent. Your waiter will confirm it.");
                })
                .addOnFailureListener(e -> {
                    LOG.log(Level.WARNING, "Placing the order failed", e);
                    lastOrderAt = 0;
                    result.done(false, isPermissionDenied(e)
                            ? "This table was closed. Ask your waiter."
                            : "Could not send the order. Check your internet and try again.");
                });
    }

    private boolean dishAvailable(String itemId) {
        MenuItem m = findItem(itemId);
        return m != null && m.isAvailable;
    }

    private boolean dealActive(String dealId) {
        Deal d = findDeal(dealId);
        return d != null && d.isActive;
    }

    /** True when Firestore refused the write because of the security rules (wrong PIN, table closed...). */
    private static boolean isPermissionDenied(Exception e) {
        return e instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) e).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED;
    }

    /** Adds or removes a dish from my favourites. */
    public void setFavourite(String itemId, boolean fav) {
        if (uid != null) UserRepository.setFavourite(uid, itemId, fav);
    }
}
