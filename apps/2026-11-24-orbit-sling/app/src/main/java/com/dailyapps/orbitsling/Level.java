package com.dailyapps.orbitsling;

import java.util.Random;

/**
 * A procedurally generated, verified-solvable gravity puzzle. Probes land on planets and can hop
 * between them. Later levels add moons, wormholes, a drifting target and rotating shields.
 * The world clock only runs while the probe flies, so every shot is fully predictable.
 */
final class Level {
    static final float W = 1.4f;
    static final float DT = 0.01f;
    static final float SPEED = 4f;
    static final float MAXPULL = 0.45f;
    static final int MAXP = 6;
    static final int MAXM = 2;
    static final int MAXB = 2;
    private static final int SOLVER_CAP = 1500;
    private static final int BUCKETS = 12;
    static final int ORBIT_CAP = 6000;

    static final int FLYING = 0, TARGET = 1, LANDED = 2, LOST = 3, CRASHED = 5, STUCK = 6;

    interface Stop {
        boolean stop();
    }

    float h = 2.6f;
    float sx, sy, tx, ty;
    float tr = 0.055f;
    int n;
    int par = 1;
    int wins = 0;
    final float[] px = new float[MAXP];
    final float[] py = new float[MAXP];
    final float[] pr = new float[MAXP];
    final float[] pg = new float[MAXP];

    // moons: orbit a planet, pull the probe and destroy it on contact
    int mN;
    final int[] mParent = new int[MAXM];
    final float[] mDist = new float[MAXM];
    final float[] mR = new float[MAXM];
    final float[] mG = new float[MAXM];
    final float[] mW = new float[MAXM];
    final float[] mPh = new float[MAXM];

    // wormhole pair
    boolean worm;
    float wax, way, wbx, wby;
    float wr = 0.05f;

    // the lawn planet carrying the croquet hoop (the goal); the probe bounces off it
    float hx, hy, hr, hg, ha, hW;
    float hh = 0.09f;

    // rotating shield arcs; centre -1 = target anchor, otherwise planet index
    int bN;
    final int[] bC = new int[MAXB];
    final float[] bR = new float[MAXB];
    final float[] bGap = new float[MAXB];
    final float[] bW = new float[MAXB];
    final float[] bPh = new float[MAXB];
    static final float BELT_HALF = 0.011f;

    int boosts;

    float moonX(int i, float t) {
        return px[mParent[i]] + mDist[i] * (float) Math.cos(mPh[i] + mW[i] * t);
    }

    float moonY(int i, float t) {
        return py[mParent[i]] + mDist[i] * (float) Math.sin(mPh[i] + mW[i] * t);
    }

    /** Direction (radians) the hoop points out of the lawn planet at time t. */
    float hoopAngle(float t) {
        return ha + hW * t;
    }

    /** Point on the hoop's centre line, at height f (0 = ground, 1 = top of the arch). */
    float hoopX(float t, float f) {
        return hx + (hr + hh * f) * (float) Math.cos(hoopAngle(t));
    }

    float hoopY(float t, float f) {
        return hy + (hr + hh * f) * (float) Math.sin(hoopAngle(t));
    }

    float beltCX(int i) {
        return bC[i] < 0 ? hx : px[bC[i]];
    }

    float beltCY(int i) {
        return bC[i] < 0 ? hy : py[bC[i]];
    }

    /** Angle (radians) of the middle of belt i's gap at time t. */
    float beltGapAngle(int i, float t) {
        return bPh[i] + bW[i] * t;
    }

    boolean hasFeatures() {
        return mN > 0 || worm || hW != 0f || bN > 0;
    }

    /** The flying probe. step() returns FLYING, TARGET, LANDED, LOST or CRASHED. */
    static final class Probe {
        float x, y, vx, vy;
        float t;
        int steps;
        int landed = -1;
        boolean inWorm;
        boolean warped;
        boolean bounced;
        float bounceX, bounceY;

        void reset(float nx, float ny, float nvx, float nvy, float clock) {
            x = nx;
            y = ny;
            vx = nvx;
            vy = nvy;
            t = clock;
            steps = 0;
            landed = -1;
            inWorm = false;
            warped = false;
            bounced = false;
        }

