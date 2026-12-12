"use strict";
/* Stonewake: an original open-world auto-battler. Simulation first, drawing second. */

const TYPES = { cleave: { name: "Cleave", icon: "🪓", col: "#ff9f43" }, pierce: { name: "Pierce", icon: "🗡️", col: "#6fd6ff" }, crush: { name: "Crush", icon: "🔨", col: "#d59bff" } };
const WORLD = { w: 1800, h: 4800, top: -1200 };
const RIDGES = [3600, 2400, 1200, 0];
const ZONES = [
  { name: "Birchwood", y0: 3600, y1: 4800, ground: "#8a9a4b", speck: "#a4b25c", need: 0 },
  { name: "Glowmire", y0: 2400, y1: 3600, ground: "#2f5d62", speck: "#3f7a78", need: 1 },
  { name: "Frostfell", y0: 1200, y1: 2400, ground: "#b9cfe0", speck: "#dcebf5", need: 3 },
  { name: "Cinder Reach", y0: 0, y1: 1200, ground: "#4a3b46", speck: "#6b4c4f", need: 5 },
  { name: "Starless Vault", y0: -1200, y1: 0, ground: "#1f1c3d", speck: "#8f86d8", need: 7 }
];
const GATE_X = [900, 520, 1280, 900];      // gap centre of the ridge below zones 1 to 4
const GATE_W = 240;

const WEAPONS = {
  hatchet: { n: "Flint Hatchet", t: "cleave", z: 0, base: 8, per: 4, cd: 1.0 },
  thorn:   { n: "Thorn Spike",   t: "pierce", z: 0, base: 6, per: 3, cd: 0.7 },
  maul:    { n: "River Maul",    t: "crush",  z: 0, base: 13, per: 6, cd: 1.5 },
  glaive:  { n: "Reed Glaive",   t: "cleave", z: 1, base: 36, per: 14, cd: 1.0 },
  lance:   { n: "Heron Lance",   t: "pierce", z: 1, base: 27, per: 11, cd: 0.7 },
  bogham:  { n: "Bog Hammer",    t: "crush",  z: 1, base: 58, per: 22, cd: 1.5 },
  frost:   { n: "Rime Cleaver",  t: "cleave", z: 2, base: 170, per: 65, cd: 1.0 },
  icicle:  { n: "Icicle Pike",   t: "pierce", z: 2, base: 125, per: 48, cd: 0.7 },
  glacier: { n: "Glacier Mallet",t: "crush",  z: 2, base: 270, per: 105, cd: 1.5 },
  ember:   { n: "Ember Axe",     t: "cleave", z: 3, base: 800, per: 300, cd: 1.0 },
  cinder:  { n: "Cinder Fang",   t: "pierce", z: 3, base: 590, per: 220, cd: 0.7 },
  magma:   { n: "Magma Sledge",  t: "crush",  z: 3, base: 1280, per: 480, cd: 1.5 },
  comet:   { n: "Comet Edge",    t: "cleave", z: 4, base: 4200, per: 1500, cd: 1.0 },
  needle:  { n: "Star Needle",   t: "pierce", z: 4, base: 3100, per: 1100, cd: 0.7 },
  anvil:   { n: "Moonfall Anvil",t: "crush",  z: 4, base: 6700, per: 2400, cd: 1.5 }
};
const MAX_COPIES = 10;
const BUY_PRICE = [30, 160, 800, 3600, 6000];

// Per-zone scale for node health, stat reward, max-hp reward, regen reward, enemy damage, coins.
const Z = {
  hp: [42, 220, 1800, 12000, 230000], stat: [1, 2, 4, 6, 16], life: [6, 20, 70, 230, 900],
  regen: [0.2, 0.4, 1, 2.5, 8], dmg: [8, 32, 230, 1300, 6000], coin: [3, 15, 50, 160, 500]
};

