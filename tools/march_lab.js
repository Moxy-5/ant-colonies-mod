// The march's test bench: three ideas on the same ground, measured (docs/plans/marching.md has the results in words).
//   node tools/march_lab.js                 every idea on every course
//   node tools/march_lab.js gaps narrow     one idea, one course          (ideas: places, springs, gaps)
//   node tools/march_lab.js feet            the legs: sliding and reaching
//   node tools/march_lab.js sweep [narrow,two] [7,8]  does everybody get through? every hard place (or some, with other dice; offset+ : every second one with a long load), seven speeds, three mixes, three dice, side by side; a minute or two a place
//   node tools/march_lab.js adapt [large]   the chosen one at five speeds and with small, mixed, large bodies
'use strict';
const { Trail, March, Legs, RULES, DOWN, strideAt, clamp } = require(process.env.MARCH || './march.js');      // MARCH: another version of it, to compare
const { course } = require('./moving_house_world.js');
const U = { small: .007855, medium: .010822, soldier: .017455, queen: .043638 };
// what the march is told about a body: how long, wide (what she needs: most of her leg span), high, how fast she likes to walk, how far a stride takes her at which speed
const KINDS = {
  small: { len: .130, wide: .062, high: .028, cruise: .28 }, medium: { len: .207, wide: .102, high: .045, cruise: .31 },
  soldier: { len: .379, wide: .170, high: .080, cruise: .25 }, queen: { len: 1.40, wide: .42, high: .27, cruise: .17 },
};
for (const [k, st] of Object.entries({ small: [3.9, 5.6, 6.5], medium: [4.9, 7.3, 7.7], soldier: [4.4, 6.2, 6.4], queen: [3.2, 4.0, 4.2] })) { const c = KINDS[k].cruise; KINDS[k].stride = [[c * .35, st[0] * U[k]], [c * .65, st[1] * U[k]], [c * 1.05, st[2] * U[k]]]; }
/** A body of its own: the kind, a little larger or smaller, a little quicker or slower. */
function body(kind, r1 = .5, r2 = .5, speed = 1) { const k = KINDS[kind], z = .9 + .2 * r1; return { kind, size: z, len: k.len * z, wide: k.wide * z, high: k.high * z, cruise: k.cruise * speed * (.93 + .14 * r2), stride: k.stride.map(([v, l]) => [v * speed, l * z]) }; }

// --- idea 1, places: each has a place so far behind the front, counted out for her, and hurries or dawdles to be there (the raid's march of today)
class Places extends March {
  _choose(a) { a.lane = a.lane ?? (a.r - .5) * 1.5 * this.trail.half; a.aim = a.lane; }
  _pace(a, i) {
    const L = this.line, front = L[0]; if (!i) return a.top;
    if (!i || this.spN !== this.n) { this.spN = this.n; this.sp = L.reduce((s, b) => s + (b.len * 1.25) * (b.wide * 1.3) / (2 * this.trail.half * .8), 0) / L.length; }
    const behind = (front.s - (i + 1) * this.sp) - a.s; return a.cruise * clamp(1.05 + .3 * behind, .85, 1.6);
  }
}
// --- idea 2, springs: everybody walks at her own pace and is pushed off by whoever comes near, from all sides
class Springs extends March {
  _choose(a) { a.aim = a.d * .9; }
  _pace(a, i) {
    let v = a.top; const L = this.line;
    for (let k = Math.max(0, i - 40); k < Math.min(L.length, i + 40); k++) { const b = L[k]; if (b === a) continue; const x = a.s - b.s, y = a.d - b.d, lx = (a.len + b.len) / 2 * 1.25, ly = (a.wide + b.wide) / 2 * 1.4, q = Math.hypot(x / lx, y / ly); if (q < 1) v += a.cruise * 2.2 * (1 - q) * (x / lx) / Math.max(q, .1); }
    for (let x = 0; x < .25; x += .06) if (this.trail.room(a.s + a.len / 2 + x, a.d) < a.wide * .42) { v = Math.min(v, x); a.aim = 0; break; }
    return clamp(v, 0, a.cruise * 1.3);
  }
}
const IDEAS = { places: Places, springs: Springs, gaps: March };

