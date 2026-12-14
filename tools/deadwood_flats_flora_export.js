#!/usr/bin/env node
/**
 * Deadwood Flats Flora, Alkali Pan Treasures & Slender Hollow Silver Logs
 * Complete Deterministic Minecraft 1.21.1 Asset Exporter & Verifier
 *
 * Approved by user 2026-12-14 (deadwood_flats_flora_treasures_studio.html v2):
 *   1. Carrion Starfish Flower (antcolonies:carrion_starfish) — Option A Classic Zebra Ivory & Burgundy
 *      6 stages (sprout, young, stems, bud, flowering, pods) x 5 forms (incl. form=4 Flush Wall-Hugger)
 *   2. Crimson Alkali Samphire (antcolonies:alkali_samphire) — Option A Etosha Sage-to-Ruby
 *      5 stages (sprout, young, sage, blushed, crimson) x 4 forms (incl. form=3 Flush Wall-Hugger)
 *   3. Desert Balloon Milkweed (antcolonies:balloon_milkweed) — Option A Luminous Chartreuse & Silver-Sage
 *      6 stages (sprout, young, leafy, flowering, pods, burst) x 4 forms (incl. form=3 Flush Wall-Hugger)
 *   4. Alkali Salt Lick (antcolonies:alkali_salt_lick) & Curled Mud-Crust Plates (antcolonies:mud_crust_plates)
 *      Option A Warm Rose-Cream Halite — 3 Salt Lick wear stages (fresh, licked, worn) + 3 Dual-Curl Plate variants
 *   5. Desert Rose Crystal Rosettes (antcolonies:desert_rose) — Option A Warm Sandstone & Pearl Rose
 *      3 sizes (bud, cluster, giant)
 *   6. Slender Hollow Silver Logs (antcolonies:silver_hollow_log) — Option A Warm Savanna Silver-Ash
 *      3 consistent 0.78b (12.4px) x 5b circular hollow variations (a, b, c) x 5 modular segments (0..4)
 *   7. 6 Crisp 16x16 Item Icons & Models + Data Metadata + Worldgen Structure Spec
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/deadwood_flats_flora_export.js game
 *   node tools/deadwood_flats_flora_export.js verify
 */
'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');
const DATA = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'data', 'antcolonies');
const NS = 'antcolonies';
const LEGAL_ANGLES = [-45, -22.5, 0, 22.5, 45];

// =============================================================================
// APPROVED OPTION A PALETTES (2026-12-14)
// =============================================================================
const PAL = {
  starfish: {
    stemDark: '#495232', stemMid: '#646D42', stemHi: '#878E57', stemBronze: '#8C6245',
    petalBase: '#E9D5AA', petalHi: '#F7E9C8', petalStripe: '#721E2D', petalDeep: '#450E1A', petalRim: '#340E18',
    corona: '#631728', coronaHi: '#A83E52', budBase: '#C2AC80', budStripe: '#6E2633', pod: '#8E7F58'
  },
  samphire: {
    sageDark: '#476858', sageMid: '#628774', sageHi: '#82A892',
    coral: '#CF6C43', crimson: '#AE2E39', rubyHi: '#DB4B51', salt: '#F4EFE6'
  },
  milkweed: {
    stemDark: '#67715A', stemMid: '#859077', leafDark: '#586D5A', leafMid: '#79907A', leafHi: '#9EB59C',
    podDark: '#8CA052', podMid: '#B9CC78', podHi: '#DCE8A6', podSpine: '#EFF4D0', podDry: '#CCB889',
    flower: '#F3ECE0', flowerCenter: '#C695C6', silk: '#F8F7F2', silkShadow: '#DEDAD0', seed: '#4A3628'
  },
  salt: {
    saltDeep: '#CCC0B2', saltBase: '#E5DDD2', saltHi: '#F9F6F0', saltPink: '#E4C2BA', saltPinkDeep: '#CB9D93',
    mudBase: '#D5C2A2', mudDark: '#AC9473', mudRim: '#F2EBE0'
  },
  rose: {
    core: '#A5805D', mid: '#CAA780', blush: '#DAB397', rim: '#F2E7D5', hi: '#FCF8F0', shadow: '#846547'
  },
  log: {
    barkHi: '#CFC8BD', barkBase: '#C2BAB0', barkMid: '#B1A89C', barkGroove: '#8E867B',
    lowDust: '#B7A287', innerHi: '#7C6E60', innerMid: '#685C50', innerDark: '#53493F',
    lichHi: '#B6C29D', lichMid: '#98A682', lichDark: '#7C8A68',
    shroomRim: '#EDE4D2', shroomMid: '#CDB89B', shroomBase: '#9D866B'
  }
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
  1.072,0.922,0.978,0.894,1.146,0.841,1.296,0.963,0.998,1.006,1.030,1.113,0.928,0.922,1.015,0.900,
];

// =============================================================================
// ZERO-DEPENDENCY PNG ENCODER / DECODER + COLOR + EDGE BLEED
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

const clamp = (v, a, b) => (v < a ? a : v > b ? b : v);
const clamp255 = (n) => (n < 0 ? 0 : n > 255 ? 255 : Math.round(n));
const hexRgb = (h) => { const v = parseInt(h.slice(1), 16); return [(v >> 16) & 255, (v >> 8) & 255, v & 255]; };
const mixRgb = (a, b, t) => { const k = clamp(t, 0, 1); return [clamp255(a[0]+(b[0]-a[0])*k), clamp255(a[1]+(b[1]-a[1])*k), clamp255(a[2]+(b[2]-a[2])*k)]; };
const mulRgb = (c, m) => [clamp255(c[0]*m), clamp255(c[1]*m), clamp255(c[2]*m)];
const r3 = (x) => Math.round(x * 1000) / 1000;

function makeTex(fn, cutout = false) {
  const buf = Buffer.alloc(16 * 16 * 4, 0);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const res = fn(x, y);
    if (!res) continue;
    const o = (y * 16 + x) * 4;
    buf[o] = clamp255(res[0][0]); buf[o+1] = clamp255(res[0][1]); buf[o+2] = clamp255(res[0][2]); buf[o+3] = res[1] !== undefined ? clamp255(res[1]) : 255;
  }
  if (cutout) edgeBleed(buf, 16, 16, 4);
  return buf;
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
      if (cnt > 0) { buf[o] = Math.round(sr/cnt); buf[o+1] = Math.round(sg/cnt); buf[o+2] = Math.round(sb/cnt); buf[o+3] = 0; }
    }
  }
}

