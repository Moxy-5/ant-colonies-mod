/**
 * Martial Eagle Chicks (Stage 1 Downy Hatchling & Stage 2 Patchy Brancher) —
 * Production GeckoLib .geo.json, 256x256 crisp pixel-art .png, .animation.json & body_plans Exporter
 *
 * Run from repo root:  node tools/martial_eagle_chick_export.js
 *
 * Scale: 0.50 (32 px = 1 block, matching adult martial_eagle.geo.json!)
 *  - Stage 1 (martial_eagle_hatchling): ~14.5 px (~0.45b) tall; 5 clips (idle, beg, sleep, flap, hatch w/ Style A egg bones!)
 *  - Stage 2 (martial_eagle_brancher):  ~25.0 px (~0.78b) tall; 4 clips (idle, beg, sleep, flap — zero wing clipping, connected legs!)
 *
 * Bedrock rotation convention verified against tools/viewer_common.js:
 *  - mBedrockRot([rx, ry, rz]) = Rz(-rz) * Ry(+ry) * Rx(-rx)
 *  - Beak points along -Z: negative rx pitches UP, positive rx pitches DOWN (so jaw opens with +rx!)
 *  - Right wing (+X): negative rz lifts UP, positive rz sweeps DOWN. Left wing (-X): mirrored!
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');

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

// ==================== 256x256 CRISP PIXEL-ART TEXTURE SHEET (16x16 TILE GRID) ====================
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

const TILE = {
  DOWN_SNOW: 0, DOWN_CREAM: 1, DOWN_SHADOW: 2,
  JUV_MANTLE: 3, JUV_SCALLOP: 4, JUV_FLIGHT: 5,
  BEAK: 6, CERE: 7, MOUTH: 8, FOOT: 9, CLAW: 10,
  EYE_DARK: 11, EYE_AMBER: 12, LID: 13, TOOTH: 14,
  EGG_BASE: 15, EGG_CAP: 16, EGG_INNER: 17
};

function buildChickTexturePng(filePath) {
  const W = 256, H = 256;
  const buf = Buffer.alloc(W * H * 4);
  // Fill default opaque snow so zero transparent pixels exist anywhere
  for (let i = 0; i < W * H * 4; i += 4) { buf[i] = 240; buf[i+1] = 238; buf[i+2] = 232; buf[i+3] = 255; }

  function setPx(tileIdx, x, y, r, g, b) {
    if (x < 0 || x >= 16 || y < 0 || y >= 16) return;
    const tx = (tileIdx % 16) * 16, ty = Math.floor(tileIdx / 16) * 16;
    const idx = ((ty + y) * W + (tx + x)) * 4;
    buf[idx] = clamp(Math.round(r), 0, 255);
    buf[idx+1] = clamp(Math.round(g), 0, 255);
    buf[idx+2] = clamp(Math.round(b), 0, 255);
    buf[idx+3] = 255;
  }
  function paintNoise(tileIdx, base, hi, lo, seed) {
    const r = mulberry32(seed);
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const n = vnoise3(x/3.5, y/3.5, 0.3, seed);
      const c = n > 0.55 ? mixc(base, hi, (n-0.55)*1.5) : mixc(base, lo, (0.55-n)*0.85);
      const sp = 0.94 + r()*0.12;
      setPx(tileIdx, x, y, c[0]*sp, c[1]*sp, c[2]*sp);
    }
  }
  function paintDown(tileIdx, base, hi, lo, seed) {
    const r = mulberry32(seed);
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const n = vnoise3(x/2.5, y/2.5, 0.4, seed);
      const tuft = ((x*3 + y*5) % 7 === 0) ? 1.04 : 0.98;
      const c = n > 0.52 ? mixc(base, hi, (n-0.52)*1.5) : mixc(base, lo, (0.52-n)*1.1);
      const sp = (0.95 + r()*0.10) * tuft;
      setPx(tileIdx, x, y, c[0]*sp, c[1]*sp, c[2]*sp);
    }
  }
  function paintScallop(tileIdx, seed) {
    const r = mulberry32(seed);
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const row = Math.floor(y / 4), ly = y % 4, lx = (x + (row % 2) * 3) % 6;
      const rim = (ly === 3) || (ly === 2 && (lx === 0 || lx === 5));
      const darkCore = (ly === 0 || ly === 1) && lx >= 2 && lx <= 3;
      let c = rim ? [208, 204, 198] : darkCore ? [68, 66, 70] : [116, 112, 108];
      const sp = 0.94 + r()*0.12;
      setPx(tileIdx, x, y, c[0]*sp, c[1]*sp, c[2]*sp);
    }
  }
  function paintEye(tileIdx, irisCol) {
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const d = Math.hypot(x - 7.5, y - 7.5);
      let c = d > 6.8 ? [34, 30, 32] : d > 4.2 ? irisCol : [16, 14, 18];
      if ((x === 4 || x === 5) && (y === 4 || y === 5)) c = [255, 254, 248];
      if (x === 10 && y === 10) c = [212, 208, 204];
      setPx(tileIdx, x, y, c[0], c[1], c[2]);
    }
  }
  function paintEggTile(tileIdx, seed, heavy) {
    const r = mulberry32(seed), base = [238, 234, 218], ruf = [152, 92, 58], sien = [180, 126, 84];
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const sp = 0.96 + r()*0.07; setPx(tileIdx, x, y, base[0]*sp, base[1]*sp, base[2]*sp);
    }
    for (let i = 0; i < (heavy ? 18 : 10); i++) {
      const x = Math.floor(r()*16), y = Math.floor(r()*16), col = r() < 0.5 ? ruf : sien;
      setPx(tileIdx, x, y, col[0], col[1], col[2]);
    }
  }

  paintDown(TILE.DOWN_SNOW,   [244,242,236], [255,254,250], [214,208,198], 901);
  paintDown(TILE.DOWN_CREAM,  [236,230,214], [250,245,232], [198,188,170], 902);
  paintDown(TILE.DOWN_SHADOW, [212,208,202], [234,230,224], [174,168,162], 903);
  paintNoise(TILE.JUV_MANTLE, [110,106,102], [148,144,138], [64,60,58],    904);
  paintScallop(TILE.JUV_SCALLOP, 905);
  paintNoise(TILE.JUV_FLIGHT, [58,56,60],    [86,84,90],    [32,30,34],    906);
  paintNoise(TILE.BEAK,       [62,58,66],    [88,84,94],    [36,34,40],    907);
  paintNoise(TILE.CERE,       [162,172,148], [186,194,168], [128,136,116], 908);
  paintNoise(TILE.MOUTH,      [226,116,124], [248,154,160], [184,78,86],   909);
  paintNoise(TILE.FOOT,       [206,198,172], [228,220,194], [166,156,132], 910);
  paintNoise(TILE.CLAW,       [46,42,46],    [68,64,70],    [24,22,26],    911);
  paintEye(TILE.EYE_DARK,     [54,36,24]);
  paintEye(TILE.EYE_AMBER,    [146,102,42]);
  paintDown(TILE.LID,         [222,216,204], [238,232,220], [184,176,164], 912);
  paintNoise(TILE.TOOTH,      [248,244,230], [255,254,248], [216,208,190], 913);
  paintEggTile(TILE.EGG_BASE,  914, false);
  paintEggTile(TILE.EGG_CAP,   915, true);
  paintNoise(TILE.EGG_INNER,  [214,224,212], [232,240,228], [178,192,178], 916);

  writePngRGBA(filePath, W, H, buf);
}

// ==================== GECKOLIB GEO BUILDER ====================
const r2 = (v) => Math.round(v * 100) / 100;
function tileUvFace(tileIdx) {
  const u = (tileIdx % 16) * 16 + 1;
  const v = Math.floor(tileIdx / 16) * 16 + 1;
  const f = { uv: [u, v], uv_size: [14, 14] };
  return { north: f, south: f, east: f, west: f, up: f, down: f };
}
function cube(x0, y0, z0, x1, y1, z1, tileIdx, rot = null, piv = null) {
  const c = {
    origin: [r2(Math.min(x0, x1)), r2(Math.min(y0, y1)), r2(Math.min(z0, z1))],
    size:   [r2(Math.abs(x1 - x0)), r2(Math.abs(y1 - y0)), r2(Math.abs(z1 - z0))],
    uv: tileUvFace(tileIdx)
  };
  if (rot) { c.rotation = rot.map(r2); c.pivot = (piv || [0,0,0]).map(r2); }
  return c;
}
function roundedCubes(cx, cy, cz, rx, ry, rz, tileIdx) {
  return [
    cube(cx - rx,      cy - ry*0.72, cz - rz*0.72, cx + rx,      cy + ry*0.72, cz + rz*0.72, tileIdx),
    cube(cx - rx*0.72, cy - ry,      cz - rz*0.72, cx + rx*0.72, cy + ry,      cz + rz*0.72, tileIdx),
    cube(cx - rx*0.72, cy - ry*0.72, cz - rz,      cx + rx*0.72, cy + ry*0.72, cz + rz,      tileIdx)
  ];
}
function bone(name, parent, pivot, cubes = [], rot = null) {
  const b = { name, pivot: pivot.map(r2), cubes };
  if (parent) b.parent = parent; // NEVER emit "parent": null!
  if (rot) b.rotation = rot.map(r2);
  return b;
}

function buildChickGeo(isBrancher) {
  const bones = [];
  const hipY = isBrancher ? 7.6 : 3.2;
  const bodyY = hipY + (isBrancher ? 3.5 : 2.6);
  const legSep = isBrancher ? 2.5 : 2.0;
  const eyeTile = isBrancher ? TILE.EYE_AMBER : TILE.EYE_DARK;

  bones.push(bone('root', null, [0, 0, 0], []));

  // Connected Legs & Feet (thighs extend +2.6 px INTO the torso so they NEVER detach!)
  for (const side of [-1, 1]) {
    const sName = side > 0 ? 'right' : 'left';
    const lx = side * legSep, lz = isBrancher ? 0.2 : 0.6;
    const kneeY = isBrancher ? 4.4 : 2.6;

    const thighCubes = isBrancher
      ? [cube(lx - 1.55, kneeY - 0.8, lz - 1.65, lx + 1.55, hipY + 2.6, lz + 1.65, TILE.DOWN_SNOW)]
      : [cube(lx - 1.2,  kneeY - 0.8, lz - 1.1,  lx + 1.2,  hipY + 2.2, lz + 1.4,  TILE.DOWN_CREAM)];
    bones.push(bone(`leg_thigh_${sName}`, 'root', [lx, hipY, lz], thighCubes));

    const shinCubes = isBrancher
      ? [cube(lx - 0.65, 0.7, lz - 0.65, lx + 0.65, kneeY + 0.5, lz + 0.65, TILE.FOOT)]
      : [cube(lx - 0.70, 0.6, lz - 0.30, lx + 0.70, kneeY + 0.4, lz + 1.40, TILE.FOOT)];
    bones.push(bone(`leg_shin_${sName}`, `leg_thigh_${sName}`, [lx, kneeY, lz], shinCubes));

    const footCubes = [
      cube(lx - 0.7, 0.0, lz - 0.8, lx + 0.7, 0.9, lz + 0.9, TILE.FOOT),
      cube(lx - 0.35, 0.0, lz - 2.7, lx + 0.35, 0.75, lz - 0.5, TILE.FOOT),
      cube(lx - 0.22, 0.0, lz - 3.35, lx + 0.22, 0.52, lz - 2.6, TILE.CLAW),
      cube(lx - 0.35, 0.0, lz - 2.3, lx + 0.35, 0.75, lz - 0.5, TILE.FOOT, [0, -24, 0], [lx, 0.4, lz]),
      cube(lx - 0.35, 0.0, lz - 2.3, lx + 0.35, 0.75, lz - 0.5, TILE.FOOT, [0,  24, 0], [lx, 0.4, lz]),
      cube(lx - 0.32, 0.0, lz + 0.6, lx + 0.32, 0.70, lz + 2.1, TILE.FOOT),
      cube(lx - 0.20, 0.0, lz + 2.0, lx + 0.20, 0.48, lz + 2.6, TILE.CLAW)
    ];
    bones.push(bone(`leg_foot_${sName}`, `leg_shin_${sName}`, [lx, 0.7, lz], footCubes));
  }

  // Torso / Body
  const bodyCubes = isBrancher
    ? [
        ...roundedCubes(0, bodyY + 0.4, -0.6, 4.5, 4.8, 5.2, TILE.DOWN_SNOW),
        cube(-3.6, bodyY + 1.2, -4.4, 3.6, bodyY + 5.4, -1.8, TILE.DOWN_SNOW),
        cube(-4.1, bodyY + 0.8,  0.8, 4.1, bodyY + 5.2,  5.0, TILE.JUV_SCALLOP),
        cube(-3.4, bodyY + 2.2, -0.8, 3.4, bodyY + 5.6,  3.8, TILE.JUV_MANTLE),
        cube(-4.6, bodyY + 3.4, -1.6, -3.2, bodyY + 5.0, 0.4, TILE.DOWN_SNOW),
        cube( 3.2, bodyY + 3.4, -1.6,  4.6, bodyY + 5.0, 0.4, TILE.DOWN_SNOW)
      ]
    : [
        ...roundedCubes(0, bodyY - 0.4,  0.4, 4.1, 3.6, 4.2, TILE.DOWN_CREAM),
        ...roundedCubes(0, bodyY + 1.6, -0.3, 3.6, 3.2, 3.6, TILE.DOWN_SNOW),
        cube(-2.8, bodyY - 2.6, -2.2, 2.8, bodyY - 0.4, 2.8, TILE.DOWN_CREAM),
        cube(-2.4, bodyY + 1.8,  1.8, 2.4, bodyY + 3.6, 4.0, TILE.DOWN_SHADOW)
      ];
  bones.push(bone('body', 'root', [0, bodyY, 0], bodyCubes));

  // Tail
  const tailY = bodyY + (isBrancher ? -2.2 : -1.4), tailZ = isBrancher ? 4.6 : 3.8;
  const tailCubes = isBrancher
    ? [
        cube(-2.6, tailY - 0.6, tailZ,      2.6, tailY + 0.9, tailZ + 5.6, TILE.JUV_FLIGHT),
        cube(-2.2, tailY - 0.5, tailZ + 4.6,2.2, tailY + 0.8, tailZ + 6.4, TILE.DOWN_SNOW),
        cube(-2.0, tailY + 0.6, tailZ,      2.0, tailY + 1.6, tailZ + 2.6, TILE.JUV_SCALLOP)
      ]
    : [cube(-1.4, tailY - 0.5, tailZ - 0.2, 1.4, tailY + 1.1, tailZ + 2.1, TILE.DOWN_SNOW)];
  bones.push(bone('tail', 'body', [0, tailY, tailZ], tailCubes));

  // Articulated Wings (strictly outside shoulder shX = +-4.85 / +-4.05 -> ZERO clipping!)
  for (const side of [-1, 1]) {
    const sName = side > 0 ? 'right' : 'left';
    const shX = side * (isBrancher ? 4.85 : 4.05);
    const shY = bodyY + (isBrancher ? 3.2 : 1.7);
    const shZ = isBrancher ? 0.2 : 0.3;

    if (isBrancher) {
      const innerCubes = [
        cube(side > 0 ? shX : shX - 5.4, shY - 1.0, shZ - 1.4, side > 0 ? shX + 5.4 : shX, shY + 1.1, shZ + 2.4, TILE.JUV_SCALLOP),
        cube(side > 0 ? shX : shX - 3.0, shY + 0.4, shZ - 1.1, side > 0 ? shX + 3.0 : shX, shY + 1.5, shZ + 1.7, TILE.DOWN_SNOW)
      ];
      bones.push(bone(`wing_upper_${sName}`, 'body', [shX, shY, shZ], innerCubes));
      const ex = shX + side * 5.3, ez = shZ + 0.2;
      const outerCubes = [
        cube(side > 0 ? ex : ex - 5.6, shY - 0.7, ez - 1.1, side > 0 ? ex + 5.6 : ex, shY + 0.7, ez + 2.2, TILE.JUV_FLIGHT)
      ];
      for (let f = 0; f < 3; f++) {
        const tipL = 3.0 - f * 0.45;
        outerCubes.push(cube(
          side > 0 ? ex + 5.3 : ex - 5.3 - tipL, shY - 0.35, ez - 0.8 + f*0.95,
          side > 0 ? ex + 5.3 + tipL : ex - 5.3, shY + 0.35, ez + 0.05 + f*0.95, TILE.JUV_FLIGHT
        ));
      }
      bones.push(bone(`wing_hand_${sName}`, `wing_upper_${sName}`, [ex, shY, ez], outerCubes));
    } else {
      const flipCubes = [
        cube(side > 0 ? shX : shX - 3.2, shY - 1.0, shZ - 1.0, side > 0 ? shX + 3.2 : shX, shY + 0.9, shZ + 1.4, TILE.DOWN_SNOW),
        cube(side > 0 ? shX + 2.6 : shX - 4.6, shY - 0.65, shZ - 0.75, side > 0 ? shX + 4.6 : shX - 2.6, shY + 0.5, shZ + 1.05, TILE.DOWN_CREAM)
      ];
      bones.push(bone(`wing_${sName}`, 'body', [shX, shY, shZ], flipCubes));
    }
  }

  // Neck & Head
  const neckY = bodyY + (isBrancher ? 5.0 : 4.2), neckZ = isBrancher ? -2.2 : -1.3;
  bones.push(bone('neck', 'body', [0, neckY, neckZ],
    roundedCubes(0, neckY + 1.4, neckZ - 0.2, isBrancher?2.6:2.3, isBrancher?2.4:1.7, isBrancher?2.6:2.3, TILE.DOWN_SNOW)
  ));

  const headY = neckY + (isBrancher ? 3.2 : 2.1), headZ = neckZ - 0.6;
  const hRx = isBrancher ? 3.2 : 3.1, hRy = 2.8, hRz = isBrancher ? 3.3 : 3.0;
  const bkLen = isBrancher ? 3.5 : 2.9;

  const headCubes = [
    ...roundedCubes(0, headY + 1.6, headZ - 0.4, hRx, hRy, hRz, TILE.DOWN_SNOW),
    cube(-2.4, headY + 3.6, headZ - 2.2, 2.4, headY + 4.6, headZ + 2.2, isBrancher ? TILE.DOWN_SHADOW : TILE.DOWN_SNOW),
    cube(-3.5, headY + 0.3, headZ - 1.8, 3.5, headY + 2.1, headZ + 1.4, TILE.DOWN_CREAM),
    // Pale cere + upper hooked slate beak + downward raptor hook tip + upper rosy palate!
    cube(-1.15, headY + 1.25, headZ - hRz - 0.85, 1.15, headY + 2.45, headZ - hRz + 0.4, TILE.CERE),
    cube(-0.92, headY + 1.15, headZ - hRz - bkLen*0.72, 0.92, headY + 2.25, headZ - hRz - 0.5, TILE.BEAK),
    cube(-0.58, headY + 0.50, headZ - hRz - bkLen*1.12, 0.58, headY + 2.10, headZ - hRz - bkLen*0.45, TILE.BEAK, [26, 0, 0], [0, headY + 1.45, headZ - hRz - bkLen*0.70]),
    cube(-0.82, headY + 0.72, headZ - hRz - bkLen*0.46, 0.82, headY + 1.25, headZ - hRz + 0.3, TILE.MOUTH)
  ];
  if (!isBrancher) {
    // Newborn white egg-tooth hint on beak tip!
    headCubes.push(cube(-0.20, headY + 1.65, headZ - hRz - bkLen*1.12, 0.20, headY + 2.00, headZ - hRz - bkLen*0.86, TILE.TOOTH));
  }
  // Overhanging eagle brows & glossy eyes
  for (const side of [-1, 1]) {
    const ex = side * (hRx - 0.15), eSize = isBrancher ? 1.55 : 1.75;
    headCubes.push(cube(side > 0 ? ex - 0.6 : ex - 0.45, headY + 2.65, headZ - 2.55, side > 0 ? ex + 0.45 : ex + 0.6, headY + 3.35, headZ - 0.35, TILE.DOWN_SNOW));
    headCubes.push(cube(side > 0 ? ex - 0.3 : ex - 0.45, headY + 1.15, headZ - 2.45, side > 0 ? ex + 0.45 : ex + 0.3, headY + 1.15 + eSize, headZ - 2.45 + eSize, eyeTile));
  }
  bones.push(bone('head', 'neck', [0, headY, headZ], headCubes));

  // Blinking eyelid bones (scale Y = 0 when open, 1 when blinking/sleeping!)
  for (const side of [-1, 1]) {
    const sName = side > 0 ? 'right' : 'left';
    const ex = side * (hRx - 0.12), eSize = isBrancher ? 1.62 : 1.82;
    bones.push(bone(`lid_${sName}`, 'head', [ex, headY + 1.15 + eSize, headZ - 2.45 + eSize*0.5], [
      cube(side > 0 ? ex - 0.25 : ex - 0.50, headY + 1.12, headZ - 2.48, side > 0 ? ex + 0.50 : ex + 0.25, headY + 1.12 + eSize, headZ - 2.48 + eSize, TILE.LID)
    ]));
  }

  // Occipital Crest
  const crestCubes = isBrancher
    ? [
        cube(-0.55, headY + 3.3, headZ + 1.6, 0.55, headY + 4.7, headZ + 5.4, TILE.DOWN_SHADOW),
        cube(-1.55, headY + 3.2, headZ + 1.6, -0.55, headY + 4.4, headZ + 4.5, TILE.DOWN_SNOW),
        cube( 0.55, headY + 3.2, headZ + 1.6,  1.55, headY + 4.4, headZ + 4.5, TILE.DOWN_SNOW)
      ]
    : [
        cube(-0.8, headY + 3.4, headZ + 1.4, 0.8, headY + 5.0, headZ + 3.8, TILE.DOWN_SNOW),
        cube(-1.7, headY + 3.2, headZ + 1.6, 1.7, headY + 4.5, headZ + 3.2, TILE.DOWN_CREAM)
      ];
  bones.push(bone('crest', 'head', [0, headY + 3.6, headZ + 1.6], crestCubes, [22, 0, 0]));

  // Articulated Lower Jaw + Rosy-Pink Tongue (opens downward with +rx in Bedrock!)
  bones.push(bone('jaw', 'head', [0, headY + 1.05, headZ - hRz - 0.1], [
    cube(-0.78, headY + 0.37, headZ - hRz - bkLen*0.72, 0.78, headY + 1.13, headZ - hRz + 0.2, TILE.BEAK),
    cube(-0.66, headY + 1.03, headZ - hRz - bkLen*0.62, 0.66, headY + 1.41, headZ - hRz + 0.05, TILE.MOUTH)
  ]));

  // Hatching Style A Egg Shell Halves (Stage 1 Hatchling ONLY — hidden via scale [0,0,0] in non-hatch clips!)
  if (!isBrancher) {
    const w = 5.4, hCup = 6.4, th = 1.4;
    bones.push(bone('egg_bottom', 'root', [0, 0, 0], [
      cube(-w*0.82, 0, -w*0.82, w*0.82, th, w*0.82, TILE.EGG_INNER),
      cube(-w, 0, -w, w, hCup, -w + th, TILE.EGG_CAP),
      cube(-w, 0, w - th, w, hCup*0.86, w, TILE.EGG_CAP),
      cube(-w, 0, -w, -w + th, hCup*0.94, w, TILE.EGG_BASE),
      cube(w - th, 0, -w, w, hCup*0.78, w, TILE.EGG_BASE)
    ]));
    bones.push(bone('egg_top', 'root', [0, hCup, 0], [
      cube(-w*0.92, hCup, -w*0.92, w*0.92, hCup + 3.2, -w*0.92 + th, TILE.EGG_BASE),
      cube(-w*0.92, hCup, w*0.92 - th, w*0.92, hCup + 3.0, w*0.92, TILE.EGG_BASE),
      cube(-w*0.92, hCup, -w*0.92, -w*0.92 + th, hCup + 3.4, w*0.92, TILE.EGG_BASE),
      cube(w*0.92 - th, hCup, -w*0.92, w*0.92, hCup + 2.8, w*0.92, TILE.EGG_BASE),
      cube(-3.6, hCup + 2.8, -3.6, 3.6, hCup + 5.2, 3.6, TILE.EGG_BASE),
      cube(-2.2, hCup + 5.2, -2.2, 2.2, hCup + 6.9, 2.2, TILE.EGG_BASE),
      cube(-w*0.64, hCup + 0.1, -w*0.64, w*0.64, hCup + 2.6, w*0.64, TILE.EGG_INNER)
    ]));
  }

  return {
    format_version: '1.12.0',
    'minecraft:geometry': [{
      description: {
        identifier: isBrancher ? 'geometry.martial_eagle_brancher' : 'geometry.martial_eagle_hatchling',
        texture_width: 256,
        texture_height: 256,
        visible_bounds_width: 2.0,
        visible_bounds_height: 2.0,
        visible_bounds_offset: [0, 0.75, 0]
      },
      bones
    }]
  };
}

// ==================== GECKOLIB ANIMATION EXPORTER (5 CLIPS HATCHLING, 4 CLIPS BRANCHER) ====================
function sampleClip(lenSec, fps, fn) {
  const steps = Math.max(2, Math.round(lenSec * fps));
  const bones = {};
  function put(bn, ch, tStr, vec) {
    if (!bones[bn]) bones[bn] = {};
    if (!bones[bn][ch]) bones[bn][ch] = {};
    bones[bn][ch][tStr] = vec.map(v => Math.round(v * 100) / 100);
  }
  for (let i = 0; i <= steps; i++) {
    const t = (i / steps) * lenSec;
    const tStr = t.toFixed(3).replace(/\.?0+$/, '') || '0';
    fn(t, lenSec, (bn, ch, vec) => put(bn, ch, tStr, vec));
  }
  return bones;
}

function buildChickAnimations(isBrancher) {
  const anims = {};
  const hideEgg = (set) => {
    if (!isBrancher) {
      set('egg_bottom', 'scale', [0, 0, 0]);
      set('egg_top',    'scale', [0, 0, 0]);
    }
  };
  const setWings = (set, sweep, angle, elbowAngle = -8, elbowSweep = -10) => {
    // Bedrock Rz(-rz): right (+X) lifts UP with negative rz, sweeps DOWN with positive rz!
    if (isBrancher) {
      set('wing_upper_right', 'rotation', [-8,  sweep, -angle]);
      set('wing_upper_left',  'rotation', [-8, -sweep,  angle]);
      set('wing_hand_right',  'rotation', [0,  elbowSweep, -elbowAngle]);
      set('wing_hand_left',   'rotation', [0, -elbowSweep,  elbowAngle]);
    } else {
      set('wing_right', 'rotation', [-6,  sweep, -angle]);
      set('wing_left',  'rotation', [-6, -sweep,  angle]);
    }
  };
  const setBlink = (set, closed) => {
    const s = closed ? [1, 1, 1] : [1, 0, 1];
    set('lid_left', 'scale', s); set('lid_right', 'scale', s);
  };

  // 1. IDLE (3.6 s loop)
  anims['idle'] = {
    loop: true, animation_length: 3.6,
    bones: sampleClip(3.6, 12, (t, L, set) => {
      const w = (t / L) * Math.PI * 2;
      hideEgg(set);
      set('body', 'position', [0, Math.sin(w * 2) * 0.14, 0]);
      set('body', 'rotation', [isBrancher ? -8 : -5, 0, 0]);
      set('neck', 'rotation', [-4, 0, 0]);
      set('head', 'rotation', [-(10 + Math.sin(w) * 9), Math.sin(w) * 22, Math.sin(w * 2) * 10]);
      set('jaw',  'rotation', [0, 0, 0]);
      set('crest','rotation', [-(6 + Math.sin(w * 2) * 4), 0, 0]);
      set('tail', 'rotation', [Math.sin(w * 2) * 4, 0, 0]);
      setBlink(set, t > 3.35 && t < 3.52);
      setWings(set, isBrancher ? -72 : -44, isBrancher ? -22 : -36, -8, -12);
    })
  };

  // 2. BEG (1.2 s loop — looking ~64 deg UP at Mom with wide rosy-pink gaping mouth & connected legs!)
  anims['beg'] = {
    loop: true, animation_length: 1.2,
    bones: sampleClip(1.2, 20, (t, L, set) => {
      const w = (t / L) * Math.PI * 2;
      const bob = Math.sin(w * 2), flt = Math.sin(w * 4);
      const liftY = 0.75 + Math.abs(bob) * 0.45;
      hideEgg(set);
      set('body', 'position', [0, liftY, 0]);
      set('body', 'rotation', [-(14 + bob * 4), 0, 0]);
      // Thighs track slightly upward while staying solidly anchored in torso & shins stay grounded!
      set('leg_thigh_left',  'position', [0, liftY * 0.35, 0]);
      set('leg_thigh_right', 'position', [0, liftY * 0.35, 0]);
      set('neck', 'rotation', [-(16 + bob * 5), 0, 0]);
      set('head', 'rotation', [-(34 + Math.sin(w * 2 - 0.5) * 7), Math.sin(w) * 8, 0]);
      set('jaw',  'rotation', [44 + Math.sin(w * 2) * 10, 0, 0]); // +rx opens lower jaw DOWNWARD!
      set('crest','rotation', [-20, 0, 0]);
      set('tail', 'rotation', [bob * 10, 0, 0]);
      setBlink(set, false);
      setWings(set, isBrancher ? -26 : -18, isBrancher ? (-18 + flt * 22) : (-12 + flt * 24), -14 + flt * 10, -8);
    })
  };

  // 3. SLEEP (4.0 s loop — curled cozily down into straw, eyes peacefully shut!)
  anims['sleep'] = {
    loop: true, animation_length: 4.0,
    bones: sampleClip(4.0, 8, (t, L, set) => {
      const w = (t / L) * Math.PI * 2, br = 1 + Math.sin(w) * 0.04;
      hideEgg(set);
      set('root', 'position', [0, isBrancher ? -4.2 : -1.8, 0]);
      set('leg_thigh_left',  'scale', [0, 0, 0]);
      set('leg_thigh_right', 'scale', [0, 0, 0]);
      set('body', 'scale',    [br, 1 + Math.sin(w)*0.03, br]);
      set('body', 'rotation', [14, 0, 0]); // +rx curls gently DOWNWARD!
      set('neck', 'rotation', [22, 0, 0]);
      set('head', 'rotation', [18, 28, -16]);
      set('jaw',  'rotation', [0, 0, 0]);
      set('crest','rotation', [6, 0, 0]);
      setBlink(set, true);
      setWings(set, isBrancher ? -76 : -54, isBrancher ? -28 : -44, -10, -14);
    })
  };

  // 4. FLAP (1.65 s loop — Wing-Flap Exercise: 2x deeper downstroke +24 -> -52 deg, airborne hop legs, ZERO clipping!)
  anims['flap'] = {
    loop: true, animation_length: 1.65,
    bones: sampleClip(1.65, 20, (t, L, set) => {
      const w = (t / L) * Math.PI * 2;
      const beat = Math.sin(w * 2); // +1 upstroke, -1 deep power downstroke!
      const downPush = Math.max(0, -beat);
      const hopY = (isBrancher ? 1.4 : 0.7) + downPush * (isBrancher ? 2.2 : 0.9);
      const footTilt = downPush > 0.15 ? 20 * downPush : 0; // slight dangling toes while airborne!
      hideEgg(set);
      // Lift ENTIRE root on hop so thighs & feet stay 100% connected to torso!
      set('root', 'position', [0, hopY, 0]);
      set('leg_foot_left',  'rotation', [footTilt, 0, 0]);
      set('leg_foot_right', 'rotation', [footTilt, 0, 0]);
      set('body', 'rotation', [-(10 + downPush * 7), 0, 0]);
      set('neck', 'rotation', [-6, 0, 0]);
      set('head', 'rotation', [-8, Math.sin(w) * 7, 0]);
      set('jaw',  'rotation', [downPush > 0.45 ? 18 : 4, 0, 0]);
      set('crest','rotation', [-22, 0, 0]);
      set('tail', 'rotation', [-downPush * 14, 0, 0]);
      setBlink(set, false);
      setWings(
        set,
        -10 + beat * 7,
        isBrancher ? (-14 + beat * 38) : (-14 + beat * 34), // +24 UP -> -52 DOWN (more than 2x downward!)
        beat > 0 ? (-24 * beat) : (8 * downPush),
        -6
      );
    })
  };

  // 5. HATCH (Stage 1 Hatchling ONLY — 6.8 s one-shot hatching out of the locked-in Style A egg!)
  if (!isBrancher) {
    anims['hatch'] = {
      loop: false, animation_length: 6.8,
      bones: sampleClip(6.8, 15, (c, L, set) => {
        if (c < 1.6) {
          // Phase 1: Style A egg wobbling & kicking; chick tucked inside!
          const burst = Math.max(0, Math.sin(c * Math.PI * 2.1));
          const wobZ = Math.sin(c * 26.0) * burst * 14.0;
          const hopY = Math.abs(Math.sin(c * 26.0)) * burst * 0.8;
          set('egg_bottom', 'scale', [1, 1, 1]);
          set('egg_top',    'scale', [1, 1, 1]);
          set('egg_bottom', 'position', [0, hopY, 0]);
          set('egg_bottom', 'rotation', [0, 0, -(24 + wobZ)]);
          set('egg_top',    'position', [0, hopY, 0]);
          set('egg_top',    'rotation', [0, 0, -(24 + wobZ)]);
          set('body', 'scale', [0.01, 0.01, 0.01]);
          set('leg_thigh_left',  'scale', [0, 0, 0]);
          set('leg_thigh_right', 'scale', [0, 0, 0]);
          return;
        }
        const popP = clamp((c - 1.6) / 0.85, 0, 1);
        const popE = 1 - Math.pow(1 - popP, 3);
        const emerge = sm(clamp((c - 1.6) / 0.85, 0, 1));
        const stepP = sm(clamp((c - 4.35) / 0.65, 0, 1));

        // Lower hollow shell cup stays under baby & nudges back as baby steps out
        const cupRock = Math.sin((c - 1.6) * 14.0) * Math.exp(-(c - 1.6) * 2.2) * 14.0;
        set('egg_bottom', 'scale', [1, 1, 1]);
        set('egg_bottom', 'position', [0, 0, 3.6 * stepP]);
        set('egg_bottom', 'rotation', [0, 0, -(14 + cupRock + stepP * 14)]);

        // Top shell cap pops high in an arc & tumbles to rest beside the chick!
        set('egg_top', 'scale', [1, 1, 1]);
        set('egg_top', 'position', [lerp(0, -10.5, popE), lerp(0, -2.5, popE) + Math.sin(popP * Math.PI) * 8.5, lerp(0, 6.5, popE)]);
        set('egg_top', 'rotation', [0, lerp(0, 110, popE), -lerp(24, 118, popE)]);

        // Newborn emerges, blinks open, fluff-shakes, steps forward & chirps UP at Mom!
        const sc = lerp(0.55, 1.0, emerge);
        set('body', 'scale', [sc, sc, sc]);
        set('leg_thigh_left',  'scale', stepP < 0.35 ? [0, 0, 0] : [1, 1, 1]);
        set('leg_thigh_right', 'scale', stepP < 0.35 ? [0, 0, 0] : [1, 1, 1]);

        if (c < 2.6) {
          set('body', 'position', [0, lerp(-2.4, 0, emerge), 0]);
          set('body', 'rotation', [lerp(10, -4, emerge), 0, 0]);
          set('neck', 'rotation', [lerp(12, -4, emerge), 0, 0]);
          set('head', 'rotation', [lerp(18, -12, popP), 0, 0]);
          set('jaw',  'rotation', [0, 0, 0]);
          setBlink(set, true);
          setWings(set, lerp(-54, -30, popP), lerp(-46, -24, popP));
        } else if (c < 4.35) {
          const p3 = c - 2.6;
          const shakeEnv = (p3 > 1.15 && p3 < 1.62) ? Math.sin(((p3 - 1.15) / 0.47) * Math.PI) : 0;
          set('body', 'position', [0, 0, 0]);
          set('body', 'rotation', [-6, 0, 0]);
          set('neck', 'rotation', [-5, 0, 0]);
          set('head', 'rotation', [-(14 + Math.sin(p3 * 3.0) * 6), Math.sin(p3 * 1.8) * 16 + Math.sin(p3 * 34.0) * shakeEnv * 26, Math.sin(p3 * 2.8) * 14]);
          set('jaw',  'rotation', [0, 0, 0]);
          setBlink(set, p3 < 0.25 || (p3 > 0.95 && p3 < 1.10));
          setWings(set, -38 + shakeEnv * 18, -32 + Math.sin(p3 * 24.0) * shakeEnv * 18);
        } else {
          const p4 = c - 4.35;
          const chirp1 = Math.max(0, Math.sin(clamp((p4 - 0.35) / 0.55, 0, 1) * Math.PI));
          const chirp2 = Math.max(0, Math.sin(clamp((p4 - 1.15) / 0.65, 0, 1) * Math.PI));
          const chirp = Math.max(chirp1, chirp2);
          const flt = Math.sin(p4 * 16.0);
          set('body', 'position', [0, 0.3 + chirp * 0.7, -3.2 * stepP]);
          set('body', 'rotation', [-(10 + chirp * 6), 0, 0]);
          set('neck', 'rotation', [-(10 + chirp * 10), 0, 0]);
          set('head', 'rotation', [-(20 + chirp * 24), Math.sin(p4 * 2.4) * 8, 0]);
          set('jaw',  'rotation', [chirp * 44, 0, 0]);
          setBlink(set, p4 > 2.0 && p4 < 2.14);
          setWings(set, -20, -14 + flt * (12 + chirp * 18));
        }
      })
    };
  }

  return { format_version: '1.8.0', animations: anims };
}

function buildChickBodyPlan(name, isBrancher, geo) {
  // Claude, 2026-11-30: the game reads every listed plan's "bones" table (role -> the model's bone; here each bone is
  // its own role, as the adult's) and failed to load without it. The hatchling's wing stubs are one bone each, so it
  // has no "wings" section (body_plan.py wants a wing of two bones or more, inner to outer, for its fold checks).
  const bones = {};
  for (const b of geo['minecraft:geometry'][0].bones) bones[b.name] = b.name;
  return {
    _note: `Martial Eagle Chick (${isBrancher ? 'Stage 2 Patchy Brancher' : 'Stage 1 Downy Hatchling'}) — exported by tools/martial_eagle_chick_export.js`,
    model: name,
    family: 'flier',
    root: 'root',
    forebody: 'body',
    chain: ['head', 'neck', 'body', 'tail'],
    legs: {
      l1: ['leg_thigh_left', 'leg_shin_left', 'leg_foot_left'],
      r1: ['leg_thigh_right', 'leg_shin_right', 'leg_foot_right']
    },
    ...(isBrancher
      ? { wings: { l: ['wing_upper_left', 'wing_hand_left'], r: ['wing_upper_right', 'wing_hand_right'] } }
      : {}),
    head: { bone: 'head', jaws: ['jaw'], lids: ['lid_left', 'lid_right'], crest: ['crest'] },
    bones,
    checks: {
      px: 0.03125,
      blend: 6,
      air: ['flap'],
      feet_free: ['sleep', 'flap', ...(isBrancher ? [] : ['hatch'])],
      body_bones: ['body', 'neck'],
      jaw: { bone: 'jaw', flag_below: -0.5 },
      switches: [
        ['idle', 'beg'], ['beg', 'idle'],
        ['idle', 'sleep'], ['sleep', 'idle'],
        ['idle', 'flap'], ['flap', 'idle'],
        ['beg', 'flap'], ['flap', 'beg'],
        ...(isBrancher ? [] : [['hatch', 'idle'], ['hatch', 'beg']])
      ]
    }
  };
}

for (const [name, isBrancher] of [['martial_eagle_hatchling', false], ['martial_eagle_brancher', true]]) {
  const geo = buildChickGeo(isBrancher);
  const anims = buildChickAnimations(isBrancher);
  const plan = buildChickBodyPlan(name, isBrancher, geo);
  const totalBoxes = geo['minecraft:geometry'][0].bones.reduce((s, b) => s + b.cubes.length, 0);

  writeJson(path.join(ASSETS, 'geo', 'entity', `${name}.geo.json`), geo);
  buildChickTexturePng(path.join(ASSETS, 'textures', 'entity', `${name}.png`));
  writeJson(path.join(ASSETS, 'animations', 'entity', `${name}.animation.json`), anims);
  writeJson(path.join(ASSETS, 'body_plans', `${name}.json`), plan);
  console.log(`Exported ${name}: ${geo['minecraft:geometry'][0].bones.length} bones, ${totalBoxes} boxes, ${Object.keys(anims.animations).length} clips (${Object.keys(anims.animations).join(', ')})`);
}
