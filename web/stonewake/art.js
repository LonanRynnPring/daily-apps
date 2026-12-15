"use strict";
/* All the pictures. Shapes are painted once into small canvases with a dark outline, then stamped. */

const INK = "#1d1730", RES = 3, SPRITES = {};
const E = (c, x, y, rx, ry, f, rot) => { c.fillStyle = f; c.beginPath(); c.ellipse(x, y, rx, ry, rot || 0, 0, 6.2832); c.fill(); };
const P = (c, pts, f) => { c.fillStyle = f; c.beginPath(); c.moveTo(pts[0], pts[1]); for (let i = 2; i < pts.length; i += 2) c.lineTo(pts[i], pts[i + 1]); c.closePath(); c.fill(); };
const R = (c, x, y, w, h, f, r) => { c.fillStyle = f; c.beginPath(); c.roundRect ? c.roundRect(x, y, w, h, r || 0) : c.rect(x, y, w, h); c.fill(); };
const L = (c, pts, col, w) => { c.strokeStyle = col; c.lineWidth = w; c.lineCap = c.lineJoin = "round"; c.beginPath(); c.moveTo(pts[0], pts[1]); for (let i = 2; i < pts.length; i += 2) c.lineTo(pts[i], pts[i + 1]); c.stroke(); };
/** Lighten (f > 1) or darken a #rrggbb colour. */
function tone_(hex, f) {
  const n = parseInt(hex.slice(1), 16), m = v => Math.round(Math.min(255, f > 1 ? v + (255 - v) * (f - 1) : v * f));
  return "#" + ((1 << 24) | (m(n >> 16) << 16) | (m(n >> 8 & 255) << 8) | m(n & 255)).toString(16).slice(1);
}

/** Paint fn once (origin at ax, ay inside a w x h box) and outline it. */
function sprite(key, w, h, ax, ay, fn, line) {
  if (SPRITES[key]) return SPRITES[key];
  const pad = 4, make = () => { const c = document.createElement("canvas"); c.width = (w + pad * 2) * RES; c.height = (h + pad * 2) * RES; return c; };
  const art = make(), a = art.getContext("2d");
  a.scale(RES, RES); a.translate(pad + ax, pad + ay); fn(a);
  const sil = make(), s = sil.getContext("2d");
  s.drawImage(art, 0, 0); s.globalCompositeOperation = "source-in"; s.fillStyle = INK; s.fillRect(0, 0, sil.width, sil.height);
  const out = make(), o = out.getContext("2d"), t = (line === undefined ? 1.8 : line) * RES;
  if (t) for (let i = 0; i < 8; i++) o.drawImage(sil, Math.cos(i * Math.PI / 4) * t, Math.sin(i * Math.PI / 4) * t);
  o.drawImage(art, 0, 0);
  return SPRITES[key] = { c: out, x: ax + pad, y: ay + pad, w: w + pad * 2, h: h + pad * 2 };
}
function stamp(g, s, x, y, flip, sx, sy) {
  if (!flip && !sx) { g.drawImage(s.c, x - s.x, y - s.y, s.w, s.h); return; }
  g.save(); g.translate(x, y); g.scale((flip ? -1 : 1) * (sx || 1), sy || 1); g.drawImage(s.c, -s.x, -s.y, s.w, s.h); g.restore();
}

