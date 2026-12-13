// Bridge Blitz living scene: boats, birds, weather, particles, scorch marks, the finish gate and banners.
window.BBScene = (() => {
  "use strict";
  const TAU = Math.PI * 2, INK = "#1b2440";
  const R = () => Math.random();

  let parts = [], scorch = [], flash = 0, bannerText = null, bannerT = 0;
  function reset() { parts = []; scorch = []; flash = 0; bannerT = 0; }

  // ---------------------------------------------------------------- particles (world space)
  function add(p) {
    if (parts.length > 220) parts.shift();
    parts.push(Object.assign({ t: 0, life: 0.6, vx: 0, vy: 0, vz: 0, g: 9, size: 0.08, spin: R() * TAU }, p));
  }
  function helmet(x, z, color) {
    add({ kind: "helmet", x, y: 1, z, vx: (R() - 0.5) * 4, vy: 3 + R() * 2.5, vz: 2 + R() * 3, color, size: 0.14, life: 0.8 });
  }
  function sparks(x, y, z, color) {
    for (let k = 0; k < 4; k++) add({ kind: "spark", x, y, z, vx: (R() - 0.5) * 5, vy: R() * 3, vz: -1 - R() * 3, color, size: 0.05, life: 0.22 });
  }
  function coins(x, z) {
    for (let k = 0; k < 3; k++) add({ kind: "coin", x, y: 0.8, z, vx: (R() - 0.5) * 2.5, vy: 3 + R() * 2, vz: R() - 0.5, size: 0.09, life: 0.55 });
  }
  function dust(x, z) {
    add({ kind: "dust", x, y: 0.05, z, vx: (R() - 0.5) * 0.8, vy: 0.4, vz: -2.5, g: 0, size: 0.09, life: 0.45, color: "#efe6d4" });
  }
  function sparkle(x, z, color) {
    for (let k = 0; k < 14; k++) add({ kind: "star", x: x + (R() - 0.5) * 1.8, y: R() * 1.4, z: z + R() * 0.6, vy: 1 + R() * 2.5, g: 2, color, size: 0.12, life: 0.7 });
  }
  function confetti() {
    for (let k = 0; k < 70; k++) add({ kind: "confetti", x: (R() - 0.5) * 6, y: 2 + R() * 3, z: 1 + R() * 6, vx: R() - 0.5, vy: R() * 2, g: 3, size: 0.09, life: 1.4, color: ["#ff5a6a", "#ffd23f", "#4fd1ff", "#6dff9a", "#c98bff"][k % 5] });
  }
  function muzzle(x, z) { add({ kind: "muzzle", x, y: 1.05, z, g: 0, size: 0.17, life: 0.06 }); }
  function scorchAt(x, z, r) { if (scorch.length > 24) scorch.shift(); scorch.push({ x, z, r, t: 0 }); }
  const hurtFlash = () => { flash = 0.35; };
  function banner(title, sub, color) { bannerText = { title, sub, color }; bannerT = 2.2; }

  function update(dt, move) {
    flash = Math.max(0, flash - dt);
    bannerT = Math.max(0, bannerT - dt);
    for (const p of parts) {
      p.t += dt; p.vy -= p.g * dt;
      p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt - (p.kind === "dust" || p.kind === "muzzle" ? 0 : move);
      p.spin += dt * 12;
      if (p.y < 0.03 && p.g > 0) { p.y = 0.03; p.vy = -p.vy * 0.4; p.vx *= 0.7; p.vz *= 0.7; }
    }
    parts = parts.filter((p) => p.t < p.life);
    for (const s of scorch) { s.z -= move; s.t += dt; }
    scorch = scorch.filter((s) => s.z > -4 && s.t < 12);
  }

  function drawScorch(e) {
    const ctx = e.ctx;
    for (const s of scorch) {
      const p = e.proj(s.x, 0.004, s.z);
      if (!p) continue;
      ctx.fillStyle = `rgba(45,32,30,${0.34 * Math.min(1, (12 - s.t) / 4)})`;
      ctx.beginPath(); ctx.ellipse(p.x, p.y, p.s * s.r * 0.6, p.s * s.r * 0.2, 0, 0, TAU); ctx.fill();
    }
  }

  function drawParts(e) {
    const ctx = e.ctx;
    for (const p of parts) {
      const q = e.proj(p.x, p.y, p.z);
      if (!q) continue;
      const k = p.t / p.life, r = Math.max(1, q.s * p.size);
      ctx.globalAlpha = k > 0.65 ? Math.max(0, (1 - k) / 0.35) : 1;
      if (p.kind === "spark") {
        const b = e.proj(p.x - p.vx * 0.03, p.y - p.vy * 0.03, p.z - p.vz * 0.03);
        if (b) { ctx.strokeStyle = p.color; ctx.lineWidth = r; ctx.lineCap = "round"; ctx.beginPath(); ctx.moveTo(b.x, b.y); ctx.lineTo(q.x, q.y); ctx.stroke(); }
      } else if (p.kind === "coin") {
        ctx.fillStyle = "#ffcf33"; ctx.strokeStyle = "#8a5c00"; ctx.lineWidth = Math.max(1, r * 0.3);
        ctx.beginPath(); ctx.ellipse(q.x, q.y, r * Math.max(0.2, Math.abs(Math.cos(p.spin))), r, 0, 0, TAU); ctx.fill(); ctx.stroke();
      } else if (p.kind === "helmet") {
        ctx.save(); ctx.translate(q.x, q.y); ctx.rotate(p.spin * 0.6);
        ctx.fillStyle = p.color; ctx.strokeStyle = INK; ctx.lineWidth = Math.max(1, r * 0.22);
        ctx.beginPath(); ctx.arc(0, 0, r, Math.PI, 0); ctx.closePath(); ctx.fill(); ctx.stroke();
        ctx.restore();
      } else if (p.kind === "dust") {
        ctx.globalAlpha = 0.55 * (1 - k); ctx.fillStyle = p.color;
        ctx.beginPath(); ctx.arc(q.x, q.y, r * (1 + k * 2), 0, TAU); ctx.fill();
      } else if (p.kind === "muzzle" || p.kind === "star") {
        const spikes = p.kind === "star" ? 4 : 6, size = r * (p.kind === "star" ? 1 - k * 0.5 : 1);
        ctx.fillStyle = p.kind === "star" ? p.color : "#ffd94a";
        ctx.beginPath();
        for (let i = 0; i < spikes * 2; i++) {
          const a = i / (spikes * 2) * TAU + (p.kind === "star" ? 0 : p.spin), d = i % 2 ? size * 0.38 : size;
          ctx[i ? "lineTo" : "moveTo"](q.x + Math.cos(a) * d, q.y + Math.sin(a) * d);
        }
        ctx.closePath(); ctx.fill();
        if (p.kind === "muzzle") { ctx.fillStyle = "#fff"; ctx.beginPath(); ctx.arc(q.x, q.y, size * 0.35, 0, TAU); ctx.fill(); }
      } else {
        ctx.fillStyle = p.color;
        ctx.save(); ctx.translate(q.x, q.y); ctx.rotate(p.spin); ctx.fillRect(-r, -r * 0.5 * Math.abs(Math.cos(p.spin * 0.7)), r * 2, r * Math.abs(Math.cos(p.spin * 0.7)) + 1); ctx.restore();
      }
      ctx.globalAlpha = 1;
    }
  }

  // ---------------------------------------------------------------- life around the bridge
  function boats(e, time, travelled) {
    const ctx = e.ctx;
    for (let k = 3; k >= 0; k--) {
      const z = ((((k * 19 + 7) - travelled * 0.35) % 76) + 76) % 76 + 4;
      const side = k % 2 ? 1 : -1;
      const p = e.proj(side * (e.hw + 3.2 + (k % 3) * 1.6), -2.2 + Math.sin(time * 2 + k) * 0.08, z);
      if (!p) continue;
      const u = p.s * 0.9;
      ctx.strokeStyle = "rgba(255,255,255,0.55)"; ctx.lineWidth = Math.max(1, u * 0.09); ctx.lineCap = "round";
      ctx.beginPath(); ctx.moveTo(p.x - u * 1.3, p.y + u * 0.08); ctx.lineTo(p.x + u * 1.3, p.y + u * 0.08); ctx.stroke();
      ctx.lineJoin = "round"; ctx.lineWidth = Math.max(1, u * 0.06); ctx.strokeStyle = INK;
      const poly = (pts, fill) => {
        ctx.beginPath(); pts.forEach(([x, y], i) => ctx[i ? "lineTo" : "moveTo"](p.x + x * u, p.y + y * u));
        ctx.closePath(); ctx.fillStyle = fill; ctx.fill(); ctx.stroke();
      };
      poly([[-1, -0.35], [1, -0.35], [0.7, 0.05], [-0.7, 0.05]], k % 2 ? "#c84b46" : "#8a5a3c");
      poly([[-0.04, -1.9], [-0.04, -0.45], [-0.85, -0.45]], "#fff6e4");
      poly([[0.08, -1.65], [0.08, -0.45], [0.7, -0.45]], k % 2 ? "#ffd35a" : "#f4f7fb");
    }
  }

  function sky(e, theme, W, HY, time) {
    const ctx = e.ctx;
    ctx.lineCap = "round";
    if (!theme.stars) {
      ctx.strokeStyle = "rgba(40,50,90,0.75)"; ctx.lineWidth = 2;
      for (let k = 0; k < 5; k++) {
        const x = ((time * (16 + k * 2) + k * 37) % (W + 120)) - 60, y = HY * 0.55 + (k % 3) * 14 + Math.sin(time + k) * 5;
        const flap = Math.sin(time * 7 + k * 2) * 4, s = 6 + (k % 2) * 2;
        ctx.beginPath(); ctx.moveTo(x - s, y - flap); ctx.quadraticCurveTo(x - s * 0.4, y - 3, x, y); ctx.quadraticCurveTo(x + s * 0.4, y - 3, x + s, y - flap); ctx.stroke();
      }
    } else {
      // a lighthouse beam sweeping from an island
      const x = W * 0.17, y = HY - 30, a = Math.sin(time * 0.6) * 1.2 - 0.3;
      const g = ctx.createRadialGradient(x, y, 0, x, y, W * 0.6);
      g.addColorStop(0, "rgba(255,245,180,0.45)"); g.addColorStop(1, "rgba(255,245,180,0)");
      ctx.fillStyle = g; ctx.beginPath(); ctx.moveTo(x, y); ctx.arc(x, y, W * 0.6, a - 0.09, a + 0.09); ctx.fill();
      ctx.fillStyle = "#e9edf8"; ctx.fillRect(x - 3, y, 6, 28);
      ctx.fillStyle = "#e8413c"; ctx.fillRect(x - 3, y + 8, 6, 6); ctx.fillRect(x - 4, y - 5, 8, 4);
      ctx.fillStyle = "#fff6a8"; ctx.beginPath(); ctx.arc(x, y, 3, 0, TAU); ctx.fill();
    }
  }

  // drifting petals, leaves or fireflies in front of the world
  function weather(e, theme, W, H, time) {
    const ctx = e.ctx;
    const n = theme.name === "day" ? 0 : 18;
    for (let k = 0; k < n; k++) {
      const x = (((k * 83 + time * (theme.stars ? 6 : 34) * (1 + (k % 3) * 0.3)) % (W + 40)) + W + 40) % (W + 40) - 20;
      const y = ((k * 131 + time * (theme.stars ? 3 : 22)) % (H * 0.85)) + Math.sin(time * 2 + k) * 12;
      if (theme.stars) {
        ctx.globalAlpha = 0.45 + 0.45 * Math.sin(time * 3 + k * 2);
        ctx.fillStyle = "rgba(200,255,140,0.3)"; ctx.beginPath(); ctx.arc(x, y, 5, 0, TAU); ctx.fill();
        ctx.fillStyle = "#eaffa8"; ctx.beginPath(); ctx.arc(x, y, 1.8, 0, TAU); ctx.fill();
      } else {
        ctx.globalAlpha = 0.75;
        ctx.fillStyle = theme.name === "sunset" ? "#ffb35a" : "#ffc6dc";
        ctx.beginPath(); ctx.ellipse(x, y, 4, 2.2, time * 2 + k, 0, TAU); ctx.fill();
      }
    }
    ctx.globalAlpha = 1;
  }

  // the far end of the level: a finish arch, or a fortress gate before a fight
  function finish(e, z, type, time) {
    const ctx = e.ctx, x = e.hw + 0.7, H = 4.2;
    const l = e.proj(-x, 0, z), r = e.proj(x, 0, z), tl = e.proj(-x, H, z), tr = e.proj(x, H, z);
    if (!l || !r || !tl || !tr) return;
    const s = l.s, w = s * 0.9;
    ctx.lineWidth = Math.max(1, s * 0.07); ctx.strokeStyle = INK; ctx.lineJoin = "round";
    const block = (x0, y0, bw, bh, fill) => { ctx.fillStyle = fill; ctx.fillRect(x0, y0, bw, bh); ctx.strokeRect(x0, y0, bw, bh); };
    const stone = type ? "#8c87a0" : "#f1ece0";
    for (const post of [l, r]) {
      block(post.x - w / 2, tl.y, w, post.y - tl.y, stone);
      if (type) for (let k = -1; k <= 1; k++) block(post.x + k * w * 0.42 - w * 0.16, tl.y - w * 0.35, w * 0.32, w * 0.35, stone);
    }
    const bh = s * 1.0;
    block(l.x, tl.y, r.x - l.x, bh, type ? "#5d5872" : "#2a2f45");
    if (!type) {
      const n = 12, cw = (r.x - l.x) / n;
      ctx.fillStyle = "#fff";
      for (let i = 0; i < n; i++) for (let j = 0; j < 2; j++) if ((i + j) % 2 === 0) ctx.fillRect(l.x + i * cw, tl.y + j * bh / 2, cw, bh / 2);
    } else {
      for (const k of [-1, 1]) {
        const fx = (l.x + r.x) / 2 + k * (r.x - l.x) * 0.22, wave = Math.sin(time * 5 + k) * s * 0.08;
        ctx.fillStyle = "#e8413c"; ctx.beginPath();
        ctx.moveTo(fx - w * 0.35, tl.y + bh); ctx.lineTo(fx + w * 0.35, tl.y + bh);
        ctx.lineTo(fx + w * 0.35 + wave, tl.y + bh * 2.2); ctx.lineTo(fx + wave, tl.y + bh * 1.85); ctx.lineTo(fx - w * 0.35 + wave, tl.y + bh * 2.2);
        ctx.closePath(); ctx.fill(); ctx.stroke();
      }
    }
    e.label(type === 2 ? "BOSS" : type === 1 ? "ELITE" : "FINISH", (l.x + r.x) / 2, tl.y + bh * 0.52, Math.max(9, bh * 0.66), "#ffe14d", INK);
  }

  // the squad's banner, carried at the back of the formation
  function flag(e, x, z, color, time) {
    const ctx = e.ctx, base = e.proj(x, 0, z), top = e.proj(x, 1.85, z);
    if (!base || !top) return;
    const s = base.s;
    ctx.lineCap = "round";
    ctx.strokeStyle = INK; ctx.lineWidth = Math.max(3, s * 0.1); ctx.beginPath(); ctx.moveTo(base.x, base.y); ctx.lineTo(top.x, top.y); ctx.stroke();
    ctx.strokeStyle = "#d9b77a"; ctx.lineWidth = Math.max(1.5, s * 0.05); ctx.stroke();
    const w = s * 0.85, h = s * 0.5, a = Math.sin(time * 7) * s * 0.07, b = Math.sin(time * 7 + 2) * s * 0.09;
    ctx.beginPath();
    ctx.moveTo(top.x, top.y);
    ctx.quadraticCurveTo(top.x + w * 0.5, top.y + a, top.x + w, top.y + b);
    ctx.lineTo(top.x + w * 0.78, top.y + h * 0.5 + b);
    ctx.lineTo(top.x + w, top.y + h + b);
    ctx.quadraticCurveTo(top.x + w * 0.5, top.y + h + a, top.x, top.y + h);
    ctx.closePath();
    ctx.fillStyle = color; ctx.fill(); ctx.lineWidth = Math.max(1.5, s * 0.035); ctx.strokeStyle = INK; ctx.lineJoin = "round"; ctx.stroke();
    ctx.fillStyle = "#fff";
    ctx.beginPath();
    const cx = top.x + w * 0.4, cy = top.y + h * 0.5 + a * 0.6;
    for (let i = 0; i < 10; i++) {
      const ang = i / 10 * TAU - Math.PI / 2, d = i % 2 ? h * 0.13 : h * 0.3;
      ctx[i ? "lineTo" : "moveTo"](cx + Math.cos(ang) * d, cy + Math.sin(ang) * d);
    }
    ctx.fill();
  }

  // screen-space overlay: damage flash and the level banner
  function overlay(e, W, H, label, top) {
    const ctx = e.ctx;
    if (flash > 0) {
      const f = ctx.createRadialGradient(W / 2, H * 0.6, Math.min(W, H) * 0.25, W / 2, H * 0.6, Math.max(W, H) * 0.65);
      f.addColorStop(0, "rgba(255,30,40,0)"); f.addColorStop(1, `rgba(255,30,40,${flash * 1.6})`);
      ctx.fillStyle = f; ctx.fillRect(0, 0, W, H);
    }
    if (bannerT > 0 && bannerText) {
      const inK = Math.min(1, (2.2 - bannerT) / 0.25), outK = Math.min(1, bannerT / 0.3);
      const h = 50, y = top + h / 2, x = -(1 - inK) * W + (1 - outK) * W;
      ctx.save(); ctx.translate(x, 0);
      ctx.fillStyle = INK; ctx.fillRect(-10, y - h / 2 - 5, W + 20, h + 10);
      ctx.fillStyle = bannerText.color; ctx.fillRect(-10, y - h / 2, W + 20, h);
      ctx.fillStyle = "rgba(255,255,255,0.14)";
      for (let k = -40; k < W + 40; k += 34) { ctx.beginPath(); ctx.moveTo(k, y + h / 2); ctx.lineTo(k + 26, y - h / 2); ctx.lineTo(k + 40, y - h / 2); ctx.lineTo(k + 14, y + h / 2); ctx.fill(); }
      label(bannerText.title, W / 2, y - 7, 25, "#fff", INK);
      label(bannerText.sub, W / 2, y + 15, 13, "#ffe9a0", INK);
      ctx.restore();
    }
  }

  return { reset, update, helmet, sparks, coins, dust, sparkle, confetti, muzzle, scorchAt, hurtFlash, banner,
    drawScorch, drawParts, boats, sky, weather, finish, flag, overlay };
})();
