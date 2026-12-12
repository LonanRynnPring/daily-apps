package com.dailyapps.loomdraft;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/** Simulated cloth: one repeat is rendered to a bitmap and tiled across the view. */
public class ClothView extends View {
    private Bitmap tile;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private float scale = 1f;

    public ClothView(Context c) {
        super(c);
    }

    void show(Draft d, boolean back, float zoom) {
        tile = render(d, back, 24);
        scale = zoom * Ui.dp(getContext(), 8) / 24f;
        invalidate();
    }

    static int shade(int c, float f) {
        return Color.rgb(Draft.clamp((int) (Color.red(c) * f), 0, 255),
                Draft.clamp((int) (Color.green(c) * f), 0, 255),
                Draft.clamp((int) (Color.blue(c) * f), 0, 255));
    }

    /** Render one full repeat. The back view is mirrored, as if the cloth were turned over. */
    static Bitmap render(Draft d, boolean back, int px) {
        int ends = d.ends();
        int picks = d.picks();
        Bitmap b = Bitmap.createBitmap(ends * px, picks * px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int col = 0; col < ends; col++) {
            // End 1 is at the right on the face.
            int e = back ? col : ends - 1 - col;
            for (int row = 0; row < picks; row++) {
                boolean warp = d.warpUp(e, row) != back;
                int base = d.palette[warp ? d.warpColor[e] : d.weftColor[row]];
                int under = d.palette[warp ? d.weftColor[row] : d.warpColor[e]];
                float x = col * px;
                float y = row * px;
                p.setShader(null);
                p.setColor(shade(under, 0.55f));
                c.drawRect(x, y, x + px, y + px, p);
                float in = px * 0.08f;
                int edge = shade(base, 0.68f);
                if (warp) {
                    p.setShader(new LinearGradient(x + in, 0, x + px - in, 0,
                            new int[]{edge, base, edge}, null, Shader.TileMode.CLAMP));
                    c.drawRect(x + in, y, x + px - in, y + px, p);
                } else {
                    p.setShader(new LinearGradient(0, y + in, 0, y + px - in,
                            new int[]{edge, base, edge}, null, Shader.TileMode.CLAMP));
                    c.drawRect(x, y + in, x + px, y + px - in, p);
                }
            }
        }
        return b;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (tile == null) return;
        BitmapShader s = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        s.setLocalMatrix(m);
        paint.setShader(s);
        c.drawRect(0, 0, getWidth(), getHeight(), paint);
    }
}