// ---------------------------------------------------------------- plants and rocks
function paintTree(c, col, snowy) {
  const trunk = snowy ? "#6d4c3d" : "#e9e2d0";
  P(c, [-6, 14, -4, -18, 4, -18, 6, 14], trunk);
  if (!snowy) for (const y of [-12, -2, 7]) R(c, -5, y, 6, 2.5, "#4a3f38");
  if (snowy) {
    for (const [y, w] of [[2, 28], [-16, 23], [-34, 17]]) {
      P(c, [-w, y, 0, y - 30, w, y, w * 0.5, y - 4, 0, y + 3, -w * 0.5, y - 4], col);
      P(c, [-w * 0.45, y - 16, 0, y - 30, w * 0.45, y - 16, w * 0.18, y - 13, 0, y - 18, -w * 0.2, y - 12], "#f4fbff");
    }
  } else {
    for (const [x, y, r] of [[-15, -24, 15], [15, -26, 15], [0, -44, 18], [0, -26, 18]]) { E(c, x, y, r, r * 0.9, tone_(col, 0.8)); E(c, x - 3, y - 3, r * 0.75, r * 0.65, col); E(c, x - 6, y - 7, r * 0.3, r * 0.22, tone_(col, 1.35)); }
  }
}
function paintBush(c, col, berry) {
  for (const [x, y, r] of [[-14, 0, 14], [14, 1, 14], [0, -12, 17], [0, 3, 15]]) { E(c, x, y, r, r * 0.85, tone_(col, 0.78)); E(c, x - 2, y - 3, r * 0.75, r * 0.6, col); E(c, x - 5, y - 6, r * 0.28, r * 0.2, tone_(col, 1.35)); }
  for (const [x, y] of [[-17, -2], [-6, -16], [9, -11], [17, 3], [-3, 2], [6, -22]]) { E(c, x, y, 3.6, 3.6, berry); E(c, x - 1, y - 1, 1.2, 1.2, "#fff"); }
}
function paintRock(c, col) {
  P(c, [-27, 11, -22, -12, -6, -27, 13, -23, 27, -6, 24, 12], col);
  P(c, [-6, -27, 13, -23, 8, -8, -9, -10], tone_(col, 1.3));
  P(c, [13, -23, 27, -6, 24, 12, 6, 12, 8, -8], tone_(col, 0.7));
  L(c, [-9, -10, -14, 0, -8, 9], tone_(col, 0.6), 2);
}
function paintCrystal(c, col) {
  for (const [dx, h, w] of [[-15, 30, 8], [14, 36, 9], [0, 54, 11]]) {
    P(c, [dx - w, 8, dx - w, -h + 14, dx, -h, dx + w, -h + 14, dx + w, 8], col);
    P(c, [dx, -h, dx + w, -h + 14, dx + w, 8, dx, 8], tone_(col, 0.75));
    L(c, [dx - w * 0.5, -h + 18, dx - w * 0.5, -2], "#ffffff", 2);
  }
  E(c, 0, 10, 24, 6, tone_(col, 0.55));
}
function paintStump(c, col) {
  P(c, [-25, 12, -17, 4, -17, -20, 17, -20, 17, 4, 25, 12, 8, 9, 0, 13, -9, 9], col);
  for (const x of [-11, -2, 8]) L(c, [x, -12, x + 1, 4], tone_(col, 0.65), 2.5);
  E(c, 0, -20, 17, 9, "#e3bd84"); E(c, 0, -20, 11, 5.5, "#c39560"); E(c, 0, -20, 5, 2.5, "#e3bd84");
  P(c, [13, -8, 26, -16, 29, -11, 17, -2], col); E(c, 28, -15, 6, 4, "#6f9a45");
}
function paintShroom(c, col) {
  P(c, [-9, 12, -6, -18, 6, -18, 9, 12], "#f1e7d2"); P(c, [2, -18, 6, -18, 9, 12, 3, 12], "#d6c8ab");
  E(c, 0, -17, 25, 6, tone_(col, 0.55));
  c.fillStyle = col; c.beginPath(); c.ellipse(0, -18, 29, 26, 0, Math.PI, 0); c.fill();
  E(c, -10, -34, 8, 5, tone_(col, 1.35), -0.4);
  for (const [x, y, r] of [[-15, -25, 4], [8, -36, 4.5], [15, -24, 3.5], [-1, -23, 3]]) E(c, x, y, r, r * 0.8, "#fff6e8");
  E(c, 18, 8, 7, 5, col); R(c, 16, 9, 4, 6, "#f1e7d2");
}

// ---------------------------------------------------------------- creatures
function eyes(c, x, y, gap, col) { for (const s of [-1, 1]) { E(c, x + s * gap, y, 4, 4.4, col || "#fff"); E(c, x + s * gap, y + 0.8, 2, 2.4, "#161222"); E(c, x + s * gap - 0.8, y - 0.6, 0.9, 0.9, "#fff"); } }
const BEASTS = {
  burr(c, col) { // bristly boar
    for (let i = -3; i <= 3; i++) P(c, [i * 6 - 5, -20, i * 7, -34 - (3 - Math.abs(i)) * 3, i * 6 + 5, -20], tone_(col, 0.6));
    for (const x of [-15, 15]) R(c, x - 5, 0, 10, 12, tone_(col, 0.6), 4);
    E(c, 0, -9, 25, 18, col); E(c, 0, -4, 15, 11, tone_(col, 1.3)); E(c, 0, -2, 9, 6, "#e8a9a0"); for (const x of [-3, 3]) E(c, x, -2, 1.5, 2, "#7a3f45");
    for (const s of [-1, 1]) { P(c, [s * 8, 2, s * 17, -8, s * 12, 4], "#fff8e6"); P(c, [s * 13, -22, s * 23, -30, s * 21, -17], col); } eyes(c, 0, -16, 9);
  },
  toad(c, col) {
    for (const s of [-1, 1]) { E(c, s * 20, 4, 11, 8, tone_(col, 0.75), s * 0.5); E(c, s * 9, 10, 7, 4, tone_(col, 0.75)); }
    E(c, 0, -6, 24, 19, col); E(c, 0, 1, 17, 11, "#e9efb2"); L(c, [-15, -8, 0, -3, 15, -8], INK, 2);
    for (const s of [-1, 1]) E(c, s * 12, -23, 9, 9, col); eyes(c, 0, -24, 12, "#ffe45c");
    for (const [x, y] of [[-17, -8], [18, -5], [-4, -18]]) E(c, x, y, 3, 2.5, tone_(col, 0.7));
  },
  wolf(c, col) {
    P(c, [14, -4, 34, -22, 30, 2, 18, 8], tone_(col, 0.82));
    for (const x of [-13, 13]) R(c, x - 5, -2, 10, 15, tone_(col, 0.75), 4);
    E(c, 0, -7, 21, 15, col);
    for (const s of [-1, 1]) { P(c, [s * 5, -31, s * 19, -48, s * 19, -25], col); P(c, [s * 10, -32, s * 17, -42, s * 16, -29], "#c98a93"); }
    P(c, [-19, -26, -10, -38, 10, -38, 19, -26, 10, -12, -10, -12], col); P(c, [-9, -20, 9, -20, 4, -6, -4, -6], "#fff"); E(c, 0, -9, 4, 3, INK); eyes(c, 0, -26, 8, "#8fe3ff");
    for (const s of [-1, 1]) P(c, [s * 3, -7, s * 5, -1, s * 6, -8], "#fff");
  },
  imp(c, col) {
    for (const s of [-1, 1]) { P(c, [s * 10, -10, s * 36, -30, s * 30, -14, s * 34, -4, s * 20, -8, s * 12, 2], tone_(col, 0.55)); R(c, s * 8 - 4, 2, 8, 11, tone_(col, 0.7), 3); }
    E(c, 0, -5, 15, 14, col); E(c, 0, -25, 15, 13, col); E(c, 0, -2, 8, 8, "#ffb35c");
    for (const s of [-1, 1]) { P(c, [s * 6, -35, s * 17, -49, s * 14, -30], "#f2e3c2"); P(c, [s * 13, -28, s * 25, -30, s * 13, -20], col); }
    eyes(c, 0, -26, 6, "#ffe45c"); L(c, [-6, -18, 0, -15, 6, -18], INK, 2);
  },
  moth(c, col) {
    for (const s of [-1, 1]) { E(c, s * 22, -22, 17, 13, col, s * -0.5); E(c, s * 19, -4, 12, 10, tone_(col, 0.75), s * 0.5); E(c, s * 24, -23, 6, 5, "#6a4fd0"); E(c, s * 24, -23, 2.5, 2, "#ffe9a8"); L(c, [s * 4, -34, s * 10, -48, s * 16, -46], "#f3efff", 2.5); }
    E(c, 0, -10, 9, 18, "#5b4a8c"); for (const y of [-6, 2]) R(c, -8, y, 16, 3, "#8d79c9"); E(c, 0, -27, 11, 10, "#f3efff"); eyes(c, 0, -28, 5, "#b9a4ff");
  }
};

