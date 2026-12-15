"use strict";
/* Stonewake: an original open-world auto-battler. Simulation first, drawing second. */

const TYPES = { cleave: { name: "Cleave", icon: "🪓", col: "#ff9f43" }, pierce: { name: "Pierce", icon: "🗡️", col: "#6fd6ff" }, crush: { name: "Crush", icon: "🔨", col: "#d59bff" } };
const CD = { cleave: 1.0, pierce: 0.7, crush: 1.5 };
const WORLD = { w: 1800, h: 4800, top: -1200 };
const RIDGES = [3600, 2400, 1200, 0];
const ZONES = [
  { name: "Birchwood", y0: 3600, y1: 4800, ground: "#8a9a4b", speck: "#a4b25c", wild: "#3f5630", prop: "#2f4524", need: 0 },
  { name: "Glowmire", y0: 2400, y1: 3600, ground: "#3f7a70", speck: "#56948a", wild: "#17333d", prop: "#245a5c", need: 1 },
  { name: "Frostfell", y0: 1200, y1: 2400, ground: "#c3d8e8", speck: "#e6f2fa", wild: "#5c7590", prop: "#7d98b0", need: 3 },
  { name: "Cinder Reach", y0: 0, y1: 1200, ground: "#6b5058", speck: "#85636a", wild: "#2a1a22", prop: "#8a3b26", need: 5 },
  { name: "Starless Vault", y0: -1200, y1: 0, ground: "#3b3668", speck: "#8f86d8", wild: "#0d0b1f", prop: "#2b2752", need: 7 }
];

/* The mountain is a network of routes. Points are [x, y, clearing radius, zone]. */
const PT = {
  // Birchwood: two ways round to the Antler, plus side groves
  start: [900, 4600, 170, 0], w1: [420, 4520, 110, 0], w2: [260, 4150, 130, 0], w3: [640, 3990, 100, 0],
  e1: [1380, 4540, 110, 0], e2: [1540, 4180, 130, 0], e3: [1150, 4000, 100, 0], antler: [900, 3800, 190, 0],
  nook0: [110, 3800, 110, 0], grove0: [1640, 3780, 120, 0], gate0: [900, 3660, 0, 0],
  // Glowmire: a forked bog
  mspring: [900, 3420, 150, 1], mw: [520, 3320, 100, 1], mire: [300, 3060, 210, 1], mmid: [1180, 3140, 120, 1],
  me: [1520, 3380, 120, 1], mne: [1540, 2980, 110, 1], widow: [1500, 2640, 210, 1], mc: [850, 2900, 110, 1],
  mnw: [480, 2700, 130, 1], nook1: [140, 2540, 110, 1], mtop: [520, 2510, 0, 1],
  // Frostfell: switchbacks
  fspring: [560, 2220, 150, 2], f1: [1050, 2180, 110, 2], hoar: [1490, 1930, 210, 2], fw: [220, 1980, 120, 2],
  king: [320, 1500, 210, 2], f2: [940, 1780, 120, 2], f3: [650, 1520, 100, 2], f4: [1350, 1580, 120, 2],
  nook2: [1660, 1350, 110, 2], ftop: [1280, 1330, 90, 2], nook2b: [770, 1300, 110, 2],
  // Cinder Reach
  cspring: [1240, 1030, 140, 3], c1: [700, 1060, 110, 3], slag: [300, 780, 210, 3], twins: [1500, 560, 210, 3],
  ce: [1580, 900, 100, 3], c2: [780, 720, 120, 3], c3: [1100, 470, 120, 3], colossus: [900, 230, 190, 3],
  nook3: [180, 270, 130, 3], nook3b: [1630, 160, 120, 3],
  // Starless Vault: a ring around the Visitor
  vspring: [900, -160, 140, 4], vw: [380, -230, 110, 4], lantern: [360, -520, 210, 4], ve: [1430, -240, 110, 4],
  shade: [1440, -650, 210, 4], vnw: [380, -930, 130, 4], vne: [1420, -1020, 120, 4], visitor: [900, -940, 220, 4],
  vmid: [900, -520, 130, 4]
};
/* Paths: [from, to, half width, zone that must be open (gates only)] */
const PATHS = [
  ["start","w1"], ["w1","w2"], ["w2","w3"], ["w3","antler"], ["start","e1"], ["e1","e2"], ["e2","e3"], ["e3","antler"],
  ["w2","nook0",60], ["e2","grove0",60], ["antler","gate0",100], ["gate0","mspring",90,1],
  ["mspring","mw"], ["mw","mire"], ["mspring","mmid"], ["mmid","me",60], ["mmid","mne"], ["mne","widow"], ["mmid","mc"],
  ["mc","mnw"], ["mire","mnw"], ["mnw","nook1",60], ["mnw","mtop",90], ["mtop","fspring",90,2],
  ["fspring","f1"], ["f1","hoar"], ["fspring","fw"], ["fw","king"], ["f1","f2"], ["f2","f3"], ["f3","king"], ["f2","f4"],
  ["hoar","f4"], ["f4","nook2",60], ["f4","ftop"], ["f3","nook2b",60], ["ftop","cspring",90,3],
  ["cspring","c1"], ["c1","slag"], ["cspring","ce"], ["ce","twins"], ["c1","c2"], ["c2","c3"], ["twins","c3"], ["c3","colossus"],
  ["slag","nook3",65], ["twins","nook3b",60], ["colossus","vspring",90,4],
  ["vspring","vw"], ["vw","lantern"], ["vspring","ve"], ["ve","shade"], ["vspring","vmid"], ["vmid","visitor"],
  ["lantern","vnw"], ["vnw","visitor"], ["shade","vne"], ["vne","visitor"]
].map(([a, b, w, gate]) => ({ a, b, w: w || 82, gate: gate || 0 }));
const NOOKS = ["nook0","grove0","me","nook1","nook2","nook2b","nook3","nook3b","vnw","vne","e1","w1"];

