// Bridge Blitz soundtrack: a small funk band synthesised with Web Audio. Bass up front.
window.BBMusic = (() => {
  "use strict";
  const hz = (midi) => 440 * Math.pow(2, (midi - 69) / 12);
  // bass lines, two bars of sixteenths. Numbers are semitones above the root, "x" is a muted slap, "." a rest.
  const BASS = {
    menu:  "0 . . x . . 10 . 12 . x . 7 . . .   0 . . x . . 3 . 5 . x . 6 7 . .",
    level: "0 . 0 x . 12 . 10 . x 0 . 3 . 5 .   0 . 0 x . 12 . 10 7 . x 5 . 3 x 10",
    boss:  "0 0 x 12 0 . 1 . 0 0 x 12 3 . 1 x   0 0 x 12 0 . 6 7 . 6 x 5 3 1 x 12",
  };
  const DRUMS = {
    menu:  { kick: "x.....x.x.......", snare: "....x.......x...", hat: "x.x.x.x.x.x.x.x." },
    level: { kick: "x..x..x.x.x..x..", snare: "....x..o.o..x..o", hat: "xoxoxoxoxoxoxoXo" },
    boss:  { kick: "x..xx.x.x..xx.x.", snare: "....x..o....x.oo", hat: "xxxxxxXxxxxxxxXx" },
  };
  const TEMPO = 98;   // one pace everywhere; the busier drums and bass give levels their lift
  const parsed = {};
  for (const k in BASS) parsed[k] = BASS[k].trim().split(/\s+/);

  // everything is built per audio context so the same code can render offline for testing
  function band(ac, destination) {
    const comp = ac.createDynamicsCompressor();
    comp.threshold.value = -16; comp.ratio.value = 5; comp.attack.value = 0.004; comp.release.value = 0.16;
    const tone = ac.createBiquadFilter(); tone.type = "lowpass"; tone.frequency.value = 12000;
    const out = ac.createGain(); out.gain.value = 0.5;
    comp.connect(tone); tone.connect(out); out.connect(destination);

    // soft clipping adds harmonics, so the bass still comes through on phone speakers
    const drive = ac.createWaveShaper();
    const curve = new Float32Array(1024);
    for (let i = 0; i < 1024; i++) curve[i] = Math.tanh((i / 511.5 - 1) * 2.6);
    drive.curve = curve;
    const bassBus = ac.createGain(); bassBus.gain.value = 0.55;
    drive.connect(bassBus); bassBus.connect(comp);

    const noise = ac.createBuffer(1, ac.sampleRate, ac.sampleRate);
    const data = noise.getChannelData(0);
    for (let i = 0; i < data.length; i++) data[i] = Math.random() * 2 - 1;

    function env(t, peak, decay, dest) {
      const g = ac.createGain();
      g.gain.setValueAtTime(0.0001, t);
      g.gain.exponentialRampToValueAtTime(peak, t + 0.005);
      g.gain.exponentialRampToValueAtTime(0.0001, t + decay);
      g.connect(dest || comp);
      return g;
    }
    function osc(type, freq, t, dur, into, detune) {
      const o = ac.createOscillator();
      o.type = type; o.frequency.setValueAtTime(freq, t);
      if (detune) o.detune.value = detune;
      o.connect(into); o.start(t); o.stop(t + dur + 0.05);
      return o;
    }
    function hiss(t, dur, type, freq, peak) {
      const s = ac.createBufferSource(); s.buffer = noise;
      const f = ac.createBiquadFilter(); f.type = type; f.frequency.value = freq;
      s.connect(f); f.connect(env(t, peak, dur));
      s.start(t, Math.random() * 0.5); s.stop(t + dur + 0.05);
    }
    return {
      out, tone,
      kick(t) {
        const g = env(t, 0.9, 0.26);
        const o = osc("sine", 150, t, 0.26, g);
        o.frequency.exponentialRampToValueAtTime(44, t + 0.11);
      },
      snare(t, ghost) {
        hiss(t, ghost ? 0.05 : 0.17, "bandpass", 1900, ghost ? 0.2 : 0.8);
        if (!ghost) osc("triangle", 190, t, 0.09, env(t, 0.35, 0.09));
      },
      hat(t, open, soft) { hiss(t, open ? 0.2 : 0.035, "highpass", 6500, soft ? 0.13 : 0.28); },
      // slap bass: a filter that snaps shut on a sawtooth, with a clean sine underneath
      bass(t, midi, len, accent) {
        const f = hz(midi);
        const lp = ac.createBiquadFilter(); lp.type = "lowpass"; lp.Q.value = 9;
        lp.frequency.setValueAtTime(accent ? 2600 : 1500, t);
        lp.frequency.exponentialRampToValueAtTime(170, t + Math.min(0.2, len));
        const g = env(t, accent ? 0.75 : 0.55, len, drive);
        lp.connect(g);
        osc("sawtooth", f, t, len, lp); osc("square", f, t, len, lp, 8);
        osc("sine", f, t, len, env(t, 0.34, len * 1.1, bassBus));
      },
      thump(t) { hiss(t, 0.03, "bandpass", 700, 0.3); osc("square", 70, t, 0.03, env(t, 0.14, 0.03)); },
      // wah clavinet chord
      clav(t, notes, len) {
        const bp = ac.createBiquadFilter(); bp.type = "bandpass"; bp.Q.value = 3.5;
        bp.frequency.setValueAtTime(600, t);
        bp.frequency.exponentialRampToValueAtTime(2600, t + len * 0.45);
        bp.frequency.exponentialRampToValueAtTime(800, t + len);
        bp.connect(env(t, 0.55, len));
        for (const n of notes) osc("square", hz(n), t, len, bp);
      },
      horn(t, midi, len) {
        const lp = ac.createBiquadFilter(); lp.type = "lowpass";
        lp.frequency.setValueAtTime(500, t); lp.frequency.exponentialRampToValueAtTime(3200, t + 0.05);
        lp.connect(env(t, 0.22, len));
        osc("sawtooth", hz(midi), t, len, lp, -9); osc("sawtooth", hz(midi), t, len, lp, 9);
      },
    };
  }

  // one sixteenth of the arrangement
  function play(b, name, key, step, t, dur) {
    const d = DRUMS[name], s = step % 16, bar = Math.floor(step / 16), root = 28 + key;   // low E and friends
    if (d.kick[s] === "x") b.kick(t);
    if (d.snare[s] !== ".") b.snare(t, d.snare[s] === "o");
    const h = d.hat[s];
    if (h !== ".") b.hat(t, h === "X", h === "o");
    const note = parsed[name][step % 32];
    if (note === "x") b.thump(t);
    else if (note !== ".") {
      const semis = +note;
      // every fourth pair of bars walks up to the four chord
      const shift = bar % 8 >= 6 ? 5 : 0;
      b.bass(t, root + shift + semis + (root < 28 ? 12 : 0), semis >= 12 ? dur * 1.2 : dur * 1.9, s % 4 === 0 || semis >= 12);
    }
    const lift = bar % 8 >= 6 ? 5 : 0, c = root + 36 + lift;
    const stabs = name === "menu" ? [6, 14] : name === "boss" ? [2, 3, 10, 14] : [3, 6, 11, 14];
    if (stabs.includes(s)) b.clav(t, [c + 3, c + 7, c + 10, c + 14], dur * (s === 14 ? 2 : 1.2));
    // a horn answer at the end of every other phrase
    if (name !== "menu" && bar % 4 === 3) {
      const riff = { 0: 12, 3: 15, 4: 12, 7: 10, 10: 7, 12: 10, 14: 12 };
      if (riff[s] !== undefined) b.horn(t, c + riff[s], dur * 1.6);
    }
  }
  const stepDur = () => 60 / TEMPO / 4;
  const swing = (name, step) => (step % 2 ? stepDur() * (name === "boss" ? 0.08 : 0.18) : 0);

  let ac = null, live = null, timer = null, track = "menu", key = 0, step = 0, next = 0, enabled = true;
  function pump() {
    if (!ac || !enabled || ac.state !== "running") return;
    if (next < ac.currentTime) next = ac.currentTime + 0.05;   // after a stall, carry on from now
    while (next < ac.currentTime + 0.2) {
      play(live, track, key, step, next + swing(track, step), stepDur());
      next += stepDur();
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
    if (live) live.out.gain.setTargetAtTime(on ? 0.5 : 0.0001, ac.currentTime, 0.03);
  }
  function setTrack(name, k) {
    if (name === track && k === key) return;
    track = name; key = k; step = 0;
  }
  // muffle and quieten while the game is paused
  let ducked = false;
  function duck(on) {
    if (!live || on === ducked) return;
    ducked = on;
    live.tone.frequency.setTargetAtTime(on ? 500 : 12000, ac.currentTime, 0.08);
  }
  // render a stretch of a track into an offline context
  function render(context, name, seconds) {
    const b = band(context, context.destination), dur = stepDur();
    for (let i = 0, t = 0.05; t < seconds - 0.3; i++, t += dur) play(b, name, 0, i, t + swing(name, i), dur);
  }

  return { start, setEnabled, setTrack, duck, render, state: () => ({ track, key, step, enabled }) };
})();
