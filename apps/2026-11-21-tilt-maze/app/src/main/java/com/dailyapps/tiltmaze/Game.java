package com.dailyapps.tiltmaze;

import java.util.ArrayList;

/** The ball and the rules. Units are cells and seconds. No Android code here. */
public class Game {
    public static final float RADIUS = 0.27f;
    public static final float WALL = 0.07f; // half thickness

    public static final int BUMP = 1, GEM = 2, KEY = 3, FALL = 4, PORTAL = 5, BOOST = 6, WIN = 7;

    public final Maze maze;
    public float x = 0.5f, y = 0.5f, vx, vy;
    public float time;
    public boolean hasKey, finished;
    public boolean[] taken;
    public int gemCount, falls;
    /** Seconds left of the falling animation; the ball cannot be steered meanwhile. */
    public float falling;
    public float fallX, fallY;
    public float bumpStrength;
    private float portalRest;
    private int padCell = -1;
    /** Sounds and buzzes wanted since the last drain. */
    public final ArrayList<Integer> events = new ArrayList<>();

    public Game(Maze maze) {
        this.maze = maze;
        taken = new boolean[maze.gems.size()];
    }

    /** Tilt is in m/s² along the screen's right and down directions. */
    public void step(float dt, float tiltX, float tiltY) {
        if (finished) {
            return;
        }
        time += dt;
        if (falling > 0) {
            falling -= dt;
            if (falling <= 0) {
                falling = 0;
                x = 0.5f;
                y = 0.5f;
                vx = 0;
                vy = 0;
            }
            return;
        }
        portalRest -= dt;
        int c = clamp((int) x, maze.cols);
        int r = clamp((int) y, maze.rows);
        int floor = maze.floor[r][c];
        float grip = floor == Maze.ICE ? 0.55f : 1f;
        float damp = floor == Maze.ICE ? 0.25f : floor == Maze.MUD ? 5.5f : 1.8f;

        float acc = 4f;
        vx += tiltX * acc * grip * dt;
        vy += tiltY * acc * grip * dt;
        float keep = Math.max(0f, 1f - damp * dt);
        vx *= keep;
        vy *= keep;

        int pad = maze.boost[r][c];
        if (pad >= 0 && Math.abs(x - c - 0.5f) < 0.3f && Math.abs(y - r - 0.5f) < 0.3f) {
            // Rolling back against the arrows passes over, so a pad is never a one-way gate.
            boolean against = vx * Maze.DC[pad] + vy * Maze.DR[pad] < -0.3f;
            if (padCell != r * maze.cols + c && !against) {
                padCell = r * maze.cols + c;
                vx = Maze.DC[pad] * 6f;
                vy = Maze.DR[pad] * 6f;
                events.add(BOOST);
            }
        } else if (pad < 0) {
            padCell = -1;
        }

        float speed = (float) Math.sqrt(vx * vx + vy * vy);
        float max = 8f;
        if (speed > max) {
            vx *= max / speed;
            vy *= max / speed;
        }

        int steps = 6;
        float h = dt / steps;
        for (int i = 0; i < steps; i++) {
            x += vx * h;
            y += vy * h;
            collide();
            x = Math.max(RADIUS, Math.min(maze.cols - RADIUS, x));
            y = Math.max(RADIUS, Math.min(maze.rows - RADIUS, y));
            if (touch()) {
                return;
            }
        }
    }

    private static int clamp(int v, int n) {
        return v < 0 ? 0 : v >= n ? n - 1 : v;
    }

    /** Whether a side of a cell is blocked right now. */
    public boolean blocked(int row, int col, int side) {
        if ((maze.open[row][col] & Maze.BIT[side]) == 0) {
            return true;
        }
        int[] door = maze.door;
        if (door == null || hasKey) {
            return false;
        }
        if (row == door[0] && col == door[1] && side == door[2]) {
            return true;
        }
        return row == door[0] + Maze.DR[door[2]] && col == door[1] + Maze.DC[door[2]]
                && Maze.OPP[side] == Maze.BIT[door[2]];
    }

