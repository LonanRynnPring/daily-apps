"use strict";
/* Drawing, controls, menus, sound and saving. */
const KEY = "stonewake-save-2";
const $ = id => document.getElementById(id);
const view = $("view"), g = view.getContext("2d");
const mini = $("mini"), mg = mini.getContext("2d");
let W = 0, H = 0, DPR = 1, scale = 1, cam = { x: 300, y: 4250 };
let vignette = null;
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
    else if (e === "dash") tone(260, 0.14, "triangle", 0.07, 620);
    else if (e === "dodge") tone(880, 0.1, "triangle", 0.06, 1320);
    else if (e === "warn") { tone(330, 0.12, "square", 0.04); setTimeout(() => tone(247, 0.18, "square", 0.04), 110); }
    else if (e === "kill") tone(520, 0.14, "triangle", 0.09, 900);
    else if (e === "chest") { tone(660, 0.12, "triangle", 0.1); setTimeout(() => tone(990, 0.2, "triangle", 0.1), 90); }
    else if (e === "hurt") tone(110, 0.15, "sawtooth", 0.06, 60);
    else if (e === "slam") { shake = 0.35; if (navigator.vibrate) navigator.vibrate(40); tone(80, 0.4, "sawtooth", 0.14, 35); }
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
    (i === 7 ? "<p style='color:#4ff0d8'>The Starless Vault is open beyond the door. New weapons wait at the forge.</p>" : "") + "<button class='btn' data-next>Continue</button>");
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
const rrect = (x, y, w, h, r) => { g.beginPath(); if (g.roundRect) g.roundRect(x, y, w, h, r); else g.rect(x, y, w, h); };
const ROOFS = ["#c4573a", "#4f7bb5", "#8f5ab0", "#d1a03a", "#3e8a5a", "#b5503f"], WALLS = ["#f0e4c8", "#e8d6ae", "#f4eadb", "#eadfc2"];
function drawHouse(x, y, i) {
  const roof = ROOFS[i % ROOFS.length], wall = WALLS[i % WALLS.length];
  ell(x, y + 58, 100, 16, "rgba(0,0,0,.25)");
  g.fillStyle = INK; g.fillRect(x - 84, y - 34, 168, 90);
  g.fillStyle = wall; g.fillRect(x - 80, y - 30, 160, 82);
  g.fillStyle = tone_(wall, 0.85); g.fillRect(x - 80, y + 36, 160, 16);
  poly([x - 100, y - 24, x - 66, y - 84, x + 66, y - 84, x + 100, y - 24], INK);
  poly([x - 94, y - 28, x - 62, y - 79, x + 62, y - 79, x + 94, y - 28], roof);
  poly([x - 94, y - 28, x - 62, y - 79, x - 40, y - 79, x - 70, y - 28], tone_(roof, 0.82));
  for (let r = 1; r < 4; r++) { g.strokeStyle = "rgba(0,0,0,.18)"; g.lineWidth = 2; g.beginPath(); g.moveTo(x - 96 + r * 6, y - 28 - r * 12.5 + 12); g.lineTo(x + 96 - r * 6, y - 28 - r * 12.5 + 12); g.stroke(); }
  g.fillStyle = INK; g.fillRect(x + 30, y - 98, 22, 36); g.fillStyle = "#9a6b52"; g.fillRect(x + 33, y - 95, 16, 30);
  g.fillStyle = INK; g.fillRect(x - 18, y + 4, 36, 48); g.fillStyle = "#7a4a2c"; g.fillRect(x - 15, y + 7, 30, 45); ell(x + 9, y + 31, 2.5, 2.5, "#ffd66b");
  for (const s of [-1, 1]) { g.fillStyle = INK; g.fillRect(x + s * 50 - 15, y - 12, 30, 30); g.fillStyle = "#9fd8f0"; g.fillRect(x + s * 50 - 12, y - 9, 24, 24); g.fillStyle = "#fff"; g.fillRect(x + s * 50 - 1, y - 9, 2, 24); g.fillRect(x + s * 50 - 12, y + 2, 24, 2); }
}
function drawLake() {
  const L = LAKE;
  ell(L.x, L.y + 8, L.rx + 18, L.ry + 18, INK); ell(L.x, L.y, L.rx + 8, L.ry + 8, "#e9f4fb"); ell(L.x, L.y, L.rx, L.ry, "#8fc3e3");
  ell(L.x - 30, L.y - 30, L.rx - 40, L.ry - 40, "#a9d6ee"); ell(L.x - 70, L.y - 70, L.rx - 150, L.ry - 150, "#c4e6f6");
  g.strokeStyle = "rgba(255,255,255,.55)"; g.lineWidth = 3; g.lineCap = "round";
  for (let i = 0; i < 9; i++) {
    const a = i * 0.7 + 0.3, r1 = 40 + hash(i, 1) * 90, x = L.x + Math.cos(a) * r1, y = L.y + Math.sin(a) * r1 * 0.85;
    g.beginPath(); g.moveTo(x, y); g.lineTo(x + 30 + hash(i, 2) * 40, y - 12 + hash(i, 3) * 24); g.lineTo(x + 60 + hash(i, 4) * 40, y + hash(i, 5) * 30); g.stroke();
  }
}
function blockedWild(x, y) {
  for (const h of HOUSES) if (Math.abs(x - h[0]) < 190 && Math.abs(y - h[1]) < 140) return true;
  return ((x - LAKE.x) / (LAKE.rx + 50)) ** 2 + ((y - LAKE.y) / (LAKE.ry + 50)) ** 2 < 1;
}
function drawGround(vx0, vy0, vx1, vy1) {
  const inView = (x0, y0, x1, y1) => x1 > vx0 && x0 < vx1 && y1 > vy0 && y0 < vy1;
  const fillZones = () => {
    for (const z of ZONES) {
      let [x0, y0, x1, y1] = z.rect;
      if (x0 <= 0) x0 = -700; if (y0 <= 0) y0 = -700; if (x1 >= WORLD.w) x1 = WORLD.w + 700; if (y1 >= WORLD.h) y1 = WORLD.h + 700;
      if (inView(x0, y0, x1, y1)) { g.fillStyle = z.wild; g.fillRect(x0, y0, x1 - x0, y1 - y0); }
    }
  };
  fillZones();
  // the wilds between the routes
  for (let y = Math.floor(vy0 / 56) * 56; y < vy1 + 80; y += 56)
    for (let x = Math.floor(vx0 / 62) * 62 - 62; x < vx1 + 62; x += 62) {
      const h = hash(x, y), h2 = hash(y, x), px = x + h2 * 44 + ((y / 56) % 2) * 31, py = y + h * 34;
      if (h > 0.86 || blockedWild(px, py)) continue;
      const z = zoneAt(clamp(px, 1, WORLD.w - 1), clamp(py, 1, WORLD.h - 1));
      if (z === 3 && h2 > 0.9) { // glowing cracks in the canyon floor
        g.strokeStyle = "rgba(255,130,50,.5)"; g.lineWidth = 3; g.lineCap = "round"; g.beginPath(); g.moveTo(px, py); g.lineTo(px + 22, py + 7); g.lineTo(px + 38, py - 3); g.stroke(); continue;
      }
      stamp(g, wildSprite(z, h2 < 0.45 ? 0 : h2 < 0.82 ? 1 : 2), px, py);
    }
  g.globalAlpha = 0.45; fillZones(); g.globalAlpha = 1;
  if (inView(LAKE.x - LAKE.rx - 30, LAKE.y - LAKE.ry - 30, LAKE.x + LAKE.rx + 30, LAKE.y + LAKE.ry + 30)) drawLake();
  for (const h of HOUSES) if (inView(h[0] - 200, h[1] - 150, h[0] + 200, h[1] + 150)) {
    g.fillStyle = INK; rrect(h[0] - 176, h[1] - 126, 352, 252, 28); g.fill();
    g.fillStyle = "#79974a"; rrect(h[0] - 170, h[1] - 120, 340, 240, 24); g.fill();
    g.fillStyle = "#8aa95a"; for (let i = 0; i < 14; i++) g.fillRect(h[0] - 160 + hash(i, h[0]) * 320, h[1] - 110 + hash(h[1], i) * 220, 6, 3);
  }
  // routes: outline, a lighter verge, then textured ground, so junctions join up cleanly
  for (const layer of [0, 1, 2]) {
    const extra = [11, 7, -3][layer];
    const paint = z => layer === 0 ? INK : layer === 1 ? tone_(ZONES[z].ground, 0.72) : groundTile(g, z, ZONES[z].ground);
    for (const p of PATHS) {
      const [ax, ay] = PT[p.a], [bx, by] = PT[p.b], m = p.w + 20;
      if (!inView(Math.min(ax, bx) - m, Math.min(ay, by) - m, Math.max(ax, bx) + m, Math.max(ay, by) + m)) continue;
      strokePath(p, extra, paint(PT[p.b][3]));
    }
    for (const k in PT) {
      const [x, y, r, z] = PT[k];
      if (r && inView(x - r - 14, y - r - 14, x + r + 14, y + r + 14)) ell(x, y, r + extra, r + extra, paint(z));
    }
  }
  HOUSES.forEach((h, i) => { if (inView(h[0] - 110, h[1] - 110, h[0] + 110, h[1] + 70)) drawHouse(h[0], h[1], i); });
  GATES.forEach(([x, y], i) => {
    if (!inView(x - 140, y - 140, x + 140, y + 140)) return;
    const p = PATHS.find(q => q.gate === i + 1), horiz = Math.abs(PT[p.b][0] - PT[p.a][0]) > Math.abs(PT[p.b][1] - PT[p.a][1]);
    const open = gateOpen(i);
    for (const s of [-1, 1]) {
      const px = horiz ? x : x + s * (p.w + 6), py = horiz ? y + s * (p.w + 6) : y;
      g.fillStyle = "#2d2c3f"; g.fillRect(px - 9, py - 56, 18, 80); ell(px, py - 58, 11, 11, open ? "#4ff0d8" : "#d8434f");
    }
    if (!open) {
      g.fillStyle = "rgba(216,67,79,.6)";
      if (horiz) g.fillRect(x - 23, y - p.w, 46, p.w * 2); else g.fillRect(x - p.w, y - 28, p.w * 2, 46);
      label(i === 3 ? "🔒 The sealed door" : "🔒 " + ZONES[i + 1].name + ": " + shards() + "/" + ZONES[i + 1].need + " shards", x, horiz ? y - p.w - 74 : y + 2, 15, "#fff");
    }
  });
}
function drawSpring(s, t) {
  stamp(g, springSprite(), s.x, s.y);
  for (let i = 0; i < 3; i++) { const p = (t * 0.5 + i / 3) % 1; g.strokeStyle = "rgba(235,255,252," + (1 - p) * 0.8 + ")"; g.lineWidth = 2; g.beginPath(); g.ellipse(s.x, s.y, 44 * p, 26 * p, 0, 0, 6.2832); g.stroke(); }
  for (let i = 0; i < 4; i++) { const p = (t * 0.7 + i / 4) % 1; ell(s.x - 24 + i * 16, s.y - p * 34, 2.5 * (1 - p), 2.5 * (1 - p), "#dffff8"); }
}

