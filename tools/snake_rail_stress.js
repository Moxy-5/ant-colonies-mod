// The stress test of the snake rail (docs/plans/python-rail.md, 2026-12-02): walks the python over every named test
// ground and over random ones, at its three sizes and three gaits, and measures what would show as jank:
//   parts in blocks, sharp bends, jumps from one tick to the next, and (the other way: too stiff) how much of the body
//   lies on the ground and how high it floats.
//
//   node tools/snake_rail_stress.js                    the named grounds and 60 random ones of each kind, middle stiffness
//   node tools/snake_rail_stress.js --random 200       more random ones
//   node tools/snake_rail_stress.js --stiff 0.4,0.7,1  compare stiffnesses (a table a stiffness)
//   node tools/snake_rail_stress.js --only gap1        only scenes whose name has this in it
//   node tools/snake_rail_stress.js --set soft=0.5     any of the rail's numbers
//   node tools/snake_rail_stress.js --json out.json    the results as a file (the page shows them)
'use strict';
const fs = require('fs');
const path = require('path');
const SR = require('./snake_rail.js');
const S = require('./snake_rail_scenes.js');

const args = process.argv.slice(2);
const arg = (name, dflt) => { const i = args.indexOf('--' + name); return i < 0 ? dflt : args[i + 1]; };
const flag = name => args.includes('--' + name);
const stiffs = String(arg('stiff', '0.7')).split(',').map(Number);
const randoms = parseInt(arg('random', '60'), 10);
const only = arg('only', '');
const extra = {};
args.forEach((a, i) => { if (a === '--set') { const [k, v] = args[i + 1].split('='); extra[k] = v === 'true' ? true : v === 'false' ? false : Number(v); } });

const geo = JSON.parse(fs.readFileSync(path.join(__dirname, '../savanna/src/main/resources/assets/antcolonies/geo/entity/african_rock_python.geo.json'), 'utf8'));
const body = SR.bodyFromGeo(geo);

// the sizes: a young one, a grown one, an old giant; the gaits by turns
const SIZES = [0.5, 1.0, 1.5], GAITS = ['slither', 'prowl', 'fast'];

function jobs() {
  const out = [];
  S.list().forEach((sc, i) => {
    SIZES.forEach((size, k) => out.push({id: sc.id, group: sc.group, size, gait: GAITS[(i + k) % 3]}));
  });
  S.randomKinds().forEach(kind => {
    for (let n = 1; n <= randoms; n++) out.push({id: 'random:' + kind.id + ':' + n, group: 'Random: ' + kind.title.replace('Random ', ''), size: SIZES[n % 3], gait: GAITS[(n >> 1) % 3]});
  });
  return out.filter(j => !only || j.id.includes(only));
}

function add(total, st) {
  total.runs++;
  total.frames += st.frames;
  total.clipFrames += st.clipFrames;
  total.clipRuns += st.clipFrames > 0 ? 1 : 0;
  total.deepest = Math.max(total.deepest, st.deepest);
  total.bendMax = Math.max(total.bendMax, st.bendMax);
  total.headBend = Math.max(total.headBend, st.headBend);
  total.bendSum += st.bendSum; total.bendCount += st.bendCount; total.bendOver += st.bendOver;
  total.floatMax = Math.max(total.floatMax, st.floatMax);
  total.floatSum += st.floatSum; total.touch += st.touch; total.parts += st.parts;
  total.surge = Math.max(total.surge, st.surge);
  total.pop = Math.max(total.pop, st.pop);
  total.popFrames += st.popFrames;
  total.wobble = Math.max(total.wobble, st.wobble);
  total.fallbacks += st.fallbacks;
}
const blank = () => ({headBend: 0, runs: 0, frames: 0, clipFrames: 0, clipRuns: 0, deepest: 0, bendMax: 0, bendSum: 0, bendCount: 0, bendOver: 0,
  floatMax: 0, floatSum: 0, touch: 0, parts: 0, surge: 0, pop: 0, popFrames: 0, wobble: 0, fallbacks: 0, noRoute: 0, stuck: 0});

