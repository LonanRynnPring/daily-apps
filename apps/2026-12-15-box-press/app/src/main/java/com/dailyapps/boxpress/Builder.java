package com.dailyapps.boxpress;

import java.util.ArrayList;
import java.util.List;

/** Turns a BoxSpec into flat templates with fold information. */
public final class Builder {
    private Builder() {
    }

    public static List<Piece> build(BoxSpec s) {
        List<Piece> out = new ArrayList<>();
        float c = Math.max(0, s.clearance);
        float l = s.length + 2 * c, w = s.width + 2 * c, h = s.height + 2 * c;
        switch (s.type) {
            case BoxSpec.TUCK:
                out.add(tuck(l, w, h));
                break;
            case BoxSpec.TRAY: {
                Piece base = tray("Base", l, w, h, s.doubleWall);
                out.add(base);
                if (s.lid) {
                    float wall = s.doubleWall ? 2f : 1f;
                    float lidH = Math.max(8, Math.min(h, h * 0.35f + 4));
                    Piece lid = tray("Lid", l + wall + 1, w + wall + 1, lidH, s.doubleWall);
                    lid.stand = Piece.STAND_BASE_UP;
                    lid.oy = h + lidH + Math.max(10, h * 0.3f);
                    out.add(lid);
                }
                break;
            }
            case BoxSpec.MATCHBOX: {
                Piece drawer = tray("Drawer", w, l, h, s.doubleWall);
                float sw = w + (s.doubleWall ? 3f : 2f), sh = h + 1.5f;
                Piece sleeve = sleeve(sw, sh, l);
                drawer.oz = l * 0.6f;
                drawer.oy = 0.7f;
                sleeve.oz = -l * 0.6f;
                out.add(sleeve);
                out.add(drawer);
                break;
            }
            case BoxSpec.HEX: {
                // length is the contents' width across; the hexagon must contain that circle.
                float side = (float) (l / Math.sqrt(3));
                out.add(hex("Base", side, h));
                if (s.lid) {
                    float lidH = Math.max(8, Math.min(h, h * 0.35f + 4));
                    Piece lid = hex("Lid", side + 1.2f, lidH);
                    lid.stand = Piece.STAND_BASE_UP;
                    lid.oy = h + lidH + Math.max(10, h * 0.3f);
                    out.add(lid);
                }
                break;
            }
            default:
                out.add(pyramid(l, w, h));
                break;
        }
        return out;
    }

    private static Panel rect(float x1, float y1, float x2, float y2) {
        return new Panel(x1, y1, x2, y1, x2, y2, x1, y2);
    }

    private static Piece tuck(float l, float w, float h) {
        Piece p = new Piece("Box");
        p.stand = Piece.STAND_UPRIGHT;
        float glue = Math.max(6, Math.min(15, w * 0.6f));
        float dust = Math.min(w * 0.75f, l * 0.45f);
        float tongue = Math.max(5, Math.min(Math.min(16, w * 0.6f), h * 0.3f));

        Panel front = p.add(rect(0, 0, l, h));
        front.label = true;
        float chamfer = Math.min(glue * 0.7f, h * 0.2f);
        Panel g = p.add(new Panel(0, 0, 0, h, -glue, h - chamfer, -glue, chamfer));
        g.flap = true;
        g.hinge(front, 0, 0, 0, h, 90, 0);
        Panel right = p.add(rect(l, 0, l + w, h));
        right.hinge(front, l, 0, l, h, 90, 0);
        Panel back = p.add(rect(l + w, 0, 2 * l + w, h));
        back.hinge(right, l + w, 0, l + w, h, 90, 0);
        Panel left = p.add(rect(2 * l + w, 0, 2 * l + 2 * w, h));
        left.hinge(back, 2 * l + w, 0, 2 * l + w, h, 90, 0);

        Panel[] sides = {right, left};
        float[] sx = {l, 2 * l + w};
        for (int i = 0; i < 2; i++) {
            float x = sx[i];
            float in = Math.min(w * 0.18f, dust * 0.5f);
            Panel top = p.add(new Panel(x, 0, x + w, 0, x + w - in, -dust, x + in, -dust));
            top.flap = true;
            top.hinge(sides[i], x, 0, x + w, 0, 90, 1);
            Panel bot = p.add(new Panel(x, h, x + w, h, x + w - in, h + dust, x + in, h + dust));
            bot.flap = true;
            bot.hinge(sides[i], x, h, x + w, h, 90, 1);
        }

        float bx = l + w;
        float round = Math.min(tongue * 0.6f, l * 0.2f);
        for (int i = 0; i < 2; i++) {
            float y0 = i == 0 ? 0 : h;
            float dir = i == 0 ? -1 : 1;
            float y1 = y0 + dir * w;
            float y2 = y1 + dir * tongue;
            Panel end = p.add(rect(bx, Math.min(y0, y1), bx + l, Math.max(y0, y1)));
            end.hinge(back, bx, y0, bx + l, y0, 90, 3);
            Panel t = p.add(new Panel(bx + 0.5f, y1, bx + l - 0.5f, y1,
                    bx + l - 0.5f, y2 - dir * round, bx + l - 0.5f - round, y2,
                    bx + 0.5f + round, y2, bx + 0.5f, y2 - dir * round));
            t.flap = true;
            t.hinge(end, bx + 0.5f, y1, bx + l - 0.5f, y1, 90, 2);
        }
        return p;
    }

