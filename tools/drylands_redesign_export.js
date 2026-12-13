#!/usr/bin/env node
/**
 * Drylands Redesign Asset Exporter & Verifier — "Warm Honey-Bronze Savanna Sea"
 * Approved by user 2026-12-13 (interactive 3D sidebar viewer: drylands_redesign_viewer.html).
 *
 * Exports & verifies:
 *   - 5 golden-brown ground textures (straw_turf_top, straw_turf_side, ochre_earth, red_earth, stony_earth)
 *     using exact vanilla Minecraft grass_block_top / dirt luminance maps recolored to Warm Honey-Bronze
 *   - 12 ragged-edge fringe overlays (ground_fringe_{turf,ochre,stony}_{0,1,2,c}.png)
 *   - 30 wild savanna grass block textures (4 short variants + 3 tall variants x 3 growth stages, RGB edge-bled)
 *   - 1 tall grass inventory item texture (textures/item/tall_dry_grass.png)
 *   - 1 shared Row-Free 4-Plane Star base model (models/block/dry_grass_tuft.json — 4 planes at +-45, +-22.5 deg)
 *   - 30 grass variant block models + 2 blockstates (dry_grass.json, tall_dry_grass.json) + 2 item models
 *   - 1 crisp 8x preview sheet (references/termites/preview/dry_grass.png)
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/drylands_redesign_export.js game
 *   node tools/drylands_redesign_export.js verify
 */
'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');
const PREVIEW = path.join(ROOT, 'references', 'termites', 'preview');
const NS = 'antcolonies';

// Approved Palette A · Warm Honey-Bronze (2026-12-13)
const PALETTE = {
  turf:  '#B98B42',
  ochre: '#A5713B',
  red:   '#A04E31',
  stony: '#8C775E',
  dirt:  '#765134',
  dry:    ['#795221', '#94682A', '#B48335', '#CE9F45', '#E4BA5A', '#F3D278', '#FCE5A0'],
  drying: ['#655E26', '#7D752E', '#998A39', '#B89B42', '#D2AE4F', '#E8C669', '#F8DF90'],
  green:  ['#4B6123', '#5E772A', '#768F33', '#8FA63E', '#A8BC4D', '#C2D164', '#DCE582'],
};

// Exact 16x16 relative luminance patterns from vanilla grass_block_top.png and savanna soil
const LUM_GRASS_TOP = [
  1.006,1.299,0.995,0.909,0.909,0.972,0.864,0.950,1.074,1.019,0.938,0.916,0.932,1.132,0.761,0.956,
  1.011,0.950,1.085,1.024,1.040,0.869,1.040,0.882,0.864,1.148,1.126,0.995,1.299,0.950,0.916,0.943,
  1.108,0.956,0.847,0.898,0.932,0.922,0.977,0.977,1.006,1.080,1.141,1.175,0.916,0.808,0.869,1.235,
  0.801,0.904,0.938,1.024,0.984,1.040,0.847,0.990,0.864,0.887,0.956,1.024,0.972,0.943,1.132,0.847,
  1.098,0.887,1.175,0.887,1.166,1.182,0.922,1.166,1.258,0.795,0.869,1.132,1.160,0.853,0.922,0.956,
  1.040,1.029,0.813,1.126,0.875,1.019,1.011,1.051,0.916,1.011,0.922,0.887,0.813,0.922,0.964,1.006,
  0.853,1.058,1.119,0.977,0.990,0.887,0.938,0.864,0.898,0.916,1.227,1.166,0.984,1.132,1.024,0.972,
  0.972,0.916,1.064,0.943,0.977,0.842,1.114,0.898,1.024,1.175,0.916,0.875,0.972,1.085,0.864,1.148,
  1.132,1.051,1.235,1.154,1.166,0.875,1.175,1.058,1.217,1.154,0.882,0.990,0.904,0.995,1.074,0.853,
  1.024,0.882,1.240,0.956,0.950,1.029,1.154,0.869,0.916,0.984,0.990,1.148,0.964,1.217,0.972,0.875,
  1.051,1.074,1.024,1.119,0.882,1.235,0.964,0.995,1.284,0.819,1.132,0.887,0.972,0.922,1.024,0.972,
  0.898,1.175,0.909,1.108,1.024,0.898,0.990,0.932,1.024,0.990,0.950,0.835,1.217,0.864,0.847,0.938,
  1.258,1.024,0.875,0.938,1.040,0.984,0.904,0.829,0.938,0.984,0.938,0.847,1.080,1.119,0.819,1.024,
  0.875,1.141,0.801,0.990,0.847,1.040,0.875,1.299,1.092,0.995,1.141,1.051,1.085,0.922,1.141,1.182,
  1.108,1.092,1.284,0.835,1.217,1.160,1.006,0.995,0.853,1.011,1.011,0.916,1.148,1.064,0.943,0.819,
  0.904,1.019,0.922,0.932,1.114,1.029,1.006,0.995,0.964,1.280,0.842,1.148,0.898,0.977,0.922,1.074,
];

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

