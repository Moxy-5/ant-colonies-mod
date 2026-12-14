// Neon's mopanes as the approved page builds them, taken from the page's own code run as it stands
// (references/red_thornveld/neon_mopane.html: emitVariant3, "cozy draped bushveld", the one approved), for the build's check
// that the game grows the same trees (MopaneShapeTest):
//
//     node tools/mopane_golden.js
//
// writes savanna/src/test/resources/mopane_shapes_page.json: each form, living and dead, with its wood's and its leaves' blocks
// ("x,y,z" from its foot; a leaf may lie in a block of wood, as the page draws them).
const fs = require('fs'), path = require('path');
const root = path.join(__dirname, '..');
const page = fs.readFileSync(path.join(root, 'references/red_thornveld/neon_mopane.html'), 'utf8').replace(/\r\n/g, '\n');
const take = (from, end) => {
  const at = page.indexOf(from);
  if (at < 0) throw new Error('not on the page: ' + from);
  return page.slice(at, page.indexOf(end, at) + end.length);
};
const maker = new Function(take('function hash2(', '\n}\n') + '\nreturn new (class {\n' + take('  addDisk(', '\n  }\n') + take('  emitVariant3(', '\n  }\n')
  + '\n  fullLog(cx, y, cz, dx, dy, dz) { this.wood.push([dx, dy, dz].join(",")); }\n  emitLeafCloud(cx, y, cz, leaves) { this.leaves = [...leaves]; }\n})();')();
const out = [];
for (const [form, name] of [['coppiced', 'SCRUB'], ['twin', 'BUSHVELD'], ['cathedral', 'CATHEDRAL']]) for (const dead of [false, true]) {
  Object.assign(maker, { wood: [], leaves: [] });
  maker.emitVariant3(0, 0, 0, 'copper', true, form, dead);
  out.push({ form: name, dead, wood: maker.wood.sort(), leaves: maker.leaves.sort() });
}
const file = path.join(root, 'savanna/src/test/resources/mopane_shapes_page.json');
fs.writeFileSync(file, JSON.stringify(out) + '\n');
for (const t of out) console.log(t.form, t.dead ? 'dead' : 'living', t.wood.length + ' logs, ' + t.leaves.length + ' leaves');
