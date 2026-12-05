/*
 * The rock python's obstacle course for the game's film camera, written out from the offline test's own grounds
 * (docs/plans/python-rail.md, "Into the game", step 4; 2026-12-02).
 *
 *   node tools/snake_rail_film.js                 writes tools/film/python_course/<ground>.film, one scene a ground
 *   ./gradlew runFilm -PfilmScene=tools/film/python_course
 *   pictures and checks in run-film/screenshots/python_course_<ground>/ (read run-film/screenshots/checks.txt first)
 *
 * Each scene builds the ground's blocks as tools/snake_rail_scenes.js makes them (whole blocks, slabs for its half
 * blocks, water), sets a python down at the route's start and sends it along the route's points with its own legs, the
 * cameras following from the side, three quarters and above, a picture every few ticks, its body recorded. In the
 * grounds with a roof, every block but the floor the snake lies on is glass, so the cameras see in (glass is as solid
 * as stone to the film's parts-in-blocks check). Prints the offline rule's own numbers for the same grounds.
 * Read a film's body with python tools/snake_rail_game.py run-film/screenshots/python_course_<ground>.
 */
'use strict';
const fs = require('fs');
const path = require('path');
const SR = require('./snake_rail.js');
const SC = require('./snake_rail_scenes.js');

const ROOT = path.resolve(__dirname, '..');
const OUT = path.join(ROOT, 'tools/film/python_course');
const GEO = path.join(ROOT, 'savanna/src/main/resources/assets/antcolonies/geo/entity/african_rock_python.geo.json');

// the grounds filmed: the user's own cases first (1-block gaps, ups and downs in quick succession), then the hardest
// named ones; `pace` 1 its slither, 1.5 its flight
const GROUNDS = [
  {id: 'updown:straight', pace: 1},
  {id: 'updown:diagonal', pace: 1.5},
  {id: 'gap1:straight', pace: 1},
  {id: 'gaps_row:slanted', pace: 1},
  {id: 'saw:straight', pace: 1},
  {id: 'course:straight', pace: 1},
  {id: 'slab_stairs:slanted', pace: 1},
  {id: 'spiral', pace: 1},
  {id: 'cave_low', pace: 1},
  {id: 'tunnel_winding_steps', pace: 1},
  {id: 'bank', pace: 1},
];
// where the offline ground's corner (0, 0, 0) is in the film's flat world (its grass top is at -62)
const OX = -27, OY = -58, OZ = -9;
// the ground's first row of blocks is laid this much farther back, so the whole body starts on the ground it will cross
// (a body 8 blocks long set down 1.5 blocks in hung off the ground's end, a 3-block cliff in the film's world)
const RUN_UP = 10;
const EVERY = 5;       // a picture every this many ticks

function unkey(k) {
  return [Math.floor(k / 65536) - 32768, (k % 65536) - 32768];
}

