// The Java port's reference (docs/plans/acacia-remake.md, step 1, 2026-11-30): runs the tree code of Neon's page for the
// 18 reference trees (umbrella and camel, forms A to C, seeds 1 to 3) and writes one file a tree,
// savanna/src/test/resources/acacia_reference/<species>_<form>_s<seed>.json.gz, then reads every file back and checks it.
//
// Usage: node tools/acacia_reference/dump.js <page> [out folder]
//
// A file holds:
//   page, pageSha256      which page made it (the port is checked against exactly this page)
//   tree                  species, form, seed;  tiles: the page's tile numbers by name
//   skeleton              generateSkeleton's result, every number as the page made it (functions left out)
//   stages.<name>         the nine stages in full:
//     wood.<S>            a grid of S cubes a block: xyz (x, y, z of each cube, in cubes, sorted by key) and tile
//     leaves              step (block height of a cell) and per cell: x, yi, z, rim, tone, fringe, wisp (turn or null)
//     planes              every crossed-plane pair drawn (the page's crossPlane arguments: wisps, the seedling's leaves)
//     thorns              per thorn: base x y z, radius, tip x y z;   pods: per pod: x y z, yaw
//     quads               the page's own face counts (wood, leaves, extras), for the check
//   days                  the tree day by day at normal speed (tree.js: game days 3 to 130, ages 0.06 to 1.25):
//     base                day 3 in full (wood and leaf cells)
//     steps[]             each next day: day, age, old, stage, and per grid the cubes added (xyz, tile), lost (xyz)
//                         and retiled (xyz, tile), the leaf cells added and lost (x, yi, z), and the day's counts
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const crypto = require('crypto');
const R = require('./tree.js');

const page = process.argv[2];
if (!page) throw new Error('give the viewer page');
const outDir = process.argv[3] || path.join(__dirname, '..', '..', 'savanna', 'src', 'test', 'resources', 'acacia_reference');
R.load(page);
const { api } = R.load(page);
const pageSha = crypto.createHash('sha256').update(fs.readFileSync(page)).digest('hex');

const sortedKeys = m => [...m.keys()].sort((a, b) => a - b);
function woodOut(grids) {
  const out = {};
  for (const [S, cubes] of Object.entries(grids)) {
    const xyz = [], tile = [];
    for (const k of sortedKeys(cubes)) { xyz.push(...R.unkey(k)); tile.push(cubes.get(k)); }
    out[S] = { xyz, tile };
  }
  return out;
}
function leavesOut(t) {
  const L = [...t.leaves].sort((a, b) => a.yi - b.yi || a.z - b.z || a.x - b.x);
  return {
    step: t.leafStep,
    x: L.map(l => l.x), yi: L.map(l => l.yi), z: L.map(l => l.z),
    rim: L.map(l => l.rim ? 1 : 0), tone: L.map(l => l.tone), fringe: L.map(l => l.fringe ? 1 : 0),
    wisp: L.map(l => l.wisp),
  };
}
const leafKey = l => l.x + ',' + l.yi + ',' + l.z;

function stageOut(t) {
  return {
    wood: woodOut(t.grids), leaves: leavesOut(t), planes: t.planes,
    thorns: t.thorns.map(h => [...h.p, h.r, ...h.tip]), pods: t.pods.map(p => [...p.p, p.yaw]),
    quads: t.quads,
  };
}

function diff(prev, cur) {
  const wood = {};
  for (const S of new Set([...Object.keys(prev.grids), ...Object.keys(cur.grids)])) {
    const a = prev.grids[S] || new Map(), b = cur.grids[S] || new Map();
    const added = { xyz: [], tile: [] }, lost = { xyz: [] }, retiled = { xyz: [], tile: [] };
    for (const k of sortedKeys(b)) {
      if (!a.has(k)) { added.xyz.push(...R.unkey(k)); added.tile.push(b.get(k)); }
      else if (a.get(k) !== b.get(k)) { retiled.xyz.push(...R.unkey(k)); retiled.tile.push(b.get(k)); }
    }
    for (const k of sortedKeys(a)) if (!b.has(k)) lost.xyz.push(...R.unkey(k));
    if (added.tile.length || lost.xyz.length || retiled.tile.length) wood[S] = { added, lost, retiled };
  }
  const la = new Set(prev.leaves.map(leafKey)), lb = new Set(cur.leaves.map(leafKey));
  const leaves = {
    added: cur.leaves.filter(l => !la.has(leafKey(l))).flatMap(l => [l.x, l.yi, l.z]),
    lost: prev.leaves.filter(l => !lb.has(leafKey(l))).flatMap(l => [l.x, l.yi, l.z]),
  };
  return { wood, leaves };
}
const woodCount = t => Object.values(t.grids).reduce((n, m) => n + m.size, 0);

