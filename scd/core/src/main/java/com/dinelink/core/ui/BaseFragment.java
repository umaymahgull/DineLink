package com.dinelink.core.ui;

import androidx.fragment.app.Fragment;

import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

/**
 * Remembers every Firestore listener a screen starts and removes them all when the screen
 * goes away, so no listener keeps running (and costing reads) in the background.
 * Usage: listen(OrderRepository.observeKitchenOrders(list -> ...));
 */
public abstract class BaseFragment extends Fragment {

    private final List<ListenerRegistration> listeners = new ArrayList<>();

    protected void listen(ListenerRegistration registration) {
        if (registration != null) listeners.add(registration);
    }

    protected void stopListening() {
        for (ListenerRegistration r : listeners) r.remove();
        listeners.clear();
    }

    @Override
    public void onDestroyView() {
        stopListening();
        super.onDestroyView();
    }
}