        float speed() {
            return (float) Math.sqrt(vx * vx + vy * vy);
        }

        private static boolean crosses(float ax, float ay, float bx, float by,
                                       float cx, float cy, float dx, float dy) {
            float d1 = cross(cx, cy, dx, dy, ax, ay);
            float d2 = cross(cx, cy, dx, dy, bx, by);
            if ((d1 > 0f) == (d2 > 0f)) return false;
            float d3 = cross(ax, ay, bx, by, cx, cy);
            float d4 = cross(ax, ay, bx, by, dx, dy);
            return (d3 > 0f) != (d4 > 0f);
        }

        private static float cross(float ax, float ay, float bx, float by, float px, float py) {
            return (bx - ax) * (py - ay) - (by - ay) * (px - ax);
        }

        int step(Level l) {
            float ax = 0f;
            float ay = 0f;
            for (int i = 0; i < l.n; i++) {
                float dx = l.px[i] - x;
                float dy = l.py[i] - y;
                float d2 = dx * dx + dy * dy + 0.0004f;
                float inv = (float) (1.0 / (d2 * Math.sqrt(d2)));
                ax += l.pg[i] * dx * inv;
                ay += l.pg[i] * dy * inv;
            }
            for (int i = 0; i < l.mN; i++) {
                float dx = l.moonX(i, t) - x;
                float dy = l.moonY(i, t) - y;
                float d2 = dx * dx + dy * dy + 0.0004f;
                float inv = (float) (1.0 / (d2 * Math.sqrt(d2)));
                ax += l.mG[i] * dx * inv;
                ay += l.mG[i] * dy * inv;
            }
            {
                float dx = l.hx - x;
                float dy = l.hy - y;
                float d2 = dx * dx + dy * dy + 0.0004f;
                float inv = (float) (1.0 / (d2 * Math.sqrt(d2)));
                ax += l.hg * dx * inv;
                ay += l.hg * dy * inv;
            }
            vx += ax * DT;
            vy += ay * DT;
            float ox = x, oy = y;
            x += vx * DT;
            y += vy * DT;
            steps++;
            t += DT;
            warped = false;
            bounced = false;
            // through the hoop: the step crosses the hoop's centre line between ground and arch
            if (crosses(ox, oy, x, y, l.hoopX(t, 0f), l.hoopY(t, 0f), l.hoopX(t, 1f), l.hoopY(t, 1f))) return TARGET;
            {
                float dx = x - l.hx;
                float dy = y - l.hy;
                float d2 = dx * dx + dy * dy;
                if (d2 < l.hr * l.hr) {
                    float d = (float) Math.sqrt(d2);
                    if (d < 1e-5f) {
                        dx = 0f;
                        dy = -1f;
                        d = 1f;
                    }
                    float nx = dx / d, ny = dy / d;
                    x = l.hx + nx * (l.hr + 0.003f);
                    y = l.hy + ny * (l.hr + 0.003f);
                    float vn = vx * nx + vy * ny;
                    if (vn < 0f) {
                        float out = -vn * 0.6f;
                        if (out < 0.22f) return STUCK;
                        float tvx = vx - vn * nx, tvy = vy - vn * ny;
                        vx = tvx * 0.88f + nx * out;
                        vy = tvy * 0.88f + ny * out;
                        bounced = true;
                        bounceX = x;
                        bounceY = y;
                    }
                }
            }
            if (l.worm) {
                float da = (x - l.wax) * (x - l.wax) + (y - l.way) * (y - l.way);
                float db = (x - l.wbx) * (x - l.wbx) + (y - l.wby) * (y - l.wby);
                float r2 = l.wr * l.wr;
                if (da < r2 || db < r2) {
                    if (!inWorm) {
                        if (da < r2) {
                            x = l.wbx + (x - l.wax);
                            y = l.wby + (y - l.way);
                        } else {
                            x = l.wax + (x - l.wbx);
                            y = l.way + (y - l.wby);
                        }
                        inWorm = true;
                        warped = true;
                    }
                } else {
                    inWorm = false;
                }
            }
            for (int i = 0; i < l.n; i++) {
                float dx = x - l.px[i];
                float dy = y - l.py[i];
                float d2 = dx * dx + dy * dy;
                if (d2 < l.pr[i] * l.pr[i]) {
                    float d = (float) Math.sqrt(d2);
                    if (d < 1e-5f) {
                        dx = 0f;
                        dy = -1f;
                        d = 1f;
                    }
                    float rr = l.pr[i] + 0.004f;
                    x = l.px[i] + dx / d * rr;
                    y = l.py[i] + dy / d * rr;
                    vx = 0f;
                    vy = 0f;
                    landed = i;
                    return LANDED;
                }
            }
            for (int i = 0; i < l.mN; i++) {
                float dx = x - l.moonX(i, t);
                float dy = y - l.moonY(i, t);
                if (dx * dx + dy * dy < l.mR[i] * l.mR[i]) return CRASHED;
            }
            for (int i = 0; i < l.bN; i++) {
                float dx = x - l.beltCX(i);
                float dy = y - l.beltCY(i);
                float r = (float) Math.sqrt(dx * dx + dy * dy);
                if (Math.abs(r - l.bR[i]) < BELT_HALF) {
                    double rel = Math.atan2(dy, dx) - l.beltGapAngle(i, t);
                    rel = Math.IEEEremainder(rel, 2 * Math.PI);
                    if (Math.abs(rel) > l.bGap[i] / 2f) return CRASHED;
                }
            }
            if (x < -0.5f || x > W + 0.5f || y < -0.5f || y > l.h + 0.5f) return LOST;
            return FLYING;
        }
    }

