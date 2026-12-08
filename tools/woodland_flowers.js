#!/usr/bin/env node
/**
 * Woodland Flowers Pack V2 — Complete 4-Species Generator, High-Detail 4x4 SSAA Painter,
 * 5 Growth Forms (incl. Flush Cardinal Wall-Huggers), All Lifecycle Stages, 16x16 Item Icons,
 * Automated Zero-Clip Gate & Minecraft 1.21.1 On-Disk Asset Verifier.
 *
 * Species:
 *   1. sodom_apple   — Sodom Apple (Solanum incanum)       [leafy, buds, flowering, fruiting + young, sprout]
 *   2. lions_ear     — Lion's Ear (Leonotis leonurus)      [leafy, buds, early, full, seed + young, sprout]
 *   3. sun_daisy     — African Sun Daisy (Gerbera)         [leafy, buds, flowering, seed + young, sprout]
 *   4. african_lily  — African Lily (Agapanthus africanus) [leafy, buds, flowering, pods + young, sprout]
 *
 * Usage:
 *   node tools/woodland_flowers.js counts   # audit all 4 species x 5 forms x all stages + zero-clip + wall-hugger gate
 *   node tools/woodland_flowers.js game     # export all Minecraft 1.21.1 block/item/data files
 *   node tools/woodland_flowers.js verify   # exhaustive on-disk LilyModelsTest / PlantModelsTest mirror
 */
"use strict";

const fs = require("fs");
const path = require("path");
const zlib = require("zlib");

const ROOT = path.resolve(__dirname, "..");
const ASSETS = path.join(ROOT, "savanna/src/main/resources/assets/antcolonies");
const DATA = path.join(ROOT, "savanna/src/main/resources/data/antcolonies");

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

const STAGES = {
  sodom_apple:  ["leafy", "buds", "flowering", "fruiting"],
  lions_ear:    ["leafy", "buds", "early", "full", "seed"],
  sun_daisy:    ["leafy", "buds", "flowering", "seed"],
  african_lily: ["leafy", "buds", "flowering", "pods"],
};

const OPEN_STAGES = {
  sodom_apple:  new Set(["flowering", "fruiting"]),
  lions_ear:    new Set(["early", "full"]),
  sun_daisy:    new Set(["flowering"]),
  african_lily: new Set(["flowering"]),
};

const PHYSICS = {
  sodom_apple:  { family: "woody_shrub", max_tilt_deg: 16.0, stiffness: 22.0, damping: 0.85, breeze_deg: 2.2, shed_particle: "violet_pollen" },
  lions_ear:    { family: "soft_herb",   max_tilt_deg: 28.0, stiffness: 16.0, damping: 0.83, breeze_deg: 3.6, shed_particle: "orange_pollen" },
  sun_daisy:    { family: "soft_herb",   max_tilt_deg: 24.0, stiffness: 20.0, damping: 0.82, breeze_deg: 3.2, shed_particle: "coral_petal" },
  african_lily: { family: "soft_herb",   max_tilt_deg: 25.0, stiffness: 17.0, damping: 0.85, breeze_deg: 2.8, shed_particle: "cobalt_pollen" },
};

const WALL_FORM = { sodom_apple: 4, lions_ear: 3, sun_daisy: 4, african_lily: 3 };

const FORMS = {
  sodom_apple: [
    { name: "Open Bushy Clump",    seed: 101, style: "bushy" },
    { name: "Tall Forked Stem",    seed: 202, style: "tall" },
    { name: "Low Spreading Patch", seed: 303, style: "low" },
    { name: "Twin Crown",          seed: 404, style: "twin" },
    { name: "Sun-Leaning Wall",    seed: 505, style: "wall" },
  ],
  lions_ear: [
    { name: "Classic Triad Spires", seed: 111, style: "triad" },
    { name: "Tall Cathedral Spire", seed: 222, style: "tall" },
    { name: "Arching Meadow Clump", seed: 333, style: "arch" },
    { name: "Wall-Leaning Spire",   seed: 444, style: "wall" },
    { name: "Twin Clump",           seed: 555, style: "twin" },
  ],
  sun_daisy: [
    { name: "Sunny Crown",        seed: 121, style: "crown" },
    { name: "Tall Graceful Trio", seed: 232, style: "tall" },
    { name: "Low Wide Cushion",   seed: 343, style: "cushion" },
    { name: "Twin Rosette",       seed: 454, style: "twin" },
    { name: "Sun-Leaning Wall",   seed: 565, style: "wall" },
  ],
  african_lily: [
    { name: "Graceful Fountain",  seed: 131, style: "fountain" },
    { name: "Tall Double Scape",  seed: 242, style: "tall" },
    { name: "Wide Arching Clump", seed: 353, style: "wide" },
    { name: "Shade-Leaning Wall", seed: 464, style: "wall" },
    { name: "Twin Rhizome",       seed: 575, style: "twin" },
  ],
};

// ---- RNG & Math ----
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
  const r = (deg * Math.PI) / 180, c = Math.cos(r), s = Math.sin(r), [x, y, z] = v;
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
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]), pngChunk("IHDR", ihdr), pngChunk("IDAT", zlib.deflateSync(raw, { level: 9 })), pngChunk("IEND", Buffer.alloc(0))]);
}

