/*
Reads the mod's .obj block models as NeoForge's own loader ("neoforge:obj") does, for the tools that look at models with no
game running (block_shot.js, bush_roosts.js). The thorn bushes are the first (tools/thorn_bushes.js, 2026-12-14): stems and
sprays at any angle, which Minecraft's own boxes cannot hold (one turn of 22.5 or 45 degrees each).

    objFaces(model, assets) -> [{ pts: 4 corners in pixels of the block, uvs: 4 x [u, v] in 0 to 16, texture: id }]

model: a model's JSON (or a composite model's child) with "loader": "neoforge:obj"; its "visibility" leaves groups out, its
"textures" say what the .mtl's "#name" pictures are. assets(id): the file of "ns:path" under assets/ns/. Corners go round
counterclockwise seen from the front, as the game draws them.
*/
'use strict';
const fs = require('fs');

function materials(file) {
  const out = {};
  let at = null;
  for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
    const w = line.trim().split(/\s+/);
    if (w[0] === 'newmtl') at = w[1];
    else if (w[0] === 'map_Kd') out[at] = w[w.length - 1];
  }
  return out;
}

const read = new Map();
/** A .obj file's faces by group: [{group, mat, pts (blocks), uvs (0 to 1)}]. */
function parse(file) {
  if (read.has(file)) return read.get(file);
  const v = [], vt = [], faces = [];
  let group = '', mat = null, mtl = {};
  for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
    const w = line.trim().split(/\s+/);
    if (w[0] === 'v') v.push(w.slice(1, 4).map(Number));
    else if (w[0] === 'vt') vt.push(w.slice(1, 3).map(Number));
    else if (w[0] === 'g') group = w[1];
    else if (w[0] === 'usemtl') mat = w[1];
    else if (w[0] === 'mtllib') mtl = materials(file.replace(/[^\\/]+$/, '') + w[1]);
    else if (w[0] === 'f') {
      const c = w.slice(1).map(s => s.split('/').map(n => n ? +n - 1 : -1));
      faces.push({ group, map: mtl[mat], pts: c.map(i => v[i[0]]), uvs: c.map(i => vt[i[1]]) });
    }
  }
  read.set(file, faces);
  return faces;
}

function objFaces(model, assets) {
  const shown = model.visibility || {}, textures = model.textures || {}, flip = model.flip_v === true;
  return parse(assets(model.model)).filter(f => shown[f.group] !== false).map(f => {
    let t = f.map;
    while (t && t[0] === '#') t = textures[t.slice(1)];
    if (!t) throw new Error(`${model.model}: no picture for ${f.map}`);
    return { group: f.group, pts: f.pts.map(p => p.map(n => n * 16)), uvs: f.uvs.map(([a, b]) => [a * 16, (flip ? 1 - b : b) * 16]), texture: t };
  });
}
module.exports = { objFaces, parse };