// =============================================================================
// 1. ALL 16x16 BLOCK & ITEM TEXTURES (Exact Match to Approved Studio v2!)
// =============================================================================
function buildAllTextures() {
  const blockTex = {};
  const itemTex = {};
  const pS = PAL.starfish, pA = PAL.samphire, pM = PAL.milkweed, pL = PAL.salt, pR = PAL.rose, pW = PAL.log;

  // --- 1. Carrion Starfish ---
  blockTex['carrion_starfish_stem'] = makeTex((x, y) => {
    const d = hexRgb(pS.stemDark), m = hexRgb(pS.stemMid), h = hexRgb(pS.stemHi), br = hexRgb(pS.stemBronze);
    const edge = (x === 0 || x === 15), rib = (x === 7 || x === 8 || x === 1 || x === 14);
    if (y % 4 === 1 && (x <= 1 || x >= 14)) return [br];
    const t = (15 - y) / 15;
    const c = edge ? mixRgb(d, br, 0.45) : (rib ? mixRgb(h, br, t * 0.22) : (x === 4 || x === 11 ? d : m));
    return [mulRgb(c, 0.95 + (LUM_SOIL[y*16+x]-1)*0.14)];
  });
  blockTex['carrion_starfish_throat'] = makeTex((x, y) => {
    const base = hexRgb(pS.petalBase), hi = hexRgb(pS.petalHi), st = hexRgb(pS.petalStripe), dp = hexRgb(pS.petalDeep);
    const dx = Math.abs(x - 7.5);
    if (y > 12) return [dp];
    if (Math.sin(y * 1.35 + dx * 0.22) > 0.20) return [dx < 2.2 ? dp : st];
    return [y % 3 === 0 ? hi : base];
  });
  blockTex['carrion_starfish_petal_base'] = makeTex((x, y) => {
    const base = hexRgb(pS.petalBase), hi = hexRgb(pS.petalHi), st = hexRgb(pS.petalStripe), dp = hexRgb(pS.petalDeep), rm = hexRgb(pS.petalRim);
    const dx = Math.abs(x - 7.5);
    if (dx >= 6.8) return [((x + y) % 2 === 0) ? rm : dp];
    if (Math.sin(y * 1.45 + dx * 0.18) > 0.18) return [dx < 1.6 ? dp : st];
    if (dx < 1.0) return [mixRgb(base, st, 0.32)];
    return [y % 3 === 0 ? hi : base];
  });
  blockTex['carrion_starfish_petal_tip'] = makeTex((x, y) => {
    const base = hexRgb(pS.petalBase), hi = hexRgb(pS.petalHi), st = hexRgb(pS.petalStripe), dp = hexRgb(pS.petalDeep), rm = hexRgb(pS.petalRim);
    const halfW = clamp(0.6 + (y / 15) * 7.2, 0.6, 7.8), dx = Math.abs(x - 7.5);
    if (dx > halfW + 0.2) return null;
    if (dx > halfW - 1.05 || y <= 1) return [((x + y) % 2 === 0) ? rm : dp];
    if (Math.sin(y * 1.55 + dx * 0.2) > 0.15) return [st];
    return [y % 3 === 0 ? hi : base];
  }, true);
  blockTex['carrion_starfish_corona'] = makeTex((x, y) => {
    const c = hexRgb(pS.corona), h = hexRgb(pS.coronaHi), dp = hexRgb(pS.petalDeep), b0 = hexRgb(pS.petalHi);
    const d = Math.hypot(x - 7.5, y - 7.5);
    if (d < 1.8) return [b0]; if (d < 3.4) return [h]; if (d < 5.8) return [c]; return [dp];
  });
  blockTex['carrion_starfish_bud'] = makeTex((x, y) => {
    const b0 = hexRgb(pS.budBase), st = hexRgb(pS.budStripe), hi = hexRgb(pS.petalHi);
    if (x % 4 === 0) return [st];
    if (y % 3 === 0 && x % 4 === 2) return [mixRgb(b0, st, 0.48)];
    return [y < 4 ? hi : b0];
  });
  blockTex['carrion_starfish_pod'] = makeTex((x, y) => {
    const p = hexRgb(pS.pod), d = hexRgb(pS.stemDark), hi = hexRgb(pS.petalBase);
    return [mulRgb((x === 7 || x === 8) ? hi : (x < 3 || x > 12 ? d : p), 0.94 + (LUM_SOIL[y*16+x]-1)*0.16)];
  });

  // --- 2. Crimson Alkali Samphire ---
  blockTex['alkali_samphire_sage'] = makeTex((x, y) => {
    const d = hexRgb(pA.sageDark), m = hexRgb(pA.sageMid), h = hexRgb(pA.sageHi), s = hexRgb(pA.salt);
    if (y % 4 === 0) return [d];
    if ((x === 3 && y === 2) || (x === 12 && y === 10) || (x === 6 && y === 14)) return [s];
    return [x % 4 === 1 ? h : m];
  });
  blockTex['alkali_samphire_blush'] = makeTex((x, y) => {
    const m = hexRgb(pA.sageMid), co = hexRgb(pA.coral), cr = hexRgb(pA.crimson), s = hexRgb(pA.salt);
    const t = 1 - y / 15;
    let c = t > 0.58 ? mixRgb(co, cr, (t - 0.58) / 0.42) : mixRgb(m, co, t / 0.58);
    if (y % 4 === 0) c = mulRgb(c, 0.78);
    if ((x === 4 && y === 3) || (x === 11 && y === 7) || (x === 8 && y === 13)) return [s];
    return [c];
  });
  blockTex['alkali_samphire_crimson'] = makeTex((x, y) => {
    const co = hexRgb(pA.coral), cr = hexRgb(pA.crimson), rh = hexRgb(pA.rubyHi), s = hexRgb(pA.salt);
    let c = y < 5 ? rh : (y < 11 ? cr : co);
    if (y % 4 === 0) c = mulRgb(c, 0.74);
    if ((x === 2 && y === 2) || (x === 11 && y === 5) || (x === 5 && y === 9) || (x === 13 && y === 14)) return [s];
    return [c];
  });

  // --- 3. Desert Balloon Milkweed ---
  blockTex['balloon_milkweed_stem'] = makeTex((x, y) => [x % 3 === 0 ? hexRgb(pM.stemDark) : hexRgb(pM.stemMid)]);
  blockTex['balloon_milkweed_leaf'] = makeTex((x, y) => {
    const d = hexRgb(pM.leafDark), m = hexRgb(pM.leafMid), h = hexRgb(pM.leafHi);
    const w = Math.sin((y / 15) * Math.PI) * 3.8 + 0.5, dx = Math.abs(x - 7.5);
    if (dx > w) return null;
    if (dx < 0.9) return [h];
    return [dx > w - 1 ? d : m];
  }, true);
  blockTex['balloon_milkweed_pod'] = makeTex((x, y) => {
    const d = hexRgb(pM.podDark), m = hexRgb(pM.podMid), h = hexRgb(pM.podHi), sp = hexRgb(pM.podSpine);
    if ((x % 4 === 1 && y % 4 === 1) || (x % 4 === 3 && y % 4 === 3)) return [sp];
    if (x % 4 === 0) return [d];
    return [y < 6 ? h : m];
  });
  blockTex['balloon_milkweed_spine'] = makeTex((x, y) => [(x + y) % 2 === 0 ? hexRgb(pM.podSpine) : hexRgb(pM.podHi)]);
  blockTex['balloon_milkweed_pod_dry'] = makeTex((x, y) => {
    const d = hexRgb(pM.podDry), sp = hexRgb(pM.podSpine), dk = hexRgb(pM.stemDark);
    if (x % 4 === 0) return [mixRgb(d, dk, 0.35)];
    if (x % 4 === 2 && y % 4 === 1) return [sp];
    return [mulRgb(d, 0.94 + (LUM_SOIL[y*16+x]-1)*0.16)];
  });
  blockTex['balloon_milkweed_silk'] = makeTex((x, y) => {
    const s = hexRgb(pM.silk), sh = hexRgb(pM.silkShadow);
    return [((x * 3 + y) % 5 === 0) || (y % 4 === 0 && x % 2 === 0) ? sh : s];
  });
  blockTex['balloon_milkweed_seed'] = makeTex((x, y) => [mulRgb(hexRgb(pM.seed), 0.92 + (LUM_SOIL[y*16+x]-1)*0.22)]);
  blockTex['balloon_milkweed_flower'] = makeTex((x, y) => [Math.hypot(x - 7.5, y - 7.5) < 3.6 ? hexRgb(pM.flowerCenter) : hexRgb(pM.flower)]);

  // --- 4. Alkali Salt Lick & Curled Mud-Crust Plates ---
  blockTex['alkali_salt_crust'] = makeTex((x, y) => {
    const dp = hexRgb(pL.saltDeep), ba = hexRgb(pL.saltBase), hi = hexRgb(pL.saltHi), pk = hexRgb(pL.saltPink), l = LUM_SOIL[y*16+x];
    if (y === 4 || y === 10 || y === 14) return [dp];
    if (l > 1.15) return [hi];
    if (y >= 5 && y <= 9 && l < 0.99) return [pk];
    return [mulRgb(ba, 0.94 + (l - 1) * 0.16)];
  });
  blockTex['alkali_salt_crystal'] = makeTex((x, y) => {
    const hi = hexRgb(pL.saltHi), ba = hexRgb(pL.saltBase), pk = hexRgb(pL.saltPink), l = LUM_SOIL[y*16+x];
    if (x === 0 || y === 0 || x === 15 || y === 15) return [hi];
    return [l > 1.06 ? hi : (l < 0.90 ? pk : ba)];
  });
  blockTex['alkali_salt_licked'] = makeTex((x, y) => {
    const ba = hexRgb(pL.saltBase), hi = hexRgb(pL.saltHi), pk = hexRgb(pL.saltPink), pd = hexRgb(pL.saltPinkDeep);
    const d = Math.hypot(x - 7.5, y - 7.5);
    if (d < 3.4) return [pd]; if (d < 5.6) return [pk]; if (d < 6.8) return [hi]; return [ba];
  });
  blockTex['mud_crust_plate'] = makeTex((x, y) => {
    const ba = hexRgb(pL.mudBase), dk = hexRgb(pL.mudDark), rm = hexRgb(pL.mudRim);
    if (x === 0 || x === 15 || y === 0 || y === 15) return [rm];
    if ((x === 7 && y > 4) || (y === 8 && x < 10)) return [dk];
    return [mulRgb(ba, 0.94 + (LUM_SOIL[y*16+x]-1)*0.16)];
  });
  blockTex['mud_crust_plate_rim'] = makeTex((x, y) => {
    const ba = hexRgb(pL.mudBase), rm = hexRgb(pL.mudRim), dk = hexRgb(pL.mudDark);
    if (y <= 2 || x === 0 || x === 15) return [rm];
    if (y >= 13) return [dk];
    return [mulRgb(ba, 0.95 + (LUM_SOIL[y*16+x]-1)*0.14)];
  });

  // --- 5. Desert Rose Crystal Rosettes ---
  blockTex['desert_rose_blade'] = makeTex((x, y) => {
    const co = hexRgb(pR.core), md = hexRgb(pR.mid), bl = hexRgb(pR.blush), rm = hexRgb(pR.rim), hi = hexRgb(pR.hi), sh = hexRgb(pR.shadow);
    const cut = (y === 0 && (x <= 2 || x >= 13)) || (y === 1 && (x <= 1 || x >= 14)) || (y === 2 && (x === 0 || x === 15));
    if (cut) return null;
    if (y <= 1 || (y === 2 && (x <= 2 || x >= 13)) || x === 0 || x === 15) return [y <= 3 ? hi : rm];
    if (y <= 4 || x <= 2 || x >= 13) return [bl];
    if (y >= 13) return [sh];
    return [mulRgb((y >= 8 && x >= 4 && x <= 11) ? co : md, 0.94 + (LUM_SOIL[y*16+x]-1)*0.16)];
  }, true);
  blockTex['desert_rose_core'] = makeTex((x, y) => {
    const co = hexRgb(pR.core), md = hexRgb(pR.mid), sh = hexRgb(pR.shadow), rm = hexRgb(pR.rim), l = LUM_SOIL[y*16+x];
    if (l > 1.22) return [rm];
    return [mulRgb((x+y)%3===0 ? sh : (x%2===0 ? md : co), 0.95 + (l-1)*0.14)];
  });

  // --- 6. Slender Hollow Silver Logs (Option A Warm Savanna Silver-Ash) ---
  blockTex['silver_hollow_bark'] = makeTex((x, y) => {
    const hi = hexRgb(pW.barkHi), ba = hexRgb(pW.barkBase), md = hexRgb(pW.barkMid), gr = hexRgb(pW.barkGroove);
    const row = (y + ((x >> 2) % 2)) & 15, l = LUM_SOIL[y*16+x];
    if (row === 3 || row === 10 || (row === 15 && x > 2 && x < 14)) return [mulRgb(gr, 0.96 + (l - 1) * 0.12)];
    if (row === 1 || row === 7 || row === 12) return [mulRgb(hi, 0.97 + (l - 1) * 0.10)];
    return [mulRgb(row % 2 === 0 ? ba : md, 0.96 + (l - 1) * 0.12)];
  });
  blockTex['silver_hollow_bark_top'] = makeTex((x, y) => {
    const hi = hexRgb(pW.barkHi), ba = hexRgb(pW.barkBase), gr = hexRgb(pW.barkGroove);
    const row = (y + ((x >> 3) % 2)) & 15, l = LUM_SOIL[y*16+x];
    if (row === 5 || row === 12) return [mulRgb(gr, 1.02 + (l - 1) * 0.10)];
    if (row === 2 || row === 8 || row === 14) return [mulRgb(hi, 1.01 + (l - 1) * 0.08)];
    return [mulRgb(ba, 0.98 + (l - 1) * 0.10)];
  });
  blockTex['silver_hollow_bark_low'] = makeTex((x, y) => {
    const ba = hexRgb(pW.barkBase), md = hexRgb(pW.barkMid), gr = hexRgb(pW.barkGroove), du = hexRgb(pW.lowDust);
    const l = LUM_SOIL[y*16+x], t = clamp((y - 9) / 7, 0, 1);
    const base = (y === 3 || y === 10) ? gr : (y % 2 === 0 ? ba : md);
    return [mulRgb(mixRgb(base, du, t * 0.55), 0.96 + (l - 1) * 0.12)];
  });
  blockTex['silver_hollow_inner'] = makeTex((x, y) => {
    const hi = hexRgb(pW.innerHi), md = hexRgb(pW.innerMid), dk = hexRgb(pW.innerDark), l = LUM_SOIL[y*16+x];
    if (y === 4 || y === 11) return [dk];
    return [mulRgb(y % 3 === 0 ? hi : md, 0.95 + (l - 1) * 0.14)];
  });
  blockTex['silver_hollow_lichen'] = makeTex((x, y) => {
    const hi = hexRgb(pW.lichHi), md = hexRgb(pW.lichMid), dk = hexRgb(pW.lichDark), l = LUM_SOIL[y*16+x];
    return [l > 1.08 ? hi : (l < 0.92 ? dk : md)];
  });
  blockTex['silver_hollow_shroom'] = makeTex((x, y) => {
    const rm = hexRgb(pW.shroomRim), md = hexRgb(pW.shroomMid), ba = hexRgb(pW.shroomBase);
    const d = Math.hypot((x - 7.5) * 0.85, (15 - y));
    if (d > 11.2) return [rm]; if (d > 7.0) return [md]; return [ba];
  });

  // --- 6 Crisp 16x16 Item Icons (Edge-Bled Cutout!) ---
  itemTex['carrion_starfish_seeds'] = makeTex((x, y) => {
    if (y >= 3 && y <= 7 && x >= 4 && x <= 11 && Math.abs(x - 7.5) + Math.abs(y - 5) < 4.2) return [hexRgb('#EFECE2')];
    if (y === 7 && (x === 7 || x === 8)) return [hexRgb(pS.stemDark)];
    if (y >= 8 && y <= 13 && x >= 6 && x <= 9) return [hexRgb(y % 2 === 0 ? pS.petalStripe : pS.petalBase)];
    return null;
  }, true);
  itemTex['alkali_samphire_sprig'] = makeTex((x, y) => {
    if (x === 7 && y === 5) return [hexRgb(pA.salt)];
    if (x === 11 && y === 6) return [hexRgb(pA.salt)];
    if (y >= 4 && y <= 14 && x === 7) return [hexRgb(y < 8 ? pA.crimson : pA.sageMid)];
    if (y >= 4 && y <= 14 && x === 8) return [hexRgb(y < 9 ? pA.rubyHi : pA.sageHi)];
    if (y >= 5 && y <= 9 && (x === 4 || x === 11)) return [hexRgb(pA.crimson)];
    if (y >= 5 && y <= 9 && (x === 5 || x === 10)) return [hexRgb(pA.coral)];
    if (y === 9 && (x === 6 || x === 9)) return [hexRgb(pA.sageMid)];
    return null;
  }, true);
  itemTex['milkweed_silk'] = makeTex((x, y) => {
    if ((y === 11 && (x === 6 || x === 9)) || (y === 12 && (x === 7 || x === 8))) return [hexRgb(pM.seed)];
    const d = Math.hypot(x - 7.5, y - 7.5);
    if (d < 4.8 && y >= 3 && y <= 12 && x >= 3 && x <= 12) return [hexRgb(d < 2.6 ? pM.silk : (d < 3.9 ? pM.silkShadow : pM.podHi))];
    return null;
  }, true);
  itemTex['balloon_milkweed_seeds'] = makeTex((x, y) => {
    const spots = [[5,6],[10,5],[7,10],[11,11],[4,11]];
    for (const [sx, sy] of spots) {
      if (x === sx && y === sy) return [hexRgb(pM.seed)];
      if (x === sx && y === sy - 1) return [hexRgb(pM.silk)];
      if (Math.abs(x - sx) === 1 && y === sy - 2) return [hexRgb(pM.silkShadow)];
    }
    return null;
  }, true);
  itemTex['pan_salt_chunk'] = makeTex((x, y) => {
    if (y === 5 && (x === 5 || x === 6)) return [[255, 255, 255]];
    if (y >= 4 && y <= 12 && x >= 3 && x <= 12 && Math.abs(x - 7.5) + Math.abs(y - 8) < 6.4) {
      return [hexRgb(y < 6 ? pL.saltHi : (y > 10 ? pL.saltDeep : (x > 8 ? pL.saltPink : pL.saltBase)))];
    }
    return null;
  }, true);
  itemTex['desert_rose_crystal'] = makeTex((x, y) => {
    if (y < 3 || y > 13 || x < 2 || x > 13) return null;
    const d = Math.hypot((x - 7.5) / 5.5, (y - 8) / 5.0);
    if (d >= 1.0) return null;
    const petal = Math.sin(Math.atan2(y - 8, x - 7.5) * 5);
    if (d > 0.72) return [hexRgb(petal > 0 ? pR.hi : pR.rim)];
    if (d > 0.42) return [hexRgb(petal > 0 ? pR.blush : pR.mid)];
    return [hexRgb(pR.core)];
  }, true);

  return { blockTex, itemTex };
}

