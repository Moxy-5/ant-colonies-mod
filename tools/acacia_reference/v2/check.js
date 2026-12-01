// Checks Neon's acacia page (V2, the 2026-12-01 remake) against what the game needs. The card that explains every
// check, what fails today and what passing looks like: docs/handoff/acacia_checks.md (made 2026-12-01).
//
// From C:\Ant Mod (or C:\Ant Mod\neon-studio); reads the page only, writes nothing but --json:
//   node tools/acacia_reference/v2/check.js [page] [--trees umbrella_A_s1,camel_B_s2] [--days] [--json out.json]
// page    default references/workshop/acacias/acacia_9_stages_viewer.html
// --days  with treeShape: also looks for floating wood on every game day (slower)
//
// Two ways of reading the page (harness.js):
//   * treeShape(species, form, seedNum, age, opts) if the page has it (the card's fix 1): every game day is checked.
//   * otherwise the page's nine stages through buildStageMesh (as the page is on 2026-12-01): growth and death can only be
//     compared stage to stage, and the summary says the day-by-day checks could not run.
// Units: a "cube" is a 4 px (quarter-block) cube; a whole trunk block counts as its 64 cubes. Blocks are 64 cubes.
// The game's ages (savanna TreeLife): a seedling block for 3 days (age 0 to 0.06), then 27 days from 0.06 to grown
// (1.0), then 100 days from grown to ancient (1.25). Days 3 to 130 below are those game days.
const path = require('path');
const ROOT = path.resolve(__dirname, '..', '..', '..');
const argv = process.argv.slice(2);
const opt = (n) => { const i = argv.indexOf(n); return i >= 0 ? argv[i + 1] : null; };
const valued = new Set(['--trees', '--json']);
const pageArg = argv.find((a, i) => !a.startsWith('--') && !(i > 0 && valued.has(argv[i - 1])));
const page = path.resolve(pageArg || path.join(ROOT, 'references/workshop/acacias/acacia_9_stages_viewer.html'));
const api = require('./harness.js').load(page);
const ALL_DAYS = argv.includes('--days');

const TREES = [];
for (const sp of ['umbrella', 'camel']) for (const form of ['A', 'B']) for (let seed = 1; seed <= 3; seed++) TREES.push({ sp, form, seed, name: `${sp}_${form}_s${seed}` });
const pick = opt('--trees');
const trees = pick ? TREES.filter(t => pick.split(',').includes(t.name)) : TREES;
if (!trees.length) throw new Error('no such trees: ' + pick);

const ageAt = (d) => d < 3 ? d / 3 * 0.06 : d < 30 ? 0.06 + (d - 3) / 27 * 0.94 : Math.min(1.25, 1 + (d - 30) / 100 * 0.25);
const STAGE_AGE = { sapling: 0.16, young: 0.44, mature: 0.74, grown: 1.0, ancient: 1.25 };
const LIVING = ['sapling', 'young', 'mature', 'grown', 'ancient'];
const DEATH_AGES = [0.5, 0.8, 1.0, 1.12, 1.25];

// ---------- reading a tree ----------
const K = (x, y, z) => ((x + 2048) * 4096 + (y + 256)) * 4096 + (z + 2048);
const BK = (x, y, z) => `${x},${y},${z}`;
const vals = (m) => (m == null ? [] : m instanceof Map ? [...m.values()] : Array.isArray(m) ? m : Object.values(m));

function normalise(trunkList, limbList, leafList, anchor, extra = {}) {
  const trunk = new Map(), limbs = new Map(), leaves = new Map();
  for (const c of trunkList) trunk.set(BK(c.x, c.y, c.z), c);
  for (const c of limbList) {
    if (trunk.has(BK(Math.floor(c.ix / 4), Math.floor(c.iy / 4), Math.floor(c.iz / 4)))) continue; // inside the trunk
    limbs.set(K(c.ix, c.iy, c.iz), c);
  }
  for (const l of leafList) leaves.set(BK(l.x, l.y, l.z), l);
  const wood = new Set(limbs.keys());
  for (const c of trunk.values()) for (let a = 0; a < 4; a++) for (let b = 0; b < 4; b++) for (let d = 0; d < 4; d++) wood.add(K(c.x * 4 + a, c.y * 4 + b, c.z * 4 + d));
  return { trunk, limbs, leaves, wood, anchor, ...extra };
}

