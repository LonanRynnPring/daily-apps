package com.dailyapps.sandfall;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.SparseArray;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayDeque;
import java.util.Random;

import static com.dailyapps.sandfall.E.*;

/** Renders the simulation and turns touches into painting and tools. */
final class SimView extends View {
    interface Listener {
        void onPicked(int element);

        void onReady();
    }

    static final int[] BRUSHES = {1, 2, 3, 5, 8, 12};
    static final float[] SPEEDS = {0.5f, 1f, 2f, 3f};
    static final String[] SPEED_NAMES = {"½×", "1×", "2×", "3×"};
    static final String[] ARROWS = {"↓", "↘", "→", "↗", "↑", "↖", "←", "↙"};

    Sim sim;
    int tool = SAND;
    int brushIdx = 2;
    int speedIdx = 1;
    boolean paused = false;
    boolean tilt = false;
    int stepOnce = 0;
    Listener listener;

    private final int cell;
    private int[] pixels;
    private Bitmap bmp;
    private final Rect src = new Rect(), dst = new Rect();
    private final Paint paint = new Paint();
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();
    private final SparseArray<float[]> pointers = new SparseArray<>(); // id -> {x, y, lastX, lastY} in cells
    private final ArrayDeque<byte[][]> undo = new ArrayDeque<>();
    private float stepAcc = 0;
    private int count = 0;
    private long lastBuzz = 0;
    private final int[][] pal = new int[COUNT][4];
    private final int[] lavaPal = new int[8];
    private final float dens;

    SimView(Context c) {
        super(c);
        dens = c.getResources().getDisplayMetrics().density;
        cell = Math.max(3, Math.round(dens * 3.0f));
        paint.setFilterBitmap(false);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(1.5f * dens);
        text.setTextSize(12 * dens);
        text.setColor(0xFFE0E0F0);
        textBg.setColor(0x88000000);
        for (int t = 0; t < COUNT; t++) {
            for (int v = 0; v < 4; v++) pal[t][v] = vary(BASE[t], (v - 1.5f) * 0.06f);
        }
        for (int k = 0; k < 8; k++) {
            float f = (float) (0.5 + 0.5 * Math.sin(k / 8.0 * Math.PI * 2));
            lavaPal[k] = mix(0xFFE03A00, 0xFFFFB030, f);
        }
    }

