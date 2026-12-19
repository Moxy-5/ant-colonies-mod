// The artifact "Sculpt the highland" (2026-12-17): node tools/drylands/highland/build.js writes references/rocky_steppe/highland_sculptor.html.
// highland.js is the one sculpting rule and caves.js the caves'; mcnoise.js is Minecraft's own climate noise, so the page stands on real land.
// Neon's trees are cut from its page in neon-studio (read only).
const fs = require('fs'), R = require('path').resolve(__dirname, '../../..'), rd = f => fs.readFileSync(f, 'utf8');
const kp = rd(R + '/references/rocky_steppe/neon_kopjes_v2_studio.html'), neon = kp.slice(kp.indexOf('  const LUM_SOIL'), kp.indexOf('  function addVanillaRubble'));
const tp = rd(R + '/neon-studio/references/rocky_steppe/river_groves_pass2_studio.html');
const cut = (a, b) => { const i = tp.indexOf(a), j = tp.indexOf(b, i); if (i < 0 || j < 0) throw a; return tp.slice(i, j); };
const trees = cut('  function hash2(x, y, s)', '  function renderTexPreview') + cut('  class MeshBuilder', '  // Fallen riverside driftwood');
// three real highlands: the seed and the corner of each
const LANDS = [['424242', 6528, 1440], ['20261106', 960, 2112], ['1', 3264, 3264]], size = 1280, lands = LANDS.map(l => require('./real.js').land(...l, size));
const pack = o => Buffer.from(Int16Array.from(['c', 'h', 't', 'w'].flatMap(k => [...o[k]]), v => Math.round(v * 20000)).buffer).toString('base64');
// Neon's corkwood and rock fig, and its new stream plants, from its pages
const part = (file, list) => { const p = rd(R + file); return list.map(([a, b]) => { const i = p.indexOf(a), j = p.indexOf(b, i + 1); if (i < 0 || j < 0) throw a; return p.slice(i, j); }).join('\n'); };
const kop = part('/references/rocky_steppe/neon_trees_v2_studio.html', [['  const LUM_SOIL', '  const SH_AIR'], ['  function addCorkwood(', '  function addMiniAloe(']]);
const stream = part('/neon-studio/references/rocky_steppe/rocky_steppe_river_studio.html', [['const TILE_PX', 'function renderSpritePreviews'], ['class MeshBuilder {', '\nlet solid'], ['function buildWallFern(', 'function buildCliffRockFig('], ['function buildQuiverAloe(', 'function buildCushion(']]);
const fx = 'data:image/png;base64,' + fs.readFileSync(__dirname + '/fx.png').toString('base64'), t = rd(__dirname + '/page.template.html');
let s = t;
for (const [k, v] of [['/*THREE*/', 'https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js'], ['/*LAYOUT*/', rd(R + '/tools/drylands/kopje_layout.js')], ['/*HIGHLAND*/', rd(__dirname + '/highland.js')], ['/*CAVES*/', rd(__dirname + '/caves.js')], ['/*NEON*/', neon], ['/*TREES*/', trees], ['/*DATA*/', JSON.stringify(lands.map(d => ({n: d.n, cell: d.cell, b64: pack(d), wide: {n: d.wide.n, at: d.wide.at, b64: pack(d.wide)}})))], ['/*FX*/', fx], ['/*KOP*/', kop], ['/*STREAM*/', stream], ['/*PLANTS*/', rd(__dirname + '/plants.json')]]) s = s.replace(k, () => v);
fs.writeFileSync(R + '/references/rocky_steppe/highland_sculptor.html', s);
console.log('page', Math.round(s.length / 1024) + ' KB;', LANDS.length, 'lands');
