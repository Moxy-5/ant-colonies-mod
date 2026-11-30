// Checks Neon's acacia page against what the game needs (docs/plans/acacia-remake.md, step 1 and "Neon's part";
// made 2026-11-30). Runs the page's own tree code, so Neon can run it on its own page after each fix:
//
//   node tools/acacia_reference/check.js <page> [--days] [--json <file>] [--trees umbrella_A_s1,...]
//
// For the 18 reference trees it reports:
//   1. Day by day (fix 3): wood the tree loses from one game day to the next while growing (0.06 to 1.25 at normal
//      speed, tree.js), split into wood gone (its space no longer wood) and wood moved to another grid (the same space
//      now drawn by a coarser or finer grid), where it is (roots, trunk, crown), and bark that changes tile.
//      The game's rule: wood only lengthens and thickens; nothing lost but self-pruned twigs.
//   2. Death (fix 3): wood a tree gains when it dies (the snag drawn from the grown tree with `old` 0.2 pushes wood out
//      and up), wood the shed snag has that the snag has not, and an ancient tree's wood its snag no longer has.
//   3. Floating (fix 1): at the nine stages (every day too with --days), pieces of wood that do not hold to the ground
//      by faces (those held only along an edge counted apart), and leaf clouds with no wood within about a block.
//   4. The nest (fix 2): at grown and ancient, the page's own eyrie spot (its scene: the first bough's third point) and
//      the export's goblet anchor (savanna/src/test/resources/acacia_shapes_viewer.json.gz): wood under it, wood
//      through it (the central shoot, within 0.6), wood in its clearing (1.48, the export's) and in the game's nest
//      room (1.7), from 0.35 to 3.2 above it, leaves in its halo (2.1 round, 1.2 to 3.2 up: leaves higher are fine,
//      the game's eagle flies in sideways along a lane to open sky, savanna NestLane, checked in Java in step 2),
//      boughs starting within 1.5.
//   5. Dead wood (pick 6): at snag, shed and fallen, the wood in blocks, the cells holding it, how full they are,
//      and the termite food at 32 pieces a block of wood against 32 a cell (counting cells as today's blocks).
// A summary at the end says, per check, how many trees pass. Exit code 0 always (it reports, it does not judge).
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const R = require('./tree.js');

const args = process.argv.slice(2);
const page = args[0];
if (!page) throw new Error('give the viewer page');
const opt = name => { const i = args.indexOf(name); return i < 0 ? null : (args[i + 1] || true); };
const allDays = args.includes('--days');
const onlyTrees = typeof opt('--trees') === 'string' ? opt('--trees').split(',') : null;
const exportFile = path.join(__dirname, '..', '..', 'savanna', 'src', 'test', 'resources', 'acacia_shapes_viewer.json.gz');
const blueprints = fs.existsSync(exportFile) ? JSON.parse(zlib.gunzipSync(fs.readFileSync(exportFile))).blueprints : {};

const f1 = v => v.toFixed(1), f2 = v => v.toFixed(2);
const results = [];

function place(sk, x, y, z) {
  // roots: low and out past the trunk's foot; trunk: below the fork, near the trunk's line; else the crown
  const h = Math.hypot(x, z);
  if (y < 1.0 && h > sk.trunkRBase + 0.3) return 'roots';
  if (y < sk.forkY) {
    let best = sk.trunkPts[0];
    for (const tp of sk.trunkPts) if (Math.abs(tp.p[1] - y) < Math.abs(best.p[1] - y)) best = tp;
    if (Math.hypot(x - best.p[0], z - best.p[2]) < best.r + 1.0) return 'trunk';
  }
  return 'crown';
}

function lostBetween(sk, prev, cur) {
  const out = { lost: 0, gone: 0, goneVolume: 0, moved: 0, retiled: 0, where: { roots: 0, trunk: 0, crown: 0 } };
  for (const [S, a] of Object.entries(prev.grids)) {
    const b = cur.grids[S] || new Map();
    for (const [k, tile] of a) {
      if (b.has(k)) { if (b.get(k) !== tile) out.retiled++; continue; }
      out.lost++;
      const [x, y, z] = R.unkey(k), px = (x + 0.5) / S, py = (y + 0.5) / S, pz = (z + 0.5) / S;
      if (R.woodAt(cur.grids, px, py, pz, +S)) { out.moved++; continue; }
      out.gone++; out.goneVolume += 1 / (S * S * S);
      out.where[place(sk, px, py, pz)]++;
    }
  }
  return out;
}

