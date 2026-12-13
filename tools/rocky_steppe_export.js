#!/usr/bin/env node
/**
 * Drylands Biome #3 — Rocky Boulder Steppe (antcolonies:rocky_steppe)
 * Complete Deterministic Asset Exporter & Verifier
 *
 * Approved by user 2026-12-13 across 3 live 3D studio passes:
 *   - Pass 1 (rocky_steppe_studio.html): Option A · Sun-Warmed Granite (#AE926B grit, #9E9384 bedrock pavement,
 *     4 ragged fringes, & 4 new BoulderShape.java-compatible B1 sunken boulder specs: PAVEMENT_SHELF,
 *     SPLIT_CREVICE, SUN_LEDGE, TOR_STACK)
 *   - Pass 2 (corkwood_tree_studio.html): Option A · Copper & Olive Peel Corkwood (Commiphora)
 *     (all 6 lifecycle stages, all-around peeling bark w/ photosynthetic olive inner bark, zero pith holes,
 *     acacia_limb loader compatible, dried/bare/dead snags & fallen termite-food branches)
 *   - Pass 3 (rocky_steppe_plants_studio.html):
 *       * Savanna Aloe — Option A (Blue-Teal & Coral Torch), neoforge:composite 3D sculpted rosettes &
 *         candelabra torches (sprout, young, rosette, buds, flowering, spent x 5 forms incl. Flush Wall-Hugger)
 *       * Sansevieria — 5 stiff tiger-banded forms incl. Flush Wall-Hugger for boulder shade & crevices
 *       * Silver Bushman Grass — Row-Free 4-Plane Star tall & short leaning cream-silver plumes
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/rocky_steppe_export.js game
 *   node tools/rocky_steppe_export.js verify
 */
'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');
const DATA = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'data', 'antcolonies');
const NS = 'antcolonies';

const PAL = {
  // Pass 1 · Option A Sun-Warmed Granite
  steppeGrit: '#AE926B', steppePebbleA: '#C7B496', steppePebbleB: '#8E795B',
  pavement: '#9E9384', paveCrack: '#84745D', paveSand: '#B79C74',
  lichenOrg: '#C97A3A', lichenSage: '#8F9B6B',
  // Pass 2 · Option A Copper & Olive Peel Corkwood
  corkOuter: '#B87846', corkHi: '#D39763', corkDark: '#7C4B28',
  corkPeel: '#E3C396', corkInner: '#7A844B', corkInnerHi: '#939E5C',
  corkAncient: '#A96B3D', corkFissure: '#623B1F',
  corkDeadBase: '#C8B9A3', corkDeadHi: '#DFD4C2', corkDeadDark: '#8F806C', corkDeadCrack: '#6E6050',
  corkSilverBase: '#D6CEC2', corkSilverHi: '#E8E2D8', corkSilverDark: '#9A9184',
  corkCharBase: '#3A322C', corkCharHi: '#52473E', corkCharDark: '#231E1A',
  corkLeafDeep: '#4B5E2A', corkLeafMid: '#667B3D', corkLeafLit: '#82994F',
  corkLeafDry: '#9B9448', corkLeafDryDark: '#787135',
  corkScorchDeep: '#59421E', corkScorchMid: '#8A672D', corkScorchLit: '#AE8840',
  corkPlankBase: '#C79361', corkPlankHi: '#D8A979', corkPlankShadow: '#A77446',
  corkRingLight: '#D8B58A', corkRingMid: '#BA9064', corkRingDark: '#8F6842',
  // Pass 3 · Option A Savanna Aloe (Blue-Teal & Coral Torch)
  aloeMid: '#4A7D6D', aloeDark: '#355F52', aloeHi: '#6AA08E', aloeTooth: '#D98936', aloeTip: '#8B4D36',
  aloeStalk: '#6C7D46', aloeTorchBot: '#D63D1C', aloeTorchMid: '#F06A22', aloeTorchTop: '#FBB738',
  aloeBud: '#A84824', aloeSpent: '#5E4B3B', aloeSpentDark: '#3D2F26',
  // Pass 3 · Sansevieria
  sansDark: '#26543E', sansMid: '#396F54', sansBand: '#9BB8A0', sansEdge: '#CED188',
  // Pass 3 · Silver Bushman Grass
  silverRamp: ['#8D7E5D', '#A79979', '#C0B396', '#D7CCB4', '#EAE2D0', '#F7F2E6']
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
// Minimal zero-dependency PNG encoder & decoder (RGBA 8-bit)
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
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      const si = y * (1 + w * bpp) + 1 + x * bpp, di = (y * w + x) * 4;
      rgba[di] = raw[si]; rgba[di+1] = raw[si+1]; rgba[di+2] = raw[si+2]; rgba[di+3] = bpp === 4 ? raw[si+3] : 255;
    }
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

