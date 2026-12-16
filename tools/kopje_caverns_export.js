#!/usr/bin/env node
/**
 * Shallow Kopje Cave Biome (antcolonies:kopje_caverns) — Pass 1
 * Deterministic Asset Exporter & Verifier
 *
 * Approved by user 2026-12-15 via references/rocky_steppe/kopje_caverns_studio.html:
 *   - Travertine Rimstone (+ Slab) (antcolonies:travertine_rimstone, travertine_rimstone_slab)
 *   - Wet Travertine Basin Bed (antcolonies:wet_travertine)
 *   - Kitum Salt-Lick Pillar (antcolonies:kopje_salt_pillar: base / mid / top / stump)
 *   - Mineral Salt Floor Crust (antcolonies:kopje_salt_crust: thin / thick / cluster)
 *   - Travertine Seep Curtain (antcolonies:cave_seep_curtain: body / tip)
 *   - Canonical Biome & Chamber Worldgen Spec (data/antcolonies/rocky_steppe/kopje_caverns_spec.json)
 *
 * Reuses Pass 3 Grotto Kit already exported on neon/studio (e432ed6):
 *   rock_fig_cave_root, grotto_fern, grotto_moss, kopje_salt_vein, kopje_rock_art,
 *   kopje_mineral_salt, kopje_sunbeam_mote, kopje_pool_ripple.
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/kopje_caverns_export.js game
 *   node tools/kopje_caverns_export.js verify
 */
