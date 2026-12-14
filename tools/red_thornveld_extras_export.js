#!/usr/bin/env node
/**
 * Red-Earth Thornveld Extras — Pass 1 (Plants & Storytelling Props)
 * Deterministic Minecraft 1.21.1 Asset Exporter & Verifier
 *
 * Approved by user 2026-12-14 across interactive 3D studio passes
 * (red_thornveld_flame_lily_v2_studio.html + red_thornveld_pass1_final_studio.html):
 *   1. African Flame Lily V2 (antcolonies:flame_lily — Gloriosa superba)
 *      - True 3D 2-segment ruffled reflexed crimson-gold flame petals, 6 chandelier stamens w/ anthers,
 *        gooseneck pedicels, sculpted 3D tendril-curled lance leaves, sprout/young/leafy/buds/bloom/pods,
 *        3 forms (climber, clump, flush wall-hugger), + flame_lily_tuber item.
 *   2. African Matchstick Mistletoe V2 (antcolonies:matchstick_mistletoe — Tapinanthus)
 *      - True 3D radiating woody shoots + 32x32 glossy emerald oval leaves, glowing 5-tube vermilion-gold
 *        matchstick umbels, glossy ruby berries, underside-hanging & trunk-side mount forms.
 *   3. Natal Rose-Plume Grass (antcolonies:rose_plume_grass & tall_rose_plume_grass — Melinis repens)
 *      - Row-Free 4-Plane Star (+-45, +-22.5), 3 short variants + 2 tall 2-block variants x 3 seasons
 *        (fresh wine-rose, drying dusty-pink, bleached silver-blush).
 *   4. Kalahari Desert Truffle (antcolonies:kalahari_truffle_blister — Kalaharituber pfeilii / N'abba)
 *      - 3 natural stages (blister, peeking, exposed chamfered truffle lump w/ opaque dimpled skin)
 *        + 3 recipe-ready 16x16 food items (kalahari_truffle, roasted_kalahari_truffle, sliced_kalahari_truffle).
 *   5. Tsavo Red-Clay Rubbed Mopane Bark (antcolonies:mopane_log_rubbed)
 *      - Seamless 2-block clay-rubbed lower trunk (part=bottom polished terracotta + part=top organic fade
 *        into untouched mopane_bark — zero horizontal seam!).
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/red_thornveld_extras_export.js game
 *   node tools/red_thornveld_extras_export.js verify
 */
'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');
const DATA = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'data', 'antcolonies');
const NS = 'antcolonies';
const LEGAL_ANGLES = new Set([-45, -22.5, 0, 22.5, 45]);

// =============================================================================
// APPROVED OPTION A · WARM KALAHARI JEWEL PALETTE
// =============================================================================
const P = {
  red: '#A04E31', ochre: '#A5713B', dust: '#B8613E',
  mBark: '#60544B', mHi: '#75675C', mLow: '#493F37', mWarm: '#6A5A4E',
  flStem: '#3F6F2E', flStemHi: '#5A913E',
  flLeafD: '#234C22', flLeafM: '#376E2F', flLeafH: '#559441', flTend: '#7BB54E',
  flGold: '#FCE044', flEdge: '#FFE96B', flOrg: '#F05B1F', flCrm: '#C91426', flTip: '#9A0C1B',
  flAnt: '#B85A18', flFil: '#A2C944', flOvr: '#5B9134', flPod: '#6E7F3E', flSeed: '#E62A1E',
  msLeafD: '#1D4725', msLeafM: '#2D6734', msLeafH: '#478B4A', msKnot: '#574531',
  msTube: '#EE4D1E', msCollar: '#FFD43B', msHead: '#691412', msBerry: '#E03438',
  rpBlade: ['#5F7047', '#7A8C5A'],
  rpFresh: ['#A84461', '#D16E8A', '#F0B6C6'],
  rpDrying: ['#B86B78', '#D699A2', '#EDD1D5'],
  rpBleach: ['#BFA39D', '#D9C2BA', '#F0E4DD'],
  trRaw: ['#997E56', '#BFA377', '#D9C39C'],
  trRst: ['#5E341C', '#8F562E', '#C98E4E'],
  trSlc: ['#BFA377', '#E5D5B5', '#F7EEDB']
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
// ZERO-DEPENDENCY PNG ENCODER / DECODER & PIXEL HELPERS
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
function inspectPng(buf) {
  if (buf.subarray(0, 8).toString('hex') !== '89504e470d0a1a0a') throw new Error('Invalid PNG header');
  const w = buf.readUInt32BE(16), h = buf.readUInt32BE(20);
  return { w, h };
}

function hash2(x, z, seed = 1337) {
  let h = Math.imul(x | 0, 374761393) ^ Math.imul(z | 0, 668265263) ^ Math.imul(seed | 0, 1442695041);
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967295;
}
function hexRgb(hex) { const v = parseInt(hex.slice(1), 16); return [(v >> 16) & 255, (v >> 8) & 255, v & 255]; }
function clamp255(n) { return n < 0 ? 0 : (n > 255 ? 255 : n | 0); }
function mixRgb(a, b, t) { const k = Math.max(0, Math.min(1, t)); return [clamp255(a[0]+(b[0]-a[0])*k), clamp255(a[1]+(b[1]-a[1])*k), clamp255(a[2]+(b[2]-a[2])*k)]; }
function mulRgb(c, m) { return [clamp255(c[0]*m), clamp255(c[1]*m), clamp255(c[2]*m)]; }

function makeTex(w, h, fn, bleed = false) {
  const buf = Buffer.alloc(w * h * 4);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const c = fn(x, y), o = (y * w + x) * 4;
    buf[o]=clamp255(c[0]); buf[o+1]=clamp255(c[1]); buf[o+2]=clamp255(c[2]); buf[o+3]=clamp255(c[3] ?? 255);
  }
  if (bleed) {
    for (let p = 0; p < 4; p++) {
      const sn = Buffer.from(buf);
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
        const o = (y * w + x) * 4; if (sn[o+3] > 0) continue;
        let sr = 0, sg = 0, sb = 0, cnt = 0;
        for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) {
          if (!dx && !dy) continue;
          const nx = x + dx, ny = y + dy;
          if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;
          const no = (ny * w + nx) * 4;
          if (sn[no+3] > 0 || (p > 0 && (sn[no] || sn[no+1] || sn[no+2]))) { sr += sn[no]; sg += sn[no+1]; sb += sn[no+2]; cnt++; }
        }
        if (cnt > 0) { buf[o]=Math.round(sr/cnt); buf[o+1]=Math.round(sg/cnt); buf[o+2]=Math.round(sb/cnt); buf[o+3]=0; }
      }
    }
  }
  return { w, h, buf };
}

// =============================================================================
// 1. ALL APPROVED TEXTURES (32x32 Botanical Cutouts + 16x16 Blocks & Items)
// =============================================================================
const RP_ARTS = [
  [
    '....2..12...2...','...212.121.212..','...101.010.101..','..210...0...01..',
    '..101..b.21..b..','...0..b.121.b...','...b..b..0..b...','....b.b..b.b....',
    '....b.b.bb.b..2.','..b..bb.b.b..12.','...b.b0bbb0.b0..','....b0bb0bb0b...',
    '....0b0b0b0b....','.....00b0b0.....','.....000b0......','......000.......'
  ],
  [
    '..2....21.......','.212..2121..2...','.101..1010.212..','..01...0b..101..',
    '...b..b.b...0...','..b..b..b..b.21.','...b.b..b.b.120.','....bb.bb.b..0..',
    '...b0b.bb0b.b...','....b0bbbb0b....','...b00b0b00b....','....00b0b00.....',
    '.....00b00......','.....00000......','......000.......','......000.......'
  ],
  [
    '......22...2....','.....2121.212...','..2..1010.101...','.212..0b...01...',
    '.101..b..2..b...','..0..b..212.b...','...b.b..101.b...','...b.bb..0..b...',
    '..b.bb0b.b.b....','...b0bb0b.b.....','....0b0b0bb.....','....00b0b0......',
    '.....00b00......','.....0000.......','......000.......','......000.......'
  ]
];
const RP_TBOT_ART = [
  '...b...b..b...b.','...b..b...b..b..','....b.b..b..b...','..b.b.b..b.b....',
  '..b..bb..b.b..b.','...b.bb.bb.b.b..','...b0bb0bb0b.b..','....0bb0bb0bb...',
  '....0b0b0b0b0...','.....0b0b0b0....','....b00b0b00b...','....000b0b000...',
  '.....00b0b00....','.....000b000....','......00000.....','......00000.....'
];
const RP_TTOP_ARTS = [
  [
    '.....22...22....','....2122.2212...','..2.1101.1011.2.','.212.01..10.212.',
    '.101..b..b..101.','..0..21..12..0..','..b..10..01..b..','...b..b..b..b...',
    '...b..b..b..b...','..21b.b..b.b12..','.210b.b..b.b012.','.10..b.bb.b..01.',
    '.....b.bb.b.....','....b..bb..b....','....b..bb..b....','...b...bb...b...'
  ],
  [
    '...22.....22....','..2122...2212...','.21101.2.10112..','.1010.212.0101..',
    '..0b..101..b0...','...b...0...b..2.','..21b..b..b..21.','.210b..b..b..10.','.10..b.bb.b..b..',
    '.....b.bb.b.b...','....b.bbbb.b....','....b..bb..b....','...b...bb...b...','...b...bb...b...','...b..b..b..b...','..b...b..b...b..'
  ]
];
const TRUFFLE_WHOLE_ART = [
  '................','................','.....2222.......','...22111222.....',
  '..2111111122....','..21101111122...','.211001101112...','.2111111011122..',
  '.2101111110112..','.2211101111112..','..211100111122..','..22111111122...',
  '...222111122....','.....222222.....','................','................'
];
const TRUFFLE_SLICED_ART = [
  '................','....0000........','..00222200......','.0221221220.....',
  '.0212222120.....','.022211222000...','..022222202220..','...000000212220.',
  '......022221220.','.....0212222220.','.....0222122120.','......02222220..',
  '.......000000...','................','................','................'
];
const FL_TUBER_ART = [
  '................','................','........g.......','.......gg.......',
  '......gg........','....1122........','...122221.......','..122112211.....',
  '..121..12221....','..11....12221...','.........1221...','..........11....',
  '................','................','................','................'
];

