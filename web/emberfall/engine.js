// Emberfall rules engine: pure functions on a plain-JSON game state. Shared by the UI and tests.
(function (root) {
  "use strict";
  const CARDS = {};
  // C(id, name, cost, type 'c'|'s', atk, hp, keywords, fx, deathrattle, art, faction)
  function C(id, name, cost, type, atk, hp, kw, fx, dr, art, fac) {
    kw = kw || "";
    CARDS[id] = { id, name, cost, type, atk: atk || 0, hp: hp || 0, g: /guard/.test(kw), h: /haste/.test(kw), d: /drain/.test(kw), fx: fx || "", dr: dr || "", art, fac };
  }
  // Ember
  C("e1", "Cinder Imp", 1, "c", 2, 1, "", "", "", "😈", "ember");
  C("e2", "Ash Runner", 2, "c", 2, 2, "haste", "", "", "🏃", "ember");
  C("e3", "Flame Whelp", 2, "c", 2, 3, "", "", "", "🦎", "ember");
  C("e4", "Magma Hound", 3, "c", 4, 2, "haste", "", "", "🐕", "ember");
  C("e5", "Blazing Duelist", 3, "c", 3, 3, "", "dmgFace:1", "", "🤺", "ember");
  C("e6", "Fire Bolt", 1, "s", 0, 0, "", "dmgT:3", "", "🔥", "ember");
  C("e7", "Scorch", 2, "s", 0, 0, "", "dmgT:2;draw:1", "", "☄️", "ember");
  C("e8", "Inferno Wave", 4, "s", 0, 0, "", "dmgAll:3", "", "🌋", "ember");
  C("e9", "Ember Drake", 5, "c", 5, 4, "", "", "", "🐲", "ember");
  C("e10", "Phoenix", 6, "c", 5, 5, "", "", "summon:e11,1", "🦅", "ember");
  C("e11", "Ash Chick", 2, "c", 2, 2, "haste", "", "", "🐤", "ember");
  C("e12", "Volcano Titan", 8, "c", 8, 8, "", "dmgAll:3", "", "🗿", "ember");
  C("e13", "Meteor Strike", 5, "s", 0, 0, "", "dmgT:6", "", "🌠", "ember");
  C("e14", "Pyromancer", 4, "c", 3, 3, "", "dmgRand:2", "", "🧙", "ember");
  // Grove
  C("g1", "Sprout", 1, "c", 1, 1, "", "", "draw:1", "🌱", "grove");
  C("g2", "Thorn Wolf", 2, "c", 2, 3, "", "", "", "🐺", "grove");
  C("g3", "Mossback", 3, "c", 2, 5, "guard", "", "", "🐢", "grove");
  C("g4", "Bloom", 2, "s", 0, 0, "", "bloom:1;draw:1", "", "🌸", "grove");
  C("g5", "Rallying Roots", 3, "s", 0, 0, "", "buffAll:1,1", "", "🌿", "grove");
  C("g6", "Verdant Bear", 4, "c", 4, 5, "", "", "", "🐻", "grove");
  C("g7", "Vine Strike", 2, "s", 0, 0, "", "buffT:2,2", "", "🪴", "grove");
  C("g8", "Ancient Treant", 6, "c", 6, 7, "guard", "", "", "🌳", "grove");
  C("g9", "Hydra", 7, "c", 7, 6, "", "draw:1", "", "🐉", "grove");
  C("g10", "Nature's Wrath", 4, "s", 0, 0, "", "dmgAll:2;heal:2", "", "⛈️", "grove");
  C("g11", "Pack Leader", 4, "c", 3, 4, "", "buffAll:1,1", "", "🦁", "grove");
  C("g12", "Moonwell", 3, "s", 0, 0, "", "heal:6;draw:1", "", "🌙", "grove");
  // Tide
  C("t1", "Kelp Guard", 1, "c", 1, 3, "guard", "", "", "🪸", "tide");
  C("t2", "Frost Sprite", 2, "c", 1, 2, "", "draw:1", "", "🧚", "tide");
  C("t3", "Reef Shark", 3, "c", 3, 4, "", "", "", "🦈", "tide");
  C("t4", "Undertow", 4, "s", 0, 0, "", "kill", "", "🌀", "tide");
  C("t5", "Healing Rain", 2, "s", 0, 0, "", "heal:5", "", "🌧️", "tide");
  C("t6", "Deep Tentacle", 5, "c", 4, 6, "guard", "", "", "🦑", "tide");
  C("t7", "Mind Surge", 3, "s", 0, 0, "", "draw:2", "", "🧠", "tide");
  C("t8", "Coral Mage", 4, "c", 3, 4, "", "dmgAll:1", "", "🧜", "tide");
  C("t9", "Leviathan", 7, "c", 6, 9, "guard", "", "", "🐋", "tide");
  C("t10", "Tidal Wave", 6, "s", 0, 0, "", "dmgAll:4;draw:1", "", "🌊", "tide");
  C("t11", "Tide Caller", 2, "c", 2, 2, "", "heal:2", "", "🐚", "tide");
  C("t12", "Riptide", 2, "s", 0, 0, "", "dmgT:2", "", "💧", "tide");
  // Umbra
  C("u1", "Shade Rat", 1, "c", 1, 2, "", "", "", "🐀", "umbra");
  C("u2", "Bone Archer", 2, "c", 2, 2, "", "dmgFace:1", "", "🏹", "umbra");
  C("u3", "Wraith", 3, "c", 3, 3, "drain", "", "", "👻", "umbra");
  C("u4", "Soul Siphon", 3, "s", 0, 0, "", "drainT:3", "", "🩸", "umbra");
  C("u5", "Grave Knight", 4, "c", 4, 4, "guard", "", "", "⚔️", "umbra");
  C("u6", "Dread Curse", 5, "s", 0, 0, "", "kill;dmgFace:2", "", "💀", "umbra");
  C("u7", "Vampire Lord", 6, "c", 5, 6, "drain haste", "", "", "🧛", "umbra");
  C("u8", "Hollow Reaper", 5, "c", 5, 3, "", "", "dmgFace:3", "🪦", "umbra");
  C("u9", "Night Terror", 8, "c", 7, 7, "drain", "dmgAll:2", "", "🦇", "umbra");
  C("u10", "Dark Pact", 1, "s", 0, 0, "", "drainT:1", "", "🕯️", "umbra");
  C("u11", "Bat Swarm", 2, "s", 0, 0, "", "summon:u13,2", "", "🦇", "umbra");
  C("u12", "Ghoul", 3, "c", 3, 2, "", "", "summon:u13,1", "🧟", "umbra");
  C("u13", "Bat", 1, "c", 1, 1, "haste", "", "", "🦇", "umbra");
  // Neutral
  C("n1", "Shield Bearer", 2, "c", 1, 4, "guard", "", "", "🛡️", "neutral");
  C("n2", "Field Medic", 3, "c", 2, 4, "", "heal:3", "", "⛑️", "neutral");
  C("n3", "Mercenary", 4, "c", 4, 4, "", "", "", "🗡️", "neutral");
  C("n4", "Healing Salve", 1, "s", 0, 0, "", "heal:3", "", "🧴", "neutral");
  // More cards (only in custom decks)
  C("e15", "Kindle", 1, "s", 0, 0, "", "dmgT:1;draw:1", "", "🕯️", "ember");
  C("e16", "Cinder Knight", 4, "c", 5, 3, "haste", "", "", "🏇", "ember");
  C("g13", "Heartwood Sage", 5, "c", 4, 5, "", "heal:4;draw:1", "", "🧙‍♀️", "grove");
  C("g14", "Overgrowth", 4, "s", 0, 0, "", "buffAll:2,2", "", "🌲", "grove");
  C("t13", "Abyssal Angler", 4, "c", 4, 4, "", "draw:1", "", "🐡", "tide");
  C("t14", "Ice Spear", 3, "s", 0, 0, "", "dmgT:4", "", "🧊", "tide");
  C("u14", "Blood Ritual", 4, "s", 0, 0, "", "drainT:5", "", "🩸", "umbra");
  C("u15", "Crypt Lord", 7, "c", 6, 6, "drain", "", "", "👑", "umbra");
  C("n5", "Battle Drummer", 3, "c", 2, 3, "", "buffAll:1,0", "", "🥁", "neutral");
  C("n6", "Stonehide Giant", 6, "c", 6, 6, "", "", "", "🗿", "neutral");
  C("n7", "Arcane Bolt", 2, "s", 0, 0, "", "dmgT:2", "", "✨", "neutral");
  C("coin", "Lucky Coin", 0, "s", 0, 0, "", "ramp:1", "", "🪙", "neutral");

  const FACTIONS = {
    ember: { name: "Ember", icon: "🔥", color: "#e8643a", blurb: "Fast and fiery. Haste creatures and burn spells to finish the fight quickly.", ids: ["e1", "e2", "e3", "e4", "e5", "e6", "e7", "e8", "e9", "e10", "e12", "e13", "e14"] },
    grove: { name: "Grove", icon: "🌿", color: "#5fb85a", blurb: "Big sturdy creatures and team buffs. Outgrow the other side.", ids: ["g1", "g2", "g3", "g4", "g5", "g6", "g7", "g8", "g9", "g10", "g11", "g12"] },
    tide: { name: "Tide", icon: "🌊", color: "#4aa3e0", blurb: "Control. Guards, healing, board wipes and card draw.", ids: ["t1", "t2", "t3", "t4", "t5", "t6", "t7", "t8", "t9", "t10", "t11", "t12"] },
    umbra: { name: "Umbra", icon: "🌑", color: "#9a6fd8", blurb: "Life drain and removal. Win the long game by stealing health.", ids: ["u1", "u2", "u3", "u4", "u5", "u6", "u7", "u8", "u9", "u10", "u11", "u12"] },
  };
  const NEUTRALS = ["n1", "n2", "n3", "n4"];
  const TOKENS = { e11: 1, u13: 1, coin: 1 };
  function collection() { return Object.keys(CARDS).filter((id) => !TOKENS[id]).sort((a, b) => CARDS[a].cost - CARDS[b].cost || CARDS[a].name.localeCompare(CARDS[b].name)); }
  // custom decks are encoded as "x:id.id.id..." (30 ids, at most 2 of each)
  function validCustom(str) {
    if (typeof str !== "string" || str.indexOf("x:") !== 0) return null;
    const ids = str.slice(2).split(".");
    if (ids.length !== 30) return null;
    const cnt = {};
    for (const id of ids) { if (!CARDS[id] || TOKENS[id]) return null; cnt[id] = (cnt[id] || 0) + 1; if (cnt[id] > 2) return null; }
    return ids;
  }
  function deckList(f) {
    const cu = validCustom(f);
    if (cu) return cu.slice();
    if (!FACTIONS[f]) f = "ember";
    const list = [];
    FACTIONS[f].ids.forEach((id) => { list.push(id); if (id !== "e12") list.push(id); });
    for (let i = 0; list.length < 30; i++) list.push(NEUTRALS[i % NEUTRALS.length]);
    return list.slice(0, 30);
  }

  // ---------------------------------------------------------------- text
  function fxText(fx) {
    return fx.split(";").filter(Boolean).map((p) => {
      const a = p.split(":"), n = a[0], v = a[1] ? a[1].split(",") : [];
      switch (n) {
        case "dmgT": return "Deal " + v[0] + " damage to a character.";
        case "drainT": return "Deal " + v[0] + " damage to a character and heal your hero for " + v[0] + ".";
        case "buffT": return "Give a friendly creature +" + v[0] + "/+" + v[1] + ".";
        case "kill": return "Destroy an enemy creature.";
        case "dmgFace": return "Deal " + v[0] + " damage to the enemy hero.";
        case "dmgAll": return "Deal " + v[0] + " damage to all enemy creatures.";
        case "dmgRand": return "Deal " + v[0] + " damage to a random enemy.";
        case "heal": return "Heal your hero for " + v[0] + ".";
        case "draw": return "Draw " + (v[0] === "1" ? "a card" : v[0] + " cards") + ".";
        case "buffAll": return "Give your creatures +" + v[0] + "/+" + v[1] + ".";
        case "ramp": return "Gain " + v[0] + " mana this turn.";
        case "bloom": return "Gain +" + v[0] + " max mana and refill " + v[0] + " mana.";
        case "summon": return "Summon " + v[1] + " " + CARDS[v[0]].name + (v[1] === "1" ? "" : "s") + ".";
        default: return "";
      }
    }).join(" ");
  }
  function cardText(c) {
    const t = [];
    const kws = [];
    if (c.g) kws.push("Guard"); if (c.h) kws.push("Haste"); if (c.d) kws.push("Drain");
    if (kws.length) t.push(kws.join(", ") + ".");
    if (c.fx) t.push((c.type === "c" ? "Battlecry: " : "") + fxText(c.fx));
    if (c.dr) t.push("Deathrattle: " + fxText(c.dr));
    return t.join(" ");
  }
  function needTarget(c) {
    if (c.type !== "s") return null;
    if (/dmgT|drainT/.test(c.fx)) return "any";
    if (/buffT/.test(c.fx)) return "friend";
    if (/kill/.test(c.fx)) return "enemy";
    return null;
  }

  // ---------------------------------------------------------------- state
  function shuffle(a) {
    for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); const t = a[i]; a[i] = a[j]; a[j] = t; }
    return a;
  }
  function log(s, t) { s.log.push(t); while (s.log.length > 40) s.log.shift(); }
  function newGame(names, decks, first) {
    const s = { v: 1, turn: first, first, n: 0, win: -1, uid: 1, log: [], p: [], last: { t: "none", side: first } };
    for (let i = 0; i < 2; i++) {
      s.p.push({ name: names[i], fac: String(decks[i]).indexOf("x:") === 0 ? "custom" : decks[i], hp: 20, mana: 0, max: 0, hand: [], deck: shuffle(deckList(decks[i])), board: [], fat: 0 });
    }
    for (let i = 0; i < 2; i++) {
      const n = i === first ? 3 : 4;
      for (let k = 0; k < n; k++) draw(s, i, true);
      if (i !== first) s.p[i].hand.push("coin");
    }
    log(s, "The duel begins. " + names[first] + " goes first.");
    startTurn(s);
    return s;
  }
  function draw(s, side, silent) {
    const P = s.p[side];
    if (!P.deck.length) {
      P.fat++;
      P.hp -= P.fat;
      log(s, P.name + " has no cards left and takes " + P.fat + " fatigue damage.");
      checkWin(s);
      return;
    }
    const id = P.deck.pop();
    if (P.hand.length >= 8) { log(s, P.name + " burns " + CARDS[id].name + " (hand full)."); return; }
    P.hand.push(id);
  }
  function startTurn(s) {
    const P = s.p[s.turn];
    P.max = Math.min(10, P.max + 1);
    P.mana = P.max;
    P.board.forEach((m) => { m.ready = true; });
    if (s.n > 0) draw(s, s.turn);
    s.n++;
    log(s, "— " + P.name + "'s turn —");
  }
  function checkWin(s) {
    if (s.win >= 0) return;
    const a = s.p[0].hp <= 0, b = s.p[1].hp <= 0;
    if (a && b) s.win = 1 - s.turn;
    else if (a) s.win = 1;
    else if (b) s.win = 0;
    if (s.win >= 0) log(s, s.p[s.win].name + " wins the duel!");
  }
  function find(s, side, uid) {
    const b = s.p[side].board;
    for (let i = 0; i < b.length; i++) if (b[i].uid === uid) return b[i];
    return null;
  }
  function summon(s, side, id, ready) {
    const P = s.p[side];
    if (P.board.length >= 6) return null;
    const c = CARDS[id];
    const m = { uid: s.uid++, id, atk: c.atk, hp: c.hp, max: c.hp, ready: !!ready };
    P.board.push(m);
    return m;
  }
  function hurt(s, ref, n) {
    if (n <= 0) return 0;
    if (ref.uid == null) { s.p[ref.side].hp -= n; return n; }
    const m = find(s, ref.side, ref.uid);
    if (!m) return 0;
    m.hp -= n;
    return n;
  }
  function healHero(s, side, n) {
    const P = s.p[side];
    P.hp = Math.min(20, P.hp + n);
  }
  function resolve(s) {
    for (let guard = 0; guard < 20; guard++) {
      let any = false;
      for (let side = 0; side < 2; side++) {
        const P = s.p[side];
        const dead = P.board.filter((m) => m.hp <= 0);
        if (dead.length) {
          any = true;
          P.board = P.board.filter((m) => m.hp > 0);
          dead.forEach((m) => {
            log(s, CARDS[m.id].name + " is destroyed.");
            const dr = CARDS[m.id].dr;
            if (dr) runFx(s, side, dr, null);
          });
        }
      }
      if (!any) break;
    }
    checkWin(s);
  }
  function allChars(s) {
    const r = [];
    for (let side = 0; side < 2; side++) {
      r.push({ side, uid: null });
      s.p[side].board.forEach((m) => r.push({ side, uid: m.uid }));
    }
    return r;
  }
  function runFx(s, p, fx, target) {
    const opp = 1 - p;
    fx.split(";").filter(Boolean).forEach((part) => {
      const a = part.split(":"), n = a[0], v = a[1] ? a[1].split(",").map(Number) : [];
      const sv = a[1] ? a[1].split(",") : [];
      switch (n) {
        case "dmgT": if (target) { hurt(s, target, v[0]); } break;
        case "drainT": if (target) { const d = hurt(s, target, v[0]); if (d) healHero(s, p, v[0]); } break;
        case "buffT": if (target && target.uid != null) { const m = find(s, target.side, target.uid); if (m) { m.atk += v[0]; m.hp += v[1]; m.max += v[1]; } } break;
        case "kill": if (target && target.uid != null) { const m = find(s, target.side, target.uid); if (m) m.hp = 0; } break;
        case "dmgFace": hurt(s, { side: opp, uid: null }, v[0]); break;
        case "dmgAll": s.p[opp].board.slice().forEach((m) => hurt(s, { side: opp, uid: m.uid }, v[0])); break;
        case "dmgRand": { const t = allChars(s).filter((r) => r.side === opp); if (t.length) hurt(s, t[Math.floor(Math.random() * t.length)], v[0]); break; }
        case "heal": healHero(s, p, v[0]); break;
        case "draw": for (let i = 0; i < v[0]; i++) draw(s, p); break;
        case "buffAll": s.p[p].board.forEach((m) => { m.atk += v[0]; m.hp += v[1]; m.max += v[1]; }); break;
        case "ramp": s.p[p].mana += v[0]; break;
        case "bloom": { const P = s.p[p]; const old = P.max; P.max = Math.min(10, P.max + v[0]); P.mana += (P.max - old) + 0; break; }
        case "summon": for (let i = 0; i < v[1]; i++) summon(s, p, sv[0], true); break;
        default: break;
      }
    });
  }
  function validTargets(s, p, kind) {
    const out = [];
    if (kind === "any") return allChars(s);
    if (kind === "friend") { s.p[p].board.forEach((m) => out.push({ side: p, uid: m.uid })); return out; }
    if (kind === "enemy") { s.p[1 - p].board.forEach((m) => out.push({ side: 1 - p, uid: m.uid })); return out; }
    return out;
  }
  function attackTargets(s, p) {
    const opp = 1 - p, B = s.p[opp].board;
    const guards = B.filter((m) => CARDS[m.id].g);
    if (guards.length) return guards.map((m) => ({ side: opp, uid: m.uid }));
    const r = B.map((m) => ({ side: opp, uid: m.uid }));
    r.push({ side: opp, uid: null });
    return r;
  }
  const same = (a, b) => a && b && a.side === b.side && a.uid === b.uid;

  // returns an error string, or null on success. Mutates s.
  function apply(s, p, a) {
    if (s.win >= 0) return "The game is over.";
    if (s.turn !== p) return "It is not your turn.";
    const P = s.p[p];
    if (a.type === "end") {
      s.turn = 1 - p;
      startTurn(s);
      resolve(s);
      return null;
    }
    if (a.type === "play") {
      const id = P.hand[a.i];
      if (!id) return "No such card.";
      const c = CARDS[id];
      if (c.cost > P.mana) return "Not enough mana.";
      const kind = needTarget(c);
      if (kind) {
        const ok = validTargets(s, p, kind);
        if (!ok.length) return "No valid target.";
        if (!a.target || !ok.some((t) => same(t, a.target))) return "Choose a valid target.";
      }
      if (c.type === "c" && P.board.length >= 6) return "Your board is full.";
      P.hand.splice(a.i, 1);
      P.mana -= c.cost;
      s.last = { t: "play", side: p, id: id, uid: a.target && a.target.uid != null ? a.target.uid : -1, tside: a.target ? a.target.side : -1 };
      if (c.type === "c") {
        summon(s, p, id, c.h);
        log(s, P.name + " plays " + c.name + ".");
        if (c.fx) runFx(s, p, c.fx, null);
      } else {
        log(s, P.name + " casts " + c.name + ".");
        runFx(s, p, c.fx, a.target || null);
      }
      resolve(s);
      return null;
    }
    if (a.type === "attack") {
      const m = find(s, p, a.uid);
      if (!m) return "No such creature.";
      if (!m.ready) return "That creature cannot attack yet.";
      if (m.atk <= 0) return "That creature has no attack.";
      const ok = attackTargets(s, p);
      if (!a.target || !ok.some((t) => same(t, a.target))) return "Invalid target (a Guard must be attacked first).";
      m.ready = false;
      s.last = { t: "atk", side: p, id: m.id, uid: m.uid, tuid: a.target.uid == null ? -1 : a.target.uid, tside: a.target.side };
      const c = CARDS[m.id];
      let dealt = 0;
      if (a.target.uid == null) {
        dealt = hurt(s, a.target, m.atk);
        log(s, c.name + " hits " + s.p[a.target.side].name + " for " + m.atk + ".");
      } else {
        const d = find(s, a.target.side, a.target.uid);
        const back = d.atk;
        dealt = hurt(s, a.target, m.atk);
        hurt(s, { side: p, uid: m.uid }, back);
        log(s, c.name + " attacks " + CARDS[d.id].name + ".");
      }
      if (c.d && dealt > 0) healHero(s, p, dealt);
      resolve(s);
      return null;
    }
    return "Unknown action.";
  }

  // ---------------------------------------------------------------- bot
  function botChoose(s, p) {
    const P = s.p[p], opp = 1 - p, O = s.p[opp];
    let best = null;
    P.hand.forEach((id, i) => {
      const c = CARDS[id];
      if (c.cost > P.mana) return;
      if (c.type === "c") {
        if (P.board.length >= 6) return;
        let sc = 10 + c.cost;
        if (/dmgAll/.test(c.fx)) sc += O.board.length;
        consider({ type: "play", i }, sc);
        return;
      }
      const first = c.fx.split(";")[0].split(":");
      const n = first[0], v = first[1] ? first[1].split(",").map(Number) : [];
      const kind = needTarget(c);
      if (kind === "any") {
        const killable = O.board.filter((m) => m.hp <= v[0]).sort((x, y) => (y.atk + y.hp) - (x.atk + x.hp));
        if (O.hp <= v[0]) consider({ type: "play", i, target: { side: opp, uid: null } }, 100);
        else if (killable.length && killable[0].atk + killable[0].hp >= 4) consider({ type: "play", i, target: { side: opp, uid: killable[0].uid } }, 20 + killable[0].atk + killable[0].hp);
        else if (!O.board.length) consider({ type: "play", i, target: { side: opp, uid: null } }, 6);
        else if (P.mana >= c.cost + 4) consider({ type: "play", i, target: { side: opp, uid: null } }, 3);
      } else if (kind === "friend") {
        const mine = P.board.slice().sort((x, y) => y.atk - x.atk);
        if (mine.length) consider({ type: "play", i, target: { side: p, uid: mine[0].uid } }, 9);
      } else if (kind === "enemy") {
        const t = O.board.slice().sort((x, y) => (y.atk + y.hp) - (x.atk + x.hp));
        if (t.length && t[0].atk + t[0].hp >= 5) consider({ type: "play", i, target: { side: opp, uid: t[0].uid } }, 18);
      } else if (n === "dmgAll") {
        const kill = O.board.filter((m) => m.hp <= v[0]).length, mine = P.board.filter((m) => m.hp <= v[0]).length;
        const sc = 6 * kill - 4 * mine;
        if (sc >= 6) consider({ type: "play", i }, sc + 4);
      } else if (n === "heal") { if (P.hp <= 20) consider({ type: "play", i }, 12); }
      else if (n === "draw") { if (P.hand.length < 6) consider({ type: "play", i }, 7); }
      else if (n === "buffAll") { if (P.board.length >= 2) consider({ type: "play", i }, 8); }
      else if (n === "bloom" || n === "ramp") { if (P.max < 10 || n === "ramp") consider({ type: "play", i }, 3); }
      else if (n === "summon") { if (P.board.length <= 4) consider({ type: "play", i }, 9); }
      else consider({ type: "play", i }, 5);
    });
    function consider(a, sc) { if (!best || sc > best.sc) best = { a, sc }; }
    if (best) return best.a;
    const targets = attackTargets(s, p);
    const guards = targets.length && targets[0].uid != null && CARDS[find(s, opp, targets[0].uid).id].g;
    const atk = P.board.filter((m) => m.ready && m.atk > 0);
    for (let k = 0; k < atk.length; k++) {
      const m = atk[k];
      const tl = attackTargets(s, p);
      const face = tl.find((t) => t.uid == null);
      const totalAtk = atk.reduce((x, y) => x + y.atk, 0);
      if (face && totalAtk >= O.hp) return { type: "attack", uid: m.uid, target: face };
      const cr = tl.filter((t) => t.uid != null).map((t) => find(s, opp, t.uid));
      const good = cr.filter((d) => m.atk >= d.hp && d.atk < m.hp).sort((x, y) => (y.atk + y.hp) - (x.atk + x.hp));
      if (good.length) return { type: "attack", uid: m.uid, target: { side: opp, uid: good[0].uid } };
      if (face && !(cr.some((d) => d.atk >= 4) && P.hp < 10)) return { type: "attack", uid: m.uid, target: face };
      if (guards) { const g = cr.slice().sort((x, y) => x.hp - y.hp)[0]; if (m.atk >= g.hp || P.hp > 15) return { type: "attack", uid: m.uid, target: { side: opp, uid: g.uid } }; }
    }
    return { type: "end" };
  }

  root.EF = { collection, validCustom, TOKENS, CARDS, FACTIONS, deckList, cardText, fxText, needTarget, newGame, apply, validTargets, attackTargets, botChoose, find, same };
})(typeof window !== "undefined" ? window : globalThis);
