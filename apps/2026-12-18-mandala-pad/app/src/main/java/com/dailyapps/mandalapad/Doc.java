package com.dailyapps.mandalapad;

import java.util.ArrayList;
import java.util.Locale;

public class Doc {
    public ArrayList<Stroke> strokes = new ArrayList<Stroke>();
    public int segments = 8;
    public boolean mirror = true;
    public int bg = 0xFF0B0B14;

    public String serialize() {
        StringBuilder sb = new StringBuilder();
        sb.append("MND1|").append(segments).append('|').append(mirror ? 1 : 0).append('|').append(bg).append('\n');
        for (Stroke s : strokes) {
            sb.append(s.color).append('|')
                    .append(String.format(Locale.US, "%.5f", s.width)).append('|')
                    .append(s.glow ? 1 : 0).append('|')
                    .append(s.rainbow ? 1 : 0).append('|')
                    .append(s.type).append('|')
                    .append(String.format(Locale.US, "%.1f", s.hue)).append('|');
            for (int i = 0; i < s.n; i++) {
                if (i > 0) sb.append(',');
                sb.append(String.format(Locale.US, "%.4f", s.pts[i]));
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    public static Doc parse(String text) {
        Doc d = new Doc();
        if (text == null) return d;
        String[] lines = text.split("\n");
        if (lines.length == 0 || !lines[0].startsWith("MND1|")) return d;
        try {
            String[] h = lines[0].split("\\|");
            d.segments = Math.max(2, Math.min(24, Integer.parseInt(h[1])));
            d.mirror = h[2].equals("1");
            d.bg = Integer.parseInt(h[3]);
        } catch (Exception e) {
            return d;
        }
        for (int li = 1; li < lines.length; li++) {
            try {
                String[] p = lines[li].split("\\|");
                if (p.length < 7) continue;
                Stroke s = new Stroke();
                s.color = Integer.parseInt(p[0]);
                s.width = Float.parseFloat(p[1]);
                s.glow = p[2].equals("1");
                s.rainbow = p[3].equals("1");
                s.type = Integer.parseInt(p[4]);
                s.hue = Float.parseFloat(p[5]);
                String[] xs = p[6].split(",");
                for (int i = 0; i + 1 < xs.length; i += 2) {
                    s.add(Float.parseFloat(xs[i]), Float.parseFloat(xs[i + 1]));
                }
                if (s.count() > 0) d.strokes.add(s);
            } catch (Exception e) {
                // skip bad line
            }
        }
        return d;
    }
}