function buildAllTextures() {
  const blockTex = {};
  const itemTex = {};

  const redRgb = hexRgb(P.red);
  const mBark = hexRgb(P.mBark), mHi = hexRgb(P.mHi), mLow = hexRgb(P.mLow), mWarm = hexRgb(P.mWarm);

  // --- 1. FLAME LILY V2 (32x32 Botanical Cutouts + 16x16 Parts + Tuber Icon) ---
  const stC = hexRgb(P.flStem), stHi = hexRgb(P.flStemHi);
  const lD = hexRgb(P.flLeafD), lM = hexRgb(P.flLeafM), lH = hexRgb(P.flLeafH), tnd = hexRgb(P.flTend);
  const gld = hexRgb(P.flGold), gEd = hexRgb(P.flEdge), org = hexRgb(P.flOrg), crm = hexRgb(P.flCrm), tipD = hexRgb(P.flTip);
  const ant = hexRgb(P.flAnt), fil = hexRgb(P.flFil), ovr = hexRgb(P.flOvr), pSh = hexRgb(P.flPod), pSd = hexRgb(P.flSeed);

  blockTex['flame_lily/petal_lower'] = makeTex(32, 32, (x, y) => {
    const t = 1.0 - y / 31.0, u = (x - 15.5) / 15.5;
    const halfW = 0.24 + 0.50 * Math.pow(t, 0.72) + Math.sin(t * 14.0) * 0.11;
    if (Math.abs(u) > halfW) return [0,0,0,0];
    const ed = (halfW - Math.abs(u)) / halfW, keel = Math.exp(-u*u*36.0);
    let col = mixRgb(gld, org, Math.pow(Math.max(0, t-0.18)/0.82, 1.15));
    if (ed < 0.28) col = mixRgb(col, gEd, (1.0 - ed/0.28) * 0.88);
    if (t < 0.20) col = mixRgb(fil, gld, t/0.20);
    col = mixRgb(col, gEd, keel * 0.30);
    return [...mulRgb(col, 0.93 + Math.sin(t*14.0 + u*2.5)*0.09), 255];
  }, true);

  blockTex['flame_lily/petal_upper'] = makeTex(32, 32, (x, y) => {
    const t = 1.0 - y / 31.0, sBend = Math.sin(t * 5.2) * 0.08 * t, u = (x - 15.5) / 15.5 - sBend;
    const halfW = Math.max(0.05, 0.72 * Math.pow(Math.max(0, 1.0-t), 0.78) + Math.sin(t*18.0)*0.14*(1.0-t*0.45));
    if (Math.abs(u) > halfW) return [0,0,0,0];
    const ed = (halfW - Math.abs(u)) / halfW, keel = Math.exp(-u*u*42.0);
    let col = t < 0.32 ? mixRgb(org, crm, t/0.32) : mixRgb(crm, tipD, Math.min(1, (t-0.32)/0.68));
    const rg = Math.max(0, 1.0 - t*1.15);
    if (ed < 0.26) col = mixRgb(col, mixRgb(org, gEd, rg), (1.0 - ed/0.26)*(0.45 + 0.50*rg));
    col = mixRgb(col, mixRgb(org, gEd, 0.5), keel * 0.24 * (1.0 - t*0.6));
    return [...mulRgb(col, 0.94 + Math.sin(u*26.0)*0.05 + Math.sin(t*18.0)*0.07), 255];
  }, true);

  blockTex['flame_lily/leaf_base'] = makeTex(32, 32, (x, y) => {
    const t = 1.0 - y / 31.0, u = (x - 15.5) / 15.5;
    const halfW = 0.22 + 0.56 * Math.sin(Math.min(1, t*1.15) * Math.PI * 0.55);
    if (Math.abs(u) > halfW) return [0,0,0,0];
    let col = mixRgb(lD, lM, 0.35 + (1.0 - Math.abs(u)/halfW)*0.55 + t*0.15);
    col = mixRgb(col, lH, Math.exp(-u*u*70.0) * 0.65);
    return [...mulRgb(col, 0.96 + Math.sin(t*12.0 - Math.abs(u)*6.0)*0.06), 255];
  }, true);

  blockTex['flame_lily/leaf_tip'] = makeTex(32, 32, (x, y) => {
    const t = 1.0 - y / 31.0, u = (x - 15.5) / 15.5;
    if (t > 0.72) {
      const ct = (t - 0.72)/0.28, cx = Math.sin(ct*Math.PI*2.1)*0.24;
      return Math.abs(u - cx) < 0.095 ? [...mixRgb(lH, tnd, ct*0.85), 255] : [0,0,0,0];
    }
    const bt = t/0.72, halfW = Math.max(0.08, 0.72 * Math.pow(1.0-bt, 0.85));
    if (Math.abs(u) > halfW) return [0,0,0,0];
    let col = mixRgb(lM, lH, bt*0.55 + (1.0 - Math.abs(u)/halfW)*0.30);
    col = mixRgb(col, tnd, Math.exp(-u*u*65.0)*0.55);
    return [...col, 255];
  }, true);

  blockTex['flame_lily/bud'] = makeTex(32, 32, (x, y) => {
    const t = y / 31.0, c = t < 0.38 ? mixRgb(ovr, gld, t/0.38) : mixRgb(gld, crm, (t-0.38)/0.62);
    return [...mulRgb(c, x % 5 === 0 ? 0.82 : 1.04), 255];
  });
  blockTex['flame_lily/stem'] = makeTex(16, 16, (x, y) => [...mulRgb(x%3===0?stHi:stC, 0.92 + hash2(x,y,101)*0.16), 255]);
  blockTex['flame_lily/ovary'] = makeTex(16, 16, (x, y) => [...mulRgb(x%4===0?lH:ovr, 0.92 + hash2(x,y,103)*0.14), 255]);
  blockTex['flame_lily/filament'] = makeTex(16, 16, (x, y) => [...mixRgb(fil, gld, y/15.0*0.55), 255]);
  blockTex['flame_lily/anther'] = makeTex(16, 16, (x, y) => [...mulRgb((x===7||x===8)?mulRgb(ant,0.65):mixRgb(ant,gld,y<5?0.45:0.15), 0.92 + hash2(x,y,107)*0.16), 255]);
  blockTex['flame_lily/pod'] = makeTex(16, 16, (x, y) => {
    const slit = x>=5&&x<=10&&y>=3&&y<=12, seed = slit && ((x+y)%2===0 || x===7 || x===8);
    let c = seed ? pSd : (slit ? [115,76,38] : pSh);
    return [...mulRgb(c, 0.92 + hash2(x,y,111)*0.14), 255];
  });
  blockTex['flame_lily/particle'] = makeTex(16, 16, (x, y) => [...mulRgb((x+y)%3===0?gld:crm, 0.92 + hash2(x,y,113)*0.16), 255]);

  itemTex['flame_lily_tuber'] = makeTex(16, 16, (x, y) => {
    const ch = FL_TUBER_ART[y][x]; if (ch==='.') return [0,0,0,0];
    if (ch==='g') return [...tnd, 255];
    return ch==='2' ? [208,176,126,255] : [164,126,82,255];
  }, true);

  // --- 2. MATCHSTICK MISTLETOE V2 ---
  const msD = hexRgb(P.msLeafD), msM = hexRgb(P.msLeafM), msH = hexRgb(P.msLeafH), msK = hexRgb(P.msKnot);
  const msT = hexRgb(P.msTube), msCo = hexRgb(P.msCollar), msHe = hexRgb(P.msHead), msBe = hexRgb(P.msBerry);

  blockTex['matchstick_mistletoe/leaf_oval'] = makeTex(32, 32, (x, y) => {
    const t = 1.0 - y / 31.0, u = (x - 15.5) / 15.5;
    if (t < 0.16 && Math.abs(u) < 0.10) return [...msK, 255];
    const lt = (t - 0.10) / 0.88;
    if (lt < 0 || lt > 1) return [0,0,0,0];
    const halfW = 0.68 * Math.sin(Math.pow(lt, 0.82) * Math.PI);
    if (Math.abs(u) > halfW) return [0,0,0,0];
    const mid = Math.exp(-u*u*55.0);
    const gloss = Math.exp(-Math.pow(u + 0.22, 2)*20.0 - Math.pow(lt - 0.55, 2)*10.0);
    let col = mixRgb(msD, msM, 0.35 + (1.0 - Math.abs(u)/halfW)*0.55);
    col = mixRgb(col, msH, mid * 0.50 + gloss * 0.55);
    if (Math.abs(u) > halfW * 0.86) col = mulRgb(col, 0.78);
    return [...col, 255];
  }, true);
  blockTex['matchstick_mistletoe/knot'] = makeTex(16, 16, (x, y) => [...mulRgb(msK, 0.84 + hash2(x,y,201)*0.30), 255]);
  blockTex['matchstick_mistletoe/shoot'] = makeTex(16, 16, (x, y) => [...mulRgb(mixRgb(msK, msD, 0.38), 0.88 + hash2(x,y,203)*0.22), 255]);
  blockTex['matchstick_mistletoe/tube'] = makeTex(16, 16, (x, y) => {
    const c = y < 3 ? msHe : (y < 6 ? msCo : mixRgb(msT, msCo, y > 12 ? 0.25 : 0.0));
    return [...mulRgb(c, 0.94 + hash2(x,y,205)*0.12), 255];
  });
  blockTex['matchstick_mistletoe/berry'] = makeTex(16, 16, (x, y) => {
    const spec = (x>=4&&x<=6&&y>=3&&y<=5);
    return [...(spec ? [255,220,215] : (y > 11 ? mulRgb(msBe, 0.78) : msBe)), 255];
  });
  blockTex['matchstick_mistletoe/particle'] = makeTex(16, 16, (x, y) => [...mulRgb((x+y)%3===0?msT:msM, 0.92 + hash2(x,y,209)*0.15), 255]);

  // --- 3. NATAL ROSE-PLUME GRASS (3 Short + 2 Tall × 3 Seasons) ---
  const rpB = P.rpBlade.map(hexRgb);
  const seasonPals = { fresh: P.rpFresh.map(hexRgb), drying: P.rpDrying.map(hexRgb), bleached: P.rpBleach.map(hexRgb) };
  for (const [st, pal] of Object.entries(seasonPals)) {
    const paintCard = (art, isBot = false) => makeTex(16, 16, (x, y) => {
      const ch = art[y][x]; if (ch === '.') return [0,0,0,0];
      if (ch === 'b') return [...mixRgb(rpB[1], pal[0], (!isBot && y < 8) ? 0.22 : 0.0), 255];
      if (ch === '0' && (isBot || y >= 10)) return [...rpB[0], 255];
      return [...pal[Math.min(2, +ch)], 255];
    }, true);
    for (let v = 0; v < 3; v++) blockTex[`rose_plume_grass_short_${st}_${v}`] = paintCard(RP_ARTS[v]);
    blockTex[`rose_plume_grass_tall_lower_${st}`] = paintCard(RP_TBOT_ART, true);
    for (let v = 0; v < 2; v++) blockTex[`rose_plume_grass_tall_upper_${st}_${v}`] = paintCard(RP_TTOP_ARTS[v]);
  }

  // --- 4. KALAHARI DESERT TRUFFLES (Opaque 3D Skin + Blister + 3 Food Items) ---
  const trRaw = P.trRaw.map(hexRgb), trRst = P.trRst.map(hexRgb), trSlc = P.trSlc.map(hexRgb);
  blockTex['kalahari_truffle_blister'] = makeTex(16, 16, (x, y) => {
    const dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy), a = Math.atan2(dy, dx);
    if (d < 6.5 && (Math.abs(Math.sin(a * 2.5 + 0.4)) < 0.16 || d < 1.2)) return [62, 25, 14, 255];
    return [...mulRgb(redRgb, 1.04 - d * 0.02 + (LUM_SOIL[y*16+x] - 1) * 0.32), 255];
  });
  blockTex['kalahari_truffle_skin'] = makeTex(16, 16, (x, y) => {
    const n = hash2(x, y, 337);
    const dimple = hash2(x >> 1, y >> 1, 339) < 0.22;
    let c = dimple ? trRaw[0] : (n > 0.65 ? trRaw[2] : trRaw[1]);
    if (y > 10) c = mixRgb(c, redRgb, ((y - 10) / 6.0) * 0.34);
    return [...mulRgb(c, 0.93 + (LUM_SOIL[y*16+x] - 1.0) * 0.28), 255];
  });
  itemTex['kalahari_truffle'] = makeTex(16, 16, (x, y) => {
    const ch = TRUFFLE_WHOLE_ART[y][x]; if (ch === '.') return [0,0,0,0];
    let c = trRaw[+ch];
    if (y > 10 && hash2(x, y, 341) > 0.65) c = mixRgb(c, redRgb, 0.35);
    return [...c, 255];
  }, true);
  itemTex['roasted_kalahari_truffle'] = makeTex(16, 16, (x, y) => {
    const ch = TRUFFLE_WHOLE_ART[y][x]; if (ch === '.') return [0,0,0,0];
    let c = trRst[+ch];
    if (ch === '2' && (x + y) % 3 === 0) c = mixRgb(c, [246, 208, 128], 0.52);
    return [...c, 255];
  }, true);
  itemTex['sliced_kalahari_truffle'] = makeTex(16, 16, (x, y) => {
    const ch = TRUFFLE_SLICED_ART[y][x]; if (ch === '.') return [0,0,0,0];
    return [...trSlc[+ch], 255];
  }, true);

  // --- 5. SEAMLESS 2-BLOCK TSAVO CLAY-RUBBED MOPANE BARK ---
  const paintMopaneBark = (x, y) => {
    const gr = (x + Math.round(Math.sin(y * 0.4) * 0.6) + 16) % 4;
    const base = gr === 0 ? mLow : (gr === 1 ? mHi : (hash2(x, y, 211) > 0.65 ? mWarm : mBark));
    return mulRgb(base, 0.94 + hash2(x, y, 215) * 0.12);
  };
  blockTex['mopane_rubbed_bottom'] = makeTex(16, 16, (x, y) => {
    const bark = paintMopaneBark(x, y);
    const gr = (x + Math.round(Math.sin(y * 0.4) * 0.6) + 16) % 4;
    const clay = gr === 0 ? [128, 52, 30] : [182, 86, 52];
    const smoothPolish = 0.72 + (y / 15.0) * 0.22 + (hash2(x, y >> 1, 411) - 0.5) * 0.14;
    return [...mulRgb(mixRgb(bark, clay, smoothPolish), 0.95 + hash2(x, y, 413) * 0.10), 255];
  });
  blockTex['mopane_rubbed_top'] = makeTex(16, 16, (x, y) => {
    const bark = paintMopaneBark(x, y);
    const gr = (x + Math.round(Math.sin(y * 0.4) * 0.6) + 16) % 4;
    const clay = gr === 0 ? [128, 52, 30] : [182, 86, 52];
    const waveEdge = 5.0 + Math.sin(x * 0.75) * 2.2 + (hash2(x, 7, 419) - 0.5) * 2.5;
    const t = Math.max(0, Math.min(1, (y - waveEdge) / (15.5 - waveEdge)));
    return [...mixRgb(bark, clay, Math.pow(t, 0.85) * 0.76), 255];
  });

  // --- PASS 2: LIVING AMBIENCE 16x16 PARTICLE SPRITES (9 PNGs) ---
  const particleTex = {};
  const BUTTERFLY_A = [
    '................','................','....23....32....','...1232..2321...',
    '..12321..12321..','..12210..01221..','..01210tt01210..','...0110tt0110...',
    '....010tt010....','.....00tt00.....','.......tt.......','.......t........',
    '................','................','................','................'
  ];
  const BUTTERFLY_B = [
    '................','.....23.........','....1232....23..','...12321...1232.',
    '...12210..12321.','....0110.12210..','.....010t0110...','......0tt010....',
    '.......tt00.....','......t.t.......','.....t..........','................',
    '................','................','................','................'
  ];
  const copPal = ['#7A3318','#A34922','#C46233','#DE7E4B'].map(hexRgb);
  const rusPal = ['#692613','#8F381B','#B34B26','#CE6539'].map(hexRgb);
  const ochPal = ['#865C1E','#AD7C2B','#CE9C3E','#E6BA58'].map(hexRgb);
  const oliPal = ['#425722','#58722E','#718D3C','#8BA84F'].map(hexRgb);
  const paintButterfly = (art, pal) => makeTex(16, 16, (x, y) => {
    const ch = art[y][x]; if (ch === '.') return [0,0,0,0];
    if (ch === 't') return [92, 68, 48, 255];
    return [...pal[+ch], 255];
  }, true);

  particleTex['mopane_leaf_copper_0'] = paintButterfly(BUTTERFLY_A, copPal);
  particleTex['mopane_leaf_copper_1'] = paintButterfly(BUTTERFLY_B, rusPal);
  particleTex['mopane_leaf_ochre_0']  = paintButterfly(BUTTERFLY_A, ochPal);
  particleTex['mopane_leaf_ochre_1']  = paintButterfly(BUTTERFLY_B, ochPal);
  particleTex['mopane_leaf_olive_0']  = paintButterfly(BUTTERFLY_B, oliPal);

  particleTex['mopane_sun_mote_0'] = makeTex(16, 16, (x, y) => {
    const d = Math.hypot(x - 7.5, y - 7.5);
    if (d > 5.2) return [0,0,0,0];
    const a = Math.max(0, 1.0 - d / 5.2);
    return [255, 232, 168, Math.round(a * a * 235)];
  });
  particleTex['mopane_sun_mote_1'] = makeTex(16, 16, (x, y) => {
    const d = Math.hypot(x - 7.5, y - 7.5);
    if (d > 4.2) return [0,0,0,0];
    const a = Math.max(0, 1.0 - d / 4.2);
    return [242, 186, 134, Math.round(a * a * 220)];
  });
  const paintSteam = (seed) => makeTex(16, 16, (x, y) => {
    const cx = 7.5 + Math.sin(y * 0.45 + seed) * 2.2;
    const d = Math.hypot((x - cx) / 5.2, (y - 7.5) / 6.8);
    if (d > 1.0) return [0,0,0,0];
    const n = 0.72 + hash2(x >> 1, y >> 1, seed) * 0.35;
    return [246, 232, 214, Math.round(Math.pow(1.0 - d, 1.45) * 145 * n)];
  });
  particleTex['red_earth_steam_0'] = paintSteam(811);
  particleTex['red_earth_steam_1'] = paintSteam(823);

  return { blockTex, itemTex, particleTex };
}

