package com.dailyapps.spectropaint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;

/** The time x pitch canvas: a piano strip on the left and a glowing spectrogram you paint on. */
public class PaintView extends View {
    interface Listener {
        void onEdited();

        void onAudition(int row);
    }

    static final int T_BRUSH = 0, T_ERASE = 1, T_LINE = 2, T_BOX = 3, T_CHORD = 4;
    static final int[][] CHORDS = {{0, 4, 7, 12}, {0, 3, 7, 12}, {0, 4, 7, 10}, {0, 4, 7, 11}, {0, 5, 7},
            {0, 12, 24}, {0, 7, 12}, {0, 12, 19, 24, 28, 31, 34}};
    static final String[] CHORD_NAMES = {"Major", "Minor", "Dominant 7th", "Major 7th", "Sus4", "Octaves", "Power",
            "Harmonics"};
    static final int[] PALETTE = makePalette();

    byte[] g = new byte[Grid.ROWS * Grid.COLS];
    int version = 0;
    int tool = T_BRUSH;
    int size = 2;
    float strength = 0.8f;
    int root = 0;
    int scale = 0;
    int chord = 0;
    double dur = 8;
    Listener listener;

    private byte[] snap;
    private final ArrayList<byte[]> undo = new ArrayList<>();
    private final ArrayList<byte[]> redo = new ArrayList<>();
    private final Bitmap bmp = Bitmap.createBitmap(Grid.COLS, Grid.ROWS, Bitmap.Config.ARGB_8888);
    private final int[] px = new int[Grid.COLS * Grid.ROWS];
    private boolean dirty = true;
    private final Paint fill = new Paint();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmpPaint = new Paint();
    private final RectF dst = new RectF();
    private final Rect src = new Rect(0, 0, Grid.COLS, Grid.ROWS);
    private float density;
    private float stripW, gridW, gridH, cellW, cellH;
    private double playPos = -1;
    private int audRow = -1;
    private int curRow = -1;
    private boolean onStrip;
    private int sc, sr, lc, lr;

    public PaintView(Context ctx) {
        super(ctx);
        density = ctx.getResources().getDisplayMetrics().density;
        bmpPaint.setFilterBitmap(false);
        line.setStyle(Paint.Style.STROKE);
        text.setTextSize(10 * density);
    }

    private static int[] makePalette() {
        int[][] stops = {{40, 10, 110}, {150, 20, 150}, {240, 70, 80}, {255, 170, 30}, {255, 250, 205}};
        int[] p = new int[256];
        for (int v = 1; v < 256; v++) {
            float t = (v - 1) / 254f * (stops.length - 1);
            int i = Math.min(stops.length - 2, (int) t);
            float f = t - i;
            int r = (int) (stops[i][0] + (stops[i + 1][0] - stops[i][0]) * f);
            int gg = (int) (stops[i][1] + (stops[i + 1][1] - stops[i][1]) * f);
            int b = (int) (stops[i][2] + (stops[i + 1][2] - stops[i][2]) * f);
            p[v] = 0xFF000000 | (r << 16) | (gg << 8) | b;
        }
        return p;
    }

    // ---- state helpers -------------------------------------------------

    void setPlayPos(double p) {
        playPos = p;
        invalidate();
    }

    void setDur(double d) {
        dur = d;
        invalidate();
    }

    void touched() {
        version++;
        dirty = true;
        invalidate();
    }

    boolean isEmpty() {
        for (byte b : g) if (b != 0) return false;
        return true;
    }

    void pushUndo() {
        undo.add(g.clone());
        if (undo.size() > 30) undo.remove(0);
        redo.clear();
    }

    boolean canUndo() {
        return !undo.isEmpty();
    }

    boolean canRedo() {
        return !redo.isEmpty();
    }

    void undo() {
        if (undo.isEmpty()) return;
        redo.add(g.clone());
        g = undo.remove(undo.size() - 1);
        touched();
    }

    void redo() {
        if (redo.isEmpty()) return;
        undo.add(g.clone());
        g = redo.remove(redo.size() - 1);
        touched();
    }

    void setGrid(byte[] ng, boolean keepUndo) {
        if (keepUndo) pushUndo();
        else {
            undo.clear();
            redo.clear();
        }
        g = ng.clone();
        touched();
    }

