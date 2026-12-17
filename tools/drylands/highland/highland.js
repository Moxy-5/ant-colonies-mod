// The highland's one sculpting rule, shared by the measuring and the page. Every answer comes from the spot's own climate
// (inland, humidity, river line), so in the game any chunk could work it out alone, in any order.
//  land : 70 + UP * ramp(inland) on dry land, inland and dryness averaged over a ring SPREAD wide so the climb is long;
//         on the way up it stands in broken ledges (BETWEEN 1 and 2)
//  river: holds level, then drops BIG at a granite ledge, then CASCADES small steps down its gorge, then the next ledge
(function (r, m) { if (typeof module === 'object') module.exports = m(); else r.Highland = m(); })(this, () => {
  const clamp = (v, a, b) => v < a ? a : v > b ? b : v, sm = (a, b, x) => { const t = clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); };
  const hash = (x, y, s) => { let n = Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(s | 0, 1442695041); n = Math.imul(n ^ (n >>> 13), 1274126177); return ((n ^ (n >>> 16)) >>> 0) / 4294967295; };
  const noise = (x, z, s) => { const i = Math.floor(x), j = Math.floor(z), f = x - i, g = z - j, u = f * f * (3 - 2 * f), v = g * g * (3 - 2 * g); const a = hash(i, j, s), b = hash(i + 1, j, s), c = hash(i, j + 1, s), d = hash(i + 1, j + 1, s); return (a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v; };
  const fbm = (x, z, s) => noise(x, z, s) * .55 + noise(x * 2.03, z * 2.03, s + 1) * .3 + noise(x * 4.1, z * 4.1, s + 2) * .15;
  const DEF = {up: 32, big: 10, small: 2, width: 11, spread: 320, between: 1};
  const ramp = (a, b, x) => { const t = clamp((x - a) / (b - a), 0, 1), e = .12; return t < e ? t * t / (2 * e * (1 - e)) : t > 1 - e ? 1 - (1 - t) * (1 - t) / (2 * e * (1 - e)) : (t - e / 2) / (1 - e); }; // an even climb with soft ends
  const G = 4; // the climate is worked out every 4 blocks and drawn smooth between
  function cubic(a, n, x, y) { // Catmull-Rom on the 32 block grid
    const i = Math.floor(x), j = Math.floor(y), fx = x - i, fy = y - j, w = t => [(-t + 2 * t * t - t * t * t) / 2, (2 - 5 * t * t + 3 * t * t * t) / 2, (t + 4 * t * t - 3 * t * t * t) / 2, (t * t * t - t * t) / 2], wx = w(fx), wy = w(fy); let s = 0;
    for (let p = 0; p < 4; p++) for (let q = 0; q < 4; q++) s += wx[p] * wy[q] * a[clamp(i + p - 1, 0, n - 1) * n + clamp(j + q - 1, 0, n - 1)];
    return s;
  }
  const dryness = h => 1 - ramp(-.39, .13, h), wetness = h => sm(-.02, .12, h);
  /** The river's level over 70 where the land along its middle stands `l` up: the sawtooth that makes ledges and gorges. */
  function level(l, o) {
    if (l < 0) return 2 * Math.ceil(l / 2);
    const t = o.big + 2 * o.small, k = Math.floor(l / t), r = l - k * t; // r: how far the land stands over this gorge's foot
    return k * t + 2 * Math.min(o.small, Math.floor(r / (t / (o.small + 1))));
  }
  /** Inland and dryness averaged over the ring round each spot, on the wide 32 block grid (d.wide: {n, c, h, at: its cells before the corner}). */
  function averaged(d, R) {
    const {n, at, c, h} = d.wide, m = n - 2 * at + 4, out = {n: m, c: new Float32Array(m * m), h: new Float32Array(m * m)}, ring = [[0, 0]];
    if (R) for (const [r, k] of [[R / 2, 6], [R, 10]]) for (let q = 0; q < k; q++) ring.push([Math.cos(q / k * 6.2832 + r) * r / 32, Math.sin(q / k * 6.2832 + r) * r / 32]);
    for (let i = 0; i < m; i++) for (let j = 0; j < m; j++) for (const [a, b] of ring) { const u = i + at - 2 + a, v = j + at - 2 + b; out.c[i * m + j] += cubic(c, n, u, v) / ring.length; out.h[i * m + j] += cubic(h, n, u, v) / ring.length; }
    return out;
  }
  /** The land of the way up: long benches and broken granite ledges about 3 high, with easy ramps where a ledge gives out. */
  function ledges(x, z, l, o) {
    if (!o.between || l < 2 || l > o.up * .97) return l;
    const p = 6, v = l + (noise(x * .13, z * .13, 141) - .5) * 1.3 + (noise(x * .03, z * .03, 142) - .5) * 4, k = Math.floor(v / p), f = v / p - k, there = sm(.40, .56, noise(x * .021, z * .021, 143)) * sm(2, 6, l) * sm(1, .86, l / o.up) * (o.between === 2 ? 1 : .9);
    return l + there * (3 * (f > .5 ? 1 - f : -f));
  }
  function make(d, opt) { // d: {n, c, h, w} on 32 block cells; the world is (n-5)*32 across
    const o = {...DEF, ...opt}, CELL = d.cell || 32, S = (d.n - 5) * CELL, M = S / G + 3, f = {}, mean = averaged(d, o.spread); for (const k of ['c', 'h', 'w', 'L', 'gx', 'gz', 'steppe']) f[k] = new Float32Array(M * M);
    let peak = .2; for (let i = 0; i < M; i++) for (let j = 0; j < M; j++) { const x = 2 + (i - 1) * G / CELL, y = 2 + (j - 1) * G / CELL, k = i * M + j;
      f.c[k] = cubic(d.c, d.n, x, y); f.h[k] = cubic(d.h, d.n, x, y); f.w[k] = cubic(d.w, d.n, x, y); const t = cubic(d.t, d.n, x, y);
      const a = 2 + (i - 1) * G / 32, b = 2 + (j - 1) * G / 32; f.L[k] = ramp(-.02, .90, cubic(mean.c, mean.n, a, b)) * dryness(cubic(mean.h, mean.n, a, b)); peak = Math.max(peak, f.L[k]);
      const thorn = Math.min(t - .30, f.h[k] + .24), flats = -.32 - f.h[k]; f.steppe[k] = Math.min(f.c[k] - .40, (.02 - f.h[k]), -thorn, -flats); }
    for (let k = 0; k < M * M; k++) f.L[k] = f.L[k] / peak * o.up - 7 * wetness(f.h[k]); // this land's own highest ground stands UP high
    for (let i = 1; i < M - 1; i++) for (let j = 1; j < M - 1; j++) { const k = i * M + j; f.gx[k] = (f.w[k + M] - f.w[k - M]) / (2 * G); f.gz[k] = (f.w[k + 1] - f.w[k - 1]) / (2 * G); }
    const at = (a, x, z) => { const u = clamp(x / G + 1, 0, M - 1.001), v = clamp(z / G + 1, 0, M - 1.001), i = u | 0, j = v | 0, p = u - i, q = v - j, k = i * M + j; return (a[k] * (1 - p) + a[k + M] * p) * (1 - q) + (a[k + 1] * (1 - p) + a[k + M + 1] * p) * q; };
    const ground = new Int16Array(S * S), water = new Int16Array(S * S), away = new Float32Array(S * S).fill(999), foam = new Uint8Array(S * S), kind = new Uint8Array(S * S), T = o.big + 2 * o.small;
    for (let x = 0; x < S; x++) for (let z = 0; z < S; z++) {
      const i = x * S + z, L = at(f.L, x, z), w = at(f.w, x, z), gx = at(f.gx, x, z), gz = at(f.gz, x, z), g = Math.max(Math.hypot(gx, gz), .0009), dist = w / g;
      let swell = (fbm(x * .012, z * .012, 29) - .5) * 4.4 + (noise(x * .035, z * .035, 43) - .5) * 1.5, land = 70 + ledges(x, z, L, o);
      if (Math.abs(dist) < 70) {
        const cx = x - dist * gx / g, cz = z - dist * gz / g, tx = -gz / g, tz = gx / g;
        const l0 = at(f.L, cx, cz), lu = at(f.L, cx + tx * 14, cz + tz * 14), ld = at(f.L, cx - tx * 14, cz - tz * 14), fall = Math.abs(lu - ld) / 28;
        // a river runs broad where its land is flat: its source lake on the crown, and a lake where two streams meet in a dip
        let half = o.width / 2 + (noise(cx * .05, cz * .05, 61) - .5) * 2.4 + 9 * sm(.022, .004, fall) * sm(1, 4, l0 + 3);
        const a = Math.abs(dist), bow = fall * 3.2 * (1 - Math.min(1, (a / half) ** 2)) , l = l0 - bow * .8 + (noise(x * .5, z * .5, 71) - .5) * fall * 1.6; // the lip bows upstream and is ragged
        const r = ((l % T) + T) % T, under = l >= 0 && fall > .004 ? (T - r) / fall : 999; // blocks down from the great ledge above
        const pool = under < 60 ? sm(20, 7, under) : 0; half += pool * o.big * .55;
        const W = 69 + level(l, o), e = a - half, river = l0 > -8;
        if (river) {
          away[i] = e;
          if (e < 0) {
            const deep = Math.max(1, Math.round((pool ? 2 + pool * 3 : 2) * Math.min(1, -e / 2.2 + .35)));
            water[i] = W; ground[i] = W - deep; kind[i] = 1;
            const rock = noise(x * .21, z * .21, 83), calm = pool < .05 && fall < .2;
            if (calm && rock > .83 && a > half * .25) { ground[i] = W + (rock > .9 ? 1 : 0); water[i] = 0; kind[i] = 2; }
            continue;
          }
          const top = land + swell * sm(6, 34, e), depth = top - (W + 1);
          // the gorge: a ledge to walk by the water, then walls in benches, steeper the deeper it is
          const apron = 1.6 + 2.2 * noise(x * .08, z * .08, 91); let y;
          if (depth > 1.2) { const out = Math.max(0, e - apron), bench = 4 + 2 * noise(cx * .03, cz * .03, 97), run = 2.4 + 2.6 * noise(x * .045, z * .045, 99) + (3 - Math.min(3, depth / 4)) , up = (out / run), stair = Math.floor(up) + Math.min(1, (up % 1) * 4); y = W + 1 + Math.min(depth, stair * bench * (depth > 5 ? 1 : .5)); }
          else y = W + 1 + (top - W - 1) * sm(1.5, 16, e);
          ground[i] = Math.round(y); kind[i] = e < 5 || (depth > 1.2 && y < top - .6) ? 3 : 0; continue;
        }
      }
      ground[i] = Math.round(land + swell);
    }
    const falls = []; // where water stands over lower water: the falls' faces, and the foam at their feet
    const push = (x, z, t) => { const i = x * S + z; if (x >= 0 && z >= 0 && x < S && z < S && water[i]) foam[i] = Math.max(foam[i], t); };
    for (let x = 1; x < S - 1; x++) for (let z = 1; z < S - 1; z++) { const i = x * S + z; if (!water[i]) continue;
      for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const k = (x + a) * S + z + b; if (water[k] && water[k] < water[i]) { const drop = water[i] - water[k]; falls.push([x, z, a, b, water[i], water[k]]); const R = Math.min(9, 2 + drop * .7) | 0; for (let p = -R; p <= R; p++) for (let q = -R; q <= R; q++) { const n = Math.hypot(p, q); if (n <= R && x + a + p >= 0 && x + a + p < S && z + b + q >= 0 && z + b + q < S && water[(x + a + p) * S + z + b + q] === water[k]) push(x + a + p, z + b + q, 255 * (1 - n / (R + 1))); } } } }
    return {S, o, ground, water, away, foam, kind, falls, at, f, T};
  }
  return {make, level, sm, noise, fbm, hash, clamp, DEF};
});
