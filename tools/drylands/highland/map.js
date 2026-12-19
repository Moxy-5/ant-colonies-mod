// The artifact "Map of the bigger steppes" (2026-12-17): a piece of the user's own world as its climate lays it, today's rule beside steppes.js.
//   node tools/drylands/highland/map.js   writes references/rocky_steppe/steppe_map.html
const fs = require('fs'), path = require('path'), zlib = require('zlib'), T = require('./steppes.js'), H = require('./highland.js'), ROOT = path.resolve(__dirname, '../../..');
const SEED = '6323544345723238926', X0 = -2900, Z0 = -5300, SIZE = 8192, C = 8, N = SIZE / C, L = T.land(SEED);
const COLOUR = [[120, 138, 112], [86, 128, 158], [104, 136, 62], [154, 166, 84], [222, 184, 92], [190, 112, 78], [214, 202, 172], [92, 158, 108], [62, 104, 134], [150, 132, 132]], STEPPE = [140, 132, 136];
const list = T.steppes(L, X0, Z0, X0 + SIZE, Z0 + SIZE).filter(s => s.x > X0 - 600 && s.z > Z0 - 600 && s.x < X0 + SIZE + 600 && s.z < Z0 + SIZE + 600);
// today's hill: the rule in the game now
const at = 20, wn = SIZE / 32 + 2 * at, d = {wide: {n: wn, at}}; for (const k of 'cht') d.wide[k] = new Float32Array(wn * wn);
for (let i = 0; i < wn; i++) for (let j = 0; j < wn; j++) { const v = L.at(X0 + (i - at) * 32, Z0 + (j - at) * 32); for (const k of 'cht') d.wide[k][i * wn + j] = v[k]; }
const ris = H.risen(d), old = (x, z) => 32 * H.cubic(ris.v, ris.n, 2 + (x - X0) / 32, 2 + (z - Z0) / 32);
const fine = (x, z) => { const a = L.at(x, z); return a; }; // (the climate on its 16 grid)
const smooth = (x, z) => { const i = Math.floor(x / 16) * 16, j = Math.floor(z / 16) * 16, p = (x - i) / 16, q = (z - j) / 16, a = L.at(i, j), b = L.at(i + 16, j), c = L.at(i, j + 16), e = L.at(i + 16, j + 16), o = {}; for (const k of 'chtw') o[k] = (a[k] * (1 - p) + b[k] * p) * (1 - q) + (c[k] * (1 - p) + e[k] * p) * q; return o; };
function draw(now) {
  const up = new Float32Array((N + 1) * (N + 1)), code = new Uint8Array(N * N), px = Buffer.alloc(N * N * 3); let ledged = 0, off = 0;
  for (let i = 0; i <= N; i++) for (let j = 0; j <= N; j++) { const x = X0 + i * C, z = Z0 + j * C; up[i * (N + 1) + j] = now ? old(Math.min(x, X0 + SIZE - 1), Math.min(z, Z0 + SIZE - 1)) : T.rise(L, list, x, z); }
  for (let i = 0; i < N; i++) for (let j = 0; j < N; j++) {
    const x = X0 + i * C, z = Z0 + j * C, v = smooth(x, z); let k = T.name(v), c = COLOUR[k], u = up[i * (N + 1) + j]; const mine = now ? k === 9 : list.some(s => Math.abs(s.x - x) < 800 && Math.abs(s.z - z) < 800 && T.outside(s, x, z) < 0);
    if (mine) c = STEPPE; else if (k === 9) c = COLOUR[T.thorns(v) ? 5 : 4];
    let light = 1 + (k === 1 ? 0 : H.clamp((up[(i + 1) * (N + 1) + j] - u + up[i * (N + 1) + j + 1] - u) * -.16, -.22, .22)) + (H.hash(x, z, 9) - .5) * .07;
    if (mine) light += (H.noise(x * .03, z * .03, 5) - .5) * .28 + (H.hash(x >> 4, z >> 4, 6) > .86 ? -.14 : 0);
    if (now && k > 1 && u > 3) { ledged++; if (!mine) off++; const f = (u + (H.noise(x * .012, z * .012, 142) - .5) * 4) / 6; if (!mine && Math.abs(f % 1 - .5) < .17 && H.noise(x * .021, z * .021, 143) > .44) { c = [118, 108, 104]; light *= .92; } }
    for (let q = 0; q < 3; q++) px[(j * N + i) * 3 + q] = H.clamp(Math.round(c[q] * light), 0, 255);
  }
  if (now) console.log('today: of the land that stands in ledges', (100 * off / ledged).toFixed(0) + '% is not steppe');
  return px;
}
function png(px) {
  const raw = Buffer.alloc(N * (N * 3 + 1)); for (let y = 0; y < N; y++) px.copy(raw, y * (N * 3 + 1) + 1, y * N * 3, (y + 1) * N * 3); const crc = zlib.crc32;
  const part = (t, b) => { const o = Buffer.alloc(12 + b.length); o.writeUInt32BE(b.length, 0); o.write(t, 4, 'latin1'); b.copy(o, 8); o.writeUInt32BE(crc(o.subarray(4, 8 + b.length)) >>> 0, 8 + b.length); return o; }, head = Buffer.alloc(13); head.writeUInt32BE(N, 0); head.writeUInt32BE(N, 4); head[8] = 8; head[9] = 2;
  return 'data:image/png;base64,' + Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), part('IHDR', head), part('IDAT', zlib.deflateSync(raw, {level: 9})), part('IEND', Buffer.alloc(0))]).toString('base64');
}
const inside = (x, z) => x > X0 + 8 && z > Z0 + 8 && x < X0 + SIZE - 8 && z < Z0 + SIZE - 8, isSav = v => v.t > .05 && v.t < .6 && v.h < .3 && v.c > -.19;
const today = H.Rivers({o: {...H.DEF, sea: true}, w: L.w, L: (x, z) => inside(x, z) ? old(x, z) - 7 * H.sm(-.15, .3, L.at(x, z).h) : 0, runs: (x, z) => inside(x, z) && old(x, z) > 1 && isSav(L.at(x, z)) && (old(x, z) > 3 || L.at(x, z).h > -.02), wet: (x, z) => L.at(x, z).h > 0, in: inside})(X0, Z0, X0 + SIZE, Z0 + SIZE);
const thin = p => p.filter((_, i) => i % 4 === 0 || i === p.length - 1).map(q => q.map(Math.round));
let out = 0, all = 0; for (const r of today) for (const q of r.p) { all++; if (T.name(L.at(...q)) !== 9 && !(L.at(...q).c >= .4 && L.at(...q).h < .02)) out++; }
const size = s => { let n = 0; for (let x = -800; x < 800; x += 16) for (let z = -800; z < 800; z += 16) if (T.outside(s, s.x + x, s.z + z) < 0) n++; return Math.round(Math.sqrt(n) * 16 / 10) * 10; };
const data = {X0, Z0, SIZE, today: png(draw(true)), fresh: png(draw(false)), oldRivers: today.map(r => r.lake ? {lake: r.half[0], p: r.p.map(q => q.map(Math.round))} : {p: thin(r.p)}), newRivers: list.map(s => ({p: s.river.p.filter((_, i) => i % 2 === 0 || i === s.river.p.length - 1).map(q => q.map(Math.round)), met: s.river.met})), steppes: list.map(s => ({x: s.x, z: s.z, across: size(s), beyond: s.river.beyond, met: s.river.met}))};
console.log(list.length, 'steppes', JSON.stringify(data.steppes)); console.log('today', today.length, 'rivers,', (100 * out / all).toFixed(0) + '% outside the steppe');
const file = ROOT + '/references/rocky_steppe/steppe_map.html'; fs.writeFileSync(file, fs.readFileSync(__dirname + '/map.template.html', 'utf8').replace('/*DATA*/', () => JSON.stringify(data))); console.log(Math.round(fs.statSync(file).size / 1024), 'KB');
