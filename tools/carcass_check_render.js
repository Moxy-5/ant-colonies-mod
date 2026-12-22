#!/usr/bin/env node
/**
 * Fast pure-Node textured 3D perspective Z-buffer contact-sheet renderer for carcass self-inspection.
 * Uses the exact same GeckoLib bone hierarchy & texture atlas as Three.js / Minecraft.
 */
'use strict';

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

// Reuse PNG encoder/decoder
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
function decodeDataUriPng(uri) {
  const buf = Buffer.from(uri.split(',')[1], 'base64');
  let pos = 8, width = 0, height = 0, colorType = 2;
  const idat = [];
  while (pos < buf.length) {
    const len = buf.readUInt32BE(pos);
    const type = buf.toString('ascii', pos + 4, pos + 8);
    const data = buf.subarray(pos + 8, pos + 8 + len);
    pos += 12 + len;
    if (type === 'IHDR') { width = data.readUInt32BE(0); height = data.readUInt32BE(4); colorType = data[9]; }
    else if (type === 'IDAT') idat.push(data);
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
function writePng(filePath, width, height, rgb) {
  const sig = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]);
  const chunk = (type, data) => {
    const len = Buffer.alloc(4); len.writeUInt32BE(data.length, 0);
    const tb = Buffer.from(type, 'ascii');
    const cb = Buffer.alloc(4); cb.writeUInt32BE(crc32(Buffer.concat([tb, data])), 0);
    return Buffer.concat([len, tb, data, cb]);
  };
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(width, 0); ihdr.writeUInt32BE(height, 4); ihdr[8] = 8; ihdr[9] = 2;
  const stride = width * 3, raw = Buffer.alloc(height * (stride + 1));
  for (let y = 0; y < height; y++) { raw[y * (stride + 1)] = 0; raw.set(rgb.subarray(y * stride, (y + 1) * stride), y * (stride + 1) + 1); }
  fs.mkdirSync(path.dirname(filePath), { recursive: true });
  fs.writeFileSync(filePath, Buffer.concat([sig, chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw, { level: 6 })), chunk('IEND', Buffer.alloc(0))]));
}

// Matrix math (exact match to viewer_common.js)
function mat4Id() { const m = new Float64Array(16); m[0] = m[5] = m[10] = m[15] = 1; return m; }
function mat4Mul(a, b) {
  const o = new Float64Array(16);
  for (let r = 0; r < 4; r++) for (let c = 0; c < 4; c++) { let s = 0; for (let k = 0; k < 4; k++) s += a[r * 4 + k] * b[k * 4 + c]; o[r * 4 + c] = s; }
  return o;
}
function mat4Trans(x, y, z) { const m = mat4Id(); m[3] = x; m[7] = y; m[11] = z; return m; }
function mat4RotX(d) { const r = d * Math.PI / 180, c = Math.cos(r), s = Math.sin(r), m = mat4Id(); m[5] = c; m[6] = -s; m[9] = s; m[10] = c; return m; }
function mat4RotY(d) { const r = d * Math.PI / 180, c = Math.cos(r), s = Math.sin(r), m = mat4Id(); m[0] = c; m[2] = s; m[8] = -s; m[10] = c; return m; }
function mat4RotZ(d) { const r = d * Math.PI / 180, c = Math.cos(r), s = Math.sin(r), m = mat4Id(); m[0] = c; m[1] = -s; m[4] = s; m[5] = c; return m; }
function setRotMat(r) { return mat4Mul(mat4RotZ(-r[2]), mat4Mul(mat4RotY(r[1]), mat4RotX(-r[0]))); }
function xform(m, p) { return [m[0]*p[0]+m[1]*p[1]+m[2]*p[2]+m[3], m[4]*p[0]+m[5]*p[1]+m[6]*p[2]+m[7], m[8]*p[0]+m[9]*p[1]+m[10]*p[2]+m[11]]; }
function norm3(v) { const l = Math.hypot(v[0], v[1], v[2]) || 1; return [v[0]/l, v[1]/l, v[2]/l]; }
function cross3(a, b) { return [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]]; }
function sub3(a, b) { return [a[0]-b[0], a[1]-b[1], a[2]-b[2]]; }
function dot3(a, b) { return a[0]*b[0] + a[1]*b[1] + a[2]*b[2]; }

