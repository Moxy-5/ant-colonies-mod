/**
 * Savanna Acacias (2026-12-01 Approved Zero-Lag Termite-Safe Remake) — Texture & Blueprint Exporter
 * Run from neon-studio root:  node tools/acacia_art_export.js
 *
 * Architecture:
 *  - Solid 1-block trunk, roots, hollows & fallen logs (100% termite/HeartRot/TreeFall safe, 0 BlockEntities).
 *  - 4 px (1/4-block) Stepped Chiseled Taper limbs ONLY (~15-18px muscular base -> 12 -> 8 -> 4px tips),
 *    greedy-merged per 1x1x1 block with 1:1 pixel-locked bark UVs, hard-clipped strictly inside the canopy
 *    underside so ZERO branches poke through leaves (~4,500-5,600 total faces/tree, ~80% lighter than old V1/V3!).
 *  - 2 clean single-trunk forms per species (clunky multi-trunk Umbrella B & Form C dropped):
 *      * Umbrella Thorn (Vachellia tortilis): Form A Classic Serengeti Flat-Top (~70%), Form B Tall High-Fork (~30%).
 *      * Camel Thorn (Vachellia erioloba):    Form A Kalahari Broad Monarch (~65%), Form B Dry-Riverbed Cathedral (~35%).
 *  - All 9 life stages (Seedling -> rethought bushy V-forked Sapling -> Young -> Mature -> Grown -> Ancient -> Snag -> Shed -> Fallen).
 *  - Locked Living Bark Rule: Seedling..Grown use ONLY living bark (NO ancient grey); Ancient adds grey patches + 1 dead bough.
 *
 * Exports:
 *  1) 27 crisp 16x16 pixel-art PNG textures into savanna/src/main/resources/assets/antcolonies/textures/block/
 *  2) Deterministic 2-species x 2-form x 3-seed blueprints (with Main-Trunk Goblet Cradle eyrie_goblet!)
 *     into savanna/src/test/resources/acacia_shapes_viewer.json.gz
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const TEX_DIR = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies', 'textures', 'block');
const SNAP_PATH = path.join(ROOT, 'savanna', 'src', 'test', 'resources', 'acacia_shapes_viewer.json.gz');

// ==================== MINIMAL ZERO-DEPENDENCY PNG WRITER ====================
const CRC_TABLE = (() => {
  const t = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
    t[n] = c >>> 0;
  }
  return t;
})();
function crc32(buf) {
  let c = 0xFFFFFFFF;
  for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xFF] ^ (c >>> 8);
  return (c ^ 0xFFFFFFFF) >>> 0;
}
function pngChunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length, 0);
  const tBuf = Buffer.from(type, 'ascii');
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(Buffer.concat([tBuf, data])), 0);
  return Buffer.concat([len, tBuf, data, crc]);
}
function writePngRGBA(filePath, w, h, rgba) {
  const raw = Buffer.alloc(h * (1 + w * 4));
  for (let y = 0; y < h; y++) {
    raw[y * (1 + w * 4)] = 0;
    rgba.copy(raw, y * (1 + w * 4) + 1, y * w * 4, (y + 1) * w * 4);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4);
  ihdr[8] = 8; ihdr[9] = 6; ihdr[10] = 0; ihdr[11] = 0; ihdr[12] = 0;
  const sig = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]);
  const out = Buffer.concat([sig, pngChunk('IHDR', ihdr), pngChunk('IDAT', zlib.deflateSync(raw, { level: 9 })), pngChunk('IEND', Buffer.alloc(0))]);
  fs.mkdirSync(path.dirname(filePath), { recursive: true });
  fs.writeFileSync(filePath, out);
}

// ==================== DETERMINISTIC MATH & NOISE ====================
function mulberry32(seed) {
  let a = seed >>> 0;
  return function () {
    a |= 0; a = (a + 0x6D2B79F5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function hash3(x, y, z, s) {
  let h = Math.imul(x | 0, 374761393) ^ Math.imul(y | 0, 668265263) ^ Math.imul(z | 0, 2147483647) ^ Math.imul(s | 0, 1274126177);
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
}
const clamp = (v, lo, hi) => (v < lo ? lo : v > hi ? hi : v);
const lerp = (a, b, t) => a + (b - a) * t;
const sm = (t) => t * t * (3 - 2 * t);
function vnoise3(x, y, z, s) {
  const xi = Math.floor(x), yi = Math.floor(y), zi = Math.floor(z);
  const fx = sm(x - xi), fy = sm(y - yi), fz = sm(z - zi);
  let v = 0;
  for (let i = 0; i < 8; i++) {
    const dx = i & 1, dy = (i >> 1) & 1, dz = (i >> 2) & 1;
    v += hash3(xi + dx, yi + dy, zi + dz, s) * (dx ? fx : 1 - fx) * (dy ? fy : 1 - fy) * (dz ? fz : 1 - fz);
  }
  return v;
}
const shade = (c, f) => [c[0] * f, c[1] * f, c[2] * f];
const mixc = (a, b, t) => [lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t)];
const round2 = (v) => Math.round(v * 100) / 100;
const roundPt = (p) => [round2(p[0]), round2(p[1]), round2(p[2])];
function bez3(p0, p1, p2, p3, t) {
  const u = 1 - t;
  const w0 = u * u * u, w1 = 3 * u * u * t, w2 = 3 * u * t * t, w3 = t * t * t;
  return [
    w0 * p0[0] + w1 * p1[0] + w2 * p2[0] + w3 * p3[0],
    w0 * p0[1] + w1 * p1[1] + w2 * p2[1] + w3 * p3[1],
    w0 * p0[2] + w1 * p1[2] + w2 * p2[2] + w3 * p3[2]
  ];
}

// ==================== 1. EXPORT 16x16 PIXEL-ART TEXTURES ====================
let exportedCount = 0;
function makeTileCanvas() {
  const buf = Buffer.alloc(16 * 16 * 4);
  return {
    buf,
    set(x, y, r, g, b, a = 255) {
      if (x < 0 || x >= 16 || y < 0 || y >= 16) return;
      const i = (y * 16 + x) * 4;
      buf[i] = clamp(Math.round(r), 0, 255);
      buf[i + 1] = clamp(Math.round(g), 0, 255);
      buf[i + 2] = clamp(Math.round(b), 0, 255);
      buf[i + 3] = clamp(Math.round(a), 0, 255);
    }
  };
}
function saveTile(name, tc) {
  writePngRGBA(path.join(TEX_DIR, name), 16, 16, tc.buf);
  exportedCount++;
}

function paintBarkPng(name, base, dark, warm, pale, seed, fissures, deep) {
  const tc = makeTileCanvas(), r = mulberry32(seed);
  const g = Array.from({ length: 16 }, () => Array(16));
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const n = vnoise3(x / 3.4, y / 5.4, 0.5, seed);
    let c = shade(base, 0.86 + 0.28 * n);
    if (n > 0.72) c = mixc(c, pale, (n - 0.72) * 1.35);
    g[y][x] = c;
  }
  for (let f = 0; f < fissures; f++) {
    let fx = r() * 16;
    for (let y = 0; y < 16; y++) {
      fx = (fx + (r() < 0.35 ? (r() < 0.5 ? -0.6 : 0.6) : 0) + 16) % 16;
      const xi = Math.floor(fx);
      g[y][xi] = mixc(g[y][xi], dark, deep ? 0.88 : 0.75);
      if (r() < 0.55) g[y][(xi + 1) % 16] = mixc(g[y][(xi + 1) % 16], warm, 0.52);
      if (deep && r() < 0.45) g[y][(xi + 15) % 16] = mixc(g[y][(xi + 15) % 16], pale, 0.34);
    }
  }
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const c = shade(g[y][x], 1 + (r() - 0.5) * 0.09);
    tc.set(x, y, c[0], c[1], c[2], 255);
  }
  saveTile(name, tc);
}

function paintLeavesPng(name, hi, mid, lo, seed, density, feathery) {
  const tc = makeTileCanvas(), r = mulberry32(seed);
  const g = Array.from({ length: 16 }, () => Array(16).fill(null));
  for (let s = 0; s < (feathery ? 26 : 32); s++) {
    const cx = Math.floor(r() * 16), cy = Math.floor(r() * 16), horiz = r() < (feathery ? 0.80 : 0.62);
    const span = feathery ? (3 + Math.floor(r() * 4)) : (2 + Math.floor(r() * 3));
    const tone = r() < 0.30 ? hi : r() < 0.74 ? mid : lo;
    for (let k = -span; k <= span; k++) {
      const x = (cx + (horiz ? k : 0) + 16) % 16, y = (cy + (horiz ? 0 : k) + 16) % 16;
      if (r() < density) g[y][x] = shade(tone, 0.92 + r() * 0.16);
      if (k % 2 === 0 && r() < density * 0.85) {
        const ox = horiz ? x : (x + (r() < 0.5 ? 1 : 15)) % 16, oy = horiz ? (y + (r() < 0.5 ? 1 : 15)) % 16 : y;
        g[oy][ox] = shade(r() < 0.35 ? hi : tone, 0.91 + r() * 0.17);
      }
    }
  }
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const c = g[y][x];
    if (c) tc.set(x, y, c[0], c[1], c[2], 255); else tc.set(x, y, 0, 0, 0, 0);
  }
  saveTile(name, tc);
}

function paintWispPng(name, hi, lo, twig, seed) {
  const tc = makeTileCanvas(), r = mulberry32(seed);
  for (const [x0, lenY] of [[3, 9], [8, 13], [13, 8]]) {
    let fx = x0;
    for (let y = 0; y < lenY; y++) {
      const xi = clamp(Math.round(fx), 1, 14);
      tc.set(xi, y, twig[0], twig[1], twig[2], 255);
      if (y > 0) for (const s of [-1, 1]) {
        const c = r() < 0.45 ? hi : lo;
        tc.set(xi + s, y, c[0], c[1], c[2], 255);
        if (r() < 0.65) tc.set(xi + s * 2, y, c[0] * 0.92, c[1] * 0.92, c[2] * 0.92, 255);
      }
      fx += (r() - 0.5) * 0.55;
    }
  }
  saveTile(name, tc);
}

function paintSeedlingPng(name, stem, leafHi, leafLo, spine) {
  const tc = makeTileCanvas();
  for (let y = 15; y >= 5; y--) tc.set(8, y, stem[0], stem[1], stem[2], 255);
  for (const [x0, y, x1] of [[4, 7, 11, 7], [5, 5, 11, 5], [3, 9, 12, 9], [6, 3, 10, 3]]) {
    for (let x = x0; x <= x1; x++) {
      const c = (x + y) % 2 === 0 ? leafHi : leafLo;
      tc.set(x, y, c[0], c[1], c[2], 255);
      if (y > 3 && (x === x0 + 1 || x === x1 - 1)) tc.set(x, y - 1, leafHi[0], leafHi[1], leafHi[2], 255);
    }
  }
  tc.set(7, 11, spine[0], spine[1], spine[2], 255);
  tc.set(6, 10, spine[0], spine[1], spine[2], 255);
  tc.set(9, 11, spine[0], spine[1], spine[2], 255);
  tc.set(10, 10, spine[0], spine[1], spine[2], 255);
  saveTile(name, tc);
}

function paintSolidPng(name, base, hi, lo, seed) {
  const tc = makeTileCanvas(), r = mulberry32(seed);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const n = vnoise3(x / 3.8, y / 3.8, 0.3, seed);
    const c = n > 0.58 ? mixc(base, hi, (n - 0.58) * 1.5) : mixc(base, lo, (0.58 - n) * 0.8);
    const sp = 0.94 + r() * 0.12;
    tc.set(x, y, c[0] * sp, c[1] * sp, c[2] * sp, 255);
  }
  saveTile(name, tc);
}

// Umbrella Thorn (Vachellia tortilis) — living bark (NO ancient grey), Ancient-only grey, 3-tone olive leaves + rim fringe + wisp + seedling
paintBarkPng('umbrella_thorn_bark_live_0.png',       [86, 74, 64],   [34, 28, 23], [116, 72, 52],  [116, 106, 94], 101, 5, false);
paintBarkPng('umbrella_thorn_bark_live_2.png',       [74, 62, 52],   [28, 22, 18], [108, 64, 46],  [104, 92, 82],  103, 5, false);
paintBarkPng('umbrella_thorn_bark_rib.png',          [100, 86, 72],  [32, 26, 22], [126, 78, 54],  [128, 116, 102],105, 6, true);
paintBarkPng('umbrella_thorn_bark_ancient_grey.png', [118, 108, 96], [50, 44, 38], [134, 86, 62],  [162, 154, 142],106, 5, false);
paintBarkPng('umbrella_thorn_twig_bark.png',         [78, 60, 48],   [34, 24, 20], [112, 68, 52],  [106, 92, 78],  104, 4, false);
paintLeavesPng('umbrella_thorn_leaves_top.png',      [136, 144, 68], [116, 126, 56],[92, 102, 46], 301, 0.84, true);
paintLeavesPng('umbrella_thorn_leaves_mid.png',      [114, 124, 58], [94, 106, 48], [74, 84, 38],  302, 0.86, true);
paintLeavesPng('umbrella_thorn_leaves_shade.png',    [88, 98, 46],   [72, 82, 38],  [56, 66, 32],  303, 0.82, true);
paintLeavesPng('umbrella_thorn_leaves_fringe.png',   [122, 132, 62], [98, 110, 50], [74, 84, 38],  304, 0.62, true);
paintWispPng('umbrella_thorn_wisp.png',              [108, 118, 54], [74, 84, 38],  [68, 54, 40],  501);
paintSeedlingPng('umbrella_thorn_seedling.png',      [94, 76, 56],   [138, 148, 68],[96, 108, 48], [238, 234, 218]);

// Camel Thorn (Vachellia erioloba) — deep charcoal bark, authentic reddish-brown young twigs, Ancient-only grey, blue-green 3-tone leaves + wisp + pod + seedling
paintBarkPng('camel_thorn_bark_live_0.png',          [64, 58, 55],   [18, 16, 16], [84, 54, 42],   [98, 94, 90],   201, 7, true);
paintBarkPng('camel_thorn_bark_live_2.png',          [54, 48, 46],   [14, 13, 13], [88, 52, 38],   [86, 82, 78],   203, 7, true);
paintBarkPng('camel_thorn_bark_rib.png',             [78, 70, 66],   [18, 16, 15], [96, 62, 48],   [112, 106, 100],205, 7, true);
paintBarkPng('camel_thorn_bark_ancient_grey.png',    [104, 100, 94], [34, 32, 30], [98, 76, 64],   [154, 150, 142],206, 6, true);
paintBarkPng('camel_thorn_twig_bark.png',            [98, 58, 44],   [42, 24, 18], [134, 74, 52],  [128, 92, 76],  204, 4, false);
paintLeavesPng('camel_thorn_leaves_top.png',         [104, 128, 92], [86, 112, 78],[68, 92, 64],   401, 0.88, false);
paintLeavesPng('camel_thorn_leaves_mid.png',         [86, 110, 80],  [70, 94, 68], [54, 76, 54],   402, 0.90, false);
paintLeavesPng('camel_thorn_leaves_shade.png',       [64, 86, 64],   [50, 70, 52], [38, 56, 42],   403, 0.86, false);
paintLeavesPng('camel_thorn_leaves_fringe.png',      [92, 116, 84],  [74, 96, 70], [56, 76, 54],   404, 0.66, false);
paintWispPng('camel_thorn_wisp.png',                 [78, 100, 72],  [54, 74, 54], [86, 54, 42],   502);
paintSeedlingPng('camel_thorn_seedling.png',         [102, 60, 44],  [104, 128, 92],[68, 92, 64],  [240, 236, 222]);

// Shared dead wood, thorns & camel thorn velvety pod
paintBarkPng('acacia_dead_silver.png',               [156, 152, 144],[96, 92, 86], [136, 130, 120],[188, 184, 176],251, 5, true);
paintBarkPng('acacia_dead_peel.png',                 [116, 108, 98], [52, 46, 42], [158, 152, 142],[170, 164, 154],252, 6, true);
paintBarkPng('acacia_rotten_heart.png',              [88, 56, 38],   [40, 24, 16], [114, 74, 48],  [104, 72, 52],  253, 4, true);
paintBarkPng('acacia_frass.png',                     [136, 98, 62],  [92, 62, 38], [168, 132, 86], [174, 140, 96], 254, 2, false);
paintSolidPng('acacia_thorn.png',                    [234, 228, 212],[250, 246, 238],[184, 174, 154],601);
paintSolidPng('camel_thorn_pod_velvet.png',          [136, 132, 120],[172, 168, 154],[96, 92, 82],  602);

console.log(`Exported ${exportedCount} savanna acacia PNG textures ->`, path.relative(ROOT, TEX_DIR));

// ==================== 2. EXPORT APPROVED 2-FORM x 9-STAGE BLUEPRINTS ====================
function generateAcaciaBlueprint(species, form, seedNum) {
  const isUmb = species === 'umbrella';
  const r = mulberry32((isUmb ? 8123 : 21317) + (form === 'A' ? 0 : 5113) + seedNum * 9973);
  const windAz = 0.4 + r() * Math.PI * 2;

  let height, crownR, forkY, rBase, rMid, rTop, leanD, weightShare;
  if (isUmb) {
    if (form === 'A') {
      height = 16.6 + r() * 0.9; crownR = 17.4 + r() * 1.3; forkY = height * 0.42;
      rBase = 1.38; rMid = 0.92; rTop = 1.12; leanD = 1.55 + r() * 0.65; weightShare = 0.70;
    } else {
      height = 19.2 + r() * 1.0; crownR = 16.4 + r() * 1.2; forkY = height * 0.52;
      rBase = 1.44; rMid = 0.96; rTop = 1.14; leanD = 0.70 + r() * 0.45; weightShare = 0.30;
    }
  } else {
    if (form === 'A') {
      height = 16.0 + r() * 1.0; crownR = 13.6 + r() * 1.2; forkY = height * 0.34;
      rBase = 1.95; rMid = 1.38; rTop = 1.54; leanD = 1.20 + r() * 0.55; weightShare = 0.65;
    } else {
      height = 19.6 + r() * 1.2; crownR = 12.8 + r() * 1.1; forkY = height * 0.42;
      rBase = 2.02; rMid = 1.36; rTop = 1.52; leanD = 0.65 + r() * 0.45; weightShare = 0.35;
    }
  }

  const forkPt = [Math.cos(windAz) * leanD, forkY, Math.sin(windAz) * leanD];
  const tP0 = [0, 0, 0];
  const tP1 = [forkPt[0] * 0.36 - Math.sin(windAz) * 0.45, forkY * 0.36, forkPt[2] * 0.36 + Math.cos(windAz) * 0.45];
  const tP2 = [forkPt[0] * 0.76 + Math.sin(windAz) * 0.25, forkY * 0.74, forkPt[2] * 0.76 - Math.cos(windAz) * 0.25];
  const tP3 = forkPt;
  const eyrieAnchor = roundPt([forkPt[0], forkPt[1] + 0.85, forkPt[2]]);

  // Asymmetric staggered scaffold limbs (zero spoke-wheel symmetry!)
  const limbCount = isUmb ? 5 : (form === 'A' ? 6 : 5);
  const weights = Array.from({ length: limbCount }, () => 0.68 + r() * 0.78);
  const wSum = weights.reduce((a, b) => a + b, 0);
  const azs = [];
  let acc = windAz + 0.35;
  for (let i = 0; i < limbCount; i++) {
    azs.push(acc + (r() - 0.5) * 0.14);
    acc += (weights[i] / wSum) * Math.PI * 2;
  }

  const tableUnder = height - 2.6;
  const limbs = [];
  azs.forEach((az, i) => {
    const stY = forkY - 0.55 + (i % 3) * 0.55;
    const ca = Math.cos(az), sa = Math.sin(az);
    const px = -sa, pz = ca;
    const tw = r() < 0.5 ? 1 : -1;
    const gn = isUmb ? 0.52 : 0.72;
    let reach, targetY, rStart, rEnd;
    if (isUmb) {
      reach = crownR * 0.58 * (1.0 + 0.15 * Math.cos(az - windAz)) * (0.90 + r() * 0.16);
      targetY = tableUnder + 0.25 + (r() - 0.5) * 0.4;
      rStart = 0.54 + r() * 0.05; // ~15-16px muscular trunk merge!
      rEnd = 0.26;
    } else {
      const isLow = (form === 'A' && i % 3 === 2);
      reach = crownR * (isLow ? 0.56 : 0.62) * (0.90 + r() * 0.16);
      targetY = height - (isLow ? 4.3 : 2.9) - (form === 'B' ? (i % 2) * 1.5 : 0) + (r() - 0.5) * 0.8;
      rStart = 0.64 + r() * 0.04; // ~17-18px muscular Kalahari hardwood base!
      rEnd = 0.31;
    }
    const p0 = [forkPt[0] + ca * (isUmb ? 0.55 : 0.65), stY, forkPt[2] + sa * (isUmb ? 0.55 : 0.65)];
    const l1 = isUmb ? lerp(p0[1], targetY, 0.42) + 0.25 : lerp(p0[1], targetY, 0.52) + 1.3;
    const l2 = isUmb ? lerp(p0[1], targetY, 0.86) - 0.32 : lerp(p0[1], targetY, 0.84) + 0.45;
    const p1 = [p0[0] + ca * (reach * 0.34) + px * tw * gn, l1, p0[2] + sa * (reach * 0.34) + pz * tw * gn];
    const p2 = [p0[0] + ca * (reach * 0.70) - px * tw * gn * 0.65, l2, p0[2] + sa * (reach * 0.70) - pz * tw * gn * 0.65];
    const p3 = [p0[0] + ca * reach, targetY, p0[2] + sa * reach];
    const brk = round2(0.36 + r() * 0.24);
    limbs.push({
      primary_id: i,
      az: round2(az),
      r_start: round2(rStart),
      r_end: round2(rEnd),
      shed_break_t: brk,
      bezier: [roundPt(p0), roundPt(p1), roundPt(p2), roundPt(p3)],
      secondary_forks: [
        { parent_t: 0.48, radius_ratio: 0.78, end_radius: 0.13, d_az: round2(tw * 0.62), reach_ratio: 0.48 },
        { parent_t: 0.72, radius_ratio: 0.76, end_radius: 0.13, d_az: round2(-tw * 0.56), reach_ratio: 0.42 },
        { parent_t: 1.00, radius_ratio: 0.82, end_radius: 0.12, d_az: 0.42, reach_ratio: isUmb ? 0.32 : 0.26 },
        { parent_t: 1.00, radius_ratio: 0.74, end_radius: 0.12, d_az: -0.48, reach_ratio: isUmb ? 0.28 : 0.22 }
      ]
    });
  });

  const rootCount = isUmb ? 5 : 6;
  const rootPhase = r() * Math.PI * 2;
  const rootAzs = Array.from({ length: rootCount }, (_, i) => round2(rootPhase + (i / rootCount) * Math.PI * 2 + (r() - 0.5) * 0.40));

  return {
    species,
    form,
    form_name: isUmb
      ? (form === 'A' ? 'Classic Serengeti Flat-Top' : 'Tall High-Fork Umbrella')
      : (form === 'A' ? 'Kalahari Broad Monarch' : 'Dry-Riverbed Cathedral Giant'),
    spawn_weight: weightShare,
    seed: seedNum,
    trunk_system: 'solid_1b_core_with_root_steps_and_lean_furrow_ribs',
    limb_system: '4px_stepped_chiseled_taper_greedy_merged_per_block',
    canopy_system: isUmb
      ? 'flat_serengeti_table_1b_3tone_olive_with_single_ring_8px_rim_and_wisps'
      : 'clustered_kalahari_1b_3tone_blue_green_pillows_with_velvet_pods',
    zero_poking_rule: 'Build canopy first; hard-clip any living 4px limb voxel above colTopY - 0.10 (Umbrella) or colTopY - 0.55 (Camel) and cull limb blocks buried inside interior leaves.',
    height: round2(height),
    crown_radius: round2(crownR),
    fork_y: round2(forkY),
    wind_az: round2(windAz),
    trunk_radii: { base: rBase, waist: rMid, fork: rTop },
    trunk_bezier: [roundPt(tP0), roundPt(tP1), roundPt(tP2), roundPt(tP3)],
    root_azimuths: rootAzs,
    primary_limbs: limbs,
    eyrie_goblet: {
      style: 'main_trunk_goblet_cradle',
      anchor: eyrieAnchor,
      omit_central_shoot: true,
      clear_wood_cylinder: { center: eyrieAnchor, y_offset_min: 0.15, y_offset_max: 2.8, radius: 1.32 },
      clear_leaf_halo: { center: eyrieAnchor, y_offset_min: 0.0, y_offset_max: 4.0, radius: 2.0 }
    },
    stages: ['seedling', 'sapling', 'young', 'mature', 'grown', 'ancient', 'snag', 'shed', 'fallen'],
    sapling_rule: isUmb
      ? 'Sturdy 8px base stem (y=0..1.9) V-forking into 4 spreading 4px twigs holding a miniature flat olive umbrella (~5.5b wide, 8px feathered rim) + white thorns.'
      : 'Stout crooked 8px base stem (y=0..1.4) splitting into 4 zig-zag reddish-brown 4px shoots holding a compact thorny blue-green shrub dome (~4.5b wide).',
    bark_rule: 'Seedling..Grown blend ONLY *_bark_live_0/2 (+ *_twig_bark, warm reddish-brown on Camel Thorn); reserve *_bark_ancient_grey + 1 dead bough (primary_id=0) strictly for Ancient; Snag/Shed/Fallen use acacia_dead_silver + acacia_dead_peel.'
  };
}

const SNAP = {
  _note: 'Approved Savanna Acacias (2026-12-01 Zero-Lag Termite-Safe Remake: 1b solid trunks + 4px greedy-merged Stepped Chiseled Taper limbs, 2 clean single-trunk forms per species, all 9 life stages, Main-Trunk Goblet Cradle eyrie anchors). Generated by tools/acacia_art_export.js',
  measured_face_budgets: {
    umbrella_A: { seedling: 2, sapling: 227, young: 858, mature: 3628, grown: 5625, ancient: 5820, snag: 3223, shed: 1372, fallen: 576 },
    umbrella_B: { seedling: 2, sapling: 243, young: 895, mature: 3456, grown: 5412, ancient: 5600, snag: 3064, shed: 1400, fallen: 656 },
    camel_A:    { seedling: 2, sapling: 350, young: 1454, mature: 2963, grown: 4760, ancient: 5222, snag: 3306, shed: 1706, fallen: 666 },
    camel_B:    { seedling: 2, sapling: 348, young: 1422, mature: 2697, grown: 4544, ancient: 4713, snag: 2826, shed: 1457, fallen: 761 }
  },
  blueprints: {}
};
for (const sp of ['umbrella', 'camel']) {
  for (const form of ['A', 'B']) {
    for (const seed of [1, 2, 3]) {
      SNAP.blueprints[`${sp}_${form}_s${seed}`] = generateAcaciaBlueprint(sp, form, seed);
    }
  }
}
fs.mkdirSync(path.dirname(SNAP_PATH), { recursive: true });
fs.writeFileSync(SNAP_PATH, zlib.gzipSync(JSON.stringify(SNAP, null, 2)));
console.log(`Exported ${Object.keys(SNAP.blueprints).length} approved acacia blueprints ->`, path.relative(ROOT, SNAP_PATH));