const STAGE_INDEX = Object.fromEntries(api.STAGES.map((s, i) => [s.id, i]));
function fromStage(t, stageId) { // the page's own stage, through buildStageMesh (needs the hook)
  const res = api.buildStageMesh(t.sp, t.form, STAGE_INDEX[stageId], false, false, false, t.seed);
  const s = normalise(vals(res._trunk), vals(res._qg.cells), vals(res._leaf), res._sk.eyrieAnchor, { res });
  s.living = STAGE_INDEX[stageId] <= 5;
  return s;
}
function fromShape(t, age, opts = {}) { // the page's treeShape (fix 1)
  const r = api.treeShape(t.sp, t.form, t.seed, age, opts);
  const s = normalise(vals(r.trunk), vals(r.limbs), vals(r.leaves), r.nest && r.nest.anchor);
  s.dropped = new Set(vals(r.dropped).map(c => K(c.ix, c.iy, c.iz)));
  s.living = !opts.dead;
  return s;
}
const hasShape = !!api.treeShape;
function living(t, stageId) { return hasShape ? fromShape(t, STAGE_AGE[stageId]) : fromStage(t, stageId); }

// ---------- measures ----------
function lost(a, b) { // cubes of a not in b (nor dropped by b)
  let n = 0;
  for (const k of a.wood) if (!b.wood.has(k) && !(b.dropped && b.dropped.has(k))) n++;
  return n;
}
const N6 = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];
const N26 = []; for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) for (let c = -1; c <= 1; c++) if (a || b || c) N26.push([a, b, c]);
const unK = (k) => { const z = k % 4096 - 2048, r = Math.floor(k / 4096), y = r % 4096 - 256, x = Math.floor(r / 4096) - 2048; return [x, y, z]; };
function floating(s) { // wood pieces not joined to the ground face to face: { apart: pieces touching nothing, edge: held only by an edge or corner }
  const piecesBy = (nbrs) => {
    const seen = new Set(), out = [];
    for (const k of s.wood) {
      if (seen.has(k)) continue;
      const st = [k]; seen.add(k); let n = 0, ground = false, lo = 1e9, hi = -1e9;
      while (st.length) {
        const p = st.pop(); const [x, y, z] = unK(p); n++;
        if (y <= 0) ground = true; lo = Math.min(lo, y); hi = Math.max(hi, y);
        for (const [dx, dy, dz] of nbrs) { const q = K(x + dx, y + dy, z + dz); if (!seen.has(q) && s.wood.has(q)) { seen.add(q); st.push(q); } }
      }
      if (!ground) out.push({ cubes: n, y0: lo / 4, y1: (hi + 1) / 4 });
    }
    return out;
  };
  const p6 = piecesBy(N6), apart = piecesBy(N26);
  const sum = (ps) => ps.reduce((a, p) => a + p.cubes, 0);
  return { apart, apartCubes: sum(apart), edgePieces: p6.length - apart.length, edgeCubes: sum(p6) - sum(apart), all: p6 };
}
function blockFloating(s) { // the game's own rule (TreeVoxels.grounded): every block joined to the ground face to face through any part
  const cells = new Set([...s.trunk.keys(), ...s.leaves.keys()]);
  for (const c of s.limbs.values()) cells.add(BK(Math.floor(c.ix / 4), Math.floor(c.iy / 4), Math.floor(c.iz / 4)));
  const seen = new Set(), st = [];
  for (const k of cells) if (+k.split(',')[1] <= 0) { seen.add(k); st.push(k); }
  while (st.length) {
    const [x, y, z] = st.pop().split(',').map(Number);
    for (const [dx, dy, dz] of N6) { const q = BK(x + dx, y + dy, z + dz); if (cells.has(q) && !seen.has(q)) { seen.add(q); st.push(q); } }
  }
  let leaves = 0, wood = 0;
  for (const k of cells) if (!seen.has(k)) { if (s.leaves.has(k)) leaves++; else wood++; }
  return { leaves, wood };
}
function nestByGame(s) { // the game's nest rule (worldgen/EagleNests.site), without the way in (Claude checks NestLane in Java)
  const full = (x, y, z) => s.trunk.has(BK(x, y, z));
  const limbBlocks = new Set(); for (const c of s.limbs.values()) limbBlocks.add(BK(Math.floor(c.ix / 4), Math.floor(c.iy / 4), Math.floor(c.iz / 4)));
  const wood = (x, y, z) => full(x, y, z) || limbBlocks.has(BK(x, y, z));
  let top = 0; for (const c of s.trunk.values()) top = Math.max(top, c.y);
  let cx = 0, cz = 0, fork = -1;
  for (let y = 1; y <= top; y++) {
    const layer = [];
    for (let x = Math.floor(cx - 4.5); x <= Math.ceil(cx + 4.5); x++) for (let z = Math.floor(cz - 4.5); z <= Math.ceil(cz + 4.5); z++)
      if ((x - cx) ** 2 + (z - cz) ** 2 <= 20.25 && full(x, y, z)) layer.push([x, z]);
    if (layer.length < 2 || pieces2(layer) > 1) break;
    cx = layer.reduce((a, b) => a + b[0], 0) / layer.length; cz = layer.reduce((a, b) => a + b[1], 0) / layer.length; fork = y;
  }
  if (fork < 4) return { found: false, why: 'no trunk of 4+ layers' };
  for (let y = fork + 1; y <= fork + 3; y++) {
    const cand = [];
    for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) {
      const x = Math.round(cx) + dx, z = Math.round(cz) + dz;
      if (wood(x, y, z) || !wood(x, y - 1, z) || wood(x, y + 1, z) || wood(x, y + 2, z)) continue;
      cand.push([x, y, z]);
    }
    if (cand.length) return { found: true, fork, cells: cand };
  }
  return { found: false, why: `no open cell with wood under it and none in the two over it, fork layer ${fork}` };
}
function pieces2(cells) {
  const left = new Set(cells.map(c => c[0] + ',' + c[1])); let n = 0;
  while (left.size) {
    n++; const f = left.values().next().value; left.delete(f); const st = [f];
    while (st.length) { const [x, z] = st.pop().split(',').map(Number); for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const q = (x + a) + ',' + (z + b); if (left.delete(q)) st.push(q); } }
  }
  return n;
}
function anchorOnNest(s, nest) { // the page's anchor on the floor of one of the game's nest cells
  if (!s.anchor || !nest.found) return false;
  const [ax, ay, az] = s.anchor;
  return nest.cells.some(([x, y, z]) => ax >= x && ax < x + 1 && az >= z && az < z + 1 && Math.abs(ay - y) <= 0.05);
}
function limbFaces(s, mode) { // greedy-merged faces of the limb blocks; mode 'own': a block sees only its own cubes; 'all': also its neighbours' and the trunk
  const blocks = new Map();
  for (const c of s.limbs.values()) {
    const bk = BK(Math.floor(c.ix / 4), Math.floor(c.iy / 4), Math.floor(c.iz / 4));
    if (!blocks.has(bk)) blocks.set(bk, []); blocks.get(bk).push(c);
  }
  let faces = 0;
  for (const [bk, cells] of blocks) {
    const [bx, by, bz] = bk.split(',').map(Number);
    const tile = new Map(cells.map(c => [K(c.ix, c.iy, c.iz), c.tile]));
    const filled = (ix, iy, iz) => {
      const k = K(ix, iy, iz);
      if (tile.has(k)) return true;
      if (mode === 'own') return false;
      return s.wood.has(k);
    };
    for (let d = 0; d < 6; d++) {
      const [dx, dy, dz] = N6[d];
      for (let sl = 0; sl < 4; sl++) {
        const face = new Array(16).fill(-1);
        for (let v = 0; v < 4; v++) for (let u = 0; u < 4; u++) {
          const l = d < 2 ? [sl, v, u] : d < 4 ? [u, sl, v] : [u, v, sl];
          const ix = bx * 4 + l[0], iy = by * 4 + l[1], iz = bz * 4 + l[2];
          const k = K(ix, iy, iz);
          if (!tile.has(k)) continue;
          if (dy === -1 && iy === 0) continue;
          if (!filled(ix + dx, iy + dy, iz + dz)) face[v * 4 + u] = tile.get(k);
        }
        const used = new Array(16).fill(false);
        for (let v = 0; v < 4; v++) for (let u = 0; u < 4; u++) {
          const i = v * 4 + u; if (used[i] || face[i] < 0) continue;
          const tl = face[i]; let w = 1; while (u + w < 4 && !used[v * 4 + u + w] && face[v * 4 + u + w] === tl) w++;
          let h = 1; grow: while (v + h < 4) { for (let q = 0; q < w; q++) { const j = (v + h) * 4 + u + q; if (used[j] || face[j] !== tl) break grow; } h++; }
          for (let a = 0; a < h; a++) for (let b = 0; b < w; b++) used[(v + a) * 4 + u + b] = true;
          faces++;
        }
      }
    }
  }
  return { faces, blocks: blocks.size };
}
function data(s) { // the limb blocks the game must store
  const blocks = new Map();
  for (const c of s.limbs.values()) {
    const bx = Math.floor(c.ix / 4), by = Math.floor(c.iy / 4), bz = Math.floor(c.iz / 4), bk = BK(bx, by, bz);
    if (!blocks.has(bk)) blocks.set(bk, { mask: 0n, tiles: new Set(), n: 0 });
    const b = blocks.get(bk); b.mask |= 1n << BigInt(((c.iy - by * 4) << 4) | ((c.iz - bz * 4) << 2) | (c.ix - bx * 4)); b.tiles.add(c.tile); b.n++;
  }
  let inLeaves = 0, twoTiles = 0, full = 0, buried = 0; const masks = new Set();
  for (const [bk, b] of blocks) {
    masks.add(b.mask); if (b.tiles.size > 1) twoTiles++; if (b.n === 64) full++;
    const lf = s.leaves.get(bk);
    if (lf) { inLeaves++; const [x, y, z] = bk.split(',').map(Number); if (lf.kind === 'cube' && s.leaves.has(BK(x, y - 1, z))) buried++; }
  }
  return { blocks: blocks.size, inLeaves, buried, twoTiles, full, distinct: masks.size };
}
const blocksOf = (s) => +(s.wood.size / 64).toFixed(1);

