package com.dinelink.staff;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;


/**
 * A very small bar chart drawn on a Canvas (no chart library needed).
 * setData(values, labels): one bar per value, the label under it, the value on top.
 */
public class BarChartView extends View {

    private int[] values = new int[0];
    private String[] labels = new String[0];
    private int highlight = -1;

    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barStrong = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public BarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        bar.setColor(ContextCompat.getColor(context, R.color.pine_600));
        barStrong.setColor(ContextCompat.getColor(context, R.color.saffron));
        text.setColor(ContextCompat.getColor(context, R.color.ink_2));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10, getResources().getDisplayMetrics()));
    }

    /** @param highlightIndex the bar drawn in saffron (the busiest hour), or -1 */
    public void setData(int[] values, String[] labels, int highlightIndex) {
        this.values = values;
        this.labels = labels;
        this.highlight = highlightIndex;
        setContentDescription("Orders per hour chart");
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (values.length == 0) return;
        int max = 1;
        for (int v : values) max = Math.max(max, v);

        float labelSpace = text.getTextSize() * 1.8f;
        float topSpace = text.getTextSize() * 1.6f;
        float chartH = getHeight() - labelSpace - topSpace;
        float slot = (float) getWidth() / values.length;
        float barW = slot * 0.6f;
        float radius = barW / 4;

        for (int i = 0; i < values.length; i++) {
            float cx = slot * i + slot / 2;
            float h = chartH * values[i] / max;
            float bottom = topSpace + chartH;
            rect.set(cx - barW / 2, bottom - Math.max(h, 2), cx + barW / 2, bottom);
            canvas.drawRoundRect(rect, radius, radius, i == highlight ? barStrong : bar);
            if (values[i] > 0) canvas.drawText(String.valueOf(values[i]), cx, rect.top - 4, text);
            if (i < labels.length) canvas.drawText(labels[i], cx, getHeight() - 4, text);
        }
    }
}
