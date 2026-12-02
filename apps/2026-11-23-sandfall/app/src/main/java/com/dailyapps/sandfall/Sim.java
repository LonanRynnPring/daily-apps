package com.dailyapps.sandfall;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Random;

import static com.dailyapps.sandfall.E.*;

/** Cellular-automaton falling-sand simulation with directional gravity. */
final class Sim {
    // 8 directions, index 0 = down, then counter-clockwise on screen: down-right, right, up-right, up, ...
    static final int[] DX = {0, 1, 1, 1, 0, -1, -1, -1};
    static final int[] DY = {1, 1, 0, -1, -1, -1, 0, 1};
    static final int[] N4X = {1, -1, 0, 0};
    static final int[] N4Y = {0, 0, 1, -1};

    final int gw, gh;
    final byte[] grid, life, shade;
    final int[] stamp;
    int stampId = 1;
    int gdir = 0;
    int frame = 0;
    boolean boomFlag = false;
    final Random rnd = new Random();

    Sim(int w, int h) {
        gw = w;
        gh = h;
        grid = new byte[w * h];
        life = new byte[w * h];
        shade = new byte[w * h];
        stamp = new int[w * h];
    }

    boolean in(int x, int y) {
        return x >= 0 && y >= 0 && x < gw && y < gh;
    }

    int type(int x, int y) {
        return in(x, y) ? grid[y * gw + x] : WALL;
    }

    void clear() {
        Arrays.fill(grid, (byte) 0);
        Arrays.fill(life, (byte) 0);
    }

    int count() {
        int n = 0;
        for (byte b : grid) if (b != 0) n++;
        return n;
    }

    /** Places a fresh cell of type t. */
    void set(int i, int t) {
        grid[i] = (byte) t;
        shade[i] = (byte) rnd.nextInt(256);
        stamp[i] = stampId;
        switch (t) {
            case FIRE: life[i] = (byte) (20 + rnd.nextInt(30)); shade[i] = 0; break;
            case SMOKE: life[i] = (byte) (50 + rnd.nextInt(60)); break;
            case ELEC: life[i] = 3; shade[i] = 0; break;
            default: life[i] = 0;
        }
    }

    void setFire(int i, int lifeV, boolean leavesAsh) {
        grid[i] = FIRE;
        life[i] = (byte) Math.max(1, Math.min(120, lifeV));
        shade[i] = (byte) (leavesAsh ? 1 : 0);
        stamp[i] = stampId;
    }

    void ignite(int j) {
        int t = grid[j];
        if (t == GAS) {
            setFire(j, 5 + rnd.nextInt(8), false);
        } else {
            boolean ash = t == WOOD || t == PLANT || t == COAL || t == SEED || t == FLOWER;
            setFire(j, BURNLIFE[t] / 2 + rnd.nextInt(Math.max(1, BURNLIFE[t])), ash);
            if (t == WOOD && rnd.nextInt(3) == 0) shade[j] = 2; // leaves charcoal
        }
    }

    void swap(int a, int b) {
        byte g = grid[a]; grid[a] = grid[b]; grid[b] = g;
        byte l = life[a]; life[a] = life[b]; life[b] = l;
        byte s = shade[a]; shade[a] = shade[b]; shade[b] = s;
        stamp[a] = stampId;
        stamp[b] = stampId;
    }

    boolean canDisplace(int a, int b) {
        if (b == EMPTY) return true;
        int ka = KIND[a], kb = KIND[b];
        if (ka != K_POWDER && ka != K_LIQUID) return false;
        if (kb == K_GAS || kb == K_FIRE) return true;
        if (kb == K_LIQUID && DENS[a] > DENS[b]) return rnd.nextInt(ka == K_POWDER ? 2 : 3) == 0;
        return false;
    }

    boolean tryMove(int i, int x, int y, int d) {
        int nx = x + DX[d], ny = y + DY[d];
        if (!in(nx, ny)) return false;
        int j = ny * gw + nx;
        if (canDisplace(grid[i], grid[j])) {
            swap(i, j);
            return true;
        }
        return false;
    }