// ---------- the run ----------
const rows = [];
const t0 = Date.now();
for (const t of trees) {
  const r = { name: t.name };
  process.stderr.write(`${t.name} `);
  // fix 2: growth
  if (hasShape) {
    let prev = null, days = 0, total = 0, worst = 0, worstDay = 0;
    r.dayFloat = [];
    for (let d = 3; d <= 130; d++) {
      const s = fromShape(t, ageAt(d));
      if (prev) { const n = lost(prev, s); if (n) { days++; total += n; if (n > worst) { worst = n; worstDay = d; } } }
      if (ALL_DAYS) { const f = floating(s); if (f.all.length) r.dayFloat.push(d); }
      prev = s;
    }
    r.growth = { days, total, worst, worstDay };
  }
  const st = {};
  for (const id of LIVING) st[id] = living(t, id);
  r.stageLoss = {};
  for (let i = 0; i + 1 < LIVING.length; i++) r.stageLoss[`${LIVING[i]}>${LIVING[i + 1]}`] = lost(st[LIVING[i]], st[LIVING[i + 1]]);
  // fix 3: death
  r.death = [];
  if (hasShape) {
    for (const at of DEATH_AGES) {
      const alive = fromShape(t, at), snag = fromShape(t, at, { dead: 'snag', deadAt: at }), shed = fromShape(t, at, { dead: 'shed', deadAt: at, shedT: 1 });
      const fallen = fromShape(t, at, { dead: 'fallen', deadAt: at });
      r.death.push({ at, snagLost: lost(alive, snag), snagGained: lost(snag, alive), shedGained: lost(shed, snag), standingTrunk: alive.trunk.size, fallenBlocks: blocksOf(fallen) });
    }
  } else {
    const snag = fromStage(t, 'snag'), shed = fromStage(t, 'shed');
    for (const id of ['grown', 'ancient']) r.death.push({ at: id, snagLost: lost(st[id], snag), snagGained: lost(snag, st[id]), shedGained: lost(shed, snag) });
    st.snag = snag; st.shed = shed; st.fallen = fromStage(t, 'fallen');
  }
  if (!st.snag) { st.snag = fromShape(t, 1.25, { dead: 'snag', deadAt: 1.25 }); st.shed = fromShape(t, 1.25, { dead: 'shed', deadAt: 1.25, shedT: 1 }); st.fallen = fromShape(t, 1.25, { dead: 'fallen', deadAt: 1.25 }); }
  // fix 4: floating
  r.float = {}; r.blockFloat = {};
  for (const id of [...LIVING, 'snag', 'shed', 'fallen']) { r.float[id] = floating(st[id]); r.blockFloat[id] = blockFloating(st[id]); }
  // fix 5: the nest
  r.nest = {};
  for (const id of ['mature', 'grown', 'ancient']) { const n = nestByGame(st[id]); r.nest[id] = { ...n, anchorOk: anchorOnNest(st[id], n), anchor: st[id].anchor }; }
  // weight, data, food, trunk
  r.weight = {};
  if (api.hooked) for (const id of ['grown', 'ancient']) {
    const s = hasShape ? fromStage(t, id) : st[id];
    const c = s.res.counts;
    let leafPage = 0;
    for (const l of s.leaves.values()) {
      if (l.kind === 'slab8') { leafPage += 2; for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) if (!s.leaves.has(BK(l.x + dx, l.y, l.z + dz))) leafPage++; }
      else for (const [dx, dy, dz] of N6) { const o = s.leaves.get(BK(l.x + dx, l.y + dy, l.z + dz)); if (!(o && o.kind === 'cube')) leafPage++; }
    }
    const hanging = c.canopy - leafPage;
    r.weight[id] = { page: c.trunk + c.limbs + c.canopy, trunk: c.trunk, limbsPage: c.limbs, limbsAll: limbFaces(st[id], 'all').faces, limbsOwn: limbFaces(st[id], 'own').faces,
      leavesHidden: leafPage, leavesEvery: 6 * s.leaves.size, hanging };
    if (id === 'grown') { const t1 = process.hrtime.bigint(); api.buildStageMesh(t.sp, t.form, STAGE_INDEX.grown, false, false, false, t.seed); r.ms = Number(process.hrtime.bigint() - t1) / 1e6; }
  }
  r.data = { grown: data(st.grown), ancient: data(st.ancient) };
  r.food = { snag: blocksOf(st.snag), snagTrunk: st.snag.trunk.size, shed: blocksOf(st.shed), fallen: blocksOf(st.fallen) };
  const per = new Map(); for (const c of st.grown.trunk.values()) per.set(c.y, (per.get(c.y) || 0) + 1);
  r.trunkLayers = [...per.entries()].sort((a, b) => a[0] - b[0]).filter(([y]) => y >= 1).map(([, n]) => n);
  rows.push(r);
}
process.stderr.write(`\n(${((Date.now() - t0) / 1000).toFixed(0)} s)\n`);