// =============================================================================
// 2. MINECRAFT 1.21.1 LEGAL COMPOSITE GEOMETRY BUILDER
//    Every element strictly in [-16, 32], single-axis rotation in {-45,-22.5,0,22.5,45},
//    6-degree quantized NeoForge composite Y-transform buckets!
// =============================================================================
const r3 = n => Math.round(n * 1000) / 1000;
function snap6(deg) {
  let d = ((Math.round(deg / 6) * 6) % 360 + 360) % 360;
  return d === 360 ? 0 : d;
}
function invYawXZ(wx, wz, yawDeg) {
  const r = yawDeg * Math.PI / 180, c = Math.cos(r), s = Math.sin(r);
  const dx = wx - 8, dz = wz - 8;
  return [8 + dx * c - dz * s, 8 + dx * s + dz * c];
}
function boxEl(from, to, texRef, rot = null, shade = true) {
  const f = from.map(r3), t = to.map(r3);
  const faces = {};
  for (const k of ['north','south','east','west','up','down']) faces[k] = { texture: texRef, uv: [0, 0, 16, 16] };
  const el = { from: f, to: t, faces };
  if (!shade) el.shade = false;
  if (rot) el.rotation = { origin: rot.origin.map(r3), axis: rot.axis, angle: rot.angle };
  return el;
}
// Vertical double-sided card in XY plane at z=cz (bottom y0 -> top y1, width x0..x1)
function vCardEl(x0, y0, x1, y1, cz, texRef, rot = null) {
  const el = {
    from: [r3(x0), r3(y0), r3(cz)],
    to:   [r3(x1), r3(y1), r3(cz)],
    shade: false,
    faces: {
      north: { texture: texRef, uv: [0, 0, 16, 16] },
      south: { texture: texRef, uv: [0, 0, 16, 16] }
    }
  };
  if (rot) el.rotation = { origin: rot.origin.map(r3), axis: rot.axis, angle: rot.angle };
  return el;
}
// Horizontal double-sided card in XZ plane at y=cy (extends along +Z from z0 -> z1, width x0..x1; v=16 at z0, v=0 at z1!)
function hCardEl(x0, z0, x1, z1, cy, texRef, rot = null) {
  const el = {
    from: [r3(x0), r3(cy), r3(z0)],
    to:   [r3(x1), r3(cy), r3(z1)],
    shade: false,
    faces: {
      up:   { texture: texRef, uv: [0, 16, 16, 0] },
      down: { texture: texRef, uv: [0, 0, 16, 16] }
    }
  };
  if (rot) el.rotation = { origin: rot.origin.map(r3), axis: rot.axis, angle: rot.angle };
  return el;
}

