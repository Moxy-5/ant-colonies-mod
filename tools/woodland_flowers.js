#!/usr/bin/env node
/**
 * Woodland Flowers Pack V2 — High-Detail 3D Sculpted Savanna Woodland Wildflowers
 * (Savanna Lilies V2.2+ / Plant Maker Engine Craft, 100% Minecraft 1.21.1 Legal).
 *
 * V2 Remake (User feedback: keep stems & fruits, remake all 4 flowers with much higher
 * botanical detail and true 3D sculptural volume!):
 *   1. sodom_apple   — Sodom Apple (Solanum incanum): cupped 5-petal ruffled royal-violet
 *                      star-bowl (24x32 petals w/ white pleated V-folds, dark veining & star
 *                      throat) + sculpted crossed botanical canary-gold anther cone & emerald
 *                      pistil (zero blocky cubes!) + glossy 3D yellow apples
 *   2. lions_ear     — Lion's Ear / Wild Dagga (Leonotis leonurus): lush 12-hood 2-tier
 *                      3D fiery tangerine curved 2-lipped velvet blossom crowns (20x32 hoods
 *                      w/ ivory velvet hair fringe, lower lip & peeking stamens) bursting
 *                      from spiky octagonal emerald calyx baskets
 *   3. sun_daisy     — African Sun Daisy / Barberton Daisy (Gerbera jamesonii): dense
 *                      zero-gap 16-ray 2-tier 3D coral-magenta sunbursts (16x32 fluted rays)
 *                      + painted circular Fibonacci golden-halo & espresso disc dome (zero
 *                      square block eyes!) + raised pollen fringe + scaly sepal cup
 *   4. african_lily  — African Lily / Agapanthus (Agapanthus africanus): lush 14-floret
 *                      spherical 3D cobalt-sapphire fireworks umbel globes where EVERY floret
 *                      has a curved pedicel + flared trumpet bell (20x32) capped with a true
 *                      3D 6-petal facing star-mouth rosette (18x18) + protruding gold anthers!
 *
 * Usage:
 *   node tools/woodland_flowers.js stage1 [out.json]
 */
"use strict";

const fs = require("fs");
const path = require("path");
const zlib = require("zlib");

const PART_STEP = 6.0;
const GRID = 4;
const SS = 4;
const NEED = 7;
const LEGAL_ANGLES = [-45.0, -22.5, 0.0, 22.5, 45.0];
const FACES = ["north", "south", "east", "west", "up", "down"];

const CORNERS = {
  north: [[1, 1, 0], [1, 0, 0], [0, 0, 0], [0, 1, 0]],
  south: [[0, 1, 1], [0, 0, 1], [1, 0, 1], [1, 1, 1]],
  west:  [[0, 1, 0], [0, 0, 0], [0, 0, 1], [0, 1, 1]],
  east:  [[1, 1, 1], [1, 0, 1], [1, 0, 0], [1, 1, 0]],
  up:    [[0, 1, 0], [0, 1, 1], [1, 1, 1], [1, 1, 0]],
  down:  [[0, 0, 1], [0, 0, 0], [1, 0, 0], [1, 0, 1]],
};
const FACE_OF = {
  "1,0,0": "east", "-1,0,0": "west",
  "0,1,0": "up", "0,-1,0": "down",
  "0,0,1": "south", "0,0,-1": "north",
};

const SPECIES = ["sodom_apple", "lions_ear", "sun_daisy", "african_lily"];

function makeRng(seed) {
  let s = seed >>> 0;
  return () => {
    s = (s + 0x6d2b79f5) >>> 0;
    let t = Math.imul(s ^ (s >>> 15), 1 | s);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const clamp = (v, a = 0, b = 1) => (v < a ? a : v > b ? b : v);
const smooth = (e0, e1, x) => { const t = clamp((x - e0) / (e1 - e0)); return t * t * (3 - 2 * t); };
const rgb = (h) => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
const mix = (a, b, t) => { const k = clamp(t); return [a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k]; };
const dim = (c, k) => [clamp(c[0] * k, 0, 255), clamp(c[1] * k, 0, 255), clamp(c[2] * k, 0, 255)];
const add = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const mul = (a, k) => [a[0] * k, a[1] * k, a[2] * k];
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const neg = (a) => [-a[0], -a[1], -a[2]];
const norm = (a) => Math.sqrt(dot(a, a));
const unit = (a) => { const n = norm(a); return n > 1e-9 ? [a[0] / n, a[1] / n, a[2] / n] : [0, 1, 0]; };
const r3 = (v) => v.map((x) => Math.round(x * 1000) / 1000);
const r4 = (x) => Math.round(x * 10000) / 10000;

function turnVec(v, axis, deg) {
  const r = (deg * Math.PI) / 180, c = Math.cos(r), s = Math.sin(r);
  const [x, y, z] = v;
  if (axis === "x") return [x, y * c - z * s, y * s + z * c];
  if (axis === "y") return [x * c + z * s, y, -x * s + z * c];
  return [x * c - y * s, x * s + y * c, z];
}
const turned = (p, rot) => (rot ? add(rot.origin, turnVec(sub(p, rot.origin), rot.axis, rot.angle)) : p);
const inPart = (p, deg) => (Math.abs(deg) > 1e-6 ? turnVec(p, "y", deg) : p);
function quantPart(deg) {
  let d = ((deg % 360) + 360) % 360;
  let q = Math.round(d / PART_STEP) * PART_STEP;
  return Math.abs(q - 360) < 1e-6 ? 0.0 : r4(q);
}
function snapAngle(deg) {
  let best = LEGAL_ANGLES[0];
  for (const a of LEGAL_ANGLES) if (Math.abs(a - deg) < Math.abs(best - deg)) best = a;
  return best;
}

// ---- Zero-Dependency PNG Encoder ----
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
  const tb = Buffer.from(type, "ascii"), crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(Buffer.concat([tb, data])), 0);
  return Buffer.concat([len, tb, data, crc]);
}
function encodePng(w, h, rgba) {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) {
    raw[y * (w * 4 + 1)] = 0;
    rgba.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4);
  ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]), pngChunk("IHDR", ihdr), pngChunk("IDAT", zlib.deflateSync(raw, { level: 9 })), pngChunk("IEND", Buffer.alloc(0))]);
}

// ---- Rich Botanical High-Contrast Palettes ----
const PAL = Object.fromEntries(Object.entries({
  // 1. Sodom Apple (Solanum incanum)
  sa_velvet:    "#320b66",
  sa_deep:      "#52189e",
  sa_royal:     "#792ee0",
  sa_bright:    "#a560ff",
  sa_lilac:     "#d8b8ff",
  sa_rib_white: "#f7efff",
  sa_vein_dk:   "#42117d",
  sa_base_lime: "#6ea838",
  sa_base_dk:   "#385e1c",
  sa_back_dk:   "#592b96",
  sa_back_mid:  "#7d4bc2",
  sa_back_hi:   "#a87ee6",
  sa_gold_hi:   "#fff570",
  sa_gold:      "#ffd014",
  sa_gold_warm: "#eb9c08",
  sa_gold_dk:   "#9e5c02",
  sa_pistil:    "#b8f078",
  sa_pistil_dk: "#4e8a28",
  sa_leaf_dk:   "#1d4222",
  sa_leaf_mid:  "#336634",
  sa_leaf_hi:   "#528a48",
  sa_leaf_vein: "#9ec282",
  sa_calyx:     "#3b6928",
  sa_calyx_dk:  "#203d16",
  sa_calyx_hi:  "#6b9c43",

  // 2. Lion's Ear (Leonotis leonurus)
  le_throat:    "#fff099",
  le_gold:      "#ffc426",
  le_apricot:   "#ff8c14",
  le_tangerine: "#ff5508",
  le_scarlet:   "#de2b04",
  le_rust:      "#941702",
  le_deep:      "#5c0d02",
  le_fuzz:      "#fff2d6",
  le_stamen:    "#fff8cc",
  le_calyx_hi:  "#72a83c",
  le_calyx_mid: "#447523",
  le_calyx_dk:  "#254512",
  le_calyx_tip: "#ad883b",
  le_seed_hi:   "#bd9146",
  le_seed_dk:   "#4a2f12",
  le_leaf_dk:   "#1c4a1d",
  le_leaf_mid:  "#377529",
  le_leaf_hi:   "#63a63c",
  le_leaf_rib:  "#a8d968",

  // 3. African Sun Daisy (Gerbera jamesonii)
  sd_ruby:      "#99083d",
  sd_magenta:   "#df145c",
  sd_coral:     "#ff386e",
  sd_sunset:    "#ff6e8a",
  sd_peach:     "#ffa47a",
  sd_gold:      "#ffda42",
  sd_cream:     "#fff4c2",
  sd_back_dk:   "#c94769",
  sd_back_mid:  "#f2859c",
  sd_back_hi:   "#ffc2ce",
  sd_eye_black: "#210c08",
  sd_eye_dk:    "#3d1810",
  sd_eye_warm:  "#6e3019",
  sd_eye_amber: "#e88f14",
  sd_eye_gold:  "#ffda33",
  sd_eye_hi:    "#fff799",
  sd_leaf_dk:   "#143b1a",
  sd_leaf_mid:  "#245c27",
  sd_leaf_hi:   "#468736",
  sd_leaf_rib:  "#9bd173",
  sd_puff_hi:   "#fffdf5",
  sd_puff_dk:   "#b8a88a",

  // 4. African Lily / Agapanthus (Agapanthus africanus)
  al_deep:      "#151f82",
  al_indigo:    "#2638c7",
  al_cobalt:    "#3d64ff",
  al_peri:      "#7094ff",
  al_sky:       "#a8c5ff",
  al_ice:       "#e6f0ff",
  al_white:     "#ffffff",
  al_anther:    "#ffe659",
  al_anther_dk: "#d99e14",
  al_ped_dk:    "#224d36",
  al_ped_mid:   "#387852",
  al_ped_tint:  "#3b5299",
  al_spathe_hi: "#8cb886",
  al_spathe_dk: "#2a4d31",
  al_leaf_dk:   "#133d29",
  al_leaf_mid:  "#236341",
  al_leaf_hi:   "#3f8f5c",
  al_leaf_rib:  "#7ac289",
}).map(([k, v]) => [k, rgb(v)]));

const TILES = {
  sa_stem:  ["#486932", "#5d8241", "#334d22", "#759454"],
  sa_apple: ["#f7c51e", "#ffe347", "#cc8f0a", "#ffea6e"],
  le_stem:  ["#3c7026", "#508a34", "#294f19", "#65a144"],
  le_calyx: ["#457524", "#609434", "#2b4d16", "#997c38"],
  le_seed:  ["#825a27", "#a87c3c", "#543816", "#bd9552"],
  sd_stem:  ["#4d7d2e", "#63963c", "#35591e", "#7eb052"],
  sd_puff:  ["#efe6d2", "#fffdf5", "#c4b496", "#ffffff"],
  al_stem:  ["#2b6944", "#3d8557", "#1c4a2e", "#529e6c"],
  al_hub:   ["#356948", "#508a62", "#20452e", "#6da67c"],
  al_pod:   ["#598a38", "#7cb04f", "#395e22", "#96c468"],
};