// =============================================================================
// 1. TEXTURES (All 16x16 Crisp Minecraft Pixel Art — RGB Edge-Bled where Cutout!)
// =============================================================================
function buildAllTextures() {
  const blockTex = {};
  const itemTex = {};

  // --- PASS 1: Option A Sun-Warmed Granite Ground ---
  const grit = newTex();
  const gBase = hexRgb(PAL.steppeGrit), gPA = hexRgb(PAL.steppePebbleA), gPB = hexRgb(PAL.steppePebbleB);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    let c = mulRgb(gBase, LUM_SOIL[y*16+x]);
    const h = hash2(x, y, 301);
    if (h > 0.90) c = mixRgb(c, gPA, 0.58);
    else if (h < 0.08) c = mixRgb(c, gPB, 0.52);
    setPx(grit, x, y, c[0], c[1], c[2], 255);
  }
  blockTex['steppe_grit'] = grit;

  function makePavement(withLichen) {
    const t = newTex();
    const base = hexRgb(PAL.pavement), crack = hexRgb(PAL.paveCrack), sand = hexRgb(PAL.paveSand);
    const org = hexRgb(PAL.lichenOrg), sage = hexRgb(PAL.lichenSage);
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      let c = mulRgb(base, LUM_STONE[y*16+x]);
      const dA = Math.abs((x * 1.15 - y * 0.85) - 3.2), dB = Math.abs((x * 0.65 + y * 1.05) - 15.8);
      if (dA < 0.52 || (dB < 0.45 && x > 5)) c = mixRgb(c, crack, 0.62);
      else if (dA < 1.05 && hash2(x, y, 71) > 0.45) c = mixRgb(c, sand, 0.48);
      if (withLichen) {
        if (Math.hypot(x - 4.5, y - 4.2) < 2.4 && hash2(x, y, 19) > 0.25) c = mixRgb(c, org, 0.55);
        if (Math.hypot(x - 12.2, y - 11.4) < 2.2 && hash2(x, y, 29) > 0.30) c = mixRgb(c, sage, 0.52);
      }
      setPx(t, x, y, c[0], c[1], c[2], 255);
    }
    return t;
  }
  blockTex['bedrock_pavement'] = makePavement(false);
  blockTex['bedrock_pavement_lichen'] = makePavement(true);

  // 4 Ragged Ground Fringes (0,1,2 edge variants + c corner, matching GroundEdgeModel!)
  for (const tag of ['0', '1', '2', 'c']) {
    const f = newTex();
    const seed = tag === 'c' ? 499 : 401 + parseInt(tag, 10) * 19;
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      let on = false;
      if (tag === 'c') {
        const d = Math.hypot(x, y);
        on = d < 3.6 || (d < 5.0 && hash2(x, y, seed) > 0.48);
      } else {
        const reach = 2 + Math.floor(hash2(x, 1, seed) * 4.2);
        on = y < reach || (y === reach && hash2(x, y, seed + 5) > 0.45);
      }
      const c = mulRgb(gBase, LUM_SOIL[y*16+x]);
      if (on) setPx(f, x, y, c[0], c[1], c[2], 255);
    }
    edgeBleed(f);
    blockTex[`ground_fringe_steppe_${tag}`] = f;
  }

  // --- PASS 2: Option A Copper & Olive Peel Corkwood (16 Textures) ---
  const bOut = hexRgb(PAL.corkOuter), bHi = hexRgb(PAL.corkHi), bDark = hexRgb(PAL.corkDark);
  const bPeel = hexRgb(PAL.corkPeel), bIn = hexRgb(PAL.corkInner), bInHi = hexRgb(PAL.corkInnerHi);
  const bAnc = hexRgb(PAL.corkAncient), bFis = hexRgb(PAL.corkFissure);
  const dBase = hexRgb(PAL.corkDeadBase), dHi = hexRgb(PAL.corkDeadHi), dDark = hexRgb(PAL.corkDeadDark), dCrack = hexRgb(PAL.corkDeadCrack);
  const sBase = hexRgb(PAL.corkSilverBase), sHi = hexRgb(PAL.corkSilverHi), sDark = hexRgb(PAL.corkSilverDark);
  const chBase = hexRgb(PAL.corkCharBase), chHi = hexRgb(PAL.corkCharHi), chDark = hexRgb(PAL.corkCharDark);

  const cBark = newTex(), cBarkTop = newTex(), cTwig = newTex(), cAnc = newTex(), cLogTop = newTex();
  const cDead = newTex(), cDeadTop = newTex(), cSilver = newTex(), cChar = newTex(), cDeadChar = newTex(), cPlanks = newTex();
  const rL = hexRgb(PAL.corkRingLight), rM = hexRgb(PAL.corkRingMid), rD = hexRgb(PAL.corkRingDark);
  const plB = hexRgb(PAL.corkPlankBase), plH = hexRgb(PAL.corkPlankHi), plS = hexRgb(PAL.corkPlankShadow);

  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    // Living peeling bark
    let c = mulRgb(bOut, 0.90 + Math.sin(x * 0.45 + y * 0.15) * 0.06 + (hash2(x, y, 801) - 0.5) * 0.14);
    if (x % 6 === 1 && hash2(x, y, 803) > 0.45) c = mixRgb(c, bHi, 0.48);
    if (y >= 2 && y <= 4 && x >= 1 && x <= 7) c = y === 2 ? bPeel : (y === 3 ? ((x === 1 || x === 7) ? bPeel : (x % 2 ? bInHi : bIn)) : bDark);
    else if (y >= 8 && y <= 10 && x >= 8 && x <= 14) c = y === 8 ? bPeel : (y === 9 ? ((x === 8 || x === 14) ? bPeel : (x % 2 ? bIn : bInHi)) : bDark);
    else if (y >= 13 && y <= 14 && x >= 3 && x <= 8) c = y === 13 ? bPeel : bIn;
    else if ((y === 6 && x >= 10 && x <= 13) || (y === 12 && x <= 3)) c = mixRgb(c, bDark, 0.55);
    setPx(cBark, x, y, c[0], c[1], c[2], 255);

    // Twig bark (more olive inner bark showing on thin branches!)
    let tw = mulRgb(bOut, 0.92 + (hash2(x, y, 809) - 0.5) * 0.14);
    if ((y === 4 || y === 11) && x >= 2 && x <= 13) tw = bPeel;
    else if ((y === 5 || y === 12) && x >= 3 && x <= 12) tw = bIn;
    setPx(cTwig, x, y, tw[0], tw[1], tw[2], 255);

    // All-around continuous bark top (zero pith holes!)
    let ct = mulRgb(bOut, 0.92 + (hash2(x, y, 811) - 0.5) * 0.16);
    if (Math.hypot(x - 6, y - 5) < 2.3) ct = bIn;
    else if (Math.hypot(x - 6, y - 5) < 3.1 && y < 6) ct = bPeel;
    else if (Math.hypot(x - 11, y - 11) < 2.0) ct = bInHi;
    else if (Math.hypot(x - 11, y - 11) < 2.8 && x > 10) ct = bPeel;
    setPx(cBarkTop, x, y, ct[0], ct[1], ct[2], 255);

    // Ancient swollen bark
    let ca = mulRgb(bAnc, 0.88 + (hash2(x, y, 821) - 0.5) * 0.18);
    if ((x === 3 || x === 11) && hash2(x, y, 823) > 0.25) ca = bFis;
    else if ((x === 4 || x === 12) && y > 3 && y < 12) ca = mixRgb(ca, bHi, 0.45);
    if (y === 5 && x >= 5 && x <= 10) ca = bPeel;
    else if (y === 6 && x >= 5 && x <= 10) ca = bIn;
    else if (y === 7 && x >= 6 && x <= 9) ca = bFis;
    setPx(cAnc, x, y, ca[0], ca[1], ca[2], 255);

    // Cut log top
    const dist = Math.hypot(x - 7.5, y - 7.5);
    let cl = dist > 6.6 ? bOut : (dist > 5.8 ? bIn : (Math.floor(dist) % 2 === 0 ? rL : (dist < 2.0 ? rD : rM)));
    setPx(cLogTop, x, y, cl[0], cl[1], cl[2], 255);

    // Dead bleached bronze-silver bark + top + silver + charred
    let cd = mulRgb(dBase, 0.92 + (hash2(x, y, 831) - 0.5) * 0.18);
    if ((x === 4 || x === 12) && hash2(x, y, 833) > 0.25) cd = dCrack;
    else if ((x === 5 || x === 13) && hash2(x, y, 835) > 0.35) cd = dHi;
    else if (y % 5 === 2 && hash2(x, y, 837) > 0.65) cd = dDark;
    setPx(cDead, x, y, cd[0], cd[1], cd[2], 255);

    let cdt = mulRgb(dBase, 0.90 + (hash2(x, y, 841) - 0.5) * 0.20);
    if (Math.abs(x - y) < 1.2 && x > 3 && x < 12) cdt = dCrack;
    else if (hash2(x, y, 843) > 0.72) cdt = dHi;
    setPx(cDeadTop, x, y, cdt[0], cdt[1], cdt[2], 255);

    let cs = mulRgb(sBase, 0.92 + (hash2(x, y, 845) - 0.5) * 0.16);
    if ((x === 6 || x === 14) && hash2(x, y, 847) > 0.3) cs = sDark;
    else if (hash2(x, y, 849) > 0.72) cs = sHi;
    setPx(cSilver, x, y, cs[0], cs[1], cs[2], 255);

    let ch = mulRgb(chBase, 0.88 + (hash2(x, y, 851) - 0.5) * 0.22);
    if (hash2(x, y, 853) < 0.22) ch = chDark; else if (hash2(x, y, 855) > 0.82) ch = chHi;
    setPx(cChar, x, y, ch[0], ch[1], ch[2], 255);
    setPx(cDeadChar, x, y, clamp255(ch[0] + 10), clamp255(ch[1] + 9), clamp255(ch[2] + 8), 255);

    // Planks
    let pl = mulRgb(plB, 0.95 + (hash2(x, y, 857) - 0.5) * 0.10);
    if (y % 4 === 0) pl = plS; else if (y % 4 === 1) pl = mixRgb(pl, plH, 0.45);
    if ((y < 4 && x === 6) || (y >= 4 && y < 8 && x === 13) || (y >= 8 && y < 12 && x === 3) || (y >= 12 && x === 10)) pl = plS;
    setPx(cPlanks, x, y, pl[0], pl[1], pl[2], 255);
  }

  // Corkwood Leaves (normal, drying, shade, scorched) + Seedling
  const cLeaf = newTex(), cLeafDry = newTex(), cLeafShade = newTex(), cLeafScorch = newTex(), cSeed = newTex();
  const lD = hexRgb(PAL.corkLeafDeep), lM = hexRgb(PAL.corkLeafMid), lL = hexRgb(PAL.corkLeafLit);
  const lDr = hexRgb(PAL.corkLeafDry), lDrD = hexRgb(PAL.corkLeafDryDark);
  const scD = hexRgb(PAL.corkScorchDeep), scM = hexRgb(PAL.corkScorchMid), scL = hexRgb(PAL.corkScorchLit);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const h = hash2(x, y, 861), cl = Math.sin(x * 0.85) * Math.cos(y * 0.85);
    if ((cl > -0.25 && h > 0.26) || h > 0.68) {
      const c = h > 0.74 ? lL : (h < 0.38 ? lD : lM);
      setPx(cLeaf, x, y, c[0], c[1], c[2], 255);
      const cs = mulRgb(c, 0.82); setPx(cLeafShade, x, y, cs[0], cs[1], cs[2], 255);
      const sc = h > 0.72 ? scL : (h < 0.38 ? scD : scM); setPx(cLeafScorch, x, y, sc[0], sc[1], sc[2], 255);
    }
    if ((cl > 0.02 && h > 0.40) || h > 0.78) {
      const cd = h > 0.56 ? lDr : (h < 0.32 ? lDrD : lM);
      setPx(cLeafDry, x, y, cd[0], cd[1], cd[2], 255);
    }
    // Seedling sprite (stout swollen peeling baby stem + tiny olive crown!)
    const stemW = y > 11 ? 2.1 : (y > 7 ? 1.4 : 0.0);
    const stemCx = 8.0 + (15 - y) * 0.14;
    if (y >= 7 && Math.abs(x - stemCx) <= stemW) {
      const sc = y === 10 ? bPeel : (y === 11 ? bIn : bOut);
      setPx(cSeed, x, y, sc[0], sc[1], sc[2], 255);
    } else if (y >= 2 && y <= 8 && Math.hypot(x - 9.2, y - 5.2) < 4.2 && hash2(x, y, 871) > 0.28) {
      const lc = y < 5 ? lL : lM; setPx(cSeed, x, y, lc[0], lc[1], lc[2], 255);
    }
  }
  [cLeaf, cLeafDry, cLeafShade, cLeafScorch, cSeed].forEach(t => edgeBleed(t));

  Object.assign(blockTex, {
    corkwood_bark: cBark, corkwood_bark_top: cBarkTop, corkwood_log_top: cLogTop,
    corkwood_bark_ancient: cAnc, corkwood_twig_bark: cTwig, corkwood_bark_charred: cChar,
    corkwood_dead_bark: cDead, corkwood_dead_bark_top: cDeadTop, corkwood_dead_silver: cSilver,
    corkwood_dead_charred: cDeadChar, corkwood_leaves: cLeaf, corkwood_leaves_drying: cLeafDry,
    corkwood_leaves_shade: cLeafShade, corkwood_leaves_scorched: cLeafScorch,
    corkwood_seedling: cSeed, corkwood_planks: cPlanks
  });

  // --- PASS 3: Savanna Aloe (Option A), Sansevieria & Silver Bushman Grass ---
  const alLeaf = newTex(), alStalk = newTex(), alTorch = newTex(), alBud = newTex(), alSpent = newTex();
  const alM = hexRgb(PAL.aloeMid), alD = hexRgb(PAL.aloeDark), alH = hexRgb(PAL.aloeHi), alT = hexRgb(PAL.aloeTooth), alTip = hexRgb(PAL.aloeTip);
  const atB = hexRgb(PAL.aloeTorchBot), atM = hexRgb(PAL.aloeTorchMid), atT = hexRgb(PAL.aloeTorchTop);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const edgeD = Math.min(x, 15 - x);
    let c = edgeD < 2 ? alD : (Math.abs(x - 7.5) < 2.5 ? alH : alM);
    c = mulRgb(c, 0.94 + (hash2(x, y, 901) - 0.5) * 0.12);
    if (y < 3) c = mixRgb(c, alTip, (3 - y) * 0.28);
    if (edgeD === 0 && (y % 4 === 1 || y % 4 === 2)) c = alT;
    setPx(alLeaf, x, y, c[0], c[1], c[2], 255);

    const st = mulRgb(hexRgb(PAL.aloeStalk), 0.92 + (hash2(x, y, 911) - 0.5) * 0.14);
    setPx(alStalk, x, y, st[0], st[1], st[2], 255);

    const tg = y / 15;
    let tc = tg < 0.35 ? mixRgb(atT, atM, tg / 0.35) : mixRgb(atM, atB, (tg - 0.35) / 0.65);
    tc = mulRgb(tc, (y % 2 === 0 ? 1.07 : 0.88) * (x % 3 === 0 ? 0.94 : 1.04));
    setPx(alTorch, x, y, tc[0], tc[1], tc[2], 255);

    const bd = mulRgb(hexRgb(PAL.aloeBud), y < 5 ? 1.15 : 0.92);
    setPx(alBud, x, y, bd[0], bd[1], bd[2], 255);
    const sp = mulRgb(hexRgb(PAL.aloeSpent), (x + y) % 2 ? 0.92 : 1.06);
    setPx(alSpent, x, y, sp[0], sp[1], sp[2], 255);
  }
  blockTex['savanna_aloe_leaf'] = alLeaf;
  blockTex['savanna_aloe_stalk'] = alStalk;
  blockTex['savanna_aloe_torch'] = alTorch;
  blockTex['savanna_aloe_bud'] = alBud;
  blockTex['savanna_aloe_spent'] = alSpent;

  // Sansevieria tiger-banded blade (RGBA edge-bled)
  const sans = newTex();
  const sD = hexRgb(PAL.sansDark), sM = hexRgb(PAL.sansMid), sB = hexRgb(PAL.sansBand), sE = hexRgb(PAL.sansEdge);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const hw = y < 4 ? 1.2 + y * 1.1 : 5.2, dist = Math.abs(x - 7.5);
    if (dist <= hw) {
      const wave = Math.sin(y * 1.45 + Math.sin(x * 0.7) * 0.65);
      let c = wave > 0.28 ? sB : (wave < -0.35 ? sD : sM);
      if (dist > hw - 1.0) c = mixRgb(c, sE, 0.72);
      setPx(sans, x, y, c[0], c[1], c[2], 255);
    }
  }
  edgeBleed(sans);
  blockTex['sansevieria_blade'] = sans;

  // Silver Bushman Grass (2 tall + 2 short sprites, RGBA edge-bled)
  const SILVER_SPRITES = {
    silver_bushman_grass_tall_0: [
      '..........5555..','.........45554..','...555..44543...','..45554.3432....',
      '..44543.332..555','...332..22..4554','...221..21..443.','...211..11..32..',
      '..2111.111.221..','..1101.101.110..','..10010001010...','...000000000....',
      '...00000000.....','....00.000......','....0...0.......','................'
    ],
    silver_bushman_grass_tall_1: [
      '.....5555.......','....45554...555.','....44543..45554','..55.3432..44543',
      '.4554.322...332.','..443.221...221.','...32.211..211..','...221111..110..',
      '...1101101.101..','...1000100100...','....000000000...','....00000000....',
      '.....00.000.....','.....0...0......','................','................'
    ],
    silver_bushman_grass_short_0: [
      '................','................','................','................',
      '................','.........454....','....45..343.....','...343..232.45..',
      '...232..212.34..','..2121.111..22..','..110110101.11..','...1000100010...',
      '...000000000....','....000.000.....','....00...0......','................'
    ],
    silver_bushman_grass_short_1: [
      '................','................','................','................',
      '................','.....454........','....343...45....','..45.232.343....',
      '..34.212.232....','..22.111.2121...','..11.10110110...','...100010001....',
      '....00000000....','.....000.00.....','......0...0.....','................'
    ]
  };
  const sRamp = PAL.silverRamp.map(hexRgb);
  for (const [k, rows] of Object.entries(SILVER_SPRITES)) {
    const t = newTex();
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const ch = rows[y][x];
      if (ch !== '.') { const c = sRamp[parseInt(ch, 10)]; setPx(t, x, y, c[0], c[1], c[2], 255); }
    }
    edgeBleed(t);
    blockTex[k] = t;
  }

  // Crisp 16x16 Item Icons for Aloe, Aloe Seeds, Sansevieria & Rhizome
  const aloeIcon = newTex(), sansIcon = newTex();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    // Aloe torch + rosette icon
    if (y >= 1 && y <= 6 && Math.abs(x - 8) <= (y < 3 ? 1 : 2)) {
      const c = y < 3 ? atT : (y < 5 ? atM : atB); setPx(aloeIcon, x, y, c[0], c[1], c[2], 255);
    } else if (y >= 7 && y <= 12 && x === 8) {
      setPx(aloeIcon, x, y, ...hexRgb(PAL.aloeStalk), 255);
    } else if (y >= 9 && y <= 14 && Math.abs(x - 8) <= (y - 7)) {
      const c = Math.abs(x - 8) === (y - 7) && y % 2 === 0 ? alT : (Math.abs(x - 8) < 2 ? alH : alM);
      setPx(aloeIcon, x, y, c[0], c[1], c[2], 255);
    }
    // Sansevieria fan icon
    for (const [bx, bh] of [[4, 10], [8, 13], [12, 9]]) {
      if (y >= 15 - bh && y <= 14 && Math.abs(x - bx) <= 1) {
        const c = (y % 3 === 0) ? sB : ((x === bx) ? sM : sD);
        setPx(sansIcon, x, y, c[0], c[1], c[2], 255);
      }
    }
  }
  edgeBleed(aloeIcon); edgeBleed(sansIcon);
  itemTex['savanna_aloe'] = aloeIcon;
  itemTex['sansevieria'] = sansIcon;

  return { blockTex, itemTex };
}

