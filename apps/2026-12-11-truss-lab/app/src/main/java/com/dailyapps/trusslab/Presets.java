package com.dailyapps.trusslab;

/** Classic truss shapes. */
public class Presets {
    public static final String[] NAMES = {
            "Pratt bridge", "Howe bridge", "Warren bridge", "Bowstring bridge",
            "King post roof", "Queen post roof", "Fink roof", "Scissor roof",
            "Cantilever bracket", "Pylon tower", "Blank canvas"
    };
    public static final String[] BLURBS = {
            "Diagonals in tension, short verticals in compression",
            "Pratt's mirror image: diagonals in compression",
            "Just equilateral-ish triangles, no verticals",
            "Curved top chord that evens out the chord forces",
            "The simplest roof: one tie, two rafters, one post",
            "Two posts and a flat collar for wider rooms",
            "The W-web used in most modern house roofs",
            "Raised bottom chord for a vaulted ceiling",
            "Wall-mounted arm for a sign, hoist or shelf",
            "Mast with wind and cable loads",
            "Start from nothing with the Beam tool"
    };

    public static Model make(int which) {
        Model m = new Model();
        m.name = NAMES[which];
        if (which <= 3) bridge(m, which);
        else if (which <= 7) roof(m, which);
        else if (which == 8) bracket(m);
        else if (which == 9) tower(m);
        return m;
    }

    private static void bridge(Model m, int kind) {
        m.section = 8;
        m.grid = 0.5;
        m.cart = 8;
        int n = 6;
        double p = 2;
        int[] b = new int[n + 1];
        for (int i = 0; i <= n; i++) b[i] = m.addJoint(i * p, 0);
        m.joints.get(b[0]).support = Model.PIN;
        m.joints.get(b[n]).support = Model.ROLLER;
        for (int i = 1; i < n; i++) m.joints.get(b[i]).fy = -5;
        for (int i = 0; i < n; i++) m.addMember(b[i], b[i + 1]);
        if (kind == 2) {
            int[] t = new int[n];
            for (int i = 0; i < n; i++) t[i] = m.addJoint((i + 0.5) * p, 2);
            for (int i = 0; i < n; i++) {
                m.addMember(b[i], t[i]);
                m.addMember(t[i], b[i + 1]);
                if (i + 1 < n) m.addMember(t[i], t[i + 1]);
            }
            return;
        }
        int[] t = new int[n];
        for (int i = 1; i < n; i++) {
            double h = kind == 3 ? 3.0 * 4 * i * (n - i) / (n * n) : 2.5;
            t[i] = m.addJoint(i * p, h);
        }
        m.addMember(b[0], t[1]);
        m.addMember(t[n - 1], b[n]);
        for (int i = 1; i < n; i++) m.addMember(b[i], t[i]);
        for (int i = 1; i + 1 < n; i++) m.addMember(t[i], t[i + 1]);
        for (int i = 1; i < n / 2; i++) {
            int mirror = n - i;
            if (kind == 1) {
                m.addMember(b[i], t[i + 1]);
                m.addMember(b[mirror], t[mirror - 1]);
            } else {
                m.addMember(t[i], b[i + 1]);
                m.addMember(t[mirror], b[mirror - 1]);
            }
        }
    }

    private static void roof(Model m, int kind) {
        m.section = 3;
        m.grid = 0.2;
        m.cart = 1;
        if (kind == 4) {
            int a = m.addJoint(0, 0), mid = m.addJoint(2.4, 0), b = m.addJoint(4.8, 0), c = m.addJoint(2.4, 1.6);
            link(m, a, mid, mid, b, a, c, c, b, mid, c);
            supports(m, a, b);
            m.joints.get(c).fy = -4;
            m.joints.get(mid).fy = -1;
        } else if (kind == 5) {
            int a = m.addJoint(0, 0), p = m.addJoint(2, 0), q = m.addJoint(4, 0), b = m.addJoint(6, 0);
            int s = m.addJoint(2, 1.6), t = m.addJoint(4, 1.6);
            link(m, a, p, p, q, q, b, a, s, s, t, t, b, p, s, q, t, p, t);
            supports(m, a, b);
            m.joints.get(s).fy = -3;
            m.joints.get(t).fy = -3;
        } else if (kind == 6) {
            int a = m.addJoint(0, 0), b = m.addJoint(8, 0), c = m.addJoint(4, 2.4);
            int d = m.addJoint(2, 1.2), e = m.addJoint(6, 1.2);
            int f = m.addJoint(8 / 3.0, 0), g = m.addJoint(16 / 3.0, 0);
            link(m, a, d, d, c, c, e, e, b, a, f, f, g, g, b, d, f, f, c, c, g, g, e);
            supports(m, a, b);
            m.joints.get(c).fy = -2;
            m.joints.get(d).fy = -2;
            m.joints.get(e).fy = -2;
        } else {
            int a = m.addJoint(0, 0), b = m.addJoint(8, 0), c = m.addJoint(4, 3);
            int d = m.addJoint(2, 1.5), e = m.addJoint(6, 1.5), f = m.addJoint(4, 1.4);
            link(m, a, d, d, c, c, e, e, b, a, f, f, b, d, f, f, e, c, f);
            supports(m, a, b);
            m.joints.get(c).fy = -1.5;
            m.joints.get(d).fy = -1.5;
            m.joints.get(e).fy = -1.5;
        }
    }

    private static void bracket(Model m) {
        m.section = 1;
        m.grid = 0.25;
        m.cart = 1;
        int t0 = m.addJoint(0, 1.5), t1 = m.addJoint(1, 1.5), t2 = m.addJoint(2, 1.5), t3 = m.addJoint(3, 1.5);
        int b0 = m.addJoint(0, 0), b1 = m.addJoint(1, 0.5), b2 = m.addJoint(2, 1);
        link(m, t0, t1, t1, t2, t2, t3, b0, b1, b1, b2, b2, t3, t1, b1, t2, b2, b0, t1, b1, t2);
        m.joints.get(t0).support = Model.PIN;
        m.joints.get(b0).support = Model.PIN;
        m.joints.get(t3).fy = -2;
    }

    private static void tower(Model m) {
        m.section = 7;
        m.grid = 0.25;
        int left = m.addJoint(0, 0), right = m.addJoint(2, 0);
        m.joints.get(left).support = Model.PIN;
        m.joints.get(right).support = Model.PIN;
        for (int level = 1; level <= 4; level++) {
            double inset = 0.18 * level;
            int l = m.addJoint(inset, 1.5 * level), r = m.addJoint(2 - inset, 1.5 * level);
            link(m, left, l, right, r, l, r);
            if (level % 2 == 1) m.addMember(left, r);
            else m.addMember(right, l);
            left = l;
            right = r;
            m.joints.get(l).fx = 1;
        }
        m.joints.get(left).fy = -5;
        m.joints.get(right).fy = -5;
    }

    private static void supports(Model m, int a, int b) {
        m.joints.get(a).support = Model.PIN;
        m.joints.get(b).support = Model.ROLLER;
    }

    private static void link(Model m, int... pairs) {
        for (int i = 0; i + 1 < pairs.length; i += 2) m.addMember(pairs[i], pairs[i + 1]);
    }
}
