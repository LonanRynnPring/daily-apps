package com.dailyapps.hangit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;

import java.util.Locale;

/**
 * Bubble level. Flat on a surface it shows a round bubble; stood on an edge
 * (for example on top of a frame) it shows a tube level, upright or sideways.
 */
public class LevelView extends View implements SensorEventListener {
    public static final int FLAT = 0, PORTRAIT = 1, LANDSCAPE = 2;
    private static final double LEVEL_DEG = 0.2;

    private final SensorManager sm;
    private final Sensor acc;
    private final Store store;
    private final float dp;
    private float ax, ay, az;
    private boolean have = false;
    private boolean wasLevel = false;
    private int mode = FLAT;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();

    public LevelView(Context c, Store store) {
        super(c);
        this.store = store;
        dp = c.getResources().getDisplayMetrics().density;
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        acc = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        t.setTextAlign(Paint.Align.CENTER);
    }

    public boolean hasSensor() { return acc != null; }

    public void start() {
        if (acc != null) sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME);
    }

    public void stop() {
        if (sm != null) sm.unregisterListener(this);
    }

    /** Treat the current reading as level for the current orientation. */
    public void calibrate() {
        if (!have) return;
        double g = Math.max(0.1, Math.sqrt(ax * ax + ay * ay + az * az));
        if (mode == FLAT) {
            store.putFloat("calFx", (float) (ax / g));
            store.putFloat("calFy", (float) (ay / g));
        } else if (mode == PORTRAIT) {
            store.putFloat("calP", (float) (ax / g));
        } else {
            store.putFloat("calL", (float) (ay / g));
        }
        invalidate();
    }

    public void resetCalibration() {
        store.putFloat("calFx", 0); store.putFloat("calFy", 0); store.putFloat("calP", 0); store.putFloat("calL", 0);
        invalidate();
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        float a = have ? 0.12f : 1f;
        ax += (e.values[0] - ax) * a;
        ay += (e.values[1] - ay) * a;
        az += (e.values[2] - az) * a;
        have = true;
        invalidate();
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        c.drawColor(0xFF1E2A26);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (acc == null) {
            t.setColor(0xFFFFFFFF);
            t.setTextSize(18 * dp);
            c.drawText("This phone has no motion sensor.", w / 2f, h / 2f, t);
            return;
        }
        if (!have) return;

        double g = Math.max(0.1, Math.sqrt(ax * ax + ay * ay + az * az));
        double nx = ax / g, ny = ay / g, nz = az / g;
        if (Math.abs(nz) > 0.8) mode = FLAT;
        else if (Math.abs(ny) >= Math.abs(nx)) mode = PORTRAIT;
        else mode = LANDSCAPE;

        double deg;
        float bx = 0, by = 0; // bubble offset in -1..1 (moves toward the high side)
        String hint;
        if (mode == FLAT) {
            double cx = nx - store.getFloat("calFx", 0), cy = ny - store.getFloat("calFy", 0);
            deg = Math.toDegrees(Math.asin(Math.min(1, Math.sqrt(cx * cx + cy * cy))));
            bx = (float) clamp(cx / 0.17);
            by = (float) clamp(-cy / 0.17);
            hint = "Flat surface";
        } else if (mode == PORTRAIT) {
            double cx = nx - store.getFloat("calP", 0);
            deg = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, cx))));
            bx = (float) clamp(cx / 0.09);
            hint = Math.abs(deg) < LEVEL_DEG ? "Edge level" : (deg > 0 ? "Right side is high" : "Left side is high");
            deg = Math.abs(deg);
        } else {
            double cy = ny - store.getFloat("calL", 0);
            deg = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, cy))));
            by = (float) clamp(-cy / 0.09);
            hint = Math.abs(deg) < LEVEL_DEG ? "Edge level" : (deg > 0 ? "Top end is high" : "Bottom end is high");
            deg = Math.abs(deg);
        }
        boolean level = deg < LEVEL_DEG;
        if (level && !wasLevel) buzz();
        wasLevel = level;

        int good = 0xFF5FD38D, warn = 0xFFF2C14E, bad = 0xFFFF7A6B;
        int col = level ? good : (deg < 1.0 ? warn : bad);
        float cxp = w / 2f, cyp = h * 0.46f;

        if (mode == FLAT) {
            float R = Math.min(w, h) * 0.36f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF2C3C36);
            c.drawCircle(cxp, cyp, R, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * dp);
            p.setColor(0x55FFFFFF);
            c.drawCircle(cxp, cyp, R * 0.18f, p);
            c.drawCircle(cxp, cyp, R * 0.55f, p);
            c.drawLine(cxp - R, cyp, cxp + R, cyp, p);
            c.drawLine(cxp, cyp - R, cxp, cyp + R, p);
            float br = R * 0.15f;
            float mag = (float) Math.hypot(bx, by);
            if (mag > 1) { bx /= mag; by /= mag; }
            drawBubble(c, cxp + bx * (R - br), cyp + by * (R - br), br, col);
        } else {
            boolean horiz = mode == PORTRAIT;
            float L = (horiz ? w : h * 0.62f) * 0.84f, T = 54 * dp;
            if (horiz) rf.set(cxp - L / 2, cyp - T / 2, cxp + L / 2, cyp + T / 2);
            else rf.set(cxp - T / 2, cyp - L / 2, cxp + T / 2, cyp + L / 2);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(rf.left, rf.top, horiz ? rf.left : rf.right, horiz ? rf.bottom : rf.top,
                    0xFF3E5A3A, 0xFF2A3E28, Shader.TileMode.CLAMP));
            c.drawRoundRect(rf, T / 2, T / 2, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * dp);
            p.setColor(0x88FFFFFF);
            float gap = T * 0.75f;
            if (horiz) {
                c.drawLine(cxp - gap, rf.top + 6 * dp, cxp - gap, rf.bottom - 6 * dp, p);
                c.drawLine(cxp + gap, rf.top + 6 * dp, cxp + gap, rf.bottom - 6 * dp, p);
            } else {
                c.drawLine(rf.left + 6 * dp, cyp - gap, rf.right - 6 * dp, cyp - gap, p);
                c.drawLine(rf.left + 6 * dp, cyp + gap, rf.right - 6 * dp, cyp + gap, p);
            }
            float br = T * 0.36f;
            float travel = L / 2 - br - 6 * dp;
            drawBubble(c, cxp + bx * travel, cyp + by * travel, br, col);
        }

        // readout
        t.setColor(col);
        t.setTextSize(64 * dp);
        float ry = h * 0.84f;
        c.drawText(String.format(Locale.US, "%.1f°", deg), w / 2f, ry, t);
        t.setTextSize(17 * dp);
        t.setColor(0xFFE8EFEA);
        c.drawText(hint, w / 2f, ry + 30 * dp, t);
        t.setTextSize(13 * dp);
        t.setColor(0x99E8EFEA);
        String m = mode == FLAT ? "Lay it on a shelf or table, or stand it on the top of a frame"
                : "Stand the phone's edge on the top of the frame";
        c.drawText(m, w / 2f, h * 0.08f, t);
    }

    private void drawBubble(Canvas c, float x, float y, float r, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawCircle(x, y, r, p);
        p.setColor(0x66FFFFFF);
        c.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.35f, p);
    }

    private static double clamp(double v) { return Math.max(-1, Math.min(1, v)); }

    @SuppressWarnings("deprecation")
    private void buzz() {
        try {
            Vibrator v = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null) return;
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE));
            else v.vibrate(25);
        } catch (Exception ignored) {
        }
    }
}
