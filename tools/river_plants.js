#!/usr/bin/env node
/*
The highland rivers' small plants, the quiver aloe, the spear torch, the restio reed and the crevice fern, out of Neon's river page into the game's
files (docs/plans/highland.md, step 7, 2026-12-17).

    node tools/river_plants.js game     writes the models, pictures, block states, drops and item pictures
    node tools/river_plants.js check    says whether the files still are what the page makes (nothing written)

Neon's own code of the four (buildQuiverAloe, buildSpearTorch, buildGrass 'restio', buildWallFern, and its painter buildAtlas) stands on our page
"Sculpt the highland" (references/rocky_steppe/highland_sculptor.html, put there by tools/drylands/highland/build.js); it is run here as it stands,
and every side of every box it makes is written down corner for corner into .obj models. To change a look, change the page first.

Made here, not on the page: the three sizes of the quiver aloe (Neon's shape at its own proportions, made bigger; a young one has no flowers); the
stalks its flowers stand on (on the page they hang in the air over the leaves); and the cuts into blocks: a plant of more than one block has a model for each, a side going to the block its middle lies in.
*/
'use strict';
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const ROOT = path.resolve(__dirname, '..');
const RES = path.join(ROOT, 'savanna/src/main/resources'), ASSETS = path.join(RES, 'assets/antcolonies');
const page = fs.readFileSync(path.join(ROOT, 'references/rocky_steppe/highland_sculptor.html'), 'utf8').replace(/\r\n/g, '\n');

// ---------------------------------------------------------------- Neon's own code
const END = 'return {buildAtlas, MeshBuilder, buildWallFern, buildGrass, buildQuiverAloe, buildSpearTorch};';
const from = page.indexOf('const Stream = (() => {'), to = page.indexOf(END, from);
if (from < 0 || to < 0) throw new Error('Neon\'s plants are not on the page');
let sheet = null;
const document = { createElement: () => ({ getContext: () => ({ createImageData: (w, h) => ({ width: w, height: h, data: new Uint8ClampedArray(w * h * 4) }), putImageData: img => { sheet = img; } }) }) };
const Neon = new Function('document', page.slice(from, to) + 'return {buildAtlas, MeshBuilder, buildWallFern, buildGrass, buildQuiverAloe, buildSpearTorch, TILES};\n})();\nreturn Stream;')(document);
Neon.buildAtlas();
const T = Neon.TILES, PICTURE = {
  [T.QUIVER_BARK]: 'quiver_bark', [T.ALOE_TEAL]: 'aloe_teal', [T.ALOE_BLOOM]: 'aloe_bloom', [T.TORCH_BLOOM]: 'torch_bloom', [T.RESTIO]: 'restio', [T.CREVICE_FERN]: 'crevice_fern',
};
const EDGE = 0.003;         // a picture's edge kept this far inside, so its neighbour in the atlas never shows
const r3 = v => { const r = Math.round(v * 1000) / 1000; return r === 0 ? 0 : r; };

/** The page's builder, keeping each side as it is made instead of triangles for the screen. */
class Keeper extends Neon.MeshBuilder {
  constructor() { super(); this.faces = []; }
  addQuad(a, b, c, d, tile, shade) {
    const uv = [[EDGE, 1 - EDGE], [1 - EDGE, 1 - EDGE], [1 - EDGE, EDGE], [EDGE, EDGE]];
    this.faces.push({ tile, shade, c: [a, b, c, d].map((p, i) => ({ p: [...p], uv: uv[i] })) });
  }
}
const made = (grow, size = 1) => {
  const m = new Keeper();
  grow(m);
  for (const f of m.faces) for (const c of f.c) c.p = c.p.map(v => v * size);
  return m.faces;
};