/** Wood (blocks) of `a` whose space is not wood in `b`. */
function volumeNotIn(a, b) {
  let v = 0;
  for (const [S, cubes] of Object.entries(a.grids)) for (const k of cubes.keys()) {
    const [x, y, z] = R.unkey(k);
    if (!R.woodAt(b.grids, (x + 0.5) / S, (y + 0.5) / S, (z + 0.5) / S)) v += 1 / (S * S * S);
  }
  return v;
}
const volume = t => Object.entries(t.grids).reduce((v, [S, m]) => v + m.size / (S * S * S), 0);

function floating(t) {
  const ps = R.pieces(t.grids).filter(p => !p.ground);
  const clouds = R.leafClouds(t).filter(c => c.held === 0);
  return {
    pieces: ps.length, edge: ps.filter(p => p.edge).length,
    cubes: ps.reduce((n, p) => n + p.cubes, 0), volume: ps.reduce((n, p) => n + p.volume, 0),
    apart: ps.filter(p => !p.edge).map(p => ({ cubes: p.cubes, y: [p.minY, p.maxY], at: [p.x, p.z] })),
    clouds: clouds.length, cloudCells: clouds.reduce((n, c) => n + c.cells, 0),
    cloudList: clouds.map(c => ({ cells: c.cells, y: [c.minY, c.maxY], at: [c.x, c.z] })),
  };
}

function nestAt(sk, t, a) {
  const [ax, ay, az] = a;
  let under = 0, shoot = 0, room148 = 0, room17 = 0;
  for (const [S, cubes] of Object.entries(t.grids)) for (const k of cubes.keys()) {
    const [x, y, z] = R.unkey(k), px = (x + 0.5) / S, py = (y + 0.5) / S, pz = (z + 0.5) / S, v = 1 / (S * S * S);
    const h = Math.hypot(px - ax, pz - az), dy = py - ay;
    if (h < 0.8 && dy >= -1.0 && dy <= 0) under += v;
    if (dy >= 0.35 && dy <= 3.2) {
      if (h < 0.6) shoot += v;
      if (h < 1.48) room148 += v;
      if (h < 1.7) room17 += v;
    }
  }
  let halo = 0;
  for (const l of t.leaves) {
    const cy = l.yi * t.leafStep + t.leafStep / 2;
    if (Math.hypot(l.x - ax, l.z - az) < 2.1 && cy - ay >= 1.2 && cy - ay <= 3.2) halo++;
  }
  const boughs = sk.branches.filter(b => Math.hypot(b.pts[0].p[0] - ax, b.pts[0].p[1] - ay, b.pts[0].p[2] - az) < 1.5).length;
  return { at: a, under, shoot, room148, room17, halo, boughs };
}

function deadWood(t) {
  const vol = R.cellVolumes(t.grids);
  const fills = { quarter: 0, half: 0, threeQuarters: 0, most: 0, full: 0 };
  for (const v of vol.values()) {
    if (v >= 0.999) fills.full++; else if (v >= 0.75) fills.most++; else if (v >= 0.5) fills.threeQuarters++;
    else if (v >= 0.25) fills.half++; else fills.quarter++;
  }
  const blocks = [...vol.values()].reduce((a, b) => a + b, 0);
  return { blocks, cells: vol.size, fills, foodByVolume: Math.round(32 * blocks), foodByCells: 32 * vol.size };
}

