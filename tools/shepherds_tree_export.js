#!/usr/bin/env node
/**
 * Shepherd's Tree (Boscia albitrunca) — Biome #1 Golden Grass Plains Shade Tree Exporter & Verifier
 * Approved by user 2026-12-13 (shepherds_tree_studio.html v2 + shepherds_tree_trunk_studio.html v3):
 *   - Option A: Kalahari Warm Ivory Bark + Deep Evergreen Olive Foliage (locked)
 *   - Unified Vanilla-Friendly 16px + 8px Architecture (v3 Trunk & Branch Rethink):
 *     * Trunk: sturdy 1x1 solid wood core with smooth monotonic 8px (0.5b) leans (zero S-kink, zero 4px micro-stairs)
 *     * Branches: Sculpted Planar Y-Arches on the matching 8px (0.5b) half-block grid — each limb sweeps
 *       cleanly in a single vertical plane and turns outward only at deliberate Y-splits (zero 3-axis diagonal blobs!)
 *     * Acacia V2 Limb Loader compatible: each 8px half-block emits cleanly as a 2x2x2 quarter-block cluster
 *   - Taller stately savanna silhouettes: Young (~6.0b), Form A Broad Kalahari Fork (~10.2b, gentle 0.5b lean),
 *     Form B Wind-Swept Shepherd (~9.8b, smooth 1.0b monotonic lean), Ancient Matriarch (~11.8b)
 *   - Spacious walkable browse-line shade (3.0-3.8b clear headroom underneath)
 *   - Towering ~10.2b Sun-Bleached Alabaster Dead Snags (matching Form A/B/Ancient bare planar Y-arch skeletons
 *     with snapped outer tips, lightning-split crown spire & scattered fallen sun-bleached ivory limbs)
 *   - All-around continuous bark (zero dark pith holes on limbs/snags) & 1:1 world-locked UVs
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/shepherds_tree_export.js game
 *   node tools/shepherds_tree_export.js verify
 */
'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');
const NS = 'antcolonies';

const PAL = {
  // Option A · Kalahari Warm Ivory Bark (Living)
  barkBase: '#E2D8C6',
  barkHi: '#EFE8D9',
  barkShadow: '#C8BCA8',
  barkScar: '#B3A691',
  barkAncientBase: '#D9CEBA',
  barkAncientFissure: '#9E907C',
  heartwoodLight: '#D8C39C',
  heartwoodMid: '#C3A87E',
  heartwoodRing: '#AD9067',
  // Charred variants (fire-ecology parity with Acacia V2)
  charBase: '#3A342F',
  charHi: '#524A43',
  charDark: '#231F1C',
  // Sun-Bleached Alabaster Ivory Deadwood (Showstopper Dead Snag!)
  deadHi: '#FAF7F0',
  deadBase: '#EDE7DC',
  deadShadow: '#D2C9BA',
  deadCrack: '#8D8375',
  // Weathered Bone-Silver secondary deadwood
  silverHi: '#EFECE6',
  silverBase: '#DCD7CE',
  silverShadow: '#BEB8AD',
  silverCrack: '#7E7970',
  // Option A · Drought-Hardy Deep Evergreen Olive Foliage
  leafDeep: '#364A1E',
  leafDark: '#465E27',
  leafMid: '#5B7432',
  leafLit: '#728B3F',
  leafFlush: '#92A852',
  twigHint: '#8D846E',
  // Fire-scorched foliage
  scorchDeep: '#59421E',
  scorchDark: '#755726',
  scorchMid: '#947133',
  scorchLit: '#B38D44',
  // Planks
  plankHi: '#E8DEC8',
  plankBase: '#DCD0B8',
  plankShadow: '#C7B89E',
  plankGroove: '#A8977E'
};

// =============================================================================
// Minimal zero-dependency PNG encoder & decoder (RGBA 8-bit)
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
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length, 0);
  const t = Buffer.from(type, 'ascii');
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(Buffer.concat([t, data])), 0);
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
    pngChunk('IEND', Buffer.alloc(0))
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
  for (let y = 0; y < h; y++) {
    const rowOff = y * (1 + w * bpp) + 1;
    for (let x = 0; x < w; x++) {
      const di = (y * w + x) * 4;
      const si = rowOff + x * bpp;
      rgba[di] = raw[si]; rgba[di + 1] = raw[si + 1]; rgba[di + 2] = raw[si + 2];
      rgba[di + 3] = bpp === 4 ? raw[si + 3] : 255;
    }
  }
  return { w, h, rgba };
}

function hash2(x, y) {
  let h = (x * 374761393 + y * 668265263) ^ 0x5bf03635;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
}
function hex2rgb(hex) {
  const n = parseInt(hex.slice(1), 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}
function clamp(v, lo, hi) { return Math.max(lo, Math.min(hi, v)); }
function mixRgb(a, b, t) {
  return [
    Math.round(a[0] + (b[0] - a[0]) * t),
    Math.round(a[1] + (b[1] - a[1]) * t),
    Math.round(a[2] + (b[2] - a[2]) * t)
  ];
}

function makeImg(w, h, fn) {
  const rgba = Buffer.alloc(w * h * 4);
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      const [r, g, b, a] = fn(x, y);
      const i = (y * w + x) * 4;
      rgba[i] = clamp(Math.round(r), 0, 255);
      rgba[i + 1] = clamp(Math.round(g), 0, 255);
      rgba[i + 2] = clamp(Math.round(b), 0, 255);
      rgba[i + 3] = clamp(Math.round(a === undefined ? 255 : a), 0, 255);
    }
  }
  return rgba;
}

// RGB edge-bleed for cutout_mipped textures so mipmaps never get dark black halos
function bleedTransparentRgb(w, h, rgba) {
  const out = Buffer.from(rgba);
  for (let pass = 0; pass < 3; pass++) {
    const snap = Buffer.from(out);
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        const i = (y * w + x) * 4;
        if (snap[i + 3] > 0) continue;
        let r = 0, g = 0, b = 0, cnt = 0;
        for (let dy = -1; dy <= 1; dy++) {
          for (let dx = -1; dx <= 1; dx++) {
            const nx = x + dx, ny = y + dy;
            if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;
            const ni = (ny * w + nx) * 4;
            if (snap[ni + 3] > 0 || (snap[ni] | snap[ni + 1] | snap[ni + 2]) !== 0) {
              r += snap[ni]; g += snap[ni + 1]; b += snap[ni + 2]; cnt++;
            }
          }
        }
        if (cnt > 0) {
          out[i] = Math.round(r / cnt);
          out[i + 1] = Math.round(g / cnt);
          out[i + 2] = Math.round(b / cnt);
        }
      }
    }
  }
  return out;
}

