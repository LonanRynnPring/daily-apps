package com.dailyapps.loomdraft;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * The classic draft layout: warp colours and threading on top, tie-up in the corner,
 * treadling and weft colours on the right, drawdown below the threading.
 * End 1 is at the right, shaft 1 is at the bottom, pick 1 is at the top.
 */
public class DraftView extends View {
    public interface Listener {
        /** A gesture is about to change the draft. */
        void onBeforeEdit();

        void onEdited();
    }

    Draft draft;
    int color = 0;
    boolean drawMode = false;
    private Listener listener;
    private final Paint paint = new Paint();
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector scaler;
    private float cell;
    private float offX, offY;
    private float downX, downY, lastX, lastY;
    private boolean moved, scaled, edited;
    private int lastCol = -99, lastRow = -99;
    private final float slop;

    public DraftView(Context c) {
        super(c);
        cell = Ui.dp(c, 16);
        offX = offY = Ui.dp(c, 8);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        scaler = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                zoom(d.getScaleFactor(), d.getFocusX(), d.getFocusY());
                return true;
            }
        });
    }

    void setListener(Listener l) {
        listener = l;
    }

    void zoom(float f, float fx, float fy) {
        float next = Math.max(Ui.dp(getContext(), 6), Math.min(Ui.dp(getContext(), 44), cell * f));
        float real = next / cell;
        offX = fx - (fx - offX) * real;
        offY = fy - (fy - offY) * real;
        cell = next;
        clampOffsets();
        invalidate();
    }

    void fit() {
        if (getWidth() == 0 || draft == null) return;
        float margin = Ui.dp(getContext(), 8);
        float w = (getWidth() - 2 * margin) / (draft.ends() + draft.treadles + 2.5f);
        float h = (getHeight() - 2 * margin) / (draft.picks() + draft.shafts + 2.5f);
        cell = Math.max(Ui.dp(getContext(), 6), Math.min(Ui.dp(getContext(), 44), Math.min(w, h)));
        offX = offY = margin;
        invalidate();
    }

    private void clampOffsets() {
        if (draft == null || getWidth() == 0) return;
        float totalW = cell * (draft.ends() + draft.treadles + 2.5f);
        float totalH = cell * (draft.picks() + draft.shafts + 2.5f);
        float margin = Ui.dp(getContext(), 8);
        offX = Math.max(Math.min(margin, getWidth() - totalW - margin), Math.min(margin, offX));
        offY = Math.max(Math.min(margin, getHeight() - totalH - margin), Math.min(margin, offY));
    }

    // Grid origin positions, in cells.
    private float tieCol() {
        return draft.ends() + 0.5f;
    }

    private float weftCol() {
        return draft.ends() + draft.treadles + 1f;
    }

    private float threadRow() {
        return 1.5f;
    }

    private float drawRow() {
        return draft.shafts + 2f;
    }

    private void box(Canvas c, float col, float row, int fill) {
        float x = offX + col * cell;
        float y = offY + row * cell;
        if (x > getWidth() || y > getHeight() || x + cell < 0 || y + cell < 0) return;
        float gap = Math.max(1f, cell * 0.06f);
        paint.setColor(0xFFB9AE9A);
        c.drawRect(x, y, x + cell, y + cell, paint);
        paint.setColor(fill);
        c.drawRect(x, y, x + cell - gap, y + cell - gap, paint);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (draft == null) return;
        c.drawColor(Ui.BG);
        int ends = draft.ends();
        int picks = draft.picks();
        label.setTextSize(cell * 0.55f);
        label.setTextAlign(Paint.Align.CENTER);
        for (int e = 0; e < ends; e++) {
            float col = ends - 1 - e;
            box(c, col, 0, draft.palette[draft.warpColor[e]]);
            for (int s = 0; s < draft.shafts; s++) {
                float row = threadRow() + draft.shafts - 1 - s;
                boolean on = draft.threading[e] == s;
                box(c, col, row, on ? Ui.INK : Ui.CARD);
                if (on && cell > Ui.dp(getContext(), 13)) number(c, col, row, s + 1);
            }
        }
        for (int t = 0; t < draft.treadles; t++) {
            for (int s = 0; s < draft.shafts; s++) {
                boolean on = (draft.tieup[t] >> s & 1) != 0;
                box(c, tieCol() + t, threadRow() + draft.shafts - 1 - s, on ? Ui.ACCENT : Ui.CARD);
            }
        }
        for (int p = 0; p < picks; p++) {
            float row = drawRow() + p;
            if (offY + row * cell > getHeight()) break;
            for (int t = 0; t < draft.treadles; t++) {
                boolean on = draft.treadling[p] == t;
                box(c, tieCol() + t, row, on ? Ui.INK : Ui.CARD);
                if (on && cell > Ui.dp(getContext(), 13)) number(c, tieCol() + t, row, t + 1);
            }
            box(c, weftCol(), row, draft.palette[draft.weftColor[p]]);
            for (int e = 0; e < ends; e++) {
                int fill = draft.palette[draft.warpUp(e, p) ? draft.warpColor[e] : draft.weftColor[p]];
                box(c, ends - 1 - e, row, fill);
            }
        }
        // Guide lines every four threads.
        paint.setColor(0x66000000);
        float thick = Math.max(1f, cell * 0.07f);
        for (int e = 4; e < ends; e += 4) {
            float x = offX + (ends - e) * cell;
            c.drawRect(x - thick, offY + threadRow() * cell, x, offY + (threadRow() + draft.shafts) * cell, paint);
        }
        for (int p = 4; p < picks; p += 4) {
            float y = offY + (drawRow() + p) * cell;
            c.drawRect(offX + tieCol() * cell, y - thick, offX + (tieCol() + draft.treadles) * cell, y, paint);
        }
    }

    private void number(Canvas c, float col, float row, int n) {
        label.setColor(0xFFFFFFFF);
        c.drawText(String.valueOf(n), offX + (col + 0.47f) * cell, offY + (row + 0.66f) * cell, label);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (draft == null) return false;
        scaler.onTouchEvent(ev);
        float x = ev.getX();
        float y = ev.getY();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                downX = lastX = x;
                downY = lastY = y;
                moved = scaled = edited = false;
                lastCol = lastRow = -99;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                scaled = true;
                break;
            case MotionEvent.ACTION_MOVE:
                if (scaled || ev.getPointerCount() > 1) break;
                if (!moved && Math.hypot(x - downX, y - downY) > slop) {
                    moved = true;
                    if (drawMode) touchCell(downX, downY);
                }
                if (moved) {
                    if (drawMode) {
                        touchCell(x, y);
                    } else {
                        offX += x - lastX;
                        offY += y - lastY;
                        clampOffsets();
                        invalidate();
                    }
                }
                lastX = x;
                lastY = y;
                break;
            case MotionEvent.ACTION_UP:
                if (!moved && !scaled) touchCell(x, y);
                if (edited && listener != null) listener.onEdited();
                break;
            case MotionEvent.ACTION_CANCEL:
                if (edited && listener != null) listener.onEdited();
                break;
            default:
                break;
        }
        return true;
    }

    private void touchCell(float x, float y) {
        float cx = (x - offX) / cell;
        float cy = (y - offY) / cell;
        if (cx < 0 || cy < 0) return;
        int ends = draft.ends();
        int col = (int) cx;
        int threadIdx = (int) Math.floor(cy - threadRow());
        int pick = (int) Math.floor(cy - drawRow());
        int tread = (int) Math.floor(cx - tieCol());
        boolean inThread = cy >= threadRow() && threadIdx < draft.shafts;
        boolean inPick = cy >= drawRow() && pick < draft.picks();
        boolean inEnds = col < ends;
        boolean inTreadles = cx >= tieCol() && tread < draft.treadles;
        boolean onWeft = cx >= weftCol() && cx < weftCol() + 1;
        int key = onWeft ? 1000 : (inTreadles ? 500 + tread : col);
        int keyRow = (int) Math.floor(cy * 2);
        if (cy >= drawRow()) keyRow = 100 + pick;
        else if (cy >= threadRow()) keyRow = 50 + threadIdx;
        if (key == lastCol && keyRow == lastRow) return;

        int what;
        if (cy < 1 && inEnds) what = 0;
        else if (inThread && inEnds) what = 1;
        else if (inThread && inTreadles) what = 2;
        else if (inPick && inTreadles) what = 3;
        else if (inPick && onWeft) what = 4;
        else return;

        lastCol = key;
        lastRow = keyRow;
        if (!edited && listener != null) listener.onBeforeEdit();
        edited = true;
        int end = ends - 1 - col;
        int shaft = draft.shafts - 1 - threadIdx;
        if (what == 0) draft.warpColor[end] = color;
        else if (what == 1) draft.threading[end] = shaft;
        else if (what == 2) draft.tieup[tread] ^= 1 << shaft;
        else if (what == 3) draft.treadling[pick] = tread;
        else draft.weftColor[pick] = color;
        invalidate();
    }
}
