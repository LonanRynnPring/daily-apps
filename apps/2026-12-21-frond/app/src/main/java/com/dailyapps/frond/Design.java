package com.dailyapps.frond;

/** One L-system design plus its look. */
public class Design {
    public long id;
    public String name = "Untitled";
    public String axiom = "F";
    public String rules = "F=F[+F]F[-F]F";
    public float angle = 25f;
    public int iter = 4;
    public float start = 90f;
    public float angJit = 0f;
    public float lenJit = 0f;
    public float shrink = 1f;
    public float thick = 3f;
    public float taper = 1f;
    public int trunk = 0xFF6B4A2B, tip = 0xFF7CE06A, bloom = 0xFFFFD1E8, bg = 0xFF0F1A14;
    public int mode = 0;
    public boolean tips = false;
    public int seed = 1;

    public Design copy() {
        Design d = new Design();
        d.id = id; d.name = name; d.axiom = axiom; d.rules = rules;
        d.angle = angle; d.iter = iter; d.start = start; d.angJit = angJit;
        d.lenJit = lenJit; d.shrink = shrink; d.thick = thick; d.taper = taper;
        d.trunk = trunk; d.tip = tip; d.bloom = bloom; d.bg = bg;
        d.mode = mode; d.tips = tips; d.seed = seed;
        return d;
    }

    private static String clean(String s) {
        return s.replace("~", " ").replace("\n", " ").replace("\r", " ").replace(";", " ");
    }

    public String toCode() {
        StringBuilder b = new StringBuilder("FRND1~");
        b.append(id).append('~').append(clean(name)).append('~').append(clean(axiom)).append('~');
        String r = rules.replace("~", "").replace("\r", "").trim().replace("\n", ";");
        b.append(r).append('~');
        b.append(angle).append('~').append(iter).append('~').append(start).append('~');
        b.append(angJit).append('~').append(lenJit).append('~').append(shrink).append('~');
        b.append(thick).append('~').append(taper).append('~');
        b.append(Integer.toHexString(trunk)).append('~').append(Integer.toHexString(tip)).append('~');
        b.append(Integer.toHexString(bloom)).append('~').append(Integer.toHexString(bg)).append('~');
        b.append(mode).append('~').append(tips ? 1 : 0).append('~').append(seed);
        return b.toString();
    }

    public static Design fromCode(String s) {
        if (s == null) return null;
        s = s.trim();
        int at = s.indexOf("FRND1~");
        if (at < 0) return null;
        s = s.substring(at);
        // stop at first whitespace after the code (rules use ';' so no newlines inside)
        int nl = s.indexOf('\n');
        if (nl >= 0) s = s.substring(0, nl).trim();
        String[] p = s.split("~", -1);
        if (p.length < 20) return null;
        try {
            Design d = new Design();
            d.id = Long.parseLong(p[1].trim());
            d.name = p[2];
            d.axiom = p[3];
            d.rules = p[4].replace(";", "\n");
            d.angle = Float.parseFloat(p[5]);
            d.iter = Integer.parseInt(p[6]);
            d.start = Float.parseFloat(p[7]);
            d.angJit = Float.parseFloat(p[8]);
            d.lenJit = Float.parseFloat(p[9]);
            d.shrink = Float.parseFloat(p[10]);
            d.thick = Float.parseFloat(p[11]);
            d.taper = Float.parseFloat(p[12]);
            d.trunk = (int) Long.parseLong(p[13], 16);
            d.tip = (int) Long.parseLong(p[14], 16);
            d.bloom = (int) Long.parseLong(p[15], 16);
            d.bg = (int) Long.parseLong(p[16], 16);
            d.mode = Integer.parseInt(p[17]);
            d.tips = p[18].trim().equals("1");
            d.seed = Integer.parseInt(p[19].trim());
            if (d.iter < 1) d.iter = 1;
            if (d.iter > 14) d.iter = 14;
            if (d.mode < 0 || d.mode > 3) d.mode = 0;
            return d;
        } catch (Exception e) {
            return null;
        }
    }
}
