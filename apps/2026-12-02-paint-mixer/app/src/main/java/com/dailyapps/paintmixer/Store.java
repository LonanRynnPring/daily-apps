package com.dailyapps.paintmixer;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** Persistence via SharedPreferences using simple delimited text. */
final class Store {
    static final class Saved {
        String name;
        long date;
        List<Pigment> mix;
        int target; // 0 when none

        Saved(String name, long date, List<Pigment> mix, int target) {
            this.name = name;
            this.date = date;
            this.mix = mix;
            this.target = target;
        }
    }

    private final SharedPreferences sp;

    Store(Context c) {
        sp = c.getSharedPreferences("paintmixer", Context.MODE_PRIVATE);
    }

    static List<Pigment> masterPalette() {
        List<Pigment> list = new ArrayList<>();
        for (Object[] row : Pigment.MASTER) {
            list.add(new Pigment((String) row[0], (Integer) row[1], (Double) row[2], true, false));
        }
        return list;
    }

    List<Pigment> loadPalette() {
        String s = sp.getString("palette", null);
        if (s == null || s.trim().isEmpty()) return masterPalette();
        List<Pigment> list = new ArrayList<>();
        for (String line : s.split("\n")) {
            String[] f = line.split("\\|", -1);
            if (f.length < 5) continue;
            int col = ColorMath.parseHex(f[1]);
            if (col == -1) continue;
            double st = 1.0;
            try {
                st = Double.parseDouble(f[2]);
            } catch (NumberFormatException ignored) {
            }
            list.add(new Pigment(f[0], col, st, "1".equals(f[3]), "1".equals(f[4])));
        }
        if (list.isEmpty()) return masterPalette();
        return list;
    }

    void savePalette(List<Pigment> list) {
        StringBuilder sb = new StringBuilder();
        for (Pigment p : list) {
            sb.append(Pigment.clean(p.name)).append('|').append(ColorMath.hex(p.color)).append('|')
                    .append(p.strength).append('|').append(p.owned ? "1" : "0").append('|')
                    .append(p.custom ? "1" : "0").append('\n');
        }
        sp.edit().putString("palette", sb.toString()).apply();
    }

    static String encodeMix(List<Pigment> mix) {
        StringBuilder sb = new StringBuilder();
        for (Pigment p : mix) {
            if (sb.length() > 0) sb.append(';');
            sb.append(Pigment.clean(p.name)).append('~').append(ColorMath.hex(p.color)).append('~')
                    .append(p.strength).append('~').append(p.parts);
        }
        return sb.toString();
    }

    static List<Pigment> decodeMix(String s) {
        List<Pigment> list = new ArrayList<>();
        if (s == null || s.isEmpty()) return list;
        for (String item : s.split(";")) {
            String[] f = item.split("~", -1);
            if (f.length < 4) continue;
            int col = ColorMath.parseHex(f[1]);
            if (col == -1) continue;
            try {
                double st = Double.parseDouble(f[2]);
                int parts = Integer.parseInt(f[3]);
                Pigment p = new Pigment(f[0], col, st, true, false);
                p.parts = Math.max(1, parts);
                list.add(p);
            } catch (NumberFormatException ignored) {
            }
        }
        return list;
    }

    List<Pigment> loadMix() {
        return decodeMix(sp.getString("mix", ""));
    }

    void saveMix(List<Pigment> mix) {
        sp.edit().putString("mix", encodeMix(mix)).apply();
    }

    int loadTarget() {
        return sp.getInt("target", 0);
    }

    void saveTarget(int t) {
        sp.edit().putInt("target", t).apply();
    }

    int getInt(String k, int def) {
        return sp.getInt(k, def);
    }

    void putInt(String k, int v) {
        sp.edit().putInt(k, v).apply();
    }

    List<Saved> loadSaved() {
        List<Saved> list = new ArrayList<>();
        String s = sp.getString("saved", "");
        if (s.isEmpty()) return list;
        for (String line : s.split("\n")) {
            String[] f = line.split("\\|", -1);
            if (f.length < 4) continue;
            long d = 0;
            int t = 0;
            try {
                d = Long.parseLong(f[1]);
            } catch (NumberFormatException ignored) {
            }
            int tc = ColorMath.parseHex(f[3]);
            if (tc != -1) t = tc;
            List<Pigment> mix = decodeMix(f[2]);
            if (mix.isEmpty()) continue;
            list.add(new Saved(f[0], d, mix, t));
        }
        return list;
    }

    void saveSaved(List<Saved> list) {
        StringBuilder sb = new StringBuilder();
        for (Saved v : list) {
            sb.append(Pigment.clean(v.name)).append('|').append(v.date).append('|')
                    .append(encodeMix(v.mix)).append('|')
                    .append(v.target == 0 ? "-" : ColorMath.hex(v.target)).append('\n');
        }
        sp.edit().putString("saved", sb.toString()).apply();
    }
}