for (const tr of R.TREES) {
  if (onlyTrees && !onlyTrees.includes(tr.name)) continue;
  const sk = R.skeleton(page, tr);
  const res = { tree: tr.name, days: null, death: null, floating: {}, nest: {}, dead: {} };
  const stages = {};
  for (const st of R.STAGES) stages[st] = R.grow(page, sk, st);

  // 1. day by day
  let prev = null;
  const days = [];
  for (let day = R.FIRST_DAY; day <= R.LAST_DAY; day++) {
    const d = R.dayStage(day), cur = R.grow(page, sk, d.stage, d.cfg);
    if (prev) days.push({ day, age: d.age, ...lostBetween(sk, prev, cur) });
    if (allDays && day % 1 === 0) {
      const fl = floating(cur);
      if (fl.pieces || fl.clouds) (res.floatingDays = res.floatingDays || []).push({ day, pieces: fl.pieces, edge: fl.edge, cubes: fl.cubes, clouds: fl.clouds, cloudCells: fl.cloudCells });
    }
    prev = cur;
  }
  const sum = (list, f) => list.reduce((n, x) => n + f(x), 0);
  const young = days.filter(d => d.day <= 30), oldDays = days.filter(d => d.day > 30);
  const part = list => ({
    days: list.length, lossDays: list.filter(d => d.lost > 0).length, lost: sum(list, d => d.lost), gone: sum(list, d => d.gone),
    goneVolume: sum(list, d => d.goneVolume), moved: sum(list, d => d.moved), retiled: sum(list, d => d.retiled),
    maxDay: list.reduce((m, d) => d.lost > m.lost ? d : m, { lost: 0, day: null }),
    where: { roots: sum(list, d => d.where.roots), trunk: sum(list, d => d.where.trunk), crown: sum(list, d => d.where.crown) },
  });
  res.days = { young: part(young), old: part(oldDays) };

  // 2. death
  res.death = {
    snagGains: volumeNotIn(stages.snag, stages.grown), shedGains: volumeNotIn(stages.shed, stages.snag),
    ancientLosesToSnag: volumeNotIn(stages.ancient, stages.snag), grown: volume(stages.grown), ancient: volume(stages.ancient),
    snag: volume(stages.snag),
  };

  // 3. floating at the stages
  for (const st of R.STAGES) res.floating[st] = floating(stages[st]);

  // 4. the nest
  const br0 = sk.branches.find(b => b.level === 1 && b.pts.length >= 4) || sk.branches[0];
  const pageSpot = br0 ? br0.pts[Math.min(2, br0.pts.length - 1)].p : sk.forkPt;
  const bp = blueprints[`${tr.species}_${tr.form}_s${tr.seed}`];
  for (const st of ['grown', 'ancient']) {
    res.nest[st] = { page: nestAt(sk, stages[st], [pageSpot[0], pageSpot[1] + 0.15, pageSpot[2]]) };
    if (bp && bp.eyrie_goblet) res.nest[st].goblet = nestAt(sk, stages[st], bp.eyrie_goblet.anchor);
  }

  // 5. dead wood
  for (const st of ['snag', 'shed', 'fallen']) res.dead[st] = deadWood(stages[st]);
  results.push(res);

  // the tree's report
  const Y = res.days.young, O = res.days.old;
  console.log(`\n== ${tr.name} ==`);
  console.log(`1. growing 0.06 to 1.0 (27 days): wood lost on ${Y.lossDays} days, ${Y.lost} cubes (gone ${Y.gone} = ${f1(Y.goneVolume)} blocks: roots ${Y.where.roots}, trunk ${Y.where.trunk}, crown ${Y.where.crown}; moved to another grid ${Y.moved}); most in a day ${Y.maxDay.lost} (day ${Y.maxDay.day}); retiled ${Y.retiled}`);
  console.log(`   grown to ancient (100 days): wood lost on ${O.lossDays} days, ${O.lost} cubes (gone ${O.gone} = ${f1(O.goneVolume)} blocks: roots ${O.where.roots}, trunk ${O.where.trunk}, crown ${O.where.crown}; moved ${O.moved}); most in a day ${O.maxDay.lost} (day ${O.maxDay.day}); retiled ${O.retiled}`);
  const D = res.death;
  console.log(`2. death: the snag has ${f1(D.snagGains)} blocks of wood the grown tree has not (of ${f1(D.snag)}); the shed snag ${f1(D.shedGains)} the snag has not; an ancient tree's snag lacks ${f1(D.ancientLosesToSnag)} of its ${f1(D.ancient)} blocks`);
  const fl = R.STAGES.filter(st => res.floating[st].pieces || res.floating[st].clouds);
  console.log(`3. floating: ${fl.length ? fl.map(st => { const F = res.floating[st]; return `${st} ${F.pieces} wood pieces off the ground (${F.edge} held only along an edge; ${F.cubes} cubes${F.apart.length ? ', apart at y ' + F.apart.map(p => f1(p.y[0])).join('/') : ''})${F.clouds ? `, ${F.clouds} leaf clouds with no wood near (${F.cloudCells} cells, y ${F.cloudList.map(c => f1(c.y[0]) + '-' + f1(c.y[1])).join(', ')})` : ''}`; }).join('; ') : 'none at the stages'}`);
  if (res.floatingDays) console.log(`   on the days: ${res.floatingDays.length} days with floating wood or leaves (first day ${res.floatingDays[0].day})`);
  for (const st of ['grown', 'ancient']) for (const [which, n] of Object.entries(res.nest[st])) {
    console.log(`4. nest, ${st}, ${which === 'page' ? "the page's eyrie spot" : "the export's goblet anchor"} at ${n.at.map(f2).join(', ')}: wood under ${f2(n.under)}, through it ${f2(n.shoot)}, in the 1.48 clearing ${f2(n.room148)}, in the game's 1.7 room ${f2(n.room17)} blocks; leaves in its halo ${n.halo}; boughs starting within 1.5: ${n.boughs}`);
  }
  for (const st of ['snag', 'shed', 'fallen']) {
    const w = res.dead[st];
    console.log(`5. dead wood, ${st}: ${f1(w.blocks)} blocks of wood in ${w.cells} cells (full ${w.fills.full}, 3/4+ ${w.fills.most}, 1/2+ ${w.fills.threeQuarters}, 1/4+ ${w.fills.half}, less ${w.fills.quarter}); food ${w.foodByVolume} by volume, ${w.foodByCells} by cells`);
  }
}

