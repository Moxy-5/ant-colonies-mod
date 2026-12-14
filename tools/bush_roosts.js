#!/usr/bin/env node
/*
 * bush_roosts.js: where a cricket hides best in each grown bush, tried against the bush's real leaves.
 *
 *   node tools/bush_roosts.js            score every bush and print its best roosts
 *   node tools/bush_roosts.js --write    ... and write them into data/antcolonies/<bush>/roosts.json (the game reads it)
 *   node tools/bush_roosts.js --draw     ... and draw each chosen roost seen through and as players see it
 *                                        (references/bush_roosts/<bush>_grown_<form>.png)
 *   node tools/bush_roosts.js raisin_bush natal_plum    only these bushes
 *
 * Why (2026-12-09, the user: crickets "crawl up into the bush so they're fully covered", two to a bush): two height rules
 * for the roosts (BushHides) both left crickets glimpsed through gaps in the leaves, as the films showed. So this tool
 * looks instead. A bush's model is read as the game draws it (its composite parts, each element's turn, the part's turn
 * about the block's middle, every face's uv into its painted sheet, Minecraft's cutout: a texel under 10 percent opaque
 * is not drawn). Every point along its climbing lines (the data's "climbs", the lines a cricket walks up), at least
 * MIN_UP px above the ground, is a roost to try: a cricket is set there as the game sets it (BushClimb: feet on the line,
 * its heading the last level way it walked, its pitch the last stretch's slope), its body sampled at BODY points, and a
 * line drawn from each to the eyes of a player standing round the bush (EYES: every 15 degrees, 2, 3 and 5 blocks from
 * its middle, crouching, standing and standing a block up). A body point is seen from an eye when no drawn texel lies
 * between. Each roost scores "shown", the share of its body seen on average over the eyes, and "glimpsed", the share of
 * eyes that see any of it; scored in each living look of the bush (its flowers and fruit cover a little more), the worst
 * look counts. The bush keeps its best two, at least APART px from each other (of roosts hidden alike, the higher).
 *
 * In roosts.json a roost is a climbing line ("line", its index in the bush's "climbs"), how far along it ("point": the
 * last whole point passed; "frac": the share of the next stretch walked past it, 0 when it ends at a point) and where
 * that is ("at", px round the root crown as the data has it, for the build check that the bush has not changed since).
 * The roosts are in the bush's own frame (facing north); the game turns them with the bush, as it does the lines.
 *
 * Run it again whenever a bush's model or climbing lines change (tools/raisin_bush.py game, tools/woodland_plants.js):
 * the build check (BushRoostsTest) fails while a roost no longer lies on its line.
 */
"use strict";
const fs = require("fs");
const path = require("path");
const zlib = require("zlib");
const { objFaces } = require("./obj_model.js");

const ROOT = path.resolve(__dirname, "..");
const ASSETS = path.join(ROOT, "savanna/src/main/resources/assets/antcolonies");
const DATA = path.join(ROOT, "savanna/src/main/resources/data/antcolonies");
const DRAWN = path.join(ROOT, "references/bush_roosts");

const MIN_UP = 6.0;          // px: a roost is up in the bush, not at a stem's foot (my pick)
const STEP = 1.0;            // px: roosts tried along each stretch of a climbing line
const APART = 5.0;           // px between a bush's two roosts: a cricket's length (0.30 blocks)
const STEEP = 0.3;           // as BushClimb: a stretch this steep keeps the heading walked before it
const ALPHA = 26;            // Minecraft's cutout drops a texel under 0.1 opaque
const NEAR = 0.35;           // px: a face this close to a body point is the stem it stands on, not cover
// the cricket's body round its feet (forward, up, side; px): Neon's model about 4.8 px long, 2 wide, its back 2.5 up
const BODY = [];
for (const f of [-2.0, -0.7, 0.7, 2.0]) for (const u of [1.0, 2.2]) for (const s of [-0.8, 0.8]) BODY.push([f, u, s]);
// where a player's eyes are: every 15 degrees round the bush's middle, 2, 3 and 5 blocks out, eyes 1.27 (crouching),
// 1.62 (standing) and 2.62 (standing a block up) above its ground; in px of the bush's block
const EYES = [];
for (let a = 0; a < 360; a += 15) for (const d of [2, 3, 5]) for (const h of [1.27, 1.62, 2.62]) {
  const r = a * Math.PI / 180;
  EYES.push([8 + d * 16 * Math.cos(r), h * 16, 8 + d * 16 * Math.sin(r)]);
}

