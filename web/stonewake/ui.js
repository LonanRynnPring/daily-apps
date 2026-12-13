"use strict";
/* Drawing, controls, menus, sound and saving. */
const KEY = "stonewake-save-2";
const $ = id => document.getElementById(id);
const view = $("view"), g = view.getContext("2d");
const mini = $("mini"), mg = mini.getContext("2d");
let W = 0, H = 0, DPR = 1, scale = 1, cam = { x: 900, y: 4600 };
let paused = true, started = false, muted = false, stick = null, shake = 0, lastSave = 0, panelName = "";

function readSave() { try { return JSON.parse(localStorage.getItem(KEY)); } catch (e) { return null; } }
function writeSave() { if (!started) return; try { localStorage.setItem(KEY, JSON.stringify(S)); } catch (e) { /* private mode */ } }

function resize() {
  DPR = Math.min(2, window.devicePixelRatio || 1);
  W = window.innerWidth; H = window.innerHeight;
  view.width = Math.round(W * DPR); view.height = Math.round(H * DPR);
  scale = Math.max(0.6, Math.min(W / 430, H / 620, 1.7));
  if (W > H) scale = Math.max(0.6, Math.min(H / 480, 1.7));
}
window.addEventListener("resize", resize);

// ---------------------------------------------------------------- sound
let ac = null;
function tone(f, d, type, vol, slide) {
  if (muted || !ac) return;
  const o = ac.createOscillator(), v = ac.createGain(), t = ac.currentTime;
  o.type = type; o.frequency.setValueAtTime(f, t);
  if (slide) o.frequency.exponentialRampToValueAtTime(slide, t + d);
  v.gain.setValueAtTime(vol, t); v.gain.exponentialRampToValueAtTime(0.0001, t + d);
  o.connect(v); v.connect(ac.destination); o.start(t); o.stop(t + d);
}
let lastHitSound = 0;
function sounds() {
  for (const e of events) {
    if (e.startsWith("story:")) { stories.push(+e.slice(6)); continue; }
    if (e === "hit" && performance.now() - lastHitSound > 110) { lastHitSound = performance.now(); tone(150 + Math.random() * 60, 0.07, "square", 0.04, 70); }
    else if (e === "kill") tone(520, 0.14, "triangle", 0.09, 900);
    else if (e === "chest") { tone(660, 0.12, "triangle", 0.1); setTimeout(() => tone(990, 0.2, "triangle", 0.1), 90); }
    else if (e === "hurt") tone(110, 0.15, "sawtooth", 0.06, 60);
    else if (e === "slam") { shake = 0.35; tone(80, 0.4, "sawtooth", 0.14, 35); }
    else if (e === "shard") [523, 659, 784, 1046].forEach((f, i) => setTimeout(() => tone(f, 0.3, "triangle", 0.12), i * 120));
    else if (e === "death") { tone(300, 0.8, "sawtooth", 0.12, 50); if (navigator.vibrate) navigator.vibrate(200); banner("You crumbled. Re-formed at the spring."); }
    else if (e === "won") { writeSave(); showWin(); }
  }
  events.length = 0;
  if (stories.length && !paused) showStory();
}
const stories = [];
function showStory() {
  const i = stories.shift();
  writeSave();
  open("story", "<h2>" + STORY[i][0] + "</h2><p style='font-size:17px'>" + STORY[i][1] + "</p>" +
    (i === 7 ? "<p style='color:#4ff0d8'>The Starless Vault is open beyond the summit. New weapons wait at the forge.</p>" : "") + "<button class='btn' data-next>Continue</button>");
  on("[data-next]", () => stories.length ? showStory() : close());
}
function showJournal() {
  const found = memories();
  open("journal", header("Memories") + (found.length ? found.map(i => "<div class='card'><div class='t'><b>" + STORY[i][0] + "</b>" + STORY[i][1] + "</div></div>").join("") : "<p>Nothing yet. Each heartshard gives one back.</p>"));
}
function banner(t) { say(t, hero.x, hero.y - 80, "#fff", true); }

// ---------------------------------------------------------------- drawing
function ell(x, y, rx, ry, fill) { g.fillStyle = fill; g.beginPath(); g.ellipse(x, y, rx, ry, 0, 0, 6.2832); g.fill(); }
function poly(pts, fill) { g.fillStyle = fill; g.beginPath(); g.moveTo(pts[0], pts[1]); for (let i = 2; i < pts.length; i += 2) g.lineTo(pts[i], pts[i + 1]); g.closePath(); g.fill(); }
function label(text, x, y, size, col) {
  g.font = size + "px 'Lilita One', 'Trebuchet MS', sans-serif"; g.textAlign = "center";
  g.lineWidth = 3.5; g.strokeStyle = "rgba(15,18,30,.9)"; g.lineJoin = "round";
  g.strokeText(text, x, y); g.fillStyle = col; g.fillText(text, x, y);
}
const short = v => v >= 1e6 ? (v / 1e6).toFixed(1) + "m" : v >= 1e4 ? (v / 1000).toFixed(v >= 1e5 ? 0 : 1) + "k" : String(Math.round(v * 10) / 10);
function bar(x, y, w, frac, col, text) {
  g.fillStyle = "#151a2a"; g.fillRect(x - w / 2 - 2, y - 2, w + 4, 14);
  g.fillStyle = col; g.fillRect(x - w / 2, y, w * clamp(frac, 0, 1), 10);
  label(text, x, y + 10, 12, "#fff");
}
const hash = (a, b) => { const s = Math.sin(a * 127.1 + b * 311.7) * 43758.5453; return s - Math.floor(s); };

