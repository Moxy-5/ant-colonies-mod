#!/usr/bin/env node
/**
 * Rocky Steppe & Kopje Caverns — Approved Ecosystem Plants Pass
 * Deterministic Asset Exporter & Verifier
 *
 * Approved by user 2026-12-15 via rocky_steppe_proposed_plants_studio.html:
 *   1. Kopje Rock-Berry Shrub (antcolonies:kopje_berry_shrub: leafy / flowering / fruiting + antcolonies:kopje_berry)
 *      - Woody Grewia apron shrub for Rocky Steppe kopje bases (Rock Hyrax, Klipspringer, Baboon browse + cover)
 *   2. Rimstone Seep-Cress (antcolonies:seep_cress)
 *      - Glistening emerald water-edge leaf mat + tiny ivory blossoms along Kopje Caverns Travertine Rimstone pool rims
 *
 * (Living Stones skipped; Wall-Anchored Crevice Fern A/B/C saved for a future wetter canyon/floodplain biome.)
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/rocky_steppe_eco_plants_export.js game
 *   node tools/rocky_steppe_eco_plants_export.js verify
 */
'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');
const NS = 'antcolonies';

// =============================================================================
// Zero-Dependency PNG Encoder & Decoder (RGBA 8-bit)
// =============================================================================
const CRC_TABLE = new Uint32Array(256);
for (let n = 0; n < 256; n++) {
  let c = n;
  for (let k = 0; k < 8; k++) c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
  CRC_TABLE[n] = c >>> 0;
}
function crc32(buf) {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}
function pngChunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length, 0);
  const t = Buffer.from(type, 'ascii');
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(Buffer.concat([t, data])), 0);
  return Buffer.concat([len, t, data, crc]);
}
function encodePng(w, h, rgba) {
  const raw = Buffer.alloc(h * (1 + w * 4));
  for (let y = 0; y < h; y++) {
    raw[y * (1 + w * 4)] = 0;
    rgba.copy(raw, y * (1 + w * 4) + 1, y * w * 4, (y + 1) * w * 4);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    pngChunk('IHDR', ihdr),
    pngChunk('IDAT', zlib.deflateSync(raw, { level: 9 })),
    pngChunk('IEND', Buffer.alloc(0)),
  ]);
}
function decodePng(buf) {
  if (buf.subarray(0, 8).toString('hex') !== '89504e470d0a1a0a') throw new Error('Invalid PNG header');
  let pos = 8, w = 0, h = 0, colorType = 6;
  const idat = [];
  while (pos < buf.length) {
    const len = buf.readUInt32BE(pos);
    const type = buf.toString('ascii', pos + 4, pos + 8);
    const data = buf.subarray(pos + 8, pos + 8 + len);
    if (type === 'IHDR') { w = data.readUInt32BE(0); h = data.readUInt32BE(4); colorType = data[9]; }
    else if (type === 'IDAT') idat.push(data);
    pos += 12 + len;
  }
  const raw = zlib.inflateSync(Buffer.concat(idat));
  const bpp = colorType === 6 ? 4 : 3;
  const rgba = Buffer.alloc(w * h * 4);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const si = y * (1 + w * bpp) + 1 + x * bpp, di = (y * w + x) * 4;
    rgba[di] = raw[si]; rgba[di + 1] = raw[si + 1]; rgba[di + 2] = raw[si + 2];
    rgba[di + 3] = bpp === 4 ? raw[si + 3] : 255;
  }
  return { w, h, rgba };
}

function hash2(x, y) {
  let n = Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263);
  n = Math.imul(n ^ (n >>> 13), 1274126177);
  return ((n ^ (n >>> 16)) >>> 0) / 4294967296;
}
function clamp255(n) { return n < 0 ? 0 : (n > 255 ? 255 : Math.round(n)); }
function newTex(w = 16, h = 16) { return Buffer.alloc(w * h * 4); }
function setPx(buf, x, y, r, g, b, a = 255, w = 16) {
  if (x < 0 || x >= w || y < 0 || y >= w) return;
  const o = (y * w + x) * 4;
  buf[o] = clamp255(r); buf[o + 1] = clamp255(g); buf[o + 2] = clamp255(b); buf[o + 3] = clamp255(a);
}
function edgeBleed(buf, w = 16, h = 16, passes = 4) {
  for (let p = 0; p < passes; p++) {
    const snap = Buffer.from(buf);
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      const o = (y * w + x) * 4;
      if (snap[o + 3] > 0) continue;
      let sr = 0, sg = 0, sb = 0, cnt = 0;
      for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) {
        if (!dx && !dy) continue;
        const nx = x + dx, ny = y + dy;
        if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;
        const no = (ny * w + nx) * 4;
        if (snap[no + 3] > 0 || (p > 0 && (snap[no] || snap[no + 1] || snap[no + 2]))) {
          sr += snap[no]; sg += snap[no + 1]; sb += snap[no + 2]; cnt++;
        }
      }
      if (cnt > 0) {
        buf[o] = Math.round(sr / cnt);
        buf[o + 1] = Math.round(sg / cnt);
        buf[o + 2] = Math.round(sb / cnt);
        buf[o + 3] = 0;
      }
    }
  }
}