class CompositeBuilder {
  constructor(textures, particle) {
    this.textures = { ...textures, particle };
    this.buckets = new Map();
  }
  add(yawDeg, el) {
    const b = snap6(yawDeg);
    if (!this.buckets.has(b)) this.buckets.set(b, []);
    this.buckets.get(b).push(el);
  }
  addWorldBox(wx, wy, wz, sx, sy, sz, texRef, yawDeg = 0, localRot = null, shade = true) {
    const b = snap6(yawDeg);
    const [lx, lz] = invYawXZ(wx, wz, b);
    const from = [lx - sx * 0.5, wy, lz - sz * 0.5];
    const to   = [lx + sx * 0.5, wy + sy, lz + sz * 0.5];
    const rot = localRot ? { origin: [lx + (localRot.ox || 0), wy + (localRot.oy || 0), lz + (localRot.oz || 0)], axis: localRot.axis, angle: localRot.angle } : null;
    this.add(b, boxEl(from, to, texRef, rot, shade));
  }
  addWorldVCard(wx, wy, wz, w, h, texRef, yawDeg = 0, tiltX = 0) {
    const b = snap6(yawDeg);
    const [lx, lz] = invYawXZ(wx, wz, b);
    const rot = tiltX ? { origin: [lx, wy, lz], axis: 'x', angle: tiltX } : null;
    this.add(b, vCardEl(lx - w * 0.5, wy, lx + w * 0.5, wy + h, lz, texRef, rot));
  }
  addWorldHCard(wx, wy, wz, w, lenZ, texRef, yawDeg = 0, tiltX = 0) {
    const b = snap6(yawDeg);
    const [lx, lz] = invYawXZ(wx, wz, b);
    const rot = tiltX ? { origin: [lx, wy, lz], axis: 'x', angle: tiltX } : null;
    this.add(b, hCardEl(lx - w * 0.5, lz, lx + w * 0.5, lz + lenZ, wy, texRef, rot));
  }
  emit(models, baseName, subDir) {
    const children = {};
    let idx = 0;
    for (const deg of [...this.buckets.keys()].sort((a, b) => a - b)) {
      const pRel = `block/${subDir}/${baseName}_p${idx}`;
      models[pRel] = { textures: this.textures, elements: this.buckets.get(deg) };
      const child = { parent: `${NS}:${pRel}`, textures: this.textures };
      if (deg !== 0) child.transform = { origin: 'center', rotation: { y: deg } };
      children[`p${idx}`] = child;
      idx++;
    }
    models[`block/${subDir}/${baseName}`] = {
      loader: 'neoforge:composite',
      render_type: 'minecraft:cutout_mipped',
      textures: { particle: this.textures.particle },
      children
    };
  }
}

