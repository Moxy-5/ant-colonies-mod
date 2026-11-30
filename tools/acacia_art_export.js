/**
 * Savanna Acacias (Umbrella Thorn V1 + Camel Thorn V3) — Production Texture & Blueprint Exporter
 * Run from repo root:  node tools/acacia_art_export.js
 *
 * Exports:
 *  1) 16x16 pixel-art PNG textures into savanna/src/main/resources/assets/antcolonies/textures/block/
 *     - Umbrella Thorn: natural living bark (0/2, no grey patch on Seedling->Grown), Ancient-only grey bark,
 *       mellowed 3-tone olive normal leaves + feathered rim plate + drooping wisp, paired white thorns.
 *     - Camel Thorn: natural living bark (0/2, no grey patch on Seedling->Grown), Ancient-only grey bark,
 *       mellowed 3-tone dusty-sage half-block leaves + drooping wisp + velvety grey half-moon pod.
 *     - Shared dead/ancient wood: silver-bleached bark, peeling bark, rotten heartwood, frass.
 *  2) Deterministic 3-form x 9-stage blueprint snapshot (with Main-Trunk Goblet Cradle eyrieAnchor!)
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
  let h = Math.imul(x|0, 374761393) ^ Math.imul(y|0, 668265263) ^ Math.imul(z|0, 2147483647) ^ Math.imul(s|0, 1274126177);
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
    v += hash3(xi+dx, yi+dy, zi+dz, s) * (dx?fx:1-fx) * (dy?fy:1-fy) * (dz?fz:1-fz);
  }
  return v;
}
const add = (a, b) => [a[0]+b[0], a[1]+b[1], a[2]+b[2]];
const sub = (a, b) => [a[0]-b[0], a[1]-b[1], a[2]-b[2]];
const mul = (a, s) => [a[0]*s, a[1]*s, a[2]*s];
const cross = (a, b) => [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]];
const len = (a) => Math.hypot(a[0], a[1], a[2]);
const norm = (a) => { const l = len(a); return l > 1e-7 ? [a[0]/l, a[1]/l, a[2]/l] : [0,1,0]; };
const mix3 = (a, b, t) => [lerp(a[0],b[0],t), lerp(a[1],b[1],t), lerp(a[2],b[2],t)];
const shade = (c, f) => [c[0]*f, c[1]*f, c[2]*f];
const mixc = (a, b, t) => [lerp(a[0],b[0],t), lerp(a[1],b[1],t), lerp(a[2],b[2],t)];

// ==================== 1. EXPORT 16x16 PIXEL-ART TEXTURES ====================
function makeTileCanvas() {
  const buf = Buffer.alloc(16 * 16 * 4);
  return {
    buf,
    set(x, y, r, g, b, a = 255) {
      if (x < 0 || x >= 16 || y < 0 || y >= 16) return;
      const i = (y * 16 + x) * 4;
      buf[i] = clamp(Math.round(r), 0, 255);
      buf[i+1] = clamp(Math.round(g), 0, 255);
      buf[i+2] = clamp(Math.round(b), 0, 255);
      buf[i+3] = clamp(Math.round(a), 0, 255);
    }
  };
}

function paintBarkPng(name, base, dark, warm, pale, seed, fissures, deep) {
  const tc = makeTileCanvas(), r = mulberry32(seed);
  const g = Array.from({ length: 16 }, () => Array(16));
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const n = vnoise3(x/3.5, y/5.5, 0.5, seed);
    let c = shade(base, 0.86 + 0.28 * n);
    if (n > 0.72) c = mixc(c, pale, (n - 0.72) * 1.4);
    g[y][x] = c;
  }
  for (let f = 0; f < fissures; f++) {
    let fx = r() * 16;
    for (let y = 0; y < 16; y++) {
      fx = (fx + (r() < 0.35 ? (r() < 0.5 ? -0.6 : 0.6) : 0) + 16) % 16;
      const xi = Math.floor(fx);
      g[y][xi] = mixc(g[y][xi], dark, deep ? 0.84 : 0.72);
      if (r() < 0.55) g[y][(xi+1)%16] = mixc(g[y][(xi+1)%16], warm, 0.52);
      if (deep && r() < 0.45) g[y][(xi+15)%16] = mixc(g[y][(xi+15)%16], pale, 0.35);
    }
  }
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const c = shade(g[y][x], 1 + (r()-0.5)*0.09);
    tc.set(x, y, c[0], c[1], c[2], 255);
  }
  writePngRGBA(path.join(TEX_DIR, name), 16, 16, tc.buf);
}

function paintLeavesPng(name, hi, mid, lo, seed, density, feathery) {
  const tc = makeTileCanvas(), r = mulberry32(seed);
  const g = Array.from({ length: 16 }, () => Array(16).fill(null));
  for (let s = 0; s < (feathery ? 24 : 30); s++) {
    const cx = Math.floor(r()*16), cy = Math.floor(r()*16), horiz = r() < 0.72;
    const span = feathery ? (3 + Math.floor(r()*4)) : (2 + Math.floor(r()*3));
    const tone = r() < 0.28 ? hi : r() < 0.74 ? mid : lo;
    for (let k = -span; k <= span; k++) {
      const x = (cx + (horiz ? k : 0) + 16) % 16, y = (cy + (horiz ? 0 : k) + 16) % 16;
      if (r() < density) g[y][x] = shade(tone, 0.93 + r()*0.14);
      if (k % 2 === 0 && r() < density * 0.85) {
        const ox = horiz ? x : (x + (r()<0.5?1:15)) % 16, oy = horiz ? (y + (r()<0.5?1:15)) % 16 : y;
        g[oy][ox] = shade(r()<0.35 ? hi : tone, 0.92 + r()*0.15);
      }
    }
  }
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const c = g[y][x];
    if (c) tc.set(x, y, c[0], c[1], c[2], 255); else tc.set(x, y, 0, 0, 0, 0);
  }
  writePngRGBA(path.join(TEX_DIR, name), 16, 16, tc.buf);
}

function paintWispPng(name, hi, lo, twig, seed) {
  const tc = makeTileCanvas(), r = mulberry32(seed);
  for (const [x0, lenY] of [[3,9],[8,13],[13,8]]) {
    let fx = x0;
    for (let y = 0; y < lenY; y++) {
      const xi = clamp(Math.round(fx), 1, 14);
      tc.set(xi, y, twig[0], twig[1], twig[2], 255);
      if (y > 0) for (const s of [-1, 1]) {
        const c = r()<0.45 ? hi : lo;
        tc.set(xi+s, y, c[0], c[1], c[2], 255);
        if (r()<0.65) tc.set(xi+s*2, y, c[0]*0.94, c[1]*0.94, c[2]*0.94, 255);
      }
      fx += (r()-0.5)*0.55;
    }
  }
  writePngRGBA(path.join(TEX_DIR, name), 16, 16, tc.buf);
}

function paintSolidPng(name, base, hi, lo, seed) {
  const tc = makeTileCanvas(), r = mulberry32(seed);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const n = vnoise3(x/4, y/4, 0.2, seed);
    const c = n > 0.6 ? mixc(base, hi, (n-0.6)*1.5) : mixc(base, lo, (0.6-n)*0.7);
    const sp = 0.95 + r()*0.1;
    tc.set(x, y, c[0]*sp, c[1]*sp, c[2]*sp, 255);
  }
  writePngRGBA(path.join(TEX_DIR, name), 16, 16, tc.buf);
}

// Approved Umbrella Thorn textures (living bark = 0/2 only; ancient grey reserved for Ancient stage)
paintBarkPng('umbrella_thorn_bark_live_0.png',       [94,80,68],   [40,32,26], [122,76,56],  [130,118,106], 101, 5, false);
paintBarkPng('umbrella_thorn_bark_live_2.png',       [82,66,54],   [34,26,20], [116,68,48],  [118,104,92],  103, 5, false);
paintBarkPng('umbrella_thorn_bark_ancient_grey.png', [110,98,86],  [52,44,38], [134,86,62],  [156,146,134], 102, 4, false);
paintBarkPng('umbrella_thorn_twig_bark.png',         [76,62,48],   [34,26,20], [108,72,50],  [112,98,82],   104, 3, false);
paintLeavesPng('umbrella_thorn_leaves_top.png',      [138,146,72], [116,126,58],[92,102,48], 301, 0.82, true);
paintLeavesPng('umbrella_thorn_leaves_mid.png',      [118,128,60], [98,110,50], [76,86,40],  302, 0.84, true);
paintLeavesPng('umbrella_thorn_leaves_shade.png',    [96,106,50],  [78,88,42],  [60,70,34],  303, 0.80, true);
paintLeavesPng('umbrella_thorn_leaves_fringe.png',   [126,134,64], [102,114,52],[76,86,40],  304, 0.62, true);
paintWispPng('umbrella_thorn_wisp.png',              [108,118,54], [76,86,40],  [68,54,40],  501);

// Approved Camel Thorn textures (living bark = 0/2 only; ancient grey reserved for Ancient stage)
paintBarkPng('camel_thorn_bark_live_0.png',          [78,72,68],   [26,23,22], [90,64,52],   [118,114,108], 201, 6, true);
paintBarkPng('camel_thorn_bark_live_2.png',          [68,60,56],   [22,19,18], [98,62,46],   [104,98,92],   203, 7, true);
paintBarkPng('camel_thorn_bark_ancient_grey.png',    [96,92,86],   [34,32,30], [92,74,62],   [148,144,136], 202, 5, true);
paintBarkPng('camel_thorn_twig_bark.png',            [72,64,58],   [30,26,24], [88,66,52],   [108,102,94],  204, 4, true);
paintLeavesPng('camel_thorn_leaves_top.png',         [120,134,88], [100,116,74],[80,96,62],  401, 0.88, false);
paintLeavesPng('camel_thorn_leaves_mid.png',         [104,118,78], [86,102,66], [66,82,52],  402, 0.90, false);
paintLeavesPng('camel_thorn_leaves_shade.png',       [86,100,66],  [68,84,54],  [52,66,44],  403, 0.86, false);
paintWispPng('camel_thorn_wisp.png',                 [92,108,70],  [64,78,52],  [58,52,46],  502);

// Shared dead wood, thorns & camel thorn velvety pod
paintBarkPng('acacia_dead_silver.png',               [152,148,140],[96,92,86], [134,128,118],[184,180,172], 251, 5, true);
paintBarkPng('acacia_dead_peel.png',                 [114,106,98], [54,48,44], [156,150,140],[166,160,150], 252, 6, true);
paintBarkPng('acacia_rotten_heart.png',              [86,56,40],   [42,26,18], [112,74,50],  [102,72,54],   253, 4, true);
paintBarkPng('acacia_frass.png',                     [128,92,58],  [86,58,36], [152,116,74], [164,132,88],  254, 2, false);
paintSolidPng('acacia_thorn.png',                    [224,218,200],[248,244,232],[176,166,146], 601);
paintSolidPng('camel_thorn_pod_velvet.png',          [134,130,118],[166,160,146],[94,90,80],    602);

console.log('Exported 23 savanna acacia PNG textures ->', path.relative(ROOT, TEX_DIR));

// ==================== 2. EXPORT DETERMINISTIC 3-FORM x 9-STAGE BLUEPRINTS (WITH MAIN-TRUNK GOBLET EYRIE ANCHOR!) ====================
function round2(v) { return Math.round(v * 100) / 100; }
function roundPt(p) { return [round2(p[0]), round2(p[1]), round2(p[2])]; }

function generateAcaciaBlueprint(species, form, seedNum) {
  const isUmb = species === 'umbrella';
  const formSalt = form === 'A' ? 101 : form === 'B' ? 409 : 827;
  const r = mulberry32((isUmb ? 7193 : 19421) + seedNum * 9973 + formSalt * 31);

  let height, crownR, forkY, trunkRBase, trunkRWaist, trunkRFork, leanD, swayAmt;
  if (isUmb) {
    if (form === 'A') {
      height = 18.2 + r()*1.8; crownR = 19.6 + r()*1.8; forkY = height * (0.45 + r()*0.05);
      trunkRBase = 1.56 + r()*0.16; trunkRWaist = 1.02 + r()*0.12; trunkRFork = 1.15 + r()*0.12;
      leanD = 1.2 + r()*0.85; swayAmt = 0.28 + r()*0.18;
    } else if (form === 'B') {
      height = 18.6 + r()*2.0; crownR = 20.6 + r()*2.0; forkY = height * (0.24 + r()*0.06);
      trunkRBase = 1.72 + r()*0.18; trunkRWaist = 1.24 + r()*0.14; trunkRFork = 1.38 + r()*0.14;
      leanD = 0.25 + r()*0.35; swayAmt = 0.10;
    } else {
      height = 20.2 + r()*1.8; crownR = 18.8 + r()*1.8; forkY = height * (0.54 + r()*0.05);
      trunkRBase = 1.62 + r()*0.16; trunkRWaist = 1.08 + r()*0.12; trunkRFork = 1.12 + r()*0.12;
      leanD = 0.55 + r()*0.50; swayAmt = 0.18;
    }
  } else {
    if (form === 'A') {
      height = 18.4 + r()*2.0; crownR = 15.6 + r()*1.6; forkY = height * (0.31 + r()*0.06);
      trunkRBase = 2.08 + r()*0.20; trunkRWaist = 1.42 + r()*0.15; trunkRFork = 1.56 + r()*0.15;
      leanD = 0.85 + r()*0.75; swayAmt = 0.26;
    } else if (form === 'B') {
      height = 20.8 + r()*2.0; crownR = 14.2 + r()*1.5; forkY = height * (0.43 + r()*0.06);
      trunkRBase = 2.15 + r()*0.20; trunkRWaist = 1.50 + r()*0.15; trunkRFork = 1.58 + r()*0.15;
      leanD = 0.20 + r()*0.30; swayAmt = 0.10;
    } else {
      height = 18.6 + r()*1.8; crownR = 17.6 + r()*1.8; forkY = 2.6 + r()*0.8;
      trunkRBase = 2.45 + r()*0.22; trunkRWaist = 1.88 + r()*0.16; trunkRFork = 1.92 + r()*0.16;
      leanD = 0.25; swayAmt = 0.08;
    }
  }

  const twistRate = (isUmb ? (form === 'A' ? 0.55 : 0.38) : 0.26) * (r() < 0.5 ? 1 : -1);
  const leanAz = r() * Math.PI * 2;
  const forkPt = [Math.cos(leanAz) * leanD, forkY, Math.sin(leanAz) * leanD];

  const trunkPts = [];
  const trunkSteps = Math.max(4, Math.round(forkY));
  const perpAz = leanAz + (r() < 0.5 ? 1 : -1) * (Math.PI * 0.45);
  for (let i = 0; i <= trunkSteps; i++) {
    const t = i / trunkSteps, y = lerp(-0.4, forkY, t);
    const curve = Math.sin(t * Math.PI) * swayAmt;
    const x = forkPt[0] * Math.pow(t, 1.15) + Math.cos(perpAz) * curve;
    const z = forkPt[2] * Math.pow(t, 1.15) + Math.sin(perpAz) * curve;
    const flare = Math.exp(-Math.max(0, y) / 1.8) * (trunkRBase - trunkRWaist);
    const neck = Math.pow(clamp((t - 0.65) / 0.35, 0, 1), 1.6) * (trunkRFork - trunkRWaist);
    trunkPts.push({ p: roundPt([x, y, z]), r: round2(trunkRWaist + flare + neck) });
  }

  // Locked-in Idea 1: Main-Trunk Goblet Cradle Eyrie Anchor!
  // On Camel Form C (twin trunk), anchor sits in the higher twin crown fork; on all others, right in forkPt!
  let gobletBase = forkPt.slice();
  if (!isUmb && form === 'C') {
    const tAz = r() * Math.PI * 2;
    gobletBase = [Math.cos(tAz) * 4.2, 8.8, Math.sin(tAz) * 4.2];
  }
  const eyrieAnchor = roundPt([gobletBase[0], gobletBase[1] + 0.25, gobletBase[2]]);
  const gobletShoulders = [0, 1, 2, 3].map(k => {
    const a = k * Math.PI * 0.5 + 0.35;
    return [
      { p: roundPt([gobletBase[0], gobletBase[1] - 0.5, gobletBase[2]]), r: 0.62 },
      { p: roundPt([gobletBase[0] + Math.cos(a)*1.15, gobletBase[1] + 0.35, gobletBase[2] + Math.sin(a)*1.15]), r: 0.38 },
      { p: roundPt([gobletBase[0] + Math.cos(a)*1.65, gobletBase[1] + 1.05, gobletBase[2] + Math.sin(a)*1.65]), r: 0.24 }
    ];
  });

  return {
    species, form, seed: seedNum,
    wood_system: isUmb ? 'V1_uniform_one_third_block' : 'V3_adaptive_taper_1b_core_to_3_2px',
    canopy_style: isUmb ? 'normal_1b_olive_with_rim_half_plates_and_wisps' : 'half_block_0_5b_sage_with_wisps_and_pods',
    height: round2(height),
    crown_radius: round2(crownR),
    fork_y: round2(forkY),
    fork_pt: roundPt(forkPt),
    trunk_r_base: round2(trunkRBase),
    trunk_r_fork: round2(trunkRFork),
    twist_rate: round2(twistRate),
    trunk_pts: trunkPts,
    eyrie_goblet: {
      style: 'main_trunk_goblet_cradle',
      anchor: eyrieAnchor,
      omit_central_shoot: true,
      clear_wood_cylinder: { center: eyrieAnchor, y_offset_min: 0.35, y_offset_max: 3.2, radius: 1.48 },
      clear_leaf_halo: { center: eyrieAnchor, y_offset_min: 1.2, radius: 2.1 },
      cradle_shoulders: gobletShoulders
    },
    stages: ['seedling', 'sapling', 'young', 'mature', 'grown', 'ancient', 'snag', 'shed', 'fallen'],
    bark_rule: 'Use bark_live_0 + bark_live_2 for Seedling..Grown (NO grey tile); add bark_ancient_grey + 1 dead bough ONLY on Ancient; dead_silver + dead_peel on Snag/Shed/Fallen.'
  };
}

const SNAP = {
  _note: 'Approved Savanna Acacias (Umbrella Thorn V1 + Camel Thorn V3), 3 forms each, 9 life stages, Main-Trunk Goblet Cradle eyrie anchors. Generated by tools/acacia_art_export.js',
  blueprints: {}
};
for (const sp of ['umbrella', 'camel']) {
  for (const form of ['A', 'B', 'C']) {
    for (const seed of [1, 2, 3]) {
      SNAP.blueprints[`${sp}_${form}_s${seed}`] = generateAcaciaBlueprint(sp, form, seed);
    }
  }
}
fs.mkdirSync(path.dirname(SNAP_PATH), { recursive: true });
fs.writeFileSync(SNAP_PATH, zlib.gzipSync(JSON.stringify(SNAP, null, 2)));
console.log(`Exported ${Object.keys(SNAP.blueprints).length} acacia blueprints ->`, path.relative(ROOT, SNAP_PATH));