class PixelImg {
  constructor(w, h) { this.w = w; this.h = h; this.data = Buffer.alloc(w * h * 4, 0); }
  set(x, y, r, g, b, a = 255) {
    const i = (y * this.w + x) * 4;
    this.data[i] = clamp(Math.round(r), 0, 255);
    this.data[i + 1] = clamp(Math.round(g), 0, 255);
    this.data[i + 2] = clamp(Math.round(b), 0, 255);
    this.data[i + 3] = clamp(Math.round(a), 0, 255);
  }
  paste(src, ox, oy) {
    for (let y = 0; y < src.h; y++) for (let x = 0; x < src.w; x++) {
      const si = (y * src.w + x) * 4, di = ((oy + y) * this.w + (ox + x)) * 4;
      this.data[di] = src.data[si]; this.data[di+1] = src.data[si+1]; this.data[di+2] = src.data[si+2]; this.data[di+3] = src.data[si+3];
    }
  }
  bleed(passes = GRID) {
    const w = this.w, h = this.h, d = this.data, known = new Uint8Array(w * h);
    for (let i = 0; i < w * h; i++) if (d[i*4+3] > 0) known[i] = 1;
    for (let p = 0; p < passes; p++) {
      const upd = [];
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
        const idx = y * w + x; if (known[idx]) continue;
        let sr = 0, sg = 0, sb = 0, cnt = 0;
        for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) {
          if (!dx && !dy) continue;
          const nx = x + dx, ny = y + dy;
          if (nx >= 0 && nx < w && ny >= 0 && ny < h && known[ny*w+nx]) {
            const ni = (ny*w+nx)*4; sr += d[ni]; sg += d[ni+1]; sb += d[ni+2]; cnt++;
          }
        }
        if (cnt) upd.push([idx, Math.round(sr/cnt), Math.round(sg/cnt), Math.round(sb/cnt)]);
      }
      for (const [idx, r, g, b] of upd) { d[idx*4]=r; d[idx*4+1]=g; d[idx*4+2]=b; d[idx*4+3]=0; known[idx]=1; }
    }
    return this;
  }
  toPng() { return encodePng(this.w, this.h, this.data); }
}

function paintSS(w, h, fn) {
  const img = new PixelImg(w, h);
  for (let ty = 0; ty < h; ty++) for (let tx = 0; tx < w; tx++) {
    let sr = 0, sg = 0, sb = 0, cnt = 0;
    for (let j = 0; j < SS; j++) {
      const y = ty + (j + 0.5) / SS;
      for (let i = 0; i < SS; i++) {
        const c = fn(tx + (i + 0.5) / SS, y);
        if (c) { sr += c[0]; sg += c[1]; sb += c[2]; cnt++; }
      }
    }
    if (cnt >= NEED) img.set(tx, ty, sr/cnt, sg/cnt, sb/cnt, 255);
  }
  return img;
}

function paintTile(name, seed = 1) {
  const [base, hi, dark, accent] = TILES[name].map(rgb), rng = makeRng(seed), img = new PixelImg(16, 16);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    let c;
    if (name === "sa_apple") {
      const d = Math.hypot((x - 5.5) / 8, (y - 5.5) / 8);
      c = mix(hi, base, smooth(0.15, 0.75, d));
      if (d > 0.78) c = mix(c, dark, smooth(0.78, 1.15, d) * 0.7);
      if (d < 0.28) c = mix(c, accent, 0.65);
    } else if (name === "le_calyx") {
      // Spiky ribbed calyx skin with tiny bronze spine tips
      const rib = 0.5 + 0.5 * Math.sin(x * 1.6);
      c = mix(dark, hi, rib * 0.75 + 0.15);
      if ((x + y * 3) % 7 === 0) c = mix(c, accent, 0.55);
    } else {
      const t = 0.5 + 0.25 * Math.sin((x + (rng() - 0.5) * 0.6) * 0.9) + (rng() - 0.5) * 0.36;
      c = mix(dark, hi, clamp(t));
      if (x % 5 === 0 && rng() < 0.35) c = mix(c, accent, 0.45);
      if (y % 6 === 0 && rng() < 0.25) c = mix(c, dark, 0.30);
    }
    img.set(x, y, c[0], c[1], c[2], 255);
  }
  return img;
}

// ==============================================================================
// 1. SODOM APPLE V2 PAINTERS (24x32 Ruffled Pleated Petals + Botanical Anther Cone!)
// ==============================================================================
function paintSodomPetalV2(w, h, variant = 0, back = false) {
  const cx = w / 2, sh = variant * 1.4;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.5 - y) / (h - 1.0);
    if (t <= 0 || t >= 1) return null;
    const dx = x - cx;
    // Lush broad fused Solanum shoulder tapering gracefully to a curled pointed star tip!
    const baseHalf = (w * 0.48) * Math.pow(t, 0.28) * Math.pow(1 - t, 0.78) / (Math.pow(0.264, 0.28) * Math.pow(0.736, 0.78));
    const ruffle = 0.55 * Math.sin(t * 16.0 + sh) * smooth(0.18, 0.42, t) * (1 - smooth(0.76, 0.96, t));
    const half = Math.max(0.4, baseHalf + ruffle);
    if (Math.abs(dx) >= half) return null;
    const q = Math.abs(dx) / half;
    const distEdge = half - Math.abs(dx);

    if (back) {
      let c = mix(PAL.sa_back_dk, PAL.sa_back_mid, 0.35 + 0.40 * (dx < 0 ? 1 : 0) + 0.20 * t);
      if (Math.abs(dx) < 1.35 * (1 - 0.4 * t)) c = mix(c, PAL.sa_back_hi, 0.65);
      if (t < 0.24) c = mix(c, PAL.sa_base_lime, (1 - t / 0.24) * 0.85);
      if (distEdge < 1.4) c = mix(c, PAL.sa_deep, 0.45);
      return c;
    }

    // Velvety royal-violet petal with deep amethyst ruffled margin & pleated translucent lilac folds!
    let c = mix(PAL.sa_royal, PAL.sa_bright, 0.35 + 0.48 * smooth(0.15, 0.80, t));
    if (variant === 1) c = mix(c, PAL.sa_deep, 0.14);

    // Rich ruffled deep-violet edge contour & specular rim curl
    const edgeK = Math.max(smooth(3.2, 0.7, distEdge), smooth(0.80, 0.96, t));
    c = mix(c, PAL.sa_deep, edgeK * 0.72);
    if (distEdge < 1.25 && t > 0.25 && t < 0.88) c = mix(c, PAL.sa_lilac, 0.42 * (0.5 + 0.5 * Math.sin(t * 16 + sh)));

    // Delicate branching violet veins fanning from the central pleat!
    const vein = Math.sin((t * 8.5 - Math.abs(dx) * 0.32) * Math.PI);
    if (vein > 0.82 && q > 0.22 && q < 0.85 && t > 0.16) c = mix(c, PAL.sa_vein_dk, 0.42);

    // Signature Solanum glowing snow-white/lavender pleated central midrib ray!
    const ribW = 2.6 * (1 - 0.58 * t);
    if (Math.abs(dx) < ribW) {
      const k = Math.pow(1 - Math.abs(dx) / ribW, 1.4);
      c = mix(c, PAL.sa_rib_white, k * (t < 0.75 ? 0.86 : 0.55));
    } else if (Math.abs(dx) < ribW * 1.55) {
      // Crisp shadow crease framing the raised white midrib pleat!
      c = mix(c, PAL.sa_velvet, 0.32 * (1 - t * 0.6));
    }

    // Deep dark-plum throat shadow + bright emerald star nectar guide at base!
    if (t < 0.24) {
      const tk = 1 - smooth(0.04, 0.24, t);
      if (Math.abs(dx) < 2.2 * (1 - t * 2.5)) {
        c = mix(c, PAL.sa_base_lime, tk * 0.90);
      } else {
        c = mix(c, PAL.sa_velvet, tk * 0.85);
      }
    }
    if (dx < 0 && q < 0.65 && t > 0.25 && t < 0.78) c = mix(c, PAL.sa_lilac, 0.18);
    return c;
  });
}

function paintSodomThroatV2(w, h) {
  const cx = w / 2, cy = h / 2, R = w * 0.48;
  return paintSS(w, h, (x, y) => {
    const dx = x - cx, dy = y - cy, r = Math.hypot(dx, dy);
    const ang = Math.atan2(dy, dx);
    const star = 0.62 + 0.38 * Math.pow(0.5 + 0.5 * Math.cos(5 * ang), 0.7);
    if (r > R * star) return null;
    const f = r / (R * star);
    let c = mix(PAL.sa_base_dk, PAL.sa_velvet, smooth(0.25, 0.75, f));
    if (f < 0.45 && Math.cos(5 * ang) > 0.2) c = mix(c, PAL.sa_base_lime, 0.85);
    if (f > 0.68) c = mix(c, PAL.sa_royal, smooth(0.68, 1.0, f));
    return c;
  });
}

function paintSodomAntherConeV2(w, h) {
  /** High-detail botanical Solanum bundled 5-anther golden cone + protruding emerald stigma! */
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.5 - y) / (h - 1.0);
    if (t < 0 || t > 1) return null;
    const dx = x - cx;
    // Delicate slender emerald-white pistil & rounded stigma poking past the gold anther tips!
    if (t > 0.76) {
      const pu = (t - 0.76) / 0.24;
      const tipR = pu > 0.65 ? 1.35 * Math.sin(((pu - 0.65) / 0.35) * Math.PI) + 0.45 : 0.65;
      if (Math.abs(dx) <= tipR) {
        return pu > 0.68 ? mix(PAL.sa_pistil, PAL.sa_rib_white, 0.45) : mix(PAL.sa_pistil_dk, PAL.sa_pistil, 0.5 + 0.4 * (dx < 0 ? 1 : 0));
      }
      return null;
    }
    // 5 tightly bundled golden-yellow ribbed anther lobes tapering gracefully to a crown tip!
    const u = t / 0.78;
    const half = (w * 0.42) * (1.0 - 0.62 * Math.pow(u, 1.25)) * (0.85 + 0.15 * Math.sin(u * Math.PI));
    if (Math.abs(dx) > Math.max(0.45, half)) return null;
    const q = dx / Math.max(0.45, half);
    // 3 visible vertical anther tubes separated by warm orange-amber shadow grooves!
    const groove = Math.abs(Math.sin(q * Math.PI * 1.5));
    let c = mix(PAL.sa_gold_warm, PAL.sa_gold, 0.35 + 0.65 * Math.pow(groove, 0.6));
    if (q < 0.15 && groove > 0.55) c = mix(c, PAL.sa_gold_hi, 0.62);
    if (groove < 0.24) c = mix(c, PAL.sa_gold_dk, 0.68);
    if (u < 0.12) c = mix(c, PAL.sa_base_dk, (1 - u / 0.12) * 0.75);
    if (u > 0.88 && groove > 0.5) c = mix(c, PAL.sa_gold_dk, 0.45); // apical pollen pore dots!
    return c;
  });
}

