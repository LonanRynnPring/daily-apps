package com.dailyapps.starhop;

/** Night-vision aware colour mapping: in red mode every colour collapses to a dim red. */
final class Theme {
    private Theme() {}

    static boolean red = false;

    static int tone(int c) {
        if (!red) return c;
        int a = (c >>> 24) & 255;
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        int lum = (int) (0.35 * r + 0.5 * g + 0.15 * b);
        int rr = Math.min(255, (int) (lum * 0.9) + (lum > 0 ? 12 : 0));
        return (a << 24) | (rr << 16);
    }
}
