package com.dailyapps.boxpress;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** The cut-and-fold template. Pinch to zoom, drag to move, double tap to reset. */
public class FlatView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector pinch;
    private List<Piece> pieces = new ArrayList<>();
    private BoxSpec spec = new BoxSpec();
    private float zoom = 1, panX, panY, lastX, lastY;
    private long lastDown;
    private boolean multi;

    public FlatView(Context context) {
        super(context);
        pinch = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector d) {
                        zoom = Math.max(0.7f, Math.min(8, zoom * d.getScaleFactor()));
                        invalidate();
                        return true;
                    }
                });
    }

    public void show(BoxSpec s, List<Piece> list) {
        spec = s;
        pieces = list;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                multi = false;
                if (e.getEventTime() - lastDown < 300) {
                    zoom = 1;
                    panX = 0;
                    panY = 0;
                    invalidate();
                }
                lastDown = e.getEventTime();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
                multi = true;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!multi) {
                    panX += e.getX() - lastX;
                    panY += e.getY() - lastY;
                    invalidate();
                }
                break;
            default:
                break;
        }
        lastX = e.getX();
        lastY = e.getY();
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (pieces.isEmpty()) return;
        float total = 0, tall = 0;
        for (Piece p : pieces) {
            float[] b = p.bounds();
            total += b[2] - b[0] + 12;
            tall = Math.max(tall, b[3] - b[1] + 16);
        }
        // Stack pieces vertically instead if that makes better use of the view.
        float wide = 0, stack = 0;
        for (Piece p : pieces) {
            float[] b = p.bounds();
            wide = Math.max(wide, b[2] - b[0] + 12);
            stack += b[3] - b[1] + 16;
        }
        float across = Math.min(getWidth() / total, getHeight() / tall);
        float down = Math.min(getWidth() / wide, getHeight() / stack);
        boolean vertical = down > across;
        float scale = 0.96f * Math.max(across, down) * zoom;
        c.save();
        c.translate(getWidth() / 2f + panX, getHeight() / 2f + panY);
        c.scale(scale, scale);
        float cursor = vertical ? -stack / 2 : -total / 2;
        for (Piece p : pieces) {
            float[] b = p.bounds();
            float w = b[2] - b[0], h = b[3] - b[1];
            c.save();
            if (vertical) {
                c.translate(-w / 2 - b[0], cursor + 11 - b[1]);
                cursor += h + 16;
            } else {
                c.translate(cursor + 6 - b[0], -h / 2 + 3 - b[1]);
                cursor += w + 12;
            }
            for (Panel panel : p.panels) Art.decorate(c, panel, spec, paint);
            Sheets.lines(c, p, paint, 1.6f / scale, 0xFF1D140A);
            paint.reset();
            paint.setFlags(Paint.ANTI_ALIAS_FLAG | Paint.LINEAR_TEXT_FLAG);
            paint.setTextSize(100);
            paint.setColor(0xFF5B4A35);
            c.translate(b[0], b[1] - 3);
            float ts = 12f * getResources().getDisplayMetrics().density / scale / 100f;
            c.scale(ts, ts);
            c.drawText(p.name + "  " + Math.round(w) + " × " + Math.round(h) + " mm", 0, 0, paint);
            c.restore();
        }
        c.restore();
    }
}