    // ---- transforms ----------------------------------------------------

    void reverse() {
        pushUndo();
        for (int r = 0; r < Grid.ROWS; r++) {
            for (int c = 0; c < Grid.COLS / 2; c++) {
                int a = r * Grid.COLS + c, b = r * Grid.COLS + Grid.COLS - 1 - c;
                byte t = g[a];
                g[a] = g[b];
                g[b] = t;
            }
        }
        touched();
    }

    void flipPitch() {
        pushUndo();
        byte[] n = new byte[g.length];
        for (int r = 0; r < Grid.ROWS; r++) {
            System.arraycopy(g, r * Grid.COLS, n, (Grid.ROWS - 1 - r) * Grid.COLS, Grid.COLS);
        }
        g = n;
        touched();
    }

    void shiftPitch(int d) {
        pushUndo();
        byte[] n = new byte[g.length];
        for (int r = 0; r < Grid.ROWS; r++) {
            int nr = r + d;
            if (nr < 0 || nr >= Grid.ROWS) continue;
            System.arraycopy(g, r * Grid.COLS, n, nr * Grid.COLS, Grid.COLS);
        }
        g = n;
        touched();
    }

    void shiftTime(int d) {
        pushUndo();
        byte[] n = new byte[g.length];
        for (int r = 0; r < Grid.ROWS; r++) {
            for (int c = 0; c < Grid.COLS; c++) {
                int nc = ((c + d) % Grid.COLS + Grid.COLS) % Grid.COLS;
                n[r * Grid.COLS + nc] = g[r * Grid.COLS + c];
            }
        }
        g = n;
        touched();
    }

    void thicken() {
        pushUndo();
        byte[] n = g.clone();
        for (int r = 0; r < Grid.ROWS; r++) {
            for (int c = 0; c < Grid.COLS; c++) {
                int v = g[r * Grid.COLS + c] & 0xFF;
                if (v == 0) continue;
                int w = (int) (v * 0.7);
                if (r > 0 && (n[(r - 1) * Grid.COLS + c] & 0xFF) < w) n[(r - 1) * Grid.COLS + c] = (byte) w;
                if (r < Grid.ROWS - 1 && (n[(r + 1) * Grid.COLS + c] & 0xFF) < w) n[(r + 1) * Grid.COLS + c] = (byte) w;
            }
        }
        g = n;
        touched();
    }

    void echo() {
        pushUndo();
        byte[] n = g.clone();
        int step = Grid.COLS / 12;
        for (int k = 1; k <= 3; k++) {
            double f = Math.pow(0.6, k);
            for (int r = 0; r < Grid.ROWS; r++) {
                for (int c = 0; c < Grid.COLS; c++) {
                    int v = g[r * Grid.COLS + c] & 0xFF;
                    int nc = c + k * step;
                    if (v == 0 || nc >= Grid.COLS) continue;
                    int w = (int) (v * f);
                    int i = r * Grid.COLS + nc;
                    if ((n[i] & 0xFF) < w) n[i] = (byte) w;
                }
            }
        }
        g = n;
        touched();
    }

    void fadeOut() {
        pushUndo();
        for (int r = 0; r < Grid.ROWS; r++) {
            for (int c = 0; c < Grid.COLS; c++) {
                int i = r * Grid.COLS + c;
                g[i] = (byte) (int) ((g[i] & 0xFF) * (1.0 - c / (double) Grid.COLS));
            }
        }
        touched();
    }

    void clear() {
        pushUndo();
        g = new byte[g.length];
        touched();
    }

    // ---- painting ------------------------------------------------------

    private void layout() {
        int w = getWidth(), h = getHeight();
        stripW = 46 * density;
        gridW = w - stripW;
        gridH = h - 18 * density;
        cellW = gridW / Grid.COLS;
        cellH = gridH / Grid.ROWS;
    }

    private int colAt(float x) {
        int c = (int) ((x - stripW) / cellW);
        return Math.max(0, Math.min(Grid.COLS - 1, c));
    }

    private int rowAt(float y) {
        int r = Grid.ROWS - 1 - (int) (y / cellH);
        return Math.max(0, Math.min(Grid.ROWS - 1, r));
    }