/* Guardians, in order. Each drops its own weapon and gets tougher every rematch. */
const BOSSES = [
  { n: "Old Antler",        z: 0, at: "antler",   hp: 650,     dmg: 11,   weak: "cleave", col: "#b5763a", weapon: "antler" },
  { n: "The Mirelord",      z: 1, at: "mire",     hp: 2600,    dmg: 34,   weak: "cleave", col: "#3fa37a", weapon: "heron" },
  { n: "Lampwidow",         z: 1, at: "widow",    hp: 4500,    dmg: 46,   weak: "pierce", col: "#b055c8", weapon: "lamp" },
  { n: "Hoarfang",          z: 2, at: "hoar",     hp: 16000,   dmg: 130,  weak: "crush",  col: "#cfe6ff", weapon: "fang" },
  { n: "Icebound King",     z: 2, at: "king",     hp: 26000,   dmg: 170,  weak: "cleave", col: "#5aa0e0", weapon: "crown" },
  { n: "Slagmaw",           z: 3, at: "slag",     hp: 80000,   dmg: 450,  weak: "pierce", col: "#e05a2a", weapon: "slag" },
  { n: "Ashen Twins",       z: 3, at: "twins",    hp: 120000,  dmg: 560,  weak: "cleave", col: "#d8434f", weapon: "twin" },
  { n: "The Hollow Colossus", z: 3, at: "colossus", hp: 300000, dmg: 1100, weak: null,    col: "#4a3d6e", weapon: "heartwood", final: true },
  { n: "The Unlit Lantern", z: 4, at: "lantern",  hp: 600000,  dmg: 2200, weak: "pierce", col: "#6a5fd0", weapon: "lantern" },
  { n: "The Mason's Shadow",z: 4, at: "shade",    hp: 850000,  dmg: 2600, weak: "crush",  col: "#57507f", weapon: "chisel" },
  { n: "The Pale Visitor",  z: 4, at: "visitor",  hp: 2200000, dmg: 4000, weak: null,     col: "#e8e4ff", weapon: "pale", final: true }
].map((b, i) => Object.assign(b, { id: i, x: PT[b.at][0], y: PT[b.at][1], resist: b.z < 3 || !b.weak ? null : b.weak === "cleave" ? "crush" : b.weak === "crush" ? "pierce" : "cleave" }));

/* Attack = base x level. You gain a level each time its guardian falls. */
const WEAPONS = {
  hatchet:   { n: "Flint Hatchet",   t: "cleave", z: 0, base: 8,    boss: -1 },
  antler:    { n: "Antler Spear",    t: "pierce", z: 0, base: 12,   boss: 0 },
  heron:     { n: "Mire Maul",       t: "crush",  z: 1, base: 60,   boss: 1 },
  lamp:      { n: "Widow Glaive",    t: "cleave", z: 1, base: 55,   boss: 2 },
  fang:      { n: "Hoarfang Pike",   t: "pierce", z: 2, base: 130,  boss: 3 },
  crown:     { n: "King's Mallet",   t: "crush",  z: 2, base: 340,  boss: 4 },
  slag:      { n: "Slag Fang",       t: "pierce", z: 3, base: 500,  boss: 5 },
  twin:      { n: "Twin Axe",        t: "cleave", z: 3, base: 900,  boss: 6 },
  heartwood: { n: "Colossus Fist",   t: "crush",  z: 3, base: 2200, boss: 7 },
  lantern:   { n: "Lantern Needle",  t: "pierce", z: 4, base: 2400, boss: 8 },
  chisel:    { n: "Maren's Chisel",  t: "cleave", z: 4, base: 4200, boss: 9 },
  pale:      { n: "Pale Anvil",      t: "crush",  z: 4, base: 9000, boss: 10 }
};
for (const w of Object.values(WEAPONS)) w.cd = CD[w.t];

// Per-zone scale for ordinary foes: health, attack / health / regen bonus, damage, coins, armour sold.
const Z = {
  hp: [40, 220, 1100, 5000, 22000], atk: [1, 3, 9, 28, 90], life: [5, 18, 60, 200, 650], regen: [1, 2, 3, 8, 18],
  dmg: [5, 20, 75, 260, 850], coin: [3, 10, 30, 90, 250], armour: [1, 4, 12, 40, 130]
};
/* How likely each bonus is. Speed is always rare; regen is rarest at the start. */
const REGEN_ODDS = [0.03, 0.06, 0.09, 0.1, 0.1], SPEED_ODDS = 0.02, SPEED_MAX = 160;
function rollBonus(z, rnd) {
  const r = rnd();
  if (r < SPEED_ODDS) return { give: "speed", amt: 1 };
  if (r < SPEED_ODDS + REGEN_ODDS[z]) return { give: "regen", amt: Z.regen[z] };
  const q = rnd();
  if (q < 0.46) return { give: "life", amt: Z.life[z] };
  return { give: ["cleave", "pierce", "crush"][Math.min(2, Math.floor((q - 0.46) / 0.18))], amt: Z.atk[z] };
}

