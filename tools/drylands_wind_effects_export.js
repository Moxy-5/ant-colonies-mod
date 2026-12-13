#!/usr/bin/env node
/**
 * Drylands Wind & Weather Effects — Complete Asset Exporter & Verifier
 * Approved by user 2026-12-13 (drylands_wind_effects_studio.html v2 + First-Person Screen Dust Buildup FX).
 *
 * Exports & verifies 100% Minecraft 1.21.1 / GeckoLib 4 legal assets:
 *   1. Physical Rolling Tumbleweed (`antcolonies:tumbleweed`):
 *      - `geo/entity/tumbleweed.geo.json` (10-bone articulated bramble + golden dry-grass rig, 1:1 px scale)
 *      - `animations/entity/tumbleweed.animation.json` (`idle`, `snag_shudder`, `bounce_squash`, 20-tick `unbundle`)
 *      - `textures/entity/tumbleweed{,_silver,_copper}.png` (3 lossless 64x64 RGBA looks)
 *      - `data/antcolonies/loot_table/entities/tumbleweed.json` (useful survival + drylands botanical + rare drops)
 *   2. Physical Volumetric Dust Devil (`antcolonies:dust_devil`) + Screen Buildup Overlay:
 *      - `geo/entity/dust_devil.geo.json` (2-shell, 7-tier counter-spinning translucent vortex sheath core)
 *      - `animations/entity/dust_devil.animation.json` (`spin_up`, `swirl_loop`, `collapse`)
 *      - `textures/entity/dust_devil_sheath.png` (32x32 RGBA grayscale swirling wind bands, biome-tinted in code)
 *      - `textures/misc/dust_devil_overlay.png` (256x256 RGBA pixel-art HUD dust vignette, biome-tinted in code)
 *   3. Custom 16x16 Pixel-Art Particle Sheets & Particle JSONs (Dust Devil + Wind-Blown Dust Drifts + Debris):
 *      - `textures/particle/drylands_dust_puff_{0..3}.png` + `particles/drylands_dust_puff.json`
 *      - `textures/particle/drylands_dust_arc_{0..1}.png` + `particles/drylands_dust_arc.json`
 *      - `textures/particle/drylands_dust_drift_{0..1}.png` + `particles/drylands_dust_drift.json`
 *      - `textures/particle/drylands_dust_debris_{0..4}.png` + `particles/drylands_dust_debris.json`
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/drylands_wind_effects_export.js game
 *   node tools/drylands_wind_effects_export.js verify
 */
'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const RES = path.join(ROOT, 'savanna', 'src', 'main', 'resources');
const ASSETS = path.join(RES, 'assets', 'antcolonies');
const DATA = path.join(RES, 'data', 'antcolonies');
const NS = 'antcolonies';

// ============================================================================
// 1. DETERMINISTIC PRNG & ZERO-DEP LOSSLESS RGBA PNG ENCODER
// ============================================================================
function mulberry32(a) {
  return function() {
    a |= 0; a = a + 0x6D2B79F5 | 0;
    let t = Math.imul(a ^ a >>> 15, 1 | a);
    t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t;
    return ((t ^ t >>> 14) >>> 0) / 4294967296;
  };
}
const clamp = (v, lo, hi) => Math.max(lo, Math.min(hi, v));
const lerp = (a, b, t) => a + (b - a) * t;
const smoothstep = (e0, e1, x) => { const t = clamp((x - e0) / (e1 - e0), 0, 1); return t * t * (3 - 2 * t); };
const round3 = (n) => Math.round(n * 1000) / 1000;

class Img {
  constructor(w, h) {
    this.w = w; this.h = h;
    this.data = new Uint8Array(w * h * 4);
  }
  set(x, y, r, g, b, a = 255) {
    x = Math.round(x); y = Math.round(y);
    if (x < 0 || x >= this.w || y < 0 || y >= this.h) return;
    const i = (y * this.w + x) * 4;
    this.data[i] = clamp(Math.round(r), 0, 255);
    this.data[i + 1] = clamp(Math.round(g), 0, 255);
    this.data[i + 2] = clamp(Math.round(b), 0, 255);
    this.data[i + 3] = clamp(Math.round(a), 0, 255);
  }
  clear(x, y) { this.set(x, y, 0, 0, 0, 0); }
  blit(src, ox, oy) {
    for (let y = 0; y < src.h; y++) {
      for (let x = 0; x < src.w; x++) {
        const si = (y * src.w + x) * 4;
        if (src.data[si + 3] > 0) {
          this.set(ox + x, oy + y, src.data[si], src.data[si + 1], src.data[si + 2], src.data[si + 3]);
        }
      }
    }
  }
  toPngBuffer() {
    const crcTable = new Uint32Array(256);
    for (let n = 0; n < 256; n++) {
      let c = n;
      for (let k = 0; k < 8; k++) c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
      crcTable[n] = c >>> 0;
    }
    const crc32 = (buf) => {
      let c = 0xFFFFFFFF;
      for (let i = 0; i < buf.length; i++) c = crcTable[(c ^ buf[i]) & 0xFF] ^ (c >>> 8);
      return (c ^ 0xFFFFFFFF) >>> 0;
    };
    const chunk = (type, payload) => {
      const len = Buffer.alloc(4); len.writeUInt32BE(payload.length, 0);
      const t = Buffer.from(type, 'ascii');
      const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(Buffer.concat([t, payload])), 0);
      return Buffer.concat([len, t, payload, crc]);
    };
    const ihdr = Buffer.alloc(13);
    ihdr.writeUInt32BE(this.w, 0); ihdr.writeUInt32BE(this.h, 4);
    ihdr[8] = 8; ihdr[9] = 6; // 8-bit RGBA
    const raw = Buffer.alloc(this.h * (1 + this.w * 4));
    for (let y = 0; y < this.h; y++) {
      raw[y * (1 + this.w * 4)] = 0;
      raw.set(this.data.subarray(y * this.w * 4, (y + 1) * this.w * 4), y * (1 + this.w * 4) + 1);
    }
    const idat = zlib.deflateSync(raw, { level: 9 });
    return Buffer.concat([
      Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
      chunk('IHDR', ihdr), chunk('IDAT', idat), chunk('IEND', Buffer.alloc(0))
    ]);
  }
}

function writeFileSafe(filePath, content) {
  fs.mkdirSync(path.dirname(filePath), { recursive: true });
  fs.writeFileSync(filePath, content);
}

// ============================================================================
// 2. TEXTURE GENERATORS (EXACT MATCH TO APPROVED v2 STUDIO)
// ============================================================================
function genNoiseTile(baseHex, variance, seed, stripes = false) {
  const img = new Img(16, 16);
  const br = (baseHex >> 16) & 255, bg = (baseHex >> 8) & 255, bb = baseHex & 255;
  const rng = mulberry32(seed);
  for (let y = 0; y < 16; y++) {
    for (let x = 0; x < 16; x++) {
      let d = (rng() - 0.5) * variance * 2;
      if (stripes) d += Math.sin(x * 1.1 + y * 0.15) * 9;
      img.set(x, y, br + d, bg + d * 0.92, bb + d * 0.85, 255);
    }
  }
  return img;
}