function paintSodomLeaf(w, h, variant = 0) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.3 - y) / (h - 0.6); if (t < 0 || t > 1) return null;
    const dx = x - cx; if (t < 0.10) return Math.abs(dx) <= 0.85 ? PAL.sa_calyx : null;
    const u = (t - 0.10) / 0.90;
    const half = (w * 0.47) * Math.pow(Math.sin(Math.PI * clamp(u)), 0.65) * (0.78 + 0.24 * Math.sin(u * Math.PI * 5.2 + (dx > 0 ? 0.6 : 0) + variant * 0.7));
    if (Math.abs(dx) > Math.max(0.38, half)) return null;
    const q = Math.abs(dx) / Math.max(0.38, half);
    let c = mix(PAL.sa_leaf_dk, PAL.sa_leaf_mid, 0.42 + 0.38 * (dx < 0 ? 1 : 0) + 0.22 * u);
    if (variant === 1) c = mix(c, PAL.sa_leaf_hi, 0.25);
    if (Math.abs(dx) < 0.80 * (1 - 0.45 * u)) c = mix(c, PAL.sa_leaf_vein, 0.75);
    else if (Math.sin((u * 4.5 - Math.abs(dx) * 0.22) * Math.PI) > 0.85 && q < 0.82) c = mix(c, PAL.sa_leaf_vein, 0.42);
    if (q > 0.80) c = dim(c, 0.80);
    return c;
  });
}

function paintSodomCalyxStar(w, h) {
  const cx = w / 2, cy = h / 2;
  return paintSS(w, h, (x, y) => {
    const dx = x - cx, dy = y - cy, r = Math.hypot(dx, dy);
    const lim = (w * 0.48) * (0.46 + 0.54 * Math.pow(Math.max(0, Math.cos(5 * Math.atan2(dy, dx))), 0.85));
    if (r > lim) return null;
    let c = mix(PAL.sa_calyx_dk, PAL.sa_calyx_hi, 0.35 + 0.55 * (r / Math.max(1, lim)));
    if (r < w * 0.20) c = PAL.sa_calyx_dk;
    return c;
  });
}

function paintSodomBud(w, h) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.3 - y) / (h - 0.6); if (t < 0 || t > 1) return null;
    const dx = x - cx;
    let half = (w * 0.44) * Math.pow(Math.sin(Math.PI * clamp(t * 0.94 + 0.04)), 0.7);
    if (t > 0.58) half *= (1 - smooth(0.58, 1, t) * 0.85);
    if (Math.abs(dx) > Math.max(0.35, half)) return null;
    if (t < 0.48) return mix(PAL.sa_calyx_dk, PAL.sa_calyx_hi, 0.35 + 0.45 * (dx < 0 ? 1 : 0));
    const u = (t - 0.48) / 0.52;
    let c = mix(PAL.sa_deep, PAL.sa_bright, 0.35 + 0.55 * u);
    if (Math.abs(dx) < 0.85) c = mix(c, PAL.sa_lilac, 0.45);
    return c;
  });
}

// ==============================================================================
// 2. LION'S EAR V2 PAINTERS (20x32 Arched 2-Lipped Fiery Velvet Hoods + Spiky Calyx!)
// ==============================================================================
function paintLionsEarHoodV2(w, h, variant = 0) {
  /** Sleek dramatically arched Leonotis fiery tangerine-orange velvet claw hood! */
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.5 - y) / (h - 1.0); // 0 = calyx base, 1 = arched tip
    if (t < 0 || t > 1) return null;
    // Graceful sweeping arc bending cleanly toward +x (+Y upward in world!)
    const archAmp = variant === 0 ? 0.34 : 0.28;
    const archX = w * 0.34 + (w * archAmp) * Math.pow(t, 1.35);
    const dx = x - archX; // +dx = outer arched velvety back (TOP), -dx = open lower mouth (BOTTOM)

    // Sleek tapered curved claw body (slender tube -> plush arched hood -> tapering fiery tip!)
    let bodyW = (w * 0.22) * (0.48 + 0.62 * Math.pow(Math.sin(Math.PI * clamp(t * 0.88 + 0.08)), 0.68));
    if (t > 0.68) bodyW *= (1 - smooth(0.68, 1.0, t) * 0.72);
    // Tiny delicate 3-tooth fiery orange lower lip tucked smoothly along the underside
    const lip = (t > 0.44 && t < 0.68) ? (w * 0.10) * Math.sin(((t - 0.44) / 0.24) * Math.PI) : 0;
    const minDx = -bodyW * 0.72 - lip;
    const maxDx = bodyW * 1.08;

    if (dx < minDx || dx > maxDx) {
      // Delicate pure pale-gold curved stamen & style tucked neatly under the fiery hood arch
      if (t > 0.64 && t < 0.86 && dx < minDx && dx > minDx - w * 0.10) {
        return mix(PAL.le_gold, PAL.le_stamen, smooth(0.64, 0.84, t));
      }
      return null;
    }

    const rel = (dx - minDx) / Math.max(0.5, maxDx - minDx); // 0 = lower mouth, 1 = outer arched velvety spine
    let c = mix(PAL.le_gold, variant === 0 ? PAL.le_tangerine : PAL.le_apricot, smooth(0.06, 0.44, t));
    if (t > 0.38) c = mix(c, PAL.le_scarlet, smooth(0.38, 0.92, t) * (variant === 0 ? 0.62 : 0.44));
    // Warm sunlit golden-apricot throat glow along underside (ZERO muddy beige!)
    if (rel < 0.28 && t > 0.32 && t < 0.76) {
      c = mix(c, PAL.le_gold, 0.62);
    }
    // Deep rich burnt-tangerine shading in tubular crease
    if (rel > 0.26 && rel < 0.48) c = mix(c, PAL.le_rust, 0.32);
    // Luminous velvety ivory-apricot fur highlight along the arched outer back!
    if (rel > 0.72 && t > 0.16) {
      const fuzz = 0.70 + 0.30 * Math.sin(t * 26.0 + variant * 2.0);
      c = mix(c, PAL.le_fuzz, smooth(0.72, 0.98, rel) * 0.68 * fuzz);
    }
    if (t > 0.86) c = mix(c, PAL.le_fuzz, smooth(0.86, 1.0, t) * 0.50);
    if (t < 0.14) c = mix(c, PAL.le_calyx_hi, (1 - t / 0.14) * 0.82);
    return c;
  });
}

function paintLionsEarBractV2(w, h, seedMode = false) {
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.3 - y) / (h - 0.6); if (t < 0 || t > 1) return null;
    const u = (x / w) * 4.0;
    const tooth = 1.0 - Math.abs((u % 1.0) - 0.5) * 1.9;
    const lim = 0.36 + 0.64 * Math.pow(Math.max(0, tooth), 0.75);
    if (t > lim) return null;
    if (seedMode) {
      let c = mix(PAL.le_seed_dk, PAL.le_seed_hi, 0.25 + 0.65 * t);
      if (t > lim - 0.18) c = PAL.le_fuzz;
      return c;
    }
    let c = mix(PAL.le_calyx_dk, PAL.le_calyx_hi, 0.30 + 0.55 * t);
    if (t > lim - 0.20) c = mix(c, PAL.le_calyx_tip, 0.82);
    return c;
  });
}

function paintLionsEarLeaf(w, h) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.2 - y) / (h - 0.4); if (t < 0 || t > 1) return null;
    const dx = x - cx, half = (w * 0.44) * Math.pow(Math.sin(Math.PI * clamp(t)), 0.70) * (0.85 + 0.15 * Math.sin(t * Math.PI * 9));
    if (Math.abs(dx) > Math.max(0.32, half)) return null;
    let c = mix(PAL.le_leaf_dk, PAL.le_leaf_mid, 0.45 + 0.35 * (dx < 0 ? 1 : 0));
    c = mix(c, PAL.le_leaf_hi, 0.32 * smooth(0.25, 0.90, t));
    if (Math.abs(dx) < 0.70 * (1 - 0.4 * t)) c = mix(c, PAL.le_leaf_rib, 0.76);
    return c;
  });
}

// ==============================================================================
// 3. AFRICAN SUN DAISY V2 PAINTERS (16x32 Fluted Rays + 24x24 Fibonacci Eye Disc!)
// ==============================================================================
function paintDaisyRayV2(w, h, variant = 0, back = false) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.4 - y) / (h - 0.8);
    if (t <= 0 || t >= 1) return null;
    const dx = x - cx;
    // Sleek gracefully tapered Gerbera ray: slender waist at eye -> plush satin middle -> elongated lancet tip!
    const half = (w * 0.44) * Math.pow(t, 0.42) * Math.pow(1 - t, 0.72) / (Math.pow(0.368, 0.42) * Math.pow(0.632, 0.72));
    if (Math.abs(dx) > Math.max(0.38, half)) return null;
    const q = Math.abs(dx) / Math.max(0.4, half);

    if (back) {
      let c = mix(PAL.sd_back_dk, PAL.sd_back_mid, 0.35 + 0.45 * (dx < 0 ? 1 : 0));
      if (Math.abs(dx) < 1.1) c = mix(c, PAL.sd_back_hi, 0.55);
      if (t < 0.22) c = mix(c, PAL.sd_gold, (1 - t / 0.22) * 0.65);
      return c;
    }

    // Rich silky multi-band gradient: luminous golden-apricot throat -> electric coral -> rich coral-magenta!
    let c = mix(PAL.sd_peach, PAL.sd_coral, smooth(0.08, 0.42, t));
    if (t > 0.38) c = mix(c, PAL.sd_magenta, smooth(0.38, 0.92, t) * (variant === 0 ? 0.74 : 0.92));
    if (variant === 1) c = mix(c, PAL.sd_sunset, 0.22);

    // 3 crisp silky longitudinal Gerbera ray flutes (2 shadow grooves + glowing silk center ridge!)
    const flute = Math.cos(q * Math.PI * 2.5);
    if (t > 0.14 && t < 0.92) {
      if (flute > 0.45) c = mix(c, PAL.sd_sunset, 0.34 * flute);
      else if (flute < -0.45) c = mix(c, PAL.sd_ruby, 0.34 * (-flute));
    }
    // Warm sunlit golden-cream collar at base next to the eye halo
    if (t < 0.24) {
      const bk = 1 - smooth(0.04, 0.24, t);
      c = mix(c, PAL.sd_gold, bk * 0.88);
      if (t < 0.10) c = mix(c, PAL.sd_ruby, (1 - t / 0.10) * 0.55); // deep shadow tucked under the eye!
    }
    // Delicate ruby-velvet tip accent
    if (t > 0.86) c = mix(c, PAL.sd_ruby, smooth(0.86, 1.0, t) * 0.42);
    return c;
  });
}

