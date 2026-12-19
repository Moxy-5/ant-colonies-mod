// One whole rocky steppe's land (docs/plans/whole-steppes.md, step 1; offline only, nothing in the game yet): the one rule shared by the page
// "Walk one whole steppe" and the measuring (check.js). Where the steppes lie is ../highland/steppes.js; the cutting of the river ../highland/highland.js.
//  hill   : the land before the steppe leans up to it from 200 blocks out, hardly seen (the user, 2026-12-17: "seamless and barely noticeable"), about 9 high at the edge, then gently on to 32 at the top,
//           which lies where the river is born; level with the savanna's river or the sea at its foot
//  shelves: the climb comes in granite shelves three high, a block at a time; nothing of them outside
//  river  : one, born a third of the way in, always down, its falls inside; beyond the edge narrower, till it meets the savanna's
// Everything is in blocks of the world until make(), which gives one square of it counted from its own corner.
(function (r, m) { if (typeof module === 'object') module.exports = m(require('../highland/highland.js'), require('../highland/steppes.js')); else r.Steppe = m(r.Highland, r.Steppes); })(this, (H, P) => {
  const {sm, noise, fbm, hash, clamp, WAYS} = H, {outside} = P || {};
  const FOOT_UP = 12, LEAN = 200, BROW = 80, TOP = 32; // the first climb: so high, begun this far out in the land before the steppe and done this far inside it, one even swell with no bench at the edge; the top
  const FLAT_TOP = 45, BORN = [.15, .45];      // the top's flat middle, half across; how far along its way in the steppe the river is born: the spot between these farthest from the edge
  const FOOT = 24, CLIMB = 1 / 11;             // the climb away from the savanna's river or the sea: from this far off, no steeper than this
  const CELL = 16, WIDE = 1120;                // the hill is kept on a grid

  /** The savanna's own river valley at a spot: 0 plain, to -7 at the water's edge (63), to -12 in its bed; where it is dry there is none. */
  function valley(L, s, x, z) {
    const out = outside(s, x, z); if (out < 0) return 0;
    const c = L.soft(x, z, 'c'), h = L.soft(x, z, 'h'), t = L.soft(x, z, 't');
    if (c < -.17) return -12 * sm(-.15, -.22, c) * sm(0, 60, out); // (the sea, near enough)
    if (!(t > .03 && t < .62)) return 0;
    const a = Math.abs(L.w(x, z)), dry = 1 - sm(-.02, .12, h), w = a >= 1 / 3 ? a : a + dry * (1 / 3 - a), at = l => { const k = P.SLICE.findIndex(v => c < v), i = k < 0 ? 6 : k; return l[i]; };
    const river = at(P.RIVER), flood = at(P.FLOOD) * 1.25, v = w < river ? -7.6 - 4.4 * (1 - w / river) : -7.6 * sm(flood, river, w);
    return v * sm(0, 60, out);
  }
  /** One steppe, whole: {L, s, hill, up, river, top}. */
  function whole(L, s) {
    const p = s.river.p, along = []; let first = p.findIndex(q => outside(s, ...q) < -60); if (first < 0) first = 0;
    for (let k = first; k < p.length && outside(s, ...p[k]) < 0; k++) along.push(k);
    let born = along[0], deep = -1e9; for (let k = Math.floor(along.length * BORN[0]); k < along.length * BORN[1]; k++) { const e = -outside(s, ...p[along[k]]) - 60 * k / along.length; if (e > deep) { deep = e; born = along[k]; } }
    const top = p[born];
    // how far every spot lies from the savanna's water outside the steppe
    const n = 2 * WIDE / CELL + 1, d = new Float32Array(n * n).fill(1e9), v = new Float32Array(n * n), X = i => s.x - WIDE + i * CELL, Z = j => s.z - WIDE + j * CELL;
    for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) if (valley(L, s, X(i), Z(j)) < -6) d[i * n + j] = 0;
    for (const way of [1, -1]) for (let a = 0; a < n * n; a++) { const k = way > 0 ? a : n * n - 1 - a, i = k / n | 0, j = k % n; for (const [a, b, f] of [[-1, 0, 1], [0, -1, 1], [-1, -1, 1.414], [-1, 1, 1.414]]) { const I = i + a * way, J = j + b * way; if (I >= 0 && J >= 0 && I < n && J < n) d[k] = Math.min(d[k], d[I * n + J] + f * CELL); } }
    for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) {
      const x = X(i), z = Z(j), out = outside(s, x, z); let own;
      const foot = FOOT_UP * sm(LEAN, -BROW, out); if (out > 0) own = foot; else { const far = Math.max(0, Math.hypot(x - top[0], z - top[1]) - FLAT_TOP), t = -out / (-out + far); own = foot + (TOP - FOOT_UP) * (.6 * t + .4 * sm(0, 1, t)); }
      const most = Math.max(0, d[i * n + j] - FOOT) * CLIMB; v[i * n + j] = own * most / Math.pow(own ** 4 + most ** 4, .25) || 0;
    }
    for (let pass = 0; pass < 2; pass++) { const was = v.slice(); for (let i = 1; i < n - 1; i++) for (let j = 1; j < n - 1; j++) { let t = 0; for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) t += was[(i + a) * n + j + b] * (2 - Math.abs(a)) * (2 - Math.abs(b)); v[i * n + j] = t / 16; } }
    const hill = (x, z) => { const a = (x - s.x + WIDE) / CELL, b = (z - s.z + WIDE) / CELL; return a < 1 || b < 1 || a > n - 2 || b > n - 2 ? 0 : Math.max(0, H.cubic(v, n, a, b)); };
    const up = (x, z) => hill(x, z) + valley(L, s, x, z);
    // the river: from where it is born down to the savanna's, a point every 2 blocks, the land along it never rising again
    let way = p.slice(born); const last = way[way.length - 1], raw = [way[0]]; let left = H.STEP;
    if (s.river.met && valley(L, s, ...last) > -8) { // on to where the savanna's river is whole
      const dir = way[way.length - 2] || last; let x = last[0], z = last[1], hx = x - dir[0], hz = z - dir[1]; way = way.slice();
      for (let k = 0; k < 60 && valley(L, s, x, z) > -9; k++) { const gx = L.w(x + 6, z) - L.w(x - 6, z), gz = L.w(x, z + 6) - L.w(x, z - 6), g = Math.hypot(gx, gz) || 1e-9, f = -gz * hx + gx * hz < 0 ? -1 : 1; hx = -gz / g * 8 * f; hz = gx / g * 8 * f; x += hx; z += hz; const e = L.w(x, z) / (g / 12), m = clamp(e, -4, 4); x -= gx / g * m; z -= gz / g * m; way.push([x, z]); }
    }
    for (let q = 1; q < way.length; q++) { let [ax, az] = way[q - 1]; const [bx, bz] = way[q]; let e = Math.hypot(bx - ax, bz - az); while (e >= left) { const f = left / e; ax += (bx - ax) * f; az += (bz - az) * f; raw.push([ax, az]); e -= left; left = H.STEP; } left -= e; }
    const land = raw.map(q => up(...q)), low = []; let least = 1e9; for (const l of land) low.push(least = Math.min(least, l));
    for (let k = low.length - 2; k >= 0; k--) { const out = outside(s, ...raw[k]) > 0; if (low[k] < 4 || out) low[k] = Math.min(low[k], Math.max(low[k + 1], -7.5) + (out ? .12 : .2)); } // down into the savanna's valley by small steps, not one fall; and beyond the edge no faster than 1 in 17, so every great fall stands inside
    const o = {...H.DEF, up: TOP, sea: true, big: clamp(Math.floor(low[Math.min(14, low.length - 1)] / 2) - 4, 4, 11)}; // two great falls, so high that it is born level with its land
    const river = H.run(raw, low, [true, !s.river.met], o); river.land = land; river.key = [0, 0, 0];
    for (let k = 0; k < raw.length; k++) river.half[k] = Math.min(river.half[k], 9 - 4.5 * sm(0, 70, outside(s, ...raw[k]))) + (k < 22 ? 1.5 : 0);
    return {L, s, hill, up, river, top, o};
  }
  /** The climb in granite shelves three high, the steps on them a block at a time; l: the hill there, into: blocks inside the steppe. */
  function shelves(x, z, l, into) {
    if (into < 0) return l;
    const p = 3, v = l + (noise(x * .05, z * .05, 141) - .5) * 5 + (noise(x * .016, z * .016, 142) - .5) * 5, k = Math.floor(v / p), f = v / p - k, there = sm(.34, .50, noise(x * .019, z * .019, 143)) * sm(4, 34, into);
    const rim = 1.4 * sm(9, 15, into + (noise(x * .07, z * .07, 144) - .5) * 22) * sm(60, 25, into); // the first low shelf, at the edge
    return l + there * (k * p + p * sm(.76, 1, f) - v) + rim;
  }
  const G = 4;
  const lies = (f, M, S) => (a, x, z) => { const u = clamp(x / G + 1, 0, M - 1.001), v = clamp(z / G + 1, 0, M - 1.001), i = u | 0, j = v | 0, p = u - i, q = v - j, k = i * M + j; return (a[k] * (1 - p) + a[k + M] * p) * (1 - q) + (a[k + 1] * (1 - p) + a[k + M + 1] * p) * q; };
  /** What a page needs to make one square of the world, S across from (x0, z0), in plain numbers: the hill and the edge every 4 blocks, the land outside, the river. */
  function pack(w, x0, z0, S) {
    const {s, o} = w, M = S / G + 3, f = {L: new Int16Array(M * M), steppe: new Int16Array(M * M)}, n = S / 16 + 1, names = new Uint8Array(n * n);
    for (let i = 0; i < M; i++) for (let j = 0; j < M; j++) { const x = x0 + (i - 1) * G, z = z0 + (j - 1) * G; f.L[i * M + j] = Math.round(w.up(x, z) * 64); f.steppe[i * M + j] = Math.round(clamp(-outside(s, x, z), -4000, 4000) * 8); }
    for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) names[i * n + j] = P.name(w.L.at(x0 + i * 16, z0 + j * 16));
    const at = lies(f, M, S), into = (x, z) => at(f.steppe, x, z) / 8, river = {...w.river, p: w.river.p.map(([x, z]) => [x - x0, z - z0])};
    // rings of the river line inside the steppe stay lakes, clear of the river
    const ring = H.Rivers({o, w: (x, z) => w.L.w(x + x0, z + z0), L: (x, z) => at(f.L, x, z) / 64, wet: () => false, runs: (x, z) => into(x, z) > 40, in: (x, z) => x > 0 && z > 0 && x < S && z < S})(0, 0, S - 1, S - 1).filter(r => r.lake && into(...r.p[0]) > 70 && river.p.every(p => Math.hypot(p[0] - r.p[0][0], p[1] - r.p[0][1]) > r.half[0] * 1.4 + 40));
    const plain = JSON.parse(JSON.stringify([river, ...ring], (k, v) => ArrayBuffer.isView(v) ? [...v] : typeof v === 'number' ? Math.round(v * 100) / 100 : k === 'land' ? undefined : v));
    return {S, x0, z0, o, seed: s.seed ?? 41, L: f.L, steppe: f.steppe, names, rivers: plain};
  }
  /** That square, counted from its corner: the land with the river in it, the kopjes' places left to openings.js. */
  function make(d) {
    const {S, x0, z0, o, seed, rivers} = d, M = S / G + 3, f = {L: Float32Array.from(d.L, v => v / 64), steppe: Float32Array.from(d.steppe, v => v / 8)}, at = lies(f, M, S);
    const into = (x, z) => at(f.steppe, x, z), roll = (x, z) => H.swell(x + x0, z + z0) * .8;
    const lift = (x, z) => { const l = at(f.L, x, z), e = into(x, z); return 70 + (e < 0 ? l : shelves(x + x0, z + z0, l, e)); };
    const {ground, water, away, kind, who, all} = H.block(rivers, 0, 0, S, lift, roll);
    for (let i = 0; i < S * S; i++) if (!water[i] && !kind[i] && ground[i] < 62) { water[i] = 62; kind[i] = 1; } // the savanna's river
    // never more than a block at a time, wherever one walks outside the gorge
    for (let more = true; more;) { more = false; for (let x = 1; x < S - 1; x++) for (let z = 1; z < S - 1; z++) { const i = x * S + z; if (water[i] || kind[i] && away[i] < 30) continue; let lo = 999; for (const [a, b] of WAYS) { const k = i + a * S + b; if (!water[k] && !(kind[k] && away[k] < 30)) lo = Math.min(lo, ground[k]); } if (ground[i] > lo + 1) { ground[i] = lo + 1; more = true; } } }
    return {S, x0, z0, o, seed, names: d.names, ground, water, away, kind, who, all, rivers, at, f, into, lift, foam: new Uint8Array(S * S), falls: [],
      steppe: (x, z) => x >= 0 && z >= 0 && x < S && z < S && into(x, z) > 45, land: (x, z) => x < 0 || z < 0 || x >= S || z >= S ? 0 : lift(x, z) + roll(x, z)};
  }
  /** The big grey rocks standing out of the ground, a step or two high: more of them the higher one climbs. free(x, z): none where this says no. */
  function rocks(m, free) {
    const {S, ground, kind} = m, out = []; m.rock = new Uint8Array(S * S);
    for (let a = 0; a < S / 13; a++) for (let b = 0; b < S / 13; b++) {
      const A = a + Math.floor(m.x0 / 13), B = b + Math.floor(m.z0 / 13), x = Math.round(a * 13 + 2 + 9 * hash(A, B, 711)), z = Math.round(b * 13 + 2 + 9 * hash(A, B, 712)), e = m.into(x, z); if (e < 8 || x < 8 || z < 8 || x > S - 9 || z > S - 9) continue;
      const many = .22 + .5 * sm(6, 28, m.at(m.f.L, x, z)) * sm(.3, .7, noise((x + m.x0) * .02, (z + m.z0) * .02, 713) + .15); if (hash(A, B, 714) > many * sm(0, 60, e) || !free(x, z, 5)) continue;
      const wide = 1.8 + 2.4 * hash(A, B, 715), deep = 1.3 + 1.9 * hash(A, B, 716), tall = 1.2 + 1.9 * hash(A, B, 717), turn = hash(A, B, 718) * 3.1, y = ground[x * S + z], c = Math.cos(turn), n = Math.sin(turn), put = [];
      for (let p = -5; p <= 5; p++) for (let q = -5; q <= 5; q++) { const u = p * c + q * n, v = q * c - p * n, d = (u / wide) ** 2 + (v / deep) ** 2 + (hash(x + p, z + q, 719) - .5) * .35; if (d < 1) put.push([(x + p) * S + z + q, Math.floor(y + tall * (1 - d * .6))]); }
      for (const [i, h] of put) if (h >= ground[i]) { ground[i] = h; m.rock[i] = 1; kind[i] = 4; } out.push([x, z]);
    }
    return out;
  }
  return {whole, pack, make, rocks, shelves, valley, FOOT_UP, TOP, LEAN};
});