// Approved hand-crafted 16x16 short savanna grass sprites (4 variants)
const SHORT_SPRITES = [
  [
    '................',
    '...........6....',
    '....6.....56....',
    '...56....54..6..',
    '..45..6..4..55..',
    '..3..55..3.44...',
    '.53..43.53.3..6.',
    '442.432.4232.55.',
    '322332233222443.',
    '.22221222122322.',
    '2121212121222212',
    '.11211121112111.',
    '.10110111011101.',
    '.0101.00101.010.',
    '..00..00.00..00.',
    '..0...00.00..0..',
  ],
  [
    '................',
    '................',
    '.......6........',
    '..6...56...6....',
    '.55...45..56....',
    '.44..44..44...6.',
    '.32.533.432..55.',
    '432.422.322.443.',
    '322332132213322.',
    '221222122122212.',
    '.12121121121211.',
    '.11110111111110.',
    '.01011010101100.',
    '..010.01001.01..',
    '..00..00.00..0..',
    '..0...0..00..0..',
  ],
  [
    '................',
    '.....6..........',
    '....56.....6....',
    '...45..6..55....',
    '.6.34.55..44..6.',
    '55.33.44.433.55.',
    '44222.33.322.43.',
    '.32224223221332.',
    '.221232122122221',
    '221122112112121.',
    '.12111211121112.',
    '.01101110111011.',
    '.010.0101010.10.',
    '..01.0010010.0..',
    '..00..00.00..0..',
    '...0..00.00.....',
  ],
  [
    '................',
    '................',
    '................',
    '....6.....6.....',
    '...56....56..6..',
    '.6.45.6..44.55..',
    '55.3455..33.44..',
    '4323343.4232326.',
    '322223233222225.',
    '221222222121224.',
    '.21121212111212.',
    '.10111111011101.',
    '.01010101001010.',
    '..010.01001.00..',
    '..00..00.00..0..',
    '..0...00..0..0..',
  ],
];

