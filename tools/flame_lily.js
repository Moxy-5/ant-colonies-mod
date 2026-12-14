#!/usr/bin/env node
/*
Neon's flame lily (Gloriosa superba; docs/handoff/red_thornveld_extras.md, approved 2026-12-14) taken from neon/studio into
the layout our flowers are read in (docs/plans/red-thornveld.md, step 3).

    node tools/flame_lily.js game [branch]      from origin/neon/studio, or another branch

Every part and picture is Neon's as it stands, but for how it is drawn: each part says "cutout" itself and the whole plant has
no corner shading, or its petals would be flat black sheets (CompositePartsTest says why). What is made here: the five forms our
flowers have, out of Neon's three (0 to 2 the clump, turned 0, 30 and 60 degrees so a patch is not all one plant; 3 the one by a
wall, leaning off it; 4 the climber, its foot moved to its block's edge so it leans into the bush beside it), the young and the sprout turned the same way, the block states, and
the shapes the game reads (data/antcolonies/flame_lily/*.json, LilyShape: outlines, the block over it, the flowers' places,
"facing" the way the wall one leans, "climbs_toward" the way the climber leans on its bush; degrees round from +x toward +z).
Neon's stage names bloom becomes flowering, as the others' is.
*/
'use strict';
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const ROOT = path.resolve(__dirname, '..'), RES = 'savanna/src/main/resources';
const branch = process.argv[3] || 'origin/neon/studio';
if (process.argv[2] !== 'game') { console.log('node tools/flame_lily.js game [branch]'); process.exit(1); }
const git = (...a) => execFileSync('git', a, { cwd: ROOT, maxBuffer: 1 << 28 });
const theirs = p => git('show', `${branch}:${RES}/${p}`);
const put = (p, body) => { const f = path.join(ROOT, RES, p); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, body); };
const json = (p, v) => put(p, JSON.stringify(v, null, 2) + '\n');
const M = 'assets/antcolonies/models/block/flame_lily/', T = 'assets/antcolonies/textures/', D = 'data/antcolonies/flame_lily/';

