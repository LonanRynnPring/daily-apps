package com.dailyapps.trusslab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Locale;

/** Draws the truss, handles editing gestures and runs the drive and break simulations. */
public class TrussView extends View {
    public static final int MOVE = 0, BEAM = 1, LOAD = 2, SUPPORT = 3, ERASE = 4;
    public static final int EDIT = 0, DRIVE = 1, BREAK = 2;
    private static final int RAMP = 0, SNAP = 1, FALL = 2, HELD = 3;

    public interface Listener {
        void beforeEdit();
        void changed();
        void editJoint(int joint);
        void editLoad(int joint);
        void editMember(int member);
        void message(String text);
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final DashPathEffect dash;
    private final float dp;

    private Model model = new Model();
    private Solver.Result result;
    private Listener listener;
    private int tool = BEAM, mode = EDIT;
    private boolean labels = true, bend;
    public int selected = -1;

    private float scale = 80, ox, oy;
    private boolean needFit = true;

    // gesture state
    private float downX, downY, lastX, lastY, pinchDist;
    private boolean dragging, pinched, movedJoint;
    private int downJoint = -1, pending = -1;

    // drive
    private ArrayList<Integer> deck;
    private long modeStart;

    // break
    private boolean[] off;
    private int phase;
    private double from, target, factor, exaggeration;
    private long phaseStart, lastFrame;
    private double[] px, py, qx, qy;
    private int critical = -1;

    public TrussView(Context c) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        dash = new DashPathEffect(new float[]{6 * dp, 5 * dp}, 0);
        text.setTextAlign(Paint.Align.CENTER);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setModel(Model m, boolean refit) {
        model = m;
        mode = EDIT;
        selected = -1;
        pending = -1;
        if (refit) needFit = true;
        solve();
    }

    public void solve() {
        result = Solver.solve(model);
        invalidate();
    }

    public Solver.Result result() {
        return result;
    }

    public int mode() {
        return mode;
    }

    public void setTool(int t) {
        tool = t;
        pending = -1;
        stop();
    }

    public void setLabels(boolean on) {
        labels = on;
        invalidate();
    }

    public boolean bending() {
        return bend;
    }

    public void setBend(boolean on) {
        bend = on;
        invalidate();
    }

    public void stop() {
        mode = EDIT;
        solve();
    }

    public void fit() {
        needFit = true;
        invalidate();
    }

    private void doFit() {
        if (getWidth() == 0 || getHeight() == 0) return;
        double[] b = model.bounds();
        double w = Math.max(2, b[2] - b[0]), h = Math.max(2, b[3] - b[1]);
        scale = (float) Math.min((getWidth() - 70 * dp) / w, (getHeight() - 150 * dp) / h);
        scale = Math.max(10 * dp, scale);
        ox = (float) (getWidth() / 2.0 - (b[0] + b[2]) / 2 * scale);
        oy = (float) (getHeight() / 2.0 + (b[1] + b[3]) / 2 * scale);
        needFit = false;
    }

    // ---------------------------------------------------------------- simulations

    public boolean startDrive() {
        solve();
        if (!result.ok) {
            listener.message("Make the structure stable before driving over it.");
            return false;
        }
        deck = Solver.deck(model);
        if (deck.size() < 2) {
            listener.message("Needs a support, plus at least one more joint level with it, to form a deck.");
            return false;
        }
        mode = DRIVE;
        selected = -1;
        pending = -1;
        modeStart = SystemClock.uptimeMillis();
        invalidate();
        return true;
    }

    public boolean startBreak() {
        solve();
        if (!result.ok) {
            listener.message("It's already falling down: make it stable first.");
            return false;
        }
        Solver.Capacity cap = Solver.capacity(model, null);
        if (cap.member < 0 || cap.factor > 100000) {
            listener.message("Add a load with the Load tool, then try breaking it.");
            return false;
        }
        off = new boolean[model.members.size()];
        mode = BREAK;
        selected = -1;
        pending = -1;
        beginRamp(0, cap.factor, cap.member);
        listener.message("Increasing the load until something gives…");
        invalidate();
        return true;
    }