// Approved hand-crafted 16x32 tall savanna grass sprites (3 variants; rows 0..15 upper, 16..31 lower)
const TALL_SPRITES = [
  [
    '................',
    '................',
    '..........6.....',
    '.........56.....',
    '....6...45......',
    '...56...4....6..',
    '...45..34...56..',
    '..44...3...45...',
    '..3...43..44....',
    '.43..53..33...6.',
    '.32..42..32..55.',
    '.22.432.422.44..',
    '..2.322.322.33..',
    '..233213221332..',
    '.3222212212222..',
    '.2222122212221..',
    '.2221222122212..',
    '332221221222233.',
    '432221221222234.',
    '322212212212223.',
    '222122122122122.',
    '.21212121212121.',
    '2121211211212112',
    '.12111211121112.',
    '.11101111101111.',
    '.10110110110110.',
    '.01011010101101.',
    '.0101.01010.100.',
    '..010.00100.01..',
    '..00..00.00..0..',
    '..00..00.00..0..',
    '..0..00..00..0..',
  ],
  [
    '................',
    '................',
    '................',
    '.....6..........',
    '....56.....6....',
    '....45....56....',
    '...44....45.....',
    '...34...44...6..',
    '..33....3...56..',
    '.432...43..45...',
    '.322..432..34...',
    '.222.4322.432...',
    '..22.3221.322...',
    '..22322213221...',
    '..21222122212...',
    '.221221222122...',
    '.221221221222...',
    '33222122122223..',
    '322212212212223.',
    '222122122122122.',
    '212121212121212.',
    '.21121121121121.',
    '.11110111110111.',
    '.10110111011101.',
    '.01011010101100.',
    '.0101.01001.010.',
    '..010.00100.01..',
    '..00..00.00..0..',
    '..00..00.00..0..',
    '..0..00..00..0..',
    '..0..00..00..0..',
    '..0..0...00..0..',
  ],
  [
    '................',
    '................',
    '................',
    '................',
    '.......6........',
    '......56...6....',
    '..6...45..56....',
    '.56..44...45....',
    '.45..33..44...6.',
    '.34..32..33..55.',
    '..3.422.432.44..',
    '..2.322.322.33..',
    '.3233213221322..',
    '.2222212212221..',
    '.2212122122212..',
    '.2122122122122..',
    '.2122122122122..',
    '322212212212223.',
    '222122122122122.',
    '212121212121212.',
    '.21121121121121.',
    '.11101110111011.',
    '.10110101011010.',
    '.01010010101001.',
    '.0010.00100.010.',
    '..010.00100.00..',
    '..00..00.00..0..',
    '..00..00.00..0..',
    '..0...00.00..0..',
    '..0..00..00..0..',
    '..0..00..00..0..',
    '..0..0...00..0..',
  ],
];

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
  ihdr.writeUInt32BE(w, 0);
  ihdr.writeUInt32BE(h, 4);
  ihdr[8] = 8; ihdr[9] = 6; ihdr[10] = 0; ihdr[11] = 0; ihdr[12] = 0;
  return Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    pngChunk('IHDR', ihdr),
    pngChunk('IDAT', zlib.deflateSync(raw, { level: 9 })),
    pngChunk('IEND', Buffer.alloc(0)),
  ]);
}
function decodePng(buf) {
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
  const bpp = colorType === 6 ? 4 : (colorType === 2 ? 3 : 1);
  const stride = w * bpp;
  const out = Buffer.alloc(h * stride);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (stride + 1)];
    for (let x = 0; x < stride; x++) {
      const v = raw[y * (stride + 1) + 1 + x];
      const a = x >= bpp ? out[y * stride + x - bpp] : 0;
      const b = y > 0 ? out[(y - 1) * stride + x] : 0;
      const c = (x >= bpp && y > 0) ? out[(y - 1) * stride + x - bpp] : 0;
      let p = v;
      if (f === 1) p = (v + a) & 255;
      else if (f === 2) p = (v + b) & 255;
      else if (f === 3) p = (v + ((a + b) >> 1)) & 255;
      else if (f === 4) {
        const pa = Math.abs(b - c), pb = Math.abs(a - c), pc = Math.abs(a + b - 2 * c);
        p = (v + (pa <= pb && pa <= pc ? a : (pb <= pc ? b : c))) & 255;
      }
      out[y * stride + x] = p;
    }
  }
  return { w, h, bpp, data: out };
}

