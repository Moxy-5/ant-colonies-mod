/*
Pictures of block models with no game running and nothing installed: draws a list of blocks the way Minecraft lights them
(top full, north and south 0.8, east and west 0.6, below 0.5; cut-out pixels left out), so Claude can look at a model, or
at a whole piece of land a test wrote out, before it goes into the game (the deadwood flats, step 3, 2026-12-13).

    node tools/block_shot.js <out.png> <scene.json> [--size 1200x800] [--from x,y,z] [--at x,y,z] [--fov 50]
    node tools/block_shot.js <out.png> --model antcolonies:block/buffalo_skull [--on antcolonies:block/hardpan_flat]

scene.json: {"blocks": [[x, y, z, "antcolonies:block/hardpan_flat", turn], ...], "from": [x, y, z], "at": [x, y, z],
"fov": 50}; turn is the block state's "y" (0, 90, 180, 270). "boxes": [[x0, y0, z0, x1, y1, z1, "antcolonies:block/savanna_stone"], ...] adds
plain boxes of one picture (what the game draws with code, a boulder's or a dead tree's pieces: tools/land_shot.py), in blocks, none
over a block's edge. "cards": [[12 numbers: lower left, lower right, upper right, upper left corner], picture ("antcolonies:particle/..."), r, g, b, a], ...]
adds see-through cards, seen from both sides, drawn last from far to near (blowing dust), or in the order they stand in with "ordered": true (a dust devil), colours and thickness 0 to 1; a seventh entry is the four corners' places in the picture, [u, v, u, v, ...], 0 to 16, for a card of a part of it (bent grass). Faces between two full cubes are left out. Models are read
from the mod's own assets, plain ones, ones built of parts ("neoforge:composite") and .obj shapes (tools/obj_model.js; 2026-12-14); of Minecraft's parents only block, cube_all, cube_column, cube_bottom_top and cube_top are known, and its pictures are
not here (they draw as plain grey). No shadows, no soft corners (the game adds both), no sky colour.
*/
'use strict';
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const { objFaces } = require('./obj_model.js');
const ROOT = path.resolve(__dirname, '..');
const ASSETS = ['savanna', 'framework'].map(m => path.join(ROOT, m, 'src', 'main', 'resources', 'assets'));
if (process.env.BLOCK_SHOT_ASSETS) ASSETS.push(process.env.BLOCK_SHOT_ASSETS); // (an assets folder taken out of Minecraft's own resources, for its blocks' pictures)

function find(id, kind, ext) {
  const [ns, p] = id.includes(':') ? id.split(':') : ['minecraft', id];
  for (const a of ASSETS) {
    const f = path.join(a, ns, kind, p + ext);
    if (fs.existsSync(f)) return f;
  }
  return null;
}

// ---- pictures -------------------------------------------------------------------------------------------------------
function readPng(file) {
  const buf = fs.readFileSync(file);
  let at = 8, w, h, depth, type, pal = null, trns = null;
  const data = [];
  while (at < buf.length) {
    const len = buf.readUInt32BE(at), tag = buf.toString('latin1', at + 4, at + 8), body = buf.subarray(at + 8, at + 8 + len);
    if (tag === 'IHDR') { w = body.readUInt32BE(0); h = body.readUInt32BE(4); depth = body[8]; type = body[9]; }
    else if (tag === 'PLTE') pal = body;
    else if (tag === 'tRNS') trns = body;
    else if (tag === 'IDAT') data.push(body);
    at += 12 + len;
  }
  const raw = zlib.inflateSync(Buffer.concat(data)), ch = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 }[type];
  const line = Math.ceil(w * ch * depth / 8), bpp = Math.max(1, ch * depth / 8 | 0), px = Buffer.alloc(line * h);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (line + 1)];
    for (let x = 0; x < line; x++) {
      const a = x >= bpp ? px[y * line + x - bpp] : 0, b = y ? px[(y - 1) * line + x] : 0, c = x >= bpp && y ? px[(y - 1) * line + x - bpp] : 0;
      const pa = Math.abs(b - c), pb = Math.abs(a - c), pc = Math.abs(a + b - 2 * c);
      px[y * line + x] = raw[y * (line + 1) + 1 + x] + [0, a, b, (a + b) >> 1, pa <= pb && pa <= pc ? a : pb <= pc ? b : c][f];
    }
  }
  const out = new Uint8Array(w * h * 4);
  for (let i = 0; i < w * h; i++) {
    const y = i / w | 0, x = i % w;
    const v = k => depth === 8 ? px[y * line + x * ch + k] : (px[y * line + (x * depth >> 3)] >> (8 - depth - (x * depth & 7))) & ((1 << depth) - 1);
    let c;
    if (type === 3) { const n = v(0); c = [pal[n * 3], pal[n * 3 + 1], pal[n * 3 + 2], trns && n < trns.length ? trns[n] : 255]; }
    else if (type === 6) c = [v(0), v(1), v(2), v(3)];
    else if (type === 2) c = [v(0), v(1), v(2), 255];
    else { const g = depth === 8 ? v(0) : v(0) * 255 / ((1 << depth) - 1); c = [g, g, g, type === 4 ? v(1) : 255]; }
    out.set(c, i * 4);
  }
  return { w, h, px: out };
}