// =============================================================================
// 3. BUILD ALL 5 APPROVED MODELS, BLOCKSTATES, ITEMS & METADATA
// =============================================================================
function buildAllAssets() {
  const models = {};
  const blockstates = {};
  const itemModels = {};
  const dataFiles = {};

  // --- 1. AFRICAN FLAME LILY V2 (antcolonies:flame_lily) ---
  const FL_TEX = {
    pl: `${NS}:block/flame_lily/petal_lower`, pu: `${NS}:block/flame_lily/petal_upper`,
    lb: `${NS}:block/flame_lily/leaf_base`,   lt: `${NS}:block/flame_lily/leaf_tip`,
    st: `${NS}:block/flame_lily/stem`,        ov: `${NS}:block/flame_lily/ovary`,
    fi: `${NS}:block/flame_lily/filament`,    an: `${NS}:block/flame_lily/anther`,
    bu: `${NS}:block/flame_lily/bud`,         po: `${NS}:block/flame_lily/pod`
  };
  const FL_PART = `${NS}:block/flame_lily/particle`;

  function addFlameBlossom(cb, bx, by, bz, s = 1.0, rotOff = 0) {
    // Hanging emerald ovary
    cb.addWorldBox(bx, by - 1.35*s, bz, 1.35*s, 1.75*s, 1.35*s, '#ov', 0);
    // 6 Two-Segment Reflexed Flame Petals (60-deg composite buckets, legal +45 lower & +22.5/0 upper!)
    for (let k = 0; k < 6; k++) {
      const ang = rotOff + k * 60, rad = ang * Math.PI / 180, out = (k % 2 === 0);
      const r0 = 0.35*s, l1 = 2.48*s, w1 = 2.16*s;
      const sx = bx + Math.sin(rad)*r0, sz = bz + Math.cos(rad)*r0;
      cb.addWorldVCard(sx, by, sz, w1, l1, '#pl', ang, 45);
      const rJ = r0 + l1*0.707 - 0.10*s, yJ = by + l1*0.707 - 0.10*s;
      const jx = bx + Math.sin(rad)*rJ, jz = bz + Math.cos(rad)*rJ;
      cb.addWorldVCard(jx, yJ, jz, (out ? 2.48 : 2.36)*s, (out ? 4.40 : 4.72)*s, '#pu', ang, out ? 22.5 : 0);
    }
    // 6 Wide Chandelier Stamens + Swinging Anthers (legal +22.5 horizontal bar!)
    for (let k = 0; k < 6; k++) {
      const ang = rotOff + k * 60 + 30, rad = ang * Math.PI / 180, len = 3.35*s;
      const fx = bx + Math.sin(rad)*(0.32*s + len*0.5), fz = bz + Math.cos(rad)*(0.32*s + len*0.5);
      cb.addWorldBox(fx, by - 1.20*s, fz, 0.36*s, 0.36*s, len, '#fi', ang, { ox: 0, oy: 0.18*s, oz: -len*0.5, axis: 'x', angle: 22.5 }, false);
      const tR = 0.32*s + len*0.924, tY = by - 1.04*s - len*0.382;
      cb.addWorldBox(bx + Math.sin(rad)*tR, tY - 0.28*s, bz + Math.cos(rad)*tR, 1.40*s, 0.56*s, 0.56*s, '#an', ang, null, false);
    }
  }
  function addTendrilLeaf(cb, sx, sy, sz, yawDeg, s = 1.0) {
    const rad = yawDeg * Math.PI / 180, l1 = 4.0*s, w1 = 2.56*s;
    cb.addWorldVCard(sx, sy, sz, w1, l1, '#lb', yawDeg, 45);
    const rJ = l1*0.707 - 0.12*s, yJ = sy + l1*0.707 - 0.12*s;
    // Tip + curling tendril uses legal horizontal card tilted -22.5 deg (= 67.5 from vertical!)
    cb.addWorldHCard(sx + Math.sin(rad)*rJ, yJ, sz + Math.cos(rad)*rJ, 2.40*s, 4.32*s, '#lt', yawDeg, -22.5);
  }
  function addGooseneck(cb, x0, y0, z0, yawDeg, reach, rise, drop, childFn) {
    const rad = yawDeg * Math.PI / 180, s1 = Math.hypot(reach*0.65, rise);
    cb.addWorldBox(x0, y0, z0, 0.52, s1, 0.52, '#st', yawDeg, { axis: 'x', angle: 45 });
    const mx = x0 + Math.sin(rad)*s1*0.707, my = y0 + s1*0.707, mz = z0 + Math.cos(rad)*s1*0.707;
    const hLen = reach*0.45;
    cb.addWorldBox(mx + Math.sin(rad)*hLen*0.5, my - 0.22, mz + Math.cos(rad)*hLen*0.5, 0.44, 0.44, hLen, '#st', yawDeg, { oy: 0.22, oz: -hLen*0.5, axis: 'x', angle: 22.5 });
    const bx = mx + Math.sin(rad)*reach*0.43, by = my - drop, bz = mz + Math.cos(rad)*reach*0.43;
    cb.addWorldBox(bx, by, bz, 0.48, Math.max(0.65, my - by), 0.48, '#st', 0);
    childFn(bx, by, bz);
  }

  // Sprout & Young stages (strictly inside [0..16, 0..18, 0..16] — zero guards needed!)
  {
    const cb = new CompositeBuilder(FL_TEX, FL_PART);
    cb.addWorldBox(8, 0, 8, 0.72, 3.8, 0.72, '#st', 0, { axis: 'x', angle: -22.5 });
    addTendrilLeaf(cb, 8, 1.9, 7.3, 42, 0.55);
    addTendrilLeaf(cb, 8, 2.9, 7.0, 222, 0.50);
    cb.emit(models, 'sprout', 'flame_lily');
  }
  {
    const cb = new CompositeBuilder(FL_TEX, FL_PART);
    cb.addWorldBox(8, 0, 8, 0.80, 8.2, 0.80, '#st', 0, { axis: 'x', angle: -22.5 });
    addTendrilLeaf(cb, 8, 2.6, 7.2, 36, 0.72);
    addTendrilLeaf(cb, 8, 4.8, 6.4, 228, 0.78);
    addTendrilLeaf(cb, 8, 7.0, 5.5, 120, 0.72);
    cb.emit(models, 'young', 'flame_lily');
  }

  // 3 Grown Forms (climber, clump, flush wall-hugger) × 4 Stages (leafy, buds, bloom, pods)
  for (const form of ['climber', 'clump', 'wall']) {
    for (const stage of ['leafy', 'buds', 'bloom', 'pods']) {
      const cb = new CompositeBuilder(FL_TEX, FL_PART);
      if (form === 'climber') {
        cb.addWorldBox(8.0, 0.0, 8.0, 0.82, 9.6, 0.82, '#st', 0, { axis: 'x', angle: -22.5 });
        cb.addWorldBox(8.0, 8.6, 4.6, 0.82, 9.2, 0.82, '#st', 0, { axis: 'z', angle: 22.5 });
        cb.addWorldBox(4.6, 16.8, 4.6, 0.80, 7.8, 0.80, '#st', 0, { axis: 'x', angle: 22.5 });
        cb.addWorldBox(8.3, 5.2, 6.4, 0.78, 10.2, 0.78, '#st', 0, { axis: 'z', angle: -22.5 });
        for (const [lx,ly,lz,yw,sc] of [[8,2.8,7.0,36,0.85],[8,5.6,5.8,156,0.95],[8,8.4,4.6,294,1.0],[6.7,11.8,4.6,18,1.0],[5.5,15.2,4.6,120,0.95],[4.6,19.2,5.8,318,0.88],[10.2,9.0,6.4,84,0.92],[11.8,13.0,6.4,342,0.88]]) {
          addTendrilLeaf(cb, lx, ly, lz, yw, sc);
        }
        const nodes = [[5.0, 23.0, 8.2, 18, 5.2, 2.6, 1.4, 1.00, true], [12.2, 14.8, 7.0, 72, 4.8, 2.4, 1.3, 0.92, true], [6.2, 16.4, 4.8, 312, 4.5, 2.2, 1.2, 0.85, false]];
        for (let i = 0; i < nodes.length; i++) {
          const [nx,ny,nz,yw,rc,rs,dr,sc,pri] = nodes[i];
          addGooseneck(cb, nx, ny, nz, yw, rc, rs, dr, (bx, by, bz) => {
            if (stage === 'bloom') {
              if (pri) addFlameBlossom(cb, bx, by, bz, sc, i * 24);
              else cb.addWorldBox(bx, by - 2.9*sc, bz, 1.45*sc, 2.75*sc, 1.45*sc, '#bu', yw);
            } else if (stage === 'buds') cb.addWorldBox(bx, by - 2.9*sc, bz, 1.45*sc, 2.75*sc, 1.45*sc, '#bu', yw);
            else if (stage === 'pods') cb.addWorldBox(bx, by - 3.3*sc, bz, 2.30*sc, 3.30*sc, 2.00*sc, '#po', yw, { axis: 'z', angle: 22.5 });
          });
        }
      } else if (form === 'clump') {
        cb.addWorldBox(8.0, 0.0, 8.0, 0.82, 8.8, 0.82, '#st', 0, { axis: 'x', angle: 22.5 });
        cb.addWorldBox(8.0, 8.0, 11.2, 0.78, 7.2, 0.78, '#st', 0, { axis: 'z', angle: -22.5 });
        cb.addWorldBox(7.4, 0.0, 7.6, 0.78, 8.0, 0.78, '#st', 0, { axis: 'z', angle: 22.5 });
        cb.addWorldBox(4.5, 7.2, 7.6, 0.76, 6.0, 0.76, '#st', 0, { axis: 'x', angle: -22.5 });
        for (const [lx,ly,lz,yw,sc] of [[8,2.6,9.0,30,0.9],[8,5.4,10.2,144,1.0],[9.0,9.2,11.2,306,0.95],[6.4,3.5,7.6,222,0.9],[4.8,7.0,7.6,66,0.95],[4.5,10.2,6.4,336,0.85]]) {
          addTendrilLeaf(cb, lx, ly, lz, yw, sc);
        }
        for (const [nx,ny,nz,yw,sc,off] of [[10.2,14.0,11.2,36,0.98,0],[4.5,12.2,5.8,234,0.88,36]]) {
          addGooseneck(cb, nx, ny, nz, yw, 4.6, 2.4, 1.3, (bx, by, bz) => {
            if (stage === 'bloom') addFlameBlossom(cb, bx, by, bz, sc, off);
            else if (stage === 'buds') cb.addWorldBox(bx, by - 2.9*sc, bz, 1.45*sc, 2.75*sc, 1.45*sc, '#bu', yw);
            else if (stage === 'pods') cb.addWorldBox(bx, by - 3.3*sc, bz, 2.30*sc, 3.30*sc, 2.00*sc, '#po', yw, { axis: 'z', angle: 22.5 });
          });
        }
      } else {
        // Flush Cardinal Wall-Hugger (back stays strictly >= 1.5px in +Z, leaning away from north wall at z=0!)
        cb.addWorldBox(8.0, 0.0, 3.8, 0.82, 9.8, 0.82, '#st', 0, { axis: 'x', angle: 22.5 });
        cb.addWorldBox(8.0, 9.0, 7.6, 0.78, 8.8, 0.78, '#st', 0, { axis: 'x', angle: 22.5 });
        cb.addWorldBox(6.1, 3.8, 5.4, 0.76, 8.4, 0.76, '#st', 0, { axis: 'z', angle: 22.5 });
        for (const [lx,ly,lz,yw,sc] of [[8,3.2,5.1,42,0.88],[8,6.7,6.7,318,0.95],[8,11.5,9.0,18,0.92],[5.1,7.3,5.4,300,0.88],[8.3,15.0,10.6,342,0.85]]) {
          addTendrilLeaf(cb, lx, ly, lz, yw, sc);
        }
        for (const [nx,ny,nz,yw,sc,off] of [[8.3,16.6,11.2,12,0.98,0],[4.2,11.5,6.0,324,0.88,30]]) {
          addGooseneck(cb, nx, ny, nz, yw, 4.6, 2.2, 1.3, (bx, by, bz) => {
            if (stage === 'bloom') addFlameBlossom(cb, bx, by, bz, sc, off);
            else if (stage === 'buds') cb.addWorldBox(bx, by - 2.9*sc, bz, 1.45*sc, 2.75*sc, 1.45*sc, '#bu', yw);
            else if (stage === 'pods') cb.addWorldBox(bx, by - 3.3*sc, bz, 2.30*sc, 3.30*sc, 2.00*sc, '#po', yw, { axis: 'z', angle: 22.5 });
          });
        }
      }
      cb.emit(models, `${form}_${stage}`, 'flame_lily');
    }
  }
  const flVars = {
    'form=clump,stage=sprout,facing=north': { model: `${NS}:block/flame_lily/sprout` },
    'form=clump,stage=young,facing=north':  { model: `${NS}:block/flame_lily/young` }
  };
  for (const form of ['climber', 'clump', 'wall']) {
    for (const stage of ['leafy', 'buds', 'bloom', 'pods']) {
      for (const [f, y] of [['north',0],['east',90],['south',180],['west',270]]) {
        flVars[`form=${form},stage=${stage},facing=${f}`] = { model: `${NS}:block/flame_lily/${form}_${stage}`, ...(y ? { y } : {}) };
      }
    }
  }
  blockstates['flame_lily'] = { variants: flVars };
  itemModels['flame_lily'] = { parent: `${NS}:block/flame_lily/clump_bloom` };
  itemModels['flame_lily_tuber'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/flame_lily_tuber` } };

  // --- 2. MATCHSTICK MISTLETOE V2 (antcolonies:matchstick_mistletoe) ---
  const MS_TEX = {
    lf: `${NS}:block/matchstick_mistletoe/leaf_oval`,
    tb: `${NS}:block/matchstick_mistletoe/tube`,
    be: `${NS}:block/matchstick_mistletoe/berry`,
    kn: `${NS}:block/matchstick_mistletoe/knot`,
    sh: `${NS}:block/matchstick_mistletoe/shoot`
  };
  const MS_PART = `${NS}:block/matchstick_mistletoe/particle`;

  for (const mount of ['hanging', 'side']) {
    const sideMount = (mount === 'side');
    for (const stage of ['leafy', 'bloom', 'berries']) {
      const cb = new CompositeBuilder(MS_TEX, MS_PART);
      const kx = 8, ky = sideMount ? 8.5 : 14.4, kz = sideMount ? 1.4 : 8;
      cb.addWorldBox(kx, ky - 0.9, kz, 3.4, 2.5, 3.4, '#kn', 0);

      // 6 radiating woody shoots + 32x32 glossy emerald oval leaf pairs + tip blossoms/berries!
      // All rotations strictly MC 1.21.1 legal (-45, -22.5, 0, 22.5, 45)!
      const shoots = sideMount
        ? [[0,0,1.2, 5.2, 45, 0], [1.6,0.6,1.0, 4.8, 45, 42], [-1.6,0.6,1.0, 4.8, 45, 318],
           [1.2,-1.6,1.1, 4.8, 45, 24], [-1.2,-1.6,1.1, 4.8, 45, 336], [0,-2.4,0.8, 4.4, 45, 0]]
        : [[0,-0.8,0, 5.8, 0, 0], [0.8,-0.8,0.8, 5.6, -45, 30], [-0.8,-0.8,0.8, 5.6, -45, 102],
           [-0.8,-0.8,-0.8, 5.6, -45, 174], [0.8,-0.8,-0.8, 5.6, -45, 246], [0,-0.8,1.0, 5.2, -45, 318]];

      for (let i = 0; i < shoots.length; i++) {
        const [ox,oy,oz, len, pitch, yw] = shoots[i];
        const sx = kx + ox, sy = ky + oy, sz = kz + oz;
        const radY = yw * Math.PI / 180;
        let dx, dy, dz;
        if (!sideMount) {
          // Hang downward from ceiling ky: box goes from sy - len up to sy!
          const a = pitch; // 0 or -45
          cb.addWorldBox(sx, sy - len, sz, 0.80, len, 0.80, '#sh', yw, { oy: len, axis: 'x', angle: a });
          const rA = Math.abs(a) * Math.PI / 180;
          dx = Math.sin(radY) * Math.sin(rA) * len;
          dy = -Math.cos(rA) * len;
          dz = Math.cos(radY) * Math.sin(rA) * len;
        } else {
          cb.addWorldBox(sx, sy, sz, 0.80, len, 0.80, '#sh', yw, { axis: 'x', angle: 45 });
          dx = Math.sin(radY) * 0.707 * len;
          dy = 0.707 * len;
          dz = Math.cos(radY) * 0.707 * len;
        }
        const mx = sx + dx*0.52, my = sy + dy*0.52, mz = sz + dz*0.52;
        const tx = sx + dx, ty = sy + dy, tz = sz + dz;
        // Pair of sculpted 32x32 glossy emerald oval leaves!
        for (const sgn of [-1, 1]) {
          cb.addWorldVCard(mx, my - 2.0, mz, 3.8, 4.8, '#lf', yw + sgn * 48, sideMount ? 45 : -45);
        }
        cb.addWorldVCard(tx, ty - 2.2, tz, 3.6, 4.5, '#lf', yw + 18, sideMount ? 22.5 : -22.5);

        if (stage === 'bloom') {
          // 5 glowing matchstick tubes radiating cleanly outward!
          cb.addWorldBox(tx, ty - 0.6, tz, 1.25, 1.25, 1.25, '#sh', yw);
          for (let k = 0; k < 5; k++) {
            const a = yw + k * 72 + i * 18;
            const tilt = (k % 2 === 0) ? 45 : 22.5;
            if (!sideMount) {
              cb.addWorldBox(tx, ty - 3.6, tz, 0.76, 3.6, 0.76, '#tb', a, { oy: 3.6, axis: 'x', angle: -tilt }, false);
            } else {
              cb.addWorldBox(tx, ty, tz, 0.76, 3.6, 0.76, '#tb', a, { axis: 'x', angle: tilt }, false);
            }
          }
        } else if (stage === 'berries') {
          cb.addWorldBox(tx, ty - 0.9, tz, 1.75, 1.75, 1.75, '#be', 0, null, false);
          cb.addWorldBox(tx + 0.75, ty - 1.5, tz - 0.3, 1.45, 1.45, 1.45, '#be', 0, null, false);
          cb.addWorldBox(tx - 1.0, ty - 1.3, tz + 0.6, 1.35, 1.35, 1.35, '#be', 0, null, false);
        }
      }
      cb.emit(models, `${mount}_${stage}`, 'matchstick_mistletoe');
    }
  }
  const msVars = {};
  for (const stage of ['leafy', 'bloom', 'berries']) {
    msVars[`mount=hanging,stage=${stage},facing=north`] = [0, 90, 180, 270].map(y => ({ model: `${NS}:block/matchstick_mistletoe/hanging_${stage}`, ...(y ? { y } : {}) }));
    for (const [f, y] of [['north',0],['east',90],['south',180],['west',270]]) {
      msVars[`mount=side,stage=${stage},facing=${f}`] = { model: `${NS}:block/matchstick_mistletoe/side_${stage}`, ...(y ? { y } : {}) };
    }
  }
  blockstates['matchstick_mistletoe'] = { variants: msVars };
  itemModels['matchstick_mistletoe'] = { parent: `${NS}:block/matchstick_mistletoe/hanging_bloom` };

  // --- 3. NATAL ROSE-PLUME GRASS (Row-Free 4-Plane Star, 3 Short + 2 Tall × 3 Seasons) ---
  const starElements = [
    vCardEl(0.8, 0, 15.2, 16, 8, '#cross', { origin: [8, 8, 8], axis: 'y', angle: 45 }),
    vCardEl(0.8, 0, 15.2, 16, 8, '#cross', { origin: [8, 8, 8], axis: 'y', angle: -45 }),
    vCardEl(0.8, 0, 15.2, 16, 8, '#cross', { origin: [8, 8, 8], axis: 'y', angle: 22.5 }),
    vCardEl(0.8, 0, 15.2, 16, 8, '#cross', { origin: [8, 8, 8], axis: 'y', angle: -22.5 })
  ];
  models['block/rose_plume_star_base'] = { render_type: 'minecraft:cutout_mipped', elements: starElements };

  const rpShortVars = {};
  const rpTallVars = {};
  for (const st of ['fresh', 'drying', 'bleached']) {
    for (let v = 0; v < 3; v++) {
      const mName = `rose_plume_grass_${st}_${v}`;
      const t = `${NS}:block/rose_plume_grass_short_${st}_${v}`;
      models[`block/${mName}`] = { parent: `${NS}:block/rose_plume_star_base`, textures: { cross: t, particle: t } };
      rpShortVars[`stage=${st},variant=${v}`] = [0, 90, 180, 270].map(y => ({ model: `${NS}:block/${mName}`, ...(y ? { y } : {}) }));
    }
    const lowName = `tall_rose_plume_grass_lower_${st}`;
    const lowT = `${NS}:block/rose_plume_grass_tall_lower_${st}`;
    models[`block/${lowName}`] = { parent: `${NS}:block/rose_plume_star_base`, textures: { cross: lowT, particle: lowT } };
    for (let v = 0; v < 2; v++) {
      const upName = `tall_rose_plume_grass_upper_${st}_${v}`;
      const upT = `${NS}:block/rose_plume_grass_tall_upper_${st}_${v}`;
      models[`block/${upName}`] = { parent: `${NS}:block/rose_plume_star_base`, textures: { cross: upT, particle: upT } };
      rpTallVars[`half=lower,stage=${st},variant=${v}`] = [0, 90, 180, 270].map(y => ({ model: `${NS}:block/${lowName}`, ...(y ? { y } : {}) }));
      rpTallVars[`half=upper,stage=${st},variant=${v}`] = [0, 90, 180, 270].map(y => ({ model: `${NS}:block/${upName}`, ...(y ? { y } : {}) }));
    }
  }
  blockstates['rose_plume_grass'] = { variants: rpShortVars };
  blockstates['tall_rose_plume_grass'] = { variants: rpTallVars };
  itemModels['rose_plume_grass'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/rose_plume_grass_short_fresh_0` } };
  itemModels['tall_rose_plume_grass'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/rose_plume_grass_tall_upper_fresh_0` } };

  // --- 4. KALAHARI DESERT TRUFFLE (Organic Chamfered Little Truffle Lump + 3 Food Items!) ---
  const addChamferLump = (els, cx, cy, cz, rx, ry, rz, yaw) => {
    const rot = { origin: [cx, cy + ry * 0.5, cz], axis: 'y', angle: yaw };
    els.push(boxEl([cx - rx, cy + ry*0.14, cz - rz*0.78], [cx + rx, cy + ry*0.86, cz + rz*0.78], '#skin', rot));
    els.push(boxEl([cx - rx*0.78, cy + ry*0.14, cz - rz], [cx + rx*0.78, cy + ry*0.86, cz + rz], '#skin', rot));
    els.push(boxEl([cx - rx*0.76, cy, cz - rz*0.76], [cx + rx*0.76, cy + ry, cz + rz*0.76], '#skin', rot));
  };
  const trTex = { blister: `${NS}:block/kalahari_truffle_blister`, red: `${NS}:block/red_earth`, skin: `${NS}:block/kalahari_truffle_skin`, particle: `${NS}:block/kalahari_truffle_skin` };
  // blister
  {
    const els = [
      { from: [4.5, 0, 4.5], to: [11.5, 1.05, 11.5], faces: { up:{texture:'#blister',uv:[0,0,16,16]}, north:{texture:'#red',uv:[0,0,16,2]}, south:{texture:'#red',uv:[0,0,16,2]}, east:{texture:'#red',uv:[0,0,16,2]}, west:{texture:'#red',uv:[0,0,16,2]} } },
      { from: [5.8, 1.05, 5.8], to: [10.2, 1.75, 10.2], faces: { up:{texture:'#blister',uv:[2,2,14,14]}, north:{texture:'#red',uv:[0,0,16,2]}, south:{texture:'#red',uv:[0,0,16,2]}, east:{texture:'#red',uv:[0,0,16,2]}, west:{texture:'#red',uv:[0,0,16,2]} } },
      boxEl([11.8, 0, 6.7], [12.8, 0.55, 7.7], '#red')
    ];
    models['block/kalahari_truffle_blister'] = { render_type: 'minecraft:cutout_mipped', textures: trTex, elements: els };
  }
  // peeking
  {
    const els = [
      { from: [4.5, 0, 4.5], to: [11.5, 0.95, 11.5], faces: { up:{texture:'#blister',uv:[0,0,16,16]}, north:{texture:'#red',uv:[0,0,16,2]}, south:{texture:'#red',uv:[0,0,16,2]}, east:{texture:'#red',uv:[0,0,16,2]}, west:{texture:'#red',uv:[0,0,16,2]} } },
      boxEl([4.2, 0, 9.9], [5.3, 0.65, 10.9], '#red')
    ];
    addChamferLump(els, 8.0, 0.35, 8.0, 2.15, 2.08, 2.00, 22.5);
    models['block/kalahari_truffle_peeking'] = { render_type: 'minecraft:cutout_mipped', textures: trTex, elements: els };
  }
  // exposed (cozy pair of unearthed lumpy Kalahari Truffles!)
  {
    const els = [
      boxEl([4.2, 0, 10.2], [5.3, 0.55, 11.2], '#red'),
      boxEl([8.6, 0, 4.8], [9.6, 0.50, 5.8], '#red')
    ];
    addChamferLump(els, 7.35, 0.0, 7.70, 2.72, 3.20, 2.32, 22.5);
    addChamferLump(els, 10.85, 0.0, 9.60, 1.68, 2.08, 1.52, -22.5);
    models['block/kalahari_truffle_exposed'] = { render_type: 'minecraft:cutout_mipped', textures: trTex, elements: els };
  }
  blockstates['kalahari_truffle_blister'] = {
    variants: {
      'stage=blister': [0, 90, 180, 270].map(y => ({ model: `${NS}:block/kalahari_truffle_blister`, ...(y ? { y } : {}) })),
      'stage=peeking': [0, 90, 180, 270].map(y => ({ model: `${NS}:block/kalahari_truffle_peeking`, ...(y ? { y } : {}) })),
      'stage=exposed': [0, 90, 180, 270].map(y => ({ model: `${NS}:block/kalahari_truffle_exposed`, ...(y ? { y } : {}) }))
    }
  };
  for (const it of ['kalahari_truffle', 'roasted_kalahari_truffle', 'sliced_kalahari_truffle']) {
    itemModels[it] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/${it}` } };
  }

  // --- 5. TSAVO RED-CLAY RUBBED MOPANE BARK (Seamless 2-Block Vertical Fade!) ---
  models['block/mopane_log_rubbed_bottom'] = {
    parent: 'minecraft:block/cube_column',
    textures: { side: `${NS}:block/mopane_rubbed_bottom`, end: `${NS}:block/mopane_log_top` }
  };
  models['block/mopane_log_rubbed_top'] = {
    parent: 'minecraft:block/cube_column',
    textures: { side: `${NS}:block/mopane_rubbed_top`, end: `${NS}:block/mopane_log_top` }
  };
  blockstates['mopane_log_rubbed'] = {
    variants: {
      'part=bottom': [0, 90, 180, 270].map(y => ({ model: `${NS}:block/mopane_log_rubbed_bottom`, ...(y ? { y } : {}) })),
      'part=top':    [0, 90, 180, 270].map(y => ({ model: `${NS}:block/mopane_log_rubbed_top`, ...(y ? { y } : {}) }))
    }
  };
  itemModels['mopane_log_rubbed'] = { parent: `${NS}:block/mopane_log_rubbed_bottom` };

  // --- PLANT-MAKER-ENGINE METADATA JSONs ---
  dataFiles['flame_lily/metadata.json'] = {
    plant: 'antcolonies:flame_lily',
    scientific_name: 'Gloriosa superba',
    biome: 'antcolonies:red_thornveld',
    physics: { family: 'soft_herb', max_tilt_deg: 22.0, stiffness: 18.0, damping: 0.84, breeze_deg: 2.8, shed_particle: 'flame_pollen' },
    wall_hugger: { form: 'wall', facing_deg: 0.0, back_z_min_px: 1.5 },
    climbs_hosts: ['antcolonies:black_thorn', 'antcolonies:sickle_bush'],
    tags: ['#antcolonies:nectar_flowers'],
    items: ['antcolonies:flame_lily_tuber'],
    ecosystem: { flower_perches: ['honey_bee', 'deaths_head_hawk_moth', 'sun_beetle'], poisonous_to_grazers: true }
  };
  dataFiles['matchstick_mistletoe/metadata.json'] = {
    plant: 'antcolonies:matchstick_mistletoe',
    scientific_name: 'Tapinanthus / Erianthemum dregei',
    biome: 'antcolonies:red_thornveld',
    physics: { family: 'woody_shrub', max_tilt_deg: 10.0, stiffness: 26.0, damping: 0.88, breeze_deg: 1.8, shed_particle: 'amber_pollen' },
    host_trees: ['antcolonies:mopane_log', 'antcolonies:mopane_wood', 'antcolonies:camel_thorn_log', 'antcolonies:camel_thorn_limb'],
    mounts: ['hanging', 'side'],
    tags: ['#antcolonies:nectar_flowers'],
    ecosystem: { flower_perches: ['honey_bee', 'sun_beetle'], berries_eaten_by: ['birds'] }
  };
  dataFiles['rose_plume_grass/metadata.json'] = {
    plant: 'antcolonies:rose_plume_grass',
    tall_block: 'antcolonies:tall_rose_plume_grass',
    scientific_name: 'Melinis repens',
    biome: 'antcolonies:red_thornveld',
    physics: { family: 'soft_herb', max_tilt_deg: 30.0, stiffness: 14.0, damping: 0.82, breeze_deg: 3.6 },
    placement: { substrate: ['antcolonies:red_earth', 'antcolonies:ochre_earth', 'antcolonies:straw_turf'], sunny_trail_rims: true, never_block_lanes: true }
  };
  dataFiles['kalahari_truffle/metadata.json'] = {
    block: 'antcolonies:kalahari_truffle_blister',
    scientific_name: 'Kalaharituber pfeilii',
    local_name: "N'abba",
    biome: 'antcolonies:red_thornveld',
    placement: { substrate: ['antcolonies:red_earth', 'antcolonies:ochre_earth'], near: ['antcolonies:mopane_log', 'antcolonies:tsamma_melon'], post_rain_boost: true, rare: true },
    stages: ['blister', 'peeking', 'exposed'],
    items: ['antcolonies:kalahari_truffle', 'antcolonies:roasted_kalahari_truffle', 'antcolonies:sliced_kalahari_truffle'],
    ecosystem: { rooted_by_future: ['warthog', 'honey_badger'] }
  };

  // --- PASS 2: LIVING AMBIENCE PARTICLE JSONs & CANONICAL SPEC ---
  const particles = {
    mopane_falling_leaf: {
      textures: [
        `${NS}:mopane_leaf_copper_0`, `${NS}:mopane_leaf_copper_1`,
        `${NS}:mopane_leaf_ochre_0`,  `${NS}:mopane_leaf_ochre_1`,
        `${NS}:mopane_leaf_olive_0`
      ]
    },
    mopane_sun_mote: {
      textures: [`${NS}:mopane_sun_mote_0`, `${NS}:mopane_sun_mote_1`]
    },
    red_earth_steam: {
      textures: [`${NS}:red_earth_steam_0`, `${NS}:red_earth_steam_1`]
    }
  };

  dataFiles['red_thornveld/ambience_spec.json'] = {
    biome: 'antcolonies:red_thornveld',
    preset: 'Option A · Cozy Bushveld Drift (Approved 2026-12-14)',
    zero_server_cost: true,
    shared_renderer_note: 'Render in one sorted client batch inside DustClouds (reusing DrylandsWind.gust); zero entity ticks, fades cleanly past 28 blocks, respects Minecraft Particles setting (Decreased = 0.5x, Minimal = off).',
    layers: {
      mopane_leaf_fall: {
        particle: 'antcolonies:mopane_falling_leaf',
        source_blocks: ['antcolonies:mopane_leaves'],
        coat_weights: { copper: 0.55, ochre: 0.35, olive: 0.10 },
        active_cap_near_player: 48,
        calm_target: 18,
        gust_target: 42,
        fall_speed_bps: [0.42, 0.76],
        pendulum_freq_hz: [2.2, 3.6],
        pendulum_amp_b: [0.35, 0.70],
        wind_drift_bps: { calm: 0.22, full_gust: 1.67 },
        ground_settle_fade_s: 2.2,
        pause_in_rain: true
      },
      canopy_sun_motes: {
        particle: 'antcolonies:mopane_sun_mote',
        active_cap_near_player: 46,
        active_under_canopy_shade: true,
        daytime_window: [0, 12500],
        golden_hour_boost_window: [9500, 12500],
        pause_in_rain: true
      },
      post_rain_red_clay_steam: {
        particle: 'antcolonies:red_earth_steam',
        source_blocks: ['antcolonies:red_earth', 'antcolonies:red_earth_pebble', 'antcolonies:red_dust_earth'],
        open_to_sky_only: true,
        trigger: 'Clear sun immediately after rain ends',
        duration_seconds: 120,
        active_cap_near_player: 26,
        rise_speed_bps: [0.32, 0.58],
        life_seconds: [2.8, 4.6]
      },
      lane_terracotta_dust: {
        reuses_particles: ['antcolonies:drylands_dust_drift', 'antcolonies:drylands_dust_puff'],
        tint_rgb: [0.74, 0.39, 0.24],
        haze_rgb: [0.88, 0.59, 0.42],
        source_blocks: ['antcolonies:red_dust_earth', 'antcolonies:red_dust_tracks', 'antcolonies:red_dust_drift', 'antcolonies:red_earth_pebble'],
        snagged_tumbleweed_texture: 'antcolonies:textures/entity/tumbleweed_copper.png',
        tumbleweed_snag_hosts: ['antcolonies:black_thorn', 'antcolonies:sickle_bush']
      }
    },
    soundscape: {
      footsteps: {
        mopane_leaf_litter_and_twigs: 'crisp papery dry-leaf crunch',
        red_dust_earth_and_drift: 'soft muffled powdery thud + tiny terracotta hoof/foot puff',
        red_earth_pebble: 'gritty dry gravel crunch'
      },
      ambient_loops: {
        midday_cicadas: 'rhythmic warm pulsing bushveld cicada chorus in clear sun near Mopane/Black Thorn (stops in rain & dusk)',
        dusk_handover: 'dry bushveld crickets + occasional distant Fiery-Necked Nightjar call at twilight',
        canopy_gust_rustle: 'soft papery Mopane butterfly-leaf rustle scaling smoothly with DrylandsWind.gust'
      }
    }
  };

  return { models, blockstates, itemModels, particles, dataFiles };
}

