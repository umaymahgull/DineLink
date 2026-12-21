package com.dinelink.staff;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderItem;
import com.dinelink.core.model.OrderStatus;
import com.dinelink.core.ui.LineViews;
import com.dinelink.core.ui.StatusChip;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Money;
import com.dinelink.core.util.TimeFmt;
import com.dinelink.staff.databinding.ItemStaffOrderBinding;

/**
 * Fills one order card (item_staff_order.xml). Used by the Orders queue and the table sheet,
 * so both look the same. Pending: Reject / Accept. Ready: Mark served.
 */
public final class StaffOrderCard {
    private StaffOrderCard() { }

    public interface Actions {
        void accept(Order o);
        void reject(Order o);
        void served(Order o);
    }

    public static ItemStaffOrderBinding inflate(ViewGroup parent) {
        return ItemStaffOrderBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
    }

    /**
     * @param showTable true on the Orders queue (big table number, "Table 4" heading)
     */
    public static void bind(ItemStaffOrderBinding b, Order o, boolean showTable, Actions actions) {
        Ui.show(b.tableBadge, showTable);
        if (showTable) {
            b.tableBadge.setText(String.valueOf(o.tableNumber));
            b.heading.setText("Table " + o.tableNumber);
            b.time.setText(o.placedByName + ", " + TimeFmt.relative(o.createdAt).toLowerCase());
            b.placedBy.setText("Ticket " + o.ticket());
        } else {
            b.heading.setText(o.ticket());
            b.time.setText(TimeFmt.relative(o.createdAt));
            b.placedBy.setText("Placed by " + o.placedByName);
        }
        StatusChip.apply(b.statusChip, o.status);

        b.itemsContainer.removeAllViews();
        for (OrderItem it : o.items) LineViews.addOrderItem(b.itemsContainer, it);

        boolean hasNote = o.note != null && !o.note.trim().isEmpty();
        Ui.show(b.noteText, hasNote);
        if (hasNote) b.noteText.setText("Note: " + o.note);

        b.total.setText(Money.format(o.subtotal));

        boolean pending = OrderStatus.PENDING.equals(o.status);
        boolean ready = OrderStatus.READY.equals(o.status);
        Ui.show(b.actions, pending || ready);
        Ui.show(b.rejectButton, pending);
        Ui.show(b.acceptButton, pending);
        Ui.show(b.servedButton, ready);
        // Ready food is highlighted with a thick green border so the waiter spots it at once
        com.google.android.material.card.MaterialCardView card =
                (com.google.android.material.card.MaterialCardView) b.getRoot();
        card.setStrokeWidth(ready ? Ui.dp(card.getContext(), 3) : Ui.dp(card.getContext(), 1));
        card.setStrokeColor(Ui.color(card.getContext(), ready ? R.color.leaf : R.color.line));
        b.rejectButton.setOnClickListener(v -> actions.reject(o));
        b.acceptButton.setOnClickListener(v -> actions.accept(o));
        b.servedButton.setOnClickListener(v -> actions.served(o));
    }
}