    /** Random 4-neighbour index with type t, or -1. */
    int findN(int x, int y, int t) {
        int s = rnd.nextInt(4);
        for (int k = 0; k < 4; k++) {
            int d = (s + k) & 3;
            int nx = x + N4X[d], ny = y + N4Y[d];
            if (in(nx, ny) && grid[ny * gw + nx] == t) return ny * gw + nx;
        }
        return -1;
    }

    int findHot(int x, int y) {
        for (int d = 0; d < 4; d++) {
            int nx = x + N4X[d], ny = y + N4Y[d];
            if (in(nx, ny) && HOT[grid[ny * gw + nx]]) return ny * gw + nx;
        }
        return -1;
    }

    /** A random 4-neighbour index (any type), or -1 at the edge. */
    int randN(int x, int y) {
        int d = rnd.nextInt(4);
        int nx = x + N4X[d], ny = y + N4Y[d];
        return in(nx, ny) ? ny * gw + nx : -1;
    }

    boolean powder(int i, int x, int y, int diag) {
        int g = gdir;
        if (tryMove(i, x, y, g)) return true;
        if (diag > 0 && rnd.nextInt(diag) == 0) {
            boolean f = rnd.nextBoolean();
            int d1 = f ? (g + 1) & 7 : (g + 7) & 7, d2 = f ? (g + 7) & 7 : (g + 1) & 7;
            if (tryMove(i, x, y, d1)) return true;
            if (tryMove(i, x, y, d2)) return true;
        }
        return false;
    }

    boolean liquid(int i, int x, int y, int spread) {
        int g = gdir;
        if (tryMove(i, x, y, g)) return true;
        boolean f = rnd.nextBoolean();
        int d1 = f ? (g + 1) & 7 : (g + 7) & 7, d2 = f ? (g + 7) & 7 : (g + 1) & 7;
        if (tryMove(i, x, y, d1)) return true;
        if (tryMove(i, x, y, d2)) return true;
        int s1 = f ? (g + 2) & 7 : (g + 6) & 7, s2 = f ? (g + 6) & 7 : (g + 2) & 7;
        if (flow(i, x, y, s1, spread)) return true;
        return flow(i, x, y, s2, spread);
    }

    boolean flow(int i, int x, int y, int d, int spread) {
        int best = -1;
        int cx = x, cy = y;
        for (int k = 1; k <= spread; k++) {
            cx += DX[d];
            cy += DY[d];
            if (!in(cx, cy)) break;
            int j = cy * gw + cx;
            if (grid[j] != EMPTY) break;
            best = j;
            // stop at a drop so liquid falls instead of skimming over holes
            int bx = cx + DX[gdir], by = cy + DY[gdir];
            if (in(bx, by) && grid[by * gw + bx] == EMPTY) break;
        }
        if (best >= 0) {
            swap(i, best);
            return true;
        }
        return false;
    }

    boolean gas(int i, int x, int y) {
        int up = (gdir + 4) & 7;
        int r = rnd.nextInt(6);
        if (r < 3) {
            if (tryGas(i, x, y, up)) return true;
            boolean f = rnd.nextBoolean();
            if (tryGas(i, x, y, f ? (up + 1) & 7 : (up + 7) & 7)) return true;
        }
        boolean f = rnd.nextBoolean();
        return tryGas(i, x, y, f ? (up + 2) & 7 : (up + 6) & 7);
    }

    boolean tryGas(int i, int x, int y, int d) {
        int nx = x + DX[d], ny = y + DY[d];
        if (!in(nx, ny)) return false;
        int j = ny * gw + nx;
        if (grid[j] == EMPTY) {
            swap(i, j);
            return true;
        }
        return false;
    }

    void step() {
        stampId++;
        if (stampId == Integer.MAX_VALUE) {
            stampId = 1;
            Arrays.fill(stamp, 0);
        }
        int gx = DX[gdir], gy = DY[gdir];
        boolean alt = (frame & 1) == 0;
        boolean yRev = gy > 0 || (gy == 0 && alt);
        boolean xRev = gx > 0 || (gx == 0 && alt);
        for (int yy = 0; yy < gh; yy++) {
            int y = yRev ? gh - 1 - yy : yy;
            int row = y * gw;
            for (int xx = 0; xx < gw; xx++) {
                int x = xRev ? gw - 1 - xx : xx;
                int i = row + x;
                int t = grid[i];
                if (t == EMPTY || t == STONE || t == WALL || t == GLASS || t == FLOWER || stamp[i] == stampId) continue;
                update(i, x, y, t);
            }
        }
        frame++;
    }

