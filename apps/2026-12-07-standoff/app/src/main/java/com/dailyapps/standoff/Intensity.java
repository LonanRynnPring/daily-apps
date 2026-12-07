package com.dailyapps.standoff;

import java.util.ArrayList;
import java.util.Random;

/** The "heat" curve (0..1) shared by the buzzer, the vibration motor and the visuals. */
final class Intensity {
    static final float[] DURATIONS = {90f, 45f, 20f};

    final float dur;
    final boolean mind;
    private final ArrayList<float[]> events = new ArrayList<>(); // {start, len, kind(1 surge,-1 lull)}

    Intensity(int speed, boolean mind, long seed) {
        this.dur = DURATIONS[Math.max(0, Math.min(2, speed))];
        this.mind = mind;
        if (mind) {
            Random r = new Random(seed);
            float t = 0.12f * dur + r.nextFloat() * 4f;
            while (t < dur * 2f + 60f) {
                boolean surge = r.nextBoolean();
                events.add(new float[]{t, surge ? 0.8f : 2.2f, surge ? 1f : -1f});
                t += 5f + r.nextFloat() * 6f;
            }
        }
    }

    float base(float t) {
        float x = Math.max(0f, Math.min(1f, t / dur));
        return 0.1f + 0.9f * (float) Math.pow(x, 1.3);
    }

    float at(float t) {
        float v = base(t);
        for (int i = 0; i < events.size(); i++) {
            float[] e = events.get(i);
            float u = (t - e[0]) / e[1];
            if (u >= 0f && u <= 1f) {
                float bump = (float) Math.sin(Math.PI * u);
                v += (e[2] > 0 ? 0.4f : -0.5f) * bump;
            }
        }
        return Math.max(0.05f, Math.min(1f, v));
    }
}
