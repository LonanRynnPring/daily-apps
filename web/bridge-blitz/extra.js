// Bridge Blitz data: squad abilities, lifetime achievements and the perks they unlock, and the split-path scenery.
window.BBExtra = (() => {
  "use strict";
  const TAU = Math.PI * 2, INK = "#1b2440";

  const ABILITIES = {
    rookies:   { name: "Grenade",    icon: "ab_grenade", desc: "A big blast on the toughest target ahead." },
    gunners:   { name: "Bullet Storm", icon: "ab_storm", desc: "Fire 2.5× faster for 4 seconds." },
    engineers: { name: "Field Works", icon: "ab_works",  desc: "+5 on every gate in sight and +3 shields." },
    medics:    { name: "Rally",      icon: "ab_rally",   desc: "Heal a fifth of your squad (at least 5) and gain 2 shields." },
    demo:      { name: "Airstrike",  icon: "ab_strike",  desc: "A row of explosions down your lane." },
  };

  const PERKS = {
    goldrounds: { name: "Gold Rounds",   r: 1, max: 2, desc: "Damage rises with the gold you're holding (up to +40% a level). Saving pays, especially with Bounty." },
    loaded:     { name: "Loaded Dice",   r: 1, max: 2, desc: "+8% critical chance, and critical kills pay extra gold. Stacks with Critical Hits and Bounty." },
    grudge:     { name: "Grudge",        r: 1, max: 2, desc: "Red and ÷ gates cost 20% less, and walking through one gives +60% damage for 8 s." },
    static:     { name: "Static Shields", r: 1, max: 2, desc: "Every blocked hit zaps the enemies around you. Needs Riot Shields.", needs: "shield" },
    scrapper:   { name: "Scrap Collector", r: 1, max: 2, desc: "Shooting down a barrier gives +2 shields and +2 soldiers. Loves Giant Slayer." },
    trophy:     { name: "Trophy Rack",   r: 2, max: 2, desc: "+10% damage for every boss beaten this run. Stacks with Giant Slayer." },
    adrenaline: { name: "Adrenaline",    r: 1, max: 2, desc: "Your ability charges 35% faster and gives +50% fire rate for 4 s. Pairs with Rapid Fire." },
    shrapnel:   { name: "Shrapnel",      r: 2, max: 2, desc: "25% chance a defeated enemy bursts, hurting those nearby. Pairs with Piercing." },
    cluster:    { name: "Cluster Rockets", r: 2, max: 1, desc: "Each rocket splits into three blasts. Needs Rocket Pod.", needs: "rockets" },
  };

  const ACHIEVEMENTS = [
    { id: "spender", name: "Big Spender",     stat: "goldSpent", goal: 1500, perk: "goldrounds", how: "Spend gold in the shop" },
    { id: "shopper", name: "Window Shopper",  stat: "rerolls",   goal: 25,   perk: "loaded",     how: "Reroll the shop" },
    { id: "glutton", name: "Glutton",         stat: "badGates",  goal: 20,   perk: "grudge",     how: "Walk through red or ÷ gates" },
    { id: "wall",    name: "Shield Wall",     stat: "blocks",    goal: 100,  perk: "static",     how: "Block hits with shields" },
    { id: "wrecker", name: "Wrecking Crew",   stat: "smashed",   goal: 30,   perk: "scrapper",   how: "Shoot down barriers" },
    { id: "hunter",  name: "Boss Hunter",     stat: "bosses",    goal: 12,   perk: "trophy",     how: "Beat bosses" },
    { id: "trigger", name: "Trigger Happy",   stat: "abilities", goal: 40,   perk: "adrenaline", how: "Use squad abilities" },
    { id: "gambler", name: "High Roller",     stat: "forks",     goal: 6,    perk: "shrapnel",   how: "Beat elite guards on split paths" },
    { id: "legion",  name: "Legion",          stat: "gained",    goal: 2000, perk: "cluster",    how: "Gain soldiers" },
  ];

  // ---------------------------------------------------------------- split path
  const FORK_LEN = 25, GUARD_AT = 19;

  function sign(e, x, z, title, sub, fill) {
    const p = e.proj(x, 2.5, z), foot = e.proj(x, 0, z);
    if (!p || !foot) return;
    const ctx = e.ctx, w = p.s * 1.9, h = p.s * 0.85;
    if (w < 8) return;
    ctx.fillStyle = INK; e.roundRect(p.x - w / 2 - 2, p.y - h / 2 - 2, w + 4, h + 4, h * 0.22); ctx.fill();
    ctx.fillStyle = fill; e.roundRect(p.x - w / 2, p.y - h / 2, w, h, h * 0.2); ctx.fill();
    e.label(title, p.x, p.y - h * 0.12, Math.max(9, h * 0.46), "#fff", INK);
    e.label(sub, p.x, p.y + h * 0.3, Math.max(8, h * 0.27), "#fff6a8", INK);
  }

  // the tinted elite lane, painted on the deck before anything stands on it
  function forkGround(e, f) {
    const z0 = Math.max(-3, f.z), z1 = f.z + FORK_LEN;
    if (z1 <= z0) return;
    e.ctx.fillStyle = "rgba(150,70,220,0.28)";
    e.poly([e.proj(0, 0.006, z0), e.proj(f.side * e.hw, 0.006, z0), e.proj(f.side * e.hw, 0.006, z1), e.proj(0, 0.006, z1)]);
  }

  // one slice of the dividing wall; drawn in depth order with everything else
  function forkWall(e, z0, z1) {
    const ctx = e.ctx, H = 0.85;
    const a = e.proj(0, 0, z0), b = e.proj(0, H, z0), c = e.proj(0, H, z1), d = e.proj(0, 0, z1);
    if (!a || !b || !c || !d) return;
    ctx.fillStyle = "#7d7891"; ctx.strokeStyle = INK; ctx.lineWidth = Math.max(1, a.s * 0.035);
    ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y); ctx.lineTo(c.x, c.y); ctx.lineTo(d.x, d.y); ctx.closePath(); ctx.fill(); ctx.stroke();
    const w = Math.max(2, a.s * 0.3);
    ctx.fillStyle = INK; ctx.fillRect(a.x - w / 2 - 1.5, b.y - 1.5, w + 3, a.y - b.y + 3);
    ctx.fillStyle = "#e9e4f5"; ctx.fillRect(a.x - w / 2, b.y, w, a.y - b.y);
    ctx.fillStyle = "#ffcb2f"; ctx.fillRect(a.x - w / 2, b.y, w, Math.max(2, (a.y - b.y) * 0.22));
  }

  function forkSigns(e, f) {
    if (f.z < -1 || f.z > 20) return;   // far-off signs would just pile into each other
    sign(e, f.side * e.hw * 0.55, f.z, "★ ELITE", "RARE PERK", "#8b3fd1");
    sign(e, -f.side * e.hw * 0.55, f.z, "SAFE", "RESCUE", "#2b8a57");
  }

  // the prize waiting behind the guard
  function chest(e, x, z, time) {
    const p = e.proj(x, 0.35 + Math.sin(time * 4) * 0.08, z);
    if (!p) return;
    const ctx = e.ctx, w = p.s * 0.8, h = p.s * 0.52;
    ctx.globalAlpha = 0.5 + 0.2 * Math.sin(time * 6);
    ctx.fillStyle = "#e2b6ff"; ctx.beginPath(); ctx.arc(p.x, p.y - h / 2, w * 0.95, 0, TAU); ctx.fill();
    ctx.globalAlpha = 1;
    ctx.strokeStyle = INK; ctx.lineWidth = Math.max(1.5, p.s * 0.05); ctx.fillStyle = "#8b3fd1";
    ctx.fillRect(p.x - w / 2, p.y - h, w, h); ctx.strokeRect(p.x - w / 2, p.y - h, w, h);
    ctx.fillStyle = "#ffd23f"; ctx.fillRect(p.x - w / 2, p.y - h * 0.68, w, h * 0.14); ctx.fillRect(p.x - w * 0.08, p.y - h * 0.78, w * 0.16, h * 0.34);
  }

  return { ABILITIES, PERKS, ACHIEVEMENTS, FORK_LEN, GUARD_AT, forkGround, forkWall, forkSigns, chest };
})();
