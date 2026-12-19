// Neon's five river trees of the highland as the approved page grows them, taken from the page's own code run as it stands
// (references/rocky_steppe/river_groves_pass2_studio.html: TreeVoxelGrid, buildTree):
//
//     node tools/river_trees_golden.js
//
// writes the game's shapes, savanna/src/main/resources/assets/antcolonies/trees/river_trees.json: for each tree and form what
// the page lays, in its order (a whole block; a brush; a bough's bent line; a ball of leaves; the willow's hanging leaves),
// read by tree/river/RiverTreeShape; and savanna/src/test/resources/river_trees_page.json.gz, every form at several turns
// cell for cell, for the build's check that the game grows the same trees (RiverTreeShapeTest). Change a shape on the page
// first, then run this.
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const root = path.join(__dirname, '..');
const page = fs.readFileSync(path.join(root, 'references/rocky_steppe/river_groves_pass2_studio.html'), 'utf8').replace(/\r\n/g, '\n');
const take = (from, end) => {
  const at = page.indexOf(from);
  if (at < 0) throw new Error('not on the page: ' + from);
  return page.slice(at, page.indexOf(end, at) + end.length);
};
const put = (code, at, more) => { if (code.split(at).length !== 2) throw new Error('not once on the page: ' + at); return code.replace(at, () => more + at); };
// the page's leaves by what they are to the tree: its crown, the crown's underside, the odd one out (fruit, russet)
const T = new Proxy({}, { get: (_, k) => k });
const STATE = { showLeaves: true };
let laid, got;
const note = (...what) => laid.push(what);
const grid = take('  class TreeVoxelGrid {', '\n  }\n').replace(/emit\(mb, ox[\s\S]*$/, 'emit() { caught(this.cells); }\n  }\n');
let build = take('  function buildTree(', '\n  }\n');
build = put(build, 'if (dead) return;', "note('leaves', cx, cy, cz, rx, ry, rz, topT, botT, seed, opts);\n");
build = put(build, "if (dead || kind !== 'willow') return;", "note('drapes', minY, seed);\n");
build = build.replace(/tg\.stampFullBlock\(/g, '(note("block"), whole)(tg, ').replace(/tg\.stampBrush\(/g, 'brush(tg, ')
  .replace('=> tg.taperPath(pts.map(rotPt), sA, sB, split)', "=> { note('bough', pts, sA, sB, split); tg.taperPath(pts.map(rotPt), sA, sB, split); }");
build = build.replace(/\(note\("block"\), whole\)/g, 'whole');
const whole = (tg, x, y, z) => { note('block', x, y, z); tg.stampFullBlock(x, y, z); };
const brush = (tg, x, y, z, q, tier) => { note('brush', x, y, z, q); tg.stampBrush(x, y, z, q, tier); };
const { tree, PAL } = new Function('T', 'STATE', 'caught', 'emitLeaves', 'note', 'whole', 'brush', [take('  function hash3(', '\n  }\n'), grid, take('  const PAL = {', '\n  };\n'), build].join('\n')
  + '\nreturn { tree: buildTree, PAL };')(T, STATE, cells => { got.wood = [...cells.keys()]; }, (mb, leaves) => { got.leaves = leaves; }, note, whole, brush);
const NAMES = { willow: 'river_willow', waterberry: 'waterberry', olive: 'wild_olive', bushwillow: 'river_bushwillow', fever: 'fever_tree' };
const FORMS = ['sapling', 'young', 'form_a', 'form_b', 'ancient', 'dead'];
const shapes = {}, out = [];
for (const kind of Object.keys(NAMES)) for (const form of FORMS) for (const yaw of [0, 0.2, 0.35, -0.2, 0.45, -0.55, 0.7, -0.75]) {
  const p = PAL[kind], leaf = t => t === p.lTop ? 'MAIN' : t === p.lBot ? 'SHADE' : t === p.alt ? 'ODD' : (() => { throw new Error(kind + ' ' + t); })();
  laid = []; got = { wood: [], leaves: new Map(), drapes: new Set() };
  tree({ addDrape: (x, y, z) => got.drapes.add([x, y, z].join(',')) }, kind, form, 0, 0, 0, yaw);
  if (yaw === 0) (shapes[NAMES[kind]] ??= {})[form] = laid.filter(l => form !== 'dead' || l[0] !== 'leaves').filter(l => l[0] !== 'drapes' || kind === 'willow' && form !== 'dead').map(l => l[0] !== 'leaves' ? l
    : [...l.slice(0, 7), leaf(l[7]), leaf(l[8]), l[9], l[10].flat ? 1 : 0, l[10].alt ? leaf(l[10].alt) : 'MAIN', l[10].alt ? l[10].altP ?? 0 : 0, l[10].air ?? 0.34]);
  const dead = form === 'dead';
  out.push({ tree: NAMES[kind], form, yaw, wood: got.wood.sort(), leaves: dead ? [] : [...got.leaves].map(([k, t]) => k + ',' + leaf(t)).sort(), drapes: [...got.drapes].filter(k => !got.leaves.has(k)).sort() });
}
const game = path.join(root, 'savanna/src/main/resources/assets/antcolonies/trees/river_trees.json');
fs.mkdirSync(path.dirname(game), { recursive: true });
fs.writeFileSync(game, '{\n' + Object.entries(shapes).map(([k, f]) => JSON.stringify(k) + ': {\n' + Object.entries(f).map(([n, l]) => '  ' + JSON.stringify(n) + ': [\n' + l.map(x => '    ' + JSON.stringify(x)).join(',\n') + ']').join(',\n') + '}').join(',\n') + '\n}\n');
const file = path.join(root, 'savanna/src/test/resources/river_trees_page.json.gz');
fs.writeFileSync(file, zlib.gzipSync(JSON.stringify(out), { level: 9 }));
for (const t of out) if (t.yaw === 0) console.log(t.tree, t.form, t.wood.length + ' cells, ' + t.leaves.length + ' leaves, ' + t.drapes.length + ' hanging');
console.log(fs.statSync(game).size + ' and ' + fs.statSync(file).size + ' bytes');