// ---- Approved V2 Botanical Palettes ----
const PAL = Object.fromEntries(Object.entries({
  sa_velvet:"#320b66", sa_deep:"#52189e", sa_royal:"#792ee0", sa_bright:"#a560ff", sa_lilac:"#d8b8ff",
  sa_rib_white:"#f7efff", sa_vein_dk:"#42117d", sa_base_lime:"#6ea838", sa_base_dk:"#385e1c",
  sa_back_dk:"#592b96", sa_back_mid:"#7d4bc2", sa_back_hi:"#a87ee6",
  sa_gold_hi:"#fff570", sa_gold:"#ffd014", sa_gold_warm:"#eb9c08", sa_gold_dk:"#9e5c02",
  sa_pistil:"#b8f078", sa_pistil_dk:"#4e8a28",
  sa_leaf_dk:"#1d4222", sa_leaf_mid:"#336634", sa_leaf_hi:"#528a48", sa_leaf_vein:"#9ec282",
  sa_calyx:"#3b6928", sa_calyx_dk:"#203d16", sa_calyx_hi:"#6b9c43",

  le_throat:"#fff099", le_gold:"#ffc426", le_apricot:"#ff8c14", le_tangerine:"#ff5508", le_scarlet:"#de2b04",
  le_rust:"#941702", le_fuzz:"#fff2d6", le_stamen:"#fff8cc",
  le_calyx_hi:"#72a83c", le_calyx_mid:"#447523", le_calyx_dk:"#254512", le_calyx_tip:"#ad883b",
  le_seed_hi:"#bd9146", le_seed_dk:"#4a2f12",
  le_leaf_dk:"#1c4a1d", le_leaf_mid:"#377529", le_leaf_hi:"#63a63c", le_leaf_rib:"#a8d968",

  sd_ruby:"#99083d", sd_magenta:"#df145c", sd_coral:"#ff386e", sd_sunset:"#ff6e8a", sd_peach:"#ffa47a",
  sd_gold:"#ffda42", sd_back_dk:"#c94769", sd_back_mid:"#f2859c", sd_back_hi:"#ffc2ce",
  sd_eye_black:"#210c08", sd_eye_dk:"#3d1810", sd_eye_warm:"#6e3019", sd_eye_amber:"#e88f14", sd_eye_gold:"#ffda33", sd_eye_hi:"#fff799",
  sd_leaf_dk:"#143b1a", sd_leaf_mid:"#245c27", sd_leaf_hi:"#468736", sd_leaf_rib:"#9bd173",
  sd_puff_hi:"#fffdf5", sd_puff_mid:"#ebe2cc", sd_puff_dk:"#b8a686",

  al_deep:"#151f82", al_indigo:"#2638c7", al_cobalt:"#3d64ff", al_peri:"#7094ff", al_sky:"#a8c5ff", al_ice:"#e6f0ff", al_white:"#ffffff",
  al_anther:"#ffe659", al_ped_dk:"#224d36", al_ped_mid:"#387852", al_ped_tint:"#3b5299",
  al_spathe_hi:"#8cb886", al_spathe_dk:"#2a4d31",
  al_leaf_dk:"#133d29", al_leaf_mid:"#236341", al_leaf_hi:"#3f8f5c", al_leaf_rib:"#7ac289",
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
    if (x < 0 || x >= this.w || y < 0 || y >= this.h) return;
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

// ---- V2 Botanical Painters ----
function paintSodomPetalV2(w, h, variant = 0, back = false) {
  const cx = w / 2, sh = variant * 1.4;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.5 - y) / (h - 1.0); if (t <= 0 || t >= 1) return null;
    const dx = x - cx;
    const baseHalf = (w*0.48)*Math.pow(t,0.28)*Math.pow(1-t,0.78)/(Math.pow(0.264,0.28)*Math.pow(0.736,0.78));
    const ruffle = 0.55*Math.sin(t*16 + sh)*smooth(0.18,0.42,t)*(1-smooth(0.76,0.96,t));
    const half = Math.max(0.4, baseHalf + ruffle);
    if (Math.abs(dx) >= half) return null;
    const q = Math.abs(dx)/half, distEdge = half - Math.abs(dx);
    if (back) {
      let c = mix(PAL.sa_back_dk, PAL.sa_back_mid, 0.35 + 0.40*(dx<0?1:0) + 0.20*t);
      if (Math.abs(dx) < 1.35*(1-0.4*t)) c = mix(c, PAL.sa_back_hi, 0.65);
      if (t < 0.24) c = mix(c, PAL.sa_base_lime, (1-t/0.24)*0.85);
      if (distEdge < 1.4) c = mix(c, PAL.sa_deep, 0.45);
      return c;
    }
    let c = mix(PAL.sa_royal, PAL.sa_bright, 0.35 + 0.48*smooth(0.15,0.80,t));
    if (variant === 1) c = mix(c, PAL.sa_deep, 0.14);
    const edgeK = Math.max(smooth(3.2,0.7,distEdge), smooth(0.80,0.96,t));
    c = mix(c, PAL.sa_deep, edgeK*0.72);
    if (distEdge < 1.25 && t > 0.25 && t < 0.88) c = mix(c, PAL.sa_lilac, 0.42*(0.5+0.5*Math.sin(t*16+sh)));
    if (Math.sin((t*8.5 - Math.abs(dx)*0.32)*Math.PI) > 0.82 && q > 0.22 && q < 0.85 && t > 0.16) c = mix(c, PAL.sa_vein_dk, 0.42);
    const ribW = 2.6*(1-0.58*t);
    if (Math.abs(dx) < ribW) c = mix(c, PAL.sa_rib_white, Math.pow(1-Math.abs(dx)/ribW, 1.4)*(t<0.75?0.86:0.55));
    else if (Math.abs(dx) < ribW*1.55) c = mix(c, PAL.sa_velvet, 0.32*(1-t*0.6));
    if (t < 0.24) { const tk = 1 - smooth(0.04,0.24,t); c = mix(c, Math.abs(dx) < 2.2*(1-t*2.5) ? PAL.sa_base_lime : PAL.sa_velvet, tk*0.88); }
    if (dx < 0 && q < 0.65 && t > 0.25 && t < 0.78) c = mix(c, PAL.sa_lilac, 0.18);
    return c;
  });
}
function paintSodomThroatV2(w, h) {
  const cx=w/2, cy=h/2, R=w*0.48;
  return paintSS(w, h, (x, y) => {
    const dx=x-cx, dy=y-cy, r=Math.hypot(dx,dy), ang=Math.atan2(dy,dx);
    const star = 0.62 + 0.38*Math.pow(0.5+0.5*Math.cos(5*ang), 0.7);
    if (r > R*star) return null;
    const f = r/(R*star);
    let c = mix(PAL.sa_base_dk, PAL.sa_velvet, smooth(0.25,0.75,f));
    if (f < 0.45 && Math.cos(5*ang) > 0.2) c = mix(c, PAL.sa_base_lime, 0.85);
    if (f > 0.68) c = mix(c, PAL.sa_royal, smooth(0.68,1,f));
    return c;
  });
}
function paintSodomAntherConeV2(w, h) {
  const cx = w/2;
  return paintSS(w, h, (x, y) => {
    const t = (h-0.5-y)/(h-1.0); if (t<0||t>1) return null;
    const dx = x - cx;
    if (t > 0.76) {
      const pu = (t-0.76)/0.24, tipR = pu > 0.65 ? 1.35*Math.sin(((pu-0.65)/0.35)*Math.PI)+0.45 : 0.65;
      if (Math.abs(dx) <= tipR) return pu > 0.68 ? mix(PAL.sa_pistil, PAL.sa_rib_white, 0.45) : mix(PAL.sa_pistil_dk, PAL.sa_pistil, 0.5+0.4*(dx<0?1:0));
      return null;
    }
    const u = t/0.78, half = (w*0.42)*(1-0.62*Math.pow(u,1.25))*(0.85+0.15*Math.sin(u*Math.PI));
    if (Math.abs(dx) > Math.max(0.45, half)) return null;
    const q = dx/Math.max(0.45, half), groove = Math.abs(Math.sin(q*Math.PI*1.5));
    let c = mix(PAL.sa_gold_warm, PAL.sa_gold, 0.35+0.65*Math.pow(groove,0.6));
    if (q < 0.15 && groove > 0.55) c = mix(c, PAL.sa_gold_hi, 0.62);
    if (groove < 0.24) c = mix(c, PAL.sa_gold_dk, 0.68);
    if (u < 0.12) c = mix(c, PAL.sa_base_dk, (1-u/0.12)*0.75);
    if (u > 0.88 && groove > 0.5) c = mix(c, PAL.sa_gold_dk, 0.45);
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
    return r < w * 0.20 ? PAL.sa_calyx_dk : mix(PAL.sa_calyx_dk, PAL.sa_calyx_hi, 0.35 + 0.55 * (r / Math.max(1, lim)));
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
    let c = mix(PAL.sa_deep, PAL.sa_bright, 0.35 + 0.55 * ((t - 0.48) / 0.52));
    if (Math.abs(dx) < 0.85) c = mix(c, PAL.sa_lilac, 0.45);
    return c;
  });
}
function paintLionsEarHoodV2(w, h, variant = 0) {
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.5 - y) / (h - 1.0); if (t < 0 || t > 1) return null;
    const archX = w * 0.34 + w * (variant === 0 ? 0.34 : 0.28) * Math.pow(t, 1.35);
    const dx = x - archX;
    let bodyW = (w * 0.22) * (0.48 + 0.62 * Math.pow(Math.sin(Math.PI * clamp(t * 0.88 + 0.08)), 0.68));
    if (t > 0.68) bodyW *= (1 - smooth(0.68, 1, t) * 0.72);
    const lip = (t > 0.44 && t < 0.68) ? (w * 0.10) * Math.sin(((t - 0.44) / 0.24) * Math.PI) : 0;
    const minDx = -bodyW * 0.72 - lip, maxDx = bodyW * 1.08;
    if (dx < minDx || dx > maxDx) {
      if (t > 0.64 && t < 0.86 && dx < minDx && dx > minDx - w * 0.10) return mix(PAL.le_gold, PAL.le_stamen, smooth(0.64, 0.84, t));
      return null;
    }
    const rel = (dx - minDx) / Math.max(0.5, maxDx - minDx);
    let c = mix(PAL.le_gold, variant === 0 ? PAL.le_tangerine : PAL.le_apricot, smooth(0.06, 0.44, t));
    if (t > 0.38) c = mix(c, PAL.le_scarlet, smooth(0.38, 0.92, t) * (variant === 0 ? 0.62 : 0.44));
    if (rel < 0.28 && t > 0.32 && t < 0.76) c = mix(c, PAL.le_gold, 0.62);
    if (rel > 0.26 && rel < 0.48) c = mix(c, PAL.le_rust, 0.32);
    if (rel > 0.72 && t > 0.16) c = mix(c, PAL.le_fuzz, smooth(0.72, 0.98, rel) * 0.68 * (0.70 + 0.30 * Math.sin(t * 26 + variant * 2)));
    if (t > 0.86) c = mix(c, PAL.le_fuzz, smooth(0.86, 1, t) * 0.50);
    if (t < 0.14) c = mix(c, PAL.le_calyx_hi, (1 - t / 0.14) * 0.82);
    return c;
  });
}
function paintLionsEarBractV2(w, h, seedMode = false) {
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.3 - y) / (h - 0.6); if (t < 0 || t > 1) return null;
    const lim = 0.36 + 0.64 * Math.pow(Math.max(0, 1 - Math.abs(((x / w) * 4 % 1) - 0.5) * 1.9), 0.75);
    if (t > lim) return null;
    if (seedMode) return t > lim - 0.18 ? PAL.le_fuzz : mix(PAL.le_seed_dk, PAL.le_seed_hi, 0.25 + 0.65 * t);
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
function paintDaisyRayV2(w, h, variant = 0, back = false) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.4 - y) / (h - 0.8); if (t <= 0 || t >= 1) return null;
    const dx = x - cx, half = (w * 0.44) * Math.pow(t, 0.42) * Math.pow(1 - t, 0.72) / (Math.pow(0.368, 0.42) * Math.pow(0.632, 0.72));
    if (Math.abs(dx) > Math.max(0.38, half)) return null;
    const q = Math.abs(dx) / Math.max(0.38, half);
    if (back) {
      let c = mix(PAL.sd_back_dk, PAL.sd_back_mid, 0.35 + 0.45 * (dx < 0 ? 1 : 0));
      if (Math.abs(dx) < 1.1) c = mix(c, PAL.sd_back_hi, 0.55);
      if (t < 0.22) c = mix(c, PAL.sd_gold, (1 - t / 0.22) * 0.65);
      return c;
    }
    let c = mix(PAL.sd_peach, PAL.sd_coral, smooth(0.08, 0.42, t));
    if (t > 0.38) c = mix(c, PAL.sd_magenta, smooth(0.38, 0.92, t) * (variant === 0 ? 0.74 : 0.92));
    if (variant === 1) c = mix(c, PAL.sd_sunset, 0.22);
    const flute = Math.cos(q * Math.PI * 2.5);
    if (t > 0.14 && t < 0.92) {
      if (flute > 0.45) c = mix(c, PAL.sd_sunset, 0.34 * flute);
      else if (flute < -0.45) c = mix(c, PAL.sd_ruby, 0.34 * (-flute));
    }
    if (t < 0.24) {
      c = mix(c, PAL.sd_gold, (1 - smooth(0.04, 0.24, t)) * 0.88);
      if (t < 0.10) c = mix(c, PAL.sd_ruby, (1 - t / 0.10) * 0.55);
    }
    if (t > 0.86) c = mix(c, PAL.sd_ruby, smooth(0.86, 1, t) * 0.42);
    return c;
  });
}
function paintDaisyEyeDiscV2(w, h, innerDome = false) {
  const cx = w / 2, cy = h / 2, R = w * 0.48;
  return paintSS(w, h, (x, y) => {
    const dx = x - cx, dy = y - cy, r = Math.hypot(dx, dy), ang = Math.atan2(dy, dx), sc = 0.93 + 0.07 * Math.cos(14 * ang);
    if (r > R * sc) return null;
    const f = r / (R * sc), bumps = 0.5 + 0.5 * Math.sin(f * 26) * Math.cos(14 * ang + f * 10);
    if (innerDome) {
      let c = mix(PAL.sd_eye_black, PAL.sd_eye_warm, 0.28 + 0.45 * bumps);
      if (f > 0.66) c = mix(c, PAL.sd_eye_gold, smooth(0.66, 0.92, f) * (0.65 + 0.35 * bumps));
      if (dx < 0 && dy < 0 && f < 0.55) c = mix(c, PAL.sd_eye_warm, 0.28);
      return c;
    }
    if (f < 0.52) return mix(PAL.sd_eye_black, PAL.sd_eye_dk, bumps * 0.7);
    let c = mix(PAL.sd_eye_amber, PAL.sd_eye_gold, 0.35 + 0.65 * bumps);
    if (f > 0.72 && bumps > 0.52) c = mix(c, PAL.sd_eye_hi, 0.72);
    if (f > 0.90) c = mix(c, PAL.sd_ruby, 0.45);
    return c;
  });
}
function paintDaisyFloretCrownV2(w, h) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.3 - y) / (h - 0.6); if (t < 0 || t > 1) return null;
    const dx = Math.abs(x - cx) / (w * 0.48); if (dx > 1) return null;
    if (dx < 0.48) return t > 0.52 * (1 - dx) ? null : mix(PAL.sd_eye_black, PAL.sd_eye_warm, t * 1.4);
    const sp = 0.5 + 0.5 * Math.cos((dx - 0.55) * Math.PI * 5);
    if (t > 0.35 + 0.62 * sp) return null;
    return t > 0.65 ? PAL.sd_eye_hi : mix(PAL.sd_eye_amber, PAL.sd_eye_gold, t);
  });
}
function paintDaisyPuffV2(w, h) {
  const cx = w / 2, cy = h / 2, R = w * 0.48;
  return paintSS(w, h, (x, y) => {
    const dx = x - cx, dy = y - cy, r = Math.hypot(dx, dy) / R; if (r > 1) return null;
    const ang = Math.atan2(dy, dx), sp = 0.5 + 0.5 * Math.cos(14 * ang);
    if (r > 0.55 && sp < (r - 0.44) * 1.55) return null;
    if (r < 0.22) return mix(PAL.sd_eye_dk, PAL.sd_eye_warm, r * 3);
    let c = mix(PAL.sd_puff_dk, PAL.sd_puff_hi, smooth(0.18, 0.85, r));
    if (r > 0.75) c = PAL.sd_puff_hi;
    return c;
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
    return t < 0.52 ? mix(PAL.sd_leaf_dk, PAL.sd_leaf_hi, 0.35 + 0.45 * (dx < 0 ? 1 : 0)) : mix(PAL.sd_magenta, PAL.sd_sunset, 0.35 + 0.55 * ((t - 0.52) / 0.48));
  });
}
function paintDaisyCalyxCup(w, h) {
  const cx = w / 2, cy = h / 2, R = w * 0.47;
  return paintSS(w, h, (x, y) => {
    const dx = x - cx, dy = y - cy, r = Math.hypot(dx, dy), lim = R * (0.72 + 0.28 * Math.max(0, Math.cos(8 * Math.atan2(dy, dx))));
    return r > lim ? null : mix(PAL.sd_leaf_dk, PAL.sd_leaf_hi, 0.3 + 0.55 * (r / lim));
  });
}
function paintAgapanthusFloretV2(w, h, variant = 0) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.4 - y) / (h - 0.8); if (t < 0 || t > 1) return null;
    const dx = x - cx;
    if (t < 0.34) {
      if (Math.abs(dx) > w * (0.075 + 0.045 * smooth(0.24, 0.34, t))) return null;
      let c = mix(PAL.al_ped_dk, PAL.al_ped_mid, 0.45 + 0.4 * (dx < 0 ? 1 : 0));
      if (t > 0.24) c = mix(c, PAL.al_ped_tint, smooth(0.24, 0.34, t) * 0.85);
      return c;
    }
    if (t > 0.84) {
      const su = (t - 0.84) / 0.16;
      for (const sx of [-w * 0.14, 0, w * 0.14]) {
        const fx = sx * (0.65 + 0.50 * su), rad = su > 0.55 ? 1.15 : 0.82;
        if (Math.abs(dx - fx) < rad) return su > 0.55 ? (sx === 0 ? PAL.al_white : PAL.al_anther) : PAL.al_ice;
      }
      return null;
    }
    const u = (t - 0.34) / 0.50;
    let half;
    if (u < 0.45) half = w * (0.12 + 0.20 * Math.pow(u / 0.45, 0.85));
    else {
      half = w * (0.32 + 0.17 * Math.sin(((u - 0.45) / 0.55) * Math.PI * 0.72));
      if (u > 0.82) half *= (1 - smooth(0.82, 1, u) * 0.45) * (0.72 + 0.28 * Math.cos((dx / Math.max(1, w * 0.18)) * Math.PI));
    }
    if (Math.abs(dx) > Math.max(0.4, half)) return null;
    const q = Math.abs(dx) / Math.max(0.4, half);
    let c = mix(PAL.al_deep, PAL.al_cobalt, smooth(0, 0.46, u));
    if (u > 0.38) c = mix(c, PAL.al_peri, smooth(0.38, 0.82, u) * (variant === 0 ? 0.82 : 0.94));
    if (u > 0.72) c = mix(c, PAL.al_ice, smooth(0.72, 1, u) * 0.88);
    if (Math.abs(dx) < 1.85 * (1 - 0.25 * u)) c = mix(c, PAL.al_indigo, 0.72 * (1 - smooth(0.78, 1, u)));
    if (Math.abs(q - 0.55) < 0.12 && u > 0.35) c = mix(c, PAL.al_deep, 0.48);
    if (dx < 0 && q > 0.25 && q < 0.75 && u > 0.35) c = mix(c, PAL.al_sky, 0.28);
    return c;
  });
}
function paintAgapanthusStarMouthV2(w, h) {
  const cx = w / 2, cy = h / 2, R = w * 0.48;
  return paintSS(w, h, (x, y) => {
    const dx = x - cx, dy = y - cy, r = Math.hypot(dx, dy), ang = Math.atan2(dy, dx);
    const lim = R * (0.46 + 0.54 * Math.pow(0.5 + 0.5 * Math.cos(6 * ang), 0.75));
    if (r > lim) return null;
    const f = r / lim;
    let c = mix(PAL.al_deep, PAL.al_cobalt, smooth(0.18, 0.62, f));
    if (f > 0.55) c = mix(c, PAL.al_ice, smooth(0.55, 0.98, f) * 0.85);
    if (Math.pow(Math.max(0, Math.cos(6 * ang)), 8) > 0.5 && f > 0.25 && f < 0.88) c = mix(c, PAL.al_indigo, 0.70);
    if (r < R * 0.28) {
      if (r > R * 0.14 && Math.pow(Math.max(0, Math.cos(6 * ang + 0.52)), 6) > 0.55) return PAL.al_anther;
      if (r < R * 0.10) return PAL.al_white;
    }
    return c;
  });
}
function paintAgapanthusBudHeadV2(w, h) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.3 - y) / (h - 0.6); if (t < 0 || t > 1) return null;
    const dx = x - cx;
    let half = (w * 0.45) * Math.pow(Math.sin(Math.PI * clamp(t * 0.88 + 0.06)), 0.62);
    if (t > 0.65) half *= (1 - smooth(0.65, 1, t) * 0.75);
    if (Math.abs(dx) > Math.max(0.35, half)) return null;
    if (t < 0.42) return mix(PAL.al_spathe_dk, PAL.al_spathe_hi, 0.35 + 0.48 * (dx < 0 ? 1 : 0));
    let c = mix(PAL.al_deep, PAL.al_peri, 0.30 + 0.62 * ((t - 0.42) / 0.58));
    if (Math.abs(dx) < 1.1 && t < 0.78) c = mix(c, PAL.al_spathe_hi, 0.55);
    if (t > 0.82) c = mix(c, PAL.al_ice, 0.55);
    return c;
  });
}
function paintAgapanthusBlade(w, h, variant = 0) {
  const cx = w / 2;
  return paintSS(w, h, (x, y) => {
    const t = (h - 0.2 - y) / (h - 0.4); if (t < 0 || t > 1) return null;
    const dx = (x - cx) - (variant === 1 ? 0.55 : variant === 2 ? -0.45 : 0) * t * t, half = (w * 0.44) * (1 - 0.68 * t * t);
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
  sd.add("puff", 20, 20, () => paintDaisyPuffV2(20, 20));
  sd.sheet.pack();

  const al = new Kit("african_lily");
  [["al_stem", 41], ["al_hub", 42], ["al_pod", 43]].forEach(([n, s]) => al.add(n, 16, 16, () => paintTile(n, s)));
  for (let v = 0; v < 2; v++) al.add(`floret${v}`, 20, 32, () => paintAgapanthusFloretV2(20, 32, v));
  al.add("star_mouth", 18, 18, () => paintAgapanthusStarMouthV2(18, 18));
  al.add("bud_head", 16, 22, () => paintAgapanthusBudHeadV2(16, 22));
  for (let v = 0; v < 3; v++) al.add(`blade${v}`, 10, 26, () => paintAgapanthusBlade(10, 26, v));
  al.sheet.pack();

  return { sodom_apple: sa, lions_ear: le, sun_daisy: sd, african_lily: al };
}

// ---- Minecraft-Legal Element & Plant Builder ----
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
  constructor(kit, seed) { this.kit = kit; this.sheet = kit.sheet; this.rng = makeRng(seed); this.elements = []; this.perches = []; this.bloomSpheres = []; this.rejected = 0; this.part = 0; this.facing = null; }
  setPart(d) { this.part = quantPart(d); }
  where(p, rot = null) { return inPart(turned(p, rot), this.part); }
  local(p) { return turnVec(p, "y", -this.part); }
  bloomClears(c, rH, rV = null, pad = 0.14) {
    const rv = rV == null ? rH : rV;
    for (const [co, roH, roV] of this.bloomSpheres) {
      if (Math.hypot(c[0] - co[0], c[2] - co[2]) < rH + roH + pad && Math.abs(c[1] - co[1]) < rv + roV + pad) {
        this.rejected++;
        return false;
      }
    }
    return true;
  }
  bloomClipReport() {
    let clips = 0, minGap = 99;
    for (let i = 0; i < this.bloomSpheres.length; i++) {
      const [c1, h1, v1] = this.bloomSpheres[i];
      for (let j = i + 1; j < this.bloomSpheres.length; j++) {
        const [c2, h2, v2] = this.bloomSpheres[j];
        const dh = Math.hypot(c1[0] - c2[0], c1[2] - c2[2]) - (h1 + h2);
        const dv = Math.abs(c1[1] - c2[1]) - (v1 + v2);
        const gap = Math.max(dh, dv);
        if (gap < minGap) minGap = gap;
        if (gap < 0) clips++;
      }
    }
    return [clips, this.bloomSpheres.length >= 2 ? Math.round(minGap * 100) / 100 : 99];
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

  // ---- Approved V2 3D Blooms ----
  sodomBloom3d(baseW, hDeg, tiltMode = "tilt_out", scale = 1.0, addPerch = true, enforceClear = true) {
    const pedLen = 1.45 * scale, petalLen = 2.55 * scale, petalW = 1.98 * scale;
    const lean = tiltMode === "up" ? 0.0 : tiltMode === "tilt_out" ? 22.5 : 45.0;
    this.setPart(-hDeg); const p0 = this.local(baseW);
    const rotT = Math.abs(lean) > 1e-6 ? { axis: "z", angle: -lean, origin: p0 } : null;
    const hubPred = this.where([p0[0], p0[1] + pedLen, p0[2]], rotT), bloomR = petalLen * 0.85;
    if (enforceClear && !this.bloomClears(hubPred, bloomR, bloomR * 0.60, 0.12)) return false;

    const hub = this.rod(baseW, hDeg, lean, pedLen, 0.40 * scale, "sa_stem", "stem", ["down"]);
    this.bloomSpheres.push([hub, bloomR, bloomR * 0.60]);
    this.setPart(-hDeg); const H = this.local(hub), rotH = Math.abs(lean) > 1e-6 ? { axis: "z", angle: -lean, origin: H } : null;

    this.pic(add(H, [0, -0.14 * scale, 0]), [1, 0, 0], [0, 0, -1], 2.00 * scale, 2.00 * scale, "calyx_star", "calyx_star", rotH, "calyx");
    this.pic(add(H, [0, 0.06 * scale, 0]), [1, 0, 0], [0, 0, -1], 1.80 * scale, 1.80 * scale, "throat", null, rotH, "flower");
    const anH = 1.90 * scale, anW = 1.24 * scale, anC = add(H, [0, anH * 0.46, 0]);
    this.pic(anC, [1, 0, 0], [0, 1, 0], anW, anH, "anther", "anther", rotH, "stamen");
    this.pic(anC, [0, 0, 1], [0, 1, 0], anW, anH, "anther", "anther", rotH, "stamen");

    const r = (hDeg * Math.PI) / 180;
    const pitches = tiltMode === "up" ? [22.5,22.5,22.5,22.5,22.5] : tiltMode === "tilt_out" ? [0,22.5,45,45,22.5] : [-22.5,0,45,45,0];
    const azOff = tiltMode === "up" ? this.rng() * 72 : 0;
    const fv = tiltMode === "up" ? [0, 1, 0] : tiltMode === "tilt_out" ? unit([Math.cos(r) * 0.42, 0.91, Math.sin(r) * 0.42]) : unit([Math.cos(r) * 0.72, 0.69, Math.sin(r) * 0.72]);
    for (let k = 0; k < 5; k++) {
      this.setPart(-(hDeg + azOff + k * 72));
      const M = this.local(hub), a = add(M, [0, 0.04 * (k % 3), 0]), p = pitches[k];
      this.pic(add(a, [petalLen * 0.44, 0, 0]), [0, 0, 1], [1, 0, 0], petalW, petalLen, `petal${k % 2}`, `petal${k % 2}_back`, Math.abs(p) > 1e-6 ? { axis: "z", angle: p, origin: a } : null, "flower");
    }
    if (addPerch) this.perches.push({ at: r3(add(hub, mul(fv, 2.7))), face: r3(neg(fv)), flower: r3(hub) });
    return true;
  }

  sodomFruit3d(baseW, hDeg, scale = 1.0) {
    const pe = this.rod(baseW, hDeg, 67.5, 1.15 * scale, 0.36 * scale, "sa_stem", "stem", ["down"]);
    this.setPart(-hDeg); const P = this.local(pe), r = 1.12 * scale, cy = P[1] - r * 0.92;
    this.box([P[0] - r * 0.86, cy - r * 0.96, P[2] - r * 0.86], [P[0] + r * 0.86, cy + r * 0.96, P[2] + r * 0.86], "sa_apple", "fruit", null, []);
    this.box([P[0] - r * 1.02, cy - r * 0.56, P[2] - r * 1.02], [P[0] + r * 1.02, cy + r * 0.56, P[2] + r * 1.02], "sa_apple", "fruit", null, []);
    this.pic([P[0], cy + r * 0.98, P[2]], [1, 0, 0], [0, 0, -1], 2.10 * scale, 2.10 * scale, "calyx_star", "calyx_star", null, "calyx");
  }

  lionsEarWhorl3d(cW, hDeg, mode = "full", scale = 1.0, addPerch = true, enforceClear = true) {
    const hoodLen = 2.60 * scale, hoodW = 1.60 * scale;
    const bRH = mode === "full" ? (hoodLen + 0.70 * scale) : (1.28 * scale);
    const bRV = mode === "full" ? (1.52 * scale) : (1.05 * scale);
    if (enforceClear && !this.bloomClears(cW, bRH, bRV, 0.08)) return false;
    this.bloomSpheres.push([cW, bRH, bRV]);

    const isSeed = mode === "seed", coreTile = isSeed ? "le_seed" : "le_calyx", brKey = isSeed ? "bract_seed" : "bract";
    const rC = (isSeed ? 1.08 : 0.95) * scale, hC = (isSeed ? 0.92 : 0.80) * scale;
    for (const po of [0, 45]) { this.setPart(-(hDeg + po)); const C = this.local(cW); this.box([C[0] - rC, C[1] - hC, C[2] - rC], [C[0] + rC, C[1] + hC, C[2] + rC], coreTile, "calyx", null, ["down", "up"]); }
    for (let k = 0; k < 3; k++) { this.setPart(-(hDeg + k * 60 + 15)); const C = this.local(cW); this.pic(add(C, [0, 0.15 * scale, 0]), [1, 0, 0], [0, 1, 0], 2.80 * scale, 1.72 * scale, brKey, brKey, null, "calyx"); }
    if (mode === "bud") {
      for (let k = 0; k < 5; k++) { this.setPart(-(hDeg + k * 72)); const C = this.local(cW), a = add(C, [rC * 0.65, hC * 0.25, 0]); this.pic(add(a, [0.65 * scale, 0, 0]), [0, 1, 0], [1, 0, 0], hoodW * 0.65, hoodLen * 0.48, `hood${k % 2}`, `hood${k % 2}`, { axis: "z", angle: 45, origin: a }, "flower"); }
      return true;
    }
    if (mode === "full") {
      for (let k = 0; k < 6; k++) { this.setPart(-(hDeg + k * 60)); const C = this.local(cW), a = add(C, [rC * 0.68, -0.10 * scale, 0]); this.pic(add(a, [hoodLen * 0.46, 0, 0]), [0, 1, 0], [1, 0, 0], hoodW, hoodLen, `hood${k % 2}`, `hood${k % 2}`, { axis: "z", angle: 22.5, origin: a }, "flower"); }
      for (let k = 0; k < 6; k++) { this.setPart(-(hDeg + 30 + k * 60)); const C = this.local(cW), a = add(C, [rC * 0.56, hC * 0.44, 0]); this.pic(add(a, [hoodLen * 0.42, 0, 0]), k % 2 === 0 ? [0, 0, 1] : [0, 1, 0], [1, 0, 0], hoodW * 0.92, hoodLen * 0.88, `hood${(k + 1) % 2}`, `hood${(k + 1) % 2}`, { axis: "z", angle: 45, origin: a }, "flower"); }
      if (addPerch) { const r = (hDeg * Math.PI) / 180, fv = unit([Math.cos(r), 0.25, Math.sin(r)]); this.perches.push({ at: r3(add(cW, mul(fv, 3.2))), face: r3(neg(fv)), flower: r3(add(cW, mul(fv, 1.4))) }); }
    }
    return true;
  }

  sunDaisyBloom3d(headW, hDeg, tiltDeg = 0.0, scale = 1.0, addPerch = true, enforceClear = true) {
    const rayLen = 2.40 * scale, rayW = 1.16 * scale, bRH = rayLen + 0.70 * scale, bRV = 1.20 * scale;
    if (enforceClear && !this.bloomClears(headW, bRH, bRV, 0.12)) return false;
    this.bloomSpheres.push([headW, bRH, bRV]);
    const sn = snapAngle(tiltDeg); this.setPart(-hDeg); const H = this.local(headW), rotH = Math.abs(sn) > 1e-6 ? { axis: "z", angle: -sn, origin: H } : null;
    this.pic(add(H, [0, -0.18 * scale, 0]), [1, 0, 0], [0, 0, -1], 2.20 * scale, 2.20 * scale, "calyx_cup", "calyx_cup", rotH, "calyx");
    this.pic(add(H, [0, 0.14 * scale, 0]), [1, 0, 0], [0, 0, -1], 2.40 * scale, 2.40 * scale, "eye_ring", null, rotH, "eye");
    this.pic(add(H, [0, 0.36 * scale, 0]), [1, 0, 0], [0, 0, -1], 1.70 * scale, 1.70 * scale, "eye_dome", null, rotH, "eye");
    this.pic(add(H, [0, 0.36 * scale, 0]), [1, 0, 0], [0, 1, 0], 1.82 * scale, 0.80 * scale, "floret_crown", "floret_crown", rotH, "eye");
    this.pic(add(H, [0, 0.36 * scale, 0]), [0, 0, 1], [0, 1, 0], 1.82 * scale, 0.80 * scale, "floret_crown", "floret_crown", rotH, "eye");

    const r = (hDeg * Math.PI) / 180, fv = Math.abs(sn) < 1e-6 ? [0, 1, 0] : unit([Math.cos(r) * 0.40, 0.92, Math.sin(r) * 0.40]);
    const tp = (azRel, bp) => Math.abs(sn) < 1e-6 ? bp : snapAngle(bp - sn * Math.cos((azRel * Math.PI) / 180));
    for (let k = 0; k < 8; k++) { const ar = k * 45; this.setPart(-(hDeg + ar)); const M = this.local(headW), a = add(M, [0.56 * scale, 0.04 * scale + 0.02 * (k % 2), 0]), p = tp(ar, 0); this.pic(add(a, [rayLen * 0.48, 0, 0]), [0, 0, 1], [1, 0, 0], rayW, rayLen, `ray${k % 2}`, `ray${k % 2}_back`, Math.abs(p) > 1e-6 ? { axis: "z", angle: p, origin: a } : null, "flower"); }
    for (let k = 0; k < 8; k++) { const ar = 22.5 + k * 45; this.setPart(-(hDeg + ar)); const M = this.local(headW), a = add(M, [0.54 * scale, 0.16 * scale + 0.02 * (k % 2), 0]), p = tp(ar, 22.5); this.pic(add(a, [rayLen * 0.42, 0, 0]), [0, 0, 1], [1, 0, 0], rayW * 0.90, rayLen * 0.86, `ray${(k + 1) % 2}`, `ray${(k + 1) % 2}_back`, Math.abs(p) > 1e-6 ? { axis: "z", angle: p, origin: a } : null, "flower"); }
    if (addPerch) this.perches.push({ at: r3(add(headW, mul(fv, 2.5))), face: r3(neg(fv)), flower: r3(add(headW, mul(fv, 0.55))) });
    return true;
  }

  sunDaisyPuff3d(headW, scale = 1.0) {
    const sz = 3.25 * scale, rc = 0.50 * scale;
    this.setPart(0); const H = this.local(headW);
    this.box([H[0] - rc, H[1] - rc, H[2] - rc], [H[0] + rc, H[1] + rc, H[2] + rc], "sd_puff", "seed", null, []);
    this.pic(H, [1, 0, 0], [0, 1, 0], sz, sz, "puff", "puff", null, "seed");
    this.pic(H, [0, 0, 1], [0, 1, 0], sz, sz, "puff", "puff", null, "seed");
    this.pic(H, [1, 0, 0], [0, 0, -1], sz * 0.95, sz * 0.95, "puff", "puff", null, "seed");
  }

  agapanthusUmbel3d(hubW, hDeg, mode = "flowering", scale = 1.0, addPerch = true, enforceClear = true) {
    const bR = (mode === "flowering" ? 3.35 : 1.75) * scale;
    if (enforceClear && !this.bloomClears(hubW, bR, bR * 0.82, 0.12)) return false;
    this.bloomSpheres.push([hubW, bR, bR * 0.82]);

    this.setPart(-hDeg); const H = this.local(hubW);
    if (mode === "bud") {
      this.spindleWorld(add(hubW, [0, -0.35 * scale, 0]), hDeg, 0, "bud_head", 3.5 * scale, 2.4 * scale, "bud");
      return true;
    }
    const hr = 0.62 * scale;
    this.box([H[0] - hr, H[1] - hr * 0.80, H[2] - hr], [H[0] + hr, H[1] + hr * 0.80, H[2] + hr], "al_hub", "calyx", null, []);
    if (mode === "pods") {
      for (let k = 0; k < 6; k++) {
        const az = hDeg + k * 60, lean = k % 2 === 0 ? 45 : 22.5;
        const pe = this.rod(hubW, az, lean, 1.35 * scale, 0.28 * scale, "al_stem", "stem", ["down"]);
        this.rod(pe, az, lean, 1.65 * scale, 0.68 * scale, "al_pod", "pod", []);
      }
      return true;
    }
    const flLen = 3.55 * scale, flW = 1.92 * scale, starSz = 2.00 * scale;
    const placeFl = (azDeg, lDeg, v) => {
      this.setPart(-azDeg); const O = this.local(hubW);
      if (lDeg >= 56.25) {
        const tilt = snapAngle(90 - lDeg), rot = Math.abs(tilt) > 1e-6 ? { axis: "z", angle: tilt, origin: O } : null, c = add(O, [flLen * 0.48, 0, 0]);
        this.pic(c, [0, 0, 1], [1, 0, 0], flW, flLen, `floret${v}`, `floret${v}`, rot, "flower");
        this.pic(c, [0, 1, 0], [1, 0, 0], flW, flLen, `floret${v}`, `floret${v}`, rot, "flower");
        this.pic(add(O, [flLen * 0.80, 0, 0]), [0, 0, 1], [0, 1, 0], starSz, starSz, "star_mouth", "star_mouth", rot, "flower");
      } else {
        const sn = snapAngle(lDeg), rot = Math.abs(sn) > 1e-6 ? { axis: "z", angle: -sn, origin: O } : null, c = add(O, [0, flLen * 0.48, 0]);
        this.pic(c, [1, 0, 0], [0, 1, 0], flW, flLen, `floret${v}`, `floret${v}`, rot, "flower");
        this.pic(c, [0, 0, 1], [0, 1, 0], flW, flLen, `floret${v}`, `floret${v}`, rot, "flower");
        this.pic(add(O, [0, flLen * 0.80, 0]), [1, 0, 0], [0, 0, -1], starSz, starSz, "star_mouth", "star_mouth", rot, "flower");
      }
    };
    for (let k = 0; k < 6; k++) placeFl(hDeg + k * 60, 90.0, k % 2);
    for (let k = 0; k < 5; k++) placeFl(hDeg + 30 + k * 72, 45.0, (k + 1) % 2);
    for (let k = 0; k < 3; k++) placeFl(hDeg + 18 + k * 120, 22.5, k % 2);
    if (addPerch) {
      for (const po of [0, 180]) {
        const r = ((hDeg + po) * Math.PI) / 180, fv = unit([Math.cos(r) * 0.55, 0.84, Math.sin(r) * 0.55]);
        this.perches.push({ at: r3(add(hubW, mul(fv, 4.4))), face: r3(neg(fv)), flower: r3(add(hubW, mul(fv, 2.6))) });
      }
    }
    return true;
  }

  // ---- Bounds, Outlines, Guards, Serialization ----
  faceCount() { return this.elements.reduce((s, e) => s + Object.keys(e.faces).length, 0); }
  samplePoints() { return this.elements.flatMap((e) => e.points()); }
  outline() {
    const pts = this.samplePoints();
    if (!pts.length) return [[-4, 0, -4, 4, 8, 4]];
    const ys = pts.map((p) => p[1]);
    const yMin = Math.max(0.0, Math.min(...ys)), yMax = Math.max(yMin + 2.0, Math.max(...ys));
    const bands = [];
    for (let b = 0; b < 3; b++) {
      const a = yMin + (yMax - yMin) * (b / 3), c = yMin + (yMax - yMin) * ((b + 1) / 3);
      const inB = pts.filter((p) => p[1] >= a - 0.5 && p[1] <= c + 0.5);
      if (!inB.length) continue;
      const xs = inB.map((p) => p[0]), zs = inB.map((p) => p[2]);
      bands.push([
        r4(Math.max(-23.5, Math.min(...xs))), r4(a), r4(Math.max(-23.5, Math.min(...zs))),
        r4(Math.min(23.5, Math.max(...xs))), r4(Math.min(31.5, c)), r4(Math.min(23.5, Math.max(...zs))),
      ]);
    }
    return bands.length ? bands : [[-4, 0, -4, 4, 8, 4]];
  }
  guards() {
    const cells = new Set();
    const mark = (p) => {
      const bx = (p[0] + 8.0) / 16.0, by = p[1] / 16.0, bz = (p[2] + 8.0) / 16.0;
      const gx = bx < -0.03 ? -1 : bx > 1.03 ? 1 : 0;
      const gy = by > 1.03 ? 1 : 0;
      const gz = bz < -0.03 ? -1 : bz > 1.03 ? 1 : 0;
      if (gx !== 0 || gy !== 0 || gz !== 0) cells.add(`${gx},${gy},${gz}`);
    };
    for (const p of this.samplePoints()) mark(p);
    for (const pr of this.perches) mark(pr.flower);
    return [...cells].map((k) => k.split(",").map(Number));
  }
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
// STAGE 2: ALL 4 SPECIES x 5 FORMS x ALL STAGES + YOUNG + SPROUT
// ==============================================================================
function buildSodomApple(kits, form, size = "grown", stage = "flowering") {
  const pl = new Plant(kits.sodom_apple, form.seed);
  const st = form.style;
  if (st === "wall") pl.facing = 0.0;

  if (size === "sprout") {
    const t = pl.rod([0, 0, 0], 18, 0, 2.8, 0.45, "sa_stem", "stem");
    for (const [az, v] of [[30, 0], [210, 1]]) {
      pl.setPart(-az); const L = pl.local(t);
      pl.pic(add(L, [1.5, 0, 0]), [0, 0, 1], [1, 0, 0], 1.9, 2.8, `leaf${v}`, `leaf${v}`, { axis: "z", angle: 22.5, origin: L }, "leaf");
    }
    return pl;
  }
  if (size === "young") {
    const base = st === "wall" ? [-1.5, 0, 0] : [0, 0, 0];
    const t = pl.rod(base, 0, 0, 2.6, 0.56, "sa_stem", "stem");
    const brs = st === "wall" ? [[-38, 45, 3.2], [0, 22.5, 3.8], [38, 45, 3.2]] : [[24, 45, 3.2], [144, 45, 3.0], [264, 45, 3.2]];
    brs.forEach(([az, l, d], i) => {
      const tip = pl.rod(t, az, l, d, 0.40, "sa_stem", "stem");
      for (const s of [-42, 42]) {
        pl.setPart(-(az + s)); const L = pl.local(tip);
        pl.pic(add(L, [1.5, 0, 0]), [0, 0, 1], [1, 0, 0], 2.1, 3.0, `leaf${i % 2}`, `leaf${(i + 1) % 2}`, { axis: "z", angle: 22.5, origin: L }, "leaf");
      }
    });
    return pl;
  }

  // Grown Sodom Apple — 5 distinct natural silhouettes!
  let trunks;
  if (st === "bushy") {
    trunks = [[[0,0,0], 0, 0, 3.2, [[18,45,5.2,22.5,4.0,"tilt_out"],[96,45,4.6,22.5,3.6,"up"],[168,45,5.0,45,3.6,"tilt_out"],[242,45,4.6,22.5,4.0,"up"],[312,45,4.8,22.5,3.6,"tilt_out"],[54,22.5,6.0,0,3.6,"up"]]]];
  } else if (st === "tall") {
    trunks = [[[0,0,0], 0, 0, 5.2, [[18,45,5.2,22.5,4.2,"tilt_out"],[108,45,4.8,22.5,3.8,"up"],[198,45,5.0,22.5,4.0,"tilt_out"],[288,45,4.6,22.5,3.6,"up"],[60,0,6.2,22.5,4.2,"up"]]]];
  } else if (st === "low") {
    trunks = [[[0,0,0], 0, 0, 2.0, [[0,67.5,5.2,22.5,3.4,"tilt_out"],[72,67.5,5.0,22.5,3.2,"up"],[144,67.5,5.2,22.5,3.4,"tilt_out"],[216,67.5,4.8,22.5,3.2,"up"],[288,67.5,5.0,22.5,3.2,"tilt_out"],[36,22.5,4.8,0,3.0,"up"]]]];
  } else if (st === "twin") {
    trunks = [
      [[-2.2,0,-1.0], 210, 22.5, 3.0, [[150,45,4.6,22.5,3.6,"tilt_out"],[222,45,4.4,22.5,3.8,"up"],[294,45,4.4,22.5,3.4,"tilt_out"]]],
      [[2.2,0,1.0], 30, 22.5, 3.2, [[330,45,4.6,22.5,3.6,"tilt_out"],[42,45,4.6,22.5,3.8,"up"],[114,45,4.2,22.5,3.4,"tilt_out"]]],
    ];
  } else { // wall-hugger: flush back x >= -7.5, 4 cleanly spaced blooms arching toward +X (0 deg)!
    trunks = [[[-2.8,0,0], 0, 22.5, 3.4, [[-58,45,5.6,22.5,3.8,"tilt_out"],[0,67.5,5.4,22.5,3.4,"tilt_out"],[58,45,5.6,22.5,3.8,"tilt_out"],[0,0,6.8,22.5,4.0,"up"]]]];
  }

  let idx = 0;
  for (const [base, tAz, tLean, tLen, branches] of trunks) {
    const top = pl.rod(base, tAz, tLean, tLen, 0.78, "sa_stem", "stem");
    for (const [az, l1, d1, l2, d2, tmode] of branches) {
      const mid = pl.rod(top, az, l1, d1, 0.54, "sa_stem", "stem");
      // Lush velvety lobed leaves (clamped toward +X for wall-hugger!)
      const leafSides = st === "wall" ? [-36, 36] : [-50, 50];
      for (const s of leafSides) {
        const laz = st === "wall" ? clamp(az + s, -72, 72) : (az + s);
        pl.setPart(-laz); const L = pl.local(mid);
        pl.pic(add(L, [1.95, 0, 0]), [0, 0, 1], [1, 0, 0], 2.65, 3.85, `leaf${idx % 2}`, `leaf${(idx + 1) % 2}`, { axis: "z", angle: 22.5, origin: L }, "leaf");
      }
      const tip = pl.rod(mid, st === "wall" ? clamp(az, -54, 54) : az + (idx % 2 ? 12 : -12), l2, d2, 0.40, "sa_stem", "stem");
      if (stage === "buds") {
        pl.spindleWorld(tip, az, 22.5, "bud", 2.0, 1.35, "bud");
      } else if (stage === "flowering") {
        pl.sodomBloom3d(tip, az, tmode, idx % 2 === 0 ? 0.98 : 0.90);
      } else if (stage === "fruiting") {
        // 3 glossy golden yellow apples + 2 widely spaced lingering purple stars for bees!
        if (idx === 0 || idx === 2) pl.sodomBloom3d(tip, az, tmode, 0.88);
        if (idx === 0 || idx === 1 || idx === 3) pl.sodomFruit3d(mid, st === "wall" ? clamp(az, -48, 48) : az + 14, 0.98);
      }
      idx++;
    }
  }
  return pl;
}

function buildLionsEar(kits, form, size = "grown", stage = "full") {
  const pl = new Plant(kits.lions_ear, form.seed);
  const st = form.style;
  if (st === "wall") pl.facing = 0.0;

  if (size === "sprout") {
    const t = pl.rod([0, 0, 0], 0, 0, 3.4, 0.42, "le_stem", "stem");
    for (const az of [0, 180]) {
      pl.setPart(-az); const L = pl.local(add(t, [0, -0.8, 0]));
      pl.pic(add(L, [1.2, 0, 0]), [0, 0, 1], [1, 0, 0], 1.1, 2.5, "leaf", "leaf", { axis: "z", angle: 22.5, origin: L }, "leaf");
    }
    return pl;
  }
  if (size === "young") {
    const b0 = st === "wall" ? [[-2.0, 0, -1.0, 24], [-2.0, 0, 1.0, -24]] : [[-1.4, 0, -0.8, 210], [1.4, 0, 0.8, 30]];
    for (const [bx, by, bz, az] of b0) {
      const top = pl.rod([bx, by, bz], az, 22.5, 6.2, 0.48, "le_stem", "stem");
      for (const lt of [0.45, 0.85]) {
        const lp = add([bx, by, bz], mul(sub(top, [bx, by, bz]), lt));
        for (const s of [0, 180]) {
          const laz = st === "wall" ? clamp(az + (s ? 54 : -54), -72, 72) : az + s;
          pl.setPart(-laz); const L = pl.local(lp);
          pl.pic(add(L, [1.45, 0, 0]), [0, 0, 1], [1, 0, 0], 1.15, 2.9, "leaf", "leaf", { axis: "z", angle: 22.5, origin: L }, "leaf");
        }
      }
    }
    return pl;
  }

  // Grown Lion's Ear — 5 distinct vertical spire silhouettes!
  let spires; // [bx, bz, az, l1, l2, h1, h2, h3, sc, fullCnt]
  if (st === "triad") {
    spires = [
      [ 1.8,  0.6,  18,  0,    0,    7.4, 4.6, 4.4, 1.00, 2],
      [-1.6,  1.4, 138, 22.5, 22.5,  5.4, 4.4, 4.0, 0.90, 2],
      [-0.4, -2.0, 258, 22.5, 22.5,  5.0, 4.2, 0.0, 0.86, 1],
    ];
  } else if (st === "tall") {
    spires = [
      [ 0.0,  0.0,  12,  0,    0,    8.4, 4.8, 4.6, 1.02, 2],
      [ 2.6,  1.6,  42, 22.5, 22.5,  5.2, 4.2, 3.8, 0.88, 2],
      [-2.2, -1.6, 222, 22.5, 22.5,  4.8, 4.0, 0.0, 0.84, 1],
    ];
  } else if (st === "arch") {
    spires = [
      [ 1.6,  0.6,  24, 22.5, 22.5,  5.8, 4.4, 4.0, 0.96, 2],
      [-1.4,  1.5, 144, 22.5, 22.5,  5.4, 4.2, 3.8, 0.92, 2],
      [-0.4, -1.8, 264, 22.5, 22.5,  4.8, 4.0, 0.0, 0.88, 1],
    ];
  } else if (st === "wall") {
    // Wall sits at x = -8.0; all 3 spires anchored at x = -2.6..-2.2 fanning cleanly into +X with zero overlap!
    spires = [
      [-2.2,  0.0,   0, 22.5,  0,    7.8, 4.6, 4.4, 0.98, 2],
      [-2.6, -3.2, -48, 22.5, 22.5,  5.0, 4.0, 3.8, 0.86, 2],
      [-2.6,  3.2,  48, 22.5, 22.5,  4.8, 4.0, 0.0, 0.86, 1],
    ];
  } else { // twin clump
    spires = [
      [-2.6, -1.0, 210, 22.5,  0,    7.0, 4.4, 4.2, 0.96, 2],
      [ 2.6,  1.0,  30, 22.5,  0,    6.4, 4.4, 4.0, 0.92, 2],
      [ 1.4, -2.2, 312, 22.5, 22.5,  4.8, 4.0, 0.0, 0.84, 1],
    ];
  }

  for (const [bx, bz, az, l1, l2, h1, h2, h3, sc, fullCnt] of spires) {
    const base = [bx, 0, bz];
    const n1 = pl.rod(base, az, l1, h1, 0.56 * sc, "le_stem", "stem");
    for (const lt of [0.36, 0.72]) {
      const lp = add(base, mul(sub(n1, base), lt));
      const leafAngles = st === "wall" ? [clamp(az - 48, -72, 72), clamp(az + 48, -72, 72)] : [az + (lt > 0.5 ? 45 : 0), az + 180 + (lt > 0.5 ? 45 : 0)];
      for (const laz of leafAngles) {
        pl.setPart(-laz); const L = pl.local(lp);
        pl.pic(add(L, [1.75 * sc, 0, 0]), [0, 0, 1], [1, 0, 0], 1.30 * sc, 3.5 * sc, "leaf", "leaf", { axis: "z", angle: 22.5, origin: L }, "leaf");
      }
    }
    if (stage === "leafy") {
      const n2 = pl.rod(n1, az, l2, h2 * 0.75, 0.44 * sc, "le_stem", "stem");
      pl.setPart(-(st === "wall" ? 0 : az)); const L = pl.local(n2);
      pl.pic(add(L, [1.4 * sc, 0, 0]), [0, 0, 1], [1, 0, 0], 1.15 * sc, 2.8 * sc, "leaf", "leaf", { axis: "z", angle: 45, origin: L }, "leaf");
      continue;
    }
    const n2 = pl.rod(n1, az, l2, h2, 0.48 * sc, "le_stem", "stem");
    const m1 = stage === "buds" ? "bud" : stage === "seed" ? "seed" : "full";
    pl.lionsEarWhorl3d(n2, az + 12, m1, 0.96 * sc, m1 === "full");
    let top = n2;
    if (fullCnt >= 2) {
      top = pl.rod(n2, az, 0, h3, 0.40 * sc, "le_stem", "stem");
      const m2 = (stage === "buds" || stage === "early") ? "bud" : stage === "seed" ? "seed" : "full";
      pl.lionsEarWhorl3d(top, az + 42, m2, 0.84 * sc, m2 === "full");
    }
    const tip = pl.rod(top, az, 0, 2.3 * sc, 0.32 * sc, "le_stem", "stem");
    pl.lionsEarWhorl3d(tip, az + 24, stage === "seed" ? "seed" : "bud", 0.60 * sc, false);
  }
  return pl;
}

function buildSunDaisy(kits, form, size = "grown", stage = "flowering") {
  const pl = new Plant(kits.sun_daisy, form.seed);
  const st = form.style;
  if (st === "wall") pl.facing = 0.0;

  if (size === "sprout") {
    for (let k = 0; k < 3; k++) {
      pl.setPart(-(k * 120 + 18)); const B = pl.local([0, 0.25, 0]);
      pl.pic(add(B, [1.6, 0, 0]), [0, 0, 1], [1, 0, 0], 1.8, 3.0, `leaf${k % 2}`, `leaf${k % 2}`, { axis: "z", angle: 22.5, origin: B }, "leaf");
    }
    return pl;
  }
  if (size === "young") {
    const cnt = st === "wall" ? 4 : 6;
    for (let k = 0; k < cnt; k++) {
      const az = st === "wall" ? (-54 + k * 36) : (k * 60 + 12);
      const cx = st === "wall" ? -2.2 : 0;
      pl.setPart(-az); const B = pl.local([cx, 0.30, 0]);
      pl.pic(add(B, [2.1, 0, 0]), [0, 0, 1], [1, 0, 0], 2.2, 3.8, `leaf${k % 2}`, `leaf${k % 2}`, k % 2 ? { axis: "z", angle: 22.5, origin: B } : null, "leaf");
    }
    return pl;
  }

  // Grown Sun Daisy — 5 distinct low sunny-glade rosette silhouettes!
  const drawRosette = (cx, cz, leafCnt, wallMode, sc = 1.0) => {
    for (let k = 0; k < leafCnt; k++) {
      const az = wallMode ? (-66 + (k / Math.max(1, leafCnt - 1)) * 132) : (k * (360 / leafCnt) + (k % 2 ? 12 : 0));
      pl.setPart(-az); const B = pl.local([cx, 0.35, cz]);
      const p = k % 2 === 0 ? 0 : 22.5, ln = (k % 2 === 0 ? 4.8 : 4.1) * sc;
      pl.pic(add(B, [ln * 0.52, 0, 0]), [0, 0, 1], [1, 0, 0], 2.50 * sc, ln, `leaf${k % 2}`, `leaf${k % 2}`, p ? { axis: "z", angle: p, origin: B } : null, "leaf");
    }
  };

  let stems, budStem; // [bx, bz, az, lean, len, headTilt, sc]
  if (st === "crown") {
    drawRosette(0, 0, 9, false, 1.0);
    stems = [[0.9,0.3,18,22.5,8.6,22.5,1.00],[-0.4,0.9,114,45,6.8,22.5,0.94],[-0.8,-0.6,216,22.5,7.2,22.5,0.92],[0.6,-0.7,306,0,10.6,0,0.96]];
    budStem = [0, 0, 162, 45, 5.2];
  } else if (st === "tall") {
    drawRosette(0, 0, 8, false, 0.92);
    stems = [[0.8,0.4,24,22.5,11.6,22.5,1.02],[-0.9,0.6,150,22.5,10.2,22.5,0.96],[0.1,-0.9,276,22.5,9.0,22.5,0.94]];
    budStem = [0, 0, 84, 22.5, 7.0];
  } else if (st === "cushion") {
    drawRosette(0, 0, 10, false, 1.08);
    stems = [[1.0,0.2,12,45,6.4,22.5,0.96],[-0.3,1.0,102,45,6.8,22.5,0.94],[-1.0,-0.2,192,45,6.2,22.5,0.92],[0.3,-1.0,282,22.5,8.2,0,0.96]];
    budStem = [0, 0, 144, 45, 4.4];
  } else if (st === "twin") {
    drawRosette(-2.4, -0.8, 6, false, 0.86);
    drawRosette( 2.4,  0.8, 6, false, 0.86);
    stems = [[-2.4,-0.8,216,22.5,9.2,22.5,0.96],[-2.2,-1.2,138,45,6.6,22.5,0.88],[2.4,0.8,36,22.5,10.0,22.5,0.98],[2.2,1.2,318,45,6.8,22.5,0.90]];
    budStem = [2.2, 0.5, 78, 45, 5.2];
  } else { // wall-hugger: flush back x >= -7.5, everything arching toward +X (0 deg)!
    drawRosette(-2.6, 0, 7, true, 0.96);
    stems = [[-2.2,-1.0,-42,45,7.4,22.5,0.94],[-2.0,0.0,0,22.5,9.6,22.5,1.00],[-2.2,1.0,42,45,7.2,22.5,0.94]];
    budStem = [-2.2, 0.4, 18, 45, 5.6];
  }

  if (stage === "leafy") return pl;
  for (const [bx, bz, az, lean, ln, ht, sc] of stems) {
    const tip = pl.rod([bx, 0, bz], az, lean, ln, 0.42, "sd_stem", "stem");
    if (stage === "buds") pl.spindleWorld(tip, az, 22.5, "bud", 2.1 * sc, 1.35 * sc, "bud");
    else if (stage === "flowering") pl.sunDaisyBloom3d(tip, az, ht, sc);
    else if (stage === "seed") pl.sunDaisyPuff3d(tip, sc);
  }
  if (stage === "flowering" || stage === "buds") {
    const [bx, bz, az, lean, ln] = budStem;
    const bt = pl.rod([bx, 0, bz], az, lean, ln, 0.36, "sd_stem", "stem");
    pl.spindleWorld(bt, az, 22.5, "bud", 1.85, 1.15, "bud");
  }
  return pl;
}

function buildAfricanLily(kits, form, size = "grown", stage = "flowering") {
  const pl = new Plant(kits.african_lily, form.seed);
  const st = form.style;
  if (st === "wall") pl.facing = 0.0;

  const drawFountain = (cx, cz, cnt, wallMode, sc = 1.0, wide = false) => {
    for (let k = 0; k < cnt; k++) {
      const az = wallMode ? (-60 + (k / Math.max(1, cnt - 1)) * 120) : (k * (360 / cnt) + (k % 2 ? 8 : 0));
      pl.setPart(-az); const B = pl.local([cx, 0.25, cz]);
      const l1 = wide ? 45 : (k % 2 === 0 ? 22.5 : 45), len1 = (k % 2 === 0 ? 4.8 : 4.2) * sc;
      pl.pic(add(B, [0, len1 * 0.5, 0]), [0, 0, 1], [0, 1, 0], 1.32 * sc, len1, `blade${k % 3}`, `blade${k % 3}`, { axis: "z", angle: -l1, origin: B }, "leaf");
      const T1 = pl.local(pl.where([B[0], B[1] + len1, B[2]], { axis: "z", angle: -l1, origin: B }));
      pl.pic(add(T1, [1.80 * sc, 0, 0]), [0, 0, 1], [1, 0, 0], 1.12 * sc, 3.6 * sc, `blade${(k + 1) % 3}`, `blade${(k + 1) % 3}`, k % 2 ? { axis: "z", angle: -22.5, origin: T1 } : null, "leaf");
    }
  };

  if (size === "sprout") {
    for (let k = 0; k < 3; k++) {
      pl.setPart(-(k * 120 + 24)); const B = pl.local([0, 0.2, 0]);
      pl.pic(add(B, [0, 1.8, 0]), [0, 0, 1], [0, 1, 0], 1.0, 3.6, `blade${k % 3}`, `blade${k % 3}`, { axis: "z", angle: -22.5, origin: B }, "leaf");
    }
    return pl;
  }
  if (size === "young") {
    drawFountain(st === "wall" ? -2.2 : 0, 0, st === "wall" ? 5 : 7, st === "wall", 0.68, false);
    return pl;
  }

  let scapes; // [bx, bz, az, lean, len, sc]
  if (st === "fountain") {
    drawFountain(0, 0, 10, false, 1.0, false);
    scapes = [[1.0, 0.5, 24, 22.5, 16.0, 1.02], [-1.0, -0.5, 204, 22.5, 11.8, 0.94]];
  } else if (st === "tall") {
    drawFountain(0, 0, 9, false, 0.95, false);
    // Tall Double: soaring 18.6b primary scape + gracefully staggered 12.2b secondary scape (both full globes clear cleanly!)
    scapes = [[1.2, 0.4, 18, 22.5, 18.6, 1.02], [-1.2, -0.6, 198, 22.5, 12.2, 0.94]];
  } else if (st === "wide") {
    drawFountain(0, 0, 11, false, 1.04, true);
    scapes = [[1.2, 0.4, 12, 22.5, 13.6, 0.98], [-1.2, -0.5, 192, 22.5, 10.6, 0.92]];
  } else if (st === "wall") {
    // Wall sits at x = -8.0; anchor at x = -2.6, two staggered forward-arching globes clearing both horizontally & vertically!
    drawFountain(-2.6, 0, 7, true, 0.95, false);
    scapes = [[-2.2, -1.2, -30, 22.5, 16.8, 0.98], [-2.2, 1.6, 36, 45.0, 10.8, 0.90]];
  } else { // twin rhizome
    drawFountain(-2.4, -0.6, 6, false, 0.88, false);
    drawFountain( 2.4,  0.6, 6, false, 0.88, false);
    scapes = [[-2.4, -0.6, 210, 22.5, 15.4, 0.98], [2.4, 0.6, 30, 22.5, 12.2, 0.94]];
  }

  if (stage === "leafy") return pl;
  const umbMode = stage === "buds" ? "bud" : stage === "pods" ? "pods" : "flowering";
  for (const [bx, bz, az, lean, ln, sc] of scapes) {
    const mid = pl.rod([bx, 0, bz], az, lean, ln * 0.55, 0.60 * sc, "al_stem", "stem");
    const top = pl.rod(mid, az, 0, ln * 0.45, 0.50 * sc, "al_stem", "stem");
    const placed = pl.agapanthusUmbel3d(top, az, umbMode, sc);
    if (!placed) throw new Error(`african_lily ${st} ${stage}: umbel rejected (headless stem!)`);
  }
  return pl;
}

const BUILDERS = {
  sodom_apple:  buildSodomApple,
  lions_ear:    buildLionsEar,
  sun_daisy:    buildSunDaisy,
  african_lily: buildAfricanLily,
};

// ==============================================================================
// 16x16 PARTICLE & ITEM ICONS (5 crisp pixel-art icons!)
// ==============================================================================
function paintParticle(sp) {
  const img = new PixelImg(16, 16);
  const pal = sp === "sodom_apple" ? [PAL.sa_royal, PAL.sa_bright, PAL.sa_leaf_mid, PAL.sa_gold]
    : sp === "lions_ear" ? [PAL.le_tangerine, PAL.le_gold, PAL.le_leaf_mid, PAL.le_scarlet]
    : sp === "sun_daisy" ? [PAL.sd_coral, PAL.sd_magenta, PAL.sd_leaf_mid, PAL.sd_eye_gold]
    : [PAL.al_cobalt, PAL.al_peri, PAL.al_leaf_mid, PAL.al_ice];
  const rng = makeRng(sp.length * 997);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const c = pal[Math.floor(rng() * pal.length)];
    img.set(x, y, c[0], c[1], c[2], 255);
  }
  return img;
}

function paintItemIcons() {
  const icons = {};
  const mk = () => new PixelImg(16, 16);

  // 1. sodom_apple.png — Glossy golden-yellow Sodom Apple berry w/ 5-point prickly emerald calyx!
  {
    const p = mk();
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const dx = (x - 7.5) / 4.8, dy = (y - 9.2) / 4.6, r = Math.hypot(dx, dy);
      if (r <= 1.0) {
        const hi = Math.hypot(dx + 0.35, dy + 0.38);
        const col = hi < 0.28 ? rgb("#fff8a8") : hi < 0.65 ? rgb("#ffde2b") : r > 0.78 ? rgb("#b57605") : rgb("#ebae0c");
        p.set(x, y, col[0], col[1], col[2], 255);
      }
    }
    [[7,2],[8,2],[7,3],[8,3],[7,4],[8,4],[5,5],[6,5],[9,5],[10,5],[4,6],[6,6],[9,6],[11,6]].forEach(([x,y]) => {
      const c = y < 4 ? PAL.sa_calyx_dk : PAL.sa_calyx_hi; p.set(x, y, c[0], c[1], c[2], 255);
    });
    icons.sodom_apple = p;
  }

  // 2. sodom_apple_seeds.png — Violet star blossom accent + golden-tan flat nightshade seeds
  {
    const p = mk();
    const drawSeed = (cx, cy) => {
      for (let dy = -2; dy <= 2; dy++) for (let dx = -2; dx <= 2; dx++) {
        if (dx*dx + dy*dy <= 4) {
          const c = (dx < 0 && dy < 0) ? rgb("#f2d27c") : (dx > 0 && dy > 0) ? rgb("#9e7528") : rgb("#cca045");
          p.set(cx + dx, cy + dy, c[0], c[1], c[2], 255);
        }
      }
    };
    drawSeed(5, 11); drawSeed(10, 11); drawSeed(8, 8);
    // Tiny royal-purple Solanum star icon above!
    [[8,3],[7,4],[8,4],[9,4],[6,5],[10,5]].forEach(([x,y]) => { const c = PAL.sa_bright; p.set(x, y, c[0], c[1], c[2], 255); });
    p.set(8, 4, PAL.sa_gold[0], PAL.sa_gold[1], PAL.sa_gold[2], 255);
    icons.sodom_apple_seeds = p;
  }

  // 3. lions_ear_seeds.png — Toasted bronze spiky calyx pod + fiery orange petal glint
  {
    const p = mk();
    for (let y = 5; y <= 13; y++) for (let x = 4; x <= 11; x++) {
      const d = Math.hypot((x - 7.5) / 3.8, (y - 9.2) / 3.8);
      if (d <= 1.0) {
        const c = mix(PAL.le_seed_dk, PAL.le_seed_hi, 0.35 + 0.55 * (1 - d));
        p.set(x, y, c[0], c[1], c[2], 255);
      }
    }
    [[5,4],[7,3],[9,3],[11,4]].forEach(([x,y]) => { const c = PAL.le_tangerine; p.set(x, y, c[0], c[1], c[2], 255); });
    [[6,4],[8,4],[10,4]].forEach(([x,y]) => { const c = PAL.le_gold; p.set(x, y, c[0], c[1], c[2], 255); });
    icons.lions_ear_seeds = p;
  }

  // 4. sun_daisy_seeds.png — Fluffy ivory-cream Gerbera parachute seed tuft w/ coral glint!
  {
    const p = mk();
    [[8,13],[8,12],[8,11],[7,12]].forEach(([x,y]) => { const c = PAL.sd_eye_warm; p.set(x, y, c[0], c[1], c[2], 255); });
    [[8,10],[8,9],[8,8]].forEach(([x,y]) => { const c = PAL.sd_puff_dk; p.set(x, y, c[0], c[1], c[2], 255); });
    for (let y = 2; y <= 8; y++) for (let x = 3; x <= 12; x++) {
      const d = Math.hypot((x - 7.5) / 4.4, (y - 5.2) / 3.2);
      if (d <= 1.0 && ((x + y) % 2 === 0 || d < 0.65)) {
        const c = d < 0.55 ? PAL.sd_puff_hi : PAL.sd_puff_mid;
        p.set(x, y, c[0], c[1], c[2], 255);
      }
    }
    p.set(4, 9, PAL.sd_coral[0], PAL.sd_coral[1], PAL.sd_coral[2], 255);
    p.set(11, 9, PAL.sd_magenta[0], PAL.sd_magenta[1], PAL.sd_magenta[2], 255);
    icons.sun_daisy_seeds = p;
  }

  // 5. african_lily_rhizome.png — Chunky pale-olive Agapanthus fleshy root crown + cobalt shoot!
  {
    const p = mk();
    for (let y = 7; y <= 13; y++) for (let x = 3; x <= 12; x++) {
      const d = Math.hypot((x - 7.5) / 4.4, (y - 10.2) / 2.9);
      if (d <= 1.0) {
        const c = d < 0.5 ? rgb("#b5a57a") : d < 0.8 ? rgb("#8c7a52") : rgb("#5e4f33");
        p.set(x, y, c[0], c[1], c[2], 255);
      }
    }
    [[6,13],[5,14],[8,13],[9,14],[10,13]].forEach(([x,y]) => { const c = rgb("#c9bc93"); p.set(x, y, c[0], c[1], c[2], 255); });
    [[7,6],[8,6],[7,5],[8,5],[7,4],[8,3],[9,4]].forEach(([x,y]) => { const c = y <= 4 ? PAL.al_cobalt : PAL.al_leaf_hi; p.set(x, y, c[0], c[1], c[2], 255); });
    p.set(8, 2, PAL.al_ice[0], PAL.al_ice[1], PAL.al_ice[2], 255);
    icons.african_lily_rhizome = p;
  }

  return icons;
}

// ==============================================================================
// COMMANDS: counts (Stage 2 Zero-Clip Gate) | game (Export) | verify (On-Disk)
// ==============================================================================
function turnXZ(v, q) {
  let [x, y, z] = v;
  for (let i = 0; i < (q % 4); i++) { const nx = -z, nz = x; x = nx; z = nz; }
  return [x, y, z];
}
function inBlock(v, q) { const [tx, ty, tz] = turnXZ(v, q); return [tx / 16 + 0.5, ty / 16, tz / 16 + 0.5]; }

function cmdCounts() {
  const kits = buildKits();
  let errors = [];
  console.log("=== Woodland Flowers Stage 2 Full Audit (4 Species x 5 Forms x All Stages + Young/Sprout) ===");
  for (const sp of SPECIES) {
    const img = kits[sp].image();
    if (img.w % 16 !== 0 || img.h % 16 !== 0) errors.push(`${sp}: non-power-of-16 sheet ${img.w}x${img.h}`);
    console.log(`\n[${sp}] sheet=${img.w}x${img.h} wall_form=${WALL_FORM[sp]} physics=${PHYSICS[sp].family}`);
    for (let fIdx = 0; fIdx < 5; fIdx++) {
      const form = FORMS[sp][fIdx];
      let maxF = 0, totalClips = 0, minGap = 99, maxH = 0, wallMinX = 99;
      let unionGuards = new Set();
      const stagePlans = {};
      for (const stg of STAGES[sp]) {
        const pl = BUILDERS[sp](kits, form, "grown", stg);
        stagePlans[stg] = pl;
        const fc = pl.faceCount(); if (fc > maxF) maxF = fc;
        const [cl, gp] = pl.bloomClipReport();
        totalClips += cl; if (gp < minGap) minGap = gp;
        const leg = pl.auditLegality(); leg.forEach((e) => errors.push(`${sp} f${fIdx} ${stg}: ${e}`));
        for (const g of pl.guards()) unionGuards.add(g.join(","));
        const pts = pl.samplePoints();
        const mh = pts.length ? Math.max(...pts.map((p) => p[1])) / 16 : 0; if (mh > maxH) maxH = mh;
        if (fIdx === WALL_FORM[sp]) {
          const mx = Math.min(...pts.map((p) => p[0])); if (mx < wallMinX) wallMinX = mx;
          if (pl.facing !== 0.0) errors.push(`${sp} wall form ${fIdx} ${stg}: facing=${pl.facing} != 0`);
          if (mx < -7.5) errors.push(`${sp} wall form ${fIdx} ${stg}: back_x_min=${mx.toFixed(2)} < -7.5`);
        }
        if (cl > 0) errors.push(`${sp} f${fIdx} ${stg}: ${cl} bloom clips (minGap=${gp})`);
        if (pl.rejected > 0) errors.push(`${sp} f${fIdx} ${stg}: ${pl.rejected} rejected blooms (headless stem!)`);
        if (OPEN_STAGES[sp].has(stg) && pl.perches.length < 2) errors.push(`${sp} f${fIdx} ${stg}: too few perches (${pl.perches.length})`);
        if (!OPEN_STAGES[sp].has(stg) && pl.perches.length > 0) errors.push(`${sp} f${fIdx} ${stg}: unexpected perches (${pl.perches.length})`);
      }
      // Verify guards & perches across all 4 cardinal rotations!
      const guardsArr = [...unionGuards].map((k) => k.split(",").map(Number));
      for (let q = 0; q < 4; q++) {
        const rGuards = new Set(guardsArr.map((g) => turnXZ(g, q).map((c) => Math.round(c)).join(",")));
        for (const g of guardsArr) {
          const [gx, gy, gz] = turnXZ(g, q).map((c) => Math.round(c));
          if (Math.abs(gx) > 1 || Math.abs(gz) > 1 || gy < 0 || gy > 1 || (gx === 0 && gy === 0 && gz === 0)) {
            errors.push(`${sp} f${fIdx} q=${q}: bad guard [${gx},${gy},${gz}]`);
          }
        }
        for (const stg of STAGES[sp]) {
          const pl = stagePlans[stg], boxes = pl.outline();
          const lo = [0, 1, 2].map((a) => Math.min(...boxes.map((b) => Math.min(inBlock(b.slice(0, 3), q)[a], inBlock(b.slice(3, 6), q)[a]))));
          const hi = [0, 1, 2].map((a) => Math.max(...boxes.map((b) => Math.max(inBlock(b.slice(0, 3), q)[a], inBlock(b.slice(3, 6), q)[a]))));
          if (lo[0] < -1 || lo[1] < 0 || lo[2] < -1 || hi[0] > 2 || hi[1] > 2 || hi[2] > 2) errors.push(`${sp} f${fIdx} ${stg} q=${q}: outline OOB`);
          for (const pr of pl.perches) {
            const fl = inBlock(pr.flower, q), at = inBlock(pr.at, q);
            for (const [nm, pt] of [["flower", fl], ["at", at]]) {
              for (let a = 0; a < 3; a++) if (pt[a] < lo[a] - 0.3 || pt[a] > hi[a] + 0.3) errors.push(`${sp} f${fIdx} ${stg} q=${q}: ${nm} outside outline+0.3`);
            }
            const cell = [Math.floor(fl[0]), Math.floor(fl[1]), Math.floor(fl[2])].join(",");
            if (cell !== "0,0,0" && !rGuards.has(cell)) errors.push(`${sp} f${fIdx} ${stg} q=${q}: flower cell ${cell} not in guards`);
          }
        }
      }
      // Verify young & sprout fit cleanly inside [0..1, 0..1.125, 0..1]
      for (const sz of ["young", "sprout"]) {
        const pl = BUILDERS[sp](kits, form, sz, "leafy");
        pl.auditLegality().forEach((e) => errors.push(`${sp} f${fIdx} ${sz}: ${e}`));
        const boxes = pl.outline();
        const lo = [0, 1, 2].map((a) => Math.min(...boxes.map((b) => Math.min(inBlock(b.slice(0, 3), 0)[a], inBlock(b.slice(3, 6), 0)[a]))));
        const hi = [0, 1, 2].map((a) => Math.max(...boxes.map((b) => Math.max(inBlock(b.slice(0, 3), 0)[a], inBlock(b.slice(3, 6), 0)[a]))));
        if (lo[0] < 0 || lo[2] < 0 || hi[0] > 1 || hi[1] > 1.125 || hi[2] > 1) errors.push(`${sp} f${fIdx} ${sz}: OOB ${JSON.stringify(lo)}..${JSON.stringify(hi)}`);
      }
      const wallTag = fIdx === WALL_FORM[sp] ? `  WALL back_x=${wallMinX.toFixed(2)}px` : "";
      console.log(`  f${fIdx} ${form.name.padEnd(20)} | maxFaces=${String(maxF).padStart(3)} | maxH=${maxH.toFixed(2)}b | clips=${totalClips} (gap=${minGap === 99 ? "-" : minGap + "px"}) | guards=${guardsArr.length}${wallTag}`);
    }
  }
  console.log(`\nStage 2 Gate Result -> ERRORS: ${errors.length}`);
  errors.slice(0, 20).forEach((e) => console.log("  ERROR:", e));
  return errors.length === 0;
}

// Every part carries the see-through mark itself: a composite model draws each part with the part's own render type
// (its root's is not passed down), so a part without one is drawn solid and its cut-out sprays become flat sheets
// (2026-12-08, the user's in-game pictures). "cutout" as the raisin bush and Minecraft's own flowers.
const RENDER_TYPE = "minecraft:cutout";
// The root switches Minecraft's corner shading off: a composite model is shaded as its root says (its parts' own setting
// is not read), and the shading, worked out for one block, goes nearly black on parts reaching a block or two past it
// (2026-12-08, the bushes' and lion's ear's black tops in the game). As the raisin bush's root.
function writeComposite(modDir, fDir, sp, name, pl) {
  const buckets = new Map();
  for (const el of pl.elements) {
    if (!buckets.has(el.part)) buckets.set(el.part, []);
    buckets.get(el.part).push(el);
  }
  const children = {};
  let bIdx = 0;
  for (const partDeg of [...buckets.keys()].sort((a, b) => a - b)) {
    const pName = `${name}_p${bIdx}`;
    fs.writeFileSync(path.join(fDir, `${pName}.json`), JSON.stringify({
      render_type: RENDER_TYPE,
      textures: { sheet: `antcolonies:block/${sp}/sheet` },
      elements: buckets.get(partDeg).map((e) => pl.elementJson(e)),
    }));
    const child = {
      parent: `antcolonies:block/${sp}/${path.basename(fDir)}/${pName}`,
      textures: { sheet: `antcolonies:block/${sp}/sheet` },
    };
    if (Math.abs(partDeg) > 1e-6) child.transform = { origin: "center", rotation: { y: partDeg } };
    children[`p${bIdx}`] = child;
    bIdx++;
  }
  fs.writeFileSync(path.join(modDir, `${name}.json`), JSON.stringify({
    loader: "neoforge:composite",
    render_type: RENDER_TYPE,
    ambientocclusion: false,
    textures: { particle: `antcolonies:block/${sp}/particle` },
    children,
  }, null, 2));
}

function cmdGame() {
  const kits = buildKits();
  const facings = [["north", 0], ["east", 90], ["south", 180], ["west", 270]];
  const bsDir = path.join(ASSETS, "blockstates");
  fs.mkdirSync(bsDir, { recursive: true });

  for (const sp of SPECIES) {
    const texDir = path.join(ASSETS, `textures/block/${sp}`);
    const modDir = path.join(ASSETS, `models/block/${sp}`);
    const dataDir = path.join(DATA, sp);
    fs.rmSync(modDir, { recursive: true, force: true });
    fs.rmSync(dataDir, { recursive: true, force: true });
    fs.mkdirSync(texDir, { recursive: true });
    fs.mkdirSync(modDir, { recursive: true });
    fs.mkdirSync(dataDir, { recursive: true });

    fs.writeFileSync(path.join(texDir, "sheet.png"), kits[sp].image().toPng());
    fs.writeFileSync(path.join(texDir, "particle.png"), paintParticle(sp).toPng());
    fs.writeFileSync(path.join(modDir, "guard.json"), JSON.stringify({ textures: { particle: `antcolonies:block/${sp}/particle` } }, null, 2));
    fs.writeFileSync(path.join(bsDir, `${sp}_guard.json`), JSON.stringify({ variants: { "": { model: `antcolonies:block/${sp}/guard` } } }, null, 2));

    for (let fIdx = 0; fIdx < 5; fIdx++) {
      const form = FORMS[sp][fIdx];
      const fDir = path.join(modDir, `f${fIdx}`);
      fs.mkdirSync(fDir, { recursive: true });
      const outlines = {}, perches = {}, guardSet = new Set();
      let grownFacing = null;
      for (const stg of STAGES[sp]) {
        const pl = BUILDERS[sp](kits, form, "grown", stg);
        writeComposite(modDir, fDir, sp, `grown_${fIdx}_${stg}`, pl);
        outlines[stg] = pl.outline();
        perches[stg] = pl.perches;
        for (const g of pl.guards()) guardSet.add(g.join(","));
        if (pl.facing !== null) grownFacing = pl.facing;
      }
      const gdata = {
        outlines,
        perches,
        guards: [...guardSet].map((k) => k.split(",").map(Number)).sort((a, b) => a[0]-b[0] || a[1]-b[1] || a[2]-b[2]),
        physics: PHYSICS[sp],
      };
      if (grownFacing !== null) gdata.facing = grownFacing;
      fs.writeFileSync(path.join(dataDir, `grown_${fIdx}.json`), JSON.stringify(gdata, null, 2));

      for (const sz of ["young", "sprout"]) {
        const pl = BUILDERS[sp](kits, form, sz, "leafy");
        writeComposite(modDir, fDir, sp, `${sz}_${fIdx}`, pl);
        const sdata = { outlines: { leafy: pl.outline() }, perches: { leafy: [] }, guards: [] };
        if (pl.facing !== null) sdata.facing = pl.facing;
        fs.writeFileSync(path.join(dataDir, `${sz}_${fIdx}.json`), JSON.stringify(sdata, null, 2));
      }
    }

    // Blockstates (with nectar=0..3 for every woodland nectar flower!)
    const variants = {};
    for (let fIdx = 0; fIdx < 5; fIdx++) {
      for (const [fname, fy] of facings) {
        for (const stg of STAGES[sp]) {
          for (let nec = 0; nec <= 3; nec++) {
            const v = { model: `antcolonies:block/${sp}/grown_${fIdx}_${stg}` };
            if (fy) v.y = fy;
            variants[`facing=${fname},nectar=${nec},shape=${fIdx},stage=${stg}`] = v;
          }
        }
      }
    }
    fs.writeFileSync(path.join(bsDir, `${sp}.json`), JSON.stringify({ variants }, null, 2));
    for (const sz of ["young", "sprout"]) {
      const sv = {};
      for (let fIdx = 0; fIdx < 5; fIdx++) for (const [fname, fy] of facings) {
        const v = { model: `antcolonies:block/${sp}/${sz}_${fIdx}` };
        if (fy) v.y = fy;
        sv[`facing=${fname},shape=${fIdx}`] = v;
      }
      fs.writeFileSync(path.join(bsDir, `${sp}_${sz}.json`), JSON.stringify({ variants: sv }, null, 2));
    }
  }

  // Export 5 crisp 16x16 item icons & item models
  const itemTexDir = path.join(ASSETS, "textures/item");
  const itemModDir = path.join(ASSETS, "models/item");
  fs.mkdirSync(itemTexDir, { recursive: true });
  fs.mkdirSync(itemModDir, { recursive: true });
  const icons = paintItemIcons();
  for (const [id, img] of Object.entries(icons)) {
    fs.writeFileSync(path.join(itemTexDir, `${id}.png`), img.toPng());
    fs.writeFileSync(path.join(itemModDir, `${id}.json`), JSON.stringify({
      parent: "minecraft:item/generated",
      textures: { layer0: `antcolonies:item/${id}` },
    }, null, 2));
  }
  console.log("Exported all 4 Woodland Flowers + 5 Item Icons to savanna/src/main/resources!");
}

function readPngDims(filePath) {
  const b = fs.readFileSync(filePath);
  if (b.length < 24 || b[0] !== 137 || b[1] !== 80 || b[2] !== 78 || b[3] !== 71) return null;
  return [b.readUInt32BE(16), b.readUInt32BE(20)];
}

function cmdVerify() {
  const okCounts = cmdCounts();
  const errors = okCounts ? [] : ["Stage 2 counts/zero-clip audit failed"];
  const quarters = { north: 0, east: 1, south: 2, west: 3 };
  let rootModels = 0, childParts = 0, elementsChecked = 0, pngChecked = 0;

  for (const sp of SPECIES) {
    const seen = new Set();
    for (const b of [sp, `${sp}_young`, `${sp}_sprout`]) {
      const vs = JSON.parse(fs.readFileSync(path.join(ASSETS, `blockstates/${b}.json`), "utf8")).variants;
      for (const [vk, vv] of Object.entries(vs)) {
        const kv = Object.fromEntries(vk.split(",").map((p) => p.split("=")));
        if ((vv.y || 0) !== 90 * quarters[kv.facing]) errors.push(`${b} ${vk}: bad y`);
        seen.add(vv.model);
      }
    }
    if (!fs.existsSync(path.join(ASSETS, `blockstates/${sp}_guard.json`))) errors.push(`missing ${sp}_guard.json`);
    for (const mname of [...seen].sort()) {
      rootModels++;
      const rel = mname.slice("antcolonies:block/".length);
      const mj = JSON.parse(fs.readFileSync(path.join(ASSETS, `models/block/${rel}.json`), "utf8"));
      if (mj.loader !== "neoforge:composite") errors.push(`${mname}: bad loader`);
      if (mj.render_type !== RENDER_TYPE) errors.push(`${mname}: bad render_type`);
      if (mj.ambientocclusion !== false) errors.push(`${mname}: corner shading on (ambientocclusion)`);
      const pTex = mj.textures.particle.slice("antcolonies:block/".length);
      const pDims = readPngDims(path.join(ASSETS, `textures/block/${pTex}.png`));
      if (!pDims || pDims[0] % 16 || pDims[1] % 16) errors.push(`${mname}: bad particle png`);
      pngChecked++;
      for (const [cname, ch] of Object.entries(mj.children || {})) {
        childParts++;
        const sTex = ch.textures.sheet.slice("antcolonies:block/".length);
        const sDims = readPngDims(path.join(ASSETS, `textures/block/${sTex}.png`));
        if (!sDims || sDims[0] % 16 || sDims[1] % 16) errors.push(`${sTex}: bad sheet png ${sDims}`);
        pngChecked++;
        if (ch.transform && (ch.transform.origin !== "center" || Object.keys(ch.transform.rotation || {}).join(",") !== "y")) {
          errors.push(`${mname} ${cname}: bad transform`);
        }
        const prel = ch.parent.slice("antcolonies:block/".length);
        const pj = JSON.parse(fs.readFileSync(path.join(ASSETS, `models/block/${prel}.json`), "utf8"));
        if (!pj.elements || !pj.elements.length) errors.push(`${prel}: empty elements`);
        if (pj.render_type !== RENDER_TYPE) errors.push(`${prel}: part not see-through (render_type)`);
        for (const el of pj.elements) {
          elementsChecked++;
          for (const side of ["from", "to"]) for (const v of el[side]) if (v < -16 || v > 32) errors.push(`${prel}: ${side}=${v} OOB`);
          if (el.rotation && !LEGAL_ANGLES.includes(el.rotation.angle)) errors.push(`${prel}: illegal angle ${el.rotation.angle}`);
          for (const [fn, fv] of Object.entries(el.faces)) for (const u of fv.uv) if (u < -1e-4 || u > 16 + 1e-4) errors.push(`${prel} ${fn}: bad uv ${u}`);
        }
      }
    }
    for (let f = 0; f < 5; f++) {
      const gd = JSON.parse(fs.readFileSync(path.join(DATA, `${sp}/grown_${f}.json`), "utf8"));
      if (!gd.physics || !gd.physics.family) errors.push(`${sp}/grown_${f}.json: missing physics`);
      if (f === WALL_FORM[sp] && gd.facing !== 0) errors.push(`${sp}/grown_${f}.json: wall form missing facing=0`);
      for (const sz of ["young", "sprout"]) {
        if (!fs.existsSync(path.join(DATA, `${sp}/${sz}_${f}.json`))) errors.push(`missing ${sp}/${sz}_${f}.json`);
      }
    }
  }
  for (const item of ["sodom_apple", "sodom_apple_seeds", "lions_ear_seeds", "sun_daisy_seeds", "african_lily_rhizome"]) {
    if (!fs.existsSync(path.join(ASSETS, `models/item/${item}.json`))) errors.push(`missing item model ${item}`);
    const dims = readPngDims(path.join(ASSETS, `textures/item/${item}.png`));
    if (!dims || dims[0] !== 16 || dims[1] !== 16) errors.push(`bad item png ${item}: ${dims}`);
    pngChecked++;
  }
  console.log(`\nOn-Disk Verify -> ${rootModels} root composite models, ${childParts} child parts, ${elementsChecked} legal elements, ${pngChecked} PNG checks -> ERRORS: ${errors.length}`);
  errors.slice(0, 20).forEach((e) => console.log("  ERROR:", e));
  return errors.length === 0;
}

const cmd = process.argv[2] || "counts";
if (cmd === "counts") process.exit(cmdCounts() ? 0 : 1);
else if (cmd === "game") { cmdGame(); process.exit(cmdVerify() ? 0 : 1); }
else if (cmd === "verify") process.exit(cmdVerify() ? 0 : 1);
else { console.log("Usage: node tools/woodland_flowers.js [counts | game | verify]"); process.exit(2); }