// =============================================================================
// 1. TEXTURES (6 Block PNGs + 1 Item PNG)
// =============================================================================
function buildAllTextures() {
  const blockTex = {};
  const itemTex = {};

  // 1. Kopje Rock-Berry Shrub wood bark
  {
    const buf = newTex();
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const n = (hash2(x + 91, y + 273) - 0.5) * 24;
      setPx(buf, x, y, 124 + n, 110 + n * 0.96, 96 + n * 0.92, 255);
    }
    blockTex['kopje_berry_shrub_wood'] = buf;
  }

  // 2-4. Kopje Rock-Berry Shrub leaf sprays (leafy / flowering / fruiting)
  {
    const leaf = newTex(), flower = newTex(), fruit = newTex();
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const dist = Math.hypot((x - 7.5) * 0.92, (y - 7.5) * 1.05);
      const n = hash2(x + 17, y + 29);
      const keep = dist < 5.6 + n * 2.4 && !(dist > 4.2 && n < 0.25);
      if (keep) {
        const shade = (y < 6 ? 16 : (y > 10 ? -16 : 0)) + (n - 0.5) * 24;
        const r = 102 + shade * 0.8, g = 122 + shade, b = 66 + shade * 0.65;
        setPx(leaf, x, y, r, g, b, 255);
        setPx(flower, x, y, r, g, b, 255);
        setPx(fruit, x, y, r, g, b, 255);
      }
    }
    // Starry cream-yellow Grewia blossoms
    for (const [bx, by] of [[5, 5], [11, 6], [7, 11], [10, 10]]) {
      setPx(flower, bx, by, 245, 206, 72, 255);
      setPx(flower, bx - 1, by, 250, 236, 152, 255);
      setPx(flower, bx + 1, by, 250, 236, 152, 255);
      setPx(flower, bx, by - 1, 250, 236, 152, 255);
      setPx(flower, bx, by + 1, 245, 224, 126, 255);
    }
    // Glossy amber-orange & ruby twin Kopje berries
    for (const [bx, by, ruby] of [[5, 6, true], [10, 5, false], [6, 10, false], [11, 10, true], [8, 8, true]]) {
      const c1 = ruby ? [216, 62, 44] : [234, 128, 38];
      const c2 = ruby ? [246, 120, 88] : [252, 178, 72];
      const cd = ruby ? [156, 36, 28] : [180, 84, 24];
      setPx(fruit, bx, by, c2[0], c2[1], c2[2], 255);
      setPx(fruit, bx + 1, by, c1[0], c1[1], c1[2], 255);
      setPx(fruit, bx, by + 1, c1[0], c1[1], c1[2], 255);
      setPx(fruit, bx + 1, by + 1, cd[0], cd[1], cd[2], 255);
    }
    [leaf, flower, fruit].forEach(t => edgeBleed(t));
    blockTex['kopje_berry_shrub_leaf'] = leaf;
    blockTex['kopje_berry_shrub_flowering'] = flower;
    blockTex['kopje_berry_shrub_fruiting'] = fruit;
  }

  // 5. Edible Item Icon: kopje_berry (twin ruby & amber rock-berries on tiny olive sprig)
  {
    const buf = newTex();
    // Woody twig & tiny sage leaves
    for (const [x, y] of [[8, 3], [7, 4], [7, 5], [8, 5], [6, 6], [9, 6], [10, 7]]) {
      setPx(buf, x, y, 114, 98, 80, 255);
    }
    for (const [x, y] of [[9, 3], [10, 3], [11, 4], [10, 4], [9, 4], [5, 4], [6, 4], [4, 5], [5, 5]]) {
      setPx(buf, x, y, 96, 124, 64, 255);
    }
    // Left ruby berry (center 5.5, 9.5, r=2.6)
    for (let y = 6; y <= 13; y++) for (let x = 2; x <= 9; x++) {
      const d = Math.hypot(x - 5.5, y - 9.5);
      if (d <= 2.6) {
        if (x === 4 && y === 8) setPx(buf, x, y, 252, 168, 138, 255);
        else if (d < 1.8 && y < 10) setPx(buf, x, y, 232, 74, 52, 255);
        else setPx(buf, x, y, 178, 40, 30, 255);
      }
    }
    // Right amber-orange berry (center 10.5, 10.2, r=2.5)
    for (let y = 7; y <= 13; y++) for (let x = 7; x <= 14; x++) {
      const d = Math.hypot(x - 10.5, y - 10.2);
      if (d <= 2.5) {
        if (x === 9 && y === 9) setPx(buf, x, y, 255, 214, 126, 255);
        else if (d < 1.7 && y < 11) setPx(buf, x, y, 240, 140, 44, 255);
        else setPx(buf, x, y, 186, 92, 26, 255);
      }
    }
    edgeBleed(buf);
    itemTex['kopje_berry'] = buf;
  }

  // 6 & 7. Rimstone Seep-Cress (glistening emerald leaf mat + upright tiny ivory blossoms)
  {
    const leaf = newTex(), blos = newTex();
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const dist = Math.hypot(x - 7.5, y - 7.5);
      const n = hash2(x + 43, y + 61);
      if (dist < 6.2 + n * 1.8 && n > 0.16) {
        const sh = (n - 0.5) * 26;
        setPx(leaf, x, y, 56 + sh * 0.6, 148 + sh, 92 + sh * 0.7, 255);
      }
    }
    for (const [bx, by] of [[5, 5], [11, 6], [7, 11], [10, 11]]) {
      setPx(leaf, bx, by, 238, 244, 236, 255);
      setPx(leaf, bx + 1, by, 214, 232, 218, 255);
    }
    for (let y = 8; y < 16; y++) {
      setPx(blos, 5, y, 58, 134, 82, 255);
      setPx(blos, 11, y, 58, 134, 82, 255);
    }
    for (const [bx, by] of [[5, 7], [11, 8]]) {
      setPx(blos, bx, by, 245, 248, 240, 255);
      setPx(blos, bx - 1, by, 224, 236, 224, 255);
      setPx(blos, bx + 1, by, 224, 236, 224, 255);
      setPx(blos, bx, by - 1, 245, 248, 240, 255);
    }
    [leaf, blos].forEach(t => edgeBleed(t));
    blockTex['seep_cress_leaf'] = leaf;
    blockTex['seep_cress_blossom'] = blos;
  }

  return { blockTex, itemTex };
}