const PLANT_ART = { birch: c => paintTree(c, "#f0b637"), berry: c => paintBush(c, "#5c8a38", "#ff5d7a"), briar: c => paintBush(c, "#7d9a30", "#d9e86a"), stone: c => paintRock(c, "#a4a3b4"), stump: c => paintStump(c, "#8f5d31"),
  cap: c => paintShroom(c, "#e3589d"), reed: c => paintBush(c, "#62b889", "#fff2a8"), shell: c => paintRock(c, "#67a9a6"), lantern: c => paintShroom(c, "#58d8b0"),
  pine: c => paintTree(c, "#3f7f86", true), shard: c => paintCrystal(c, "#8fd8ff"), holly: c => paintBush(c, "#3f7f6c", "#e8455c"), drift: c => paintStump(c, "#8d7468"),
  snag: c => paintStump(c, "#453033"), obsid: c => paintCrystal(c, "#8a57dd"), ashcap: c => paintShroom(c, "#ff7a3d"), glow: c => paintBush(c, "#8c4430", "#ffc14d"),
  starcap: c => paintShroom(c, "#6b79ff"), prism: c => paintCrystal(c, "#ffc9ef"), echo: c => paintBush(c, "#4c51ab", "#aef5ff"), plinth: c => paintStump(c, "#585380") };
function foeSprite(kind, look, col) {
  return sprite("foe-" + kind, 80, 92, 40, 72, c => BEASTS[kind] ? BEASTS[kind](c, col) : PLANT_ART[kind](c));
}

