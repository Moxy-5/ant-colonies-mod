/**
 * Savanna Acacias (V2 Approved Zero-Lag Termite-Safe Remake — Fixes 1–7)
 * Texture, Block/Item Model & Blueprint Exporter
 * Run from neon-studio root:  node tools/acacia_art_export.js
 *
 * Exports:
 *  1) 47 crisp 16x16 pixel-art PNG textures into savanna/src/main/resources/assets/antcolonies/textures/block/
 *     - Base V2 living/ancient/dead bark, 3-tone leaves, fringe, wisps, seedlings, thorns & velvet pods
 *     - Fix 6b: Full 16x16 vertical-furrow bark rib log-side textures (living & dead, both species)
 *     - Fix 6f: Termite-eaten dead wood (eaten 1..3 for dead_silver & dead_peel),
 *               charred bark (living & dead, both species), scorched leaves (both species + rim fringe),
 *               and heart-rot spores & wound overlays painted directly onto V2 living bark!
 *  2) Fix 6a/6c/6d/6e Block models, Blockstates & Inventory Item models:
 *     - 12 Root Step block models + 12 item models + 2 root blockstates (living & dead, steps 1..3, both species)
 *     - Umbrella 8px Rim Plate block model + blockstate + item model (umbrella_thorn_leaves_rim)
 *     - Hanging Cross Wisp block models + blockstates + item models (umbrella_thorn_wisp, camel_thorn_wisp)
 *     - 4px Stepped Chiseled Taper Limb inventory models (living & dead, both species)
 *  3) Fix 7 Blueprint snapshot with LIVE-MEASURED face budgets straight from
 *     references/workshop/acacias/acacia_9_stages_viewer.html (never hand-typed!)
 */
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');
const TEX_DIR = path.join(ASSETS, 'textures', 'block');
const BLOCK_MODEL_DIR = path.join(ASSETS, 'models', 'block');
const ITEM_MODEL_DIR = path.join(ASSETS, 'models', 'item');
const BLOCKSTATE_DIR = path.join(ASSETS, 'blockstates');
const SNAP_PATH = path.join(ROOT, 'savanna', 'src', 'test', 'resources', 'acacia_shapes_viewer.json.gz');
const VIEWER_PATH = path.join(ROOT, 'references', 'workshop', 'acacias', 'acacia_9_stages_viewer.html');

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

// ==================== 1. EXPORT 16x16 PIXEL-ART TEXTURES ====================
const exportedTextures = [];
function makeTileCanvas() {
  const buf = Buffer.alloc(16 * 16 * 4);
  return {
    buf,
    get(x, y) {
      const i = (y * 16 + x) * 4;
      return [buf[i], buf[i + 1], buf[i + 2], buf[i + 3]];
    },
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
  exportedTextures.push(name);
}

function buildBarkGrid(base, dark, warm, pale, seed, fissures, deep) {
  const r = mulberry32(seed);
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
    g[y][x] = shade(g[y][x], 1 + (r() - 0.5) * 0.09);
  }
  return g;
}

function writeGrid(name, g) {
  const tc = makeTileCanvas();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const c = g[y][x];
    if (c) tc.set(x, y, c[0], c[1], c[2], c[3] ?? 255);
    else tc.set(x, y, 0, 0, 0, 0);
  }
  saveTile(name, tc);
}

function paintBarkPng(name, base, dark, warm, pale, seed, fissures, deep) {
  writeGrid(name, buildBarkGrid(base, dark, warm, pale, seed, fissures, deep));
}

// Fix 6b: Full 16x16 bark rib log-side texture — bold vertical bark ridge & deep furrow up the middle!
function paintBarkRibPng(name, base, dark, warm, pale, seed, fissures, deep) {
  const g = buildBarkGrid(base, dark, warm, pale, seed, fissures, deep);
  const r = mulberry32(seed + 777);
  let cx = 7.5;
  for (let y = 0; y < 16; y++) {
    // Gentle organic meander that wraps seamlessly at y = 0 / 16
    const wave = Math.sin((y / 16) * Math.PI * 2) * 0.85;
    const mid = Math.round(cx + wave);
    // Deep central furrow cleft (x = mid - 1, mid) + raised sunlit bark ridge flanking it (mid + 1..3) + secondary dark trough (mid + 4)
    const setMix = (x, col, t) => {
      const xi = ((x % 16) + 16) % 16;
      g[y][xi] = mixc(g[y][xi], col, t);
    };
    setMix(mid - 3, pale, 0.28);
    setMix(mid - 2, warm, 0.42);
    setMix(mid - 1, dark, deep ? 0.90 : 0.82);
    setMix(mid,     dark, deep ? 0.94 : 0.86);
    setMix(mid + 1, pale, deep ? 0.56 : 0.48);
    setMix(mid + 2, warm, 0.50);
    setMix(mid + 3, pale, 0.24 + r() * 0.12);
    setMix(mid + 4, dark, 0.55);
  }
  writeGrid(name, g);
}

