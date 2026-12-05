package com.dailyapps.tunelab;

import android.content.SharedPreferences;

/** User settings, persisted in SharedPreferences. */
public final class Settings {
    public static final String[] TOL_NAMES = {"±1 cent", "±2 cents", "±3 cents", "±5 cents", "±10 cents"};
    public static final float[] TOL = {1, 2, 3, 5, 10};
    public static final String[] SENS_NAMES = {"High (quiet instruments)", "Normal", "Low (noisy room)"};
    public static final float[] SENS = {0.0025f, 0.007f, 0.02f};
    public static final String[] SMOOTH_NAMES = {"Fast", "Normal", "Smooth"};
    public static final String[] TONE_NAMES = {"Short pluck", "Long ring"};

    public float a4 = 440f;
    public int temperament = 0;
    public int root = 0;
    public int transposeIdx = 0;
    public int transpose = 0;
    public int notation = 0;
    public int tolIdx = 2;
    public int sensIdx = 1;
    public int smooth = 1;
    public int toneType = 0;
    public boolean tapTone = true;
    public boolean haptic = true;
    public boolean keepOn = true;
    public int tuning = 1;

    public float tol() { return TOL[clamp(tolIdx, TOL.length)]; }

    public float gate() { return SENS[clamp(sensIdx, SENS.length)]; }

    private static int clamp(int i, int n) { return Math.max(0, Math.min(n - 1, i)); }

    public void load(SharedPreferences p) {
        a4 = p.getFloat("a4", 440f);
        temperament = p.getInt("temperament", 0);
        root = p.getInt("root", 0);
        transposeIdx = clamp(p.getInt("transposeIdx", 0), Music.TRANSPOSE.length);
        transpose = Music.TRANSPOSE[transposeIdx];
        notation = p.getInt("notation", 0);
        tolIdx = p.getInt("tolIdx", 2);
        sensIdx = p.getInt("sensIdx", 1);
        smooth = p.getInt("smooth", 1);
        toneType = p.getInt("toneType", 0);
        tapTone = p.getBoolean("tapTone", true);
        haptic = p.getBoolean("haptic", true);
        keepOn = p.getBoolean("keepOn", true);
        tuning = clamp(p.getInt("tuning", 1), Music.TUNING_NAMES.length);
        if (temperament < 0 || temperament >= Music.TEMPERAMENTS.length) temperament = 0;
    }

    public void save(SharedPreferences p) {
        transpose = Music.TRANSPOSE[clamp(transposeIdx, Music.TRANSPOSE.length)];
        p.edit()
                .putFloat("a4", a4)
                .putInt("temperament", temperament)
                .putInt("root", root)
                .putInt("transposeIdx", transposeIdx)
                .putInt("notation", notation)
                .putInt("tolIdx", tolIdx)
                .putInt("sensIdx", sensIdx)
                .putInt("smooth", smooth)
                .putInt("toneType", toneType)
                .putBoolean("tapTone", tapTone)
                .putBoolean("haptic", haptic)
                .putBoolean("keepOn", keepOn)
                .putInt("tuning", tuning)
                .apply();
    }
}
