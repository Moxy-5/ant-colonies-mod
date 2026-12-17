// The highland's caves (docs/plans/highland.md, "The caves"), cut into the land highland.js made, shared by the page and
// the measuring: small hollows in the gorge walls, hollows behind great falls, and a few big caves with a hall, a lake, a
// skylight, side galleries, a second way out on top and a stream that bursts out of the cliff. Nothing lives in them yet;
// each spot says what kind of place it is (place), so the caves' own plants and animals can be put in by it later.
(function (r, m) { if (typeof module === 'object') module.exports = m(require('./highland.js')); else r.Caves = m(r.Highland); })(this, H => {
  const {noise, hash, clamp, WAYS, STEP} = H, LOW = 20, TALL = 112; // a cut column's cells, y 20 to 131
  const AIR = 1, WATER = 2, FALL = 3;
  const SLOT = 48, FALL_HOLLOW = .34, CELL = 640, EDGE = 110, TRIES = 24, WIDEST = 104, HALL = 15, HIGH = 14, ROOF = 8, PASSAGE_ROOF = 4;

  function make(w, taken = () => false) {
    const {S, ground, water, away} = w, slots = new Int32Array(S * S).fill(-1), cols = [], cells = [], light = [];
    const c = {put: (x, y, z, v) => put(x, y, z, v), shine: () => { for (const l of light) l.fill(0); shine(); }, slots, cols, cells, light, hollows: [], behind: [], big: [], LOW, TALL};
    const g = (x, z) => x < 0 || z < 0 || x >= S || z >= S ? 0 : ground[(x | 0) * S + (z | 0)], wat = (x, z) => x < 0 || z < 0 || x >= S || z >= S ? 0 : water[(x | 0) * S + (z | 0)];
    c.get = (x, y, z) => { if (x < 0 || z < 0 || x >= S || z >= S || y < LOW || y >= LOW + TALL) return 0; const s = slots[x * S + z]; return s < 0 ? 0 : cells[s][y - LOW]; };
    c.solid = (x, y, z) => y < g(x, z) && !c.get(x, y, z);
    const put = (x, y, z, v) => { const i = x * S + z; let s = slots[i]; if (s < 0) { s = slots[i] = cols.length; cols.push(i); cells.push(new Uint8Array(TALL)); light.push(new Uint8Array(TALL)); } cells[s][y - LOW] = v; };
    /** Cuts one block away if `roof` blocks of ground stay over it and no water could run in. */
    function carve(x, y, z, roof = PASSAGE_ROOF, v = AIR) {
      if (x < 3 || z < 3 || x > S - 4 || z > S - 4 || y < LOW + 1 || y >= ground[x * S + z]) return false;
      const i = x * S + z; if (y + Math.max(roof, water[i] ? 2 : 0) >= ground[i] && (roof > 0 || water[i])) return false;
      if (roof <= 0 && taken(x, z)) return false;
      for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) { const k = i + a * S + b; if (water[k] > y && ground[k] <= y + 1) return false; }
      if (c.get(x, y, z) < 2) put(x, y, z, v); return true;
    }
    /** A winding passage through points [x, floor, z, half width, height, roof]: an arch over a level floor. */
    function passage(list, seed) {
      for (const [x, y, z, r, h, roof] of list) for (let a = -Math.ceil(r + 1); a <= r + 1; a++) for (let b = -Math.ceil(r + 1); b <= r + 1; b++) {
        const X = Math.round(x) + a, Z = Math.round(z) + b, q = Math.hypot(X - x, Z - z) / (r * (.82 + .36 * noise(X * .3, Z * .3, seed))); if (q > 1) continue;
        const up = Math.max(2, Math.round(h * Math.sqrt(1 - q * q * .7))), f = Math.round(y); for (let k = 0; k < up; k++) carve(X, f + k, Z, roof);
      }
    }
    const route = (x, y, z, X, Y, Z, bend, seed, r, h, roof) => { const n = Math.ceil(Math.hypot(X - x, Z - z)), nx = -(Z - z) / n, nz = (X - x) / n, out = []; for (let k = 0; k <= n; k++) { const t = k / n, b = Math.sin(t * Math.PI) * bend + (noise(k * .12, seed, 401) - .5) * 5 * Math.sin(t * Math.PI); out.push([x + (X - x) * t + nx * b, y + (Y - y) * t, z + (Z - z) * t + nz * b, r * (.85 + .5 * noise(k * .15, seed, 402)), h * (.85 + .4 * noise(k * .13, seed, 403)), roof]); } return out; };

    // Every cave is found from the river beside it alone, never from the whole land, so the game finds the same ones from any chunk: the
    // river is traced whole wherever it is met, its points numbered from the same end.
    const steppe = w.steppe || ((x, z) => w.at(w.f.steppe, x, z) > 0), land = w.land || ((x, z) => x < 0 || z < 0 || x >= S || z >= S ? 0 : 70 + ledgesOf(x, z) + H.swell(x, z)), ledgesOf = (x, z) => H.ledges(x, z, w.at(w.f.L, x, z), w.o);
    /** The door there could be at point k of a river, on one side (s): where the gorge's wall stands up by the water; null: none. */
    function door(r, k, s) {
      if (r.lake || k < 6 || k >= r.p.length - 6 || r.v[k - 5] !== r.v[k + 5]) return null;
      const [ax, az] = r.p[k - 4], [bx, bz] = r.p[k + 4], d = Math.hypot(bx - ax, bz - az) || 1, nx = -(bz - az) / d * s, nz = (bx - ax) / d * s, [x, z] = r.p[k], W = 69 + r.v[k];
      for (let q = r.half[k]; q < r.half[k] + 11; q++) { const X = Math.round(x + nx * q), Z = Math.round(z + nz * q); if (X < 12 || Z < 12 || X > S - 13 || Z > S - 13) return null; if (g(X, Z) >= W + 5 && !wat(X, Z)) return {x: X, z: Z, nx, nz, W, r, k, s, deep: g(X + nx * 6, Z + nz * 6) - W - 1}; }
      return null;
    }

    // the big caves: the best spot in the middle of every 640 by 640 blocks, judged by the land before the river is cut (cheap), then looked at closely
    // (or, w.best: the best so many of a whole steppe, 240 apart; its one river is known whole: tools/drylands/steppe_land)
    const sites = [], squares = []; if (w.best) squares.push([80, S - 80, 80, S - 80]); else for (let a = 0; a * CELL < S; a++) for (let b = 0; b * CELL < S; b++) squares.push([a * CELL + EDGE, (a + 1) * CELL - EDGE, b * CELL + EDGE, (b + 1) * CELL - EDGE]);
    for (const [x0, x1, z0, z1] of squares) {
      const list = [];
      for (const r of w.rivers) { if (r.lake) continue; for (let k = 8; k < r.p.length - 6; k += 8) for (const s of [1, -1]) {
        const [px, pz] = r.p[k]; if (px < x0 - 80 || px > x1 + 80 || pz < z0 - 80 || pz > z1 + 80 || r.v[k - 5] !== r.v[k + 5] || !steppe(px, pz)) continue;
        const [ax, az] = r.p[k - 4], [bx, bz] = r.p[k + 4], d = Math.hypot(bx - ax, bz - az) || 1, way = Math.atan2((bx - ax) / d * s, -(bz - az) / d * s), W = 69 + r.v[k];
        for (const turn of [0, .6, -.6, 1, -1]) {
          const far = r.half[k] + 50 + 8 * hash(k, s, 411), x = Math.round(px + Math.cos(way + turn) * far), z = Math.round(pz + Math.sin(way + turn) * far); if (x < x0 || x >= x1 || z < z0 || z >= z1 || x < 80 || z < 80 || x > S - 80 || z > S - 80) continue;
          const lo = Math.min(land(x, z), land(x + 16, z), land(x - 16, z), land(x, z + 16), land(x, z - 16)); if (lo < W + 8) continue;
          list.push({r, k, s, x, z, score: Math.min(14, lo - W) + 2 * hash(x, z, 412)});
        }
      } }
      list.sort((p, q) => q.score - p.score || p.x - q.x || p.z - q.z);
      for (const t of w.best ? list : list.slice(0, TRIES)) {
        if (w.best && sites.some(o => Math.hypot(o.x - t.x, o.z - t.z) < 240)) continue;
        const d = door(t.r, t.k, t.s); if (!d || d.deep < 7) continue;
        let lo = 999, wet = false; for (let p = -20; p <= 20 && !wet; p += 4) for (let q = -20; q <= 20; q += 4) { const i = (t.x + p) * S + t.z + q; lo = Math.min(lo, ground[i]); if (water[i] || away[i] < 8 || taken(t.x + p, t.z + q)) wet = true; }
        if (wet || lo < d.W + 7) continue; sites.push({d, x: t.x, z: t.z, lo}); if (w.best && sites.length < w.best) continue; break;
      }
    }
    for (const t of sites) { const b = hall(t); if (b) c.big.push(b); }

    function hall({d, x: cx, z: cz, lo}) {
      const seed = cx * 31 + cz, top = Math.min(lo - ROOF - 1, d.W + 6), F = top - HIGH, lakeA = hash(cx, cz, 421) * 6.283, lx = cx + Math.cos(lakeA) * 5, lz = cz + Math.sin(lakeA) * 5; if (F < LOW + 8) return null;
      const span = (x, z) => { const a = Math.atan2(z - cz, x - cx); return Math.hypot(x - cx, z - cz) / (HALL * (.86 + .34 * noise(Math.cos(a) * 1.6 + 9, Math.sin(a) * 1.6 + 9, seed))); };
      const lake = (x, z) => Math.hypot(x - lx, z - lz) / (8.2 + 3 * (noise(x * .18, z * .18, seed + 1) - .5));
      for (let a = -22; a <= 22; a++) for (let b = -22; b <= 22; b++) {
        const x = cx + a, z = cz + b, q = span(x, z); if (q >= 1) continue; const l = lake(x, z), pillar = l > 1.25 && q < .82 && noise(x * .22, z * .22, seed + 2) > .86;
        if (pillar) continue; const rise = l < 1.15 ? 0 : q > .86 ? 2 * noise(x * .4, z * .4, seed + 3) | 0 : noise(x * .16, z * .16, seed + 4) > .66 ? 1 : 0, h = Math.round(HIGH * Math.pow(1 - q * q, .42) * (.78 + .34 * noise(x * .11, z * .11, seed + 5)));
        for (let y = F + rise; y < Math.min(top, F + Math.max(3, h)); y++) carve(x, y, z, ROOF);
        if (l < 1) for (let y = 1; y <= Math.ceil((1 - l) * 4); y++) put(x, F - y, z, WATER);
      }
      const b = {x: cx, z: cz, F, top, lake: [lx, lz], door: d, W: d.W, rooms: []};
      // the way in: from the gorge's foot down to the hall
      const ia = Math.atan2(d.z - cz, d.x - cx), gap = (h, o) => { for (let i = 0; i < 24; i++) { const a = h + (i + 1 >> 1) * (i & 1 ? .22 : -.22), x = cx + Math.cos(a) * 11.5, z = cz + Math.sin(a) * 11.5; if (lake(x, z) > 1.3 && (!o || o(a))) return a; } return h; }, ea = gap(ia), ex = cx + Math.cos(ea) * 11, ez = cz + Math.sin(ea) * 11;
      const way = route(d.x + d.nx * 6, d.W + 1, d.z + d.nz * 6, ex, F, ez, 8 * (hash(cx, cz, 422) > .5 ? 1 : -1), seed, 2.6, 5, PASSAGE_ROOF), mouth = []; for (let k = -4; k <= 6; k++) mouth.push([d.x + d.nx * k, d.W + 1, d.z + d.nz * k, 2.7, 5, k < 2 ? 0 : 1]); passage(mouth, seed); passage(way, seed); b.way = way;
      // the light from above: a shaft over the lake
      // (w.sink: a wide sinkhole there, so far across at the top, for one to find it walking)
      if (w.sink) for (let a = -w.sink - 2; a <= w.sink + 2; a++) for (let e = -w.sink - 2; e <= w.sink + 2; e++) { const x = Math.round(lx) + a, z = Math.round(lz) + e, up = g(x, z), far = Math.hypot(a, e), n = noise(x * .25, z * .25, seed + 6) - .5; for (let y = F + 5; y < up; y++) if (far < 4.6 + (w.sink - 4.6) * H.sm(up - 8, up - 1, y + n * 3) + n * 2.2) carve(x, y, z, -1); }
      else for (let a = -5; a <= 5; a++) for (let e = -5; e <= 5; e++) { const x = Math.round(lx) + a, z = Math.round(lz) + e, q = Math.hypot(a, e) / (3 + 1.6 * (noise(x * .4, z * .4, seed + 6) - .5)), up = g(x, z); if (q < 1) { for (let y = F + 5; y < up; y++) carve(x, y, z, -1); } }
      b.sky = [lx, lz];
      // the second way out: winding up to the top among the rocks
      const used = [ea]; for (let i = 0; i < 16 && !b.exit; i++) {
        const a = gap(ia + Math.PI + (i + 1 >> 1) * (i & 1 ? .35 : -.35), q => used.every(u => Math.abs(Math.atan2(Math.sin(q - u), Math.cos(q - u))) > .7)), list = []; let x = cx + Math.cos(a) * 11, z = cz + Math.sin(a) * 11, y = F, h = a, ok = false;
        for (let k = 0; k < 110; k++) { x += Math.cos(h); z += Math.sin(h); h += (noise(k * .07, seed + i, 431) - .5) * .12; if (k > 4) y += .46; const up = g(x, z); if (x < 12 || z < 12 || x > S - 13 || z > S - 13 || Math.hypot(x - cx, z - cz) > WIDEST || w.away[(x | 0) * S + (z | 0)] < 8 || taken(x | 0, z | 0)) break; list.push([x, Math.min(y, up), z, 2.1, 4, up - y < 9 ? 0 : PASSAGE_ROOF]); if (y >= up) { ok = true; break; } }
        if (!ok) continue; used.push(a); passage(list, seed + 8); b.exit = list[list.length - 1]; b.up = list;
      }
      // side galleries, each ending in a room of its own: one dry and dark, one with a still pool
      for (let i = 0; i < 2; i++) {
        const a = gap(ia + (i ? 1.7 : -1.7), q => used.every(u => Math.abs(Math.atan2(Math.sin(q - u), Math.cos(q - u))) > .75)); used.push(a); const n = 24 + 10 * hash(cx, cz, 441 + i), x = cx + Math.cos(a) * 11, z = cz + Math.sin(a) * 11, X = Math.round(x + Math.cos(a) * n), Z = Math.round(z + Math.sin(a) * n), Y = F + (i ? -3 : 3);
        if (X < 20 || Z < 20 || X > S - 21 || Z > S - 21 || g(X, Z) < Y + 12 || w.away[X * S + Z] < 12) continue; passage(route(x, F, z, X, Y, Z, 7 * (i ? 1 : -1), seed + 20 + i, 1.9, 3.6, PASSAGE_ROOF), seed + 20 + i);
        for (let p = -7; p <= 7; p++) for (let q = -7; q <= 7; q++) { const s = Math.hypot(p, q) / (5.2 + 2.4 * (noise((X + p) * .25, (Z + q) * .25, seed + 30 + i) - .5)); if (s >= 1) continue; const h = 2 + Math.round(4 * Math.sqrt(1 - s * s)); for (let y = Y; y < Y + h; y++) carve(X + p, y, Z + q, PASSAGE_ROOF); if (i && s < .6) put(X + p, Y - 1, Z + q, WATER); }
        b.rooms.push({x: X, y: Y, z: Z, wet: !!i});
      }
      // the stream: a spring high in the hall's wall, falling to the lake one way and bursting out of the cliff the other
      const near = []; for (let k = 6; k < d.r.p.length - 6; k += 3) if (Math.hypot(d.r.p[k][0] - cx, d.r.p[k][1] - cz) < WIDEST) for (const s of [1, -1]) { const o = door(d.r, k, s); if (o) near.push(o); }
      const outs = near.filter(o => Math.hypot(o.x - d.x, o.z - d.z) > 16 && Math.hypot(o.x - cx, o.z - cz) < 84 && o.deep >= 6).sort((p, q) => Math.hypot(p.x - cx, p.z - cz) - Math.hypot(q.x - cx, q.z - cz));
      for (const o of outs) {
        let a = Math.atan2(o.z - cz, o.x - cx); const off = Math.atan2(Math.sin(a - ea), Math.cos(a - ea)); if (Math.abs(off) < .75) a = ea + (off < 0 ? -.75 : .75); // clear of the way in
        const sx = Math.round(cx + Math.cos(a) * 11), sz = Math.round(cz + Math.sin(a) * 11), most = Math.min(o.W + 8, o.W + o.deep - 2, g(sx, sz) - 6);
        for (let Y = most; Y >= Math.max(o.W + 3, F + 5) && !b.spring; Y--) { // as high up the cliff as it can
        let mx = o.x, mz = o.z; for (let k = 0; k < 9 && g(mx, mz) < Y + 2; k++) { mx = Math.round(o.x + o.nx * k); mz = Math.round(o.z + o.nz * k); } if (g(mx, mz) < Y + 2) continue;
        const line = route(sx, Y, sz, mx, Y, mz, 4, seed + 40, 1.9, 4, 3); if (line.some(([x, , z]) => g(x, z) < Y + (Math.hypot(x - mx, z - mz) < 9 ? 2 : 5) || w.away[(x | 0) * S + (z | 0)] < 1)) continue;
        // outside the cliff the water finds its own way down to the river
        let px = mx, pz = mz; for (let k = 1; k < 9; k++) { px = Math.round(mx - o.nx * k); pz = Math.round(mz - o.nz * k); if (g(px, pz) < Y) break; } const [tx, tz] = o.r.p[o.k]; if (g(px, pz) >= Y || water[px * S + pz]) continue;
        const run = H.stream(w, px, pz, tx, tz, 1.2, seed, Y - 2, .5); if (!run) continue;
        passage(line, seed + 40); for (let k = 0; k < 10; k++) { const x = Math.round(mx - o.nx * k), z = Math.round(mz - o.nz * k); for (const s of [-1, 0, 1]) for (let y = Y - 1; y < Y + 3; y++) carve(Math.round(x - o.nz * s), y, Math.round(z + o.nx * s), 0); if (x === px && z === pz) break; }
        for (let p = -3; p <= 3; p++) for (let q = -3; q <= 3; q++) if (Math.hypot(p, q) < 3.2) for (let y = F; y < Y + 3; y++) { const X = sx + p - Math.round(Math.cos(a) * 3), Z = sz + q - Math.round(Math.sin(a) * 3); carve(X, y, Z, 6); }
        const wetline = []; for (const [x, , z] of line) wetline.push([x, z]); for (let k = 0; k < 10; k++) { const x = mx - o.nx * k, z = mz - o.nz * k; if (g(x, z) < Y) break; wetline.push([x, z]); }
        const bed = new Set(); for (const [x, z] of wetline) for (const [p, q] of [[0, 0], ...WAYS]) { const X = Math.round(x) + p * 1, Z = Math.round(z) + q * 1; if (g(X, Z) >= Y && !water[X * S + Z]) bed.add(X * S + Z); }
        for (const i of [...bed]) if (WAYS.some(([p, q]) => ground[i + p * S + q] < Y && !water[i + p * S + q])) bed.delete(i); // no water where the cliff has no side to it
        for (const i of bed) { const X = i / S | 0, Z = i % S; put(X, Y - 1, Z, WATER); for (const [p, q] of WAYS) { const k = i + p * S + q, low = water[k]; if (!low || low >= Y || ground[k] >= Y) continue; w.falls.push([X, Z, p, q, Y, low]); for (let a = -3; a <= 3; a++) for (let e = -3; e <= 3; e++) if (water[k + a * S + e] === low) w.foam[k + a * S + e] = Math.max(w.foam[k + a * S + e], 255 * (1 - Math.hypot(a, e) / 4.5)); } } // and out over the lip
        b.spring = {x: sx, y: Y, z: sz, out: [px, pz], bed, from: a, o, run};
        }
        if (b.spring) break;
      }
      if (b.spring) { // its fall into the hall, and no water left hanging over a hole
        const {y: Y, bed, from} = b.spring; for (const i of bed) { const X = i / S | 0, Z = i % S; if (c.get(X, Y - 2, Z)) { if (Math.hypot(X - cx, Z - cz) < 16) for (let y = Y - 1; c.get(X, y, Z) && y >= F - 5; y--) put(X, y, Z, c.get(X, y, Z) === WATER && y < F ? WATER : FALL); else put(X, Y - 2, Z, 0); } }
        for (const i of bed) { const X = i / S | 0, Z = i % S; if (c.get(X, Y - 1, Z) !== WATER) continue; for (const [p, q] of WAYS) if (c.get(X + p, Y - 1, Z + q) === AIR) { if (c.get(X + p, Y - 2, Z + q)) for (let y = Y - 1; c.get(X + p, y, Z + q) === AIR; y--) put(X + p, y, Z + q, FALL); else put(X + p, Y - 1, Z + q, 0); } }
        for (const [x, z] of [[cx + Math.cos(from) * 9, cz + Math.sin(from) * 9]]) b.spring.foot = [x, F, z]; }
      if (b.spring) for (let a = -20; a <= 20; a++) for (let e = -20; e <= 20; e++) for (let y = F - 1; y <= F + 4; y++) if (c.get(cx + a, y, cz + e) === FALL && !c.get(cx + a, y - 1, cz + e)) put(cx + a, y - 1, cz + e, WATER); // where it comes down on the floor it stands in a basin a block deep
      return b;
    }

    // hollows behind great falls: you walk in through the water
    for (const r of w.rivers) for (let k = 6; !r.lake && k < r.p.length - 6; k++) {
      const hi = 69 + Math.max(r.v[k], r.v[k - 1]), lo = 69 + Math.min(r.v[k], r.v[k - 1]); if (hi - lo < 8 || hash(k, r.p.length, 451) >= FALL_HOLLOW) continue;
      const up = r.v[k] > r.v[k - 1] ? 1 : -1, [ax, az] = r.p[k - 4 * up], [bx, bz] = r.p[k + 4 * up], q = {lo, hi, dx: ax - bx, dz: az - bz, half: r.half[k]}; // (dx, dz: the way the water falls)
      for (let a = -5; a <= 5 && q.x === undefined; a++) { const [x, z] = r.p[clamp(k + a * up, 0, r.p.length - 1)]; if (wat(Math.round(x), Math.round(z)) === hi) { q.x = x; q.z = z; } } // where its lip is
      if (q.x === undefined || c.big.some(b => Math.hypot(b.x - q.x, b.z - q.z) < 26)) continue;
      const d = Math.hypot(q.dx, q.dz) || 1, ux = -q.dx / d, uz = -q.dz / d, deep = 7 + 4 * hash(k, r.p.length, 452), half = Math.min(5.5, q.half * .6), F = q.lo + 1, high = Math.min(6, q.hi - q.lo - 5); let n = 0;
      for (let a = -14; a <= 14; a++) for (let b = -14; b <= 14; b++) { const x = Math.round(q.x) + a, z = Math.round(q.z) + b, t = (x - q.x) * ux + (z - q.z) * uz, s = Math.abs((x - q.x) * -uz + (z - q.z) * ux), u = t / deep, e = s / (half * (1 + .35 * Math.sin(Math.min(1, Math.max(0, u)) * 3) + .3 * (noise(x * .3, z * .3, 453) - .5))); if (t < -4 || u > 1 || e > 1) continue; const h = Math.max(2, Math.round(high * Math.sqrt(1 - e * e * .6) * Math.sqrt(1 - Math.max(0, u) ** 3))); for (let y = F; y < F + h; y++) if (carve(x, y, z, 1)) n++; }
      if (n > 60) c.behind.push({x: q.x, z: q.z, ux, uz, F, deep, hi: q.hi, lo: q.lo});
    }
    // and the small hollows in the gorge walls
    for (const r of w.rivers) for (const s of [1, -1]) for (let m = 0; !r.lake && m * SLOT < r.p.length; m++) { // each wall has one to every 96 blocks of it at most
      let d = null; for (let t = 0; t < 6 && !d; t++) { d = door(r, m * SLOT + (hash(m, s, 461) * (SLOT - 20) | 0) + t * 4, s); if (d && d.deep < 5) d = null; } if (!d) continue;
      if (c.big.some(b => [[b.door.x, b.door.z], b.lake, ...(b.spring ? [[b.spring.o.x, b.spring.o.z]] : []), ...(b.exit ? [[b.exit[0], b.exit[2]]] : [])].some(([x, z]) => Math.hypot(x - d.x, z - d.z) < 18))) continue;
      let by = false; for (let k = Math.max(6, d.k - 12); k < Math.min(r.p.length - 6, d.k + 12); k++) if (Math.abs(r.v[k] - r.v[k - 1]) >= 8 && hash(k, r.p.length, 451) < FALL_HOLLOW && Math.hypot(r.p[k][0] - d.x, r.p[k][1] - d.z) < 18) by = true; if (by) continue; // (nor beside one behind a fall)
      const deep = 3 + 5 * hash(d.x, d.z, 463), half = 1.7 + 1.8 * hash(d.x, d.z, 464), high = Math.min(d.deep - 2, 2.6 + 2 * hash(d.x, d.z, 465)), F = d.W + 1; let n = 0;
      for (let t = -4; t <= deep; t += .5) for (let j = -10; j <= 10; j++) { const e = j / 10; const k = t / deep, q = half * (k < 0 ? 1 : Math.sqrt(1 - k * k * .9)), x = Math.round(d.x + d.nx * t - d.nz * e * q), z = Math.round(d.z + d.nz * t + d.nx * e * q), h = Math.max(t < 1 ? 3 : 2, Math.round(high * Math.sqrt(1 - e * e * .7))); for (let y = F; y < F + h; y++) if (carve(x, y, z, t < 1 ? 0 : 1)) n++; }
      if (n > 20) c.hollows.push({x: d.x, z: d.z, nx: d.nx, nz: d.nz, F, deep});
    }
    shine(); return c;

    /** Daylight as Minecraft spreads it: whole under the open sky, one less for every block further in. */
    function shine() {
      let now = []; const at = (x, y, z) => { const s = slots[x * S + z]; return s < 0 ? null : [s, y - LOW]; };
      for (let s = 0; s < cols.length; s++) { const i = cols[s], x = i / S | 0, z = i % S; let open = !water[i]; for (let y = ground[i] - 1; y >= LOW; y--) { const v = cells[s][y - LOW]; if (!v) { open = false; continue; } let l = open ? 15 : 0; if (!l) for (const [a, b] of WAYS) if (y >= g(x + a, z + b)) l = 14; if (l) { light[s][y - LOW] = l; now.push(x, y, z); } } }
      while (now.length) { const next = []; for (let k = 0; k < now.length; k += 3) { const x = now[k], y = now[k + 1], z = now[k + 2], [s, o] = at(x, y, z), l = light[s][o] - 1; if (l < 1) continue; for (const [a, b, e] of [[1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1], [0, 1, 0], [0, -1, 0]]) { const X = x + a, Y = y + b, Z = z + e; if (!c.get(X, Y, Z)) continue; const [t, p] = at(X, Y, Z); if (light[t][p] < l) { light[t][p] = l; next.push(X, Y, Z); } } } now = next; }
      c.lightAt = (x, y, z) => { const s = slots[x * S + z]; if (s < 0 || y < LOW || y >= LOW + TALL) return y >= g(x, z) ? 15 : 0; return cells[s][y - LOW] ? light[s][y - LOW] : y >= ground[x * S + z] ? 15 : 0; };
      /** What kind of place a cave floor is, for what will live there: lit, dim, wet or dark. */
      c.place = (x, y, z) => { for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) if (c.get(x + a, y - 1, z + b) > 1) return 'wet'; const l = c.lightAt(x, y, z); return l > 7 ? 'lit' : l > 0 ? 'dim' : 'dark'; };
    }
  }
  /** What the game's tests will ask: no water without a floor and walls, roofs thick enough, every part walked to from the door. */
  function check(w, c) {
    const {S, ground} = w, out = {leaks: 0, thin: 0, halls: [], places: {lit: 0, dim: 0, wet: 0, dark: 0}, open: 0};
    for (let s = 0; s < c.cols.length; s++) { const i = c.cols[s], x = i / S | 0, z = i % S; for (let y = LOW + 1; y < Math.min(ground[i], LOW + TALL); y++) { const v = c.cells[s][y - LOW]; if (!v) continue;
      if (v === WATER) { if (c.get(x, y - 1, z) === AIR) out.leaks++; for (const [a, b] of WAYS) if (c.get(x + a, y, z + b) === AIR || y >= ground[(x + a) * S + z + b] && !w.water[(x + a) * S + z + b]) out.leaks++; } else if (c.solid(x, y - 1, z)) out.places[c.place(x, y, z)]++; } }
    const free = (x, y, z) => c.get(x, y, z) !== 0 && c.get(x, y, z) !== undefined || y >= w.ground[x * S + z];
    for (const b of c.big) {
      const seen = new Set(), sx = Math.round(b.door.x - b.door.nx * 1), sz = Math.round(b.door.z - b.door.nz * 1), st = []; for (let y = b.W + 4; y > b.W - 2; y--) if (c.solid(sx, y - 1, sz) && free(sx, y, sz)) st.push([sx, y, sz]);
      const reach = {hall: false, exit: !b.exit, rooms: b.rooms.map(() => false)}; let n = 0;
      while (st.length && n < 60000) { const [x, y, z] = st.pop(), k = x + ',' + y + ',' + z; if (seen.has(k)) continue; seen.add(k); n++; if (Math.abs(x - b.x) < 4 && Math.abs(z - b.z) < 12 && y < b.F + 4) reach.hall = true; if (b.exit && Math.hypot(x - b.exit[0], z - b.exit[2]) < 4 && y >= w.ground[x * S + z] - 1) reach.exit = true; b.rooms.forEach((r, i) => { if (Math.hypot(x - r.x, z - r.z) < 5) reach.rooms[i] = true; });
        if (Math.hypot(x - b.x, z - b.z) > 110) continue; for (const [p, q] of WAYS) for (const Y of [y, y + 1, y - 1, y - 2]) { const X = x + p, Z = z + q; if (free(X, Y, Z) && free(X, Y + 1, Z) && (c.solid(X, Y - 1, Z) || c.get(X, Y - 1, Z) > 1) && (Y <= y || free(x, y + 2, z))) { st.push([X, Y, Z]); break; } } }
      let roof = 999; for (let a = -14; a <= 14; a++) for (let e = -14; e <= 14; e++) { const x = b.x + a, z = b.z + e; if (Math.hypot(x - b.sky[0], z - b.sky[1]) < 6 || Math.hypot(a, e) > 13) continue; for (let y = b.top + 2; y > b.F; y--) if (c.get(x, y, z)) { roof = Math.min(roof, w.ground[x * S + z] - y - 1); break; } }
      out.halls.push({...reach, roof, spring: !!b.spring, under: b.W - b.F, at: [b.x, b.z]});
    }
    return out;
  }
  return {make, check, AIR, WATER, FALL};
});
