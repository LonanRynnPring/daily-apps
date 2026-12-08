package com.dailyapps.laserbounce;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A procedurally generated laser puzzle. The generator builds a solution path first, so every level is solvable. */
public class Level {
    public static final int EMPTY = 0, SLASH = 1, BACK = 2;
    // directions: 0 right, 1 down, 2 left, 3 up
    public static final int[] DX = {1, 0, -1, 0};
    public static final int[] DY = {0, 1, 0, -1};
    // reflection tables: [mirror type][incoming direction] -> outgoing direction
    public static final int[][] REFL = {{0, 1, 2, 3}, {3, 2, 1, 0}, {1, 0, 3, 2}};

    public int n;
    public int emitRow;
    public int number;
    public int budget;
    public int par;
    public int targetCount;
    public int mineCount;
    public int fixedCount;
    public int doubleCount;
    /** How many times the beam must pass through each target (1 or 2). */
    public int[][] need;
    public boolean[][] wall;
    public boolean[][] target;
    public boolean[][] mine;
    public boolean[][] fixed;
    public int[][] solution;

    public static class Trace {
        public List<float[]> pts = new ArrayList<float[]>();
        public boolean[][] hit;
        public boolean[][] lit;
        public int[][] pass;
        public int hitCount;
        public boolean hitMine;
        public int mineX = -1, mineY = -1;
    }

    /** Campaign level: the same layout every time for a given number. */
    public static Level generate(int number) {
        return generate(number, number * 7919L + 13L);
    }

    /** A level at the difficulty of {@code number}, laid out from {@code seed}. */
    public static Level generate(int number, long seed) {
        for (int attempt = 0; attempt < 400; attempt++) {
            Random r = new Random(seed + attempt * 104729L);
            Level lv = tryGen(number, r, false);
            if (lv != null) {
                if (number >= 10 && number % 3 != 1) {
                    Level c = null;
                    for (int k = 0; k < 60 && c == null; k++)
                        c = tryGen(number, new Random((seed * 31L + k) ^ 0x1E3779B97F4A7C15L), true);
                    if (c != null) lv = c;
                }
                lv.addHazards(new Random(seed ^ 0x2545F4914F6CDD1DL));
                return lv;
            }
        }
        return fallback(number);
    }

    private static Level fallback(int number) {
        Level lv = new Level();
        lv.number = number;
        lv.n = 5;
        lv.emitRow = 4;
        lv.wall = new boolean[5][5];
        lv.target = new boolean[5][5];
        lv.mine = new boolean[5][5];
        lv.fixed = new boolean[5][5];
        lv.solution = new int[5][5];
        lv.solution[4][2] = SLASH;
        lv.target[0][2] = true;
        lv.targetCount = 1;
        lv.budget = 1;
        lv.par = 1;
        return lv;
    }

    private static int turnsFor(int number) {
        if (number <= 60) return Math.min(1 + number / 5, 6);
        return 7;
    }

