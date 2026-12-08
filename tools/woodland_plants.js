#!/usr/bin/env node
/**
 * Woodland Bushes & Pans Plants Pack — Unified 6-Plant Minecraft 1.21.1 Generator,
 * Pixel-Art Painter, Item Icon Painter & Full Asset Verifier.
 *
 * Exports 100% Minecraft 1.21.1 NeoForge `neoforge:composite` (`cutout_mipped`) block models,
 * power-of-16 RGBA PNG sheets, 16x16 berry/fruit & seed item icons + item models,
 * blockstates, guard blocks, and spatial ecosystem data (`outlines`, `guards`, `climbs`,
 * `hides`, `flower_perches`, `fruit_perches`, `pad_perches`, `fallen`) for all 6 species:
 *
 *   1. woodland_bush   — Dense Woodland Bush (Lush Green, everyday cover + creamy bee blossoms)
 *   2. natal_plum      — Natal Plum (Deep Forest, white bee stars + ruby-crimson plums)
 *   3. kei_apple       — Golden Kei Apple (Savanna Olive, blossoms + golden fruit + fallen fruit)
 *   4. popcorn_cassia  — Popcorn Cassia (Meadow Green dense bee bush + 3D yellow & jet-black candles)
 *   5. blue_nile_lotus — Blue Nile Lotus (Pan/oxbow V-notched pad + elevated 3D sky-blue & gold star)
 *   6. horned_melon    — African Horned Melon / Kiwano (Low trailing vine + chunky 3D spiky melons)
 *
 * Usage:
 *   node tools/woodland_plants.js verify   # audit geometry + legality without writing files
 *   node tools/woodland_plants.js game     # export all Minecraft assets + run full on-disk verification
 */

"use strict";

const fs = require("fs");
const path = require("path");
const zlib = require("zlib");

const ROOT = path.resolve(__dirname, "..");
const ASSETS = path.join(ROOT, "savanna/src/main/resources/assets/antcolonies");
const DATA = path.join(ROOT, "savanna/src/main/resources/data/antcolonies");

const LIMIT = 24.0;
const TOP = 32.0;
const ANGLES = [-45.0, -22.5, 22.5, 45.0];
const FACES = ["down", "up", "north", "south", "west", "east"];
const CORNERS = {
  down:  [[0,0,1],[0,0,0],[1,0,0],[1,0,1]], up:    [[0,1,0],[0,1,1],[1,1,1],[1,1,0]],
  north: [[1,1,0],[1,0,0],[0,0,0],[0,1,0]], south: [[0,1,1],[0,0,1],[1,0,1],[1,1,1]],
  west:  [[0,1,0],[0,0,0],[0,0,1],[0,1,1]], east:  [[1,1,1],[1,0,1],[1,0,0],[1,1,0]],
};
const NORMALS = { down:[0,-1,0], up:[0,1,0], north:[0,0,-1], south:[0,0,1], west:[-1,0,0], east:[1,0,0] };
const DIRS = [[1,0,0],[-1,0,0],[0,1,0],[0,-1,0],[0,0,1],[0,0,-1]];
const SIDES = [[1,0,0],[0,0,1],[-1,0,0],[0,0,-1]];

function makeRng(seed) {
  let s = seed >>> 0;
  return () => {
    s = (s + 0x6d2b79f5) >>> 0;
    let t = Math.imul(s ^ (s >>> 15), 1 | s);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const clamp = (v, a, b) => (v < a ? a : v > b ? b : v);
const hexRgb = (h) => [parseInt(h.slice(1,3),16), parseInt(h.slice(3,5),16), parseInt(h.slice(5,7),16)];
const mixRgb = (a, b, t) => { const k = clamp(t,0,1); return [Math.round(a[0]+(b[0]-a[0])*k), Math.round(a[1]+(b[1]-a[1])*k), Math.round(a[2]+(b[2]-a[2])*k)]; };
const add = (a, b) => [a[0]+b[0], a[1]+b[1], a[2]+b[2]];
const sub = (a, b) => [a[0]-b[0], a[1]-b[1], a[2]-b[2]];
const mul = (a, k) => [a[0]*k, a[1]*k, a[2]*k];
const dot = (a, b) => a[0]*b[0] + a[1]*b[1] + a[2]*b[2];
const dist3 = (a, b) => Math.hypot(a[0]-b[0], a[1]-b[1], a[2]-b[2]);
const heading = (deg) => { const r = deg * Math.PI / 180; return [Math.cos(r), 0, Math.sin(r)]; };
const r4 = (v) => Math.round(v * 10000) / 10000;
const r3 = (v) => Math.round(v * 1000) / 1000;

function turn(v, axis, deg) {
  const r = deg * Math.PI / 180, c = Math.cos(r), s = Math.sin(r), [x, y, z] = v;
  if (axis === "x") return [x, y*c - z*s, y*s + z*c];
  if (axis === "y") return [x*c + z*s, y, -x*s + z*c];
  return [x*c - y*s, x*s + y*c, z];
}
const turned = (p, rot) => rot ? add(turn(sub(p, rot.origin), rot.axis, rot.angle), rot.origin) : p;
const inPart = (p, py) => py ? turn(p, "y", py) : p;

function aimStick(d) {
  let best = null;
  for (const a of DIRS) {
    const cands = [null];
    for (const ax of ["x", "y", "z"]) {
      const av = ax === "x" ? [1,0,0] : ax === "y" ? [0,1,0] : [0,0,1];
      if (Math.abs(a[0]) === av[0] && Math.abs(a[1]) === av[1] && Math.abs(a[2]) === av[2]) continue;
      for (const ang of ANGLES) cands.push({ axis: ax, angle: ang });
    }
    for (const c of cands) { const v = c ? turn(a, c.axis, c.angle) : a, sc = dot(v, d); if (!best || sc > best.sc + 1e-9) best = { sc, a, c }; }
  }
  return [best.a, best.c];
}
function aimCard(d) {
  let best = null;
  for (const a of SIDES) for (const ang of [0, ...ANGLES]) { const sc = dot(turn(a, "y", ang), d); if (!best || sc > best.sc + 1e-9) best = { sc, a, ang }; }
  return [best.a, best.ang];
}

// ============================================================================
// Pure-JS PNG Encoder + RGBA Pixel Buffer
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
function crc32(buf) {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}
function pngChunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length, 0);
  const body = Buffer.concat([Buffer.from(type, "ascii"), data]);
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(body), 0);
  return Buffer.concat([len, body, crc]);
}
function encodePng(w, h, rgba) {
  const sig = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]);
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4);
  ihdr[8] = 8; ihdr[9] = 6;
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) {
    raw[y * (w * 4 + 1)] = 0;
    rgba.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4);
  }
  const idat = zlib.deflateSync(raw, { level: 9 });
  return Buffer.concat([sig, pngChunk("IHDR", ihdr), pngChunk("IDAT", idat), pngChunk("IEND", Buffer.alloc(0))]);
}

class PixelBuf {
  constructor(w, h) { this.w = w; this.h = h; this.buf = Buffer.alloc(w * h * 4, 0); }
  set(x, y, rgb, dim = 1.0, a = 255) {
    const ix = Math.floor(x), iy = Math.floor(y);
    if (ix < 0 || ix >= this.w || iy < 0 || iy >= this.h) return;
    const i = (iy * this.w + ix) * 4;
    this.buf[i]   = clamp(Math.round(rgb[0] * dim), 0, 255);
    this.buf[i+1] = clamp(Math.round(rgb[1] * dim), 0, 255);
    this.buf[i+2] = clamp(Math.round(rgb[2] * dim), 0, 255);
    this.buf[i+3] = clamp(Math.round(a), 0, 255);
  }
  savePng(outPath) {
    fs.mkdirSync(path.dirname(outPath), { recursive: true });
    fs.writeFileSync(outPath, encodePng(this.w, this.h, this.buf));
  }
}

// ============================================================================
// Sheet, Card, Spray, Stem & PlantModel
// ============================================================================
class Sheet {
  constructor() { this.regions = {}; this.w = 0; this.h = 0; }
  add(key, w, h) { this.regions[key] = [0, 0, Math.round(w), Math.round(h)]; return key; }
  pack() {
    const items = Object.values(this.regions).sort((a, b) => (b[3] - a[3]) || (b[2] - a[2]));
    const area = items.reduce((s, r) => s + (r[2] + 1) * (r[3] + 1), 0);
    let width = 32;
    while (width * width < area * 1.35) width += 16;
    let x = 0, y = 0, shelf = 0;
    for (const r of items) {
      if (x + r[2] > width) { x = 0; y += shelf + 1; shelf = 0; }
      r[0] = x; r[1] = y; x += r[2] + 1; shelf = Math.max(shelf, r[3]);
    }
    this.w = width;
    this.h = Math.max(16, Math.ceil((y + shelf) / 16) * 16);
  }
  uv(key, c0, r0, c1, r1) {
    const [x, y] = this.regions[key];
    return [r4((x + c0) * 16 / this.w), r4((y + r0) * 16 / this.h), r4((x + c1) * 16 / this.w), r4((y + r1) * 16 / this.h)];
  }
  fullUv(key) { const [,,w,h] = this.regions[key]; return this.uv(key, 0, 0, w, h); }
}

class Card {
  constructor(o, a, u, w, h, r0, angle, part) { this.o = o; this.a = a; this.u = u; this.w = w; this.h = h; this.r0 = r0; this.angle = angle; this.part = part; }
  local(c, r) { const p = add(this.o, add(mul(this.a, c), mul(this.u, this.r0 + 0.5 - r))); return this.angle ? turned(p, { axis: "y", angle: this.angle, origin: this.o }) : p; }
  point(c, r) { return inPart(this.local(c, r), this.part); }
  element(fk, bk) {
    const o = this.o, a = this.a, u = this.u, t0 = this.r0 + 0.5 - this.h, t1 = this.r0 + 0.5, pts = [];
    for (const s of [0, this.w]) for (const t of [t0, t1]) pts.push(add(o, add(mul(a, s), mul(u, t))));
    const lo = [0,1,2].map((i) => Math.min(...pts.map((p) => p[i]))), hi = [0,1,2].map((i) => Math.max(...pts.map((p) => p[i])));
    const flat = [0,1,2].find((i) => Math.abs(hi[i] - lo[i]) < 1e-6);
    const names = flat === 0 ? ["east","west"] : flat === 1 ? ["up","down"] : ["south","north"];
    const el = { lo, hi, rot: this.angle ? { axis: "y", angle: this.angle, origin: o } : null, faces: {}, tag: "card", part: this.part };
    const corner = (pk) => [pk[0]?hi[0]:lo[0], pk[1]?hi[1]:lo[1], pk[2]?hi[2]:lo[2]];
    const texel = (p) => { const q = sub(p, o); return [dot(q, a), this.r0 + 0.5 - dot(q, u)]; };
    for (let i = 0; i < 2; i++) {
      const fn = names[i], key = i === 0 ? fk : bk;
      const [c0, r0] = texel(corner(CORNERS[fn][0])), [c1, r1] = texel(corner(CORNERS[fn][2]));
      el.faces[fn] = { kind: "region", key, c0, r0, c1, r1 };
    }
    return el;
  }
}

