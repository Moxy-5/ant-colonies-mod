// The test grounds for the snake rail (docs/plans/python-rail.md, 2026-12-02): every way an incline, a cave or a bank
// can be built in blocks that we could think of, each with the way the snake goes over it, and makers of random ground
// (hills, rough ground of pits and bumps, terraces with cliffs, caves, winding tunnels, river banks) with a route found
// over them the way a mob finds one. Used by the page and by the stress test (node tools/snake_rail_stress.js).
(function (root) {
  'use strict';
  const SR = typeof module !== 'undefined' && module.exports ? require('./snake_rail.js') : root.SnakeRail;
  const World = SR.World;
  const S = {};
  const DEEP = -12;

  function rng(seed) {
    let a = seed >>> 0;
    return function () {
      a |= 0; a = a + 0x6D2B79F5 | 0;
      let t = Math.imul(a ^ a >>> 15, 1 | a);
      t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t;
      return ((t ^ t >>> 14) >>> 0) / 4294967296;
    };
  }
  S.rng = rng;

  /** A field of ground: each column solid up to h(ix, iz). */
  function field(w, d, h) {
    const world = new World();
    for (let ix = 0; ix < w; ix++) {
      for (let iz = 0; iz < d; iz++) world.fill(ix, iz, DEEP, h(ix, iz));
    }
    return world;
  }

  const run = (k, h) => new Array(k).fill(h);

  // ---------------------------------------------------------------------------------------------- side profiles
  // heights along the way (a block each); the snake crosses them straight, slanted (1 across in 2) and corner to corner
  const PROFILES = {
    step_up: {title: 'Up one block', h: [...run(7, 0), ...run(9, 1)]},
    step_down: {title: 'Down one block', h: [...run(7, 1), ...run(9, 0)]},
    stairs_up: {title: 'Stairs up (1 up every block)', h: [...run(6, 0), 1, 2, 3, 4, 5, ...run(9, 6)]},
    stairs_down: {title: 'Stairs down (1 down every block)', h: [...run(6, 6), 5, 4, 3, 2, 1, ...run(9, 0)]},
    stairs_wide: {title: 'Gentle stairs (1 up every 2 blocks)', h: [...run(6, 0), 1, 1, 2, 2, 3, 3, ...run(9, 4)]},
    stairs_mixed: {title: 'Uneven stairs (treads of 1, 2 and 3)', h: [...run(6, 0), 1, 2, 2, 3, 3, 3, 4, 5, 5, ...run(9, 6)]},
    slab_stairs: {title: 'Half-block stairs (slabs)', h: [...run(6, 0), 0.5, 1, 1.5, 2, 2.5, 3, ...run(9, 3)]},
    slab_step: {title: 'A half block up and down', h: [...run(6, 0), ...run(3, 0.5), ...run(8, 0)]},
    gap1: {title: 'A 1-block gap', h: [...run(7, 1), 0, ...run(9, 1)]},
    gap1_half: {title: 'A 1-block gap half a block deep', h: [...run(7, 1), 0.5, ...run(9, 1)]},
    gap2: {title: 'A 2-block gap', h: [...run(7, 1), 0, 0, ...run(9, 1)]},
    gap3: {title: 'A 3-block gap (a ditch)', h: [...run(7, 1), 0, 0, 0, ...run(9, 1)]},
    gaps_row: {title: 'Gaps in a row (block, gap, block, gap)', h: [...run(7, 1), 0, 1, 0, 1, 0, 1, 0, ...run(9, 1)]},
    bump1: {title: 'One block in the way', h: [...run(7, 0), 1, ...run(9, 0)]},
    bump2: {title: 'A 2-block bump', h: [...run(7, 0), 1, 1, ...run(9, 0)]},
    bumps_row: {title: 'Bumps in a row (up, down, up, down)', h: [...run(7, 0), 1, 0, 1, 0, 1, 0, 1, ...run(9, 0)]},
    saw: {title: 'Saw teeth (up 2, down 2, again)', h: [...run(7, 0), 1, 2, 1, 0, 1, 2, 1, 0, 1, 2, 1, ...run(9, 0)]},
    updown: {title: 'Up and down with no rhythm', h: [...run(7, 0), 1, 0, 0, 1, 1, 0, -1, 0, 1, 2, 1, 1, 0, -1, -1, ...run(9, 0)]},
    ridge: {title: 'Over a ridge', h: [...run(7, 0), 1, 2, 3, 2, 1, ...run(9, 0)]},
    valley: {title: 'Through a valley', h: [...run(7, 3), 2, 1, 0, 1, 2, ...run(9, 3)]},
    step_gap_step: {title: 'A step, a gap, a step', h: [...run(7, 0), 1, 1, 0, 1, 2, 2, 1, 2, ...run(9, 2)]},
    cliff2: {title: 'Down a 2-block drop', h: [...run(7, 2), ...run(11, 0)]},
    cliff3: {title: 'Down a 3-block drop', h: [...run(7, 3), ...run(12, 0)]},
    drop_steps: {title: 'Big steps down (2, then 2)', h: [...run(7, 4), 2, 2, 2, ...run(10, 0)]},
    pit_wide: {title: 'Into a wide pit and out', h: [...run(7, 1), 0, 0, 0, 0, 0, ...run(9, 1)]},
    course: {title: 'The whole course in one go', h: [...run(7, 0), 1, 1, 0, 1, 0, 1, 2, 3, 4, 4, 4, 3, 4, 4, 3, 2, 2, 0, 0, 0, 1, 0, 1, 0, 0, -1, -1, 0, ...run(9, 0)]},
  };

  const ANGLES = {straight: 0, slanted: 0.5, diagonal: 1};

  function profileScene(key, angle) {
    const p = PROFILES[key], h = p.h, len = h.length, t = ANGLES[angle];
    const depth = Math.ceil(9 + (len - 3) * t);
    const world = field(len, depth, ix => h[ix]);
    const route = [{x: 1.5, z: 4.5}, {x: len - 1.5, z: 4.5 + (len - 3) * t}];
    return {world, route};
  }

  // --------------------------------------------------------------------------------------------- built by hand
  // a solid block of stone to carve tunnels through
  function solid(w, d, top) {
    return field(w, d, () => top);
  }

  /** Carves a walkway: for each cell [ix, iz, floor, room] the air from floor up `room` blocks. */
  function carve(world, cells) {
    cells.forEach(c => world.carve(c[0], c[1], c[2], c[2] + c[3]));
  }

  const centre = c => ({x: c[0] + 0.5, z: c[1] + 0.5});

  /**
   * A tunnel one block wide along a list of cells [ix, iz, floor]: its ceiling `room` over its floor, and where the
   * floor steps, room enough on the lower side for the head to go up or come down.
   */
  function tunnel(world, cells, room) {
    cells.forEach((c, i) => {
      let top = c[2] + room;
      [cells[i - 1], cells[i + 1]].forEach(o => { if (o && o[2] > c[2]) top = Math.max(top, o[2] + room); });
      world.carve(c[0], c[1], c[2], top);
    });
    return cells.map(centre);
  }

  const BUILT = {
    tunnel_low: {
      title: 'A tunnel 1 wide and 1 high', group: 'Caves',
      build() {
        const world = solid(22, 9, 4);
        for (let ix = 0; ix < 5; ix++) for (let iz = 0; iz < 9; iz++) world.carve(ix, iz, 1, 9);
        for (let ix = 17; ix < 22; ix++) for (let iz = 0; iz < 9; iz++) world.carve(ix, iz, 1, 9);
        const cells = [];
        for (let ix = 5; ix < 17; ix++) cells.push([ix, 4, 1]);
        tunnel(world, cells, 1);
        return {world, route: [{x: 1.5, z: 4.5}, {x: 20.5, z: 4.5}], startY: 1};
      },
    },
    tunnel_steps: {
      title: 'A low tunnel that steps up and down', group: 'Caves',
      build() {
        const world = solid(26, 9, 8);
        for (let ix = 0; ix < 4; ix++) for (let iz = 0; iz < 9; iz++) world.carve(ix, iz, 1, 12);
        for (let ix = 22; ix < 26; ix++) for (let iz = 0; iz < 9; iz++) world.carve(ix, iz, 2, 12);
        const fl = [1, 1, 2, 2, 3, 3, 3, 2, 3, 4, 4, 3, 2, 2, 1, 1, 2, 2];
        const cells = fl.map((f, i) => [4 + i, 4, f]);
        tunnel(world, cells, 1);
        return {world, route: [{x: 1.5, z: 4.5}, {x: 24.5, z: 4.5}], startY: 1};
      },
    },
    tunnel_winding: {
      title: 'A winding tunnel 1 wide', group: 'Caves',
      build() {
        const world = solid(20, 16, 4);
        const cells = [];
        let x = 0, z = 3;
        const go = (dx, dz, k) => { for (let i = 0; i < k; i++) { cells.push([x, z, 1]); x += dx; z += dz; } };
        go(1, 0, 6); go(0, 1, 4); go(1, 0, 3); go(0, 1, 3); go(-1, 0, 4); go(0, 1, 4); go(1, 0, 10); go(0, -1, 5); go(1, 0, 5);
        cells.push([x, z, 1]);
        const route = tunnel(world, cells, 1);
        return {world, route, startY: 1};
      },
    },
    tunnel_winding_steps: {
      title: 'A winding tunnel that climbs', group: 'Caves',
      build() {
        const world = solid(20, 16, 10);
        const cells = [];
        let x = 0, z = 3, f = 1;
        const go = (dx, dz, k, rise) => { for (let i = 0; i < k; i++) { cells.push([x, z, f]); x += dx; z += dz; if (rise && i % 2 === 1) f += rise; } };
        go(1, 0, 6, 1); go(0, 1, 4, 0); go(1, 0, 3, 1); go(0, 1, 4, -1); go(-1, 0, 4, 0); go(0, 1, 4, 1); go(1, 0, 10, -1); go(0, -1, 5, 0); go(1, 0, 5, 0);
        cells.push([x, z, f]);
        const route = tunnel(world, cells, 1);
        return {world, route, startY: 1};
      },
    },
    cave_low: {
      title: 'A low cave with an uneven floor and roof', group: 'Caves',
      build() {
        const world = solid(26, 11, 9);
        const fl = [2, 2, 2, 3, 3, 2, 1, 1, 2, 3, 4, 4, 3, 3, 2, 2, 3, 2, 1, 1, 2, 2, 2, 2, 2, 2];
        const roof = [3, 2, 1, 1, 2, 2, 2, 1, 2, 1, 1, 2, 2, 1, 1, 2, 1, 2, 2, 1, 1, 2, 3, 3, 3, 3];
        for (let ix = 0; ix < 26; ix++) {
          let top = fl[ix] + roof[ix];
          [fl[ix - 1], fl[ix + 1]].forEach(o => { if (o !== undefined && o > fl[ix]) top = Math.max(top, o + 1); });
          for (let iz = 2; iz < 9; iz++) world.carve(ix, iz, fl[ix], top);
        }
        return {world, route: [{x: 1.5, z: 5.5}, {x: 9.5, z: 4.0}, {x: 16.5, z: 7.0}, {x: 24.5, z: 5.5}], startY: 2};
      },
    },
    cave_mouth: {
      title: 'Down into a hole under a lip, and out', group: 'Caves',
      build() {
        const world = field(24, 9, ix => 2);
        for (let ix = 8; ix < 16; ix++) for (let iz = 0; iz < 9; iz++) { world.carve(ix, iz, 1, 2); }
        for (let ix = 9; ix < 15; ix++) for (let iz = 0; iz < 9; iz++) { world.fill(ix, iz, 2, 4); }
        return {world, route: [{x: 1.5, z: 4.5}, {x: 22.5, z: 4.5}], startY: 2};
      },
    },
    overhang: {
      title: 'Under an overhang, then up beside it', group: 'Caves',
      build() {
        const world = field(22, 12, (ix, iz) => (ix >= 12 ? 1 : 0));
        for (let ix = 5; ix < 11; ix++) for (let iz = 0; iz < 12; iz++) world.fill(ix, iz, 1, 3);
        return {world, route: [{x: 1.5, z: 3.5}, {x: 8.5, z: 6.0}, {x: 14.5, z: 8.5}, {x: 20.5, z: 5.5}], startY: 0};
      },
    },
    stairs_turn: {
      title: 'Stairs with a turn', group: 'Inclines with turns',
      build() {
        const world = field(20, 20, (ix, iz) => {
          if (ix < 5) return 0;
          if (ix < 10) return ix - 4;
          if (iz < 6) return 5;
          if (iz < 11) return 5 + (iz - 5);
          return 10;
        });
        return {world, route: [{x: 1.5, z: 2.5}, {x: 12.5, z: 2.5}, {x: 13.5, z: 17.5}]};
      },
    },
    spiral: {
      title: 'A spiral stair round a pillar (1 wide, a drop outside)', group: 'Inclines with turns',
      build() {
        const world = field(13, 13, () => 0);
        const ring = [[4, 4], [5, 4], [6, 4], [7, 4], [8, 4], [8, 5], [8, 6], [8, 7], [8, 8], [7, 8], [6, 8], [5, 8], [4, 8], [4, 7], [4, 6], [4, 5]];
        const route = [{x: 1.5, z: 4.5}];
        for (let i = 0; i < 26; i++) {
          const c = ring[i % 16], h = 1 + i;
          world.fill(c[0], c[1], i < 16 ? DEEP : h - 1, h);      // the second turn's steps float over the first's
          route.push({x: c[0] + 0.5, z: c[1] + 0.5});
        }
        for (let ix = 5; ix <= 7; ix++) for (let iz = 5; iz <= 7; iz++) world.fill(ix, iz, DEEP, 32);
        return {world, route, startY: 0};
      },
    },
    hillside_uturn: {
      title: 'Up a hillside, a U-turn, and back down', group: 'Inclines with turns',
      build() {
        const world = field(22, 16, ix => Math.max(0, Math.min(7, ix - 5)));
        return {world, route: [{x: 1.5, z: 3.5}, {x: 12.0, z: 5.0}, {x: 15.5, z: 8.0}, {x: 12.0, z: 11.0}, {x: 1.5, z: 12.5}]};
      },
    },
    contour: {
      title: 'Along a hillside (higher on one side, lower on the other)', group: 'Inclines with turns',
      build() {
        const world = field(24, 12, (ix, iz) => Math.max(0, 8 - iz));
        return {world, route: [{x: 1.5, z: 4.5}, {x: 12.5, z: 4.5}, {x: 16.5, z: 6.5}, {x: 22.5, z: 6.5}]};
      },
    },
    corner_graze: {
      title: 'Slanting past the corners of blocks', group: 'Inclines with turns',
      build() {
        const blocks = {'6,4': 1, '9,6': 1, '12,7': 2, '15,9': 1, '10,3': 1, '17,11': 3, '13,10': 1, '7,7': 1};
        const world = field(24, 16, (ix, iz) => blocks[ix + ',' + iz] || 0);
        // (a route as Minecraft would find one, block to block: a straight line here ran through the blocks' corners,
        // where no real route goes)
        return astar(world, [1, 2], [22, 13]);
      },
    },
    ledge: {
      title: 'A ledge 1 wide on a cliff, with a step', group: 'Inclines with turns',
      build() {
        const world = field(24, 9, (ix, iz) => {
          if (iz < 4) return 8;
          if (iz > 4) return 0;
          return ix < 11 ? 3 : ix < 17 ? 4 : 3;
        });
        for (let iz = 4; iz < 9; iz++) { for (let ix = 0; ix < 3; ix++) world.fill(ix, iz, DEEP, 3); for (let ix = 21; ix < 24; ix++) world.fill(ix, iz, DEEP, 3); }
        return {world, route: [{x: 1.5, z: 6.5}, {x: 1.5, z: 4.5}, {x: 22.5, z: 4.5}, {x: 22.5, z: 6.5}]};
      },
    },
    bridge: {
      title: 'A bridge 1 wide over a pit', group: 'Inclines with turns',
      build() {
        const world = field(22, 9, (ix, iz) => (ix < 5 || ix > 16 || iz === 4 ? 2 : -3));
        return {world, route: [{x: 1.5, z: 2.5}, {x: 5.5, z: 4.5}, {x: 16.5, z: 4.5}, {x: 20.5, z: 6.5}]};
      },
    },
    doorway: {
      title: 'Through a gap in a wall, at a slant', group: 'Inclines with turns',
      build() {
        const world = field(20, 14, (ix, iz) => (ix === 10 && iz !== 7 ? 3 : 0));
        return {world, route: [{x: 1.5, z: 2.5}, {x: 10.5, z: 7.5}, {x: 18.5, z: 12.5}]};
      },
    },
    pillars: {
      title: 'Weaving between pillars', group: 'Inclines with turns',
      build() {
        const r = rng(7);
        const world = field(22, 14, (ix, iz) => (ix > 4 && ix < 18 && (ix + iz) % 3 === 0 && r() < 0.55 ? 4 : 0));
        return astar(world, [2, 7], [20, 6]);
      },
    },
    bank: {
      title: 'Into a river and out', group: 'Water',
      build() {
        const world = field(26, 9, ix => (ix < 7 || ix > 17 ? 1 : ix < 9 || ix > 15 ? 0 : -1));
        for (let ix = 7; ix <= 17; ix++) for (let iz = 0; iz < 9; iz++) world.setWater(ix, iz, 0.875);
        return {world, route: [{x: 1.5, z: 4.5}, {x: 24.5, z: 4.5}], startY: 1};
      },
    },
    bank_steep: {
      title: 'A river with a stepped bank and a sand bar', group: 'Water',
      build() {
        const hs = [2, 2, 2, 2, 2, 2, 1, 0, -1, -2, -2, -1, 0, 0.5, 0, -1, -2, -1, 0, 1, 1, 2, 2, 2, 2, 2];
        const world = field(26, 12, ix => hs[ix]);
        for (let ix = 7; ix <= 18; ix++) for (let iz = 0; iz < 12; iz++) { if (hs[ix] < 0.875) world.setWater(ix, iz, 0.875); }
        return {world, route: [{x: 1.5, z: 3.5}, {x: 24.5, z: 8.5}], startY: 2};
      },
    },
  };

  // ------------------------------------------------------------------------------------------ a mob's route
  /**
   * A route over the blocks from one column to another, as a mob finds one: a step up of a block, a drop of 3 at
   * most, room for its head, corners cut only over level ground. {world, route, startY}, or null when there is none.
   */
  function astar(world, from, to, startY) {
    const g0 = world.ground(from[0] + 0.5, from[1] + 0.5, startY === undefined ? 200 : startY);
    if (!isFinite(g0)) return null;
    const key = (x, z, y) => x + ',' + z + ',' + y;
    const open = [{x: from[0], z: from[1], y: g0, g: 0, f: 0, prev: null}];
    const seen = new Map();
    seen.set(key(from[0], from[1], g0), 0);
    const stand = (x, z, yFrom) => {
      const g = world.ground(x + 0.5, z + 0.5, yFrom);
      if (!isFinite(g) || g - yFrom > 1.001 || yFrom - g > 3.001) return NaN;
      if (world.ceiling(x + 0.5, z + 0.5, g) - g < 1) return NaN;
      return g;
    };
    let found = null, guard = 0;
    while (open.length && guard++ < 20000) {
      let bi = 0;
      for (let i = 1; i < open.length; i++) if (open[i].f < open[bi].f) bi = i;
      const cur = open.splice(bi, 1)[0];
      if (cur.x === to[0] && cur.z === to[1]) { found = cur; break; }
      for (let dx = -1; dx <= 1; dx++) {
        for (let dz = -1; dz <= 1; dz++) {
          if (!dx && !dz) continue;
          const nx = cur.x + dx, nz = cur.z + dz;
          const y = stand(nx, nz, cur.y);
          if (isNaN(y)) continue;
          if (dx && dz) {
            if (y !== cur.y || stand(cur.x + dx, cur.z, cur.y) !== cur.y || stand(cur.x, cur.z + dz, cur.y) !== cur.y) continue;
          } else {
            if (y > cur.y && world.ceiling(cur.x + 0.5, cur.z + 0.5, cur.y) < y + 0.5) continue;
            if (y < cur.y && world.ceiling(nx + 0.5, nz + 0.5, y) < cur.y + 0.5) continue;
          }
          const g = cur.g + Math.hypot(dx, dz) + Math.abs(y - cur.y) * 0.5;
          const k = key(nx, nz, y);
          if (seen.has(k) && seen.get(k) <= g) continue;
          seen.set(k, g);
          open.push({x: nx, z: nz, y, g, f: g + Math.hypot(to[0] - nx, to[1] - nz), prev: cur});
        }
      }
    }
    if (!found) return null;
    const route = [];
    for (let c = found; c; c = c.prev) route.unshift({x: c.x + 0.5, z: c.z + 0.5});
    if (route.length < 3) return null;
    return {world, route, startY: g0};
  }
  S.astar = astar;

  // ------------------------------------------------------------------------------------------- random ground
  function noise(r, w, d, cell) {
    const gw = Math.ceil(w / cell) + 2, gd = Math.ceil(d / cell) + 2, v = [];
    for (let i = 0; i < gw * gd; i++) v.push(r());
    const sm = t => t * t * (3 - 2 * t);
    return (x, z) => {
      const fx = x / cell, fz = z / cell, ix = Math.floor(fx), iz = Math.floor(fz), tx = sm(fx - ix), tz = sm(fz - iz);
      const a = v[ix + iz * gw], b = v[ix + 1 + iz * gw], c = v[ix + (iz + 1) * gw], e = v[ix + 1 + (iz + 1) * gw];
      return a + (b - a) * tx + (c - a + (a - b - c + e) * tx) * tz;
    };
  }

  function farApart(r, world, w, d, startY) {
    for (let tries = 0; tries < 40; tries++) {
      const a = [2 + Math.floor(r() * (w - 4)), 2 + Math.floor(r() * (d - 4))];
      const b = [2 + Math.floor(r() * (w - 4)), 2 + Math.floor(r() * (d - 4))];
      if (Math.hypot(a[0] - b[0], a[1] - b[1]) < Math.min(w, d) * 0.6) continue;
      const got = astar(world, a, b, startY);
      if (got && got.route.length > 12) return got;
    }
    return null;
  }

  const RANDOM = {
    hills: {
      title: 'Random hills',
      make(seed) {
        const r = rng(seed), w = 30, d = 30;
        const big = noise(r, w, d, 6 + r() * 6), small = noise(r, w, d, 2.5), amp = 2 + r() * 5, slabs = r() < 0.3;
        const world = field(w, d, (ix, iz) => {
          const h = big(ix, iz) * amp + small(ix, iz) * 1.5;
          return slabs ? Math.round(h * 2) / 2 : Math.round(h);
        });
        return farApart(r, world, w, d);
      },
    },
    rough: {
      title: 'Random rough ground (pits and bumps a block apart)',
      make(seed) {
        const r = rng(seed), w = 26, d = 26, p = 0.15 + r() * 0.3;
        const world = field(w, d, () => {
          const q = r();
          return q < p / 2 ? 1 : q < p ? -1 : q < p * 1.15 ? 2 : q < p * 1.3 ? -2 : 0;
        });
        return farApart(r, world, w, d);
      },
    },
    terraces: {
      title: 'Random terraces and cliffs',
      make(seed) {
        const r = rng(seed), w = 30, d = 30;
        const big = noise(r, w, d, 5 + r() * 4), rough = noise(r, w, d, 2);
        const world = field(w, d, (ix, iz) => Math.floor(big(ix, iz) * 4) * 2 + (rough(ix, iz) > 0.72 ? 1 : 0));
        return farApart(r, world, w, d);
      },
    },
    cave: {
      title: 'Random cave (low roof, pillars)',
      make(seed) {
        const r = rng(seed), w = 28, d = 28;
        const fl = noise(r, w, d, 3 + r() * 4), rf = noise(r, w, d, 2.5), amp = 1 + r() * 3;
        const floor = (ix, iz) => 2 + Math.round(fl(ix, iz) * amp);
        const world = field(w, d, () => 14);
        for (let ix = 1; ix < w - 1; ix++) {
          for (let iz = 1; iz < d - 1; iz++) {
            if (r() < 0.07) continue;                    // a pillar
            const f = floor(ix, iz);
            let top = f + 1 + (rf(ix, iz) > 0.45 ? 1 : 0) + (rf(ix, iz) > 0.8 ? 1 : 0);
            [[1, 0], [-1, 0], [0, 1], [0, -1]].forEach(o => { top = Math.max(top, floor(ix + o[0], iz + o[1]) + 1); });
            world.carve(ix, iz, f, top);
          }
        }
        return farApart(r, world, w, d, 3);
      },
    },
    tunnel: {
      title: 'Random winding tunnel (1 wide, low, with steps)',
      make(seed) {
        const r = rng(seed), w = 40, d = 40;
        const world = field(w, d, () => 16);
        const cells = [], used = new Set();
        let x = 4, z = 20, f = 6, dir = 0;
        const D = [[1, 0], [0, 1], [-1, 0], [0, -1]];
        for (let seg = 0; seg < 14 && cells.length < 70; seg++) {
          const k = 2 + Math.floor(r() * 5);
          for (let i = 0; i < k; i++) {
            const nx = x + D[dir][0], nz = z + D[dir][1];
            let clash = nx < 2 || nz < 2 || nx > w - 3 || nz > d - 3;
            for (let ax = -1; ax <= 1 && !clash; ax++) for (let az = -1; az <= 1; az++) {
              if (used.has((nx + ax) + ',' + (nz + az)) && !(Math.abs(nx + ax - x) + Math.abs(nz + az - z) <= 1)) clash = true;
            }
            if (clash) break;
            cells.push([x, z, f]); used.add(x + ',' + z);
            x = nx; z = nz;
            if (r() < 0.4) f = Math.max(2, Math.min(12, f + (r() < 0.5 ? 1 : -1)));
          }
          dir = (dir + (r() < 0.5 ? 1 : 3)) % 4;
        }
        if (cells.length < 14) return null;
        const route = tunnel(world, cells, r() < 0.5 ? 1 : 2);
        return {world, route, startY: cells[0][2]};
      },
    },
    river: {
      title: 'Random river banks',
      make(seed) {
        const r = rng(seed), w = 30, d = 22;
        const bed = noise(r, w, d, 4), bank = noise(r, w, d, 5);
        const world = field(w, d, (ix, iz) => {
          const t = Math.abs(ix - 15 - (bank(ix, iz) - 0.5) * 6);
          if (t > 6) return 1 + (bank(ix + 7, iz) > 0.7 ? 1 : 0);
          if (t > 5) return r() < 0.5 ? 1 : 0;
          return Math.round((bed(ix, iz) - 0.75) * 3);
        });
        for (let ix = 0; ix < w; ix++) for (let iz = 0; iz < d; iz++) {
          if (world.ground(ix + 0.5, iz + 0.5, 0.5) < 0.875) world.setWater(ix, iz, 0.875);
        }
        const a = [2, 3 + Math.floor(r() * (d - 6))], b = [w - 3, 3 + Math.floor(r() * (d - 6))];
        return astar(world, a, b);
      },
    },
  };

  // ---------------------------------------------------------------------------------------------------- the list
  /** Every named scene: {id, title, group}. */
  S.list = function () {
    const out = [];
    Object.keys(PROFILES).forEach(k => {
      Object.keys(ANGLES).forEach(a => out.push({id: k + ':' + a, title: PROFILES[k].title + (a === 'straight' ? '' : ', ' + a), group: a === 'straight' ? 'Inclines, straight on' : 'Inclines, crossed at a slant'}));
    });
    Object.keys(BUILT).forEach(k => out.push({id: k, title: BUILT[k].title, group: BUILT[k].group}));
    return out;
  };

  S.randomKinds = function () {
    return Object.keys(RANDOM).map(k => ({id: k, title: RANDOM[k].title}));
  };

  /** Builds a scene: a named one ('gap1:slanted', 'spiral') or a random one ('random:hills:42'); null when it has no route. */
  S.make = function (id) {
    const parts = id.split(':');
    let scene;
    if (parts[0] === 'random') {
      scene = RANDOM[parts[1]].make(parseInt(parts[2], 10));
      if (scene) scene.title = RANDOM[parts[1]].title + ' no. ' + parts[2];
    } else if (PROFILES[parts[0]]) {
      scene = profileScene(parts[0], parts[1] || 'straight');
      scene.title = PROFILES[parts[0]].title;
    } else if (BUILT[parts[0]]) {
      scene = BUILT[parts[0]].build();
      if (scene) scene.title = BUILT[parts[0]].title;
    }
    if (scene) scene.id = id;
    return scene || null;
  };

  if (typeof module !== 'undefined' && module.exports) module.exports = S; else root.SnakeScenes = S;
})(typeof window !== 'undefined' ? window : globalThis);