function paintDaisyEyeDiscV2(w, h, innerDome = false) {
  /** High-res 24x24 circular Fibonacci floret disc (NO square Minecraft blocks!):
   *  deep velvety espresso button -> shimmering golden-amber ring of individual florets! */
  const cx = w / 2, cy = h / 2, R = w * 0.48;
  return paintSS(w, h, (x, y) => {
    const dx = x - cx, dy = y - cy, r = Math.hypot(dx, dy);
    const ang = Math.atan2(dy, dx);
    // Scalloped natural floret edge (never a hard square!)
    const sc = 0.93 + 0.07 * Math.cos(14 * ang);
    if (r > R * sc) return null;
    const f = r / (R * sc);
    const bumps = 0.5 + 0.5 * Math.sin(f * 26.0) * Math.cos(14 * ang + f * 10.0);

    if (innerDome) {
      // Raised velvet-espresso inner dome ringed with tiny golden-amber pollen beads!
      let c = mix(PAL.sd_eye_black, PAL.sd_eye_warm, 0.28 + 0.45 * bumps);
      if (f > 0.66) c = mix(c, PAL.sd_eye_gold, smooth(0.66, 0.92, f) * (0.65 + 0.35 * bumps));
      if (dx < 0 && dy < 0 && f < 0.55) c = mix(c, PAL.sd_eye_warm, 0.28);
      return c;
    }

    // Outer lush golden-marigold pollen halo ring framing the dark velvet button!
    if (f < 0.52) {
      return mix(PAL.sd_eye_black, PAL.sd_eye_dk, bumps * 0.7);
    }
    let c = mix(PAL.sd_eye_amber, PAL.sd_eye_gold, 0.35 + 0.65 * bumps);
    if (f > 0.72 && bumps > 0.52) c = mix(c, PAL.sd_eye_hi, 0.72);
    if (f > 0.90) c = mix(c, PAL.sd_ruby, 0.45);
    return c;
  });
}

function paintDaisyFloretCrownV2(w, h) {
  /** Tiny crossed 3D golden-amber pollen floret fringe rising around the daisy eye! */
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.3 - y) / (h - 0.6); if (t < 0 || t > 1) return null;
    const dx = Math.abs(x - cx) / (w * 0.48);
    if (dx > 1.0) return null;
    // Crown of 5 tiny golden pollen anthers along the ring perimeter + low dark-velvet center mound
    if (dx < 0.48) {
      if (t > 0.52 * (1 - dx)) return null;
      return mix(PAL.sd_eye_black, PAL.sd_eye_warm, t * 1.4);
    }
    const spike = 0.5 + 0.5 * Math.cos((dx - 0.55) * Math.PI * 5.0);
    if (t > 0.35 + 0.62 * spike) return null;
    return t > 0.65 ? PAL.sd_eye_hi : mix(PAL.sd_eye_amber, PAL.sd_eye_gold, t);
  });
}

function paintDaisyLeaf(w, h, variant = 0) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.2 - y) / (h - 0.4); if (t < 0 || t > 1) return null;
    const dx = x - cx; if (t < 0.14) return Math.abs(dx) <= 0.80 ? PAL.sd_leaf_rib : null;
    const u = (t - 0.14) / 0.86;
    const half = (w * 0.47) * (0.35 + 0.65 * Math.pow(u, 0.55)) * Math.pow(Math.sin(Math.PI * clamp(u * 0.92 + 0.06)), 0.55) * (0.68 + 0.34 * Math.max(0, Math.sin(u * Math.PI * 6.5 + variant * 0.5)));
    if (Math.abs(dx) > Math.max(0.35, half)) return null;
    const q = Math.abs(dx) / Math.max(0.35, half);
    let c = mix(PAL.sd_leaf_dk, PAL.sd_leaf_mid, 0.45 + 0.35 * (dx < 0 ? 1 : 0) + 0.20 * u);
    if (variant === 1) c = mix(c, PAL.sd_leaf_hi, 0.25);
    if (Math.abs(dx) < 0.80 * (1 - 0.45 * u)) c = mix(c, PAL.sd_leaf_rib, 0.78);
    if (q > 0.82) c = dim(c, 0.78);
    return c;
  });
}

function paintDaisyBud(w, h) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.2 - y) / (h - 0.4); if (t < 0 || t > 1) return null;
    const dx = x - cx, half = (w * 0.44) * Math.pow(Math.sin(Math.PI * clamp(t * 0.92 + 0.06)), 0.65);
    if (Math.abs(dx) > Math.max(0.32, half)) return null;
    if (t < 0.52) return mix(PAL.sd_leaf_dk, PAL.sd_leaf_hi, 0.35 + 0.45 * (dx < 0 ? 1 : 0));
    return mix(PAL.sd_magenta, PAL.sd_sunset, 0.35 + 0.55 * ((t - 0.52) / 0.48));
  });
}

function paintDaisyCalyxCup(w, h) {
  const cx = w / 2, cy = h / 2, R = w * 0.47;
  return paintSS(w, h, (x, y) => {
    const dx = x - cx, dy = y - cy, r = Math.hypot(dx, dy);
    const lim = R * (0.72 + 0.28 * Math.max(0, Math.cos(8 * Math.atan2(dy, dx))));
    if (r > lim) return null;
    return mix(PAL.sd_leaf_dk, PAL.sd_leaf_hi, 0.3 + 0.55 * (r / lim));
  });
}

// ==============================================================================
// 4. AFRICAN LILY / AGAPANTHUS V2 PAINTERS (20x32 Pedicel+Trumpet + 18x18 Star Face!)
// ==============================================================================
function paintAgapanthusFloretV2(w, h, variant = 0) {
  /** Graceful slender pedicel (bottom 34%) flaring into a curved 6-lobed cobalt-sapphire
   *  lily trumpet (34..88%) with protruding snow-white filaments & bright golden anthers (88..100%)! */
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.4 - y) / (h - 0.8);
    if (t < 0 || t > 1) return null;
    const dx = x - cx;

    // 1. Slender botanical green-to-indigo pedicel stalk (zero boxy sticks!)
    if (t < 0.34) {
      const pw = w * (0.075 + 0.045 * smooth(0.24, 0.34, t));
      if (Math.abs(dx) > pw) return null;
      let c = mix(PAL.al_ped_dk, PAL.al_ped_mid, 0.45 + 0.4 * (dx < 0 ? 1 : 0));
      if (t > 0.24) c = mix(c, PAL.al_ped_tint, smooth(0.24, 0.34, t) * 0.85);
      return c;
    }

    // 2. Protruding delicate cream-white stamens & golden anthers connected smoothly to the bell!
    if (t > 0.84) {
      const su = (t - 0.84) / 0.16;
      for (const sx of [-w * 0.14, 0, w * 0.14]) {
        const fx = sx * (0.65 + 0.50 * su);
        const rad = su > 0.55 ? 1.15 : 0.82;
        if (Math.abs(dx - fx) < rad) {
          return su > 0.55 ? (sx === 0 ? PAL.al_white : PAL.al_anther) : PAL.al_ice;
        }
      }
      return null;
    }

    // 3. Sculpted flaring lily trumpet bell (t = 0.34..0.86)
    const u = (t - 0.34) / 0.52; // 0 = ovary base, 1 = wide recurved star rim
    let half;
    if (u < 0.45) {
      half = w * (0.12 + 0.20 * Math.pow(u / 0.45, 0.85));
    } else {
      // Flared recurved lily tepals fanning wide with notched petal outline!
      const fu = (u - 0.45) / 0.55;
      half = w * (0.32 + 0.17 * Math.sin(fu * Math.PI * 0.72));
      if (u > 0.82) {
        const notch = 0.72 + 0.28 * Math.cos((dx / Math.max(1, w * 0.18)) * Math.PI);
        half *= (1 - smooth(0.82, 1.0, u) * 0.45) * notch;
      }
    }
    if (Math.abs(dx) > Math.max(0.4, half)) return null;
    const q = Math.abs(dx) / Math.max(0.4, half);

    // Vivid electric cobalt-sapphire -> luminous periwinkle -> crystalline ice-blue ruffled lip!
    let c = mix(PAL.al_deep, PAL.al_cobalt, smooth(0.0, 0.46, u));
    if (u > 0.38) c = mix(c, PAL.al_peri, smooth(0.38, 0.82, u) * (variant === 0 ? 0.82 : 0.94));
    if (u > 0.72) c = mix(c, PAL.al_ice, smooth(0.72, 1.0, u) * 0.88);

    // Signature Agapanthus deep royal-indigo central keel stripe on every tepal!
    const keelW = 1.85 * (1 - 0.25 * u);
    if (Math.abs(dx) < keelW) {
      c = mix(c, PAL.al_indigo, 0.72 * (1 - smooth(0.78, 1.0, u)));
    }
    // Secondary tepal shadow clefts giving true 3D multi-petal depth!
    if (Math.abs(q - 0.55) < 0.12 && u > 0.35) c = mix(c, PAL.al_deep, 0.48);
    if (dx < 0 && q > 0.25 && q < 0.75 && u > 0.35) c = mix(c, PAL.al_sky, 0.28);
    return c;
  });
}

function paintAgapanthusStarMouthV2(w, h) {
  /** True 3D 6-petal starry trumpet face placed at the open mouth of every floret —
   *  eliminates the flat "paper cross" look from EVERY viewing angle! */
  const cx = w / 2, cy = h / 2, R = w * 0.48;
  return paintSS(w, h, (x, y) => {
    const dx = x - cx, dy = y - cy, r = Math.hypot(dx, dy);
    const ang = Math.atan2(dy, dx);
    const star = 0.46 + 0.54 * Math.pow(0.5 + 0.5 * Math.cos(6 * ang), 0.75);
    const lim = R * star;
    if (r > lim) return null;
    const f = r / lim;
    // Deep sapphire throat -> electric cobalt petals -> ice-lavender tips + indigo mid-stripes!
    let c = mix(PAL.al_deep, PAL.al_cobalt, smooth(0.18, 0.62, f));
    if (f > 0.55) c = mix(c, PAL.al_ice, smooth(0.55, 0.98, f) * 0.85);
    // Bold deep-indigo mid-stripe down each of the 6 pointed petals
    const onRay = Math.pow(Math.max(0, Math.cos(6 * ang)), 8.0);
    if (onRay > 0.5 && f > 0.25 && f < 0.88) c = mix(c, PAL.al_indigo, 0.70);
    // Glowing tiny golden-white stamen rosette right inside the throat!
    if (r < R * 0.28) {
      const an = Math.pow(Math.max(0, Math.cos(6 * ang + 0.52)), 6.0);
      if (r > R * 0.14 && an > 0.55) return PAL.al_anther;
      if (r < R * 0.10) return PAL.al_white;
    }
    return c;
  });
}