// ---------------------------------------------------------------- guardians, each its own shape
const BOSS_ART = [
  c => { // Old Antler
    const col = "#a8682f";
    for (const s of [-1, 1]) { L(c, [s * 14, -66, s * 40, -90, s * 66, -92], "#f0e2bd", 9); L(c, [s * 34, -86, s * 34, -112], "#f0e2bd", 7); L(c, [s * 52, -91, s * 60, -110], "#f0e2bd", 6); P(c, [s * 20, -62, s * 44, -66, s * 26, -50], col); R(c, s * 22 - 9, -8, 18, 24, tone_(col, 0.65), 6); }
    E(c, 0, -20, 38, 30, col); E(c, 0, -12, 24, 20, "#d9a86a"); P(c, [-22, -70, 22, -70, 14, -28, 0, -20, -14, -28], col); E(c, 0, -30, 13, 10, "#6b3f22"); E(c, 0, -33, 6, 4, INK); eyes(c, 0, -53, 12, "#ffef7a");
    P(c, [-14, -68, 0, -82, 14, -68, 0, -62], tone_(col, 0.7));
  },
  c => { // The Mirelord: a vast crowned toad
    const col = "#3f9e74";
    for (const s of [-1, 1]) { E(c, s * 46, 4, 22, 15, tone_(col, 0.7), s * 0.5); for (let i = 0; i < 3; i++) E(c, s * (30 + i * 9), 15, 5, 4, tone_(col, 0.85)); }
    E(c, 0, -22, 52, 38, col); E(c, 0, -8, 38, 24, "#dfe6a6"); L(c, [-36, -26, -18, -14, 18, -14, 36, -26], INK, 3.5);
    for (const s of [-1, 1]) E(c, s * 26, -54, 17, 17, col); eyes(c, 0, -56, 26, "#ffe45c"); eyes(c, 0, -56, 26, "#ffe45c");
    P(c, [-16, -58, -20, -84, -7, -70, 0, -90, 7, -70, 20, -84, 16, -58], "#e8c24a"); E(c, 0, -65, 4, 4, "#ff5d7a");
    for (const [x, y, r] of [[-38, -24, 6], [40, -18, 5], [-30, -40, 4], [32, -42, 5]]) E(c, x, y, r, r * 0.8, tone_(col, 0.7));
  },
  c => { // Lampwidow: a spider carrying a stolen light
    const col = "#6d3f86";
    for (const s of [-1, 1]) for (const [y, x, fy] of [[-30, 58, -10], [-22, 64, 6], [-12, 56, 18], [-38, 46, -28]]) L(c, [s * 14, -22, s * x * 0.7, y - 20, s * x, fy], col, 6);
    E(c, 0, -52, 30, 28, col); E(c, 0, -52, 19, 18, "#ffd66b"); E(c, -5, -58, 7, 6, "#fff6d0"); L(c, [-19, -52, 19, -52], col, 3); L(c, [0, -70, 0, -34], col, 3);
    E(c, 0, -16, 24, 19, tone_(col, 0.8)); eyes(c, 0, -20, 8, "#ff6f91"); eyes(c, 0, -30, 14, "#ff6f91");
    for (const s of [-1, 1]) P(c, [s * 4, -4, s * 14, -8, s * 6, 10], "#f3e6ff");
  },
  c => { // Hoarfang
    const col = "#dce9fb";
    P(c, [24, -16, 68, -52, 58, -20, 70, -16, 34, 8], tone_(col, 0.8));
    for (const s of [-1, 1]) R(c, s * 22 - 10, -10, 20, 28, tone_(col, 0.75), 7);
    for (let i = 0; i < 12; i++) { const a = Math.PI + i * Math.PI / 11; P(c, [Math.cos(a - 0.18) * 30, -34 + Math.sin(a - 0.18) * 30, Math.cos(a) * 50, -34 + Math.sin(a) * 46, Math.cos(a + 0.18) * 30, -34 + Math.sin(a + 0.18) * 30], "#a9c6ec"); }
    E(c, 0, -28, 34, 28, col);
    for (const s of [-1, 1]) { P(c, [s * 8, -68, s * 30, -100, s * 32, -56], col); P(c, [s * 15, -70, s * 27, -88, s * 27, -64], "#d78f9d"); }
    P(c, [-32, -58, -18, -80, 18, -80, 32, -58, 16, -32, -16, -32], col); P(c, [-14, -48, 14, -48, 9, -22, -9, -22], "#fff"); E(c, 0, -44, 7, 5, INK); R(c, -10, -30, 20, 8, "#7c2f45", 3);
    for (const s of [-1, 1]) P(c, [s * 4, -30, s * 9, -12, s * 12, -31], "#fff"); eyes(c, 0, -58, 14, "#63d6ff");
  },
  c => { // Icebound King
    const col = "#5b9fe0";
    P(c, [-44, -54, 44, -54, 56, 14, -56, 14], "#27447c");
    for (const s of [-1, 1]) { P(c, [s * 26, -56, s * 54, -66, s * 58, -34, s * 34, -26], col); E(c, s * 50, -22, 13, 13, tone_(col, 1.2)); R(c, s * 16 - 9, -2, 18, 20, tone_(col, 0.65), 4); }
    P(c, [-30, -58, 30, -58, 24, 4, -24, 4], col); P(c, [0, -58, 30, -58, 24, 4, 0, 4], tone_(col, 0.8));
    E(c, 0, -70, 20, 18, "#cfe9ff"); P(c, [-20, -66, -16, -34, -8, -54, 0, -26, 8, -54, 16, -34, 20, -66, 0, -58], "#f4fbff"); eyes(c, 0, -72, 8, "#63d6ff");
    P(c, [-22, -82, -26, -110, -12, -94, 0, -116, 12, -94, 26, -110, 22, -82], "#ffd35a"); E(c, 0, -90, 4, 4, "#63d6ff");
  },
  c => { // Slagmaw: a molten worm rearing up
    const col = "#7a3326";
    E(c, -26, 4, 30, 17, tone_(col, 0.75)); E(c, 24, 6, 32, 15, col); E(c, 6, -12, 32, 24, tone_(col, 0.85)); E(c, -4, -34, 34, 26, col);
    for (const [x, y] of [[-26, 2], [26, 6], [20, -14]]) L(c, [x - 8, y, x, y - 5, x + 9, y + 2], "#ffb02e", 3);
    E(c, 0, -62, 40, 34, col); E(c, 0, -58, 29, 25, "#3a0f10"); E(c, 0, -52, 18, 14, "#ff8a1e"); E(c, 0, -50, 9, 7, "#ffe27a");
    for (let i = 0; i < 10; i++) { const a = i * 0.628; P(c, [Math.cos(a - 0.17) * 29, -58 + Math.sin(a - 0.17) * 25, Math.cos(a) * 17, -58 + Math.sin(a) * 15, Math.cos(a + 0.17) * 29, -58 + Math.sin(a + 0.17) * 25], "#f4e4c8"); }
    for (const s of [-1, 1]) { P(c, [s * 22, -86, s * 44, -108, s * 38, -76], "#3d1c1a"); E(c, s * 16, -90, 6, 5, "#ffe27a"); E(c, s * 16, -90, 2, 4, INK); }
  },
  c => { // Ashen Twins
    for (const [x, col, s] of [[-28, "#d8434f", -1], [28, "#8a8794", 1]]) {
      for (const k of [-1, 1]) R(c, x + k * 11 - 6, -4, 12, 20, tone_(col, 0.6), 4);
      P(c, [x - 20, 2, x - 14, -40, x + 14, -40, x + 20, 2], col); E(c, x, -52, 18, 17, tone_(col, 1.15));
      for (const k of [-1, 1]) P(c, [x + k * 6, -66, x + k * 24, -86, x + k * 17, -58], "#f0e2bd");
      eyes(c, x, -53, 7, "#ffe27a"); L(c, [x - 7, -43, x, -40, x + 7, -43], INK, 2.5);
      L(c, [x + s * 16, -26, x + s * 40, -52], "#5a3a28", 6); P(c, [x + s * 32, -54, x + s * 46, -72, x + s * 54, -46, x + s * 42, -44], "#cfd3de");
    }
    E(c, 0, -20, 6, 6, "#ffb02e");
  },
  c => { // The Hollow Colossus: your own shape, empty where the heart should be
    const col = "#635a86";
    for (const s of [-1, 1]) { R(c, s * 26 - 15, -14, 30, 34, tone_(col, 0.65), 8); E(c, s * 62, -30, 21, 22, col); E(c, s * 66, -34, 9, 9, tone_(col, 1.3)); P(c, [s * 34, -72, s * 68, -78, s * 70, -48, s * 46, -40], tone_(col, 0.85)); }
    P(c, [-52, -30, -40, -84, 2, -96, 46, -80, 54, -26, 26, 0, -30, -2], col); P(c, [2, -96, 46, -80, 54, -26, 26, 0, 14, -50], tone_(col, 0.75));
    E(c, 0, -46, 22, 22, "#0d0a18"); L(c, [-30, -66, -14, -56, -22, -44], "#2b2443", 3); L(c, [28, -22, 16, -32, 24, -42], "#2b2443", 3);
    E(c, 0, -100, 22, 20, tone_(col, 1.15)); eyes(c, 0, -100, 8, "#ff7ad9");
    P(c, [-48, -74, -34, -96, -12, -92, -22, -74], "#4d6b45");
  },
  c => { // The Unlit Lantern
    L(c, [0, -116, 0, -100], "#8a86b0", 5); E(c, 0, -118, 9, 7, "#8a86b0");
    P(c, [-36, -88, 0, -108, 36, -88], "#3d3769"); R(c, -30, -88, 60, 66, "#574fa8", 6); R(c, -22, -80, 44, 50, "#1c1740", 4);
    P(c, [-10, -38, -13, -56, -3, -52, 0, -74, 8, -55, 13, -60, 10, -38], "#8d5cf0"); P(c, [-4, -38, -5, -50, 1, -58, 6, -47, 4, -38], "#e3d2ff");
    for (const x of [-12, 12]) L(c, [x, -80, x, -30], "#574fa8", 4); P(c, [-34, -22, 34, -22, 22, -8, -22, -8], "#3d3769"); eyes(c, 0, -54, 10, "#ffffff");
    for (const [x, y] of [[-46, -50], [48, -66], [44, -20]]) { E(c, x, y, 7, 7, "#8d5cf0"); E(c, x, y, 3, 3, "#e3d2ff"); }
  },
  c => { // The Mason's Shadow
    const col = "#3c355f";
    P(c, [-40, 16, -30, -52, -16, -80, 16, -80, 32, -50, 44, 16, 26, 6, 14, 18, 0, 6, -14, 18, -26, 6], col); P(c, [4, -80, 16, -80, 32, -50, 44, 16, 26, 6, 14, -30], tone_(col, 0.7));
    E(c, 0, -76, 24, 24, col); E(c, 0, -72, 15, 17, "#0d0a18"); eyes(c, 0, -74, 6, "#cbb8ff");
    for (const s of [-1, 1]) P(c, [s * 20, -54, s * 46, -36, s * 40, -24, s * 22, -36], col);
    L(c, [44, -30, 58, -58], "#8a6448", 7); P(c, [52, -60, 62, -76, 70, -68, 62, -54], "#e7e9f5"); R(c, -56, -40, 18, 14, "#8a6448", 3); L(c, [-46, -26, -44, -34], col, 8);
  },
  c => { // The Pale Visitor
    const col = "#e6e2ff";
    c.strokeStyle = "#b9a4ff"; c.lineWidth = 5; c.beginPath(); c.ellipse(0, -96, 46, 40, 0, 0, 6.2832); c.stroke();
    for (const [x, t] of [[-34, 14], [-16, 22], [4, 16], [22, 24], [38, 10]]) L(c, [x * 0.5, -30, x, -6, x * 1.2, t], "#b9b2e8", 8);
    P(c, [-30, -16, -22, -88, 0, -108, 22, -88, 30, -16, 0, -28], col); P(c, [0, -108, 22, -88, 30, -16, 0, -28], "#c6c0ee");
    for (const s of [-1, 1]) L(c, [s * 20, -68, s * 46, -54, s * 56, -22], "#cfc9f6", 7);
    E(c, 0, -76, 13, 16, "#241b4d"); E(c, 0, -76, 6, 11, "#ff7ad9"); E(c, -2, -80, 2, 3, "#fff");
    for (const [x, y] of [[-12, -52], [11, -46], [-3, -38]]) { E(c, x, y, 5, 4, "#241b4d"); E(c, x, y, 2, 2, "#ff7ad9"); }
  }
];
const bossSprite = id => sprite("boss-" + id, 170, 152, 85, 126, BOSS_ART[id], 2.2);

