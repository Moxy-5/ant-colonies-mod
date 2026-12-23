// The film "The one they cannot beat": driver ants and a rhinoceros beetle. The scenes are rhino_*.py; here is when the column flows round them, and the camera.
// python tools/moving_house.py fight_rhino_beetle [OUT.mp4] [shot,shot]
'use strict';
STORY.add('fight_rhino_beetle', ({ raid, near }) => {
  // the beetle sits at x 3.1 in the middle of the way; everything below is in the scenes' own units (stage: x to the camera, y up, z up the stream), U to a block
  const X = 3.1, U = 57.29, HX = 8.1, world = p => [-p[2] / U, p[1] / U, -p[0] / U];
  const cam = (from, to, fov, from2, to2, T) => near(X, 0, world(from), world(to), fov, from2 && world(from2), to2 && world(to2), T);
  /** the camera goes from one place to the next: [second, from, to] */
  const ride = (fov, ...K) => (t, P) => { let i = 0; while (i < K.length - 2 && t > K[i + 1][0]) i++; const [a, b] = [K[i], K[i + 1]], u = Math.min(1, Math.max(0, (t - a[0]) / (b[0] - a[0]))), k = u * u * (3 - 2 * u), m = j => a[j].map((v, n) => v + (b[j][n] - v) * k); return near(X, 0, world(m(1)), world(m(2)), fov)(t, P); };
  /** scene: its name; first: where its first actor is at its beginning; free: the ground the others keep off [z from, z to, x from, x to] */
  const shot = (name, scene, skip, seconds, light, free, eye, o = {}) => {
    const [x0, z0] = o.first || [0, 0], keep = [(z0 - free[1]) / U, (z0 - free[0]) / U, free[2] / U, free[3] / U];
    return { name, seconds, light, fill: o.fill || 1.15, moments: [scene], warm: skip, start: P => P.when[scene], cam: eye,
      house: { ...raid, thick: .17, small: [0, 1e9], ...o.house, now: [{ name: scene, x: X, ds: -z0 / U, d: x0 / U, at: 24, keep, clear: 12, ...o.now }] } };
  };
  return [
    shot('sits', 'rhino_sits', .9, 5.4, [.14, .16], [-46, 22, -23, 46], cam([46, 20.6, 1], [0, 3.4, -4.6], 38, [38, 17, 6], [0, 2.9, 1.7], 4.2), { first: [-10.7, -13.6] }),
    shot('slip', 'rhino_slip', .15, 2.95, [.16, .165], [-30, 30, -18, 46], cam([25, 10, -27], [6.5, 4.6, -1], 34, [23, 9, -25], [7, 4.4, -1], 3)),
    shot('slides', 'rhino_slip', 3.25, 4.8, [.165, .17], [-30, 30, -18, 46], cam([29, 11, -18], [-1, 5.4, -5], 30, [21, 7, -21], [-3.2, 3.6, -12], 3)),
    shot('horn', 'rhino_horn', .75, 7.6, [.17, .175], [-30, 60, -20, 50], ride(34, [0, [HX + 40, 14, 9], [HX, 5.2, 11]], [3.9, [HX + 38, 13, 10], [HX, 5.2, 12]], [4.5, [HX + 42, 14, 12], [HX, 6.4, 15]], [5.6, [HX + 40, 13, 13], [HX, 5.6, 15]], [6.7, [HX + 30, 10, 11], [HX, 4.4, 15]])),
    shot('pull', 'rhino_pull', .15, 5.2, [.18, .185], [-34, 52, -26, 46], cam([37, 19, 9], [0, 2.8, 2.5], 40, [40, 14, 4], [0, 2.8, 3], 5)),
    shot('leave', 'rhino_leave', .3, 4.7, [.185, .19], [-20, 40, -14, 26], cam([50, 19, 3], [5, 2.4, 1], 40, [46, 14, -6], [5, 2.6, -3], 5)),
    shot('wakes', 'rhino_wakes', .7, 6.8, [.20, .21], [-34, 40, -14, 46], cam([35, 10, 14], [0, 4, 2], 38, [33, 9, 2], [0, 4.2, 0], 6), { house: { thick: .09 } }),
    shot('stubborn', 'rhino_stubborn', 1.3, 7.5, [.21, .22], [-60, 70, -16, 60], ride(29, [0, [34, 8.5, -25], [1, 4.4, -19.5]], [1.5, [28, 6.6, -19], [1.4, 3.0, -15.4]], [4.4, [26, 6.2, -18.5], [1.2, 3.0, -14.8]], [5.4, [31, 7, -12], [1.4, 3.6, -9]], [7.5, [38, 9, 4], [1.6, 3.8, 11.5]]), { first: [-1.3, -19.85], fill: 1.45 }),
  ];
});
