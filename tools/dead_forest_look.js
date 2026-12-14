// The dead forest of the deadwood flats as one page to walk through, before anything is built (docs/plans/deadwood-flats.md, "The
// dead forest"; the user, 2026-12-14: "I honestly want it to be a forest of dead trees"):
//
//     node tools/dead_forest_look.js            writes references/dead_forest_look.html and prints what stands in each forest
//
// The page: Neon's approved ground and bark paint (taken out of references/deadwood_flats/neon_intro_and_trees.html as it runs), the
// game's own three leadwoods (LeadwoodShape.grown, copied here: lean, sway, mirror, snapped boughs), two new sizes that are only a
// proposal (an old giant and a slim pole), planted at four thicknesses by the one rule below (FOREST), with the old river's bed and
// the dried pans left open.
//
//     node tools/dead_forest_look.js --shots <folder>      pictures of every thickness from every camera, with no window (Edge)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const root = path.join(__dirname, '..');
const neon = fs.readFileSync(path.join(root, 'references/deadwood_flats/neon_intro_and_trees.html'), 'utf8').replace(/\r\n/g, '\n');
const between = (a, b) => {
  const from = neon.indexOf(a), to = neon.indexOf(b, from);
  if (from < 0 || to < 0) throw new Error('not on the page: ' + a);
  return neon.slice(from, to);
};