    private void beginRamp(double a, double b, int member) {
        from = a;
        target = b;
        factor = a;
        critical = member;
        phase = RAMP;
        phaseStart = SystemClock.uptimeMillis();
        Solver.Result end = Solver.solve(model, b, model.selfWeight ? 1 : 0, null, off);
        exaggeration = end.maxDisp > 0 ? model.span() * 0.05 / end.maxDisp : 0;
    }

    private void stepBreak() {
        long now = SystemClock.uptimeMillis();
        float t = (now - phaseStart) / 1000f;
        if (phase == RAMP) {
            double u = Math.min(1, t / 2.5);
            factor = from + (target - from) * u;
            result = Solver.solve(model, factor, model.selfWeight ? 1 : 0, null, off);
            if (u >= 1) snap();
        } else if (phase == SNAP) {
            if (t > 0.9f) afterSnap();
        } else if (phase == FALL) {
            double dt = Math.min(0.033, (now - lastFrame) / 1000.0);
            lastFrame = now;
            for (int s = 0; s < 4; s++) fall(dt / 4);
            if (t > 7) phase = HELD;
        }
    }

    private void snap() {
        int n = 0;
        for (int i = 0; i < off.length; i++) {
            if (!off[i] && (i == critical || (result.ok && result.util[i] >= 0.999))) {
                off[i] = true;
                n++;
            }
        }
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        phase = SNAP;
        phaseStart = SystemClock.uptimeMillis();
        boolean tension = result.force.length > critical && result.force[critical] > 0;
        String how = tension ? "pulled apart"
                : Solver.bucklingGoverns(model, critical) ? "buckled" : "crushed";
        listener.message(String.format(Locale.UK,
                "Member %d %s at ×%.2f of your loads (%.1f kN)%s. Tap Break again to reset.",
                critical + 1, how, target, target * model.totalLoad(),
                n > 1 ? ", taking " + (n - 1) + " more with it" : ""));
    }

    private void afterSnap() {
        Solver.Result r = Solver.solve(model, target, model.selfWeight ? 1 : 0, null, off);
        if (r.ok) {
            Solver.Capacity cap = Solver.capacity(model, off);
            if (cap.member >= 0 && cap.factor <= 100000) {
                result = r;
                if (cap.factor <= target + 1e-6) {
                    critical = cap.member;
                    snap();
                } else {
                    listener.message("It survived that: other members took over. Loading more…");
                    beginRamp(target, cap.factor, cap.member);
                }
                return;
            }
        }
        startFall();
    }

    private void startFall() {
        int n = model.joints.size();
        px = new double[n];
        py = new double[n];
        qx = new double[n];
        qy = new double[n];
        for (int j = 0; j < n; j++) {
            px[j] = qx[j] = dispX(j);
            py[j] = qy[j] = dispY(j);
        }
        phase = FALL;
        phaseStart = lastFrame = SystemClock.uptimeMillis();
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    private void fall(double dt) {
        int n = model.joints.size();
        double floor = floorY();
        for (int j = 0; j < n; j++) {
            Model.Joint jt = model.joints.get(j);
            if (jt.support == Model.PIN) continue;
            double vx = (px[j] - qx[j]) * 0.998, vy = (py[j] - qy[j]) * 0.998;
            qx[j] = px[j];
            qy[j] = py[j];
            double ax = Math.signum(jt.fx) * 5;
            double ay = -9.81 + Math.signum(jt.fy) * 5;
            if (jt.support != Model.WALL) px[j] += vx + ax * dt * dt;
            if (jt.support != Model.ROLLER) py[j] += vy + ay * dt * dt;
            if (py[j] < floor) {
                py[j] = floor;
                qx[j] = px[j] - (px[j] - qx[j]) * 0.6;
            }
        }
        for (int it = 0; it < 6; it++) {
            for (int i = 0; i < model.members.size(); i++) {
                if (off[i]) continue;
                Model.Member m = model.members.get(i);
                double rest = model.length(m);
                double dx = px[m.b] - px[m.a], dy = py[m.b] - py[m.a];
                double d = Math.hypot(dx, dy);
                if (d < 1e-6) continue;
                if (it == 0 && Math.abs(d - rest) > rest * 0.2) {
                    off[i] = true;
                    continue;
                }
                double wa = model.joints.get(m.a).support == Model.PIN ? 0 : 1;
                double wb = model.joints.get(m.b).support == Model.PIN ? 0 : 1;
                if (wa + wb == 0) continue;
                double c = (d - rest) / d / (wa + wb) * 0.9;
                px[m.a] += dx * c * wa;
                py[m.a] += dy * c * wa;
                px[m.b] -= dx * c * wb;
                py[m.b] -= dy * c * wb;
            }
        }
    }

    private double floorY() {
        double[] b = model.bounds();
        return b[1] - Math.max(1, model.span() * 0.25);
    }

    private double dispX(int j) {
        double x = model.joints.get(j).x;
        return result != null && result.ok && 2 * j < result.u.length ? x + result.u[2 * j] * exaggeration : x;
    }

    private double dispY(int j) {
        double y = model.joints.get(j).y;
        return result != null && result.ok && 2 * j + 1 < result.u.length ? y + result.u[2 * j + 1] * exaggeration : y;
    }

    // ---------------------------------------------------------------- drawing

    private float sx(double x) {
        return (float) (ox + x * scale);
    }

    private float sy(double y) {
        return (float) (oy - y * scale);
    }

    private static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xff000000 | (r << 16) | (g << 8) | bl;
    }

