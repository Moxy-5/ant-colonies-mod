// The driver ants and the savanna locust: what holds still is missed (python tools/moving_house.py locust). The words of a shot are in tools/moving_house_story.js.
'use strict';
STORY.film('locust', ({ near, still, beside, raid, load }) => {
  const kinds = { small: [['locust_leg_l', .05], ['locust_cover_r', .16]], medium: [['locust_hind_r', .12], ['locust_head', .05], ['locust_cover_l', .10], ['locust_belly', .08]] };
  const piece = (b, R) => { const L = kinds[b.kind], [kind, front] = L[Math.floor(R() * L.length)]; return { kind, size: 1, front }; };
  const bits = { ...load, piece }, sits = { name: 'locust_still', x: 3.1, d: -.40, at: 24, keep: [-.62, .62, -.80, -.20], clear: 12 };
  /** Everybody near the place turns the head to it at once, and stands for a breath. */
  const startle = (scene, at, x, far = 1.7, hold = .5) => (P, t) => {
    const t0 = P.when[scene]; if (t0 === undefined) return; const s = P.sOf(x), T = t0 + at;
    if (!P.jumped && t >= T) { P.jumped = true; for (const a of P.M.walking()) if (a.state === 'walk' && !a.playing && Math.abs(a.s - s) < far) { a.gesture = { clip: a.d > 0 ? 'flinch_r' : 'flinch_l', t0: t + .05 * a.r, seconds: .5 }; a.stun = t + hold + .3 * a.r; a.was = a.mood; a.mood = .02; } }
    for (const a of P.M.walking()) if (a.stun && t > a.stun) { a.mood = a.was; a.stun = 0; }
  };
  return [
    { name: 'still', seconds: 4.55, light: [.14, .17], fill: 1.25, moments: ['locust_still'], house: { ...raid, thick: .26, now: [sits] }, warm: .02, start: P => P.when.locust_still, cam: near(3.1, -.40, [.10, .34, .60], [.0, .06, .0], 36, [.20, .26, .50], [.05, .07, .0], 4.4) },
    { name: 'kick', seconds: 3.45, light: [.17, .19], fill: 1.25, moments: ['locust_still'], house: { ...raid, thick: .26, now: [sits] }, warm: 4.18, start: P => P.when.locust_still, cam: near(3.1, -.40, [-.26, .20, .56], [-.07, .06, .06], 38, [-.24, .22, .62], [-.10, .07, .06], 3) },
    { name: 'lands', seconds: 6.5, light: [.19, .24], fill: 1.25, moments: ['locust_lands'], house: { ...raid, now: [{ name: 'locust_lands', x: 3.1, d: 0, at: 24, keep: [-.62, .56, -.36, .36], clear: 12 }] }, warm: .02, each: startle('locust_lands', .86, 3.1), start: P => P.when.locust_lands, cam: near(3.1, 0, [-.06, .56, .74], [-.06, .06, .0], 40, [-.04, .42, .58], [-.03, .04, .02], 3) },
    { name: 'sail', seconds: 5.6, light: [.29, .32], fill: 1.2, moments: ['locust_sail'], house: { ...load, bits: .12, piece, small: [0, 1e9], now: [{ name: 'locust_sail', x: 2.7, d: -.15, at: 26, keep: [-.45, .85, -.36, .10], clear: 6 }] }, warm: .3, start: P => P.when.locust_sail, cam: beside(P => P.scenes[0].who.small, [-.10, .20, .50], [-.02, .07, .0], 38) },
  ];
});
