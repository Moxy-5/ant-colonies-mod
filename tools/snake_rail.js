// The snake's body as a rail laid in the world: the offline trial of the rethink of the rock python's body
// (docs/plans/python-rail.md, 2026-12-02). One file for the page (references/python_rail_viewer.html, built by
// tools/snake_rail_page.py) and for the stress test (node tools/snake_rail_stress.js), so both judge the same rule.
//
// The four parts, in order:
//   1. The track: where the head's box went over the ground (x, z), a point every model pixel (1/16 block).
//   2. Sideways: the body keeps on ground level with its track where it can (pushed off a block it would only graze),
//      and its side to side wave is laid on the ground (it stands still in the world), squeezed where blocks or edges
//      are beside it.
//   3. Height: a heavy stiff rope lying on the blocks under the body (between the floor and any ceiling), one number
//      for how stiff. Worked out once as the head lays it; what lies behind the head stays put.
//   4. The body: its pieces, each its own length, set along that line from the nose back.
// Nothing here knows Minecraft or three.js: blocks are solid spans in columns (half blocks allowed).
(function (root) {
  'use strict';
  const SR = {};
  const DS = 1 / 16;                 // a track point every this far (blocks)
  const EPS = 1e-6;

  // ------------------------------------------------------------------------------------------------ the blocks
  class World {
    constructor() {
      this.cols = new Map();         // column -> solid spans [y0, y1, y0, y1, ...], sorted, not touching
      this.water = new Map();        // column -> the water's surface height
      this.min = [1e9, 1e9, 1e9];
      this.max = [-1e9, -1e9, -1e9];
    }

    static key(ix, iz) {
      return (ix + 32768) * 65536 + (iz + 32768);
    }

    /** Makes the span y0..y1 of a column solid. */
    fill(ix, iz, y0, y1) {
      if (y1 <= y0) return;
      const k = World.key(ix, iz);
      const old = this.cols.get(k) || [];
      const out = [];
      let a = y0, b = y1, put = false;
      for (let i = 0; i < old.length; i += 2) {
        const o0 = old[i], o1 = old[i + 1];
        if (o1 < a - EPS) { out.push(o0, o1); } else if (o0 > b + EPS) {
          if (!put) { out.push(a, b); put = true; }
          out.push(o0, o1);
        } else { a = Math.min(a, o0); b = Math.max(b, o1); }
      }
      if (!put) out.push(a, b);
      this.cols.set(k, out);
      this.min[0] = Math.min(this.min[0], ix); this.max[0] = Math.max(this.max[0], ix + 1);
      this.min[2] = Math.min(this.min[2], iz); this.max[2] = Math.max(this.max[2], iz + 1);
      this.min[1] = Math.min(this.min[1], y0); this.max[1] = Math.max(this.max[1], y1);
    }

    /** Makes the span y0..y1 of a column air. */
    carve(ix, iz, y0, y1) {
      const k = World.key(ix, iz);
      const old = this.cols.get(k);
      if (!old) return;
      const out = [];
      for (let i = 0; i < old.length; i += 2) {
        const o0 = old[i], o1 = old[i + 1];
        if (o1 <= y0 || o0 >= y1) { out.push(o0, o1); continue; }
        if (o0 < y0) out.push(o0, y0);
        if (o1 > y1) out.push(y1, o1);
      }
      this.cols.set(k, out);
    }

    setWater(ix, iz, surface) {
      this.water.set(World.key(ix, iz), surface);
    }

    spans(x, z) {
      return this.cols.get(World.key(Math.floor(x), Math.floor(z)));
    }

    solid(x, y, z) {
      const s = this.spans(x, z);
      if (!s) return false;
      for (let i = 0; i < s.length; i += 2) {
        if (y >= s[i] && y < s[i + 1]) return true;
      }
      return false;
    }

    /**
     * What a body at height yRef rests on in this column: the top of the highest solid span no more than a block over
     * yRef; Infinity where the column is a wall there (a span from its feet to over a block up); -Infinity over nothing.
     */
    ground(x, z, yRef) {
      const s = this.spans(x, z);
      if (!s) return -Infinity;
      let best = -Infinity;
      for (let i = 0; i < s.length; i += 2) {
        const top = s[i + 1];
        if (top <= yRef + 1.0 + EPS) { best = top; } else {
          if (s[i] < yRef + 0.4) return Infinity;
          break;
        }
      }
      return best;
    }

    /** The underside of the lowest solid span over height y in this column; Infinity under open sky. */
    ceiling(x, z, y) {
      const s = this.spans(x, z);
      if (!s) return Infinity;
      for (let i = 0; i < s.length; i += 2) {
        if (s[i] >= y + 0.01) return s[i];
      }
      return Infinity;
    }

    waterTop(x, z) {
      const w = this.water.get(World.key(Math.floor(x), Math.floor(z)));
      return w === undefined ? NaN : w;
    }

    /** How deep the point lies in solid blocks (0 in air): the shortest way out to air, up, down or sideways. */
    depth(x, y, z) {
      const ix = Math.floor(x), iz = Math.floor(z);
      if (!this.solid(x, y, z)) return 0;
      // how far to the nearest open place: in its own column or one of the eight round it, sideways and up or down
      // (straight out along one axis only, a point a hair inside the corner of a tunnel's wall read as 9 blocks deep)
      let best = Infinity;
      for (let ax = -1; ax <= 1; ax++) {
        for (let az = -1; az <= 1; az++) {
          const hx = ax < 0 ? x - ix : ax > 0 ? ix + 1 - x : 0, hz = az < 0 ? z - iz : az > 0 ? iz + 1 - z : 0;
          const s = this.cols.get(World.key(ix + ax, iz + az));
          let v = 0;
          if (s) {
            for (let i = 0; i < s.length; i += 2) {
              if (y >= s[i] && y < s[i + 1]) { v = s[i + 1] - y; if (s[i] > -1e8) v = Math.min(v, y - s[i]); break; }
            }
          }
          const d = Math.hypot(hx, hz, v);
          if (d < best) best = d;
        }
      }
      return best;
    }
  }
  SR.World = World;

  // ------------------------------------------------------------------------------------- the body, from the model
  /**
   * The python's body read from its model file (the geo json): its pieces from the nose back, each from one joint to
   * the next, with its cubes; sizes in model pixels. HEAD_PX (the box's place behind the nose) as the game has it.
   */
  /**
   * How far the nose's tip lies ahead of the middle of the head's box (model pixels): half the box's width, so the
   * box's front is the snout's tip and the nose stops where the box stops. (The game has 8 today, `HEAD_PX` 56: its
   * nose sticks 0.2 of a block out of its box, 0.3 a giant's, and went that deep into any block the box bumped.)
   */
  SR.NOSE_PX = 4.8;

  SR.bodyFromGeo = function (geo) {
    const g = geo['minecraft:geometry'][0];
    const by = {};
    g.bones.forEach(b => { by[b.name] = b; });
    const kids = {};
    g.bones.forEach(b => { if (b.parent) (kids[b.parent] = kids[b.parent] || []).push(b.name); });
    const order = ['head', 'neck_1', 'neck_2', 'body_1'];
    for (let i = 2; i <= 18; i++) order.push('body_' + i);
    for (let i = 1; i <= 8; i++) order.push('tail_' + i);
    const chain = new Set(order);
    const subtree = (name, out) => {
      out.push(name);
      (kids[name] || []).forEach(k => { if (!chain.has(k)) subtree(k, out); });
      return out;
    };
    let noseZ = 1e9, tipZ = -1e9;
    subtree('head', []).forEach(n => (by[n].cubes || []).forEach(c => { noseZ = Math.min(noseZ, c.origin[2]); }));
    (by.tail_8.cubes || []).forEach(c => { tipZ = Math.max(tipZ, c.origin[2] + c.size[2]); });
    // joints: the nose, then where each piece hangs from the one before, then the tip
    const jz = [noseZ, by.head.pivot[2], by.neck_1.pivot[2], by.neck_2.pivot[2]];
    const jy = [by.head.pivot[1], by.head.pivot[1], by.neck_1.pivot[1], by.neck_2.pivot[1]];
    for (let i = 4; i < order.length; i++) { jz.push(by[order[i]].pivot[2]); jy.push(by[order[i]].pivot[1]); }
    jz.push(tipZ); jy.push(0.3);
    const pieces = order.map((name, i) => {
      const cubes = [];
      subtree(name, []).forEach(n => (by[n].cubes || []).forEach(c => cubes.push(Object.assign({bone: n}, c))));
      let w = 0, top = 0;
      (by[name].cubes || []).forEach(c => {
        w = Math.max(w, Math.abs(c.origin[0]), Math.abs(c.origin[0] + c.size[0]));
        top = Math.max(top, c.origin[1] + c.size[1]);
      });
      return {name, cubes, z0: jz[i], z1: jz[i + 1], y0: jy[i], y1: jy[i + 1], half: w, top};
    });
    let wide = 0, thick = 0;
    pieces.forEach(p => { wide = Math.max(wide, 2 * p.half); thick = Math.max(thick, p.top); });
    // (the game draws the model's z = -56 on the box's middle: RockPythonEntity.HEAD_PX)
    return {pieces, jz, jy, widePx: wide, thickPx: thick, nosePx: SR.NOSE_PX, noseZ, tipZ,
      texture: {w: g.description.texture_width, h: g.description.texture_height}};
  };

  /** The three gaits' waves, measured on Neon's clips (half width and length in blocks at size 1, blocks a second). */
  SR.GAITS = {
    slither: {amp: 0.50, wave: 4.25, speed: 2.0},
    prowl: {amp: 0.34, wave: 4.5, speed: 1.5},
    fast: {amp: 0.61, wave: 3.9, speed: 3.0},
  };

  // ------------------------------------------------------------------------------------------ the heavy stiff rope
  /**
   * The lie of a stiff rope between two bounds: the values y that make
   *   1/2 sum (y[i-1] - 2 y[i] + y[i+1] + q[i])^2 + 1/2 eps sum y[i]^2 + sum w y[i]
   * least with lo[i] <= y[i] <= hi[i]; the first `held` values are given and stay (the rope already laid).
   * For the body's height: w = ds^4 / stiff^3 is its weight against its stiffness (stiff a length in blocks: a longer
   * one bridges wider gaps and rises sooner before a step), q and eps nothing. For its lie sideways: q is how the
   * track itself bends, eps pulls it back to the track, no weight. Worked out by an active set method (each round one
   * banded solve); returns how many rounds it took, negative when it did not settle (then the best it found).
   */
  SR.rope = function (y, lo, hi, n, held, w, q, eps, state) {
    const act = state || new Uint8Array(n).fill(w > 0 ? 1 : 0);
    const d0 = new Float64Array(n), d1 = new Float64Array(n), d2 = new Float64Array(n), l1 = new Float64Array(n), l2 = new Float64Array(n);
    const rhs = new Float64Array(n), f = new Float64Array(n);
    // A = D'D for the second differences of rows 1..n-2, plus eps: its five bands
    const diag = i => (i >= 1 && i <= n - 2 ? 4 : 0) + (i >= 2 ? 1 : 0) + (i <= n - 3 ? 1 : 0) + eps;
    const off1 = i => (i >= 1 && i <= n - 2 ? -2 : 0) + (i + 1 >= 1 && i + 1 <= n - 2 ? -2 : 0);   // A[i][i+1]
    const off2 = i => (i + 1 >= 1 && i + 1 <= n - 2 ? 1 : 0);                                     // A[i][i+2]
    const Ay = (v, i) => {
      let t = diag(i) * v[i];
      if (i + 1 < n) t += off1(i) * v[i + 1];
      if (i + 2 < n) t += off2(i) * v[i + 2];
      if (i >= 1) t += off1(i - 1) * v[i - 1];
      if (i >= 2) t += off2(i - 2) * v[i - 2];
      return t;
    };
    // the pull on each value: its weight, and D'q
    for (let i = 0; i < n; i++) {
      let t = w;
      if (q) {
        if (i >= 1 && i <= n - 2) t -= 2 * q[i];
        if (i + 1 <= n - 2) t += q[i + 1];
        if (i - 1 >= 1) t += q[i - 1];
      }
      f[i] = t;
    }
    for (let i = 0; i < held; i++) act[i] = 3;
    // (a value remembered as lying on a bound that is no longer there, a roof it has come out from under, is free)
    for (let i = held; i < n; i++) { if ((act[i] === 2 && hi[i] === Infinity) || (act[i] === 1 && lo[i] === -Infinity)) act[i] = 0; }
    const sol = new Float64Array(n);
    let best = null, bestBad = Infinity;
    const seen = new Map();
    const fixed = j => (act[j] === 1 ? lo[j] : act[j] === 2 ? hi[j] : y[j]);
    // the answer with the values on their bounds kept there: `sol`
    const solve = () => {
      for (let i = 0; i < n; i++) {
        if (act[i]) {
          d0[i] = 1; d1[i] = 0; d2[i] = 0; rhs[i] = fixed(i);
        } else {
          d0[i] = diag(i);
          d1[i] = i + 1 < n && !act[i + 1] ? off1(i) : 0;
          d2[i] = i + 2 < n && !act[i + 2] ? off2(i) : 0;
          let r = -f[i];
          if (i + 1 < n && act[i + 1]) r -= off1(i) * fixed(i + 1);
          if (i + 2 < n && act[i + 2]) r -= off2(i) * fixed(i + 2);
          if (i >= 1 && act[i - 1]) r -= off1(i - 1) * fixed(i - 1);
          if (i >= 2 && act[i - 2]) r -= off2(i - 2) * fixed(i - 2);
          rhs[i] = r;
        }
      }
      // LDL' of the five bands (the rows of the values that are held or lie on a bound stand alone)
      for (let i = 0; i < n; i++) {
        let d = d0[i];
        if (i >= 1) d -= l1[i - 1] * l1[i - 1] * d0[i - 1];
        if (i >= 2) d -= l2[i - 2] * l2[i - 2] * d0[i - 2];
        if (d < 1e-13) d = 1e-13;
        let e1 = d1[i];
        if (i >= 1) e1 -= l1[i - 1] * d0[i - 1] * l2[i - 1];
        d0[i] = d; l1[i] = e1 / d; l2[i] = d2[i] / d;
      }
      for (let i = 0; i < n; i++) {
        let v = rhs[i];
        if (i >= 1) v -= l1[i - 1] * rhs[i - 1];
        if (i >= 2) v -= l2[i - 2] * rhs[i - 2];
        rhs[i] = v;
      }
      for (let i = 0; i < n; i++) rhs[i] /= d0[i];
      for (let i = n - 1; i >= 0; i--) {
        let v = rhs[i];
        if (i + 1 < n) v -= l1[i] * rhs[i + 1];
        if (i + 2 < n) v -= l2[i] * rhs[i + 2];
        rhs[i] = v;
      }
      for (let i = 0; i < n; i++) sol[i] = i < held ? y[i] : rhs[i];
    };
    for (let rounds = 1; rounds <= 400; rounds++) {
      solve();
      // which must change: a free one past a bound goes onto it, one on a bound that is pulled off it goes free
      let changed = 0, bad = 0, hash = 0;
      for (let i = held; i < n; i++) {
        let want = act[i];
        if (act[i] === 0) {
          if (sol[i] < lo[i] - 1e-10) { want = 1; bad += lo[i] - sol[i]; } else if (sol[i] > hi[i] + 1e-10) { want = 2; bad += sol[i] - hi[i]; }
        } else {
          const lam = Ay(sol, i) + f[i];
          if (act[i] === 1 && lam < -1e-13) { want = hi[i] - lo[i] < 1e-9 ? 1 : 0; } else if (act[i] === 2 && lam > 1e-13) { want = hi[i] - lo[i] < 1e-9 ? 2 : 0; }
        }
        if (want !== act[i]) { changed++; }
        act[i] = want;
        hash = (hash * 31 + want + 1) | 0;
      }
      if (!changed) {
        for (let i = held; i < n; i++) y[i] = sol[i];
        return rounds;
      }
      if (bad < bestBad) { bestBad = bad; best = Float64Array.from(sol); }
      // (going round in circles: the slow sure way from the answer that broke its bounds least)
      const times = (seen.get(hash) || 0) + 1;
      seen.set(hash, times);
      if (times >= 2 || rounds >= 80) break;
    }
    // the slow sure way: from a lie inside the bounds, toward each answer only as far as the first bound in the way
    // (that value then lies on it), and when an answer is reached, the value pulled hardest off its bound goes free
    const from = best || sol;
    for (let i = held; i < n; i++) {
      y[i] = Math.min(hi[i], Math.max(lo[i], from[i]));
      act[i] = y[i] <= lo[i] + 1e-12 ? 1 : y[i] >= hi[i] - 1e-12 ? 2 : 0;
    }
    for (let it = 0; it < 8 * n + 50; it++) {
      solve();
      let alpha = 1, block = -1, side = 0;
      for (let i = held; i < n; i++) {
        if (act[i]) continue;
        const step = sol[i] - y[i];
        if (sol[i] < lo[i] - 1e-12 && step < 0) {
          const t = (lo[i] - y[i]) / step;
          if (t < alpha) { alpha = t; block = i; side = 1; }
        } else if (sol[i] > hi[i] + 1e-12 && step > 0) {
          const t = (hi[i] - y[i]) / step;
          if (t < alpha) { alpha = t; block = i; side = 2; }
        }
      }
      alpha = Math.max(0, alpha);
      for (let i = held; i < n; i++) { if (!act[i]) y[i] += alpha * (sol[i] - y[i]); }
      if (block >= 0) {
        act[block] = side; y[block] = side === 1 ? lo[block] : hi[block];
        continue;
      }
      let worst = 0, wi = -1;
      for (let i = held; i < n; i++) {
        if (!act[i] || hi[i] - lo[i] < 1e-9) continue;
        const lam = Ay(y, i) + f[i];
        if (act[i] === 1 && -lam > worst) { worst = -lam; wi = i; } else if (act[i] === 2 && lam > worst) { worst = lam; wi = i; }
      }
      if (wi < 0 || worst < 1e-12) return 1000 + it;
      act[wi] = 0;
    }
    return -1;
  };

  /**
   * The wave's shape over one wave, as a real snake's body lies (its heading swinging evenly from side to side, so
   * the bend is spread along the body and not gathered at the crests as a plain sine's is): 128 values, -1 to 1, for
   * a wave whose half width is `ratio` of its length.
   */
  SR.waveShape = function (ratio) {
    const K = 512;
    const curve = swing => {
      const xs = [0], ys = [0];
      let x = 0, y = 0;
      for (let k = 0; k < K; k++) {
        const a = swing * Math.cos(2 * Math.PI * (k + 0.5) / K);
        x += Math.cos(a); y += Math.sin(a);
        xs.push(x); ys.push(y);
      }
      return {xs, ys, top: Math.max(...ys)};
    };
    let a = 0, b = 1.5;
    for (let it = 0; it < 40; it++) {
      const m = (a + b) / 2, c = curve(m);
      if (c.top / c.xs[K] < ratio) a = m; else b = m;
    }
    const c = curve((a + b) / 2), out = new Float64Array(129);
    let k = 0;
    for (let i = 0; i <= 128; i++) {
      const x = c.xs[K] * i / 128;
      while (k < K - 1 && c.xs[k + 1] < x) k++;
      const t = (x - c.xs[k]) / (c.xs[k + 1] - c.xs[k] || 1);
      out[i] = (c.ys[k] + (c.ys[k + 1] - c.ys[k]) * t) / c.top;
    }
    return out;
  };

  const shapes = new Map();
  function shapeOf(gait) {
    if (!shapes.has(gait)) shapes.set(gait, SR.waveShape(gait.amp / gait.wave));
    return shapes.get(gait);
  }

  function shapeAt(table, phase) {
    let u = phase / (2 * Math.PI);
    u = (u - Math.floor(u)) * 128;
    const i = Math.floor(u);
    return table[i] + (table[i + 1] - table[i]) * (u - i);
  }

  // ------------------------------------------------------------------------------------------------- the rail
  const DEFAULTS = {
    stiff: 0.7,        // the rope's stiffness up and down as a length (blocks, at size 1; grows with the snake)
    sideStiff: 1.0,    // how far along the track the body may round a corner of it sideways (blocks, at size 1)
    waveAmount: 1.0,   // how much of the clip's wave (1 = Neon's)
    waveEase: 0.3,     // how fast the wave grows or shrinks along the track at most (blocks of half width a block gone; none at a crest)
    ahead: 3.0,        // how far past the head the ground is read (blocks)
    soft: 1.5,         // how far behind the head the rope may still settle (blocks); behind that it stays put
    round: 0.6,        // the body rounds a block's edge no tighter than this (blocks, at size 1): its boxes are stiff
    neck: 0.5,         // how far behind the head's box the body's line has its full room to the sides (blocks at size 1)
    catchUp: 0.2,      // the fastest its line itself may move when what it knew of the way turns out wrong (blocks a tick at size 1)
    flat: 0.6,         // how flat it presses itself under a roof too low for it (a share of its own thickness)
    floatUnder: 0.28,  // the belly this far under a water's surface (blocks at size 1: the game's waterline, RockPythonEntity.SURFACE_PX 4.5 px, where its head box floats too)
    scale: 1.0,
  };
  SR.DEFAULTS = DEFAULTS;
  const FIELDS = ['x', 'z', 'yr', 'ph', 'am', 'sh', 'tx', 'tz', 'ru', 'rd', 'up', 'dn', 'dx', 'dz', 'rx', 'rz', 'bx', 'bz', 'ux', 'uz', 'rm', 're', 'wa', 'g', 'gr', 'c', 'cr', 'H', 'sqr', 'sq', 'Hs', 'ex', 'ez', 'sx', 'sz', 'vx', 'vz'];

  class Rail {
    constructor(world, body, opts) {
      this.world = world;
      this.body = body;
      this.o = Object.assign({}, DEFAULTS, opts || {});
      const s = this.o.scale;
      this.wide = body.widePx / 16 * s;
      this.thick = body.thickPx / 16 * s;
      // the track's points, oldest first; the first `laid` are the head's own way, the rest the way ahead (a guess)
      this.cap = 0;
      this.n = 0;
      this.laid = 0;
      this.firm = 0;           // points before this have their final place
      this.grow(1024);
      this.shapes = [];        // the wave shapes laid so far (a point names its own: `sh`)
      this.headS = 0;          // the head's box along the track (a point's number, with a fraction)
      this.rounds = 0;
      this.fallbacks = 0;
      this.wobble = 0;         // the most a point behind the head moved at the last update (blocks)
      this.actH = null; this.actX = null; this.actZ = null; this.actStart = 0;
    }

    grow(cap) {
      FIELDS.forEach(k => { const a = new Float64Array(cap); if (this[k]) a.set(this[k].subarray(0, this.n)); this[k] = a; });
      this.cap = cap;
    }

    push(x, z, yr, ph, am, sh) {
      if (this.n >= this.cap) this.grow(this.cap * 2);
      const i = this.n++;
      this.x[i] = x; this.z[i] = z; this.yr[i] = yr; this.ph[i] = ph; this.am[i] = am; this.sh[i] = sh;
      this.H[i] = NaN; this.dx[i] = 0; this.dz[i] = 0; this.g[i] = NaN;
    }

    /**
     * Lays the first track straight back from the head (as the game does for a fresh one); with a gait, in that gait's
     * wave (a body that has not crawled yet lies in a snake's curves, not as a stick).
     */
    start(hx, hy, hz, dirX, dirZ, length, gait) {
      this.n = 0;
      const count = Math.ceil(length / DS), o = this.o;
      let am = 0, step = 0, sh = 0;
      if (gait) {
        am = gait.amp * o.waveAmount * o.scale; step = 2 * Math.PI * DS / (gait.wave * o.scale);
        const table = shapeOf(gait);
        sh = this.shapes.indexOf(table);
        if (sh < 0) { sh = this.shapes.length; this.shapes.push(table); }
      }
      for (let i = count; i >= 0; i--) this.push(hx - dirX * DS * i, hz - dirZ * DS * i, hy, (count - i) * step, am, sh);
      this.laid = this.n;
      this.firm = 0;
      this.headS = this.n - 1;
      this.born = this.n - 1; this.shownN = 0; this.lastX = undefined;       // the track before this point was never crawled: laid straight back, through whatever is there
      this.actH = null; this.actX = null; this.actZ = null;
      this.readTo = undefined;
    }

    /**
     * The head's box is now here, in this gait; `guess` is its way on from here (points {x, y, z}, any spacing).
     * Lays new track points behind the head, reads the ground, and lays the rope.
     */
    update(hx, hy, hz, gait, guess) {
      const o = this.o;
      this.n = this.laid;
      const want0 = gait ? gait.amp * o.waveAmount * o.scale : 0, wave = gait ? gait.wave * o.scale : 1;
      let sh = 0;
      if (gait) {
        const table = shapeOf(gait);
        sh = this.shapes.indexOf(table);
        if (sh < 0) { sh = this.shapes.length; this.shapes.push(table); }
      }
      const next = (x, z, y) => {
        const last = this.n - 1;
        // the wave grows or shrinks only as it crosses its middle line, never at a crest: changed evenly it left a kink
        // of up to 17 degrees where the change began and ended, which then went down the whole body (seen in the game's
        // course film at every change of gait, 2026-12-03)
        const at = shapeAt(this.shapes[this.sh[last]], this.ph[last]), ease = o.waveEase * DS * (1 - at * at);
        const am = this.am[last] + Math.max(-ease, Math.min(ease, want0 - this.am[last]));
        this.push(x, z, y, this.ph[last] + 2 * Math.PI * DS / wave, am, sh);
      };
      // only going on lays track: going back over it takes it back off (the body then slides back along its line)
      // (no more of it than the head has gone since the last time: where the track curls round on itself, a tight
      // turn in a tunnel, a head a hair behind its last point was behind every point before it too, and one tick took
      // the whole track off and the body with it)
      let back = this.lastX === undefined ? 1 : Math.ceil(Math.hypot(hx - this.lastX, hz - this.lastZ) / DS) + 1;
      while (this.laid > 8 && back-- > 0) {
        const i = this.laid - 1;
        if ((this.x[i] - this.x[i - 1]) * (hx - this.x[i]) + (this.z[i] - this.z[i - 1]) * (hz - this.z[i]) >= 0) break;
        this.laid--;
      }
      this.lastX = hx; this.lastZ = hz;
      this.n = this.laid;
      if (this.firm > this.laid) this.firm = this.laid;
      if (this.readTo !== undefined && this.readTo > this.laid) this.readTo = this.laid;
      // new points from the last laid one toward the head, one every DS
      let lx = this.x[this.laid - 1], lz = this.z[this.laid - 1];
      let dx = hx - lx, dz = hz - lz, dist = Math.hypot(dx, dz);
      while (dist >= DS) {
        lx += dx / dist * DS; lz += dz / dist * DS;
        next(lx, lz, hy);
        dx = hx - lx; dz = hz - lz; dist = Math.hypot(dx, dz);
      }
      this.laid = this.n;
      this.headS = this.laid - 1 + dist / DS;
      // the way ahead: on from the last laid point through the head and along the guess, a point every DS
      const want = dist + o.ahead * Math.max(1, o.scale) + this.body.nosePx / 16 * o.scale;
      const pts = [{x: hx, y: hy, z: hz}].concat(guess || []);
      let px = lx, pz = lz, gone = 0, need = DS;
      let dirX = this.x[this.laid - 1] - this.x[Math.max(0, this.laid - 5)], dirZ = this.z[this.laid - 1] - this.z[Math.max(0, this.laid - 5)];
      for (let k = 0; k < pts.length && gone < want; k++) {
        let sx = pts[k].x - px, sz = pts[k].z - pz, sl = Math.hypot(sx, sz);
        if (sl > 1e-6) { dirX = sx; dirZ = sz; }
        while (sl >= need && gone < want) {
          px += sx / sl * need; pz += sz / sl * need;
          next(px, pz, pts[k].y);
          gone += DS; need = DS;
          sx = pts[k].x - px; sz = pts[k].z - pz; sl = Math.hypot(sx, sz);
        }
        need -= sl; px = pts[k].x; pz = pts[k].z;
      }
      const dl = Math.hypot(dirX, dirZ);
      if (dl < 1e-9) { dirX = 0; dirZ = 1; } else { dirX /= dl; dirZ /= dl; }
      const py = pts[pts.length - 1].y;
      while (gone < want) {              // (the guess ran out: straight on)
        px += dirX * need; pz += dirZ * need;
        next(px, pz, py);
        gone += DS; need = DS;
      }
      this.lay();
    }

    /** The floor and the ceiling under the body's own width at a point of its line (the wave not counted). */
    under(i) {
      const w = this.world, o = this.o, half = this.wide / 2;
      const x = this.bx[i], z = this.bz[i], yr = this.yr[i], nx = this.uz[i], nz = -this.ux[i], tx = this.ux[i], tz = this.uz[i];
      let g = -Infinity, c = Infinity;
      const off = 0;
      for (let a = -1; a <= 1; a++) {
        for (let e = -4; e <= 4; e++) {
          const d = off + e / 4 * (half - 0.03);
          const px = x + nx * d + tx * a * DS / 2, pz = z + nz * d + tz * a * DS / 2;
          let h = w.ground(px, pz, yr);
          if (h === Infinity) continue;
          const wt = w.waterTop(px, pz);
          if (!isNaN(wt)) h = Math.max(h, wt - o.floatUnder * o.scale);
          if (h > g) g = h;
        }
      }
      if (!isFinite(g)) g = isFinite(yr) ? yr : 0;      // (all wall, the way ahead guessed into one: level with the head)
      for (let a = -1; a <= 1; a++) {
        for (let e = -4; e <= 4; e++) {
          const d = off + e / 4 * (half - 0.03);
          c = Math.min(c, w.ceiling(x + nx * d + tx * a * DS / 2, z + nz * d + tz * a * DS / 2, g));
        }
      }
      this.g[i] = g; this.c[i] = c;
    }

    /** Parts 2 and 3: the room to each point's sides, the body's lie sideways, the wave's room, and its height. */
    lay() {
      const n = this.n, w = this.world, o = this.o, half = this.wide / 2;
      // only the newest points' own reading can still change (their direction waits for the points after them)
      const K = 4;
      const from = this.readTo === undefined ? 0 : Math.max(0, Math.min(this.readTo, this.laid) - K - 1);
      for (let i = Math.max(0, from - K); i < n; i++) {
        const a = Math.max(0, i - K), b = Math.min(n - 1, i + K);
        let tx = this.x[b] - this.x[a], tz = this.z[b] - this.z[a];
        const l = Math.hypot(tx, tz);
        if (l < 1e-9) { tx = i > 0 ? this.tx[i - 1] : 0; tz = i > 0 ? this.tz[i - 1] : 1; } else { tx /= l; tz /= l; }
        this.tx[i] = tx; this.tz[i] = tz;
      }
      // the room to each side: how far the body's middle may lie off the track and still be on ground level with it.
      // The track itself is always clear (the head's box is wider than the body), so the room is never less than
      // nothing: the body is never pushed off the track, only kept from leaving it where there is no room.
      const reach = half + 0.75 * o.scale + 0.1, STEP = 1 / 16;
      for (let i = from; i < n; i++) {
        const x = this.x[i], z = this.z[i], yr = this.yr[i], nx = this.tz[i], nz = -this.tx[i];
        let g0 = w.ground(x, z, yr);
        if (!isFinite(g0)) g0 = yr;
        const wt = w.waterTop(x, z);
        const afloat = !isNaN(wt) && wt - o.floatUnder * o.scale > g0;
        const level = e => {
          const px = x + nx * e, pz = z + nz * e, t = w.waterTop(px, pz), gr = w.ground(px, pz, yr);
          if (afloat) return !isNaN(t) && gr < t;
          if (!isNaN(t) && t - o.floatUnder * o.scale > g0) return false;
          return Math.abs(gr - g0) < 0.01 && w.ceiling(px, pz, g0) >= g0 + this.thick;
        };
        const edge = sign => {
          let e = 0;
          while (e < reach && level(sign * (e + STEP))) e += STEP;
          if (e >= reach) return e;
          let a2 = e, b2 = e + STEP;
          for (let k = 0; k < 4; k++) { const mid = (a2 + b2) / 2; if (level(sign * mid)) a2 = mid; else b2 = mid; }
          return a2;
        };
        this.ru[i] = Math.max(0, edge(1) - half);
        this.rd[i] = Math.min(0, -(edge(-1) - half));
        this.g[i] = NaN;
      }
      // a point's room is the least within half a body's width along the track: the reading above looks straight out
      // to each side and misses the corner of a block that lies a little ahead or behind, which the body's own width
      // would touch (rounding a kink of the track, it cut the corner the head's box had gone round)
      const WR = Math.ceil((half + 0.05) / DS);
      for (let i = Math.max(0, from - WR); i < n; i++) {
        let up = Infinity, dn = -Infinity;
        for (let j = Math.max(0, i - WR); j <= Math.min(n - 1, i + WR); j++) {
          if (this.ru[j] < up) up = this.ru[j];
          if (this.rd[j] > dn) dn = this.rd[j];
        }
        this.up[i] = up; this.dn[i] = dn;
      }
      // what may still settle: from a little behind the head on; the two points before it hold the rope's lie there
      let firm = this.firm;
      if (isNaN(this.H[0])) firm = 0;
      const start = Math.max(0, firm - 2), held = firm - start >= 2 ? 2 : 0, m = n - start;
      const y = new Float64Array(m), lo = new Float64Array(m), hi = new Float64Array(m), q = new Float64Array(m);
      const carry = (old, fill) => {
        const st = new Uint8Array(m).fill(fill);
        if (old) {
          for (let i = 0; i < m; i++) {
            const j = i + start - this.actStart;
            if (j >= 0 && j < old.length && old[j] !== 3) st[i] = old[j];
          }
        }
        return st;
      };
      const head = Math.floor(this.headS);
      let wob = 0;
      // sideways: the body's line without its wave is the track itself made smooth, as a stiff rope lying along it
      // (worked out east-west and north-south apart, each point pulled gently back to its track point). Each point
      // may leave its track point only into the room beside it, and not at all at the head, whose box is where it is;
      // the room opens over the neck behind it, and the line settles over the soft stretch as the head goes on, then
      // lies still. (It was a shift square to the track once: where the box slid along a wall, a right-angle corner
      // in its track, a shift greater than the corner's own radius folded the line over itself.)
      const side = o.sideStiff * o.scale, softN = Math.max(1, o.neck * o.scale / DS);
      if (side > 0) {
        for (let axis = 0; axis < 2; axis++) {
          const P = axis ? this.z : this.x, D = axis ? this.dz : this.dx, T = axis ? this.tx : this.tz, sgn = axis ? -1 : 1;
          for (let i = 0; i < m; i++) {
            const j = start + i;
            const ramp = j >= head ? 0 : Math.min(1, (head - j) / softN);
            const nrm = sgn * T[j];                 // the track's left here, its share along this axis
            const a2 = this.dn[j] * ramp * nrm, b2 = this.up[j] * ramp * nrm;
            lo[i] = Math.min(a2, b2); hi[i] = Math.max(a2, b2);
            q[i] = j >= 1 && j < n - 1 ? P[j - 1] - 2 * P[j] + P[j + 1] : 0;
            y[i] = i < held ? D[j] : 0;
          }
          const key = axis ? 'actZ' : 'actX';
          const st = carry(this[key], 0);
          const r = SR.rope(y, lo, hi, m, held, 0, q, Math.pow(DS / side, 4), st);
          if (r < 0) this.fallbacks++;
          this[key] = st;
          for (let i = held; i < m; i++) {
            const j = start + i;
            if (j <= head && j < this.laid) wob = Math.max(wob, Math.abs(D[j] - y[i]));
            D[j] = y[i];
          }
        }
      }
      // that line, and its own direction (the wave is laid square to it)
      const b0 = Math.max(0, Math.min(from, start) - 2 * K);
      for (let i = b0; i < n; i++) {
        this.bx[i] = this.x[i] + this.dx[i];
        this.bz[i] = this.z[i] + this.dz[i];
      }
      for (let i = b0; i < n; i++) {
        const a = Math.max(0, i - K), b = Math.min(n - 1, i + K);
        let ux = this.bx[b] - this.bx[a], uz = this.bz[b] - this.bz[a];
        const l = Math.hypot(ux, uz);
        if (l < 1e-9) { ux = this.tx[i]; uz = this.tz[i]; } else { ux /= l; uz /= l; }
        this.ux[i] = ux; this.uz[i] = uz;
      }
      // the wave's room: what is left to both sides, and no more than half the line's own radius where it turns (a
      // wave wider than the turn it rides round folds over itself), opening and closing no faster than the wave itself
      // may grow (waveEase), taken at its least over half a block each way and smoothed
      const redo = Math.max(0, Math.min(from, start) - Math.ceil(8 * Math.max(1, o.scale) / DS));
      const W = Math.max(2, Math.round(0.5 * o.scale / DS)), k = o.waveEase * DS;
      for (let i = redo; i < n; i++) {
        const off = this.dx[i] * this.tz[i] - this.dz[i] * this.tx[i];       // how far the line lies to the track's left
        let room = Math.max(0, Math.min(this.up[i] - off, off - this.dn[i]));
        const a = Math.max(0, i - K), b = Math.min(n - 1, i + K);
        const turn = Math.abs(this.ux[a] * this.uz[b] - this.uz[a] * this.ux[b]);
        if (turn > 1e-6) room = Math.min(room, 0.5 * Math.hypot(this.bx[b] - this.bx[a], this.bz[b] - this.bz[a]) / turn);
        this.rm[i] = i > 0 ? Math.min(room, this.rm[i - 1] + k) : room;
      }
      for (let i = n - 2; i >= redo; i--) this.rm[i] = Math.min(this.rm[i], this.rm[i + 1] + k);
      for (let i = redo; i < n; i++) {
        let v = Infinity;
        for (let j = Math.max(0, i - W); j <= Math.min(n - 1, i + W); j++) v = Math.min(v, this.rm[j]);
        this.re[i] = v;
      }
      for (let i = redo; i < n; i++) {
        let v = 0, c = 0;
        for (let j = Math.max(0, i - W); j <= Math.min(n - 1, i + W); j++) { v += this.re[j]; c++; }
        this.wa[i] = v / c;
      }
      // up and down: the heavy stiff rope on the floor under the body, under any ceiling
      for (let i = Math.min(from, start); i < n; i++) {
        if (isNaN(this.g[i]) || Math.abs(this.rx[i] - this.bx[i]) + Math.abs(this.rz[i] - this.bz[i]) > 1e-4) {
          this.under(i); this.rx[i] = this.bx[i]; this.rz[i] = this.bz[i];
        }
      }
      // the floor and the roof with their edges rounded: over a block's edge, or under one, the body bends no tighter
      // than `round` (a ball that big rolled along under the floor's edges and over the roof's: the floor only ever
      // higher, the roof only ever lower, so never in a block). Where the two cross (an edge to go down over right
      // before a roof to go under) the body takes the middle of what room there is.
      const R = o.round * o.scale, reachR = Math.floor(R / DS), first = Math.max(0, Math.min(from, start) - reachR);
      const low = this.thick * o.flat;          // (its thickness pressed as flat as it goes)
      for (let i = first; i < n; i++) {
        const top = Math.max(this.g[i], this.c[i] - low);
        let v = this.g[i], u = top;
        for (let j = Math.max(0, i - reachR); j <= Math.min(n - 1, i + reachR); j++) {
          const d = (j - i) * DS, dip = R - Math.sqrt(Math.max(0, R * R - d * d));
          if (this.g[j] - dip > v) v = this.g[j] - dip;
          if (this.c[j] - low + dip < u) u = this.c[j] - low + dip;
        }
        if (v > u) v = u = (v + u) / 2;
        this.gr[i] = Math.max(this.g[i], Math.min(v, top));
        this.cr[i] = Math.max(this.gr[i], Math.min(u, top));
      }
      for (let i = 0; i < m; i++) {
        lo[i] = this.gr[start + i];
        hi[i] = this.cr[start + i];
        y[i] = i < held ? this.H[start + i] : lo[i];
      }
      const stiff = o.stiff * o.scale;
      const st = carry(this.actH, 1);
      const r = SR.rope(y, lo, hi, m, held, Math.pow(DS, 4) / Math.pow(stiff, 3), null, 0, st);
      if (r < 0) this.fallbacks++; else this.rounds = r;
      this.actH = st; this.actStart = start;
      for (let i = held; i < m; i++) {
        const j = start + i;
        if (j <= head && j < this.laid && !isNaN(this.H[j])) wob = Math.max(wob, Math.abs(this.H[j] - y[i]));
        this.H[j] = y[i];
      }
      // how flat it is pressed: where the roof over it is nearer than it is thick, by that much (never flatter than
      // `flat`), taken at its least over half a block each way and smoothed, so it presses down and fills out gently
      const WS = Math.max(2, Math.round(0.5 * o.scale / DS)), s0 = Math.max(0, Math.min(from, start) - 2 * WS);
      for (let i = s0; i < n; i++) {
        const sl = this.slope(i), need = this.thick * Math.sqrt(1 + sl * sl), room = this.c[i] - this.H[i];
        this.sqr[i] = room >= need ? 1 : Math.max(o.flat, room / need);
      }
      for (let i = s0; i < n; i++) {
        let v = 1;
        for (let j = Math.max(0, i - WS); j <= Math.min(n - 1, i + WS); j++) if (this.sqr[j] < v) v = this.sqr[j];
        this.sq[i] = v;
      }
      for (let pass = 0; pass < 2; pass++) {        // (smoothed: a running mean each way)
        for (let i = s0 + 1; i < n; i++) this.sq[i] = Math.min(this.sq[i], this.sq[i - 1] + DS / (0.5 * o.scale) * (1 - o.flat));
        for (let i = n - 2; i >= s0; i--) this.sq[i] = Math.min(this.sq[i], this.sq[i + 1] + DS / (0.5 * o.scale) * (1 - o.flat));
      }
      // the line as it is drawn: the line worked out above, but moving no faster than `catchUp`. Lying still in the
      // world as the body slides along it (the usual case) that changes nothing. When the head's box does what the
      // way ahead did not say (hops onto a block it only brushed, is knocked aside, its route changes), the worked-out
      // line jumps, and the drawn one follows over a few ticks instead of in one.
      const V = o.catchUp * o.scale, known = this.shownN || 0;
      for (let i = 0; i < n; i++) {
        if (i < known && !isNaN(this.Hs[i])) {
          this.Hs[i] += Math.max(-V, Math.min(V, this.H[i] - this.Hs[i]));
          this.ex[i] += Math.max(-V, Math.min(V, this.dx[i] - this.ex[i]));
          this.ez[i] += Math.max(-V, Math.min(V, this.dz[i] - this.ez[i]));
        } else { this.Hs[i] = this.H[i]; this.ex[i] = this.dx[i]; this.ez[i] = this.dz[i]; }
        this.sx[i] = this.x[i] + this.ex[i];
        this.sz[i] = this.z[i] + this.ez[i];
      }
      for (let i = 0; i < n; i++) {
        const a = Math.max(0, i - K), b = Math.min(n - 1, i + K);
        let ux = this.sx[b] - this.sx[a], uz = this.sz[b] - this.sz[a];
        const l = Math.hypot(ux, uz);
        if (l < 1e-9) { ux = this.tx[i]; uz = this.tz[i]; } else { ux /= l; uz /= l; }
        this.vx[i] = ux; this.vz[i] = uz;
      }
      this.shownN = n;
      this.wobble = wob;
      this.firm = Math.max(firm, Math.min(this.laid, Math.floor(this.headS - o.soft * o.scale / DS)));
      this.readTo = this.laid;
    }

    /** Forgets the track farther behind the head than this (blocks along it). */
    trim(keep) {
      const drop = Math.floor(this.headS - keep / DS) - 8;
      if (drop < 256) return;
      FIELDS.forEach(k => { this[k].copyWithin(0, drop, this.n); });
      this.n -= drop; this.laid -= drop; this.firm = Math.max(0, this.firm - drop); this.headS -= drop;
      if (this.readTo !== undefined) this.readTo = Math.max(0, this.readTo - drop);
      this.actStart -= drop; this.born -= drop; this.shownN = Math.max(0, (this.shownN || 0) - drop);
    }

    /** The slope of the rope round a point (rise a block along the track), over half a block. */
    slope(i) {
      const a = Math.max(0, i - 4), b = Math.min(this.n - 1, i + 4);
      return b > a ? (this.H[b] - this.H[a]) / ((b - a) * DS) : 0;
    }

    /** The same for the line as it is drawn. */
    shownSlope(i) {
      const a = Math.max(0, i - 4), b = Math.min(this.n - 1, i + 4);
      const l = Math.hypot(this.sx[b] - this.sx[a], this.sz[b] - this.sz[a]);
      return b > a ? (this.Hs[b] - this.Hs[a]) / Math.max(l, (b - a) * DS * 0.25) : 0;
    }

    /** Where the middle of a body part lies at track point i: `h` its middle over its belly, `env` its share of the wave. */
    point(i, h, env, out) {
      const nx = this.vz[i], nz = -this.vx[i];
      let off = 0;
      if (env > 0 && this.am[i] > 0) {
        const am = Math.min(env * this.am[i], this.wa[i]);
        off = am * shapeAt(this.shapes[this.sh[i]], this.ph[i]);
      }
      // its middle stands straight over the rope, higher on a slope so that its belly, square to its own lie, is on
      // the rope (straight up by its own half thickness, on a slope it sank into the step under it; stood off square
      // to the rope instead, the line folded back on itself in a tight hollow and the pieces bunched and zigzagged)
      const sl = Math.max(-3.5, Math.min(3.5, this.shownSlope(i)));
      out[0] = this.sx[i] + nx * off;
      out[1] = this.Hs[i] + h * this.sq[i] * Math.sqrt(1 + sl * sl);
      out[2] = this.sz[i] + nz * off;
      out[3] = this.sq[i];
      return out;
    }

    /**
     * Part 4: the body's joints from the nose back (x, y, z each), every piece its own length along the line; the
     * head's box at `headS` (default: where it is now).
     */
    joints(out, headS) {
      const body = this.body, s = this.o.scale, per = s / 16;
      const count = body.jz.length;
      out = out || new Float64Array(count * 4);      // (x, y, z a joint, then how flat each joint is pressed)
      const hs = headS === undefined ? this.headS : headS;
      const a = [0, 0, 0, 1], b = [0, 0, 0, 1], p = [0, 0, 0, 1];
      const at = (f, h, env, o3) => {           // a place between two track points
        const i = Math.max(0, Math.min(this.n - 2, Math.floor(f))), t = Math.max(0, Math.min(1, f - i));
        this.point(i, h, env, a); this.point(i + 1, h, env, b);
        o3[0] = a[0] + (b[0] - a[0]) * t; o3[1] = a[1] + (b[1] - a[1]) * t; o3[2] = a[2] + (b[2] - a[2]) * t; o3[3] = a[3] + (b[3] - a[3]) * t;
        return o3;
      };
      let f = Math.min(this.n - 1.001, hs + (body.nosePx * per) / DS);
      let dist = 0;
      at(f, body.jy[0] * per, 0, p);
      out[0] = p[0]; out[1] = p[1]; out[2] = p[2]; out[3 * count] = p[3];
      if (!this.jf || this.jf.length !== count) this.jf = new Float64Array(count);     // each joint's place along the track
      this.jf[0] = f;
      for (let j = 1; j < count; j++) {
        const len = (body.jz[j] - body.jz[j - 1]) * per;
        dist += len;
        const env = SR.envelope(dist / s), h = body.jy[j] * per;
        // back along the line its own length, measured along the line (the first place that far away as the crow
        // flies jumps from tick to tick where the line folds, in a tight hollow or inside a tight turn)
        let left = len, g = f;
        at(g, h, env, p);
        let qx = p[0], qy = p[1], qz = p[2], qs = p[3], done = false;
        while (g > 0) {
          const g2 = Math.max(0, Math.floor(g) === g ? g - 1 : Math.floor(g));
          at(g2, h, env, p);
          const seg = Math.hypot(p[0] - qx, p[1] - qy, p[2] - qz);
          if (seg >= left) {
            const t = seg < 1e-12 ? 0 : left / seg;
            p[0] = qx + (p[0] - qx) * t; p[1] = qy + (p[1] - qy) * t; p[2] = qz + (p[2] - qz) * t; p[3] = qs + (p[3] - qs) * t;
            f = g + (g2 - g) * t;
            done = true;
            break;
          }
          left -= seg; g = g2; qx = p[0]; qy = p[1]; qz = p[2]; qs = p[3];
        }
        if (!done) {
          // (off the track's old end: straight on back from it)
          p[0] = qx - this.tx[0] * left; p[1] = qy; p[2] = qz - this.tz[0] * left; p[3] = qs;
          f = 0;
        }
        out[3 * j] = p[0]; out[3 * j + 1] = p[1]; out[3 * j + 2] = p[2]; out[3 * count + j] = p[3];
        this.jf[j] = f;
      }
      return out;
    }
  }
  SR.Rail = Rail;

  /**
   * How much of the wave a part this far behind the nose has (blocks at size 1): the head goes straight and the wave
   * comes in over the first blocks of the body (come in faster, the neck bent sharply where the wave was at its widest).
   */
  SR.envelope = function (d) {
    const t = Math.max(0, Math.min(1, (d - 0.3) / 3.2));
    return t * t * (3 - 2 * t);
  };

  // ------------------------------------------------------------------------------ the pieces in the world, to draw
  /**
   * Each piece's place from the joints: `m` gets 12 numbers a piece (its right, up and back directions and its front
   * joint), so a point of the piece's cube at model (x, y, z) pixels is drawn at
   *   front + right * x' + up * y' + back * z'   with (x', y', z') = SR.inPiece(piece, x, y, z) * scale / 16.
   * Each keeps its back up (the world's up as near as its lie allows).
   */
  SR.frames = function (body, joints, out) {
    const n = body.pieces.length;
    out = out || new Float64Array(n * 12);
    for (let i = 0; i < n; i++) {
      let bx = joints[3 * i + 3] - joints[3 * i], by = joints[3 * i + 4] - joints[3 * i + 1], bz = joints[3 * i + 5] - joints[3 * i + 2];
      const bl = Math.hypot(bx, by, bz) || 1;
      bx /= bl; by /= bl; bz /= bl;
      // right = up x back, with the world's up
      let rx = bz, ry = 0, rz = -bx;
      const rl = Math.hypot(rx, rz);
      if (rl < 1e-6) { rx = 1; rz = 0; } else { rx /= rl; rz /= rl; }
      const ux = by * rz - bz * ry, uy = bz * rx - bx * rz, uz = bx * ry - by * rx;
      out.set([rx, ry, rz, ux, uy, uz, bx, by, bz, joints[3 * i], joints[3 * i + 1], joints[3 * i + 2]], i * 12);
    }
    return out;
  };

  /** A model point (pixels) in its piece's own frame: across, up from the line between its joints, and back along it. */
  SR.inPiece = function (piece, x, y, z, out) {
    const dz = piece.z1 - piece.z0, dy = piece.y1 - piece.y0, l = Math.hypot(dz, dy);
    const cz = dz / l, cy = dy / l;
    const ry = y - piece.y0, rz = z - piece.z0;
    out[0] = x;
    out[1] = ry * cz - rz * cy;
    out[2] = ry * cy + rz * cz;
    return out;
  };

  // --------------------------------------------------------------------------------------------- the head's box
  /**
   * A stand-in for the game's python box: 0.6 wide and 0.45 tall at size 1, a step up of a block, gravity, steered
   * along its route as the game steers it (the shared pure pursuit, reach 2 blocks a size), floating in water.
   */
  class Walker {
    constructor(world, route, opts) {
      this.world = world;
      this.route = route;              // [{x, z}, ...]
      this.scale = (opts && opts.scale) || 1;
      this.speed = (opts && opts.speed) || 2.0;
      this.w = 0.6 * this.scale; this.h = 0.45 * this.scale;
      this.x = route[0].x; this.z = route[0].z;
      const g = world.ground(this.x, this.z, (opts && opts.y !== undefined) ? opts.y : 200);
      this.y = (opts && opts.y !== undefined) ? opts.y : (isFinite(g) ? g : 0);
      const dx = route[1].x - route[0].x, dz = route[1].z - route[0].z, l = Math.hypot(dx, dz) || 1;
      this.dx = dx / l; this.dz = dz / l;    // heading
      this.vy = 0;
      this.seg = 0;                    // which stretch of the route it is on
      this.along = 0;                  // how far along that stretch (0 to 1)
      // the route's own heights (a Minecraft route's points are blocks to stand on, each with its height): the ground
      // followed along it from its start, a reading every quarter block
      this.heights = [];
      let hy = this.y;
      for (let i = 0; i + 1 < route.length; i++) {
        const ex = route[i + 1].x - route[i].x, ez = route[i + 1].z - route[i].z, l = Math.hypot(ex, ez), k = Math.max(1, Math.ceil(l / 0.25));
        const row = [];
        for (let q = 0; q <= k; q++) {
          const px = route[i].x + ex * q / k, pz = route[i].z + ez * q / k;
          let g2 = world.ground(px, pz, hy);
          const wt = world.waterTop(px, pz);
          if (!isNaN(wt) && wt - 0.28 * this.scale > (isFinite(g2) ? g2 : -Infinity)) g2 = wt - 0.28 * this.scale;
          if (isFinite(g2)) hy = g2;
          row.push(hy);
        }
        this.heights.push(row);
      }
      this.done = false;
      this.stuck = 0;
      this.ticks = 0;
      this.toEnd = Infinity;
      this.near = 1;                   // how far ahead it steers, as a share of its reach: less after bumping into things
      this.stepsOnRoute = !(opts && opts.stepsOnRoute === false);
    }

    clone() {
      const c = Object.create(Walker.prototype);
      Object.assign(c, this);
      return c;
    }

    hits(x, y, z) {
      const r = this.w / 2 - 1e-4, w = this.world;
      for (let ix = Math.floor(x - r); ix <= Math.floor(x + r); ix++) {
        for (let iz = Math.floor(z - r); iz <= Math.floor(z + r); iz++) {
          const s = w.cols.get(World.key(ix, iz));
          if (!s) continue;
          for (let i = 0; i < s.length; i += 2) {
            if (s[i] < y + this.h - 1e-4 && s[i + 1] > y + 1e-4) return true;
          }
        }
      }
      return false;
    }

    support(x, y, z) {
      const r = this.w / 2 - 1e-4, w = this.world;
      let best = -Infinity;
      for (let ix = Math.floor(x - r); ix <= Math.floor(x + r); ix++) {
        for (let iz = Math.floor(z - r); iz <= Math.floor(z + r); iz++) {
          const s = w.cols.get(World.key(ix, iz));
          if (!s) continue;
          for (let i = 0; i < s.length; i += 2) {
            if (s[i + 1] <= y + 1e-4 && s[i + 1] > best) best = s[i + 1];
          }
        }
      }
      return best;
    }

    tryMove(nx, nz) {
      if (!this.hits(nx, this.y, nz)) { this.x = nx; this.z = nz; return true; }
      const up = this.vy !== 0 || !this.mayStep() ? -Infinity
        : this.support(nx, this.y + 1.0 * Math.max(1, this.scale), nz);    // a step up of a block
      if (up > this.y && !this.hits(nx, up, nz) && !this.hits(this.x, up, this.z)) {
        this.x = nx; this.z = nz; this.y = up;
        return true;
      }
      // as far as it goes (Minecraft clips a move at the wall; stopped short of it, a box under a roof never came
      // out far enough to step up beside it)
      let a = 0, b = 1;
      for (let k = 0; k < 8; k++) {
        const mid = (a + b) / 2;
        if (this.hits(this.x + (nx - this.x) * mid, this.y, this.z + (nz - this.z) * mid)) b = mid; else a = mid;
      }
      if (a > 0) { this.x += (nx - this.x) * a; this.z += (nz - this.z) * a; }
      return false;
    }

    /**
     * Whether it may step up here: only where its route itself climbs within the next block and a half (`stepsOnRoute`,
     * on unless switched off). Minecraft steps a box up the moment it touches a block one higher, so steering round a
     * corner it hopped onto blocks its route only passed, and dropped off them again: up and down a block for
     * nothing, and nothing its body could see coming. The game's python needs the same rule in its move control.
     */
    mayStep() {
      if (this.stepsOnRoute === false) return true;
      let i = this.seg, k = Math.round(this.along * (this.heights[i].length - 1)), left = 1.5 * Math.max(1, this.scale);
      for (;;) {
        const row = this.heights[i];
        if (row[k] > this.y + 1e-3) return true;
        const l = Math.hypot(this.route[i + 1].x - this.route[i].x, this.route[i + 1].z - this.route[i].z) / Math.max(1, row.length - 1);
        left -= l;
        if (left <= 0) return false;
        if (++k >= row.length) { if (++i >= this.heights.length) return false; k = 0; }
      }
    }

    /** The place on the route `reach` on from the nearest place to it, and whether that is the route's end. */
    aim(reach) {
      const r = this.route;
      let best = 1e18, bi = this.seg, bt = 0;
      for (let i = this.seg; i < Math.min(r.length - 1, this.seg + 3); i++) {
        const ax = r[i].x, az = r[i].z, ex = r[i + 1].x - ax, ez = r[i + 1].z - az, l2 = ex * ex + ez * ez;
        const t = l2 < 1e-12 ? 0 : Math.max(0, Math.min(1, ((this.x - ax) * ex + (this.z - az) * ez) / l2));
        const d = (ax + ex * t - this.x) ** 2 + (az + ez * t - this.z) ** 2;
        if (d < best - 1e-9) { best = d; bi = i; bt = t; }
      }
      this.seg = bi; this.along = bt;
      let left = reach, i = bi, t = bt;
      for (;;) {
        const ex = r[i + 1].x - r[i].x, ez = r[i + 1].z - r[i].z, l = Math.hypot(ex, ez);
        const rest = l * (1 - t);
        if (rest >= left || i >= r.length - 2) {
          const tt = l < 1e-9 ? 1 : Math.min(1, t + left / l);
          return {x: r[i].x + ex * tt, z: r[i].z + ez * tt, end: i >= r.length - 2 && rest < left};
        }
        left -= rest; i++; t = 0;
      }
    }

    tick() {
      if (this.done) return;
      this.ticks++;
      const w = this.world, last = this.route[this.route.length - 1];
      const walked = this.speed * this.scale / 20;
      const reach = 2.0 * this.scale * this.near;
      let p = this.aim(reach);
      if (this.near <= 0.21) {
        // still held up looking as close as it can: straight for the route's next point, as a Minecraft mob walks
        // (the middle of the next block of its way; a giant met a doorway one block wide at a slant and never lined up)
        let k = this.seg + 1;
        while (k < this.route.length - 1 && Math.hypot(this.route[k].x - this.x, this.route[k].z - this.z) < 0.35) k++;
        p = {x: this.route[k].x, z: this.route[k].z, end: k >= this.route.length - 1};
      }
      let tx = p.x - this.x, tz = p.z - this.z;
      const chord = Math.hypot(tx, tz);
      let slow = 1;
      if (chord > 1e-6 && !(this.plain && this.straight > 0)) {
        const cross = this.dx * tz - this.dz * tx, dot = this.dx * tx + this.dz * tz;
        const off = Math.atan2(cross, dot);
        let turn;
        if (!p.end) {
          const sin = Math.abs(off) >= Math.PI / 2 ? 1 : Math.sin(Math.abs(off));
          turn = chord < reach * sin - 1e-9 ? Math.min(2 / reach * walked, Math.abs(off)) : Math.min(2 * sin / chord * walked, Math.abs(off));
        } else {
          turn = Math.min(Math.abs(off), 6 * Math.PI / 180);
          slow = Math.max(0.3, Math.min(1, Math.cos(Math.min(Math.abs(off), Math.PI / 2))));
        }
        const a = Math.sign(off) * turn, c = Math.cos(a), s = Math.sin(a);
        const ndx = this.dx * c - this.dz * s, ndz = this.dx * s + this.dz * c;
        this.dx = ndx; this.dz = ndz;
      }
      const ox = this.x, oz = this.z;
      const step = walked * slow;
      if (this.plain) {
        // the way ahead as the game's drawing side can work it out: the same steering along the route's points, no
        // bumping into blocks and no falling, at the route's own height there
        this.x += this.dx * step; this.z += this.dz * step;
        this.straight -= step;        // (its head is stiff on its box: straight on as far as its nose)
        const row = this.heights[this.seg];
        this.y = row[Math.round(this.along * (row.length - 1))];
        if (this.seg >= this.route.length - 2 && Math.hypot(last.x - this.x, last.z - this.z) < 0.25) this.done = true;
        return;
      }
      this.tryMove(this.x + this.dx * step, this.z);
      this.tryMove(this.x, this.z + this.dz * step);
      // gravity, or floating with its crown at the surface
      const wt = w.waterTop(this.x, this.z);
      const sup = this.support(this.x, this.y, this.z);
      if (!isNaN(wt) && wt - 0.28 * this.scale > sup) {
        const want = wt - 0.28 * this.scale;
        this.y += Math.max(-0.1, Math.min(0.1, want - this.y));
        if (this.y < sup) this.y = sup;
        this.vy = 0;
      } else if (this.y > sup + 1e-6) {
        this.vy -= 0.08;
        this.y = Math.max(sup, this.y + this.vy);
        this.vy *= 0.98;
        if (this.y <= sup + 1e-9) this.vy = 0;
      } else {
        this.y = Math.max(this.y, sup); this.vy = 0;
      }
      const moved = Math.hypot(this.x - ox, this.z - oz);
      // held up by a block, it looks closer: aiming two or three blocks on round a corner it pushed into the corner
      // for good (the game's python steers the same way and needs the same rule); moving freely it looks far again
      this.near = moved < step * 0.6 ? Math.max(0.2, this.near * 0.7) : Math.min(1, this.near + 0.02);
      if (moved < walked * 0.05) this.stuck++; else this.stuck = 0;
      // there: at its route's end, or passing it as near as it will come (it circled an end it could not turn onto);
      // only on the route's last stretch (a spiral stair's end lies over its first lap: it was "there" one lap under)
      const toEnd = Math.hypot(last.x - this.x, last.z - this.z);
      if ((toEnd < 0.25 && this.seg >= this.route.length - 2) || (toEnd < 0.75 * Math.max(1, this.scale) && this.seg >= this.route.length - 2 && toEnd > this.toEnd)) this.done = true;
      this.toEnd = toEnd;
    }

    /** Its way on from here, as it would go (the route steered ahead): points every other tick, `blocks` far. */
    guess(blocks, plain, nose) {
      const c = this.clone(), out = [];
      c.plain = !!plain;
      c.straight = nose || 0;
      let gone = 0, px = c.x, pz = c.z;
      for (let t = 0; t < 400 && gone < blocks && !c.done && c.stuck < 10; t++) {
        c.tick();
        gone += Math.hypot(c.x - px, c.z - pz); px = c.x; pz = c.z;
        out.push({x: c.x, y: c.y, z: c.z});
      }
      return out;
    }
  }
  SR.Walker = Walker;

  // ------------------------------------------------------------------------------------------------- one run
  /**
   * Walks the snake over a scene: every tick its box, its body's joints, and what the checks measured.
   * scene = {world, route: [{x, z}], gait, scale}; opts are the rail's (stiff, waveAmount, ...) and `knowsRoute`
   * (true: the way ahead is the route's points steered on with no physics, as the game's drawing side can work it
   * out; 'exact': the head box's true way on, bumps and falls and all; false: straight on, a plain guess).
   */
  SR.run = function (scene, body, opts, maxTicks) {
    const o = Object.assign({knowsRoute: true}, opts || {});
    const scale = scene.scale || o.scale || 1;
    o.scale = scale;
    const gait = SR.GAITS[scene.gait || 'slither'];
    const walker = new Walker(scene.world, scene.route, {scale, speed: gait.speed, y: scene.startY, stepsOnRoute: o.stepsOnRoute});
    const rail = new Rail(scene.world, body, o);
    const length = (body.tipZ - body.noseZ) / 16 * scale;
    rail.start(walker.x, walker.y, walker.z, walker.dx, walker.dz, length + 1);
    const count = body.jz.length;
    const frames = [], boxes = [], perTick = [];
    const stats = SR.newStats();
    let prev = null, prev2 = null;
    const limit = maxTicks || 4000;
    for (let t = 0; t < limit && !walker.done && walker.stuck < 40; t++) {
      walker.tick();
      const ahead = o.knowsRoute ? walker.guess(rail.o.ahead * Math.max(1, scale) + 1, o.knowsRoute !== 'exact', body.nosePx / 16 * scale) : null;
      rail.update(walker.x, walker.y, walker.z, gait, ahead);
      rail.trim(length + 6);
      const j = rail.joints(new Float64Array(count * 4));
      frames.push(j);
      boxes.push([walker.x, walker.y, walker.z]);
      // this tick by itself (the page marks its timeline with them), then into the run's sums
      const one = SR.newStats();
      one.tick = t;
      SR.measure(one, scene.world, body, rail, j, prev, prev2, gait.speed * scale / 20);
      perTick.push({deep: one.deepest, bend: one.bendMax, head: one.headBend, pop: one.pop, clipped: one.clipped || []});
      SR.merge(stats, one);
      prev2 = prev; prev = j;
    }
    stats.reached = walker.done;
    stats.ticks = frames.length;
    stats.fallbacks = rail.fallbacks;
    return {frames, boxes, perTick, stats, scale, length, heights: walker.heights};
  };

  SR.newStats = function () {
    return {frames: 0, deepest: 0, clipFrames: 0, clipParts: 0, headBend: 0, bendMax: 0, bendSum: 0, bendCount: 0, bendOver: 0,
      floatMax: 0, floatSum: 0, touch: 0, parts: 0, surge: 0, pop: 0, popFrames: 0, wobble: 0, fallbacks: 0};
  };

  /** Adds one tick's measures to a run's. */
  SR.merge = function (total, one) {
    ['frames', 'clipFrames', 'clipParts', 'bendSum', 'bendCount', 'bendOver', 'floatSum', 'touch', 'parts', 'popFrames'].forEach(k => { total[k] += one[k]; });
    ['headBend', 'floatMax', 'surge', 'wobble'].forEach(k => { if (one[k] > total[k]) total[k] = one[k]; });
    if (one.deepest > total.deepest) { total.deepest = one.deepest; total.deepAt = one.deepAt; }
    if (one.bendMax > total.bendMax) { total.bendMax = one.bendMax; total.bendAt = one.bendAt; }
    if (one.pop > total.pop) { total.pop = one.pop; total.popAt = one.popAt; }
  };

  /** A body part this deep in a block shows (blocks: half a model pixel). */
  SR.SHOWS = 1 / 32;
  /** A joint whose speed changes by more than this much of the snake's own pace from one tick to the next jumps. */
  SR.JUMPS = 1.0;
  /** A joint bent past this shows as a broken back (degrees). */
  SR.SHARP = 30;

  /** Measures one tick's body: parts in blocks, bends, how it lies on the ground, and jumps against the tick before. */
  SR.measure = function (st, world, body, rail, j, prev, prev2, pace) {
    const scale = rail.o.scale, per = scale / 16, n = body.pieces.length, count = body.jz.length;
    const fr = SR.frames(body, j);
    const q = [0, 0, 0];
    st.frames++;
    const tick = st.tick === undefined ? st.frames - 1 : st.tick;
    let clipped = false;
    for (let i = 0; i < n; i++) {
      const piece = body.pieces[i], o = i * 12, flat = (j[3 * count + i] + j[3 * count + i + 1]) / 2 || 1;
      let worst = 0;
      const crawled = !rail.jf || rail.jf[i + 1] >= rail.born;      // (not a piece still lying where the run set it down)
      const cubes = crawled ? piece.cubes : [];
      for (let c = 0; c < cubes.length; c++) {
        const cube = cubes[c];
        if (cube.bone !== piece.name) continue;          // (the eyes, the tongue: not what lies on the ground)
        for (let a = 0; a <= 2; a++) {
          for (let b = 0; b <= 1; b++) {
            for (let e = 0; e <= 2; e++) {
              SR.inPiece(piece, cube.origin[0] + cube.size[0] * e / 2, cube.origin[1] + cube.size[1] * b,
                cube.origin[2] + cube.size[2] * a / 2, q);
              const lx = q[0] * per, ly = q[1] * per * flat, lz = q[2] * per;
              const wx = fr[o + 9] + fr[o] * lx + fr[o + 3] * ly + fr[o + 6] * lz;
              const wy = fr[o + 10] + fr[o + 1] * lx + fr[o + 4] * ly + fr[o + 7] * lz;
              const wz = fr[o + 11] + fr[o + 2] * lx + fr[o + 5] * ly + fr[o + 8] * lz;
              const d = world.depth(wx, wy, wz);
              if (d > worst) { worst = d; if (d > st.deepest) st.deepAt = {t: tick, piece: i, x: wx, y: wy, z: wz}; }
            }
          }
        }
      }
      if (worst > st.deepest) st.deepest = worst;
      if (worst > SR.SHOWS) { st.clipParts++; clipped = true; (st.clipped = st.clipped || []).push(i); }
      // how it lies: its belly over what is under it
      const mx = (j[3 * i] + j[3 * i + 3]) / 2, my = (j[3 * i + 1] + j[3 * i + 4]) / 2, mz = (j[3 * i + 2] + j[3 * i + 5]) / 2;
      const hmid = (body.jy[i] + body.jy[i + 1]) / 2 * per;
      let under = world.ground(mx, mz, my);
      const wt = world.waterTop(mx, mz);
      if (!isNaN(wt)) under = Math.max(under, wt - rail.o.floatUnder * scale);
      if (isFinite(under) && crawled) {
        const gap = Math.max(0, my - hmid - under);
        st.floatSum += gap; st.parts++;
        if (gap > st.floatMax) st.floatMax = gap;
        if (gap < 0.08 * scale) st.touch++;
      }
      // its bend against the piece in front
      if (i > 0 && crawled) {
        const p = o - 12;
        const dot = fr[o + 6] * fr[p + 6] + fr[o + 7] * fr[p + 7] + fr[o + 8] * fr[p + 8];
        const bend = Math.acos(Math.max(-1, Math.min(1, dot))) * 180 / Math.PI;
        if (i < 4) {                                   // (the head on its neck: a snake angles its head freely)
          if (bend > st.headBend) st.headBend = bend;
        } else {
          st.bendSum += bend; st.bendCount++;
          if (bend > st.bendMax) { st.bendMax = bend; st.bendAt = {t: tick, piece: i}; }
          if (bend > SR.SHARP) st.bendOver++;
        }
      }
    }
    if (clipped) st.clipFrames++;
    if (prev) {
      let popped = false;
      for (let k = 0; k < body.jz.length; k++) {
        if (rail.jf && rail.jf[k] < rail.born) continue;       // (still lying where the run set it down)
        const vx = j[3 * k] - prev[3 * k], vy = j[3 * k + 1] - prev[3 * k + 1], vz = j[3 * k + 2] - prev[3 * k + 2];
        const v = Math.hypot(vx, vy, vz) / pace;
        if (v > st.surge) st.surge = v;
        if (prev2) {
          const ax = vx - (prev[3 * k] - prev2[3 * k]), ay = vy - (prev[3 * k + 1] - prev2[3 * k + 1]), az = vz - (prev[3 * k + 2] - prev2[3 * k + 2]);
          const a = Math.hypot(ax, ay, az) / pace;
          if (a > st.pop) { st.pop = a; st.popAt = {t: tick, joint: k}; }
          if (a > SR.JUMPS) popped = true;
        }
      }
      if (popped) st.popFrames++;
    }
    if (tick > 20 && rail.wobble > st.wobble) st.wobble = rail.wobble;      // (not the run's own first laying)
  };

  SR.DS = DS;
  if (typeof module !== 'undefined' && module.exports) module.exports = SR; else root.SnakeRail = SR;
})(typeof window !== 'undefined' ? window : globalThis);