    static int planetCount(int num) {
        if (num <= 3) return 3;
        if (num <= 8) return 4;
        if (num <= 40) return 5;
        return 6;
    }

    static int minPar(int num) {
        if (num <= 3) return 1;
        if (num <= 10) return 2;
        return 3;
    }

    static int maxWins(int num) {
        return Math.max(3, 60 - 2 * num);
    }

    static int boostsFor(int num) {
        if (num >= 40) return 2;
        if (num >= 20) return 1;
        return 0;
    }

    static Level make(int num, float height) {
        return make(num, height, num * 7919L + 13L);
    }

    /** Daily challenge: difficulty from the weekday, layout from the date. */
    static Level makeDaily(int yyyymmdd, int difficulty, float height) {
        return make(difficulty, height, yyyymmdd * 1000003L + 77L);
    }

    private static Level make(int num, float height, long seedBase) {
        Level best = null;
        Level last = null;
        for (int att = 0; att < 40; att++) {
            Level l = build(num, att, height, seedBase);
            last = l;
            if (l.n < 2) continue;
            int par = l.solve(num >= 2 && att < 28);
            if (par <= 0) continue;
            l.par = par;
            if (par >= minPar(num) && l.wins <= maxWins(num)) return l;
            if (best == null || par > best.par || (par == best.par && l.wins < best.wins)) best = l;
        }
        return best != null ? best : last;
    }