// --- the summary -------------------------------------------------------------------------------------------------
const rng = (f) => { const v = results.map(f); return `${f1(Math.min(...v))} to ${f1(Math.max(...v))}`; };
const count = (f) => results.filter(f).length;
const N = results.length;
console.log(`\n== summary over ${N} trees ==`);
console.log(`fix 3, growing loses no wood: ${count(r => r.days.young.lost === 0)} of ${N} pass while young (cubes lost ${rng(r => r.days.young.lost)}, gone ${rng(r => r.days.young.goneVolume)} blocks); ${count(r => r.days.old.lost === 0)} of ${N} from grown to ancient (cubes lost ${rng(r => r.days.old.lost)})`);
console.log(`fix 3, dying moves no wood: ${count(r => r.death.snagGains < 0.01 && r.death.shedGains < 0.01)} of ${N} pass (the snag gains ${rng(r => r.death.snagGains)} blocks)`);
console.log(`fix 1, nothing floating at the stages: ${count(r => R.STAGES.every(st => !r.floating[st].pieces && !r.floating[st].clouds))} of ${N} pass; wood off the ground: ${R.STAGES.map(st => `${st} ${count(r => r.floating[st].pieces > 0)}`).join(', ')}; leaf clouds with no wood: ${R.STAGES.map(st => `${st} ${count(r => r.floating[st].clouds > 0)}`).join(', ')}`);
const nestOk = n => n && n.under > 0.05 && n.room17 < 0.01 && n.halo === 0;
console.log(`fix 2, a nest spot with wood under it and room round it (nothing in 1.7, no leaves in the halo), grown: the page's spot ${count(r => nestOk(r.nest.grown.page))} of ${N}, the goblet anchor ${count(r => nestOk(r.nest.grown.goblet))} of ${N}`);
console.log(`pick 6, dead wood (blocks of wood): snag ${rng(r => r.dead.snag.blocks)}, shed ${rng(r => r.dead.shed.blocks)}, fallen ${rng(r => r.dead.fallen.blocks)}; fallen cells ${rng(r => r.dead.fallen.cells)}`);
const jsonOut = opt('--json');
if (typeof jsonOut === 'string') { fs.writeFileSync(jsonOut, JSON.stringify(results, null, 1)); console.log(`written ${jsonOut}`); }
