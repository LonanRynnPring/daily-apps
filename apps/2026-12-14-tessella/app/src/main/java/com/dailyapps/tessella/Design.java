package com.dailyapps.tessella;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** One tile design: its tiling type, the bendable edges and the drawings on the tile. */
class Design {
    static final int SLIDE = 0, GLIDE = 1, PINWHEEL = 2, HALFTURN = 3, HEX_SLIDE = 4, HEX_SPIN = 5, TRI_SPIN = 6;

    static final String[] TYPE_NAMES = {
            "Square slide", "Square glide", "Square pinwheel", "Square half-turn",
            "Hexagon slide", "Hexagon spin", "Triangle spin"};
    static final String[] TYPE_HELP = {
            "Opposite edges are copies: tiles just slide into place.",
            "Top and bottom mirror each other, so every other row faces the other way.",
            "Neighbouring edges turn about a corner: four tiles spin around a point.",
            "Each edge is point-symmetric about its middle: tiles flip upside down.",
            "Three pairs of opposite edges, like a honeycomb.",
            "Three tiles spin around shared corners (the classic lizard layout).",
            "Six triangles spin round a point like a snowflake."};

    static class Stroke {
        int color;
        boolean dot;
        final List<float[]> pts = new ArrayList<>();
    }

    String name = "Untitled";
    int type = SLIDE;
    int palette = 0;
    boolean smooth = true;
    /** Interior control points of each free edge, as (along, outward) fractions of the edge. */
    final List<List<float[]>> edges = new ArrayList<>();
    final List<Stroke> strokes = new ArrayList<>();

    Design(int type) {
        this.type = type;
        for (int i = 0; i < freeEdges(type).length; i++) {
            List<float[]> l = new ArrayList<>();
            l.add(new float[]{isHalf(type, i) ? 0.25f : 0.5f, 0f});
            edges.add(l);
        }
    }

    static int[] freeEdges(int type) {
        switch (type) {
            case SLIDE:
            case GLIDE:
                return new int[]{0, 3};
            case PINWHEEL:
                return new int[]{0, 2};
            case HALFTURN:
                return new int[]{0, 1, 2, 3};
            case HEX_SLIDE:
                return new int[]{0, 1, 2};
            case HEX_SPIN:
                return new int[]{0, 2, 4};
            default:
                return new int[]{0, 1};
        }
    }

    /** Half edges store only their first half; the second half is a 180 degree copy. */
    static boolean isHalf(int type, int freeIndex) {
        return type == HALFTURN || (type == TRI_SPIN && freeIndex == 1);
    }

