// Loads the tree code of Neon's approved acacia viewer (references/workshop/acacias/savanna_complete_final_viewer.html,
// lines 133-958 and 1019-1330) into Node, so its trees can be dumped as the Java port's reference (docs/plans/acacia-remake.md,
// step 2). Usage: require('./harness.js') after setting process.argv[2] to the page. Made 2026-11-30 while planning.
const fs = require('fs');
const lines = fs.readFileSync(process.argv[2], 'utf8').split('\n');
let code = lines.slice(132, 958).join('\n') + '\n' + lines.slice(1018, 1330).join('\n');
code = code.replace('function makeVoxelGrid(S, tileFn, aoFn, offX = 0, offZ = 0) {',
  'function makeVoxelGrid(S, tileFn, aoFn, offX = 0, offZ = 0) { const __g = makeVoxelGrid0(S, tileFn, aoFn, offX, offZ); __STATS.grids.push(__g); return __g; }\n function makeVoxelGrid0(S, tileFn, aoFn, offX = 0, offZ = 0) {');
code = code.replace("const dirs = [[1,0,0,1],[-1,0,0,2],[0,1,0,4],[0,-1,0,8],[0,0,1,16],[0,0,-1,32]];\n      for (const lf of leafMap.values())",
  "__STATS.leafMap = leafMap; const dirs = [[1,0,0,1],[-1,0,0,2],[0,1,0,4],[0,-1,0,8],[0,0,1,16],[0,0,-1,32]];\n      for (const lf of leafMap.values())");
if (!code.includes('__STATS.leafMap')) throw new Error('leaf hook failed');
const __STATS = { grids: [], leafMap: null };
const window = {};
const document = {};
const api = new Function('__STATS', 'window', 'document', code + '\nreturn { generateSkeleton, stampTree, MeshBuf, scatterNewBranchesUnderTree, slicePoly, T };')(__STATS, window, document);
module.exports = { api, __STATS };
