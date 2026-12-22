#!/usr/bin/env node
/**
 * Packs a peelable carcass preview bundle into a compact Q12-color + voxel-kind gzip+base64 payload
 * for the self-contained WebGL1 sidebar studio HTML artifact (~25-35 KB).
 */
'use strict';

const fs = require('fs');
const zlib = require('zlib');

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

function sampleFace(tex, uv) {
  if (!uv) return { rgb: [120, 100, 90], kind: 0 };
  const [u0, v0] = uv.uv, [uw, vh] = uv.uv_size;
  const x0 = Math.max(0, Math.floor(Math.min(u0, u0 + uw)));
  const x1 = Math.min(tex.width, Math.ceil(Math.max(u0, u0 + uw)));
  const y0 = Math.max(0, Math.floor(Math.min(v0, v0 + vh)));
  const y1 = Math.min(tex.height, Math.ceil(Math.max(v0, v0 + vh)));
  let sr = 0, sg = 0, sb = 0, n = 0;
  for (let y = y0; y < Math.max(y0 + 1, y1); y++) {
    for (let x = x0; x < Math.max(x0 + 1, x1); x++) {
      const i = (Math.min(tex.height - 1, y) * tex.width + Math.min(tex.width - 1, x)) * 3;
      sr += tex.rgb[i]; sg += tex.rgb[i + 1]; sb += tex.rgb[i + 2]; n++;
    }
  }
  const r = n ? sr / n : 120, g = n ? sg / n : 100, b = n ? sb / n : 90;
  // Classify material kind for procedural pixel shader grain/marbling
  let kind = 0;
  if (r > 135 && r > g * 1.65 && r > b * 1.55) kind = 1;           // fresh marbled meat
  else if (r > 88 && r > g * 1.45 && r < 145) kind = 2;            // dried meat / cavity
  else if (r > 175 && g > 165 && b > 140 && Math.abs(r - b) < 48) kind = 3; // ivory bone / teeth
  else if (r < 42 && g < 40 && b < 40) kind = 5;                   // dark socket / nostril / hoof
  return { rgb: [r, g, b], kind };
}

function encodeQ12(rgb) {
  const r = Math.max(0, Math.min(15, Math.round(rgb[0] / 17)));
  const g = Math.max(0, Math.min(15, Math.round(rgb[1] / 17)));
  const b = Math.max(0, Math.min(15, Math.round(rgb[2] / 17)));
  return (r << 8) | (g << 4) | b;
}

const FACES = ['east', 'west', 'up', 'down', 'south', 'north'];
const q10 = v => Math.round(v * 10);

function packBones(bones, tex) {
  return bones.map(b => {
    const out = { n: b.name, v: b.pivot.map(q10), c: [] };
    if (b.parent) out.p = b.parent;
    if (b.rotation && b.rotation.some(x => Math.abs(x) > 1e-4)) out.r = b.rotation.map(q10);
    for (const c of (b.cubes || [])) {
      const fs = FACES.map(fn => sampleFace(tex, c.uv && c.uv[fn]));
      const qE = encodeQ12(fs[0].rgb), qW = encodeQ12(fs[1].rgb), qS = encodeQ12(fs[2].rgb);
      const colRaw = (qE === qW && qW === qS) ? qE : [qE, qW, qS];
      let kPack = 0;
      fs.forEach((f, i) => { kPack |= ((f.kind & 7) << (i * 3)); });
      const arr = [q10(c.origin[0]), q10(c.origin[1]), q10(c.origin[2]), q10(c.size[0]), q10(c.size[1]), q10(c.size[2]), colRaw, kPack];
      if (c.rotation && c.rotation.some(x => Math.abs(x) > 1e-4)) {
        const cp = c.pivot || [0, 0, 0];
        arr.push(q10(c.rotation[0]), q10(c.rotation[1]), q10(c.rotation[2]), q10(cp[0]), q10(cp[1]), q10(cp[2]));
      }
      out.c.push(arr);
    }
    return out;
  });
}

const inPath = process.argv[2];
const outPath = process.argv[3];
const bundle = JSON.parse(fs.readFileSync(inPath, 'utf8'));

const compact = {
  species: bundle.species,
  models: bundle.models.map(m => ({
    name: m.name, var: m.variant, coat: m.coat || 'default', k: m.kind, sc: m.scale, cubes: m.cubes, minY: m.minY, clashes: m.clashes,
    pieces: (m.pieces || []).map(p => ({
      id: p.id, label: p.label, layer: p.layer, requires: p.requires, morsel: p.morsel, bit: p.bit,
      bones: p.bones || [p.id],
    })),
    b: packBones(m.bones, decodeDataUriPng(m.texture)),
  })),
  morsels: (bundle.morsels || []).map(m => ({
    id: m.id, name: m.name, label: m.label, cubes: m.cubes,
    b: packBones(m.bones, decodeDataUriPng(m.texture)),
  })),
  predators: (bundle.predators || []).map(p => ({
    name: p.name, sc: p.scale, bs: p.biteSocket.map(q10),
    b: packBones(p.bones, decodeDataUriPng(p.texture)),
  })),
};

const rawStr = JSON.stringify(compact);
const gz = zlib.gzipSync(Buffer.from(rawStr), { level: 9 });
const b64 = gz.toString('base64');
fs.writeFileSync(outPath, b64);
console.log(`Packed ${inPath} -> raw ${(rawStr.length/1024).toFixed(1)} KB, gzip+b64 ${(b64.length/1024).toFixed(1)} KB`);
