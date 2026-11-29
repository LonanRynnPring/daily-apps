package com.dailyapps.hangit;

/** One picture frame. Lengths in mm. */
public class Frame {
    public static final int WIRE = 0;     // wire, sawtooth or single hook: one nail at the centre
    public static final int TWO_RINGS = 1; // two D-rings: two nails side by side

    public String label = "Frame";
    public double w = 400, h = 500;
    public int hanger = WIRE;
    /** From the top edge of the frame down to the hanging point (wire pulled taut, or ring tops). */
    public double drop = 80;
    /** Distance between the two D-rings (only for TWO_RINGS). */
    public double ringSpacing = 250;
    public int color = 0xFF3B2F2A;
    /** Position used by the Free layout: left edge from the wall's left, top edge above the floor. */
    public double x = 0, top = 0;

    public Frame() {}

    public Frame(String label, double w, double h, double drop, int color) {
        this.label = label;
        this.w = w;
        this.h = h;
        this.drop = drop;
        this.color = color;
        this.ringSpacing = Math.max(50, w * 0.6);
    }

    public Frame copy() {
        Frame f = new Frame();
        f.label = label; f.w = w; f.h = h; f.hanger = hanger; f.drop = drop;
        f.ringSpacing = ringSpacing; f.color = color; f.x = x; f.top = top;
        return f;
    }
}
