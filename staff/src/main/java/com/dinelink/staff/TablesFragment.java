package com.dinelink.staff;

import com.dinelink.core.data.TableRepository;
import com.dinelink.core.data.ConfigRepository;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.print.PrintHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.model.DiningTable;
import com.dinelink.core.model.Restaurant;
import com.dinelink.core.ui.BaseFragment;
import com.dinelink.core.ui.StatusChip;
import com.dinelink.core.ui.Ui;
import com.dinelink.staff.databinding.DialogTableEditBinding;
import com.dinelink.staff.databinding.FragmentOwnerListBinding;
import com.dinelink.staff.databinding.ItemOwnerTableBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/** Owner: add, edit and delete tables, and show or print each table's QR code. */
public class TablesFragment extends BaseFragment {

    private FragmentOwnerListBinding b;
    private List<DiningTable> tables = new ArrayList<>();
    private Restaurant restaurant = new Restaurant();
    private final TableAdapter adapter = new TableAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentOwnerListBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        b.title.setText("Tables");
        OwnerListHeader.secondary(b, "QR codes", v -> ((OwnerActivity) requireActivity()).push(new QrCodesFragment()));
        OwnerListHeader.primary(b, "Add table", v -> edit(null));

        b.list.setLayoutManager(new LinearLayoutManager(getContext()));
        b.list.setAdapter(adapter);

        listen(ConfigRepository.observeRestaurant(r -> restaurant = r));
        listen(TableRepository.observeTables(list -> {
            tables = list;
            adapter.notifyDataSetChanged();
            Ui.show(b.emptyView, list.isEmpty());
            if (list.isEmpty()) b.emptyView.set("No tables yet", "Add your first table, or load the demo data in Settings.");
        }));
    }

    /** Add (t == null) or edit a table. The number decides the id (4 -> T04). */
    private void edit(@Nullable DiningTable t) {
        DialogTableEditBinding d = DialogTableEditBinding.inflate(getLayoutInflater());
        if (t != null) {
            d.numberInput.setText(String.valueOf(t.number));
            d.numberInput.setEnabled(false); // the number is part of the QR link, so it stays
            d.labelInput.setText(t.label);
            d.seatsInput.setText(String.valueOf(t.seats));
        } else {
            int next = 1;
            for (DiningTable x : tables) next = Math.max(next, x.number + 1);
            d.numberInput.setText(String.valueOf(next));
            d.seatsInput.setText("4");
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(t == null ? "Add table" : "Edit table")
                .setView(d.getRoot())
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, w) -> {
                    int number = Ui.parseInt(Ui.text(d.numberInput), 0);
                    int seats = Ui.parseInt(Ui.text(d.seatsInput), 4);
                    String label = Ui.text(d.labelInput);
                    if (number < 1 || number > 99) {
                        Ui.toast(getContext(), "Table number must be 1 to 99.");
                        return;
                    }
                    if (seats < 1 || seats > 30) {
                        Ui.toast(getContext(), "Seats must be 1 to 30.");
                        return;
                    }
                    if (label.isEmpty()) label = "Table " + number;
                    if (t == null) {
                        for (DiningTable x : tables) {
                            if (x.number == number) {
                                Ui.toast(getContext(), "Table " + number + " already exists.");
                                return;
                            }
                        }
                        TableRepository.createTable(number, label, seats);
                    } else {
                        TableRepository.saveTable(number, label, seats);
                    }
                })
                .show();
    }

    private void confirmDelete(DiningTable t) {
        if (t.isOpen()) {
            Ui.toast(getContext(), "Close the table first.");
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Delete " + t.label + "?")
                .setMessage("Its printed QR code will stop working.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> TableRepository.deleteTable(t.id))
                .show();
    }

    /** Shows one QR card with a Print button. */
    private void showQr(DiningTable t) {
        ImageView img = new ImageView(requireContext());
        int pad = Ui.dp(requireContext(), 16);
        img.setPadding(pad, pad, pad, pad);
        img.setAdjustViewBounds(true);
        img.setImageBitmap(QrHelper.card(restaurant.name, t));
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Scan to order, " + t.id)
                .setView(img)
                .setNegativeButton("Close", null)
                .setPositiveButton("Print this card", (d, w) -> {
                    PrintHelper printer = new PrintHelper(requireActivity());
                    printer.setScaleMode(PrintHelper.SCALE_MODE_FIT);
                    printer.printBitmap("DineLink " + t.id, QrHelper.card(restaurant.name, t));
                })
                .show();
    }

    private class TableAdapter extends RecyclerView.Adapter<TableAdapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final ItemOwnerTableBinding b;
            Holder(ItemOwnerTableBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemOwnerTableBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            DiningTable t = tables.get(position);
            h.b.tableId.setText(t.id);
            h.b.label.setText(t.label);
            h.b.seats.setText(t.seats + " seats");
            StatusChip.apply(h.b.statusChip, t.isOpen() ? "open" : "closed");
            h.b.qrButton.setOnClickListener(v -> showQr(t));
            h.b.editButton.setOnClickListener(v -> edit(t));
            h.b.deleteButton.setOnClickListener(v -> confirmDelete(t));
        }

        @Override
        public int getItemCount() { return tables.size(); }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