// Fix 6f: Termite-eaten dead wood (eaten 1..3: chewed grooves + progressive Macrotermes ochre mud-casing)
function paintEatenDeadWoodPng(name, base, dark, warm, pale, seed, stage) {
  const g = buildBarkGrid(base, dark, warm, pale, seed, 5, true);
  const r = mulberry32(seed + stage * 911);
  const chewDark = [44, 30, 20];
  const chewInner = [82, 54, 34];
  const mudHi = [184, 118, 68];
  const mudMid = [152, 92, 52];
  const mudLo = [110, 64, 34];

  // Carve chewed termite galleries (more & wider with stage 1 -> 3)
  const grooveCount = stage === 1 ? 3 : stage === 2 ? 5 : 8;
  for (let i = 0; i < grooveCount; i++) {
    let gx = Math.floor(r() * 16), gy = Math.floor(r() * 16);
    const len = 4 + stage * 2 + Math.floor(r() * 4);
    const vertical = r() < 0.68;
    for (let k = 0; k < len; k++) {
      const x = ((gx % 16) + 16) % 16, y = ((gy % 16) + 16) % 16;
      g[y][x] = mixc(g[y][x], chewDark, 0.88);
      if (stage >= 2) {
        const nx = (x + 1) % 16;
        g[y][nx] = mixc(g[y][nx], chewInner, 0.72);
      }
      if (vertical) { gy++; if (r() < 0.35) gx += r() < 0.5 ? -1 : 1; }
      else          { gx++; if (r() < 0.35) gy += r() < 0.5 ? -1 : 1; }
    }
  }

  // Paint Macrotermes ochre mud-crust casing veins & sheeting (light in stage 1, half in 2, heavy in 3)
  const mudThresh = stage === 1 ? 0.74 : stage === 2 ? 0.54 : 0.38;
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const n = vnoise3(x / 3.2, y / 4.0, stage * 1.7, seed + 404);
    if (n > mudThresh) {
      const f = clamp((n - mudThresh) / (1 - mudThresh), 0, 1);
      const mc = f > 0.62 ? mudHi : f > 0.25 ? mudMid : mudLo;
      g[y][x] = mixc(g[y][x], shade(mc, 0.92 + r() * 0.16), stage === 1 ? 0.72 : 0.90);
    }
  }
  writeGrid(name, g);
}

// Fix 6f: Charred bark (carbonized alligator-crack charcoal with soot hollows & pale ash edges)
function paintCharredBarkPng(name, base, dark, warm, pale, seed, isDead) {
  const g = buildBarkGrid(base, dark, warm, pale, seed, 6, true);
  const r = mulberry32(seed + 1313);
  const soot = [16, 15, 16];
  const coal = [30, 28, 28];
  const ash  = isDead ? [116, 112, 108] : [76, 72, 68];
  const emberDark = [42, 34, 30];

  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const n = vnoise3(x / 2.8, y / 3.2, 0.9, seed + 515);
    const charAmt = isDead ? 0.76 : 0.84;
    let c = mixc(g[y][x], n > 0.55 ? coal : soot, charAmt);
    // Alligator-charred horizontal & vertical cracks
    const hCrack = (y % 4 === 0 && vnoise3(x / 2.0, y, 2.1, seed) > 0.36);
    const vCrack = (x % 5 === 2 && vnoise3(x, y / 2.5, 3.3, seed) > 0.34);
    if (hCrack || vCrack) c = mixc(c, [8, 8, 9], 0.92);
    else if (n > 0.70) c = mixc(c, ash, isDead ? 0.58 : 0.38);
    else if (n < 0.28 && !isDead) c = mixc(c, emberDark, 0.45);
    g[y][x] = shade(c, 0.92 + r() * 0.16);
  }
  writeGrid(name, g);
}

