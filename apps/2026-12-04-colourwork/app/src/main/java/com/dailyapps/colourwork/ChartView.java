package com.dailyapps.colourwork;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Zoomable, pannable chart editor grid (also used read-only in Knit mode). */
class ChartView extends View {
    static final int PEN = 0, FILL = 1, LINE = 2, RECT = 3, PICK = 4;
    static final String SYMBOLS = " ×●○▲/■◆";

    interface Listener {
        void onEdited();

        void onPicked(int colour);

        void onRowTapped(int knitRow);
    }

    Chart chart;
    Listener listener;
    int tool = PEN;
    int colour = 1;
    int sym = 0; // bit 1 = mirror left/right, bit 2 = mirror top/bottom
    boolean editable = true;
    boolean showFloats = true;
    boolean trueRatio = false;
    boolean symbols = false;
    int maxFloat = 5;
    int highlightRow = -1;

    private float zoom = 1f, panX = 0f, panY = 0f;
    private float cellW, cellH, ox, oy;
    private float labelR, labelB;
    private boolean[] floatCells;
    private boolean floatsDirty = true;

    private final ArrayList<Chart> undo = new ArrayList<>();
    private final ArrayList<Chart> redo = new ArrayList<>();

    private boolean multi = false, stroking = false, strokeChanged = false;
    private Chart strokeSnap;
    private int startX, startY, lastX, lastY, endX, endY;
    private boolean havePrevMid = false;
    private float prevMidX, prevMidY;
    private final ScaleGestureDetector scaler;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    ChartView(Context c) {
        super(c);
        label.setTextAlign(Paint.Align.CENTER);
        line.setStyle(Paint.Style.STROKE);
        scaler = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                zoomAt(d.getScaleFactor(), d.getFocusX(), d.getFocusY());
                return true;
            }
        });
    }

    void setChart(Chart c) {
        chart = c;
        undo.clear();
        redo.clear();
        zoom = 1f;
        panX = panY = 0f;
        changed();
    }

    void changed() {
        floatsDirty = true;
        invalidate();
    }

    void resetView() {
        zoom = 1f;
        panX = panY = 0f;
        invalidate();
    }

    // -------------------------------------------------------------- undo/redo

    void pushUndo() {
        if (chart == null) return;
        undo.add(chart.copy());
        if (undo.size() > 50) undo.remove(0);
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
        redo.add(chart.copy());
        restore(undo.remove(undo.size() - 1));
    }

    void redo() {
        if (redo.isEmpty()) return;
        undo.add(chart.copy());
        restore(redo.remove(redo.size() - 1));
    }

    private void restore(Chart s) {
        chart.w = s.w;
        chart.h = s.h;
        chart.cells = s.cells.clone();
        chart.palette = s.palette.clone();
        if (chart.knitRow >= chart.h) chart.knitRow = chart.h - 1;
        if (colour >= chart.palette.length) colour = chart.palette.length - 1;
        changed();
        if (listener != null) listener.onEdited();
    }

    // --------------------------------------------------------------- geometry

    private void geometry() {
        float density = getResources().getDisplayMetrics().density;
        labelR = 26 * density;
        labelB = 18 * density;
        float aw = getWidth() - labelR - 6 * density;
        float ah = getHeight() - labelB - 6 * density;
        float ratio = trueRatio ? chart.gaugeSts / chart.gaugeRows : 1f;
        float base = Math.min(aw / chart.w, ah / (chart.h * ratio));
        if (base < 1) base = 1;
        cellW = base * zoom;
        cellH = cellW * ratio;
        ox = 3 * density + (aw - chart.w * cellW) / 2f + panX;
        oy = 3 * density + (ah - chart.h * cellH) / 2f + panY;
    }

    private void zoomAt(float f, float fx, float fy) {
        if (chart == null) return;
        geometry();
        float oldW = cellW, oldOx = ox, oldOy = oy;
        float nz = Math.max(0.6f, Math.min(10f, zoom * f));
        if (nz == zoom) return;
        zoom = nz;
        geometry();
        float wantOx = fx - (fx - oldOx) * (cellW / oldW);
        float wantOy = fy - (fy - oldOy) * (cellW / oldW);
        panX += wantOx - ox;
        panY += wantOy - oy;
        invalidate();
    }

    private int cellX(float px) {
        return (int) Math.floor((px - ox) / cellW);
    }

    private int cellY(float py) {
        return (int) Math.floor((py - oy) / cellH);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas cv) {
        cv.drawColor(Ui.BG);
        if (chart == null) return;
        geometry();
        if (floatsDirty) {
            floatCells = chart.longFloatCells(maxFloat);
            floatsDirty = false;
        }
        int w = chart.w, h = chart.h;
        float density = getResources().getDisplayMetrics().density;

        // preview cells for line/rect drag
        boolean[] preview = null;
        if (stroking && !multi && (tool == LINE || tool == RECT)) {
            preview = new boolean[w * h];
            for (int[] p : shapeCells()) markSym(preview, p[0], p[1]);
        }

        for (int y = 0; y < h; y++) {
            float top = oy + y * cellH;
            if (top > getHeight() || top + cellH < 0) continue;
            for (int x = 0; x < w; x++) {
                float left = ox + x * cellW;
                if (left > getWidth() || left + cellW < 0) continue;
                int ci = chart.cells[y * w + x];
                if (preview != null && preview[y * w + x]) ci = colour;
                int col = chart.palette[Math.min(ci, chart.palette.length - 1)];
                fill.setColor(col);
                cv.drawRect(left, top, left + cellW, top + cellH, fill);
                if (symbols && cellW > 11 && ci > 0) {
                    label.setColor(Ui.contrast(col));
                    label.setTextSize(Math.min(cellW, cellH) * 0.7f);
                    cv.drawText(String.valueOf(SYMBOLS.charAt(ci % SYMBOLS.length())),
                            left + cellW / 2f, top + cellH / 2f + label.getTextSize() * 0.35f, label);
                }
                if (showFloats && floatCells != null && floatCells[y * w + x]) {
                    fill.setColor(0xCCE5303F);
                    float r = Math.max(2f, Math.min(cellW, cellH) * 0.16f);
                    cv.drawCircle(left + cellW / 2f, top + cellH / 2f, r, fill);
                }
            }
        }

        // grid
        if (cellW >= 5) {
            line.setColor(0x55000000);
            line.setStrokeWidth(1f);
            for (int x = 0; x <= w; x++) {
                if (x % 5 == 0) continue;
                float px = ox + x * cellW;
                cv.drawLine(px, oy, px, oy + h * cellH, line);
            }
            for (int y = 0; y <= h; y++) {
                if ((h - y) % 5 == 0) continue;
                float py = oy + y * cellH;
                cv.drawLine(ox, py, ox + w * cellW, py, line);
            }
        }
        line.setColor(0x99000000);
        line.setStrokeWidth(2f);
        for (int x = 0; x <= w; x++) {
            if ((w - x) % 5 != 0) continue;
            float px = ox + x * cellW;
            cv.drawLine(px, oy, px, oy + h * cellH, line);
        }
        for (int y = 0; y <= h; y++) {
            if ((h - y) % 5 != 0) continue;
            float py = oy + y * cellH;
            cv.drawLine(ox, py, ox + w * cellW, py, line);
        }
        line.setColor(Ui.ACCENT);
        line.setStrokeWidth(2f * density);
        cv.drawRect(ox, oy, ox + w * cellW, oy + h * cellH, line);

        // knitting row highlight
        if (highlightRow >= 0 && highlightRow < h) {
            int hy = chart.yForKnitRow(highlightRow);
            fill.setColor(0x88000000);
            cv.drawRect(ox, oy, ox + w * cellW, oy + hy * cellH, fill);
            fill.setColor(0x55000000);
            cv.drawRect(ox, oy + (hy + 1) * cellH, ox + w * cellW, oy + h * cellH, fill);
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(3f * density);
            cv.drawRect(ox - 2, oy + hy * cellH - 2, ox + w * cellW + 2, oy + (hy + 1) * cellH + 2, line);
        }

        // symmetry axes
        if (editable && sym != 0) {
            line.setColor(0xAA4FC3F7);
            line.setStrokeWidth(1.5f * density);
            if ((sym & 1) != 0) {
                float mx = ox + w * cellW / 2f;
                cv.drawLine(mx, oy - 4 * density, mx, oy + h * cellH + 4 * density, line);
            }
            if ((sym & 2) != 0) {
                float my = oy + h * cellH / 2f;
                cv.drawLine(ox - 4 * density, my, ox + w * cellW + 4 * density, my, line);
            }
        }

        // labels: row numbers on the right, stitch numbers (right to left) underneath
        float ts = Math.max(9f * density, Math.min(12f * density, cellH * 0.8f));
        label.setTextSize(ts);
        int every = cellH >= ts * 1.1f ? 1 : (cellH * 5 >= ts * 1.1f ? 5 : 10);
        for (int y = 0; y < h; y++) {
            int r = chart.rowNumber(y);
            if (r % every != 0 && r != 1) continue;
            boolean warn = chart.rowColourCount(y) > 2;
            boolean cur = highlightRow >= 0 && chart.yForKnitRow(highlightRow) == y;
            label.setColor(cur ? 0xFFFFFFFF : (warn ? Ui.RED : Ui.DIM));
            label.setFakeBoldText(cur || warn);
            float cy = oy + y * cellH + cellH / 2f + ts * 0.35f;
            cv.drawText(String.valueOf(r), ox + w * cellW + labelR / 2f + 2 * density, cy, label);
        }
        label.setFakeBoldText(false);
        float tsx = Math.max(8f * density, Math.min(11f * density, cellW * 0.7f));
        label.setTextSize(tsx);
        label.setColor(Ui.DIM);
        int everyX = cellW >= tsx * 1.6f ? 1 : (cellW * 5 >= tsx * 1.6f ? 5 : 10);
        for (int x = 0; x < w; x++) {
            int st = w - x;
            if (st % everyX != 0 && st != 1) continue;
            cv.drawText(String.valueOf(st), ox + x * cellW + cellW / 2f, oy + h * cellH + labelB * 0.8f, label);
        }
    }

    private void markSym(boolean[] m, int x, int y) {
        int w = chart.w, h = chart.h;
        if (x < 0 || y < 0 || x >= w || y >= h) return;
        m[y * w + x] = true;
        if ((sym & 1) != 0) m[y * w + (w - 1 - x)] = true;
        if ((sym & 2) != 0) m[(h - 1 - y) * w + x] = true;
        if (sym == 3) m[(h - 1 - y) * w + (w - 1 - x)] = true;
    }

    private boolean setSym(int x, int y, int c) {
        int w = chart.w, h = chart.h;
        if (x < 0 || y < 0 || x >= w || y >= h) return false;
        boolean ch = false;
        ch |= put(x, y, c);
        if ((sym & 1) != 0) ch |= put(w - 1 - x, y, c);
        if ((sym & 2) != 0) ch |= put(x, h - 1 - y, c);
        if (sym == 3) ch |= put(w - 1 - x, h - 1 - y, c);
        return ch;
    }

    private boolean put(int x, int y, int c) {
        if (chart.get(x, y) == c) return false;
        chart.set(x, y, c);
        return true;
    }

    private List<int[]> lineCells(int x0, int y0, int x1, int y1) {
        List<int[]> out = new ArrayList<>();
        int dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        int guard = 0;
        while (guard++ < 1000) {
            out.add(new int[]{x0, y0});
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y0 += sy;
            }
        }
        return out;
    }

    private List<int[]> shapeCells() {
        if (tool == LINE) return lineCells(startX, startY, endX, endY);
        List<int[]> out = new ArrayList<>();
        int x0 = Math.min(startX, endX), x1 = Math.max(startX, endX);
        int y0 = Math.min(startY, endY), y1 = Math.max(startY, endY);
        for (int x = x0; x <= x1; x++) {
            out.add(new int[]{x, y0});
            out.add(new int[]{x, y1});
        }
        for (int y = y0; y <= y1; y++) {
            out.add(new int[]{x0, y});
            out.add(new int[]{x1, y});
        }
        return out;
    }

    private void floodFill(int sx, int sy, int c) {
        int w = chart.w, h = chart.h;
        if (sx < 0 || sy < 0 || sx >= w || sy >= h) return;
        int target = chart.get(sx, sy);
        if (target == c) return;
        boolean[] seen = new boolean[w * h];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        q.add(sy * w + sx);
        seen[sy * w + sx] = true;
        List<Integer> region = new ArrayList<>();
        while (!q.isEmpty()) {
            int i = q.poll();
            region.add(i);
            int x = i % w, y = i / w;
            int[][] nb = {{x - 1, y}, {x + 1, y}, {x, y - 1}, {x, y + 1}};
            for (int[] n : nb) {
                if (n[0] < 0 || n[1] < 0 || n[0] >= w || n[1] >= h) continue;
                int j = n[1] * w + n[0];
                if (!seen[j] && chart.cells[j] == target) {
                    seen[j] = true;
                    q.add(j);
                }
            }
        }
        for (int i : region) setSym(i % w, i / w, c);
    }

    // ------------------------------------------------------------------ touch

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (chart == null) return false;
        scaler.onTouchEvent(e);
        geometry();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                multi = false;
                havePrevMid = false;
                int x = cellX(e.getX()), y = cellY(e.getY());
                if (!editable) {
                    stroking = true;
                    startX = x;
                    startY = y;
                    break;
                }
                stroking = true;
                strokeChanged = false;
                strokeSnap = chart.copy();
                startX = endX = lastX = x;
                startY = endY = lastY = y;
                if (tool == PEN) {
                    strokeChanged |= setSym(x, y, colour);
                    if (strokeChanged) changed();
                } else {
                    invalidate();
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_DOWN:
                if (!multi) {
                    multi = true;
                    cancelStroke();
                }
                havePrevMid = false;
                break;
            case MotionEvent.ACTION_POINTER_UP:
                havePrevMid = false;
                break;
            case MotionEvent.ACTION_MOVE: {
                if (multi) {
                    if (e.getPointerCount() >= 2) {
                        float mx = (e.getX(0) + e.getX(1)) / 2f;
                        float my = (e.getY(0) + e.getY(1)) / 2f;
                        if (havePrevMid) {
                            panX += mx - prevMidX;
                            panY += my - prevMidY;
                            invalidate();
                        }
                        prevMidX = mx;
                        prevMidY = my;
                        havePrevMid = true;
                    }
                    break;
                }
                if (!stroking || !editable) break;
                int x = cellX(e.getX()), y = cellY(e.getY());
                if (tool == PEN) {
                    if (x != lastX || y != lastY) {
                        for (int[] p : lineCells(lastX, lastY, x, y)) strokeChanged |= setSym(p[0], p[1], colour);
                        lastX = x;
                        lastY = y;
                        changed();
                    }
                } else if (tool == LINE || tool == RECT) {
                    if (x != endX || y != endY) {
                        endX = Math.max(0, Math.min(chart.w - 1, x));
                        endY = Math.max(0, Math.min(chart.h - 1, y));
                        invalidate();
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP: {
                if (stroking && !multi) {
                    if (!editable) {
                        int x = cellX(e.getX()), y = cellY(e.getY());
                        if (y >= 0 && y < chart.h && x >= -1 && x <= chart.w + 2 && listener != null)
                            listener.onRowTapped(chart.h - 1 - y);
                    } else finishStroke(cellX(e.getX()), cellY(e.getY()));
                }
                stroking = false;
                multi = false;
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                cancelStroke();
                stroking = false;
                multi = false;
                break;
        }
        return true;
    }

    private void cancelStroke() {
        if (!stroking) return;
        if (editable && strokeChanged && strokeSnap != null) {
            chart.cells = strokeSnap.cells.clone();
            changed();
        }
        stroking = false;
        strokeChanged = false;
        invalidate();
    }

    private void finishStroke(int x, int y) {
        int w = chart.w, h = chart.h;
        if (tool == FILL) {
            floodFill(x, y, colour);
            strokeChanged = !java.util.Arrays.equals(strokeSnap.cells, chart.cells);
        } else if (tool == PICK) {
            if (x >= 0 && y >= 0 && x < w && y < h && listener != null) listener.onPicked(chart.get(x, y));
        } else if (tool == LINE || tool == RECT) {
            for (int[] p : shapeCells()) strokeChanged |= setSym(p[0], p[1], colour);
        }
        if (strokeChanged) {
            undo.add(strokeSnap);
            if (undo.size() > 50) undo.remove(0);
            redo.clear();
            changed();
            if (listener != null) listener.onEdited();
        } else invalidate();
        strokeChanged = false;
    }
}
