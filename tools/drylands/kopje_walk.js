// Writes references/rocky_steppe/kopje_walk.html, the page to walk among the kopjes at three spacings (the layouts of
// kopje_layout.js, the kopjes by the code of Neon's approved page): node tools/drylands/kopje_walk.js
const fs = require('fs'), path = require('path'), root = path.join(__dirname, '../..');
const page = fs.readFileSync(path.join(root, 'references/rocky_steppe/neon_kopjes_v2_studio.html'), 'utf8');
const neon = page.slice(page.indexOf('  const LUM_SOIL'), page.indexOf('  function addVanillaRubble'));
const layout = fs.readFileSync(path.join(__dirname, 'kopje_layout.js'), 'utf8');
const out = fs.readFileSync(path.join(__dirname, 'kopje_walk.template.html'), 'utf8').replace('/*LAYOUT*/', () => layout).replace('/*NEON*/', () => neon);
fs.writeFileSync(path.join(root, 'references/rocky_steppe/kopje_walk.html'), out);
console.log('references/rocky_steppe/kopje_walk.html', Math.round(out.length / 1024) + ' KB');