/* kind: enemy nodes move and hit back. weak takes 1.6x, resist 0.6x. */
const KINDS = {
  birch:   { z: 0, look: "tree",    hp: 1,   give: "life",   weak: "cleave", resist: "pierce", col: "#e8b33c" },
  berry:   { z: 0, look: "bush",    hp: 1.1, give: "regen",  weak: "pierce", resist: "crush",  col: "#557a34" },
  stone:   { z: 0, look: "rock",    hp: 1.6, give: "crush",  weak: "crush",  resist: "cleave", col: "#9a9aa8" },
  stump:   { z: 0, look: "stump",   hp: 1.3, give: "cleave", weak: "cleave", resist: "crush",  col: "#8b5a2b" },
  burr:    { z: 0, look: "beast",   hp: 1.2, give: "pierce", weak: "pierce", resist: "cleave", col: "#a5683a", enemy: true },
  cap:     { z: 1, look: "shroom",  hp: 1,   give: "life",   weak: "cleave", resist: "crush",  col: "#e0589b" },
  reed:    { z: 1, look: "bush",    hp: 1,   give: "pierce", weak: "cleave", resist: "pierce", col: "#7fd19b" },
  shell:   { z: 1, look: "rock",    hp: 1.5, give: "crush",  weak: "crush",  resist: "pierce", col: "#6aa0a0" },
  lantern: { z: 1, look: "shroom",  hp: 1.2, give: "regen",  weak: "pierce", resist: "cleave", col: "#8ef0c0" },
  toad:    { z: 1, look: "beast",   hp: 1.3, give: "cleave", weak: "pierce", resist: "crush",  col: "#6fbf4a", enemy: true },
  pine:    { z: 2, look: "tree",    hp: 1,   give: "life",   weak: "cleave", resist: "pierce", col: "#5f8f9a" },
  shard:   { z: 2, look: "crystal", hp: 1.4, give: "crush",  weak: "crush",  resist: "cleave", col: "#8fd8ff" },
  holly:   { z: 2, look: "bush",    hp: 1.1, give: "regen",  weak: "pierce", resist: "crush",  col: "#4d8a78" },
  drift:   { z: 2, look: "stump",   hp: 1.2, give: "cleave", weak: "cleave", resist: "crush",  col: "#a68a78" },
  wolf:    { z: 2, look: "beast",   hp: 1.3, give: "pierce", weak: "pierce", resist: "cleave", col: "#e8eef8", enemy: true },
  snag:    { z: 3, look: "stump",   hp: 1,   give: "cleave", weak: "cleave", resist: "pierce", col: "#3a2a2a" },
  obsid:   { z: 3, look: "crystal", hp: 1.4, give: "crush",  weak: "crush",  resist: "cleave", col: "#7a4ad0" },
  ashcap:  { z: 3, look: "shroom",  hp: 1.1, give: "life",   weak: "cleave", resist: "crush",  col: "#ff7a45" },
  glow:    { z: 3, look: "bush",    hp: 1.1, give: "regen",  weak: "pierce", resist: "crush",  col: "#c9633a" },
  imp:     { z: 3, look: "beast",   hp: 1.3, give: "pierce", weak: "pierce", resist: "crush",  col: "#ff5a4a", enemy: true },
  starcap: { z: 4, look: "shroom",  hp: 1,   give: "life",   weak: "cleave", resist: "crush",  col: "#6f7bff" },
  prism:   { z: 4, look: "crystal", hp: 1.3, give: "crush",  weak: "crush",  resist: "cleave", col: "#ffd9f4" },
  echo:    { z: 4, look: "bush",    hp: 1.1, give: "regen",  weak: "pierce", resist: "crush",  col: "#4a4fa8" },
  plinth:  { z: 4, look: "stump",   hp: 1.2, give: "cleave", weak: "cleave", resist: "pierce", col: "#55507a" },
  moth:    { z: 4, look: "beast",   hp: 1.3, give: "pierce", weak: "pierce", resist: "cleave", col: "#cfc8ff", enemy: true }
};

