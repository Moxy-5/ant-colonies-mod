const fs = require('fs');
const path = require('path');
const vm = require('vm');

const repo = 'C:\\Ant Mod\\neon-studio\\savanna\\src\\main\\resources\\assets\\antcolonies';
const artDir = 'C:\\Users\\jfena\\.gemini\\antigravity\\brain\\ca9e5d97-9767-4ed3-b37b-93ff37a30fd9';
const htmlPath = path.join(artDir, 'savanna_complete_final_viewer.html');

const geo = JSON.parse(fs.readFileSync(path.join(repo, 'geo\\entity\\martial_eagle.geo.json'), 'utf8'));
const anim = JSON.parse(fs.readFileSync(path.join(repo, 'animations\\entity\\martial_eagle.animation.json'), 'utf8'));
const pngB64 = fs.readFileSync(path.join(repo, 'textures\\entity\\martial_eagle.png')).toString('base64');

const g0 = geo['minecraft:geometry'][0];
const clipName = Object.keys(anim.animations).find(k => k.includes('perch_idle')) || Object.keys(anim.animations)[0];
const clipObj = anim.animations[clipName];
const clip = { length: clipObj.animation_length || 2.0, bones: {} };
for (const [bn, chs] of Object.entries(clipObj.bones || {})) {
  clip.bones[bn] = {};
  for (const k of ['rotation', 'position', 'scale']) {
    if (!chs[k]) continue;
    if (Array.isArray(chs[k])) clip.bones[bn][k] = { '0.0': chs[k] };
    else {
      const m = {};
      for (const [t, val] of Object.entries(chs[k])) m[t] = Array.isArray(val) ? val : (val.vector || val.post || [0,0,0]);
      clip.bones[bn][k] = m;
    }
  }
}
const bundle = { tw: g0.description.texture_width, th: g0.description.texture_height, bones: g0.bones, clip, pngDataUri: 'data:image/png;base64,' + pngB64 };

let html = fs.readFileSync(htmlPath, 'utf8');
const marker = '/*__EAGLE_INJECT__*/null';
if (html.includes(marker)) {
  html = html.replace(marker, JSON.stringify(bundle));
  fs.writeFileSync(htmlPath, html, 'utf8');
  console.log(`Injected Martial Eagle bundle (${(Buffer.byteLength(html)/1024).toFixed(1)} KB total HTML).`);
} else {
  console.log('Bundle already injected.');
}

const scripts = [...html.matchAll(/<script>([\s\S]*?)<\/script>/g)].map(m => m[1]);
const mainJs = scripts[scripts.length - 1];
const checkJsPath = path.join(artDir, 'scratch', 'check_final.js');
fs.writeFileSync(checkJsPath, mainJs, 'utf8');

const cutIdx = mainJs.indexOf('// ==================== WEBGL RENDERER ====================');
const testSrc = mainJs.slice(0, cutIdx) + `
  globalThis.__TEST__ = { buildScene, buildAdultEagle };
})();
`;
const ctx = {
  window: { __EAGLE_BUNDLE__: bundle },
  console, Math, Float32Array, Map, Set, Array, Object, Number, String, parseFloat, isNaN, isFinite, globalThis: {}
};
vm.runInNewContext(testSrc, ctx);
const { buildScene, buildAdultEagle } = ctx.globalThis.__TEST__;

function checkBuf(name, mb) {
  for (let i = 0; i < mb.pos.length; i++) if (!Number.isFinite(mb.pos[i])) throw new Error(`NaN pos in ${name}`);
  for (let i = 0; i < mb.nrm.length; i++) if (!Number.isFinite(mb.nrm[i])) throw new Error(`NaN nrm in ${name}`);
  for (let i = 0; i < mb.uv.length; i++)  if (!Number.isFinite(mb.uv[i]))  throw new Error(`NaN uv in ${name}`);
  return mb.quadCount;
}

const cases = [
  { species: 'umbrella', form: 'grove', stage: 'grown' },
  { species: 'camel',    form: 'grove', stage: 'grown' },
  { species: 'both6',    form: 'grove', stage: 'grown' },
  { species: 'umbrella', form: 'A',     stage: 'ancient' },
  { species: 'camel',    form: 'C',     stage: 'shed' },
  { species: 'umbrella', form: 'B',     stage: 'fallen' }
];
for (const c of cases) {
  const sc = buildScene({ ...c, seed: 1, showFallen: true, showEyrie: true, showCanopy: true, showDetails: true, showRefs: true });
  const qw = checkBuf('wood', sc.wood), ql = checkBuf('leaves', sc.leaves), qe = checkBuf('extras', sc.extras), qg = checkBuf('ground', sc.ground);
  let qa = 0;
  if (sc.eagleAnchor) qa = checkBuf('eagle', buildAdultEagle(0.5, sc.eagleAnchor.pos, sc.eagleAnchor.yaw));
  console.log(`[${c.species} | ${c.form} | ${c.stage}]: wood=${qw}, leaves=${ql}, extras=${qe} (${sc.totalFallen} branches, ${sc.totalSticks} sticks), eagle=${qa} (0 NaNs)`);
}
console.log('ALL FINAL SHOWCASE CHECKS PASSED!');
