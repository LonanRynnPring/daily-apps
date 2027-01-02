package com.dailyapps.rulegarden;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import java.util.HashMap;

class LifeView extends View {
    static final String[] BRUSH_NAMES = {"Pen", "Glider", "R-pentomino", "Acorn", "Spaceship", "Glider gun"};
    static final String[] BRUSHES = {
        "#",
        ".#./..#/###",
        ".##/##./.#.",
        ".#...../...#.../##..###",
        ".####/#...#/....#/#..#.",
        "........................#........... /......................#.#........... /............##......##............##/...........#...#....##............##/##........#.....#...##............../##........#...#.##....#.#........... /..........#.....#.......#........... /...........#...#.................... /............##......................"
    };
    static final int[] DELAY = {500, 200, 100, 50, 25};
    static final int[] COLS = {30, 45, 60, 90};

    int cols = 60, rows = 0, gridCols = 0;
    byte[] cells;
    int[] age;
    boolean[] B = new boolean[9];
    boolean[] S = new boolean[9];
    boolean wrap = true, ageCol = true;
    int pal = 0, brush = 0, gens = 0, speedIdx = 2;
    boolean running = false;
    int[] pending;
    Runnable onInfo;
    private final Paint p = new Paint();
    private final float d;
    private boolean paintVal;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            step();
            postDelayed(this, DELAY[speedIdx]);
        }
    };

    LifeView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        B[3] = true;
        S[2] = true;
        S[3] = true;
    }

    void setRunning(boolean r) {
        running = r;
        removeCallbacks(tick);
        if (r) postDelayed(tick, DELAY[speedIdx]);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    void ensureGrid() {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cs = (float) w / cols;
        int nr = Math.max(8, (int) (h / cs));
        if (cells != null && nr == rows && gridCols == cols) {
            applyPending();
            return;
        }
        byte[] nc = new byte[cols * nr];
        int[] na = new int[cols * nr];
        if (cells != null) {
            for (int r = 0; r < Math.min(rows, nr); r++) {
                for (int c = 0; c < Math.min(gridCols, cols); c++) {
                    nc[r * cols + c] = cells[r * gridCols + c];
                    na[r * cols + c] = age[r * gridCols + c];
                }
            }
        }
        cells = nc;
        age = na;
        rows = nr;
        gridCols = cols;
        applyPending();
        invalidate();
        info();
    }

    private void applyPending() {
        if (pending == null || cells == null) return;
        java.util.Arrays.fill(cells, (byte) 0);
        java.util.Arrays.fill(age, 0);
        for (int idx : pending) {
            int r = idx / cols, c = idx % cols;
            if (r >= 0 && r < rows && c >= 0 && c < cols) {
                cells[r * cols + c] = 1;
                age[r * cols + c] = 1;
            }
        }
        pending = null;
        gens = 0;
        invalidate();
        info();
    }

    void setCols(int c) {
        cols = c;
        ensureGrid();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        ensureGrid();
    }

    void info() {
        if (onInfo != null) onInfo.run();
    }

    int population() {
        if (cells == null) return 0;
        int n = 0;
        for (byte b : cells) n += b;
        return n;
    }

    void step() {
        if (cells == null) return;
        byte[] n = new byte[cells.length];
        int[] na = new int[cells.length];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int cnt = 0;
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        if (dr == 0 && dc == 0) continue;
                        int rr = r + dr, cc = c + dc;
                        if (wrap) {
                            rr = (rr + rows) % rows;
                            cc = (cc + cols) % cols;
                        } else if (rr < 0 || rr >= rows || cc < 0 || cc >= cols) {
                            continue;
                        }
                        cnt += cells[rr * cols + cc];
                    }
                }
                int i = r * cols + c;
                boolean alive = cells[i] == 1;
                boolean nx = alive ? S[cnt] : B[cnt];
                n[i] = (byte) (nx ? 1 : 0);
                na[i] = nx ? (alive ? Math.min(age[i] + 1, 255) : 1) : 0;
            }
        }
        cells = n;
        age = na;
        gens++;
        invalidate();
        info();
    }

    void clear() {
        if (cells == null) return;
        java.util.Arrays.fill(cells, (byte) 0);
        java.util.Arrays.fill(age, 0);
        gens = 0;
        invalidate();
        info();
    }

    void randomFill() {
        if (cells == null) return;
        java.util.Random rnd = new java.util.Random();
        for (int i = 0; i < cells.length; i++) {
            cells[i] = (byte) (rnd.nextInt(100) < 28 ? 1 : 0);
            age[i] = cells[i];
        }
        gens = 0;
        invalidate();
        info();
    }

    @Override
    protected void onDraw(Canvas c) {
        int[] P = CA.PALS[pal];
        c.drawColor(P[0]);
        if (cells == null) return;
        float cs = (float) getWidth() / cols;
        p.setStyle(Paint.Style.FILL);
        for (int r = 0; r < rows; r++) {
            for (int q = 0; q < cols; q++) {
                int i = r * cols + q;
                if (cells[i] == 0) continue;
                int col = P[1];
                if (ageCol) col = CA.lerp(P[2], P[1], Math.min(age[i], 24) / 24f);
                p.setColor(col);
                float pad = cs > 7 * d ? 0.5f * d : 0;
                c.drawRect(q * cs + pad, r * cs + pad, (q + 1) * cs - pad, (r + 1) * cs - pad, p);
            }
        }
        if (cs >= 9 * d) {
            p.setColor(0x18888888);
            p.setStrokeWidth(1);
            for (int q = 1; q < cols; q++) c.drawLine(q * cs, 0, q * cs, rows * cs, p);
            for (int r = 1; r < rows; r++) c.drawLine(0, r * cs, getWidth(), r * cs, p);
        }
    }

    private void stamp(int r0, int c0) {
        String[] lines = BRUSHES[brush].split("/");
        int h = lines.length, w = 0;
        for (String l : lines) w = Math.max(w, l.trim().length());
        for (int y = 0; y < h; y++) {
            String l = lines[y].trim();
            for (int x = 0; x < l.length(); x++) {
                if (l.charAt(x) != '#') continue;
                int rr = r0 - h / 2 + y, cc = c0 - w / 2 + x;
                if (wrap) {
                    rr = (rr % rows + rows) % rows;
                    cc = (cc % cols + cols) % cols;
                } else if (rr < 0 || rr >= rows || cc < 0 || cc >= cols) {
                    continue;
                }
                cells[rr * cols + cc] = 1;
                age[rr * cols + cc] = 1;
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (cells == null) return true;
        float cs = (float) getWidth() / cols;
        int c = (int) (e.getX() / cs), r = (int) (e.getY() / cs);
        if (c < 0 || c >= cols || r < 0 || r >= rows) return true;
        int i = r * cols + c;
        if (brush == 0) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) paintVal = cells[i] == 0;
            cells[i] = (byte) (paintVal ? 1 : 0);
            age[i] = paintVal ? 1 : 0;
        } else if (e.getAction() == MotionEvent.ACTION_DOWN) {
            stamp(r, c);
        } else {
            return true;
        }
        invalidate();
        info();
        return true;
    }

    static String digits(boolean[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 9; i++) if (a[i]) sb.append(i);
        return sb.length() == 0 ? "-" : sb.toString();
    }

    String ruleText() {
        String b = digits(B), s = digits(S);
        return "B" + (b.equals("-") ? "" : b) + "/S" + (s.equals("-") ? "" : s);
    }

    String getCode() {
        StringBuilder sb = new StringBuilder();
        sb.append("LIFE B=").append(digits(B)).append(" S=").append(digits(S))
            .append(" wrap=").append(wrap ? 1 : 0).append(" cols=").append(cols)
            .append(" p=").append(pal).append(" age=").append(ageCol ? 1 : 0);
        if (cells != null && population() <= 500) {
            sb.append(" cells=");
            boolean first = true;
            for (int i = 0; i < cells.length; i++) {
                if (cells[i] != 0) {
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
        java.util.Arrays.fill(B, false);
        java.util.Arrays.fill(S, false);
        String b = m.get("B"), sv = m.get("S");
        if (b != null) for (char ch : b.toCharArray()) if (ch >= '0' && ch <= '8') B[ch - '0'] = true;
        if (sv != null) for (char ch : sv.toCharArray()) if (ch >= '0' && ch <= '8') S[ch - '0'] = true;
        wrap = CA.gi(m, "wrap", 1) == 1;
        ageCol = CA.gi(m, "age", 1) == 1;
        pal = Math.max(0, Math.min(CA.PALS.length - 1, CA.gi(m, "p", 0)));
        int cl = CA.gi(m, "cols", 60);
        cols = 60;
        for (int v : COLS) if (v == cl) cols = v;
        String cs = m.get("cells");
        if (cs != null && !cs.equals("-")) {
            String[] t = cs.split(",");
            int[] arr = new int[t.length];
            int n = 0;
            for (String x : t) {
                try {
                    arr[n] = Integer.parseInt(x);
                    n++;
                } catch (Exception ignored) {
                }
            }
            pending = java.util.Arrays.copyOf(arr, n);
        } else {
            pending = new int[0];
        }
        gens = 0;
        ensureGrid();
        invalidate();
        info();
    }
}