function strokePath(p, extra, col) {
  g.strokeStyle = col; g.lineWidth = (p.w + extra) * 2; g.lineCap = "round";
  g.beginPath(); g.moveTo(PT[p.a][0], PT[p.a][1]); g.lineTo(PT[p.b][0], PT[p.b][1]); g.stroke();
}
function drawGround(vx0, vy0, vx1, vy1) {
  const step = 72;
  const seen = (y0, y1) => y1 > vy0 && y0 < vy1;
  // the wilds between the routes
  for (const z of ZONES) {
    if (!seen(z.y0, z.y1)) continue;
    g.fillStyle = z.wild; g.fillRect(-300, z.y0, WORLD.w + 600, z.y1 - z.y0);
    for (let y = Math.max(z.y0 + 20, Math.floor(vy0 / step) * step); y < Math.min(z.y1, vy1 + step); y += step)
      for (let x = Math.floor(vx0 / step) * step; x < vx1 + step; x += step) {
        const h = hash(x, y), px = x + hash(y, x) * 40, py = y + h * 40;
        poly([px - 20, py + 14, px, py - 26 - h * 14, px + 20, py + 14], z.prop);
      }
  }
  if (vy0 < WORLD.top) { g.fillStyle = ZONES[4].wild; g.fillRect(-300, vy0, WORLD.w + 600, WORLD.top - vy0); }
  if (vy1 > WORLD.h) { g.fillStyle = ZONES[0].wild; g.fillRect(-300, WORLD.h, WORLD.w + 600, vy1 - WORLD.h); }
  // routes: a dark rim first, then the ground, so junctions join up cleanly
  const near = (a, b, m) => seen(Math.min(a, b) - m, Math.max(a, b) + m);
  for (const [extra, rim] of [[9, true], [0, false]]) {
    for (const p of PATHS) {
      if (!near(PT[p.a][1], PT[p.b][1], 250)) continue;
      const z = ZONES[PT[p.b][3]];
      strokePath(p, extra, rim ? "rgba(20,16,30,.55)" : z.ground);
    }
    for (const k in PT) {
      const [x, y, r, z] = PT[k];
      if (r && seen(y - r - 10, y + r + 10)) ell(x, y, r + extra, r + extra, rim ? "rgba(20,16,30,.55)" : ZONES[z].ground);
    }
  }
  // speckles, only on walkable ground
  for (let y = Math.floor(vy0 / step) * step; y < vy1; y += step)
    for (let x = Math.floor(vx0 / step) * step; x < vx1; x += step) {
      const h = hash(x, y), o = { x: x + hash(y, x) * step, y: y + h * step };
      if (h > 0.6 || o.y <= WORLD.top || o.y >= WORLD.h) continue;
      if (onGround(o)) ell(o.x, o.y, 4 + h * 9, 2 + h * 4, ZONES[zoneAt(o.y)].speck);
    }
  PATHS.forEach(p => {
    if (!p.gate) return;
    const i = p.gate - 1, y = RIDGES[i], [x] = onPath(p, PT[p.a][0], y);
    if (y < vy0 - 120 || y > vy1 + 120) return;
    const open = gateOpen(i);
    for (const s of [-1, 1]) { const px = x + s * (p.w + 6); g.fillStyle = "#2d2c3f"; g.fillRect(px - 9, y - 56, 18, 80); ell(px, y - 58, 11, 11, open ? "#4ff0d8" : "#d8434f"); }
    if (!open) {
      g.fillStyle = "rgba(216,67,79,.6)"; g.fillRect(x - p.w, y - 28, p.w * 2, 46);
      label(i === 3 ? "🔒 The sealed door" : "🔒 " + ZONES[i + 1].name + ": " + shards() + "/" + ZONES[i + 1].need + " shards", x, y + 2, 15, "#fff");
    }
  });
}
/** Is this spot on a route, ignoring locks? */
function onGround(o) {
  for (const k in PT) { const c = PT[k]; if (c[2] && dist(o.x, o.y, c[0], c[1]) < c[2] - 8) return true; }
  return PATHS.some(p => dist(o.x, o.y, ...onPath(p, o.x, o.y)) < p.w - 8);
}

function drawSpring(s, t) {
  ell(s.x, s.y + 6, 62, 40, "#4b4d63"); ell(s.x, s.y, 56, 35, "#7b7f9c"); ell(s.x, s.y, 45, 27, "#2ad1c9");
  for (let i = 0; i < 3; i++) { const p = (t * 0.5 + i / 3) % 1; g.strokeStyle = "rgba(220,255,250," + (1 - p) + ")"; g.lineWidth = 2; g.beginPath(); g.ellipse(s.x, s.y, 45 * p, 27 * p, 0, 0, 6.2832); g.stroke(); }
}