// ---------------------------------------------------------------- small maths
const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const add = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
const mul = (a, k) => [a[0] * k, a[1] * k, a[2] * k];
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const lerp = (a, b, t) => add(a, mul(sub(b, a), t));
const r3 = (v) => Math.round(v * 1000) / 1000;

/** v turned about +axis by deg, right-handed, as Minecraft's FaceBakery turns an element and NeoForge a part. */
function turn(v, axis, deg) {
  const r = deg * Math.PI / 180, c = Math.cos(r), s = Math.sin(r), [x, y, z] = v;
  if (axis === "x") return [x, y * c - z * s, y * s + z * c];
  if (axis === "y") return [x * c + z * s, y, -x * s + z * c];
  return [x * c - y * s, x * s + y * c, z];
}

// ---------------------------------------------------------------- reading the files
const json = (file) => JSON.parse(fs.readFileSync(file, "utf8"));
const modelFile = (id) => path.join(ASSETS, "models", id.replace(/^antcolonies:/, "") + ".json");
const textureFile = (id) => path.join(ASSETS, "textures", id.replace(/^antcolonies:/, "") + ".png");

/** A PNG's alpha and colours (8-bit RGBA or RGB, not interlaced: what the makers write). */
const alphas = new Map();
function alphaOf(id) {
  if (alphas.has(id)) return alphas.get(id);
  const buf = fs.readFileSync(textureFile(id));
  let at = 8, w = 0, h = 0, type = 0;
  const idat = [];
  while (at < buf.length) {
    const len = buf.readUInt32BE(at), kind = buf.toString("ascii", at + 4, at + 8), body = buf.subarray(at + 8, at + 8 + len);
    if (kind === "IHDR") {
      w = body.readUInt32BE(0); h = body.readUInt32BE(4); type = body[9];
      if (body[8] !== 8 || (type !== 6 && type !== 2) || body[12] !== 0) throw new Error(`${id}: a PNG kind this tool cannot read`);
    } else if (kind === "IDAT") idat.push(body);
    at += 12 + len;
  }
  const bpp = type === 6 ? 4 : 3, raw = zlib.inflateSync(Buffer.concat(idat)), stride = w * bpp;
  const px = Buffer.alloc(stride * h), out = new Uint8Array(w * h), rgb = new Uint8Array(w * h * 3);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (stride + 1)], row = raw.subarray(y * (stride + 1) + 1, (y + 1) * (stride + 1));
    for (let i = 0; i < stride; i++) {
      const a = i >= bpp ? px[y * stride + i - bpp] : 0, b = y > 0 ? px[(y - 1) * stride + i] : 0;
      const c = i >= bpp && y > 0 ? px[(y - 1) * stride + i - bpp] : 0;
      let v = row[i];
      if (f === 1) v += a;
      else if (f === 2) v += b;
      else if (f === 3) v += (a + b) >> 1;
      else if (f === 4) { const p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c); v += pa <= pb && pa <= pc ? a : pb <= pc ? b : c; }
      px[y * stride + i] = v & 255;
    }
    for (let x = 0; x < w; x++) {
      out[y * w + x] = bpp === 4 ? px[y * stride + x * 4 + 3] : 255;
      for (let k = 0; k < 3; k++) rgb[(y * w + x) * 3 + k] = px[y * stride + x * bpp + k];
    }
  }
  const sheet = { w, h, a: out, rgb };
  alphas.set(id, sheet);
  return sheet;
}