    private static Level build(int num, int att, float height, long seedBase) {
        Random r = new Random(seedBase + att * 104729L);
        Level l = new Level();
        l.h = height;
        l.sx = W * (0.07f + r.nextFloat() * 0.11f);
        l.sy = height * (0.14f + r.nextFloat() * 0.72f);
        l.tx = W * (0.80f + r.nextFloat() * 0.13f);
        l.ty = height * (0.14f + r.nextFloat() * 0.72f);
        l.tr = Math.max(0.042f, 0.065f - Math.min(num, 30) * 0.0008f);
        // lawn planet with the hoop, placed so the hoop's middle sits where the old target was
        l.hr = 0.05f + r.nextFloat() * 0.025f;
        l.hh = Math.max(0.07f, 0.1f - Math.min(num, 40) * 0.0006f);
        l.hg = 8f * l.hr * l.hr;
        boolean placed = false;
        for (int tries = 0; tries < 30 && !placed; tries++) {
            double a = tries < 25 ? r.nextDouble() * 2 * Math.PI : Math.PI;
            float off = l.hr + l.hh * 0.5f;
            float cx = l.tx - (float) Math.cos(a) * off;
            float cy = l.ty - (float) Math.sin(a) * off;
            float m = l.hr + 0.03f;
            if (cx < m || cx > W - m || cy < m || cy > height - m) continue;
            if (dist(cx, cy, l.sx, l.sy) < l.hr + 0.2f) continue;
            l.hx = cx;
            l.hy = cy;
            l.ha = (float) a;
            placed = true;
        }
        if (!placed) {
            l.ha = (float) Math.PI;
            l.hx = l.tx + l.hr + l.hh * 0.5f;
            l.hy = l.ty;
        }
        int count = planetCount(num);
        for (int i = 0; i < count; i++) {
            for (int tries = 0; tries < 40; tries++) {
                float rad = 0.04f + r.nextFloat() * 0.05f;
                float x;
                float y;
                if (i == 0) {
                    float mx = (l.sx + l.tx) / 2f;
                    float my = (l.sy + l.ty) / 2f;
                    float dx = l.tx - l.sx;
                    float dy = l.ty - l.sy;
                    float len = (float) Math.sqrt(dx * dx + dy * dy);
                    float off = (r.nextFloat() - 0.5f) * 0.5f;
                    x = mx + (-dy / len) * off;
                    y = my + (dx / len) * off;
                } else {
                    x = W * (0.14f + r.nextFloat() * 0.72f);
                    y = height * (0.10f + r.nextFloat() * 0.80f);
                }
                boolean ok = dist(x, y, l.sx, l.sy) > rad + 0.12f && dist(x, y, l.hx, l.hy) > rad + l.hr + l.hh + 0.07f;
                for (int j = 0; j < l.n && ok; j++) {
                    if (dist(x, y, l.px[j], l.py[j]) < rad + l.pr[j] + 0.09f) ok = false;
                }
                if (!ok) continue;
                float g = 11f * rad * rad;
                if (i >= 1 && num >= 5 && r.nextFloat() < 0.35f) g = -g * 0.8f;
                l.px[l.n] = x;
                l.py[l.n] = y;
                l.pr[l.n] = rad;
                l.pg[l.n] = g;
                l.n++;
                break;
            }
        }
        l.boosts = boostsFor(num);
        if (num >= 9 && att < 30) addFeatures(l, num, r);
        return l;
    }