// =============================================================================
// 2. 3D MATH, SAT ZERO-CLIP AUDITOR & MINECRAFT MODEL BUILDER
// =============================================================================
const dot = (a, b) => a[0]*b[0] + a[1]*b[1] + a[2]*b[2];
const cross = (a, b) => [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]];
const norm = (a) => Math.hypot(a[0], a[1], a[2]);

function rotVecAxis(v, axis, deg) {
  if (!deg) return v.slice();
  const r = deg * Math.PI / 180, c = Math.cos(r), s = Math.sin(r), [x, y, z] = v;
  if (axis === 'x') return [x, y * c - z * s, y * s + z * c];
  if (axis === 'y') return [x * c + z * s, y, -x * s + z * c];
  return [x * c - y * s, x * s + y * c, z];
}

function worldPt(p, e) {
  let v = p.slice();
  if (e.rot) {
    const o = e.rot.origin;
    const d = rotVecAxis([v[0]-o[0], v[1]-o[1], v[2]-o[2]], e.rot.axis, e.rot.angle);
    v = [d[0]+o[0], d[1]+o[1], d[2]+o[2]];
  }
  if (e.partDeg) {
    const d = rotVecAxis([v[0]-8, v[1], v[2]-8], 'y', e.partDeg);
    v = [d[0]+8, d[1], d[2]+8];
  }
  return v;
}

function getOBB(e) {
  const [x0, y0, z0] = e.from, [x1, y1, z1] = e.to;
  const center = worldPt([(x0+x1)/2, (y0+y1)/2, (z0+z1)/2], e);
  const half = [(x1-x0)/2, (y1-y0)/2, (z1-z0)/2];
  const xformDir = (d) => {
    let v = d.slice();
    if (e.rot) v = rotVecAxis(v, e.rot.axis, e.rot.angle);
    if (e.partDeg) v = rotVecAxis(v, 'y', e.partDeg);
    return v;
  };
  const axes = [xformDir([1,0,0]), xformDir([0,1,0]), xformDir([0,0,1])];
  const corners = [
    [x0,y0,z0],[x1,y0,z0],[x1,y1,z0],[x0,y1,z0],
    [x0,y0,z1],[x1,y0,z1],[x1,y1,z1],[x0,y1,z1]
  ].map(p => worldPt(p, e));
  return { center, half, axes, corners };
}

function obbOverlapDepth(A, B) {
  const T = [B.center[0]-A.center[0], B.center[1]-A.center[1], B.center[2]-A.center[2]];
  const testAxes = [A.axes[0], A.axes[1], A.axes[2], B.axes[0], B.axes[1], B.axes[2]];
  for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) {
    const c = cross(A.axes[i], B.axes[j]); const n = norm(c);
    if (n > 1e-5) testAxes.push([c[0]/n, c[1]/n, c[2]/n]);
  }
  let minPen = Infinity;
  for (const ax of testAxes) {
    const dist = Math.abs(dot(T, ax));
    const rA = A.half[0]*Math.abs(dot(A.axes[0], ax)) + A.half[1]*Math.abs(dot(A.axes[1], ax)) + A.half[2]*Math.abs(dot(A.axes[2], ax));
    const rB = B.half[0]*Math.abs(dot(B.axes[0], ax)) + B.half[1]*Math.abs(dot(B.axes[1], ax)) + B.half[2]*Math.abs(dot(B.axes[2], ax));
    const pen = (rA + rB) - dist;
    if (pen <= 0) return 0;
    if (pen < minPen) minPen = pen;
  }
  return minPen;
}

class MB {
  constructor(particleTex) {
    this.els = [];
    this.partDeg = 0;
    this.particleTex = particleTex;
    this.texRefs = new Map();
  }
  setPart(deg) {
    let d = Math.round(deg / 6) * 6;
    d = ((d % 360) + 360) % 360;
    if (d > 180) d -= 360;
    this.partDeg = d;
  }
  _texKey(texName) {
    const full = texName.includes(':') ? texName : `${NS}:block/${texName}`;
    if (!this.texRefs.has(full)) this.texRefs.set(full, `t${this.texRefs.size}`);
    return `#${this.texRefs.get(full)}`;
  }
  box(from, to, texName, rot = null, opts = {}) {
    const key = this._texKey(texName);
    this.els.push({
      from: from.map(r3), to: to.map(r3), texKey: key, texName,
      rot: rot ? { origin: rot.origin.map(r3), axis: rot.axis, angle: rot.angle } : null,
      partDeg: this.partDeg,
      cardAxis: opts.cardAxis || null,
      upRot: opts.upRot || 0,
      shade: opts.shade !== false
    });
  }
  card(from, to, texName, rot = null, opts = {}) {
    const f = from.slice(), t = to.slice();
    let cardAxis = 'z';
    if (Math.abs(t[2] - f[2]) < 0.05) { f[2] -= 0.03; t[2] += 0.03; cardAxis = 'z'; }
    else if (Math.abs(t[0] - f[0]) < 0.05) { f[0] -= 0.03; t[0] += 0.03; cardAxis = 'x'; }
    else if (Math.abs(t[1] - f[1]) < 0.05) { f[1] -= 0.03; t[1] += 0.03; cardAxis = 'y'; }
    this.box(f, t, texName, rot, { ...opts, cardAxis });
  }
  elementToMcJson(e) {
    const faces = {};
    if (e.cardAxis === 'y') {
      faces.up   = { uv: [0, 0, 16, 16], texture: e.texKey };
      faces.down = { uv: [0, 16, 16, 0], texture: e.texKey };
    } else if (e.cardAxis === 'x') {
      faces.east = { uv: [0, 0, 16, 16], texture: e.texKey };
      faces.west = { uv: [0, 0, 16, 16], texture: e.texKey };
    } else if (e.cardAxis === 'z') {
      faces.north = { uv: [0, 0, 16, 16], texture: e.texKey };
      faces.south = { uv: [0, 0, 16, 16], texture: e.texKey };
    } else {
      for (const f of ['north','south','east','west','up','down']) {
        const fd = { uv: [0, 0, 16, 16], texture: e.texKey };
        if (f === 'up' && e.upRot) fd.rotation = e.upRot;
        if (f === 'down' && e.upRot) fd.rotation = (360 - e.upRot) % 360;
        faces[f] = fd;
      }
    }
    const obj = { from: e.from, to: e.to, faces };
    if (!e.shade) obj.shade = false;
    if (e.rot && Math.abs(e.rot.angle) > 1e-6) {
      obj.rotation = { origin: e.rot.origin, axis: e.rot.axis, angle: e.rot.angle };
    }
    return obj;
  }
  auditSAT(isWall = false) {
    const obbs = this.els.map(getOBB);
    let clips = 0, minY = 999, minX = 999, maxY = -999, oob = 0, badAng = 0;
    for (let i = 0; i < this.els.length; i++) {
      const e = this.els[i];
      for (let a = 0; a < 3; a++) if (e.from[a] < -16 || e.to[a] > 32 || e.from[a] > e.to[a]) oob++;
      if (e.rot && !LEGAL_ANGLES.includes(e.rot.angle)) badAng++;
      for (const c of obbs[i].corners) {
        if (c[1] < minY) minY = c[1]; if (c[1] > maxY) maxY = c[1]; if (c[0] < minX) minX = c[0];
      }
    }
    for (let i = 0; i < obbs.length; i++) for (let j = i + 1; j < obbs.length; j++) {
      if (obbOverlapDepth(obbs[i], obbs[j]) > 0.05) clips++;
    }
    const wallOk = !isWall || (minX >= 0.5);
    return { ok: clips === 0 && minY >= -0.04 && oob === 0 && badAng === 0 && wallOk, clips, minY, minX, maxY, oob, badAng };
  }
}

// =============================================================================
// 3. EXACT APPROVED GEOMETRY BUILDERS (1:1 WYSIWYG WITH STUDIO v2!)
// =============================================================================

