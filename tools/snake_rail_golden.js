// Writes the cases the Java port of the rail must match joint for joint (framework's SnakeRailTest):
//   node tools/snake_rail_golden.js        writes framework/src/test/resources/snake_rail/cases.json
// Each case: a ground's blocks, the snake's size and gait, then tick by tick where the head's box was and its way on
// (rounded, and the JS rail is run on the rounded numbers, so both sides start from the same ones), and the joints the
// JS rail gave every few ticks. Run it again after any change to tools/snake_rail.js's rail, then the Java test.
'use strict';
const fs = require('fs'), path = require('path');
const SR = require('./snake_rail.js'), S = require('./snake_rail_scenes.js');
const ROOT = path.resolve(__dirname, '..');
const geo = JSON.parse(fs.readFileSync(path.join(ROOT, 'savanna/src/main/resources/assets/antcolonies/geo/entity/african_rock_python.geo.json'), 'utf8'));
const body = SR.bodyFromGeo(geo);
const r6 = v => Math.round(v * 1e6) / 1e6, r9 = v => Math.round(v * 1e9) / 1e9;

// (ground, size, gait, ticks, whether its first lie is laid in a wave, the afloat depth)
const CASES = [
  ['updown:straight', 1.0, 'slither', 170, false, 0.09],
  ['gap1:diagonal', 0.5, 'fast', 110, true, 0.09],
  ['tunnel_winding_steps', 1.5, 'prowl', 200, false, 0.09],
  ['cave_low', 1.5, 'slither', 150, false, 0.09],
  ['bank', 1.0, 'slither', 190, true, 0.28],
  ['spiral', 1.0, 'slither', 110, false, 0.09],
];
const out = {body: {jz: body.jz, jy: body.jy, widePx: body.widePx, thickPx: body.thickPx, nosePx: body.nosePx}, cases: []};
for (const [id, scale, gaitName, ticks, wavy, floatUnder] of CASES) {
  const scene = S.make(id), gait = SR.GAITS[gaitName];
  const walker = new SR.Walker(scene.world, scene.route, {scale, speed: gait.speed, y: scene.startY});
  const rail = new SR.Rail(scene.world, body, {scale, floatUnder});
  const length = (body.tipZ - body.noseZ) / 16 * scale;
  const sx = r6(walker.x), sy = r6(walker.y), sz = r6(walker.z), dx = r6(walker.dx), dz = r6(walker.dz);
  rail.start(sx, sy, sz, dx, dz, length + 1, wavy ? gait : undefined);
  const cols = [];
  scene.world.cols.forEach((spans, key) => { cols.push([Math.floor(key / 65536) - 32768, key % 65536 - 32768].concat(spans)); });
  const water = [];
  scene.world.water.forEach((top, key) => { water.push([Math.floor(key / 65536) - 32768, key % 65536 - 32768, top]); });
  const c = {id, scale, amp: gait.amp, wave: gait.wave, floatUnder, wavy, start: [sx, sy, sz, dx, dz, length + 1], keep: length + 6, cols, water, ticks: []};
  for (let t = 0; t < ticks && !walker.done && walker.stuck < 40; t++) {
    walker.tick();
    const g = walker.guess(rail.o.ahead * Math.max(1, scale) + 1, true, body.nosePx / 16 * scale);
    const guess = [];
    for (let k = 1; k < g.length; k += 2) guess.push({x: r6(g[k].x), y: r6(g[k].y), z: r6(g[k].z)});     // (every other point is plenty)
    const hx = r6(walker.x), hy = r6(walker.y), hz = r6(walker.z);
    rail.update(hx, hy, hz, gait, guess);
    rail.trim(length + 6);
    const row = {h: [hx, hy, hz], g: [].concat(...guess.map(p => [p.x, p.y, p.z]))};
    if (t % 5 === 4) row.j = Array.from(rail.joints(new Float64Array(body.jz.length * 4))).map(r9);
    c.ticks.push(row);
  }
  c.fallbacks = rail.fallbacks;
  out.cases.push(c);
  console.log(id, 'size', scale, c.ticks.length, 'ticks, the rope did not settle', rail.fallbacks, 'times');
}
const file = path.join(ROOT, 'framework/src/test/resources/snake_rail/cases.json');
fs.mkdirSync(path.dirname(file), {recursive: true});
fs.writeFileSync(file, JSON.stringify(out));
console.log('wrote', path.relative(ROOT, file), Math.round(fs.statSync(file).size / 1024), 'KB');