    private static Level tryGen(int number, Random r, boolean cross) {
        int n = Math.min(9, 5 + number / 10);
        int turns = turnsFor(number);
        boolean[][] vis = new boolean[n][n];
        int[][] mir = new int[n][n];
        int[][] axis = new int[n][n];
        int er = r.nextInt(n);
        int x = 0, y = er, d = 0;
        List<int[]> path = new ArrayList<int[]>();
        vis[y][x] = true;
        axis[y][x] = 1;
        path.add(new int[]{x, y});
        int turnsLeft = turns;
        int guard = 0;
        while (guard++ < 50) {
            int cx = x, cy = y;
            List<Integer> okLens = new ArrayList<Integer>();
            int steps = 0;
            int myBit = 1 << (d % 2);
            while (true) {
                int nx = cx + DX[d], ny = cy + DY[d];
                if (nx < 0 || ny < 0 || nx >= n || ny >= n) break;
                if (vis[ny][nx]) {
                    // a straight pass over an earlier straight pass at right angles is a crossing
                    if (!cross || mir[ny][nx] != EMPTY || axis[ny][nx] != (3 - myBit)) break;
                    steps++;
                } else {
                    steps++;
                    okLens.add(steps);
                }
                cx = nx;
                cy = ny;
            }
            if (okLens.isEmpty()) return null;
            int len = okLens.get(r.nextInt(okLens.size()));
            for (int i = 0; i < len; i++) {
                x += DX[d];
                y += DY[d];
                vis[y][x] = true;
                axis[y][x] |= myBit;
                path.add(new int[]{x, y});
            }
            if (turnsLeft == 0) break;
            int a = (d + 1) % 4, b = (d + 3) % 4;
            if (r.nextBoolean()) {
                int t = a;
                a = b;
                b = t;
            }
            int nd = -1;
            int[] cand = {a, b};
            for (int k = 0; k < 2; k++) {
                int nx = x + DX[cand[k]], ny = y + DY[cand[k]];
                if (nx >= 0 && ny >= 0 && nx < n && ny < n && !vis[ny][nx]) {
                    nd = cand[k];
                    break;
                }
            }
            if (nd < 0) return null;
            int type = REFL[SLASH][d] == nd ? SLASH : BACK;
            mir[y][x] = type;
            d = nd;
            turnsLeft--;
        }
        if (turnsLeft != 0) return null;

        Level lv = new Level();
        lv.number = number;
        lv.n = n;
        lv.emitRow = er;
        lv.wall = new boolean[n][n];
        lv.target = new boolean[n][n];
        lv.mine = new boolean[n][n];
        lv.fixed = new boolean[n][n];
        lv.solution = mir;
        int[] end = path.get(path.size() - 1);
        lv.target[end[1]][end[0]] = true;
        lv.targetCount = 1;
        lv.need = new int[n][n];
        for (int yy = 0; yy < n; yy++)
            for (int xx = 0; xx < n; xx++) lv.need[yy][xx] = 1;
        int[][] cnt = new int[n][n];
        for (int[] c : path) cnt[c[1]][c[0]]++;
        if (cross) {
            List<int[]> crossCells = new ArrayList<int[]>();
            for (int yy = 0; yy < n; yy++)
                for (int xx = 0; xx < n; xx++)
                    if (cnt[yy][xx] == 2 && mir[yy][xx] == EMPTY) crossCells.add(new int[]{xx, yy});
            if (crossCells.isEmpty()) return null;
            int doubles = number >= 40 && crossCells.size() > 1 ? 2 : 1;
            for (int i = 0; i < doubles; i++) {
                int[] c = crossCells.remove(r.nextInt(crossCells.size()));
                lv.target[c[1]][c[0]] = true;
                lv.need[c[1]][c[0]] = 2;
                lv.targetCount++;
                lv.doubleCount++;
            }
        }
        List<int[]> cands = new ArrayList<int[]>();
        for (int i = 1; i < path.size() - 1; i++) {
            int[] c = path.get(i);
            if (mir[c[1]][c[0]] == EMPTY && cnt[c[1]][c[0]] == 1) cands.add(c);
        }
        int extra = Math.min(cands.size(), 1 + number / 12);
        if (extra > (number > 60 ? 4 : 3)) extra = number > 60 ? 4 : 3;
        for (int i = 0; i < extra && !cands.isEmpty(); i++) {
            int[] c = cands.remove(r.nextInt(cands.size()));
            lv.target[c[1]][c[0]] = true;
            lv.targetCount++;
        }
        int walls = n * n / 6;
        int tries = 0;
        while (walls > 0 && tries++ < 200) {
            int wx = r.nextInt(n), wy = r.nextInt(n);
            if (!vis[wy][wx] && !lv.wall[wy][wx]) {
                lv.wall[wy][wx] = true;
                walls--;
            }
        }
        lv.budget = turns;
        lv.par = parOf(mir, null, n);
        if (cross && !lv.solvedBy(mir)) return null;
        return lv;
    }

    private static int parOf(int[][] mir, boolean[][] fixed, int n) {
        int par = 0;
        for (int yy = 0; yy < n; yy++)
            for (int xx = 0; xx < n; xx++) {
                if (fixed != null && fixed[yy][xx]) continue;
                if (mir[yy][xx] == SLASH) par += 1;
                else if (mir[yy][xx] == BACK) par += 2;
            }
        return par;
    }