    /** Open tray: end walls carry corner tabs, side walls can roll over to trap them. */
    private static Piece tray(String name, float l, float w, float h, boolean dbl) {
        Piece p = new Piece(name);
        Panel base = p.add(rect(0, 0, l, w));
        if ("Lid".equals(name)) base.label = true;
        float tab = Math.max(5, Math.min(h * 0.9f, w * 0.45f));
        float ch = Math.min(tab, h) * 0.3f;

        for (int end = 0; end < 2; end++) {
            float y0 = end == 0 ? 0 : w;
            float dir = end == 0 ? -1 : 1;
            float y1 = y0 + dir * h;
            Panel wall = p.add(rect(0, Math.min(y0, y1), l, Math.max(y0, y1)));
            wall.hinge(base, 0, y0, l, y0, 90, 1);
            if (end == 0 && !"Lid".equals(name)) wall.label = true;
            for (int side = 0; side < 2; side++) {
                float x0 = side == 0 ? 0 : l;
                float x1 = x0 + (side == 0 ? -tab : tab);
                Panel t = p.add(new Panel(x0, y0, x1, y0 + dir * ch,
                        x1, y1 - dir * ch, x0, y1));
                t.flap = true;
                t.hinge(wall, x0, y0, x0, y1, 90, 0);
            }
        }

        for (int side = 0; side < 2; side++) {
            float x0 = side == 0 ? 0 : l;
            float dir = side == 0 ? -1 : 1;
            float x1 = x0 + dir * h;
            Panel wall = p.add(rect(Math.min(x0, x1), 0, Math.max(x0, x1), w));
            wall.hinge(base, x0, 0, x0, w, 90, 2);
            if (dbl) {
                float x2 = x1 + dir * 1.2f;
                Panel rim = p.add(rect(Math.min(x1, x2), 0, Math.max(x1, x2), w));
                rim.hinge(wall, x1, 0, x1, w, 90, 3);
                float x3 = x2 + dir * (h - 0.6f);
                Panel inner = p.add(new Panel(x2, 0.7f, x3, 1.5f, x3, w - 1.5f, x2, w - 0.7f));
                inner.flap = true;
                inner.hinge(rim, x2, 0.7f, x2, w - 0.7f, 90, 4);
            }
        }
        return p;
    }

    private static Piece sleeve(float w, float h, float len) {
        Piece p = new Piece("Sleeve");
        float glue = Math.max(6, Math.min(14, h * 0.8f));
        Panel bottom = p.add(rect(0, 0, w, len));
        float ch = Math.min(glue * 0.7f, len * 0.2f);
        Panel g = p.add(new Panel(0, 0, 0, len, -glue, len - ch, -glue, ch));
        g.flap = true;
        g.hinge(bottom, 0, 0, 0, len, 90, 0);
        Panel right = p.add(rect(w, 0, w + h, len));
        right.hinge(bottom, w, 0, w, len, 90, 1);
        Panel top = p.add(rect(w + h, 0, 2 * w + h, len));
        top.hinge(right, w + h, 0, w + h, len, 90, 1);
        top.label = true;
        top.labelTurn = 90;
        Panel left = p.add(rect(2 * w + h, 0, 2 * w + 2 * h, len));
        left.hinge(top, 2 * w + h, 0, 2 * w + h, len, 90, 1);
        return p;
    }

