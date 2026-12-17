// The highland's one sculpting rule (docs/plans/highland.md), shared by the page and the measuring. In the game each part
// must come out the same whichever chunk is made first, so nothing here looks further than a few hundred blocks.
//  land : 70 + how much steppe lies round a spot (a soft disc 576 in radius), standing in broken ledges on the way up
//  river: Minecraft's own river line; it holds level, drops BIG at a granite ledge, then SMALL steps down its gorge
//  after it: the streams born at kopjes (streams), and the caves (caves.js)
(function (r, m) { if (typeof module === 'object') module.exports = m(); else r.Highland = m(); })(this, () => {
  const clamp = (v, a, b) => v < a ? a : v > b ? b : v, sm = (a, b, x) => { const t = clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); };
  const hash = (x, y, s) => { let n = Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(s | 0, 1442695041); n = Math.imul(n ^ (n >>> 13), 1274126177); return ((n ^ (n >>> 16)) >>> 0) / 4294967295; };
  const noise = (x, z, s) => { const i = Math.floor(x), j = Math.floor(z), f = x - i, g = z - j, u = f * f * (3 - 2 * f), v = g * g * (3 - 2 * g); const a = hash(i, j, s), b = hash(i + 1, j, s), c = hash(i, j + 1, s), d = hash(i + 1, j + 1, s); return (a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v; };
  const fbm = (x, z, s) => noise(x, z, s) * .55 + noise(x * 2.03, z * 2.03, s + 1) * .3 + noise(x * 4.1, z * 4.1, s + 2) * .15;
  const DEF = {up: 32, big: 10, small: 2, width: 11, between: 1};
  const G = 4, STEP = 2; // the climate is worked out every 4 blocks and drawn smooth between; a river is a point every 2 blocks
  const DISC = 576, HALF = .45, TYPICAL = .70; // the rise: the disc, how soon a steppe counts as big, a typical big steppe's share (lift.js)
  const LAKE = 44; // the biggest lake, from its middle
  const WAYS = [[1, 0], [-1, 0], [0, 1], [0, -1]];
  function cubic(a, n, x, y) { // Catmull-Rom
    const i = Math.floor(x), j = Math.floor(y), fx = x - i, fy = y - j, w = t => [(-t + 2 * t * t - t * t * t) / 2, (2 - 5 * t * t + 3 * t * t * t) / 2, (t + 4 * t * t - 3 * t * t * t) / 2, (t * t * t - t * t) / 2], wx = w(fx), wy = w(fy); let s = 0;
    for (let p = 0; p < 4; p++) for (let q = 0; q < 4; q++) s += wx[p] * wy[q] * a[clamp(i + p - 1, 0, n - 1) * n + clamp(j + q - 1, 0, n - 1)];
    return s;
  }
  /** How far inside the rocky steppe a climate lies (over 0 in it), as worldgen/Drylands cuts it. */
  const inside = (c, h, t) => Math.min((c - .40) * .8, .02 - h, -Math.min(t - .30, h + .24), -Math.min(-.32 - h, t - .09, .56 - t), t - .05, .6 - t);
  /** The rise as a share of a typical big steppe's, on the wide 32 block grid (d.wide: {n, at, c, h, t}, at: its cells before the corner, 20 or more). */
  function risen(d) {
    const {n, at, c, h, t} = d.wide, r = DISC / 32, m = n - 2 * at + 4, s = new Float32Array(n * n), out = new Float32Array(m * m), ring = []; let sum = 0;
    for (let k = 0; k < n * n; k++) s[k] = sm(0, 1, .5 + inside(c[k], h[k], t[k]) / .06);
    for (let a = -r; a <= r; a++) for (let b = -r; b <= r; b++) { const q = (a * a + b * b) / r / r; if (q < 1) { ring.push([a * n + b, (1 - q) ** 2]); sum += (1 - q) ** 2; } }
    for (let i = 0; i < m; i++) for (let j = 0; j < m; j++) { const k = (i + at - 2) * n + j + at - 2; let v = 0; for (const [o, w] of ring) v += s[k + o] * w; out[i * m + j] = (1 - Math.exp(-v / sum / HALF)) / TYPICAL; }
    return {n: m, v: out};
  }
  /** The river's level over 70 where the land along its middle stands `l` up: the sawtooth that makes ledges and gorges. */
  function level(l, o) {
    if (l < 0) return 2 * Math.ceil(l / 2);
    const t = o.big + 2 * o.small, k = Math.floor(l / t), r = l - k * t;
    return k * t + 2 * Math.min(o.small, Math.floor(r / (t / (o.small + 1))));
  }
  /** The land of the way up: long benches and broken granite ledges about 3 high, with easy ramps where a ledge gives out. */
  function ledges(x, z, l, o) {
    if (!o.between || l < 2 || l > o.up * 1.2) return l;
    const p = 6, v = l + (noise(x * .13, z * .13, 141) - .5) * 1.3 + (noise(x * .03, z * .03, 142) - .5) * 4, k = Math.floor(v / p), f = v / p - k, there = sm(.40, .56, noise(x * .021, z * .021, 143)) * sm(2, 6, l) * sm(1.2, 1, l / o.up) * (o.between === 2 ? 1 : .9);
    return l + there * (3 * (f > .5 ? 1 - f : -f));
  }
  /** The lines where the river noise crosses zero, as points every STEP blocks. */
  function lines(w, M) {
    const pts = new Map(), next = new Map(), key = (i, j, way) => (i * M + j) * 2 + way, cross = (i, j, way) => {
      const a = w[i * M + j], b = w[(i + (way ? 0 : 1)) * M + j + (way ? 1 : 0)]; if (a > 0 === b > 0) return -1;
      const k = key(i, j, way); if (!pts.has(k)) { const t = a / (a - b); pts.set(k, [(i - 1 + (way ? 0 : t)) * G, (j - 1 + (way ? t : 0)) * G]); } return k;
    }, join = (a, b) => { for (const [p, q] of [[a, b], [b, a]]) { if (!next.has(p)) next.set(p, []); next.get(p).push(q); } };
    for (let i = 0; i < M - 1; i++) for (let j = 0; j < M - 1; j++) {
      const e = [cross(i, j, 0), cross(i + 1, j, 1), cross(i, j + 1, 0), cross(i, j, 1)].filter(k => k >= 0);
      if (e.length === 2) join(e[0], e[1]); else if (e.length === 4) { const mid = w[i * M + j] + w[(i + 1) * M + j] + w[i * M + j + 1] + w[(i + 1) * M + j + 1] > 0 === w[i * M + j] > 0; if (mid) { join(e[0], e[1]); join(e[2], e[3]); } else { join(e[0], e[3]); join(e[1], e[2]); } }
    }
    const seen = new Set(), out = [], walk = (from, closed) => {
      const raw = []; let k = from, was = -1; while (k !== undefined && !seen.has(k)) { seen.add(k); raw.push(pts.get(k)); const to = next.get(k).find(q => q !== was && !seen.has(q)); was = k; k = to; }
      if (closed) raw.push(raw[0]); const p = [raw[0]]; let left = STEP;
      for (let q = 1; q < raw.length; q++) { let [ax, az] = raw[q - 1]; const [bx, bz] = raw[q]; let d = Math.hypot(bx - ax, bz - az); while (d >= left) { const f = left / d; ax += (bx - ax) * f; az += (bz - az) * f; p.push([ax, az]); d -= left; left = STEP; } left -= d; }
      out.push({p, closed});
    };
    for (const [k, n] of next) if (n.length === 1 && !seen.has(k)) walk(k, false); for (const k of next.keys()) if (!seen.has(k)) walk(k, true);
    return out;
  }
  /** One river's levels from the land along it: short bumps and dips taken out, so its falls stand apart and all run down. */
  function levels(l, o) {
    const n = l.length, v = Int16Array.from(l, x => level(x, o)), runs = () => { const r = []; for (let i = 0; i < n;) { let j = i; while (j < n && v[j] === v[i]) j++; r.push([i, j]); i = j; } return r; };
    for (let pass = 0; pass < 40; pass++) {
      let done = true; const r = runs();
      for (let k = 1; k < r.length - 1 && done; k++) {
        const [a, b] = r[k], len = (b - a) * STEP, p = v[a - 1], q = v[b], here = v[a];
        if (here > p && here > q && len < 90) { v.fill(Math.max(p, q), a, b); done = false; } // a short hump
        else if (here < p && here < q && len < 40) { const g = Math.ceil((40 - len) / STEP / 2); v.fill(here, Math.max(0, a - g), Math.min(n, b + g)); done = false; } // a short dip made a pool
        else if ((here > p) !== (here > q) && Math.abs(p - q) <= o.big + 3 * o.small && len < (Math.abs(p - q) > 4 ? 22 : 14)) { v.fill(Math.min(p, q), a, b); done = false; } // two falls on each other's heels made one
      }
      if (done) break;
    }
    return v;
  }
  /** The lake that stands where a river would run in a ring: in the ring's roomiest place, as big as it has room for; null where the land is low and dry. */
  function pond(p, at, f) {
    const x0 = Math.min(...p.map(q => q[0])), x1 = Math.max(...p.map(q => q[0])), z0 = Math.min(...p.map(q => q[1])), z1 = Math.max(...p.map(q => q[1])), n = p.length, step = Math.max(2, (x1 - x0 + z1 - z0) / 40); if (n * STEP < 60) return null; let room = 0, X = 0, Z = 0;
    for (let x = x0; x <= x1; x += step) for (let z = z0; z <= z1; z += step) {
      let is = false, d = 1e9; for (let i = 0, j = n - 1; i < n; j = i++) { const [ax, az] = p[i], [bx, bz] = p[j]; if (az > z !== bz > z && x < (bx - ax) * (z - az) / (bz - az) + ax) is = !is; d = Math.min(d, (ax - x) ** 2 + (az - z) ** 2); }
      if (is && d > room) { room = d; X = x; Z = z; }
    }
    const half = clamp(Math.sqrt(room) * .8, 9, LAKE); let lo = 1e9; for (let a = 0; a < 24; a++) for (let r = 6; r <= half * 1.25 + 4; r += 6) lo = Math.min(lo, at(f.L, X + Math.cos(a * .2618) * r, Z + Math.sin(a * .2618) * r));
    return lo > 4 || at(f.h, X, Z) > 0 ? {p: [[X, Z]], l: [lo], v: [Math.floor(lo) - 1], half: [half], lake: true} : null;
  }
  /** How far a lake reaches from its middle on the side (dx, dz): bays and points, never a plain round. */
  const shore = (r, dx, dz) => { const d = Math.hypot(dx, dz) || 1, [x, z] = r.p[0]; return r.half[0] * (.72 + .62 * noise(dx / d * 1.5 + x * .37 + 9, dz / d * 1.5 + z * .37 + 9, 63)); };
  function make(d, opt) { // d: {n, cell, c, h, t, w, wide}; the land is (n-5)*cell across
    const o = {...DEF, ...opt}, CELL = d.cell, S = (d.n - 5) * CELL, M = S / G + 3, f = {}, rise = risen(d), T = o.big + 2 * o.small; for (const k of ['c', 'h', 'w', 'L', 'steppe']) f[k] = new Float32Array(M * M);
    for (let i = 0; i < M; i++) for (let j = 0; j < M; j++) {
      const x = 2 + (i - 1) * G / CELL, y = 2 + (j - 1) * G / CELL, k = i * M + j, h = cubic(d.h, d.n, x, y); f.h[k] = h; f.c[k] = cubic(d.c, d.n, x, y); f.w[k] = cubic(d.w, d.n, x, y); f.steppe[k] = inside(f.c[k], h, cubic(d.t, d.n, x, y));
      f.L[k] = o.up * cubic(rise.v, rise.n, 2 + (i - 1) * G / 32, 2 + (j - 1) * G / 32) - 7 * sm(-.15, .30, h); // and the wet land's own lie, down to its rivers at 63
    }
    const at = (a, x, z) => { const u = clamp(x / G + 1, 0, M - 1.001), v = clamp(z / G + 1, 0, M - 1.001), i = u | 0, j = v | 0, p = u - i, q = v - j, k = i * M + j; return (a[k] * (1 - p) + a[k + M] * p) * (1 - q) + (a[k + 1] * (1 - p) + a[k + M + 1] * p) * q; };

    // the rivers: where each runs, how high each stretch stands, how wide
    const rivers = [], edge = ([x, z]) => x < 6 || z < 6 || x > S - 6 || z > S - 6;
    for (const line of lines(f.w, M)) {
      const p = line.p, n = p.length, raw = p.map(([x, z]) => at(f.L, x, z)), l = raw.map((_, i) => { let s = 0, w = 0; for (let k = -14; k <= 14; k++) { const q = line.closed ? (i + k + n) % n : clamp(i + k, 0, n - 1), g = 15 - Math.abs(k); s += raw[q] * g; w += g; } return s / w; });
      if (line.closed) { const lake = pond(p, at, f); if (lake) rivers.push(lake); continue; } // a river never runs in a ring: a highland lake in its middle
      const run = raw.map((_, i) => l[i] > 2.6 || at(f.h, ...p[i]) > .0); // it runs on the highland and on the wet land; on the dry plain between it ends
      for (const [was, most] of [[false, 40], [true, 100]]) for (let i = 0; i < n;) { let j = i; while (j < n && run[j] === run[i]) j++; if (run[i] === was && j - i < most && i > 0 && j < n) run.fill(!was, i, j); i = j; }
      for (let i = 0; i < n;) {
        let j = i; while (j < n && run[j] === run[i]) j++; if (!run[i]) { i = j; continue; }
        const q = p.slice(i, j), m = q.length, part = l.slice(i, j), v = levels(part, o), half = [], ends = [!edge(q[0]) && !(line.closed && m === n), !edge(q[m - 1]) && !(line.closed && m === n)], near = new Float32Array(m);
        if (m < 60 && (ends[0] || ends[1])) { i = j; continue; }
        for (let k = 1; k < m; k++) if (Math.abs(v[k] - v[k - 1]) >= Math.max(4, o.big - 1)) { const down = v[k] < v[k - 1] ? 1 : -1; for (let a = 0; a < 14; a++) { const b = (down > 0 ? k : k - 1) + down * a; if (b >= 0 && b < m) near[b] = Math.max(near[b], sm(14, 3, a)); } }
        const body = [], oasis = []; for (let k = 0; k < m; k++) {
          const slope = Math.abs(part[Math.min(m - 1, k + 20)] - part[Math.max(0, k - 20)]) / (STEP * 40), [x, z] = q[k], last = Math.min(ends[0] ? k : 999, ends[1] ? m - 1 - k : 999) * STEP;
          oasis[k] = sm(44, 12, last); body[k] = o.width / 2 + (noise(x * .05, z * .05, 61) - .5) * 2.4 + 8 * sm(.020, .004, slope) * sm(1, 5, part[k]) + near[k] * o.big * .55 + oasis[k] * 11;
        }
        for (let k = 0; k < m; k++) { let s = 0, w = 0; for (let a = -4; a <= 4; a++) if (k + a >= 0 && k + a < m) { s += body[k + a]; w++; } half[k] = s / w; }
        rivers.push({p: q, l: part, v, half, near, oasis, ends}); i = j;
      }
    }
    // every column's nearest point of a river
    const far = new Float32Array(S * S).fill(1e9), who = new Int32Array(S * S).fill(-1), all = []; let id = 0;
    for (const r of rivers) { r.from = id; for (let k = 0; k < r.p.length; k++, id++) { all.push(r); const [px, pz] = r.p[k], R = r.lake ? r.half[k] + 60 : 64; for (let x = Math.max(0, Math.ceil(px - R)); x < Math.min(S, px + R); x++) for (let z = Math.max(0, Math.ceil(pz - R)); z < Math.min(S, pz + R); z++) { const q = r.lake ? Math.max(0, Math.hypot(x - px, z - pz) - shore(r, x - px, z - pz) + 6) ** 2 : (x - px) ** 2 + (z - pz) ** 2, i = x * S + z; if (q < far[i]) { far[i] = q; who[i] = id; } } } }
    const ground = new Int16Array(S * S), water = new Int16Array(S * S), away = new Float32Array(S * S).fill(999), foam = new Uint8Array(S * S), kind = new Uint8Array(S * S);
    for (let x = 0; x < S; x++) for (let z = 0; z < S; z++) {
      const i = x * S + z, L = at(f.L, x, z), swell = (fbm(x * .012, z * .012, 29) - .5) * 4.4 + (noise(x * .035, z * .035, 43) - .5) * 1.5, land = 70 + ledges(x, z, L, o);
      if (who[i] < 0) { ground[i] = Math.round(land + swell); continue; }
      const r = all[who[i]], k = who[i] - r.from, n = r.p.length, a = r.lake ? Math.hypot(x - r.p[0][0], z - r.p[0][1]) : Math.sqrt(far[i]), half = (r.lake ? shore(r, x - r.p[0][0], z - r.p[0][1]) : r.half[k]) + (noise(x * .23, z * .23, 62) - .5) * 1.2, e = a - half, up = Math.sign(r.l[Math.min(n - 1, k + 8)] - r.l[Math.max(0, k - 8)]) || 1;
      const bow = 1.6 * (1 - Math.min(1, (a / half) ** 2)) + (noise(x * .5, z * .5, 71) - .5) * 1.4, v = r.v[clamp(Math.round(k - up * bow), 0, n - 1)], W = 69 + (e < 0 ? v : r.v[k]); away[i] = e;
      if (e < 0) {
        const pool = r.near ? r.near[k] : 0, rock = noise(x * .21, z * .21, 83); water[i] = W; ground[i] = W - Math.max(1, Math.round((2 + pool * 3 + (r.lake ? 3 * sm(4, 20, -e) : 0)) * Math.min(1, -e / 2.2 + .35))); kind[i] = 1;
        if (pool < .05 && !r.lake && rock > .83 && a > half * .25) { ground[i] = W + (rock > .9 ? 1 : 0); water[i] = 0; kind[i] = 2; }
        continue;
      }
      // the gorge: a ledge to walk by the water, then walls in benches, steeper the deeper it is
      const top = land + swell * sm(6, 34, e), depth = top - (W + 1), apron = 1.6 + 2.2 * noise(x * .08, z * .08, 91); let y;
      if (depth > 1.2) { const out = Math.max(0, e - apron), bench = 4 + 2 * noise(x * .02, z * .02, 97), run = 2.4 + 2.6 * noise(x * .045, z * .045, 99) + (3 - Math.min(3, depth / 4)), s = out / run, stair = Math.floor(s) + Math.min(1, (s % 1) * 4); y = W + 1 + Math.min(depth, stair * bench * (depth > 5 ? 1 : .5)); }
      else y = W + 1 + (top - W - 1) * sm(1.5, 16, e);
      if (e < 1.35) y = Math.min(y, W); // the water's edge is level with it, so anyone can wade out and drink
      ground[i] = Math.round(y); kind[i] = e < 5 || (depth > 1.2 && y < top - .6) ? 3 : 0;
    }
    // where two arms of a river lie side by side at different heights, rock stands between them
    const rib = []; for (let x = 2; x < S - 2; x++) for (let z = 2; z < S - 2; z++) { const i = x * S + z; if (!water[i]) continue; let hi = 0; for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) { const k = i + a * S + b; if (water[k] && Math.abs(water[k] - water[i]) > 1 && (all[who[k]] !== all[who[i]] || Math.abs(who[k] - who[i]) > 24)) hi = Math.max(hi, water[k], water[i]); } if (hi) rib.push(i, hi + 1 + (hash(x, z, 92) > .6 ? 1 : 0)); }
    for (let q = 0; q < rib.length; q += 2) { ground[rib[q]] = rib[q + 1]; water[rib[q]] = 0; kind[rib[q]] = 3; away[rib[q]] = 1; }
    const world = {S, o, ground, water, away, foam, kind, falls: [], rivers, at, f, T, who, all}; mend(world); return world;
  }
  /** No stray puddles, and no water without a bank: what the game's checks will ask of it too. */
  function mend(w) {
    const {S, ground, water, away, kind} = w, seen = new Uint8Array(S * S);
    for (let i = 0; i < S * S; i++) { if (!water[i] || seen[i]) continue; const st = [i], all = []; seen[i] = 1; let rim = false; while (st.length) { const k = st.pop(), x = k / S | 0, z = k % S; all.push(k); for (const [a, b] of WAYS) { const X = x + a, Z = z + b, q = X * S + Z; if (X < 0 || Z < 0 || X >= S || Z >= S) { rim = true; continue; } if (water[q] && !seen[q]) { seen[q] = 1; st.push(q); } } } if (all.length < 90 && !rim) for (const k of all) { ground[k] = water[k]; water[k] = 0; kind[k] = 3; away[k] = 1; } }
    for (let x = 1; x < S - 1; x++) for (let z = 1; z < S - 1; z++) { const i = x * S + z; if (water[i]) continue; let hi = 0; for (const [a, b] of WAYS) hi = Math.max(hi, water[(x + a) * S + z + b]); if (ground[i] < hi) ground[i] = hi; }
  }
  /** A stream one deep from (x, z) to wherever it first meets water, always down; false (and nothing done) if the land stands in its way. */
  function stream(w, x, z, X, Z, r, seed, top = 999, spring = 0) {
    const {S, ground, water, away, kind} = w, n = Math.ceil(Math.hypot(X - x, Z - z)), nx = -(Z - z) / n, nz = (X - x) / n, way = []; let y = top;
    for (let k = 0; k <= n + 12; k++) {
      const t = k / n, bend = (noise(k * .06, seed, 301) - .5) * 14 * Math.min(1, t * 4, Math.max(0, 1 - t) * 4), px = x + (X - x) * t + nx * bend, pz = z + (Z - z) * t + nz * bend, i = Math.round(px) * S + Math.round(pz); if (px < 4 || pz < 4 || px > S - 5 || pz > S - 5) return false;
      const R = k < 5 ? r + spring * (1 - k / 6) : r; let lo = 999; for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) if (Math.hypot(a, b) <= R + .6) lo = Math.min(lo, ground[i + a * S + b]);
      if (water[i]) { way.end = water[i]; break; } if (k > n + 11) return false; y = Math.min(y, lo); if (ground[i] - y > 3) return false; way.push([px, pz, y, R]);
    }
    if (way.length < 3) return false;
    for (const [px, pz, py, R] of way) for (let a = -5; a <= 5; a++) for (let b = -5; b <= 5; b++) { const q = Math.round(px) + a, t = Math.round(pz) + b, i = q * S + t, far = Math.hypot(q - px, t - pz); if (far > R + 1.3 || q < 1 || t < 1 || q > S - 2 || t > S - 2 || !water[i] && ground[i] - py > 4) continue; if (far <= R) { if (water[i] && w.away[i] < 0 && kind[i] === 1) { if (w.streams[i]) water[i] = Math.min(water[i], py); else continue; } else { water[i] = py; w.streams[i] = 1; } ground[i] = water[i] - 1; kind[i] = 1; away[i] = Math.min(away[i], -.5); } else if (!water[i]) { ground[i] = Math.max(ground[i], py); away[i] = Math.min(away[i], .5); if (kind[i] !== 1) kind[i] = 3; } }
    mendEdges(w, way); return way;
  }
  function mendEdges(w, way) { const {S, ground, water} = w; for (const [px, pz] of way) for (let a = -6; a <= 6; a++) for (let b = -6; b <= 6; b++) { const x = Math.round(px) + a, z = Math.round(pz) + b, i = x * S + z; if (x < 2 || z < 2 || x > S - 3 || z > S - 3 || water[i]) continue; let hi = 0; for (const [p, q] of WAYS) { const k = (x + p) * S + z + q; if (w.streams[k]) hi = Math.max(hi, water[k]); } if (ground[i] < hi) ground[i] = hi; } }
  /** The rivers born at a kopje: from a spring pool at its foot to the river's highest reach. kopjes: [{x, z, r}]. */
  function streams(w, kopjes) {
    w.streams = new Uint8Array(w.S * w.S); w.springs = []; const used = new Set();
    for (const r of w.rivers) {
      if (r.lake) continue; const n = r.p.length, crests = [];
      for (let i = 0; i < n;) { let j = i; while (j < n && r.v[j] === r.v[i]) j++; if (r.v[i] > 4 && (i === 0 || r.v[i - 1] < r.v[i]) && (j === n || r.v[j] < r.v[i])) crests.push([i, j]); i = j; }
      for (const [i, j] of crests) {
        const list = []; for (const k of kopjes) for (let q = i; q < j; q += 4) { const [x, z] = r.p[q], d = Math.hypot(k.x - x, k.z - z); if (d - k.r > 12 && d - k.r < 130) list.push([d, k, x, z]); } list.sort((a, b) => a[0] - b[0]);
        for (const [d, k, x, z] of list) { if (used.has(k)) continue; const f = (k.r + 5) / d, sx = k.x + (x - k.x) * f, sz = k.z + (z - k.z) * f; if (kopjes.some(o => o !== k && Math.hypot(o.x - sx, o.z - sz) < o.r + 6)) continue; const way = stream(w, sx, sz, x, z, 1.2, k.x * 7 + k.z, 999, 2.6); if (way) { used.add(k); w.springs.push({x: sx, z: sz, kopje: k, way}); break; } }
      }
    }
  }
  /** Last of all: where water stands over lower water, the falls' faces, and the foam at their feet. */
  function finish(w) {
    const {S, water, foam, falls} = w;
    for (let x = 1; x < S - 1; x++) for (let z = 1; z < S - 1; z++) { const i = x * S + z; if (!water[i]) continue;
      for (const [a, b] of WAYS) { const X = x + a, Z = z + b, low = water[X * S + Z]; if (!low || low >= water[i]) continue; const drop = water[i] - low, R = Math.min(9, 2 + drop * .7) | 0; falls.push([x, z, a, b, water[i], low]);
        for (let p = -R; p <= R; p++) for (let q = -R; q <= R; q++) { const n = Math.hypot(p, q), k = (X + p) * S + Z + q; if (n <= R && X + p >= 0 && X + p < S && Z + q >= 0 && Z + q < S && water[k] === low) foam[k] = Math.max(foam[k], 255 * (1 - n / (R + 1))); } } }
  }
  return {make, streams, stream, finish, level, inside, sm, noise, fbm, hash, clamp, DEF, WAYS, STEP};
});
