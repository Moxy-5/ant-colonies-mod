// The shots of the fight with the armored ground cricket (python tools/moving_house.py armored_cricket; docs/plans/driver-ants-fights/armored-cricket.md).
// The scenes are tools/march_moments/armored_fight.py, armored_cut.py and armored_home.py; several shots look at one scene, each from its own second on (warm).
'use strict';
STORY.film('armored_cricket', ({ near, beside, still, raid, load, ramp, ease, lerp3 }) => {
  const X = 3.1, FIGHT = 'armored_fight', CUT = 'armored_cut', HOME = 'armored_home';
  // Nobody walks between the camera and the cricket: the stream goes by behind it.
  const stand = () => ({ ...raid, now: [{ name: FIGHT, x: X, d: 0, at: 24, keep: [-.62, .56, -.80, .30], clear: 12 }] });          // (a new one for every shot: the march ticks it off)
  // The raid goes home, and many have a piece of it: a medium one a hind leg, a small one a small leg (how they have them is in armored_home.py).
  if (typeof PIECES !== 'undefined') Object.assign(PIECES, { armored_hind_l: [.145, -.022, .036, -73, HOME + '.armored_hind_l'], armored_leg: [.083, -.011, .020, -70, HOME + '.armored_leg'] });
  const march = () => ({ ...load, bits: .30, piece: b => b.kind === 'small' ? { kind: 'armored_leg', front: .05, light: true } : { kind: 'armored_hind_l', front: .12 }, small: [0, 1e9],
    now: [{ name: HOME, x: 2.75, d: -.02, at: 26, keep: [-.55, 2.1, -.24, .80], clear: 12 }] });
  // At the end: first both of them, then, when the drop has come down, nearer and nearer to the one who has it.
  const both = beside(P => P.scenes[0].who.wiper, [-.15, .14, .37], [-.085, .035, 0], 35), one = beside(P => P.scenes[0].who.wiper, [-.15, .075, .20], [-.022, .024, 0], 33);
  // She trots off in the end: the camera stays where it is and looks after her.
  let held = null;
  const closer = (t, P, T) => { if (t > 5.95 && held) return { ...held, to: one(t, P, T).to }; const a = both(t, P, T), b = one(t, P, T), k = ease(ramp(0, 1, (t - 1.9) / 2.6)); return held = { from: lerp3(a.from, b.from, k), to: lerp3(a.to, b.to, k), fov: a.fov + (b.fov - a.fov) * k }; };
  /** A look at the fight: from second a on, `seconds` long; cam: off, look, fov, off2, look2 as near() takes them (blocks beside the cricket's place). */
  const look = (name, a, seconds, light, cam, o = {}) => ({ name, seconds, light, fill: 1.25, moments: [FIGHT], house: stand(), warm: a, start: P => P.when[FIGHT], cam: near(X, 0, ...cam, seconds), ...o });
  return [
    look('stands', .12, 5.1, [.16, .18], [[-.16, .44, .70], [-.09, .03, .02], 36, [-.10, .34, .60], [-.03, .03, .02]]),
    look('squirts', 5.22, 5.0, [.18, .20], [[.10, .20, .62], [-.02, .04, .04], 36, [.07, .28, .63], [-.045, .035, .10]]),
    look('soldier', 10.22, 4.2, [.20, .22], [[.30, .24, .42], [-.14, .06, -.02], 40, [.20, .46, .56], [.02, .03, -.02]]),
    look('climbs', 14.42, 3.68, [.22, .23], [[-.02, .20, .62], [.12, .08, .0], 34, [-.06, .20, .52], [.06, .09, .0]]),
    look('down', 18.1, 3.6, [.23, .25], [[-.30, .40, .60], [.02, .04, .04], 38, [-.21, .28, .49], [-.02, .035, .05]]),
    { name: 'lid', seconds: 6.5, light: [.26, .29], fill: 1.25, moments: [CUT], house: { ...raid, now: [{ name: CUT, x: X, d: 0, at: 24, keep: [-.62, .62, -.80, .30], clear: 12 }] }, warm: .06, start: P => P.when[CUT],
      cam: near(X, 0, [.26, .30, .56], [.09, .02, .07], 38, [-.24, .31, .62], [-.09, .01, .11], 6) },
    { name: 'home', seconds: 3.3, light: [.33, .35], fill: 1.25, moments: [HOME], house: march(), warm: .1, start: P => P.when[HOME], cam: beside(P => P.scenes[0].who.small, [-.24, .12, .34], [.055, .03, .02], 36) },
    { name: 'last_drop', seconds: 7.2, light: [.35, .38], fill: 1.25, moments: [HOME], house: march(), warm: 3.4, start: P => P.when[HOME], cam: closer },
  ];
});