// a face's corners (top left, top right, bottom right, bottom left), as Minecraft lays a face's uv over its box
function corners(face, [x0, y0, z0], [x1, y1, z1]) {
  switch (face) {
    case "north": return [[x1, y1, z0], [x0, y1, z0], [x0, y0, z0], [x1, y0, z0]];
    case "south": return [[x0, y1, z1], [x1, y1, z1], [x1, y0, z1], [x0, y0, z1]];
    case "west": return [[x0, y1, z0], [x0, y1, z1], [x0, y0, z1], [x0, y0, z0]];
    case "east": return [[x1, y1, z1], [x1, y1, z0], [x1, y0, z0], [x1, y0, z1]];
    case "up": return [[x0, y1, z0], [x1, y1, z0], [x1, y1, z1], [x0, y1, z1]];
    default: return [[x0, y0, z1], [x1, y0, z1], [x1, y0, z0], [x0, y0, z0]];
  }
}

/**
 * A look of the bush (one composite model) as flat faces: for each its top left corner, its two edges, its normal and
 * the uv at its corner and along each edge, and its sheet's alpha.
 */
function facesOf(modelId) {
  const model = json(modelFile(modelId)), faces = [];
  for (const child of Object.values(model.children || {})) {
    if (child.loader === "neoforge:obj") {        // (the thorn bushes: their shape is one .obj, tools/thorn_bushes.js)
      for (const f of objFaces(child, (id) => path.join(ASSETS, id.replace(/^antcolonies:/, "")))) {
        // a four-cornered face's corners round from any of them: two edges from the first
        const P = f.pts[0], A = sub(f.pts[3], P), B = sub(f.pts[1], P), AA = dot(A, A), BB = dot(B, B);
        faces.push({
          P, A, B, N: cross(A, B), AA, BB, uv: f.uvs[0],
          dA: [f.uvs[3][0] - f.uvs[0][0], f.uvs[3][1] - f.uvs[0][1]], dB: [f.uvs[1][0] - f.uvs[0][0], f.uvs[1][1] - f.uvs[0][1]], sheet: alphaOf(f.texture),
        });
      }
      continue;
    }
    const part = json(modelFile(child.parent)), yTurn = child.transform?.rotation?.y || 0;
    if (child.transform && child.transform.origin !== "center") throw new Error(`${modelId}: a part turned about ${child.transform.origin}`);
    const textures = { ...(part.textures || {}), ...(child.textures || {}) };
    for (const el of part.elements || []) {
      const rot = el.rotation;
      const place = (p) => {
        let q = rot && rot.angle ? add(turn(sub(p, rot.origin), rot.axis, rot.angle), rot.origin) : p;
        if (yTurn) q = add(turn(sub(q, [8, 8, 8]), "y", yTurn), [8, 8, 8]);
        return q;
      };
      for (const [name, f] of Object.entries(el.faces)) {
        if (!f.uv) throw new Error(`${child.parent}: a face with no uv`);
        let tex = f.texture;
        while (tex.startsWith("#")) tex = textures[tex.slice(1)];
        // Minecraft's own order of a face's corners (top left, bottom left, bottom right, top right) and the uv corner
        // each takes, shifted by the face's turn
        const c = corners(name, el.from, el.to), mc = [c[0], c[3], c[2], c[1]].map(place);
        const k = ((f.rotation || 0) / 90) | 0, [u0, v0, u1, v1] = f.uv;
        const uvs = [0, 1, 2, 3].map((i) => {
          const j = (i + k) % 4;
          return [j === 0 || j === 1 ? u0 : u1, j === 0 || j === 3 ? v0 : v1];
        });
        const P = mc[0], A = sub(mc[3], mc[0]), B = sub(mc[1], mc[0]);
        const AA = dot(A, A), BB = dot(B, B);
        if (AA < 1e-9 || BB < 1e-9) continue;
        faces.push({
          P, A, B, N: cross(A, B), AA, BB, uv: uvs[0],
          dA: [uvs[3][0] - uvs[0][0], uvs[3][1] - uvs[0][1]], dB: [uvs[1][0] - uvs[0][0], uvs[1][1] - uvs[0][1]], sheet: alphaOf(tex),
        });
      }
    }
  }
  return pack(faces);
}