// ---------------------------------------------------------------- the forest itself: plain numbers, run here and on the page
const FOREST = `
const SIZE = 224, HALF = SIZE / 2;                       // blocks across
function mulberry(a) { return () => { a |= 0; a = a + 0x6D2B79F5 | 0; let t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }; }

// Neon's three trees, limb by limb (LeadwoodShape): [x,y,z from, bend, to, thick, thin, steps, on, along]; on -1 the trunk or a root, -2 a bough of the trunk
const SENTINEL = [
  [-1.3,.15,-.3, -.6,.35,-.1, 0,.9,0, .22,.45,9,-1,0], [1.1,.15,.6, .5,.35,.3, 0,.9,0, .20,.42,9,-1,0], [.1,.15,-1.2, 0,.4,-.5, 0,.9,0, .20,.42,9,-1,0],
  [0,.25,0, .35,2,-.2, -.1,3.8,.15, .56,.42,18,-1,0], [-.1,3.6,.15, -1.6,5.4,-.6, -2.7,7.6,-1.1, .34,.13,24,-2,0],
  [-1.5,5.3,-.55, -2.2,6.1,.5, -2.9,6.7,1.3, .22,.11,14,4,.45], [-1.9,6.2,-.8, -1.2,7.2,-1.4, -.7,8.2,-1.7, .18,.10,12,4,.67],
  [-.1,3.7,.15, 1.5,5,.8, 3.2,6.6,1.2, .32,.12,24,-2,0], [1.6,5.1,.8, 2.4,6.4,-.2, 2.9,7.8,-.8, .22,.10,16,7,.52],
  [2.3,5.8,1, 3.4,5.7,1.8, 4.1,5.9,2.2, .16,.10,10,7,.74], [0,3.3,0, .5,4.7,-1.5, 1.1,6.1,-2.5, .28,.12,18,-2,0], [.6,4.8,-1.5, -.4,5.7,-2.2, -.9,6.5,-2.5, .17,.10,10,10,.55]];
const STAG = [
  [-.9,.15,.2, -.4,.35,.1, 0,.7,0, .18,.36,7,-1,0], [.8,.15,-.4, .3,.35,-.2, 0,.7,0, .18,.36,7,-1,0], [0,.25,0, -.25,1.5,.1, .15,2.7,-.15, .44,.34,14,-1,0],
  [.15,2.6,-.15, 1.4,3.6,.5, 2.6,4.7,.9, .26,.11,18,-2,0], [1.2,3.5,.4, .9,4.4,-.4, .7,5.1,-.8, .18,.10,10,3,.45], [.05,2.4,-.1, -.8,3,-.6, -1.2,3.5,-.9, .24,.16,9,-2,0]];
const TRUNK = [
  [-2.8,.34,0, 0,.30,.26, 2.9,.22,-.12, .44,.24,24,-1,0], [-2.7,.38,0, -3.3,1.05,.5, -3.7,1.6,.75, .24,.11,11,-2,0], [-2.7,.38,0, -3.2,.85,-.6, -3.6,1.3,-1, .22,.11,10,-2,0],
  [1.5,.28,.05, 2.3,.82,.8, 3,1.35,1.3, .18,.10,12,-2,0], [2.4,.24,-.05, 3.2,.28,-.7, 3.9,.22,-1.1, .16,.10,10,-2,0]];
// the two proposed: a slim pole (a young tree that died among the others) is new; the old giant is the sentinel half as big again, its wood too
const POLE = [
  [-.5,.12,.2, -.2,.25,.1, 0,.5,0, .12,.24,5,-1,0], [.5,.12,-.1, .2,.25,0, 0,.5,0, .12,.24,5,-1,0], [0,.2,0, .3,2.9,-.15, -.1,5.6,.2, .27,.12,26,-1,0],
  [.1,3.1,0, .7,3.7,.3, 1.1,4.5,.4, .14,.10,8,-2,0], [0,4.2,.1, -.5,4.7,-.3, -.8,5.3,-.5, .13,.10,7,-2,0]];
const FORMS = {
  sentinel: { limbs: SENTINEL, big: 1, thick: 1 }, stag: { limbs: STAG, big: 1, thick: 1 }, trunk: { limbs: TRUNK, big: 1, thick: 1, lies: true },
  giant: { limbs: SENTINEL, big: 1.62, thick: 1.5 }, pole: { limbs: POLE, big: 1, thick: 1 } };

/** A tree's quarter-block cells (a Set of x,y,z packed), as the game grows it from a seed. */
function grown(form, seed) {
  const F = FORMS[form], r = mulberry(seed), scale = (0.86 + 0.3 * r()) * F.big, tall = 0.92 + 0.18 * r(), yaw = r() * 2 * Math.PI, ca = Math.cos(yaw), sa = Math.sin(yaw), mirror = r() < .5 ? 1 : -1;
  const leaning = r() * 2 * Math.PI, lean = F.lies ? 0 : 0.09 * r(), lx = Math.cos(leaning) * lean, lz = Math.sin(leaning) * lean, a = r() * 2 * Math.PI, b = r() * 2 * Math.PI, sway = 0.3 * r();
  const bend = (x, y, z) => {
    z *= mirror;
    const far = F.lies ? x : y, part = sway * Math.min(1, Math.abs(far) / 3);
    const sx = F.lies ? 0 : part * Math.sin(far * 2 * Math.PI / 5.5 + a), sz = part * Math.sin(far * 2 * Math.PI / 5.5 + b);
    x += sx + lx * y; z += sz + lz * y;
    return [0.5 + (x * ca - z * sa) * scale, y * scale * (F.lies ? 1 : tall), 0.5 + (x * sa + z * ca) * scale];
  };
  const left = [], cells = new Set();
  F.limbs.forEach((l, i) => {
    const roll = r(), snap = 0.35 + 0.5 * r(), on = l[12], along = l[13];
    left[i] = on === -1 ? 1 : on >= 0 && left[on] < along + 0.05 ? 0 : roll < 0.3 ? snap : 1;
    if (left[i] > 0) lay(cells, l, left[i], bend, F);
  });
  return cells;
}
const pack = (x, y, z) => (x + 64) * 65536 + (y + 16) * 256 + z + 64;
function lay(cells, l, left, bend, F) {
  const p0 = bend(l[0], l[1], l[2]), p1 = bend(l[3], l[4], l[5]), p2 = bend(l[6], l[7], l[8]), steps = Math.ceil(l[11] * F.big * 1.6); // (finer than the page's, so a stretched limb never breaks; the game joins them itself)
  let last = null;
  const cube = (x, y, z, n) => {
    const h = Math.floor(n / 2);
    for (let i = 0; i < n; i++) for (let j = Math.max(0, h - y); j < n; j++) for (let k = 0; k < n; k++) cells.add(pack(x - h + i, y - h + j, z - h + k));
  };
  for (let i = 0; i <= steps; i++) {
    const t = i / steps, o = 1 - t;
    if (t > left) return;
    const at = [0, 1, 2].map(k => Math.floor((o * o * p0[k] + 2 * o * t * p1[k] + t * t * p2[k]) * 4 + 0.5));
    const n = Math.max(1, Math.floor((l[9] + (l[10] - l[9]) * t) * F.thick * 2 / 0.25 + 0.5));
    if (last) {
      const dx = at[0] - last[0], dy = at[1] - last[1], dz = at[2] - last[2];
      if ((dx ? 1 : 0) + (dy ? 1 : 0) + (dz ? 1 : 0) >= 2) {
        cube(last[0] + dx, last[1], last[2], n);
        if (dy && dz) cube(last[0] + dx, last[1] + dy, last[2], n);
      }
    }
    cube(at[0], at[1], at[2], n);
    last = at;
  }
}
const LOOKS = 14; // how many different trees of each form the page grows (the game: every one its own)
const TREES = {};
for (const f in FORMS) TREES[f] = Array.from({ length: LOOKS }, (_, i) => {
  const cells = grown(f, 7919 * (i + 1) + f.length * 104729);
  let reach = 0, high = 0; const blocks = new Set();
  for (const c of cells) {
    const x = Math.floor(c / 65536) - 64, y = (Math.floor(c / 256) & 255) - 16, z = (c & 255) - 64;
    reach = Math.max(reach, Math.abs(x / 4 - .5), Math.abs(z / 4 - .5)); high = Math.max(high, (y + 1) / 4);
    blocks.add((x >> 2) + ',' + (y >> 2) + ',' + (z >> 2));
  }
  return { form: f, cells, reach, high, blocks: blocks.size };
});

/** The land of the page: the old river's bed winds through, dried pans lie about, some boulders. */
const riverX = z => 13 * Math.sin(z / 31) + 7 * Math.sin(z / 13 + 2) - 8;
const offRiver = (x, z) => Math.abs(x - riverX(z)) / Math.hypot(1, (riverX(z + 1) - riverX(z - 1)) / 2);
const PANS = [[46, -30, 9], [-62, 34, 11], [30, 62, 7], [-50, -66, 8], [84, 40, 8]];
const inPan = (x, z) => Math.max(...PANS.map(([px, pz, r]) => r * (0.86 + 0.28 * noise2(x, z, 5, 311)) - Math.hypot(x - px, z - pz)));
const BOULDERS = [[-24, 14, 'large'], [20, -14, 'med'], [58, 8, 'large'], [-40, -34, 'med'], [8, 44, 'large'], [-78, -10, 'large'], [72, -62, 'med'], [-14, -74, 'large'], [40, 92, 'med'], [-92, 70, 'large'], [94, -16, 'med']];

/**
 * How thick the forest stands at a column, 0 to 1: stands and thinner places by one slow noise, nothing in the old bed or on a pan.
 * The same number would do in the game, with the flats' own 40-block edge in it.
 */
function thick(x, z, plan) {
  if (offRiver(x, z) < plan.bed || inPan(x, z) > -2.5) return 0;
  const n = 0.7 * noise2(x, z, 46, 401) + 0.3 * noise2(x, z, 19, 433);
  return plan.even + (1 - plan.even) * smoothstep(0.36, 0.56, n);
}

/**
 * The trees: two sieves of places, the big ones first (one to a square of so many blocks, jittered), then the small ones in the
 * squares between. A place gives way to any place of a higher roll it would touch, and a small one to every big one: so each can
 * be judged from the places round it alone, in any order, as new land is made chunk by chunk.
 */
function plant(plan) {
  const places = [];
  plan.sieves.forEach((s, rank) => {
    const n = Math.ceil(HALF / s.cell) + 1;
    for (let i = -n; i <= n; i++) for (let k = -n; k <= n; k++) {
      const x = Math.floor((i + .5 + s.jitter * (hash2(i, k, 11 + rank * 50) - .5)) * s.cell), z = Math.floor((k + .5 + s.jitter * (hash2(i, k, 12 + rank * 50) - .5)) * s.cell);
      if (Math.abs(x) > HALF - 1 || Math.abs(z) > HALF - 1) continue;
      let roll = hash2(i, k, 13 + rank * 50), form = null;
      for (const f in s.mix) { if ((roll -= s.mix[f]) < 0) { form = f; break; } }
      if (!form || hash2(i, k, 14 + rank * 50) > thick(x, z, plan) * s.share) continue;
      if (BOULDERS.some(([bx, bz]) => Math.hypot(bx - x, bz - z) < 5)) continue;
      places.push({ x, z, form, look: Math.floor(hash2(i, k, 15 + rank * 50) * LOOKS), rank, roll: hash2(i, k, 16 + rank * 50) });
    }
  });
  const reach = p => p.form === 'trunk' ? 3.2 : TREES[p.form][p.look].reach;
  return places.filter(p => !places.some(o => o !== p && (o.rank < p.rank || o.rank === p.rank && o.roll > p.roll)
      && Math.hypot(o.x - p.x, o.z - p.z) < plan.touch * (reach(p) + reach(o)) + 0.6));
}

const PLANS = {
  today: { name: 'Today', bed: 5, even: 1, touch: 1, sieves: [{ cell: 34, jitter: .9, share: .72, mix: { sentinel: .4, stag: .28, trunk: .32 } }] },
  open: { name: 'Open forest', bed: 6, even: .35, touch: 1, sieves: [{ cell: 14, jitter: .75, share: .8, mix: { giant: .08, sentinel: .72, trunk: .2 } }, { cell: 11, jitter: .9, share: .6, mix: { stag: .6, pole: .4 } }] },
  forest: { name: 'Dead forest', bed: 5.5, even: .3, touch: .74, sieves: [{ cell: 8.5, jitter: .75, share: 1, mix: { giant: .1, sentinel: .68, trunk: .22 } }, { cell: 5.5, jitter: .9, share: .95, mix: { stag: .5, pole: .5 } }] },
  thicket: { name: 'Thick', bed: 5, even: .8, touch: .62, sieves: [{ cell: 7.5, jitter: .7, share: 1, mix: { giant: .12, sentinel: .7, trunk: .18 } }, { cell: 4.5, jitter: .9, share: 1, mix: { stag: .5, pole: .5 } }] },
};
`;
const NOISE = between('function hash2(', 'let meshBuf = null');