class Spray {
  constructor(base, deg, length, droop, rng, climb, depth, part) {
    this.base = base; this.length = Math.round(length); this.droop = Math.round(droop);
    this.climb = climb; this.depth = depth; this.part = part; this.seed = Math.floor(rng() * 1e9);
    const [a, angle] = aimCard(heading(deg));
    this.dir = inPart(turn(a, "y", angle), part); this.at = inPart(base, part);
    const n = this.length;
    this.bend = this.droop === 0 ? n : Math.max(2, Math.round(n * (0.45 + rng() * 0.18)));
    this.rows = [];
    for (let c = 0; c < n; c++) { const f = c < this.bend ? 0 : (c - this.bend + 1) / (n - this.bend); this.rows.push(4 + Math.round(this.droop * Math.pow(f, 1.35))); }
    this.joints = []; let side = rng() < 0.5 ? 1 : -1;
    for (let c = 1; c < n - 1; c++) { this.joints.push({ col: c, side, fruit: false, twin: false, box: false, group: "A" }); side = -side; }
    const up = turn(a, "y", 90);
    this.upright = new Card(base, a, [0, 1, 0], n + 3, 9 + this.droop, 4, angle, part);
    this.flat = new Card(base, a, up, this.droop === 0 ? (n + 3) : (this.bend + 4), 9, 4, angle, part);
  }
  fits(maxLim = LIMIT, maxTop = TOP) {
    for (const card of [this.upright, this.flat]) {
      const el = card.element("", "");
      if (Math.abs(el.lo[0]) > maxLim-0.2 || Math.abs(el.hi[0]) > maxLim-0.2 || Math.abs(el.lo[2]) > maxLim-0.2 || Math.abs(el.hi[2]) > maxLim-0.2 || el.lo[1] < 0 || el.hi[1] > maxTop) return false;
      for (const c of [0, card.w]) for (const r of [0, card.h]) { const p = card.point(c, r); if (Math.abs(p[0]) > maxLim-0.2 || Math.abs(p[2]) > maxLim-0.2 || p[1] < 0 || p[1] > maxTop) return false; }
    }
    return true;
  }
}

class Stem {
  constructor(joints, climb, part) { this.joints = joints; this.climb = climb; this.part = part; this.world = joints.map((j) => inPart(j, part)); }
  length() { let s = 0; for (let i = 0; i < this.joints.length - 1; i++) s += dist3(this.joints[i], this.joints[i+1]); return s; }
  at(s) {
    for (let i = 0; i < this.joints.length - 1; i++) {
      const a = this.joints[i], b = this.joints[i+1], d = dist3(a, b);
      if (s <= d || i === this.joints.length - 2) return [add(a, mul(sub(b, a), d ? Math.min(1, s/d) : 0)), i + 1];
      s -= d;
    }
    return [this.joints[this.joints.length - 1], this.joints.length - 1];
  }
}

class PlantModel {
  constructor(id, seed) {
    this.id = id; this.rng = makeRng(seed); this.sheet = new Sheet();
    this.elements = []; this.sprays = []; this.climbingLines = []; this.interiorHides = [];
    this.flowerPerches = []; this.fruitPerches = []; this.padPerches = []; this.fallen = []; this.part = 0;
  }
  _qYaw(d) { let q = Math.round(d / 6) * 6; q = ((q % 360) + 360) % 360; return q === 360 ? 0 : q; }
  addBoxWorld(cw, yaw, sx, sy, sz, tileKey, pitch = 0, tag = "box", skip = []) {
    const q = this._qYaw(yaw), p = inPart(cw, -q), faces = {};
    for (const f of FACES) if (!skip.includes(f)) faces[f] = { kind: "full", key: tileKey };
    this.elements.push({ lo: [p[0]-sx*0.5, p[1]-sy*0.5, p[2]-sz*0.5], hi: [p[0]+sx*0.5, p[1]+sy*0.5, p[2]+sz*0.5], rot: pitch ? { axis: "z", angle: pitch, origin: p } : null, faces, tag, part: q });
  }
  addPlaneWorld(aw, yaw, plane, w, l, pitch, tileKey, off = [0,0,0], tag = "card") {
    const q = this._qYaw(yaw), p0 = inPart(aw, -q), ax = p0[0]+off[0], ay = p0[1]+off[1], az = p0[2]+off[2], eps = 0.02;
    let lo, hi, faces;
    if (plane === "horiz") {
      lo = [ax, ay-eps, az-w*0.5]; hi = [ax+l, ay+eps, az+w*0.5];
      faces = { up: { kind: "full", key: tileKey, rot: 90 }, down: { kind: "full", key: tileKey, rot: 90, flipV: true } };
    } else if (plane === "horiz_c") {
      lo = [ax-l*0.5, ay-eps, az-w*0.5]; hi = [ax+l*0.5, ay+eps, az+w*0.5];
      faces = { up: { kind: "full", key: tileKey }, down: { kind: "full", key: tileKey, flipV: true } };
    } else {
      lo = [ax-eps, ay, az-w*0.5]; hi = [ax+eps, ay+l, az+w*0.5];
      faces = { east: { kind: "full", key: tileKey }, west: { kind: "full", key: tileKey, flipU: true } };
    }
    this.elements.push({ lo, hi, rot: pitch ? { axis: "z", angle: pitch, origin: [ax,ay,az] } : null, faces, tag, part: q });
  }
  stick(p, d, length, t, tile, last) {
    const [a, rotC] = aimStick(d), i = a[0]?0:a[1]?1:2, ext = length + t/2, lo = [...p], hi = [...p];
    for (let k = 0; k < 3; k++) { if (k===i) { if (a[k]>0) { lo[k]=p[k]; hi[k]=p[k]+ext; } else { lo[k]=p[k]-ext; hi[k]=p[k]; } } else { lo[k]=p[k]-t/2; hi[k]=p[k]+t/2; } }
    const rot = rotC ? { axis: rotC.axis, angle: rotC.angle, origin: p } : null;
    const sf = FACES.find((f) => NORMALS[f][0]===-a[0]&&NORMALS[f][1]===-a[1]&&NORMALS[f][2]===-a[2]);
    const ef = FACES.find((f) => NORMALS[f][0]===a[0]&&NORMALS[f][1]===a[1]&&NORMALS[f][2]===a[2]);
    const faces = {}; for (const f of FACES) { if (f===sf || (f===ef && !last)) continue; faces[f] = { kind: "tile", key: tile }; }
    this.elements.push({ lo, hi, rot, faces, tag: "stick", part: this.part });
    return turned(add(p, mul(a, length)), rot);
  }
  stem(foot, deg, segs, thick) {
    const qDeg = Math.round(deg / 6) * 6; this.part = -qDeg; let p = inPart(foot, qDeg); const joints = [p];
    for (let k = 0; k < segs.length; k++) { const [sl, ln] = segs[k], sr = sl * Math.PI / 180; p = this.stick(p, [Math.cos(sr), Math.sin(sr), 0], ln, thick[k]||1.0, p[1]<9?"bark":"twig", k===segs.length-1); joints.push(p); }
    const side = heading(qDeg), climb = [[foot[0]+side[0]*21, 0, foot[2]+side[2]*21]];
    const st = new Stem(joints, climb, this.part);
    this.climbingLines.push(climb.concat(st.world));
    if (st.world.length >= 3) this.interiorHides.push(st.world[1], st.world[2]);
    return st;
  }
  spray(base, deg, len, dr, climb, depth = 1.0, maxLim = LIMIT, maxTop = TOP) {
    let l = Math.round(len), d = Math.round(dr);
    while (l >= 3) { const s = new Spray(base, deg, l, d, this.rng, climb, depth, this.part); if (s.fits(maxLim, maxTop)) { this.sprays.push(s); return s; } l--; d = Math.max(0, d-1); }
    return null;
  }
  dress(st, start, g0, g1, l0, l1, d0, d1, e0, e1, ed0, ed1, depth, maxLim = LIMIT, maxTop = TOP) {
    const rng = this.rng; this.part = st.part; const total = st.length(); let s = total * start, side = rng()<0.5?1:-1;
    const angs = [45, 67.5, 90];
    while (s < total - 1.5) {
      const [p, k] = st.at(s), f = s / total, deg = side * angs[Math.floor(rng() * (f<0.8?3:2))];
      this.spray(p, deg, l0 + Math.floor(rng()*(l1-l0+1)), Math.round(d0+(d1-d0)*f), st.climb.concat(st.world.slice(0,k), [inPart(p, st.part)]), depth, maxLim, maxTop);
      side = -side; s += g0 + rng()*(g1-g0);
    }
    this.spray(st.joints[st.joints.length-1], 0, e0+Math.floor(rng()*(e1-e0+1)), ed0+Math.floor(rng()*(ed1-ed0+1)), st.climb.concat(st.world), depth, maxLim, maxTop);
  }
  outline() {
    let minX = 999, maxX = -999, minY = 999, maxY = -999, minZ = 999, maxZ = -999;
    for (const e of this.elements) {
      if (e.tag === "fallen") continue;
      for (const ix of [0,1]) for (const iy of [0,1]) for (const iz of [0,1]) {
        const p = inPart(turned([ix?e.hi[0]:e.lo[0], iy?e.hi[1]:e.lo[1], iz?e.hi[2]:e.lo[2]], e.rot), e.part);
        minX=Math.min(minX,p[0]); maxX=Math.max(maxX,p[0]); minY=Math.min(minY,p[1]); maxY=Math.max(maxY,p[1]); minZ=Math.min(minZ,p[2]); maxZ=Math.max(maxZ,p[2]);
      }
    }
    return [[r3(Math.max(-LIMIT, minX)), r3(Math.max(0, minY)), r3(Math.max(-LIMIT, minZ)), r3(Math.min(LIMIT, maxX)), r3(Math.min(TOP, maxY)), r3(Math.min(LIMIT, maxZ))]];
  }
  guardCells() {
    const cells = new Set();
    for (const e of this.elements) {
      if (e.tag === "fallen") continue;
      for (const ix of [0,1]) for (const iy of [0,1]) for (const iz of [0,1]) {
        const p = inPart(turned([ix?e.hi[0]:e.lo[0], iy?e.hi[1]:e.lo[1], iz?e.hi[2]:e.lo[2]], e.rot), e.part);
        const cx = Math.floor((p[0] + 8) / 16), cy = Math.max(0, Math.floor(p[1] / 16)), cz = Math.floor((p[2] + 8) / 16);
        if (cx !== 0 || cy !== 0 || cz !== 0) cells.add(`${cx},${cy},${cz}`);
      }
    }
    return [...cells].map((s) => s.split(",").map(Number)).sort((a,b) => a[1]-b[1] || a[0]-b[0] || a[2]-b[2]);
  }
  audit() {
    let faces = 0, elements = this.elements.length, legal = true;
    const errs = [];
    let minX = 999, maxX = -999, minY = 999, maxY = -999, minZ = 999, maxZ = -999;
    for (const e of this.elements) {
      faces += Object.keys(e.faces).length;
      for (let i = 0; i < 3; i++) {
        const loLim = i === 1 ? -2.0 : -LIMIT - 0.1, hiLim = i === 1 ? TOP + 0.1 : LIMIT + 0.1;
        if (e.lo[i] < loLim || e.hi[i] > hiLim) { legal = false; errs.push(`lo_hi_${i}`); }
      }
      if (e.rot && !ANGLES.includes(e.rot.angle)) { legal = false; errs.push(`rot(${e.rot.angle})`); }
      for (const ix of [0,1]) for (const iy of [0,1]) for (const iz of [0,1]) {
        const p = inPart(turned([ix?e.hi[0]:e.lo[0], iy?e.hi[1]:e.lo[1], iz?e.hi[2]:e.lo[2]], e.rot), e.part);
        if (Math.abs(p[0]) > LIMIT+0.15 || Math.abs(p[2]) > LIMIT+0.15 || p[1] < -2.0 || p[1] > TOP+0.15) { legal = false; errs.push("world_oob"); }
        if (e.tag !== "fallen") { minX=Math.min(minX,p[0]); maxX=Math.max(maxX,p[0]); minY=Math.min(minY,p[1]); maxY=Math.max(maxY,p[1]); minZ=Math.min(minZ,p[2]); maxZ=Math.max(maxZ,p[2]); }
      }
    }
    return { tall: +((maxY-Math.max(0,minY))/16).toFixed(2), wide: +(Math.max(maxX-minX,maxZ-minZ)/16).toFixed(2), faces, elements, legal, errs: errs.slice(0,4) };
  }
}

