// Weighs Neon's acacias as the game would hold them (docs/plans/acacia-remake.md, "The goal"; made 2026-11-30).
// Usage: node tools/acacia_reference/weigh.js references/workshop/acacias/savanna_complete_final_viewer.html [stages]
// For each of the 18 reference trees (umbrella and camel, forms A to C, seeds 1 to 3) at the stages asked (default
// grown,ancient) it prints:
//   cubes      wood cubes, all grids
//   faces      wood faces as the page draws them (every cube face with no cube of its own grid beside it)
//   hidden     of those, faces pressed against another grid's wood (the camel's twigs on thicker wood): never seen
//   merged     faces left after hiding those and merging, inside each block, faces on the same side, in the same layer,
//              with the same bark tile (drawn with a texture of the cube's patch repeated, so the same pixels)
//   whole      blocks that are all wood (plain blocks)       part  blocks part wood (each needs a recipe)
//   distinct   recipes not shared by another block of the same tree
//   packedKB   recipes packed (a bit per cube place, 2 bits of tile per cube)   plainKB  4 bytes a cube
//   leaves     leaf cells; leafPage the page's leaf faces (sides shared with a leaf hidden); leafAll 6 a cell (the
//              game's leaves today draw every side)
const path = require('path');
const pagePath = process.argv[2];
if (!pagePath) throw new Error('give the viewer page');
const stages = (process.argv[3] || 'grown,ancient').split(',');
process.argv[2] = pagePath; // harness.js reads the page from here
const { api, __STATS } = require(path.join(__dirname, 'harness.js'));
const { generateSkeleton, stampTree, MeshBuf } = api;

const DIRS = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];
const k3 = (x, y, z) => (x + 512) * 1048576 + (y + 64) * 1024 + (z + 512);

function weigh(grids) {
  const filledOther = (g, px, py, pz) =>
    grids.some(h => h !== g && h.vox.has(k3(Math.floor(px * h.S), Math.floor(py * h.S), Math.floor(pz * h.S))));
  let cubes = 0, faces = 0, hidden = 0;
  const groups = new Map();
  const cells = new Map();
  for (const g of grids) {
    const S = g.S, e = 1e-4;
    for (const c of g.vox.values()) {
      cubes++;
      const bx = Math.floor(c.x / S), by = Math.floor(c.y / S), bz = Math.floor(c.z / S);
      const ck = bx + ',' + by + ',' + bz;
      if (!cells.has(ck)) cells.set(ck, {});
      const cell = cells.get(ck);
      (cell[S] = cell[S] || []).push([((c.y - by * S) * S + (c.z - bz * S)) * S + (c.x - bx * S), c.tile]);
      for (let d = 0; d < 6; d++) {
        const [dx, dy, dz] = DIRS[d];
        if (dy === -1 && c.y === 0) continue;
        if (g.vox.has(k3(c.x + dx, c.y + dy, c.z + dz))) continue;
        faces++;
        let covered = true;
        for (const [a, b] of [[0.02, 0.02], [0.98, 0.02], [0.02, 0.98], [0.98, 0.98], [0.5, 0.5]]) {
          let px = c.x, py = c.y, pz = c.z;
          if (d < 2) { px += dx > 0 ? 1 + e : -e; py += a; pz += b; }
          else if (d < 4) { py += dy > 0 ? 1 + e : -e; px += a; pz += b; }
          else { pz += dz > 0 ? 1 + e : -e; px += a; py += b; }
          if (!filledOther(g, px / S, py / S, pz / S)) { covered = false; break; }
        }
        if (covered) { hidden++; continue; }
        const layer = d < 2 ? c.x : d < 4 ? c.y : c.z;
        const uv = d < 2 ? [c.z, c.y] : d < 4 ? [c.x, c.z] : [c.x, c.y];
        const key = `${ck}|${d}|${layer}|${c.tile}|${S}`;
        if (!groups.has(key)) groups.set(key, []);
        groups.get(key).push(uv);
      }
    }
  }
  let merged = 0;
  for (const list of groups.values()) {
    const set = new Set(list.map(([u, v]) => u + ',' + v));
    for (const [u, v] of list.slice().sort((p, q) => p[1] - q[1] || p[0] - q[0])) {
      if (!set.has(u + ',' + v)) continue;
      let w = 1; while (set.has((u + w) + ',' + v)) w++;
      let h = 1;
      outer: for (;;) { for (let i = 0; i < w; i++) if (!set.has((u + i) + ',' + (v + h))) break outer; h++; }
      for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) set.delete((u + i) + ',' + (v + j));
      merged++;
    }
  }
  let whole = 0, part = 0, packed = 0, plain = 0;
  const recipes = new Set();
  for (const cell of cells.values()) {
    const sizes = Object.keys(cell);
    if (sizes.length === 1 && cell[sizes[0]].length === sizes[0] ** 3) { whole++; continue; }
    part++;
    let r = '';
    for (const S of sizes.sort()) {
      const list = cell[S].sort((a, b) => a[0] - b[0]);
      r += S + ':' + list.map(x => x[0] + '/' + x[1]).join(',') + ';';
      packed += Math.ceil(S ** 3 / 8) + Math.ceil(list.length * 2 / 8) + 1;
      plain += list.length * 4;
    }
    recipes.add(r);
  }
  return { cubes, faces, hidden, merged, whole, part, distinct: recipes.size, packed, plain };
}

const kb = n => (n / 1024).toFixed(1);
console.log('tree         stage     cubes  faces hidden merged  whole  part distinct packedKB plainKB leaves leafPage leafAll');
for (const sp of ['umbrella', 'camel']) for (const form of ['A', 'B', 'C']) for (const seed of [1, 2, 3]) {
  const sk = generateSkeleton(sp, form, seed);
  for (const st of stages) {
    __STATS.grids = []; __STATS.leafMap = null;
    const leaves = new MeshBuf();
    stampTree(sk, st, { showCanopy: true, showDetails: true }, new MeshBuf(), leaves, new MeshBuf(), 0, 0);
    const w = weigh(__STATS.grids);
    const leafCells = __STATS.leafMap ? __STATS.leafMap.size : 0;
    console.log(`${(sp + ' ' + form + seed).padEnd(12)} ${st.padEnd(8)} ${String(w.cubes).padStart(6)} ${String(w.faces).padStart(6)} `
      + `${String(w.hidden).padStart(6)} ${String(w.merged).padStart(6)} ${String(w.whole).padStart(6)} ${String(w.part).padStart(5)} `
      + `${String(w.distinct).padStart(8)} ${kb(w.packed).padStart(8)} ${kb(w.plain).padStart(7)} ${String(leafCells).padStart(6)} `
      + `${String(leaves.quadCount).padStart(8)} ${String(leafCells * 6).padStart(7)}`);
  }
}
