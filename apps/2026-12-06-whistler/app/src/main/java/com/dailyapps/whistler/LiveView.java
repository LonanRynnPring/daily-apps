package com.dailyapps.whistler;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Scrolling live pitch trace while whistling. */
public final class LiveView extends View {
    private static final int WIN = 430;
    private WhistleIn src;
    private float center = 79f;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    public LiveView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        line.setColor(0x22FFFFFF);
        line.setStrokeWidth(1f);
        dot.setColor(0xFF3DDBD9);
        txt.setColor(0xFF8DA0B3);
        txt.setTextSize(11 * d);
        big.setColor(0xFFFFFFFF);
        big.setTextSize(34 * d);
        big.setFakeBoldText(true);
    }

    public void setSource(WhistleIn s) { src = s; }

    public void reset() { center = 79f; }

    @Override
    protected void onDraw(Canvas cv) {
        int w = getWidth();
        int h = getHeight();
        float rows = 17f;
        int n = src == null ? 0 : src.count;
        int last = -1;
        for (int i = n - 1; i >= Math.max(0, n - 25); i--) {
            if (src.track[i] > 0) { last = i; break; }
        }
        if (last >= 0) {
            float m = (float) Music.midiOf(src.track[last]);
            if (Math.abs(m - center) > 4.5f) center += (m - center) * 0.2f;
        }
        float top = center + rows / 2f;
        for (int mi = (int) Math.floor(center - rows / 2f); mi <= (int) Math.ceil(top); mi++) {
            float y = h * (top - mi) / rows;
            cv.drawLine(0, y, w, y, line);
            int pc = Music.pc(mi);
            if (pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10) continue;
            cv.drawText(Music.name(mi), 6 * d, y - 3 * d, txt);
        }
        if (src == null) return;
        int start = n - WIN;
        for (int i = Math.max(0, start); i < n; i++) {
            float f = src.track[i];
            if (f <= 0) continue;
            float x = (i - start) * (float) w / WIN;
            float y = h * (top - (float) Music.midiOf(f)) / rows;
            cv.drawCircle(x, y, 3 * d, dot);
        }
        if (last >= 0 && n - last < 8) {
            double m = Music.midiOf(src.track[last]);
            int r = (int) Math.rint(m);
            int cents = (int) Math.round((m - r) * 100);
            cv.drawText(Music.name(r), w - 110 * d, 40 * d, big);
            txt.setTextSize(13 * d);
            cv.drawText((cents >= 0 ? "+" : "") + cents + "¢", w - 110 * d, 58 * d, txt);
            txt.setTextSize(11 * d);
        }
        float lv = n > 0 ? Math.min(1f, src.level[n - 1] * 12f) : 0f;
        dot.setAlpha(120);
        cv.drawRect(0, h - 4 * d, w * lv, h, dot);
        dot.setAlpha(255);
    }
}