// ============================================================================
// SPECIES REGISTRY (6 PLANTS)
// ============================================================================
const SPECIES = {
  woodland_bush: {
    id: "woodland_bush", isBush: true, hasFruit: false, seeds: [4101, 4159, 4211],
    leaf: ["#2a5420","#3d732b","#569139","#74b04b"], under: ["#4c7a38","#659449","#82ad5e","#9cc276"],
    bark: ["#3d3025","#524133","#695544"], twig: ["#584838","#6e5c48","#85715a"],
    flowerCol: ["#e8d264","#fff09c","#ffffff"], flowerEye: "#c99a1e",
    stages: ["leafy", "flowers", "burned"],
  },
  natal_plum: {
    id: "natal_plum", isBush: true, hasFruit: true, seeds: [4202, 4261, 4327],
    leaf: ["#193e22","#265931","#387542","#519457"], under: ["#34613c","#47784e","#619467","#7ead82"],
    bark: ["#2e241d","#42342a","#59483b"], twig: ["#473a2f","#5e4e40","#756352"],
    flowerCol: ["#dfe6da","#f5f7f0","#ffffff"], flowerEye: "#e0c84c",
    greenCol: ["#4d7524","#689632","#8bb848"], ripeCol: ["#8f1126","#d4203c","#ff5268"],
    stages: ["leafy", "flowers", "green", "ripe", "ripe_half", "burned"],
  },
  kei_apple: {
    id: "kei_apple", isBush: true, hasFruit: true, seeds: [4303, 4373, 4441],
    leaf: ["#3f5722","#55722d","#6f8f3b","#8eb04e"], under: ["#697c42","#839655","#9eb06b","#b7c783"],
    bark: ["#5c5850","#787368","#969084"], twig: ["#6e695f","#888276","#a39d90"],
    flowerCol: ["#d9d478","#f2ec9e","#fffbe0"], flowerEye: "#b39926",
    greenCol: ["#5a7d28","#799e36","#9ec24e"], ripeCol: ["#c4770c","#f2a916","#ffd942"],
    stages: ["leafy", "flowers", "green", "ripe", "ripe_half", "burned"],
  },
  popcorn_cassia: {
    id: "popcorn_cassia", isBush: true, hasFruit: false, seeds: [4404, 4463, 4519],
    leaf: ["#25521d","#386e28","#4e8c35","#6cb046"], under: ["#497535","#619147","#7dab5c","#98c474"],
    bark: ["#3b2f24","#504032","#665341"], twig: ["#4d5c2c","#637538","#7c9148"],
    stages: ["leafy", "buds", "flowering", "pods", "burned"],
  },
  blue_nile_lotus: {
    id: "blue_nile_lotus", isBush: false, hasFruit: false, seeds: [4505, 4567, 4621],
    stages: ["pad", "bud", "open"],
  },
  horned_melon: {
    id: "horned_melon", isBush: false, hasFruit: true, seeds: [4606, 4679, 4733],
    stages: ["sprout", "vine", "flowering", "unripe", "ripe"],
  },
};

// ============================================================================
// GEOMETRY BUILDERS (Grown + Young + Sprout!)
// ============================================================================
function buildBushSmall(id, size, seed) {
  const m = new PlantModel(id, seed), rng = m.rng;
  m.sheet.add("bark", 16, 16); m.sheet.add("twig", 16, 16);
  if (size === "sprout") {
    const st = m.stem([0, 0, 0], 24, [[67.5, 4.2]], [0.85]);
    m.dress(st, 0.35, 2.5, 3.0, 3, 4, 0, 1, 3, 4, 0, 1, 1.0, 8.0, 14.0);
  } else {
    // Young bush fits neatly in 1 block ([-8..+8] -> maxLim 8.0, height <= 16.0)
    for (let i = 0; i < 3; i++) {
      const deg = i * 120 + 18 + (rng() - 0.5) * 14;
      const st = m.stem([Math.cos(deg*Math.PI/180)*0.6, 0, Math.sin(deg*Math.PI/180)*0.6], deg, [[67.5, 5.4], [45.0, 4.0]], [1.0, 0.8]);
      m.dress(st, 0.25, 2.8, 3.4, 3, 5, 0, 1, 3, 4, 0, 1, 0.96, 8.0, 16.0);
    }
  }
  m.sprays.forEach((s, k) => {
    s.key = k;
    m.sheet.add(`u${k}f`, s.upright.w, s.upright.h); m.sheet.add(`u${k}b`, s.upright.w, s.upright.h);
    m.sheet.add(`f${k}t`, s.flat.w, s.flat.h); m.sheet.add(`f${k}b`, s.flat.w, s.flat.h);
    m.elements.push(s.upright.element(`u${k}f`, `u${k}b`), s.flat.element(`f${k}t`, `f${k}b`));
  });
  m.sheet.pack();
  return m;
}

