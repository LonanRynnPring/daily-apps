package com.dailyapps.paintmixer;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Big swatch of the current mix, optional target beside it, and a ratio bar of ingredients. */
final class MixView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final float d;

    private int shownColor = Color.rgb(60, 56, 52);
    private int fromColor = shownColor;
    private int toColor = shownColor;
    private int target = 0;
    private boolean empty = true;
    private final List<int[]> segments = new ArrayList<>(); // {color, weight*1000}
    private ValueAnimator anim;

    MixView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        text.setTextSize(13 * d);
        text.setTextAlign(Paint.Align.CENTER);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.5f * d);
        stroke.setColor(0x33FFFFFF);
    }

    void set(List<Pigment> mix, int mixColor, int targetColor) {
        segments.clear();
        for (Pigment p : mix) segments.add(new int[]{p.color, (int) Math.round(p.parts * p.strength * 1000)});
        empty = mix.isEmpty();
        target = targetColor;
        int newColor = empty ? Color.rgb(60, 56, 52) : mixColor;
        if (newColor != toColor) {
            fromColor = shownColor;
            toColor = newColor;
            if (anim != null) anim.cancel();
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(350);
            anim.addUpdateListener(a -> {
                float t = (Float) a.getAnimatedValue();
                shownColor = lerp(fromColor, toColor, t);
                invalidate();
            });
            anim.start();
        }
        invalidate();
    }

    private static int lerp(int a, int b, float t) {
        int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, (int) (200 * d));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float barH = 22 * d, gap = 10 * d, rad = 18 * d;
        float swH = h - barH - gap;
        r.set(0, 0, w, swH);
        if (target != 0) {
            // mix on the left, target on the right, joined by a soft diagonal
            path.reset();
            path.addRoundRect(r, rad, rad, Path.Direction.CW);
            c.save();
            c.clipPath(path);
            fill.setColor(shownColor);
            c.drawRect(0, 0, w * 0.6f, swH, fill);
            fill.setColor(target);
            c.drawRect(w * 0.6f, 0, w, swH, fill);
            c.restore();
            c.drawRoundRect(r, rad, rad, stroke);
            text.setColor(ColorMath.isLight(shownColor) ? 0xCC000000 : 0xDDFFFFFF);
            c.drawText(empty ? "Add paints" : "Your mix", w * 0.3f, swH - 14 * d, text);
            text.setColor(ColorMath.isLight(target) ? 0xCC000000 : 0xDDFFFFFF);
            c.drawText("Target", w * 0.8f, swH - 14 * d, text);
        } else {
            fill.setColor(shownColor);
            c.drawRoundRect(r, rad, rad, fill);
            c.drawRoundRect(r, rad, rad, stroke);
            if (empty) {
                text.setColor(0xAAFFFFFF);
                c.drawText("Add paints below to start mixing", w / 2f, swH / 2f, text);
            }
        }
        // ratio bar
        float top = swH + gap;
        r.set(0, top, w, top + barH);
        long total = 0;
        for (int[] s : segments) total += s[1];
        path.reset();
        path.addRoundRect(r, barH / 2f, barH / 2f, Path.Direction.CW);
        c.save();
        c.clipPath(path);
        fill.setColor(0xFF2A2622);
        c.drawRect(r, fill);
        if (total > 0) {
            float x = 0;
            for (int[] s : segments) {
                float sw = w * s[1] / (float) total;
                fill.setColor(s[0]);
                c.drawRect(x, top, x + sw, top + barH, fill);
                x += sw;
            }
        }
        c.restore();
        c.drawRoundRect(r, barH / 2f, barH / 2f, stroke);
    }
}
