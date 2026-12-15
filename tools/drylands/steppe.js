// Where the rocky steppe could lie (docs/plans/rocky-steppe.md): reads the climate dumps the game test
// stressDrylandsClimateDump writes (see tune.js), cuts the red thornveld out first by its built rule (hotter than 0.30,
// humidity over -0.24, worldgen/Drylands), then tries rules that cut a fourth dryland out of the gold plain left.
// Made from thornveld.js; the same lines and pictures (the steppe purple, land outside the savannas dark grey).
//
//   node tools/drylands/steppe.js <folder of dumps>                      every rule tried, one line each
//   node tools/drylands/steppe.js <folder of dumps> range                the climate's range on the gold plain, a seed a line
//   node tools/drylands/steppe.js <folder of dumps> picture <rule name>  that rule's map, a PNG a seed in the folder
//
// Found 2026-12-15: the erosion on the gold plain is always 0.20 to 0.37 (the savannas are one erosion band), so
// "rugged ground" cannot choose a land; deep inland (continentalness over 0.40) gives 13% of the drylands.
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const GOLD = 7, FLATS = 8, RED = 10, THORN = 9;

function read(file) {
    const b = fs.readFileSync(file), side = b.readInt32BE(0), step = b.readInt32BE(4), count = b.readInt32BE(8), n = side * side;
    let o = 12 + count * 12;
    const parts = [];
    for (let p = 0; p < 5; p++, o += 4 * n) {
        const a = new Float32Array(n);
        for (let c = 0; c < n; c++) a[c] = b.readFloatBE(o + 4 * c);
        parts.push(a);
    }
    return {side, step, t: parts[0], h: parts[1], c: parts[2], e: parts[3], w: parts[4], codes: new Uint8Array(b.buffer, b.byteOffset + o, n)};
}

const RULES = {"none": () => false};
for (const c of [0.30, 0.40, 0.45, 0.50]) RULES['inland past ' + c] = m => m.c > c;
for (const c of [0.35, 0.40]) RULES['inland past ' + c + ', cooler than 0.25'] = m => m.c > c && m.t < 0.25;
RULES['inland past 0.4, humidity over -0.30'] = m => m.c > 0.4 && m.h > -0.30;


function patches(codes, side, step, kind) {
    const n = side * side, seen = new Uint8Array(n), q = new Int32Array(n), areas = [];
    for (let s = 0; s < n; s++) {
        if (codes[s] !== kind || seen[s]) continue;
        let head = 0, tail = 0;
        seen[s] = 1; q[tail++] = s;
        while (head < tail) {
            const at = q[head++], i = (at / side) | 0, j = at % side;
            for (const [a, b] of [[i + 1, j], [i - 1, j], [i, j + 1], [i, j - 1]]) {
                const k = a * side + b;
                if (a >= 0 && b >= 0 && a < side && b < side && !seen[k] && codes[k] === kind) { seen[k] = 1; q[tail++] = k; }
            }
        }
        areas.push(tail);
    }
    return areas.map(a => 2 * Math.sqrt(a * step * step / Math.PI)).sort((a, b) => b - a);
}
function typical(across) { // the patch half the ground lies in or above
    let total = 0, run = 0;
    for (const d of across) total += d * d;
    for (const d of across) { run += d * d; if (run >= total / 2) return Math.round(d); }
    return 0;
}
function name(code) {
    return code === GOLD ? 'gold plain' : code === FLATS ? 'flats' : code === THORN ? 'thornveld' : code === 6 ? 'open woodland' : code >= 1 && code <= 5 ? 'other savanna' : code === 16 ? 'sea' : 'outside';
}
function walk(codes, m) { // from every gold cell, the blocks to the nearest red one (the middle value)
    const n = codes.length, d = new Int32Array(n).fill(-1), q = new Int32Array(n), far = [];
    let head = 0, tail = 0;
    for (let k = 0; k < n; k++) if (codes[k] === RED) { d[k] = 0; q[tail++] = k; }
    while (head < tail) {
        const at = q[head++], i = (at / m.side) | 0, j = at % m.side;
        for (const [a, b] of [[i + 1, j], [i - 1, j], [i, j + 1], [i, j - 1]]) {
            const k = a * m.side + b;
            if (a >= 0 && b >= 0 && a < m.side && b < m.side && d[k] < 0) { d[k] = d[at] + 1; q[tail++] = k; }
        }
    }
    for (let k = 0; k < n; k++) if (codes[k] === GOLD && d[k] > 0) far.push(d[k] * m.step);
    return far;
}
function cut(m, rule) {
    const out = Uint8Array.from(m.codes);
    for (let k = 0; k < out.length; k++) {
        const mm={t: m.t[k], h: m.h[k], c: m.c[k], e: m.e[k], w: m.w[k]}; if (out[k] === GOLD && mm.t > 0.30 && mm.h > -0.24) { out[k] = THORN; continue; }
        if (out[k] === GOLD && rule({t: m.t[k], h: m.h[k], c: m.c[k], e: m.e[k], w: m.w[k]})) out[k] = RED;
    }
    return out;
}
function inside(codes, m, rule) { // the share of red cells with 40 blocks of red every way: red one cell (32) and a quarter off
    let red = 0, deep = 0;
    for (let i = 2; i < m.side - 2; i++) for (let j = 2; j < m.side - 2; j++) {
        const k = i * m.side + j;
        if (codes[k] !== RED) continue;
        red++;
        if ([[1, 0], [-1, 0], [0, 1], [0, -1], [1, 1], [1, -1], [-1, 1], [-1, -1]].every(([a, b]) => codes[k + a * m.side + b] === RED)) deep++;
    }
    return deep / red;
}
function png(file, side, rgb) {
    const raw = Buffer.alloc((side * 3 + 1) * side);
    for (let i = 0; i < side; i++) rgb.copy(raw, i * (side * 3 + 1) + 1, i * side * 3, (i + 1) * side * 3);
    const crc = b => { let c = ~0; for (const v of b) { c ^= v; for (let k = 0; k < 8; k++) c = c & 1 ? (c >>> 1) ^ 0xEDB88320 : c >>> 1; } return ~c >>> 0; };
    const chunk = (t, d) => { const l = Buffer.alloc(4), e = Buffer.alloc(4), body = Buffer.concat([Buffer.from(t), d]); l.writeUInt32BE(d.length); e.writeUInt32BE(crc(body)); return Buffer.concat([l, body, e]); };
    const head = Buffer.alloc(13); head.writeUInt32BE(side, 0); head.writeUInt32BE(side, 4); head[8] = 8; head[9] = 2;
    fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
}

