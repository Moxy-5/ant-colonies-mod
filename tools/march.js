// The march: how many bodies of any size walk one way together (docs/plans/marching.md tells the rules in words).
// Plain sums, no library and no species in it, written so that it can be carried over to Java line by line: numbers in, numbers out, one
// step a game tick (0.05 s). Lengths are blocks, times seconds. Three parts:
//   Trail  the way: a strip laid over the blocky ground, up and down its steps. A place on it is s (how far along, climbs counted) and d (how far to the left).
//   March  who walks how fast and where on the strip. It knows nothing of hills or corners: to it the way is a flat strip with closed places.
//   Legs   the beat (how many strides she has done, from the ground she has really covered) and where each foot stands: a spot of the ground that stays put.
'use strict';
const clamp = (x, a = 0, b = 1) => x < a ? a : x > b ? b : x;
const soft = x => { x = clamp(x); return x * x * (3 - 2 * x); };
const lerp = (a, b, k) => a + (b - a) * k;

// ================================================================================================= the way
const DS = 1 / 32, DD = 1 / 40;                         // the strip is a grid: a row every DS along, a lane every DD across
const FOLD = .42;                                       // the room she needs from her middle to a stone, in her own width: a little less than half, for her legs fold
class Trail {
  /** centre: [[x, z], ...] from start to end; half: how far to each side it may be walked; ground.height(x, z, yTop): the ground's top there, looked for under yTop.
   *  o: {y: the height it begins at, side: how far beside the way places are known (posts), climb, drop: the highest step that can be climbed up and down (in a hole or under a tree: less than what is over her), bend: how round corners are,
   *  funnel: how slanting they make room before a closed place, blocks aside for a block ahead} */
  constructor(centre, half, ground, o = {}) {
    o = this.o = Object.assign({ y: 0, side: half + .4, climb: 3, drop: 3, bend: .5, funnel: .30 }, o);
    this.half = half; this.ground = ground;
    this.lanes = 2 * Math.round(o.side / DD) + 1; this.mid = (this.lanes - 1) / 2;
    // the middle line, corners made round, a point every DS
    let P = even(centre, DS); const r = Math.round(o.bend / DS / 2);
    for (let k = 0; k < 2; k++) P = blur(P, r);
    P = even(P, DS); const n = P.length;
    const T = P.map((p, i) => { const a = P[Math.max(0, i - 2)], b = P[Math.min(n - 1, i + 2)], l = Math.hypot(b[0] - a[0], b[1] - a[1]) || 1; return [(b[0] - a[0]) / l, (b[1] - a[1]) / l]; });
    // the height of the way itself: that of most lanes; a lane that is higher or lower there (a stone, a hole) is closed
    const J = Math.round(half / DD), H = [], ref = []; let y = o.y;
    for (let i = 0; i < n; i++) {
      const h = new Float64Array(this.lanes);
      for (let j = 0; j < this.lanes; j++) { const d = (j - this.mid) * DD; h[j] = ground.height(P[i][0] + T[i][1] * d, P[i][1] - T[i][0] * d, y + o.climb); }
      const same = v => { let c = 0; for (let j = this.mid - J; j <= this.mid + J; j++) if (Math.abs(h[j] - v) < .02) c++; return c; };
      let best = y, most = same(y); for (let j = this.mid - J; j <= this.mid + J; j++) { const c = same(h[j]); if (c > most + J * .35 && h[j] - y <= o.climb && y - h[j] <= o.drop) { most = c; best = h[j]; } }
      y = best; H.push(h); ref.push(y);
    }
    // each lane laid over the ground by itself: along, and straight up or down where the height changes; s grows by both
    let up = 0; for (let i = 1; i < n; i++) up += Math.abs(ref[i] - ref[i - 1]);
    this.rows = Math.ceil(((n - 1) * DS + up) / DS) + 1; this.length = (this.rows - 1) * DS;
    const N = this.rows * this.lanes; this.X = new Float64Array(N); this.Y = new Float64Array(N); this.Z = new Float64Array(N);
    this.real = new Float64Array(N).fill(1); this.shut = new Uint8Array(N); this.free = new Float64Array(N);
    for (let j = 0; j < this.lanes; j++) {
      const d = (j - this.mid) * DD, L = []; let yy = null;
      for (let i = 0; i < n; i++) {
        const x = P[i][0] + T[i][1] * d, z = P[i][1] - T[i][0] * d; let h = H[i][j], bad = 0;
        // its own height counts if it is the way's height now or a little before or after (an edge that crosses the way aslant)
        if (Math.abs(h - ref[i]) > .02) { let ok = false; for (let k = -20; k <= 20 && !ok; k++) if (Math.abs(h - (ref[i + k] ?? 1e9)) < .02) ok = true; if (!ok) { h = ref[i]; bad = 1; } }
        if (yy !== null && Math.abs(h - yy) > .001) {   // where exactly between the last point and this one the edge is
          let a = 0, b = 1; const q = L[L.length - 1], top = Math.max(h, yy) + .3;
          for (let k = 0; k < 9; k++) { const m = (a + b) / 2, g = ground.height(lerp(q[0], x, m), lerp(q[2], z, m), top); if (Math.abs(g - yy) < .02) a = m; else b = m; }
          const ex = lerp(q[0], x, b), ez = lerp(q[2], z, b); L.push([ex, yy, ez, q[3] + b * DS, bad]); L.push([ex, h, ez, q[3] + b * DS + Math.abs(h - yy), bad]); L.push([x, h, z, q[3] + DS + Math.abs(h - yy), bad]);
        } else L.push([x, h, z, L.length ? L[L.length - 1][3] + DS : 0, bad]);
        if (ground.solid && ground.solid(x, h + .05, z)) L[L.length - 1][4] = 1;      // a wall too high to climb stands there
        yy = h;
      }
      for (let i = 0, k = 0; i < this.rows; i++) {
        const s = i * DS; while (k < L.length - 2 && L[k + 1][3] < s) k++;
        const a = L[k], b = L[k + 1], u = clamp((s - a[3]) / Math.max(1e-9, b[3] - a[3])), c = i * this.lanes + j;
        this.X[c] = lerp(a[0], b[0], u); this.Y[c] = lerp(a[1], b[1], u); this.Z[c] = lerp(a[2], b[2], u); this.shut[c] = a[4] | b[4] | (Math.abs(d) > half + 1e-9 ? 2 : 0);
      }
    }
    for (let i = 0; i < this.rows; i++) for (let j = 0; j < this.lanes; j++) {      // how much ground a step of s really covers in this lane (less on the inside of a bend)
      const a = Math.max(0, i - 3) * this.lanes + j, b = Math.min(this.rows - 1, i + 3) * this.lanes + j; let l = 0;
      for (let c = a; c < b; c += this.lanes) l += Math.hypot(this.X[c + this.lanes] - this.X[c], this.Y[c + this.lanes] - this.Y[c], this.Z[c + this.lanes] - this.Z[c]);
      this.real[i * this.lanes + j] = clamp(l / ((b - a) / this.lanes * DS), .3, 2);
    }
    this.walls = []; this.views = []; this._close(0, this.rows - 1); this.rides = new Map();
  }
  /** Something lies on the way from s0 to s1, d0 to d1 (gives back its handle for open()). */
  block(s0, s1, d0, d1) { const w = { s0, s1, d0, d1 }; this.walls.push(w); this._close(Math.floor(s0 / DS) - 1, Math.ceil(s1 / DS) + 1); return w; }
  open(w) { this.walls.splice(this.walls.indexOf(w), 1); this._close(Math.floor(w.s0 / DS) - 1, Math.ceil(w.s1 / DS) + 1); }
  /** After a change between these rows: how far it is sideways to the next stone (free), and what each width sees of it. */
  _close(i0, i1) {
    const n = this.lanes; i1 = Math.min(i1, this.rows - 1); i0 = Math.max(0, i0);
    const stone = (i, j) => { if (this.shut[i * n + j]) return true; const s = i * DS, d = (j - this.mid) * DD; for (const w of this.walls) if (s >= w.s0 && s <= w.s1 && d >= w.d0 && d <= w.d1) return true; return false; };
    for (let i = i0; i <= i1; i++) this._beside(this.free, i, j => stone(i, j));
    this.views.forEach((V, k) => this._look(V, k, i0, i1));
  }
  /** How far it is in row i from each lane to the next closed one. */
  _beside(F, i, closed) { const n = this.lanes, r = i * n; let run = 0; for (let j = 0; j < n; j++) F[r + j] = run = closed(j) ? 0 : run + DD; run = 0; for (let j = n - 1; j >= 0; j--) { run = F[r + j] > 0 ? run + DD : 0; F[r + j] = Math.min(F[r + j], run); } }
  /** The way as one sees it who needs k lanes of room to each side, worked out backwards from the end. The ground between two stones is either open to her
   *  or closed right across: closed where she does not fit, and where there is no way on (the corner between a post and the water), so nobody puts her nose in there.
   *  free: how far it is to the next closed place.
   *  pen, the funnel: how far aside one in this lane has to go by the time she is there (0: straight on is fine). That is advice for choosing a lane and stops nobody. */
  _look(V, k, i0, i1) {
    const n = this.lanes, J = Math.round(this.half / DD), a = this.mid - J, b = this.mid + J, need = k * DD - 1e-9; const on = new Uint8Array(n); let ways = false;
    for (let i = Math.min(this.rows - 1, i1 + 1); i >= 0; i--) {
      const r = i * n, S = new Uint8Array(n).fill(1); let some = false;
      for (let j = 0, e; j < n; j = e + 1) {            // from stone to stone
        e = j; if (!this.free[r + j]) continue; let fits = false, way = !ways;
        for (; e < n && this.free[r + e]; e++) if (this.free[r + e] >= need) { fits = true; if (ways && !on[e]) way = true; }
        if (fits && way) { S.fill(0, j, e); some = true; }
      }
      this._beside(V.free, i, j => S[j]); const shut = j => V.free[r + j] < need;
      let run = 1e9, any = false; const out = new Float64Array(n); for (let j = a; j <= b; j++) { run = shut(j) ? run + DD : 0; out[j] = run; } run = 1e9; for (let j = b; j >= a; j--) { run = shut(j) ? run + DD : 0; out[j] = Math.min(out[j], run); if (out[j] > 9) out[j] = 0; }
      for (let j = a; j <= b; j++) { V.pen[r + j] = Math.max(out[j], i < this.rows - 1 ? V.pen[r + n + j] - this.o.funnel * DS : 0); if (V.pen[r + j] > 0) any = true; }
      for (let j = 0; j < n; j++) on[j] = shut(j) ? 1 : 0; ways = some;
      if (!any && i < i0) break;
    }
  }
  /** What one so wide sees; open to her is only where she fits even half a lane off the middle, so that what is open here never stops her there. */
  view(wide) {
    const k = Math.ceil(wide * FOLD / DD + .5), N = this.rows * this.lanes; let V = this.views[k]; if (!V) { V = this.views[k] = { free: new Float64Array(N), pen: new Float64Array(N) }; this._look(V, k, 0, this.rows - 1); } return V;
  }
  detour(s, d, V) { return V.pen[this.row(s) * this.lanes + this.lane(d)]; }
  row(s) { return clamp(Math.round(s / DS), 0, this.rows - 1); }
  lane(d) { return clamp(Math.round(d / DD) + this.mid, 0, this.lanes - 1); }
  /** How much room there is to the sides at (s, d): to the next stone, or in somebody's view to what is closed to her. */
  room(s, d, V = this) { const F = V.free, x = clamp(d / DD + this.mid, 0, this.lanes - 1.001), j = Math.floor(x), c = this.row(s) * this.lanes + j; return lerp(F[c], F[c + 1], x - j); }
  /** The least room from s0 to s1 in this lane. */
  along(s0, s1, d, V) { let m = this.room(s1, d, V); for (let s = s0; s < s1; s += DS * 2) m = Math.min(m, this.room(s, d, V)); return m; }
  cover(s, d) { return this.real[this.row(s) * this.lanes + this.lane(d)]; }
  /** The place (s, d) on the ground. */
  at(s, d) {
    const a = clamp(s / DS, 0, this.rows - 1.001), b = clamp(d / DD + this.mid, 0, this.lanes - 1.001), i = Math.floor(a), j = Math.floor(b), u = a - i, v = b - j, c = i * this.lanes + j, e = c + this.lanes;
    const f = A => (A[c] * (1 - v) + A[c + 1] * v) * (1 - u) + (A[e] * (1 - v) + A[e + 1] * v) * u; return [f(this.X), f(this.Y), f(this.Z)];
  }
  /** How a body so long rides over the ground: for each s of the middle lane which way her back is, and how far she is lifted so that no edge goes through her. */
  ride(len) {
    const key = Math.round(len * 100); let R = this.rides.get(key); if (R) return R;
    const hl = len / 2, w = Math.max(2, Math.round(hl / DS)), n = this.rows, M = [], ang = [];
    for (let i = 0; i < n; i++) M.push(this.at(i * DS, 0));
    // the way's own slope: the angle between a point half a body ahead and one half a body behind
    for (let i = 0; i < n; i++) { const a = M[Math.max(0, i - w)], b = M[Math.min(n - 1, i + w)]; ang.push(Math.atan2(b[1] - a[1], Math.hypot(b[0] - a[0], b[2] - a[2]))); }
    const A = blur1(ang, Math.max(1, w >> 1)), lift = new Float64Array(n);
    for (let i = 0; i < n; i++) {                       // every point of the way under her must lie under her belly's plane
      const c = Math.cos(A[i]), s = Math.sin(A[i]); let m = 0;
      for (let k = -w; k <= w; k++) { const q = M[clamp(i + k, 0, n - 1)], h = Math.hypot(q[0] - M[i][0], q[2] - M[i][2]) * Math.sign(k), y = q[1] - M[i][1]; if (Math.abs(h * c + y * s) <= hl) m = Math.max(m, -h * s + y * c); }
      lift[i] = m;
    }
    R = { A, lift: blur1(lift, Math.max(1, w >> 2)) }; this.rides.set(key, R); return R;
  }
  /** Her whole stand at (s, d): p the place under her, t ahead, l to her left, n up. */
  stand(s, d, len) {
    const R = this.ride(len), x = clamp(s / DS, 0, this.rows - 1.001), i = Math.floor(x), u = x - i, a = lerp(R.A[i], R.A[i + 1], u), up = lerp(R.lift[i], R.lift[i + 1], u);
    const e = Math.max(.06, len * .3), q = this.at(s + e, d), r = this.at(s - e, d); let hx = q[0] - r[0], hz = q[2] - r[2]; if (Math.hypot(hx, hz) < 1e-3) { const q2 = this.at(s + .6, d), r2 = this.at(s - .6, d); hx = q2[0] - r2[0]; hz = q2[2] - r2[2]; }
    const l = Math.hypot(hx, hz) || 1; hx /= l; hz /= l; const c = Math.cos(a), sn = Math.sin(a), t = [hx * c, sn, hz * c], left = [hz, 0, -hx], n = [-hx * sn, c, -hz * sn], p = this.at(s, d);
    return { p: [p[0] + n[0] * up, p[1] + n[1] * up, p[2] + n[2] * up], t, l: left, n };
  }
}
function even(P, ds) { const o = [P[0].slice()]; let rest = ds; for (let i = 1; i < P.length; i++) { const L = Math.hypot(P[i][0] - P[i - 1][0], P[i][1] - P[i - 1][1]); let at = rest; while (at <= L) { const k = at / L; o.push([lerp(P[i - 1][0], P[i][0], k), lerp(P[i - 1][1], P[i][1], k)]); at += ds; } rest = at - L; } return o; }
function blur(P, r) { return P.map((p, i) => { const m = Math.min(r, i, P.length - 1 - i); let x = 0, z = 0; for (let k = -m; k <= m; k++) { x += P[i + k][0]; z += P[i + k][1]; } return [x / (2 * m + 1), z / (2 * m + 1)]; }); }
function blur1(L, r) { const n = L.length, o = new Float64Array(n); for (let i = 0; i < n; i++) { let v = 0, c = 0; for (let k = -r; k <= r; k++) { const w = r + 1 - Math.abs(k); v += L[clamp(i + k, 0, n - 1)] * w; c += w; } o[i] = v / c; } return o; }

