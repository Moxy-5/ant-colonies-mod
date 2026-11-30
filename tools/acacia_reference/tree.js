// Shared by dump.js and check.js (docs/plans/acacia-remake.md, step 1, 2026-11-30): grows one of Neon's trees with the
// page's own code (harness.js) at a stage or at a game day, and hands back what it made as plain data, plus the
// measures the checks share (cubes in one space, wood touching wood, leaf cells near wood).
//
// Game days: the game's growth (savanna TreeLife, normal speed): a seedling block for 3 days (age 0 to 0.06), young to
// grown in 27 days (0.06 to 1.0), grown to ancient in 100 days (1.0 to 1.25). The page has no ages between its nine
// stages, so a day runs the page's own formulas at that day's age: { age, living, old: 0 to 1 over the 100 days }, with
// the stage name 'grown' (the page reads names only for the seedling, ancient and the dead stages) until the last day,
// which is the page's own 'ancient'.
const path = require('path');

let H = null;
function load(page) {
  if (H) return H;
  process.argv[2] = page;
  H = require(path.join(__dirname, 'harness.js'));
  return H;
}

const STAGES = ['seedling', 'sapling', 'young', 'mature', 'grown', 'ancient', 'snag', 'shed', 'fallen'];
const TREES = [];
for (const species of ['umbrella', 'camel']) for (const form of ['A', 'B', 'C']) for (const seed of [1, 2, 3])
  TREES.push({ species, form, seed, name: `${species}_${form}_s${seed}` });

const SEEDLING_DAYS = 3, YOUNG_DAYS = 27, GROWN_DAYS = 100, YOUNG = 0.06;
function ageAt(day) {
  if (day < SEEDLING_DAYS) return day / SEEDLING_DAYS * YOUNG;
  if (day < SEEDLING_DAYS + YOUNG_DAYS) return YOUNG + (day - SEEDLING_DAYS) / YOUNG_DAYS * (1 - YOUNG);
  return Math.min(1.25, 1 + (day - SEEDLING_DAYS - YOUNG_DAYS) / GROWN_DAYS * 0.25);
}
const FIRST_DAY = SEEDLING_DAYS, LAST_DAY = SEEDLING_DAYS + YOUNG_DAYS + GROWN_DAYS;
function dayStage(day) {
  const age = ageAt(day), old = Math.max(0, Math.min(1, (age - 1) / 0.25));
  if (day >= LAST_DAY) return { day, age, old: 1, stage: 'ancient', cfg: null };
  return { day, age, old, stage: 'grown', cfg: { age, living: true, dead: false, old } };
}

// Cubes: one integer key per cube of a grid (grids S = 1, 2, 3, 5 cubes a block).
const key3 = (x, y, z) => (x + 2048) * 16777216 + (y + 256) * 4096 + (z + 2048);
const unkey = k => [Math.floor(k / 16777216) - 2048, Math.floor(k / 4096) % 4096 - 256, k % 4096 - 2048];

/** Grows a tree. `stage` a stage name; `cfg` null for the page's own settings, else { age, living, dead, old }. */
function grow(page, sk, stage, cfg = null) {
  const { api, __STATS } = load(page);
  __STATS.grids = []; __STATS.leafMap = null; __STATS.leafRecs = []; __STATS.thorns = []; __STATS.pods = [];
  __STATS.cfg = cfg;
  const wood = new api.MeshBuf(), leaves = new api.MeshBuf(), extras = new api.MeshBuf();
  const planes = [];
  const crossPlane = leaves.crossPlane;
  leaves.crossPlane = function (...a) { planes.push(a); return crossPlane.apply(this, a); };
  try {
    api.stampTree(sk, stage, { showCanopy: true, showDetails: true }, wood, leaves, extras, 0, 0);
  } finally {
    __STATS.cfg = null;
  }
  const grids = {};
  for (const g of __STATS.grids) {
    if (grids[g.S]) throw new Error(`two grids of ${g.S} a block in one tree`);
    const cubes = new Map();
    for (const c of g.vox.values()) cubes.set(key3(c.x, c.y, c.z), c.tile);
    grids[g.S] = cubes;
  }
  return {
    grids,                                   // S -> Map(key -> tile)
    leafStep: sk.isUmb ? 1 : 0.5,
    leaves: __STATS.leafRecs.map(l => ({ ...l })),
    leafCells: __STATS.leafMap ? __STATS.leafMap.size : 0,
    planes,                                  // every crossPlane drawn (wisps; the seedling's leaves)
    thorns: __STATS.thorns.map(t => ({ ...t })),
    pods: __STATS.pods.map(p => ({ ...p })),
    quads: { wood: wood.quadCount, leaves: leaves.quadCount, extras: extras.quadCount },
  };
}

