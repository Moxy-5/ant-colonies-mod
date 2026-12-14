// The dead forest of the deadwood flats as a model viewer, before anything is built (docs/plans/deadwood-flats.md, "The dead
// forest"; the user, 2026-12-14: "I honestly want it to be a forest of dead trees", then "make a model viewer of a chunk of forest and
// give me a slider on the exact range of trees"):
//
//     node tools/dead_forest_look.js            writes references/dead_forest_look.html and prints what a few ranges come to
//     node tools/dead_forest_look.js --shots <folder> ["min=1&max=6&size=5" ...]      pictures with no window (Edge), one a view asked for
//                                                     (size: ends, 3, 5 or 9 chunks; stand=1: from a player's eye)
//
// The page: Neon's approved ground and bark paint (taken out of references/deadwood_flats/neon_intro_and_trees.html as it runs), the
// game's own three leadwoods (LeadwoodShape.grown, copied here: lean, sway, mirror, snapped boughs), two new sizes that are only a
// proposal (an old giant and a slim pole). Every chunk holds exactly as many trees as its place in the range says: the thinnest chunk
// the slider's lower number, the thickest its upper one, the others every number between alike often. Moving the slider only adds or
// takes away trees, it never moves the others. (The first page, four fixed thicknesses with the old river and the pans: git b37ebac7.)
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

const MOST = 12; // trees in a chunk, the slider's end
const MIX = { giant: .05, sentinel: .30, stag: .19, pole: .33, trunk: .13 }, FIRST = { giant: .10, sentinel: .56, stag: .20, trunk: .14 }; // (a chunk's first tree is never a slim pole)
const TOUCH = .74; // how near two trees stand, 1: their boughs just meet

/**
 * The trees of a patch so many chunks across, each chunk's own list of {@link MOST}, the first of it planted first; the patch goes round
 * at its edges, so that it can be laid beside itself. A place is the first of 40 throws that is clear of the chunk's trees before it and
 * of the first tree of each chunk beside it, so every chunk can plant its own, in any order, and always its whole number.
 */
