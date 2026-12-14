#!/usr/bin/env node
/*
The red thornveld's two thorn bushes, the black thorn and the sickle bush, out of Neon's approved page into the game's files
(docs/plans/red-thornveld.md, step 3, 2026-12-14).

    node tools/thorn_bushes.js game     writes the models, pictures, block states and shapes
    node tools/thorn_bushes.js check    says whether the files still are what the page makes (nothing written)

The page (references/red_thornveld/neon_plants.html, palette "Option A") is the approved look: its own code is run here as
it stands (emitBlackThorn's three outlines, emitSickleBush, the painters of buildAtlas) and every stem, thorn, spray, lantern
and pod it makes is written down corner for corner into .obj models, which NeoForge's own loader reads ("neoforge:obj").
Minecraft's boxes cannot hold them (they lean one way, by 22.5 or 45 degrees); Neon's own files of the two bushes were another,
simpler bush. To change a bush's look, change the page first, then run this, then node tools/bush_roosts.js --write
black_thorn. Made here, not on the page: the young, the sprout and the burned looks (the page has none), the
charred bark, the seeds' pictures, and what the game needs to know of a bush's shape (data/antcolonies/<bush>/*.json, read by
LilyShape: outlines, the blocks its guards hold, climbing lines, flower perches; pixels round the root block's foot).

A bush's model is one .obj in two groups: "wood" (stems, thorns, lanterns, pods: shaded by the way each side faces, as any
block) and "sprays" (the leaf and flower cards: not shaded, as Minecraft's own plants, or half of them would be dark).
*/
'use strict';
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const ROOT = path.resolve(__dirname, '..');
const ASSETS = path.join(ROOT, 'savanna/src/main/resources/assets/antcolonies');
const DATA = path.join(ROOT, 'savanna/src/main/resources/data/antcolonies');
const page = fs.readFileSync(path.join(ROOT, 'references/red_thornveld/neon_plants.html'), 'utf8').replace(/\r\n/g, '\n');

// ---------------------------------------------------------------- the page's own code
const between = (from, to) => {
  const a = page.indexOf(from), b = page.indexOf(to, a);
  if (a < 0 || b < 0) throw new Error(`not on the page: ${from} ... ${to}`);
  return page.slice(a, b);
};
const { TILE, tiles, hash2, mulRgb, hexRgb, PAL, MeshBuilder } = new Function(
  between("'use strict';", "const canvas = document.getElementById('glCanvas')")
  + between('class MeshBuilder {', '\n}\n') + '\n}\n'
  + "buildAtlas('A');\nreturn { TILE, tiles: tileCanvases, hash2, mulRgb, hexRgb, PAL: PALETTES.A, MeshBuilder };")();

const SPRAYS = new Set([TILE.BT_SPRAY_LEAF, TILE.BT_SPRAY_BLOOM, TILE.BT_DEAD_TWIG, TILE.SB_SPRAY]);
const PICTURE = {
  [TILE.BT_BARK]: 'bark', [TILE.IVORY_THORN]: 'thorn', [TILE.BT_SPRAY_LEAF]: 'spray', [TILE.BT_SPRAY_BLOOM]: 'spray_flowering',
  [TILE.BT_DEAD_TWIG]: 'dead_twig', [TILE.SB_BARK]: 'bark', [TILE.SB_SPRAY]: 'spray', [TILE.SB_LANTERN]: 'lantern', [TILE.SB_POD]: 'pod',
};
const EDGE = 0.003;         // a picture's edge kept this far inside (of its width), so its neighbour in the atlas never shows