/* What a foe looks like and what it is weak to. Bonuses are rolled once per spawn point.
   Weakness follows the weapons: the Flint Hatchet (cleave) is all you have in Birchwood, so
   everything there is weak to cleave or to nothing. Pierce foes appear on the approach to Old
   Antler (who drops the first spear), crush foes on the approach to the Mirelord (the first
   maul). Resistances are rare and only turn up from Frostfell on. */
const KINDS = {
  birch:   { z: 0, look: "tree",    hp: 1,    weak: "cleave", resist: null, col: "#e8b33c" },
  stump:   { z: 0, look: "stump",   hp: 1.3,  weak: "cleave", resist: null, col: "#8b5a2b" },
  stone:   { z: 0, look: "rock",    hp: 1.6,  weak: null,     resist: null, col: "#9a9aa8" },
  berry:   { z: 0, look: "bush",    hp: 1.1,  weak: null,     resist: null, col: "#557a34" },
  burr:    { z: 0, look: "beast",   hp: 1.2,  weak: "cleave", resist: null, col: "#a5683a", enemy: true },
  briar:   { z: 0, look: "bush",    hp: 1.1,  weak: "pierce", resist: null, col: "#8fae3a" },
  cap:     { z: 1, look: "shroom",  hp: 1,    weak: "cleave", resist: null, col: "#e0589b" },
  reed:    { z: 1, look: "bush",    hp: 1,    weak: null,     resist: null, col: "#7fd19b" },
  lantern: { z: 1, look: "shroom",  hp: 1.2,  weak: "pierce", resist: null, col: "#8ef0c0" },
  toad:    { z: 1, look: "beast",   hp: 1.3,  weak: "pierce", resist: null, col: "#6fbf4a", enemy: true },
  shell:   { z: 1, look: "rock",    hp: 1.5,  weak: "crush",  resist: null, col: "#6aa0a0" },
  pine:    { z: 2, look: "tree",    hp: 1,    weak: "cleave", resist: null, col: "#5f8f9a" },
  shard:   { z: 2, look: "crystal", hp: 1.4,  weak: "crush",  resist: "cleave", col: "#8fd8ff" },
  holly:   { z: 2, look: "bush",    hp: 1.1,  weak: "pierce", resist: null, col: "#4d8a78" },
  drift:   { z: 2, look: "stump",   hp: 1.2,  weak: null,     resist: null, col: "#a68a78" },
  wolf:    { z: 2, look: "beast",   hp: 1.3,  weak: "pierce", resist: null, col: "#e8eef8", enemy: true },
  snag:    { z: 3, look: "stump",   hp: 1,    weak: "cleave", resist: null, col: "#3a2a2a" },
  obsid:   { z: 3, look: "crystal", hp: 1.4,  weak: "crush",  resist: "cleave", col: "#7a4ad0" },
  ashcap:  { z: 3, look: "shroom",  hp: 1.1,  weak: null,     resist: null, col: "#ff7a45" },
  glow:    { z: 3, look: "bush",    hp: 1.1,  weak: "pierce", resist: null, col: "#c9633a" },
  imp:     { z: 3, look: "beast",   hp: 1.3,  weak: "pierce", resist: "crush", col: "#ff5a4a", enemy: true },
  starcap: { z: 4, look: "shroom",  hp: 1,    weak: "cleave", resist: null, col: "#6f7bff" },
  prism:   { z: 4, look: "crystal", hp: 1.3,  weak: "crush",  resist: "cleave", col: "#ffd9f4" },
  echo:    { z: 4, look: "bush",    hp: 1.1,  weak: "pierce", resist: null, col: "#4a4fa8" },
  plinth:  { z: 4, look: "stump",   hp: 1.2,  weak: null,     resist: null, col: "#55507a" },
  moth:    { z: 4, look: "beast",   hp: 1.3,  weak: "pierce", resist: null, col: "#cfc8ff", enemy: true }
};

/* Where things spawn: [kind, from, to, how far along (0..1), count, shape].
   Shapes: line = single file along the route, ring = a cluster, wall = side by side across it. */