    private int memberColour(int i) {
        if (result == null || !result.ok || i >= result.force.length) return 0xff8fa3b8;
        double f = result.force[i];
        if (Math.abs(f) < 1) return 0xff7d8da0;
        double u = result.util[i];
        if (u > 1.001 && mode != BREAK) return 0xffffeb3b;
        return mix(0xffc9d4df, f > 0 ? 0xff29b6f6 : 0xffff5a36, 0.4 + u);
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2, int colour, float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(colour);
        p.setStrokeWidth(width);
        c.drawLine(x1, y1, x2, y2, p);
    }

    private void label(Canvas c, String s, float x, float y, int colour) {
        text.setTextSize(11 * dp);
        float w = text.measureText(s) / 2 + 4 * dp;
        rect.set(x - w, y - 8 * dp, x + w, y + 8 * dp);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xd00b1b2e);
        c.drawRoundRect(rect, 4 * dp, 4 * dp, p);
        text.setColor(colour);
        c.drawText(s, x, y + 4 * dp, text);
    }

    private void arrow(Canvas c, float x1, float y1, float x2, float y2, int colour) {
        line(c, x1, y1, x2, y2, colour, 3 * dp);
        double a = Math.atan2(y2 - y1, x2 - x1);
        float h = 9 * dp;
        path.reset();
        path.moveTo(x2, y2);
        path.lineTo((float) (x2 - h * Math.cos(a - 0.45)), (float) (y2 - h * Math.sin(a - 0.45)));
        path.lineTo((float) (x2 - h * Math.cos(a + 0.45)), (float) (y2 - h * Math.sin(a + 0.45)));
        path.close();
        p.setStyle(Paint.Style.FILL);
        c.drawPath(path, p);
    }

    private static String kn(double newtons) {
        double k = Math.abs(newtons) / 1000;
        return String.format(Locale.UK, k >= 100 ? "%.0f" : k >= 1 ? "%.1f" : "%.2f", k);
    }

    private void drawGrid(Canvas c) {
        c.drawColor(0xff0f2339);
        double step = model.grid;
        while (step * scale < 14 * dp) step *= 2;
        double x0 = Math.floor(-ox / scale / step) * step;
        for (double x = x0; sx(x) <= getWidth(); x += step) {
            boolean major = Math.abs(x - Math.rint(x)) < 1e-6;
            line(c, sx(x), 0, sx(x), getHeight(), major ? 0xff24446a : 0xff183253, 1);
        }
        double y0 = Math.floor((oy - getHeight()) / scale / step) * step;
        for (double y = y0; sy(y) >= 0; y += step) {
            boolean major = Math.abs(y - Math.rint(y)) < 1e-6;
            line(c, 0, sy(y), getWidth(), sy(y), major ? 0xff24446a : 0xff183253, 1);
        }
    }