function buildStarfish(stage, formIdx) {
  const mb = new MB('carrion_starfish_stem');
  const isWall = formIdx === 4;
  function addStem(sx, sz, h, tiltAxis, tiltDeg) {
    mb.setPart(0);
    const w = 0.80, hBody = h - 0.9;
    let rot = null;
    if (tiltDeg) {
      const ox = tiltAxis === 'z' ? (tiltDeg > 0 ? sx - w : sx + w) : sx;
      const oz = tiltAxis === 'x' ? (tiltDeg > 0 ? sz + w : sz - w) : sz;
      rot = { origin: [ox, 0, oz], axis: tiltAxis, angle: tiltDeg };
    }
    mb.box([sx - w, 0, sz - w], [sx + w, hBody, sz + w], 'carrion_starfish_stem', rot);
    mb.box([sx - 0.54, hBody + 0.03, sz - 0.54], [sx + 0.54, h, sz + 0.54], 'carrion_starfish_stem', rot);
  }
  if (stage === 'sprout') { addStem(8.0, 8.0, 4.4, null, 0); addStem(10.2, 7.6, 3.4, 'z', -22.5); addStem(5.8, 8.4, 3.1, 'z', 22.5); return mb; }
  if (stage === 'young') {
    addStem(8.0, 8.0, 6.2, null, 0); addStem(10.3, 7.8, 5.0, 'z', -22.5); addStem(5.7, 8.2, 4.8, 'z', 22.5);
    addStem(8.0, 10.3, 4.6, 'x', 22.5); addStem(8.0, 5.7, 4.5, 'x', -22.5); return mb;
  }
  const stemConfigs = [
    [[5.8,5.8,8.8,null,0],[3.5,6.6,7.2,'z',22.5],[6.0,3.4,7.4,'x',-22.5],[8.4,4.2,7.8,'x',-22.5],[3.8,9.2,6.8,'z',22.5],[6.2,8.4,6.4,null,0]],
    [[6.0,6.0,7.6,null,0],[3.6,5.4,6.4,'z',22.5],[8.6,4.2,6.8,'x',-22.5],[3.8,8.4,6.2,'z',22.5],[5.6,10.6,5.8,'x',22.5],[6.0,3.4,6.0,'x',-22.5]],
    [[8.0,8.0,8.6,null,0],[5.6,9.2,7.2,'z',22.5],[10.4,6.8,7.4,'z',-22.5],[7.8,5.6,6.8,'x',-22.5],[8.2,10.4,6.6,'x',22.5]],
    [[6.2,5.8,10.6,null,0],[3.8,6.2,8.8,'z',22.5],[8.6,4.6,9.2,'x',-22.5],[6.0,3.4,8.6,'x',-22.5],[4.2,8.8,7.8,'z',22.5],[6.4,8.2,7.4,null,0]],
    [[3.0,8.0,9.0,'z',-22.5],[3.0,5.2,7.8,'z',-22.5],[3.0,10.8,7.6,'z',-22.5],[5.4,4.2,6.4,'x',-22.5],[5.4,11.8,6.2,'x',22.5]]
  ];
  for (const [sx, sz, h, ax, ang] of stemConfigs[formIdx % 5]) addStem(sx, sz, h, ax, ang);

  function addBloom(bx, by, bz, sc, baseYaw, runnerTarget) {
    mb.setPart(0);
    mb.box([bx - 0.62*sc, 0, bz - 0.62*sc], [bx + 0.62*sc, by - 0.02, bz + 0.62*sc], 'carrion_starfish_stem');
    if (runnerTarget) {
      const [rx, rz] = runnerTarget, dx = rx - bx, dz = rz - bz, dist = Math.hypot(dx, dz);
      if (dist > 1.8) {
        const yaw = Math.atan2(-dz, dx) * 180 / Math.PI;
        mb.setPart(yaw);
        const loc = rotVecAxis([bx - 8, 0, bz - 8], 'y', -yaw);
        mb.box([8 + loc[0] + 0.85*sc, 0, 8 + loc[2] - 0.42], [8 + loc[0] + dist - 1.65, 0.85, 8 + loc[2] + 0.42], 'carrion_starfish_stem');
        mb.setPart(0);
      }
    }
    const rCore = 1.08 * sc;
    mb.box([bx - rCore, by, bz - rCore], [bx + rCore, by + 0.62*sc, bz + rCore], 'carrion_starfish_corona');
    mb.box([bx - 0.72*sc, by + 0.64*sc, bz - 0.72*sc], [bx + 0.72*sc, by + 1.28*sc, bz + 0.72*sc], 'carrion_starfish_corona');
    for (let k = 0; k < 5; k++) {
      const yaw = baseYaw + k * 72;
      mb.setPart(yaw);
      const loc = rotVecAxis([bx - 8, 0, bz - 8], 'y', -yaw);
      const lx = 8 + loc[0], lz = 8 + loc[2];
      const r0 = 1.56 * sc, r1 = 2.46 * sc, w0 = 1.66 * sc;
      mb.box([lx - w0*0.5, by + 0.08*sc, lz - r1], [lx + w0*0.5, by + 0.44*sc, lz - r0], 'carrion_starfish_throat');
      const seg1Len = 2.25 * sc, w1 = 2.52 * sc, y1 = by + 0.14 * sc, z1Start = lz - r1 - 0.04 * sc;
      mb.box([lx - w1*0.5, y1, z1Start - seg1Len], [lx + w1*0.5, y1 + 0.34*sc, z1Start], 'carrion_starfish_petal_base',
        { origin: [lx, y1 + 0.34*sc, z1Start], axis: 'x', angle: 22.5 });
      const ang1 = 22.5 * Math.PI / 180;
      const endZ = z1Start - seg1Len * Math.cos(ang1), endY = (y1 + 0.34*sc) + seg1Len * Math.sin(ang1);
      const seg2Len = 2.15 * sc, w2 = 1.88 * sc;
      mb.card([lx - w2*0.5, endY - 0.06*sc, endZ - 0.10*sc - seg2Len], [lx + w2*0.5, endY, endZ - 0.10*sc], 'carrion_starfish_petal_tip');
    }
    mb.setPart(0);
  }
  function addBud(bx, by, bz, sc) {
    mb.setPart(0);
    mb.box([bx - 0.55*sc, 0, bz - 0.55*sc], [bx + 0.55*sc, by - 0.02, bz + 0.55*sc], 'carrion_starfish_stem');
    mb.box([bx - 1.45*sc, by, bz - 1.45*sc], [bx + 1.45*sc, by + 1.05*sc, bz + 1.45*sc], 'carrion_starfish_bud');
    mb.box([bx - 1.95*sc, by + 1.07*sc, bz - 1.95*sc], [bx + 1.95*sc, by + 2.55*sc, bz + 1.95*sc], 'carrion_starfish_bud');
    mb.box([bx - 1.30*sc, by + 2.57*sc, bz - 1.30*sc], [bx + 1.30*sc, by + 3.55*sc, bz + 1.30*sc], 'carrion_starfish_bud');
    mb.box([bx - 0.55*sc, by + 3.57*sc, bz - 0.55*sc], [bx + 0.55*sc, by + 4.35*sc, bz + 0.55*sc], 'carrion_starfish_bud');
  }
  function addPods(bx, by, bz) {
    mb.setPart(0);
    mb.box([bx - 0.52, 0, bz - 0.52], [bx + 0.52, by - 0.02, bz + 0.52], 'carrion_starfish_stem');
    mb.box([bx - 0.72, by, bz - 0.72], [bx + 0.72, by + 0.82, bz + 0.72], 'carrion_starfish_stem');
    mb.box([bx - 1.12, by + 0.85, bz - 0.50], [bx - 0.12, by + 6.3, bz + 0.50], 'carrion_starfish_pod', { origin: [bx - 1.12, by + 0.85, bz], axis: 'z', angle: 22.5 });
    mb.box([bx + 0.12, by + 0.85, bz - 0.50], [bx + 1.12, by + 6.3, bz + 0.50], 'carrion_starfish_pod', { origin: [bx + 1.12, by + 0.85, bz], axis: 'z', angle: -22.5 });
  }

  const bloomSpots = isWall ? [[11.6, 1.3, 8.0, 0.84, 0, [4.0, 8.0]]]
    : (formIdx === 2 ? [[13.8, 1.2, 13.4, 0.68, 18, [8.5, 9.5]], [2.2, 1.2, 2.6, 0.66, 54, [7.5, 6.5]]]
    : (formIdx === 1 ? [[12.6, 1.3, 11.8, 0.82, 18, [6.8, 6.8]]] : [[11.8, 1.3, 11.6, 0.84, 18, [6.6, 6.6]]]));

  if (stage === 'bud') { for (const [bx, by, bz, sc] of bloomSpots) addBud(bx, by, bz, sc); }
  else if (stage === 'flowering') {
    for (const [bx, by, bz, sc, yaw, run] of bloomSpots) addBloom(bx, by, bz, sc, yaw, run);
    if (!isWall && formIdx !== 2) addBud(13.2, 1.1, 3.8, 0.68);
  } else if (stage === 'pods') { addPods(isWall ? 10.8 : 11.4, 2.2, isWall ? 8.0 : 11.0); }
  return mb;
}

function buildSamphire(stage, formIdx) {
  const isWall = formIdx === 3;
  const baseTex = (stage === 'sage' || stage === 'sprout' || stage === 'young') ? 'alkali_samphire_sage' : (stage === 'blushed' ? 'alkali_samphire_sage' : 'alkali_samphire_blush');
  const tipTex  = (stage === 'sage' || stage === 'sprout' || stage === 'young') ? 'alkali_samphire_sage' : (stage === 'blushed' ? 'alkali_samphire_blush' : 'alkali_samphire_crimson');
  const mb = new MB(tipTex);

  function addBranch(bx, bz, hScale, yawDeg, leanOut, withArms) {
    mb.setPart(yawDeg);
    const loc = rotVecAxis([bx - 8, 0, bz - 8], 'y', -yawDeg);
    const lx = 8 + loc[0], lz = 8 + loc[2];
    const h1 = 2.5 * hScale, h2 = 2.3 * hScale, h3 = 1.95 * hScale, w1 = 0.68, w2 = 0.58, w3 = 0.48;
    mb.box([lx - w1, 0, lz - w1], [lx + w1, h1, lz + w1], baseTex);
    const y2 = h1 + 0.03;
    const rot2 = leanOut ? { origin: [lx + w2, y2, lz], axis: 'z', angle: -22.5 } : null;
    mb.box([lx - w2, y2, lz - w2], [lx + w2, y2 + h2, lz + w2], baseTex, rot2);
    const topC = worldPt([lx, y2 + h2, lz], { rot: rot2, partDeg: 0 });
    const topHi = worldPt([lx - w2, y2 + h2, lz], { rot: rot2, partDeg: 0 });
    const topX = topC[0], y3 = Math.max(topC[1], topHi[1]) + 0.03;
    mb.box([topX - w3, y3, lz - w3], [topX + w3, y3 + h3, lz + w3], tipTex);
    if (withArms) {
      const ay = y3 + 0.08, armW = 0.42, armLen = 1.02 * hScale;
      const zR0 = lz + w3 + 0.04, zR1 = zR0 + armLen;
      mb.box([topX - armW, ay, zR0], [topX + armW, ay + 0.84, zR1], tipTex);
      mb.box([topX - 0.40, ay + 0.87, zR1 - 0.84], [topX + 0.40, ay + 0.87 + 1.85 * hScale, zR1], tipTex);
      const zL1 = lz - w3 - 0.04, zL0 = zL1 - armLen;
      mb.box([topX - armW, ay, zL0], [topX + armW, ay + 0.84, zL1], tipTex);
      mb.box([topX - 0.40, ay + 0.87, zL0], [topX + 0.40, ay + 0.87 + 1.85 * hScale, zL0 + 0.84], tipTex);
    }
    mb.setPart(0);
  }
  if (stage === 'sprout') { addBranch(8.0, 8.0, 0.58, 0, false, false); addBranch(10.0, 8.0, 0.46, 0, true, false); addBranch(6.0, 8.0, 0.44, 180, true, false); return mb; }
  if (stage === 'young') {
    addBranch(8.0, 8.0, 0.78, 0, false, true); addBranch(10.8, 8.0, 0.65, 0, true, false); addBranch(5.2, 8.0, 0.62, 180, true, false);
    addBranch(8.0, 11.0, 0.64, -90, true, false); addBranch(8.0, 5.0, 0.60, 90, true, false); return mb;
  }
  if (isWall) {
    addBranch(3.0, 8.0, 1.15, 0, true, true); addBranch(3.4, 3.6, 0.96, 18, true, true); addBranch(3.4, 12.4, 0.98, -18, true, true);
    addBranch(6.8, 5.8, 0.82, 6, true, false); addBranch(6.8, 10.2, 0.84, -6, true, false);
    mb.box([4.2, 0, 7.2], [5.4, 0.45, 8.6], 'alkali_salt_crystal'); return mb;
  }
  const centerH = formIdx === 1 ? 1.30 : (formIdx === 2 ? 1.08 : 1.14);
  addBranch(8.0, 8.0, centerH, formIdx * 24, formIdx === 2, true);
  const rOut = formIdx === 0 ? 4.3 : (formIdx === 1 ? 4.5 : 4.4);
  for (let i = 0; i < 5; i++) {
    const yaw = i * 72 + formIdx * 18, rad = yaw * Math.PI / 180;
    addBranch(8.0 + Math.cos(rad) * rOut, 8.0 - Math.sin(rad) * rOut, (formIdx === 1 ? 1.06 : 0.92) + (i % 2 === 0 ? 0.12 : -0.06), formIdx === 2 ? 0 : yaw, true, true);
  }
  for (const angDeg of [36 + formIdx * 18, 216 + formIdx * 18]) {
    const r = angDeg * Math.PI / 180, sx = 8.0 + Math.cos(r) * 2.35, sz = 8.0 - Math.sin(r) * 2.35;
    mb.box([sx - 0.50, 0, sz - 0.50], [sx + 0.50, 0.42, sz + 0.50], 'alkali_salt_crystal');
  }
  return mb;
}

