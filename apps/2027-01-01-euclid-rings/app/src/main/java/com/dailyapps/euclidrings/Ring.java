package com.dailyapps.euclidrings;

class Ring {
    int steps = 8;
    int note = 60;
    int wave = 0;
    boolean mute = false;
    boolean[] pat = new boolean[32];

    static Ring euclid(int steps, int pulses, int note, int wave) {
        Ring r = new Ring();
        r.note = note;
        r.wave = wave;
        r.steps = steps;
        r.fill(pulses);
        return r;
    }

    static Ring fromString(String s, int note, int wave) {
        Ring r = new Ring();
        r.note = note;
        r.wave = wave;
        r.steps = Math.max(2, Math.min(32, s.length()));
        for (int i = 0; i < r.steps && i < s.length(); i++) r.pat[i] = s.charAt(i) == 'x';
        return r;
    }

    void fill(int pulses) {
        if (pulses < 0) pulses = 0;
        if (pulses > steps) pulses = steps;
        for (int i = 0; i < 32; i++) pat[i] = false;
        for (int i = 0; i < steps; i++) pat[i] = ((long) i * pulses) % steps < pulses;
    }

    void setSteps(int n) {
        int c = count();
        steps = Math.max(2, Math.min(32, n));
        fill(Math.min(c, steps));
    }

    int count() {
        int c = 0;
        for (int i = 0; i < steps; i++) if (pat[i]) c++;
        return c;
    }

    void rotate(int d) {
        boolean[] nb = new boolean[32];
        for (int i = 0; i < steps; i++) nb[(((i + d) % steps) + steps) % steps] = pat[i];
        pat = nb;
    }

    String patString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < steps; i++) sb.append(pat[i] ? 'x' : '.');
        return sb.toString();
    }

    Ring copy() {
        Ring r = new Ring();
        r.steps = steps;
        r.note = note;
        r.wave = wave;
        r.mute = mute;
        r.pat = pat.clone();
        return r;
    }
}
