package com.dailyapps.doughmath;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/** Proportional overview of a bake: coloured step blocks, fold/preheat ticks and a "now" marker. */
final class TimelineView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF rect = new RectF();
    private ArrayList<Schedule.Step> steps = new ArrayList<>();
    private long start;
    private long now = -1;
    private final SimpleDateFormat fmt = new SimpleDateFormat("EEE HH:mm", Locale.getDefault());

    TimelineView(Context c) {
        super(c);
        text.setTextSize(Ui.dp(c, 12));
        text.setColor(Ui.SUB);
    }

    void set(ArrayList<Schedule.Step> s, long startMs, long nowMs) {
        steps = s;
        start = startMs;
        now = nowMs;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 70));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Context c = getContext();
        float w = getWidth();
        float pad = Ui.dp(c, 6);
        float top = Ui.dp(c, 14), barH = Ui.dp(c, 26);
        float left = pad, right = w - pad, bw = right - left;
        int total = Schedule.total(steps);
        if (total <= 0) return;
        rect.set(left, top, right, top + barH);
        clip.reset();
        clip.addRoundRect(rect, Ui.dp(c, 8), Ui.dp(c, 8), Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        float x = left;
        int acc = 0;
        for (Schedule.Step s : steps) {
            float seg = (float) s.minutes / total * bw;
            paint.setColor(s.color);
            canvas.drawRect(x, top, x + seg, top + barH, paint);
            paint.setColor(0x88FFFFFF);
            canvas.drawRect(x + seg - Ui.dp(c, 1), top, x + seg, top + barH, paint);
            for (Schedule.Mark m : s.marks) {
                float mx = left + (float) (acc + m.at) / total * bw;
                paint.setColor(0xDDFFFFFF);
                canvas.drawRect(mx - Ui.dp(c, 1), top + barH * 0.55f, mx + Ui.dp(c, 1), top + barH, paint);
            }
            acc += s.minutes;
            x += seg;
        }
        if (now >= 0) {
            float frac = (float) ((now - start) / 60000.0 / total);
            frac = Math.max(0, Math.min(1, frac));
            paint.setColor(0x66FFFFFF);
            canvas.drawRect(left, top, left + frac * bw, top + barH, paint);
        }
        canvas.restore();

        if (now >= 0) {
            float frac = (float) ((now - start) / 60000.0 / total);
            frac = Math.max(0, Math.min(1, frac));
            float nx = left + frac * bw;
            paint.setColor(Ui.INK);
            canvas.drawRect(nx - Ui.dp(c, 1.5f), top - Ui.dp(c, 4), nx + Ui.dp(c, 1.5f), top + barH + Ui.dp(c, 4), paint);
            Path tri = new Path();
            tri.moveTo(nx - Ui.dp(c, 6), top - Ui.dp(c, 12));
            tri.lineTo(nx + Ui.dp(c, 6), top - Ui.dp(c, 12));
            tri.lineTo(nx, top - Ui.dp(c, 3));
            tri.close();
            canvas.drawPath(tri, paint);
        }

        float ty = top + barH + Ui.dp(c, 18);
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(fmt.format(new Date(start)), left, ty, text);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(fmt.format(new Date(start + total * 60000L)), right, ty, text);
        text.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(Ui.duration(total), (left + right) / 2f, ty, text);
    }
}
