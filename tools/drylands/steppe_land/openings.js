// What stands on a whole steppe and opens into it (docs/plans/whole-steppes.md, step 1), on the land steppe.js made: the kopjes as they are
// spaced today, wide dark mouths in some hero kopjes' feet, a big cave by the river with a sinkhole over it, Neon's caverns, the rocks.
(function (r, m) { if (typeof module === 'object') module.exports = m(require('../highland/highland.js'), require('../highland/caves.js'), require('../kopje_layout.js'), require('./steppe.js')); else r.Openings = m(r.Highland, r.Caves, r.KopjeLayout, r.Steppe); })(this, (H, Caves, K, Steppe) => {
  const {hash, noise, sm, WAYS} = H, SOIL = 'SH_SOIL', SHARE = .65, CAVERNS = 3, SINK = 8;

  /** A grotto in a kopje's foot: an egg with squared sides sunk in from its face, as worldgen/kopje/Grotto makes it but with a wider mouth. way: the side it opens to. */
  function grotto(g, sh, seed, way) {
    const at = (x, y, z) => x < -g.rx || x >= g.rx || z < -g.rz || z >= g.rz || y >= g.wY ? 0 : y < 0 ? sh.SH_FULL : g.shape[g.idx(x, y, z)], [ox, oz] = WAYS[way], ix = -ox, iz = -oz, lx = -iz, lz = ix, half = Math.max(g.rx, g.rz); let best = null;
    for (const high of [5.4, 4.6]) for (const len of [13, 11, 9]) for (const wide of [4.6, 3.8, 3.1]) for (let s = -7; s <= 7; s++) {
      let face = null; for (let u = -half; u < half; u++) { const x = s * lx + u * ix, z = s * lz + u * iz; if (at(x, 0, z) === sh.SH_FULL && at(x, 1, z) === sh.SH_FULL) { face = (x + .5) * ix + (z + .5) * iz; break; } } if (face === null) continue;
      const a = len / 2, mid = face - 1.5 + a, across = s + .5 * (lx + lz), cut = new Map(); let bad = false;
      for (let x = -g.rx; x < g.rx && !bad; x++) for (let z = -g.rz; z < g.rz && !bad; z++) { const u = (x + .5) * ix + (z + .5) * iz - mid, v = (x + .5) * lx + (z + .5) * lz - across; if (Math.abs(u) > a + 1 || Math.abs(v) > wide + 1) continue;
        for (let y = 0; y < g.wY; y++) { const q = 1 + .24 * (noise(x * .45 + y * .31, z * .45 - y * .23, seed + 505) - .5); if (Math.abs(u / a) ** 2.4 + Math.abs(v / wide) ** 2.4 + ((y + .5) / high) ** 2.4 > q) break; const was = at(x, y, z); if (was === sh.SH_SOIL || was === sh.SH_WATER || at(x, y + 1, z) === sh.SH_WATER) { bad = true; break; } if (was) cut.set(x + ',' + y + ',' + z, [x, y, z, u]); } }
      if (bad) continue;
      let roofed = 0, leaks = 0, mouth = 0, deep = 0; const open = (x, y, z) => cut.has(x + ',' + y + ',' + z) || !at(x, y, z);
      for (const [x, y, z, u] of cut.values()) { const out = u + mid - face; if (y === 0) { let r = false; for (let k = 1; k < g.wY; k++) if (!open(x, k, z)) { r = true; break; } if (r) { roofed++; deep = Math.max(deep, out); } } if (out > 1.5) for (const [p, r, q] of [[1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1], [0, 1, 0]]) if (!cut.has((x + p) + ',' + (y + r) + ',' + (z + q)) && !at(x + p, y + r, z + q)) leaks++; if (out <= 1 && y < 4) mouth++; }
      let seen = 0; const u0 = Math.round(face - .5 * (ix + iz)); for (let v = -6; v <= 6; v++) for (let y = 0; y < 5; y++) { let clear = true; for (let o = 2; o > -8 && clear; o--) clear = open((s + v) * lx + (u0 + o) * ix, y, (s + v) * lz + (u0 + o) * iz); if (clear) seen++; } // (what of it shows from the plain before it)
      if (roofed < 20 || deep < 5 || leaks > 10 || seen < 9) continue; const good = roofed + 4 * Math.min(deep, 10) + 3 * seen - 5 * leaks; if (!best || good > best.good) best = {good, cut, way, deep, mouth, seen, roofed, s, face, ix, iz, lx, lz, across, wide, len};
    }
    return best;
  }
  /** Fills a steppe: m from Steppe.make, grids: each kopje shape's grid, sh: Neon's shape codes, cavern(kind, seed): Neon's caverns. */
  function fill(m, grids, sh, cavern, B) {
    const {S, ground, water, away, x0, z0} = m, seed = m.seed, shapes = m.shapes = {}; for (const k in grids) shapes[k] = K.columns(grids[k]);
    // the kopjes, far apart as picked; one that would stand by the river moves aside
    const kopjes = m.kopjes = [], lost = []; let hopes = 0;
    const clear = (x, z, r) => { for (let a = 0; a < 12; a++) for (const q of [0, .55, 1]) { const X = Math.round(x + Math.cos(a * .5236) * r * q), Z = Math.round(z + Math.sin(a * .5236) * r * q); if (X < 4 || Z < 4 || X > S - 5 || Z > S - 5 || away[X * S + Z] < 12 || m.into(X, Z) < 6) return false; } return true; };
    for (const k of K.within(K.LAYOUTS['far apart'], seed, x0, z0, x0 + S, z0 + S, (x, z) => m.into(x - x0, z - z0) > 22)) {
      const r = shapes[k.shape].reach, X = k.x - x0, Z = k.z - z0; let set = null; hopes++;
      for (let i = 0; i < 60 && !set; i++) { const a = i * 2.4, d = i * .8, x = Math.round(X + d * Math.cos(a)), z = Math.round(Z + d * Math.sin(a)); if (clear(x, z, r + 14) && kopjes.every(q => Math.hypot(q.x - x, q.z - z) > (q.hero || k.hero ? 27 : 20))) set = {...k, x, z, r}; }
      if (set) kopjes.push(set); else lost.push(k);
    }
    const tops = Int16Array.from(ground), g = (x, z) => ground[x * S + z];
    for (const k of kopjes) {
      const cols = () => shapes[k.shape].tops.map(([bx, bz, t]) => { const [x, z] = K.placed(k, bx, bz); return [Math.floor(x) * S + Math.floor(z), t, bx, bz]; }); let y = 999; for (const [i] of cols()) y = Math.min(y, ground[i]); k.y = y; k.grid = grids[k.shape];
      const turned = ([a, b]) => { let p = k.mirror ? -a : a, q = b; for (let t = 0; t < k.turn; t++) [p, q] = [-q, p]; return [p, q]; };
      if (k.hero && hash(k.x + x0, k.z + z0, 501) < SHARE) { // its mouth, to a side one walks up to
        let best = null; for (let way = 0; way < 4; way++) { const t = grotto(k.grid, sh, 42, way); if (!t) continue; const [a, b] = turned(WAYS[way]), [cx, cz] = K.placed(k, t.lx * t.across + t.ix * t.face - .5, t.lz * t.across + t.iz * t.face - .5); let hi = 0, low = 0; for (let e = 2; e < 12; e++) for (let s = -4; s <= 4; s++) { const h = ground[Math.round(cx + a * e - b * s) * S + Math.round(cz + b * e + a * s)] - y; hi = Math.max(hi, h); low = Math.min(low, h); } t.good -= 9 * Math.max(0, hi - 1) + 4 * Math.max(0, -1 - low); t.out = [a, b]; t.at = [cx, cz]; if (!best || t.good > best.good) best = t; }
        if (best && best.good > 20) {
          const grid = {...k.grid, shape: Uint8Array.from(k.grid.shape)}; for (const [x, h, z] of best.cut.values()) grid.shape[grid.idx(x, h, z)] = 0;
          k.grid = grid; k.mouth = best; const [a, b] = best.out;
          for (const [x, h, z] of best.cut.values()) if (h === 0) { const [X, Z] = K.placed(k, x, z); ground[Math.floor(X) * S + Math.floor(Z)] = y; } // its floor level with the plain before it
          for (let e = 0; e < 16; e++) for (let s = -9; s <= 9; s++) { const X = Math.round(best.at[0] + a * e - b * s), Z = Math.round(best.at[1] + b * e + a * s), i = X * S + Z; if (m.kind[i] === 1) continue; const most = y + Math.floor(Math.max(0, Math.max(e - 3, Math.abs(s) - 5)) * .6); if (ground[i] > most) ground[i] = most; if (e < 6 && Math.abs(s) < 6 && ground[i] < y) ground[i] = y; }
        }
      }
      for (const [i, t, bx, bz] of cols()) { let h = 0; for (let q = k.grid.wY - 1; q >= 0; q--) if (k.grid.shape[k.grid.idx(bx, q, bz)]) { h = q + 1; break; } if (h) tops[i] = Math.max(tops[i], y + h); }
    }
    // the ground round them a block at a time again
    const foot = new Uint8Array(S * S); for (const k of kopjes) for (const [bx, bz] of shapes[k.shape].tops) { const [x, z] = K.placed(k, bx, bz); foot[Math.floor(x) * S + Math.floor(z)] = 1; }
    for (const k of kopjes) { const R = Math.ceil(k.r) + 24; for (let more = true; more;) { more = false; for (let a = -R; a <= R; a++) for (let b = -R; b <= R; b++) { const i = (k.x + a) * S + k.z + b; if (foot[i] || water[i] || m.kind[i] && away[i] < 30) continue; let lo = 999; for (const [p, q] of WAYS) { const j = i + p * S + q; if (!foot[j] && !water[j] && !(m.kind[j] && away[j] < 30)) lo = Math.min(lo, ground[j]); } if (ground[i] > lo + 1) { ground[i] = lo + 1; more = true; } } } }
    const onKopje = (x, z, more = 3) => kopjes.some(k => Math.hypot(k.x - x, k.z - z) < k.r + more);
    /** Whether a kopje's rock fills a block: so one can walk in by a mouth. */
    const spot = new Map(); kopjes.forEach(k => { const R = Math.ceil(k.grid.rx * 1.5 + 2) >> 4; for (let a = -R - 1; a <= R + 1; a++) for (let b = -R - 1; b <= R + 1; b++) { const q = ((k.x >> 4) + a) + ',' + ((k.z >> 4) + b); spot.has(q) ? spot.get(q).push(k) : spot.set(q, [k]); } });
    m.rockAt = (x, y, z) => { for (const k of spot.get((x >> 4) + ',' + (z >> 4)) || []) { let p = x + .5 - k.x, q = z + .5 - k.z; for (let t = 0; t < k.turn; t++) [p, q] = [q, -p]; if (k.mirror) p = -p; const a = Math.floor(p), b = Math.floor(q), h = y - k.y, G = k.grid; if (a >= -G.rx && a < G.rx && b >= -G.rz && b < G.rz && h >= 0 && h < G.wY && G.shape[G.idx(a, h, b)]) return true; } return false; };
    // the river born at a kopje's foot, the falls, the big cave
    H.streams(m, kopjes.map(k => ({x: k.x, z: k.z, r: k.r}))); H.finish(m);
    m.best = 2; m.sink = SINK; const C = m.caves = Caves.make(m, (x, z) => onKopje(x, z));
    const rim = (x, z, r, high) => { for (let a = -r - 3; a <= r + 3; a++) for (let b = -r - 3; b <= r + 3; b++) { const X = Math.round(x) + a, Z = Math.round(z) + b, i = X * S + Z, d = Math.hypot(a, b) + (noise(X * .31, Z * .31, 307) - .5) * 1.6; if (d > r + .2 && d < r + 2.4 && hash(X, Z, 401) > .3 && C.slots[i] < 0) { ground[i] += d < r + 1.3 && hash(X, Z, 402) > .5 ? high : 1; m.kind[i] = 5; } } };
    for (const b of C.big) rim(b.sky[0], b.sky[1], SINK, 2);
    // Neon's caverns under the plain, each with its rimmed sinkhole
    m.caverns = []; m.made = new Map(); const kinds = ['SUN_CASCADE_SYSTEM', 'TWIN_SINKHOLE_CROSSING', 'GROTTO_DEEP_SANCTUARY'];
    const first = Math.floor(hash(x0, z0, 602) * 3), fits = [];
    for (let n = 0; n < 700; n++) { const x = 40 + Math.floor(hash(n, seed, 603) * (S - 80)), z = 40 + Math.floor(hash(n, seed, 604) * (S - 80)); if (m.into(x, z) < 45) continue; fits.push([x, z, n]); }
    for (let i = 0; i < fits.length && m.caverns.length < CAVERNS; i++) {
      const [cx, cz, n] = fits[i]; if (m.caverns.some(q => Math.hypot(q.x - cx, q.z - cz) < 170) || C.big.some(b => Math.hypot(b.x - cx, b.z - cz) < 110)) continue;
      const turn = Math.floor(hash(n, 1, 605) * 4), to = (x, z) => { let p = x - 23, q = z - 16; for (let t = 0; t < turn; t++) [p, q] = [-q, p]; return (cx + p) * S + cz + q; }; let lo = 999, hi = 0, bad = false;
      for (let x = 0; x < 46 && !bad; x += 3) for (let z = 0; z < 32; z += 3) { const i = to(x, z), X = i / S | 0, Z = i % S; if (away[i] < 20 || water[i] || C.slots[i] >= 0 || onKopje(X, Z, 6)) { bad = true; break; } lo = Math.min(lo, ground[i]); hi = Math.max(hi, ground[i]); } if (bad || hi - lo > 4) continue;
      const v = cavern(kinds[(first + m.caverns.length) % 3], 1 + (n * 37 + Math.abs(seed)) % 997), Y = lo - 18, at = (x, y, z) => v.grid[(y * 32 + z) * 46 + x], shell = (x, y, z) => v.carvedShell[(y * 32 + z) * 46 + x], made = {x: cx, z: cz, kind: v.archetype, Y, sky: []};
      for (let x = 0; x < 46; x++) for (let z = 0; z < 32; z++) { const i = to(x, z), X = i / S | 0, Z = i % S; let any = false; for (let y = 0; y < 18; y++) if (shell(x, y, z)) { any = true; break; } if (!any) continue;
        const open = shell(x, 17, z) && at(x, 17, z) === B.AIR; let rise = 0; while (rise < 2 && shell(x, 18 + rise, z) && [B.ANDESITE, B.DRIPSTONE].includes(at(x, 18 + rise, z))) rise++;
        if (open) { ground[i] = Math.min(ground[i], lo); made.sky.push([X, Z]); } else if (rise) { ground[i] = lo + rise; m.kind[i] = 5; } else ground[i] = Math.min(ground[i], lo + 2);
        for (let y = 1; y < 18; y++) if (shell(x, y, z)) { const b = at(x, y, z), air = b === B.WATER ? 2 : b === B.AIR || [B.KOPJE_BERRY_SHRUB, B.SEEP_CURTAIN_BODY, B.SEEP_CURTAIN_TIP, B.SEEP_CRESS, B.CAVE_ROOT_TOP, B.CAVE_ROOT_MID, B.CAVE_ROOT_TIP, B.GROTTO_FERN, B.GROTTO_MOSS, B.LICHEN_GOLD].includes(b) ? 1 : 0; if (air) C.put(X, Y + y, Z, air); if (b) m.made.set(i * 256 + Y + y, b); } }
      // the land round it let down or up to its rim a block at a time
      for (let pass = 0; pass < 6; pass++) for (let a = -34; a <= 34; a++) for (let b = -34; b <= 34; b++) { const i = (cx + a) * S + cz + b; if (water[i] || m.kind[i] || C.slots[i] >= 0) continue; let l = 999; for (const [p, q] of WAYS) { const k = i + p * S + q; if (m.kind[k] !== 5 && !water[k]) l = Math.min(l, ground[k]); } if (ground[i] > l + 1) ground[i] = l + 1; }
      const sx = made.sky.reduce((q, p) => q + p[0], 0) / made.sky.length, sz = made.sky.reduce((q, p) => q + p[1], 0) / made.sky.length; made.sink = made.sky.reduce((q, p) => Math.hypot(p[0] - sx, p[1] - sz) < Math.hypot(q[0] - sx, q[1] - sz) ? p : q); m.caverns.push(made);
    }
    for (let i = 0; i < S * S; i++) if (tops[i] < ground[i] || m.kind[i] === 5) tops[i] = Math.max(ground[i], onKopje(i / S | 0, i % S, 0) ? tops[i] : 0);
    const before = Int16Array.from(ground); m.knobs = Steppe.rocks(m, (x, z, r) => { if (onKopje(x, z, 8)) return false; for (let a = -r - 2; a <= r + 2; a++) for (let b = -r - 2; b <= r + 2; b++) { const i = (x + a) * S + z + b; if (away[i] < 5 || C.slots[i] >= 0 || m.kind[i] === 5) return false; } return true; });
    for (let i = 0; i < S * S; i++) if (ground[i] !== before[i] || tops[i] < ground[i]) tops[i] = Math.max(tops[i], ground[i]); else if (tops[i] === before[i]) tops[i] = ground[i];
    for (const i of C.cols) { const x = i / S | 0, z = i % S; if (!C.get(x, ground[i] - 1, z)) continue; let y = ground[i]; while (C.get(x, y - 1, z) && y > C.LOW + 1) y--; tops[i] = y; }
    for (let i = 0; i < S * S; i++) if (!onKopje(i / S | 0, i % S, 3) && C.slots[i] < 0) tops[i] = ground[i];
    C.shine(); m.tops = tops; m.hopes = hopes; m.lost = lost; return m;
  }
  return {fill, grotto};
});