    private static void addFeatures(Level l, int num, Random r) {
        int budget = num < 28 ? 2 : 3;
        boolean wantMove = num == 18 || (num > 18 && r.nextFloat() < 0.4f);
        boolean wantShield = num == 23 || (num > 23 && r.nextFloat() < 0.4f);
        boolean wantWorm = num == 9 || (num > 9 && r.nextFloat() < (num < 13 ? 0.4f : 0.35f));
        int wantMoons = 0;
        if (num == 13) wantMoons = 1;
        else if (num > 13 && r.nextFloat() < 0.45f) wantMoons = (num >= 30 && r.nextFloat() < 0.3f) ? 2 : 1;
        boolean wantPlanetBelt = num >= 35 && r.nextFloat() < 0.3f;

        // spinning lawn planet carries the hoop round
        if (wantMove && budget > 0) {
            l.hW = (0.25f + r.nextFloat() * 0.35f) * (r.nextBoolean() ? 1f : -1f);
            budget--;
        }
        // shield around the lawn planet
        if (wantShield && budget > 0) {
            float rad = l.hr + l.hh + 0.05f + r.nextFloat() * 0.02f;
            boolean ok = dist(l.hx, l.hy, l.sx, l.sy) > rad + 0.05f;
            for (int j = 0; j < l.n; j++)
                if (dist(l.hx, l.hy, l.px[j], l.py[j]) < rad + l.pr[j] + 0.03f) ok = false;
            if (ok) {
                int b = l.bN++;
                l.bC[b] = -1;
                l.bR[b] = rad;
                l.bGap[b] = (float) Math.toRadians(80 + r.nextFloat() * 40 - Math.min(20, (num - 23) * 0.6f));
                l.bW[b] = (0.35f + r.nextFloat() * 0.5f) * (r.nextBoolean() ? 1f : -1f);
                l.bPh[b] = (float) (r.nextFloat() * 2 * Math.PI);
                budget--;
            }
        }
        // wormhole pair
        if (wantWorm && budget > 0) {
            for (int tries = 0; tries < 40; tries++) {
                float ax = W * (0.22f + r.nextFloat() * 0.25f);
                float ay = l.h * (0.1f + r.nextFloat() * 0.8f);
                float bx = W * (0.5f + r.nextFloat() * 0.3f);
                float by = l.h * (0.1f + r.nextFloat() * 0.8f);
                if (!clear(l, ax, ay, l.wr + 0.06f) || !clear(l, bx, by, l.wr + 0.06f)) continue;
                if (dist(ax, ay, bx, by) < 0.4f) continue;
                l.worm = true;
                l.wax = ax;
                l.way = ay;
                l.wbx = bx;
                l.wby = by;
                budget--;
                break;
            }
        }
        // moons
        for (int m = 0; m < wantMoons && budget > 0 && l.mN < MAXM; m++) {
            for (int tries = 0; tries < 20; tries++) {
                int p = r.nextInt(l.n);
                if (l.pg[p] <= 0f) continue;
                boolean used = false;
                for (int k = 0; k < l.mN; k++) if (l.mParent[k] == p) used = true;
                if (used) continue;
                float mr = 0.022f + r.nextFloat() * 0.008f;
                float d = l.pr[p] + 0.07f + r.nextFloat() * 0.07f;
                float reach = d + mr + 0.05f;
                boolean ok = dist(l.px[p], l.py[p], l.sx, l.sy) > reach + 0.04f
                        && dist(l.px[p], l.py[p], l.hx, l.hy) > reach + l.hr + l.hh;
                for (int j = 0; j < l.n && ok; j++)
                    if (j != p && dist(l.px[p], l.py[p], l.px[j], l.py[j]) < reach + l.pr[j]) ok = false;
                if (ok && l.worm && (dist(l.px[p], l.py[p], l.wax, l.way) < reach + l.wr
                        || dist(l.px[p], l.py[p], l.wbx, l.wby) < reach + l.wr)) ok = false;
                if (!ok) continue;
                int k = l.mN++;
                l.mParent[k] = p;
                l.mDist[k] = d;
                l.mR[k] = mr;
                l.mG[k] = 11f * mr * mr * 1.5f;
                l.mW[k] = (0.7f + r.nextFloat() * 0.8f) * (r.nextBoolean() ? 1f : -1f);
                l.mPh[k] = (float) (r.nextFloat() * 2 * Math.PI);
                break;
            }
            if (l.mN > m) budget--;
        }
        // asteroid arc guarding a planet
        if (wantPlanetBelt && budget > 0 && l.bN < MAXB) {
            for (int tries = 0; tries < 10; tries++) {
                int p = r.nextInt(l.n);
                boolean moon = false;
                for (int k = 0; k < l.mN; k++) if (l.mParent[k] == p) moon = true;
                if (moon) continue;
                float rad = l.pr[p] + 0.045f;
                if (dist(l.px[p], l.py[p], l.sx, l.sy) < rad + 0.05f) continue;
                int b = l.bN++;
                l.bC[b] = p;
                l.bR[b] = rad;
                l.bGap[b] = (float) Math.toRadians(150 + r.nextFloat() * 60);
                l.bW[b] = (0.4f + r.nextFloat() * 0.5f) * (r.nextBoolean() ? 1f : -1f);
                l.bPh[b] = (float) (r.nextFloat() * 2 * Math.PI);
                break;
            }
        }
    }

    private static boolean clear(Level l, float x, float y, float rad) {
        if (dist(x, y, l.sx, l.sy) < rad + 0.06f) return false;
        if (dist(x, y, l.hx, l.hy) < rad + l.hr + l.hh + 0.06f) return false;
        for (int j = 0; j < l.n; j++) if (dist(x, y, l.px[j], l.py[j]) < rad + l.pr[j] + 0.03f) return false;
        return true;
    }

