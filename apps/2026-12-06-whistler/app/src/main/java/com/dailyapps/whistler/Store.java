package com.dailyapps.whistler;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** Saved takes, kept as tab/newline separated text in SharedPreferences. */
public final class Store {
    private Store() { }

    public static final class Take {
        public long id;
        public String name = "";
        public int bpm = 100;
        public double offset;
        public String keyLabel = "";
        public List<Note> notes = new ArrayList<>();
    }

    private static String clean(String s) { return s.replace('\t', ' ').replace('\n', ' '); }

    public static List<Take> load(SharedPreferences p) {
        List<Take> out = new ArrayList<>();
        String all = p.getString("takes", "");
        if (all.isEmpty()) return out;
        for (String line : all.split("\n")) {
            try {
                String[] f = line.split("\t", -1);
                if (f.length < 6) continue;
                Take t = new Take();
                t.id = Long.parseLong(f[0]);
                t.name = f[1];
                t.bpm = Integer.parseInt(f[2]);
                t.offset = Double.parseDouble(f[3]);
                t.keyLabel = f[4];
                for (String s : f[5].split(";")) {
                    if (s.isEmpty()) continue;
                    String[] x = s.split(":");
                    t.notes.add(new Note(Double.parseDouble(x[0]), Double.parseDouble(x[1]), Integer.parseInt(x[2])));
                }
                out.add(t);
            } catch (Exception ignored) { }
        }
        return out;
    }

    public static void save(SharedPreferences p, List<Take> list) {
        StringBuilder sb = new StringBuilder();
        for (Take t : list) {
            sb.append(t.id).append('\t').append(clean(t.name)).append('\t').append(t.bpm).append('\t')
                    .append(t.offset).append('\t').append(clean(t.keyLabel)).append('\t');
            for (Note n : t.notes) sb.append(n.start).append(':').append(n.dur).append(':').append(n.midi).append(';');
            sb.append('\n');
        }
        p.edit().putString("takes", sb.toString()).apply();
    }
}