// ---------------------------------------------------------------- the page
const PAGE = `<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>The Dead Forest</title>
<meta name="claude:search" content="A walk through a forest of bleached dead trees on bare buff ground, drawn in Minecraft blocks. Buttons switch between four thicknesses, from today's scattered trees to a thick wood, and between four viewpoints; drag to look round, keys or a button to walk.">
<style>
  :root { color-scheme: light; --ink: #2e2a24; --paper: #f3ebdb; --line: #cbbc9f; --mark: #8a4b22; }
  html, body { margin: 0; height: 100%; background: #e8dcc0; color: var(--ink); font: 15px/1.45 "Segoe UI", system-ui, sans-serif; overflow: hidden; }
  canvas { position: fixed; inset: 0; width: 100vw; height: 100vh; display: block; touch-action: none; cursor: grab; }
  .bar { position: fixed; left: 12px; right: 12px; display: flex; flex-wrap: wrap; gap: 6px; align-items: center; pointer-events: none; }
  .bar > * { pointer-events: auto; }
  #top { top: 12px; } #bottom { bottom: 12px; }
  button { font: inherit; padding: 8px 14px; min-height: 44px; border: 1px solid var(--line); border-radius: 6px; background: var(--paper); color: var(--ink); cursor: pointer; }
  button[aria-pressed=true] { background: var(--mark); border-color: var(--mark); color: #fff; }
  button:focus-visible { outline: 3px solid #2b6cb0; outline-offset: 2px; }
  #said { background: var(--paper); border: 1px solid var(--line); border-radius: 6px; padding: 8px 12px; max-width: 62ch; }
  #said b { font-weight: 600; }
  .gap { flex-basis: 100%; height: 0; }
</style></head><body>
<canvas id="glcanvas" aria-label="The dead forest, drag to look round, W A S D or the arrow keys to walk"></canvas>
<div class="bar" id="top"></div>
<div class="bar" id="bottom"><div id="said"></div><span class="gap"></span></div>
<div hidden><div id="swatch-strip"></div><div id="palette-hexes"></div></div>
<script>
${between('const LUM_GRASS_TOP', '// =============================================================================\n// 3. WEBGL SETUP')}
const canvas = document.getElementById('glcanvas');
const gl = canvas.getContext('webgl', { antialias: true, alpha: false, preserveDrawingBuffer: true });
const VS = \`attribute vec3 aPos; attribute vec3 aNorm; attribute vec2 aUV; attribute float aTint; uniform mat4 uMVP; uniform vec3 uCam; uniform vec3 uAt;
varying vec2 vUV; varying vec3 vN; varying float vT; varying float vD; void main(){ vec3 p = aPos + uAt; gl_Position = uMVP * vec4(p, 1.0); vUV = aUV; vN = aNorm; vT = aTint; vD = length(p - uCam); }\`;
// (the sides shaded as Minecraft shades a block's: top 1, north and south 0.8, east and west 0.6, under 0.5)
const FS = \`precision mediump float; uniform sampler2D uTex; uniform vec3 uFog; varying vec2 vUV; varying vec3 vN; varying float vT; varying float vD;
void main(){ vec4 t = texture2D(uTex, vUV); if (t.a < 0.5) discard; float s = vN.y > 0.5 ? 1.0 : vN.y < -0.5 ? 0.55 : abs(vN.z) > 0.5 ? 0.84 : 0.68;
float f = clamp((vD - 45.0) / 115.0, 0.0, 1.0); gl_FragColor = vec4(mix(t.rgb * vT * s, uFog, 0.92 * f * f * (3.0 - 2.0 * f)), 1.0); }\`;
${between('const SKY_VS', 'const prog = makeProg')}
${between('function mat4Persp', '// =============================================================================\n// 4. ATLAS')}
const state = { ground: 'buff', bark: 'bone' };
${between('const ATLAS_COLS', '// =============================================================================\n// 5. NOISE')}
${NOISE}
${FOREST}
const prog = makeProg(VS, FS), skyProg = makeProg(SKY_VS, SKY_FS);
const buffer = v => { const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, v, gl.STATIC_DRAW); return { b, n: v.length / 9 }; };
const skyBuf = buffer(new Float32Array([-1, -1, 1, -1, -1, 1, 1, 1])).b;
rebuildAtlas();

function quad(v, p, n, uv, tint, rot = 0) {
  const q = [[uv[0], uv[3]], [uv[2], uv[3]], [uv[2], uv[1]], [uv[0], uv[1]]];
  for (const i of [0, 1, 2, 0, 2, 3]) v.push(p[i][0], p[i][1], p[i][2], n[0], n[1], n[2], q[(i + rot) & 3][0], q[(i + rot) & 3][1], tint);
}
function box(v, x0, y0, z0, x1, y1, z1, top, side, tint = 1, rot = 0) {
  const T = atlasSlots[top], S = atlasSlots[side];
  quad(v, [[x0, y1, z1], [x1, y1, z1], [x1, y1, z0], [x0, y1, z0]], [0, 1, 0], T, tint, rot);
  quad(v, [[x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1]], [0, 0, 1], S, tint);
  quad(v, [[x1, y0, z0], [x0, y0, z0], [x0, y1, z0], [x1, y1, z0]], [0, 0, -1], S, tint);
  quad(v, [[x1, y0, z1], [x1, y0, z0], [x1, y1, z0], [x1, y1, z1]], [1, 0, 0], S, tint);
  quad(v, [[x0, y0, z0], [x0, y0, z1], [x0, y1, z1], [x0, y1, z0]], [-1, 0, 0], S, tint);
}
/** A tree's drawn faces: each quarter cube's open sides, the bark twice as fine as Neon's picture, as the game draws it. */
function mesh(cells) {
  const v = [], S = atlasSlots.bark_side, T = atlasSlots.bark_top, part = (uv, i, j) => {
    const w = (uv[2] - uv[0]) / 2, h = (uv[3] - uv[1]) / 2, a = ((i % 2) + 2) % 2, b = ((j % 2) + 2) % 2;
    return [uv[0] + a * w, uv[1] + b * h, uv[0] + (a + 1) * w, uv[1] + (b + 1) * h];
  };
  for (const c of cells) {
    const x = Math.floor(c / 65536) - 64, y = (Math.floor(c / 256) & 255) - 16, z = (c & 255) - 64, q = .25;
    const x0 = x * q, y0 = y * q, z0 = z * q, x1 = x0 + q, y1 = y0 + q, z1 = z0 + q, has = (i, j, k) => cells.has(pack(x + i, y + j, z + k)), t = .96 + (Math.abs(x + 7 * y + 3 * z) % 5) * .014;
    if (!has(0, 1, 0)) quad(v, [[x0, y1, z1], [x1, y1, z1], [x1, y1, z0], [x0, y1, z0]], [0, 1, 0], part(T, x, z), t);
    if (!has(0, -1, 0) && y > 0) quad(v, [[x0, y0, z0], [x1, y0, z0], [x1, y0, z1], [x0, y0, z1]], [0, -1, 0], part(T, x, z), t);
    if (!has(0, 0, 1)) quad(v, [[x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1]], [0, 0, 1], part(S, x, -y), t);
    if (!has(0, 0, -1)) quad(v, [[x1, y0, z0], [x0, y0, z0], [x0, y1, z0], [x1, y1, z0]], [0, 0, -1], part(S, -x, -y), t);
    if (!has(1, 0, 0)) quad(v, [[x1, y0, z1], [x1, y0, z0], [x1, y1, z0], [x1, y1, z1]], [1, 0, 0], part(S, -z, -y), t);
    if (!has(-1, 0, 0)) quad(v, [[x0, y0, z0], [x0, y0, z1], [x0, y1, z1], [x0, y1, z0]], [-1, 0, 0], part(S, z, -y), t);
  }
  return buffer(new Float32Array(v));
}
for (const f in TREES) for (const t of TREES[f]) t.mesh = mesh(t.cells);

function tuft(v, x, z, seed) {
  for (const a of [.785, -.785, .39, -.39]) {
    const c = Math.cos(a + seed * 6), s = Math.sin(a + seed * 6), cx = x + .5, cz = z + .5, uv = atlasSlots.tuft_sparse, w = .52;
    quad(v, [[cx - c * w, 0, cz - s * w], [cx + c * w, 0, cz + s * w], [cx + c * w, 1, cz + s * w], [cx - c * w, 1, cz - s * w]], [0, 1, 0], uv, .96 + seed * .08);
  }
}
/** The ground and everything small on it, for one plan (its tufts and old wood stand round its own trees). */
function ground(trees) {
  const v = [], cover = new Set(), near = (x, z, r) => { for (let i = -r; i <= r; i++) for (let k = -r; k <= r; k++) if (cover.has((x + i) * 1000 + z + k)) return true; return false; };
  for (const t of trees) cover.add(t.x * 1000 + t.z);
  for (const [x, z] of BOULDERS) for (let i = -1; i <= 1; i++) for (let k = -1; k <= 1; k++) cover.add((x + i) * 1000 + z + k);
  for (let x = -HALF; x < HALF; x++) for (let z = -HALF; z < HALF; z++) {
    const pan = inPan(x, z), bed = offRiver(x, z), r = hash2(x, z, 11), y = 0;
    let kind = 'flat', tint = .985 + r * .03;
    if (pan > 0) { kind = 'cracked'; tint *= 1.17; }
    else if (bed < 3.4 + 1.6 * noise2(x, z, 4, 91)) kind = noise2(x, z, 5, 92) > .5 ? 'grit' : 'cracked';
    else if (noise2(x + 5, z - 3, 6.5, 59) > .6) kind = 'dust';
    else if (noise2(x, z, 8, 41) > .56) kind = 'cracked';
    else if (noise2(x - 4, z + 6, 4.6, 73) > .72) kind = 'grit';
    quad(v, [[x, y, z + 1], [x + 1, y, z + 1], [x + 1, y, z], [x, y, z]], [0, 1, 0], atlasSlots[kind], tint, Math.floor(r * 4));
    if (pan < -1 && !cover.has(x * 1000 + z)) {
      if (near(x, z, 2) ? hash2(x, z, 83) < .07 : hash2(x, z, 83) < .0025) tuft(v, x, z, r);
      else if (near(x, z, 3) && hash2(x, z, 84) < .022) { // a broken bough or a curl of bark at a tree's foot
        const l = .5 + .6 * r, w = .18, s = hash2(x, z, 85) < .5;
        box(v, x + .2, 0, z + .3, x + .2 + (s ? l : w), .16, z + .3 + (s ? w : l), 'bark_top', 'bark_side');
      }
    }
  }
  for (const [x, z, size] of BOULDERS) {
    const w = size === 'large' ? 3.25 : 2.25, d = size === 'large' ? 2.75 : 2, h = size === 'large' ? 1.25 : .75;
    box(v, x - w / 2, 0, z - d / 2, x + w / 2, h, z + d / 2, 'stone_top', 'stone_side', .9);
    box(v, x - w / 2 + .5, h, z - d / 2 + .5, x + w / 2 - .25, h + .75, z + d / 2 - .5, 'stone_top', 'stone_top', .94);
  }
  quad(v, [[-1500, -.4, 1500], [1500, -.4, 1500], [1500, -.4, -1500], [-1500, -.4, -1500]], [0, 1, 0], atlasSlots.flat, 1); // (the haze past the page's edge)
  return buffer(new Float32Array(v));
}

const made = {};
function forest(key) {
  if (!made[key]) { const trees = plant(PLANS[key]); made[key] = { trees, ground: ground(trees) }; }
  return made[key];
}
// ---------------------------------------------------------------- walking about
const VIEWS = { wood: { name: 'In the wood', x: -36, z: 25, yaw: .5, pitch: .03, y: 1.62 }, bed: { name: 'Down the old river', x: riverX(62), z: 62, yaw: 0.06, pitch: .03, y: 1.62 },
  pan: { name: 'From a dried pan', x: 46, z: -27, yaw: 2.2, pitch: .04, y: 1.62 }, above: { name: 'From above', x: -4, z: 74, yaw: 0, pitch: -.62, y: 38 } };
let plan = 'forest', view = 'wood', eye = { ...VIEWS.wood }, dirty = true;
const upper = document.getElementById('top'), lower = document.getElementById('bottom');
const button = (bar, label, on, pressed) => { const b = document.createElement('button'); b.textContent = label; b.onclick = on; b.check = () => b.setAttribute('aria-pressed', pressed()); bar.append(b); return b; };
const buttons = [...Object.keys(PLANS).map(k => button(upper, PLANS[k].name, () => { plan = k; sync(); }, () => plan === k)),
  ...Object.keys(VIEWS).map(k => button(lower, VIEWS[k].name, () => { view = k; eye = { ...VIEWS[k] }; sync(); }, () => view === k))];
const walk = button(lower, 'Hold to walk', () => {}, () => false);
walk.addEventListener('pointerdown', () => keys.w = true);
for (const e of ['pointerup', 'pointerleave', 'pointercancel']) walk.addEventListener(e, () => keys.w = false);
function sync() {
  buttons.forEach(b => b.check());
  const t = forest(plan).trees, stands = t.filter(p => p.form !== 'trunk').length, every = Math.sqrt(SIZE * SIZE / t.length);
  document.getElementById('said').innerHTML = '<b>' + PLANS[plan].name + ':</b> one tree to about ' + every.toFixed(0) + ' by ' + every.toFixed(0) + ' blocks, ' + (t.length / SIZE / SIZE * 256).toFixed(1) + ' a chunk, '
    + Math.round(100 - 100 * stands / t.length) + ' in 100 lying. Drag to look round, W A S D or the button to walk.';
  dirty = true;
}
let drag = null; const keys = {};
canvas.addEventListener('pointerdown', e => { drag = [e.clientX, e.clientY]; canvas.setPointerCapture(e.pointerId); });
canvas.addEventListener('pointerup', () => drag = null);
canvas.addEventListener('pointermove', e => { if (!drag) return; eye.yaw += (e.clientX - drag[0]) * .004; eye.pitch = Math.max(-1.5, Math.min(1.5, eye.pitch + (e.clientY - drag[1]) * .004)); drag = [e.clientX, e.clientY]; dirty = true; });
addEventListener('keydown', e => keys[e.key.toLowerCase()] = true); addEventListener('keyup', e => keys[e.key.toLowerCase()] = false); addEventListener('resize', () => dirty = true);
const at = n => gl.getAttribLocation(prog, n), un = n => gl.getUniformLocation(prog, n), A = ['aPos', 'aNorm', 'aUV', 'aTint'].map(at), U = { mvp: un('uMVP'), cam: un('uCam'), at: un('uAt'), fog: un('uFog') };
const sky = { p: gl.getAttribLocation(skyProg, 'aPos'), top: gl.getUniformLocation(skyProg, 'uSkyTop'), low: gl.getUniformLocation(skyProg, 'uSkyHoriz'), pitch: gl.getUniformLocation(skyProg, 'uPitch') };
function draw(m, x, z) {
  gl.bindBuffer(gl.ARRAY_BUFFER, m.b);
  [[3, 0], [3, 12], [2, 24], [1, 32]].forEach(([n, o], i) => gl.vertexAttribPointer(A[i], n, gl.FLOAT, false, 36, o));
  gl.uniform3f(U.at, x, 0, z);
  gl.drawArrays(gl.TRIANGLES, 0, m.n);
}
let then = performance.now();
function frame(now) {
  const dt = Math.min(.05, (now - then) / 1000), go = (keys.w || keys.arrowup ? 1 : 0) - (keys.s || keys.arrowdown ? 1 : 0), side = (keys.d || keys.arrowright ? 1 : 0) - (keys.a || keys.arrowleft ? 1 : 0); then = now;
  if (go || side) {
    const s = (eye.y > 3 ? 18 : 5.6) * dt, c = Math.cos(eye.yaw), n = Math.sin(eye.yaw);
    eye.x = Math.max(8 - HALF, Math.min(HALF - 8, eye.x + (-n * go + c * side) * s)); eye.z = Math.max(8 - HALF, Math.min(HALF - 8, eye.z + (-c * go - n * side) * s)); dirty = true;
  }
  if (dirty) { dirty = false; picture(); }
  requestAnimationFrame(frame);
}
function picture() {
  const dpr = Math.min(devicePixelRatio || 1, 2), w = Math.round(innerWidth * dpr), h = Math.round(innerHeight * dpr), gp = GROUND_PALETTES.buff, f = forest(plan);
  if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
  gl.viewport(0, 0, w, h); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT); gl.disable(gl.DEPTH_TEST);
  gl.useProgram(skyProg); gl.bindBuffer(gl.ARRAY_BUFFER, skyBuf); gl.enableVertexAttribArray(sky.p); gl.vertexAttribPointer(sky.p, 2, gl.FLOAT, false, 0, 0);
  gl.uniform3fv(sky.top, gp.skyTop); gl.uniform3fv(sky.low, gp.skyHoriz); gl.uniform1f(sky.pitch, eye.pitch * -1); gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
  gl.enable(gl.DEPTH_TEST); gl.useProgram(prog);
  const look = [eye.x - Math.sin(eye.yaw) * Math.cos(eye.pitch), eye.y + Math.sin(eye.pitch), eye.z - Math.cos(eye.yaw) * Math.cos(eye.pitch)];
  gl.uniformMatrix4fv(U.mvp, false, mat4Mul(mat4Persp(70 * Math.PI / 180, w / h, .1, 2200), mat4Look([eye.x, eye.y, eye.z], look, [0, 1, 0])));
  gl.uniform3f(U.cam, eye.x, eye.y, eye.z); gl.uniform3fv(U.fog, gp.fog); gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, glTex);
  A.forEach(a => gl.enableVertexAttribArray(a));
  draw(f.ground, 0, 0);
  for (const t of f.trees) draw(TREES[t.form][t.look].mesh, t.x, t.z);
}
const asked = new URLSearchParams(location.hash.slice(1));
if (PLANS[asked.get('plan')]) plan = asked.get('plan');
if (VIEWS[asked.get('view')]) { view = asked.get('view'); eye = { ...VIEWS[view] }; }
sync(); requestAnimationFrame(frame);
</script></body></html>
`;
const out = path.join(root, 'references/dead_forest_look.html');
fs.writeFileSync(out, PAGE);
console.log(out, Math.round(fs.statSync(out).size / 1024) + ' KB');

