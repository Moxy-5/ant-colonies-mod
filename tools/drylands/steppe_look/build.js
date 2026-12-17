// The artifact "The rocky steppe's own look" (2026-12-17): after scenes.py,
//   BLOCK_SHOT_ASSETS=<assets folder> node tools/drylands/steppe_look/build.js <scenes' folder>
// writes references/rocky_steppe/steppe_look.html. The blocks are the game's own models and pictures; Minecraft's own stones are
// painted over as look-alikes (their colour and grain measured, no picture of Minecraft's put on the page).
const fs = require('fs'), path = require('path'), ROOT = path.resolve(__dirname, '../../..');
const { model, pictures, boxModel } = require(ROOT + '/tools/block_shot.js');
const from = process.argv[2], PX = 16;
const names = new Map(), list = [], pics = new Map(), layers = [];

function rnd(x, y, s) { let n = Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(s, 1442695041); n = Math.imul(n ^ n >>> 13, 1274126177); return ((n ^ n >>> 16) >>> 0) / 4294967295; }

function layer(pic) {
  if (pics.has(pic)) return pics.get(pic);
  const id = [...pictures].find(e => e[1] === pic)?.[0] || '', own = /^antcolonies|^colonyframework/.test(id), out = new Uint8Array(PX * PX * 4);
  const high = pic.h % pic.w ? pic.h : pic.w, sum = [0, 0, 0];
  let n = 0, clear = 0;
  for (let y = 0; y < PX; y++) for (let x = 0; x < PX; x++) {
    const k = (Math.floor((y + .5) * high / PX) * pic.w + Math.floor((x + .5) * pic.w / PX)) * 4, o = (y * PX + x) * 4;
    for (let c = 0; c < 4; c++) out[o + c] = pic.px[k + c];
    if (out[o + 3] > 127) { n++; for (let c = 0; c < 3; c++) sum[c] += out[o + c]; } else clear++;
  }
  const mean = sum.map(v => v / Math.max(1, n));
  if (!own) {
    if (clear) { pics.set(pic, -1); return -1; } // (a cut-out plant of Minecraft's: left out)
    let spread = 0;
    for (let i = 0; i < PX * PX; i++) spread += Math.abs((out[i * 4] + out[i * 4 + 1] + out[i * 4 + 2]) / 3 - (mean[0] + mean[1] + mean[2]) / 3) / PX / PX;
    const salt = id.length * 7 + id.charCodeAt(id.length - 1), wide = /dripstone|tuff|andesite/.test(id) ? 3 : 2, tint = /grass_block_top/.test(id) ? [.95, 1, .5] : [1, 1, 1];
    for (let y = 0; y < PX; y++) for (let x = 0; x < PX; x++) {
      const t = ((rnd(Math.floor((x + y % 2) / wide) % 8, y, salt) - .5) * 2.6 + (rnd(x, y, salt + 1) - .5) * 1.6) * spread;
      for (let c = 0; c < 3; c++) out[(y * PX + x) * 4 + c] = Math.max(0, Math.min(255, (mean[c] + t) * tint[c]));
    }
  } else for (let i = 0; i < PX * PX; i++) if (out[i * 4 + 3] < 128) { for (let c = 0; c < 3; c++) out[i * 4 + c] = mean[c]; out[i * 4 + 3] = 0; } else out[i * 4 + 3] = 255;
  pics.set(pic, layers.length);
  layers.push(out);
  return layers.length - 1;
}

function of(id) {
  if (!names.has(id)) {
    const m = model(id), quads = [], had = new Set();
    for (const q of m.quads) {
      const l = layer(q.pic);
      if (l < 0) continue;
      const key = l + '|' + q.pts.map(p => p.map(v => v.toFixed(2)).join()).sort().join(';');
      if (!q.cull && !m.full && had.has(key)) continue; // (a card's back: the page draws both sides)
      had.add(key);
      quads.push([q.pts.flat().map(v => +v.toFixed(3)), q.uvs.flat().map(v => +(v / 16).toFixed(4)), l, q.cull || 0, q.bright ? 1 : 0]);
    }
    names.set(id, list.length);
    list.push({ full: m.full ? 1 : 0, q: quads, red: /wine_grass/.test(id) ? 1 : 0, leaf: /leaves|_shade|_flush/.test(id) ? 1 : 0 });
  }
  return names.get(id);
}

const pack = a => Buffer.from(Int16Array.from(a).buffer).toString('base64');
const scenes = ['today', 'new'].map(n => {
  const s = JSON.parse(fs.readFileSync(path.join(from, n + '.json'))), [x0, z0] = s.origin, out = [];
  for (const [x, y, z, id, turn = 0] of [...s.blocks, ...s.boxes.map(boxModel)]) out.push(x - x0, y, z - z0, of(id), (turn / 90) & 3);
  return { blocks: pack(out), buried: pack(s.buried.flatMap(([x, y, z]) => [x - x0, y, z - z0])), water: pack(s.water.flatMap(([x, y, z]) => [x - x0, y, z - z0])) };
});
const silver = [0, 1].map(n => of('antcolonies:block/silver_bushman_grass_tall_' + n));
let t = fs.readFileSync(__dirname + '/page.template.html', 'utf8');
const data = { models: list, scenes, silver, layers: layers.length, px: Buffer.concat(layers.map(l => Buffer.from(l))).toString('base64') };
t = t.replace('/*DATA*/', () => JSON.stringify(data));
const file = ROOT + '/references/rocky_steppe/steppe_look.html';
fs.writeFileSync(file, t);
console.log(file, Math.round(t.length / 1024) + ' KB,', list.length, 'models,', layers.length, 'pictures');
