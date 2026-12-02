// The Java port's reference for Neon's V2 acacias (docs/plans/acacia-remake.md, step 3, 2026-12-01): runs the page's own
// treeShape for the 12 reference trees (umbrella and camel, forms A and B, seeds 1 to 3) on every game day (3 to 130,
// ages 0.06 to 1.25 as TreeLife grows a tree) and every way of dying (snag, shedding at five points, fallen; died at the
// ages 0.5, 0.8, 1.0, 1.12, 1.25), and writes a fingerprint of each shape to
// savanna/src/test/resources/acacia_v2_reference.json.gz. AcaciaPortTest makes the same shapes in Java and compares.
//
// Usage: node tools/acacia_reference/v2/dump.js [page] [--show tree case]
//   page   default references/workshop/acacias/acacia_9_stages_viewer.html
//   --show umbrella_A_s1 12   prints case 12 of that tree in full (sorted), to compare by hand with the Java side's
//                             AcaciaPortTest.show(...) when a fingerprint differs.
//
// A fingerprint: for each part (trunk, limbs, leaves, roots, hanging, dropped) its count and a 32-bit FNV-1a hash of
// its entries sorted (whole numbers only: x y z and tile for the trunk; ix iy iz tier tile for the limbs; x y z rim
// tile for the leaves; x z step for the roots; x y z kind (thorns 0, wisp 1, pods 2) for the hanging; ix iy iz for the
// dropped), and the nest anchor doubled (whole numbers), or null. Also the page's own face counts at its stages (faces),
// and the big seeds (BIG_SEEDS) at a few ages.
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const crypto = require('crypto');
const { load } = require('./harness.js');

const args = process.argv.slice(2);
const showAt = args.indexOf('--show');
const show = showAt >= 0 ? { tree: args[showAt + 1], at: Number(args[showAt + 2]) } : null;
const pageArg = args.find((a, i) => !a.startsWith('--') && (showAt < 0 || (i !== showAt + 1 && i !== showAt + 2)));
const root = path.join(__dirname, '..', '..', '..');
const page = pageArg || path.join(root, 'references', 'workshop', 'acacias', 'acacia_9_stages_viewer.html');
const out = path.join(root, 'savanna', 'src', 'test', 'resources', 'acacia_v2_reference.json.gz');

const api = load(page);
if (!api.treeShape) throw new Error('the page has no treeShape(...)');
const pageSha = crypto.createHash('sha256').update(fs.readFileSync(page)).digest('hex');

// TreeLife's ages: a seedling 3 days (0 to 0.06), then 27 days to grown (1.0), then 100 days to ancient (1.25).
const ageAt = (d) => d < 3 ? d / 3 * 0.06 : d < 30 ? 0.06 + (d - 3) / 27 * 0.94 : Math.min(1.25, 1 + (d - 30) / 100 * 0.25);
const DEATH_AGES = [0.5, 0.8, 1.0, 1.12, 1.25];
const SHED_T = [0, 0.25, 0.5, 0.75, 1];

function cases() {
  const list = [];
  for (let d = 3; d <= 130; d++) list.push({ day: d, age: ageAt(d), dead: 'none' });
  for (const at of DEATH_AGES) {
    list.push({ age: at, dead: 'snag', deadAt: at });
    for (const s of SHED_T) list.push({ age: at, dead: 'shed', deadAt: at, shedT: s });
    list.push({ age: at, dead: 'fallen', deadAt: at });
  }
  return list;
}

const HANG = { thorns: 0, wisp: 1, pods: 2 };
function rows(shape) {
  return {
    trunk: shape.trunk.map(c => [c.x, c.y, c.z, c.tile]),
    limbs: shape.limbs.map(c => [c.ix, c.iy, c.iz, c.tier, c.tile]),
    leaves: shape.leaves.map(c => [c.x, c.y, c.z, c.kind === 'slab8' ? 1 : 0, c.tile]),
    roots: shape.roots.map(c => [c.x, c.z, c.step]),
    hanging: shape.hanging.map(c => [c.x, c.y, c.z, HANG[c.kind]]),
    dropped: shape.dropped.map(c => [c.ix, c.iy, c.iz]),
  };
}
const cmp = (a, b) => { for (let i = 0; i < a.length; i++) if (a[i] !== b[i]) return a[i] - b[i]; return 0; };
function fnv(list) {
  let h = 0x811c9dc5 | 0;
  for (const row of list) for (const v of row) {
    const w = v | 0;
    for (let b = 0; b < 4; b++) { h ^= (w >>> (8 * b)) & 255; h = Math.imul(h, 16777619); }
  }
  return h >>> 0;
}

