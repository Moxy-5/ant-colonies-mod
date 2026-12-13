#!/usr/bin/env node
/**
 * Biome #2: Bleached Deadwood & Boulder Flats — Complete Asset Exporter & Verifier
 * Approved by user 2026-12-13 (deadwood_flats_viewer.html v2, buffalo_bones_studio.html,
 * rock_minecraft_feel_lab.html [B1 8px], deadwood_flats_final_viewer.html [25-50% sunken]).
 *
 * Exports & verifies 100% Minecraft 1.21.1 legal textures, models, blockstates, and item models:
 *   1. Sun-Baked Buff Hardpan, Soft Cracked Clay, Dust Earth, Pebble Grit, Alkali Pan Clay,
 *      Baked Hoof/Paw Mud Tracks, Layered Wind-Blown Dust Drifts (layers=1..4), & 8 Ragged Fringes
 *   2. B1 Sunken Savanna Stone Kit (Warm Vanilla Stone #A0988D, 1:1 world-locked UVs):
 *      full solid block (for sunken underground bedrock + cores), 8px slab, stair/undercut,
 *      corner/undercut_corner, octant cap, & 3 cobble/flake scatters (Kopjes parked for later)
 *   3. Bone-Silver Bleached Leadwood Deadwood (all-around spiral bark — zero holes!):
 *      log, wood, 2 hollowed jagged stumps, & 2 bleached bark-peel curl scatters
 *   4. Sun-Bleached Cape Buffalo Bone Carcasses & Scattered Bones (neoforge:composite, legal MC angles):
 *      hero bull skull (with & without detached mandible), modular articulated buffalo ribcage/spine/pelvis,
 *      half-buried ribcage remnant, 3 scattered bone clusters, & clipped boulder-root grass tuft
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/deadwood_flats_export.js game
 *   node tools/deadwood_flats_export.js verify
 */
'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');
const NS = 'antcolonies';

const PAL = {
  // Approved A · Sun-Baked Buff Hardpan
  flat: '#C6A77A', cracked: '#BE9F73', crackLine: '#9E8059',
  dust: '#B48A58', grit: '#B09673',
  alkali: '#D8C7A8', alkaliCrack: '#B29B78', trackShadow: '#8B7151',
  // Approved Warm Vanilla Stone (2026-12-13, exact MC 1.21.1 stone.png map, 4 tones, 1-Tile Uniform)
  // For Golden Grass Plains, Savanna Woodland, Open Woodland (and optional Red-Earth Thornveld)
  warmVanillaStone: ['#787269', '#867F75', '#938C81', '#A49D91'],
  // Approved Deep Bushveld Tuff (2026-12-13, exact MC 1.21.1 tuff.png map, 5 tones, 1-Tile Uniform)
  // For Deadwood Flats, Rocky Boulder Steppe, Floodplains / Riverbanks, and future Giant Kopjes
  bushveldTuff: ['#57544E', '#67635C', '#77736B', '#8B877D', '#A09B90'],
  // Approved Bone-Silver Bleached Leadwood
  barkBase: '#CFC6B8', barkHi: '#E3DCD0', barkMid: '#B8AEA1', barkGroove: '#867C70', barkSplinter: '#B5A897',
  // Approved A · Sun-Bleached Savanna Ivory & Weathered Keratin Horn
  boneHi: '#F1E8D5', boneBase: '#E5D9C2', boneMid: '#CEBEA2', boneDust: '#B59D7C',
  boneCrack: '#8E7A60', boneMarrow: '#7A654D', boneCavity: '#261F18', boneTeeth: '#C6B692',
  hornHi: '#6E6559', hornBase: '#4C463F', hornRidge: '#37322D', hornTip: '#2A2622', hornBoss: '#5C5449',
  // Approved Warm Honey-Bronze grass ramp (for sparse clipped root tufts)
  grassRamp: ['#795221', '#94682A', '#B48335', '#CE9F45', '#E4BA5A', '#F3D278', '#FCE5A0'],
};

const LUM_SOIL = [
  0.957,0.761,1.131,0.928,0.915,0.935,1.015,1.072,0.950,0.863,0.972,0.907,0.907,0.998,1.324,1.006,
  0.943,0.915,0.950,1.324,0.998,1.128,1.146,0.863,0.883,1.037,0.869,1.037,1.022,1.087,0.950,1.009,
  1.237,0.869,0.807,0.915,1.174,1.137,1.078,1.006,0.978,0.978,0.922,0.928,0.894,0.848,0.957,1.106,
  0.848,1.131,0.943,0.972,1.022,0.957,0.891,0.863,0.991,0.848,1.037,0.985,1.022,0.935,0.900,0.800,
  0.957,0.922,0.856,1.159,1.131,0.869,0.791,1.261,1.165,0.922,1.180,1.165,0.891,1.174,0.891,1.100,
  1.006,0.963,0.922,0.813,0.891,0.922,1.009,0.915,1.050,1.009,1.015,0.876,1.128,0.813,1.030,1.037,
  0.972,1.022,1.131,0.985,1.165,1.228,0.915,0.894,0.863,0.935,0.891,0.991,0.978,1.122,1.059,0.856,
  1.146,0.863,1.087,0.972,0.876,0.915,1.174,1.022,0.894,1.113,0.841,0.978,0.943,1.065,0.915,0.972,
  0.856,1.072,0.998,0.900,0.991,0.883,1.152,1.215,1.059,1.174,0.876,1.165,1.152,1.237,1.050,1.131,
  0.876,0.972,1.215,0.963,1.146,0.991,0.985,0.915,0.869,1.152,1.030,0.950,0.957,1.243,0.883,1.022,
  0.972,1.022,0.922,0.972,0.891,1.131,0.820,1.302,0.998,0.963,1.237,0.883,1.122,1.022,1.072,1.050,
  0.935,0.848,0.863,1.215,0.835,0.950,0.991,1.022,0.928,0.991,0.894,1.022,1.106,0.907,1.174,0.894,
  1.022,0.820,1.122,1.078,0.848,0.935,0.985,0.935,0.828,0.900,0.985,1.037,0.935,0.876,1.022,1.261,
  1.180,1.137,0.922,1.087,1.050,1.137,0.998,1.093,1.324,0.876,1.037,0.848,0.991,0.800,1.137,0.876,
  0.820,0.943,1.065,1.146,0.915,1.009,1.009,0.856,0.998,1.006,1.159,1.215,0.835,1.302,1.093,1.106,
  1.072,0.922,0.978,0.894,1.146,0.841,1.296,0.963,0.998,1.006,1.030,1.113,0.928,0.922,1.015,0.900,
];

// Exact official Minecraft 1.21.1 stone.png 4-tone pixel map
const MC_STONE_MAP = [
  '3333211210112222', '2212122222200121', '2100111011122222', '2233232233222111',
  '1221112123333122', '2322222221101013', '1223331331112222', '1100101122111222',
  '3332322333222221', '2232223332233332', '0212110012122111', '2222233222223323',
  '2111232112200101', '3321122111221113', '2112222222223333', '2222221123322122',
];

// Exact official Minecraft 1.21.1 tuff.png 5-tone pixel map
const MC_TUFF_MAP = [
  '1222210321112311', '3222113320022123', '2332223100111233', '3433211102221211',
  '2333211123320120', '2230112333210322', '2102332332103310', '3213332211212113',
  '2110222133332123', '1101321134431211', '2312332344200101', '4322313320001123',
  '3332100122221233', '1321023343212332', '1011234431012211', '0112331000021332',
];

const SPARSE_TUFT_SPRITE = [
  '................','................','................','................',
  '................','................','................','..........5.....',
  '....5....45.....','...44..5.3......','..33..43.2..5...','.422.32222.43...',
  '.212221212232...','..11011011110...','..01.00100.00...','...0..0..0..0...',
];

// =============================================================================
// Minimal zero-dependency PNG encoder & decoder (RGBA 8-bit)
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
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]), pngChunk('IHDR', ihdr), pngChunk('IDAT', zlib.deflateSync(raw, { level: 9 })), pngChunk('IEND', Buffer.alloc(0))]);
}
function decodePng(buf) {
  let pos = 8, w = 0, h = 0, colorType = 6; const idat = [];
  while (pos < buf.length) {
    const len = buf.readUInt32BE(pos), type = buf.toString('ascii', pos + 4, pos + 8), data = buf.subarray(pos + 8, pos + 8 + len);
    if (type === 'IHDR') { w = data.readUInt32BE(0); h = data.readUInt32BE(4); colorType = data[9]; }
    else if (type === 'IDAT') idat.push(data);
    pos += 12 + len;
  }
  const raw = zlib.inflateSync(Buffer.concat(idat));
  const bpp = colorType === 6 ? 4 : (colorType === 2 ? 3 : 1), stride = w * bpp, out = Buffer.alloc(h * stride);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (stride + 1)];
    for (let x = 0; x < stride; x++) {
      const v = raw[y * (stride + 1) + 1 + x];
      const a = x >= bpp ? out[y * stride + x - bpp] : 0, b = y > 0 ? out[(y - 1) * stride + x] : 0;
      const c = (x >= bpp && y > 0) ? out[(y - 1) * stride + x - bpp] : 0;
      let p = v;
      if (f === 1) p = (v + a) & 255; else if (f === 2) p = (v + b) & 255; else if (f === 3) p = (v + ((a + b) >> 1)) & 255;
      else if (f === 4) { const pa = Math.abs(b - c), pb = Math.abs(a - c), pc = Math.abs(a + b - 2 * c); p = (v + (pa <= pb && pa <= pc ? a : (pb <= pc ? b : c))) & 255; }
      out[y * stride + x] = p;
    }
  }
  return { w, h, bpp, data: out };
}
function writePng(p, w, h, rgba) { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, encodePng(w, h, rgba)); }
function writeJson(p, obj) { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, JSON.stringify(obj, null, 2) + '\n', 'utf8'); }
function hexRgb(h) { const n = parseInt(h.slice(1), 16); return [(n >> 16) & 255, (n >> 8) & 255, n & 255]; }
function clamp255(v) { return Math.max(0, Math.min(255, Math.round(v))); }