function drawBoss(n, t) {
  const id = n.boss.id, floating = id === 8 || id === 9 || id === 10;
  const breathe = Math.sin(t * 2.4 + id);
  const fade = n.act && n.act.m === "blink" ? Math.max(0.12, 1 - n.act.t / n.act.wind) : 1;
  if (fade < 1) g.globalAlpha = fade;
  stamp(g, bossSprite(id), n.x, n.y - (n.lift || 0) + (floating ? breathe * 6 - 8 : 0) + 8, hero.x < n.x && id === 3, 1 - (n.hit > 0 ? 0.06 : 0) + breathe * 0.012, 1 - breathe * 0.02 + (n.hit > 0 ? 0.05 : 0));
  g.globalAlpha = 1;
}

function golemView(f) {
  const fx0 = Math.cos(f), fy0 = Math.sin(f), view = Math.abs(fx0) > 0.72 ? "side" : fy0 < 0 ? "back" : "front";
  return [view, view === "side" && fx0 < 0];
}

/* Telegraphs and hazards from guardian moves. Ground marks go under everything, flying things on top. */
const WARN = "rgba(255,60,60,.22)", WARN_FILL = "rgba(255,60,60,.42)";
function wedge(x, y, a, spread, len, fill) { g.fillStyle = fill; g.beginPath(); g.moveTo(x, y); g.arc(x, y, len, a - spread, a + spread); g.closePath(); g.fill(); }
function lane(x, y, a, len, w, fill) { g.save(); g.translate(x, y); g.rotate(a); g.fillStyle = fill; g.fillRect(0, -w, len, w * 2); g.restore(); }
function drawHazards(t, air) {
  for (const h of hazards) {
    const p = clamp(h.t / (h.delay || 1), 0, 1);
    if (!air) {
      if (h.kind === "drop") {
        ell(h.x, h.y, h.r, h.r * 0.8, WARN); ell(h.x, h.y, h.r * p, h.r * 0.8 * p, WARN_FILL);
      } else if (h.kind === "pool") {
        const fadeIn = Math.min(1, h.t * 4), out = Math.min(1, (h.life - h.t) * 2), a = Math.min(fadeIn, out);
        if (h.pool === "web") {
          ell(h.x, h.y, h.r, h.r * 0.8, "rgba(235,235,255," + 0.3 * a + ")");
          g.strokeStyle = "rgba(255,255,255," + 0.6 * a + ")"; g.lineWidth = 2;
          for (let i = 0; i < 8; i++) { const b = i * 0.785; g.beginPath(); g.moveTo(h.x, h.y); g.lineTo(h.x + Math.cos(b) * h.r, h.y + Math.sin(b) * h.r * 0.8); g.stroke(); }
          for (const k of [0.35, 0.7]) { g.beginPath(); g.ellipse(h.x, h.y, h.r * k, h.r * 0.8 * k, 0, 0, 6.2832); g.stroke(); }
        } else {
          ell(h.x, h.y, h.r, h.r * 0.8, "rgba(255,90,30," + 0.55 * a + ")");
          ell(h.x, h.y, h.r * (0.55 + Math.sin(t * 6 + h.x) * 0.08), h.r * 0.44, "rgba(255,210,90," + 0.6 * a + ")");
        }
      } else if (h.kind === "cone") {
        wedge(h.x, h.y, h.a, h.spread, h.len, WARN); wedge(h.x, h.y, h.a, h.spread, h.len * p, WARN_FILL);
      } else if (h.kind === "cross") {
        for (let k = 0; k < 4; k++) { const a = h.a + k * Math.PI / 2; lane(h.x, h.y, a, h.len, h.w, WARN); lane(h.x, h.y, a, h.len * p, h.w, WARN_FILL); }
      } else if (h.kind === "ring") {
        if (h.t < h.delay) { g.strokeStyle = "rgba(255,60,60," + (0.25 + p * 0.4) + ")"; g.lineWidth = 6; g.beginPath(); g.ellipse(h.x, h.y, h.r0 + 30 * p, (h.r0 + 30 * p) * 0.85, 0, 0, 6.2832); g.stroke(); }
        else if (h.R) {
          g.strokeStyle = "rgba(200,235,255,.85)"; g.lineWidth = 24; g.beginPath(); g.ellipse(h.x, h.y, h.R, h.R, 0, 0, 6.2832); g.stroke();
          g.strokeStyle = "rgba(255,255,255,.9)"; g.lineWidth = 6; g.stroke();
        }
      }
    } else if (h.kind === "drop") { // a blob falling onto its mark
      const fall = (1 - p) * 220;
      ell(h.x, h.y - fall - 10, 12, 12, h.pool === "web" ? "#f4f4ff" : "#ff7a2a");
    } else if (h.kind === "orb" || h.kind === "shot") {
      const s = h.kind === "orb" ? h.r * Math.min(1, 0.3 + h.t * 1.5) : h.r, col = h.owner.boss.col;
      if (h.kind === "shot") ell(h.x - h.vx * 0.05, h.y - h.vy * 0.05, s * 0.8, s * 0.8, "rgba(255,150,60,.35)");
      ell(h.x, h.y - 14, s + 8 + Math.sin(t * 8 + h.x) * 2, s + 8, "rgba(255,240,200,.22)");
      ell(h.x, h.y - 14, s, s, h.kind === "shot" ? "#ff8a3a" : col); ell(h.x - s * 0.3, h.y - 14 - s * 0.3, s * 0.35, s * 0.35, "#fff");
    }
  }
}
/** Marks for guardian moves that the guardian does with its own body. */
function drawActs() {
  for (const n of nodes) {
    const A = n.act;
    if (!A || n.t > 0) continue;
    if (A.m === "charge" && A.t < A.wind) {
      const p = A.t / A.wind;
      lane(n.x, n.y, A.a, 460, n.r, WARN); lane(n.x, n.y, A.a, 460 * p, n.r, WARN_FILL);
    } else if (A.m === "leap" || A.m === "blink") {
      const r = A.m === "leap" ? LEAP_R : BLINK_R, p = A.t / A.wind;
      ell(A.tx, A.ty, r, r, WARN); ell(A.tx, A.ty, r * p, r * p, WARN_FILL);
      if (A.m === "leap") ell(n.x, n.y + 10, n.r * (1 - n.lift / 220), n.r * 0.4, "rgba(0,0,0,.3)");
    } else if (A.m === "volley") {
      ell(n.x, n.y - 30, 30 + A.t * 40, 30 + A.t * 40, "rgba(255,140,60," + (0.15 + A.t * 0.5) + ")");
    }
  }
}