// =============================================================================
// 1. TEXTURES (17 CRISP 16x16 PNGs)
// =============================================================================
const LEAF_ART_MAIN = [
  '.232.121.2321.1.', '1233201223321012', '2321012321012232', '110.123210t12321',
  '.12122101212210.', '2321012321012321', '3210123320123210', '10.1221012210121',
  '.123210123210122', '233210t122101232', '1221012321012331', '010.12321012210.',
  '.121221012321012', '2321012232101232', '1210123210122101', '.1.1221.0121.12.'
];
const LEAF_ART_FLUSH = [
  '.343.232.3432.2.', '2344312334432123', '3432123432123343', '221.234321t23432',
  '.23233212323321.', '3432123432123432', '4321234431234321', '21.2332123321232',
  '.234321234321233', '344321t233212343', '2332123432123442', '121.23432123321.',
  '.232332123432123', '3432123343212343', '2321234321233212', '.2.2332.1232.23.'
];
const SAPLING_ART = [
  '................', '.....234........', '....123421......', '...23210232.....',
  '..1232123321....', '..2321012212....', '...12212321.....', '....012210......',
  '.....1t1........', '......t.........', '......t.........', '.....tt.........',
  '......t.........', '......t.........', '.....tt.........', '....ttt.........'
];

function buildAllTextures() {
  const tex = {};
  const bBase = hex2rgb(PAL.barkBase), bHi = hex2rgb(PAL.barkHi), bSh = hex2rgb(PAL.barkShadow), bScar = hex2rgb(PAL.barkScar);
  const aBase = hex2rgb(PAL.barkAncientBase), aFis = hex2rgb(PAL.barkAncientFissure);
  const chBase = hex2rgb(PAL.charBase), chHi = hex2rgb(PAL.charHi), chDark = hex2rgb(PAL.charDark);
  const dHi = hex2rgb(PAL.deadHi), dBase = hex2rgb(PAL.deadBase), dSh = hex2rgb(PAL.deadShadow), dCr = hex2rgb(PAL.deadCrack);
  const sHi = hex2rgb(PAL.silverHi), sBase = hex2rgb(PAL.silverBase), sSh = hex2rgb(PAL.silverShadow), sCr = hex2rgb(PAL.silverCrack);

  // 1. Living Option A · Kalahari Warm Ivory Bark (smooth pale fluted, zero birch stripes)
  tex['shepherds_tree_bark'] = makeImg(16, 16, (x, y) => {
    const flute = Math.sin((x / 16) * Math.PI * 4 + Math.sin(y * 0.45) * 0.65);
    const grain = hash2(x + 101, Math.floor(y / 2) * 7 + 31);
    const fine = hash2(x * 3 + 7, y * 5 + 13);
    let col = flute > 0.35 ? mixRgb(bBase, bHi, 0.55) : (flute < -0.45 ? mixRgb(bBase, bSh, 0.52) : bBase);
    if (grain > 0.80) col = mixRgb(col, bHi, 0.45);
    else if (grain < 0.16) col = mixRgb(col, bSh, 0.48);
    const scar1 = (x === 4 || x === 5) && (y >= 4 && y <= 7) && (x + y !== 12);
    const scar2 = (x === 12) && (y >= 10 && y <= 13);
    const fissure = ((x === 8 && (y >= 1 && y <= 5)) || (x === 1 && (y >= 9 && y <= 13)));
    if (scar1 || scar2) col = mixRgb(col, bScar, 0.58);
    else if (fissure) col = mixRgb(col, bSh, 0.62);
    const j = 0.97 + fine * 0.06;
    return [col[0] * j, col[1] * j, col[2] * j, 255];
  });

  // 2. All-Around Bark Top (continuous pale wood, ZERO dark pith dot!)
  tex['shepherds_tree_bark_top'] = makeImg(16, 16, (x, y) => {
    const wave = Math.sin(x * 0.55 + y * 0.35) * 0.5 + 0.5;
    const n = hash2(x + 211, y + 317);
    let col = mixRgb(bSh, bHi, 0.35 + wave * 0.48);
    if (n > 0.78) col = mixRgb(col, bHi, 0.40);
    else if (n < 0.18) col = mixRgb(col, bScar, 0.32);
    return [col[0], col[1], col[2], 255];
  });

  // 3. Cut Log End (ONLY for player-placed cut `shepherds_tree_log` ends)
  const hwL = hex2rgb(PAL.heartwoodLight), hwM = hex2rgb(PAL.heartwoodMid), hwR = hex2rgb(PAL.heartwoodRing);
  tex['shepherds_tree_log_top'] = makeImg(16, 16, (x, y) => {
    const border = x === 0 || x === 15 || y === 0 || y === 15;
    if (border) {
      const n = hash2(x + 41, y + 83);
      const col = mixRgb(bSh, bHi, 0.45 + n * 0.4);
      return [col[0], col[1], col[2], 255];
    }
    const dist = Math.hypot(x - 7.5, y - 7.5);
    const ring = Math.sin(dist * 2.15);
    let col = ring > 0.35 ? hwR : (ring < -0.2 ? hwL : hwM);
    const j = 0.96 + hash2(x * 5 + 3, y * 7 + 9) * 0.08;
    return [col[0] * j, col[1] * j, col[2] * j, 255];
  });

  // 4. Ancient Fluted Ivory Bark
  tex['shepherds_tree_bark_ancient'] = makeImg(16, 16, (x, y) => {
    const flute = Math.sin((x / 16) * Math.PI * 6 + Math.sin(y * 0.35) * 0.55);
    const fine = hash2(x * 3 + 17, y * 5 + 23);
    let col = flute > 0.3 ? mixRgb(aBase, bHi, 0.48) : (flute < -0.45 ? mixRgb(aBase, aFis, 0.56) : aBase);
    if ((x === 3 || x === 10) && (y % 7 !== 0)) col = mixRgb(col, aFis, 0.62);
    const j = 0.96 + fine * 0.08;
    return [col[0] * j, col[1] * j, col[2] * j, 255];
  });

  // 5. Outer Twig Bark (clean warm cream-ivory)
  tex['shepherds_tree_twig_bark'] = makeImg(16, 16, (x, y) => {
    const n = hash2(x + 313, Math.floor(y / 2) * 5 + 77);
    const col = mixRgb(bSh, bHi, 0.45 + n * 0.45);
    return [col[0], col[1], col[2], 255];
  });

  // 6. Fire-Charred Living Bark
  tex['shepherds_tree_bark_charred'] = makeImg(16, 16, (x, y) => {
    const n = hash2(x * 7 + 13, y * 5 + 29);
    const crack = (x === 4 || x === 11) && (y % 4 !== 0);
    let col = crack ? chDark : mixRgb(chBase, chHi, n);
    if (y > 12 && n > 0.6) col = mixRgb(col, bSh, 0.35);
    return [col[0], col[1], col[2], 255];
  });

  // 7. Showstopper Sun-Bleached Alabaster Ivory Dead Bark (high-contrast against golden grass!)
  tex['shepherds_tree_dead_bark'] = makeImg(16, 16, (x, y) => {
    const twist = Math.round(Math.sin(y * 0.38) * 1.1);
    const tx = (x + twist + 16) % 16;
    const ridge = Math.sin((tx / 16) * Math.PI * 6);
    const fine = hash2(x * 5 + 19, Math.floor(y / 2) * 11 + 7);
    let col = ridge > 0.25 ? mixRgb(dBase, dHi, 0.72) : (ridge < -0.35 ? mixRgb(dBase, dSh, 0.60) : dBase);
    if (fine > 0.76) col = mixRgb(col, dHi, 0.55);
    const crack1 = (tx === 3) && (y >= 1 && y <= 13) && (y !== 8);
    const crack2 = (tx === 11) && (y >= 3 && y <= 14) && (y !== 10);
    const crack3 = (tx === 7) && (y >= 6 && y <= 11);
    if (crack1 || crack2 || crack3) col = mixRgb(dSh, dCr, 0.78);
    else if (tx === 4 && y >= 1 && y <= 13) col = mixRgb(col, dHi, 0.65);
    return [col[0], col[1], col[2], 255];
  });

  // 8. Dead Bark Top (all-around sun-bleached wood, ZERO pith holes!)
  tex['shepherds_tree_dead_bark_top'] = makeImg(16, 16, (x, y) => {
    const wave = Math.sin(x * 0.6 + y * 0.4) * 0.5 + 0.5;
    const n = hash2(x + 601, y + 709);
    let col = mixRgb(dSh, dHi, 0.42 + wave * 0.48);
    if ((x === 5 && y >= 2 && y <= 7) || (x === 11 && y >= 8 && y <= 13)) col = mixRgb(col, dCr, 0.45);
    else if (n > 0.75) col = mixRgb(col, dHi, 0.45);
    return [col[0], col[1], col[2], 255];
  });

  // 9. Secondary Weathered Bone-Silver Deadwood
  tex['shepherds_tree_dead_silver'] = makeImg(16, 16, (x, y) => {
    const twist = Math.round(Math.sin(y * 0.35) * 1.0);
    const tx = (x + twist + 16) % 16;
    const ridge = Math.sin((tx / 16) * Math.PI * 5);
    let col = ridge > 0.25 ? mixRgb(sBase, sHi, 0.62) : (ridge < -0.35 ? mixRgb(sBase, sSh, 0.58) : sBase);
    if ((tx === 4 && y > 1 && y < 14) || (tx === 12 && y > 3 && y < 13)) col = mixRgb(sSh, sCr, 0.72);
    return [col[0], col[1], col[2], 255];
  });

  // 10. Charred Dead Bark
  tex['shepherds_tree_dead_charred'] = makeImg(16, 16, (x, y) => {
    const n = hash2(x * 9 + 11, y * 7 + 3);
    const crack = (x === 3 || x === 11) && (y % 5 !== 0);
    const col = crack ? chDark : mixRgb(chDark, chHi, 0.28 + n * 0.52);
    return [col[0], col[1], col[2], 255];
  });

  // 11-14. Evergreen Deep Olive Foliage (Main, Sunlit Flush, Shade Underside, Scorched) — RGB edge-bled!
  const leafCols = {
    '0': hex2rgb(PAL.leafDeep), '1': hex2rgb(PAL.leafDark),
    '2': hex2rgb(PAL.leafMid),  '3': hex2rgb(PAL.leafLit),
    '4': hex2rgb(PAL.leafFlush),'t': hex2rgb(PAL.twigHint)
  };
  const shadeCols = {
    '0': mixRgb(leafCols['0'], [26, 36, 14], 0.35),
    '1': mixRgb(leafCols['1'], [34, 48, 18], 0.30),
    '2': mixRgb(leafCols['2'], [44, 60, 24], 0.26),
    '3': mixRgb(leafCols['3'], [58, 76, 30], 0.22),
    '4': leafCols['3'], 't': leafCols['t']
  };
  const scorchCols = {
    '0': hex2rgb(PAL.scorchDeep), '1': hex2rgb(PAL.scorchDark),
    '2': hex2rgb(PAL.scorchMid),  '3': hex2rgb(PAL.scorchLit),
    '4': hex2rgb(PAL.scorchLit),  't': hex2rgb(PAL.twigHint)
  };
  function paintLeaves(rows, cmap) {
    return bleedTransparentRgb(16, 16, makeImg(16, 16, (x, y) => {
      const ch = rows[y][x];
      if (ch === '.') return [0, 0, 0, 0];
      const c = cmap[ch] || cmap['2'];
      const j = 0.95 + hash2(x * 7 + 3, y * 11 + 5) * 0.10;
      return [c[0] * j, c[1] * j, c[2] * j, 255];
    }));
  }
  tex['shepherds_tree_leaves'] = paintLeaves(LEAF_ART_MAIN, leafCols);
  tex['shepherds_tree_leaves_flush'] = paintLeaves(LEAF_ART_FLUSH, leafCols);
  tex['shepherds_tree_leaves_shade'] = paintLeaves(LEAF_ART_MAIN, shadeCols);
  tex['shepherds_tree_leaves_scorched'] = paintLeaves(LEAF_ART_MAIN, scorchCols);

  // 15. Seedling sprite (slender ivory whip + evergreen tuft, RGB edge-bled)
  tex['shepherds_tree_seedling'] = bleedTransparentRgb(16, 16, makeImg(16, 16, (x, y) => {
    const ch = SAPLING_ART[y][x];
    if (ch === '.') return [0, 0, 0, 0];
    if (ch === 't') {
      const col = x % 2 === 0 ? bBase : bHi;
      return [col[0], col[1], col[2], 255];
    }
    const c = leafCols[ch] || leafCols['2'];
    const j = 0.96 + hash2(x * 5 + 1, y * 7 + 2) * 0.08;
    return [c[0] * j, c[1] * j, c[2] * j, 255];
  }));

  // 16. Pale Warm Ivory Savanna Planks
  const pHi = hex2rgb(PAL.plankHi), pBase = hex2rgb(PAL.plankBase), pSh = hex2rgb(PAL.plankShadow), pGr = hex2rgb(PAL.plankGroove);
  tex['shepherds_tree_planks'] = makeImg(16, 16, (x, y) => {
    const seamY = (y === 0 || y === 4 || y === 8 || y === 12);
    const boardIdx = Math.floor(y / 4);
    const jointX = [5, 12, 2, 9][boardIdx];
    const seamX = (x === jointX);
    if (seamY || seamX) return [pGr[0], pGr[1], pGr[2], 255];
    const hiEdge = (y === 1 || y === 5 || y === 9 || y === 13);
    const grain = hash2(Math.floor(x / 2) * 7 + boardIdx * 19, y * 3 + 5);
    let col = hiEdge ? mixRgb(pBase, pHi, 0.55) : mixRgb(pSh, pBase, 0.35 + grain * 0.65);
    return [col[0], col[1], col[2], 255];
  });

  return tex;
}