function genGrassPlumeTile(lookKey) {
  const img = new Img(16, 16);
  const rng = mulberry32(111);
  const lo = lookKey === 'silver' ? [168, 158, 132] : lookKey === 'copper' ? [168, 86, 40] : [142, 104, 46];
  const hi = lookKey === 'silver' ? [232, 224, 198] : lookKey === 'copper' ? [226, 146, 64] : [234, 194, 102];
  for (let i = 0; i < 8; i++) {
    const bx = 2 + Math.floor((i + 0.5) * 1.5 + (rng() - 0.5) * 1.2);
    const h = 9 + Math.floor(rng() * 6);
    const lean = (rng() - 0.5) * 2.4;
    for (let y = 0; y < h; y++) {
      const t = y / Math.max(1, h - 1);
      const gx = clamp(Math.round(bx + lean * t * t), 0, 15);
      const gy = 15 - y;
      const n = (rng() - 0.5) * 14;
      img.set(gx, gy, lerp(lo[0], hi[0], t) + n, lerp(lo[1], hi[1], t) + n, lerp(lo[2], hi[2], t) + n, 255);
      if (y < 3 && gx + 1 < 16) img.set(gx + 1, gy, lerp(lo[0], hi[0], t) - 12, lerp(lo[1], hi[1], t) - 10, lerp(lo[2], hi[2], t) - 6, 255);
    }
  }
  return img;
}

function genTumbleweedSprayTile(lookKey) {
  const img = new Img(16, 16);
  const rng = mulberry32(lookKey === 'bramble' ? 3031 : lookKey === 'silver' ? 4041 : 5051);
  const woodDark = lookKey === 'silver' ? [118, 108, 95] : lookKey === 'copper' ? [82, 58, 42] : [94, 72, 50];
  const woodMid  = lookKey === 'silver' ? [168, 158, 142] : lookKey === 'copper' ? [126, 92, 66] : [138, 112, 82];
  const woodTip  = lookKey === 'silver' ? [216, 208, 192] : lookKey === 'copper' ? [178, 142, 102] : [196, 178, 144];
  const grassLo  = lookKey === 'silver' ? [184, 174, 146] : lookKey === 'copper' ? [184, 96, 44] : [188, 142, 62];
  const grassHi  = lookKey === 'silver' ? [232, 224, 198] : lookKey === 'copper' ? [222, 144, 62] : [236, 198, 108];

  const strokeCurve = (x0, y0, x1, y1, bow, colA, colB, addThorns) => {
    for (let i = 0; i <= 22; i++) {
      const t = i / 22;
      const arch = Math.sin(t * Math.PI) * bow;
      const x = Math.round(lerp(x0, x1, t) + arch);
      const y = Math.round(lerp(y0, y1, t) - arch * 0.45);
      if (x < 0 || x > 15 || y < 0 || y > 15 || Math.hypot(x - 7.5, y - 7.5) > 7.7) continue;
      const n = (rng() - 0.5) * 18;
      img.set(x, y, lerp(colA[0], colB[0], t) + n, lerp(colA[1], colB[1], t) + n, lerp(colA[2], colB[2], t) + n, 255);
      if (addThorns && i % 5 === 2 && rng() < 0.7) {
        img.set(clamp(x + (rng() < 0.5 ? 1 : -1), 1, 14), clamp(y + (rng() < 0.5 ? 1 : -1), 1, 14), woodTip[0], woodTip[1], woodTip[2], 255);
      }
    }
  };
  strokeCurve(1, 12, 14, 3, 2.2, woodDark, woodTip, true);
  strokeCurve(2, 3, 14, 13, -2.0, woodDark, woodMid, true);
  strokeCurve(1, 7, 15, 8, 2.6, woodMid, woodTip, true);
  strokeCurve(6, 1, 9, 15, -2.2, woodDark, woodMid, true);
  strokeCurve(3, 14, 12, 2, -1.8, woodMid, woodTip, false);
  strokeCurve(2, 13, 8, 2, 1.8, grassLo, grassHi, false);
  strokeCurve(13, 12, 7, 1, -1.9, grassLo, grassHi, false);
  strokeCurve(1, 9, 12, 4, 1.4, grassLo, grassHi, false);
  strokeCurve(4, 14, 14, 9, -1.5, grassLo, grassHi, false);
  for (const [sx, sy] of [[4,3],[12,4],[13,10],[3,11],[8,2],[11,13]]) {
    img.set(sx, sy, grassHi[0], grassHi[1], grassHi[2], 255);
    if (rng() < 0.65) img.set(clamp(sx+1,0,15), clamp(sy-1,0,15), grassHi[0]+10, grassHi[1]+8, grassHi[2]+6, 255);
  }
  for (const [hx, hy] of [[6,6],[9,6],[6,9],[10,8],[8,11],[5,5]]) {
    if (rng() < 0.78) img.clear(hx, hy);
  }
  return img;
}

// 64x64 Tumbleweed Entity Texture Sheet:
// (0,0): bramble+grass spray | (16,0): golden grass plume | (32,0): dark wood | (48,0): pale thorn wood
// (0,16): peeking feather    | (16,16): amber seed pod    | (32,16): golden loot knot
function genTumbleweedSheet(lookKey) {
  const sheet = new Img(64, 64);
  sheet.blit(genTumbleweedSprayTile(lookKey), 0, 0);
  sheet.blit(genGrassPlumeTile(lookKey), 16, 0);
  const darkHex = lookKey === 'silver' ? 0x867D70 : lookKey === 'copper' ? 0x5E4230 : 0x6E563E;
  const paleHex = lookKey === 'silver' ? 0xD2C9BA : lookKey === 'copper' ? 0xB88C64 : 0xC2B298;
  sheet.blit(genNoiseTile(darkHex, 14, 155, true), 32, 0);
  sheet.blit(genNoiseTile(paleHex, 12, 156, true), 48, 0);

  // Peeking eagle feather card at (0,16)
  const feather = new Img(16, 16);
  for (let i = 2; i < 14; i++) {
    feather.set(i, 15 - i, 248, 244, 232, 255);
    feather.set(clamp(i - 1, 0, 15), 15 - i, 224, 214, 194, 255);
    if (i > 4 && i < 12) feather.set(i, 14 - i, 148, 118, 86, 255);
  }
  sheet.blit(feather, 0, 16);

  // Amber dry pod at (16,16)
  sheet.blit(genNoiseTile(0xC45A2C, 18, 222, false), 16, 16);

  // Golden glinting loot knot at (32,16)
  const loot = new Img(16, 16);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const d = Math.hypot(x - 7.5, y - 7.5);
    const hi = d < 4.5;
    loot.set(x, y, hi ? 255 : 228, hi ? 238 : 172, hi ? 132 : 48, 255);
  }
  sheet.blit(loot, 32, 16);
  return sheet;
}

// 32x32 Grayscale Translucent Vortex Sheath Texture (biome-tinted dynamically in Java!)
function genDustDevilSheath() {
  const img = new Img(32, 32);
  const rng = mulberry32(8842);
  for (let y = 0; y < 32; y++) {
    for (let x = 0; x < 32; x++) {
      const s1 = Math.sin(((x + y * 1.15) / 32) * Math.PI * 6);
      const s2 = Math.cos(((x * 2 - y * 0.7) / 32) * Math.PI * 4);
      const band = 0.55 + 0.30 * s1 + 0.15 * s2 + (rng() - 0.5) * 0.20;
      const vertFade = Math.sin(((y + 0.5) / 32) * Math.PI);
      const a = clamp(Math.round((band * 0.72 + 0.18) * (0.45 + 0.55 * vertFade) * 232), 0, 232);
      const lum = clamp(Math.round(218 + s1 * 24 + (rng() - 0.5) * 20), 168, 255);
      if (a > 30) img.set(x, y, lum, Math.round(lum * 0.98), Math.round(lum * 0.95), a);
    }
  }
  return img;
}

