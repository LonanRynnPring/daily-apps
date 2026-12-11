package com.dailyapps.trusslab;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

/** Direct stiffness method for pin-jointed plane trusses. */
public class Solver {
    public static final double G = 9.81;

    public static class Result {
        public boolean ok;
        public boolean[] loose;   // joints that can move freely
        public double[] u;        // displacement, m (x,y per joint)
        public double[] force;    // member axial force in N, tension positive
        public double[] util;     // fraction of safe capacity used
        public double[] rx, ry;   // support reactions, N
        public int worst = -1;
        public double maxUtil;
        public double maxDisp;
    }

    /**
     * @param loadScale  multiplier on the user's joint loads
     * @param selfScale  multiplier on self weight (0 or 1)
     * @param extra      extra loads in N (x,y per joint) or null
     * @param off        members to leave out, or null
     */
    public static Result solve(Model m, double loadScale, double selfScale, double[] extra, boolean[] off) {
        int nj = m.joints.size(), nm = m.members.size(), n = 2 * nj;
        Result r = new Result();
        r.loose = new boolean[nj];
        r.u = new double[n];
        r.force = new double[nm];
        r.util = new double[nm];
        r.rx = new double[nj];
        r.ry = new double[nj];
        double[][] k = new double[n][n];
        double[] f = new double[n];
        boolean[] used = new boolean[nj];

        for (int i = 0; i < nm; i++) {
            if (off != null && off[i]) continue;
            Model.Member mb = m.members.get(i);
            Model.Joint a = m.joints.get(mb.a), b = m.joints.get(mb.b);
            Model.Section s = Model.SECTIONS[mb.section];
            double len = Math.hypot(b.x - a.x, b.y - a.y);
            if (len < 1e-9) continue;
            used[mb.a] = true;
            used[mb.b] = true;
            double c = (b.x - a.x) / len, sn = (b.y - a.y) / len;
            double ea = s.e * s.area / len;
            int[] d = {2 * mb.a, 2 * mb.a + 1, 2 * mb.b, 2 * mb.b + 1};
            double[] v = {-c, -sn, c, sn};
            for (int p = 0; p < 4; p++) {
                for (int q = 0; q < 4; q++) k[d[p]][d[q]] += ea * v[p] * v[q];
            }
            double half = len * s.area * s.density * G / 2 * selfScale;
            f[2 * mb.a + 1] -= half;
            f[2 * mb.b + 1] -= half;
        }
        for (int j = 0; j < nj; j++) {
            Model.Joint jt = m.joints.get(j);
            f[2 * j] += jt.fx * 1000 * loadScale;
            f[2 * j + 1] += jt.fy * 1000 * loadScale;
            if (extra != null) {
                f[2 * j] += extra[2 * j];
                f[2 * j + 1] += extra[2 * j + 1];
            }
        }

        boolean[] fixed = new boolean[n];
        boolean stable = true;
        for (int j = 0; j < nj; j++) {
            Model.Joint jt = m.joints.get(j);
            if (jt.support == Model.PIN) fixed[2 * j] = fixed[2 * j + 1] = true;
            if (jt.support == Model.ROLLER) fixed[2 * j + 1] = true;
            if (jt.support == Model.WALL) fixed[2 * j] = true;
            if (!used[j]) {
                // An unconnected joint is harmless unless something is loading it.
                boolean pushed = f[2 * j] != 0 || f[2 * j + 1] != 0;
                if (pushed && jt.support != Model.PIN) {
                    r.loose[j] = true;
                    stable = false;
                }
                fixed[2 * j] = fixed[2 * j + 1] = true;
            }
        }

        // Gaussian elimination of the symmetric positive (semi)definite free system.
        double maxDiag = 0;
        for (int i = 0; i < n; i++) maxDiag = Math.max(maxDiag, k[i][i]);
        double tol = maxDiag * 1e-9;
        double[][] a = new double[n][];
        for (int i = 0; i < n; i++) a[i] = k[i].clone();
        double[] rhs = f.clone();
        boolean[] skip = fixed.clone();
        for (int p = 0; p < n; p++) {
            if (skip[p]) continue;
            if (a[p][p] <= tol) {
                r.loose[p / 2] = true;
                stable = false;
                skip[p] = true;
                continue;
            }
            for (int i = p + 1; i < n; i++) {
                if (skip[i] || a[i][p] == 0) continue;
                double factor = a[i][p] / a[p][p];
                for (int q = p; q < n; q++) a[i][q] -= factor * a[p][q];
                rhs[i] -= factor * rhs[p];
            }
        }
        for (int p = n - 1; p >= 0; p--) {
            if (skip[p]) continue;
            double sum = rhs[p];
            for (int q = p + 1; q < n; q++) {
                if (!skip[q]) sum -= a[p][q] * r.u[q];
            }
            r.u[p] = sum / a[p][p];
        }

        r.ok = stable && nm > 0;
        if (!r.ok) return r;

        for (int i = 0; i < nm; i++) {
            if (off != null && off[i]) continue;
            Model.Member mb = m.members.get(i);
            Model.Joint ja = m.joints.get(mb.a), jb = m.joints.get(mb.b);
            Model.Section s = Model.SECTIONS[mb.section];
            double len = Math.hypot(jb.x - ja.x, jb.y - ja.y);
            if (len < 1e-9) continue;
            double c = (jb.x - ja.x) / len, sn = (jb.y - ja.y) / len;
            double stretch = c * (r.u[2 * mb.b] - r.u[2 * mb.a]) + sn * (r.u[2 * mb.b + 1] - r.u[2 * mb.a + 1]);
            r.force[i] = s.e * s.area / len * stretch;
            r.util[i] = utilisation(m, i, r.force[i]);
            if (r.worst < 0 || r.util[i] > r.maxUtil) {
                r.maxUtil = r.util[i];
                r.worst = i;
            }
        }
        for (int j = 0; j < nj; j++) {
            for (int axis = 0; axis < 2; axis++) {
                int d = 2 * j + axis;
                if (!fixed[d] || !used[j]) continue;
                double sum = -f[d];
                for (int q = 0; q < n; q++) sum += k[d][q] * r.u[q];
                if (axis == 0) r.rx[j] = sum;
                else r.ry[j] = sum;
            }
            r.maxDisp = Math.max(r.maxDisp, Math.hypot(r.u[2 * j], r.u[2 * j + 1]));
        }
        return r;
    }