function buildPlant(id, stage, seed) {
  if (id === "woodland_bush" || id === "natal_plum" || id === "kei_apple") {
    const m = new PlantModel(id, seed), rng = m.rng, sp = SPECIES[id];
    m.sheet.add("bark", 16, 16); m.sheet.add("twig", 16, 16);
    for (let i = 0; i < 6; i++) {
      const deg = i * 60 + (rng() - 0.5) * 14, r = 1.6 + rng() * 1.4;
      const st = m.stem([Math.cos(deg*Math.PI/180)*r, 0, Math.sin(deg*Math.PI/180)*r], deg, [[67.5,6.2+rng()*1.5],[45,6.5+rng()*1.5],[22.5,5.2+rng()*1.2],[0,3.6+rng()*1.0]], [1.6,1.3,1.0,0.85]);
      m.dress(st, 0.12, 2.7, 3.6, 7, 10, 1, 3, 6, 8, 2, 4, 0.96);
    }
    for (let i = 0; i < 4; i++) {
      const deg = i * 90 + 30 + (rng() - 0.5) * 16, r = 1.0 + rng() * 1.0;
      const st = m.stem([Math.cos(deg*Math.PI/180)*r, 0, Math.sin(deg*Math.PI/180)*r], deg, [[67.5,9.0+rng()*1.5],[45,7.2+rng()*1.4],[22.5,4.8+rng()*1.0]], [1.4,1.1,0.85]);
      m.dress(st, 0.14, 2.7, 3.6, 6, 9, 0, 2, 5, 7, 1, 3, 0.74);
    }
    for (let i = 0; i < 3; i++) {
      const deg = i * 120 + 18 + (rng() - 0.5) * 18;
      const st = m.stem([Math.cos(deg*Math.PI/180)*0.9, 0, Math.sin(deg*Math.PI/180)*0.9], deg, [[90,12.0+rng()*1.8],[67.5,9.2+rng()*1.6],[45,5.5+rng()*1.2]], [1.5,1.15,0.9]);
      m.dress(st, 0.28, 2.8, 3.7, 7, 10, 0, 2, 6, 8, 1, 2, 1.05);
    }
    let ji = 0;
    for (const s of m.sprays) for (const j of s.joints) {
      if (j.col % 3 === 1 && rng() < 0.56) {
        j.fruit = true; j.twin = id === "natal_plum" && rng() < 0.38; j.group = (ji++ % 2 === 0) ? "A" : "B";
        const pt = s.upright.point(j.col + 0.5, s.rows[j.col] + 0.5);
        if (Math.hypot(pt[0], pt[2]) > 9 && pt[1] > 8) m.flowerPerches.push(pt);
      }
    }
    if (sp.hasFruit) {
      const outer = [];
      for (const s of m.sprays) if (Math.hypot(s.at[0], s.at[2]) > 7 && s.at[1] > 6) for (const j of s.joints) if (j.fruit) outer.push([s, j]);
      outer.sort((a, b) => Math.atan2(a[0].at[2], a[0].at[0]) - Math.atan2(b[0].at[2], b[0].at[0]));
      const bumps = id === "kei_apple" ? 12 : 14, step = Math.max(1, Math.floor(outer.length / bumps));
      for (const cell of ["berryA", "berryB", "fallen"]) m.sheet.add(cell, 2, 2);
      for (let i = 0, cnt = 0; i < outer.length && cnt < bumps; i += step, cnt++) {
        const [s, j] = outer[i]; j.box = true;
        const c = j.col, r = s.rows[c], sz = id === "kei_apple" ? 2.2 : 1.75;
        const centre = s.upright.local(c + 0.8, r + 2.5), h = sz * 0.5, faces = {};
        for (const f of FACES) faces[f] = { kind: "cell", key: "berry" + j.group };
        m.elements.push({ lo: sub(centre, [h,h,h]), hi: add(centre, [h,h,h]), rot: null, faces, tag: "berry", part: s.part });
        m.fruitPerches.push(inPart(centre, s.part));
      }
      if (id === "kei_apple") {
        for (let f = 0; f < 6; f++) {
          const a = rng()*Math.PI*2, r = 7 + rng()*12, x = Math.cos(a)*r, z = Math.sin(a)*r, faces = {};
          for (const fn of FACES) if (fn !== "down") faces[fn] = { kind: "cell", key: "fallen" };
          m.elements.push({ lo: [x-1.0, 0, z-1.0], hi: [x+1.0, 1.9, z+1.0], rot: null, faces, tag: "fallen", part: 0 });
          m.fallen.push([x, 1.9, z]);
        }
      }
    }
    m.sprays.forEach((s, k) => {
      s.key = k;
      m.sheet.add(`u${k}f`, s.upright.w, s.upright.h); m.sheet.add(`u${k}b`, s.upright.w, s.upright.h);
      m.sheet.add(`f${k}t`, s.flat.w, s.flat.h); m.sheet.add(`f${k}b`, s.flat.w, s.flat.h);
      m.elements.push(s.upright.element(`u${k}f`, `u${k}b`), s.flat.element(`f${k}t`, `f${k}b`));
    });
    m.sheet.pack();
    return m;
  }

  if (id === "popcorn_cassia") {
    const m = new PlantModel(id, seed), rng = m.rng;
    m.sheet.add("bark", 16, 16); m.sheet.add("twig", 16, 16);
    m.sheet.add("candle_card", 6, 12); m.sheet.add("candle_tip", 4, 4); m.sheet.add("pod_card", 4, 8);
    const spires = [];
    for (let i = 0; i < 6; i++) {
      const deg = i * 60 + (rng() - 0.5) * 14, r = 1.5 + rng() * 1.2;
      const st = m.stem([Math.cos(deg*Math.PI/180)*r, 0, Math.sin(deg*Math.PI/180)*r], deg, [[67.5,5.6+rng()*1.2],[45,5.8+rng()*1.2],[22.5,4.6+rng()*1.0]], [1.5,1.2,0.9]);
      m.dress(st, 0.14, 2.8, 3.6, 6, 9, 1, 3, 5, 7, 1, 3, 0.96, LIMIT, 24.0);
      const tw = st.world[st.world.length - 1];
      spires.push({ pos: [tw[0]*0.90, tw[1]+0.2, tw[2]*0.90], yaw: deg, tall: 9.2 + (i%2)*1.4 });
    }
    for (let i = 0; i < 3; i++) {
      const deg = i * 120 + 24 + (rng() - 0.5) * 16;
      const st = m.stem([Math.cos(deg*Math.PI/180)*0.8, 0, Math.sin(deg*Math.PI/180)*0.8], deg, [[90,9.2+rng()*1.4],[67.5,7.2+rng()*1.2]], [1.4,1.05]);
      m.dress(st, 0.20, 2.7, 3.5, 6, 9, 0, 2, 5, 7, 1, 2, 0.80, LIMIT, 23.0);
      const tw = st.world[st.world.length - 1];
      spires.push({ pos: [tw[0]*0.82, tw[1]+0.5, tw[2]*0.82], yaw: deg + 18, tall: 10.6 + (i%2)*1.0 });
    }
    for (let i = 0; i < 3; i++) {
      const deg = i * 120 + 84 + (rng() - 0.5) * 14;
      const st = m.stem([Math.cos(deg*Math.PI/180)*1.0, 0, Math.sin(deg*Math.PI/180)*1.0], deg, [[67.5,7.8+rng()*1.2],[45,6.2+rng()*1.1]], [1.3,1.0]);
      m.dress(st, 0.16, 2.6, 3.4, 6, 8, 0, 2, 5, 7, 1, 2, 0.74, LIMIT, 22.0);
    }
    if (stage === "flowering" || stage === "buds") {
      for (const sp of spires) {
        const base = [clamp(sp.pos[0],-18,18), Math.min(sp.pos[1],20.5), clamp(sp.pos[2],-18,18)];
        const h = Math.min(stage === "buds" ? sp.tall * 0.52 : sp.tall, 31.2 - base[1]);
        if (stage === "flowering") {
          m.addPlaneWorld(base, sp.yaw, "vert", 4.6, h, 0, "candle_card", [0,0,0], "candle");
          m.addPlaneWorld(base, sp.yaw + 90, "vert", 4.6, h, 0, "candle_card", [0,0,0], "candle");
          m.addBoxWorld([base[0], base[1]+h-1.4, base[2]], sp.yaw + 24, 2.0, 2.6, 2.0, "candle_tip", 0, "candle_tip");
          m.flowerPerches.push([base[0], base[1]+h*0.42, base[2]], [base[0], base[1]+h*0.68, base[2]]);
        } else {
          m.addBoxWorld([base[0], base[1]+h*0.5, base[2]], sp.yaw, 1.5, h, 1.5, "candle_tip", 0, "candle_tip");
        }
      }
    } else if (stage === "pods") {
      for (const sp of spires) {
        const base = [clamp(sp.pos[0],-18,18), Math.min(sp.pos[1],22.0), clamp(sp.pos[2],-18,18)];
        m.addPlaneWorld([base[0], base[1]-4.2, base[2]], sp.yaw, "vert", 2.8, 5.2, 0, "pod_card", [0,0,0], "pod");
        m.addPlaneWorld([base[0], base[1]-4.2, base[2]], sp.yaw+90, "vert", 2.8, 5.2, 0, "pod_card", [0,0,0], "pod");
      }
    }
    m.sprays.forEach((s, k) => {
      s.key = k;
      m.sheet.add(`u${k}f`, s.upright.w, s.upright.h); m.sheet.add(`u${k}b`, s.upright.w, s.upright.h);
      m.sheet.add(`f${k}t`, s.flat.w, s.flat.h); m.sheet.add(`f${k}b`, s.flat.w, s.flat.h);
      m.elements.push(s.upright.element(`u${k}f`, `u${k}b`), s.flat.element(`f${k}t`, `f${k}b`));
    });
    m.sheet.pack();
    return m;
  }

  if (id === "blue_nile_lotus") {
    const m = new PlantModel(id, seed), rng = m.rng;
    m.sheet.add("pad_big", 16, 16); m.sheet.add("pad_small", 12, 12); m.sheet.add("stalk", 4, 8);
    m.sheet.add("petal_outer", 6, 10); m.sheet.add("petal_inner", 6, 10); m.sheet.add("stamen_gold", 6, 6); m.sheet.add("bud_petal", 6, 10);
    const rotOff = Math.floor(rng() * 12) * 30;
    m.addPlaneWorld([-3.2, 0.25, 2.4], 24 + rotOff, "horiz_c", 13.5, 13.5, 0, "pad_big", [0,0,0], "pad");
    m.addPlaneWorld([6.6, 0.20, -4.4], 162 + rotOff, "horiz_c", 9.6, 9.6, 0, "pad_small", [0,0,0], "pad");
    m.padPerches.push([-3.2, 0.35, 2.4], [6.6, 0.30, -4.4]);
    if (stage !== "pad") {
      const fx = 1.6, fz = -0.4;
      m.addBoxWorld([fx, 2.7, fz], 0, 1.0, 5.4, 1.0, "stalk", 0, "stalk");
      m.addBoxWorld([fx, 5.4, fz], 18, 2.6, 1.1, 2.6, "stalk", 0, "calyx");
      if (stage === "bud") {
        for (let i = 0; i < 6; i++) m.addPlaneWorld([fx, 5.6, fz], i*60+12, "vert", 2.6, 5.2, 22.5, "bud_petal", [0.8,0,0], "petal");
        m.addBoxWorld([fx, 7.6, fz], 0, 1.6, 3.6, 1.6, "bud_petal", 0, "petal");
      } else {
        for (let i = 0; i < 8; i++) m.addPlaneWorld([fx, 5.8, fz], i*45+6, "horiz", 2.3, 5.6, 22.5, "petal_outer", [0.4,0,0], "petal");
        for (let i = 0; i < 8; i++) m.addPlaneWorld([fx, 6.2, fz], i*45+28.5, "horiz", 2.0, 4.6, 45.0, "petal_inner", [0.3,0,0], "petal");
        m.addBoxWorld([fx, 6.6, fz], 18, 2.8, 1.4, 2.8, "stamen_gold", 0, "stamen");
        m.addPlaneWorld([fx, 7.1, fz], 0, "vert", 3.2, 2.0, 0, "stamen_gold", [0,0,0], "stamen");
        m.addPlaneWorld([fx, 7.1, fz], 90, "vert", 3.2, 2.0, 0, "stamen_gold", [0,0,0], "stamen");
        m.flowerPerches.push([fx, 8.2, fz]);
      }
    }
    m.sheet.pack();
    return m;
  }

  // Horned Melon / Kiwano Vine
  const m = new PlantModel(id, seed), rng = m.rng;
  m.sheet.add("vine_stem", 4, 16); m.sheet.add("melon_leaf", 12, 12); m.sheet.add("yellow_flower", 8, 8);
  m.sheet.add("kiwano_rind", 8, 8); m.sheet.add("kiwano_spike", 4, 4);
  const rc = stage === "sprout" ? 1 : 4;
  for (let i = 0; i < rc; i++) {
    const yaw = i * 90 + 24 + (rng()-0.5)*18, rad = yaw * Math.PI / 180;
    const len1 = stage === "sprout" ? 5.5 : 8.5 + rng()*2.5;
    const mid = [Math.cos(rad)*len1, 0.45, -Math.sin(rad)*len1];
    m.addBoxWorld([mid[0]*0.5, 0.4, mid[2]*0.5], yaw, len1, 0.7, 0.75, "vine_stem", 0, "vine");
    m.addPlaneWorld([mid[0]*0.65, 1.1, mid[2]*0.65], yaw + 48, "horiz_c", 6.4, 6.4, 22.5, "melon_leaf", [0,0,0], "leaf");
    if (stage !== "sprout") {
      const len2 = 6.5 + rng()*2.0, yaw2 = yaw + (i%2===0?30:-30), r2 = yaw2*Math.PI/180;
      const tip = [clamp(mid[0]+Math.cos(r2)*len2,-16,16), 0.45, clamp(mid[2]-Math.sin(r2)*len2,-16,16)];
      m.addBoxWorld([(mid[0]+tip[0])*0.5, 0.4, (mid[2]+tip[2])*0.5], yaw2, len2, 0.6, 0.65, "vine_stem", 0, "vine");
      m.addPlaneWorld([mid[0], 1.5, mid[2]], yaw - 42, "horiz_c", 6.8, 6.8, -22.5, "melon_leaf", [0,0,0], "leaf");
      m.addPlaneWorld([tip[0]*0.92, 1.2, tip[2]*0.92], yaw2 + 12, "horiz_c", 5.8, 5.8, 22.5, "melon_leaf", [0,0,0], "leaf");
      if (stage === "flowering" || stage === "unripe") {
        const fp = [mid[0]*0.9, 2.3, mid[2]*0.9];
        m.addPlaneWorld(fp, yaw + 18, "horiz_c", 3.4, 3.4, 22.5, "yellow_flower", [0,0,0], "flower");
        m.flowerPerches.push([fp[0], fp[1]+0.8, fp[2]]);
      }
    }
  }
  if (stage === "unripe" || stage === "ripe") {
    const melons = [{ pos:[6.8,1.85,5.2], yaw:30, s:1.06 }, { pos:[-7.4,1.75,2.8], yaw:144, s:0.96 }, { pos:[1.2,1.70,-7.6], yaw:258, s:0.92 }];
    for (const ml of melons) {
      const sx = 4.8*ml.s, sy = 3.5*ml.s, sz = 3.5*ml.s;
      m.addBoxWorld(ml.pos, ml.yaw, sx, sy, sz, "kiwano_rind", 0, "melon");
      const spk = [[0,sy*0.56,0],[sx*0.32,sy*0.48,sz*0.25],[-sx*0.32,sy*0.48,-sz*0.25],[sx*0.30,sy*0.48,-sz*0.26],[-sx*0.30,sy*0.48,sz*0.26],[sx*0.54,0.1,0],[-sx*0.54,0.1,0],[0,0.2,sz*0.54],[0,0.2,-sz*0.54]];
      for (const off of spk) m.addBoxWorld(add(ml.pos, inPart(off, ml.yaw)), ml.yaw, 0.95, 1.05, 0.95, "kiwano_spike", 0, "spike");
      m.fruitPerches.push([ml.pos[0], ml.pos[1]+sy*0.65, ml.pos[2]]);
    }
  }
  m.sheet.pack();
  return m;
}