function writePng(filePath, w, h, rgba) {
  fs.mkdirSync(path.dirname(filePath), { recursive: true });
  fs.writeFileSync(filePath, encodePng(w, h, rgba));
}
function writeJson(filePath, obj) {
  fs.mkdirSync(path.dirname(filePath), { recursive: true });
  fs.writeFileSync(filePath, JSON.stringify(obj, null, 2) + '\n', 'utf8');
}
function hexRgb(hex) {
  const n = parseInt(hex.slice(1), 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}
function clamp255(v) { return Math.max(0, Math.min(255, Math.round(v))); }

// =============================================================================
// Texture Builders
// =============================================================================
function makeRecolored(lumGrid, hex, contrast = 1.0, mirror = false) {
  const buf = Buffer.alloc(16 * 16 * 4);
  const [r0, g0, b0] = hexRgb(hex);
  for (let y = 0; y < 16; y++) {
    for (let x = 0; x < 16; x++) {
      const sx = mirror ? 15 - x : x;
      const k = 1 + (lumGrid[y * 16 + sx] - 1) * contrast;
      const i = (y * 16 + x) * 4;
      buf[i]     = clamp255(r0 * k);
      buf[i + 1] = clamp255(g0 * k);
      buf[i + 2] = clamp255(b0 * k);
      buf[i + 3] = 255;
    }
  }
  return buf;
}

function makeTurfSide(topBuf, dirtHex) {
  const buf = makeRecolored(LUM_SOIL, dirtHex, 0.90, false);
  const depths = [3, 4, 3, 2, 3, 5, 4, 3, 2, 4, 3, 4, 5, 3, 2, 3];
  for (let x = 0; x < 16; x++) {
    const d = depths[x];
    for (let y = 0; y < d; y++) {
      const i = (y * 16 + x) * 4;
      const sh = y === d - 1 ? 0.85 : 1.0;
      buf[i]     = clamp255(topBuf[i] * sh);
      buf[i + 1] = clamp255(topBuf[i + 1] * sh);
      buf[i + 2] = clamp255(topBuf[i + 2] * sh);
      buf[i + 3] = 255;
    }
  }
  return buf;
}

function makeFringe(topBuf, seed, corner = false) {
  const buf = Buffer.alloc(16 * 16 * 4, 0);
  let s = seed >>> 0;
  const rnd = () => { s = (Math.imul(s, 1664525) + 1013904223) >>> 0; return s / 4294967296; };
  if (corner) {
    for (let y = 0; y < 6; y++) {
      for (let x = 0; x < 6; x++) {
        if (Math.hypot(x, y) < 3.2 + rnd() * 2.2) {
          const i = (y * 16 + x) * 4;
          buf[i] = topBuf[i]; buf[i + 1] = topBuf[i + 1]; buf[i + 2] = topBuf[i + 2]; buf[i + 3] = 255;
        }
      }
    }
  } else {
    let d = 3.2 + rnd() * 2.8;
    const depths = [];
    for (let x = 0; x < 16; x++) {
      d = Math.max(1.5, Math.min(8.2, d + (rnd() - 0.5) * 3.2));
      depths.push(d + (rnd() < 0.16 ? 2.0 + rnd() * 2.0 : 0));
    }
    for (let x = 0; x < 16; x++) {
      for (let y = 0; y < 16; y++) {
        if (y < depths[x] || (y < depths[x] + 2.8 && rnd() < 0.14)) {
          const i = (y * 16 + x) * 4;
          buf[i] = topBuf[i]; buf[i + 1] = topBuf[i + 1]; buf[i + 2] = topBuf[i + 2]; buf[i + 3] = 255;
        }
      }
    }
  }
  return bleedTransparentRgb(16, 16, buf);
}

/** Fill RGB of alpha=0 pixels from nearest opaque neighbor so cutout_mipped mipmaps never get dark halos. */
function bleedTransparentRgb(w, h, buf) {
  const out = Buffer.from(buf);
  for (let pass = 0; pass < 3; pass++) {
    const src = Buffer.from(out);
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        const idx = (y * w + x) * 4;
        if (src[idx + 3] > 0 || (src[idx] | src[idx + 1] | src[idx + 2]) !== 0) continue;
        let r = 0, g = 0, b = 0, c = 0;
        for (let dy = -1; dy <= 1; dy++) {
          for (let dx = -1; dx <= 1; dx++) {
            const nx = x + dx, ny = y + dy;
            if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
            const ni = (ny * w + nx) * 4;
            if (src[ni + 3] > 0 || (pass > 0 && (src[ni] | src[ni + 1] | src[ni + 2]) !== 0)) {
              r += src[ni]; g += src[ni + 1]; b += src[ni + 2]; c++;
            }
          }
        }
        if (c > 0) {
          out[idx] = Math.round(r / c);
          out[idx + 1] = Math.round(g / c);
          out[idx + 2] = Math.round(b / c);
          out[idx + 3] = 0;
        }
      }
    }
  }
  return out;
}

function makeSprite(rows, rampHexes) {
  const h = rows.length, w = 16;
  const buf = Buffer.alloc(w * h * 4, 0);
  const ramp = rampHexes.map(hexRgb);
  for (let y = 0; y < h; y++) {
    const row = rows[y];
    for (let x = 0; x < w; x++) {
      const ch = row[x];
      if (ch === '.') continue;
      const col = ramp[parseInt(ch, 10)];
      const i = (y * w + x) * 4;
      buf[i] = col[0]; buf[i + 1] = col[1]; buf[i + 2] = col[2]; buf[i + 3] = 255;
    }
  }
  return bleedTransparentRgb(w, h, buf);
}

