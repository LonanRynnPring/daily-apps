package com.dailyapps.photowall;

import java.util.ArrayList;
import java.util.List;

/** A saved gallery wall. Lengths in mm. */
public class Wall {
    public static final int BG_PAINT = 0, BG_PATTERN = 1, BG_BRICK = 2, BG_WOOD = 3, BG_PHOTO = 4;
    public static final String[] BG_NAMES = {"Paint", "Wallpaper", "Brick", "Wood", "My photo"};
    public static final String[] PATTERN_NAMES = {"Stripes", "Dots", "Check", "Diamonds"};
    public static final int FLOOR_WOOD = 0, FLOOR_CARPET = 1, FLOOR_TILE = 2, FLOOR_NONE = 3;
    public static final String[] FLOOR_NAMES = {"Wood", "Carpet", "Tiles", "None"};
    public static final int FURN_NONE = 0, FURN_SOFA = 1, FURN_SIDEBOARD = 2, FURN_CHAIR = 3, FURN_BED = 4;
    public static final String[] FURN_NAMES = {"None", "Sofa", "Sideboard", "Armchair & lamp", "Bed"};

    public String id = String.valueOf(System.currentTimeMillis());
    public String name = "My wall";
    public double wallW = 3200, wallH = 2600;
    public int bg = BG_PAINT;
    public int color = 0xFFD9D4C7;
    public int pattern = 0;
    public String bgPhoto = "";
    public int floor = FLOOR_WOOD;
    public int furniture = FURN_SOFA;
    public boolean lights = false;
    public boolean inch = false;
    public long updated = System.currentTimeMillis();
    public final List<Item> items = new ArrayList<>();

    /** Height of the top of the furniture, used to place the group above it. */
    public double furnitureTop() {
        switch (furniture) {
            case FURN_SOFA: return 850;
            case FURN_SIDEBOARD: return 800;
            case FURN_BED: return 1100;
            default: return 0;
        }
    }

    public boolean showRoom() {
        return bg != BG_PHOTO;
    }
}