    /**
     * Mines (the beam must not touch them) and fixed mirrors (already placed, can't be moved).
     * Uses its own random stream so the base layout of each level stays the same as before.
     */
    private void addHazards(Random r) {
        // fixed mirrors: pre-placed parts of the solution
        int wantFixed = 0;
        if (number >= 15 && budget >= 3) wantFixed = number >= 45 ? 2 : 1;
        if (wantFixed > 0) {
            List<int[]> ms = new ArrayList<int[]>();
            for (int y = 0; y < n; y++)
                for (int x = 0; x < n; x++)
                    if (solution[y][x] != EMPTY) ms.add(new int[]{x, y});
            for (int i = 0; i < wantFixed && ms.size() > 1; i++) {
                int[] c = ms.remove(r.nextInt(ms.size()));
                fixed[c[1]][c[0]] = true;
                fixedCount++;
            }
            budget -= fixedCount;
            par = parOf(solution, fixed, n);
        }
        // mines: anywhere the solution beam never goes, preferring cells beside it
        int wantMines = number < 8 ? 0 : Math.min(5, 1 + (number - 8) / 10);
        if (wantMines > 0) {
            Trace t = trace(solution);
            List<int[]> near = new ArrayList<int[]>(), far = new ArrayList<int[]>();
            for (int y = 0; y < n; y++)
                for (int x = 0; x < n; x++) {
                    if (t.lit[y][x] || wall[y][x] || target[y][x]) continue;
                    if (x == 0 && y == emitRow) continue;
                    boolean adj = false;
                    for (int k = 0; k < 4; k++) {
                        int ax = x + DX[k], ay = y + DY[k];
                        if (ax >= 0 && ay >= 0 && ax < n && ay < n && t.lit[ay][ax]) adj = true;
                    }
                    (adj ? near : far).add(new int[]{x, y});
                }
            for (int i = 0; i < wantMines; i++) {
                List<int[]> src = !near.isEmpty() && (far.isEmpty() || r.nextInt(4) != 0) ? near : far;
                if (src.isEmpty()) break;
                int[] c = src.remove(r.nextInt(src.size()));
                mine[c[1]][c[0]] = true;
                mineCount++;
            }
        }
    }

    /** Follow the beam from the emitter through the given mirror layout. */
    public Trace trace(int[][] m) {
        Trace t = new Trace();
        t.hit = new boolean[n][n];
        t.lit = new boolean[n][n];
        t.pass = new int[n][n];
        t.pts.add(new float[]{-0.5f, emitRow});
        int x = -1, y = emitRow, d = 0;
        int guard = n * n * 4 + 20;
        boolean ended = false;
        while (guard-- > 0) {
            int nx = x + DX[d], ny = y + DY[d];
            if (nx < 0 || ny < 0 || nx >= n || ny >= n || wall[ny][nx]) {
                t.pts.add(new float[]{x + 0.5f * DX[d], y + 0.5f * DY[d]});
                ended = true;
                break;
            }
            x = nx;
            y = ny;
            t.lit[y][x] = true;
            if (mine[y][x]) {
                t.pts.add(new float[]{x, y});
                t.hitMine = true;
                t.mineX = x;
                t.mineY = y;
                ended = true;
                break;
            }
            t.pass[y][x]++;
            int need1 = need == null ? 1 : Math.max(1, need[y][x]);
            if (target[y][x] && !t.hit[y][x] && t.pass[y][x] >= need1) {
                t.hit[y][x] = true;
                t.hitCount++;
            }
            if (m[y][x] != EMPTY) {
                t.pts.add(new float[]{x, y});
                d = REFL[m[y][x]][d];
            }
        }
        if (!ended) t.pts.add(new float[]{x, y});
        return t;
    }

    public boolean solvedBy(int[][] m) {
        Trace t = trace(m);
        return !t.hitMine && t.hitCount == targetCount;
    }
}
