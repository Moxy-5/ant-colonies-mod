// The rocky steppe placed as a whole land of its own (2026-12-17, the user: about 750 blocks, rare, "its own rocky biome with its own
// river"; "running through other biomes is a good idea as its own river"). Planned, nothing in the game yet: docs/plans/highland.md, "The bigger steppes".
// The world is cut in squares SQUARE wide. Each looks for the best place in it where a whole steppe fits in savanna, the drier the better,
// and Minecraft's own river line runs through it; a square with no such place has none. So any chunk finds the same ones from the climate alone.
// Why it stands over the lands and is not cut out of them: the dry land comes in patches mostly 500 to 700 wide (Minecraft's humidity turns
// over about every 1,000 blocks), so a whole steppe fits in one at only 1 to 2 places in 100, and cut out of them it came in scraps.
//   node tools/drylands/highland/steppes.js [seed ...]   measures today's rule and this one on 12,800 by 12,800 blocks a seed
const H = require('./highland.js'), {sm, hash, clamp} = H;
const SQUARE = 2048, SMALL = 370, LARGE = 520;   // the squares; a steppe's radius
const UP = 32, IN = 260, OUT = 430;              // the rise: whole this far inside the edge, gone this far outside
const FAR = 1000, APART = 1500, RIVER_IN = 420, RIVER_MOST = 1800;  // the longest way a river runs outside its steppe; between two steppes' middles; the least and the most river in one
const WET = .05;                                 // humidity from which the savanna's own river has its water (half whole)
const FLATS = 2.5;                               // how much a place loses for standing on the deadwood flats (.7 took twice as much of them, for no more steppes)
const STEEP = 1 / 15;                            // how steeply the rise may climb away from the savanna's river or the sea
const savanna = v => v.t > .05 && v.t < .6 && v.h < .3 && v.c > -.05, dry = v => savanna(v) && v.h < .02;
const flats = v => v.h < -.32 && v.t > .09 && v.t < .56 && v.c > -.08, thorns = v => v.t > .30 && v.h > -.24 && v.h < .02;

