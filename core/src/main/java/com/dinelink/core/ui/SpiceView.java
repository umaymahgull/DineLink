package com.dinelink.core.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.AttributeSet;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.dinelink.core.R;

/** Four little chillies; the first "level" are red. Use setLevel(0..4). */
public class SpiceView extends LinearLayout {

    private final ImageView[] chillies = new ImageView[4];

    public SpiceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        for (int i = 0; i < 4; i++) {
            ImageView iv = new ImageView(context);
            iv.setImageResource(R.drawable.ic_chili);
            LayoutParams lp = new LayoutParams(Ui.dp(context, 14), Ui.dp(context, 14));
            lp.setMarginEnd(Ui.dp(context, 1));
            addView(iv, lp);
            chillies[i] = iv;
        }
        setLevel(0);
    }

    public void setLevel(int level) {
        int on = ContextCompat.getColor(getContext(), R.color.chili);
        int off = ContextCompat.getColor(getContext(), R.color.line_strong);
        for (int i = 0; i < 4; i++) {
            ImageViewCompat.setImageTintList(chillies[i], ColorStateList.valueOf(i < level ? on : off));
        }
        setContentDescription("Spice " + level + " of 4");
    }

    /** "Not spicy", "Mild", "Medium", "Hot", "Very hot" */
    public static String label(int level) {
        switch (level) {
            case 1: return "Mild";
            case 2: return "Medium";
            case 3: return "Hot";
            case 4: return "Very hot";
            default: return "Not spicy";
        }
    }
}
