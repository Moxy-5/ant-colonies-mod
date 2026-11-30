// Loads the tree code of Neon's approved acacia viewer (references/workshop/acacias/savanna_complete_final_viewer.html)
// into Node, so its trees can be dumped as the Java port's reference and checked (docs/plans/acacia-remake.md, step 1).
// Usage: set process.argv[2] to the page, then require('./harness.js'). Made 2026-11-30 while planning; since step 1 it
// finds the code by markers instead of line numbers, so it still loads after Neon edits the page:
//   part 1 from the line holding `function mulberry32(` up to the line holding `REAL IN-GAME MARTIAL EAGLE EVALUATOR`,
//   part 2 from the line holding `function slicePoly(` up to the line holding `function buildScene(`.
// Hooks (each must apply, or loading stops and names it): every voxel grid made (__STATS.grids), the leaf map
// (__STATS.leafMap), each leaf cell's tone, fringe and wisp (__STATS.leafRecs), thorns and pods (__STATS.thorns, .pods),
// and a stage's settings given from outside (__STATS.cfg: { age, living, dead, old }, or null for the page's own).
const fs = require('fs');
const lines = fs.readFileSync(process.argv[2], 'utf8').split('\n');
const find = (text, from = 0) => {
  const i = lines.findIndex((l, n) => n >= from && l.includes(text));
  if (i < 0) throw new Error(`marker not found in the page: ${text}`);
  return i;
};
const a0 = find('function mulberry32('), a1 = find('REAL IN-GAME MARTIAL EAGLE EVALUATOR', a0);
const b0 = find('function slicePoly(', a1), b1 = find('function buildScene(', b0);
let code = lines.slice(a0, a1).join('\n') + '\n' + lines.slice(b0, b1).join('\n');

function hook(name, from, to) {
  if (!code.includes(from)) throw new Error(`hook "${name}" failed: the page's code changed there (${from.slice(0, 60)}...)`);
  code = code.replace(from, to);
}
hook('grids', 'function makeVoxelGrid(S, tileFn, aoFn, offX = 0, offZ = 0) {',
  'function makeVoxelGrid(S, tileFn, aoFn, offX = 0, offZ = 0) { const __g = makeVoxelGrid0(S, tileFn, aoFn, offX, offZ); __STATS.grids.push(__g); return __g; }\n function makeVoxelGrid0(S, tileFn, aoFn, offX = 0, offZ = 0) {');
hook('leafMap', "const dirs = [[1,0,0,1],[-1,0,0,2],[0,1,0,4],[0,-1,0,8],[0,0,1,16],[0,0,-1,32]];\n      for (const lf of leafMap.values())",
  "__STATS.leafMap = leafMap; const dirs = [[1,0,0,1],[-1,0,0,2],[0,1,0,4],[0,-1,0,8],[0,0,1,16],[0,0,-1,32]];\n      for (const lf of leafMap.values())");
hook('cfg', 'const cfg = STAGE_CFG[stage];', 'const cfg = __STATS.cfg || STAGE_CFG[stage];');
hook('leafRecs', 'if (lf.rim && !hasUp && !hasDn && isUmb) {',
  'const __lr = { x: lf.x, yi: lf.yi, z: lf.z, rim: lf.rim, tone: toneTile, fringe: !!(lf.rim && !hasUp && !hasDn && isUmb), wisp: null }; __STATS.leafRecs.push(__lr);\n        if (lf.rim && !hasUp && !hasDn && isUmb) {');
hook('wisps', 'leaves.crossPlane(wx, wy - 0.85, wz, 0.92, 0.90, leafTiles[4], 0.84, hash3(lf.x, 7, lf.z, ns)*Math.PI);',
  '{ __lr.wisp = hash3(lf.x, 7, lf.z, ns)*Math.PI; leaves.crossPlane(wx, wy - 0.85, wz, 0.92, 0.90, leafTiles[4], 0.84, __lr.wisp); }');
hook('thorns', 'extras.taperedBeam(bp, th.r, add(bp, mul(th.d, th.len)), th.r*0.18, T.THORN, 1.0, 1.04, true);',
  '__STATS.thorns.push({ p: bp, r: th.r, tip: add(bp, mul(th.d, th.len)) }); extras.taperedBeam(bp, th.r, add(bp, mul(th.d, th.len)), th.r*0.18, T.THORN, 1.0, 1.04, true);');
hook('pods', 'const p0 = [pd.p[0]*sc + offX, pd.p[1]+0.9*old, pd.p[2]*sc + offZ];',
  'const p0 = [pd.p[0]*sc + offX, pd.p[1]+0.9*old, pd.p[2]*sc + offZ]; __STATS.pods.push({ p: p0, yaw: pd.yaw });');

const __STATS = { grids: [], leafMap: null, leafRecs: [], thorns: [], pods: [], cfg: null };
const window = {};
const document = {};
const api = new Function('__STATS', 'window', 'document', code + '\nreturn { generateSkeleton, stampTree, MeshBuf, scatterNewBranchesUnderTree, slicePoly, T };')(__STATS, window, document);
module.exports = { api, __STATS };
