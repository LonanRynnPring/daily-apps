package com.dailyapps.beatgrid;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Eight finger-drumming pads (multi-touch) that flash when their drum plays. */
public class PadView extends View {
    public interface Listener {
        void onPad(int track);
    }

    private static final int COLS = 2, ROWS = 4;
    // layout: kick and snare at the bottom where thumbs rest
    private static final int[] ORDER = {7, 4, 5, 6, 2, 3, 0, 1};

    private Sequencer seq;
    private Project proj;
    private Listener listener;
    private boolean recording;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float dp;
    private final long[] pressed = new long[Project.TRACKS];

    public PadView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        text.setFakeBoldText(true);
        text.setTextAlign(Paint.Align.CENTER);
    }

    public void bind(Project p, Sequencer s) {
        proj = p;
        seq = s;
        invalidate();
    }

    public void setListener(Listener l) { listener = l; }

    public void setRecording(boolean on) {
        recording = on;
        invalidate();
    }

    private void padRect(int idx, RectF out) {
        float gap = 8 * dp;
        float w = (getWidth() - gap * (COLS + 1)) / COLS;
        float h = (getHeight() - gap * (ROWS + 1)) / ROWS;
        int col = idx % COLS, row = idx / COLS;
        float x = gap + col * (w + gap), y = gap + row * (h + gap);
        out.set(x, y, x + w, y + h);
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(0xFF15171C);
        if (proj == null) return;
        long now = System.nanoTime();
        boolean anim = false;
        for (int i = 0; i < ORDER.length; i++) {
            int t = ORDER[i];
            padRect(i, r);
            long last = Math.max(pressed[t], seq != null ? seq.uiHit[t] : 0);
            float flash = 0f;
            long dt = now - last;
            if (last != 0 && dt >= 0 && dt < 260_000_000L) {
                flash = 1f - dt / 260_000_000f;
                anim = true;
            }
            int col = Project.COLORS[t];
            boolean audible = proj.audible(t);
            fill.setColor(blend(0xFF232731, audible ? col : 0xFF555B66, 0.22f + 0.7f * flash));
            float rad = 14 * dp;
            c.drawRoundRect(r, rad, rad, fill);
            fill.setStyle(Paint.Style.STROKE);
            fill.setStrokeWidth(2 * dp);
            fill.setColor(recording ? 0xAAFF5A5F : blend(0xFF232731, col, 0.6f));
            c.drawRoundRect(r, rad, rad, fill);
            fill.setStyle(Paint.Style.FILL);
            text.setTextSize(Math.min(20 * dp, r.height() * 0.28f));
            text.setColor(audible ? Color.WHITE : 0xFF8A93A0);
            c.drawText(Project.NAMES[t], r.centerX(), r.centerY() + text.getTextSize() * 0.35f, text);
        }
        if (anim || (seq != null && seq.uiPlaying)) postInvalidateOnAnimation();
    }

    private static int blend(int a, int b, float k) {
        k = Math.max(0, Math.min(1, k));
        int ar = (a >> 16) & 0xff, ag = (a >> 8) & 0xff, ab = a & 0xff;
        int br = (b >> 16) & 0xff, bg = (b >> 8) & 0xff, bb = b & 0xff;
        return 0xFF000000 | ((int) (ar + (br - ar) * k) << 16) | ((int) (ag + (bg - ag) * k) << 8) | (int) (ab + (bb - ab) * k);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
            int pi = e.getActionIndex();
            float x = e.getX(pi), y = e.getY(pi);
            for (int i = 0; i < ORDER.length; i++) {
                padRect(i, r);
                if (r.contains(x, y)) {
                    int t = ORDER[i];
                    pressed[t] = System.nanoTime();
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    if (listener != null) listener.onPad(t);
                    invalidate();
                    break;
                }
            }
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        return true;
    }
}
