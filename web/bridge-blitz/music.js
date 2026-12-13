// Bridge Blitz soundtrack: a funk band synthesised with Web Audio. Bass up front.
window.BBMusic = (() => {
  "use strict";
  const hz = (midi) => 440 * Math.pow(2, (midi - 69) / 12);
  const TEMPO = 98, STEP = 60 / TEMPO / 4, SWING = STEP * 0.16;   // one pace everywhere
  const PHRASE = 64;                                              // four bars of sixteenths

  // ------------------------------------------------------------------ the score
  // Everything is relative to the key (E by default). root: bass note, keys: the voicing over it.
  const CHORDS = {
    Em9:   { root: 0,  keys: [3, 7, 10, 14] },
    A13:   { root: 5,  keys: [3, 7, 9, 14] },
    Cmaj9: { root: 8,  keys: [0, 3, 7, 10] },
    B7:    { root: 7,  keys: [-1, 2, 5, 8] },
    Am9:   { root: 5,  keys: [-4, 0, 3, 7] },
    Bm7:   { root: 7,  keys: [-2, 2, 5, 7] },
  };

  // Bass, one bar each. Semitones above the chord root. "." rest, "-" hold, "x" muted slap,
  // "p" after a number is a popped string, "/" slides up into the note.
  const BASS = {
    main:   "0 - . x 0 . 12p . x 10 - . 7 . 10p .",
    answer: "0 - . x 0 . 12p . 3 - /5 . x 6 7 10p",
    climb:  "0 . x 0 . x 3 - /4 - . 5 x 7 . 12p",
    bounce: "0 . 12p 0 x . 10p . 0 . 12p x /7 - 5 3",
    drive:  "0 - 0 . x 7 - . 12p - x 10 . 7 /3 .",
    walk:   "0 - . . 3 - . . 5 - . . 6 - 7 -",
    solo:   "0 . x 12p x 10 12p x 15p . 12 10 /7 x 5 3",
    solo2:  "0 0 x 12p . 3 /5 6 7 x 10p x 12p 15p x 17p",
    end:    "0 . 0 . 3 . 3 . 5 . 5 . 6 7 /10 12p",
    lazy:   "0 - - - . . x . 7 - - . 10 - 12p .",
    lazy2:  "0 - - . x . 3 - 5 - - . /7 - . x",
    hold:   "0 - - - - - - . . . 12p . 10 - 7 -",
  };

  // Drums, one bar each: k kick, s snare, c clap, h hat. "x" hit, "o" soft / ghost, "X" open hat.
  const DRUMS = {
    groove: { k: "x.....x.x.x.....", s: "....x..o.o..x..o", h: "xoxoxoxoxoxoxoXo" },
    push:   { k: "x..x..x.x.x..x..", s: "....x..o.o..x..o", h: "xoxoxoXoxoxoxoXo" },
    chorus: { k: "x.....x.x.x...x.", s: "....x.......x...", c: "....x.......x...", h: "xoXoxoXoxoXoxoXo" },
    break:  { k: "x.........x.....", s: "....x.......x...", c: "....x.......x...", h: "..x...x...x...x." },
    fill:   { k: "x.....x.x...x...", s: "....x.o.x.ooxxxx", h: "xoxoxoxo........" },
    stop:   { k: "x.....x.........", s: "....x.....x.xoxx", h: "x.x.x.x........." },
    soft:   { k: "x.......x.x.....", s: "....o.......o...", h: "x.x.x.x.x.x.x.x." },
    easy:   { k: "x......x..x.....", s: "....x.......x..o", h: "x.xox.x.x.xox.X." },
  };

  // Tunes: [step in the bar, semitones above the key at E4, length in steps]
  const HOOK = [
    [[0, 12, 2], [3, 10, 2], [6, 12, 3], [10, 7, 4]],
    [[2, 10, 2], [4, 12, 2], [7, 15, 3], [12, 14, 4]],
    [[0, 12, 2], [3, 10, 2], [6, 12, 3], [10, 17, 4]],
    [[0, 15, 2], [2, 14, 2], [4, 12, 2], [6, 9, 6]],
  ];
  const CHORUS = [                                      // over Cmaj9, B7, Em9, A13
    [[0, 19, 6], [6, 17, 2], [8, 15, 4], [12, 12, 4]],
    [[0, 14, 3], [4, 11, 3], [8, 14, 2], [10, 17, 6]],
    [[0, 15, 6], [6, 14, 2], [8, 12, 2], [10, 10, 2], [12, 7, 4]],
    [[0, 9, 2], [3, 12, 2], [6, 14, 2], [8, 16, 8]],
  ];
  const MENU_TUNE = [
    [[0, 7, 6], [8, 10, 2], [10, 12, 6]],
    [[4, 14, 3], [8, 12, 2], [10, 10, 6]],
    [[0, 7, 6], [8, 10, 2], [10, 15, 6]],
    [[0, 14, 4], [6, 12, 2], [8, 9, 8]],
  ];
  const STABS = [[[14, 2]], [[0, 2], [3, 3]], [[14, 2]], [[6, 1], [8, 1], [10, 4]]];   // brass punctuation

  // Sections are four or eight bars. Lists repeat to fill the section.
  const vamp = ["Em9", "Em9", "Em9", "A13"], turn = ["Cmaj9", "B7", "Em9", "A13"];
  const SONGS = {
    level: [
      { bars: 8, chords: vamp, bass: ["main", "answer", "main", "climb"], drums: "groove", guitar: true },
      { bars: 8, chords: vamp, bass: ["main", "answer", "main", "bounce"], drums: "push", guitar: true, keys: true, brass: HOOK },
      { bars: 8, chords: turn, bass: ["drive", "drive", "main", "climb"], drums: "chorus", guitar: true, keys: true, lead: CHORUS, crash: true },
      { bars: 4, chords: ["Em9"], bass: ["solo", "solo2", "solo", "end"], drums: "break", perc: true, last: "stop" },
      { bars: 8, chords: vamp, bass: ["bounce", "answer", "bounce", "climb"], drums: "push", guitar: true, keys: true, perc: true, brass: STABS },
      { bars: 8, chords: turn, bass: ["drive", "walk", "main", "end"], drums: "chorus", guitar: true, keys: true, perc: true, lead: CHORUS, brass: STABS, crash: true },
      { bars: 4, chords: ["Am9", "Am9", "Bm7", "B7"], bass: ["walk", "walk", "walk", "end"], drums: "groove", keys: true, perc: true, brass: STABS, crash: true },
    ],
    menu: [
      { bars: 8, chords: vamp, bass: ["lazy", "lazy2"], drums: "soft", keys: true },
      { bars: 8, chords: vamp, bass: ["lazy", "lazy2", "lazy", "climb"], drums: "easy", keys: true, guitar: true, lead: MENU_TUNE },
      { bars: 8, chords: ["Cmaj9", "Bm7", "Am9", "B7"], bass: ["hold", "hold", "hold", "walk"], drums: "easy", keys: true, perc: true, lead: MENU_TUNE, crash: true },
    ],
  };
  const bassLines = {};
  for (const k in BASS) bassLines[k] = BASS[k].split(" ");
  const songs = {};
  for (const name in SONGS) {
    const bars = [];
    for (const sec of SONGS[name]) {
      for (let i = 0; i < sec.bars; i++) {
        const pick = (list) => list[i % list.length];
        bars.push({
          sec, i, chord: CHORDS[pick(sec.chords)], bass: bassLines[pick(sec.bass)],
          drums: DRUMS[i === sec.bars - 1 ? sec.last || (name === "level" ? "fill" : sec.drums) : sec.drums],
          brass: sec.brass && pick(sec.brass), lead: sec.lead && pick(sec.lead),
        });
      }
    }
    songs[name] = bars;
  }

  // ------------------------------------------------------------------ the instruments
  // everything is built per audio context so the same code can render offline for testing
  function band(ac, destination) {
    const gain = (v, to) => { const g = ac.createGain(); g.gain.value = v; if (to) g.connect(to); return g; };
    const filter = (type, freq, q, to) => {
      const f = ac.createBiquadFilter(); f.type = type; f.frequency.value = freq;
      if (q !== undefined) f.Q.value = q;
      if (to) f.connect(to);
      return f;
    };

    const out = gain(0.44, destination);
    const tone = filter("lowpass", 14000, 0.5, out);
    const comp = ac.createDynamicsCompressor();
    comp.threshold.value = -15; comp.ratio.value = 4; comp.attack.value = 0.006; comp.release.value = 0.18;
    comp.connect(tone);

    const noise = ac.createBuffer(1, ac.sampleRate, ac.sampleRate);
    const data = noise.getChannelData(0);
    for (let i = 0; i < data.length; i++) data[i] = Math.random() * 2 - 1;

    // a small room, made from decaying noise
    const room = ac.createConvolver();
    const ir = ac.createBuffer(2, Math.floor(ac.sampleRate * 1.1), ac.sampleRate);
    for (let c = 0; c < 2; c++) {
      const d = ir.getChannelData(c);
      for (let i = 0; i < d.length; i++) d[i] = (Math.random() * 2 - 1) * Math.pow(1 - i / d.length, 3.2);
    }
    room.buffer = ir;
    room.connect(gain(0.5, comp));
    // echo in time with the song, for the tunes
    const echo = ac.createDelay(1); echo.delayTime.value = STEP * 3;
    const again = gain(0.3, echo);
    echo.connect(filter("lowpass", 2600, 0.5, again));
    echo.connect(gain(0.6, comp));

    // one channel per player: level, position in the stereo field, room and echo sends
    function channel(level, pan, wet, delay) {
      const g = gain(level);
      let tail = g;
      if (ac.createStereoPanner && pan) { const p = ac.createStereoPanner(); p.pan.value = pan; g.connect(p); tail = p; }
      tail.connect(comp);
      if (wet) tail.connect(gain(wet, room));
      if (delay) tail.connect(gain(delay, echo));
      return g;
    }
    const ch = {
      kick: channel(0.62, 0, 0), snare: channel(1.7, 0.08, 0.22), hat: channel(2.2, 0.45, 0.06),
      perc: channel(2, -0.5, 0.2), crash: channel(1.5, -0.3, 0.3),
      bass: channel(0.42, 0, 0), sub: channel(0.17, 0, 0),
      keys: channel(2.6, 0.55, 0.3), guitar: channel(2.8, -0.65, 0.12),
      brass: channel(2.6, -0.2, 0.3), lead: channel(2.2, 0.2, 0.25, 0.28),
    };
    // soft clipping adds harmonics, so the bass still comes through on phone speakers
    const drive = ac.createWaveShaper();
    const curve = new Float32Array(1024);
    for (let i = 0; i < 1024; i++) curve[i] = Math.tanh((i / 511.5 - 1) * 2.4);
    drive.curve = curve;
    drive.connect(ch.bass);

    function env(t, peak, decay, dest, attack) {
      const g = gain(0, dest);
      g.gain.setValueAtTime(0.0001, t);
      g.gain.exponentialRampToValueAtTime(peak, t + (attack || 0.004));
      g.gain.exponentialRampToValueAtTime(0.0001, t + decay);
      return g;
    }
    // rises, holds, then lets go: for notes that sustain
    function held(t, peak, len, dest, attack, release) {
      const g = gain(0, dest);
      g.gain.setValueAtTime(0.0001, t);
      g.gain.linearRampToValueAtTime(peak, t + attack);
      g.gain.setTargetAtTime(peak * 0.7, t + attack, 0.12);
      g.gain.setTargetAtTime(0.0001, t + Math.max(attack + 0.02, len), release / 3);
      return g;
    }
    function osc(type, freq, t, dur, into, detune) {
      const o = ac.createOscillator();
      o.type = type; o.frequency.setValueAtTime(freq, t);
      if (detune) o.detune.value = detune;
      o.connect(into); o.start(t); o.stop(t + dur + 0.05);
      return o;
    }
    function hiss(t, dur, type, freq, peak, dest, q, attack) {
      const s = ac.createBufferSource(); s.buffer = noise;
      const f = filter(type, freq, q);
      s.connect(f); f.connect(env(t, peak, dur, dest, attack));
      s.start(t, Math.random() * Math.max(0, 0.98 - dur)); s.stop(t + dur + 0.05);
    }
    function vibrato(t, dur, targets, cents, delay) {
      const lfo = ac.createOscillator(); lfo.frequency.value = 5.6;
      const depth = gain(0);
      depth.gain.setValueAtTime(0, t + delay);
      depth.gain.linearRampToValueAtTime(cents, t + delay + 0.18);
      lfo.connect(depth);
      for (const o of targets) depth.connect(o.detune);
      lfo.start(t); lfo.stop(t + dur + 0.1);
    }

    return {
      out, tone,
      kick(t, v) {
        const o = osc("sine", 165, t, 0.3, env(t, 0.95 * v, 0.3, ch.kick));
        o.frequency.exponentialRampToValueAtTime(46, t + 0.1);
        hiss(t, 0.012, "highpass", 1800, 0.18 * v, ch.kick);     // beater click
      },
      snare(t, v) {
        hiss(t, v < 0.5 ? 0.06 : 0.19, "bandpass", 2100, 0.85 * v, ch.snare, 0.8);
        if (v >= 0.5) {
          const o = osc("triangle", 230, t, 0.11, env(t, 0.45 * v, 0.11, ch.snare));
          o.frequency.exponentialRampToValueAtTime(165, t + 0.09);
        }
      },
      clap(t) {
        for (const d of [0, 0.011, 0.023]) hiss(t + d, 0.03, "bandpass", 1250, 0.45, ch.snare, 1.4);
        hiss(t + 0.03, 0.16, "bandpass", 1250, 0.3, ch.snare, 1.4);
      },
      hat(t, v, open) { hiss(t, open ? 0.22 : 0.04, "highpass", 7200, 0.3 * v, ch.hat); },
      shaker(t, v) { hiss(t, 0.06, "bandpass", 5200, 0.2 * v, ch.perc, 1.5, 0.018); },
      conga(t, high, v) {
        const f = high ? 330 : 220;
        const o = osc("sine", f * 1.35, t, 0.16, env(t, 0.32 * v, 0.16, ch.perc));
        o.frequency.exponentialRampToValueAtTime(f, t + 0.03);
      },
      cowbell(t) {
        const g = filter("bandpass", 800, 2.5, env(t, 0.16, 0.18, ch.perc));
        osc("square", 562, t, 0.18, g); osc("square", 845, t, 0.18, g);
      },
      crash(t) { hiss(t, 0.95, "highpass", 4200, 0.2, ch.crash); },

      // fingered or popped bass with a sine underneath; slides start below the note
      bass(t, midi, len, pop, slide, v) {
        const f = hz(midi);
        const lp = filter("lowpass", 1000, pop ? 11 : 7);
        lp.frequency.setValueAtTime(pop ? 3800 : 1700 * v, t);
        lp.frequency.exponentialRampToValueAtTime(pop ? 500 : 190, t + Math.min(0.22, len));
        lp.connect(held(t, (pop ? 0.5 : 0.62) * v, len, drive, 0.004, 0.06));
        const voices = [osc("sawtooth", f, t, len + 0.1, lp), osc("square", f, t, len + 0.1, lp, 7),
          osc("sine", f, t, len + 0.1, held(t, pop ? 0.22 : 0.55, len, ch.sub, 0.006, 0.07))];
        if (slide) for (const o of voices) {
          o.frequency.setValueAtTime(f * 0.84, t);
          o.frequency.exponentialRampToValueAtTime(f, t + 0.09);
        }
        if (pop) hiss(t, 0.018, "bandpass", 2600, 0.3, ch.bass, 1);
      },
      thump(t) {
        hiss(t, 0.035, "bandpass", 750, 0.4, ch.bass, 1);
        osc("square", 72, t, 0.035, env(t, 0.18, 0.035, ch.bass));
      },
      // electric piano: a sine bent by another sine, bright at first then mellow
      piano(t, midis, len) {
        for (const n of midis) {
          const f = hz(n), g = held(t, 0.09, len, ch.keys, 0.008, 0.25);
          const car = osc("sine", f, t, len + 0.35, g);
          const depth = gain(0);
          depth.gain.setValueAtTime(f * 1.7, t);
          depth.gain.exponentialRampToValueAtTime(f * 0.25, t + 0.35);
          depth.connect(car.frequency);
          osc("sine", f, t, len + 0.35, depth, 4);
          osc("sine", f * 2, t, len + 0.35, held(t, 0.018, len * 0.6, ch.keys, 0.006, 0.2));
        }
      },
      // scratchy wah guitar: short chord chops, or just the muted strings
      chop(t, midis, muted, v, wah) {
        if (muted) { hiss(t, 0.035, "bandpass", 2300, 0.2 * v, ch.guitar, 2); return; }
        const bp = filter("bandpass", 900, 3.2);
        bp.frequency.setValueAtTime(wah ? 700 : 2400, t);
        bp.frequency.exponentialRampToValueAtTime(wah ? 2800 : 900, t + 0.09);
        bp.connect(env(t, 0.5 * v, 0.11, ch.guitar));
        midis.forEach((n, i) => osc("sawtooth", hz(n), t + i * 0.005, 0.11, bp));
      },
      // three horns in harmony, swelling into the note
      brass(t, midis, len) {
        const lp = filter("lowpass", 600, 1.5);
        lp.frequency.setValueAtTime(600, t);
        lp.frequency.linearRampToValueAtTime(4200, t + 0.06);
        lp.frequency.setTargetAtTime(1900, t + 0.06, 0.15);
        lp.connect(held(t, 0.085, len, ch.brass, 0.025, 0.09));
        const voices = [];
        for (const n of midis) voices.push(osc("sawtooth", hz(n), t, len + 0.15, lp, -8), osc("sawtooth", hz(n), t, len + 0.15, lp, 8));
        for (const o of voices) { const f = o.frequency.value; o.frequency.setValueAtTime(f * 0.965, t); o.frequency.exponentialRampToValueAtTime(f, t + 0.05); }
        if (len > 0.5) vibrato(t, len, voices, 14, 0.25);
      },
      // singing synth lead, gliding from the note before
      lead(t, midi, from, len) {
        const lp = filter("lowpass", 2400, 5);
        lp.frequency.setValueAtTime(900, t);
        lp.frequency.linearRampToValueAtTime(3000, t + 0.08);
        lp.frequency.setTargetAtTime(1600, t + 0.08, 0.25);
        lp.connect(held(t, 0.14, len, ch.lead, 0.015, 0.1));
        const voices = [osc("square", hz(from), t, len + 0.15, lp), osc("sawtooth", hz(from), t, len + 0.15, lp, 9)];
        for (const o of voices) o.frequency.exponentialRampToValueAtTime(hz(midi), t + 0.045);
        vibrato(t, len, voices, 22, 0.22);
      },
    };
  }

  // ------------------------------------------------------------------ the arrangement
  // one sixteenth of a song. memo carries what the players remember between steps.
  function play(b, name, key, step, t, memo) {
    const song = songs[name], bar = song[Math.floor(step / 16) % song.length], s = step % 16;
    const sec = bar.sec, chord = bar.chord, quiet = name === "menu";
    const v = quiet ? 0.7 : 1, touch = () => 0.88 + Math.random() * 0.24;
    const d = bar.drums;

    if (d.k[s] === "x") b.kick(t, v);
    if (d.s[s] !== ".") b.snare(t, (d.s[s] === "o" ? 0.28 : 1) * v * touch());
    if (d.c && d.c[s] === "x") b.clap(t);
    if (d.h[s] !== ".") b.hat(t, (d.h[s] === "o" ? 0.5 : 1) * v * touch(), d.h[s] === "X");
    if (sec.crash && bar.i === 0 && s === 0) b.crash(t);
    if (sec.perc) {
      b.shaker(t, (s % 4 === 2 ? 1 : 0.55) * touch());
      if (s === 3 || s === 6 || s === 11 || s === 14) b.conga(t, s > 8, touch());
      if (!quiet && (s === 0 || s === 8) && bar.i % 2) b.cowbell(t);
    }

    const note = bar.bass[s];
    if (note === "x") b.thump(t);
    else if (note !== "." && note !== "-") {
      let steps = 1;
      while (s + steps < 16 && bar.bass[s + steps] === "-") steps++;
      const pop = note.endsWith("p");
      const root = 28 + key, low = root < 28 ? 12 : 0;            // keep the lowest keys audible
      const midi = root + low + chord.root + parseInt(note.replace("/", ""), 10);
      b.bass(t, midi, STEP * (pop ? 1.1 : steps + 0.7), pop, note[0] === "/", (s % 4 === 0 ? 1 : 0.85) * (quiet ? 0.85 : 1));
    }

    const voicing = chord.keys.map((n) => 52 + key + n);
    if (sec.keys) {
      if (quiet) { if (s === 0) b.piano(t, voicing, STEP * 9); if (s === 11) b.piano(t, voicing, STEP * 4); }
      else { if (s === 0) b.piano(t, voicing, STEP * 2.5); if (s === 7) b.piano(t, voicing, STEP * 5); }
    }
    if (sec.guitar) {
      const hit = quiet ? s === 6 || s === 14 : s === 2 || s === 6 || s === 7 || s === 10 || s === 14 || s === 15;
      const upper = voicing.slice(1).map((n) => n + 12);
      if (hit) b.chop(t, upper, false, (s === 15 ? 0.6 : 1) * touch(), s === 6 || s === 14);
      else if (!quiet && s % 2 === 0 && s % 8 !== 4) b.chop(t, upper, true, touch());
    }

    if (bar.brass) {
      for (const [at, a, b2] of bar.brass) {
        if (at !== s) continue;
        // the hook is [step, note, length]; stabs are [step, length] on the chord itself
        if (b2 === undefined) b.brass(t, chord.keys.slice(1).map((n) => 64 + key + n), STEP * a);
        else b.brass(t, [64 + key + a - 12, 64 + key + a - 5, 64 + key + a], STEP * b2 * 0.9);
      }
    }
    if (bar.lead) {
      for (const [at, n, len] of bar.lead) {
        if (at !== s) continue;
        const midi = 64 + key + n;
        b.lead(t, midi, memo.note || midi, STEP * len * 0.92);
        memo.note = midi;
      }
    }
  }
  const swing = (step) => (step % 2 ? SWING : 0);

  // ------------------------------------------------------------------ playback
  let ac = null, live = null, timer = null, track = "menu", key = 0, step = 0, next = 0, enabled = true, queued = null;
  const places = { menu: 0, level: 0 }, memo = { note: 0 };
  // each song carries on from the phrase it had reached, so levels don't keep replaying the opening
  function change() {
    if (queued.name !== track) {
      const length = songs[track].length * 16;
      places[track] = (Math.round(step / PHRASE) * PHRASE) % length;
      step = places[queued.name];
      memo.note = 0;
    }
    track = queued.name; key = queued.key; queued = null;
  }
  function pump() {
    if (!ac || !enabled || ac.state !== "running") return;
    if (next < ac.currentTime) next = ac.currentTime + 0.05;   // after a stall, carry on from now
    while (next < ac.currentTime + 0.2) {
      if (queued && step % 16 === 0) change();                 // tunes and keys change on the bar line
      play(live, track, key, step, next + swing(step), memo);
      next += STEP;
      step++;
    }
  }
  function start(context) {
    if (!context) return;
    if (ac !== context) { ac = context; live = band(ac, ac.destination); next = 0; }
    if (!timer) timer = setInterval(pump, 40);
  }
  function setEnabled(on) {
    enabled = on;
    if (live) live.out.gain.setTargetAtTime(on ? 0.44 : 0.0001, ac.currentTime, 0.03);
  }
  function setTrack(name, k) {
    queued = name === track && k === key ? null : { name, key: k };
  }
  // muffle and quieten while the game is paused
  let ducked = false;
  function duck(on) {
    if (!live || on === ducked) return;
    ducked = on;
    live.tone.frequency.setTargetAtTime(on ? 500 : 14000, ac.currentTime, 0.08);
  }
  // render a stretch of a song into an offline context, from a given bar
  function render(context, name, seconds, fromBar) {
    const b = band(context, context.destination), notes = { note: 0 };
    for (let i = (fromBar || 0) * 16, t = 0.05; t < seconds - 0.3; i++, t += STEP) play(b, name, 0, i, t + swing(i), notes);
  }

  return { start, setEnabled, setTrack, duck, render, state: () => ({ track, key, step, enabled }), bars: (name) => songs[name].length };
})();
