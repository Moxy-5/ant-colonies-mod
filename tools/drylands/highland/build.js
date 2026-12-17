// The artifact "Sculpt the highland" (2026-12-17): node tools/drylands/highland/build.js writes references/rocky_steppe/highland_sculptor.html.
// highland.js is the one sculpting rule; mcnoise.js is Minecraft's own climate noise, so the page stands on real land.
// Neon's trees are cut from its page in neon-studio (read only).
const fs = require('fs'), noise = require('./mcnoise.js'), R = require('path').resolve(__dirname, '../../..'), rd = f => fs.readFileSync(f, 'utf8');
const kp = rd(R + '/references/rocky_steppe/neon_kopjes_v2_studio.html'), neon = kp.slice(kp.indexOf('  const LUM_SOIL'), kp.indexOf('  function addVanillaRubble'));
const tp = rd(R + '/neon-studio/references/rocky_steppe/river_groves_pass2_studio.html');
const cut = (a, b) => { const i = tp.indexOf(a), j = tp.indexOf(b, i); if (i < 0 || j < 0) throw a; return tp.slice(i, j); };
const trees = cut('  function hash2(x, y, s)', '  function renderTexPreview') + cut('  class MeshBuilder', '  // Fallen riverside driftwood');
const seed = '424242', x0 = 6528, z0 = 1440, size = 1280, cell = 16, n = size / cell + 5, d = {c: [], h: [], t: [], w: []}, f = noise(seed), b = new Int16Array(n * n * 4);
for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) { const v = f(x0 + (i - 2) * cell, z0 + (j - 2) * cell); for (const k in d) d[k].push(v[k]); }
['c', 'h', 't', 'w'].forEach((k, p) => d[k].forEach((v, i) => b[p * n * n + i] = Math.round(v * 20000)));
// the wide 32 block grid the climb is averaged on: inland and dryness, 17 cells past the land on every side
const at = 18, wn = size / 32 + 2 * at, wb = new Int16Array(wn * wn * 2);
for (let i = 0; i < wn; i++) for (let j = 0; j < wn; j++) { const v = f(x0 + (i - at) * 32, z0 + (j - at) * 32); wb[i * wn + j] = Math.round(v.c * 20000); wb[wn * wn + i * wn + j] = Math.round(v.h * 20000); }
// Neon's corkwood and rock fig, and its new stream plants, from its pages
const part = (file, list) => { const p = rd(R + file); return list.map(([a, b]) => { const i = p.indexOf(a), j = p.indexOf(b, i + 1); if (i < 0 || j < 0) throw a; return p.slice(i, j); }).join('\n'); };
const kop = part('/references/rocky_steppe/neon_trees_v2_studio.html', [['  const LUM_SOIL', '  const SH_AIR'], ['  function addCorkwood(', '  function addMiniAloe(']]);
const stream = part('/neon-studio/references/rocky_steppe/rocky_steppe_river_studio.html', [['const TILE_PX', 'function renderSpritePreviews'], ['class MeshBuilder {', '\nlet solid'], ['function buildWallFern(', 'function buildCliffRockFig('], ['function buildQuiverAloe(', 'function buildCushion(']]);
const fx = 'data:image/png;base64,' + fs.readFileSync(__dirname + '/fx.png').toString('base64'), t = rd(__dirname + '/page.template.html');
let s = t;
for (const [k, v] of [['/*THREE*/', 'https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js'], ['/*LAYOUT*/', rd(R + '/tools/drylands/kopje_layout.js')], ['/*HIGHLAND*/', rd(__dirname + '/highland.js')], ['/*NEON*/', neon], ['/*TREES*/', trees], ['/*DATA*/', JSON.stringify({n, cell, b64: Buffer.from(b.buffer).toString('base64'), wide: {n: wn, at, b64: Buffer.from(wb.buffer).toString('base64')}})], ['/*FX*/', fx], ['/*KOP*/', kop], ['/*STREAM*/', stream], ['/*PLANTS*/', rd(__dirname + '/plants.json')]]) s = s.replace(k, () => v);
fs.writeFileSync(R + '/references/rocky_steppe/highland_sculptor.html', s);
console.log('page', Math.round(s.length / 1024) + ' KB, world corner', x0, z0);