// =============================================================================
// 2. MODELS, BLOCKSTATES & METADATA (100% MC 1.21.1 Legal + neoforge:composite!)
// =============================================================================
function makeRootStepModel(step, barkTex, topTex) {
  const h = step === 1 ? 6 : (step === 2 ? 11 : 16);
  const inset = step === 1 ? 3 : (step === 2 ? 2 : 1);
  return {
    parent: 'minecraft:block/block',
    textures: { side: barkTex, top: topTex, particle: barkTex },
    elements: [{
      from: [inset, 0, inset], to: [16 - inset, h, 16 - inset],
      faces: {
        up:    { texture: '#top',  uv: [inset, inset, 16 - inset, 16 - inset] },
        down:  { texture: '#top',  uv: [inset, inset, 16 - inset, 16 - inset] },
        north: { texture: '#side', uv: [inset, 16 - h, 16 - inset, 16] },
        south: { texture: '#side', uv: [inset, 16 - h, 16 - inset, 16] },
        east:  { texture: '#side', uv: [inset, 16 - h, 16 - inset, 16] },
        west:  { texture: '#side', uv: [inset, 16 - h, 16 - inset, 16] }
      }
    }]
  };
}

function makeFallenBranchModel(variant) {
  const tex = `${NS}:block/corkwood_dead_bark`, top = `${NS}:block/corkwood_dead_bark_top`;
  const elems = variant === 0 ? [
    { from: [2, 0, 6], to: [14, 3, 10], rotation: { origin: [8, 1.5, 8], axis: 'y', angle: 22.5 }, faces: allFaces('#side', '#top') },
    { from: [8, 1, 8], to: [13, 3.5, 13], rotation: { origin: [10, 2, 10], axis: 'y', angle: -22.5 }, faces: allFaces('#side', '#top') }
  ] : [
    { from: [1, 0, 5], to: [15, 3.5, 9], rotation: { origin: [8, 1.75, 7], axis: 'y', angle: -22.5 }, faces: allFaces('#side', '#top') },
    { from: [4, 0.5, 8], to: [9, 3, 14], rotation: { origin: [6, 1.5, 10], axis: 'y', angle: 22.5 }, faces: allFaces('#side', '#top') }
  ];
  return { parent: 'minecraft:block/block', textures: { side: tex, top, particle: tex }, elements: elems };
}

