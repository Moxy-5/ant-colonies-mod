const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const ROOT = 'C:\\Ant Mod\\neon-studio';
const ASSETS = path.join(ROOT, 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies');

let checks = 0;
function assert(cond, msg) {
  checks++;
  if (!cond) throw new Error('VALIDATION FAILED: ' + msg);
}

function checkPng(relPath, expW, expH) {
  const full = path.join(ASSETS, relPath);
  assert(fs.existsSync(full), `Missing PNG: ${relPath}`);
  const buf = fs.readFileSync(full);
  assert(buf.slice(0, 8).equals(Buffer.from([137,80,78,71,13,10,26,10])), `Bad PNG sig: ${relPath}`);
  const w = buf.readUInt32BE(16), h = buf.readUInt32BE(20);
  assert(w === expW && h === expH, `Wrong PNG size ${w}x${h} (expected ${expW}x${expH}): ${relPath}`);
}

// 1. Validate block models & their textures
const blockModels = [
  ...['base','middle','tip'].flatMap(p => [0,1,2,3].map(e => `fallen_branch_${p}_${e}`)),
  'eagle_stick_fork', 'eagle_stick_thorn', 'eagle_stick_green', 'eagle_stick_scatter',
  'eagle_eyrie_stage_0', 'eagle_eyrie_stage_1', 'eagle_eyrie_stage_2', 'eagle_eyrie_stage_3',
  'eagle_egg_1', 'eagle_egg_2', 'eagle_egg_pipping', 'eagle_egg_hatched'
];
const validAngles = new Set([-45, -22.5, 0, 22.5, 45]);
const validAxes = new Set(['x', 'y', 'z']);

for (const name of blockModels) {
  const p = path.join(ASSETS, 'models', 'block', `${name}.json`);
  assert(fs.existsSync(p), `Missing block model: ${name}`);
  const m = JSON.parse(fs.readFileSync(p, 'utf8'));
  assert(Array.isArray(m.elements) && m.elements.length > 0, `Empty elements in ${name}`);
  for (const [k, v] of Object.entries(m.textures || {})) {
    assert(v.startsWith('antcolonies:block/'), `Unexpected texture path ${v} in ${name}`);
    const tName = v.replace('antcolonies:block/', '') + '.png';
    checkPng(path.join('textures', 'block', tName), 16, 16);
  }
  for (let i = 0; i < m.elements.length; i++) {
    const el = m.elements[i];
    for (let a = 0; a < 3; a++) {
      assert(Number.isFinite(el.from[a]) && el.from[a] >= -16 && el.from[a] <= 32, `${name}[${i}].from[${a}]=${el.from[a]}`);
      assert(Number.isFinite(el.to[a]) && el.to[a] >= -16 && el.to[a] <= 32, `${name}[${i}].to[${a}]=${el.to[a]}`);
      assert(el.from[a] <= el.to[a], `${name}[${i}] inverted bounds on axis ${a}`);
    }
    if (el.rotation) {
      assert(validAxes.has(el.rotation.axis), `${name}[${i}] bad axis ${el.rotation.axis}`);
      assert(validAngles.has(el.rotation.angle), `${name}[${i}] illegal MC rotation angle ${el.rotation.angle}`);
    }
    for (const [fn, face] of Object.entries(el.faces)) {
      assert(face.texture.startsWith('#') && m.textures[face.texture.slice(1)], `${name}[${i}].${fn} unresolved tex ${face.texture}`);
      for (const u of face.uv) assert(Number.isFinite(u) && u >= 0 && u <= 16, `${name}[${i}].${fn} UV out of range: ${u}`);
    }
  }
}

// 2. Validate blockstates
for (const bsName of ['fallen_branch', 'eagle_stick', 'eagle_eyrie', 'eagle_egg']) {
  const bs = JSON.parse(fs.readFileSync(path.join(ASSETS, 'blockstates', `${bsName}.json`), 'utf8'));
  for (const [k, v] of Object.entries(bs.variants)) {
    const mp = v.model.replace('antcolonies:block/', '') + '.json';
    assert(fs.existsSync(path.join(ASSETS, 'models', 'block', mp)), `Blockstate ${bsName}[${k}] missing model ${mp}`);
  }
}

// 3. Validate acacia PNGs & blueprint snapshot
const acaciaPngs = [
  'umbrella_thorn_bark_live_0', 'umbrella_thorn_bark_live_2', 'umbrella_thorn_bark_ancient_grey', 'umbrella_thorn_twig_bark',
  'umbrella_thorn_leaves_top', 'umbrella_thorn_leaves_mid', 'umbrella_thorn_leaves_shade', 'umbrella_thorn_leaves_fringe', 'umbrella_thorn_wisp',
  'camel_thorn_bark_live_0', 'camel_thorn_bark_live_2', 'camel_thorn_bark_ancient_grey', 'camel_thorn_twig_bark',
  'camel_thorn_leaves_top', 'camel_thorn_leaves_mid', 'camel_thorn_leaves_shade', 'camel_thorn_wisp',
  'acacia_dead_silver', 'acacia_dead_peel', 'acacia_rotten_heart', 'acacia_frass', 'acacia_thorn', 'camel_thorn_pod_velvet'
];
for (const n of acaciaPngs) checkPng(path.join('textures', 'block', `${n}.png`), 16, 16);

const snap = JSON.parse(zlib.gunzipSync(fs.readFileSync(path.join(ROOT, 'savanna', 'src', 'test', 'resources', 'acacia_shapes_viewer.json.gz'))).toString('utf8'));
assert(Object.keys(snap.blueprints).length === 18, `Expected 18 blueprints, got ${Object.keys(snap.blueprints).length}`);
for (const [k, bp] of Object.entries(snap.blueprints)) {
  assert(bp.eyrie_goblet && bp.eyrie_goblet.style === 'main_trunk_goblet_cradle', `Missing goblet anchor on ${k}`);
  assert(bp.eyrie_goblet.anchor.every(Number.isFinite), `NaN anchor on ${k}`);
}

// 4. Validate both GeckoLib chicks
for (const chick of ['martial_eagle_hatchling', 'martial_eagle_brancher']) {
  checkPng(path.join('textures', 'entity', `${chick}.png`), 256, 256);
  const geo = JSON.parse(fs.readFileSync(path.join(ASSETS, 'geo', 'entity', `${chick}.geo.json`), 'utf8'));
  const g0 = geo['minecraft:geometry'][0];
  const boneNames = new Set(g0.bones.map(b => b.name));
  for (const b of g0.bones) {
    assert(b.parent !== null, `${chick} bone ${b.name} has forbidden "parent": null!`);
    if (b.parent !== undefined) assert(boneNames.has(b.parent), `${chick} bone ${b.name} unknown parent ${b.parent}`);
    for (const c of b.cubes || []) {
      assert(c.size.every(v => Number.isFinite(v) && v > 0), `${chick}.${b.name} non-positive cube size`);
      for (const f of Object.values(c.uv)) {
        assert(f.uv[0] >= 0 && f.uv[1] >= 0 && f.uv[0] + f.uv_size[0] <= 256 && f.uv[1] + f.uv_size[1] <= 256, `${chick}.${b.name} UV OOB`);
      }
    }
  }
  const anim = JSON.parse(fs.readFileSync(path.join(ASSETS, 'animations', 'entity', `${chick}.animation.json`), 'utf8'));
  for (const [cn, clip] of Object.entries(anim.animations)) {
    for (const [bn, chs] of Object.entries(clip.bones)) {
      assert(boneNames.has(bn), `${chick}.${cn} animates missing bone ${bn}`);
      for (const keys of Object.values(chs)) {
        for (const vec of Object.values(keys)) assert(vec.length === 3 && vec.every(Number.isFinite), `${chick}.${cn}.${bn} NaN keyframe`);
      }
    }
  }
  const bp = JSON.parse(fs.readFileSync(path.join(ASSETS, 'body_plans', `${chick}.json`), 'utf8'));
  assert(bp.model === chick, `Body plan model mismatch for ${chick}`);
}

console.log(`ALL ${checks} ASSET VALIDATION CHECKS PASSED WITH 0 ERRORS!`);