/** The hero: a mossy stone golem with a glowing heart. */
function drawHero(t) {
  const x = hero.x, y = hero.y, f = hero.face, step_ = hero.moving ? Math.sin(t * 12) : 0, bob = hero.moving ? Math.abs(step_) * -3 : Math.sin(t * 2.2) * -1;
  const fx0 = Math.cos(f), fy0 = Math.sin(f);
  const view = Math.abs(fx0) > 0.72 ? "side" : fy0 < 0 ? "back" : "front", flip = view === "side" && fx0 < 0;
  ell(x, y + 14, 31, 13, "rgba(0,0,0,.34)");
  g.strokeStyle = "rgba(99,255,226,.5)"; g.lineWidth = 2.5; g.beginPath(); g.ellipse(x, y + 13, 33, 15, 0, 0, 6.2832); g.stroke();
  for (const s of [-1, 1]) { const fy = y + 11 + Math.max(0, s * step_) * -6; ell(x + s * 11, fy, 10.5, 8.5, INK); ell(x + s * 11, fy, 8.5, 6.5, "#69748f"); ell(x + s * 10, fy - 2, 4, 2.5, "#97a3bd"); }
  const arms = () => S.equip.map((id, i) => {
    const w = WEAPONS[id], side = i % 2 ? 1 : -1, back = i > 1 ? -0.9 : 0;
    const prog = hero.target ? 1 - clamp((hero.swing[id] || 0) / w.cd, 0, 1) : 0.6;
    const swing = hero.target && prog < 0.25 ? (0.25 - prog) * 7 : 0;
    const a = f + side * (1.2 - swing + back);
    return { id, w, px: x + Math.cos(a) * 34, py: y - 10 + bob + Math.sin(a) * 22, aim: f + side * (0.35 - swing) };
  });
  const list = arms(), arm = h => { weaponShape(g, h.id, h.px, h.py, h.aim); ell(h.px, h.py, 8.5, 8.5, INK); ell(h.px, h.py, 6.6, 6.6, "#8894ae"); ell(h.px - 2, h.py - 2, 2.6, 2.6, "#bcc6da"); };
  list.filter(h => h.py < y - 10).forEach(arm);
  if (hero.hurt > 0) g.globalAlpha = 0.55;
  if (hero.dash > 0) g.globalAlpha = 0.75;
  stamp(g, golemSprite(view), x, y + 7 + bob, false, (flip ? -1 : 1) * 1.2, 1.2);
  g.globalAlpha = 1;
  if (view !== "back") {
    const cx = x + (view === "side" ? fx0 * 11 : fx0 * 6), cy = y - 8 + bob, pulse = 5 + Math.sin(t * 4) * 1.2;
    ell(cx, cy, pulse + 6, pulse + 6, "rgba(79,240,216,.16)"); ell(cx, cy, pulse + 2, pulse + 2, "rgba(79,240,216,.3)");
    poly([cx, cy - 7, cx + 5.5, cy, cx, cy + 7, cx - 5.5, cy], "#4ff0d8"); poly([cx, cy - 4, cx + 2, cy - 1, cx, cy + 1, cx - 3, cy - 1], "#eafffb");
  }
  list.filter(h => h.py >= y - 10).forEach(arm);
}