function allFaces(side, top) {
  return {
    up: { texture: top, uv: [2, 2, 14, 14] }, down: { texture: top, uv: [2, 2, 14, 14] },
    north: { texture: side, uv: [2, 12, 14, 16] }, south: { texture: side, uv: [2, 12, 14, 16] },
    east: { texture: side, uv: [2, 12, 14, 16] }, west: { texture: side, uv: [2, 12, 14, 16] }
  };
}

function fullBoxFaces(tex) {
  return {
    up: { texture: tex, uv: [0, 0, 16, 16] }, down: { texture: tex, uv: [0, 0, 16, 16] },
    north: { texture: tex, uv: [0, 0, 16, 16] }, south: { texture: tex, uv: [0, 0, 16, 16] },
    east: { texture: tex, uv: [0, 0, 16, 16] }, west: { texture: tex, uv: [0, 0, 16, 16] }
  };
}

// Helper: build legal MC 1.21.1 sculpted Aloe composite model (elements strictly in [-16..32], angles in {-45,-22.5,0,22.5,45})
function makeAloeComposite(stage, formIdx) {
  const isWall = (formIdx === 4);
  const parts = {};
  const angles = isWall ? [-45, -22.5, 0, 22.5, 45] : [0, 45, 90, 135, 180, 225, 270, 315];
  const ox = isWall ? 4.2 : 8.0; // Flush back near x=0.8..1.2 (wall at x=0 => back_x >= -7.2 px!)
  const sc = stage === 'sprout' ? 0.42 : (stage === 'young' ? 0.68 : (0.92 + (formIdx % 3) * 0.08));

  // Outer & inner thick 3D succulent leaves
  const leafList = stage === 'sprout' ? [0, 90, 180, 270] : angles;
  leafList.forEach((deg, i) => {
    const rad = (deg * Math.PI) / 180;
    const len = 7.2 * sc, wid = 2.4 * sc, thick = 1.3 * sc;
    const cx = ox + Math.cos(rad) * 1.4 * sc;
    const cz = 8.0 + Math.sin(rad) * 1.4 * sc;
    const pitch = stage === 'sprout' ? 22.5 : (i % 2 === 0 ? 45 : 22.5);
    const rotAxis = (Math.abs(Math.cos(rad)) >= Math.abs(Math.sin(rad))) ? 'z' : 'x';
    const rotSign = rotAxis === 'z' ? (Math.cos(rad) >= 0 ? -1 : 1) : (Math.sin(rad) >= 0 ? 1 : -1);
    const elems = [
      {
        from: [round2(cx - wid * 0.5), 0.2, round2(cz - thick * 0.5)],
        to:   [round2(cx + wid * 0.5), round2(0.2 + len * 0.65), round2(cz + thick * 0.5)],
        rotation: { origin: [round2(cx), 0.2, round2(cz)], axis: rotAxis, angle: rotSign * pitch },
        faces: fullBoxFaces('#leaf')
      },
      {
        from: [round2(cx - wid * 0.30), round2(0.2 + len * 0.55), round2(cz - thick * 0.32)],
        to:   [round2(cx + wid * 0.30), round2(0.2 + len * 1.05), round2(cz + thick * 0.32)],
        rotation: { origin: [round2(cx), 0.2, round2(cz)], axis: rotAxis, angle: rotSign * (pitch === 45 ? 22.5 : 0) },
        faces: fullBoxFaces('#leaf')
      }
    ];
    parts[`leaf_${i}`] = {
      render_type: 'minecraft:cutout_mipped',
      textures: { leaf: `${NS}:block/savanna_aloe_leaf`, particle: `${NS}:block/savanna_aloe_leaf` },
      elements: elems
    };
  });

  // Stalk + blazing candelabra torch for buds / flowering / spent
  if (stage === 'buds' || stage === 'flowering' || stage === 'spent') {
    const stalkTex = stage === 'spent' ? `${NS}:block/savanna_aloe_spent` : `${NS}:block/savanna_aloe_stalk`;
    const headTex = stage === 'spent' ? `${NS}:block/savanna_aloe_spent` : (stage === 'buds' ? `${NS}:block/savanna_aloe_bud` : `${NS}:block/savanna_aloe_torch`);
    const stalkTop = stage === 'buds' ? 18.0 : 21.5;
    const torchTop = stage === 'buds' ? 23.0 : 29.5;
    const lean = isWall ? -22.5 : 0;
    const stalkElems = [
      {
        from: [round2(ox - 0.7), 1.5, 7.3], to: [round2(ox + 0.7), stalkTop, 8.7],
        ...(lean ? { rotation: { origin: [round2(ox), 1.5, 8.0], axis: 'z', angle: lean } } : {}),
        faces: fullBoxFaces('#stalk')
      },
      {
        from: [round2(ox - 1.5), round2(stalkTop - 1.0), 6.5], to: [round2(ox + 1.5), round2(torchTop - 2.5), 9.5],
        faces: fullBoxFaces('#head')
      },
      {
        from: [round2(ox - 1.0), round2(torchTop - 2.5), 7.0], to: [round2(ox + 1.0), torchTop, 9.0],
        faces: fullBoxFaces('#head')
      }
    ];
    if (stage === 'flowering' || stage === 'spent') {
      // Side candelabra branches
      stalkElems.push(
        { from: [round2(ox + 0.5), 12.5, 7.5], to: [round2(ox + 4.2), 13.7, 8.5], rotation: { origin: [round2(ox + 0.5), 13.0, 8.0], axis: 'z', angle: 22.5 }, faces: fullBoxFaces('#stalk') },
        { from: [round2(ox + 3.0), 14.2, 6.9], to: [round2(ox + 5.2), 21.8, 9.1], faces: fullBoxFaces('#head') },
        { from: [round2(ox - 4.2), 14.0, 7.5], to: [round2(ox - 0.5), 15.2, 8.5], rotation: { origin: [round2(ox - 0.5), 14.5, 8.0], axis: 'z', angle: -22.5 }, faces: fullBoxFaces('#stalk') },
        { from: [round2(ox - 5.0), 15.5, 6.9], to: [round2(ox - 2.8), 22.8, 9.1], faces: fullBoxFaces('#head') }
      );
    }
    parts['torch'] = {
      render_type: 'minecraft:cutout_mipped',
      textures: { stalk: stalkTex, head: headTex, particle: `${NS}:block/savanna_aloe_leaf` },
      elements: stalkElems
    };
  }

  return {
    loader: 'neoforge:composite',
    render_type: 'minecraft:cutout_mipped',
    textures: { particle: `${NS}:block/savanna_aloe_leaf` },
    children: parts
  };
}