// =============================================================================
// 2. BLOCK MODELS, ITEM MODELS & BLOCKSTATES (Strict CompositePartsTest Compliant)
// =============================================================================
function makeShrubComposite(stage) {
  const leafTex = stage === 'flowering'
    ? `${NS}:block/kopje_berry_shrub_flowering`
    : (stage === 'fruiting' ? `${NS}:block/kopje_berry_shrub_fruiting` : `${NS}:block/kopje_berry_shrub_leaf`);

  // Gnarled woody trunk + 4 angled boughs (strict legal MC rotations: ±22.5, 0)
  const woodBox = (from, to, rot = null) => {
    const el = {
      from, to,
      faces: {
        up:    { texture: '#wood', uv: [0, 0, 16, 16] },
        down:  { texture: '#wood', uv: [0, 0, 16, 16] },
        north: { texture: '#wood', uv: [0, 0, 16, 16] },
        south: { texture: '#wood', uv: [0, 0, 16, 16] },
        east:  { texture: '#wood', uv: [0, 0, 16, 16] },
        west:  { texture: '#wood', uv: [0, 0, 16, 16] },
      },
    };
    if (rot) el.rotation = rot;
    return el;
  };

  const woodElems = [
    woodBox([6.7, 0.0, 6.7], [9.3, 4.8, 9.3]),
    woodBox([5.4, 3.0, 6.6], [7.0, 9.0, 8.2], { origin: [7.0, 3.5, 7.4], axis: 'z', angle: 22.5 }),
    woodBox([9.0, 3.2, 7.8], [10.6, 9.6, 9.4], { origin: [9.0, 3.5, 8.6], axis: 'z', angle: -22.5 }),
    woodBox([7.4, 3.4, 5.2], [8.8, 9.2, 6.6], { origin: [8.1, 3.5, 6.6], axis: 'x', angle: -22.5 }),
    woodBox([6.8, 3.0, 9.2], [8.2, 8.6, 10.6], { origin: [7.5, 3.5, 9.2], axis: 'x', angle: 22.5 }),
  ];

  // Stepped airy crossed leaf sprays + soft top canopy cap planes
  const sprays = [
    [8.0,  6.7,  8.0, 9.8, 8.0],
    [4.2,  5.8,  6.4, 8.8, 7.2],
    [12.0, 6.4,  9.8, 9.2, 7.2],
    [9.0,  7.0,  4.2, 8.6, 7.0],
    [6.1,  5.4, 11.8, 8.6, 7.0],
    [8.3,  9.9,  8.3, 8.6, 6.4],
  ];
  const leafElems = [];
  for (const [cx, y0, cz, w, h] of sprays) {
    const hw = +(w * 0.5).toFixed(2);
    const y1 = +(y0 + h).toFixed(2);
    for (const ang of [45, -45]) {
      leafElems.push({
        from: [+(cx - hw).toFixed(2), y0, cz],
        to:   [+(cx + hw).toFixed(2), y1, cz],
        shade: false,
        rotation: { origin: [cx, y0, cz], axis: 'y', angle: ang, rescale: false },
        faces: {
          north: { texture: '#leaf', uv: [0, 0, 16, 16] },
          south: { texture: '#leaf', uv: [0, 0, 16, 16] },
        },
      });
    }
    const r = +(w * 0.42).toFixed(2);
    const py = +(y0 + h * 0.62).toFixed(2);
    leafElems.push({
      from: [+(cx - r).toFixed(2), py, +(cz - r).toFixed(2)],
      to:   [+(cx + r).toFixed(2), py, +(cz + r).toFixed(2)],
      shade: false,
      faces: {
        up:   { texture: '#leaf', uv: [0, 0, 16, 16] },
        down: { texture: '#leaf', uv: [0, 0, 16, 16] },
      },
    });
  }

  return {
    loader: 'neoforge:composite',
    ambientocclusion: false,
    render_type: 'minecraft:cutout',
    textures: { particle: leafTex },
    children: {
      wood: {
        render_type: 'minecraft:cutout',
        textures: { wood: `${NS}:block/kopje_berry_shrub_wood`, particle: `${NS}:block/kopje_berry_shrub_wood` },
        elements: woodElems,
      },
      foliage: {
        render_type: 'minecraft:cutout',
        textures: { leaf: leafTex, particle: leafTex },
        elements: leafElems,
      },
    },
  };
}