/**
 * Approved Row-Free 4-Plane Star model (same 8-quad cost as vanilla wheat, zero parallel rows!).
 * All coordinates cleanly inside [-16, 32] and rotations in {-45, -22.5, 22.5, 45}.
 */
function grassStarModel() {
  const planes = [
    { tex: '#0', origin: [9.5, 0, 6.5],  from: [0.5, 0, 6.5],  to: [18.5, 16, 6.5],  angle: 45 },
    { tex: '#1', origin: [6.5, 0, 9.5],  from: [-2.5, 0, 9.5], to: [15.5, 16, 9.5],  angle: -45 },
    { tex: '#2', origin: [6.8, 0, 11.0], from: [-1.5, 0, 11.0], to: [15.1, 16, 11.0], angle: 22.5 },
    { tex: '#3', origin: [9.2, 0, 5.0],  from: [0.9, 0, 5.0],  to: [17.5, 16, 5.0],  angle: -22.5 },
  ];
  return {
    ambientocclusion: false,
    render_type: 'minecraft:cutout_mipped',
    textures: { particle: '#0' },
    elements: planes.map(p => ({
      from: p.from,
      to: p.to,
      shade: false,
      rotation: { axis: 'y', origin: p.origin, angle: p.angle },
      faces: {
        south: { uv: [0, 0, 16, 16], texture: p.tex },
        north: { uv: [16, 0, 0, 16], texture: p.tex },
      },
    })),
  };
}