function drawLook(look, col, x, y, t) {
  if (look === "tree") {
    g.fillStyle = "#6b4a32"; g.fillRect(x - 5, y - 12, 10, 22);
    for (let i = 0; i < 3; i++) poly([x - 27 + i * 5, y - 6 - i * 15, x, y - 38 - i * 15, x + 27 - i * 5, y - 6 - i * 15], col);
  } else if (look === "bush") {
    ell(x - 12, y, 16, 14, col); ell(x + 12, y, 16, 14, col); ell(x, y - 12, 18, 16, col);
    for (let i = 0; i < 5; i++) ell(x - 16 + i * 8, y - 14 + (i % 2) * 14, 3.5, 3.5, "#ffe9f3");
  } else if (look === "rock" ) {
    poly([x - 27, y + 10, x - 18, y - 18, x + 4, y - 27, x + 26, y - 8, x + 22, y + 12], col);
    poly([x + 4, y - 27, x + 26, y - 8, x + 22, y + 12, x + 2, y + 2], "rgba(0,0,0,.22)");
  } else if (look === "crystal") {
    for (const [dx, h] of [[-14, 28], [12, 34], [0, 50]]) { poly([x + dx - 9, y + 8, x + dx - 7, y - h + 12, x + dx, y - h, x + dx + 8, y - h + 12, x + dx + 9, y + 8], col); poly([x + dx, y - h, x + dx + 8, y - h + 12, x + dx + 9, y + 8, x + dx, y + 8], "rgba(255,255,255,.28)"); }
  } else if (look === "stump") {
    g.fillStyle = col; g.fillRect(x - 18, y - 22, 36, 30); ell(x, y + 8, 18, 8, col); ell(x, y - 22, 18, 9, "#d9b27c"); ell(x, y - 22, 9, 4.5, "#a87d4c");
    g.fillStyle = col; g.fillRect(x + 14, y - 8, 14, 7);
  } else if (look === "shroom") {
    g.fillStyle = "#eee4d0"; g.fillRect(x - 7, y - 16, 14, 26);
    g.fillStyle = col; g.beginPath(); g.ellipse(x, y - 16, 28, 24, 0, Math.PI, 0); g.fill();
    ell(x - 11, y - 27, 5, 4, "#fff"); ell(x + 9, y - 22, 4, 3, "#fff"); ell(x + 1, y - 34, 3, 2.5, "#fff");
  } else if (look === "beast") {
    const bob = Math.sin(t * 7 + x) * 2;
    ell(x, y - 8 + bob, 22, 17, col); ell(x, y - 24 + bob, 14, 12, col);
    poly([x - 13, y - 30 + bob, x - 16, y - 46 + bob, x - 4, y - 35 + bob], col); poly([x + 13, y - 30 + bob, x + 16, y - 46 + bob, x + 4, y - 35 + bob], col);
    ell(x - 5, y - 25 + bob, 3, 3, "#161622"); ell(x + 5, y - 25 + bob, 3, 3, "#161622");
    ell(x - 11, y + 8, 6, 4, "#2a2430"); ell(x + 11, y + 8, 6, 4, "#2a2430");
  }
}

function drawBoss(n, t) {
  const r = n.r, x = n.x, y = n.y + Math.sin(t * 2.5) * 3;
  ell(x - r * 0.8, y - r * 0.1, r * 0.34, r * 0.42, n.k.col); ell(x + r * 0.8, y - r * 0.1, r * 0.34, r * 0.42, n.k.col);
  ell(x, y - r * 0.35, r * 0.8, r * 0.85, n.k.col); ell(x, y - r * 0.15, r * 0.5, r * 0.5, "rgba(0,0,0,.2)");
  for (const s of [-1, 1]) poly([x + s * r * 0.35, y - r, x + s * r * 0.95, y - r * 1.7, x + s * r * 0.68, y - r * 0.75], "#efe6cf");
  ell(x - r * 0.25, y - r * 0.6, r * 0.12, r * 0.09, "#ffef7a"); ell(x + r * 0.25, y - r * 0.6, r * 0.12, r * 0.09, "#ffef7a");
}

/** The hero: a mossy stone golem with a glowing heart. */
function drawHero(t) {
  const x = hero.x, y = hero.y, f = hero.face, walk = hero.moving ? Math.sin(t * 11) * 5 : 0;
  const fx0 = Math.cos(f), fy0 = Math.sin(f);
  const body = hero.hurt > 0 ? "#e8b4b4" : "#8c97ad";
  ell(x, y + 14, 28, 12, "rgba(0,0,0,.28)");
  ell(x - 11, y + 11 + walk, 9, 7, "#5d667c"); ell(x + 11, y + 11 - walk, 9, 7, "#5d667c");
  poly([x - 23, y - 4, x - 17, y - 27, x + 1, y - 33, x + 20, y - 25, x + 24, y - 2, x + 11, y + 10, x - 13, y + 9], body);
  poly([x + 1, y - 33, x + 20, y - 25, x + 24, y - 2, x + 11, y + 10, x + 5, y - 10], "rgba(0,0,0,.16)");
  poly([x - 24, y - 14, x - 19, y - 30, x - 4, y - 34, x - 8, y - 22], "#6f9a45");
  const pulse = 5 + Math.sin(t * 4) * 1.2;
  if (fy0 > -0.5) { ell(x + fx0 * 7, y - 7, pulse + 3, pulse + 3, "rgba(79,240,216,.35)"); poly([x + fx0 * 7, y - 14, x + fx0 * 7 + 5, y - 7, x + fx0 * 7, y, x + fx0 * 7 - 5, y - 7], "#4ff0d8"); }
  const hx = x + fx0 * 5, hy = y - 33 + fy0 * 3;
  ell(hx, hy, 11, 10, "#a9b3c6");
  if (fy0 > -0.6) { ell(hx + fx0 * 4 - 4, hy + 1, 2.2, 2.2, "#4ff0d8"); ell(hx + fx0 * 4 + 4, hy + 1, 2.2, 2.2, "#4ff0d8"); }
  // fists and weapons
  const active = S.equip.length;
  S.equip.forEach((id, i) => {
    const w = WEAPONS[id], side = i % 2 ? 1 : -1, back = i > 1 ? -0.9 : 0;
    const prog = hero.target ? 1 - clamp((hero.swing[id] || 0) / w.cd, 0, 1) : 0.6;
    const swing = hero.target && prog < 0.25 ? (0.25 - prog) * 7 : 0;
    const a = f + side * (1.15 - swing + back);
    const px = x + Math.cos(a) * 27, py = y - 10 + Math.sin(a) * 20;
    ell(px, py, 7.5, 7.5, "#7a849b");
    weaponShape(g, id, px, py, f + side * (0.35 - swing), 20 + w.z * 2);
  });
  if (!active) return;
}