// ================================================================================================= the walkers
/** Every number of the march in one place. Times in seconds, shares without a unit. */
const RULES = {
  tick: .05,
  // keeping behind the one ahead
  near: .10,          // the least gap, in lengths of her own body
  headway: .16,       // and this many seconds of her own speed on top of it
  close: .45,         // seconds in which a gap too wide or too narrow is made good
  react: .16,         // seconds in which she takes on a new speed. The queue stays calm if headway >= react (see marching.md)
  far: .35,           // how much she goes by the one two ahead, not only by the next
  faster: 1.4, brake: 3.2,        // most she gains or loses, in her own cruising speeds a second
  catchUp: 1.12, alone: 1.0,      // nobody within `alone` blocks ahead: so much faster, to close up
  // choosing where to walk
  look: 1.1, least: .35,          // how far ahead she looks: seconds of her speed, and at least so many blocks
  think: 4,                       // she chooses anew every so many ticks (each at a tick of her own)
  step: .05,                      // lanes she weighs, so far apart
  shift: .10,                     // what a move aside of her own width costs
  detour: 2.2,                    // what a lane costs that runs into something, for each block she would have to go aside there
  middle: .10,                    // what walking at the very edge of the way costs
  stay: .07,                      // how much better another lane has to be
  tight: .10,                     // what it costs to walk with no air beside her
  spin: 4,                        // how fast a small one turns, radians a second; one longer than .28 blocks turns that much slower
  aside: .55, turn: .22,          // most she goes aside, in her own forward speed; seconds to get there
  let: .3,                        // how much she lets in one beside her who wants into her lane
  creep: .60,                     // standing in a crowd she can still sidle, in cruising speeds
  // bodies that touch
  push: 7, air: 1.12,             // how hard they slide apart, and how much wider than her body she would like it
  // over a big one who stands or crawls
  over: 1.6, patience: .5,        // she must be so many times longer; seconds of being held up
  // the legs
  slowest: 1.6,                   // the slowest stride there is, in strides of her cruising beat: slower than that she takes shorter steps, not slower ones
  owe: .22,                       // standing, she steps again when her feet are so far from under her (in strides), and then stands with all six down
};