    private void update(int i, int x, int y, int t) {
        int j;
        switch (t) {
            case SAND:
                if (rnd.nextInt(60) == 0 && findN(x, y, LAVA) >= 0) { set(i, GLASS); return; }
                powder(i, x, y, 1);
                break;
            case DIRT:
                j = findN(x, y, WATER);
                if (j >= 0 && rnd.nextInt(30) == 0) { set(j, EMPTY); set(i, MUD); return; }
                powder(i, x, y, 3);
                break;
            case MUD:
                if (rnd.nextInt(25) == 0 && findHot(x, y) >= 0) { set(i, DIRT); return; }
                if (rnd.nextInt(3) == 0) powder(i, x, y, 6);
                break;
            case SALT:
                j = findN(x, y, WATER);
                if (j >= 0 && rnd.nextInt(15) == 0) { set(j, SALTWATER); set(i, EMPTY); return; }
                j = findN(x, y, ICE);
                if (j >= 0 && rnd.nextInt(60) == 0) { set(j, SALTWATER); set(i, EMPTY); return; }
                j = findN(x, y, SNOW);
                if (j >= 0 && rnd.nextInt(25) == 0) { set(j, WATER); return; }
                powder(i, x, y, 1);
                break;
            case SNOW:
                if (findHot(x, y) >= 0 && rnd.nextInt(3) == 0) { set(i, WATER); return; }
                if (findN(x, y, STEAM) >= 0 && rnd.nextInt(30) == 0) { set(i, WATER); return; }
                if (findN(x, y, SALTWATER) >= 0 && rnd.nextInt(30) == 0) { set(i, WATER); return; }
                if (findN(x, y, WATER) >= 0 && rnd.nextInt(400) == 0) { set(i, WATER); return; }
                if (rnd.nextInt(2) == 0) powder(i, x, y, 2);
                break;
            case GRAVEL:
                powder(i, x, y, 4);
                break;
            case ASH:
                if (rnd.nextInt(2) == 0) powder(i, x, y, 2);
                break;
            case COAL:
                powder(i, x, y, 3);
                break;
            case GUNPOWDER:
                if (findHot(x, y) >= 0) { explode(x, y, 4); return; }
                powder(i, x, y, 1);
                break;
            case SEED:
                if (!powder(i, x, y, 2)) {
                    int bx = x + DX[gdir], by = y + DY[gdir];
                    int below = type(bx, by);
                    boolean wet = findN(x, y, WATER) >= 0;
                    int chance = below == MUD ? 8 : below == DIRT ? (wet ? 6 : 40) : below == SAND ? 150 : 0;
                    if (chance > 0 && rnd.nextInt(chance) == 0) {
                        set(i, PLANT);
                        life[i] = (byte) ((below == SAND ? 5 : 12) + rnd.nextInt(below == SAND ? 10 : 28));
                    }
                }
                break;
            case WATER:
                liquid(i, x, y, 5);
                break;
            case SALTWATER:
                if (findHot(x, y) >= 0) { set(i, rnd.nextInt(2) == 0 ? SALT : STEAM); return; }
                liquid(i, x, y, 4);
                break;
            case OIL:
                liquid(i, x, y, 3);
                break;
            case NITRO:
                if (findHot(x, y) >= 0) { explode(x, y, 8); return; }
                liquid(i, x, y, 3);
                break;
            case LAVA:
                updateLava(i, x, y);
                break;
            case ACID:
                j = randN(x, y);
                if (j >= 0) {
                    int nt = grid[j];
                    if (nt == WATER) {
                        if (rnd.nextInt(60) == 0) { set(i, WATER); return; }
                    } else if (nt != EMPTY && nt != ACID && nt != WALL && nt != GLASS && nt != VOID && nt != CLONE
                            && KIND[nt] != K_GAS && KIND[nt] != K_FIRE && rnd.nextInt(5) == 0) {
                        set(j, rnd.nextInt(3) == 0 ? SMOKE : EMPTY);
                        if (rnd.nextInt(4) == 0) { set(i, EMPTY); return; }
                    }
                }
                liquid(i, x, y, 2);
                break;
            case ICE:
                j = findN(x, y, WATER);
                if (j >= 0 && rnd.nextInt(250) == 0) set(j, ICE);
                if (findN(x, y, LAVA) >= 0 && rnd.nextInt(2) == 0) { set(i, WATER); return; }
                if (findN(x, y, FIRE) >= 0 && rnd.nextInt(10) == 0) { set(i, WATER); return; }
                j = findN(x, y, STEAM);
                if (j >= 0 && rnd.nextInt(40) == 0) { set(j, WATER); set(i, WATER); return; }
                if (findN(x, y, SALTWATER) >= 0 && rnd.nextInt(200) == 0) { set(i, WATER); return; }
                break;
            case PLANT:
                updatePlant(i, x, y);
                break;
            case FIRE:
                updateFire(i, x, y);
                break;
            case STEAM: {
                if (findN(x, y, ICE) >= 0 && rnd.nextInt(10) == 0) { set(i, WATER); return; }
                if (rnd.nextInt(700) == 0) { set(i, WATER); return; }
                boolean m = gas(i, x, y);
                if (!m && rnd.nextInt(70) == 0) set(i, WATER);
                break;
            }
            case SMOKE:
                life[i]--;
                if (life[i] <= 0) { grid[i] = EMPTY; return; }
                gas(i, x, y);
                break;
            case GAS:
                if (findHot(x, y) >= 0) { ignite(i); return; }
                if (rnd.nextInt(2) == 0) gas(i, x, y);
                break;
            case METAL:
                if (life[i] > 0) life[i]--;
                break;
            case ELEC:
                updateElec(i, x, y);
                break;
            case BATTERY:
                for (int d = 0; d < 4; d++) {
                    int nx = x + N4X[d], ny = y + N4Y[d];
                    if (!in(nx, ny)) continue;
                    int n = ny * gw + nx;
                    if (grid[n] == METAL && life[n] == 0 && rnd.nextInt(4) == 0) electrify(n);
                }
                break;
            case CLONE:
                if (life[i] == 0) {
                    for (int d = 0; d < 4; d++) {
                        int nt = type(x + N4X[d], y + N4Y[d]);
                        if (nt != EMPTY && nt != CLONE && nt != WALL && nt != VOID && nt != ELEC && nt != BATTERY) {
                            life[i] = (byte) nt;
                            break;
                        }
                    }
                } else if (rnd.nextInt(3) == 0) {
                    int ct = life[i];
                    j = findN(x, y, EMPTY);
                    if (j >= 0) {
                        set(j, ct);
                    } else if (ct > 0 && ct < COUNT && (KIND[ct] == K_LIQUID || KIND[ct] == K_POWDER)) {
                        // pressure: push the column of the same material upwards (springs, eruptions)
                        int up = (gdir + 4) & 7;
                        int cx = x, cy = y;
                        for (int k = 0; k < 250; k++) {
                            cx += DX[up];
                            cy += DY[up];
                            if (!in(cx, cy)) break;
                            int n = cy * gw + cx;
                            if (grid[n] == EMPTY) {
                                set(n, ct);
                                break;
                            }
                            if (grid[n] != ct && grid[n] != CLONE) break;
                        }
                    }
                }
                break;
            case VOID:
                for (int d = 0; d < 4; d++) {
                    int nx = x + N4X[d], ny = y + N4Y[d];
                    if (!in(nx, ny)) continue;
                    int n = ny * gw + nx;
                    int nt = grid[n];
                    if (nt != EMPTY && nt != WALL && nt != VOID && nt != CLONE) grid[n] = EMPTY;
                }
                break;
            default:
                break;
        }
    }