function bleedRgb(w, h, buf) {
  const out = Buffer.from(buf);
  for (let pass = 0; pass < 3; pass++) {
    const src = Buffer.from(out);
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      const i = (y * w + x) * 4;
      if (src[i + 3] > 0 || (src[i] | src[i + 1] | src[i + 2]) !== 0) continue;
      let r = 0, g = 0, b = 0, c = 0;
      for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) {
        const nx = x + dx, ny = y + dy;
        if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
        const ni = (ny * w + nx) * 4;
        if (src[ni + 3] > 0 || (pass > 0 && (src[ni] | src[ni + 1] | src[ni + 2]) !== 0)) { r += src[ni]; g += src[ni + 1]; b += src[ni + 2]; c++; }
      }
      if (c > 0) { out[i] = Math.round(r / c); out[i + 1] = Math.round(g / c); out[i + 2] = Math.round(b / c); out[i + 3] = 0; }
    }
  }
  return out;
}

// =============================================================================
// Texture Builders (All 16x16 Minecraft Native)
// =============================================================================
function makeRecolored(lum, hex, contrast = 0.65, mirror = false) {
  const buf = Buffer.alloc(16 * 16 * 4);
  const [r0, g0, b0] = hexRgb(hex);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const k = 1 + (lum[y * 16 + (mirror ? 15 - x : x)] - 1) * contrast;
    const i = (y * 16 + x) * 4;
    buf[i] = clamp255(r0 * k); buf[i + 1] = clamp255(g0 * k); buf[i + 2] = clamp255(b0 * k); buf[i + 3] = 255;
  }
  return buf;
}

function makeCracked(baseHex, crackHex) {
  const buf = makeRecolored(LUM_SOIL, baseHex, 0.46, false);
  const [cr, cg, cb] = hexRgb(crackHex), [br, bg, bb] = hexRgb(baseHex);
  const cracks = [
    [0,3],[1,3],[2,4],[3,4],[4,5],[5,5],[6,4],[7,3],[8,3],[9,4],[10,5],[11,5],[12,4],[13,3],[14,3],[15,3],
    [5,6],[5,7],[4,8],[4,9],[5,10],[6,11],[6,12],[7,13],[7,14],[7,15],[7,0],[7,1],[7,2],
    [11,6],[12,7],[12,8],[13,9],[13,10],[12,11],[11,11],[10,12],[9,12],[8,12],[7,12],
    [0,10],[1,10],[2,9],[3,9],[4,9],[14,10],[15,10],
  ];
  for (const [x, y] of cracks) {
    const i = (y * 16 + x) * 4;
    buf[i] = clamp255(buf[i] * 0.32 + cr * 0.68);
    buf[i + 1] = clamp255(buf[i + 1] * 0.32 + cg * 0.68);
    buf[i + 2] = clamp255(buf[i + 2] * 0.32 + cb * 0.68);
    const bi = (((y + 1) % 16) * 16 + x) * 4;
    buf[bi] = clamp255(buf[bi] * 0.72 + br * 0.32);
    buf[bi + 1] = clamp255(buf[bi + 1] * 0.72 + bg * 0.32);
    buf[bi + 2] = clamp255(buf[bi + 2] * 0.72 + bb * 0.32);
  }
  return buf;
}

function makePanWithTracks(kind) {
  const buf = makeCracked(PAL.alkali, PAL.alkaliCrack);
  const tr = hexRgb(PAL.trackShadow), rim = hexRgb('#E7DAC0');
  // Baked cloven Cape Buffalo hoof prints OR Lion pugmark pressed into sun-baked seasonal pan clay!
  const pts = kind === 'hoof'
    ? [
        [4,4],[5,4],[4,5],[5,5],[4,6],[5,6],[5,7], // left hoof toe
        [7,4],[8,4],[7,5],[8,5],[7,6],[8,6],[7,7], // right hoof toe (cloven split at x=6!)
        [9,10],[10,10],[9,11],[10,11],[10,12],     // second fainter print
        [12,10],[13,10],[12,11],[13,11],[12,12],
      ]
    : [
        [6,8],[7,8],[8,8],[9,8],[6,9],[7,9],[8,9],[9,9],[7,10],[8,10], // main feline heel pad
        [5,5],[6,5],[5,6], [7,4],[8,4],[7,5], [9,4],[10,4],[9,5], [10,6],[11,6],[10,7], // 4 round toe pads!
      ];
  for (const [x, y] of pts) {
    const i = (y * 16 + x) * 4;
    buf[i] = clamp255(buf[i] * 0.35 + tr[0] * 0.65);
    buf[i + 1] = clamp255(buf[i + 1] * 0.35 + tr[1] * 0.65);
    buf[i + 2] = clamp255(buf[i + 2] * 0.35 + tr[2] * 0.65);
    if (y + 1 < 16) {
      const ri = ((y + 1) * 16 + x) * 4;
      buf[ri] = clamp255(buf[ri] * 0.65 + rim[0] * 0.35);
      buf[ri + 1] = clamp255(buf[ri + 1] * 0.65 + rim[1] * 0.35);
      buf[ri + 2] = clamp255(buf[ri + 2] * 0.65 + rim[2] * 0.35);
    }
  }
  return buf;
}

function makeFringe(topBuf, seed, corner = false) {
  const buf = Buffer.alloc(16 * 16 * 4, 0);
  let s = seed >>> 0;
  const rnd = () => { s = (Math.imul(s, 1664525) + 1013904223) >>> 0; return s / 4294967296; };
  if (corner) {
    for (let y = 0; y < 6; y++) for (let x = 0; x < 6; x++)
      if (Math.hypot(x, y) < 3.2 + rnd() * 2.1) { const i = (y * 16 + x) * 4; topBuf.copy(buf, i, i, i + 4); }
  } else {
    let d = 3.4 + rnd() * 2.4; const depths = [];
    for (let x = 0; x < 16; x++) { d = Math.max(1.5, Math.min(8.0, d + (rnd() - 0.5) * 3.0)); depths.push(d + (rnd() < 0.16 ? 2.2 : 0)); }
    for (let x = 0; x < 16; x++) for (let y = 0; y < 16; y++)
      if (y < depths[x] || (y < depths[x] + 2.6 && rnd() < 0.14)) { const i = (y * 16 + x) * 4; topBuf.copy(buf, i, i, i + 4); }
  }
  return bleedRgb(16, 16, buf);
}

function makeIndexedStone(mapRows, paletteHex) {
  const buf = Buffer.alloc(16 * 16 * 4);
  const pal = paletteHex.map(hexRgb);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const col = pal[parseInt(mapRows[y][x], 10)];
    const i = (y * 16 + x) * 4;
    buf[i] = col[0]; buf[i + 1] = col[1]; buf[i + 2] = col[2]; buf[i + 3] = 255;
  }
  return buf;
}

function makeLeadwoodBark(top = false) {
  const buf = Buffer.alloc(16 * 16 * 4);
  const cols = [PAL.barkGroove, PAL.barkMid, PAL.barkBase, PAL.barkHi].map(hexRgb);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const k = top ? ((y + Math.floor(x / 5)) & 15) : ((x + Math.floor(y / 4)) & 15);
    let idx = top ? 3 : 2;
    if (k === 1 || k === 6 || k === 11 || (!top && k === 14)) idx = 0;
    else if (k === 2 || k === 7 || k === 12) idx = top ? 2 : 3;
    else if (k === 0 || k === 5 || k === 10) idx = 1;
    const wob = 0.95 + ((x * 7 + y * 13) % 5) * 0.025;
    const col = cols[idx], i = (y * 16 + x) * 4;
    buf[i] = clamp255(col[0] * wob); buf[i + 1] = clamp255(col[1] * wob); buf[i + 2] = clamp255(col[2] * wob); buf[i + 3] = 255;
  }
  return buf;
}

