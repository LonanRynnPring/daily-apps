package com.dailyapps.spectropaint;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** Plays a rendered buffer (static AudioTrack) and reports the playhead. */
final class Player {
    private AudioTrack track;
    private AudioTrack tone;
    private int frames;
    private boolean loop;

    private static AudioTrack make(short[] pcm) {
        AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(Synth.SR)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(pcm.length * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build();
        t.write(pcm, 0, pcm.length);
        return t;
    }

    void start(short[] pcm, boolean loop) {
        stop();
        try {
            frames = pcm.length;
            this.loop = loop;
            track = make(pcm);
            if (loop) track.setLoopPoints(0, frames, -1);
            track.play();
        } catch (Exception e) {
            track = null;
        }
    }

    void stop() {
        if (track != null) {
            try {
                track.stop();
            } catch (Exception ignored) {
            }
            try {
                track.release();
            } catch (Exception ignored) {
            }
            track = null;
        }
    }

    boolean isPlaying() {
        return track != null;
    }

    /** 0..1 position, or -1 when nothing is playing any more. */
    double position() {
        if (track == null) return -1;
        try {
            if (track.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) return -1;
            int h = track.getPlaybackHeadPosition();
            if (!loop && h >= frames) return -1;
            if (frames <= 0) return -1;
            return (h % frames) / (double) frames;
        } catch (Exception e) {
            return -1;
        }
    }

    void playTone(short[] pcm) {
        try {
            if (tone != null) {
                try {
                    tone.stop();
                } catch (Exception ignored) {
                }
                tone.release();
                tone = null;
            }
            tone = make(pcm);
            tone.play();
        } catch (Exception e) {
            tone = null;
        }
    }

    void release() {
        stop();
        if (tone != null) {
            try {
                tone.release();
            } catch (Exception ignored) {
            }
            tone = null;
        }
    }
}