'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');
const DATA = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'data', 'antcolonies');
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
function mulberry32(seed) {
  let a = seed >>> 0;
  return function () {
    a |= 0; a = (a + 0x6D2B79F5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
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
// 1. BLOCK TEXTURES (10 Crisp 16x16 PNGs Matching kopje_caverns_studio.html)
// =============================================================================
function buildAllTextures() {
  const blockTex = {};

  // 1. travertine_rimstone_side — warm ivory-cream & honey-ochre mineral bands
  {
    const buf = newTex();
    for (let y = 0; y < 16; y++) {
      const wave = Math.sin(y * 0.95) * 16 + Math.sin(y * 2.1) * 7;
      for (let x = 0; x < 16; x++) {
        const ripple = Math.sin(x * 0.55 + y * 0.35) * 6;
        const n = (hash2(x + 19, y + 5) - 0.5) * 12;
        setPx(buf, x, y, 212 + wave * 0.85 + ripple + n, 192 + wave * 0.88 + ripple * 0.9 + n, 156 + wave * 0.72 + ripple * 0.7 + n, 255);
      }
    }
    blockTex['travertine_rimstone_side'] = buf;
  }

  // 2. travertine_rimstone_top — concentric mineral terrace rings
  {
    const buf = newTex();
    for (let y = 0; y < 16; y++) {
      for (let x = 0; x < 16; x++) {
        const ring = Math.sin(Math.hypot(x - 7.5, y - 7.5) * 1.15) * 12;
        const n = (hash2(x + 31, y + 11) - 0.5) * 11;
        setPx(buf, x, y, 224 + ring + n, 208 + ring * 0.95 + n, 174 + ring * 0.85 + n, 255);
      }
    }
    blockTex['travertine_rimstone_top'] = buf;
  }

  // 3. wet_travertine — glistening damp warm-ivory & turquoise-mineral basin bed
  {
    const buf = newTex();
    for (let y = 0; y < 16; y++) {
      for (let x = 0; x < 16; x++) {
        const swirl = Math.sin(x * 0.7 - y * 0.5) * 11;
        const n = (hash2(x + 41, y + 17) - 0.5) * 12;
        setPx(buf, x, y, 166 + swirl + n, 186 + swirl + n, 168 + swirl + n, 255);
      }
    }
    blockTex['wet_travertine'] = buf;
  }

  // 4. kopje_salt_pillar_side — fluted pale pinkish-cream crystalline salt
  {
    const buf = newTex();
    for (let y = 0; y < 16; y++) {
      const strata = Math.sin(y * 0.85) * 8;
      for (let x = 0; x < 16; x++) {
        const flute = Math.sin(x * 1.57) * 14;
        const sparkle = hash2(x + 53, y + 29) > 0.91 ? 22 : 0;
        const n = (hash2(x + 13, y + 7) - 0.5) * 10;
        setPx(buf, x, y, 228 + flute + strata + sparkle + n, 219 + flute * 0.95 + strata + sparkle + n, 210 + flute * 0.9 + strata + sparkle + n, 255);
      }
    }
    blockTex['kopje_salt_pillar_side'] = buf;
  }

  // 5. kopje_salt_pillar_base — flared mineral base with horizontal tusk-lick grooves
  {
    const buf = newTex();
    for (let y = 0; y < 16; y++) {
      const groove = (y === 6 || y === 10 || y === 11) ? -20 : 0;
      const earthTint = y > 12 ? (y - 12) * 8 : 0;
      for (let x = 0; x < 16; x++) {
        const flute = Math.sin(x * 1.57) * 10;
        const n = (hash2(x + 61, y + 3) - 0.5) * 12;
        setPx(buf, x, y, 220 + flute + groove - earthTint * 0.6 + n, 208 + flute + groove - earthTint * 0.9 + n, 195 + flute + groove - earthTint * 1.1 + n, 255);
      }
    }
    blockTex['kopje_salt_pillar_base'] = buf;
  }

  // 6. kopje_salt_pillar_top — cleaved crystalline mineral salt cross-section
  {
    const buf = newTex();
    const rnd = mulberry32(2101);
    for (let y = 0; y < 16; y++) {
      const rowBias = (rnd() - 0.5) * 4;
      for (let x = 0; x < 16; x++) {
        const n = (rnd() - 0.5) * 16 + rowBias;
        setPx(buf, x, y, 234 + n, 228 + n * 0.96, 220 + n * 0.92, 255);
      }
    }
    for (let i = 2; i < 14; i++) {
      setPx(buf, i, 2, 206, 198, 190, 255);
      setPx(buf, i, 13, 206, 198, 190, 255);
      setPx(buf, 2, i, 206, 198, 190, 255);
      setPx(buf, 13, i, 206, 198, 190, 255);
    }
    blockTex['kopje_salt_pillar_top'] = buf;
  }

  // 7. kopje_salt_crust_top — sparkling crystalline evaporating floor crust
  {
    const buf = newTex();
    const rnd = mulberry32(2201);
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const edge = Math.hypot(x - 7.5, y - 7.5);
      const keep = edge < 7.8 + (rnd() - 0.4) * 1.6;
      const spark = rnd() > 0.84 ? 22 : (rnd() - 0.5) * 16;
      if (keep) setPx(buf, x, y, 232 + spark, 226 + spark, 218 + spark, 255);
      else setPx(buf, x, y, 0, 0, 0, 0);
    }
    edgeBleed(buf);
    blockTex['kopje_salt_crust_top'] = buf;
  }

  // 8. kopje_salt_crust_side — crisp banded mineral crust rim
  {
    const buf = newTex();
    const rnd = mulberry32(2301);
    for (let y = 0; y < 16; y++) {
      const band = (rnd() - 0.5) * 8;
      for (let x = 0; x < 16; x++) {
        const n = (rnd() - 0.5) * 16 + band;
        setPx(buf, x, y, 224 + n, 216 + n * 0.96, 206 + n * 0.92, 255);
      }
    }
    blockTex['kopje_salt_crust_side'] = buf;
  }

  // 9. cave_seep_curtain — continuous pale cream soda-straw mineral icicle curtain (cutout)
  {
    const buf = newTex();
    const straws = [
      { x: 2, w: 1 }, { x: 5, w: 2 }, { x: 9, w: 1 }, { x: 12, w: 2 }, { x: 14, w: 1 }
    ];
    for (const s of straws) {
      for (let y = 0; y < 16; y++) {
        const w = (y % 5 === 4 && s.w === 2) ? 1 : s.w;
        for (let dx = 0; dx < w; dx++) {
          const hi = dx === 0 ? 12 : -10;
          const n = (hash2(s.x + dx, y + 3) - 0.5) * 10 + hi;
          setPx(buf, s.x + dx, y, 226 + n, 214 + n, 186 + n, 255);
        }
      }
    }
    edgeBleed(buf);
    blockTex['cave_seep_curtain'] = buf;
  }

  // 10. cave_seep_curtain_tip — tapering bottom tips of soda-straw mineral icicles (cutout)
  {
    const buf = newTex();
    const straws = [
      { x: 2, len: 10, w: 1 }, { x: 5, len: 15, w: 2 }, { x: 9, len: 8, w: 1 },
      { x: 12, len: 13, w: 2 }, { x: 14, len: 6, w: 1 }
    ];
    for (const s of straws) {
      for (let y = 0; y < s.len; y++) {
        const w = y > s.len - 4 ? 1 : s.w;
        for (let dx = 0; dx < w; dx++) {
          const hi = dx === 0 ? 12 : -10;
          const n = (hash2(s.x + dx, y) - 0.5) * 10 + hi;
          setPx(buf, s.x + dx, y, 226 + n, 214 + n, 186 + n, 255);
        }
      }
    }
    edgeBleed(buf);
    blockTex['cave_seep_curtain_tip'] = buf;
  }

  return blockTex;
}

// =============================================================================
// 2. BLOCK MODELS, ITEM MODELS & BLOCKSTATES
// =============================================================================
function makeBoxElement(from, to, texTop, texBot, texSide) {
  const [x0, y0, z0] = from;
  const [x1, y1, z1] = to;
  return {
    from, to,
    faces: {
      up:    { texture: texTop,  uv: [x0, z0, x1, z1] },
      down:  { texture: texBot,  uv: [x0, z0, x1, z1] },
      north: { texture: texSide, uv: [x0, 16 - y1, x1, 16 - y0] },
      south: { texture: texSide, uv: [x0, 16 - y1, x1, 16 - y0] },
      east:  { texture: texSide, uv: [z0, 16 - y1, z1, 16 - y0] },
      west:  { texture: texSide, uv: [z0, 16 - y1, z1, 16 - y0] },
    },
  };
}

function buildModelsAndStates() {
  const blockModels = {};
  const itemModels = {};
  const blockstates = {};

  // 1) Travertine Rimstone (Full Block + Slab)
  blockModels['travertine_rimstone'] = {
    parent: 'minecraft:block/cube_bottom_top',
    textures: {
      top: `${NS}:block/travertine_rimstone_top`,
      bottom: `${NS}:block/travertine_rimstone_top`,
      side: `${NS}:block/travertine_rimstone_side`,
    },
  };
  blockstates['travertine_rimstone'] = {
    variants: { '': { model: `${NS}:block/travertine_rimstone` } },
  };
  itemModels['travertine_rimstone'] = { parent: `${NS}:block/travertine_rimstone` };

  blockModels['travertine_rimstone_slab'] = {
    parent: 'minecraft:block/slab',
    textures: {
      top: `${NS}:block/travertine_rimstone_top`,
      bottom: `${NS}:block/travertine_rimstone_top`,
      side: `${NS}:block/travertine_rimstone_side`,
    },
  };
  blockModels['travertine_rimstone_slab_top'] = {
    parent: 'minecraft:block/slab_top',
    textures: {
      top: `${NS}:block/travertine_rimstone_top`,
      bottom: `${NS}:block/travertine_rimstone_top`,
      side: `${NS}:block/travertine_rimstone_side`,
    },
  };
  blockstates['travertine_rimstone_slab'] = {
    variants: {
      'type=bottom': { model: `${NS}:block/travertine_rimstone_slab` },
      'type=top':    { model: `${NS}:block/travertine_rimstone_slab_top` },
      'type=double': { model: `${NS}:block/travertine_rimstone` },
    },
  };
  itemModels['travertine_rimstone_slab'] = { parent: `${NS}:block/travertine_rimstone_slab` };

  // 2) Wet Travertine (Basin Floor)
  blockModels['wet_travertine'] = {
    parent: 'minecraft:block/cube_all',
    textures: { all: `${NS}:block/wet_travertine` },
  };
  blockstates['wet_travertine'] = {
    variants: { '': { model: `${NS}:block/wet_travertine` } },
  };
  itemModels['wet_travertine'] = { parent: `${NS}:block/wet_travertine` };

  // 3) Kitum Salt-Lick Pillar (base / mid / top / stump)
  const saltTextures = {
    top: `${NS}:block/kopje_salt_pillar_top`,
    side: `${NS}:block/kopje_salt_pillar_side`,
    base: `${NS}:block/kopje_salt_pillar_base`,
    particle: `${NS}:block/kopje_salt_pillar_side`,
  };

  blockModels['kopje_salt_pillar_base'] = {
    parent: 'minecraft:block/block',
    textures: saltTextures,
    elements: [
      makeBoxElement([0.6, 0, 0.6], [15.4, 5.6, 15.4], '#top', '#top', '#base'),
      makeBoxElement([2, 5.6, 2], [14, 16, 14], '#top', '#top', '#base'),
      makeBoxElement([0, 0, 5], [2.2, 7.2, 11], '#top', '#top', '#base'),
      makeBoxElement([5, 0, 13.8], [11, 6, 16], '#top', '#top', '#base'),
    ],
  };

  blockModels['kopje_salt_pillar_mid'] = {
    parent: 'minecraft:block/block',
    textures: saltTextures,
    elements: [
      makeBoxElement([2, 0, 2], [14, 16, 14], '#top', '#top', '#side'),
      makeBoxElement([1.2, 2.4, 5.6], [14.8, 13.6, 10.4], '#top', '#top', '#side'),
    ],
  };

  blockModels['kopje_salt_pillar_top'] = {
    parent: 'minecraft:block/block',
    textures: saltTextures,
    elements: [
      makeBoxElement([2, 0, 2], [14, 10, 14], '#top', '#top', '#side'),
      makeBoxElement([0.5, 10, 0.5], [15.5, 16, 15.5], '#top', '#top', '#side'),
    ],
  };

  blockModels['kopje_salt_pillar_stump'] = {
    parent: 'minecraft:block/block',
    textures: saltTextures,
    elements: [
      makeBoxElement([1, 0, 1], [15, 6.7, 15], '#top', '#top', '#base'),
      makeBoxElement([2.6, 6.7, 2.9], [13.1, 12.5, 12.8], '#top', '#top', '#side'),
      makeBoxElement([3.8, 12.5, 3.8], [9.9, 15.4, 9.9], '#top', '#top', '#side'),
    ],
  };

  blockstates['kopje_salt_pillar'] = {
    variants: {
      'part=base':  { model: `${NS}:block/kopje_salt_pillar_base` },
      'part=mid':   { model: `${NS}:block/kopje_salt_pillar_mid` },
      'part=top':   { model: `${NS}:block/kopje_salt_pillar_top` },
      'part=stump': { model: `${NS}:block/kopje_salt_pillar_stump` },
    },
  };
  itemModels['kopje_salt_pillar'] = { parent: `${NS}:block/kopje_salt_pillar_mid` };

  // 4) Mineral Salt Floor Crust (thin / thick / cluster)
  const crustTextures = {
    top: `${NS}:block/kopje_salt_crust_top`,
    side: `${NS}:block/kopje_salt_crust_side`,
    crystal: `${NS}:block/kopje_salt_pillar_side`,
    ctop: `${NS}:block/kopje_salt_pillar_top`,
    particle: `${NS}:block/kopje_salt_crust_side`,
  };

  blockModels['kopje_salt_crust_thin'] = {
    parent: 'minecraft:block/block',
    render_type: 'minecraft:cutout',
    textures: crustTextures,
    elements: [
      makeBoxElement([1, 0, 1], [15, 2, 15], '#top', '#side', '#side'),
    ],
  };

  blockModels['kopje_salt_crust_thick'] = {
    parent: 'minecraft:block/block',
    render_type: 'minecraft:cutout',
    textures: crustTextures,
    elements: [
      makeBoxElement([0.3, 0, 0.3], [15.7, 3.8, 15.7], '#top', '#side', '#side'),
      makeBoxElement([2.9, 3.8, 3.5], [12.5, 5.8, 12.2], '#top', '#side', '#side'),
    ],
  };

  blockModels['kopje_salt_crust_cluster'] = {
    parent: 'minecraft:block/block',
    render_type: 'minecraft:cutout',
    textures: crustTextures,
    elements: [
      makeBoxElement([1, 0, 1], [15, 2.9, 15], '#top', '#side', '#side'),
      makeBoxElement([2.9, 2.9, 3.2], [7.7, 9.0, 7.7], '#ctop', '#side', '#crystal'),
      makeBoxElement([8.3, 2.9, 7.4], [12.8, 7.0, 12.2], '#ctop', '#side', '#crystal'),
      makeBoxElement([5.4, 2.9, 9.3], [8.3, 6.1, 12.2], '#ctop', '#side', '#crystal'),
    ],
  };

  blockstates['kopje_salt_crust'] = {
    variants: {
      'stage=thin':    { model: `${NS}:block/kopje_salt_crust_thin` },
      'stage=thick':   { model: `${NS}:block/kopje_salt_crust_thick` },
      'stage=cluster': { model: `${NS}:block/kopje_salt_crust_cluster` },
    },
  };
  itemModels['kopje_salt_crust'] = { parent: `${NS}:block/kopje_salt_crust_cluster` };

  // 5) Travertine Seep Curtain (body / tip — cutout hanging soda-straw icicles)
  blockModels['cave_seep_curtain_body'] = {
    parent: 'minecraft:block/cross',
    render_type: 'minecraft:cutout',
    textures: { cross: `${NS}:block/cave_seep_curtain` },
  };
  blockModels['cave_seep_curtain_tip'] = {
    parent: 'minecraft:block/cross',
    render_type: 'minecraft:cutout',
    textures: { cross: `${NS}:block/cave_seep_curtain_tip` },
  };
  blockstates['cave_seep_curtain'] = {
    variants: {
      'part=body': { model: `${NS}:block/cave_seep_curtain_body` },
      'part=tip':  { model: `${NS}:block/cave_seep_curtain_tip` },
    },
  };
  itemModels['cave_seep_curtain'] = {
    parent: 'minecraft:item/generated',
    textures: { layer0: `${NS}:block/cave_seep_curtain_tip` },
  };

  return { blockModels, itemModels, blockstates };
}

// =============================================================================
// 3. CANONICAL SHALLOW KOPJE CAVE BIOME SPEC FOR CLAUDE
// =============================================================================
function buildSpec() {
  return {
    biome: 'antcolonies:kopje_caverns',
    parent_surface_biome: 'antcolonies:rocky_steppe',
    approved_studio_reference: 'references/rocky_steppe/kopje_caverns_studio.html',
    approved_date: '2026-12-15',
    vertical_zone: {
      y_min: 32,
      y_max: 64,
      skylight_sinkhole_pierce_to_surface: true,
      note: 'Shallow sunlit subterranean biome sitting directly beneath Rocky Steppe (never deep deepslate). Accessible via Hero Kopje grotto mouths, sloped granite fissures, and open Sun-Shaft Sinkholes.'
    },
    atmosphere_and_lighting: {
      theme: 'Sun-Shaft & Seep-Pool Vaults (grounded African geology; ZERO fantasy glow-fungi or glowing spores)',
      skylight_rule: 'Bright natural sky light enters through Sun-Shaft Sinkholes and narrow roof cracks; connecting Tuff passages and Kitum Salt Galleries stay naturally cool and dim so torches feel atmospheric.',
      water_color: '#3EB0A4',
      water_fog_color: '#1E5450',
      fog_color: '#263038',
      ambience_particles: [
        'antcolonies:kopje_sunbeam_mote (drifting down skylight sinkhole shafts)',
        'antcolonies:kopje_pool_ripple (ripples on terraced rimstone basins & drip impacts)'
      ]
    },
    pure_vanilla_shell_palette: {
      cavern_walls: ['minecraft:tuff', 'minecraft:dripstone_block'],
      sunlit_skylight_lips: ['minecraft:andesite', 'minecraft:dripstone_block'],
      rimstone_accents: ['minecraft:calcite'],
      dry_tunnel_floors: ['minecraft:packed_mud', 'minecraft:tuff'],
      sinkhole_oasis_soil: ['minecraft:rooted_dirt'],
      structural_trim: ['minecraft:tuff_stairs', 'minecraft:tuff_slab', 'minecraft:andesite_stairs', 'minecraft:andesite_wall', 'minecraft:cobblestone'],
      water: 'minecraft:water (1-block shallow clear pools over antcolonies:wet_travertine)'
    },
    new_blocks: {
      travertine_rimstone: {
        id: 'antcolonies:travertine_rimstone',
        slab_id: 'antcolonies:travertine_rimstone_slab',
        role: 'Warm banded ivory-ochre mineral limestone forming curved retaining dams around terraced cave seep-pools.'
      },
      wet_travertine: {
        id: 'antcolonies:wet_travertine',
        role: 'Damp glistening mineral limestone lining 1-block-deep rimstone pool beds; brightens shallow turquoise water under skylights naturally.'
      },
      kopje_salt_pillar: {
        id: 'antcolonies:kopje_salt_pillar',
        states: ['part=base', 'part=mid', 'part=top', 'part=stump'],
        drops: 'antcolonies:kopje_mineral_salt (2-4) or self with Silk Touch',
        role: 'Kitum-Cave-inspired sculpted mineral-salt columns (floor-to-ceiling + tusk-scoured stump). Landmark + future wildlife salt-lick lure (elephants, hyraxes, cape buffalo).'
      },
      kopje_salt_crust: {
        id: 'antcolonies:kopje_salt_crust',
        states: ['stage=thin', 'stage=thick', 'stage=cluster'],
        drops: 'antcolonies:kopje_mineral_salt (1-2) or self with Silk Touch',
        role: 'Sparkling crystalline salt floor crusts ringing Kitum Salt Pillars and evaporating outer rimstone edges.'
      },
      cave_seep_curtain: {
        id: 'antcolonies:cave_seep_curtain',
        states: ['part=body', 'part=tip'],
        role: 'Delicate pale cream travertine soda-straw icicles hanging 1-3 blocks from skylight rims and cavern arches; emits occasional water drips (non-damaging).'
      }
    },
    reused_pass3_grotto_kit: [
      'antcolonies:rock_fig_cave_root',
      'antcolonies:grotto_fern',
      'antcolonies:grotto_moss',
      'antcolonies:kopje_salt_vein',
      'antcolonies:kopje_rock_art',
      'antcolonies:kopje_mineral_salt',
      'antcolonies:kopje_sunbeam_mote',
      'antcolonies:kopje_pool_ripple'
    ],
    signature_chambers: {
      sun_shaft_sinkhole_dome: {
        diameter_blocks: [10, 16],
        skylight_opening_blocks: [4, 7],
        features: [
          'Opens straight up into Rocky Steppe surface (preferentially beside a Kopje rim & perched Red-Leaved Rock Fig)',
          'Hanging curtains of antcolonies:rock_fig_cave_root (4-9b) + antcolonies:cave_seep_curtain (1-3b)',
          'Sunlit central minecraft:rooted_dirt oasis island blanketed in antcolonies:grotto_moss & antcolonies:grotto_fern',
          'Surrounding 1-block rainwater ring pool feeding downhill into Rimstone Terraces'
        ]
      },
      stepped_rimstone_terraces: {
        tiers: [3, 4],
        step_drop_blocks: 1,
        features: [
          'Curved crescent dams of antcolonies:travertine_rimstone + antcolonies:travertine_rimstone_slab + minecraft:calcite',
          '1-block-deep minecraft:water basins over antcolonies:wet_travertine beds with spilling waterfall lips',
          'Evaporating antcolonies:kopje_salt_crust along dry outer shelves'
        ]
      },
      kitum_salt_lick_gallery: {
        diameter_blocks: [10, 14],
        lighting: 'Dim shaded cool tuff chamber connected off sunlit sinkholes/terraces',
        features: [
          'Walls streaked with antcolonies:kopje_salt_vein on minecraft:tuff',
          '2-4 floor-to-ceiling antcolonies:kopje_salt_pillar columns + 1-2 tusk-scoured part=stump columns',
          'Clustered antcolonies:kopje_salt_crust (thin/thick/cluster) across dry packed-mud/tuff floor',
          'Rare sheltered antcolonies:kopje_rock_art ochre mural on dry back ledges (~1 in 3 galleries)'
        ]
      }
    }
  };
}

// =============================================================================
// 4. WRITE & VERIFY ENGINE
// =============================================================================
function ensureDir(p) { fs.mkdirSync(p, { recursive: true }); }

function writeAll() {
  const bTexDir = path.join(ASSETS, 'textures', 'block');
  const bmDir = path.join(ASSETS, 'models', 'block');
  const imDir = path.join(ASSETS, 'models', 'item');
  const bsDir = path.join(ASSETS, 'blockstates');
  const specDir = path.join(DATA, 'rocky_steppe');
  [bTexDir, bmDir, imDir, bsDir, specDir].forEach(ensureDir);

  const blockTex = buildAllTextures();
  const { blockModels, itemModels, blockstates } = buildModelsAndStates();
  const spec = buildSpec();

  let pngCount = 0;
  for (const [name, buf] of Object.entries(blockTex)) {
    fs.writeFileSync(path.join(bTexDir, `${name}.png`), encodePng(16, 16, buf));
    pngCount++;
  }
  for (const [name, obj] of Object.entries(blockModels)) {
    fs.writeFileSync(path.join(bmDir, `${name}.json`), JSON.stringify(obj, null, 2) + '\n');
  }
  for (const [name, obj] of Object.entries(itemModels)) {
    fs.writeFileSync(path.join(imDir, `${name}.json`), JSON.stringify(obj, null, 2) + '\n');
  }
  for (const [name, obj] of Object.entries(blockstates)) {
    fs.writeFileSync(path.join(bsDir, `${name}.json`), JSON.stringify(obj, null, 2) + '\n');
  }
  fs.writeFileSync(path.join(specDir, 'kopje_caverns_spec.json'), JSON.stringify(spec, null, 2) + '\n');

  console.log(`EXPORT OK: ${pngCount} PNGs, ${Object.keys(blockModels).length} block models, ${Object.keys(itemModels).length} item models, ${Object.keys(blockstates).length} blockstates + 1 spec`);
}

function verifyAll() {
  const errs = [];
  const blockTex = buildAllTextures();
  const { blockModels, itemModels, blockstates } = buildModelsAndStates();

  // 1. Verify PNGs
  let pngCount = 0;
  for (const name of Object.keys(blockTex)) {
    const p = path.join(ASSETS, 'textures', 'block', `${name}.png`);
    if (!fs.existsSync(p)) { errs.push(`Missing PNG: ${p}`); continue; }
    const dec = decodePng(fs.readFileSync(p));
    if (dec.w !== 16 || dec.h !== 16) errs.push(`Bad PNG size ${name}: ${dec.w}x${dec.h}`);
    let opaque = 0;
    for (let i = 3; i < dec.rgba.length; i += 4) if (dec.rgba[i] > 0) opaque++;
    if (opaque === 0) errs.push(`Blank PNG: ${name}`);
    pngCount++;
  }

  // 2. Verify Block Models (textures, bounds, UVs, CompositePartsTest)
  let elemCount = 0;
  for (const name of Object.keys(blockModels)) {
    const p = path.join(ASSETS, 'models', 'block', `${name}.json`);
    if (!fs.existsSync(p)) { errs.push(`Missing block model: ${name}`); continue; }
    const j = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (j.loader === 'neoforge:composite') {
      if (j.ambientocclusion !== false) errs.push(`CompositePartsTest: ${name} missing ambientocclusion:false`);
      for (const [ck, child] of Object.entries(j.children || {})) {
        if (child.render_type !== 'minecraft:cutout') errs.push(`CompositePartsTest: ${name}.${ck} missing render_type:minecraft:cutout`);
      }
    }
    for (const [tk, tv] of Object.entries(j.textures || {})) {
      if (tv.startsWith(`${NS}:`)) {
        const rel = tv.slice(NS.length + 1);
        const tp = path.join(ASSETS, 'textures', `${rel}.png`);
        if (!fs.existsSync(tp)) errs.push(`Model ${name} missing texture ${tk} -> ${tv}`);
      }
    }
    for (const el of (j.elements || [])) {
      elemCount++;
      for (let i = 0; i < 3; i++) {
        if (el.from[i] < -16 || el.from[i] > 32 || el.to[i] < -16 || el.to[i] > 32) {
          errs.push(`Model ${name} element out of [-16,32] bounds`);
        }
      }
      for (const [fk, fv] of Object.entries(el.faces || {})) {
        if (fv.uv) {
          for (const u of fv.uv) if (u < 0 || u > 16) errs.push(`Model ${name} face ${fk} UV out of [0,16]: ${u}`);
        }
      }
    }
  }

  // 3. Verify Blockstates
  for (const name of Object.keys(blockstates)) {
    const p = path.join(ASSETS, 'blockstates', `${name}.json`);
    if (!fs.existsSync(p)) { errs.push(`Missing blockstate: ${name}`); continue; }
    const j = JSON.parse(fs.readFileSync(p, 'utf8'));
    for (const [vk, vv] of Object.entries(j.variants || {})) {
      const m = vv.model;
      if (m && m.startsWith(`${NS}:block/`)) {
        const mp = path.join(ASSETS, 'models', 'block', `${m.slice(NS.length + 7)}.json`);
        if (!fs.existsSync(mp)) errs.push(`Blockstate ${name}[${vk}] missing model ${m}`);
      }
    }
  }

  // 4. Verify Item Models
  for (const name of Object.keys(itemModels)) {
    const p = path.join(ASSETS, 'models', 'item', `${name}.json`);
    if (!fs.existsSync(p)) { errs.push(`Missing item model: ${name}`); continue; }
    const j = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (j.parent && j.parent.startsWith(`${NS}:block/`)) {
      const mp = path.join(ASSETS, 'models', 'block', `${j.parent.slice(NS.length + 7)}.json`);
      if (!fs.existsSync(mp)) errs.push(`Item ${name} missing parent ${j.parent}`);
    }
    for (const [tk, tv] of Object.entries(j.textures || {})) {
      if (tv.startsWith(`${NS}:`)) {
        const tp = path.join(ASSETS, 'textures', `${tv.slice(NS.length + 1)}.png`);
        if (!fs.existsSync(tp)) errs.push(`Item ${name} missing texture ${tk} -> ${tv}`);
      }
    }
  }

  // 5. Verify Spec JSON
  const specPath = path.join(DATA, 'rocky_steppe', 'kopje_caverns_spec.json');
  if (!fs.existsSync(specPath)) errs.push('Missing kopje_caverns_spec.json');
  else JSON.parse(fs.readFileSync(specPath, 'utf8'));

  if (errs.length) {
    console.error(`VERIFY FAIL (${errs.length} errors):\n` + errs.map(e => '  - ' + e).join('\n'));
    process.exit(1);
  }
  console.log(`VERIFY PASS: 0 errors (${pngCount} PNGs, ${Object.keys(blockModels).length} block models [${elemCount} elements], ${Object.keys(itemModels).length} item models, ${Object.keys(blockstates).length} blockstates + 1 spec)`);
}

const cmd = process.argv[2] || 'game';
if (cmd === 'game') {
  writeAll();
  verifyAll();
} else if (cmd === 'verify') {
  verifyAll();
} else {
  console.error('Usage: node tools/kopje_caverns_export.js [game|verify]');
  process.exit(1);
}