function buildMilkweed(stage, formIdx) {
  const mb = new MB('balloon_milkweed_pod');
  const isWall = formIdx === 3;
  if (stage === 'sprout') {
    mb.box([7.6, 0, 7.6], [8.4, 5.8, 8.4], 'balloon_milkweed_stem');
    mb.card([8.46, 2.4, 7.1], [8.46, 5.8, 8.9], 'balloon_milkweed_leaf', { origin: [8.46, 2.4, 8.0], axis: 'z', angle: -45 });
    mb.card([7.54, 2.8, 7.1], [7.54, 6.2, 8.9], 'balloon_milkweed_leaf', { origin: [7.54, 2.8, 8.0], axis: 'z', angle: 45 });
    return mb;
  }
  if (stage === 'young') {
    mb.box([7.55, 0, 7.55], [8.45, 11.2, 8.45], 'balloon_milkweed_stem');
    for (let k = 0; k < 4; k++) {
      const ly = 2.6 + k * 2.1; mb.setPart(k * 90);
      mb.card([8.52, ly, 7.1], [8.52, ly + 4.4, 8.9], 'balloon_milkweed_leaf', { origin: [8.52, ly, 8.0], axis: 'z', angle: -45 });
      mb.card([7.48, ly, 7.1], [7.48, ly + 4.4, 8.9], 'balloon_milkweed_leaf', { origin: [7.48, ly, 8.0], axis: 'z', angle: 45 });
    }
    mb.setPart(0); return mb;
  }
  function addPod(px, py, pz, yawDeg, isBurst) {
    mb.setPart(yawDeg);
    const loc = rotVecAxis([px - 8, 0, pz - 8], 'y', -yawDeg);
    const lx = 8 + loc[0], lz = 8 + loc[2];
    mb.box([lx - 0.28, py + 0.03, lz - 0.28], [lx + 0.28, py + 1.85, lz + 0.28], 'balloon_milkweed_stem');
    if (!isBurst) {
      mb.box([lx - 0.95, py - 0.70, lz - 0.95], [lx + 0.95, py, lz + 0.95], 'balloon_milkweed_pod');
      mb.box([lx - 1.65, py - 2.30, lz - 1.65], [lx + 1.65, py - 0.73, lz + 1.65], 'balloon_milkweed_pod');
      mb.box([lx - 1.48, py - 3.60, lz - 1.48], [lx + 1.48, py - 2.33, lz + 1.48], 'balloon_milkweed_pod');
      mb.box([lx - 0.85, py - 4.45, lz - 0.85], [lx + 0.85, py - 3.63, lz + 0.85], 'balloon_milkweed_pod');
      mb.box([lx - 0.42, py - 5.10, lz - 0.42], [lx + 0.42, py - 4.48, lz + 0.42], 'balloon_milkweed_pod');
      const sy = py - 1.50;
      mb.box([lx + 1.68, sy - 0.16, lz - 0.16], [lx + 2.22, sy + 0.16, lz + 0.16], 'balloon_milkweed_spine');
      mb.box([lx - 2.22, sy - 0.16, lz - 0.16], [lx - 1.68, sy + 0.16, lz + 0.16], 'balloon_milkweed_spine');
      mb.box([lx - 0.16, sy - 0.16, lz + 1.68], [lx + 0.16, sy + 0.16, lz + 2.22], 'balloon_milkweed_spine');
      mb.box([lx - 0.16, sy - 0.16, lz - 2.22], [lx + 0.16, sy + 0.16, lz - 1.68], 'balloon_milkweed_spine');
      const sy2 = py - 2.95;
      mb.box([lx + 1.51, sy2 - 0.15, lz - 0.15], [lx + 2.00, sy2 + 0.15, lz + 0.15], 'balloon_milkweed_spine');
      mb.box([lx - 2.00, sy2 - 0.15, lz - 0.15], [lx - 1.51, sy2 + 0.15, lz + 0.15], 'balloon_milkweed_spine');
      mb.box([lx - 0.15, sy2 - 0.15, lz + 1.51], [lx + 0.15, sy2 + 0.15, lz + 2.00], 'balloon_milkweed_spine');
      mb.box([lx - 0.15, sy2 - 0.15, lz - 2.00], [lx + 0.15, sy2 + 0.15, lz - 1.51], 'balloon_milkweed_spine');
    } else {
      mb.box([lx - 0.85, py - 0.65, lz - 0.85], [lx + 0.85, py, lz + 0.85], 'balloon_milkweed_pod_dry');
      mb.box([lx - 1.75, py - 3.45, lz - 1.40], [lx - 0.65, py - 0.68, lz + 1.40], 'balloon_milkweed_pod_dry');
      mb.box([lx - 0.62, py - 3.20, lz - 1.45], [lx + 0.95, py - 0.68, lz - 0.82], 'balloon_milkweed_pod_dry');
      mb.box([lx - 0.58, py - 2.85, lz - 0.75], [lx + 1.65, py - 0.78, lz + 1.45], 'balloon_milkweed_silk');
      mb.box([lx + 1.68, py - 2.40, lz - 0.35], [lx + 3.05, py - 0.92, lz + 1.15], 'balloon_milkweed_silk');
      mb.box([lx + 0.35, py - 3.60, lz - 0.20], [lx + 1.85, py - 2.88, lz + 1.10], 'balloon_milkweed_silk');
      mb.box([lx - 0.45, py - 3.40, lz + 0.10], [lx + 0.18, py - 2.88, lz + 0.72], 'balloon_milkweed_seed');
    }
    mb.setPart(0);
  }
  function addUmbel(px, py, pz, yawDeg) {
    mb.setPart(yawDeg);
    const loc = rotVecAxis([px - 8, 0, pz - 8], 'y', -yawDeg);
    const lx = 8 + loc[0], lz = 8 + loc[2];
    for (const [dx, dy, dz] of [[0,1.35,0],[1.45,0.55,0.85],[-1.35,0.55,-0.85],[0.25,0.45,-1.45]]) {
      mb.box([lx + dx - 0.62, py + dy, lz + dz - 0.62], [lx + dx + 0.62, py + dy + 0.68, lz + dz + 0.62], 'balloon_milkweed_flower');
    }
    mb.setPart(0);
  }
  const stemSets = [
    [[8.0, 8.0, 20.5, 0, 0], [4.4, 10.8, 15.8, 0, 120], [11.4, 5.2, 16.4, 0, 240]],
    [[5.2, 8.6, 19.2, 22.5, 180], [10.8, 8.8, 18.0, -22.5, 0], [8.0, 3.0, 14.2, 0, 90]],
    [[5.0, 8.0, 18.8, -22.5, 0], [7.8, 3.6, 15.6, -22.5, 0], [7.8, 12.4, 15.0, -22.5, 0]],
    [[2.8, 8.0, 19.5, -22.5, 0], [3.0, 3.4, 15.2, -22.5, -18], [3.0, 12.6, 15.6, -22.5, 18]]
  ];
  const stems = stemSets[formIdx % 4];
  for (let si = 0; si < stems.length; si++) {
    const [sx, sz, h, lean, yaw] = stems[si];
    mb.setPart(0);
    const w1 = 0.46, w2 = 0.38, h1 = h * 0.50;
    const rot1 = lean ? { origin: [lean > 0 ? sx - w1 : sx + w1, 0, sz], axis: 'z', angle: lean } : null;
    mb.box([sx - w1, 0, sz - w1], [sx + w1, h1, sz + w1], 'balloon_milkweed_stem', rot1);
    const topC = worldPt([sx, h1, sz], { rot: rot1, partDeg: 0 });
    const topL = worldPt([sx - w1, h1, sz], { rot: rot1, partDeg: 0 });
    const topR = worldPt([sx + w1, h1, sz], { rot: rot1, partDeg: 0 });
    const mx = topC[0], y2 = Math.max(topL[1], topR[1]) + 0.03, h2 = h - h1;
    mb.box([mx - w2, y2, sz - w2], [mx + w2, y2 + h2, sz + w2], 'balloon_milkweed_stem');
    const maxLeafY = y2 + h2 - 9.0;
    for (let lv = 0; lv < 3; lv++) {
      const ly = Math.min(maxLeafY, 3.0 + lv * 2.4);
      if (lv > 0 && ly < 3.0 + (lv - 1) * 2.4 + 1.6) continue;
      const onUpper = ly >= y2, bx = onUpper ? mx : (sx + (mx - sx) * clamp(ly / h1, 0, 1)), bw = onUpper ? w2 : w1;
      const zSide = (lv % 2 === 0) ? 1 : -1, zOff = zSide > 0 ? (sz + bw + 0.14) : (sz - bw - 0.14);
      mb.card([bx - 0.85, ly, zOff], [bx + 0.85, ly + 3.6, zOff], 'balloon_milkweed_leaf', { origin: [bx, ly, zOff], axis: 'x', angle: zSide > 0 ? 45 : -45 });
    }
    const topY = y2 + h2;
    if (stage === 'flowering') addUmbel(mx, topY + 0.04, sz, yaw);
    else if (stage === 'pods' || stage === 'burst') {
      const dirX = isWall ? 1 : (si === 1 ? -1 : 1), armStart = mx + dirX * (w2 + 0.05), armEnd = mx + dirX * 2.95;
      mb.box([Math.min(armStart, armEnd), topY - 0.55, sz - 0.24], [Math.max(armStart, armEnd), topY - 0.05, sz + 0.24], 'balloon_milkweed_stem');
      addPod(armEnd, topY - 2.45, sz, dirX > 0 ? 0 : 180, stage === 'burst');
    }
  }
  return mb;
}

function buildSaltLick(stage) {
  const mb = new MB('alkali_salt_crust');
  if (stage === 'worn') {
    mb.box([2.2, 0, 2.6], [13.8, 1.8, 13.4], 'alkali_salt_crust');
    mb.box([4.2, 1.82, 4.4], [11.8, 2.9, 11.6], 'alkali_salt_licked');
    mb.box([2.5, 1.82, 3.0], [4.0, 3.3, 4.8], 'alkali_salt_crystal');
    mb.box([11.9, 1.82, 9.6], [13.5, 3.4, 11.8], 'alkali_salt_crystal');
    mb.box([0.5, 0, 8.8], [2.0, 1.1, 10.6], 'alkali_salt_crystal');
    mb.box([14.1, 0, 4.2], [15.3, 0.85, 5.5], 'alkali_salt_crust');
    return mb;
  }
  if (stage === 'fresh') {
    mb.box([0.8, 0, 1.2], [15.2, 2.8, 14.8], 'alkali_salt_crust');
    mb.box([2.0, 2.82, 2.2], [14.0, 6.2, 13.4], 'alkali_salt_crust');
    mb.box([3.6, 6.22, 3.8], [12.2, 8.8, 11.4], 'alkali_salt_crust');
    mb.box([4.8, 8.82, 5.2], [7.6, 11.0, 8.0], 'alkali_salt_crystal');
    mb.box([7.8, 8.82, 6.4], [10.4, 10.4, 9.0], 'alkali_salt_crystal');
    mb.box([5.4, 11.02, 5.8], [7.0, 12.2, 7.4], 'alkali_salt_crystal');
    mb.box([1.0, 2.82, 9.0], [1.95, 4.5, 11.4], 'alkali_salt_crystal');
    mb.box([12.4, 6.22, 4.2], [13.8, 7.6, 6.2], 'alkali_salt_crystal');
    return mb;
  }
  mb.box([1.0, 0, 1.4], [15.0, 2.4, 14.6], 'alkali_salt_crust');
  mb.box([1.8, 2.42, 2.0], [4.8, 6.8, 13.8], 'alkali_salt_crust');
  mb.box([11.2, 2.42, 2.0], [14.2, 6.2, 13.8], 'alkali_salt_crust');
  mb.box([4.82, 2.42, 2.0], [11.18, 5.8, 4.8], 'alkali_salt_crust');
  mb.box([4.82, 2.42, 11.2], [11.18, 4.4, 13.8], 'alkali_salt_crust');
  mb.box([4.84, 2.42, 4.84], [11.16, 3.8, 11.16], 'alkali_salt_licked');
  mb.box([2.1, 6.82, 3.6], [4.4, 8.6, 6.6], 'alkali_salt_crystal');
  mb.box([2.4, 6.82, 7.2], [4.3, 8.1, 10.6], 'alkali_salt_crystal');
  mb.box([11.5, 6.22, 4.8], [13.8, 7.8, 8.2], 'alkali_salt_crystal');
  mb.box([6.2, 0, 14.9], [7.6, 0.75, 15.8], 'alkali_salt_crystal');
  mb.box([10.4, 0, 14.8], [11.4, 0.60, 15.7], 'alkali_salt_crystal');
  return mb;
}

