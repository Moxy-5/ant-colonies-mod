#!/usr/bin/env node
/**
 * Savanna Prey Peelable Carcass & Held-Morsel Engine (Neon Model Studio, 2026-12-21)
 *
 * Builds the 2-Tier Peelable Carcass system + 3 Shared Predator Mouth Morsels:
 *   1. Peelable Meaty Carcass (`remains_<animal>_meaty.geo.json` + `.png`):
 *      - Permanent structural core (lower hide cradle, hollowed dark ribcage cavity, full articulated
 *        skeleton underneath: spine, hump, arched ribs, scapula, pelvis, upper leg bones, lower legs, head).
 *      - 16 individually hideable `piece_*` bones (outer hide flaps -> prime marbled steaks -> limb sleeves
 *        -> dried spine/neck scraps -> 2 hyena-snappable ribs!), each with its own exact 3D bite point,
 *        prerequisite outer layer(s), and dropped morsel type (`fresh_steak` | `dried_scrap` | `rib_bone`).
 *      - In Java (`RemainsEntity`), ONE synced `int` bitmask tracks eaten pieces; `RemainsRenderer` simply
 *        hides eaten `piece_*` bones (`bone.setHidden(true)`) at 0 FPS cost!
 *   2. Sun-Bleached Skeleton (`remains_<animal>_bones.geo.json` + `.png`):
 *      - Pure weathered ivory savanna skeleton with sculpted 3D species skull & aged horns/tusks,
 *        plus 2 hyena-snappable rib bones (`piece_rib_1`, `piece_rib_2`) before crumbling.
 *   3. 3 Shared Held Mouth Morsels (`carcass_chunk_{fresh,scrap,rib}.geo.json` + `.png`):
 *      - Mounted directly on predators' existing `carry` socket (`lion`, `lioness`, `lion_cub`,
 *        `cheetah`, `spotted_hyena`) or beak (`vulture`) on the exact bite tick -> tug -> gulp!
 *
 * Usage:
 *   node tools/prey_carcasses.js preview buffalo   -> builds & verifies peelable buffalo + morsels + predator heads preview bundle
 *   node tools/prey_carcasses.js game buffalo      -> exports game geos, PNGs, and carcass piece-map JSONs
 */

'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');

// ============================================================================
// Pure-Node PNG Reader & Writer (100% Solid Opaque RGB)
// ============================================================================
const CRC_TABLE = (() => {
  const t = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
    t[n] = c >>> 0;
  }
  return t;
})();
function crc32(buf) { let c = 0xffffffff; for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; }
function paeth(a, b, c) { const p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c); return (pa <= pb && pa <= pc) ? a : (pb <= pc ? b : c); }

function readPng(filePath) {
  const buf = fs.readFileSync(filePath);
  let pos = 8, width = 0, height = 0, bitDepth = 8, colorType = 6;
  const idat = [];
  while (pos < buf.length) {
    const len = buf.readUInt32BE(pos);
    const type = buf.toString('ascii', pos + 4, pos + 8);
    const data = buf.subarray(pos + 8, pos + 8 + len);
    pos += 12 + len;
    if (type === 'IHDR') { width = data.readUInt32BE(0); height = data.readUInt32BE(4); bitDepth = data[8]; colorType = data[9]; }
    else if (type === 'IDAT') idat.push(data);
    else if (type === 'IEND') break;
  }
  const bpp = colorType === 6 ? 4 : 3;
  const raw = zlib.inflateSync(Buffer.concat(idat));
  const stride = width * bpp;
  const recon = new Uint8Array(height * stride);
  for (let y = 0; y < height; y++) {
    const f = raw[y * (stride + 1)], rIn = y * (stride + 1) + 1, rOut = y * stride;
    for (let i = 0; i < stride; i++) {
      const x = raw[rIn + i], a = i >= bpp ? recon[rOut + i - bpp] : 0, b = y > 0 ? recon[rOut - stride + i] : 0;
      const c = (y > 0 && i >= bpp) ? recon[rOut - stride + i - bpp] : 0;
      recon[rOut + i] = (f === 1 ? x + a : f === 2 ? x + b : f === 3 ? x + ((a + b) >> 1) : f === 4 ? x + paeth(a, b, c) : x) & 0xff;
    }
  }
  const rgb = new Uint8Array(width * height * 3);
  for (let i = 0, j = 0; i < width * height; i++) { rgb[j++] = recon[i * bpp]; rgb[j++] = recon[i * bpp + 1]; rgb[j++] = recon[i * bpp + 2]; }
  return { width, height, rgb };
}

