package com.dailyapps.spectropaint;

import java.util.Random;

/** Starter pictures. */
final class Presets {
    static final String[] NAMES = {"Pentatonic arpeggio", "Siren", "Birdsong", "Rain", "Cathedral chords"};

    private Presets() {
    }

    private static void dot(byte[] g, int c, int r, int v) {
        if (c < 0 || c >= Grid.COLS || r < 0 || r >= Grid.ROWS) return;
        v = Math.max(1, Math.min(255, v));
        int i = r * Grid.COLS + c;
        if ((g[i] & 0xFF) < v) g[i] = (byte) v;
    }

    static byte[] make(int which) {
        byte[] g = new byte[Grid.ROWS * Grid.COLS];
        switch (which) {
            case 0: {
                int[] off = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21, 24, 21, 19, 16, 14, 12, 9, 7, 4, 2};
                for (int k = 0; k < off.length; k++) {
                    int row = 15 + off[k];
                    for (int c = 0; c < 4; c++) {
                        dot(g, k * 4 + c, row, 235 - 22 * c);
                        if (k % 2 == 0) dot(g, k * 4 + c, row + 12, 95 - 15 * c);
                    }
                }
                for (int b = 0; b < 4; b++) {
                    for (int c = 0; c < 18; c++) dot(g, b * 20 + c, 3, 170 - c * 4);
                }
                break;
            }
            case 1: {
                for (int c = 0; c < Grid.COLS; c++) {
                    int r = 34 + (int) Math.round(16 * Math.sin(c * 2 * Math.PI / 48));
                    dot(g, c, r, 240);
                    dot(g, c, r + 1, 200);
                    dot(g, c, r + 12, 110);
                    dot(g, c, r + 19, 70);
                }
                break;
            }
            case 2: {
                int[] starts = {4, 22, 34, 58, 70};
                for (int k = 0; k < starts.length; k++) {
                    int base = 44 + (k % 2) * 9;
                    for (int t = 0; t < 10; t++) {
                        int r = base + (int) Math.round(11 * Math.sin(Math.PI * t / 9.0));
                        dot(g, starts[k] + t, r, 225);
                        dot(g, starts[k] + t, r + 1, 160);
                        dot(g, starts[k] + t, r + 12, 85);
                    }
                }
                break;
            }
            case 3: {
                Random rnd = new Random(7);
                for (int i = 0; i < 95; i++) {
                    int c = rnd.nextInt(Grid.COLS - 2);
                    int r = 14 + rnd.nextInt(56);
                    int v = 110 + rnd.nextInt(130);
                    dot(g, c, r, v);
                    dot(g, c + 1, r, v / 2);
                }
                break;
            }
            default: {
                int[][] chords = {{3, 7, 10, 15}, {8, 12, 15, 20}, {10, 14, 17, 22}, {3, 10, 15, 19, 22}};
                for (int k = 0; k < chords.length; k++) {
                    for (int n = 0; n < chords[k].length; n++) {
                        for (int c = 0; c < 23; c++) {
                            dot(g, k * 24 + c, chords[k][n], 205 - n * 25 - (c > 16 ? (c - 16) * 8 : 0));
                        }
                    }
                }
                break;
            }
        }
        return g;
    }
}