class March {
  constructor(trail, rules = {}, dice = 1) { this.trail = trail; this.R = Object.assign({}, RULES, rules); this.all = []; this.t = 0; this.n = 0; this.seed = dice; this.longest = 0; }
  dice() { this.seed = (this.seed * 16807) % 2147483647; return this.seed / 2147483647; }
  /** b: {len, wide, high: her body; cruise: blocks a second; stride: [[speed, blocks a stride], ...]; s, d: where she begins;
   *  first (true: she feels her way, nobody before her); lane: she likes to walk there (the queen: the middle); post: {s, d, turn}: leaves the stream there and stands; keep: {who, s, d}: stays at that place beside another} */
  add(b) {
    const a = Object.assign({ id: this.all.length, s: 0, d: 0, v: b.cruise * .6, u: 0, aim: b.d ?? 0, beat: this.dice(), mood: 1, z: 0, layer: 0, held: 0, state: 'walk', twist: 0 }, b);
    a.r = this.dice(); a.mass = a.len * a.wide; this.longest = Math.max(this.longest, a.len); this.all.push(a); return a;
  }
  walking() { return this.all.filter(a => a.state !== 'gone'); }

  step() {
    const R = this.R, T = this.trail, dt = R.tick, L = this.line = this.walking(); for (const a of L) { a.nose = a.s + a.len / 2 + (a.front || 0); a.sees = T.view(a.wide); }      // front: how far what she carries sticks out ahead of her
    L.sort((a, b) => b.nose - a.nose || a.id - b.id); const n = L.length;
    for (let i = 0; i < n; i++) L[i].at = i;
    for (const a of L) { a.s0 = a.s; a.d0 = a.d; a.twist0 = a.twist; a.beat0 = a.beat; a.z0 = a.z; }
    for (let i = 0; i < n; i++) {
      const a = L[i]; if (a.state === 'act') { this._act(a); continue; } if (a.state === 'post') { a.v = 0; a.u = 0; a.want = 0; this._stand(a); continue; }
      a.top = this._top(a);
      if ((this.n + a.id) % R.think === 0 || a.v < a.top * .3) this._choose(a, i);
      a.want = this._pace(a, i);
    }
    for (const a of L) if (a.state === 'walk') { a.v = Math.max(0, a.v + clamp((a.want - a.v) / R.react, -R.brake * a.cruise, R.faster * a.cruise) * dt); }
    for (let i = 0; i < n; i++) if (L[i].state === 'walk') this._aside(L[i], i);
    for (const a of L) {
      if (a.state !== 'walk') continue;
      const real = T.cover(a.s, a.d); a.s += a.v * dt / real; a.d += a.u * dt;
      this._over(a);
      const lean = Math.atan2(a.u, Math.max(a.v, a.cruise * .35)) * Math.min(1, .25 / a.len), most = Math.min(R.spin, R.spin * .28 / a.len) * dt, turn = clamp(lean - a.twist, -most, most); a.twist += turn;
      beat(a, Math.hypot(a.v, a.u) * dt + Math.abs(turn) * a.len * .35, dt, R);    // her legs: only from the ground she covers
      a.wait = a.post && !a.post.left && a.v < a.cruise * .15 && Math.abs(a.d - a.post.d) < .15 ? (a.wait || 0) + dt : 0;      // held up out there by another at her post: then here will do
      if (a.post && !a.post.left && (a.wait > 1 || Math.abs(a.s - a.post.s) < a.len * .3 && Math.abs(a.d - a.post.d) < .05)) { a.post.s = a.s; a.state = 'post'; a.since = this.t; a.turned = a.twist; }
      if (a.s >= T.length - .02) a.state = 'gone';
    }
    this.t += dt; this.n++;
  }
  /** She stands at her post: turns to face outwards; her legs step for the turn. */
  _stand(a) { const e = a.post.turn - a.twist, k = clamp(e, -1.6 * this.R.tick, 1.6 * this.R.tick); a.twist += k; beat(a, Math.abs(k) * a.len * .45, this.R.tick, this.R); }
  /** For so many seconds somebody else moves her (a scene made by hand): where(seconds since) -> {s, d, twist}. The others go round her; then she walks on at speed v. */
  act(a, seconds, where, v) { a.state = 'act'; a.scene = { t0: this.t, seconds, where, v: v ?? a.cruise }; a.layer = 0; a.z = 0; return a; }
  _act(a) {
    const c = a.scene, t = this.t + this.R.tick - c.t0, p = c.where(Math.min(t, c.seconds)), dt = this.R.tick; a.v = Math.max(0, (p.s - a.s) / dt); a.u = (p.d - a.d) / dt; a.s = p.s; a.d = p.d; a.twist = p.twist || 0; a.want = a.v; beat(a, Math.hypot(a.v, a.u) * dt, dt, this.R);
    if (t >= c.seconds) { a.state = c.then || 'walk'; a.since = this.t; a.turned = a.twist; a.v = c.v; a.u = 0; a.aim = clamp(a.d, -this.trail.half * .8, this.trail.half * .8); a.acted = this.t; }
  }
  /** Back into the stream. */
  release(a) { if (a.post) a.post.left = true; if (a.state === 'post') { a.state = 'walk'; a.v = 0; } a.aim = clamp(a.d, -this.trail.half * .6, this.trail.half * .6); }