// =============================================================================
// 2. BLOCK MODELS, BLOCKSTATES, ITEM MODELS & CANONICAL TREE SPECS JSON
// =============================================================================
function makeRootStepModel(step, texSide, texTop) {
  // 1:1 world-locked root buttress steps (step 1 = 4px high, step 2 = 8px high, step 3 = 12px high)
  const h = step * 4;
  return {
    parent: 'minecraft:block/block',
    textures: { side: texSide, top: texTop, particle: texSide },
    elements: [
      {
        from: [0, 0, 0],
        to: [16, h, 16],
        faces: {
          up:    { texture: '#top',  uv: [0, 0, 16, 16] },
          down:  { texture: '#top',  uv: [0, 0, 16, 16], cullface: 'down' },
          north: { texture: '#side', uv: [0, 16 - h, 16, 16], cullface: 'north' },
          south: { texture: '#side', uv: [0, 16 - h, 16, 16], cullface: 'south' },
          east:  { texture: '#side', uv: [0, 16 - h, 16, 16], cullface: 'east' },
          west:  { texture: '#side', uv: [0, 16 - h, 16, 16], cullface: 'west' }
        }
      }
    ]
  };
}

function makeFallenBranchModel(variant) {
  // Sun-bleached ivory fallen branch segments with 1:1 world-locked UVs (zero pith holes!)
  const texSide = `${NS}:block/shepherds_tree_dead_bark`;
  const texTop = `${NS}:block/shepherds_tree_dead_bark_top`;
  const box = (x0, y0, z0, x1, y1, z1, rot) => {
    const el = {
      from: [x0, y0, z0], to: [x1, y1, z1],
      faces: {
        up:    { texture: '#top',  uv: [clamp(x0, 0, 16), clamp(z0, 0, 16), clamp(x1, 0, 16), clamp(z1, 0, 16)] },
        down:  { texture: '#top',  uv: [clamp(x0, 0, 16), clamp(z0, 0, 16), clamp(x1, 0, 16), clamp(z1, 0, 16)] },
        north: { texture: '#side', uv: [clamp(x0, 0, 16), clamp(16 - y1, 0, 16), clamp(x1, 0, 16), clamp(16 - y0, 0, 16)] },
        south: { texture: '#side', uv: [clamp(x0, 0, 16), clamp(16 - y1, 0, 16), clamp(x1, 0, 16), clamp(16 - y0, 0, 16)] },
        east:  { texture: '#side', uv: [clamp(z0, 0, 16), clamp(16 - y1, 0, 16), clamp(z1, 0, 16), clamp(16 - y0, 0, 16)] },
        west:  { texture: '#side', uv: [clamp(z0, 0, 16), clamp(16 - y1, 0, 16), clamp(z1, 0, 16), clamp(16 - y0, 0, 16)] }
      }
    };
    if (rot) el.rotation = rot;
    return el;
  };
  const elements = variant === 0
    ? [
        box(1, 0, 6, 11, 4, 10),
        box(9, 0, 7, 15, 3, 10, { origin: [9, 1.5, 8.5], axis: 'y', angle: 22.5 }),
        box(5, 1, 9, 10, 4, 12, { origin: [5, 2, 9], axis: 'y', angle: -22.5 })
      ]
    : [
        box(2, 0, 4, 14, 3, 7, { origin: [8, 1.5, 5.5], axis: 'y', angle: -22.5 }),
        box(7, 0, 7, 13, 3, 10, { origin: [7, 1.5, 8], axis: 'y', angle: 22.5 }),
        box(3, 2, 5, 6, 6, 8)
      ];
  return {
    parent: 'minecraft:block/block',
    textures: { side: texSide, top: texTop, particle: texSide },
    elements
  };
}

