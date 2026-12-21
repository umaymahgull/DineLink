package com.dinelink.core.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.dinelink.core.R;

/** A centred title + message for empty lists: <com.dinelink.core.ui.EmptyStateView .../> */
public class EmptyStateView extends LinearLayout {

    private final TextView title;
    private final TextView message;

    public EmptyStateView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Ui.dp(context, 32);
        setPadding(pad, pad, pad, pad);

        title = new TextView(context);
        title.setTextSize(18);
        title.setTypeface(android.graphics.Typeface.SERIF);
        title.setTextColor(ContextCompat.getColor(context, R.color.ink));
        title.setGravity(Gravity.CENTER);
        addView(title);

        message = new TextView(context);
        message.setTextSize(14);
        message.setTextColor(ContextCompat.getColor(context, R.color.ink_2));
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, Ui.dp(context, 6), 0, 0);
        addView(message);
    }

    public void set(String titleText, String messageText) {
        title.setText(titleText);
        message.setText(messageText);
    }
}