    private void stamp(int c, int r, boolean erase) {
        int rr = size - 1;
        int rc = (int) Math.round((size - 1) * 1.6);
        if (!erase) r = Grid.snap(r, root, scale);
        for (int dr = -rr; dr <= rr; dr++) {
            int y = r + dr;
            if (y < 0 || y >= Grid.ROWS) continue;
            if (!erase && !Grid.inScale(y, root, scale)) continue;
            for (int dc = -rc; dc <= rc; dc++) {
                int x = c + dc;
                if (x < 0 || x >= Grid.COLS) continue;
                double a = dc / (rc + 0.5), b = dr / (rr + 0.5);
                double d2 = a * a + b * b;
                if (d2 > 1.0) continue;
                int idx = y * Grid.COLS + x;
                if (erase) {
                    g[idx] = 0;
                } else {
                    int v = (int) (255 * strength * (1 - 0.35 * d2));
                    if (v < 1) v = 1;
                    if ((g[idx] & 0xFF) < v) g[idx] = (byte) v;
                }
            }
        }
    }

    private void stampLine(int c0, int r0, int c1, int r1, boolean erase) {
        int steps = Math.max(Math.abs(c1 - c0), Math.abs(r1 - r0));
        if (steps == 0) {
            stamp(c0, r0, erase);
            return;
        }
        for (int i = 0; i <= steps; i++) {
            int c = c0 + Math.round((c1 - c0) * i / (float) steps);
            int r = r0 + Math.round((r1 - r0) * i / (float) steps);
            stamp(c, r, erase);
        }
    }

    private void box(int c0, int r0, int c1, int r1) {
        int ca = Math.min(c0, c1), cb = Math.max(c0, c1);
        int ra = Math.min(r0, r1), rb = Math.max(r0, r1);
        int v = Math.max(1, (int) (255 * strength));
        for (int r = ra; r <= rb; r++) {
            if (!Grid.inScale(r, root, scale)) continue;
            for (int c = ca; c <= cb; c++) {
                int i = r * Grid.COLS + c;
                if ((g[i] & 0xFF) < v) g[i] = (byte) v;
            }
        }
    }

    private void chordBars(int c0, int r0, int c1) {
        int ca = Math.min(c0, c1), cb = Math.max(c0, c1);
        int base = Grid.snap(r0, root, scale);
        int[] iv = CHORDS[chord];
        for (int k = 0; k < iv.length; k++) {
            int row = base + iv[k];
            if (row < 0 || row >= Grid.ROWS) continue;
            int v = Math.max(1, (int) (255 * strength / (1 + 0.2 * k)));
            for (int c = ca; c <= cb; c++) {
                int i = row * Grid.COLS + c;
                if ((g[i] & 0xFF) < v) g[i] = (byte) v;
            }
        }
    }

    private void drag(int c, int r) {
        switch (tool) {
            case T_BRUSH:
                stampLine(lc, lr, c, r, false);
                break;
            case T_ERASE:
                stampLine(lc, lr, c, r, true);
                break;
            case T_LINE:
                System.arraycopy(snap, 0, g, 0, g.length);
                stampLine(sc, sr, c, r, false);
                break;
            case T_BOX:
                System.arraycopy(snap, 0, g, 0, g.length);
                box(sc, sr, c, r);
                break;
            default:
                System.arraycopy(snap, 0, g, 0, g.length);
                chordBars(sc, sr, c);
                break;
        }
        lc = c;
        lr = r;
        curRow = r;
        version++;
        dirty = true;
        invalidate();
    }