// ---------------------------------------------------------------- the four
/** Each model: its name, its sides, how many blocks it is cut into. */
const NEONS = { quiver: 1.02, torch: 0.96 };   // the sizes on Neon's page
/** Neon's quiver aloe, a stalk from each head's leaves up to its flowers. */
function quiver(m) {
  Neon.buildQuiverAloe(m, 0, 0, 0, NEONS.quiver, 1);
  for (let at = 0; at < m.faces.length; at += 6) {
    if (m.faces[at].tile !== T.ALOE_BLOOM) continue;
    const p = m.faces.slice(at, at + 6).flatMap(f => f.c.map(c => c.p)), mid = k => (Math.min(...p.map(q => q[k])) + Math.max(...p.map(q => q[k]))) / 2, foot = Math.min(...p.map(q => q[1])), r = 0.03 * NEONS.quiver;
    m.addBox(mid(0) - r, foot - 0.45 * NEONS.quiver, mid(2) - r, mid(0) + r, foot, mid(2) + r, T.ALOE_TEAL);
    const stalk = m.faces.splice(-6);
    m.faces.splice(at, 0, ...stalk);
    at += 6;
  }
}
const QUIVER = { young: [0.65, 2], grown: [1.3, 4], old: [2.1, 7] };
const PLANTS = {
  quiver_aloe: Object.entries(QUIVER).map(([size, [big, blocks]]) => ({
    name: size, blocks, faces: size === 'young' ? made(m => Neon.buildQuiverAloe(m, 0, 0, 0, NEONS.quiver, 1), big).filter(f => f.tile !== T.ALOE_BLOOM) : made(quiver, big),
  })),
  spear_torch: [1, 1.25].map((big, i) => ({ name: String(i), blocks: 2, faces: made(m => Neon.buildSpearTorch(m, 0, 0, 0, NEONS.torch, 1 + i), big) })),
  restio_reed: [1, 1.22, 1.45].map((big, i) => ({ name: String(i), blocks: 1, faces: made(m => Neon.buildGrass(m, 0, 0, 0, 'restio', 1 + i * 0.35), big) })),
  // (hung on the rock behind it, to the north; it faces south)
  crevice_fern: [1, 1.25].map((big, i) => ({ name: String(i), blocks: 1, faces: made(m => Neon.buildWallFern(m, 0, 0.1, 0, 0, 1, 1), big).map(f => ({ ...f, c: f.c.map(c => ({ ...c, p: [c.p[0], c.p[1], c.p[2] - 0.49] })) })) })),
};