    private void drawSupport(Canvas c, float x, float y, int kind) {
        float s = 13 * dp;
        c.save();
        if (kind == Model.WALL) c.rotate(90, x, y);
        path.reset();
        path.moveTo(x, y);
        path.lineTo(x - s, y + s * 1.3f);
        path.lineTo(x + s, y + s * 1.3f);
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff66bb6a);
        c.drawPath(path, p);
        float base = y + s * 1.3f;
        if (kind != Model.PIN) {
            c.drawCircle(x - s / 2, base + 4 * dp, 3.5f * dp, p);
            c.drawCircle(x + s / 2, base + 4 * dp, 3.5f * dp, p);
            base += 8 * dp;
        }
        line(c, x - s * 1.3f, base + dp, x + s * 1.3f, base + dp, 0xff9ccc9f, 2 * dp);
        for (int i = -2; i <= 2; i++) {
            float hx = x + i * s / 2;
            line(c, hx, base + dp, hx - 5 * dp, base + 7 * dp, 0xff9ccc9f, dp);
        }
        c.restore();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        needFit = true;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (needFit) doFit();
        long now = SystemClock.uptimeMillis();
        boolean animate = false;
        double cartT = 0;
        if (mode == DRIVE) {
            cartT = ((now - modeStart) % 7000) / 7000.0;
            result = Solver.solve(model, 1, model.selfWeight ? 1 : 0,
                    Solver.cartLoads(model, deck, cartT, model.cart), null);
            animate = true;
        } else if (mode == BREAK) {
            stepBreak();
            animate = phase != HELD;
        }
        drawGrid(c);
        if (result == null) return;

        boolean falling = mode == BREAK && (phase == FALL || phase == HELD);
        if (mode != BREAK) {
            exaggeration = 0;
            if (bend && result.ok && result.maxDisp > 0) {
                double wave = mode == DRIVE ? 1 : 0.5 - 0.5 * Math.cos(now / 350.0);
                // While driving, use a fixed scale so the sag visibly follows the cart.
                double ref = mode == DRIVE ? Math.max(result.maxDisp, model.span() / 1500) : result.maxDisp;
                exaggeration = model.span() * 0.05 / ref * wave;
                animate = true;
            }
        }

        int nj = model.joints.size();
        float[] x = new float[nj], y = new float[nj];
        for (int j = 0; j < nj; j++) {
            x[j] = sx(falling ? px[j] : dispX(j));
            y[j] = sy(falling ? py[j] : dispY(j));
        }

        if (falling) line(c, 0, sy(floorY()) + 6 * dp, getWidth(), sy(floorY()) + 6 * dp, 0xff6d5b45, 4 * dp);

        if (exaggeration != 0 || falling) {
            for (Model.Member m : model.members) {
                Model.Joint a = model.joints.get(m.a), b = model.joints.get(m.b);
                line(c, sx(a.x), sy(a.y), sx(b.x), sy(b.y), 0x30ffffff, 2 * dp);
            }
        }

        for (int j = 0; j < nj; j++) {
            int s = model.joints.get(j).support;
            if (s != Model.FREE) drawSupport(c, x[j], y[j], s);
        }

        for (int i = 0; i < model.members.size(); i++) {
            Model.Member m = model.members.get(i);
            if (mode == BREAK && off[i]) {
                if (phase == SNAP && (now / 110) % 2 == 0) {
                    p.setPathEffect(dash);
                    line(c, x[m.a], y[m.a], x[m.b], y[m.b], 0xffffeb3b, 6 * dp);
                    p.setPathEffect(null);
                }
                continue;
            }
            float w = 5 * dp * Model.SECTIONS[m.section].width;
            if (i == selected) line(c, x[m.a], y[m.a], x[m.b], y[m.b], 0xffffffff, w + 7 * dp);
            int colour = falling ? 0xffb0bec5 : memberColour(i);
            boolean over = !falling && mode != BREAK && result.ok && result.util[i] > 1.001;
            line(c, x[m.a], y[m.a], x[m.b], y[m.b], colour, over && (now / 250) % 2 == 0 ? w + 4 * dp : w);
            if (over) animate = true;
        }

