package com.dinelink.guest;

import com.dinelink.core.data.BillRepository;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.dinelink.core.model.Bill;
import com.dinelink.core.model.BillStatus;
import com.dinelink.core.model.Member;
import com.dinelink.core.model.Order;
import com.dinelink.core.model.OrderItem;
import com.dinelink.core.model.PaymentMethod;
import com.dinelink.core.model.Restaurant;
import com.dinelink.core.model.SplitMode;
import com.dinelink.core.ui.LineViews;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.BillCalculator;
import com.dinelink.core.util.Money;
import com.dinelink.core.util.Prefs;
import com.dinelink.core.util.TimeFmt;
import com.dinelink.guest.databinding.FragmentBillBinding;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bill tab (Section 8.2): lines per order, service charge, tax, tip, split, payment method,
 * "Request payment"; then "payment requested"; then the receipt and the review.
 * All numbers come from BillCalculator.
 */
public class BillFragment extends Fragment {

    private FragmentBillBinding b;
    private GuestViewModel vm;

    private int tipPercent = 0;
    private int customTip = -1;          // -1 = use tipPercent
    private String splitMode = SplitMode.WHOLE;
    private int splitCount = 2;
    private Bill current;                // the bill shown on screen right now
    private boolean reviewShown = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentBillBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        // Back arrow: return to the Menu tab
        b.backButton.setOnClickListener(v -> ((GuestMainActivity) requireActivity()).backToMenuTab());

        vm = new ViewModelProvider(requireActivity()).get(GuestViewModel.class);
        b.tableChip.setText("Table " + vm.tableNumber());