// ---------------------------------------------------------------- what stands in each, and what it would weigh in the game
const { PLANS, TREES, plant, SIZE } = new Function(NOISE + FOREST + '\nreturn { PLANS, TREES, plant, SIZE };')();
console.log('form: blocks of wood, height, reach (middle of ' + TREES.sentinel.length + ')');
const mid = a => a.sort((x, y) => x - y)[a.length >> 1];
for (const f in TREES) console.log('  ' + f.padEnd(9), mid(TREES[f].map(t => t.blocks)), mid(TREES[f].map(t => t.high)).toFixed(1), mid(TREES[f].map(t => t.reach)).toFixed(1));
for (const k in PLANS) {
  const trees = plant(PLANS[k]), count = {}, blocks = trees.reduce((s, t) => s + TREES[t.form][t.look].blocks, 0), chunks = SIZE * SIZE / 256;
  trees.forEach(t => count[t.form] = (count[t.form] || 0) + 1);
  const gaps = trees.map(t => Math.min(...trees.filter(o => o !== t).map(o => Math.hypot(o.x - t.x, o.z - t.z))));
  console.log(PLANS[k].name.padEnd(12), trees.length, 'trees, one to', Math.sqrt(SIZE * SIZE / trees.length).toFixed(1), 'blocks;', (trees.length / chunks).toFixed(2), 'a chunk;', Math.round(blocks / chunks), 'blocks of wood a chunk;',
    'nearest neighbour middle', mid(gaps.slice()).toFixed(1), 'least', Math.min(...gaps).toFixed(1), JSON.stringify(count));
}

const i = process.argv.indexOf('--shots');
if (i > 0) {
  const to = path.resolve(process.argv[i + 1]), edge = ['C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', 'C:/Program Files/Google/Chrome/Application/chrome.exe'].find(fs.existsSync);
  fs.mkdirSync(to, { recursive: true });
  for (const p of (process.argv[i + 2] || Object.keys(PLANS).join(',')).split(',')) for (const v of (process.argv[i + 3] || 'wood,bed,pan,above').split(',')) {
    const file = path.join(to, p + '_' + v + '.png');
    execFileSync(edge, ['--headless=new', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist', '--hide-scrollbars', '--force-device-scale-factor=1',
      '--user-data-dir=' + path.join(to, 'profile'), '--window-size=1280,720', '--virtual-time-budget=15000', '--screenshot=' + file, 'file:///' + out.replace(/\\/g, '/') + '#plan=' + p + '&view=' + v], { stdio: 'ignore', timeout: 180000 });
    console.log(file);
  }
}
