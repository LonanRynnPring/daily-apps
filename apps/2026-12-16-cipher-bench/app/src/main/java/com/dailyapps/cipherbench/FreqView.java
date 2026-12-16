package com.dailyapps.cipherbench;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Letter frequencies against typical English; slide the English outline to find a shift. */
public class FreqView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] counts;
    private int total, offset;
    private float startX;
    private int startOffset;

    public FreqView(Context c, int[] counts) {
        super(c);
        this.counts = counts;
        for (int v : counts) total += v;
        paint.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 200));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth() / 26f, base = getHeight() - Ui.dp(getContext(), 36);
        double max = .15;
        for (int i = 0; i < 26; i++) if (total > 0) max = Math.max(max, counts[i] / (double) total);
        float scale = (float) ((base - Ui.dp(getContext(), 8)) / max);
        paint.setTextSize(Ui.dp(getContext(), 11));
        for (int i = 0; i < 26; i++) {
            float share = total == 0 ? 0 : counts[i] / (float) total;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.BRASS);
            canvas.drawRect(i * w + 1, base - share * scale, (i + 1) * w - 1, base, paint);
            paint.setColor(Ui.TEXT);
            canvas.drawText(String.valueOf((char) ('A' + i)), i * w + w / 2, base + Ui.dp(getContext(), 14), paint);
            float english = (float) Lang.FREQ[(i - offset + 26) % 26];
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(getContext(), 1.5f));
            paint.setColor(0xFF6FD3E8);
            canvas.drawRect(i * w + 2, base - english * scale, (i + 1) * w - 2, base, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.MUTED);
        canvas.drawText("Blue outline: English shifted by " + offset + ". Drag sideways to line it up.",
                getWidth() / 2f, getHeight() - Ui.dp(getContext(), 6), paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            startX = e.getX();
            startOffset = offset;
        } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
            if (Math.abs(e.getX() - startX) > getWidth() / 26f) getParent().requestDisallowInterceptTouchEvent(true);
            offset = ((startOffset + Math.round((e.getX() - startX) / (getWidth() / 26f))) % 26 + 26) % 26;
            invalidate();
        }
        return true;
    }
}
