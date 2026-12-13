package com.dailyapps.tiltmaze;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;

/**
 * One maze, built from a seed so a level is the same every time it is played.
 * All positions are in cell units. No Android code here.
 */
public class Maze {
    public static final int N = 1, E = 2, S = 4, W = 8;
    static final int[] DR = {-1, 0, 1, 0};
    static final int[] DC = {0, 1, 0, -1};
    static final int[] BIT = {N, E, S, W};
    static final int[] OPP = {S, W, N, E};

    public static final int FLOOR = 0, ICE = 1, MUD = 2;

    public final int cols, rows;
    public final int level;
    public final boolean daily;
    /** Open sides of each cell. */
    public final int[][] open;
    public final int[][] floor;
    /** Rubber (bouncy) sides of each cell. */
    public final int[][] rubber;
    /** Boost pad direction per cell (index into DR/DC), or -1. */
    public final int[][] boost;
    /** Holes as {x, y, radius}. */
    public final ArrayList<float[]> holes = new ArrayList<>();
    /** Gems as {x, y}. */
    public final ArrayList<float[]> gems = new ArrayList<>();
    /** Key position, or null. */
    public float[] key;
    /** Door as {row, col, side}, or null. Closed until the key is collected. */
    public int[] door;
    /** Two linked portals as {x, y} pairs, or null. */
    public float[][] portals;
    public boolean dark;
    /** Cells of the shortest route from start to goal, as row * cols + col. */
    public int[] path;
    /** Seconds to beat for the time star. */
    public float par;

    private Maze(int level, boolean daily, int cols, int rows) {
        this.level = level;
        this.daily = daily;
        this.cols = cols;
        this.rows = rows;
        open = new int[rows][cols];
        floor = new int[rows][cols];
        rubber = new int[rows][cols];
        boost = new int[rows][cols];
        for (int[] row : boost) {
            Arrays.fill(row, -1);
        }
    }

    public static Maze campaign(int level) {
        int cols = Math.min(5 + level / 3, 10);
        int rows = Math.round(cols * 1.45f);
        return build(level, false, cols, rows, 7919L * level + 12345L, level,
                level >= 16 && level % 8 == 0);
    }

    public static Maze daily(int date) {
        Random r = new Random(date * 31L + 7);
        int feature = 9 + r.nextInt(7);
        return build(feature, true, 9, 13, date * 1009L + 3, feature, date % 5 == 0);
    }

    /** The name of the thing that first appears on this campaign level, or null. */
    public static String news(int level) {
        switch (level) {
            case 1: return "Collect the gems, then reach the green goal";
            case 3: return "Holes! Fall in and you start again";
            case 4: return "Pits beside the path: hug the far wall";
            case 5: return "Ice: slippery, brake early";
            case 7: return "Arrow pads fling you forward";
            case 9: return "Find the key to open the door";
            case 11: return "Pink walls are rubber";
            case 13: return "Portals: a shortcut, or a long way back";
            case 15: return "Mud slows you down";
            case 16: return "Lights out: your lantern only reaches so far";
            default: return null;
        }
    }