function skeleton(page, t) {
  return load(page).api.generateSkeleton(t.species, t.form, t.seed);
}

/** Faces the page draws for these grids (its emit: a face with no cube of its own grid beside it, none under y 0). */
function pageFaces(grids) {
  let n = 0;
  for (const cubes of Object.values(grids)) for (const k of cubes.keys()) {
    const [x, y, z] = unkey(k);
    for (const [dx, dy, dz] of DIRS6) {
      if (dy === -1 && y === 0) continue;
      if (!cubes.has(key3(x + dx, y + dy, z + dz))) n++;
    }
  }
  return n;
}
const DIRS6 = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];

// --- one space for every grid: 30 units a block (30 = 1 x 2 x 3 x 5) ----------------------------------------------
const U = 30;
function box(S, k) {
  const [x, y, z] = unkey(k), s = U / S;
  return [x * s, y * s, z * s, (x + 1) * s, (y + 1) * s, (z + 1) * s];
}
/** Whether the point (in blocks) lies in wood of any grid other than `skip`. */
function woodAt(grids, px, py, pz, skip = null) {
  for (const [S, cubes] of Object.entries(grids)) {
    if (+S === skip) continue;
    if (cubes.has(key3(Math.floor(px * S), Math.floor(py * S), Math.floor(pz * S)))) return true;
  }
  return false;
}

/**
 * The tree's wood split into pieces that hold together by faces (wood touching wood over an area). Each piece:
 * cubes, volume (blocks), lowest and highest y, whether it stands on the ground (a cube at y 0), and, for a piece off
 * the ground, whether it would reach the ground through edges and corners ("edge": held only along an edge).
 */
function pieces(grids) {
  const ids = [], at = new Map();          // index -> [S, key]
  for (const [S, cubes] of Object.entries(grids)) for (const k of cubes.keys()) { at.set(S + ':' + k, ids.length); ids.push([+S, k]); }
  const parent = ids.map((_, i) => i);
  const findRoot = i => { while (parent[i] !== i) { parent[i] = parent[parent[i]]; i = parent[i]; } return i; };
  const join = (a, b) => { a = findRoot(a); b = findRoot(b); if (a !== b) parent[a] = b; };
  const edgeLinks = [];
  const sizes = Object.keys(grids).map(Number);
  ids.forEach(([S, k], i) => {
    const [x0, y0, z0, x1, y1, z1] = box(S, k);
    for (const T of sizes) {
      const cubes = grids[T], s = U / T;
      const lo = v => Math.floor(v / s) - (v % s === 0 ? 1 : 0), hi = v => Math.floor(v / s);
      for (let jx = lo(x0); jx <= hi(x1); jx++) for (let jy = lo(y0); jy <= hi(y1); jy++) for (let jz = lo(z0); jz <= hi(z1); jz++) {
        const kk = key3(jx, jy, jz);
        if (T === S && kk === k) continue;
        if (!cubes.has(kk)) continue;
        const ox = Math.min(x1, (jx + 1) * s) - Math.max(x0, jx * s);
        const oy = Math.min(y1, (jy + 1) * s) - Math.max(y0, jy * s);
        const oz = Math.min(z1, (jz + 1) * s) - Math.max(z0, jz * s);
        if (ox < 0 || oy < 0 || oz < 0) continue;
        const area = (ox > 0) + (oy > 0) + (oz > 0);
        const j = at.get(T + ':' + kk);
        if (area >= 2) join(i, j); else edgeLinks.push([i, j]);
      }
    }
  });
  const groups = new Map();
  ids.forEach(([S, k], i) => {
    const r = findRoot(i);
    if (!groups.has(r)) groups.set(r, { cubes: 0, volume: 0, minY: Infinity, maxY: -Infinity, ground: false, sumX: 0, sumZ: 0, root: r });
    const g = groups.get(r), [x, y, z] = unkey(k);
    g.cubes++; g.volume += 1 / (S * S * S);
    g.minY = Math.min(g.minY, y / S); g.maxY = Math.max(g.maxY, (y + 1) / S);
    g.sumX += (x + 0.5) / S; g.sumZ += (z + 0.5) / S;
    if (y === 0) g.ground = true;
  });
  const list = [...groups.values()].sort((a, b) => b.volume - a.volume);
  // joined by edges and corners too: does a piece off the ground then reach one on it?
  const p2 = new Map(list.map(g => [g.root, g.root]));
  const find2 = r => { while (p2.get(r) !== r) { p2.set(r, p2.get(p2.get(r))); r = p2.get(r); } return r; };
  for (const [a, b] of edgeLinks) {
    const ra = find2(findRoot(a)), rb = find2(findRoot(b));
    if (ra !== rb) p2.set(ra, rb);
  }
  const grounded = new Set(list.filter(g => g.ground).map(g => find2(g.root)));
  for (const g of list) {
    g.edge = !g.ground && grounded.has(find2(g.root));
    g.x = g.sumX / g.cubes; g.z = g.sumZ / g.cubes;
  }
  return list;
}

