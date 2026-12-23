// The night fight with the king baboon spider (tools/fight_tarantula.py): the land it happens on, and the player. Everything that moves is worked out in Python beforehand
// (tools/march_moments/_tarantula*.py), picture by picture; here it is only put on the film's stage (moving_house_stage.js), moved 8 blocks to the right, where the stage has its light.
'use strict';
const FIGHT = (() => {
  const X = 8, HOLE = D.site.hole, clip = (v, a, b) => Math.min(b, Math.max(a, v));
  function land() {
    const w = new World(), R = dice(2212), trail = [[X - 9, 3.2], [X - 5, 1.6], [X - 2.2, .7], [X, .1], [X + 2.2, -.2], [X + 5, .6], [X + 9, 1.2]];
    ground(w, -56, -60, 72, 60, (i, k) => rise(i, k, X, 13, 11));
    // the burrow: a round-cornered way down, lined with soil, a low wall of crumbs round it (whole pixels)
    const [hx, hz, r] = [px(X + HOLE[0]), px(HOLE[1]), px(HOLE[2])];
    w.cut(hx - r, -3, hz - r, hx + r, 9, hz + r);
    const c = r / 2; for (const [a, b] of [[-1, -1], [1, -1], [-1, 1], [1, 1]]) w.box(hx + a * r, -3, hz + b * r, hx + a * (r - c * .75), -.0625, hz + b * (r - c * .75), 'soil');
    w.box(hx - r - .25, -3, hz - r - .25, hx + r + .25, -2.5, hz + r + .25, 'soil');
    for (let i = 0; i < 40; i++) { const a = i / 40 * Math.PI * 2, q = r + .09 + R() * .10, s = .0625 * (1 + Math.floor(R() * 2)), x = px(hx + Math.cos(a) * q * 1.12), z = px(hz + Math.sin(a) * q * 1.12); if (Math.max(Math.abs(x - hx), Math.abs(z - hz)) < r) continue; w.box(x, -.0625, z, x + s, .0625 * (R() < .3 ? 1 : .5), z + s, 'soil', { ghost: true }); }
    for (const s of D.site.stones) w.box(X + s[0] - s[3] / 2, -.0625, s[2] - s[5] / 2, X + s[0] + s[3] / 2, s[4], s[2] + s[5] / 2, s[6] || 'stone', { grain: 'x' });
    for (const s of D.site.tufts) w.box(X + s[0] - .375, 0, s[1] - .375, X + s[0] + .375, s[2], s[1] + .375, 'tuft', { ghost: true, seed: Math.floor(R() * 999) });
    w.worn = { trail, half: .30, patches: [[X, 0, 1.25], [X + HOLE[0], HOLE[1], .8], [X + .8, .5, .8]] };
    wild(w, trail, X - 7, X + 7, 31, (x, z) => Math.hypot(x - X, z) < D.site.clear);
    return w;
  }
  let S = null;
  const q = h => { const a = -h * Math.PI / 360; return [0, Math.sin(a), 0, Math.cos(a)]; };
  /** One shot: D.shot = {seconds, actors: [{kind, clip, from, at: [[x, y, z, heading, size] or null]}], look: [{from, to, fov, light, fill, ...}]}, all with D.shot.fps pictures a second. */
  function open() { S = D.shot; STAGE.setWorld(land()); return 1; }
  const v3 = (u, a) => u.value.set(a[0], a[1], a[2]);
  function frame(i) {
    STAGE.begin(); STAGE.time(S.clock + i / S.fps);
    for (const a of S.actors) { const p = a.at[i - a.from]; if (!p) continue;
      STAGE.ant({ kind: a.kind, size: p[4], pos: [p[0] + X, p[1], p[2]], quat: q(p[3]), clip: a.clip, t: a.at.length > 1 ? (i - a.from) / (a.at.length - 1) : 0, bright: a.bright }); }
    STAGE.end(); const L = S.look[i], U = STAGE.U; STAGE.light(L.light, L.fill || 1);
    if (L.moon) { const m = L.moon, l = Math.hypot(...m); v3(U.moon, m.map(v => v / l)); }                                            // where the moon stands in the sky
    if (L.sun) { const m = L.sun, l = Math.hypot(...m); v3(U.sun, m.map(v => v / l)); }                                               // where its light comes from
    if (L.beam) U.sunCol.value.multiplyScalar(L.beam); if (L.expo) U.expo.value *= L.expo; if (L.haze !== undefined) U.haze.value = L.haze; else U.haze.value = .014; U.moonBig.value = L.moonsize || 1;                 // how many times as wide as the usual moon
    STAGE.look({ from: [L.from[0] + X, L.from[1], L.from[2]], to: [L.to[0] + X, L.to[1], L.to[2]], fov: L.fov, up: L.up });
  }
  return { open, frame };
})();