function makeSeepCressComposite() {
  return {
    loader: 'neoforge:composite',
    ambientocclusion: false,
    render_type: 'minecraft:cutout',
    textures: { particle: `${NS}:block/seep_cress_leaf` },
    children: {
      mat: {
        render_type: 'minecraft:cutout',
        textures: { leaf: `${NS}:block/seep_cress_leaf`, particle: `${NS}:block/seep_cress_leaf` },
        elements: [
          {
            from: [0.6, 0.8, 0.6], to: [15.4, 0.8, 15.4],
            shade: false,
            faces: {
              up:   { texture: '#leaf', uv: [0, 0, 16, 16] },
              down: { texture: '#leaf', uv: [0, 0, 16, 16] },
            },
          },
          {
            from: [2.8, 1.8, 2.8], to: [13.2, 1.8, 13.2],
            shade: false,
            rotation: { origin: [8, 1.8, 8], axis: 'y', angle: 22.5, rescale: false },
            faces: {
              up:   { texture: '#leaf', uv: [0, 0, 16, 16] },
              down: { texture: '#leaf', uv: [0, 0, 16, 16] },
            },
          },
        ],
      },
      blossoms: {
        render_type: 'minecraft:cutout',
        textures: { blos: `${NS}:block/seep_cress_blossom`, particle: `${NS}:block/seep_cress_leaf` },
        elements: [45, -45].map(ang => ({
          from: [3.0, 0.6, 8.0], to: [13.0, 6.8, 8.0],
          shade: false,
          rotation: { origin: [8, 0.6, 8], axis: 'y', angle: ang, rescale: false },
          faces: {
            north: { texture: '#blos', uv: [0, 0, 16, 16] },
            south: { texture: '#blos', uv: [0, 0, 16, 16] },
          },
        })),
      },
    },
  };
}

