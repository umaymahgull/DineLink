package com.dinelink.core.model;

import com.dinelink.core.order.OrderLifecycle;
import com.dinelink.core.order.OrderState;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.Exclude;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** orders/{orderId} - one submitted cart. */
public class Order {
    @DocumentId public String id;
    public String sessionId;
    public String tableId;
    public int tableNumber;
    public String placedByUid;
    public String placedByName;
    public String status = OrderStatus.PENDING;
    public List<OrderItem> items = new ArrayList<>();
    public int subtotal;
    public String note;
    public String source = "manual";
    public Timestamp createdAt;
    public Timestamp acceptedAt;
    public Timestamp cookingAt;
    public Timestamp readyAt;
    public Timestamp servedAt;
    public String acceptedBy;
    public Timestamp estimatedReadyAt;

    public Order() { }

    /** Short ticket number shown on screens (never stored): first 4 characters of the id. */
    public String ticket() {
        if (id == null || id.length() < 4) return "----";
        return id.substring(0, 4).toUpperCase(Locale.US);
    }

    /** The STATE object for the current status (see {@link OrderLifecycle}). */
    @Exclude
    public OrderState state() {
        return OrderLifecycle.of(status);
    }

    /** Rejected and cancelled orders are not charged. */
    @Exclude
    public boolean isBillable() {
        return state().isBillable();
    }

    /** Still moving through the kitchen: pending, accepted, cooking or ready. */
    @Exclude
    public boolean isActive() {
        return state().isActive();
    }

    /** "2x Mango Lassi, 1x Masala Fries" */
    public String summary() {
        StringBuilder sb = new StringBuilder();
        for (OrderItem it : items) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(it.qty).append("x ").append(it.name);
        }
        return sb.toString();
    }

    /** Millis for sorting; a just-written order has no server time yet, so it sorts last (newest). */
    public long createdMillis() {
        return createdAt == null ? Long.MAX_VALUE : createdAt.toDate().getTime();
    }
}
