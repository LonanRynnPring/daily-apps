package com.dailyapps.hangit;

import java.util.ArrayList;
import java.util.List;

/** A wall plan: the wall, the frames and how they are arranged. Lengths in mm. */
public class Wall {
    public static final int ROW = 0, GRID = 1, STAIRS = 2, FREE = 3;
    public static final String[] MODE_NAMES = {"Row", "Grid", "Stairs", "Free"};

    public static final int ALIGN_CENTRES = 0, ALIGN_TOPS = 1, ALIGN_BOTTOMS = 2;
    public static final int ANCHOR_EYE = 0, ANCHOR_FURNITURE = 1;

    public String id = String.valueOf(System.currentTimeMillis());
    public String name = "My wall";
    public double wallW = 3000, wallH = 2500;
    public boolean inch = false;
    public int mode = ROW;
    public double gap = 60;
    public int align = ALIGN_CENTRES;
    public int cols = 3;
    public double stairRise = 150;
    public int anchor = ANCHOR_EYE;
    /** Height of the middle of the arrangement above the floor (gallery standard is about 145 cm / 57 in). */
    public double centreH = 1450;
    /** Horizontal middle of the arrangement, from the wall's left edge. */
    public double groupX = 1500;
    public boolean furniture = false;
    public double furnW = 1900, furnH = 820, furnGap = 230;
    /** Measure heights from the ceiling instead of the floor. */
    public boolean fromCeiling = false;
    /** Bit set of nails already hung (in sorted nail order). */
    public long doneMask = 0;
    public long updated = System.currentTimeMillis();

    public final List<Frame> frames = new ArrayList<>();

    private static double r(double mm) { return Math.max(1, Math.round(mm / 25.4)) * 25.4; }

    public static Wall template(int which, boolean inch) {
        Wall w = new Wall();
        w.inch = inch;
        int wood = 0xFF3B2F2A, black = 0xFF1F1F1F, oak = 0xFFB08A5B, white = 0xFFF2F0EA, gold = 0xFFB8933E;
        switch (which) {
            case 1: // classic row of three
                w.name = "Row of three";
                w.frames.add(new Frame("A", 400, 500, 80, black));
                w.frames.add(new Frame("B", 400, 500, 80, black));
                w.frames.add(new Frame("C", 400, 500, 80, black));
                w.gap = 80;
                break;
            case 2: // grid of six
                w.name = "Grid of six";
                w.mode = GRID; w.cols = 3; w.gap = 50;
                for (int i = 0; i < 6; i++) w.frames.add(new Frame(String.valueOf((char) ('A' + i)), 300, 400, 60, oak));
                break;
            case 3: // staircase
                w.name = "Up the stairs";
                w.mode = STAIRS; w.stairRise = 180; w.gap = 120; w.wallW = 4000; w.groupX = 2000;
                for (int i = 0; i < 4; i++) w.frames.add(new Frame(String.valueOf((char) ('A' + i)), 300, 400, 60, wood));
                break;
            case 4: // over the sofa
                w.name = "Over the sofa";
                w.anchor = ANCHOR_FURNITURE; w.furniture = true; w.gap = 70; w.align = ALIGN_CENTRES;
                w.frames.add(new Frame("Left", 400, 500, 70, white));
                Frame big = new Frame("Centre", 600, 800, 100, gold);
                big.hanger = Frame.TWO_RINGS; big.ringSpacing = 400;
                w.frames.add(big);
                w.frames.add(new Frame("Right", 400, 500, 70, white));
                break;
            default:
                w.name = "New wall";
                w.frames.add(new Frame("A", 500, 700, 100, wood));
                break;
        }
        if (inch) {
            // friendlier imperial numbers: snap every length to whole inches
            w.wallW = r(w.wallW); w.wallH = r(w.wallH); w.gap = r(w.gap); w.stairRise = r(w.stairRise);
            w.centreH = 57 * 25.4; w.furnW = r(w.furnW); w.furnH = r(w.furnH); w.furnGap = r(w.furnGap);
            for (Frame f : w.frames) { f.w = r(f.w); f.h = r(f.h); f.drop = r(f.drop); f.ringSpacing = r(f.ringSpacing); }
        }
        w.groupX = w.wallW / 2;
        return w;
    }
}
