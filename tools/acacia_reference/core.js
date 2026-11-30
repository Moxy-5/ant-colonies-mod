const { api, __STATS } = require('./harness.js');
const { generateSkeleton, stampTree, MeshBuf } = api;
for (const [form, seed] of [['A',1],['B',2],['C',3]]) {
  const sk = generateSkeleton('camel', form, seed);
  __STATS.grids = [];
  stampTree(sk, 'grown', { showCanopy: true, showDetails: true }, new MeshBuf(), new MeshBuf(), new MeshBuf(), 0, 0);
  const [core, l1, l2, l3] = __STATS.grids;
  const layers = {}; for (const c of core.vox.values()) { (layers[c.y] ||= []).push([c.x, c.z]); }
  const k3 = (x, y, z) => (x + 512) * 1048576 + (y + 64) * 1024 + (z + 512);
  const inside = (g, p) => g.vox.has(k3(Math.floor(p[0]*g.S), Math.floor(p[1]*g.S), Math.floor(p[2]*g.S)));
  const dirs = [[1,0,0],[-1,0,0],[0,1,0],[0,-1,0],[0,0,1],[0,0,-1]];
  let faces = 0, hidden = 0, total = 0, totHidden = 0;
  for (const g of [core, l1, l2, l3]) for (const c of g.vox.values()) for (const d of dirs) {
    if (g.vox.has(k3(c.x+d[0], c.y+d[1], c.z+d[2]))) continue; if (d[1] === -1 && c.y === 0) continue;
    total++;
    const p = [(c.x+0.5+d[0]*0.5)/g.S + d[0]*0.001, (c.y+0.5+d[1]*0.5)/g.S + d[1]*0.001, (c.z+0.5+d[2]*0.5)/g.S + d[2]*0.001];
    const cov = [core, l1, l2, l3].some(o => o !== g && inside(o, p));
    if (cov) totHidden++;
    if (g === core) { faces++; if (cov) hidden++; }
  }
  const ys = Object.keys(layers).map(Number).sort((a,b)=>a-b);
  console.log(`camel ${form} s${seed}: core ${core.vox.size} blocks, y ${ys[0]}..${ys[ys.length-1]}, per-layer counts ${ys.map(y=>layers[y].length).join(',')}; layer0 cells ${JSON.stringify(layers[ys[0]])}; core faces ${faces}, centre covered by finer grids ${hidden}; all grids faces ${total}, centre covered by another grid ${totHidden}`);
}
