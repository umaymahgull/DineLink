package com.dinelink.staff;

import androidx.fragment.app.Fragment;

import com.dinelink.core.model.Order;
import com.dinelink.core.ui.Ui;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.function.Function;

/**
 * What the buttons on an order card do (Accept, Reject, Mark served). The Orders queue and the
 * table sheet show the same card, so they share this one class instead of two copies of the same
 * three methods. Only the text of the "Reject?" question differs.
 */
final class OrderCardActions implements StaffOrderCard.Actions {

    private final Fragment screen;
    private final WaiterViewModel vm;
    private final Function<Order, String> rejectMessage;

    /**
     * @param screen        the fragment showing the cards (for the dialog and the toast)
     * @param vm            the waiter ViewModel that does the work
     * @param rejectMessage the explanation shown in the "Reject order?" dialog
     */
    OrderCardActions(Fragment screen, WaiterViewModel vm, Function<Order, String> rejectMessage) {
        this.screen = screen;
        this.vm = vm;
        this.rejectMessage = rejectMessage;
    }

    @Override
    public void accept(Order o) {
        vm.accept(o, this::toast);
    }

    @Override
    public void reject(Order o) {
        new MaterialAlertDialogBuilder(screen.requireContext())
                .setTitle("Reject order " + o.ticket() + "?")
                .setMessage(rejectMessage.apply(o))
                .setNegativeButton("Keep", null)
                .setPositiveButton("Reject", (d, w) -> vm.reject(o, this::toast))
                .show();
    }

    @Override
    public void served(Order o) {
        vm.markServed(o, this::toast);
    }

    /** Result callback for the ViewModel: the message is shown whether it worked or not. */
    private void toast(boolean ignoredOk, String message) {
        Ui.toast(screen.getContext(), message);
    }
}