// Helper: build legal MC 1.21.1 sculpted Sansevieria composite model (5 forms incl. Wall-Hugger!)
function makeSansevieriaComposite(size, formIdx) {
  const isWall = (size === 'grown' && formIdx === 4);
  const fanOffsets = size === 'sprout' ? [[8.0, 8.0, 0.45]]
    : size === 'young' ? [[8.0, 8.0, 0.72]]
    : formIdx === 0 ? [[8.0, 8.0, 1.0]]
    : formIdx === 1 ? [[5.6, 7.2, 0.96], [10.4, 8.8, 0.86]]
    : formIdx === 2 ? [[5.0, 6.8, 0.98], [10.8, 7.2, 0.90], [8.0, 11.2, 0.80]]
    : formIdx === 3 ? [[6.2, 7.8, 1.04], [9.8, 8.6, 0.90]]
    : [[3.4, 7.2, 0.96], [4.8, 9.8, 0.84]]; // Wall-Hugger flush near x=0 wall, leaning into +X!

  const children = {};
  fanOffsets.forEach(([fx, fz, fsc], fi) => {
    const elems = [];
    const blades = size === 'sprout' ? 3 : 5;
    for (let i = 0; i < blades; i++) {
      const h = round2((10.5 + (i % 3) * 2.6) * fsc);
      const w = round2(3.4 * fsc);
      const angY = isWall ? ((i - 2) * 22.5) : ((i % 2 === 0 ? 45 : -45) * (i < 2 ? 1 : 0.5));
      const bx = round2(fx + ((i % 3) - 1) * 1.1 * fsc);
      const bz = round2(fz + (Math.floor(i / 3) - 0.5) * 1.2 * fsc);
      elems.push({
        from: [round2(bx - w * 0.5), 0, bz], to: [round2(bx + w * 0.5), h, round2(bz + 0.01)],
        shade: false,
        rotation: { origin: [bx, 0, bz], axis: 'y', angle: angY === 0 ? 0 : (angY > 22.5 ? 45 : angY < -22.5 ? -45 : (angY > 0 ? 22.5 : -22.5)) },
        faces: { north: { texture: '#blade', uv: [0, 0, 16, 16] }, south: { texture: '#blade', uv: [0, 0, 16, 16] } }
      });
    }
    children[`fan_${fi}`] = {
      render_type: 'minecraft:cutout_mipped',
      textures: { blade: `${NS}:block/sansevieria_blade`, particle: `${NS}:block/sansevieria_blade` },
      elements: elems
    };
  });

  return {
    loader: 'neoforge:composite',
    render_type: 'minecraft:cutout_mipped',
    textures: { particle: `${NS}:block/sansevieria_blade` },
    children
  };
}

function round2(n) { return Math.round(n * 100) / 100; }