function weaponShape(c, id, x, y, a) {
  const w = WEAPONS[id], s = weaponSprite(id, w.t, w.z);
  c.save(); c.translate(x, y); c.rotate(a); c.drawImage(s.c, -s.x, -s.y, s.w, s.h); c.restore();
}
const iconCache = {};
function weaponIcon(id) {
  if (!iconCache[id]) {
    const c = document.createElement("canvas"); c.width = c.height = 126;
    const x = c.getContext("2d"); x.scale(3, 3); x.translate(21, 21); x.scale(1.25, 1.25); x.translate(-21, -21); weaponShape(x, id, 10, 32, -Math.PI / 4);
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
  ell(n.x, n.y + 11, n.boss ? n.r * 1.25 : n.r + 3, n.r * 0.42, "rgba(0,0,0,.25)");
  const wob = n.hit > 0 ? Math.sin(n.hit * 90) * 3 : 0;
  if (n.boss) { g.save(); g.translate(wob, 0); drawBoss(n, t); g.restore(); }
  else {
    const k0 = n.k, alive = n.k.enemy, breathe = alive ? Math.sin(t * 6 + n.x) : Math.sin(t * 1.3 + n.x) * 0.3;
    const walker = alive && k0.look !== "beast", hop = walker && n.mv ? -Math.abs(Math.sin(t * 11 + n.x)) * 7 : 0;
    stamp(g, foeSprite(n.kind, n.k.look, n.k.col), n.x + wob, n.y + hop + (n.kind === "moth" || n.kind === "imp" ? breathe * 4 - 6 : 0), alive && hero.x < n.x, 1 - breathe * 0.02, 1 + breathe * 0.035);
    if (walker) { // plants and rocks that move wear angry eyes
      const ey = n.y + hop + ({ tree: -46, bush: -20, rock: -18, stump: -24, shroom: -26, crystal: -32 }[k0.look] || -22), look = clamp((hero.x - n.x) / 60, -1, 1) * 2;
      for (const s of [-1, 1]) { ell(n.x + s * 8, ey, 5.5, 6.5, INK); ell(n.x + s * 8, ey, 4.2, 5.2, "#fff"); ell(n.x + s * 8 + look, ey + 1, 2.2, 2.6, "#d8232f"); }
      g.strokeStyle = INK; g.lineWidth = 3; g.lineCap = "round"; g.beginPath(); g.moveTo(n.x - 15, ey - 11); g.lineTo(n.x - 3, ey - 6); g.moveTo(n.x + 15, ey - 11); g.lineTo(n.x + 3, ey - 6); g.stroke();
    }
  }
  const top = n.y - (n.boss ? 118 : n.k.look === "tree" ? 74 : 58);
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
  const ty = clamp(hero.y - 20, H / scale / 2 - 90, WORLD.h - H / scale / 2 + 80); // small margin so the HUD never hides the golem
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
  const vis = o => o.x > vx0 - 130 && o.x < vx1 + 130 && o.y > vy0 - 100 && o.y < vy1 + 200;
  drawGround(vx0, vy0, vx1, vy1);
  SPRINGS.forEach(s => { if (vis(s)) drawSpring(s, t); });
  drawHazards(t, false);
  drawActs();
  for (const n of nodes) if (n.boss && n.wind > 0) {
    ell(n.sx, n.sy, 115, 115, "rgba(255,60,60,.22)");
    ell(n.sx, n.sy, 115 * (1 - n.wind / 1.1), 115 * (1 - n.wind / 1.1), "rgba(255,60,60,.4)");
  }
  const list = [];
  for (const c of chests) if (c.t <= 0 && vis(c)) list.push([c.y, () => {
    ell(c.x, c.y + 13, 21, 8, "rgba(0,0,0,.28)");
    stamp(g, chestSprite(), c.x, c.y + Math.sin(t * 3 + c.x) * 2);
    const p = (t * 0.8 + c.x * 0.01) % 1; if (p < 0.5) { const s = Math.sin(p * 6.2832) * 6; poly([c.x + 12, c.y - 16 - s, c.x + 14, c.y - 18, c.x + 12 + s, c.y - 16, c.x + 14, c.y - 14, c.x + 12, c.y - 16 + s, c.x + 10, c.y - 14, c.x + 12 - s, c.y - 16, c.x + 10, c.y - 18], "#fff8cf"); }
  }]);
  for (const n of nodes) if (vis(n)) list.push([n.y, () => drawNode(n, t)]);
  list.push([hero.y, () => drawHero(t)]);
  list.sort((a, b) => a[0] - b[0]);
  for (const it of list) it[1]();
  drawHazards(t, true);
  bar(hero.x, hero.y - 72, 58, hero.hp / S.maxHp, "#45d16a", short(Math.ceil(hero.hp)));
  for (const f of fx) {
    const p = f.t / f.life;
    g.globalAlpha = 1 - p * p;
    if (f.kind === "text") label(f.text, f.x, f.y - p * 26, f.big ? 20 : 15, f.col);
    else if (f.kind === "ghost") { const [v, fl] = golemView(f.face); g.globalAlpha = 0.4 * (1 - p); stamp(g, golemSprite(v), f.x, f.y + 7, false, (fl ? -1 : 1) * 1.2, 1.2); }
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
  drawWeather(g, zoneAt(hero.x, hero.y), t, W, H, cam.x * scale, cam.y * scale);
  if (!vignette || vignette.W !== W || vignette.H !== H) {
    const v = g.createRadialGradient(W / 2, H / 2, Math.min(W, H) * 0.45, W / 2, H / 2, Math.max(W, H) * 0.75);
    v.addColorStop(0, "rgba(10,8,24,0)"); v.addColorStop(1, "rgba(10,8,24,.38)");
    vignette = { W, H, v };
  }
  g.fillStyle = vignette.v; g.fillRect(0, 0, W, H);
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
  const vault = won(), shown = (x, y) => vault || zoneAt(x, y) < 4;
  c.lineCap = "round";
  ZONES.forEach((z, i) => { if (i < 4 || vault) { c.fillStyle = z.wild; c.fillRect((z.rect[0] - ox) * s, (z.rect[1] - oy) * s, (z.rect[2] - z.rect[0]) * s, (z.rect[3] - z.rect[1]) * s); } });
  for (const p of PATHS) {
    if (!shown(PT[p.b][0], PT[p.b][1])) continue;
    c.strokeStyle = p.gate && !zoneOpen(p.gate) ? "#d8434f" : ZONES[PT[p.b][3]].ground; c.lineWidth = p.w * 2 * s;
    c.beginPath(); c.moveTo((PT[p.a][0] - ox) * s, (PT[p.a][1] - oy) * s); c.lineTo((PT[p.b][0] - ox) * s, (PT[p.b][1] - oy) * s); c.stroke();
  }
  const dot = (x, y, r, col) => { c.fillStyle = col; c.beginPath(); c.arc((x - ox) * s, (y - oy) * s, r, 0, 6.2832); c.fill(); };
  for (const k in PT) if (PT[k][2] && shown(PT[k][0], PT[k][1])) dot(PT[k][0], PT[k][1], PT[k][2] * s, ZONES[PT[k][3]].ground);
  for (const n of nodes) if (!n.boss && n.t <= 0 && shown(n.x, n.y)) {
    const rare = n.give === "speed" || n.give === "regen";
    dot(n.x, n.y, rare ? (full ? 4.5 : 6) : (full ? 2 : 2.5), rare ? "#ffef7a" : n.k.enemy ? "#ff6b6b" : "rgba(255,255,255,.7)");
  }
  for (const ch of chests) if (ch.t <= 0 && shown(ch.x, ch.y)) { c.fillStyle = "#ffc94a"; c.strokeStyle = "#000"; c.lineWidth = 1; c.fillRect((ch.x - ox) * s - 5, (ch.y - oy) * s - 4, 10, 8); c.strokeRect((ch.x - ox) * s - 5, (ch.y - oy) * s - 4, 10, 8); }
  SPRINGS.forEach((sp, i) => shown(sp.x, sp.y) && dot(sp.x, sp.y, full ? 9 : 8, S.springs.includes(i) ? "#2ad1c9" : "#667"));
  c.textAlign = "center"; c.textBaseline = "middle"; c.font = (full ? 22 : 24) + "px sans-serif";
  for (const n of nodes) if (n.boss && shown(n.x, n.y)) { c.globalAlpha = n.t > 0 ? 0.35 : 1; c.fillStyle = "#fff"; c.fillText(n.boss.final ? "💀" : "👹", (n.x - ox) * s, (n.y - oy) * s); c.globalAlpha = 1; }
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
      (shards() < 7 ? "Gather the <b>heartshards</b><br>Next: " + o.boss.n : "Face the <b>Hollow Colossus</b> at the sealed door")) +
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
  const dashLeft = clamp(hero.dashCd / DASH_COOLDOWN, 0, 1);
  $("dashcd").style.height = (dashLeft * 100) + "%";
  $("bDash").classList.toggle("ready", dashLeft <= 0);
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
    "<p>Every kill makes you a little stronger. Guardians drop weapons, and come back tougher: beat them again to add their attack once more.</p><p><b>Drag anywhere to walk</b> (or WASD / arrows). Attacks happen by themselves when you are close. Stand in a turquoise spring to heal.</p><p><b>Tap Dodge</b> (or Space) to roll: nothing can hurt you mid-roll. Every guardian has its own move. Red marks show where it will land, so walk clear or roll through.</p>" +
    '<button class="btn" id="go">' + (save ? "Continue (" + (save.bk || []).slice(0, 7).filter(k => k > 0).length + "/7 shards)" : "Wake up") + "</button>" +
    (save ? '<button class="btn dark" id="new">New game</button>' : "") + '<a class="home" href="../../">← All apps</a>');
  const begin = data => { duel = null; engaged = 0; stories.length = 0; load(data); started = true; cam.x = hero.x; cam.y = hero.y; hudKey = ""; close(); if (!S.kills) say("Smash something close by", hero.x, hero.y - 90, "#fff", true); };
  $("go").onclick = () => { wake(); begin(save); };
  if (save) $("new").onclick = () => { if (confirm("Start over? Your current golem will be lost.")) { wake(); begin(null); } };
}
function wake() { try { ac = ac || new (window.AudioContext || window.webkitAudioContext)(); ac.resume(); jukebox = jukebox || makeJukebox(ac, ac.destination); } catch (e) { ac = null; } }
let jukebox = null, musicOff = false;
/* Fight music waits until you have traded blows for a second, and drops as soon as you leave. */
let duel = null, engaged = 0, away = 0;
function trackFight(dt) {
  if (duel) {
    const gone = duel.t > 0 || !nodes.includes(duel) || dist(duel.x, duel.y, hero.x, hero.y) - duel.r > 160; // room to dodge a slam
    away = gone ? away + dt : 0;
    if (away > 0.2) { duel = null; engaged = 0; }
  } else if (hero.target && hero.target.boss && hero.target.t <= 0) {
    engaged += dt;
    if (engaged >= 1) { duel = hero.target; away = 0; }
  } else engaged = Math.max(0, engaged - dt);
}
/** Which tune suits what is happening right now. */
function mood() {
  if (musicOff || !started || document.hidden) return null;
  const area = ["birch", "mire", "frost", "cinder", "vault"][zoneAt(hero.x, hero.y)];
  if (!duel) return area;
  return duel.boss.id === 10 ? "visitor" : area + "+";
}
let beat = performance.now();
setInterval(() => {
  const now = performance.now(), dt = Math.min(0.2, (now - beat) / 1000); beat = now;
  if (!paused) trackFight(dt);
  if (!jukebox) return;
  jukebox.set(mood()); jukebox.pump();
}, 60);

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
  open("map", header("The mountain") + "<p>Tap a lit spring to travel there (not while being hit).</p><canvas id='bigmap' width='540' height='" + Math.round(WORLD.h * 540 / WORLD.w) + "'></canvas>");
  const c = $("bigmap"), s = 540 / WORLD.w;
  const oy = 0;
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
  open("menu", header("Paused") + "<p>Many creatures and plants are weak to one damage type (1.6× damage), and a few later ones resist another (0.6×). Foes always keep the same weakness and bonus, and live in the same places. Carry a mix.</p>" +
    '<button class="btn dark" id="journal">Memories (' + memories().length + ')</button><button class="btn dark" id="mus">Music: ' + (musicOff ? "off" : "on") + '</button><button class="btn dark" id="snd">Sound effects: ' + (muted ? "off" : "on") + '</button><button class="btn dark" id="title">Title screen</button>');
  $("mus").onclick = () => { musicOff = !musicOff; try { localStorage.setItem(KEY + "-nomusic", musicOff ? "1" : ""); } catch (e) { /* private mode */ } wake(); showMenu(); };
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

