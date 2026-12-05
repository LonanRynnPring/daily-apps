package com.dailyapps.beatgrid;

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

/** Piano-roll editor for the bass line: rows are scale degrees, columns are steps. */
public class BassView extends View {
    public interface Listener {
        void onBassChanged();
    }

    public static final int TOOL_NOTE = 0, TOOL_ACCENT = 1, TOOL_SLIDE = 2;

    private Project proj;
    private Sequencer seq;
    private int pattern = 0;
    private int tool = TOOL_NOTE;
    private Listener listener;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float dp;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int downStep = -1, downDeg = -1, lastStep = -1;
    private boolean painting = false, erasing = false, longFired = false;
    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (downStep < 0) return;
            longFired = true;
            int[] b = proj.bass[pattern];
            if ((b[downStep] & Project.B_ON) != 0) {
                b[downStep] ^= Project.B_ACC;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                changed();
            }
        }
    };

    public BassView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        text.setFakeBoldText(true);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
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

    public void setTool(int t) {
        tool = t;
        invalidate();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    private float labelW() { return 46 * dp; }

    private float flagH() { return 22 * dp; }

    private float top() { return 4 * dp; }

    private float cellW() { return (getWidth() - labelW() - 4 * dp) / Project.STEPS; }

    private float cellH() { return (getHeight() - top() - flagH() - 4 * dp) / Project.BASS_ROWS; }

    private float rowY(int deg) { return top() + (Project.BASS_ROWS - 1 - deg) * cellH(); }

    @Override
    protected void onDraw(Canvas c) {
        if (proj == null) return;
        c.drawColor(0xFF15171C);
        float lw = labelW(), cw = cellW(), ch = cellH();
        float gap = Math.max(1f * dp, Math.min(cw, ch) * 0.08f);
        int len = proj.length[pattern];
        boolean showHead = seq != null && seq.uiPlaying && seq.uiPattern == pattern;
        int head = showHead ? seq.uiStep : -1;
        int n = Project.SCALES[proj.bassScale].length;
        int[] b = proj.bass[pattern];

        // rows
        for (int d = 0; d < Project.BASS_ROWS; d++) {
            float y = rowY(d);
            boolean root = d % n == 0;
            r.set(2 * dp, y + gap / 2, lw - 4 * dp, y + ch - gap / 2);
            fill.setColor(root ? 0xFF1E4A52 : 0xFF22262E);
            c.drawRoundRect(r, 4 * dp, 4 * dp, fill);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(Math.min(11 * dp, ch * 0.6f));
            text.setColor(root ? Project.BASS_COLOR : 0xFF9AA3B0);
            c.drawText(Project.midiName(proj.bassMidi(d)), r.centerX(), r.centerY() + text.getTextSize() * 0.35f, text);
            for (int s = 0; s < Project.STEPS; s++) {
                float x = lw + s * cw;
                r.set(x + gap / 2, y + gap / 2, x + cw - gap / 2, y + ch - gap / 2);
                int group = (s / 4) % 2;
                int base = root ? (group == 0 ? 0xFF223238 : 0xFF283A40) : (group == 0 ? 0xFF22262E : 0xFF2A2F39);
                if (s >= len) base = blend(0xFF15171C, base, 0.3f);
                if (s == head) base = blend(base, 0xFFFFFFFF, 0.1f);
                fill.setColor(base);
                c.drawRect(r, fill);
            }
        }

        // slide lines, then notes
        line.setStrokeWidth(Math.max(2 * dp, ch * 0.18f));
        for (int s = 1; s < Project.STEPS; s++) {
            int v = b[s], pv = b[s - 1];
            if ((v & Project.B_ON) == 0 || (v & Project.B_SLIDE) == 0 || (pv & Project.B_ON) == 0) continue;
            float x0 = lw + (s - 1) * cw + cw * 0.75f, x1 = lw + s * cw + cw * 0.25f;
            float y0 = rowY(pv & Project.B_DEG) + ch / 2, y1 = rowY(v & Project.B_DEG) + ch / 2;
            line.setColor(s < len ? 0xCCFFFFFF : 0x44FFFFFF);
            c.drawLine(x0, y0, x1, y1, line);
        }
        for (int s = 0; s < Project.STEPS; s++) {
            int v = b[s];
            if ((v & Project.B_ON) == 0) continue;
            int d = v & Project.B_DEG;
            float x = lw + s * cw, y = rowY(d);
            r.set(x + gap / 2, y + gap / 2, x + cw - gap / 2, y + ch - gap / 2);
            boolean acc = (v & Project.B_ACC) != 0;
            int col = acc ? Project.BASS_COLOR : blend(0xFF22262E, Project.BASS_COLOR, 0.7f);
            if (proj.bassMute) col = 0xFF6B7380;
            if (s >= len) col = blend(0xFF15171C, col, 0.35f);
            if (s == head) col = blend(col, 0xFFFFFFFF, 0.45f);
            fill.setColor(col);
            c.drawRoundRect(r, 3 * dp, 3 * dp, fill);
            if (acc && s < len) {
                fill.setColor(0xDDFFFFFF);
                float pad = r.width() * 0.22f;
                c.drawRect(r.left + pad, r.top + 1.5f * dp, r.right - pad, r.top + Math.min(4 * dp, r.height() * 0.3f), fill);
            }
        }

        // accent / slide flag strip
        float fy = top() + Project.BASS_ROWS * ch + 4 * dp;
        text.setTextSize(9 * dp);
        text.setTextAlign(Paint.Align.CENTER);
        fill.setColor(0xFF1C1F26);
        r.set(2 * dp, fy, lw - 4 * dp, fy + flagH() - 2 * dp);
        c.drawRoundRect(r, 4 * dp, 4 * dp, fill);
        text.setColor(0xFF9AA3B0);
        c.drawText(tool == TOOL_SLIDE ? "SLIDE" : (tool == TOOL_ACCENT ? "ACCENT" : "A / S"), r.centerX(), r.centerY() + 3 * dp, text);
        for (int s = 0; s < Project.STEPS; s++) {
            int v = b[s];
            float x = lw + s * cw;
            r.set(x + gap / 2, fy, x + cw - gap / 2, fy + flagH() - 2 * dp);
            boolean on = (v & Project.B_ON) != 0;
            fill.setColor(s == head ? 0xFF3A3F4A : 0xFF1C1F26);
            c.drawRoundRect(r, 3 * dp, 3 * dp, fill);
            if (!on) continue;
            boolean acc = (v & Project.B_ACC) != 0, sl = (v & Project.B_SLIDE) != 0;
            String label = (acc ? "A" : "") + (sl ? "S" : "");
            if (label.isEmpty()) label = "·";
            text.setColor(acc || sl ? Project.BASS_COLOR : 0xFF6B7380);
            c.drawText(label, r.centerX(), r.centerY() + 3 * dp, text);
        }

        if (len < Project.STEPS) {
            fill.setColor(0xFFFFFFFF);
            float x = lw + len * cw;
            c.drawRect(x - 1 * dp, top(), x + 1 * dp, fy + flagH(), fill);
        }
        if (seq != null && seq.uiPlaying) postInvalidateOnAnimation();
    }

    private static int blend(int a, int b, float k) {
        k = Math.max(0, Math.min(1, k));
        int ar = (a >> 16) & 0xff, ag = (a >> 8) & 0xff, ab = a & 0xff;
        int br = (b >> 16) & 0xff, bg = (b >> 8) & 0xff, bb = b & 0xff;
        return 0xFF000000 | ((int) (ar + (br - ar) * k) << 16) | ((int) (ag + (bg - ag) * k) << 8) | (int) (ab + (bb - ab) * k);
    }

    private int stepAt(float x) {
        if (x < labelW()) return -1;
        int s = (int) ((x - labelW()) / cellW());
        if (s < 0) return -1;
        return Math.min(Project.STEPS - 1, s);
    }

    private int degAt(float y) {
        float rel = y - top();
        if (rel < 0) return Project.BASS_ROWS - 1;
        int row = (int) (rel / cellH());
        if (row >= Project.BASS_ROWS) return -2; // flag strip
        return Project.BASS_ROWS - 1 - row;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (proj == null) return false;
        float x = e.getX(), y = e.getY();
        int[] b = proj.bass[pattern];
        int len = proj.length[pattern];
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                int s = stepAt(x);
                int d = degAt(y);
                longFired = false;
                painting = false;
                if (s < 0) {
                    if (d >= 0 && seq != null) seq.triggerBass(d);
                    downStep = -1;
                    return true;
                }
                if (s >= len) { downStep = -1; return false; }
                downStep = s;
                downDeg = d;
                lastStep = s;
                getParent().requestDisallowInterceptTouchEvent(true);
                if (d == -2 || tool != TOOL_NOTE) {
                    toggleFlag(s, d == -2 && tool == TOOL_NOTE ? -1 : tool);
                    downStep = -1;
                    return true;
                }
                int v = b[s];
                erasing = (v & Project.B_ON) != 0 && (v & Project.B_DEG) == d;
                handler.postDelayed(longPress, 450);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (downStep < 0 || longFired) return true;
                int s = stepAt(x);
                if (s < 0 || s == lastStep) return true;
                handler.removeCallbacks(longPress);
                if (!painting) {
                    painting = true;
                    apply(downStep, downDeg);
                }
                lastStep = s;
                apply(s, downDeg);
                return true;
            }
            case MotionEvent.ACTION_UP: {
                handler.removeCallbacks(longPress);
                if (downStep >= 0 && !longFired && !painting) apply(downStep, downDeg);
                downStep = -1;
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPress);
                downStep = -1;
                return true;
        }
        return super.onTouchEvent(e);
    }

    /** Places (or, when the gesture started on an existing note, removes) a note. */
    private void apply(int s, int d) {
        if (s < 0 || s >= proj.length[pattern] || d < 0) return;
        int[] b = proj.bass[pattern];
        int v = b[s];
        if (erasing) {
            if ((v & Project.B_ON) == 0) return;
            b[s] = 0;
        } else {
            if ((v & Project.B_ON) != 0 && (v & Project.B_DEG) == d) return;
            int keep = (v & Project.B_ON) != 0 ? (v & (Project.B_ACC | Project.B_SLIDE)) : 0;
            b[s] = d | Project.B_ON | keep;
            if (seq != null && !seq.uiPlaying) seq.triggerBass(d);
        }
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        changed();
    }

    /** which: TOOL_ACCENT, TOOL_SLIDE, or -1 to cycle none → accent → slide → both. */
    private void toggleFlag(int s, int which) {
        int[] b = proj.bass[pattern];
        int v = b[s];
        if ((v & Project.B_ON) == 0) return;
        if (which == TOOL_ACCENT) v ^= Project.B_ACC;
        else if (which == TOOL_SLIDE) v ^= Project.B_SLIDE;
        else {
            boolean a = (v & Project.B_ACC) != 0, sl = (v & Project.B_SLIDE) != 0;
            int state = (a ? 1 : 0) + (sl ? 2 : 0);
            state = (state + 1) % 4;
            v &= ~(Project.B_ACC | Project.B_SLIDE);
            if ((state & 1) != 0) v |= Project.B_ACC;
            if ((state & 2) != 0) v |= Project.B_SLIDE;
        }
        b[s] = v;
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        changed();
    }

    private void changed() {
        invalidate();
        if (listener != null) listener.onBassChanged();
    }
}
