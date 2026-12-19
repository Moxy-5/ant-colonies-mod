// The highland's rule checked on real land without the page (docs/plans/highland.md, step 1): node tools/drylands/highland/check.js [seed x z] ...
const H = require('./highland.js'), R = require('./real.js'), C = require('./caves.js'), K = require('../kopje_layout.js');
const spots = process.argv.length > 2 ? [process.argv.slice(2).map((v, i) => i ? +v : v)] : [['424242', 6528, 1440]];
for (const [seed, x0, z0] of spots) {
  const t0 = Date.now(), w = H.make(R.land(seed, x0, z0, 1280), {}); const {S, ground, water} = w;
  const shapes = R.shapes(), kopjes = K.within(K.LAYOUTS['far apart'], 41, 0, 0, S, S, (x, z) => w.at(w.f.steppe, x, z) > 0).map(k => ({x: k.x, z: k.z, r: shapes[k.shape].reach})).filter(k => k.x > 30 && k.z > 30 && k.x < S - 30 && k.z < S - 30 && w.away[Math.floor(k.x) * S + Math.floor(k.z)] > k.r + 14);
  H.streams(w, kopjes); H.finish(w); const caves = C.make(w, (x, z) => kopjes.some(k => Math.hypot(k.x - x, k.z - z) < k.r + 3)), got = C.check(w, caves);
  let hi = 0, wet = 0, leak = 0, up = 0; for (let i = 0; i < S * S; i++) { hi = Math.max(hi, ground[i]); if (water[i]) wet++; }
  for (let x = 1; x < S - 1; x++) for (let z = 1; z < S - 1; z++) { const i = x * S + z; if (!water[i]) continue; if (ground[i] >= water[i]) up++; for (const [a, b] of H.WAYS) { const k = (x + a) * S + z + b; if (!water[k] && ground[k] < water[i]) leak++; } }
  const drops = {}; for (const f of w.falls) { const d = f[4] - f[5]; drops[d] = (drops[d] || 0) + 1; }
  console.log(seed, x0, z0, (Date.now() - t0) + ' ms', 'highest', hi, 'water', wet, 'leaks', leak, 'water in ground', up, 'fall faces by drop', JSON.stringify(drops));
  console.log('  springs', w.springs.length, 'hollows', caves.hollows.length, 'behind falls', caves.behind.length, 'big caves', caves.big.length, JSON.stringify(got));
  if (spots.length < 3) for (const r of w.rivers) console.log('  river', r.lake ? 'lake' : '', r.p.length * 2, 'long, levels', Math.min(...r.v), 'to', Math.max(...r.v), 'ends', r.ends, 'steps', r.v.reduce((s, v, i) => s + (i && v !== r.v[i - 1] ? ' ' + (v - r.v[i - 1]) : ''), ''));
}
