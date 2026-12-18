package com.dailyapps.mandalapad;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Random;

public class MandalaView extends View {
    public interface Listener {
        void onChanged();
    }

    public Doc doc = new Doc();
    public ArrayList<Stroke> redo = new ArrayList<Stroke>();
    public int color = 0xFFFF2D95;
    public boolean rainbow = false;
    public float width = 0.012f;
    public boolean glow = true;
    public int type = 0;
    public boolean guides = true;
    public Listener listener;

    private Bitmap cache;
    private Canvas cc;
    private Stroke cur;
    private float cum;
    private final Paint guide = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();

    private boolean replaying = false;
    private int rs, rp;
    private float rcum;
    private final Runnable replayTick = new Runnable() {
        @Override
        public void run() {
            if (!replaying) return;
            int total = 0;
            for (Stroke s : doc.strokes) total += s.count();
            int budget = Math.max(2, total / 160);
            while (budget > 0 && rs < doc.strokes.size()) {
                Stroke s = doc.strokes.get(rs);
                if (rp >= s.count()) {
                    rs++;
                    rp = 0;
                    rcum = 0;
                    continue;
                }
                if (rp > 0) rcum += Painter.dist(s, rp);
                float h = getWidth() / 2f;
                Painter.drawPoint(cc, h, h, h, doc, s, rp, rcum);
                rp++;
                budget--;
            }
            invalidate();
            if (rs >= doc.strokes.size()) {
                replaying = false;
            } else {
                postOnAnimation(this);
            }
        }
    };

    public MandalaView(Context ctx) {
        super(ctx);
        guide.setStrokeWidth(2f);
        guide.setStyle(Paint.Style.STROKE);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w, w);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w <= 0 || h <= 0) return;
        cache = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        cc = new Canvas(cache);
        rebuild();
    }

    public void setDoc(Doc d) {
        doc = d;
        redo.clear();
        rebuild();
        if (listener != null) listener.onChanged();
    }

    public void rebuild() {
        replaying = false;
        if (cache == null) return;
        Painter.renderAll(cc, getWidth(), doc);
        invalidate();
    }

    public void undo() {
        if (doc.strokes.isEmpty()) return;
        redo.add(doc.strokes.remove(doc.strokes.size() - 1));
        rebuild();
        if (listener != null) listener.onChanged();
    }

    public void redoStroke() {
        if (redo.isEmpty()) return;
        doc.strokes.add(redo.remove(redo.size() - 1));
        rebuild();
        if (listener != null) listener.onChanged();
    }

    public void clearAll() {
        doc.strokes.clear();
        redo.clear();
        rebuild();
        if (listener != null) listener.onChanged();
    }

    public void replay() {
        if (cache == null || doc.strokes.isEmpty()) return;
        replaying = true;
        rs = 0;
        rp = 0;
        rcum = 0;
        cc.drawColor(doc.bg);
        invalidate();
        postOnAnimation(replayTick);
    }

    public Bitmap render(int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Painter.renderAll(new Canvas(b), size, doc);
        return b;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (cache != null) canvas.drawBitmap(cache, 0, 0, null);
        if (guides) {
            float h = getWidth() / 2f;
            boolean light = ((doc.bg >> 16 & 255) + (doc.bg >> 8 & 255) + (doc.bg & 255)) > 380;
            guide.setColor(light ? 0x33000000 : 0x33FFFFFF);
            int n = doc.segments;
            int lines = doc.mirror ? n * 2 : n;
            for (int k = 0; k < lines; k++) {
                double a = (doc.mirror ? k * Math.PI / n : k * 2 * Math.PI / n) - Math.PI / 2;
                canvas.drawLine(h, h, h + (float) Math.cos(a) * h, h + (float) Math.sin(a) * h, guide);
            }
            canvas.drawCircle(h, h, h - 2f, guide);
        }
    }

    private void addPt(float nx, float ny) {
        if (cur == null) return;
        int cnt = cur.count();
        float minD = cur.type == 1 ? Math.max(0.012f, cur.width * 1.3f) : 0.004f;
        if (cnt > 0) {
            float dx = nx - cur.pts[2 * cnt - 2];
            float dy = ny - cur.pts[2 * cnt - 1];
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d < minD) return;
            cum += d;
        }
        cur.add(nx, ny);
        float h = getWidth() / 2f;
        Painter.drawPoint(cc, h, h, h, doc, cur, cur.count() - 1, cum);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (cache == null) return false;
        float h = getWidth() / 2f;
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            if (replaying) rebuild();
            getParent().requestDisallowInterceptTouchEvent(true);
            cur = new Stroke();
            cur.color = color;
            cur.rainbow = rainbow;
            cur.width = width;
            cur.glow = glow;
            cur.type = type;
            cur.hue = rnd.nextInt(360);
            cum = 0;
            redo.clear();
            doc.strokes.add(cur);
            addPt((e.getX() - h) / h, (e.getY() - h) / h);
            invalidate();
            return true;
        } else if (a == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < e.getHistorySize(); i++) {
                addPt((e.getHistoricalX(i) - h) / h, (e.getHistoricalY(i) - h) / h);
            }
            addPt((e.getX() - h) / h, (e.getY() - h) / h);
            invalidate();
            return true;
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            cur = null;
            if (listener != null) listener.onChanged();
            return true;
        }
        return true;
    }
}
