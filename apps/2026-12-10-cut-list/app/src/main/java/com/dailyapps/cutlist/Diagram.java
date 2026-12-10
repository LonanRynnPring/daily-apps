package com.dailyapps.cutlist;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Toast;

/** Scale drawing of one sheet or length, optionally highlighting a cut. */
final class Diagram extends View {
    private final Plan plan;
    private final int sheet;
    private Packer.Cut highlight;
    private final RectF area = new RectF();

    Diagram(Context c, Plan plan, int sheet) {
        super(c);
        this.plan = plan;
        this.sheet = sheet;
    }

    void highlight(Packer.Cut c) {
        highlight = c;
        invalidate();
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        float d = getResources().getDisplayMetrics().density;
        Packer.Bin b = plan.result.sheets.get(sheet).bin;
        int h;
        if (plan.project.lengths) h = (int) (64 * d);
        else h = (int) Math.max(60 * d, Math.min(w * 1.3, w * b.w / b.l));
        setMeasuredDimension(w, h);
    }

    @Override protected void onDraw(Canvas c) {
        Packer.Bin b = plan.result.sheets.get(sheet).bin;
        fit(area, new RectF(0, 0, getWidth(), getHeight()), plan, b);
        draw(c, area, plan, sheet, highlight, getResources().getDisplayMetrics().density);
    }

    static void fit(RectF out, RectF in, Plan plan, Packer.Bin b) {
        float pad = 2;
        float w = in.width() - 2 * pad, h = in.height() - 2 * pad;
        if (!plan.project.lengths) {
            float scale = (float) Math.min(w / b.l, h / b.w);
            w = (float) (b.l * scale);
            h = (float) (b.w * scale);
        }
        float x = in.left + (in.width() - w) / 2, y = in.top + (in.height() - h) / 2;
        out.set(x, y, x + w, y + h);
    }

    private static RectF map(RectF a, Packer.Bin b, double x, double y, double w, double h) {
        float sx = (float) (a.width() / b.l), sy = (float) (a.height() / b.w);
        return new RectF(a.left + (float) x * sx, a.top + (float) y * sy,
                a.left + (float) (x + w) * sx, a.top + (float) (y + h) * sy);
    }

    static int colour(int part) {
        return android.graphics.Color.HSVToColor(new float[]{(part * 67 + 28) % 360, 0.38f, 0.96f});
    }

    static void draw(Canvas c, RectF a, Plan plan, int sheet, Packer.Cut highlight, float d) {
        Packer.Sheet s = plan.result.sheets.get(sheet);
        Packer.Bin b = s.bin;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFD9D2C5);
        c.drawRect(a, p);
        // hatch the waste
        c.save();
        c.clipRect(a);
        p.setColor(0xFFC3BAA9);
        p.setStrokeWidth(d);
        for (float x = a.left - a.height(); x < a.right; x += 9 * d)
            c.drawLine(x, a.bottom, x + a.height(), a.top, p);
        c.restore();

        for (Packer.Rect f : s.free) {
            if (!plan.keep(f.w, f.h)) continue;
            RectF r = map(a, b, f.x, f.y, f.w, f.h);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFE3F1DF);
            c.drawRect(r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(0xFF4E8F55);
            p.setStrokeWidth(1.2f * d);
            p.setPathEffect(new DashPathEffect(new float[]{5 * d, 4 * d}, 0));
            c.drawRect(r, p);
            p.setPathEffect(null);
            p.setStyle(Paint.Style.FILL);
            label(c, p, r, "keep", plan.size(f.w, f.h), 0xFF2F6B36, d);
        }

