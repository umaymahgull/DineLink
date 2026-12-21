package com.dinelink.guest;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.dinelink.core.model.Deal;
import com.dinelink.core.model.DealItem;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.ui.ImageLoader;
import com.dinelink.core.ui.LineViews;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Money;
import com.dinelink.guest.databinding.SheetDealDetailBinding;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

/**
 * Opens when a guest taps a deal card on the menu.
 * Shows the deal photo, name, description, every dish included (with quantity and price),
 * the normal price vs. the deal price (how much you save) and an "Add to cart" button.
 * All data comes from the deals and menuItems collections already loaded by GuestViewModel.
 */
public class DealDetailBottomSheet extends BottomSheetDialogFragment {

    private static final String ARG_DEAL_ID = "dealId";

    private SheetDealDetailBinding b;
    private GuestViewModel vm;
    private Deal deal;

    /** Creates the sheet for one deal (only the id is passed; the deal is read from the ViewModel). */
    public static DealDetailBottomSheet newInstance(String dealId) {
        DealDetailBottomSheet sheet = new DealDetailBottomSheet();
        Bundle args = new Bundle();
        args.putString(ARG_DEAL_ID, dealId);
        sheet.setArguments(args);
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = SheetDealDetailBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    /** Opens the sheet fully instead of half-way. */
    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            FrameLayout sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) BottomSheetBehavior.from(sheet).setState(BottomSheetBehavior.STATE_EXPANDED);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(requireActivity()).get(GuestViewModel.class);
        deal = vm.findDeal(requireArguments().getString(ARG_DEAL_ID));
        if (deal == null) {
            dismiss();
            return;
        }

        // Photo, name, description and deal price
        ImageLoader.load(b.image, dealImageName(requireContext(), deal));
        b.title.setText(deal.title);
        b.description.setText(deal.description);
        Ui.show(b.description, deal.description != null && !deal.description.isEmpty());
        b.price.setText(Money.format(deal.dealPrice));

        // Every dish in the deal: "2x  Naan  Rs 120", and add up the normal price
        int priceIfBoughtSeparately = 0;
        b.includedItems.removeAllViews();
        for (DealItem dealItem : deal.items) {
            MenuItem dish = vm.findItem(dealItem.itemId);
            String dishName = dish != null ? dish.name : dealItem.itemId;
            int linePrice = dish != null ? dish.price * dealItem.qty : 0;
            priceIfBoughtSeparately += linePrice;
            String detail = dish != null ? Money.format(dish.price) + " each" : null;
            LineViews.addLine(b.includedItems, dealItem.qty + "x", dishName, detail,
                    dish != null ? Money.format(linePrice) : "");
        }

        // Price comparison and savings
        b.priceSummary.removeAllViews();
        int savings = priceIfBoughtSeparately - deal.dealPrice;
        if (priceIfBoughtSeparately > 0) {
            LineViews.addAmount(b.priceSummary, "Bought separately", Money.format(priceIfBoughtSeparately), false);
        }
        LineViews.addAmount(b.priceSummary, "Deal price", Money.format(deal.dealPrice), true);
        Ui.show(b.savings, savings > 0);
        b.savings.setText("You save " + Money.format(savings));

        // Add to cart (only when the guest has joined an open table)
        if (!vm.canOrder()) {
            b.addButton.setEnabled(false);
            b.addButton.setText("Join your table to order");
        } else {
            b.addButton.setText("Add to cart  ·  " + Money.format(deal.dealPrice));
            b.addButton.setOnClickListener(v -> {
                vm.addDeal(deal);
                Ui.toast(getContext(), deal.title + " added to your cart");
                dismiss();
            });
        }
    }

    /**
     * Which picture to show for a deal: its own imageUrl if the owner set one,
     * else a bundled photo with the same name as the deal id (e.g. "deal_family"),
     * else the default "deal_default" photo.
     */
    public static String dealImageName(Context context, Deal deal) {
        if (deal.imageUrl != null && !deal.imageUrl.trim().isEmpty()) return deal.imageUrl;
        int drawableId = context.getResources().getIdentifier(String.valueOf(deal.id), "drawable", context.getPackageName());
        return drawableId != 0 ? deal.id : "deal_default";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