function buildModelsAndStates() {
  const blockModels = {};
  const itemModels = {};
  const blockstates = {};

  for (const st of ['leafy', 'flowering', 'fruiting']) {
    blockModels[`kopje_berry_shrub_${st}`] = makeShrubComposite(st);
  }
  blockstates['kopje_berry_shrub'] = {
    variants: {
      'stage=leafy':     { model: `${NS}:block/kopje_berry_shrub_leafy` },
      'stage=flowering': { model: `${NS}:block/kopje_berry_shrub_flowering` },
      'stage=fruiting':  { model: `${NS}:block/kopje_berry_shrub_fruiting` },
    },
  };
  itemModels['kopje_berry_shrub'] = { parent: `${NS}:block/kopje_berry_shrub_fruiting` };
  itemModels['kopje_berry'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/kopje_berry` } };

  blockModels['seep_cress'] = makeSeepCressComposite();
  blockstates['seep_cress'] = {
    variants: {
      '': [
        { model: `${NS}:block/seep_cress` },
        { model: `${NS}:block/seep_cress`, y: 90 },
        { model: `${NS}:block/seep_cress`, y: 180 },
        { model: `${NS}:block/seep_cress`, y: 270 },
      ],
    },
  };
  itemModels['seep_cress'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/seep_cress_leaf` } };

  return { blockModels, itemModels, blockstates };
}

// =============================================================================
// 3. WRITE & VERIFY
// =============================================================================
function ensureDir(p) { fs.mkdirSync(p, { recursive: true }); }

function writeAll() {
  const bTexDir = path.join(ASSETS, 'textures', 'block');
  const iTexDir = path.join(ASSETS, 'textures', 'item');
  const bmDir = path.join(ASSETS, 'models', 'block');
  const imDir = path.join(ASSETS, 'models', 'item');
  const bsDir = path.join(ASSETS, 'blockstates');
  [bTexDir, iTexDir, bmDir, imDir, bsDir].forEach(ensureDir);

  const { blockTex, itemTex } = buildAllTextures();
  const { blockModels, itemModels, blockstates } = buildModelsAndStates();

  for (const [n, b] of Object.entries(blockTex)) fs.writeFileSync(path.join(bTexDir, `${n}.png`), encodePng(16, 16, b));
  for (const [n, b] of Object.entries(itemTex)) fs.writeFileSync(path.join(iTexDir, `${n}.png`), encodePng(16, 16, b));
  for (const [n, o] of Object.entries(blockModels)) fs.writeFileSync(path.join(bmDir, `${n}.json`), JSON.stringify(o, null, 2) + '\n');
  for (const [n, o] of Object.entries(itemModels)) fs.writeFileSync(path.join(imDir, `${n}.json`), JSON.stringify(o, null, 2) + '\n');
  for (const [n, o] of Object.entries(blockstates)) fs.writeFileSync(path.join(bsDir, `${n}.json`), JSON.stringify(o, null, 2) + '\n');

  console.log(`EXPORT OK: ${Object.keys(blockTex).length + Object.keys(itemTex).length} PNGs, ${Object.keys(blockModels).length} block models, ${Object.keys(itemModels).length} item models, ${Object.keys(blockstates).length} blockstates`);
}