    private void updateLava(int i, int x, int y) {
        int j = randN(x, y);
        if (j >= 0) {
            int nt = grid[j];
            if (nt == WATER || nt == SALTWATER) {
                set(j, STEAM);
                if (rnd.nextInt(2) == 0) { set(i, STONE); return; }
            } else if (nt == ICE || nt == SNOW) {
                set(j, WATER);
                if (rnd.nextInt(4) == 0) { set(i, STONE); return; }
            } else if (nt == MUD) {
                set(j, DIRT);
            } else if (BURN[nt] > 0 && rnd.nextInt(Math.max(1, BURN[nt] / 3)) == 0) {
                ignite(j);
            }
        }
        if (rnd.nextInt(250) == 0) {
            int ux = x + DX[(gdir + 4) & 7], uy = y + DY[(gdir + 4) & 7];
            if (in(ux, uy) && grid[uy * gw + ux] == EMPTY) setFire(uy * gw + ux, 8 + rnd.nextInt(10), false);
        }
        if (rnd.nextInt(2500) == 0 && findN(x, y, EMPTY) >= 0) { set(i, STONE); return; }
        if (rnd.nextInt(3) == 0) liquid(i, x, y, 1);
    }

    private void updatePlant(int i, int x, int y) {
        int lf = life[i];
        if (lf > 0) {
            if (rnd.nextInt(6) != 0) return;
            int up = (gdir + 4) & 7;
            int d = up;
            int r = rnd.nextInt(5);
            if (r == 0) d = (up + 1) & 7;
            else if (r == 1) d = (up + 7) & 7;
            int nx = x + DX[d], ny = y + DY[d];
            if (in(nx, ny) && grid[ny * gw + nx] == EMPTY) {
                int n = ny * gw + nx;
                if (lf <= 1) {
                    set(n, FLOWER);
                    // petals
                    for (int k = 0; k < 4; k++) {
                        int px = nx + N4X[k], py = ny + N4Y[k];
                        if (in(px, py) && grid[py * gw + px] == EMPTY && rnd.nextInt(3) != 0) {
                            set(py * gw + px, FLOWER);
                            shade[py * gw + px] = shade[n];
                        }
                    }
                } else {
                    set(n, PLANT);
                    life[n] = (byte) (lf - 1);
                    // occasional leaf
                    if (rnd.nextInt(5) == 0) {
                        int side = rnd.nextBoolean() ? (up + 2) & 7 : (up + 6) & 7;
                        int lx = x + DX[side], ly = y + DY[side];
                        if (in(lx, ly) && grid[ly * gw + lx] == EMPTY) set(ly * gw + lx, PLANT);
                    }
                }
                life[i] = 0;
            } else if (rnd.nextInt(20) == 0) {
                life[i] = 0;
            }
            return;
        }
        int j = findN(x, y, WATER);
        if (j >= 0 && rnd.nextInt(80) == 0) set(j, PLANT);
        if (findN(x, y, SALTWATER) >= 0 && rnd.nextInt(120) == 0) set(i, rnd.nextInt(3) == 0 ? ASH : EMPTY);
    }

