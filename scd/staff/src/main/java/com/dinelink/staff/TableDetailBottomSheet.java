package com.dinelink.staff;

import com.dinelink.core.data.TableRepository;
import com.dinelink.core.data.SessionRepository;
import com.dinelink.core.data.OrderRepository;
import com.dinelink.core.data.BillRepository;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.dinelink.core.model.Bill;
import com.dinelink.core.model.BillStatus;
import com.dinelink.core.model.DiningTable;
import com.dinelink.core.model.Member;
import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderItem;
import com.dinelink.core.model.PaymentMethod;
import com.dinelink.core.model.Restaurant;
import com.dinelink.core.model.Session;
import com.dinelink.core.model.SplitMode;
import com.dinelink.core.ui.LineViews;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Money;
import com.dinelink.core.util.TimeFmt;
import com.dinelink.staff.databinding.ItemStaffOrderBinding;
import com.dinelink.staff.databinding.SheetTableDetailBinding;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

/**
 * One open table for the waiter, in three tabs:
 *  Orders  - accept / reject / mark served
 *  Bill    - what the guest asked to pay; "Confirm payment" closes the table
 *  Session - seats, PIN, guests, and "Close without payment"
 */
public class TableDetailBottomSheet extends BottomSheetDialogFragment {

    private static final String ARG_TABLE = "tableId";

    private SheetTableDetailBinding b;
    private WaiterViewModel vm;
    private String tableId;
    private DiningTable table;
    private String listeningTo;   // session id our listeners belong to

    private List<Order> orders = new ArrayList<>();
    private List<Member> members = new ArrayList<>();
    private Session session;
    private Bill bill;
    private String pin;
    private final List<ListenerRegistration> listeners = new ArrayList<>();

