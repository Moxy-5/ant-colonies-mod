// The climb as the page has it (highland.js: the rise round a steppe, the ledges, the roll), for the build's check that the
// game climbs the same (HighlandTest). Change the page first, then run this:
//     node tools/drylands/highland/golden.js
// writes savanna/src/test/resources/highland_climb_page.json. The climate is made up here (climate()), the same in the test.
const fs = require('fs'), path = require('path'), H = require('./highland.js');
const climate = (x, z) => ({c: .25 + .5 * H.noise(x / 900, z / 900, 11), h: -.35 + .5 * H.noise(x / 700, z / 700, 12), t: .05 + .5 * H.noise(x / 800, z / 800, 13)});
const at = 20, n = 2 * at + 34, out = [];
for (const [x0, z0] of [[0, 0], [-2048, 1024], [4096, -3072], [-1024, -1024]]) {
  const wide = {n, at, c: new Float64Array(n * n), h: new Float64Array(n * n), t: new Float64Array(n * n)};
  for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) { const v = climate(x0 + (i - at) * 32, z0 + (j - at) * 32); for (const k of 'cht') wide[k][i * n + j] = v[k]; }
  const rise = H.risen({wide}), o = H.DEF;
  for (let k = 0; k < 700; k++) {
    const dx = k * 367 % 1000, dz = k * 619 % 1000, x = x0 + dx, z = z0 + dz, up = Math.max(0, o.up * H.cubic(rise.v, rise.n, 2 + dx / 32, 2 + dz / 32));
    out.push([x, z, up, H.ledges(x, z, up, o) - up].map(v => +v.toFixed(4)));
  }
}
const ups = out.map(v => v[2]).sort((a, b) => a - b);
fs.writeFileSync(path.join(__dirname, '../../../savanna/src/test/resources/highland_climb_page.json'), JSON.stringify(out) + '\n');
console.log(out.length + ' spots, up', ups[0], ups[ups.length >> 1], ups[ups.length - 1], 'in a ledge', out.filter(v => v[3]).length);

// The rivers: traced, levelled and cut into squares of a made-up land, as highland.js's block() gives them (highland_rivers_page.json.gz).
const zlib = require('zlib'), o = {...H.DEF, sea: true}, flat = f => (x, z) => { const i = Math.floor(x / 4), j = Math.floor(z / 4), p = x / 4 - i, q = z / 4 - j; return (f(i, j) * (1 - p) + f(i + 1, j) * p) * (1 - q) + (f(i, j + 1) * (1 - p) + f(i + 1, j + 1) * p) * q; };
const L = flat((i, j) => 46 * H.noise(i / 190, j / 190, 31) - 12), damp = flat((i, j) => H.noise(i / 150, j / 150, 32)), w = flat((i, j) => H.noise(i / 70, j / 70, 33) - .5 + .25 * (H.noise(i / 23, j / 23, 34) - .5));
const living = (x, z) => damp(x, z) > .55, find = H.Rivers({o, w, L, wet: (x, z) => L(x, z) < -7, runs: (x, z) => L(x, z) > 2.6 || living(x, z) && L(x, z) > -8.5}), squares = [];
const tally = {rivers: new Set(), lakes: new Set(), water: 0, ends: 0}, letters = a => Array.from(a, v => String.fromCharCode(48 + v - 40)).join('');
for (let a = -7; a < 7; a++) for (let b = -7; b < 7; b++) {
  const X = a * 208, Z = b * 192, list = find(X, Z, X + 31, Z + 31); if (!list.length) continue;
  const q = H.block(list, X, Z, 32, (x, z) => 70 + H.ledges(x, z, L(x, z), o), H.swell); let wet = 0; for (const v of q.water) wet += v ? 1 : 0; if (!wet) continue; tally.water += wet;
  for (const r of list) tally[r.lake ? 'lakes' : 'rivers'].add(r); squares.push({x: X, z: Z, ground: letters(q.ground), water: letters(q.water.map(v => v || 40)), kind: Array.from(q.kind).join('')});
}
const gz = path.join(__dirname, '../../../savanna/src/test/resources/highland_rivers_page.json.gz'); fs.writeFileSync(gz, zlib.gzipSync(JSON.stringify(squares), {level: 9}));
console.log(squares.length + ' squares of river land,', tally.rivers.size, 'rivers', [...tally.rivers].map(r => r.p.length * 2 + ':' + Math.min(...r.v) + '..' + Math.max(...r.v)).join(' '), tally.lakes.size, 'lakes', tally.water, 'water', fs.statSync(gz).size + ' bytes');

// The caves of the same made-up land, 2560 blocks of it, as caves.js cuts them (highland_caves_page.json.gz).
const C = require('./caves.js'), S = 2560, all = find(0, 0, S - 1, S - 1), high = (x, z) => 70 + H.ledges(x, z, L(x, z), o) + H.swell(x, z), land = H.block(all, 0, 0, S, (x, z) => 70 + H.ledges(x, z, L(x, z), o), H.swell);
const made = {S, o, ...land, foam: new Uint8Array(S * S), streams: new Uint8Array(S * S), falls: [], rivers: all, land: high, steppe: (x, z) => L(x, z) > 4}; H.finish(made); const caves = C.make(made), columns = [];
for (let s = 0; s < caves.cols.length; s++) { const i = caves.cols[s], x = i / S | 0, z = i % S; if (x > 8 && z > 8 && x < S - 9 && z < S - 9) columns.push([x, z, Array.from(caves.cells[s]).join('')]); }
const cavesGz = path.join(__dirname, '../../../savanna/src/test/resources/highland_caves_page.json.gz');
fs.writeFileSync(cavesGz, zlib.gzipSync(JSON.stringify({big: caves.big.map(b => ({x: b.x, z: b.z, floor: b.F, door: [b.door.x, b.door.z], exit: b.exit ? [b.exit[0], b.exit[2]] : null, rooms: b.rooms.length, spring: b.spring ? b.spring.y : 0})), behind: caves.behind.length, hollows: caves.hollows.length, columns}), {level: 9}));
console.log(caves.big.length, 'big caves', caves.behind.length, 'behind falls', caves.hollows.length, 'hollows', columns.length, 'columns', fs.statSync(cavesGz).size, 'bytes', JSON.stringify(C.check(made, caves)));