        b.splitToggle.check(R.id.splitWhole);
        b.splitToggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.splitEqual) splitMode = SplitMode.EQUAL;
            else if (checkedId == R.id.splitPerson) splitMode = SplitMode.BY_PERSON;
            else splitMode = SplitMode.WHOLE;
            render();
        });
        b.peopleMinus.setOnClickListener(v -> { splitCount = Math.max(2, splitCount - 1); render(); });
        b.peoplePlus.setOnClickListener(v -> { splitCount = Math.min(20, splitCount + 1); render(); });
        b.payGroup.setOnCheckedChangeListener((g, id) -> Ui.show(b.bankPanel, id == R.id.payBank));
        b.requestButton.setOnClickListener(v -> requestPayment());
        b.editRequestButton.setOnClickListener(v -> BillRepository.reopen(vm.getJoinedSessionId())
                .addOnFailureListener(e -> Ui.toast(getContext(), "Could not change the request.")));
        b.shareButton.setOnClickListener(v -> shareReceipt());
        b.rateButton.setOnClickListener(v -> showReview());

        vm.restaurant.observe(getViewLifecycleOwner(), r -> { buildTipChips(r); render(); });
        vm.orders.observe(getViewLifecycleOwner(), o -> render());
        vm.members.observe(getViewLifecycleOwner(), m -> render());
        vm.bill.observe(getViewLifecycleOwner(), bill -> render());
    }

    // ------------------------------------------------------------------ data

    private List<Order> billableOrders() {
        List<Order> out = new ArrayList<>();
        List<Order> all = vm.orders.getValue();
        if (all != null) for (Order o : all) if (o.isBillable()) out.add(o);
        // oldest first reads better on a bill
        java.util.Collections.reverse(out);
        return out;
    }

    private String nameOf(String uid) {
        List<Member> members = vm.members.getValue();
        if (members != null) for (Member m : members) if (uid != null && uid.equals(m.uid)) return m.displayName;
        return "Guest";
    }

    /** Each member's own orders (for "By person"). */
    private Map<String, Integer> memberSubtotals(List<Order> orders) {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (Order o : orders) {
            Integer sum = map.get(o.placedByUid);
            map.put(o.placedByUid, (sum == null ? 0 : sum) + o.subtotal);
        }
        return map;
    }

    // ------------------------------------------------------------------ render

    private void render() {
        if (b == null) return;
        Bill saved = vm.bill.getValue();
        boolean joined = vm.getJoinedSessionId() != null;
        List<Order> orders = billableOrders();

        boolean paid = saved != null && BillStatus.PAID.equals(saved.status);
        boolean requested = saved != null && BillStatus.PAYMENT_REQUESTED.equals(saved.status);
        boolean showEdit = joined && !paid && !requested && !orders.isEmpty();

        Ui.show(b.emptyView, !joined || (!paid && !requested && orders.isEmpty()));
        if (!joined) b.emptyView.set("No bill yet", "Join your table and order. Your bill appears here.");
        else b.emptyView.set("Nothing to pay yet", "Your bill fills in as your orders are placed.");
        Ui.show(b.editPanel, showEdit);
        Ui.show(b.requestedPanel, joined && requested);
        Ui.show(b.receiptPanel, joined && paid);

        if (paid) renderReceipt(saved, orders);
        else if (requested) renderRequested(saved);
        else if (showEdit) renderEdit(orders);
    }

    private void renderEdit(List<Order> orders) {
        Restaurant r = vm.restaurant.getValue();
        Map<String, Integer> perPerson = memberSubtotals(orders);
        current = BillCalculator.computeBill(orders, r, tipPercent, customTip, splitMode, splitCount, perPerson);

        b.linesContainer.removeAllViews();
        for (Order o : orders) {
            LineViews.addHeading(b.linesContainer, "Ticket " + o.ticket() + ", " + o.placedByName
                    + (o.isBillable() && !"served".equals(o.status) ? "  (" + o.status + ")" : ""));
            for (OrderItem it : o.items) {
                String name = it.name + (it.sizeName != null ? " (" + it.sizeName + ")" : "");
                LineViews.addLine(b.linesContainer, it.qty + "x", name, null, Money.format(it.lineTotal()));
            }
        }

        b.amountsContainer.removeAllViews();
        LineViews.addAmount(b.amountsContainer, "Subtotal", Money.format(current.subtotal), true);
        LineViews.addAmount(b.amountsContainer, "Service charge " + (r == null ? 0 : r.serviceChargePercent) + "%",
                Money.format(current.serviceCharge), false);
        LineViews.addAmount(b.amountsContainer, "Tax " + (r == null ? 0 : r.taxPercent) + "%",
                Money.format(current.tax), false);
        b.tipAmountText.setText(Money.format(current.tipAmount));
        b.totalText.setText(Money.format(current.total));
        b.youPayText.setText(Money.format(current.total));

        // split
        Ui.show(b.peopleRow, SplitMode.EQUAL.equals(splitMode));
        b.peopleCount.setText(String.valueOf(splitCount));
        b.sharesContainer.removeAllViews();
        if (!SplitMode.WHOLE.equals(splitMode)) {
            List<String> uids = new ArrayList<>(perPerson.keySet());
            for (int i = 0; i < current.shares.size(); i++) {
                String label = SplitMode.BY_PERSON.equals(splitMode) && i < uids.size()
                        ? nameOf(uids.get(i)) : "Person " + (i + 1);
                LineViews.addAmount(b.sharesContainer, label, Money.format(current.shares.get(i)), false);
            }
        }
        Ui.show(b.sharesHint, !SplitMode.WHOLE.equals(splitMode));
        b.bankDetails.setText(r != null && r.bankDetails != null ? r.bankDetails : "Ask your waiter for the bank details.");
    }

    private void buildTipChips(Restaurant r) {
        b.tipChips.removeAllViews();
        List<Integer> options = r.tipOptions == null || r.tipOptions.isEmpty()
                ? java.util.Arrays.asList(0, 5, 10, 15) : r.tipOptions;
        for (Integer pct : options) {
            Chip chip = newChip(pct == 0 ? "No tip" : pct + "%");
            chip.setChecked(customTip < 0 && pct == tipPercent);
            chip.setOnClickListener(v -> { tipPercent = pct; customTip = -1; render(); });
            b.tipChips.addView(chip);
        }
        Chip custom = newChip("Custom");
        custom.setChecked(customTip >= 0);
        custom.setOnClickListener(v -> askCustomTip());
        b.tipChips.addView(custom);
    }

    private Chip newChip(String text) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_filter_chip, b.tipChips, false);
        chip.setId(View.generateViewId());
        chip.setText(text);
        return chip;
    }

    private void askCustomTip() {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint("Amount in Rs");
        int pad = Ui.dp(requireContext(), 20);
        android.widget.FrameLayout box = new android.widget.FrameLayout(requireContext());
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Custom tip")
                .setView(box)
                .setPositiveButton("Set tip", (d, w) -> {
                    customTip = Math.max(0, Ui.parseInt(input.getText(), 0));
                    render();
                })
                .setNegativeButton("Cancel", (d, w) -> buildTipChips(vm.restaurant.getValue()))
                .show();
    }

    private String selectedMethod() {
        int id = b.payGroup.getCheckedRadioButtonId();
        if (id == R.id.payBank) return PaymentMethod.BANK_TRANSFER;
        if (id == R.id.payCard) return PaymentMethod.CARD_SIM;
        if (id == R.id.payWallet) return PaymentMethod.WALLET_SIM;
        return PaymentMethod.CASH;
    }

    static String methodLabel(String method) {
        if (PaymentMethod.BANK_TRANSFER.equals(method)) return "Bank transfer";
        if (PaymentMethod.CARD_SIM.equals(method)) return "Card (simulated)";
        if (PaymentMethod.WALLET_SIM.equals(method)) return "Wallet (simulated)";
        return "Cash";
    }

    private static String splitLabel(Bill bill) {
        if (SplitMode.EQUAL.equals(bill.splitMode)) return "Equal, " + bill.splitCount + " people";
        if (SplitMode.BY_PERSON.equals(bill.splitMode)) return "By person";
        return "Whole";
    }

    private void requestPayment() {
        if (current == null) return;
        b.requestButton.setEnabled(false);
        String reference = PaymentMethod.BANK_TRANSFER.equals(selectedMethod()) ? Ui.text(b.referenceInput) : null;
        BillRepository.requestPayment(vm.getJoinedSessionId(), vm.getTableId(), current,
                        selectedMethod(), reference, vm.getUid())
                .addOnSuccessListener(v -> { if (b != null) b.requestButton.setEnabled(true); })
                .addOnFailureListener(e -> {
                    if (b != null) b.requestButton.setEnabled(true);
                    Ui.toast(getContext(), "Could not request payment. Check your internet and try again.");
                });
    }

    private void renderRequested(Bill bill) {
        b.requestedTitle.setText("Payment requested. Your waiter is on the way to confirm "
                + methodLabel(bill.paymentMethod).toLowerCase(Locale.US) + ".");
        b.requestedAmounts.removeAllViews();
        LineViews.addAmount(b.requestedAmounts, "Total", Money.format(bill.total), true);
        LineViews.addAmount(b.requestedAmounts, "Method", methodLabel(bill.paymentMethod), false);
        LineViews.addAmount(b.requestedAmounts, "Split", splitLabel(bill), false);
    }

    private void renderReceipt(Bill bill, List<Order> orders) {
        Restaurant r = vm.restaurant.getValue();
        b.receiptRestaurant.setText(r != null ? r.name : "");
        String when = bill.paidAt != null ? TimeFmt.date(bill.paidAt) + ", " + TimeFmt.clock(bill.paidAt) : "";
        b.receiptMeta.setText((r != null && r.address != null ? r.address + "\n" : "")
                + "Table " + vm.tableNumber() + ", " + when);

        b.receiptLines.removeAllViews();
        for (Order o : orders) for (OrderItem it : o.items) {
            String name = it.name + (it.sizeName != null ? " (" + it.sizeName + ")" : "");
            LineViews.addLine(b.receiptLines, it.qty + "x", name, null, Money.format(it.lineTotal()));
        }
        b.receiptAmounts.removeAllViews();
        LineViews.addAmount(b.receiptAmounts, "Subtotal", Money.format(bill.subtotal), false);
        LineViews.addAmount(b.receiptAmounts, "Service charge", Money.format(bill.serviceCharge), false);
        LineViews.addAmount(b.receiptAmounts, "Tax", Money.format(bill.tax), false);
        LineViews.addAmount(b.receiptAmounts, "Tip", Money.format(bill.tipAmount), false);
        LineViews.addAmount(b.receiptAmounts, "Paid", Money.format(bill.total), true);
        LineViews.addAmount(b.receiptAmounts, "Method", methodLabel(bill.paymentMethod), false);
        LineViews.addAmount(b.receiptAmounts, "Receipt", receiptNumber(bill), false);

        boolean reviewed = Prefs.getBool(requireContext(), Prefs.REVIEWED_PREFIX + vm.getJoinedSessionId());
        Ui.show(b.rateButton, !reviewed);
        if (!reviewed && !reviewShown) {
            reviewShown = true;
            showReview();
        }
    }

    /** "#T4-0912" = table number + paid time. */
    private String receiptNumber(Bill bill) {
        String time = bill.paidAt == null ? "0000"
                : new SimpleDateFormat("HHmm", Locale.US).format(bill.paidAt.toDate());
        return "#T" + vm.tableNumber() + "-" + time;
    }

    private void shareReceipt() {
        Bill bill = vm.bill.getValue();
        if (bill == null) return;
        Restaurant r = vm.restaurant.getValue();
        StringBuilder sb = new StringBuilder();
        sb.append(r != null ? r.name : "DineLink").append(" receipt ").append(receiptNumber(bill)).append('\n');
        sb.append("Table ").append(vm.tableNumber()).append('\n');
        for (Order o : billableOrders()) for (OrderItem it : o.items) {
            sb.append(it.qty).append("x ").append(it.name).append("  ").append(Money.format(it.lineTotal())).append('\n');
        }
        sb.append("Subtotal ").append(Money.format(bill.subtotal)).append('\n');
        sb.append("Service charge ").append(Money.format(bill.serviceCharge)).append('\n');
        sb.append("Tax ").append(Money.format(bill.tax)).append('\n');
        sb.append("Tip ").append(Money.format(bill.tipAmount)).append('\n');
        sb.append("Paid ").append(Money.format(bill.total)).append(" by ").append(methodLabel(bill.paymentMethod));
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(send, "Share receipt"));
    }

    private void showReview() {
        if (getChildFragmentManager().findFragmentByTag("review") != null) return;
        ReviewDialogFragment.newInstance(vm.getJoinedSessionId(), vm.tableNumber())
                .show(getChildFragmentManager(), "review");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