const GROUPS = [
  // Birchwood: the west way is all birch and stumps, the east way is stone, berries and burrs
  ["birch", "w1", "w2", 0.5, 4, "line"], ["stump", "w2", "w3", 0.45, 3, "ring"],
  ["stone", "e1", "e2", 0.5, 3, "ring"], ["berry", "e2", "e3", 0.2, 3, "wall"], ["burr", "e2", "e3", 0.62, 2, "ring"],
  ["briar", "w3", "antler", 0.3, 3, "line"], ["briar", "e3", "antler", 0.3, 3, "line"],
  // Glowmire
  ["cap", "mspring", "mmid", 0.5, 3, "line"], ["reed", "mmid", "mne", 0.3, 4, "ring"], ["toad", "mmid", "mne", 0.75, 3, "ring"],
  ["lantern", "mmid", "mc", 0.5, 3, "line"], ["cap", "mc", "mnw", 0.5, 3, "ring"], ["reed", "mne", "widow", 0.4, 3, "wall"],
  ["shell", "mw", "mire", 0.35, 3, "ring"], ["shell", "mire", "mnw", 0.55, 3, "ring"], ["toad", "mspring", "mw", 0.5, 2, "ring"],
  ["lantern", "mnw", "mtop", 0.5, 3, "line"],
  // Frostfell
  ["pine", "fspring", "f1", 0.5, 4, "line"], ["holly", "f1", "f2", 0.5, 3, "ring"], ["wolf", "f1", "hoar", 0.4, 3, "ring"],
  ["shard", "fspring", "fw", 0.5, 3, "ring"], ["drift", "fw", "king", 0.4, 3, "line"], ["pine", "f2", "f3", 0.5, 3, "ring"],
  ["wolf", "f3", "king", 0.4, 2, "ring"], ["shard", "hoar", "f4", 0.5, 3, "wall"], ["holly", "f2", "f4", 0.5, 3, "line"],
  ["drift", "f4", "ftop", 0.5, 3, "ring"],
  // Cinder Reach
  ["snag", "cspring", "c1", 0.5, 4, "line"], ["glow", "c1", "slag", 0.4, 3, "ring"], ["ashcap", "cspring", "ce", 0.62, 3, "wall"],
  ["imp", "ce", "twins", 0.4, 3, "ring"], ["obsid", "c1", "c2", 0.5, 3, "ring"], ["snag", "c2", "c3", 0.5, 3, "line"],
  ["glow", "twins", "c3", 0.5, 3, "ring"], ["imp", "c3", "colossus", 0.3, 2, "ring"], ["ashcap", "c1", "slag", 0.12, 3, "ring"],
  // Starless Vault
  ["starcap", "vspring", "vw", 0.5, 3, "line"], ["moth", "vw", "lantern", 0.3, 3, "ring"], ["echo", "vspring", "ve", 0.5, 3, "ring"],
  ["prism", "ve", "shade", 0.45, 3, "wall"], ["plinth", "vspring", "vmid", 0.68, 3, "line"], ["starcap", "lantern", "vnw", 0.5, 3, "ring"],
  ["moth", "shade", "vne", 0.5, 3, "ring"], ["echo", "vmid", "visitor", 0.4, 3, "line"], ["plinth", "vnw", "visitor", 0.5, 3, "ring"]
];
/** Positions for one group, as [x, y] pairs. */
function groupSpots(g) {
  const [, a, b, t, n, shape] = g, [ax, ay] = PT[a], [bx, by] = PT[b], len = dist(ax, ay, bx, by);
  const ux = (bx - ax) / len, uy = (by - ay) / len, cx = ax + (bx - ax) * t, cy = ay + (by - ay) * t, out = [];
  for (let i = 0; i < n; i++) {
    const o = i - (n - 1) / 2;
    if (shape === "line") out.push([cx + ux * o * 58, cy + uy * o * 58]);
    else if (shape === "wall") out.push([cx - uy * o * 58, cy + ux * o * 58]);
    else { const ang = i / n * 6.2832 + 0.5; out.push([cx + Math.cos(ang) * 40, cy + Math.sin(ang) * 40]); }
  }
  return out;
}

/* The story, told one memory at a time. Index 0 to 6 follow the shards. */
const STORY = [
  ["First memory", "Hands. A chisel. Someone humming. \"Wake gently, little mountain.\" The woman who carved you was called Maren."],
  ["Second memory", "Maren set a warm stone in your chest, and taught you to carry water across the valley without spilling it."],
  ["Third memory", "The villagers were afraid of you. Maren told them a mountain that has learned to be gentle is safer than one that has not."],
  ["Fourth memory", "The year the sun went thin, something pale came down from above the summit. Where it walked, the frost stayed."],
  ["Fifth memory", "Maren climbed to shut the door it came through. She told you to stay. You followed her."],
  ["Sixth memory", "The door would not close from outside. Someone had to hold it from within."],
  ["Last memory", "She broke your heart into seven pieces so that you would sleep, and not follow her through. She said she was sorry."],
  ["The door", "The Colossus had your shape. It was the first golem Maren carved, left to guard the door, and it guarded too well. Behind it, the sky is open. Maren may still be in there."],
  ["The Unlit Lantern", "Its light was hers. Scratched inside the glass: \"Day 40. Still holding. I hope it is spring down there.\""],
  ["The Mason's Shadow", "It moved as she moved, but it was only what the dark remembered of her. From deeper in, a tired voice: \"Little mountain? I told you to sleep.\""],
  ["Home", "The Visitor breaks like thin ice. This time there are two of you to pull the door shut, and you both stand on the right side of it. Maren is humming."]
];
/** Which story entries this save has reached. */
function memories() {
  const out = [];
  for (let i = 0; i < shards(); i++) out.push(i);
  if (won()) out.push(7);
  if (S.bk[8]) out.push(8);
  if (S.bk[9]) out.push(9);
  if (ended()) out.push(10);
  return out;
}