function paintAgapanthusBlade(w, h, variant = 0) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.2 - y) / (h - 0.4); if (t < 0 || t > 1) return null;
    const dx = (x - cx) - (variant === 1 ? 0.55 : variant === 2 ? -0.45 : 0) * t * t;
    const half = (w * 0.44) * (1 - 0.68 * t * t);
    if (Math.abs(dx) > Math.max(0.34, half)) return null;
    const q = Math.abs(dx) / Math.max(0.34, half);
    let c = mix(PAL.al_leaf_dk, PAL.al_leaf_mid, 0.42 + 0.38 * (dx < 0 ? 1 : 0));
    if (variant === 1) c = mix(c, PAL.al_leaf_hi, 0.35 * smooth(0.15, 0.90, t));
    if (Math.abs(dx) < 0.72 * (1 - 0.35 * t)) c = mix(c, PAL.al_leaf_rib, 0.68);
    if (q > 0.82) c = dim(c, 0.80);
    return c;
  });
}

// ---- Atlas Packing ----
class Sheet {
  constructor() { this.regions = {}; this.w = 64; this.h = 64; }
  add(key, w, h) { this.regions[key] = [0, 0, w, h]; }
  pack() {
    const pad = (v) => Math.ceil(v / GRID) * GRID + GRID;
    const items = Object.values(this.regions).sort((a, b) => (b[3] - a[3]) || (b[2] - a[2]));
    const area = items.reduce((s, r) => s + pad(r[2]) * pad(r[3]), 0);
    let width = 64, maxW = Math.max(...items.map((r) => r[2]));
    while (width * width < area * 1.25 || width < maxW) width += 16;
    let x = 0, y = 0, shelf = 0;
    for (const r of items) {
      if (x + r[2] > width) { x = 0; y += shelf; shelf = 0; }
      r[0] = x; r[1] = y; x += pad(r[2]); shelf = Math.max(shelf, pad(r[3]));
    }
    this.w = width; this.h = Math.ceil((y + shelf) / 16) * 16;
  }
  uv(key, u0, v0, u1, v1) {
    const [rx, ry] = this.regions[key];
    return [r4(((rx + u0) * 16) / this.w), r4(((ry + v0) * 16) / this.h), r4(((rx + u1) * 16) / this.w), r4(((ry + v1) * 16) / this.h)];
  }
}

class Kit {
  constructor(name) { this.name = name; this.sheet = new Sheet(); this._p = {}; this._img = null; }
  add(key, w, h, fn) { this.sheet.add(key, w, h); this._p[key] = [w, h, fn]; }
  size(key) { return [this._p[key][0], this._p[key][1]]; }
  image() {
    if (!this._img) {
      const img = new PixelImg(this.sheet.w, this.sheet.h);
      for (const [key, [, , fn]] of Object.entries(this._p)) { const [rx, ry] = this.sheet.regions[key]; img.paste(fn(), rx, ry); }
      img.bleed(GRID);
      this._img = img;
    }
    return this._img;
  }
}

function buildKits() {
  const sa = new Kit("sodom_apple");
  [["sa_stem", 11], ["sa_apple", 13]].forEach(([n, s]) => sa.add(n, 16, 16, () => paintTile(n, s)));
  for (let v = 0; v < 2; v++) {
    sa.add(`petal${v}`, 22, 30, () => paintSodomPetalV2(22, 30, v, false));
    sa.add(`petal${v}_back`, 22, 30, () => paintSodomPetalV2(22, 30, v, true));
    sa.add(`leaf${v}`, 16, 24, () => paintSodomLeaf(16, 24, v));
  }
  sa.add("throat", 18, 18, () => paintSodomThroatV2(18, 18));
  sa.add("anther", 16, 24, () => paintSodomAntherConeV2(16, 24));
  sa.add("calyx_star", 16, 16, () => paintSodomCalyxStar(16, 16));
  sa.add("bud", 12, 18, () => paintSodomBud(12, 18));
  sa.sheet.pack();

  const le = new Kit("lions_ear");
  [["le_stem", 21], ["le_calyx", 22], ["le_seed", 23]].forEach(([n, s]) => le.add(n, 16, 16, () => paintTile(n, s)));
  for (let v = 0; v < 2; v++) le.add(`hood${v}`, 20, 32, () => paintLionsEarHoodV2(20, 32, v));
  le.add("bract", 16, 16, () => paintLionsEarBractV2(16, 16, false));
  le.add("bract_seed", 16, 16, () => paintLionsEarBractV2(16, 16, true));
  le.add("leaf", 12, 24, () => paintLionsEarLeaf(12, 24));
  le.sheet.pack();

  const sd = new Kit("sun_daisy");
  [["sd_stem", 31], ["sd_puff", 34]].forEach(([n, s]) => sd.add(n, 16, 16, () => paintTile(n, s)));
  for (let v = 0; v < 2; v++) {
    sd.add(`ray${v}`, 16, 30, () => paintDaisyRayV2(16, 30, v, false));
    sd.add(`ray${v}_back`, 16, 30, () => paintDaisyRayV2(16, 30, v, true));
    sd.add(`leaf${v}`, 16, 26, () => paintDaisyLeaf(16, 26, v));
  }
  sd.add("eye_ring", 24, 24, () => paintDaisyEyeDiscV2(24, 24, false));
  sd.add("eye_dome", 20, 20, () => paintDaisyEyeDiscV2(20, 20, true));
  sd.add("floret_crown", 20, 12, () => paintDaisyFloretCrownV2(20, 12));
  sd.add("calyx_cup", 16, 16, () => paintDaisyCalyxCup(16, 16));
  sd.add("bud", 12, 18, () => paintDaisyBud(12, 18));
  sd.sheet.pack();

  const al = new Kit("african_lily");
  [["al_stem", 41], ["al_hub", 42], ["al_pod", 43]].forEach(([n, s]) => al.add(n, 16, 16, () => paintTile(n, s)));
  for (let v = 0; v < 2; v++) al.add(`floret${v}`, 20, 32, () => paintAgapanthusFloretV2(20, 32, v));
  al.add("star_mouth", 18, 18, () => paintAgapanthusStarMouthV2(18, 18));
  for (let v = 0; v < 3; v++) al.add(`blade${v}`, 10, 26, () => paintAgapanthusBlade(10, 26, v));
  al.sheet.pack();

  return { sodom_apple: sa, lions_ear: le, sun_daisy: sd, african_lily: al };
}

// ---- Minecraft-Legal Element & Composite Builder ----
function faceUvTurn(corners) {
  for (let turn = 0; turn < 4; turn++) {
    const s = [0, 1, 2, 3].map((i) => (i + turn) % 4);
    const [u0, v0] = corners[s.indexOf(0)], [u1, v1] = corners[s.indexOf(2)];
    let ok = true;
    for (let i = 0; i < 4; i++) {
      const eu = (s[i] === 0 || s[i] === 1) ? u0 : u1;
      const ev = (s[i] === 1 || s[i] === 2) ? v1 : v0;
      if (Math.abs(corners[i][0] - eu) > 1e-4 || Math.abs(corners[i][1] - ev) > 1e-4) { ok = false; break; }
    }
    if (ok) return [[u0, v0, u1, v1], turn * 90];
  }
  throw new Error("UV map failed");
}

class Element {
  constructor(lo, hi, rot, faces, tag, part) { this.lo = lo; this.hi = hi; this.rot = rot; this.faces = faces; this.tag = tag; this.part = quantPart(part); }
  corner(pk) { return [pk[0] ? this.hi[0] : this.lo[0], pk[1] ? this.hi[1] : this.lo[1], pk[2] ? this.hi[2] : this.lo[2]]; }
  points() {
    const o = [];
    for (const ix of [0, 1]) for (const iy of [0, 1]) for (const iz of [0, 1]) o.push(inPart(turned(this.corner([ix, iy, iz]), this.rot), this.part));
    return o;
  }
}

class Plant {
  constructor(kit, seed) { this.kit = kit; this.sheet = kit.sheet; this.rng = makeRng(seed); this.elements = []; this.perches = []; this.bloomSpheres = []; this.part = 0; }
  setPart(d) { this.part = quantPart(d); }
  where(p, rot = null) { return inPart(turned(p, rot), this.part); }
  local(p) { return turnVec(p, "y", -this.part); }
  bloomClears(c, rH, rV = null, pad = 0.14) {
    const rv = rV == null ? rH : rV;
    for (const [co, roH, roV] of this.bloomSpheres) {
      if (Math.hypot(c[0] - co[0], c[2] - co[2]) < rH + roH + pad && Math.abs(c[1] - co[1]) < rv + roV + pad) return false;
    }
    return true;
  }
  box(lo, hi, tile, tag, rot = null, skip = ["down"]) {
    const faces = {}; for (const f of FACES) if (!skip.includes(f)) faces[f] = { kind: "tile", tile };
    this.elements.push(new Element(lo, hi, rot, faces, tag, this.part));
  }
  rod(startW, hDeg, lDeg, len, thick, tile, tag, skipEnds = ["down"]) {
    this.setPart(-hDeg); const p0 = this.local(startW), ht = thick / 2;
    if (lDeg >= 56.25) {
      const tilt = snapAngle(90 - lDeg), rot = Math.abs(tilt) > 1e-6 ? { axis: "z", angle: tilt, origin: p0 } : null;
      this.box([p0[0] - ht * 0.4, p0[1] - ht, p0[2] - ht], [p0[0] + len, p0[1] + ht, p0[2] + ht], tile, tag, rot, skipEnds.includes("down") ? ["west"] : []);
      return this.where([p0[0] + len, p0[1], p0[2]], rot);
    }
    const sn = snapAngle(lDeg), rot = Math.abs(sn) > 1e-6 ? { axis: "z", angle: -sn, origin: p0 } : null;
    this.box([p0[0] - ht, p0[1] - ht * 0.3, p0[2] - ht], [p0[0] + ht, p0[1] + len, p0[2] + ht], tile, tag, rot, skipEnds);
    return this.where([p0[0], p0[1] + len, p0[2]], rot);
  }
  pic(c, a, u, w, h, front, back, rot = null, tag = "flower") {
    const n = cross(a, u), pts = [];
    for (const sa of [-1, 1]) for (const su of [-1, 1]) pts.push(add(c, add(mul(a, sa * w * 0.5), mul(u, su * h * 0.5))));
    const lo = [0, 1, 2].map((i) => Math.min(...pts.map((p) => p[i]))), hi = [0, 1, 2].map((i) => Math.max(...pts.map((p) => p[i])));
    const el = new Element(lo, hi, rot, {}, tag, this.part);
    const nk = n.map((v) => Math.round(v)).join(","), nnk = neg(n).map((v) => Math.round(v)).join(",");
    for (const [fn, key] of [[FACE_OF[nk], front], [FACE_OF[nnk], back]]) {
      if (!key) continue;
      const [rw, rh] = this.kit.size(key);
      const corners = CORNERS[fn].map((pk) => { const q = sub(el.corner(pk), c); return [(dot(q, a) / w + 0.5) * rw, (0.5 - dot(q, u) / h) * rh]; });
      el.faces[fn] = { kind: "pic", key, corners };
    }
    this.elements.push(el);
  }
  spindleWorld(baseW, hDeg, tDeg, key, len, w, tag) {
    this.setPart(-hDeg); const B = this.local(baseW), sn = snapAngle(tDeg), rot = Math.abs(sn) > 1e-6 ? { axis: "z", angle: -sn, origin: B } : null;
    const c = add(B, [0, len * 0.5, 0]);
    this.pic(c, [1, 0, 0], [0, 1, 0], w, len, key, key, rot, tag);
    this.pic(c, [0, 0, 1], [0, 1, 0], w, len, key, key, rot, tag);
  }