const BOSSES = [
  { n: "Old Antler",   z: 0, x: 900,  y: 3790, hp: 15,  dmg: 1.0, weak: "cleave", resist: "crush",  col: "#b5763a" },
  { n: "The Mirelord", z: 1, x: 300,  y: 3060, hp: 28, dmg: 2.1, weak: "pierce", resist: "cleave", col: "#3fa37a" },
  { n: "Lampwidow",    z: 1, x: 1520, y: 2620, hp: 75,  dmg: 3.0, weak: "crush",  resist: "pierce", col: "#b055c8" },
  { n: "Hoarfang",     z: 2, x: 1500, y: 1900, hp: 30,  dmg: 2.7, weak: "cleave", resist: "pierce", col: "#cfe6ff" },
  { n: "Icebound King",z: 2, x: 300,  y: 1420, hp: 42,  dmg: 3.0, weak: "crush",  resist: "cleave", col: "#5aa0e0" },
  { n: "Slagmaw",      z: 3, x: 300,  y: 760,  hp: 30,  dmg: 2.7, weak: "pierce", resist: "crush",  col: "#e05a2a" },
  { n: "Ashen Twins",  z: 3, x: 1500, y: 560,  hp: 75,  dmg: 2.9, weak: "cleave", resist: "crush",  col: "#d8434f" }
];
const FINAL = { n: "The Hollow Colossus", z: 3, x: 900, y: 220, hp: 99, dmg: 3.8, weak: null, resist: null, col: "#2b2340", final: true };

/* Beyond the door: two keepers, then the thing that came through. */
const VAULT = [
  { n: "The Unlit Lantern", z: 4, x: 380,  y: -420, hp: 20, dmg: 1.4, weak: "pierce", resist: "crush",  col: "#6a5fd0", vault: 0 },
  { n: "The Mason's Shadow",z: 4, x: 1420, y: -640, hp: 30, dmg: 1.5, weak: "crush",  resist: "cleave", col: "#3d3a63", vault: 1 }
];
const VISITOR = { n: "The Pale Visitor", z: 4, x: 900, y: -990, hp: 60, dmg: 1.6, weak: null, resist: null, col: "#e8e4ff", vault: 2, final: true };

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
  for (let i = 0; i < Math.min(7, S.bosses.length); i++) out.push(i);
  if (S.won) out.push(7);
  for (const v of S.vault) if (v < 2) out.push(8 + v);
  if (S.ended) out.push(10);
  return out;
}

// ---------------------------------------------------------------- state
let S;                 // saved progress
let nodes = [], chests = [], rocks = [], fx = [];
let hero, input = { x: 0, y: 0 }, events = [];
const SPRINGS = [{ x: 900, y: 4600, z: 0 }, { x: 900, y: 3420, z: 1 }, { x: 560, y: 2220, z: 2 }, { x: 1240, y: 1020, z: 3 }, { x: 900, y: -150, z: 4 }];

function mulberry(a) { return () => { a |= 0; a = a + 0x6D2B79F5 | 0; let t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }; }
const dist = (ax, ay, bx, by) => Math.hypot(ax - bx, ay - by);
const clamp = (v, a, b) => v < a ? a : v > b ? b : v;

function freshSave() {
  return { v: 1, maxHp: 100, regen: 1, stat: { cleave: 0, pierce: 0, crush: 0 }, coins: 0,
    weapons: { hatchet: 1 }, equip: ["hatchet"], manual: false, helm: 0, shield: 0, temper: 0, bosses: [], won: false, vault: [], ended: false, seenDoor: false,
    springs: [0], spring: 0, hp: 0, chestT: null, x: 900, y: 4600, time: 0, deaths: 0, kills: 0 };
}

