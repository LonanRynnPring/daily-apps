package com.dailyapps.sandfall;

import java.util.Random;

import static com.dailyapps.sandfall.E.*;

/** Ready-made worlds to play with. */
final class Scenes {
    private Scenes() {}

    static final String[] NAMES = {"Volcano", "Hourglass (try Tilt)", "Garden", "Circuit & fuses", "Waterfall", "Layered liquids"};

    private static Sim s;
    private static final Random R = new Random();

    static void build(Sim sim, int which) {
        s = sim;
        sim.clear();
        switch (which) {
            case 0: volcano(); break;
            case 1: hourglass(); break;
            case 2: garden(); break;
            case 3: circuit(); break;
            case 4: waterfall(); break;
            default: layers(); break;
        }
    }

    private static void put(int x, int y, int t) {
        if (s.in(x, y)) s.set(y * s.gw + x, t);
    }

    private static int at(int x, int y) {
        return s.type(x, y);
    }

    private static void rect(int x0, int y0, int x1, int y1, int t) {
        for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
            for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) put(x, y, t);
    }

    private static void circle(int cx, int cy, int r, int t) {
        for (int dy = -r; dy <= r; dy++)
            for (int dx = -r; dx <= r; dx++)
                if (dx * dx + dy * dy <= r * r) put(cx + dx, cy + dy, t);
    }

    private static void line(int x0, int y0, int x1, int y1, int t, int thick) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int k = 0; k <= n; k++) {
            int x = x0 + Math.round((x1 - x0) * k / (float) Math.max(1, n));
            int y = y0 + Math.round((y1 - y0) * k / (float) Math.max(1, n));
            if (thick <= 1) put(x, y, t);
            else rect(x, y, x + thick - 1, y + thick - 1, t);
        }
    }

    private static void cloneOf(int x, int y, int t) {
        if (!s.in(x, y)) return;
        int i = y * s.gw + x;
        s.set(i, CLONE);
        s.life[i] = (byte) t;
    }

    private static void tree(int x, int ground, int h) {
        rect(x, ground - h, x + 1, ground - 1, WOOD);
        circle(x, ground - h - 3, 4, PLANT);
    }

    private static void volcano() {
        int w = s.gw, h = s.gh, cx = w / 2;
        int base = h - 1, peak = h * 45 / 100;
        for (int y = peak; y <= base; y++) {
            int hw = (int) ((y - peak) * 1.15f) + 3;
            rect(cx - hw, y, cx + hw, y, STONE);
        }
        // magma chamber and vent
        circle(cx, base - h / 10, h / 12, LAVA);
        rect(cx - 2, peak, cx + 2, base - h / 10, LAVA);
        cloneOf(cx, base - h / 10 + h / 12 - 1, LAVA);
        // snow cap
        for (int x = 0; x < w; x++) {
            for (int y = peak; y < peak + h / 8; y++) {
                if (at(x, y) == STONE && at(x, y - 1) == EMPTY && Math.abs(x - cx) > 4) {
                    put(x, y - 1, SNOW);
                    put(x, y - 2, SNOW);
                    break;
                }
            }
        }
        // lake on the right, village on the left
        rect(w - w / 5, base - h / 10, w - 1, base, WATER);
        rect(w - w / 5 - 1, base - h / 10, w - w / 5 - 1, base, STONE);
        for (int k = 0; k < 3; k++) tree(4 + k * 8, base, 8 + R.nextInt(5));
        rect(0, base, w - 1, base, STONE);
    }

    private static void hourglass() {
        int w = s.gw, h = s.gh, cx = w / 2;
        int top = h / 10, bot = h - h / 10, mid = (top + bot) / 2;
        int maxW = Math.min(w / 2 - 4, (bot - top) / 3);
        int neck = 2;
        for (int y = top; y <= bot; y++) {
            float f = Math.abs(y - mid) / (float) (mid - top);
            int hw = neck + (int) (maxW * f);
            put(cx - hw - 1, y, GLASS);
            put(cx - hw - 2, y, GLASS);
            put(cx + hw + 1, y, GLASS);
            put(cx + hw + 2, y, GLASS);
            if (y < mid - 2 && y > top + 3) rect(cx - hw, y, cx + hw, y, SAND);
        }
        rect(cx - maxW - 5, top - 2, cx + maxW + 5, top - 1, WOOD);
        rect(cx - maxW - 5, bot + 1, cx + maxW + 5, bot + 2, WOOD);
    }

    private static void garden() {
        int w = s.gw, h = s.gh;
        int ground = h - h / 5;
        for (int x = 0; x < w; x++) {
            int bump = (int) (3 * Math.sin(x / 9.0)) + 2;
            rect(x, ground - bump, x, h - 1, DIRT);
            rect(x, h - h / 12, x, h - 1, STONE);
        }
        for (int k = 0; k < 6; k++) circle(R.nextInt(w), ground + 4, 3, MUD);
        // pond
        int px = w * 2 / 3;
        for (int x = px; x < px + w / 5 && x < w; x++)
            for (int y = ground - 4; y < ground + 5; y++) put(x, y, (y > ground + 3) ? STONE : WATER);
        // seeds on the soil
        for (int k = 0; k < w / 6; k++) {
            int x = 2 + R.nextInt(w - 4);
            put(x, ground - 12 - R.nextInt(10), SEED);
        }
        // rain cloud
        for (int k = 0; k < 3; k++) cloneOf(w / 6 + k * 6, h / 8, WATER);
        rect(w / 6 - 3, h / 8 - 2, w / 6 + 16, h / 8 - 2, WALL);
        tree(w / 12, ground - 2, 14);
    }

    private static void circuit() {
        int w = s.gw, h = s.gh;
        int floor = h - 2;
        rect(0, floor, w - 1, h - 1, WALL);
        // battery
        rect(3, h / 2 - 4, 8, h / 2 + 4, BATTERY);
        int wy = h / 2;
        line(9, wy, w - 6, wy, METAL, 1);
        // branch 1: gunpowder pile
        int b1 = w / 4;
        line(b1, wy, b1, floor - 10, METAL, 1);
        for (int y = floor - 9; y < floor; y++) rect(b1 - (y - floor + 10), y, b1 + (y - floor + 10), y, GUNPOWDER);
        // branch 2: wooden hut
        int b2 = w / 2;
        line(b2, wy, b2, floor - 16, METAL, 1);
        rect(b2 - 8, floor - 15, b2 + 8, floor - 1, WOOD);
        rect(b2 - 5, floor - 12, b2 + 5, floor - 4, EMPTY);
        // branch 3: nitro in a glass flask
        int b3 = w * 3 / 4;
        line(b3, wy, b3, floor - 12, METAL, 1);
        rect(b3 - 6, floor - 11, b3 + 6, floor - 1, GLASS);
        rect(b3 - 5, floor - 10, b3 + 5, floor - 1, NITRO);
        // gas pocket above the wire end
        rect(w - 18, wy - 14, w - 4, wy - 14, WALL);
        rect(w - 18, wy - 14, w - 18, wy - 2, WALL);
        rect(w - 4, wy - 14, w - 4, wy - 2, WALL);
        rect(w - 17, wy - 13, w - 5, wy - 6, GAS);
        // stone walls to protect the battery
        rect(0, wy - 8, 12, wy - 7, WALL);
        rect(0, wy + 7, 12, wy + 8, WALL);
        // gaps in the wire to be bridged by the user
        put(b1 + (b2 - b1) / 2, wy, EMPTY);
        put(b1 + (b2 - b1) / 2 + 1, wy, EMPTY);
    }

    private static void waterfall() {
        int w = s.gw, h = s.gh;
        int cliffTop = h / 3;
        rect(0, cliffTop, w / 3, h - 1, STONE);
        rect(w / 3, h - h / 6, w - 1, h - 1, STONE);
        for (int k = 0; k < 4; k++) circle(w / 3 + 10 + k * 12, h - h / 6, 4, STONE);
        cloneOf(2, cliffTop - 1, WATER);
        cloneOf(3, cliffTop - 1, WATER);
        put(2, cliffTop - 2, WATER);
        put(3, cliffTop - 2, WATER);
        rect(w - 3, h - h / 6 - 6, w - 1, h - h / 6, VOID);
        rect(w / 2, h - h / 6 - 20, w / 2 + 8, h - h / 6 - 12, ICE);
        for (int k = 0; k < 4; k++) tree(6 + k * (w / 14), cliffTop, 6 + R.nextInt(6));
        for (int x = w / 3 + 2; x < w - 4; x += 3) put(x, h - h / 6 - 30, OIL);
    }

    private static void layers() {
        int w = s.gw, h = s.gh;
        int x0 = w / 6, x1 = w - w / 6, y0 = h / 4, y1 = h - 4;
        rect(x0 - 2, y0, x0 - 1, y1 + 2, GLASS);
        rect(x1 + 1, y0, x1 + 2, y1 + 2, GLASS);
        rect(x0 - 2, y1 + 1, x1 + 2, y1 + 2, GLASS);
        int band = (y1 - y0) / 4;
        int[] order = {SALTWATER, OIL, WATER, NITRO};
        // drop them in mixed order so they sort themselves out by density
        for (int k = 0; k < order.length; k++) rect(x0, y0 + k * band, x1, y0 + (k + 1) * band - 1, order[k]);
        for (int k = 0; k < 15; k++) put(x0 + R.nextInt(x1 - x0), y0 - 5 - R.nextInt(10), SAND);
        for (int k = 0; k < 15; k++) put(x0 + R.nextInt(x1 - x0), y0 - 5 - R.nextInt(10), ASH);
    }
}
