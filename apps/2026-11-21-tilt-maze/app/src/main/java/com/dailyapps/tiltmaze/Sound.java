package com.dailyapps.tiltmaze;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.Random;

/** Sound effects made from sine waves and noise, so no audio files are needed. */
public class Sound {
    private static final int RATE = 22050;

    private AudioTrack bump, gem, key, fall, portal, boost, win, roll;
    private boolean on = true;
    private boolean rolling;

    public Sound() {
        try {
            bump = make(tone(150, 90, 0.07f, 0.6f, 0.25f));
            gem = make(join(tone(988, 988, 0.06f, 0.35f, 0f), tone(1319, 1319, 0.16f, 0.35f, 0f)));
            key = make(join(tone(523, 523, 0.08f, 0.35f, 0f), tone(784, 784, 0.08f, 0.35f, 0f),
                    tone(1047, 1047, 0.2f, 0.35f, 0f)));
            fall = make(tone(520, 70, 0.45f, 0.45f, 0.05f));
            portal = make(tone(300, 1200, 0.22f, 0.3f, 0f));
            boost = make(tone(220, 700, 0.18f, 0.3f, 0.3f));
            win = make(join(tone(523, 523, 0.1f, 0.4f, 0f), tone(659, 659, 0.1f, 0.4f, 0f),
                    tone(784, 784, 0.1f, 0.4f, 0f), tone(1047, 1047, 0.35f, 0.4f, 0f)));
            short[] rumble = new short[RATE];
            Random r = new Random(1);
            float low = 0;
            for (int i = 0; i < rumble.length; i++) {
                low += (r.nextFloat() * 2 - 1 - low) * 0.07f;
                rumble[i] = (short) (low * 20000);
            }
            roll = make(rumble);
            if (roll != null) {
                roll.setLoopPoints(0, rumble.length, -1);
            }
        } catch (RuntimeException e) {
            on = false;
        }
    }

    private static short[] tone(float from, float to, float seconds, float volume, float noise) {
        short[] out = new short[(int) (RATE * seconds)];
        Random r = new Random(7);
        double phase = 0;
        for (int i = 0; i < out.length; i++) {
            float t = i / (float) out.length;
            phase += 2 * Math.PI * (from + (to - from) * t) / RATE;
            float env = Math.min(1f, i / 60f) * (1f - t) * (1f - t * 0.3f);
            float v = (float) Math.sin(phase) * (1f - noise) + (r.nextFloat() * 2 - 1) * noise;
            out[i] = (short) (v * env * volume * 32000);
        }
        return out;
    }

    private static short[] join(short[]... parts) {
        int n = 0;
        for (short[] part : parts) {
            n += part.length;
        }
        short[] out = new short[n];
        int at = 0;
        for (short[] part : parts) {
            System.arraycopy(part, 0, out, at, part.length);
            at += part.length;
        }
        return out;
    }

    private static AudioTrack make(short[] data) {
        AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(data.length * 2)
                .build();
        t.write(data, 0, data.length);
        return t;
    }

    public void setOn(boolean value) {
        on = value;
        if (!on) {
            quiet();
        }
    }

    public void event(int type, float strength) {
        if (!on) {
            return;
        }
        AudioTrack t = type == Game.BUMP ? bump : type == Game.GEM ? gem : type == Game.KEY ? key
                : type == Game.FALL ? fall : type == Game.PORTAL ? portal
                : type == Game.BOOST ? boost : win;
        if (t == null) {
            return;
        }
        try {
            t.stop();
            t.reloadStaticData();
            t.setVolume(type == Game.BUMP ? strength : 1f);
            t.play();
        } catch (IllegalStateException ignored) {
            // A sound that will not play is not worth stopping the game for.
        }
    }

    /** Rumble that follows the ball's speed (0 to 1). */
    public void roll(float speed) {
        if (!on || roll == null || speed < 0.03f) {
            quiet();
            return;
        }
        try {
            roll.setVolume(Math.min(1f, speed) * 0.5f);
            if (!rolling) {
                roll.play();
                rolling = true;
            }
        } catch (IllegalStateException ignored) {
            rolling = false;
        }
    }

    public void quiet() {
        if (rolling && roll != null) {
            try {
                roll.pause();
            } catch (IllegalStateException ignored) {
                // Already stopped.
            }
            rolling = false;
        }
    }

    public void release() {
        for (AudioTrack t : new AudioTrack[] {bump, gem, key, fall, portal, boost, win, roll}) {
            if (t != null) {
                t.release();
            }
        }
        bump = gem = key = fall = portal = boost = win = roll = null;
        rolling = false;
    }
}
