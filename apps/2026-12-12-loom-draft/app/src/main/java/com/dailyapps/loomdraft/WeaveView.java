package com.dailyapps.loomdraft;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Big at-the-loom picture: either the shafts to lift for a pick or the heddle to thread. */
public class WeaveView extends View {
    private Draft d;
    private int index;
    private boolean threading;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public WeaveView(Context c) {
        super(c);
    }

    void show(Draft draft, int i, boolean threadingMode) {
        d = draft;
        index = i;
        threading = threadingMode;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (d == null) return;
        float w = getWidth();
        float h = getHeight();
        float pad = Ui.dp(getContext(), 8);
        if (threading) drawThreading(c, w, h, pad);
        else drawPick(c, w, h, pad);
    }

    private void text(Canvas c, String s, float x, float y, float size, int color) {
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        c.drawText(s, x, y, paint);
        paint.setFakeBoldText(false);
    }

    private void drawPick(Canvas c, float w, float h, float pad) {
        int t = d.treadling[index];
        int weft = d.palette[d.weftColor[index]];
        float big = Math.min(h * 0.13f, Ui.dp(getContext(), 40));
        text(c, t < 0 ? "No treadle" : "Treadle " + (t + 1), w / 2, big, big, Ui.INK);

        // Shaft lamps: filled means the shaft rises.
        int perRow = d.shafts > 8 ? 8 : d.shafts;
        int rows = (d.shafts + perRow - 1) / perRow;
        float size = Math.min((w - 2 * pad) / perRow, h * 0.3f / rows);
        float top = big * 1.5f;
        float left = (w - size * perRow) / 2;
        for (int s = 0; s < d.shafts; s++) {
            float x = left + (s % perRow) * size;
            float y = top + (s / perRow) * size;
            boolean up = t >= 0 && (d.tieup[t] >> s & 1) != 0;
            paint.setColor(up ? Ui.ACCENT : Ui.CHIP);
            c.drawRoundRect(x + 4, y + 4, x + size - 4, y + size - 4, size * 0.18f, size * 0.18f, paint);
            text(c, String.valueOf(s + 1), x + size / 2, y + size * 0.64f, size * 0.4f,
                    up ? 0xFFFFFFFF : Ui.MUTED);
        }

        // Cloth so far: newest pick at the top, as it appears coming toward the beater.
        float clothTop = top + rows * size + pad * 2;
        int ends = d.ends();
        float cw = (w - 2 * pad) / ends;
        float ch = Math.max(cw, Ui.dp(getContext(), 7));
        paint.setColor(weft);
        c.drawRect(pad, clothTop, w - pad, clothTop + ch * 1.6f, paint);
        text(c, "weft colour " + (d.weftColor[index] + 1), w / 2, clothTop + ch * 0.8f + Ui.dp(getContext(), 5),
                Ui.dp(getContext(), 14), Ui.isDark(weft) ? 0xFFFFFFFF : Ui.INK);
        float y = clothTop + ch * 2.2f;
        for (int p = index; y + ch <= h; p--) {
            int pick = ((p % d.picks()) + d.picks()) % d.picks();
            if (p < 0) break;
            for (int e = 0; e < ends; e++) {
                paint.setColor(d.palette[d.warpUp(e, pick) ? d.warpColor[e] : d.weftColor[pick]]);
                float x = pad + (ends - 1 - e) * cw;
                c.drawRect(x, y, x + cw, y + ch, paint);
            }
            y += ch;
        }
    }

    private void drawThreading(Canvas c, float w, float h, float pad) {
        int s = d.threading[index];
        float big = Math.min(h * 0.13f, Ui.dp(getContext(), 40));
        text(c, s < 0 ? "Leave empty" : "Shaft " + (s + 1), w / 2, big, big, Ui.INK);
        // Seven warp ends around the current one, end 1 at the right.
        float colW = (w - 2 * pad) / 7f;
        float top = big * 1.6f;
        float rowH = (h - top - pad * 4) / d.shafts;
        for (int shaft = 0; shaft < d.shafts; shaft++) {
            float y = top + (d.shafts - 1 - shaft) * rowH + rowH / 2;
            paint.setColor(shaft == s ? Ui.ACCENT : 0xFFB9AE9A);
            c.drawRect(pad, y - 3, w - pad, y + 3, paint);
        }
        for (int k = -3; k <= 3; k++) {
            int e = index + k;
            if (e < 0 || e >= d.ends()) continue;
            float x = w / 2 - k * colW;
            paint.setColor(d.palette[d.warpColor[e]]);
            float half = k == 0 ? colW * 0.16f : colW * 0.07f;
            c.drawRect(x - half, top, x + half, h - pad * 4, paint);
            if (d.threading[e] >= 0) {
                float y = top + (d.shafts - 1 - d.threading[e]) * rowH + rowH / 2;
                float r = Math.min(colW * 0.28f, rowH * 0.45f);
                paint.setColor(Ui.INK);
                c.drawCircle(x, y, k == 0 ? r : r * 0.7f, paint);
                paint.setColor(d.palette[d.warpColor[e]]);
                c.drawCircle(x, y, (k == 0 ? r : r * 0.7f) * 0.5f, paint);
            }
            text(c, String.valueOf(e + 1), x, h - pad, Ui.dp(getContext(), k == 0 ? 18 : 12),
                    k == 0 ? Ui.ACCENT : Ui.MUTED);
        }
    }
}
