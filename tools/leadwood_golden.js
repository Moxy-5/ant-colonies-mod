// The quarter-block cubes of Neon's three leadwoods, taken from the approved page's own code run as it stands
// (references/deadwood_flats/neon_intro_and_trees.html: addLeadwoodSentinel, addBrokenStag, addFallenTrunk), for the
// build's check that the game grows the same trees (LeadwoodShapeTest), and of the two the dead forest added, the old giant
// and the slim pole, from the page the user picked it on (tools/dead_forest_look.js, its FOREST):
//
//     node tools/leadwood_golden.js
//
// writes savanna/src/test/resources/leadwood_shapes_page.json.gz: each tree's form, yaw and scale as the page places
// them, and its cells ("x,y,z" in quarters from its foot block's corner; none under the ground).
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const root = path.join(__dirname, '..');
const page = fs.readFileSync(path.join(root, 'references/deadwood_flats/neon_intro_and_trees.html'), 'utf8').replace(/\r\n/g, '\n');
const take = name => {
  const at = page.indexOf('  function ' + name + '(');
  if (at < 0) throw new Error('not on the page: ' + name);
  return page.slice(at, page.indexOf('\n  }\n', at) + 5);
};
const boxes = [];
const run = new Function('state', 'pushBox', 'addGrassStar', 'hash2',
  ['addDeadLimb', 'addLeadwoodSentinel', 'addBrokenStag', 'addFallenTrunk'].map(take).join('\n')
  + '\nreturn { SENTINEL: addLeadwoodSentinel, STAG: addBrokenStag, TRUNK: addFallenTrunk };');
// (a limb's cube has six numbers and a turn; the two flat pieces of bark at a sentinel's foot have no turn)
const make = run({ tufts: false }, (x0, y0, z0, x1, y1, z1, top, side, tint, rot) => {
  if (rot !== undefined) boxes.push([x0, y0, z0, x1, y1, z1]);
}, () => {}, () => 0);
const placed = [['SENTINEL', 25, 0.96], ['SENTINEL', -52, 1.08], ['SENTINEL', 85, 0.90], ['SENTINEL', 110, 0.88], ['SENTINEL', 15, 0.95], ['SENTINEL', 0, 1],
  ['STAG', 130, 1], ['STAG', 155, 1], ['STAG', -35, 1], ['STAG', 20, 1], ['TRUNK', -28, 1], ['TRUNK', 34, 1], ['TRUNK', -15, 1], ['TRUNK', -18, 1]];
const out = placed.map(([form, yaw, scale]) => {
  boxes.length = 0;
  make[form](0.5, 0, 0.5, yaw, scale);
  const cells = new Set();
  for (const b of boxes) {
    // a cube of an odd size lies an eighth off the quarter grid: the cells whose middles it covers, moved the same way always
    const n = Math.round((b[3] - b[0]) * 4), at = [0, 1, 2].map(i => Math.floor(b[i] * 4 + 0.5));
    for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) for (let k = 0; k < n; k++) if (at[1] + j >= 0) cells.add([at[0] + i, at[1] + j, at[2] + k].join(','));
  }
  return { form, yaw, scale, cells: [...cells].sort() };
});
const look = fs.readFileSync(path.join(root, 'tools/dead_forest_look.js'), 'utf8').replace(/\r\n/g, '\n');
const forest = look.slice(look.indexOf('const FOREST = `') + 16, look.indexOf('const LOOKS ='));
const { lay, FORMS } = new Function(forest + '\nreturn { lay, FORMS };')();
for (const [form, yaw, scale] of [['GIANT', 0, 1], ['GIANT', 25, 0.9], ['GIANT', -52, 1.12], ['POLE', 0, 1], ['POLE', 110, 0.88], ['POLE', -35, 1.1]]) {
  const F = FORMS[form.toLowerCase()], ca = Math.cos(yaw * Math.PI / 180), sa = Math.sin(yaw * Math.PI / 180), big = scale * F.big, cells = new Set();
  for (const limb of F.limbs) lay(cells, limb, 1, (x, y, z) => [0.5 + (x * ca - z * sa) * big, y * big, 0.5 + (x * sa + z * ca) * big], F);
  out.push({ form, yaw, scale, cells: [...cells].map(c => [Math.floor(c / 65536) - 64, (Math.floor(c / 256) & 255) - 16, (c & 255) - 64].join(',')).sort() });
}
const file = path.join(root, 'savanna/src/test/resources/leadwood_shapes_page.json.gz');
fs.writeFileSync(file, zlib.gzipSync(JSON.stringify(out), { level: 9 }));
for (const t of out) console.log(t.form, t.yaw, t.scale, t.cells.length + ' cells');
console.log(file, fs.statSync(file).size + ' bytes');