    private static Piece hex(String name, float side, float h) {
        Piece p = new Piece(name);
        float[] vx = new float[6], vy = new float[6];
        float[] pts = new float[12];
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(60 * i);
            vx[i] = (float) (side * Math.cos(a));
            vy[i] = (float) (side * Math.sin(a));
            pts[i * 2] = vx[i];
            pts[i * 2 + 1] = vy[i];
        }
        Panel base = p.add(new Panel(pts));
        boolean isLid = "Lid".equals(name);
        if (isLid) base.label = true;
        float tab = Math.max(3, Math.min(Math.min(12, side * 0.35f), h * 0.4f));
        for (int i = 0; i < 6; i++) {
            int j = (i + 1) % 6;
            double mid = Math.toRadians(60 * i + 30);
            float nx = (float) Math.cos(mid), ny = (float) Math.sin(mid);
            float ux = (vx[j] - vx[i]) / side, uy = (vy[j] - vy[i]) / side;
            Panel wall = p.add(new Panel(vx[i], vy[i], vx[j], vy[j],
                    vx[j] + nx * h, vy[j] + ny * h, vx[i] + nx * h, vy[i] + ny * h));
            wall.hinge(base, vx[i], vy[i], vx[j], vy[j], 90, 1);
            // The wall whose outward direction is up the sheet faces the viewer.
            if (!isLid && i == 4) wall.label = true;
            float far = h - tab * 0.3f;
            Panel t = p.add(new Panel(vx[j], vy[j],
                    vx[j] + ux * tab + nx * tab * 1.4f, vy[j] + uy * tab + ny * tab * 1.4f,
                    vx[j] + ux * tab + nx * far, vy[j] + uy * tab + ny * far,
                    vx[j] + nx * h, vy[j] + ny * h));
            t.flap = true;
            t.hinge(wall, vx[j], vy[j], vx[j] + nx * h, vy[j] + ny * h, 60, 0);
        }
        return p;
    }

    private static Piece pyramid(float l, float w, float h) {
        Piece p = new Piece("Pyramid");
        Panel base = p.add(rect(0, 0, l, w));
        // Slant heights of the faces over the long (l) edges and short (w) edges.
        float sl = (float) Math.hypot(h, w / 2);
        float sw = (float) Math.hypot(h, l / 2);
        float foldL = (float) (180 - Math.toDegrees(Math.atan2(h, w / 2)));
        float foldW = (float) (180 - Math.toDegrees(Math.atan2(h, l / 2)));
        float tabFold = (float) Math.toDegrees(Math.acos((w / 2) * (l / 2) / (sl * sw)));

        float[][] edges = {
                {l, 0, 0, 0, l / 2, -sl},
                {0, w, l, w, l / 2, w + sl},
                {0, 0, 0, w, -sw, w / 2},
                {l, w, l, 0, l + sw, w / 2},
        };
        for (int i = 0; i < 4; i++) {
            float[] e = edges[i];
            Panel face = p.add(new Panel(e[0], e[1], e[2], e[3], e[4], e[5]));
            face.hinge(base, e[0], e[1], e[2], e[3], i < 2 ? foldL : foldW, 1);
            if (i == 0) face.label = true;
            if (i < 2) {
                addSlantTab(p, face, e[0], e[1], e[4], e[5], e[2], e[3], tabFold, l, w);
                addSlantTab(p, face, e[2], e[3], e[4], e[5], e[0], e[1], tabFold, l, w);
            }
        }
        return p;
    }

    /** Glue tab on the edge a-b of a triangle whose third corner is c. */
    private static void addSlantTab(Piece p, Panel face, float ax, float ay, float bx, float by,
                                    float cx, float cy, float fold, float l, float w) {
        float dx = bx - ax, dy = by - ay;
        float len = (float) Math.hypot(dx, dy);
        float ux = dx / len, uy = dy / len;
        float nx = -uy, ny = ux;
        if ((cx - ax) * nx + (cy - ay) * ny > 0) {
            nx = -nx;
            ny = -ny;
        }
        float tab = Math.max(3, Math.min(10, Math.min(l, w) * 0.18f));
        float a = Math.min(tab * 1.3f, len * 0.25f);
        float b = Math.min(tab * 2.2f, len * 0.4f);
        Panel t = p.add(new Panel(ax, ay,
                ax + ux * a + nx * tab, ay + uy * a + ny * tab,
                bx - ux * b + nx * tab, by - uy * b + ny * tab,
                bx, by));
        t.flap = true;
        t.hinge(face, ax, ay, bx, by, fold, 0);
    }
}
