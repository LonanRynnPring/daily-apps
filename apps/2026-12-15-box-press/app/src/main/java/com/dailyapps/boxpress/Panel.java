package com.dailyapps.boxpress;

/** One flat face of a template. It may hinge on a parent face along a fold line. */
public class Panel {
    /** Outline as x,y pairs in millimetres on the flat sheet. */
    public final float[] pts;
    public Panel parent;
    public float ax, ay, bx, by;
    /** Fold angle in radians once fully folded. */
    public float angle;
    /** Folding happens in stages so flaps move in a sensible order. */
    public int stage;
    /** Tabs and flaps end up hidden behind another face. */
    public boolean flap;
    public boolean label;
    public float labelTurn;

    public Panel(float... pts) {
        this.pts = pts;
    }

    public float cx() {
        float s = 0;
        for (int i = 0; i < pts.length; i += 2) s += pts[i];
        return s / (pts.length / 2);
    }

    public float cy() {
        float s = 0;
        for (int i = 1; i < pts.length; i += 2) s += pts[i];
        return s / (pts.length / 2);
    }

    /**
     * Attaches this face to a parent. The axis direction is chosen so that the face always
     * folds away from the printed side, which keeps the printing on the outside.
     */
    public Panel hinge(Panel p, float x1, float y1, float x2, float y2, float degrees, int stage) {
        parent = p;
        float cross = (x2 - x1) * (cy() - y1) - (y2 - y1) * (cx() - x1);
        if (cross >= 0) {
            ax = x1;
            ay = y1;
            bx = x2;
            by = y2;
        } else {
            ax = x2;
            ay = y2;
            bx = x1;
            by = y1;
        }
        angle = (float) -Math.toRadians(degrees);
        this.stage = stage;
        return this;
    }
}
