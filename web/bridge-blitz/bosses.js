// Bridge Blitz bosses: each has its own trick. The game passes in an `api` so bosses never touch game state directly.
window.BBBoss = (() => {
  "use strict";
  const TAU = Math.PI * 2, INK = "#1b2440";
  const DEFS = {
    ogre:    { name: "Ogre King",     look: "boss",    hp: 1,    wid: 1.3, tip: "Ground slams: get out of the red zone." },
    rammer:  { name: "The Rammer",    look: "rammer",  hp: 0.9,  wid: 1.3, tip: "Charges down a lane. Dodge, then hit it while it's dazed for double damage." },
    bomber:  { name: "Bombardier",    look: "bombard", hp: 0.85, wid: 1.3, tip: "Lobs bombs onto marked spots. Keep moving." },
    warden:  { name: "Iron Warden",   look: "warden",  hp: 0.65, wid: 1.6, tip: "Its shield covers one side. Shoot from the other." },
    slime:   { name: "Twin Slime",    look: "slime",   hp: 0.95, wid: 1.4, tip: "Splits in two at half health. Watch both sides." },
    warlord: { name: "The Warlord",   look: "boss",    hp: 1.1,  wid: 1.3, tip: "Slams and bombs together." },
  };

  // which boss guards an ante; the order is shuffled per run but the first is always the Ogre
  function kindFor(run) {
    const a = run.ante;
    if (a === 1) return "ogre";
    if (a === 8) return "warlord";
    const rest = ["rammer", "bomber", "warden", "slime"];
    let x = (run.seed % 2147483647) || 7;
    for (let i = rest.length - 1; i > 0; i--) {
      x = (x * 48271) % 2147483647;
      const j = x % (i + 1); [rest[i], rest[j]] = [rest[j], rest[i]];
    }
    return a > 8 ? ["warlord", ...rest][a % 5] : rest[(a - 2) % 4];
  }

  function create(kind, z, hp) {
    return { kind, z, x: 0, hp, maxHp: hp, flash: 0, phase: 0, elite: false, slamClock: 0, slam: null, summoned: false,
      state: "idle", t: 0, clock: 0, bombs: [], side: 1, other: null, split: false };
  }

  function slams(b, dt, api, every) {
    if (b.slam) {
      b.slam.t -= dt;
      if (b.slam.t > 0) return;
      api.shake(0.9); api.sfx("boom"); api.blast(b.slam.x, 0.5, b.slam.w, true);
      if (Math.abs(api.squadX() - b.slam.x) < b.slam.w + api.r * 0.4) api.damage(0.3, 2);
      b.slam = null;
    } else {
      b.slamClock += dt;
      if (b.slamClock >= every) { b.slamClock = 0; b.slam = { x: api.squadX(), w: Math.min(api.hw * 0.55, 1.2), t: 1.05, T: 1.05 }; }
    }
  }
  function lob(b, dt, api, every, count) {
    b.clock += dt;
    if (b.clock >= every) {
      b.clock = 0;
      for (let k = 0; k < count; k++) b.bombs.push({ x: k === 0 ? api.squadX() : (Math.random() * 2 - 1) * (api.hw - 0.6), t: 1.2 + k * 0.18, T: 1.2 + k * 0.18, from: b.x });
      api.sfx("bow");
    }
  }
  function bombs(b, dt, api) {
    for (const m of b.bombs) {
      m.t -= dt;
      if (m.t <= 0) {
        api.blast(m.x, 0.5, 0.9, false); api.sfx("boom"); api.shake(0.5);
        if (Math.abs(api.squadX() - m.x) < 0.75 + api.r * 0.25) api.damage(0.14, 2);
      }
    }
    b.bombs = b.bombs.filter((m) => m.t > 0);
  }
  function minionsAtHalf(b, api) {
    if (b.summoned || b.hp >= b.maxHp * 0.5) return;
    b.summoned = true;
    api.minions(b.x, b.z, 4 + Math.round(api.d), "grunt");
    api.pop("MINIONS!", b.x, b.z, "#ff8a8a");
  }

  // returns nothing; moves the boss and hurts the squad
  function update(b, dt, api) {
    b.phase += dt * 4;
    bombs(b, dt, api);   // bombs already in the air keep falling
    const walking = b.state !== "dash" && b.state !== "back" && b.state !== "stun";
    if (b.z < 22 && walking) b.z -= 0.9 * dt;
    if (b.z >= 17 || b.hp <= 0) return;
    const d = api.d, track = (rate) => { b.x += (api.squadX() - b.x) * Math.min(1, dt * rate); };
    if (b.kind === "ogre") {
      track(0.6); slams(b, dt, api, Math.max(1.6, 3.4 - d * 0.1)); minionsAtHalf(b, api);
    } else if (b.kind === "warlord") {
      track(0.5); slams(b, dt, api, Math.max(2.2, 3.8 - d * 0.1)); lob(b, dt, api, 3.6, 2); minionsAtHalf(b, api);
    } else if (b.kind === "bomber") {
      b.z = Math.max(b.z, 9);
      b.x = Math.sin(b.phase * 0.22) * (api.hw - 1.4);
      lob(b, dt, api, Math.max(1.8, 2.8 - d * 0.06), 3);
    } else if (b.kind === "warden") {
      b.x += (0 - b.x) * Math.min(1, dt * 3);
      b.t += dt;
      if (b.t > 3.8) { b.t = 0; b.side = -b.side; api.sfx("gate"); }
      slams(b, dt, api, Math.max(3, 5 - d * 0.1)); minionsAtHalf(b, api);
    } else if (b.kind === "slime") {
      if (!b.split && b.hp < b.maxHp * 0.5) {
        b.split = true;
        const half = b.hp / 2, max = b.maxHp / 2;
        const twin = Object.assign(create("slime", b.z, half), { maxHp: max, split: true, x: api.hw * 0.5, phase: 2, clock: 2 });
        b.hp = half; b.maxHp = max; b.x = -api.hw * 0.5; b.other = twin;
        api.pop("SPLIT!", 0, b.z, "#9dffb0"); api.blast(0, b.z, 1.8, false); api.sfx("boom");
      }
      if (b.split) {
        b.clock += dt;
        if (b.clock > 4.2) { b.clock = 0; api.minions(b.x, b.z, 2, "splitter"); }
      } else track(0.4);
    } else if (b.kind === "rammer") {
      if (b.state === "idle") {
        track(0.7); b.clock += dt;
        if (b.clock > Math.max(1.8, 3 - d * 0.08) && b.z < 14) { b.state = "aim"; b.t = 1.05; b.lane = api.squadX(); api.sfx("bow"); }
      } else if (b.state === "aim") {
        b.x += (b.lane - b.x) * Math.min(1, dt * 6); b.t -= dt;
        if (b.t <= 0) { b.state = "dash"; b.hit = false; api.sfx("rocket"); }
      } else if (b.state === "dash") {
        b.z -= 26 * dt;
        if (!b.hit && b.z <= 0.9) {
          b.hit = true; api.shake(0.9); api.blast(b.lane, 0.5, 1.4, true);
          if (Math.abs(api.squadX() - b.lane) < 1 + api.r * 0.4) api.damage(0.28, 3);
        }
        if (b.z <= 0.9) b.state = "back";
      } else if (b.state === "back") {
        b.z += 14 * dt;
        if (b.z >= 11) { b.state = "stun"; b.t = 1.5; }
      } else {
        b.t -= dt;
        if (b.t <= 0) { b.state = "idle"; b.clock = 0; }
      }
    }
  }

  const contacts = (b) => b.state !== "dash" && b.state !== "back";
  const blocks = (b, x) => b.kind === "warden" && (x - b.x) * b.side > 0;
  const weakness = (b) => b.state === "stun" ? 2 : 1;

  // ---------------------------------------------------------------- drawing
  function zone(e, x, w, z0, z1, alpha) {
    const ctx = e.ctx;
    ctx.fillStyle = `rgba(255,30,30,${alpha})`;
    e.poly([e.proj(x - w, 0.01, z0), e.proj(x + w, 0.01, z0), e.proj(x + w, 0.01, z1), e.proj(x - w, 0.01, z1)]);
    ctx.strokeStyle = "#ffe14d"; ctx.lineWidth = 3;
    for (const sx of [x - w, x + w]) {
      const a = e.proj(sx, 0.02, z0), b = e.proj(sx, 0.02, z1);
      if (a && b) { ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y); ctx.stroke(); }
    }
  }
  function drawGround(e, b, time) {
    const ctx = e.ctx;
    if (b.slam) zone(e, b.slam.x, b.slam.w, -1, b.z, 0.34 + 0.34 * (1 - b.slam.t / b.slam.T) + 0.12 * Math.sin(time * 30));
    if (b.state === "aim" || b.state === "dash") zone(e, b.lane, 1, -1, b.z, 0.35 + 0.2 * Math.sin(time * 26));
    for (const m of b.bombs) {
      const p = e.proj(m.x, 0.01, 0.5);
      if (!p) continue;
      const k = 1 - m.t / m.T;
      ctx.fillStyle = `rgba(255,40,40,${0.25 + 0.4 * k})`; ctx.strokeStyle = "#ffe14d"; ctx.lineWidth = 3;
      ctx.beginPath(); ctx.ellipse(p.x, p.y, p.s * 0.8, p.s * 0.28, 0, 0, TAU); ctx.fill(); ctx.stroke();
      ctx.beginPath(); ctx.ellipse(p.x, p.y, p.s * 0.8 * k, p.s * 0.28 * k, 0, 0, TAU); ctx.stroke();
    }
  }
  function drawAir(e, b, time) {
    const ctx = e.ctx;
    for (const m of b.bombs) {
      const k = 1 - m.t / m.T;
      const p = e.proj(m.from + (m.x - m.from) * k, 2 * (1 - k) + Math.sin(Math.PI * k) * 2.6, b.z + (0.5 - b.z) * k);
      if (!p) continue;
      const r = Math.max(3, p.s * 0.2);
      ctx.fillStyle = INK; ctx.beginPath(); ctx.arc(p.x, p.y, r, 0, TAU); ctx.fill();
      ctx.fillStyle = "#59627a"; ctx.beginPath(); ctx.arc(p.x - r * 0.25, p.y - r * 0.25, r * 0.5, 0, TAU); ctx.fill();
      ctx.fillStyle = "#ffb52e"; ctx.beginPath(); ctx.arc(p.x + r * 0.7, p.y - r * 0.9, r * (0.3 + 0.2 * Math.sin(time * 40)), 0, TAU); ctx.fill();
    }
    if (b.kind === "warden" && b.hp > 0) {
      const warn = b.t > 3.1 && Math.sin(time * 30) > 0;
      const x0 = b.x + (b.side > 0 ? 0.05 : -1.75), x1 = x0 + 1.7;
      const bl = e.proj(x0, 0, b.z - 0.6), tr = e.proj(x1, 2.1, b.z - 0.6);
      if (bl && tr) {
        ctx.fillStyle = warn ? "rgba(255,230,120,0.55)" : "rgba(90,190,255,0.45)";
        ctx.strokeStyle = warn ? "#ffe14d" : "#cfeaff"; ctx.lineWidth = Math.max(2, bl.s * 0.08); ctx.lineJoin = "round";
        ctx.fillRect(bl.x, tr.y, tr.x - bl.x, bl.y - tr.y); ctx.strokeRect(bl.x, tr.y, tr.x - bl.x, bl.y - tr.y);
        e.label("BLOCKED", (bl.x + tr.x) / 2, tr.y + (bl.y - tr.y) * 0.3, Math.max(10, bl.s * 0.3), "#fff", INK);
      }
    }
    if (b.state === "stun") {
      for (let k = 0; k < 3; k++) {
        const p = e.proj(b.x + Math.cos(time * 6 + k * 2.1) * 0.7, 3.2, b.z + Math.sin(time * 6 + k * 2.1) * 0.3);
        if (p) e.label("★", p.x, p.y, Math.max(12, p.s * 0.35), "#ffe14d", INK);
      }
    }
  }

  return { DEFS, kindFor, create, update, contacts, blocks, weakness, drawGround, drawAir };
})();