function weaponShape(c, id, x, y, a, len) {
  const w = WEAPONS[id], tint = ["#c9ccd4", "#8fe0b0", "#aee6ff", "#ff9a5c", "#f4c8ff"][w.z];
  c.save(); c.translate(x, y); c.rotate(a);
  c.fillStyle = "#7a5134"; c.fillRect(-4, -2.5, len, 5);
  c.fillStyle = tint; c.strokeStyle = "#1c2233"; c.lineWidth = 1.5; c.beginPath();
  if (w.t === "cleave") { c.moveTo(len - 9, -3); c.quadraticCurveTo(len + 6, -18, len + 9, -2); c.lineTo(len - 2, 3); }
  else if (w.t === "pierce") { c.moveTo(len - 5, -6); c.lineTo(len + 14, 0); c.lineTo(len - 5, 6); }
  else { c.rect(len - 7, -10, 14, 20); }
  c.closePath(); c.fill(); c.stroke(); c.restore();
}
const iconCache = {};
function weaponIcon(id) {
  if (!iconCache[id]) {
    const c = document.createElement("canvas"); c.width = c.height = 84;
    const x = c.getContext("2d"); x.scale(2, 2); weaponShape(x, id, 10, 32, -Math.PI / 4, 24);
    iconCache[id] = c.toDataURL();
  }
  return '<svg viewBox="0 0 42 42" aria-hidden="true"><image href="' + iconCache[id] + '" width="42" height="42"/></svg>';
}

function restRing(n, full) {
  ell(n.x, n.y + 6, 16, 8, "rgba(0,0,0,.18)");
  g.lineWidth = 4; g.strokeStyle = "rgba(20,26,43,.45)"; g.beginPath(); g.arc(n.x, n.y, 11, 0, 6.2832); g.stroke();
  g.strokeStyle = n.boss ? "#ffc94a" : "#5fffa0"; g.beginPath(); g.arc(n.x, n.y, 11, -1.5708, -1.5708 + 6.2832 * (1 - n.t / full)); g.stroke();
}
function bonusText(n) {
  if (n.give === "life") return ["+" + short(n.amt) + " ❤", "#ff8f8f"];
  if (n.give === "regen") return ["★ +" + n.amt + " regen", "#7dff9a"];
  if (n.give === "speed") return ["★ +" + n.amt + " speed", "#ffef7a"];
  return ["+" + short(n.amt) + " " + TYPES[n.give].icon, TYPES[n.give].col];
}
function drawNode(n, t) {
  if (n.t > 0) {
    restRing(n, n.boss ? BOSS_REST : NODE_REST);
    if (n.boss) label(n.boss.n + " returns in " + Math.ceil(n.t) + "s", n.x, n.y - 20, 13, "#ffc94a");
    return;
  }
  ell(n.x, n.y + 10, n.r + 4, n.r * 0.45, "rgba(0,0,0,.22)");
  const wob = n.hit > 0 ? Math.sin(n.hit * 90) * 3 : 0;
  g.save(); g.translate(wob, 0);
  if (n.boss) drawBoss(n, t); else drawLook(n.k.look, n.k.col, n.x, n.y, t);
  g.restore();
  const top = n.y - (n.boss ? n.r * 1.8 + 10 : n.k.look === "tree" ? 72 : 56);
  const k = n.k, d = dist(n.x, n.y, hero.x, hero.y), near = d < 230;
  if (n.boss) {
    const w = WEAPONS[n.boss.weapon];
    label(n.boss.n + (n.rank ? "  rank " + (n.rank + 1) : ""), n.x, top - 8, 16, "#ffd0d0");
    bar(n.x, top, 110, n.hp / n.max, "#e0454f", short(Math.ceil(n.hp)));
    label("drops " + w.n + " (+" + short(w.base) + ")", n.x, top - 26, 12, "#ffc94a");
    if (outmatched(n)) label("⚠ too strong for you yet", n.x, top - 42, 12, "#ff8f8f");
    else if (k.weak) label("weak " + TYPES[k.weak].icon, n.x, top - 42, 12, "#fff");
  } else {
    const [txt, col] = bonusText(n), rare = n.give === "speed" || n.give === "regen";
    if (rare) ell(n.x, n.y + 10, n.r + 14, n.r * 0.7, "rgba(255,240,140," + (0.22 + Math.sin(t * 5) * 0.1) + ")");
    if (near) {
      label(txt, n.x, top - 3, rare ? 15 : 13, col);
      bar(n.x, top, 46, n.hp / n.max, "#e0454f", short(Math.ceil(n.hp)));
      if (d < 110 && k.weak) label("weak " + TYPES[k.weak].icon, n.x, top + 24, 11, "#fff");
    } else label(txt, n.x, top + 10, rare ? 13 : 11, col);
  }
}