// Extract triangles in world coordinates (in blocks, 16 px = 1 block) with UV coords
function extractTriangles(model, hiddenSet = null) {
  const byName = {};
  model.bones.forEach(b => byName[b.name] = b);
  function isHidden(b) {
    if (!hiddenSet) return false;
    let cur = b;
    while (cur) {
      if (hiddenSet.has(cur.name)) return true;
      cur = cur.parent ? byName[cur.parent] : null;
    }
    return false;
  }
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
  const sc = (model.scale || 1.0) / 16.0;
  const tris = [];
  // 6 box faces matching Three.js BoxGeometry UV orientation
  const FACE_VERTS = {
    east:  [[1,1,1],[1,1,0],[1,0,0],[1,0,1]],
    west:  [[0,1,0],[0,1,1],[0,0,1],[0,0,0]],
    up:    [[0,1,0],[1,1,0],[1,1,1],[0,1,1]],
    down:  [[0,0,1],[1,0,1],[1,0,0],[0,0,0]],
    south: [[0,1,1],[1,1,1],[1,0,1],[0,0,1]],
    north: [[1,1,0],[0,1,0],[0,0,0],[1,0,0]],
  };
  for (const b of model.bones) {
    if (isHidden(b)) continue;
    const bm = getM(b.name);
    for (const c of (b.cubes || [])) {
      let cm = bm;
      const ref = c.rotation ? (c.pivot || [0, 0, 0]) : b.pivot;
      if (c.rotation) {
        const cp = c.pivot || [0, 0, 0];
        cm = mat4Mul(bm, mat4Mul(mat4Trans(cp[0]-b.pivot[0], cp[1]-b.pivot[1], cp[2]-b.pivot[2]), setRotMat(c.rotation)));
      }
      for (const [fname, corners] of Object.entries(FACE_VERTS)) {
        const fuv = c.uv && c.uv[fname];
        if (!fuv) continue;
        const [u0, v0] = fuv.uv, [uw, vh] = fuv.uv_size;
        const pts = corners.map(([dx, dy, dz]) => {
          const p = xform(cm, [c.origin[0]+dx*c.size[0]-ref[0], c.origin[1]+dy*c.size[1]-ref[1], c.origin[2]+dz*c.size[2]-ref[2]]);
          return [p[0]*sc, p[1]*sc, p[2]*sc];
        });
        const uvs = [[u0, v0], [u0+uw, v0], [u0+uw, v0+vh], [u0, v0+vh]];
        const n = norm3(cross3(sub3(pts[1], pts[0]), sub3(pts[2], pts[0])));
        tris.push({ p: [pts[0], pts[1], pts[2]], uv: [uvs[0], uvs[1], uvs[2]], n });
        tris.push({ p: [pts[0], pts[2], pts[3]], uv: [uvs[0], uvs[2], uvs[3]], n });
      }
    }
  }
  return tris;
}

