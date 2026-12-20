package com.dailyapps.chladni;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** Streams a smooth sine tone whose pitch and level can change live. */
final class Tone {
    volatile float freq = 440f;
    volatile float gain = 0.2f;
    private volatile boolean running = false;
    private Thread thread;

    synchronized void start() {
        if (running) return;
        final int sr = 22050;
        int min = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        final AudioTrack track;
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(Math.max(min, 4096) * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            track.play();
        } catch (Exception e) {
            return;
        }
        running = true;
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                short[] buf = new short[1024];
                double ph = 0;
                float f = freq;
                float amp = 0f;
                while (running) {
                    float tf = freq;
                    float tg = gain;
                    for (int i = 0; i < buf.length; i++) {
                        f += (tf - f) * 0.0015f;
                        amp += (tg - amp) * 0.0015f;
                        ph += 2 * Math.PI * f / sr;
                        if (ph > 2 * Math.PI) ph -= 2 * Math.PI;
                        double v = Math.sin(ph) * 0.85 + Math.sin(2 * ph) * 0.15;
                        buf[i] = (short) (v * amp * 28000);
                    }
                    track.write(buf, 0, buf.length);
                }
                try {
                    track.stop();
                } catch (Exception ignored) {
                }
                track.release();
            }
        });
        thread.start();
    }

    synchronized void stop() {
        running = false;
        thread = null;
    }

    boolean isRunning() { return running; }
}