        if (!falling) {
            for (int j = 0; j < nj; j++) {
                Model.Joint jt = model.joints.get(j);
                if (!jt.loaded()) continue;
                double mag = Math.hypot(jt.fx, jt.fy);
                float ux = (float) (jt.fx / mag), uy = (float) (-jt.fy / mag);
                float len = 38 * dp;
                arrow(c, x[j] - ux * (len + 7 * dp), y[j] - uy * (len + 7 * dp),
                        x[j] - ux * 7 * dp, y[j] - uy * 7 * dp, 0xffffd54f);
                double shown = mode == BREAK ? mag * factor : mag;
                label(c, kn(shown * 1000) + " kN", x[j] - ux * (len + 17 * dp), y[j] - uy * (len + 17 * dp), 0xffffd54f);
            }
        }

        for (int j = 0; j < nj; j++) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xff0f2339);
            c.drawCircle(x[j], y[j], 6 * dp, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f * dp);
            p.setColor(j == pending ? 0xffffd54f : 0xffffffff);
            c.drawCircle(x[j], y[j], j == pending ? 10 * dp : 6 * dp, p);
            if (!result.ok && mode == EDIT && j < result.loose.length && result.loose[j]) {
                p.setColor(0xffff5252);
                c.drawCircle(x[j], y[j], (float) (13 + 4 * Math.sin(now / 160.0)) * dp, p);
                animate = true;
            }
        }

        if (labels && result.ok && !falling) {
            for (int i = 0; i < model.members.size(); i++) {
                if (mode == BREAK && off[i]) continue;
                Model.Member m = model.members.get(i);
                if (Math.hypot(x[m.b] - x[m.a], y[m.b] - y[m.a]) < 44 * dp) continue;
                double f = result.force[i];
                String s = Math.abs(f) < 1 ? "0" : kn(f);
                label(c, s, (x[m.a] + x[m.b]) / 2, (y[m.a] + y[m.b]) / 2,
                        Math.abs(f) < 1 ? 0xffb0bec5 : f > 0 ? 0xff81d4fa : 0xffffab91);
            }
            if (mode == EDIT && exaggeration == 0) {
                for (int j = 0; j < nj; j++) {
                    Model.Joint jt = model.joints.get(j);
                    if (jt.support == Model.FREE) continue;
                    double rf = Math.hypot(result.rx[j], result.ry[j]);
                    if (rf < 1) continue;
                    label(c, "R " + kn(rf) + " kN", x[j], y[j] + 44 * dp, 0xffa5d6a7);
                }
            }
        }

        if (mode == DRIVE) drawCart(c, cartT);

        if (mode == EDIT && tool == BEAM && dragging && !pinched) {
            float ax, ay;
            if (downJoint >= 0 && downJoint < nj) {
                ax = x[downJoint];
                ay = y[downJoint];
            } else {
                ax = sx(snapX(downX));
                ay = sy(snapY(downY));
            }
            int hit = hitJoint(lastX, lastY);
            float bx = hit >= 0 ? x[hit] : sx(snapX(lastX));
            float by = hit >= 0 ? y[hit] : sy(snapY(lastY));
            p.setPathEffect(dash);
            line(c, ax, ay, bx, by, 0xffffd54f, 3 * dp);
            p.setPathEffect(null);
            double len = Math.hypot((bx - ax) / scale, (by - ay) / scale);
            label(c, String.format(Locale.UK, "%.2f m", len), (ax + bx) / 2, (ay + by) / 2 - 20 * dp, 0xffffd54f);
        }

        if (model.joints.isEmpty()) {
            text.setTextSize(15 * dp);
            text.setColor(0xffb0c4de);
            c.drawText("Pick Beam, then drag to draw your first member", getWidth() / 2f, getHeight() / 2f, text);
        }
        drawLegend(c);
        if (animate) postInvalidateOnAnimation();
    }

    private void drawCart(Canvas c, double t) {
        double x0 = model.joints.get(deck.get(0)).x;
        double x1 = model.joints.get(deck.get(deck.size() - 1)).x;
        float cx = sx(x0 + (x1 - x0) * t);
        float base = sy(model.joints.get(deck.get(0)).y) - 6 * dp;
        for (int i = 0; i + 1 < deck.size(); i++) {
            int a = deck.get(i), b = deck.get(i + 1);
            float ax = sx(dispX(a)), bx = sx(dispX(b));
            if (cx >= ax && cx <= bx && bx > ax) {
                float s = (cx - ax) / (bx - ax);
                base = sy(dispY(a)) * (1 - s) + sy(dispY(b)) * s - 6 * dp;
            }
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xffffd54f);
        rect.set(cx - 18 * dp, base - 24 * dp, cx + 18 * dp, base - 8 * dp);
        c.drawRoundRect(rect, 5 * dp, 5 * dp, p);
        p.setColor(0xffeceff1);
        c.drawCircle(cx - 10 * dp, base - 5 * dp, 5 * dp, p);
        c.drawCircle(cx + 10 * dp, base - 5 * dp, 5 * dp, p);
        label(c, kn(model.cart * 1000) + " kN", cx, base - 36 * dp, 0xffffd54f);
        if (result.ok && result.worst >= 0) {
            label(c, String.format(Locale.UK, "hardest worked: member %d at %.0f%%",
                    result.worst + 1, result.maxUtil * 100), getWidth() / 2f, 18 * dp, 0xffffffff);
        }
    }

    private void drawLegend(Canvas c) {
        float y = getHeight() - 14 * dp;
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(11 * dp);
        String[] names = {"tension", "compression", "over limit"};
        int[] colours = {0xff29b6f6, 0xffff5a36, 0xffffeb3b};
        float x = 12 * dp;
        for (int i = 0; i < 3; i++) {
            line(c, x, y - 4 * dp, x + 14 * dp, y - 4 * dp, colours[i], 5 * dp);
            text.setColor(0xffcfd8dc);
            c.drawText(names[i], x + 20 * dp, y, text);
            x += 34 * dp + text.measureText(names[i]);
        }
        text.setTextAlign(Paint.Align.CENTER);
    }

    // ---------------------------------------------------------------- touch

    private double snapX(float screen) {
        return Math.round((screen - ox) / scale / model.grid) * model.grid;
    }

    private double snapY(float screen) {
        return Math.round((oy - screen) / scale / model.grid) * model.grid;
    }

    private int hitJoint(float x, float y) {
        int best = -1;
        double bd = 26 * dp;
        for (int j = 0; j < model.joints.size(); j++) {
            Model.Joint jt = model.joints.get(j);
            double d = Math.hypot(sx(jt.x) - x, sy(jt.y) - y);
            if (d < bd) {
                bd = d;
                best = j;
            }
        }
        return best;
    }

    private int hitMember(float x, float y) {
        int best = -1;
        double bd = 20 * dp;
        for (int i = 0; i < model.members.size(); i++) {
            Model.Member m = model.members.get(i);
            Model.Joint a = model.joints.get(m.a), b = model.joints.get(m.b);
            double ax = sx(a.x), ay = sy(a.y), dx = sx(b.x) - ax, dy = sy(b.y) - ay;
            double len2 = dx * dx + dy * dy;
            if (len2 < 1) continue;
            double t = Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / len2));
            double d = Math.hypot(ax + t * dx - x, ay + t * dy - y);
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        return best;
    }

    private int jointAt(double x, double y) {
        for (int j = 0; j < model.joints.size(); j++) {
            Model.Joint jt = model.joints.get(j);
            if (Math.abs(jt.x - x) < 1e-6 && Math.abs(jt.y - y) < 1e-6) return j;
        }
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = x;
                downY = lastY = y;
                dragging = false;
                pinched = false;
                movedJoint = false;
                downJoint = hitJoint(x, y);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                pinched = true;
                dragging = false;
                if (e.getPointerCount() >= 2) {
                    pinchDist = spread(e);
                    lastX = (e.getX(0) + e.getX(1)) / 2;
                    lastY = (e.getY(0) + e.getY(1)) / 2;
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (pinched) {
                    if (e.getPointerCount() >= 2) {
                        float mx = (e.getX(0) + e.getX(1)) / 2, my = (e.getY(0) + e.getY(1)) / 2;
                        float d = spread(e);
                        float k = pinchDist > 10 ? d / pinchDist : 1;
                        float ns = Math.max(8 * dp, Math.min(600 * dp, scale * k));
                        k = ns / scale;
                        ox = mx + (ox - lastX) * k;
                        oy = my + (oy - lastY) * k;
                        scale = ns;
                        pinchDist = d;
                        lastX = mx;
                        lastY = my;
                    }
                } else {
                    if (Math.hypot(x - downX, y - downY) > 10 * dp) dragging = true;
                    if (dragging) drag(x, y);
                    lastX = x;
                    lastY = y;
                }
                break;
            case MotionEvent.ACTION_UP:
                if (!pinched && mode == EDIT) {
                    if (!dragging) tap(downX, downY);
                    else if (tool == BEAM) beamDrag(x, y);
                }
                if (movedJoint) listener.changed();
                dragging = false;
                break;
            case MotionEvent.ACTION_CANCEL:
                if (movedJoint) listener.changed();
                dragging = false;
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }

    private static float spread(MotionEvent e) {
        return (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
    }

    private void drag(float x, float y) {
        if (mode == EDIT && tool == BEAM) return;
        if (mode == EDIT && tool == MOVE && downJoint >= 0) {
            double nx = snapX(x), ny = snapY(y);
            if (jointAt(nx, ny) < 0) {
                if (!movedJoint) {
                    listener.beforeEdit();
                    movedJoint = true;
                }
                Model.Joint jt = model.joints.get(downJoint);
                jt.x = nx;
                jt.y = ny;
                solve();
            }
            return;
        }
        ox += x - lastX;
        oy += y - lastY;
    }

    private boolean full() {
        if (model.joints.size() < 80 && model.members.size() < 200) return false;
        listener.message("That's the size limit (80 joints, 200 members).");
        return true;
    }

    private int jointFor(float x, float y) {
        int hit = hitJoint(x, y);
        if (hit >= 0) return hit;
        double nx = snapX(x), ny = snapY(y);
        int at = jointAt(nx, ny);
        return at >= 0 ? at : model.addJoint(nx, ny);
    }

    private void beamDrag(float x, float y) {
        if (full()) return;
        int end = hitJoint(x, y);
        if (end >= 0 && end == downJoint) return;
        if (downJoint < 0 && end < 0 && snapX(downX) == snapX(x) && snapY(downY) == snapY(y)) return;
        listener.beforeEdit();
        int a = downJoint >= 0 ? downJoint : jointFor(downX, downY);
        int b = jointFor(x, y);
        model.addMember(a, b);
        pending = -1;
        listener.changed();
    }

    private void tap(float x, float y) {
        int j = hitJoint(x, y);
        int m = j >= 0 ? -1 : hitMember(x, y);
        selected = -1;
        switch (tool) {
            case MOVE:
                if (j >= 0) listener.editJoint(j);
                else if (m >= 0) {
                    selected = m;
                    listener.editMember(m);
                }
                break;
            case BEAM:
                if (j >= 0 && (pending < 0 || j == pending)) {
                    pending = j == pending ? -1 : j;
                } else if (!full()) {
                    listener.beforeEdit();
                    int b = jointFor(x, y);
                    if (pending >= 0) model.addMember(pending, b);
                    pending = b;
                    listener.changed();
                }
                break;
            case LOAD:
                if (j >= 0) listener.editLoad(j);
                else listener.message("Tap a joint to load it.");
                break;
            case SUPPORT:
                if (j >= 0) {
                    listener.beforeEdit();
                    Model.Joint jt = model.joints.get(j);
                    jt.support = (jt.support + 1) % 4;
                    listener.changed();
                } else {
                    listener.message("Tap a joint: pin → roller → wall roller → none.");
                }
                break;
            case ERASE:
                if (j >= 0) {
                    listener.beforeEdit();
                    model.removeJoint(j);
                    pending = -1;
                    listener.changed();
                } else if (m >= 0) {
                    listener.beforeEdit();
                    model.members.remove(m);
                    listener.changed();
                }
                break;
            default:
                break;
        }
    }
}