function verifyAll() {
  const errs = [];
  const { blockTex, itemTex } = buildAllTextures();
  const { blockModels, itemModels, blockstates } = buildModelsAndStates();

  const checkPng = (sub, name) => {
    const p = path.join(ASSETS, 'textures', sub, `${name}.png`);
    if (!fs.existsSync(p)) { errs.push(`Missing PNG: ${p}`); return; }
    const dec = decodePng(fs.readFileSync(p));
    if (dec.w !== 16 || dec.h !== 16) errs.push(`Bad size ${name}`);
    let op = 0;
    for (let i = 3; i < dec.rgba.length; i += 4) if (dec.rgba[i] > 0) op++;
    if (op === 0) errs.push(`Blank PNG: ${name}`);
  };
  Object.keys(blockTex).forEach(n => checkPng('block', n));
  Object.keys(itemTex).forEach(n => checkPng('item', n));

  let elemCount = 0;
  const checkElems = (name, elems, textures) => {
    for (const [tk, tv] of Object.entries(textures || {})) {
      if (tv.startsWith(`${NS}:`)) {
        const tp = path.join(ASSETS, 'textures', `${tv.slice(NS.length + 1)}.png`);
        if (!fs.existsSync(tp)) errs.push(`Model ${name} missing texture ${tk} -> ${tv}`);
      }
    }
    for (const el of (elems || [])) {
      elemCount++;
      for (let i = 0; i < 3; i++) {
        if (el.from[i] < -16 || el.from[i] > 32 || el.to[i] < -16 || el.to[i] > 32) {
          errs.push(`Model ${name} out of [-16,32] bounds`);
        }
      }
      if (el.rotation && ![0, 22.5, -22.5, 45, -45].includes(el.rotation.angle)) {
        errs.push(`Model ${name} illegal MC rotation angle: ${el.rotation.angle}`);
      }
      for (const [fk, fv] of Object.entries(el.faces || {})) {
        if (fv.uv) for (const u of fv.uv) if (u < 0 || u > 16) errs.push(`Model ${name} UV out of range`);
      }
    }
  };

  for (const name of Object.keys(blockModels)) {
    const p = path.join(ASSETS, 'models', 'block', `${name}.json`);
    if (!fs.existsSync(p)) { errs.push(`Missing block model: ${name}`); continue; }
    const j = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (j.loader === 'neoforge:composite') {
      if (j.ambientocclusion !== false) errs.push(`CompositePartsTest: ${name} missing ambientocclusion:false`);
      for (const [ck, child] of Object.entries(j.children || {})) {
        if (child.render_type !== 'minecraft:cutout') errs.push(`CompositePartsTest: ${name}.${ck} missing render_type:minecraft:cutout`);
        checkElems(`${name}.${ck}`, child.elements, child.textures);
      }
    } else {
      checkElems(name, j.elements, j.textures);
    }
  }

  for (const name of Object.keys(blockstates)) {
    const p = path.join(ASSETS, 'blockstates', `${name}.json`);
    if (!fs.existsSync(p)) { errs.push(`Missing blockstate: ${name}`); continue; }
    const j = JSON.parse(fs.readFileSync(p, 'utf8'));
    for (const v of Object.values(j.variants || {})) {
      const list = Array.isArray(v) ? v : [v];
      for (const item of list) {
        if (item.model && item.model.startsWith(`${NS}:block/`)) {
          const mp = path.join(ASSETS, 'models', 'block', `${item.model.slice(NS.length + 7)}.json`);
          if (!fs.existsSync(mp)) errs.push(`Blockstate ${name} missing model ${item.model}`);
        }
      }
    }
  }

  for (const name of Object.keys(itemModels)) {
    const p = path.join(ASSETS, 'models', 'item', `${name}.json`);
    if (!fs.existsSync(p)) { errs.push(`Missing item model: ${name}`); continue; }
    const j = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (j.parent && j.parent.startsWith(`${NS}:block/`)) {
      const mp = path.join(ASSETS, 'models', 'block', `${j.parent.slice(NS.length + 7)}.json`);
      if (!fs.existsSync(mp)) errs.push(`Item ${name} missing parent ${j.parent}`);
    }
    for (const tv of Object.values(j.textures || {})) {
      if (tv.startsWith(`${NS}:`)) {
        const tp = path.join(ASSETS, 'textures', `${tv.slice(NS.length + 1)}.png`);
        if (!fs.existsSync(tp)) errs.push(`Item ${name} missing texture ${tv}`);
      }
    }
  }

  if (errs.length) {
    console.error(`VERIFY FAIL (${errs.length} errors):\n` + errs.map(e => '  - ' + e).join('\n'));
    process.exit(1);
  }
  const pngCount = Object.keys(blockTex).length + Object.keys(itemTex).length;
  console.log(`VERIFY PASS: 0 errors (${pngCount} PNGs, ${Object.keys(blockModels).length} block models [${elemCount} elements], ${Object.keys(itemModels).length} item models, ${Object.keys(blockstates).length} blockstates)`);
}

const cmd = process.argv[2] || 'game';
if (cmd === 'game') { writeAll(); verifyAll(); }
else if (cmd === 'verify') { verifyAll(); }
else { console.error('Usage: node tools/rocky_steppe_eco_plants_export.js [game|verify]'); process.exit(1); }
