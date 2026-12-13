// Bridge Blitz icons: small hand-drawn SVG badges used in place of emoji.
window.BBIcons = (() => {
  "use strict";
  const I = "#1b2440";
  const p = (d, fill, w) => `<path d="${d}" fill="${fill}" stroke="${I}" stroke-width="${w == null ? 2.4 : w}" stroke-linejoin="round" stroke-linecap="round"/>`;
  const c = (x, y, r, fill, w) => `<circle cx="${x}" cy="${y}" r="${r}" fill="${fill}" stroke="${I}" stroke-width="${w == null ? 2.4 : w}"/>`;
  const line = (d, color, w) => `<path d="${d}" fill="none" stroke="${I}" stroke-width="${w + 3.6}" stroke-linecap="round"/><path d="${d}" fill="none" stroke="${color}" stroke-width="${w}" stroke-linecap="round"/>`;
  const bullet = (x, y) => p(`M${x} ${y + 16}V${y + 6}Q${x} ${y} ${x + 4} ${y - 2}Q${x + 8} ${y} ${x + 8} ${y + 6}V${y + 16}Z`, "#ffd24a");
  const person = (x, y, col) => c(x, y, 5.5, "#ffd2ac") + p(`M${x - 8} ${y + 18}Q${x - 8} ${y + 7} ${x} ${y + 7}Q${x + 8} ${y + 7} ${x + 8} ${y + 18}Z`, col) + p(`M${x - 7} ${y - 1}Q${x} ${y - 11} ${x + 7} ${y - 1}Z`, col);
  const shield = (fill) => p("M20 4L34 9V20Q34 31 20 37Q6 31 6 20V9Z", fill);
  const star = (x, y, r, fill) => {
    let d = "";
    for (let i = 0; i < 10; i++) { const a = i / 10 * 6.2832 - 1.5708, q = i % 2 ? r * 0.45 : r; d += (i ? "L" : "M") + (x + Math.cos(a) * q).toFixed(1) + " " + (y + Math.sin(a) * q).toFixed(1); }
    return p(d + "Z", fill);
  };
  const G = {
    rapid: p("M23 3L8 23H18L15 37L32 15H22Z", "#ffe14d"),
    heavy: bullet(9, 14) + p("M20 34V16Q20 8 27 5Q34 8 34 16V34Z", "#ffb43a") + p("M20 27H34", "none"),
    reinf: person(13, 15, "#4aa3ff") + person(27, 18, "#2f8cff"),
    tuner: c(20, 20, 16, "#fff") + c(20, 20, 10, "#ff5a5a") + c(20, 20, 4, "#fff"),
    bounty: p("M14 10L11 4H29L26 10", "#c99a5a") + p("M14 10H26Q37 22 34 31Q32 37 20 37Q8 37 6 31Q3 22 14 10Z", "#d8aa66") + c(20, 24, 7, "#ffd24a"),
    plate: p("M5 8H35V32H5Z", "#9aa6bd") + p("M5 20H35M20 8V20M13 20V32M27 20V32", "none"),
    double: bullet(9, 12) + bullet(23, 12) + p("M6 34H34", "none", 3),
    shield: shield("#5ab4ff") + star(20, 19, 8, "#fff"),
    multi: p("M9 5L20 15L31 5L36 11L26 20L36 29L31 35L20 25L9 35L4 29L14 20L4 11Z", "#4fe39a"),
    pierce: line("M7 33L29 11", "#d9b77a", 3.5) + p("M22 5L36 4L35 18Z", "#dfe6f2") + p("M5 27L13 27L9 35ZM13 35L13 28", "#ff6b6b"),
    crit: star(20, 21, 18, "#ff9a2f") + star(20, 21, 8, "#fff3a6"),
    medic: p("M5 11H35V35H5Z", "#fff") + p("M14 11V6H26V11", "none") + p("M17 16H23V20H28V26H23V31H17V26H12V20H17Z", "#e8413c"),
    recruit: person(15, 15, "#4fd18a") + p("M29 6V20M22 13H36", "none", 4),
    exec: line("M31 6L13 27", "#e9edf5", 6) + line("M8 24L18 33", "#ffc933", 4) + line("M11 30L6 35", "#8a5a36", 4),
    rockets: p("M24 4Q37 3 36 16L22 30L10 18Z", "#eef3fb") + c(27, 13, 4, "#4aa3ff") + p("M10 18L5 27L15 26ZM22 30L13 35L14 25Z", "#e8413c") + p("M10 30L4 36", "none", 3),
    wind: p("M20 36Q3 25 4 14Q6 5 13 5Q18 5 20 11Q22 5 27 5Q34 5 36 14Q37 25 20 36Z", "#ff6f9a") + p("M9 13Q11 9 15 10", "none"),
    clone: p("M15 4H25V14L34 32Q35 37 29 37H11Q5 37 6 32L15 14Z", "#e8f6ff") + p("M11 24H29L34 33Q34 36 29 36H11Q6 36 6 33Z", "#6dff9a", 1.6) + c(18, 29, 2, "#fff", 1.4) + p("M12 4H28", "none", 3),
    overclock: p("M20 3Q33 14 32 25Q31 37 20 37Q9 37 8 25Q8 17 14 12Q14 19 18 20Q16 11 20 3Z", "#ff7a2a") + p("M20 36Q13 34 14 27Q15 23 20 18Q27 27 26 30Q25 36 20 36Z", "#ffd24a", 1.6),
    lucky: [[14, 14], [26, 14], [14, 26], [26, 26]].map(([x, y]) => c(x, y, 8, "#4fd16a")).join("") + c(20, 20, 3.5, "#c8ffd0") + p("M22 30Q23 36 28 37", "none", 3),
    vet: p("M11 3H19L22 17H14ZM29 3H21L18 17H26Z", "#e8413c") + c(20, 26, 11, "#ffc933") + star(20, 26, 7, "#fff3a6"),
    chest: p("M5 17Q5 7 20 7Q35 7 35 17Z", "#b8763c") + p("M5 17H35V34H5Z", "#9a5f2c") + p("M17 14H23V24H17Z", "#ffd24a"),
    reroll: line("M9 18Q11 9 20 9Q27 9 30 14", "#5ab4ff", 4) + p("M33 6L33 18L22 16Z", "#5ab4ff") + line("M31 23Q29 31 20 31Q13 31 10 26", "#5ab4ff", 4) + p("M7 34L7 22L18 24Z", "#5ab4ff"),
    scout: line("M8 32L27 13", "#c99a5a", 9) + line("M23 17L31 9", "#ffc933", 12) + c(32, 8, 5, "#9fe4ff"),
    armored: shield("#aab6cc") + p("M20 9V31M10 18H30", "none"),
    swarm: [[13, 12], [28, 15], [18, 28]].map(([x, y]) => c(x - 4, y - 3, 4, "#dff4ff", 1.6) + c(x + 4, y - 3, 4, "#dff4ff", 1.6) + c(x, y + 1, 5, "#e8413c")).join(""),
    fog: line("M7 13H29", "#e9edf5", 5) + line("M11 22H35", "#cfd8ea", 5) + line("M5 31H27", "#e9edf5", 5),
    rush: p("M5 8L19 20L5 32Z", "#ffe14d") + p("M20 8L36 20L20 32Z", "#ff9a2f"),
    narrow: p("M3 14L13 20L3 26ZM37 14L27 20L37 26Z", "#ffe14d") + line("M16 6V34", "#e9edf5", 3) + line("M24 6V34", "#e9edf5", 3),
    snipers: line("M12 4Q34 20 12 36", "#b5762f", 4) + p("M12 4V36", "none", 1.6) + line("M6 20H30", "#e9edf5", 2) + p("M28 14L37 20L28 26Z", "#dfe6f2"),
    toll: p("M4 12H36V23H4Z", "#ffcb2f") + p("M10 12L18 23M22 12L30 23", "none", 4) + p("M8 23V36M32 23V36", "none", 4),
    frenzy: c(20, 20, 16, "#ff6b5a") + p("M10 13L18 18M30 13L22 18", "none", 3) + c(15, 21, 2, I, 0) + c(25, 21, 2, I, 0) + p("M13 30Q20 23 27 30Z", "#fff", 1.8),
  };
  Object.assign(G, {
    goldrounds: bullet(8, 12) + c(27, 26, 10, "#ffd24a") + star(27, 26, 6, "#fff3a6"),
    loaded: p("M5 12L20 5L35 12V28L20 35L5 28Z", "#fff") + p("M5 12L20 19L35 12M20 19V35", "none") + c(20, 12, 2.4, "#e8413c", 0) + c(12, 23, 2.4, I, 0) + c(28, 23, 2.4, I, 0),
    grudge: p("M6 10L18 17M34 10L22 17", "none", 4) + c(20, 23, 13, "#ff6b5a") + c(15, 21, 2.2, I, 0) + c(25, 21, 2.2, I, 0) + p("M14 31Q20 25 26 31", "none", 3),
    static: shield("#5ab4ff") + p("M23 8L13 22H19L16 33L28 17H21Z", "#ffe14d"),
    scrapper: p("M4 24H36V34H4Z", "#ffcb2f") + p("M10 24L18 34M22 24L30 34", "none", 3.5) + line("M10 18L26 4", "#c99a5a", 4) + p("M22 3L36 15L30 21L18 9Z", "#aab6cc"),
    trophy: p("M11 5H29V16Q28 25 20 26Q12 25 11 16Z", "#ffd24a") + p("M11 9H5Q5 18 13 19M29 9H35Q35 18 27 19", "none") + p("M17 26H23V31H29V36H11V31H17Z", "#c99a2a"),
    adrenaline: p("M20 35Q3 24 5 13Q7 5 14 6Q18 6 20 11Q22 6 26 6Q33 5 35 13Q37 24 20 35Z", "#ff5a6a") + p("M22 9L13 22H19L17 31L28 17H21Z", "#fff"),
    shrapnel: star(20, 20, 18, "#ff9a2f") + c(20, 20, 7, "#59627a") + c(7, 32, 3, "#e9edf5", 1.8) + c(34, 8, 3, "#e9edf5", 1.8),
    cluster: [[12, 14], [27, 11], [22, 27]].map(([x, y]) => p(`M${x} ${y - 8}Q${x + 7} ${y - 3} ${x + 4} ${y + 6}H${x - 4}Q${x - 7} ${y - 3} ${x} ${y - 8}Z`, "#eef3fb") + p(`M${x - 3} ${y + 6}L${x} ${y + 12}L${x + 3} ${y + 6}Z`, "#ff7a2a", 1.6)).join(""),
    ab_grenade: c(19, 24, 12, "#4f8f4a") + p("M14 8H24V14H14Z", "#aab6cc") + p("M23 8Q33 8 32 20", "none", 3) + p("M10 22H28M19 13V35", "none", 1.6),
    ab_storm: bullet(4, 14) + bullet(16, 6) + bullet(28, 14) + p("M6 35H34", "none", 3),
    ab_works: line("M9 31L27 13", "#e9edf5", 6) + p("M24 5Q35 3 36 14L30 12L27 17L22 12Z", "#e9edf5") + c(9, 31, 4, "#ffc933"),
    ab_rally: c(20, 20, 17, "#fff") + p("M16 9H24V16H31V24H24V31H16V24H9V16H16Z", "#e8413c"),
    ab_strike: p("M4 9L22 7L34 3L32 10L22 14L20 22L15 15Z", "#aab6cc") + star(27, 30, 8, "#ff9a2f") + star(11, 31, 6, "#ffd24a"),
  });
  const svg = (id, cls) => `<svg class="ico ${cls || ""}" viewBox="0 0 40 40" aria-hidden="true">${G[id] || star(20, 21, 16, "#ffd24a")}</svg>`;
  return { svg, has: (id) => !!G[id] };
})();