function crc(buf) {
  let c = 0xffffffff;
  for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; }
  return (c ^ 0xffffffff) >>> 0;
}

function writePng(file, w, h, rgb) {
  const raw = Buffer.alloc(h * (w * 3 + 1));
  for (let y = 0; y < h; y++) Buffer.from(rgb.buffer, y * w * 3, w * 3).copy(raw, y * (w * 3 + 1) + 1);
  const chunk = (tag, body) => {
    const b = Buffer.alloc(12 + body.length);
    b.writeUInt32BE(body.length, 0); b.write(tag, 4, 'latin1'); body.copy(b, 8); b.writeUInt32BE(crc(b.subarray(4, 8 + body.length)), 8 + body.length);
    return b;
  };
  const head = Buffer.alloc(13);
  head.writeUInt32BE(w, 0); head.writeUInt32BE(h, 4); head[8] = 8; head[9] = 2;
  fs.mkdirSync(path.dirname(path.resolve(file)), { recursive: true });
  fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
}

const pictures = new Map();
function picture(id) {
  if (!pictures.has(id)) {
    const f = find(id, 'textures', '.png');
    pictures.set(id, f ? readPng(f) : { w: 1, h: 1, px: Uint8Array.from([140, 140, 140, 255]) });
  }
  return pictures.get(id);
}

// ---- models ---------------------------------------------------------------------------------------------------------
const SIDES = ['down', 'up', 'north', 'south', 'west', 'east'];
const cube = t => [{ from: [0, 0, 0], to: [16, 16, 16], faces: Object.fromEntries(SIDES.map(s => [s, { texture: t(s), cullface: s }])) }];
const PARENTS = {
  'block/cube_all': () => cube(() => '#all'),
  'block/cube_column': () => cube(s => s === 'up' || s === 'down' ? '#end' : '#side'),
  'block/cube_bottom_top': () => cube(s => s === 'up' ? '#top' : s === 'down' ? '#bottom' : '#side'),
  'block/cube_top': () => cube(s => s === 'up' ? '#top' : '#side'),
};
const models = new Map();
function model(id) {
  if (!models.has(id)) models.set(id, read({ parent: id }));
  return models.get(id);
}

/** A model's sides, from its own JSON (a file's, or a part written inside a model built of parts). */
function read(top) {
  let textures = {}, elements = null;
  for (let j = top; j;) {
    textures = { ...j.textures, ...textures };
    elements = elements || j.elements;
    if (j.loader === 'neoforge:composite') {
      const m = (j.transform && j.transform.translation) || [0, 0, 0];        // (moved whole: the flame lily leaning into its bush)
      return { quads: Object.values(j.children).flatMap(part).map(q => ({ ...q, pts: q.pts.map(p => p.map((v, k) => v + m[k] * 16)) })), full: false };
    }
    if (j.loader === 'neoforge:obj') {
      const quads = objFaces({ ...j, textures }, t => assetFile(t))
        .map(f => ({ pts: f.pts, uvs: f.uvs, pic: picture(f.texture), bright: j.shade_quads === false }));
      return { quads, full: false };
    }
    if (!j.parent) break;
    const own = PARENTS[j.parent.replace('minecraft:', '')];
    if (own) { elements = elements || own(); break; }
    const f = find(j.parent, 'models', '.json');
    j = f && JSON.parse(fs.readFileSync(f, 'utf8'));
  }
  const texture = t => { while (t && t[0] === '#') t = textures[t.slice(1)]; return t || 'missing'; };
  return build(elements, texture);
}

