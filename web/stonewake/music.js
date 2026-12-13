"use strict";
/* The 8-bit backing tracks: two square waves, a triangle bass and noise drums, all written for this game.
   Asking for "name+" plays that area's tune faster, for guardian fights. */

const SEMI = { C: 0, "C#": 1, D: 2, "D#": 3, E: 4, F: 5, "F#": 6, G: 7, "G#": 8, A: 9, "A#": 10, B: 11 };
const freq = n => { const m = /^([A-G]#?)(\d)$/.exec(n); return 440 * Math.pow(2, (SEMI[m[1]] + (+m[2] + 1) * 12 - 69) / 12); };

/* Each bar: eight eighth-notes of melody ("." rests, "-" holds) and the chord under it. */
const TRACKS = {
  birch: { name: "Birchwood Morning", bpm: 112, lead: 0.25, drums: "k.h.s.h.k.h.s.hh", arp: true, bars: [
    ["C", "E5 . G5 . C6 - B5 G5"], ["G", "D5 - - . G5 A5 B5 ."], ["Am", "C6 . B5 A5 E5 - G5 ."], ["F", "A5 - G5 F5 E5 - D5 ."],
    ["C", "E5 . G5 . C6 - D6 E6"], ["G", "D6 - B5 . G5 - A5 B5"], ["F", "C6 . A5 . F5 A5 C6 A5"], ["G", "B5 - - - D6 - . ."],
    ["Am", "A5 . E5 . A5 B5 C6 ."], ["Em", "B5 - G5 . E5 - . ."], ["F", "A5 . C6 . F6 - E6 C6"], ["C", "G5 - - - E5 F5 G5 ."],
    ["F", "A5 A5 . C6 . A5 F5 ."], ["G", "B5 B5 . D6 . B5 G5 ."], ["C", "C6 - G5 E5 G5 - C6 -"], ["C", "C6 - - - . . . ."]] },
  mire: { name: "Glowmire", bpm: 90, lead: 0.125, drums: "k...h...s...h.h.", arp: true, bars: [
    ["Am", "A4 - - E5 - - C5 ."], ["Am", "B4 . C5 . E5 - - ."], ["F", "F5 - - C5 - - A4 ."], ["E", "G#4 - B4 - E5 - - ."],
    ["Am", "A5 - - E5 - - C5 E5"], ["Dm", "F5 - D5 - A4 - - ."], ["F", "A4 C5 F5 - E5 - C5 ."], ["E", "B4 - - - G#4 - . ."],
    ["Dm", "D5 . F5 . A5 - G5 F5"], ["Am", "E5 - - - C5 - . ."], ["Dm", "D5 . F5 . A5 - C6 A5"], ["E", "B5 - - G#5 - - E5 -"]] },
  frost: { name: "Frostfell", bpm: 96, lead: 0.5, drums: "....h.......h...", arp: true, bars: [
    ["Em", "B5 - . G5 . E5 - ."], ["C", "G5 - - . E5 - . ."], ["G", "D6 - . B5 . G5 - ."], ["D", "F#5 - - - A5 - . ."],
    ["Em", "E6 - . B5 . G5 - ."], ["Am", "C6 - B5 . A5 - E5 ."], ["C", "G5 . C6 . E6 - D6 C6"], ["B", "B5 - - - D#5 - F#5 -"],
    ["C", "E5 - G5 - C6 - - ."], ["D", "F#5 - A5 - D6 - - ."], ["Em", "G5 B5 E6 - - - B5 ."], ["Em", "E5 - - - . . . ."]] },
  cinder: { name: "Cinder Reach", bpm: 128, lead: 0.25, drums: "k.hkshh.k.hks.hs", arp: false, bars: [
    ["Dm", "D5 D5 . F5 D5 . A5 ."], ["Dm", "G5 . F5 . E5 F5 D5 ."], ["A#", "A#4 . D5 . F5 - A#5 ."], ["A", "A5 - E5 . C#5 . E5 ."],
    ["Dm", "D6 . A5 . F5 A5 D6 ."], ["C", "C6 . G5 . E5 G5 C6 ."], ["A#", "A#5 A5 G5 F5 D5 - F5 ."], ["A", "E5 - - . A5 G5 E5 C#5"],
    ["Gm", "G5 . A#5 . D6 - C6 A#5"], ["Dm", "A5 - F5 - D5 - . ."], ["Gm", "G5 . A#5 . D6 - E6 F6"], ["A", "E6 - C#6 - A5 - . ."]] },
  vault: { name: "The Starless Vault", bpm: 76, lead: 0.125, drums: "k.......h.......", arp: true, bars: [
    ["Em", "E5 - - - B5 - - ."], ["C", "G5 - - - E6 - - ."], ["Am", "A5 - - C6 - - E6 ."], ["B", "D#6 - - - B5 - - ."],
    ["Em", "G5 - B5 - E6 - F#6 G6"], ["G", "F#6 - D6 - B5 - - ."], ["C", "E6 - - G5 - - C6 ."], ["B", "B5 - - - F#5 - D#5 ."],
    ["Am", "C6 - B5 - A5 - E5 -"], ["Em", "G5 - - - B5 - - ."], ["C", "C6 - E6 - G6 - F#6 E6"], ["B", "D#6 - - - - - . ."]] },
  visitor: { name: "The Pale Visitor", bpm: 146, lead: 0.25, drums: "k.hsk.hsk.hskkss", arp: true, bars: [
    ["Em", "E5 - - - B5 - - -"], ["F", "F5 - - - C6 - - -"], ["Em", "E5 - B5 - E6 - F#6 G6"], ["F", "F6 - - E6 C6 - A5 ."],
    ["Em", "E6 E6 . B5 E6 . G6 ."], ["C", "E6 E6 . C6 E6 . G6 ."], ["Am", "A6 - G6 E6 C6 - A5 ."], ["B", "B5 D#6 F#6 - B6 - . ."],
    ["Gm", "G5 . A#5 . D6 . G6 -"], ["A", "A6 - E6 . C#6 - A5 ."], ["A#", "A#5 . D6 . F6 . A#6 -"], ["B", "B6 - F#6 - D#6 - B5 -"],
    ["C", "E5 . G5 . C6 - B5 G5"], ["G", "D6 - B5 . G5 - A5 B5"], ["Am", "C6 . E6 . A6 - G6 E6"], ["B", "D#6 - - - B5 - F#5 -"]] }
};
const CHORDS = { C: ["C", "E", "G"], A: ["A", "C#", "E"], D: ["D", "F#", "A"], E: ["E", "G#", "B"], F: ["F", "A", "C"], G: ["G", "B", "D"], B: ["B", "D#", "F#"], "A#": ["A#", "D", "F"],
  Am: ["A", "C", "E"], Dm: ["D", "F", "A"], Em: ["E", "G", "B"], Gm: ["G", "A#", "D"] };

const HURRY = 1.35;
/** Turn a track into a flat list of sixteenth-note steps. */
function compile(key) {
  const tr = TRACKS[key], steps = [];
  tr.bars.forEach(([chord, tune]) => {
    const notes = tune.split(" "), tones = CHORDS[chord];
    for (let s = 0; s < 16; s++) {
      const ev = [];
      const eighth = s / 2;
      if (s % 2 === 0 && notes[eighth] !== "." && notes[eighth] !== "-") {
        let len = 2; for (let j = eighth + 1; j < 8 && notes[j] === "-"; j++) len += 2;
        ev.push(["lead", freq(notes[eighth]), len]);
      }
      // bass: root and fifth, busier in the fast tracks
      const busy = tr.bpm >= 110;
      if (s % (busy ? 2 : 4) === 0 && (busy || s % 8 === 0 || s === 12)) ev.push(["bass", freq(tones[(busy ? s % 4 === 2 : s === 12) ? 2 : 0] + "2"), busy ? 2 : 4]);
      if (tr.arp && s % 2 === 0) ev.push(["arp", freq(tones[[0, 1, 2, 1][(s / 2) % 4]] + "4"), 1.6]);
      if (!tr.arp && s % 4 === 2) for (const t of tones) ev.push(["stab", freq(t + "4"), 1]);
      const d = tr.drums[s];
      if (d !== ".") ev.push([d === "k" ? "kick" : d === "s" ? "snare" : "hat"]);
      steps.push(ev);
    }
  });
  return { steps, step: 60 / tr.bpm / 4, lead: tr.lead };
}

/** Plays compiled tracks into any audio context (live, or offline for testing). */
function makePlayer(ac, out) {
  const master = ac.createGain(); master.gain.value = 0.55; master.connect(out);
  const noise = ac.createBuffer(1, Math.floor(ac.sampleRate * 0.25), ac.sampleRate);
  const data = noise.getChannelData(0); let v = 1;
  for (let i = 0; i < data.length; i++) { if (i % 3 === 0) v = Math.random() * 2 - 1; data[i] = v; }
  const waves = {};
  const pulse = duty => {
    if (!waves[duty]) {
      const re = new Float32Array(32), im = new Float32Array(32);
      for (let n = 1; n < 32; n++) { re[n] = Math.sin(2 * Math.PI * n * duty) / (n * Math.PI); im[n] = (1 - Math.cos(2 * Math.PI * n * duty)) / (n * Math.PI); }
      waves[duty] = ac.createPeriodicWave(re, im);
    }
    return waves[duty];
  };
  function note(t, f, len, vol, wave, bus) {
    const o = ac.createOscillator(), g = ac.createGain();
    if (typeof wave === "number") o.setPeriodicWave(pulse(wave)); else o.type = wave;
    o.frequency.value = f;
    g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(vol, t + 0.008);
    g.gain.setValueAtTime(vol * 0.75, t + Math.max(0.01, len * 0.7)); g.gain.linearRampToValueAtTime(0, t + len);
    o.connect(g); g.connect(bus); o.start(t); o.stop(t + len + 0.02);
  }
  function hit(t, kind, bus) {
    if (kind === "kick") {
      const o = ac.createOscillator(), g = ac.createGain(); o.type = "triangle";
      o.frequency.setValueAtTime(150, t); o.frequency.exponentialRampToValueAtTime(40, t + 0.11);
      g.gain.setValueAtTime(0.32, t); g.gain.exponentialRampToValueAtTime(0.001, t + 0.13);
      o.connect(g); g.connect(bus); o.start(t); o.stop(t + 0.15); return;
    }
    const s = ac.createBufferSource(), f = ac.createBiquadFilter(), g = ac.createGain(), len = kind === "snare" ? 0.13 : 0.035;
    s.buffer = noise; f.type = "highpass"; f.frequency.value = kind === "snare" ? 1500 : 6500;
    g.gain.setValueAtTime(kind === "snare" ? 0.13 : 0.06, t); g.gain.exponentialRampToValueAtTime(0.001, t + len);
    s.connect(f); f.connect(g); g.connect(bus); s.start(t); s.stop(t + len);
  }
  function playStep(song, i, t, bus) {
    for (const [kind, f, len] of song.steps[i % song.steps.length]) {
      const d = (len || 1) * song.step;
      if (kind === "lead") { note(t, f, d, 0.11, song.lead, bus); note(t + song.step * 3, f, d * 0.6, 0.028, song.lead, bus); }
      else if (kind === "bass") note(t, f, d * 0.95, 0.2, "triangle", bus);
      else if (kind === "arp") note(t, f, d * 0.6, 0.032, 0.5, bus);
      else if (kind === "stab") note(t, f, d, 0.026, 0.5, bus);
      else hit(t, kind, bus);
    }
  }
  return { master, playStep };
}

/** The live jukebox: call set(key) whenever the mood changes and pump() a few times a second. */
function makeJukebox(ac, out) {
  const player = makePlayer(ac, out), songs = {};
  let key = null, song = null, bus = null, i = 0, next = 0;
  return {
    set(k) {
      if (k === key) return;
      const now = ac.currentTime, base = n => n && n.replace("+", "");
      const load = n => { const t = songs[base(n)] || (songs[base(n)] = compile(base(n))); return n.endsWith("+") ? Object.assign({}, t, { step: t.step / HURRY }) : t; };
      // same tune at a new speed: carry straight on from where it is
      if (k && bus && base(k) === base(key)) { key = k; song = load(k); return; }
      if (bus) { const old = bus; old.gain.cancelScheduledValues(now); old.gain.setValueAtTime(old.gain.value, now); old.gain.linearRampToValueAtTime(0, now + 0.5); setTimeout(() => old.disconnect(), 900); }
      key = k; bus = null; song = null;
      if (!k) return;
      song = load(k);
      bus = ac.createGain(); bus.gain.setValueAtTime(0, now); bus.gain.linearRampToValueAtTime(1, now + 0.6); bus.connect(player.master);
      i = 0; next = now + 0.08;
    },
    pump() {
      if (!song || ac.state !== "running") return;
      if (next < ac.currentTime - 0.3) next = ac.currentTime + 0.05; // came back from a pause: don't rush to catch up
      while (next < ac.currentTime + 0.25) { player.playStep(song, i++, next, bus); next += song.step; }
    },
    get playing() { return key; }
  };
}
