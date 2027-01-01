package com.dailyapps.euclidrings;

import java.util.ArrayList;

class Project {
    String name = "Untitled";
    float cycle = 4f;
    ArrayList<Ring> rings = new ArrayList<>();

    String serialize() {
        StringBuilder sb = new StringBuilder("ER1:");
        sb.append(String.format(java.util.Locale.US, "%.1f", cycle)).append('|');
        for (int i = 0; i < rings.size(); i++) {
            Ring r = rings.get(i);
            if (i > 0) sb.append(';');
            sb.append(r.steps).append(',').append(r.note).append(',').append(r.wave).append(',')
                    .append(r.mute ? 1 : 0).append(',').append(r.patString());
        }
        return sb.toString();
    }

    static Project parse(String text) {
        try {
            int at = text.indexOf("ER1:");
            if (at < 0) return null;
            String s = text.substring(at + 4);
            int nl = s.indexOf('\n');
            if (nl >= 0) s = s.substring(0, nl);
            s = s.trim();
            String[] halves = s.split("\\|");
            Project p = new Project();
            p.cycle = Math.max(1f, Math.min(12f, Float.parseFloat(halves[0])));
            String[] rs = halves[1].split(";");
            for (String rr : rs) {
                if (p.rings.size() >= 6) break;
                String[] f = rr.split(",");
                Ring r = Ring.fromString(f[4], Integer.parseInt(f[1]), Integer.parseInt(f[2]));
                r.note = Math.max(24, Math.min(96, r.note));
                r.wave = Math.max(0, Math.min(3, r.wave));
                r.mute = f[3].equals("1");
                p.rings.add(r);
            }
            if (p.rings.isEmpty()) return null;
            return p;
        } catch (Exception e) {
            return null;
        }
    }

    Project copy() {
        Project p = new Project();
        p.name = name;
        p.cycle = cycle;
        for (Ring r : rings) p.rings.add(r.copy());
        return p;
    }
}
