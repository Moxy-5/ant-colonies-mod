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
    if (o.sea && l < 0) return l < -5 ? -7 : l < -3 ? -5 : -3; // (in the game: down through the lower land and level with the savanna's own rivers, and the sea, where it runs into them)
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
  /**
   * The rivers of a land, each traced whole from wherever it is first met, so any piece of land finds the same ones: the line where
   * the river noise crosses zero, followed both ways as long as a river runs there. world, in blocks of the world:
   * {w: the river noise, L: the land over 70, runs: whether a river runs here, wet: whether it goes on as the savanna's own, in: (the page) inside the map}
   */
  const RING = 1600, GAP = 80, SHORT = 200, TILE = 256;
  function Rivers(world) {
    const known = new Map(), tiles = new Map(), grid = new Map(), W = (i, j) => { const k = i + ',' + j; let v = grid.get(k); if (v === undefined) grid.set(k, v = world.w(i * G, j * G)); return v; };
    const cross = (i, j, way) => W(i, j) > 0 !== W(i + 1 - way, j + way) > 0, name = e => e.join(), less = (a, b) => a[0] - b[0] || a[1] - b[1] || a[2] - b[2];
    const spot = ([i, j, way]) => { const a = W(i, j), b = W(i + 1 - way, j + way), t = a / (a - b); return [(i + (way ? 0 : t)) * G, (j + (way ? t : 0)) * G]; };
    /** Out of cell (i, j), come into by the crossing e: the crossing it leaves by. */
    const through = (i, j, e) => {
      const c = [[i, j, 0], [i + 1, j, 1], [i, j + 1, 0], [i, j, 1]].filter(q => cross(...q)), at = c.findIndex(q => name(q) === name(e));
      if (c.length === 2) return c[1 - at];
      const mid = W(i, j) + W(i + 1, j) + W(i, j + 1) + W(i + 1, j + 1) > 0 === W(i, j) > 0; return c[mid ? at ^ 1 : 3 - at];
    };
    /** The line from a crossing, one way, till `stop` says so or it comes round: [crossings after the first, whether it came round]. */
    const follow = (from, side, stop) => {
      let e = from, [i, j, way] = e, cell = side ? [i, j] : way ? [i - 1, j] : [i, j - 1], was = spot(e); const out = [];
      for (;;) {
        e = through(...cell, e); if (name(e) === name(from)) return [out, true]; const p = spot(e), d = Math.hypot(p[0] - was[0], p[1] - was[1]); was = p;
        if (world.in && !world.in(...p) || stop(p, d)) return [out, false]; out.push(e);
        const [a, b, w] = e; cell = w ? [cell[0] === a ? a - 1 : a, b] : [a, cell[1] === b ? b - 1 : b];
      }
    };
    const even = (raw, closed) => { if (closed) raw.push(raw[0]); const p = [raw[0]]; let left = STEP; for (let q = 1; q < raw.length; q++) { let [ax, az] = raw[q - 1]; const [bx, bz] = raw[q]; let d = Math.hypot(bx - ax, bz - az); while (d >= left) { const f = left / d; ax += (bx - ax) * f; az += (bz - az) * f; p.push([ax, az]); d -= left; left = STEP; } left -= d; } return p; };
    /** The river (or the lake of a ring) the crossing e belongs to; null where none comes of it. */
    function trace(e) {
      let gone = 0; const ring = follow(e, 1, (p, d) => (gone += d) > RING), find = (river, list) => { for (const q of list) known.set(name(q), river); return river; };
      const turn = list => { let m = 0; list.forEach((q, i) => { if (less(q, list[m]) < 0) m = i; }); const r = [...list.slice(m), ...list.slice(0, m)]; if (less(r[1], r[r.length - 1]) > 0) r.push(...r.splice(1).reverse()); return r; };
      const lake = list => { const r = turn([e, ...list]), q = pond(even(r.map(spot), true), world); if (q) q.key = r[0]; return find(q, r); };
      if (ring[1]) return lake(ring[0]);
      const way = side => { let dry = 0, last = 0, n = 0, met = false; const [list, round] = follow(e, side, (p, d) => { const on = world.runs(...p); dry = on ? 0 : dry + d; if (dry > GAP) return true; n++; if (on || !met && world.wet(...p)) { last = n; met = !on; } return false; }); return round ? [list, true] : [list.slice(0, last), false]; };
      const on = way(1); if (on[1]) return lake(on[0]); const list = [...way(0)[0].reverse(), e, ...on[0]]; if (less(list[0], list[list.length - 1]) > 0) list.reverse();
      const p = even(list.map(spot)), n = p.length, raw = p.map(q => world.L(...q)); if (n * STEP < SHORT || Math.max(...raw) < 5) return find(null, list);
      const r = run(p, raw, [p[0], p[n - 1]].map(q => !world.wet(...q) && !(world.edge && world.edge(...q))), world.o); r.key = list[0]; return find(r, list);
    }
    /** The rivers whose line crosses one square of the land. */
    const tile = (a, b) => { const k = a + ',' + b; let r = tiles.get(k); if (r) return r; r = new Set(); const n = TILE / G;
      for (let i = a * n; i < a * n + n; i++) for (let j = b * n; j < b * n + n; j++) for (const way of [0, 1]) { if (!cross(i, j, way)) continue; const e = [i, j, way], q = spot(e); if (world.in && !world.in(...q) || !world.runs(...q)) continue; const id = name(e); if (!known.has(id)) trace(e); const river = known.get(id); if (river) r.add(river); }
      tiles.set(k, r); return r; };
    /** Every river and lake that may touch a box, in one order for all. */
    return (x0, z0, x1, z1) => { const all = new Set(); for (let a = Math.floor(x0 / TILE) - 1; a <= Math.floor(x1 / TILE) + 1; a++) for (let b = Math.floor(z0 / TILE) - 1; b <= Math.floor(z1 / TILE) + 1; b++) for (const r of tile(a, b)) all.add(r); return [...all].sort((p, q) => less(p.key, q.key)); };
  }
  /** One stretch of river: its level, its falls and how wide it is, from the land along it. ends: which of its ends die out in an oasis. */
  function run(p, raw, ends, o) {
    const m = p.length, l = raw.map((_, i) => { let s = 0, w = 0; for (let k = -14; k <= 14; k++) { const g = 15 - Math.abs(k); s += raw[clamp(i + k, 0, m - 1)] * g; w += g; } return s / w; }), v = levels(l, o), half = [], body = [], oasis = [], near = new Float64Array(m);
    for (let k = 1; k < m; k++) if (Math.abs(v[k] - v[k - 1]) >= Math.max(4, o.big - 1)) { const down = v[k] < v[k - 1] ? 1 : -1; for (let a = 0; a < 14; a++) { const b = (down > 0 ? k : k - 1) + down * a; if (b >= 0 && b < m) near[b] = Math.max(near[b], sm(14, 3, a)); } }
    for (let k = 0; k < m; k++) {
      const slope = Math.abs(l[Math.min(m - 1, k + 20)] - l[Math.max(0, k - 20)]) / (STEP * 40), [x, z] = p[k], last = Math.min(ends[0] ? k : 999, ends[1] ? m - 1 - k : 999) * STEP;
      oasis[k] = sm(44, 12, last); body[k] = o.width / 2 + (noise(x * .05, z * .05, 61) - .5) * 2.4 + 8 * sm(.020, .004, slope) * sm(1, 5, l[k]) + near[k] * o.big * .55 + oasis[k] * 11;
    }
    for (let k = 0; k < m; k++) { let s = 0, w = 0; for (let a = -4; a <= 4; a++) if (k + a >= 0 && k + a < m) { s += body[k + a]; w++; } half[k] = s / w; }
    return {p, l, v, half, near, oasis, ends};
  }
  const REACH = 64, SEE = 4, SEA = 62; // how far from its middle a river shapes the land; how far round a column its banks look
  /** The gentle roll of the land, in blocks. */
  const swell = (x, z) => (fbm(x * .012, z * .012, 29) - .5) * 4.4 + (noise(x * .035, z * .035, 43) - .5) * 1.5;
  /**
   * One square of the land with its rivers cut into it, from the square's corner, the same whatever square a column is worked out in. land: its
   * height before that, without the roll. Out: ground (its top block), water (its top block, 0: none), away (how far outside the water's edge),
   * kind (1 water, 2 a rock in it, 3 bank and gorge, 0 as it was), who (the river's point nearest, -1: none within reach) into all.
   */
  function block(rivers, x0, z0, side, land, roll) {
    const N = side + 2 * SEE, X0 = x0 - SEE, Z0 = z0 - SEE, far = new Float64Array(N * N).fill(1e9), near = new Int32Array(N * N).fill(-1), all = []; let id = 0;
    for (const r of rivers) { r.from = id; for (let k = 0; k < r.p.length; k++, id++) { all.push(r); const [px, pz] = r.p[k], R = r.lake ? r.half[k] + 60 : REACH; for (let x = Math.max(0, Math.ceil(px - R - X0)); x < Math.min(N, px + R - X0); x++) for (let z = Math.max(0, Math.ceil(pz - R - Z0)); z < Math.min(N, pz + R - Z0); z++) { const dx = x + X0 - px, dz = z + Z0 - pz, q = r.lake ? Math.max(0, Math.hypot(dx, dz) - shore(r, dx, dz) + 6) ** 2 : dx * dx + dz * dz, i = x * N + z; if (q < far[i]) { far[i] = q; near[i] = id; } } } }
    const g = new Int16Array(N * N), w = new Int16Array(N * N), e0 = new Float32Array(N * N).fill(999), kd = new Uint8Array(N * N);
    for (let i = 0; i < N * N; i++) column((i / N | 0) + X0, i % N + Z0, i);
    function column(x, z, i) {
      const high = land(x, z), sw = roll(x, z); if (near[i] < 0) { g[i] = Math.round(high + sw); return; }
      const r = all[near[i]], k = near[i] - r.from, n = r.p.length, a = r.lake ? Math.hypot(x - r.p[0][0], z - r.p[0][1]) : Math.sqrt(far[i]), half = (r.lake ? shore(r, x - r.p[0][0], z - r.p[0][1]) : r.half[k]) + (noise(x * .23, z * .23, 62) - .5) * 1.2, e = a - half, up = Math.sign(r.l[Math.min(n - 1, k + 8)] - r.l[Math.max(0, k - 8)]) || 1;
      const bow = 1.6 * (1 - Math.min(1, (a / half) ** 2)) + (noise(x * .5, z * .5, 71) - .5) * 1.4, v = r.v[clamp(Math.round(k - up * bow), 0, n - 1)], W = 69 + (e < 0 ? v : r.v[k]); e0[i] = e;
      if (e < 0) {
        const pool = r.near ? r.near[k] : 0, rock = noise(x * .21, z * .21, 83); w[i] = W; g[i] = W - Math.max(1, Math.round((2 + pool * 3 + (r.lake ? 3 * sm(4, 20, -e) : 0)) * Math.min(1, -e / 2.2 + .35))); kd[i] = 1;
        if (pool < .05 && !r.lake && rock > .83 && a > half * .25) { g[i] = W + (rock > .9 ? 1 : 0); w[i] = 0; kd[i] = 2; }
        return;
      }
      // the gorge: a ledge to walk by the water, then walls in benches, steeper the deeper it is
      const top = high + sw * sm(6, 34, e), depth = top - (W + 1), apron = 1.6 + 2.2 * noise(x * .08, z * .08, 91); let y;
      if (depth > 1.2) { const out = Math.max(0, e - apron), bench = 4 + 2 * noise(x * .02, z * .02, 97), run = 2.4 + 2.6 * noise(x * .045, z * .045, 99) + (3 - Math.min(3, depth / 4)), s = out / run, stair = Math.floor(s) + Math.min(1, (s % 1) * 4); y = W + 1 + Math.min(depth, stair * bench * (depth > 5 ? 1 : .5)); }
      else y = W + 1 + (top - W - 1) * sm(1.5, 16, e);
      if (e < 1.35) y = Math.min(y, W); // the water's edge is level with it, so anyone can wade out and drink
      if (W <= SEA) { g[i] = Math.min(Math.round(y), Math.round(high + sw)); return; } // (by the savanna's own river its own banks stay as they are)
      g[i] = Math.round(y); kd[i] = e < 5 || (depth > 1.2 && y < top - .6) ? 3 : 0;
    }
    // where two arms of a river lie side by side at different heights, rock stands between them
    const rib = []; for (let x = 2; x < N - 2; x++) for (let z = 2; z < N - 2; z++) { const i = x * N + z; if (!w[i]) continue; let hi = 0; for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) { const k = i + a * N + b; if (w[k] && w[k] !== w[i] && (all[near[k]] !== all[near[i]] || Math.abs(near[k] - near[i]) > 24)) hi = Math.max(hi, w[k], w[i]); } if (hi) rib.push(i, hi + 1 + (hash(x + X0, z + Z0, 92) > .6 ? 1 : 0)); }
    for (let q = 0; q < rib.length; q += 2) { g[rib[q]] = rib[q + 1]; w[rib[q]] = 0; kd[rib[q]] = 3; e0[rib[q]] = 1; }
    // a fall's lip is rock, the water one deep over it (and in the game still water at a lip any deeper would creep over the pool below)
    for (let x = 3; x < N - 3; x++) for (let z = 3; z < N - 3; z++) { const i = x * N + z; if (w[i] && WAYS.some(([a, b]) => w[i + a * N + b] && w[i + a * N + b] < w[i])) g[i] = w[i] - 1; }
    // no water without a bank (the game keeps plain land at its own height, which may be a block lower: BANK, so it does not)
    for (let x = 3; x < N - 3; x++) for (let z = 3; z < N - 3; z++) { const i = x * N + z; if (w[i]) continue; let hi = 0; for (const [a, b] of WAYS) hi = Math.max(hi, w[i + a * N + b]); if (hi > SEA) { g[i] = Math.max(g[i], hi); if (kd[i] === 0) kd[i] = 3; } }
    const cut = (a, T) => { const t = new T(side * side); for (let x = 0; x < side; x++) for (let z = 0; z < side; z++) t[x * side + z] = a[(x + SEE) * N + z + SEE]; return t; };
    return {ground: cut(g, Int16Array), water: cut(w, Int16Array), away: cut(e0, Float32Array), kind: cut(kd, Uint8Array), who: cut(near, Int32Array), all};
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
  function pond(p, world) {
    const x0 = Math.min(...p.map(q => q[0])), x1 = Math.max(...p.map(q => q[0])), z0 = Math.min(...p.map(q => q[1])), z1 = Math.max(...p.map(q => q[1])), n = p.length, step = Math.max(2, (x1 - x0 + z1 - z0) / 40); if (n * STEP < 60) return null; let room = 0, X = 0, Z = 0;
    for (let x = x0; x <= x1; x += step) for (let z = z0; z <= z1; z += step) {
      let is = false, d = 1e9; for (let i = 0, j = n - 1; i < n; j = i++) { const [ax, az] = p[i], [bx, bz] = p[j]; if (az > z !== bz > z && x < (bx - ax) * (z - az) / (bz - az) + ax) is = !is; d = Math.min(d, (ax - x) ** 2 + (az - z) ** 2); }
      if (is && d > room) { room = d; X = x; Z = z; }
    }
    const half = clamp(Math.sqrt(room) * .8, 9, LAKE); let lo = 1e9; for (let a = 0; a < 24; a++) for (let r = 6; r <= half * 1.25 + 4; r += 6) lo = Math.min(lo, world.L(X + Math.cos(a * .2618) * r, Z + Math.sin(a * .2618) * r));
    return lo > 4 ? {p: [[X, Z]], l: [lo], v: [Math.floor(lo) - 1], half: [half], lake: true} : null;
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

    const edge = (x, z) => x < 6 || z < 6 || x > S - 6 || z > S - 6, L = (x, z) => at(f.L, x, z);
    // (on wet land the page has no savanna river to run into, so its own runs on)
    const rivers = Rivers({o, w: (x, z) => at(f.w, x, z), L, wet: (x, z) => at(f.h, x, z) > 0, runs: (x, z) => L(x, z) > 2.6 || at(f.h, x, z) > 0, in: (x, z) => x >= 0 && z >= 0 && x <= S && z <= S, edge})(0, 0, S - 1, S - 1);
    const {ground, water, away, kind, who, all} = block(rivers, 0, 0, S, (x, z) => 70 + ledges(x, z, L(x, z), o), swell), foam = new Uint8Array(S * S);
    return {S, o, ground, water, away, foam, kind, falls: [], rivers, at, f, T, who, all};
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
  return {make, Rivers, run, block, swell, streams, stream, finish, level, risen, cubic, ledges, inside, sm, noise, fbm, hash, clamp, DEF, WAYS, STEP};
});