function buildMudPlates(variant) {
  const mb = new MB('mud_crust_plate');
  const layouts = [
    [[3.6, 4.4, 4.2, 3.6, ['N']], [11.2, 10.4, 4.4, 3.8, ['S','E']], [11.6, 3.8, 3.4, 3.2, ['E']]],
    [[3.8, 4.0, 4.4, 3.6, ['N','W']], [11.6, 4.4, 4.2, 3.8, ['E']], [4.4, 11.6, 4.4, 3.8, ['W','S']], [11.8, 11.8, 4.2, 3.6, ['S']]],
    [[3.4, 5.2, 4.0, 3.6, ['W','N']], [12.4, 4.8, 4.0, 3.6, ['N','E']], [8.0, 12.2, 4.8, 3.6, ['S']], [7.4, 5.4, 2.8, 2.6, ['E']]]
  ];
  for (const [cx, cz, w, d, sides] of layouts[variant % 3]) {
    const x0 = cx - w/2, x1 = cx + w/2, z0 = cz - d/2, z1 = cz + d/2;
    mb.box([x0, 0.04, z0], [x1, 0.58, z1], 'mud_crust_plate');
    const lip = 1.60;
    for (const side of sides) {
      if (side === 'N') mb.box([x0 + 0.18, 0.08, z0 - 0.04 - lip], [x1 - 0.18, 0.58, z0 - 0.04], 'mud_crust_plate_rim', { origin: [cx, 0.58, z0 - 0.04], axis: 'x', angle: 22.5 }, { upRot: 0 });
      else if (side === 'S') mb.box([x0 + 0.18, 0.08, z1 + 0.04], [x1 - 0.18, 0.58, z1 + 0.04 + lip], 'mud_crust_plate_rim', { origin: [cx, 0.58, z1 + 0.04], axis: 'x', angle: -22.5 }, { upRot: 180 });
      else if (side === 'E') mb.box([x1 + 0.04, 0.08, z0 + 0.18], [x1 + 0.04 + lip, 0.58, z1 - 0.18], 'mud_crust_plate_rim', { origin: [x1 + 0.04, 0.58, cz], axis: 'z', angle: 22.5 }, { upRot: 90 });
      else mb.box([x0 - 0.04 - lip, 0.08, z0 + 0.18], [x0 - 0.04, 0.58, z1 - 0.18], 'mud_crust_plate_rim', { origin: [x0 - 0.04, 0.58, cz], axis: 'z', angle: -22.5 }, { upRot: 270 });
    }
  }
  return mb;
}

function buildDesertRose(size) {
  const mb = new MB('desert_rose_core');
  function addRosette(rx, ry, rz, sc, baseYaw, full) {
    mb.setPart(0);
    const rFoot = 2.65 * sc, hFoot = 0.42 * sc;
    mb.box([rx - rFoot, ry, rz - rFoot], [rx + rFoot, ry + hFoot, rz + rFoot], 'desert_rose_core');
    const cr = 1.52 * sc;
    mb.box([rx - cr, ry + hFoot + 0.02, rz - cr], [rx + cr, ry + 1.08 * sc, rz + cr], 'desert_rose_core');
    const rOut = 2.28 * sc, bt = 0.42 * sc;
    for (let i = 0; i < 5; i++) {
      const yaw = baseYaw + i * 72; mb.setPart(yaw);
      const loc = rotVecAxis([rx - 8, 0, rz - 8], 'y', -yaw), lx = 8 + loc[0], lz = 8 + loc[2];
      const bw = 2.38 * sc, bh = 3.50 * sc, y0 = ry + hFoot + 0.04;
      mb.box([lx - bw*0.5, y0, lz - rOut - bt], [lx + bw*0.5, y0 + bh, lz - rOut], 'desert_rose_blade', { origin: [lx, y0, lz - rOut - bt], axis: 'x', angle: -45 });
    }
    const rMid = 1.44 * sc;
    for (let i = 0; i < 5; i++) {
      const yaw = baseYaw + 36 + i * 72; mb.setPart(yaw);
      const loc = rotVecAxis([rx - 8, 0, rz - 8], 'y', -yaw), lx = 8 + loc[0], lz = 8 + loc[2];
      const bw = 1.52 * sc, bh = 3.25 * sc, y0 = ry + 1.12 * sc;
      mb.box([lx - bw*0.5, y0, lz - rMid - bt], [lx + bw*0.5, y0 + bh, lz - rMid], 'desert_rose_blade', { origin: [lx, y0, lz - rMid - bt], axis: 'x', angle: -22.5 });
    }
    if (full) {
      const rIn = 0.64 * sc;
      for (let i = 0; i < 3; i++) {
        const yaw = baseYaw + 12 + i * 120; mb.setPart(yaw);
        const loc = rotVecAxis([rx - 8, 0, rz - 8], 'y', -yaw), lx = 8 + loc[0], lz = 8 + loc[2];
        mb.box([lx - 0.50*sc, ry + 1.12*sc, lz - rIn - bt*0.8], [lx + 0.50*sc, ry + 3.77*sc, lz - rIn], 'desert_rose_blade');
      }
    }
    mb.setPart(0);
  }
  if (size === 'bud') addRosette(8.0, 0, 8.0, 0.86, 12, true);
  else if (size === 'cluster') { addRosette(6.2, 0, 6.4, 0.84, 6, true); addRosette(12.8, 0, 10.6, 0.56, 42, true); addRosette(3.8, 0, 13.4, 0.48, 78, false); }
  else {
    mb.box([4.5, 0, 4.5], [11.5, 2.2, 11.5], 'desert_rose_core');
    addRosette(8.0, 2.24, 8.0, 1.02, 0, true);
    addRosette(15.0, 0, 10.6, 0.56, 30, true);
    addRosette(1.0, 0, 9.6, 0.54, 66, true);
    addRosette(7.6, 0, 0.8, 0.50, 18, false);
  }
  return mb;
}

function buildSilverHollowLog(variant, seg) {
  const mb = new MB('silver_hollow_bark');
  function addRing(x0, x1, mode = 'full') {
    const R = 6.2, cz = 8.0, T = 2.0, wFlat = R * 0.44;
    const yBot1 = T, yMid0 = R - wFlat, yMid1 = R + wFlat, yTop0 = 2 * R - T, yTop1 = 2 * R;
    const zOutN = cz - R, zOutS = cz + R, zInN = zOutN + T, zInS = zOutS - T;
    const zBevOutN = cz - R * 0.80, zBevInN = zBevOutN + T, zBevOutS = cz + R * 0.80, zBevInS = zBevOutS - T;
    mb.box([x0, 0.0, cz - wFlat], [x1, yBot1, cz + wFlat], 'silver_hollow_bark_low');
    mb.box([x0, yBot1 + 0.03, cz - wFlat + 0.3], [x1, yBot1 + 0.48, cz + wFlat - 0.3], 'silver_hollow_inner');
    mb.box([x0, yBot1 + 0.03, zBevOutN], [x1, yMid0 - 0.03, zBevInN], 'silver_hollow_bark_low');
    mb.box([x0, yBot1 + 0.03, zBevInS],  [x1, yMid0 - 0.03, zBevOutS],'silver_hollow_bark_low');
    mb.box([x0, yMid0, zOutN], [x1, yMid1, zInN], 'silver_hollow_bark');
    if (mode !== 'side_knot') mb.box([x0, yMid0, zInS], [x1, yMid1, zOutS], 'silver_hollow_bark');
    else mb.box([x0, yMid0, zInS], [x1, yMid0 + (yMid1 - yMid0) * 0.35, zOutS], 'silver_hollow_bark');
    mb.box([x0, yMid1 + 0.03, zBevOutN], [x1, yTop0 - 0.03, zBevInN], 'silver_hollow_bark');
    mb.box([x0, yMid1 + 0.03, zBevInS],  [x1, yTop0 - 0.03, zBevOutS],'silver_hollow_bark');
    if (mode !== 'skylight') mb.box([x0, yTop0, cz - wFlat], [x1, yTop1, cz + wFlat], 'silver_hollow_bark_top');
  }
  function addStick(x0, x1, z0, z1, thick, yawDeg) {
    mb.box([x0, 0.02, z0], [x1, 0.02 + thick, z1], 'silver_hollow_bark',
      yawDeg ? { origin: [(x0+x1)/2, 0.02, (z0+z1)/2], axis: 'y', angle: yawDeg } : null);
  }
  if (variant === 'a') {
    if (seg === 0) { addRing(0.04, 15.96); mb.box([0.04, 0.0, -1.2], [4.6, 3.0, 1.74], 'silver_hollow_bark_low'); mb.box([0.04, 0.0, 14.26],[4.4, 2.8, 17.0], 'silver_hollow_bark_low'); }
    else if (seg === 1) { addRing(0.04, 15.96); }
    else if (seg === 2) { addRing(0.04, 4.6); addRing(4.64, 11.4, 'side_knot'); addRing(11.44, 15.96); }
    else if (seg === 3) { addRing(0.04, 15.96); mb.box([4.0, 12.44, 6.8], [6.4, 19.6, 9.2], 'silver_hollow_bark', { origin: [6.4, 12.44, 8.0], axis: 'z', angle: -22.5 }); }
    else { addRing(0.04, 11.2); mb.box([11.24, 0.0, 5.27], [14.6, 2.0, 10.73], 'silver_hollow_bark_low'); mb.box([3.2, 5.0, 14.24], [5.4, 7.2, 20.0], 'silver_hollow_bark'); }
  } else if (variant === 'b') {
    if (seg === 0) { addRing(0.04, 15.96); mb.box([0.04, 0.0, -1.0], [4.2, 2.8, 1.74], 'silver_hollow_bark_low'); addStick(3.0, 12.5, 16.0, 17.3, 1.25, 22.5); }
    else if (seg === 1) { addRing(0.04, 15.96); mb.box([6.0, 12.44, 6.8], [8.2, 18.8, 9.2], 'silver_hollow_bark', { origin: [8.2, 12.44, 8.0], axis: 'z', angle: -22.5 }); mb.box([8.4, 5.2, -3.8], [10.4, 7.0, 1.74], 'silver_hollow_bark'); addStick(1.8, 9.2, -3.2, -2.0, 1.15, -22.5); }
    else if (seg === 2) { addRing(0.04, 2.6); addRing(2.64, 13.4, 'skylight'); addRing(13.44, 15.96); addStick(4.2, 11.4, 15.4, 16.6, 1.15, -22.5); }
    else if (seg === 3) { addRing(0.04, 15.96); addStick(3.0, 13.0, -1.4, -0.1, 1.20, 0); }
    else { addRing(0.04, 10.4); mb.box([10.44, 0.0, 5.27], [13.6, 2.0, 10.73], 'silver_hollow_bark_low'); addStick(14.4, 21.8, 4.0, 5.2, 1.20, 22.5); addStick(13.2, 19.6, 11.8, 13.0, 1.10, -22.5); }
  } else {
    if (seg === 0) { addRing(0.04, 15.96); mb.box([0.04, 0.0, -1.2], [4.6, 3.0, 1.74], 'silver_hollow_bark_low'); mb.box([0.04, 0.0, 14.26],[4.4, 2.8, 17.0], 'silver_hollow_bark_low'); mb.box([6.8, 0.0, 14.8], [9.2, 1.5, 17.2], 'bushveld_tuff'); mb.box([9.8, 0.0, 15.6], [11.4, 1.1, 17.1], 'bushveld_tuff'); }
    else if (seg === 1) { addRing(0.04, 15.96); mb.box([4.2, 12.44, 5.4], [11.6, 12.78, 10.4], 'silver_hollow_lichen'); mb.box([5.0, 5.8, -0.5], [8.2, 6.5, 1.74], 'silver_hollow_shroom'); mb.box([7.4, 7.2, -0.2], [10.2, 7.8, 1.74], 'silver_hollow_shroom'); }
    else if (seg === 2) { addRing(0.04, 5.2); addRing(5.24, 11.8, 'side_knot'); addRing(11.84, 15.96); mb.box([2.0, 0.0, -1.6], [13.0, 1.4, 1.74], 'dust_earth'); }
    else if (seg === 3) { addRing(0.04, 15.96); mb.box([7.4, 5.2, 14.24], [9.4, 7.0, 18.8], 'silver_hollow_bark'); mb.box([2.2, 12.44, 5.6], [6.2, 12.76, 9.8], 'silver_hollow_lichen'); addStick(1.6, 8.8, 15.6, 16.7, 1.10, 22.5); }
    else { addRing(0.04, 11.4); mb.box([11.44, 0.0, 5.27], [14.4, 2.0, 10.73], 'silver_hollow_bark_low'); mb.box([4.2, 5.4, -0.4], [7.0, 6.1, 1.74], 'silver_hollow_shroom'); mb.box([11.6, 0.0, 12.4], [13.8, 1.3, 14.4], 'bushveld_tuff'); }
  }
  return mb;
}