    static int vary(int c, float amt) {
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        r = clamp((int) (r + 255 * amt));
        g = clamp((int) (g + 255 * amt));
        b = clamp((int) (b + 255 * amt));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static int mix(int a, int b, float f) {
        int r = (int) (((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f);
        int g = (int) (((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f);
        int bl = (int) ((a & 255) * (1 - f) + (b & 255) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    static int clamp(int v) {
        return v < 0 ? 0 : Math.min(255, v);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        int nw = Math.max(10, w / cell), nh = Math.max(10, h / cell);
        if (sim != null && sim.gw == nw && sim.gh == nh) return;
        Sim old = sim;
        sim = new Sim(nw, nh);
        if (old != null) {
            sim.gdir = old.gdir;
            // carry the world across a resize
            try {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                old.write(new java.io.DataOutputStream(bo));
                sim.read(new java.io.DataInputStream(new java.io.ByteArrayInputStream(bo.toByteArray())));
            } catch (java.io.IOException ignored) {
            }
        }
        pixels = new int[nw * nh];
        bmp = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
        undo.clear();
        if (old == null && listener != null) listener.onReady();
    }

    int brush() {
        return BRUSHES[brushIdx];
    }

    void pushUndo() {
        if (sim == null) return;
        undo.addLast(sim.snapshot());
        while (undo.size() > 15) undo.removeFirst();
    }

    boolean undo() {
        if (sim == null || undo.isEmpty()) return false;
        sim.restore(undo.removeLast());
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (sim == null) return true;
        int a = e.getActionMasked();
        int idx = e.getActionIndex();
        switch (a) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (a == MotionEvent.ACTION_DOWN && tool != T_PICK && tool != T_PUSH) pushUndo();
                float x = e.getX(idx) / cell, y = e.getY(idx) / cell;
                pointers.put(e.getPointerId(idx), new float[]{x, y, x, y});
                if (tool == T_PICK) {
                    int t = sim.type((int) x, (int) y);
                    if (sim.in((int) x, (int) y) && t != EMPTY) {
                        if (t == FLOWER) t = SEED;
                        if (listener != null) listener.onPicked(t);
                    }
                } else if (tool == T_BOOM) {
                    sim.explode((int) x, (int) y, 4 + brush() * 2);
                } else {
                    paintAt((int) x, (int) y);
                }
                break;
            }
            case MotionEvent.ACTION_MOVE:
                for (int p = 0; p < e.getPointerCount(); p++) {
                    float[] st = pointers.get(e.getPointerId(p));
                    if (st == null) continue;
                    float x = e.getX(p) / cell, y = e.getY(p) / cell;
                    if (tool == T_PUSH) {
                        sim.push((int) x, (int) y, brush() + 2, x - st[0], y - st[1]);
                    } else if (tool != T_PICK && tool != T_BOOM) {
                        line(st[0], st[1], x, y);
                    }
                    st[0] = x;
                    st[1] = y;
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
                pointers.remove(e.getPointerId(idx));
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                pointers.clear();
                break;
        }
        return true;
    }

    private void line(float x0, float y0, float x1, float y1) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        float stepLen = Math.max(1f, brush() * 0.6f);
        int n = Math.max(1, (int) (len / stepLen));
        for (int k = 1; k <= n; k++) {
            float f = k / (float) n;
            paintAt((int) (x0 + dx * f), (int) (y0 + dy * f));
        }
    }

    private void paintAt(int cx, int cy) {
        int r = brush();
        int t = tool;
        boolean solid = t < COUNT && (KIND[t] == K_SOLID) || t == T_ERASE;
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                if (dx * dx + dy * dy > r * r + r) continue;
                int x = cx + dx, y = cy + dy;
                if (!sim.in(x, y)) continue;
                int i = y * sim.gw + x;
                int cur = sim.grid[i];
                if (t == T_ERASE) {
                    sim.grid[i] = EMPTY;
                    continue;
                }
                if (t == T_HEAT) {
                    if (rnd.nextInt(3) == 0) sim.heat(i);
                    continue;
                }
                if (t == T_COOL) {
                    if (rnd.nextInt(3) == 0) sim.cool(i);
                    continue;
                }
                if (t == T_PUSH || t == T_BOOM || t == T_PICK) continue;
                if (t == ELEC) {
                    if (cur == METAL) sim.electrify(i);
                    else if (cur == EMPTY && rnd.nextInt(8) == 0) sim.set(i, ELEC);
                    else if (BURN[cur] > 0 && rnd.nextInt(4) == 0) sim.ignite(i);
                    continue;
                }
                if (t == FIRE) {
                    if (BURN[cur] > 0) sim.ignite(i);
                    else if (cur == EMPTY && rnd.nextInt(3) == 0) sim.set(i, FIRE);
                    continue;
                }
                boolean free = cur == EMPTY || KIND[cur] == K_GAS && t != cur;
                if (!free) continue;
                if (!solid && rnd.nextInt(KIND[t] == K_GAS ? 2 : 3) != 0) continue;
                sim.set(i, t);
            }
        }
    }

    int color(int t, int i) {
        int v = sim.shade[i] & 3;
        switch (t) {
            case EMPTY: return 0xFF101018;
            case FIRE: {
                int l = sim.life[i] + rnd.nextInt(8) - 4;
                return l > 28 ? 0xFFFFE680 : l > 16 ? 0xFFFFB02A : l > 8 ? 0xFFFF6A1A : 0xFFC8320E;
            }
            case LAVA: return lavaPal[((sim.shade[i] & 255) / 32 + sim.frame / 4) & 7];
            case ELEC: return rnd.nextBoolean() ? 0xFFFFFFFF : 0xFF8FE3FF;
            case METAL: return sim.life[i] > 0 ? mix(pal[METAL][v], 0xFF9FD8FF, sim.life[i] / 10f) : pal[METAL][v];
            case WATER: return pal[WATER][((sim.shade[i] & 255) + sim.frame / 8) & 3];
            case SALTWATER: return pal[SALTWATER][((sim.shade[i] & 255) + sim.frame / 8) & 3];
            case ACID: return pal[ACID][((sim.shade[i] & 255) + sim.frame / 5) & 3];
            case SMOKE: return mix(0xFF101018, pal[SMOKE][v], Math.min(1f, sim.life[i] / 60f));
            case STEAM: return mix(0xFF101018, pal[STEAM][v], 0.7f);
            case GAS: return mix(0xFF101018, pal[GAS][v], 0.8f);
            case FLOWER: {
                int s = (sim.shade[i] & 255) % 4;
                return s == 0 ? 0xFFFF6FA8 : s == 1 ? 0xFFFFD23F : s == 2 ? 0xFFB57BFF : 0xFFFF5A5A;
            }
            case PLANT: return sim.life[i] > 0 ? 0xFF7CD957 : pal[PLANT][v];
            case CLONE: {
                int ct = sim.life[i];
                if (ct <= 0 || ct >= COUNT) return pal[CLONE][v];
                return mix(pal[CLONE][v], BASE[ct], 0.45f);
            }
            case VOID: return (sim.frame / 6 + v) % 4 == 0 ? 0xFF3C1052 : pal[VOID][v];
            default:
                if (t < 0 || t >= COUNT) return 0xFFFF00FF;
                return pal[t][v];
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (sim == null) return;
        // continuous emission while holding still
        if (tool != T_PICK && tool != T_BOOM && tool != T_PUSH) {
            for (int k = 0; k < pointers.size(); k++) {
                float[] st = pointers.valueAt(k);
                paintAt((int) st[0], (int) st[1]);
            }
        }
        if (!paused) {
            stepAcc += SPEEDS[speedIdx];
            while (stepAcc >= 1f) {
                sim.step();
                stepAcc -= 1f;
            }
        } else if (stepOnce > 0) {
            sim.step();
            stepOnce--;
        }
        if (sim.boomFlag) {
            sim.boomFlag = false;
            long now = System.currentTimeMillis();
            if (now - lastBuzz > 150) {
                lastBuzz = now;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            }
        }
        byte[] g = sim.grid;
        for (int i = 0; i < g.length; i++) pixels[i] = color(g[i], i);
        bmp.setPixels(pixels, 0, sim.gw, 0, 0, sim.gw, sim.gh);
        src.set(0, 0, sim.gw, sim.gh);
        dst.set(0, 0, sim.gw * cell, sim.gh * cell);
        c.drawColor(0xFF101018);
        c.drawBitmap(bmp, src, dst, paint);

        // brush rings under fingers
        ring.setColor(tool == T_HEAT ? 0xCCFF7043 : tool == T_COOL ? 0xCC64B5F6 : 0x88FFFFFF);
        for (int k = 0; k < pointers.size(); k++) {
            float[] st = pointers.valueAt(k);
            float rr = (tool == T_PUSH ? brush() + 2 : brush()) * cell + cell;
            c.drawCircle(st[0] * cell, st[1] * cell, rr, ring);
        }

        if (sim.frame % 15 == 0) count = sim.count();
        String info = E.toolName(tool) + "  ·  " + String.format("%,d", count) + " particles"
                + (tilt ? "  ·  gravity " + ARROWS[sim.gdir] : "") + (paused ? "  ·  PAUSED" : "");
        float tw = text.measureText(info);
        c.drawRoundRect(6 * dens, 6 * dens, 18 * dens + tw, 28 * dens, 8 * dens, 8 * dens, textBg);
        c.drawText(info, 12 * dens, 22 * dens, text);
        postInvalidateOnAnimation();
    }
}