function buildWorld() {
  const rnd = mulberry(1234);
  nodes = []; chests = []; rocks = [];
  const clear = (x, y) => SPRINGS.every(s => dist(x, y, s.x, s.y) > 190)
    && [...BOSSES, FINAL, ...VAULT, VISITOR].every(b => dist(x, y, b.x, b.y) > 200)
    && nodes.every(n => dist(x, y, n.x, n.y) > 105)
    && [3600, 2400, 1200].every(ry => Math.abs(y - ry) > 80);
  ZONES.slice(0, 4).forEach((zone, z) => {
    const kinds = Object.keys(KINDS).filter(k => KINDS[k].z === z);
    for (let i = 0; i < 62; i++) {
      let x = 0, y = 0, ok = false;
      for (let t = 0; t < 60 && !ok; t++) { x = 80 + rnd() * (WORLD.w - 160); y = zone.y0 + 60 + rnd() * (zone.y1 - zone.y0 - 120); ok = clear(x, y); }
      if (ok) nodes.push(makeNode(kinds[i % kinds.length], x, y));
    }
    for (let i = 0; i < 4; i++) {
      let x = 0, y = 0, ok = false;
      for (let t = 0; t < 60 && !ok; t++) { x = 100 + rnd() * (WORLD.w - 200); y = zone.y0 + 90 + rnd() * (zone.y1 - zone.y0 - 180); ok = clear(x, y); }
      if (ok) chests.push({ x, y, z, t: 0 });
    }
  });
  chests.push({ x: 790, y: 4480, z: 0, t: 0 });
  for (let i = 0; i < 70; i++) {
    const x = 40 + rnd() * (WORLD.w - 80), y = 60 + rnd() * (WORLD.h - 120);
    if (clear(x, y) && chests.every(c => dist(x, y, c.x, c.y) > 70)) rocks.push({ x, y, r: 14 + rnd() * 16 });
  }
  // the vault uses its own dice so the mountain below never changes
  const dice = mulberry(77), kinds = Object.keys(KINDS).filter(k => KINDS[k].z === 4);
  const place = () => { for (let t = 0; t < 80; t++) { const x = 80 + dice() * (WORLD.w - 160), y = -1140 + dice() * 1060; if (clear(x, y) && chests.every(c => dist(x, y, c.x, c.y) > 70)) return [x, y]; } return null; };
  for (let i = 0; i < 54; i++) { const p = place(); if (p) nodes.push(makeNode(kinds[i % kinds.length], p[0], p[1])); }
  for (let i = 0; i < 5; i++) { const p = place(); if (p) chests.push({ x: p[0], y: p[1], z: 4, t: 0 }); }
}

function makeNode(kind, x, y) {
  const k = KINDS[kind], hp = Math.round(Z.hp[k.z] * k.hp);
  let amt = k.give === "life" ? Z.life[k.z] : k.give === "regen" ? Z.regen[k.z] : Z.stat[k.z];
  return { kind, k, x, y, hx: x, hy: y, r: 24, hp, max: hp, amt, t: 0, cd: 1, hit: 0 };
}

function makeBoss(b) {
  const hp = Math.round(Z.hp[b.z] * b.hp);
  return { boss: b, k: { z: b.z, enemy: true, weak: b.weak, resist: b.resist, col: b.col, look: "boss" }, x: b.x, y: b.y, hx: b.x, hy: b.y,
    r: b.final ? 62 : 46, hp, max: hp, t: 0, cd: 1.6, hit: 0, slam: 6, wind: 0, sx: 0, sy: 0 };
}

function load(data) {
  const base = freshSave();
  S = data && data.v === 1 ? Object.assign(base, data, { stat: Object.assign(base.stat, data.stat) }) : base;
  buildWorld();
  BOSSES.forEach((b, i) => { if (!S.bosses.includes(i)) nodes.push(makeBoss(b)); });
  if (!S.won) nodes.push(makeBoss(FINAL));
  VAULT.forEach(b => { if (!S.vault.includes(b.vault)) nodes.push(makeBoss(b)); });
  addVisitor();
  hero = { x: S.x, y: S.y, r: 22, hp: clamp(S.hp || S.maxHp, 1, S.maxHp), face: -Math.PI / 2, swing: {}, moving: false, hurt: 0, lastHurt: 9 };
  if (Array.isArray(S.chestT)) chests.forEach((c, i) => { c.t = S.chestT[i] || 0; });
  autoEquip(); // saves from before an update may have free slots
  fx = []; events = [];
}

