package com.dinelink.guest;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.model.CartLine;
import com.dinelink.core.ui.ImageLoader;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Money;
import com.dinelink.guest.databinding.FragmentCartBinding;
import com.dinelink.guest.databinding.ItemCartLineBinding;

import java.util.ArrayList;
import java.util.List;

/** The cart: edit quantities, add a note, Place order (Section 8.2). */
public class CartFragment extends Fragment {

    private FragmentCartBinding b;
    private GuestViewModel vm;
    private final CartAdapter adapter = new CartAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentCartBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(GuestViewModel.class);
        b.cartList.setLayoutManager(new LinearLayoutManager(getContext()));
        b.cartList.setAdapter(adapter);
        b.backButton.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        b.browseButton.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        b.emptyView.set("Your cart is empty",
                "Add dishes from the menu. Nothing is sent to the kitchen until you place the order.");
        b.placeButton.setOnClickListener(v -> placeOrder());

        vm.cart.observe(getViewLifecycleOwner(), this::render);
        vm.members.observe(getViewLifecycleOwner(), m -> renderTableLine());
        vm.table.observe(getViewLifecycleOwner(), t -> renderTableLine());
    }

    private void renderTableLine() {
        b.tableLine.setText("Table " + vm.tableNumber() + "  ·  Ordering as " + vm.myName());
    }

    private void render(List<CartLine> lines) {
        boolean empty = lines == null || lines.isEmpty();
        Ui.show(b.emptyPanel, empty);
        Ui.show(b.contentScroll, !empty);
        adapter.setLines(lines == null ? new ArrayList<>() : lines);
        b.subtotalText.setText(Money.format(vm.cartSubtotal()));
        b.placeButton.setEnabled(!empty);
    }

    private void placeOrder() {
        if (!vm.canOrder()) {
            Ui.toast(getContext(), "This table is not open for ordering. Ask your waiter.");
            return;
        }
        b.placeButton.setEnabled(false);
        b.placeButton.setText("Sending...");
        vm.placeOrder(Ui.text(b.noteInput), (ok, message) -> {
            if (b == null) return;
            b.placeButton.setText("Place order");
            b.placeButton.setEnabled(true);
            Ui.toast(getContext(), message);
            if (ok) ((GuestMainActivity) requireActivity()).showMainTabs(R.id.nav_orders);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }

    /** Cart lines with - / + / remove. */
    private class CartAdapter extends RecyclerView.Adapter<CartAdapter.VH> {
        private List<CartLine> lines = new ArrayList<>();

        void setLines(List<CartLine> lines) {
            this.lines = lines;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemCartLineBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            CartLine l = lines.get(position);
            h.b.name.setText(l.name);
            StringBuilder detail = new StringBuilder();
            if (l.sizeName != null) detail.append(l.sizeName);
            if (l.notes != null) {
                if (detail.length() > 0) detail.append(" · ");
                detail.append(l.notes);
            }
            h.b.detail.setText(detail.toString());
            Ui.show(h.b.detail, detail.length() > 0);
            h.b.price.setText(Money.format(l.lineTotal()));
            h.b.qty.setText(String.valueOf(l.qty));
            ImageLoader.load(h.b.image, l.imageUrl);
            h.b.minusButton.setOnClickListener(v -> vm.changeQty(h.getBindingAdapterPosition(), -1));
            h.b.plusButton.setOnClickListener(v -> vm.changeQty(h.getBindingAdapterPosition(), +1));
            h.b.removeButton.setOnClickListener(v -> vm.removeLine(h.getBindingAdapterPosition()));
        }

        @Override
        public int getItemCount() {
            return lines.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemCartLineBinding b;
            VH(ItemCartLineBinding b) { super(b.getRoot()); this.b = b; }
        }
    }
}
