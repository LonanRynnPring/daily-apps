package com.dailyapps.spectropaint;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** SharedPreferences persistence: current canvas, settings and the saved library. */
final class Store {
    static final class Piece {
        String name;
        double dur;
        int timbre;
        byte[] g;
        long ts;
    }

    private Store() {
    }

    static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("spectropaint", Context.MODE_PRIVATE);
    }

    static String enc(byte[] g) {
        try {
            Deflater d = new Deflater(9);
            d.setInput(g);
            d.finish();
            byte[] buf = new byte[g.length + 128];
            int n = d.deflate(buf);
            d.end();
            return Base64.encodeToString(buf, 0, n, Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

    static byte[] dec(String s) {
        byte[] out = new byte[Grid.ROWS * Grid.COLS];
        try {
            byte[] z = Base64.decode(s, Base64.NO_WRAP);
            Inflater inf = new Inflater();
            inf.setInput(z);
            int n = 0;
            while (n < out.length && !inf.finished()) {
                int k = inf.inflate(out, n, out.length - n);
                if (k == 0 && (inf.needsInput() || inf.needsDictionary())) break;
                n += k;
            }
            inf.end();
        } catch (Exception ignored) {
        }
        return out;
    }

    static List<Piece> list(Context c) {
        List<Piece> res = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("lib", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Piece p = new Piece();
                p.name = o.getString("n");
                p.dur = o.optDouble("d", 8);
                p.timbre = o.optInt("t", 0);
                p.ts = o.optLong("ts", 0);
                p.g = dec(o.getString("g"));
                res.add(p);
            }
        } catch (Exception ignored) {
        }
        return res;
    }

    static void saveAll(Context c, List<Piece> l) {
        try {
            JSONArray a = new JSONArray();
            for (Piece p : l) {
                JSONObject o = new JSONObject();
                o.put("n", p.name);
                o.put("d", p.dur);
                o.put("t", p.timbre);
                o.put("ts", p.ts);
                o.put("g", enc(p.g));
                a.put(o);
            }
            sp(c).edit().putString("lib", a.toString()).apply();
        } catch (Exception ignored) {
        }
    }
}
