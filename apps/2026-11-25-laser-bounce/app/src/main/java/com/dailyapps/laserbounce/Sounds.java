package com.dailyapps.laserbounce;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** Tiny synthesized sound effects (no audio files needed). */
public class Sounds {
    public static final int PLACE = 0, REMOVE = 1, TARGET = 2, MINE = 3, WIN = 4, DENY = 5;
    private static final int RATE = 22050;

    private final AudioTrack[] tracks = new AudioTrack[6];
    private final AudioTrack[] chimes = new AudioTrack[6];
    public boolean enabled = true;

    public Sounds() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    tracks[PLACE] = make(tone(new float[]{1320f}, 0.06f, 0.35f, 0));
                    tracks[REMOVE] = make(tone(new float[]{660f}, 0.06f, 0.3f, 0));
                    tracks[MINE] = make(tone(new float[]{110f, 82f}, 0.35f, 0.45f, 1));
                    tracks[DENY] = make(tone(new float[]{220f}, 0.09f, 0.3f, 1));
                    tracks[WIN] = make(tone(new float[]{784f, 988f, 1175f, 1568f}, 0.5f, 0.35f, 0));
                    float[] scale = {880f, 988f, 1109f, 1319f, 1480f, 1760f};
                    for (int i = 0; i < chimes.length; i++)
                        chimes[i] = make(tone(new float[]{scale[i]}, 0.22f, 0.3f, 2));
                } catch (Throwable ignored) {
                }
            }
        }).start();
    }

    /** Notes play one after another across the length; style 0 = sine blip, 1 = buzzy square, 2 = bell. */
    private static short[] tone(float[] notes, float seconds, float vol, int style) {
        int len = (int) (RATE * seconds);
        short[] out = new short[len];
        int per = Math.max(1, len / notes.length);
        double phase = 0;
        for (int i = 0; i < len; i++) {
            int ni = Math.min(notes.length - 1, i / per);
            double f = notes[ni];
            phase += 2 * Math.PI * f / RATE;
            int local = i - ni * per;
            double env = Math.min(1.0, local / (RATE * 0.004));
            double decay = Math.exp(-local / (double) (style == 2 ? RATE * 0.09 : per * 0.45 + 1));
            double s;
            if (style == 1) s = Math.sin(phase) > 0 ? 0.6 : -0.6;
            else if (style == 2) s = Math.sin(phase) * 0.8 + Math.sin(phase * 2.01) * 0.2;
            else s = Math.sin(phase);
            double tail = Math.min(1.0, (len - i) / (RATE * 0.01));
            out[i] = (short) (s * env * decay * tail * vol * 32767);
        }
        return out;
    }

    private static AudioTrack make(short[] pcm) {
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
                .setBufferSizeInBytes(pcm.length * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build();
        t.write(pcm, 0, pcm.length);
        return t;
    }

    private void fire(AudioTrack t) {
        if (!enabled || t == null) return;
        try {
            if (t.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) t.stop();
            t.reloadStaticData();
            t.play();
        } catch (Throwable ignored) {
        }
    }

    public void play(int id) {
        fire(tracks[id]);
    }

    public void chime(int index) {
        fire(chimes[Math.max(0, Math.min(chimes.length - 1, index))]);
    }

    public void release() {
        for (AudioTrack t : tracks) if (t != null) t.release();
        for (AudioTrack t : chimes) if (t != null) t.release();
    }
}