  /** Is it time to leave the stream for her post? Not where the side of the way is closed (on a bridge). */
  _out(a) {
    if (!a.post || a.post.left || a.post.s - a.s > 1.2) return false; const T = this.trail, d = Math.sign(a.post.d) * (T.half - a.wide / 2);
    if (Math.abs(a.d) < T.half - a.wide / 2) for (let s = a.s; s < a.post.s + .2; s += .1) if (T.room(s, d) <= 0) return false; return true;
  }
  /** The speed she would walk if nobody were there. */
  _top(a) {
    let v = a.cruise * a.mood; if (a.keep && a.keep.who.state === 'gone') a.keep = null;
    if (a.post && !a.post.left && a.s > a.post.s + .12) {                          // the crowd carried her past her post: the next free place further on
      let s = a.s + 1; const side = Math.sign(a.post.d); while (this.all.some(b => b !== a && b.post && !b.post.left && b.state !== 'gone' && Math.sign(b.post.d) === side && Math.abs(b.post.s - s) < a.len * 1.6)) s += .2;
      a.post = s < this.trail.length - 1.5 ? Object.assign({}, a.post, { s }) : null;
    }
    if (a.keep) { const e = (a.keep.who.s + a.keep.s) - a.s; v = Math.min(v * 1.2, Math.max(a.nose > a.keep.who.nose ? a.keep.who.cruise * .7 : 0, a.keep.who.v + e * 1.2)); }      // beside another: her speed, and a little more or less to be at the place; whoever is before her never stands, or the two would wait for each other
    if (a.post && !a.post.left) { const e = a.post.s - a.s; if (e < .5) v = Math.min(v, Math.max(.12 * a.cruise, e * 1.6)); }
    return v;
  }
  /** Is b in her way if she walks in lane d? 0 no, 1 yes, between: brushes her. */
  _covers(a, d, b, bd) { const w = (a.wide + b.wide) / 2; return clamp((w - Math.abs(d - bd)) / (w * .3)); }
  /** The speed that keeps a good distance g from one ahead who goes at vb. */
  _behind(a, g, vb) { const R = this.R; return Math.max(0, vb + (g - R.near * a.len - R.headway * a.v) / R.close); }
  _sees(a, b) { return a.layer === b.layer && !(a.carriedBy || b.carriedBy); }