function renderPanel(tris, tex, W, H, camPos, camTgt) {
  const rgb = new Uint8Array(W * H * 3);
  const zbuf = new Float32Array(W * H);
  zbuf.fill(1e9);

  // Sky + warm savanna ground background gradient
  for (let y = 0; y < H; y++) {
    const t = y / H;
    const r = t < 0.35 ? 195 + t * 40 : 185 - (t - 0.35) * 38;
    const g = t < 0.35 ? 215 + t * 25 : 148 - (t - 0.35) * 34;
    const b = t < 0.35 ? 232 - t * 20 : 86 - (t - 0.35) * 24;
    for (let x = 0; x < W; x++) {
      const i = (y * W + x) * 3;
      rgb[i] = r; rgb[i+1] = g; rgb[i+2] = b;
    }
  }

  // Camera basis
  const fwd = norm3(sub3(camTgt, camPos));
  let upRef = [0, 1, 0];
  if (Math.abs(dot3(fwd, upRef)) > 0.98) upRef = [0, 0, -1];
  const right = norm3(cross3(fwd, upRef));
  const up = cross3(right, fwd);
  const fov = 36 * Math.PI / 180;
  const f = (H * 0.5) / Math.tan(fov * 0.5);
  const lightDir = norm3([0.55, 0.85, 0.45]);

  // Ground plane y=0 subtle checkerboard
  for (let y = 0; y < H; y++) {
    for (let x = 0; x < W; x++) {
      const dx = (x - W * 0.5) / f, dy = (H * 0.5 - y) / f;
      const dir = norm3([fwd[0]+right[0]*dx+up[0]*dy, fwd[1]+right[1]*dx+up[1]*dy, fwd[2]+right[2]*dx+up[2]*dy]);
      if (dir[1] < -1e-4) {
        const tHit = -camPos[1] / dir[1];
        if (tHit > 0 && tHit < 22) {
          const gx = camPos[0] + dir[0]*tHit, gz = camPos[2] + dir[2]*tHit;
          const chk = ((Math.floor(gx) + Math.floor(gz)) & 1) ? 0.94 : 1.02;
          const fog = Math.min(1, tHit / 22);
          const idx = (y * W + x) * 3;
          rgb[idx]   = Math.round((185 * chk) * (1 - fog) + 205 * fog);
          rgb[idx+1] = Math.round((142 * chk) * (1 - fog) + 215 * fog);
          rgb[idx+2] = Math.round((74 * chk)  * (1 - fog) + 225 * fog);
          zbuf[y * W + x] = tHit;
        }
      }
    }
  }

  function proj(p) {
    const d = sub3(p, camPos);
    const cz = dot3(d, fwd);
    const cx = dot3(d, right);
    const cy = dot3(d, up);
    return [W * 0.5 + (cx / cz) * f, H * 0.5 - (cy / cz) * f, cz];
  }

  for (const tri of tris) {
    const s = tri.p.map(proj);
    if (s[0][2] <= 0.05 || s[1][2] <= 0.05 || s[2][2] <= 0.05) continue;
    const minX = Math.max(0, Math.floor(Math.min(s[0][0], s[1][0], s[2][0])));
    const maxX = Math.min(W - 1, Math.ceil(Math.max(s[0][0], s[1][0], s[2][0])));
    const minY = Math.max(0, Math.floor(Math.min(s[0][1], s[1][1], s[2][1])));
    const maxY = Math.min(H - 1, Math.ceil(Math.max(s[0][1], s[1][1], s[2][1])));
    const area = (s[1][0]-s[0][0])*(s[2][1]-s[0][1]) - (s[2][0]-s[0][0])*(s[1][1]-s[0][1]);
    if (Math.abs(area) < 1e-4) continue;
    const invA = 1 / area;
    const nl = Math.abs(dot3(tri.n, lightDir));
    const shade = 0.52 + 0.48 * nl;
    const iz0 = 1/s[0][2], iz1 = 1/s[1][2], iz2 = 1/s[2][2];
    const u0 = tri.uv[0][0]*iz0, v0 = tri.uv[0][1]*iz0;
    const u1 = tri.uv[1][0]*iz1, v1 = tri.uv[1][1]*iz1;
    const u2 = tri.uv[2][0]*iz2, v2 = tri.uv[2][1]*iz2;

    for (let y = minY; y <= maxY; y++) {
      for (let x = minX; x <= maxX; x++) {
        const px = x + 0.5, py = y + 0.5;
        const w0 = ((s[1][0]-px)*(s[2][1]-py) - (s[2][0]-px)*(s[1][1]-py)) * invA;
        const w1 = ((s[2][0]-px)*(s[0][1]-py) - (s[0][0]-px)*(s[2][1]-py)) * invA;
        const w2 = 1 - w0 - w1;
        if (w0 < -1e-4 || w1 < -1e-4 || w2 < -1e-4) continue;
        const iz = w0*iz0 + w1*iz1 + w2*iz2;
        const z = 1 / iz;
        const pIdx = y * W + x;
        if (z >= zbuf[pIdx]) continue;
        zbuf[pIdx] = z;
        const u = Math.max(0, Math.min(tex.width - 1, Math.floor((w0*u0 + w1*u1 + w2*u2) * z)));
        const v = Math.max(0, Math.min(tex.height - 1, Math.floor((w0*v0 + w1*v1 + w2*v2) * z)));
        const ti = (v * tex.width + u) * 3;
        const oi = pIdx * 3;
        rgb[oi]   = Math.min(255, Math.round(tex.rgb[ti]   * shade));
        rgb[oi+1] = Math.min(255, Math.round(tex.rgb[ti+1] * shade));
        rgb[oi+2] = Math.min(255, Math.round(tex.rgb[ti+2] * shade));
      }
    }
  }
  return rgb;
}