function buildAllModelsAndStates() {
  const blockModels = {};
  const itemModels = {};
  const blockstates = {};

  // 1. Cut Log (player-placed log with subtle cream-ochre end grain)
  blockModels['shepherds_tree_log'] = {
    parent: 'minecraft:block/cube_column',
    textures: { end: `${NS}:block/shepherds_tree_log_top`, side: `${NS}:block/shepherds_tree_bark` }
  };
  blockModels['shepherds_tree_log_horizontal'] = {
    parent: 'minecraft:block/cube_column_horizontal',
    textures: { end: `${NS}:block/shepherds_tree_log_top`, side: `${NS}:block/shepherds_tree_bark` }
  };
  blockstates['shepherds_tree_log'] = {
    variants: {
      'axis=y': { model: `${NS}:block/shepherds_tree_log` },
      'axis=z': { model: `${NS}:block/shepherds_tree_log_horizontal`, x: 90 },
      'axis=x': { model: `${NS}:block/shepherds_tree_log_horizontal`, x: 90, y: 90 }
    }
  };
  itemModels['shepherds_tree_log'] = { parent: `${NS}:block/shepherds_tree_log` };

  // 2. All-Around Living Ivory Bark Wood (used on all living trunks & solid branches — ZERO pith holes!)
  blockModels['shepherds_tree_wood'] = {
    parent: 'minecraft:block/cube_column',
    textures: { end: `${NS}:block/shepherds_tree_bark_top`, side: `${NS}:block/shepherds_tree_bark` }
  };
  blockModels['shepherds_tree_wood_ancient'] = {
    parent: 'minecraft:block/cube_column',
    textures: { end: `${NS}:block/shepherds_tree_bark_top`, side: `${NS}:block/shepherds_tree_bark_ancient` }
  };
  blockstates['shepherds_tree_wood'] = {
    variants: {
      'ancient=false': { model: `${NS}:block/shepherds_tree_wood` },
      'ancient=true':  { model: `${NS}:block/shepherds_tree_wood_ancient` }
    }
  };
  itemModels['shepherds_tree_wood'] = { parent: `${NS}:block/shepherds_tree_wood` };

  // 3. All-Around Sun-Bleached Alabaster Ivory Dead Wood (Showstopper Dead Snags & Fallen Logs — ZERO pith holes!)
  blockModels['shepherds_tree_dead_wood'] = {
    parent: 'minecraft:block/cube_column',
    textures: { end: `${NS}:block/shepherds_tree_dead_bark_top`, side: `${NS}:block/shepherds_tree_dead_bark` }
  };
  blockModels['shepherds_tree_dead_wood_silver'] = {
    parent: 'minecraft:block/cube_column',
    textures: { end: `${NS}:block/shepherds_tree_dead_bark_top`, side: `${NS}:block/shepherds_tree_dead_silver` }
  };
  blockstates['shepherds_tree_dead_wood'] = {
    variants: {
      '': [
        { model: `${NS}:block/shepherds_tree_dead_wood`, weight: 4 },
        { model: `${NS}:block/shepherds_tree_dead_wood_silver`, weight: 1 }
      ]
    }
  };
  itemModels['shepherds_tree_dead_wood'] = { parent: `${NS}:block/shepherds_tree_dead_wood` };

  // 4. Sculpted 6-Connected Limb Block (compatible with Claude's `antcolonies:acacia_limb` custom loader!)
  blockModels['shepherds_tree_limb'] = {
    loader: `${NS}:acacia_limb`,
    textures: {
      particle: `${NS}:block/shepherds_tree_bark`,
      tile_0: `${NS}:block/shepherds_tree_bark`,
      tile_1: `${NS}:block/shepherds_tree_bark_top`,
      tile_2: `${NS}:block/shepherds_tree_twig_bark`,
      tile_3: `${NS}:block/shepherds_tree_bark_ancient`,
      tile_4: `${NS}:block/shepherds_tree_bark_ancient`,
      tile_10: `${NS}:block/shepherds_tree_dead_bark`,
      tile_11: `${NS}:block/shepherds_tree_dead_silver`,
      leaf_top: `${NS}:block/shepherds_tree_leaves_flush`,
      leaf_mid: `${NS}:block/shepherds_tree_leaves`,
      leaf_shade: `${NS}:block/shepherds_tree_leaves_shade`,
      leaf_rim: `${NS}:block/shepherds_tree_leaves`,
      leaf_dry: `${NS}:block/shepherds_tree_leaves_scorched`,
      leaf_dry_rim: `${NS}:block/shepherds_tree_leaves_scorched`,
      charred: `${NS}:block/shepherds_tree_bark_charred`,
      dead_charred: `${NS}:block/shepherds_tree_dead_charred`
    }
  };
  // Standard MC legal inventory item model for the limb block
  blockModels['shepherds_tree_limb_item'] = {
    parent: 'minecraft:block/block',
    textures: { side: `${NS}:block/shepherds_tree_bark`, top: `${NS}:block/shepherds_tree_bark_top`, particle: `${NS}:block/shepherds_tree_bark` },
    elements: [
      {
        from: [4, 0, 4], to: [12, 16, 12],
        faces: {
          up:    { texture: '#top',  uv: [4, 4, 12, 12] },
          down:  { texture: '#top',  uv: [4, 4, 12, 12] },
          north: { texture: '#side', uv: [4, 0, 12, 16] },
          south: { texture: '#side', uv: [4, 0, 12, 16] },
          east:  { texture: '#side', uv: [4, 0, 12, 16] },
          west:  { texture: '#side', uv: [4, 0, 12, 16] }
        }
      }
    ]
  };
  const limbVariants = {};
  for (const leaf of ['none', 'top', 'mid', 'shade', 'rim']) {
    for (const charred of ['false', 'true']) {
      for (const scorched of ['false', 'true']) {
        limbVariants[`charred=${charred},leaf=${leaf},scorched=${scorched}`] = { model: `${NS}:block/shepherds_tree_limb` };
      }
    }
  }
  blockstates['shepherds_tree_limb'] = { variants: limbVariants };
  itemModels['shepherds_tree_limb'] = { parent: `${NS}:block/shepherds_tree_limb_item` };

  // 5. Flared Root Buttresses (step=1..3 x dead x charred — Acacia V2 parity)
  const rootVariants = {};
  for (const step of [1, 2, 3]) {
    blockModels[`shepherds_tree_root_step_${step}`] = makeRootStepModel(step, `${NS}:block/shepherds_tree_bark`, `${NS}:block/shepherds_tree_bark_top`);
    blockModels[`shepherds_tree_root_step_${step}_charred`] = makeRootStepModel(step, `${NS}:block/shepherds_tree_bark_charred`, `${NS}:block/shepherds_tree_bark_charred`);
    blockModels[`shepherds_tree_root_step_${step}_dead`] = makeRootStepModel(step, `${NS}:block/shepherds_tree_dead_bark`, `${NS}:block/shepherds_tree_dead_bark_top`);
    blockModels[`shepherds_tree_root_step_${step}_dead_charred`] = makeRootStepModel(step, `${NS}:block/shepherds_tree_dead_charred`, `${NS}:block/shepherds_tree_dead_charred`);
    rootVariants[`charred=false,dead=false,step=${step}`] = { model: `${NS}:block/shepherds_tree_root_step_${step}` };
    rootVariants[`charred=true,dead=false,step=${step}`]  = { model: `${NS}:block/shepherds_tree_root_step_${step}_charred` };
    rootVariants[`charred=false,dead=true,step=${step}`]  = { model: `${NS}:block/shepherds_tree_root_step_${step}_dead` };
    rootVariants[`charred=true,dead=true,step=${step}`]   = { model: `${NS}:block/shepherds_tree_root_step_${step}_dead_charred` };
  }
  blockstates['shepherds_tree_root'] = { variants: rootVariants };
  itemModels['shepherds_tree_root'] = { parent: `${NS}:block/shepherds_tree_root_step_2` };

  // 6. Evergreen Deep Olive Canopy Leaves (standard, sunlit flush crown tip, shaded underside, scorched)
  blockModels['shepherds_tree_leaves'] = {
    parent: 'minecraft:block/leaves',
    render_type: 'minecraft:cutout_mipped',
    textures: { all: `${NS}:block/shepherds_tree_leaves` }
  };
  blockModels['shepherds_tree_leaves_flush'] = {
    parent: 'minecraft:block/leaves',
    render_type: 'minecraft:cutout_mipped',
    textures: { all: `${NS}:block/shepherds_tree_leaves_flush` }
  };
  blockModels['shepherds_tree_leaves_shade'] = {
    parent: 'minecraft:block/leaves',
    render_type: 'minecraft:cutout_mipped',
    textures: { all: `${NS}:block/shepherds_tree_leaves_shade` }
  };
  blockModels['shepherds_tree_leaves_scorched'] = {
    parent: 'minecraft:block/leaves',
    render_type: 'minecraft:cutout_mipped',
    textures: { all: `${NS}:block/shepherds_tree_leaves_scorched` }
  };
  blockstates['shepherds_tree_leaves'] = {
    variants: {
      'variant=normal':   { model: `${NS}:block/shepherds_tree_leaves` },
      'variant=flush':    { model: `${NS}:block/shepherds_tree_leaves_flush` },
      'variant=shade':    { model: `${NS}:block/shepherds_tree_leaves_shade` },
      'variant=scorched': { model: `${NS}:block/shepherds_tree_leaves_scorched` }
    }
  };
  itemModels['shepherds_tree_leaves'] = { parent: `${NS}:block/shepherds_tree_leaves` };

  // 7. Seedling (Sapling)
  blockModels['shepherds_tree_seedling'] = {
    parent: 'minecraft:block/cross',
    render_type: 'minecraft:cutout_mipped',
    textures: { cross: `${NS}:block/shepherds_tree_seedling` }
  };
  blockstates['shepherds_tree_seedling'] = {
    variants: { '': { model: `${NS}:block/shepherds_tree_seedling` } }
  };
  itemModels['shepherds_tree_seedling'] = {
    parent: 'minecraft:item/generated',
    textures: { layer0: `${NS}:block/shepherds_tree_seedling` }
  };

  // 8. Planks
  blockModels['shepherds_tree_planks'] = {
    parent: 'minecraft:block/cube_all',
    textures: { all: `${NS}:block/shepherds_tree_planks` }
  };
  blockstates['shepherds_tree_planks'] = {
    variants: { '': { model: `${NS}:block/shepherds_tree_planks` } }
  };
  itemModels['shepherds_tree_planks'] = { parent: `${NS}:block/shepherds_tree_planks` };

  // 9. Sun-Bleached Fallen Ivory Branch Debris (scattered around Dead Snag bases in Golden Grass!)
  blockModels['shepherds_tree_fallen_branch_0'] = makeFallenBranchModel(0);
  blockModels['shepherds_tree_fallen_branch_1'] = makeFallenBranchModel(1);
  blockstates['shepherds_tree_fallen_branch'] = {
    variants: {
      '': [
        { model: `${NS}:block/shepherds_tree_fallen_branch_0`, y: 0 },
        { model: `${NS}:block/shepherds_tree_fallen_branch_0`, y: 90 },
        { model: `${NS}:block/shepherds_tree_fallen_branch_0`, y: 180 },
        { model: `${NS}:block/shepherds_tree_fallen_branch_0`, y: 270 },
        { model: `${NS}:block/shepherds_tree_fallen_branch_1`, y: 0 },
        { model: `${NS}:block/shepherds_tree_fallen_branch_1`, y: 90 },
        { model: `${NS}:block/shepherds_tree_fallen_branch_1`, y: 180 },
        { model: `${NS}:block/shepherds_tree_fallen_branch_1`, y: 270 }
      ]
    }
  };
  itemModels['shepherds_tree_fallen_branch'] = { parent: `${NS}:block/shepherds_tree_fallen_branch_0` };

  return { blockModels, itemModels, blockstates };
}