// 256x256 Crisp Pixel-Art First-Person Screen Dust Vignette Overlay (nearest-neighbor 128x128 upscaled 2x)
function genScreenDustOverlay() {
  const sz = 128;
  const img = new Img(256, 256);
  const rng = mulberry32(90913);
  for (let y = 0; y < sz; y++) {
    for (let x = 0; x < sz; x++) {
      const nx = (x / (sz - 1)) * 2 - 1;
      const ny = (y / (sz - 1)) * 2 - 1;
      const edge = Math.max(Math.abs(nx), Math.abs(ny)) * 0.58 + Math.hypot(nx, ny) * 0.42;
      const swirl = Math.sin(Math.atan2(ny, nx) * 5.0 + edge * 9.0) * 0.09
                  + Math.cos(nx * 11.0 - ny * 7.0) * 0.07;
      const grain = (rng() - 0.5) * 0.16;
      // Deeper inward creep + solid full-bleed rim so overscan (>=1.05x) stays 100% sealed to screen borders!
      const v = smoothstep(0.34, 0.96, edge + swirl + grain);
      const lum = clamp(Math.round(220 + (rng() - 0.5) * 42 - (1 - v) * 22), 160, 255);
      const a = clamp(Math.round(Math.pow(v, 1.15) * 246), 0, 246);
      if (a > 0) {
        const g = Math.round(lum * 0.98), b = Math.round(lum * 0.94);
        img.set(x * 2, y * 2, lum, g, b, a);
        img.set(x * 2 + 1, y * 2, lum, g, b, a);
        img.set(x * 2, y * 2 + 1, lum, g, b, a);
        img.set(x * 2 + 1, y * 2 + 1, lum, g, b, a);
      }
    }
  }
  return img;
}

// 16x16 Particle Sprites
function genParticleSprites() {
  const out = {};
  // 4 billowing physical earth dust puffs (grayscale for biome tinting)
  for (let k = 0; k < 4; k++) {
    const img = new Img(16, 16);
    const rng = mulberry32(201 + k * 63);
    const lobes = k === 1 ? [[6,8,5.8],[10,8,5.4],[8,10,5.0],[7,5,4.6],[11,6,4.0]]
                : k === 2 ? [[6,7,4.8],[10,8,4.6],[8,6,4.4],[7,10,3.8]]
                : k === 3 ? [[5,6,3.4],[10,7,3.8],[7,10,3.4],[11,11,2.8],[4,11,2.4]]
                : [[7,7,5.4],[10,8,4.8],[6,10,4.5],[9,5,4.2]];
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      let v = 0;
      for (const [lx, ly, lr] of lobes) {
        const d = Math.hypot(x - lx, y - ly) / lr;
        if (d < 1) v = Math.max(v, Math.pow(1 - d * d, 0.72));
      }
      if (v > 0.16) {
        const shadeY = lerp(1.08, 0.80, y / 15);
        const grain = (rng() - 0.5) * 28;
        const lum = clamp((232 + v * 23) * shadeY + grain, 155, 255);
        const a = clamp(v * (k === 2 ? 225 : 252) + grain * 0.4, 0, 252);
        img.set(x, y, lum, lum * 0.97, lum * 0.93, a);
      }
    }
    out[`drylands_dust_puff_${k}`] = img;
  }

  // 2 bold curved vortex wind arcs
  {
    const img = new Img(16, 16);
    for (let x = 1; x < 15; x++) {
      const t = (x - 1) / 13, cy = 9.5 - Math.sin(t * Math.PI) * 5.0, env = Math.sin(t * Math.PI);
      for (let dy = -2; dy <= 2; dy++) {
        const a = Math.max(0, 1 - Math.abs(dy) * 0.46) * env * 240;
        if (a > 24) img.set(x, Math.round(cy + dy), 250 - dy * 10, 246 - dy * 10, 238 - dy * 10, a);
      }
    }
    out['drylands_dust_arc_0'] = img;
  }
  {
    const img = new Img(16, 16);
    for (let x = 1; x < 15; x++) {
      const t = (x - 1) / 13, env = Math.sin(t * Math.PI);
      const y1 = Math.round(6 - Math.sin(t * Math.PI) * 2.8);
      const y2 = Math.round(11.5 - Math.sin(t * Math.PI) * 2.4);
      img.set(x, y1, 255, 252, 246, env * 232);
      img.set(x, y1 + 1, 236, 230, 222, env * 155);
      img.set(x, y2, 246, 240, 232, env * 210);
    }
    out['drylands_dust_arc_1'] = img;
  }

  // 4 upgraded ground-skimming streamers & boulder/log crest peel banners (`drylands_dust_drift_0..3`)
  {
    const img = new Img(16, 16), rng = mulberry32(1001);
    for (let x = 0; x < 16; x++) {
      const env = Math.pow(Math.sin(((x + 0.5) / 16) * Math.PI), 0.75);
      const cy1 = 8 + Math.sin(x * 0.55) * 1.4, cy2 = 9.5 + Math.cos(x * 0.48) * 1.2;
      for (let y = 3; y <= 13; y++) {
        const d = Math.min(Math.abs(y - cy1) / 2.6, Math.abs(y - cy2) / 2.2);
        if (d < 1) {
          const shade = lerp(1.06, 0.84, (y - 3) / 10);
          const a = (1 - d * d) * env * (188 + rng() * 48);
          const l = clamp(244 * shade + (rng() - 0.5) * 20, 175, 255);
          if (a > 16) img.set(x, y, l, l * 0.98, l * 0.94, a);
        }
      }
    }
    out['drylands_dust_drift_0'] = img;
  }
  {
    const img = new Img(16, 16), rng = mulberry32(1002);
    for (let x = 0; x < 16; x++) {
      const t = x / 15, env = Math.sin(Math.pow(t, 0.65) * Math.PI);
      const cy = 8.2 + Math.sin(t * 5.2) * 1.1, halfH = lerp(1.8, 3.6, t);
      for (let y = 3; y <= 13; y++) {
        const d = Math.abs(y - cy) / halfH;
        if (d < 1) {
          const a = (1 - d) * env * (175 + rng() * 55);
          const l = clamp(248 - d * 24 + (rng() - 0.5) * 18, 175, 255);
          if (a > 14) img.set(x, y, l, l * 0.98, l * 0.94, a);
        }
      }
    }
    out['drylands_dust_drift_1'] = img;
  }
  {
    const img = new Img(16, 16), rng = mulberry32(1003);
    for (let x = 0; x < 16; x++) {
      const t = x / 15, env = Math.pow(Math.sin(t * Math.PI), 0.65);
      const cy = 11.2 - Math.pow(t, 0.55) * 5.2 + Math.sin(x * 0.6) * 0.8, halfH = lerp(2.2, 4.0, t);
      for (let y = 1; y <= 14; y++) {
        const d = Math.abs(y - cy) / halfH;
        if (d < 1) {
          const shade = lerp(1.06, 0.82, y / 15);
          const a = (1 - d * d) * env * (210 + rng() * 40);
          const l = clamp(242 * shade + (rng() - 0.5) * 20, 170, 255);
          if (a > 16) img.set(x, y, l, l * 0.98, l * 0.94, a);
        }
      }
    }
    out['drylands_dust_drift_2'] = img;
  }
  {
    const img = new Img(16, 16), rng = mulberry32(1004);
    for (let x = 0; x < 16; x++) {
      const t = x / 15, env = Math.sin(t * Math.PI);
      const cy = 6.5 + Math.sin(t * Math.PI * 1.4) * 3.4;
      for (let y = 2; y <= 14; y++) {
        const d = Math.abs(y - cy) / 3.2;
        if (d < 1) {
          const a = (1 - d) * env * (190 + rng() * 48);
          const l = clamp(238 + (rng() - 0.5) * 24, 172, 255);
          if (a > 18) img.set(x, y, l, l * 0.97, l * 0.93, a);
        }
      }
    }
    out['drylands_dust_drift_3'] = img;
  }

  // 4 crisp Minecraft Dust Pellets (`drylands_dust_pellet_0..3`: fine skipping sand grains + chunky shaded voxel earth crumbs!)
  {
    const sq = (img, x0, y0, w, h, hi, lo) => {
      for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) {
        const l = (y === y0 || x === x0) ? hi : lo;
        img.set(x, y, l, l * 0.97, l * 0.92, 255);
      }
    };
    const p0 = new Img(16, 16);
    sq(p0, 5, 6, 3, 3, 252, 206); sq(p0, 10, 9, 2, 2, 238, 184); sq(p0, 3, 10, 2, 2, 224, 172);
    out['drylands_dust_pellet_0'] = p0;

    const p1 = new Img(16, 16);
    sq(p1, 2, 7, 3, 2, 248, 198); sq(p1, 7, 5, 2, 2, 255, 214); sq(p1, 11, 8, 3, 2, 236, 182); sq(p1, 6, 10, 2, 2, 218, 168);
    out['drylands_dust_pellet_1'] = p1;

    const p2 = new Img(16, 16), rng2 = mulberry32(8810);
    for (let y = 5; y < 11; y++) for (let x = 5; x < 11; x++) {
      let base = 212 + (rng2() - 0.5) * 34 + (y === 5 ? 28 : y === 10 ? -36 : 0) + (x === 5 ? 14 : x === 10 ? -22 : 0);
      p2.set(x, y, base, base * 0.96, base * 0.90, 255);
    }
    out['drylands_dust_pellet_2'] = p2;

    const p3 = new Img(16, 16), rng3 = mulberry32(8811);
    for (let y = 4; y < 9; y++) for (let x = 3; x < 8; x++) {
      if (x === 3 && y === 4) continue;
      const base = 206 + (rng3() - 0.5) * 32 + (y === 4 ? 26 : y === 8 ? -32 : 0);
      p3.set(x, y, base, base * 0.96, base * 0.90, 255);
    }
    for (let y = 9; y < 12; y++) for (let x = 9; x < 12; x++) {
      const base = 224 + (rng3() - 0.5) * 26 + (y === 9 ? 22 : y === 11 ? -28 : 0);
      p3.set(x, y, base, base * 0.96, base * 0.90, 255);
    }
    out['drylands_dust_pellet_3'] = p3;
  }

  // Saltation grit flecks & grounded footstep kick-up puff
  {
    const g0 = new Img(16, 16);
    for (const [gx, gy, a] of [[3,9,235],[4,9,170],[8,6,250],[12,10,220],[13,10,145],[6,12,205],[10,8,195]]) {
      g0.set(gx, gy, 252, 248, 238, a);
    }
    out['drylands_dust_grit_0'] = g0;
  }

  // 5 contextual debris sprites (golden straw, silver bark curl, olive leaf, copper Mopane leaf, thorn twig)
  {
    const i0 = new Img(16, 16);
    for (let i = 2; i < 14; i++) { const y = 14 - Math.round(i * 0.75); i0.set(i, y, 232, 194, 102, 255); i0.set(i, y + 1, 186, 146, 66, 255); }
    out['drylands_dust_debris_0'] = i0;

    const i1 = new Img(16, 16);
    for (let y = 4; y < 12; y++) for (let x = 5; x < 11; x++) if (Math.abs(x - 7.5) + Math.abs(y - 7.5) * 0.6 < 3.6) {
      const hi = x < 8; i1.set(x, y, hi ? 222 : 168, hi ? 216 : 160, hi ? 204 : 148, 255);
    }
    out['drylands_dust_debris_1'] = i1;

    const i2 = new Img(16, 16);
    for (let y = 4; y < 12; y++) for (let x = 4; x < 12; x++) if (Math.hypot((x - 7.5) * 0.9, (y - 7.5) * 1.25) < 3.4) {
      i2.set(x, y, y < 8 ? 104 : 76, y < 8 ? 128 : 98, y < 8 ? 64 : 48, 255);
    }
    out['drylands_dust_debris_2'] = i2;

    const i3 = new Img(16, 16);
    for (let y = 4; y < 12; y++) for (let x = 3; x < 13; x++) if (Math.hypot(Math.abs(x - 7.5) - 2.1, (y - 8) * 0.95) < 2.6) {
      i3.set(x, y, 198, 108, 48, 255);
    }
    out['drylands_dust_debris_3'] = i3;

    const i4 = new Img(16, 16);
    for (let i = 3; i < 13; i++) {
      i4.set(i, 15 - i, 122, 96, 68, 255);
      if (i === 7) { i4.set(8, 7, 178, 156, 126, 255); i4.set(9, 6, 178, 156, 126, 255); }
    }
    out['drylands_dust_debris_4'] = i4;
  }
  return out;
}