// ---------- the report ----------
const P = (s) => console.log(s);
const pass = (ok) => ok ? 'PASS' : 'FAIL';
P(`\nPage: ${path.relative(ROOT, page)}   read by: ${hasShape ? 'treeShape (every game day)' : 'buildStageMesh (its nine stages only)'}\n`);

P('== Fix 2: growing loses no wood ==');
if (hasShape) for (const r of rows) P(`${r.name.padEnd(14)} days 3..130: lost wood on ${r.growth.days} days, ${r.growth.total} cubes in all (worst day ${r.growth.worstDay}: ${r.growth.worst})`);
else P('  day by day: CAN NOT RUN, the page has no treeShape(age) (fix 1). Stage to stage instead, cubes lost:');
for (const r of rows) P(`${r.name.padEnd(14)} ` + Object.entries(r.stageLoss).map(([k, v]) => `${k} ${v}`).join('  '));

P('\n== Fix 3: dying keeps the wood (cubes lost / gained against the living tree; shed gaining nothing over the snag) ==');
for (const r of rows) P(`${r.name.padEnd(14)} ` + r.death.map(d => `died ${d.at}: snag -${d.snagLost} +${d.snagGained}, shed +${d.shedGained}` + (d.fallenBlocks != null ? `, fallen ${d.fallenBlocks} blk (standing trunk ${d.standingTrunk})` : '')).join(' | '));