// ---------------------------------------------------------------- the golem
function paintGolem(c, view) { // view: front, back or side (facing right)
  const stone = "#aab6d2", dark = "#7682a3", light = "#d3dcf0", side = view === "side", back = view === "back";
  const body = side ? [-17, 6, -20, -18, -10, -31, 8, -32, 19, -16, 16, 6] : [-23, -4, -18, -27, -4, -34, 17, -28, 24, -5, 13, 10, -13, 10];
  P(c, body, stone);
  P(c, side ? [6, -32, 19, -16, 16, 6, 6, 6, 8, -12] : [8, -31, 17, -28, 24, -5, 13, 10, 8, -8], dark);
  P(c, side ? [-10, -31, 8, -32, 6, -24, -8, -23] : [-18, -27, -4, -34, 8, -31, -2, -22, -13, -19], light);
  L(c, back ? [-12, -14, -2, -8, -6, 2] : [-18, -6, -12, -2, -14, 5], dark, 2); if (back) L(c, [6, -20, 12, -12, 8, -4], dark, 2);
  P(c, side ? [-21, -18, -10, -33, -1, -31, -6, -22, -13, -22, -15, -14] : [-25, -14, -20, -29, -5, -35, -7, -27, -13, -28, -12, -19, -19, -20, -20, -11], "#77a84a");
  E(c, side ? -10 : -15, -28, 4, 2.5, "#a6d16a");
  const hx = side ? 6 : 0;
  P(c, [hx - 12, -30, hx - 10, -43, hx - 2, -47, hx + 9, -44, hx + 12, -32, hx + 6, -27, hx - 7, -27], light);
  P(c, [hx + 3, -46, hx + 9, -44, hx + 12, -32, hx + 6, -27, hx + 5, -38], stone);
  if (back) { // a rune and a ridge of crystal, so the golem is recognisable walking away
    L(c, [-1, -22, 5, -14, -1, -6, -7, -14, -1, -22], "#63ffe2", 2.6); E(c, -1, -14, 2.2, 2.2, "#eafffb");
    for (const [x, h] of [[11, 12], [17, 8]]) { P(c, [x - 4, -24, x, -24 - h, x + 4, -23], "#4ff0d8"); P(c, [x, -24 - h, x + 4, -23, x, -23], "#2aa999"); }
  }
  if (!back) { R(c, side ? hx - 1 : -9, -40, side ? 13 : 18, 7, "#2a3046", 3); for (const x of side ? [hx + 7] : [-4, 4]) E(c, x, -36.5, 2.4, 2.4, "#63ffe2"); }
  P(c, [hx - 4, -47, hx - 1, -54, hx + 3, -46], "#77a84a"); E(c, hx + 2, -55, 3, 2, "#a6d16a");
}
const golemSprite = view => sprite("golem-" + view, 64, 68, 32, 54, c => paintGolem(c, view));