function draw(t, dt) {
  const tx = clamp(hero.x, W / scale / 2, WORLD.w - W / scale / 2);
  const ty = clamp(hero.y - 20, (won() ? WORLD.top : 0) + H / scale / 2 - 90, WORLD.h - H / scale / 2 + 80); // small margin so the HUD never hides the golem
  const ease = Math.min(1, dt * 9);
  if (dist(cam.x, cam.y, tx, ty) > 600) { cam.x = tx; cam.y = ty; }
  cam.x += (tx - cam.x) * ease; cam.y += (ty - cam.y) * ease;
  if (W / scale > WORLD.w) cam.x = WORLD.w / 2;
  shake = Math.max(0, shake - dt);
  const sx = shake ? (Math.random() - 0.5) * shake * 30 : 0;
  g.setTransform(DPR, 0, 0, DPR, 0, 0);
  g.fillStyle = "#1c2233"; g.fillRect(0, 0, W, H);
  g.setTransform(DPR * scale, 0, 0, DPR * scale, DPR * (W / 2 - cam.x * scale + sx), DPR * (H / 2 - cam.y * scale + sx));
  const vx0 = cam.x - W / scale / 2, vx1 = cam.x + W / scale / 2, vy0 = cam.y - H / scale / 2, vy1 = cam.y + H / scale / 2;
  const vis = o => o.x > vx0 - 120 && o.x < vx1 + 120 && o.y > vy0 - 100 && o.y < vy1 + 200;
  drawGround(vx0, vy0, vx1, vy1);
  SPRINGS.forEach(s => { if (vis(s)) drawSpring(s, t); });
  for (const n of nodes) if (n.boss && n.wind > 0) {
    ell(n.sx, n.sy, 115, 115, "rgba(255,60,60,.22)");
    ell(n.sx, n.sy, 115 * (1 - n.wind / 1.1), 115 * (1 - n.wind / 1.1), "rgba(255,60,60,.4)");
  }
  const list = [];
  for (const c of chests) if (c.t <= 0 && vis(c)) list.push([c.y, () => {
    const b = Math.sin(t * 3 + c.x) * 2;
    ell(c.x, c.y + 12, 20, 7, "rgba(0,0,0,.25)"); g.fillStyle = "#a8632e"; g.fillRect(c.x - 17, c.y - 10 + b, 34, 20);
    g.fillStyle = "#c98240"; g.beginPath(); g.ellipse(c.x, c.y - 10 + b, 17, 10, 0, Math.PI, 0); g.fill();
    g.fillStyle = "#ffc94a"; g.fillRect(c.x - 17, c.y - 11 + b, 34, 4); g.fillRect(c.x - 4, c.y - 10 + b, 8, 10);
  }]);
  for (const n of nodes) if (vis(n)) list.push([n.y, () => drawNode(n, t)]);
  list.push([hero.y, () => drawHero(t)]);
  list.sort((a, b) => a[0] - b[0]);
  for (const it of list) it[1]();
  bar(hero.x, hero.y - 62, 58, hero.hp / S.maxHp, "#45d16a", short(Math.ceil(hero.hp)));
  for (const f of fx) {
    const p = f.t / f.life;
    g.globalAlpha = 1 - p * p;
    if (f.kind === "text") label(f.text, f.x, f.y - p * 26, f.big ? 20 : 15, f.col);
    else if (f.kind === "bit") { g.fillStyle = f.col; g.fillRect(f.x - 3, f.y - 3, 6, 6); }
    else { g.strokeStyle = f.col; g.lineWidth = 6 * (1 - p); g.beginPath(); g.arc(f.x, f.y - 10, 20 + p * 14, f.a, f.a + 2.2); g.stroke(); }
    g.globalAlpha = 1;
  }
  // arrow along the route to the next guardian
  const o = objective();
  if (o && dist(o.x, o.y, hero.x, hero.y) > 330) {
    const way = route(hero, o);
    const a = Math.atan2(way.y - hero.y, way.x - hero.x), px = hero.x + Math.cos(a) * 74, py = hero.y - 12 + Math.sin(a) * 74;
    g.save(); g.translate(px, py); g.rotate(a); poly([14, 0, -8, -11, -3, 0, -8, 11], "#ffc94a"); g.restore();
  }
  // joystick
  g.setTransform(DPR, 0, 0, DPR, 0, 0);
  if (started && hero.hp < S.maxHp * 0.3) { // red edges when close to crumbling
    const v = g.createRadialGradient(W / 2, H / 2, Math.min(W, H) * 0.35, W / 2, H / 2, Math.max(W, H) * 0.65);
    v.addColorStop(0, "rgba(220,30,40,0)"); v.addColorStop(1, "rgba(220,30,40," + (0.4 + Math.sin(t * 6) * 0.12) + ")");
    g.fillStyle = v; g.fillRect(0, 0, W, H);
  }
  if (stick) {
    g.strokeStyle = "rgba(255,255,255,.55)"; g.lineWidth = 3; g.beginPath(); g.arc(stick.x, stick.y, 52, 0, 6.2832); g.stroke();
    ell(stick.x + input.x * 40, stick.y + input.y * 40, 22, 22, "rgba(255,255,255,.55)");
  }
}

