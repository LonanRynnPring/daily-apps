package com.dailyapps.vegplot;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Draws one bed to scale; drag on bare soil to plant, drag a block to move or resize it. */
final class BedView extends View {
    interface Listener {
        void onDrawn(int x, int y, int w, int h);
        void onSelected(Plan.Planting p);
        void onChanged();
    }

    private static final int IDLE = 0, DRAW = 1, MOVE = 2, SIZE = 3;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private Listener listener;
    private Plan plan;
    private Plan.Bed bed;
    private int year, week;
    Plan.Planting selected;

    private float ox, oy, scale = 1;
    private int mode = IDLE;
    private float downX, downY;
    private int startX, startY, startW, startH;
    private final int[] rubber = new int[4];
    private boolean dragged;

    BedView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
    }

    void setListener(Listener l) {
        listener = l;
    }

    void show(Plan plan, Plan.Bed bed, int year, int week) {
        this.plan = plan;
        this.bed = bed;
        this.year = year;
        this.week = week;
        invalidate();
    }

    private void layoutBed() {
        float pad = 22 * dp;
        scale = Math.min((getWidth() - 2 * pad) / bed.w, (getHeight() - 2 * pad) / bed.h);
        ox = (getWidth() - bed.w * scale) / 2;
        oy = (getHeight() - bed.h * scale) / 2;
    }

    private RectF rect(int x, int y, int w, int h) {
        return new RectF(ox + x * scale, oy + y * scale, ox + (x + w) * scale, oy + (y + h) * scale);
    }

    private static boolean inGround(Plan.Planting p, int week) {
        return week >= p.start() && week < p.finish();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (bed == null) return;
        layoutBed();
        RectF soil = rect(0, 0, bed.w, bed.h);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF8A6A48);
        canvas.drawRoundRect(new RectF(soil.left - 6 * dp, soil.top - 6 * dp, soil.right + 6 * dp, soil.bottom + 6 * dp),
                8 * dp, 8 * dp, paint);
        paint.setColor(0xFF4A382B);
        canvas.drawRect(soil, paint);
        paint.setColor(0x22FFFFFF);
        paint.setStrokeWidth(1);
        for (int x = 30; x < bed.w; x += 30) {
            canvas.drawLine(ox + x * scale, soil.top, ox + x * scale, soil.bottom, paint);
        }
        for (int y = 30; y < bed.h; y += 30) {
            canvas.drawLine(soil.left, oy + y * scale, soil.right, oy + y * scale, paint);
        }

        paint.setTextSize(12 * dp);
        paint.setColor(0xFF5B6B52);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT);
        canvas.drawText(bed.w + " cm", soil.centerX(), soil.top - 10 * dp, paint);
        canvas.save();
        canvas.rotate(-90, soil.left - 10 * dp, soil.centerY());
        canvas.drawText(bed.h + " cm", soil.left - 10 * dp, soil.centerY(), paint);
        canvas.restore();

        // Blocks out of season first, as faint outlines, then what is growing now.
        for (Plan.Planting p : plan.in(bed.id, year)) {
            if (!inGround(p, week)) drawResting(canvas, p);
        }
        for (Plan.Planting p : plan.in(bed.id, year)) {
            if (inGround(p, week)) drawGrowing(canvas, p);
        }

        for (Plan.Note n : plan.notes(bed.id, year)) {
            if (n.a.year != n.b.year || !inGround(n.a, week) || !inGround(n.b, week)) continue;
            RectF a = rect(n.a.x, n.a.y, n.a.w, n.a.h), b = rect(n.b.x, n.b.y, n.b.w, n.b.h);
            float cx = (a.centerX() + b.centerX()) / 2, cy = (a.centerY() + b.centerY()) / 2;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(n.good ? 0xFF2E9E57 : 0xFFD32F2F);
            canvas.drawCircle(cx, cy, 9 * dp, paint);
            paint.setColor(0xFFFFFFFF);
            paint.setTextSize(15 * dp);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            canvas.drawText(n.good ? "+" : "!", cx, cy + 5 * dp, paint);
        }

        if (selected != null && selected.bed == bed.id && selected.year == year) {
            RectF r = rect(selected.x, selected.y, selected.w, selected.h);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3 * dp);
            paint.setColor(0xFFFFFFFF);
            canvas.drawRect(r, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(r.right, r.bottom, 10 * dp, paint);
        }
        if (mode == DRAW && dragged) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x66FFFFFF);
            canvas.drawRect(rect(rubber[0], rubber[1], rubber[2], rubber[3]), paint);
            paint.setColor(0xFFFFFFFF);
            paint.setTextSize(14 * dp);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            RectF r = rect(rubber[0], rubber[1], rubber[2], rubber[3]);
            canvas.drawText(rubber[2] + " x " + rubber[3] + " cm", r.centerX(), r.centerY(), paint);
        }
    }

    private void drawResting(Canvas canvas, Plan.Planting p) {
        RectF r = rect(p.x, p.y, p.w, p.h);
        r.inset(2 * dp, 2 * dp);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f * dp);
        paint.setColor((p.c().colour & 0xFFFFFF) | 0x99000000);
        paint.setPathEffect(new DashPathEffect(new float[]{6 * dp, 4 * dp}, 0));
        canvas.drawRect(r, paint);
        paint.setPathEffect(null);
    }

    private void drawGrowing(Canvas canvas, Plan.Planting p) {
        Crop c = p.c();
        RectF r = rect(p.x, p.y, p.w, p.h);
        r.inset(dp, dp);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((c.colour & 0xFFFFFF) | 0x40000000);
        canvas.drawRoundRect(r, 4 * dp, 4 * dp, paint);

        // One dot per plant, growing from seedling to full size by first harvest.
        float grown = (week - p.start() + 1f) / Math.max(1, c.pick + p.shift - p.start() + 1);
        grown = Math.max(0.25f, Math.min(1f, grown));
        boolean rowsAcross = Math.max(1, p.w / c.inRow) * Math.max(1, p.h / c.rowGap)
                >= Math.max(1, p.h / c.inRow) * Math.max(1, p.w / c.rowGap);
        int nx = Math.max(1, p.w / (rowsAcross ? c.inRow : c.rowGap));
        int ny = Math.max(1, p.h / (rowsAcross ? c.rowGap : c.inRow));
        float cw = r.width() / nx, ch = r.height() / ny;
        float radius = Math.max(1.2f * dp, Math.min(cw, ch) * 0.42f * grown);
        paint.setColor(c.colour);
        for (int i = 0; i < nx; i++) {
            for (int j = 0; j < ny; j++) {
                canvas.drawCircle(r.left + (i + 0.5f) * cw, r.top + (j + 0.5f) * ch, radius, paint);
            }
        }

        paint.setTextSize(12 * dp);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        float tw = paint.measureText(c.name);
        if (tw + 8 * dp < r.width() && r.height() > 18 * dp) {
            paint.setColor(0xCC1F2A1B);
            canvas.drawRoundRect(new RectF(r.centerX() - tw / 2 - 4 * dp, r.centerY() - 9 * dp,
                    r.centerX() + tw / 2 + 4 * dp, r.centerY() + 8 * dp), 5 * dp, 5 * dp, paint);
            paint.setColor(0xFFFFFFFF);
            canvas.drawText(c.name, r.centerX(), r.centerY() + 4 * dp, paint);
        }
    }

    private int snap(float cm, int max) {
        return Math.max(0, Math.min(max, Math.round(cm / 10f) * 10));
    }

    private Plan.Planting hit(float cx, float cy) {
        Plan.Planting resting = null, growing = null;
        for (Plan.Planting p : plan.in(bed.id, year)) {
            if (cx >= p.x && cx <= p.x + p.w && cy >= p.y && cy <= p.y + p.h) {
                if (inGround(p, week)) growing = p;
                else resting = p;
            }
        }
        return growing != null ? growing : resting;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (bed == null) return false;
        layoutBed();
        float cx = (e.getX() - ox) / scale, cy = (e.getY() - oy) / scale;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                downX = cx;
                downY = cy;
                dragged = false;
                mode = IDLE;
                if (selected != null && selected.bed == bed.id && selected.year == year) {
                    float hx = ox + (selected.x + selected.w) * scale, hy = oy + (selected.y + selected.h) * scale;
                    if (Math.hypot(e.getX() - hx, e.getY() - hy) < 24 * dp) mode = SIZE;
                }
                if (mode == IDLE) {
                    Plan.Planting p = hit(cx, cy);
                    if (p != null) {
                        selected = p;
                        mode = MOVE;
                        listener.onSelected(p);
                    } else if (cx >= 0 && cy >= 0 && cx <= bed.w && cy <= bed.h) {
                        mode = DRAW;
                        selected = null;
                        listener.onSelected(null);
                    }
                }
                if (mode == MOVE || mode == SIZE) {
                    startX = selected.x;
                    startY = selected.y;
                    startW = selected.w;
                    startH = selected.h;
                }
                getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (Math.hypot(cx - downX, cy - downY) * scale > 8 * dp) dragged = true;
                if (!dragged) return true;
                if (mode == DRAW) {
                    int x1 = snap(Math.min(downX, cx), bed.w), x2 = snap(Math.max(downX, cx), bed.w);
                    int y1 = snap(Math.min(downY, cy), bed.h), y2 = snap(Math.max(downY, cy), bed.h);
                    rubber[0] = x1;
                    rubber[1] = y1;
                    rubber[2] = x2 - x1;
                    rubber[3] = y2 - y1;
                } else if (mode == MOVE) {
                    selected.x = snap(startX + cx - downX, Math.max(0, bed.w - selected.w));
                    selected.y = snap(startY + cy - downY, Math.max(0, bed.h - selected.h));
                } else if (mode == SIZE) {
                    selected.w = Math.max(10, snap(startW + cx - downX, bed.w - selected.x));
                    selected.h = Math.max(10, snap(startH + cy - downY, bed.h - selected.y));
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                int was = mode;
                mode = IDLE;
                if (e.getActionMasked() == MotionEvent.ACTION_UP && was == DRAW && dragged
                        && rubber[2] >= 10 && rubber[3] >= 10) {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    listener.onDrawn(rubber[0], rubber[1], rubber[2], rubber[3]);
                } else if ((was == MOVE || was == SIZE) && dragged) {
                    listener.onChanged();
                }
                invalidate();
                return true;
            }
            default:
                return true;
        }
    }
}