function addVisitor() {
  if (S.vault.includes(0) && S.vault.includes(1) && !S.ended && !nodes.some(n => n.boss === VISITOR)) nodes.push(makeBoss(VISITOR));
}
const shards = () => S.bosses.length;
const slotCount = () => 2 + (shards() >= 1) + (shards() >= 3);
const weaponDmg = id => WEAPONS[id].base + WEAPONS[id].per * (S.weapons[id] - 1);
const hitDmg = id => Math.round(weaponDmg(id) * (1 + S.stat[WEAPONS[id].t] / 100) * (1 + S.temper * 0.05));
const armourCut = () => Math.min(0.6, (S.helm + S.shield) * 0.06);
const effect = (k, t) => k.weak === t ? 1.6 : k.resist === t ? 0.6 : 1;
function dpsAgainst(k) { return S.equip.reduce((a, id) => a + hitDmg(id) * effect(k, WEAPONS[id].t) / WEAPONS[id].cd, 0); }
/** Would the golem fall before the guardian does? Counts blows plus some of the slams landing. */
function outmatched(n) {
  const hit = Z.dmg[n.k.z] * n.boss.dmg * (1 - armourCut());
  const incoming = Math.max(1, hit / 1.3 + hit * 2.2 / (n.boss.final ? 4 : 6) * 0.5 - S.regen);
  const need = n.hp / dpsAgainst(n.k);
  return need > S.maxHp / incoming * 0.85 || need > 90;
}
const zoneAt = y => y >= 3600 ? 0 : y >= 2400 ? 1 : y >= 1200 ? 2 : y >= 0 ? 3 : 4;
const zoneOpen = z => z === 4 ? S.won : shards() >= ZONES[z].need;
const gateOpen = i => zoneOpen(i + 1);

function autoEquip() {
  if (S.manual) { // only fill empty slots
    for (const id of Object.keys(S.weapons).sort((a, b) => hitDmg(b) / WEAPONS[b].cd - hitDmg(a) / WEAPONS[a].cd))
      if (S.equip.length < slotCount() && !S.equip.includes(id)) S.equip.push(id);
    return;
  }
  const ids = Object.keys(S.weapons).sort((a, b) => hitDmg(b) / WEAPONS[b].cd - hitDmg(a) / WEAPONS[a].cd);
  const pick = [];
  for (const t of Object.keys(TYPES)) { // cover every damage type first
    if (pick.length >= slotCount()) break;
    const best = ids.find(id => WEAPONS[id].t === t);
    if (best && hitDmg(best) / WEAPONS[best].cd >= hitDmg(ids[0]) / WEAPONS[ids[0]].cd * 0.4) pick.push(best);
  }
  for (const id of ids) if (pick.length < slotCount() && !pick.includes(id)) pick.push(id);
  S.equip = pick;
}

function addWeapon(id) {
  const have = S.weapons[id] || 0;
  if (have >= MAX_COPIES) return false;
  S.weapons[id] = have + 1; autoEquip(); return true;
}

function say(text, x, y, col, big) { fx.push({ kind: "text", text, x, y, col: col || "#fff", t: 0, life: big ? 2.2 : 1, big }); }
function emit(e) { events.push(e); }
function burst(x, y, col, n) { for (let i = 0; i < n; i++) { const a = Math.random() * 6.28, v = 40 + Math.random() * 120; fx.push({ kind: "bit", x, y, vx: Math.cos(a) * v, vy: Math.sin(a) * v - 60, col, t: 0, life: 0.5 }); } }

function chestLoot(z) {
  const pool = Object.keys(WEAPONS).filter(id => WEAPONS[id].z === z && (S.weapons[id] || 0) < MAX_COPIES);
  if (!pool.length) return null;
  pool.sort((a, b) => (S.weapons[a] || 0) - (S.weapons[b] || 0));
  return Math.random() < 0.6 ? pool[0] : pool[Math.floor(Math.random() * pool.length)];
}

