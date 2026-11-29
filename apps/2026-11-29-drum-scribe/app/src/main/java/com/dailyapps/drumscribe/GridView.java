package com.dailyapps.drumscribe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** The 8 x 16 step grid with track labels, velocity shading and a live playhead. */
public class GridView extends View {
    public interface Listener {
        void onGridChanged();
        void onTrackTap(int track);
        void onTrackLongPress(int track);
    }

    private Project proj;
    private Sequencer seq;
    private int pattern = 0;
    private Listener listener;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float dp;
    private final Handler handler = new Handler(Looper.getMainLooper());

    // touch state
    private int downTrack = -1, downStep = -1;
    private boolean downOnLabel = false;
    private boolean dragging = false;
    private boolean longFired = false;
    private int paintValue = 0;
    private int lastTrack = -1, lastStep = -1;
    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            longFired = true;
            if (downOnLabel) {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                if (listener != null) listener.onTrackLongPress(downTrack);
            } else if (downTrack >= 0 && downStep >= 0) {
                byte[] row = proj.steps[pattern][downTrack];
                int v = row[downStep];
                int nv = v == 0 ? 3 : (v == 3 ? 1 : v + 1);
                row[downStep] = (byte) nv;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                if (seq != null) seq.trigger(downTrack);
                changed();
            }
        }
    };

    public GridView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        text.setTextSize(12 * dp);
        text.setFakeBoldText(true);
    }

    public void bind(Project p, Sequencer s) {
        proj = p;
        seq = s;
        invalidate();
    }

    public void setPattern(int p) {
        pattern = p;
        invalidate();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    private float labelW() {
        return 70 * dp;
    }

    private float cellW() {
        return (getWidth() - labelW() - 4 * dp) / Project.STEPS;
    }

    private float cellH() {
        return (getHeight() - 18 * dp) / Project.TRACKS;
    }

    private float top() {
        return 18 * dp;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (proj == null) return;
        c.drawColor(0xFF15171C);
        float lw = labelW(), cw = cellW(), ch = cellH(), top = top();
        float gap = Math.max(1.5f * dp, cw * 0.1f);
        int len = proj.length[pattern];
        boolean showHead = seq != null && seq.uiPlaying && seq.uiPattern == pattern;
        int head = showHead ? seq.uiStep : -1;
        long now = System.nanoTime();

        // step numbers
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(10 * dp);
        for (int s = 0; s < Project.STEPS; s++) {
            float cx = lw + s * cw + cw / 2;
            boolean beat = s % 4 == 0;
            text.setColor(s == head ? Color.WHITE : (s >= len ? 0xFF3A3F4A : (beat ? 0xFFB8C0CC : 0xFF6B7380)));
            c.drawText(beat ? String.valueOf(s / 4 + 1) : "·", cx, 13 * dp, text);
        }

        for (int t = 0; t < Project.TRACKS; t++) {
            float y = top + t * ch;
            int col = Project.COLORS[t];
            boolean audible = proj.audible(t);
            // label with hit flash
            float flash = 0f;
            if (seq != null) {
                long dt = now - seq.uiHit[t];
                if (dt >= 0 && dt < 220_000_000L) flash = 1f - dt / 220_000_000f;
            }
            r.set(2 * dp, y + gap / 2, lw - 4 * dp, y + ch - gap / 2);
            fill.setColor(blend(0xFF22262E, col, 0.18f + 0.55f * flash * (audible ? 1 : 0)));
            c.drawRoundRect(r, 6 * dp, 6 * dp, fill);
            fill.setColor(audible ? col : 0xFF555B66);
            c.drawRect(r.left, r.top + 4 * dp, r.left + 3 * dp, r.bottom - 4 * dp, fill);
            text.setTextAlign(Paint.Align.LEFT);
            text.setTextSize(11 * dp);
            text.setColor(audible ? Color.WHITE : 0xFF6B7380);
            text.setStrikeThruText(proj.mute[t]);
            c.drawText(Project.NAMES[t], r.left + 8 * dp, r.centerY() + 4 * dp, text);
            text.setStrikeThruText(false);
            if (proj.solo[t]) {
                text.setTextSize(9 * dp);
                text.setColor(0xFFFFE066);
                c.drawText("SOLO", r.left + 8 * dp, r.bottom - 3 * dp, text);
            }

            byte[] row = proj.steps[pattern][t];
            for (int s = 0; s < Project.STEPS; s++) {
                float x = lw + s * cw;
                r.set(x + gap / 2, y + gap / 2, x + cw - gap / 2, y + ch - gap / 2);
                int group = (s / 4) % 2;
                int base = group == 0 ? 0xFF262A33 : 0xFF2F3440;
                int v = row[s];
                int colr;
                if (v == 0) colr = base;
                else colr = blend(base, audible ? col : 0xFF7A808A, v == 1 ? 0.42f : (v == 2 ? 0.78f : 1f));
                if (s >= len) colr = blend(0xFF15171C, colr, 0.3f);
                fill.setColor(colr);
                c.drawRoundRect(r, 4 * dp, 4 * dp, fill);
                if (v == 3 && s < len) {
                    fill.setColor(0xCCFFFFFF);
                    float pad = r.width() * 0.22f;
                    c.drawRoundRect(r.left + pad, r.top + 3 * dp, r.right - pad, r.top + 6 * dp, 2 * dp, 2 * dp, fill);
                }
                if (s == head) {
                    fill.setColor(v > 0 ? 0x66FFFFFF : 0x22FFFFFF);
                    c.drawRoundRect(r, 4 * dp, 4 * dp, fill);
                }
            }
        }
        if (len < Project.STEPS) {
            fill.setColor(0xFFFFFFFF);
            float x = lw + len * cw;
            c.drawRect(x - 1 * dp, top, x + 1 * dp, top + Project.TRACKS * ch, fill);
        }
        if (seq != null && seq.uiPlaying) postInvalidateOnAnimation();
        else if (seq != null) {
            // keep label flashes from previews animating briefly
            boolean any = false;
            for (int t = 0; t < Project.TRACKS; t++) if (now - seq.uiHit[t] < 220_000_000L) any = true;
            if (any) postInvalidateOnAnimation();
        }
    }

    private static int blend(int a, int b, float k) {
        k = Math.max(0, Math.min(1, k));
        int ar = (a >> 16) & 0xff, ag = (a >> 8) & 0xff, ab = a & 0xff;
        int br = (b >> 16) & 0xff, bg = (b >> 8) & 0xff, bb = b & 0xff;
        return 0xFF000000 | ((int) (ar + (br - ar) * k) << 16) | ((int) (ag + (bg - ag) * k) << 8) | (int) (ab + (bb - ab) * k);
    }

    private int trackAt(float y) {
        int t = (int) ((y - top()) / cellH());
        if (y < top() || t < 0 || t >= Project.TRACKS) return -1;
        return t;
    }

    private int stepAt(float x) {
        if (x < labelW()) return -1;
        int s = (int) ((x - labelW()) / cellW());
        if (s < 0) return -1;
        if (s >= Project.STEPS) s = Project.STEPS - 1;
        return s;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (proj == null) return false;
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                downTrack = trackAt(y);
                downOnLabel = x < labelW();
                downStep = downOnLabel ? -1 : stepAt(x);
                dragging = false;
                longFired = false;
                if (downTrack < 0) return false;
                if (!downOnLabel && (downStep < 0 || downStep >= proj.length[pattern])) return false;
                lastTrack = downTrack;
                lastStep = downStep;
                if (!downOnLabel) paintValue = proj.steps[pattern][downTrack][downStep] == 0 ? 2 : 0;
                handler.postDelayed(longPress, 450);
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (downTrack < 0 || longFired) return true;
                if (downOnLabel) {
                    if (trackAt(y) != downTrack || x > labelW() + 20 * dp) handler.removeCallbacks(longPress);
                    return true;
                }
                int t = trackAt(y);
                int s = stepAt(x);
                if (t < 0 || s < 0) return true;
                if (t != lastTrack || s != lastStep) {
                    handler.removeCallbacks(longPress);
                    if (!dragging) {
                        dragging = true;
                        setCell(downTrack, downStep, paintValue);
                    }
                    setCell(t, s, paintValue);
                    lastTrack = t;
                    lastStep = s;
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                handler.removeCallbacks(longPress);
                if (downTrack < 0 || longFired) {
                    downTrack = -1;
                    return true;
                }
                if (downOnLabel) {
                    if (listener != null) listener.onTrackTap(downTrack);
                    invalidate();
                } else if (!dragging) {
                    setCell(downTrack, downStep, paintValue);
                }
                downTrack = -1;
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPress);
                downTrack = -1;
                return true;
        }
        return super.onTouchEvent(e);
    }

    private void setCell(int t, int s, int v) {
        if (s < 0 || s >= proj.length[pattern]) return;
        byte[] row = proj.steps[pattern][t];
        if (row[s] == v || (v > 0 && row[s] > 0)) return;
        row[s] = (byte) v;
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (v > 0 && seq != null && !seq.uiPlaying) seq.trigger(t);
        changed();
    }

    private void changed() {
        invalidate();
        if (listener != null) listener.onGridChanged();
    }
}