// ---------------------------------------------------------------- state
let S;
let nodes = [], chests = [], fx = [];
let hero, input = { x: 0, y: 0 }, events = [];
const SPRINGS = ["start", "mspring", "fspring", "cspring", "vspring"].map((k, z) => ({ x: PT[k][0], y: PT[k][1], z }));

function mulberry(a) { return () => { a |= 0; a = a + 0x6D2B79F5 | 0; let t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }; }
const dist = (ax, ay, bx, by) => Math.hypot(ax - bx, ay - by);
const clamp = (v, a, b) => v < a ? a : v > b ? b : v;

// ---------------------------------------------------------------- the routes
const shards = () => S.bk.slice(0, 7).filter(k => k > 0).length;
const won = () => S.bk[7] > 0;
const ended = () => S.bk[10] > 0;
const zoneOpen = z => z === 4 ? won() : shards() >= ZONES[z].need;
const gateOpen = i => zoneOpen(i + 1);
const zoneAt = y => y >= 3600 ? 0 : y >= 2400 ? 1 : y >= 1200 ? 2 : y >= 0 ? 3 : 4;

/** Nearest point on a path's centre line. */
function onPath(p, x, y) {
  const [ax, ay] = PT[p.a], [bx, by] = PT[p.b], dx = bx - ax, dy = by - ay;
  const t = clamp(((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy), 0, 1);
  return [ax + dx * t, ay + dy * t];
}
/** Keep something on the routes; slides along the edge of the nearest one. */
function keepOnPath(o, r) {
  let best = null, gap = 1e9;
  const tryShape = (cx, cy, rad) => {
    const room = Math.max(4, rad - r * 0.6), d = Math.hypot(o.x - cx, o.y - cy);
    if (d - room < gap) { gap = d - room; best = [cx, cy, room, d]; }
  };
  for (const p of PATHS) { if (p.gate && !zoneOpen(p.gate)) continue; const [cx, cy] = onPath(p, o.x, o.y); tryShape(cx, cy, p.w); if (gap <= 0) return; }
  for (const k in PT) { const c = PT[k]; if (c[2]) tryShape(c[0], c[1], c[2]); if (gap <= 0) return; }
  if (best) { const [cx, cy, room, d] = best; o.x = cx + (o.x - cx) / d * room; o.y = cy + (o.y - cy) / d * room; }
}
/** Which waypoints can be walked to in a straight line from here. */
function reachFrom(x, y) {
  const out = {};
  for (const p of PATHS) {
    if (p.gate && !zoneOpen(p.gate)) continue;
    const [cx, cy] = onPath(p, x, y);
    if (dist(x, y, cx, cy) <= p.w) { out[p.a] = dist(x, y, ...PT[p.a]); out[p.b] = dist(x, y, ...PT[p.b]); }
  }
  for (const k in PT) if (PT[k][2] && dist(x, y, PT[k][0], PT[k][1]) <= PT[k][2]) out[k] = dist(x, y, PT[k][0], PT[k][1]);
  return out;
}
/** The next point to walk towards on the way from one place to another. */
function route(from, to) {
  const a = reachFrom(from.x, from.y), b = reachFrom(to.x, to.y);
  // same clearing or same stretch of path: go straight there
  for (const k in a) if (k in b && PT[k][2] && dist(from.x, from.y, PT[k][0], PT[k][1]) <= PT[k][2] && dist(to.x, to.y, PT[k][0], PT[k][1]) <= PT[k][2]) return to;
  for (const p of PATHS) {
    if (p.gate && !zoneOpen(p.gate)) continue;
    const c = onPath(p, from.x, from.y), d = onPath(p, to.x, to.y);
    if (dist(from.x, from.y, ...c) <= p.w - 8 && dist(to.x, to.y, ...d) <= p.w) return to;
  }
  const cost = Object.assign({}, a), first = {}, todo = new Set(Object.keys(a));
  for (const k in a) first[k] = [k];
  const done = new Set();
  let best = null, bestCost = 1e9;
  while (todo.size) {
    let k = null;
    for (const c of todo) if (k === null || cost[c] < cost[k]) k = c;
    todo.delete(k); done.add(k);
    if (k in b && cost[k] + b[k] < bestCost) { bestCost = cost[k] + b[k]; best = first[k]; }
    for (const p of PATHS) {
      if (p.gate && !zoneOpen(p.gate)) continue;
      const n = p.a === k ? p.b : p.b === k ? p.a : null;
      if (!n || done.has(n)) continue;
      const c = cost[k] + dist(PT[k][0], PT[k][1], PT[n][0], PT[n][1]);
      if (!(n in cost) || c < cost[n]) { cost[n] = c; first[n] = first[k].concat(n); todo.add(n); }
    }
  }
  if (!best) return to;
  for (let i = 0; i < best.length; i++) if (dist(from.x, from.y, PT[best[i]][0], PT[best[i]][1]) > 45) return { x: PT[best[i]][0], y: PT[best[i]][1] };
  return to;
}

// ---------------------------------------------------------------- world
function freshSave() {
  return { v: 2, maxHp: 100, regen: 1, speed: 100, armour: 0, atk: { cleave: 5, pierce: 5, crush: 5 }, coins: 0,
    weapons: { hatchet: 1 }, equip: ["hatchet"], manual: false, bk: BOSSES.map(() => 0), bt: BOSSES.map(() => 0), trained: {},
    springs: [0], spring: 0, x: 900, y: 4600, hp: 0, chestT: null, seenDoor: false, time: 0, deaths: 0, kills: 0 };
}

function makeNode(kind, x, y, rnd) {
  const k = KINDS[kind], hp = Math.round(Z.hp[k.z] * k.hp);
  return Object.assign({ kind, k, x, y, hx: x, hy: y, r: 24, hp, max: hp, t: 0, cd: 1, hit: 0 }, rollBonus(k.z, rnd));
}

/** Every spawn point keeps its kind, weakness and bonus for good. */
function buildWorld() {
  const rnd = mulberry(4321);
  nodes = []; chests = [];
  for (const k of NOOKS) chests.push({ x: PT[k][0], y: PT[k][1], z: PT[k][3], t: 0 });
  for (const g of GROUPS) for (const [x, y] of groupSpots(g)) nodes.push(makeNode(g[0], x, y, rnd));
}

/** A guardian at its current rank: tougher each time it has been beaten. */
function makeBoss(b) {
  const rank = S.bk[b.id];
  const hp = Math.round(b.hp * (1 + 0.6 * rank));
  return { boss: b, k: { z: b.z, enemy: true, weak: b.weak, resist: b.resist, col: b.col, look: "boss" }, x: b.x, y: b.y, hx: b.x, hy: b.y,
    r: b.final ? 62 : 46, hp, max: hp, dmg: Math.round(b.dmg * (1 + 0.15 * rank)), rank, t: S.bt[b.id] || 0, cd: 1.6, hit: 0, slam: 5, wind: 0, sx: 0, sy: 0 };
}
/** The Visitor only appears once both keepers have fallen. */
const bossPresent = b => b.id !== 10 || (S.bk[8] > 0 && S.bk[9] > 0);
function addBosses() { for (const b of BOSSES) if (bossPresent(b) && !nodes.some(n => n.boss === b)) nodes.push(makeBoss(b)); }

function load(data) {
  const base = freshSave();
  S = data && data.v === 2 ? Object.assign(base, data, { atk: Object.assign(base.atk, data.atk) }) : base;
  buildWorld();
  addBosses();
  hero = { x: S.x, y: S.y, r: 22, hp: clamp(S.hp || S.maxHp, 1, S.maxHp), face: Math.PI / 2, swing: {}, moving: false, hurt: 0, lastHurt: 9 };
  if (Array.isArray(S.chestT)) chests.forEach((c, i) => { c.t = S.chestT[i] || 0; });
  autoEquip();
  fx = []; events = [];
}

// ---------------------------------------------------------------- weapons and stats
/* Extra weapon slots are trophies from particular guardians. */
const SLOT_BOSS = [-1, 2, 6, 7];
const slotCount = () => SLOT_BOSS.filter(i => i < 0 || S.bk[i] > 0).length;
const weaponDmg = id => WEAPONS[id].base * S.weapons[id];
const hitDmg = id => weaponDmg(id) + S.atk[WEAPONS[id].t];
const armourBlock = d => Math.min(S.armour, d * 0.7);
const effect = (k, t) => k.weak === t ? 1.6 : k.resist === t ? 0.6 : 1;
function dpsAgainst(k) { return S.equip.reduce((a, id) => a + hitDmg(id) * effect(k, WEAPONS[id].t) / WEAPONS[id].cd, 0); }
const rate = id => hitDmg(id) / WEAPONS[id].cd;

function autoEquip() {
  const ids = Object.keys(S.weapons).sort((a, b) => rate(b) - rate(a));
  if (S.manual) { for (const id of ids) if (S.equip.length < slotCount() && !S.equip.includes(id)) S.equip.push(id); return; }
  S.equip = ids.slice(0, slotCount());
}
/** A clearly stronger weapon is sitting unused in the bag. */
function betterInBag() {
  if (!S.manual || !S.equip.length) return false;
  const worst = Math.min(...S.equip.map(rate));
  return Object.keys(S.weapons).some(id => !S.equip.includes(id) && rate(id) > worst * 1.3);
}

/** Apply a kill or chest bonus and describe it. */
function grant(give, amt) {
  if (give === "life") { S.maxHp += amt; hero.hp += amt; return ["+" + amt + " health", "#ff8f8f"]; }
  if (give === "regen") { S.regen += amt; return ["+" + amt + " regen", "#7dff9a"]; }
  if (give === "speed") { S.speed = Math.min(SPEED_MAX, S.speed + amt); return ["+" + amt + " speed", "#ffef7a"]; }
  S.atk[give] += amt; return ["+" + amt + " " + TYPES[give].name.toLowerCase() + " attack", TYPES[give].col];
}

function say(text, x, y, col, big) { fx.push({ kind: "text", text, x, y, col: col || "#fff", t: 0, life: big ? 2.2 : 1, big }); }
function emit(e) { events.push(e); }
function burst(x, y, col, n) { for (let i = 0; i < n; i++) { const a = Math.random() * 6.28, v = 40 + Math.random() * 120; fx.push({ kind: "bit", x, y, vx: Math.cos(a) * v, vy: Math.sin(a) * v - 60, col, t: 0, life: 0.5 }); } }

const BOSS_REST = 75, NODE_REST = 40;
function kill(n) {
  S.kills++;
  burst(n.x, n.y, n.k.col, n.boss ? 40 : 10);
  if (!n.boss) {
    const [text, col] = grant(n.give, n.amt);
    say(text, n.x, n.y - 20, col, n.give === "speed" || n.give === "regen");
    S.coins += Z.coin[n.k.z];
    n.t = NODE_REST; n.x = n.hx; n.y = n.hy;
    emit("kill");
    return;
  }
  const b = n.boss, first = S.bk[b.id] === 0;
  const slotsBefore = slotCount();
  S.bk[b.id]++;
  S.bt[b.id] = BOSS_REST;
  S.coins += Z.coin[b.z] * (first ? 30 : 15);
  S.weapons[b.weapon] = (S.weapons[b.weapon] || 0) + 1;
  autoEquip();
  nodes[nodes.indexOf(n)] = makeBoss(b);
  addBosses();
  const w = WEAPONS[b.weapon];
  say((first ? "New: " : "") + w.n + (first ? "" : " lv " + S.weapons[b.weapon]), n.x, n.y - 10, "#ffc94a", true);
  say(weaponDmg(b.weapon) + " attack", n.x, n.y + 16, "#fff", true);
  if (slotCount() > slotsBefore) say("New weapon slot!", n.x, n.y - 40, "#4ff0d8", true);
  if (!first) { emit("chest"); return; }
  hero.hp = S.maxHp;
  emit("shard");
  if (b.id < 7) emit("story:" + (shards() - 1));
  else if (b.id === 7) emit("story:7");
  else if (b.id < 10) emit("story:" + b.id);
  else emit("won");
}

function hurt(d) {
  const taken = Math.max(1, Math.round(d - armourBlock(d)));
  hero.hp -= taken; hero.hurt = 0.2; hero.lastHurt = 0;
  say("-" + taken, hero.x, hero.y - 40, "#ff5a5a");
  emit("hurt");
  if (hero.hp <= 0) die();
}

function die() {
  S.deaths++;
  S.coins -= Math.floor(S.coins * 0.1);
  const s = SPRINGS[S.spring];
  hero.x = s.x; hero.y = s.y; hero.hp = S.maxHp;
  for (const n of nodes) if (n.k.enemy) { n.x = n.hx; n.y = n.hy; n.cd = 1.5; if (n.boss) { n.hp = n.max; n.wind = 0; n.slam = 5; } }
  emit("death");
}

/** Would the golem fall before the guardian does? Counts blows plus some of the slams landing. */
function outmatched(n) {
  const hit = n.dmg - armourBlock(n.dmg);
  const incoming = Math.max(1, hit / 1.3 + hit * 2.2 / (n.boss.final ? 4 : 6) * 0.5 - S.regen);
  const need = n.hp / dpsAgainst(n.k);
  return need > S.maxHp / incoming * 0.85 || need > 90;
}

function step(dt) {
  S.time += dt;
  // movement
  const len = Math.hypot(input.x, input.y);
  hero.moving = len > 0.12;
  if (hero.moving) {
    const sp = 1.8 * S.speed * Math.min(1, len);
    hero.x += input.x / len * sp * dt; hero.y += input.y / len * sp * dt;
    hero.face = Math.atan2(input.y, input.x);
    keepOnPath(hero, hero.r);
  }
  // springs: heal and checkpoint
  SPRINGS.forEach((s, i) => {
    if (dist(hero.x, hero.y, s.x, s.y) < 80) {
      if (!S.springs.includes(i)) { S.springs.push(i); say("Spring awakened", s.x, s.y - 60, "#4ff0d8", true); }
      S.spring = i;
      hero.hp = Math.min(S.maxHp, hero.hp + S.maxHp * 0.3 * dt);
    }
  });
  hero.lastHurt += dt;
  hero.hurt = Math.max(0, hero.hurt - dt);
  // regen is stronger out of combat so nobody has to idle for minutes
  const rest = hero.lastHurt > 4 ? S.maxHp * 0.03 : 0;
  hero.hp = Math.min(S.maxHp, hero.hp + (S.regen + rest) * dt);

  // nodes
  for (let i = nodes.length - 1; i >= 0; i--) {
    const n = nodes[i];
    if (!n) continue;
    if (n.t > 0) {
      n.t -= dt;
      if (n.boss) S.bt[n.boss.id] = Math.max(0, n.t);
      if (n.t <= 0) { n.t = 0; n.hp = n.max; }
      continue;
    }
    n.hit = Math.max(0, n.hit - dt);
    if (!n.k.enemy) continue;
    const d = dist(n.x, n.y, hero.x, hero.y), home = dist(hero.x, hero.y, n.hx, n.hy);
    const reach = n.r + hero.r + 14;
    const chasing = d < (n.boss ? 260 : 170) && home < (n.boss ? 340 : 300);
    if (chasing) {
      if (d > reach - 6) { const sp = n.boss ? 85 : 105; n.x += (hero.x - n.x) / d * sp * dt; n.y += (hero.y - n.y) / d * sp * dt; keepOnPath(n, n.r); }
      n.cd -= dt;
      const base = n.boss ? n.dmg : Z.dmg[n.k.z];
      if (n.boss) {
        // telegraphed ground slam: walk out of the circle to dodge
        if (n.wind > 0) {
          n.wind -= dt;
          if (n.wind <= 0) { burst(n.sx, n.sy, "#ffd0a0", 24); emit("slam"); if (dist(hero.x, hero.y, n.sx, n.sy) < 115 + hero.r * 0.5) hurt(base * 2.2); }
        } else {
          n.slam -= dt;
          if (n.slam <= 0) { n.slam = n.boss.final ? 4 : 6; n.wind = 1.1; n.sx = hero.x; n.sy = hero.y; }
        }
      }
      if (n.cd <= 0 && dist(n.x, n.y, hero.x, hero.y) <= reach) { n.cd = n.boss ? 1.3 : 1.5; hurt(base); }
    } else {
      const back = dist(n.x, n.y, n.hx, n.hy);
      if (back > 3) { n.x += (n.hx - n.x) / back * 120 * dt; n.y += (n.hy - n.y) / back * 120 * dt; }
      n.wind = 0; n.cd = Math.max(n.cd, 0.8);
      if (n.boss) n.hp = Math.min(n.max, n.hp + n.max * 0.06 * dt); // no chipping away between rests
    }
  }

  // hero attacks the nearest target with every equipped weapon
  let target = null, best = 1e9;
  for (const n of nodes) {
    if (n.t > 0) continue;
    const d = dist(n.x, n.y, hero.x, hero.y) - n.r;
    const score = d - (n.k.enemy ? 20 : 0);
    if (d < 56 && score < best) { best = score; target = n; }
  }
  hero.target = target;
  for (const id of S.equip) {
    let sw = hero.swing[id] || 0;
    sw -= dt;
    if (target && target.hp > 0 && sw <= 0) {
      const w = WEAPONS[id], e = effect(target.k, w.t), dmg = Math.round(hitDmg(id) * e);
      target.hp -= dmg; target.hit = 0.15; sw = w.cd;
      say(String(dmg), target.x + (Math.random() * 30 - 15), target.y - target.r - 8, e > 1 ? "#ffc94a" : e < 1 ? "#99a" : "#fff");
      fx.push({ kind: "slash", x: target.x, y: target.y, col: TYPES[w.t].col, a: Math.random() * 6.28, t: 0, life: 0.18 });
      emit("hit");
      if (!hero.moving) hero.face = Math.atan2(target.y - hero.y, target.x - hero.x);
      if (target.hp <= 0) { kill(target); target = null; }
    }
    hero.swing[id] = Math.max(sw, 0);
  }

  // chests sit at the ends of side routes: coins plus a big bonus
  for (const c of chests) {
    if (c.t > 0) { c.t -= dt; continue; }
    if (dist(c.x, c.y, hero.x, hero.y) < 40 && zoneOpen(c.z)) {
      c.t = 150;
      const bonus = rollBonus(c.z, Math.random), coins = Z.coin[c.z] * 8;
      S.coins += coins;
      const [text, col] = grant(bonus.give, bonus.amt * 4);
      say(text, c.x, c.y - 30, col, true);
      say("+" + coins + " coins", c.x, c.y - 6, "#ffc94a");
      emit("chest");
    }
  }
  // effects
  for (const f of fx) { f.t += dt; if (f.kind === "bit") { f.x += f.vx * dt; f.y += f.vy * dt; f.vy += 260 * dt; } }
  fx = fx.filter(f => f.t < f.life).slice(-160);
  S.x = hero.x; S.y = hero.y; S.hp = hero.hp; S.chestT = chests.map(c => Math.max(0, Math.round(c.t)));
}

// ---------------------------------------------------------------- the forge
/* Coins buy the same flat upgrades that kills give. The size grows as areas open. */
const forgeTier = () => [4, 3, 2, 1, 0].find(z => zoneOpen(z));
const FORGE = {
  life:   { n: "Health",        amt: t => Z.life[t] * 2,  cost: 10 },
  cleave: { n: "Cleave attack", amt: t => Z.atk[t] * 2,   cost: 12 },
  pierce: { n: "Pierce attack", amt: t => Z.atk[t] * 2,   cost: 12 },
  crush:  { n: "Crush attack",  amt: t => Z.atk[t] * 2,   cost: 12 },
  armour: { n: "Armour",        amt: t => Z.armour[t],    cost: 16 }
};
const forgePrice = k => Math.round(FORGE[k].cost * Z.coin[forgeTier()] * Math.pow(1.08, S.trained[k] || 0));
function buy(k) {
  const p = forgePrice(k), amt = FORGE[k].amt(forgeTier());
  if (S.coins < p) return false;
  S.coins -= p; S.trained[k] = (S.trained[k] || 0) + 1;
  if (k === "armour") S.armour += amt; else grant(k, amt);
  return true;
}
function travel(i) {
  if (!S.springs.includes(i)) return false;
  const s = SPRINGS[i];
  hero.x = s.x; hero.y = s.y; S.spring = i; S.x = s.x; S.y = s.y;
  return true;
}
/** The next guardian not yet beaten. */
function objective() {
  return nodes.filter(n => n.boss && !S.bk[n.boss.id]).sort((a, b) => a.boss.id - b.boss.id)[0] || null;
}
