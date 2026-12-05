// The hanging thorns and camel thorn pods of Neon's V2 acacias as 16x16 textures, painted by the page's own code
// (its paintThorns and paintPods, run as they are; Neon's exporter has no file for these two crossed-plane looks).
// Writes savanna/src/main/resources/assets/antcolonies/textures/block/acacia_hanging_thorns.png and
// camel_thorn_hanging_pods.png (the acacias remake, step 4, 2026-12-01).
//
// Usage: node tools/acacia_reference/v2/hanging_paint.js [page]
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const zlib = require('zlib');

const root = path.join(__dirname, '..', '..', '..');
const page = process.argv[2] || path.join(root, 'references', 'workshop', 'acacias', 'acacia_9_stages_viewer.html');
const lines = fs.readFileSync(page, 'utf8').split(/\r?\n/);
const cut = (fromRe, toRe) => {
  const a = lines.findIndex(l => fromRe.test(l));
  const b = lines.findIndex((l, i) => i > a && toRe.test(l));
  if (a < 0 || b < 0) throw new Error(`the page has changed: ${fromRe} .. ${toRe}`);
  return lines.slice(a, b).join('\n');
};
const code = [
  cut(/^\s*function mulberry32\(/, /^\s*function hash3\(/),
  cut(/^\s*function paintThorns\(/, /^\s*function paintDryGrass\(/),
].join('\n');

function paint(fn, seed) {
  const px = new Uint8Array(16 * 16 * 4);
  const clamp = (v, lo, hi) => (v < lo ? lo : v > hi ? hi : v);
  const setPx = (tile, x, y, r, g, b, a = 255) => {
    if (x < 0 || x >= 16 || y < 0 || y >= 16) return;
    const i = (y * 16 + x) * 4;
    px[i] = clamp(Math.round(r), 0, 255); px[i + 1] = clamp(Math.round(g), 0, 255);
    px[i + 2] = clamp(Math.round(b), 0, 255); px[i + 3] = clamp(Math.round(a), 0, 255);
  };
  vm.runInNewContext(code + `\n${fn}(0, ${seed});`, { Math, setPx, clamp });
  return px;
}

const CRC = (() => { const t = new Uint32Array(256); for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; } return t; })();
const crc32 = (buf) => { let c = 0xffffffff; for (const b of buf) c = CRC[(c ^ b) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
function chunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type, 'ascii'), data]);
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td));
  return Buffer.concat([len, td, crc]);
}
function png(file, rgba) {
  const raw = Buffer.alloc(16 * (1 + 64));
  for (let y = 0; y < 16; y++) { raw[y * 65] = 0; Buffer.from(rgba.buffer, y * 64, 64).copy(raw, y * 65 + 1); }
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(16, 0); ihdr.writeUInt32BE(16, 4); ihdr[8] = 8; ihdr[9] = 6;
  fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
}

const out = path.join(root, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies', 'textures', 'block');
png(path.join(out, 'acacia_hanging_thorns.png'), paint('paintThorns', 503));   // the page: paintThorns(TILES.THORNS, 503)
png(path.join(out, 'camel_thorn_hanging_pods.png'), paint('paintPods', 504));  // the page: paintPods(TILES.CAM_PODS, 504)
console.log('wrote acacia_hanging_thorns.png and camel_thorn_hanging_pods.png');