    private void setAud(int r) {
        if (r == audRow) return;
        audRow = r;
        if (listener != null) listener.onAudition(r);
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        layout();
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                if (x < stripW) {
                    onStrip = true;
                    setAud(rowAt(y));
                    return true;
                }
                onStrip = false;
                pushUndo();
                sc = colAt(x);
                sr = rowAt(y);
                lc = sc;
                lr = sr;
                if (tool == T_LINE || tool == T_BOX || tool == T_CHORD) snap = g.clone();
                drag(sc, sr);
                if (tool != T_ERASE && listener != null) listener.onAudition(Grid.snap(sr, root, scale));
                return true;
            case MotionEvent.ACTION_MOVE:
                if (onStrip) setAud(rowAt(y));
                else drag(colAt(x), rowAt(y));
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (onStrip) {
                    audRow = -1;
                    invalidate();
                } else {
                    snap = null;
                    curRow = -1;
                    invalidate();
                    if (listener != null) listener.onEdited();
                }
                return true;
            default:
                return true;
        }
    }

    @Override
    protected void onDraw(Canvas cv) {
        layout();
        int w = getWidth();
        cv.drawColor(0xFF0B0814);
        // row shading (scale)
        for (int r = 0; r < Grid.ROWS; r++) {
            float top = (Grid.ROWS - 1 - r) * cellH;
            int col = 0;
            if (scale != 0) {
                if (!Grid.inScale(r, root, scale)) col = 0xFF06040C;
                else if (Grid.pc(r) == root) col = 0xFF20184A;
                else col = 0xFF110C20;
            } else if (Grid.pc(r) == 0) {
                col = 0xFF150F28;
            }
            if (col != 0) {
                fill.setColor(col);
                cv.drawRect(stripW, top, w, top + cellH, fill);
            }
        }
        // octave lines and second lines
        line.setStrokeWidth(1f);
        line.setColor(0x33FFFFFF);
        for (int r = 0; r < Grid.ROWS; r++) {
            if (Grid.pc(r) == 0) {
                float yy = (Grid.ROWS - r) * cellH;
                cv.drawLine(stripW, yy, w, yy, line);
            }
        }
        line.setColor(0x1CFFFFFF);
        text.setColor(0x99FFFFFF);
        text.setTextSize(9 * density);
        for (int s = 0; s <= dur; s++) {
            float xx = stripW + (float) (s / dur) * gridW;
            if (s > 0) cv.drawLine(xx, 0, xx, gridH, line);
            String lab = s + "s";
            cv.drawText(lab, Math.min(xx + 2 * density, w - text.measureText(lab) - 2), gridH + 13 * density, text);
        }
        if (dirty) {
            for (int r = 0; r < Grid.ROWS; r++) {
                int y = Grid.ROWS - 1 - r;
                for (int c = 0; c < Grid.COLS; c++) {
                    px[y * Grid.COLS + c] = PALETTE[g[r * Grid.COLS + c] & 0xFF];
                }
            }
            bmp.setPixels(px, 0, Grid.COLS, 0, 0, Grid.COLS, Grid.ROWS);
            dirty = false;
        }
        dst.set(stripW, 0, w, gridH);
        cv.drawBitmap(bmp, src, dst, bmpPaint);
        // playhead
        if (playPos >= 0) {
            float xx = stripW + (float) playPos * gridW;
            line.setColor(0x55FFFFFF);
            line.setStrokeWidth(7f);
            cv.drawLine(xx, 0, xx, gridH, line);
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(2f);
            cv.drawLine(xx, 0, xx, gridH, line);
        }
        // piano strip
        for (int r = 0; r < Grid.ROWS; r++) {
            float top = (Grid.ROWS - 1 - r) * cellH;
            int pc = Grid.pc(r);
            boolean black = pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10;
            int col = black ? 0xFF2A2140 : 0xFFE9E4F5;
            if (r == audRow) col = 0xFFFFB02E;
            else if (r == curRow) col = 0xFFB39DFF;
            fill.setColor(col);
            cv.drawRect(0, top, stripW - 1, top + cellH - 0.5f, fill);
            if (pc == 0) {
                text.setColor(0xFF2A2140);
                text.setTextSize(9 * density);
                cv.drawText(Grid.noteName(r), 4 * density, top + cellH - 1, text);
            }
        }
        // note readout while painting
        if (curRow >= 0 || audRow >= 0) {
            int rr = curRow >= 0 ? curRow : audRow;
            String lab = Grid.noteName(rr) + "  " + Math.round(Grid.freq(rr)) + " Hz";
            text.setTextSize(13 * density);
            float tw = text.measureText(lab);
            fill.setColor(0xCC000000);
            cv.drawRect(stripW + 6 * density, 6 * density, stripW + 18 * density + tw, 28 * density, fill);
            text.setColor(0xFFFFFFFF);
            cv.drawText(lab, stripW + 12 * density, 22 * density, text);
        }
    }
}