/** The page's builder, keeping each side as it is made instead of triangles for the screen. */
class Keeper extends MeshBuilder {
  constructor() { super(); this.faces = []; }
  quad(p0, p1, p2, p3, n, tile, u0 = 0, v0 = 0, u1 = 1, v1 = 1) {
    const in01 = t => EDGE + t * (1 - 2 * EDGE);
    let c = [[p0, u0, v0], [p1, u1, v0], [p2, u1, v1], [p3, u0, v1]].map(([p, u, v]) => ({ p: [...p], uv: [in01(u), in01(v)] }));
    // counterclockwise seen from the side it faces: Minecraft draws a face from its front only (the page draws both sides)
    const a = sub(c[1].p, c[0].p), b = sub(c[3].p, c[0].p);
    if (dot(cross(a, b), n) < 0) c = [c[0], c[3], c[2], c[1]];
    this.faces.push({ tile, c });
  }
  // a card's front as the page has it and its back: which of the two leans up or down is the page's own slip (its light only)
  sprayCard(p, yaw, tilt, w, h, tile) {
    const at = this.faces.length;
    super.sprayCard(p, yaw, tilt, w, h, tile);
    const [f, b] = this.faces.splice(at, 2);
    this.faces.push(f, { tile, c: [f.c[0], f.c[3], f.c[2], f.c[1]].map(x => ({ p: [...x.p], uv: [...x.uv] })) });
    if (!b) throw new Error('a card with one side');
  }
}
function sub(a, b) { return [a[0] - b[0], a[1] - b[1], a[2] - b[2]]; }
function dot(a, b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
function cross(a, b) { return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]; }
const r3 = v => Math.round(v * 1000) / 1000;

// ---------------------------------------------------------------- the two bushes
const CHARRED = 'charred';
const TURNS = { black_thorn: [0.2, 0.8, 1.4], sickle_bush: [0.3, 1.6, 2.2] };      // each as the page stands them
const BUSHES = {
  black_thorn: {
    name: 'Black Thorn', bark: TILE.BT_BARK, spray: TILE.BT_SPRAY_LEAF, stages: ['leafy', 'flowering', 'burned'], open: ['flowering'],
    emit: (m, form, stage) => m.emitBlackThorn(0, 0, 0, form, stage === 'flowering' ? 'bloom' : 'leafy', TURNS.black_thorn[form]),
  },
  sickle_bush: {
    name: 'Sickle Bush', bark: TILE.SB_BARK, spray: TILE.SB_SPRAY, stages: ['leafy', 'flowering', 'pods', 'burned'], open: ['flowering'],
    emit: (m, form, stage) => m.emitSickleBush(0, 0, 0, { leafy: 'leafy', flowering: 'bloom', pods: 'dry' }[stage], TURNS.sickle_bush[form]),
  },
};
const FORMS = 3;

/** Only a bush's wood as the page has it, told apart by what it is: its stems from thick to thin. */
function stemsOf(id, form) {
  const out = [], m = new Keeper();
  m.stem = (a, b, r, tile) => { if (tile === BUSHES[id].bark) out.push({ a, b, r }); };
  m.sprayCard = m.box = () => {};
  BUSHES[id].emit(m, form, 'leafy');
  return out;
}

/** A burned bush: its stems' lower lengths, charred, no spray left (my pick; its root crown sprouts again). */
function burned(id, form) {
  const m = new Keeper();
  stemsOf(id, form).forEach(({ a, b, r }, i) => {
    const thin = r < 0.04, keep = thin ? 0.22 + 0.3 * hash2(i, form, 71) : 1;
    m.stem(a, a.map((v, k) => v + (b[k] - v) * keep), r * (thin ? 0.8 : 1), CHARRED);
  });
  return m.faces;
}

/** A young bush, about a block high, and a sprout, of few stems and small sprays (my own, in the page's parts and paint). */
function small(id, size, form) {
  const m = new Keeper(), { bark, spray } = BUSHES[id], turn = TURNS[id][form], tall = id === 'sickle_bush' || form === 1;
  if (size === 'sprout') {
    m.stem([0, 0, 0], [0.03, 0.2, 0.02], 0.022, bark);
    m.sprayCluster([0.03, 0.1, 0.02], turn, 0.15, 0.36, 0.32, spray);
    return m.faces;
  }
  m.stem([0, 0, 0], [0, 0.16, 0], 0.05, bark);
  const arms = tall ? [[0, 0.2, 0.74], [2.2, 0.24, 0.62], [4.2, 0.2, 0.68]] : [[0, 0.3, 0.5], [2, 0.3, 0.56], [4.1, 0.28, 0.46]];
  arms.forEach(([a0, out, h], i) => {
    const a = a0 + turn, mid = [Math.cos(a) * out * 0.5, h * 0.5, Math.sin(a) * out * 0.5];
    const tip = [Math.cos(a + 0.2) * out, h, Math.sin(a + 0.2) * out];
    m.stem([0, 0.13, 0], mid, 0.032, bark);
    m.stem(mid, tip, 0.022, bark);
    if (id === 'black_thorn') m.stem(mid, [mid[0] + Math.cos(a + 1.2) * 0.08, mid[1] + 0.05, mid[2] + Math.sin(a + 1.2) * 0.08], 0.013, TILE.IVORY_THORN);
    m.sprayCluster([tip[0], tip[1] - 0.22, tip[2]], a, 0.2, 0.52, 0.46, spray);
    if (i === 0) m.sprayCluster([0, h * 0.35, 0], a + 0.8, 0.1, 0.5, 0.44, spray);
  });
  return m.faces;
}

