#!/usr/bin/env node
/**
 * Drylands Biome #4 — Red-Earth Thornveld (antcolonies:red_thornveld)
 * Complete Deterministic Minecraft 1.21.1 Asset Exporter & Verifier
 *
 * Approved by user 2026-12-13 across live 3D studio passes:
 *   - Pass 1 (red_thornveld_studio.html): Option A · Warm Kalahari Terracotta
 *       * Harmonizes seamlessly with Biome #1 red_earth (#A04E31), ochre_earth (#A5713B), straw_turf (#B98B42)
 *       * New ground & props: red_earth_pebble, red_dust_earth, red_dust_tracks, red_dust_drift (layers=1..4),
 *         mopane_leaf_litter (sparse|thick), upgraded 4-variant thornveld_twigs (Y-fork, hooked thorn sprig,
 *         Mopane copper-leaf branchlet, sun-bleached stick bundle), red_earth_burrow_mound
 *   - Pass 2 (mopane_minecrafty_studio.html): Variant 3 · Cozy Draped Bushveld Mopane (Colophospermum mopane)
 *       * Pure 1x1 solid full-block trunks + cozy chunky coppiced scrub + lush rounded clouds w/ 1-2 block
 *         hanging corner drapes + softer vanilla-native stripe-free grooved bark (#60544B) + fuller ~82%
 *         butterfly leaves in 3 staggered coats (olive, ochre, copper) + shade/scorched + dead snag & fallen branch
 *   - Pass 3 (red_thornveld_plants_studio.html): Option A · Authentic Kalahari Jewel Flora (PLANT-MAKER-ENGINE)
 *       * Black Thorn (Senegalia mellifera): 3 natural outlines + Flush Wall-Hugger, ivory hook thorns, post-rain blooms
 *       * Sickle Bush (Dichrostachys cinerea): airy vase w/ 3D hanging pink-and-gold lanterns & curly sickle pods
 *       * Tsamma Melon (Citrullus amarus): trailing vine w/ smooth marbled pale-jade wild melons + 3 items
 *       * Devil's Claw (Harpagophytum): low desert mat w/ 3D magenta-gold trumpet & woody grappling-hook pod + 2 items
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/red_thornveld_export.js game
 *   node tools/red_thornveld_export.js verify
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
// APPROVED PALETTES (Pass 1 Option A, Pass 2 V3 Cozy Mopane, Pass 3 Option A)
// =============================================================================
const PAL = {
  // Pass 1 · Option A Warm Kalahari Terracotta (matches Biome #1 drylands_redesign_export.js)
  red: '#A04E31', ochre: '#A5713B', dust: '#B8613E', dustTrack: '#7C3921',
  burrowSoil: '#863F26', splinter: '#B89872', ivoryThorn: '#E4DAC4',
  // Pass 2 · Variant 3 Cozy Draped Bushveld Mopane (soft vanilla-native bark, zero diagonal stripes!)
  barkBase: '#60544B', barkHi: '#75675C', barkLow: '#493F37', barkWarm: '#6A5A4E',
  deadBase: '#8E857B', deadHi: '#A79E93', deadLow: '#6D655C',
  charBase: '#38312C', charHi: '#4E443D', charDark: '#231E1B',
  ringLight: '#C59A72', ringMid: '#9B6C49', ringDark: '#6B4229',
  plankBase: '#8E5A3B', plankHi: '#A46D4B', plankShadow: '#74472D',
  leafOlive:  ['#425722', '#58722E', '#718D3C', '#8BA84F'],
  leafOchre:  ['#865C1E', '#AD7C2B', '#CE9C3E', '#E6BA58'],
  leafCopper: ['#7A3318', '#A34922', '#C46233', '#DE7E4B'],
  leafScorch: ['#523D1B', '#735624', '#946F2F', '#B28B42'],
  // Pass 3 · Option A Authentic Kalahari Jewel Flora
  btBark: '#3C3029', btHi: '#58483E', btLeaf: ['#4C5936', '#647349', '#7E8D5E'], btBloom: '#F6EED3',
  btDead: '#766C62',
  sbBark: '#635244', sbLeaf: ['#4F692E', '#6B8740', '#87A354'], sbPink: '#D95E9E', sbGold: '#F4C63B', sbPod: '#5A3A28',
  tsVine: ['#5F7552', '#7A916B'], tsMelonBase: '#BFD396', tsMelonStripe: '#4E7538', tsBloom: '#F2DC68',
  tsFlesh: '#EEF4D2', tsSeed: '#5C442B',
  dcLeaf: ['#5B7A5A', '#779675'], dcPetal: '#C43482', dcHi: '#E35FA7', dcThroat: '#F2C144', dcPod: '#6D543C'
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
  1.072,0.922,0.978,0.894,1.146,0.841,1.296,0.963,0.998,1.006,1.030,1.113,0.928,0.922,1.015,0.900
];

// =============================================================================
// MINIMAL ZERO-DEPENDENCY PNG ENCODER / DECODER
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
function hexRgb(hex) { const v = parseInt(hex.slice(1), 16); return [(v >> 16) & 255, (v >> 8) & 255, v & 255]; }
function clamp255(n) { return n < 0 ? 0 : (n > 255 ? 255 : n | 0); }
function mixRgb(a, b, t) { return [clamp255(a[0]+(b[0]-a[0])*t), clamp255(a[1]+(b[1]-a[1])*t), clamp255(a[2]+(b[2]-a[2])*t)]; }
function mulRgb(c, m) { return [clamp255(c[0]*m), clamp255(c[1]*m), clamp255(c[2]*m)]; }
function newTex(w = 16, h = 16) { return Buffer.alloc(w * h * 4); }
function setPx(buf, x, y, r, g, b, a = 255, w = 16) {
  const o = (y * w + x) * 4; buf[o]=clamp255(r); buf[o+1]=clamp255(g); buf[o+2]=clamp255(b); buf[o+3]=clamp255(a);
}
function edgeBleed(buf, w = 16, h = 16, passes = 4) {
  for (let p = 0; p < passes; p++) {
    const snap = Buffer.from(buf);
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      const o = (y * w + x) * 4; if (snap[o+3] > 0) continue;
      let sr = 0, sg = 0, sb = 0, cnt = 0;
      for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) {
        if (!dx && !dy) continue;
        const nx = x + dx, ny = y + dy;
        if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;
        const no = (ny * w + nx) * 4;
        if (snap[no+3] > 0 || (p > 0 && (snap[no] || snap[no+1] || snap[no+2]))) {
          sr += snap[no]; sg += snap[no+1]; sb += snap[no+2]; cnt++;
        }
      }
      if (cnt > 0) { buf[o]=Math.round(sr/cnt); buf[o+1]=Math.round(sg/cnt); buf[o+2]=Math.round(sb/cnt); buf[o+3]=0; }
    }
  }
}

// =============================================================================
// 1. ALL 16x16 CRISP MINECRAFT TEXTURES (RGB Edge-Bled where Cutout!)
// =============================================================================
const VANILLA_MOPANE_LEAF = [
  '12321.1232121.12','2332012332101232','1221012210122321','.01012321012101.',
  '1212332101232121','2321221012332132','121010.122101221','.01232123210101.',
  '1223321221012321','2321010101223320','1210123212321012','01.1233212210123',
  '12122101010.1221','2321012321212320','122101221232121.','.01.121012210101'
];
const MOPANE_SAPLING_ART = [
  '................','....23..23......','...12321232.....','...12210121..23.',
  '....01t.01..1232','..23..t.....1221','.1232..t..t..01.','.1221...tt......',
  '..01.t..t.......','......tt........','.......t........','.......t........',
  '......tt........','.......t........','......tt........','.....ttt........'
];
const BT_SPRAY_ART = [
  '.....12..t..21..','....121.i1t.122.','..t..01..t12.10.','.21t.t..21t.t...',
  '1221t12.121t.12.','.10.t21.t0..121.','....t.0.ti..01..','..12t..t.t..t...',
  '.121.t21.t12.t..','..0.t122t121t...','....t.10t.0.t...','.....t..t..t....',
  '......t.t.t.....','.......ttt......','.......tt.......','.......tt.......'
];
const BT_BLOOM_ART = [
  '.....bb..t..bb..','....bbb.i1t.bbb.','..t..b1..t12.b0.','.bbt.t..21t.t...',
  'bb21tbb.121t.bb.','.10.tbb.t0..bbb.','....t.0.ti..01..','..12t..t.t..t...',
  '.121.tbb.t12.t..','..0.tbbbt121t...','....t.10t.0.t...','.....t..t..t....',
  '......t.t.t.....','.......ttt......','.......tt.......','.......tt.......'
];
const SB_SPRAY_ART = [
  '...212....212...','..12101..12101..','.210t212210t212.','..0.t12101.t121.',
  '....t.0t0..t.0..','..212..t..212...','.12101.t.12101..','..0t212t210t21..',
  '...t121t121t0...','....t.0t0.t.....','.....t.t.t......','......ttt.......',
  '.......t........','.......t........','.......t........','................'
];
const TS_VINE_ART = [
  '.....11..11.....','....1011101.....','..11.01010.11...','.1011.101.1101..',
  '.11011.0.11011..','..01011011010...','....0100010.....','.....10001......',
  '...11.000.11....','..1011.0.1101...','..1101.0.1011...','...01..0..10....',
  '.......0........','.......0........','......00........','................'
];
const DC_LEAF_ART = [
  '.....11..11.....','....101..101....','...110111011....','..10101010101...',
  '...110101011....','..10101010101...','...011010110....','....0010100.....',
  '.....01010......','......010.......','.......0........','.......0........',
  '................','................','................','................'
];

function buildAllTextures() {
  const blockTex = {};
  const itemTex = {};

  const redRgb = hexRgb(PAL.red), ochreRgb = hexRgb(PAL.ochre), dustRgb = hexRgb(PAL.dust);
  const trackRgb = hexRgb(PAL.dustTrack), burRgb = hexRgb(PAL.burrowSoil);

  // --- PASS 1: Red-Earth Ground & Surface Props ---
  const redPebble = newTex(), redDust = newTex(), redDustTrack = newTex(), burSoil = newTex();
  const splinterTex = newTex(), ivoryTex = newTex();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const m = LUM_SOIL[y * 16 + x];
    // red_earth_pebble (worn trail terracotta w/ quartz/ironstone grains)
    let rp = mulRgb(redRgb, 0.94 + (m - 1.0) * 0.45);
    const r = hash2(x, y, 303);
    if (r > 0.91) rp = mixRgb(rp, [202, 178, 146], 0.52);
    else if (r < 0.08) rp = mulRgb(rp, 0.72);
    setPx(redPebble, x, y, ...rp);

    // red_dust_earth (soft powdery Tsavo dust-bath clay)
    const swirl = Math.sin(x * 0.55 + y * 0.35) * 0.05;
    const rd = mulRgb(dustRgb, 0.96 + (m - 1.0) * 0.25 + swirl);
    setPx(redDust, x, y, ...rd);

    // red_dust_tracks (elephant pad + warthog cloven hoof scuffs in dust)
    const dEle = Math.hypot(x - 10.5, y - 9.5);
    const inEle = dEle < 3.4 && dEle > 0.4, inRim = dEle >= 3.3 && dEle < 4.4;
    const inHoof = ((x === 3 || x === 4) && (y >= 3 && y <= 5)) || (x === 5 && y >= 4 && y <= 6);
    const rt = (inEle || inHoof) ? mixRgb(rd, trackRgb, 0.65) : (inRim ? mulRgb(rd, 1.12) : rd);
    setPx(redDustTrack, x, y, ...rt);

    // burrow_soil (fresh excavated damp red clay spoil)
    setPx(burSoil, x, y, ...mulRgb(burRgb, 0.90 + (m - 1.0) * 0.52));
    // splintered wood & ivory thorn utility textures for upgraded twigs
    setPx(splinterTex, x, y, ...mulRgb(hexRgb(PAL.splinter), 0.90 + hash2(x, y, 621) * 0.16));
    setPx(ivoryTex, x, y, ...mulRgb(hexRgb(PAL.ivoryThorn), 0.94 + hash2(x, y, 611) * 0.10));
  }
  blockTex['red_earth_pebble'] = redPebble;
  blockTex['red_dust_earth'] = redDust;
  blockTex['red_dust_tracks'] = redDustTrack;
  blockTex['red_earth_burrow_soil'] = burSoil;
  blockTex['thornveld_splinter'] = splinterTex;
  blockTex['thornveld_ivory_thorn'] = ivoryTex;

  // Mopane Copper Butterfly Leaf Litter (sparse & thick RGBA edge-bled)
  const litCols = [hexRgb(PAL.leafCopper[2]), hexRgb(PAL.leafCopper[1]), hexRgb(PAL.leafOchre[2]), hexRgb(PAL.leafOlive[2]), hexRgb(PAL.barkWarm)];
  function makeLitter(count, seed) {
    const t = newTex();
    for (let i = 0; i < count; i++) {
      const cx = 1 + Math.floor(hash2(i, 1, seed) * 14), cy = 1 + Math.floor(hash2(i, 2, seed) * 14);
      const col = litCols[Math.floor(hash2(i, 3, seed) * litCols.length)];
      const pts = hash2(i, 4, seed) > 0.5
        ? [[0,0,0.82],[1,0,1.0],[0,1,1.05],[-1,0,0.95],[0,-1,0.9]]
        : [[0,0,0.82],[1,-1,1.0],[1,0,1.05],[-1,0,0.95],[-1,1,0.9]];
      for (const [dx, dy, k] of pts) setPx(t, (cx+dx+16)%16, (cy+dy+16)%16, ...mulRgb(col, k), 255);
    }
    edgeBleed(t);
    return t;
  }
  blockTex['mopane_leaf_litter_sparse'] = makeLitter(11, 501);
  blockTex['mopane_leaf_litter_thick'] = makeLitter(24, 577);

  // --- PASS 2: Variant 3 Cozy Draped Bushveld Mopane (Softer Stripe-Free Vanilla Bark!) ---
  const bBase = hexRgb(PAL.barkBase), bHi = hexRgb(PAL.barkHi), bLow = hexRgb(PAL.barkLow), bWarm = hexRgb(PAL.barkWarm);
  const dBase = hexRgb(PAL.deadBase), dHi = hexRgb(PAL.deadHi), dLow = hexRgb(PAL.deadLow);
  const chBase = hexRgb(PAL.charBase), chHi = hexRgb(PAL.charHi), chDark = hexRgb(PAL.charDark);
  const rL = hexRgb(PAL.ringLight), rM = hexRgb(PAL.ringMid), rD = hexRgb(PAL.ringDark);
  const plB = hexRgb(PAL.plankBase), plH = hexRgb(PAL.plankHi), plS = hexRgb(PAL.plankShadow);

  const mBark = newTex(), mBarkTop = newTex(), mLogTop = newTex(), mDead = newTex(), mDeadTop = newTex();
  const mChar = newTex(), mPlanks = newTex();
  function vanillaBark(x, y, seed) {
    const streak = hash2(x, Math.floor((y + (x % 3) * 2) / 3), seed);
    let c = streak < 0.24 ? mixRgb(bBase, bLow, 0.72) : (streak > 0.74 ? mixRgb(bBase, bHi, 0.68) : (streak > 0.48 ? bWarm : bBase));
    return mulRgb(c, 0.93 + hash2(x, y, seed + 19) * 0.14);
  }
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    setPx(mBark, x, y, ...vanillaBark(x, y, 201));
    // Normal organic bark texture on top — ZERO diagonal stripes, ZERO pith holes!
    setPx(mBarkTop, x, y, ...vanillaBark(x, y, 251));

    // Cut log top (player-placed cut mopane_log only!)
    const dist = Math.hypot(x - 7.5, y - 7.5);
    const cl = dist > 6.5 ? vanillaBark(x, y, 201) : (Math.floor(dist) % 2 === 0 ? rL : (dist < 2.2 ? rD : rM));
    setPx(mLogTop, x, y, ...cl);

    // Dead wood side & top (normal organic grain, zero diagonal stripes!)
    const st1 = hash2(x, Math.floor((y + (x % 3)) / 3), 309);
    const dc1 = mulRgb(st1 < 0.25 ? dLow : (st1 > 0.74 ? dHi : dBase), 0.93 + hash2(x, y, 313) * 0.14);
    setPx(mDead, x, y, ...dc1);
    const st2 = hash2(x, Math.floor((y + (x % 3)) / 3), 353);
    const dc2 = mulRgb(st2 < 0.25 ? dLow : (st2 > 0.74 ? dHi : dBase), 0.93 + hash2(x, y, 359) * 0.14);
    setPx(mDeadTop, x, y, ...dc2);

    // Charred bark (fire ecology parity)
    let ch = mulRgb(chBase, 0.88 + hash2(x, y, 381) * 0.22);
    if (hash2(x, y, 383) < 0.22) ch = chDark; else if (hash2(x, y, 389) > 0.82) ch = chHi;
    setPx(mChar, x, y, ...ch);

    // Mopane hardwood planks
    let pl = mulRgb(plB, 0.94 + hash2(x, y, 277) * 0.12);
    if (y % 4 === 0) pl = plS; else if (y % 4 === 1) pl = mixRgb(pl, plH, 0.50);
    if ((y < 4 && x === 5) || (y >= 4 && y < 8 && x === 12) || (y >= 8 && y < 12 && x === 2) || (y >= 12 && x === 9)) pl = plS;
    setPx(mPlanks, x, y, ...pl);
  }
  Object.assign(blockTex, {
    mopane_bark: mBark, mopane_bark_top: mBarkTop, mopane_log_top: mLogTop,
    mopane_dead_bark: mDead, mopane_dead_bark_top: mDeadTop, mopane_bark_charred: mChar,
    mopane_planks: mPlanks
  });

  // Fuller ~82% Vanilla-Native Mopane Butterfly Leaves (Olive, Ochre, Copper + Shade + Scorched + Seedling)
  function makeLeafTex(rampHex, mult = 1.0) {
    const t = newTex(), r = rampHex.map(hexRgb);
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const ch = VANILLA_MOPANE_LEAF[y][x];
      if (ch !== '.') setPx(t, x, y, ...mulRgb(r[+ch], mult), 255);
    }
    edgeBleed(t);
    return t;
  }
  blockTex['mopane_leaves_olive'] = makeLeafTex(PAL.leafOlive, 1.0);
  blockTex['mopane_leaves_olive_shade'] = makeLeafTex(PAL.leafOlive, 0.82);
  blockTex['mopane_leaves_ochre'] = makeLeafTex(PAL.leafOchre, 1.0);
  blockTex['mopane_leaves_ochre_shade'] = makeLeafTex(PAL.leafOchre, 0.82);
  blockTex['mopane_leaves_copper'] = makeLeafTex(PAL.leafCopper, 1.0);
  blockTex['mopane_leaves_copper_shade'] = makeLeafTex(PAL.leafCopper, 0.82);
  blockTex['mopane_leaves_scorched'] = makeLeafTex(PAL.leafScorch, 1.0);

  const mSeed = newTex(), sR = PAL.leafOlive.map(hexRgb);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const ch = MOPANE_SAPLING_ART[y][x];
    if (ch === 't') setPx(mSeed, x, y, ...bBase, 255);
    else if (ch !== '.') setPx(mSeed, x, y, ...sR[+ch], 255);
  }
  edgeBleed(mSeed);
  blockTex['mopane_seedling'] = mSeed;

  // --- PASS 3: Option A Authentic Kalahari Jewel Thornveld Flora ---
  const btB = hexRgb(PAL.btBark), btH = hexRgb(PAL.btHi), btL = PAL.btLeaf.map(hexRgb);
  const btBl = hexRgb(PAL.btBloom), btD = hexRgb(PAL.btDead), iv = hexRgb(PAL.ivoryThorn);
  const btBarkTex = newTex(), btSprayLeaf = newTex(), btSprayBloom = newTex(), btDeadTwig = newTex();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    setPx(btBarkTex, x, y, ...mulRgb(x % 3 === 0 ? btH : btB, 0.88 + hash2(x, y, 301) * 0.22));
    const chL = BT_SPRAY_ART[y][x];
    if (chL === 't') setPx(btSprayLeaf, x, y, ...btB, 255);
    else if (chL === 'i') setPx(btSprayLeaf, x, y, ...iv, 255);
    else if (chL !== '.') setPx(btSprayLeaf, x, y, ...btL[+chL], 255);

    const chB = BT_BLOOM_ART[y][x];
    if (chB === 't') setPx(btSprayBloom, x, y, ...btB, 255);
    else if (chB === 'i') setPx(btSprayBloom, x, y, ...iv, 255);
    else if (chB === 'b') setPx(btSprayBloom, x, y, ...mulRgb(btBl, 0.92 + hash2(x, y, 311) * 0.12), 255);
    else if (chB !== '.') setPx(btSprayBloom, x, y, ...btL[+chB], 255);

    if (chL === 't') setPx(btDeadTwig, x, y, ...mulRgb(btD, 0.90 + hash2(x, y, 317) * 0.18), 255);
    else if (chL === 'i') setPx(btDeadTwig, x, y, ...iv, 255);
  }
  [btSprayLeaf, btSprayBloom, btDeadTwig].forEach(t => edgeBleed(t));
  Object.assign(blockTex, {
    black_thorn_bark: btBarkTex, black_thorn_spray: btSprayLeaf,
    black_thorn_spray_bloom: btSprayBloom, black_thorn_dead_spray: btDeadTwig
  });

  // Sickle Bush
  const sbB = hexRgb(PAL.sbBark), sbL = PAL.sbLeaf.map(hexRgb), sbP = hexRgb(PAL.sbPink), sbG = hexRgb(PAL.sbGold), sbPod = hexRgb(PAL.sbPod);
  const sbBarkTex = newTex(), sbSprayTex = newTex(), sbLanternTex = newTex(), sbPodTex = newTex();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    setPx(sbBarkTex, x, y, ...mulRgb(sbB, 0.88 + hash2(x, y, 401) * 0.22));
    const ch = SB_SPRAY_ART[y][x];
    if (ch === 't') setPx(sbSprayTex, x, y, ...sbB, 255);
    else if (ch !== '.') setPx(sbSprayTex, x, y, ...sbL[+ch], 255);
    const lc = y < 8 ? mixRgb(sbP, [255,220,238], x % 3 === 1 ? 0.22 : 0) : mixRgb(sbG, [255,248,190], x % 3 === 1 ? 0.24 : 0);
    setPx(sbLanternTex, x, y, ...mulRgb(lc, 0.90 + hash2(x, y, 419) * 0.18));
    setPx(sbPodTex, x, y, ...mulRgb(sbPod, 0.86 + (y % 3 === 0 ? 0.18 : -0.08) + hash2(x, y, 421) * 0.14));
  }
  edgeBleed(sbSprayTex);
  Object.assign(blockTex, {
    sickle_bush_bark: sbBarkTex, sickle_bush_spray: sbSprayTex,
    sickle_bush_lantern: sbLanternTex, sickle_bush_pod: sbPodTex
  });

  // Tsamma Melon
  const tsV = PAL.tsVine.map(hexRgb), tsM = hexRgb(PAL.tsMelonBase), tsS = hexRgb(PAL.tsMelonStripe), tsBl = hexRgb(PAL.tsBloom);
  const tsVineTex = newTex(), tsMelonTex = newTex(), tsBloomTex = newTex();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const ch = TS_VINE_ART[y][x];
    if (ch !== '.') setPx(tsVineTex, x, y, ...tsV[+ch], 255);
    const wave = Math.sin(y * 0.9) * 1.15, stripe = ((x + wave + 16) % 5) < 1.65;
    const n = hash2(x, y, 505);
    let mc = stripe ? mixRgb(tsS, tsM, n > 0.72 ? 0.45 : 0.08) : mixRgb(tsM, tsS, n > 0.85 ? 0.30 : 0.0);
    if (y < 2 || y > 13) mc = mulRgb(mc, 0.86);
    setPx(tsMelonTex, x, y, ...mulRgb(mc, 0.94 + n * 0.12));
    setPx(tsBloomTex, x, y, ...mulRgb(tsBl, 0.92 + hash2(x, y, 515) * 0.14));
  }
  edgeBleed(tsVineTex);
  Object.assign(blockTex, {
    tsamma_melon_vine: tsVineTex, tsamma_melon_rind: tsMelonTex, tsamma_melon_bloom: tsBloomTex
  });

  // Devil's Claw
  const dcL = PAL.dcLeaf.map(hexRgb), dcP = hexRgb(PAL.dcPetal), dcH = hexRgb(PAL.dcHi), dcT = hexRgb(PAL.dcThroat), dcPod = hexRgb(PAL.dcPod);
  const dcLeafTex = newTex(), dcPetalTex = newTex(), dcThroatTex = newTex(), dcPodTex = newTex();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const ch = DC_LEAF_ART[y][x];
    if (ch !== '.') setPx(dcLeafTex, x, y, ...dcL[+ch], 255);
    setPx(dcPetalTex, x, y, ...mixRgb(dcP, dcH, y < 7 ? 0.55 : 0.15));
    setPx(dcThroatTex, x, y, ...mixRgb(dcT, dcP, y > 10 ? 0.40 : 0.0));
    setPx(dcPodTex, x, y, ...mulRgb(dcPod, 0.86 + hash2(x, y, 611) * 0.24));
  }
  edgeBleed(dcLeafTex);
  Object.assign(blockTex, {
    devils_claw_leaf: dcLeafTex, devils_claw_petal: dcPetalTex,
    devils_claw_throat: dcThroatTex, devils_claw_pod: dcPodTex
  });

  // --- CRISP 16x16 INVENTORY ITEM ICONS (5 items + 2 bush/herb icons) ---
  const tsItem = newTex(), tsSlice = newTex(), tsSeeds = newTex(), dcPodItem = newTex(), dcSeeds = newTex();
  const flesh = hexRgb(PAL.tsFlesh), seedCol = hexRgb(PAL.tsSeed);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    // tsamma_melon (round marbled pale-jade melon)
    const d = Math.hypot(x - 7.5, y - 8.2);
    if (d <= 5.4) {
      const s = ((x + Math.sin(y * 0.9) * 1.1 + 16) % 4) < 1.3;
      const shade = d > 4.2 ? 0.80 : (x < 7 && y < 7 ? 1.08 : 1.0);
      setPx(tsItem, x, y, ...mulRgb(s ? tsS : tsM, shade), 255);
    } else if (y >= 1 && y <= 3 && (x === 7 || (y === 1 && x === 8))) {
      setPx(tsItem, x, y, ...tsV[0], 255);
    }
    // tsamma_melon_slice (pale-jade rind crescent w/ creamy-lime watery flesh & dark pips!)
    const ds = Math.hypot(x - 8, y - 5);
    if (y >= 5 && ds <= 7.2 && Math.abs(x - 8) <= 6) {
      if (ds > 5.8) setPx(tsSlice, x, y, ...tsS, 255);
      else if (ds > 5.0) setPx(tsSlice, x, y, ...tsM, 255);
      else {
        const isPip = ((x === 6 && y === 8) || (x === 9 && y === 9) || (x === 11 && y === 7) || (x === 8 && y === 7));
        setPx(tsSlice, x, y, ...(isPip ? seedCol : flesh), 255);
      }
    }
    // tsamma_melon_seeds (4 plump pumpkin-like desert seeds)
    for (const [sx, sy] of [[5,6],[10,5],[7,10],[11,11]]) {
      if (Math.abs(x - sx) <= 1 && Math.abs(y - sy) <= 1 && !(x === sx + 1 && y === sy + 1)) {
        setPx(tsSeeds, x, y, ...(x === sx && y === sy ? [218, 198, 152] : seedCol), 255);
      }
    }
    // devils_claw_pod (iconic curved woody grappling-hook claw!)
    const body = y >= 7 && y <= 12 && Math.abs(x - 8) <= 2;
    const armL = (y >= 3 && y <= 7 && Math.abs(x - (8 - (8 - y))) <= 1) || (y === 4 && x === 2);
    const armR = (y >= 3 && y <= 7 && Math.abs(x - (8 + (8 - y))) <= 1) || (y === 4 && x === 13);
    if (body || armL || armR) setPx(dcPodItem, x, y, ...mulRgb(dcPod, (x + y) % 2 ? 1.08 : 0.88), 255);
    // devils_claw_seeds
    for (const [sx, sy] of [[5,7],[10,6],[8,11]]) {
      if (Math.abs(x - sx) <= 1 && Math.abs(y - sy) <= 1) setPx(dcSeeds, x, y, ...(x === sx ? dcP : dcPod), 255);
    }
  }
  [tsItem, tsSlice, tsSeeds, dcPodItem, dcSeeds].forEach(t => edgeBleed(t));
  Object.assign(itemTex, {
    tsamma_melon: tsItem, tsamma_melon_slice: tsSlice, tsamma_melon_seeds: tsSeeds,
    devils_claw_pod: dcPodItem, devils_claw_seeds: dcSeeds
  });

  return { blockTex, itemTex };
}

// =============================================================================
// 2. MINECRAFT 1.21.1 LEGAL BLOCK MODELS, BLOCKSTATES, ITEMS & SPECS
// =============================================================================
function boxEl(from, to, texRef, rot = null, shade = true) {
  const el = {
    from: from.map(v => +v.toFixed(3)),
    to: to.map(v => +v.toFixed(3)),
    faces: {
      down:  { texture: texRef }, up:    { texture: texRef },
      north: { texture: texRef }, south: { texture: texRef },
      west:  { texture: texRef }, east:  { texture: texRef }
    }
  };
  if (rot) el.rotation = rot;
  if (!shade) el.shade = false;
  return el;
}

function cardEl(from, to, texRef, rot = null) {
  const el = {
    from: from.map(v => +v.toFixed(3)),
    to: to.map(v => +v.toFixed(3)),
    shade: false,
    faces: {
      north: { texture: texRef, uv: [0, 0, 16, 16] },
      south: { texture: texRef, uv: [0, 0, 16, 16] }
    }
  };
  if (rot) el.rotation = rot;
  return el;
}

function makeCubeAll(texName) {
  return { parent: 'minecraft:block/cube_all', textures: { all: `${NS}:block/${texName}` } };
}
function makeCubeCol(side, end) {
  return { parent: 'minecraft:block/cube_column', textures: { side: `${NS}:block/${side}`, end: `${NS}:block/${end}` } };
}
function makeLeavesModel(texName) {
  return {
    parent: 'minecraft:block/leaves',
    render_type: 'minecraft:cutout_mipped',
    textures: { all: `${NS}:block/${texName}` }
  };
}
function makeRot4Blockstate(modelRef) {
  return {
    variants: {
      '': [
        { model: modelRef },
        { model: modelRef, y: 90 },
        { model: modelRef, y: 180 },
        { model: modelRef, y: 270 }
      ]
    }
  };
}
function makeAxisBlockstate(modelRef, horizRef) {
  return {
    variants: {
      'axis=y': { model: modelRef },
      'axis=z': { model: horizRef || modelRef, x: 90 },
      'axis=x': { model: horizRef || modelRef, x: 90, y: 90 }
    }
  };
}

function buildAllAssets() {
  const models = {};
  const blockstates = {};
  const itemModels = {};
  const specs = {};
  const dataFiles = {};

  // --- PASS 1: Ground, Dust Drifts, Leaf Litter, Upgraded 4-Variant Twigs & Burrow Spoil ---
  models['block/red_earth_pebble'] = makeCubeAll('red_earth_pebble');
  blockstates['red_earth_pebble'] = makeRot4Blockstate(`${NS}:block/red_earth_pebble`);
  itemModels['red_earth_pebble'] = { parent: `${NS}:block/red_earth_pebble` };

  models['block/red_dust_earth'] = makeCubeAll('red_dust_earth');
  blockstates['red_dust_earth'] = makeRot4Blockstate(`${NS}:block/red_dust_earth`);
  itemModels['red_dust_earth'] = { parent: `${NS}:block/red_dust_earth` };

  models['block/red_dust_tracks'] = makeCubeAll('red_dust_tracks');
  blockstates['red_dust_tracks'] = makeRot4Blockstate(`${NS}:block/red_dust_tracks`);
  itemModels['red_dust_tracks'] = { parent: `${NS}:block/red_dust_tracks` };

  // Stepped Red-Dust Drift Layers (2, 4, 6, 8 px)
  const driftVars = {};
  for (let l = 1; l <= 4; l++) {
    const h = l * 2;
    models[`block/red_dust_drift_height_${h}`] = {
      parent: 'minecraft:block/block',
      textures: { all: `${NS}:block/red_dust_earth`, particle: `${NS}:block/red_dust_earth` },
      elements: [{
        from: [0, 0, 0], to: [16, h, 16],
        faces: {
          up:    { texture: '#all', uv: [0, 0, 16, 16] },
          down:  { texture: '#all', uv: [0, 0, 16, 16], cullface: 'down' },
          north: { texture: '#all', uv: [0, 16 - h, 16, 16] },
          south: { texture: '#all', uv: [0, 16 - h, 16, 16] },
          east:  { texture: '#all', uv: [0, 16 - h, 16, 16] },
          west:  { texture: '#all', uv: [0, 16 - h, 16, 16] }
        }
      }]
    };
    driftVars[`layers=${l}`] = [0, 90, 180, 270].map(y => ({ model: `${NS}:block/red_dust_drift_height_${h}`, ...(y ? { y } : {}) }));
  }
  blockstates['red_dust_drift'] = { variants: driftVars };
  itemModels['red_dust_drift'] = { parent: `${NS}:block/red_dust_drift_height_2` };

  // Mopane Copper Leaf Litter Carpet (sparse | thick)
  for (const d of ['sparse', 'thick']) {
    models[`block/mopane_leaf_litter_${d}`] = {
      render_type: 'minecraft:cutout_mipped',
      ambientocclusion: false,
      textures: { litter: `${NS}:block/mopane_leaf_litter_${d}`, particle: `${NS}:block/mopane_leaf_litter_${d}` },
      elements: [{
        from: [0, 0.25, 0], to: [16, 0.25, 16], shade: false,
        faces: { up: { texture: '#litter', uv: [0, 0, 16, 16] } }
      }]
    };
  }
  blockstates['mopane_leaf_litter'] = {
    variants: {
      'density=sparse': [0, 90, 180, 270].map(y => ({ model: `${NS}:block/mopane_leaf_litter_sparse`, ...(y ? { y } : {}) })),
      'density=thick':  [0, 90, 180, 270].map(y => ({ model: `${NS}:block/mopane_leaf_litter_thick`,  ...(y ? { y } : {}) }))
    }
  };
  itemModels['mopane_leaf_litter'] = { parent: `${NS}:block/mopane_leaf_litter_thick` };

  // UPGRADED 4-VARIANT RED-EARTH THORNVELD TWIGS (100% Legal Rotations {-45,-22.5,0,22.5,45}!)
  // Variant 0: Crooked Tapered Y-Fork w/ Splinter
  models['block/thornveld_twigs_0'] = {
    render_type: 'minecraft:cutout_mipped',
    textures: { bark: `${NS}:block/mopane_bark`, thorn: `${NS}:block/black_thorn_bark`, spl: `${NS}:block/thornveld_splinter`, particle: `${NS}:block/mopane_bark` },
    elements: [
      boxEl([2.5, 0, 7.0], [10.2, 1.5, 8.6], '#bark', { origin: [6.5, 0.75, 7.8], axis: 'y', angle: 22.5 }),
      boxEl([8.6, 0, 5.2], [14.0, 1.2, 6.4], '#bark', { origin: [9.0, 0.6, 5.8], axis: 'y', angle: -22.5 }),
      boxEl([8.8, 0.3, 8.8], [13.4, 1.3, 9.8], '#thorn', { origin: [9.2, 0.8, 9.3], axis: 'y', angle: 45 }),
      boxEl([1.2, 0.2, 7.3], [2.7, 1.3, 8.3], '#spl', { origin: [6.5, 0.75, 7.8], axis: 'y', angle: 22.5 }),
      boxEl([4.8, 0, 3.2], [8.4, 0.9, 4.1], '#thorn', { origin: [6.6, 0.45, 3.65], axis: 'y', angle: -45 })
    ]
  };
  // Variant 1: Zigzag Hooked Black-Thorn Sprig w/ 3D Pale Ivory Prickles
  models['block/thornveld_twigs_1'] = {
    render_type: 'minecraft:cutout_mipped',
    textures: { bark: `${NS}:block/black_thorn_bark`, ivory: `${NS}:block/thornveld_ivory_thorn`, particle: `${NS}:block/black_thorn_bark` },
    elements: [
      boxEl([2.0, 0, 6.8], [7.4, 1.2, 8.0], '#bark', { origin: [4.7, 0.6, 7.4], axis: 'y', angle: 22.5 }),
      boxEl([6.6, 0.2, 7.6], [11.6, 1.3, 8.7], '#bark', { origin: [9.1, 0.75, 8.15], axis: 'y', angle: -22.5 }),
      boxEl([10.8, 0.4, 6.8], [14.5, 1.3, 7.7], '#bark', { origin: [12.6, 0.85, 7.25], axis: 'y', angle: 22.5 }),
      // Sculpted 3D ivory hook thorns poking cleanly from twig nodes
      boxEl([5.8, 1.1, 7.0], [7.4, 2.2, 7.7], '#ivory', { origin: [6.6, 1.6, 7.35], axis: 'y', angle: -45 }),
      boxEl([9.8, 1.2, 7.4], [11.3, 2.2, 8.1], '#ivory', { origin: [10.5, 1.7, 7.75], axis: 'y', angle: 45 }),
      boxEl([3.6, 0.9, 6.2], [5.0, 1.8, 6.9], '#ivory', { origin: [4.3, 1.35, 6.55], axis: 'y', angle: 45 })
    ]
  };
  // Variant 2: Mopane Branchlet w/ Clinging Dry Copper & Ochre Butterfly Leaves
  models['block/thornveld_twigs_2'] = {
    render_type: 'minecraft:cutout_mipped',
    textures: { bark: `${NS}:block/mopane_bark`, cop: `${NS}:block/mopane_leaves_copper`, och: `${NS}:block/mopane_leaves_ochre`, particle: `${NS}:block/mopane_bark` },
    elements: [
      boxEl([2.2, 0, 7.2], [11.2, 1.4, 8.6], '#bark', { origin: [6.7, 0.7, 7.9], axis: 'y', angle: -22.5 }),
      boxEl([8.4, 0, 8.8], [13.0, 1.0, 9.8], '#bark', { origin: [10.7, 0.5, 9.3], axis: 'y', angle: 45 }),
      boxEl([10.2, 0.8, 5.8], [12.8, 1.4, 8.6], '#cop', { origin: [11.5, 1.1, 7.2], axis: 'y', angle: 22.5 }, false),
      boxEl([11.0, 0.7, 9.8], [13.4, 1.3, 12.4], '#och', { origin: [12.2, 1.0, 11.1], axis: 'y', angle: -22.5 }, false),
      boxEl([3.2, 0.6, 8.2], [5.4, 1.1, 10.6], '#cop', { origin: [4.3, 0.85, 9.4], axis: 'y', angle: 45 }, false)
    ]
  };
  // Variant 3: Sun-Bleached Broken Stick Bundle + Curled Bark Flake
  models['block/thornveld_twigs_3'] = {
    render_type: 'minecraft:cutout_mipped',
    textures: { dead: `${NS}:block/mopane_dead_bark`, bark: `${NS}:block/mopane_bark`, spl: `${NS}:block/thornveld_splinter`, particle: `${NS}:block/mopane_dead_bark` },
    elements: [
      boxEl([2.4, 0, 5.4], [10.8, 1.6, 7.2], '#dead', { origin: [6.6, 0.8, 6.3], axis: 'y', angle: 22.5 }),
      boxEl([6.2, 0, 9.2], [13.0, 1.2, 10.4], '#bark', { origin: [9.6, 0.6, 9.8], axis: 'y', angle: -45 }),
      boxEl([3.2, 0.2, 10.0], [6.8, 1.0, 12.6], '#bark', { origin: [5.0, 0.6, 11.3], axis: 'y', angle: 22.5 }),
      boxEl([10.6, 0, 4.8], [14.4, 1.1, 5.8], '#spl', { origin: [12.5, 0.55, 5.3], axis: 'y', angle: 45 })
    ]
  };
  const twigVars = {};
  for (let v = 0; v < 4; v++) {
    twigVars[`variant=${v}`] = [0, 90, 180, 270].map(y => ({ model: `${NS}:block/thornveld_twigs_${v}`, ...(y ? { y } : {}) }));
  }
  blockstates['thornveld_twigs'] = { variants: twigVars };
  itemModels['thornveld_twigs'] = { parent: `${NS}:block/thornveld_twigs_1` };

  // Root-Tucked Red-Earth Burrow Spoil Heap
  models['block/red_earth_burrow_mound'] = {
    parent: 'minecraft:block/block',
    textures: { soil: `${NS}:block/red_earth_burrow_soil`, dust: `${NS}:block/red_dust_earth`, dark: `${NS}:block/black_thorn_bark`, particle: `${NS}:block/red_earth_burrow_soil` },
    elements: [
      boxEl([4, 0, 1], [12, 4.5, 6], '#dark'),
      boxEl([2, 0, 5], [14, 6.0, 11], '#soil'),
      boxEl([3, 0, 10], [13, 3.0, 14], '#soil'),
      boxEl([4.5, 0, 13], [11.5, 1.5, 16], '#dust')
    ]
  };
  blockstates['red_earth_burrow_mound'] = {
    variants: {
      'facing=north': { model: `${NS}:block/red_earth_burrow_mound`, y: 180 },
      'facing=south': { model: `${NS}:block/red_earth_burrow_mound` },
      'facing=east':  { model: `${NS}:block/red_earth_burrow_mound`, y: 270 },
      'facing=west':  { model: `${NS}:block/red_earth_burrow_mound`, y: 90 }
    }
  };
  itemModels['red_earth_burrow_mound'] = { parent: `${NS}:block/red_earth_burrow_mound` };

  // --- PASS 2: Variant 3 Cozy Draped Bushveld Mopane Tree Pack ---
  models['block/mopane_log'] = makeCubeCol('mopane_bark', 'mopane_log_top');
  models['block/mopane_log_horizontal'] = { parent: 'minecraft:block/cube_column_horizontal', textures: { side: `${NS}:block/mopane_bark`, end: `${NS}:block/mopane_log_top` } };
  blockstates['mopane_log'] = makeAxisBlockstate(`${NS}:block/mopane_log`, `${NS}:block/mopane_log_horizontal`);
  itemModels['mopane_log'] = { parent: `${NS}:block/mopane_log` };

  // All-around continuous stripe-free living bark (ZERO pith holes, ZERO diagonal stripes!)
  models['block/mopane_wood'] = makeCubeCol('mopane_bark', 'mopane_bark_top');
  models['block/mopane_wood_charred'] = makeCubeAll('mopane_bark_charred');
  blockstates['mopane_wood'] = {
    variants: {
      'axis=y,charred=false': { model: `${NS}:block/mopane_wood` },
      'axis=z,charred=false': { model: `${NS}:block/mopane_wood`, x: 90 },
      'axis=x,charred=false': { model: `${NS}:block/mopane_wood`, x: 90, y: 90 },
      'axis=y,charred=true':  { model: `${NS}:block/mopane_wood_charred` },
      'axis=z,charred=true':  { model: `${NS}:block/mopane_wood_charred`, x: 90 },
      'axis=x,charred=true':  { model: `${NS}:block/mopane_wood_charred`, x: 90, y: 90 }
    }
  };
  itemModels['mopane_wood'] = { parent: `${NS}:block/mopane_wood` };

  // Dead Snag Wood (all-around weathered silver-ash bark, zero diagonal stripes!)
  models['block/mopane_dead_wood'] = makeCubeCol('mopane_dead_bark', 'mopane_dead_bark_top');
  blockstates['mopane_dead_wood'] = makeAxisBlockstate(`${NS}:block/mopane_dead_wood`);
  itemModels['mopane_dead_wood'] = { parent: `${NS}:block/mopane_dead_wood` };

  // Mopane Leaves (3 staggered coats + shade + scorched)
  for (const c of ['olive', 'ochre', 'copper']) {
    models[`block/mopane_leaves_${c}`] = makeLeavesModel(`mopane_leaves_${c}`);
    models[`block/mopane_leaves_${c}_shade`] = makeLeavesModel(`mopane_leaves_${c}_shade`);
  }
  models['block/mopane_leaves_scorched'] = makeLeavesModel('mopane_leaves_scorched');
  blockstates['mopane_leaves'] = {
    variants: {
      'coat=olive,shade=false,scorched=false':  { model: `${NS}:block/mopane_leaves_olive` },
      'coat=olive,shade=true,scorched=false':   { model: `${NS}:block/mopane_leaves_olive_shade` },
      'coat=ochre,shade=false,scorched=false':  { model: `${NS}:block/mopane_leaves_ochre` },
      'coat=ochre,shade=true,scorched=false':   { model: `${NS}:block/mopane_leaves_ochre_shade` },
      'coat=copper,shade=false,scorched=false': { model: `${NS}:block/mopane_leaves_copper` },
      'coat=copper,shade=true,scorched=false':  { model: `${NS}:block/mopane_leaves_copper_shade` },
      'coat=olive,shade=false,scorched=true':   { model: `${NS}:block/mopane_leaves_scorched` },
      'coat=olive,shade=true,scorched=true':    { model: `${NS}:block/mopane_leaves_scorched` },
      'coat=ochre,shade=false,scorched=true':   { model: `${NS}:block/mopane_leaves_scorched` },
      'coat=ochre,shade=true,scorched=true':    { model: `${NS}:block/mopane_leaves_scorched` },
      'coat=copper,shade=false,scorched=true':  { model: `${NS}:block/mopane_leaves_scorched` },
      'coat=copper,shade=true,scorched=true':   { model: `${NS}:block/mopane_leaves_scorched` }
    }
  };
  itemModels['mopane_leaves'] = { parent: `${NS}:block/mopane_leaves_copper` };

  // Mopane Seedling, Planks, Fallen Branch
  models['block/mopane_seedling'] = { parent: 'minecraft:block/cross', render_type: 'minecraft:cutout', textures: { cross: `${NS}:block/mopane_seedling` } };
  blockstates['mopane_seedling'] = { variants: { '': { model: `${NS}:block/mopane_seedling` } } };
  itemModels['mopane_seedling'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/mopane_seedling` } };

  models['block/mopane_planks'] = makeCubeAll('mopane_planks');
  blockstates['mopane_planks'] = { variants: { '': { model: `${NS}:block/mopane_planks` } } };
  itemModels['mopane_planks'] = { parent: `${NS}:block/mopane_planks` };

  models['block/mopane_fallen_branch'] = {
    parent: 'minecraft:block/block',
    textures: { dead: `${NS}:block/mopane_dead_bark`, bark: `${NS}:block/mopane_bark`, spl: `${NS}:block/thornveld_splinter`, particle: `${NS}:block/mopane_dead_bark` },
    elements: [
      boxEl([-4, 0, 5.8], [9.5, 4.0, 10.2], '#dead', { origin: [3, 2, 8], axis: 'y', angle: 22.5 }),
      boxEl([8.0, 0, 6.6], [19.5, 3.2, 9.8], '#dead', { origin: [13, 1.6, 8.2], axis: 'y', angle: -22.5 }),
      boxEl([6.5, 1.0, 2.0], [11.5, 3.2, 6.8], '#bark', { origin: [9, 2.1, 4.4], axis: 'y', angle: -45 }),
      boxEl([-5.8, 0.5, 6.4], [-3.6, 3.5, 9.6], '#spl', { origin: [3, 2, 8], axis: 'y', angle: 22.5 })
    ]
  };
  blockstates['mopane_fallen_branch'] = makeRot4Blockstate(`${NS}:block/mopane_fallen_branch`);
  itemModels['mopane_fallen_branch'] = { parent: `${NS}:block/mopane_fallen_branch` };

  // Canonical Variant 3 Cozy Draped Bushveld Mopane Worldgen Spec
  specs['trees/mopane_specs.json'] = {
    species: 'mopane',
    scientific_name: 'Colophospermum mopane',
    approved_date: '2026-12-13',
    style: 'Variant 3: Cozy Draped Bushveld Mopane (100% 1x1 full-block trunks + fuller ~82% vanilla butterfly leaves + 1-2 block hanging corner drapes)',
    biome_primary: 'antcolonies:red_thornveld',
    rules: {
      all_around_bark: true,
      no_diagonal_top_stripes: true,
      no_limb_pith_holes: true,
      pure_full_block_trunks: true,
      grove_size_trees: [3, 7],
      grove_coat_mix_weights: { olive: 0.30, ochre: 0.35, copper: 0.35 },
      drip_line_litter_block: 'antcolonies:mopane_leaf_litter'
    },
    forms: {
      sapling: { height_blocks: [1.0, 1.5], block: 'antcolonies:mopane_seedling' },
      coppiced_scrub: {
        weight: 0.20,
        height_blocks: [3, 4],
        crown_width_blocks: [4, 5],
        trunk_blocks: [[0,0,0],[0,1,0]],
        canopy_layers: [
          { y: 1, rx: 2, rz: 1, trim_corners: true },
          { y: 2, rx: 2, rz: 2, trim_corners: true },
          { y: 3, rx: 1, rz: 1, trim_corners: true }
        ],
        note: 'Cozy elephant-browsed Mopane bush mound on red earth'
      },
      mature_bushveld: {
        weight: 0.50,
        height_blocks: [6, 7],
        crown_width_blocks: [6, 7],
        trunk_blocks: [[0,0,0],[0,1,0],[0,2,0],[-1,3,0],[-1,4,-1],[1,3,1],[1,4,1],[0,3,-1]],
        canopy_layers: [
          { y: 4, rx: 3, rz: 3, trim_corners: true },
          { y: 5, rx: 2, rz: 2, trim_corners: true },
          { y: 6, rx: 1, rz: 1, trim_corners: false }
        ],
        hanging_corner_drapes: { count: [5, 7], drop_blocks: [1, 2] }
      },
      mature_cathedral: {
        weight: 0.30,
        height_blocks: [7, 8],
        crown_width_blocks: [6, 7],
        trunk_blocks: [[0,0,0],[0,1,0],[0,2,0],[0,3,0],[-1,4,0],[-1,5,-1],[1,4,1],[1,5,1],[0,4,-1]],
        canopy_layers: [
          { y: 5, rx: 3, rz: 3, trim_corners: true },
          { y: 6, rx: 2, rz: 2, trim_corners: true },
          { y: 7, rx: 1, rz: 1, trim_corners: false }
        ],
        hanging_corner_drapes: { count: [6, 8], drop_blocks: [1, 2] }
      },
      dead_snag: {
        height_blocks: [5, 7],
        wood_block: 'antcolonies:mopane_dead_wood',
        trunk_blocks: [[0,0,0],[0,1,0],[0,2,0],[-1,3,0],[-1,4,-1],[1,3,1],[1,4,1],[0,3,-1]],
        fallen_branch_scatter: [1, 3]
      }
    }
  };

  // --- PASS 3: Thornveld Flora Pack (neoforge:composite, cutout_mipped, 100% MC 1.21.1 legal!) ---
  // Helper: Build a clean neoforge:composite bush/plant root model + child part models
  function addCompositePlant(name, childParts, renderType = 'minecraft:cutout_mipped') {
    const children = {};
    for (const [partKey, partModel] of Object.entries(childParts)) {
      const partPath = `block/${name}/${partKey}`;
      models[partPath] = partModel;
      children[partKey] = { parent: `${NS}:${partPath}` };
    }
    models[`block/${name}`] = {
      loader: 'neoforge:composite',
      render_type: renderType,
      textures: { particle: Object.values(childParts)[0].textures.particle },
      children
    };
  }

  // 1. BLACK THORN (Senegalia mellifera) — 4 Forms (0 Low Fan, 1 Crooked Fork, 2 Weathered Half-Dead, 3 Wall-Hugger) x leafy|blooming + sprout + young
  function makeBlackThornModel(formIdx, blooming) {
    const sprayTex = `${NS}:block/${blooming ? 'black_thorn_spray_bloom' : 'black_thorn_spray'}`;
    const deadTex = `${NS}:block/black_thorn_dead_spray`;
    const barkTex = `${NS}:block/black_thorn_bark`;
    const ivTex = `${NS}:block/thornveld_ivory_thorn`;
    const isTall = formIdx === 1;
    const isWeathered = formIdx === 2;
    const isWall = formIdx === 3; // Flush Wall-Hugger (+X facing, back >= -7.0 px!)

    const stemEls = [
      boxEl([6.8, 0, 6.8], [9.2, isTall ? 6.5 : 4.5, 9.2], '#bark'),
      // Diverging crooked dark forks
      boxEl([7.2, 3.5, 7.2], [8.8, isTall ? 15.5 : 11.5, 8.8], '#bark', { origin: [8, 4, 8], axis: 'z', angle: -22.5 }),
      boxEl([7.2, 3.5, 7.2], [8.8, isTall ? 14.5 : 11.0, 8.8], '#bark', { origin: [8, 4, 8], axis: 'x', angle: 22.5 }),
      boxEl([7.2, 3.5, 7.2], [8.8, isTall ? 13.5 : 10.5, 8.8], '#bark', { origin: [8, 4, 8], axis: 'x', angle: -22.5 }),
      // Paired 3D ivory hook thorns at branch elbows
      boxEl([9.4, 9.0, 7.4], [11.2, 10.2, 8.2], '#ivory', { origin: [10, 9.5, 7.8], axis: 'y', angle: 45 }),
      boxEl([7.4, 8.5, 9.8], [8.2, 9.7, 11.6], '#ivory', { origin: [7.8, 9.1, 10.7], axis: 'y', angle: -45 })
    ];
    if (!isWall) {
      stemEls.push(boxEl([7.2, 3.5, 7.2], [8.8, isTall ? 15.0 : 11.0, 8.8], '#bark', { origin: [8, 4, 8], axis: 'z', angle: 22.5 }));
      stemEls.push(boxEl([4.8, 8.8, 7.4], [6.6, 10.0, 8.2], '#ivory', { origin: [5.7, 9.4, 7.8], axis: 'y', angle: -45 }));
    }

    const xMin = isWall ? 1.5 : -6.5;
    const hTop = isTall ? 28.5 : 21.5;
    const hBot = isTall ? 7.5 : 4.5;
    const sprayEls = [
      cardEl([xMin, hBot, 8.0], [22.5, hTop, 8.0], '#spray', { origin: [8, 12, 8], axis: 'y', angle: 22.5 }),
      cardEl([xMin, hBot, 8.0], [22.5, hTop, 8.0], isWeathered ? '#dead' : '#spray', { origin: [8, 12, 8], axis: 'y', angle: -22.5 }),
      cardEl([xMin + 2, hBot + 2, 8.0], [20.5, hTop - 1, 8.0], '#spray', { origin: [8, 12, 8], axis: 'y', angle: 45 }),
      cardEl([xMin + 2, hBot + 2, 8.0], [20.5, hTop - 1, 8.0], isWeathered ? '#dead' : '#spray', { origin: [8, 12, 8], axis: 'y', angle: -45 })
    ];

    return {
      stems: {
        render_type: 'minecraft:cutout_mipped',
        textures: { bark: barkTex, ivory: ivTex, particle: barkTex },
        elements: stemEls
      },
      canopy: {
        render_type: 'minecraft:cutout_mipped',
        textures: { spray: sprayTex, dead: deadTex, particle: sprayTex },
        elements: sprayEls
      }
    };
  }

  models['block/black_thorn_sprout'] = {
    render_type: 'minecraft:cutout_mipped',
    textures: { spray: `${NS}:block/black_thorn_spray`, particle: `${NS}:block/black_thorn_spray` },
    elements: [
      cardEl([3, 0, 8], [13, 10, 8], '#spray', { origin: [8, 5, 8], axis: 'y', angle: 45 }),
      cardEl([3, 0, 8], [13, 10, 8], '#spray', { origin: [8, 5, 8], axis: 'y', angle: -45 })
    ]
  };
  models['block/black_thorn_young'] = {
    render_type: 'minecraft:cutout_mipped',
    textures: { bark: `${NS}:block/black_thorn_bark`, spray: `${NS}:block/black_thorn_spray`, particle: `${NS}:block/black_thorn_spray` },
    elements: [
      boxEl([7.2, 0, 7.2], [8.8, 8.0, 8.8], '#bark'),
      cardEl([1, 2, 8], [15, 16, 8], '#spray', { origin: [8, 8, 8], axis: 'y', angle: 45 }),
      cardEl([1, 2, 8], [15, 16, 8], '#spray', { origin: [8, 8, 8], axis: 'y', angle: -45 })
    ]
  };
  const btVars = {
    'stage=sprout,form=0': { model: `${NS}:block/black_thorn_sprout` },
    'stage=young,form=0':  { model: `${NS}:block/black_thorn_young` }
  };
  for (let f = 0; f < 4; f++) {
    for (const [st, bl] of [['leafy', false], ['blooming', true]]) {
      const mName = `black_thorn_${st}_f${f}`;
      addCompositePlant(mName, makeBlackThornModel(f, bl));
      btVars[`stage=${st},form=${f}`] = f === 3
        ? { model: `${NS}:block/${mName}` }
        : [0, 90, 180, 270].map(y => ({ model: `${NS}:block/${mName}`, ...(y ? { y } : {}) }));
    }
  }
  blockstates['black_thorn'] = { variants: btVars };
  itemModels['black_thorn'] = { parent: `${NS}:block/black_thorn_young` };

  // 2. SICKLE BUSH (Dichrostachys cinerea) — leafy | flowering (3D 2-tone pink-gold lanterns!) | pods (curly brown pods!)
  function makeSickleModel(stage, isWall) {
    const barkTex = `${NS}:block/sickle_bush_bark`, sprayTex = `${NS}:block/sickle_bush_spray`;
    const lantTex = `${NS}:block/sickle_bush_lantern`, podTex = `${NS}:block/sickle_bush_pod`;
    const xMin = isWall ? 1.5 : -4.5;
    const stemEls = [
      boxEl([7.0, 0, 7.0], [9.0, 6.5, 9.0], '#bark'),
      boxEl([7.4, 5.0, 7.4], [8.6, 20.0, 8.6], '#bark', { origin: [8, 5, 8], axis: 'z', angle: -22.5 }),
      boxEl([7.4, 5.0, 7.4], [8.6, 19.5, 8.6], '#bark', { origin: [8, 5, 8], axis: 'x', angle: 22.5 }),
      boxEl([7.4, 5.0, 7.4], [8.6, 18.5, 8.6], '#bark', { origin: [8, 5, 8], axis: 'x', angle: -22.5 })
    ];
    if (!isWall) stemEls.push(boxEl([7.4, 5.0, 7.4], [8.6, 19.0, 8.6], '#bark', { origin: [8, 5, 8], axis: 'z', angle: 22.5 }));
    const sprayEls = [
      cardEl([xMin, 9.0, 8.0], [20.5, 29.0, 8.0], '#spray', { origin: [8, 16, 8], axis: 'y', angle: 45 }),
      cardEl([xMin, 9.0, 8.0], [20.5, 29.0, 8.0], '#spray', { origin: [8, 16, 8], axis: 'y', angle: -45 }),
      cardEl([xMin + 1.5, 11.0, 8.0], [19.0, 30.5, 8.0], '#spray', { origin: [8, 18, 8], axis: 'y', angle: 22.5 })
    ];
    const parts = {
      stems: { render_type: 'minecraft:cutout_mipped', textures: { bark: barkTex, particle: barkTex }, elements: stemEls },
      foliage: { render_type: 'minecraft:cutout_mipped', textures: { spray: sprayTex, particle: sprayTex }, elements: sprayEls }
    };
    const anchorPts = isWall ? [[15.5, 21.0, 8.0], [12.0, 23.0, 14.5], [12.0, 22.0, 2.0], [16.5, 17.5, 11.0]]
                             : [[15.5, 21.0, 8.0], [0.5, 22.0, 8.0], [8.0, 23.5, 15.5], [8.0, 20.5, 0.5], [13.5, 18.5, 13.5]];
    if (stage === 'flowering') {
      const lEls = [];
      for (const [lx, ly, lz] of anchorPts) {
        lEls.push(boxEl([lx - 0.85, ly - 3.2, lz - 0.85], [lx + 0.85, ly, lz + 0.85], '#lantern', null, false));
      }
      parts.lanterns = { render_type: 'minecraft:cutout_mipped', textures: { lantern: lantTex, particle: lantTex }, elements: lEls };
    } else if (stage === 'pods') {
      const pEls = [];
      for (const [px, py, pz] of anchorPts) {
        pEls.push(boxEl([px - 1.2, py - 2.4, pz - 0.5], [px + 0.6, py - 0.4, pz + 0.6], '#pod', { origin: [px, py - 1.4, pz], axis: 'z', angle: 22.5 }));
        pEls.push(boxEl([px - 0.4, py - 3.6, pz - 0.6], [px + 1.2, py - 1.8, pz + 0.8], '#pod', { origin: [px, py - 2.6, pz], axis: 'x', angle: -22.5 }));
      }
      parts.pods = { render_type: 'minecraft:cutout_mipped', textures: { pod: podTex, particle: podTex }, elements: pEls };
    }
    return parts;
  }
  models['block/sickle_bush_sprout'] = {
    render_type: 'minecraft:cutout_mipped',
    textures: { spray: `${NS}:block/sickle_bush_spray`, particle: `${NS}:block/sickle_bush_spray` },
    elements: [
      cardEl([3, 0, 8], [13, 10, 8], '#spray', { origin: [8, 5, 8], axis: 'y', angle: 45 }),
      cardEl([3, 0, 8], [13, 10, 8], '#spray', { origin: [8, 5, 8], axis: 'y', angle: -45 })
    ]
  };
  models['block/sickle_bush_young'] = {
    render_type: 'minecraft:cutout_mipped',
    textures: { bark: `${NS}:block/sickle_bush_bark`, spray: `${NS}:block/sickle_bush_spray`, particle: `${NS}:block/sickle_bush_spray` },
    elements: [
      boxEl([7.3, 0, 7.3], [8.7, 9.0, 8.7], '#bark'),
      cardEl([1.5, 3, 8], [14.5, 16, 8], '#spray', { origin: [8, 9, 8], axis: 'y', angle: 45 }),
      cardEl([1.5, 3, 8], [14.5, 16, 8], '#spray', { origin: [8, 9, 8], axis: 'y', angle: -45 })
    ]
  };
  const sbVars = {
    'stage=sprout,wall=false': { model: `${NS}:block/sickle_bush_sprout` },
    'stage=young,wall=false':  { model: `${NS}:block/sickle_bush_young` }
  };
  for (const st of ['leafy', 'flowering', 'pods']) {
    for (const w of [false, true]) {
      const mName = `sickle_bush_${st}${w ? '_wall' : ''}`;
      addCompositePlant(mName, makeSickleModel(st, w));
      sbVars[`stage=${st},wall=${w}`] = w
        ? { model: `${NS}:block/${mName}` }
        : [0, 90, 180, 270].map(y => ({ model: `${NS}:block/${mName}`, ...(y ? { y } : {}) }));
    }
  }
  blockstates['sickle_bush'] = { variants: sbVars };
  itemModels['sickle_bush'] = { parent: `${NS}:block/sickle_bush_young` };

  // 3. TSAMMA MELON (Citrullus amarus) — Trailing Vine + Smooth Chamfered 3D Marbled Pale-Jade Melons!
  function makeTsammaModel(stage) {
    const vineTex = `${NS}:block/tsamma_melon_vine`, melonTex = `${NS}:block/tsamma_melon_rind`, bloomTex = `${NS}:block/tsamma_melon_bloom`;
    const vineEls = [
      { from: [-4, 0.35, 1], to: [12, 0.35, 15], shade: false, faces: { up: { texture: '#vine', uv: [0, 0, 16, 16] } } },
      { from: [4, 0.45, -3], to: [19, 0.45, 11], shade: false, rotation: { origin: [10, 0.45, 4], axis: 'y', angle: 22.5 }, faces: { up: { texture: '#vine', uv: [0, 0, 16, 16] } } },
      { from: [1, 0.40, 6], to: [15, 0.40, 20], shade: false, rotation: { origin: [8, 0.40, 13], axis: 'y', angle: -22.5 }, faces: { up: { texture: '#vine', uv: [0, 0, 16, 16] } } }
    ];
    const parts = {
      vine: { render_type: 'minecraft:cutout_mipped', textures: { vine: vineTex, particle: vineTex }, elements: vineEls }
    };
    if (stage === 'flowering') {
      parts.blooms = {
        render_type: 'minecraft:cutout_mipped',
        textures: { bloom: bloomTex, particle: bloomTex },
        elements: [
          boxEl([4.5, 0.6, 5.5], [6.5, 1.8, 7.5], '#bloom', null, false),
          boxEl([11.5, 0.6, 10.5], [13.5, 1.8, 12.5], '#bloom', null, false)
        ]
      };
    }
    if (stage === 'fruiting') {
      // Two sculpted smooth chamfered 3D marbled round melons (big + medium)
      const melonEls = [];
      const addMelon = (cx, cz, r) => {
        const ri = r * 0.78;
        melonEls.push(boxEl([cx - r, r * 0.18, cz - ri], [cx + r, r * 1.80, cz + ri], '#melon'));
        melonEls.push(boxEl([cx - ri, r * 0.18, cz - r], [cx + ri, r * 1.80, cz + r], '#melon'));
        melonEls.push(boxEl([cx - ri, 0, cz - ri], [cx + ri, r * 1.96, cz + ri], '#melon'));
      };
      addMelon(10.5, 7.5, 3.6);
      addMelon(4.2, 12.0, 2.8);
      parts.melons = { render_type: 'minecraft:cutout_mipped', textures: { melon: melonTex, particle: melonTex }, elements: melonEls };
    }
    return parts;
  }
  models['block/tsamma_melon_sprout'] = {
    render_type: 'minecraft:cutout_mipped',
    textures: { vine: `${NS}:block/tsamma_melon_vine`, particle: `${NS}:block/tsamma_melon_vine` },
    elements: [{ from: [3, 0.35, 3], to: [13, 0.35, 13], shade: false, faces: { up: { texture: '#vine', uv: [0, 0, 16, 16] } } }]
  };
  const tsVars = { 'stage=sprout': { model: `${NS}:block/tsamma_melon_sprout` } };
  for (const st of ['vine', 'flowering', 'fruiting']) {
    const mName = `tsamma_melon_${st}`;
    addCompositePlant(mName, makeTsammaModel(st));
    tsVars[`stage=${st}`] = [0, 90, 180, 270].map(y => ({ model: `${NS}:block/${mName}`, ...(y ? { y } : {}) }));
  }
  blockstates['tsamma_melon'] = { variants: tsVars };

  // 4. DEVIL'S CLAW (Harpagophytum) — Low <0.35b Desert Mat + 3D Magenta-Gold Trumpet + Woody Hooked Claw Pod!
  function makeDevilsClawModel(stage) {
    const leafTex = `${NS}:block/devils_claw_leaf`, petTex = `${NS}:block/devils_claw_petal`;
    const thrTex = `${NS}:block/devils_claw_throat`, podTex = `${NS}:block/devils_claw_pod`;
    const matEls = [
      { from: [1, 0.35, 1], to: [15, 0.35, 15], shade: false, faces: { up: { texture: '#leaf', uv: [0, 0, 16, 16] } } },
      { from: [2, 0.45, 2], to: [14, 0.45, 14], shade: false, rotation: { origin: [8, 0.45, 8], axis: 'y', angle: 45 }, faces: { up: { texture: '#leaf', uv: [0, 0, 16, 16] } } }
    ];
    const parts = {
      mat: { render_type: 'minecraft:cutout_mipped', textures: { leaf: leafTex, particle: leafTex }, elements: matEls }
    };
    if (stage === 'flowering') {
      const bEls = [
        // 3D Golden throat tubes + flaring magenta petals
        boxEl([8.6, 0.5, 6.2], [10.4, 3.0, 8.0], '#throat', { origin: [9.5, 0.5, 7.1], axis: 'z', angle: -22.5 }, false),
        boxEl([8.2, 2.6, 5.4], [11.6, 4.2, 8.8], '#petal', { origin: [9.9, 3.4, 7.1], axis: 'y', angle: 22.5 }, false),
        boxEl([4.8, 0.5, 9.2], [6.4, 2.7, 10.8], '#throat', { origin: [5.6, 0.5, 10.0], axis: 'x', angle: 22.5 }, false),
        boxEl([4.2, 2.3, 8.6], [7.2, 3.8, 11.6], '#petal', { origin: [5.7, 3.0, 10.1], axis: 'y', angle: -22.5 }, false)
      ];
      parts.trumpets = { render_type: 'minecraft:cutout_mipped', textures: { petal: petTex, throat: thrTex, particle: petTex }, elements: bEls };
    }
    if (stage === 'pod') {
      const pEls = [
        boxEl([9.2, 0, 8.8], [12.0, 1.6, 11.2], '#pod'),
        boxEl([11.4, 0.6, 8.2], [14.0, 2.0, 9.2], '#pod', { origin: [11.6, 1.2, 8.7], axis: 'y', angle: 45 }),
        boxEl([11.4, 0.6, 10.8], [14.0, 2.0, 11.8], '#pod', { origin: [11.6, 1.2, 11.3], axis: 'y', angle: -45 }),
        boxEl([7.2, 0.6, 8.2], [9.8, 2.0, 9.2], '#pod', { origin: [9.6, 1.2, 8.7], axis: 'y', angle: -45 }),
        boxEl([7.2, 0.6, 10.8], [9.8, 2.0, 11.8], '#pod', { origin: [9.6, 1.2, 11.3], axis: 'y', angle: 45 })
      ];
      parts.claw_pod = { render_type: 'minecraft:cutout_mipped', textures: { pod: podTex, particle: podTex }, elements: pEls };
    }
    return parts;
  }
  models['block/devils_claw_sprout'] = {
    render_type: 'minecraft:cutout_mipped',
    textures: { leaf: `${NS}:block/devils_claw_leaf`, particle: `${NS}:block/devils_claw_leaf` },
    elements: [{ from: [4, 0.35, 4], to: [12, 0.35, 12], shade: false, faces: { up: { texture: '#leaf', uv: [0, 0, 16, 16] } } }]
  };
  const dcVars = { 'stage=sprout': { model: `${NS}:block/devils_claw_sprout` } };
  for (const st of ['leafy', 'flowering', 'pod']) {
    const mName = `devils_claw_${st}`;
    addCompositePlant(mName, makeDevilsClawModel(st));
    dcVars[`stage=${st}`] = [0, 90, 180, 270].map(y => ({ model: `${NS}:block/${mName}`, ...(y ? { y } : {}) }));
  }
  blockstates['devils_claw'] = { variants: dcVars };

  // Inventory Item Models for Tsamma & Devil's Claw items
  for (const it of ['tsamma_melon', 'tsamma_melon_slice', 'tsamma_melon_seeds', 'devils_claw_pod', 'devils_claw_seeds']) {
    itemModels[it] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/${it}` } };
  }

  // --- PLANT-MAKER-ENGINE ECOSYSTEM & PHYSICS METADATA JSONs ---
  dataFiles['black_thorn/metadata.json'] = {
    plant: 'antcolonies:black_thorn',
    scientific_name: 'Senegalia mellifera',
    biome: 'antcolonies:red_thornveld',
    physics: { family: 'woody_shrub', max_tilt_deg: 11.0, stiffness: 26.0, damping: 0.88, breeze_deg: 1.2, shed_particle: 'cream_pollen' },
    wall_hugger: { form: 3, facing_deg: 0.0, back_x_min_px: 1.5 },
    grouping: { thicket_size: [2, 5], walkable_lane_gap_blocks: 4, blooming_fraction_post_rain: 0.35 },
    collision_note: 'Non-damaging in first rollout per Vegetation.md; optional gentle movement slowdown later.',
    tags: ['#antcolonies:nectar_flowers'],
    ecosystem: { hides: ['scrub_hare', 'king_baboon_spider'], climbs: ['armored_ground_cricket', 'chameleon', 'mantis'], flower_perches: ['honey_bee', 'sun_beetle'] }
  };
  dataFiles['sickle_bush/metadata.json'] = {
    plant: 'antcolonies:sickle_bush',
    scientific_name: 'Dichrostachys cinerea',
    biome: 'antcolonies:red_thornveld',
    physics: { family: 'woody_shrub', max_tilt_deg: 14.0, stiffness: 22.0, damping: 0.85, breeze_deg: 1.8, shed_particle: 'pink_gold_pollen' },
    wall_hugger: { property: 'wall=true', facing_deg: 0.0, back_x_min_px: 1.5 },
    grouping: { sunny_fringe_count: [1, 2], avoid_carpeting: true },
    tags: ['#antcolonies:nectar_flowers'],
    ecosystem: { flower_perches: ['honey_bee', 'sun_beetle', 'deaths_head_hawk_moth'], climbs: ['picasso_shield_bug', 'chameleon'] }
  };
  dataFiles['tsamma_melon/metadata.json'] = {
    plant: 'antcolonies:tsamma_melon',
    scientific_name: 'Citrullus amarus',
    biome: 'antcolonies:red_thornveld',
    physics: { family: 'groundcover', max_tilt_deg: 4.0, stiffness: 30.0, damping: 0.90, breeze_deg: 0.4 },
    placement: { substrate: ['antcolonies:red_earth', 'antcolonies:ochre_earth'], sunny_open_only: true, sparse: true },
    items: ['antcolonies:tsamma_melon', 'antcolonies:tsamma_melon_slice', 'antcolonies:tsamma_melon_seeds'],
    ecosystem: { grazed_by: ['leopard_tortoise', 'warthog', 'scrub_hare'] }
  };
  dataFiles['devils_claw/metadata.json'] = {
    plant: 'antcolonies:devils_claw',
    scientific_name: 'Harpagophytum procumbens',
    biome: 'antcolonies:red_thornveld',
    physics: { family: 'groundcover', max_tilt_deg: 6.0, stiffness: 28.0, damping: 0.88, breeze_deg: 0.6 },
    placement: { substrate: ['antcolonies:red_earth', 'antcolonies:red_dust_earth'], sunny_open_only: true, rare: true },
    snag_mechanic: false,
    tags: ['#antcolonies:nectar_flowers'],
    items: ['antcolonies:devils_claw_pod', 'antcolonies:devils_claw_seeds']
  };

  return { models, blockstates, itemModels, specs, dataFiles };
}

// =============================================================================
// 3. EXPORT & FULL AUTOMATED MINECRAFT 1.21.1 VERIFIER
// =============================================================================
function writeFileSafe(p, content) {
  fs.mkdirSync(path.dirname(p), { recursive: true });
  fs.writeFileSync(p, content);
}

function runExport() {
  const { blockTex, itemTex } = buildAllTextures();
  const { models, blockstates, itemModels, specs, dataFiles } = buildAllAssets();

  for (const [k, rgba] of Object.entries(blockTex)) {
    writeFileSafe(path.join(ASSETS, 'textures', 'block', `${k}.png`), encodePng(16, 16, rgba));
  }
  for (const [k, rgba] of Object.entries(itemTex)) {
    writeFileSafe(path.join(ASSETS, 'textures', 'item', `${k}.png`), encodePng(16, 16, rgba));
  }
  for (const [k, obj] of Object.entries(models)) {
    writeFileSafe(path.join(ASSETS, 'models', `${k}.json`), JSON.stringify(obj, null, 2) + '\n');
  }
  for (const [k, obj] of Object.entries(blockstates)) {
    writeFileSafe(path.join(ASSETS, 'blockstates', `${k}.json`), JSON.stringify(obj, null, 2) + '\n');
  }
  for (const [k, obj] of Object.entries(itemModels)) {
    writeFileSafe(path.join(ASSETS, 'models', 'item', `${k}.json`), JSON.stringify(obj, null, 2) + '\n');
  }
  for (const [k, obj] of Object.entries(specs)) {
    writeFileSafe(path.join(ASSETS, k), JSON.stringify(obj, null, 2) + '\n');
  }
  for (const [k, obj] of Object.entries(dataFiles)) {
    writeFileSafe(path.join(DATA, k), JSON.stringify(obj, null, 2) + '\n');
  }
  console.log(`Exported: ${Object.keys(blockTex).length} block PNGs, ${Object.keys(itemTex).length} item PNGs, ${Object.keys(models).length} block models, ${Object.keys(itemModels).length} item models, ${Object.keys(blockstates).length} blockstates, ${Object.keys(specs).length} specs, ${Object.keys(dataFiles).length} data JSONs.`);
}

function runVerify() {
  const { blockTex, itemTex } = buildAllTextures();
  const { models, blockstates, itemModels, specs, dataFiles } = buildAllAssets();
  const errors = [];
  const LEGAL_ANGLES = new Set([-45, -22.5, 0, 22.5, 45]);
  let elemCount = 0;

  // 1. Verify PNGs on disk
  for (const k of Object.keys(blockTex)) {
    const p = path.join(ASSETS, 'textures', 'block', `${k}.png`);
    if (!fs.existsSync(p)) { errors.push(`Missing block PNG: ${k}`); continue; }
    const d = decodePng(fs.readFileSync(p));
    if (d.w !== 16 || d.h !== 16) errors.push(`Bad block PNG size ${k}: ${d.w}x${d.h}`);
  }
  for (const k of Object.keys(itemTex)) {
    const p = path.join(ASSETS, 'textures', 'item', `${k}.png`);
    if (!fs.existsSync(p)) { errors.push(`Missing item PNG: ${k}`); continue; }
    const d = decodePng(fs.readFileSync(p));
    if (d.w !== 16 || d.h !== 16) errors.push(`Bad item PNG size ${k}: ${d.w}x${d.h}`);
  }

  // 2. Verify Models, Element Bounds [-16,32], Rotations, UVs [0,16] & Texture Refs
  function checkTexRef(ref, src) {
    if (!ref || ref.startsWith('#') || ref.startsWith('minecraft:')) return;
    if (!ref.startsWith(`${NS}:`)) { errors.push(`Unexpected namespace in ${src}: ${ref}`); return; }
    const rel = ref.slice(NS.length + 1);
    const p = path.join(ASSETS, 'textures', `${rel}.png`);
    if (!fs.existsSync(p)) errors.push(`Missing texture ref in ${src}: ${ref}`);
  }
  for (const k of Object.keys(models)) {
    const p = path.join(ASSETS, 'models', `${k}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing block model: ${k}`); continue; }
    const m = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (m.textures) for (const t of Object.values(m.textures)) checkTexRef(t, k);
    if (m.children) {
      for (const ch of Object.values(m.children)) {
        if (ch.parent && ch.parent.startsWith(`${NS}:`)) {
          const cp = path.join(ASSETS, 'models', `${ch.parent.slice(NS.length + 1)}.json`);
          if (!fs.existsSync(cp)) errors.push(`Missing composite child in ${k}: ${ch.parent}`);
        }
      }
    }
    if (m.elements) {
      for (let i = 0; i < m.elements.length; i++) {
        elemCount++;
        const e = m.elements[i];
        for (const c of [...e.from, ...e.to]) {
          if (c < -16 || c > 32) errors.push(`Element out of [-16,32] in ${k}[${i}]: ${c}`);
        }
        if (e.rotation && !LEGAL_ANGLES.has(e.rotation.angle)) {
          errors.push(`Illegal rotation angle in ${k}[${i}]: ${e.rotation.angle}`);
        }
        if (e.faces) for (const f of Object.values(e.faces)) {
          if (f.uv) for (const u of f.uv) if (u < 0 || u > 16) errors.push(`UV out of [0,16] in ${k}[${i}]: ${u}`);
        }
      }
    }
  }

  // 3. Verify Blockstates & Item Models
  for (const k of Object.keys(blockstates)) {
    const p = path.join(ASSETS, 'blockstates', `${k}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing blockstate: ${k}`); continue; }
    const bs = JSON.parse(fs.readFileSync(p, 'utf8'));
    for (const v of Object.values(bs.variants || {})) {
      const list = Array.isArray(v) ? v : [v];
      for (const entry of list) {
        if (!entry.model.startsWith(`${NS}:`)) continue;
        const mp = path.join(ASSETS, 'models', `${entry.model.slice(NS.length + 1)}.json`);
        if (!fs.existsSync(mp)) errors.push(`Missing blockstate model in ${k}: ${entry.model}`);
      }
    }
  }
  for (const k of Object.keys(itemModels)) {
    const p = path.join(ASSETS, 'models', 'item', `${k}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing item model: ${k}`); continue; }
    const im = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (im.textures) for (const t of Object.values(im.textures)) checkTexRef(t, `item/${k}`);
    if (im.parent && im.parent.startsWith(`${NS}:`)) {
      const pp = path.join(ASSETS, 'models', `${im.parent.slice(NS.length + 1)}.json`);
      if (!fs.existsSync(pp)) errors.push(`Missing item parent in ${k}: ${im.parent}`);
    }
  }
  for (const k of Object.keys(specs)) {
    const p = path.join(ASSETS, k);
    if (!fs.existsSync(p)) errors.push(`Missing spec: ${k}`);
    else JSON.parse(fs.readFileSync(p, 'utf8'));
  }
  for (const k of Object.keys(dataFiles)) {
    const p = path.join(DATA, k);
    if (!fs.existsSync(p)) errors.push(`Missing data file: ${k}`);
    else JSON.parse(fs.readFileSync(p, 'utf8'));
  }

  if (errors.length) {
    console.error(`VERIFY FAIL (${errors.length} errors):\n` + errors.join('\n'));
    process.exit(1);
  }
  console.log(`VERIFY PASS: 0 errors (${Object.keys(blockTex).length} block PNGs, ${Object.keys(itemTex).length} item PNGs, ${Object.keys(models).length} block models [${elemCount} legal elements], ${Object.keys(itemModels).length} item models, ${Object.keys(blockstates).length} blockstates, ${Object.keys(specs).length} specs, ${Object.keys(dataFiles).length} data JSONs)`);
}

const cmd = process.argv[2] || 'verify';
if (cmd === 'game') { runExport(); runVerify(); }
else if (cmd === 'verify') { runVerify(); }
else { console.error('Usage: node tools/red_thornveld_export.js [game|verify]'); process.exit(1); }