const MIX = { mixed: r => r < .52 ? 'small' : r < .93 ? 'medium' : 'soldier', small: () => 'small', large: () => 'soldier', queen: null };
/** Lets n of them out of one end and counts what happens. */
function run(idea, name, o = {}) {
  o = Object.assign({ n: 220, mix: 'mixed', speed: 1, fill: .5, seed: 7, seconds: 400, rules: {} }, o);        // seed: other bodies, in another order, let out in other lanes; each: called every tick with the march and the time, true: enough
  const C = course(name), T = new Trail(C.trail, C.half, C.world, Object.assign({ y: C.y ?? 0 }, o.way)), M = new IDEAS[idea](T, o.rules, o.seed + 4), pick = MIX[o.mix];
  let r = o.seed; const R = () => (r = r * 16807 % 2147483647) / 2147483647, todo = [];
  for (let i = 0; i < o.n; i++) { todo.push(body(pick(R()), R(), R(), o.speed)); todo[i].front = i % 2 ? (o.front || 0) * todo[i].len : 0; }
  if (o.queen) todo.splice(Math.floor(o.n * .4), 0, body('queen', .5, .5, o.speed));
  // they come out as thick as `fill` of the way's ground can hold
  let due = 0; const area = b => b.len * 1.35 * b.wide * 1.25;
  const m = { overlap: 0, deep: 0, slow: 0, ticks: 0, speed: 0, crab: 0, jerk: 0, jerks: 0, gone: 0, flow: [], width: 0, widthN: 0, out: 0 }; let wall = null, shut = 0, back = null, calm = 0;
  const hot = o.stop ? C.stop ?? 7 : null; let t = 0, first = null;
  for (; t < o.seconds; t += RULES.tick) {
    while (todo.length && t >= due) {
      const b = todo[0], hw = T.half - b.wide / 2; let d = 0, ok = false;
      for (let k = 0; k < 10 && !ok; k++) { d = (R() * 2 - 1) * hw; ok = M.walking().every(a => a.s - a.len / 2 - b.len / 2 > b.len / 2 + (b.front || 0) + .03 || Math.abs(a.d - d) > (a.wide + b.wide) / 2); }
      if (!ok) break; todo.shift(); M.add(Object.assign(b, { s: b.len / 2, d, v: b.cruise * .8 })); due += area(b) / (2 * T.half * o.fill * b.cruise); if (due < t - 1) due = t;
    }
    if (o.stop && !wall && !shut && t > 26 / o.speed) { const s = hot; wall = T.block(s, s + .1, -T.half - .1, T.half + .1); shut = t; }
    if (wall && t > shut + 6) { T.open(wall); wall = null; back = t; }
    M.step(); if (o.each && o.each(M, t)) break; const A = M.walking(); if (!A.length && !todo.length) break;
    for (const a of A) {
      m.ticks++; m.speed += a.v / a.cruise; if (a.v < .25 * a.cruise) m.slow++; if (Math.abs(a.u) > .5 * Math.max(a.v, .1 * a.cruise)) m.crab++;
      if (a.pv !== undefined) { m.jerk += Math.abs(a.v - a.pv) / a.cruise / RULES.tick; } a.pv = a.v;
      if (T.room(a.s, a.d) < a.wide * .25) m.out++;
    }
    const L = M.line; for (let i = 0; i < L.length; i++) for (let k = i + 1; k < L.length && L[i].s - L[k].s < M.longest; k++) {
      const a = L[i], b = L[k]; if (a.layer !== b.layer || a.state === 'gone' || b.state === 'gone') continue; const x = (a.len + b.len) / 2 - Math.abs(a.s - b.s), y = (a.wide + b.wide) / 2 - Math.abs(a.d - b.d);
      if (x > 0 && y > 0) { const q = Math.min(x / Math.min(a.len, b.len), y / Math.min(a.wide, b.wide)); if (q > .25) m.overlap++; if (q > .6) m.deep++; }
    }
    if (M.n % 20 === 0) { // the stretch between the first and the last: how evenly filled, how wide
      const s0 = 1, s1 = Math.min(T.length - 1, L.length ? L[0].s - .5 : 0), k = Math.floor((s1 - s0) / .5); if (todo.length && k > 8) { const c = new Array(k).fill(0); for (const a of L) { const j = Math.floor((a.s - s0) / .5); if (j >= 0 && j < k) c[j] += area(a); } const e = c.reduce((x, y) => x + y, 0) / k, sd = Math.sqrt(c.reduce((x, y) => x + (y - e) ** 2, 0) / k); m.flow.push([t, sd / e, c.filter(x => x === 0).length / k]); }
    }
    if (back && !m.again) { // flowing again: everybody within two blocks either side of the stop at nine tenths of her pace for a second
      const H = A.filter(a => Math.abs(a.s - hot) < 2), v = H.reduce((x, a) => x + a.v / a.cruise, 0) / (H.length || 1); calm = v > .85 ? calm + RULES.tick : 0; if (calm > 1) m.again = +(t - back - 1).toFixed(1);
    }
  }
  const mean = i => m.flow.length ? m.flow.reduce((s, f) => s + f[i], 0) / m.flow.length : 0;
  return { idea, course: name, 'done s': +t.toFixed(0), left: M.walking().length + todo.length, 'speed': +(m.speed / m.ticks).toFixed(2), 'standing %': +(100 * m.slow / m.ticks).toFixed(1), 'in each other %': +(100 * m.overlap / m.ticks).toFixed(1), 'deep %': +(100 * m.deep / m.ticks).toFixed(1),
    uneven: +mean(1).toFixed(2), 'empty %': +(100 * mean(2)).toFixed(0), 'jerk': +(m.jerk / m.ticks).toFixed(2), 'crab %': +(100 * m.crab / m.ticks).toFixed(1), 'off way %': +(100 * m.out / m.ticks).toFixed(1), ...(o.stop ? { 'flows again s': m.again ?? 'never' } : {}) };
}
/** The feet: how far one that is down is from where it would stand best, against the half of a step it has to be; and how far feet would slide if the legs simply ran their clip. */
function feet(name, o = {}) {
  o = Object.assign({ n: 60, speed: 1, mix: 'mixed' }, o); const P = require('./march_play.js'), C = course(name), T = new Trail(C.trail, C.half, C.world, { y: 0 }), M = new March(T, {}, 3), pick = MIX[o.mix];
  let r = 7, due = 0, n = 0; const R = () => (r = r * 16807 % 2147483647) / 2147483647, all = [], far = [], slip = [], clip = [];
  const H = { small: [[5.39, 4.35], [.78, 6.29], [-7.40, 5.27]], medium: [[6.51, 5.56], [1.04, 7.77], [-8.83, 6.12]], soldier: [[6.51, 5.56], [1.04, 7.77], [-8.83, 6.12]] };
  for (let t = 0; t < 60 / o.speed; t += .05) {
    if (n < o.n && t >= due) { const b = P.body(pick(R()), R(), R(), o.speed), d = (R() * 2 - 1) * (T.half - b.wide / 2); if (M.walking().every(a => a.s - a.len > b.len || Math.abs(a.d - d) > a.wide)) { const a = M.add(Object.assign(b, { s: b.len, d })), k = P.KINDS[a.kind], u = k.unit * a.size, h = H[a.kind]; a.unit = u; a.legs = new Legs(T, [...h, ...h.map(([f, l]) => [f, -l])].map(([f, l]) => [(f + k.spread) * u, l * u]), k.lift * u); all.push(a); n++; due = t + .35 / o.speed; } }
    M.step();
    for (const a of M.line) { if (a.state !== 'walk') continue; for (let q = 1; q <= 3; q++) {
      const k = q / 3, m = (x, y) => x + (y - x) * k, w = { s: m(a.s0, a.s), d: m(a.d0, a.d), twist: m(a.twist0, a.twist), beat: m(a.beat0, a.beat), v: a.v, u: a.u, stride: strideAt(a, Math.hypot(a.v, a.u)), least: a.cruise / M.R.slowest }, was = a.legs.feet && a.legs.feet.map(f => f.p), F = a.legs.go(w), half = Math.max(w.stride, 1e-3) * DOWN / 2;
      a.legs.feet.forEach((f, i) => { if (f.to) return; const [x, y, z] = a.legs.spot(i, w.s, w.d, w.twist); far.push(Math.hypot(f.p[0] - x, f.p[1] - y, f.p[2] - z) / half); if (was && a.was2 && a.was2[i] === f.n) slip.push(Math.hypot(f.p[0] - was[i][0], f.p[1] - was[i][1], f.p[2] - was[i][2])); });
      a.was2 = a.legs.feet.map(f => f.to ? -1 : f.n);
    } clip.push(Math.abs(a.v - a.cruise) / a.cruise); }
  }
  const at = (L, p) => L.sort((x, y) => x - y)[Math.floor((L.length - 1) * p)] ?? 0;
  return { course: name, speed: o.speed, bodies: o.mix, 'slide of a foot that is down': at(slip, 1), 'foot from its place, of half a step: middle': +at(far, .5).toFixed(2), '99 of 100': +at(far, .99).toFixed(2), 'a clip at one speed would slide, % of the way': +(100 * clip.reduce((x, y) => x + y, 0) / clip.length).toFixed(0) };
}
/** Does everybody get through, whatever the place, the speed, the bodies and the dice? The runs are dealt out to several processes. */
const HARD = ['narrow', 'hole', 'corner', 'step_up', 'step_down', 'two', 'unequal', 'offset', 'offset+'], SPEEDS = [.2, .35, .5, .75, 1, 2, 3];
function through({ course: c, mix, speed, seed }) {                              // given up when for so long nobody has come out at the other end
  let n = 0, last = 0; const r = run('gaps', c.replace('+', ''), { mix, speed, seed, front: c.endsWith('+') ? .32 : 0, n: mix === 'large' ? 90 : 220, seconds: 1e5, each: (M, t) => { const g = M.all.length - M.line.length; if (g !== n) { n = g; last = t; } return t - last > 200 / speed; } });
  return { ...r, course: c, mix, times: speed, seed };
}
function sweep(places, DICE = [7, 101, 2024]) {
  const { fork } = require('child_process'), jobs = [], out = [], t0 = Date.now(); for (const speed of SPEEDS) for (const mix of ['small', 'mixed', 'large']) for (const seed of DICE) for (const c of places) jobs.push({ course: c, mix, speed, seed });
  const all = jobs.length, end = () => {
    const T = []; for (const c of places) for (const mix of ['small', 'mixed', 'large']) { const row = { course: c, mix }; for (const v of SPEEDS) { const G = out.filter(r => r.course === c && r.mix === mix && r.times === v).sort((p, q) => p.seed - q.seed), left = G.map(r => r.left); row['x' + v] = left.some(x => x) ? 'LEFT ' + left.join(' ') : Math.max(...G.map(r => r['done s'])) + ' s, ' + Math.max(...G.map(r => r['in each other %'])) + ' %'; } T.push(row); }
    const mean = m => { const G = out.filter(r => r.mix === m); return m + ' ' + (G.reduce((x, r) => x + r['in each other %'], 0) / G.length).toFixed(2); };
    console.table(T); console.log('in each other % on average: ' + ['small', 'mixed', 'large'].map(mean).join(', ')); console.log(`${all} runs, ${out.filter(r => r.left).length} with somebody left (the slowest of ${DICE.length} dice, and the most in each other), ${((Date.now() - t0) / 1000).toFixed(0)} s`);
  };
  for (let k = 0; k < Math.min(12, Math.max(1, require('os').cpus().length - 6)); k++) { const p = fork(__filename, ['sweep-part']), next = () => jobs.length ? p.send(jobs.shift()) : p.disconnect(); p.on('message', r => { out.push(r); if (out.length === all) end(); next(); }); next(); }
}
if (typeof module !== 'undefined') module.exports = { KINDS, body, run, U };
if (require.main === module) {
  const [a, b] = process.argv.slice(2), courses = ['flat', 'step_up', 'step_down', 'corner', 'narrow', 'hole'];
  if (a === 'feet') console.table([feet('flat', { speed: .35 }), feet('flat'), feet('flat', { speed: 3 }), feet('step_up'), feet('step_down'), feet('corner'), feet('narrow'), feet('hole')]);
  else if (a === 'sweep') sweep(b ? b.split(',') : HARD, process.argv[4]?.split(',').map(Number)); else if (a === 'sweep-part') process.on('message', j => process.send(through(j)));
  else if (a === 'adapt') {
    const T = []; for (const mix of b ? [b] : ['small', 'mixed', 'large']) for (const speed of [.35, 1, 3]) for (const c of ['flat', 'narrow']) T.push(Object.assign({ mix, speed }, run('gaps', c, { mix, speed, n: mix === 'large' ? 90 : 220, seconds: 900 }))); console.table(T);
  } else for (const c of b ? [b] : courses.concat('stop', 'queen')) { const T = []; for (const i of a ? [a] : Object.keys(IDEAS)) { const o = {}; let k = c; if (c === 'stop') { k = 'flat'; o.stop = true; } if (c === 'queen') { k = 'flat'; o.queen = true; } T.push(run(i, k, o)); T[T.length - 1].course = c; } console.table(T); }
}