function writePngBuffer(width, height, rgb) {
  const sig = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]);
  const chunk = (type, data) => {
    const len = Buffer.alloc(4); len.writeUInt32BE(data.length, 0);
    const tb = Buffer.from(type, 'ascii');
    const cb = Buffer.alloc(4); cb.writeUInt32BE(crc32(Buffer.concat([tb, data])), 0);
    return Buffer.concat([len, tb, data, cb]);
  };
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(width, 0); ihdr.writeUInt32BE(height, 4); ihdr[8] = 8; ihdr[9] = 2;
  const stride = width * 3, raw = Buffer.alloc(height * (stride + 1));
  for (let y = 0; y < height; y++) { raw[y * (stride + 1)] = 0; raw.set(rgb.subarray(y * stride, (y + 1) * stride), y * (stride + 1) + 1); }
  return Buffer.concat([sig, chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}

// ============================================================================
// Math, Color & GeckoLib Helpers
// ============================================================================
const r3 = v => Math.round(v * 1000) / 1000;
function clampByte(v) { return Math.max(0, Math.min(255, Math.round(v))); }
function mixRgb(a, b, t) { return [clampByte(a[0]+(b[0]-a[0])*t), clampByte(a[1]+(b[1]-a[1])*t), clampByte(a[2]+(b[2]-a[2])*t)]; }
function shadeRgb(c, f) { return [clampByte(c[0]*f), clampByte(c[1]*f), clampByte(c[2]*f)]; }

function mat4Id() { const m = new Float64Array(16); m[0] = m[5] = m[10] = m[15] = 1; return m; }
function mat4Mul(a, b) {
  const o = new Float64Array(16);
  for (let r = 0; r < 4; r++) for (let c = 0; c < 4; c++) { let s = 0; for (let k = 0; k < 4; k++) s += a[r*4+k]*b[k*4+c]; o[r*4+c] = s; }
  return o;
}
function mat4Trans(x, y, z) { const m = mat4Id(); m[3] = x; m[7] = y; m[11] = z; return m; }
function mat4RotX(d) { const r = d*Math.PI/180, c = Math.cos(r), s = Math.sin(r), m = mat4Id(); m[5]=c; m[6]=-s; m[9]=s; m[10]=c; return m; }
function mat4RotY(d) { const r = d*Math.PI/180, c = Math.cos(r), s = Math.sin(r), m = mat4Id(); m[0]=c; m[2]=s; m[8]=-s; m[10]=c; return m; }
function mat4RotZ(d) { const r = d*Math.PI/180, c = Math.cos(r), s = Math.sin(r), m = mat4Id(); m[0]=c; m[1]=-s; m[4]=s; m[5]=c; return m; }
function setRotMat(r) { return mat4Mul(mat4RotZ(-r[2]), mat4Mul(mat4RotY(r[1]), mat4RotX(-r[0]))); }
function xform(m, p) { return [m[0]*p[0]+m[1]*p[1]+m[2]*p[2]+m[3], m[4]*p[0]+m[5]*p[1]+m[6]*p[2]+m[7], m[8]*p[0]+m[9]*p[1]+m[10]*p[2]+m[11]]; }

function flipGameFaces(bones) {
  const out = JSON.parse(JSON.stringify(bones));
  const map = [['east','west'],['west','east'],['north','north'],['south','south'],['up','up'],['down','down']];
  for (const b of out) {
    for (const c of (b.cubes || [])) {
      if (!c.uv || typeof c.uv !== 'object') continue;
      const turned = {};
      for (const [face, src] of map) {
        if (c.uv[src]) {
          const [x, y] = c.uv[src].uv, [w, h] = c.uv[src].uv_size;
          turned[face] = (face === 'up' || face === 'down')
            ? { uv: [x, y + h], uv_size: [w, -h] }
            : { uv: [x + w, y], uv_size: [-w, h] };
        }
      }
      c.uv = turned;
    }
  }
  return out;
}

function computeBoneMatrices(bones) {
  const byName = {};
  bones.forEach(b => byName[b.name] = b);
  const world = {};
  function getM(name) {
    if (world[name]) return world[name];
    const b = byName[name];
    const pm = b.parent ? getM(b.parent) : mat4Id();
    const pp = b.parent ? byName[b.parent].pivot : [0, 0, 0];
    const br = b.rotation || [0, 0, 0];
    world[name] = mat4Mul(pm, mat4Mul(mat4Trans(b.pivot[0]-pp[0], b.pivot[1]-pp[1], b.pivot[2]-pp[2]), setRotMat(br)));
    return world[name];
  }
  bones.forEach(b => getM(b.name));
  return world;
}

function measureBounds(bones, excludeNames = null) {
  const world = computeBoneMatrices(bones);
  const byName = {}; bones.forEach(b => byName[b.name] = b);
  function isExcluded(b) {
    if (!excludeNames) return false;
    let cur = b;
    while (cur) {
      if (typeof excludeNames === 'string' ? cur.name.startsWith(excludeNames) : excludeNames.has(cur.name)) return true;
      cur = cur.parent ? byName[cur.parent] : null;
    }
    return false;
  }
  let min = [1e9, 1e9, 1e9], max = [-1e9, -1e9, -1e9];
  for (const b of bones) {
    if (isExcluded(b)) continue;
    const bm = world[b.name];
    for (const c of (b.cubes || [])) {
      let cm = bm;
      const ref = c.rotation ? (c.pivot || [0, 0, 0]) : b.pivot;
      if (c.rotation) {
        const cp = c.pivot || [0, 0, 0];
        cm = mat4Mul(bm, mat4Mul(mat4Trans(cp[0]-b.pivot[0], cp[1]-b.pivot[1], cp[2]-b.pivot[2]), setRotMat(c.rotation)));
      }
      for (const dx of [0, c.size[0]]) for (const dy of [0, c.size[1]]) for (const dz of [0, c.size[2]]) {
        const w = xform(cm, [c.origin[0]+dx-ref[0], c.origin[1]+dy-ref[1], c.origin[2]+dz-ref[2]]);
        for (let k = 0; k < 3; k++) { if (w[k] < min[k]) min[k] = w[k]; if (w[k] > max[k]) max[k] = w[k]; }
      }
    }
  }
  return { min, max };
}

function measureBoneSubtreeCenter(bones, rootNames) {
  const world = computeBoneMatrices(bones);
  const byName = {}; bones.forEach(b => byName[b.name] = b);
  const roots = new Set(Array.isArray(rootNames) ? rootNames : [rootNames]);
  function inSubtree(b) {
    let cur = b;
    while (cur) {
      if (roots.has(cur.name)) return true;
      cur = cur.parent ? byName[cur.parent] : null;
    }
    return false;
  }
  let sx = 0, sy = 0, sz = 0, n = 0;
  for (const b of bones) {
    if (!inSubtree(b)) continue;
    const bm = world[b.name];
    for (const c of (b.cubes || [])) {
      let cm = bm;
      const ref = c.rotation ? (c.pivot || [0, 0, 0]) : b.pivot;
      if (c.rotation) {
        const cp = c.pivot || [0, 0, 0];
        cm = mat4Mul(bm, mat4Mul(mat4Trans(cp[0]-b.pivot[0], cp[1]-b.pivot[1], cp[2]-b.pivot[2]), setRotMat(c.rotation)));
      }
      const w = xform(cm, [c.origin[0]+c.size[0]*0.5-ref[0], c.origin[1]+c.size[1]*0.5-ref[1], c.origin[2]+c.size[2]*0.5-ref[2]]);
      sx += w[0]; sy += w[1]; sz += w[2]; n++;
    }
  }
  return n ? [r3(sx/n), r3(sy/n), r3(sz/n)] : [0, 0, 0];
}

function checkFaceClashes(bones, onlyNew = true) {
  const clashes = [];
  const eps = 0.015;
  for (const b of bones) {
    const unrot = (b.cubes || []).filter(c => !c.rotation || c.rotation.every(v => Math.abs(v) < 1e-4));
    for (let i = 0; i < unrot.length; i++) {
      const a = unrot[i];
      const a0 = a.origin, a1 = [a0[0]+a.size[0], a0[1]+a.size[1], a0[2]+a.size[2]];
      for (let j = i + 1; j < unrot.length; j++) {
        const c = unrot[j];
        if (onlyNew && !a._carcassMod && !c._carcassMod) continue;
        const c0 = c.origin, c1 = [c0[0]+c.size[0], c0[1]+c.size[1], c0[2]+c.size[2]];
        for (let ax = 0; ax < 3; ax++) {
          const o1 = (ax+1)%3, o2 = (ax+2)%3;
          const ov1 = Math.min(a1[o1], c1[o1]) - Math.max(a0[o1], c0[o1]);
          const ov2 = Math.min(a1[o2], c1[o2]) - Math.max(a0[o2], c0[o2]);
          if (ov1 <= 0.05 || ov2 <= 0.05) continue;
          if (Math.abs(a0[ax] - c0[ax]) < eps || Math.abs(a1[ax] - c1[ax]) < eps) {
            clashes.push({ bone: b.name, i, j, ax });
          }
        }
      }
    }
  }
  return clashes;
}

function mkCube(lo, hi, mat, opts = {}) {
  const o = [Math.min(lo[0], hi[0]), Math.min(lo[1], hi[1]), Math.min(lo[2], hi[2])];
  const s = [Math.abs(hi[0] - lo[0]), Math.abs(hi[1] - lo[1]), Math.abs(hi[2] - lo[2])];
  if (s[0] < 0.03 || s[1] < 0.03 || s[2] < 0.03) return null;
  const c = { origin: o.map(r3), size: s.map(r3), _mat: mat, _carcassMod: true };
  if (opts.faceMat) c._faceMat = opts.faceMat;
  if (opts.rotation) {
    c.rotation = opts.rotation.map(r3);
    c.pivot = (opts.pivot || [o[0]+s[0]*0.5, o[1]+s[1]*0.5, o[2]+s[2]*0.5]).map(r3);
  }
  return c;
}

function alignedBoneBox(p0, p1, w, d, mat, pad = 0.22) {
  const vx = p1[0]-p0[0], vy = p1[1]-p0[1], vz = p1[2]-p0[2];
  const len = Math.hypot(vx, vy, vz);
  if (len < 0.08) return null;
  const ly = [-vx/len, -vy/len, -vz/len];
  let rx = 1, ry = 0, rz = 0;
  if (Math.abs(ly[0]) > 0.9) { rx = 0; ry = 0; rz = 1; }
  let lzx = ry*ly[2] - rz*ly[1], lzy = rz*ly[0] - rx*ly[2], lzz = rx*ly[1] - ry*ly[0];
  const lzl = Math.hypot(lzx, lzy, lzz);
  lzx /= lzl; lzy /= lzl; lzz /= lzl;
  const lxx = ly[1]*lzz - ly[2]*lzy, lxy = ly[2]*lzx - ly[0]*lzz, lxz = ly[0]*lzy - ly[1]*lzx;
  const sb = Math.max(-1, Math.min(1, -lxz));
  const b = Math.asin(sb);
  let a, c;
  if (Math.abs(Math.cos(b)) > 1e-5) { a = Math.atan2(lxy, lxx); c = Math.atan2(ly[2], lzz); }
  else { a = Math.atan2(-ly[0], ly[1]); c = 0; }
  const r2d = 180 / Math.PI;
  const rot = [-c * r2d, b * r2d, -a * r2d];
  const mid = [(p0[0]+p1[0])*0.5, (p0[1]+p1[1])*0.5, (p0[2]+p1[2])*0.5];
  const hl = len * 0.5 + pad;
  return mkCube([mid[0]-w*0.5, mid[1]-hl, mid[2]-d*0.5], [mid[0]+w*0.5, mid[1]+hl, mid[2]+d*0.5], mat, { rotation: rot, pivot: mid });
}

// ============================================================================
// Minecraft Raw-Meat & Savanna Bleached-Bone Shaders (Approved Buffalo Look!)
// ============================================================================
const PAL = {
  MEAT_BASE:    [176, 52, 56],
  MEAT_LIGHT:   [208, 84, 84],
  MEAT_MID:     [148, 38, 44],
  MEAT_DARK:    [114, 28, 34],
  FAT_CREAM:    [232, 206, 192],
  FAT_SOFT:     [214, 154, 146],
  CAVITY_DARK:  [68, 22, 26],
  CAVITY_MID:   [92, 30, 34],
  DRIED_BASE:   [122, 46, 38],
  DRIED_LIGHT:  [146, 62, 50],
  DRIED_DARK:   [86, 32, 28],
  DRIED_TENDON: [176, 146, 124],
  BONE_HI:      [240, 234, 214],
  BONE_BASE:    [228, 220, 198],
  BONE_MID:     [210, 200, 176],
  BONE_SHADE:   [188, 176, 150],
  BONE_CRACK:   [164, 152, 128],
  BONE_MARROW:  [142, 92, 76],
  TEETH_ENAMEL: [246, 242, 232],
  SOCKET_DARK:  [38, 28, 24],
  HIDE_INNER:   [128, 62, 56],
  HIDE_INNER_D: [98, 48, 44],
  HIDE_ADULT:   [68, 52, 42],
  HIDE_ADULT_D: [54, 42, 34],
  HIDE_CALF:    [108, 68, 46],
  HIDE_CALF_D:  [88, 54, 36],
  HOOF_BONE:    [92, 84, 72],
};

function hash2(x, y, z, seed = 0) {
  let n = Math.imul(Math.floor(x * 3.7) ^ seed, 374761393)
        + Math.imul(Math.floor(y * 3.7), 668265263)
        + Math.imul(Math.floor(z * 3.7), 2147483647);
  n = (n ^ (n >>> 13)) >>> 0;
  n = Math.imul(n, 1274126177) >>> 0;
  return ((n ^ (n >>> 16)) >>> 0) / 4294967296;
}

function shadeMaterialPixel(mat, px, py, pz, face, uFrac, vFrac, isCalf) {
  const n1 = Math.sin(pz * 0.85 + py * 0.65 + px * 0.45) + 0.45 * Math.sin(pz * 1.9 - py * 1.1 + px * 0.7);
  const n2 = Math.sin(pz * 0.55 + py * 1.35 - px * 0.8);
  const grain = (hash2(px * 1.6, py * 1.6, pz * 1.6, 17) - 0.5) * 0.09;
  const dir = face === 'east' ? 1.05 : face === 'up' ? 1.03 : face === 'west' ? 0.89 : face === 'down' ? 0.87 : 0.96;

  if (mat === 'meat_fresh') {
    let c = n1 > 0.72 ? PAL.MEAT_LIGHT : n1 < -0.68 ? PAL.MEAT_DARK : (n1 > 0.05 ? PAL.MEAT_BASE : PAL.MEAT_MID);
    const fatWave = Math.sin(pz * 0.52 + py * 0.92 + Math.sin(pz * 0.28 + py * 0.35) * 1.4);
    if (fatWave > 0.935) c = PAL.FAT_CREAM;
    else if (fatWave > 0.875) c = PAL.FAT_SOFT;
    if (uFrac < 0.09 || uFrac > 0.91 || vFrac < 0.09 || vFrac > 0.91) c = mixRgb(c, PAL.MEAT_DARK, 0.24);
    return shadeRgb(c, (1.0 + grain) * dir);
  }
  if (mat === 'meat_edge') {
    const border = Math.min(uFrac, 1 - uFrac, vFrac, 1 - vFrac);
    let c = border < 0.26 ? (isCalf ? PAL.HIDE_CALF_D : PAL.HIDE_ADULT_D)
          : border < 0.40 ? PAL.FAT_SOFT : PAL.MEAT_MID;
    return shadeRgb(c, (1.0 + grain * 0.7) * dir);
  }
  if (mat === 'cavity') {
    return shadeRgb(n1 > 0.4 ? PAL.CAVITY_MID : PAL.CAVITY_DARK, 1.0 + grain * 0.7);
  }
  if (mat === 'meat_dried') {
    let c = n1 > 0.65 ? PAL.DRIED_LIGHT : n1 < -0.55 ? PAL.DRIED_DARK : PAL.DRIED_BASE;
    if (Math.sin(pz * 0.7 + py * 1.4) > 0.94) c = PAL.DRIED_TENDON;
    return shadeRgb(c, (1.0 + grain * 0.8) * dir);
  }
  if (mat === 'hide_inner') {
    const edge = Math.min(uFrac, 1 - uFrac, vFrac, 1 - vFrac);
    if (edge < 0.12) return shadeRgb(isCalf ? PAL.HIDE_CALF_D : PAL.HIDE_ADULT_D, (1.0 + grain) * dir);
    let c = n1 > 0.25 ? PAL.HIDE_INNER : PAL.HIDE_INNER_D;
    if (n2 > 0.92) c = mixRgb(c, PAL.DRIED_TENDON, 0.45);
    return shadeRgb(c, (1.0 + grain * 0.8) * dir);
  }
  if (mat === 'hide_coat') {
    const base = isCalf ? PAL.HIDE_CALF : PAL.HIDE_ADULT;
    const dark = isCalf ? PAL.HIDE_CALF_D : PAL.HIDE_ADULT_D;
    const c = n1 < -0.25 ? dark : base;
    return shadeRgb(c, (1.0 + grain * 1.1) * dir);
  }
  if (mat === 'bone' || mat === 'bone_fresh' || mat === 'bone_joint') {
    const fresh = mat === 'bone_fresh';
    const streak = Math.sin(pz * 0.65 + py * 0.45) * 0.55 + Math.sin(px * 0.9 - pz * 1.2) * 0.45;
    let c = fresh ? mixRgb(PAL.BONE_BASE, PAL.FAT_CREAM, 0.16) : PAL.BONE_BASE;
    if (streak > 0.52) c = PAL.BONE_HI;
    else if (streak < -0.45) c = PAL.BONE_MID;
    if (mat === 'bone_joint' && (vFrac < 0.24 || vFrac > 0.76)) c = mixRgb(c, PAL.BONE_SHADE, 0.34);
    if (!fresh && Math.sin(py * 2.8 + pz * 0.55) > 0.955 && Math.sin(px * 1.4 + pz * 0.9) > 0.2) c = PAL.BONE_CRACK;
    if (face === 'west' || face === 'down') c = mixRgb(c, PAL.BONE_SHADE, 0.26);
    return shadeRgb(c, (1.0 + grain * 0.55) * dir);
  }
  if (mat === 'bone_snap') {
    const dist = Math.hypot(uFrac - 0.5, vFrac - 0.5);
    return shadeRgb(dist < 0.34 ? PAL.BONE_MARROW : PAL.BONE_MID, (1.0 + grain) * dir);
  }
  if (mat === 'teeth') {
    const c = (Math.floor(pz * 2.5) % 2 === 0) ? PAL.TEETH_ENAMEL : mixRgb(PAL.TEETH_ENAMEL, PAL.BONE_MID, 0.32);
    return shadeRgb(c, (1.0 + grain * 0.4) * dir);
  }
  if (mat === 'socket') return shadeRgb(PAL.SOCKET_DARK, 1.0 + grain * 0.5);
  if (mat === 'hoof_bone') return shadeRgb(n1 > 0.3 ? PAL.HOOF_BONE : mixRgb(PAL.HOOF_BONE, [64,60,54], 0.35), (1.0 + grain * 0.7) * dir);
  return PAL.BONE_BASE;
}

function packAndPaintNewCubes(bones, rgb, W, H, startY, texels, isCalf) {
  const facesToPack = [];
  const FACES = ['north', 'south', 'east', 'west', 'up', 'down'];
  for (const b of bones) {
    for (const c of (b.cubes || [])) {
      const needsAll = !c.uv;
      const overrides = c._faceMat || {};
      if (!needsAll && Object.keys(overrides).length === 0) continue;
      if (!c.uv) c.uv = {};
      const [sx, sy, sz] = c.size;
      const dims = { north: [sx, sy], south: [sx, sy], east: [sz, sy], west: [sz, sy], up: [sx, sz], down: [sx, sz] };
      for (const f of FACES) {
        if (!needsAll && !overrides[f]) continue;
        const [dw, dh] = dims[f];
        const pw = Math.max(2, Math.min(36, Math.round(dw * texels)));
        const ph = Math.max(2, Math.min(36, Math.round(dh * texels)));
        facesToPack.push({ cube: c, face: f, pw, ph, mat: overrides[f] || c._mat || 'bone' });
      }
    }
  }
  facesToPack.sort((a, b) => b.ph - a.ph || b.pw - a.pw);
  let cx = 2, cy = startY, rowH = 0;
  for (const item of facesToPack) {
    if (cx + item.pw + 1 > W) { cx = 2; cy += rowH + 1; rowH = 0; }
    if (cy + item.ph > H) throw new Error(`Atlas overflow: y=${cy + item.ph} > ${H} (${facesToPack.length} faces)`);
    item.u = cx; item.v = cy; cx += item.pw + 1;
    if (item.ph > rowH) rowH = item.ph;
  }
  for (const item of facesToPack) {
    const c = item.cube, [ox, oy, oz] = c.origin, [sx, sy, sz] = c.size;
    c.uv[item.face] = { uv: [item.u, item.v], uv_size: [item.pw, item.ph] };
    for (let dy = 0; dy < item.ph; dy++) {
      const vf = (dy + 0.5) / item.ph;
      for (let dx = 0; dx < item.pw; dx++) {
        const uf = (dx + 0.5) / item.pw;
        let px = ox + sx*0.5, py = oy + sy*0.5, pz = oz + sz*0.5;
        if (item.face === 'east')       { px = ox + sx; pz = oz + (1-uf)*sz; py = oy + (1-vf)*sy; }
        else if (item.face === 'west')  { px = ox;      pz = oz + uf*sz;     py = oy + (1-vf)*sy; }
        else if (item.face === 'north') { pz = oz;      px = ox + (1-uf)*sx; py = oy + (1-vf)*sy; }
        else if (item.face === 'south') { pz = oz + sz; px = ox + uf*sx;     py = oy + (1-vf)*sy; }
        else if (item.face === 'up')    { py = oy + sy; px = ox + uf*sx;     pz = oz + vf*sz; }
        else if (item.face === 'down')  { py = oy;      px = ox + uf*sx;     pz = oz + (1-vf)*sz; }
        const col = shadeMaterialPixel(item.mat, px, py, pz, item.face, uf, vf, isCalf);
        const idx = ((item.v + dy) * W + (item.u + dx)) * 3;
        rgb[idx] = col[0]; rgb[idx+1] = col[1]; rgb[idx+2] = col[2];
      }
    }
  }
  for (const b of bones) for (const c of (b.cubes || [])) { delete c._mat; delete c._faceMat; }
  return { packedFaces: facesToPack.length, usedEndY: cy + rowH };
}

function weatherHornPixels(rgb, W, H, hornBones) {
  const seen = new Set();
  for (const b of hornBones) {
    for (const c of (b.cubes || [])) {
      for (const f of Object.values(c.uv || {})) {
        const u0 = Math.min(f.uv[0], f.uv[0]+f.uv_size[0]), v0 = Math.min(f.uv[1], f.uv[1]+f.uv_size[1]);
        const u1 = Math.max(f.uv[0], f.uv[0]+f.uv_size[0]), v1 = Math.max(f.uv[1], f.uv[1]+f.uv_size[1]);
        for (let y = Math.max(0, Math.floor(v0)); y < Math.min(H, Math.ceil(v1)); y++) {
          for (let x = Math.max(0, Math.floor(u0)); x < Math.min(W, Math.ceil(u1)); x++) {
            const key = y * W + x;
            if (seen.has(key)) continue;
            seen.add(key);
            const idx = key * 3;
            const lum = rgb[idx]*0.3 + rgb[idx+1]*0.59 + rgb[idx+2]*0.11;
            const dust = hash2(x*0.5, y*0.5, 3, 41) > 0.84 ? 0.34 : 0.16;
            const out = mixRgb([lum*0.62+52, lum*0.58+48, lum*0.52+42], PAL.BONE_MID, dust);
            rgb[idx] = out[0]; rgb[idx+1] = out[1]; rgb[idx+2] = out[2];
          }
        }
      }
    }
  }
}

function bakePoseIntoBones(bones, animBones, stageAdjust = {}) {
  const children = {};
  bones.forEach(b => { const p = b.parent || '__root__'; (children[p] = children[p] || []).push(b); });
  function shiftSubtree(b, dx, dy, dz) {
    b.pivot = [r3(b.pivot[0]+dx), r3(b.pivot[1]+dy), r3(b.pivot[2]+dz)];
    for (const c of (b.cubes || [])) {
      c.origin = [r3(c.origin[0]+dx), r3(c.origin[1]+dy), r3(c.origin[2]+dz)];
      if (c.pivot) c.pivot = [r3(c.pivot[0]+dx), r3(c.pivot[1]+dy), r3(c.pivot[2]+dz)];
    }
    for (const ch of (children[b.name] || [])) shiftSubtree(ch, dx, dy, dz);
  }
  for (const b of bones) {
    const ch = animBones[b.name];
    if (ch && ch.position) {
      const p = Array.isArray(ch.position) ? ch.position : Object.values(ch.position)[0];
      if (Math.abs(p[0]) > 1e-6 || Math.abs(p[1]) > 1e-6 || Math.abs(p[2]) > 1e-6) shiftSubtree(b, -p[0], p[1], p[2]);
    }
  }
  for (const b of bones) {
    const ch = animBones[b.name];
    const baseRot = b.rotation ? [...b.rotation] : [0, 0, 0];
    if (ch && ch.rotation) {
      const rot = Array.isArray(ch.rotation) ? ch.rotation : Object.values(ch.rotation)[0];
      baseRot[0] += rot[0]; baseRot[1] += rot[1]; baseRot[2] += rot[2];
    }
    if (stageAdjust[b.name]) {
      const adj = stageAdjust[b.name];
      baseRot[0] += adj[0]; baseRot[1] += adj[1]; baseRot[2] += adj[2];
    }
    if (baseRot.some(v => Math.abs(v) > 1e-4)) b.rotation = baseRot.map(r3);
    else delete b.rotation;
  }
  // Ground cleanly on the full carcass so minY === 0.000 on spawn (zero underground clipping!)
  const bnd = measureBounds(bones);
  if (Math.abs(bnd.min[1]) > 1e-3) {
    const dy = -bnd.min[1];
    for (const ch of (children['root'] || [])) shiftSubtree(ch, 0, dy, 0);
  }
  return bones;
}

// ============================================================================
// Shared Anatomical Skeleton Primitives
// ============================================================================
function addArchedRib(cubes, z, yTop, yBot, hw, xSign, thick, mat, opts = {}) {
  const s = xSign;
  const xSpine = s * 1.1;
  const xMid = s * (hw * 0.78);
  const xOuter = s * (hw * 0.95);
  const yUpper = yTop - (yTop - yBot) * 0.22;
  const yMid = yBot + (yTop - yBot) * 0.36;
  const yLow = yBot + (yTop - yBot) * 0.08;

  if (!opts.tipOnly) {
    const seg1 = alignedBoneBox([xSpine, yTop - 0.8, z], [xOuter * 0.94, yUpper, z], thick * 1.04, thick * 0.95, mat, 0.20);
    if (seg1) cubes.push(seg1);
  }
  if (opts.stubOnly) {
    const stubEnd = [xOuter * 0.97, yUpper - (yTop - yBot) * 0.24, z];
    const seg2 = alignedBoneBox([xOuter * 0.94, yUpper, z], stubEnd, thick * 0.98, thick * 0.88, mat, 0.12);
    if (seg2) { seg2._faceMat = { down: 'bone_snap' }; cubes.push(seg2); }
    return;
  }
  if (opts.tipOnly) {
    // Removable outer/ventral half of a hyena-snappable rib!
    const stubEnd = [xOuter * 0.97, yUpper - (yTop - yBot) * 0.22, z];
    const seg2 = alignedBoneBox(stubEnd, [xMid, yMid, z], thick * 1.0, thick * 0.92, mat, 0.16);
    const seg3 = alignedBoneBox([xMid, yMid, z], [s * (hw * 0.22), yLow, z], thick * 0.92, thick * 0.88, mat, 0.16);
    if (seg2) cubes.push(seg2);
    if (seg3) cubes.push(seg3);
    return;
  }
  const seg2 = alignedBoneBox([xOuter * 0.94, yUpper, z], [xMid, yMid, z], thick * 1.0, thick * 0.92, mat, 0.20);
  const seg3 = alignedBoneBox([xMid, yMid, z], [s * (hw * 0.22), yLow, z], thick * 0.92, thick * 0.88, mat, 0.18);
  if (seg2) cubes.push(seg2);
  if (seg3) cubes.push(seg3);
}

function addScapula(cubes, xSign, hw, yTop, yJoint, zCenter, mat, k = 1.0) {
  const s = xSign;
  const xSurf = s * (hw * 0.80), xIn = s * (hw * 0.65);
  const xs = [Math.min(xSurf, xIn), Math.max(xSurf, xIn)];
  cubes.push(mkCube([xs[0], yJoint + (yTop-yJoint)*0.48, zCenter-3.5*k], [xs[1], yTop-1.3*k, zCenter+2.6*k], mat, { rotation: [14, 0, s*-6] }));
  cubes.push(mkCube([xs[0]+s*0.08*k, yJoint-0.4*k, zCenter-2.1*k], [xs[1]+s*0.08*k, yJoint+(yTop-yJoint)*0.55, zCenter+1.3*k], mat, { rotation: [14, 0, s*-4] }));
  const xr0 = s > 0 ? xs[1]-0.08*k : xs[0]-0.82*k, xr1 = s > 0 ? xs[1]+0.82*k : xs[0]+0.08*k;
  cubes.push(mkCube([xr0, yJoint+0.8*k, zCenter-0.85*k], [xr1, yTop-2.0*k, zCenter+0.25*k], mat, { rotation: [14, 0, s*-5] }));
}

function addPelvis(cubes, hw, yTop, yHip, zFront, zBack, mat, k = 1.0) {
  const ySpine = yTop - 1.5*k;
  cubes.push(mkCube([-2.35*k, ySpine-1.2*k, zFront+2.2*k], [2.35*k, ySpine+0.75*k, zBack-1.2*k], mat));
  for (const s of [1, -1]) {
    const xWingOut = s * (hw * 0.84), xWingIn = s * 1.9*k;
    const xw = [Math.min(xWingOut, xWingIn), Math.max(xWingOut, xWingIn)];
    cubes.push(mkCube([xw[0], yHip+1.8*k, zFront], [xw[1], ySpine+0.4*k, zFront+4.3*k], mat, { rotation: [-18, s*16, s*-12] }));
    const xHip = s * (hw * 0.63);
    cubes.push(mkCube([xHip-1.25*k, yHip-1.8*k, zFront+3.2*k], [xHip+1.25*k, yHip+2.7*k, zBack-2.6*k], mat));
    const xPin = s * (hw * 0.51);
    cubes.push(mkCube([xPin-0.95*k, yHip+0.2*k, zBack-3.2*k], [xPin+0.95*k, yHip+3.1*k, zBack+0.8*k], mat, { rotation: [10, 0, 0] }));
  }
}

function buildBuffaloSkull(headBone, jawBone, isCalf, opts = {}) {
  const sc = isCalf ? 0.86 : 1.0;
  const enclosed = !!opts.enclosed; // strictly inset in X, Y, Z so 0 pixels poke through living head/jaw flesh!
  const wx = enclosed ? (isCalf ? 0.72 : 0.78) : 1.0;
  const sy = enclosed ? (isCalf ? 0.76 : 0.82) : 1.0;
  const boneMat = opts.fresh ? 'bone_fresh' : 'bone';
  const cy = isCalf ? (enclosed ? 23.6 : 24.4) : (enclosed ? 23.8 : 24.2);
  const hCubes = [];
  const addH = (lo, hi, mat, o) => { const c = mkCube(lo, hi, mat, o); if (c) hCubes.push(c); };
  addH([-4.1*sc*wx, cy-1.72*sc*sy, -22.2], [4.1*sc*wx, cy+4.2*sc*sy, -17.0], boneMat);
  addH([-3.1*sc*wx, cy-2.15*sc*sy, -17.4], [3.1*sc*wx, cy+2.8*sc*sy, -16.65], boneMat);
  addH([-1.4*sc*wx, cy-1.15*sc*sy, -16.75], [1.4*sc*wx, cy+1.2*sc*sy, -16.5], 'socket');
  addH([-4.5*sc*wx, cy+2.26*sc*sy, enclosed ? -24.1 : -25.1], [4.5*sc*wx, cy+4.95*sc*sy, -19.2], boneMat);
  if (isCalf) {
    addH([-3.7*sc*wx, cy+4.4*sc*sy, -23.1], [3.7*sc*wx, cy+5.5*sc*sy, -19.4], boneMat);
    for (const s of [1, -1]) {
      const xs = [Math.min(s*2.3*wx, s*3.5*wx), Math.max(s*2.3*wx, s*3.5*wx)];
      addH([xs[0], cy+4.9*sc*sy, -21.5], [xs[1], cy+5.85*sc*sy, -20.0], 'bone_joint');
    }
  }
  const zOrbF = enclosed ? (isCalf ? -23.7 : -24.2) : -25.35;
  for (const s of [1, -1]) {
    const xCav = [Math.min(s*2.8*sc*wx, s*4.55*sc*wx), Math.max(s*2.8*sc*wx, s*4.55*sc*wx)];
    addH([xCav[0], cy-0.52*sc*sy, zOrbF+0.45], [xCav[1], cy+2.30*sc*sy, -22.2], 'socket');
    const xRim = [Math.min(s*3.5*sc*wx, s*5.45*sc*wx), Math.max(s*3.5*sc*wx, s*5.45*sc*wx)];
    addH([xRim[0], cy+2.10*sc*sy, zOrbF], [xRim[1], cy+3.32*sc*sy, -21.8], boneMat);
    addH([xRim[0], cy-1.85*sc*sy, zOrbF+0.1], [xRim[1], cy-0.58*sc*sy, -20.4], boneMat);
    const xBar = [Math.min(s*4.25*sc*wx, s*5.28*sc*wx), Math.max(s*4.25*sc*wx, s*5.28*sc*wx)];
    addH([xBar[0], cy-0.85*sc*sy, -22.52], [xBar[1], cy+2.24*sc*sy, -21.52], boneMat);
    addH([xBar[0], cy-0.82*sc*sy, zOrbF-0.07], [xBar[1], cy+2.18*sc*sy, zOrbF+0.87], boneMat);
  }
  const zSnout = isCalf ? (enclosed ? -27.2 : -28.9) : (enclosed ? -28.4 : -30.1);
  const nasPitch = enclosed ? 6 : 12;
  const nasTipPitch = enclosed ? 8 : 16;
  addH([-2.5*sc*wx, cy+0.3*sc*sy, zSnout+1.2], [2.5*sc*wx, cy+1.85*sc*sy, -23.9], boneMat, { rotation: [nasPitch, 0, 0] });
  addH([-1.55*sc*wx, cy-0.3*sc*sy, zSnout-0.1], [1.55*sc*wx, cy+0.95*sc*sy, zSnout+2.4], boneMat, { rotation: [nasTipPitch, 0, 0] });
  addH([-1.65*sc*wx, cy-2.42*sc*sy, zSnout+0.05], [1.65*sc*wx, cy+0.05*sc*sy, -24.4], 'socket');
  for (const s of [1, -1]) {
    const xm = [Math.min(s*1.85*sc*wx, s*3.45*sc*wx), Math.max(s*1.85*sc*wx, s*3.45*sc*wx)];
    addH([xm[0], cy-3.40*sc*sy, zSnout+2.2], [xm[1], cy-0.65*sc*sy, -23.3], boneMat);
    const xp = [Math.min(s*1.25*sc*wx, s*2.30*sc*wx), Math.max(s*1.25*sc*wx, s*2.30*sc*wx)];
    addH([xp[0], cy-3.52*sc*sy, zSnout-0.05], [xp[1], cy-2.25*sc*sy, zSnout+2.7], boneMat);
    const xt = [Math.min(s*2.02*sc*wx, s*2.98*sc*wx), Math.max(s*2.02*sc*wx, s*2.98*sc*wx)];
    addH([xt[0], cy-3.95*sc*sy, zSnout+2.9], [xt[1], cy-3.02*sc*sy, -23.1], 'teeth');
  }
  addH([-2.08*sc*wx, cy-3.45*sc*sy, zSnout-0.38], [2.08*sc*wx, cy-2.32*sc*sy, zSnout+0.55], boneMat);
  addH([-1.95*sc*wx, cy-3.02*sc*sy, -24.82], [1.95*sc*wx, cy-2.08*sc*sy, -20.6], boneMat);
  headBone.cubes = hCubes;

  const jCubes = [];
  const addJ = (lo, hi, mat, o) => { const c = mkCube(lo, hi, mat, o); if (c) jCubes.push(c); };
  const jz = isCalf ? (enclosed ? -26.5 : -28.0) : (enclosed ? -27.7 : -29.2);
  const jBot = enclosed ? (isCalf ? 18.42 : 18.32) : 17.66;
  const jTop = enclosed ? 19.52 : 19.36;
  addJ([-2.32*sc*wx, jBot+0.08, jz-0.05], [2.32*sc*wx, jTop-0.08, jz+2.3], boneMat);
  addJ([-1.62*sc*wx, jTop-0.38, jz-0.18], [1.62*sc*wx, jTop+0.12, jz+0.55], 'teeth');
  for (const s of [1, -1]) {
    const xj = [Math.min(s*1.65*sc*wx, s*2.88*sc*wx), Math.max(s*1.65*sc*wx, s*2.88*sc*wx)];
    addJ([xj[0], jBot, jz+0.6], [xj[1], jTop, -19.7], boneMat);
    const xr = [Math.min(s*1.75*sc*wx, s*2.78*sc*wx), Math.max(s*1.75*sc*wx, s*2.78*sc*wx)];
    addJ([xr[0], jBot+0.7, -21.4], [xr[1], enclosed ? 21.8 : 22.8, -19.55], boneMat);
    const xtm = [Math.min(s*1.78*sc*wx, s*2.65*sc*wx), Math.max(s*1.78*sc*wx, s*2.65*sc*wx)];
    addJ([xtm[0], jTop-0.18, jz+2.3], [xtm[1], jTop+0.25, -22.2], 'teeth');
  }
  jawBone.cubes = jCubes;
}

function buildSkeletonLimbs(byName, isCalf) {
  const wU = isCalf ? 1.6 : 2.15, wL = isCalf ? 1.2 : 1.6, wK = isCalf ? 2.25 : 3.05, hToe = isCalf ? 1.3 : 1.75;
  for (const side of ['l', 'r']) {
    const f1 = byName[`leg_f${side}_1`], f2 = byName[`leg_f${side}_2`], ff = byName[`leg_f${side}_foot`];
    const fx = f1.pivot[0];
    f1.cubes = [
      mkCube([fx-wK*0.52, 19.6, -4.9], [fx+wK*0.52, 22.6, -1.5], 'bone_joint'),
      mkCube([fx-wU*0.5, 11.4, -4.4], [fx+wU*0.5, 20.2, -2.0], 'bone'),
      mkCube([fx-wK*0.5, 10.2, -4.7], [fx+wK*0.5, 12.2, -1.7], 'bone_joint'),
    ];
    f2.cubes = [
      mkCube([fx-wL*0.5, 3.7, -4.1], [fx+wL*0.5, 10.7, -2.3], 'bone'),
      mkCube([fx-wU*0.52, 2.9, -4.4], [fx+wU*0.52, 4.4, -2.0], 'bone_joint'),
    ];
    ff.cubes = [
      mkCube([fx-wL*0.45, 1.3, -4.2], [fx+wL*0.45, 3.2, -2.4], 'bone'),
      mkCube([fx-hToe-0.15, 0.0, -5.2], [fx-0.15, 1.6, -2.6], 'hoof_bone'),
      mkCube([fx+0.15, 0.0, -5.2], [fx+hToe+0.15, 1.6, -2.6], 'hoof_bone'),
    ];
    const b1 = byName[`leg_b${side}_1`], b2 = byName[`leg_b${side}_2`], bf = byName[`leg_b${side}_foot`];
    const bx = b1.pivot[0];
    b1.cubes = [
      mkCube([bx-wK*0.52, 20.6, 18.2], [bx+wK*0.52, 23.8, 21.4], 'bone_joint'),
      alignedBoneBox([bx, 21.8, 19.8], [bx, 11.4, 23.4], wU, wU, 'bone', 0.25),
      mkCube([bx-wK*0.5, 10.4, 21.9], [bx+wK*0.5, 12.6, 25.0], 'bone_joint'),
    ].filter(Boolean);
    b2.cubes = [
      mkCube([bx-wL*0.48, 10.2, 23.6], [bx+wL*0.48, 12.2, 26.2], 'bone_joint'),
      mkCube([bx-wL*0.5, 3.7, 22.4], [bx+wL*0.5, 10.8, 24.4], 'bone'),
      mkCube([bx-wU*0.52, 2.9, 22.0], [bx+wU*0.52, 4.4, 24.8], 'bone_joint'),
    ];
    bf.cubes = [
      mkCube([bx-wL*0.45, 1.3, 22.1], [bx+wL*0.45, 3.2, 24.1], 'bone'),
      mkCube([bx-hToe-0.15, 0.0, 21.0], [bx-0.15, 1.6, 23.8], 'hoof_bone'),
      mkCube([bx+0.15, 0.0, 21.0], [bx+hToe+0.15, 1.6, 23.8], 'hoof_bone'),
    ];
  }
}

// ============================================================================
// BUILDER 1: Peelable Meaty Buffalo Carcass (22 Individually Eatable Pieces!)
// Every soft & limb part (hide, steaks, scraps, head flesh -> skull reveal,
// all 4 legs -> leg bone morsel, tail, lower hide cradle, & 2 hyena ribs) can
// be bitten off until ONLY the iconic desert skull + horns + ribcage + spine remain!
// ============================================================================
function buildBuffaloPeelable(variant) {
  const isCalf = variant === 'calf';
  const baseName = isCalf ? 'buffalo_calf' : 'buffalo';
  const rawGeo = JSON.parse(fs.readFileSync(path.join(ASSETS, 'geo', 'entity', `${baseName}.geo.json`), 'utf8'))['minecraft:geometry'][0];
  const rawAnim = JSON.parse(fs.readFileSync(path.join(ASSETS, 'animations', 'entity', 'buffalo_carcass.animation.json'), 'utf8')).animations.carcass.bones;
  const srcPng = readPng(path.join(ASSETS, 'textures', 'entity', `${baseName}.png`));

  const W = rawGeo.description.texture_width;
  const H = rawGeo.description.texture_height;
  const rgb = new Uint8Array(srcPng.rgb);
  const bones = flipGameFaces(rawGeo.bones);
  const byName = {};
  bones.forEach(b => byName[b.name] = b);

  const hwC = isCalf ? 6.4 : 9.8;
  const hwH = isCalf ? 6.1 : 9.4;
  const yB = isCalf ? 15.0 : 12.8;
  const yBH = isCalf ? 32.0 : 35.6;
  const yBL = isCalf ? 31.4 : 33.0;
  const ribT = isCalf ? 0.95 : 1.32;

  const pieceMeta = [];
  function addPiece(id, label, parentName, layer, requires, morsel, cubes, extraBones = null) {
    const parent = byName[parentName];
    const cleanCubes = (cubes || []).filter(Boolean);
    const bn = { name: id, parent: parentName, pivot: [...parent.pivot], cubes: cleanCubes };
    bones.push(bn);
    byName[id] = bn;
    pieceMeta.push({
      id, label, parent: parentName, layer, requires, morsel,
      bones: extraBones ? [id, ...extraBones] : [id],
      bit: pieceMeta.length,
    });
    return bn;
  }

  // --------------------------------------------------------------------------
  // 1. PERMANENT DESERT SKELETON CORE (Skull + Horns + Spine + Double-Sided Ribcage + Scapula + Pelvis)
  // --------------------------------------------------------------------------
  // --- CHEST: move lower (-X) hide cradle into peelable `piece_hide_under_chest`, keep full double-sided skeleton core! ---
  const chestUnderHide = [];
  let cTier = 0;
  for (const c of byName.chest.cubes) {
    const [ox, , ] = c.origin, [sx, , ] = c.size;
    const hiX = ox + sx;
    if (ox > 3.5) continue;
    if (ox < -2.0 && hiX > 1.5) {
      cTier++;
      const jit = ((cTier % 5) - 2) * 0.12;
      const cutX = (isCalf ? -2.2 : -3.4) + jit;
      c.size[0] = r3(Math.max(1.8, cutX - ox));
      c._faceMat = { east: 'cavity' };
      chestUnderHide.push(c);
    } else {
      chestUnderHide.push(c);
    }
  }
  const chestCore = [];
  for (let z = -11.6; z <= 1.4; z += (isCalf ? 2.8 : 3.2)) {
    chestCore.push(mkCube([-1.32, yBH-(isCalf?5.0:6.2), z], [1.32, yBH-(isCalf?2.7:3.5), z+2.25], 'bone'));
    const hf = 1.0 - Math.min(1.0, Math.abs(z + 4.8) / 9.5);
    const spH = isCalf ? (1.4 + hf * 0.9) : (1.7 + hf * 2.5);
    chestCore.push(mkCube([-0.62, yBH-(isCalf?2.9:3.8), z+0.48], [0.62, yBH-(isCalf?2.9:3.8)+spH, z+1.82], 'bone'));
  }
  chestCore.push(mkCube([-1.05, yB+1.5, -9.6], [1.05, yB+2.9, 1.4], 'bone'));
  const chestRibZs = isCalf ? [-8.2, -5.4, -2.6, 0.2] : [-8.8, -5.6, -2.4, 0.8];
  chestRibZs.forEach((rz, idx) => {
    // Both lower (-X) ribs AND upper (+X) ribs sit in the permanent desert ribcage core!
    addArchedRib(chestCore, rz, yBH-(isCalf?3.5:4.3), yB+2.0, hwC*0.86, -1, ribT, 'bone_fresh');
    addArchedRib(chestCore, rz, yBH-(isCalf?3.5:4.3), yB+2.0, hwC*0.86, +1, ribT, 'bone_fresh', { stubOnly: idx === 2 });
  });
  addScapula(chestCore, +1, hwC*0.92, yBH-1.8, 21.0, -4.4, 'bone');
  addScapula(chestCore, -1, hwC*0.92, yBH-1.8, 21.0, -4.4, 'bone');
  byName.chest.cubes = chestCore.filter(Boolean);

  // --- HIPS: move lower (-X) hide cradle into peelable `piece_hide_under_hips`, keep full spine + rear ribs + pelvis! ---
  const hipsUnderHide = [];
  let hTier = 0;
  for (const c of byName.hips.cubes) {
    const [ox, , oz] = c.origin, [sx, , sz] = c.size;
    const hiX = ox + sx, cz = oz + sz * 0.5;
    if (ox > 3.5) continue;
    if (ox < -2.0 && hiX > 1.5 && cz < 25.4) {
      hTier++;
      const jit = ((hTier % 5) - 2) * 0.12;
      const cutX = (cz > 16.0 ? (isCalf ? -1.4 : -2.2) : (isCalf ? -2.2 : -3.4)) + jit;
      c.size[0] = r3(Math.max(1.8, cutX - ox));
      c._faceMat = { east: cz > 16.0 ? 'hide_inner' : 'cavity' };
      hipsUnderHide.push(c);
    } else {
      hipsUnderHide.push(c);
    }
  }
  const hipsCore = [];
  for (let z = 3.2; z <= 22.0; z += (isCalf ? 2.9 : 3.3)) {
    hipsCore.push(mkCube([-1.28, yBL-(isCalf?4.3:5.3), z], [1.28, yBL-(isCalf?2.0:2.6), z+2.35], 'bone'));
    hipsCore.push(mkCube([-0.58, yBL-(isCalf?2.2:2.8), z+0.48], [0.58, yBL-(isCalf?0.6:0.9), z+1.75], 'bone'));
    if (z >= 10.0 && z <= 18.0) hipsCore.push(mkCube([-3.0, yBL-(isCalf?3.7:4.5), z+0.55], [3.0, yBL-(isCalf?2.7:3.4), z+1.75], 'bone'));
  }
  const hipRibZs = isCalf ? [4.4, 7.4, 10.4] : [4.0, 7.2, 10.4];
  hipRibZs.forEach((rz, idx) => {
    addArchedRib(hipsCore, rz, yBL-(isCalf?2.8:3.6), yB+2.5, hwH*0.82, -1, ribT, 'bone_fresh');
    addArchedRib(hipsCore, rz, yBL-(isCalf?2.8:3.6), yB+2.5, hwH*0.82, +1, ribT, 'bone_fresh', { stubOnly: idx === 1 });
  });
  addPelvis(hipsCore, hwH*0.92, yBL, 21.8, 16.4, 26.6, 'bone');
  // Small bony tail sacrum nub at rear of pelvis
  hipsCore.push(mkCube([-0.75, yBL-5.4, 26.4], [0.75, yBL-3.8, 28.6], 'bone'));
  byName.hips.cubes = hipsCore.filter(Boolean);

  // --- NECK: move lower (-X) neck hide into peelable `piece_hide_neck`, keep cervical vertebrae core! ---
  const neckUnderHide = [];
  for (const c of byName.neck.cubes) {
    const [ox, , ] = c.origin, [sx, , ] = c.size;
    if (ox < -1.0 && ox + sx > 1.0) {
      c.size[0] = r3(Math.max(1.6, (isCalf ? -0.8 : -1.4) - ox));
      c._faceMat = { east: 'hide_inner' };
    }
    neckUnderHide.push(c);
  }
  const neckCore = [];
  for (let z = -19.12; z <= -11.4; z += 2.6) {
    neckCore.push(mkCube([-1.55, 23.0, z], [1.55, 26.3, z+1.95], 'bone'));
    neckCore.push(mkCube([-2.45, 24.0, z+0.4], [2.45, 25.4, z+1.45], 'bone'));
  }
  byName.neck.cubes = neckCore.filter(Boolean);

  // --- HEAD & JAW: Permanent enclosed 3D Skull + Mandible inside `head` & `jaw`, while living flesh moves into `piece_head_flesh`! ---
  const livingHeadCubes = byName.head.cubes;
  const livingJawCubes = byName.jaw.cubes;
  buildBuffaloSkull(byName.head, byName.jaw, isCalf, { enclosed: true, fresh: true });
  const headFleshBone = { name: 'piece_head_flesh', parent: 'head', pivot: [...byName.head.pivot], cubes: livingHeadCubes };
  const jawFleshBone = { name: 'piece_jaw_flesh', parent: 'jaw', pivot: [...byName.jaw.pivot], cubes: livingJawCubes };
  bones.push(headFleshBone, jawFleshBone);
  byName.piece_head_flesh = headFleshBone;
  byName.piece_jaw_flesh = jawFleshBone;
  // Re-parent living head soft-parts (ears, eyes, lids, pupils, brows) to `piece_head_flesh` & tongue to `piece_jaw_flesh`!
  for (const sn of ['ear_left','ear_right','eye_left','eye_right','pupil_left','pupil_right','lid_left','lid_right','ulid_left','ulid_right','brow_left','brow_right']) {
    if (byName[sn]) byName[sn].parent = 'piece_head_flesh';
  }
  if (byName.tongue) byName.tongue.parent = 'piece_jaw_flesh';

  // --- UPPER (+X) LEG BONES CORE inside removable `piece_leg_*_whole` wrappers! ---
  const wU = isCalf ? 1.55 : 2.05, wK = isCalf ? 2.15 : 2.9;
  const flX = byName.leg_fl_1.pivot[0];
  byName.leg_fl_1.cubes = [
    mkCube([flX-wK*0.5, 19.6, -4.8], [flX+wK*0.5, 22.5, -1.6], 'bone_joint'),
    mkCube([flX-wU*0.5, 11.4, -4.3], [flX+wU*0.5, 20.2, -2.0], 'bone_fresh'),
    mkCube([flX-wK*0.5, 10.2, -4.6], [flX+wK*0.5, 12.2, -1.8], 'bone_joint'),
  ];
  const blX = byName.leg_bl_1.pivot[0];
  byName.leg_bl_1.cubes = [
    mkCube([blX-wK*0.5, 20.6, 18.2], [blX+wK*0.5, 23.7, 21.3], 'bone_joint'),
    alignedBoneBox([blX, 21.8, 19.8], [blX, 11.4, 23.4], wU, wU, 'bone_fresh', 0.22),
    mkCube([blX-wK*0.5, 10.4, 22.0], [blX+wK*0.5, 12.6, 24.9], 'bone_joint'),
  ].filter(Boolean);

  // Insert peelable parent wrapper bones for all 4 limbs + tail so predators can literally tear legs & tail off!
  function wrapBoneAsPiece(wrapperId, targetBoneName) {
    const t = byName[targetBoneName];
    const p = byName[t.parent];
    const w = { name: wrapperId, parent: t.parent, pivot: [...p.pivot], cubes: [] };
    bones.push(w);
    byName[wrapperId] = w;
    t.parent = wrapperId;
    return w;
  }
  wrapBoneAsPiece('piece_leg_front_whole', 'leg_fl_1');
  wrapBoneAsPiece('piece_leg_hind_whole', 'leg_bl_1');
  wrapBoneAsPiece('piece_leg_lower_front', 'leg_fr_1');
  wrapBoneAsPiece('piece_leg_lower_hind', 'leg_br_1');
  wrapBoneAsPiece('piece_tail', 'tail_1');

  // --------------------------------------------------------------------------
  // 2. 22 INDIVIDUALLY PEELABLE `piece_*` BONES!
  // --------------------------------------------------------------------------
  // [0] Outer Flank Hide (Stage-1 open flank bite frame!)
  addPiece('piece_hide_flank', 'Mid-Flank Hide', 'hips', 'hide', [], 'fresh_steak', [
    mkCube([isCalf?-2.1:-3.3, yBL-(isCalf?5.4:6.4), 2.7], [hwH*1.02, yBL+(isCalf?0.2:0.5), 15.65], 'hide_coat', { faceMat: { down: 'meat_edge', west: 'hide_inner' } }),
    mkCube([isCalf?-2.1:-3.3, yB-0.2, 2.76], [hwH*1.00, yB+(isCalf?5.0:6.2), 15.58], 'hide_coat', { faceMat: { up: 'meat_edge', west: 'hide_inner' } }),
    mkCube([isCalf?3.6:5.4, yB+(isCalf?4.8:6.0), 2.2], [hwH*1.01, yBL-(isCalf?5.2:6.2), 5.0], 'hide_coat', { faceMat: { south: 'meat_edge', west: 'hide_inner' } }),
    mkCube([isCalf?3.6:5.4, yB+(isCalf?4.8:6.0), 13.0], [hwH*1.01, yBL-(isCalf?5.2:6.2), 16.0], 'hide_coat', { faceMat: { north: 'meat_edge', west: 'hide_inner' } }),
  ]);

  // [1] Outer Chest / Ribcage Hide
  addPiece('piece_hide_chest', 'Chest & Rib Hide', 'chest', 'hide', [], 'fresh_steak', [
    mkCube([hwC*0.84, yB+2.2, -5.8], [hwC*1.05, yBH-4.4, 2.55], 'hide_coat', { faceMat: { west: 'hide_inner' } }),
    mkCube([isCalf?-2.1:-3.3, yB-0.4, -5.72], [hwC*0.96, yB+3.6, 2.48], 'hide_coat', { faceMat: { west: 'hide_inner' } }),
    mkCube([isCalf?-2.1:-3.3, yBH-5.4, -5.68], [hwC*0.94, yBH+(isCalf?0.2:0.6), 2.44], 'hide_coat', { faceMat: { west: 'hide_inner' } }),
  ]);

  // [2] Outer Shoulder & Withers Hide
  addPiece('piece_hide_shoulder', 'Shoulder & Hump Hide', 'chest', 'hide', [], 'fresh_steak', [
    mkCube([hwC*0.85, yB+2.0, -12.8], [hwC*1.07, yBH-3.2, -5.4], 'hide_coat', { faceMat: { west: 'hide_inner' } }),
    mkCube([isCalf?-2.1:-3.3, yBH-4.2, -12.4], [hwC*0.92, yBH+(isCalf?0.3:0.9), -5.48], 'hide_coat', { faceMat: { west: 'hide_inner' } }),
    mkCube([isCalf?-2.1:-3.3, yB-1.2, -12.3], [hwC*0.90, yB+3.2, -5.54], 'hide_coat', { faceMat: { west: 'hide_inner' } }),
  ]);

  // [3] Outer Rump / Haunch Hide
  addPiece('piece_hide_haunch', 'Rump & Haunch Hide', 'hips', 'hide', [], 'fresh_steak', [
    mkCube([hwH*0.82, yB+2.6, 15.8], [hwH*1.04, yBL-2.8, 25.9], 'hide_coat', { faceMat: { west: 'hide_inner' } }),
    mkCube([isCalf?-2.1:-3.3, yBL-3.8, 15.88], [hwH*0.90, yBL+0.4, 25.5], 'hide_coat', { faceMat: { west: 'hide_inner' } }),
    mkCube([isCalf?-2.1:-3.3, yB+0.4, 15.94], [hwH*0.88, yB+4.0, 24.9], 'hide_coat', { faceMat: { west: 'hide_inner' } }),
  ]);

  // [4] Outer Neck Hide (includes lower neck hide so peeling reveals clean cervical vertebrae!)
  addPiece('piece_hide_neck', 'Neck Hide', 'neck', 'hide', ['piece_hide_shoulder'], 'fresh_steak', [
    ...neckUnderHide,
    mkCube([isCalf?-0.7:-1.3, 18.2, -19.8], [isCalf?5.0:7.7, isCalf?31.4:33.6, -9.6], 'hide_coat', { faceMat: { west: 'hide_inner' } }),
    mkCube([isCalf?-0.6:-1.2, isCalf?29.8:31.4, -18.8], [isCalf?4.4:6.8, isCalf?32.6:34.6, -10.2], 'hide_coat', { faceMat: { west: 'hide_inner' } }),
  ]);

  // [5..9] Prime Marbled Steaks
  addPiece('piece_meat_flank', 'Belly & Loin Steak', 'hips', 'meat', ['piece_hide_flank'], 'fresh_steak', [
    mkCube([isCalf?3.5:5.4, yB+(isCalf?4.4:5.4), 3.6], [hwH*0.88, yBL-(isCalf?4.6:5.4), 14.8], 'meat_fresh'),
    mkCube([isCalf?1.6:2.4, yBL-(isCalf?5.4:6.4), 4.0], [hwH*0.76, yBL-(isCalf?1.6:2.0), 15.0], 'meat_fresh'),
  ]);
  addPiece('piece_meat_ribs_front', 'Front Rib Rack', 'chest', 'meat', ['piece_hide_chest'], 'fresh_steak', [
    mkCube([hwC*0.54, yB+3.6, -6.2], [hwC*0.86, yBH-5.6, -1.6], 'meat_fresh'),
    mkCube([isCalf?0.8:1.2, yBH-6.2, -6.0], [hwC*0.74, yBH-2.2, -1.68], 'meat_fresh'),
  ]);
  addPiece('piece_meat_ribs_mid', 'Mid Rib Rack', 'chest', 'meat', ['piece_hide_chest'], 'fresh_steak', [
    mkCube([hwC*0.52, yB+3.8, -1.5], [hwC*0.85, yBH-5.4, 2.8], 'meat_fresh'),
    mkCube([isCalf?0.8:1.2, yBH-6.0, -1.42], [hwC*0.72, yBH-2.0, 2.72], 'meat_fresh'),
  ]);
  addPiece('piece_meat_shoulder', 'Shoulder Chuck Steak', 'chest', 'meat', ['piece_hide_shoulder'], 'fresh_steak', [
    mkCube([isCalf?1.8:2.8, yB+3.4, -12.0], [hwC*0.86, yBH-3.8, -5.8], 'meat_fresh'),
    mkCube([-0.6, yBH-(isCalf?4.8:6.0), -11.4], [hwC*0.66, yBH-1.2, -5.88], 'meat_fresh'),
  ]);
  addPiece('piece_meat_haunch', 'Prime Rump Steak', 'hips', 'meat', ['piece_hide_haunch'], 'fresh_steak', [
    mkCube([isCalf?1.8:2.8, yB+4.4, 15.6], [hwH*0.84, yBL-2.8, 24.8], 'meat_fresh'),
    mkCube([isCalf?0.4:0.8, yBL-(isCalf?4.2:5.2), 16.0], [hwH*0.72, yBL-1.2, 24.4], 'meat_fresh'),
  ]);

  // [10..11] Upper Leg Meat Sleeves (fur-coated on outer +X face so Fresh looks 100% intact until peeled!)
  addPiece('piece_meat_leg_front', 'Upper Foreleg Meat', 'leg_fl_1', 'meat', ['piece_hide_shoulder'], 'fresh_steak', [
    mkCube([flX-(isCalf?1.8:2.55), 12.2, isCalf?-5.8:-6.5], [flX+(isCalf?1.75:2.75), isCalf?19.8:22.4, isCalf?-0.8:-0.3], 'meat_fresh', {
      faceMat: { north: 'hide_coat', south: 'hide_coat', east: 'hide_coat' }
    }),
  ]);
  addPiece('piece_meat_leg_hind', 'Hind Thigh Drumstick', 'leg_bl_1', 'meat', ['piece_hide_haunch'], 'fresh_steak', [
    mkCube([blX-(isCalf?1.85:2.7), 13.8, isCalf?17.0:16.5], [blX+(isCalf?1.8:2.85), isCalf?20.6:23.6, isCalf?23.8:24.3], 'meat_fresh', {
      faceMat: { north: 'hide_coat', south: 'hide_coat', east: 'hide_coat' }
    }),
  ]);

  // [12..13] Inner Scraps (Neck & Loin Jerky)
  addPiece('piece_meat_neck', 'Neck Meat Strip', 'neck', 'scrap', ['piece_hide_neck'], 'dried_scrap', [
    mkCube([isCalf?0.8:1.4, 21.8, -18.6], [isCalf?3.4:5.0, 28.6, -10.8], 'meat_dried'),
  ]);
  addPiece('piece_scrap_loin', 'Spine & Rib Scraps', 'hips', 'scrap', ['piece_meat_flank', 'piece_meat_ribs_mid'], 'dried_scrap', [
    mkCube([-1.05, yBL-(isCalf?3.45:4.25), 6.2], [1.95, yBL-(isCalf?1.55:1.95), 15.2], 'meat_dried'),
    mkCube([hwH*0.44, yB+5.6, 5.8], [hwH*0.80, yB+9.6, 8.6], 'meat_dried'),
  ]);

  // [14] Head Flesh, Cheeks & Ears -> peels right off to reveal the 3D Bony Skull underneath!!
  pieceMeta.push({
    id: 'piece_head_flesh', label: 'Head Flesh & Ears (Reveals Skull!)',
    parent: 'head', layer: 'scrap', requires: ['piece_hide_neck'], morsel: 'dried_scrap',
    bones: ['piece_head_flesh', 'piece_jaw_flesh'], bit: pieceMeta.length,
  });

  // [15] Tail (eaten/pulled off by scavengers once rump is open)
  pieceMeta.push({
    id: 'piece_tail', label: 'Tail & Switch',
    parent: 'hips', layer: 'scrap', requires: ['piece_hide_haunch'], morsel: 'dried_scrap',
    bones: ['piece_tail'], bit: pieceMeta.length,
  });

  // [16..19] Detachable Whole Legs -> torn off into the 4th Leg Bone Mouth Morsel!!
  pieceMeta.push({
    id: 'piece_leg_front_whole', label: 'Upper Front Leg (Detach!)',
    parent: 'chest', layer: 'limb', requires: ['piece_meat_leg_front'], morsel: 'leg_bone',
    bones: ['piece_leg_front_whole'], bit: pieceMeta.length,
  });
  pieceMeta.push({
    id: 'piece_leg_hind_whole', label: 'Upper Hind Leg (Detach!)',
    parent: 'hips', layer: 'limb', requires: ['piece_meat_leg_hind'], morsel: 'leg_bone',
    bones: ['piece_leg_hind_whole'], bit: pieceMeta.length,
  });
  pieceMeta.push({
    id: 'piece_leg_lower_front', label: 'Lower Front Leg (Drag Off!)',
    parent: 'chest', layer: 'limb', requires: ['piece_meat_shoulder'], morsel: 'leg_bone',
    bones: ['piece_leg_lower_front'], bit: pieceMeta.length,
  });
  pieceMeta.push({
    id: 'piece_leg_lower_hind', label: 'Lower Hind Leg (Drag Off!)',
    parent: 'hips', layer: 'limb', requires: ['piece_meat_haunch'], morsel: 'leg_bone',
    bones: ['piece_leg_lower_hind'], bit: pieceMeta.length,
  });

  // [20] Lower Hide Cradle (Chest + Hips underside pelt — peeling leaves pure desert skull & ribcage!)
  const underChestBone = { name: 'piece_hide_under_chest', parent: 'chest', pivot: [...byName.chest.pivot], cubes: chestUnderHide };
  const underHipsBone  = { name: 'piece_hide_under_hips',  parent: 'hips',  pivot: [...byName.hips.pivot],  cubes: hipsUnderHide };
  bones.push(underChestBone, underHipsBone);
  byName.piece_hide_under_chest = underChestBone;
  byName.piece_hide_under_hips = underHipsBone;
  pieceMeta.push({
    id: 'piece_hide_under_chest', label: 'Lower Pelt & Belly Floor',
    parent: 'chest', layer: 'scrap', requires: ['piece_meat_flank', 'piece_meat_ribs_front', 'piece_meat_haunch'], morsel: 'dried_scrap',
    bones: ['piece_hide_under_chest', 'piece_hide_under_hips'], bit: pieceMeta.length,
  });

  // [21..22] Hyena-Snappable Upper Ribs!
  const rib1Cubes = [];
  addArchedRib(rib1Cubes, chestRibZs[2], yBH-(isCalf?3.5:4.3), yB+2.0, hwC*0.86, +1, ribT, 'bone_fresh', { tipOnly: true });
  addPiece('piece_rib_1', 'Chest Rib Bone (Snap Off!)', 'chest', 'bone', ['piece_meat_ribs_mid'], 'rib_bone', rib1Cubes);

  const rib2Cubes = [];
  addArchedRib(rib2Cubes, hipRibZs[1], yBL-(isCalf?2.8:3.6), yB+2.5, hwH*0.82, +1, ribT, 'bone_fresh', { tipOnly: true });
  addPiece('piece_rib_2', 'Loin Rib Bone (Snap Off!)', 'hips', 'bone', ['piece_meat_flank'], 'rib_bone', rib2Cubes);

  // Seal calf eyelids shut & fold lower ear back along the neck so it doesn't prop the calf up
  const animCopy = JSON.parse(JSON.stringify(rawAnim));
  if (isCalf) {
    if (animCopy.lid_left && animCopy.lid_left.position) animCopy.lid_left.position[1] -= 0.28;
    if (animCopy.lid_right && animCopy.lid_right.position) animCopy.lid_right.position[1] -= 0.28;
  }
  bakePoseIntoBones(bones, animCopy, isCalf ? { ear_right: [0, 72, 0] } : {});

  // Compute exact 3D bite center for each piece (handles multi-bone pieces like legs, head flesh, tail!)
  for (const pm of pieceMeta) {
    pm.centerPx = measureBoneSubtreeCenter(bones, pm.bones);
  }

  const startY = isCalf ? 154 : 264;
  const texels = isCalf ? 0.90 : 1.15;
  const packInfo = packAndPaintNewCubes(bones, rgb, W, H, startY, texels, isCalf);
  const bounds = measureBounds(bones);
  const coreBounds = measureBounds(bones, 'piece_');
  const clashes = checkFaceClashes(bones, true);
  for (const b of bones) for (const c of (b.cubes || [])) delete c._carcassMod;
  const totalCubes = bones.reduce((a, b) => a + (b.cubes ? b.cubes.length : 0), 0);

  return {
    name: `remains_${baseName}_meaty`,
    variant, kind: 'meaty',
    width: W, height: H,
    bones, rgb, totalCubes, bounds, coreBounds, clashes, packInfo,
    pieces: pieceMeta,
    visibleBounds: [rawGeo.description.visible_bounds_width, rawGeo.description.visible_bounds_height, rawGeo.description.visible_bounds_offset],
  };
}

// ============================================================================
// BUILDER 2: Desert-Authentic Stage 4 Sun-Bleached Skeleton!
// Iconic savanna remnant: Skull & Horns + Spine + Tall Hump + Arched Ribcage
// + Dual Scapulae + Pelvis (legs already dragged off!) + 1 Loose Femur beside it!
// ============================================================================
function buildBuffaloBones(variant) {
  const isCalf = variant === 'calf';
  const baseName = isCalf ? 'buffalo_calf' : 'buffalo';
  const rawGeo = JSON.parse(fs.readFileSync(path.join(ASSETS, 'geo', 'entity', `${baseName}.geo.json`), 'utf8'))['minecraft:geometry'][0];
  const rawAnim = JSON.parse(fs.readFileSync(path.join(ASSETS, 'animations', 'entity', 'buffalo_carcass.animation.json'), 'utf8')).animations.carcass.bones;
  const srcPng = readPng(path.join(ASSETS, 'textures', 'entity', `${baseName}.png`));

  const W = rawGeo.description.texture_width;
  const H = rawGeo.description.texture_height;
  const rgb = new Uint8Array(srcPng.rgb);
  const bones = flipGameFaces(rawGeo.bones);
  const byName = {};
  bones.forEach(b => byName[b.name] = b);

  const hwC = isCalf ? 6.4 : 9.8, hwH = isCalf ? 6.1 : 9.4;
  const yB = isCalf ? 15.0 : 12.8, yBH = isCalf ? 32.0 : 35.6, yBL = isCalf ? 31.4 : 33.0;
  const ribT = isCalf ? 0.95 : 1.35;

  if (!isCalf) weatherHornPixels(rgb, W, H, [byName.horns]);
  // Clear all soft parts AND all 4 dragged-off legs + tail fur!
  for (const bn of [
    'ear_left','ear_right','eye_left','eye_right','pupil_left','pupil_right',
    'lid_left','lid_right','ulid_left','ulid_right','brow_left','brow_right','tongue','tongue_tip',
    'leg_fl_1','leg_fl_2','leg_fl_foot','leg_fr_1','leg_fr_2','leg_fr_foot',
    'leg_bl_1','leg_bl_2','leg_bl_foot','leg_br_1','leg_br_2','leg_br_foot',
    'tail_1','tail_2','tail_3',
  ]) {
    if (byName[bn]) byName[bn].cubes = [];
  }
  buildBuffaloSkull(byName.head, byName.jaw, isCalf, { enclosed: false, fresh: false });

  // Cervical neck vertebrae
  const nCubes = [];
  for (let z = -19.2; z <= -11.4; z += 2.5) {
    nCubes.push(mkCube([-1.65, 23.0, z], [1.65, 26.4, z+1.9], 'bone'));
    nCubes.push(mkCube([-2.7, 24.0, z+0.4], [2.7, 25.5, z+1.4], 'bone'));
    nCubes.push(mkCube([-0.6, 26.2, z+0.4], [0.6, 27.9, z+1.5], 'bone'));
  }
  byName.neck.cubes = nCubes.filter(Boolean);

  // Thoracic spine + tall withers hump spines + sternum + arched double-sided ribcage + scapulae
  const cCubes = [];
  for (let z = -12.0; z <= 1.6; z += (isCalf ? 2.7 : 3.2)) {
    cCubes.push(mkCube([-1.35, yBH-(isCalf?5.2:6.4), z], [1.35, yBH-(isCalf?2.8:3.6), z+2.3], 'bone'));
    const hf = 1.0 - Math.min(1.0, Math.abs(z+4.8)/9.5);
    const spH = isCalf ? (1.6+hf*1.1) : (2.2+hf*4.0);
    cCubes.push(mkCube([-0.65, yBH-(isCalf?3.0:3.9), z+0.5], [0.65, yBH-(isCalf?3.0:3.9)+spH, z+1.9], 'bone'));
  }
  cCubes.push(mkCube([-1.05, yB+1.4, -9.8], [1.05, yB+2.9, 1.4], 'bone'));
  const chestRibZs = isCalf ? [-8.4, -5.6, -2.8, 0.0] : [-9.0, -5.8, -2.6, 0.6];
  chestRibZs.forEach((rz, idx) => {
    addArchedRib(cCubes, rz, yBH-(isCalf?3.8:4.6), yB+1.8, hwC*0.92, -1, ribT, 'bone');
    addArchedRib(cCubes, rz, yBH-(isCalf?3.8:4.6), yB+1.8, hwC*0.92, +1, ribT, 'bone', { stubOnly: idx === 2 });
  });
  addScapula(cCubes, +1, hwC, yBH-1.5, 21.0, -4.4, 'bone');
  addScapula(cCubes, -1, hwC, yBH-1.5, 21.0, -4.4, 'bone');
  byName.chest.cubes = cCubes.filter(Boolean);

  // Lumbar spine + rear ribs + broad pelvis + bony tail stub
  const hCubes = [];
  for (let z = 3.2; z <= 22.0; z += (isCalf ? 2.8 : 3.3)) {
    hCubes.push(mkCube([-1.3, yBL-(isCalf?4.4:5.4), z], [1.3, yBL-(isCalf?2.0:2.6), z+2.4], 'bone'));
    hCubes.push(mkCube([-0.6, yBL-(isCalf?2.3:2.9), z+0.5], [0.6, yBL-(isCalf?0.6:0.8), z+1.8], 'bone'));
    if (z >= 10.0 && z <= 18.0) hCubes.push(mkCube([-3.2, yBL-(isCalf?3.8:4.6), z+0.6], [3.2, yBL-(isCalf?2.8:3.5), z+1.8], 'bone'));
  }
  const hipRibZs = isCalf ? [4.4, 7.4, 10.4] : [3.8, 7.0, 10.2];
  hipRibZs.forEach((rz, idx) => {
    addArchedRib(hCubes, rz, yBL-(isCalf?3.0:3.8), yB+2.4, hwH*0.86, -1, ribT, 'bone');
    addArchedRib(hCubes, rz, yBL-(isCalf?3.0:3.8), yB+2.4, hwH*0.86, +1, ribT, 'bone', { stubOnly: idx === 1 });
  });
  addPelvis(hCubes, hwH, yBL, 21.8, 16.4, 26.8, 'bone');
  hCubes.push(mkCube([-0.75, yBL-5.2, 26.4], [0.75, yBL-3.6, 29.0], 'bone'));
  byName.hips.cubes = hCubes.filter(Boolean);

  // 3 hyena-snappable bone pieces on Stage 4: 2 upper ribs + 1 loose weathered femur lying on the ground beside the pelvis!
  const pieceMeta = [];
  const r1 = [], r2 = [];
  addArchedRib(r1, chestRibZs[2], yBH-(isCalf?3.8:4.6), yB+1.8, hwC*0.92, +1, ribT, 'bone', { tipOnly: true });
  addArchedRib(r2, hipRibZs[1], yBL-(isCalf?3.0:3.8), yB+2.4, hwH*0.86, +1, ribT, 'bone', { tipOnly: true });
  bones.push({ name: 'piece_rib_1', parent: 'chest', pivot: [...byName.chest.pivot], cubes: r1.filter(Boolean) });
  bones.push({ name: 'piece_rib_2', parent: 'hips', pivot: [...byName.hips.pivot], cubes: r2.filter(Boolean) });
  pieceMeta.push({ id: 'piece_rib_1', label: 'Bleached Chest Rib', parent: 'chest', layer: 'bone', requires: [], morsel: 'rib_bone', bones: ['piece_rib_1'], bit: 0 });
  pieceMeta.push({ id: 'piece_rib_2', label: 'Bleached Loin Rib', parent: 'hips', layer: 'bone', requires: [], morsel: 'rib_bone', bones: ['piece_rib_2'], bit: 1 });

  bakePoseIntoBones(bones, rawAnim, { jaw: [7, 0, 0], head: [3, 0, 5] });

  // Loose weathered femur resting flat on the desert sand right beside the pelvis (added AFTER skeleton grounding so BOTH sit strictly at Y=0.000!)
  const fLen = isCalf ? 9.5 : 13.5, fW = isCalf ? 1.5 : 2.1, fK = isCalf ? 2.3 : 3.2;
  const fX = isCalf ? 10.5 : 15.5, fZ = isCalf ? 14.0 : 18.0;
  bones.push({
    name: 'piece_loose_femur', parent: 'root', pivot: [fX, 0, fZ], rotation: [0, 26, 0],
    cubes: [
      mkCube([fX - fK*0.5, 0.0, fZ - fLen*0.5 - 1.2], [fX + fK*0.5, fK*0.82, fZ - fLen*0.5 + 1.4], 'bone_joint'),
      mkCube([fX - fW*0.5, 0.35, fZ - fLen*0.5 + 1.0], [fX + fW*0.5, fW*0.95 + 0.35, fZ + fLen*0.5 - 1.0], 'bone'),
      mkCube([fX - fK*0.52, 0.0, fZ + fLen*0.5 - 1.4], [fX + fK*0.52, fK*0.85, fZ + fLen*0.5 + 1.2], 'bone_joint'),
    ],
  });
  pieceMeta.push({ id: 'piece_loose_femur', label: 'Scattered Femur Bone', parent: 'root', layer: 'bone', requires: [], morsel: 'leg_bone', bones: ['piece_loose_femur'], bit: 2 });
  for (const pm of pieceMeta) pm.centerPx = measureBoneSubtreeCenter(bones, pm.bones);

  const startY = isCalf ? 154 : 264;
  const texels = isCalf ? 1.0 : 1.45;
  const packInfo = packAndPaintNewCubes(bones, rgb, W, H, startY, texels, isCalf);
  const bounds = measureBounds(bones);
  const coreBounds = measureBounds(bones, 'piece_');
  const clashes = checkFaceClashes(bones, true);
  for (const b of bones) for (const c of (b.cubes || [])) delete c._carcassMod;
  const totalCubes = bones.reduce((a, b) => a + (b.cubes ? b.cubes.length : 0), 0);

  return {
    name: `remains_${baseName}_bones`,
    variant, kind: 'bones',
    width: W, height: H,
    bones, rgb, totalCubes, bounds, coreBounds, clashes, packInfo,
    pieces: pieceMeta,
    visibleBounds: [rawGeo.description.visible_bounds_width, rawGeo.description.visible_bounds_height, rawGeo.description.visible_bounds_offset],
  };
}

// ============================================================================
// BUILDER 3: 4 Shared Held Predator Mouth Morsels (mounted on `carry` socket!)
// ============================================================================
function buildSharedMorsels() {
  const specs = [
    {
      id: 'fresh_steak',
      name: 'carcass_chunk_fresh',
      label: 'Fresh Marbled Steak',
      cubes: [
        mkCube([-3.2, -1.3, -1.9], [3.2, 1.3, 1.9], 'meat_fresh'),
        mkCube([-2.5, -1.65, -1.4], [2.4, 1.55, 1.5], 'meat_fresh', { rotation: [8, 12, -6] }),
        mkCube([1.6, -2.5, -1.3], [3.9, 0.4, 1.2], 'meat_fresh', { rotation: [0, 8, -22] }),
        mkCube([-3.7, -2.1, -1.0], [-1.8, 0.6, 1.1], 'meat_fresh', { rotation: [0, -10, 18] }),
        mkCube([-1.2, 0.9, -1.2], [1.6, 1.85, 1.1], 'meat_edge'),
        mkCube([2.6, -0.6, -0.8], [4.3, 0.8, 0.8], 'bone_fresh', { rotation: [0, 12, -8] }),
      ],
    },
    {
      id: 'dried_scrap',
      name: 'carcass_chunk_scrap',
      label: 'Dried Jerky Strip',
      cubes: [
        mkCube([-2.4, -0.85, -1.1], [2.4, 0.85, 1.1], 'meat_dried'),
        mkCube([1.4, -2.4, -0.85], [3.3, 0.25, 0.85], 'meat_dried', { rotation: [0, 10, -28] }),
        mkCube([-3.4, -1.9, -0.75], [-1.5, 0.3, 0.75], 'meat_dried', { rotation: [0, -12, 24] }),
        mkCube([-1.1, -1.6, -0.7], [1.2, 0.6, 0.9], 'meat_dried', { rotation: [14, 0, 8] }),
        mkCube([2.0, -3.4, -0.55], [3.1, -1.7, 0.55], 'meat_dried', { rotation: [0, 6, -14] }),
      ],
    },
    {
      id: 'rib_bone',
      name: 'carcass_chunk_rib',
      label: 'Cracked Ivory Rib',
      cubes: [
        mkCube([-2.6, -0.78, -0.82], [2.6, 0.78, 0.82], 'bone'),
        mkCube([2.2, -1.1, -0.76], [5.4, 0.45, 0.76], 'bone', { rotation: [0, 16, -14], pivot: [2.4, -0.2, 0] }),
        mkCube([-5.6, -0.95, -0.74], [-2.2, 0.55, 0.74], 'bone', { rotation: [0, -14, 10], pivot: [-2.4, -0.2, 0] }),
        mkCube([5.1, -1.42, -0.62], [5.95, -0.22, 0.62], 'bone_snap', { rotation: [0, 16, -14], pivot: [2.4, -0.2, 0] }),
        mkCube([-1.4, -1.05, -0.98], [0.9, 0.98, 0.98], 'meat_dried'),
      ],
    },
    {
      id: 'leg_bone',
      name: 'carcass_chunk_leg',
      label: 'Torn Leg & Marrow Bone',
      cubes: [
        // Heavy femur/leg bone gripped crosswise in a Lion or Spotted Hyena's jaws!
        mkCube([-4.6, -0.95, -0.95], [4.6, 0.95, 0.95], 'bone_fresh'),
        // Rounded knobby hip/femur condyle joint on one end
        mkCube([-6.0, -1.45, -1.35], [-4.2, 1.45, 1.35], 'bone_joint'),
        // Marbled haunch meat cuff clinging near the upper shaft
        mkCube([-4.2, -1.65, -1.55], [-0.4, 1.55, 1.55], 'meat_fresh', { rotation: [6, 0, 4] }),
        // Lower joint & dark cloven hoof tip on the trailing end!
        mkCube([4.1, -1.25, -1.15], [5.4, 1.25, 1.15], 'bone_joint'),
        mkCube([5.3, -1.15, -1.10], [7.0, 1.05, -0.10], 'hoof_bone', { rotation: [0, -6, -8] }),
        mkCube([5.3, -1.15,  0.10], [7.0, 1.05,  1.10], 'hoof_bone', { rotation: [0,  6, -8] }),
      ],
    },
  ];

  return specs.map(sp => {
    const W = 64, H = 64;
    const rgb = new Uint8Array(W * H * 3);
    const bones = [{ name: 'chunk', pivot: [0, 0, 0], cubes: sp.cubes.filter(Boolean) }];
    const packInfo = packAndPaintNewCubes(bones, rgb, W, H, 2, 2.0, false);
    const clashes = checkFaceClashes(bones, true);
    for (const b of bones) for (const c of (b.cubes || [])) delete c._carcassMod;
    const totalCubes = bones[0].cubes.length;
    console.log(`${sp.name.padEnd(26)} cubes=${String(totalCubes).padStart(2)}  clashes=${clashes.length}  packed=${packInfo.packedFaces} (endY=${packInfo.usedEndY}/${H})  ${clashes.length === 0 ? 'OK' : 'WARN'}`);
    return { ...sp, width: W, height: H, bones, rgb, totalCubes, clashes };
  });
}

// ============================================================================
// Predator Head Extractor (for Live Animated Bite Demo in the 3D Studio!)
// ============================================================================
function extractPredatorHead(predatorName, keepBones, scale) {
  const geoPath = path.join(ASSETS, 'geo', 'entity', `${predatorName}.geo.json`);
  const texPath = path.join(ASSETS, 'textures', 'entity', `${predatorName}.png`);
  const rawGeo = JSON.parse(fs.readFileSync(geoPath, 'utf8'))['minecraft:geometry'][0];
  const srcPng = readPng(texPath);
  const bones = flipGameFaces(rawGeo.bones);
  const keepSet = new Set(keepBones);
  const sub = bones.filter(b => keepSet.has(b.name)).map(b => ({
    ...b,
    parent: (b.parent && keepSet.has(b.parent)) ? b.parent : undefined,
  }));
  // Find carry socket or jaw bite tip in local space
  const carryBone = sub.find(b => b.name === 'carry');
  const jawBone = sub.find(b => b.name === 'jaw');
  const headBone = sub.find(b => b.name === 'head');
  const biteSocket = carryBone ? carryBone.pivot
    : predatorName === 'vulture' ? [0, 14.3, -18.8]
    : jawBone ? [jawBone.pivot[0], jawBone.pivot[1], jawBone.pivot[2] - 3.2] : [0, 15, -15];
  return {
    name: predatorName,
    scale,
    width: rawGeo.description.texture_width,
    height: rawGeo.description.texture_height,
    rgb: srcPng.rgb,
    bones: sub,
    headPivot: headBone ? headBone.pivot : [0, 0, 0],
    biteSocket,
  };
}

// ============================================================================
// IMPALA BUILDERS: Ram (`impala`), Ewe (`impala_female`), Fawn (`impala_fawn`)
//   - Preserves 100% of hand-painted Cinnamon & Golden tri-color coats!
//   - Note orientation: `impala_carcass.animation.json` rotates waist Z=+86,
//     so `-X` (right side, `leg_fr_*` / `leg_hr_*`) faces UP toward the sky,
//     and `+X` (left side, `leg_fl_*` / `leg_hl_*`) rests DOWN on the ground!
// ============================================================================
function cloneCubeSlice(c, axis, lo, hi, cutFaceLo, cutFaceHi) {
  const o = [...c.origin], s = [...c.size];
  const a0 = o[axis], a1 = a0 + s[axis];
  const n0 = Math.max(a0, lo), n1 = Math.min(a1, hi);
  if (n1 - n0 < 0.14) return null;
  const t0 = (n0 - a0) / Math.max(1e-6, s[axis]);
  const t1 = (n1 - a0) / Math.max(1e-6, s[axis]);
  const out = JSON.parse(JSON.stringify(c));
  out.origin[axis] = r3(n0);
  out.size[axis] = r3(n1 - n0);
  // Adjust UVs proportionally on faces spanning the sliced axis so painted fur never stretches!
  if (out.uv) {
    const remapU = (f, f0, f1) => {
      if (!f) return;
      const u0 = f.uv[0], uw = f.uv_size[0];
      f.uv[0] = r3(u0 + uw * f0);
      f.uv_size[0] = r3(uw * (f1 - f0));
    };
    const remapV = (f, f0, f1) => {
      if (!f) return;
      const v0 = f.uv[1], vh = f.uv_size[1];
      f.uv[1] = r3(v0 + vh * f0);
      f.uv_size[1] = r3(vh * (f1 - f0));
    };
    if (axis === 0) {
      remapU(out.uv.south, t0, t1);
      remapU(out.uv.north, 1 - t1, 1 - t0);
      remapU(out.uv.up, t0, t1);
      remapU(out.uv.down, t0, t1);
    } else if (axis === 2) {
      remapU(out.uv.east, 1 - t1, 1 - t0);
      remapU(out.uv.west, t0, t1);
      remapV(out.uv.up, t0, t1);
      remapV(out.uv.down, 1 - t1, 1 - t0);
    }
  }
  out._faceMat = out._faceMat ? { ...out._faceMat } : {};
  if (cutFaceLo && n0 > a0 + 0.02) out._faceMat[axis === 0 ? 'west' : 'north'] = cutFaceLo;
  if (cutFaceHi && n1 < a1 - 0.02) out._faceMat[axis === 0 ? 'east' : 'south'] = cutFaceHi;
  if (Object.keys(out._faceMat).length === 0) delete out._faceMat;
  return out;
}

function measureCubesBox(cubes) {
  let mn = [1e9, 1e9, 1e9], mx = [-1e9, -1e9, -1e9];
  for (const c of (cubes || [])) {
    for (let k = 0; k < 3; k++) {
      mn[k] = Math.min(mn[k], c.origin[k]);
      mx[k] = Math.max(mx[k], c.origin[k] + c.size[k]);
    }
  }
  return { min: mn, max: mx };
}

function buildImpalaSkull(headBone, jawBone, variant, opts = {}) {
  const sc = variant === 'fawn' ? 0.62 : variant === 'female' ? 0.94 : 1.0;
  const enclosed = !!opts.enclosed;
  const boneMat = opts.fresh ? 'bone_fresh' : 'bone';
  // Reference living head & jaw centers so every variant aligns millimeter-perfectly!
  const hp = headBone.pivot;
  const jp = jawBone.pivot;
  const wx = enclosed ? (variant === 'fawn' ? 0.54 : 0.60) : 1.0;
  const wy = enclosed ? (variant === 'fawn' ? 0.60 : 0.66) : 1.0;
  const wz = enclosed ? 0.76 : 1.0;

  // Head local coordinates relative to headBone.pivot (on Ram: [0, 25.42, -8.14])
  const cx = hp[0], cy = hp[1] + (enclosed ? 0.12*sc : 0), cz = hp[2];
  const hCubes = [];
  const addH = (dx0, dy0, dz0, dx1, dy1, dz1, mat, o) => {
    const c = mkCube(
      [cx + dx0*sc*wx, cy + dy0*sc*wy, cz + dz0*sc*wz],
      [cx + dx1*sc*wx, cy + dy1*sc*wy, cz + dz1*sc*wz],
      mat, o
    );
    if (c) hCubes.push(c);
  };

  // 1. Sleek rounded antelope cranium + occiput + dark foramen magnum
  addH(-1.42, -0.55, -1.65,  1.42, 2.05, 1.05, boneMat);
  addH(-1.12, -0.78,  0.88,  1.12, 1.55, 1.38, boneMat);
  addH(-0.55, -0.35,  1.28,  0.55, 0.55, 1.48, 'socket');
  // Smooth arched frontal / brow plate (horns attach right on top for Ram!)
  addH(-1.55,  1.12, -2.32,  1.55, 2.48, -0.20, boneMat);
  if (variant === 'ram') {
    // Subtle horn pedicle bases on Ram skull
    for (const s of [1, -1]) {
      const xp = [Math.min(s*0.25, s*1.12), Math.max(s*0.25, s*1.12)];
      addH(xp[0], 2.22, -0.95, xp[1], 2.75, 0.15, 'bone_joint');
    }
  }
  // 2. Prominent delicate antelope eye orbits (deep socket + thin ivory rim & post-orbital bar)
  for (const s of [1, -1]) {
    const xCav = [Math.min(s*1.05, s*1.82), Math.max(s*1.05, s*1.82)];
    addH(xCav[0], 0.18, -2.42, xCav[1], 1.18, -1.18, 'socket');
    const xRim = [Math.min(s*1.32, s*2.05), Math.max(s*1.32, s*2.05)];
    addH(xRim[0], 1.26, -2.58, xRim[1], 1.84, -1.04, boneMat); // supra-orbital brow rim
    addH(xRim[0], -0.44, -2.50, xRim[1], 0.14, -0.68, boneMat); // zygomatic cheek arch
    const xBar = [Math.min(s*1.58, s*2.00), Math.max(s*1.58, s*2.00)];
    addH(xBar[0], -0.02, -1.32, xBar[1], 1.38, -0.92, boneMat); // rear bar
    addH(xBar[0],  0.02, -2.62, xBar[1], 1.34, -2.18, boneMat); // front bar
  }
  // 3. Long tapered antelope nasal bridge + dark nasal aperture + maxilla + cheek teeth
  addH(-0.98,  0.38, -4.55,  0.98, 1.35, -2.28, boneMat, { rotation: [enclosed ? 5 : 9, 0, 0] });
  addH(-0.62,  0.05, -5.25,  0.62, 0.72, -4.10, boneMat, { rotation: [enclosed ? 7 : 12, 0, 0] });
  addH(-0.66, -0.82, -5.18,  0.66, 0.20, -2.65, 'socket'); // dark nasal cavity
  for (const s of [1, -1]) {
    const xm = [Math.min(s*0.68, s*1.30), Math.max(s*0.68, s*1.30)];
    addH(xm[0], -1.16, -4.25, xm[1], 0.12, -2.05, boneMat);
    const xp = [Math.min(s*0.48, s*0.92), Math.max(s*0.48, s*0.92)];
    addH(xp[0], -1.34, -5.32, xp[1], -0.52, -3.95, boneMat);
    const xt = [Math.min(s*0.74, s*1.12), Math.max(s*0.74, s*1.12)];
    addH(xt[0], -1.56, -3.98, xt[1], -1.04, -2.18, 'teeth');
  }
  addH(-0.82, -1.10, -5.42,  0.82, -0.64, -4.82, boneMat); // delicate premaxilla tip
  addH(-0.76, -1.02, -3.72,  0.76, -0.60, -1.25, boneMat); // hard palate
  headBone.cubes = hCubes;

  // 4. Slender antelope mandible (`jaw`) relative to jawBone.pivot
  const jx = jp[0], jy = jp[1], jz = jp[2];
  const jCubes = [];
  const addJ = (dx0, dy0, dz0, dx1, dy1, dz1, mat, o) => {
    const c = mkCube(
      [jx + dx0*sc*wx, jy + dy0*sc*wy, jz + dz0*sc*wz],
      [jx + dx1*sc*wx, jy + dy1*sc*wy, jz + dz1*sc*wz],
      mat, o
    );
    if (c) jCubes.push(c);
  };
  const jY0 = enclosed ? -0.32 : -0.82, jY1 = enclosed ? 0.14 : 0.12;
  addJ(-0.72, jY0+0.12, -3.15,  0.72, jY1-0.12, -1.85, boneMat); // chin symphysis
  addJ(-0.52, jY1-0.18, -3.22,  0.52, jY1+0.12, -2.72, 'teeth'); // lower incisors
  for (const s of [1, -1]) {
    const xj = [Math.min(s*0.48, s*1.00), Math.max(s*0.48, s*1.00)];
    addJ(xj[0], jY0, -2.75, xj[1], jY1, 0.45, boneMat);          // mandible rails
    const xr = [Math.min(s*0.64, s*0.86), Math.max(s*0.64, s*0.86)];
    addJ(xr[0], jY0+0.24, -0.35, xr[1], enclosed ? 0.68 : 1.55, 0.55, boneMat); // ascending ramus
    const xtm = [Math.min(s*0.56, s*0.88), Math.max(s*0.56, s*0.88)];
    addJ(xtm[0], jY1-0.08, -2.10, xtm[1], jY1+0.18, -0.58, 'teeth'); // lower molars
  }
  jawBone.cubes = jCubes;
}

function buildImpalaPeelable(variant) {
  const baseName = variant === 'ram' ? 'impala' : variant === 'female' ? 'impala_female' : 'impala_fawn';
  const sc = variant === 'fawn' ? 0.62 : variant === 'female' ? 0.94 : 1.0;
  const rawGeo = JSON.parse(fs.readFileSync(path.join(ASSETS, 'geo', 'entity', `${baseName}.geo.json`), 'utf8'))['minecraft:geometry'][0];
  const rawAnim = JSON.parse(fs.readFileSync(path.join(ASSETS, 'animations', 'entity', 'impala_carcass.animation.json'), 'utf8')).animations.carcass.bones;
  const srcCinn = readPng(path.join(ASSETS, 'textures', 'entity', `${baseName}.png`));
  const srcGold = readPng(path.join(ASSETS, 'textures', 'entity', `${baseName}_golden.png`));

  const W = rawGeo.description.texture_width;
  const H = rawGeo.description.texture_height;
  const rgbCinn = new Uint8Array(srcCinn.rgb);
  const rgbGold = new Uint8Array(srcGold.rgb);
  const bones = flipGameFaces(rawGeo.bones);
  const byName = {};
  bones.forEach(b => byName[b.name] = b);

  // Measure living torso & neck bounds directly from rawGeo (exact across Ram, Ewe, Fawn!)
  const cBox = measureCubesBox(byName.chest.cubes);
  const wBox = measureCubesBox(byName.waist.cubes);
  const hBox = measureCubesBox(byName.hips.cubes);
  const hwC = (cBox.max[0] - cBox.min[0]) * 0.5;
  const hwW = (wBox.max[0] - wBox.min[0]) * 0.5;
  const hwH = (hBox.max[0] - hBox.min[0]) * 0.5;
  const ribT = r3(0.58 * sc);

  const pieceMeta = [];
  function addPiece(id, label, parentName, layer, requires, morsel, cubes, extraBones = null) {
    const parent = byName[parentName];
    const cleanCubes = (cubes || []).filter(Boolean);
    const bn = { name: id, parent: parentName, pivot: [...parent.pivot], cubes: cleanCubes };
    bones.push(bn);
    byName[id] = bn;
    pieceMeta.push({
      id, label, parent: parentName, layer, requires, morsel,
      bones: extraBones ? [id, ...extraBones] : [id],
      bit: pieceMeta.length,
    });
    return bn;
  }

  // Remember: Impala lies with `-X` UP (sky side) and `+X` DOWN (ground side)!
  const cutX = r3(0.85 * sc); // split plane: [+cutX .. +hw] = lower ground cradle, [-hw .. +cutX] = upper peelable hide!

  // --------------------------------------------------------------------------
  // 1. SLICE HAND-PAINTED LIVING TORSO CUBES INTO UPPER HIDE FLAPS + LOWER CRADLE
  //    (Preserves 100% of original Cinnamon & Golden tri-color coat & rump stripes!)
  // --------------------------------------------------------------------------
  const chestUnderHide = [], shoulderHide = [], chestHide = [];
  const chestZMid = cBox.min[2] + (cBox.max[2] - cBox.min[2]) * 0.44;
  byName.chest.cubes.forEach((c, idx) => {
    const lo = cloneCubeSlice(c, 0, cutX + 0.03, 999, 'cavity', null);
    if (lo) chestUnderHide.push(lo);
    const up = cloneCubeSlice(c, 0, -999, cutX - 0.03, null, 'hide_inner');
    if (!up) return;
    if (c.rotation && c.rotation.some(v => Math.abs(v) > 1e-3) && idx >= 6) {
      shoulderHide.push(up);
    } else {
      const fPart = cloneCubeSlice(up, 2, -999, chestZMid - 0.03, null, 'hide_inner');
      const rPart = cloneCubeSlice(up, 2, chestZMid + 0.03, 999, 'hide_inner', null);
      if (fPart) shoulderHide.push(fPart);
      if (rPart) chestHide.push(rPart);
    }
  });

  const waistUnderHide = [], flankHide = [];
  const zBiteA = wBox.min[2] + (wBox.max[2] - wBox.min[2]) * 0.24;
  const zBiteB = wBox.min[2] + (wBox.max[2] - wBox.min[2]) * 0.72;
  byName.waist.cubes.forEach((c, idx) => {
    const lo = cloneCubeSlice(c, 0, cutX + 0.03, 999, 'cavity', null);
    if (lo) waistUnderHide.push(lo);
    const up = cloneCubeSlice(c, 0, -999, cutX - 0.03, null, 'hide_inner');
    if (!up) return;
    // Carve clean Stage-1 open flank bite window out of the two mid-flank cubes (idx 2 & 3)!
    if (idx === 2 || idx === 3) {
      const fRim = cloneCubeSlice(up, 2, -999, zBiteA, null, 'meat_edge');
      const rRim = cloneCubeSlice(up, 2, zBiteB, 999, 'meat_edge', null);
      if (fRim) flankHide.push(fRim);
      if (rRim) flankHide.push(rRim);
    } else {
      flankHide.push(up);
    }
  });

  const hipsUnderHide = [], haunchHide = [];
  byName.hips.cubes.forEach(c => {
    const lo = cloneCubeSlice(c, 0, cutX + 0.03, 999, 'hide_inner', null);
    if (lo) hipsUnderHide.push(lo);
    const up = cloneCubeSlice(c, 0, -999, cutX - 0.03, null, 'hide_inner');
    if (up) haunchHide.push(up);
  });

  // Neck fur -> moves cleanly into 2-bone `piece_hide_neck` (`piece_hide_neck_base` + `piece_hide_neck_mid`)!
  const livingNeckBase = byName.neck_base.cubes;
  const livingNeckMid = byName.neck_mid.cubes;

  // --------------------------------------------------------------------------
  // 2. PERMANENT SLEEK ANTELOPE DESERT SKELETON CORE UNDERNEATH
  // --------------------------------------------------------------------------
  // Chest: thoracic spine + sternum + graceful double-sided arched antelope ribcage + dual scapulae
  const chestCore = [];
  const yCB = cBox.min[1], yCT = cBox.max[1];
  for (let z = cBox.min[2] + 1.0*sc; z <= cBox.max[2] - 0.6*sc; z += 1.65*sc) {
    chestCore.push(mkCube([-0.68*sc, yCT - 2.3*sc, z], [0.68*sc, yCT - 1.15*sc, z + 1.22*sc], 'bone'));
    const hf = 1.0 - Math.min(1.0, Math.abs(z - (cBox.min[2]+2.8*sc)) / (4.2*sc));
    const spH = (0.65 + hf * 0.65) * sc;
    chestCore.push(mkCube([-0.32*sc, yCT - 1.25*sc, z + 0.25*sc], [0.32*sc, yCT - 1.25*sc + spH, z + 0.96*sc], 'bone'));
  }
  chestCore.push(mkCube([-0.55*sc, yCB + 0.75*sc, cBox.min[2] + 1.4*sc], [0.55*sc, yCB + 1.45*sc, cBox.max[2] - 0.2*sc], 'bone'));
  const cRibZs = [0.22, 0.44, 0.66, 0.88].map(t => cBox.min[2] + (cBox.max[2] - cBox.min[2]) * t);
  cRibZs.forEach((rz, idx) => {
    // Lower (+X) ribs intact; Upper (-X) ribs have idx 2 as stubOnly (snappable tip in `piece_rib_1`)!
    addArchedRib(chestCore, rz, yCT - 1.5*sc, yCB + 0.9*sc, hwC*0.84, +1, ribT, 'bone_fresh');
    addArchedRib(chestCore, rz, yCT - 1.5*sc, yCB + 0.9*sc, hwC*0.84, -1, ribT, 'bone_fresh', { stubOnly: idx === 2 });
  });
  const sk = 0.42 * sc;
  addScapula(chestCore, -1, hwC*0.84, yCT - 0.8*sc, yCB + 1.5*sc, cBox.min[2] + (cBox.max[2]-cBox.min[2])*0.42, 'bone', sk);
  addScapula(chestCore, +1, hwC*0.84, yCT - 0.8*sc, yCB + 1.5*sc, cBox.min[2] + (cBox.max[2]-cBox.min[2])*0.42, 'bone', sk);
  byName.chest.cubes = chestCore.filter(Boolean);

  // Waist: lumbar spine + rear floating antelope ribs (idx 1 upper -X snappable in `piece_rib_2`)
  const waistCore = [];
  const yWB = wBox.min[1], yWT = wBox.max[1];
  for (let z = wBox.min[2] + 0.4*sc; z <= wBox.max[2] - 0.6*sc; z += 1.65*sc) {
    waistCore.push(mkCube([-0.65*sc, yWT - 2.1*sc, z], [0.65*sc, yWT - 1.0*sc, z + 1.22*sc], 'bone'));
    waistCore.push(mkCube([-0.30*sc, yWT - 1.1*sc, z + 0.25*sc], [0.30*sc, yWT - 0.35*sc, z + 0.94*sc], 'bone'));
    waistCore.push(mkCube([-1.35*sc, yWT - 1.85*sc, z + 0.30*sc], [1.35*sc, yWT - 1.35*sc, z + 0.92*sc], 'bone'));
  }
  const wRibZs = [0.22, 0.56, 0.86].map(t => wBox.min[2] + (wBox.max[2] - wBox.min[2]) * t);
  wRibZs.forEach((rz, idx) => {
    addArchedRib(waistCore, rz, yWT - 1.4*sc, yWB + 1.2*sc, hwW*0.80, +1, ribT, 'bone_fresh');
    addArchedRib(waistCore, rz, yWT - 1.4*sc, yWB + 1.2*sc, hwW*0.80, -1, ribT, 'bone_fresh', { stubOnly: idx === 1 });
  });
  byName.waist.cubes = waistCore.filter(Boolean);

  // Hips: sacrum + sleek antelope pelvis + bony tail sacrum nub
  const hipsCore = [];
  const yHB = hBox.min[1], yHT = hBox.max[1];
  for (let z = hBox.min[2] + 0.4*sc; z <= hBox.max[2] - 1.8*sc; z += 1.7*sc) {
    hipsCore.push(mkCube([-0.62*sc, yHT - 2.0*sc, z], [0.62*sc, yHT - 0.95*sc, z + 1.25*sc], 'bone'));
    hipsCore.push(mkCube([-0.28*sc, yHT - 1.05*sc, z + 0.28*sc], [0.28*sc, yHT - 0.40*sc, z + 0.92*sc], 'bone'));
  }
  addPelvis(hipsCore, hwH*0.82, yHT - 0.5*sc, yHB + 1.6*sc, hBox.min[2] + 1.0*sc, hBox.max[2] - 1.4*sc, 'bone', sk);
  hipsCore.push(mkCube([-0.38*sc, yHT - 2.6*sc, hBox.max[2] - 1.2*sc], [0.38*sc, yHT - 1.85*sc, hBox.max[2] + 0.2*sc], 'bone'));
  byName.hips.cubes = hipsCore.filter(Boolean);

  // Long graceful antelope cervical vertebrae inside `neck_base` & `neck_mid`
  const nbP = byName.neck_base.pivot, nmP = byName.neck_mid.pivot, hdP = byName.head.pivot;
  const nbCore = [], nmCore = [];
  for (let i = 0; i < 3; i++) {
    const t0 = i / 3, t1 = (i + 0.78) / 3;
    const p0 = [0, nbP[1] + (nmP[1]-nbP[1])*t0, nbP[2] + (nmP[2]-nbP[2])*t0];
    const p1 = [0, nbP[1] + (nmP[1]-nbP[1])*t1, nbP[2] + (nmP[2]-nbP[2])*t1];
    const seg = alignedBoneBox(p0, p1, 1.15*sc, 1.25*sc, 'bone', 0.08);
    if (seg) nbCore.push(seg);
  }
  for (let i = 0; i < 3; i++) {
    const t0 = i / 3, t1 = (i + 0.78) / 3;
    const p0 = [0, nmP[1] + (hdP[1]-nmP[1])*t0, nmP[2] + (hdP[2]-nmP[2])*t0];
    const p1 = [0, nmP[1] + (hdP[1]-nmP[1])*t1, nmP[2] + (hdP[2]-nmP[2])*t1];
    const seg = alignedBoneBox(p0, p1, 0.98*sc, 1.08*sc, 'bone', 0.08);
    if (seg) nmCore.push(seg);
  }
  byName.neck_base.cubes = nbCore;
  byName.neck_mid.cubes = nmCore;

  // Head & Jaw: enclosed 3D antelope skull inside `head` & `jaw`, living flesh in `piece_head_flesh` / `piece_jaw_flesh`!
  const livingHeadCubes = byName.head.cubes;
  const livingJawCubes = byName.jaw.cubes;
  buildImpalaSkull(byName.head, byName.jaw, variant, { enclosed: true, fresh: true });
  const headFleshBone = { name: 'piece_head_flesh', parent: 'head', pivot: [...byName.head.pivot], cubes: livingHeadCubes };
  const jawFleshBone  = { name: 'piece_jaw_flesh',  parent: 'jaw',  pivot: [...byName.jaw.pivot],  cubes: livingJawCubes };
  bones.push(headFleshBone, jawFleshBone);
  byName.piece_head_flesh = headFleshBone;
  byName.piece_jaw_flesh = jawFleshBone;
  for (const sn of ['ear_l','ear_r','lid_l','lid_r','pupil_l','pupil_r']) {
    if (byName[sn]) byName[sn].parent = 'piece_head_flesh';
  }
  if (byName.tongue) byName.tongue.parent = 'piece_jaw_flesh';

  // Upper sky-side (-X) leg humerus/femur core inside `leg_fr_upper` & `leg_hr_thigh`
  // Move their living fur cubes straight into `piece_meat_leg_front` & `piece_meat_leg_hind`!
  const frMeatCubes = byName.leg_fr_upper.cubes.map(c => {
    const out = JSON.parse(JSON.stringify(c));
    out._faceMat = { east: 'meat_fresh' };
    return out;
  });
  const hrMeatCubes = byName.leg_hr_thigh.cubes.map(c => {
    const out = JSON.parse(JSON.stringify(c));
    out._faceMat = { east: 'meat_fresh' };
    return out;
  });
  const frBox = measureCubesBox(byName.leg_fr_upper.cubes);
  const frCx = (frBox.min[0]+frBox.max[0])*0.5, frCz = (frBox.min[2]+frBox.max[2])*0.5;
  byName.leg_fr_upper.cubes = [
    mkCube([frCx-0.55*sc, frBox.max[1]-0.85*sc, frCz-0.65*sc], [frCx+0.55*sc, frBox.max[1]-0.05*sc, frCz+0.65*sc], 'bone_joint'),
    mkCube([frCx-0.40*sc, frBox.min[1]+0.35*sc, frCz-0.45*sc], [frCx+0.40*sc, frBox.max[1]-0.65*sc, frCz+0.45*sc], 'bone_fresh'),
    mkCube([frCx-0.52*sc, frBox.min[1]+0.05*sc, frCz-0.58*sc], [frCx+0.52*sc, frBox.min[1]+0.65*sc, frCz+0.58*sc], 'bone_joint'),
  ];
  const hrBox = measureCubesBox(byName.leg_hr_thigh.cubes);
  const hrCx = (hrBox.min[0]+hrBox.max[0])*0.5, hrCz = (hrBox.min[2]+hrBox.max[2])*0.5;
  byName.leg_hr_thigh.cubes = [
    mkCube([hrCx-0.58*sc, hrBox.max[1]-0.85*sc, hrCz-0.68*sc], [hrCx+0.58*sc, hrBox.max[1]-0.05*sc, hrCz+0.68*sc], 'bone_joint'),
    mkCube([hrCx-0.42*sc, hrBox.min[1]+0.35*sc, hrCz-0.48*sc], [hrCx+0.42*sc, hrBox.max[1]-0.65*sc, hrCz+0.48*sc], 'bone_fresh'),
    mkCube([hrCx-0.54*sc, hrBox.min[1]+0.05*sc, hrCz-0.60*sc], [hrCx+0.54*sc, hrBox.min[1]+0.65*sc, hrCz+0.60*sc], 'bone_joint'),
  ];

  // Wrap all 4 legs + tail for whole-limb detachment!
  function wrapBoneAsPiece(wrapperId, targetBoneName) {
    const t = byName[targetBoneName];
    const p = byName[t.parent];
    const w = { name: wrapperId, parent: t.parent, pivot: [...p.pivot], cubes: [] };
    bones.push(w);
    byName[wrapperId] = w;
    t.parent = wrapperId;
    return w;
  }
  wrapBoneAsPiece('piece_leg_front_whole', 'leg_fr_upper'); // sky-side (-X) front leg
  wrapBoneAsPiece('piece_leg_hind_whole',  'leg_hr_thigh'); // sky-side (-X) hind leg
  wrapBoneAsPiece('piece_leg_lower_front', 'leg_fl_upper'); // ground-side (+X) front leg
  wrapBoneAsPiece('piece_leg_lower_hind',  'leg_hl_thigh'); // ground-side (+X) hind leg
  wrapBoneAsPiece('piece_tail',            'tail_base');

  // --------------------------------------------------------------------------
  // 3. 23 INDIVIDUALLY PEELABLE `piece_*` BONES (Exact same bitmask & contract as Buffalo!)
  // --------------------------------------------------------------------------
  // [0..4] Outer Hand-Painted Hide Flaps
  addPiece('piece_hide_flank',    'Mid-Flank Hide',       'waist', 'hide', [], 'fresh_steak', flankHide);
  addPiece('piece_hide_chest',    'Chest & Rib Hide',     'chest', 'hide', [], 'fresh_steak', chestHide);
  addPiece('piece_hide_shoulder', 'Shoulder Hide',        'chest', 'hide', [], 'fresh_steak', shoulderHide);
  addPiece('piece_hide_haunch',   'Rump & Haunch Hide',   'hips',  'hide', [], 'fresh_steak', haunchHide);
  const neckMidHideBone = { name: 'piece_hide_neck_mid', parent: 'neck_mid', pivot: [...byName.neck_mid.pivot], cubes: livingNeckMid };
  bones.push(neckMidHideBone);
  byName.piece_hide_neck_mid = neckMidHideBone;
  addPiece('piece_hide_neck', 'Slender Neck Hide', 'neck_base', 'hide', ['piece_hide_shoulder'], 'fresh_steak', livingNeckBase, ['piece_hide_neck_mid']);

  // [5..9] Prime Marbled Antelope Steaks (all tucked cleanly inside `-X` sky side under the fur!)
  addPiece('piece_meat_flank', 'Belly & Loin Tenderloin', 'waist', 'meat', ['piece_hide_flank'], 'fresh_steak', [
    mkCube([-hwW*0.96, yWB + 1.5*sc, wBox.min[2] + 0.35*sc], [-hwW*0.42, yWT - 1.35*sc, wBox.max[2] - 0.35*sc], 'meat_fresh'),
    mkCube([-hwW*0.72, yWT - 2.2*sc, wBox.min[2] + 0.6*sc], [-0.45*sc,  yWT - 0.85*sc, wBox.max[2] - 0.6*sc], 'meat_fresh'),
  ]);
  addPiece('piece_meat_ribs_front', 'Front Rib Rack', 'chest', 'meat', ['piece_hide_chest'], 'fresh_steak', [
    mkCube([-hwC*0.84, yCB + 1.3*sc, chestZMid + 0.1*sc], [-hwC*0.46, yCT - 1.8*sc, chestZMid + (cBox.max[2]-chestZMid)*0.48], 'meat_fresh'),
    mkCube([-hwC*0.68, yCT - 2.1*sc, chestZMid + 0.15*sc], [-0.45*sc, yCT - 0.9*sc, chestZMid + (cBox.max[2]-chestZMid)*0.46], 'meat_fresh'),
  ]);
  addPiece('piece_meat_ribs_mid', 'Mid Rib Rack', 'chest', 'meat', ['piece_hide_chest'], 'fresh_steak', [
    mkCube([-hwC*0.84, yCB + 1.35*sc, chestZMid + (cBox.max[2]-chestZMid)*0.52], [-hwC*0.46, yCT - 1.75*sc, cBox.max[2] - 0.2*sc], 'meat_fresh'),
    mkCube([-hwC*0.68, yCT - 2.05*sc, chestZMid + (cBox.max[2]-chestZMid)*0.54], [-0.45*sc, yCT - 0.9*sc, cBox.max[2] - 0.25*sc], 'meat_fresh'),
  ]);
  addPiece('piece_meat_shoulder', 'Shoulder Chuck Steak', 'chest', 'meat', ['piece_hide_shoulder'], 'fresh_steak', [
    mkCube([-hwC*0.82, yCB + 1.4*sc, cBox.min[2] + 1.1*sc], [-hwC*0.32, yCT - 1.4*sc, chestZMid - 0.1*sc], 'meat_fresh'),
    mkCube([-hwC*0.62, yCT - 2.0*sc, cBox.min[2] + 1.3*sc], [0.25*sc,   yCT - 0.85*sc, chestZMid - 0.15*sc], 'meat_fresh'),
  ]);
  addPiece('piece_meat_haunch', 'Prime Antelope Haunch', 'hips', 'meat', ['piece_hide_haunch'], 'fresh_steak', [
    mkCube([-hwH*0.82, yHB + 1.4*sc, hBox.min[2] + 0.5*sc], [-hwH*0.30, yHT - 1.2*sc, hBox.max[2] - 1.4*sc], 'meat_fresh'),
    mkCube([-hwH*0.68, yHT - 1.9*sc, hBox.min[2] + 0.6*sc], [-0.25*sc,  yHT - 0.75*sc, hBox.max[2] - 1.6*sc], 'meat_fresh'),
  ]);

  // [10..11] Upper Leg Meat Sleeves (hand-painted fur outside, fresh red meat inside!)
  addPiece('piece_meat_leg_front', 'Upper Foreleg Meat',  'leg_fr_upper', 'meat', ['piece_hide_shoulder'], 'fresh_steak', frMeatCubes);
  addPiece('piece_meat_leg_hind',  'Hind Thigh Drumstick','leg_hr_thigh', 'meat', ['piece_hide_haunch'],   'fresh_steak', hrMeatCubes);

  // [12..13] Inner Scraps (Neck Jerky & Loin Scraps)
  const nbMeat = alignedBoneBox(
    [-0.65*sc, nbP[1]+0.4*sc, nbP[2]-0.2*sc],
    [-0.55*sc, nmP[1]-0.2*sc, nmP[2]+0.1*sc],
    0.85*sc, 1.35*sc, 'meat_dried', 0.05
  );
  const nmMeat = alignedBoneBox(
    [-0.55*sc, nmP[1]+0.4*sc, nmP[2]-0.1*sc],
    [-0.48*sc, hdP[1]-0.4*sc, hdP[2]+0.2*sc],
    0.72*sc, 1.15*sc, 'meat_dried', 0.05
  );
  const neckMidScrapBone = { name: 'piece_meat_neck_mid', parent: 'neck_mid', pivot: [...byName.neck_mid.pivot], cubes: [nmMeat].filter(Boolean) };
  bones.push(neckMidScrapBone);
  byName.piece_meat_neck_mid = neckMidScrapBone;
  addPiece('piece_meat_neck', 'Neck Meat Strip', 'neck_base', 'scrap', ['piece_hide_neck'], 'dried_scrap', [nbMeat].filter(Boolean), ['piece_meat_neck_mid']);
  addPiece('piece_scrap_loin', 'Spine & Rib Scraps', 'waist', 'scrap', ['piece_meat_flank', 'piece_meat_ribs_mid'], 'dried_scrap', [
    mkCube([-0.85*sc, yWT - 1.65*sc, wBox.min[2] + 1.0*sc], [0.55*sc, yWT - 0.82*sc, wBox.max[2] - 1.0*sc], 'meat_dried'),
    mkCube([-hwW*0.76, yWB + 2.0*sc, wBox.min[2] + 1.4*sc], [-hwW*0.42, yWB + 3.4*sc, wBox.min[2] + 3.0*sc], 'meat_dried'),
  ]);

  // [14] Head Flesh, Long Ears & Eyes -> peels right off to reveal the 3D Antelope Skull!
  pieceMeta.push({
    id: 'piece_head_flesh', label: 'Head Flesh & Ears (Reveals Skull!)',
    parent: 'head', layer: 'scrap', requires: ['piece_hide_neck'], morsel: 'dried_scrap',
    bones: ['piece_head_flesh', 'piece_jaw_flesh'], bit: pieceMeta.length,
  });

  // [15] Tail
  pieceMeta.push({
    id: 'piece_tail', label: 'Flag Tail',
    parent: 'hips', layer: 'scrap', requires: ['piece_hide_haunch'], morsel: 'dried_scrap',
    bones: ['piece_tail'], bit: pieceMeta.length,
  });

  // [16..19] All 4 Detachable Slender Antelope Legs -> Torn Leg & Marrow Bone morsel!
  pieceMeta.push({ id: 'piece_leg_front_whole', label: 'Upper Front Leg (Detach!)',  parent: 'chest', layer: 'limb', requires: ['piece_meat_leg_front'], morsel: 'leg_bone', bones: ['piece_leg_front_whole'], bit: pieceMeta.length });
  pieceMeta.push({ id: 'piece_leg_hind_whole',  label: 'Upper Hind Leg (Detach!)',   parent: 'hips',  layer: 'limb', requires: ['piece_meat_leg_hind'],  morsel: 'leg_bone', bones: ['piece_leg_hind_whole'],  bit: pieceMeta.length });
  pieceMeta.push({ id: 'piece_leg_lower_front', label: 'Lower Front Leg (Drag Off!)',parent: 'chest', layer: 'limb', requires: ['piece_meat_shoulder'],  morsel: 'leg_bone', bones: ['piece_leg_lower_front'], bit: pieceMeta.length });
  pieceMeta.push({ id: 'piece_leg_lower_hind',  label: 'Lower Hind Leg (Drag Off!)', parent: 'hips',  layer: 'limb', requires: ['piece_meat_haunch'],    morsel: 'leg_bone', bones: ['piece_leg_lower_hind'],  bit: pieceMeta.length });

  // [20] Lower Pelt Cradle (Chest + Waist + Hips underside fur)
  const underC = { name: 'piece_hide_under_chest', parent: 'chest', pivot: [...byName.chest.pivot], cubes: chestUnderHide };
  const underW = { name: 'piece_hide_under_waist', parent: 'waist', pivot: [...byName.waist.pivot], cubes: waistUnderHide };
  const underH = { name: 'piece_hide_under_hips',  parent: 'hips',  pivot: [...byName.hips.pivot],  cubes: hipsUnderHide };
  bones.push(underC, underW, underH);
  byName.piece_hide_under_chest = underC; byName.piece_hide_under_waist = underW; byName.piece_hide_under_hips = underH;
  pieceMeta.push({
    id: 'piece_hide_under_chest', label: 'Lower Pelt & Belly Floor',
    parent: 'chest', layer: 'scrap', requires: ['piece_meat_flank', 'piece_meat_ribs_front', 'piece_meat_haunch'], morsel: 'dried_scrap',
    bones: ['piece_hide_under_chest', 'piece_hide_under_waist', 'piece_hide_under_hips'], bit: pieceMeta.length,
  });

  // [21..22] 2 Hyena-Snappable Upper (-X) Antelope Ribs!
  const rib1Cubes = [];
  addArchedRib(rib1Cubes, cRibZs[2], yCT - 1.5*sc, yCB + 0.9*sc, hwC*0.84, -1, ribT, 'bone_fresh', { tipOnly: true });
  addPiece('piece_rib_1', 'Chest Rib Bone (Snap Off!)', 'chest', 'bone', ['piece_meat_ribs_mid'], 'rib_bone', rib1Cubes);
  const rib2Cubes = [];
  addArchedRib(rib2Cubes, wRibZs[1], yWT - 1.4*sc, yWB + 1.2*sc, hwW*0.80, -1, ribT, 'bone_fresh', { tipOnly: true });
  addPiece('piece_rib_2', 'Loin Rib Bone (Snap Off!)',  'waist', 'bone', ['piece_meat_flank'],    'rib_bone', rib2Cubes);

  // Zero out `root.position` before grounding so `root.pivot` stays cleanly [0,0,0] across Ram, Ewe & Fawn!
  const animCopy = JSON.parse(JSON.stringify(rawAnim));
  if (animCopy.root) animCopy.root.position = [0, 0, 0];
  // Position closed eyelids cleanly over the eye centers (not slid down onto the cheek!)
  const lidDrop = variant === 'fawn' ? -0.34 : variant === 'female' ? -0.50 : -0.54;
  if (animCopy.lid_l && animCopy.lid_l.position) animCopy.lid_l.position[1] = lidDrop;
  if (animCopy.lid_r && animCopy.lid_r.position) animCopy.lid_r.position[1] = lidDrop;
  bakePoseIntoBones(bones, animCopy, { ear_l: [12, 22, -26] });

  for (const pm of pieceMeta) pm.centerPx = measureBoneSubtreeCenter(bones, pm.bones);

  // Pack new meat/bone/skull faces ONCE into the free bottom atlas band, then copy that packed band onto BOTH Cinnamon & Golden!
  const startY = variant === 'ram' ? 198 : variant === 'female' ? 166 : 154;
  const texels = variant === 'ram' ? 0.92 : variant === 'female' ? 1.05 : 1.0;
  const packInfo = packAndPaintNewCubes(bones, rgbCinn, W, H, startY, texels, variant === 'fawn');
  // Mirror the exact newly-painted bottom strip [startY .. usedEndY] onto the Golden coat PNG!
  const bandStart = startY * W * 3;
  const bandEnd = Math.min(H, packInfo.usedEndY + 1) * W * 3;
  rgbGold.set(rgbCinn.subarray(bandStart, bandEnd), bandStart);

  const bounds = measureBounds(bones);
  const coreBounds = measureBounds(bones, 'piece_');
  const clashes = checkFaceClashes(bones, true);
  for (const b of bones) for (const c of (b.cubes || [])) delete c._carcassMod;
  const totalCubes = bones.reduce((a, b) => a + (b.cubes ? b.cubes.length : 0), 0);

  return {
    name: `remains_${baseName}_meaty`,
    goldenTextureName: `remains_${baseName}_golden_meaty`,
    species: 'impala', variant, kind: 'meaty',
    width: W, height: H,
    bones, rgb: rgbCinn, rgbGolden: rgbGold, totalCubes, bounds, coreBounds, clashes, packInfo,
    pieces: pieceMeta,
    visibleBounds: [rawGeo.description.visible_bounds_width, rawGeo.description.visible_bounds_height, rawGeo.description.visible_bounds_offset],
  };
}

function buildImpalaBones(variant) {
  const baseName = variant === 'ram' ? 'impala' : variant === 'female' ? 'impala_female' : 'impala_fawn';
  const sc = variant === 'fawn' ? 0.62 : variant === 'female' ? 0.94 : 1.0;
  const rawGeo = JSON.parse(fs.readFileSync(path.join(ASSETS, 'geo', 'entity', `${baseName}.geo.json`), 'utf8'))['minecraft:geometry'][0];
  const rawAnim = JSON.parse(fs.readFileSync(path.join(ASSETS, 'animations', 'entity', 'impala_carcass.animation.json'), 'utf8')).animations.carcass.bones;
  const srcPng = readPng(path.join(ASSETS, 'textures', 'entity', `${baseName}.png`));

  const W = rawGeo.description.texture_width;
  const H = rawGeo.description.texture_height;
  const rgb = new Uint8Array(srcPng.rgb);
  const bones = flipGameFaces(rawGeo.bones);
  const byName = {};
  bones.forEach(b => byName[b.name] = b);

  const cBox = measureCubesBox(byName.chest.cubes);
  const wBox = measureCubesBox(byName.waist.cubes);
  const hBox = measureCubesBox(byName.hips.cubes);
  const hwC = (cBox.max[0] - cBox.min[0]) * 0.5;
  const hwW = (wBox.max[0] - wBox.min[0]) * 0.5;
  const hwH = (hBox.max[0] - hBox.min[0]) * 0.5;
  const ribT = r3(0.60 * sc);

  // Weather the iconic Ram lyre horns for sun-bleached Stage 4!
  if (variant === 'ram' && byName.horns) weatherHornPixels(rgb, W, H, [byName.horns]);
  // Clear all soft parts AND all 4 dragged-off legs + tail!
  for (const bn of [
    'ear_l','ear_r','lid_l','lid_r','pupil_l','pupil_r','tongue','tail_base','tail_tip',
    'leg_fl_upper','leg_fl_fore','leg_fl_cannon','leg_fl_hoof',
    'leg_fr_upper','leg_fr_fore','leg_fr_cannon','leg_fr_hoof',
    'leg_hl_thigh','leg_hl_gaskin','leg_hl_cannon','leg_hl_hoof',
    'leg_hr_thigh','leg_hr_gaskin','leg_hr_cannon','leg_hr_hoof',
  ]) {
    if (byName[bn]) byName[bn].cubes = [];
  }
  buildImpalaSkull(byName.head, byName.jaw, variant, { enclosed: false, fresh: false });

  // Graceful long cervical neck vertebrae
  const nbP = byName.neck_base.pivot, nmP = byName.neck_mid.pivot, hdP = byName.head.pivot;
  const nbC = [], nmC = [];
  for (let i = 0; i < 3; i++) {
    const t0 = i / 3, t1 = (i + 0.78) / 3;
    const seg = alignedBoneBox(
      [0, nbP[1] + (nmP[1]-nbP[1])*t0, nbP[2] + (nmP[2]-nbP[2])*t0],
      [0, nbP[1] + (nmP[1]-nbP[1])*t1, nbP[2] + (nmP[2]-nbP[2])*t1],
      1.18*sc, 1.30*sc, 'bone', 0.08
    );
    if (seg) nbC.push(seg);
  }
  for (let i = 0; i < 3; i++) {
    const t0 = i / 3, t1 = (i + 0.78) / 3;
    const seg = alignedBoneBox(
      [0, nmP[1] + (hdP[1]-nmP[1])*t0, nmP[2] + (hdP[2]-nmP[2])*t0],
      [0, nmP[1] + (hdP[1]-nmP[1])*t1, nmP[2] + (hdP[2]-nmP[2])*t1],
      1.02*sc, 1.12*sc, 'bone', 0.08
    );
    if (seg) nmC.push(seg);
  }
  byName.neck_base.cubes = nbC;
  byName.neck_mid.cubes = nmC;

  // Thoracic spine + sternum + arched double-sided ribcage + dual scapulae
  const cCubes = [];
  const yCB = cBox.min[1], yCT = cBox.max[1];
  for (let z = cBox.min[2] + 1.0*sc; z <= cBox.max[2] - 0.6*sc; z += 1.65*sc) {
    cCubes.push(mkCube([-0.68*sc, yCT - 2.3*sc, z], [0.68*sc, yCT - 1.15*sc, z + 1.22*sc], 'bone'));
    const hf = 1.0 - Math.min(1.0, Math.abs(z - (cBox.min[2]+2.8*sc)) / (4.2*sc));
    const spH = (0.72 + hf * 0.85) * sc;
    cCubes.push(mkCube([-0.32*sc, yCT - 1.25*sc, z + 0.25*sc], [0.32*sc, yCT - 1.25*sc + spH, z + 0.96*sc], 'bone'));
  }
  cCubes.push(mkCube([-0.55*sc, yCB + 0.75*sc, cBox.min[2] + 1.4*sc], [0.55*sc, yCB + 1.45*sc, cBox.max[2] - 0.2*sc], 'bone'));
  const cRibZs = [0.22, 0.44, 0.66, 0.88].map(t => cBox.min[2] + (cBox.max[2] - cBox.min[2]) * t);
  cRibZs.forEach((rz, idx) => {
    addArchedRib(cCubes, rz, yCT - 1.5*sc, yCB + 0.9*sc, hwC*0.90, +1, ribT, 'bone');
    addArchedRib(cCubes, rz, yCT - 1.5*sc, yCB + 0.9*sc, hwC*0.90, -1, ribT, 'bone', { stubOnly: idx === 2 });
  });
  const sk = 0.44 * sc;
  addScapula(cCubes, -1, hwC*0.88, yCT - 0.7*sc, yCB + 1.4*sc, cBox.min[2] + (cBox.max[2]-cBox.min[2])*0.42, 'bone', sk);
  addScapula(cCubes, +1, hwC*0.88, yCT - 0.7*sc, yCB + 1.4*sc, cBox.min[2] + (cBox.max[2]-cBox.min[2])*0.42, 'bone', sk);
  byName.chest.cubes = cCubes.filter(Boolean);

  // Waist lumbar spine + rear arched ribs
  const wCubes = [];
  const yWB = wBox.min[1], yWT = wBox.max[1];
  for (let z = wBox.min[2] + 0.4*sc; z <= wBox.max[2] - 0.6*sc; z += 1.65*sc) {
    wCubes.push(mkCube([-0.65*sc, yWT - 2.1*sc, z], [0.65*sc, yWT - 1.0*sc, z + 1.22*sc], 'bone'));
    wCubes.push(mkCube([-0.30*sc, yWT - 1.1*sc, z + 0.25*sc], [0.30*sc, yWT - 0.35*sc, z + 0.94*sc], 'bone'));
    wCubes.push(mkCube([-1.40*sc, yWT - 1.85*sc, z + 0.30*sc], [1.40*sc, yWT - 1.35*sc, z + 0.92*sc], 'bone'));
  }
  const wRibZs = [0.22, 0.56, 0.86].map(t => wBox.min[2] + (wBox.max[2] - wBox.min[2]) * t);
  wRibZs.forEach((rz, idx) => {
    addArchedRib(wCubes, rz, yWT - 1.4*sc, yWB + 1.2*sc, hwW*0.86, +1, ribT, 'bone');
    addArchedRib(wCubes, rz, yWT - 1.4*sc, yWB + 1.2*sc, hwW*0.86, -1, ribT, 'bone', { stubOnly: idx === 1 });
  });
  byName.waist.cubes = wCubes.filter(Boolean);

  // Hips sacrum + sleek antelope pelvis
  const hCubes = [];
  const yHB = hBox.min[1], yHT = hBox.max[1];
  for (let z = hBox.min[2] + 0.4*sc; z <= hBox.max[2] - 1.8*sc; z += 1.7*sc) {
    hCubes.push(mkCube([-0.62*sc, yHT - 2.0*sc, z], [0.62*sc, yHT - 0.95*sc, z + 1.25*sc], 'bone'));
    hCubes.push(mkCube([-0.28*sc, yHT - 1.05*sc, z + 0.28*sc], [0.28*sc, yHT - 0.40*sc, z + 0.92*sc], 'bone'));
  }
  addPelvis(hCubes, hwH*0.86, yHT - 0.4*sc, yHB + 1.6*sc, hBox.min[2] + 1.0*sc, hBox.max[2] - 1.3*sc, 'bone', sk);
  hCubes.push(mkCube([-0.38*sc, yHT - 2.6*sc, hBox.max[2] - 1.2*sc], [0.38*sc, yHT - 1.85*sc, hBox.max[2] + 0.3*sc], 'bone'));
  byName.hips.cubes = hCubes.filter(Boolean);

  // 2 snappable upper ribs + 1 scattered loose weathered antelope femur beside pelvis!
  const pieceMeta = [];
  const r1 = [], r2 = [];
  addArchedRib(r1, cRibZs[2], yCT - 1.5*sc, yCB + 0.9*sc, hwC*0.90, -1, ribT, 'bone', { tipOnly: true });
  addArchedRib(r2, wRibZs[1], yWT - 1.4*sc, yWB + 1.2*sc, hwW*0.86, -1, ribT, 'bone', { tipOnly: true });
  bones.push({ name: 'piece_rib_1', parent: 'chest', pivot: [...byName.chest.pivot], cubes: r1.filter(Boolean) });
  bones.push({ name: 'piece_rib_2', parent: 'waist', pivot: [...byName.waist.pivot], cubes: r2.filter(Boolean) });
  pieceMeta.push({ id: 'piece_rib_1', label: 'Bleached Chest Rib', parent: 'chest', layer: 'bone', requires: [], morsel: 'rib_bone', bones: ['piece_rib_1'], bit: 0 });
  pieceMeta.push({ id: 'piece_rib_2', label: 'Bleached Loin Rib',  parent: 'waist', layer: 'bone', requires: [], morsel: 'rib_bone', bones: ['piece_rib_2'], bit: 1 });

  const animCopy = JSON.parse(JSON.stringify(rawAnim));
  if (animCopy.root) animCopy.root.position = [0, 0, 0];
  bakePoseIntoBones(bones, animCopy, { jaw: [6, 0, 0], head: [2, 0, -4] });

  // Loose slender weathered antelope femur resting flat on desert sand beside pelvis (added AFTER grounding -> strictly Y=0.000!)
  const fLen = 7.4 * sc, fW = 0.95 * sc, fK = 1.55 * sc;
  const fX = -8.4 * sc, fZ = 8.2 * sc;
  bones.push({
    name: 'piece_loose_femur', parent: 'root', pivot: [fX, 0, fZ], rotation: [0, -28, 0],
    cubes: [
      mkCube([fX - fK*0.5, 0.0, fZ - fLen*0.5 - 0.65*sc], [fX + fK*0.5, fK*0.82, fZ - fLen*0.5 + 0.75*sc], 'bone_joint'),
      mkCube([fX - fW*0.5, 0.22*sc, fZ - fLen*0.5 + 0.55*sc], [fX + fW*0.5, fW*0.95 + 0.22*sc, fZ + fLen*0.5 - 0.55*sc], 'bone'),
      mkCube([fX - fK*0.52, 0.0, fZ + fLen*0.5 - 0.75*sc], [fX + fK*0.52, fK*0.85, fZ + fLen*0.5 + 0.65*sc], 'bone_joint'),
    ],
  });
  pieceMeta.push({ id: 'piece_loose_femur', label: 'Scattered Antelope Femur', parent: 'root', layer: 'bone', requires: [], morsel: 'leg_bone', bones: ['piece_loose_femur'], bit: 2 });
  for (const pm of pieceMeta) pm.centerPx = measureBoneSubtreeCenter(bones, pm.bones);

  const startY = variant === 'ram' ? 198 : variant === 'female' ? 166 : 154;
  const texels = variant === 'ram' ? 1.05 : variant === 'female' ? 1.15 : 1.05;
  const packInfo = packAndPaintNewCubes(bones, rgb, W, H, startY, texels, variant === 'fawn');
  const bounds = measureBounds(bones);
  const coreBounds = measureBounds(bones, 'piece_');
  const clashes = checkFaceClashes(bones, true);
  for (const b of bones) for (const c of (b.cubes || [])) delete c._carcassMod;
  const totalCubes = bones.reduce((a, b) => a + (b.cubes ? b.cubes.length : 0), 0);

  return {
    name: `remains_${baseName}_bones`,
    species: 'impala', variant, kind: 'bones',
    width: W, height: H,
    bones, rgb, totalCubes, bounds, coreBounds, clashes, packInfo,
    pieces: pieceMeta,
    visibleBounds: [rawGeo.description.visible_bounds_width, rawGeo.description.visible_bounds_height, rawGeo.description.visible_bounds_offset],
  };
}

function buildImpalaAll() {
  const models = [];
  for (const variant of ['ram', 'female', 'fawn']) {
    const meaty = buildImpalaPeelable(variant);
    const bones = buildImpalaBones(variant);
    for (const r of [meaty, bones]) {
      const okY = Math.abs(r.bounds.min[1]) < 0.02 && r.coreBounds.min[1] >= -0.02 && r.coreBounds.min[1] <= 3.0;
      const okAtlas = r.packInfo.usedEndY <= r.height;
      console.log(
        `${r.name.padEnd(28)} cubes=${String(r.totalCubes).padStart(3)}  pieces=${String(r.pieces.length).padStart(2)}  ` +
        `minY=${r.bounds.min[1].toFixed(3)} coreMinY=${r.coreBounds.min[1].toFixed(3)}  ` +
        `clashes=${r.clashes.length}  packed=${r.packInfo.packedFaces} (endY=${r.packInfo.usedEndY}/${r.height})  ` +
        `${okY && okAtlas && r.clashes.length === 0 ? 'OK' : 'WARN'}`
      );
      if (!okY) {
        const byMin = r.bones.filter(b => b.cubes && b.cubes.length).map(b => ({
          name: b.name,
          minY: r3(measureBounds(r.bones.filter(x => { let cur = b; while (cur) { if (cur.name === x.name) return true; cur = r.bones.find(p => p.name === cur.parent); } return false; })).min[1])
        })).sort((a, b) => a.minY - b.minY).slice(0, 5);
        console.log('  LOWEST BONES:', byMin);
      }
      if (r.clashes.length) console.log('  CLASHES:', r.clashes.slice(0, 6));
    }
    models.push(meaty, bones);
  }
  const morsels = buildSharedMorsels();
  const predators = [
    extractPredatorHead('lioness', ['neck', 'head', 'jaw', 'tongue', 'tongue_tip', 'ear_l', 'ear_r', 'eye_l', 'eye_r', 'lid_l', 'lid_r', 'pupil_l', 'pupil_r', 'carry'], 1.0),
    extractPredatorHead('spotted_hyena', ['neck', 'mane_neck', 'head', 'jaw', 'tongue', 'ear_l', 'ear_r', 'eye_l', 'eye_r', 'lid_l', 'lid_r', 'pupil_l', 'pupil_r', 'carry'], 1.0),
    extractPredatorHead('vulture', ['neck_1', 'neck_2', 'ruff', 'head', 'jaw', 'lid_left', 'lid_right'], 0.625),
  ];
  return { models, morsels, predators };
}

// ============================================================================
// WARTHOG BUILDERS: Boar (`warthog`), Sow (`warthog_sow`), Piglet (`warthog_piglet`)
//   - Preserves 100% of hand-painted warty grey-brown skin & shaggy dorsal manes!
//   - Orientation: `warthog_carcass.animation.json` rotates waist Z=-86,
//     so `+X` (left side, `leg_fl_*` / `leg_hl_*`) faces UP toward the sky,
//     and `-X` (right side, `leg_fr_*` / `leg_hr_*`) rests DOWN on the ground!
// ============================================================================
function buildWarthogSkull(headBone, jawBone, variant, opts = {}) {
  const sc = variant === 'piglet' ? 0.54 : variant === 'sow' ? 0.90 : 1.0;
  const enclosed = !!opts.enclosed;
  const boneMat = opts.fresh ? 'bone_fresh' : 'bone';
  const hp = headBone.pivot;
  const jp = jawBone.pivot;
  // Slightly tighter inset when enclosed inside living head & jaw flesh!
  const wx = enclosed ? (variant === 'piglet' ? 0.54 : 0.68) : 1.0;
  const wy = enclosed ? (variant === 'piglet' ? 0.62 : 0.72) : 1.0;
  const wz = enclosed ? (variant === 'piglet' ? 0.78 : 0.84) : 1.0;

  // Head coordinates relative to headBone.pivot (on Boar: [0, 11.5, -7.5])
  const cx = hp[0], cy = hp[1], cz = hp[2];
  const hCubes = [];
  const addH = (dx0, dy0, dz0, dx1, dy1, dz1, mat, o) => {
    const c = mkCube(
      [cx + dx0*sc*wx, cy + dy0*sc*wy, cz + dz0*sc*wz],
      [cx + dx1*sc*wx, cy + dy1*sc*wy, cz + dz1*sc*wz],
      mat, o
    );
    if (c) hCubes.push(c);
  };

  // 1. Tall blocky porcine cranium + nuchal crest + occiput + dark foramen magnum
  addH(-2.15, -0.95, -1.65,  2.15,  2.35,  1.05, boneMat);
  addH(-1.65, -1.15,  0.85,  1.65,  1.75,  1.38, boneMat);
  addH(-0.78, -0.52,  1.28,  0.78,  0.52,  1.48, 'socket');
  // Broad flat elevated warthog forehead roof
  addH(-2.45,  1.65, -2.72,  2.45,  2.72,  0.55, boneMat);

  // 2. Iconic HIGH-SET elevated warthog eye orbits + flared bony zygomatic cheek arches!
  for (const s of [1, -1]) {
    const xCav = [Math.min(s*1.35, s*2.32), Math.max(s*1.35, s*2.32)];
    addH(xCav[0],  0.92, -2.95, xCav[1],  2.05, -1.65, 'socket');
    const xRim = [Math.min(s*1.58, s*2.62), Math.max(s*1.58, s*2.62)];
    addH(xRim[0],  2.12, -3.12, xRim[1],  2.82, -1.48, boneMat); // elevated brow turret!
    addH(xRim[0],  0.22, -3.02, xRim[1],  0.86, -0.82, boneMat); // broad flared cheek arch
    const xBar = [Math.min(s*2.02, s*2.58), Math.max(s*2.02, s*2.58)];
    addH(xBar[0],  0.80, -1.78, xBar[1],  2.18, -1.32, boneMat); // rear bar
    addH(xBar[0],  0.84, -3.16, xBar[1],  2.14, -2.74, boneMat); // front bar
  }

  // 3. Long broad sloping shovel-rostrum (rotated down like a real warthog!) + dark nasal opening + canine tusk flanges!
  const snPitch = enclosed ? 27 : 26;
  addH(-1.62, -0.25, -5.85,  1.62,  1.02, -2.35, boneMat, { rotation: [snPitch, 0, 0] }); // broad flat nasal plate
  addH(-1.18, -1.55, -6.35,  1.18, -0.20, -3.25, 'socket', { rotation: [snPitch, 0, 0] }); // dark nasal cavity
  for (const s of [1, -1]) {
    const xm = [Math.min(s*1.12, s*1.92), Math.max(s*1.12, s*1.92)];
    addH(xm[0], -1.85, -5.65, xm[1], -0.25, -2.25, boneMat, { rotation: [snPitch, 0, 0] }); // maxilla walls
    // Flared bony canine tusk sheaths (sockets where the curved tusks erupt on Boar & Sow!)
    if (variant !== 'piglet') {
      const xf = [Math.min(s*1.25, s*2.38), Math.max(s*1.25, s*2.38)];
      addH(xf[0], -2.35, -5.85, xf[1], -1.15, -3.95, 'bone_joint', { rotation: [12, s*14, 0] });
    }
    const xt = [Math.min(s*1.18, s*1.74), Math.max(s*1.18, s*1.74)];
    addH(xt[0], -2.22, -4.75, xt[1], -1.68, -2.35, 'teeth', { rotation: [snPitch, 0, 0] });
  }
  addH(-1.42, -2.35, -6.68,  1.42, -1.32, -5.75, boneMat, { rotation: [18, 0, 0] }); // flat shovel snout tip
  addH(-1.25, -1.92, -4.55,  1.25, -1.42, -1.65, boneMat, { rotation: [22, 0, 0] }); // hard palate
  headBone.cubes = hCubes;

  // 4. Heavy porcine lower mandible (`jaw`) relative to jawBone.pivot
  const jx = jp[0], jy = jp[1], jz = jp[2];
  const jCubes = [];
  const addJ = (dx0, dy0, dz0, dx1, dy1, dz1, mat, o) => {
    const c = mkCube(
      [jx + dx0*sc*wx, jy + dy0*sc*wy, jz + dz0*sc*wz],
      [jx + dx1*sc*wx, jy + dy1*sc*wy, jz + dz1*sc*wz],
      mat, o
    );
    if (c) jCubes.push(c);
  };
  const jPitch = enclosed ? 26 : 24;
  addJ(-1.18, -1.42, -3.75,  1.18, -0.78, -2.05, boneMat, { rotation: [jPitch, 0, 0] }); // broad pig chin
  addJ(-0.85, -0.92, -3.85,  0.85, -0.45, -3.15, 'teeth',   { rotation: [jPitch, 0, 0] }); // front incisors
  for (const s of [1, -1]) {
    const xj = [Math.min(s*0.82, s*1.52), Math.max(s*0.82, s*1.52)];
    addJ(xj[0], -1.55, -3.25, xj[1], -0.62,  0.25, boneMat, { rotation: [jPitch, 0, 0] }); // thick mandible body
    const xr = [Math.min(s*0.95, s*1.38), Math.max(s*0.95, s*1.38)];
    addJ(xr[0], -1.15, -0.55, xr[1], enclosed ? 0.45 : 1.25, 0.45, boneMat);              // ascending ramus
    const xtm = [Math.min(s*0.88, s*1.42), Math.max(s*0.88, s*1.42)];
    addJ(xtm[0], -0.72, -2.55, xtm[1], -0.32, -0.65, 'teeth', { rotation: [jPitch, 0, 0] });
  }
  jawBone.cubes = jCubes;
}

function buildWarthogPeelable(variant) {
  const baseName = variant === 'boar' ? 'warthog' : variant === 'sow' ? 'warthog_sow' : 'warthog_piglet';
  const sc = variant === 'piglet' ? 0.54 : variant === 'sow' ? 0.90 : 1.0;
  const rawGeo = JSON.parse(fs.readFileSync(path.join(ASSETS, 'geo', 'entity', `${baseName}.geo.json`), 'utf8'))['minecraft:geometry'][0];
  const rawAnim = JSON.parse(fs.readFileSync(path.join(ASSETS, 'animations', 'entity', 'warthog_carcass.animation.json'), 'utf8')).animations.carcass.bones;
  const srcPng = readPng(path.join(ASSETS, 'textures', 'entity', `${baseName}.png`));

  const W = rawGeo.description.texture_width;
  const srcH = rawGeo.description.texture_height;
  // Expand Sow (256x256 -> 256x512) & Piglet (256x128 -> 256x256) vertically so existing UVs stay 100% pixel-identical with ample packing headroom!
  const H = variant === 'sow' ? 512 : variant === 'piglet' ? 256 : srcH;
  const rgb = new Uint8Array(W * H * 3);
  rgb.set(srcPng.rgb, 0);
  const bones = flipGameFaces(rawGeo.bones);
  const byName = {};
  bones.forEach(b => byName[b.name] = b);

  const cBox = measureCubesBox(byName.chest.cubes);
  const wBox = measureCubesBox(byName.waist.cubes);
  const hBox = measureCubesBox(byName.hips.cubes);
  const hwC = (cBox.max[0] - cBox.min[0]) * 0.5;
  const hwW = (wBox.max[0] - wBox.min[0]) * 0.5;
  const hwH = (hBox.max[0] - hBox.min[0]) * 0.5;
  const ribT = r3(0.68 * sc);

  const pieceMeta = [];
  function addPiece(id, label, parentName, layer, requires, morsel, cubes, extraBones = null) {
    const parent = byName[parentName];
    const cleanCubes = (cubes || []).filter(Boolean);
    const bn = { name: id, parent: parentName, pivot: [...parent.pivot], cubes: cleanCubes };
    bones.push(bn);
    byName[id] = bn;
    pieceMeta.push({
      id, label, parent: parentName, layer, requires, morsel,
      bones: extraBones ? [id, ...extraBones] : [id],
      bit: pieceMeta.length,
    });
    return bn;
  }

  // Remember: Warthog lies with `+X` UP (sky side) and `-X` DOWN (ground side)!
  const cutX = r3(-0.90 * sc);

  // --------------------------------------------------------------------------
  // 1. SLICE HAND-PAINTED LIVING WARTHOG TORSO INTO UPPER HIDE + LOWER CRADLE
  // --------------------------------------------------------------------------
  const chestUnderHide = [], shoulderHide = [], chestHide = [];
  const chestZMid = cBox.min[2] + (cBox.max[2] - cBox.min[2]) * 0.48;
  byName.chest.cubes.forEach((c, idx) => {
    // Side shoulder pads (idx 6 = +X upper pad, idx 7 = -X lower pad) stay intact on their side!
    if (idx === 6) { shoulderHide.push(c); return; }
    if (idx === 7) { chestUnderHide.push(c); return; }
    const lo = cloneCubeSlice(c, 0, -999, cutX - 0.03, null, 'cavity');
    if (lo) chestUnderHide.push(lo);
    const up = cloneCubeSlice(c, 0, cutX + 0.03, 999, 'hide_inner', null);
    if (!up) return;
    if (idx === 5) {
      shoulderHide.push(up);
    } else {
      const fPart = cloneCubeSlice(up, 2, -999, chestZMid - 0.03, null, 'hide_inner');
      const rPart = cloneCubeSlice(up, 2, chestZMid + 0.03, 999, 'hide_inner', null);
      if (fPart) shoulderHide.push(fPart);
      if (rPart) chestHide.push(rPart);
    }
  });

  const waistUnderHide = [], flankHide = [];
  const zBiteA = wBox.min[2] + (wBox.max[2] - wBox.min[2]) * 0.24;
  const zBiteB = wBox.min[2] + (wBox.max[2] - wBox.min[2]) * 0.74;
  byName.waist.cubes.forEach((c, idx) => {
    const lo = cloneCubeSlice(c, 0, -999, cutX - 0.03, null, 'cavity');
    if (lo) waistUnderHide.push(lo);
    const up = cloneCubeSlice(c, 0, cutX + 0.03, 999, 'hide_inner', null);
    if (!up) return;
    // Carve clean Stage-1 open flank bite window out of the broad mid-flank cube (idx 2)!
    if (idx === 2) {
      const fRim = cloneCubeSlice(up, 2, -999, zBiteA, null, 'meat_edge');
      const rRim = cloneCubeSlice(up, 2, zBiteB, 999, 'meat_edge', null);
      if (fRim) flankHide.push(fRim);
      if (rRim) flankHide.push(rRim);
    } else {
      flankHide.push(up);
    }
  });

  const hipsUnderHide = [], haunchHide = [];
  byName.hips.cubes.forEach((c, idx) => {
    if (idx === 6) { haunchHide.push(c); return; }
    if (idx === 7) { hipsUnderHide.push(c); return; }
    const lo = cloneCubeSlice(c, 0, -999, cutX - 0.03, null, 'hide_inner');
    if (lo) hipsUnderHide.push(lo);
    const up = cloneCubeSlice(c, 0, cutX + 0.03, 999, 'hide_inner', null);
    if (up) haunchHide.push(up);
  });

  const livingNeckCubes = byName.neck.cubes;

  // --------------------------------------------------------------------------
  // 2. PERMANENT STOCKY BARREL-CHESTED WARTHOG DESERT SKELETON CORE
  // --------------------------------------------------------------------------
  const sk = 0.44 * sc;
  const chestCore = [];
  const yCB = cBox.min[1], yCT = cBox.max[1];
  for (let z = cBox.min[2] + 0.8*sc; z <= cBox.max[2] - 0.5*sc; z += 1.45*sc) {
    chestCore.push(mkCube([-0.75*sc, yCT - 2.35*sc, z], [0.75*sc, yCT - 1.15*sc, z + 1.08*sc], 'bone'));
    const hf = 1.0 - Math.min(1.0, Math.abs(z - (cBox.min[2]+2.2*sc)) / (3.4*sc));
    const spH = (0.75 + hf * 0.95) * sc;
    chestCore.push(mkCube([-0.34*sc, yCT - 1.25*sc, z + 0.22*sc], [0.34*sc, yCT - 1.25*sc + spH, z + 0.84*sc], 'bone'));
  }
  chestCore.push(mkCube([-0.62*sc, yCB + 0.85*sc, cBox.min[2] + 1.2*sc], [0.62*sc, yCB + 1.55*sc, cBox.max[2] - 0.2*sc], 'bone'));
  const cRibZs = [0.22, 0.48, 0.74, 0.92].map(t => cBox.min[2] + (cBox.max[2] - cBox.min[2]) * t);
  cRibZs.forEach((rz, idx) => {
    // Lower (-X) ribs intact; Upper (+X) ribs have idx 2 snappable in `piece_rib_1`!
    addArchedRib(chestCore, rz, yCT - 1.55*sc, yCB + 0.95*sc, hwC*0.84, -1, ribT, 'bone_fresh');
    addArchedRib(chestCore, rz, yCT - 1.55*sc, yCB + 0.95*sc, hwC*0.84, +1, ribT, 'bone_fresh', { stubOnly: idx === 2 });
  });
  addScapula(chestCore, +1, hwC*0.82, yCT - 0.8*sc, yCB + 1.5*sc, cBox.min[2] + (cBox.max[2]-cBox.min[2])*0.45, 'bone', sk);
  addScapula(chestCore, -1, hwC*0.82, yCT - 0.8*sc, yCB + 1.5*sc, cBox.min[2] + (cBox.max[2]-cBox.min[2])*0.45, 'bone', sk);
  byName.chest.cubes = chestCore.filter(Boolean);

  // Waist: stocky lumbar spine + rear arched ribs (idx 1 upper +X snappable in `piece_rib_2`)
  const waistCore = [];
  const yWB = wBox.min[1], yWT = wBox.max[1];
  for (let z = wBox.min[2] + 0.4*sc; z <= wBox.max[2] - 0.5*sc; z += 1.50*sc) {
    waistCore.push(mkCube([-0.72*sc, yWT - 2.2*sc, z], [0.72*sc, yWT - 1.05*sc, z + 1.10*sc], 'bone'));
    waistCore.push(mkCube([-0.32*sc, yWT - 1.15*sc, z + 0.24*sc], [0.32*sc, yWT - 0.35*sc, z + 0.84*sc], 'bone'));
    waistCore.push(mkCube([-1.45*sc, yWT - 1.9*sc, z + 0.26*sc], [1.45*sc, yWT - 1.35*sc, z + 0.84*sc], 'bone'));
  }
  const wRibZs = [0.22, 0.56, 0.86].map(t => wBox.min[2] + (wBox.max[2] - wBox.min[2]) * t);
  wRibZs.forEach((rz, idx) => {
    addArchedRib(waistCore, rz, yWT - 1.45*sc, yWB + 1.15*sc, hwW*0.80, -1, ribT, 'bone_fresh');
    addArchedRib(waistCore, rz, yWT - 1.45*sc, yWB + 1.15*sc, hwW*0.80, +1, ribT, 'bone_fresh', { stubOnly: idx === 1 });
  });
  byName.waist.cubes = waistCore.filter(Boolean);

  // Hips: sacrum + sturdy compact warthog pelvis + bony tail nub
  const hipsCore = [];
  const yHB = hBox.min[1], yHT = hBox.max[1];
  for (let z = hBox.min[2] + 0.4*sc; z <= hBox.max[2] - 1.4*sc; z += 1.55*sc) {
    hipsCore.push(mkCube([-0.68*sc, yHT - 2.05*sc, z], [0.68*sc, yHT - 0.95*sc, z + 1.12*sc], 'bone'));
    hipsCore.push(mkCube([-0.30*sc, yHT - 1.05*sc, z + 0.24*sc], [0.30*sc, yHT - 0.38*sc, z + 0.82*sc], 'bone'));
  }
  addPelvis(hipsCore, hwH*0.82, yHT - 0.45*sc, yHB + 1.45*sc, hBox.min[2] + 0.7*sc, hBox.max[2] - 1.1*sc, 'bone', sk);
  hipsCore.push(mkCube([-0.40*sc, yHT - 2.4*sc, hBox.max[2] - 1.0*sc], [0.40*sc, yHT - 1.65*sc, hBox.max[2] + 0.3*sc], 'bone'));
  byName.hips.cubes = hipsCore.filter(Boolean);

  // Short thick warthog cervical vertebrae inside `neck`
  const nBox = measureCubesBox(livingNeckCubes);
  const nCy = (nBox.min[1] + nBox.max[1]) * 0.5 + 0.5*sc;
  const neckCore = [];
  for (let z = nBox.min[2] + 0.5*sc; z <= nBox.max[2] - 0.5*sc; z += 1.35*sc) {
    neckCore.push(mkCube([-0.92*sc, nCy - 1.05*sc, z], [0.92*sc, nCy + 0.95*sc, z + 1.02*sc], 'bone'));
    neckCore.push(mkCube([-1.42*sc, nCy - 0.45*sc, z + 0.22*sc], [1.42*sc, nCy + 0.35*sc, z + 0.78*sc], 'bone'));
  }
  byName.neck.cubes = neckCore.filter(Boolean);

  // Head & Jaw: enclosed 3D Warthog skull + curved tusks remain on `head` & `jaw`, living warty head flesh moves to `piece_head_flesh`!
  const livingHeadCubes = byName.head.cubes;
  const livingJawCubes = byName.jaw.cubes;
  buildWarthogSkull(byName.head, byName.jaw, variant, { enclosed: true, fresh: true });
  const headFleshBone = { name: 'piece_head_flesh', parent: 'head', pivot: [...byName.head.pivot], cubes: livingHeadCubes };
  const jawFleshBone  = { name: 'piece_jaw_flesh',  parent: 'jaw',  pivot: [...byName.jaw.pivot],  cubes: livingJawCubes };
  bones.push(headFleshBone, jawFleshBone);
  byName.piece_head_flesh = headFleshBone;
  byName.piece_jaw_flesh = jawFleshBone;
  for (const sn of ['ear_l','ear_r','brow_l','brow_r','lid_l','lid_r','pupil_l','pupil_r']) {
    if (byName[sn]) byName[sn].parent = 'piece_head_flesh';
  }
  if (byName.tongue) byName.tongue.parent = 'piece_jaw_flesh';

  // Upper sky-side (+X) leg humerus/femur core inside `leg_fl_upper` & `leg_hl_thigh`
  const flMeatCubes = byName.leg_fl_upper.cubes.map(c => { const o = JSON.parse(JSON.stringify(c)); o._faceMat = { west: 'meat_fresh' }; return o; });
  const hlMeatCubes = byName.leg_hl_thigh.cubes.map(c => { const o = JSON.parse(JSON.stringify(c)); o._faceMat = { west: 'meat_fresh' }; return o; });
  const flBox = measureCubesBox(byName.leg_fl_upper.cubes);
  const flCx = (flBox.min[0]+flBox.max[0])*0.5, flCz = (flBox.min[2]+flBox.max[2])*0.5;
  byName.leg_fl_upper.cubes = [
    mkCube([flCx-0.58*sc, flBox.max[1]-0.82*sc, flCz-0.65*sc], [flCx+0.58*sc, flBox.max[1]-0.05*sc, flCz+0.65*sc], 'bone_joint'),
    mkCube([flCx-0.42*sc, flBox.min[1]+0.35*sc, flCz-0.45*sc], [flCx+0.42*sc, flBox.max[1]-0.62*sc, flCz+0.45*sc], 'bone_fresh'),
    mkCube([flCx-0.54*sc, flBox.min[1]+0.05*sc, flCz-0.58*sc], [flCx+0.54*sc, flBox.min[1]+0.62*sc, flCz+0.58*sc], 'bone_joint'),
  ];
  const hlBox = measureCubesBox(byName.leg_hl_thigh.cubes);
  const hlCx = (hlBox.min[0]+hlBox.max[0])*0.5, hlCz = (hlBox.min[2]+hlBox.max[2])*0.5;
  byName.leg_hl_thigh.cubes = [
    mkCube([hlCx-0.60*sc, hlBox.max[1]-0.82*sc, hlCz-0.68*sc], [hlCx+0.60*sc, hlBox.max[1]-0.05*sc, hlCz+0.68*sc], 'bone_joint'),
    mkCube([hlCx-0.44*sc, hlBox.min[1]+0.35*sc, hlCz-0.48*sc], [hlCx+0.44*sc, hlBox.max[1]-0.62*sc, hlCz+0.48*sc], 'bone_fresh'),
    mkCube([hlCx-0.56*sc, hlBox.min[1]+0.05*sc, hlCz-0.60*sc], [hlCx+0.56*sc, hlBox.min[1]+0.62*sc, hlCz+0.60*sc], 'bone_joint'),
  ];

  // Wrap all 4 legs + tufted tail for whole-limb detachment!
  function wrapBoneAsPiece(wrapperId, targetBoneName) {
    const t = byName[targetBoneName];
    const p = byName[t.parent];
    const w = { name: wrapperId, parent: t.parent, pivot: [...p.pivot], cubes: [] };
    bones.push(w);
    byName[wrapperId] = w;
    t.parent = wrapperId;
    return w;
  }
  wrapBoneAsPiece('piece_leg_front_whole', 'leg_fl_upper'); // sky-side (+X) front leg
  wrapBoneAsPiece('piece_leg_hind_whole',  'leg_hl_thigh'); // sky-side (+X) hind leg
  wrapBoneAsPiece('piece_leg_lower_front', 'leg_fr_upper'); // ground-side (-X) front leg
  wrapBoneAsPiece('piece_leg_lower_hind',  'leg_hr_thigh'); // ground-side (-X) hind leg
  wrapBoneAsPiece('piece_tail',            'tail_1');

  // --------------------------------------------------------------------------
  // 3. 23 INDIVIDUALLY PEELABLE `piece_*` BONES (Bristle manes peel with chest & neck hide!)
  // --------------------------------------------------------------------------
  addPiece('piece_hide_flank',    'Mid-Flank Hide',             'waist', 'hide', [], 'fresh_steak', flankHide);
  const hideChestBone = addPiece('piece_hide_chest', 'Chest Hide & Back Mane', 'chest', 'hide', [], 'fresh_steak', chestHide);
  if (byName.mane_back) byName.mane_back.parent = hideChestBone.name;
  addPiece('piece_hide_shoulder', 'Shoulder Hide',              'chest', 'hide', [], 'fresh_steak', shoulderHide);
  addPiece('piece_hide_haunch',   'Rump & Haunch Hide',         'hips',  'hide', [], 'fresh_steak', haunchHide);
  const hideNeckBone = addPiece('piece_hide_neck', 'Neck Hide & Shaggy Crest', 'neck', 'hide', ['piece_hide_shoulder'], 'fresh_steak', livingNeckCubes);
  if (byName.mane_neck) byName.mane_neck.parent = hideNeckBone.name;

  // [5..9] Prime Marbled Pork/Warthog Steaks (tucked cleanly inside `+X` sky side under the hide!)
  addPiece('piece_meat_flank', 'Belly & Loin Chop', 'waist', 'meat', ['piece_hide_flank'], 'fresh_steak', [
    mkCube([hwW*0.42, yWB + 1.5*sc, wBox.min[2] + 0.35*sc], [hwW*0.95, yWT - 1.35*sc, wBox.max[2] - 0.35*sc], 'meat_fresh'),
    mkCube([0.45*sc,  yWT - 2.2*sc, wBox.min[2] + 0.5*sc],  [hwW*0.74, yWT - 0.85*sc, wBox.max[2] - 0.5*sc], 'meat_fresh'),
  ]);
  addPiece('piece_meat_ribs_front', 'Front Rib Rack', 'chest', 'meat', ['piece_hide_chest'], 'fresh_steak', [
    mkCube([hwC*0.44, yCB + 1.4*sc, chestZMid + 0.1*sc], [hwC*0.84, yCT - 1.8*sc, chestZMid + (cBox.max[2]-chestZMid)*0.48], 'meat_fresh'),
    mkCube([0.45*sc,  yCT - 2.2*sc, chestZMid + 0.15*sc], [hwC*0.68, yCT - 0.9*sc, chestZMid + (cBox.max[2]-chestZMid)*0.46], 'meat_fresh'),
  ]);
  addPiece('piece_meat_ribs_mid', 'Mid Rib Rack', 'chest', 'meat', ['piece_hide_chest'], 'fresh_steak', [
    mkCube([hwC*0.44, yCB + 1.45*sc, chestZMid + (cBox.max[2]-chestZMid)*0.52], [hwC*0.84, yCT - 1.75*sc, cBox.max[2] - 0.2*sc], 'meat_fresh'),
    mkCube([0.45*sc,  yCT - 2.15*sc, chestZMid + (cBox.max[2]-chestZMid)*0.54], [hwC*0.68, yCT - 0.9*sc, cBox.max[2] - 0.25*sc], 'meat_fresh'),
  ]);
  addPiece('piece_meat_shoulder', 'Shoulder Roast', 'chest', 'meat', ['piece_hide_shoulder'], 'fresh_steak', [
    mkCube([hwC*0.32, yCB + 1.4*sc, cBox.min[2] + 0.9*sc], [hwC*0.82, yCT - 1.4*sc, chestZMid - 0.1*sc], 'meat_fresh'),
    mkCube([-0.25*sc, yCT - 2.1*sc, cBox.min[2] + 1.1*sc], [hwC*0.64, yCT - 0.85*sc, chestZMid - 0.15*sc], 'meat_fresh'),
  ]);
  addPiece('piece_meat_haunch', 'Prime Warthog Ham', 'hips', 'meat', ['piece_hide_haunch'], 'fresh_steak', [
    mkCube([hwH*0.30, yHB + 1.3*sc, hBox.min[2] + 0.4*sc], [hwH*0.82, yHT - 1.2*sc, hBox.max[2] - 1.1*sc], 'meat_fresh'),
    mkCube([0.25*sc,  yHT - 1.9*sc, hBox.min[2] + 0.5*sc], [hwH*0.68, yHT - 0.75*sc, hBox.max[2] - 1.3*sc], 'meat_fresh'),
  ]);

  // [10..11] Upper Leg Meat Sleeves
  addPiece('piece_meat_leg_front', 'Upper Foreleg Meat',  'leg_fl_upper', 'meat', ['piece_hide_shoulder'], 'fresh_steak', flMeatCubes);
  addPiece('piece_meat_leg_hind',  'Hind Leg Drumstick',  'leg_hl_thigh', 'meat', ['piece_hide_haunch'],   'fresh_steak', hlMeatCubes);

  // [12..13] Inner Scraps
  addPiece('piece_meat_neck', 'Thick Neck Strip', 'neck', 'scrap', ['piece_hide_neck'], 'dried_scrap', [
    mkCube([0.45*sc, nCy - 1.15*sc, nBox.min[2] + 0.7*sc], [2.05*sc, nCy + 1.15*sc, nBox.max[2] - 0.6*sc], 'meat_dried'),
  ]);
  addPiece('piece_scrap_loin', 'Spine & Rib Scraps', 'waist', 'scrap', ['piece_meat_flank', 'piece_meat_ribs_mid'], 'dried_scrap', [
    mkCube([-0.55*sc, yWT - 1.7*sc, wBox.min[2] + 0.8*sc], [0.85*sc, yWT - 0.82*sc, wBox.max[2] - 0.8*sc], 'meat_dried'),
    mkCube([hwW*0.42, yWB + 1.8*sc, wBox.min[2] + 1.1*sc], [hwW*0.76, yWB + 3.2*sc, wBox.min[2] + 2.6*sc], 'meat_dried'),
  ]);

  // [14] Head Flesh, Warts & Ears -> reveals tusked Warthog skull!
  pieceMeta.push({
    id: 'piece_head_flesh', label: 'Warty Head Flesh (Reveals Tusked Skull!)',
    parent: 'head', layer: 'scrap', requires: ['piece_hide_neck'], morsel: 'dried_scrap',
    bones: ['piece_head_flesh', 'piece_jaw_flesh'], bit: pieceMeta.length,
  });

  // [15] Tufted Tail
  pieceMeta.push({
    id: 'piece_tail', label: 'Tufted Tail',
    parent: 'hips', layer: 'scrap', requires: ['piece_hide_haunch'], morsel: 'dried_scrap',
    bones: ['piece_tail'], bit: pieceMeta.length,
  });

  // [16..19] All 4 Detachable Warthog Legs -> Torn Leg & Marrow Bone morsel!
  pieceMeta.push({ id: 'piece_leg_front_whole', label: 'Upper Front Leg (Detach!)',  parent: 'chest', layer: 'limb', requires: ['piece_meat_leg_front'], morsel: 'leg_bone', bones: ['piece_leg_front_whole'], bit: pieceMeta.length });
  pieceMeta.push({ id: 'piece_leg_hind_whole',  label: 'Upper Hind Leg (Detach!)',   parent: 'hips',  layer: 'limb', requires: ['piece_meat_leg_hind'],  morsel: 'leg_bone', bones: ['piece_leg_hind_whole'],  bit: pieceMeta.length });
  pieceMeta.push({ id: 'piece_leg_lower_front', label: 'Lower Front Leg (Drag Off!)',parent: 'chest', layer: 'limb', requires: ['piece_meat_shoulder'],  morsel: 'leg_bone', bones: ['piece_leg_lower_front'], bit: pieceMeta.length });
  pieceMeta.push({ id: 'piece_leg_lower_hind',  label: 'Lower Hind Leg (Drag Off!)', parent: 'hips',  layer: 'limb', requires: ['piece_meat_haunch'],    morsel: 'leg_bone', bones: ['piece_leg_lower_hind'],  bit: pieceMeta.length });

  // [20] Lower Pelt Cradle
  const underC = { name: 'piece_hide_under_chest', parent: 'chest', pivot: [...byName.chest.pivot], cubes: chestUnderHide };
  const underW = { name: 'piece_hide_under_waist', parent: 'waist', pivot: [...byName.waist.pivot], cubes: waistUnderHide };
  const underH = { name: 'piece_hide_under_hips',  parent: 'hips',  pivot: [...byName.hips.pivot],  cubes: hipsUnderHide };
  bones.push(underC, underW, underH);
  byName.piece_hide_under_chest = underC; byName.piece_hide_under_waist = underW; byName.piece_hide_under_hips = underH;
  pieceMeta.push({
    id: 'piece_hide_under_chest', label: 'Lower Hide & Belly Floor',
    parent: 'chest', layer: 'scrap', requires: ['piece_meat_flank', 'piece_meat_ribs_front', 'piece_meat_haunch'], morsel: 'dried_scrap',
    bones: ['piece_hide_under_chest', 'piece_hide_under_waist', 'piece_hide_under_hips'], bit: pieceMeta.length,
  });

  // [21..22] 2 Hyena-Snappable Upper (+X) Warthog Ribs!
  const rib1Cubes = [];
  addArchedRib(rib1Cubes, cRibZs[2], yCT - 1.55*sc, yCB + 0.95*sc, hwC*0.84, +1, ribT, 'bone_fresh', { tipOnly: true });
  addPiece('piece_rib_1', 'Chest Rib Bone (Snap Off!)', 'chest', 'bone', ['piece_meat_ribs_mid'], 'rib_bone', rib1Cubes);
  const rib2Cubes = [];
  addArchedRib(rib2Cubes, wRibZs[1], yWT - 1.45*sc, yWB + 1.15*sc, hwW*0.80, +1, ribT, 'bone_fresh', { tipOnly: true });
  addPiece('piece_rib_2', 'Loin Rib Bone (Snap Off!)',  'waist', 'bone', ['piece_meat_flank'],    'rib_bone', rib2Cubes);

  const animCopy = JSON.parse(JSON.stringify(rawAnim));
  if (animCopy.root) animCopy.root.position = [0, 0, 0];
  const lidDrop = variant === 'piglet' ? -0.32 : variant === 'sow' ? -0.46 : -0.52;
  if (animCopy.lid_l && animCopy.lid_l.position) animCopy.lid_l.position[1] = lidDrop;
  if (animCopy.lid_r && animCopy.lid_r.position) animCopy.lid_r.position[1] = lidDrop;
  bakePoseIntoBones(bones, animCopy, { ear_r: [10, 38, 18] });

  for (const pm of pieceMeta) pm.centerPx = measureBoneSubtreeCenter(bones, pm.bones);

  const startY = variant === 'boar' ? 168 : variant === 'sow' ? 258 : 130;
  const texels = variant === 'boar' ? 1.10 : variant === 'sow' ? 1.05 : 1.05;
  const packInfo = packAndPaintNewCubes(bones, rgb, W, H, startY, texels, variant === 'piglet');
  const bounds = measureBounds(bones);
  const coreBounds = measureBounds(bones, 'piece_');
  const clashes = checkFaceClashes(bones, true);
  for (const b of bones) for (const c of (b.cubes || [])) delete c._carcassMod;
  const totalCubes = bones.reduce((a, b) => a + (b.cubes ? b.cubes.length : 0), 0);

  return {
    name: `remains_${baseName}_meaty`,
    species: 'warthog', variant, kind: 'meaty',
    width: W, height: H,
    bones, rgb, totalCubes, bounds, coreBounds, clashes, packInfo,
    pieces: pieceMeta,
    visibleBounds: [rawGeo.description.visible_bounds_width, rawGeo.description.visible_bounds_height, rawGeo.description.visible_bounds_offset],
  };
}

function buildWarthogBones(variant) {
  const baseName = variant === 'boar' ? 'warthog' : variant === 'sow' ? 'warthog_sow' : 'warthog_piglet';
  const sc = variant === 'piglet' ? 0.54 : variant === 'sow' ? 0.90 : 1.0;
  const rawGeo = JSON.parse(fs.readFileSync(path.join(ASSETS, 'geo', 'entity', `${baseName}.geo.json`), 'utf8'))['minecraft:geometry'][0];
  const rawAnim = JSON.parse(fs.readFileSync(path.join(ASSETS, 'animations', 'entity', 'warthog_carcass.animation.json'), 'utf8')).animations.carcass.bones;
  const srcPng = readPng(path.join(ASSETS, 'textures', 'entity', `${baseName}.png`));

  const W = rawGeo.description.texture_width;
  const srcH = rawGeo.description.texture_height;
  const H = variant === 'sow' ? 512 : variant === 'piglet' ? 256 : srcH;
  const rgb = new Uint8Array(W * H * 3);
  rgb.set(srcPng.rgb, 0);
  const bones = flipGameFaces(rawGeo.bones);
  const byName = {};
  bones.forEach(b => byName[b.name] = b);

  const cBox = measureCubesBox(byName.chest.cubes);
  const wBox = measureCubesBox(byName.waist.cubes);
  const hBox = measureCubesBox(byName.hips.cubes);
  const nBox = measureCubesBox(byName.neck.cubes);
  const hwC = (cBox.max[0] - cBox.min[0]) * 0.5;
  const hwW = (wBox.max[0] - wBox.min[0]) * 0.5;
  const hwH = (hBox.max[0] - hBox.min[0]) * 0.5;
  const ribT = r3(0.70 * sc);
  const sk = 0.46 * sc;

  // Keep curved tusks on Boar & Sow, gently weathered with savanna dust!
  if (variant !== 'piglet' && byName.tusks) weatherHornPixels(rgb, W, H, [byName.tusks]);
  // Clear all soft parts, bristle manes, tail, AND all 4 dragged-off legs!
  for (const bn of [
    'mane_back','mane_neck','ear_l','ear_r','brow_l','brow_r','lid_l','lid_r','pupil_l','pupil_r','tongue',
    'tail_1','tail_2','tail_3',
    'leg_fl_upper','leg_fl_fore','leg_fl_cannon','leg_fl_hoof',
    'leg_fr_upper','leg_fr_fore','leg_fr_cannon','leg_fr_hoof',
    'leg_hl_thigh','leg_hl_gaskin','leg_hl_cannon','leg_hl_hoof',
    'leg_hr_thigh','leg_hr_gaskin','leg_hr_cannon','leg_hr_hoof',
  ]) {
    if (byName[bn]) byName[bn].cubes = [];
  }
  buildWarthogSkull(byName.head, byName.jaw, variant, { enclosed: false, fresh: false });

  // Short sturdy cervical vertebrae
  const nCy = (nBox.min[1] + nBox.max[1]) * 0.5 + 0.5*sc;
  const nCubes = [];
  for (let z = nBox.min[2] + 0.5*sc; z <= nBox.max[2] - 0.5*sc; z += 1.35*sc) {
    nCubes.push(mkCube([-0.96*sc, nCy - 1.1*sc, z], [0.96*sc, nCy + 1.0*sc, z + 1.02*sc], 'bone'));
    nCubes.push(mkCube([-1.50*sc, nCy - 0.45*sc, z + 0.22*sc], [1.50*sc, nCy + 0.35*sc, z + 0.78*sc], 'bone'));
  }
  byName.neck.cubes = nCubes.filter(Boolean);

  // Thoracic spine + stocky barrel ribcage + dual scapulae
  const cCubes = [];
  const yCB = cBox.min[1], yCT = cBox.max[1];
  for (let z = cBox.min[2] + 0.8*sc; z <= cBox.max[2] - 0.5*sc; z += 1.45*sc) {
    cCubes.push(mkCube([-0.75*sc, yCT - 2.35*sc, z], [0.75*sc, yCT - 1.15*sc, z + 1.08*sc], 'bone'));
    const hf = 1.0 - Math.min(1.0, Math.abs(z - (cBox.min[2]+2.2*sc)) / (3.4*sc));
    const spH = (0.85 + hf * 1.15) * sc;
    cCubes.push(mkCube([-0.34*sc, yCT - 1.25*sc, z + 0.22*sc], [0.34*sc, yCT - 1.25*sc + spH, z + 0.84*sc], 'bone'));
  }
  cCubes.push(mkCube([-0.62*sc, yCB + 0.85*sc, cBox.min[2] + 1.2*sc], [0.62*sc, yCB + 1.55*sc, cBox.max[2] - 0.2*sc], 'bone'));
  const cRibZs = [0.22, 0.48, 0.74, 0.92].map(t => cBox.min[2] + (cBox.max[2] - cBox.min[2]) * t);
  cRibZs.forEach((rz, idx) => {
    addArchedRib(cCubes, rz, yCT - 1.55*sc, yCB + 0.95*sc, hwC*0.90, -1, ribT, 'bone');
    addArchedRib(cCubes, rz, yCT - 1.55*sc, yCB + 0.95*sc, hwC*0.90, +1, ribT, 'bone', { stubOnly: idx === 2 });
  });
  addScapula(cCubes, +1, hwC*0.88, yCT - 0.7*sc, yCB + 1.4*sc, cBox.min[2] + (cBox.max[2]-cBox.min[2])*0.45, 'bone', sk);
  addScapula(cCubes, -1, hwC*0.88, yCT - 0.7*sc, yCB + 1.4*sc, cBox.min[2] + (cBox.max[2]-cBox.min[2])*0.45, 'bone', sk);
  byName.chest.cubes = cCubes.filter(Boolean);

  // Waist lumbar spine + rear arched ribs
  const wCubes = [];
  const yWB = wBox.min[1], yWT = wBox.max[1];
  for (let z = wBox.min[2] + 0.4*sc; z <= wBox.max[2] - 0.5*sc; z += 1.50*sc) {
    wCubes.push(mkCube([-0.72*sc, yWT - 2.2*sc, z], [0.72*sc, yWT - 1.05*sc, z + 1.10*sc], 'bone'));
    wCubes.push(mkCube([-0.32*sc, yWT - 1.15*sc, z + 0.24*sc], [0.32*sc, yWT - 0.35*sc, z + 0.84*sc], 'bone'));
    wCubes.push(mkCube([-1.50*sc, yWT - 1.9*sc, z + 0.26*sc], [1.50*sc, yWT - 1.35*sc, z + 0.84*sc], 'bone'));
  }
  const wRibZs = [0.22, 0.56, 0.86].map(t => wBox.min[2] + (wBox.max[2] - wBox.min[2]) * t);
  wRibZs.forEach((rz, idx) => {
    addArchedRib(wCubes, rz, yWT - 1.45*sc, yWB + 1.15*sc, hwW*0.86, -1, ribT, 'bone');
    addArchedRib(wCubes, rz, yWT - 1.45*sc, yWB + 1.15*sc, hwW*0.86, +1, ribT, 'bone', { stubOnly: idx === 1 });
  });
  byName.waist.cubes = wCubes.filter(Boolean);

  // Hips sacrum + compact pelvis
  const hCubes = [];
  const yHB = hBox.min[1], yHT = hBox.max[1];
  for (let z = hBox.min[2] + 0.4*sc; z <= hBox.max[2] - 1.4*sc; z += 1.55*sc) {
    hCubes.push(mkCube([-0.68*sc, yHT - 2.05*sc, z], [0.68*sc, yHT - 0.95*sc, z + 1.12*sc], 'bone'));
    hCubes.push(mkCube([-0.30*sc, yHT - 1.05*sc, z + 0.24*sc], [0.30*sc, yHT - 0.38*sc, z + 0.82*sc], 'bone'));
  }
  addPelvis(hCubes, hwH*0.86, yHT - 0.4*sc, yHB + 1.4*sc, hBox.min[2] + 0.7*sc, hBox.max[2] - 1.1*sc, 'bone', sk);
  hCubes.push(mkCube([-0.40*sc, yHT - 2.4*sc, hBox.max[2] - 1.0*sc], [0.40*sc, yHT - 1.65*sc, hBox.max[2] + 0.4*sc], 'bone'));
  byName.hips.cubes = hCubes.filter(Boolean);

  // 2 snappable upper ribs + 1 scattered loose stocky warthog femur beside pelvis!
  const pieceMeta = [];
  const r1 = [], r2 = [];
  addArchedRib(r1, cRibZs[2], yCT - 1.55*sc, yCB + 0.95*sc, hwC*0.90, +1, ribT, 'bone', { tipOnly: true });
  addArchedRib(r2, wRibZs[1], yWT - 1.45*sc, yWB + 1.15*sc, hwW*0.86, +1, ribT, 'bone', { tipOnly: true });
  bones.push({ name: 'piece_rib_1', parent: 'chest', pivot: [...byName.chest.pivot], cubes: r1.filter(Boolean) });
  bones.push({ name: 'piece_rib_2', parent: 'waist', pivot: [...byName.waist.pivot], cubes: r2.filter(Boolean) });
  pieceMeta.push({ id: 'piece_rib_1', label: 'Bleached Chest Rib', parent: 'chest', layer: 'bone', requires: [], morsel: 'rib_bone', bones: ['piece_rib_1'], bit: 0 });
  pieceMeta.push({ id: 'piece_rib_2', label: 'Bleached Loin Rib',  parent: 'waist', layer: 'bone', requires: [], morsel: 'rib_bone', bones: ['piece_rib_2'], bit: 1 });

  const animCopy = JSON.parse(JSON.stringify(rawAnim));
  if (animCopy.root) animCopy.root.position = [0, 0, 0];
  bakePoseIntoBones(bones, animCopy, { jaw: [6, 0, 0], head: [2, 0, 4] });

  // Loose stocky weathered femur lying flat on the sand beside pelvis (added AFTER grounding -> strictly Y=0.000!)
  const fLen = 6.2 * sc, fW = 1.05 * sc, fK = 1.70 * sc;
  const fX = 7.4 * sc, fZ = 5.6 * sc;
  bones.push({
    name: 'piece_loose_femur', parent: 'root', pivot: [fX, 0, fZ], rotation: [0, 24, 0],
    cubes: [
      mkCube([fX - fK*0.5, 0.0, fZ - fLen*0.5 - 0.65*sc], [fX + fK*0.5, fK*0.82, fZ - fLen*0.5 + 0.75*sc], 'bone_joint'),
      mkCube([fX - fW*0.5, 0.24*sc, fZ - fLen*0.5 + 0.55*sc], [fX + fW*0.5, fW*0.95 + 0.24*sc, fZ + fLen*0.5 - 0.55*sc], 'bone'),
      mkCube([fX - fK*0.52, 0.0, fZ + fLen*0.5 - 0.75*sc], [fX + fK*0.52, fK*0.85, fZ + fLen*0.5 + 0.65*sc], 'bone_joint'),
    ],
  });
  pieceMeta.push({ id: 'piece_loose_femur', label: 'Scattered Warthog Femur', parent: 'root', layer: 'bone', requires: [], morsel: 'leg_bone', bones: ['piece_loose_femur'], bit: 2 });
  for (const pm of pieceMeta) pm.centerPx = measureBoneSubtreeCenter(bones, pm.bones);

  const startY = variant === 'boar' ? 168 : variant === 'sow' ? 258 : 130;
  const texels = variant === 'boar' ? 1.15 : variant === 'sow' ? 1.15 : 1.15;
  const packInfo = packAndPaintNewCubes(bones, rgb, W, H, startY, texels, variant === 'piglet');
  const bounds = measureBounds(bones);
  const coreBounds = measureBounds(bones, 'piece_');
  const clashes = checkFaceClashes(bones, true);
  for (const b of bones) for (const c of (b.cubes || [])) delete c._carcassMod;
  const totalCubes = bones.reduce((a, b) => a + (b.cubes ? b.cubes.length : 0), 0);

  return {
    name: `remains_${baseName}_bones`,
    species: 'warthog', variant, kind: 'bones',
    width: W, height: H,
    bones, rgb, totalCubes, bounds, coreBounds, clashes, packInfo,
    pieces: pieceMeta,
    visibleBounds: [rawGeo.description.visible_bounds_width, rawGeo.description.visible_bounds_height, rawGeo.description.visible_bounds_offset],
  };
}

function buildWarthogAll() {
  const models = [];
  for (const variant of ['boar', 'sow', 'piglet']) {
    const meaty = buildWarthogPeelable(variant);
    const bones = buildWarthogBones(variant);
    for (const r of [meaty, bones]) {
      const okY = Math.abs(r.bounds.min[1]) < 0.02 && r.coreBounds.min[1] >= -0.02 && r.coreBounds.min[1] <= 3.0;
      const okAtlas = r.packInfo.usedEndY <= r.height;
      console.log(
        `${r.name.padEnd(28)} cubes=${String(r.totalCubes).padStart(3)}  pieces=${String(r.pieces.length).padStart(2)}  ` +
        `minY=${r.bounds.min[1].toFixed(3)} coreMinY=${r.coreBounds.min[1].toFixed(3)}  ` +
        `clashes=${r.clashes.length}  packed=${r.packInfo.packedFaces} (endY=${r.packInfo.usedEndY}/${r.height})  ` +
        `${okY && okAtlas && r.clashes.length === 0 ? 'OK' : 'WARN'}`
      );
      if (r.clashes.length) console.log('  CLASHES:', r.clashes.slice(0, 6));
    }
    models.push(meaty, bones);
  }
  const morsels = buildSharedMorsels();
  const predators = [
    extractPredatorHead('lioness', ['neck', 'head', 'jaw', 'tongue', 'tongue_tip', 'ear_l', 'ear_r', 'eye_l', 'eye_r', 'lid_l', 'lid_r', 'pupil_l', 'pupil_r', 'carry'], 1.0),
    extractPredatorHead('spotted_hyena', ['neck', 'mane_neck', 'head', 'jaw', 'tongue', 'ear_l', 'ear_r', 'eye_l', 'eye_r', 'lid_l', 'lid_r', 'pupil_l', 'pupil_r', 'carry'], 1.0),
    extractPredatorHead('vulture', ['neck_1', 'neck_2', 'ruff', 'head', 'jaw', 'lid_left', 'lid_right'], 0.625),
  ];
  return { models, morsels, predators };
}

// ============================================================================
// GEMSBOK / ORYX BUILDERS: Bull (`gemsbok`), Cow (`gemsbok_female`), Calf (`gemsbok_baby`)
//   - Preserves 100% of hand-painted black-and-white mask, flank stripe, white stockings & horse tail!
//   - Uses exact `gemsbok_carcass.animation.json` (`carcass` & `carcass_calf`) poses from master!
//   - Orientation: `body.rotation = [0, 0, -86]` -> `+X` (left side, `fl_*` / `bl_*`) faces UP!
// ============================================================================
const GEMSBOK_CARCASS_POSE = {
  adult: {
    body:      { rotation: [0, 0, -86] },
    neck_base: { rotation: [18, 0, -4] },
    neck_mid:  { rotation: [10, 0, 0] },
    head:      { rotation: [-12, 8, 35] },
    lid_l:     { position: [0, -0.42, 0] },
    lid_r:     { position: [0, -0.42, 0] },
    fl_upper:  { rotation: [-18, 0, 8] },
    fl_lower:  { rotation: [28, 0, 0] },
    fr_upper:  { rotation: [12, 0, -8] },
    fr_lower:  { rotation: [18, 0, 0] },
    bl_thigh:  { rotation: [-22, 0, 10] },
    bl_shin:   { rotation: [-24, 0, 0] },
    br_thigh:  { rotation: [10, 0, -8] },
    br_shin:   { rotation: [-14, 0, 0] },
    tail_base: { rotation: [18, 0, 12] },
  },
  calf: {
    body:      { rotation: [0, 0, -86] },
    neck_base: { rotation: [18, 0, -10] },
    neck_mid:  { rotation: [10, 0, 0] },
    head:      { rotation: [-12, -8, 0] },
    lid_l:     { position: [0, -0.28, 0] },
    lid_r:     { position: [0, -0.28, 0] },
    fl_upper:  { rotation: [-18, 0, 8] },
    fl_lower:  { rotation: [28, 0, 0] },
    fr_upper:  { rotation: [12, 0, -8] },
    fr_lower:  { rotation: [18, 0, 0] },
    bl_thigh:  { rotation: [-22, 0, 10] },
    bl_shin:   { rotation: [-24, 0, 0] },
    br_thigh:  { rotation: [10, 0, -8] },
    br_shin:   { rotation: [-14, 0, 0] },
    tail_base: { rotation: [18, 0, 12] },
  },
};

function buildGemsbokSkull(headBone, jawBone, variant, opts = {}) {
  const sc = variant === 'baby' ? 0.68 : variant === 'female' ? 0.94 : 1.0;
  const enclosed = !!opts.enclosed;
  const boneMat = opts.fresh ? 'bone_fresh' : 'bone';
  const hp = headBone.pivot;
  const jp = jawBone.pivot;
  const wx = enclosed ? (variant === 'baby' ? 0.48 : 0.62) : 1.0;
  const wy = enclosed ? (variant === 'baby' ? 0.50 : 0.68) : 1.0;
  const wz = enclosed ? (variant === 'baby' ? 0.56 : 0.78) : 1.0;

  // Gemsbok head carriage slopes steeply downward (~43 deg along -Z -> -Y)!
  // We place all skull cubes in an unrotated local Oryx frame around `hp`, then pitch each cube cleanly around `hp` by [+42, 0, 0]!
  const cx = hp[0], cy = hp[1], cz = hp[2];
  const skullPitch = variant === 'baby' ? 37 : (enclosed ? 41 : 42);
  const hCubes = [];
  const addH = (dx0, dy0, dz0, dx1, dy1, dz1, mat, extraPitch = 0) => {
    const c = mkCube(
      [cx + dx0*sc*wx, cy + dy0*sc*wy, cz + dz0*sc*wz],
      [cx + dx1*sc*wx, cy + dy1*sc*wy, cz + dz1*sc*wz],
      mat, { pivot: [cx, cy, cz], rotation: [skullPitch + extraPitch, 0, 0] }
    );
    if (c) hCubes.push(c);
  };

  // 1. Regal elongated Oryx cranium + occiput + foramen magnum + heavy horn pedicle brow!
  addH(-1.62, -0.75, -1.65,  1.62,  1.85,  1.35, boneMat);
  addH(-1.25, -0.92,  1.15,  1.25,  1.35,  1.68, boneMat);
  addH(-0.60, -0.45,  1.56,  0.60,  0.48,  1.78, 'socket');
  addH(-1.78,  1.12, -2.42,  1.78,  2.28,  0.35, boneMat); // strong frontal brow plate
  // Prominent rapier-horn pedicle bases on Bull & Cow!
  if (variant !== 'baby') {
    for (const s of [1, -1]) {
      const xp = [Math.min(s*0.32, s*1.32), Math.max(s*0.32, s*1.32)];
      addH(xp[0], 1.98, -1.05, xp[1], 2.65, 0.25, 'bone_joint');
    }
  }
  // 2. Crisp elevated desert-antelope eye orbits + flared zygomatic arches
  for (const s of [1, -1]) {
    const xCav = [Math.min(s*1.12, s*1.98), Math.max(s*1.12, s*1.98)];
    addH(xCav[0],  0.14, -2.52, xCav[1],  1.22, -1.24, 'socket');
    const xRim = [Math.min(s*1.38, s*2.22), Math.max(s*1.38, s*2.22)];
    addH(xRim[0],  1.30, -2.68, xRim[1],  1.88, -1.08, boneMat);
    addH(xRim[0], -0.46, -2.58, xRim[1],  0.10, -0.72, boneMat);
    const xBar = [Math.min(s*1.72, s*2.18), Math.max(s*1.72, s*2.18)];
    addH(xBar[0], -0.02, -1.36, xBar[1],  1.42, -0.94, boneMat);
    addH(xBar[0],  0.02, -2.72, xBar[1],  1.36, -2.28, boneMat);
  }
  // 3. Long deep straight Oryx nasal bridge + dark nasal cavity + cheek teeth + premaxilla tip
  addH(-1.12,  0.36, -5.65,  1.12,  1.34, -2.32, boneMat);
  addH(-0.74, -0.05, -6.55,  0.74,  0.76, -4.95, boneMat);
  addH(-0.78, -0.95, -6.42,  0.78,  0.18, -2.95, 'socket'); // deep dark nasal aperture
  for (const s of [1, -1]) {
    const xm = [Math.min(s*0.78, s*1.46), Math.max(s*0.78, s*1.46)];
    addH(xm[0], -1.28, -5.25, xm[1],  0.12, -2.18, boneMat);
    const xp = [Math.min(s*0.54, s*1.04), Math.max(s*0.54, s*1.04)];
    addH(xp[0], -1.46, -6.62, xp[1], -0.58, -4.75, boneMat);
    const xt = [Math.min(s*0.84, s*1.26), Math.max(s*0.84, s*1.26)];
    addH(xt[0], -1.72, -4.85, xt[1], -1.16, -2.32, 'teeth');
  }
  addH(-0.92, -1.26, -6.78,  0.92, -0.72, -6.02, boneMat);
  addH(-0.88, -1.14, -4.45,  0.88, -0.68, -1.45, boneMat);
  headBone.cubes = hCubes;

  // 4. Long slender Oryx lower mandible (`jaw`) pitched along the same jaw axis!
  const jx = jp[0], jy = jp[1], jz = jp[2];
  const jawPitch = variant === 'baby' ? 30 : (enclosed ? 36 : 38);
  const jzSc = (enclosed && variant === 'baby') ? 0.44 : wz;
  const jCubes = [];
  const addJ = (dx0, dy0, dz0, dx1, dy1, dz1, mat) => {
    const c = mkCube(
      [jx + dx0*sc*wx, jy + dy0*sc*wy, jz + dz0*sc*jzSc],
      [jx + dx1*sc*wx, jy + dy1*sc*wy, jz + dz1*sc*jzSc],
      mat, { pivot: [jx, jy, jz], rotation: [jawPitch, 0, 0] }
    );
    if (c) jCubes.push(c);
  };
  const jY0 = enclosed ? -0.45 : -0.82, jY1 = enclosed ? 0.16 : 0.14;
  addJ(-0.82, jY0+0.14, -5.05,  0.82, jY1-0.12, -3.25, boneMat);
  addJ(-0.58, jY1-0.18, -5.18,  0.58, jY1+0.18, -4.42, 'teeth');
  for (const s of [1, -1]) {
    const xj = [Math.min(s*0.52, s*1.08), Math.max(s*0.52, s*1.08)];
    addJ(xj[0], jY0, -4.65, xj[1], jY1, 0.55, boneMat);
    const xr = [Math.min(s*0.66, s*0.94), Math.max(s*0.66, s*0.94)];
    addJ(xr[0], jY0+0.26, -0.45, xr[1], enclosed ? 0.72 : 1.75, 0.65, boneMat);
    const xtm = [Math.min(s*0.58, s*0.96), Math.max(s*0.58, s*0.96)];
    addJ(xtm[0], jY1-0.10, -3.55, xtm[1], jY1+0.22, -0.95, 'teeth');
  }
  jawBone.cubes = jCubes;
}

function normalizeGemsbokTurns(bones) {
  // Pre-2316b04df neon/studio gemsbok*.geo.json had X and Z cube/bone rotations negated vs GeckoLib/Bedrock convention (tools/neon_turns.py).
  // Detect cleanly via head cube 0 pitch (< 0 means unflipped neon/studio, > 0 means already-fixed master) so this is 100% idempotent!
  const head = bones.find(b => b.name === 'head');
  const c0 = head && head.cubes && head.cubes[0];
  if (c0 && c0.rotation && c0.rotation[0] < 0) {
    for (const b of bones) {
      if (b.rotation) b.rotation = [-b.rotation[0] + 0, b.rotation[1], -b.rotation[2] + 0];
      for (const c of (b.cubes || [])) {
        if (c.rotation) c.rotation = [-c.rotation[0] + 0, c.rotation[1], -c.rotation[2] + 0];
      }
    }
  }
  return bones;
}

function buildGemsbokPeelable(variant) {
  const baseName = variant === 'bull' ? 'gemsbok' : variant === 'female' ? 'gemsbok_female' : 'gemsbok_baby';
  const sc = variant === 'baby' ? 0.62 : variant === 'female' ? 0.94 : 1.0;
  const rawGeo = JSON.parse(fs.readFileSync(path.join(ASSETS, 'geo', 'entity', `${baseName}.geo.json`), 'utf8'))['minecraft:geometry'][0];
  const rawAnim = variant === 'baby' ? GEMSBOK_CARCASS_POSE.calf : GEMSBOK_CARCASS_POSE.adult;
  const srcPng = readPng(path.join(ASSETS, 'textures', 'entity', 'gemsbok', `${baseName}.png`));

  const W = rawGeo.description.texture_width;
  const H = rawGeo.description.texture_height;
  const rgb = new Uint8Array(srcPng.rgb);
  const bones = normalizeGemsbokTurns(flipGameFaces(rawGeo.bones));
  const byName = {};
  bones.forEach(b => byName[b.name] = b);

  const bBox = measureCubesBox(byName.body.cubes);
  const hw = (bBox.max[0] - bBox.min[0]) * 0.5;
  const yB = bBox.min[1], yT = bBox.max[1], zMin = bBox.min[2], zMax = bBox.max[2];
  const ribT = r3(0.74 * sc);
  const sk = 0.56 * sc;

  const pieceMeta = [];
  function addPiece(id, label, parentName, layer, requires, morsel, cubes, extraBones = null) {
    const parent = byName[parentName];
    const cleanCubes = (cubes || []).filter(Boolean);
    const bn = { name: id, parent: parentName, pivot: [...parent.pivot], cubes: cleanCubes };
    bones.push(bn);
    byName[id] = bn;
    pieceMeta.push({
      id, label, parent: parentName, layer, requires, morsel,
      bones: extraBones ? [id, ...extraBones] : [id],
      bit: pieceMeta.length,
    });
    return bn;
  }

  // Remember: Gemsbok lies with `+X` UP (sky side) and `-X` DOWN (ground side)!
  const cutX = r3(-1.10 * sc);
  const zShoulderEnd = zMin + (zMax - zMin) * 0.30; // front ~30%
  const zChestEnd    = zMin + (zMax - zMin) * 0.54; // mid-chest
  const zFlankEnd    = zMin + (zMax - zMin) * 0.75; // belly/flank
  const zBiteA       = zChestEnd + (zFlankEnd - zChestEnd) * 0.16;
  const zBiteB       = zChestEnd + (zFlankEnd - zChestEnd) * 0.84;

  // --------------------------------------------------------------------------
  // 1. SLICE HAND-PAINTED LIVING GEMSBOK BODY INTO 4 UPPER HIDE ZONES + LOWER CRADLE
  //    (Preserves 100% of iconic grey-taupe coat, crisp black flank stripe & white belly!)
  // --------------------------------------------------------------------------
  const bodyUnderHide = [], shoulderHide = [], chestHide = [], flankHide = [], haunchHide = [];
  byName.body.cubes.forEach((c, idx) => {
    const lo = cloneCubeSlice(c, 0, -999, cutX - 0.03, null, 'cavity');
    if (lo) bodyUnderHide.push(lo);
    const up = cloneCubeSlice(c, 0, cutX + 0.03, 999, 'hide_inner', null);
    if (!up) return;
    // Rotated front breastplate (idx 1) & shoulder withers hump (idx 2) -> shoulder; rotated rear rump/groin (idx 8, 9) -> haunch!
    if (idx === 1 || idx === 2) { shoulderHide.push(up); return; }
    if (idx === 8 || idx === 9) { haunchHide.push(up); return; }
    // Split unrotated body cubes cleanly across the 4 anatomical Z zones!
    const sPart = cloneCubeSlice(up, 2, -999, zShoulderEnd - 0.03, null, 'hide_inner');
    const cPart = cloneCubeSlice(up, 2, zShoulderEnd + 0.03, zChestEnd - 0.03, 'hide_inner', 'hide_inner');
    const hPart = cloneCubeSlice(up, 2, zFlankEnd + 0.03, 999, 'hide_inner', null);
    if (sPart) shoulderHide.push(sPart);
    if (cPart) chestHide.push(cPart);
    if (hPart) haunchHide.push(hPart);
    // Flank zone: carve crisp Stage-1 belly/flank bite window across the iconic black flank stripe (idx 3), keeping dorsal back ridge intact!
    if (idx === 3) {
      const fRim = cloneCubeSlice(up, 2, zChestEnd + 0.03, zBiteA, 'hide_inner', 'meat_edge');
      const rRim = cloneCubeSlice(up, 2, zBiteB, zFlankEnd - 0.03, 'meat_edge', 'hide_inner');
      const midBand = cloneCubeSlice(up, 2, zBiteA + 0.03, zBiteB - 0.03, 'meat_edge', 'meat_edge');
      const dorsalStrip = midBand ? cloneCubeSlice(midBand, 1, yT - 3.3*sc, 999, 'meat_edge', null) : null;
      if (fRim) flankHide.push(fRim);
      if (rRim) flankHide.push(rRim);
      if (dorsalStrip) flankHide.push(dorsalStrip);
    } else {
      const fPart = cloneCubeSlice(up, 2, zChestEnd + 0.03, zFlankEnd - 0.03, 'hide_inner', 'hide_inner');
      if (fPart) flankHide.push(fPart);
    }
  });

  const livingNeckBase = byName.neck_base.cubes;
  const livingNeckMid  = byName.neck_mid.cubes;

  // --------------------------------------------------------------------------
  // 2. PERMANENT DESERT ORYX SKELETON CORE (Spine + Tall Shoulder Spines + Double-Sided Ribcage + Scapulae + Pelvis)
  // --------------------------------------------------------------------------
  const bodyCore = [];
  for (let z = zMin + 2.0*sc; z <= zMax - 2.6*sc; z += 2.25*sc) {
    bodyCore.push(mkCube([-0.82*sc, yT - 3.2*sc, z], [0.82*sc, yT - 1.75*sc, z + 1.65*sc], 'bone'));
    const hf = 1.0 - Math.min(1.0, Math.abs(z - (zMin + 6.5*sc)) / (6.8*sc));
    const spH = (0.85 + hf * 1.35) * sc;
    bodyCore.push(mkCube([-0.38*sc, yT - 1.85*sc, z + 0.32*sc], [0.38*sc, yT - 1.85*sc + spH, z + 1.25*sc], 'bone'));
    if (z > zChestEnd && z < zFlankEnd) {
      bodyCore.push(mkCube([-1.65*sc, yT - 2.65*sc, z + 0.35*sc], [1.65*sc, yT - 2.05*sc, z + 1.22*sc], 'bone'));
    }
  }
  bodyCore.push(mkCube([-0.68*sc, yB + 0.95*sc, zMin + 2.6*sc], [0.68*sc, yB + 1.85*sc, zChestEnd + 0.65*sc], 'bone'));
  const ribZs = [0.22, 0.32, 0.42, 0.52, 0.62, 0.71].map(t => zMin + (zMax - zMin) * t);
  ribZs.forEach((rz, idx) => {
    const rW = idx >= 4 ? hw * 0.80 : hw * 0.86;
    const rBot = idx >= 4 ? yB + 1.6*sc : yB + 1.05*sc;
    addArchedRib(bodyCore, rz, yT - 2.2*sc, rBot, rW, -1, ribT, 'bone_fresh');
    addArchedRib(bodyCore, rz, yT - 2.2*sc, rBot, rW, +1, ribT, 'bone_fresh', { stubOnly: idx === 2 || idx === 4 });
  });
  addScapula(bodyCore, +1, hw*0.84, yT - 1.1*sc, yB + 1.9*sc, zMin + (zMax-zMin)*0.24, 'bone', sk);
  addScapula(bodyCore, -1, hw*0.84, yT - 1.1*sc, yB + 1.9*sc, zMin + (zMax-zMin)*0.24, 'bone', sk);
  addPelvis(bodyCore, hw*0.84, yT - 0.7*sc, yB + 2.1*sc, zFlankEnd + 0.55*sc, zMax - 1.45*sc, 'bone', sk);
  bodyCore.push(mkCube([-0.45*sc, yT - 3.05*sc, zMax - 1.32*sc], [0.45*sc, yT - 2.25*sc, zMax + 0.4*sc], 'bone'));
  byName.body.cubes = bodyCore.filter(Boolean);

  // Muscular desert antelope cervical spine inside `neck_base` & `neck_mid`
  const nbP = byName.neck_base.pivot, nmP = byName.neck_mid.pivot, hdP = byName.head.pivot;
  const nbCore = [], nmCore = [];
  for (let i = 0; i < 3; i++) {
    const t0 = i / 3, t1 = (i + 0.78) / 3;
    const seg = alignedBoneBox(
      [0, nbP[1] + (nmP[1]-nbP[1])*t0, nbP[2] + (nmP[2]-nbP[2])*t0],
      [0, nbP[1] + (nmP[1]-nbP[1])*t1, nbP[2] + (nmP[2]-nbP[2])*t1],
      1.38*sc, 1.50*sc, 'bone', 0.10
    );
    if (seg) nbCore.push(seg);
  }
  for (let i = 0; i < 3; i++) {
    const t0 = i / 3, t1 = (i + 0.78) / 3;
    const seg = alignedBoneBox(
      [0, nmP[1] + (hdP[1]-nmP[1])*t0, nmP[2] + (hdP[2]-nmP[2])*t0],
      [0, nmP[1] + (hdP[1]-nmP[1])*t1, nmP[2] + (hdP[2]-nmP[2])*t1],
      1.18*sc, 1.28*sc, 'bone', 0.10
    );
    if (seg) nmCore.push(seg);
  }
  byName.neck_base.cubes = nbCore;
  byName.neck_mid.cubes  = nmCore;

  // Head & Jaw: enclosed 3D Oryx skull + twin rapier horns remain on `head` & `jaw`, living masked head flesh moves to `piece_head_flesh`!
  const livingHeadCubes = byName.head.cubes;
  const livingJawCubes  = byName.jaw.cubes;
  buildGemsbokSkull(byName.head, byName.jaw, variant, { enclosed: true, fresh: true });
  const headFleshBone = { name: 'piece_head_flesh', parent: 'head', pivot: [...byName.head.pivot], cubes: livingHeadCubes };
  const jawFleshBone  = { name: 'piece_jaw_flesh',  parent: 'jaw',  pivot: [...byName.jaw.pivot],  cubes: livingJawCubes };
  bones.push(headFleshBone, jawFleshBone);
  byName.piece_head_flesh = headFleshBone;
  byName.piece_jaw_flesh  = jawFleshBone;
  for (const sn of ['ear_l','ear_r','lid_l','lid_r','pupil_l','pupil_r']) {
    if (byName[sn]) byName[sn].parent = 'piece_head_flesh';
  }
  if (byName.tongue) byName.tongue.parent = 'piece_jaw_flesh';

  // Upper sky-side (+X) leg humerus/femur core inside `fl_upper` & `bl_thigh`
  const flMeatCubes = byName.fl_upper.cubes.map(c => { const o = JSON.parse(JSON.stringify(c)); o._faceMat = { west: 'meat_fresh' }; return o; });
  const blMeatCubes = byName.bl_thigh.cubes.map(c => { const o = JSON.parse(JSON.stringify(c)); o._faceMat = { west: 'meat_fresh' }; return o; });
  const flBox = measureCubesBox(byName.fl_upper.cubes);
  const flCx = (flBox.min[0]+flBox.max[0])*0.5, flCz = (flBox.min[2]+flBox.max[2])*0.5;
  byName.fl_upper.cubes = [
    mkCube([flCx-0.70*sc, flBox.max[1]-1.2*sc, flCz-0.80*sc], [flCx+0.70*sc, flBox.max[1]-0.1*sc, flCz+0.80*sc], 'bone_joint'),
    mkCube([flCx-0.50*sc, flBox.min[1]+0.6*sc, flCz-0.56*sc], [flCx+0.50*sc, flBox.max[1]-0.9*sc, flCz+0.56*sc], 'bone_fresh'),
    mkCube([flCx-0.66*sc, flBox.min[1]+0.1*sc, flCz-0.72*sc], [flCx+0.66*sc, flBox.min[1]+0.9*sc, flCz+0.72*sc], 'bone_joint'),
  ];
  const blBox = measureCubesBox(byName.bl_thigh.cubes);
  const blCx = (blBox.min[0]+blBox.max[0])*0.5, blCz = (blBox.min[2]+blBox.max[2])*0.5;
  byName.bl_thigh.cubes = [
    mkCube([blCx-0.74*sc, blBox.max[1]-1.1*sc, blCz-0.85*sc], [blCx+0.74*sc, blBox.max[1]-0.1*sc, blCz+0.85*sc], 'bone_joint'),
    mkCube([blCx-0.54*sc, blBox.min[1]+0.5*sc, blCz-0.60*sc], [blCx+0.54*sc, blBox.max[1]-0.8*sc, blCz+0.60*sc], 'bone_fresh'),
    mkCube([blCx-0.70*sc, blBox.min[1]+0.1*sc, blCz-0.78*sc], [blCx+0.70*sc, blBox.min[1]+0.85*sc, blCz+0.78*sc], 'bone_joint'),
  ];

  // Wrap all 4 legs + sweeping black horse tail for whole-limb detachment!
  function wrapBoneAsPiece(wrapperId, targetBoneName) {
    const t = byName[targetBoneName];
    const p = byName[t.parent];
    const w = { name: wrapperId, parent: t.parent, pivot: [...p.pivot], cubes: [] };
    bones.push(w);
    byName[wrapperId] = w;
    t.parent = wrapperId;
    return w;
  }
  wrapBoneAsPiece('piece_leg_front_whole', 'fl_upper');
  wrapBoneAsPiece('piece_leg_hind_whole',  'bl_thigh');
  wrapBoneAsPiece('piece_leg_lower_front', 'fr_upper');
  wrapBoneAsPiece('piece_leg_lower_hind',  'br_thigh');
  wrapBoneAsPiece('piece_tail',            'tail_base');

  // --------------------------------------------------------------------------
  // 3. 23 INDIVIDUALLY PEELABLE `piece_*` BONES (Exact universal Wave 1 contract!)
  // --------------------------------------------------------------------------
  addPiece('piece_hide_flank',    'Striped Flank Hide', 'body', 'hide', [], 'fresh_steak', flankHide);
  addPiece('piece_hide_chest',    'Chest & Rib Hide',   'body', 'hide', [], 'fresh_steak', chestHide);
  addPiece('piece_hide_shoulder', 'Shoulder Hide',      'body', 'hide', [], 'fresh_steak', shoulderHide);
  addPiece('piece_hide_haunch',   'Rump & Haunch Hide', 'body', 'hide', [], 'fresh_steak', haunchHide);
  const neckMidHideBone = { name: 'piece_hide_neck_mid', parent: 'neck_mid', pivot: [...byName.neck_mid.pivot], cubes: livingNeckMid };
  bones.push(neckMidHideBone);
  byName.piece_hide_neck_mid = neckMidHideBone;
  addPiece('piece_hide_neck', 'Neck Hide', 'neck_base', 'hide', ['piece_hide_shoulder'], 'fresh_steak', livingNeckBase, ['piece_hide_neck_mid']);

  // [5..9] Prime Marbled Oryx Steaks (tucked cleanly inside `+X` sky side!)
  addPiece('piece_meat_flank', 'Belly & Loin Steak', 'body', 'meat', ['piece_hide_flank'], 'fresh_steak', [
    mkCube([hw*0.44, yB + 2.0*sc, zChestEnd + 0.35*sc], [hw*0.92, yT - 2.4*sc, zFlankEnd - 0.35*sc], 'meat_fresh'),
    mkCube([0.55*sc, yT - 3.1*sc, zChestEnd + 0.45*sc], [hw*0.70, yT - 1.5*sc, zFlankEnd - 0.45*sc], 'meat_fresh'),
  ]);
  const zChMid = zShoulderEnd + (zChestEnd - zShoulderEnd) * 0.50;
  addPiece('piece_meat_ribs_front', 'Front Rib Rack', 'body', 'meat', ['piece_hide_chest'], 'fresh_steak', [
    mkCube([hw*0.46, yB + 1.8*sc, zShoulderEnd + 0.2*sc], [hw*0.84, yT - 2.5*sc, zChMid - 0.1*sc], 'meat_fresh'),
    mkCube([0.55*sc, yT - 3.0*sc, zShoulderEnd + 0.25*sc],[hw*0.66, yT - 1.5*sc, zChMid - 0.15*sc], 'meat_fresh'),
  ]);
  addPiece('piece_meat_ribs_mid', 'Mid Rib Rack', 'body', 'meat', ['piece_hide_chest'], 'fresh_steak', [
    mkCube([hw*0.46, yB + 1.85*sc, zChMid + 0.1*sc], [hw*0.84, yT - 2.45*sc, zChestEnd - 0.2*sc], 'meat_fresh'),
    mkCube([0.55*sc, yT - 2.95*sc, zChMid + 0.15*sc],[hw*0.66, yT - 1.5*sc,  zChestEnd - 0.25*sc], 'meat_fresh'),
  ]);
  addPiece('piece_meat_shoulder', 'Shoulder Chuck Steak', 'body', 'meat', ['piece_hide_shoulder'], 'fresh_steak', [
    mkCube([hw*0.34, yB + 1.9*sc, zMin + 2.0*sc], [hw*0.80, yT - 2.2*sc, zShoulderEnd - 0.2*sc], 'meat_fresh'),
    mkCube([-0.3*sc, yT - 2.9*sc, zMin + 2.2*sc], [hw*0.62, yT - 1.5*sc, zShoulderEnd - 0.25*sc], 'meat_fresh'),
  ]);
  addPiece('piece_meat_haunch', 'Prime Oryx Haunch', 'body', 'meat', ['piece_hide_haunch'], 'fresh_steak', [
    mkCube([hw*0.32, yB + 2.0*sc, zFlankEnd + 0.45*sc], [hw*0.76, yT - 2.1*sc, zMax - 2.2*sc], 'meat_fresh'),
    mkCube([0.3*sc,  yT - 2.8*sc, zFlankEnd + 0.55*sc], [hw*0.62, yT - 1.65*sc, zMax - 2.4*sc], 'meat_fresh'),
  ]);

  // [10..11] Upper Leg Meat Sleeves
  addPiece('piece_meat_leg_front', 'Upper Foreleg Meat', 'fl_upper', 'meat', ['piece_hide_shoulder'], 'fresh_steak', flMeatCubes);
  addPiece('piece_meat_leg_hind',  'Hind Thigh Roast',   'bl_thigh', 'meat', ['piece_hide_haunch'],   'fresh_steak', blMeatCubes);

  // [12..13] Inner Scraps
  const nbMeat = alignedBoneBox([0.75*sc, nbP[1]+0.5*sc, nbP[2]-0.2*sc], [0.65*sc, nmP[1]-0.2*sc, nmP[2]+0.1*sc], 1.05*sc, 1.55*sc, 'meat_dried', 0.06);
  const nmMeat = alignedBoneBox([0.65*sc, nmP[1]+0.5*sc, nmP[2]-0.1*sc], [0.55*sc, hdP[1]-0.5*sc, hdP[2]+0.2*sc], 0.90*sc, 1.35*sc, 'meat_dried', 0.06);
  const neckMidScrapBone = { name: 'piece_meat_neck_mid', parent: 'neck_mid', pivot: [...byName.neck_mid.pivot], cubes: [nmMeat].filter(Boolean) };
  bones.push(neckMidScrapBone);
  byName.piece_meat_neck_mid = neckMidScrapBone;
  addPiece('piece_meat_neck', 'Neck Meat Strip', 'neck_base', 'scrap', ['piece_hide_neck'], 'dried_scrap', [nbMeat].filter(Boolean), ['piece_meat_neck_mid']);
  addPiece('piece_scrap_loin', 'Spine & Rib Scraps', 'body', 'scrap', ['piece_meat_flank', 'piece_meat_ribs_mid'], 'dried_scrap', [
    mkCube([-0.65*sc, yT - 2.25*sc, zChestEnd + 0.6*sc], [1.05*sc, yT - 1.15*sc, zFlankEnd - 0.6*sc], 'meat_dried'),
    mkCube([hw*0.44,  yB + 2.4*sc,  zChestEnd + 1.0*sc], [hw*0.78, yB + 4.2*sc,  zChestEnd + 3.0*sc], 'meat_dried'),
  ]);

  // [14] Head Flesh & Masked Face -> peels right off to reveal the Rapier-Horned Oryx Skull!
  pieceMeta.push({
    id: 'piece_head_flesh', label: 'Masked Head Flesh (Reveals Oryx Skull!)',
    parent: 'head', layer: 'scrap', requires: ['piece_hide_neck'], morsel: 'dried_scrap',
    bones: ['piece_head_flesh', 'piece_jaw_flesh'], bit: pieceMeta.length,
  });

  // [15] Sweeping Black Horse Tail
  pieceMeta.push({
    id: 'piece_tail', label: 'Black Horse Tail',
    parent: 'body', layer: 'scrap', requires: ['piece_hide_haunch'], morsel: 'dried_scrap',
    bones: ['piece_tail'], bit: pieceMeta.length,
  });

  // [16..19] All 4 Detachable Oryx Legs -> Torn Leg & Marrow Bone morsel!
  pieceMeta.push({ id: 'piece_leg_front_whole', label: 'Upper Front Leg (Detach!)',  parent: 'body', layer: 'limb', requires: ['piece_meat_leg_front'], morsel: 'leg_bone', bones: ['piece_leg_front_whole'], bit: pieceMeta.length });
  pieceMeta.push({ id: 'piece_leg_hind_whole',  label: 'Upper Hind Leg (Detach!)',   parent: 'body', layer: 'limb', requires: ['piece_meat_leg_hind'],  morsel: 'leg_bone', bones: ['piece_leg_hind_whole'],  bit: pieceMeta.length });
  pieceMeta.push({ id: 'piece_leg_lower_front', label: 'Lower Front Leg (Drag Off!)',parent: 'body', layer: 'limb', requires: ['piece_meat_shoulder'],  morsel: 'leg_bone', bones: ['piece_leg_lower_front'], bit: pieceMeta.length });
  pieceMeta.push({ id: 'piece_leg_lower_hind',  label: 'Lower Hind Leg (Drag Off!)', parent: 'body', layer: 'limb', requires: ['piece_meat_haunch'],    morsel: 'leg_bone', bones: ['piece_leg_lower_hind'],  bit: pieceMeta.length });

  // [20] Lower Pelt Cradle
  const underB = { name: 'piece_hide_under_body', parent: 'body', pivot: [...byName.body.pivot], cubes: bodyUnderHide };
  bones.push(underB);
  byName.piece_hide_under_body = underB;
  pieceMeta.push({
    id: 'piece_hide_under_body', label: 'Lower Pelt & Belly Floor',
    parent: 'body', layer: 'scrap', requires: ['piece_meat_flank', 'piece_meat_ribs_front', 'piece_meat_haunch'], morsel: 'dried_scrap',
    bones: ['piece_hide_under_body'], bit: pieceMeta.length,
  });

  // [21..22] 2 Hyena-Snappable Upper (+X) Oryx Ribs!
  const rib1Cubes = [];
  addArchedRib(rib1Cubes, ribZs[2], yT - 2.2*sc, yB + 1.05*sc, hw*0.86, +1, ribT, 'bone_fresh', { tipOnly: true });
  addPiece('piece_rib_1', 'Chest Rib Bone (Snap Off!)', 'body', 'bone', ['piece_meat_ribs_mid'], 'rib_bone', rib1Cubes);
  const rib2Cubes = [];
  addArchedRib(rib2Cubes, ribZs[4], yT - 2.2*sc, yB + 1.6*sc,  hw*0.80, +1, ribT, 'bone_fresh', { tipOnly: true });
  addPiece('piece_rib_2', 'Loin Rib Bone (Snap Off!)',  'body', 'bone', ['piece_meat_flank'],    'rib_bone', rib2Cubes);

  bakePoseIntoBones(bones, JSON.parse(JSON.stringify(rawAnim)), { ear_r: [12, 48, 22] });
  for (const pm of pieceMeta) pm.centerPx = measureBoneSubtreeCenter(bones, pm.bones);

  const startY = variant === 'bull' ? 372 : variant === 'female' ? 336 : 178;
  const texels = variant === 'baby' ? 1.0 : 1.15;
  const packInfo = packAndPaintNewCubes(bones, rgb, W, H, startY, texels, variant === 'baby');
  const bounds = measureBounds(bones);
  const coreBounds = measureBounds(bones, 'piece_');
  const clashes = checkFaceClashes(bones, true);
  for (const b of bones) for (const c of (b.cubes || [])) delete c._carcassMod;
  const totalCubes = bones.reduce((a, b) => a + (b.cubes ? b.cubes.length : 0), 0);

  return {
    name: `remains_${baseName}_meaty`,
    species: 'gemsbok', variant, kind: 'meaty',
    width: W, height: H,
    bones, rgb, totalCubes, bounds, coreBounds, clashes, packInfo,
    pieces: pieceMeta,
    visibleBounds: [rawGeo.description.visible_bounds_width, rawGeo.description.visible_bounds_height, rawGeo.description.visible_bounds_offset],
  };
}

function buildGemsbokBones(variant) {
  const baseName = variant === 'bull' ? 'gemsbok' : variant === 'female' ? 'gemsbok_female' : 'gemsbok_baby';
  const sc = variant === 'baby' ? 0.62 : variant === 'female' ? 0.94 : 1.0;
  const rawGeo = JSON.parse(fs.readFileSync(path.join(ASSETS, 'geo', 'entity', `${baseName}.geo.json`), 'utf8'))['minecraft:geometry'][0];
  const rawAnim = variant === 'baby' ? GEMSBOK_CARCASS_POSE.calf : GEMSBOK_CARCASS_POSE.adult;
  const srcPng = readPng(path.join(ASSETS, 'textures', 'entity', 'gemsbok', `${baseName}.png`));

  const W = rawGeo.description.texture_width;
  const H = rawGeo.description.texture_height;
  const rgb = new Uint8Array(srcPng.rgb);
  const bones = normalizeGemsbokTurns(flipGameFaces(rawGeo.bones));
  const byName = {};
  bones.forEach(b => byName[b.name] = b);

  const bBox = measureCubesBox(byName.body.cubes);
  const hw = (bBox.max[0] - bBox.min[0]) * 0.5;
  const yB = bBox.min[1], yT = bBox.max[1], zMin = bBox.min[2], zMax = bBox.max[2];
  const zChestEnd = zMin + (zMax - zMin) * 0.54;
  const zFlankEnd = zMin + (zMax - zMin) * 0.75;
  const ribT = r3(0.76 * sc);
  const sk = 0.58 * sc;

  // Gently weather the iconic twin rapier horns (or baby horn buds)!
  if (byName.horns) weatherHornPixels(rgb, W, H, [byName.horns]);
  for (const bn of [
    'ear_l','ear_r','lid_l','lid_r','pupil_l','pupil_r','tongue','tail_base','tail_mid','tail_tip',
    'fl_upper','fl_lower','fl_hoof','fr_upper','fr_lower','fr_hoof',
    'bl_thigh','bl_gaskin','bl_shin','bl_hoof','br_thigh','br_gaskin','br_shin','br_hoof',
  ]) {
    if (byName[bn]) byName[bn].cubes = [];
  }
  buildGemsbokSkull(byName.head, byName.jaw, variant, { enclosed: false, fresh: false });

  // Neck vertebrae
  const nbP = byName.neck_base.pivot, nmP = byName.neck_mid.pivot, hdP = byName.head.pivot;
  const nbC = [], nmC = [];
  for (let i = 0; i < 3; i++) {
    const t0 = i / 3, t1 = (i + 0.78) / 3;
    const seg = alignedBoneBox([0, nbP[1]+(nmP[1]-nbP[1])*t0, nbP[2]+(nmP[2]-nbP[2])*t0], [0, nbP[1]+(nmP[1]-nbP[1])*t1, nbP[2]+(nmP[2]-nbP[2])*t1], 1.44*sc, 1.56*sc, 'bone', 0.10);
    if (seg) nbC.push(seg);
  }
  for (let i = 0; i < 3; i++) {
    const t0 = i / 3, t1 = (i + 0.78) / 3;
    const seg = alignedBoneBox([0, nmP[1]+(hdP[1]-nmP[1])*t0, nmP[2]+(hdP[2]-nmP[2])*t0], [0, nmP[1]+(hdP[1]-nmP[1])*t1, nmP[2]+(hdP[2]-nmP[2])*t1], 1.24*sc, 1.34*sc, 'bone', 0.10);
    if (seg) nmC.push(seg);
  }
  byName.neck_base.cubes = nbC;
  byName.neck_mid.cubes  = nmC;

  // Desert Oryx spine + tall shoulder hump spines + double-sided arched ribcage + dual scapulae + pelvis
  const bCubes = [];
  for (let z = zMin + 2.0*sc; z <= zMax - 2.6*sc; z += 2.25*sc) {
    bCubes.push(mkCube([-0.82*sc, yT - 3.2*sc, z], [0.82*sc, yT - 1.75*sc, z + 1.65*sc], 'bone'));
    const hf = 1.0 - Math.min(1.0, Math.abs(z - (zMin + 6.5*sc)) / (6.8*sc));
    const spH = (0.95 + hf * 1.65) * sc;
    bCubes.push(mkCube([-0.38*sc, yT - 1.85*sc, z + 0.32*sc], [0.38*sc, yT - 1.85*sc + spH, z + 1.25*sc], 'bone'));
    if (z > zChestEnd && z < zFlankEnd) {
      bCubes.push(mkCube([-1.72*sc, yT - 2.65*sc, z + 0.35*sc], [1.72*sc, yT - 2.05*sc, z + 1.22*sc], 'bone'));
    }
  }
  bCubes.push(mkCube([-0.68*sc, yB + 0.95*sc, zMin + 2.6*sc], [0.68*sc, yB + 1.85*sc, zChestEnd + 0.65*sc], 'bone'));
  const ribZs = [0.22, 0.32, 0.42, 0.52, 0.62, 0.71].map(t => zMin + (zMax - zMin) * t);
  ribZs.forEach((rz, idx) => {
    const rW = idx >= 4 ? hw * 0.86 : hw * 0.92;
    const rBot = idx >= 4 ? yB + 1.6*sc : yB + 1.05*sc;
    addArchedRib(bCubes, rz, yT - 2.2*sc, rBot, rW, -1, ribT, 'bone');
    addArchedRib(bCubes, rz, yT - 2.2*sc, rBot, rW, +1, ribT, 'bone', { stubOnly: idx === 2 || idx === 4 });
  });
  addScapula(bCubes, +1, hw*0.90, yT - 1.0*sc, yB + 1.8*sc, zMin + (zMax-zMin)*0.24, 'bone', sk);
  addScapula(bCubes, -1, hw*0.90, yT - 1.0*sc, yB + 1.8*sc, zMin + (zMax-zMin)*0.24, 'bone', sk);
  addPelvis(bCubes, hw*0.88, yT - 0.6*sc, yB + 2.0*sc, zFlankEnd + 0.55*sc, zMax - 1.45*sc, 'bone', sk);
  bCubes.push(mkCube([-0.45*sc, yT - 3.05*sc, zMax - 1.32*sc], [0.45*sc, yT - 2.25*sc, zMax + 0.6*sc], 'bone'));
  byName.body.cubes = bCubes.filter(Boolean);

  // 2 snappable upper ribs + 1 scattered loose weathered Oryx femur beside pelvis!
  const pieceMeta = [];
  const r1 = [], r2 = [];
  addArchedRib(r1, ribZs[2], yT - 2.2*sc, yB + 1.05*sc, hw*0.92, +1, ribT, 'bone', { tipOnly: true });
  addArchedRib(r2, ribZs[4], yT - 2.2*sc, yB + 1.6*sc,  hw*0.86, +1, ribT, 'bone', { tipOnly: true });
  bones.push({ name: 'piece_rib_1', parent: 'body', pivot: [...byName.body.pivot], cubes: r1.filter(Boolean) });
  bones.push({ name: 'piece_rib_2', parent: 'body', pivot: [...byName.body.pivot], cubes: r2.filter(Boolean) });
  pieceMeta.push({ id: 'piece_rib_1', label: 'Bleached Chest Rib', parent: 'body', layer: 'bone', requires: [], morsel: 'rib_bone', bones: ['piece_rib_1'], bit: 0 });
  pieceMeta.push({ id: 'piece_rib_2', label: 'Bleached Loin Rib',  parent: 'body', layer: 'bone', requires: [], morsel: 'rib_bone', bones: ['piece_rib_2'], bit: 1 });

  bakePoseIntoBones(bones, JSON.parse(JSON.stringify(rawAnim)), { jaw: [6, 0, 0] });

  // Scattered weathered Oryx femur resting flat on desert hardpan beside pelvis (added AFTER grounding -> strictly Y=0.000!)
  const fLen = 9.4 * sc, fW = 1.25 * sc, fK = 2.05 * sc;
  const fX = 10.6 * sc, fZ = 8.4 * sc;
  bones.push({
    name: 'piece_loose_femur', parent: 'root', pivot: [fX, 0, fZ], rotation: [0, 26, 0],
    cubes: [
      mkCube([fX - fK*0.5, 0.0, fZ - fLen*0.5 - 0.85*sc], [fX + fK*0.5, fK*0.82, fZ - fLen*0.5 + 0.95*sc], 'bone_joint'),
      mkCube([fX - fW*0.5, 0.28*sc, fZ - fLen*0.5 + 0.70*sc], [fX + fW*0.5, fW*0.95 + 0.28*sc, fZ + fLen*0.5 - 0.70*sc], 'bone'),
      mkCube([fX - fK*0.52, 0.0, fZ + fLen*0.5 - 0.95*sc], [fX + fK*0.52, fK*0.85, fZ + fLen*0.5 + 0.85*sc], 'bone_joint'),
    ],
  });
  pieceMeta.push({ id: 'piece_loose_femur', label: 'Scattered Oryx Femur', parent: 'root', layer: 'bone', requires: [], morsel: 'leg_bone', bones: ['piece_loose_femur'], bit: 2 });
  for (const pm of pieceMeta) pm.centerPx = measureBoneSubtreeCenter(bones, pm.bones);

  const startY = variant === 'bull' ? 372 : variant === 'female' ? 336 : 178;
  const texels = variant === 'baby' ? 1.15 : 1.30;
  const packInfo = packAndPaintNewCubes(bones, rgb, W, H, startY, texels, variant === 'baby');
  const bounds = measureBounds(bones);
  const coreBounds = measureBounds(bones, 'piece_');
  const clashes = checkFaceClashes(bones, true);
  for (const b of bones) for (const c of (b.cubes || [])) delete c._carcassMod;
  const totalCubes = bones.reduce((a, b) => a + (b.cubes ? b.cubes.length : 0), 0);

  return {
    name: `remains_${baseName}_bones`,
    species: 'gemsbok', variant, kind: 'bones',
    width: W, height: H,
    bones, rgb, totalCubes, bounds, coreBounds, clashes, packInfo,
    pieces: pieceMeta,
    visibleBounds: [rawGeo.description.visible_bounds_width, rawGeo.description.visible_bounds_height, rawGeo.description.visible_bounds_offset],
  };
}

function buildGemsbokAll() {
  const models = [];
  for (const variant of ['bull', 'female', 'baby']) {
    const meaty = buildGemsbokPeelable(variant);
    const bones = buildGemsbokBones(variant);
    for (const r of [meaty, bones]) {
      const okY = Math.abs(r.bounds.min[1]) < 0.02 && r.coreBounds.min[1] >= -0.02 && r.coreBounds.min[1] <= 3.0;
      const okAtlas = r.packInfo.usedEndY <= r.height;
      console.log(
        `${r.name.padEnd(28)} cubes=${String(r.totalCubes).padStart(3)}  pieces=${String(r.pieces.length).padStart(2)}  ` +
        `minY=${r.bounds.min[1].toFixed(3)} coreMinY=${r.coreBounds.min[1].toFixed(3)}  ` +
        `clashes=${r.clashes.length}  packed=${r.packInfo.packedFaces} (endY=${r.packInfo.usedEndY}/${r.height})  ` +
        `${okY && okAtlas && r.clashes.length === 0 ? 'OK' : 'WARN'}`
      );
      if (r.clashes.length) console.log('  CLASHES:', r.clashes.slice(0, 6));
    }
    models.push(meaty, bones);
  }
  const morsels = buildSharedMorsels();
  const predators = [
    extractPredatorHead('lioness', ['neck', 'head', 'jaw', 'tongue', 'tongue_tip', 'ear_l', 'ear_r', 'eye_l', 'eye_r', 'lid_l', 'lid_r', 'pupil_l', 'pupil_r', 'carry'], 1.0),
    extractPredatorHead('spotted_hyena', ['neck', 'mane_neck', 'head', 'jaw', 'tongue', 'ear_l', 'ear_r', 'eye_l', 'eye_r', 'lid_l', 'lid_r', 'pupil_l', 'pupil_r', 'carry'], 1.0),
    extractPredatorHead('vulture', ['neck_1', 'neck_2', 'ruff', 'head', 'jaw', 'lid_left', 'lid_right'], 0.625),
  ];
  return { models, morsels, predators };
}

// ============================================================================
// CLI Runner
// ============================================================================
function buildBuffaloAll() {
  const models = [];
  for (const variant of ['adult', 'calf']) {
    const meaty = buildBuffaloPeelable(variant);
    const bones = buildBuffaloBones(variant);
    for (const r of [meaty, bones]) {
      const okY = Math.abs(r.bounds.min[1]) < 0.02 && r.coreBounds.min[1] >= -0.02 && r.coreBounds.min[1] <= 3.0;
      console.log(
        `${r.name.padEnd(26)} cubes=${String(r.totalCubes).padStart(3)}  pieces=${String(r.pieces.length).padStart(2)}  ` +
        `minY=${r.bounds.min[1].toFixed(3)} coreMinY=${r.coreBounds.min[1].toFixed(3)}  ` +
        `clashes=${r.clashes.length}  packed=${r.packInfo.packedFaces} (endY=${r.packInfo.usedEndY}/${r.height})  ` +
        `${okY && r.clashes.length === 0 ? 'OK' : 'WARN'}`
      );
      if (!okY) {
        const wm = computeBoneMatrices(r.bones);
        const byMin = r.bones.filter(b => b.cubes && b.cubes.length).map(b => {
          const bnd = measureBounds(r.bones, new Set(r.bones.map(x => x.name).filter(n => n !== b.name && n !== 'root' && n !== 'body')));
          return { name: b.name, minY: r3(measureBounds(r.bones.filter(x => { let cur = b; while (cur) { if (cur.name === x.name) return true; cur = r.bones.find(p => p.name === cur.parent); } return false; })).min[1]) };
        }).sort((a, b) => a.minY - b.minY).slice(0, 5);
        console.log('  LOWEST BONES:', byMin);
      }
      if (r.clashes.length) console.log('  CLASHES:', r.clashes.slice(0, 6));
    }
    models.push(meaty, bones);
  }
  const morsels = buildSharedMorsels();
  const predators = [
    extractPredatorHead('lioness', ['neck', 'head', 'jaw', 'tongue', 'tongue_tip', 'ear_l', 'ear_r', 'eye_l', 'eye_r', 'lid_l', 'lid_r', 'pupil_l', 'pupil_r', 'carry'], 1.0),
    extractPredatorHead('spotted_hyena', ['neck', 'mane_neck', 'head', 'jaw', 'tongue', 'ear_l', 'ear_r', 'eye_l', 'eye_r', 'lid_l', 'lid_r', 'pupil_l', 'pupil_r', 'carry'], 1.0),
    extractPredatorHead('vulture', ['neck_1', 'neck_2', 'ruff', 'head', 'jaw', 'lid_left', 'lid_right'], 0.625),
  ];
  return { models, morsels, predators };
}

function writeGameAssets(data) {
  for (const r of data.models) {
    const geoJson = {
      format_version: '1.12.0',
      'minecraft:geometry': [{
        description: {
          identifier: `geometry.${r.name}`,
          texture_width: r.width, texture_height: r.height,
          visible_bounds_width: r.visibleBounds[0], visible_bounds_height: r.visibleBounds[1], visible_bounds_offset: r.visibleBounds[2],
        },
        bones: flipGameFaces(r.bones),
      }],
    };
    fs.writeFileSync(path.join(ASSETS, 'geo', 'entity', `${r.name}.geo.json`), JSON.stringify(geoJson, null, 1));
    fs.writeFileSync(path.join(ASSETS, 'textures', 'entity', `${r.name}.png`), writePngBuffer(r.width, r.height, r.rgb));
    if (r.rgbGolden && r.goldenTextureName) {
      fs.writeFileSync(path.join(ASSETS, 'textures', 'entity', `${r.goldenTextureName}.png`), writePngBuffer(r.width, r.height, r.rgbGolden));
      console.log(`Exported coat texture ${r.goldenTextureName}.png`);
    }
    // Write carcass piece-map JSON for Java `RemainsEntity.biteAt()`
    const mapDir = path.join(ASSETS, 'carcasses');
    fs.mkdirSync(mapDir, { recursive: true });
    fs.writeFileSync(path.join(mapDir, `${r.name}.json`), JSON.stringify({
      model: r.name,
      pieces: r.pieces,
    }, null, 1));
    console.log(`Exported ${r.name}.geo.json + .png + carcasses/${r.name}.json`);
  }
  for (const m of data.morsels) {
    const geoJson = {
      format_version: '1.12.0',
      'minecraft:geometry': [{
        description: {
          identifier: `geometry.${m.name}`,
          texture_width: m.width, texture_height: m.height,
          visible_bounds_width: 1.0, visible_bounds_height: 1.0, visible_bounds_offset: [0, 0, 0],
        },
        bones: flipGameFaces(m.bones),
      }],
    };
    fs.writeFileSync(path.join(ASSETS, 'geo', 'entity', `${m.name}.geo.json`), JSON.stringify(geoJson, null, 1));
    fs.writeFileSync(path.join(ASSETS, 'textures', 'entity', `${m.name}.png`), writePngBuffer(m.width, m.height, m.rgb));
    console.log(`Exported shared morsel ${m.name}.geo.json + .png`);
  }
}

const cmd = process.argv[2] || 'preview';
const target = process.argv[3] || 'buffalo';
if (target === 'buffalo') {
  const data = buildBuffaloAll();
  if (cmd === 'preview') {
    const outDir = path.join(ROOT, 'references', 'workshop', 'carcasses');
    fs.mkdirSync(outDir, { recursive: true });
    const bundle = {
      species: 'Cape Buffalo',
      generated: new Date().toISOString(),
      models: data.models.map(r => ({
        name: r.name, variant: r.variant, kind: r.kind, scale: r.variant === 'calf' ? 0.45 : 1.0,
        w: r.width, h: r.height, cubes: r.totalCubes, minY: r3(r.bounds.min[1]), maxY: r3(r.bounds.max[1]), clashes: r.clashes.length,
        pieces: r.pieces, bones: r.bones,
        texture: 'data:image/png;base64,' + writePngBuffer(r.width, r.height, r.rgb).toString('base64'),
      })),
      morsels: data.morsels.map(m => ({
        id: m.id, name: m.name, label: m.label, w: m.width, h: m.height, cubes: m.totalCubes, clashes: m.clashes.length,
        bones: m.bones, texture: 'data:image/png;base64,' + writePngBuffer(m.width, m.height, m.rgb).toString('base64'),
      })),
      predators: data.predators.map(p => ({
        name: p.name, scale: p.scale, w: p.width, h: p.height, headPivot: p.headPivot, biteSocket: p.biteSocket,
        bones: p.bones, texture: 'data:image/png;base64,' + writePngBuffer(p.width, p.height, p.rgb).toString('base64'),
      })),
    };
    const outPath = path.join(outDir, 'buffalo_peelable_preview.json');
    fs.writeFileSync(outPath, JSON.stringify(bundle));
    console.log(`Wrote peelable preview bundle: ${outPath} (${(fs.statSync(outPath).size / 1024).toFixed(1)} KB)`);
  } else if (cmd === 'game') {
    writeGameAssets(data);
  }
} else if (target === 'gemsbok') {
  const data = buildGemsbokAll();
  if (cmd === 'preview') {
    const outDir = path.join(ROOT, 'references', 'workshop', 'carcasses');
    fs.mkdirSync(outDir, { recursive: true });
    const bundle = {
      species: 'Gemsbok',
      generated: new Date().toISOString(),
      models: data.models.map(r => ({
        name: r.name, variant: r.variant, coat: 'default', kind: r.kind, scale: 1.0,
        w: r.width, h: r.height, cubes: r.totalCubes, minY: r3(r.bounds.min[1]), maxY: r3(r.bounds.max[1]), clashes: r.clashes.length,
        pieces: r.pieces, bones: r.bones,
        texture: 'data:image/png;base64,' + writePngBuffer(r.width, r.height, r.rgb).toString('base64'),
      })),
      morsels: data.morsels.map(m => ({
        id: m.id, name: m.name, label: m.label, w: m.width, h: m.height, cubes: m.totalCubes, clashes: m.clashes.length,
        bones: m.bones, texture: 'data:image/png;base64,' + writePngBuffer(m.width, m.height, m.rgb).toString('base64'),
      })),
      predators: data.predators.map(p => ({
        name: p.name, scale: p.scale, w: p.width, h: p.height, headPivot: p.headPivot, biteSocket: p.biteSocket,
        bones: p.bones, texture: 'data:image/png;base64,' + writePngBuffer(p.width, p.height, p.rgb).toString('base64'),
      })),
    };
    const outPath = path.join(outDir, 'gemsbok_peelable_preview.json');
    fs.writeFileSync(outPath, JSON.stringify(bundle));
    console.log(`Wrote peelable preview bundle: ${outPath} (${(fs.statSync(outPath).size / 1024).toFixed(1)} KB)`);
  } else if (cmd === 'game') {
    writeGameAssets(data);
  }
} else if (target === 'warthog') {
  const data = buildWarthogAll();
  if (cmd === 'preview') {
    const outDir = path.join(ROOT, 'references', 'workshop', 'carcasses');
    fs.mkdirSync(outDir, { recursive: true });
    const bundle = {
      species: 'Warthog',
      generated: new Date().toISOString(),
      models: data.models.map(r => ({
        name: r.name, variant: r.variant, coat: 'default', kind: r.kind, scale: 1.0,
        w: r.width, h: r.height, cubes: r.totalCubes, minY: r3(r.bounds.min[1]), maxY: r3(r.bounds.max[1]), clashes: r.clashes.length,
        pieces: r.pieces, bones: r.bones,
        texture: 'data:image/png;base64,' + writePngBuffer(r.width, r.height, r.rgb).toString('base64'),
      })),
      morsels: data.morsels.map(m => ({
        id: m.id, name: m.name, label: m.label, w: m.width, h: m.height, cubes: m.totalCubes, clashes: m.clashes.length,
        bones: m.bones, texture: 'data:image/png;base64,' + writePngBuffer(m.width, m.height, m.rgb).toString('base64'),
      })),
      predators: data.predators.map(p => ({
        name: p.name, scale: p.scale, w: p.width, h: p.height, headPivot: p.headPivot, biteSocket: p.biteSocket,
        bones: p.bones, texture: 'data:image/png;base64,' + writePngBuffer(p.width, p.height, p.rgb).toString('base64'),
      })),
    };
    const outPath = path.join(outDir, 'warthog_peelable_preview.json');
    fs.writeFileSync(outPath, JSON.stringify(bundle));
    console.log(`Wrote peelable preview bundle: ${outPath} (${(fs.statSync(outPath).size / 1024).toFixed(1)} KB)`);
  } else if (cmd === 'game') {
    writeGameAssets(data);
  }
} else if (target === 'impala') {
  const data = buildImpalaAll();
  if (cmd === 'preview') {
    const outDir = path.join(ROOT, 'references', 'workshop', 'carcasses');
    fs.mkdirSync(outDir, { recursive: true });
    // Expand meaty models to include BOTH Cinnamon & Golden coats in preview bundle!
    const previewModels = [];
    for (const r of data.models) {
      previewModels.push({
        name: r.name, variant: r.variant, coat: 'cinnamon', kind: r.kind, scale: 1.0,
        w: r.width, h: r.height, cubes: r.totalCubes, minY: r3(r.bounds.min[1]), maxY: r3(r.bounds.max[1]), clashes: r.clashes.length,
        pieces: r.pieces, bones: r.bones,
        texture: 'data:image/png;base64,' + writePngBuffer(r.width, r.height, r.rgb).toString('base64'),
      });
      if (r.rgbGolden) {
        previewModels.push({
          name: r.goldenTextureName, variant: r.variant, coat: 'golden', kind: r.kind, scale: 1.0,
          w: r.width, h: r.height, cubes: r.totalCubes, minY: r3(r.bounds.min[1]), maxY: r3(r.bounds.max[1]), clashes: r.clashes.length,
          pieces: r.pieces, bones: r.bones,
          texture: 'data:image/png;base64,' + writePngBuffer(r.width, r.height, r.rgbGolden).toString('base64'),
        });
      }
    }
    const bundle = {
      species: 'Impala',
      generated: new Date().toISOString(),
      models: previewModels,
      morsels: data.morsels.map(m => ({
        id: m.id, name: m.name, label: m.label, w: m.width, h: m.height, cubes: m.totalCubes, clashes: m.clashes.length,
        bones: m.bones, texture: 'data:image/png;base64,' + writePngBuffer(m.width, m.height, m.rgb).toString('base64'),
      })),
      predators: data.predators.map(p => ({
        name: p.name, scale: p.scale, w: p.width, h: p.height, headPivot: p.headPivot, biteSocket: p.biteSocket,
        bones: p.bones, texture: 'data:image/png;base64,' + writePngBuffer(p.width, p.height, p.rgb).toString('base64'),
      })),
    };
    const outPath = path.join(outDir, 'impala_peelable_preview.json');
    fs.writeFileSync(outPath, JSON.stringify(bundle));
    console.log(`Wrote peelable preview bundle: ${outPath} (${(fs.statSync(outPath).size / 1024).toFixed(1)} KB)`);
  } else if (cmd === 'game') {
    writeGameAssets(data);
  }
}