P('\n== Fix 4: nothing floating (wood cubes not joined to the ground face to face: apart, and held only by an edge or corner) ==');
for (const r of rows) {
  const parts = [];
  for (const [id, f] of Object.entries(r.float)) if (f.apart.length || f.edgePieces) parts.push(`${id}: ${f.apart.length} apart (${f.apartCubes} cubes${f.apart.length ? `, y ${Math.min(...f.apart.map(p => p.y0))}..${Math.max(...f.apart.map(p => p.y1))}` : ''}), ${f.edgePieces} edge-only (${f.edgeCubes})`);
  P(`${r.name.padEnd(14)} ${parts.join('; ') || 'none'}`);
  if (r.dayFloat && r.dayFloat.length) P(`${''.padEnd(14)} floating on days ${r.dayFloat.join(',')}`);
}
P('   blocks the game would call floating (TreeVoxels.grounded: leaf cells / wood blocks):');
for (const r of rows) P(`${r.name.padEnd(14)} ` + Object.entries(r.blockFloat).filter(([, b]) => b.leaves || b.wood).map(([id, b]) => `${id} ${b.leaves}/${b.wood}`).join('  ') || 'none');

P('\n== Fix 5: the nest where the game puts it (worldgen/EagleNests.site, way in not checked here) ==');
for (const r of rows) P(`${r.name.padEnd(14)} ` + Object.entries(r.nest).map(([id, n]) => `${id}: ${n.found ? `fork layer ${n.fork}, nest cell y ${n.cells[0][1]}, page anchor y ${n.anchor ? n.anchor[1].toFixed(2) : '-'} ${n.anchorOk ? 'on it' : 'NOT on it'}` : 'none (' + n.why + ')'}`).join(' | '));