    private static float dist(float ax, float ay, float bx, float by) {
        float dx = ax - bx;
        float dy = ay - by;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private int run(Probe p, float x, float y, float vx, float vy, float clock) {
        p.reset(x, y, vx, vy, clock);
        int st = FLYING;
        while (st == FLYING) {
            st = p.step(this);
            if (st == FLYING && p.steps >= SOLVER_CAP) return 4;
        }
        return st;
    }

    private boolean wins(Probe p, float x, float y, float clock, double ang, float v) {
        return run(p, x, y, (float) (Math.cos(ang) * v), (float) (Math.sin(ang) * v), clock) == TARGET;
    }

    /**
     * Breadth-first search over shots and planet landings. Returns the minimum number of shots
     * (robust to small aiming errors), or 0 if no solution was found.
     */
    private int solve(boolean rejectDirect) {
        Probe p = new Probe();
        if (rejectDirect) {
            double ang = Math.atan2(ty - sy, tx - sx);
            for (int k = 0; k < 10; k++) {
                if (wins(p, sx, sy, 0f, ang, (0.08f + 0.03f * k) * SPEED)) return 0;
            }
        }
        int maxNodes = 1 + n * BUCKETS;
        float[] nx = new float[maxNodes];
        float[] ny = new float[maxNodes];
        float[] nt = new float[maxNodes];
        int[] depth = new int[maxNodes];
        boolean[][] seen = new boolean[n][BUCKETS];
        int count = 1;
        nx[0] = sx;
        ny[0] = sy;
        int stepsDeg = 72;
        int found = 0;
        wins = 0;
        for (int head = 0; head < count; head++) {
            if (found > 0 && depth[head] >= found) break;
            if (depth[head] >= 4) continue;
            for (int a = 0; a < stepsDeg; a++) {
                double ang = a * 2.0 * Math.PI / stepsDeg;
                for (int k = 0; k < 6; k++) {
                    float v = (0.08f + 0.054f * k) * SPEED;
                    int st = run(p, nx[head], ny[head], (float) (Math.cos(ang) * v), (float) (Math.sin(ang) * v), nt[head]);
                    if (st == TARGET) {
                        double d = 0.035;
                        if (wins(p, nx[head], ny[head], nt[head], ang + d, v) && wins(p, nx[head], ny[head], nt[head], ang - d, v)) {
                            found = depth[head] + 1;
                            wins++;
                        }
                    } else if (st == LANDED && count < maxNodes && found == 0) {
                        int pl = p.landed;
                        double la = Math.atan2(p.y - py[pl], p.x - px[pl]);
                        int b = (int) (((la + Math.PI) / (2 * Math.PI)) * BUCKETS);
                        if (b >= BUCKETS) b = BUCKETS - 1;
                        if (b < 0) b = 0;
                        if (!seen[pl][b]) {
                            seen[pl][b] = true;
                            nx[count] = p.x;
                            ny[count] = p.y;
                            nt[count] = p.t;
                            depth[count] = depth[head] + 1;
                            count++;
                        }
                    }
                }
            }
        }
        return found;
    }

    private int flightScore(Probe p, float x, float y, float vx, float vy, float clock) {
        p.reset(x, y, vx, vy, clock);
        while (true) {
            int st = p.step(this);
            if (st == TARGET) return 0;
            if (st != FLYING) return p.steps;
            if (p.steps >= ORBIT_CAP) return ORBIT_CAP;
        }
    }

    /**
     * Searches for a launch velocity from (x, y) that keeps the probe flying as long as possible
     * (reaching ORBIT_CAP means a stable orbit or endless loop). Returns {vx, vy, steps} or null.
     */
    float[] findOrbit(float x, float y, float clock, long deadline, Stop stop) {
        Probe p = new Probe();
        int best = -1;
        float bvx = 0f;
        float bvy = 0f;
        for (int a = 0; a < 120; a++) {
            double ang = a * 2.0 * Math.PI / 120;
            for (int k = 0; k < 10; k++) {
                float v = (0.08f + 0.041f * k) * SPEED;
                float vx = (float) (Math.cos(ang) * v);
                float vy = (float) (Math.sin(ang) * v);
                int sc = flightScore(p, x, y, vx, vy, clock);
                if (sc > best) {
                    best = sc;
                    bvx = vx;
                    bvy = vy;
                    if (best >= ORBIT_CAP) return new float[]{bvx, bvy, best};
                }
            }
            if (stop.stop() || System.currentTimeMillis() > deadline) break;
        }
        Random r = new Random(7);
        float minV = 0.08f * SPEED;
        float maxV = MAXPULL * SPEED;
        while (!stop.stop() && System.currentTimeMillis() < deadline) {
            float vx;
            float vy;
            if (best > 0 && r.nextInt(10) < 7) {
                double ang = Math.atan2(bvy, bvx) + r.nextGaussian() * (r.nextBoolean() ? 0.03 : 0.003);
                double mag = Math.sqrt(bvx * bvx + bvy * bvy) * (1.0 + r.nextGaussian() * (r.nextBoolean() ? 0.03 : 0.003));
                mag = Math.max(minV, Math.min(maxV, mag));
                vx = (float) (Math.cos(ang) * mag);
                vy = (float) (Math.sin(ang) * mag);
            } else {
                double ang = r.nextDouble() * 2.0 * Math.PI;
                double mag = minV + r.nextDouble() * (maxV - minV);
                vx = (float) (Math.cos(ang) * mag);
                vy = (float) (Math.sin(ang) * mag);
            }
            int sc = flightScore(p, x, y, vx, vy, clock);
            if (sc > best) {
                best = sc;
                bvx = vx;
                bvy = vy;
                if (best >= ORBIT_CAP) break;
            }
        }
        if (best <= 0) return null;
        return new float[]{bvx, bvy, best};
    }

    private int winScore(Probe p, float x, float y, float vx, float vy, float clock) {
        p.reset(x, y, vx, vy, clock);
        while (true) {
            int st = p.step(this);
            if (st == TARGET) return p.steps;
            if (st != FLYING) return 0;
            if (p.steps >= ORBIT_CAP) return 0;
        }
    }

    /**
     * Searches for a launch velocity from (x, y) that reaches the target after the longest possible
     * flight. Returns {vx, vy, steps} or null if no shot from here hits the target.
     */
    float[] findLongShot(float x, float y, float clock, long deadline, Stop stop) {
        Probe p = new Probe();
        int best = 0;
        float bvx = 0f;
        float bvy = 0f;
        for (int a = 0; a < 180; a++) {
            double ang = a * 2.0 * Math.PI / 180;
            for (int k = 0; k < 14; k++) {
                float v = (0.08f + 0.0285f * k) * SPEED;
                float vx = (float) (Math.cos(ang) * v);
                float vy = (float) (Math.sin(ang) * v);
                int sc = winScore(p, x, y, vx, vy, clock);
                if (sc > best) {
                    best = sc;
                    bvx = vx;
                    bvy = vy;
                }
            }
            if (stop.stop() || System.currentTimeMillis() > deadline) break;
        }
        Random r = new Random(11);
        float minV = 0.08f * SPEED;
        float maxV = MAXPULL * SPEED;
        while (!stop.stop() && System.currentTimeMillis() < deadline) {
            float vx;
            float vy;
            if (best > 0 && r.nextInt(10) < 8) {
                double sa = r.nextInt(3) == 0 ? 0.02 : (r.nextBoolean() ? 0.004 : 0.0007);
                double ang = Math.atan2(bvy, bvx) + r.nextGaussian() * sa;
                double mag = Math.sqrt(bvx * bvx + bvy * bvy) * (1.0 + r.nextGaussian() * sa);
                mag = Math.max(minV, Math.min(maxV, mag));
                vx = (float) (Math.cos(ang) * mag);
                vy = (float) (Math.sin(ang) * mag);
            } else {
                double ang = r.nextDouble() * 2.0 * Math.PI;
                double mag = minV + r.nextDouble() * (maxV - minV);
                vx = (float) (Math.cos(ang) * mag);
                vy = (float) (Math.sin(ang) * mag);
            }
            int sc = winScore(p, x, y, vx, vy, clock);
            if (sc > best) {
                best = sc;
                bvx = vx;
                bvy = vy;
            }
        }
        if (best <= 0) return null;
        return new float[]{bvx, bvy, best};
    }
}
