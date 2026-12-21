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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.model.CallStatus;
import com.dinelink.core.model.CallType;
import com.dinelink.core.model.ServiceCall;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.TimeFmt;
import com.dinelink.staff.databinding.FragmentStaffListBinding;
import com.dinelink.staff.databinding.ItemCallBinding;

import java.util.ArrayList;
import java.util.List;

/** Open and acknowledged waiter calls with a running timer. Red after 3 minutes unanswered. */
public class CallsFragment extends Fragment {

    private static final long LATE_MINUTES = 3;

    private FragmentStaffListBinding b;
    private WaiterViewModel vm;
    private CallAdapter adapter;
    private final Handler ticker = new Handler(Looper.getMainLooper());

    /** Updates the mm:ss timers every second. */
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (adapter != null) adapter.notifyDataSetChanged();
            ticker.postDelayed(this, 1000);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentStaffListBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(WaiterViewModel.class);
        b.hint.setText("Calls turn red after 3 minutes without an answer.");
        adapter = new CallAdapter();
        b.list.setLayoutManager(new LinearLayoutManager(getContext()));
        b.list.setAdapter(adapter);
        vm.calls.observe(getViewLifecycleOwner(), list -> {
            adapter.setCalls(list);
            Ui.show(b.emptyView, list.isEmpty());
            if (list.isEmpty()) b.emptyView.set("No calls", "When a guest taps Call waiter, it shows up here.");
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        ticker.post(tick);
    }

    @Override
    public void onPause() {
        super.onPause();
        ticker.removeCallbacks(tick);
    }

    private static String typeLabel(String type) {
        if (CallType.WATER.equals(type)) return "Water";
        if (CallType.BILL.equals(type)) return "Bill";
        return "Help";
    }

    private static int typeIcon(String type) {
        if (CallType.WATER.equals(type)) return R.drawable.ic_water_drop;
        if (CallType.BILL.equals(type)) return R.drawable.ic_receipt;
        return R.drawable.ic_help;
    }

    private class CallAdapter extends RecyclerView.Adapter<CallAdapter.Holder> {
        private List<ServiceCall> calls = new ArrayList<>();

        void setCalls(List<ServiceCall> list) {
            calls = list;
            notifyDataSetChanged();
        }

        class Holder extends RecyclerView.ViewHolder {
            final ItemCallBinding b;
            Holder(ItemCallBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemCallBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            ServiceCall c = calls.get(position);
            boolean open = CallStatus.OPEN.equals(c.status);
            long waited = TimeFmt.minutesSince(c.createdAt);
            boolean late = open && waited >= LATE_MINUTES;

            h.b.title.setText("Table " + c.tableNumber + ", " + typeLabel(c.type));
            h.b.icon.setImageResource(typeIcon(c.type));
            if (open) {
                h.b.detail.setText("Waiting " + Math.max(1, waited) + " min");
            } else {
                h.b.detail.setText("On my way" + (StaffSession.uid() != null && StaffSession.uid().equals(c.acknowledgedBy)
                        ? ", " + StaffSession.firstName() : ""));
            }
            h.b.timer.setText(TimeFmt.countUp(c.createdAt));

            int stroke = late ? R.color.chili : R.color.line;
            h.b.card.setStrokeColor(ColorStateList.valueOf(Ui.color(h.itemView.getContext(), stroke)));
            h.b.card.setCardBackgroundColor(Ui.color(h.itemView.getContext(), late ? R.color.chili_soft : R.color.surface));
            h.b.timer.setTextColor(Ui.color(h.itemView.getContext(), late ? R.color.chili : R.color.ink));

            h.b.onMyWayButton.setEnabled(open);
            h.b.onMyWayButton.setOnClickListener(v -> vm.acknowledge(c, (ok, msg) -> { if (!ok) Ui.toast(getContext(), msg); }));
            h.b.doneButton.setOnClickListener(v -> vm.resolve(c, (ok, msg) -> { if (!ok) Ui.toast(getContext(), msg); }));
        }

        @Override
        public int getItemCount() { return calls.size(); }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        ticker.removeCallbacks(tick);
        b = null;
        adapter = null;
    }
}
