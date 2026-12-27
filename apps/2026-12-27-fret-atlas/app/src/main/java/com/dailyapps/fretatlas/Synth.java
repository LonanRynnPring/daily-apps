package com.dailyapps.fretatlas;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Plucked-string (Karplus-Strong) synth. */
public class Synth {
    private static final int SR = 22050;

    private static class Live {
        AudioTrack track;
        int len;
    }

    private final ExecutorService ex = Executors.newSingleThreadExecutor();
    private final List<Live> live = new ArrayList<>();

    public void play(final int[] midi, final int strumMs) {
        if (midi == null || midi.length == 0) return;
        ex.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    short[] pcm = render(midi, strumMs);
                    start(pcm);
                } catch (Throwable t) {
                    // audio is best-effort
                }
            }
        });
    }

    private short[] render(int[] midi, int strumMs) {
        int total = (int) (SR * 2.3) + (int) ((long) SR * strumMs * midi.length / 1000);
        float[] mix = new float[total];
        for (int k = 0; k < midi.length; k++) {
            double hz = 440.0 * Math.pow(2.0, (midi[k] - 69) / 12.0);
            int n = Math.max(2, (int) Math.round(SR / hz));
            float[] buf = new float[n];
            Random r = new Random(midi[k] * 31L + 7);
            float prev = 0;
            for (int i = 0; i < n; i++) {
                float x = r.nextFloat() * 2f - 1f;
                prev = 0.65f * x + 0.35f * prev;
                buf[i] = prev;
            }
            int start = (int) ((long) k * strumMs * SR / 1000);
            int len = (int) (SR * 2.2);
            float g = (float) Math.exp(-1.0 / hz);
            int idx = 0;
            for (int i = 0; i < len && start + i < total; i++) {
                float v = buf[idx];
                int nx = idx + 1;
                if (nx == n) nx = 0;
                buf[idx] = (v + buf[nx]) * 0.5f * g;
                mix[start + i] += v;
                idx = nx;
            }
        }
        int fade = SR / 8;
        for (int i = 0; i < fade && i < total; i++) {
            mix[total - 1 - i] *= (float) i / fade;
        }
        float peak = 0.001f;
        for (float v : mix) {
            float a = Math.abs(v);
            if (a > peak) peak = a;
        }
        float scale = 0.8f / peak;
        short[] pcm = new short[total];
        for (int i = 0; i < total; i++) pcm[i] = (short) (mix[i] * scale * 32767f);
        return pcm;
    }

    private synchronized void start(short[] pcm) {
        prune();
        AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SR)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(pcm.length * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build();
        t.write(pcm, 0, pcm.length);
        Live l = new Live();
        l.track = t;
        l.len = pcm.length;
        live.add(l);
        t.play();
    }

    private void prune() {
        for (int i = live.size() - 1; i >= 0; i--) {
            Live l = live.get(i);
            boolean done = false;
            try {
                done = l.track.getPlaybackHeadPosition() >= l.len - 100;
            } catch (Throwable t) {
                done = true;
            }
            if (done || live.size() > 14) {
                try {
                    l.track.stop();
                    l.track.release();
                } catch (Throwable t) {
                    // ignore
                }
                live.remove(i);
            }
        }
    }

    public synchronized void stopAll() {
        for (Live l : live) {
            try {
                l.track.stop();
                l.track.release();
            } catch (Throwable t) {
                // ignore
            }
        }
        live.clear();
    }
}
