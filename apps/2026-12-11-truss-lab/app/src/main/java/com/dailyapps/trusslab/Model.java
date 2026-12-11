package com.dailyapps.trusslab;

import java.util.ArrayList;

/** A 2D pin-jointed truss. Lengths in metres (y up), loads in kN. */
public class Model {
    public static final int FREE = 0, PIN = 1, ROLLER = 2, WALL = 3;

    public static class Joint {
        public double x, y;
        public int support = FREE;
        public double fx, fy; // applied load, kN
        Joint(double x, double y) { this.x = x; this.y = y; }
        public boolean loaded() { return fx != 0 || fy != 0; }
    }

    public static class Member {
        public int a, b, section;
        Member(int a, int b, int section) { this.a = a; this.b = b; this.section = section; }
    }

    public static class Section {
        public final String name;
        public final double e, ft, fc, density, area, inertia; // SI units
        public final float width; // relative drawing width
        Section(String name, double eGPa, double ftMPa, double fcMPa, double density,
                double areaMm2, double inertiaMm4, float width) {
            this.name = name;
            this.e = eGPa * 1e9;
            this.ft = ftMPa * 1e6;
            this.fc = fcMPa * 1e6;
            this.density = density;
            this.area = areaMm2 * 1e-6;
            this.inertia = inertiaMm4 * 1e-12;
            this.width = width;
        }
    }

    private static Section timber(String name, double b, double h, float w) {
        double small = Math.min(b, h), big = Math.max(b, h);
        return new Section(name, 11, 14, 21, 420, b * h, big * small * small * small / 12, w);
    }

    private static Section tube(String name, double e, double f, double density, double s, double t, float w) {
        double in = s - 2 * t;
        return new Section(name, e, f, f, density, s * s - in * in,
                (Math.pow(s, 4) - Math.pow(in, 4)) / 12, w);
    }

    /** Order matters: saved designs refer to sections by index. */
    public static final Section[] SECTIONS = {
            timber("Timber C24 38×38", 38, 38, 0.8f),
            timber("Timber C24 38×63", 38, 63, 1.0f),
            timber("Timber C24 38×89", 38, 89, 1.2f),
            timber("Timber C24 47×100", 47, 100, 1.35f),
            timber("Timber C24 47×150", 47, 150, 1.6f),
            timber("Timber C24 100×100", 100, 100, 1.9f),
            tube("Steel box 25×25×2", 210, 275, 7850, 25, 2, 0.8f),
            tube("Steel box 40×40×3", 210, 275, 7850, 40, 3, 1.1f),
            tube("Steel box 50×50×3", 210, 275, 7850, 50, 3, 1.3f),
            tube("Steel box 100×100×5", 210, 275, 7850, 100, 5, 1.9f),
            tube("Aluminium tube 25×25×2", 69, 240, 2700, 25, 2, 0.8f),
            tube("Aluminium tube 50×50×3", 69, 240, 2700, 50, 3, 1.3f),
            new Section("Balsa 6×6", 3.5, 14, 10, 160, 36, 108, 0.55f),
    };

    public final ArrayList<Joint> joints = new ArrayList<>();
    public final ArrayList<Member> members = new ArrayList<>();
    public String name = "My truss";
    public boolean selfWeight = true;
    public double safety = 1.5;
    public int section = 3; // used for new members
    public double grid = 0.5;
    public double cart = 10; // moving load, kN

    public int addJoint(double x, double y) {
        joints.add(new Joint(x, y));
        return joints.size() - 1;
    }

    /** Returns false if the member would be zero length or a duplicate. */
    public boolean addMember(int a, int b) {
        if (a == b || a < 0 || b < 0) return false;
        for (Member m : members) {
            if ((m.a == a && m.b == b) || (m.a == b && m.b == a)) return false;
        }
        members.add(new Member(a, b, section));
        return true;
    }

    public void removeJoint(int j) {
        for (int i = members.size() - 1; i >= 0; i--) {
            Member m = members.get(i);
            if (m.a == j || m.b == j) members.remove(i);
        }
        joints.remove(j);
        for (Member m : members) {
            if (m.a > j) m.a--;
            if (m.b > j) m.b--;
        }
    }

    public double length(Member m) {
        Joint a = joints.get(m.a), b = joints.get(m.b);
        return Math.hypot(b.x - a.x, b.y - a.y);
    }

    public double mass() {
        double total = 0;
        for (Member m : members) {
            Section s = SECTIONS[m.section];
            total += length(m) * s.area * s.density;
        }
        return total;
    }

    public double totalLoad() {
        double t = 0;
        for (Joint j : joints) t += Math.hypot(j.fx, j.fy);
        return t;
    }

    /** {minX, minY, maxX, maxY} */
    public double[] bounds() {
        if (joints.isEmpty()) return new double[]{0, 0, 6, 3};
        double[] r = {1e9, 1e9, -1e9, -1e9};
        for (Joint j : joints) {
            r[0] = Math.min(r[0], j.x);
            r[1] = Math.min(r[1], j.y);
            r[2] = Math.max(r[2], j.x);
            r[3] = Math.max(r[3], j.y);
        }
        return r;
    }

    public double span() {
        double[] b = bounds();
        return Math.max(1, Math.max(b[2] - b[0], b[3] - b[1]));
    }
}