  // ============================================================================
  // V2 FLOWER 1: SODOM APPLE (Cupped 5-Petal Ruffled Star + Botanical Gold Cone)
  // ============================================================================
  sodomBloom3d(baseW, hDeg, tiltMode = "tilt_out", scale = 1.0, addPerch = true, enforceClear = true) {
    const pedLen = 1.50 * scale, petalLen = 2.65 * scale, petalW = 2.05 * scale;
    const lean = tiltMode === "up" ? 0.0 : tiltMode === "tilt_out" ? 22.5 : 45.0;
    this.setPart(-hDeg);
    const p0 = this.local(baseW);
    const rotT = Math.abs(lean) > 1e-6 ? { axis: "z", angle: -lean, origin: p0 } : null;
    const hubPred = this.where([p0[0], p0[1] + pedLen, p0[2]], rotT);
    const bloomR = petalLen * 0.88;
    if (enforceClear && !this.bloomClears(hubPred, bloomR, bloomR * 0.62, 0.14)) return false;

    const hub = this.rod(baseW, hDeg, lean, pedLen, 0.40 * scale, "sa_stem", "stem", ["down"]);
    this.bloomSpheres.push([hub, bloomR, bloomR * 0.62]);

    this.setPart(-hDeg);
    const H = this.local(hub);
    const rotH = Math.abs(lean) > 1e-6 ? { axis: "z", angle: -lean, origin: H } : null;

    // 1. 5-pointed emerald calyx star snug behind the corolla
    const calSz = 2.05 * scale;
    this.pic(add(H, [0, -0.14 * scale, 0]), [1, 0, 0], [0, 0, -1], calSz, calSz, "calyx_star", "calyx_star", rotH, "calyx");
    // 2. Deep velvety purple & lime-green star throat disc
    const thrSz = 1.85 * scale;
    this.pic(add(H, [0, 0.06 * scale, 0]), [1, 0, 0], [0, 0, -1], thrSz, thrSz, "throat", null, rotH, "flower");
    // 3. Sculpted botanical canary-gold bundled 5-anther cone + emerald pistil (crossed high-res cards — ZERO square cubes!)
    const anH = 1.95 * scale, anW = 1.28 * scale;
    const anC = add(H, [0, anH * 0.46, 0]);
    this.pic(anC, [1, 0, 0], [0, 1, 0], anW, anH, "anther", "anther", rotH, "stamen");
    this.pic(anC, [0, 0, 1], [0, 1, 0], anW, anH, "anther", "anther", rotH, "stamen");

    // 4. 5 Broad, ruffled, gracefully cupped royal-violet star petals (22.5 deg cup!)
    const r = (hDeg * Math.PI) / 180;
    const pitches = tiltMode === "up"
      ? [22.5, 22.5, 22.5, 22.5, 22.5]
      : tiltMode === "tilt_out"
        ? [0.0, 22.5, 45.0, 45.0, 22.5]
        : [-22.5, 0.0, 45.0, 45.0, 0.0];
    const azOff = tiltMode === "up" ? this.rng() * 72 : 0;
    const fv = tiltMode === "up" ? [0, 1, 0]
      : tiltMode === "tilt_out" ? unit([Math.cos(r) * 0.42, 0.91, Math.sin(r) * 0.42])
      : unit([Math.cos(r) * 0.72, 0.69, Math.sin(r) * 0.72]);

    for (let k = 0; k < 5; k++) {
      this.setPart(-(hDeg + azOff + k * 72.0));
      const M = this.local(hub);
      const anchor = add(M, [0, 0.04 * (k % 3), 0]);
      const p = pitches[k];
      const rot = Math.abs(p) > 1e-6 ? { axis: "z", angle: p, origin: anchor } : null;
      this.pic(add(anchor, [petalLen * 0.44, 0, 0]), [0, 0, 1], [1, 0, 0], petalW, petalLen,
               `petal${k % 2}`, `petal${k % 2}_back`, rot, "flower");
    }

    if (addPerch) this.perches.push({ at: r3(add(hub, mul(fv, 2.7))), face: r3(neg(fv)), flower: r3(hub) });
    return true;
  }

  sodomFruit3d(baseW, hDeg, scale = 1.0) {
    const pe = this.rod(baseW, hDeg, 67.5, 1.15 * scale, 0.36 * scale, "sa_stem", "stem", ["down"]);
    this.setPart(-hDeg);
    const P = this.local(pe), r = 1.15 * scale, cy = P[1] - r * 0.92;
    this.box([P[0] - r * 0.86, cy - r * 0.96, P[2] - r * 0.86], [P[0] + r * 0.86, cy + r * 0.96, P[2] + r * 0.86], "sa_apple", "fruit", null, []);
    this.box([P[0] - r * 1.02, cy - r * 0.56, P[2] - r * 1.02], [P[0] + r * 1.02, cy + r * 0.56, P[2] + r * 1.02], "sa_apple", "fruit", null, []);
    this.pic([P[0], cy + r * 0.98, P[2]], [1, 0, 0], [0, 0, -1], 2.15 * scale, 2.15 * scale, "calyx_star", "calyx_star", null, "calyx");
  }

  // ============================================================================
  // V2 FLOWER 2: LION'S EAR WHORL (Octagonal Spiky Basket + 12 Arched Velvet Hoods!)
  // ============================================================================
  lionsEarWhorl3d(cW, hDeg, mode = "full", scale = 1.0, addPerch = true, enforceClear = true) {
    const hoodLen = 2.65 * scale, hoodW = 1.65 * scale;
    const bRH = mode === "full" ? (hoodLen + 0.72 * scale) : (1.30 * scale);
    const bRV = mode === "full" ? (1.58 * scale) : (1.10 * scale);
    if (enforceClear && !this.bloomClears(cW, bRH, bRV, 0.08)) return false;
    this.bloomSpheres.push([cW, bRH, bRV]);

    const isSeed = mode === "seed";
    const coreTile = isSeed ? "le_seed" : "le_calyx";
    const brKey = isSeed ? "bract_seed" : "bract";
    const rC = (isSeed ? 1.08 : 0.96) * scale, hC = (isSeed ? 0.92 : 0.80) * scale;

    // Octagonal sculpted spiky calyx basket (2 rotated chamfered cubes!)
    for (const po of [0.0, 45.0]) {
      this.setPart(-(hDeg + po));
      const C = this.local(cW);
      this.box([C[0] - rC, C[1] - hC, C[2] - rC], [C[0] + rC, C[1] + hC, C[2] + rC], coreTile, "calyx", null, ["down", "up"]);
    }
    // Flaring spiky bract crown wrapping the calyx base
    for (let k = 0; k < 3; k++) {
      this.setPart(-(hDeg + k * 60 + 15));
      const C = this.local(cW);
      this.pic(add(C, [0, 0.15 * scale, 0]), [1, 0, 0], [0, 1, 0], 2.85 * scale, 1.75 * scale, brKey, brKey, null, "calyx");
    }

    if (mode === "bud") {
      for (let k = 0; k < 5; k++) {
        this.setPart(-(hDeg + k * 72));
        const C = this.local(cW), a = add(C, [rC * 0.65, hC * 0.25, 0]);
        this.pic(add(a, [0.65 * scale, 0, 0]), [0, 1, 0], [1, 0, 0], hoodW * 0.65, hoodLen * 0.48, `hood${k % 2}`, `hood${k % 2}`, { axis: "z", angle: 45, origin: a }, "flower");
      }
      return true;
    }

    if (mode === "full") {
      // Lower equatorial fiery crown: 6 lush arched 2-lipped velvet hoods (60 deg apart, vertical arched claw profile!)
      for (let k = 0; k < 6; k++) {
        this.setPart(-(hDeg + k * 60));
        const C = this.local(cW), a = add(C, [rC * 0.68, -0.10 * scale, 0]);
        this.pic(add(a, [hoodLen * 0.46, 0, 0]), [0, 1, 0], [1, 0, 0], hoodW, hoodLen, `hood${k % 2}`, `hood${k % 2}`, { axis: "z", angle: 22.5, origin: a }, "flower");
      }
      // Upper soaring crown: 6 overlapping fiery hoods offset 30 deg, tilted 45 deg upward (angled volume + top-down fullness!)
      for (let k = 0; k < 6; k++) {
        this.setPart(-(hDeg + 30 + k * 60));
        const C = this.local(cW), a = add(C, [rC * 0.56, hC * 0.44, 0]);
        const horiz = (k % 2 === 0);
        this.pic(add(a, [hoodLen * 0.42, 0, 0]), horiz ? [0, 0, 1] : [0, 1, 0], [1, 0, 0], hoodW * 0.92, hoodLen * 0.88,
                 `hood${(k + 1) % 2}`, `hood${(k + 1) % 2}`, { axis: "z", angle: 45, origin: a }, "flower");
      }
      if (addPerch) {
        const r = (hDeg * Math.PI) / 180, fv = unit([Math.cos(r), 0.25, Math.sin(r)]);
        this.perches.push({ at: r3(add(cW, mul(fv, 3.4))), face: r3(neg(fv)), flower: r3(add(cW, mul(fv, 1.5))) });
      }
    }
    return true;
  }

