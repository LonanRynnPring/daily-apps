package com.dailyapps.drumscribe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.util.List;

/** Small custom views: live level meter, timing scatter plot and template fingerprint. */
public final class Views {
    private Views() {}

    /** Scrolling peak envelope of the live recording with beat markers. */
    public static class LevelView extends View {
        public Recorder rec;
        public double beatSamples = 0;   // > 0 shows beat lines
        public int countInEnd = 0;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float dp;

        public LevelView(Context c) {
            super(c);
            dp = c.getResources().getDisplayMetrics().density;
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            c.drawColor(0xFF1C1F26);
            p.setColor(0xFF2F3440);
            c.drawLine(0, h / 2f, w, h / 2f, p);
            if (rec == null) return;
            int n = rec.envCount;
            int visible = (int) (6.0 * Recorder.SR / Recorder.ENV_BLOCK);
            int start = Math.max(0, n - visible);
            float bw = w / (float) visible;
            if (beatSamples > 0) {
                long s0 = (long) start * Recorder.ENV_BLOCK;
                long s1 = (long) n * Recorder.ENV_BLOCK;
                double k0 = Math.ceil((s0 - countInEnd) / beatSamples);
                for (double k = k0; countInEnd + k * beatSamples < s1 + 1; k++) {
                    double s = countInEnd + k * beatSamples;
                    float x = (float) ((s / Recorder.ENV_BLOCK - start) * bw);
                    long kk = (long) k;
                    boolean bar = ((kk % 4) + 4) % 4 == 0;
                    p.setColor(k < 0 ? 0x55FFE066 : (bar ? 0x88FFFFFF : 0x33FFFFFF));
                    p.setStrokeWidth(bar ? 2 * dp : 1 * dp);
                    c.drawLine(x, 0, x, h, p);
                }
                p.setStrokeWidth(1);
            }
            for (int i = start; i < n; i++) {
                float v = rec.env[i];
                float hh = Math.max(1, (float) Math.sqrt(v) * h * 0.48f);
                float x = (i - start) * bw;
                p.setColor(v > 0.97f ? 0xFFFF5A5F : (v > 0.6f ? 0xFFFFB347 : 0xFF4FD1C5));
                c.drawRect(x, h / 2f - hh, x + Math.max(1, bw), h / 2f + hh, p);
            }
            if (rec.isRunning()) postInvalidateOnAnimation();
        }
    }

    /** Scatter of every hit's distance from the grid over time, one colour per drum. */
    public static class TimingView extends View {
        private List<Transcriber.Hit> hits;
        private int firstSample, lastSample;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float dp;

        public TimingView(Context c) {
            super(c);
            dp = c.getResources().getDisplayMetrics().density;
        }

        public void setHits(List<Transcriber.Hit> h) {
            hits = h;
            firstSample = Integer.MAX_VALUE;
            lastSample = 0;
            if (h != null) for (Transcriber.Hit x : h) {
                firstSample = Math.min(firstSample, x.sample);
                lastSample = Math.max(lastSample, x.sample);
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            c.drawColor(0xFF1C1F26);
            float range = 60f;
            float mid = h / 2f;
            p.setTextSize(10 * dp);
            for (int ms = -60; ms <= 60; ms += 20) {
                float y = mid - ms / range * (h / 2f - 6 * dp);
                p.setColor(ms == 0 ? 0x99FFFFFF : 0x22FFFFFF);
                c.drawLine(28 * dp, y, w, y, p);
                p.setColor(0xFF6B7380);
                c.drawText((ms > 0 ? "+" : "") + ms, 2 * dp, y + 3 * dp, p);
            }
            p.setColor(0xFF8A93A0);
            c.drawText("late", w - 30 * dp, 12 * dp, p);
            c.drawText("early", w - 34 * dp, h - 4 * dp, p);
            if (hits == null || hits.isEmpty()) return;
            float span = Math.max(1, lastSample - firstSample);
            for (Transcriber.Hit x : hits) {
                float px = 32 * dp + (x.sample - firstSample) / span * (w - 40 * dp);
                float d = Math.max(-range, Math.min(range, x.devMs));
                float py = mid - d / range * (h / 2f - 6 * dp);
                p.setColor(Project.COLORS[x.piece]);
                c.drawCircle(px, py, 2.6f * dp, p);
            }
        }
    }

    /** Bar chart of a template's attack spectrum (low to high) and its decay part. */
    public static class TemplateView extends View {
        private float[] t;
        private int color = Color.WHITE;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path path = new Path();

        public TemplateView(Context c) {
            super(c);
        }

        public void set(float[] tmpl, int col) {
            t = tmpl;
            color = col;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            r.set(0, 0, w, h);
            p.setColor(0xFF1C1F26);
            c.drawRoundRect(r, 6, 6, p);
            if (t == null) return;
            float max = 1e-6f;
            for (float v : t) max = Math.max(max, v);
            int n = t.length;
            float bw = w / (float) (n + 2);
            for (int i = 0; i < n; i++) {
                float x = (i + (i >= Analyzer.BANDS ? 2 : 0)) * bw;
                float hh = t[i] / max * (h - 4);
                p.setColor(i >= Analyzer.BANDS ? (color & 0x00FFFFFF) | 0x77000000 : color);
                c.drawRect(x + 1, h - 2 - hh, x + bw - 1, h - 2, p);
            }
        }
    }
}
