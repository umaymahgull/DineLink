package com.dinelink.core.ui;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.dinelink.core.R;
import com.dinelink.core.model.OrderItem;
import com.dinelink.core.util.Money;
import com.dinelink.core.databinding.ItemAmountRowBinding;
import com.dinelink.core.databinding.ItemLineBinding;

/** Adds simple rows ("2x Naan  Rs 120", "Subtotal  Rs 4,230") to a LinearLayout. */
public final class LineViews {
    private LineViews() { }

    public static void addLine(LinearLayout container, String qty, String name, String detail, String price) {
        ItemLineBinding row = ItemLineBinding.inflate(LayoutInflater.from(container.getContext()), container, false);
        row.qty.setText(qty);
        row.name.setText(name);
        row.price.setText(price);
        if (detail != null && !detail.isEmpty()) {
            row.detail.setText(detail);
            row.detail.setVisibility(android.view.View.VISIBLE);
        }
        container.addView(row.getRoot());
    }

    /** One order item. Shows size and note under the name. */
    public static void addOrderItem(LinearLayout container, OrderItem it) {
        StringBuilder detail = new StringBuilder();
        if (it.sizeName != null && !it.sizeName.isEmpty()) detail.append(it.sizeName);
        if (it.notes != null && !it.notes.isEmpty()) {
            if (detail.length() > 0) detail.append(" · ");
            detail.append(it.notes);
        }
        addLine(container, it.qty + "x", it.name, detail.toString(), Money.format(it.lineTotal()));
    }

    public static void addAmount(LinearLayout container, String label, String value, boolean bold) {
        ItemAmountRowBinding row = ItemAmountRowBinding.inflate(LayoutInflater.from(container.getContext()), container, false);
        row.label.setText(label);
        row.value.setText(value);
        if (bold) {
            row.label.setTypeface(Typeface.DEFAULT_BOLD);
            row.value.setTypeface(Typeface.DEFAULT_BOLD);
            row.label.setTextColor(Ui.color(container.getContext(), R.color.ink));
        }
        container.addView(row.getRoot());
    }

    /** A small bold heading inside a list, e.g. "Ticket 3E7B, Hamza". */
    public static void addHeading(LinearLayout container, String text) {
        TextView tv = new TextView(container.getContext());
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(Ui.color(container.getContext(), R.color.ink_2));
        tv.setPadding(0, Ui.dp(container.getContext(), 8), 0, Ui.dp(container.getContext(), 2));
        container.addView(tv);
    }

    /** A small grey tag such as "dairy" or "veg". */
    public static TextView tag(android.content.Context c, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(11);
        tv.setTextColor(Ui.color(c, R.color.ink_2));
        tv.setBackgroundResource(R.drawable.bg_tag);
        int p = Ui.dp(c, 6);
        tv.setPadding(p, Ui.dp(c, 1), p, Ui.dp(c, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(c, 4));
        tv.setLayoutParams(lp);
        return tv;
    }
}
