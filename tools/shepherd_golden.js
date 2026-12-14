// Neon's shepherd's trees as the approved page grows them, taken from the page's own code run as it stands
// (references/shepherds_tree/neon_trunk_studio_v3.html: buildTreeGeometry, its branches "1 Sculpted Planar Y-Arches" and
// its trunk "Gentle 0.5b Lean", the ones approved 2026-12-13), and the young tree of the page before it, the only one that
// shows one (neon_studio_v2.html: buildShepherdsTree, 'young'), for the build's check that the game grows the same trees
// (ShepherdShapeTest):
//
//     node tools/shepherd_golden.js
//
// writes savanna/src/test/resources/shepherd_shapes_page.json.gz: each form, living and dead, with its wood's cells
// ("x,y,z" in quarters of a block from its foot block's corner; a dead one's branches lying round it left out, the game
// lays those by itself) and its leaves ("x,y,z" in blocks, and which of the page's three leaves; the older page has two,
// its young tree's underside darkened by a tint: "MAIN").
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const root = path.join(__dirname, '..');
const page = fs.readFileSync(path.join(root, 'references/shepherds_tree/neon_trunk_studio_v3.html'), 'utf8').replace(/\r\n/g, '\n');
const take = (from, end) => {
  const at = page.indexOf(from);
  if (at < 0) throw new Error('not on the page: ' + from);
  return page.slice(at, page.indexOf(end, at) + end.length);
};
const build = new Function([take('  function hash2(', '\n  }\n'), take('  const TILE = {', '};'), take('  function buildTreeGeometry(', '\n  }\n')].join('\n')
  + '\nreturn (form, dead) => ({ TILE, ...buildTreeGeometry(form, "y_arches", dead, { showRoots: true, formAMode: "gentle_lean" }) });')();
const out = [];
for (const [form, name] of [['form_a', 'FORK'], ['form_b', 'WIND'], ['ancient', 'ANCIENT']]) for (const dead of [false, true]) {
  const tree = build(form, dead), wood = new Set();
  const box = (x, y, z, w, h, d) => { for (let i = 0; i < w; i++) for (let j = 0; j < h; j++) for (let k = 0; k < d; k++) wood.add([x + i, y + j, z + k].join(',')); };
  for (const k of tree.halfSet) { const [x, y, z] = k.split(',').map(Number); box(2 * x, 2 * y, 2 * z, 2, 2, 2); }
  // the roots are its four whole-block-wide steps; what is thinner than a block lies loose on the ground
  for (const c of tree.extraCubes) if (c.w === 1 && c.d === 1) box(4 * c.x, 4 * c.y, 4 * c.z, 4, 4 * c.h, 4);
  const leaf = { [tree.TILE.LEAF_FLUSH]: 'FLUSH', [tree.TILE.LEAF_MAIN]: 'MAIN', [tree.TILE.LEAF_SHADE]: 'SHADE' };
  out.push({ form: name, dead, wood: [...wood].sort(), leaves: tree.leafCubes.map(l => [l.x, l.y, l.z, leaf[l.tile]].join(',')).sort() });
}
// the young tree: the older page's own maker, its boxes caught as it lays them, each to the nearest quarter of a block
{
  const old = fs.readFileSync(path.join(root, 'references/shepherds_tree/neon_studio_v2.html'), 'utf8').replace(/\r\n/g, '\n');
  const from = (name) => { const at = old.indexOf('function ' + name + '('); if (at < 0) throw new Error('not on the older page: ' + name); return old.slice(at, old.indexOf('\n}\n', at) + 3); };
  const wood = new Set(), leaves = [], to = (v) => Math.round(v * 4);
  const boxes = { addBox(x0, y0, z0, x1, y1, z1) { for (let x = to(x0); x < to(x1); x++) for (let y = to(y0); y < to(y1); y++) for (let z = to(z0); z < to(z1); z++) wood.add([x, y, z].join(',')); } };
  const crown = { addBox(x, y, z, x1, y1, z1, mats) { leaves.push([x, y, z, mats.all === 'leaves_flush' ? 'FLUSH' : 'MAIN'].join(',')); } };
  new Function([from('hash2'), from('addConnectedLimb'), from('buildCanopyLobes'), from('buildShepherdsTree')].join('\n') + '\nreturn buildShepherdsTree;')()(boxes, crown, 0, 0, 'young', true, null);
  out.push({ form: 'YOUNG', dead: false, wood: [...wood].sort(), leaves: leaves.sort() });
}
const file = path.join(root, 'savanna/src/test/resources/shepherd_shapes_page.json.gz');
fs.writeFileSync(file, zlib.gzipSync(JSON.stringify(out), { level: 9 }));
for (const t of out) console.log(t.form, t.dead ? 'dead' : 'living', t.wood.length + ' cells, ' + t.leaves.length + ' leaves');
console.log(file, fs.statSync(file).size + ' bytes');
