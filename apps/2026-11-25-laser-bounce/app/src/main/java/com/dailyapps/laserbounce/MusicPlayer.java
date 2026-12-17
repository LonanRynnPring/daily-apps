package com.dailyapps.laserbounce;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** Streams {@link Music} on its own thread while the app is in front and music is switched on. */
final class MusicPlayer {
    private static final int RATE = 22050;

    private final Music music = new Music(RATE);
    private Thread thread;
    private volatile boolean running;

    synchronized void start() {
        if (thread != null) return;
        running = true;
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                stream();
            }
        }, "music");
        thread.start();
    }

    synchronized void stop() {
        running = false;
        if (thread == null) return;
        try {
            thread.join(500);
        } catch (InterruptedException ignored) {
        }
        thread = null;
    }

    private void stream() {
        AudioTrack track = null;
        try {
            int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(Math.max(min, 8192))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            track.play();
            music.fadeIn();
            float[] mix = new float[512];
            short[] pcm = new short[512];
            while (running) {
                music.render(mix, mix.length);
                // kept below the sound effects
                for (int i = 0; i < pcm.length; i++) pcm[i] = (short) (mix[i] * 24000);
                if (track.write(pcm, 0, pcm.length) < 0) break;
            }
        } catch (Throwable ignored) {
            // no audio: the game carries on silently
        } finally {
            if (track != null) track.release();
        }
    }
}