/** Shared by the corner minimap (a window around the hero) and the full map. */
function drawMap(c, ox, oy, s, full) {
  const vault = won(), shown = y => vault || y > 0;
  c.lineCap = "round";
  for (const p of PATHS) {
    if (!shown(PT[p.b][1])) continue;
    c.strokeStyle = p.gate && !zoneOpen(p.gate) ? "#d8434f" : ZONES[PT[p.b][3]].ground; c.lineWidth = p.w * 2 * s;
    c.beginPath(); c.moveTo((PT[p.a][0] - ox) * s, (PT[p.a][1] - oy) * s); c.lineTo((PT[p.b][0] - ox) * s, (PT[p.b][1] - oy) * s); c.stroke();
  }
  const dot = (x, y, r, col) => { c.fillStyle = col; c.beginPath(); c.arc((x - ox) * s, (y - oy) * s, r, 0, 6.2832); c.fill(); };
  for (const k in PT) if (PT[k][2] && shown(PT[k][1])) dot(PT[k][0], PT[k][1], PT[k][2] * s, ZONES[PT[k][3]].ground);
  for (const n of nodes) if (!n.boss && n.t <= 0 && shown(n.y)) {
    const rare = n.give === "speed" || n.give === "regen";
    dot(n.x, n.y, rare ? (full ? 4.5 : 6) : (full ? 2 : 2.5), rare ? "#ffef7a" : n.k.enemy ? "#ff6b6b" : "rgba(255,255,255,.7)");
  }
  for (const ch of chests) if (ch.t <= 0 && shown(ch.y)) { c.fillStyle = "#ffc94a"; c.strokeStyle = "#000"; c.lineWidth = 1; c.fillRect((ch.x - ox) * s - 5, (ch.y - oy) * s - 4, 10, 8); c.strokeRect((ch.x - ox) * s - 5, (ch.y - oy) * s - 4, 10, 8); }
  SPRINGS.forEach((sp, i) => shown(sp.y) && dot(sp.x, sp.y, full ? 9 : 8, S.springs.includes(i) ? "#2ad1c9" : "#667"));
  c.textAlign = "center"; c.textBaseline = "middle"; c.font = (full ? 22 : 24) + "px sans-serif";
  for (const n of nodes) if (n.boss && shown(n.y)) { c.globalAlpha = n.t > 0 ? 0.35 : 1; c.fillStyle = "#fff"; c.fillText(n.boss.final ? "💀" : "👹", (n.x - ox) * s, (n.y - oy) * s); c.globalAlpha = 1; }
  c.textBaseline = "alphabetic";
  dot(hero.x, hero.y, full ? 8 : 9, "#000"); dot(hero.x, hero.y, full ? 5 : 6, "#ffef7a");
}
function drawMini() {
  const s = 224 / 1100;
  mg.save(); mg.fillStyle = "#1c2233"; mg.fillRect(0, 0, 224, 224);
  mg.beginPath(); mg.arc(112, 112, 112, 0, 6.2832); mg.clip();
  drawMap(mg, hero.x - 550, hero.y - 550, s, false);
  const o = objective();
  if (o && dist(o.x, o.y, hero.x, hero.y) > 520) { const a = Math.atan2(o.y - hero.y, o.x - hero.x); mg.font = "26px sans-serif"; mg.textAlign = "center"; mg.fillText(o.boss.final ? "💀" : "👹", 112 + Math.cos(a) * 92, 122 + Math.sin(a) * 92); }
  mg.restore();
}

// ---------------------------------------------------------------- HUD
let hudKey = "";
const SLOT_HINT = ["", "Lampwidow", "Ashen Twins", "Colossus"];
function hud() {
  const key = S.bk.join() + "|" + S.coins + "|" + S.equip.map(id => id + S.weapons[id]).join() + "|" + S.manual;
  if (key !== hudKey) {
    hudKey = key;
    const o = objective();
    $("quest").innerHTML = (ended() ? "The door is <b>shut</b>. Maren is home." : won() ? "Find <b>Maren</b> in the vault<br>Next: " + o.boss.n :
      (shards() < 7 ? "Gather the <b>heartshards</b><br>Next: " + o.boss.n : "Face the <b>Hollow Colossus</b> at the summit")) +
      '<div class="pips">' + [0, 1, 2, 3, 4, 5, 6].map(i => '<i class="' + (i < shards() ? "on" : "") + '"></i>').join("") + "</div>";
    $("coins").textContent = "◉ " + short(S.coins);
    let html = "";
    for (let i = 0; i < 4; i++) {
      const id = S.equip[i];
      html += id ? '<div class="slot" data-id="' + id + '">' + weaponIcon(id) + "<em>" + S.weapons[id] + '</em><div class="cd"></div></div>'
        : '<div class="slot">' + (i < slotCount() ? "empty" : "🔒") + "</div>";
    }
    $("slots").innerHTML = html;
    $("bShop").classList.toggle("alert", Object.keys(FORGE).some(k => S.coins >= forgePrice(k)));
    $("bBag").classList.toggle("alert", betterInBag());
  }
  for (const el of $("slots").children) {
    const id = el.dataset.id;
    if (id) el.lastChild.style.height = (clamp((hero.swing[id] || 0) / WEAPONS[id].cd, 0, 1) * 100) + "%";
  }
}

// ---------------------------------------------------------------- panels
function open(name, html) { const same = panelName === name, at = $("screen").scrollTop; panelName = name; paused = true; stick = null; input.x = input.y = 0; keys.clear(); $("panel").innerHTML = html; $("screen").hidden = false; $("screen").scrollTop = same ? at : 0; on("[data-close]", close); }
/** A title bar that stays in view, with the way out always at hand. */
const header = title => '<div class="head"><h2>' + title + '</h2><button class="x" data-close aria-label="Close">✕</button></div>';
function close() { panelName = ""; $("screen").hidden = true; paused = false; hudKey = ""; writeSave(); }
function on(sel, fn) { $("panel").querySelectorAll(sel).forEach(b => b.addEventListener("click", () => fn(b))); }

