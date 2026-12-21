package com.dinelink.guest;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.dinelink.core.model.CallStatus;
import com.dinelink.core.model.CallType;
import com.dinelink.core.model.ServiceCall;
import com.dinelink.core.ui.Ui;
import com.dinelink.guest.databinding.SheetCallWaiterBinding;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.List;

/** Water / Bill / Help. A button is locked while its call is open or acknowledged. */
public class CallWaiterBottomSheet extends BottomSheetDialogFragment {

    private SheetCallWaiterBinding b;
    private GuestViewModel vm;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = SheetCallWaiterBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(GuestViewModel.class);
        b.waterButton.setOnClickListener(v -> call(CallType.WATER));
        b.billButton.setOnClickListener(v -> call(CallType.BILL));
        b.helpButton.setOnClickListener(v -> call(CallType.HELP));
        vm.calls.observe(getViewLifecycleOwner(), this::render);
    }

    private void call(String type) {
        vm.callWaiter(type, (ok, message) -> Ui.toast(getContext(), message));
    }

    private void render(List<ServiceCall> calls) {
        renderOne(b.waterButton, b.waterStatus, find(calls, CallType.WATER));
        renderOne(b.billButton, b.billStatus, find(calls, CallType.BILL));
        renderOne(b.helpButton, b.helpStatus, find(calls, CallType.HELP));
    }

    private static ServiceCall find(List<ServiceCall> calls, String type) {
        if (calls != null) for (ServiceCall c : calls) if (type.equals(c.type)) return c;
        return null;
    }

    private void renderOne(View button, TextView status, ServiceCall c) {
        String s = c == null ? CallStatus.RESOLVED : c.status;
        boolean busy = CallStatus.OPEN.equals(s) || CallStatus.ACKNOWLEDGED.equals(s);
        button.setEnabled(!busy);
        button.setAlpha(busy ? 0.6f : 1f);
        if (CallStatus.OPEN.equals(s)) status.setText("Waiter notified");
        else if (CallStatus.ACKNOWLEDGED.equals(s)) status.setText("On the way");
        else status.setText("Tap to call");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