// ============================================================================
// 3. GECKOLIB 4 GEOMETRY BUILDERS (`tumbleweed.geo.json` & `dust_devil.geo.json`)
// ============================================================================
function uvRect(u, v, uw, vh) {
  return {
    north: { uv: [u, v], uv_size: [uw, vh] },
    south: { uv: [u, v], uv_size: [uw, vh] },
    east:  { uv: [u, v], uv_size: [uw, vh] },
    west:  { uv: [u, v], uv_size: [uw, vh] },
    up:    { uv: [u, v], uv_size: [uw, vh] },
    down:  { uv: [u, v], uv_size: [uw, vh] }
  };
}
function cardUv(u, v, uw, vh) {
  return {
    north: { uv: [u, v], uv_size: [uw, vh] },
    south: { uv: [u, v], uv_size: [uw, vh] },
    east:  { uv: [u, v], uv_size: [0, 0] },
    west:  { uv: [u, v], uv_size: [0, 0] },
    up:    { uv: [u, v], uv_size: [0, 0] },
    down:  { uv: [u, v], uv_size: [0, 0] }
  };
}
function cube(cx, cy, cz, sx, sy, sz, rot, uvObj) {
  const c = {
    origin: [round3(cx - sx / 2), round3(cy - sy / 2), round3(cz - sz / 2)],
    size: [round3(sx), round3(sy), round3(sz)],
    uv: uvObj
  };
  if (rot && (rot[0] || rot[1] || rot[2])) {
    c.pivot = [round3(cx), round3(cy), round3(cz)];
    c.rotation = rot.map(round3);
  }
  return c;
}