    private void updateFire(int i, int x, int y) {
        int j = findN(x, y, WATER);
        if (j < 0) j = findN(x, y, SALTWATER);
        if (j >= 0) {
            set(j, STEAM);
            set(i, rnd.nextInt(2) == 0 ? SMOKE : EMPTY);
            return;
        }
        j = findN(x, y, ICE);
        if (j < 0) j = findN(x, y, SNOW);
        if (j >= 0 && rnd.nextInt(4) == 0) {
            set(j, WATER);
            set(i, EMPTY);
            return;
        }
        for (int d = 0; d < 4; d++) {
            int nx = x + N4X[d], ny = y + N4Y[d];
            if (!in(nx, ny)) continue;
            int n = ny * gw + nx;
            int nt = grid[n];
            if (BURN[nt] > 0 && rnd.nextInt(BURN[nt]) == 0) ignite(n);
            else if (nt == MUD && rnd.nextInt(40) == 0) set(n, DIRT);
        }
        life[i]--;
        if (life[i] <= 0) {
            int s = shade[i];
            if (s == 2) set(i, COAL);
            else if (s == 1 && rnd.nextInt(3) == 0) set(i, ASH);
            else if (rnd.nextInt(3) == 0) set(i, SMOKE);
            else grid[i] = EMPTY;
            return;
        }
        // flames from burning solids stay put mostly; loose flames rise
        if (shade[i] == 0 && rnd.nextInt(2) == 0) {
            gas(i, x, y);
        } else if (rnd.nextInt(12) == 0) {
            int ux = x + DX[(gdir + 4) & 7], uy = y + DY[(gdir + 4) & 7];
            if (in(ux, uy) && grid[uy * gw + ux] == EMPTY) setFire(uy * gw + ux, 4 + rnd.nextInt(6), false);
        }
    }

