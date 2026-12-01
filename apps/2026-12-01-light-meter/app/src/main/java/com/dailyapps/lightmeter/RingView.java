package com.dailyapps.lightmeter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Progress ring used for long (bulb) exposure countdowns. */
final class RingView extends View {
    private float frac = 0f;
    private String main = "";
    private String sub = "";
    private int color = Ui.ACCENT;
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    RingView(Context c) {
        super(c);
        bg.setStyle(Paint.Style.STROKE);
        bg.setColor(Ui.CARD2);
        fg.setStyle(Paint.Style.STROKE);
        fg.setStrokeCap(Paint.Cap.ROUND);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(Typeface.DEFAULT_BOLD);
    }

    void set(float f, String m, String s, int col) {
        frac = Math.max(0f, Math.min(1f, f));
        main = m; sub = s; color = col;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        float r = Math.min(w, h) / 2f * 0.85f;
        float cx = w / 2f, cy = h / 2f;
        float sw = r * 0.12f;
        bg.setStrokeWidth(sw);
        fg.setStrokeWidth(sw);
        fg.setColor(color);
        oval.set(cx - r, cy - r, cx + r, cy + r);
        canvas.drawArc(oval, 0, 360, false, bg);
        if (frac > 0) canvas.drawArc(oval, -90, 360 * frac, false, fg);
        txt.setColor(Ui.TEXT);
        txt.setTextSize(r * 0.36f);
        canvas.drawText(main, cx, cy + r * 0.10f, txt);
        txt.setColor(Ui.DIM);
        txt.setTextSize(r * 0.14f);
        canvas.drawText(sub, cx, cy + r * 0.40f, txt);
    }
}