// 10-Bone Articulated Bramble & Golden Dry-Grass Tumbleweed (1:1 Minecraft px, MODEL_SCALE = 1.0, ~0.94b diameter)
function buildTumbleweedGeo() {
  const CY = 7.4; // center height in model px -> exact minY >= 0.0!
  const UV_SPRAY = cardUv(0, 0, 16, 16);
  const UV_GRASS = cardUv(16, 0, 16, 16);
  const UV_DARK  = uvRect(32, 0, 16, 16);
  const UV_PALE  = uvRect(48, 0, 16, 16);
  const UV_FEATH = cardUv(0, 16, 16, 16);
  const UV_POD   = uvRect(16, 16, 16, 16);
  const UV_LOOT  = uvRect(32, 16, 16, 16);

  const makePetalCubes = (dirDeg, variant) => {
    // Build in +Z space around core center CY, then rotate bone by dirDeg around Y!
    const rad = (dirDeg * Math.PI) / 180;
    const rotPt = (x, y, z) => [
      x * Math.cos(rad) + z * Math.sin(rad),
      CY + y,
      -x * Math.sin(rad) + z * Math.cos(rad)
    ];
    const t = variant % 2 === 0 ? 1 : -1;
    const list = [];
    const addBox = (lx, ly, lz, sx, sy, sz, rx, ry, rz, uvObj) => {
      const [wx, wy, wz] = rotPt(lx, ly, lz);
      list.push(cube(wx, wy, wz, sx, sy, sz, [rx, ry + dirDeg, rz], uvObj));
    };
    // 3 curved bramble & golden dry-grass cutout sprays
    addBox(0, 0.8, 4.6, 10.6, 9.6, 0.02, 14, t * 8, t * 14, UV_SPRAY);
    addBox(-2.6, 0.4, 3.6, 8.4, 8.6, 0.02, 9, -38, 10, UV_SPRAY);
    addBox(2.6, 0.6, 3.6, 8.4, 8.6, 0.02, 9, 38, -10, UV_SPRAY);
    // Woven golden dry-grass plumes bursting diagonally!
    addBox(1.0, 1.4, 5.3, 7.6, 8.0, 0.02, 28, t * 18, 14, UV_GRASS);
    addBox(-1.4, -0.4, 4.7, 6.8, 7.0, 0.02, -20, -24, -12, UV_GRASS);
    // Sculpted angled 3D woody ribs (dark inner -> sun-bleached outer thorn tips!)
    addBox(0, -0.2, 2.4, 1.1, 1.1, 5.4, -12, t * 10, 0, UV_DARK);
    addBox(-2.2, 1.8, 4.8, 6.0, 1.0, 1.0, 14, -24, 22.5, UV_DARK);
    addBox(2.2, -1.2, 4.9, 5.6, 1.0, 1.0, -14, 24, -22.5, UV_PALE);
    addBox(2.0, 1.0, 5.2, 1.0, 6.2, 1.0, 22.5, 12, -16, UV_DARK);
    addBox(-2.1, 0.6, 5.1, 1.0, 6.0, 1.0, 20, -12, 18, UV_PALE);
    addBox(3.4, 2.8, 6.0, 0.9, 0.9, 3.0, -24, 24, 10, UV_PALE);
    addBox(-3.2, -1.6, 5.9, 0.9, 0.9, 2.8, 20, -26, -10, UV_PALE);
    return list;
  };

  return {
    format_version: '1.12.0',
    'minecraft:geometry': [{
      description: {
        identifier: 'geometry.tumbleweed',
        texture_width: 64,
        texture_height: 64,
        visible_bounds_width: 1.6,
        visible_bounds_height: 1.6,
        visible_bounds_offset: [0.0, 0.5, 0.0]
      },
      bones: [
        { name: 'root', pivot: [0, 0, 0] },
        {
          name: 'core', parent: 'root', pivot: [0, CY, 0],
          cubes: [
            cube(0, CY, 0, 1.2, 6.0, 1.2, [22.5, 12, 22.5], UV_DARK),
            cube(0, CY, 0, 6.2, 1.1, 1.1, [-22.5, 45, 14], UV_DARK),
            cube(0, CY + 0.4, 0, 1.1, 1.1, 6.0, [14, -22.5, 22.5], UV_PALE),
            cube(0, CY + 0.5, 0, 8.0, 7.4, 0.02, [10, 22.5, 5], UV_GRASS),
            cube(0, CY + 0.5, 0, 8.0, 7.4, 0.02, [-10, 112.5, -5], UV_GRASS),
            cube(0, CY + 0.3, 0, 7.4, 7.0, 0.02, [12, 67.5, 8], UV_SPRAY)
          ]
        },
        { name: 'bundle_s', parent: 'core', pivot: [0, CY - 2.4, 1.2],  cubes: makePetalCubes(0, 0) },
        { name: 'bundle_n', parent: 'core', pivot: [0, CY - 2.4, -1.2], cubes: makePetalCubes(180, 1) },
        { name: 'bundle_e', parent: 'core', pivot: [1.2, CY - 2.4, 0],  cubes: makePetalCubes(90, 2) },
        { name: 'bundle_w', parent: 'core', pivot: [-1.2, CY - 2.4, 0], cubes: makePetalCubes(270, 3) },
        {
          name: 'bundle_top', parent: 'core', pivot: [0, CY + 2.8, -3.2],
          cubes: [
            cube(0, CY + 4.8, 0, 10.4, 8.6, 0.02, [66, 20, 6], UV_SPRAY),
            cube(0, CY + 4.8, 0, 10.4, 8.6, 0.02, [66, 110, -6], UV_SPRAY),
            cube(0.8, CY + 5.6, -0.6, 7.8, 7.4, 0.02, [45, 48, 12], UV_GRASS),
            cube(0, CY + 5.4, 0, 7.2, 1.0, 1.0, [12, 22.5, 14], UV_DARK),
            cube(0, CY + 5.3, 0, 1.0, 1.0, 7.0, [-14, -22.5, 12], UV_PALE),
            cube(1.8, CY + 6.5, 1.4, 0.9, 2.6, 0.9, [22.5, 22.5, -22.5], UV_PALE)
          ]
        },
        {
          name: 'bundle_bot', parent: 'core', pivot: [0, CY - 4.4, 0],
          cubes: [
            cube(0, CY - 4.5, 0, 9.8, 8.2, 0.02, [78, 30, 0], UV_SPRAY),
            cube(0, CY - 4.5, 0, 9.8, 8.2, 0.02, [78, 120, 0], UV_SPRAY),
            cube(0, CY - 4.9, 0, 6.6, 1.0, 1.0, [8, 22.5, 0], UV_DARK),
            cube(0, CY - 4.9, 0, 1.0, 1.0, 6.6, [-8, 22.5, 0], UV_PALE)
          ]
        },
        {
          name: 'snagged_clues', parent: 'core', pivot: [0, CY, 0],
          cubes: [
            cube(4.8, CY + 3.6, 3.6, 4.4, 4.4, 0.02, [20, 38, -20], UV_FEATH),
            cube(-4.6, CY + 2.2, 4.2, 1.8, 1.5, 1.5, [22.5, 35, 12], UV_POD),
            cube(2.4, CY - 2.4, -4.9, 1.6, 1.6, 1.4, [-18, 28, 22.5], UV_POD)
          ]
        },
        {
          name: 'snagged_loot', parent: 'core', pivot: [0, CY, 0],
          cubes: [
            cube(0, CY, 0, 2.5, 2.5, 2.5, [22.5, 45, 22.5], UV_LOOT),
            cube(-2.0, CY - 0.5, 0.8, 5.2, 0.9, 0.9, [18, 35, 28], UV_DARK),
            cube(1.8, CY + 0.4, -0.6, 4.8, 0.9, 0.9, [-22.5, -28, -18], UV_PALE)
          ]
        }
      ]
    }]
  };
}