/** A land's climate kept on a 16-block grid and drawn straight between, so looking twice costs nothing. */
function land(seed, f = require('./mcnoise.js')(seed)) {
  const kept = new Map(), at = (i, j) => { const k = i * 1048576 + j; let v = kept.get(k); if (!v) kept.set(k, v = f(i * 16, j * 16)); return v; };
  const w = (x, z) => { const i = Math.floor(x / 16), j = Math.floor(z / 16), p = x / 16 - i, q = z / 16 - j; return (at(i, j).w * (1 - p) + at(i + 1, j).w * p) * (1 - q) + (at(i, j + 1).w * (1 - p) + at(i + 1, j + 1).w * p) * q; };
  const soft = (x, z, k) => { const i = Math.floor(x / 16), j = Math.floor(z / 16), p = x / 16 - i, q = z / 16 - j; return (at(i, j)[k] * (1 - p) + at(i + 1, j)[k] * p) * (1 - q) + (at(i, j + 1)[k] * (1 - p) + at(i + 1, j + 1)[k] * p) * q; };
  return {soft, seed: Number(BigInt.asIntN(32, BigInt(seed))), at: (x, z) => at(Math.round(x / 16), Math.round(z / 16)), w};
}
/** How many blocks outside a steppe's edge a spot lies (under 0: inside): a round land with bays and points. */
function outside(s, x, z) {
  const a = H.fbm(x * .0042, z * .0042, s.salt) - .5, b = H.noise(x * .019, z * .019, s.salt + 7) - .5;
  return Math.hypot(x - s.x, z - s.z) - s.r * (1 + a * .62) - b * 34;
}
/** Minecraft's river line from a point on it, one way (side 1 or -1), a point every 8 blocks, till stop says so. */
function follow(L, x, z, side, stop) {
  const out = []; let hx = 0, hz = 0;
  for (let n = 0; n < 700; n++) {
    const gx = (L.w(x + 6, z) - L.w(x - 6, z)) / 12, gz = (L.w(x, z + 6) - L.w(x, z - 6)) / 12, g = Math.hypot(gx, gz) || 1e-9; let dx = -gz / g * side, dz = gx / g * side;
    if (n && dx * hx + dz * hz < -.5) return {p: out, round: true}; hx = dx; hz = dz; x += dx * 8; z += dz * 8;
    for (let k = 0; k < 3; k++) { const X = (L.w(x + 6, z) - L.w(x - 6, z)) / 12, Z = (L.w(x, z + 6) - L.w(x, z - 6)) / 12, q = X * X + Z * Z || 1e-9, o = clamp(L.w(x, z) / Math.sqrt(q), -6, 6) / Math.sqrt(q); x -= X * o; z -= Z * o; }
    out.push([x, z]); if (n > 30 && Math.hypot(x - out[0][0], z - out[0][1]) < 10) return {p: out, round: true}; if (stop(x, z, n)) break;
  }
  return {p: out, round: false};
}
/** The steppe's one river: born inside it by one edge, through it, out, and on as itself till it meets the savanna's river or dies out. */
function river(L, s) {
  let best = null;
  for (let a = -.5; a <= .5; a += .125) for (const way of [0, 1]) { // where the line crosses the middle
    let was = null; for (let k = -.5; k <= .5; k += .03) { const x = s.x + (way ? a : k) * s.r, z = s.z + (way ? k : a) * s.r, v = L.w(x, z); if (was && was[2] > 0 !== v > 0) { const d = Math.hypot(x - s.x, z - s.z); if (!best || d < best[2]) best = [x, z, d]; } was = [x, z, v]; }
  }
  if (!best) return null;
  const way = side => { let out = 0, met = false; const r = follow(L, best[0], best[1], side, (x, z) => { out = outside(s, x, z) > 0 ? out + 8 : 0; met = out > 0 && L.at(x, z).h > WET; return met || out > FAR; }); let n = r.p.length; while (n && !r.round && outside(s, ...r.p[n - 1]) > 0) n--; return {...r, met, in: n}; };
  const a = way(1), b = way(-1); if (a.round || b.round) return null;
  let down = a, up = b; if (b.met && (!a.met || b.p.length - b.in < a.p.length - a.in)) { down = b; up = a; }
  const inside = (up.in + down.in) * 8; if (inside < RIVER_IN || inside > RIVER_MOST) return null;
  // its source stands a little inside the far edge; with no river to run to it dies out on the plain in a pool
  const p = [...up.p.slice(0, Math.max(4, up.in - 8)).reverse(), [best[0], best[1]], ...(down.met ? down.p : down.p.slice(0, down.in + 40 + Math.floor(hash(s.x, s.z, 5) * 40)))];
  return {p, met: down.met, inside, beyond: (down.met ? down.p.length - down.in : Math.min(down.p.length - down.in, 60)) * 8};
}
/** The best place of one square, or null. */
function find(L, a, b) {
  const list = [];
  for (let i = 0; i < 10; i++) for (let j = 0; j < 10; j++) {
    const x = Math.round((a + (i + hash(a * 31 + i, b * 17 + j, L.seed)) / 10) * SQUARE), z = Math.round((b + (j + hash(a * 13 + i, b * 29 + j, L.seed + 1)) / 10) * SQUARE);
    if (!savanna(L.at(x, z))) continue;
    const s = {x, z, r: SMALL + (LARGE - SMALL) * hash(x, z, L.seed + 2), salt: (hash(x, z, L.seed + 3) * 1e6) | 0}; let n = 0, bad = 0, wet = 0, water = 0, round = 0, pan = 0;
    for (let q = 0; q < 24; q++) for (const f of [.45, .85, 1.15]) { const v = L.at(x + Math.cos(q * .2618) * s.r * f, z + Math.sin(q * .2618) * s.r * f); const k = name(v); n++; if (!savanna(v)) bad++; else if (k > 6 && k < 9) water++; if (v.h > .02) wet++; if (k === 6) pan++; }
    if (bad / n > .05 || water / n > .12) continue;
    for (let q = 0; q < 24; q++) { const v = L.at(x + Math.cos(q * .2618) * (s.r + 260), z + Math.sin(q * .2618) * (s.r + 260)), k = name(v); if (k === 1 || k === 7 || k === 8) round++; }
    s.score = 1 - 2 * bad / n - .5 * wet / n - FLATS * pan / n - 2 * water / n - .6 * round / 24 + .1 * hash(x, z, L.seed + 4); list.push(s);
  }
  list.sort((p, q) => q.score - p.score);
  let best = null; // of the dozen best places the one whose river also runs a good way on through the other lands and reaches the savanna's
  for (const s of list.slice(0, 12)) { s.river = river(L, s); if (s.river) { s.score += (s.river.met ? .3 * sm(40, 320, s.river.beyond) : -.1); if (!best || s.score > best.score) best = s; } }
  return best;
}
/** Every steppe whose land may touch a box. */
function steppes(L, x0, z0, x1, z1) {
  const found = L.found ||= new Map(), get = (a, b) => { const k = a + ',' + b; if (!found.has(k)) found.set(k, find(L, a, b)); return found.get(k); }, out = [];
  for (let a = Math.floor(x0 / SQUARE) - 1; a <= Math.floor(x1 / SQUARE) + 1; a++) for (let b = Math.floor(z0 / SQUARE) - 1; b <= Math.floor(z1 / SQUARE) + 1; b++) {
    const s = get(a, b); if (!s) continue; let keep = true; // of two too near each other the better place stays
    for (let i = -1; i <= 1; i++) for (let j = -1; j <= 1; j++) { const o = (i || j) && get(a + i, b + j); if (o && Math.hypot(o.x - s.x, o.z - s.z) < APART && (o.score > s.score || o.score === s.score && (o.x - s.x || o.z - s.z) < 0)) keep = false; }
    if (keep) out.push(s);
  }
  return out;
}
/** The land's rise at a spot, smooth, with no ledge in it outside the steppe; down to nothing at the savanna's river and the sea. */
function rise(L, list, x, z) {
  let u = 0; for (const s of list) { if (Math.abs(x - s.x) > WIDE || Math.abs(z - s.z) > WIDE) continue; const g = s.low ||= lows(L, s), a = (x - s.x + WIDE) / 32, b = (z - s.z + WIDE) / 32, i = Math.min(a | 0, g.n - 2), j = Math.min(b | 0, g.n - 2), p = a - i, q = b - j; u = Math.max(u, (g.v[i * g.n + j] * (1 - p) + g.v[(i + 1) * g.n + j] * p) * (1 - q) + (g.v[i * g.n + j + 1] * (1 - p) + g.v[(i + 1) * g.n + j + 1] * p) * q); } return u;
}
const WIDE = 1216;
/** One steppe's hill on a 32-block grid, kept: as high as its place in it says, never steeper than STEEP away from water, its foot smoothed. */
function lows(L, s) {
  const n = WIDE / 16 + 1, d = new Float32Array(n * n).fill(1e9), v = new Float32Array(n * n), X = i => s.x - WIDE + i * 32, Z = j => s.z - WIDE + j * 32;
  for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) { const c = L.at(X(i), Z(j)), k = name(c); if (k === 1 || (k === 8 || k === 7 && c.h > WET) && outside(s, X(i), Z(j)) > 0) d[i * n + j] = 0; }
  for (const way of [1, -1]) for (let a = 0; a < n * n; a++) { const k = way > 0 ? a : n * n - 1 - a, i = k / n | 0, j = k % n; for (const [p, q, f] of [[-1, 0, 32], [0, -1, 32], [-1, -1, 45.25], [-1, 1, 45.25]]) { const I = i + p * way, J = j + q * way; if (I >= 0 && J >= 0 && I < n && J < n) d[k] = Math.min(d[k], d[I * n + J] + f); } }
  for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) { const own = UP * sm(OUT, -IN, outside(s, X(i), Z(j))), most = Math.max(0, d[i * n + j] - 56) * STEEP; v[i * n + j] = own * most / Math.pow(own ** 4 + most ** 4, .25) || 0; }
  const out = new Float32Array(n * n); for (let i = 1; i < n - 1; i++) for (let j = 1; j < n - 1; j++) { let t = 0; for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) t += v[(i + a) * n + j + b] * (2 - Math.abs(a)) * (2 - Math.abs(b)); out[i * n + j] = d[i * n + j] ? t / 16 : 0; }
  return {n, v: out};
}
module.exports = {land, steppes, outside, rise, flats, thorns, dry, savanna, UP, IN, OUT, SQUARE, WET};