// Fix 6f: Heart rot's spores mark on V2 living bark (creamy-ochre fungal mycelium & rust spore specks in fissures)
function paintHeartRotSporesPng(name, base, dark, warm, pale, seed, fissures, deep) {
  const g = buildBarkGrid(base, dark, warm, pale, seed, fissures, deep);
  const r = mulberry32(seed + 2201);
  const mycPale = [214, 198, 160];
  const sporeOchre = [182, 134, 72];
  const sporeRust = [138, 82, 40];

  // Central fungal seepage cluster + radiating mycelium threads
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const d = Math.hypot((x - 7.5) / 5.2, (y - 7.5) / 6.2);
    const n = vnoise3(x / 2.6, y / 2.8, 1.4, seed + 88);
    if (d < 1.05 && n > 0.44) {
      const f = clamp((1.05 - d) * 1.15, 0, 1);
      const col = n > 0.70 ? mycPale : n > 0.56 ? sporeOchre : sporeRust;
      g[y][x] = mixc(g[y][x], col, f * 0.85);
    }
    // Scattered spore dust specks along lower fissures
    if (y > 9 && n > 0.76 && r() < 0.55) {
      g[y][x] = mixc(g[y][x], sporeOchre, 0.70);
    }
  }
  writeGrid(name, g);
}