function buildTumbleweedAnims() {
  const unb = {
    animation_length: 1.0,
    loop: 'hold_on_last_frame',
    bones: {
      core: {
        position: { '0.0': [0, 0, 0], '0.15': [0, 1.6, 0], '0.35': [0, -1.8, 0], '0.7': [0, -4.2, 0], '1.0': [0, -4.5, 0] },
        rotation: { '0.0': [0, 0, 0], '0.08': [0, 0, 7], '0.16': [0, 0, -6], '0.24': [0, 0, 0] },
        scale:    { '0.0': [1, 1, 1], '0.82': [1, 1, 1], '1.0': [0.45, 0.45, 0.45] }
      },
      bundle_s:   { rotation: { '0.0': [0, 0, 0], '0.18': [-6, 0, 0], '0.58': [90, 0, 0], '0.72': [82, 0, 0] } },
      bundle_n:   { rotation: { '0.0': [0, 0, 0], '0.20': [6, 0, 0],  '0.62': [-92, 0, 0], '0.75': [-84, 0, 0] } },
      bundle_e:   { rotation: { '0.0': [0, 0, 0], '0.22': [0, 0, -6], '0.65': [0, 0, 92],  '0.78': [0, 0, 84] } },
      bundle_w:   { rotation: { '0.0': [0, 0, 0], '0.19': [0, 0, 6],  '0.60': [0, 0, -88], '0.74': [0, 0, -80] } },
      bundle_top: { rotation: { '0.0': [0, 0, 0], '0.14': [8, 0, 0],  '0.58': [-104, 0, 0], '0.72': [-98, 0, 0] } },
      bundle_bot: { position: { '0.0': [0, 0, 0], '0.65': [0, -1.0, 0] } },
      snagged_clues: { scale: { '0.0': [1, 1, 1], '0.15': [0, 0, 0] } },
      snagged_loot: {
        position: { '0.0': [0, 0, 0], '0.22': [0, 0, 0], '0.62': [0, 13.5, 0], '0.85': [0, 10.0, 0] },
        rotation: { '0.20': [0, 0, 0], '0.85': [0, 540, 0] },
        scale:    { '0.0': [0, 0, 0], '0.20': [0, 0, 0], '0.32': [1.0, 1.0, 1.0], '0.80': [0.95, 0.95, 0.95], '0.88': [0, 0, 0] }
      }
    },
    timeline: {
      '0.05': 'crackle;',
      '0.55': 'loot_pop;',
      '0.95': 'crumble;'
    }
  };
  return {
    format_version: '1.8.0',
    animations: {
      idle: {
        loop: true,
        animation_length: 2.0,
        bones: {
          snagged_loot: { scale: { '0.0': [0, 0, 0] } },
          core: { rotation: { '0.0': [0, 0, 0], '1.0': [0, 0, 2.5], '2.0': [0, 0, 0] } }
        }
      },
      snag_shudder: {
        loop: true,
        animation_length: 0.6,
        bones: {
          snagged_loot: { scale: { '0.0': [0, 0, 0] } },
          core: {
            rotation: { '0.0': [0, 0, 0], '0.15': [4, 0, 6.5], '0.3': [-3, 0, -6], '0.45': [3.5, 0, 5.5], '0.6': [0, 0, 0] }
          }
        }
      },
      bounce_squash: {
        animation_length: 0.35,
        bones: {
          snagged_loot: { scale: { '0.0': [0, 0, 0] } },
          root: {
            scale: { '0.0': [1.14, 0.78, 1.14], '0.15': [0.93, 1.12, 0.93], '0.26': [1.03, 0.97, 1.03], '0.35': [1, 1, 1] }
          }
        }
      },
      unbundle: unb
    }
  };
}

// Physical 3D Volumetric Dust Devil Core Geo (2 counter-spinning shells x 7 tapered 8-sided rings = 15 bones!)
// Render with RenderType.entityTranslucent + dynamic biome RGB tint!
function buildDustDevilGeo() {
  const tiers = 7;
  const H_PX = 128; // 8.0 blocks tall at MODEL_SCALE = 1.0 (scalable 0.65x..1.25x per devil!)
  const UV_SHEATH = cardUv(0, 0, 32, 32);
  const bones = [{ name: 'root', pivot: [0, 0, 0] }];

  const rProfile = (t) => (t < 0.14 ? lerp(15.2, 7.6, t / 0.14) : lerp(7.6, 27.5, Math.pow((t - 0.14) / 0.86, 1.28)));

  for (const shell of [{ prefix: 'inner', rMul: 0.66 }, { prefix: 'outer', rMul: 1.04 }]) {
    for (let ti = 0; ti < tiers; ti++) {
      const t0 = ti / tiers, t1 = (ti + 1) / tiers, tm = (t0 + t1) * 0.5;
      const yMid = 2.0 + tm * H_PX;
      const tierH = (H_PX / tiers) * 1.12;
      const rMid = rProfile(tm) * shell.rMul;
      const faceW = rMid * 2 * Math.tan(Math.PI / 8) * 1.08;
      const cubes = [];
      for (let s = 0; s < 8; s++) {
        const deg = s * 45;
        const rad = (deg * Math.PI) / 180;
        const cx = Math.sin(rad) * rMid;
        const cz = Math.cos(rad) * rMid;
        // Slight outward flare pitch on upper tiers
        const tilt = ti === 0 ? -16 : lerp(4, 18, tm);
        cubes.push(cube(cx, yMid, cz, faceW, tierH, 0.04, [tilt, deg, 0], UV_SHEATH));
      }
      bones.push({ name: `${shell.prefix}_${ti}`, parent: 'root', pivot: [0, round3(yMid), 0], cubes });
    }
  }

  return {
    format_version: '1.12.0',
    'minecraft:geometry': [{
      description: {
        identifier: 'geometry.dust_devil',
        texture_width: 32,
        texture_height: 32,
        visible_bounds_width: 4.8,
        visible_bounds_height: 9.5,
        visible_bounds_offset: [0.0, 4.5, 0.0]
      },
      bones
    }]
  };
}

function buildDustDevilAnims() {
  const swirlBones = {};
  const upBones = {};
  const downBones = {};

  for (let ti = 0; ti < 7; ti++) {
    const t = ti / 6;
    const sway = round3(t * 5.2);
    swirlBones[`inner_${ti}`] = {
      rotation: { '0.0': [0, 0, 0], '1.0': [0, 360, 0], '2.0': [0, 720, 0] },
      position: { '0.0': [sway, 0, 0], '0.5': [0, 0, sway], '1.0': [-sway, 0, 0], '1.5': [0, 0, -sway], '2.0': [sway, 0, 0] }
    };
    swirlBones[`outer_${ti}`] = {
      rotation: { '0.0': [0, 0, 0], '1.0': [0, -180, 0], '2.0': [0, -360, 0] },
      position: { '0.0': [sway * 0.9, 0, 0], '0.5': [0, 0, sway * 0.9], '1.0': [-sway * 0.9, 0, 0], '1.5': [0, 0, -sway * 0.9], '2.0': [sway * 0.9, 0, 0] }
    };

    // Progressive 4.0s bottom-up tier-by-tier rising build-up (0..1.4s ground eddy -> 1.4..4.0s rising column -> full power!)
    const tStart = round3(t * 2.55);
    const tMid = round3(Math.min(3.85, tStart + 0.72));
    const tFull = round3(Math.min(4.0, tStart + 1.45));
    const dropY = round3(-ti * 14.0);
    const midY = round3(dropY * 0.35);
    upBones[`inner_${ti}`] = {
      scale: { '0.0': [0.22, 0.01, 0.22], [String(tStart)]: [0.28, 0.02, 0.28], [String(tMid)]: [0.76, 0.70, 0.76], [String(tFull)]: [1, 1, 1], '4.0': [1, 1, 1] },
      position: { '0.0': [0, dropY, 0], [String(tStart)]: [0, dropY, 0], [String(tMid)]: [round3(sway * 0.4), midY, 0], [String(tFull)]: [sway, 0, 0], '4.0': [sway, 0, 0] },
      rotation: { '0.0': [0, 0, 0], '1.4': [0, 270, 0], '2.8': [0, 720, 0], '4.0': [0, 1260, 0] }
    };
    upBones[`outer_${ti}`] = {
      scale: { '0.0': [0.25, 0.01, 0.25], [String(tStart)]: [0.30, 0.02, 0.30], [String(tMid)]: [0.80, 0.72, 0.80], [String(tFull)]: [1, 1, 1], '4.0': [1, 1, 1] },
      position: { '0.0': [0, dropY, 0], [String(tStart)]: [0, dropY, 0], [String(tMid)]: [round3(sway * 0.35), midY, 0], [String(tFull)]: [round3(sway * 0.9), 0, 0], '4.0': [round3(sway * 0.9), 0, 0] },
      rotation: { '0.0': [0, 0, 0], '1.4': [0, -140, 0], '2.8': [0, -360, 0], '4.0': [0, -640, 0] }
    };

    // Base-first realistic collapse (2.2s): lower suction cuts out while upper crown drifts & expands slightly
    const cCut = round3(0.45 + t * 1.15);
    const cEnd = round3(Math.min(2.2, cCut + 0.75));
    downBones[`inner_${ti}`] = {
      scale: { '0.0': [1, 1, 1], [String(cCut)]: [0.75, 0.80, 0.75], [String(cEnd)]: [0.12, 0.05, 0.12], '2.2': [0.05, 0.02, 0.05] },
      position: { '0.0': [sway, 0, 0], '2.2': [round3(sway * 1.3), round3(ti * 2.5), 0] },
      rotation: { '0.0': [0, 0, 0], '2.2': [0, 420, 0] }
    };
    downBones[`outer_${ti}`] = {
      scale: { '0.0': [1, 1, 1], [String(cCut)]: [0.88, 0.82, 0.88], [String(cEnd)]: [0.15, 0.06, 0.15], '2.2': [0.05, 0.02, 0.05] },
      position: { '0.0': [round3(sway * 0.9), 0, 0], '2.2': [round3(sway * 1.4), round3(ti * 3.0), 0] },
      rotation: { '0.0': [0, 0, 0], '2.2': [0, -210, 0] }
    };
  }

  return {
    format_version: '1.8.0',
    animations: {
      spin_up: {
        animation_length: 4.0,
        bones: upBones,
        timeline: {
          '0.05': 'eddy_start;',
          '1.40': 'funnel_rise;',
          '3.85': 'full_power;'
        }
      },
      swirl_loop: { loop: true, animation_length: 2.0, bones: swirlBones },
      collapse:   { animation_length: 2.2, loop: 'hold_on_last_frame', bones: downBones }
    }
  };
}