  /** Which lane: she weighs every one she could reach by how fast she could go there, how far it is and how crowded. */
  _choose(a, i) {
    const R = this.R, T = this.trail, L = this.line, far = Math.max(R.least + a.len * .5, a.top * R.look), hw = a.wide / 2, near = [];
    for (let k = i - 1; k >= 0 && L[k].s - a.s < far + this.longest; k--) if (this._sees(a, L[k])) near.push(L[k]);
    for (let k = i + 1; k < L.length && a.s - L[k].s < this.longest + .3; k++) if (this._sees(a, L[k])) near.push(L[k]);
    const wide = a.keep ? Math.max(hw, Math.min(T.half, T.room(a.keep.who.s + a.keep.s, 0))) - hw : 0, home = a.keep ? clamp(a.keep.who.d + a.keep.d, -wide, wide) : this._out(a) ? a.post.d : a.lane ?? null;
    let best = null, top = -1e9; const try_ = d => {
      let v = a.top, cost = 0;
      if (home !== null && Math.abs(home) > T.half - hw && a.post) { /* on her way out to her post: beyond the edge */ }
      else {                                            // closed places ahead in this lane: like somebody who stands there
        const step = DS * 2; for (let x = 0; x < far; x += step) if (T.room(a.nose + x, d, a.sees) < hw) { v = Math.min(v, a.top * Math.max(0, x - DS * 2) / far); cost += .5 * (1 - x / far); break; }
        const p = T.detour(a.nose, d, a.sees); cost += R.detour * p + (p > 0 ? .05 : 0);
      }
      let air = 1;
      for (const b of near) {
        const gap = Math.abs(b.s - a.s) - (a.len + b.len) / 2 - (b.s > a.s ? a.front || 0 : b.front || 0), on = this._covers(a, d, b, b.state === 'post' ? b.d : lerp(b.d, b.aim, .5));
        if (gap < R.near * a.len * .5) {                // beside her: that lane is taken, and so is what lies behind it
          if (on > 0) cost += .9 * on; else if ((b.d - a.d) * (b.d - d) < 0) cost += .8;
          const c = (Math.abs(d - b.d) - (a.wide + b.wide) / 2) / a.wide; air = Math.min(air, clamp(c * 2));
        } else if (b.s > a.s) { if (on > 0 && gap < far) v = Math.min(v, lerp(a.top, this._behind(a, gap, Math.max(0, b.v)), on * clamp(1.3 - gap / far))); }
        else if (on > 0 && Math.abs(d - a.d) > .02 && gap < R.headway * b.v + (b.v - a.v) * .6) cost += .35 * on;       // she would cut in before one who comes up quickly
      }
      const pull = home === null ? R.middle * Math.pow(d / T.half, 2) : 1.6 * Math.min(1, Math.abs(d - home) / .3);
      const score = v / Math.max(.02, a.cruise) - cost - R.shift * Math.abs(d - a.d) / a.wide - pull - R.tight * (1 - air) + (Math.abs(d - a.aim) < R.step * .6 ? R.stay : 0);
      if (score > top) { top = score; best = d; }
    };
    const lim = home !== null && a.post ? T.o.side - .05 : T.half - hw;
    try_(clamp(a.aim, -lim, lim)); for (let d = -lim; d <= lim + 1e-9; d += R.step) try_(d);
    if (home === null || !a.post) for (let k = 0; k < T.lanes; k++) {        // it is tight there: exactly to the middle of the gap, however far; half way there she would stand before it for ever
      let here = 9, l = 9, r = 9; for (let x = 0; x < .3; x += DS * 2) { const s = a.nose + x; here = Math.min(here, T.room(s, best, a.sees)); l = Math.min(l, T.room(s, best + DD / 2, a.sees)); r = Math.min(r, T.room(s, best - DD / 2, a.sees)); }
      if (here >= hw || Math.max(l, r) <= here) break; best += l > r ? DD / 2 : -DD / 2;
    }
    a.aim = best;
  }
  /** How fast. THE RULE OF THE MARCH: everybody minds only those whose nose is ahead of her own, never those behind. So the first is always free to go,
   *  the second once the first has gone, and so on: no knot can last, however many there are and however narrow it is.
   *  Somebody ahead counts if she is in the way now, or will be: if the two are on their way to lanes that lie over each other. */
  _pace(a, i) {
    const R = this.R, T = this.trail, L = this.line; let want = a.top, seen = 0, clear = 9; a.lead = null; a.gate = false;
    for (let k = i - 1; k >= 0 && seen < 8; k--) {
      const b = L[k]; if (b.nose - a.nose > R.alone + this.longest) break; if (!this._sees(a, b)) continue;
      const g = b.s - b.len / 2 - a.nose, now = this._covers(a, a.d, b, b.d), stands = b.state === 'post' || b.state === 'act';
      const then = stands ? this._covers(a, a.aim, b, b.d) : Math.max(this._covers(a, a.aim, b, b.aim), (b.d - a.d) * (b.aim - a.aim) < 0 ? 1 : 0);
      const on = Math.max(now, then * (g > 0 ? .75 : R.let)); if (on <= 0) continue; seen++;
      if (now > 0 && g < clear) clear = Math.max(0, g);
      if (now > 0 && then <= 0 && g < -Math.min(a.len, b.len) * .5) continue;       // side by side and brushing, but going apart: nobody brakes
      const vb = b.lead && b.lead.v < b.v ? lerp(b.v, b.lead.v, R.far) : b.v, w = lerp(a.top, Math.max(g < 0 ? vb * .5 : 0, this._behind(a, g, vb)), on);
      if (w < want) { want = w; a.lead = b; }
    }
    if (!a.first && !a.keep && !a.post && clear > R.alone) want = Math.min(a.top * R.catchUp, want * R.catchUp);
    const caught = T.room(a.s, a.d, a.sees) <= 0;                                         // something came down where she is: she just walks out of it
    if (!caught && !(a.post && Math.abs(a.d) > T.half - a.wide)) for (let x = DS; x < Math.max(.1, a.v * .8); x += DS * 2) if (T.room(a.nose + x, a.d, a.sees) < a.wide * FOLD) { want = Math.min(want, Math.max(0, x - DS * 2) / .35); a.gate = true; break; }
    return want;
  }
  /** How far aside: towards the lane she chose. Whoever is ahead of her stops her there, or slides her off if they touch; one behind her has to give way herself. */
  _aside(a, i) {
    const R = this.R, T = this.trail, L = this.line, dt = R.tick; let push = 0, stop0 = -9, stop1 = 9;
    const meet = (b, ahead) => {
      if (!this._sees(a, b)) return; const f = Math.abs(b.s - a.s), len = (a.len + b.len) / 2; if (f > len) return;
      const w = (a.wide + b.wide) / 2, x = a.d - b.d, side = x === 0 ? (a.id < b.id ? 1 : -1) : Math.sign(x), over = w * (a.gate && b.gate ? 1 : R.air) - Math.abs(x),      // two whom the stone holds up do not ask each other for air
        k = clamp((len - f) / (len * .25)), fixed = b.state === 'post' || b.state === 'act';
      if (over > 0 && (ahead || fixed || !a.gate)) push +=        // (one who has to find the gap before her is not shoved off it from behind)
        side * over * k * (fixed ? 1 : b.mass / (a.mass + b.mass) * (ahead ? 1 : .35)) * R.push;
      if ((ahead || fixed) && f < len * .92) { if (side > 0) stop0 = Math.max(stop0, b.d + w * .9); else stop1 = Math.min(stop1, b.d - w * .9); }
    };
    for (let k = i - 1; k >= 0 && L[k].nose - a.nose < this.longest; k--) meet(L[k], true);
    for (let k = i + 1; k < L.length && a.nose - L[k].nose < this.longest; k++) meet(L[k], false);
    const most = Math.max(R.aside * a.v, R.creep * a.cruise), go = clamp((clamp(a.aim, stop0, Math.max(stop0, stop1)) - a.d) / R.turn * .7, -most, most) + clamp(push, -most * 1.3, most * 1.3);
    a.u += clamp(go - a.u, -a.cruise * 6 * dt, a.cruise * 6 * dt);
    if (!(a.post && Math.abs(a.d) > T.half - a.wide * .8)) {                       // never into what is closed
      // her whole length counts, up to where her nose comes to rest if she brakes now
      const tail = a.s - a.len / 2, tip = a.nose + a.v * R.react, to = T.along(tail, tip, a.d + a.u * dt, a.sees); if (to < a.wide * FOLD + DD / 4 && to < T.along(tail, tip, a.d, a.sees)) a.u = 0;      // (a hair more than the brake asks for: whoever is in a gap can always walk on)
      if (T.room(a.s, a.d) < a.wide * .35) { const l = T.room(a.s, a.d + DD * 2), r = T.room(a.s, a.d - DD * 2); if (l !== r) a.u = (l > r ? 1 : -1) * most; }
    }
  }
  /** Held up for a while behind a much bigger one who stands or crawls: over her. */
  _over(a) {
    const R = this.R, dt = R.tick;
    if (!a.layer) {
      const b = a.lead, slow = b && b.len > a.len * R.over && b.v < a.cruise * .6 && a.v < a.cruise * .6 && b.s - a.s - (a.len + b.len) / 2 < a.len * .5;
      a.held = slow ? a.held + dt : Math.max(0, a.held - dt); if (a.held > R.patience * (.6 + .8 * a.r) && a.climbs !== false) { a.layer = 1; a.held = 0; }
    }
    let under = 0; if (a.layer) for (const b of this.line) if (b !== a && !b.layer && b.len > a.len * 1.2) under = Math.max(under, this._back(a, b));
    if (a.layer && under < .004) { a.held += dt; if (a.held > .15) { a.layer = 0; a.held = 0; } } else if (a.layer) a.held = 0;
    a.zv = (a.zv || 0) + ((under - a.z) * 160 - 24 * (a.zv || 0)) * dt * .5; a.z = Math.max(0, a.z + a.zv * dt);
    if (a.layer) a.z = Math.max(a.z, under * .7);
  }
  /** How high b's back is where a walks. */
  _back(a, b) { const f = Math.abs(a.s - b.s) - b.len / 2, l = Math.abs(a.d - b.d) - b.wide / 2; return b.high * soft(1 - (f + a.len * .1) / (a.len * .5)) * soft(1 - l / (a.wide * .8)); }
}