const SLICE = [-.19, -.11, .03, .12, .21, .30], RIVER = [.05, .15, .17, .125, .10, .07, .05], FLOOD = [.15, .24, .26, .22, .19, .165, .15];
Object.assign(module.exports, {SLICE, RIVER, FLOOD});
/** The land's name at a spot without any steppe: 0 other land, 1 sea, 2 woodland, 3 open woodland, 4 gold plain, 5 thornveld, 6 flats, 7 floodplain, 8 the savanna's river, 9 today's steppe. */
const name = module.exports.name = v => {
  if (v.c < -.19) return 1; if (!(v.t > .05 && v.t < .6 && v.h < .3)) return 0;
  const g = 1 - sm(-.02, .12, v.h), a = Math.abs(v.w), w = a >= 1 / 3 ? a : a + g * (1 / 3 - a); let k = 0; while (k < 6 && v.c >= SLICE[k]) k++;
  if (w < RIVER[k]) return 8; if (w < FLOOD[k]) return 7; if (v.h > .14) return 2; if (v.h > .02) return 3; if (thorns(v)) return 5; if (flats(v)) return 6; return v.c >= .4 ? 9 : 4;
};
if (require.main === module) for (const seed of process.argv.length > 2 ? process.argv.slice(2) : ['1', '424242', '20261106', '6323544345723238926']) {
  const L = land(seed), R = 6400, t0 = Date.now(), list = steppes(L, -R, -R, R, R).filter(s => Math.abs(s.x) < R && Math.abs(s.z) < R); let savanna = 0, drylands = 0, mine = 0, today = 0, cells = 0; const eaten = {};
  for (let x = -R; x < R; x += 32) for (let z = -R; z < R; z += 32) { const k = module.exports.name(L.at(x, z)); cells++; if (k > 1) savanna++; if ([4, 5, 6, 9].includes(k)) drylands++; if (k === 9) today++; if (list.some(s => outside(s, x, z) < 0)) { mine++; eaten[k] = (eaten[k] || 0) + 1; } }
  const across = list.map(s => { let n = 0; for (let x = -700; x < 700; x += 16) for (let z = -700; z < 700; z += 16) if (outside(s, s.x + x, s.z + z) < 0) n++; return Math.round(Math.sqrt(n) * 16); }).sort((a, b) => a - b);
  console.log(seed, Date.now() - t0, 'ms;', list.length, 'steppes', across.join(' '), '| of the savanna', (100 * mine / savanna).toFixed(1) + '% (today', (100 * today / savanna).toFixed(1) + '%) of all land', (100 * mine / cells).toFixed(1) + '%', 'stands on', JSON.stringify(eaten));
  let steep = 0, foot = 0, top = 0; for (const s of list.slice(0, 12)) { const g = s.low ||= lows(L, s); for (let i = 0; i < g.n - 1; i++) for (let j = 0; j < g.n - 1; j++) { const a = g.v[i * g.n + j]; top = Math.max(top, a); steep = Math.max(steep, Math.hypot(a - g.v[(i + 1) * g.n + j], a - g.v[i * g.n + j + 1]) / 32); } }
  console.log('   highest', top.toFixed(0), 'steepest 1 in', (1 / steep).toFixed(0));
  console.log('   rivers meet the savanna\'s', list.filter(s => s.river.met).length, 'in the steppe', list.map(s => s.river.inside).join(' '), 'beyond', list.map(s => s.river.beyond + (s.river.met ? '' : 'o')).join(' '));
}
