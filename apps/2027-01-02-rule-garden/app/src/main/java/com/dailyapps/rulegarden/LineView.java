package com.dailyapps.rulegarden;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import java.util.HashMap;

class LineView extends View {
    boolean tot = false;
    int rule = 30, code = 777;
    int width = 128;
    int seed = 0;
    long rs = 12345;
    boolean wrap = true, grad = true;
    int pal = 0;
    boolean[] custom = new boolean[CA.CUSTOM_N];
    byte[][] grid;
    Bitmap bmp;
    float cs = 4;
    float shown = 0;
    Runnable onChange;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private boolean paintVal;

    LineView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
    }

    void regen(boolean animate) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        cs = (float) w / width;
        int rows = Math.max(2, Math.min(700, (int) Math.ceil(h / cs)));
        grid = CA.lines(tot, rule, code, width, seed, rs, custom, wrap, rows);
        bmp = CA.render(grid, cs, pal, grad, tot);
        shown = animate ? 0 : rows;
        invalidate();
        if (onChange != null) onChange.run();
    }

    int density() {
        if (grid == null) return 0;
        byte[] last = grid[grid.length - 1];
        int n = 0;
        for (byte b : last) if (b != 0) n++;
        return n * 100 / last.length;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        regen(false);
    }

    private float zone() {
        return Math.max(cs * 3, 44 * d);
    }

    @Override
    protected void onDraw(Canvas c) {
        int[] P = CA.PALS[pal];
        c.drawColor(P[0]);
        if (bmp == null || grid == null) return;
        int rows = grid.length;
        c.save();
        c.clipRect(0, 0, getWidth(), shown * cs);
        c.drawBitmap(bmp, 0, 0, null);
        c.restore();
        if (shown < rows) {
            shown += Math.max(1f, rows / 80f);
            postInvalidateOnAnimation();
        }
        if (seed == 3) {
            p.setStyle(Paint.Style.STROKE);
            p.setColor(0x88FFFFFF);
            p.setStrokeWidth(d);
            float z = zone();
            c.drawLine(0, z, getWidth(), z, p);
            p.setStyle(Paint.Style.FILL);
            p.setTextSize(11 * d);
            p.setTextAlign(Paint.Align.LEFT);
            c.drawText("draw the first row here", 6 * d, z + 13 * d, p);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (seed == 3) {
            if (e.getY() < zone() || e.getAction() == MotionEvent.ACTION_MOVE && paintActive) {
                int i = (int) (e.getX() / cs);
                if (i >= 0 && i < width) {
                    int idx = (CA.CUSTOM_N - width) / 2 + i;
                    if (e.getAction() == MotionEvent.ACTION_DOWN) {
                        paintVal = !custom[idx];
                        paintActive = true;
                    }
                    if (paintActive) {
                        custom[idx] = paintVal;
                        regen(false);
                    }
                }
            }
            if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) paintActive = false;
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_UP && (seed == 1 || seed == 2)) {
            rs = System.nanoTime();
            regen(true);
        }
        return true;
    }

    private boolean paintActive = false;

    String getCode() {
        StringBuilder sb = new StringBuilder();
        sb.append("LINE t=").append(tot ? 1 : 0).append(" r=").append(rule).append(" c=").append(code)
            .append(" w=").append(width).append(" s=").append(seed).append(" rs=").append(rs)
            .append(" wrap=").append(wrap ? 1 : 0).append(" g=").append(grad ? 1 : 0).append(" p=").append(pal);
        if (seed == 3) {
            sb.append(" cu=");
            boolean first = true;
            for (int i = 0; i < custom.length; i++) {
                if (custom[i]) {
                    if (!first) sb.append(',');
                    sb.append(i);
                    first = false;
                }
            }
            if (first) sb.append('-');
        }
        return sb.toString();
    }

    void applyCode(String s) {
        HashMap<String, String> m = CA.kv(s);
        tot = CA.gi(m, "t", 0) == 1;
        rule = Math.max(0, Math.min(255, CA.gi(m, "r", 30)));
        code = Math.max(0, Math.min(2186, CA.gi(m, "c", 777)));
        width = Math.max(16, Math.min(256, CA.gi(m, "w", 128)));
        seed = Math.max(0, Math.min(3, CA.gi(m, "s", 0)));
        rs = CA.gl(m, "rs", 12345);
        wrap = CA.gi(m, "wrap", 1) == 1;
        grad = CA.gi(m, "g", 1) == 1;
        pal = Math.max(0, Math.min(CA.PALS.length - 1, CA.gi(m, "p", 0)));
        custom = new boolean[CA.CUSTOM_N];
        String cu = m.get("cu");
        if (cu != null && !cu.equals("-")) {
            for (String t : cu.split(",")) {
                try {
                    int i = Integer.parseInt(t);
                    if (i >= 0 && i < CA.CUSTOM_N) custom[i] = true;
                } catch (Exception ignored) {
                }
            }
        }
        regen(true);
    }
}
