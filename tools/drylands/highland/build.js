// The artifact "Sculpt the highland" (2026-12-17): node tools/drylands/highland/build.js writes references/rocky_steppe/highland_sculptor.html.
// highland.js is the one sculpting rule; mcnoise.js is Minecraft's own climate noise, so the page stands on real land.
// Neon's trees are cut from its page in neon-studio (read only).
const fs = require('fs'), noise = require('./mcnoise.js'), R = require('path').resolve(__dirname, '../../..'), rd = f => fs.readFileSync(f, 'utf8');
const kp = rd(R + '/references/rocky_steppe/neon_kopjes_v2_studio.html'), neon = kp.slice(kp.indexOf('  const LUM_SOIL'), kp.indexOf('  function addVanillaRubble'));
const tp = rd(R + '/neon-studio/references/rocky_steppe/river_groves_pass2_studio.html');
const cut = (a, b) => { const i = tp.indexOf(a), j = tp.indexOf(b, i); if (i < 0 || j < 0) throw a; return tp.slice(i, j); };
const trees = cut('  function hash2(x, y, s)', '  function renderTexPreview') + cut('  class MeshBuilder', '  // Fallen riverside driftwood');
const seed = '424242', x0 = 6400 + 128 + 180, z0 = 1216 + 128 + 220, size = 1024, cell = 8, n = size / cell + 5, d = {c: [], h: [], t: [], w: []}, f = noise(seed), b = new Int16Array(n * n * 4);
for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) { const v = f(x0 + (i - 2) * cell, z0 + (j - 2) * cell); for (const k in d) d[k].push(v[k]); }
['c', 'h', 't', 'w'].forEach((k, p) => d[k].forEach((v, i) => b[p * n * n + i] = Math.round(v * 20000)));
const fx = 'data:image/png;base64,' + fs.readFileSync(__dirname + '/fx.png').toString('base64'), t = rd(__dirname + '/page.template.html');
let s = t;
for (const [k, v] of [['/*THREE*/', 'https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js'], ['/*LAYOUT*/', rd(R + '/tools/drylands/kopje_layout.js')], ['/*HIGHLAND*/', rd(__dirname + '/highland.js')], ['/*NEON*/', neon], ['/*TREES*/', trees], ['/*DATA*/', JSON.stringify({n, cell, b64: Buffer.from(b.buffer).toString('base64')})], ['/*FX*/', fx]]) s = s.replace(k, () => v);
fs.writeFileSync(R + '/references/rocky_steppe/highland_sculptor.html', s);
console.log('page', Math.round(s.length / 1024) + ' KB, world corner', x0, z0);
