package com.dailyapps.doughmath;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.util.ArrayList;

/** Horizontal stacked bar showing what the dough is made of, by weight. */
final class CompositionBar extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<Recipe.Line> lines = new ArrayList<>();
    private final Path clip = new Path();
    private final RectF rect = new RectF();

    CompositionBar(Context c) { super(c); }

    void setLines(ArrayList<Recipe.Line> l) {
        lines.clear();
        lines.addAll(l);
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 26));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float r = h / 2f;
        rect.set(0, 0, w, h);
        clip.reset();
        clip.addRoundRect(rect, r, r, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        paint.setColor(Ui.LINE);
        canvas.drawRect(rect, paint);
        double total = 0;
        for (Recipe.Line l : lines) total += Math.max(0, l.grams);
        if (total > 0) {
            float x = 0;
            for (Recipe.Line l : lines) {
                float seg = (float) (Math.max(0, l.grams) / total * w);
                if (seg <= 0) continue;
                paint.setColor(l.color);
                canvas.drawRect(x, 0, x + seg, h, paint);
                paint.setColor(0x55FFFFFF);
                canvas.drawRect(x + seg - 1, 0, x + seg, h, paint);
                x += seg;
            }
        }
        canvas.restore();
    }
}
