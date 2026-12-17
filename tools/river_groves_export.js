#!/usr/bin/env node
/**
 * Rocky Steppe Remake — 5 Zoned River Grove Trees + Stepped Cascade River Assets
 * Complete Deterministic Asset Exporter & Verifier
 *
 * Approved by user 2026-12-16 / 2026-12-17 across 3 live 3D studios:
 *   - Stage 1 (references/rocky_steppe/river_groves_stage1_studio.html):
 *       All 5 African highland river-grove trees approved & zoned naturally along the stepped granite river
 *       with solid 16px player-breakable trunks -> smooth 12px collars/roots -> sculpted 8px limbs (acacia_limb).
 *   - Worldgen (references/rocky_steppe/rocky_steppe_worldgen_sim.html):
 *       900x900 Imperceptible 1-in-32 wavy climb (+12b over ~380b starting deep in surrounding savanna inside
 *       river_lift), 40-60b turquoise pools + 2-block waterfall drops + scenic double-cascade ledge, Hybrid
 *       river endings (Plunge-Pool Oasis on dry plains / Y63 Savanna River Merge on wet woodland), zero lichens,
 *       far-apart Kopjes (28b river buffer) + Red-Leaved Rock Figs + sparse Corkwoods + Kopje Caverns.
 *   - Pass 2 (references/rocky_steppe/river_groves_pass2_studio.html):
 *       All 30 sculpted trees (5 species x 6 stages: sapling, young, form_a, form_b, ancient, dead_snag +
 *       fallen branches, planks, seedlings, willow hanging drapes, edible waterberry fruit) + 6-frame waterfall
 *       cascade particles & wet granite river blocks.
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/river_groves_export.js game
 *   node tools/river_groves_export.js verify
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
// 1. ZERO-DEPENDENCY PNG ENCODER / DECODER & PIXEL HELPERS
// =============================================================================
const CRC_TABLE = new Uint32Array(256);
for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1); CRC_TABLE[n] = c >>> 0; }
function crc32(buf) { let c = 0xffffffff; for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; }
function pngChunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length, 0);
  const t = Buffer.from(type, 'ascii');
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(Buffer.concat([t, data])), 0);
  return Buffer.concat([len, t, data, crc]);
}
function encodePng(w, h, rgba) {
  const raw = Buffer.alloc(h * (1 + w * 4));
  for (let y = 0; y < h; y++) { raw[y * (1 + w * 4)] = 0; rgba.copy(raw, y * (1 + w * 4) + 1, y * w * 4, (y + 1) * w * 4); }
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]), pngChunk('IHDR', ihdr), pngChunk('IDAT', zlib.deflateSync(raw, { level: 9 })), pngChunk('IEND', Buffer.alloc(0))]);
}
function decodePng(buf) {
  if (buf.subarray(0, 8).toString('hex') !== '89504e470d0a1a0a') throw new Error('Invalid PNG header');
  let pos = 8, w = 0, h = 0, ct = 6; const idat = [];
  while (pos < buf.length) {
    const len = buf.readUInt32BE(pos), type = buf.toString('ascii', pos + 4, pos + 8), data = buf.subarray(pos + 8, pos + 8 + len);
    if (type === 'IHDR') { w = data.readUInt32BE(0); h = data.readUInt32BE(4); ct = data[9]; }
    else if (type === 'IDAT') idat.push(data);
    pos += 12 + len;
  }
  const raw = zlib.inflateSync(Buffer.concat(idat));
  const bpp = ct === 6 ? 4 : 3;
  const rgba = Buffer.alloc(w * h * 4);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const si = y * (1 + w * bpp) + 1 + x * bpp, di = (y * w + x) * 4;
    rgba[di] = raw[si]; rgba[di+1] = raw[si+1]; rgba[di+2] = raw[si+2]; rgba[di+3] = bpp === 4 ? raw[si+3] : 255;
  }
  return { w, h, rgba };
}

function hash2(x, y, s = 1337) {
  let n = Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(s | 0, 1442695041);
  n = Math.imul(n ^ (n >>> 13), 1274126177);
  return ((n ^ (n >>> 16)) >>> 0) / 4294967295;
}
function vnoise2(x, z, s = 101) {
  const ix = Math.floor(x), iz = Math.floor(z), fx = x - ix, fz = z - iz;
  const ux = fx * fx * (3 - 2 * fx), uz = fz * fz * (3 - 2 * fz);
  const a = hash2(ix, iz, s), b = hash2(ix + 1, iz, s), c = hash2(ix, iz + 1, s), d = hash2(ix + 1, iz + 1, s);
  return (a + (b - a) * ux) * (1 - uz) + (c + (d - c) * ux) * uz;
}
function clamp(v, lo, hi) { return v < lo ? lo : (v > hi ? hi : v); }
function clamp255(n) { return n < 0 ? 0 : (n > 255 ? 255 : Math.round(n)); }
function hexRgb(hex) { const v = parseInt(hex.slice(1), 16); return [(v >> 16) & 255, (v >> 8) & 255, v & 255]; }
function mixRgb(a, b, t) { return [clamp255(a[0] + (b[0] - a[0]) * t), clamp255(a[1] + (b[1] - a[1]) * t), clamp255(a[2] + (b[2] - a[2]) * t)]; }
function mulRgb(c, m) { return [clamp255(c[0] * m), clamp255(c[1] * m), clamp255(c[2] * m)]; }
function newTex(w = 16, h = 16) { return Buffer.alloc(w * h * 4); }
function setPx(buf, x, y, r, g, b, a = 255, w = 16) {
  if (x < 0 || x >= w || y < 0 || y >= w) return;
  const o = (y * w + x) * 4;
  buf[o] = clamp255(r); buf[o+1] = clamp255(g); buf[o+2] = clamp255(b); buf[o+3] = clamp255(a);
}
// Halo-free RGB edge-bleed onto transparent texels for Minecraft cutout_mipped mipmaps
function edgeBleed(buf, w = 16, h = 16, passes = 4) {
  let src = Buffer.from(buf);
  for (let p = 0; p < passes; p++) {
    const dst = Buffer.from(src);
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      const o = (y * w + x) * 4;
      if (src[o + 3] > 0) continue;
      let sr = 0, sg = 0, sb = 0, cnt = 0;
      for (const [dx, dy] of [[1,0],[-1,0],[0,1],[0,-1],[1,1],[-1,-1],[1,-1],[-1,1]]) {
        const nx = x + dx, ny = y + dy;
        if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;
        const no = (ny * w + nx) * 4;
        if (src[no + 3] > 0) { sr += src[no]; sg += src[no + 1]; sb += src[no + 2]; cnt++; }
      }
      if (cnt > 0) { dst[o] = Math.round(sr / cnt); dst[o+1] = Math.round(sg / cnt); dst[o+2] = Math.round(sb / cnt); }
    }
    src = dst;
  }
  // Keep original alpha intact while applying bled RGB
  for (let i = 0; i < buf.length; i += 4) {
    if (buf[i + 3] === 0) { buf[i] = src[i]; buf[i+1] = src[i+1]; buf[i+2] = src[i+2]; }
  }
}

// =============================================================================
// 2. SPECIES DEFINITIONS (ALL 5 APPROVED ROCKY STEPPE RIVER GROVE TREES)
// =============================================================================
const SPECIES = [
  {
    id: 'river_willow',
    name: 'African River Willow',
    sci: 'Salix mucronata',
    seed: 1001,
    bark: { base: '#5A5045', hi: '#786B5D', dk: '#3D352D', flute: 1.35, smooth: false },
    dead: { base: '#ABA296', hi: '#C8C0B4', dk: '#746C61', silver: '#C6C0B6' },
    plank: { base: '#968773', hi: '#B2A38F', dk: '#6B5E4E' },
    ring: { light: '#B8A68E', mid: '#98856D', dk: '#6D5D49' },
    leaves: {
      normal:   { d: '#45723D', m: '#629452', l: '#82B36C', dens: 0.78, ac: '#95B596', acP: 0.18 },
      shade:    { d: '#4F7054', m: '#6E9172', l: '#90B094', dens: 0.80, ac: '#A6C2A8', acP: 0.14 },
      scorched: { d: '#645A31', m: '#8F8245', l: '#B4A558', dens: 0.74 }
    },
    hasDrape: true,
    hasFruit: false,
    seedlingCol: { stem: '#5A5045', leaf: '#629452', hi: '#92B094' },
    zone: 'Calm turquoise river pools (bankDist 2.2-3.8b, away from waterfall drops), leaning toward the water with >=2.8b bank headroom.',
    stages: {
      sapling: { height_blocks: [2.2, 2.6], block: 'antcolonies:river_willow_seedling' },
      young:   { height_blocks: [5.4, 6.2], crown_width_blocks: [4.2, 5.2], trunk_full_blocks: 2 },
      form_a:  { name: 'Bank-Arching Curtain', weight: 0.58, height_blocks: [9.0, 9.8], crown_width_blocks: [8.8, 10.2], trunk_full_blocks: 4, drape_drop_blocks: [1, 3] },
      form_b:  { name: 'Twin-Arch Pool Leaner', weight: 0.42, height_blocks: [8.4, 9.2], crown_width_blocks: [8.4, 9.6], trunk_full_blocks: 3, drape_drop_blocks: [1, 3] },
      ancient: { name: 'Ancient River Willow Elder', height_blocks: [10.6, 11.6], crown_width_blocks: [10.6, 12.0], trunk_cluster_blocks: 3, drape_drop_blocks: [1, 3] },
      dead_snag: { height_blocks: [7.8, 8.8], ground_scatter: { block: 'antcolonies:river_willow_fallen_branch', count: [2, 3], radius_blocks: [1.5, 4.0] } }
    }
  },
  {
    id: 'waterberry',
    name: 'African Waterberry',
    sci: 'Syzygium cordatum',
    seed: 1101,
    bark: { base: '#7D776E', hi: '#9B9489', dk: '#57514A', flute: 1.05, smooth: false },
    dead: { base: '#BCB6AC', hi: '#D4CFC6', dk: '#827C73', silver: '#D2CEC7' },
    plank: { base: '#A17C6B', hi: '#BD9987', dk: '#735345' },
    ring: { light: '#C8A594', mid: '#A6806E', dk: '#7A5848' },
    leaves: {
      normal:   { d: '#255849', m: '#387662', l: '#52967D', dens: 0.85 },
      shade:    { d: '#1B4438', m: '#2C6150', l: '#3F7C67', dens: 0.88 },
      fruiting: { d: '#245446', m: '#36725E', l: '#4F9279', dens: 0.86, berries: true },
      scorched: { d: '#4D5234', m: '#757B48', l: '#99A05D', dens: 0.80 }
    },
    hasDrape: false,
    hasFruit: true,
    fruitId: 'waterberry',
    seedlingCol: { stem: '#7D776E', leaf: '#387662', hi: '#52967D' },
    zone: 'Directly beside 2-block granite waterfall drops & cascade ledges (nearDrop <= 6b, bankDist 2.5-4.8b). Flared 12->8px roots grip stepped granite!',
    stages: {
      sapling: { height_blocks: [2.1, 2.5], block: 'antcolonies:waterberry_seedling' },
      young:   { height_blocks: [5.4, 6.2], crown_width_blocks: [4.2, 5.2], trunk_full_blocks: 2 },
      form_a:  { name: 'Granite Gorge Cloud', weight: 0.55, height_blocks: [9.4, 10.2], crown_width_blocks: [8.6, 9.8], trunk_full_blocks: 4, buttress_blocks: 1 },
      form_b:  { name: 'Cascade Cliff-Ledge Clinger', weight: 0.45, height_blocks: [8.8, 9.6], crown_width_blocks: [8.2, 9.4], trunk_full_blocks: 3, ledge_draping_roots: [2, 3] },
      ancient: { name: 'Ancient Cascade Waterberry', height_blocks: [11.0, 12.0], crown_width_blocks: [10.6, 11.8], trunk_cluster_blocks: 3 },
      dead_snag: { height_blocks: [8.0, 9.0], ground_scatter: { block: 'antcolonies:waterberry_fallen_branch', count: [2, 3], radius_blocks: [1.5, 4.0] } }
    }
  },
  {
    id: 'wild_olive',
    name: 'African Wild Olive',
    sci: 'Olea europaea subsp. cuspidata',
    seed: 1201,
    bark: { base: '#71675A', hi: '#908576', dk: '#4E463C', flute: 1.45, smooth: false },
    dead: { base: '#C0B7A7', hi: '#DAD2C4', dk: '#867D70', silver: '#D6D0C5' },
    plank: { base: '#B4915C', hi: '#CFAF7A', dk: '#806338' },
    ring: { light: '#D4B684', mid: '#B4915C', dk: '#7E6034' },
    leaves: {
      normal:   { d: '#3D572E', m: '#54733F', l: '#709054', dens: 0.84, ac: '#90A68B', acP: 0.12 },
      silver:   { d: '#6A846B', m: '#88A286', l: '#A7BFA4', dens: 0.84, ac: '#54733F', acP: 0.16 },
      scorched: { d: '#665E3B', m: '#8E8454', l: '#B2A86E', dens: 0.78 }
    },
    hasDrape: false,
    hasFruit: false,
    seedlingCol: { stem: '#71675A', leaf: '#54733F', hi: '#A7BFA4' },
    zone: 'Drier upper granite benches along the outer river-grove rim (bankDist 4.5-8.0b, mid-to-upper plateau), framing the transition to open Quiver Aloe granite.',
    stages: {
      sapling: { height_blocks: [2.1, 2.5], block: 'antcolonies:wild_olive_seedling' },
      young:   { height_blocks: [5.0, 5.8], crown_width_blocks: [4.2, 5.0], trunk_full_blocks: 2 },
      form_a:  { name: 'Sculpted Tiered Highland', weight: 0.55, height_blocks: [8.6, 9.4], crown_width_blocks: [8.4, 9.6], trunk_full_blocks: 3 },
      form_b:  { name: 'Twin-Fork Bonsai Olive', weight: 0.45, height_blocks: [8.8, 9.6], crown_width_blocks: [8.6, 9.8], trunk_cluster_blocks: 2 },
      ancient: { name: 'Ancient Fluted Wild Olive', height_blocks: [10.4, 11.2], crown_width_blocks: [10.4, 11.6], trunk_cluster_blocks: 3 },
      dead_snag: { height_blocks: [7.6, 8.6], ground_scatter: { block: 'antcolonies:wild_olive_fallen_branch', count: [2, 3], radius_blocks: [1.5, 4.0] } }
    }
  },
  {
    id: 'river_bushwillow',
    name: 'River Bushwillow',
    sci: 'Combretum erythrophyllum',
    seed: 1301,
    bark: { base: '#B3ACA0', hi: '#CEC8BD', dk: '#857E73', flute: 0.80, smooth: true },
    dead: { base: '#CFCBC2', hi: '#E4E0D8', dk: '#99948B', silver: '#DFDCD5' },
    plank: { base: '#C4B38A', hi: '#DDD0AA', dk: '#94835C' },
    ring: { light: '#E0D3B2', mid: '#C4B38A', dk: '#93825C' },
    leaves: {
      normal:   { d: '#4B7732', m: '#689944', l: '#89B85B', dens: 0.78 },
      gold:     { d: '#7E963B', m: '#B89E40', l: '#DCB952', dens: 0.78, ac: '#689944', acP: 0.28 },
      russet:   { d: '#8B5A34', m: '#B5693C', l: '#D68D4A', dens: 0.76, ac: '#C4A042', acP: 0.30 },
      scorched: { d: '#76512B', m: '#9E703A', l: '#C4924C', dens: 0.72 }
    },
    hasDrape: false,
    hasFruit: false,
    seedlingCol: { stem: '#B3ACA0', leaf: '#689944', hi: '#DCB952' },
    zone: 'Wide sunny inside bends & gravel terraces (bankDist 2.8-5.8b), bringing golden-green & warm russet foliage across sunlit river bends.',
    stages: {
      sapling: { height_blocks: [2.2, 2.6], block: 'antcolonies:river_bushwillow_seedling' },
      young:   { height_blocks: [5.4, 6.2], crown_width_blocks: [4.4, 5.4], trunk_full_blocks: 2 },
      form_a:  { name: 'Sunlit V-Arch Bend Tree', weight: 0.55, height_blocks: [9.4, 10.2], crown_width_blocks: [8.8, 10.0], trunk_full_blocks: 4 },
      form_b:  { name: 'Low Spreading Golden Canopy', weight: 0.45, height_blocks: [8.8, 9.6], crown_width_blocks: [9.0, 10.2], trunk_full_blocks: 3 },
      ancient: { name: 'Ancient River Bushwillow', height_blocks: [11.0, 11.8], crown_width_blocks: [10.8, 12.0], trunk_cluster_blocks: 3 },
      dead_snag: { height_blocks: [8.0, 9.0], ground_scatter: { block: 'antcolonies:river_bushwillow_fallen_branch', count: [2, 3], radius_blocks: [1.5, 4.0] } }
    }
  },
  {
    id: 'fever_tree',
    name: 'African Fever Tree',
    sci: 'Vachellia xanthophloea',
    seed: 1401,
    bark: { base: '#C2C162', hi: '#DCDA80', dk: '#939644', flute: 0.65, smooth: true },
    dead: { base: '#CCC7AD', hi: '#E2DEC8', dk: '#969179', silver: '#DEDAD0' },
    plank: { base: '#B8AF74', hi: '#D2CA92', dk: '#877F4C' },
    ring: { light: '#DBD3A0', mid: '#B8AF74', dk: '#88804E' },
    leaves: {
      normal:   { d: '#3E7232', m: '#5A9446', l: '#7CB55E', dens: 0.70 },
      shade:    { d: '#305B27', m: '#487B39', l: '#64984D', dens: 0.74 },
      scorched: { d: '#6E6832', m: '#9A8F44', l: '#C2B65A', dens: 0.66 }
    },
    hasDrape: false,
    hasFruit: false,
    seedlingCol: { stem: '#C2C162', leaf: '#5A9446', hi: '#7CB55E' },
    zone: 'Rare tall skyline sentinel at the lower plateau mouth (plateauT < 0.25) & ringing the terminal Plunge-Pool Oasis on dry plains.',
    stages: {
      sapling: { height_blocks: [2.6, 3.0], block: 'antcolonies:fever_tree_seedling' },
      young:   { height_blocks: [6.8, 7.6], crown_width_blocks: [4.8, 5.8], trunk_full_blocks: 3 },
      form_a:  { name: 'Luminous Umbrella Pillar', weight: 0.55, height_blocks: [13.0, 14.0], crown_width_blocks: [9.6, 11.0], trunk_full_blocks: 6 },
      form_b:  { name: 'Double-Tier Grove Spire', weight: 0.45, height_blocks: [13.8, 14.8], crown_width_blocks: [9.2, 10.6], trunk_full_blocks: 7 },
      ancient: { name: 'Cathedral Fever Tree', height_blocks: [14.8, 16.0], crown_width_blocks: [11.2, 12.6], trunk_cluster_blocks: 3 },
      dead_snag: { height_blocks: [11.5, 13.0], ground_scatter: { block: 'antcolonies:fever_tree_fallen_branch', count: [2, 3], radius_blocks: [1.8, 4.5] } }
    }
  }
];

// =============================================================================
// 3. TEXTURE GENERATORS (16x16 BLOCK, ITEM & 6-FRAME CASCADE PARTICLE PNGs)
// =============================================================================
function makeBarkPair(cfg, seed) {
  const side = newTex(), top = newTex();
  const b = hexRgb(cfg.base), hi = hexRgb(cfg.hi), dk = hexRgb(cfg.dk);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const wave = Math.sin(x * cfg.flute + Math.sin(y * 0.35 + seed) * 0.7) * 0.5 + 0.5;
    const grain = (hash2(x, Math.floor(y / 2), seed) - 0.5) * (cfg.smooth ? 0.10 : 0.18);
    let col = mixRgb(dk, hi, cfg.smooth ? (0.36 + wave * 0.34) : (0.18 + wave * 0.62));
    col = mulRgb(mixRgb(col, b, 0.38), 1.0 + grain);
    if (!cfg.smooth && (x + Math.floor(y / 5)) % 4 === 0 && hash2(x, y, seed + 7) > 0.38) col = mixRgb(col, dk, 0.52);
    if (cfg.smooth && y % 5 === 2 && hash2(Math.floor(x / 2), y, seed + 13) > 0.68) col = mixRgb(col, dk, 0.28);
    setPx(side, x, y, col[0], col[1], col[2], 255);

    const nt = vnoise2(x * 0.5, y * 0.5, seed + 31);
    const ct = mulRgb(mixRgb(mixRgb(dk, hi, 0.30 + nt * 0.48), b, 0.42), 0.94 + (hash2(x, y, seed + 41) - 0.5) * 0.14);
    setPx(top, x, y, ct[0], ct[1], ct[2], 255);
  }
  return { side, top };
}

function makeLogEnd(barkCfg, ringCfg, seed) {
  const buf = newTex();
  const bk = hexRgb(barkCfg.base), bkD = hexRgb(barkCfg.dk);
  const rL = hexRgb(ringCfg.light), rM = hexRgb(ringCfg.mid), rD = hexRgb(ringCfg.dk);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const edge = x === 0 || x === 15 || y === 0 || y === 15;
    const n = (hash2(x, y, seed + 59) - 0.5) * 0.14;
    if (edge) {
      const c = mulRgb((x + y) % 3 === 0 ? bkD : bk, 1.0 + n);
      setPx(buf, x, y, c[0], c[1], c[2], 255);
    } else {
      const r = Math.hypot(x - 7.5, y - 7.5);
      const ring = Math.sin(r * 2.15) * 0.5 + 0.5;
      let c = r < 2.1 ? rD : (ring > 0.55 ? rL : rM);
      c = mulRgb(c, 1.0 + n);
      setPx(buf, x, y, c[0], c[1], c[2], 255);
    }
  }
  return buf;
}

function makePlanks(cfg, seed) {
  const buf = newTex();
  const b = hexRgb(cfg.base), hi = hexRgb(cfg.hi), dk = hexRgb(cfg.dk);
  const splits = [3, 10, 6, 13];
  for (let y = 0; y < 16; y++) {
    const row = Math.floor(y / 4), ly = y % 4, sx = splits[row];
    for (let x = 0; x < 16; x++) {
      const grain = (hash2(Math.floor(x / 2), y, seed) - 0.5) * 0.14 + (hash2(x, y, seed + 17) - 0.5) * 0.08;
      let col = mulRgb(b, 1.0 + grain);
      if (ly === 0) col = mixRgb(col, dk, 0.62);
      else if (ly === 1) col = mixRgb(col, hi, 0.34);
      else if (ly === 3) col = mixRgb(col, dk, 0.24);
      if (x === sx) col = mixRgb(col, dk, 0.60);
      else if (x === (sx + 1) % 16) col = mixRgb(col, hi, 0.25);
      setPx(buf, x, y, col[0], col[1], col[2], 255);
    }
  }
  return buf;
}

function makeLeaves(cfg, seed) {
  const buf = newTex();
  const dC = hexRgb(cfg.d), mC = hexRgb(cfg.m), lC = hexRgb(cfg.l);
  const ac = cfg.ac ? hexRgb(cfg.ac) : null;
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const n = vnoise2(x * 0.58, y * 0.58, seed) * 0.54 + hash2(x, y, seed + 7) * 0.46;
    if (n < (1.0 - cfg.dens)) {
      setPx(buf, x, y, dC[0], dC[1], dC[2], 0);
    } else {
      const sh = vnoise2(x * 0.44 + 2.3, y * 0.44 - 1.5, seed + 23);
      let col = sh > 0.63 ? lC : (sh < 0.34 ? dC : mC);
      if (ac && hash2(x, y, seed + 53) < (cfg.acP || 0)) col = ac;
      setPx(buf, x, y, col[0], col[1], col[2], 255);
    }
  }
  if (cfg.berries) {
    for (const [bx, by] of [[3,4],[4,4],[3,5],[10,3],[11,3],[11,4],[6,10],[7,10],[7,11],[12,11],[13,11]]) {
      setPx(buf, bx, by, (bx+by)%2 ? 124 : 88, (bx+by)%2 ? 62 : 42, (bx+by)%2 ? 152 : 116, 255);
    }
  }
  edgeBleed(buf);
  return buf;
}

function makeWillowDrapes() {
  const mid = newTex(), tip = newTex();
  const wdD = hexRgb('#497343'), wdM = hexRgb('#69975A'), wdS = hexRgb('#92B094');
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const col = x % 4;
    const strand = (col === 1 || col === 2) && (hash2(x, Math.floor(y / 2), 1031) > 0.16);
    const tick = (col === 0 || col === 3) && ((y + Math.floor(x / 4) * 2) % 3 === 1) && hash2(x, y, 1033) > 0.35;
    if (strand || tick) {
      const co = (x % 8 < 4) ? ((y % 3 === 0) ? wdS : wdM) : ((y % 4 === 0) ? wdD : wdM);
      setPx(mid, x, y, co[0], co[1], co[2], 255);
    }
    const tipMax = 11 + Math.floor(hash2(Math.floor(x / 4), 1, 1039) * 5);
    if ((strand || (tick && y < tipMax - 3)) && y < tipMax) {
      const co = y > tipMax - 4 ? wdS : ((y % 3 === 0) ? wdS : wdM);
      setPx(tip, x, y, co[0], co[1], co[2], 255);
    }
  }
  edgeBleed(mid); edgeBleed(tip);
  return { mid, tip };
}

function makeSeedlingTex(col, seed) {
  const buf = newTex();
  const st = hexRgb(col.stem), lf = hexRgb(col.leaf), hi = hexRgb(col.hi);
  for (let y = 8; y < 15; y++) {
    setPx(buf, 7, y, st[0], st[1], st[2], 255);
    setPx(buf, 8, y, st[0] * 0.85, st[1] * 0.85, st[2] * 0.85, 255);
  }
  setPx(buf, 6, 14, st[0] * 0.8, st[1] * 0.8, st[2] * 0.8, 255);
  setPx(buf, 9, 14, st[0] * 0.8, st[1] * 0.8, st[2] * 0.8, 255);
  for (let y = 2; y <= 9; y++) for (let x = 3; x <= 12; x++) {
    const r = Math.hypot((x - 7.5) / 4.4, (y - 5.5) / 3.6);
    if (r < 1.0 && hash2(x, y, seed) > 0.22) {
      const c = y < 5 ? hi : lf;
      setPx(buf, x, y, c[0], c[1], c[2], 255);
    }
  }
  edgeBleed(buf);
  return buf;
}

function makeWaterberryItemTex() {
  const buf = newTex();
  const vDark = [78, 34, 102], vMid = [118, 56, 148], vHi = [168, 106, 198], gSt = [56, 118, 96];
  for (const [sx, sy] of [[8,2],[7,3],[8,3],[9,4],[6,4],[8,5]]) setPx(buf, sx, sy, gSt[0], gSt[1], gSt[2], 255);
  for (const [cx, cy] of [[6,7],[10,7],[8,9],[5,10],[11,10],[8,12]]) {
    for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) {
      if (Math.abs(dx) + Math.abs(dy) === 2) continue;
      const co = (dx === 0 && dy === -1) ? vHi : (dy === 1 ? vDark : vMid);
      setPx(buf, cx + dx, cy + dy, co[0], co[1], co[2], 255);
    }
  }
  edgeBleed(buf);
  return buf;
}

function makeRockTex(base, spread, seed, sx = 2, sy = 1) {
  const buf = newTex();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const n1 = hash2(Math.floor(x / sx), Math.floor(y / sy), seed) - 0.5;
    const n2 = (hash2(x, y, seed + 99) - 0.5) * 0.42;
    const k = (n1 * 0.75 + n2) * spread;
    setPx(buf, x, y, base[0] + k, base[1] + k * 0.96, base[2] + k * 0.92, 255);
  }
  return buf;
}

function makeFoamFrame(lobes, poreThresh, baseAlpha, seed) {
  const buf = newTex();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    let minD = 99;
    for (const [cx, cy, rx, ry] of lobes) {
      const dist = Math.hypot((x - cx) / rx, (y - cy) / ry);
      if (dist < minD) minD = dist;
    }
    if (minD >= 1.0) continue;
    if (poreThresh > 0 && hash2(x, y, seed + 17) < poreThresh * (0.45 + minD * 0.85)) continue;
    const shadeT = clamp(((y - 3.5) / 10.5) * 0.68 + ((x - 4.0) / 11.5) * 0.24 + minD * 0.28, 0, 1);
    const step = Math.floor(shadeT * 3.99) / 3;
    const rim = minD > 0.82 ? 0.76 : 1.0;
    setPx(buf, x, y, 255 - step * 102, 255 - step * 34, 255 - step * 18, baseAlpha * rim);
  }
  return buf;
}

function buildAllTextures() {
  const blockTex = {}, itemTex = {}, particleTex = {};

  for (const sp of SPECIES) {
    const live = makeBarkPair(sp.bark, sp.seed);
    const dead = makeBarkPair({ base: sp.dead.base, hi: sp.dead.hi, dk: sp.dead.dk, flute: sp.bark.flute, smooth: sp.bark.smooth }, sp.seed + 5);
    const silv = makeBarkPair({ base: sp.dead.silver, hi: '#ECEAE4', dk: '#8C8880', flute: sp.bark.flute, smooth: sp.bark.smooth }, sp.seed + 9);
    const charLive = makeBarkPair({ base: '#38312B', hi: '#4E453D', dk: '#201B17', flute: sp.bark.flute, smooth: false }, sp.seed + 13);
    const charDead = makeBarkPair({ base: '#443E38', hi: '#5C554D', dk: '#282320', flute: sp.bark.flute, smooth: false }, sp.seed + 17);

    blockTex[`${sp.id}_bark`] = live.side;
    blockTex[`${sp.id}_bark_top`] = live.top;
    blockTex[`${sp.id}_log_top`] = makeLogEnd(sp.bark, sp.ring, sp.seed + 21);
    blockTex[`${sp.id}_dead_bark`] = dead.side;
    blockTex[`${sp.id}_dead_bark_top`] = dead.top;
    blockTex[`${sp.id}_dead_silver`] = silv.side;
    blockTex[`${sp.id}_bark_charred`] = charLive.side;
    blockTex[`${sp.id}_dead_charred`] = charDead.side;
    blockTex[`${sp.id}_planks`] = makePlanks(sp.plank, sp.seed + 29);

    let li = 0;
    for (const [lname, lcfg] of Object.entries(sp.leaves)) {
      const suf = lname === 'normal' ? '' : `_${lname}`;
      blockTex[`${sp.id}_leaves${suf}`] = makeLeaves(lcfg, sp.seed + 41 + li * 7);
      li++;
    }
    if (sp.hasDrape) {
      const dr = makeWillowDrapes();
      blockTex[`${sp.id}_drape`] = dr.mid;
      blockTex[`${sp.id}_drape_tip`] = dr.tip;
    }
    blockTex[`${sp.id}_seedling`] = makeSeedlingTex(sp.seedlingCol, sp.seed + 83);
    if (sp.hasFruit) {
      itemTex[sp.fruitId] = makeWaterberryItemTex();
    }
  }

  // Stepped Highland River stone & riverbed blocks (zero lichens!)
  blockTex['wet_granite'] = makeRockTex([86, 94, 93], 16, 31, 2, 1);
  blockTex['steppe_riverbed'] = makeRockTex([138, 129, 106], 30, 41, 2, 2);

  // Original 6-frame Pillowy Waterfall Cascade Foam + 4-frame Spray Mist + 4-frame Surface Froth + Caustic & Ring!
  particleTex['cascade_foam_0'] = makeFoamFrame([[7.5,8.2,4.3,4.0],[5.4,9.2,3.0,2.8],[9.8,9.0,3.0,2.8],[7.5,6.2,3.0,2.8]], 0.0, 248, 801);
  particleTex['cascade_foam_1'] = makeFoamFrame([[7.5,8.0,5.4,4.8],[4.4,9.4,3.8,3.4],[10.8,9.2,3.8,3.5],[7.2,5.2,4.0,3.6]], 0.0, 250, 811);
  particleTex['cascade_foam_2'] = makeFoamFrame([[7.5,7.8,6.0,5.4],[3.8,9.2,3.9,3.6],[11.4,9.0,3.8,3.6],[7.6,4.6,4.2,3.7]], 0.16, 238, 821);
  particleTex['cascade_foam_3'] = makeFoamFrame([[7.5,7.8,6.4,5.8],[3.5,9.5,3.8,3.4],[11.8,9.2,3.6,3.4],[7.5,4.2,4.0,3.4]], 0.42, 212, 831);
  const f4 = newTex(), f5 = newTex();
  for (let y = 1; y < 15; y++) for (let x = 1; x < 15; x++) {
    const r = Math.hypot(x - 7.5, y - 7.5);
    if (r > 2.2 && r < 6.8 && hash2(Math.floor(x/2), Math.floor(y/2), 841) > 0.62 && hash2(x, y, 847) > 0.28)
      setPx(f4, x, y, y < 8 ? 250 : 196, y < 8 ? 253 : 238, y < 8 ? 255 : 246, 178);
    if (r > 3.0 && r < 7.2 && hash2(x, y, 853) > 0.87) setPx(f5, x, y, 236, 250, 253, 130);
  }
  particleTex['cascade_foam_4'] = f4;
  particleTex['cascade_foam_5'] = f5;

  particleTex['cascade_spray_0'] = makeFoamFrame([[7.5,8.0,4.8,4.4],[5.0,9.0,3.4,3.2],[10.2,8.8,3.4,3.2]], 0.12, 132, 861);
  particleTex['cascade_spray_1'] = makeFoamFrame([[7.5,7.6,5.8,5.2],[4.2,8.8,3.8,3.5],[11.0,8.6,3.8,3.5],[7.5,5.0,3.8,3.4]], 0.25, 112, 871);
  particleTex['cascade_spray_2'] = makeFoamFrame([[7.5,7.6,6.4,5.8],[3.8,8.8,4.0,3.6],[11.2,8.6,4.0,3.6]], 0.45, 86, 881);
  particleTex['cascade_spray_3'] = makeFoamFrame([[7.5,7.6,6.8,6.2]], 0.68, 58, 891);

  for (let f = 0; f < 4; f++) {
    const buf = newTex(), thresh = 0.22 + f * 0.18, alpha = 225 - f * 42;
    for (let y = 1; y < 15; y++) for (let x = 1; x < 15; x++) {
      const r = Math.hypot((x - 7.5)/(6.6 + f*0.2), (y - 7.5)/(5.8 + f*0.3));
      if (r >= 1.0) continue;
      const cell = Math.sin(x * 0.95 + f) * Math.cos(y * 0.9 - f * 0.6);
      const n = hash2(Math.floor(x/2), Math.floor(y/2), 900 + f * 11);
      if ((n * 0.65 + (cell * 0.5 + 0.5) * 0.35) > thresh + r * 0.38) {
        const hi = n > 0.65;
        setPx(buf, x, y, hi ? 250 : 206, hi ? 253 : 242, hi ? 255 : 249, alpha * (1 - r * 0.45));
      }
    }
    particleTex[`cascade_surface_${f}`] = buf;
  }

  const ring = newTex(), caustic = newTex();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const r = Math.hypot(x - 7.5, y - 7.5);
    if (Math.abs(r - 6.0) < 0.85) setPx(ring, x, y, 224, 248, 252, 180);
    else if (Math.abs(r - 3.6) < 0.65 && hash2(x, y, 71) > 0.25) setPx(ring, x, y, 198, 240, 248, 115);
    const v = Math.sin(x * 0.75 + Math.cos(y * 0.65) * 1.4) * Math.cos(y * 0.7 - x * 0.35);
    if (v > 0.48) setPx(caustic, x, y, 190, 242, 236, (v - 0.48) * 175);
  }
  particleTex['cascade_ring'] = ring;
  particleTex['cascade_caustic'] = caustic;

  return { blockTex, itemTex, particleTex };
}

// =============================================================================
// 4. MODELS, BLOCKSTATES & PARTICLE JSONS (100% MC 1.21.1 LEGAL!)
// =============================================================================
function makeFallenBranchModel(variant, barkTex, topTex) {
  const elems = variant === 0
    ? [
        { from: [1, 0, 6], to: [10, 5, 11], faces: {
          up: { texture: '#side', uv: [1, 6, 10, 11] }, down: { texture: '#side', uv: [1, 6, 10, 11] },
          north: { texture: '#side', uv: [1, 11, 10, 16] }, south: { texture: '#side', uv: [1, 11, 10, 16] },
          west: { texture: '#top', uv: [6, 11, 11, 16] }, east: { texture: '#top', uv: [6, 11, 11, 16] }
        }},
        { from: [9, 0, 7], to: [15, 4, 11], faces: {
          up: { texture: '#side', uv: [9, 7, 15, 11] }, down: { texture: '#side', uv: [9, 7, 15, 11] },
          north: { texture: '#side', uv: [9, 12, 15, 16] }, south: { texture: '#side', uv: [9, 12, 15, 16] },
          west: { texture: '#top', uv: [7, 12, 11, 16] }, east: { texture: '#top', uv: [7, 12, 11, 16] }
        }},
        { from: [6, 1, 3], to: [9, 4, 7], rotation: { origin: [7.5, 2.5, 6], axis: 'y', angle: 22.5 }, faces: {
          up: { texture: '#side', uv: [6, 3, 9, 7] }, down: { texture: '#side', uv: [6, 3, 9, 7] },
          north: { texture: '#top', uv: [6, 12, 9, 15] }, south: { texture: '#top', uv: [6, 12, 9, 15] },
          east: { texture: '#side', uv: [3, 12, 7, 15] }, west: { texture: '#side', uv: [3, 12, 7, 15] }
        }}
      ]
    : [
        { from: [2, 0, 5], to: [14, 4, 9], rotation: { origin: [8, 2, 7], axis: 'y', angle: -22.5 }, faces: {
          up: { texture: '#side', uv: [2, 5, 14, 9] }, down: { texture: '#side', uv: [2, 5, 14, 9] },
          north: { texture: '#side', uv: [2, 12, 14, 16] }, south: { texture: '#side', uv: [2, 12, 14, 16] },
          west: { texture: '#top', uv: [5, 12, 9, 16] }, east: { texture: '#top', uv: [5, 12, 9, 16] }
        }},
        { from: [8, 0, 9], to: [12, 3, 14], rotation: { origin: [10, 1.5, 10], axis: 'y', angle: 22.5 }, faces: {
          up: { texture: '#side', uv: [8, 9, 12, 14] }, down: { texture: '#side', uv: [8, 9, 12, 14] },
          north: { texture: '#top', uv: [8, 13, 12, 16] }, south: { texture: '#top', uv: [8, 13, 12, 16] },
          east: { texture: '#side', uv: [9, 13, 14, 16] }, west: { texture: '#side', uv: [9, 13, 14, 16] }
        }}
      ];
  return {
    parent: 'minecraft:block/block',
    textures: { side: `${NS}:block/${barkTex}`, top: `${NS}:block/${topTex}`, particle: `${NS}:block/${barkTex}` },
    elements: elems
  };
}

function buildModelsAndStates() {
  const blockModels = {}, itemModels = {}, blockstates = {}, particles = {};

  for (const sp of SPECIES) {
    const id = sp.id;
    // 1. Chopped Log (with end grain rings)
    blockModels[`${id}_log`] = { parent: 'minecraft:block/cube_column', textures: { end: `${NS}:block/${id}_log_top`, side: `${NS}:block/${id}_bark` } };
    blockModels[`${id}_log_horizontal`] = { parent: 'minecraft:block/cube_column_horizontal', textures: { end: `${NS}:block/${id}_log_top`, side: `${NS}:block/${id}_bark` } };
    blockstates[`${id}_log`] = {
      variants: {
        'axis=x': { model: `${NS}:block/${id}_log_horizontal`, x: 90, y: 90 },
        'axis=y': { model: `${NS}:block/${id}_log` },
        'axis=z': { model: `${NS}:block/${id}_log_horizontal`, x: 90 }
      }
    };
    itemModels[`${id}_log`] = { parent: `${NS}:block/${id}_log` };

    // 2. Standing 16px Solid Trunk Wood (continuous all-around bark — zero pith holes!)
    blockModels[`${id}_wood`] = { parent: 'minecraft:block/cube_column', textures: { end: `${NS}:block/${id}_bark_top`, side: `${NS}:block/${id}_bark` } };
    blockstates[`${id}_wood`] = { variants: { '': { model: `${NS}:block/${id}_wood` } } };
    itemModels[`${id}_wood`] = { parent: `${NS}:block/${id}_wood` };

    // 3. Dead Snag Wood (4:1 warm weathered dead bark to sun-silver)
    blockModels[`${id}_dead_wood`] = { parent: 'minecraft:block/cube_column', textures: { end: `${NS}:block/${id}_dead_bark_top`, side: `${NS}:block/${id}_dead_bark` } };
    blockModels[`${id}_dead_wood_silver`] = { parent: 'minecraft:block/cube_column', textures: { end: `${NS}:block/${id}_dead_bark_top`, side: `${NS}:block/${id}_dead_silver` } };
    blockstates[`${id}_dead_wood`] = {
      variants: { '': [{ model: `${NS}:block/${id}_dead_wood`, weight: 4 }, { model: `${NS}:block/${id}_dead_wood_silver`, weight: 1 }] }
    };
    itemModels[`${id}_dead_wood`] = { parent: `${NS}:block/${id}_dead_wood` };

    // 4. Sculpted 12px Collar & 8px Limbs (antcolonies:acacia_limb loader!)
    const leafTopTex = sp.leaves.gold ? `${id}_leaves_gold` : `${id}_leaves`;
    const leafShadeTex = sp.leaves.shade ? `${id}_leaves_shade` : (sp.leaves.silver ? `${id}_leaves_silver` : `${id}_leaves`);
    const leafRimTex = sp.leaves.russet ? `${id}_leaves_russet` : (sp.leaves.fruiting ? `${id}_leaves_fruiting` : leafTopTex);
    blockModels[`${id}_limb`] = {
      loader: `${NS}:acacia_limb`,
      textures: {
        particle: `${NS}:block/${id}_bark`,
        tile_0: `${NS}:block/${id}_bark`,
        tile_1: `${NS}:block/${id}_bark_top`,
        tile_2: `${NS}:block/${id}_bark`,
        tile_3: `${NS}:block/${id}_bark_top`,
        tile_4: `${NS}:block/${id}_bark`,
        tile_10: `${NS}:block/${id}_dead_bark`,
        tile_11: `${NS}:block/${id}_dead_silver`,
        leaf_top: `${NS}:block/${leafTopTex}`,
        leaf_mid: `${NS}:block/${id}_leaves`,
        leaf_shade: `${NS}:block/${leafShadeTex}`,
        leaf_rim: `${NS}:block/${leafRimTex}`,
        leaf_dry: `${NS}:block/${id}_leaves_scorched`,
        leaf_dry_rim: `${NS}:block/${id}_leaves_scorched`,
        charred: `${NS}:block/${id}_bark_charred`,
        dead_charred: `${NS}:block/${id}_dead_charred`
      }
    };
    blockModels[`${id}_limb_item`] = {
      parent: 'minecraft:block/block',
      textures: { side: `${NS}:block/${id}_bark`, top: `${NS}:block/${id}_bark_top`, particle: `${NS}:block/${id}_bark` },
      elements: [{
        from: [4, 0, 4], to: [12, 16, 12],
        faces: {
          up: { texture: '#top', uv: [4, 4, 12, 12] }, down: { texture: '#top', uv: [4, 4, 12, 12] },
          north: { texture: '#side', uv: [4, 0, 12, 16] }, south: { texture: '#side', uv: [4, 0, 12, 16] },
          east: { texture: '#side', uv: [4, 0, 12, 16] }, west: { texture: '#side', uv: [4, 0, 12, 16] }
        }
      }]
    };
    const limbVars = {};
    for (const leaf of ['none', 'top', 'mid', 'shade', 'rim']) {
      for (const charred of ['false', 'true']) {
        for (const scorched of ['false', 'true']) {
          limbVars[`charred=${charred},leaf=${leaf},scorched=${scorched}`] = { model: `${NS}:block/${id}_limb` };
        }
      }
    }
    blockstates[`${id}_limb`] = { variants: limbVars };
    itemModels[`${id}_limb`] = { parent: `${NS}:block/${id}_limb_item` };

    // 5. Leaves (cutout_mipped + all species variants)
    const leafVars = {};
    for (const lname of Object.keys(sp.leaves)) {
      const suf = lname === 'normal' ? '' : `_${lname}`;
      blockModels[`${id}_leaves${suf}`] = {
        parent: 'minecraft:block/leaves',
        render_type: 'minecraft:cutout_mipped',
        textures: { all: `${NS}:block/${id}_leaves${suf}` }
      };
      leafVars[`variant=${lname}`] = { model: `${NS}:block/${id}_leaves${suf}` };
    }
    blockstates[`${id}_leaves`] = { variants: leafVars };
    itemModels[`${id}_leaves`] = { parent: `${NS}:block/${id}_leaves` };

    // 5b. River Willow hanging curtains
    if (sp.hasDrape) {
      blockModels[`${id}_drape`] = { parent: 'minecraft:block/cross', render_type: 'minecraft:cutout_mipped', textures: { cross: `${NS}:block/${id}_drape` } };
      blockModels[`${id}_drape_tip`] = { parent: 'minecraft:block/cross', render_type: 'minecraft:cutout_mipped', textures: { cross: `${NS}:block/${id}_drape_tip` } };
      blockstates[`${id}_drape`] = {
        variants: {
          'tip=false': { model: `${NS}:block/${id}_drape` },
          'tip=true':  { model: `${NS}:block/${id}_drape_tip` }
        }
      };
      itemModels[`${id}_drape`] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/${id}_drape` } };
    }

    // 6. Seedling
    blockModels[`${id}_seedling`] = { parent: 'minecraft:block/cross', render_type: 'minecraft:cutout_mipped', textures: { cross: `${NS}:block/${id}_seedling` } };
    blockstates[`${id}_seedling`] = { variants: { '': { model: `${NS}:block/${id}_seedling` } } };
    itemModels[`${id}_seedling`] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/${id}_seedling` } };

    // 7. Planks
    blockModels[`${id}_planks`] = { parent: 'minecraft:block/cube_all', textures: { all: `${NS}:block/${id}_planks` } };
    blockstates[`${id}_planks`] = { variants: { '': { model: `${NS}:block/${id}_planks` } } };
    itemModels[`${id}_planks`] = { parent: `${NS}:block/${id}_planks` };

    // 8. Fallen Branch (2 models x 4 rotations)
    blockModels[`${id}_fallen_branch_0`] = makeFallenBranchModel(0, `${id}_dead_bark`, `${id}_dead_bark_top`);
    blockModels[`${id}_fallen_branch_1`] = makeFallenBranchModel(1, `${id}_dead_bark`, `${id}_dead_bark_top`);
    blockstates[`${id}_fallen_branch`] = {
      variants: {
        '': [
          { model: `${NS}:block/${id}_fallen_branch_0` },
          { model: `${NS}:block/${id}_fallen_branch_0`, y: 90 },
          { model: `${NS}:block/${id}_fallen_branch_0`, y: 180 },
          { model: `${NS}:block/${id}_fallen_branch_0`, y: 270 },
          { model: `${NS}:block/${id}_fallen_branch_1` },
          { model: `${NS}:block/${id}_fallen_branch_1`, y: 90 },
          { model: `${NS}:block/${id}_fallen_branch_1`, y: 180 },
          { model: `${NS}:block/${id}_fallen_branch_1`, y: 270 }
        ]
      }
    };
    itemModels[`${id}_fallen_branch`] = { parent: `${NS}:block/${id}_fallen_branch_0` };

    // 9. Fruit item (Waterberry)
    if (sp.hasFruit) {
      itemModels[sp.fruitId] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/${sp.fruitId}` } };
    }
  }

  // Stepped River Rock Blocks (wet splash-zone granite + riverbed gravel/cobble)
  for (const rb of ['wet_granite', 'steppe_riverbed']) {
    blockModels[rb] = { parent: 'minecraft:block/cube_all', textures: { all: `${NS}:block/${rb}` } };
    blockstates[rb] = {
      variants: {
        '': [
          { model: `${NS}:block/${rb}` },
          { model: `${NS}:block/${rb}`, y: 90 },
          { model: `${NS}:block/${rb}`, y: 180 },
          { model: `${NS}:block/${rb}`, y: 270 }
        ]
      }
    };
    itemModels[rb] = { parent: `${NS}:block/${rb}` };
  }

  // Particle definitions for 6-frame Waterfall Cascades
  particles['cascade_foam'] = { textures: [0,1,2,3,4,5].map(i => `${NS}:cascade_foam_${i}`) };
  particles['cascade_spray'] = { textures: [0,1,2,3].map(i => `${NS}:cascade_spray_${i}`) };
  particles['cascade_surface'] = { textures: [0,1,2,3].map(i => `${NS}:cascade_surface_${i}`) };
  particles['cascade_ring'] = { textures: [`${NS}:cascade_ring`] };
  particles['cascade_caustic'] = { textures: [`${NS}:cascade_caustic`] };

  return { blockModels, itemModels, blockstates, particles };
}

// =============================================================================
// 5. CANONICAL TREE & WORLDGEN REMAKE SPECS (FOR CLAUDE'S JAVA IMPLEMENTATION)
// =============================================================================
function buildSpecs() {
  const treeSpecs = {};
  for (const sp of SPECIES) {
    treeSpecs[sp.id] = {
      species: sp.id,
      display_name: sp.name,
      scientific_name: sp.sci,
      approved_studio: 'references/rocky_steppe/river_groves_pass2_studio.html (2026-12-17)',
      primary_biome: 'antcolonies:rocky_steppe',
      river_sub_biome: 'antcolonies:steppe_river',
      natural_zone: sp.zone,
      architecture: {
        player_breakable_trunk: `16px (1x1x1 solid vanilla full blocks: antcolonies:${sp.id}_wood; drops ${sp.id}_log)`,
        smooth_transition_collars: `12px (3x3 quarter-cubes via antcolonies:acacia_limb on antcolonies:${sp.id}_limb)`,
        sculpted_branches_and_roots: `8px (2x2 quarter-cubes via antcolonies:acacia_limb, splitT 0.40-0.48 so branches taper smoothly out of 12px collars — never a sudden 16px->8px jump!)`,
        all_around_continuous_bark: true,
        leaves_block: `antcolonies:${sp.id}_leaves`,
        ...(sp.hasDrape ? { hanging_drape_block: `antcolonies:${sp.id}_drape (tip=false|true, min headroom 2.8b over bank)` } : {}),
        ...(sp.hasFruit ? { edible_fruit_item: `antcolonies:${sp.fruitId} (2 hunger, fast berry bite; right-click fruiting leaves or break)` } : {}),
        dead_wood_note: 'Keep off Termites 2.0 food list until Astra integrates Drylands deadwood.'
      },
      stages: sp.stages
    };
  }

  const worldgenRemakeSpec = {
    project: 'Rocky Steppe Remake — Imperceptible Highland Climb, Stepped Granite Rivers & 5-Tree River Groves',
    approved_date: '2026-12-17',
    approved_studios: [
      'references/rocky_steppe/rocky_steppe_river_studio.html',
      'references/rocky_steppe/river_groves_stage1_studio.html',
      'references/rocky_steppe/rocky_steppe_worldgen_sim.html',
      'references/rocky_steppe/river_groves_pass2_studio.html'
    ],
    terrain_lift_formula: {
      goal: 'Imperceptible seamless block-by-block rise (~1 block per 30-35 blocks) starting deep inside surrounding savanna biomes so players never see a staircase ramp.',
      where_implemented: 'tools/flat_savannas/flat_offset.py (inside the existing river_lift multiplier so lowland savanna rivers & floodplains stay cleanly locked at Y 63/64!)',
      continentalness_ramp: { start: 0.18, rocky_steppe_border: 0.40, peak: 0.58 },
      total_lift_blocks: 12,
      offset_delta_at_peak: 0.094,
      target_elevation_range: { surrounding_plains_y: 70, steppe_border_y: 76, steppe_plateau_peak_y: 82 },
      organic_swell_noise: 'Keep existing flat_lumps.py KEEP = 0.40 base_3d_noise swells across drylands & steppe so every 1-block elevation step curves naturally — zero parallel contour stripes.',
      surface_cleanup: {
        remove_lichens: true,
        keep_clean_granite: ['antcolonies:bedrock_pavement', 'minecraft:andesite', 'minecraft:dripstone_block', 'minecraft:tuff', 'antcolonies:steppe_grit']
      }
    },
    stepped_highland_river: {
      biome_id: 'antcolonies:steppe_river',
      water_color_hex: '#329AA6',
      water_fog_color_hex: '#143D44',
      centerline_source: 'Read Minecraft raw unmoved weirdness == 0 ridge line inside continentalness >= 0.40 (before Drylands.RiversEnd hides it) for 100% chunk-order-deterministic continuous meandering rivers.',
      channel_width_blocks: [9, 13],
      channel_depth_blocks: [1, 2],
      bank_apron: 'Flush 1-block walkable bedrock_pavement apron (1.8-2.5b wide) on both banks, stepping down 1 block per block alongside every 2-block waterfall drop.',
      waterfall_staircase: {
        drop_height_blocks: 2,
        typical_pool_length_blocks: [40, 60],
        scenic_double_cascade_spacing_blocks: [16, 20],
        lip_block: 'antcolonies:wet_granite',
        bed_blocks: ['antcolonies:steppe_riverbed', 'minecraft:cobblestone'],
        plunge_pool_depth_blocks: 2,
        basking_rocks: 'Cohesive dry-center andesite/pavement granite islands every ~30-45b on calm pools (terrains for terrapins & water monitors).'
      },
      feeder_streams: 'Narrow 1-2b granite-grooved hillside streams trickling off higher plateau shelves into the main river.',
      hybrid_river_endings: {
        rule: 'Automatic based on surrounding biome at plateau exit (continentalness < 0.40):',
        dry_plains_ending: 'Terminal wide crystal-turquoise Plunge-Pool Oasis (~36-48b wide) flush at Y=70 surrounded by Golden Grass Plains, ringed by African Fever Trees, River Bushwillows & River Willows.',
        wet_woodland_ending: 'When the river line reaches Open Woodland / Savanna Floodplain, continue stepping down in 2-block drops all the way to Y=63 and merge seamlessly into murky olive antcolonies:savanna_river.'
      },
      client_cascade_fx: {
        handler: 'SteppeAir.java (zero server cost — client detects 2-block falling water cells in antcolonies:steppe_river)',
        particles: ['antcolonies:cascade_foam', 'antcolonies:cascade_spray', 'antcolonies:cascade_surface', 'antcolonies:cascade_ring', 'antcolonies:cascade_caustic']
      }
    },
    landmarks_and_zoning: {
      kopjes: { keep_far_apart_176b_grid: true, min_river_buffer_blocks: 28, keep_rock_fig_on_cliffs: true },
      kopje_caverns: { keep: true, min_river_buffer_blocks: 28 },
      corkwood: { keep_sparse_near_kopje_skirts_only: true, min_river_buffer_blocks: 16 },
      river_grove_zoning: [
        { species: 'waterberry', priority: 1, condition: 'nearDrop <= 6b, bankDist 2.5-4.8b' },
        { species: 'fever_tree', priority: 2, condition: 'lower plateau mouth (plateauT < 0.25) or Plunge-Pool Oasis rim, bankDist 3.8-7.5b (rare tall sentinel)' },
        { species: 'river_bushwillow', priority: 3, condition: 'wide sunny inside river bends & oasis rim, bankDist 2.8-5.8b' },
        { species: 'wild_olive', priority: 4, condition: 'outer drier granite benches (mid/upper plateau), bankDist 4.5-8.0b' },
        { species: 'river_willow', priority: 5, condition: 'calm pool banks (away from drops), bankDist 2.2-3.8b, oriented leaning toward water' }
      ]
    }
  };

  return { treeSpecs, worldgenRemakeSpec };
}

// =============================================================================
// 6. WRITE & ON-DISK VERIFIER (ZERO ERRORS GATE!)
// =============================================================================
function ensureDir(p) { fs.mkdirSync(p, { recursive: true }); }

function writeAll() {
  const bTexDir = path.join(ASSETS, 'textures', 'block');
  const iTexDir = path.join(ASSETS, 'textures', 'item');
  const pTexDir = path.join(ASSETS, 'textures', 'particle');
  const bmDir = path.join(ASSETS, 'models', 'block');
  const imDir = path.join(ASSETS, 'models', 'item');
  const bsDir = path.join(ASSETS, 'blockstates');
  const pJsonDir = path.join(ASSETS, 'particles');
  const treeDir = path.join(ASSETS, 'trees');
  const wgDataDir = path.join(DATA, 'rocky_steppe');
  [bTexDir, iTexDir, pTexDir, bmDir, imDir, bsDir, pJsonDir, treeDir, wgDataDir].forEach(ensureDir);

  const { blockTex, itemTex, particleTex } = buildAllTextures();
  let pngCount = 0;
  for (const [n, rgba] of Object.entries(blockTex))    { fs.writeFileSync(path.join(bTexDir, `${n}.png`), encodePng(16, 16, rgba)); pngCount++; }
  for (const [n, rgba] of Object.entries(itemTex))     { fs.writeFileSync(path.join(iTexDir, `${n}.png`), encodePng(16, 16, rgba)); pngCount++; }
  for (const [n, rgba] of Object.entries(particleTex)) { fs.writeFileSync(path.join(pTexDir, `${n}.png`), encodePng(16, 16, rgba)); pngCount++; }

  const { blockModels, itemModels, blockstates, particles } = buildModelsAndStates();
  let jsonCount = 0;
  for (const [n, obj] of Object.entries(blockModels)) { fs.writeFileSync(path.join(bmDir, `${n}.json`), JSON.stringify(obj, null, 2) + '\n'); jsonCount++; }
  for (const [n, obj] of Object.entries(itemModels))  { fs.writeFileSync(path.join(imDir, `${n}.json`), JSON.stringify(obj, null, 2) + '\n'); jsonCount++; }
  for (const [n, obj] of Object.entries(blockstates)) { fs.writeFileSync(path.join(bsDir, `${n}.json`), JSON.stringify(obj, null, 2) + '\n'); jsonCount++; }
  for (const [n, obj] of Object.entries(particles))   { fs.writeFileSync(path.join(pJsonDir, `${n}.json`), JSON.stringify(obj, null, 2) + '\n'); jsonCount++; }

  const { treeSpecs, worldgenRemakeSpec } = buildSpecs();
  let specCount = 0;
  for (const [id, spec] of Object.entries(treeSpecs)) {
    fs.writeFileSync(path.join(treeDir, `${id}_specs.json`), JSON.stringify(spec, null, 2) + '\n');
    specCount++;
  }
  fs.writeFileSync(path.join(wgDataDir, 'river_remake_worldgen_spec.json'), JSON.stringify(worldgenRemakeSpec, null, 2) + '\n');
  specCount++;

  console.log(`EXPORTED: ${pngCount} PNGs (${Object.keys(blockTex).length} block, ${Object.keys(itemTex).length} item, ${Object.keys(particleTex).length} particle), ${jsonCount} JSONs (${Object.keys(blockModels).length} block models, ${Object.keys(itemModels).length} item models, ${Object.keys(blockstates).length} blockstates, ${Object.keys(particles).length} particles), ${specCount} canonical specs.`);
}

function verifyAll() {
  const errors = [];
  const { blockTex, itemTex, particleTex } = buildAllTextures();
  const { blockModels, itemModels, blockstates, particles } = buildModelsAndStates();
  const { treeSpecs } = buildSpecs();

  // 1. Verify every PNG exists, decodes cleanly, and is 16x16
  let pngChecked = 0;
  const checkPng = (dir, name) => {
    const fp = path.join(dir, `${name}.png`);
    if (!fs.existsSync(fp)) { errors.push(`Missing PNG: ${fp}`); return; }
    try {
      const dec = decodePng(fs.readFileSync(fp));
      if (dec.w !== 16 || dec.h !== 16) errors.push(`Bad PNG dims ${dec.w}x${dec.h}: ${fp}`);
      pngChecked++;
    } catch (e) { errors.push(`Corrupt PNG ${fp}: ${e.message}`); }
  };
  for (const n of Object.keys(blockTex))    checkPng(path.join(ASSETS, 'textures', 'block'), n);
  for (const n of Object.keys(itemTex))     checkPng(path.join(ASSETS, 'textures', 'item'), n);
  for (const n of Object.keys(particleTex)) checkPng(path.join(ASSETS, 'textures', 'particle'), n);

  // 2. Verify every block model: legal JSON, legal Minecraft 1.21.1 element bounds [-16..32] & rotation angles, valid texture refs!
  let elemChecked = 0;
  const legalAngles = new Set([-45, -22.5, 0, 22.5, 45]);
  const checkTexRef = (ref, ctx) => {
    if (!ref.startsWith(`${NS}:`)) return;
    const rel = ref.slice(NS.length + 1);
    const fp = path.join(ASSETS, 'textures', `${rel}.png`);
    if (!fs.existsSync(fp)) errors.push(`Missing texture ${ref} referenced by ${ctx}`);
  };
  for (const n of Object.keys(blockModels)) {
    const fp = path.join(ASSETS, 'models', 'block', `${n}.json`);
    if (!fs.existsSync(fp)) { errors.push(`Missing block model: ${fp}`); continue; }
    const obj = JSON.parse(fs.readFileSync(fp, 'utf8'));
    if (obj.textures) for (const ref of Object.values(obj.textures)) checkTexRef(ref, `block model ${n}`);
    if (Array.isArray(obj.elements)) {
      for (const el of obj.elements) {
        elemChecked++;
        for (const v of [...el.from, ...el.to]) if (v < -16 || v > 32) errors.push(`Out-of-bounds element coord ${v} in ${n}`);
        if (el.rotation && !legalAngles.has(el.rotation.angle)) errors.push(`Illegal rotation angle ${el.rotation.angle} in ${n}`);
      }
    }
  }

  // 3. Verify every blockstate references existing block models
  for (const n of Object.keys(blockstates)) {
    const fp = path.join(ASSETS, 'blockstates', `${n}.json`);
    if (!fs.existsSync(fp)) { errors.push(`Missing blockstate: ${fp}`); continue; }
    const obj = JSON.parse(fs.readFileSync(fp, 'utf8'));
    for (const val of Object.values(obj.variants || {})) {
      const arr = Array.isArray(val) ? val : [val];
      for (const entry of arr) {
        if (entry.model && entry.model.startsWith(`${NS}:block/`)) {
          const mName = entry.model.slice(`${NS}:block/`.length);
          if (!fs.existsSync(path.join(ASSETS, 'models', 'block', `${mName}.json`))) {
            errors.push(`Blockstate ${n} references missing model ${entry.model}`);
          }
        }
      }
    }
  }

  // 4. Verify every item model references valid parent or texture
  for (const n of Object.keys(itemModels)) {
    const fp = path.join(ASSETS, 'models', 'item', `${n}.json`);
    if (!fs.existsSync(fp)) { errors.push(`Missing item model: ${fp}`); continue; }
    const obj = JSON.parse(fs.readFileSync(fp, 'utf8'));
    if (obj.parent && obj.parent.startsWith(`${NS}:block/`)) {
      const mName = obj.parent.slice(`${NS}:block/`.length);
      if (!fs.existsSync(path.join(ASSETS, 'models', 'block', `${mName}.json`))) {
        errors.push(`Item model ${n} references missing parent ${obj.parent}`);
      }
    }
    if (obj.textures) for (const ref of Object.values(obj.textures)) checkTexRef(ref, `item model ${n}`);
  }

  // 5. Verify every particle JSON references valid particle PNGs
  for (const n of Object.keys(particles)) {
    const fp = path.join(ASSETS, 'particles', `${n}.json`);
    if (!fs.existsSync(fp)) { errors.push(`Missing particle JSON: ${fp}`); continue; }
    const obj = JSON.parse(fs.readFileSync(fp, 'utf8'));
    for (const t of obj.textures || []) {
      const pName = t.slice(NS.length + 1);
      if (!fs.existsSync(path.join(ASSETS, 'textures', 'particle', `${pName}.png`))) {
        errors.push(`Particle ${n} references missing texture ${t}`);
      }
    }
  }

  // 6. Verify canonical specs exist & parse cleanly
  for (const id of Object.keys(treeSpecs)) {
    const fp = path.join(ASSETS, 'trees', `${id}_specs.json`);
    if (!fs.existsSync(fp)) errors.push(`Missing tree spec: ${fp}`);
    else JSON.parse(fs.readFileSync(fp, 'utf8'));
  }
  const wgFp = path.join(DATA, 'rocky_steppe', 'river_remake_worldgen_spec.json');
  if (!fs.existsSync(wgFp)) errors.push(`Missing worldgen spec: ${wgFp}`);
  else JSON.parse(fs.readFileSync(wgFp, 'utf8'));

  if (errors.length) {
    console.error(`VERIFY FAIL (${errors.length} errors):\n` + errors.map(e => '  - ' + e).join('\n'));
    process.exit(1);
  }
  console.log(`VERIFY PASS: 0 errors (${pngChecked} PNGs, ${Object.keys(blockModels).length} block models [${elemChecked} legal elements], ${Object.keys(itemModels).length} item models, ${Object.keys(blockstates).length} blockstates, ${Object.keys(particles).length} particles, ${Object.keys(treeSpecs).length + 1} canonical specs).`);
}

const cmd = process.argv[2] || 'game';
if (cmd === 'game') { writeAll(); verifyAll(); }
else if (cmd === 'verify') { verifyAll(); }
else { console.error('Usage: node tools/river_groves_export.js [game|verify]'); process.exit(1); }
