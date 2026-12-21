package com.dinelink.core.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.dinelink.core.R;
import com.dinelink.core.model.OrderStatus;

/**
 * The 5-step progress line on a guest order: Received, Accepted, Cooking, Ready, Served.
 * Drawn on a Canvas so it is one simple view.
 */
public class OrderStepperView extends View {

    private static final String[] LABELS = {"Received", "Accepted", "Cooking", "Ready", "Served"};
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int current = 0;      // index of the current step
    private boolean failed = false;

    public OrderStepperView(Context context, AttributeSet attrs) {
        super(context, attrs);
        text.setTextSize(Ui.dp(context, 11));
        text.setTextAlign(Paint.Align.CENTER);
        line.setStrokeWidth(Ui.dp(context, 2));
    }

    /** Moves the stepper to the step for this order status. */
    public void setStatus(String status) {
        failed = OrderStatus.REJECTED.equals(status) || OrderStatus.CANCELLED.equals(status);
        switch (status == null ? "" : status) {
            case OrderStatus.ACCEPTED: current = 1; break;
            case OrderStatus.COOKING: current = 2; break;
            case OrderStatus.READY: current = 3; break;
            case OrderStatus.SERVED: current = 4; break;
            default: current = 0; break;
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int h = Ui.dp(getContext(), 44);
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Context c = getContext();
        int done = ContextCompat.getColor(c, R.color.cta);
        int now = ContextCompat.getColor(c, failed ? R.color.chili : R.color.saffron);
        int todo = ContextCompat.getColor(c, R.color.line_strong);
        int surface = ContextCompat.getColor(c, R.color.surface);
        float w = getWidth();
        float step = w / LABELS.length;
        float cy = Ui.dp(c, 10);
        float r = Ui.dp(c, 7);

        for (int i = 0; i < LABELS.length - 1; i++) {
            line.setColor(i < current && !failed ? done : todo);
            canvas.drawLine(step * i + step / 2 + r, cy, step * (i + 1) + step / 2 - r, cy, line);
        }
        for (int i = 0; i < LABELS.length; i++) {
            float cx = step * i + step / 2;
            if (i < current && !failed) {
                dot.setStyle(Paint.Style.FILL);
                dot.setColor(done);
                canvas.drawCircle(cx, cy, r, dot);
            } else if (i == current) {
                dot.setStyle(Paint.Style.FILL);
                dot.setColor(now);
                canvas.drawCircle(cx, cy, r, dot);
            } else {
                dot.setStyle(Paint.Style.FILL);
                dot.setColor(surface);
                canvas.drawCircle(cx, cy, r, dot);
                dot.setStyle(Paint.Style.STROKE);
                dot.setStrokeWidth(Ui.dp(c, 2));
                dot.setColor(todo);
                canvas.drawCircle(cx, cy, r - Ui.dp(c, 1), dot);
            }
            boolean bold = i == current;
            text.setFakeBoldText(bold);
            text.setColor(ContextCompat.getColor(c, bold ? R.color.ink : R.color.ink_3));
            String label = (failed && i == current) ? "Stopped" : LABELS[i];
            canvas.drawText(label, cx, cy + r + Ui.dp(c, 16), text);
        }
    }
}
