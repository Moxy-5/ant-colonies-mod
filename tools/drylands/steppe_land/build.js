// The artifact "Walk one whole steppe" (docs/plans/whole-steppes.md, step 1): after pictures.py beside this,
//   node tools/drylands/steppe_land/build.js      writes references/rocky_steppe/whole_steppe.html
// steppe.js is the land's one rule, openings.js what stands on it and opens into it; check.js measures both. Neon's kopjes, trees and caverns by their own code.
const fs = require('fs'), zip = b => require('zlib').gzipSync(b, {level: 9}).toString('base64'), R = require('path').resolve(__dirname, '../../..'), rd = f => fs.readFileSync(f, 'utf8').replace(/\r\n/g, '\n'), K = require('./check.js');
const between = (p, a, b) => { const i = p.indexOf(a), j = p.indexOf(b, i + 1); if (i < 0 || j < 0) throw a; return p.slice(i, j); }, png = f => 'data:image/png;base64,' + fs.readFileSync(f).toString('base64');
const kp = rd(R + '/references/rocky_steppe/neon_kopjes_v2_studio.html'), tp = rd(R + '/references/rocky_steppe/river_groves_pass2_studio.html'), tr = rd(R + '/references/rocky_steppe/neon_trees_v2_studio.html');
// three steppes of one real world: [name, middle]
const SEED = '6323544345723238926', LANDS = [['First', -4931, 1596], ['Second', -3275, 4862], ['Third', 450, -2841]], all = K.all(SEED);
const data = LANDS.map(([name, x, z]) => {
  const [L, s] = all.find(q => q[1].x === x && q[1].z === z), d = K.pack(L, s), m = d.L.length, b = Buffer.alloc(m * 4); // (each number as the step from the one before, low bytes then high ones: it packs small)
  [d.L, d.steppe].forEach((v, k) => { let was = 0; for (let i = 0; i < m; i++) { const e = (v[i] - was) & 65535; was = v[i]; b[k * m * 2 + i] = e & 255; b[k * m * 2 + m + i] = e >> 8; } });
  return {name, S: d.S, x0: d.x0, z0: d.z0, o: d.o, seed: d.seed, names: [...d.names], grid: zip(b), rivers: zip(Buffer.from(JSON.stringify(d.rivers)))};
});
let s = rd(__dirname + '/page.template.html');
const PARTS = {
  THREE: 'https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js',
  LAYOUT: rd(R + '/tools/drylands/kopje_layout.js'), HIGHLAND: rd(R + '/tools/drylands/highland/highland.js'), STEPPE: rd(__dirname + '/steppe.js'),
  CAVES: rd(R + '/tools/drylands/highland/caves.js'), OPENINGS: rd(__dirname + '/openings.js'),
  CAVERN: rd(R + '/tools/kopje_caverns_shape.js').replace(/^#!.*\n/, '').replace(/if \(require\.main === module\)[\s\S]*?\n}\n/, ''),
  NEON: between(kp, '  const LUM_SOIL', '  function addVanillaRubble'),
  TREES: between(tp, '  function hash2(x, y, s)', '  function renderTexPreview') + between(tp, '  class MeshBuilder', '  // Fallen riverside driftwood'),
  KOP: between(tr, '  const LUM_SOIL', '  const SH_AIR') + '\n' + between(tr, '  function addCorkwood(', '  function addMiniAloe('),
  DATA: JSON.stringify(data), FX: png(R + '/tools/drylands/highland/fx.png'), TILES: png(__dirname + '/tiles.png'), PLANTS: rd(__dirname + '/plants.json'),
};
for (const k in PARTS) { if (!s.includes('/*' + k + '*/')) throw k; s = s.replace('/*' + k + '*/', () => PARTS[k]); }
fs.writeFileSync(R + '/references/rocky_steppe/whole_steppe.html', s);
console.log('page', Math.round(s.length / 1024) + ' KB;', data.map(d => d.name + ' ' + Math.round((d.grid.length + d.rivers.length) / 1024) + ' KB').join(', '));
