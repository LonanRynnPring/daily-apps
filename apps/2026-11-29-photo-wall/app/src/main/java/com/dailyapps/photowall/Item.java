package com.dailyapps.photowall;

/** One framed picture on the wall. Lengths in mm; y is height above the floor. */
public class Item {
    public String photo = "";   // file name in the app's photo folder, "" = empty frame
    public double x = 1500, y = 1450; // centre of the frame
    public double w = 400, h = 500;   // outside size
    public int style = 1;
    public double mat = 50;           // mat border width, 0 = none
    public int matColor = 0xFFFAF8F3;
    public double zoom = 1;           // photo zoom inside the opening (>= 1)
    public double px = 0, py = 0;     // photo pan, -1..1
    public int rot = 0;               // photo quarter turns
    public int filter = 0;

    public Item() {}

    public Item(double w, double h, int style, double mat) {
        this.w = w; this.h = h; this.style = style; this.mat = mat;
    }

    public Item copy() {
        Item i = new Item();
        i.photo = photo; i.x = x; i.y = y; i.w = w; i.h = h; i.style = style; i.mat = mat; i.matColor = matColor;
        i.zoom = zoom; i.px = px; i.py = py; i.rot = rot; i.filter = filter;
        return i;
    }

    public double left() { return x - w / 2; }
    public double right() { return x + w / 2; }
    public double top() { return y + h / 2; }
    public double bottom() { return y - h / 2; }
}
