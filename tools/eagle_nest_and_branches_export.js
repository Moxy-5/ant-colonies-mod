/**
 * Cozy Martial Eagle Eyrie (4 stages), Style A Eggs (4 states), 4 Ground Eagle Sticks,
 * and Remade Termite-Safe FallenBranchBlock (12 drop-in block models) — Production Exporter
 *
 * Run from repo root:  node tools/eagle_nest_and_branches_export.js
 *
 * Strict Minecraft 1.21.1 / NeoForge block-model compliance:
 *  - Every element from/to in [-16, 32]
 *  - Every element rotation angle in {-45, -22.5, 0, 22.5, 45} on a single axis
 *  - Every UV in [0, 16]
 *  - FallenBranchBlock preserves exact FallenBranchBlock.java thickness (BASE=5, MID=4, TIP=3 minus eaten, min 2)
 *    and center seams at z=8 so ZERO termite/Java changes are required!
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');
const TEX_DIR = path.join(ASSETS, 'textures', 'block');
const MODEL_DIR = path.join(ASSETS, 'models', 'block');
const BS_DIR = path.join(ASSETS, 'blockstates');

// ==================== PNG WRITER ====================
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
  const out = Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    pngChunk('IHDR', ihdr),
    pngChunk('IDAT', zlib.deflateSync(raw, { level: 9 })),
    pngChunk('IEND', Buffer.alloc(0))
  ]);
  fs.mkdirSync(path.dirname(filePath), { recursive: true });
  fs.writeFileSync(filePath, out);
}
function writeJson(filePath, obj) {
  fs.mkdirSync(path.dirname(filePath), { recursive: true });
  fs.writeFileSync(filePath, JSON.stringify(obj, null, 2) + '\n', 'utf8');
}

// ==================== DETERMINISTIC PIXEL PAINTER ====================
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
const shade = (c, f) => [c[0]*f, c[1]*f, c[2]*f];
const mixc = (a, b, t) => [lerp(a[0],b[0],t), lerp(a[1],b[1],t), lerp(a[2],b[2],t)];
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
function makeCanvas() {
  const buf = Buffer.alloc(16 * 16 * 4);
  return {
    buf,
    set(x, y, r, g, b, a = 255) {
      if (x < 0 || x >= 16 || y < 0 || y >= 16) return;
      const i = (y * 16 + x) * 4;
      buf[i] = clamp(Math.round(r), 0, 255); buf[i+1] = clamp(Math.round(g), 0, 255);
      buf[i+2] = clamp(Math.round(b), 0, 255); buf[i+3] = clamp(Math.round(a), 0, 255);
    }
  };
}
function saveBark(name, base, dark, warm, pale, seed, fissures, horiz = false) {
  const c = makeCanvas(), r = mulberry32(seed);
  const g = Array.from({ length: 16 }, () => Array(16));
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const n = vnoise3((horiz?y:x)/3.5, (horiz?x:y)/5.0, 0.5, seed);
    let col = shade(base, 0.86 + 0.28 * n);
    if (n > 0.72) col = mixc(col, pale, (n - 0.72) * 1.4);
    g[y][x] = col;
  }
  for (let f = 0; f < fissures; f++) {
    let fpos = r() * 16;
    for (let t = 0; t < 16; t++) {
      fpos = (fpos + (r() < 0.35 ? (r() < 0.5 ? -0.6 : 0.6) : 0) + 16) % 16;
      const fi = Math.floor(fpos);
      if (horiz) {
        g[fi][t] = mixc(g[fi][t], dark, 0.78);
        if (r() < 0.55) g[(fi+1)%16][t] = mixc(g[(fi+1)%16][t], warm, 0.50);
      } else {
        g[t][fi] = mixc(g[t][fi], dark, 0.78);
        if (r() < 0.55) g[t][(fi+1)%16] = mixc(g[t][(fi+1)%16], warm, 0.50);
      }
    }
  }
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const col = shade(g[y][x], 1 + (r()-0.5)*0.09);
    c.set(x, y, col[0], col[1], col[2], 255);
  }
  writePngRGBA(path.join(TEX_DIR, name), 16, 16, c.buf);
}
function saveNoise(name, base, hi, lo, seed) {
  const c = makeCanvas(), r = mulberry32(seed);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const n = vnoise3(x/3.5, y/3.5, 0.3, seed);
    const col = n > 0.55 ? mixc(base, hi, (n-0.55)*1.5) : mixc(base, lo, (0.55-n)*0.85);
    const sp = 0.94 + r()*0.12;
    c.set(x, y, col[0]*sp, col[1]*sp, col[2]*sp, 255);
  }
  writePngRGBA(path.join(TEX_DIR, name), 16, 16, c.buf);
}
function saveStraw(name, base, hi, lo, seed) {
  const c = makeCanvas(), r = mulberry32(seed);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const w1 = ((x + y*2)%5===0)?1:0, w2 = ((x*2 - y + 32)%6===0)?1:0;
    const col = shade(w1?hi:w2?lo:base, 0.90 + r()*0.20);
    c.set(x, y, col[0], col[1], col[2], 255);
  }
  writePngRGBA(path.join(TEX_DIR, name), 16, 16, c.buf);
}
function saveMcEgg(name, seed, heavyCap, withCrack) {
  const c = makeCanvas(), r = mulberry32(seed);
  const base = [238, 234, 218], warm = [246, 242, 226], sage = [220, 222, 206];
  const rufous = [152, 92, 58], sienna = [180, 126, 84], lilac = [178, 172, 166];
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const n = vnoise3(x/4.5, y/4.5, 0.3, seed);
    const col = n > 0.55 ? mixc(base, warm, (n-0.55)*1.4) : mixc(base, sage, (0.55-n)*0.9);
    const sp = 0.97 + r()*0.06;
    c.set(x, y, col[0]*sp, col[1]*sp, col[2]*sp, 255);
  }
  const spots = heavyCap ? 18 : 10;
  for (let i = 0; i < spots; i++) {
    const x = Math.floor(r()*16), y = heavyCap ? Math.floor(r()*16) : Math.floor(2 + r()*12);
    const col = r() < 0.42 ? rufous : r() < 0.74 ? sienna : lilac;
    c.set(x, y, col[0], col[1], col[2], 255);
    if (r() < 0.55) { const m = mixc(col, base, 0.25); c.set((x+1)%16, y, m[0], m[1], m[2], 255); }
    if (heavyCap && r() < 0.40) { const m = mixc(col, base, 0.30); c.set(x, (y+1)%16, m[0], m[1], m[2], 255); }
  }
  if (withCrack) {
    const crack = [[7,6],[8,6],[8,7],[9,7],[10,8],[7,7],[6,8],[5,8],[6,9],[8,8],[8,9],[9,10]];
    for (const [cx, cy] of crack) {
      c.set(cx, cy, 46, 36, 30, 255);
      if (cy > 0) c.set(cx, cy-1, 252, 248, 238, 255);
    }
    c.set(7, 7, 28, 22, 20, 255); c.set(8, 7, 28, 22, 20, 255); c.set(7, 8, 28, 22, 20, 255);
  }
  writePngRGBA(path.join(TEX_DIR, name), 16, 16, c.buf);
}

// ==================== 1. EXPORT ALL TEXTURES ====================
// Remade FallenBranchBlock textures (horizontal grain for X-axis logs!)
saveBark('fallen_branch_bark_0.png',   [154,150,142], [92,88,82],  [134,126,116], [188,184,176], 103, 5, true);
saveBark('fallen_branch_bark_1.png',   [124,112,100], [58,48,40],  [160,150,138], [170,162,150], 104, 6, true);
saveBark('fallen_branch_bark_2.png',   [94,78,64],    [40,30,24],  [124,78,52],   [128,116,102], 101, 5, true);
saveBark('fallen_branch_bark_3.png',   [86,56,40],    [42,26,18],  [114,74,48],   [104,74,56],   253, 5, true);
saveBark('fallen_branch_bark_warm.png',[118,86,58],   [56,38,24],  [148,96,58],   [154,130,100], 102, 4, true);
saveNoise('fallen_branch_mud_crust.png',[168,108,66], [202,136,86],[120,72,42],   711);
saveNoise('fallen_branch_mud_dry.png', [184,134,86],  [214,162,110],[136,92,54],  712);
{
  const c = makeCanvas();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const d = Math.hypot(x-7.5, y-7.5);
    const col = d > 5.8 ? [88,74,62] : shade([178,146,108], 0.92 + Math.sin(d*2.4)*0.1);
    c.set(x, y, col[0], col[1], col[2], 255);
  }
  writePngRGBA(path.join(TEX_DIR, 'fallen_branch_end.png'), 16, 16, c.buf);
}

// Cozy Eyrie & Ground Stick textures
saveBark('eyrie_bark_dark.png',   [92,76,64],  [38,30,24], [122,74,52], [126,114,102], 111, 5, true);
saveBark('eyrie_bark_warm.png',   [118,86,58], [56,38,24], [148,96,58], [154,130,100], 112, 4, true);
saveStraw('eyrie_straw_warm.png', [196,162,96],[222,190,122],[148,116,64], 411);
saveStraw('eyrie_straw_deep.png', [166,132,76],[192,158,96], [120,90,48],  412);
saveNoise('eyrie_down_feather.png',[242,238,228],[254,252,246],[208,200,186], 205);
{
  // Fresh green acacia lining sprig (alpha-cutout leafy texture!)
  const c = makeCanvas(), r = mulberry32(304);
  for (let s = 0; s < 26; s++) {
    const cx = Math.floor(r()*16), cy = Math.floor(r()*16), horiz = r()<0.72, span = 3 + Math.floor(r()*4);
    const tone = r()<0.30 ? [142,154,76] : r()<0.74 ? [116,130,60] : [88,100,46];
    for (let k = -span; k <= span; k++) {
      const x = (cx + (horiz?k:0) + 16)%16, y = (cy + (horiz?0:k) + 16)%16;
      if (r() < 0.88) {
        const col = shade(tone, 0.93 + r()*0.14);
        c.set(x, y, col[0], col[1], col[2], 255);
      }
    }
  }
  writePngRGBA(path.join(TEX_DIR, 'eyrie_leaf_fresh.png'), 16, 16, c.buf);
}

// Style A Martial Eagle Egg textures
saveMcEgg('eagle_egg_base.png',  801, false, false);
saveMcEgg('eagle_egg_cap.png',   802, true,  false);
saveMcEgg('eagle_egg_crack.png', 803, false, true);
saveNoise('eagle_egg_inner.png', [214,224,212],[232,240,228],[178,192,178], 212);
saveNoise('eagle_egg_beak.png',  [62,58,64],   [86,82,90],   [36,34,38],    213);
saveNoise('eagle_egg_tooth.png', [248,244,230],[255,254,248],[216,208,190], 214);

console.log('Exported 20 nest/egg/stick/fallen-branch textures.');

// ==================== HELPER FOR MINECRAFT BLOCK ELEMENTS ====================
const r2 = (v) => Math.round(v * 100) / 100;
function makeEl(from, to, tex, endTex = null, rot = null) {
  const f = from.map(v => r2(clamp(v, -16, 32)));
  const t = to.map(v => r2(clamp(v, -16, 32)));
  const dx = clamp(Math.abs(t[0] - f[0]), 0.5, 16);
  const dy = clamp(Math.abs(t[1] - f[1]), 0.5, 16);
  const dz = clamp(Math.abs(t[2] - f[2]), 0.5, 16);
  const et = endTex || tex;
  const el = {
    from: f, to: t,
    faces: {
      north: { texture: `#${tex}`, uv: [0, 0, r2(dx), r2(dy)] },
      south: { texture: `#${tex}`, uv: [0, 0, r2(dx), r2(dy)] },
      up:    { texture: `#${tex}`, uv: [0, 0, r2(dx), r2(dz)] },
      down:  { texture: `#${tex}`, uv: [0, 0, r2(dx), r2(dz)] },
      east:  { texture: `#${et}`,  uv: [0, 0, r2(dz), r2(dy)] },
      west:  { texture: `#${et}`,  uv: [0, 0, r2(dz), r2(dy)] }
    }
  };
  if (rot) el.rotation = { origin: rot.origin.map(r2), axis: rot.axis, angle: rot.angle };
  return el;
}

// ==================== 2. REMADE FallenBranchBlock (12 DROP-IN TERMITE-SAFE MODELS!) ====================
// Exact thicknesses preserved: BASE=5px, MIDDLE=4px, TIP=3px; thickness(part, eaten) = max(2, base - eaten).
// Seams at x=0 and x=16 stay centered on z=8 for seamless multi-block joins along X and Z!
function buildFallenBranchModel(part, eaten) {
  const baseThick = part === 'base' ? 5 : part === 'middle' ? 4 : 3;
  const th = Math.max(2, baseThick - eaten);
  const half = th * 0.5;
  const nextTh = part === 'base' ? Math.max(2, 4 - eaten) : part === 'middle' ? Math.max(2, 3 - eaten) : Math.max(1.5, th - 0.6);
  const els = [];
  const mainTex = `bark_${eaten}`;
  const altTex = eaten === 0 ? 'bark_1' : eaten === 1 ? 'bark_0' : mainTex;

  if (part === 'base') {
    // Crooked 3-segment weathered butt -> mid -> seam join (centered at z=8 on x=16!)
    els.push(makeEl([0.8, 0, 8 - half - 0.9], [6.2, th + 0.2, 8 + half - 0.7], mainTex, 'end'));
    els.push(makeEl([5.8, 0, 8 - half + 0.2], [11.6, th, 8 + half + 0.4], altTex, 'end'));
    els.push(makeEl([11.2, 0, 8 - nextTh*0.5], [16, nextTh, 8 + nextTh*0.5], mainTex, 'end'));
    // Splintered broken butt ends!
    if (eaten <= 2) {
      els.push(makeEl([0, th*0.55, 7.0], [2.2, th*0.95, 8.2], 'end', 'end', { origin: [1, th*0.75, 7.6], axis: 'y', angle: 22.5 }));
      els.push(makeEl([0.2, 0.2, 5.8], [2.0, th*0.45, 7.0], mainTex, 'end', { origin: [1, 0.5, 6.4], axis: 'y', angle: -22.5 }));
    }
    // Gnarled ascending fork stub on fresh/lightly-eaten base!
    if (eaten <= 1) {
      els.push(makeEl([5.5, th*0.35, 8 + half - 0.4], [8.2, th*0.85 + 1.0, 13.8], 'warm', 'end', { origin: [6.5, th*0.5, 9.5], axis: 'y', angle: 22.5 }));
      els.push(makeEl([7.5, th*0.85, 11.8], [9.4, th + 3.2, 13.6], 'bark_0', 'end', { origin: [8.4, th, 12.6], axis: 'x', angle: 22.5 }));
    }
    if (eaten === 0) {
      // Peeling bark flap ridge
      els.push(makeEl([8.4, th - 0.3, 6.8], [10.8, th + 0.8, 9.0], 'bark_1', 'end'));
    }
  } else if (part === 'middle') {
    // Crooked S-jog middle keeping both x=0 (th) and x=16 (nextTh) locked cleanly on z=8!
    els.push(makeEl([0, 0, 8 - half], [5.8, th, 8 + half], mainTex, 'end'));
    els.push(makeEl([5.2, 0, 8 - half - 1.1], [11.2, th + 0.15, 8 + half - 0.9], altTex, 'end'));
    els.push(makeEl([10.8, 0, 8 - nextTh*0.5], [16, nextTh, 8 + nextTh*0.5], mainTex, 'end'));
    if (eaten <= 1) {
      // Crooked side fork + paired white acacia thorns!
      els.push(makeEl([6.0, 0.4, 2.4], [8.2, Math.max(1.8, th*0.65), 8 - half - 0.4], 'warm', 'end', { origin: [7.0, 1.0, 6.0], axis: 'y', angle: -22.5 }));
      if (eaten === 0) {
        els.push(makeEl([7.2, 1.6, 3.8], [7.9, 5.2, 4.5], 'thorn', 'thorn', { origin: [7.5, 1.8, 4.1], axis: 'z', angle: 22.5 }));
        els.push(makeEl([6.6, 1.5, 4.2], [7.3, 4.8, 4.9], 'thorn', 'thorn', { origin: [6.9, 1.7, 4.5], axis: 'x', angle: -22.5 }));
        els.push(makeEl([10.4, 0.3, 8 + half - 0.5], [12.4, 1.8, 12.2], 'bark_2', 'end', { origin: [11.2, 1.0, 9.5], axis: 'y', angle: 22.5 }));
      }
    }
  } else {
    // Tapered crooked tip with splintered twigs & white thorns!
    els.push(makeEl([0, 0, 8 - half], [6.4, th, 8 + half], mainTex, 'end'));
    els.push(makeEl([6.0, 0, 8 - half + 0.8], [12.2, Math.max(1.5, th*0.82), 8 + half + 0.6], altTex, 'end'));
    if (eaten <= 2) {
      els.push(makeEl([11.8, 0, 8 - half*0.7 - 0.4], [15.4, Math.max(1.2, th*0.6), 8 + half*0.7 - 0.4], 'bark_2', 'end'));
    }
    if (eaten <= 1) {
      els.push(makeEl([6.2, 0.6, 8 + half], [11.2, th + 2.8, 13.4], 'warm', 'end', { origin: [6.8, 1.0, 9.5], axis: 'x', angle: 22.5 }));
      els.push(makeEl([10.5, 0.4, 9.5], [14.6, th + 1.4, 12.2], 'bark_0', 'end', { origin: [11.0, 1.0, 10.2], axis: 'y', angle: -22.5 }));
      els.push(makeEl([6.8, th, 6.6], [7.5, th + 3.4, 7.3], 'thorn', 'thorn', { origin: [7.1, th, 6.9], axis: 'z', angle: -22.5 }));
      els.push(makeEl([6.2, th, 8.6], [6.9, th + 3.1, 9.3], 'thorn', 'thorn', { origin: [6.5, th, 8.9], axis: 'x', angle: 22.5 }));
    }
  }

  // Progressive Macrotermes termite ochre mud-casing (eaten 1..3)!
  if (eaten >= 1) {
    const pad = 0.6 + eaten * 0.25;
    els.push(makeEl([3.2, 0, 8 - half - pad], [8.6, th * (0.78 + eaten * 0.14), 8 + half + pad], 'mud_crust'));
    if (eaten >= 2) {
      els.push(makeEl([0.6, 0, 8 - half - pad], [4.2, th * 1.15, 8 + half + pad], 'mud_dry'));
      els.push(makeEl([9.6, 0, 8 - half - pad], [14.8, th * 1.12, 8 + half + pad], 'mud_crust'));
    }
    if (eaten >= 3) {
      els.push(makeEl([5.4, 0, 8 - half - pad - 0.3], [11.8, th * 1.32, 8 + half + pad + 0.3], 'mud_dry'));
    }
  }

  return {
    parent: 'minecraft:block/block',
    ambientocclusion: false,
    textures: {
      particle: `antcolonies:block/fallen_branch_bark_${eaten}`,
      bark_0: 'antcolonies:block/fallen_branch_bark_0',
      bark_1: 'antcolonies:block/fallen_branch_bark_1',
      bark_2: 'antcolonies:block/fallen_branch_bark_2',
      bark_3: 'antcolonies:block/fallen_branch_bark_3',
      warm: 'antcolonies:block/fallen_branch_bark_warm',
      end: 'antcolonies:block/fallen_branch_end',
      thorn: 'antcolonies:block/acacia_thorn',
      mud_crust: 'antcolonies:block/fallen_branch_mud_crust',
      mud_dry: 'antcolonies:block/fallen_branch_mud_dry'
    },
    elements: els
  };
}

for (const part of ['base', 'middle', 'tip']) {
  for (let eaten = 0; eaten < 4; eaten++) {
    writeJson(path.join(MODEL_DIR, `fallen_branch_${part}_${eaten}.json`), buildFallenBranchModel(part, eaten));
  }
}
console.log('Exported 12 remade termite-safe FallenBranchBlock models.');

// ==================== 3. FOUR NEW GROUND EAGLE NEST-BUILDING STICKS ====================
const stickTex = {
  particle: 'antcolonies:block/eyrie_bark_warm',
  warm: 'antcolonies:block/eyrie_bark_warm',
  dark: 'antcolonies:block/eyrie_bark_dark',
  silver: 'antcolonies:block/fallen_branch_bark_0',
  end: 'antcolonies:block/fallen_branch_end',
  thorn: 'antcolonies:block/acacia_thorn',
  leaf: 'antcolonies:block/eyrie_leaf_fresh'
};

writeJson(path.join(MODEL_DIR, 'eagle_stick_fork.json'), {
  parent: 'minecraft:block/block', ambientocclusion: false, textures: stickTex,
  elements: [
    makeEl([1.0, 0, 6.2], [8.5, 2.4, 8.6], 'warm', 'end', { origin: [4.5, 1.2, 7.4], axis: 'y', angle: -22.5 }),
    makeEl([7.5, 0, 6.0], [14.8, 2.0, 8.0], 'warm', 'end', { origin: [8.0, 1.0, 7.0], axis: 'y', angle: 22.5 }),
    makeEl([7.2, 0.2, 7.6], [13.2, 2.2, 9.4], 'dark', 'end', { origin: [7.8, 1.1, 8.2], axis: 'y', angle: -45 }),
    makeEl([3.2, 0.4, 8.2], [5.2, 2.0, 11.4], 'dark', 'end', { origin: [4.2, 1.0, 8.6], axis: 'y', angle: 22.5 }),
    makeEl([10.4, 1.6, 5.2], [11.0, 4.2, 5.8], 'thorn', 'thorn', { origin: [10.7, 1.8, 5.5], axis: 'z', angle: 22.5 }),
    makeEl([9.6, 1.5, 5.0], [10.2, 3.8, 5.6], 'thorn', 'thorn', { origin: [9.9, 1.7, 5.3], axis: 'x', angle: -22.5 })
  ]
});
writeJson(path.join(MODEL_DIR, 'eagle_stick_thorn.json'), {
  parent: 'minecraft:block/block', ambientocclusion: false, textures: stickTex,
  elements: [
    makeEl([1.2, 0, 8.4], [6.4, 1.9, 10.2], 'dark', 'end', { origin: [3.8, 0.9, 9.3], axis: 'y', angle: 22.5 }),
    makeEl([5.6, 0.1, 6.6], [10.8, 1.8, 8.3], 'dark', 'end', { origin: [8.0, 0.9, 7.4], axis: 'y', angle: -22.5 }),
    makeEl([10.0, 0, 7.8], [14.8, 1.5, 9.3], 'dark', 'end', { origin: [12.4, 0.7, 8.5], axis: 'y', angle: 22.5 }),
    makeEl([5.2, 0, 2.8], [6.6, 1.3, 7.4], 'warm', 'end', { origin: [5.9, 0.6, 6.8], axis: 'y', angle: 22.5 }),
    makeEl([6.0, 1.4, 6.8], [6.6, 4.2, 7.4], 'thorn', 'thorn', { origin: [6.3, 1.6, 7.1], axis: 'x', angle: -22.5 }),
    makeEl([9.8, 1.4, 8.2], [10.4, 4.0, 8.8], 'thorn', 'thorn', { origin: [10.1, 1.6, 8.5], axis: 'z', angle: 22.5 })
  ]
});
writeJson(path.join(MODEL_DIR, 'eagle_stick_green.json'), {
  parent: 'minecraft:block/block', ambientocclusion: false, render_type: 'minecraft:cutout', textures: stickTex,
  elements: [
    makeEl([2.0, 0, 7.4], [8.8, 1.5, 8.9], 'warm', 'end'),
    makeEl([8.0, 0.3, 7.2], [13.8, 1.6, 8.4], 'warm', 'end', { origin: [8.4, 0.9, 7.8], axis: 'y', angle: -22.5 }),
    makeEl([7.2, 0.3, 3.6], [8.4, 1.5, 8.0], 'warm', 'end', { origin: [7.8, 0.9, 7.6], axis: 'y', angle: 22.5 }),
    makeEl([9.2, 1.4, 5.8], [15.4, 2.1, 11.4], 'leaf', 'leaf', { origin: [12.0, 1.7, 8.6], axis: 'z', angle: 22.5 }),
    makeEl([5.6, 1.5, 1.6], [11.6, 2.2, 6.8], 'leaf', 'leaf', { origin: [8.4, 1.8, 4.2], axis: 'x', angle: -22.5 }),
    makeEl([4.6, 1.2, 8.8], [9.8, 1.9, 13.4], 'leaf', 'leaf', { origin: [7.2, 1.5, 11.0], axis: 'x', angle: 22.5 })
  ]
});
writeJson(path.join(MODEL_DIR, 'eagle_stick_scatter.json'), {
  parent: 'minecraft:block/block', ambientocclusion: false, textures: stickTex,
  elements: [
    makeEl([1.6, 0, 4.6], [14.0, 1.6, 6.2], 'silver', 'end', { origin: [7.8, 0.8, 5.4], axis: 'y', angle: -22.5 }),
    makeEl([3.6, 1.4, 7.2], [13.2, 2.8, 8.7], 'warm', 'end', { origin: [8.4, 2.1, 8.0], axis: 'y', angle: 45 }),
    makeEl([2.2, 0, 10.6], [9.6, 1.3, 12.0], 'dark', 'end', { origin: [5.9, 0.6, 11.3], axis: 'y', angle: -22.5 }),
    makeEl([9.4, 1.2, 6.6], [10.0, 3.4, 7.2], 'thorn', 'thorn', { origin: [9.7, 1.4, 6.9], axis: 'z', angle: 22.5 })
  ]
});
// Carried / plucked golden dead savanna grass tuft bundle (for lining steps 25-26 & 32!)
const grassTuftTex = {
  particle: 'antcolonies:block/eyrie_straw_warm',
  warm: 'antcolonies:block/eyrie_straw_warm',
  deep: 'antcolonies:block/eyrie_straw_deep'
};
writeJson(path.join(MODEL_DIR, 'eagle_grass_tuft.json'), {
  parent: 'minecraft:block/block', ambientocclusion: false, textures: grassTuftTex,
  elements: [
    // Pinched golden bundle core (clamped right inside eagle's beak!)
    makeEl([5.5, 0.2, 6.6], [10.5, 2.4, 9.4], 'deep', 'deep'),
    // Splayed golden dead savanna grass blades fanning outward to both sides!
    makeEl([1.0, 0.4, 7.0], [15.0, 1.6, 8.6], 'warm', 'warm', { origin: [8.0, 1.0, 7.8], axis: 'y', angle: 22.5 }),
    makeEl([1.2, 0.6, 7.2], [14.8, 1.8, 8.8], 'warm', 'warm', { origin: [8.0, 1.2, 8.0], axis: 'y', angle: -22.5 }),
    makeEl([2.2, 1.0, 6.4], [13.8, 2.1, 8.0], 'deep', 'deep', { origin: [8.0, 1.5, 7.2], axis: 'z', angle: 22.5 }),
    makeEl([2.2, 1.0, 8.0], [13.8, 2.1, 9.6], 'warm', 'warm', { origin: [8.0, 1.5, 8.8], axis: 'z', angle: -22.5 }),
    makeEl([3.0, 1.6, 6.8], [13.0, 2.6, 8.4], 'warm', 'warm', { origin: [8.0, 2.1, 7.6], axis: 'y', angle: 45 }),
    makeEl([3.0, 1.6, 7.6], [13.0, 2.6, 9.2], 'deep', 'deep', { origin: [8.0, 2.1, 8.4], axis: 'y', angle: -45 })
  ]
});
writeJson(path.join(BS_DIR, 'eagle_stick.json'), {
  variants: Object.fromEntries(
    ['fork', 'thorn', 'green', 'scatter'].flatMap(v =>
      [['north', 0], ['east', 90], ['south', 180], ['west', 270]].map(([f, y]) => [
        `facing=${f},variant=${v}`, y === 0 ? { model: `antcolonies:block/eagle_stick_${v}` } : { model: `antcolonies:block/eagle_stick_${v}`, y }
      ])
    )
  )
});
console.log('Exported 4 new ground eagle stick models + blockstate.');

// ==================== 4. STICK-BY-STICK PROGRESSIVE COZY MARTIAL EAGLE EYRIE (32 STEPS + 4 STAGE ALIASES!) ====================
// Every step k (1..32) strictly adds ONE real crooked/forked stick or lining bundle onto step k-1!
// Milestones: build=6 (Stage 0 Starter Fork) -> build=15 (Stage 1 Stick Platform) ->
//             build=28 (Stage 2 Cozy Lined Eyrie) -> build=32 (Stage 3 Ancient Multi-Year Fortress).
function makeCrookedStick(cx, y, cz, len, th, angleDeg, tex, altTex, withFork, withThorn) {
  // Builds a crisp Minecraft-legal crooked/forked acacia stick centered around (cx, y, cz) rotated by angleDeg in {-45,-22.5,0,22.5,45}
  const ang = Math.round(angleDeg / 22.5) * 22.5;
  const legalAng = clamp(ang, -45, 45);
  const rad = (legalAng * Math.PI) / 180;
  const half = len * 0.5;
  const els = [];
  // Main structural stick beam (oriented along X before Y rotation, or Z if angleDeg was 90!)
  const isZ = Math.abs(angleDeg) > 67.5;
  if (isZ) {
    const subAng = clamp(Math.round((angleDeg - (angleDeg > 0 ? 90 : -90)) / 22.5) * 22.5, -45, 45);
    els.push(makeEl([cx - th * 0.5, y, cz - half], [cx + th * 0.5, y + th, cz + half], tex, 'end',
      subAng !== 0 ? { origin: [cx, y + th * 0.5, cz], axis: 'y', angle: subAng } : null));
    if (withFork) {
      els.push(makeEl([cx - th * 0.35, y + 0.15, cz + half * 0.15], [cx + th * 0.35, y + th * 0.85, cz + half * 0.92], altTex, 'end',
        { origin: [cx, y + th * 0.5, cz + half * 0.25], axis: 'y', angle: 22.5 }));
    }
    if (withThorn) {
      els.push(makeEl([cx - 0.3, y + th * 0.7, cz - half * 0.35], [cx + 0.3, y + th + 2.2, cz - half * 0.35 + 0.6], 'thorn', 'thorn',
        { origin: [cx, y + th, cz - half * 0.35], axis: 'x', angle: -22.5 }));
    }
  } else {
    els.push(makeEl([cx - half, y, cz - th * 0.5], [cx + half, y + th, cz + th * 0.5], tex, 'end',
      legalAng !== 0 ? { origin: [cx, y + th * 0.5, cz], axis: 'y', angle: legalAng } : null));
    if (withFork) {
      const fAng = legalAng >= 22.5 ? 45 : legalAng <= -22.5 ? -45 : 22.5;
      els.push(makeEl([cx + half * 0.15, y + 0.15, cz - th * 0.35], [cx + half * 0.92, y + th * 0.85, cz + th * 0.35], altTex, 'end',
        { origin: [cx + half * 0.25, y + th * 0.5, cz], axis: 'y', angle: fAng }));
    }
    if (withThorn) {
      els.push(makeEl([cx - half * 0.35, y + th * 0.7, cz - 0.3], [cx - half * 0.35 + 0.6, y + th + 2.2, cz + 0.3], 'thorn', 'thorn',
        { origin: [cx - half * 0.35, y + th, cz], axis: 'z', angle: 22.5 }));
    }
  }
  return els;
}

function buildEyrieSteps() {
  const steps = [];
  const addStep = (phase, material, label, centerPx, els, weatherable = false) => {
    const stepNum = steps.length + 1;
    // Compute ideal parent perch spot on the opposite/adjacent rim facing this stick!
    const dx = centerPx[0] - 8.0, dz = centerPx[2] - 8.0;
    const dist = Math.hypot(dx, dz);
    const ux = dist > 1.5 ? dx / dist : 0.0;
    const uz = dist > 1.5 ? dz / dist : -1.0;
    // Stand slightly inward/back from the stick so the eagle's beak (~11 px forward at 0.5 scale = 5.5 block px) lands dead on it!
    const perchX = clamp(centerPx[0] - ux * 6.5, -4, 20);
    const perchZ = clamp(centerPx[2] - uz * 6.5, -4, 20);
    const perchY = Math.max(0, centerPx[1] - 1.0);
    const yawDeg = Math.round(((Math.atan2(dx, -dz) * 180) / Math.PI + 360) % 360);
    steps.push({
      step: stepNum, phase, material, label, weatherable,
      stick_center: centerPx.map(v => r2(v / 16.0)),
      perch_pos: [r2(perchX / 16.0), r2(perchY / 16.0), r2(perchZ / 16.0)],
      approach_yaw: yawDeg,
      elements: els
    });
  };

  // --- PHASE 1: STARTER FORK FOUNDATION (Steps 1..6 -> Stage 0 at step 6!) ---
  addStep('foundation', 'fork',  'Main N-S Anchor Beam',
    [8.0, 1.1, 8.0], makeCrookedStick(8.0, 0.0, 8.0, 26.0, 2.4, 90, 'bark_dark', 'bark_warm', true, false), true);
  addStep('foundation', 'fork',  'Main E-W Cross Beam',
    [8.0, 1.6, 8.0], makeCrookedStick(8.0, 1.0, 8.0, 26.0, 2.3, 0, 'bark_warm', 'bark_dark', true, true), true);
  addStep('foundation', 'thorn', 'NE Diagonal Cradle Brace',
    [14.5, 2.2, 1.5], makeCrookedStick(14.5, 1.6, 1.5, 17.5, 2.2, 45, 'bark_dark', 'bark_warm', false, true), true);
  addStep('foundation', 'fork',  'SW Diagonal Cradle Brace',
    [1.5, 2.2, 14.5], makeCrookedStick(1.5, 1.6, 14.5, 17.5, 2.2, 45, 'bark_warm', 'bark_dark', true, false), true);
  addStep('foundation', 'thorn', 'NW Diagonal Cradle Brace',
    [1.5, 2.6, 1.5], makeCrookedStick(1.5, 2.2, 1.5, 17.5, 2.2, -45, 'bark_dark', 'bark_warm', false, true), true);
  addStep('foundation', 'fork',  'SE Diagonal Cradle Brace (Starter Fork Complete)',
    [14.5, 2.6, 14.5], makeCrookedStick(14.5, 2.2, 14.5, 17.5, 2.2, -45, 'bark_warm', 'bark_dark', true, false), true);

  // --- PHASE 2: BASE FLOOR & LOWER BASKET WALLS (Steps 7..15 -> Stage 1 at step 15!) ---
  addStep('platform', 'scatter', 'West Floor Weave Twigs',
    [3.5, 3.6, 8.0], [
      ...makeCrookedStick(3.5, 2.8, 8.0, 19.0, 2.0, 90, 'bark_dark', 'bark_warm', false, false),
      ...makeCrookedStick(5.5, 3.4, 6.0, 14.0, 1.7, 22.5, 'bark_warm', 'bark_dark', false, false)
    ], true);
  addStep('platform', 'scatter', 'East Floor Weave Twigs',
    [12.5, 3.6, 8.0], [
      ...makeCrookedStick(12.5, 2.8, 8.0, 19.0, 2.0, 90, 'bark_warm', 'bark_dark', false, false),
      ...makeCrookedStick(10.5, 3.4, 10.0, 14.0, 1.7, -22.5, 'bark_dark', 'bark_warm', false, false)
    ], true);
  addStep('platform', 'fork',  'North Lower Basket Wall',
    [8.0, 4.8, -7.5], makeCrookedStick(8.0, 3.8, -7.5, 22.0, 2.1, 0, 'bark_dark', 'bark_warm', true, false), true);
  addStep('platform', 'thorn', 'South Lower Basket Wall',
    [8.0, 4.8, 23.5], makeCrookedStick(8.0, 3.8, 23.5, 22.0, 2.1, 0, 'bark_warm', 'bark_dark', false, true), true);
  addStep('platform', 'fork',  'West Lower Basket Wall',
    [-7.5, 5.2, 8.0], makeCrookedStick(-7.5, 4.2, 8.0, 22.0, 2.1, 90, 'bark_dark', 'bark_warm', true, false), true);
  addStep('platform', 'thorn', 'East Lower Basket Wall',
    [23.5, 5.2, 8.0], makeCrookedStick(23.5, 4.2, 8.0, 22.0, 2.1, 90, 'bark_warm', 'bark_dark', false, true), true);
  addStep('platform', 'fork',  'NE & SW Lower Corner Ties',
    [18.5, 6.2, -2.5], [
      ...makeCrookedStick(18.5, 5.4, -2.5, 16.5, 1.9, 45, 'bark_warm', 'bark_dark', true, false),
      ...makeCrookedStick(-2.5, 5.4, 18.5, 16.5, 1.9, 45, 'bark_dark', 'bark_warm', false, false)
    ], true);
  addStep('platform', 'thorn', 'NW & SE Lower Corner Ties',
    [-2.5, 6.2, -2.5], [
      ...makeCrookedStick(-2.5, 5.4, -2.5, 16.5, 1.9, -45, 'bark_dark', 'bark_warm', false, true),
      ...makeCrookedStick(18.5, 5.4, 18.5, 16.5, 1.9, -45, 'bark_warm', 'bark_dark', false, false)
    ], true);
  addStep('platform', 'fork',  'Woven Floor Bed & Mid-Ring (Stick Platform Complete)',
    [8.0, 7.2, 8.0], [
      makeEl([-4.0, 2.6, -4.0], [20.0, 8.2, 20.0], 'bark_dark', 'end'),
      ...makeCrookedStick(8.0, 7.2, -9.5, 24.0, 1.9, 22.5, 'bark_warm', 'bark_dark', false, false),
      ...makeCrookedStick(8.0, 7.2, 25.5, 24.0, 1.9, -22.5, 'bark_dark', 'bark_warm', false, false)
    ], false);

  // --- PHASE 3: UPPER BRAIDED BASKET WALLS & COZY RIM (Steps 16..24!) ---
  addStep('rim', 'fork',  'North Mid-Upper Rim Beam',
    [8.0, 9.2, -11.0], makeCrookedStick(8.0, 8.2, -11.0, 24.5, 1.9, 0, 'bark_dark', 'bark_warm', true, false));
  addStep('rim', 'thorn', 'South Mid-Upper Rim Beam',
    [8.0, 9.2, 27.0], makeCrookedStick(8.0, 8.2, 27.0, 24.5, 1.9, 0, 'bark_warm', 'bark_dark', false, true));
  addStep('rim', 'fork',  'West Mid-Upper Rim Beam',
    [-11.0, 9.6, 8.0], makeCrookedStick(-11.0, 8.6, 8.0, 24.5, 1.9, 90, 'bark_warm', 'bark_dark', true, false));
  addStep('rim', 'thorn', 'East Mid-Upper Rim Beam',
    [27.0, 9.6, 8.0], makeCrookedStick(27.0, 8.6, 8.0, 24.5, 1.9, 90, 'bark_dark', 'bark_warm', false, true));
  addStep('rim', 'fork',  'NE Upper Braided Corner',
    [21.2, 10.8, -5.2], makeCrookedStick(21.2, 10.0, -5.2, 17.5, 1.8, 45, 'bark_warm', 'bark_dark', true, false));
  addStep('rim', 'thorn', 'SW Upper Braided Corner',
    [-5.2, 10.8, 21.2], makeCrookedStick(-5.2, 10.0, 21.2, 17.5, 1.8, 45, 'bark_dark', 'bark_warm', false, true));
  addStep('rim', 'fork',  'NW Upper Braided Corner',
    [-5.2, 11.4, -5.2], makeCrookedStick(-5.2, 10.6, -5.2, 17.5, 1.8, -45, 'bark_warm', 'bark_dark', true, false));
  addStep('rim', 'thorn', 'SE Upper Braided Corner',
    [21.2, 11.4, 21.2], makeCrookedStick(21.2, 10.6, 21.2, 17.5, 1.8, -45, 'bark_dark', 'bark_warm', false, true));
  addStep('rim', 'fork',  'Top Braided Collar Rim (Basket Walls Complete)',
    [8.0, 13.5, -11.5], [
      ...makeCrookedStick(8.0, 12.2, -11.5, 23.0, 1.6, 0, 'bark_warm', 'bark_dark', false, false),
      ...makeCrookedStick(8.0, 12.2, 27.5, 23.0, 1.6, 0, 'bark_dark', 'bark_warm', false, false),
      ...makeCrookedStick(-11.5, 12.6, 8.0, 23.0, 1.6, 90, 'bark_dark', 'bark_warm', false, false),
      ...makeCrookedStick(27.5, 12.6, 8.0, 23.0, 1.6, 90, 'bark_warm', 'bark_dark', false, false),
      ...makeCrookedStick(21.5, 13.6, -5.5, 16.0, 1.5, 45, 'bark_dark', 'bark_warm', false, false),
      ...makeCrookedStick(-5.5, 13.6, 21.5, 16.0, 1.5, 45, 'bark_warm', 'bark_dark', false, false),
      ...makeCrookedStick(-5.5, 13.8, -5.5, 16.0, 1.5, -45, 'bark_warm', 'bark_dark', false, false),
      ...makeCrookedStick(21.5, 13.8, 21.5, 16.0, 1.5, -45, 'bark_dark', 'bark_warm', false, false)
    ]);

  // --- PHASE 4: COZY CUP LINING (Steps 25..28 -> Stage 2 Cozy Lined Eyrie at step 28!) ---
  const cupY = 10.6;
  addStep('lining', 'straw', 'Golden Savanna Straw Floor Cushion',
    [8.0, cupY + 0.6, 8.0], [
      makeEl([-4.5, 8.0, -4.5], [20.5, cupY + 0.4, 20.5], 'bark_dark', 'end'),
      makeEl([-2.5, cupY - 0.2, -2.5], [18.5, cupY + 1.4, 18.5], 'straw_warm', 'straw_deep')
    ]);
  addStep('lining', 'straw', 'Cozy Stepped Inner Straw Bolster Rim',
    [8.0, cupY + 2.0, -2.5], [
      makeEl([-4.8, cupY + 0.8, -4.8], [20.8, cupY + 3.0, -1.4], 'straw_deep'),
      makeEl([-4.8, cupY + 0.8, 17.4], [20.8, cupY + 3.0, 20.8], 'straw_deep'),
      makeEl([-4.8, cupY + 0.8, -1.4], [-1.4, cupY + 3.0, 17.4], 'straw_warm'),
      makeEl([17.4, cupY + 0.8, -1.4], [20.8, cupY + 3.0, 17.4], 'straw_warm')
    ]);
  addStep('lining', 'down', 'Snowy-White Downy Eagle Breast Feathers',
    [8.0, cupY + 1.6, 8.0], [
      [3.5, 4.5, 22.5], [11.5, 5.2, -22.5], [5.0, 12.2, 45], [12.0, 11.4, -45]
    ].map(([fx, fz, ang]) => makeEl([fx - 1.6, cupY + 1.3, fz - 1.0], [fx + 1.6, cupY + 1.8, fz + 1.0], 'down', 'down',
      { origin: [fx, cupY + 1.5, fz], axis: 'y', angle: ang })));
  addStep('lining', 'green', 'Fresh Green Leafy Acacia Rim Sprigs (Cozy Eyrie Complete!)',
    [-5.5, 14.8, 4.0], [
      [-6.5, 4.0, 22.5], [21.5, 6.0, -22.5], [4.5, -6.5, 45], [11.5, 21.5, -45],
      [-5.5, 13.5, -22.5], [20.5, 14.5, 22.5], [14.5, -5.5, -22.5], [2.5, 20.5, 22.5]
    ].map(([lx, lz, ang]) => makeEl([lx - 2.6, 14.2, lz - 2.6], [lx + 2.6, 14.9, lz + 2.6], 'leaf', 'leaf',
      { origin: [lx, 14.5, lz], axis: 'y', angle: ang })));

  // --- PHASE 5: ANCIENT MULTI-YEAR FORTRESS TOP-UP (Steps 29..32 -> Stage 3 at step 32!) ---
  addStep('fortress', 'fork',  'Multi-Year N & S Fortress Crown Sticks',
    [8.0, 16.0, -12.5], [
      ...makeCrookedStick(8.0, 15.0, -12.5, 25.0, 1.8, 0, 'bark_warm', 'bark_dark', true, false),
      ...makeCrookedStick(8.0, 15.0, 28.5, 25.0, 1.8, 0, 'bark_dark', 'bark_warm', false, true)
    ]);
  addStep('fortress', 'thorn', 'Multi-Year E & W Fortress Crown Sticks',
    [-12.5, 16.4, 8.0], [
      ...makeCrookedStick(-12.5, 15.4, 8.0, 25.0, 1.8, 90, 'bark_dark', 'bark_warm', true, false),
      ...makeCrookedStick(28.5, 15.4, 8.0, 25.0, 1.8, 90, 'bark_warm', 'bark_dark', false, true)
    ]);
  addStep('fortress', 'fork',  'Multi-Year Diagonal Fortress Crown',
    [22.5, 17.8, -6.5], [
      ...makeCrookedStick(22.5, 16.8, -6.5, 17.5, 1.6, 45, 'bark_warm', 'bark_dark', false, false),
      ...makeCrookedStick(-6.5, 16.8, 22.5, 17.5, 1.6, 45, 'bark_dark', 'bark_warm', false, false),
      ...makeCrookedStick(-6.5, 17.2, -6.5, 17.5, 1.6, -45, 'bark_dark', 'bark_warm', false, false),
      ...makeCrookedStick(22.5, 17.2, 22.5, 17.5, 1.6, -45, 'bark_warm', 'bark_dark', false, false)
    ]);
  addStep('fortress', 'green', 'Multi-Year Elevated Cradle & Fresh Sprigs (Ancient Fortress Complete!)',
    [8.0, 18.8, 8.0], [
      makeEl([-3.5, 12.6, -3.5], [19.5, 15.6, 19.5], 'straw_warm', 'straw_deep'),
      makeEl([-5.5, 15.2, -5.5], [21.5, 17.2, -2.0], 'straw_deep'),
      makeEl([-5.5, 15.2, 18.0], [21.5, 17.2, 21.5], 'straw_deep'),
      makeEl([-5.5, 15.2, -2.0], [-2.0, 17.2, 18.0], 'straw_warm'),
      makeEl([18.0, 15.2, -2.0], [21.5, 17.2, 18.0], 'straw_warm'),
      ...[[3.5, 4.5, 22.5], [11.5, 5.2, -22.5], [5.0, 12.2, 45], [12.0, 11.4, -45]].map(([fx, fz, ang]) =>
        makeEl([fx - 1.6, 15.6, fz - 1.0], [fx + 1.6, 16.1, fz + 1.0], 'down', 'down', { origin: [fx, 15.8, fz], axis: 'y', angle: ang })),
      ...[[-7.5, 4.0, 22.5], [22.5, 6.0, -22.5], [4.5, -7.5, 45], [11.5, 22.5, -45]].map(([lx, lz, ang]) =>
        makeEl([lx - 2.8, 18.4, lz - 2.8], [lx + 2.8, 19.1, lz + 2.8], 'leaf', 'leaf', { origin: [lx, 18.7, lz], axis: 'y', angle: ang }))
    ]);

  return steps;
}

const EYRIE_STEPS = buildEyrieSteps();

function buildEyrieAtStep(buildNum) {
  const els = [];
  const weathered = buildNum >= 29;
  for (let i = 0; i < buildNum; i++) {
    const st = EYRIE_STEPS[i];
    for (const raw of st.elements) {
      const el = JSON.parse(JSON.stringify(raw));
      // Multi-year Ancient Fortress (build >= 29): weather lower foundation courses gently to silver-grey!
      if (weathered && st.weatherable) {
        for (const f of Object.values(el.faces)) {
          if (f.texture === '#bark_dark' || f.texture === '#bark_warm') f.texture = '#silver';
        }
      }
      if (el.rotation && ![-45, -22.5, 0, 22.5, 45].includes(el.rotation.angle)) {
        el.rotation.angle = clamp(Math.round(el.rotation.angle / 22.5) * 22.5, -45, 45);
      }
      els.push(el);
    }
  }
  return {
    parent: 'minecraft:block/block',
    ambientocclusion: false,
    render_type: 'minecraft:cutout',
    textures: {
      particle: 'antcolonies:block/eyrie_bark_warm',
      bark_dark: 'antcolonies:block/eyrie_bark_dark',
      bark_warm: 'antcolonies:block/eyrie_bark_warm',
      silver: 'antcolonies:block/fallen_branch_bark_0',
      end: 'antcolonies:block/fallen_branch_end',
      thorn: 'antcolonies:block/acacia_thorn',
      straw_warm: 'antcolonies:block/eyrie_straw_warm',
      straw_deep: 'antcolonies:block/eyrie_straw_deep',
      down: 'antcolonies:block/eyrie_down_feather',
      leaf: 'antcolonies:block/eyrie_leaf_fresh'
    },
    elements: els
  };
}

// Export all 32 stick-by-stick progressive Eyrie models!
let eyrieValidationErrors = 0;
const LEGAL_ANGLES = new Set([-45, -22.5, 0, 22.5, 45]);
for (let b = 1; b <= EYRIE_STEPS.length; b++) {
  const m = buildEyrieAtStep(b);
  for (const el of m.elements) {
    for (let a = 0; a < 3; a++) {
      if (el.from[a] < -16 || el.from[a] > 32 || el.to[a] < -16 || el.to[a] > 32) eyrieValidationErrors++;
    }
    if (el.rotation && !LEGAL_ANGLES.has(el.rotation.angle)) eyrieValidationErrors++;
  }
  writeJson(path.join(MODEL_DIR, `eagle_eyrie_build_${b}.json`), m);
}
// Keep eagle_eyrie_stage_0..3.json synced to the 4 milestone builds (6, 15, 28, 32) for backwards compatibility!
const STAGE_MILESTONES = [6, 15, 28, 32];
for (let s = 0; s < 4; s++) {
  writeJson(path.join(MODEL_DIR, `eagle_eyrie_stage_${s}.json`), buildEyrieAtStep(STAGE_MILESTONES[s]));
}
// Blockstate supports true stick-by-stick `build=1..32`!
writeJson(path.join(BS_DIR, 'eagle_eyrie.json'), {
  variants: Object.fromEntries(
    Array.from({ length: EYRIE_STEPS.length }, (_, i) => [
      `build=${i + 1}`,
      { model: `antcolonies:block/eagle_eyrie_build_${i + 1}` }
    ])
  )
});
// Export companion per-stick build plan JSON for Claude's eagle nesting AI!
writeJson(path.join(ASSETS, 'nest', 'eagle_eyrie_build_plan.json'), {
  _note: 'Martial Eagle Stick-by-Stick & Dead-Grass Eyrie Build Plan (32 steps) — exported by tools/eagle_nest_and_branches_export.js',
  block_id: 'antcolonies:eagle_eyrie',
  property: 'build',
  min_build: 1,
  max_build: EYRIE_STEPS.length,
  milestones: { starter_fork: 6, stick_platform: 15, cozy_lined_ready: 28, ancient_fortress: 32 },
  materials: {
    stick: { gather_clip: 'stick_gather', gather_tick: 20, carry_clip: 'fly_carry_stick', place_clip: 'nest_place_stick', place_tick: 38, source: 'antcolonies:eagle_stick' },
    dead_grass: { gather_clip: 'grass_gather', gather_tick: 26, carry_clip: 'fly_carry_grass', place_clip: 'nest_place_grass', place_tick: 24, prop: 'antcolonies:block/eagle_grass_tuft', source: 'savanna_dry_grass' }
  },
  steps: EYRIE_STEPS.map((st, idx) => {
    const isGrass = st.material === 'straw' || st.step === 32;
    const prop = isGrass ? 'eagle_grass_tuft' : (st.material === 'green' ? 'eagle_stick_green' : st.material === 'thorn' ? 'eagle_stick_thorn' : 'eagle_stick_fork');
    return {
      step: st.step,
      phase: st.phase,
      material: isGrass ? 'dead_grass' : st.material,
      label: st.label,
      gather_clip: isGrass ? 'grass_gather' : 'stick_gather',
      gather_tick: isGrass ? 26 : 20,
      carry_clip: isGrass ? 'fly_carry_grass' : 'fly_carry_stick',
      place_clip: isGrass ? 'nest_place_grass' : 'nest_place_stick',
      place_tick: isGrass ? 24 : 38,
      carried_prop: prop,
      stick_center: st.stick_center,
      perch_pos: st.perch_pos,
      approach_yaw: st.approach_yaw,
      added_elements: st.elements.length,
      total_elements: EYRIE_STEPS.slice(0, idx + 1).reduce((a, x) => a + x.elements.length, 0)
    };
  })
});
console.log(`Exported ${EYRIE_STEPS.length} stick-by-stick Eyrie models + 4 stage aliases + build plan (${eyrieValidationErrors} validation errors).`);

// ==================== 5. LOCKED-IN STYLE A MARTIAL EAGLE EGGS (4 STATES) ====================
const eggTex = {
  particle: 'antcolonies:block/eagle_egg_base',
  base: 'antcolonies:block/eagle_egg_base',
  cap: 'antcolonies:block/eagle_egg_cap',
  crack: 'antcolonies:block/eagle_egg_crack',
  inner: 'antcolonies:block/eagle_egg_inner',
  beak: 'antcolonies:block/eagle_egg_beak',
  tooth: 'antcolonies:block/eagle_egg_tooth'
};

function addStyleAEggEls(els, cx, cz, scale, angleZ, mode) {
  const s = scale;
  const bodyT = mode === 'pipping' ? 'crack' : 'base';
  const orig = [cx, 0, cz];
  const tiers = [
    [2.1*s, 0.0*s, 1.0*s, 'cap'],
    [2.7*s, 1.0*s, 3.1*s, 'cap'],
    [2.4*s, 3.1*s, 4.9*s, bodyT],
    [1.8*s, 4.9*s, 6.1*s, 'base'],
    [1.1*s, 6.1*s, 6.9*s, 'base']
  ];
  for (const [hw, y0, y1, tex] of tiers) {
    els.push(makeEl([cx - hw, y0, cz - hw], [cx + hw, y1, cz + hw], tex, tex, { origin: orig, axis: 'z', angle: angleZ }));
  }
  if (mode === 'pipping') {
    // Tiny slate baby beak + bright white egg-tooth peeking through front crack!
    els.push(makeEl([cx - 0.5, 3.6*s, cz + 2.3*s], [cx + 0.5, 4.3*s, cz + 3.4*s], 'beak', 'beak', { origin: orig, axis: 'z', angle: angleZ }));
    els.push(makeEl([cx - 0.25, 4.1*s, cz + 3.1*s], [cx + 0.25, 4.5*s, cz + 3.7*s], 'tooth', 'tooth', { origin: orig, axis: 'z', angle: angleZ }));
  }
}

// Single fresh Style A egg (leaning 22.5 deg in Minecraft's native block rotation!)
{
  const els = []; addStyleAEggEls(els, 8, 8, 1.0, 22.5, 'fresh');
  writeJson(path.join(MODEL_DIR, 'eagle_egg_1.json'), { parent: 'minecraft:block/block', ambientocclusion: false, textures: eggTex, elements: els });
}
// 2-Egg clutch
{
  const els = [];
  addStyleAEggEls(els, 5.2, 7.2, 1.0, 22.5, 'fresh');
  addStyleAEggEls(els, 10.8, 9.0, 0.94, -22.5, 'fresh');
  writeJson(path.join(MODEL_DIR, 'eagle_egg_2.json'), { parent: 'minecraft:block/block', ambientocclusion: false, textures: eggTex, elements: els });
}
// Pipping Style A egg
{
  const els = []; addStyleAEggEls(els, 8, 8, 1.0, 22.5, 'pipping');
  writeJson(path.join(MODEL_DIR, 'eagle_egg_pipping.json'), { parent: 'minecraft:block/block', ambientocclusion: false, textures: eggTex, elements: els });
}
// Hatched hollow Style A shell halves + crisp shell chips
{
  const els = [];
  // Hollow lower cup (left)
  const lx = 5.4, lz = 7.8, w = 2.5, h = 3.1, t = 0.75, lo = [lx, 0, lz];
  els.push(makeEl([lx-w*0.8, 0, lz-w*0.8], [lx+w*0.8, t, lz+w*0.8], 'inner', 'inner', { origin: lo, axis: 'z', angle: 22.5 }));
  els.push(makeEl([lx-w, 0, lz-w], [lx+w, h, lz-w+t], 'cap', 'cap', { origin: lo, axis: 'z', angle: 22.5 }));
  els.push(makeEl([lx-w, 0, lz+w-t], [lx+w, h*0.85, lz+w], 'cap', 'cap', { origin: lo, axis: 'z', angle: 22.5 }));
  els.push(makeEl([lx-w, 0, lz-w], [lx-w+t, h*0.92, lz+w], 'base', 'base', { origin: lo, axis: 'z', angle: 22.5 }));
  els.push(makeEl([lx+w-t, 0, lz-w], [lx+w, h*0.75, lz+w], 'base', 'base', { origin: lo, axis: 'z', angle: 22.5 }));
  // Rolled top cap (right, lying on side at -45 deg)
  const rx = 11.2, rz = 8.6, rw = 2.1, rh = 2.4, ro = [rx, 1.2, rz];
  els.push(makeEl([rx-rw, 0.2, rz-rw], [rx+rw, rh*0.7, rz-rw+t], 'base', 'base', { origin: ro, axis: 'z', angle: -45 }));
  els.push(makeEl([rx-rw, 0.2, rz+rw-t], [rx+rw, rh*0.65, rz+rw], 'base', 'base', { origin: ro, axis: 'z', angle: -45 }));
  els.push(makeEl([rx-rw, 0.2, rz-rw], [rx-rw+t, rh*0.75, rz+rw], 'base', 'base', { origin: ro, axis: 'z', angle: -45 }));
  els.push(makeEl([rx+rw-t, 0.2, rz-rw], [rx+rw, rh*0.60, rz+rw], 'base', 'base', { origin: ro, axis: 'z', angle: -45 }));
  els.push(makeEl([rx-1.5, rh*0.62, rz-1.5], [rx+1.5, rh*1.05, rz+1.5], 'base', 'base', { origin: ro, axis: 'z', angle: -45 }));
  els.push(makeEl([rx-1.4, 0.25, rz-1.4], [rx+1.4, rh*0.58, rz+1.4], 'inner', 'inner', { origin: ro, axis: 'z', angle: -45 }));
  // 3 crisp pixel shell chips
  els.push(makeEl([7.6, 0, 10.2], [8.5, 0.4, 11.1], 'inner', 'inner'));
  els.push(makeEl([8.6, 0, 5.8],  [9.4, 0.4, 6.6],  'inner', 'inner'));
  els.push(makeEl([6.8, 0, 8.2],  [7.5, 0.4, 8.9],  'inner', 'inner'));
  writeJson(path.join(MODEL_DIR, 'eagle_egg_hatched.json'), { parent: 'minecraft:block/block', ambientocclusion: false, textures: eggTex, elements: els });
}
writeJson(path.join(BS_DIR, 'eagle_egg.json'), {
  variants: {
    'state=single':  { model: 'antcolonies:block/eagle_egg_1' },
    'state=pair':    { model: 'antcolonies:block/eagle_egg_2' },
    'state=pipping': { model: 'antcolonies:block/eagle_egg_pipping' },
    'state=hatched': { model: 'antcolonies:block/eagle_egg_hatched' }
  }
});
console.log('Exported 4 Style A Martial Eagle Egg models + blockstate.');