function buildAllModelsAndStates() {
  const blockModels = {};
  const itemModels = {};
  const blockstates = {};

  // --- PASS 1: Option A Granite Ground ---
  blockModels['steppe_grit'] = { parent: 'minecraft:block/cube_all', render_type: 'minecraft:cutout_mipped', textures: { all: `${NS}:block/steppe_grit` } };
  blockstates['steppe_grit'] = {
    variants: {
      '': [
        { model: `${NS}:block/steppe_grit` },
        { model: `${NS}:block/steppe_grit`, y: 90 },
        { model: `${NS}:block/steppe_grit`, y: 180 },
        { model: `${NS}:block/steppe_grit`, y: 270 }
      ]
    }
  };
  itemModels['steppe_grit'] = { parent: `${NS}:block/steppe_grit` };

  blockModels['bedrock_pavement'] = { parent: 'minecraft:block/cube_all', render_type: 'minecraft:cutout_mipped', textures: { all: `${NS}:block/bedrock_pavement` } };
  blockModels['bedrock_pavement_lichen'] = { parent: 'minecraft:block/cube_all', render_type: 'minecraft:cutout_mipped', textures: { all: `${NS}:block/bedrock_pavement_lichen` } };
  blockstates['bedrock_pavement'] = {
    variants: {
      'lichen=false': [
        { model: `${NS}:block/bedrock_pavement` },
        { model: `${NS}:block/bedrock_pavement`, y: 90 },
        { model: `${NS}:block/bedrock_pavement`, y: 180 },
        { model: `${NS}:block/bedrock_pavement`, y: 270 }
      ],
      'lichen=true': [
        { model: `${NS}:block/bedrock_pavement_lichen` },
        { model: `${NS}:block/bedrock_pavement_lichen`, y: 90 },
        { model: `${NS}:block/bedrock_pavement_lichen`, y: 180 },
        { model: `${NS}:block/bedrock_pavement_lichen`, y: 270 }
      ]
    }
  };
  itemModels['bedrock_pavement'] = { parent: `${NS}:block/bedrock_pavement` };

  // --- PASS 2: Option A Corkwood Tree Blocks (Shepherd's Tree / Acacia V2 parity!) ---
  blockModels['corkwood_log'] = { parent: 'minecraft:block/cube_column', textures: { end: `${NS}:block/corkwood_log_top`, side: `${NS}:block/corkwood_bark` } };
  blockModels['corkwood_log_horizontal'] = { parent: 'minecraft:block/cube_column_horizontal', textures: { end: `${NS}:block/corkwood_log_top`, side: `${NS}:block/corkwood_bark` } };
  blockstates['corkwood_log'] = {
    variants: {
      'axis=y': { model: `${NS}:block/corkwood_log` },
      'axis=z': { model: `${NS}:block/corkwood_log_horizontal`, x: 90 },
      'axis=x': { model: `${NS}:block/corkwood_log_horizontal`, x: 90, y: 90 }
    }
  };
  itemModels['corkwood_log'] = { parent: `${NS}:block/corkwood_log` };

  blockModels['corkwood_wood'] = { parent: 'minecraft:block/cube_column', textures: { end: `${NS}:block/corkwood_bark_top`, side: `${NS}:block/corkwood_bark` } };
  blockModels['corkwood_wood_ancient'] = { parent: 'minecraft:block/cube_column', textures: { end: `${NS}:block/corkwood_bark_top`, side: `${NS}:block/corkwood_bark_ancient` } };
  blockstates['corkwood_wood'] = {
    variants: { 'ancient=false': { model: `${NS}:block/corkwood_wood` }, 'ancient=true': { model: `${NS}:block/corkwood_wood_ancient` } }
  };
  itemModels['corkwood_wood'] = { parent: `${NS}:block/corkwood_wood` };

  blockModels['corkwood_dead_wood'] = { parent: 'minecraft:block/cube_column', textures: { end: `${NS}:block/corkwood_dead_bark_top`, side: `${NS}:block/corkwood_dead_bark` } };
  blockModels['corkwood_dead_wood_silver'] = { parent: 'minecraft:block/cube_column', textures: { end: `${NS}:block/corkwood_dead_bark_top`, side: `${NS}:block/corkwood_dead_silver` } };
  blockstates['corkwood_dead_wood'] = {
    variants: { '': [{ model: `${NS}:block/corkwood_dead_wood`, weight: 4 }, { model: `${NS}:block/corkwood_dead_wood_silver`, weight: 1 }] }
  };
  itemModels['corkwood_dead_wood'] = { parent: `${NS}:block/corkwood_dead_wood` };

  // Sculpted 6-connected limb block (wired to antcolonies:acacia_limb!)
  blockModels['corkwood_limb'] = {
    loader: `${NS}:acacia_limb`,
    textures: {
      particle: `${NS}:block/corkwood_bark`,
      tile_0: `${NS}:block/corkwood_bark`,
      tile_1: `${NS}:block/corkwood_bark_top`,
      tile_2: `${NS}:block/corkwood_twig_bark`,
      tile_3: `${NS}:block/corkwood_bark_ancient`,
      tile_4: `${NS}:block/corkwood_bark_ancient`,
      tile_10: `${NS}:block/corkwood_dead_bark`,
      tile_11: `${NS}:block/corkwood_dead_silver`,
      leaf_top: `${NS}:block/corkwood_leaves`,
      leaf_mid: `${NS}:block/corkwood_leaves`,
      leaf_shade: `${NS}:block/corkwood_leaves_shade`,
      leaf_rim: `${NS}:block/corkwood_leaves_drying`,
      leaf_dry: `${NS}:block/corkwood_leaves_scorched`,
      leaf_dry_rim: `${NS}:block/corkwood_leaves_scorched`,
      charred: `${NS}:block/corkwood_bark_charred`,
      dead_charred: `${NS}:block/corkwood_dead_charred`
    }
  };
  blockModels['corkwood_limb_item'] = {
    parent: 'minecraft:block/block',
    textures: { side: `${NS}:block/corkwood_bark`, top: `${NS}:block/corkwood_bark_top`, particle: `${NS}:block/corkwood_bark` },
    elements: [{
      from: [4, 0, 4], to: [12, 16, 12],
      faces: {
        up: { texture: '#top', uv: [4, 4, 12, 12] }, down: { texture: '#top', uv: [4, 4, 12, 12] },
        north: { texture: '#side', uv: [4, 0, 12, 16] }, south: { texture: '#side', uv: [4, 0, 12, 16] },
        east: { texture: '#side', uv: [4, 0, 12, 16] }, west: { texture: '#side', uv: [4, 0, 12, 16] }
      }
    }]
  };
  const limbVariants = {};
  for (const leaf of ['none', 'top', 'mid', 'shade', 'rim']) {
    for (const charred of ['false', 'true']) {
      for (const scorched of ['false', 'true']) {
        limbVariants[`charred=${charred},leaf=${leaf},scorched=${scorched}`] = { model: `${NS}:block/corkwood_limb` };
      }
    }
  }
  blockstates['corkwood_limb'] = { variants: limbVariants };
  itemModels['corkwood_limb'] = { parent: `${NS}:block/corkwood_limb_item` };

  const rootVariants = {};
  for (const step of [1, 2, 3]) {
    blockModels[`corkwood_root_step_${step}`] = makeRootStepModel(step, `${NS}:block/corkwood_bark`, `${NS}:block/corkwood_bark_top`);
    blockModels[`corkwood_root_step_${step}_charred`] = makeRootStepModel(step, `${NS}:block/corkwood_bark_charred`, `${NS}:block/corkwood_bark_charred`);
    blockModels[`corkwood_root_step_${step}_dead`] = makeRootStepModel(step, `${NS}:block/corkwood_dead_bark`, `${NS}:block/corkwood_dead_bark_top`);
    blockModels[`corkwood_root_step_${step}_dead_charred`] = makeRootStepModel(step, `${NS}:block/corkwood_dead_charred`, `${NS}:block/corkwood_dead_charred`);
    rootVariants[`charred=false,dead=false,step=${step}`] = { model: `${NS}:block/corkwood_root_step_${step}` };
    rootVariants[`charred=true,dead=false,step=${step}`]  = { model: `${NS}:block/corkwood_root_step_${step}_charred` };
    rootVariants[`charred=false,dead=true,step=${step}`]  = { model: `${NS}:block/corkwood_root_step_${step}_dead` };
    rootVariants[`charred=true,dead=true,step=${step}`]   = { model: `${NS}:block/corkwood_root_step_${step}_dead_charred` };
  }
  blockstates['corkwood_root'] = { variants: rootVariants };
  itemModels['corkwood_root'] = { parent: `${NS}:block/corkwood_root_step_2` };

  for (const [suf, tex] of [['', 'corkwood_leaves'], ['_drying', 'corkwood_leaves_drying'], ['_shade', 'corkwood_leaves_shade'], ['_scorched', 'corkwood_leaves_scorched']]) {
    blockModels[`corkwood_leaves${suf}`] = { parent: 'minecraft:block/leaves', render_type: 'minecraft:cutout_mipped', textures: { all: `${NS}:block/${tex}` } };
  }
  blockstates['corkwood_leaves'] = {
    variants: {
      'variant=normal':   { model: `${NS}:block/corkwood_leaves` },
      'variant=drying':   { model: `${NS}:block/corkwood_leaves_drying` },
      'variant=shade':    { model: `${NS}:block/corkwood_leaves_shade` },
      'variant=scorched': { model: `${NS}:block/corkwood_leaves_scorched` }
    }
  };
  itemModels['corkwood_leaves'] = { parent: `${NS}:block/corkwood_leaves` };

  blockModels['corkwood_seedling'] = { parent: 'minecraft:block/cross', render_type: 'minecraft:cutout_mipped', textures: { cross: `${NS}:block/corkwood_seedling` } };
  blockstates['corkwood_seedling'] = { variants: { '': { model: `${NS}:block/corkwood_seedling` } } };
  itemModels['corkwood_seedling'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/corkwood_seedling` } };

  blockModels['corkwood_planks'] = { parent: 'minecraft:block/cube_all', textures: { all: `${NS}:block/corkwood_planks` } };
  blockstates['corkwood_planks'] = { variants: { '': { model: `${NS}:block/corkwood_planks` } } };
  itemModels['corkwood_planks'] = { parent: `${NS}:block/corkwood_planks` };

  blockModels['corkwood_fallen_branch_0'] = makeFallenBranchModel(0);
  blockModels['corkwood_fallen_branch_1'] = makeFallenBranchModel(1);
  blockstates['corkwood_fallen_branch'] = {
    variants: {
      '': [
        { model: `${NS}:block/corkwood_fallen_branch_0` },
        { model: `${NS}:block/corkwood_fallen_branch_0`, y: 90 },
        { model: `${NS}:block/corkwood_fallen_branch_0`, y: 180 },
        { model: `${NS}:block/corkwood_fallen_branch_0`, y: 270 },
        { model: `${NS}:block/corkwood_fallen_branch_1` },
        { model: `${NS}:block/corkwood_fallen_branch_1`, y: 90 },
        { model: `${NS}:block/corkwood_fallen_branch_1`, y: 180 },
        { model: `${NS}:block/corkwood_fallen_branch_1`, y: 270 }
      ]
    }
  };
  itemModels['corkwood_fallen_branch'] = { parent: `${NS}:block/corkwood_fallen_branch_0` };

  // --- PASS 3: Savanna Aloe, Sansevieria & Silver Bushman Grass ---
  const aloeVars = {};
  for (const st of ['sprout', 'young', 'rosette', 'buds', 'flowering', 'spent']) {
    const formCount = (st === 'sprout' || st === 'young') ? 1 : 5;
    for (let f = 0; f < formCount; f++) {
      const mName = (formCount === 1) ? `savanna_aloe_${st}` : `savanna_aloe_${st}_f${f}`;
      blockModels[mName] = makeAloeComposite(st, f);
      if (formCount === 1) {
        aloeVars[`form=0,stage=${st}`] = { model: `${NS}:block/${mName}` };
      } else {
        for (const [fac, yRot] of [['east', 0], ['south', 90], ['west', 180], ['north', 270]]) {
          aloeVars[`facing=${fac},form=${f},stage=${st}`] = yRot ? { model: `${NS}:block/${mName}`, y: yRot } : { model: `${NS}:block/${mName}` };
        }
      }
    }
  }
  blockstates['savanna_aloe'] = { variants: aloeVars };
  itemModels['savanna_aloe'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/savanna_aloe` } };

  const sansVars = {};
  for (const sz of ['sprout', 'young']) {
    blockModels[`sansevieria_${sz}`] = makeSansevieriaComposite(sz, 0);
    sansVars[`form=0,size=${sz}`] = { model: `${NS}:block/sansevieria_${sz}` };
  }
  for (let f = 0; f < 5; f++) {
    const mName = `sansevieria_grown_f${f}`;
    blockModels[mName] = makeSansevieriaComposite('grown', f);
    for (const [fac, yRot] of [['east', 0], ['south', 90], ['west', 180], ['north', 270]]) {
      sansVars[`facing=${fac},form=${f},size=grown`] = yRot ? { model: `${NS}:block/${mName}`, y: yRot } : { model: `${NS}:block/${mName}` };
    }
  }
  blockstates['sansevieria'] = { variants: sansVars };
  itemModels['sansevieria'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/sansevieria` } };

  // Silver Bushman Grass (Row-Free 4-Plane Star matching dry_grass_tuft.json!)
  blockModels['silver_bushman_grass_star'] = {
    ambientocclusion: false,
    render_type: 'minecraft:cutout_mipped',
    textures: { particle: '#cross' },
    elements: [45, -45, 22.5, -22.5].map(ang => ({
      from: [-2.0, 0, 8], to: [18.0, 18.0, 8],
      shade: false,
      rotation: { origin: [8, 8, 8], axis: 'y', angle: ang, rescale: false },
      faces: {
        north: { uv: [0, 0, 16, 16], texture: '#cross' },
        south: { uv: [0, 0, 16, 16], texture: '#cross' }
      }
    }))
  };
  for (const kind of ['tall_0', 'tall_1', 'short_0', 'short_1']) {
    blockModels[`silver_bushman_grass_${kind}`] = {
      parent: `${NS}:block/silver_bushman_grass_star`,
      textures: { cross: `${NS}:block/silver_bushman_grass_${kind}` }
    };
  }
  blockstates['silver_bushman_grass'] = {
    variants: {
      'form=tall': [
        { model: `${NS}:block/silver_bushman_grass_tall_0` },
        { model: `${NS}:block/silver_bushman_grass_tall_0`, y: 90 },
        { model: `${NS}:block/silver_bushman_grass_tall_1`, y: 180 },
        { model: `${NS}:block/silver_bushman_grass_tall_1`, y: 270 }
      ],
      'form=short': [
        { model: `${NS}:block/silver_bushman_grass_short_0` },
        { model: `${NS}:block/silver_bushman_grass_short_0`, y: 90 },
        { model: `${NS}:block/silver_bushman_grass_short_1`, y: 180 },
        { model: `${NS}:block/silver_bushman_grass_short_1`, y: 270 }
      ]
    }
  };
  itemModels['silver_bushman_grass'] = { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:block/silver_bushman_grass_tall_0` } };

  return { blockModels, itemModels, blockstates };
}