// ---------------------------------------------------------------- weapons
const WEAPON_TINT = { hatchet: "#c3c8d4", antler: "#f0e2bd", heron: "#7fd1a8", lamp: "#ffd66b", fang: "#bfe6ff", crown: "#8fc4ff", slag: "#ff8a3d", twin: "#ff6470", heartwood: "#a58be0", lantern: "#b98cff", chisel: "#eef0ff", pale: "#ffc9ef" };
function paintWeapon(c, id, t, z) {
  const tint = WEAPON_TINT[id], len = 22 + z * 2, wood = z > 2 ? "#4a2f3a" : "#8a5a34";
  R(c, -6, -2.6, len + 4, 5.2, wood, 2); R(c, 1, -3, 4, 6, "#d9b25f"); E(c, -7, 0, 3.4, 3.4, "#d9b25f");
  if (t === "cleave") {
    P(c, [len - 10, -3, len - 5, -15, len + 6, -13, len + 10, -1, len + 5, 7, len - 2, 3], tint);
    L(c, [len - 3, -12, len + 6, -10, len + 8, -1], "#ffffff", 1.6);
    if (z > 1) P(c, [len - 8, 3, len - 5, 12, len - 1, 3], tone_(tint, 0.7));
  } else if (t === "pierce") {
    P(c, [len - 4, -7, len + 17, 0, len - 4, 7, len, 0], tint); L(c, [len + 1, -1, len + 13, 0], "#ffffff", 1.4);
    if (z > 1) for (const s of [-1, 1]) P(c, [len - 6, s * 3, len - 12, s * 9, len - 1, s * 3], tone_(tint, 0.7));
  } else {
    R(c, len - 8, -11, 17, 22, tint, 4); R(c, len - 8, -11, 5, 22, tone_(tint, 0.65), 3); R(c, len + 3, -8, 3, 16, tone_(tint, 1.4), 2);
    if (z > 1) for (const s of [-1, 1]) P(c, [len - 3, s * 11, len + 1, s * 17, len + 5, s * 11], "#f1f3fa");
  }
}
const weaponSprite = (id, t, z) => sprite("w-" + id, 60, 42, 14, 21, c => paintWeapon(c, id, t, z), 1.4);

