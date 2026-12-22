#!/usr/bin/env node
/**
 * Byte-exact gzip+base64 payload injector & verifier for carcass sidebar HTML viewers.
 * Usage: node tools/carcass_studio_inject.js <payload.txt> <viewer.html>
 */
'use strict';

const fs = require('fs');
const zlib = require('zlib');
const vm = require('vm');

const payloadPath = process.argv[2];
const htmlPath = process.argv[3];
const b64 = fs.readFileSync(payloadPath, 'utf8').trim();
const html = fs.readFileSync(htmlPath, 'utf8');
const re = /const PAYLOAD_GZ_B64 = "[^"]*";/;
if (!re.test(html)) throw new Error('PAYLOAD_GZ_B64 placeholder not found in ' + htmlPath);
const updated = html.replace(re, 'const PAYLOAD_GZ_B64 = "' + b64 + '";');
fs.writeFileSync(htmlPath, updated);

// Verify: JS syntax + lossless gunzip + JSON parse + bone parent integrity!
const s0 = updated.indexOf('<script>') + 8;
const s1 = updated.lastIndexOf('</script>');
const code = updated.slice(s0, s1);
new vm.Script(code);
const checkB64 = code.match(/const PAYLOAD_GZ_B64 = "([^"]+)";/)[1];
const data = JSON.parse(zlib.gunzipSync(Buffer.from(checkB64, 'base64')).toString('utf8'));
for (const m of data.models) {
  const byN = {}; m.b.forEach(b => byN[b.n] = b);
  for (const b of m.b) {
    if (b.p && !byN[b.p]) throw new Error(`Missing parent ${b.p} for ${b.n} in ${m.name}`);
  }
}
console.log(`VERIFIED OK: ${htmlPath} (${(updated.length/1024).toFixed(1)} KB, ${data.models.length} models, ${data.morsels.length} morsels, ${data.predators.length} predators)`);
console.log('Model keys:', data.models.map(m => `${m.var}_${m.k}_${m.coat||'cinnamon'}`).join(', '));