    public static Result solve(Model m) {
        return solve(m, 1, m.selfWeight ? 1 : 0, null, null);
    }

    public static double tensionCapacity(Model m, int i) {
        Model.Section s = Model.SECTIONS[m.members.get(i).section];
        return s.ft * s.area / m.safety;
    }

    public static double bucklingLoad(Model m, int i) {
        Model.Member mb = m.members.get(i);
        Model.Section s = Model.SECTIONS[mb.section];
        double len = m.length(mb);
        return Math.PI * Math.PI * s.e * s.inertia / (len * len);
    }

    public static double compressionCapacity(Model m, int i) {
        Model.Section s = Model.SECTIONS[m.members.get(i).section];
        return Math.min(s.fc * s.area, bucklingLoad(m, i)) / m.safety;
    }

    public static boolean bucklingGoverns(Model m, int i) {
        Model.Section s = Model.SECTIONS[m.members.get(i).section];
        return bucklingLoad(m, i) < s.fc * s.area;
    }

    public static double utilisation(Model m, int i, double force) {
        if (force >= 0) return force / tensionCapacity(m, i);
        return -force / compressionCapacity(m, i);
    }

    public static class Capacity {
        public double factor = Double.POSITIVE_INFINITY; // multiplier on applied loads
        public int member = -1;
    }

    /** How many times the applied loads can be multiplied before the first member is over its limit. */
    public static Capacity capacity(Model m, boolean[] off) {
        Capacity cap = new Capacity();
        Result self = solve(m, 0, m.selfWeight ? 1 : 0, null, off);
        Result live = solve(m, 1, 0, null, off);
        if (!self.ok || !live.ok) return cap;
        for (int i = 0; i < m.members.size(); i++) {
            if (off != null && off[i]) continue;
            double ns = self.force[i], na = live.force[i];
            double k;
            if (na > 1e-6) k = (tensionCapacity(m, i) - ns) / na;
            else if (na < -1e-6) k = (-compressionCapacity(m, i) - ns) / na;
            else if (utilisation(m, i, ns) > 1) k = 0;
            else continue;
            k = Math.max(0, k);
            if (k < cap.factor) {
                cap.factor = k;
                cap.member = i;
            }
        }
        return cap;
    }