// ============================================================================
// SHEET PAINTERS (RGBA PNGs)
// ============================================================================
function paintSheet(m, id, stage) {
  const pb = new PixelBuf(m.sheet.w, m.sheet.h);
  const sp = SPECIES[id];

  if (sp.isBush) {
    const burned = stage === "burned";
    const charCols = ["#1c1917","#2e2925","#423c36"].map(hexRgb);
    const scorchCols = ["#5c3e24","#785332","#946a42","#ab7f55"].map(hexRgb);
    const leafCols = sp.leaf.map(hexRgb), underCols = sp.under.map(hexRgb);
    const barkCols = sp.bark.map(hexRgb), twigCols = sp.twig.map(hexRgb);

    for (const tile of ["bark", "twig"]) {
      const [x0, y0, w, h] = m.sheet.regions[tile];
      const tr = makeRng(tile === "bark" ? 71 : 97);
      const cols = burned ? charCols : (tile === "bark" ? barkCols : twigCols);
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const k = tr(); pb.set(x0+x, y0+y, cols[k<0.24?0:k>0.82?2:1]); }
    }
    if (sp.hasFruit && m.sheet.regions.berryA && (stage === "green" || stage === "ripe" || stage === "ripe_half")) {
      const bCols = (stage === "green" ? sp.greenCol : sp.ripeCol).map(hexRgb);
      for (const cell of ["berryA", "berryB", "fallen"]) {
        if (!m.sheet.regions[cell]) continue;
        if (cell === "berryB" && stage === "ripe_half") continue;
        if (cell === "fallen" && stage === "green") continue;
        const [x0, y0] = m.sheet.regions[cell];
        pb.set(x0,y0,bCols[2]); pb.set(x0+1,y0,bCols[1]); pb.set(x0,y0+1,bCols[1]); pb.set(x0+1,y0+1,bCols[0]);
      }
    }
    if (id === "popcorn_cassia" && m.sheet.regions.candle_card) {
      const [cx, cy, cw, ch] = m.sheet.regions.candle_card;
      const cStalk = hexRgb("#3f5922"), cY1 = hexRgb("#e3a807"), cY2 = hexRgb("#ffd91c"), cY3 = hexRgb("#fff37a"), cBlk = hexRgb("#1f1a16"), cBr = hexRgb("#3b2f24");
      for (let y = 0; y < ch; y++) {
        const ty = y / (ch - 1);
        for (let x = 0; x < cw; x++) {
          const dx = Math.abs(x - (cw - 1) * 0.5);
          if (ty < 0.28) { if (dx <= 1.2 + ty * 2.2) pb.set(cx+x, cy+y, (x+y)%2 ? cBlk : cBr); }
          else if (ty < 0.88) {
            const bulge = 1.6 + Math.sin(((ty - 0.28) / 0.60) * Math.PI) * 1.4;
            if (dx <= bulge) pb.set(cx+x, cy+y, dx < 0.7 ? cY3 : ((x+y)%3===0 ? cY1 : cY2));
          } else if (dx <= 0.6) pb.set(cx+x, cy+y, cStalk);
        }
      }
      const [tx, ty, tw, th] = m.sheet.regions.candle_tip;
      for (let y = 0; y < th; y++) for (let x = 0; x < tw; x++) pb.set(tx+x, ty+y, (x+y)%2 ? hexRgb("#1c1714") : hexRgb("#332920"));
      const [px, py, pw, ph] = m.sheet.regions.pod_card;
      for (let y = 0; y < ph; y++) for (let x = 0; x < pw; x++) if (x >= 1 && x <= 2) pb.set(px+x, py+y, y%2 ? hexRgb("#59422b") : hexRgb("#75583a"));
    }

    const BIG_LEAF = [[0,1,0],[1,1,1],[2,1,1],[0,2,1],[1,2,2],[2,2,2],[3,2,3],[1,3,2],[2,3,3],[3,3,2],[1,4,1],[2,4,2]];
    const MED_LEAF = [[0,1,0],[1,1,1],[0,2,1],[1,2,2],[2,2,2],[1,3,2],[2,3,3]];
    const fCols = sp.flowerCol ? sp.flowerCol.map(hexRgb) : null, fEye = sp.flowerEye ? hexRgb(sp.flowerEye) : null;
    const gCols = sp.greenCol ? sp.greenCol.map(hexRgb) : null, rCols = sp.ripeCol ? sp.ripeCol.map(hexRgb) : null;

    for (const s of m.sprays) {
      for (const [key, card, look, upright] of [[`u${s.key}f`,s.upright,"front",true],[`u${s.key}b`,s.upright,"back",true],[`f${s.key}t`,s.flat,"top",false],[`f${s.key}b`,s.flat,"under",false]]) {
        const [x0, y0, w, h] = m.sheet.regions[key];
        const rng = makeRng(s.seed * 4 + ["front","back","top","under"].indexOf(look));
        const paleShare = { front:0.05, back:0.14, top:0.0, under:0.88 }[look], dim = s.depth;
        const put = (c, r, col) => { if (c>=0 && c<w && r>=0 && r<h) pb.set(x0+c, y0+r, col, dim); };
        const n = upright ? s.length : Math.min(s.length, w - 3), rows = upright ? s.rows : Array(n).fill(4);
        for (const j of s.joints) {
          const c = j.col; if (c >= n) continue; const r = rows[c];
          if (burned && rng() > 0.14) continue;
          const lPal = burned ? scorchCols : (rng() < paleShare ? underCols : leafCols);
          const sgn = j.side > 0 ? -1 : 1, stamp = (!burned && rng() < 0.68) ? BIG_LEAF : MED_LEAF;
          for (const [dc, dr, k] of stamp) put(c + dc, r + sgn * dr, lPal[k]);
          if (!burned && rng() < 0.55) { put(c, r - sgn, lPal[0]); put(c + 1, r - sgn, lPal[1]); put(c + 1, r - sgn*2, lPal[2]); }
        }
        if (!burned) {
          const rt = rows[n-1], tp = rng()<paleShare ? underCols : leafCols;
          put(n,rt,tp[1]); put(n+1,rt,tp[2]); put(n+2,rt,tp[3]); put(n,rt-1,tp[2]); put(n+1,rt-1,tp[3]); put(n,rt+1,tp[1]); put(n+1,rt+1,tp[2]);
        }
        let last = null;
        for (let c = 0; c < n; c++) {
          const r = rows[c], tCol = (burned ? charCols : twigCols)[rng()<0.3?0:rng()>0.75?2:1];
          if (last !== null && r - last > 1) for (let rr = last+1; rr < r; rr++) put(c, rr, tCol);
          put(c, r, tCol); last = r;
        }
        if (!burned && fCols && (stage === "flowers" || stage === "green" || stage === "ripe" || stage === "ripe_half")) {
          for (const j of s.joints) {
            if (!j.fruit || j.col >= n) continue;
            if (stage === "ripe_half" && j.group === "B") continue;
            const c = j.col, r = rows[c], sgn = j.side > 0 ? -1 : 1;
            if (stage === "flowers") {
              const fr = r + sgn * 2;
              put(c,fr,fCols[1]); put(c+2,fr,fCols[2]); put(c+1,fr-1,fCols[2]); put(c+1,fr+1,fCols[0]); put(c+1,fr,fEye);
            } else if (sp.hasFruit) {
              const bCols = stage === "green" ? gCols : rCols, br = upright ? (r + 2) : (r + sgn * 2);
              put(c,br,bCols[2]); put(c+1,br,bCols[1]); put(c,br+1,bCols[1]); put(c+1,br+1,bCols[0]);
              if (j.twin) { put(c+2,br+1,bCols[2]); put(c+2,br+2,bCols[0]); }
            }
          }
        }
      }
    }
  } else if (id === "blue_nile_lotus") {
    for (const pk of ["pad_big", "pad_small"]) {
      const [x0, y0, w, h] = m.sheet.regions[pk];
      const cx = (w - 1) * 0.5, cy = (h - 1) * 0.5, rad = w * 0.47;
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
        const dx = x - cx, dy = y - cy, r = Math.hypot(dx, dy);
        if (r > rad) continue;
        const ang = Math.atan2(dy, dx);
        if (Math.abs(ang) < 0.34 && r > 0.8) continue;
        const vein = Math.abs(Math.sin(ang * 5)) < 0.14 && r > 1.2 && r < rad - 1.2;
        const rim = r > rad - 1.4, blotch = ((x * 7 + y * 13) % 19 === 0) && r > rad * 0.55;
        pb.set(x0+x, y0+y, blotch ? hexRgb("#594240") : rim ? hexRgb("#1d4528") : vein ? hexRgb("#4f8746") : (r < rad*0.35 ? hexRgb("#3d7539") : hexRgb("#285c30")));
      }
    }
    const [sx, sy, sw, sh] = m.sheet.regions.stalk;
    for (let y = 0; y < sh; y++) for (let x = 0; x < sw; x++) pb.set(sx+x, sy+y, x%2 ? hexRgb("#355c2b") : hexRgb("#4c7838"));
    for (const pk of ["petal_outer", "petal_inner", "bud_petal"]) {
      const [x0, y0, w, h] = m.sheet.regions[pk];
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
        const u = (x + 0.5) / w, v = (y + 0.5) / h;
        const hw = Math.sin(clamp(Math.pow(v, 0.72), 0.02, 0.98) * Math.PI) * 0.46;
        if (Math.abs(u - 0.5) > hw) continue;
        let col = pk === "bud_petal" ? (v > 0.45 ? mixRgb(hexRgb("#366630"), hexRgb("#558540"), v) : mixRgb(hexRgb("#5496eb"), hexRgb("#96c5ff"), 1 - v * 2))
                : v > 0.72 ? mixRgb(hexRgb("#e8f0ff"), hexRgb("#fff2ad"), (v - 0.72) / 0.28)
                : v > 0.30 ? mixRgb(hexRgb("#62a8f7"), hexRgb("#b8dcff"), (v - 0.30) / 0.42)
                : mixRgb(hexRgb("#4f82e6"), hexRgb("#79b8ff"), v / 0.30);
        if (pk === "petal_inner") col = mixRgb(col, hexRgb("#ffffff"), 0.14);
        pb.set(x0+x, y0+y, col);
      }
    }
    const [gx, gy, gw, gh] = m.sheet.regions.stamen_gold;
    for (let y = 0; y < gh; y++) for (let x = 0; x < gw; x++) pb.set(gx+x, gy+y, y===0 ? hexRgb("#8cc2ff") : (x+y)%2 ? hexRgb("#ffcf1c") : hexRgb("#f0a80a"));
  } else {
    const [vx, vy, vw, vh] = m.sheet.regions.vine_stem;
    for (let y = 0; y < vh; y++) for (let x = 0; x < vw; x++) pb.set(vx+x, vy+y, (x+y)%2 ? hexRgb("#4d6e2a") : hexRgb("#698c39"));
    const [lx, ly, lw, lh] = m.sheet.regions.melon_leaf;
    for (let y = 0; y < lh; y++) for (let x = 0; x < lw; x++) {
      const dx = (x - 5.5)/5.5, dy = (y - 5.5)/5.5, r = Math.hypot(dx, dy), ang = Math.atan2(dy, dx), lobe = 0.74 + 0.24 * Math.cos(ang * 5);
      if (r > lobe) continue;
      const vein = Math.abs(Math.sin(ang * 2.5)) < 0.15 && r < 0.65;
      pb.set(lx+x, ly+y, vein ? hexRgb("#7aa844") : r > lobe - 0.18 ? hexRgb("#2e541f") : (x+y)%3===0 ? hexRgb("#44732b") : hexRgb("#598c35"));
    }
    const [fx, fy, fw, fh] = m.sheet.regions.yellow_flower;
    for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
      const dx = x - 3.5, dy = y - 3.5, r = Math.hypot(dx, dy), ang = Math.atan2(dy, dx);
      if (r < 1.2) pb.set(fx+x, fy+y, hexRgb("#e38b09"));
      else if (r < 2.6 + 1.0 * Math.cos(ang * 5)) pb.set(fx+x, fy+y, r > 2.5 ? hexRgb("#fff066") : hexRgb("#ffd21c"));
    }
    const [kx, ky, kw, kh] = m.sheet.regions.kiwano_rind, [sx, sy, sw, sh] = m.sheet.regions.kiwano_spike;
    const isRipe = stage === "ripe";
    for (let y = 0; y < kh; y++) for (let x = 0; x < kw; x++) {
      const mottle = ((x * 5 + y * 9) % 7 === 0);
      pb.set(kx+x, ky+y, isRipe ? (mottle ? hexRgb("#ffbd33") : (y < 2 ? hexRgb("#ffa61c") : hexRgb("#eb6c0e"))) : (mottle ? hexRgb("#8eb54e") : (y < 2 ? hexRgb("#6a9435") : hexRgb("#406923"))));
    }
    for (let y = 0; y < sh; y++) for (let x = 0; x < sw; x++) {
      pb.set(sx+x, sy+y, isRipe ? (y===0 ? hexRgb("#ffe680") : hexRgb("#ff961a")) : (y===0 ? hexRgb("#b8d975") : hexRgb("#5e8a30")));
    }
  }
  return pb;
}