function facesOf(id, form, stage) {
  if (stage === 'burned') return burned(id, form);
  const m = new Keeper();
  BUSHES[id].emit(m, form, stage);
  return m.faces;
}

// ---------------------------------------------------------------- the .obj and its pictures
/** The pictures' places named by what they are: the sprays that flower are their own, so leafy and flowering share a shape. */
function objText(id, faces, names) {
  const pts = new Map(), uvs = new Map(), out = [];
  const num = (map, vals) => { const k = vals.map(r3).join(' '); if (!map.has(k)) map.set(k, map.size + 1); return map.get(k); };
  for (const group of ['wood', 'sprays']) {
    const of = faces.map((f, i) => [f, i]).filter(([f]) => SPRAYS.has(f.tile) === (group === 'sprays'));
    if (!of.length) continue;
    out.push(`g ${group}`);
    let last = null;
    for (const [f, i] of of.sort((a, b) => names(a[0], a[1]) < names(b[0], b[1]) ? -1 : names(a[0], a[1]) > names(b[0], b[1]) ? 1 : a[1] - b[1])) {
      const n = names(f, i);
      if (n !== last) out.push(`usemtl ${last = n}`);
      out.push('f ' + f.c.map(({ p, uv }) => `${num(pts, [p[0] + 0.5, p[1], p[2] + 0.5])}/${num(uvs, uv)}`).join(' '));
    }
  }
  return `# written by tools/thorn_bushes.js from Neon's page (do not edit)\nmtllib ${id}.mtl\n`
    + [...pts.keys()].map(k => 'v ' + k).join('\n') + '\n' + [...uvs.keys()].map(k => 'vt ' + k).join('\n') + '\n' + out.join('\n') + '\n';
}

function rootModel(id, obj, textures, groups) {
  const child = (group, shade) => ({
    loader: 'neoforge:obj', render_type: 'minecraft:cutout', model: `antcolonies:models/block/${id}/${obj}.obj`,
    automatic_culling: false, shade_quads: shade, visibility: Object.fromEntries(groups.filter(g => g !== group).map(g => [g, false])), textures,
  });
  return {
    loader: 'neoforge:composite', render_type: 'minecraft:cutout', ambientocclusion: false, textures: { particle: textures.particle },
    children: Object.fromEntries(groups.map(g => [g, child(g, g === 'wood')])),
  };
}