/** A part of a model built of parts, turned as the model says (about the block's middle, as ours all are). */
function part(child) {
  const turn = (child.transform && child.transform.rotation) || {}, quads = read(child).quads;
  if (!turn.y) return quads;
  const c = Math.cos(turn.y * Math.PI / 180), n = Math.sin(turn.y * Math.PI / 180);
  return quads.map(q => ({ ...q, cull: null, pts: q.pts.map(([x, y, z]) => [8 + (x - 8) * c + (z - 8) * n, y, 8 - (x - 8) * n + (z - 8) * c]) }));
}

/** "ns:folder/name.ext" as a file under that namespace's assets. */
function assetFile(id) {
  const [ns, p] = id.split(':');
  return ASSETS.map(a => path.join(a, ns, p)).find(f => fs.existsSync(f));
}

function build(elements, texture) {
  const quads = [];
  for (const e of elements || []) {
    const [x0, y0, z0] = e.from, [x1, y1, z1] = e.to;
    const corners = {
      up: [[x0, y1, z0], [x0, y1, z1], [x1, y1, z1], [x1, y1, z0]], down: [[x0, y0, z1], [x0, y0, z0], [x1, y0, z0], [x1, y0, z1]],
      north: [[x1, y1, z0], [x1, y0, z0], [x0, y0, z0], [x0, y1, z0]], south: [[x0, y1, z1], [x0, y0, z1], [x1, y0, z1], [x1, y1, z1]],
      west: [[x0, y1, z0], [x0, y0, z0], [x0, y0, z1], [x0, y1, z1]], east: [[x1, y1, z1], [x1, y0, z1], [x1, y0, z0], [x1, y1, z0]],
    };
    const plain = {
      up: [x0, z0, x1, z1], down: [x0, 16 - z1, x1, 16 - z0], north: [16 - x1, 16 - y1, 16 - x0, 16 - y0],
      south: [x0, 16 - y1, x1, 16 - y0], west: [z0, 16 - y1, z1, 16 - y0], east: [16 - z1, 16 - y1, 16 - z0, 16 - y0],
    };
    for (const [s, f] of Object.entries(e.faces)) {
      const uv = f.uv || plain[s], turn = (f.rotation || 0) / 90;
      const uvs = [[uv[0], uv[1]], [uv[0], uv[3]], [uv[2], uv[3]], [uv[2], uv[1]]];
      let pts = corners[s];
      if (e.rotation) {
        const a = e.rotation.angle * Math.PI / 180, c = Math.cos(a), n = Math.sin(a), o = e.rotation.origin, k = e.rotation.rescale ? 1 / c : 1;
        pts = pts.map(p => {
          const [x, y, z] = [p[0] - o[0], p[1] - o[1], p[2] - o[2]];
          const r = e.rotation.axis === 'x' ? [x, (y * c - z * n) * k, (y * n + z * c) * k] : e.rotation.axis === 'y' ? [(x * c + z * n) * k, y, (-x * n + z * c) * k]
            : [(x * c - y * n) * k, (x * n + y * c) * k, z];
          return [r[0] + o[0], r[1] + o[1], r[2] + o[2]];
        });
      }
      quads.push({ pts, uvs: uvs.map((_, i) => uvs[(i + turn) % 4]), pic: picture(texture(f.texture)), cull: f.cullface });
    }
  }
  const full = (elements || []).some(e => !e.rotation && e.from.every(v => v <= 0) && e.to.every(v => v >= 16));
  return { quads, full };
}

/** A box of one picture inside the block it lies in, as a model. */
function boxModel([x0, y0, z0, x1, y1, z1, pic]) {
  const at = [x0, y0, z0].map(v => Math.floor(v + 1e-6)), px = (v, k) => (v - at[k]) * 16, id = ['box', px(x0, 0), px(y0, 1), px(z0, 2), px(x1, 0), px(y1, 1), px(z1, 2), pic].join(' ');
  if (!models.has(id)) models.set(id, build([{ from: [px(x0, 0), px(y0, 1), px(z0, 2)], to: [px(x1, 0), px(y1, 1), px(z1, 2)], faces: Object.fromEntries(SIDES.map(s => [s, { texture: pic }])) }], t => t));
  return [...at, id];
}