function showTitle() {
  const save = readSave();
  let old = false;
  try { old = !save && !!localStorage.getItem("stonewake-save-1"); } catch (e) { /* private mode */ }
  open("title", "<h1>Stonewake</h1>" + (old ? "<p style='color:#ffc94a'>The mountain has been rebuilt with new rules, so this is a fresh start.</p>" : "") + "<p>You are a golem woken without a heart. Smash what grows on the mountain to grow stronger, forge weapons, and take back seven heartshards from their guardians. Each one returns a memory of who carved you.</p>" +
    "<p>Every kill makes you a little stronger. Guardians drop weapons, and come back tougher: beat them again to add their attack once more.</p><p><b>Drag anywhere to walk</b> (or WASD / arrows). Attacks happen by themselves when you are close. Stand in a turquoise spring to heal. Step out of red circles.</p>" +
    '<button class="btn" id="go">' + (save ? "Continue (" + (save.bk || []).slice(0, 7).filter(k => k > 0).length + "/7 shards)" : "Wake up") + "</button>" +
    (save ? '<button class="btn dark" id="new">New game</button>' : "") + '<a class="home" href="../../">← All apps</a>');
  const begin = data => { stories.length = 0; load(data); started = true; cam.x = hero.x; cam.y = hero.y; hudKey = ""; close(); if (!S.kills) say("Smash something close by", hero.x, hero.y - 90, "#fff", true); };
  $("go").onclick = () => { wake(); begin(save); };
  if (save) $("new").onclick = () => { if (confirm("Start over? Your current golem will be lost.")) { wake(); begin(null); } };
}
function wake() { try { ac = ac || new (window.AudioContext || window.webkitAudioContext)(); ac.resume(); } catch (e) { ac = null; } }

let picked = null;
function showBag() {
  if (!S.weapons[picked]) picked = S.equip[0];
  const stat = (name, v) => "<div>" + name + "<b>" + v + "</b></div>";
  let h = header("Your golem") + "<div class='stats'>" + stat("Health", short(S.maxHp)) + stat("Regen", S.regen + "/s") + stat("Speed", S.speed) +
    Object.keys(TYPES).map(t => stat(TYPES[t].icon + " attack", short(S.atk[t]))).join("") + stat("Armour", short(S.armour)) + stat("Damage/s", short(Math.round(dpsAgainst({})))) + stat("Deaths", S.deaths) + "</div>";
  h += '<div class="section">Equipped ' + S.equip.length + "/" + slotCount() + '</div><div class="grid">';
  for (let i = 0; i < 4; i++) {
    const id = S.equip[i];
    h += id ? tile(id) : i < slotCount() ? '<div class="tile empty">empty</div>' : '<div class="tile empty">🔒<small>Beat ' + SLOT_HINT[i] + "</small></div>";
  }
  const w = WEAPONS[picked], lv = S.weapons[picked], eq = S.equip.includes(picked);
  h += '</div><div class="card' + (eq ? " eq" : "") + '">' + weaponIcon(picked) + '<div class="t"><b>' + w.n + " · lv " + lv + "</b>" + TYPES[w.t].icon + " " + short(weaponDmg(picked)) + " weapon (" + short(w.base) + " × " + lv + ") + " + short(S.atk[w.t]) + " yours = <strong>" + short(hitDmg(picked)) + "</strong> every " + w.cd + "s" +
    (w.boss >= 0 ? "<br>Beat " + BOSSES[w.boss].n + " again for +" + short(w.base) : "") + '</div><button data-eq="' + picked + '">' + (eq ? "Remove" : "Equip") + "</button></div>";
  if (S.manual) h += '<button class="btn dark" data-auto>Equip best automatically</button>';
  h += '<div class="section">All weapons</div><div class="grid">';
  for (const id of Object.keys(WEAPONS)) {
    if (S.weapons[id]) h += tile(id);
    else if (zoneOpen(WEAPONS[id].z)) h += '<div class="tile empty">?<small>' + BOSSES[WEAPONS[id].boss].n + "</small></div>";
  }
  open("bag", h + "</div>");
  on("[data-pick]", b => { picked = b.dataset.pick; showBag(); });
  on("[data-auto]", () => { S.manual = false; autoEquip(); showBag(); });
  on("[data-eq]", b => {
    const id = b.dataset.eq, i = S.equip.indexOf(id);
    if (i >= 0) { if (S.equip.length > 1) S.equip.splice(i, 1); }
    else { if (S.equip.length >= slotCount()) S.equip.pop(); S.equip.push(id); }
    S.manual = true; showBag();
  });
}
function tile(id) {
  return '<button class="tile' + (id === picked ? " sel" : "") + (S.equip.includes(id) ? " eq" : "") + '" data-pick="' + id + '">' + weaponIcon(id) + "<em>" + S.weapons[id] + "</em><small>" + TYPES[WEAPONS[id].t].icon + " " + short(weaponDmg(id)) + "</small></button>";
}

function showShop() {
  const t = forgeTier();
  let h = header("Wandering forge") + "<p>◉ " + short(S.coins) + " coins. Weapons come only from guardians; here you train the golem itself.</p>";
  for (const k in FORGE) {
    const amt = FORGE[k].amt(t), p = forgePrice(k), now = k === "life" ? S.maxHp : k === "armour" ? S.armour : S.atk[k];
    h += '<div class="card"><div class="t"><b>+' + short(amt) + " " + FORGE[k].n + "</b>now " + short(now) + (k === "armour" ? " · each point blocks 1 damage (up to 70% of a hit)" : "") + '</div><button data-buy="' + k + '"' + (S.coins < p ? " disabled" : "") + ">◉ " + short(p) + "</button></div>";
  }
  open("shop", h);
  on("[data-buy]", b => { if (buy(b.dataset.buy)) tone(700, 0.15, "triangle", 0.1, 1000); showShop(); });
}