function paintParticle(id) {
  const pb = new PixelBuf(16, 16), rng = makeRng(id.length * 913 + 17);
  const cols = id === "blue_nile_lotus" ? ["#1d4528","#285c30","#3d7539","#5aa8ff"].map(hexRgb)
             : id === "horned_melon" ? ["#2e541f","#44732b","#598c35","#7aa844"].map(hexRgb)
             : SPECIES[id].leaf.map(hexRgb);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) pb.set(x, y, cols[Math.floor(rng() * cols.length)]);
  return pb;
}

// ============================================================================
// CRISP 16x16 BERRY, FRUIT & SEED ITEM ICON PAINTERS (10 ITEMS!)
// ============================================================================
function paintItemIcons() {
  const icons = {};
  const mk = () => new PixelBuf(16, 16);

  // 1. natal_plum.png — Pair of plump glossy ruby-crimson Natal Plums on dark emerald sprig!
  {
    const p = mk();
    // Woody stem + glossy dark-emerald leaves at top
    const stem = hexRgb("#473a2f"), lD = hexRgb("#193e22"), lM = hexRgb("#2e6b3a"), lL = hexRgb("#4fa357");
    [[7,2],[8,2],[7,3],[8,4],[6,4]].forEach(([x,y]) => p.set(x,y,stem));
    [[3,3,lD],[4,2,lM],[5,2,lL],[6,3,lM],[4,3,lM],[5,3,lD],[9,2,lD],[10,2,lM],[11,3,lL],[12,3,lM],[10,3,lM],[9,3,lD]].forEach(([x,y,c]) => p.set(x,y,c));
    // Two glossy oval ruby-crimson plums (left higher, right lower)
    const drawPlum = (cx, cy, rx, ry) => {
      for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
        const dx = (x - cx) / rx, dy = (y - cy) / ry, r = Math.hypot(dx, dy);
        if (r > 1.0) continue;
        const spec = Math.hypot(dx + 0.35, dy + 0.35);
        const col = spec < 0.30 ? hexRgb("#ffd1d9") : spec < 0.65 ? hexRgb("#ff3d57") : r > 0.78 ? hexRgb("#750c1e") : hexRgb("#c41834");
        p.set(x, y, col);
      }
    };
    drawPlum(5.4, 8.8, 3.2, 3.9);
    drawPlum(10.3, 10.2, 3.2, 3.9);
    // Tiny green calyx caps
    p.set(5,5,lM); p.set(6,5,lD); p.set(10,6,lM); p.set(11,6,lD);
    icons.natal_plum = p;
  }

  // 2. natal_plum_seeds.png — Glossy dark-mahogany oval seeds + tiny crimson/green sprout
  {
    const p = mk();
    const drawSeed = (cx, cy, tilt) => {
      for (let dy = -3; dy <= 3; dy++) for (let dx = -2; dx <= 2; dx++) {
        const u = dx * Math.cos(tilt) + dy * Math.sin(tilt), v = -dx * Math.sin(tilt) + dy * Math.cos(tilt);
        if ((u*u)/2.4 + (v*v)/6.2 <= 1.0) {
          p.set(cx+dx, cy+dy, u < -0.3 && v < 0 ? hexRgb("#995c3d") : u > 0.5 ? hexRgb("#3b1c12") : hexRgb("#633320"));
        }
      }
    };
    drawSeed(5, 10, 0.35);
    drawSeed(10, 11, -0.45);
    drawSeed(8, 6, 0.15);
    // Tiny fresh emerald sprout peeking from top seed
    p.set(8, 3, hexRgb("#4fa357")); p.set(9, 2, hexRgb("#78c973")); p.set(7, 3, hexRgb("#2e6b3a"));
    icons.natal_plum_seeds = p;
  }

  // 3. kei_apple.png — Plump glowing golden-yellow velvety Kei Apple (mini-apricot w/ green calyx!)
  {
    const p = mk();
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const dx = (x - 7.8) / 5.1, dy = (y - 9.0) / 4.8, r = Math.hypot(dx, dy);
      if (r > 1.0) continue;
      const hi = Math.hypot(dx + 0.34, dy + 0.36);
      const blush = Math.hypot(dx - 0.35, dy - 0.10);
      let col = hi < 0.32 ? hexRgb("#fff7ad") : hi < 0.72 ? hexRgb("#ffd633") : r > 0.80 ? hexRgb("#a65a08") : hexRgb("#eb9c12");
      if (blush < 0.55 && hi > 0.45) col = mixRgb(col, hexRgb("#e86f15"), 0.42);
      p.set(x, y, col);
    }
    // Woody stem + crisp olive-green calyx leaf
    [[8,2],[8,3],[8,4]].forEach(([x,y]) => p.set(x,y,hexRgb("#5c5850")));
    [[6,4,hexRgb("#55722d")],[7,4,hexRgb("#6f8f3b")],[9,4,hexRgb("#6f8f3b")],[10,3,hexRgb("#8eb04e")],[11,3,hexRgb("#6f8f3b")],[10,4,hexRgb("#55722d")]].forEach(([x,y,c]) => p.set(x,y,c));
    icons.kei_apple = p;
  }

  // 4. kei_apple_seeds.png — Cluster of warm golden-tan teardrop Kei Apple seeds
  {
    const p = mk();
    const drawDrop = (cx, cy) => {
      for (let dy = -2; dy <= 2; dy++) for (let dx = -2; dx <= 2; dx++) {
        const w = dy < 0 ? 1.1 : 1.7;
        if (Math.abs(dx) <= w && Math.hypot(dx/w, dy/2.2) <= 1.0) {
          p.set(cx+dx, cy+dy, dx < 0 && dy <= 0 ? hexRgb("#f2dfb0") : dx > 0 ? hexRgb("#9c7b43") : hexRgb("#cfb072"));
        }
      }
    };
    drawDrop(5, 7); drawDrop(11, 7); drawDrop(8, 11); drawDrop(6, 12); drawDrop(10, 12);
    icons.kei_apple_seeds = p;
  }

  // 5. horned_melon.png — Unmistakable bright tangerine-orange spiky Kiwano!
  {
    const p = mk();
    // Main oval orange body
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const dx = (x - 7.8) / 5.2, dy = (y - 8.2) / 3.8, r = Math.hypot(dx, dy);
      if (r > 1.0) continue;
      const hi = Math.hypot(dx + 0.25, dy + 0.35);
      const col = hi < 0.45 ? hexRgb("#ffb829") : r > 0.78 ? hexRgb("#b84506") : hexRgb("#f0780e");
      p.set(x, y, col);
    }
    // Iconic pale-tipped blunt horns poking out cleanly attached all around!
    const horns = [[5,4],[8,3],[11,4],[3,6],[13,6],[2,9],[13,9],[5,11],[8,12],[11,11],[6,7],[10,8],[7,10]];
    for (const [hx, hy] of horns) {
      p.set(hx, hy, hexRgb("#ffe680"));
      if (hy < 12) p.set(hx, hy + 1, hexRgb("#ff9e1c"));
    }
    icons.horned_melon = p;
  }

  // 6. horned_melon_slice.png — Orange spiky rind wedge + glowing electric neon-lime jelly pulp!
  {
    const p = mk();
    for (let y = 3; y <= 14; y++) for (let x = 1; x <= 14; x++) {
      const dx = (x - 7.5) / 6.2, dy = (y - 5.2) / 7.8;
      if (dy < 0) continue;
      const r = Math.hypot(dx, dy);
      if (r > 1.0) continue;
      if (r > 0.80) {
        p.set(x, y, (x + y) % 3 === 0 ? hexRgb("#ffbd33") : hexRgb("#eb6c0e"));
      } else if (r > 0.70) {
        p.set(x, y, hexRgb("#d9e89b")); // thin pale inner rind
      } else {
        // Electric neon lime-green translucent jelly + pale seeds!
        const seed = (y === 7 && (x === 5 || x === 8 || x === 10)) || (y === 9 && (x === 6 || x === 9));
        p.set(x, y, seed ? hexRgb("#f2fad4") : ((x + y) % 2 === 0 ? hexRgb("#7ce62e") : hexRgb("#4ec41d")));
      }
    }
    // Spikes attached directly to the curved bottom orange rind
    [[2,9],[5,12],[8,13],[11,12],[13,9]].forEach(([x,y]) => p.set(x,y,hexRgb("#ffe680")));
    icons.horned_melon_slice = p;
  }

  // 7. horned_melon_seeds.png — Flat cream cucumber/melon seeds
  {
    const p = mk();
    const drawFlatSeed = (cx, cy) => {
      [[0,-2,"#fff7d9"],[-1,-1,"#fff7d9"],[0,-1,"#f0deb0"],[1,-1,"#d6be89"],[-1,0,"#f0deb0"],[0,0,"#e3cd98"],[1,0,"#bda26c"],[0,1,"#bda26c"]].forEach(([dx,dy,h]) => p.set(cx+dx, cy+dy, hexRgb(h)));
    };
    drawFlatSeed(5, 6); drawFlatSeed(10, 6); drawFlatSeed(7, 10); drawFlatSeed(11, 11); drawFlatSeed(4, 12);
    icons.horned_melon_seeds = p;
  }

  // 8. woodland_bush_seeds.png — Papery golden-tan winged woodland seeds + olive-brown nutlets
  {
    const p = mk();
    // 2 cute winged samara seeds + tiny green leaflet
    const wing = (cx, cy) => {
      for (let dy = -3; dy <= 3; dy++) for (let dx = -2; dx <= 2; dx++) {
        if (Math.hypot(dx / 2.1, dy / 3.2) <= 1.0) {
          p.set(cx+dx, cy+dy, Math.abs(dx) < 0.7 ? hexRgb("#7d4f24") : dx < 0 ? hexRgb("#ebd07a") : hexRgb("#c49641"));
        }
      }
    };
    wing(6, 7); wing(10, 10);
    p.set(5, 3, hexRgb("#569139")); p.set(6, 3, hexRgb("#74b04b")); p.set(7, 4, hexRgb("#3d732b"));
    icons.woodland_bush_seeds = p;
  }

  // 9. popcorn_cassia_seeds.png — Dark chocolate curved legume pod cracked open w/ shiny olive-gold seeds
  {
    const p = mk();
    for (let t = 0; t <= 12; t++) {
      const x = Math.round(3 + t * 0.8), y = Math.round(12 - t * 0.72 + Math.sin(t * 0.35) * 1.4);
      p.set(x, y, hexRgb("#3b291c")); p.set(x+1, y, hexRgb("#5c402b")); p.set(x, y+1, hexRgb("#241911"));
    }
    // 3 shiny amber-gold cassia seeds spilling out!
    [[7,9],[10,11],[12,9]].forEach(([x,y]) => {
      p.set(x, y, hexRgb("#f2c138")); p.set(x+1, y, hexRgb("#bd8a1e")); p.set(x, y+1, hexRgb("#8c6212"));
    });
    icons.popcorn_cassia_seeds = p;
  }

  // 10. blue_nile_lotus_rhizome.png — Warm tan lotus rhizome sprouting emerald pad + sky-blue bud!
  {
    const p = mk();
    // Knobby tan aquatic rhizome at bottom
    for (let y = 9; y <= 13; y++) for (let x = 3; x <= 12; x++) {
      const r = Math.hypot((x - 7.5) / 4.8, (y - 11.2) / 2.2);
      if (r <= 1.0) p.set(x, y, y < 11 ? hexRgb("#c2a072") : r > 0.78 ? hexRgb("#6b5134") : hexRgb("#99774d"));
    }
    // Sprouting emerald shoot (welded into rhizome at y=9) + sky-blue lotus bud!
    [[7,9],[7,8],[7,7],[8,7],[8,6],[9,6]].forEach(([x,y]) => p.set(x,y,hexRgb("#3d7539")));
    [[4,7],[5,7],[5,8],[6,8]].forEach(([x,y]) => p.set(x,y,hexRgb("#285c30")));
    [[9,5,"#5496eb"],[10,5,"#79b8ff"],[9,4,"#79b8ff"],[10,4,"#b8dcff"],[10,3,"#5496eb"]].forEach(([x,y,h]) => p.set(x,y,hexRgb(h)));
    icons.blue_nile_lotus_rhizome = p;
  }

  return icons;
}

