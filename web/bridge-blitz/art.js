// Bridge Blitz artwork: outlined cartoon characters (pre-rendered to sprites), scenery, bridge and props.
window.BBArt = (() => {
  "use strict";
  const INK = "#1b2440";
  const TAU = Math.PI * 2;

  // ---------------------------------------------------------------- shape helpers
  function shape(g, fill, line) {
    g.fillStyle = fill; g.fill();
    if (line !== 0) { g.strokeStyle = INK; g.lineWidth = line || 4; g.stroke(); }
  }
  function box(g, x, y, w, h, r, fill, line) {
    g.beginPath();
    g.moveTo(x + r, y); g.arcTo(x + w, y, x + w, y + h, r); g.arcTo(x + w, y + h, x, y + h, r);
    g.arcTo(x, y + h, x, y, r); g.arcTo(x, y, x + w, y, r); g.closePath();
    shape(g, fill, line);
  }
  function oval(g, x, y, rx, ry, fill, line) {
    g.beginPath(); g.ellipse(x, y, rx, ry, 0, 0, TAU); shape(g, fill, line);
  }
  function path(g, pts, fill, line) {
    g.beginPath(); g.moveTo(pts[0][0], pts[0][1]);
    for (let i = 1; i < pts.length; i++) g.lineTo(pts[i][0], pts[i][1]);
    g.closePath(); shape(g, fill, line);
  }
  // a thick rounded limb with an outline
  function limb(g, x0, y0, x1, y1, w, color) {
    g.lineCap = "round";
    for (const [c, lw] of [[INK, w + 7], [color, w]]) {
      g.strokeStyle = c; g.lineWidth = lw;
      g.beginPath(); g.moveTo(x0, y0); g.lineTo(x1, y1); g.stroke();
    }
  }

  // ---------------------------------------------------------------- characters
  // Local units: 100 = one world unit, origin between the feet, y up is negative.
  const LOOKS = {
    soldier:  { main: "#2f8cff", dark: "#1c5fc4", cloth: "#4aa3ff", skin: "#ffd2ac" },
    enemy:    { main: "#e8413c", dark: "#a8232a", cloth: "#d63a3a", skin: "#f5c09a" },
    runner:   { main: "#ff8a1f", dark: "#c45a08", cloth: "#ffa23e", skin: "#f5c09a" },
    archer:   { main: "#9b51c9", dark: "#642b8c", cloth: "#7d3cab", skin: "#f5c09a" },
    brute:    { main: "#7a3f6e", dark: "#4a2342", cloth: "#8a4a5c", skin: "#d99a76" },
    bomber:   { main: "#3c4252", dark: "#22262f", cloth: "#ff9a3c", skin: "#f5c09a" },
    splitter: { main: "#28bd7a", dark: "#137a4c", cloth: "#33cf8a", skin: "#c9f2d6" },
    elite:    { main: "#ffbd1f", dark: "#b07a00", cloth: "#58627a", skin: "#e8b08a" },
    boss:     { main: "#e8413c", dark: "#8f1822", cloth: "#5b2630", skin: "#e58f6c" },
  };

  function legs(g, c, sw, spread, w) {
    const lift = Math.max(0, sw) * 9, lift2 = Math.max(0, -sw) * 9;
    limb(g, -spread, -32, -spread - 2, -9 - lift, w, c.dark);
    limb(g, spread, -32, spread + 2, -9 - lift2, w, c.dark);
    box(g, -spread - 10, -11 - lift, 17, 11, 5, "#3a2f2a", 3);
    box(g, spread - 7, -11 - lift2, 17, 11, 5, "#3a2f2a", 3);
  }

  function face(g, y, r, angry) {
    for (const x of [-r * 0.38, r * 0.38]) {
      oval(g, x, y, r * 0.2, r * 0.24, "#fff", 2);
      g.fillStyle = INK; g.beginPath(); g.arc(x * 0.88, y + r * 0.04, r * 0.11, 0, TAU); g.fill();
    }
    g.strokeStyle = INK; g.lineWidth = 3.5; g.lineCap = "round";
    if (angry) {
      g.beginPath();
      g.moveTo(-r * 0.66, y - r * 0.42); g.lineTo(-r * 0.14, y - r * 0.2);
      g.moveTo(r * 0.66, y - r * 0.42); g.lineTo(r * 0.14, y - r * 0.2);
      g.stroke();
      g.beginPath(); g.arc(0, y + r * 0.66, r * 0.26, Math.PI * 1.15, Math.PI * 1.85); g.stroke();
    }
  }

  function dome(g, y, r, c, line) {
    g.beginPath(); g.arc(0, y, r, Math.PI, 0); g.closePath(); shape(g, c.main, line);
    box(g, -r - 3, y - 3, r * 2 + 6, 8, 4, c.dark, 3);
    g.fillStyle = "rgba(255,255,255,0.45)";
    g.beginPath(); g.ellipse(-r * 0.42, y - r * 0.55, r * 0.2, r * 0.13, -0.6, 0, TAU); g.fill();
  }

  function rifle(g, x, top) {
    box(g, x, top + 4, 8, 46, 3, "#4b5263", 3);
    box(g, x - 3, top, 14, 9, 3, "#2d313d", 3);
    g.fillStyle = "#9aa3b8"; g.fillRect(x + 2, top + 12, 2, 22);
  }

  function marine(g, c, sw, kit) {
    legs(g, c, sw, 9, 11);
    limb(g, -17, -55, -23, -40 + sw * 4, 9, c.cloth);
    rifle(g, 14, -100);
    if (kit === "gunner") rifle(g, -22, -96);
    if (kit === "radio") { limb(g, -10, -60, -20, -118, 2, "#3b4152"); oval(g, -20, -119, 4, 4, "#ff5a4a", 2.5); }
    box(g, -19, -63, 38, 36, 12, c.cloth);
    box(g, -19, -36, 38, 8, 3, "#2a2f45", 2.5);     // belt
    box(g, -16, -35, 8, 10, 3, "#8a6a3c", 2); box(g, 8, -35, 8, 10, 3, "#8a6a3c", 2);
    if (kit === "medic") {
      box(g, -14, -58, 28, 27, 7, "#f4f7fb", 3.5);
      g.fillStyle = "#e8413c"; g.fillRect(-4, -54, 8, 19); g.fillRect(-10, -48, 20, 7);
    } else if (kit === "demo") {
      box(g, -15, -57, 30, 27, 7, "#5a4a3a", 3.5);
      for (const x of [-11, -3, 5]) { box(g, x, -66, 7, 24, 3, "#e8413c", 2); limb(g, x + 3.5, -66, x + 6, -72, 1.5, "#f2ead8"); }
      box(g, -15, -48, 30, 6, 2, "#d9c29a", 2);
    } else if (kit === "engineer") {
      box(g, -14, -57, 28, 27, 6, "#8b93a7", 3.5);
      limb(g, -8, -52, 8, -36, 4, "#e9edf5"); oval(g, -9, -53, 5, 5, "#e9edf5", 2.5);
    } else if (kit === "radio") {
      box(g, -14, -57, 28, 27, 5, "#59627a", 3.5);
      for (const y of [-51, -45, -39]) box(g, -9, y, 18, 3, 1.5, "#2a2f45", 0);
      oval(g, 7, -52, 3, 3, "#6dff9a", 1.5);
    } else {
      box(g, -13, -56, 26, 26, 8, "#7a8f4a", 3.5);  // backpack
      box(g, -9, -45, 18, 9, 3, "#5d6f37", 2);
      box(g, -15, -62, 30, 9, 4, "#b79a66", 2.5);   // bedroll
    }
    limb(g, 17, -55, 19, -48, 9, c.cloth);
    oval(g, 19, -49, 6, 6, c.skin, 3);
    oval(g, -19, -63, 8, 7, c.main, 3); oval(g, 19, -63, 8, 7, c.main, 3);   // shoulder pads
    oval(g, 0, -70, 16, 13, c.skin, 3);
    dome(g, -73, 21, c);
    if (kit === "medic") { g.fillStyle = "#e8413c"; g.fillRect(-3, -90, 6, 14); g.fillRect(-7, -86, 14, 6); }
    else if (kit === "engineer") box(g, -4, -96, 8, 22, 3, "#fff2b0", 2);
    else if (kit === "gunner") { box(g, -21, -80, 42, 6, 3, "#2a2f45", 0); oval(g, -20, -73, 6, 8, "#2a2f45", 2); oval(g, 20, -73, 6, 8, "#2a2f45", 2); }
    else { box(g, -3, -94, 6, 17, 3, "rgba(255,255,255,0.75)", 0); }
  }

  const PAINT = {
    // seen from behind: the squad marches away from the camera
    soldier: (g, c, sw) => marine(g, c, sw, "rookie"),
    gunners: (g, c, sw) => marine(g, c, sw, "gunner"),
    engineers: (g, c, sw) => marine(g, c, sw, "engineer"),
    medics: (g, c, sw) => marine(g, c, sw, "medic"),
    demo: (g, c, sw) => marine(g, c, sw, "demo"),
    radio: (g, c, sw) => marine(g, c, sw, "radio"),
    enemy(g, c, sw) {
      legs(g, c, sw, 9, 11);
      box(g, -18, -60, 36, 33, 11, c.cloth);
      box(g, -18, -39, 36, 8, 3, "#5a1a1e", 2);
      limb(g, -18, -53, -27, -36 - sw * 8, 9, c.skin);
      limb(g, 18, -53, 27, -36 + sw * 8, 9, c.skin);
      oval(g, 0, -72, 19, 18, c.skin);
      face(g, -69, 19, true);
      dome(g, -79, 20, c);
    },
    runner(g, c, sw) {
      legs(g, c, sw * 1.4, 8, 9);
      box(g, -13, -57, 26, 30, 10, c.cloth);
      limb(g, -13, -51, -28, -44 - sw * 13, 8, c.skin);
      limb(g, 13, -51, 28, -44 + sw * 13, 8, c.skin);
      path(g, [[12, -80], [34, -90], [30, -78], [38, -72], [14, -73]], c.main, 3);
      oval(g, 0, -70, 18, 17, c.skin);
      face(g, -67, 18, true);
      box(g, -20, -83, 40, 9, 4, c.main, 3);
      path(g, [[-10, -83], [-6, -98], [-1, -86], [6, -100], [11, -83]], "#5b3a24", 3);
    },
    archer(g, c, sw) {
      legs(g, c, sw, 9, 10);
      path(g, [[-19, -28], [-15, -62], [15, -62], [19, -28]], c.cloth);
      box(g, -16, -42, 32, 7, 3, "#c9a227", 2);
      g.beginPath(); g.arc(0, -73, 23, 0, TAU); shape(g, c.main);
      path(g, [[-10, -92], [6, -108], [12, -90]], c.main, 3);
      oval(g, 0, -69, 15, 14, c.skin, 3);
      face(g, -68, 17, true);
      g.lineCap = "round";
      for (const [col, lw] of [[INK, 9], ["#b5762f", 4]]) {
        g.strokeStyle = col; g.lineWidth = lw;
        g.beginPath(); g.arc(22, -50, 27, -1.25, 1.25); g.stroke();
      }
      g.strokeStyle = "#f2ead8"; g.lineWidth = 2;
      g.beginPath(); g.moveTo(30.5, -75); g.lineTo(30.5, -25); g.stroke();
      limb(g, -14, -52, 8, -50, 8, c.cloth);
      oval(g, 11, -50, 6, 6, c.skin, 3);
    },
    brute(g, c, sw) {
      legs(g, c, sw * 0.6, 14, 15);
      path(g, [[-22, -28], [-33, -68], [-14, -78], [14, -78], [33, -68], [22, -28]], c.cloth);
      box(g, -23, -40, 46, 10, 4, "#3b2a2a", 3);
      box(g, -6, -41, 12, 12, 3, "#d9b23a", 2);
      limb(g, -30, -64, -39, -34 - sw * 6, 16, c.skin);
      limb(g, 30, -64, 39, -34 + sw * 6, 16, c.skin);
      oval(g, -40, -31 - sw * 6, 11, 11, c.skin);
      oval(g, 40, -31 + sw * 6, 11, 11, c.skin);
      oval(g, -30, -68, 13, 11, "#8d96a8");
      oval(g, 30, -68, 13, 11, "#8d96a8");
      path(g, [[-36, -76], [-32, -90], [-25, -77]], "#e9edf5", 3);
      path(g, [[36, -76], [32, -90], [25, -77]], "#e9edf5", 3);
      oval(g, 0, -78, 18, 16, c.skin);
      face(g, -76, 18, true);
      box(g, -7, -101, 14, 14, 5, c.main, 3);
    },
    bomber(g, c, sw) {
      legs(g, c, sw, 9, 11);
      box(g, -18, -58, 36, 31, 11, c.cloth);
      for (const x of [-12, -3, 6]) box(g, x, -52, 7, 20, 3, "#e8413c", 2);
      limb(g, -17, -51, -20, -84, 8, c.skin);
      limb(g, 17, -51, 20, -84, 8, c.skin);
      oval(g, 0, -66, 17, 15, c.skin);
      face(g, -64, 17, true);
      oval(g, 0, -99, 21, 20, "#262a35");
      g.fillStyle = "rgba(255,255,255,0.4)"; g.beginPath(); g.ellipse(-8, -106, 5, 3.5, -0.6, 0, TAU); g.fill();
      box(g, -6, -123, 12, 8, 3, "#7d8494", 3);
    },
    splitter(g, c, sw) {
      legs(g, c, sw, 10, 11);
      limb(g, -20, -48, -29, -34 - sw * 7, 8, c.main);
      limb(g, 20, -48, 29, -34 + sw * 7, 8, c.main);
      for (const x of [-12, 12]) {
        limb(g, x, -76, x * 1.7, -94, 3, c.dark);
        oval(g, x * 1.7, -96, 6, 6, "#fff47a", 3);
      }
      oval(g, 0, -55, 27, 31, c.cloth);
      face(g, -61, 21, true);
      g.strokeStyle = c.dark; g.lineWidth = 3; g.setLineDash([6, 5]);
      g.beginPath(); g.moveTo(0, -86); g.lineTo(0, -72); g.moveTo(0, -45); g.lineTo(0, -26); g.stroke();
      g.setLineDash([]);
    },
    elite(g, c, sw) {
      legs(g, c, sw * 0.7, 12, 14);
      path(g, [[-24, -62], [-30, -14], [30, -14], [24, -62]], "#8f1822");
      box(g, -22, -66, 44, 40, 12, c.cloth);
      path(g, [[-14, -62], [14, -62], [0, -40]], c.main, 3);
      limb(g, 22, -58, 34, -42 + sw * 5, 13, c.cloth);
      box(g, 31, -88, 9, 56, 4, "#dfe6f2", 3);         // sword
      box(g, 24, -40, 23, 7, 3, c.main, 3);
      limb(g, -22, -58, -30, -44, 13, c.cloth);
      path(g, [[-46, -60], [-16, -60], [-18, -34], [-31, -22], [-44, -34]], c.main);
      oval(g, -31, -44, 6, 6, "#fff2b8", 2);
      oval(g, -23, -63, 11, 9, c.main);
      oval(g, 23, -63, 11, 9, c.main);
      oval(g, 0, -77, 19, 17, c.skin);
      face(g, -75, 19, true);
      path(g, [[-3, -102], [10, -122], [24, -106], [8, -100]], "#e8413c", 3);
      dome(g, -83, 21, c);
    },
    boss(g, c, sw) {
      legs(g, c, sw * 0.5, 16, 17);
      path(g, [[-26, -26], [-36, -68], [-18, -82], [18, -82], [36, -68], [26, -26]], c.skin);
      path(g, [[-28, -40], [28, -40], [24, -22], [8, -30], [0, -18], [-8, -30], [-24, -22]], c.cloth, 3);
      box(g, -29, -45, 58, 11, 5, "#3b2a2a", 3);
      oval(g, 0, -39, 9, 9, "#ffd23f", 3);
      limb(g, -32, -66, -43, -36 - sw * 6, 17, c.skin);
      limb(g, 32, -66, 43, -38 + sw * 6, 17, c.skin);
      path(g, [[40, -38], [50, -44], [66, -96], [48, -102], [36, -46]], "#8a5a36");  // club
      for (const [x, y] of [[52, -96], [64, -86], [47, -80]]) oval(g, x, y, 4.5, 4.5, "#dfe6f2", 2.5);
      oval(g, -44, -34 - sw * 6, 12, 12, c.skin);
      oval(g, 43, -38 + sw * 6, 12, 12, c.skin);
      for (const k of [-1, 1]) path(g, [[k * 17, -96], [k * 38, -104], [k * 36, -124], [k * 29, -109], [k * 10, -103]], "#f6ecd2", 3.5);
      oval(g, 0, -86, 24, 21, c.skin);
      face(g, -85, 24, true);
      path(g, [[-9, -74], [-5, -81], [-2, -74]], "#fff", 2);
      path(g, [[9, -74], [5, -81], [2, -74]], "#fff", 2);
      path(g, [[-17, -103], [-17, -119], [-8, -110], [0, -123], [8, -110], [17, -119], [17, -103]], "#ffd23f", 3.5);
    },
  };

  Object.assign(LOOKS, {
    gunners:   { main: "#21b7a8", dark: "#12756c", cloth: "#2fd0c0", skin: "#f0bd92" },
    engineers: { main: "#ffc629", dark: "#c48d00", cloth: "#4d86d6", skin: "#ffd2ac" },
    medics:    { main: "#eef3fb", dark: "#a9b6cc", cloth: "#58a8ff", skin: "#d9a077" },
    demo:      { main: "#b05cf0", dark: "#6f2fa8", cloth: "#7c6cf0", skin: "#ffd2ac" },
    radio: LOOKS.soldier,
  });

  const BIG = { elite: true, boss: true };
  Object.assign(LOOKS, {
    rammer:   { main: "#9aa3b8", dark: "#5d6680", cloth: "#6a4a3a", skin: "#b98a6a" },
    bombard:  { main: "#3c4252", dark: "#1f232e", cloth: "#d9642a", skin: "#f0bd92" },
    warden:   { main: "#b9c3d8", dark: "#6d7894", cloth: "#44507a", skin: "#e8b08a" },
    slime:    { main: "#3ed68a", dark: "#168a55", cloth: "#56e8a0", skin: "#c9f7dd" },
    champion: { main: "#b05cf0", dark: "#6f2fa8", cloth: "#3b2f58", skin: "#e8b08a" },
  });
  Object.assign(PAINT, {
    champion: (g, c, sw) => PAINT.elite(g, c, sw),
    rammer(g, c, sw) {
      legs(g, c, sw, 18, 18);
      path(g, [[-30, -26], [-42, -66], [-24, -86], [24, -86], [42, -66], [30, -26]], c.cloth);
      box(g, -28, -46, 56, 14, 5, c.dark, 3);
      limb(g, -36, -68, -46, -34 - sw * 6, 18, c.skin); limb(g, 36, -68, 46, -34 + sw * 6, 18, c.skin);
      for (const x of [-40, 40]) { oval(g, x, -72, 15, 13, c.main); path(g, [[x - 5, -82], [x, -98], [x + 5, -82]], "#f4f7fb", 3); }
      oval(g, 0, -80, 27, 25, c.main);
      face(g, -80, 26, true);
      for (const k of [-1, 1]) path(g, [[k * 16, -98], [k * 44, -108], [k * 52, -132], [k * 30, -116], [k * 8, -104]], "#f6ecd2", 3.5);
      path(g, [[-7, -72], [0, -104], [7, -72]], "#f6ecd2", 3.5);
    },
    bombard(g, c, sw) {
      legs(g, c, sw * 0.6, 17, 17);
      box(g, -34, -76, 68, 52, 24, c.cloth);
      for (const x of [-22, -5, 12]) { oval(g, x + 5, -44, 9, 9, "#262a35", 3); box(g, x + 3, -57, 4, 6, 1, "#ffb52e", 2); }
      limb(g, -32, -62, -44, -92, 14, c.skin); limb(g, 32, -62, 44, -40 + sw * 5, 14, c.skin);
      oval(g, -46, -108, 18, 18, "#262a35"); box(g, -52, -132, 12, 9, 3, "#7d8494", 3); oval(g, -40, -135, 5, 5, "#ffb52e", 2);
      oval(g, 0, -88, 21, 19, c.skin);
      face(g, -86, 21, true);
      path(g, [[-14, -78], [0, -73], [14, -78], [8, -62], [-8, -62]], "#5b3a24", 3);
      dome(g, -96, 23, c);
    },
    warden(g, c, sw) {
      legs(g, c, sw * 0.5, 17, 17);
      box(g, -34, -80, 68, 56, 14, c.cloth);
      path(g, [[-22, -74], [22, -74], [16, -40], [0, -30], [-16, -40]], c.main);
      oval(g, 0, -58, 8, 8, "#5ab4ff", 3);
      limb(g, -34, -68, -46, -36, 16, c.dark); limb(g, 34, -68, 46, -38, 16, c.dark);
      box(g, 42, -112, 10, 80, 4, "#8a5a36", 3); box(g, 30, -122, 36, 26, 5, c.main, 3.5);
      oval(g, -36, -74, 15, 12, c.main); oval(g, 36, -74, 15, 12, c.main);
      box(g, -20, -116, 40, 38, 10, c.main);
      box(g, -13, -102, 26, 8, 3, "#1b2440", 0);
      g.fillStyle = "#ff5a4a"; g.fillRect(-9, -100, 5, 4); g.fillRect(4, -100, 5, 4);
      path(g, [[-4, -116], [0, -138], [20, -126], [6, -116]], "#e8413c", 3);
    },
    slime(g, c, sw) {
      const s = sw * 4;
      g.beginPath();
      g.moveTo(-52 - s, -2);
      g.bezierCurveTo(-60 - s, -70 + s, -30, -112 + s, 0, -112 + s);
      g.bezierCurveTo(30, -112 + s, 60 + s, -70 + s, 52 + s, -2);
      g.quadraticCurveTo(0, 8, -52 - s, -2);
      shape(g, c.cloth);
      for (const [x, y, r] of [[-30, -28, 7], [32, -44, 5], [20, -18, 4]]) oval(g, x, y, r, r, "rgba(255,255,255,0.45)", 0);
      face(g, -58 + s, 34, true);
      path(g, [[-20, -106 + s], [-22, -130 + s], [-10, -118 + s], [0, -134 + s], [10, -118 + s], [22, -130 + s], [20, -106 + s]], "#ffd23f", 3.5);
    },
  });
  Object.assign(BIG, { rammer: true, bombard: true, warden: true, slime: true, champion: true });

  const FRAMES = 6;
  const sprites = new Map();
  // frame -1 is the standing pose
  function sprite(kind, frame, white) {
    const key = kind + "|" + frame + (white ? "w" : "");
    let s = sprites.get(key);
    if (s) return s;
    const px = BIG[kind] ? 3 : 1.6;     // canvas pixels per local unit
    const cv = document.createElement("canvas");
    cv.width = Math.round(160 * px); cv.height = Math.round(150 * px);
    const g = cv.getContext("2d");
    g.lineJoin = "round";
    g.translate(cv.width / 2, cv.height - 8 * px);
    g.scale(px, px);
    const sw = frame < 0 ? 0 : Math.sin(frame / FRAMES * TAU);
    PAINT[kind](g, LOOKS[kind], sw);
    // light from the upper left, shade toward the lower right
    g.globalCompositeOperation = "source-atop";
    const light = g.createLinearGradient(-45, -115, 40, 0);
    light.addColorStop(0, "rgba(255,255,255,0.34)"); light.addColorStop(0.42, "rgba(255,255,255,0)");
    light.addColorStop(0.62, "rgba(30,20,80,0)"); light.addColorStop(1, "rgba(30,20,80,0.36)");
    g.fillStyle = light; g.fillRect(-90, -150, 180, 170);
    g.globalCompositeOperation = "source-over";
    if (white) {
      g.globalCompositeOperation = "source-atop";
      g.fillStyle = "#fff"; g.fillRect(-90, -150, 180, 170);
    }
    s = { cv: white ? cv : outlined(cv, px), px };
    sprites.set(key, s);
    return s;
  }

  function outlined(src, px) {
    const make = () => { const c = document.createElement("canvas"); c.width = src.width; c.height = src.height; return c; };
    const ink = make(), ig = ink.getContext("2d");
    ig.drawImage(src, 0, 0);
    ig.globalCompositeOperation = "source-in"; ig.fillStyle = INK; ig.fillRect(0, 0, src.width, src.height);
    const out = make(), og = out.getContext("2d"), r = 2.6 * px;
    for (let k = 0; k < 12; k++) og.drawImage(ink, Math.cos(k / 12 * TAU) * r, Math.sin(k / 12 * TAU) * r);
    og.drawImage(src, 0, 0);
    return out;
  }

  // x,y is the screen position of the feet; s is pixels per world unit
  function blit(ctx, kind, x, y, s, frame, white) {
    const sp = sprite(kind, frame, white);
    const k = s / 100 / sp.px;
    const w = sp.cv.width * k, h = sp.cv.height * k;
    ctx.drawImage(sp.cv, x - w / 2, y - h + 8 * sp.px * k, w, h);
  }
  function person(ctx, x, y, s, kind, phase, running) {
    ctx.fillStyle = "rgba(10,20,50,0.25)";
    const wide = kind === "brute" || kind === "boss" || kind === "elite" ? 0.38 : 0.25;
    ctx.beginPath(); ctx.ellipse(x, y, s * wide, s * wide * 0.3, 0, 0, TAU); ctx.fill();
    const frame = running ? ((Math.floor(phase / TAU * FRAMES) % FRAMES) + FRAMES) % FRAMES : -1;
    const bob = running ? Math.abs(Math.cos(phase)) * s * 0.035 : 0;
    blit(ctx, kind, x, y - bob, s, frame, false);
  }

  // ---------------------------------------------------------------- scenery
  const THEMES = [
    { name: "day",    sky: ["#54b4f2", "#d9f4ff"], sea: ["#4fc3dd", "#11709f"], sun: "#fff3a6", far: "#7fb6cf", near: "#5a9e8a", cloud: "#ffffff", road: ["#c8bfb0", "#bdb3a4"] },
    { name: "sunset", sky: ["#6a5acb", "#ffc07a"], sea: ["#e88a7a", "#4a3f86"], sun: "#ffdf6b", far: "#9a6a9e", near: "#6f4a7e", cloud: "#ffd9cc", road: ["#c9b0a4", "#bda298"] },
    { name: "night",  sky: ["#0d1440", "#3a4f96"], sea: ["#2c4a8a", "#0b1638"], sun: "#eef2ff", far: "#26356b", near: "#1a2652", cloud: "#6d7cb8", road: ["#8b90a8", "#82879e"], stars: true },
    { name: "dawn",   sky: ["#5fc9c0", "#ffe9c4"], sea: ["#62cdb8", "#136a78"], sun: "#fff0c0", far: "#82b5ae", near: "#4f8f80", cloud: "#fff4ea", road: ["#cbc3ae", "#c0b7a1"] },
  ];
  const theme = (ante) => THEMES[(Math.max(1, ante) - 1) % THEMES.length];

  function cloud(ctx, x, y, r, color) {
    ctx.fillStyle = color;
    ctx.beginPath();
    ctx.ellipse(x, y, r * 1.6, r * 0.55, 0, 0, TAU);
    ctx.arc(x - r * 0.55, y - r * 0.3, r * 0.6, 0, TAU);
    ctx.arc(x + r * 0.35, y - r * 0.45, r * 0.8, 0, TAU);
    ctx.fill();
  }

  // sky, sun, islands and sea never move, so they are painted once per theme and screen size
  let still = null, stillKey = "";
  function paintStill(th, W, H, HY, scale) {
    const cv = document.createElement("canvas");
    cv.width = Math.round((W + 40) * scale); cv.height = Math.round((H + 40) * scale);
    const ctx = cv.getContext("2d");
    ctx.scale(scale, scale); ctx.translate(20, 20);
    const sky = ctx.createLinearGradient(0, 0, 0, HY + 4);
    sky.addColorStop(0, th.sky[0]); sky.addColorStop(1, th.sky[1]);
    ctx.fillStyle = sky; ctx.fillRect(-20, -20, W + 40, HY + 30);
    const sx = W * 0.78, sy = HY * 0.56, sr = Math.min(30, W * 0.07);
    ctx.fillStyle = th.sun;
    ctx.globalAlpha = 0.25; ctx.beginPath(); ctx.arc(sx, sy, sr * 1.9, 0, TAU); ctx.fill();
    ctx.globalAlpha = 1; ctx.beginPath(); ctx.arc(sx, sy, sr, 0, TAU); ctx.fill();
    const halo = ctx.createRadialGradient(sx, sy, sr, sx, sy, sr * 5);
    halo.addColorStop(0, "rgba(255,240,200,0.35)"); halo.addColorStop(1, "rgba(255,240,200,0)");
    ctx.fillStyle = halo; ctx.fillRect(sx - sr * 5, sy - sr * 5, sr * 10, sr * 10);
    if (th.stars) {
      ctx.fillStyle = "rgba(150,165,215,0.55)";
      for (const [dx, dy, r] of [[-0.35, -0.2, 0.22], [0.28, 0.18, 0.3], [0.1, -0.45, 0.13]]) {
        ctx.beginPath(); ctx.arc(sx + dx * sr, sy + dy * sr, r * sr, 0, TAU); ctx.fill();
      }
    }
    // two layers of islands on the horizon
    for (const [color, height, step, off] of [[th.far, 34, 150, 20], [th.near, 22, 230, 120]]) {
      ctx.fillStyle = color;
      for (let cx = off - step; cx < W + step; cx += step) {
        const hh = height * (0.7 + 0.3 * Math.abs(Math.sin(cx * 0.7)));
        ctx.beginPath();
        ctx.moveTo(cx - 70, HY + 2);
        ctx.quadraticCurveTo(cx - 35, HY - hh * 0.5, cx - 14, HY - hh);
        ctx.quadraticCurveTo(cx + 4, HY - hh * 0.55, cx + 22, HY - hh * 0.75);
        ctx.quadraticCurveTo(cx + 44, HY - hh * 0.2, cx + 70, HY + 2);
        ctx.fill();
      }
    }
    const sea = ctx.createLinearGradient(0, HY, 0, H);
    sea.addColorStop(0, th.sea[0]); sea.addColorStop(1, th.sea[1]);
    ctx.fillStyle = sea; ctx.fillRect(-20, HY, W + 40, H - HY + 20);
    ctx.fillStyle = "rgba(255,255,255,0.16)";
    for (let k = 1; k < 9; k++) ctx.fillRect(-20, HY + k * k * 2.2, W + 40, 1);
    ctx.fillStyle = "rgba(255,255,255,0.5)"; ctx.fillRect(-20, HY, W + 40, 1.5);
    return cv;
  }

  function backdrop(e, th, W, H, HY, time, travelled) {
    const ctx = e.ctx;
    const scale = Math.min(2, window.devicePixelRatio || 1);
    const key = [th.name, W, H, scale].join("|");
    if (key !== stillKey) { still = paintStill(th, W, H, HY, scale); stillKey = key; }
    ctx.drawImage(still, -20, -20, W + 40, H + 40);
    if (th.stars) {
      ctx.fillStyle = "#fff";
      for (let k = 0; k < 60; k++) {
        ctx.globalAlpha = 0.35 + 0.35 * Math.sin(time * 2 + k);
        ctx.fillRect((k * 97.3) % W, (k * 53.7) % (HY * 0.6), 2, 2);
      }
    }
    // sunlight shimmering on the water
    const sx = W * 0.78;
    ctx.fillStyle = th.sun;
    for (let k = 0; k < 22; k++) {
      const y = HY + 4 + k * k * 0.9, wobble = Math.sin(time * 2.2 + k * 1.7);
      if (y > H) break;
      ctx.globalAlpha = 0.45 * (1 - k / 24) * (0.6 + 0.4 * wobble);
      const w = 8 + k * 2.4 + wobble * 5;
      ctx.fillRect(sx - w / 2 + Math.sin(k * 3.1 + time) * 6, y, w, Math.max(1.5, k * 0.18));
    }
    ctx.globalAlpha = 0.85;
    for (let k = 0; k < 5; k++) {
      const span = W + 160;
      const x = ((k * span / 5 + time * (4 + k)) % span) - 80;
      cloud(ctx, x, HY * (0.3 + 0.1 * ((k * 3) % 5)), 13 + (k % 3) * 6, th.cloud);
    }
    ctx.globalAlpha = 1;
    // wave crests roll toward the player
    ctx.strokeStyle = "#ffffff"; ctx.lineCap = "round";
    for (let k = 0; k < 56; k++) {
      const z = (((k * 6.1 - travelled * 0.9) % 60) + 60) % 60;
      const x = (k % 2 ? 1 : -1) * (e.hw + 1.4 + (k * 13 % 19) * 0.8) + Math.sin(time + k) * 0.3;
      const p = e.proj(x, -1.6, z);
      if (!p || p.y > H + 20) continue;
      const r = p.s * 0.45;
      ctx.globalAlpha = 0.18 + 0.14 * Math.sin(time * 2.4 + k);
      ctx.lineWidth = Math.max(1, p.s * 0.06);
      ctx.beginPath(); ctx.moveTo(p.x - r, p.y); ctx.quadraticCurveTo(p.x, p.y - r * 0.35, p.x + r, p.y); ctx.stroke();
    }
    ctx.globalAlpha = 1;
  }

  function quad(e, x0, x1, y, z0, z1, fill) {
    e.ctx.fillStyle = fill;
    e.poly([e.proj(x0, y, z0), e.proj(x1, y, z0), e.proj(x1, y, z1), e.proj(x0, y, z1)]);
  }
  function wall(e, x, y0, y1, z0, z1, fill) {
    e.ctx.fillStyle = fill;
    e.poly([e.proj(x, y0, z0), e.proj(x, y1, z0), e.proj(x, y1, z1), e.proj(x, y0, z1)]);
  }
  function seg(e, a, b, color, width) {
    if (!a || !b) return;
    const ctx = e.ctx;
    ctx.strokeStyle = color; ctx.lineWidth = width; ctx.lineCap = "round";
    ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y); ctx.stroke();
  }

  const NEAR = -3.4, DECK_END = 74;

  function bridge(e, th, travelled) {
    const HW = e.hw, edge = HW + 0.45;
    // stone piers under the deck, far ones first
    for (let z = 66 - (travelled % 12); z > NEAR; z -= 12) {
      for (const k of [-1, 1]) wall(e, k * (edge - 0.15), -4, -0.45, z, z + 1.2, "#6d6a78");
      const a = e.proj(-edge, -0.45, z), b = e.proj(edge, -4, z);
      if (a && b) { e.ctx.fillStyle = "#84808c"; e.ctx.fillRect(a.x, a.y, Math.max(1, a.s * 0.5), b.y - a.y); e.ctx.fillRect(e.proj(edge - 0.5, 0, z).x, a.y, Math.max(1, a.s * 0.5), b.y - a.y); }
    }
    for (const k of [-1, 1]) wall(e, k * edge, -0.6, 0, NEAR, DECK_END, "#8a6a58");
    quad(e, -edge, edge, 0, NEAR, DECK_END, "#e6dccb");
    quad(e, -HW, HW, 0, NEAR, DECK_END, th.road[0]);
    // alternating slabs give the sense of speed
    for (let z = -(travelled % 6); z < DECK_END; z += 6) quad(e, -HW, HW, 0, Math.max(NEAR, z), z + 3, th.road[1]);
    for (let z = -(travelled % 3); z < 46; z += 3) {
      seg(e, e.proj(-HW, 0, z), e.proj(HW, 0, z), "rgba(60,45,30,0.16)", 1);
      quad(e, -0.05, 0.05, 0.001, z + 0.6, z + 2, "rgba(255,255,255,0.55)");
    }
    // striped kerbs
    for (let z = -(travelled % 2); z < DECK_END; z += 2) {
      for (const k of [-1, 1]) quad(e, k * HW, k * (HW - 0.16), 0.002, z, z + 1, "#e05a4e");
    }
  }

  // one railing post on each side plus the rails back to the next post
  function railing(e, z) {
    const x = e.hw + 0.38, H = 0.55;
    for (const k of [-1, 1]) {
      const base = e.proj(k * x, 0, z), top = e.proj(k * x, H, z), next = e.proj(k * x, H, z + 3);
      if (!base || !top) continue;
      if (next) {
        seg(e, top, next, INK, Math.max(2, top.s * 0.11));
        seg(e, top, next, "#f3ead9", Math.max(1, top.s * 0.065));
        seg(e, e.proj(k * x, H * 0.5, z), e.proj(k * x, H * 0.5, z + 3), "#c9bca4", Math.max(1, top.s * 0.04));
      }
      seg(e, base, top, INK, Math.max(3, base.s * 0.17));
      seg(e, base, top, "#d9ceb8", Math.max(1.5, base.s * 0.11));
      e.ctx.fillStyle = "#ffd35a"; e.ctx.beginPath(); e.ctx.arc(top.x, top.y, Math.max(1.5, top.s * 0.09), 0, TAU); e.ctx.fill();
    }
  }

  // tall suspension towers with cables, standing just outside the deck
  function glow(ctx, x, y, r, color) {
    const g = ctx.createRadialGradient(x, y, 0, x, y, r);
    g.addColorStop(0, color); g.addColorStop(1, "rgba(255,200,90,0)");
    ctx.fillStyle = g; ctx.fillRect(x - r, y - r, r * 2, r * 2);
  }

  function tower(e, z, lit) {
    const x = e.hw + 0.95, H = 5.4, ctx = e.ctx;
    for (const k of [-1, 1]) {
      const b = e.proj(k * x, -2, z), t = e.proj(k * x, H, z);
      if (!b || !t) continue;
      for (const dir of [-1, 1]) {
        const mid = e.proj(k * x, 1.4, z + dir * 9), end = e.proj(k * x, 0.5, z + dir * 18);
        if (mid && end) {
          ctx.strokeStyle = "rgba(120,40,40,0.75)"; ctx.lineWidth = Math.max(1, t.s * 0.05);
          ctx.beginPath(); ctx.moveTo(t.x, t.y); ctx.quadraticCurveTo(mid.x, mid.y, end.x, end.y); ctx.stroke();
        }
      }
      const w = Math.max(3, b.s * 0.42);
      ctx.fillStyle = INK; ctx.fillRect(t.x - w / 2 - 1.5, t.y - 1.5, w + 3, b.y - t.y + 3);
      ctx.fillStyle = "#e2604c"; ctx.fillRect(t.x - w / 2, t.y, w, b.y - t.y);
      ctx.fillStyle = "#b8412f"; ctx.fillRect(t.x + (k < 0 ? 0 : -w / 2), t.y, w / 2, b.y - t.y);
      ctx.fillStyle = INK; ctx.fillRect(t.x - w * 0.75 - 1, t.y - w * 0.4 - 1, w * 1.5 + 2, w * 0.5 + 2);
      ctx.fillStyle = "#ffcf4a"; ctx.fillRect(t.x - w * 0.75, t.y - w * 0.4, w * 1.5, w * 0.5);
      // cross braces and a pennant
      for (let y = 0.6; y < H - 0.8; y += 1.3) {
        const p = e.proj(k * x, y, z);
        if (p) { ctx.fillStyle = "#ff8a6e"; ctx.fillRect(p.x - w * 0.6, p.y, w * 1.2, Math.max(1, p.s * 0.1)); }
      }
      const lamp = e.proj(k * (x - 0.32), 2.1, z);
      if (lamp) {
        if (lit) glow(ctx, lamp.x, lamp.y, Math.max(6, lamp.s * 0.9), "rgba(255,214,120,0.75)");
        ctx.fillStyle = INK; ctx.beginPath(); ctx.arc(lamp.x, lamp.y, Math.max(2, lamp.s * 0.15), 0, TAU); ctx.fill();
        ctx.fillStyle = "#ffe9a0"; ctx.beginPath(); ctx.arc(lamp.x, lamp.y, Math.max(1.2, lamp.s * 0.1), 0, TAU); ctx.fill();
      }
    }
  }

  // ---------------------------------------------------------------- props
  const GATE_STYLE = {
    add:  { a: "#35b6ff", b: "#1569d8", text: "#0b3f86" },
    mult: { a: "#5ff0a2", b: "#0d9c62", text: "#075236" },
    bad:  { a: "#ff6d6d", b: "#c81f36", text: "#7d0a1c" },
    trade: { a: "#d08bff", b: "#7a2fc0", text: "#43106e" },
    none: { a: "#c3c9d4", b: "#7c8495", text: "#3b414e" },
  };

  function gate(e, x0, x1, z, o) {
    const ctx = e.ctx, st = GATE_STYLE[o.style], H = 1.65;
    const i0 = x0 + 0.08, i1 = x1 - 0.08;
    quad(e, i0, i1, 0.003, z - 0.35, z + 0.35, st.a + "66");
    const bl = e.proj(i0, 0, z), br = e.proj(i1, 0, z), tl = e.proj(i0, H, z), tr = e.proj(i1, H, z);
    if (!bl || !br || !tl || !tr) return;
    const w = br.x - bl.x, h = bl.y - tl.y;
    ctx.save();
    ctx.globalAlpha = o.used ? 0.2 : 1;
    const fill = ctx.createLinearGradient(0, tl.y, 0, bl.y);
    fill.addColorStop(0, st.a + "e0"); fill.addColorStop(1, st.b + (o.flash > 0 ? "f0" : "80"));
    ctx.fillStyle = fill; ctx.fillRect(tl.x, tl.y, w, h);
    ctx.save();
    ctx.beginPath(); ctx.rect(tl.x, tl.y, w, h); ctx.clip();
    ctx.fillStyle = "rgba(255,255,255,0.16)";
    const stripe = Math.max(6, w * 0.16);
    for (let x = tl.x - h + ((o.time * stripe * 1.2) % (stripe * 2.5)) - stripe * 2.5; x < tr.x; x += stripe * 2.5) {
      ctx.beginPath(); ctx.moveTo(x, bl.y); ctx.lineTo(x + h, tl.y); ctx.lineTo(x + h + stripe, tl.y); ctx.lineTo(x + stripe, bl.y); ctx.fill();
    }
    ctx.restore();
    ctx.strokeStyle = o.flash > 0 ? "#ffffff" : st.b; ctx.lineWidth = Math.max(1.5, bl.s * 0.05);
    ctx.strokeRect(tl.x, tl.y, w, h);
    for (const [b, t] of [[bl, tl], [br, tr]]) {
      seg(e, b, t, INK, Math.max(3, b.s * 0.16));
      seg(e, b, t, "#f4f6fb", Math.max(1.5, b.s * 0.1));
      ctx.fillStyle = INK; ctx.beginPath(); ctx.arc(t.x, t.y, Math.max(2.5, t.s * 0.13), 0, TAU); ctx.fill();
      ctx.fillStyle = st.a; ctx.beginPath(); ctx.arc(t.x, t.y, Math.max(1.5, t.s * 0.09), 0, TAU); ctx.fill();
    }
    if (!o.used) {
      const cx = (tl.x + tr.x) / 2, size = Math.max(12, bl.s * (o.flash > 0 ? 0.92 : 0.82));
      const cy = bl.y - h * (o.sub ? 0.7 : 0.52);
      e.label(o.text, cx, cy, size, "#fff", st.text);
      if (o.sub && size > 16) e.label(o.sub, cx, cy + size * 0.78, size * 0.6, "#fff6a8", st.text);
    }
    ctx.restore();
  }

  // spiked steel barricade with a hazard board
  function barrier(e, o) {
    const ctx = e.ctx, x0 = o.x - o.w * 0.85, x1 = o.x + o.w * 0.85;
    const bl = e.proj(x0, 0, o.z), tr = e.proj(x1, 1.15, o.z);
    if (!bl || !tr) return;
    const w = tr.x - bl.x, h = bl.y - tr.y, lw = Math.max(1.5, bl.s * 0.05);
    ctx.fillStyle = "rgba(10,20,50,0.25)";
    ctx.beginPath(); ctx.ellipse(bl.x + w / 2, bl.y, w * 0.6, bl.s * 0.16, 0, 0, TAU); ctx.fill();
    ctx.lineJoin = "round";
    ctx.strokeStyle = INK; ctx.lineWidth = lw;
    ctx.fillStyle = "#dfe6f2";
    for (let k = 0; k < 5; k++) {
      const x = bl.x + w * (k / 5);
      ctx.beginPath(); ctx.moveTo(x, tr.y + h * 0.1); ctx.lineTo(x + w * 0.1, tr.y - h * 0.3); ctx.lineTo(x + w * 0.2, tr.y + h * 0.1); ctx.closePath(); ctx.fill(); ctx.stroke();
    }
    ctx.fillStyle = o.flash > 0 ? "#fff4c2" : "#ffcb2f";
    ctx.fillRect(bl.x, tr.y, w, h);
    ctx.save();
    ctx.beginPath(); ctx.rect(bl.x, tr.y, w, h); ctx.clip();
    ctx.fillStyle = "#2a2d38";
    for (let x = bl.x - h; x < tr.x; x += w / 4) {
      ctx.beginPath(); ctx.moveTo(x, bl.y); ctx.lineTo(x + h, tr.y); ctx.lineTo(x + h + w / 8, tr.y); ctx.lineTo(x + w / 8, bl.y); ctx.fill();
    }
    ctx.restore();
    ctx.lineWidth = lw * 1.5; ctx.strokeRect(bl.x, tr.y, w, h);
    const size = Math.max(12, bl.s * 0.44);
    const cx = bl.x + w / 2, cy = bl.y - h * 0.5;
    ctx.fillStyle = INK; e.roundRect(cx - size * 1.1, cy - size * 0.65, size * 2.2, size * 1.3, size * 0.3); ctx.fill();
    e.label(String(Math.ceil(o.hp)), cx, cy, size, "#fff", INK);
  }

  function cage(e, c) {
    const ctx = e.ctx;
    const b = e.proj(c.x, 0, c.z), t = e.proj(c.x, 1.45, c.z);
    if (!b || !t) return;
    const w = b.s * 0.78;
    ctx.fillStyle = "rgba(10,20,50,0.25)"; ctx.beginPath(); ctx.ellipse(b.x, b.y, w * 1.15, b.s * 0.18, 0, 0, TAU); ctx.fill();
    ctx.fillStyle = "rgba(27,36,64,0.45)"; ctx.fillRect(b.x - w, t.y, w * 2, b.y - t.y);
    for (let k = -1; k <= 1; k++) blit(ctx, "soldier", b.x + k * b.s * 0.42, b.y - b.s * 0.04, b.s * 0.85, -1, false);
    for (let k = 0; k <= 5; k++) {
      const x = b.x - w + (2 * w * k) / 5;
      seg(e, { x, y: b.y }, { x, y: t.y }, INK, Math.max(3, b.s * 0.1));
      seg(e, { x, y: b.y }, { x, y: t.y }, c.flash > 0 ? "#fff" : "#ffc93c", Math.max(1.5, b.s * 0.055));
    }
    ctx.strokeStyle = INK; ctx.lineWidth = Math.max(1.5, b.s * 0.03);
    for (const y of [t.y, b.y - b.s * 0.12]) {
      ctx.fillStyle = "#d99a1c"; ctx.fillRect(b.x - w * 1.08, y, w * 2.16, b.s * 0.14); ctx.strokeRect(b.x - w * 1.08, y, w * 2.16, b.s * 0.14);
    }
    const size = Math.max(12, t.s * 0.4);
    e.label("+" + c.reward, b.x, t.y - size * 1.7, size * 1.15, "#ffe58a", "#5a4300");
    e.label(String(Math.ceil(c.hp)), b.x, t.y - size * 0.55, size * 0.85, "#fff", INK);
  }

  // ---------------------------------------------------------------- effects
  function burst(e, f, p) {
    if (f.t < 0) return;   // a delayed blast that has not gone off yet
    const ctx = e.ctx, k = Math.min(1, f.t / 0.4), R = p.s * f.r;
    const ease = 1 - (1 - k) * (1 - k);
    ctx.globalAlpha = Math.max(0, 1 - k);
    ctx.strokeStyle = f.slam ? "#ff5a5a" : "#fff3c4"; ctx.lineWidth = Math.max(2, p.s * 0.12 * (1 - k));
    ctx.beginPath(); ctx.ellipse(p.x, p.y, R * (0.3 + ease), R * 0.36 * (0.3 + ease), 0, 0, TAU); ctx.stroke();
    for (let i = 0; i < 9; i++) {
      const a = i / 9 * TAU + f.z, d = R * (0.2 + ease * (0.55 + 0.3 * (i % 3) / 2));
      ctx.fillStyle = f.slam ? (i % 2 ? "#8f1822" : "#ff5a5a") : ["#ffdf5a", "#ff9a2f", "#ff5a3c"][i % 3];
      ctx.beginPath(); ctx.arc(p.x + Math.cos(a) * d, p.y + Math.sin(a) * d * 0.45 - R * 0.5 * Math.sin(Math.PI * k), p.s * 0.17 * (1 - k * 0.7), 0, TAU); ctx.fill();
    }
    if (k < 0.3) {
      ctx.globalAlpha = 1 - k / 0.3;
      ctx.fillStyle = "#fff"; ctx.beginPath(); ctx.arc(p.x, p.y - R * 0.2, R * 0.45, 0, TAU); ctx.fill();
    }
    ctx.globalAlpha = 1;
  }

  return { theme, backdrop, bridge, railing, tower, gate, barrier, cage, burst, person, blit, glow, seg };
})();