        for (Packer.Placed pl : s.parts) {
            RectF r = map(a, b, pl.x, pl.y, pl.w, pl.h);
            Model.Part part = plan.project.parts.get(pl.item.part);
            p.setStyle(Paint.Style.FILL);
            p.setColor(colour(pl.item.part));
            c.drawRect(r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(d);
            p.setColor(0xFF5A4630);
            c.drawRect(r, p);
            if (!plan.project.lengths && part.band != 0) {
                p.setColor(0xFFB4441C);
                p.setStrokeWidth(3 * d);
                float i = 2 * d;
                boolean t = pl.rotated;
                // unturned: length edges are top/bottom; turned: left/right
                if ((part.band & Model.L1) != 0) {
                    if (t) c.drawLine(r.left + i, r.top, r.left + i, r.bottom, p);
                    else c.drawLine(r.left, r.top + i, r.right, r.top + i, p);
                }
                if ((part.band & Model.L2) != 0) {
                    if (t) c.drawLine(r.right - i, r.top, r.right - i, r.bottom, p);
                    else c.drawLine(r.left, r.bottom - i, r.right, r.bottom - i, p);
                }
                if ((part.band & Model.W1) != 0) {
                    if (t) c.drawLine(r.left, r.top + i, r.right, r.top + i, p);
                    else c.drawLine(r.left + i, r.top, r.left + i, r.bottom, p);
                }
                if ((part.band & Model.W2) != 0) {
                    if (t) c.drawLine(r.left, r.bottom - i, r.right, r.bottom - i, p);
                    else c.drawLine(r.right - i, r.top, r.right - i, r.bottom, p);
                }
            }
            p.setStyle(Paint.Style.FILL);
            String grain = !plan.project.lengths && part.grain ? " ↔" : "";
            label(c, p, r, Model.letter(pl.item.part) + grain, plan.size(part.l, part.w), 0xFF2B2118, d);
        }

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * d);
        p.setColor(0xFF5A4630);
        c.drawRect(a, p);

        if (highlight != null) {
            Packer.Rect q = highlight.piece;
            RectF r = map(a, b, q.x, q.y, q.w, q.h);
            p.setColor(0xFF1F4E9A);
            p.setStrokeWidth(3 * d);
            c.drawRect(r, p);
            p.setColor(0xFFD7191C);
            p.setStrokeWidth(4 * d);
            if (highlight.alongLength) {
                float y = map(a, b, q.x, q.y + highlight.at, 0, 0).top;
                c.drawLine(r.left, y, r.right, y, p);
            } else {
                float x = map(a, b, q.x + highlight.at, q.y, 0, 0).left;
                c.drawLine(x, r.top, x, r.bottom, p);
            }
        }
    }

    private static void label(Canvas c, Paint p, RectF r, String big, String small, int colour, float d) {
        p.setColor(colour);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(14 * d);
        float bw = p.measureText(big);
        if (r.width() < bw + 4 * d || r.height() < 15 * d) {
            p.setTextSize(9 * d);
            if (r.width() >= p.measureText(big) && r.height() >= 9 * d)
                c.drawText(big, r.centerX(), r.centerY() + 3.5f * d, p);
        } else {
            p.setTextSize(10 * d);
            p.setTypeface(Typeface.DEFAULT);
            boolean two = r.height() > 32 * d && r.width() > p.measureText(small) + 4 * d;
            p.setTextSize(14 * d);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            c.drawText(big, r.centerX(), r.centerY() + (two ? -2 * d : 5 * d), p);
            if (two) {
                p.setTextSize(10 * d);
                p.setTypeface(Typeface.DEFAULT);
                c.drawText(small, r.centerX(), r.centerY() + 12 * d, p);
            }
        }
        p.setTypeface(Typeface.DEFAULT);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() != MotionEvent.ACTION_UP) return super.onTouchEvent(e);
        Packer.Sheet s = plan.result.sheets.get(sheet);
        for (Packer.Placed pl : s.parts) {
            RectF r = map(area, s.bin, pl.x, pl.y, pl.w, pl.h);
            if (r.contains(e.getX(), e.getY())) {
                Model.Part part = plan.project.parts.get(pl.item.part);
                Toast.makeText(getContext(), plan.partLabel(pl.item.part) + "\n" + plan.size(part.l, part.w)
                        + (pl.rotated ? " (turned)" : ""), Toast.LENGTH_SHORT).show();
                performClick();
                break;
            }
        }
        return true;
    }

    @Override public boolean performClick() {
        return super.performClick();
    }
}