function buildCanonicalTreeSpec() {
  return {
    species: 'shepherds_tree',
    scientific_name: 'Boscia albitrunca',
    approved_date: '2026-12-13',
    revision: 'v3_unified_16px_8px_planar_y_arches',
    palette: 'Option A: Kalahari Warm Ivory + Deep Evergreen Olive (Sun-Bleached Alabaster Dead Snag)',
    biome_primary: 'antcolonies:dry_savanna',
    rules: {
      all_around_bark: true,
      no_limb_pith_holes: true,
      world_locked_1to1_uvs: true,
      trunk_and_limb_grid: 'unified_16px_plus_8px',
      branch_architecture: 'sculpted_planar_y_arches',
      no_4px_micro_stairs: true,
      no_3axis_diagonal_blobs: true,
      monotonic_trunk_lean: true,
      acacia_limb_loader_mapping: 'emit_2x2x2_quarter_cubes_per_8px_half_block',
      min_walkable_shade_headroom_blocks: 3.0,
      drip_line_ground_block: 'antcolonies:ochre_earth',
      dead_snag_contrast_finish: 'sun_bleached_alabaster_ivory'
    },
    stages: {
      sapling: { height_blocks: [1.5, 2.2], crown_width_blocks: [0.8, 1.0], block: 'antcolonies:shepherds_tree_seedling' },
      young:   { height_blocks: [5.5, 6.5], crown_width_blocks: [4.5, 5.5], fork_y: 2.75 },
      mature_form_a: {
        name: 'Broad Kalahari Fork',
        weight: 0.60,
        height_blocks: [9.5, 10.5],
        crown_width_blocks: [10.5, 12.0],
        fork_y: [3.5, 4.0],
        browse_line_clearance_y: [3.2, 3.8],
        primary_limbs: 4,
        trunk_columns_half_grid: [
          { hx0: 0, hz0: 0, hy_from: 0, hy_to: 3, width_half: 2, note: 'solid 1x1 base y=0..2.0b' },
          { hx0: 1, hz0: 0, hy_from: 4, hy_to: 6, width_half: 2, note: 'monotonic +0.5b lean y=2.0..3.5b (zero S-kink)' }
        ],
        planar_y_forks_half_grid: {
          collar_origin: [1, 6, 0],
          primary: [
            { plane: 'xy', pts: [[1, 7, 0], [-1, 10, 0], [-4, 12, 0]] },
            { plane: 'xy', pts: [[2, 7, 1], [5, 10, 1], [7, 12, 1]] },
            { plane: 'zy', pts: [[2, 7, 0], [2, 11, -1], [2, 14, -2]] },
            { plane: 'zy', pts: [[1, 7, 1], [1, 10, 3], [1, 12, 5]] }
          ],
          secondary: [
            { plane: 'zy', pts: [[-2, 11, 0], [-4, 13, -2]] },
            { plane: 'zy', pts: [[-3, 12, 0], [-5, 14, 2]] },
            { plane: 'zy', pts: [[5, 10, 1], [6, 13, 3]] },
            { plane: 'zy', pts: [[5, 11, 1], [7, 13, -1]] },
            { plane: 'xy', pts: [[2, 12, -1], [0, 15, -1]] },
            { plane: 'xy', pts: [[1, 11, 4], [-1, 13, 5]] }
          ]
        },
        canopy_lobes: [
          { offset: [0.9, 7.8, 0.2], radii: [3.8, 2.45, 3.5] },
          { offset: [-1.9, 6.7, -0.4], radii: [2.8, 1.85, 2.6] },
          { offset: [3.4, 6.9, 1.1], radii: [2.8, 1.85, 2.6] },
          { offset: [0.3, 6.6, 2.6], radii: [2.4, 1.65, 2.2] }
        ]
      },
      mature_form_b: {
        name: 'Wind-Swept Shepherd',
        weight: 0.40,
        height_blocks: [9.2, 10.2],
        crown_width_blocks: [10.0, 11.5],
        fork_y: [3.5, 4.0],
        browse_line_clearance_y: [3.2, 3.8],
        primary_limbs: 3,
        trunk_columns_half_grid: [
          { hx0: 0, hz0: 0, hy_from: 0, hy_to: 2, width_half: 2, note: 'solid 1x1 base y=0..1.5b' },
          { hx0: 1, hz0: 0, hy_from: 3, hy_to: 4, width_half: 2, note: 'monotonic +0.5b step y=1.5..2.5b' },
          { hx0: 2, hz0: 0, hy_from: 5, hy_to: 6, width_half: 2, note: 'monotonic +1.0b sweep y=2.5..3.5b' }
        ],
        planar_y_forks_half_grid: {
          collar_origin: [2, 6, 0],
          primary: [
            { plane: 'xy', pts: [[3, 7, 0], [5, 10, 0], [7, 13, 0]] },
            { plane: 'xy', pts: [[3, 7, 1], [6, 9, 1], [9, 11, 1]] },
            { plane: 'xy', pts: [[2, 7, 0], [0, 10, 0], [-2, 12, 0]] }
          ],
          secondary: [
            { plane: 'zy', pts: [[5, 11, 0], [6, 14, -3]] },
            { plane: 'zy', pts: [[6, 9, 1], [8, 11, 3]] },
            { plane: 'xy', pts: [[7, 10, 1], [10, 12, 0]] },
            { plane: 'zy', pts: [[0, 10, 0], [-1, 12, 2]] }
          ]
        },
        canopy_lobes: [
          { offset: [2.5, 7.6, 0.2], radii: [3.6, 2.30, 3.1] },
          { offset: [4.5, 6.6, 1.0], radii: [2.7, 1.75, 2.4] },
          { offset: [-0.4, 6.6, 0.2], radii: [2.3, 1.65, 2.2] }
        ]
      },
      ancient: {
        name: 'Ancient Matriarch',
        height_blocks: [11.2, 12.2],
        crown_width_blocks: [12.5, 14.0],
        trunk_base_width: 1.5,
        trunk_taper_grid: '8px_buttressed_base_to_1x1_collar',
        flared_roots: 4,
        primary_limbs: 5,
        canopy_lobes: 5
      },
      dead_snag: {
        name: 'Sun-Bleached Alabaster Dead Snag',
        height_blocks: [9.5, 10.5],
        crown_antler_span_blocks: [8.0, 9.5],
        uses_same_planar_y_arch_forms: ['mature_form_a', 'mature_form_b', 'ancient'],
        deadwood_modifiers: {
          snapped_outer_secondary_tips: true,
          lightning_split_crown_spire_half_blocks_above_leader: [3, 4],
          all_around_alabaster_bark: true
        },
        blocks: ['antcolonies:shepherds_tree_dead_wood', 'antcolonies:shepherds_tree_limb', 'antcolonies:shepherds_tree_root'],
        ground_scatter: { block: 'antcolonies:shepherds_tree_fallen_branch', count: [2, 4], radius_blocks: [1.5, 3.8] }
      },
      fallen_log: {
        name: 'Fallen Sun-Bleached Ivory Log',
        length_blocks: [5.5, 7.5],
        solid_6_connected: true
      }
    }
  };
}