    void electrify(int n) {
        grid[n] = ELEC;
        life[n] = 3;
        shade[n] = 1; // remembers it was metal
        stamp[n] = stampId;
    }

    private void updateElec(int i, int x, int y) {
        boolean onMetal = shade[i] == 1;
        for (int d = 0; d < 4; d++) {
            int nx = x + N4X[d], ny = y + N4Y[d];
            if (!in(nx, ny)) continue;
            int n = ny * gw + nx;
            int nt = grid[n];
            if (nt == METAL && life[n] == 0) electrify(n);
            else if (BURN[nt] > 0 && rnd.nextInt(onMetal ? 3 : 2) == 0) ignite(n);
            else if (nt == WATER && !onMetal && rnd.nextInt(6) == 0) set(n, STEAM);
        }
        life[i]--;
        if (life[i] <= 0) {
            if (onMetal) {
                grid[i] = METAL;
                life[i] = 8; // cooldown so pulses travel one way
            } else {
                grid[i] = EMPTY;
            }
        }
    }

    void explode(int cx, int cy, int r) {
        boomFlag = true;
        float outer = r * 1.7f;
        int ro = (int) Math.ceil(outer);
        for (int dy = -ro; dy <= ro; dy++) {
            for (int dx = -ro; dx <= ro; dx++) {
                int x = cx + dx, y = cy + dy;
                if (!in(x, y)) continue;
                float d2 = dx * dx + dy * dy;
                if (d2 > outer * outer) continue;
                int j = y * gw + x;
                int t = grid[j];
                if (t == WALL || t == EMPTY && d2 > r * r) continue;
                if (d2 <= r * r) {
                    if (t == GUNPOWDER || t == NITRO) setFire(j, 2 + rnd.nextInt(3), false);
                    else if (t == STONE) set(j, rnd.nextInt(3) == 0 ? EMPTY : GRAVEL);
                    else if (t == METAL || t == BATTERY || t == CLONE || t == VOID) continue;
                    else if (t == GLASS) set(j, rnd.nextInt(2) == 0 ? EMPTY : SAND);
                    else if (t == WATER || t == SALTWATER) set(j, STEAM);
                    else {
                        int r2 = rnd.nextInt(4);
                        if (r2 < 2) setFire(j, 4 + rnd.nextInt(14), false);
                        else if (r2 == 2) set(j, SMOKE);
                        else grid[j] = EMPTY;
                    }
                } else {
                    int k = KIND[t];
                    if (BURN[t] > 0 && rnd.nextInt(2) == 0) {
                        ignite(j);
                    } else if (t == GUNPOWDER || t == NITRO) {
                        setFire(j, 3, false);
                    } else if (k == K_POWDER || k == K_LIQUID || k == K_GAS) {
                        float len = (float) Math.sqrt(d2);
                        int push = 2 + rnd.nextInt(4);
                        int tx = x + Math.round(dx / len * push), ty = y + Math.round(dy / len * push);
                        if (in(tx, ty) && grid[ty * gw + tx] == EMPTY) swap(j, ty * gw + tx);
                    }
                }
            }
        }
    }

    /** Shake: scatter loose particles randomly. */
    void stir() {
        for (int i = 0; i < grid.length; i++) {
            int t = grid[i];
            int k = KIND[t];
            if ((k != K_POWDER && k != K_LIQUID) || rnd.nextInt(3) != 0) continue;
            int x = i % gw, y = i / gw;
            int nx = x + rnd.nextInt(7) - 3, ny = y + rnd.nextInt(7) - 3 - 2;
            if (in(nx, ny) && grid[ny * gw + nx] == EMPTY) swap(i, ny * gw + nx);
        }
    }

    // ---- tools ----