/** Block cells holding wood. */
function woodCells(grids) {
  const cells = new Set();
  for (const [S, cubes] of Object.entries(grids)) for (const k of cubes.keys()) {
    const [x, y, z] = unkey(k);
    cells.add(key3(Math.floor(x / S), Math.floor(y / S), Math.floor(z / S)));
  }
  return cells;
}

/**
 * Leaf clouds with no wood near: leaf cells joined by faces into clouds, a cloud "held" when any of its cells lies
 * within about a block of a block cell holding wood (a leaf cell is a block wide, centred on whole numbers, and
 * `leafStep` tall).
 */
function leafClouds(tree) {
  const step = tree.leafStep, cells = woodCells(tree.grids);
  const lk = (x, yi, z) => x + ',' + yi + ',' + z;
  const map = new Map(tree.leaves.map(l => [lk(l.x, l.yi, l.z), l]));
  const held = l => {
    const y0 = l.yi * step, y1 = y0 + step;
    for (let bx = l.x - 2; bx <= l.x + 1; bx++) for (let bz = l.z - 2; bz <= l.z + 1; bz++)
      for (let by = Math.ceil(y0 - 2); by <= Math.floor(y1 + 1); by++) if (cells.has(key3(bx, by, bz))) return true;
    return false;
  };
  const seen = new Set(), clouds = [];
  for (const [k0, l0] of map) {
    if (seen.has(k0)) continue;
    const stack = [l0], cloud = { cells: 0, held: 0, minY: Infinity, maxY: -Infinity, sumX: 0, sumZ: 0 };
    seen.add(k0);
    while (stack.length) {
      const l = stack.pop();
      cloud.cells++; if (held(l)) cloud.held++;
      cloud.minY = Math.min(cloud.minY, l.yi * step); cloud.maxY = Math.max(cloud.maxY, (l.yi + 1) * step);
      cloud.sumX += l.x; cloud.sumZ += l.z;
      for (const [dx, dy, dz] of DIRS6) {
        const kk = lk(l.x + dx, l.yi + dy, l.z + dz);
        if (map.has(kk) && !seen.has(kk)) { seen.add(kk); stack.push(map.get(kk)); }
      }
    }
    cloud.x = cloud.sumX / cloud.cells; cloud.z = cloud.sumZ / cloud.cells;
    clouds.push(cloud);
  }
  return clouds.sort((a, b) => b.cells - a.cells);
}

/** Wood volume (blocks) in each block cell. */
function cellVolumes(grids) {
  const vol = new Map();
  for (const [S, cubes] of Object.entries(grids)) for (const k of cubes.keys()) {
    const [x, y, z] = unkey(k), c = key3(Math.floor(x / S), Math.floor(y / S), Math.floor(z / S));
    vol.set(c, (vol.get(c) || 0) + 1 / (S * S * S));
  }
  return vol;
}

module.exports = { load, STAGES, TREES, FIRST_DAY, LAST_DAY, ageAt, dayStage, grow, skeleton, key3, unkey, pageFaces,
  woodAt, pieces, leafClouds, woodCells, cellVolumes, DIRS6 };
