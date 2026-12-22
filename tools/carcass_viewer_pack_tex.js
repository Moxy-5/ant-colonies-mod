#!/usr/bin/env node
/**
 * Packs a peelable carcass preview bundle into a pixel-perfect UV + masked-PNG gzip+base64 payload
 * for the self-contained WebGL1 sidebar studio HTML artifact (100% true in-game PNG colors, zero Q12 quantization).
 */
'use strict';

const fs = require('fs');
const zlib = require('zlib');

const CRC = (() => {
  const t = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
    t[n] = c >>> 0;
  }
  return t;
})();
const crc32 = b => { let c = 0xffffffff; for (let i = 0; i < b.length; i++) c = CRC[(c ^ b[i]) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const paeth = (a, b, c) => { const p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c); return (pa <= pb && pa <= pc) ? a : (pb <= pc ? b : c); };

function decodeDataUriPng(uri) {
  const buf = Buffer.from(uri.split(',')[1], 'base64');
  let pos = 8, w = 0, h = 0, ct = 2;
  const idat = [];
  while (pos < buf.length) {
    const l = buf.readUInt32BE(pos), t = buf.toString('ascii', pos + 4, pos + 8), d = buf.subarray(pos + 8, pos + 8 + l);
    pos += 12 + l;
    if (t === 'IHDR') { w = d.readUInt32BE(0); h = d.readUInt32BE(4); ct = d[9]; }
    else if (t === 'IDAT') idat.push(d);
  }
  const bpp = ct === 6 ? 4 : 3, raw = zlib.inflateSync(Buffer.concat(idat)), s = w * bpp, out = new Uint8Array(h * s);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (s + 1)], ri = y * (s + 1) + 1, ro = y * s;
    for (let i = 0; i < s; i++) {
      const x = raw[ri + i], a = i >= bpp ? out[ro + i - bpp] : 0, b = y > 0 ? out[ro - s + i] : 0;
      const c = (y > 0 && i >= bpp) ? out[ro - s + i - bpp] : 0;
      out[ro + i] = (f === 1 ? x + a : f === 2 ? x + b : f === 3 ? x + ((a + b) >> 1) : f === 4 ? x + paeth(a, b, c) : x) & 0xff;
    }
  }
  const rgb = new Uint8Array(w * h * 3);
  for (let i = 0, j = 0; i < w * h; i++) { rgb[j++] = out[i * bpp]; rgb[j++] = out[i * bpp + 1]; rgb[j++] = out[i * bpp + 2]; }
  return { w, h, rgb };
}

function encodePngBase64(w, h, rgb) {
  const sig = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]);
  const ch = (t, d) => {
    const l = Buffer.alloc(4); l.writeUInt32BE(d.length, 0);
    const tb = Buffer.from(t, 'ascii');
    const cb = Buffer.alloc(4); cb.writeUInt32BE(crc32(Buffer.concat([tb, d])), 0);
    return Buffer.concat([l, tb, d, cb]);
  };
  const ih = Buffer.alloc(13); ih.writeUInt32BE(w, 0); ih.writeUInt32BE(h, 4); ih[8] = 8; ih[9] = 2;
  const s = w * 3, raw = Buffer.alloc(h * (s + 1));
  for (let y = 0; y < h; y++) { raw[y * (s + 1)] = 0; raw.set(rgb.subarray(y * s, (y + 1) * s), y * (s + 1) + 1); }
  return 'data:image/png;base64,' + Buffer.concat([sig, ch('IHDR', ih), ch('IDAT', zlib.deflateSync(raw, { level: 9 })), ch('IEND', Buffer.alloc(0))]).toString('base64');
}

function maskUnusedPng(uri, bones) {
  const t = decodeDataUriPng(uri);
  const used = new Uint8Array(t.w * t.h);
  for (const b of bones) {
    for (const c of (b.cubes || [])) {
      for (const uv of Object.values(c.uv || {})) {
        const [u0, v0] = uv.uv, [uw, vh] = uv.uv_size;
        const x0 = Math.max(0, Math.floor(Math.min(u0, u0 + uw)) - 1);
        const x1 = Math.min(t.w, Math.ceil(Math.max(u0, u0 + uw)) + 1);
        const y0 = Math.max(0, Math.floor(Math.min(v0, v0 + vh)) - 1);
        const y1 = Math.min(t.h, Math.ceil(Math.max(v0, v0 + vh)) + 1);
        for (let y = y0; y < y1; y++) for (let x = x0; x < x1; x++) used[y * t.w + x] = 1;
      }
    }
  }
  const clean = new Uint8Array(t.w * t.h * 3);
  for (let i = 0; i < t.w * t.h; i++) {
    if (used[i]) { clean[i * 3] = t.rgb[i * 3]; clean[i * 3 + 1] = t.rgb[i * 3 + 1]; clean[i * 3 + 2] = t.rgb[i * 3 + 2]; }
  }
  return encodePngBase64(t.w, t.h, clean);
}

const FACES = ['east', 'west', 'up', 'down', 'south', 'north'];
const q10 = v => Math.round(v * 10);

function packBonesUV(bones) {
  return bones.map(b => {
    const out = { n: b.name, v: b.pivot.map(q10), c: [] };
    if (b.parent) out.p = b.parent;
    if (b.rotation && b.rotation.some(x => Math.abs(x) > 1e-4)) out.r = b.rotation.map(q10);
    for (const c of (b.cubes || [])) {
      const uvs = [];
      for (const fn of FACES) {
        const f = c.uv && c.uv[fn];
        if (f) uvs.push(q10(f.uv[0]), q10(f.uv[1]), q10(f.uv_size[0]), q10(f.uv_size[1]));
        else uvs.push(0, 0, 10, 10);
      }
      const arr = [q10(c.origin[0]), q10(c.origin[1]), q10(c.origin[2]), q10(c.size[0]), q10(c.size[1]), q10(c.size[2]), uvs];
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
  textured: true,
  models: bundle.models.map(m => ({
    name: m.name, var: m.variant, coat: m.coat || 'default', k: m.kind, sc: m.scale,
    w: m.w, h: m.h, cubes: m.cubes, minY: m.minY, clashes: m.clashes,
    tex: maskUnusedPng(m.texture, m.bones),
    pieces: (m.pieces || []).map(p => ({
      id: p.id, label: p.label, layer: p.layer, requires: p.requires, morsel: p.morsel, bit: p.bit,
      bones: p.bones || [p.id],
    })),
    b: packBonesUV(m.bones),
  })),
  morsels: (bundle.morsels || []).map(m => ({
    id: m.id, name: m.name, label: m.label, w: m.w, h: m.h, cubes: m.cubes,
    tex: maskUnusedPng(m.texture, m.bones),
    b: packBonesUV(m.bones),
  })),
  predators: (bundle.predators || []).map(p => ({
    name: p.name, sc: p.scale, w: p.w, h: p.h, bs: p.biteSocket.map(q10),
    tex: maskUnusedPng(p.texture, p.bones),
    b: packBonesUV(p.bones),
  })),
};

const rawStr = JSON.stringify(compact);
const gz = zlib.gzipSync(Buffer.from(rawStr), { level: 6 });
const b64 = gz.toString('base64');
fs.writeFileSync(outPath, b64);
console.log(`Packed textured ${inPath} -> raw ${(rawStr.length/1024).toFixed(1)} KB, gzip+b64 ${(b64.length/1024).toFixed(1)} KB`);