// =============================================================================
// 4. ASSEMBLE ALL MODELS, BLOCKSTATES, ITEMS, METADATA & SPECS
// =============================================================================
function ensureDir(p) { fs.mkdirSync(p, { recursive: true }); }
function writeJson(p, obj) { ensureDir(path.dirname(p)); fs.writeFileSync(p, JSON.stringify(obj, null, 2) + '\n'); }

function buildAllAssets() {
  const { blockTex, itemTex } = buildAllTextures();
  const models = {};
  const blockstates = {};
  const itemModels = {};
  const dataFiles = {};
  const specs = {};
  const satReport = [];

  // Emit either plain MC model (when all partDeg === 0) or clean neoforge:composite (when 6°-quantized Y-buckets exist!)
  function registerModel(modelName, mb, isWall = false, renderType = 'minecraft:cutout_mipped') {
    const sat = mb.auditSAT(isWall);
    satReport.push({ modelName, ...sat });

    const texObj = { particle: `${NS}:block/${mb.particleTex}` };
    for (const [full, key] of mb.texRefs.entries()) texObj[key] = full;

    const buckets = new Map();
    for (const el of mb.els) {
      if (!buckets.has(el.partDeg)) buckets.set(el.partDeg, []);
      buckets.get(el.partDeg).push(el);
    }

    if (buckets.size === 1 && buckets.has(0)) {
      models[`block/${modelName}`] = {
        parent: 'minecraft:block/block',
        render_type: renderType,
        textures: texObj,
        elements: buckets.get(0).map(e => mb.elementToMcJson(e))
      };
    } else {
      const children = {};
      let idx = 0;
      for (const deg of [...buckets.keys()].sort((a, b) => a - b)) {
        const subPath = `block/${modelName}/p${idx}`;
        const subTex = {};
        for (const el of buckets.get(deg)) {
          const full = el.texName.includes(':') ? el.texName : `${NS}:block/${el.texName}`;
          subTex[el.texKey.slice(1)] = full;
        }
        models[subPath] = {
          render_type: renderType,
          textures: subTex,
          elements: buckets.get(deg).map(e => mb.elementToMcJson(e))
        };
        const child = { parent: `${NS}:${subPath}` };
        if (Math.abs(deg) > 1e-6) child.transform = { origin: 'center', rotation: { y: deg } };
        children[`p${idx}`] = child;
        idx++;
      }
      models[`block/${modelName}`] = {
        loader: 'neoforge:composite',
        render_type: renderType,
        textures: { particle: `${NS}:block/${mb.particleTex}` },
        children
      };
    }
  }

  const CARDINALS = [['east', 0], ['south', 90], ['west', 180], ['north', 270]];
  const ROT4 = (m) => [0, 90, 180, 270].map(y => (y ? { model: m, y } : { model: m }));

  // --- 1. Carrion Starfish Flower (6 stages x 5 forms, form=4 Wall-Hugger!) ---
  const sfVars = {};
  for (const st of ['sprout','young','stems','bud','flowering','pods']) {
    for (let f = 0; f < 5; f++) {
      if ((st === 'sprout' || st === 'young') && f > 0) continue;
      const mName = (st === 'sprout' || st === 'young') ? `carrion_starfish_${st}` : `carrion_starfish_${st}_f${f}`;
      registerModel(mName, buildStarfish(st, f), f === 4 && st !== 'sprout' && st !== 'young');
      if (st === 'sprout' || st === 'young') {
        for (const [dir, y] of CARDINALS) sfVars[`stage=${st},form=0,facing=${dir}`] = y ? { model: `${NS}:block/${mName}`, y } : { model: `${NS}:block/${mName}` };
      } else {
        for (const [dir, y] of CARDINALS) sfVars[`stage=${st},form=${f},facing=${dir}`] = y ? { model: `${NS}:block/${mName}`, y } : { model: `${NS}:block/${mName}` };
      }
    }
  }
  blockstates['carrion_starfish'] = { variants: sfVars };
  itemModels['carrion_starfish'] = { parent: `${NS}:block/carrion_starfish_flowering_f0` };
  itemModels['carrion_starfish_seeds'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/carrion_starfish_seeds` } };
  dataFiles['carrion_starfish/metadata.json'] = {
    species: 'carrion_starfish', scientific_name: 'Stapelia gigantea', biome: 'antcolonies:deadwood_flats',
    wall_hugger_form: 4, wall_facing_default: 'east',
    physics: { family: 'woody_shrub', max_tilt_deg: 10.0, stiffness: 26.0, damping: 0.88, breeze_deg: 1.2, shed_particle: null },
    ecosystem: { attracts_fly_cloud: true, fly_cloud_stage: 'flowering', carrion_perches: [[0.74, 0.16, 0.72]], placement: 'boulder_and_deadwood_base', edible: false }
  };

  // --- 2. Crimson Alkali Samphire (5 stages x 4 forms, form=3 Wall-Hugger!) ---
  const saVars = {};
  for (const st of ['sprout','young','sage','blushed','crimson']) {
    for (let f = 0; f < 4; f++) {
      if ((st === 'sprout' || st === 'young') && f > 0) continue;
      const mName = (st === 'sprout' || st === 'young') ? `alkali_samphire_${st}` : `alkali_samphire_${st}_f${f}`;
      registerModel(mName, buildSamphire(st, f), f === 3 && st !== 'sprout' && st !== 'young');
      const formKey = (st === 'sprout' || st === 'young') ? 0 : f;
      for (const [dir, y] of CARDINALS) saVars[`stage=${st},form=${formKey},facing=${dir}`] = y ? { model: `${NS}:block/${mName}`, y } : { model: `${NS}:block/${mName}` };
    }
  }
  blockstates['alkali_samphire'] = { variants: saVars };
  itemModels['alkali_samphire'] = { parent: `${NS}:block/alkali_samphire_crimson_f0` };
  itemModels['alkali_samphire_sprig'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/alkali_samphire_sprig` } };
  dataFiles['alkali_samphire/metadata.json'] = {
    species: 'alkali_samphire', scientific_name: 'Salicornia / Suaeda', biome: 'antcolonies:deadwood_flats',
    wall_hugger_form: 3, wall_facing_default: 'east',
    physics: { family: 'groundcover', max_tilt_deg: 14.0, stiffness: 24.0, damping: 0.86, breeze_deg: 1.8, shed_particle: null },
    ecosystem: { placement: 'alkali_pan_rim_ring', substrates: ['antcolonies:alkali_pan_clay', 'antcolonies:hardpan_cracked'], harvest_item: 'antcolonies:alkali_samphire_sprig' }
  };

  // --- 3. Desert Balloon Milkweed (6 stages x 4 forms, form=3 Wall-Hugger!) ---
  const mwVars = {};
  for (const st of ['sprout','young','leafy','flowering','pods','burst']) {
    for (let f = 0; f < 4; f++) {
      if ((st === 'sprout' || st === 'young') && f > 0) continue;
      const mName = (st === 'sprout' || st === 'young') ? `balloon_milkweed_${st}` : `balloon_milkweed_${st}_f${f}`;
      registerModel(mName, buildMilkweed(st, f), f === 3 && st !== 'sprout' && st !== 'young');
      const formKey = (st === 'sprout' || st === 'young') ? 0 : f;
      for (const [dir, y] of CARDINALS) mwVars[`stage=${st},form=${formKey},facing=${dir}`] = y ? { model: `${NS}:block/${mName}`, y } : { model: `${NS}:block/${mName}` };
    }
  }
  blockstates['balloon_milkweed'] = { variants: mwVars };
  itemModels['balloon_milkweed'] = { parent: `${NS}:block/balloon_milkweed_pods_f0` };
  itemModels['milkweed_silk'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/milkweed_silk` } };
  itemModels['balloon_milkweed_seeds'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/balloon_milkweed_seeds` } };
  dataFiles['balloon_milkweed/metadata.json'] = {
    species: 'balloon_milkweed', scientific_name: 'Gomphocarpus fruticosus', biome: 'antcolonies:deadwood_flats',
    wall_hugger_form: 3, wall_facing_default: 'east',
    physics: { family: 'soft_herb', max_tilt_deg: 24.0, stiffness: 17.0, damping: 0.84, breeze_deg: 3.2, shed_particle: 'milkweed_silk_wisp' },
    ecosystem: { nectar_flower_stage: 'flowering', block_tags: ['antcolonies:nectar_flowers'], burst_drop: 'antcolonies:milkweed_silk', seed_drop: 'antcolonies:balloon_milkweed_seeds' }
  };

  // --- 4A. Alkali Salt Lick (fresh, licked, worn) ---
  const slVars = {};
  for (const st of ['fresh','licked','worn']) {
    const mName = `alkali_salt_lick_${st}`;
    registerModel(mName, buildSaltLick(st), false, 'minecraft:solid');
    for (const [dir, y] of CARDINALS) slVars[`stage=${st},facing=${dir}`] = y ? { model: `${NS}:block/${mName}`, y } : { model: `${NS}:block/${mName}` };
  }
  blockstates['alkali_salt_lick'] = { variants: slVars };
  itemModels['alkali_salt_lick'] = { parent: `${NS}:block/alkali_salt_lick_licked` };
  itemModels['pan_salt_chunk'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/pan_salt_chunk` } };
  dataFiles['alkali_salt_lick/metadata.json'] = {
    block: 'antcolonies:alkali_salt_lick', biome: 'antcolonies:deadwood_flats',
    placement: 'dried_alkali_pan_floor', herd_attractant: ['antcolonies:buffalo', 'antcolonies:african_elephant', 'antcolonies:impala'],
    wear_cycle: ['fresh', 'licked', 'worn'], mine_drop: 'antcolonies:pan_salt_chunk'
  };

  // --- 4B. Curled Mud-Crust Plates (variant=0..2) ---
  const mpVars = {};
  for (let v = 0; v < 3; v++) {
    const mName = `mud_crust_plates_${v}`;
    registerModel(mName, buildMudPlates(v), false, 'minecraft:cutout_mipped');
    mpVars[`variant=${v}`] = ROT4(`${NS}:block/${mName}`);
  }
  blockstates['mud_crust_plates'] = { variants: mpVars };
  itemModels['mud_crust_plates'] = { parent: `${NS}:block/mud_crust_plates_1` };

  // --- 5. Desert Rose Crystal Rosettes (size=bud|cluster|giant) ---
  const drVars = {};
  for (const sz of ['bud','cluster','giant']) {
    const mName = `desert_rose_${sz}`;
    registerModel(mName, buildDesertRose(sz), false, 'minecraft:cutout_mipped');
    drVars[`size=${sz}`] = ROT4(`${NS}:block/${mName}`);
  }
  blockstates['desert_rose'] = { variants: drVars };
  itemModels['desert_rose'] = { parent: `${NS}:block/desert_rose_cluster` };
  itemModels['desert_rose_crystal'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/desert_rose_crystal` } };
  dataFiles['desert_rose/metadata.json'] = {
    block: 'antcolonies:desert_rose', biome: 'antcolonies:deadwood_flats',
    placement: 'alkali_pan_margins_and_dust_drifts', size_weights: { bud: 0.50, cluster: 0.38, giant: 0.12 },
    drop: 'antcolonies:desert_rose_crystal'
  };

  // --- 6. Slender Hollow Silver Logs (3 consistent 0.78b x 5b variations: a, b, c x seg 0..4) ---
  const logVars = {};
  for (const v of ['a','b','c']) {
    for (let s = 0; s < 5; s++) {
      const mName = `silver_hollow_log_${v}_${s}`;
      registerModel(mName, buildSilverHollowLog(v, s), false, 'minecraft:cutout_mipped');
      for (const [dir, y] of CARDINALS) {
        logVars[`variant=${v},segment=${s},facing=${dir}`] = y ? { model: `${NS}:block/${mName}`, y } : { model: `${NS}:block/${mName}` };
      }
    }
  }
  blockstates['silver_hollow_log'] = { variants: logVars };
  itemModels['silver_hollow_log'] = { parent: `${NS}:block/silver_hollow_log_a_2` };

  specs['worldgen/silver_hollow_logs.json'] = {
    block: 'antcolonies:silver_hollow_log',
    biome: 'antcolonies:deadwood_flats',
    approved_date: '2026-12-14',
    style: 'Consistent 0.78b (12.4px) 8-stave circular hollow silver-ash log, 5 blocks long, clean Mojang-native woodgrain',
    dimensions: { radius_px: 6.2, diameter_blocks: 0.775, length_blocks: 5, inner_tunnel_px: 8.4 },
    variations: {
      a: { weight: 0.36, name: 'Side-Knot & Twin Branch', segments: [0,1,2,3,4], facing_axis: 'east_default (+X)' },
      b: { weight: 0.34, name: 'Sunlit Skylight & Fallen Sticks', segments: [0,1,2,3,4], facing_axis: 'east_default (+X)' },
      c: { weight: 0.30, name: 'Soft Sage Lichen, Tiny Mushrooms & Pebbles', segments: [0,1,2,3,4], facing_axis: 'east_default (+X)' }
    },
    placement_rules: {
      substrates: ['antcolonies:hardpan_flat', 'antcolonies:hardpan_cracked', 'antcolonies:dust_earth', 'antcolonies:pebble_grit'],
      require_flat_5_blocks: true,
      avoid_alkali_pans: true,
      termite_food_pieces_per_segment: 16,
      matabele_nest_shelter: true,
      small_creature_daytime_shelter: ['antcolonies:armored_ground_cricket', 'antcolonies:rhinoceros_beetle', 'antcolonies:king_baboon_spider']
    }
  };

  return { blockTex, itemTex, models, blockstates, itemModels, dataFiles, specs, satReport };
}