    void heat(int j) {
        int t = grid[j];
        switch (t) {
            case ICE: case SNOW: set(j, WATER); break;
            case WATER: if (rnd.nextInt(6) == 0) set(j, STEAM); break;
            case SALTWATER: if (rnd.nextInt(6) == 0) set(j, rnd.nextInt(2) == 0 ? SALT : STEAM); break;
            case MUD: if (rnd.nextInt(6) == 0) set(j, DIRT); break;
            case SAND: if (rnd.nextInt(120) == 0) set(j, GLASS); break;
            case STONE: case GRAVEL: if (rnd.nextInt(90) == 0) set(j, LAVA); break;
            case GUNPOWDER: explode(j % gw, j / gw, 3); break;
            case NITRO: explode(j % gw, j / gw, 7); break;
            case EMPTY: if (rnd.nextInt(40) == 0) setFire(j, 3 + rnd.nextInt(4), false); break;
            default:
                if (BURN[t] > 0) ignite(j);
        }
    }

    void cool(int j) {
        int t = grid[j];
        switch (t) {
            case WATER: if (rnd.nextInt(8) == 0) set(j, ICE); break;
            case STEAM: if (rnd.nextInt(3) == 0) set(j, WATER); break;
            case LAVA: if (rnd.nextInt(4) == 0) set(j, STONE); break;
            case FIRE: set(j, rnd.nextInt(2) == 0 ? SMOKE : EMPTY); break;
            case EMPTY: if (rnd.nextInt(150) == 0) set(j, SNOW); break;
            default: break;
        }
    }

    void push(int cx, int cy, int r, float vx, float vy) {
        float len = (float) Math.sqrt(vx * vx + vy * vy);
        if (len < 0.3f) return;
        float ux = vx / len, uy = vy / len;
        int dist = (int) Math.min(4, Math.max(1, Math.round(len)));
        // process the cells furthest along the push direction first
        int xs = ux > 0 ? -1 : 1, ys = uy > 0 ? -1 : 1;
        for (int a = 0; a <= 2 * r; a++) {
            int dy = ys < 0 ? r - a : -r + a;
            for (int b = 0; b <= 2 * r; b++) {
                int dx = xs < 0 ? r - b : -r + b;
                if (dx * dx + dy * dy > r * r) continue;
                int x = cx + dx, y = cy + dy;
                if (!in(x, y)) continue;
                int j = y * gw + x;
                int k = KIND[grid[j]];
                if (k != K_POWDER && k != K_LIQUID && k != K_GAS && k != K_FIRE) continue;
                for (int s = dist; s >= 1; s--) {
                    int tx = x + Math.round(ux * s), ty = y + Math.round(uy * s);
                    if (in(tx, ty) && grid[ty * gw + tx] == EMPTY) {
                        swap(j, ty * gw + tx);
                        break;
                    }
                }
            }
        }
    }

    // ---- persistence ----

    void write(DataOutputStream out) throws IOException {
        out.writeInt(0x53414E44);
        out.writeInt(gw);
        out.writeInt(gh);
        out.write(grid);
        out.write(life);
        out.write(shade);
    }

    /** Reads a saved world, copying the overlapping area aligned to the bottom. */
    boolean read(DataInputStream in) throws IOException {
        if (in.readInt() != 0x53414E44) return false;
        int w = in.readInt(), h = in.readInt();
        if (w <= 0 || h <= 0 || w > 4000 || h > 4000) return false;
        byte[] g = new byte[w * h], l = new byte[w * h], s = new byte[w * h];
        in.readFully(g);
        in.readFully(l);
        in.readFully(s);
        clear();
        int yOff = gh - h;
        for (int y = 0; y < h; y++) {
            int ty = y + yOff;
            if (ty < 0 || ty >= gh) continue;
            for (int x = 0; x < Math.min(w, gw); x++) {
                int a = y * w + x, b = ty * gw + x;
                int t = g[a];
                if (t < 0 || t >= COUNT) t = 0;
                grid[b] = (byte) t;
                life[b] = l[a];
                shade[b] = s[a];
            }
        }
        return true;
    }

    byte[][] snapshot() {
        return new byte[][]{grid.clone(), life.clone(), shade.clone()};
    }

    void restore(byte[][] s) {
        if (s[0].length != grid.length) return;
        System.arraycopy(s[0], 0, grid, 0, grid.length);
        System.arraycopy(s[1], 0, life, 0, life.length);
        System.arraycopy(s[2], 0, shade, 0, shade.length);
    }
}
