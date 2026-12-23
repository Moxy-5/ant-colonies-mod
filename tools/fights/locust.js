// The driver ants and the savanna locust: what holds still is missed (python tools/moving_house.py locust). The words of a shot are in tools/moving_house_story.js.
'use strict';
STORY.film('locust', ({ near, still, beside, raid, load }) => {
  // what the marchers in the background have: the last moment of locust_sail and locust_leg (so every shot with `bits` names those two)
  Object.assign(typeof PIECES === 'undefined' ? require('../march_play.js').PIECES : PIECES, { locust_fan_l: [.039, .001, .121, -89.3, 'locust_sail.locust_fan_l'], locust_hind_r: [.006, -.012, .022, -23.3, 'locust_leg.locust_hind_r'] });
  const nth = { small: 0, medium: 0 };   // (a locust has two of each: not one behind the other)
  const all = b => b.kind === 'small' ? { kind: 'locust_fan_l', size: 1, front: .06, light: true } : { kind: 'locust_hind_r', size: 1, front: .12 }, piece = b => nth[b.kind]++ % (b.kind === 'small' ? 3 : 2) ? null : all(b);
  const bits = { ...load, piece }, sits = { name: 'locust_still', x: 3.1, d: -.40, at: 24, keep: [-.62, .62, -.80, -.20], clear: 12 };
  /** Everybody near the place turns the head to it at once, and stands for a breath. where: x of the world, or the one it happens to. */
  const startle = (scene, at, where, far = 1.7, hold = .5) => (P, t) => {
    const t0 = P.when[scene]; if (t0 === undefined) return; const s = typeof where === 'number' ? P.sOf(where) : P.now(P.scenes[0].who[where], t).s;
    if (!P.jumped && t >= t0 + at) { P.jumped = true; for (const a of P.M.walking()) if (a.state === 'walk' && !a.playing && Math.abs(a.s - s) < far) { a.gesture = { clip: a.d > 0 ? 'flinch_r' : 'flinch_l', t0: t + .05 * a.r, seconds: .5 }; a.stun = t + hold + .3 * a.r; a.was = a.mood; a.mood = .02; } }
    for (const a of P.M.walking()) if (a.stun && t > a.stun) { a.mood = a.was; a.stun = 0; }
  };
  return [
    { name: 'still', seconds: 4.55, light: [.14, .17], fill: 1.25, moments: ['locust_still'], house: { ...raid, thick: .26, now: [sits] }, warm: .02, start: P => P.when.locust_still, cam: near(3.1, -.40, [.10, .34, .60], [.0, .06, .0], 36, [.20, .26, .50], [.05, .07, .0], 4.4) },
    { name: 'kick', seconds: 3.75, light: [.17, .19], fill: 1.25, moments: ['locust_still'], house: { ...raid, thick: .26, now: [sits] }, warm: 4.18, start: P => P.when.locust_still, cam: near(3.1, -.40, [-.16, .25, .80], [-.03, .08, .06], 39, [-.12, .28, 1.02], [-.07, .09, .12], 2.2) },
    { name: 'lands', seconds: 5.9, light: [.19, .24], fill: 1.25, moments: ['locust_lands'], house: { ...raid, now: [{ name: 'locust_lands', x: 2.0, d: 0, at: 24, keep: [.48, 1.66, -.36, .36], clear: 12 }] }, warm: .02, each: startle('locust_lands', .86, 3.1), start: P => P.when.locust_lands, cam: near(3.1, 0, [-.06, .56, .74], [-.06, .06, .0], 40, [-.04, .42, .58], [-.03, .04, .02], 3) },
    { name: 'cut', seconds: 6.3, mirror: true,         // (turned round: so its head is where it was in `lands`, and nobody has to look for it)
      light: [.25, .29], fill: 1.25, moments: ['locust_cut'], house: { ...load, bits: 0, now: [{ name: 'locust_cut', x: 3.1, d: -.12, at: 24, keep: [-.72, .60, -.62, .52], clear: 12 }] }, warm: .05, start: P => P.when.locust_cut, cam: near(3.1, -.12, [.02, .50, .56], [.0, .02, -.02], 42, [-.06, .46, .80], [-.02, .03, .14], 4.6) },
    { name: 'sail', seconds: 5.6, light: [.29, .32], fill: 1.2, moments: ['locust_sail', 'locust_leg'], house: { ...bits, bits: .15, small: [0, 1e9], now: [{ name: 'locust_sail', x: 2.7, d: -.15, at: 26, keep: [-.45, .85, -.36, .10], clear: 6 }] }, warm: .3, start: P => P.when.locust_sail, cam: beside(P => P.scenes[0].who.small, [-.36, .17, .40], [-.05, .08, .0], 38) },
    { name: 'parade', seconds: 3.4, light: [.35, .37], fill: 1.7, moments: ['locust_sail~', 'locust_leg~', 'locust_sail', 'locust_leg'], house: { ...bits, piece: all, bits: .34, half: .55, now: [{ name: 'locust_sail~', x: 2.75, d: -.14, at: 26, loop: true }, { name: 'locust_leg~', x: 3.35, d: .12, at: 26, loop: true }] }, start: P => P.M.t > 31.5, warm: .3, cam: still([1.12, .20, .66], [1.62, .05, .06], 44, [.94, .26, .76], [1.30, .05, .02], 3.4) },
    { name: 'leg', seconds: 6.5, light: [.38, .42], fill: 1.25, moments: ['locust_leg', 'locust_sail'], house: { ...bits, bits: .2, small: [0, 1e9], now: [{ name: 'locust_leg', x: 2.9, d: -.12, at: 28, keep: [-.50, .85, -.32, .42], clear: 9 }] }, warm: .4, each: startle('locust_leg', 1.74, 'crook', 1.6, 2.3), start: P => P.when.locust_leg, cam: beside(P => P.scenes[0].who.crook, [-.10, .17, .50], [.08, .04, .0], 37) },
  ];
});