// ---------------------------------------------------------------- scenery
const chestSprite = () => sprite("chest", 48, 40, 24, 26, c => {
  R(c, -18, -8, 36, 20, "#a9602c", 3); c.fillStyle = "#cd8440"; c.beginPath(); c.ellipse(0, -8, 18, 12, 0, Math.PI, 0); c.fill();
  for (const x of [-13, 9]) { R(c, x, -18, 4, 30, "#ffcf4d", 1); } R(c, -18, -9, 36, 4, "#ffcf4d"); R(c, -5, -8, 10, 10, "#ffe590", 2); E(c, 0, -3, 2, 2.5, INK);
});
const springSprite = () => sprite("spring", 140, 96, 70, 46, c => {
  E(c, 0, 8, 62, 40, "#585a75"); E(c, 0, 2, 58, 36, "#8b8fae"); E(c, 0, 0, 46, 28, "#1c9ea6"); E(c, -5, -3, 36, 20, "#2fd4c8"); E(c, -14, -8, 14, 7, "#8ff5e6");
  for (let i = 0; i < 10; i++) { const a = i * 0.628 + 0.2; E(c, Math.cos(a) * 53, 1 + Math.sin(a) * 33, 10, 7, i % 2 ? "#a2a6c2" : "#73769a"); }
});
/* Things growing in the wilds between routes, two or three per area. */
const WILD_ART = [
  [c => paintTree(c, "#4f7c37"), c => paintTree(c, "#69903a"), c => paintBush(c, "#41632c", "#d8e06a")],
  [c => { L(c, [0, 14, -2, -24, -16, -40], "#1f4044", 7); L(c, [-1, -14, 14, -30], "#1f4044", 5); E(c, 14, -32, 7, 5, "#3c9a82"); E(c, -16, -42, 9, 6, "#3c9a82"); },
   c => { E(c, 0, 8, 24, 7, "#2b6f66"); for (const [x, h] of [[-10, 28], [0, 40], [9, 24]]) { L(c, [x, 8, x + 2, 8 - h], "#5fa56f", 3); R(c, x - 1, 6 - h, 6, 13, "#8a5a3c", 3); } },
   c => paintShroom(c, "#3f8f8a")],
  [c => paintTree(c, "#5d8b9c", true), c => paintRock(c, "#aebfd4"), c => paintCrystal(c, "#b9d8f0")],
  [c => paintRock(c, "#4e333d"), c => { P(c, [-20, 12, -8, -44, 0, -14, 9, -34, 20, 12], "#3c2630"); L(c, [-7, -20, -2, -4, -8, 10], "#ff7a2a", 3); }, c => { E(c, 0, 4, 22, 10, "#7a2618"); E(c, 0, 3, 14, 6, "#ff7a2a"); E(c, -3, 2, 6, 3, "#ffd45c"); }],
  [c => paintCrystal(c, "#3d3a75"), c => { P(c, [-20, -6, -8, -18, 16, -14, 22, -2, 4, 14, -10, 8], "#2c2855"); P(c, [-20, -6, -8, -18, 16, -14, 2, -8], "#46407c"); },
   c => { P(c, [0, -16, 3, -3, 14, 0, 3, 3, 0, 16, -3, 3, -14, 0, -3, -3], "#b9b2ff"); }]
];
const wildSprite = (z, i) => sprite("wild-" + z + "-" + i, 80, 92, 40, 72, WILD_ART[z][i], z === 4 && i === 2 ? 0 : 1.4);