// the roll answers the moment a finger lands, even while another finger steers
$("bDash").addEventListener("pointerdown", e => { e.preventDefault(); e.stopPropagation(); if (!paused && started) requestDash(); });
$("bDash").addEventListener("contextmenu", e => e.preventDefault());

$("screen").addEventListener("click", e => { if (e.target === $("screen") && !["title", "story", "win"].includes(panelName)) close(); });

// ---------------------------------------------------------------- input
const keys = new Set();
const DIRS = { ArrowUp: [0, -1], KeyW: [0, -1], ArrowDown: [0, 1], KeyS: [0, 1], ArrowLeft: [-1, 0], KeyA: [-1, 0], ArrowRight: [1, 0], KeyD: [1, 0] };
function keyInput() { let x = 0, y = 0; for (const k of keys) { x += DIRS[k][0]; y += DIRS[k][1]; } input.x = clamp(x, -1, 1); input.y = clamp(y, -1, 1); }
window.addEventListener("keydown", e => {
  if (e.code === "Escape" && started && panelName !== "title") { paused ? close() : showMenu(); return; }
  if ((e.code === "Space" || e.code === "ShiftLeft" || e.code === "ShiftRight") && !paused && started) { if (!e.repeat) requestDash(); e.preventDefault(); return; }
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
document.addEventListener("visibilitychange", () => { if (ac) { if (document.hidden) ac.suspend(); else ac.resume().catch(() => {}); } if (document.hidden) { writeSave(); if (started && !paused) showMenu(); } });
window.addEventListener("pagehide", writeSave);

// ---------------------------------------------------------------- loop
let last = performance.now(), miniClock = 0;
function frame(now) {
  const dt = Math.min(0.05, (now - last) / 1000 || 0); last = now;
  requestAnimationFrame(frame); // first, so one bad frame can never stop the game
  try {
    if (!paused) { step(dt); sounds(); }
    draw(now / 1000, dt);
    if (started) {
      hud();
      if ((miniClock += dt) > 0.15) { miniClock = 0; drawMini(); }
      if (now - lastSave > 3000) { lastSave = now; writeSave(); }
    }
  } catch (e) { if (window.console) console.error(e); }
}
try { musicOff = !!localStorage.getItem(KEY + "-nomusic"); muted = !!localStorage.getItem(KEY + "-muted"); } catch (e) { /* private mode */ }
resize();
load(null);
showTitle();
drawMini();
requestAnimationFrame(frame);