/** The faces in flat arrays, for speed. */
function pack(faces) {
  const n = faces.length, F = new Float64Array(n * 20), sheets = [];
  faces.forEach((f, i) => {
    if (f.dA.length !== 2 || f.dB.length !== 2) throw new Error("a face's uv steps are not two numbers");
    F.set([...f.P, ...f.A, ...f.B, ...f.N, 1 / f.AA, 1 / f.BB, f.uv[0], f.uv[1], f.dA[0], f.dA[1], f.dB[0], f.dB[1]], i * 20);
    sheets.push(f.sheet);
  });
  return { n, F, sheets };
}

/** Whether the straight line from s to e passes through a drawn texel of the faces. */
function blocked(look, s, e) {
  const { n, F, sheets } = look;
  const dx = e[0] - s[0], dy = e[1] - s[1], dz = e[2] - s[2], len = Math.hypot(dx, dy, dz), tMin = NEAR / len;
  for (let i = 0; i < n; i++) {
    const o = i * 20, nx = F[o + 9], ny = F[o + 10], nz = F[o + 11];
    const den = dx * nx + dy * ny + dz * nz;
    if (den > -1e-12 && den < 1e-12) continue;
    const px = F[o] - s[0], py = F[o + 1] - s[1], pz = F[o + 2] - s[2];
    const t = (px * nx + py * ny + pz * nz) / den;
    if (t <= tMin || t >= 1) continue;
    const hx = s[0] + dx * t - F[o], hy = s[1] + dy * t - F[o + 1], hz = s[2] + dz * t - F[o + 2];
    const a = (hx * F[o + 3] + hy * F[o + 4] + hz * F[o + 5]) * F[o + 12];
    if (a < 0 || a > 1) continue;
    const b = (hx * F[o + 6] + hy * F[o + 7] + hz * F[o + 8]) * F[o + 13];
    if (b < 0 || b > 1) continue;
    const u = F[o + 14] + a * F[o + 16] + b * F[o + 18], v = F[o + 15] + a * F[o + 17] + b * F[o + 19];
    const sh = sheets[i];
    const tx = Math.min(sh.w - 1, Math.max(0, Math.floor(u / 16 * sh.w)));
    const ty = Math.min(sh.h - 1, Math.max(0, Math.floor(v / 16 * sh.h)));
    if (sh.a[ty * sh.w + tx] >= ALPHA) return true;
  }
  return false;
}

// ---------------------------------------------------------------- the roosts to try
/** A climbing line's point (px round the root crown) in the model's px. */
const inModel = (p) => [p[0] + 8, p[1], p[2] + 8];

/** Every roost along the bush's climbing lines at least MIN_UP up, with the cricket's body points there; none twice. */
function roostsOf(climbs) {
  const out = [];
  climbs.forEach((line, li) => {
    for (let i = 1; i < line.length; i++) {
      const from = line[i - 1], to = line[i], d = sub(to, from), len = Math.hypot(...d);
      const steps = Math.max(1, Math.ceil(len / STEP));
      for (let s = 1; s <= steps; s++) {
        const f = s / steps, at = lerp(from, to, f);
        if (at[1] < MIN_UP) continue;
        if (out.some((r) => Math.hypot(...sub(r.at, at)) < 0.3)) continue;
        // where it ends on the line: the last whole point passed and the share of the next stretch walked past it
        const roost = f >= 1 ? { line: li, point: i, frac: 0 } : { line: li, point: i - 1, frac: f };
        out.push({ ...roost, at, body: bodyAt(line.slice(0, i).concat([at])) });
      }
    }
  });
  return out;
}

