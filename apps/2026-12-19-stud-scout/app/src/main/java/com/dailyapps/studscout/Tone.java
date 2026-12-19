package com.dailyapps.studscout;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/** Continuous synthesized tone whose pitch and volume follow the reading. */
class Tone {
    private volatile boolean run;
    private volatile float freq = 440f, amp = 0f;
    private Thread thread;

    void set(float f, float a) { freq = f; amp = a; }

    void start() {
        if (run) return;
        run = true;
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                final int sr = 22050;
                AudioTrack track = null;
                try {
                    int min = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT);
                    track = new AudioTrack(AudioManager.STREAM_MUSIC, sr,
                            AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                            Math.max(min, 4096), AudioTrack.MODE_STREAM);
                    track.play();
                    short[] buf = new short[512];
                    double phase = 0;
                    float curA = 0, curF = 440f;
                    while (run) {
                        for (int i = 0; i < buf.length; i++) {
                            curA += (amp - curA) * 0.003f;
                            curF += (freq - curF) * 0.004f;
                            phase += 2 * Math.PI * curF / sr;
                            if (phase > 2 * Math.PI) phase -= 2 * Math.PI;
                            buf[i] = (short) (Math.sin(phase) * curA * 12000);
                        }
                        track.write(buf, 0, buf.length);
                    }
                } catch (Exception ex) {
                    // no audio available; stay silent
                } finally {
                    if (track != null) {
                        try { track.stop(); } catch (Exception ignored) { }
                        track.release();
                    }
                }
            }
        });
        thread.start();
    }

    void stop() {
        run = false;
        amp = 0;
        if (thread != null) {
            try { thread.join(400); } catch (InterruptedException ignored) { }
            thread = null;
        }
    }
}