// ---- the drawing ----------------------------------------------------------------------------------------------------
function draw(scene, w, h) {
  const SS = 2, W = w * SS, H = h * SS, far = new Float32Array(W * H).fill(Infinity), col = new Float32Array(W * H * 3);
  for (let i = 0; i < W * H; i++) { const t = (i / W | 0) / H; col.set([150 + 70 * t, 190 + 35 * t, 235], i * 3); }
  const sub = (a, b) => a.map((v, i) => v - b[i]), dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
  const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
  const unit = a => { const l = Math.hypot(...a) || 1; return a.map(v => v / l); };
  const eye = scene.from, fwd = unit(sub(scene.at, eye)), right = unit(cross(fwd, [0, 1, 0])), up = cross(right, fwd);
  const zoom = H / 2 / Math.tan((scene.fov || 50) * Math.PI / 360), NEAR = 0.05;
  const solid = new Set(), blocks = [...scene.blocks, ...(scene.boxes || []).map(boxModel)];
  for (const [x, y, z, id] of blocks) if (model(id).full) solid.add(x + ',' + y + ',' + z);
  const STEP = { up: [0, 1, 0], down: [0, -1, 0], north: [0, 0, -1], south: [0, 0, 1], west: [-1, 0, 0], east: [1, 0, 0] };
  for (const [bx, by, bz, id, turn = 0] of blocks) {
    const c = Math.round(Math.cos(turn * Math.PI / 180)), n = Math.round(Math.sin(turn * Math.PI / 180));
    for (const q of model(id).quads) {
      if (q.cull) {
        const s = STEP[q.cull];
        if (solid.has([bx + s[0] * c - s[2] * n, by + s[1], bz + s[0] * n + s[2] * c].join(','))) continue;
      }
      // a block state's "y" turns a model clockwise seen from above
      const pts = q.pts.map(p => { const x = p[0] / 16 - .5, z = p[2] / 16 - .5; return [bx + .5 + x * c - z * n, by + p[1] / 16, bz + .5 + x * n + z * c]; });
      const nrm = unit(cross(sub(pts[1], pts[0]), sub(pts[2], pts[0])));
      if (dot(nrm, sub(eye, pts[0])) <= 0) continue;
      const light = q.bright ? 1 : nrm[0] * nrm[0] * 0.6 + nrm[2] * nrm[2] * 0.8 + nrm[1] * nrm[1] * (nrm[1] > 0 ? 1 : 0.5);
      let poly = pts.map((p, i) => { const d = sub(p, eye); return [dot(d, right), dot(d, up), dot(d, fwd), q.uvs[i][0], q.uvs[i][1]]; });
      const cut = [];
      for (let i = 0; i < poly.length; i++) {
        const a = poly[i], b = poly[(i + 1) % poly.length];
        if (a[2] > NEAR) cut.push(a);
        if (a[2] > NEAR !== b[2] > NEAR) { const t = (NEAR - a[2]) / (b[2] - a[2]); cut.push(a.map((v, k) => v + (b[k] - v) * t)); }
      }
      for (let i = 1; i + 1 < cut.length; i++) triangle([cut[0], cut[i], cut[i + 1]], q.pic, light);
    }
  }
  const mid = c => dot(sub([0, 1, 2].map(k => (c[0][k] + c[0][k + 6]) / 2), eye), sub([0, 1, 2].map(k => (c[0][k] + c[0][k + 6]) / 2), eye));
  for (const c of scene.ordered ? scene.cards : (scene.cards || []).map(c => [mid(c), c]).sort((a, b) => b[0] - a[0]).map(e => e[1])) {
    const poly = [0, 3, 6, 9].map((k, i) => { const d = sub(c[0].slice(k, k + 3), eye); return [dot(d, right), dot(d, up), dot(d, fwd), ...(c[6] ? c[6].slice(i * 2, i * 2 + 2) : [i === 1 || i === 2 ? 16 : 0, i < 2 ? 16 : 0])]; });
    if (poly.some(p => p[2] <= NEAR)) continue;
    for (const t of [[0, 1, 2], [0, 2, 3]]) triangle(t.map(i => poly[i]), picture(c[1]), 1, c.slice(2));
  }
  function triangle(t, pic, light, see) {
    const s = t.map(v => [W / 2 + v[0] * zoom / v[2], H / 2 - v[1] * zoom / v[2], 1 / v[2], v[3] / v[2], v[4] / v[2]]);
    const area = (s[1][0] - s[0][0]) * (s[2][1] - s[0][1]) - (s[2][0] - s[0][0]) * (s[1][1] - s[0][1]);
    if (Math.abs(area) < 1e-9) return;
    const tall = pic.h % pic.w ? pic.h : pic.w;     // (a moving picture's first frame; a sheet that is no square whole)
    const x0 = Math.max(0, Math.floor(Math.min(...s.map(v => v[0])))), x1 = Math.min(W - 1, Math.ceil(Math.max(...s.map(v => v[0]))));
    const y0 = Math.max(0, Math.floor(Math.min(...s.map(v => v[1])))), y1 = Math.min(H - 1, Math.ceil(Math.max(...s.map(v => v[1]))));
    for (let y = y0; y <= y1; y++) {
      for (let x = x0; x <= x1; x++) {
        const px = x + .5, py = y + .5;
        const a = ((s[1][0] - px) * (s[2][1] - py) - (s[2][0] - px) * (s[1][1] - py)) / area, b = ((s[2][0] - px) * (s[0][1] - py) - (s[0][0] - px) * (s[2][1] - py)) / area, c = 1 - a - b;
        if (a < 0 || b < 0 || c < 0) continue;
        const inv = a * s[0][2] + b * s[1][2] + c * s[2][2], depth = 1 / inv, i = y * W + x;
        if (depth >= far[i]) continue;
        const u = (a * s[0][3] + b * s[1][3] + c * s[2][3]) * depth / 16, v = (a * s[0][4] + b * s[1][4] + c * s[2][4]) * depth / 16;
        const tx = Math.min(pic.w - 1, Math.max(0, Math.floor(u * pic.w))), ty = Math.min(tall - 1, Math.max(0, Math.floor(v * tall))), k = (ty * pic.w + tx) * 4;
        if (see) {
          const al = pic.px[k + 3] / 255 * see[3];
          for (let m = 0; m < 3; m++) col[i * 3 + m] += (pic.px[k + m] * see[m] - col[i * 3 + m]) * al;
          continue;
        }
        if (pic.px[k + 3] < 128) continue;
        far[i] = depth;
        col[i * 3] = pic.px[k] * light; col[i * 3 + 1] = pic.px[k + 1] * light; col[i * 3 + 2] = pic.px[k + 2] * light;
      }
    }
  }
  const out = new Uint8Array(w * h * 3);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) for (let k = 0; k < 3; k++) {
    let sum = 0;
    for (let a = 0; a < SS; a++) for (let b = 0; b < SS; b++) sum += col[((y * SS + a) * W + x * SS + b) * 3 + k];
    out[(y * w + x) * 3 + k] = Math.min(255, sum / SS / SS);
  }
  return out;
}

if (require.main === module) {
  const args = process.argv.slice(2), opt = {}, plain = [];
  for (let i = 0; i < args.length; i++) args[i].startsWith('--') ? opt[args[i].slice(2)] = args[++i] : plain.push(args[i]);
  const nums = s => s.split(/[x,]/).map(Number);
  let scene;
  if (opt.model) {
    scene = { blocks: [[0, 0, 0, opt.model]], from: [2.1, 1.9, 2.6], at: [0.5, 0.35, 0.5] };
    if (opt.on) for (let x = -2; x <= 2; x++) for (let z = -2; z <= 2; z++) scene.blocks.push([x, -1, z, opt.on]);
  } else scene = JSON.parse(fs.readFileSync(plain[1], 'utf8'));
  for (const k of ['from', 'at']) if (opt[k]) scene[k] = nums(opt[k]);
  if (opt.fov) scene.fov = +opt.fov;
  const [w, h] = nums(opt.size || '1200x800');
  writePng(plain[0], w, h, draw(scene, w, h));
  console.log(`${plain[0]}: ${scene.blocks.length} blocks`);
}
module.exports = { draw, writePng, model, picture, pictures, boxModel };