const [folder, mode, pick] = process.argv.slice(2);
const maps = fs.readdirSync(folder).filter(f => /^drylands_seed_.*\.bin$/.test(f)).map(f => ({seed: f.slice(14, -4), ...read(path.join(folder, f))}));
if (mode === 'range') { for (const m of maps) { let lo=[9,9,9],hi=[-9,-9,-9]; for (let k=0;k<m.codes.length;k++) if (m.codes[k]===GOLD) { [m.e[k],m.c[k],m.t[k]].forEach((v,i)=>{lo[i]=Math.min(lo[i],v);hi[i]=Math.max(hi[i],v);}); } console.log(m.seed,'erosion',lo[0].toFixed(2),hi[0].toFixed(2),'cont',lo[1].toFixed(2),hi[1].toFixed(2),'temp',lo[2].toFixed(2),hi[2].toFixed(2)); } } else if (mode === 'picture') {
    const COLOUR = {7: [217, 178, 90], 8: [226, 214, 190], 9: [168, 74, 44], 10: [130, 80, 170], 6: [150, 170, 80], 4: [92, 150, 80], 5: [60, 110, 190], 16: [40, 60, 110], 17: [60, 110, 190]};
    for (const m of maps) {
        const codes = cut(m, RULES[pick]), rgb = Buffer.alloc(codes.length * 3);
        for (let k = 0; k < codes.length; k++) {
            const c = COLOUR[codes[k]] || (codes[k] <= 3 ? [104, 138, 62] : [55, 55, 55]);
            const at = ((k % m.side) * m.side + ((k / m.side) | 0)) * 3; // (x across, z down)
            rgb[at] = c[0]; rgb[at + 1] = c[1]; rgb[at + 2] = c[2];
        }
        png(path.join(folder, 'steppe_seed_' + m.seed + '.png'), m.side, rgb);
    }
} else {
    for (const [rule, f] of Object.entries(RULES)) {
        let red = 0, dry = 0, deep = 0, big = 0, gold = 0;
        const across = [], left = [], far = [], border = {}, shares = [];
        for (const m of maps) {
            const codes = cut(m, f);
            let r = 0, d = 0;
            for (let k = 0; k < codes.length; k++) {
                if (codes[k] >= GOLD && codes[k] <= RED) d++;
                if (codes[k] === GOLD) gold++;
                if (codes[k] !== RED) continue;
                r++;
                for (const o of [1, -1, m.side, -m.side]) if (codes[k + o] !== RED && codes[k + o] !== undefined) border[name(codes[k + o])] = (border[name(codes[k + o])] || 0) + 1;
            }
            red += r; dry += d; shares.push(Math.round(100 * r / d));
            deep += inside(codes, m, f) * r;
            for (const v of walk(codes, m)) far.push(v);
            const p = patches(codes, m.side, m.step, RED);
            across.push(...p); left.push(...patches(codes, m.side, m.step, GOLD)); big += p.filter(v => v > 300).length / maps.length;
        }
        across.sort((a, b) => b - a); left.sort((a, b) => b - a);
        far.sort((a, b) => a - b);
        const edges = Object.values(border).reduce((a, b) => a + b, 0);
        console.log(`${rule.padEnd(46)} ${(100 * red / dry).toFixed(1)}% of the drylands (${shares.join(' ')}); across ${typical(across)}, biggest ${Math.round(across[0] || 0)}, ${big.toFixed(0)} a map over 300; ${(100 * deep / red).toFixed(0)}% inside; border: `
            + Object.entries(border).sort((a, b) => b[1] - a[1]).map(([k, v]) => `${k} ${Math.round(100 * v / edges)}%`).join(', ') + `; gold left ${(100 * gold / dry).toFixed(0)}%, across ${typical(left)}; ${far[far.length >> 1]} blocks from gold to red`);
    }
}