    public static final int SPARE = 0, OVERLOADS = 1, COLLAPSES = 2;

    /** What happens if each member in turn is removed. */
    public static int[] redundancy(Model m) {
        int nm = m.members.size();
        int[] out = new int[nm];
        boolean[] off = new boolean[nm];
        for (int i = 0; i < nm; i++) {
            off[i] = true;
            Result r = solve(m, 1, m.selfWeight ? 1 : 0, null, off);
            out[i] = !r.ok ? COLLAPSES : r.maxUtil > 1 ? OVERLOADS : SPARE;
            off[i] = false;
        }
        return out;
    }

    /** Joints a vehicle can drive over: those level with the left-most support, ordered by x. */
    public static ArrayList<Integer> deck(final Model m) {
        ArrayList<Integer> out = new ArrayList<>();
        Model.Joint left = null, right = null;
        for (Model.Joint j : m.joints) {
            if (j.support == Model.FREE) continue;
            if (left == null || j.x < left.x) left = j;
        }
        if (left == null) return out;
        for (Model.Joint j : m.joints) {
            if (j.support == Model.FREE || Math.abs(j.y - left.y) > 1e-6) continue;
            if (right == null || j.x > right.x) right = j;
        }
        boolean[] used = new boolean[m.joints.size()];
        for (Model.Member mb : m.members) {
            used[mb.a] = true;
            used[mb.b] = true;
        }
        for (int i = 0; i < m.joints.size(); i++) {
            if (used[i] && Math.abs(m.joints.get(i).y - left.y) < 1e-6) out.add(i);
        }
        Collections.sort(out, new Comparator<Integer>() {
            @Override
            public int compare(Integer p, Integer q) {
                return Double.compare(m.joints.get(p).x, m.joints.get(q).x);
            }
        });
        return out;
    }

    /** Loads in N for a point load at position t (0..1) along the deck (lever rule). */
    public static double[] cartLoads(Model m, ArrayList<Integer> deck, double t, double kN) {
        double[] e = new double[2 * m.joints.size()];
        double x0 = m.joints.get(deck.get(0)).x;
        double x1 = m.joints.get(deck.get(deck.size() - 1)).x;
        double x = x0 + (x1 - x0) * t;
        for (int i = 0; i + 1 < deck.size(); i++) {
            double a = m.joints.get(deck.get(i)).x, b = m.joints.get(deck.get(i + 1)).x;
            if (x >= a - 1e-9 && x <= b + 1e-9 && b - a > 1e-9) {
                double share = (x - a) / (b - a);
                e[2 * deck.get(i) + 1] -= kN * 1000 * (1 - share);
                e[2 * deck.get(i + 1) + 1] -= kN * 1000 * share;
                break;
            }
        }
        return e;
    }

    public static class Envelope {
        public double[] tension, compression; // N, both positive
        public double maxUtil, at;
        public int worst = -1;
        public boolean ok = true;
    }

    public static Envelope envelope(Model m, ArrayList<Integer> deck, double kN) {
        Envelope env = new Envelope();
        env.tension = new double[m.members.size()];
        env.compression = new double[m.members.size()];
        for (int s = 0; s <= 80; s++) {
            double t = s / 80.0;
            Result r = solve(m, 1, m.selfWeight ? 1 : 0, cartLoads(m, deck, t, kN), null);
            if (!r.ok) {
                env.ok = false;
                return env;
            }
            for (int i = 0; i < r.force.length; i++) {
                env.tension[i] = Math.max(env.tension[i], r.force[i]);
                env.compression[i] = Math.max(env.compression[i], -r.force[i]);
            }
            if (r.maxUtil > env.maxUtil) {
                env.maxUtil = r.maxUtil;
                env.worst = r.worst;
                env.at = t;
            }
        }
        return env;
    }
}