const names = git('ls-tree', '-r', '--name-only', branch, `${RES}/assets/antcolonies`).toString().split('\n').filter(n => /flame_lily/.test(n)).map(n => n.slice(RES.length + 1));
for (const n of names) {
  if (/models\/block\/flame_lily\/.*_p\d+\.json$/.test(n)) json(n, { render_type: 'minecraft:cutout', ...JSON.parse(theirs(n)) });
  else if (/textures\//.test(n) || /models\/item\/flame_lily_tuber/.test(n)) put(n, theirs(n));
}
const FORMS = [['clump', 0], ['clump', 30], ['clump', 60], ['wall', 0], ['climber', 0]];
const STAGES = { leafy: 'leafy', buds: 'buds', flowering: 'bloom', pods: 'pods' };
const INTO = 9.5 / 16;          // blocks: the climber's foot toward its bush (a thorn bush's crown ends a block and a half from its root)
const root = (name, from, turn) => {
  const m = JSON.parse(theirs(`${M}${from}.json`));
  for (const c of Object.values(m.children)) {
    const y = ((c.transform && c.transform.rotation && c.transform.rotation.y) || 0) + turn;
    if (y) c.transform = { origin: 'center', rotation: { y } };
  }
  json(`${M}${name}.json`, { loader: m.loader, render_type: 'minecraft:cutout', ambientocclusion: false, textures: m.textures,
    ...(from.startsWith('climber') ? { transform: { translation: [0, 0, -INTO] } } : {}), children: m.children });
};
FORMS.forEach(([form, turn], f) => {
  for (const [stage, theirStage] of Object.entries(STAGES)) root(`grown_${f}_${stage}`, `${form}_${theirStage}`, turn);
  for (const size of ['young', 'sprout']) root(`${size}_${f}`, size, 72 * f);
});
json(`${M}guard.json`, { textures: { particle: 'antcolonies:block/flame_lily/particle' } });

// ---- its shape, measured on the models just written --------------------------------------------------------------------
const { model } = require('./block_shot.js');
const r3 = v => Math.round(v * 1000) / 1000;
/** A model's sides round the root's foot, in pixels. */
const sides = id => model('antcolonies:block/flame_lily/' + id).quads.map(q => ({ pic: q.pic, pts: q.pts.map(p => [p[0] - 8, p[1], p[2] - 8]) }));
const mid = pts => [0, 1, 2].map(k => pts.reduce((s, p) => s + p[k], 0) / pts.length);
/** Three boxes stacked round nearly all of it, within its own blocks (a petal may stick out of them). */
function outline(quads, tall) {
  const pts = quads.flatMap(q => [...q.pts, mid(q.pts)]), top = Math.min(tall, Math.max(...pts.map(p => p[1]))), out = [];
  for (let i = 0; i < 3; i++) {
    const y0 = top * i / 3, y1 = top * (i + 1) / 3, at = pts.filter(p => p[1] >= y0 - 1.5 && p[1] <= y1 + 1.5), box = [0, y0, 0, 0, y1, 0];
    for (const k of [0, 2]) {
      const v = at.map(p => p[k]).sort((a, b) => a - b);
      box[k] = Math.max(-8, Math.min(-1.5, v[v.length * 0.04 | 0] ?? -1.5));
      box[k + 3] = Math.min(8, Math.max(1.5, v[Math.min(v.length - 1, v.length * 0.96 | 0)] ?? 1.5));
    }
    out.push(box.map(r3));
  }
  return out;
}
/** A visitor's places: by each open flower, a little out from the plant and level with its petals' foot, facing it. */
function perches(id) {
  const { picture } = require('./block_shot.js'), ovary = picture('antcolonies:block/flame_lily/ovary'), flowers = [];
  for (const q of sides(id).filter(s => s.pic === ovary)) {
    const c = mid(q.pts), f = flowers.find(x => Math.hypot(...x.c.map((v, k) => v - c[k])) < 4);
    if (f) f.all.push(c); else flowers.push({ c, all: [c] });
  }
  return flowers.map(f => {
    const c = mid(f.all), flower = [c[0], c[1] + 2, c[2]], r = Math.hypot(c[0], c[2]) || 1, out = [c[0] / r, c[2] / r];
    return { at: [flower[0] + out[0] * 4, flower[1] - 0.5, flower[2] + out[1] * 4].map(r3), face: [r3(-out[0]), 0, r3(-out[1])], flower: flower.map(r3) };
  });
}
/** The way most of a form leans, seen from above. */
function lean(id) {
  const c = mid(sides(id).filter(q => Math.max(...q.pts.map(p => p[1])) > 8).map(q => mid(q.pts)));
  return { deg: r3(Math.atan2(c[2], c[0]) * 180 / Math.PI), far: r3(Math.hypot(c[0], c[2])) };
}
FORMS.forEach(([form], f) => {
  const outlines = {}, open = {}, all = Object.keys(STAGES).flatMap(s => sides(`grown_${f}_${s}`).flatMap(q => q.pts));
  const tall = Math.max(...all.map(p => p[1])) > 18 ? 32 : 16, way = lean(`grown_${f}_leafy`);
  for (const s of Object.keys(STAGES)) { outlines[s] = outline(sides(`grown_${f}_${s}`), tall); open[s] = s === 'flowering' ? perches(`grown_${f}_${s}`) : []; }
  json(`${D}grown_${f}.json`, { outlines, perches: open, guards: tall === 32 ? [[0, 1, 0]] : [], ...(form === 'wall' ? { facing: way.deg } : form === 'climber' ? { climbs_toward: -90 } : {}) });
  const spread = [0, 2].map(k => [Math.min(...all.map(p => p[k])), Math.max(...all.map(p => p[k]))].map(r3));
  console.log(`grown_${f} ${form}: ${tall / 16} block(s), x ${spread[0]}, z ${spread[1]}, top ${r3(Math.max(...all.map(p => p[1])))}, leans ${way.deg} degrees by ${way.far} px, ${open.flowering.length} flowers, sides ${Object.keys(STAGES).map(s => sides(`grown_${f}_${s}`).length)}`);
  for (const size of ['young', 'sprout']) json(`${D}${size}_${f}.json`, { outlines: { leafy: outline(sides(`${size}_${f}`), 16) }, guards: [] });
});

// ---- its block states --------------------------------------------------------------------------------------------------
const FACING = [['north', 0], ['east', 90], ['south', 180], ['west', 270]], grown = {}, small = { young: {}, sprout: {} };
for (const [facing, y] of FACING) FORMS.forEach((_, f) => {
  const v = n => ({ model: `antcolonies:block/flame_lily/${n}`, ...(y ? { y } : {}) });
  for (const s of Object.keys(STAGES)) for (let n = 0; n < 4; n++) grown[`facing=${facing},nectar=${n},shape=${f},stage=${s}`] = v(`grown_${f}_${s}`);
  for (const size of Object.keys(small)) small[size][`facing=${facing},shape=${f}`] = v(`${size}_${f}`);
});
json('assets/antcolonies/blockstates/flame_lily.json', { variants: grown });
for (const size of Object.keys(small)) json(`assets/antcolonies/blockstates/flame_lily_${size}.json`, { variants: small[size] });
json('assets/antcolonies/blockstates/flame_lily_guard.json', { variants: { '': { model: 'antcolonies:block/flame_lily/guard' } } });