    private void collide() {
        int c0 = clamp((int) x - 1, maze.cols);
        int c1 = clamp((int) x + 1, maze.cols);
        int r0 = clamp((int) y - 1, maze.rows);
        int r1 = clamp((int) y + 1, maze.rows);
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                for (int side = 0; side < 4; side++) {
                    if (!blocked(r, c, side)) {
                        continue;
                    }
                    float left = c - WALL, right = c + 1 + WALL;
                    float top = r - WALL, bottom = r + 1 + WALL;
                    if (side == 0) {
                        bottom = r + WALL;
                    } else if (side == 1) {
                        left = c + 1 - WALL;
                    } else if (side == 2) {
                        top = r + 1 - WALL;
                    } else {
                        right = c + WALL;
                    }
                    push(left, top, right, bottom, (maze.rubber[r][c] & Maze.BIT[side]) != 0);
                }
            }
        }
    }

    private void push(float left, float top, float right, float bottom, boolean rubber) {
        float cx = Math.max(left, Math.min(x, right));
        float cy = Math.max(top, Math.min(y, bottom));
        float dx = x - cx;
        float dy = y - cy;
        float d2 = dx * dx + dy * dy;
        if (d2 >= RADIUS * RADIUS || d2 < 1e-9f) {
            return;
        }
        float d = (float) Math.sqrt(d2);
        float nx = dx / d;
        float ny = dy / d;
        x += nx * (RADIUS - d);
        y += ny * (RADIUS - d);
        float vn = vx * nx + vy * ny;
        if (vn < 0f) {
            float bounce = rubber ? 2f : 1.35f;
            vx -= bounce * vn * nx;
            vy -= bounce * vn * ny;
            if (rubber && -vn > 0.4f) {
                // Rubber always gives a decent kick back.
                float extra = Math.max(0f, 2.5f + vn);
                vx += nx * extra;
                vy += ny * extra;
            }
            if (-vn > 1.8f) {
                bumpStrength = Math.min(1f, -vn / 6f);
                events.add(BUMP);
            }
        }
    }

    private boolean near(float px, float py, float within) {
        float dx = x - px;
        float dy = y - py;
        return dx * dx + dy * dy < within * within;
    }

    /** Things the ball can run into. True if the ball has left play. */
    private boolean touch() {
        for (float[] hole : maze.holes) {
            if (near(hole[0], hole[1], hole[2])) {
                falling = 0.55f;
                fallX = hole[0];
                fallY = hole[1];
                falls++;
                events.add(FALL);
                return true;
            }
        }
        for (int i = 0; i < maze.gems.size(); i++) {
            float[] gem = maze.gems.get(i);
            if (!taken[i] && near(gem[0], gem[1], 0.4f)) {
                taken[i] = true;
                gemCount++;
                events.add(GEM);
            }
        }
        if (maze.key != null && !hasKey && near(maze.key[0], maze.key[1], 0.4f)) {
            hasKey = true;
            events.add(KEY);
        }
        if (maze.portals != null) {
            for (int i = 0; i < 2; i++) {
                if (near(maze.portals[i][0], maze.portals[i][1], 0.22f)) {
                    if (portalRest <= 0) {
                        x = maze.portals[1 - i][0];
                        y = maze.portals[1 - i][1];
                        vx *= 0.3f;
                        vy *= 0.3f;
                        events.add(PORTAL);
                    }
                    // Stays switched off until the ball has rolled away.
                    portalRest = 0.25f;
                    break;
                }
            }
        }
        if (near(maze.cols - 0.5f, maze.rows - 0.5f, 0.3f)) {
            finished = true;
            events.add(WIN);
            return true;
        }
        return false;
    }

    /** Stars earned: 1 for finishing, 2 for beating par, 4 for every gem (a bit set). */
    public int stars() {
        if (!finished) {
            return 0;
        }
        int s = 1;
        if (time <= maze.par) {
            s |= 2;
        }
        if (gemCount == maze.gems.size()) {
            s |= 4;
        }
        return s;
    }
}