// ============================================================================
// MINECRAFT 1.21.1 NEOFORGE COMPOSITE EXPORTER + FULL ON-DISK VERIFIER
// ============================================================================
function elementToJson(m, e, idx) {
  const facesOut = {};
  for (const [fn, how] of Object.entries(e.faces)) {
    let uv;
    if (how.kind === "region") uv = m.sheet.uv(how.key, how.c0, how.r0, how.c1, how.r1);
    else if (how.kind === "full") uv = m.sheet.fullUv(how.key);
    else if (how.kind === "tile") {
      const w = Math.min(16, Math.abs(dot(sub(e.hi, e.lo), (fn==="east"||fn==="west")?[0,0,1]:[1,0,0])));
      const h = Math.min(16, Math.abs(dot(sub(e.hi, e.lo), (fn==="up"||fn==="down")?[0,0,1]:[0,1,0])));
      const rng = makeRng(idx * 13 + FACES.indexOf(fn));
      const ou = Math.floor(rng() * Math.max(0, 16 - w) * 4) / 4;
      const ov = Math.floor(rng() * Math.max(0, 16 - h) * 4) / 4;
      uv = m.sheet.uv(how.key, ou, ov, ou + w, ov + h);
    } else uv = m.sheet.uv(how.key, 0, 0, 2, 2);
    if (how.flipU) uv = [uv[2], uv[1], uv[0], uv[3]];
    if (how.flipV) uv = [uv[0], uv[3], uv[2], uv[1]];
    const fObj = { uv: uv.map((v) => clamp(r4(v), 0, 16)), texture: "#sheet" };
    if (how.rot) fObj.rotation = how.rot;
    facesOut[fn] = fObj;
  }
  const obj = {
    from: [r4(e.lo[0] + 8), r4(e.lo[1]), r4(e.lo[2] + 8)],
    to:   [r4(e.hi[0] + 8), r4(e.hi[1]), r4(e.hi[2] + 8)],
    faces: facesOut,
  };
  if (e.rot) {
    obj.rotation = {
      origin: [r4(e.rot.origin[0] + 8), r4(e.rot.origin[1]), r4(e.rot.origin[2] + 8)],
      axis: e.rot.axis,
      angle: e.rot.angle,
    };
  }
  return obj;
}

// Every part carries the see-through mark itself: a composite model draws each part with the part's own render type
// (its root's is not passed down), so a part without one is drawn solid and its cut-out sprays become flat sheets
// (2026-12-08, the user's in-game pictures). "cutout" as the raisin bush and Minecraft's own flowers.
const RENDER_TYPE = "minecraft:cutout";
// The root switches Minecraft's corner shading off: a composite model is shaded as its root says (its parts' own setting
// is not read), and the shading, worked out for one block, goes nearly black on parts reaching a block or two past it
// (2026-12-08, the bushes' and lion's ear's black tops in the game). As the raisin bush's root.
function writeCompositeParts(modDir, fdir, speciesId, modelPrefix, m, sheetTexRef) {
  // Group elements by part yaw
  const byYaw = new Map();
  m.elements.forEach((e, idx) => {
    const y = e.part || 0;
    if (!byYaw.has(y)) byYaw.set(y, []);
    byYaw.get(y).push(elementToJson(m, e, idx));
  });
  const partMeta = [];
  let pi = 0;
  for (const [yaw, els] of [...byYaw.entries()].sort((a, b) => a[0] - b[0])) {
    const pname = `${modelPrefix}_p${pi}`;
    const pJson = { render_type: RENDER_TYPE, ambientocclusion: false, textures: { sheet: sheetTexRef }, elements: els };
    fs.writeFileSync(path.join(fdir, `${pname}.json`), JSON.stringify(pJson));
    partMeta.push({ idx: pi, pname, yaw });
    pi++;
  }
  return partMeta;
}

function writeCompositeRoot(modDir, speciesId, rootName, formIdx, partMeta, sheetTexRef) {
  const children = {};
  for (const pm of partMeta) {
    const child = {
      parent: `antcolonies:block/${speciesId}/f${formIdx}/${pm.pname}`,
      textures: { sheet: sheetTexRef },
    };
    if (pm.yaw !== 0) {
      child.transform = { origin: "center", rotation: { y: pm.yaw } };
    }
    children[`p${pm.idx}`] = child;
  }
  const rootJson = {
    loader: "neoforge:composite",
    render_type: RENDER_TYPE,
    ambientocclusion: false,
    textures: { particle: `antcolonies:block/${speciesId}/particle` },
    children,
  };
  fs.writeFileSync(path.join(modDir, `${rootName}.json`), JSON.stringify(rootJson, null, 2));
}

