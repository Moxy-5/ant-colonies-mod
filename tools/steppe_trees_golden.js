// Neon's two trees of the rocky steppe as the approved page grows them, taken from the page's own code run as it stands
// (references/rocky_steppe/neon_trees_v2_studio.html: TreeVoxelGrid, addCorkwood, addRockFig), for the build's check that the
// game grows the same trees (SteppeTreeShapeTest):
//
//     node tools/steppe_trees_golden.js
//
// writes savanna/src/test/resources/steppe_trees_page.json.gz: every form at several turns (the page's own ones among
// them), with its wood's cells ("x,y,z" in quarters of a block from its foot block's corner; a fig's root cells apart), its
// leaves ("x,y,z" in blocks, and which of the page's leaves) and a fig's hanging leaves.
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const root = path.join(__dirname, '..');
const page = fs.readFileSync(path.join(root, 'references/rocky_steppe/neon_trees_v2_studio.html'), 'utf8').replace(/\r\n/g, '\n');
const take = (from, end) => {
  const at = page.indexOf(from);
  if (at < 0) throw new Error('not on the page: ' + from);
  return page.slice(at, page.indexOf(end, at) + end.length);
};
const T = { CORK_LEAF_RAINS: 'MAIN', CORK_LEAF_SHADE: 'SHADE', FIG_LEAF_MAIN: 'MAIN', FIG_LEAF_SHADE: 'SHADE', FIG_LEAF_FLUSH: 'FLUSH', FIG_LEAF_DRAPE: 'DRAPE' };
const STATE = { corkSeason: 'rains', showLeaves: true, figRoots: true };
const got = { wood: null, roots: null, leaves: null, drapes: null };
// the page's grid and leaf cloud keep all they are given; what they would draw is caught instead
const grid = take('  class TreeVoxelGrid {', '\n  }\n').replace(/emit\(mb, ox[\s\S]*$/, 'emit() { caught(this.cells); }\n  }\n');
const { cork, fig } = new Function('T', 'STATE', 'caught', 'emitLeafCloud', [take('  function hash3(', '\n  }\n'), grid,
  take('  function addCorkwood(', '\n  }\n'), take('  function addRockFig(', '\n  }\n')].join('\n') + '\nreturn { cork: addCorkwood, fig: addRockFig };')(
  T, STATE, (cells) => { got.wood = []; got.roots = []; for (const [k, c] of cells) got[c.role === 'root' ? 'roots' : 'wood'].push(k); },
  (mb, leaves) => { got.leaves = [...leaves].map(([k, t]) => k + ',' + t); });
const draw = { addCross: (x, y, z) => got.drapes.push([x - 0.5, y, z - 0.5].join(',')) };
// a fig's roots down a plain face, the page's "joints" bench
const ROOTS = [[[0.0, 0.4, 0.5], [0.1, 0.1, 1.5], [0.2, -1.8, 1.8]], [[-0.3, 0.4, 0.3], [-1.2, 0.0, 1.2], [-1.5, -1.8, 1.5]], [[0.4, 0.4, 0.0], [1.4, -0.1, 0.4], [1.7, -1.8, 0.6]]];
const out = [];
for (const [tree, forms] of [['CORKWOOD', ['sapling', 'young', 'form_a', 'form_b', 'ancient', 'dead']], ['ROCK_FIG', ['sapling', 'cliff_hugger', 'ancient']]])
  for (const form of forms) for (const yaw of [0, 0.2, 0.35, -0.2, 0.45, 0.25, 0.3, -0.55, 0.7, -0.75]) {
    got.drapes = [];
    if (tree === 'CORKWOOD') cork(draw, form, 0, 0, 0, yaw); else fig(draw, form, 0, 0, 0, form === 'sapling' ? [] : ROOTS, yaw);
    out.push({ tree, form, yaw, wood: got.wood.sort(), roots: got.roots.sort(), leaves: got.leaves.sort(), drapes: [...new Set(got.drapes)].sort() });
  }
const file = path.join(root, 'savanna/src/test/resources/steppe_trees_page.json.gz');
fs.writeFileSync(file, zlib.gzipSync(JSON.stringify(out), { level: 9 }));
for (const t of out) if (t.yaw === 0) console.log(t.tree, t.form, t.wood.length + ' cells, ' + t.roots.length + ' of roots, ' + t.leaves.length + ' leaves, ' + t.drapes.length + ' hanging');
console.log(file, fs.statSync(file).size + ' bytes');