function crc32(buf) {
  let c = 0xffffffff;
  for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; }
  return (c ^ 0xffffffff) >>> 0;
}
function png(rgba) {
  const raw = Buffer.alloc(16 * 65);
  for (let y = 0; y < 16; y++) Buffer.from(rgba).copy(raw, y * 65 + 1, y * 64, y * 64 + 64);
  const chunk = (tag, body) => {
    const b = Buffer.alloc(12 + body.length);
    b.writeUInt32BE(body.length, 0); b.write(tag, 4, 'latin1'); body.copy(b, 8); b.writeUInt32BE(crc32(b.subarray(4, 8 + body.length)), 8 + body.length);
    return b;
  };
  const head = Buffer.alloc(13);
  head.writeUInt32BE(16, 0); head.writeUInt32BE(16, 4); head[8] = 8; head[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}
function painted(fn) {
  const out = new Uint8Array(1024);
  for (let i = 0; i < 256; i++) out.set(fn(i % 16, i >> 4) || [0, 0, 0, 0], i * 4);
  return out;
}
const letters = (art, colours) => painted((x, y) => colours[art[y][x]]);

/** The seeds' pictures (my own): the black thorn's flat papery pods, the sickle bush's curled brown ones. */
const ICONS = {
  black_thorn_seeds: letters([
    '................', '..........dd....', '.........dhhd...', '........dhlhd...', '.......dhlhd....', '......dhshd.....', '.....dhlhd......', '....dhlhd..dd...',
    '....dhhd..dhhd..', '.....dd..dhlhd..', '........dhshd...', '.......dhlhd....', '......dhlhd.....', '......dhhd......', '.......dd.......', '................'],
  { d: [122, 92, 52, 255], h: [196, 164, 104, 255], l: [224, 198, 140, 255], s: [104, 74, 42, 255] }),
  sickle_bush_seeds: letters([
    '................', '.....dddd.......', '....dhhhhd......', '...dhd..dhd.....', '...dhd...dd.....', '...dhhd....dd...', '....dhhhd.dhhd..', '.....ddhhd.dhhd.',
    '...dd..dhhd.dhd.', '..dhhd..dhd.dhd.', '..dhd...dhddhhd.', '..dhhdddhhdhhd..', '...dhhhhhddhd...', '....ddddd.dd....', '................', '................'],
  { d: [62, 38, 26, 255], h: [128, 84, 56, 255] }),
};

// ---------------------------------------------------------------- a bush's shape for the game
/** Points spread over the drawn part of each face (pixels round the root's foot): a card's leaves, not its empty corners. */
function pointsOf(faces) {
  const out = [];
  for (const f of faces) {
    const px = f.tile === CHARRED ? null : tiles[f.tile], [a, b, , d] = f.c, seen = SPRAYS.has(f.tile) ? 16 : 5;
    for (let i = 0; i < seen; i++) for (let j = 0; j < seen; j++) {
      const s = (i + 0.5) / seen, t = (j + 0.5) / seen;
      const uv = [0, 1].map(k => a.uv[k] + (b.uv[k] - a.uv[k]) * s + (d.uv[k] - a.uv[k]) * t);
      if (px && px[((uv[1] * 16 | 0) * 16 + (uv[0] * 16 | 0)) * 4 + 3] < 128) continue;
      out.push([0, 1, 2].map(k => 16 * (a.p[k] + (b.p[k] - a.p[k]) * s + (d.p[k] - a.p[k]) * t)));
    }
  }
  return out;
}

/** A look's outline: a box round its foot and one round its crown, each round nearly all of it there (a stray tip may stick out). */
function outline(faces, bands) {
  const pts = pointsOf(faces), top = Math.min(32, Math.max(...pts.map(p => p[1])));
  const cuts = [0, ...bands.filter(b => b < top - 4), top], out = [];
  for (let i = 0; i + 1 < cuts.length; i++) {
    const at = pts.filter(p => p[1] >= cuts[i] - 0.5 && p[1] <= cuts[i + 1] + 0.5), box = [0, cuts[i], 0, 0, cuts[i + 1], 0];
    for (const k of [0, 2]) {
      const v = at.map(p => p[k]).sort((a, b) => a - b), n = v.length;
      box[k] = Math.max(-24, Math.min(-1.5, v[n * 0.03 | 0]));
      box[k + 3] = Math.min(24, Math.max(1.5, v[Math.min(n - 1, n * 0.97 | 0)]));
    }
    out.push(box.map(r3));
  }
  return out;
}

/** The blocks a grown bush's outlines reach into, its root's left out. */
function guards(outlines) {
  const cells = new Set();
  for (const b of Object.values(outlines).flat()) {
    const lo = [0, 1, 2].map(k => Math.floor((b[k] + 0.5 + (k === 1 ? 0 : 8)) / 16)), hi = [0, 1, 2].map(k => Math.floor((b[k + 3] - 0.5 + (k === 1 ? 0 : 8)) / 16));
    for (let x = lo[0]; x <= hi[0]; x++) for (let y = lo[1]; y <= hi[1]; y++) for (let z = lo[2]; z <= hi[2]; z++) if (x || y || z) cells.add([x, y, z].join());
  }
  return [...cells].map(c => c.split(',').map(Number)).sort((a, b) => a[1] - b[1] || a[0] - b[0] || a[2] - b[2]);
}

/**
 * The lines a cricket climbs (the black thorn's; the sickle bush is too open to hide one: tools/bush_roosts.js found its best
 * places up among its leaves 30 percent in plain view, and at its foot nothing but a stem, my pick 2026-12-14): from the ground outside, in under the crown to the foot, up an arm and out to its tip or its fork.
 */
function climbs(id, form) {
  if (id === 'sickle_bush') return [];
  const thin = stemsOf(id, form), lines = [];
  const arms = thin.filter((s, i) => i > 0 && thin.some(t => t.a === s.b));
  for (const arm of arms) for (const end of thin.filter(t => t.a === arm.b)) {
    const a = Math.atan2(arm.b[2], arm.b[0]), at = (r, y) => [Math.cos(a) * r, y, Math.sin(a) * r];
    lines.push([at(23, 0), at(2.2, 0), arm.a.map(v => v * 16).map((v, k) => v + at(1.2, 0)[k]), arm.b.map(v => v * 16),
      arm.b.map((v, k) => 16 * (v + (end.b[k] - v) * 0.9))].map(p => p.map(r3)));
  }
  return lines;
}

/** Where a visitor sits: on the upper part of a spray in flower, at the foot of a lantern. At most ten, the highest first. */
function perches(id, faces) {
  const out = [];
  for (const f of faces) {
    if (f.tile === TILE.BT_SPRAY_BLOOM) {                                 // (one for each of a card's two sides: once)
      const [a, b, c, d] = f.c.map(x => x.p), hi = k => Math.max(a[k], b[k], c[k], d[k]);
      const top = [a, b, c, d].filter(p => p[1] > hi(1) - 0.05), low = [a, b, c, d].filter(p => p[1] <= hi(1) - 0.05);
      const mid = ps => [0, 1, 2].map(k => ps.reduce((s, p) => s + p[k], 0) / ps.length), t = mid(top), l = mid(low);
      out.push(t.map((v, k) => 16 * (v + (l[k] - v) * 0.15)));
    } else if (f.tile === TILE.SB_LANTERN && f.c.every(x => x.p[1] === f.c[0].p[1])) {
      out.push([0, 1, 2].map(k => 16 * f.c.reduce((s, x) => s + x.p[k], 0) / 4));
    }
  }
  const kept = [];
  for (const p of out.sort((a, b) => b[1] - a[1])) if (kept.length < 10 && kept.every(q => Math.hypot(...sub(p, q)) > 5)) kept.push(p);
  return kept.map(p => p.map(r3));
}

// ---------------------------------------------------------------- every file
function files() {
  const out = new Map(), json = (file, v) => out.set(file, JSON.stringify(v, null, 2) + '\n');
  const FACING = [['north', 0], ['east', 90], ['south', 180], ['west', 270]];
  for (const [id, bush] of Object.entries(BUSHES)) {
    const models = path.join(ASSETS, 'models/block', id), pics = path.join(ASSETS, 'textures/block', id), tex = n => `antcolonies:block/${id}/${n}`;
    const used = new Set(), base = { particle: tex('bark') };
    const add = (name, obj, faces, swap = {}) => {
      const names = f => f.tile === CHARRED ? CHARRED : swap[f.tile] || PICTURE[f.tile];
      if (obj === name || !out.has(path.join(models, obj + '.obj'))) out.set(path.join(models, obj + '.obj'), objText(id, faces, names));
      return [...new Set(faces.map(names))];
    };
    const binds = {};
    for (let form = 0; form < FORMS; form++) {
      const outlines = {}, perch = {};
      for (const stage of bush.stages) {
        const name = `grown_${form}_${stage}`, faces = facesOf(id, form, stage);
        // the black thorn's leafy and flowering looks are one shape: where the flowering one shows "flowers", the leafy one leaves
        const shared = id === 'black_thorn' && stage !== 'burned', obj = shared ? `grown_${form}` : name;
        const flowering = shared ? facesOf(id, form, 'flowering') : faces;
        if (shared && flowering.length !== faces.length) throw new Error(`${name}: not one shape`);
        const all = add(name, obj, flowering, shared ? { [TILE.BT_SPRAY_BLOOM]: 'flowers' } : {});
        all.forEach(n => used.add(n));
        const textures = { ...base };
        for (const n of all) textures[n] = tex(n === 'flowers' ? (stage === 'flowering' ? 'spray_flowering' : 'spray') : n);
        json(path.join(models, name + '.json'), rootModel(id, obj, textures, flowering.some(f => SPRAYS.has(f.tile)) ? ['wood', 'sprays'] : ['wood']));
        outlines[stage] = outline(faces, stage === 'burned' ? [] : [id === 'black_thorn' && form !== 1 ? 9 : 13]);
        perch[stage] = bush.open.includes(stage) ? perches(id, faces) : [];
        binds[name] = faces.length;
      }
      json(path.join(DATA, id, `grown_${form}.json`), { outlines, guards: guards(outlines), climbs: climbs(id, form), flower_perches: perch });
      for (const size of ['young', 'sprout']) {
        const name = `${size}_${form}`, faces = small(id, size, form), all = add(name, name, faces);
        json(path.join(models, name + '.json'), rootModel(id, name, { ...base, ...Object.fromEntries(all.map(n => [n, tex(n)])) }, ['wood', 'sprays']));
        json(path.join(DATA, id, name + '.json'), { outlines: { leafy: outline(faces, []).map(b => b.map((v, k) => k === 1 || k === 4 ? Math.min(v, 16) : Math.max(-8, Math.min(8, v)))) }, guards: [] });
      }
    }
    out.set(path.join(models, id + '.mtl'), '# written by tools/thorn_bushes.js: each picture is named in the model\n'
      + [...used].sort().map(n => `newmtl ${n}\nmap_Kd #${n}`).join('\n') + '\n');
    json(path.join(models, 'guard.json'), { textures: { particle: tex('bark') } });
    const states = {}, young = {}, sprout = {};
    for (const [facing, y] of FACING) for (let form = 0; form < FORMS; form++) {
      const v = name => ({ model: `antcolonies:block/${id}/${name}`, ...(y ? { y } : {}) });
      for (const stage of bush.stages) states[`facing=${facing},shape=${form},stage=${stage}`] = v(`grown_${form}_${stage}`);
      young[`facing=${facing},shape=${form}`] = v(`young_${form}`);
      sprout[`facing=${facing},shape=${form}`] = v(`sprout_${form}`);
    }
    json(path.join(ASSETS, 'blockstates', `${id}.json`), { variants: states });
    json(path.join(ASSETS, 'blockstates', `${id}_young.json`), { variants: young });
    json(path.join(ASSETS, 'blockstates', `${id}_sprout.json`), { variants: sprout });
    json(path.join(ASSETS, 'blockstates', `${id}_guard.json`), { variants: { '': { model: `antcolonies:block/${id}/guard` } } });
    for (const [tile, name] of Object.entries(PICTURE)) {
      if ((+tile >= TILE.SB_BARK) === (id === 'sickle_bush')) out.set(path.join(pics, name + '.png'), png(tiles[tile]));
    }
    const bark = hexRgb('#2B2523'), ash = hexRgb('#57504C');
    out.set(path.join(pics, CHARRED + '.png'), png(painted((x, y) => [...mulRgb(hash2(x, y, 83) > 0.86 ? ash : bark, 0.84 + hash2(x, y, 89) * 0.3), 255])));
    json(path.join(ASSETS, 'models/item', `${id}_seeds.json`), { parent: 'minecraft:item/generated', textures: { layer0: `antcolonies:item/${id}_seeds` } });
    out.set(path.join(ASSETS, 'textures/item', `${id}_seeds.png`), png(ICONS[`${id}_seeds`]));
    console.log(id + ': ' + Object.entries(binds).map(([n, c]) => `${n} ${c}`).join(', ') + ' faces');
  }
  return out;
}

if (require.main === module) {
  const what = process.argv[2], all = what === 'game' || what === 'check' ? files() : null;
  if (!all) { console.log('node tools/thorn_bushes.js game|check'); process.exit(1); }
  let off = 0;
  for (const [file, body] of all) {
    const b = Buffer.isBuffer(body) ? body : Buffer.from(body), old = fs.existsSync(file) ? fs.readFileSync(file) : null;
    const same = old && (Buffer.isBuffer(body) ? old.equals(b) : old.toString().replace(/\r\n/g, '\n') === body);
    if (same) continue;
    off++;
    if (what === 'check') { console.log('not as the page makes it: ' + path.relative(ROOT, file)); continue; }
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, b);
  }
  console.log(what === 'check' ? (off ? `${off} of ${all.size} files differ` : `all ${all.size} files are as the page makes them`) : `${off} of ${all.size} files written`);
  if (what === 'check' && off) process.exit(1);
}
module.exports = { Keeper, BUSHES, TILE };