function makeBoneTex(dusty = false) {
  const buf = makeRecolored(LUM_SOIL, dusty ? PAL.boneMid : PAL.boneBase, 0.28, dusty);
  const hi = hexRgb(PAL.boneHi), dust = hexRgb(PAL.boneDust), cr = hexRgb(PAL.boneCrack);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const i = (y * 16 + x) * 4;
    if ((x === 3 || x === 11) && y % 3 !== 0) { buf[i] = clamp255(buf[i] * 0.55 + hi[0] * 0.45); buf[i + 1] = clamp255(buf[i + 1] * 0.55 + hi[1] * 0.45); buf[i + 2] = clamp255(buf[i + 2] * 0.55 + hi[2] * 0.45); }
    if ((x === 7 && y >= 2 && y <= 12) || (x === 8 && y === 7) || (x === 13 && y >= 6 && y <= 14)) { buf[i] = clamp255(buf[i] * 0.58 + cr[0] * 0.42); buf[i + 1] = clamp255(buf[i + 1] * 0.58 + cr[1] * 0.42); buf[i + 2] = clamp255(buf[i + 2] * 0.58 + cr[2] * 0.42); }
    if (dusty && y >= 10) { const t = (y - 9) / 7; buf[i] = clamp255(buf[i] * (1 - t) + dust[0] * t); buf[i + 1] = clamp255(buf[i + 1] * (1 - t) + dust[1] * t); buf[i + 2] = clamp255(buf[i + 2] * (1 - t) + dust[2] * t); }
  }
  return buf;
}

function makeMarrowTex() {
  const buf = makeRecolored(LUM_SOIL, PAL.boneMarrow, 0.72, false);
  const rim = hexRgb(PAL.boneBase);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++)
    if (x <= 1 || x >= 14 || y <= 1 || y >= 14) { const i = (y * 16 + x) * 4; buf[i] = rim[0]; buf[i + 1] = rim[1]; buf[i + 2] = rim[2]; }
  return buf;
}

function makeHornTex(isBoss = false) {
  const buf = Buffer.alloc(16 * 16 * 4);
  const cols = [PAL.hornRidge, PAL.hornBase, isBoss ? PAL.hornBoss : PAL.hornHi].map(hexRgb);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    let col;
    if (isBoss) { const f = (x * 3 + Math.floor(y / 3)) % 5; col = f === 0 ? cols[0] : (f === 2 ? cols[2] : cols[1]); }
    else { const r = (y + Math.floor(Math.sin(x * 0.5) * 0.8)) & 3; col = r === 0 ? cols[0] : (r === 2 ? cols[2] : cols[1]); }
    const w = 0.94 + ((x * 7 + y * 11) % 5) * 0.03, i = (y * 16 + x) * 4;
    buf[i] = clamp255(col[0] * w); buf[i + 1] = clamp255(col[1] * w); buf[i + 2] = clamp255(col[2] * w); buf[i + 3] = 255;
  }
  return buf;
}

function makeTeethTex() {
  const buf = Buffer.alloc(16 * 16 * 4);
  const en = hexRgb(PAL.boneTeeth), dk = hexRgb(PAL.boneMarrow), hi = hexRgb(PAL.boneHi);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const col = (x % 4 === 0) ? dk : (y < 5 ? dk : (y > 12 ? hi : en));
    const i = (y * 16 + x) * 4;
    buf[i] = col[0]; buf[i + 1] = col[1]; buf[i + 2] = col[2]; buf[i + 3] = 255;
  }
  return buf;
}

function makeSolid(hex) {
  const buf = Buffer.alloc(16 * 16 * 4), c = hexRgb(hex);
  for (let i = 0; i < 256; i++) { buf[i * 4] = c[0]; buf[i * 4 + 1] = c[1]; buf[i * 4 + 2] = c[2]; buf[i * 4 + 3] = 255; }
  return buf;
}

function makeSprite(rows, rampHexes) {
  const buf = Buffer.alloc(16 * 16 * 4, 0), ramp = rampHexes.map(hexRgb);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const ch = rows[y][x]; if (ch === '.') continue;
    const c = ramp[parseInt(ch, 10)], i = (y * 16 + x) * 4;
    buf[i] = c[0]; buf[i + 1] = c[1]; buf[i + 2] = c[2]; buf[i + 3] = 255;
  }
  return bleedRgb(16, 16, buf);
}

// =============================================================================
// Legal Minecraft 1.21.1 Element Builders (from/to in [-16, 32], single-axis angles)
// =============================================================================
function mcBox(from, to, tex, rot = null, uvTop = null) {
  const faces = {
    up:    { uv: uvTop || [0, 0, Math.min(16, Math.max(1, Math.round(to[0] - from[0]))), Math.min(16, Math.max(1, Math.round(to[2] - from[2])))], texture: tex },
    down:  { uv: [0, 0, 16, 16], texture: tex },
    north: { uv: [0, 0, 16, 16], texture: tex },
    south: { uv: [0, 0, 16, 16], texture: tex },
    east:  { uv: [0, 0, 16, 16], texture: tex },
    west:  { uv: [0, 0, 16, 16], texture: tex },
  };
  const el = { from: from.map(v => Math.round(v * 100) / 100), to: to.map(v => Math.round(v * 100) / 100), faces };
  if (rot) el.rotation = rot;
  return el;
}

/** 1:1 world-locked UV box for B1 8px Savanna Stone blocks (strict 16px = 1 block pixel density!). */
function stoneBox(x0, y0, z0, x1, y1, z1, topTex = '#top', sideTex = '#side', botTex = '#bottom') {
  return {
    from: [x0, y0, z0],
    to: [x1, y1, z1],
    faces: {
      up:    { uv: [x0, z0, x1, z1], texture: topTex },
      down:  { uv: [x0, 16 - z1, x1, 16 - z0], texture: botTex },
      north: { uv: [16 - x1, 16 - y1, 16 - x0, 16 - y0], texture: sideTex },
      south: { uv: [x0, 16 - y1, x1, 16 - y0], texture: sideTex },
      east:  { uv: [16 - z1, 16 - y1, 16 - z0, 16 - y0], texture: sideTex },
      west:  { uv: [z0, 16 - y1, z1, 16 - y0], texture: sideTex },
    },
  };
}

function turnedVariants(model) {
  return [{ model }, { model, y: 90 }, { model, y: 180 }, { model, y: 270 }];
}