  // ============================================================================
  // V2 FLOWER 3: AFRICAN SUN DAISY (16-Ray Dense Sunburst + Circular Fibonacci Eye!)
  // ============================================================================
  sunDaisyBloom3d(headW, hDeg, tiltDeg = 0.0, scale = 1.0, addPerch = true, enforceClear = true) {
    const rayLen = 2.45 * scale, rayW = 1.18 * scale;
    const bRH = rayLen + 0.72 * scale, bRV = 1.25 * scale;
    if (enforceClear && !this.bloomClears(headW, bRH, bRV, 0.12)) return false;
    this.bloomSpheres.push([headW, bRH, bRV]);

    const sn = snapAngle(tiltDeg);
    this.setPart(-hDeg);
    const H = this.local(headW);
    const rotH = Math.abs(sn) > 1e-6 ? { axis: "z", angle: -sn, origin: H } : null;

    // 1. Layered scaly emerald involucral cup underneath (ZERO square blocks!)
    this.pic(add(H, [0, -0.18 * scale, 0]), [1, 0, 0], [0, 0, -1], 2.25 * scale, 2.25 * scale, "calyx_cup", "calyx_cup", rotH, "calyx");
    // 2. Wide circular golden-marigold Fibonacci floret halo disc
    this.pic(add(H, [0, 0.14 * scale, 0]), [1, 0, 0], [0, 0, -1], 2.45 * scale, 2.45 * scale, "eye_ring", null, rotH, "eye");
    // 3. Elevated inner dark-velvet espresso dome medallion
    this.pic(add(H, [0, 0.36 * scale, 0]), [1, 0, 0], [0, 0, -1], 1.72 * scale, 1.72 * scale, "eye_dome", null, rotH, "eye");
    // 4. Crossed 3D golden pollen-floret crown fringe giving real domed side-profile volume!
    const crH = 0.82 * scale, crW = 1.85 * scale;
    this.pic(add(H, [0, 0.36 * scale, 0]), [1, 0, 0], [0, 1, 0], crW, crH, "floret_crown", "floret_crown", rotH, "eye");
    this.pic(add(H, [0, 0.36 * scale, 0]), [0, 0, 1], [0, 1, 0], crW, crH, "floret_crown", "floret_crown", rotH, "eye");

    // 5. Dense ZERO-GAP 16-Ray 2-Tier 3D Gerbera Sunburst (8 outer @ 45 deg + 8 inner @ 45 deg offset 22.5 deg!)
    const r = (hDeg * Math.PI) / 180;
    const fv = Math.abs(sn) < 1e-6 ? [0, 1, 0] : unit([Math.cos(r) * 0.40, 0.92, Math.sin(r) * 0.40]);
    const tiltPitch = (azRel, basePitch) => {
      if (Math.abs(sn) < 1e-6) return basePitch;
      return snapAngle(basePitch - sn * Math.cos((azRel * Math.PI) / 180));
    };

    for (let k = 0; k < 8; k++) {
      const azRel = k * 45.0;
      this.setPart(-(hDeg + azRel));
      const M = this.local(headW);
      const anchor = add(M, [0.58 * scale, 0.04 * scale + 0.02 * (k % 2), 0]);
      const p = tiltPitch(azRel, 0.0);
      this.pic(add(anchor, [rayLen * 0.48, 0, 0]), [0, 0, 1], [1, 0, 0], rayW, rayLen,
               `ray${k % 2}`, `ray${k % 2}_back`, Math.abs(p) > 1e-6 ? { axis: "z", angle: p, origin: anchor } : null, "flower");
    }
    for (let k = 0; k < 8; k++) {
      const azRel = 22.5 + k * 45.0;
      this.setPart(-(hDeg + azRel));
      const M = this.local(headW);
      const anchor = add(M, [0.56 * scale, 0.16 * scale + 0.02 * (k % 2), 0]);
      const p = tiltPitch(azRel, 22.5);
      this.pic(add(anchor, [rayLen * 0.42, 0, 0]), [0, 0, 1], [1, 0, 0], rayW * 0.90, rayLen * 0.86,
               `ray${(k + 1) % 2}`, `ray${(k + 1) % 2}_back`, Math.abs(p) > 1e-6 ? { axis: "z", angle: p, origin: anchor } : null, "flower");
    }

    if (addPerch) this.perches.push({ at: r3(add(headW, mul(fv, 2.6))), face: r3(neg(fv)), flower: r3(add(headW, mul(fv, 0.55))) });
    return true;
  }

  // ============================================================================
  // V2 FLOWER 4: AFRICAN LILY / AGAPANTHUS (14-Floret Cobalt Star-Mouth Umbel Globe!)
  // ============================================================================
  agapanthusUmbel3d(hubW, hDeg, mode = "flowering", scale = 1.0, addPerch = true, enforceClear = true) {
    const bR = (mode === "flowering" ? 3.45 : 1.75) * scale;
    if (enforceClear && !this.bloomClears(hubW, bR, bR * 0.85, 0.12)) return false;
    this.bloomSpheres.push([hubW, bR, bR * 0.85]);

    this.setPart(-hDeg);
    const H = this.local(hubW), hr = 0.62 * scale;
    this.box([H[0] - hr, H[1] - hr * 0.80, H[2] - hr], [H[0] + hr, H[1] + hr * 0.80, H[2] + hr], "al_hub", "calyx", null, []);

    const flLen = 3.65 * scale, flW = 1.95 * scale, starSz = 2.05 * scale;
    const placeFloret = (azDeg, leanDeg, varIdx) => {
      this.setPart(-azDeg);
      const O = this.local(hubW);
      if (leanDeg >= 56.25) {
        // Horizontal / gracefully nodding equatorial floret along +X
        const tilt = snapAngle(90.0 - leanDeg);
        const rot = Math.abs(tilt) > 1e-6 ? { axis: "z", angle: tilt, origin: O } : null;
        const c = add(O, [flLen * 0.48, 0, 0]);
        this.pic(c, [0, 0, 1], [1, 0, 0], flW, flLen, `floret${varIdx}`, `floret${varIdx}`, rot, "flower");
        this.pic(c, [0, 1, 0], [1, 0, 0], flW, flLen, `floret${varIdx}`, `floret${varIdx}`, rot, "flower");
        // True 3D 6-petal facing star-mouth rosette right at the trumpet mouth (82% along floret)!
        const mPos = add(O, [flLen * 0.80, 0, 0]);
        this.pic(mPos, [0, 0, 1], [0, 1, 0], starSz, starSz, "star_mouth", "star_mouth", rot, "flower");
      } else {
        // Upper-hemisphere & apex floret rising along +Y tilted outward by leanDeg
        const sn = snapAngle(leanDeg);
        const rot = Math.abs(sn) > 1e-6 ? { axis: "z", angle: -sn, origin: O } : null;
        const c = add(O, [0, flLen * 0.48, 0]);
        this.pic(c, [1, 0, 0], [0, 1, 0], flW, flLen, `floret${varIdx}`, `floret${varIdx}`, rot, "flower");
        this.pic(c, [0, 0, 1], [0, 1, 0], flW, flLen, `floret${varIdx}`, `floret${varIdx}`, rot, "flower");
        const mPos = add(O, [0, flLen * 0.80, 0]);
        this.pic(mPos, [1, 0, 0], [0, 0, -1], starSz, starSz, "star_mouth", "star_mouth", rot, "flower");
      }
    };

    // 14 Radiating Cobalt-Sapphire 3D Star-Mouth Trumpets forming a true spherical fireworks globe!
    // 6 Lower-equator (60 deg apart, nodding gently at 90 deg horizontal!)
    for (let k = 0; k < 6; k++) placeFloret(hDeg + k * 60.0, 90.0, k % 2);
    // 5 Upper-equator (72 deg apart offset 30 deg, flared at 45 deg!)
    for (let k = 0; k < 5; k++) placeFloret(hDeg + 30.0 + k * 72.0, 45.0, (k + 1) % 2);
    // 3 High-crown trumpets (120 deg apart, upright 22.5 deg!)
    for (let k = 0; k < 3; k++) placeFloret(hDeg + 18.0 + k * 120.0, 22.5, k % 2);

    if (addPerch) {
      for (const po of [0, 180]) {
        const r = ((hDeg + po) * Math.PI) / 180, fv = unit([Math.cos(r) * 0.55, 0.84, Math.sin(r) * 0.55]);
        this.perches.push({ at: r3(add(hubW, mul(fv, 4.6))), face: r3(neg(fv)), flower: r3(add(hubW, mul(fv, 2.8))) });
      }
    }
    return true;
  }

  // ---- Serialization & Audit ----
  faceCount() { return this.elements.reduce((s, e) => s + Object.keys(e.faces).length, 0); }
  elementJson(el) {
    const d = {
      from: [r4(el.lo[0] + 8), r4(el.lo[1]), r4(el.lo[2] + 8)],
      to:   [r4(el.hi[0] + 8), r4(el.hi[1]), r4(el.hi[2] + 8)],
      shade: ["stem", "calyx", "fruit", "pod"].includes(el.tag),
      faces: {},
    };
    if (el.rot) d.rotation = { origin: [r4(el.rot.origin[0] + 8), r4(el.rot.origin[1]), r4(el.rot.origin[2] + 8)], axis: el.rot.axis, angle: el.rot.angle };
    for (const [fn, spec] of Object.entries(el.faces)) {
      if (spec.kind === "tile") {
        d.faces[fn] = { uv: this.sheet.uv(spec.tile, 0, 0, 16, 16), texture: "#sheet" };
      } else {
        const [[u0, v0, u1, v1], rotUv] = faceUvTurn(spec.corners);
        const f = { uv: this.sheet.uv(spec.key, u0, v0, u1, v1), texture: "#sheet" };
        if (rotUv) f.rotation = rotUv;
        d.faces[fn] = f;
      }
    }
    return d;
  }
  packForViewer() {
    const els = this.elements.map((el) => { const ej = this.elementJson(el); ej.part = el.part; ej.tag = el.tag; return ej; });
    const pts = this.elements.flatMap((e) => e.points());
    const xs = pts.length ? pts.map((p) => p[0]) : [0], ys = pts.length ? pts.map((p) => p[1]) : [0], zs = pts.length ? pts.map((p) => p[2]) : [0];
    return {
      faces: this.faceCount(),
      parts: new Set(this.elements.map((e) => e.part)).size,
      elements: els,
      perches: this.perches,
      size_b: [Math.round(((Math.max(...xs) - Math.min(...xs)) / 16) * 100) / 100, Math.round((Math.max(...ys) / 16) * 100) / 100, Math.round(((Math.max(...zs) - Math.min(...zs)) / 16) * 100) / 100],
    };
  }
  auditLegality() {
    const errs = [];
    for (let i = 0; i < this.elements.length; i++) {
      const ej = this.elementJson(this.elements[i]);
      for (const side of ["from", "to"]) for (const v of ej[side]) if (v < -16 || v > 32) errs.push(`el#${i} ${this.elements[i].tag}: ${side}=${v} OOB`);
      if (ej.rotation && !LEGAL_ANGLES.includes(ej.rotation.angle)) errs.push(`el#${i}: illegal angle ${ej.rotation.angle}`);
      for (const [fn, fv] of Object.entries(ej.faces)) for (const u of fv.uv) if (u < -1e-4 || u > 16 + 1e-4) errs.push(`el#${i} ${fn}: bad uv ${u}`);
    }
    return errs;
  }
}