// Fix 6f: Heart rot's split wound on V2 living bark (dark weeping bark gash exposing rotten mahogany heartwood)
function paintHeartRotWoundPng(name, base, dark, warm, pale, seed, fissures, deep) {
  const g = buildBarkGrid(base, dark, warm, pale, seed, fissures, deep);
  const r = mulberry32(seed + 3301);
  const rotDeep = [46, 26, 16];
  const rotFib  = [96, 56, 34];
  const sapAmber = [148, 86, 36];
  const rimDark = [24, 16, 12];

  for (let y = 2; y <= 13; y++) {
    const dy = (y - 7.5) / 5.6;
    const halfW = Math.max(0, (1 - dy * dy) * 3.1);
    const cx = 7.5 + Math.sin(y * 0.6) * 0.55;
    for (let x = 0; x < 16; x++) {
      const dx = Math.abs(x - cx);
      if (dx <= halfW - 0.65) {
        const fib = vnoise3(x * 0.8, y * 0.4, 2.2, seed + 91);
        g[y][x] = shade(fib > 0.52 ? rotFib : rotDeep, 0.88 + r() * 0.24);
      } else if (dx <= halfW + 0.55) {
        g[y][x] = mixc(g[y][x], r() < 0.35 ? sapAmber : rimDark, 0.86);
      }
    }
  }
  // Dark weeping sap streak below the wound
  for (let y = 13; y < 16; y++) {
    g[y][7] = mixc(g[y][7], rimDark, 0.72);
    g[y][8] = mixc(g[y][8], sapAmber, 0.55);
  }
  writeGrid(name, g);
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

// --- Umbrella Thorn (Vachellia tortilis) ---
paintBarkPng('umbrella_thorn_bark_live_0.png',       [86, 74, 64],   [34, 28, 23], [116, 72, 52],  [116, 106, 94], 101, 5, false);
paintBarkPng('umbrella_thorn_bark_live_2.png',       [74, 62, 52],   [28, 22, 18], [108, 64, 46],  [104, 92, 82],  103, 5, false);
paintBarkRibPng('umbrella_thorn_bark_rib.png',       [88, 76, 65],   [28, 22, 18], [122, 76, 52],  [128, 116, 102],105, 5, true);
paintBarkRibPng('umbrella_thorn_bark_rib_dead.png',  [148, 144, 136],[68, 64, 58], [134, 128, 118],[194, 190, 182],107, 5, true);
paintBarkPng('umbrella_thorn_bark_ancient_grey.png', [118, 108, 96], [50, 44, 38], [134, 86, 62],  [162, 154, 142],106, 5, false);
paintBarkPng('umbrella_thorn_twig_bark.png',         [78, 60, 48],   [34, 24, 20], [112, 68, 52],  [106, 92, 78],  104, 4, false);
paintCharredBarkPng('umbrella_thorn_bark_charred.png',      [86, 74, 64],   [34, 28, 23], [116, 72, 52], [116, 106, 94], 108, false);
paintCharredBarkPng('umbrella_thorn_bark_dead_charred.png', [156, 152, 144],[96, 92, 86], [136, 130, 120],[188, 184, 176],109, true);
paintHeartRotSporesPng('umbrella_thorn_wood_spores.png',    [86, 74, 64],   [34, 28, 23], [116, 72, 52], [116, 106, 94], 101, 5, false);
paintHeartRotWoundPng('umbrella_thorn_wood_wound.png',      [86, 74, 64],   [34, 28, 23], [116, 72, 52], [116, 106, 94], 101, 5, false);

paintLeavesPng('umbrella_thorn_leaves_top.png',           [136, 144, 68], [116, 126, 56],[92, 102, 46], 301, 0.84, true);
paintLeavesPng('umbrella_thorn_leaves_mid.png',           [114, 124, 58], [94, 106, 48], [74, 84, 38],  302, 0.86, true);
paintLeavesPng('umbrella_thorn_leaves_shade.png',         [88, 98, 46],   [72, 82, 38],  [56, 66, 32],  303, 0.82, true);
paintLeavesPng('umbrella_thorn_leaves_fringe.png',        [122, 132, 62], [98, 110, 50], [74, 84, 38],  304, 0.62, true);
paintLeavesPng('umbrella_thorn_leaves_scorched.png',      [142, 92, 42],  [104, 68, 34], [52, 40, 28],  305, 0.72, true);
paintLeavesPng('umbrella_thorn_leaves_fringe_scorched.png',[136, 88, 40], [96, 62, 32],  [48, 36, 26],  306, 0.54, true);
paintWispPng('umbrella_thorn_wisp.png',                   [108, 118, 54], [74, 84, 38],  [68, 54, 40],  501);
paintSeedlingPng('umbrella_thorn_seedling.png',           [94, 76, 56],   [138, 148, 68],[96, 108, 48], [238, 234, 218]);

// --- Camel Thorn (Vachellia erioloba) ---
paintBarkPng('camel_thorn_bark_live_0.png',          [64, 58, 55],   [18, 16, 16], [84, 54, 42],   [98, 94, 90],   201, 7, true);
paintBarkPng('camel_thorn_bark_live_2.png',          [54, 48, 46],   [14, 13, 13], [88, 52, 38],   [86, 82, 78],   203, 7, true);
paintBarkRibPng('camel_thorn_bark_rib.png',          [68, 62, 58],   [14, 13, 13], [92, 58, 44],   [112, 106, 100],205, 7, true);
paintBarkRibPng('camel_thorn_bark_rib_dead.png',     [138, 134, 126],[54, 50, 46], [126, 120, 112],[184, 180, 172],207, 7, true);
paintBarkPng('camel_thorn_bark_ancient_grey.png',    [104, 100, 94], [34, 32, 30], [98, 76, 64],   [154, 150, 142],206, 6, true);
paintBarkPng('camel_thorn_twig_bark.png',            [98, 58, 44],   [42, 24, 18], [134, 74, 52],  [128, 92, 76],  204, 4, false);
paintCharredBarkPng('camel_thorn_bark_charred.png',      [64, 58, 55],   [18, 16, 16], [84, 54, 42],   [98, 94, 90],   208, false);
paintCharredBarkPng('camel_thorn_bark_dead_charred.png', [156, 152, 144],[96, 92, 86], [136, 130, 120],[188, 184, 176],209, true);
paintHeartRotSporesPng('camel_thorn_wood_spores.png',    [64, 58, 55],   [18, 16, 16], [84, 54, 42],   [98, 94, 90],   201, 7, true);
paintHeartRotWoundPng('camel_thorn_wood_wound.png',      [64, 58, 55],   [18, 16, 16], [84, 54, 42],   [98, 94, 90],   201, 7, true);

paintLeavesPng('camel_thorn_leaves_top.png',         [104, 128, 92], [86, 112, 78],[68, 92, 64],   401, 0.88, false);
paintLeavesPng('camel_thorn_leaves_mid.png',         [86, 110, 80],  [70, 94, 68], [54, 76, 54],   402, 0.90, false);
paintLeavesPng('camel_thorn_leaves_shade.png',       [64, 86, 64],   [50, 70, 52], [38, 56, 42],   403, 0.86, false);
paintLeavesPng('camel_thorn_leaves_fringe.png',      [92, 116, 84],  [74, 96, 70], [56, 76, 54],   404, 0.66, false);
paintLeavesPng('camel_thorn_leaves_scorched.png',    [128, 92, 54],  [92, 66, 42], [46, 38, 30],   405, 0.76, false);
paintWispPng('camel_thorn_wisp.png',                 [78, 100, 72],  [54, 74, 54], [86, 54, 42],   502);
paintSeedlingPng('camel_thorn_seedling.png',         [102, 60, 44],  [104, 128, 92],[68, 92, 64],  [240, 236, 222]);

// --- Shared Dead Wood (Normal + Termite-Eaten 1..3), Rotten Heart, Frass, Thorns & Pods ---
paintBarkPng('acacia_dead_silver.png',               [156, 152, 144],[96, 92, 86], [136, 130, 120],[188, 184, 176],251, 5, true);
paintBarkPng('acacia_dead_peel.png',                 [116, 108, 98], [52, 46, 42], [158, 152, 142],[170, 164, 154],252, 6, true);
for (const st of [1, 2, 3]) {
  paintEatenDeadWoodPng(`acacia_dead_silver_eaten_${st}.png`, [156, 152, 144],[96, 92, 86], [136, 130, 120],[188, 184, 176], 251, st);
  paintEatenDeadWoodPng(`acacia_dead_peel_eaten_${st}.png`,   [116, 108, 98], [52, 46, 42], [158, 152, 142],[170, 164, 154], 252, st);
}
paintBarkPng('acacia_rotten_heart.png',              [88, 56, 38],   [40, 24, 16], [114, 74, 48],  [104, 72, 52],  253, 4, true);
paintBarkPng('acacia_frass.png',                     [136, 98, 62],  [92, 62, 38], [168, 132, 86], [174, 140, 96], 254, 2, false);
paintSolidPng('acacia_thorn.png',                    [234, 228, 212],[250, 246, 238],[184, 174, 154],601);
paintSolidPng('camel_thorn_pod_velvet.png',          [136, 132, 120],[172, 168, 154],[96, 92, 82],  602);

console.log(`Exported ${exportedTextures.length} savanna acacia PNG textures ->`, path.relative(ROOT, TEX_DIR));

// ==================== 2. EXPORT FIX 6 BLOCK, ITEM & BLOCKSTATE MODELS ====================
const exportedModels = [];
function writeJson(filePath, obj) {
  fs.mkdirSync(path.dirname(filePath), { recursive: true });
  fs.writeFileSync(filePath, JSON.stringify(obj, null, 2) + '\n');
  exportedModels.push(path.relative(ASSETS, filePath).replace(/\\/g, '/'));
}

// Fix 6a: Root Steps (1..3, living & dead, both species)
// Exact viewer proportions: step 1 (h 0.56 -> 9px, pad 0.06 -> 1px), step 2 (h 0.36 -> 6px, pad 0.06 -> 1px), step 3 (h 0.20 -> 3.2px, pad 0.16 -> 2.5px)
const ROOT_STEPS = [
  { step: 1, pad: 1,   h: 9   },
  { step: 2, pad: 1,   h: 6   },
  { step: 3, pad: 2.5, h: 3.2 }
];
function rootStepModel(tex, pad, h) {
  const hi = 16 - pad;
  const vTop = round2(16 - h);
  return {
    parent: 'minecraft:block/block',
    textures: { particle: tex, bark: tex },
    elements: [
      {
        from: [pad, 0, pad],
        to: [hi, h, hi],
        faces: {
          north: { texture: '#bark', uv: [pad, vTop, hi, 16] },
          south: { texture: '#bark', uv: [pad, vTop, hi, 16] },
          east:  { texture: '#bark', uv: [pad, vTop, hi, 16] },
          west:  { texture: '#bark', uv: [pad, vTop, hi, 16] },
          up:    { texture: '#bark', uv: [pad, pad, hi, hi] },
          down:  { texture: '#bark', uv: [pad, pad, hi, hi], cullface: 'down' }
        }
      }
    ]
  };
}

for (const sp of [
  { id: 'umbrella_thorn', liveTex: 'antcolonies:block/umbrella_thorn_bark_live_0', deadTex: 'antcolonies:block/acacia_dead_silver' },
  { id: 'camel_thorn',    liveTex: 'antcolonies:block/camel_thorn_bark_live_0',    deadTex: 'antcolonies:block/acacia_dead_silver' }
]) {
  const variants = {};
  for (const rs of ROOT_STEPS) {
    const liveName = `${sp.id}_root_step_${rs.step}`;
    const deadName = `${sp.id}_root_step_${rs.step}_dead`;
    writeJson(path.join(BLOCK_MODEL_DIR, `${liveName}.json`), rootStepModel(sp.liveTex, rs.pad, rs.h));
    writeJson(path.join(BLOCK_MODEL_DIR, `${deadName}.json`), rootStepModel(sp.deadTex, rs.pad, rs.h));
    writeJson(path.join(ITEM_MODEL_DIR, `${liveName}.json`), { parent: `antcolonies:block/${liveName}` });
    writeJson(path.join(ITEM_MODEL_DIR, `${deadName}.json`), { parent: `antcolonies:block/${deadName}` });
    variants[`step=${rs.step},dead=false`] = { model: `antcolonies:block/${liveName}` };
    variants[`step=${rs.step},dead=true`]  = { model: `antcolonies:block/${deadName}` };
  }
  writeJson(path.join(BLOCKSTATE_DIR, `${sp.id}_root.json`), { variants });
  writeJson(path.join(ITEM_MODEL_DIR, `${sp.id}_root.json`), { parent: `antcolonies:block/${sp.id}_root_step_1` });
}

// Fix 6c: Umbrella Thorn 8px Rim Plate (slab8, top half y=8..16, cutout_mipped, side-culled)
writeJson(path.join(BLOCK_MODEL_DIR, 'umbrella_thorn_leaves_rim.json'), {
  parent: 'minecraft:block/block',
  render_type: 'minecraft:cutout_mipped',
  textures: {
    particle: 'antcolonies:block/umbrella_thorn_leaves_fringe',
    all: 'antcolonies:block/umbrella_thorn_leaves_fringe'
  },
  elements: [
    {
      from: [0, 8, 0],
      to: [16, 16, 16],
      faces: {
        north: { texture: '#all', uv: [0, 0, 16, 8], cullface: 'north' },
        south: { texture: '#all', uv: [0, 0, 16, 8], cullface: 'south' },
        east:  { texture: '#all', uv: [0, 0, 16, 8], cullface: 'east' },
        west:  { texture: '#all', uv: [0, 0, 16, 8], cullface: 'west' },
        up:    { texture: '#all', uv: [0, 0, 16, 16], cullface: 'up' },
        down:  { texture: '#all', uv: [0, 0, 16, 16] }
      }
    }
  ]
});
writeJson(path.join(BLOCKSTATE_DIR, 'umbrella_thorn_leaves_rim.json'), {
  variants: { '': { model: 'antcolonies:block/umbrella_thorn_leaves_rim' } }
});
writeJson(path.join(ITEM_MODEL_DIR, 'umbrella_thorn_leaves_rim.json'), {
  parent: 'antcolonies:block/umbrella_thorn_leaves_rim'
});

// Fix 6d: Hanging Cross Wisps strictly inside their own cell [0..16]
for (const spId of ['umbrella_thorn', 'camel_thorn']) {
  const name = `${spId}_wisp`;
  writeJson(path.join(BLOCK_MODEL_DIR, `${name}.json`), {
    parent: 'minecraft:block/cross',
    render_type: 'minecraft:cutout',
    textures: { cross: `antcolonies:block/${name}` }
  });
  writeJson(path.join(BLOCKSTATE_DIR, `${name}.json`), {
    variants: { '': { model: `antcolonies:block/${name}` } }
  });
  writeJson(path.join(ITEM_MODEL_DIR, `${name}.json`), {
    parent: 'minecraft:item/generated',
    textures: { layer0: `antcolonies:block/${name}` }
  });
}

// Fix 6e: 4px Stepped Chiseled Taper Limb Inventory Models (living & dead, both species)
function limbInventoryModel(baseTex, twigTex) {
  return {
    parent: 'minecraft:block/block',
    textures: { particle: baseTex, bark: baseTex, twig: twigTex },
    elements: [
      {
        // 12px muscular base step (3x3 quarter-cubes)
        from: [2, 0, 2],
        to: [14, 6, 14],
        faces: {
          north: { texture: '#bark', uv: [2, 10, 14, 16] },
          south: { texture: '#bark', uv: [2, 10, 14, 16] },
          east:  { texture: '#bark', uv: [2, 10, 14, 16] },
          west:  { texture: '#bark', uv: [2, 10, 14, 16] },
          up:    { texture: '#bark', uv: [2, 2, 14, 14] },
          down:  { texture: '#bark', uv: [2, 2, 14, 14] }
        }
      },
      {
        // 8px mid step (2x2 quarter-cubes)
        from: [4, 6, 4],
        to: [12, 11, 12],
        faces: {
          north: { texture: '#bark', uv: [4, 5, 12, 10] },
          south: { texture: '#bark', uv: [4, 5, 12, 10] },
          east:  { texture: '#bark', uv: [4, 5, 12, 10] },
          west:  { texture: '#bark', uv: [4, 5, 12, 10] },
          up:    { texture: '#bark', uv: [4, 4, 12, 12] },
          down:  { texture: '#bark', uv: [4, 4, 12, 12] }
        }
      },
      {
        // 4px stepped left Y-fork tip
        from: [2, 11, 4],
        to: [6, 15, 8],
        faces: {
          north: { texture: '#twig', uv: [2, 1, 6, 5] },
          south: { texture: '#twig', uv: [2, 1, 6, 5] },
          east:  { texture: '#twig', uv: [4, 1, 8, 5] },
          west:  { texture: '#twig', uv: [4, 1, 8, 5] },
          up:    { texture: '#twig', uv: [2, 4, 6, 8] },
          down:  { texture: '#twig', uv: [2, 4, 6, 8] }
        }
      },
      {
        // 4px stepped right Y-fork tip
        from: [10, 11, 8],
        to: [14, 15, 12],
        faces: {
          north: { texture: '#twig', uv: [10, 1, 14, 5] },
          south: { texture: '#twig', uv: [10, 1, 14, 5] },
          east:  { texture: '#twig', uv: [8, 1, 12, 5] },
          west:  { texture: '#twig', uv: [8, 1, 12, 5] },
          up:    { texture: '#twig', uv: [10, 8, 14, 12] },
          down:  { texture: '#twig', uv: [10, 8, 14, 12] }
        }
      }
    ]
  };
}

for (const sp of [
  { id: 'umbrella_thorn', liveBase: 'antcolonies:block/umbrella_thorn_bark_live_0', liveTwig: 'antcolonies:block/umbrella_thorn_twig_bark' },
  { id: 'camel_thorn',    liveBase: 'antcolonies:block/camel_thorn_bark_live_0',    liveTwig: 'antcolonies:block/camel_thorn_twig_bark' }
]) {
  writeJson(path.join(BLOCK_MODEL_DIR, `${sp.id}_limb_inventory.json`), limbInventoryModel(sp.liveBase, sp.liveTwig));
  writeJson(path.join(ITEM_MODEL_DIR, `${sp.id}_limb.json`), { parent: `antcolonies:block/${sp.id}_limb_inventory` });
  writeJson(path.join(BLOCK_MODEL_DIR, `${sp.id}_limb_dead_inventory.json`), limbInventoryModel('antcolonies:block/acacia_dead_silver', 'antcolonies:block/acacia_dead_peel'));
  writeJson(path.join(ITEM_MODEL_DIR, `${sp.id}_limb_dead.json`), { parent: `antcolonies:block/${sp.id}_limb_dead_inventory` });
}

// Validate every exported JSON model (bounds, UVs, texture files exist)
let modelErrors = 0;
for (const rel of exportedModels) {
  const full = path.join(ASSETS, rel);
  const data = JSON.parse(fs.readFileSync(full, 'utf8'));
  if (data.textures) {
    for (const [k, v] of Object.entries(data.textures)) {
      if (typeof v === 'string' && v.startsWith('antcolonies:block/')) {
        const texFile = path.join(TEX_DIR, v.slice('antcolonies:block/'.length) + '.png');
        if (!fs.existsSync(texFile)) {
          console.error(`MISSING TEXTURE ${v} referenced in ${rel}`);
          modelErrors++;
        }
      }
    }
  }
  if (Array.isArray(data.elements)) {
    for (const el of data.elements) {
      for (let i = 0; i < 3; i++) {
        if (el.from[i] < 0 || el.to[i] > 16 || el.from[i] >= el.to[i]) {
          console.error(`INVALID BOUNDS in ${rel}:`, el.from, el.to);
          modelErrors++;
        }
      }
      for (const f of Object.values(el.faces || {})) {
        if (f.uv && f.uv.some(u => u < 0 || u > 16)) {
          console.error(`INVALID UV in ${rel}:`, f.uv);
          modelErrors++;
        }
      }
    }
  }
}
if (modelErrors > 0) throw new Error(`Model validation failed with ${modelErrors} errors`);
console.log(`Exported & validated ${exportedModels.length} Fix 6 block/item/blockstate JSONs (0 errors)`);

// ==================== 3. FIX 7: LIVE-MEASURED BLUEPRINT SNAPSHOT FROM VIEWER ====================
function loadViewerApi(pagePath) {
  const lines = fs.readFileSync(pagePath, 'utf8').split(/\r?\n/);
  const cut = (fromRe, toRe, what) => {
    const a = lines.findIndex(l => fromRe.test(l));
    const b = a < 0 ? -1 : lines.findIndex((l, i) => i > a && toRe.test(l));
    if (a < 0 || b < 0) throw new Error(`Could not find ${what} in ${pagePath}`);
    return lines.slice(a, b).join('\n');
  };
  const code = [
    cut(/^\s*const STAGES = \[/, /^\s*\/\/\s*2\.\s*MATH/, 'STAGES'),
    cut(/^\s*function mulberry32\(/, /^\s*function buildAtlasCanvas\(/, 'MATH & TILES'),
    cut(/^\s*class MeshBuilder/, /^\s*\/\/\s*6\.\s*WEBGL/, 'TREE CODE')
  ].join('\n') + '\n;({ STAGES, TILES, buildSkeleton, treeShape, buildStageMesh });';
  return vm.runInNewContext(code, { Math, Map, Set, Array, Int8Array, Int16Array, Int32Array, Uint8Array, Float32Array, Float64Array, Number, Object, JSON, BigInt, console });
}

const viewer = loadViewerApi(VIEWER_PATH);
const measuredFaceBudgets = {};
for (const sp of ['umbrella', 'camel']) {
  for (const form of ['A', 'B']) {
    const row = {};
    for (let idx = 0; idx < viewer.STAGES.length; idx++) {
      const st = viewer.STAGES[idx];
      const m = viewer.buildStageMesh(sp, form, idx, false, false, false, 1);
      row[st.id] = m.counts.trunk + m.counts.limbs + m.counts.canopy;
    }
    measuredFaceBudgets[`${sp}_${form}`] = row;
  }
}

const SNAP = {
  _note: 'Approved Savanna Acacias V2 (Fixes 1–7, 12/12 check.js --days PASS). Face budgets live-measured directly from references/workshop/acacias/acacia_9_stages_viewer.html; game ports treeShape(species, form, seedNum, age, opts) directly from that page.',
  source_page: 'references/workshop/acacias/acacia_9_stages_viewer.html',
  measured_face_budgets: measuredFaceBudgets,
  blueprints: {}
};

for (const sp of ['umbrella', 'camel']) {
  for (const form of ['A', 'B']) {
    for (const seed of [1, 2, 3]) {
      const sk = viewer.buildSkeleton(sp, form, seed);
      const isUmb = sk.isUmb;
      const weightShare = isUmb ? (form === 'A' ? 0.70 : 0.30) : (form === 'A' ? 0.65 : 0.35);
      SNAP.blueprints[`${sp}_${form}_s${seed}`] = {
        species: sp,
        form,
        form_name: isUmb
          ? (form === 'A' ? 'Classic Serengeti Flat-Top' : 'Tall High-Fork Umbrella')
          : (form === 'A' ? 'Kalahari Broad Monarch' : 'Dry-Riverbed Cathedral Giant'),
        spawn_weight: weightShare,
        seed,
        height: round2(sk.height),
        crown_radius: round2(sk.crownR),
        fork_y: round2(sk.forkY),
        wind_az: round2(sk.windAz),
        fall_az: round2(sk.fallAz),
        trunk_radii: { base: sk.rBase, waist: sk.rMid, fork: sk.rTop },
        trunk_bezier: [roundPt(sk.tP0), roundPt(sk.tP1), roundPt(sk.tP2), roundPt(sk.tP3)],
        root_azimuths: sk.roots.map(rt => round2(rt.az)),
        primary_limbs: sk.branches.filter(b => b.tier === 0).map(b => ({
          primary_id: b.primaryId,
          az: round2(b.az),
          r_start: round2(b.r0),
          r_end: round2(b.r1),
          shed_break_t: round2(b.brk),
          steps_all: b.stepsAll,
          clip_step: b.clipStep,
          bezier: [roundPt(b.p0), roundPt(b.p1), roundPt(b.p2), roundPt(b.p3)]
        })),
        eyrie_goblet: {
          style: 'main_trunk_goblet_cradle',
          nest_cell: sk.nestCell,
          anchor: sk.eyrieAnchor,
          omit_central_shoot: true,
          clear_wood_column: { x: sk.nestCell[0], z: sk.nestCell[2], y_min: sk.nestCell[1], y_max: sk.nestCell[1] + 2 },
          clear_leaf_box: { center: sk.nestCell, half_xz: 1, height: 3 }
        },
        stages: viewer.STAGES.map(s => s.id)
      };
    }
  }
}

fs.mkdirSync(path.dirname(SNAP_PATH), { recursive: true });
fs.writeFileSync(SNAP_PATH, zlib.gzipSync(JSON.stringify(SNAP, null, 2)));
console.log(`Exported ${Object.keys(SNAP.blueprints).length} live-measured blueprints ->`, path.relative(ROOT, SNAP_PATH));
console.log('Live-measured face budgets (seed 1):');
for (const [k, v] of Object.entries(measuredFaceBudgets)) {
  console.log(`  ${k.padEnd(11)}`, Object.entries(v).map(([s, n]) => `${s}:${n}`).join('  '));
}