/** The cricket's body points (model px) at the end of a climb, set as BushClimb sets it. */
function bodyAt(walk) {
  let heading = null;
  for (let i = 1; i < walk.length; i++) {
    const d = sub(walk[i], walk[i - 1]), flat = Math.hypot(d[0], d[2]);
    if (flat > STEEP * Math.hypot(...d)) heading = [d[0] / flat, 0, d[2] / flat];
  }
  heading = heading || [1, 0, 0];
  const last = sub(walk[walk.length - 1], walk[walk.length - 2]);
  const pitch = Math.atan2(last[1], Math.hypot(last[0], last[2]));
  const fwd = [heading[0] * Math.cos(pitch), Math.sin(pitch), heading[2] * Math.cos(pitch)];
  const up = [-heading[0] * Math.sin(pitch), Math.cos(pitch), -heading[2] * Math.sin(pitch)];
  const side = [-heading[2], 0, heading[0]];
  const feet = inModel(walk[walk.length - 1]);
  return BODY.map(([f, u, s]) => add(feet, add(mul(fwd, f), add(mul(up, u), mul(side, s)))));
}

/** How much of a cricket at the roost the players see in this look: shown (share of its body, on average), glimpsed. */
function seen(look, roost) {
  let shown = 0, glimpsed = 0;
  for (const eye of EYES) {
    let k = 0;
    for (const b of roost.body) if (!blocked(look, b, eye)) k++;
    shown += k / roost.body.length;
    if (k) glimpsed++;
  }
  return { shown: shown / EYES.length, glimpsed: glimpsed / EYES.length };
}

// ---------------------------------------------------------------- the bushes
/** The grown bushes: each data folder whose grown forms have climbing lines, with its living looks from its block states. */
function bushes(only) {
  const out = [];
  for (const sp of fs.readdirSync(DATA).sort()) {
    if (only.length && !only.includes(sp) || !fs.statSync(path.join(DATA, sp)).isDirectory()) continue;
    const forms = fs.readdirSync(path.join(DATA, sp)).map((f) => /^grown_(\d+)\.json$/.exec(f)).filter(Boolean)
      .map((m) => +m[1]).sort((a, b) => a - b);
    const states = path.join(ASSETS, "blockstates", sp + ".json");
    if (!forms.length || !fs.existsSync(states)) continue;
    const variants = json(states).variants || {};
    for (const form of forms) {
      const data = json(path.join(DATA, sp, `grown_${form}.json`));
      if (!data.climbs || !data.climbs.length) continue;
      const looks = new Set();
      for (const [key, v] of Object.entries(variants)) {
        const m = (Array.isArray(v) ? v[0] : v).model;
        if (!/stage=burned/.test(key) && new RegExp(`/grown_${form}_[a-z_]+$`).test(m)) looks.add(m);
      }
      if (looks.size) out.push({ species: sp, form, climbs: data.climbs, looks: [...looks].sort() });
    }
  }
  return out;
}

/** The bush's best two roosts, at least APART px apart, the worst of its looks counting. */
function choose(bush) {
  const looks = bush.looks.map((m) => ({ id: m, faces: facesOf(m) }));
  const tried = roostsOf(bush.climbs).map((r) => {
    let worst = { shown: -1, glimpsed: -1 };
    for (const look of looks) {
      const s = seen(look.faces, r);
      if (s.shown > worst.shown || s.shown === worst.shown && s.glimpsed > worst.glimpsed) worst = s;
    }
    return { ...r, ...worst };
  });
  tried.sort((a, b) => a.shown - b.shown || a.glimpsed - b.glimpsed || b.at[1] - a.at[1]);   // equally hidden: the higher
  const best = [];
  for (const r of tried) {
    if (best.every((b) => Math.hypot(...sub(b.at, r.at)) >= APART)) best.push(r);
    if (best.length === 2) break;
  }
  return { tried, best, looks };
}