// =============================================================================
// 4. EXPORT & EXHAUSTIVE MINECRAFT 1.21.1 ON-DISK VERIFIER
// =============================================================================
function writeSafe(p, content) {
  fs.mkdirSync(path.dirname(p), { recursive: true });
  fs.writeFileSync(p, content);
}

function runExport() {
  const { blockTex, itemTex, particleTex } = buildAllTextures();
  const { models, blockstates, itemModels, particles, dataFiles } = buildAllAssets();

  for (const [k, t] of Object.entries(blockTex))    writeSafe(path.join(ASSETS, 'textures', 'block', `${k}.png`), encodePng(t.w, t.h, t.buf));
  for (const [k, t] of Object.entries(itemTex))     writeSafe(path.join(ASSETS, 'textures', 'item', `${k}.png`), encodePng(t.w, t.h, t.buf));
  for (const [k, t] of Object.entries(particleTex)) writeSafe(path.join(ASSETS, 'textures', 'particle', `${k}.png`), encodePng(t.w, t.h, t.buf));
  for (const [k, obj] of Object.entries(models))      writeSafe(path.join(ASSETS, 'models', `${k}.json`), JSON.stringify(obj, null, 2) + '\n');
  for (const [k, obj] of Object.entries(blockstates)) writeSafe(path.join(ASSETS, 'blockstates', `${k}.json`), JSON.stringify(obj, null, 2) + '\n');
  for (const [k, obj] of Object.entries(itemModels))  writeSafe(path.join(ASSETS, 'models', 'item', `${k}.json`), JSON.stringify(obj, null, 2) + '\n');
  for (const [k, obj] of Object.entries(particles))   writeSafe(path.join(ASSETS, 'particles', `${k}.json`), JSON.stringify(obj, null, 2) + '\n');
  for (const [k, obj] of Object.entries(dataFiles))   writeSafe(path.join(DATA, k), JSON.stringify(obj, null, 2) + '\n');

  console.log(`EXPORTED Red Thornveld Extras (Pass 1 + Pass 2):`);
  console.log(`  Block PNGs: ${Object.keys(blockTex).length} | Item PNGs: ${Object.keys(itemTex).length} | Particle PNGs: ${Object.keys(particleTex).length}`);
  console.log(`  Block Models: ${Object.keys(models).length} | Item Models: ${Object.keys(itemModels).length} | Particle JSONs: ${Object.keys(particles).length}`);
  console.log(`  Blockstates: ${Object.keys(blockstates).length} | Data Specs/Metadata JSONs: ${Object.keys(dataFiles).length}`);
}