    private static Maze build(int level, boolean daily, int cols, int rows, long seed,
                              int features, boolean dark) {
        Maze m = new Maze(level, daily, cols, rows);
        Random r = new Random(seed);
        m.dark = dark;
        m.carve(r);
        boolean locked = features >= 9 && (features % 3 == 0 || features == 9);
        // A locked maze has no loops, so the door cannot be walked around.
        if (!locked) {
            m.loops(r, rows * cols / 12);
        }
        int goal = rows * cols - 1;
        m.path = m.route(0, goal, -1, -1);
        boolean[] used = new boolean[rows * cols];
        used[0] = true;
        used[goal] = true;
        float keyWalk = 0;
        if (locked) {
            keyWalk = m.placeDoor(used);
        }
        boolean[] onPath = new boolean[rows * cols];
        for (int c : m.path) {
            onPath[c] = true;
        }

        ArrayList<Integer> deadEnds = new ArrayList<>();
        ArrayList<Integer> others = new ArrayList<>();
        for (int c = 0; c < rows * cols; c++) {
            if (used[c]) {
                continue;
            }
            if (Integer.bitCount(m.open[c / cols][c % cols]) == 1) {
                deadEnds.add(c);
            } else {
                others.add(c);
            }
        }

        // Gems: in dead ends first, so they are worth a detour.
        int gemCount = 3;
        while (m.gems.size() < gemCount && !(deadEnds.isEmpty() && others.isEmpty())) {
            ArrayList<Integer> from = deadEnds.isEmpty() ? others : deadEnds;
            int c = from.remove(r.nextInt(from.size()));
            used[c] = true;
            m.gems.add(centre(c, cols));
        }

        if (features >= 13 && (features % 2 == 1 || daily) && deadEnds.size() >= 2) {
            int a = deadEnds.remove(r.nextInt(deadEnds.size()));
            int b = deadEnds.remove(r.nextInt(deadEnds.size()));
            used[a] = true;
            used[b] = true;
            // Portals may not jump past a locked door.
            if (m.door == null || (m.reachable(a) == m.reachable(b))) {
                m.portals = new float[][] {centre(a, cols), centre(b, cols)};
            }
        }

        // Holes filling dead ends: they punish a wrong turn but never block the route.
        int wanted = features >= 3 ? Math.min(1 + (features - 3) / 2, 7) : 0;
        while (wanted > 0 && !deadEnds.isEmpty()) {
            int c = deadEnds.remove(r.nextInt(deadEnds.size()));
            used[c] = true;
            float[] p = centre(c, cols);
            m.holes.add(new float[] {p[0], p[1], 0.25f});
            wanted--;
        }

        // Pits pushed against one wall of a straight corridor on the route.
        int pits = features >= 4 ? Math.min(1 + (features - 4) / 3, 4) : 0;
        ArrayList<Integer> straights = new ArrayList<>();
        for (int i = 2; i < m.path.length - 2; i++) {
            int c = m.path[i];
            int o = m.open[c / cols][c % cols];
            if (!used[c] && (o == (N | S) || o == (E | W))) {
                straights.add(c);
            }
        }
        while (pits > 0 && !straights.isEmpty()) {
            int c = straights.remove(r.nextInt(straights.size()));
            used[c] = true;
            float[] p = centre(c, cols);
            float side = r.nextBoolean() ? 0.26f : -0.26f;
            if (m.open[c / cols][c % cols] == (N | S)) {
                m.holes.add(new float[] {p[0] + side, p[1], 0.16f});
            } else {
                m.holes.add(new float[] {p[0], p[1] + side, 0.16f});
            }
            pits--;
        }

        if (features >= 5) {
            m.patches(r, ICE, 1 + Math.min(3, (features - 5) / 4), used);
        }
        if (features >= 15) {
            m.patches(r, MUD, 2, used);
        }
        if (features >= 7) {
            int pads = 2 + Math.min(3, (features - 7) / 4);
            for (int i = 1; i < m.path.length - 2 && pads > 0; i++) {
                int c = m.path[i];
                // Never fire the ball at a pit.
                if (used[c] || r.nextInt(4) != 0 || m.pitAhead(i)) {
                    continue;
                }
                m.boost[c / cols][c % cols] = direction(c, m.path[i + 1], cols);
                used[c] = true;
                pads--;
            }
        }
        if (features >= 11) {
            for (int i = 0; i < rows * cols / 7; i++) {
                int row = r.nextInt(rows);
                int col = r.nextInt(cols);
                int d = r.nextInt(4);
                int nr = row + DR[d];
                int nc = col + DC[d];
                boolean inside = nr >= 0 && nr < rows && nc >= 0 && nc < cols;
                if ((m.open[row][col] & BIT[d]) != 0 || m.hasPit(row, col)
                        || inside && m.hasPit(nr, nc)) {
                    continue;
                }
                m.rubber[row][col] |= BIT[d];
                if (inside) {
                    m.rubber[nr][nc] |= OPP[d];
                }
            }
        }

        float walk = m.path.length - 1 + keyWalk;
        m.par = Math.round(4f + walk * 0.6f + m.holes.size() * 0.4f);
        if (dark) {
            m.par = Math.round(m.par * 1.5f);
        }
        return m;
    }

    private boolean hasPit(int row, int col) {
        for (float[] h : holes) {
            if (h[2] < 0.2f && (int) h[0] == col && (int) h[1] == row) {
                return true;
            }
        }
        return false;
    }

    private boolean pitAhead(int step) {
        for (int i = step; i < Math.min(path.length, step + 4); i++) {
            if (hasPit(path[i] / cols, path[i] % cols)) {
                return true;
            }
        }
        return false;
    }

    private static float[] centre(int c, int cols) {
        return new float[] {c % cols + 0.5f, c / cols + 0.5f};
    }

    private static int direction(int from, int to, int cols) {
        if (to == from + 1 && from % cols != cols - 1) {
            return 1;
        }
        if (to == from - 1) {
            return 3;
        }
        return to > from ? 2 : 0;
    }

