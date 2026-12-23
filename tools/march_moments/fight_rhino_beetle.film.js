// The film "The one they cannot beat": driver ants and a rhinoceros beetle. The scenes are rhino_*.py; here is when the column flows round them, and the camera.
// python tools/moving_house.py fight_rhino_beetle [OUT.mp4] [shot,shot]
'use strict';
STORY.add('fight_rhino_beetle', ({ raid, near }) => {
  // the beetle sits at x 3.1 in the middle of the way; the scenes' first actor (it) begins elsewhere, so ds and d are where it begins
  const X = 3.1, U = 57.29, thick = { ...raid, thick: .17 }, at = (name, x0, z0, keep, more) => ({ name, x: X, ds: -z0 / U, d: x0 / U, at: 24, keep: keep.map((v, i) => i < 2 ? v + z0 / U : v), clear: 12, ...more });
  const shot = (name, seconds, light, scene, cam, o = {}) => ({ name, seconds, light, fill: 1.15, moments: [scene.name], house: { ...thick, small: [0, 1e9], ...o.house, now: [scene] }, warm: o.warm ?? .05, start: P => P.when[scene.name], cam });
  return [
    shot('sits', 7.9, [.14, .16], at('rhino_sits', -10.7, -13.6, [-.62, .56, -.40, .80]), near(X, 0, [-.02, .36, -.80], [.08, .06, .0], 38, [-.10, .30, -.66], [-.03, .05, .0], 4.2)),
  ];
});