// Hero Cape Buffalo Bull Skull (Minecraft 1.21.1 legal block JSON, centered at [8, 0, 8], ~1.05b x 1.45b hornspan!)
function buildBuffaloSkullModel(withMandible) {
  const els = [
    // Cranium + occipital rear + foramen magnum
    mcBox([5.3, 1.5, 2.0], [10.7, 5.4, 6.8], '#bone_dust'),
    mcBox([6.1, 1.2, 0.4], [9.9, 3.8, 2.2], '#bone_dust'),
    mcBox([7.2, 1.5, 0.1], [8.8, 3.0, 0.6], '#cavity'),
    // Forehead frontal + recessed hollow eye sockets + brow & zygomatic cheek arches!
    mcBox([5.0, 4.4, 5.6], [11.0, 6.3, 9.8], '#bone'),
    mcBox([4.5, 2.4, 7.6], [6.1, 4.5, 9.8], '#cavity'),
    mcBox([9.9, 2.4, 7.6], [11.5, 4.5, 9.8], '#cavity'),
    // Left & right orbital brow arches, cheek arches & pillars
    mcBox([4.1, 4.6, 7.2], [5.2, 5.4, 10.1], '#bone'),
    mcBox([10.8, 4.6, 7.2], [11.9, 5.4, 10.1], '#bone'),
    mcBox([4.2, 1.8, 7.1], [5.1, 2.6, 10.3], '#bone'),
    mcBox([10.9, 1.8, 7.1], [11.8, 2.6, 10.3], '#bone'),
    mcBox([4.1, 2.5, 7.1], [5.0, 4.7, 7.9], '#bone'),
    mcBox([11.0, 2.5, 7.1], [11.9, 4.7, 7.9], '#bone'),
    mcBox([4.3, 2.5, 9.5], [5.2, 4.5, 10.3], '#bone'),
    mcBox([10.8, 2.5, 9.5], [11.7, 4.5, 10.3], '#bone'),
    // Tapered nasal bridge, hollow pear-shaped nasal cavity, maxilla walls, molar rows & dental pad
    mcBox([6.0, 2.8, 9.6], [10.0, 5.2, 14.0], '#bone', { axis: 'x', origin: [8, 4.0, 10], angle: 22.5 }),
    mcBox([6.9, 2.9, 13.0], [9.1, 3.9, 16.0], '#bone', { axis: 'x', origin: [8, 3.5, 13], angle: 22.5 }),
    mcBox([6.9, 1.2, 13.4], [9.1, 2.9, 16.2], '#cavity'),
    mcBox([5.7, 1.4, 10.0], [6.8, 3.4, 14.2], '#bone_dust'),
    mcBox([9.2, 1.4, 10.0], [10.3, 3.4, 14.2], '#bone_dust'),
    mcBox([6.3, 0.7, 13.8], [7.1, 1.6, 16.4], '#bone'),
    mcBox([8.9, 0.7, 13.8], [9.7, 1.6, 16.4], '#bone'),
    mcBox([6.8, 0.5, 16.2], [9.2, 1.3, 17.2], '#bone'),
    mcBox([6.5, 1.0, 9.0], [9.5, 1.8, 14.0], '#bone_dust'),
    // Exposed upper bovid molar enamel rows
    mcBox([5.8, 0.5, 9.6], [6.5, 1.5, 13.2], '#teeth'),
    mcBox([9.5, 0.5, 9.6], [10.2, 1.5, 13.2], '#teeth'),
    // ICONIC CAPE BUFFALO FUSED HELMET BOSS + CENTER CLEFT!
    mcBox([4.0, 5.4, 4.2], [7.8, 7.8, 8.2], '#horn_boss', { axis: 'z', origin: [7.8, 6.6, 6.2], angle: 22.5 }),
    mcBox([8.2, 5.4, 4.2], [12.0, 7.8, 8.2], '#horn_boss', { axis: 'z', origin: [8.2, 6.6, 6.2], angle: -22.5 }),
    mcBox([7.7, 5.6, 4.4], [8.3, 7.6, 8.0], '#cavity'),
    // Sweeping Down-Out-Up Cape Buffalo Horns (Left & Right, cleanly inside [-6, 22]!)
    // Left horn (-X)
    mcBox([1.5, 4.2, 4.8], [4.6, 6.5, 7.2], '#horn', { axis: 'z', origin: [4.5, 5.5, 6.0], angle: 22.5 }),
    mcBox([-1.2, 2.8, 5.2], [2.0, 5.0, 7.4], '#horn', { axis: 'z', origin: [1.5, 4.0, 6.2], angle: 22.5 }),
    mcBox([-3.4, 2.7, 5.4], [-0.8, 4.5, 7.3], '#horn'),
    mcBox([-4.5, 3.6, 5.4], [-2.7, 6.5, 7.0], '#horn', { axis: 'z', origin: [-3.5, 4.2, 6.2], angle: 22.5 }),
    mcBox([-4.1, 6.2, 5.4], [-2.7, 8.6, 6.7], '#horn', { axis: 'z', origin: [-3.4, 6.5, 6.0], angle: -22.5 }),
    mcBox([-3.2, 8.2, 5.5], [-2.2, 9.8, 6.5], '#horn_tip', { axis: 'z', origin: [-2.8, 8.4, 6.0], angle: -45 }),
    // Right horn (+X)
    mcBox([11.4, 4.2, 4.8], [14.5, 6.5, 7.2], '#horn', { axis: 'z', origin: [11.5, 5.5, 6.0], angle: -22.5 }),
    mcBox([14.0, 2.8, 5.2], [17.2, 5.0, 7.4], '#horn', { axis: 'z', origin: [14.5, 4.0, 6.2], angle: -22.5 }),
    mcBox([16.8, 2.7, 5.4], [19.4, 4.5, 7.3], '#horn'),
    mcBox([18.7, 3.6, 5.4], [20.5, 6.5, 7.0], '#horn', { axis: 'z', origin: [19.5, 4.2, 6.2], angle: -22.5 }),
    mcBox([18.7, 6.2, 5.4], [20.1, 8.6, 6.7], '#horn', { axis: 'z', origin: [19.4, 6.5, 6.0], angle: 22.5 }),
    mcBox([18.2, 8.2, 5.5], [19.2, 9.8, 6.5], '#horn_tip', { axis: 'z', origin: [18.8, 8.4, 6.0], angle: 45 }),
  ];
  if (withMandible) {
    // Detached curved L-shaped lower jawbone resting beside the snout!
    els.push(
      mcBox([11.8, 0.0, 10.0], [12.9, 1.3, 17.5], '#bone', { axis: 'y', origin: [12.4, 0, 13.5], angle: 22.5 }),
      mcBox([12.0, 0.2, 8.2],  [14.8, 1.2, 10.6], '#bone', { axis: 'y', origin: [12.4, 0, 10.0], angle: 22.5 }),
      mcBox([11.9, 1.1, 11.5], [12.8, 1.8, 14.8], '#teeth', { axis: 'y', origin: [12.4, 0, 13.5], angle: 22.5 })
    );
  }
  return {
    parent: 'minecraft:block/block',
    render_type: 'minecraft:cutout_mipped',
    textures: {
      particle: `${NS}:block/savanna_bone`,
      bone: `${NS}:block/savanna_bone`,
      bone_dust: `${NS}:block/savanna_bone_dusty`,
      horn_boss: `${NS}:block/buffalo_horn_boss`,
      horn: `${NS}:block/buffalo_horn`,
      horn_tip: `${NS}:block/buffalo_horn_tip`,
      teeth: `${NS}:block/savanna_bone_teeth`,
      cavity: `${NS}:block/savanna_bone_cavity`,
    },
    elements: els,
  };
}

// Articulated Cape Buffalo Ribcage Front (thoracic hump spines + 6 vaulted cathedral ribs + ridged fan scapula!)
function buildRibcageModel(part) {
  const els = [];
  if (part === 'front' || part === 'buried') {
    const nRibs = part === 'buried' ? 5 : 6;
    for (let i = 0; i < nRibs; i++) {
      const x = 1.5 + i * 2.5;
      const h = (part === 'buried' ? 7.5 : 10.5) + Math.sin((i / nRibs) * Math.PI) * 3.8;
      // Vertebral drum + tall Cape Buffalo thoracic hump spine!
      els.push(mcBox([x - 0.8, 0.8, 1.6], [x + 0.8, 2.8, 3.6], '#bone_dust'));
      els.push(mcBox([x - 0.4, 1.2, -3.4 - (i < 4 ? 1.4 : 0)], [x + 0.4, 2.4, 1.8], '#bone'));
      // Vaulted upper rib arch (with hyena-cracked marrow break on rib 2!)
      const broken = (i === 2) || (part === 'buried' && i === 4);
      els.push(mcBox([x - 0.35, 2.2, 2.4], [x + 0.35, h * 0.65, 3.3], '#bone', { axis: 'x', origin: [x, 2.2, 2.8], angle: -22.5 }));
      els.push(mcBox([x - 0.35, h * 0.58, 4.4], [x + 0.35, h, 5.4], '#bone', { axis: 'x', origin: [x, h * 0.65, 4.8], angle: -45 }));
      if (!broken) {
        els.push(mcBox([x - 0.35, h * 0.82, 7.6], [x + 0.35, h * 0.94, 12.2], '#bone'));
        els.push(mcBox([x - 0.35, 2.2, 12.6], [x + 0.35, h * 0.84, 13.5], '#bone_dust', { axis: 'x', origin: [x, 2.2, 13.0], angle: 22.5 }));
      } else {
        els.push(mcBox([x - 0.38, h * 0.85, 7.4], [x + 0.38, h * 0.96, 8.6], '#marrow'));
      }
      // Half-buried lower rib resting flat in dust
      els.push(mcBox([x - 0.32, 0.0, 2.8], [x + 0.32, 0.9, 13.4], '#bone_dust'));
    }
    if (part === 'front') {
      // Broad fan-shaped Shoulder Blade (Scapula) with raised central spine ridge!
      els.push(mcBox([1.2, 7.4, 5.0], [6.6, 8.2, 11.8], '#bone', { axis: 'x', origin: [4, 7.8, 8.4], angle: 22.5 }));
      els.push(mcBox([3.5, 8.0, 5.2], [4.3, 9.2, 11.6], '#bone', { axis: 'x', origin: [4, 7.8, 8.4], angle: 22.5 }));
      // Resting front humerus + hoof tip
      els.push(mcBox([-3.5, 0.4, 11.0], [2.5, 2.0, 12.6], '#bone', { axis: 'y', origin: [0, 1, 11.8], angle: -22.5 }));
    }
  } else {
    // Rear half: lumbar vertebrae + flared Butterfly Pelvis w/ hollow hip sockets + Femur & Tail!
    for (let i = 0; i < 4; i++) {
      const x = 0.8 + i * 2.5;
      els.push(mcBox([x - 0.8, 0.8, 2.4], [x + 0.8, 2.6, 4.2], '#bone_dust'));
      els.push(mcBox([x - 0.4, 2.4, 2.8], [x + 0.4, 4.8, 3.6], '#bone')); // lumbar wing
    }
    // Butterfly Pelvis (sacrum + flared upper ilium wing + ischium + dark hip ring!)
    els.push(mcBox([9.8, 2.2, 2.4], [15.4, 3.8, 5.4], '#bone_dust'));
    els.push(mcBox([8.6, 3.6, 4.4], [12.4, 8.8, 5.6], '#bone', { axis: 'z', origin: [10.5, 4.0, 5.0], angle: 22.5 }));
    els.push(mcBox([13.0, 3.4, 4.2], [16.0, 6.8, 5.3], '#bone', { axis: 'z', origin: [14.5, 4.0, 4.8], angle: -22.5 }));
    els.push(mcBox([11.8, 3.6, 4.8], [13.4, 5.2, 6.0], '#cavity'));
    els.push(mcBox([9.5, 0.2, 4.2], [14.2, 1.2, 8.4], '#bone_dust'));
    // Heavy knobby hind Femur + Tibia + dark hoof sheath
    els.push(mcBox([11.8, 1.0, 6.0], [13.6, 2.6, 13.8], '#bone', { axis: 'y', origin: [12.7, 1.5, 6.5], angle: 22.5 }));
    els.push(mcBox([13.2, 0.2, 12.6], [19.5, 1.4, 13.8], '#bone_dust', { axis: 'y', origin: [13.5, 0.8, 13.2], angle: -22.5 }));
    els.push(mcBox([19.2, 0.0, 14.5], [20.6, 1.0, 16.0], '#horn_tip'));
  }
  return {
    parent: 'minecraft:block/block',
    render_type: 'minecraft:cutout_mipped',
    textures: {
      particle: `${NS}:block/savanna_bone`,
      bone: `${NS}:block/savanna_bone`,
      bone_dust: `${NS}:block/savanna_bone_dusty`,
      marrow: `${NS}:block/savanna_bone_marrow`,
      cavity: `${NS}:block/savanna_bone_cavity`,
      horn_tip: `${NS}:block/buffalo_horn_tip`,
    },
    elements: els,
  };
}