    public static TableDetailBottomSheet newInstance(String tableId) {
        TableDetailBottomSheet f = new TableDetailBottomSheet();
        Bundle args = new Bundle();
        args.putString(ARG_TABLE, tableId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = SheetTableDetailBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(WaiterViewModel.class);
        tableId = requireArguments().getString(ARG_TABLE);

        b.tabs.check(R.id.tabOrders);
        b.tabs.addOnButtonCheckedListener((g, id, checked) -> { if (checked) showTab(id); });
        showTab(R.id.tabOrders);

        b.confirmButton.setOnClickListener(v -> confirmPayment());
        b.closeButton.setOnClickListener(v -> closeWithoutPayment());

        vm.tables.observe(getViewLifecycleOwner(), list -> onTable(vm.findTable(tableId)));
        vm.restaurant.observe(getViewLifecycleOwner(), r -> renderBill());
    }

    private void showTab(int id) {
        Ui.show(b.ordersPanel, id == R.id.tabOrders);
        Ui.show(b.billPanel, id == R.id.tabBill);
        Ui.show(b.sessionPanel, id == R.id.tabSession);
    }

    /** The table changed. If it was closed (paid somewhere else), close this sheet. */
    private void onTable(DiningTable t) {
        if (t == null || !t.isOpen()) {
            dismissAllowingStateLoss();
            return;
        }
        table = t;
        b.title.setText("Table " + t.number);
        if (!t.sessionId.equals(listeningTo)) startListening(t);
        renderHeader();
    }

    private void startListening(DiningTable t) {
        stopListening();
        listeningTo = t.sessionId;
        String sid = t.sessionId;
        listeners.add(OrderRepository.observeSessionOrders(sid, list -> { orders = list; renderOrders(); renderBill(); }));
        listeners.add(SessionRepository.observeMembers(sid, list -> { members = list; renderHeader(); renderSession(); renderBill(); }));
        listeners.add(SessionRepository.observeSession(sid, s -> { session = s; renderHeader(); renderSession(); }));
        listeners.add(BillRepository.observeBill(sid, x -> { bill = x; renderBill(); }));
        TableRepository.getPrivateSession(t.id).addOnSuccessListener(doc -> {
            pin = doc.exists() ? doc.getString("pin") : null;
            renderSession();
        });
    }

    private void stopListening() {
        for (ListenerRegistration l : listeners) l.remove();
        listeners.clear();
    }

    // ------------------------------------------------------------------ header

    private void renderHeader() {
        if (b == null || table == null) return;
        int seats = session != null && session.seats > 0 ? session.seats : table.seats;
        String text = seats + " seats, open " + TimeFmt.duration(table.openedAt);
        if (!members.isEmpty()) text += ", guests " + memberNames();
        b.subtitle.setText(text);
    }

    private String memberNames() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < members.size(); i++) {
            if (i > 0) sb.append(i == members.size() - 1 ? " and " : ", ");
            sb.append(members.get(i).displayName);
        }
        return sb.toString();
    }

    private String memberName(String uid) {
        for (Member m : members) if (m.uid.equals(uid)) return m.displayName;
        return "a guest";
    }

    // ------------------------------------------------------------------ orders tab

    private void renderOrders() {
        if (b == null) return;
        b.ordersContainer.removeAllViews();
        for (Order o : orders) {
            ItemStaffOrderBinding card = StaffOrderCard.inflate(b.ordersContainer);
            StaffOrderCard.bind(card, o, false,
                    new OrderCardActions(this, vm, order -> "The guest sees that the order was not accepted."));
            b.ordersContainer.addView(card.getRoot());
        }
        Ui.show(b.ordersEmpty, orders.isEmpty());
    }

    // ------------------------------------------------------------------ bill tab

    private void renderBill() {
        if (b == null) return;
        Restaurant r = vm.restaurant.getValue();
        boolean requested = bill != null && BillStatus.PAYMENT_REQUESTED.equals(bill.status);

        // What was ordered, grouped by ticket (rejected and cancelled orders are not charged)
        b.billLines.removeAllViews();
        int itemsTotal = 0;
        for (Order o : orders) {
            if (!o.isBillable()) continue;
            LineViews.addHeading(b.billLines, "Ticket " + o.ticket() + ", " + o.placedByName);
            for (OrderItem it : o.items) {
                LineViews.addOrderItem(b.billLines, it);
                itemsTotal += it.lineTotal();
            }
        }

        b.billAmounts.removeAllViews();
        if (requested) {
            b.billRequestTitle.setText("Payment requested by " + memberName(bill.requestedBy));
            String detail = methodLabel(bill.paymentMethod) + ", " + splitLabel(bill);
            if (bill.paymentReference != null && !bill.paymentReference.isEmpty()) {
                detail += "\nReference: " + bill.paymentReference;
            }
            b.billRequestDetail.setText(detail);

            LineViews.addAmount(b.billAmounts, "Subtotal", Money.format(bill.subtotal), false);
            LineViews.addAmount(b.billAmounts, "Service charge " + (r == null ? "" : r.serviceChargePercent + "%"),
                    Money.format(bill.serviceCharge), false);
            LineViews.addAmount(b.billAmounts, "Tax " + (r == null ? "" : r.taxPercent + "%"), Money.format(bill.tax), false);
            LineViews.addAmount(b.billAmounts, "Tip" + (bill.tipPercent > 0 ? " " + bill.tipPercent + "%" : ""),
                    Money.format(bill.tipAmount), false);
            LineViews.addAmount(b.billAmounts, "Total", Money.format(bill.total), true);

            // The guest phone calculated the totals. Warn if they do not match the orders.
            boolean matches = bill.subtotal == itemsTotal;
            b.billNote.setText(matches
                    ? "Totals are calculated on the guest phone. Check them against the order list before you confirm."
                    : "Careful: the bill subtotal (" + Money.format(bill.subtotal) + ") does not match the orders ("
                    + Money.format(itemsTotal) + "). Ask the guest to request payment again.");
            b.billNote.setTextColor(Ui.color(requireContext(), matches ? R.color.ink_3 : R.color.chili));
        } else {
            b.billRequestTitle.setText(bill != null && BillStatus.PAID.equals(bill.status) ? "Paid" : "No payment request yet");
            b.billRequestDetail.setText("The guest asks for the bill from their phone. You confirm it here.");
            LineViews.addAmount(b.billAmounts, "Ordered so far", Money.format(itemsTotal), true);
            b.billNote.setText("Totals with service, tax and tip appear when the guest requests payment.");
            b.billNote.setTextColor(Ui.color(requireContext(), R.color.ink_3));
        }
        b.confirmButton.setEnabled(requested);
    }

    private static String methodLabel(String method) {
        if (PaymentMethod.BANK_TRANSFER.equals(method)) return "Bank transfer";
        if (PaymentMethod.CARD_SIM.equals(method)) return "Card";
        if (PaymentMethod.WALLET_SIM.equals(method)) return "Mobile wallet";
        return "Cash";
    }

    private static String splitLabel(Bill bill) {
        if (SplitMode.EQUAL.equals(bill.splitMode)) return "split equally between " + bill.splitCount + " people";
        if (SplitMode.BY_PERSON.equals(bill.splitMode)) return "each person pays for their own dishes";
        return "one person pays";
    }

    private void confirmPayment() {
        if (table == null || bill == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Confirm " + Money.format(bill.total) + "?")
                .setMessage("Only confirm once you have the money. Table " + table.number + " closes and the guests get their receipt.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Confirm payment", (d, w) -> vm.confirmPayment(table, (ok, msg) -> {
                    Ui.toast(getContext(), msg);
                    if (ok) dismissAllowingStateLoss();
                }))
                .show();
    }

    // ------------------------------------------------------------------ session tab

    private void renderSession() {
        if (b == null || table == null) return;
        b.sessionFacts.removeAllViews();
        int seats = session != null && session.seats > 0 ? session.seats : table.seats;
        LineViews.addAmount(b.sessionFacts, "Seats", String.valueOf(seats), false);
        LineViews.addAmount(b.sessionFacts, "Open for", TimeFmt.duration(table.openedAt), false);
        LineViews.addAmount(b.sessionFacts, "Opened by",
                session != null && session.openedByName != null ? session.openedByName : "Staff", false);
        LineViews.addAmount(b.sessionFacts, "Table PIN", pin == null || pin.isEmpty() ? "No PIN" : pin, true);

        b.membersChips.removeAllViews();
        for (Member m : members) {
            Chip chip = new Chip(requireContext());
            chip.setText(m.displayName);
            chip.setClickable(false);
            b.membersChips.addView(chip);
        }
        if (members.isEmpty()) {
            Chip chip = new Chip(requireContext());
            chip.setText("Nobody joined yet");
            chip.setClickable(false);
            b.membersChips.addView(chip);
        }
    }

    private void closeWithoutPayment() {
        if (table == null) return;
        String reason;
        int checked = b.reasonChips.getCheckedChipId();
        if (checked == R.id.reasonComped) reason = "comped";
        else if (checked == R.id.reasonOther) reason = "other";
        else reason = "walk_out";
        String note = Ui.text(b.closeNoteInput);
        if (reason.equals("other") && note.isEmpty()) {
            Ui.toast(getContext(), "Add a short note for the owner.");
            return;
        }
        String fullReason = note.isEmpty() ? reason : reason + ": " + note;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Close Table " + table.number + " without payment?")
                .setMessage("Guests can no longer order here. This cannot be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Close table", (d, w) -> vm.closeTable(table, fullReason, (ok, msg) -> {
                    Ui.toast(getContext(), msg);
                    if (ok) dismissAllowingStateLoss();
                }))
                .show();
    }

    @Override
    public void onDestroyView() {
        stopListening();
        super.onDestroyView();
        b = null;
    }
}
