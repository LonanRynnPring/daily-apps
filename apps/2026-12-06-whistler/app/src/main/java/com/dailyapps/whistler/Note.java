package com.dailyapps.whistler;

/** One transcribed note: start and duration in seconds (first note starts at 0), MIDI pitch. */
public final class Note {
    public double start;
    public double dur;
    public int midi;

    public Note(double start, double dur, int midi) {
        this.start = start;
        this.dur = dur;
        this.midi = midi;
    }
}