function kill(n) {
  S.kills++;
  burst(n.x, n.y, n.k.col, n.boss ? 40 : 10);
  if (n.boss) {
    nodes.splice(nodes.indexOf(n), 1);
    const b = n.boss;
    if (b.vault !== undefined) {
      S.vault.push(b.vault);
      S.coins += Z.coin[4] * 30;
      S.maxHp += Z.life[4] * 5; hero.hp = S.maxHp;
      const prize = chestLoot(4);
      if (prize) { addWeapon(prize); say("+ " + WEAPONS[prize].n, n.x, n.y - 10, "#ffc94a", true); }
      if (b.vault === 2) { S.ended = true; emit("won"); return; }
      addVisitor();
      emit("story:" + (8 + b.vault));
      return;
    }
    if (b.final) { S.won = true; emit("story:7"); return; }
    S.bosses.push(BOSSES.indexOf(b));
    S.coins += Z.coin[b.z] * 30;
    S.maxHp += Z.life[b.z] * 5; hero.hp = S.maxHp;
    const id = chestLoot(b.z);
    if (id) addWeapon(id);
    autoEquip();
    say("Heartshard " + shards() + "/7!", n.x, n.y - 40, "#4ff0d8", true);
    if (id) say("+ " + WEAPONS[id].n, n.x, n.y - 10, "#ffc94a", true);
    emit("shard");
    emit("story:" + (shards() - 1));
    return;
  }
  const k = n.k;
  if (k.give === "life") { S.maxHp += n.amt; hero.hp += n.amt; say("+" + n.amt + " ❤", n.x, n.y - 20, "#ff7b7b"); }
  else if (k.give === "regen") { S.regen = Math.round((S.regen + n.amt) * 10) / 10; say("+" + n.amt + " regen", n.x, n.y - 20, "#7dff9a"); }
  else { S.stat[k.give] += n.amt; say("+" + n.amt + "% " + TYPES[k.give].icon, n.x, n.y - 20, TYPES[k.give].col); }
  S.coins += Z.coin[k.z];
  n.t = 45; n.x = n.hx; n.y = n.hy;
  emit("kill");
}

function hurt(d) {
  const taken = Math.max(1, Math.round(d * (1 - armourCut())));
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
  for (const n of nodes) if (n.k.enemy) { n.x = n.hx; n.y = n.hy; n.cd = 1.5; if (n.boss) { n.hp = n.max; n.wind = 0; n.slam = 6; } }
  emit("death");
}

function collide(o, r) {
  o.x = clamp(o.x, r, WORLD.w - r); o.y = clamp(o.y, WORLD.top + r, WORLD.h - r);
  for (const c of rocks) {
    const dx = o.x - c.x, dy = o.y - c.y, d = Math.hypot(dx, dy), min = r + c.r;
    if (d < min && d > 0.01) { o.x = c.x + dx / d * min; o.y = c.y + dy / d * min; }
  }
}

/** Ridges between zones: solid except at the gate, which needs shards. */
function ridge(o, oldY, r) {
  RIDGES.forEach((ry, i) => {
    const through = Math.abs(o.x - GATE_X[i]) < GATE_W / 2 - r && gateOpen(i);
    if (!through && Math.abs(o.y - ry) < 30 + r) o.y = oldY >= ry ? ry + 30 + r : ry - 30 - r;
  });
}