// ---------------------------------------------------------------- drawing a roost as players see it
/** The colour of the nearest drawn texel along a line from an eye (null: none), shaded a little by the face's slope. */
function colourAt(look, eye, dir) {
  const { n, F, sheets } = look;
  let best = Infinity, col = null;
  for (let i = 0; i < n; i++) {
    const o = i * 20, nx = F[o + 9], ny = F[o + 10], nz = F[o + 11], den = dir[0] * nx + dir[1] * ny + dir[2] * nz;
    if (den > -1e-12 && den < 1e-12) continue;
    const t = ((F[o] - eye[0]) * nx + (F[o + 1] - eye[1]) * ny + (F[o + 2] - eye[2]) * nz) / den;
    if (t <= 0 || t >= best) continue;
    const hx = eye[0] + dir[0] * t - F[o], hy = eye[1] + dir[1] * t - F[o + 1], hz = eye[2] + dir[2] * t - F[o + 2];
    const a = (hx * F[o + 3] + hy * F[o + 4] + hz * F[o + 5]) * F[o + 12];
    if (a < 0 || a > 1) continue;
    const b = (hx * F[o + 6] + hy * F[o + 7] + hz * F[o + 8]) * F[o + 13];
    if (b < 0 || b > 1) continue;
    const u = F[o + 14] + a * F[o + 16] + b * F[o + 18], v = F[o + 15] + a * F[o + 17] + b * F[o + 19], sh = sheets[i];
    const tx = Math.min(sh.w - 1, Math.max(0, Math.floor(u / 16 * sh.w))), ty = Math.min(sh.h - 1, Math.max(0, Math.floor(v / 16 * sh.h)));
    const k = ty * sh.w + tx;
    if (sh.a[k] < ALPHA) continue;
    const shade = 0.75 + 0.25 * Math.abs(ny) / Math.hypot(nx, ny, nz);
    best = t;
    col = [sh.rgb[k * 3] * shade, sh.rgb[k * 3 + 1] * shade, sh.rgb[k * 3 + 2] * shade];
  }
  return col;
}

/**
 * A picture of the bush from a player's eye, aimed at the cricket: the bush in its painted colours on grass and sky;
 * "see-through" draws the bush faint and the whole cricket red, else only the cricket's points the eye truly sees.
 */
function draw(look, roost, eye, size, seeThrough) {
  const target = roost.body.reduce((a, b) => add(a, mul(b, 1 / roost.body.length)), [0, 0, 0]);
  const fwd = mul(sub(target, eye), 1 / Math.hypot(...sub(target, eye)));
  const right = mul(cross(fwd, [0, 1, 0]), 1 / Math.hypot(...cross(fwd, [0, 1, 0]))), up = cross(right, fwd);
  const fov = Math.tan(20 * Math.PI / 180), img = Buffer.alloc(size * size * 4);
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
    const dir = add(fwd, add(mul(right, (2 * (x + 0.5) / size - 1) * fov), mul(up, (1 - 2 * (y + 0.5) / size) * fov)));
    let col = colourAt(look, eye, dir);
    if (!col) col = dir[1] < 0 ? [96, 140, 60] : [160, 196, 240];        // the ground and the sky
    else if (seeThrough) col = col.map((c) => c * 0.35 + 255 * 0.65);
    img.set([...col.map((c) => Math.round(c)), 255], (y * size + x) * 4);
  }
  for (const b of roost.body) {
    if (!seeThrough && blocked(look, b, eye)) continue;
    const d = sub(b, eye), z = dot(d, fwd), sx = dot(d, right) / z / fov, sy = dot(d, up) / z / fov;
    const x = Math.round((sx + 1) / 2 * size), y = Math.round((1 - sy) / 2 * size);
    for (let i = -2; i <= 2; i++) for (let j = -2; j <= 2; j++) {
      const xx = x + i, yy = y + j;
      if (xx >= 0 && yy >= 0 && xx < size && yy < size) img.set([225, 25, 25, 255], (yy * size + xx) * 4);
    }
  }
  return img;
}

function crc32(buf) {
  let c, crc = 0xffffffff;
  for (let n = 0; n < buf.length; n++) {
    c = (crc ^ buf[n]) & 0xff;
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    crc = (crc >>> 8) ^ c;
  }
  return (crc ^ 0xffffffff) >>> 0;
}
function png(w, h, rgba) {
  const chunk = (type, data) => {
    const len = Buffer.alloc(4); len.writeUInt32BE(data.length, 0);
    const body = Buffer.concat([Buffer.from(type, "ascii"), data]), crc = Buffer.alloc(4);
    crc.writeUInt32BE(crc32(body), 0);
    return Buffer.concat([len, body, crc]);
  };
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) rgba.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4);
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk("IHDR", ihdr),
    chunk("IDAT", zlib.deflateSync(raw, { level: 9 })), chunk("IEND", Buffer.alloc(0))]);
}