// =============================================================================
// 5. GAME EXPORTER & EXHAUSTIVE ON-DISK VERIFIER
// =============================================================================
function cmdGame() {
  const { blockTex, itemTex, models, blockstates, itemModels, dataFiles, specs, satReport } = buildAllAssets();

  for (const [name, rgba] of Object.entries(blockTex)) {
    const p = path.join(ASSETS, 'textures', 'block', `${name}.png`);
    ensureDir(path.dirname(p)); fs.writeFileSync(p, encodePng(16, 16, rgba));
  }
  for (const [name, rgba] of Object.entries(itemTex)) {
    const p = path.join(ASSETS, 'textures', 'item', `${name}.png`);
    ensureDir(path.dirname(p)); fs.writeFileSync(p, encodePng(16, 16, rgba));
  }
  for (const [rel, obj] of Object.entries(models)) writeJson(path.join(ASSETS, 'models', `${rel}.json`), obj);
  for (const [name, obj] of Object.entries(blockstates)) writeJson(path.join(ASSETS, 'blockstates', `${name}.json`), obj);
  for (const [name, obj] of Object.entries(itemModels)) writeJson(path.join(ASSETS, 'models', 'item', `${name}.json`), obj);
  for (const [rel, obj] of Object.entries(dataFiles)) writeJson(path.join(DATA, rel), obj);
  for (const [rel, obj] of Object.entries(specs)) writeJson(path.join(ASSETS, rel), obj);

  const satFail = satReport.filter(r => !r.ok);
  console.log(`EXPORTED Deadwood Flats Flora, Treasures & Slender Hollow Silver Logs:`);
  console.log(`  Block PNGs:   ${Object.keys(blockTex).length}`);
  console.log(`  Item PNGs:    ${Object.keys(itemTex).length}`);
  console.log(`  Block Models: ${Object.keys(models).length}`);
  console.log(`  Blockstates:  ${Object.keys(blockstates).length}`);
  console.log(`  Item Models:  ${Object.keys(itemModels).length}`);
  console.log(`  Data JSONs:   ${Object.keys(dataFiles).length}`);
  console.log(`  Spec JSONs:   ${Object.keys(specs).length}`);
  console.log(`  SAT 0-Clip:   ${satReport.length - satFail.length}/${satReport.length} PASSED (${satFail.length} failed)`);
  if (satFail.length > 0) { satFail.forEach(f => console.error('  SAT FAIL:', f)); process.exit(1); }
}

function cmdVerify() {
  const { blockTex, itemTex, models, blockstates, itemModels, dataFiles, specs, satReport } = buildAllAssets();
  const errors = [];
  let pngChecks = 0, elChecks = 0;

  // 1. SAT Zero-Clip Check across all generated models
  for (const r of satReport) {
    if (!r.ok) errors.push(`SAT FAIL ${r.modelName}: clips=${r.clips} minY=${r.minY} minX=${r.minX} oob=${r.oob} badAng=${r.badAng}`);
  }

  // 2. Verify all exported PNGs exist & are 16x16 valid PNGs
  for (const name of Object.keys(blockTex)) {
    const p = path.join(ASSETS, 'textures', 'block', `${name}.png`);
    if (!fs.existsSync(p)) { errors.push(`Missing block PNG: ${name}`); continue; }
    const img = decodePng(fs.readFileSync(p));
    if (img.w !== 16 || img.h !== 16) errors.push(`Bad size on block PNG ${name}: ${img.w}x${img.h}`);
    pngChecks++;
  }
  for (const name of Object.keys(itemTex)) {
    const p = path.join(ASSETS, 'textures', 'item', `${name}.png`);
    if (!fs.existsSync(p)) { errors.push(`Missing item PNG: ${name}`); continue; }
    const img = decodePng(fs.readFileSync(p));
    if (img.w !== 16 || img.h !== 16) errors.push(`Bad size on item PNG ${name}: ${img.w}x${img.h}`);
    pngChecks++;
  }

  // 3. Verify every model JSON on disk (bounds, angles, UVs, texture targets, composite children)
  for (const rel of Object.keys(models)) {
    const p = path.join(ASSETS, 'models', `${rel}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing model: ${rel}`); continue; }
    const j = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (j.textures) {
      for (const [k, v] of Object.entries(j.textures)) {
        if (typeof v !== 'string' || !v.startsWith(`${NS}:`)) continue;
        const tp = path.join(ASSETS, 'textures', `${v.slice(NS.length + 1)}.png`);
        if (!fs.existsSync(tp)) errors.push(`Model ${rel} references missing texture ${v}`);
      }
    }
    if (j.children) {
      for (const [ck, ch] of Object.entries(j.children)) {
        const cp = path.join(ASSETS, 'models', `${ch.parent.slice(NS.length + 1)}.json`);
        if (!fs.existsSync(cp)) errors.push(`Composite ${rel} missing child ${ch.parent}`);
      }
    }
    if (j.elements) {
      for (const el of j.elements) {
        elChecks++;
        for (let a = 0; a < 3; a++) {
          if (el.from[a] < -16 || el.to[a] > 32 || el.from[a] > el.to[a]) errors.push(`OOB element in ${rel}: ${JSON.stringify(el.from)}..${JSON.stringify(el.to)}`);
        }
        if (el.rotation && !LEGAL_ANGLES.includes(el.rotation.angle)) errors.push(`Illegal angle ${el.rotation.angle} in ${rel}`);
        for (const [fn, fd] of Object.entries(el.faces || {})) {
          if (fd.uv && fd.uv.some(u => u < 0 || u > 16)) errors.push(`Illegal UV in ${rel} ${fn}: ${JSON.stringify(fd.uv)}`);
        }
      }
    }
  }

  // 4. Verify all blockstates & item models point to real models
  for (const name of Object.keys(blockstates)) {
    const p = path.join(ASSETS, 'blockstates', `${name}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing blockstate: ${name}`); continue; }
    const j = JSON.parse(fs.readFileSync(p, 'utf8'));
    for (const [vk, val] of Object.entries(j.variants || {})) {
      const arr = Array.isArray(val) ? val : [val];
      for (const entry of arr) {
        const mp = path.join(ASSETS, 'models', `${entry.model.slice(NS.length + 1)}.json`);
        if (!fs.existsSync(mp)) errors.push(`Blockstate ${name}[${vk}] missing model ${entry.model}`);
      }
    }
  }
  for (const name of Object.keys(itemModels)) {
    const p = path.join(ASSETS, 'models', 'item', `${name}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing item model: ${name}`); continue; }
    const j = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (j.parent && j.parent.startsWith(`${NS}:`)) {
      const mp = path.join(ASSETS, 'models', `${j.parent.slice(NS.length + 1)}.json`);
      if (!fs.existsSync(mp)) errors.push(`Item model ${name} missing parent ${j.parent}`);
    }
    if (j.textures && j.textures.layer0 && j.textures.layer0.startsWith(`${NS}:`)) {
      const tp = path.join(ASSETS, 'textures', `${j.textures.layer0.slice(NS.length + 1)}.png`);
      if (!fs.existsSync(tp)) errors.push(`Item model ${name} missing texture ${j.textures.layer0}`);
    }
  }
  for (const rel of Object.keys(dataFiles)) if (!fs.existsSync(path.join(DATA, rel))) errors.push(`Missing data JSON: ${rel}`);
  for (const rel of Object.keys(specs)) if (!fs.existsSync(path.join(ASSETS, rel))) errors.push(`Missing spec JSON: ${rel}`);

  console.log(`VERIFY ${errors.length === 0 ? 'PASS' : 'FAIL'}: ${errors.length} errors (${pngChecks} PNGs, ${Object.keys(models).length} models, ${elChecks} MC 1.21.1 legal elements, ${satReport.length}/${satReport.length} SAT 0-clip!)`);
  errors.slice(0, 20).forEach(e => console.error('  ERROR:', e));
  process.exit(errors.length === 0 ? 0 : 1);
}

const cmd = process.argv[2] || 'verify';
if (cmd === 'game') cmdGame();
else if (cmd === 'verify') cmdVerify();
else { console.error('Usage: node tools/deadwood_flats_flora_export.js [game|verify]'); process.exit(1); }