function film(ground, body) {
  const scene = SC.make(ground.id);
  const name = 'python_course_' + ground.id.replace(/[:]/g, '_');
  const run = SR.run(Object.assign({}, scene, {scale: 1, gait: ground.pace > 1 ? 'fast' : 'slither'}), body, {});
  // the columns its body lies over in the offline run: their floors stay stone where the rest turns to glass
  const lain = new Set();
  const count = body.jz.length;
  run.frames.forEach(j => {
    for (let i = 0; i < count; i++) {
      for (const dx of [-0.3, 0, 0.3]) for (const dz of [-0.3, 0, 0.3]) {
        lain.add(SR.World.key(Math.floor(j[3 * i] + dx), Math.floor(j[3 * i + 2] + dz)));
      }
    }
  });
  let roofed = false;
  scene.world.cols.forEach(s => { if (s.length > 2) roofed = true; });
  const L = [];
  L.push('# The rock python on the offline test ground "' + scene.title + '" (' + ground.id + '), written by tools/snake_rail_film.js:');
  L.push('# do not change by hand. Offline at this size: ' + offline(run.stats));
  L.push('scene ' + name);
  L.push('cmd time set noon');
  L.push('cmd weather clear');
  L.push('cmd kill @e[type=!player]');
  // (cleared as high as the highest ground stands, the spiral stair; a fill takes 32768 blocks at most)
  for (const [y0, y1] of [[-61, -46], [-45, -30]]) {
    L.push('cmd fill -40 ' + y0 + ' -18 -10 ' + y1 + ' 18 minecraft:air');
    L.push('cmd fill -9 ' + y0 + ' -18 22 ' + y1 + ' 18 minecraft:air');
  }
  // (the blocks gathered, then joined into as few boxes as they make: along z, then along x)
  const puts = [];
  const put = (ix, iz, y0, y1, block) => {
    if (y1 < y0) return;
    puts.push({x0: ix, x1: ix, z0: iz, z1: iz, y0: Math.max(-61 - OY, y0), y1, block});
  };
  const flush = () => {
    const same = (a, b) => a.y0 === b.y0 && a.y1 === b.y1 && a.block === b.block;
    puts.sort((a, b) => a.x0 - b.x0 || a.y0 - b.y0 || a.y1 - b.y1 || (a.block < b.block ? -1 : a.block > b.block ? 1 : 0) || a.z0 - b.z0);
    const rows = [];
    puts.forEach(q => {
      const last = rows[rows.length - 1];
      if (last && last.x0 === q.x0 && same(last, q) && last.z1 + 1 === q.z0) last.z1 = q.z1; else rows.push(q);
    });
    rows.sort((a, b) => a.z0 - b.z0 || a.z1 - b.z1 || a.y0 - b.y0 || a.y1 - b.y1 || (a.block < b.block ? -1 : a.block > b.block ? 1 : 0) || a.x0 - b.x0);
    const boxes = [];
    rows.forEach(q => {
      const last = boxes[boxes.length - 1];
      if (last && same(last, q) && last.z0 === q.z0 && last.z1 === q.z1 && last.x1 + 1 === q.x0) last.x1 = q.x1; else boxes.push(q);
    });
    // (water last: it must not be filled over)
    boxes.sort((a, b) => (a.block === 'minecraft:water') - (b.block === 'minecraft:water'));
    boxes.forEach(q => L.push('cmd fill ' + (q.x0 + OX) + ' ' + (q.y0 + OY) + ' ' + (q.z0 + OZ) + ' ' + (q.x1 + OX) + ' ' + (q.y1 + OY) + ' '
      + (q.z1 + OZ) + ' ' + q.block));
    puts.length = 0;
  };
  const cols = [];
  const runUp = scene.route[1].x > scene.route[0].x && Math.abs(scene.route[1].z - scene.route[0].z) <= scene.route[1].x - scene.route[0].x;
  [...scene.world.cols.keys()].sort((a, b) => a - b).forEach(k => {
    const [ix, iz] = unkey(k);
    cols.push([ix, iz, scene.world.cols.get(k)]);
    if (runUp && ix === 0) for (let back = 1; back <= RUN_UP; back++) cols.push([-back, iz, scene.world.cols.get(k)]);
  });
  for (const [ix, iz, s] of cols) {
    const k = SR.World.key(ix, iz);
    for (let i = 0; i < s.length; i += 2) {
      const floor = !roofed || (i === 0 && lain.has(k));
      const lo = Math.ceil(s[i] - 1e-6), hi = Math.floor(s[i + 1] + 1e-6);
      const stone = floor ? 'minecraft:stone' : 'minecraft:glass';
      // (a floor's top block alone is stone under a roof, so the cameras see through what is under and beside it)
      if (roofed && floor) {
        put(ix, iz, lo, hi - 2, 'minecraft:glass');
        put(ix, iz, hi - 1, hi - 1, 'minecraft:stone');
      } else {
        put(ix, iz, lo, hi - 1, stone);
      }
      if (s[i + 1] - hi > 0.25) put(ix, iz, hi, hi, 'minecraft:smooth_stone_slab[type=bottom]');
      if (lo - s[i] > 0.25) put(ix, iz, lo - 1, lo - 1, 'minecraft:smooth_stone_slab[type=top]');
    }
  }
  scene.world.water.forEach((surface, k) => {
    const [ix, iz] = unkey(k);
    const s = scene.world.cols.get(k) || [];
    const bed = s.length ? Math.ceil(s[1] - 1e-6) : -3;
    put(ix, iz, bed, Math.floor(surface), 'minecraft:water');
  });
  flush();
  // the route's points, each at the height the offline head box had as it passed it: looked for onward from the point
  // before (on a spiral stair the box nearest on the map is on another lap, and the python was sent off the top)
  let passed = 0;
  const at = p => {
    let hit = -1, best = 1e9, nearest = passed;
    for (let i = passed; i < run.boxes.length; i++) {
      const d = Math.hypot(run.boxes[i][0] - p.x, run.boxes[i][2] - p.z);
      if (d < best) { best = d; nearest = i; }
      if (d < 0.75) { hit = i; break; }
    }
    if (hit < 0) hit = nearest;
    // (on to where it is nearest on this pass)
    while (hit + 1 < run.boxes.length
        && Math.hypot(run.boxes[hit + 1][0] - p.x, run.boxes[hit + 1][2] - p.z) < Math.hypot(run.boxes[hit][0] - p.x, run.boxes[hit][2] - p.z)) hit++;
    passed = hit;
    return run.boxes[hit][1];
  };
  const r = scene.route;
  const yaw = Math.atan2(-(r[1].x - r[0].x), r[1].z - r[0].z) * 180 / Math.PI;
  const num = v => (Math.round(v * 100) / 100).toString();
  L.push('lens 50');
  L.push('wait 20');
  L.push('walker antcolonies:african_rock_python ' + num(r[0].x + OX) + ' ' + num(Math.ceil(run.boxes[0][1] - 1e-6) + OY) + ' ' + num(r[0].z + OZ) + ' ' + num(yaw) + ' Led:1b');
  L.push('aim film-walker');
  L.push('cam side 0 2 -10');
  L.push('cam three 6 6 -8');
  L.push('cam top 0.01 13 0');
  L.push('record on 1 all');
  L.push('burst lying_before 4 ' + EVERY);
  // its route's points in turn (a stretch over 30 blocks in two: a route is not found that far); a route of many short
  // stretches (a found way, one point a block) is sent as a point every LEG blocks: sent block by block the python
  // stopped at each, which is no crawl
  const LEG = 10;
  const stops = [];
  let since = 0;
  for (let i = 1; i < r.length; i++) {
    const d = Math.hypot(r[i].x - r[i - 1].x, r[i].z - r[i - 1].z);
    const y = at(r[i]);
    since += d;
    if (d > 30) {
      stops.push({x: (r[i].x + r[i - 1].x) / 2, z: (r[i].z + r[i - 1].z) / 2, y, d: d / 2});
      stops.push({x: r[i].x, z: r[i].z, y, d: d / 2});
      since = 0;
    } else if (since >= LEG || i === r.length - 1) {
      stops.push({x: r[i].x, z: r[i].z, y, d: since});
      since = 0;
    }
  }
  stops.forEach((p, i) => {
    L.push('go ' + num(Math.floor(p.x) + OX) + ' ' + num(Math.ceil(p.y - 1e-6) + OY) + ' ' + num(Math.floor(p.z) + OZ) + ' ' + ground.pace);
    const ticks = p.d / (0.1 * ground.pace) * 1.2 + 30;
    L.push('burst leg' + (i + 1) + ' ' + Math.ceil(ticks / EVERY) + ' ' + EVERY);
  });
  L.push('burst lying_after 4 ' + EVERY);
  L.push('record off');
  L.push('cam off');
  L.push('aim off');
  fs.writeFileSync(path.join(OUT, name + '.film'), L.join('\n') + '\n');
  return {name, stats: run.stats};
}

function offline(s) {
  const pct = (a, b) => (b ? Math.round(1000 * a / b) / 10 : 0) + '%';
  return pct(s.clipFrames, s.ticks) + ' of ' + s.ticks + ' ticks with a part in a block, deepest ' + (Math.round(s.deepest * 100) / 100)
    + ', sharpest body bend ' + Math.round(s.bendMax) + ' degrees.';
}

function main() {
  const body = SR.bodyFromGeo(JSON.parse(fs.readFileSync(GEO, 'utf8')));
  fs.mkdirSync(OUT, {recursive: true});
  fs.readdirSync(OUT).filter(f => f.endsWith('.film')).forEach(f => fs.unlinkSync(path.join(OUT, f)));
  GROUNDS.forEach(g => {
    const done = film(g, body);
    console.log(done.name + ': offline ' + offline(done.stats));
  });
}

main();
