package com.dailyapps.cipherbench;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/** Plays dots and dashes as a 650 Hz tone. */
final class MorsePlayer {
    private static final int RATE = 22050;
    private AudioTrack track;

    void play(String morse) {
        stop();
        if (morse.length() > 400) morse = morse.substring(0, 400);
        int unit = RATE * 80 / 1000, units = 1;
        for (char c : morse.toCharArray()) units += c == '.' ? 2 : c == '-' ? 4 : 2;
        short[] data = new short[units * unit];
        int pos = 0;
        for (char c : morse.toCharArray()) {
            if (c == '.' || c == '-') {
                int len = (c == '.' ? 1 : 3) * unit;
                for (int i = 0; i < len; i++) {
                    double fade = Math.min(1, Math.min(i, len - i) / 120.0);
                    data[pos + i] = (short) (9000 * fade * Math.sin(2 * Math.PI * 650 * i / RATE));
                }
                pos += len + unit;
            } else {
                pos += 2 * unit;
            }
        }
        try {
            track = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, data.length * 2, AudioTrack.MODE_STATIC);
            track.write(data, 0, data.length);
            track.play();
        } catch (RuntimeException e) {
            track = null;
        }
    }

    void stop() {
        if (track != null) {
            track.release();
            track = null;
        }
    }
}
