// Neon's six kopjes as the approved page builds them, taken from the page's own code run as it stands
// (references/rocky_steppe/neon_kopjes_v2_studio.html, generateKopjeBlocks), for the build's check that the game builds
// the same ones block for block (KopjeShapeTest):
//
//     node tools/kopje_golden.js
//
// writes savanna/src/test/resources/kopje_shapes_page.json.gz: each kopje at the page's own seed (42) and a few more, its
// cells in the page's order (x, then z, then y), a letter each for its shape, the way a stair faces and its rock.
const fs = require('fs'), path = require('path'), vm = require('vm'), zlib = require('zlib');
const root = path.join(__dirname, '..');
const page = fs.readFileSync(path.join(root, 'references/rocky_steppe/neon_kopjes_v2_studio.html'), 'utf8').replace(/\r\n/g, '\n');
const from = page.indexOf('  const LUM_SOIL'), to = page.indexOf('  // 5. Fast WebGL Mesh Builder');
if (from < 0 || to < 0) throw new Error('the page has changed: its block builder is not where it was');
const neon = vm.runInNewContext('(() => {' + page.slice(from, to) + '\nreturn {specs: KOPJE_SPECS, make: generateKopjeBlocks}; })()', { Math, Uint8Array, Int16Array });
const letters = a => Array.from(a, n => String.fromCharCode(65 + n)).join('');
const out = [];
for (const kind of Object.keys(neon.specs)) for (const seed of [42, 1, 7, 2026, 987654]) {
  const g = neon.make(kind, seed, { useDetailShapes: true, useGradient: true, pools: true });
  out.push({ kind, seed, rx: g.rx, rz: g.rz, tall: g.wY, shape: letters(g.shape), facing: letters(g.facing), rock: letters(g.tileMap) });
}
const file = path.join(root, 'savanna/src/test/resources/kopje_shapes_page.json.gz');
fs.writeFileSync(file, zlib.gzipSync(JSON.stringify(out), { level: 9 }));
console.log(out.length + ' kopjes', file, fs.statSync(file).size + ' bytes');