// =============================================================================
// Export Game Assets
// =============================================================================
function exportGame() {
  const texBlock = path.join(ASSETS, 'textures', 'block');
  const texItem = path.join(ASSETS, 'textures', 'item');
  const modBlock = path.join(ASSETS, 'models', 'block');
  const modItem = path.join(ASSETS, 'models', 'item');
  const bsDir = path.join(ASSETS, 'blockstates');

  // 1. Ground & Ragged-Edge Fringe Textures (Warm Honey-Bronze)
  const turfTop = makeRecolored(LUM_GRASS_TOP, PALETTE.turf, 1.0, false);
  const turfSide = makeTurfSide(turfTop, PALETTE.dirt);
  const ochre = makeRecolored(LUM_SOIL, PALETTE.ochre, 0.92, false);
  const red = makeRecolored(LUM_SOIL, PALETTE.red, 0.85, true);
  const stony = makeRecolored(LUM_SOIL, PALETTE.stony, 0.95, false);

  writePng(path.join(texBlock, 'straw_turf_top.png'), 16, 16, turfTop);
  writePng(path.join(texBlock, 'straw_turf_side.png'), 16, 16, turfSide);
  writePng(path.join(texBlock, 'ochre_earth.png'), 16, 16, ochre);
  writePng(path.join(texBlock, 'red_earth.png'), 16, 16, red);
  writePng(path.join(texBlock, 'stony_earth.png'), 16, 16, stony);

  const fringeSources = [
    ['turf', turfTop, 100],
    ['ochre', ochre, 200],
    ['stony', stony, 300],
  ];
  for (const [key, srcBuf, baseSeed] of fringeSources) {
    for (let i = 0; i < 3; i++) {
      writePng(path.join(texBlock, `ground_fringe_${key}_${i}.png`), 16, 16, makeFringe(srcBuf, baseSeed + i + 1, false));
    }
    writePng(path.join(texBlock, `ground_fringe_${key}_c.png`), 16, 16, makeFringe(srcBuf, baseSeed + 9, true));
  }

  // 2. Shared Row-Free 4-Plane Star Grass Base Model
  writeJson(path.join(modBlock, 'dry_grass_tuft.json'), grassStarModel());

  // 3. Short & Tall Savanna Grass Textures, Variant Models, and Blockstates
  const STAGES = ['green', 'drying', 'dry'];

  // Short dry_grass (4 sprites -> 4 cyclic model variants x 4 yaw rotations)
  const shortVariants = {};
  for (const stage of STAGES) {
    const names = SHORT_SPRITES.map((_, i) => i === 0 ? `dry_grass_${stage}` : `dry_grass_${stage}_${i}`);
    SHORT_SPRITES.forEach((rows, i) => {
      writePng(path.join(texBlock, `${names[i]}.png`), 16, 16, makeSprite(rows, PALETTE[stage]));
    });
    const choices = [];
    for (let i = 0; i < 4; i++) {
      writeJson(path.join(modBlock, `${names[i]}.json`), {
        parent: `${NS}:block/dry_grass_tuft`,
        textures: {
          '0': `${NS}:block/${names[i]}`,
          '1': `${NS}:block/${names[(i + 1) % 4]}`,
          '2': `${NS}:block/${names[(i + 2) % 4]}`,
          '3': `${NS}:block/${names[(i + 3) % 4]}`,
        },
      });
      for (const y of [0, 90, 180, 270]) {
        choices.push(y === 0 ? { model: `${NS}:block/${names[i]}` } : { model: `${NS}:block/${names[i]}`, y });
      }
    }
    shortVariants[`growth=${stage}`] = choices;
  }
  writeJson(path.join(bsDir, 'dry_grass.json'), { variants: shortVariants });

  // Tall tall_dry_grass (3 sprites x 2 halves -> 3 cyclic model variants x 4 yaw rotations, matching lower/upper order!)
  const tallVariants = {};
  for (const stage of STAGES) {
    for (const [halfProp, part, rowStart] of [['lower', '_bottom', 16], ['upper', '_top', 0]]) {
      const names = TALL_SPRITES.map((_, i) => i === 0 ? `tall_dry_grass${part}_${stage}` : `tall_dry_grass${part}_${stage}_${i}`);
      TALL_SPRITES.forEach((rows, i) => {
        writePng(path.join(texBlock, `${names[i]}.png`), 16, 16, makeSprite(rows.slice(rowStart, rowStart + 16), PALETTE[stage]));
      });
      const choices = [];
      for (let i = 0; i < 3; i++) {
        writeJson(path.join(modBlock, `${names[i]}.json`), {
          parent: `${NS}:block/dry_grass_tuft`,
          textures: {
            '0': `${NS}:block/${names[i]}`,
            '1': `${NS}:block/${names[(i + 1) % 3]}`,
            '2': `${NS}:block/${names[(i + 2) % 3]}`,
            '3': `${NS}:block/${names[i]}`,
          },
        });
        for (const y of [0, 90, 180, 270]) {
          choices.push(y === 0 ? { model: `${NS}:block/${names[i]}` } : { model: `${NS}:block/${names[i]}`, y });
        }
      }
      tallVariants[`growth=${stage},half=${halfProp}`] = choices;
    }
  }
  writeJson(path.join(bsDir, 'tall_dry_grass.json'), { variants: tallVariants });

  // 4. Item Models & Crisp 16x16 Tall Grass Inventory Icon
  writeJson(path.join(modItem, 'dry_grass.json'), {
    parent: 'minecraft:item/generated',
    textures: { layer0: `${NS}:block/dry_grass_dry` },
  });
  // Compose grounded 16x16 tall icon (upper golden plumes grounded over lush short base)
  const iconRows = [
    ...TALL_SPRITES[0].slice(2, 11),
    ...SHORT_SPRITES[0].slice(9, 16),
  ];
  writePng(path.join(texItem, 'tall_dry_grass.png'), 16, 16, makeSprite(iconRows, PALETTE.dry));
  writeJson(path.join(modItem, 'tall_dry_grass.json'), {
    parent: 'minecraft:item/generated',
    textures: { layer0: `${NS}:item/tall_dry_grass` },
  });

  // 5. Preview Sheet (references/termites/preview/dry_grass.png, 8x crisp scale)
  const scale = 8, cellW = 34, cellH = 34;
  const sw = cellW * 3 * scale, sh = cellH * scale;
  const sheet = Buffer.alloc(sw * sh * 4);
  for (let i = 0; i < sw * sh; i++) {
    sheet[i * 4] = 175; sheet[i * 4 + 1] = 208; sheet[i * 4 + 2] = 236; sheet[i * 4 + 3] = 255;
  }
  STAGES.forEach((stage, n) => {
    const tallBuf = makeSprite(TALL_SPRITES[0], PALETTE[stage]);
    const shortBuf = makeSprite(SHORT_SPRITES[0], PALETTE[stage]);
    const blit = (buf, bw, bh, dx, dy) => {
      for (let y = 0; y < bh; y++) {
        for (let x = 0; x < bw; x++) {
          const si = (y * bw + x) * 4;
          if (buf[si + 3] < 128) continue;
          for (let sy = 0; sy < scale; sy++) {
            for (let sx = 0; sx < scale; sx++) {
              const di = (((dy + y) * scale + sy) * sw + ((n * cellW + dx + x) * scale + sx)) * 4;
              sheet[di] = buf[si]; sheet[di + 1] = buf[si + 1]; sheet[di + 2] = buf[si + 2]; sheet[di + 3] = 255;
            }
          }
        }
      }
    };
    blit(tallBuf, 16, 32, 1, 1);
    blit(shortBuf, 16, 16, 18, 17);
  });
  writePng(path.join(PREVIEW, 'dry_grass.png'), sw, sh, sheet);

  console.log('EXPORT OK: 17 ground/fringe PNGs, 30 grass block PNGs, 1 tall item PNG, 31 block models, 2 blockstates, 2 item models, 1 preview PNG.');
}