P('\n== Weight: faces per tree (page = the page\'s own count; the game\'s limbs if each block hides faces against its neighbours (all) or only its own cubes (own); leaves hiding shared sides or drawing every side as today\'s leaves do) ==');
for (const r of rows) for (const [id, w] of Object.entries(r.weight))
  P(`${r.name.padEnd(14)} ${id.padEnd(8)} page ${w.page}   trunk ${w.trunk}, limbs page ${w.limbsPage} / all ${w.limbsAll} / own ${w.limbsOwn}, leaves ${w.leavesHidden} hidden-sides / ${w.leavesEvery} every-side, hanging ${w.hanging}`);
P('   today\'s acacias (counted from build/tree_shapes.json, 2026-12-01): grown 20,000 to 36,000 faces, ancient 32,000 to 43,000 (leaves drawing every side).');
if (rows.some(r => r.ms)) P(`   page code time for a grown tree: ${rows.filter(r => r.ms).map(r => r.ms.toFixed(0)).join(', ')} ms (the game's shapes: 4.9 ms on average, 18 at most)`);

P('\n== Data: limb blocks a tree (each needs its 4x4x4 cubes stored), in a leaf cell (of them buried inside the crown), with 2+ bark tiles, all 64 cubes, distinct recipes ==');
for (const r of rows) P(`${r.name.padEnd(14)} ` + Object.entries(r.data).map(([id, d]) => `${id}: ${d.blocks} blocks, ${d.inLeaves} in leaves (${d.buried} buried), ${d.twoTiles} two-tile, ${d.full} full, ${d.distinct} distinct`).join(' | '));

P('\n== Dead wood for termites (blocks of wood) and trunk blocks per layer at grown ==');
for (const r of rows) P(`${r.name.padEnd(14)} snag ${r.food.snag} (trunk ${r.food.snagTrunk}), shed ${r.food.shed}, fallen ${r.food.fallen}   trunk layers from y 1: ${r.trunkLayers.join(' ')}`);
P('   today\'s acacias (build/tree_shapes.json): umbrella snag 1,090 to 1,470 log blocks, fallen 610 to 930; camel snag 895 to 1,010, fallen 420 to 510.');

// ---------- summary ----------
const n = rows.length;
const c1 = hasShape;
const c2 = hasShape && rows.every(r => r.growth.total === 0);
const c3 = hasShape && rows.every(r => r.death.every(d => !d.snagLost && !d.snagGained && !d.shedGained));
const c4 = rows.filter(r => Object.values(r.float).every(f => !f.all.length) && Object.values(r.blockFloat).every(b => !b.leaves && !b.wood) && !(r.dayFloat && r.dayFloat.length)).length;
const c5 = rows.filter(r => Object.values(r.nest).every(x => x.found && x.anchorOk)).length;
P('\n== Summary ==');
P(`fix 1, the shape as its own function treeShape(age): ${pass(c1)}`);
P(`fix 2, growing loses no wood, every game day: ${hasShape ? `${rows.filter(r => r.growth.total === 0).length} of ${n} trees` : 'can not run without fix 1'}  ${pass(c2)}`);
P(`fix 3, dying keeps the wood (snag = the tree at the age it died; shed only loses): ${hasShape ? `${rows.filter(r => r.death.every(d => !d.snagLost && !d.snagGained && !d.shedGained)).length} of ${n} trees` : 'can not run without fix 1'}  ${pass(c3)}`);
P(`fix 4, nothing floating at the stages${ALL_DAYS ? ' and on every day' : ''}: ${c4} of ${n} trees  ${pass(c4 === n)}`);
P(`fix 5, the nest anchor on the game's nest cell (mature, grown, ancient): ${c5} of ${n} trees  ${pass(c5 === n)}`);
if (opt('--json')) require('fs').writeFileSync(opt('--json'), JSON.stringify(rows, (k, v) => (typeof v === 'bigint' ? String(v) : v), 1));
