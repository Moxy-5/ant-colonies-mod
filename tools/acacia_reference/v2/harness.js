// Loads the tree code of Neon's acacia page (V2, the 2026-12-01 remake: references/workshop/acacias/acacia_9_stages_viewer.html)
// into Node, so the checks run the page's own code (made 2026-12-01 for docs/handoff/acacia_checks.md).
//
// It takes the page's code between these lines (keep them, or tell Claude when they change):
//   `const STAGES = [`        up to the `// 2. MATH` banner        (the stage list)
//   `function mulberry32(`    up to `function buildAtlasCanvas(`  (maths, noise, TILES)
//   `class MeshBuilder`       up to the `// 6. WEBGL` banner        (mesh builder, QuarterGrid, the tree code)
// and runs it unchanged but for one line: buildStageMesh's return also hands back its wood and leaf maps (the hook is
// the line `counts: mb.counts, height: sk.height,`). The atlas, WebGL and page controls are left out, so the tree code
// must not call them. If the page defines `treeShape(species, form, seedNum, age, opts)` (asked of Neon in the card),
// it is returned too and the checks use it for every game day.
const fs = require('fs');
const vm = require('vm');

function load(pagePath) {
  const lines = fs.readFileSync(pagePath, 'utf8').split(/\r?\n/);
  const cut = (fromRe, toRe, what) => {
    const a = lines.findIndex(l => fromRe.test(l));
    const b = a < 0 ? -1 : lines.findIndex((l, i) => i > a && toRe.test(l));
    if (a < 0 || b < 0) throw new Error(`the page has changed: can't find ${what} (${fromRe} .. ${toRe}); see the top of harness.js`);
    return lines.slice(a, b).join('\n');
  };
  let code = [
    cut(/^\s*const STAGES = \[/, /^\s*\/\/\s*2\.\s*MATH/, 'the stage list'),
    cut(/^\s*function mulberry32\(/, /^\s*function buildAtlasCanvas\(/, 'the maths and TILES'),
    cut(/^\s*class MeshBuilder/, /^\s*\/\/\s*6\.\s*WEBGL/, 'the mesh builder and tree code'),
  ].join('\n');
  const hook = 'counts: mb.counts, height: sk.height,';
  const hooked = code.includes(hook);
  if (hooked) code = code.replace(hook, 'counts: mb.counts, _trunk: trunkMap, _qg: qg, _leaf: leafMap, _sk: sk, height: sk.height,');
  code += `
;({ STAGES, TILES, buildSkeleton, buildStageMesh,
    treeShape: typeof treeShape === 'function' ? treeShape : null, hooked: ${hooked} });`;
  const api = vm.runInNewContext(code, { Math, Map, Set, Array, Int8Array, Int16Array, Int32Array, Uint8Array,
    Float32Array, Float64Array, Number, Object, JSON, BigInt, console });
  if (!api.hooked && !api.treeShape) {
    throw new Error('neither treeShape(...) nor the buildStageMesh return line (`' + hook + '`) is in the page: see harness.js');
  }
  return api;
}

module.exports = { load };
