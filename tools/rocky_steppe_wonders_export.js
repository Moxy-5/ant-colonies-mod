#!/usr/bin/env node
/**
 * Drylands Biome #3 — Rocky Steppe Pass 3: Plants, Discoverables, Ambience & Shallow Kopje Grotto Kit
 * Deterministic Asset Exporter & Verifier
 *
 * Approved by user 2026-12-15 via references/rocky_steppe/wonders_and_grotto_studio.html:
 *   - Resurrection Bush (antcolonies:resurrection_bush: dry -> waking -> alive jade + gold catkins)
 *   - African Granite Lichen Crusts (antcolonies:granite_lichen: 1px multi-face orange/gold/sage plates on vanilla stone)
 *   - Kopje Fireball Rain-Lily (antcolonies:kopje_rain_lily: dormant -> bud -> scarlet starburst bloom on rain!)
 *   - Ancient Kopje Cave Paintings (antcolonies:kopje_rock_art: 4 ochre & chalk Matobo/Moru motifs)
 *   - Interactive Serengeti Rock Gong (antcolonies:kopje_rock_gong: low/mid/high dimpled resonant granite slabs)
 *   - Shallow Kopje Grotto Kit (antcolonies:grotto_fern, grotto_moss, kopje_salt_vein, rock_fig_cave_root + mineral salt item)
 *   - 5 Ambient Particle Textures & JSONs (heat shimmer, sunbeam mote, pool midge, pool ripple, gong wave)
 *   - Canonical Desert Bloom, Ambience, Gong Acoustics & Grotto Worldgen Spec (data/antcolonies/rocky_steppe/wonders_and_ambience_spec.json)
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/rocky_steppe_wonders_export.js game
 *   node tools/rocky_steppe_wonders_export.js verify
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
// Minimal Zero-Dependency PNG Encoder & Decoder (RGBA 8-bit)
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
  let pos = 8, w = 0, h = 0, colorType = 6; const idat = [];
  while (pos < buf.length) {
    const len = buf.readUInt32BE(pos), type = buf.toString('ascii', pos + 4, pos + 8), data = buf.subarray(pos + 8, pos + 8 + len);
    if (type === 'IHDR') { w = data.readUInt32BE(0); h = data.readUInt32BE(4); colorType = data[9]; }
    else if (type === 'IDAT') idat.push(data);
    pos += 12 + len;
  }
  const raw = zlib.inflateSync(Buffer.concat(idat));
  const bpp = colorType === 6 ? 4 : 3;
  const rgba = Buffer.alloc(w * h * 4);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const si = y * (1 + w * bpp) + 1 + x * bpp, di = (y * w + x) * 4;
    rgba[di] = raw[si]; rgba[di+1] = raw[si+1]; rgba[di+2] = raw[si+2]; rgba[di+3] = bpp === 4 ? raw[si+3] : 255;
  }
  return { w, h, rgba };
}

function hash2(x, z, seed = 1337) {
  let h = Math.imul(x | 0, 374761393) ^ Math.imul(z | 0, 668265263) ^ Math.imul(seed | 0, 1442695041);
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967295;
}
function vnoise2(x, z, seed = 101) {
  const ix = Math.floor(x), iz = Math.floor(z), fx = x - ix, fz = z - iz;
  const ux = fx * fx * (3 - 2 * fx), uz = fz * fz * (3 - 2 * fz);
  const a = hash2(ix, iz, seed), b = hash2(ix + 1, iz, seed), c = hash2(ix, iz + 1, seed), d = hash2(ix + 1, iz + 1, seed);
  return (a + (b - a) * ux) * (1 - uz) + (c + (d - c) * ux) * uz;
}
function hexRgb(hex) { const v = parseInt(hex.slice(1), 16); return [(v >> 16) & 255, (v >> 8) & 255, v & 255]; }
function clamp255(n) { return n < 0 ? 0 : (n > 255 ? 255 : n | 0); }
function mixRgb(a, b, t) { return [clamp255(a[0] + (b[0] - a[0]) * t), clamp255(a[1] + (b[1] - a[1]) * t), clamp255(a[2] + (b[2] - a[2]) * t)]; }
function mulRgb(c, m) { return [clamp255(c[0] * m), clamp255(c[1] * m), clamp255(c[2] * m)]; }
function newTex(w = 16, h = 16) { return Buffer.alloc(w * h * 4); }
function setPx(buf, x, y, r, g, b, a = 255, w = 16) {
  const o = (y * w + x) * 4; buf[o] = clamp255(r); buf[o+1] = clamp255(g); buf[o+2] = clamp255(b); buf[o+3] = clamp255(a);
}
function edgeBleed(buf, w = 16, h = 16, passes = 4) {
  for (let p = 0; p < passes; p++) {
    const snap = Buffer.from(buf);
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      const o = (y * w + x) * 4;
      if (snap[o + 3] > 0) continue;
      let sr = 0, sg = 0, sb = 0, cnt = 0;
      for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) {
        if (!dx && !dy) continue;
        const nx = x + dx, ny = y + dy;
        if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;
        const no = (ny * w + nx) * 4;
        if (snap[no + 3] > 0 || (p > 0 && (snap[no] || snap[no+1] || snap[no+2]))) {
          sr += snap[no]; sg += snap[no+1]; sb += snap[no+2]; cnt++;
        }
      }
      if (cnt > 0) { buf[o] = Math.round(sr / cnt); buf[o+1] = Math.round(sg / cnt); buf[o+2] = Math.round(sb / cnt); buf[o+3] = 0; }
    }
  }
}

const LUM_STONE = [
  0.96,0.98,1.03,1.05,1.01,0.95,0.92,0.94,0.98,1.02,1.04,0.99,0.94,0.91,0.95,0.98,
  1.02,1.06,1.04,0.98,0.93,0.91,0.96,1.01,1.05,1.03,0.97,0.94,0.98,1.03,1.05,1.00,
  0.94,0.92,0.96,1.01,1.05,1.07,1.02,0.96,0.93,0.95,1.00,1.04,1.02,0.97,0.93,0.95,
  0.91,0.95,1.00,1.04,1.02,0.97,0.92,0.90,0.94,0.99,1.03,1.06,1.01,0.95,0.92,0.93,
  0.98,1.03,1.06,1.01,0.96,0.93,0.95,1.00,1.04,1.05,1.00,0.94,0.91,0.96,1.01,1.03,
  1.04,1.01,0.96,0.92,0.95,1.00,1.05,1.07,1.03,0.97,0.93,0.95,1.00,1.04,1.02,0.97,
  0.95,0.93,0.97,1.02,1.06,1.03,0.98,0.94,0.91,0.94,0.99,1.04,1.06,1.01,0.95,0.92,
  0.90,0.94,0.99,1.03,1.01,0.96,0.92,0.95,1.00,1.05,1.04,0.98,0.94,0.92,0.96,1.01,
  0.99,1.04,1.07,1.02,0.96,0.93,0.97,1.02,1.06,1.02,0.96,0.91,0.94,0.99,1.04,1.03,
  1.03,0.99,0.94,0.91,0.95,1.01,1.05,1.03,0.98,0.94,0.92,0.96,1.02,1.06,1.01,0.96,
  0.94,0.92,0.96,1.02,1.06,1.04,0.98,0.93,0.91,0.96,1.01,1.05,1.03,0.97,0.93,0.95,
  0.92,0.96,1.01,1.05,1.02,0.96,0.92,0.94,0.99,1.04,1.06,1.00,0.94,0.91,0.95,1.00,
  1.00,1.05,1.04,0.98,0.93,0.92,0.97,1.03,1.06,1.01,0.95,0.92,0.96,1.01,1.05,1.02,
  1.05,1.00,0.95,0.92,0.96,1.02,1.06,1.03,0.97,0.93,0.94,0.99,1.04,1.03,0.98,0.94,
  0.96,0.93,0.97,1.03,1.05,1.00,0.94,0.91,0.95,1.01,1.05,1.02,0.96,0.93,0.96,1.01,
  0.93,0.97,1.02,1.04,0.99,0.94,0.91,0.95,1.00,1.04,1.01,0.96,0.92,0.94,0.99,1.02
];

// =============================================================================
// 1. TEXTURES (Block, Item & Particle PNGs — Exact Match to Wonders Studio!)
// =============================================================================
function buildAllTextures() {
  const blockTex = {};
  const itemTex = {};
  const particleTex = {};

  // --- A. Resurrection Bush (Dry / Waking / Alive + Item Icon) ---
  const rbDry = newTex(), rbWake = newTex(), rbAlive = newTex();
  const rbTwig = hexRgb('#7A6655'), rbSilver = hexRgb('#A89886'), rbDark = hexRgb('#4E3F34');
  const rbW = hexRgb('#7E8744'), rbJade = hexRgb('#3A8A4E'), rbJadeHi = hexRgb('#5CB368'), rbJadeD = hexRgb('#255E34'), rbGold = hexRgb('#E8C446');
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const dy = 15 - y, dx = x - 7.5;
    const dryStem = (Math.abs(dx) < 1.3 && dy < 7) || (Math.abs(dx - dy * 0.35) < 0.95 && dy > 2 && dy < 12) || (Math.abs(dx + dy * 0.35) < 0.95 && dy > 2 && dy < 12) || (Math.abs(dx - dy * 0.12) < 0.85 && dy > 4 && dy < 13);
    if (dryStem) {
      const c = y < 5 ? rbSilver : ((x + y) % 2 ? rbTwig : rbDark);
      setPx(rbDry, x, y, c[0], c[1], c[2], 255);
    }
    const wakeFan = dryStem || (dy >= 5 && dy <= 13 && Math.abs(dx) < (dy - 2) * 0.62 && hash2(x, y, 651) > 0.42);
    if (wakeFan) {
      const c = (dy < 6 && Math.abs(dx) < 2) ? rbTwig : (hash2(x, y, 653) > 0.55 ? rbJade : rbW);
      setPx(rbWake, x, y, c[0], c[1], c[2], 255);
    }
    const aliveFan = (Math.abs(dx) < 1.3 && dy < 5) || (dy >= 4 && dy <= 15 && Math.hypot(dx / 6.8, (dy - 9.5) / 5.8) < 1.0 && hash2(x, y, 661) > 0.22);
    if (aliveFan) {
      let c = (dy < 5 && Math.abs(dx) < 1.5) ? rbTwig : (y < 6 ? rbJadeHi : (hash2(x, y, 663) < 0.30 ? rbJadeD : rbJade));
      if (y >= 2 && y <= 6 && hash2(x, y, 667) > 0.85) c = rbGold;
      setPx(rbAlive, x, y, c[0], c[1], c[2], 255);
    }
  }
  [rbDry, rbWake, rbAlive].forEach(t => edgeBleed(t));
  blockTex['resurrection_bush_dry'] = rbDry;
  blockTex['resurrection_bush_waking'] = rbWake;
  blockTex['resurrection_bush_alive'] = rbAlive;
  itemTex['resurrection_bush'] = Buffer.from(rbAlive);

  // --- B. African Granite Lichen Crusts (1px Multi-Face Orange / Gold / Sage) ---
  function makeLichen(cMain, cHi, cEdge, seed) {
    const t = newTex();
    const m = hexRgb(cMain), hi = hexRgb(cHi), ed = hexRgb(cEdge);
    const blobs = [[4.6, 5.0, 3.6], [11.2, 9.8, 3.8], [10.6, 3.8, 2.3], [4.4, 12.2, 2.4]];
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      let best = 99;
      for (const [bx, by, br] of blobs) best = Math.min(best, Math.hypot(x - bx, y - by) / br);
      const n = (hash2(x, y, seed) - 0.5) * 0.42;
      if (best + n < 0.96) {
        const c = best > 0.72 ? ed : (hash2(x, y, seed + 19) > 0.62 ? hi : m);
        setPx(t, x, y, c[0], c[1], c[2], 255);
      }
    }
    edgeBleed(t);
    return t;
  }
  blockTex['granite_lichen_orange'] = makeLichen('#D67128', '#EE9644', '#A84E1B', 601);
  blockTex['granite_lichen_gold']   = makeLichen('#CFB13A', '#EBCE58', '#998226', 613);
  blockTex['granite_lichen_sage']   = makeLichen('#8FA676', '#B2C698', '#6B7E58', 627);

  // --- C. Kopje Fireball Rain-Lily (Dormant / Stem / Scarlet Starburst Globe + Bulb Item) ---
  const fbDorm = newTex(), fbStem = newTex(), fbGlobe = newTex(), fbBulb = newTex();
  const fbRed = hexRgb('#DB2F24'), fbRedHi = hexRgb('#F55936'), fbGold = hexRgb('#FCD44D'), fbSt = hexRgb('#4D7A3B'), fbDry = hexRgb('#9E8A6E'), fbDryHi = hexRgb('#C4B196');
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    if ((Math.abs(x - 7.5) < 1.2 && y >= 3) || (y >= 9 && (Math.abs((x - 7.5) - (15 - y) * 0.55) < 1.3 || Math.abs((x - 7.5) + (15 - y) * 0.55) < 1.3))) {
      setPx(fbStem, x, y, fbSt[0], fbSt[1], fbSt[2], 255);
    }
    const dist = Math.hypot(x - 7.5, y - 7.5);
    const ray = Math.abs(Math.sin(Math.atan2(y - 7.5, x - 7.5) * 6.0));
    if (dist < 2.8 || (dist < 7.4 && ray > 0.58)) {
      const c = dist > 6.1 ? fbGold : (dist < 3.4 ? fbRed : fbRedHi);
      setPx(fbGlobe, x, y, c[0], c[1], c[2], 255);
    }
    if (y >= 11 && Math.abs(x - 7.5) < (16 - y) * 0.65) {
      setPx(fbDorm, x, y, fbDry[0], fbDry[1], fbDry[2], 255);
    }
    // Crisp papery rain-lily bulb item icon with green sprout tip
    const db = Math.hypot((x - 7.5) / 3.8, (y - 10.2) / 4.2);
    if (db < 1.0) {
      const c = db < 0.45 ? fbDryHi : fbDry;
      setPx(fbBulb, x, y, c[0], c[1], c[2], 255);
    } else if (y >= 3 && y <= 7 && Math.abs(x - 7.5) < 1.4) {
      const c = y <= 4 ? fbRedHi : fbSt;
      setPx(fbBulb, x, y, c[0], c[1], c[2], 255);
    }
  }
  [fbDorm, fbStem, fbGlobe, fbBulb].forEach(t => edgeBleed(t));
  blockTex['kopje_rain_lily_dormant'] = fbDorm;
  blockTex['kopje_rain_lily_stem'] = fbStem;
  blockTex['kopje_rain_lily_globe'] = fbGlobe;
  itemTex['kopje_rain_lily_bulb'] = fbBulb;

  // --- D. 4 Ancient Ochre Kopje Cave Paintings (Matobo / Moru Kopjes) ---
  const ocR = hexRgb('#A84128'), ocD = hexRgb('#7D2E1D'), ocW = hexRgb('#E8DFCE');
  const ART_GRIDS = {
    kopje_rock_art_eland: [
      '................','...........R.R..','..........RRRR..','.........RRR....',
      '...RRRRRRRR.....','..RRRRRRRRR.....','..RRRRRRRR......','..RR....RR......',
      '..R.W..W.R......','.R..W..W..R.....','....W..W........','................',
      '......WW........','....W....W......','................','................'
    ],
    kopje_rock_art_elephant: [
      '...........W....','.........W.R.W..','..........RRR...','.........W.R.W..',
      '...........W....','................','....RRRRRR......','..RRRRRRRRRR....',
      '.RRRRRRRRRRRW...','.RR.RRRRRRRR.W..','.R..RRRRRR..R...','....RR..RR..R...',
      '....RR..RR......','....RR..RR......','................','................'
    ],
    kopje_rock_art_giraffe: [
      '..........RR....','.........RRR....','.........RR.....','........RR......',
      '........RR......','.......RR.......','.....RRRRR......','....RRRRRR......',
      '....RR..RR..W...','....R....R..W...','....R....R......','...R......R.....',
      '..W.W...........','...W............','................','................'
    ],
    kopje_rock_art_spiral: [
      '................','....WWWWWW......','..WW......WW....','.W..RRRRRR..W...',
      '.W.R......R.W...','.W.R.WWWW.R.W...','.W.R.W..W.R.W...','.W.R.W.RW.R.W...',
      '.W.R.W....R.W...','.W.R..RRRR..W...','..WW........W...','....WWWWWWWW....',
      '................','..R...R...R.....','.RRR.RRR.RRR....','..R...R...R.....'
    ]
  };
  let artIdx = 1;
  for (const [k, rows] of Object.entries(ART_GRIDS)) {
    const t = newTex();
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const ch = rows[y][x];
      if (ch === 'R') { const c = hash2(x, y, artIdx * 17) > 0.35 ? ocR : ocD; setPx(t, x, y, c[0], c[1], c[2], 255); }
      else if (ch === 'W') setPx(t, x, y, ocW[0], ocW[1], ocW[2], 255);
    }
    edgeBleed(t);
    blockTex[k] = t;
    artIdx++;
  }

  // --- E. Interactive Serengeti Rock Gong (Hammer-Dimpled Top + Metallic-Sheen Granite Side) ---
  const gTop = newTex(), gSide = newTex();
  const gBase = hexRgb('#7D756A'), gHi = hexRgb('#A89E8E'), gDimple = hexRgb('#4A443D'), gRim = hexRgb('#C4B49A');
  const dimples = [[5.0, 5.2, 2.2], [10.8, 6.2, 2.0], [7.6, 10.8, 2.3]];
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    let c = mulRgb(gBase, LUM_STONE[y * 16 + x]);
    for (const [dx, dy, dr] of dimples) {
      const d = Math.hypot(x - dx, y - dy);
      if (d < dr * 0.72) c = mixRgb(c, gDimple, 0.78);
      else if (d < dr * 1.05) c = mixRgb(c, gRim, 0.58);
    }
    setPx(gTop, x, y, c[0], c[1], c[2], 255);
    let gs = mulRgb(gBase, LUM_STONE[y * 16 + x]);
    if (y === 1 || y === 14) gs = mixRgb(gs, gHi, 0.40);
    setPx(gSide, x, y, gs[0], gs[1], gs[2], 255);
  }
  blockTex['kopje_rock_gong_top'] = gTop;
  blockTex['kopje_rock_gong_side'] = gSide;

  // --- F. Shallow Kopje Grotto Kit (Fern, Damp Moss, Kitum Salt Vein, Hanging Fig Root + Salt Item) ---
  const gFern = newTex(), gMoss = newTex(), gSalt = newTex(), gRoot = newTex(), saltItem = newTex();
  const gfD = hexRgb('#1F5932'), gfM = hexRgb('#348046'), gfL = hexRgb('#5CB064'), gfSt = hexRgb('#3D2E24');
  const gmD = hexRgb('#2A5E2B'), gmM = hexRgb('#447E38'), gmL = hexRgb('#6DA14D');
  const svBase = hexRgb('#EFE8DC'), svHi = hexRgb('#FFFFFF'), svRose = hexRgb('#E2CFC4'), svEdge = hexRgb('#B8AFA2');
  const frH = hexRgb('#E2DACB'), frD = hexRgb('#9A9080');
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const dy = 15 - y, dx = x - 7.5;
    const stem = (Math.abs(dx) < 0.7 && dy < 7) || (Math.abs(dx - dy * 0.42) < 0.65 && dy < 13) || (Math.abs(dx + dy * 0.42) < 0.65 && dy < 13);
    const frond = (dy >= 4 && dy <= 14 && (Math.abs(dx - dy * 0.42) < 2.4 || Math.abs(dx + dy * 0.42) < 2.4 || Math.abs(dx) < 2.2) && ((x + y) % 2 === 0 || hash2(x, y, 741) > 0.45));
    if (stem && dy < 5) setPx(gFern, x, y, gfSt[0], gfSt[1], gfSt[2], 255);
    else if (frond) { const c = y < 6 ? gfL : (hash2(x, y, 743) < 0.32 ? gfD : gfM); setPx(gFern, x, y, c[0], c[1], c[2], 255); }

    const mn = vnoise2(x * 0.52, y * 0.52, 751) * 0.6 + hash2(x, y, 757) * 0.4;
    const mc = mn > 0.65 ? gmL : (mn < 0.34 ? gmD : gmM);
    setPx(gMoss, x, y, mc[0], mc[1], mc[2], 255);

    const dV1 = Math.abs((x * 0.85 - y * 0.65) - 1.5 + Math.sin(y * 0.55) * 1.4);
    const dV2 = Math.abs((x * 0.45 + y * 0.90) - 12.2 + Math.cos(x * 0.6) * 1.1);
    if ((dV1 < 1.65 || (dV2 < 1.35 && x > 4) || Math.hypot(x - 11.5, y - 5.2) < 2.5) && hash2(x, y, 761) > 0.16) {
      const sp = hash2(x, y, 769);
      const sc = sp > 0.82 ? svHi : (sp < 0.24 ? svRose : (dV1 > 1.25 && dV2 > 1.0 ? svEdge : svBase));
      setPx(gSalt, x, y, sc[0], sc[1], sc[2], 255);
    }

    // Dangling Rock Fig Cave Root bark
    const flute = Math.sin(x * 1.25 + y * 0.22) * 0.5 + 0.5;
    const rc = mulRgb(mixRgb(frD, frH, 0.28 + flute * 0.55), 0.94 + hash2(x, y, 947) * 0.12);
    setPx(gRoot, x, y, rc[0], rc[1], rc[2], 255);

    // Collectible Kitum Mineral Salt Chunk item icon (faceted sparkling cream-rose crystal!)
    const ds = Math.abs(x - 7.5) * 0.85 + Math.abs(y - 8.0) * 0.72;
    if (ds < 5.2 && !(y < 4 && x < 6) && !(y > 12 && x > 10)) {
      const sc = (x + y < 13) ? svHi : (x > 9 ? svRose : (ds > 4.2 ? svEdge : svBase));
      setPx(saltItem, x, y, sc[0], sc[1], sc[2], 255);
    }
  }
  [gFern, gSalt, saltItem].forEach(t => edgeBleed(t));
  blockTex['grotto_fern'] = gFern;
  blockTex['grotto_moss'] = gMoss;
  blockTex['kopje_salt_vein'] = gSalt;
  blockTex['rock_fig_cave_root'] = gRoot;
  itemTex['kopje_mineral_salt'] = saltItem;

  // --- G. 5 Ambient Particle PNGs (16x16 RGBA) ---
  const pShimmer = newTex(), pMote = newTex(), pMidge = newTex(), pRipple = newTex(), pGong = newTex();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const cx = x - 7.5, cy = y - 7.5, r = Math.hypot(cx, cy);
    // 1) Rising Heat Shimmer wavy vertical ribbon
    const sx = Math.abs(cx - Math.sin(y * 0.65) * 1.6);
    if (sx < 2.2) {
      const a = clamp255((1 - sx / 2.2) * Math.sin((y / 15) * Math.PI) * 150);
      setPx(pShimmer, x, y, 255, 246, 220, a);
    }
    // 2) Warm Golden Sunbeam Dust Mote
    if (r < 4.5) {
      const a = clamp255(Math.pow(1 - r / 4.5, 1.6) * 235);
      setPx(pMote, x, y, 255, 240, 184, a);
    }
    // 3) Glowing Dusk Rock-Pool Midge / Firefly
    if (r < 4.0) {
      const a = clamp255(Math.pow(1 - r / 4.0, 1.4) * 255);
      const col = r < 1.8 ? [255, 250, 200] : [245, 214, 96];
      setPx(pMidge, x, y, col[0], col[1], col[2], a);
    }
    // 4) Concentric Gnamma Pool Water Ripple Ring
    if (Math.abs(r - 5.6) < 1.35) {
      const a = clamp255((1 - Math.abs(r - 5.6) / 1.35) * 195);
      setPx(pRipple, x, y, 218, 244, 255, a);
    }
    // 5) Harmonic Serengeti Rock Gong Acoustic Pulse Ring
    if (Math.abs(r - 6.0) < 1.5 || Math.abs(r - 3.2) < 0.9) {
      const a = Math.abs(r - 6.0) < 1.5 ? clamp255((1 - Math.abs(r - 6.0) / 1.5) * 230) : 140;
      setPx(pGong, x, y, 252, 216, 118, a);
    }
  }
  particleTex['kopje_heat_shimmer'] = pShimmer;
  particleTex['kopje_sunbeam_mote'] = pMote;
  particleTex['kopje_pool_midge'] = pMidge;
  particleTex['kopje_pool_ripple'] = pRipple;
  particleTex['kopje_gong_wave'] = pGong;

  return { blockTex, itemTex, particleTex };
}

// =============================================================================
// 2. MODELS, BLOCKSTATES & PARTICLE JSONS (100% MC 1.21.1 + CompositePartsTest)
// =============================================================================
function makeFlatClingModel(texPath) {
  // Single north-facing 0.15px flush wall/face plate (rotated in multipart for all 6 faces, like vanilla glow_lichen!)
  return {
    ambientocclusion: false,
    render_type: 'minecraft:cutout',
    textures: { lichen: texPath, particle: texPath },
    elements: [{
      from: [0, 0, 0.15], to: [16, 16, 0.15],
      shade: false,
      faces: {
        north: { uv: [16, 0, 0, 16], texture: '#lichen' },
        south: { uv: [0, 0, 16, 16], texture: '#lichen' }
      }
    }]
  };
}

function makeSixFaceMultipart(modelRef, extraWhen = {}) {
  const mk = (cond, modelObj) => ({ when: { ...extraWhen, ...cond }, apply: modelObj });
  return [
    mk({ north: 'true' }, { model: modelRef }),
    mk({ east:  'true' }, { model: modelRef, y: 90, uvlock: true }),
    mk({ south: 'true' }, { model: modelRef, y: 180, uvlock: true }),
    mk({ west:  'true' }, { model: modelRef, y: 270, uvlock: true }),
    mk({ up:    'true' }, { model: modelRef, x: 270, uvlock: true }),
    mk({ down:  'true' }, { model: modelRef, x: 90, uvlock: true })
  ];
}

function makeRockGongModel(scaleX, scaleZ, hSlab) {
  const x0 = +(8 - 7.0 * scaleX).toFixed(2), x1 = +(8 + 7.0 * scaleX).toFixed(2);
  const z0 = +(8 - 5.8 * scaleZ).toFixed(2), z1 = +(8 + 5.8 * scaleZ).toFixed(2);
  const topY = +(2.5 + hSlab).toFixed(2);
  return {
    parent: 'minecraft:block/block',
    textures: {
      top: `${NS}:block/kopje_rock_gong_top`,
      side: `${NS}:block/kopje_rock_gong_side`,
      fulcrum: 'minecraft:block/tuff',
      particle: `${NS}:block/kopje_rock_gong_top`
    },
    elements: [
      // Two tiny fulcrum points holding the resonant granite slab clear so it rings!
      { from: [4.2, 0, 6.2], to: [6.4, 2.5, 9.8], faces: boxFaces('#fulcrum') },
      { from: [9.6, 0, 6.4], to: [11.8, 2.5, 9.6], faces: boxFaces('#fulcrum') },
      // Broad balanced resonant slab
      { from: [x0, 2.5, z0], to: [x1, topY, z1], faces: boxFaces('#side', '#top') },
      // Subtle upper crown bevel with worn hammer dimples
      { from: [+(x0 + 1.2).toFixed(2), topY, +(z0 + 1.0).toFixed(2)], to: [+(x1 - 1.2).toFixed(2), +(topY + 1.4).toFixed(2), +(z1 - 1.0).toFixed(2)], faces: boxFaces('#side', '#top') }
    ]
  };
}

function boxFaces(side, top = side) {
  return {
    up: { texture: top, uv: [0, 0, 16, 16] }, down: { texture: side, uv: [0, 0, 16, 16] },
    north: { texture: side, uv: [0, 0, 16, 16] }, south: { texture: side, uv: [0, 0, 16, 16] },
    east: { texture: side, uv: [0, 0, 16, 16] }, west: { texture: side, uv: [0, 0, 16, 16] }
  };
}

function makeFireballComposite(stage) {
  const isBloom = stage === 'blooming';
  const stemH = isBloom ? 16 : 11;
  const gHalf = isBloom ? 5.6 : 2.6;
  const gy0 = isBloom ? 11.5 : 8.5, gy1 = +(gy0 + gHalf * 2).toFixed(2);
  const gMid = +((gy0 + gy1) * 0.5).toFixed(2);
  return {
    loader: 'neoforge:composite',
    ambientocclusion: false,
    render_type: 'minecraft:cutout',
    textures: { particle: `${NS}:block/kopje_rain_lily_globe` },
    children: {
      stem: {
        render_type: 'minecraft:cutout',
        textures: { stem: `${NS}:block/kopje_rain_lily_stem`, particle: `${NS}:block/kopje_rain_lily_stem` },
        elements: [45, -45].map(ang => ({
          from: [3.5, 0, 8], to: [12.5, stemH, 8],
          shade: false,
          rotation: { origin: [8, 0, 8], axis: 'y', angle: ang, rescale: false },
          faces: { north: { uv: [0, 0, 16, 16], texture: '#stem' }, south: { uv: [0, 0, 16, 16], texture: '#stem' } }
        }))
      },
      globe: {
        render_type: 'minecraft:cutout',
        textures: { globe: `${NS}:block/kopje_rain_lily_globe`, particle: `${NS}:block/kopje_rain_lily_globe` },
        elements: [
          ...[45, -45, 0, 22.5].map(ang => ({
            from: [+(8 - gHalf).toFixed(2), gy0, 8], to: [+(8 + gHalf).toFixed(2), gy1, 8],
            shade: false,
            rotation: { origin: [8, gMid, 8], axis: 'y', angle: ang, rescale: false },
            faces: { north: { uv: [0, 0, 16, 16], texture: '#globe' }, south: { uv: [0, 0, 16, 16], texture: '#globe' } }
          })),
          {
            from: [+(8 - gHalf).toFixed(2), gMid, +(8 - gHalf).toFixed(2)],
            to:   [+(8 + gHalf).toFixed(2), gMid, +(8 + gHalf).toFixed(2)],
            shade: false,
            faces: { up: { uv: [0, 0, 16, 16], texture: '#globe' }, down: { uv: [0, 0, 16, 16], texture: '#globe' } }
          }
        ]
      }
    }
  };
}

function buildAllModelsAndStates() {
  const blockModels = {}, itemModels = {}, blockstates = {}, particles = {};

  // 1) Resurrection Bush (dry / waking / alive)
  for (const st of ['dry', 'waking', 'alive']) {
    blockModels[`resurrection_bush_${st}`] = {
      ambientocclusion: false,
      render_type: 'minecraft:cutout',
      textures: { cross: `${NS}:block/resurrection_bush_${st}`, particle: `${NS}:block/resurrection_bush_${st}` },
      elements: (st === 'alive' ? [45, -45, 22.5, -22.5] : [45, -45]).map(ang => ({
        from: [1.5, 0, 8], to: [14.5, st === 'dry' ? 11 : (st === 'waking' ? 13 : 15), 8],
        shade: false,
        rotation: { origin: [8, 0, 8], axis: 'y', angle: ang, rescale: false },
        faces: { north: { uv: [0, 0, 16, 16], texture: '#cross' }, south: { uv: [0, 0, 16, 16], texture: '#cross' } }
      }))
    };
  }
  blockstates['resurrection_bush'] = {
    variants: {
      'state=dry':    { model: `${NS}:block/resurrection_bush_dry` },
      'state=waking': { model: `${NS}:block/resurrection_bush_waking` },
      'state=alive':  { model: `${NS}:block/resurrection_bush_alive` }
    }
  };
  itemModels['resurrection_bush'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/resurrection_bush` } };

  // 2) African Granite Lichen Crusts (multipart 6-face cling x orange/gold/sage)
  const lichenMultipart = [];
  for (const tone of ['orange', 'gold', 'sage']) {
    blockModels[`granite_lichen_${tone}`] = makeFlatClingModel(`${NS}:block/granite_lichen_${tone}`);
    lichenMultipart.push(...makeSixFaceMultipart(`${NS}:block/granite_lichen_${tone}`, { tone }));
  }
  blockstates['granite_lichen'] = { multipart: lichenMultipart };
  itemModels['granite_lichen'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/granite_lichen_orange` } };

  // 3) Kopje Fireball Rain-Lily (dormant / bud / blooming)
  blockModels['kopje_rain_lily_dormant'] = {
    parent: 'minecraft:block/cross',
    render_type: 'minecraft:cutout',
    textures: { cross: `${NS}:block/kopje_rain_lily_dormant` }
  };
  blockModels['kopje_rain_lily_bud'] = makeFireballComposite('bud');
  blockModels['kopje_rain_lily_blooming'] = makeFireballComposite('blooming');
  blockstates['kopje_rain_lily'] = {
    variants: {
      'stage=dormant':  { model: `${NS}:block/kopje_rain_lily_dormant` },
      'stage=bud':      { model: `${NS}:block/kopje_rain_lily_bud` },
      'stage=blooming': { model: `${NS}:block/kopje_rain_lily_blooming` }
    }
  };
  itemModels['kopje_rain_lily_bulb'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/kopje_rain_lily_bulb` } };

  // 4) Ancient Ochre Kopje Cave Paintings (4 motifs x 4 horizontal facings)
  const artVars = {};
  for (const motif of ['eland', 'elephant', 'giraffe', 'spiral']) {
    blockModels[`kopje_rock_art_${motif}`] = makeFlatClingModel(`${NS}:block/kopje_rock_art_${motif}`);
    for (const [fac, yRot] of [['south', 0], ['west', 90], ['north', 180], ['east', 270]]) {
      artVars[`facing=${fac},motif=${motif}`] = yRot ? { model: `${NS}:block/kopje_rock_art_${motif}`, y: yRot } : { model: `${NS}:block/kopje_rock_art_${motif}` };
    }
  }
  blockstates['kopje_rock_art'] = { variants: artVars };
  itemModels['kopje_rock_art'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/kopje_rock_art_eland` } };

  // 5) Interactive Serengeti Rock Gong (low / mid / high)
  blockModels['kopje_rock_gong_low']  = makeRockGongModel(1.06, 1.05, 5.2);
  blockModels['kopje_rock_gong_mid']  = makeRockGongModel(0.95, 0.94, 4.6);
  blockModels['kopje_rock_gong_high'] = makeRockGongModel(0.82, 0.80, 4.0);
  const gongVars = {};
  for (const pitch of ['low', 'mid', 'high']) {
    for (const [fac, yRot] of [['north', 0], ['east', 90], ['south', 180], ['west', 270]]) {
      gongVars[`facing=${fac},pitch=${pitch}`] = yRot ? { model: `${NS}:block/kopje_rock_gong_${pitch}`, y: yRot } : { model: `${NS}:block/kopje_rock_gong_${pitch}` };
    }
  }
  blockstates['kopje_rock_gong'] = { variants: gongVars };
  itemModels['kopje_rock_gong'] = { parent: `${NS}:block/kopje_rock_gong_mid` };

  // 6) Shallow Kopje Grotto Kit (Fern, Damp Moss Carpet, Kitum Salt Vein, Dangling Fig Cave Root)
  blockModels['grotto_fern'] = {
    parent: 'minecraft:block/cross',
    render_type: 'minecraft:cutout',
    textures: { cross: `${NS}:block/grotto_fern` }
  };
  blockstates['grotto_fern'] = { variants: { '': { model: `${NS}:block/grotto_fern` } } };
  itemModels['grotto_fern'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/grotto_fern` } };

  blockModels['grotto_moss'] = {
    parent: 'minecraft:block/carpet',
    textures: { wool: `${NS}:block/grotto_moss`, particle: `${NS}:block/grotto_moss` }
  };
  blockstates['grotto_moss'] = { variants: { '': { model: `${NS}:block/grotto_moss` } } };
  itemModels['grotto_moss'] = { parent: `${NS}:block/grotto_moss` };

  blockModels['kopje_salt_vein'] = makeFlatClingModel(`${NS}:block/kopje_salt_vein`);
  blockstates['kopje_salt_vein'] = { multipart: makeSixFaceMultipart(`${NS}:block/kopje_salt_vein`) };
  itemModels['kopje_salt_vein'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/kopje_salt_vein` } };
  itemModels['kopje_mineral_salt'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/kopje_mineral_salt` } };

  // Dangling Rock Fig Cave Taproot (top thicker collar -> mid sinuous cable -> tip tapering into seep-pool)
  const rootParts = [
    ['top', 5.2, 10.8, 0, 16],
    ['mid', 6.0, 10.0, 0, 16],
    ['tip', 6.5, 9.5,  3, 16]
  ];
  for (const [part, a, b, y0, y1] of rootParts) {
    blockModels[`rock_fig_cave_root_${part}`] = {
      parent: 'minecraft:block/block',
      textures: { bark: `${NS}:block/rock_fig_cave_root`, particle: `${NS}:block/rock_fig_cave_root` },
      elements: [{
        from: [a, y0, a], to: [b, y1, b],
        faces: {
          up:    { texture: '#bark', uv: [a, a, b, b] },
          down:  { texture: '#bark', uv: [a, a, b, b] },
          north: { texture: '#bark', uv: [a, 16 - y1, b, 16 - y0] },
          south: { texture: '#bark', uv: [a, 16 - y1, b, 16 - y0] },
          east:  { texture: '#bark', uv: [a, 16 - y1, b, 16 - y0] },
          west:  { texture: '#bark', uv: [a, 16 - y1, b, 16 - y0] }
        }
      }]
    };
  }
  blockstates['rock_fig_cave_root'] = {
    variants: {
      'part=top': { model: `${NS}:block/rock_fig_cave_root_top` },
      'part=mid': { model: `${NS}:block/rock_fig_cave_root_mid` },
      'part=tip': { model: `${NS}:block/rock_fig_cave_root_tip` }
    }
  };
  itemModels['rock_fig_cave_root'] = { parent: `${NS}:block/rock_fig_cave_root_mid` };

  // 7) 5 Particle JSONs
  for (const p of ['kopje_heat_shimmer', 'kopje_sunbeam_mote', 'kopje_pool_midge', 'kopje_pool_ripple', 'kopje_gong_wave']) {
    particles[p] = { textures: [`${NS}:${p}`] };
  }

  return { blockModels, itemModels, blockstates, particles };
}

// =============================================================================
// 3. CANONICAL GAMEPLAY, AMBIENCE & SHALLOW GROTTO SPEC FOR CLAUDE
// =============================================================================
function buildSpec() {
  return {
    biome: 'antcolonies:rocky_steppe',
    approved_studio_reference: 'references/rocky_steppe/wonders_and_grotto_studio.html',
    approved_date: '2026-12-15',
    plants_and_overlays: {
      resurrection_bush: {
        block: 'antcolonies:resurrection_bush',
        substrate: ['minecraft:dripstone_block', 'minecraft:andesite', 'minecraft:tuff', 'minecraft:cobblestone', 'antcolonies:steppe_grit', 'antcolonies:bedrock_pavement'],
        states: ['dry', 'waking', 'alive'],
        hydration_rule: 'Dry by default in sunny weather; when rained on or hit with a water bucket / splash water bottle, transitions dry -> waking (~3-6 s) -> alive (~8-12 s) and stays lush jade-green with golden catkins for 1-2 Minecraft days after rain before curling dry again.'
      },
      granite_lichen: {
        block: 'antcolonies:granite_lichen',
        tones: ['orange', 'gold', 'sage'],
        placement: '1px multi-face cling overlay (like glow_lichen) placed in natural clustered patches on sunlit upper and east/south faces of vanilla Dripstone, Andesite, Tuff, and Cobblestone Kopjes.'
      },
      kopje_rain_lily: {
        block: 'antcolonies:kopje_rain_lily',
        item_bulb: 'antcolonies:kopje_rain_lily_bulb',
        pollinator_tag: 'antcolonies:nectar_flowers',
        placement: 'Scattered along the greener rainwater-runoff apron at the foot of kopjes. Stays dormant until the Desert Bloom Rain Awakening, then buds and bursts into scarlet starburst globes for 1-2 Minecraft days.'
      }
    },
    unique_events_and_discoverables: {
      desert_bloom_rain_awakening: {
        trigger: 'Rain shower over antcolonies:rocky_steppe',
        effects: [
          'Resurrection Bushes visibly unfurl dry -> waking -> alive',
          'Dry/low gnamma rock pools fill cleanly with rainwater and ripple',
          'Dormant Kopje Fireball Rain-Lilies wake to bud -> blooming for 1-2 MC days',
          'Shallow exterior overhang cracks drip briefly while wet'
        ]
      },
      ancient_kopje_rock_art: {
        block: 'antcolonies:kopje_rock_art',
        motifs: ['eland', 'elephant', 'giraffe', 'spiral'],
        rarity: '~1 in 4 Hero Kopjes (Castle Kopje & Sentinel Promontory)',
        placement: 'Flush on dry sheltered back/entrance walls of overhangs and shallow Kopje Grotto mouths (never deep underground).'
      },
      serengeti_rock_gong: {
        block: 'antcolonies:kopje_rock_gong',
        pitches: { low_hz: 196.0, mid_hz: 293.66, high_hz: 440.0, inharmonic_partials: [1.0, 2.71, 5.15] },
        interaction: 'Right-clicking or tapping strikes the balanced granite slab, playing a resonant harmonic stone-bell ring audible across the kopje and emitting kopje_gong_wave particles.',
        rarity: '~1 in 3 Hero Kopjes on flat sunlit terraces or grotto mouths.'
      }
    },
    ambience: {
      midday_heat_shimmer_and_thermals: {
        window_day_time: [4000, 9000],
        clear_sky_only: true,
        particle: 'antcolonies:kopje_heat_shimmer',
        gameplay_thermal: 'Gentle upward thermal updraft column rising ~10-18 blocks above Hero Kopje crowns — natural soaring thermal for Martial Eagles and Elytra players!'
      },
      gnamma_pool_ripples_and_dusk_midges: {
        ripple_particle: 'antcolonies:kopje_pool_ripple',
        midge_particle: 'antcolonies:kopje_pool_midge',
        midge_window_day_time: [11500, 14500]
      },
      grotto_sunbeams_and_drips: {
        mote_particle: 'antcolonies:kopje_sunbeam_mote',
        drips: 'Continuous slow condensation drips inside shaded Kopje Grottos (and briefly on shallow exterior overhangs after rain).'
      }
    },
    shallow_kopje_grotto: {
      depth_blocks: [6, 12],
      frequency: '~1 in 2 Hero Kopjes (Castle Kopje, Sentinel Promontory, Whaleback Crown)',
      architecture: 'Vaulted Pure-Vanilla Tuff + Dripstone + Andesite + Packed Mud chamber carved into the kopje heart with 1-2 narrow 1-block daylight skylight fissures casting sunbeams onto a cool subterranean rainwater seep-pool.',
      grotto_blocks: {
        dangling_taproot: 'antcolonies:rock_fig_cave_root (drops from perched Rock Fig down through ceiling cracks to the seep-pool)',
        oasis_fern: 'antcolonies:grotto_fern (around cool seep-pool & sunbeam patches)',
        seep_moss: 'antcolonies:grotto_moss (damp velvet cushion rimming the pool)',
        mineral_salt_vein: 'antcolonies:kopje_salt_vein (Kitum-style sparkling salt crust on inner Tuff walls; drops antcolonies:kopje_mineral_salt)'
      },
      future_expansion_note: 'All 4 grotto blocks are designed as the shared core kit for the upcoming dedicated Shallow Kopje Cave Biome (next studio pass) and future cave wildlife (bats, cave crickets, whip scorpions, salt-licking wildlife).'
    }
  };
}

// =============================================================================
// 4. WRITE & VERIFY ENGINE
// =============================================================================
function ensureDir(p) { fs.mkdirSync(p, { recursive: true }); }

function writeAll() {
  const bTexDir = path.join(ASSETS, 'textures', 'block');
  const iTexDir = path.join(ASSETS, 'textures', 'item');
  const pTexDir = path.join(ASSETS, 'textures', 'particle');
  const bmDir = path.join(ASSETS, 'models', 'block');
  const imDir = path.join(ASSETS, 'models', 'item');
  const bsDir = path.join(ASSETS, 'blockstates');
  const ptDir = path.join(ASSETS, 'particles');
  const dataDir = path.join(DATA, 'rocky_steppe');
  [bTexDir, iTexDir, pTexDir, bmDir, imDir, bsDir, ptDir, dataDir].forEach(ensureDir);

  const { blockTex, itemTex, particleTex } = buildAllTextures();
  let pngCount = 0;
  for (const [n, rgba] of Object.entries(blockTex))    { fs.writeFileSync(path.join(bTexDir, `${n}.png`), encodePng(16, 16, rgba)); pngCount++; }
  for (const [n, rgba] of Object.entries(itemTex))     { fs.writeFileSync(path.join(iTexDir, `${n}.png`), encodePng(16, 16, rgba)); pngCount++; }
  for (const [n, rgba] of Object.entries(particleTex)) { fs.writeFileSync(path.join(pTexDir, `${n}.png`), encodePng(16, 16, rgba)); pngCount++; }

  const { blockModels, itemModels, blockstates, particles } = buildAllModelsAndStates();
  let jsonCount = 0;
  for (const [n, o] of Object.entries(blockModels)) { fs.writeFileSync(path.join(bmDir, `${n}.json`), JSON.stringify(o, null, 2) + '\n'); jsonCount++; }
  for (const [n, o] of Object.entries(itemModels))  { fs.writeFileSync(path.join(imDir, `${n}.json`), JSON.stringify(o, null, 2) + '\n'); jsonCount++; }
  for (const [n, o] of Object.entries(blockstates)) { fs.writeFileSync(path.join(bsDir, `${n}.json`), JSON.stringify(o, null, 2) + '\n'); jsonCount++; }
  for (const [n, o] of Object.entries(particles))   { fs.writeFileSync(path.join(ptDir, `${n}.json`), JSON.stringify(o, null, 2) + '\n'); jsonCount++; }

  fs.writeFileSync(path.join(dataDir, 'wonders_and_ambience_spec.json'), JSON.stringify(buildSpec(), null, 2) + '\n');
  jsonCount++;

  console.log(`EXPORTED Rocky Steppe Pass 3 Wonders & Grotto Kit: ${pngCount} PNGs, ${jsonCount} JSONs -> ${ASSETS}`);
}

function verifyAll() {
  const errors = [];
  const LEGAL_ANGLES = new Set([-45, -22.5, 0, 22.5, 45]);
  const bTexDir = path.join(ASSETS, 'textures', 'block');
  const iTexDir = path.join(ASSETS, 'textures', 'item');
  const pTexDir = path.join(ASSETS, 'textures', 'particle');
  const bmDir = path.join(ASSETS, 'models', 'block');
  const imDir = path.join(ASSETS, 'models', 'item');
  const bsDir = path.join(ASSETS, 'blockstates');
  const ptDir = path.join(ASSETS, 'particles');

  const { blockTex, itemTex, particleTex } = buildAllTextures();
  const { blockModels, itemModels, blockstates, particles } = buildAllModelsAndStates();

  let pngChecked = 0, modelChecked = 0, elemChecked = 0, itemChecked = 0, bsChecked = 0, ptChecked = 0;

  for (const [dir, dict, lbl] of [[bTexDir, blockTex, 'block'], [iTexDir, itemTex, 'item'], [pTexDir, particleTex, 'particle']]) {
    for (const n of Object.keys(dict)) {
      const p = path.join(dir, `${n}.png`);
      if (!fs.existsSync(p)) { errors.push(`Missing ${lbl} PNG: ${p}`); continue; }
      const { w, h } = decodePng(fs.readFileSync(p));
      if (w !== 16 || h !== 16) errors.push(`Bad ${lbl} PNG size ${n}: ${w}x${h}`);
      pngChecked++;
    }
  }

  function checkModel(m, name) {
    if (m.textures) {
      for (const [k, v] of Object.entries(m.textures)) {
        if (typeof v !== 'string') continue;
        if (v.startsWith(`${NS}:block/`)) {
          const tp = path.join(bTexDir, `${v.slice(`${NS}:block/`.length)}.png`);
          if (!fs.existsSync(tp)) errors.push(`Broken block tex in ${name}.${k}: ${v}`);
        } else if (v.startsWith(`${NS}:item/`)) {
          const tp = path.join(iTexDir, `${v.slice(`${NS}:item/`.length)}.png`);
          if (!fs.existsSync(tp)) errors.push(`Broken item tex in ${name}.${k}: ${v}`);
        }
      }
    }
    if (m.loader === 'neoforge:composite') {
      if (m.ambientocclusion !== false) errors.push(`CompositePartsTest: ${name} missing ambientocclusion: false`);
      if (m.children) for (const [ck, ch] of Object.entries(m.children)) {
        if (ch.render_type !== 'minecraft:cutout') errors.push(`CompositePartsTest: ${name}.${ck} render_type must be minecraft:cutout`);
      }
    }
    if (Array.isArray(m.elements)) {
      for (const el of m.elements) {
        elemChecked++;
        for (let i = 0; i < 3; i++) if (el.from[i] < -16 || el.to[i] > 32) errors.push(`OOB element in ${name}`);
        if (el.rotation && !LEGAL_ANGLES.has(el.rotation.angle)) errors.push(`Illegal angle in ${name}: ${el.rotation.angle}`);
        if (el.faces) for (const [f, fd] of Object.entries(el.faces)) if (fd.uv) for (const c of fd.uv) if (c < 0 || c > 16) errors.push(`OOB UV in ${name}.${f}`);
      }
    }
    if (m.children) for (const [ck, ch] of Object.entries(m.children)) checkModel(ch, `${name}.${ck}`);
  }

  for (const n of Object.keys(blockModels)) {
    const p = path.join(bmDir, `${n}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing block model: ${p}`); continue; }
    checkModel(JSON.parse(fs.readFileSync(p, 'utf8')), n); modelChecked++;
  }
  for (const n of Object.keys(itemModels)) {
    const p = path.join(imDir, `${n}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing item model: ${p}`); continue; }
    const m = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (m.parent && m.parent.startsWith(`${NS}:block/`) && !fs.existsSync(path.join(bmDir, `${m.parent.slice(`${NS}:block/`.length)}.json`))) {
      errors.push(`Broken item parent in ${n}: ${m.parent}`);
    }
    checkModel(m, `item:${n}`); itemChecked++;
  }
  for (const n of Object.keys(blockstates)) {
    const p = path.join(bsDir, `${n}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing blockstate: ${p}`); continue; }
    const bs = JSON.parse(fs.readFileSync(p, 'utf8'));
    const checkRef = e => {
      if (Array.isArray(e)) e.forEach(checkRef);
      else if (e && e.model && e.model.startsWith(`${NS}:block/`)) {
        const tgt = e.model.slice(`${NS}:block/`.length);
        if (!fs.existsSync(path.join(bmDir, `${tgt}.json`))) errors.push(`Broken blockstate ref in ${n}: ${e.model}`);
      }
    };
    if (bs.variants) Object.values(bs.variants).forEach(checkRef);
    if (bs.multipart) bs.multipart.forEach(part => checkRef(part.apply));
    bsChecked++;
  }
  for (const n of Object.keys(particles)) {
    const p = path.join(ptDir, `${n}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing particle json: ${p}`); continue; }
    const po = JSON.parse(fs.readFileSync(p, 'utf8'));
    for (const t of po.textures || []) {
      const tp = path.join(pTexDir, `${t.slice(`${NS}:`.length)}.png`);
      if (!fs.existsSync(tp)) errors.push(`Broken particle tex in ${n}: ${t}`);
    }
    ptChecked++;
  }

  const sp = path.join(DATA, 'rocky_steppe', 'wonders_and_ambience_spec.json');
  if (!fs.existsSync(sp)) errors.push(`Missing spec: ${sp}`);
  else JSON.parse(fs.readFileSync(sp, 'utf8'));

  if (errors.length > 0) {
    console.error(`VERIFY FAIL: ${errors.length} errors:\n - ` + errors.join('\n - '));
    process.exit(1);
  }
  console.log(`VERIFY PASS: 0 errors (${pngChecked} PNGs, ${modelChecked} block models [${elemChecked} elements], ${itemChecked} item models, ${bsChecked} blockstates, ${ptChecked} particles + 1 spec)`);
}

const cmd = process.argv[2] || 'game';
if (cmd === 'game') { writeAll(); verifyAll(); }
else if (cmd === 'verify') verifyAll();
else { console.error('Usage: node tools/rocky_steppe_wonders_export.js [game|verify]'); process.exit(1); }
