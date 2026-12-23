// The film "The one they cannot beat": driver ants and a rhinoceros beetle. The scenes are rhino_*.py; here is when the column flows round them, and the camera.
// python tools/moving_house.py fight_rhino_beetle [OUT.mp4] [shot,shot]
'use strict';
STORY.add('fight_rhino_beetle', ({ raid, near }) => {
  // the beetle sits at x 3.1 in the middle of the way; everything below is in the scenes' own units (stage: x to the camera, y up, z up the stream), U to a block
  const X = 3.1, U = 57.29, world = p => [-p[2] / U, p[1] / U, -p[0] / U];
  const cam = (from, to, fov, from2, to2, T) => near(X, 0, world(from), world(to), fov, from2 && world(from2), to2 && world(to2), T);
  /** the camera goes from one place to the next: [second, from, to] */
  const ride = (fov, ...K) => (t, P) => { let i = 0; while (i < K.length - 2 && t > K[i + 1][0]) i++; const [a, b] = [K[i], K[i + 1]], u = Math.min(1, Math.max(0, (t - a[0]) / (b[0] - a[0]))), k = u * u * (3 - 2 * u), m = j => a[j].map((v, n) => v + (b[j][n] - v) * k); return near(X, 0, world(m(1)), world(m(2)), fov)(t, P); };
  /** scene: its name; first: where its first actor is at its beginning; free: the ground the others keep off [z from, z to, x from, x to] */
  const shot = (name, scene, skip, seconds, light, free, eye, o = {}) => {
    const [x0, z0] = o.first || [0, 0], keep = [(z0 - free[1]) / U, (z0 - free[0]) / U, free[2] / U, free[3] / U];
    return { name, seconds, light, fill: 1.15, moments: [scene], warm: skip, start: P => P.when[scene], cam: eye,
      house: { ...raid, thick: .17, small: [0, 1e9], ...o.house, now: [{ name: scene, x: X, ds: -z0 / U, d: x0 / U, at: 24, keep, clear: 12, ...o.now }] } };
  };
  return [
    shot('sits', 'rhino_sits', .7, 6.6, [.14, .16], [-46, 22, -23, 46], cam([46, 20.6, 1], [0, 3.4, -4.6], 38, [38, 17, 6], [0, 2.9, 1.7], 4.2), { first: [-10.7, -13.6] }),
    shot('slip', 'rhino_slip', .15, 2.95, [.16, .165], [-30, 30, -18, 46], cam([17, 11, 36], [4, 4.6, 5], 34, [15, 10, 33], [4, 4.6, 5], 3)),
    shot('slides', 'rhino_slip', 3.2, 5.3, [.165, .17], [-30, 30, -18, 46], cam([29, 11, -17], [-1, 5.4, -4], 30, [27, 8, -21], [-2, 3.4, -10], 4)),
    shot('pull', 'rhino_pull', .2, 6.1, [.18, .185], [-34, 30, -26, 46], cam([36, 24, 8], [0, 2.6, -1], 40, [38, 17, 3], [0, 2.6, 0], 5)),
    shot('leave', 'rhino_leave', .3, 5.4, [.185, .19], [-20, 22, -12, 24], cam([44, 19, -4], [3, 2.6, -1], 42, [38, 13, -14], [2, 2.6, -4], 5)),
    shot('wakes', 'rhino_wakes', .5, 7.2, [.20, .21], [-34, 40, -14, 46], cam([35, 10, 14], [0, 4, 2], 38, [33, 9, 2], [0, 4.2, 0], 6), { house: { thick: .09 } }),
    shot('stubborn', 'rhino_stubborn', 1.3, 6.2, [.21, .22], [-60, 50, -16, 60], ride(33, [0, [34, 8.5, -25], [1, 4.4, -19]], [1.6, [29, 7, -20], [1, 3.4, -14.5]], [4.3, [27, 6.4, -20], [1, 3.2, -14.5]], [6.2, [28, 6.8, -10], [1, 3.4, -5]]), { first: [-1.3, -19.85] }),
  ];
});