// ================================================================================================= the legs
/** How far one stride takes her at this speed: a table (speed, blocks), straight between its lines. */
function strideAt(a, v) { const S = a.stride; if (v <= S[0][0]) return S[0][1]; for (let i = 1; i < S.length; i++) if (v < S[i][0]) return lerp(S[i - 1][1], S[i][1], (v - S[i - 1][0]) / (S[i][0] - S[i - 1][0])); return S[S.length - 1][1]; }
/** Her beat goes on by the ground she covered (go). Very slow: shorter steps, not slower ones. Standing: she sets down what is in the air, and then keeps still. */
function beat(a, go, dt, R) {
  const least = dt * a.cruise / strideAt(a, a.cruise) / R.slowest, full = go / strideAt(a, go / dt); a.owed = (a.owed || 0) + full;
  if (full >= least) { a.beat += full; a.owed = 0; return; }
  const u = (a.beat % .5 + .5) % .5, all = u < DOWN - .5;                        // a short while in every half stride all six are down
  if (all && a.owed < R.owe) return;                                             // all six down and none far from where it belongs: she stands
  const was = Math.floor(a.beat * 2); a.beat += least; if (Math.floor(a.beat * 2) !== was) { a.owed = Math.max(0, a.owed - R.owe); a.beat = Math.min(a.beat, Math.floor(a.beat * 2) / 2 + (DOWN - .5) * .5); }
}
const DOWN = .58, TRIPOD = [0, .5, 0, .5, 0, .5];         // the part of a stride a foot is down; whose turn it is: left front, middle, hind, right front, middle, hind
/** Six feet. home: [[ahead, left], ...] in blocks, where each stands under her; lift: how high a step is. go() as often as one draws (the more often the finer); from() after she was moved by somebody else. */
class Legs {
  constructor(trail, home, lift) { this.T = trail; this.home = home; this.lift = lift; this.feet = null; }
  /** Where on the ground foot k would stand if her middle were at (s, d) and she were turned by twist. Never in a hole: then nearer to her. */
  spot(k, s, d, twist) {
    const [f, l] = this.home[k], c = Math.cos(twist), n = Math.sin(twist); let q = 1;
    for (; q > .15; q -= .15) if (!(this.T.shut[this.T.row(s + (f * c - l * n) * q) * this.T.lanes + this.T.lane(d + (l * c + f * n) * q)] & 1)) break;
    return this.T.at(s + (f * c - l * n) * q, d + (l * c + f * n) * q);
  }
  from(w) { this.feet = this.home.map((_, k) => { const p = this.spot(k, w.s, w.d, w.twist); return { p, a: p, up: 0, n: Math.floor(w.beat + TRIPOD[k]) }; }); }
  /** w: {s, d, twist, beat, v, u, stride}: how she is now. Gives the six places. */
  go(w) {
    if (!this.feet) this.from(w);
    const L = w.stride, fast = Math.max(1e-4, Math.hypot(w.v, w.u));
    return this.feet.map((f, k) => {
      const x = w.beat + TRIPOD[k], n = Math.floor(x), u = x - n;
      if (u <= DOWN) { if (f.n < n) { f.p = f.to || this.spot(k, w.s, w.d, w.twist); f.a = f.p; f.to = null; f.n = n; } f.up = 0; return f.p; }                // down: it stays where it is
      if (!f.to) f.a = f.p;                                                       // it leaves the ground here
      const e = (u - DOWN) / (1 - DOWN), rest = (1 - u + DOWN / 2) * L * Math.min(1, fast / (w.least || 1e-9));                    // it lands where it will be under her in the middle of its next stand
      if (!f.to || e < .8) f.to = this.spot(k, w.s + rest * w.v / fast, w.d + rest * w.u / fast, w.twist); f.n = n;
      const g = e * e * (3 - 2 * e), h = this.lift * Math.pow(Math.sin(Math.PI * e), 1.3) * (.4 + .6 * clamp(Math.hypot(f.to[0] - f.a[0], f.to[1] - f.a[1], f.to[2] - f.a[2]) / (L * .5))); f.up = h;
      const over = Math.max(0, f.to[1] - f.a[1]), under = Math.max(0, f.a[1] - f.to[1]);        // up a step: first up, then on; down a step: first on, then down
      const y = lerp(f.a[1], f.to[1], over > .02 ? soft(e * 1.5) : under > .02 ? soft(e * 1.5 - .5) : g);
      f.p2 = [lerp(f.a[0], f.to[0], g), y + h, lerp(f.a[2], f.to[2], g)]; return f.p2;
    });
  }
}

const MARCH = { Trail, March, RULES, strideAt, Legs, DOWN, TRIPOD, clamp, soft, lerp, DS, DD };
if (typeof module !== 'undefined') module.exports = MARCH;
