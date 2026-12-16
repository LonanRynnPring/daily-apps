"use strict";
/* Stonewake: an original open-world auto-battler. Simulation first, drawing second. */

const TYPES = { cleave: { name: "Cleave", icon: "🪓", col: "#ff9f43" }, pierce: { name: "Pierce", icon: "🗡️", col: "#6fd6ff" }, crush: { name: "Crush", icon: "🔨", col: "#d59bff" } };
const CD = { cleave: 1.0, pierce: 0.7, crush: 1.5 };
const WORLD = { w: 3600, h: 4500 };
/* The mountain is laid out on a map, and every area has its own shape of ground.
   Birchwood (village) is south-west, Glowmire (forest) east of it, Frostfell (frozen lake) north of that,
   Cinder Reach (canyon) west, and the Starless Vault (great hall) north again. rect = [x0, y0, x1, y1]. */
const ZONES = [
  { name: "Birchwood", rect: [0, 3000, 1800, 4500], ground: "#b8a273", speck: "#cdb98a", wild: "#3f5630", prop: "#2f4524", need: 0, theme: "village" },
  { name: "Glowmire", rect: [1800, 3000, 3600, 4500], ground: "#3f7a70", speck: "#56948a", wild: "#17333d", prop: "#245a5c", need: 1, theme: "forest" },
  { name: "Frostfell", rect: [1800, 1500, 3600, 3000], ground: "#c3d8e8", speck: "#e6f2fa", wild: "#5c7590", prop: "#7d98b0", need: 3, theme: "lake" },
  { name: "Cinder Reach", rect: [0, 1500, 1800, 3000], ground: "#7a5a5c", speck: "#946c6c", wild: "#2a1a22", prop: "#8a3b26", need: 5, theme: "canyon" },
  { name: "Starless Vault", rect: [0, 0, 3600, 1500], ground: "#3b3668", speck: "#8f86d8", wild: "#0d0b1f", prop: "#2b2752", need: 7, theme: "hall" }
];
/* The village's house plots and the frozen lake: nothing grows here, and the ground art draws them. */
const HOUSES = [[550, 4050], [1050, 4050], [550, 3650], [1050, 3650], [1550, 4050], [1550, 3650]];
const LAKE = { x: 2700, y: 2200, rx: 310, ry: 275 };
/* Gates sit where a route crosses into the next area: [x, y]. Gate i opens area i + 1. */
const GATES = [[1800, 3850], [2650, 3000], [1800, 2200], [900, 1500]];