function step(dt) {
  S.time += dt;
  // movement
  const len = Math.hypot(input.x, input.y);
  hero.moving = len > 0.12;
  if (hero.moving) {
    const sp = 190 * Math.min(1, len);
    const oy = hero.y;
    hero.x += input.x / len * sp * dt; hero.y += input.y / len * sp * dt;
    hero.face = Math.atan2(input.y, input.x);
    collide(hero, hero.r); ridge(hero, oy, hero.r);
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
    if (n.t > 0) { n.t -= dt; if (n.t <= 0) { n.hp = n.max; n.t = 0; } continue; }
    n.hit = Math.max(0, n.hit - dt);
    if (!n.k.enemy) continue;
    const d = dist(n.x, n.y, hero.x, hero.y), home = dist(hero.x, hero.y, n.hx, n.hy);
    const reach = n.r + hero.r + 14;
    const chasing = d < (n.boss ? 260 : 170) && home < (n.boss ? 340 : 300);
    if (chasing) {
      if (d > reach - 6) { const sp = n.boss ? 85 : 105; const oy = n.y; n.x += (hero.x - n.x) / d * sp * dt; n.y += (hero.y - n.y) / d * sp * dt; ridge(n, oy, n.r); }
      n.cd -= dt;
      const base = Z.dmg[n.k.z] * (n.boss ? n.boss.dmg : 1);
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

  // chests
  for (const c of chests) {
    if (c.t > 0) { c.t -= dt; continue; }
    if (dist(c.x, c.y, hero.x, hero.y) < 40) {
      const id = chestLoot(c.z);
      c.t = 150;
      if (id && addWeapon(id)) say((S.weapons[id] > 1 ? "Upgraded " : "New: ") + WEAPONS[id].n, c.x, c.y - 30, "#ffc94a", true);
      else { S.coins += Z.coin[c.z] * 8; say("+" + Z.coin[c.z] * 8 + " coins", c.x, c.y - 30, "#ffc94a"); }
      emit("chest");
    }
  }
  // effects
  for (const f of fx) { f.t += dt; if (f.kind === "bit") { f.x += f.vx * dt; f.y += f.vy * dt; f.vy += 260 * dt; } }
  fx = fx.filter(f => f.t < f.life).slice(-160);
  S.x = hero.x; S.y = hero.y; S.hp = hero.hp; S.chestT = chests.map(c => Math.max(0, Math.round(c.t)));
}

// ---------------------------------------------------------------- shop
const buyPrice = id => Math.round(BUY_PRICE[WEAPONS[id].z] * (1 + 0.55 * (S.weapons[id] || 0)));
const armourPrice = lvl => Math.round(60 * Math.pow(2.6, lvl));
const shopZone = z => zoneOpen(z);
function buyWeapon(id) {
  const p = buyPrice(id);
  if (S.coins < p || !shopZone(WEAPONS[id].z) || (S.weapons[id] || 0) >= MAX_COPIES) return false;
  S.coins -= p; addWeapon(id); return true;
}
/** Change in damage per second if this weapon were bought now. */
function dpsGain(id) {
  const weapons = Object.assign({}, S.weapons), equip = S.equip.slice(), before = dpsAgainst({});
  addWeapon(id);
  const after = dpsAgainst({});
  S.weapons = weapons; S.equip = equip;
  return Math.round(after - before);
}
/** A clearly stronger weapon is sitting unused in the bag. */
function betterInBag() {
  const rate = id => hitDmg(id) / WEAPONS[id].cd;
  if (!S.manual || !S.equip.length) return false;
  const worst = Math.min(...S.equip.map(rate));
  return Object.keys(S.weapons).some(id => !S.equip.includes(id) && rate(id) > worst * 1.3);
}
function buyArmour(slot) {
  const p = armourPrice(S[slot]);
  if (S[slot] >= 5 || S.coins < p) return false;
  S.coins -= p; S[slot]++; return true;
}
/* Somewhere for spare coins to go: every weapon hits a little harder. */
const TEMPER_MAX = 30;
const temperPrice = () => Math.round(150 * Math.pow(1.28, S.temper));
function buyTemper() {
  const p = temperPrice();
  if (S.temper >= TEMPER_MAX || S.coins < p) return false;
  S.coins -= p; S.temper++; return true;
}
function travel(i) {
  if (!S.springs.includes(i)) return false;
  const s = SPRINGS[i];
  hero.x = s.x; hero.y = s.y; S.spring = i; S.x = s.x; S.y = s.y;
  return true;
}
function objective() {
  let best = null;
  for (const n of nodes) if (n.boss && !n.boss.final) { const z = n.boss.z; if (z < 4 && (!best || z < best.boss.z)) best = n; }
  if (best) return best;
  const at = b => nodes.find(n => n.boss === b);
  return at(FINAL) || at(VAULT[0]) || at(VAULT[1]) || at(VISITOR) || null;
}