// =============================================================================
// 3. WRITE & VERIFY ENGINE
// =============================================================================
function ensureDir(p) { fs.mkdirSync(p, { recursive: true }); }

function writeAll() {
  const texDir = path.join(ASSETS, 'textures', 'block');
  const bmDir = path.join(ASSETS, 'models', 'block');
  const imDir = path.join(ASSETS, 'models', 'item');
  const bsDir = path.join(ASSETS, 'blockstates');
  const treeDir = path.join(ASSETS, 'trees');
  [texDir, bmDir, imDir, bsDir, treeDir].forEach(ensureDir);

  const textures = buildAllTextures();
  let pngCount = 0;
  for (const [name, rgba] of Object.entries(textures)) {
    fs.writeFileSync(path.join(texDir, `${name}.png`), encodePng(16, 16, rgba));
    pngCount++;
  }

  const { blockModels, itemModels, blockstates } = buildAllModelsAndStates();
  let jsonCount = 0;
  for (const [name, obj] of Object.entries(blockModels)) {
    fs.writeFileSync(path.join(bmDir, `${name}.json`), JSON.stringify(obj, null, 2) + '\n');
    jsonCount++;
  }
  for (const [name, obj] of Object.entries(itemModels)) {
    fs.writeFileSync(path.join(imDir, `${name}.json`), JSON.stringify(obj, null, 2) + '\n');
    jsonCount++;
  }
  for (const [name, obj] of Object.entries(blockstates)) {
    fs.writeFileSync(path.join(bsDir, `${name}.json`), JSON.stringify(obj, null, 2) + '\n');
    jsonCount++;
  }

  fs.writeFileSync(path.join(treeDir, 'shepherds_tree_specs.json'), JSON.stringify(buildCanonicalTreeSpec(), null, 2) + '\n');
  jsonCount++;

  console.log(`EXPORTED Shepherd's Tree: ${pngCount} PNGs, ${jsonCount} JSONs -> ${ASSETS}`);
}