/* Points are [x, y, clearing radius, zone]. Routes join them. */
const PT = {
  // Birchwood: a village of streets round a stag square, with alleys that end at market stalls
  start: [300, 4250, 150, 0], a2: [800, 4250, 70, 0], a3: [1300, 4250, 70, 0],
  b1: [300, 3850, 70, 0], antler: [800, 3850, 200, 0], b3: [1300, 3850, 70, 0],
  c1: [300, 3450, 70, 0], c2: [800, 3450, 100, 0], c3: [1300, 3450, 70, 0],
  al1: [1650, 4250, 100, 0], al2: [300, 3120, 100, 0], al3: [1650, 3450, 100, 0], gate0: [1800, 3850, 0, 0],
  // Glowmire: a mushroom forest of winding trails
  mspring: [1960, 3850, 140, 1], m1: [2200, 4050, 100, 1], m2: [2450, 4250, 110, 1], mire: [2800, 4250, 210, 1],
  m3: [2250, 3650, 100, 1], m4: [2550, 3500, 120, 1], m5: [2900, 3650, 110, 1], widow: [3300, 3500, 210, 1],
  m6: [2400, 3250, 110, 1], m7: [2800, 3250, 100, 1], mtop: [2650, 3040, 0, 1],
  nookA: [3350, 4300, 110, 1], nookB: [2000, 3200, 110, 1], nookC: [3400, 3150, 110, 1],
  // Frostfell: a ring road round a frozen lake
  fspring: [2650, 2860, 150, 2], r0: [2700, 2620, 100, 2], r1: [3000, 2500, 100, 2], r2: [3120, 2200, 100, 2],
  hoar: [3000, 1900, 210, 2], r4: [2700, 1780, 100, 2], r5: [2400, 1900, 100, 2], r6: [2280, 2200, 100, 2], r7: [2400, 2500, 100, 2],
  king: [2050, 2200, 200, 2], gate2: [1800, 2200, 0, 2],
  nookF1: [3400, 2300, 110, 2], nookF2: [2700, 1560, 100, 2], nookF3: [2100, 2800, 110, 2],
  // Cinder Reach: a canyon that snakes west, with a short cut at the top
  cspring: [1650, 2200, 140, 3], k1: [1350, 2350, 90, 3], k2: [1050, 2600, 100, 3], slag: [700, 2750, 210, 3],
  k3: [380, 2650, 90, 3], k4: [250, 2350, 90, 3], twins: [480, 2050, 210, 3], k5: [820, 1960, 90, 3], k6: [1250, 2000, 90, 3],
  colossus: [900, 1720, 190, 3], gate3: [900, 1500, 0, 3],
  nook3a: [1250, 2920, 100, 3], nook3b: [150, 1780, 110, 3],
  // Starless Vault: an antechamber, then a great ring hall around the Visitor
  vspring: [900, 1360, 140, 4], vh: [1350, 1320, 90, 4], rs: [1800, 1290, 100, 4], rsw: [1404, 1116, 100, 4], lantern: [1240, 720, 210, 4],
  rnw: [1404, 324, 100, 4], rn: [1800, 160, 100, 4], rne: [2196, 324, 100, 4], shade: [2360, 720, 210, 4], rse: [2196, 1116, 100, 4],
  visitor: [1800, 720, 220, 4], nookV1: [700, 500, 110, 4], nookV2: [2900, 500, 110, 4]
};
/* Paths: [from, to, half width, zone that must be open (gates only)] */
const PATHS = [
  // village streets
  ["start","a2",70], ["a2","a3",70], ["b1","antler",70], ["antler","b3",70], ["c1","c2",70], ["c2","c3",70],
  ["start","b1",70], ["b1","c1",70], ["a2","antler",70], ["antler","c2",70], ["a3","b3",70], ["b3","c3",70],
  ["a3","al1",60], ["c1","al2",60], ["c3","al3",60], ["b3","gate0",70], ["gate0","mspring",72,1],
  // forest trails
  ["mspring","m1"], ["m1","m2"], ["m2","mire",76], ["mspring","m3"], ["m3","m4"], ["m4","m5"], ["m5","widow",76], ["m1","m3",64],
  ["m4","m6"], ["m6","m7"], ["m5","m7"], ["m7","mtop"], ["mire","nookA",60], ["m6","nookB",60], ["widow","nookC",60], ["mtop","fspring",90,2],
  // lake road
  ["fspring","r0",90], ["r0","r1",90], ["r1","r2",90], ["r2","hoar",90], ["hoar","r4",90], ["r4","r5",90], ["r5","r6",90], ["r6","r7",90], ["r7","r0",90],
  ["r6","king",90], ["king","gate2",90], ["r2","nookF1",60], ["r4","nookF2",60], ["r7","nookF3",60], ["gate2","cspring",90,3],
  // canyon
  ["cspring","k1",72], ["k1","k2",72], ["k2","slag",72], ["slag","k3",72], ["k3","k4",72], ["k4","twins",72], ["twins","k5",72], ["k5","colossus",72],
  ["k1","k6",72], ["k6","k5",72], ["k2","nook3a",60], ["twins","nook3b",60], ["colossus","gate3",90], ["gate3","vspring",90,4],
  // great hall
  ["vspring","vh",80], ["vh","rs",80], ["vh","rsw",80], ["rs","rsw",80], ["rsw","lantern",80], ["lantern","rnw",80], ["rnw","rn",80], ["rn","rne",80],
  ["rne","shade",80], ["shade","rse",80], ["rse","rs",80], ["rn","visitor",80], ["rs","visitor",80], ["lantern","nookV1",60], ["shade","nookV2",60]
].map(([a, b, w, gate]) => ({ a, b, w: w || 72, gate: gate || 0 }));
const NOOKS = ["al1","al2","al3","nookA","nookB","nookC","nookF1","nookF2","nookF3","nook3a","nook3b","nookV1","nookV2"];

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
  birch:   { z: 0, look: "tree",    hp: 1,    weak: "cleave", resist: null, col: "#e8b33c", enemy: true, spd: 0.8 },
  stump:   { z: 0, look: "stump",   hp: 1.3,  weak: "cleave", resist: null, col: "#8b5a2b", enemy: true, spd: 0.75 },
  stone:   { z: 0, look: "rock",    hp: 1.6,  weak: null,     resist: null, col: "#9a9aa8" },
  berry:   { z: 0, look: "bush",    hp: 1.1,  weak: null,     resist: null, col: "#557a34" },
  burr:    { z: 0, look: "beast",   hp: 1.2,  weak: "cleave", resist: null, col: "#a5683a", enemy: true, spd: 1.1 },
  briar:   { z: 0, look: "bush",    hp: 1.1,  weak: "pierce", resist: null, col: "#8fae3a", enemy: true, spd: 0.85 },
  cap:     { z: 1, look: "shroom",  hp: 1,    weak: "cleave", resist: null, col: "#e0589b", enemy: true, spd: 0.85 },
  reed:    { z: 1, look: "bush",    hp: 1,    weak: null,     resist: null, col: "#7fd19b" },
  lantern: { z: 1, look: "shroom",  hp: 1.2,  weak: "pierce", resist: null, col: "#8ef0c0", enemy: true, spd: 0.9 },
  toad:    { z: 1, look: "beast",   hp: 1.3,  weak: "pierce", resist: null, col: "#6fbf4a", enemy: true, spd: 1.1 },
  shell:   { z: 1, look: "rock",    hp: 1.5,  weak: "crush",  resist: null, col: "#6aa0a0", enemy: true, spd: 0.6 },
  pine:    { z: 2, look: "tree",    hp: 1,    weak: "cleave", resist: null, col: "#5f8f9a", enemy: true, spd: 0.8 },
  shard:   { z: 2, look: "crystal", hp: 1.4,  weak: "crush",  resist: "cleave", col: "#8fd8ff", enemy: true, spd: 0.6 },
  holly:   { z: 2, look: "bush",    hp: 1.1,  weak: "pierce", resist: null, col: "#4d8a78", enemy: true, spd: 0.85 },
  drift:   { z: 2, look: "stump",   hp: 1.2,  weak: null,     resist: null, col: "#a68a78" },
  wolf:    { z: 2, look: "beast",   hp: 1.3,  weak: "pierce", resist: null, col: "#e8eef8", enemy: true, spd: 1.2 },
  snag:    { z: 3, look: "stump",   hp: 1,    weak: "cleave", resist: null, col: "#3a2a2a", enemy: true, spd: 0.8 },
  obsid:   { z: 3, look: "crystal", hp: 1.4,  weak: "crush",  resist: "cleave", col: "#7a4ad0", enemy: true, spd: 0.6 },
  ashcap:  { z: 3, look: "shroom",  hp: 1.1,  weak: null,     resist: null, col: "#ff7a45" },
  glow:    { z: 3, look: "bush",    hp: 1.1,  weak: "pierce", resist: null, col: "#c9633a", enemy: true, spd: 0.9 },
  imp:     { z: 3, look: "beast",   hp: 1.3,  weak: "pierce", resist: "crush", col: "#ff5a4a", enemy: true, spd: 1.15 },
  starcap: { z: 4, look: "shroom",  hp: 1,    weak: "cleave", resist: null, col: "#6f7bff", enemy: true, spd: 0.85 },
  prism:   { z: 4, look: "crystal", hp: 1.3,  weak: "crush",  resist: "cleave", col: "#ffd9f4", enemy: true, spd: 0.6 },
  echo:    { z: 4, look: "bush",    hp: 1.1,  weak: "pierce", resist: null, col: "#4a4fa8", enemy: true, spd: 0.9 },
  plinth:  { z: 4, look: "stump",   hp: 1.2,  weak: null,     resist: null, col: "#55507a" },
  moth:    { z: 4, look: "beast",   hp: 1.3,  weak: "pierce", resist: null, col: "#cfc8ff", enemy: true, spd: 1.15 }
};

