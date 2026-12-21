package com.dinelink.staff;

import android.content.res.ColorStateList;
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
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.data.TableRepository;
import com.dinelink.core.model.DiningTable;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.TimeFmt;
import com.dinelink.staff.databinding.DialogOpenTableBinding;
import com.dinelink.staff.databinding.FragmentFloorBinding;
import com.dinelink.staff.databinding.ItemFloorTableBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * The floor map. Colours: grey = closed, green = open, amber = guest asked to pay,
 * red dot = an unanswered call. Tap a closed table to open it, an open one for details.
 */
public class FloorMapFragment extends Fragment {

    private FragmentFloorBinding b;
    private WaiterViewModel vm;
    private TableAdapter adapter;
    private final Handler ticker = new Handler(Looper.getMainLooper());

    /** Refreshes the "18 min" open times once a minute. */
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (adapter != null) adapter.notifyDataSetChanged();
            ticker.postDelayed(this, 60_000);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentFloorBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(WaiterViewModel.class);
        adapter = new TableAdapter();
        b.tablesGrid.setLayoutManager(new GridLayoutManager(getContext(),
                getResources().getInteger(R.integer.floor_columns)));
        b.tablesGrid.setAdapter(adapter);

        vm.tables.observe(getViewLifecycleOwner(), list -> {
            adapter.setTables(list);
            Ui.show(b.emptyView, list.isEmpty());
            if (list.isEmpty()) {
                b.emptyView.set("No tables yet", "The owner adds tables in the owner screens (Tables).");
            }
        });
        // Colours depend on calls and bills too
        vm.calls.observe(getViewLifecycleOwner(), c -> adapter.notifyDataSetChanged());
        vm.requestedBills.observe(getViewLifecycleOwner(), c -> adapter.notifyDataSetChanged());
    }

    @Override
    public void onResume() {
        super.onResume();
        ticker.postDelayed(tick, 60_000);
    }

    @Override
    public void onPause() {
        super.onPause();
        ticker.removeCallbacks(tick);
    }

    private void onTableClick(DiningTable t) {
        if (t.isOpen()) {
            TableDetailBottomSheet.newInstance(t.id).show(getParentFragmentManager(), "table");
        } else {
            showOpenDialog(t);
        }
    }

    /** "Open Table 6": choose the number of guests; the PIN is made up here. */
    private void showOpenDialog(DiningTable t) {
        DialogOpenTableBinding d = DialogOpenTableBinding.inflate(getLayoutInflater());
        final int[] seats = {Math.max(1, Math.min(2, t.seats))};
        String pin = TableRepository.newPin();
        boolean usePin = vm.privateConfig().requirePin;

        d.seatsCount.setText(String.valueOf(seats[0]));
        d.seatsMinus.setOnClickListener(v -> {
            seats[0] = Math.max(1, seats[0] - 1);
            d.seatsCount.setText(String.valueOf(seats[0]));
        });
        d.seatsPlus.setOnClickListener(v -> {
            seats[0] = Math.min(20, seats[0] + 1);
            d.seatsCount.setText(String.valueOf(seats[0]));
        });
        Ui.show(d.pinPanel, usePin);
        d.pinText.setText(pin);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Open Table " + t.number)
                .setView(d.getRoot())
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Open table", (dialog, which) ->
                        vm.openTable(t, seats[0], pin, (ok, msg) -> Ui.toast(getContext(), msg)))
                .show();
    }

    // ------------------------------------------------------------------ adapter

    private class TableAdapter extends RecyclerView.Adapter<TableAdapter.Holder> {
        private List<DiningTable> tables = new ArrayList<>();

        void setTables(List<DiningTable> list) {
            tables = list;
            notifyDataSetChanged();
        }

        class Holder extends RecyclerView.ViewHolder {
            final ItemFloorTableBinding b;
            Holder(ItemFloorTableBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemFloorTableBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            DiningTable t = tables.get(position);
            h.b.number.setText(String.valueOf(t.number));
            h.b.seats.setText(t.seats + " seats");

            int stroke;
            int fill;
            int text;
            if (!t.isOpen()) {
                h.b.status.setText("Closed");
                stroke = R.color.line;
                fill = R.color.surface;
                text = R.color.ink_3;
            } else if (vm.isBilling(t)) {
                h.b.status.setText("Billing, " + TimeFmt.duration(t.openedAt));
                stroke = R.color.saffron;
                fill = R.color.saffron_soft;
                text = R.color.saffron_dark;
            } else {
                h.b.status.setText(TimeFmt.duration(t.openedAt));
                stroke = R.color.leaf;
                fill = R.color.leaf_soft;
                text = R.color.leaf;
            }
            h.b.card.setStrokeColor(ColorStateList.valueOf(Ui.color(h.itemView.getContext(), stroke)));
            h.b.card.setCardBackgroundColor(Ui.color(h.itemView.getContext(), fill));
            h.b.status.setTextColor(Ui.color(h.itemView.getContext(), text));
            Ui.show(h.b.callDot, vm.hasActiveCall(t.id));

            String state = t.isOpen() ? "open" : "closed";
            h.itemView.setContentDescription("Table " + t.number + ", " + t.seats + " seats, " + state);
            h.itemView.setOnClickListener(v -> onTableClick(t));
        }

        @Override
        public int getItemCount() { return tables.size(); }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        ticker.removeCallbacks(tick);
        b = null;
        adapter = null;
    }
}