// ==============================================================================
// STAGE 1 V2 HERO MACRO & SPECIMEN BUILDERS
// ==============================================================================
function makeHeroMacro(kits, sp) {
  const pl = new Plant(kits[sp], 101);
  if (sp === "sodom_apple") {
    const top = pl.rod([0, 0, 0], 0, 0, 4.2, 0.65, "sa_stem", "stem");
    pl.sodomBloom3d(top, 24, "tilt_out", 1.22, true, false);
    const arm = pl.rod([0, 2.6, 0], 210, 45, 2.5, 0.45, "sa_stem", "stem");
    pl.sodomFruit3d(arm, 210, 1.05);
    pl.setPart(-115); const L = pl.local([0, 1.9, 0]);
    pl.pic(add(L, [2.2, 0, 0]), [0, 0, 1], [1, 0, 0], 2.8, 4.2, "leaf0", "leaf1", { axis: "z", angle: 22.5, origin: L }, "leaf");
  } else if (sp === "lions_ear") {
    const p1 = pl.rod([0, 0, 0], 0, 0, 4.4, 0.62, "le_stem", "stem");
    const p2 = pl.rod(p1, 0, 0, 4.6, 0.56, "le_stem", "stem");
    const p3 = pl.rod(p2, 0, 0, 2.4, 0.46, "le_stem", "stem");
    pl.lionsEarWhorl3d(p1, 12, "full", 1.12, true, false);
    pl.lionsEarWhorl3d(p2, 42, "full", 0.96, true, false);
    pl.lionsEarWhorl3d(p3, 18, "bud", 0.72, false, false);
    for (const az of [0, 180]) { pl.setPart(-az); const L = pl.local([0, 1.8, 0]); pl.pic(add(L, [1.9, 0, 0]), [0, 0, 1], [1, 0, 0], 1.45, 3.6, "leaf", "leaf", { axis: "z", angle: 22.5, origin: L }, "leaf"); }
  } else if (sp === "sun_daisy") {
    const tip = pl.rod([0, 0, 0], 18, 22.5, 6.2, 0.52, "sd_stem", "stem");
    pl.sunDaisyBloom3d(tip, 18, 22.5, 1.22, true, false);
    const btip = pl.rod([0, 0, 0], 210, 45, 4.4, 0.44, "sd_stem", "stem");
    pl.spindleWorld(btip, 210, 22.5, "bud", 2.0, 1.2, "bud");
    for (const [az, v] of [[95, 0], [285, 1], [180, 0]]) { pl.setPart(-az); const L = pl.local([0, 0.45, 0]); pl.pic(add(L, [2.4, 0, 0]), [0, 0, 1], [1, 0, 0], 2.7, 4.6, `leaf${v}`, `leaf${v}`, { axis: "z", angle: 22.5, origin: L }, "leaf"); }
  } else if (sp === "african_lily") {
    const top = pl.rod([0, 0, 0], 12, 0, 7.6, 0.64, "al_stem", "stem");
    pl.agapanthusUmbel3d(top, 12, "flowering", 1.16, true, false);
    for (let k = 0; k < 5; k++) { pl.setPart(-(k * 72 + 18)); const B = pl.local([0, 0.25, 0]); pl.pic(add(B, [0, 2.3, 0]), [0, 0, 1], [0, 1, 0], 1.35, 4.8, `blade${k % 3}`, `blade${k % 3}`, { axis: "z", angle: -45, origin: B }, "leaf"); }
  }
  return pl;
}

function makeHeroSpecimen(kits, sp) {
  const pl = new Plant(kits[sp], 303);
  if (sp === "sodom_apple") {
    const trunk = pl.rod([0, 0, 0], 0, 0, 3.2, 0.82, "sa_stem", "stem");
    [[18,45,5.4,22.5,4.2,"tilt_out"],[96,45,4.8,22.5,3.8,"up"],[168,45,5.2,45,3.8,"tilt_out"],[242,45,4.6,22.5,4.2,"up"],[312,45,5.0,22.5,3.6,"tilt_out"],[54,22.5,6.2,0,3.6,"up"]].forEach(([az,l1,d1,l2,d2,tm], i) => {
      const mid = pl.rod(trunk, az, l1, d1, 0.56, "sa_stem", "stem");
      for (const s of [-52, 52]) { pl.setPart(-(az + s)); const L = pl.local(mid); pl.pic(add(L, [2.05, 0, 0]), [0, 0, 1], [1, 0, 0], 2.75, 4.0, `leaf${i % 2}`, `leaf${(i + 1) % 2}`, { axis: "z", angle: 22.5, origin: L }, "leaf"); }
      const tip = pl.rod(mid, az + (i % 2 ? 12 : -12), l2, d2, 0.42, "sa_stem", "stem");
      pl.sodomBloom3d(tip, az, tm, i % 2 === 0 ? 1.00 : 0.92);
      if (i === 0 || i === 2 || i === 4) pl.sodomFruit3d(mid, az + 18, 0.95);
    });
  } else if (sp === "lions_ear") {
    // 3 sculpted spires with 5 blazing full whorls + 3 top bud crowns (kept well inside soft-herb face budget!)
    const spires = [
      [18,  0,    0,    7.6, 4.8, 4.4, 1.02, 2],
      [138, 22.5, 22.5, 5.4, 4.4, 4.0, 0.92, 2],
      [258, 22.5, 22.5, 5.0, 4.2, 0.0, 0.88, 1],
    ];
    for (const [az, l1, l2, h1, h2, h3, sc, fullCnt] of spires) {
      const r = (az * Math.PI) / 180, base = [Math.cos(r) * 2.1, 0, Math.sin(r) * 2.1];
      const n1 = pl.rod(base, az, l1, h1, 0.58 * sc, "le_stem", "stem");
      for (const lt of [0.38, 0.72]) {
        const lp = add(base, mul(sub(n1, base), lt));
        for (const s of [0, 180]) { pl.setPart(-(az + s + (lt > 0.5 ? 45 : 0))); const L = pl.local(lp); pl.pic(add(L, [1.85 * sc, 0, 0]), [0, 0, 1], [1, 0, 0], 1.35 * sc, 3.7 * sc, "leaf", "leaf", { axis: "z", angle: 22.5, origin: L }, "leaf"); }
      }
      const n2 = pl.rod(n1, az, l2, h2, 0.50 * sc, "le_stem", "stem");
      pl.lionsEarWhorl3d(n2, az + 15, "full", 0.98 * sc);
      let top = n2;
      if (fullCnt >= 2) {
        top = pl.rod(n2, az, 0, h3, 0.42 * sc, "le_stem", "stem");
        pl.lionsEarWhorl3d(top, az + 45, "full", 0.86 * sc);
      }
      const tip = pl.rod(top, az, 0, 2.4 * sc, 0.34 * sc, "le_stem", "stem");
      pl.lionsEarWhorl3d(tip, az + 25, "bud", 0.62 * sc, false);
    }
  } else if (sp === "sun_daisy") {
    for (let k = 0; k < 9; k++) {
      pl.setPart(-(k * 40 + (k % 2 ? 12 : 0)));
      const B = pl.local([0, 0.35, 0]), p = k % 2 === 0 ? 0 : 22.5, ln = k % 2 === 0 ? 4.9 : 4.2;
      pl.pic(add(B, [ln * 0.52, 0, 0]), [0, 0, 1], [1, 0, 0], 2.55, ln, `leaf${k % 2}`, `leaf${k % 2}`, p ? { axis: "z", angle: p, origin: B } : null, "leaf");
    }
    for (const [az, l, ln, ht, sc] of [[18,22.5,8.6,22.5,1.02],[114,45,6.8,22.5,0.94],[216,22.5,7.2,22.5,0.92],[306,0,10.6,0,0.98]]) {
      const r = (az * Math.PI) / 180, tip = pl.rod([Math.cos(r) * 0.95, 0, Math.sin(r) * 0.95], az, l, ln, 0.44, "sd_stem", "stem");
      pl.sunDaisyBloom3d(tip, az, ht, sc);
    }
    const btip = pl.rod([0, 0, 0], 162, 45, 5.2, 0.38, "sd_stem", "stem");
    pl.spindleWorld(btip, 162, 22.5, "bud", 1.9, 1.15, "bud");
  } else if (sp === "african_lily") {
    for (let k = 0; k < 10; k++) {
      pl.setPart(-(k * 36 + (k % 2 ? 8 : 0)));
      const B = pl.local([0, 0.25, 0]), l1 = k % 2 === 0 ? 22.5 : 45, len1 = k % 2 === 0 ? 4.8 : 4.2;
      pl.pic(add(B, [0, len1 * 0.5, 0]), [0, 0, 1], [0, 1, 0], 1.35, len1, `blade${k % 3}`, `blade${k % 3}`, { axis: "z", angle: -l1, origin: B }, "leaf");
      const T1 = pl.local(pl.where([B[0], B[1] + len1, B[2]], { axis: "z", angle: -l1, origin: B }));
      pl.pic(add(T1, [1.85, 0, 0]), [0, 0, 1], [1, 0, 0], 1.15, 3.8, `blade${(k + 1) % 3}`, `blade${(k + 1) % 3}`, k % 2 ? { axis: "z", angle: -22.5, origin: T1 } : null, "leaf");
    }
    for (const [az, l, ln, sc] of [[24, 22.5, 16.0, 1.04], [204, 22.5, 11.8, 0.94]]) {
      const r = (az * Math.PI) / 180, mid = pl.rod([Math.cos(r) * 1.15, 0, Math.sin(r) * 1.15], az, l, ln * 0.55, 0.62 * sc, "al_stem", "stem");
      const top = pl.rod(mid, az, 0, ln * 0.45, 0.52 * sc, "al_stem", "stem");
      pl.agapanthusUmbel3d(top, az, "flowering", sc);
    }
  }
  return pl;
}

function cmdStage1(outJson) {
  const kits = buildKits();
  let ok = true;
  console.log("=== Stage 1 V2 Woodland Flowers High-Detail Remake Audit ===");
  for (const sp of SPECIES) {
    const kit = kits[sp], img = kit.image();
    const macro = makeHeroMacro(kits, sp), spec = makeHeroSpecimen(kits, sp);
    const errs = [...macro.auditLegality(), ...spec.auditLegality()];
    if (img.w % 16 !== 0 || img.h % 16 !== 0) errs.push(`sheet non-multiple-of-16: ${img.w}x${img.h}`);
    if (errs.length) ok = false;
    const spPack = spec.packForViewer();
    console.log(
      `  ${sp.padEnd(13)} | sheet=${String(img.w).padStart(3)}x${String(img.h).padEnd(3)} | macro=${String(macro.faceCount()).padStart(3)}f (${macro.packForViewer().parts}p)` +
      ` | specimen=${String(spec.faceCount()).padStart(3)}f (${spPack.parts}p) size=${JSON.stringify(spPack.size_b)} perches=${spec.perches.length} | errs=${errs.length}`
    );
    errs.slice(0, 6).forEach((e) => console.log("    ERR:", e));
  }
  return ok;
}

if ((process.argv[2] || "stage1") === "stage1") {
  process.exit(cmdStage1(process.argv[3]) ? 0 : 1);
}