    static float[][] vertices(int type) {
        if (type == TRI_SPIN) {
            return new float[][]{{0, 0}, {1, 0}, {0.5f, 0.8660254f}};
        }
        if (type == HEX_SLIDE || type == HEX_SPIN) {
            float[][] v = new float[6][2];
            for (int k = 0; k < 6; k++) {
                v[k][0] = (float) Math.cos(Math.PI / 3 * k);
                v[k][1] = (float) Math.sin(Math.PI / 3 * k);
            }
            return v;
        }
        return new float[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}};
    }

    Design copy() {
        try {
            return fromJson(toJson());
        } catch (JSONException e) {
            return new Design(type);
        }
    }

    JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("n", name);
        o.put("t", type);
        o.put("p", palette);
        o.put("s", smooth);
        JSONArray es = new JSONArray();
        for (List<float[]> e : edges) es.put(points(e));
        o.put("e", es);
        JSONArray ss = new JSONArray();
        for (Stroke s : strokes) {
            JSONObject so = new JSONObject();
            so.put("c", s.color);
            so.put("d", s.dot);
            so.put("p", points(s.pts));
            ss.put(so);
        }
        o.put("k", ss);
        return o;
    }

    private static JSONArray points(List<float[]> list) throws JSONException {
        JSONArray a = new JSONArray();
        for (float[] p : list) {
            a.put(Math.round(p[0] * 1000) / 1000.0);
            a.put(Math.round(p[1] * 1000) / 1000.0);
        }
        return a;
    }

    private static void readPoints(JSONArray a, List<float[]> out) throws JSONException {
        out.clear();
        for (int i = 0; i + 1 < a.length() && i < 800; i += 2) {
            float x = (float) a.getDouble(i);
            float y = (float) a.getDouble(i + 1);
            out.add(new float[]{Math.max(-3, Math.min(3, x)), Math.max(-3, Math.min(3, y))});
        }
    }

    static Design fromJson(JSONObject o) throws JSONException {
        int t = o.getInt("t");
        if (t < 0 || t >= TYPE_NAMES.length) throw new JSONException("bad type");
        Design d = new Design(t);
        d.name = o.optString("n", "Untitled");
        d.palette = Math.max(0, o.optInt("p", 0)) % Renderer.PALETTES.length;
        d.smooth = o.optBoolean("s", true);
        JSONArray es = o.getJSONArray("e");
        for (int i = 0; i < d.edges.size() && i < es.length(); i++) {
            readPoints(es.getJSONArray(i), d.edges.get(i));
        }
        JSONArray ss = o.optJSONArray("k");
        if (ss != null) {
            for (int i = 0; i < ss.length() && i < 200; i++) {
                JSONObject so = ss.getJSONObject(i);
                Stroke s = new Stroke();
                s.color = Math.max(0, Math.min(2, so.optInt("c", 0)));
                s.dot = so.optBoolean("d", false);
                readPoints(so.getJSONArray("p"), s.pts);
                if (!s.pts.isEmpty()) d.strokes.add(s);
            }
        }
        return d;
    }

    /** Randomises the edges, keeping the first result whose outline does not cross itself. */
    void randomise(Random r) {
        for (int attempt = 0; attempt < 60; attempt++) {
            float wild = 0.3f - attempt * 0.004f;
            for (int i = 0; i < edges.size(); i++) {
                List<float[]> e = edges.get(i);
                e.clear();
                boolean half = isHalf(type, i);
                int count = half ? 1 + r.nextInt(2) : 2 + r.nextInt(3);
                float span = half ? 0.5f : 1f;
                for (int k = 0; k < count; k++) {
                    float t = span * (k + 0.5f + (r.nextFloat() - 0.5f) * 0.7f) / count;
                    float n = (r.nextFloat() * 2 - 1) * wild;
                    e.add(new float[]{t, n});
                }
            }
            if (!Geometry.selfCrosses(this)) return;
        }
    }

    private static Design make(String name, int type, int palette, boolean smooth, float[]... e) {
        Design d = new Design(type);
        d.name = name;
        d.palette = palette;
        d.smooth = smooth;
        for (int i = 0; i < e.length && i < d.edges.size(); i++) {
            d.edges.get(i).clear();
            for (int k = 0; k + 1 < e[i].length; k += 2) {
                d.edges.get(i).add(new float[]{e[i][k], e[i][k + 1]});
            }
        }
        return d;
    }

    private void addStroke(int color, boolean dot, float... xy) {
        Stroke s = new Stroke();
        s.color = color;
        s.dot = dot;
        for (int i = 0; i + 1 < xy.length; i += 2) s.pts.add(new float[]{xy[i], xy[i + 1]});
        strokes.add(s);
    }

    static List<Design> starters() {
        List<Design> list = new ArrayList<>();
        // Outward is negative n on every edge.
        Design cat = make("Cats", SLIDE, 1, false,
                new float[]{0.1f, -0.04f, 0.17f, -0.27f, 0.36f, -0.1f, 0.64f, -0.1f, 0.83f, -0.27f, 0.9f, -0.04f},
                new float[]{0.3f, 0.07f, 0.5f, 0.13f, 0.7f, 0.07f});
        cat.addStroke(1, true, 0.32f, 0.3f);
        cat.addStroke(1, true, 0.68f, 0.3f);
        cat.addStroke(0, false, 0.45f, 0.46f, 0.5f, 0.52f, 0.55f, 0.46f);
        cat.addStroke(0, false, 0.38f, 0.6f, 0.5f, 0.56f, 0.62f, 0.6f);
        cat.addStroke(0, false, 0.12f, 0.44f, 0.32f, 0.5f);
        cat.addStroke(0, false, 0.88f, 0.44f, 0.68f, 0.5f);
        list.add(cat);
        float[] knob = {0.38f, 0f, 0.42f, -0.06f, 0.34f, -0.16f, 0.42f, -0.25f, 0.58f, -0.25f,
                0.66f, -0.16f, 0.58f, -0.06f, 0.62f, 0f};
        float[] hole = {0.38f, 0f, 0.42f, 0.06f, 0.34f, 0.16f, 0.42f, 0.25f, 0.58f, 0.25f,
                0.66f, 0.16f, 0.58f, 0.06f, 0.62f, 0f};
        list.add(make("Jigsaw", SLIDE, 0, true, knob, hole));
        list.add(make("Windmills", PINWHEEL, 2, false,
                new float[]{0.35f, -0.28f, 0.6f, 0.02f},
                new float[]{0.4f, -0.04f, 0.65f, -0.26f}));
        list.add(make("Honey blooms", HEX_SPIN, 3, true,
                new float[]{0.3f, -0.24f, 0.7f, 0.2f},
                new float[]{0.3f, -0.24f, 0.7f, 0.2f},
                new float[]{0.3f, -0.24f, 0.7f, 0.2f}));
        list.add(make("Leaf drift", GLIDE, 4, true,
                new float[]{0.2f, -0.18f, 0.5f, -0.1f, 0.8f, 0.08f},
                new float[]{0.3f, 0.2f, 0.7f, -0.14f}));
        list.add(make("Snow stars", TRI_SPIN, 5, false,
                new float[]{0.35f, 0.02f, 0.5f, -0.24f, 0.65f, 0.02f},
                new float[]{0.2f, 0f, 0.3f, -0.16f}));
        return list;
    }
}