function showMap() {
  open("map", header("The mountain") + "<p>Tap a lit spring to travel there (not while being hit).</p><canvas id='bigmap' width='540' height='" + (won() ? 1800 : 1440) + "'></canvas>");
  const c = $("bigmap"), s = 540 / WORLD.w;
  const oy = won() ? WORLD.top : 0;
  drawMap(c.getContext("2d"), 0, oy, s, true);
  c.addEventListener("click", e => {
    const r = c.getBoundingClientRect(), k = Math.min(r.width / c.width, r.height / c.height);
    const x = (e.clientX - r.left - (r.width - c.width * k) / 2) / k / s, y = (e.clientY - r.top - (r.height - c.height * k) / 2) / k / s + oy;
    const i = SPRINGS.findIndex((sp, j) => S.springs.includes(j) && dist(x, y, sp.x, sp.y) < 170);
    if (i < 0) return;
    if (hero.lastHurt < 3) { c.previousElementSibling.textContent = "Too busy fighting to travel. Get clear first."; return; }
    travel(i); close();
  });
}

function showMenu() {
  open("menu", header("Paused") + "<p>Each creature and plant is weak to one damage type (1.6× damage) and tough against another (0.6×). Carry a mix.</p>" +
    '<button class="btn dark" id="journal">Memories (' + memories().length + ')</button><button class="btn dark" id="snd">Sound: ' + (muted ? "off" : "on") + '</button><button class="btn dark" id="title">Title screen</button>');
  $("snd").onclick = () => { muted = !muted; try { localStorage.setItem(KEY + "-muted", muted ? "1" : ""); } catch (e) { /* private mode */ } showMenu(); };
  $("title").onclick = () => { writeSave(); showTitle(); };
  $("journal").onclick = showJournal;
}

function showWin() {
  const m = Math.floor(S.time / 60);
  open("win", header("") + "<h1>Home</h1><p>" + STORY[10][1] + "</p><p>You did it in " + m + " minutes with " + S.kills + " smashed and " + S.deaths + " deaths.</p>");
}

for (const [el, fn] of [[$("bBag"), showBag], [$("bShop"), () => showShop()], [$("bMenu"), showMenu], [mini, showMap]]) {
  // browsers only send "click" for the first finger down, so handle a second finger ourselves
  el.addEventListener("click", () => { if (!paused) fn(); });
  el.addEventListener("pointerup", e => { if (!e.isPrimary && !paused) { e.preventDefault(); fn(); } });
}

$("screen").addEventListener("click", e => { if (e.target === $("screen") && !["title", "story", "win"].includes(panelName)) close(); });

// ---------------------------------------------------------------- input
const keys = new Set();
const DIRS = { ArrowUp: [0, -1], KeyW: [0, -1], ArrowDown: [0, 1], KeyS: [0, 1], ArrowLeft: [-1, 0], KeyA: [-1, 0], ArrowRight: [1, 0], KeyD: [1, 0] };
function keyInput() { let x = 0, y = 0; for (const k of keys) { x += DIRS[k][0]; y += DIRS[k][1]; } input.x = clamp(x, -1, 1); input.y = clamp(y, -1, 1); }
window.addEventListener("keydown", e => {
  if (e.code === "Escape" && started && panelName !== "title") { paused ? close() : showMenu(); return; }
  if (DIRS[e.code] && !paused) { keys.add(e.code); keyInput(); e.preventDefault(); }
});
window.addEventListener("keyup", e => { if (keys.delete(e.code)) keyInput(); });
window.addEventListener("blur", () => { keys.clear(); stick = null; input.x = input.y = 0; });
view.addEventListener("pointerdown", e => {
  if (ac && ac.state !== "running") ac.resume().catch(() => {});
  if (paused || stick) return;
  stick = { id: e.pointerId, x: e.clientX, y: e.clientY };
  view.setPointerCapture(e.pointerId);
});
view.addEventListener("pointermove", e => {
  if (!stick || e.pointerId !== stick.id) return;
  let dx = (e.clientX - stick.x) / 45, dy = (e.clientY - stick.y) / 45;
  const l = Math.hypot(dx, dy);
  if (l > 1) { // drag the stick base along with the thumb
    stick.x = e.clientX - dx / l * 45; stick.y = e.clientY - dy / l * 45; dx /= l; dy /= l;
  }
  input.x = dx; input.y = dy;
});
const release = e => { if (stick && e.pointerId === stick.id) { stick = null; input.x = input.y = 0; } };
view.addEventListener("pointerup", release);
view.addEventListener("pointercancel", release);
view.addEventListener("contextmenu", e => e.preventDefault());
document.addEventListener("visibilitychange", () => { if (document.hidden) { writeSave(); if (started && !paused) showMenu(); } });
window.addEventListener("pagehide", writeSave);

// ---------------------------------------------------------------- loop
let last = performance.now(), miniClock = 0;
function frame(now) {
  const dt = Math.min(0.05, (now - last) / 1000 || 0); last = now;
  if (!paused) { step(dt); sounds(); }
  draw(now / 1000, dt);
  if (started) {
    hud();
    if ((miniClock += dt) > 0.15) { miniClock = 0; drawMini(); }
    if (now - lastSave > 3000) { lastSave = now; writeSave(); }
  }
  requestAnimationFrame(frame);
}
try { muted = !!localStorage.getItem(KEY + "-muted"); } catch (e) { /* private mode */ }
resize();
load(null);
showTitle();
drawMini();
requestAnimationFrame(frame);