fs.mkdirSync(outDir, { recursive: true });
let totalBytes = 0;
for (const tr of R.TREES) {
  const sk = R.skeleton(page, tr);
  const doc = { made: new Date().toISOString().slice(0, 10), page: path.basename(page), pageSha256: pageSha,
    tree: { species: tr.species, form: tr.form, seed: tr.seed }, tiles: api.T, skeleton: JSON.parse(JSON.stringify(sk)),
    stages: {}, days: null };
  for (const st of R.STAGES) doc.stages[st] = stageOut(R.grow(page, sk, st));
  let prev = null;
  const steps = [];
  for (let day = R.FIRST_DAY; day <= R.LAST_DAY; day++) {
    const d = R.dayStage(day);
    const cur = R.grow(page, sk, d.stage, d.cfg);
    if (!prev) doc.days = { speed: 1, from: R.FIRST_DAY, to: R.LAST_DAY,
      base: { day, age: d.age, old: d.old, stage: d.stage, wood: woodOut(cur.grids), leaves: cur.leaves.map(leafKey).length ? leavesOut(cur) : null } };
    else steps.push({ day, age: d.age, old: d.old, stage: d.stage, ...diff(prev, cur),
      count: { wood: woodCount(cur), leaves: cur.leaves.length } });
    prev = cur;
  }
  doc.days.steps = steps;
  const gz = zlib.gzipSync(JSON.stringify(doc), { level: 9 });
  fs.writeFileSync(path.join(outDir, tr.name + '.json.gz'), gz);
  totalBytes += gz.length;
  console.log(`${tr.name}: ${(gz.length / 1024).toFixed(0)} KB`);
}
console.log(`all: ${(totalBytes / 1024 / 1024).toFixed(2)} MB in ${outDir}`);

// --- read every file back and check it against the page --------------------------------------------------------------
function gridsFrom(wood) {
  const grids = {};
  for (const [S, g] of Object.entries(wood)) {
    const m = new Map();
    for (let i = 0; i < g.tile.length; i++) m.set(R.key3(g.xyz[3 * i], g.xyz[3 * i + 1], g.xyz[3 * i + 2]), g.tile[i]);
    grids[S] = m;
  }
  return grids;
}
const same = (a, b) => {
  const ka = Object.keys(a).filter(S => a[S].size), kb = Object.keys(b).filter(S => b[S].size);
  if (ka.sort().join() !== kb.sort().join()) return false;
  for (const S of ka) {
    if (a[S].size !== b[S].size) return false;
    for (const [k, v] of a[S]) if (b[S].get(k) !== v) return false;
  }
  return true;
};
let bad = 0;
for (const tr of R.TREES) {
  const doc = JSON.parse(zlib.gunzipSync(fs.readFileSync(path.join(outDir, tr.name + '.json.gz'))));
  const problems = [];
  for (const st of R.STAGES) {
    const s = doc.stages[st], grids = gridsFrom(s.wood);
    if (R.pageFaces(grids) !== s.quads.wood) problems.push(`${st}: wood faces ${R.pageFaces(grids)} from the file, the page drew ${s.quads.wood}`);
  }
  // rebuild every day from the diffs; day 30 must be the grown stage and the last day the ancient stage
  const grids = gridsFrom(doc.days.base.wood);
  let leaves = new Set((doc.days.base.leaves ? doc.days.base.leaves.x.map((x, i) => x + ',' + doc.days.base.leaves.yi[i] + ',' + doc.days.base.leaves.z[i]) : []));
  for (const step of doc.days.steps) {
    for (const [S, w] of Object.entries(step.wood)) {
      const m = grids[S] || (grids[S] = new Map());
      for (let i = 0; i < w.lost.xyz.length / 3; i++) m.delete(R.key3(w.lost.xyz[3 * i], w.lost.xyz[3 * i + 1], w.lost.xyz[3 * i + 2]));
      for (let i = 0; i < w.added.tile.length; i++) m.set(R.key3(w.added.xyz[3 * i], w.added.xyz[3 * i + 1], w.added.xyz[3 * i + 2]), w.added.tile[i]);
      for (let i = 0; i < w.retiled.tile.length; i++) m.set(R.key3(w.retiled.xyz[3 * i], w.retiled.xyz[3 * i + 1], w.retiled.xyz[3 * i + 2]), w.retiled.tile[i]);
    }
    for (let i = 0; i < step.leaves.lost.length; i += 3) leaves.delete(step.leaves.lost.slice(i, i + 3).join(','));
    for (let i = 0; i < step.leaves.added.length; i += 3) leaves.add(step.leaves.added.slice(i, i + 3).join(','));
    const n = Object.values(grids).reduce((a, m) => a + m.size, 0);
    if (n !== step.count.wood || leaves.size !== step.count.leaves) problems.push(`day ${step.day}: rebuilt ${n} cubes ${leaves.size} leaves, the page made ${step.count.wood} and ${step.count.leaves}`);
    const at = step.day === 30 ? 'grown' : step.day === R.LAST_DAY ? 'ancient' : null;
    if (at) {
      if (!same(grids, gridsFrom(doc.stages[at].wood))) problems.push(`day ${step.day}: rebuilt wood is not the ${at} stage`);
      const L = doc.stages[at].leaves, set = new Set(L.x.map((x, i) => x + ',' + L.yi[i] + ',' + L.z[i]));
      if (set.size !== leaves.size || [...set].some(k => !leaves.has(k))) problems.push(`day ${step.day}: rebuilt leaves are not the ${at} stage`);
    }
  }
  if (problems.length) { bad++; console.log(`${tr.name}: ${problems.length} problems\n  ` + problems.slice(0, 5).join('\n  ')); }
}
console.log(bad ? `${bad} files do not match the page` : 'every file read back matches the page (wood faces at every stage; every day rebuilt; day 30 = grown, day 130 = ancient)');
process.exitCode = bad ? 1 : 0;