function buildBoneScatterModel(variant) {
  const els = [];
  if (variant === 0) {
    // Knobby Femur + 2 curved ribs
    els.push(mcBox([2.0, 0.2, 6.5], [14.2, 1.8, 8.1], '#bone', { axis: 'y', origin: [8, 1, 7.3], angle: 22.5 }));
    els.push(mcBox([1.5, 0.0, 6.0], [3.6, 2.1, 8.6], '#bone', { axis: 'y', origin: [8, 1, 7.3], angle: 22.5 }));
    els.push(mcBox([12.4, 0.0, 6.0], [14.6, 2.1, 8.6], '#bone', { axis: 'y', origin: [8, 1, 7.3], angle: 22.5 }));
    els.push(mcBox([4.0, 0.4, 11.0], [12.0, 1.4, 12.0], '#bone', { axis: 'z', origin: [8, 0.8, 11.5], angle: 22.5 }));
    els.push(mcBox([3.0, 0.0, 2.2], [10.5, 1.0, 3.2], '#bone_dust', { axis: 'y', origin: [7, 0.5, 2.7], angle: -22.5 }));
  } else if (variant === 1) {
    // Half-buried Pelvis + 3 loose vertebrae
    els.push(mcBox([6.0, 0.6, 6.0], [11.5, 2.2, 9.0], '#bone_dust'));
    els.push(mcBox([5.0, 2.0, 7.6], [8.5, 6.4, 8.8], '#bone', { axis: 'z', origin: [6.8, 2.2, 8.2], angle: 22.5 }));
    els.push(mcBox([9.2, 1.8, 7.4], [12.0, 4.8, 8.6], '#bone', { axis: 'z', origin: [10.5, 2.0, 8.0], angle: -22.5 }));
    els.push(mcBox([8.0, 2.0, 8.0], [9.4, 3.4, 9.2], '#cavity'));
    els.push(mcBox([1.6, 0.0, 3.2], [3.4, 1.8, 4.8], '#bone'), mcBox([2.1, 1.8, 3.6], [2.9, 3.4, 4.4], '#bone'));
    els.push(mcBox([4.0, 0.0, 11.4], [5.8, 1.6, 13.0], '#bone_dust'), mcBox([12.4, 0.0, 11.0], [14.0, 1.6, 12.6], '#bone'));
  } else {
    // Ridged Fan Scapula + Mandible Jawbone + Tibia
    els.push(mcBox([2.2, 0.2, 3.0], [8.4, 1.1, 10.2], '#bone', { axis: 'y', origin: [5.3, 0.5, 6.6], angle: 22.5 }));
    els.push(mcBox([4.9, 1.0, 3.2], [5.7, 2.1, 10.0], '#bone', { axis: 'y', origin: [5.3, 0.5, 6.6], angle: 22.5 }));
    els.push(mcBox([10.5, 0.2, 4.5], [11.8, 1.6, 12.8], '#bone', { axis: 'y', origin: [11.2, 0.8, 8.6], angle: -22.5 }));
    els.push(mcBox([10.6, 1.4, 6.5], [11.6, 2.1, 9.8], '#teeth', { axis: 'y', origin: [11.2, 0.8, 8.6], angle: -22.5 }));
    els.push(mcBox([2.5, 0.0, 12.2], [10.8, 1.3, 13.5], '#bone_dust', { axis: 'y', origin: [6.5, 0.6, 12.8], angle: 22.5 }));
  }
  return {
    parent: 'minecraft:block/block',
    render_type: 'minecraft:cutout_mipped',
    textures: {
      particle: `${NS}:block/savanna_bone`,
      bone: `${NS}:block/savanna_bone`,
      bone_dust: `${NS}:block/savanna_bone_dusty`,
      cavity: `${NS}:block/savanna_bone_cavity`,
      teeth: `${NS}:block/savanna_bone_teeth`,
    },
    elements: els,
  };
}

function buildLeadwoodStump(variant) {
  const els = variant === 0
    ? [
        // Jagged hollowed ancient Leadwood stump (~1.25b tall w/ 4 flared surface roots + dark hollow center!)
        mcBox([2, 0, 2], [14, 7, 14], '#bark'),
        mcBox([3, 7, 3], [6, 16, 13], '#bark'),
        mcBox([10, 7, 3], [13, 19, 13], '#bark'),
        mcBox([6, 7, 3], [10, 14, 6], '#bark'),
        mcBox([6, 7, 10], [10, 11, 13], '#bark'),
        mcBox([6, 6, 6], [10, 10, 10], '#splinter'),
        // Flared roots gripping hardpan
        mcBox([-4, 0, 6], [2, 4, 10], '#bark'),
        mcBox([14, 0, 5], [20, 5, 9], '#bark'),
        mcBox([6, 0, -3], [10, 4, 2], '#bark'),
        mcBox([5, 0, 14], [9, 3, 19], '#bark'),
      ]
    : [
        // Shorter elephant-snapped split stump (~0.9b tall w/ splintered spike!)
        mcBox([3, 0, 3], [13, 8, 13], '#bark'),
        mcBox([3, 8, 3], [8, 14, 10], '#bark'),
        mcBox([8, 8, 7], [13, 11, 13], '#splinter'),
        mcBox([-3, 0, 5], [3, 3, 9], '#bark'),
        mcBox([13, 0, 8], [18, 4, 12], '#bark'),
      ];
  return {
    parent: 'minecraft:block/block',
    textures: { particle: `${NS}:block/leadwood_dead_bark`, bark: `${NS}:block/leadwood_dead_bark`, splinter: `${NS}:block/leadwood_dead_splinter` },
    elements: els,
  };
}

function buildBarkCurls(variant) {
  const els = variant === 0
    ? [
        mcBox([2, 0, 3], [8, 1.2, 5.5], '#bark', { axis: 'y', origin: [5, 0, 4], angle: 22.5 }),
        mcBox([9, 0, 8], [14.5, 1.0, 10.2], '#bark', { axis: 'y', origin: [11, 0, 9], angle: -22.5 }),
        mcBox([4, 0, 11], [10, 1.4, 12.6], '#splinter', { axis: 'y', origin: [7, 0, 12], angle: 45 }),
      ]
    : [
        mcBox([1.5, 0, 7], [11.5, 1.5, 8.8], '#bark', { axis: 'y', origin: [6.5, 0, 8], angle: -22.5 }),
        mcBox([10, 0, 2.5], [14, 1.0, 5.5], '#splinter', { axis: 'y', origin: [12, 0, 4], angle: 22.5 }),
      ];
  return {
    parent: 'minecraft:block/block',
    textures: { particle: `${NS}:block/leadwood_dead_bark`, bark: `${NS}:block/leadwood_dead_bark`, splinter: `${NS}:block/leadwood_dead_splinter` },
    elements: els,
  };
}

function buildCobbles(variant, texBase = 'savanna_stone', legacySlots = true) {
  const topTex = legacySlots ? '#lichen' : '#core';
  const sideTex = legacySlots ? '#dusty' : '#core';
  const els = variant === 0
    ? [
        stoneBox(2, 0, 3, 9, 5, 9, topTex, sideTex, '#core'),
        stoneBox(10, 0, 9, 15, 3, 14, '#core', sideTex, '#core'),
        stoneBox(3, 0, 11, 7, 2, 14, '#core', sideTex, '#core'),
      ]
    : variant === 1
      ? [
          stoneBox(3, 0, 4, 13, 3, 12, '#core', sideTex, '#core'),
          stoneBox(5, 3, 5, 11, 5, 10, topTex, '#core', '#core'),
          stoneBox(1, 0, 11, 4, 2, 14, '#core', sideTex, '#core'),
        ]
      : [
          stoneBox(4, 0, 4, 12, 6, 11, topTex, sideTex, '#core'),
          stoneBox(1, 0, 8, 5, 3, 13, '#core', sideTex, '#core'),
        ];
  const textures = legacySlots
    ? { particle: `${NS}:block/${texBase}`, core: `${NS}:block/${texBase}`, lichen: `${NS}:block/${texBase}_lichen`, dusty: `${NS}:block/${texBase}_dusty` }
    : { particle: `${NS}:block/${texBase}`, core: `${NS}:block/${texBase}` };
  return { parent: 'minecraft:block/block', textures, elements: els };
}