/* Where things spawn: [kind, from, to, how far along (0..1), count, shape].
   Shapes: line = single file along the route, ring = a cluster, wall = side by side across it. */
const GROUPS = [
  // Birchwood village: dwellers on the streets, briars in the lanes round the stag square
  ["burr", "start", "a2", 0.6, 2, "ring"], ["birch", "a2", "a3", 0.5, 3, "line"], ["stone", "a3", "b3", 0.5, 2, "wall"],
  ["stump", "b1", "c1", 0.5, 3, "line"], ["berry", "c2", "c3", 0.5, 2, "line"], ["burr", "c3", "b3", 0.5, 2, "ring"],
  ["briar", "a2", "antler", 0.4, 3, "line"], ["briar", "c2", "antler", 0.4, 3, "line"],
  ["stone", "antler", "b3", 0.5, 3, "line"], ["birch", "b3", "gate0", 0.45, 3, "line"],
  // Glowmire forest
  ["cap", "mspring", "m1", 0.65, 3, "line"], ["lantern", "m1", "m2", 0.5, 3, "ring"], ["toad", "mspring", "m3", 0.6, 3, "ring"],
  ["reed", "m3", "m4", 0.5, 2, "line"], ["reed", "m4", "m5", 0.5, 3, "line"], ["toad", "m5", "widow", 0.4, 2, "ring"],
  ["lantern", "m4", "m6", 0.5, 3, "line"], ["shell", "m2", "mire", 0.45, 3, "ring"], ["shell", "mire", "nookA", 0.4, 3, "ring"],
  ["lantern", "m7", "mtop", 0.5, 3, "line"], ["reed", "m5", "m7", 0.5, 2, "line"],
  // Frostfell lake road
  ["pine", "r0", "r1", 0.5, 3, "line"], ["wolf", "r1", "r2", 0.5, 3, "ring"], ["holly", "r2", "hoar", 0.4, 3, "line"],
  ["shard", "hoar", "r4", 0.65, 3, "ring"], ["drift", "r4", "r5", 0.5, 2, "line"], ["drift", "r5", "r6", 0.5, 3, "line"],
  ["wolf", "r6", "r7", 0.15, 3, "ring"], ["holly", "r6", "r7", 0.62, 3, "line"], ["shard", "r7", "r0", 0.5, 3, "ring"],
  // Cinder Reach canyon
  ["snag", "cspring", "k1", 0.6, 3, "line"], ["glow", "k1", "k2", 0.5, 3, "line"], ["imp", "k2", "slag", 0.4, 3, "ring"],
  ["ashcap", "k2", "nook3a", 0.5, 2, "line"], ["obsid", "slag", "k3", 0.65, 3, "ring"], ["ashcap", "k3", "k4", 0.5, 3, "line"],
  ["glow", "k4", "twins", 0.45, 3, "line"], ["imp", "twins", "k5", 0.5, 3, "ring"], ["glow", "k1", "k6", 0.5, 3, "line"],
  ["ashcap", "k6", "k5", 0.5, 2, "line"],
  // Starless Vault hall
  ["starcap", "rs", "rsw", 0.5, 3, "line"], ["moth", "rsw", "lantern", 0.4, 3, "ring"], ["echo", "lantern", "rnw", 0.5, 3, "line"],
  ["prism", "rnw", "rn", 0.5, 3, "ring"], ["plinth", "rn", "rne", 0.5, 2, "line"], ["starcap", "rne", "shade", 0.4, 3, "line"],
  ["moth", "shade", "rse", 0.5, 3, "ring"], ["echo", "rse", "rs", 0.5, 3, "line"], ["prism", "rs", "visitor", 0.45, 2, "ring"],
  ["moth", "rn", "visitor", 0.4, 3, "ring"], ["starcap", "vh", "rsw", 0.5, 2, "line"]
];
/** Positions for one group, as [x, y] pairs. */
function groupSpots(g) {
  const [, a, b, t, n, shape] = g, [ax, ay] = PT[a], [bx, by] = PT[b], len = dist(ax, ay, bx, by);
  const ux = (bx - ax) / len, uy = (by - ay) / len, cx = ax + (bx - ax) * t, cy = ay + (by - ay) * t, out = [];
  for (let i = 0; i < n; i++) {
    const o = i - (n - 1) / 2;
    if (shape === "line") out.push([cx + ux * o * 56, cy + uy * o * 56]);
    else if (shape === "wall") out.push([cx - uy * o * 48, cy + ux * o * 48]);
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
let nodes = [], chests = [], fx = [], hazards = [];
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
function zoneAt(x, y) {
  for (let i = 0; i < ZONES.length; i++) { const r = ZONES[i].rect; if (x >= r[0] && x < r[2] && y >= r[1] && y < r[3]) return i; }
  return y < 1500 ? 4 : 0;
}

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
  return { v: 2, wv: 3, maxHp: 100, regen: 1, speed: 100, armour: 0, atk: { cleave: 5, pierce: 5, crush: 5 }, coins: 0,
    weapons: { hatchet: 1 }, equip: ["hatchet"], manual: false, bk: BOSSES.map(() => 0), bt: BOSSES.map(() => 0), trained: {},
    springs: [0], spring: 0, x: PT.start[0], y: PT.start[1], hp: 0, chestT: null, seenDoor: false, time: 0, deaths: 0, kills: 0 };
}

function makeNode(kind, x, y, bonus) {
  const k = KINDS[kind], hp = Math.round(Z.hp[k.z] * k.hp);
  return Object.assign({ kind, k, x, y, hx: x, hy: y, r: 24, hp, max: hp, t: 0, cd: 1, hit: 0 }, bonus);
}

/** Every spawn point keeps its kind, weakness and bonus for good, and each group shares one bonus. */
function buildWorld() {
  const rnd = mulberry(4321);
  nodes = []; chests = [];
  for (const k of NOOKS) chests.push({ x: PT[k][0], y: PT[k][1], z: PT[k][3], t: 0 });
  for (const g of GROUPS) {
    const bonus = rollBonus(KINDS[g[0]].z, rnd); // everything in a group gives the same bonus
    for (const [x, y] of groupSpots(g)) nodes.push(makeNode(g[0], x, y, bonus));
  }
}

/** A guardian at its current rank: tougher each time it has been beaten. */
function makeBoss(b) {
  const rank = S.bk[b.id];
  const hp = Math.round(b.hp * (1 + 0.6 * rank));
  return { boss: b, k: { z: b.z, enemy: true, weak: b.weak, resist: b.resist, col: b.col, look: "boss" }, x: b.x, y: b.y, hx: b.x, hy: b.y,
    r: b.final ? 62 : 46, hp, max: hp, dmg: Math.round(b.dmg * (1 + 0.15 * rank)), rank, t: S.bt[b.id] || 0, cd: 1.6, hit: 0, slam: 3.5, wind: 0, sx: 0, sy: 0, count: 0, act: null, lift: 0, engaged: false };
}
/** The Visitor only appears once both keepers have fallen. */
const bossPresent = b => b.id !== 10 || (S.bk[8] > 0 && S.bk[9] > 0);
function addBosses() { for (const b of BOSSES) if (bossPresent(b) && !nodes.some(n => n.boss === b)) nodes.push(makeBoss(b)); }

function load(data) {
  const base = freshSave();
  const oldMap = !!data && data.v === 2 && data.wv !== 3;
  S = data && data.v === 2 ? Object.assign(base, data, { atk: Object.assign(base.atk, data.atk) }) : base;
  if (oldMap) { // an older save from before the new map: stand the golem at its last spring
    const sp = SPRINGS[Math.min(S.spring | 0, SPRINGS.length - 1)];
    S.wv = 3; S.x = sp.x; S.y = sp.y; S.chestT = null;
  }
  buildWorld();
  addBosses();
  hero = { x: S.x, y: S.y, r: 22, hp: clamp(S.hp || S.maxHp, 1, S.maxHp), face: Math.PI / 2, swing: {}, moving: false, hurt: 0, lastHurt: 9,
    dash: 0, dashCd: 0, dx: 0, dy: 1, dodged: false, ghostT: 0, slow: false };
  hazards = []; dashQueued = false;
  if (Array.isArray(S.chestT)) chests.forEach((c, i) => { c.t = S.chestT[i] || 0; });
  // foes you smashed stay gone until their own timer runs out, even across a reload
  if (Array.isArray(S.nodeT)) nodes.filter(n => !n.boss).forEach((n, i) => { n.t = Math.max(0, +S.nodeT[i] || 0); });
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
  if (hero.dash > 0) { if (!hero.dodged) { hero.dodged = true; say("dodged", hero.x, hero.y - 40, "#9ff0ff"); emit("dodge"); } return; }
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
  for (const n of nodes) if (n.k.enemy) { n.x = n.hx; n.y = n.hy; n.cd = 1.5; if (n.boss) { n.hp = n.max; n.wind = 0; n.slam = 3.5; n.act = null; n.lift = 0; n.count = 0; } }
  hazards = []; hero.dash = 0;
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
  hero.dashCd = Math.max(0, hero.dashCd - dt);
  if (dashQueued) {
    dashQueued = false;
    if (hero.dashCd <= 0) {
      const a = hero.moving ? Math.atan2(input.y, input.x) : hero.face;
      hero.dx = Math.cos(a); hero.dy = Math.sin(a); hero.face = a;
      hero.dash = DASH_TIME; hero.dashCd = DASH_COOLDOWN; hero.dodged = false; hero.ghostT = 0;
      emit("dash");
    }
  }
  if (hero.dash > 0) {
    hero.dash -= dt;
    const sp = 1.8 * S.speed * DASH_SPEED;
    hero.x += hero.dx * sp * dt; hero.y += hero.dy * sp * dt;
    keepOnPath(hero, hero.r);
    if ((hero.ghostT -= dt) <= 0) { hero.ghostT = 0.035; fx.push({ kind: "ghost", x: hero.x, y: hero.y, face: hero.face, t: 0, life: 0.28 }); }
  } else if (hero.moving) {
    const sp = 1.8 * S.speed * Math.min(1, len) * (hero.slow ? 0.45 : 1);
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
    n.engaged = chasing;
    if (chasing) {
      n.mv = d > reach - 6 && !n.act;
      if (n.mv) { const sp = n.boss ? 85 : 105 * (n.k.spd || 1); n.x += (hero.x - n.x) / d * sp * dt; n.y += (hero.y - n.y) / d * sp * dt; keepOnPath(n, n.r); }
      n.cd -= dt;
      const base = n.boss ? n.dmg : Math.round(Z.dmg[n.k.z] * (n.k.look === "beast" ? 0.7 : 0.5));
      if (n.boss) {
        // telegraphed ground slam: walk out of the circle to dodge
        if (n.act) stepAct(n, dt);
        else if (n.wind > 0) {
          n.wind -= dt;
          if (n.wind <= 0) { burst(n.sx, n.sy, "#ffd0a0", 24); emit("slam"); if (dist(hero.x, hero.y, n.sx, n.sy) < 115 + hero.r * 0.5) hurt(base * 2.2); }
        } else {
          n.slam -= dt;
          if (n.slam <= 0) { // the guardian's own move and the ground slam take turns
            n.slam = n.boss.final ? 4 : 6;
            if (n.count++ % 2 === 0) startMove(n);
            else { n.wind = 1.1; n.sx = hero.x; n.sy = hero.y; }
          }
        }
      }
      if (!n.act && n.cd <= 0 && dist(n.x, n.y, hero.x, hero.y) <= reach) { n.cd = n.boss ? 1.3 : 1.5; hurt(base); }
    } else {
      const back = dist(n.x, n.y, n.hx, n.hy);
      if (back > 3) { n.x += (n.hx - n.x) / back * 120 * dt; n.y += (n.hy - n.y) / back * 120 * dt; }
      n.mv = back > 3; n.wind = 0; n.cd = Math.max(n.cd, 0.8);
      if (n.boss) { n.act = null; n.lift = 0; }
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

  stepHazards(dt);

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
  S.nodeT = nodes.filter(n => !n.boss).map(n => Math.max(0, Math.round(n.t * 10) / 10));
}

// ---------------------------------------------------------------- the dodge roll
/* A short roll: you cannot be hurt while rolling. */
const DASH_TIME = 0.24, DASH_COOLDOWN = 1.6, DASH_SPEED = 3.3;
let dashQueued = false;
function requestDash() { dashQueued = true; }

// ---------------------------------------------------------------- guardian moves
/* Every guardian has a move of its own, taken in turn with the ground slam. The Pale Visitor knows several.
   Everything is shown on the ground first; roll through it or walk clear. */
const MOVES = ["charge", "leap", "web", "breath", "ring", "lava", "volley", "cross", "orbs", "blink", "visitor"];
const VISITOR_MOVES = ["breath", "ring", "orbs", "cross", "blink"];
const MOVE_SAY = { charge: "charges!", leap: "leaps!", web: "spits webs!", breath: "breathes frost!", ring: "cracks the ice!",
  lava: "spews slag!", volley: "throws embers!", cross: "splits the ground!", orbs: "lets its lights loose!", blink: "steps into shadow!" };
const LEAP_R = 110, BLINK_R = 100;

function startMove(n) {
  let m = MOVES[n.boss.id];
  if (m === "visitor") m = VISITOR_MOVES[(n.count >> 1) % VISITOR_MOVES.length];
  const a = Math.atan2(hero.y - n.y, hero.x - n.x), dmg = n.dmg, id = n.boss.id;
  say(MOVE_SAY[m], n.x, n.y - 30, "#ffd0a0", true);
  emit("warn");
  const add = h => hazards.push(Object.assign({ owner: n, t: 0, hit: false, dead: false }, h));
  if (m === "charge") n.act = { m, t: 0, wind: 0.85, run: 0.45, a };
  else if (m === "leap") n.act = { m, t: 0, wind: 1.15, fx: n.x, fy: n.y, tx: hero.x, ty: hero.y };
  else if (m === "blink") {
    const tx = hero.x + Math.cos(a) * 60, ty = hero.y + Math.sin(a) * 60;
    n.act = { m, t: 0, wind: 0.95, tx, ty };
  } else if (m === "volley") n.act = { m, t: 0, wind: 0.55, a };
  else {
    let wait = 0.9;
    if (m === "web" || m === "lava") {
      const px = -Math.sin(a), py = Math.cos(a), spots = m === "web" ? [[0, 0], [85, 0], [-85, 0]] : [[0, 0], [60, 75], [-70, 60]];
      for (const [side, fwd] of spots) add({ kind: "drop", pool: m, x: hero.x + px * side + Math.cos(a) * fwd, y: hero.y + py * side + Math.sin(a) * fwd,
        r: m === "web" ? 70 : 64, delay: 0.85, dmg: dmg * (m === "web" ? 0.8 : 1.1) });
      wait = 0.6;
    } else if (m === "breath") add({ kind: "cone", x: n.x, y: n.y, a, spread: 0.52, len: 330, delay: 0.95, dmg: dmg * 2 });
    else if (m === "ring") {
      add({ kind: "ring", x: n.x, y: n.y, r0: n.r, r1: 440, delay: 0.75, grow: 1.3, dmg: dmg * 1.8 });
      if (id === 4) add({ kind: "ring", x: n.x, y: n.y, r0: n.r, r1: 440, delay: 1.55, grow: 1.3, dmg: dmg * 1.8 });
      wait = id === 4 ? 1.6 : 0.8;
    } else if (m === "cross") {
      add({ kind: "cross", x: n.x, y: n.y, a, len: 480, w: 34, delay: 1.0, dmg: dmg * 2 });
      if (n.boss.final) add({ kind: "cross", x: n.x, y: n.y, a: a + Math.PI / 4, len: 480, w: 34, delay: 1.75, dmg: dmg * 2 });
      wait = n.boss.final ? 1.8 : 1.05;
    } else if (m === "orbs") {
      for (let i = 0; i < 3; i++) { const b = a + (i - 1) * 2.1; add({ kind: "orb", x: n.x + Math.cos(b) * 70, y: n.y - 20 + Math.sin(b) * 70, vx: 0, vy: 0, r: 16, delay: 0.5, life: 6.5, dmg: dmg * 1.2 }); }
      wait = 0.5;
    }
    n.act = { m: "cast", t: 0, wind: wait };
  }
}

/** A guardian busy with its move: it neither walks nor swings until done. */
function stepAct(n, dt) {
  const A = n.act;
  A.t += dt;
  if (A.m === "charge") {
    if (A.t < A.wind - 0.3) A.a = Math.atan2(hero.y - n.y, hero.x - n.x); // aims until just before it goes
    else if (A.t >= A.wind) {
      if (A.t >= A.wind + A.run) { n.act = null; return; }
      n.x += Math.cos(A.a) * 950 * dt; n.y += Math.sin(A.a) * 950 * dt; keepOnPath(n, n.r);
      if (Math.random() < 0.4) burst(n.x, n.y + 20, "#c9a77a", 2);
      if (!A.hit && dist(n.x, n.y, hero.x, hero.y) < n.r + hero.r) { A.hit = true; hurt(n.dmg * 1.8); }
    }
  } else if (A.m === "leap") {
    if (A.t < 0.6) { A.tx = hero.x; A.ty = hero.y; } // follows you, then commits
    const p = clamp((A.t - 0.6) / (A.wind - 0.6), 0, 1);
    n.x = A.fx + (A.tx - A.fx) * p; n.y = A.fy + (A.ty - A.fy) * p; n.lift = Math.sin(p * Math.PI) * 110;
    if (A.t >= A.wind) {
      n.lift = 0; n.act = null; keepOnPath(n, n.r);
      burst(A.tx, A.ty, "#7fd19b", 26); emit("slam");
      if (dist(hero.x, hero.y, A.tx, A.ty) < LEAP_R + hero.r * 0.5) hurt(n.dmg * 2);
    }
  } else if (A.m === "blink") {
    if (A.t >= A.wind) {
      burst(n.x, n.y, "#57507f", 18); n.x = A.tx; n.y = A.ty; keepOnPath(n, n.r); n.act = null;
      burst(A.tx, A.ty, "#b9b2ff", 26); emit("slam");
      if (dist(hero.x, hero.y, A.tx, A.ty) < BLINK_R + hero.r * 0.5) hurt(n.dmg * 2);
    }
  } else if (A.m === "volley") {
    if (A.t >= A.wind) {
      const a = Math.atan2(hero.y - n.y, hero.x - n.x);
      for (let i = -2; i <= 2; i++) {
        const b = a + i * 0.24;
        hazards.push({ owner: n, kind: "shot", x: n.x + Math.cos(b) * 40, y: n.y - 20 + Math.sin(b) * 40, vx: Math.cos(b) * 300, vy: Math.sin(b) * 300, r: 13, life: 2.4, t: 0, delay: 0, dmg: n.dmg, hit: false, dead: false });
      }
      emit("slam"); n.act = null;
    }
  } else if (A.t >= A.wind) n.act = null;
}

/** Distance from a point to a segment that starts at (x, y) and runs len along angle a. */
function toArm(px, py, x, y, a, len) {
  const ux = Math.cos(a), uy = Math.sin(a), t = clamp((px - x) * ux + (py - y) * uy, 0, len);
  return dist(px, py, x + ux * t, y + uy * t);
}

function stepHazards(dt) {
  hero.slow = false;
  const live = new Set(nodes), deaths = S.deaths;
  for (const h of hazards) {
    if (S.deaths !== deaths) break; // crumbled: everything was cleared
    if (!live.has(h.owner) || h.owner.t > 0 || !h.owner.engaged) { h.dead = true; continue; }
    h.t += dt;
    const d = dist(hero.x, hero.y, h.x, h.y), ready = h.t >= h.delay;
    if (h.kind === "drop") {
      if (!ready) continue;
      h.dead = true;
      burst(h.x, h.y, h.pool === "web" ? "#eef" : "#ff7a2a", 12);
      if (d < h.r + hero.r * 0.5) hurt(h.dmg);
      hazards.push({ owner: h.owner, kind: "pool", pool: h.pool, x: h.x, y: h.y, r: h.r, life: h.pool === "web" ? 5 : 6, t: 0, delay: 0, tick: 0,
        dmg: h.owner.dmg * 0.35, hit: false, dead: false });
    } else if (h.kind === "pool") {
      if (h.t > h.life) { h.dead = true; continue; }
      if (d > h.r + hero.r * 0.3) continue;
      if (h.pool === "web") hero.slow = true;
      else if ((h.tick -= dt) <= 0) { h.tick = 0.5; hurt(h.dmg); }
    } else if (h.kind === "cone") {
      if (!ready) continue;
      h.dead = true;
      const a = Math.atan2(hero.y - h.y, hero.x - h.x), off = Math.abs(((a - h.a) % 6.2832 + 9.4248) % 6.2832 - 3.1416);
      for (let i = 0; i < 14; i++) { const b = h.a + (Math.random() - 0.5) * h.spread * 2, r = Math.random() * h.len; burst(h.x + Math.cos(b) * r, h.y + Math.sin(b) * r, "#dff2ff", 1); }
      emit("slam");
      if (d < h.len + hero.r * 0.5 && off < h.spread + 0.08) hurt(h.dmg);
    } else if (h.kind === "ring") {
      if (!ready) continue;
      const p = (h.t - h.delay) / h.grow;
      if (p >= 1) { h.dead = true; continue; }
      h.R = h.r0 + (h.r1 - h.r0) * p;
      if (!h.hit && Math.abs(d - h.R) < 14 + hero.r * 0.6) { h.hit = true; hurt(h.dmg); }
    } else if (h.kind === "cross") {
      if (!ready) continue;
      h.dead = true;
      emit("slam");
      let near = 1e9;
      for (let k = 0; k < 4; k++) {
        const a = h.a + k * Math.PI / 2;
        near = Math.min(near, toArm(hero.x, hero.y, h.x, h.y, a, h.len));
        for (let i = 1; i <= 5; i++) burst(h.x + Math.cos(a) * h.len * i / 5, h.y + Math.sin(a) * h.len * i / 5, "#9b8fd0", 2);
      }
      if (near < h.w + hero.r * 0.5) hurt(h.dmg);
    } else if (h.kind === "orb" || h.kind === "shot") {
      if (h.t > h.life) { h.dead = true; burst(h.x, h.y, h.owner.boss.col, 6); continue; }
      if (!ready) continue;
      if (h.kind === "orb") { // drifts after you, slowly turning
        const sp = 135, ax = (hero.x - h.x) / (d || 1) * sp, ay = (hero.y - h.y) / (d || 1) * sp, k = Math.min(1, dt * 1.6);
        h.vx += (ax - h.vx) * k; h.vy += (ay - h.vy) * k;
      }
      h.x += h.vx * dt; h.y += h.vy * dt;
      if (hero.dash <= 0 && dist(hero.x, hero.y, h.x, h.y) < h.r + hero.r * 0.7) { h.dead = true; burst(h.x, h.y, h.owner.boss.col, 10); hurt(h.dmg); }
    }
  }
  hazards = hazards.filter(h => !h.dead);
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