// ============================================================================
// 4. TUMBLEWEED RIGHT-CLICK UNBUNDLE LOOT TABLE (MC 1.21.1 VALID JSON)
// ============================================================================
function buildTumbleweedLootTable() {
  return {
    type: 'minecraft:entity',
    pools: [
      {
        rolls: 1,
        entries: [{
          type: 'minecraft:item',
          name: 'minecraft:stick',
          functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min: 2.0, max: 4.0 } }]
        }]
      },
      {
        rolls: { type: 'minecraft:uniform', min: 1.0, max: 2.0 },
        entries: [
          // Common useful drylands snags (~55%)
          { type: 'minecraft:item', name: `${NS}:baobab_fibre`, weight: 14 },
          { type: 'minecraft:item', name: 'minecraft:feather', weight: 12 },
          { type: 'minecraft:item', name: 'minecraft:bone', weight: 11 },
          { type: 'minecraft:item', name: 'minecraft:string', weight: 9 },
          { type: 'minecraft:item', name: 'minecraft:flint', weight: 9 },
          // Drylands botanical treasures (~35%)
          { type: 'minecraft:item', name: `${NS}:impala_lily_seed`, weight: 7 },
          { type: 'minecraft:item', name: `${NS}:camel_thorn_pods`, weight: 7 },
          { type: 'minecraft:item', name: `${NS}:tsamma_melon_seeds`, weight: 6 },
          { type: 'minecraft:item', name: `${NS}:devils_claw_pod`, weight: 5 },
          { type: 'minecraft:item', name: `${NS}:sun_daisy_seeds`, weight: 5 },
          { type: 'minecraft:item', name: `${NS}:lions_ear_seeds`, weight: 5 },
          // Rare exciting windfalls (~10%)
          {
            type: 'minecraft:item', name: 'minecraft:gold_nugget', weight: 4,
            functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min: 1.0, max: 3.0 } }]
          },
          { type: 'minecraft:item', name: 'minecraft:raw_copper', weight: 3 },
          { type: 'minecraft:item', name: 'minecraft:honeycomb', weight: 2 },
          { type: 'minecraft:item', name: `${NS}:shepherds_tree_seedling`, weight: 1 }
        ]
      }
    ]
  };
}

// ============================================================================
// 5. EXPORT & STRICT VERIFIER
// ============================================================================
const EXPECTED_FILES = {
  pngs: [
    ['textures/entity/tumbleweed.png', 64, 64],
    ['textures/entity/tumbleweed_silver.png', 64, 64],
    ['textures/entity/tumbleweed_copper.png', 64, 64],
    ['textures/entity/dust_devil_sheath.png', 32, 32],
    ['textures/misc/dust_devil_overlay.png', 256, 256],
    ['textures/particle/drylands_dust_puff_0.png', 16, 16],
    ['textures/particle/drylands_dust_puff_1.png', 16, 16],
    ['textures/particle/drylands_dust_puff_2.png', 16, 16],
    ['textures/particle/drylands_dust_puff_3.png', 16, 16],
    ['textures/particle/drylands_dust_arc_0.png', 16, 16],
    ['textures/particle/drylands_dust_arc_1.png', 16, 16],
    ['textures/particle/drylands_dust_drift_0.png', 16, 16],
    ['textures/particle/drylands_dust_drift_1.png', 16, 16],
    ['textures/particle/drylands_dust_drift_2.png', 16, 16],
    ['textures/particle/drylands_dust_drift_3.png', 16, 16],
    ['textures/particle/drylands_dust_pellet_0.png', 16, 16],
    ['textures/particle/drylands_dust_pellet_1.png', 16, 16],
    ['textures/particle/drylands_dust_pellet_2.png', 16, 16],
    ['textures/particle/drylands_dust_pellet_3.png', 16, 16],
    ['textures/particle/drylands_dust_grit_0.png', 16, 16],
    ['textures/particle/drylands_dust_debris_0.png', 16, 16],
    ['textures/particle/drylands_dust_debris_1.png', 16, 16],
    ['textures/particle/drylands_dust_debris_2.png', 16, 16],
    ['textures/particle/drylands_dust_debris_3.png', 16, 16],
    ['textures/particle/drylands_dust_debris_4.png', 16, 16]
  ],
  particles: [
    'particles/drylands_dust_puff.json',
    'particles/drylands_dust_arc.json',
    'particles/drylands_dust_drift.json',
    'particles/drylands_dust_pellet.json',
    'particles/drylands_dust_grit.json',
    'particles/drylands_dust_debris.json'
  ],
  geos: ['geo/entity/tumbleweed.geo.json', 'geo/entity/dust_devil.geo.json'],
  anims: ['animations/entity/tumbleweed.animation.json', 'animations/entity/dust_devil.animation.json'],
  loot: ['loot_table/entities/tumbleweed.json']
};