function exportGame() {
  const facings = [["north", 0], ["east", 90], ["south", 180], ["west", 270]];
  const bsDir = path.join(ASSETS, "blockstates");
  const itemTexDir = path.join(ASSETS, "textures/item");
  const itemModDir = path.join(ASSETS, "models/item");
  fs.mkdirSync(bsDir, { recursive: true });
  fs.mkdirSync(itemTexDir, { recursive: true });
  fs.mkdirSync(itemModDir, { recursive: true });

  // 1. Export all 10 crisp 16x16 berry, fruit & seed item textures + item models!
  const icons = paintItemIcons();
  for (const [name, pb] of Object.entries(icons)) {
    pb.savePng(path.join(itemTexDir, `${name}.png`));
    fs.writeFileSync(path.join(itemModDir, `${name}.json`), JSON.stringify({
      parent: "minecraft:item/generated",
      textures: { layer0: `antcolonies:item/${name}` },
    }, null, 2));
  }

  // 2. Export all 6 plant species (3 forms x all stages + young/sprout + guards + data JSONs!)
  for (const sp of Object.values(SPECIES)) {
    const id = sp.id;
    const texDir = path.join(ASSETS, "textures/block", id);
    const modDir = path.join(ASSETS, "models/block", id);
    const dataDir = path.join(DATA, id);
    if (fs.existsSync(modDir)) fs.rmSync(modDir, { recursive: true, force: true });
    if (fs.existsSync(texDir)) fs.rmSync(texDir, { recursive: true, force: true });
    if (fs.existsSync(dataDir)) fs.rmSync(dataDir, { recursive: true, force: true });
    fs.mkdirSync(texDir, { recursive: true });
    fs.mkdirSync(modDir, { recursive: true });
    fs.mkdirSync(dataDir, { recursive: true });

    paintParticle(id).savePng(path.join(texDir, "particle.png"));

    // Every plant here has guard blocks (the lotus on the water round it, the melon round its vine), so every one gets its
    // guard's model and block state (2026-12-08: the lotus's and melon's had been added by hand and a rerun deleted them).
    fs.writeFileSync(path.join(modDir, "guard.json"), JSON.stringify({ textures: { particle: `antcolonies:block/${id}/particle` } }, null, 2));
    fs.writeFileSync(path.join(bsDir, `${id}_guard.json`), JSON.stringify({ variants: { "": { model: `antcolonies:block/${id}/guard` } } }, null, 2));

    for (let f = 0; f < 3; f++) {
      const fdir = path.join(modDir, `f${f}`);
      fs.mkdirSync(fdir, { recursive: true });
      const seed = sp.seeds[f];

      const outlines = {}, flowerPerches = {}, fruitPerches = {}, padPerches = {};
      let guards = new Set(), climbs = [], hides = [], fallen = [];

      // Shared geometry optimization for bushes whose stages only swap texture sheets
      const sharedGeo = (id === "woodland_bush" || id === "natal_plum" || id === "kei_apple");
      let sharedModel = null, sharedParts = null;

      if (sharedGeo) {
        sharedModel = buildPlant(id, sp.stages[0], seed);
        sharedParts = writeCompositeParts(modDir, fdir, id, `grown_${f}`, sharedModel, `antcolonies:block/${id}/grown_${f}_${sp.stages[0]}`);
        climbs = sharedModel.climbingLines.map((ln) => ln.map((p) => p.map(r3)));
        hides = sharedModel.interiorHides.map((p) => p.map(r3));
        fallen = sharedModel.fallen.map((p) => p.map(r3));
        for (const g of sharedModel.guardCells()) guards.add(g.join(","));
      }

      for (const st of sp.stages) {
        const m = sharedGeo ? sharedModel : buildPlant(id, st, seed);
        const sheetName = `grown_${f}_${st}`;
        const sheetRef = `antcolonies:block/${id}/${sheetName}`;
        paintSheet(m, id, st).savePng(path.join(texDir, `${sheetName}.png`));

        const parts = sharedGeo ? sharedParts : writeCompositeParts(modDir, fdir, id, sheetName, m, sheetRef);
        writeCompositeRoot(modDir, id, sheetName, f, parts, sheetRef);

        outlines[st] = m.outline();
        flowerPerches[st] = (st === "flowers" || st === "flowering" || st === "open") ? m.flowerPerches.map((p) => p.map(r3)) : [];
        fruitPerches[st] = (st === "ripe" || st === "ripe_half" || st === "unripe") ? m.fruitPerches.map((p) => p.map(r3)) : [];
        if (m.padPerches.length) padPerches[st] = m.padPerches.map((p) => p.map(r3));
        if (!sharedGeo) {
          for (const g of m.guardCells()) guards.add(g.join(","));
          if (m.climbingLines.length && !climbs.length) climbs = m.climbingLines.map((ln) => ln.map((p) => p.map(r3)));
          if (m.interiorHides.length && !hides.length) hides = m.interiorHides.map((p) => p.map(r3));
        }
      }

      const gdata = {
        outlines,
        guards: [...guards].map((s) => s.split(",").map(Number)).sort((a,b) => a[1]-b[1]||a[0]-b[0]||a[2]-b[2]),
        climbs, hides, flower_perches: flowerPerches, fruit_perches: fruitPerches,
      };
      if (Object.keys(padPerches).length) gdata.pad_perches = padPerches;
      if (fallen.length) gdata.fallen = fallen;
      fs.writeFileSync(path.join(dataDir, `grown_${f}.json`), JSON.stringify(gdata, null, 2));

      // Young & sprout variants for all 4 dense woodland bushes!
      if (sp.isBush) {
        for (const sz of ["young", "sprout"]) {
          const sm = buildBushSmall(id, sz, seed + (sz === "young" ? 17 : 31));
          const sname = `${sz}_${f}`;
          const sref = `antcolonies:block/${id}/${sname}`;
          paintSheet(sm, id, "leafy").savePng(path.join(texDir, `${sname}.png`));
          const sparts = writeCompositeParts(modDir, fdir, id, sname, sm, sref);
          writeCompositeRoot(modDir, id, sname, f, sparts, sref);
          fs.writeFileSync(path.join(dataDir, `${sname}.json`), JSON.stringify({ outlines: { leafy: sm.outline() }, guards: [] }, null, 2));
        }
      }
    }

    // Write blockstate JSONs (3 forms x 4 facings x all stages)
    const variants = {};
    for (let f = 0; f < 3; f++) {
      for (const [fname, fy] of facings) {
        for (const st of sp.stages) {
          const v = { model: `antcolonies:block/${id}/grown_${f}_${st}` };
          if (fy) v.y = fy;
          variants[`facing=${fname},shape=${f},stage=${st}`] = v;
        }
      }
    }
    fs.writeFileSync(path.join(bsDir, `${id}.json`), JSON.stringify({ variants }, null, 2));

    if (sp.isBush) {
      for (const sz of ["young", "sprout"]) {
        const sv = {};
        for (let f = 0; f < 3; f++) for (const [fname, fy] of facings) {
          const v = { model: `antcolonies:block/${id}/${sz}_${f}` };
          if (fy) v.y = fy;
          sv[`facing=${fname},shape=${f}`] = v;
        }
        fs.writeFileSync(path.join(bsDir, `${id}_${sz}.json`), JSON.stringify({ variants: sv }, null, 2));
      }
    }
  }
}

// Exhaustive On-Disk Verification (mirrors Minecraft 1.21.1 + LilyModelsTest + RaisinBushModelsTest)
function verifyExported() {
  const errors = [];
  let rootCount = 0, partCount = 0, elemCount = 0, pngCount = 0, itemCount = 0, bsCount = 0;

  const checkPng = (relPath, expect16 = false) => {
    const full = path.join(ASSETS, "textures", `${relPath.replace("antcolonies:", "")}.png`);
    if (!fs.existsSync(full)) { errors.push(`missing_png:${relPath}`); return; }
    const buf = fs.readFileSync(full);
    if (buf.length < 24 || buf.readUInt32BE(0) !== 0x89504e47) { errors.push(`bad_png_sig:${relPath}`); return; }
    const w = buf.readUInt32BE(16), h = buf.readUInt32BE(20);
    if (w % 16 !== 0 || h % 16 !== 0) errors.push(`non_mult16_png:${relPath}(${w}x${h})`);
    if (expect16 && (w !== 16 || h !== 16)) errors.push(`item_not_16x16:${relPath}(${w}x${h})`);
    pngCount++;
  };

  // Verify 10 item models + 16x16 PNGs
  const expectedItems = [
    "natal_plum", "natal_plum_seeds", "kei_apple", "kei_apple_seeds",
    "horned_melon", "horned_melon_slice", "horned_melon_seeds",
    "woodland_bush_seeds", "popcorn_cassia_seeds", "blue_nile_lotus_rhizome",
  ];
  for (const it of expectedItems) {
    const mp = path.join(ASSETS, "models/item", `${it}.json`);
    if (!fs.existsSync(mp)) { errors.push(`missing_item_model:${it}`); continue; }
    const j = JSON.parse(fs.readFileSync(mp, "utf8"));
    checkPng(j.textures.layer0, true);
    itemCount++;
  }

  // Verify all 6 species blockstates, composites, parts, elements, PNGs & data JSONs
  const checkedParts = new Set();
  for (const sp of Object.values(SPECIES)) {
    const bsList = sp.isBush ? [`${sp.id}.json`, `${sp.id}_young.json`, `${sp.id}_sprout.json`, `${sp.id}_guard.json`] : [`${sp.id}.json`];
    for (const bsf of bsList) {
      const bp = path.join(ASSETS, "blockstates", bsf);
      if (!fs.existsSync(bp)) { errors.push(`missing_bs:${bsf}`); continue; }
      bsCount++;
      const bs = JSON.parse(fs.readFileSync(bp, "utf8"));
      const seenModels = new Set();
      for (const v of Object.values(bs.variants)) {
        if (seenModels.has(v.model)) continue;
        seenModels.add(v.model);
        const mp = path.join(ASSETS, "models", `${v.model.replace("antcolonies:", "")}.json`);
        if (!fs.existsSync(mp)) { errors.push(`missing_model:${v.model}`); continue; }
        const mj = JSON.parse(fs.readFileSync(mp, "utf8"));
        if (mj.loader === "neoforge:composite") {
          rootCount++;
          if (mj.render_type !== RENDER_TYPE) errors.push(`bad_render_type:${v.model}`);
          if (mj.ambientocclusion !== false) errors.push(`corner_shading_on:${v.model}`);
          checkPng(mj.textures.particle);
          for (const ch of Object.values(mj.children)) {
            checkPng(ch.textures.sheet);
            const pp = path.join(ASSETS, "models", `${ch.parent.replace("antcolonies:", "")}.json`);
            if (!fs.existsSync(pp)) { errors.push(`missing_part:${ch.parent}`); continue; }
            if (!checkedParts.has(pp)) {
              checkedParts.add(pp);
              partCount++;
              const pj = JSON.parse(fs.readFileSync(pp, "utf8"));
              if (pj.render_type !== RENDER_TYPE) errors.push(`part_not_see_through:${ch.parent}`);
              for (const el of pj.elements) {
                elemCount++;
                for (let i = 0; i < 3; i++) {
                  if (el.from[i] < -16.01 || el.from[i] > 32.01 || el.to[i] < -16.01 || el.to[i] > 32.01) errors.push(`oob:${ch.parent}`);
                }
                if (el.rotation && !ANGLES.includes(el.rotation.angle)) errors.push(`bad_ang:${ch.parent}`);
                for (const fd of Object.values(el.faces)) {
                  if (fd.uv.some((u) => u < -0.001 || u > 16.001)) errors.push(`bad_uv:${ch.parent}`);
                }
              }
            }
          }
        }
      }
    }
    // Check spatial data JSONs
    for (let f = 0; f < 3; f++) {
      const dp = path.join(DATA, sp.id, `grown_${f}.json`);
      if (!fs.existsSync(dp)) errors.push(`missing_data:${sp.id}/grown_${f}`);
    }
  }

  console.log(`\n=== FULL ON-DISK EXPORT VERIFICATION ===`);
  console.log(`  Blockstates:     ${bsCount}`);
  console.log(`  Composite roots: ${rootCount}`);
  console.log(`  Child parts:     ${partCount}`);
  console.log(`  Elements:        ${elemCount}`);
  console.log(`  Item models/PNG: ${itemCount} (all 16x16)`);
  console.log(`  PNG checks:      ${pngCount}`);
  console.log(`  Errors:          ${errors.length}`);
  if (errors.length) console.log(`  Sample errors:   ${errors.slice(0, 8).join(", ")}`);
  console.log(`RESULT: ${errors.length === 0 ? "PASS (0 errors)" : "FAIL"}`);
  return errors.length === 0;
}

if (require.main === module) {
  const cmd = process.argv[2] || "verify";
  if (cmd === "verify") {
    let allOk = true;
    for (const sp of Object.values(SPECIES)) {
      for (const st of sp.stages) {
        const m = buildPlant(sp.id, st, sp.seeds[0]);
        const a = m.audit();
        if (!a.legal) allOk = false;
        console.log(`  ${sp.id.padEnd(16)} ${st.padEnd(10)} h=${a.tall.toFixed(2)}b w=${a.wide.toFixed(2)}b faces=${String(a.faces).padStart(3)} [${a.legal ? "PASS" : "FAIL"}]`);
      }
    }
    process.exit(allOk ? 0 : 1);
  } else if (cmd === "game") {
    exportGame();
    const ok = verifyExported();
    process.exit(ok ? 0 : 1);
  }
}