    /** Depth-first maze generation. */
    private void carve(Random r) {
        boolean[] seen = new boolean[rows * cols];
        int[] stack = new int[rows * cols];
        int sp = 0;
        stack[sp++] = 0;
        seen[0] = true;
        int[] options = new int[4];
        while (sp > 0) {
            int cur = stack[sp - 1];
            int row = cur / cols;
            int col = cur % cols;
            int n = 0;
            for (int d = 0; d < 4; d++) {
                int nr = row + DR[d];
                int nc = col + DC[d];
                if (nr >= 0 && nr < rows && nc >= 0 && nc < cols && !seen[nr * cols + nc]) {
                    options[n++] = d;
                }
            }
            if (n == 0) {
                sp--;
                continue;
            }
            int d = options[r.nextInt(n)];
            int nr = row + DR[d];
            int nc = col + DC[d];
            open[row][col] |= BIT[d];
            open[nr][nc] |= OPP[d];
            seen[nr * cols + nc] = true;
            stack[sp++] = nr * cols + nc;
        }
    }

    private void loops(Random r, int count) {
        for (int i = 0; i < count; i++) {
            int row = r.nextInt(rows);
            int col = r.nextInt(cols);
            int d = r.nextInt(4);
            int nr = row + DR[d];
            int nc = col + DC[d];
            if (nr >= 0 && nr < rows && nc >= 0 && nc < cols) {
                open[row][col] |= BIT[d];
                open[nr][nc] |= OPP[d];
            }
        }
    }

    /** Shortest route between two cells, never crossing the given side of one cell. */
    int[] route(int from, int to, int shutCell, int shutSide) {
        int[] prev = new int[rows * cols];
        Arrays.fill(prev, -1);
        int[] queue = new int[rows * cols];
        int head = 0;
        int tail = 0;
        queue[tail++] = from;
        prev[from] = from;
        while (head < tail) {
            int c = queue[head++];
            for (int d = 0; d < 4; d++) {
                if ((open[c / cols][c % cols] & BIT[d]) == 0) {
                    continue;
                }
                int n = (c / cols + DR[d]) * cols + c % cols + DC[d];
                if (shutCell >= 0 && ((c == shutCell && d == shutSide)
                        || (n == shutCell && OPP[d] == BIT[shutSide]))) {
                    continue;
                }
                if (prev[n] < 0) {
                    prev[n] = c;
                    queue[tail++] = n;
                }
            }
        }
        if (prev[to] < 0) {
            return null;
        }
        ArrayList<Integer> back = new ArrayList<>();
        for (int c = to; c != from; c = prev[c]) {
            back.add(c);
        }
        back.add(from);
        int[] out = new int[back.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = back.get(out.length - 1 - i);
        }
        return out;
    }

    /** Whether a cell can be reached from the start without going through the door. */
    public boolean reachable(int cell) {
        if (door == null) {
            return true;
        }
        return route(0, cell, door[0] * cols + door[1], door[2]) != null;
    }

    /** Puts a door two thirds along the route and its key down the furthest side branch. */
    private float placeDoor(boolean[] used) {
        if (path.length < 8) {
            return 0;
        }
        int at = path.length * 2 / 3;
        int a = path[at];
        int side = direction(a, path[at + 1], cols);
        door = new int[] {a / cols, a % cols, side};
        boolean[] onPath = new boolean[rows * cols];
        for (int c : path) {
            onPath[c] = true;
        }
        int best = -1;
        int bestLength = -1;
        for (int c = 1; c < rows * cols; c++) {
            int[] way = route(0, c, a, side);
            if (way == null) {
                continue;
            }
            // Prefer somewhere off the route.
            int score = way.length + (onPath[c] ? -rows * cols : 0);
            if (best < 0 || score > bestLength) {
                best = c;
                bestLength = score;
            }
        }
        if (best < 0) {
            door = null;
            return 0;
        }
        key = centre(best, cols);
        used[best] = true;
        used[a] = true;
        used[path[at + 1]] = true;
        // Extra walking: out to the key and back to the route.
        int[] way = route(0, best, a, side);
        int shared = 0;
        while (shared < way.length && shared < path.length && way[shared] == path[shared]) {
            shared++;
        }
        return 2f * (way.length - shared);
    }

    private void patches(Random r, int type, int count, boolean[] used) {
        for (int i = 0; i < count; i++) {
            int c = path[1 + r.nextInt(Math.max(1, path.length - 2))];
            for (int k = 0; k < 4; k++) {
                if (!used[c]) {
                    floor[c / cols][c % cols] = type;
                }
                int o = open[c / cols][c % cols];
                int d = r.nextInt(4);
                if ((o & BIT[d]) != 0) {
                    c = (c / cols + DR[d]) * cols + c % cols + DC[d];
                }
            }
        }
    }
}