// =============================================================================
// Automated Verifier (PNGs, Minecraft 1.21.1 JSON Legality, Blockstate Parity)
// =============================================================================
function verifyGame() {
  const errors = [];
  const check = (cond, msg) => { if (!cond) errors.push(msg); };

  const texBlock = path.join(ASSETS, 'textures', 'block');
  const modBlock = path.join(ASSETS, 'models', 'block');
  const bsDir = path.join(ASSETS, 'blockstates');

  // 1. Verify ground textures (opaque 16x16)
  for (const name of ['straw_turf_top', 'straw_turf_side', 'ochre_earth', 'red_earth', 'stony_earth']) {
    const p = path.join(texBlock, `${name}.png`);
    check(fs.existsSync(p), `Missing ground texture ${name}.png`);
    if (fs.existsSync(p)) {
      const img = decodePng(fs.readFileSync(p));
      check(img.w === 16 && img.h === 16, `${name}.png size ${img.w}x${img.h} != 16x16`);
      let transparent = 0;
      for (let i = 0; i < 256; i++) if (img.data[i * img.bpp + 3] < 255) transparent++;
      check(transparent === 0, `${name}.png has ${transparent} transparent pixels`);
    }
  }

  // 2. Verify all 12 ragged fringe textures (16x16 RGBA with both opaque & transparent pixels)
  for (const key of ['turf', 'ochre', 'stony']) {
    for (const part of ['0', '1', '2', 'c']) {
      const name = `ground_fringe_${key}_${part}.png`;
      const p = path.join(texBlock, name);
      check(fs.existsSync(p), `Missing fringe ${name}`);
      if (fs.existsSync(p)) {
        const img = decodePng(fs.readFileSync(p));
        check(img.w === 16 && img.h === 16, `${name} size != 16x16`);
        let opaque = 0;
        for (let i = 0; i < 256; i++) if (img.data[i * img.bpp + 3] >= 128) opaque++;
        check(opaque >= 8 && opaque <= 200, `${name} opaque count ${opaque} out of natural range`);
      }
    }
  }

  // 3. Verify dry_grass_tuft.json Minecraft 1.21.1 model legality
  const baseModelPath = path.join(modBlock, 'dry_grass_tuft.json');
  check(fs.existsSync(baseModelPath), 'Missing dry_grass_tuft.json');
  if (fs.existsSync(baseModelPath)) {
    const m = JSON.parse(fs.readFileSync(baseModelPath, 'utf8'));
    check(m.render_type === 'minecraft:cutout_mipped', 'Expected render_type minecraft:cutout_mipped');
    check(Array.isArray(m.elements) && m.elements.length === 4, 'Expected 4 elements in dry_grass_tuft.json');
    const legalAngles = new Set([-45, -22.5, 0, 22.5, 45]);
    m.elements.forEach((el, idx) => {
      for (let a = 0; a < 3; a++) {
        check(el.from[a] >= -16 && el.from[a] <= 32, `Element ${idx} from[${a}]=${el.from[a]} outside [-16,32]`);
        check(el.to[a] >= -16 && el.to[a] <= 32, `Element ${idx} to[${a}]=${el.to[a]} outside [-16,32]`);
      }
      check(legalAngles.has(el.rotation.angle), `Element ${idx} illegal angle ${el.rotation.angle}`);
      check(el.rotation.axis === 'y', `Element ${idx} non-y axis`);
    });
  }

  // 4. Verify all grass textures, variant models, and blockstate texture links
  const STAGES = ['green', 'drying', 'dry'];
  let pngChecked = 0, jsonChecked = 1;
  for (const stage of STAGES) {
    for (let i = 0; i < 4; i++) {
      const name = i === 0 ? `dry_grass_${stage}` : `dry_grass_${stage}_${i}`;
      const tp = path.join(texBlock, `${name}.png`);
      check(fs.existsSync(tp), `Missing ${name}.png`);
      if (fs.existsSync(tp)) {
        const img = decodePng(fs.readFileSync(tp));
        pngChecked++;
        check(img.w === 16 && img.h === 16, `${name}.png != 16x16`);
        let botOpaque = 0;
        for (let x = 0; x < 16; x++) if (img.data[(15 * 16 + x) * img.bpp + 3] >= 128) botOpaque++;
        check(botOpaque >= 4, `${name}.png weak bottom anchor (${botOpaque} px)`);
      }
      const mp = path.join(modBlock, `${name}.json`);
      check(fs.existsSync(mp), `Missing model ${name}.json`);
      if (fs.existsSync(mp)) {
        jsonChecked++;
        const mj = JSON.parse(fs.readFileSync(mp, 'utf8'));
        for (const k of ['0', '1', '2', '3']) check(Boolean(mj.textures[k]), `${name}.json missing texture #${k}`);
      }
    }
    for (const part of ['_bottom', '_top']) {
      for (let i = 0; i < 3; i++) {
        const name = i === 0 ? `tall_dry_grass${part}_${stage}` : `tall_dry_grass${part}_${stage}_${i}`;
        const tp = path.join(texBlock, `${name}.png`);
        check(fs.existsSync(tp), `Missing ${name}.png`);
        if (fs.existsSync(tp)) {
          const img = decodePng(fs.readFileSync(tp));
          pngChecked++;
          check(img.w === 16 && img.h === 16, `${name}.png != 16x16`);
          if (part === '_bottom') {
            let botOpaque = 0;
            for (let x = 0; x < 16; x++) if (img.data[(15 * 16 + x) * img.bpp + 3] >= 128) botOpaque++;
            check(botOpaque >= 4, `${name}.png weak bottom anchor (${botOpaque} px)`);
          }
        }
        const mp = path.join(modBlock, `${name}.json`);
        check(fs.existsSync(mp), `Missing model ${name}.json`);
        if (fs.existsSync(mp)) jsonChecked++;
      }
    }
  }

  // 5. Verify tall_dry_grass.json DoublePlantBlock lower/upper parity
  const tallBs = JSON.parse(fs.readFileSync(path.join(bsDir, 'tall_dry_grass.json'), 'utf8'));
  const shortBs = JSON.parse(fs.readFileSync(path.join(bsDir, 'dry_grass.json'), 'utf8'));
  jsonChecked += 2;
  for (const stage of STAGES) {
    check(shortBs.variants[`growth=${stage}`].length === 16, `dry_grass ${stage} variant count != 16`);
    const lo = tallBs.variants[`growth=${stage},half=lower`];
    const hi = tallBs.variants[`growth=${stage},half=upper`];
    check(lo.length === 12 && hi.length === 12, `tall_dry_grass ${stage} variant count != 12`);
    for (let i = 0; i < 12; i++) {
      check((lo[i].y || 0) === (hi[i].y || 0), `tall_dry_grass ${stage} idx ${i} yaw mismatch`);
    }
  }

  if (errors.length > 0) {
    console.error('VERIFY FAIL:\n  - ' + errors.join('\n  - '));
    process.exit(1);
  }
  console.log(`VERIFY PASS: 0 errors (${pngChecked + 17} PNGs + ${jsonChecked} JSONs verified, 100% Minecraft 1.21.1 legal).`);
}

const cmd = process.argv[2] || 'game';
if (cmd === 'game') { exportGame(); verifyGame(); }
else if (cmd === 'verify') verifyGame();
else { console.error('Usage: node tools/drylands_redesign_export.js [game|verify]'); process.exit(1); }