/** A repeating ground texture for each area. */
const TILES = [];
function groundTile(g, z, base) {
  if (TILES[z]) return TILES[z];
  const size = 240, c = document.createElement("canvas"); c.width = c.height = size * 2;
  const x = c.getContext("2d"); x.scale(2, 2); x.fillStyle = base; x.fillRect(0, 0, size, size);
  let seed = 11 + z * 97; const r = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
  const scatter = (n, fn) => { for (let i = 0; i < n; i++) { const px = r() * size, py = r() * size, v = r(); for (const dx of [-size, 0, size]) for (const dy of [-size, 0, size]) fn(px + dx, py + dy, v); } };
  scatter(16, (px, py, v) => E(x, px, py, 14 + v * 26, 9 + v * 14, v < 0.5 ? tone_(base, 0.95) : tone_(base, 1.05)));
  if (z === 0) { scatter(46, (px, py, v) => L(x, [px - 4, py - 5, px, py, px + 1, py - 7, px, py, px + 5, py - 4], v < 0.6 ? "#6f8338" : "#b3c468", 1.6)); scatter(8, (px, py, v) => { const col = v < 0.5 ? "#fff3c4" : "#ff9fb0"; for (let k = 0; k < 5; k++) E(x, px + Math.cos(k * 1.26) * 3, py + Math.sin(k * 1.26) * 3, 2, 2, col); E(x, px, py, 1.6, 1.6, "#e9a626"); }); }
  if (z === 1) { scatter(10, (px, py, v) => { E(x, px, py, 11 + v * 7, 7 + v * 4, "#2f6660"); E(x, px - 1, py - 1, 9 + v * 6, 5 + v * 3, "#5aa57c"); L(x, [px, py, px + 9 + v * 5, py - 3], "#2f6660", 1.5); }); scatter(26, (px, py, v) => E(x, px, py, 1.5 + v * 2, 1.5 + v * 2, "#9ff0d0")); }
  if (z === 2) { scatter(34, (px, py, v) => { L(x, [px - 3, py, px + 3, py], "#ffffff", 1.3); L(x, [px, py - 3, px, py + 3], "#ffffff", 1.3); }); scatter(14, (px, py, v) => L(x, [px - 12, py, px - 4, py - 3, px + 10, py - 1], "#a5c2da", 2)); }
  if (z === 3) { scatter(16, (px, py, v) => { L(x, [px - 14, py - 4, px - 3, py + 1, px + 2, py - 7, px + 13, py + 3], "#4a333c", 2.2); if (v > 0.65) L(x, [px - 3, py + 1, px + 2, py - 7], "#ff8a2a", 1.8); }); scatter(30, (px, py, v) => E(x, px, py, 1 + v * 1.8, 1 + v * 1.8, "#9a7a80")); }
  if (z === 4) { scatter(36, (px, py, v) => { E(x, px, py, 0.8 + v * 1.4, 0.8 + v * 1.4, v > 0.8 ? "#ffd9f4" : "#c9c2ff"); }); scatter(7, (px, py, v) => { x.strokeStyle = "rgba(160,150,235,.4)"; x.lineWidth = 1.5; x.beginPath(); x.ellipse(px, py, 16 + v * 20, 10 + v * 12, 0, 0, 6.2832); x.stroke(); }); }
  const pat = g.createPattern(c, "repeat");
  pat.setTransform(new DOMMatrix([0.5, 0, 0, 0.5, 0, 0]));
  return TILES[z] = pat;
}

// ---------------------------------------------------------------- weather
const MOTES = Array.from({ length: 34 }, (_, i) => ({ x: (i * 0.6180339) % 1, y: (i * 0.4142135) % 1, v: 0.6 + (i % 7) / 10 }));
function drawWeather(g, z, t, W, H, camX, camY) {
  for (let i = 0; i < MOTES.length; i++) {
    const m = MOTES[i], wrap = (v, n) => ((v % n) + n) % n;
    const drift = [[14, 22], [4, -6], [10, 46], [6, -38], [3, -8]][z];
    const x = wrap(m.x * W + t * drift[0] * m.v + Math.sin(t + i) * 12 - camX * 0.3, W), y = wrap(m.y * H + t * drift[1] * m.v - camY * 0.3, H);
    if (z === 0) { if (i % 2) continue; g.save(); g.translate(x, y); g.rotate(t * m.v + i); E(g, 0, 0, 5, 2.6, i % 4 ? "rgba(240,182,55,.8)" : "rgba(220,120,50,.8)"); g.restore(); }
    else if (z === 1) { if (i % 2) continue; const a = 0.5 + 0.5 * Math.sin(t * 2 + i * 3); E(g, x, y, 5, 5, "rgba(170,255,190," + a * 0.18 + ")"); E(g, x, y, 1.8, 1.8, "rgba(220,255,210," + a + ")"); }
    else if (z === 2) E(g, x, y, 1.4 + m.v, 1.4 + m.v, "rgba(255,255,255,.85)");
    else if (z === 3) { if (i % 2) continue; E(g, x, y, 1.6 + m.v, 1.6 + m.v, i % 4 ? "rgba(255,150,50,.85)" : "rgba(255,220,110,.85)"); }
    else { const a = 0.35 + 0.35 * Math.sin(t + i); E(g, x, y, 1.6, 1.6, "rgba(215,205,255," + a + ")"); }
  }
}