function row(name, t) {
  const pct = (a, b) => (b ? (100 * a / b).toFixed(a / b < 0.001 && a > 0 ? 3 : 1) : '0') + '%';
  return [name.padEnd(46), String(t.runs).padStart(4), pct(t.clipFrames, t.frames).padStart(8), t.deepest.toFixed(2).padStart(6),
    t.headBend.toFixed(0).padStart(5), t.bendMax.toFixed(0).padStart(5), pct(t.bendOver, t.bendCount).padStart(8), (t.bendCount ? t.bendSum / t.bendCount : 0).toFixed(1).padStart(5),
    pct(t.touch, t.parts).padStart(7), t.floatMax.toFixed(2).padStart(6), t.surge.toFixed(1).padStart(6), t.pop.toFixed(2).padStart(6),
    pct(t.popFrames, t.frames).padStart(7), t.wobble.toFixed(3).padStart(7), String(t.stuck).padStart(5)].join(' ');
}
const HEAD = ['ground'.padEnd(46), 'runs', ' in blk%', ' deep', ' head', ' bend', ' sharp%', ' mean', ' touch%', ' float', ' surge', '  pop', '  pop%', ' wobble', 'stuck'].join(' ');

const results = {made: new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10), randoms, settings: []};
const list = jobs();
for (const stiff of stiffs) {
  const opts = Object.assign({stiff}, extra);
  const groups = new Map(), all = blank(), worst = [], jams = [];
  const t0 = Date.now();
  for (const job of list) {
    const scene = S.make(job.id);
    const g = groups.get(job.group) || blank();
    groups.set(job.group, g);
    if (!scene) { g.noRoute++; all.noRoute++; continue; }
    scene.scale = job.size; scene.gait = job.gait;
    let res;
    try { res = SR.run(scene, body, opts, 3000); } catch (e) { console.log('ERROR', job.id, job.size, e.stack); continue; }
    // a run whose head box jammed on the way says nothing of the body (its box shuffled on the spot for the rest of
    // the run): counted, listed, and left out of the sums
    if (!res.stats.reached) { g.stuck++; all.stuck++; jams.push(job.id + '@' + job.size); continue; }
    add(g, res.stats); add(all, res.stats);
    worst.push({id: job.id, size: job.size, gait: job.gait, deepest: res.stats.deepest, clip: res.stats.clipFrames, bend: res.stats.bendMax, pop: res.stats.pop, float: res.stats.floatMax, reached: res.stats.reached,
      at: {deepest: res.stats.deepAt && res.stats.deepAt.t, bend: res.stats.bendAt && res.stats.bendAt.t, pop: res.stats.popAt && res.stats.popAt.t}});
  }
  console.log('\n=== stiffness ' + stiff + (Object.keys(extra).length ? ' ' + JSON.stringify(extra) : '') + '  (' + ((Date.now() - t0) / 1000).toFixed(0) + ' s) ===');
  console.log(HEAD);
  for (const [name, t] of groups) console.log(row(name, t));
  console.log(row('ALL', all));
  if (all.fallbacks) console.log('rope fallbacks:', all.fallbacks);
  if (jams.length) console.log('head box jammed (left out):', jams.join('; '));
  if (all.noRoute) console.log('random grounds with no route (skipped):', all.noRoute);
  const top = (key, k) => worst.slice().sort((a, b) => b[key] - a[key]).slice(0, k).map(w => w.id + '@' + w.size + ' ' + w[key].toFixed(2)).join('; ');
  console.log('deepest in blocks:', top('deepest', 6));
  console.log('sharpest bends:   ', top('bend', 6));
  console.log('biggest jumps:    ', top('pop', 6));
  if (flag('list')) worst.forEach(w => console.log('  ', w.id.padEnd(30), w.size, w.gait.padEnd(8), 'deep', w.deepest.toFixed(2), 'clipFrames', w.clip, 'bend', w.bend.toFixed(0), 'pop', w.pop.toFixed(2), 'float', w.float.toFixed(2), w.reached ? '' : 'STUCK'));
  // the worst runs of each kind, for the page to show (which ground, size and gait, and the tick)
  const worstOf = key => worst.slice().sort((a, b) => b[key] - a[key]).slice(0, 8).map(w => ({id: w.id, size: w.size, gait: w.gait, value: w[key], t: w.at[key]}));
  results.settings.push({stiff, groups: [...groups].map(([name, t]) => Object.assign({name}, t)), all, jams,
    worst: {deepest: worstOf('deepest'), bend: worstOf('bend'), pop: worstOf('pop')}});
}
const out = arg('json', '');
if (out) { fs.writeFileSync(out, JSON.stringify(results)); console.log('wrote', out); }