function stitchGrid(panels, pw, ph, cols, rows) {
  const W = pw * cols, H = ph * rows;
  const out = new Uint8Array(W * H * 3);
  panels.forEach((p, idx) => {
    const col = idx % cols, row = Math.floor(idx / cols);
    for (let y = 0; y < ph; y++) {
      const dstRow = (row * ph + y) * W + col * pw;
      const srcRow = y * pw;
      out.set(p.subarray(srcRow * 3, (srcRow + pw) * 3), dstRow * 3);
    }
  });
  return { W, H, rgb: out };
}

const bundlePath = process.argv[2];
const outDir = process.argv[3];
const bundle = JSON.parse(fs.readFileSync(bundlePath, 'utf8'));
const PW = 480, PH = 340;

if (bundle.models.some(x => x.kind === 'meaty')) {
  // Peelable bundle inspection sheets (works for Buffalo, Impala, Warthog, Gemsbok!)
  const variants = [...new Set(bundle.models.map(x => x.variant))];
  for (const variant of variants) {
    const mMeaty = bundle.models.find(x => x.variant === variant && x.kind === 'meaty' && (!x.coat || x.coat === 'cinnamon' || x.coat === 'default'));
    const mGold  = bundle.models.find(x => x.variant === variant && x.kind === 'meaty' && x.coat === 'golden');
    const mBones = bundle.models.find(x => x.variant === variant && x.kind === 'bones');
    if (!mMeaty || !mBones) continue;
    const isImpala = /impala/i.test(bundle.species || mMeaty.name);
    const isWarthog = /warthog/i.test(bundle.species || mMeaty.name);
    const isGemsbok = /gemsbok/i.test(bundle.species || mMeaty.name);
    const sc = isImpala
      ? (variant === 'fawn' ? 0.42 : variant === 'female' ? 0.62 : 0.68)
      : isWarthog
        ? (variant === 'piglet' ? 0.36 : variant === 'sow' ? 0.56 : 0.64)
        : isGemsbok
          ? (variant === 'baby' ? 0.52 : variant === 'female' ? 0.84 : 0.90)
          : (variant === 'calf' ? 0.50 : 1.0);
    const texM = decodeDataUriPng(mMeaty.texture);
    const texB = decodeDataUriPng(mBones.texture);

    const hideAll = new Set();
    for (const p of mMeaty.pieces) for (const bn of (p.bones || [p.id])) hideAll.add(bn);
    const hideMid = new Set([
      'piece_hide_flank', 'piece_hide_chest', 'piece_hide_shoulder', 'piece_hide_haunch', 'piece_hide_neck', 'piece_hide_neck_mid',
      'piece_meat_flank', 'piece_meat_ribs_mid', 'piece_meat_leg_front', 'piece_meat_leg_hind',
      'piece_head_flesh', 'piece_jaw_flesh', 'piece_leg_front_whole', 'piece_leg_hind_whole', 'piece_tail',
    ]);

    const states = [
      { model: mMeaty, tex: texM, hide: new Set() },       // 0: Fresh (0 eaten)
      { model: mMeaty, tex: texM, hide: hideMid },         // 1: Mid-feast (skull + detached upper legs!)
      { model: mMeaty, tex: texM, hide: hideAll },         // 2: All 23 peeled (pure desert skull & ribcage!)
      { model: mBones, tex: texB, hide: new Set() },       // 3: Stage 4 desert skeleton + loose femur!
    ];
    const camHero = isImpala ? [-2.75*sc, 2.2*sc, -2.55*sc] : [2.85*sc, 2.2*sc, -2.55*sc];
    const tgtHero = isImpala ? [0.15*sc, 0.36*sc, -0.15*sc] : isWarthog ? [0, 0.34*sc, -0.18*sc] : [0, 0.48*sc, 0.12*sc];
    const heroPanels = states.map(st => renderPanel(extractTriangles(st.model, st.hide), st.tex, PW, PH, camHero, tgtHero));
    const hGrid = stitchGrid(heroPanels, PW, PH, 2, 2);
    writePng(path.join(outDir, `${variant}_peel_progression.png`), hGrid.W, hGrid.H, hGrid.rgb);

    // Top-down Fresh + Golden Coat (if present) + Stage 4 Top + Fresh Head Closeup!
    const topPanels = [
      renderPanel(extractTriangles(mMeaty, new Set()), texM, PW, PH, [0.1*sc, 4.4*sc, -0.2*sc], [0.05*sc, 0.25*sc, -0.15*sc]),
      mGold
        ? renderPanel(extractTriangles(mGold, new Set()), decodeDataUriPng(mGold.texture), PW, PH, camHero, tgtHero)
        : renderPanel(extractTriangles(mMeaty, hideAll), texM, PW, PH, [0.1*sc, 4.4*sc, -0.2*sc], [0.05*sc, 0.25*sc, -0.15*sc]),
      renderPanel(extractTriangles(mBones, new Set()), texB, PW, PH, [0.1*sc, 4.4*sc, -0.2*sc], [0.05*sc, 0.25*sc, -0.15*sc]),
      renderPanel(extractTriangles(mMeaty, new Set()), texM, PW, PH, isImpala ? [-1.55*sc, 1.15*sc, -2.4*sc] : isWarthog ? [1.55*sc, 1.15*sc, -2.55*sc] : [1.55*sc, 1.25*sc, -3.15*sc], isImpala ? [0.15*sc, 0.32*sc, -0.85*sc] : isWarthog ? [0, 0.30*sc, -0.88*sc] : [0, 0.42*sc, -1.35*sc]),
    ];
    const tGrid = stitchGrid(topPanels, PW, PH, 2, 2);
    writePng(path.join(outDir, `${variant}_peel_top_and_head.png`), tGrid.W, tGrid.H, tGrid.rgb);
  }
  // Render all 4 mouth morsels!
  if (bundle.morsels && bundle.morsels.length) {
    const mPanels = bundle.morsels.map(m => {
      const tex = decodeDataUriPng(m.texture);
      const tris = extractTriangles({ bones: m.bones, scale: 1.0 });
      return renderPanel(tris, tex, 360, 280, [0.85, 0.65, -0.95], [0, 0.0, 0]);
    });
    const mGrid = stitchGrid(mPanels, 360, 280, 2, 2);
    writePng(path.join(outDir, 'morsels_4x.png'), mGrid.W, mGrid.H, mGrid.rgb);
  }
} else {
  for (const variant of ['adult', 'calf']) {
    const sc = variant === 'calf' ? 0.50 : 1.0;
    const heroPanels = [];
    const topPanels = [];
    for (let s = 1; s <= 4; s++) {
      const m = bundle.models.find(x => x.variant === variant && x.stage === s);
      const tex = decodeDataUriPng(m.texture);
      const tris = extractTriangles(m);
      heroPanels.push(renderPanel(tris, tex, PW, PH, [2.9*sc, 2.3*sc, -2.5*sc], [0, 0.52*sc, 0.1*sc]));
      topPanels.push(renderPanel(tris, tex, PW, PH, [0.1*sc, 4.7*sc, -0.3*sc], [0, 0.35*sc, 0.1*sc]));
    }
    const hGrid = stitchGrid(heroPanels, PW, PH, 2, 2);
    writePng(path.join(outDir, `${variant}_4stages_hero.png`), hGrid.W, hGrid.H, hGrid.rgb);
    const tGrid = stitchGrid(topPanels, PW, PH, 2, 2);
    writePng(path.join(outDir, `${variant}_4stages_top.png`), tGrid.W, tGrid.H, tGrid.rgb);
    const m4 = bundle.models.find(x => x.variant === variant && x.stage === 4);
    const sClose = renderPanel(extractTriangles(m4), decodeDataUriPng(m4.texture), 540, 400, [1.5*sc, 1.35*sc, -3.1*sc], [0, 0.45*sc, -1.35*sc]);
    writePng(path.join(outDir, `${variant}_stage4_skull.png`), 540, 400, sClose);
  }
}
console.log('Rendered inspection sheets to', outDir);
