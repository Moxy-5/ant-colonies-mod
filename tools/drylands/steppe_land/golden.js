// The whole steppes' places and hills as the page has them (../highland/steppes.js, steppe.js), for the build's check that the game
// finds the same (SteppesTest). Change the page first, then run this:
//     node tools/drylands/steppe_land/golden.js
// writes savanna/src/test/resources/steppes_page.json. The climate is made up here (climate()), the same in the test.
const fs = require('fs'), path = require('path'), H = require('../highland/highland.js'), P = require('../highland/steppes.js'), T = require('./steppe.js');
const climate = (x, z) => ({t: .3 + .1 * (H.noise(x / 1300, z / 1300, 20) - .5), h: -.12 + .62 * (H.noise(x / 1100, z / 1100, 21) - .5), c: .2 + .3 * (H.noise(x / 1500, z / 1500, 22) - .5),
  w: H.noise(x / 620, z / 620, 23) - .5 + .3 * (H.noise(x / 190, z / 190, 24) - .5)});
const SEED = 77, L = P.land(SEED, climate), R = 2400, list = P.steppes(L, -R, -R, R, R).sort((a, b) => a.x - b.x || a.z - b.z), out = {seed: SEED, steppes: [], spots: [], rivers: []};
for (const s of list) {
  const w = T.whole(L, s); out.steppes.push([s.x, s.z, +s.r.toFixed(4), s.salt, s.river.p.length, s.river.met ? 1 : 0, s.river.inside, s.river.beyond, +w.top[0].toFixed(2), +w.top[1].toFixed(2)]);
  { const r = w.river, n = r.p.length, runs = []; for (let i = 0; i < n;) { let j = i; while (j < n && r.v[j] === r.v[i]) j++; runs.push(r.v[i], j - i); i = j; } // its one river: how long, how high its great falls, where it ends, its levels in stretches, how wide at every 25th point
    out.rivers.push([n, w.o.big, +r.p[n - 1][0].toFixed(2), +r.p[n - 1][1].toFixed(2), runs, r.half.filter((_, i) => i % 25 === 0).map(v => +v.toFixed(3))]); }
  for (let k = 0; k < 260; k++) { const x = Math.round(s.x + (H.hash(k, 1, s.salt) - .5) * 1900), z = Math.round(s.z + (H.hash(k, 2, s.salt) - .5) * 1900); const into = Math.max(-400, -P.outside(s, x, z)), hill = w.hill(x, z); out.spots.push([x, z, +into.toFixed(3), +hill.toFixed(3), +(T.shelves(x, z, hill, into) - hill).toFixed(3)]); }
}
fs.writeFileSync(path.join(__dirname, '../../../savanna/src/test/resources/steppes_page.json'), JSON.stringify(out) + '\n');
const ups = out.spots.map(v => v[3]).sort((a, b) => a - b);
console.log(list.length, 'steppes', out.steppes.map(s => s.slice(0, 2) + ' river ' + s[4] + (s[5] ? ' met' : '')).join(' | '), '| hill', ups[0], ups[ups.length >> 1], ups[ups.length - 1], 'inside', out.spots.filter(v => v[2] > 0).length, 'of', out.spots.length);