function verifyAll() {
  const errors = [];
  const LEGAL_ANGLES = new Set([-45, -22.5, 0, 22.5, 45]);
  const texDir = path.join(ASSETS, 'textures', 'block');
  const bmDir = path.join(ASSETS, 'models', 'block');
  const imDir = path.join(ASSETS, 'models', 'item');
  const bsDir = path.join(ASSETS, 'blockstates');

  const expectedTex = Object.keys(buildAllTextures());
  const { blockModels, itemModels, blockstates } = buildAllModelsAndStates();

  // 1. Verify PNGs
  let pngChecked = 0;
  for (const name of expectedTex) {
    const p = path.join(texDir, `${name}.png`);
    if (!fs.existsSync(p)) { errors.push(`Missing PNG: ${p}`); continue; }
    const { w, h, rgba } = decodePng(fs.readFileSync(p));
    if (w !== 16 || h !== 16) errors.push(`Bad PNG size ${name}: ${w}x${h}`);
    if (!name.includes('leaves') && !name.includes('seedling')) {
      for (let i = 3; i < rgba.length; i += 4) {
        if (rgba[i] !== 255) { errors.push(`Non-opaque pixel in solid bark/plank texture ${name}`); break; }
      }
    }
    pngChecked++;
  }

  // 2. Verify Block Models (MC 1.21.1 bounds, angles, UV bounds, texture refs)
  let modelChecked = 0, elemChecked = 0;
  for (const name of Object.keys(blockModels)) {
    const p = path.join(bmDir, `${name}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing block model: ${p}`); continue; }
    const m = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (m.textures) {
      for (const [k, v] of Object.entries(m.textures)) {
        if (typeof v === 'string' && v.startsWith(`${NS}:block/`)) {
          const tName = v.slice(`${NS}:block/`.length);
          const tp = path.join(texDir, `${tName}.png`);
          if (!fs.existsSync(tp)) errors.push(`Broken texture ref in ${name}.${k}: ${v}`);
        }
      }
    }
    if (Array.isArray(m.elements)) {
      for (const el of m.elements) {
        elemChecked++;
        for (let i = 0; i < 3; i++) {
          if (el.from[i] < -16 || el.to[i] > 32) errors.push(`Out-of-bounds element in ${name}: ${JSON.stringify(el.from)}..${JSON.stringify(el.to)}`);
        }
        if (el.rotation && !LEGAL_ANGLES.has(el.rotation.angle)) {
          errors.push(`Illegal MC rotation angle in ${name}: ${el.rotation.angle}`);
        }
        if (el.faces) {
          for (const [f, fd] of Object.entries(el.faces)) {
            if (fd.uv) {
              for (const c of fd.uv) {
                if (c < 0 || c > 16) errors.push(`Out-of-range UV in ${name}.${f}: ${JSON.stringify(fd.uv)}`);
              }
            }
          }
        }
      }
    }
    modelChecked++;
  }

  // 3. Verify Item Models
  let itemChecked = 0;
  for (const name of Object.keys(itemModels)) {
    const p = path.join(imDir, `${name}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing item model: ${p}`); continue; }
    const m = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (m.parent && m.parent.startsWith(`${NS}:block/`)) {
      const target = m.parent.slice(`${NS}:block/`.length);
      if (!fs.existsSync(path.join(bmDir, `${target}.json`))) errors.push(`Broken item parent in ${name}: ${m.parent}`);
    }
    itemChecked++;
  }

  // 4. Verify Blockstates
  let bsChecked = 0;
  for (const name of Object.keys(blockstates)) {
    const p = path.join(bsDir, `${name}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing blockstate: ${p}`); continue; }
    const bs = JSON.parse(fs.readFileSync(p, 'utf8'));
    const checkRef = (entry) => {
      if (Array.isArray(entry)) entry.forEach(checkRef);
      else if (entry && entry.model && entry.model.startsWith(`${NS}:block/`)) {
        const target = entry.model.slice(`${NS}:block/`.length);
        if (!fs.existsSync(path.join(bmDir, `${target}.json`))) errors.push(`Broken blockstate ref in ${name}: ${entry.model}`);
      }
    };
    Object.values(bs.variants || {}).forEach(checkRef);
    bsChecked++;
  }

  // 5. Verify Canonical Spec JSON
  const specPath = path.join(ASSETS, 'trees', 'shepherds_tree_specs.json');
  if (!fs.existsSync(specPath)) errors.push(`Missing canonical spec: ${specPath}`);
  else {
    const spec = JSON.parse(fs.readFileSync(specPath, 'utf8'));
    if (spec.rules?.trunk_and_limb_grid !== 'unified_16px_plus_8px') {
      errors.push(`Unexpected trunk_and_limb_grid in canonical spec: ${spec.rules?.trunk_and_limb_grid}`);
    }
    if (spec.rules?.branch_architecture !== 'sculpted_planar_y_arches') {
      errors.push(`Unexpected branch_architecture in canonical spec: ${spec.rules?.branch_architecture}`);
    }
    if (!spec.stages?.mature_form_a?.planar_y_forks_half_grid?.primary?.length) {
      errors.push('Missing planar_y_forks_half_grid on mature_form_a');
    }
    if (!spec.stages?.mature_form_b?.planar_y_forks_half_grid?.primary?.length) {
      errors.push('Missing planar_y_forks_half_grid on mature_form_b');
    }
  }

  if (errors.length > 0) {
    console.error(`VERIFY FAIL: ${errors.length} errors:\n - ` + errors.join('\n - '));
    process.exit(1);
  }
  console.log(`VERIFY PASS: 0 errors (${pngChecked} PNGs, ${modelChecked} block models [${elemChecked} elements], ${itemChecked} item models, ${bsChecked} blockstates + canonical specs)`);
}

const cmd = process.argv[2] || 'game';
if (cmd === 'game') { writeAll(); verifyAll(); }
else if (cmd === 'verify') { verifyAll(); }
else { console.error('Usage: node tools/shepherds_tree_export.js [game|verify]'); process.exit(1); }
