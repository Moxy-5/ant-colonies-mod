// Plays a march (march.js) on the film's stage (moving_house_stage.js): one tick after the other, the feet at every picture, and gives each ant as STAGE.ant wants her.
// Nothing here steers anybody. In the game this part is the ant's own renderer: clip by speed, beat from the ground covered, feet on their spots.
'use strict';
(root => {
const { Trail, March, Legs, strideAt, clamp, soft, lerp } = typeof require === 'function' ? require('./march.js') : MARCH;
const KINDS = {        // len, wide, high in blocks; cruise: her hurry; strides from the approved walks (slow, walk, hurry), in her own units
  small: { unit: .007855, len: .130, wide: .062, high: .028, cruise: .28, travel: [3.9, 5.6, 6.5], lift: 1.1, spread: .15 },
  medium: { unit: .010822, len: .207, wide: .102, high: .045, cruise: .31, travel: [4.9, 7.3, 7.7], lift: 1.35, spread: .5 },
  soldier: { unit: .017455, len: .379, wide: .170, high: .080, cruise: .25, travel: [4.4, 6.2, 6.4], lift: 1.6, spread: .15 },
  queen: { unit: .043638, len: 1.40, wide: .42, high: .27, cruise: .17, travel: [3.2, 4.0, 4.2], lift: .95, spread: 0 } };
/** A body for the march: r1, r2 (0 to 1) make her a little larger or smaller, quicker or slower; speed: the whole march's. The table of strides stretches with it only up to where legs can reach. */
function body(kind, r1 = .5, r2 = .5, speed = 1) {
  const k = KINDS[kind], z = kind === 'queen' ? 1 : .92 + .16 * r1, u = k.unit * z, c = k.cruise * speed * (.93 + .14 * r2), T = k.travel;
  return { kind, size: z, len: k.len * z, wide: k.wide * z, high: k.high * z, cruise: c, stride: [[k.cruise * .35, T[0] * u], [k.cruise * .65, T[1] * u], [k.cruise * 1.05, T[2] * u], [k.cruise * 3, T[2] * 1.22 * u]] };
}
const quat = (r, u, b) => {                                // the turn whose x, y, z are right, up, back
  const m = [r[0], u[0], b[0], r[1], u[1], b[1], r[2], u[2], b[2]], t = m[0] + m[4] + m[8]; let q;
  if (t > 0) { const s = Math.sqrt(t + 1) * 2; q = [(m[7] - m[5]) / s, (m[2] - m[6]) / s, (m[3] - m[1]) / s, s / 4]; }
  else if (m[0] > m[4] && m[0] > m[8]) { const s = Math.sqrt(1 + m[0] - m[4] - m[8]) * 2; q = [s / 4, (m[1] + m[3]) / s, (m[2] + m[6]) / s, (m[7] - m[5]) / s]; }
  else if (m[4] > m[8]) { const s = Math.sqrt(1 + m[4] - m[0] - m[8]) * 2; q = [(m[1] + m[3]) / s, s / 4, (m[5] + m[7]) / s, (m[2] - m[6]) / s]; }
  else { const s = Math.sqrt(1 + m[8] - m[0] - m[4]) * 2; q = [(m[2] + m[6]) / s, (m[5] + m[7]) / s, s / 4, (m[3] - m[1]) / s]; } return q; };
/** Where the tip of foot k (l1 l2 l3 r1 r2 r3) is in a pose of the stage. */
const FOOT = ['leg_r1_foot', 'leg_r2_foot', 'leg_r3_foot', 'leg_l1_foot', 'leg_l2_foot', 'leg_l3_foot'], stageTip = (o, k) => { const q = Object.assign({}, o, { feet: null }), p = STAGE.footOf(o.kind)[k]; return STAGE.world(q, FOOT[k], p); };
const mix3 = (a, b, k) => [lerp(a[0], b[0], k), lerp(a[1], b[1], k), lerp(a[2], b[2], k)], add = (p, a, x) => [p[0] + a[0] * x, p[1] + a[1] * x, p[2] + a[2] * x];
/** What she looks like with a grub under her (as in march_moments/dropped_grub.py): body up and tipped, head down, jaws round it; f, y: where it is (its own foot point), blocks ahead of her middle and up; size: how large it is drawn. */
const LADEN = { medium: { up: 1.95, pitch: 8, head: -31, jaws: 24, waist: -9, f: .0599, y: .0045, size: .583 }, small: { up: 2.2, pitch: 9, head: -27, jaws: 30, waist: -12, f: .0370, y: .0035, size: .45 } };

/** Does she walk bent over something under her? */
const laden = a => a.load && a.load.kind !== 'egg' && a.load.kind !== 'cricket_leg' && !a.load.light ? LADEN[a.kind] : null;
/** Pieces of prey: who bears which, where it is (blocks ahead of her middle, to her left, up) and which way it points (degrees to the right), whose last pose it has, as in march_moments/cricket_cut.py and cricket_leg.py. */
const PIECES = { cricket_leg: [.083, -.012, .037, -64, 'cricket_cut.cricket_leg'], cricket_head: [.096, .001, .007, 182, 'cricket_cut.cricket_head'], cricket_hind_l: [.024, -.012, .012, 0, 'cricket_leg.cricket_hind_l'] };

class Play {
  /** feet: kind -> STAGE.footOf(kind); clips: kind -> {name: seconds} */
  constructor(trail, feet, clips, rules, dice = 1) { this.T = trail; this.M = new March(trail, rules, dice); this.feet = feet; this.clips = clips; this.before = []; this.miss = []; }
  add(b) {
    const a = this.M.add(b), k = KINDS[a.kind], u = k.unit * a.size; a.unit = u;
    a.legs = new Legs(this.T, this.feet[a.kind].map(p => { const q = laden(b) ? .84 : 1; return [(-p[2] + k.spread) * u * q, -p[0] * u * q]; }), k.lift * u); return a;
  }
  /** Goes on to time t; each: called before every tick (it lets ants out, starts scenes). */
  to(t, each) { while (this.M.t < t - 1e-9) { if (each) each(this.M.t); this.M.step(); } }
  /** How she is at time t, between two ticks. */
  now(a, t) {
    const k = clamp(1 - (this.M.t - t) / this.M.R.tick), s = lerp(a.s0 ?? a.s, a.s, k), d = lerp(a.d0 ?? a.d, a.d, k);
    return { s, d, twist: lerp(a.twist0 ?? a.twist, a.twist, k), beat: lerp(a.beat0 ?? a.beat, a.beat, k), z: lerp(a.z0 ?? a.z, a.z, k), v: a.v, u: a.u, stride: strideAt(a, Math.hypot(a.v, a.u)), least: a.cruise / this.M.R.slowest };
  }
  // --- scenes made by hand (tools/march_moments): others move the actors for a while, then the march has them back
  /** scene: what march_moments.py gives; where: the place (s, d) of its first actor at its beginning; who: label -> walker (labels without one are things: a grub, a blade). */
  play(scene, name, where, who, o = {}) {
    const F = scene.fps, first = Object.values(scene.actors)[0].at[0], turns = {}, S = { scene, name, t0: this.M.t, who, where, first, lead: Object.keys(scene.actors)[0], over: scene.seconds / (o.rate || 1), rate: o.rate || 1, loop: o.loop };
    // (where the scenes are made, x grows to her left, z backwards, and she turns to the right with a growing yaw)
    const place = (at, t) => { const x = clamp(t * F, 0, at.length - 1), i = Math.min(at.length - 2, Math.floor(x)), k = x - i, a = at[i], b = at[i + 1], m = j => lerp(a[j], b[j], k); return { s: where.s - (m(2) - first[2]), d: where.d + (m(0) - first[0]), up: m(1), twist: -m(3) * Math.PI / 180 }; };
    S.at = (label, t) => { const c = scene.actors[label], T = scene.seconds; if (!o.loop || t < T) return place(c.at, t); const n = Math.floor(t / T), p = place(c.at, t - n * T), q = place(c.at, T), z = place(c.at, 0); p.s += n * (q.s - z.s); p.d += n * (q.d - z.d); return p; };
    for (const [label, a] of Object.entries(who)) {
      const p0 = S.at(label, 0), off = { s: a.s - p0.s, d: a.d - p0.d, twist: a.twist - p0.twist }, end = S.at(label, S.over), v = (scene.out[label] ?? 0) * (a.speed || 1);
      this.M.act(a, o.loop ? 1e9 : S.over, t => { const p = S.at(label, t * S.rate), k = 1 - soft(t / .5); return { s: p.s + off.s * k, d: p.d + off.d * k, twist: p.twist + off.twist * k, up: p.up }; }, v);
      a.playing = S; a.label = label; a.wasWide = a.wide; a.keep = null; if (!v && !o.loop) a.scene.then = 'post', a.post = { s: end.s, d: end.d, turn: end.twist }; a.end = end;
    }
    this.scenes = (this.scenes || []).concat(S); return S;
  }
  /** An actor (or a thing) of a scene, time e after its beginning, in the scene's own pose. */
  actor(S, label, e, p) {
    const c = S.scene.actors[label], q = p || S.at(label, e * S.rate), G0 = S.loop ? S.at(S.lead, e * S.rate) : q, G = this.T.stand(G0.s, G0.d, .1), co = Math.cos(q.twist), n = Math.sin(q.twist), f = [0, 1, 2].map(i => G.t[i] * co + G.l[i] * n), l = [0, 1, 2].map(i => G.l[i] * co - G.t[i] * n), T = S.scene.seconds, t = e * S.rate;
    const o = { kind: c.kind, size: c.size, pos: add(S.loop ? add(add(this.T.at(G0.s, G0.d), G.t, q.s - G0.s), G.l, q.d - G0.d) : this.T.at(q.s, q.d), G.n, (q.up || 0)), quat: quat([-l[0], -l[1], -l[2]], G.n, [-f[0], -f[1], -f[2]]), clip: S.name + '.' + label, t: S.loop ? t % T : Math.min(t, T) }; o.stand = G; return o;
  }
  /** The feet's sums only (for the time between two shots). */
  feetOnly(a, t) { a.legs.go(this.now(a, t)); }
  /** She as STAGE.ant takes her. */
  ant(a, t) {
    const X = a.playing, FADE = X && X.whole ? 0 : .28; let e = X ? t - X.t0 : 0;
    if (X && e >= FADE && (X.loop || e <= X.over)) { const w = this.now(a, t), o = this.actor(X, a.label, e, { s: w.s, d: w.d, twist: w.twist, up: X.at(a.label, e * X.rate).up }); a.last = o; return o; }
    if (X && e > X.over && a.state !== 'act' && !a.back) {             // the march has her back: her feet are where the scene left them, and her beat goes on from there
      a.back = t; const o = a.last, tip = this.feet[a.kind].map((_, k) => stageTip(o, k)), h = tip.map(p => p[1] - o.pos[1]), A = Math.max(h[0], h[2], h[4]), B = Math.max(h[1], h[3], h[5]), lim = KINDS[a.kind].lift * a.unit * .25;
      const u = A > lim ? .8 : B > lim ? .3 : .54; a.beat += ((u - a.beat % 1) % 1 + 1) % 1; a.beat0 = a.beat; a.legs.from(this.now(a, t));
      a.legs.feet.forEach((f, k) => { f.p = f.a = tip[k]; f.to = null; });
    }
    const o = this.walker(a, t);
    if (X && e < FADE && e >= 0) { const w = this.now(a, t), q = this.actor(X, a.label, e, { s: w.s, d: w.d, twist: w.twist, up: X.at(a.label, e * X.rate).up }), k = soft(e / FADE), tip = o.feet.map((p, i) => mix3(p, stageTip(q, i), k)); o.clip2 = q.clip; o.t2 = q.t; o.mix = k; o.feet = tip; o.pos = mix3(o.pos, q.pos, k); a.last = o; }
    else if (a.back && t - a.back < FADE) { o.clip2 = X.name + '.' + a.label; o.t2 = X.scene.seconds; o.mix = 1 - soft((t - a.back) / FADE); }
    return o;
  }
  walker(a, t) {
    const w = this.now(a, t), S = this.T.stand(w.s, w.d, a.len), c = Math.cos(w.twist), n = Math.sin(w.twist), C = this.clips[a.kind], u = a.unit;
    let f = [0, 1, 2].map(i => S.t[i] * c + S.l[i] * n), up = S.n; const l = [0, 1, 2].map(i => S.l[i] * c - S.t[i] * n);
    const feet = a.legs.go(w), L = laden(a); let lift = w.z, tip = 0; if (L) tip = L.pitch * Math.PI / 180;
    if (tip) { const f2 = [0, 1, 2].map(i => f[i] * Math.cos(tip) + up[i] * Math.sin(tip)); up = [0, 1, 2].map(i => up[i] * Math.cos(tip) - f[i] * Math.sin(tip)); f = f2; }
    const b = w.beat - Math.floor(w.beat), pace = a.v / KINDS[a.kind].cruise, o = { kind: a.kind, size: a.size, pos: add(S.p, S.n, lift), quat: quat([-l[0], -l[1], -l[2]], up, [-f[0], -f[1], -f[2]]), feet: w.z > .002 ? feet.map(p => add(p, S.n, w.z)) : feet, bright: a.bright };
    const slow = C.walk_slow ? 'walk_slow' : 'walk', fast = C.walk_fast ? 'walk_fast' : 'walk', still = 1 - soft(pace / .16), idle = 'idle';
    let A, B, x; if (still > 0) { A = pace < .4 ? slow : 'walk'; B = idle; x = still; } else if (pace < .7) { A = slow; B = 'walk'; x = soft((pace - .35) / .3); } else { A = 'walk'; B = fast; x = soft((pace - .7) / .25); }
    o.clip = A; o.t = b * C[A]; if (x > 0 && B !== A) { o.clip2 = B; o.t2 = B === idle ? t * (.9 + .2 * a.r) + a.r * 9 : b * C[B]; o.mix = x; }
    if (L) { o.up = L.up; o.head = [L.head, 0, 0]; o.jaws = L.jaws; o.waist = [L.waist, 0]; }
    if (a.state === 'post' && a.kind === 'soldier' && C.guard_up) this.guard(a, o, t); else if (a.rear) { a.rear = 0; a.legs.from(w); o.feet = a.legs.go(w); }
    if (a.show) a.show(o, t, w, S);
    if (a.gesture) {                                     // something she does with her head on the way: {clip, t0, seconds}
      const g = a.gesture, e = t - g.t0; if (e > g.seconds) a.gesture = null; else { o.headClip = g.clip; o.headT = e; o.headMix = soft(Math.min(e, g.seconds - e) / .15); }
    }
    o.stand = S; o.w = w; return o;
  }
  /** A soldier at her post: once she has turned outwards she rears up with open jaws; now and then her head goes round to something. */
  guard(a, o, t) {
    if (Math.abs(a.post.turn - a.twist) > .03) return; if (!a.rear) a.rear = t + .1 + .5 * a.r; const e = t - a.rear, C = this.clips.soldier; if (e < 0) return;
    const low = a.r > .72, up = low ? 0 : C.guard_up, c2 = low ? 'idle' : e < up ? 'guard_up' : 'guard_hold', t2 = low ? t + 9 * a.r : e < up ? e : e - up, k = soft(e / .35), q = Object.assign({}, o, { clip: c2, t: t2, clip2: undefined, mix: 0, feet: null });
    if (low) { o.jaws = 26 * k; } else if (k >= 1) { o.clip = c2; o.t = t2; o.clip2 = undefined; o.mix = 0; o.feet = null; } else { o.feet = o.feet.map((p, i) => mix3(p, stageTip(q, i), k)); o.clip2 = c2; o.t2 = t2; o.mix = k; }
    const p = 5.5 + 3 * a.r, x = (t + a.r * 31) % p, n = C.notice_l; if (e > up + .4 && x < n) { o.headClip = Math.floor((t + a.r * 31) / p) % 2 ? 'notice_l' : 'notice_r'; o.headT = x; o.headMix = soft(Math.min(x, n - x) / .2); }
  }
  /** What she carries, as a second thing to draw (or nothing). */
  load(a, o, stage) {
    if (a.load && PIECES[a.load.kind]) {
      const S = o.stand, [F, l, y, turn] = PIECES[a.load.kind], c = Math.cos(o.w.twist), n = Math.sin(o.w.twist), f = [0, 1, 2].map(i => S.t[i] * c + S.l[i] * n), e = [0, 1, 2].map(i => S.l[i] * c - S.t[i] * n), w = turn * Math.PI / 180, g = [0, 1, 2].map(i => f[i] * Math.cos(w) - e[i] * Math.sin(w)), r = [0, 1, 2].map(i => -e[i] * Math.cos(w) - f[i] * Math.sin(w));
      return { kind: a.load.kind, size: 1, pos: add(add(add(o.pos, f, F * a.size), e, l), S.n, y + a.unit * .12 * Math.sin((o.w.beat * 2 + .2) * Math.PI * 2)), clip: PIECES[a.load.kind][4], t: 99, quat: quat(r, S.n, [-g[0], -g[1], -g[2]]) };
    }
    if (!a.load) return null; const S = o.stand, k = a.load, f = [0, 1, 2].map(i => S.t[i] * Math.cos(o.w.twist) + S.l[i] * Math.sin(o.w.twist)), L = LADEN[a.kind];
    if (k.kind === 'egg' || !L) { const j = stage.jaws(o); return { kind: k.kind, size: k.size || 1, pos: j, quat: j.quat }; }
    const l = [0, 1, 2].map(i => S.l[i] * Math.cos(o.w.twist) - S.t[i] * Math.sin(o.w.twist));
    return { kind: k.kind, size: (k.size || 1) * L.size, pos: add(add(o.pos, f, L.f * a.size), S.n, L.y * a.size + a.unit * .12 * Math.sin((o.w.beat * 2 + .2) * Math.PI * 2)), quat: quat([-l[0], -l[1], -l[2]], S.n, [-f[0], -f[1], -f[2]]) };
  }
}
const out = { Play, KINDS, body, LADEN, PIECES, quat };
if (typeof module !== 'undefined') module.exports = out; else Object.assign(root, out);
})(typeof window !== 'undefined' ? window : globalThis);
