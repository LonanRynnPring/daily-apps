package com.dailyapps.cipherbench;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** A cipher disk: drag the inner ring to choose a Caesar shift. */
public class WheelView extends View {
    public interface Listener { void onShift(int shift); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Listener listener;
    private float angle, lastTouch;
    private int shift;

    public WheelView(Context c) {
        super(c);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    void setListener(Listener l) { listener = l; }

    void setShift(int s) {
        shift = ((s % 26) + 26) % 26;
        angle = shift * 360f / 26;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int size = Math.min(MeasureSpec.getSize(w), Ui.dp(getContext(), 340));
        setMeasuredDimension(MeasureSpec.getSize(w), size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - 4;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.BRASS);
        canvas.drawCircle(cx, cy, r, paint);
        paint.setColor(Ui.FIELD);
        canvas.drawCircle(cx, cy, r * .80f, paint);
        paint.setColor(Ui.CARD);
        canvas.drawCircle(cx, cy, r * .58f, paint);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(r * .10f);
        float down = r * .035f;
        for (int i = 0; i < 26; i++) {
            // Outer ring: plain letters. The inner letter under each is what it becomes.
            canvas.save();
            canvas.rotate(i * 360f / 26, cx, cy);
            paint.setColor(Ui.BG);
            canvas.drawText(String.valueOf((char) ('A' + i)), cx, cy - r * .90f + down, paint);
            canvas.restore();
            canvas.save();
            canvas.rotate(i * 360f / 26 - angle, cx, cy);
            paint.setColor(i == 0 ? Ui.BRASS : Ui.TEXT);
            canvas.drawText(String.valueOf((char) ('A' + i)), cx, cy - r * .69f + down, paint);
            canvas.restore();
        }
        paint.setColor(Ui.BRASS);
        paint.setTextSize(r * .22f);
        canvas.drawText("+" + shift, cx, cy, paint);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setColor(Ui.MUTED);
        paint.setTextSize(r * .08f);
        canvas.drawText("outer = plain, inner = coded", cx, cy + r * .16f, paint);
        canvas.drawText("drag to turn", cx, cy + r * .28f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float a = (float) Math.toDegrees(Math.atan2(e.getY() - getHeight() / 2f, e.getX() - getWidth() / 2f));
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
            lastTouch = a;
        } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
            float d = a - lastTouch;
            if (d > 180) d -= 360;
            if (d < -180) d += 360;
            lastTouch = a;
            angle = ((angle - d) % 360 + 360) % 360;
            int s = Math.round(angle * 26 / 360) % 26;
            if (s != shift) {
                shift = s;
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (listener != null) listener.onShift(s);
            }
            invalidate();
        } else {
            setShift(shift);
        }
        return true;
    }
}
