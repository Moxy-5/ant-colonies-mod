// The film "Moving house" and the march's test reel: who comes when, which scene is played where, and the shots (tools/moving_house.py films them).
// Every shot runs the march from its beginning by itself and is filmed from the moment its `start` says.
'use strict';
const STORY = (() => {
  const dice = s => () => (s = s * 16807 % 2147483647) / 2147483647, lerp3 = (a, b, k) => a.map((v, i) => v + (b[i] - v) * k), clip01 = x => Math.min(1, Math.max(0, x)), ease = x => { x = clip01(x); return x * x * (3 - 2 * x); };
  const ramp = (a, b, k) => a + (b - a) * clip01(k);
  const GUARDS = [2.7, 3.6, 4.5, 5.4, 6.2, 8.6, 12.5, 13.4, 14.3];           // where along the way soldiers stand, on both sides
  function begin(course_, seed = 7, half, back) {                            // back: the other way, from the edge of the step home to the old hole
    const C = course_ ? course(course_) : movingHouse(); STAGE.setWorld(C);
    const T = new Trail(back ? C.trail.filter(p => p[0] < 5.2).reverse() : C.trail, half || C.half, C.world, { y: 0, climb: course_ === 'step_up' ? 3 : .6 }), feet = {}, clips = {};
    for (const k in KINDS) { feet[k] = STAGE.footOf(k); clips[k] = STAGE.clips(k); }
    const P = new Play(T, feet, clips, {}, seed); P.R = dice(seed); P.C = C; return P;
  }
  const free = (M, s, d, b, air = .03) => M.walking().every(a => Math.abs(a.s - s) > (a.len + b.len) / 2 + air + (b.front || 0) || Math.abs(a.d - d) > (a.wide + b.wide) / 2);
  /** One comes out at the beginning of the way, if there is room for her there. */
  function out(P, b, s = b.len / 2) {
    const hw = P.T.half - b.wide / 2; let d = b.d ?? 0, ok = false;
    for (let j = 0; j < (b.d === undefined ? 10 : 1) && !ok; j++) { if (b.d === undefined) d = (P.R() * 2 - 1) * hw; ok = free(P.M, s, d, b) && (b.kind === 'queen' || P.T.room(s + .1, d) >= b.wide * .5); }
    return ok ? P.add(Object.assign(b, { s, d, v: b.cruise * .8 })) : null;
  }
  /** A body and what she carries. brood: which part of them carries something. */
  function one(P, brood = .5, speed = 1, mix) {
    const R = P.R, x = R(), q = mix === 'small' ? 'small' : mix === 'large' ? 'soldier' : x < .50 ? 'small' : x < .95 ? 'medium' : 'soldier', b = body(q, R(), R(), speed);
    if (q !== 'soldier' && R() < brood) { const egg = R() < (q === 'medium' ? .25 : .5); b.load = { kind: egg ? 'egg' : 'grub', size: egg ? 1 : .9 + .2 * R() }; }
    return b;
  }
  const area = b => b.len * 1.35 * b.wide * 1.25;
  /** The house move. o: {thick: how full the way is, cast: [{name, s, d, at}]: scenes that come with the stream} */
  function house(o = {}) {
    const P = begin(null, o.seed, o.half, o.back), M = P.M, R = P.R, thick = o.thick ?? .5, N = o.n ?? 400, from = o.from ?? 6; let due = from, n = 0, queen = null;
    P.sOf = x => { for (let i = 0; i < P.T.rows; i++) if (o.back ? P.T.X[i * P.T.lanes + P.T.mid] <= x : P.T.X[i * P.T.lanes + P.T.mid] >= x) return i / 32; return P.T.length; };
    const guards = o.guards === false ? [] : GUARDS.flatMap((s, i) => [[s, 1], [s + .45, -1]]).filter(g => !(o.noGuards || []).some(([a, b, d]) => g[0] > a && g[0] < b && g[1] === d));
    const few = t => o.small && t > o.small[0] && t < o.small[1];                 // no big ones come out in this time: they would stand before a small scene
    const cast = (o.cast || []).slice(); P.when = {};
    P.feed = t => {
      const c = cast[0]; let hold = false;
      if (c && t >= c.at) {                                                     // the actors of a scene come out together, in the places they will need
        const S = D.scenes[c.name], L = Object.entries(S.actors), a0 = L[0][1].at[0], group = [];
        for (const [label, a] of L) { if (c.leave && c.leave.includes(label) || !KINDS[a.kind.replace('callow_', '')]) continue; const b = body(a.kind.replace('callow_', '')); b.size = 1; group.push([label, a, b, 1.0 - (a.at[0][2] - a0[2]), clip(c.d + (a.at[0][0] - a0[0]), P.T.half - b.wide / 2)]); }
        hold = true; if (group.every(([, , b, s, d]) => free(M, s, d, b, .02))) {
          const who = {}; let lead = null; for (const [label, a, b, s, d] of group) { b.kind = a.kind.replace('callow_', ''); b.climbs = false; const w = P.add(Object.assign(b, { s, d, v: b.cruise * .8 })); w.shape = a.kind; w.aim = d; if (lead) w.keep = { who: lead, s: s - lead.s, d: d - lead.d }; else { lead = w; w.lane = c.d; } who[label] = w; }
          lead.cruise = Math.min(...group.map(g => g[2].cruise)) * .98; c.lead = lead; c.who = who; P.cast = (P.cast || []).concat(c); cast.shift(); hold = false; }
      }
      for (const c of o.now || []) if (!c.done) {                               // a scene that begins where it is, at a time (nobody saw them come)
        const ps = c.s ?? P.sOf(c.x) + (c.ds || 0); if (c.keep && !c.wall && t >= c.at - (c.clear ?? 5)) c.wall = P.T.block(ps + c.keep[0], ps + c.keep[1], c.keep[2], c.keep[3]);
        if (t < c.at) continue; const S = D.scenes[c.name], who = {}, a0 = Object.values(S.actors)[0].at[0]; c.done = true;
        for (const [label, a] of Object.entries(S.actors)) { const kind = a.kind.replace('callow_', ''); if (!KINDS[kind]) continue; const b = body(kind); b.size = 1; b.kind = kind; b.climbs = false; const w = P.add(Object.assign(b, { s: ps - (a.at[0][2] - a0[2]), d: c.d + (a.at[0][0] - a0[0]), v: 0 })); w.twist = -a.at[0][3] * Math.PI / 180; w.shape = a.kind; who[label] = w; }
        c.lead = Object.values(who)[0]; c.who = who; c.playing = P.play(S, c.name, { s: ps, d: c.d }, who, c); c.playing.whole = true; P.when[c.name] = M.t; for (const w of Object.values(who)) w.wide *= c.air || 1.2;
        for (const q of c.pass || []) { const b = body(q.kind); b.size = 1; b.d = c.d + q.x / 57.29 - a0[0]; b.climbs = false; const v = KINDS[q.kind].cruise, s0 = ps + a0[2] - v * q.t, w = P.add(Object.assign(b, { s: s0, v, d: b.d })); if (q.load) w.load = { kind: q.load, size: 1 }; M.act(w, q.t + 3, e => ({ s: s0 + v * e, d: b.d, twist: 0 }), v); }
      }
      for (const x of P.cast || []) if (!x.playing && x.lead.s >= x.s) { x.playing = P.play(D.scenes[x.name], x.name, { s: x.lead.s, d: x.lead.d }, x.who); P.when[x.name] = M.t; for (const w of Object.values(x.who)) w.wide *= x.air || 1.5; }
      for (const x of P.cast || []) if (x.playing && !x.over && t > x.playing.t0 + x.playing.over) { x.over = true; for (const w of Object.values(x.who)) w.wide = w.wasWide; }
      if (t < from || hold) { due = Math.max(due, t); return; }
      const th = ramp(.10, thick, (t - from) / (o.grow ?? 14));
      while (t >= due && n < N) {
        let b; if (n === (o.queen ?? 285) && !queen) { b = body('queen'); b.d = 0; b.lane = 0; }
        else if (guards.length && n > 3 && n % 6 === 0 && !few(t)) { const g = guards[0]; b = body('soldier', R(), R()); b.post = { s: g[0], d: g[1] * (P.T.half + .20), turn: g[1] * (1.0 + .5 * R()) }; }
        else do b = one(P, o.brood ?? (n < 25 ? 0 : n > N - 20 ? .2 : .5)); while (few(t) && b.kind === 'soldier');
        if (o.bits && b.kind !== 'soldier' && b.kind !== 'queen' && R() < o.bits) b.load = o.piece ? o.piece(b, R) : { kind: b.kind === 'small' ? 'cricket_leg' : R() < .6 ? 'cricket_hind_l' : 'cricket_head', size: 1 };
        if (b.load && b.load.front) b.front = b.load.front; else if (b.load && b.load.kind.startsWith('cricket')) b.front = b.load.kind === 'cricket_hind_l' ? .12 : .05;
        const q0 = o.queen ?? 285, near = n >= q0 - 34 && n < q0 ? 1 : n > q0 && n <= q0 + 32 ? 2 : 0; if (near && b.kind !== 'queen' && !b.post) b.mood = KINDS.queen.cruise / b.cruise * (near === 1 ? 1.01 : 1);      // those before and behind the queen go at her pace: her crowd
        if (near === 2 && !b.post) { b.mood = 1.25; const j = n - q0; b.keep = { who: queen, s: .95 - 1.9 * j / 32, d: (j % 2 ? 1 : -1) * (.28 + (P.T.half - .36) * R()) }; }
        const a = out(P, b, b.kind === 'queen' ? .72 : undefined); if (!a) break; if (b.kind === 'queen') { queen = P.queen = a; P.when.queen = t; } if (b.post) guards.shift(); n++; P.n = n; due += area(b) / (2 * P.T.half * th * b.cruise); if (due < t - 1) due = t;
      }
      if (R() < .25) {                                                          // two who walk side by side: a touch with the feelers
        const L = M.walking(), a = L[Math.floor(R() * L.length)], b = a && L.find(b => b !== a && Math.abs(b.s - a.s) < .12 && Math.abs(b.d - a.d) < .2 && b.kind !== 'queen');
        if (b && a.kind !== 'queen') for (const x of [a, b]) if (!x.gesture && !x.playing && x.state === 'walk') x.gesture = { clip: 'greet_pass', t0: t, seconds: .95 };
      }
      if (o.each) o.each(P, t);
    };
    return P;
  }
  const clip = (d, m) => Math.min(m, Math.max(-m, d));
  /** Draws everybody at time t. */
  let worst = 0, whose = '';
  function draw(P, t) {
    STAGE.begin(); STAGE.time(t);
    for (const a of P.M.walking()) {
      const o = P.ant(a, t); if (a.shape) o.kind = a.shape; const i = STAGE.ant(o); if (o.feet && STAGE.miss[i] > worst) { worst = STAGE.miss[i]; whose = `${a.kind} ${a.state} at ${a.s.toFixed(2)},${a.d.toFixed(2)}, second ${t.toFixed(2)}`; }
      if (!(a.playing && (a.playing.loop || t - a.playing.t0 <= a.playing.over))) { const l = P.load(a, o, STAGE); if (l) STAGE.ant(l); }
    }
    for (const S of P.scenes || []) for (const label in S.scene.actors) if (!S.who[label] && t >= S.t0) thing(P, S, label, t);
    if (P.things) P.things(t); STAGE.end();
  }
  /** What a scene brings with it that is nobody: a grub (when the scene is over it goes on with whoever has it), a blade of grass. */
  function thing(P, S, label, t) {
    const e = t - S.t0, c = S.scene.actors[label]; if (S.loop || e <= S.over) { STAGE.ant(P.actor(S, label, e)); return; }
    let best = null, bd = .2; for (const [l, a] of Object.entries(S.who)) { const p = S.at(l, S.over), q = S.at(label, S.over), d = Math.hypot(p.s - q.s, p.d - q.d); if (d < bd) { bd = d; best = a; } }
    if (best && !best.load && !best.given) { best.given = 1; best.load = { kind: c.kind, size: c.size / LADEN[best.kind].size }; } else if (!best) STAGE.ant(P.actor(S, label, S.over));
  }
  // ================================================================ the shots
  const at = (P, s, d = 0, up = 0) => { const p = P.T.at(s, d); return [p[0], p[1] + up, p[2]]; };
  /** The camera beside somebody: goes along at a steady speed with where she is. */
  const beside = (who, off, look, fov) => { let sm = null; return (t, P, T) => { const a = who(P), w = P.now(a, T), p = P.T.at(w.s, w.d * .5); if (!sm) sm = { p: p.slice(), t }; const k = 1 - Math.exp(-(t - sm.t) * 4); sm.p = lerp3(sm.p, p, k); sm.t = t; return { from: sm.p.map((v, i) => v + off[i]), to: sm.p.map((v, i) => v + look[i]), fov }; }; };
  const still = (from, to, fov, from2, to2, T = 5) => t => ({ from: lerp3(from, from2 || from, ease(t / T)), to: lerp3(to, to2 || to, ease(t / T)), fov });
  /** The queen with her riders: from now on she walks as the scene made by hand has it, again and again. */
  const riders = P => { const q = P.queen; if (!q.playing) P.play(D.scenes[RIDE], RIDE, { s: q.s, d: q.d }, { queen: q }, { loop: true }); }, RIDE = 'queen_riders';
  /** The camera at a place on the way: x of the world and d to the side. */
  const near = (x, d, off, look, fov, off2, look2, T = 5) => (t, P) => { const p = P.T.at(P.sOf(x), d), k = ease(t / T), a = off2 ? lerp3(off, off2, k) : off, b = look2 ? lerp3(look, look2, k) : look; return { from: p.map((v, i) => v + a[i]), to: p.map((v, i) => v + b[i]), fov }; };
  const follow = (s0, v, off, look, fov, d = 0, off2, look2, T = 5) => (t, P) => { const p = P.T.at(s0 + v * t, d), k = ease(t / T), a = off2 ? lerp3(off, off2, k) : off, b = look2 ? lerp3(look, look2, k) : look; return { from: p.map((x, i) => x + a[i]), to: p.map((x, i) => x + b[i]), fov }; };
  /** A pod falls on the way: only when nobody is right under it. */
  const pod = P => { const s = P.sOf(10.4), t = P.M.t; P.pod = Object.assign(P.pod || {}, { s, t }); P.things = T => { const e = T - t; if (e < 0) return; const y = e < .34 ? 2.2 * (1 - (e / .34) ** 2) : .12 * Math.max(0, Math.sin((e - .34) / .2 * Math.PI)) * (e < .54 ? 1 : 0), k = Math.min(1, e / .54), a = .35, p = P.T.at(s, -.02); STAGE.prop('pod', [p[0], p[1] + .055 + Math.max(0, y), p[2]], quat([Math.cos(a), 0, -Math.sin(a)], [0, 1, 0], [Math.sin(a), 0, Math.cos(a)]).map((v, i) => i === 0 ? v + (1 - k) * .3 : v)); }; };
  const FILM = [
    { name: 'evening', seconds: 2.4, light: [.08, .10], house: { from: 60 }, start: () => true, cam: still([5.6, 1.5, 4.6], [-.2, 1.5, 0], 46, [4.6, 1.0, 3.6], [.1, .9, 0], 3.2) },
    { name: 'first_out', seconds: 4.7, light: [.10, .14], fill: 1.7, moments: ['first_out'], house: { from: 6.2, grow: 20, now: [{ name: 'first_out', x: .60, d: -.02, at: 1 }] }, warm: 1.4, start: P => P.when.first_out, cam: still([1.18, .115, .40], [.76, .045, -.01], 33, [1.52, .15, .46], [1.05, .045, 0], 5.5) },
    { name: 'thickens', seconds: 3.4, light: [.15, .19], house: {}, start: P => P.M.t > 42, cam: still([2.9, .34, 1.30], [1.3, .06, 0], 42, [3.5, .40, 1.4], [2.1, .04, .1], 4) },
    { name: 'over_the_guard', seconds: 5.2, light: [.20, .24], moments: ['over_the_guard'], house: { thick: .42, noGuards: [[3.2, 6.2, -1]], now: [{ name: 'over_the_guard', s: 4.3, d: -.60, at: 38, keep: [-.5, .8, -.42, -.30] }] }, warm: .6, start: P => P.when.over_the_guard, cam: follow(4.3, 0, [.42, .46, .50], [.02, .05, -.03], 30, -.60, [.30, .42, .58], [.02, .04, .0]) },
    { name: 'brood', seconds: 3.2, light: [.25, .28], house: {}, start: P => P.M.t > 74, cam: follow(4.9, .30, [.35, .24, .98], [.02, .02, .10], 34) },
    { name: 'dropped_grub', seconds: 5.4, light: [.28, .33], moments: ['dropped_grub'], house: { thick: .30, small: [10, 32], noGuards: [[2.9, 6.9, -1]], cast: [{ name: 'dropped_grub', at: 22, s: 4.6, d: -.14 }] }, start: P => P.when.dropped_grub, warm: .2, cam: beside(P => P.cast[0].lead, [.12, .40, .80], [.02, .02, 0], 31) },
    { name: 'step', seconds: 3.0, light: [.33, .36], house: {}, start: P => P.M.t > 64, cam: still([7.0, -.30, 1.45], [5.55, -.42, .02], 44, [6.8, -.45, 1.25], [5.6, -.55, .02], 3.5) },
    { name: 'tumble', seconds: 6.0, light: [.36, .40], moments: ['tumble'], house: { thick: .34, now: [{ name: 'tumble', x: 5.52, ds: .05, d: -.22, at: 60, keep: [-1.35, .75, -.42, .06], clear: 10 }] }, warm: .05, start: P => P.when.tumble, cam: still([6.22, -.58, .80], [5.58, -.84, .20], 36, [6.25, -.66, .82], [5.66, -.94, .18], 3) },
    { name: 'pod', seconds: 4.2, light: [.42, .46], house: { thick: .55 }, start: P => { const s = P.sOf(10.4); if (P.M.t < 86) return false; if (!P.pod) P.pod = { t: 1e9, s, down: P.T.block(s - .29, s + .29, -.16, .12), since: P.M.t }; if (P.M.t < P.pod.since + 1.2 || !P.M.walking().every(a => { return Math.abs(a.s - s) > .29 + a.len / 2 || Math.abs(a.d + .02) > .13 + a.wide / 2; })) return false; pod(P); return true; }, warm: .001,
      each: (P, t) => { const q = P.pod; if (q && !q.hit && t >= q.t + .3) { q.hit = true; for (const a of P.M.walking()) if (Math.abs(a.s - q.s) < .75 && a.state === 'walk') { a.gesture = { clip: a.d > 0 ? 'flinch_r' : 'flinch_l', t0: t + .05 * a.r, seconds: .5 }; a.stun = t + .35 + .3 * a.r; a.was = a.mood; a.mood = .02; } } if (q) for (const a of P.M.walking()) if (a.stun && t > a.stun) { a.mood = a.was; a.stun = 0; } },
      cam: still([11.35, -.42, 1.0], [10.35, -.90, -.20], 40, [11.15, -.50, .98], [10.40, -.92, -.22], 4.4) },
    { name: 'arrived', seconds: 5.6, light: [.44, .48], fill: 1.9, moments: ['arrived'], house: { from: 90, now: [{ name: 'arrived', x: 12.82, d: -.06, at: 1 }] }, warm: .25, start: P => P.when.arrived, cam: still([11.0, -.15, 1.7], [13.1, -.55, -.05], 46, [12.66, -.78, .52], [12.92, -.95, .0], 1.9) },
    { name: 'queen_out', seconds: 4.0, light: [.55, .58], house: { half: .55 }, start: P => P.queen && P.queen.s > 2.0, cam: still([2.75, .30, 1.15], [1.1, .10, 0], 44, [3.0, .36, 1.25], [1.6, .10, 0], 4) },
    { name: 'queen', seconds: 4.2, light: [.58, .62], moments: ['queen_riders'], house: { half: .60 }, start: P => { if (P.queen && P.queen.s > 3.9) { riders(P); return true; } }, warm: 1.0, cam: beside(P => P.queen, [.80, .60, 1.25], [.12, .10, 0], 40) },
    { name: 'bridge', seconds: 3.8, light: [.80, .84], moments: ['queen_riders'], house: {}, start: P => { if (P.queen && P.queen.s > P.sOf(7.4)) { riders(P); return true; } }, warm: 1.0, cam: still([9.35, -.50, 1.55], [8.0, -.98, 0], 42, [9.55, -.56, 1.45], [8.35, -.98, 0], 4.4) },
    { name: 'queen_in', seconds: 3.7, light: [.88, .92], moments: ['queen_riders'], house: {}, start: P => { if (P.queen && P.queen.s > P.sOf(12.75)) { riders(P); return true; } }, warm: 1.0, cam: still([11.75, -.45, 1.15], [12.95, -.85, 0], 46, [11.95, -.52, 1.05], [13.1, -.85, 0], 4.4) },
    { name: 'last_one', seconds: 3.6, light: [.92, .94], fill: 2.0, moments: ['last_one'], house: { from: 90, guards: false, now: [{ name: 'last_one', x: 1.02, d: .05, at: 1 }] }, start: P => P.when.last_one, warm: 1.3, cam: still([1.76, .19, -.56], [1.30, .05, .02], 36, [1.80, .20, -.52], [1.27, .05, .03], 4) },
    { name: 'last_one_go', seconds: 3.2, light: [.94, .96], fill: 2.0, moments: ['last_one'], house: { from: 90, guards: false, now: [{ name: 'last_one', x: 1.02, d: .05, at: 1 }] }, start: P => P.when.last_one, warm: 6.7, cam: still([1.78, .10, -.26], [1.18, .05, .03], 36, [2.02, .13, -.34], [1.34, .05, .03], 3.4) },
    { name: 'home', seconds: 4.4, light: [.98, 1], house: { thick: .42, n: 330, queen: 200 }, start: P => { const L = P.M.walking().filter(a => a.state === 'walk' && a.s < P.sOf(12.9)); if (!(P.n >= 330) || L.length > 14) return false; P.go = P.M.t; return true; }, warm: .3,
      each: (P, t) => { if (P.go) for (const a of P.M.walking()) if (a.state === 'post' && a.kind === 'soldier' && t > P.go + .5 + Math.max(0, 13.4 - a.s) * .7 && a.s > 12) P.M.release(a); }, cam: still([10.9, -.15, -1.55], [12.45, -.85, .05], 46, [10.6, .35, -2.1], [12.8, -.55, .05], 4.4) },
  ];
  // ================================================================ the test reel: one march, other sizes, speeds, grounds
  /** 150 of them on a test strip. o: {course, mix, speed, thick, stop: [from, to] everybody stands before a wall} */
  function strip(o) {
    const P = begin(o.course, o.seed ?? 11), M = P.M; let due = 0, n = 0; P.when = {}; P.sOf = x => { for (let i = 0; i < P.T.rows; i++) if (P.T.X[i * P.T.lanes + P.T.mid] >= x) return i / 32; return 0; };
    P.feed = t => {
      while (t >= due && n < (o.n ?? 150)) { const b = one(P, .3, o.speed || 1, o.mix), a = out(P, b); if (!a) break; n++; due += area(b) / (2 * P.T.half * (o.thick ?? .42) * b.cruise); if (due < t - 1) due = t; }
      if (o.each) o.each(P, t);
    };
    return P;
  }
  const passed = s => P => { const L = P.M.walking(); return L.length && Math.max(...L.map(a => a.s)) > s; };
  const over = (x, z = 0, y = 0) => still([x + .95, y + .62, z + 1.25], [x + .05, y - .02, z + .02], 42, [x + 1.25, y + .66, z + 1.25], [x + .35, y - .02, z + .02], 5);
  const test = (name, words, h, o = {}) => ({ name, words, seconds: o.seconds || 4, light: [.16, .18], make: strip, house: h, each: o.each, start: o.start || passed(9), warm: .2, cam: o.cam || over(5.5) });
  const TEST = [
    test('small', 'only small ones', { course: 'flat', mix: 'small' }),
    test('mixed', 'small, medium and soldiers together', { course: 'flat' }),
    test('large', 'only soldiers', { course: 'flat', mix: 'large', thick: .38 }),
    test('crawl', 'the same march, three times slower', { course: 'flat', speed: .35 }, { seconds: 4.5 }),
    test('run', 'the same march, two and a half times faster', { course: 'flat', speed: 2.5 }, { seconds: 3.5 }),
    test('up', 'one block up', { course: 'step_up' }, { start: passed(11), cam: still([5.4, 1.25, 2.0], [7.4, .55, 0], 44) }),
    test('down', 'one block down', { course: 'step_down' }, { start: passed(11), cam: still([9.3, .35, 1.7], [7.6, -.5, 0], 44) }),
    test('corner', 'round a corner', { course: 'corner' }, { start: passed(10), cam: still([5.6, 1.7, 2.1], [6.9, 0, .6], 44) }),
    test('narrow', 'a gap as wide as one ant', { course: 'narrow', thick: .25 }, { seconds: 5, start: passed(12), cam: still([5.75, 1.25, .75], [7.15, 0, .02], 40, [6.05, 1.45, .75], [7.4, 0, .02]) }),
    test('narrow_big', 'the same gap, only soldiers', { course: 'narrow', mix: 'large', thick: .22 }, { seconds: 4.5, start: passed(12), cam: still([5.75, 1.25, .75], [7.15, 0, .02], 40, [6.05, 1.45, .75], [7.4, 0, .02]) }),
    test('hole', 'half the way is a hole', { course: 'hole', thick: .33 }, { seconds: 4.5, start: passed(11), cam: still([6.2, 1.35, 2.0], [7.0, -.05, .1], 42) }),
    test('blocked', 'a stone falls on the way', { course: 'blocked', thick: .30, n: 320 }, { seconds: 6, start: P => { if (!passed(10.5)(P)) return false; const ok = P.M.walking().every(a => { const x = a.s + a.v * .3; return Math.abs(x - 7) > .24 + a.len / 2 || Math.abs(a.d) > .27 + a.wide / 2; }); if (ok) { P.fell = P.M.t; P.things = T => { const e = Math.min(1, (T - P.fell) / .34); STAGE.prop('stone', [7, 2.2 * (1 - e * e), 0], [0, 0, 0, 1]); }; } return ok; },
      each: (P, t) => { if (P.fell && !P.lies && t >= P.fell + .3) { P.lies = P.T.block(6.79, 7.21, -.27, .27); for (const a of P.M.walking()) if (Math.abs(a.s - 7) < .7) { a.gesture = { clip: a.d > 0 ? 'flinch_r' : 'flinch_l', t0: t + .06 * a.r, seconds: .5 }; a.stun = t + .3 + .4 * a.r; a.was = a.mood; a.mood = .02; } } for (const a of P.M.walking()) if (a.stun && t > a.stun) { a.mood = a.was; a.stun = 0; } }, cam: still([6.3, 1.15, 1.9], [6.8, 0, 0], 42) }),
    test('stop', 'everybody stops, and flows on', { course: 'flat', thick: .42 }, { seconds: 6, start: P => { if (!passed(10)(P)) return false; P.halt = P.M.t; return true; },
      each: (P, t) => { if (P.halt && !P.wall && t > P.halt + .9) P.wall = P.T.block(7, 7.1, -.5, .5); if (P.wall && !P.free && t > P.halt + 3.6) { P.free = true; P.T.open(P.wall); } }, cam: over(6.1) }),
  ];
  // ================================================================ the raid that catches a field cricket, and marches home with the pieces
  const raid = { thick: .20, grow: 6, from: 1, brood: 0, guards: false, queen: 1e9, half: .80 }, load = { ...raid, back: true, bits: .22 };
  const CRICKET = [
    { name: 'caught', seconds: 5.9, light: [.16, .19], fill: 1.25, moments: ['cricket_caught'], house: { ...raid, now: [{ name: 'cricket_caught', x: 3.1, d: 0, at: 24, keep: [-.75, .50, -.34, .34], clear: 12 }] }, warm: .12, start: P => P.when.cricket_caught, cam: near(3.1, 0, [-.10, .50, .66], [-.04, .02, .0], 38, [-.14, .40, .56], [-.05, .02, .02], 5) },
    { name: 'cut', seconds: 7.1, light: [.20, .24], fill: 1.25, moments: ['cricket_cut'], house: { ...load, bits: 0, now: [{ name: 'cricket_cut', x: 3.1, d: -.12, at: 24, keep: [-.75, .60, -.62, .36], clear: 12 }] }, warm: .05, start: P => P.when.cricket_cut, cam: near(3.1, -.12, [-.16, .46, .46], [.02, .02, .0], 40, [-.30, .40, .52], [-.10, .02, .02], 7) },
    { name: 'leg', seconds: 5.5, light: [.26, .29], fill: 1.2, moments: ['cricket_leg'], house: { ...load, small: [0, 1e9], now: [{ name: 'cricket_leg', x: 2.7, d: -.15, at: 26, keep: [-.45, .75, -.36, .06], clear: 6 }] }, warm: .05, start: P => P.when.cricket_leg, cam: beside(P => P.scenes[0].who.small, [-.14, .22, .46], [-.03, .02, .0], 36) },
    { name: 'team', seconds: 6.7, light: [.32, .35], fill: 1.2, moments: ['cricket_team'], house: { ...load, small: [0, 1e9], now: [{ name: 'cricket_team', x: 2.5, d: -.10, at: 28, keep: [-.75, .75, -.32, .16], clear: 8 }] }, warm: .3, start: P => P.when.cricket_team, cam: beside(P => P.scenes[0].who.medium, [.02, .30, .48], [.05, .02, 0], 38) },
    { name: 'parade', seconds: 4.4, light: [.38, .41], fill: 1.7, moments: ['cricket_leg~', 'cricket_team~'], house: { ...load, bits: .55, half: .55, now: [{ name: 'cricket_team~', x: 2.75, d: -.12, at: 26, loop: true }, { name: 'cricket_leg~', x: 3.35, d: .12, at: 26, loop: true }] }, start: P => P.M.t > 31.5, warm: .3, cam: still([1.12, .20, .62], [1.62, .02, .06], 44, [.92, .26, .72], [1.22, .03, .02], 4.4) },
  ];
  // ================================================================ little scenes that did not fit into the film
  const calm = { thick: .30, grow: 8, guards: false, queen: 1e9 }, by = (kind, x, t, load) => ({ kind, x, t, load });
  const MOMENTS = [
    { name: 'gap', words: 'waiting for a gap', seconds: 7.85, light: [.14, .18], fill: 1.2, moments: ['waiting_for_a_gap'], house: { ...calm, small: [0, 1e9], now: [{ name: 'waiting_for_a_gap', x: 3.1, d: -.05, at: 26, keep: [-2.2, 1.3, -.13, .42], clear: 14,
      pass: [by('medium', -8.25, 1.1), by('small', -8.25, 1.7), by('medium', -8.25, 2.35, 'grub'), by('small', -8.25, 2.95), by('small', -8.25, 3.45), by('medium', -8.25, 4.2), by('medium', -8.25, 4.9, 'grub'), by('small', -9.5, 5.42), by('small', -8.25, 5.94, 'egg')] }] }, warm: .1, start: P => P.when.waiting_for_a_gap, cam: near(3.1, .1, [.22, .21, -.40], [.17, .02, .03], 38, [.18, .19, -.34], [.18, .02, .03], 7) },
    { name: 'wrong_way', words: 'after you... no, after you', seconds: 6.0, light: [.20, .24], fill: 1.2, moments: ['wrong_way'], house: { ...calm, small: [0, 1e9], now: [{ name: 'wrong_way', x: 2.9, d: -.12, at: 26, keep: [-.5, 1.1, -.25, .02], clear: 8 }] }, warm: .1, start: P => P.when.wrong_way, cam: near(3.25, -.12, [.12, .34, .52], [.02, .02, .0], 36, [.24, .30, .50], [.10, .02, .0], 6) },
    { name: 'newborn', words: 'one day old, and her first blade of grass', seconds: 6.8, light: [.26, .31], fill: 1.2, moments: ['newborn'], house: { ...calm, small: [0, 1e9], now: [{ name: 'newborn', x: 3.0, d: -.12, at: 26, keep: [-1.0, .9, -.25, .02], clear: 9 }] }, warm: .1, start: P => P.when.newborn, cam: near(3.16, -.12, [.14, .20, .46], [.02, .04, .0], 36, [.26, .20, .46], [.10, .04, .0], 6.8) },
    { name: 'sleeper', words: 'asleep on the queen', seconds: 7.0, light: [.50, .55], fill: 1.4, moments: ['queen_riders'], house: { half: .60 }, start: P => { if (P.queen && P.queen.s > 3.9) { riders(P); return true; } }, warm: .4, cam: beside(P => P.queen, [-.05, .52, -.62], [-.24, .20, .0], 40) },
  ];
  const LISTS = { moments: MOMENTS, film: FILM, test: TEST, cricket: CRICKET };
  /** A film with a file of its own (tools/fights/NAME.js): make gets the cameras and the two ways a raid goes, and gives the shots. */
  const film = (name, make) => { LISTS[name] = make({ near, still, beside, follow, ramp, ease, lerp3, raid, load, calm }); };
  let P = null, X = null, T0 = 0, eye = null;
  function open(what, name) {
    X = LISTS[what].find(s => s.name === name); P = window.P = (X.make || house)(Object.assign({ each: X.each }, X.house)); worst = 0; let g = 0; while (!X.start(P)) { P.to(P.M.t + .05, P.feed); if (++g > 9000) throw new Error('never starts: ' + name); }
    T0 = P.M.t + (X.after || 0); for (let t = P.M.t; t < T0; t += 1 / 30) { P.to(t, P.feed); for (const a of P.M.walking()) P.ant(a, t); }
    if (!(X.after > .5)) { const w = X.warm ?? .6; T0 = P.M.t + w; for (let t = P.M.t; t < T0; t += 1 / 60) { P.to(t, P.feed); for (const a of P.M.walking()) P.ant(a, t); } }
    X.cam(0, P, T0);
  }
  function frame(t) { P.to(T0 + t, P.feed); draw(P, T0 + t); const l = X.light || [0, 0]; STAGE.light(ramp(l[0], l[1], t / X.seconds), X.fill || 1); STAGE.look(X.cam(t, P, T0 + t)); }
  return { film, list: w => LISTS[w].map(s => ({ name: s.name, seconds: s.seconds, moments: s.moments || [], words: s.words, mirror: s.mirror })), open, frame, report: () => 'worst reach ' + worst.toFixed(4) + ' ' + whose, house, begin, draw };
})();
if (typeof module !== 'undefined') module.exports = STORY;
