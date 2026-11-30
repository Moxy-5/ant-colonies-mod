const { api, __STATS } = require('./harness.js');
const { generateSkeleton, stampTree, MeshBuf, T } = api;
const stages = ['seedling','sapling','young','mature','grown','ancient','snag','shed','fallen'];
const out = [];
for (const sp of ['umbrella','camel']) for (const form of ['A','B','C']) {
  const seeds = process.argv[3] === 'grove' ? [{A:1,B:2,C:3}[form]] : [1,2,3];
  for (const seed of seeds) {
    const sk = generateSkeleton(sp, form, seed);
    const lv = {}; for (const b of sk.branches) lv[b.level] = (lv[b.level]||0)+1;
    console.log(`\n${sp} ${form} seed${seed}: height ${sk.height.toFixed(2)} crownR ${sk.crownR.toFixed(2)} forkY ${sk.forkY.toFixed(2)} forkPt ${sk.forkPt.map(v=>v.toFixed(2))} trunkLen ${sk.trunkLen.toFixed(2)} maxReach ${sk.maxReach.toFixed(2)} rBase ${sk.trunkRBase.toFixed(2)} rFork ${sk.trunkRFork.toFixed(2)} roots ${sk.roots.length} branches ${JSON.stringify(lv)} pads ${sk.pads.length} thorns ${sk.thorns.length} pods ${sk.pods.length} fallAz ${sk.fallAz.toFixed(2)}`);
    for (const st of (process.argv[4] ? process.argv[4].split(',') : stages)) {
      __STATS.grids = []; __STATS.leafMap = null;
      const wood = new MeshBuf(), leaves = new MeshBuf(), extras = new MeshBuf();
      stampTree(sk, st, { showCanopy: true, showDetails: true }, wood, leaves, extras, 0, 0);
      const gs = __STATS.grids.map(g => `S${g.S}:${g.vox.size}`).join(' ');
      let maxY = 0, minX=1e9,maxX=-1e9,minZ=1e9,maxZ=-1e9;
      for (const g of __STATS.grids) for (const c of g.vox.values()) { maxY = Math.max(maxY, (c.y+1)/g.S); minX=Math.min(minX,c.x/g.S); maxX=Math.max(maxX,(c.x+1)/g.S); minZ=Math.min(minZ,c.z/g.S); maxZ=Math.max(maxZ,(c.z+1)/g.S);}
      let lMaxY = 0, lMaxR = 0;
      if (__STATS.leafMap) for (const lf of __STATS.leafMap.values()) { const step = sp==='umbrella'?1:0.5; lMaxY = Math.max(lMaxY, lf.yi*step+step); lMaxR = Math.max(lMaxR, Math.hypot(lf.x, lf.z)+0.5); }
      console.log(`  ${st.padEnd(8)} woodQuads ${wood.quadCount} voxels[${gs}] leafCells ${__STATS.leafMap ? __STATS.leafMap.size : 0} leafQuads ${leaves.quadCount} extrasQuads ${extras.quadCount} woodTop ${maxY.toFixed(1)} woodX ${minX.toFixed(1)}..${maxX.toFixed(1)} woodZ ${minZ.toFixed(1)}..${maxZ.toFixed(1)} leafTop ${lMaxY.toFixed(1)} leafR ${lMaxR.toFixed(1)}`);
    }
  }
}
