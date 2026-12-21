package com.dinelink.guest;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.RadioButton;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.dinelink.core.model.ItemSize;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.ui.ImageLoader;
import com.dinelink.core.ui.SpiceView;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Money;
import com.dinelink.guest.databinding.SheetItemDetailBinding;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.ArrayList;
import java.util.List;

/** Dish details: allergens in full, spice, sizes, quantity 1-20, note, live total, Add to cart. */
public class ItemDetailBottomSheet extends BottomSheetDialogFragment {

    private static final String ARG_ITEM = "itemId";

    private SheetItemDetailBinding b;
    private GuestViewModel vm;
    private MenuItem item;
    private int qty = 1;
    private int sizeIndex = 0;

    public static ItemDetailBottomSheet newInstance(String itemId) {
        ItemDetailBottomSheet f = new ItemDetailBottomSheet();
        Bundle args = new Bundle();
        args.putString(ARG_ITEM, itemId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = SheetItemDetailBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onStart() {
        super.onStart();
        // open fully instead of half-way
        Dialog d = getDialog();
        if (d instanceof BottomSheetDialog) {
            FrameLayout sheet = d.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) BottomSheetBehavior.from(sheet).setState(BottomSheetBehavior.STATE_EXPANDED);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(GuestViewModel.class);
        item = vm.findItem(requireArguments().getString(ARG_ITEM));
        if (item == null) {
            dismiss();
            return;
        }

        b.name.setText(item.name);
        b.description.setText(item.description);
        b.spice.setLevel(item.spiceLevel);
        b.spiceLabel.setText(SpiceView.label(item.spiceLevel));
        ImageLoader.load(b.image, item.imageUrl);

        // Allergens spelled out in full
        if (item.allergens == null || item.allergens.isEmpty()) {
            b.allergens.setText("No listed allergens.");
        } else {
            List<String> names = new ArrayList<>();
            for (String a : item.allergens) names.add(Ui.capitalize(a));
            b.allergens.setText(join(names));
        }
        // Sizes
        boolean hasSizes = item.sizes != null && !item.sizes.isEmpty();
        Ui.show(b.sizeLabel, hasSizes);
        Ui.show(b.sizeGroup, hasSizes);
        if (hasSizes) {
            for (int i = 0; i < item.sizes.size(); i++) {
                ItemSize s = item.sizes.get(i);
                RadioButton rb = new com.google.android.material.radiobutton.MaterialRadioButton(requireContext());
                rb.setId(View.generateViewId());
                rb.setText(s.name + "   " + Money.format(item.price + s.priceDelta));
                final int index = i;
                rb.setOnClickListener(v -> { sizeIndex = index; renderTotal(); });
                b.sizeGroup.addView(rb);
                if (i == 0) rb.setChecked(true);
            }
        }

        b.minusButton.setOnClickListener(v -> { qty = Math.max(1, qty - 1); renderTotal(); });
        b.plusButton.setOnClickListener(v -> { qty = Math.min(20, qty + 1); renderTotal(); });
        b.addButton.setOnClickListener(v -> addToCart());
        renderTotal();
    }

    private int sizeDelta() {
        if (item.sizes == null || item.sizes.isEmpty()) return 0;
        return item.sizes.get(sizeIndex).priceDelta;
    }

    private void renderTotal() {
        int unit = item.price + sizeDelta();
        b.qtyText.setText(String.valueOf(qty));
        b.price.setText(Money.format(unit));
        if (!item.isAvailable) {
            b.addButton.setEnabled(false);
            b.addButton.setText("Unavailable right now");
        } else if (!vm.canOrder()) {
            b.addButton.setEnabled(false);
            b.addButton.setText("Browse only");
        } else {
            b.addButton.setEnabled(true);
            b.addButton.setText("Add to cart  ·  " + Money.format(unit * qty));
        }
    }

    private void addToCart() {
        String sizeName = item.sizes == null || item.sizes.isEmpty() ? null : item.sizes.get(sizeIndex).name;
        vm.addToCart(GuestViewModel.lineFor(item, sizeName, sizeDelta(), qty, Ui.text(b.noteInput), "manual"));
        Ui.toast(getContext(), item.name + " added to your cart");
        dismiss();
    }

    private static String join(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(p);
        }
        return sb.toString();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