// ---------------------------------------------------------------- the files
function objText(id, faces) {
  const pts = new Map(), uvs = new Map(), out = ['g plant'];
  const num = (map, vals) => { const k = vals.map(r3).join(' '); if (!map.has(k)) map.set(k, map.size + 1); return map.get(k); };
  let last = null;
  for (const f of [...faces].sort((a, b) => a.tile - b.tile)) {
    if (f.tile !== last) out.push(`usemtl ${PICTURE[last = f.tile]}`);
    out.push('f ' + f.c.map(({ p, uv }) => `${num(pts, [p[0] + 0.5, p[1], p[2] + 0.5])}/${num(uvs, uv)}`).join(' '));
  }
  return `# written by tools/river_plants.js from Neon's page (do not edit)\nmtllib ${id}.mtl\n`
    + [...pts.keys()].map(k => 'v ' + k).join('\n') + '\n' + [...uvs.keys()].map(k => 'vt ' + k).join('\n') + '\n' + out.join('\n') + '\n';
}
function crc32(buf) {
  let c = 0xffffffff;
  for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; }
  return (c ^ 0xffffffff) >>> 0;
}
function png(rgba, n = 16) {
  const line = n * 4 + 1, raw = Buffer.alloc(n * line);
  for (let y = 0; y < n; y++) Buffer.from(rgba).copy(raw, y * line + 1, y * n * 4, (y + 1) * n * 4);
  const chunk = (tag, body) => {
    const b = Buffer.alloc(12 + body.length);
    b.writeUInt32BE(body.length, 0); b.write(tag, 4, 'latin1'); body.copy(b, 8); b.writeUInt32BE(crc32(b.subarray(4, 8 + body.length)), 8 + body.length);
    return b;
  };
  const head = Buffer.alloc(13);
  head.writeUInt32BE(n, 0); head.writeUInt32BE(n, 4); head[8] = 8; head[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}
function tile(t) {
  const out = new Uint8Array(1024), x0 = t % 16 * 16, y0 = (t >> 4) * 16;
  for (let y = 0; y < 16; y++) out.set(sheet.data.subarray(((y0 + y) * sheet.width + x0) * 4, ((y0 + y) * sheet.width + x0 + 16) * 4), y * 64);
  return out;
}

/** The item's picture: the plant itself seen from the front, n by n pixels, a pixel drawn where the plant covers a good part of it. */
function icon(faces, n = 32, sub = 4) {
  const all = faces.flatMap(f => f.c.map(c => c.p)), lo = [0, 1].map(k => Math.min(...all.map(p => p[k]))), hi = [0, 1].map(k => Math.max(...all.map(p => p[k])));
  const N = n * sub, scale = (N - 2 * sub) / Math.max(hi[0] - lo[0], hi[1] - lo[1]), mx = (lo[0] + hi[0]) / 2, my = (lo[1] + hi[1]) / 2;
  const near = new Float64Array(N * N).fill(-1e9), rgb = new Float64Array(N * N * 3);
  for (const f of faces) {
    const s = f.c.map(({ p, uv }) => [N / 2 + (p[0] - mx) * scale, N / 2 - (p[1] - my) * scale, p[2], uv[0], uv[1]]), pic = tile(f.tile);
    for (const [a, b, c] of [[s[0], s[1], s[2]], [s[0], s[2], s[3]]]) {
      const area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
      if (Math.abs(area) < 1e-9) continue;
      const xs = [a[0], b[0], c[0]], ys = [a[1], b[1], c[1]];
      for (let y = Math.max(0, Math.floor(Math.min(...ys))); y <= Math.min(N - 1, Math.max(...ys)); y++) for (let x = Math.max(0, Math.floor(Math.min(...xs))); x <= Math.min(N - 1, Math.max(...xs)); x++) {
        const px = x + .5, py = y + .5, v = ((px - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (py - a[1])) / area, w = ((b[0] - a[0]) * (py - a[1]) - (px - a[0]) * (b[1] - a[1])) / area, u = 1 - v - w;
        if (u < 0 || v < 0 || w < 0) continue;
        const z = a[2] * u + b[2] * v + c[2] * w, i = y * N + x;
        if (z <= near[i]) continue;
        near[i] = z;
        const t = (Math.min(15, (a[4] * u + b[4] * v + c[4] * w) * 16 | 0) * 16 + Math.min(15, (a[3] * u + b[3] * v + c[3] * w) * 16 | 0)) * 4;
        for (let k = 0; k < 3; k++) rgb[i * 3 + k] = pic[t + k] * (0.45 + 0.55 * f.shade);
      }
    }
  }
  const out = new Uint8Array(n * n * 4);
  for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
    let hit = 0; const sum = [0, 0, 0];
    for (let j = 0; j < sub; j++) for (let i = 0; i < sub; i++) {
      const at = (y * sub + j) * N + x * sub + i;
      if (near[at] > -1e9) { hit++; for (let k = 0; k < 3; k++) sum[k] += rgb[at * 3 + k]; }
    }
    if (hit >= sub * sub * 0.3) out.set([...sum.map(v => Math.round(v / hit)), 255], (y * n + x) * 4);
  }
  return out;
}

const DROP = { quiver_aloe: { block: 'antcolonies:quiver_aloe', condition: 'minecraft:block_state_property', properties: { part: '0' } },
  spear_torch: { block: 'antcolonies:spear_torch', condition: 'minecraft:block_state_property', properties: { half: 'lower' } } };
const SHEARS = { condition: 'minecraft:match_tool', predicate: { items: 'minecraft:shears' } };

function files() {
  const out = new Map(), json = (file, v) => out.set(file, JSON.stringify(v, null, 2) + '\n'), tex = n => `antcolonies:block/river_plants/${n}`;
  for (const [t, name] of Object.entries(PICTURE)) out.set(path.join(ASSETS, 'textures/block/river_plants', name + '.png'), png(tile(+t)));
  for (const [id, models] of Object.entries(PLANTS)) {
    const dir = path.join(ASSETS, 'models/block', id), used = new Set(), says = [];
    const write = (name, faces) => {
      const names = [...new Set(faces.map(f => PICTURE[f.tile]))].sort();
      names.forEach(n => used.add(n));
      out.set(path.join(dir, name + '.obj'), objText(id, faces));
      json(path.join(dir, name + '.json'), {
        loader: 'neoforge:obj', render_type: 'minecraft:cutout', model: `antcolonies:models/block/${id}/${name}.obj`, automatic_culling: false, shade_quads: true, ambientocclusion: false,
        textures: { particle: tex(PICTURE[models[0].faces[0].tile]), ...Object.fromEntries(names.map(n => [n, tex(n)])) },
      });
    };
    for (const { name, blocks, faces } of models) {
      says.push(`${name} ${faces.length} sides, ${Math.max(...faces.flatMap(f => f.c.map(c => c.p[1]))).toFixed(2)} tall, ${Math.max(...faces.flatMap(f => f.c.map(c => Math.hypot(c.p[0], c.p[2])))).toFixed(2)} out`);
      if (blocks === 1) { write(name, faces); continue; }
      const cut = Array.from({ length: blocks }, () => []);
      for (const f of faces) {
        const up = Math.max(0, Math.min(blocks - 1, Math.floor(f.c.reduce((s, c) => s + c.p[1], 0) / 4)));
        cut[up].push({ ...f, c: f.c.map(c => ({ ...c, p: [c.p[0], c.p[1] - up, c.p[2]] })) });
      }
      cut.forEach((l, up) => write(`${name}_${up}`, l));
    }
    console.log(`${id}: ${says.join('; ')}`);
    out.set(path.join(dir, id + '.mtl'), '# written by tools/river_plants.js: each picture is named in the model\n' + [...used].sort().map(n => `newmtl ${n}\nmap_Kd #${n}`).join('\n') + '\n');
    const at = (name, y) => ({ model: `antcolonies:block/${id}/${name}`, ...(y ? { y } : {}) }), round = name => [0, 90, 180, 270].map(y => at(name, y)), variants = {};
    const FACING = [['south', 0], ['west', 90], ['north', 180], ['east', 270]];
    if (id === 'quiver_aloe') {
      const most = Math.max(...models.map(m => m.blocks));
      for (const { name, blocks } of models) for (let part = 0; part < most; part++) for (const [facing, y] of FACING) variants[`facing=${facing},part=${part},size=${name}`] = at(`${name}_${Math.min(part, blocks - 1)}`, y);
    } else if (id === 'spear_torch') {
      for (const { name } of models) for (const [half, up] of [['lower', 0], ['upper', 1]]) variants[`half=${half},variant=${name}`] = at(`${name}_${up}`);
    } else if (id === 'restio_reed') {
      for (const { name } of models) variants[`variant=${name}`] = round(name);
    } else {
      for (const { name } of models) for (const [facing, y] of FACING) variants[`facing=${facing},variant=${name}`] = at(name, y);
    }
    json(path.join(ASSETS, 'blockstates', id + '.json'), { variants });
    const shown = id === 'quiver_aloe' ? models[1] : models[0];
    json(path.join(ASSETS, 'models/item', id + '.json'), { parent: 'minecraft:item/generated', textures: { layer0: `antcolonies:item/${id}` } });
    out.set(path.join(ASSETS, 'textures/item', id + '.png'), png(icon(shown.faces), 32));
    const only = DROP[id] ? { block: DROP[id].block, condition: DROP[id].condition, properties: DROP[id].properties } : SHEARS;
    json(path.join(RES, 'data/antcolonies/loot_table/blocks', id + '.json'), { type: 'minecraft:block', pools: [{ rolls: 1.0, bonus_rolls: 0.0, entries: [{ type: 'minecraft:item', name: `antcolonies:${id}`, conditions: [only] }] }] });
  }
  return out;
}

const what = process.argv[2];
if (what !== 'game' && what !== 'check') { console.log('node tools/river_plants.js game|check'); process.exit(1); }
let off = 0;
const all = files();
for (const [file, body] of all) {
  const b = Buffer.isBuffer(body) ? body : Buffer.from(body), old = fs.existsSync(file) ? fs.readFileSync(file) : null;
  if (old && (Buffer.isBuffer(body) ? old.equals(b) : old.toString().replace(/\r\n/g, '\n') === body)) continue;
  off++;
  if (what === 'check') { console.log('not as the page makes it: ' + path.relative(ROOT, file)); continue; }
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, b);
}
console.log(what === 'check' ? (off ? `${off} of ${all.size} files differ` : `all ${all.size} files are as the page makes them`) : `${off} of ${all.size} files written`);
if (what === 'check' && off) process.exit(1);