/**
 * A sheet of pictures of a bush's roosts from four sides, a player standing 3 blocks off: for each roost a row seen
 * through (the cricket red where it sits) and a row as the player sees it (red only where any of it shows).
 */
function drawSheet(file, look, roosts) {
  const S = 200, cols = 4, rows = roosts.length * 2, img = Buffer.alloc(S * cols * S * rows * 4);
  roosts.forEach((r, k) => {
    for (const seeThrough of [true, false]) {
      const row = k * 2 + (seeThrough ? 0 : 1);
      for (let c = 0; c < cols; c++) {
        const a = (c * 90 + 30) * Math.PI / 180, eye = [8 + 48 * Math.cos(a), 1.62 * 16, 8 + 48 * Math.sin(a)];
        const tile = draw(look, r, eye, S, seeThrough);
        for (let y = 0; y < S; y++) tile.copy(img, ((row * S + y) * S * cols + c * S) * 4, y * S * 4, (y + 1) * S * 4);
      }
    }
  });
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, png(S * cols, S * rows, img));
}

// ---------------------------------------------------------------- main
function main() {
  const args = process.argv.slice(2), write = args.includes("--write"), drawIt = args.includes("--draw");
  const v = args.indexOf("--view");
  if (v >= 0) {   // --view <model id> <dx> <dy> <dz> <lens> <w> <h> <file>
    const [id, dx, dy, dz, lens, w, h, file] = args.slice(v + 1);
    view(id, [+dx, +dy, +dz], +lens, +w, +h, file);
    return;
  }
  const only = args.filter((a) => !a.startsWith("--"));
  const files = new Map();
  for (const bush of bushes(only)) {
    const t0 = Date.now(), { tried, best, looks } = choose(bush);
    const pct = (v) => (v * 100).toFixed(1).padStart(5) + "%";
    console.log(`${bush.species} grown_${bush.form}: ${tried.length} roosts tried in ${looks.length} looks (${Date.now() - t0} ms)`);
    for (const r of best) {
      console.log(`   line ${r.line} point ${r.point} +${r.frac.toFixed(2)} at [${r.at.map((v) => v.toFixed(1))}]: shown ${pct(r.shown)}, glimpsed ${pct(r.glimpsed)}`);
    }
    const shownAll = tried.map((r) => r.shown).sort((a, b) => a - b);
    console.log(`   all tried: best ${pct(shownAll[0])}, middle ${pct(shownAll[shownAll.length >> 1])}, worst ${pct(shownAll[shownAll.length - 1])}`);
    if (best.length < 2) console.log("   !! fewer than two roosts");
    if (!files.has(bush.species)) files.set(bush.species, {});
    files.get(bush.species)[`grown_${bush.form}`] = best.map((r) => ({
      line: r.line, point: r.point, frac: r3(r.frac), at: r.at.map(r3), shown: r3(r.shown), glimpsed: r3(r.glimpsed),
    }));
    const plain = looks.find((l) => /_leafy$/.test(l.id)) || looks[0];   // drawn in its everyday look
    if (drawIt) drawSheet(path.join(DRAWN, `${bush.species}_grown_${bush.form}.png`), plain.faces, best);
  }
  if (write) {
    for (const [sp, forms] of files) {
      const out = {
        note: "Written by tools/bush_roosts.js (do not edit): each grown form's two best-hidden roosts for crickets on its climbing lines.",
        ...forms,
      };
      fs.writeFileSync(path.join(DATA, sp, "roosts.json"), JSON.stringify(out, null, 2) + "\n");
      console.log(`wrote data/antcolonies/${sp}/roosts.json`);
    }
  }
}

if (require.main === module) main();
else module.exports = { alphaOf, facesOf, blocked, roostsOf, bushes, seen, bodyAt };