function runVerify() {
  const { blockTex, itemTex, particleTex } = buildAllTextures();
  const { models, blockstates, itemModels, particles, dataFiles } = buildAllAssets();
  const errs = [];
  let totalElements = 0;

  const checkTexExists = (ref, ctx) => {
    if (!ref || ref.startsWith('#') || ref.startsWith('minecraft:')) return;
    const rel = ref.replace(`${NS}:`, '');
    const p = path.join(ASSETS, 'textures', `${rel}.png`);
    if (!fs.existsSync(p)) { errs.push(`${ctx}: missing texture ${ref}`); return; }
    const { w, h } = inspectPng(fs.readFileSync(p));
    if (w % 16 !== 0 || h % 16 !== 0) errs.push(`${ctx}: non-power-of-16 texture ${ref} (${w}x${h})`);
  };
  const checkModelExists = (ref, ctx) => {
    if (!ref || ref.startsWith('minecraft:')) return;
    const rel = ref.replace(`${NS}:`, '');
    const p = path.join(ASSETS, 'models', `${rel}.json`);
    if (!fs.existsSync(p)) errs.push(`${ctx}: missing model ${ref}`);
  };

  for (const k of Object.keys(blockTex))    checkTexExists(`${NS}:block/${k}`, `blockTex/${k}`);
  for (const k of Object.keys(itemTex))     checkTexExists(`${NS}:item/${k}`, `itemTex/${k}`);
  for (const k of Object.keys(particleTex)) checkTexExists(`${NS}:particle/${k}`, `particleTex/${k}`);

  for (const k of Object.keys(particles)) {
    const p = path.join(ASSETS, 'particles', `${k}.json`);
    if (!fs.existsSync(p)) { errs.push(`missing particle json ${k}`); continue; }
    const pj = JSON.parse(fs.readFileSync(p, 'utf8'));
    for (const texRef of (pj.textures || [])) {
      const bare = texRef.replace(`${NS}:`, '');
      checkTexExists(`${NS}:particle/${bare}`, `particles/${k}`);
    }
  }

  for (const k of Object.keys(models)) {
    const p = path.join(ASSETS, 'models', `${k}.json`);
    if (!fs.existsSync(p)) { errs.push(`missing model file ${k}`); continue; }
    const m = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (m.parent) checkModelExists(m.parent, k);
    if (m.textures) for (const [tk, tv] of Object.entries(m.textures)) checkTexExists(tv, `${k}.textures.${tk}`);
    if (m.children) {
      for (const [ck, cv] of Object.entries(m.children)) {
        if (cv.parent) checkModelExists(cv.parent, `${k}.children.${ck}`);
        if (cv.textures) for (const [tk, tv] of Object.entries(cv.textures)) checkTexExists(tv, `${k}.children.${ck}.${tk}`);
      }
    }
    if (m.elements) {
      for (let i = 0; i < m.elements.length; i++) {
        const el = m.elements[i]; totalElements++;
        for (const c of [...el.from, ...el.to]) {
          if (!Number.isFinite(c) || c < -16 || c > 32) errs.push(`${k}.el[${i}]: coord out of [-16,32]: ${c}`);
        }
        if (el.rotation) {
          if (!LEGAL_ANGLES.has(el.rotation.angle)) errs.push(`${k}.el[${i}]: illegal angle ${el.rotation.angle}`);
          if (!['x','y','z'].includes(el.rotation.axis)) errs.push(`${k}.el[${i}]: illegal axis ${el.rotation.axis}`);
        }
        for (const [fk, fv] of Object.entries(el.faces || {})) {
          if (fv.uv) for (const u of fv.uv) if (u < 0 || u > 16) errs.push(`${k}.el[${i}].${fk}: illegal uv ${u}`);
        }
      }
    }
  }
  for (const k of Object.keys(blockstates)) {
    const p = path.join(ASSETS, 'blockstates', `${k}.json`);
    if (!fs.existsSync(p)) { errs.push(`missing blockstate ${k}`); continue; }
    const bs = JSON.parse(fs.readFileSync(p, 'utf8'));
    for (const [vk, vv] of Object.entries(bs.variants || {})) {
      const list = Array.isArray(vv) ? vv : [vv];
      for (const entry of list) checkModelExists(entry.model, `bs/${k}[${vk}]`);
    }
  }
  for (const k of Object.keys(itemModels)) {
    const p = path.join(ASSETS, 'models', 'item', `${k}.json`);
    if (!fs.existsSync(p)) { errs.push(`missing item model ${k}`); continue; }
    const im = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (im.parent) checkModelExists(im.parent, `item/${k}`);
    if (im.textures) for (const [tk, tv] of Object.entries(im.textures)) checkTexExists(tv, `item/${k}.${tk}`);
  }
  for (const k of Object.keys(dataFiles)) {
    const p = path.join(DATA, k);
    if (!fs.existsSync(p)) errs.push(`missing data file ${k}`);
    else JSON.parse(fs.readFileSync(p, 'utf8'));
  }

  if (errs.length > 0) {
    console.error(`VERIFY FAIL: ${errs.length} errors:\n` + errs.slice(0, 25).join('\n'));
    process.exit(1);
  }
  console.log(`VERIFY PASS: 0 errors! (${Object.keys(blockTex).length} block PNGs, ${Object.keys(itemTex).length} item PNGs, ${Object.keys(particleTex).length} particle PNGs, ${Object.keys(models).length} block models [${totalElements} legal MC 1.21.1 elements], ${Object.keys(itemModels).length} item models, ${Object.keys(particles).length} particle JSONs, ${Object.keys(blockstates).length} blockstates, ${Object.keys(dataFiles).length} data specs/metadata JSONs)`);
}

const cmd = process.argv[2] || 'verify';
if (cmd === 'game') { runExport(); runVerify(); }
else if (cmd === 'verify') runVerify();
else { console.error('Usage: node tools/red_thornveld_extras_export.js [game|verify]'); process.exit(1); }