// =============================================================================
// Export All Biome #2 Assets
// =============================================================================
function exportGame() {
  const texB = path.join(ASSETS, 'textures', 'block');
  const modB = path.join(ASSETS, 'models', 'block');
  const modI = path.join(ASSETS, 'models', 'item');
  const bs   = path.join(ASSETS, 'blockstates');

  // 1. Ground, Pan, Track & Fringe Textures
  const flatBuf    = makeRecolored(LUM_SOIL, PAL.flat, 0.50, false);
  const crackedBuf = makeCracked(PAL.cracked, PAL.crackLine);
  const dustBuf    = makeRecolored(LUM_SOIL, PAL.dust, 0.72, true);
  const gritBuf    = makeRecolored(LUM_SOIL, PAL.grit, 0.85, false);
  const alkaliBuf  = makeCracked(PAL.alkali, PAL.alkaliCrack);
  const hoofBuf    = makePanWithTracks('hoof');
  const pawBuf     = makePanWithTracks('paw');

  writePng(path.join(texB, 'hardpan_flat.png'), 16, 16, flatBuf);
  writePng(path.join(texB, 'hardpan_cracked.png'), 16, 16, crackedBuf);
  writePng(path.join(texB, 'dust_earth.png'), 16, 16, dustBuf);
  writePng(path.join(texB, 'pebble_grit.png'), 16, 16, gritBuf);
  writePng(path.join(texB, 'alkali_pan_clay.png'), 16, 16, alkaliBuf);
  writePng(path.join(texB, 'alkali_pan_tracks_hoof.png'), 16, 16, hoofBuf);
  writePng(path.join(texB, 'alkali_pan_tracks_paw.png'), 16, 16, pawBuf);

  for (const [key, src, seed] of [['dust', dustBuf, 400], ['hardpan', flatBuf, 500]]) {
    for (let i = 0; i < 3; i++) writePng(path.join(texB, `ground_fringe_${key}_${i}.png`), 16, 16, makeFringe(src, seed + i + 1, false));
    writePng(path.join(texB, `ground_fringe_${key}_c.png`), 16, 16, makeFringe(src, seed + 9, true));
  }

  for (const name of ['hardpan_flat', 'hardpan_cracked', 'dust_earth', 'pebble_grit', 'alkali_pan_clay', 'alkali_pan_tracks_hoof', 'alkali_pan_tracks_paw']) {
    writeJson(path.join(modB, `${name}.json`), {
      parent: 'minecraft:block/cube_all',
      render_type: 'minecraft:cutout_mipped',
      textures: { all: `${NS}:block/${name}` },
    });
    writeJson(path.join(bs, `${name}.json`), { variants: { '': turnedVariants(`${NS}:block/${name}`) } });
    writeJson(path.join(modI, `${name}.json`), { parent: `${NS}:block/${name}` });
  }

  // Wind-Blown Dust Drift Layers (layers=1..4 -> 2, 4, 6, 8 px snow-layer style hugging boulders!)
  const driftVars = {};
  for (let layer = 1; layer <= 4; layer++) {
    const h = layer * 2;
    const mName = `dust_drift_height_${h}`;
    writeJson(path.join(modB, `${mName}.json`), {
      parent: 'minecraft:block/thin_block',
      textures: { particle: `${NS}:block/dust_earth`, texture: `${NS}:block/dust_earth` },
      elements: [stoneBox(0, 0, 0, 16, h, 16, '#texture', '#texture', '#texture')],
    });
    driftVars[`layers=${layer}`] = turnedVariants(`${NS}:block/${mName}`);
  }
  writeJson(path.join(bs, 'dust_drift.json'), { variants: driftVars });
  writeJson(path.join(modI, 'dust_drift.json'), { parent: `${NS}:block/dust_drift_height_2` });

  // 2A. Warm Vanilla Savanna Stone Kit (Exact MC 1.21.1 stone.png map, 1-Tile Uniform, 1:1 world-locked UVs!)
  // Drop-in replacement for Golden Grass Plains, Savanna Woodland, Open Woodland (& optional Red-Earth Thornveld)
  const warmStoneBuf = makeIndexedStone(MC_STONE_MAP, PAL.warmVanillaStone);
  writePng(path.join(texB, 'savanna_stone.png'), 16, 16, warmStoneBuf);
  writePng(path.join(texB, 'savanna_stone_lichen.png'), 16, 16, warmStoneBuf);
  writePng(path.join(texB, 'savanna_stone_streaked.png'), 16, 16, warmStoneBuf);
  writePng(path.join(texB, 'savanna_stone_dusty.png'), 16, 16, warmStoneBuf);

  const stoneTexMap = {
    particle: `${NS}:block/savanna_stone`,
    top: `${NS}:block/savanna_stone_lichen`,
    side: `${NS}:block/savanna_stone_streaked`,
    bottom: `${NS}:block/savanna_stone`,
    dusty: `${NS}:block/savanna_stone_dusty`,
  };
  writeJson(path.join(modB, 'savanna_stone.json'), { parent: 'minecraft:block/cube_all', textures: { all: `${NS}:block/savanna_stone` } });
  writeJson(path.join(bs, 'savanna_stone.json'), { variants: { '': turnedVariants(`${NS}:block/savanna_stone`) } });
  writeJson(path.join(modI, 'savanna_stone.json'), { parent: `${NS}:block/savanna_stone` });
  writeJson(path.join(modB, 'savanna_boulder.json'), {
    loader: `${NS}:boulder`,
    parent: 'minecraft:block/block',
    textures: {
      particle: `${NS}:block/savanna_stone`,
      core: `${NS}:block/savanna_stone`,
      lichen: `${NS}:block/savanna_stone_lichen`,
      streaked: `${NS}:block/savanna_stone_streaked`,
      dusty: `${NS}:block/savanna_stone_dusty`,
    },
  });
  writeJson(path.join(bs, 'savanna_boulder.json'), { variants: { '': { model: `${NS}:block/savanna_boulder` } } });

  // B1 8px Half-Block Sculpting Shapes (world-locked 1:1 UVs, zero micro-pixel distortion!)
  writeJson(path.join(modB, 'savanna_stone_slab.json'), { parent: 'minecraft:block/block', textures: stoneTexMap, elements: [stoneBox(0, 0, 0, 16, 8, 16, '#top', '#dusty', '#bottom')] });
  writeJson(path.join(modB, 'savanna_stone_slab_top.json'), { parent: 'minecraft:block/block', textures: stoneTexMap, elements: [stoneBox(0, 8, 0, 16, 16, 16, '#top', '#side', '#bottom')] });
  writeJson(path.join(bs, 'savanna_stone_slab.json'), {
    variants: {
      'type=bottom': { model: `${NS}:block/savanna_stone_slab` },
      'type=top':    { model: `${NS}:block/savanna_stone_slab_top` },
      'type=double': { model: `${NS}:block/savanna_stone` },
    },
  });
  writeJson(path.join(modI, 'savanna_stone_slab.json'), { parent: `${NS}:block/savanna_stone_slab` });

  writeJson(path.join(modB, 'savanna_stone_step.json'), {
    parent: 'minecraft:block/block', textures: stoneTexMap,
    elements: [stoneBox(0, 0, 0, 16, 8, 16, '#top', '#side', '#bottom'), stoneBox(0, 8, 0, 16, 16, 8, '#top', '#side', '#bottom')],
  });
  writeJson(path.join(modB, 'savanna_stone_undercut.json'), {
    parent: 'minecraft:block/block', textures: stoneTexMap,
    elements: [stoneBox(0, 8, 0, 16, 16, 16, '#top', '#side', '#bottom'), stoneBox(0, 0, 0, 16, 8, 8, '#bottom', '#side', '#bottom')],
  });
  writeJson(path.join(modB, 'savanna_stone_corner.json'), {
    parent: 'minecraft:block/block', textures: stoneTexMap,
    elements: [stoneBox(0, 0, 0, 16, 8, 16, '#top', '#side', '#bottom'), stoneBox(0, 8, 0, 8, 16, 8, '#top', '#side', '#bottom')],
  });
  writeJson(path.join(modB, 'savanna_stone_undercut_corner.json'), {
    parent: 'minecraft:block/block', textures: stoneTexMap,
    elements: [stoneBox(0, 8, 0, 16, 16, 16, '#top', '#side', '#bottom'), stoneBox(0, 0, 0, 8, 8, 8, '#bottom', '#side', '#bottom')],
  });
  writeJson(path.join(modB, 'savanna_stone_octant.json'), {
    parent: 'minecraft:block/block', textures: stoneTexMap,
    elements: [stoneBox(4, 0, 4, 12, 8, 12, '#top', '#side', '#bottom')],
  });
  const shapeVars = {};
  for (const sh of ['step', 'undercut', 'corner', 'undercut_corner', 'octant']) {
    for (const [f, y] of [['north', 0], ['east', 90], ['south', 180], ['west', 270]]) {
      shapeVars[`shape=${sh},facing=${f}`] = y === 0 ? { model: `${NS}:block/savanna_stone_${sh}` } : { model: `${NS}:block/savanna_stone_${sh}`, y };
    }
  }
  writeJson(path.join(bs, 'savanna_stone_shell.json'), { variants: shapeVars });

  const cobbleVars = [];
  for (let i = 0; i < 3; i++) {
    writeJson(path.join(modB, `savanna_cobbles_${i}.json`), buildCobbles(i, 'savanna_stone', true));
    cobbleVars.push(...turnedVariants(`${NS}:block/savanna_cobbles_${i}`));
  }
  writeJson(path.join(bs, 'savanna_cobbles.json'), { variants: { '': cobbleVars } });
  writeJson(path.join(modI, 'savanna_cobbles.json'), { parent: `${NS}:block/savanna_cobbles_0` });

  // 2B. Deep Bushveld Tuff Rock Kit (Exact MC 1.21.1 tuff.png map, 1-Tile Uniform, 1:1 world-locked UVs!)
  // For Deadwood Flats, Rocky Boulder Steppe, Floodplains / Riverbanks, and future Giant Kopjes
  const tuffBuf = makeIndexedStone(MC_TUFF_MAP, PAL.bushveldTuff);
  writePng(path.join(texB, 'bushveld_tuff.png'), 16, 16, tuffBuf);

  const tuffTexMap = {
    particle: `${NS}:block/bushveld_tuff`,
    top: `${NS}:block/bushveld_tuff`,
    side: `${NS}:block/bushveld_tuff`,
    bottom: `${NS}:block/bushveld_tuff`,
  };
  writeJson(path.join(modB, 'bushveld_tuff.json'), { parent: 'minecraft:block/cube_all', textures: { all: `${NS}:block/bushveld_tuff` } });
  writeJson(path.join(bs, 'bushveld_tuff.json'), { variants: { '': turnedVariants(`${NS}:block/bushveld_tuff`) } });
  writeJson(path.join(modI, 'bushveld_tuff.json'), { parent: `${NS}:block/bushveld_tuff` });

  writeJson(path.join(modB, 'bushveld_tuff_boulder.json'), {
    loader: `${NS}:boulder`,
    parent: 'minecraft:block/block',
    textures: {
      particle: `${NS}:block/bushveld_tuff`,
      core: `${NS}:block/bushveld_tuff`,
      lichen: `${NS}:block/bushveld_tuff`,
      streaked: `${NS}:block/bushveld_tuff`,
      dusty: `${NS}:block/bushveld_tuff`,
    },
  });
  writeJson(path.join(bs, 'bushveld_tuff_boulder.json'), { variants: { '': { model: `${NS}:block/bushveld_tuff_boulder` } } });

  writeJson(path.join(modB, 'bushveld_tuff_slab.json'), { parent: 'minecraft:block/block', textures: tuffTexMap, elements: [stoneBox(0, 0, 0, 16, 8, 16, '#top', '#side', '#bottom')] });
  writeJson(path.join(modB, 'bushveld_tuff_slab_top.json'), { parent: 'minecraft:block/block', textures: tuffTexMap, elements: [stoneBox(0, 8, 0, 16, 16, 16, '#top', '#side', '#bottom')] });
  writeJson(path.join(bs, 'bushveld_tuff_slab.json'), {
    variants: {
      'type=bottom': { model: `${NS}:block/bushveld_tuff_slab` },
      'type=top':    { model: `${NS}:block/bushveld_tuff_slab_top` },
      'type=double': { model: `${NS}:block/bushveld_tuff` },
    },
  });
  writeJson(path.join(modI, 'bushveld_tuff_slab.json'), { parent: `${NS}:block/bushveld_tuff_slab` });

  const tuffCobbleVars = [];
  for (let i = 0; i < 3; i++) {
    writeJson(path.join(modB, `bushveld_tuff_cobbles_${i}.json`), buildCobbles(i, 'bushveld_tuff', false));
    tuffCobbleVars.push(...turnedVariants(`${NS}:block/bushveld_tuff_cobbles_${i}`));
  }
  writeJson(path.join(bs, 'bushveld_tuff_cobbles.json'), { variants: { '': tuffCobbleVars } });
  writeJson(path.join(modI, 'bushveld_tuff_cobbles.json'), { parent: `${NS}:block/bushveld_tuff_cobbles_0` });

  // 3. Bone-Silver Bleached Leadwood Deadwood (All-Around Bark, Stumps & Bark Curls — ZERO holes!)
  writePng(path.join(texB, 'leadwood_dead_bark.png'), 16, 16, makeLeadwoodBark(false));
  writePng(path.join(texB, 'leadwood_dead_bark_top.png'), 16, 16, makeLeadwoodBark(true));
  writePng(path.join(texB, 'leadwood_dead_splinter.png'), 16, 16, makeRecolored(LUM_SOIL, PAL.barkSplinter, 0.55, false));

  writeJson(path.join(modB, 'leadwood_dead_wood.json'), {
    parent: 'minecraft:block/cube_column',
    textures: { end: `${NS}:block/leadwood_dead_bark_top`, side: `${NS}:block/leadwood_dead_bark` },
  });
  writeJson(path.join(bs, 'leadwood_dead_wood.json'), {
    variants: {
      'axis=y': { model: `${NS}:block/leadwood_dead_wood` },
      'axis=z': { model: `${NS}:block/leadwood_dead_wood`, x: 90 },
      'axis=x': { model: `${NS}:block/leadwood_dead_wood`, x: 90, y: 90 },
    },
  });
  writeJson(path.join(modI, 'leadwood_dead_wood.json'), { parent: `${NS}:block/leadwood_dead_wood` });

  const stumpVars = [];
  for (let i = 0; i < 2; i++) {
    writeJson(path.join(modB, `leadwood_dead_stump_${i}.json`), buildLeadwoodStump(i));
    stumpVars.push(...turnedVariants(`${NS}:block/leadwood_dead_stump_${i}`));
  }
  writeJson(path.join(bs, 'leadwood_dead_stump.json'), { variants: { '': stumpVars } });
  writeJson(path.join(modI, 'leadwood_dead_stump.json'), { parent: `${NS}:block/leadwood_dead_stump_0` });

  const curlVars = [];
  for (let i = 0; i < 2; i++) {
    writeJson(path.join(modB, `leadwood_bark_curls_${i}.json`), buildBarkCurls(i));
    curlVars.push(...turnedVariants(`${NS}:block/leadwood_bark_curls_${i}`));
  }
  writeJson(path.join(bs, 'leadwood_bark_curls.json'), { variants: { '': curlVars } });
  writeJson(path.join(modI, 'leadwood_bark_curls.json'), { parent: `${NS}:block/leadwood_bark_curls_0` });

  // 4. Sun-Bleached Cape Buffalo Bone Carcasses & Scattered Bones
  writePng(path.join(texB, 'savanna_bone.png'), 16, 16, makeBoneTex(false));
  writePng(path.join(texB, 'savanna_bone_dusty.png'), 16, 16, makeBoneTex(true));
  writePng(path.join(texB, 'savanna_bone_marrow.png'), 16, 16, makeMarrowTex());
  writePng(path.join(texB, 'buffalo_horn_boss.png'), 16, 16, makeHornTex(true));
  writePng(path.join(texB, 'buffalo_horn.png'), 16, 16, makeHornTex(false));
  writePng(path.join(texB, 'buffalo_horn_tip.png'), 16, 16, makeSolid(PAL.hornTip));
  writePng(path.join(texB, 'savanna_bone_teeth.png'), 16, 16, makeTeethTex());
  writePng(path.join(texB, 'savanna_bone_cavity.png'), 16, 16, makeSolid(PAL.boneCavity));

  writeJson(path.join(modB, 'buffalo_skull.json'), buildBuffaloSkullModel(false));
  writeJson(path.join(modB, 'buffalo_skull_mandible.json'), buildBuffaloSkullModel(true));
  const skullVars = {};
  for (const [f, y] of [['north', 0], ['east', 90], ['south', 180], ['west', 270]]) {
    skullVars[`facing=${f},jaw=false`] = y === 0 ? { model: `${NS}:block/buffalo_skull` } : { model: `${NS}:block/buffalo_skull`, y };
    skullVars[`facing=${f},jaw=true`]  = y === 0 ? { model: `${NS}:block/buffalo_skull_mandible` } : { model: `${NS}:block/buffalo_skull_mandible`, y };
  }
  writeJson(path.join(bs, 'buffalo_skull.json'), { variants: skullVars });
  writeJson(path.join(modI, 'buffalo_skull.json'), { parent: `${NS}:block/buffalo_skull` });

  for (const part of ['front', 'rear', 'buried']) {
    writeJson(path.join(modB, `buffalo_ribcage_${part}.json`), buildRibcageModel(part));
  }
  const ribVars = {};
  for (const part of ['front', 'rear', 'buried']) {
    for (const [f, y] of [['north', 0], ['east', 90], ['south', 180], ['west', 270]]) {
      ribVars[`part=${part},facing=${f}`] = y === 0 ? { model: `${NS}:block/buffalo_ribcage_${part}` } : { model: `${NS}:block/buffalo_ribcage_${part}`, y };
    }
  }
  writeJson(path.join(bs, 'buffalo_ribcage.json'), { variants: ribVars });
  writeJson(path.join(modI, 'buffalo_ribcage.json'), { parent: `${NS}:block/buffalo_ribcage_front` });

  const scatVars = [];
  for (let i = 0; i < 3; i++) {
    writeJson(path.join(modB, `savanna_bones_scatter_${i}.json`), buildBoneScatterModel(i));
    scatVars.push(...turnedVariants(`${NS}:block/savanna_bones_scatter_${i}`));
  }
  writeJson(path.join(bs, 'savanna_bones_scatter.json'), { variants: { '': scatVars } });
  writeJson(path.join(modI, 'savanna_bones_scatter.json'), { parent: `${NS}:block/savanna_bones_scatter_0` });

  // 5. Sparse Clipped Boulder-Root Tuft
  writePng(path.join(texB, 'dry_grass_clipped.png'), 16, 16, makeSprite(SPARSE_TUFT_SPRITE, PAL.grassRamp));
  writeJson(path.join(modB, 'dry_grass_clipped.json'), {
    parent: `${NS}:block/dry_grass_tuft`,
    textures: { '0': `${NS}:block/dry_grass_clipped`, '1': `${NS}:block/dry_grass_clipped`, '2': `${NS}:block/dry_grass_clipped`, '3': `${NS}:block/dry_grass_clipped` },
  });
  writeJson(path.join(bs, 'dry_grass_clipped.json'), { variants: { '': turnedVariants(`${NS}:block/dry_grass_clipped`) } });
  writeJson(path.join(modI, 'dry_grass_clipped.json'), { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/dry_grass_clipped` } });

  console.log('EXPORT OK: Biome #2 Bleached Deadwood & Boulder Flats complete asset pack written.');
}

// =============================================================================
// Strict Automated Verifier (PNG Dimensions/Alpha + Minecraft 1.21.1 JSON Legality)
// =============================================================================
function verifyGame() {
  const errors = [];
  const check = (cond, msg) => { if (!cond) errors.push(msg); };
  const texB = path.join(ASSETS, 'textures', 'block');
  const modB = path.join(ASSETS, 'models', 'block');
  const bs   = path.join(ASSETS, 'blockstates');

  const opaquePngs = [
    'hardpan_flat', 'hardpan_cracked', 'dust_earth', 'pebble_grit',
    'alkali_pan_clay', 'alkali_pan_tracks_hoof', 'alkali_pan_tracks_paw',
    'savanna_stone', 'savanna_stone_lichen', 'savanna_stone_streaked', 'savanna_stone_dusty',
    'bushveld_tuff',
    'leadwood_dead_bark', 'leadwood_dead_bark_top', 'leadwood_dead_splinter',
    'savanna_bone', 'savanna_bone_dusty', 'savanna_bone_marrow',
    'buffalo_horn_boss', 'buffalo_horn', 'buffalo_horn_tip', 'savanna_bone_teeth', 'savanna_bone_cavity',
  ];
  let pngCount = 0;
  for (const name of opaquePngs) {
    const p = path.join(texB, `${name}.png`);
    check(fs.existsSync(p), `Missing texture ${name}.png`);
    if (fs.existsSync(p)) {
      const img = decodePng(fs.readFileSync(p)); pngCount++;
      check(img.w === 16 && img.h === 16, `${name}.png size != 16x16`);
      let tr = 0; for (let i = 0; i < 256; i++) if (img.data[i * img.bpp + 3] < 255) tr++;
      check(tr === 0, `${name}.png has ${tr} transparent pixels`);
    }
  }
  for (const key of ['dust', 'hardpan']) {
    for (const part of ['0', '1', '2', 'c']) {
      const p = path.join(texB, `ground_fringe_${key}_${part}.png`);
      check(fs.existsSync(p), `Missing fringe ${key}_${part}`);
      if (fs.existsSync(p)) { const img = decodePng(fs.readFileSync(p)); pngCount++; check(img.w === 16 && img.h === 16, `fringe size != 16x16`); }
    }
  }
  const clipP = path.join(texB, 'dry_grass_clipped.png');
  check(fs.existsSync(clipP), 'Missing dry_grass_clipped.png');
  if (fs.existsSync(clipP)) {
    const img = decodePng(fs.readFileSync(clipP)); pngCount++;
    let bot = 0; for (let x = 0; x < 16; x++) if (img.data[(15 * 16 + x) * img.bpp + 3] >= 128) bot++;
    check(bot >= 4, `dry_grass_clipped weak bottom anchor (${bot} px)`);
  }

  // Verify every custom element model for strict MC 1.21.1 legality ([-16,32], legal angles, valid UVs)
  const legalAngles = new Set([-45, -22.5, 0, 22.5, 45]);
  const modelFiles = [
    'dust_drift_height_2', 'dust_drift_height_4', 'dust_drift_height_6', 'dust_drift_height_8',
    'savanna_stone_slab', 'savanna_stone_slab_top', 'savanna_stone_step', 'savanna_stone_undercut',
    'savanna_stone_corner', 'savanna_stone_undercut_corner', 'savanna_stone_octant',
    'savanna_cobbles_0', 'savanna_cobbles_1', 'savanna_cobbles_2',
    'bushveld_tuff_slab', 'bushveld_tuff_slab_top',
    'bushveld_tuff_cobbles_0', 'bushveld_tuff_cobbles_1', 'bushveld_tuff_cobbles_2',
    'leadwood_dead_stump_0', 'leadwood_dead_stump_1', 'leadwood_bark_curls_0', 'leadwood_bark_curls_1',
    'buffalo_skull', 'buffalo_skull_mandible',
    'buffalo_ribcage_front', 'buffalo_ribcage_rear', 'buffalo_ribcage_buried',
    'savanna_bones_scatter_0', 'savanna_bones_scatter_1', 'savanna_bones_scatter_2',
  ];
  let elCount = 0;
  for (const name of modelFiles) {
    const p = path.join(modB, `${name}.json`);
    check(fs.existsSync(p), `Missing model ${name}.json`);
    if (!fs.existsSync(p)) continue;
    const m = JSON.parse(fs.readFileSync(p, 'utf8'));
    check(Array.isArray(m.elements) && m.elements.length > 0, `${name}.json has no elements`);
    for (const [idx, el] of m.elements.entries()) {
      elCount++;
      for (let a = 0; a < 3; a++) {
        check(el.from[a] >= -16 && el.from[a] <= 32, `${name} el ${idx} from[${a}]=${el.from[a]} out of [-16,32]`);
        check(el.to[a] >= -16 && el.to[a] <= 32, `${name} el ${idx} to[${a}]=${el.to[a]} out of [-16,32]`);
      }
      if (el.rotation) {
        check(legalAngles.has(el.rotation.angle), `${name} el ${idx} illegal angle ${el.rotation.angle}`);
        check(['x', 'y', 'z'].includes(el.rotation.axis), `${name} el ${idx} illegal axis ${el.rotation.axis}`);
      }
      for (const [fn, face] of Object.entries(el.faces)) {
        if (face.uv) {
          for (const u of face.uv) check(u >= 0 && u <= 16, `${name} el ${idx} ${fn} UV ${u} out of [0,16]`);
        }
      }
    }
  }

  // Verify every blockstate JSON parses cleanly
  const bsFiles = [
    'hardpan_flat', 'hardpan_cracked', 'dust_earth', 'pebble_grit',
    'alkali_pan_clay', 'alkali_pan_tracks_hoof', 'alkali_pan_tracks_paw', 'dust_drift',
    'savanna_stone', 'savanna_boulder', 'savanna_stone_slab', 'savanna_stone_shell', 'savanna_cobbles',
    'bushveld_tuff', 'bushveld_tuff_boulder', 'bushveld_tuff_slab', 'bushveld_tuff_cobbles',
    'leadwood_dead_wood', 'leadwood_dead_stump', 'leadwood_bark_curls',
    'buffalo_skull', 'buffalo_ribcage', 'savanna_bones_scatter', 'dry_grass_clipped',
  ];
  for (const name of bsFiles) {
    const p = path.join(bs, `${name}.json`);
    check(fs.existsSync(p), `Missing blockstate ${name}.json`);
    if (fs.existsSync(p)) JSON.parse(fs.readFileSync(p, 'utf8'));
  }

  if (errors.length > 0) {
    console.error('VERIFY FAIL:\n  - ' + errors.join('\n  - '));
    process.exit(1);
  }
  console.log(`VERIFY PASS: 0 errors (${pngCount} PNGs, ${modelFiles.length} custom models [${elCount} legal MC elements], ${bsFiles.length} blockstates verified).`);
}

const cmd = process.argv[2] || 'game';
if (cmd === 'game') { exportGame(); verifyGame(); }
else if (cmd === 'verify') verifyGame();
else { console.error('Usage: node tools/deadwood_flats_export.js [game|verify]'); process.exit(1); }
