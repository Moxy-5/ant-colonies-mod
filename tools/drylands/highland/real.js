// A piece of real land's climate from its seed, as highland.js takes it; and Neon's kopjes standing on it, so the rule can be checked without the page.
const fs = require('fs'), path = require('path'), noise = require('./mcnoise.js'), root = path.resolve(__dirname, '../../..');
exports.land = (seed, x0, z0, size, cell = 16) => {
  const f = noise(seed), n = size / cell + 5, at = 20, wn = size / 32 + 2 * at, d = {n, cell, wide: {n: wn, at}}, fill = (o, m, step, off) => { for (const k of 'chtw') o[k] = new Float32Array(m * m); for (let i = 0; i < m; i++) for (let j = 0; j < m; j++) { const v = f(x0 + (i - off) * step, z0 + (j - off) * step); for (const k of 'chtw') o[k][i * m + j] = v[k]; } };
  fill(d, n, cell, 2); fill(d.wide, wn, 32, at); return d;
};
exports.neon = () => { const p = fs.readFileSync(path.join(root, 'references/rocky_steppe/neon_kopjes_v2_studio.html'), 'utf8'); return p.slice(p.indexOf('  const LUM_SOIL'), p.indexOf('  function addVanillaRubble')); };
let shapes; exports.shapes = () => { if (shapes) return shapes; const K = require('../kopje_layout.js'), R = new Function(exports.neon() + '\nreturn {KOPJE_SPECS, generateKopjeBlocks};')(); shapes = {}; for (const k of Object.keys(R.KOPJE_SPECS)) shapes[k] = K.columns(R.generateKopjeBlocks(k, 42, {useDetailShapes: true, useGradient: true, pools: true})); return shapes; };