// =============================================================================
// 3. CANONICAL SPECS FOR CLAUDE (Boulders, Corkwood Tree, Aloe & Sansevieria Meta)
// =============================================================================
function buildCanonicalSpecs() {
  return {
    boulders: {
      biome: 'antcolonies:rocky_steppe',
      engine_note: 'Direct drop-in Lump(x, y, z, rx, ry, rz, square, undercut) + sink specs for worldgen/BoulderShape.java (exact same 8-subcell half-block octant & CAP=6 + solid underground savanna_stone rule as DOME, BALANCING, WHALEBACK).',
      new_kinds: {
        PAVEMENT_SHELF: {
          sink: 0.54,
          description: 'Broad low sun-basking granite apron (~6x5x1.1b) flowing smoothly off bedrock_pavement.',
          lumps: [
            { x: 0.0, y: 1.15, z: 0.0, rx: 3.1, ry: 1.20, rz: 2.35, square: 2.45, undercut: false },
            { x: -1.8, y: 0.85, z: 0.9, rx: 1.5, ry: 0.90, rz: 1.25, square: 2.30, undercut: false },
            { x: 2.0, y: 0.80, z: -0.7, rx: 1.35, ry: 0.82, rz: 1.15, square: 2.25, undercut: false }
          ]
        },
        SPLIT_CREVICE: {
          sink: 0.44,
          description: 'Twin fractured granite halves (~5x4x2.1b) separated by a 1-1.5b shaded cleft for Sansevieria.',
          lumps: [
            { x: -1.60, y: 1.85, z: -0.15, rx: 1.35, ry: 1.85, rz: 1.75, square: 2.35, undercut: true },
            { x: 1.55, y: 1.60, z: 0.20, rx: 1.25, ry: 1.55, rz: 1.60, square: 2.30, undercut: true }
          ]
        },
        SUN_LEDGE: {
          sink: 0.40,
          description: 'Asymmetric tiered outcrop (~5x4x2.6b) with sunny top slab and cool undercut shadow.',
          lumps: [
            { x: -0.5, y: 1.45, z: 0.0, rx: 2.15, ry: 1.45, rz: 1.70, square: 2.35, undercut: true },
            { x: 0.60, y: 2.65, z: -0.15, rx: 1.65, ry: 1.05, rz: 1.35, square: 2.45, undercut: true },
            { x: -2.1, y: 0.95, z: 0.45, rx: 1.10, ry: 0.95, rz: 1.05, square: 2.25, undercut: false }
          ]
        },
        TOR_STACK: {
          sink: 0.36,
          description: 'Compact 3-tier weathered granite mini-tor (~5x4x3.8b, well below parked giant Kopjes).',
          lumps: [
            { x: 0.0, y: 1.45, z: 0.0, rx: 2.25, ry: 1.45, rz: 1.95, square: 2.35, undercut: true },
            { x: -0.25, y: 2.85, z: 0.10, rx: 1.65, ry: 1.05, rz: 1.45, square: 2.30, undercut: true },
            { x: 0.15, y: 4.00, z: -0.10, rx: 1.15, ry: 0.80, rz: 1.00, square: 2.20, undercut: true },
            { x: 1.85, y: 0.95, z: 0.85, rx: 1.05, ry: 0.95, rz: 0.95, square: 2.25, undercut: true }
          ]
        }
      }
    },
    corkwood: {
      species: 'corkwood',
      scientific_name: 'Commiphora africana / Commiphora mollis',
      approved_option: 'Option A · Copper & Olive Peel (2026-12-13)',
      primary_biome: 'antcolonies:rocky_steppe',
      architecture: {
        limb_loader: 'antcolonies:acacia_limb',
        six_connected_quarter_voxels: true,
        all_around_continuous_bark: true,
        dry_season_deciduous: true,
        photosynthetic_olive_inner_bark: true
      },
      stages: {
        sapling: { height_blocks: [1.1, 1.4], block: 'antcolonies:corkwood_seedling' },
        young:   { height_blocks: [2.6, 3.1], crown_width_blocks: [2.4, 3.2], fork_y: 1.45 },
        mature_form_a: { name: 'Twisted Swollen Fork', weight: 0.55, height_blocks: [4.4, 5.0], crown_width_blocks: [4.5, 5.5], fork_y: [1.7, 2.0], primary_limbs: 4 },
        mature_form_b: { name: 'Wind-Leaning Rock-Clinger', weight: 0.45, height_blocks: [3.8, 4.4], crown_width_blocks: [4.8, 5.8], lean_deg: [32, 40], primary_limbs: 3 },
        ancient: { name: 'Ancient Gnarled Corkwood', height_blocks: [5.2, 5.8], crown_width_blocks: [5.8, 6.6], trunk_base_width: 1.25, flared_roots: 4 },
        dead_snag: {
          name: 'Bleached Bronze-Silver Dead Snag', height_blocks: [4.0, 4.6],
          ground_scatter: { block: 'antcolonies:corkwood_fallen_branch', count: [2, 3], radius_blocks: [1.2, 3.0] }
        }
      }
    },
    aloeMeta: {
      plant: 'savanna_aloe',
      approved_option: 'Option A · Blue-Teal & Coral Torch',
      wall_hugger_form: 4,
      pollinator_tag: 'antcolonies:nectar_flowers',
      flowering_stages: ['flowering'],
      placement: { substrate: ['antcolonies:steppe_grit', 'antcolonies:pebble_grit', 'antcolonies:bedrock_pavement'], clump_size: [2, 4], flowering_per_clump: [0, 1], prefer_sunlit_rock_lips: true },
      physics: { family: 'tall_stalk', max_tilt_deg: 10.0, stiffness: 26.0, damping: 0.86, breeze_deg: 1.5, shed_particle: 'aloe_pollen' }
    },
    sansevieriaMeta: {
      plant: 'sansevieria',
      wall_hugger_form: 4,
      placement: { substrate: ['antcolonies:steppe_grit', 'antcolonies:pebble_grit'], clump_size: [1, 3], prefer_shaded_boulder_side_and_crevices: true },
      physics: { family: 'tall_stalk', max_tilt_deg: 8.5, stiffness: 30.0, damping: 0.88, breeze_deg: 1.0, shed_particle: 'none' }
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
  const bmDir = path.join(ASSETS, 'models', 'block');
  const imDir = path.join(ASSETS, 'models', 'item');
  const bsDir = path.join(ASSETS, 'blockstates');
  const wgDir = path.join(ASSETS, 'worldgen');
  const treeDir = path.join(ASSETS, 'trees');
  const aloeDataDir = path.join(DATA, 'savanna_aloe');
  const sansDataDir = path.join(DATA, 'sansevieria');
  [bTexDir, iTexDir, bmDir, imDir, bsDir, wgDir, treeDir, aloeDataDir, sansDataDir].forEach(ensureDir);

  const { blockTex, itemTex } = buildAllTextures();
  let pngCount = 0;
  for (const [name, rgba] of Object.entries(blockTex)) { fs.writeFileSync(path.join(bTexDir, `${name}.png`), encodePng(16, 16, rgba)); pngCount++; }
  for (const [name, rgba] of Object.entries(itemTex))  { fs.writeFileSync(path.join(iTexDir, `${name}.png`), encodePng(16, 16, rgba)); pngCount++; }

  const { blockModels, itemModels, blockstates } = buildAllModelsAndStates();
  let jsonCount = 0;
  for (const [name, obj] of Object.entries(blockModels)) { fs.writeFileSync(path.join(bmDir, `${name}.json`), JSON.stringify(obj, null, 2) + '\n'); jsonCount++; }
  for (const [name, obj] of Object.entries(itemModels))  { fs.writeFileSync(path.join(imDir, `${name}.json`), JSON.stringify(obj, null, 2) + '\n'); jsonCount++; }
  for (const [name, obj] of Object.entries(blockstates)) { fs.writeFileSync(path.join(bsDir, `${name}.json`), JSON.stringify(obj, null, 2) + '\n'); jsonCount++; }

  const specs = buildCanonicalSpecs();
  fs.writeFileSync(path.join(wgDir, 'rocky_steppe_boulders.json'), JSON.stringify(specs.boulders, null, 2) + '\n');
  fs.writeFileSync(path.join(treeDir, 'corkwood_specs.json'), JSON.stringify(specs.corkwood, null, 2) + '\n');
  fs.writeFileSync(path.join(aloeDataDir, 'metadata.json'), JSON.stringify(specs.aloeMeta, null, 2) + '\n');
  fs.writeFileSync(path.join(sansDataDir, 'metadata.json'), JSON.stringify(specs.sansevieriaMeta, null, 2) + '\n');
  jsonCount += 4;

  console.log(`EXPORTED Rocky Boulder Steppe: ${pngCount} PNGs, ${jsonCount} JSONs -> ${ASSETS}`);
}

function verifyAll() {
  const errors = [];
  const LEGAL_ANGLES = new Set([-45, -22.5, 0, 22.5, 45]);
  const bTexDir = path.join(ASSETS, 'textures', 'block');
  const iTexDir = path.join(ASSETS, 'textures', 'item');
  const bmDir = path.join(ASSETS, 'models', 'block');
  const imDir = path.join(ASSETS, 'models', 'item');
  const bsDir = path.join(ASSETS, 'blockstates');

  const { blockTex, itemTex } = buildAllTextures();
  const { blockModels, itemModels, blockstates } = buildAllModelsAndStates();

  let pngChecked = 0, modelChecked = 0, elemChecked = 0, itemChecked = 0, bsChecked = 0;

  for (const name of Object.keys(blockTex)) {
    const p = path.join(bTexDir, `${name}.png`);
    if (!fs.existsSync(p)) { errors.push(`Missing block PNG: ${p}`); continue; }
    const { w, h } = decodePng(fs.readFileSync(p));
    if (w !== 16 || h !== 16) errors.push(`Bad block PNG size ${name}: ${w}x${h}`);
    pngChecked++;
  }
  for (const name of Object.keys(itemTex)) {
    const p = path.join(iTexDir, `${name}.png`);
    if (!fs.existsSync(p)) { errors.push(`Missing item PNG: ${p}`); continue; }
    const { w, h } = decodePng(fs.readFileSync(p));
    if (w !== 16 || h !== 16) errors.push(`Bad item PNG size ${name}: ${w}x${h}`);
    pngChecked++;
  }

  function checkModelObj(m, name) {
    if (m.textures) {
      for (const [k, v] of Object.entries(m.textures)) {
        if (typeof v === 'string' && v.startsWith(`${NS}:block/`)) {
          const tp = path.join(bTexDir, `${v.slice(`${NS}:block/`.length)}.png`);
          if (!fs.existsSync(tp)) errors.push(`Broken block texture ref in ${name}.${k}: ${v}`);
        } else if (typeof v === 'string' && v.startsWith(`${NS}:item/`)) {
          const tp = path.join(iTexDir, `${v.slice(`${NS}:item/`.length)}.png`);
          if (!fs.existsSync(tp)) errors.push(`Broken item texture ref in ${name}.${k}: ${v}`);
        }
      }
    }
    if (Array.isArray(m.elements)) {
      for (const el of m.elements) {
        elemChecked++;
        for (let i = 0; i < 3; i++) {
          if (el.from[i] < -16 || el.to[i] > 32) errors.push(`Out-of-bounds element in ${name}: ${JSON.stringify(el.from)}..${JSON.stringify(el.to)}`);
        }
        if (el.rotation && !LEGAL_ANGLES.has(el.rotation.angle)) {
          errors.push(`Illegal MC angle in ${name}: ${el.rotation.angle}`);
        }
        if (el.faces) {
          for (const [f, fd] of Object.entries(el.faces)) {
            if (fd.uv) for (const c of fd.uv) if (c < 0 || c > 16) errors.push(`Out-of-range UV in ${name}.${f}: ${JSON.stringify(fd.uv)}`);
          }
        }
      }
    }
    if (m.children) {
      for (const [ck, child] of Object.entries(m.children)) checkModelObj(child, `${name}.${ck}`);
    }
  }

  for (const name of Object.keys(blockModels)) {
    const p = path.join(bmDir, `${name}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing block model: ${p}`); continue; }
    checkModelObj(JSON.parse(fs.readFileSync(p, 'utf8')), name);
    modelChecked++;
  }
  for (const name of Object.keys(itemModels)) {
    const p = path.join(imDir, `${name}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing item model: ${p}`); continue; }
    const m = JSON.parse(fs.readFileSync(p, 'utf8'));
    if (m.parent && m.parent.startsWith(`${NS}:block/`)) {
      const target = m.parent.slice(`${NS}:block/`.length);
      if (!fs.existsSync(path.join(bmDir, `${target}.json`))) errors.push(`Broken item parent in ${name}: ${m.parent}`);
    }
    checkModelObj(m, `item:${name}`);
    itemChecked++;
  }
  for (const name of Object.keys(blockstates)) {
    const p = path.join(bsDir, `${name}.json`);
    if (!fs.existsSync(p)) { errors.push(`Missing blockstate: ${p}`); continue; }
    const bs = JSON.parse(fs.readFileSync(p, 'utf8'));
    const checkRef = (entry) => {
      if (Array.isArray(entry)) entry.forEach(checkRef);
      else if (entry && entry.model && entry.model.startsWith(`${NS}:block/`)) {
        const target = entry.model.slice(`${NS}:block/`.length);
        if (!fs.existsSync(path.join(bmDir, `${target}.json`))) errors.push(`Broken blockstate ref in ${name}: ${entry.model}`);
      }
    };
    Object.values(bs.variants || {}).forEach(checkRef);
    bsChecked++;
  }

  for (const sp of [
    path.join(ASSETS, 'worldgen', 'rocky_steppe_boulders.json'),
    path.join(ASSETS, 'trees', 'corkwood_specs.json'),
    path.join(DATA, 'savanna_aloe', 'metadata.json'),
    path.join(DATA, 'sansevieria', 'metadata.json')
  ]) {
    if (!fs.existsSync(sp)) errors.push(`Missing spec: ${sp}`);
    else JSON.parse(fs.readFileSync(sp, 'utf8'));
  }

  if (errors.length > 0) {
    console.error(`VERIFY FAIL: ${errors.length} errors:\n - ` + errors.join('\n - '));
    process.exit(1);
  }
  console.log(`VERIFY PASS: 0 errors (${pngChecked} PNGs, ${modelChecked} block models [${elemChecked} elements], ${itemChecked} item models, ${bsChecked} blockstates + 4 canonical specs)`);
}

const cmd = process.argv[2] || 'game';
if (cmd === 'game') { writeAll(); verifyAll(); }
else if (cmd === 'verify') { verifyAll(); }
else { console.error('Usage: node tools/rocky_steppe_export.js [game|verify]'); process.exit(1); }