function lists(across, seed) {
  const size = 16 * across, chunks = Array.from({ length: across * across }, () => []), wrap = d => { d = Math.abs(d) % size; return Math.min(d, size - d); };
  for (let i = 0; i < MOST; i++) for (let c = 0; c < chunks.length; c++) {
    const r = mulberry(seed * 7907 + c * 131 + i * 17389 + across), cx = c % across, cz = Math.floor(c / across);
    let roll = r(), form = 'sentinel';
    for (const f in (i ? MIX : FIRST)) if ((roll -= (i ? MIX : FIRST)[f]) < 0) { form = f; break; }
    const look = Math.floor(r() * LOOKS), reach = form === 'trunk' ? 3.2 : TREES[form][look].reach, near = new Set();
    for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) near.add((cx + dx + across) % across + across * ((cz + dz + across) % across));
    const others = i ? [...near].flatMap(k => k === c ? chunks[c] : chunks[k].slice(0, 1)) : [], edge = i ? 1 : 3;
    let best = null, most = -1;
    for (let t = 0; t < 40 && most < 1; t++) {
      const x = cx * 16 + edge + Math.floor(r() * (16 - 2 * edge)), z = cz * 16 + edge + Math.floor(r() * (16 - 2 * edge));
      let room = 1;
      for (const o of others) room = Math.min(room, Math.hypot(wrap(o.x - x), wrap(o.z - z)) / (TOUCH * (reach + o.reach) + .6));
      if (room > most) { most = room; best = [x, z]; }
    }
    chunks[c].push({ x: best[0], z: best[1], form, look, reach, dice: Math.floor(r() * 1e9) });
  }
  return chunks;
}
/** How many trees each chunk of a patch holds: ranked by a slow noise (thick stands, thin places), every number of the range alike often. */
function counts(across, seed, min, max, today) {
  const n = across * across, value = i => noise2(i % across + seed * 37, Math.floor(i / across) - seed * 53, 2.1, 401) + .25 * hash2(i, seed, 402), out = new Array(n);
  if (today) return out.fill(0).map((_, i) => hash2(i, seed, 403) < .14 ? 1 : 0); // (one tree to 42 by 42 blocks, as counted on real land)
  Array.from({ length: n }, (_, i) => i).sort((i, j) => value(i) - value(j)).forEach((i, rank) => out[i] = n === 1 ? max : min + Math.floor(rank / n * (max - min + 1)));
  return out;
}
`;
const NOISE = between('function hash2(', 'let meshBuf = null');

// ---------------------------------------------------------------- the page
const PAGE = `<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>The Dead Forest</title>
<meta name="claude:search" content="A 3D model viewer of a patch of dead forest in Minecraft blocks: bleached leafless trees on bare buff ground. One slider with two handles sets the fewest and the most trees in a chunk; buttons change the size of the patch, stand you among the trees and plant another patch. Drag to turn, scroll to zoom.">
<style>
  :root { color-scheme: light; --ink: #2e2a24; --soft: #6b6153; --paper: #f3ebdb; --line: #cbbc9f; --mark: #8a4b22; }
  * { box-sizing: border-box; }
  html, body { margin: 0; height: 100%; }
  body { display: grid; grid-template-rows: minmax(0, 1fr) auto; background: var(--paper); color: var(--ink); font: 16px/1.4 "Segoe UI", system-ui, sans-serif; overflow: hidden; }
  #view { position: relative; min-height: 0; overflow: hidden; background: #e8dcc0; }
  canvas { position: absolute; inset: 0; width: 100%; height: 100%; display: block; touch-action: none; cursor: grab; }
  canvas:active { cursor: grabbing; }
  .tag { position: absolute; transform: translate(-50%, 0); background: var(--paper); border-radius: 6px; padding: 4px 10px; white-space: nowrap; pointer-events: none; }
  #panel { padding: 12px 16px 14px; border-top: 1px solid var(--line); }
  #panel > * { max-width: 1180px; margin-inline: auto; }
  #head { display: flex; flex-wrap: wrap; gap: 2px 18px; align-items: baseline; }
  output { font-size: 26px; font-weight: 650; line-height: 1.15; font-variant-numeric: tabular-nums; }
  #said { color: var(--soft); }
  .range { position: relative; height: 70px; }
  .range .track, .range .fill { position: absolute; top: 18px; height: 8px; border-radius: 4px; left: 14px; right: 14px; background: var(--line); }
  .range .fill { background: var(--mark); right: auto; }
  .range input { position: absolute; inset: 0 0 auto 0; width: 100%; height: 44px; margin: 0; background: none; appearance: none; -webkit-appearance: none; pointer-events: none; }
  .range input::-webkit-slider-runnable-track { background: none; height: 44px; }
  .range input::-webkit-slider-thumb { -webkit-appearance: none; pointer-events: auto; width: 28px; height: 28px; margin-top: 8px; border-radius: 50%; background: var(--paper); border: 4px solid var(--mark); cursor: ew-resize; }
  .range input::-moz-range-thumb { pointer-events: auto; width: 20px; height: 20px; border-radius: 50%; background: var(--paper); border: 4px solid var(--mark); cursor: ew-resize; }
  .range input:focus-visible { outline: none; } .range input:focus-visible::-webkit-slider-thumb { outline: 3px solid #2b6cb0; outline-offset: 2px; }
  .range i { position: absolute; top: 40px; width: 30px; margin-left: -15px; text-align: center; font-style: normal; font-size: 14px; color: var(--soft); font-variant-numeric: tabular-nums; }
  #tools { display: flex; flex-wrap: wrap; gap: 8px 18px; }
  .set { display: flex; flex-wrap: wrap; gap: 6px; align-items: center; }
  button, label { font: inherit; padding: 8px 13px; min-height: 44px; border: 1px solid var(--line); border-radius: 6px; background: #fbf6ea; color: var(--ink); cursor: pointer; display: inline-flex; align-items: center; gap: 8px; }
  button[aria-pressed=true] { background: var(--mark); border-color: var(--mark); color: #fff; }
  button:focus-visible, label:focus-within { outline: 3px solid #2b6cb0; outline-offset: 2px; }
  label input { width: 18px; height: 18px; accent-color: var(--mark); }
  @media (max-width: 700px) { #panel { padding: 10px 10px 12px; max-height: 58vh; overflow-y: auto; } output { font-size: 22px; } button, label { padding: 8px 10px; font-size: 15px; } }
</style></head><body>
<div id="view"><canvas id="glcanvas" aria-label="The patch of forest: drag to turn it, scroll to zoom, drag with the right button to move it"></canvas></div>
<div id="panel">
  <div id="head"><output id="range"></output><span id="said"></span></div>
  <div class="range" id="slider"><div class="track"></div><div class="fill" id="fill"></div>
    <input type="range" id="min" min="0" max="12" step="1" aria-label="Fewest trees in a chunk"><input type="range" id="max" min="0" max="12" step="1" aria-label="Most trees in a chunk"></div>
  <div id="tools"><div class="set" id="presets"></div><div class="set" id="sizes"></div><div class="set" id="more"></div></div>
</div>
<div hidden><div id="swatch-strip"></div><div id="palette-hexes"></div></div>
<script>
${between('const LUM_GRASS_TOP', '// =============================================================================\n// 3. WEBGL SETUP')}
const canvas = document.getElementById('glcanvas');
const gl = canvas.getContext('webgl', { antialias: true, alpha: false, preserveDrawingBuffer: true });
const VS = \`attribute vec3 aPos; attribute vec3 aNorm; attribute vec2 aUV; attribute float aTint; uniform mat4 uMVP; uniform vec3 uCam; uniform vec3 uAt;
varying vec2 vUV; varying vec3 vN; varying float vT; varying float vD; void main(){ vec3 p = aPos + uAt; gl_Position = uMVP * vec4(p, 1.0); vUV = aUV; vN = aNorm; vT = aTint; vD = length(p - uCam); }\`;
// (the sides shaded as Minecraft shades a block's: top 1, north and south 0.8, east and west 0.6, under 0.5)
const FS = \`precision mediump float; uniform sampler2D uTex; uniform vec3 uFog; uniform vec2 uHaze; varying vec2 vUV; varying vec3 vN; varying float vT; varying float vD;
void main(){ vec4 t = texture2D(uTex, vUV); if (t.a < 0.5) discard; float s = vN.y > 0.5 ? 1.0 : vN.y < -0.5 ? 0.55 : abs(vN.z) > 0.5 ? 0.84 : 0.68;
float f = clamp((vD - uHaze.x) / uHaze.y, 0.0, 1.0); gl_FragColor = vec4(mix(t.rgb * vT * s, uFog, f * f * (3.0 - 2.0 * f)), 1.0); }\`;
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
putTile('line', makeSolid('#7d6746'), 40); putTile('cloth', makeSolid('#2FA3A8'), 41);
gl.bindTexture(gl.TEXTURE_2D, glTex); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, atlasCanvas);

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
/** Bare ground from a corner, so many blocks square; with {@code sides} the edge of the slab under it. */
function ground(from, size, sides) {
  const v = [], to = from + size, kindAt = (x, z) => noise2(x + 5, z - 3, 6.5, 59) > .6 ? 'dust' : noise2(x, z, 8, 41) > .56 ? 'cracked' : noise2(x - 4, z + 6, 4.6, 73) > .72 ? 'grit' : 'flat';
  for (let x = from; x < to; x++) for (let z = from; z < to; z++) {
    const r = hash2(x, z, 11);
    quad(v, [[x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], [x, 0, z]], [0, 1, 0], atlasSlots[kindAt(x, z)], .985 + r * .03, Math.floor(r * 4));
  }
  if (sides) for (let i = from; i < to; i++) for (let y = 0; y > -2; y--) {
    const t = y ? .8 : .94;
    quad(v, [[i, y - 1, to], [i + 1, y - 1, to], [i + 1, y, to], [i, y, to]], [0, 0, 1], atlasSlots.dust, t); quad(v, [[i + 1, y - 1, from], [i, y - 1, from], [i, y, from], [i + 1, y, from]], [0, 0, -1], atlasSlots.dust, t);
    quad(v, [[to, y - 1, i + 1], [to, y - 1, i], [to, y, i], [to, y, i + 1]], [1, 0, 0], atlasSlots.dust, t); quad(v, [[from, y - 1, i], [from, y - 1, i + 1], [from, y, i + 1], [from, y, i]], [-1, 0, 0], atlasSlots.dust, t);
  }
  return buffer(new Float32Array(v));
}
function gridLines(across) {
  const v = [], h = 8 * across, w = .07;
  for (let i = 0; i <= across; i++) {
    const a = -h + 16 * i;
    quad(v, [[a - w, .02, h], [a + w, .02, h], [a + w, .02, -h], [a - w, .02, -h]], [0, 1, 0], atlasSlots.line, 1);
    quad(v, [[-h, .02, a + w], [h, .02, a + w], [h, .02, a - w], [-h, .02, a - w]], [0, 1, 0], atlasSlots.line, 1);
  }
  return buffer(new Float32Array(v));
}
/** A player, to see how big the trees are. */
const player = (() => {
  const v = [];
  box(v, -.24, 0, -.12, -.01, .72, .12, 'steve_pants', 'steve_pants'); box(v, .01, 0, -.12, .24, .72, .12, 'steve_pants', 'steve_pants'); box(v, -.25, .72, -.13, .25, 1.38, .13, 'cloth', 'cloth');
  box(v, -.45, .76, -.11, -.25, 1.36, .11, 'steve_skin', 'steve_skin'); box(v, .25, .76, -.11, .45, 1.36, .11, 'steve_skin', 'steve_skin'); box(v, -.23, 1.38, -.23, .23, 1.84, .23, 'steve_skin', 'steve_skin');
  return buffer(new Float32Array(v));
})();

// ---------------------------------------------------------------- the patch
const now = { min: 1, max: 6, today: false, size: '5', stand: false, seed: 1, giant: true, pole: true, lines: true };
const kept = {}, keep = (key, make) => kept[key] || (kept[key] = make());
const across = () => now.size === 'ends' ? 1 : +now.size;
let scene = null;
/** What stands where for the slider as it is: every tree from the patch's middle, what lies at their feet, and the open spot for the player. */
function build() {
  const n = across(), h = 8 * n, all = keep('lists' + n + '|' + now.seed, () => lists(n, now.seed)), trees = [], parts = [];
  if (now.size === 'ends') {
    parts.push([-13, 0, now.today ? 0 : now.min], [13, 0, now.today ? 1 : now.max]);
    for (const [ox, oz, many] of parts) for (const t of all[0].slice(0, many)) trees.push({ ...t, x: t.x - h + ox, z: t.z - h + oz, ox, oz });
  } else {
    parts.push([0, 0, 0]);
    counts(n, now.seed, now.min, now.max, now.today).forEach((many, c) => { for (const t of all[c].slice(0, many)) trees.push({ ...t, x: t.x - h, z: t.z - h, ox: 0, oz: 0 }); });
  }
  const v = [];
  for (const t of trees) {
    if (t.form === 'giant' && !now.giant) t.form = 'sentinel';
    if (t.form === 'pole' && !now.pole) t.form = 'stag';
    const r = mulberry(t.dice), off = () => (r() < .5 ? -1 : 1) * (1 + Math.floor(r() * 2));
    for (let i = 0; i < 4; i++) {
      const grass = i < 2, x = t.x + off(), z = t.z + off() * (r() < .3 ? 0 : 1), s = r(), yes = r() < (grass ? .55 : .3);
      if (!yes || x < t.ox - h || z < t.oz - h || x > t.ox + h - 1 || z > t.oz + h - 1) continue;
      if (grass) tuft(v, x, z, s); else box(v, x + .2, 0, z + .3, x + .2 + (s < .5 ? .5 + s : .18), .16, z + .3 + (s < .5 ? .18 : s), 'bark_top', 'bark_side');
    }
  }
  const spot = keep('spot' + n + '|' + now.seed, () => { // (clear of every tree the slider could add)
    let best = [0, 0], most = -1; const every = all.flat(), w = d => { d = Math.abs(d) % (2 * h); return Math.min(d, 2 * h - d); };
    for (let x = -10; x <= 10; x++) for (let z = -10; z <= 10; z++) {
      if (Math.abs(x) > h - 2 || Math.abs(z) > h - 2) continue;
      const room = Math.min(...every.map(t => Math.hypot(w(t.x - h + .5 - x), w(t.z - h + .5 - z)) - (t.form === 'trunk' ? 3 : 0))) - .04 * Math.hypot(x, z);
      if (room > most) { most = room; best = [x, z]; }
    }
    return best;
  });
  if (scene) gl.deleteBuffer(scene.litter.b);
  scene = { trees, parts, n, h, spot, litter: buffer(new Float32Array(v)) };
}

// ---------------------------------------------------------------- turning it, standing in it
const cam = { yaw: .62, pitch: .5, dist: 80, x: 0, y: 2, z: 0 }, eye = { x: 0, y: 1.62, z: 0, yaw: .5, pitch: .04 };
let dirty = true, turned = false; // (turned: the user has moved the camera, so a new window size leaves it alone)
/** Where the turning camera stands and looks, and the player's eye. */
const view = () => {
  const c = Math.cos(cam.pitch), from = [cam.x + Math.sin(cam.yaw) * c * cam.dist, cam.y + Math.sin(cam.pitch) * cam.dist, cam.z + Math.cos(cam.yaw) * c * cam.dist];
  return now.stand ? [[eye.x, eye.y, eye.z], [-Math.sin(eye.yaw) * Math.cos(eye.pitch), Math.sin(eye.pitch), -Math.cos(eye.yaw) * Math.cos(eye.pitch)]] : [from, [cam.x - from[0], cam.y - from[1], cam.z - from[2]]];
};
const lens = ([from, way], wide) => mat4Mul(mat4Persp((now.stand ? 70 : 38) * Math.PI / 180, wide, now.stand ? .1 : 1, now.stand ? 1600 : 900), mat4Look(from, from.map((a, i) => a + way[i]), [0, 1, 0]));
const shown = (m, p) => { const c = [0, 1, 3].map(r => m[r] * p[0] + m[4 + r] * p[1] + m[8 + r] * p[2] + m[12 + r]); return [c[0] / c[2], c[1] / c[2]]; }; // (-1 to 1 across the picture)
/** The whole patch into the picture: the nearest the camera can stand with every corner and treetop in it. */
function fit() {
  const ends = now.size === 'ends', side = ends ? 21 : scene.h, deep = scene.h, wide = canvas.clientWidth / Math.max(1, canvas.clientHeight), stand = now.stand;
  Object.assign(cam, { yaw: ends ? 0 : .62, pitch: ends ? .4 : .5, x: 0, y: ends ? 3 : 0, z: 0 }); now.stand = false;
  for (cam.dist = 1.5 * side + 12; cam.dist < 330; cam.dist *= 1.02) { // (always turned round the patch's middle)
    const m = lens(view(), wide), at = [-1, 1].flatMap(x => [-1, 1].flatMap(z => [-2, 9].map(y => shown(m, [x * side, y, z * deep]))));
    if (at.every(q => Math.abs(q[0]) < .95 && q[1] > (ends ? -.8 : -.95) && q[1] < .95)) break;
  }
  now.stand = stand; turned = false;
  let best = 0, open = -1; // (facing the way with the most room in front)
  for (let a = 0; a < 6.28; a += .2) {
    let room = 30;
    for (const t of scene.trees) for (const i of [-1, 0, 1]) for (const k of [-1, 0, 1]) {
      const dx = t.x + .5 + i * 2 * scene.h - scene.spot[0], dz = t.z + .5 + k * 2 * scene.h - scene.spot[1], off = Math.atan2(-dx, -dz) - a;
      if (Math.abs(Math.atan2(Math.sin(off), Math.cos(off))) < .7) room = Math.min(room, Math.hypot(dx, dz));
    }
    if (room > open) { open = room; best = a; }
  }
  Object.assign(eye, { x: scene.spot[0], z: scene.spot[1], yaw: best, pitch: .08 });
}
const el = id => document.getElementById(id);
const button = (bar, label, on, pressed) => { const b = document.createElement('button'); b.type = 'button'; b.textContent = label; b.onclick = on; if (pressed) b.check = () => b.setAttribute('aria-pressed', pressed()); el(bar).append(b); return b; };
const PRESETS = [['Today', 0, 1, true], ['Open, 0 to 2', 0, 2], ["Claude's pick, 1 to 6", 1, 6], ['Thick, 4 to 8', 4, 8]];
const buttons = [
  ...PRESETS.map(([name, a, b, today]) => button('presets', name, () => { Object.assign(now, { min: a, max: b, today: !!today }); change(); }, () => now.min === a && now.max === b && now.today === !!today)),
  ...[['ends', 'Thinnest and thickest chunk'], ['3', '3 by 3 chunks'], ['5', '5 by 5'], ['9', '9 by 9']].map(([k, name]) => button('sizes', name, () => { now.size = k; now.stand = false; change(); fit(); }, () => now.size === k && !now.stand)),
  button('sizes', 'Stand in it', () => { if (now.size === 'ends') now.size = '5'; now.stand = true; change(); fit(); }, () => now.stand)];
button('more', 'Another patch', () => { now.seed++; change(); Object.assign(eye, { x: scene.spot[0], z: scene.spot[1] }); });
for (const [key, name] of [['giant', 'Old giants'], ['pole', 'Slim poles'], ['lines', 'Chunk lines']]) {
  const l = document.createElement('label'), i = document.createElement('input'); i.type = 'checkbox'; i.id = key; i.checked = true; i.onchange = () => { now[key] = i.checked; change(); }; l.append(i, name); el('more').append(l);
}
const numbers = () => 'Dead forest: ' + now.min + ' to ' + now.max + ' trees in a chunk, old giants ' + (now.giant ? 'yes' : 'no') + ', slim poles ' + (now.pole ? 'yes' : 'no');
const copy = button('more', 'Copy my numbers', async () => { try { await navigator.clipboard.writeText(numbers()); copy.textContent = 'Copied'; } catch (e) { copy.textContent = numbers(); } setTimeout(() => copy.textContent = 'Copy my numbers', 2500); });
for (let i = 0; i <= MOST; i++) { const t = document.createElement('i'); t.textContent = i; t.style.left = 'calc(14px + (100% - 28px) * ' + i / MOST + ')'; el('slider').append(t); }
for (const [id, other, past] of [['min', 'max', (a, b) => a > b], ['max', 'min', (a, b) => a < b]]) el(id).addEventListener('input', () => {
  now.today = false; now[id] = +el(id).value; if (past(now[id], now[other])) now[other] = now[id];
  change();
});
const tags = [0, 1].map(() => { const t = document.createElement('div'); t.className = 'tag'; el('view').append(t); return t; });
const trees = n => n === 1 ? '1 tree' : n + ' trees';
function change() {
  build();
  el('min').value = now.min; el('max').value = now.max;
  el('min').style.zIndex = now.min > MOST / 2 ? 2 : 1; el('max').style.zIndex = now.min > MOST / 2 ? 1 : 2; // (both at one end: the one that can still move lies on top)
  el('fill').style.left = 'calc(14px + (100% - 28px) * ' + now.min / MOST + ')'; el('fill').style.width = 'calc((100% - 28px) * ' + (now.max - now.min) / MOST + ')';
  el('range').textContent = now.today ? 'One chunk in 7 has a tree' : now.min === now.max ? 'Exactly ' + trees(now.min) + ' in every chunk' : now.min + ' to ' + now.max + ' trees in a chunk';
  const mean = now.today ? .14 : (now.min + now.max) / 2, every = 16 / Math.sqrt(mean);
  el('said').textContent = (now.size === 'ends' ? '' : 'This patch: ' + trees(scene.trees.length) + '. ') + (mean ? 'On average one tree to ' + every.toFixed(every < 20 ? 1 : 0) + ' by ' + every.toFixed(every < 20 ? 1 : 0) + ' blocks' + (now.today ? '.' : ', ' + Math.round(mean / .14) + ' times as many as today.') : 'No trees at all.');
  buttons.forEach(b => b.check());
  dirty = true;
}
const pointers = new Map(), keys = {}; let pinch = 0;
canvas.addEventListener('contextmenu', e => e.preventDefault());
canvas.addEventListener('pointerdown', e => { pointers.set(e.pointerId, { x: e.clientX, y: e.clientY, move: e.button === 2 || e.shiftKey }); canvas.setPointerCapture(e.pointerId); pinch = 0; });
for (const up of ['pointerup', 'pointercancel']) canvas.addEventListener(up, e => { pointers.delete(e.pointerId); pinch = 0; });
const zoom = by => { turned = true; cam.dist = Math.max(6, Math.min(330, cam.dist * by)); dirty = true; };
canvas.addEventListener('pointermove', e => {
  const p = pointers.get(e.pointerId); if (!p) return;
  const dx = e.clientX - p.x, dy = e.clientY - p.y; p.x = e.clientX; p.y = e.clientY;
  if (pointers.size === 2) { const [a, b] = [...pointers.values()], d = Math.hypot(a.x - b.x, a.y - b.y); if (pinch && !now.stand) zoom(pinch / d); pinch = d; return; }
  if (now.stand) { eye.yaw += dx * .004; eye.pitch = Math.max(-1.5, Math.min(1.5, eye.pitch + dy * .004)); }
  else if (p.move) { const s = cam.dist * .0016, c = Math.cos(cam.yaw), n = Math.sin(cam.yaw); cam.x -= (dx * c + dy * n) * s; cam.z -= (-dx * n + dy * c) * s; }
  else { turned = true; cam.yaw -= dx * .006; cam.pitch = Math.max(.03, Math.min(1.55, cam.pitch + dy * .006)); }
  dirty = true;
});
canvas.addEventListener('wheel', e => { e.preventDefault(); if (!now.stand) zoom(Math.exp(e.deltaY * .0011)); }, { passive: false });
addEventListener('keydown', e => { if (e.target.tagName !== 'INPUT') keys[e.key.toLowerCase()] = true; }); addEventListener('keyup', e => keys[e.key.toLowerCase()] = false); addEventListener('resize', () => { if (!turned && !now.stand) fit(); dirty = true; });

const at = n => gl.getAttribLocation(prog, n), un = n => gl.getUniformLocation(prog, n), A = ['aPos', 'aNorm', 'aUV', 'aTint'].map(at), U = { mvp: un('uMVP'), cam: un('uCam'), at: un('uAt'), fog: un('uFog'), haze: un('uHaze') };
const sky = { p: gl.getAttribLocation(skyProg, 'aPos'), top: gl.getUniformLocation(skyProg, 'uSkyTop'), low: gl.getUniformLocation(skyProg, 'uSkyHoriz'), pitch: gl.getUniformLocation(skyProg, 'uPitch') };
function draw(m, x, y, z) {
  if (!m.n) return;
  gl.bindBuffer(gl.ARRAY_BUFFER, m.b);
  [[3, 0], [3, 12], [2, 24], [1, 32]].forEach(([n, o], i) => gl.vertexAttribPointer(A[i], n, gl.FLOAT, false, 36, o));
  gl.uniform3f(U.at, x, y, z);
  gl.drawArrays(gl.TRIANGLES, 0, m.n);
}
let then = performance.now(), pace = 16, drew = 0, coarse = false; // (a slow computer: half the fineness while something moves, then one fine picture)
function frame(t) {
  if (drew === then) pace += (Math.min(300, t - then) - pace) * .2;
  const dt = Math.min(.1, Math.max(0, t - then) / 1000), go = (keys.w || keys.arrowup ? 1 : 0) - (keys.s || keys.arrowdown ? 1 : 0), side = (keys.d || keys.arrowright ? 1 : 0) - (keys.a || keys.arrowleft ? 1 : 0); then = t;
  if (now.stand && (go || side)) {
    const s = 5.6 * dt, c = Math.cos(eye.yaw), n = Math.sin(eye.yaw), w = 2 * scene.h, round = a => ((a + w / 2) % w + w) % w - w / 2; // (the patch lies beside itself: walk on for ever)
    eye.x = round(eye.x + (-n * go + c * side) * s); eye.z = round(eye.z + (-c * go - n * side) * s); dirty = true;
  }
  if (dirty) { dirty = false; coarse = pace > 40; drew = t; picture(); }
  else if (coarse && t - drew > 250) { coarse = false; picture(); }
  requestAnimationFrame(frame);
}
const FAR = 135; // how far the wood is seen from inside, in blocks
function picture() {
  const dpr = coarse ? 1 : Math.max(2, Math.min(devicePixelRatio || 1, 3)), w = Math.max(1, Math.round(canvas.clientWidth * dpr)), h = Math.max(1, Math.round(canvas.clientHeight * dpr)), gp = GROUND_PALETTES.buff;
  if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
  const [from, way] = view(), mvp = lens([from, way], w / h);
  gl.viewport(0, 0, w, h); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT); gl.disable(gl.DEPTH_TEST);
  A.forEach(a => gl.disableVertexAttribArray(a)); gl.useProgram(skyProg); gl.bindBuffer(gl.ARRAY_BUFFER, skyBuf); // (else the trees' old lists hold the sky back)
  gl.enableVertexAttribArray(sky.p); gl.vertexAttribPointer(sky.p, 2, gl.FLOAT, false, 0, 0);
  gl.uniform3fv(sky.top, gp.skyTop); gl.uniform3fv(sky.low, gp.skyHoriz); gl.uniform1f(sky.pitch, now.stand ? -eye.pitch : .25); gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
  gl.enable(gl.DEPTH_TEST); gl.useProgram(prog);
  gl.uniformMatrix4fv(U.mvp, false, mvp); gl.uniform3fv(U.cam, from); gl.uniform3fv(U.fog, gp.fog); gl.uniform2f(U.haze, now.stand ? 40 : 1e5, now.stand ? FAR - 45 : 1);
  gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, glTex); A.forEach(a => gl.enableVertexAttribArray(a));
  if (now.stand) {
    draw(keep('wide', () => { const v = []; quad(v, [[-1200, -.4, 1200], [1200, -.4, 1200], [1200, -.4, -1200], [-1200, -.4, -1200]], [0, 1, 0], atlasSlots.flat, 1); return buffer(new Float32Array(v)); }), 0, 0, 0);
    const size = 2 * scene.h, tiles = Math.ceil(FAR / size) + 1, floor = keep('ground' + scene.n, () => ground(-scene.h, size, false));
    const half = Math.atan(Math.tan(35 * Math.PI / 180) * w / h) + .12, seen = (x, z, r) => { const dx = x - from[0], dz = z - from[2], d = Math.hypot(dx, dz); if (d > FAR + r) return false; if (d < r + 8) return true; let a = Math.atan2(-dx, -dz) - eye.yaw; a = Math.atan2(Math.sin(a), Math.cos(a)); return Math.abs(a) < half + r / d; };
    for (let i = -tiles; i <= tiles; i++) for (let k = -tiles; k <= tiles; k++) {
      if (!seen(i * size, k * size, scene.h * 1.5)) continue;
      draw(floor, i * size, 0, k * size); draw(scene.litter, i * size, 0, k * size);
      for (const t of scene.trees) if (seen(t.x + i * size, t.z + k * size, 8)) draw(TREES[t.form][t.look].mesh, t.x + i * size, 0, t.z + k * size);
    }
  } else {
    const floor = keep('slab' + scene.n, () => ground(-scene.h, 2 * scene.h, true)), lines = keep('lines' + scene.n, () => gridLines(scene.n));
    for (const [ox, oz] of scene.parts) { draw(floor, ox, 0, oz); if (now.lines) draw(lines, ox, 0, oz); draw(player, scene.spot[0] + ox, 0, scene.spot[1] + oz); }
    draw(scene.litter, 0, 0, 0);
    for (const t of scene.trees) draw(TREES[t.form][t.look].mesh, t.x, 0, t.z);
  }
  tags.forEach((tag, i) => {
    tag.hidden = now.stand || now.size !== 'ends'; if (tag.hidden) return;
    const [ox, oz, many] = scene.parts[i], c = shown(mvp, [ox, -2.8, oz + 8]);
    tag.textContent = (i ? 'Thickest: ' : 'Thinnest: ') + trees(many);
    tag.style.left = (c[0] * .5 + .5) * canvas.clientWidth + 'px'; tag.style.top = (.5 - c[1] * .5) * canvas.clientHeight + 'px';
  });
}
const asked = new URLSearchParams(location.hash.slice(1));
if (asked.has('min')) now.min = +asked.get('min'); if (asked.has('max')) now.max = +asked.get('max'); if (['ends', '3', '5', '9'].includes(asked.get('size'))) now.size = asked.get('size');
now.today = asked.has('today'); now.stand = asked.has('stand') && now.size !== 'ends';
change(); fit(); requestAnimationFrame(frame);
</script></body></html>
`;
const out = path.join(root, 'references/dead_forest_look.html');
fs.writeFileSync(out, PAGE);
console.log(out, Math.round(fs.statSync(out).size / 1024) + ' KB');

// ---------------------------------------------------------------- what a range comes to, and what it would weigh in the game
const { TREES, lists, counts } = new Function(NOISE + FOREST + '\nreturn { TREES, lists, counts };')();
const mid = a => a.sort((x, y) => x - y)[a.length >> 1];
console.log('form: blocks of wood, height, reach (middle of ' + TREES.sentinel.length + ')');
for (const f in TREES) console.log('  ' + f.padEnd(9), mid(TREES[f].map(t => t.blocks)), mid(TREES[f].map(t => t.high)).toFixed(1), mid(TREES[f].map(t => t.reach)).toFixed(1));
for (const [min, max] of [[0, 2], [1, 6], [2, 5], [4, 8], [12, 12]]) {
  const all = lists(9, 1), n = counts(9, 1, min, max), trees = all.flatMap((c, i) => c.slice(0, n[i])), form = {}, w = d => { d = Math.abs(d) % 144; return Math.min(d, 144 - d); };
  trees.forEach(t => form[t.form] = (form[t.form] || 0) + 1);
  const gaps = trees.map(t => Math.min(...trees.filter(o => o !== t).map(o => Math.hypot(w(o.x - t.x), w(o.z - t.z)))));
  console.log((min + ' to ' + max).padEnd(9), (trees.length / 81).toFixed(2), 'a chunk, one to', (16 / Math.sqrt(trees.length / 81)).toFixed(1), 'blocks;', Math.round(trees.reduce((s, t) => s + TREES[t.form][t.look].blocks, 0) / 81), 'blocks of wood a chunk; nearest trunk: middle',
    mid(gaps.slice()).toFixed(1) + ', least ' + Math.min(...gaps).toFixed(1), JSON.stringify(form), 'chunks of each number', JSON.stringify(n.reduce((o, v) => (o[v] = (o[v] || 0) + 1, o), {})));
}

const i = process.argv.indexOf('--shots');
if (i > 0) {
  const to = path.resolve(process.argv[i + 1]), edge = ['C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', 'C:/Program Files/Google/Chrome/Application/chrome.exe'].find(fs.existsSync), views = process.argv.slice(i + 2);
  fs.mkdirSync(to, { recursive: true });
  for (const v of views.length ? views : ['min=1&max=6&size=ends', 'min=1&max=6&size=3', 'min=1&max=6&size=5', 'min=1&max=6&size=9', 'min=1&max=6&size=5&stand=1']) {
    const file = path.join(to, v.replace(/[^a-z0-9]+/g, '_') + '.png');
    execFileSync(edge, ['--headless=new', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist', '--hide-scrollbars', '--force-device-scale-factor=1',
      '--user-data-dir=' + path.join(to, 'profile'), '--window-size=1280,800', '--virtual-time-budget=15000', '--screenshot=' + file, 'file:///' + out.replace(/\\/g, '/') + '#' + v], { stdio: 'ignore', timeout: 180000 });
    console.log(file);
  }
}