function shapeOf(sp, form, seed, c) {
  const opts = c.dead === 'none' ? {} : { dead: c.dead, deadAt: c.deadAt, shedT: c.shedT };
  return api.treeShape(sp, form, seed, c.age, opts);
}

if (show) {
  const [sp, form, s] = show.tree.split('_');
  const c = cases()[show.at];
  const r = rows(shapeOf(sp, form, Number(s.slice(1)), c));
  console.log(JSON.stringify(c));
  for (const [part, list] of Object.entries(r)) {
    list.sort(cmp);
    console.log(`${part} ${list.length}`);
    for (const row of list) console.log('  ' + row.join(' '));
  }
  process.exit(0);
}

// The tree book's seeds run to 100,000 (the plan's pick 2): a few big seeds at a few ages, so the port is checked where the
// seed's sums are largest (step 5, 2026-12-01).
const BIG_SEEDS = [777, 54321, 100000];
const bigCases = () => [0.06, 0.3, 0.74, 1.0, 1.25].map(age => ({ age, dead: 'none' })).concat([{ age: 1.0, dead: 'snag', deadAt: 1.0 }]);

function treeCases(name) {
  const [sp, form, s] = name.split('_');
  const seed = Number(s.slice(1));
  const list = [];
  for (const c of (seed > 3 ? bigCases() : cases())) {
    const shape = shapeOf(sp, form, seed, c);
    const r = rows(shape);
    const n = {}, h = {};
    for (const [part, l] of Object.entries(r)) { l.sort(cmp); n[part] = l.length; h[part] = fnv(l); }
    const a = shape.nest && shape.nest.anchor;
    list.push({ ...c, n, h, nest: a ? a.map(v => Math.round(v * 2)) : null });
  }
  return list;
}

// The page's own face counts at its stages (buildStageMesh: trunk with root steps, limbs, canopy with the hanging crosses at
// two faces each; the ground and the decorations left out), and its hanging count, for AcaciaFacesTest.
function pageFaces(name) {
  const [sp, form, s] = name.split('_');
  const seed = Number(s.slice(1));
  const out = {};
  api.STAGES.forEach((st, i) => {
    if (st.id === 'seedling') return;
    const m = api.buildStageMesh(sp, form, i, false, false, false, seed);
    const shape = api.treeShape(sp, form, seed, st.age, st.id === 'snag' || st.id === 'shed' || st.id === 'fallen'
      ? { dead: st.id, deadAt: st.age, shedT: 1 } : {});
    out[st.id] = { age: st.age, trunk: m.counts.trunk, limbs: m.counts.limbs, canopy: m.counts.canopy, hanging: shape.hanging.length };
  });
  return out;
}

// One tree a child process (--one <tree>, its cases as JSON on stdout), all 12 side by side.
const oneAt = args.indexOf('--one');
if (oneAt >= 0) {
  const one = args[oneAt + 1];
  process.stdout.write(JSON.stringify({ cases: treeCases(one), faces: Number(one.split('_')[2].slice(1)) > 3 ? null : pageFaces(one) }));
  process.exit(0);
}
const names = [];
for (const sp of ['umbrella', 'camel']) for (const form of ['A', 'B']) for (const seed of [1, 2, 3, ...BIG_SEEDS]) names.push(`${sp}_${form}_s${seed}`);
const { spawn } = require('child_process');
const t0 = Date.now();
Promise.all(names.map(name => new Promise((res, rej) => {
  const ch = spawn(process.execPath, [__filename, page, '--one', name], { stdio: ['ignore', 'pipe', 'inherit'] });
  let buf = '';
  ch.stdout.on('data', d => { buf += d; });
  ch.on('close', code => {
    if (code !== 0) return rej(new Error(`${name} failed (${code})`));
    process.stdout.write(`${name} `);
    res([name, JSON.parse(buf)]);
  });
}))).then(results => {
  const trees = Object.fromEntries(results.map(([n, r]) => [n, r.cases]));
  const faces = Object.fromEntries(results.filter(([, r]) => r.faces).map(([n, r]) => [n, r.faces]));
  const doc = { faces, page: path.relative(root, page).split(path.sep).join('/'), pageSha256: pageSha, made: new Date().toISOString(), trees };
  fs.writeFileSync(out, zlib.gzipSync(JSON.stringify(doc)));
  console.log(`\n${names.length} trees, ${trees[names[0]].length} cases each, ${((Date.now() - t0) / 1000).toFixed(0)} s -> ${path.relative(root, out)}`);
}).catch(e => { console.error(e); process.exit(1); });