function exportGame() {
  // 1. Entity & HUD textures
  writeFileSafe(path.join(ASSETS, 'textures/entity/tumbleweed.png'), genTumbleweedSheet('bramble').toPngBuffer());
  writeFileSafe(path.join(ASSETS, 'textures/entity/tumbleweed_silver.png'), genTumbleweedSheet('silver').toPngBuffer());
  writeFileSafe(path.join(ASSETS, 'textures/entity/tumbleweed_copper.png'), genTumbleweedSheet('copper').toPngBuffer());
  writeFileSafe(path.join(ASSETS, 'textures/entity/dust_devil_sheath.png'), genDustDevilSheath().toPngBuffer());
  writeFileSafe(path.join(ASSETS, 'textures/misc/dust_devil_overlay.png'), genScreenDustOverlay().toPngBuffer());

  // 2. Particle textures & JSONs
  const pSprites = genParticleSprites();
  for (const [name, img] of Object.entries(pSprites)) {
    writeFileSafe(path.join(ASSETS, `textures/particle/${name}.png`), img.toPngBuffer());
  }
  const pJson = (names) => JSON.stringify({ textures: names.map((n) => `${NS}:${n}`) }, null, 2) + '\n';
  writeFileSafe(path.join(ASSETS, 'particles/drylands_dust_puff.json'), pJson(['drylands_dust_puff_0', 'drylands_dust_puff_1', 'drylands_dust_puff_2', 'drylands_dust_puff_3']));
  writeFileSafe(path.join(ASSETS, 'particles/drylands_dust_arc.json'), pJson(['drylands_dust_arc_0', 'drylands_dust_arc_1']));
  writeFileSafe(path.join(ASSETS, 'particles/drylands_dust_drift.json'), pJson(['drylands_dust_drift_0', 'drylands_dust_drift_1', 'drylands_dust_drift_2', 'drylands_dust_drift_3']));
  writeFileSafe(path.join(ASSETS, 'particles/drylands_dust_pellet.json'), pJson(['drylands_dust_pellet_0', 'drylands_dust_pellet_1', 'drylands_dust_pellet_2', 'drylands_dust_pellet_3']));
  writeFileSafe(path.join(ASSETS, 'particles/drylands_dust_grit.json'), pJson(['drylands_dust_grit_0']));
  writeFileSafe(path.join(ASSETS, 'particles/drylands_dust_debris.json'), pJson(['drylands_dust_debris_0', 'drylands_dust_debris_1', 'drylands_dust_debris_2', 'drylands_dust_debris_3', 'drylands_dust_debris_4']));

  // 3. GeckoLib 4 models & animations
  writeFileSafe(path.join(ASSETS, 'geo/entity/tumbleweed.geo.json'), JSON.stringify(buildTumbleweedGeo(), null, 2) + '\n');
  writeFileSafe(path.join(ASSETS, 'animations/entity/tumbleweed.animation.json'), JSON.stringify(buildTumbleweedAnims(), null, 2) + '\n');
  writeFileSafe(path.join(ASSETS, 'geo/entity/dust_devil.geo.json'), JSON.stringify(buildDustDevilGeo(), null, 2) + '\n');
  writeFileSafe(path.join(ASSETS, 'animations/entity/dust_devil.animation.json'), JSON.stringify(buildDustDevilAnims(), null, 2) + '\n');

  // 4. Loot table
  writeFileSafe(path.join(DATA, 'loot_table/entities/tumbleweed.json'), JSON.stringify(buildTumbleweedLootTable(), null, 2) + '\n');
  console.log('Exported Drylands Wind Effects pack (25 PNGs, 6 particle JSONs, 2 GeckoLib geos, 2 animations, 1 loot table).');
}

function verifyGame() {
  const errors = [];
  let pngChecks = 0, cubeChecks = 0, boneChecks = 0, clipChecks = 0;

  for (const [rel, ew, eh] of EXPECTED_FILES.pngs) {
    const fp = path.join(ASSETS, rel);
    if (!fs.existsSync(fp)) { errors.push(`Missing PNG: ${rel}`); continue; }
    const buf = fs.readFileSync(fp);
    if (buf.length < 24 || buf[0] !== 137 || buf[1] !== 80 || buf[2] !== 78 || buf[3] !== 71) {
      errors.push(`Invalid PNG signature: ${rel}`); continue;
    }
    const w = buf.readUInt32BE(16), h = buf.readUInt32BE(20);
    if (w !== ew || h !== eh) errors.push(`Wrong PNG dims ${rel}: got ${w}x${h}, expected ${ew}x${eh}`);
    pngChecks++;
  }

  for (const rel of EXPECTED_FILES.particles) {
    const fp = path.join(ASSETS, rel);
    if (!fs.existsSync(fp)) { errors.push(`Missing particle JSON: ${rel}`); continue; }
    const j = JSON.parse(fs.readFileSync(fp, 'utf8'));
    if (!Array.isArray(j.textures) || !j.textures.length) errors.push(`Empty textures in ${rel}`);
    for (const tex of j.textures) {
      const name = tex.replace(`${NS}:`, '');
      if (!fs.existsSync(path.join(ASSETS, `textures/particle/${name}.png`))) {
        errors.push(`Missing referenced particle texture ${tex} in ${rel}`);
      }
    }
  }

  for (const rel of EXPECTED_FILES.geos) {
    const fp = path.join(ASSETS, rel);
    if (!fs.existsSync(fp)) { errors.push(`Missing geo: ${rel}`); continue; }
    const j = JSON.parse(fs.readFileSync(fp, 'utf8'));
    if (j.format_version !== '1.12.0') errors.push(`Wrong geo format_version in ${rel}`);
    const g = j['minecraft:geometry'] && j['minecraft:geometry'][0];
    if (!g || !g.description || !Array.isArray(g.bones)) { errors.push(`Malformed geo ${rel}`); continue; }
    const names = new Set();
    for (const b of g.bones) {
      boneChecks++;
      if (names.has(b.name)) errors.push(`Duplicate bone ${b.name} in ${rel}`);
      names.add(b.name);
      if (b.parent && !names.has(b.parent)) errors.push(`Parent ${b.parent} before child ${b.name} in ${rel}`);
      for (const c of (b.cubes || [])) {
        cubeChecks++;
        if (c.size[0] <= 0 || c.size[1] <= 0 || c.size[2] <= 0) errors.push(`Non-positive cube size in ${rel}:${b.name}`);
      }
    }
  }

  for (const rel of EXPECTED_FILES.anims) {
    const fp = path.join(ASSETS, rel);
    if (!fs.existsSync(fp)) { errors.push(`Missing animation: ${rel}`); continue; }
    const j = JSON.parse(fs.readFileSync(fp, 'utf8'));
    if (j.format_version !== '1.8.0' || !j.animations) errors.push(`Malformed animation ${rel}`);
    clipChecks += Object.keys(j.animations || {}).length;
  }

  for (const rel of EXPECTED_FILES.loot) {
    const fp = path.join(DATA, rel);
    if (!fs.existsSync(fp)) { errors.push(`Missing loot table: ${rel}`); continue; }
    const j = JSON.parse(fs.readFileSync(fp, 'utf8'));
    if (!Array.isArray(j.pools) || j.pools.length < 2) errors.push(`Malformed loot table ${rel}`);
    for (const pool of j.pools) {
      for (const entry of pool.entries) {
        if (entry.name.startsWith(`${NS}:`)) {
          const item = entry.name.slice(NS.length + 1);
          const modelPath = path.join(ASSETS, `models/item/${item}.json`);
          if (!fs.existsSync(modelPath)) errors.push(`Loot item model missing in repo: ${entry.name}`);
        }
      }
    }
  }

  if (errors.length) {
    console.error('VERIFY FAIL:', errors.length, 'errors');
    for (const e of errors) console.error(' -', e);
    process.exit(1);
  }
  console.log(`VERIFY PASS: 0 errors (${pngChecks} PNGs, ${EXPECTED_FILES.particles.length} particle JSONs, ${boneChecks} GeckoLib bones, ${cubeChecks} cubes, ${clipChecks} clips, 1 verified loot table)`);
}

const cmd = process.argv[2] || 'game';
if (cmd === 'game') { exportGame(); verifyGame(); }
else if (cmd === 'verify') { verifyGame(); }
else { console.error('Usage: node tools/drylands_wind_effects_export.js [game|verify]'); process.exit(1); }
