// Where the red thornveld could lie (docs/plans/red-thornveld.md): reads the climate dumps the game test
// stressDrylandsClimateDump writes (see tune.js) and tries rules that cut a third dryland out of the dry savanna.
//
//   node tools/drylands/thornveld.js <folder of dumps>                      every rule tried, one line each
//   node tools/drylands/thornveld.js <folder of dumps> picture <rule name>  that rule's map, a PNG a seed in the folder
//
// A line: the share of the drylands (dry savanna with the deadwood flats), the typical stretch across and the biggest
// on four maps, how many are over 300 blocks across on one map, the share of it 40 blocks and more inside, what its
// border touches, what is left of the gold plain (its share of the drylands, its typical stretch), and the middle walk
// from a spot of gold plain to the nearest of it.
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const GOLD = 7, FLATS = 8, RED = 9;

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

const RULES = {'none (today)': () => false};
for (const t of [0.42, 0.38, 0.35, 0.32]) RULES['hotter than ' + t] = m => m.t > t;
for (const t of [0.20, 0.24, 0.28]) RULES['cooler than ' + t] = m => m.t < t;
for (const c of [0.10, 0.20, 0.30]) RULES['inland past ' + c] = m => m.c > c;
RULES['next to the woodland (humidity over -0.10)'] = m => m.h > -0.10;
RULES['one side of the old rivers (weirdness over 0)'] = m => m.w > 0;
for (const t of [0.30, 0.34]) RULES['hotter than ' + t + ', humidity over -0.24'] = m => m.t > t && m.h > -0.24;
for (const t of [0.26, 0.30]) RULES['cooler than ' + t + ', humidity over -0.24'] = m => m.t < t && m.h > -0.24;
for (const c of [0.25, 0.30, 0.35, 0.40]) RULES['inland past ' + c + ', humidity over -0.24'] = m => m.c > c && m.h > -0.24;
RULES['inland past 0.15 and hotter than 0.2, humidity over -0.24'] = m => m.c > 0.15 && m.t > 0.2 && m.h > -0.24;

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
    return code === GOLD ? 'gold plain' : code === FLATS ? 'flats' : code === 6 ? 'open woodland' : code >= 1 && code <= 5 ? 'other savanna' : code === 16 ? 'sea' : 'outside';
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
if (mode === 'picture') {
    const COLOUR = {7: [217, 178, 90], 8: [226, 214, 190], 9: [168, 74, 44], 6: [150, 170, 80], 4: [92, 150, 80], 5: [60, 110, 190], 16: [40, 60, 110], 17: [60, 110, 190]};
    for (const m of maps) {
        const codes = cut(m, RULES[pick]), rgb = Buffer.alloc(codes.length * 3);
        for (let k = 0; k < codes.length; k++) {
            const c = COLOUR[codes[k]] || (codes[k] <= 3 ? [104, 138, 62] : [120, 120, 120]);
            const at = ((k % m.side) * m.side + ((k / m.side) | 0)) * 3; // (x across, z down)
            rgb[at] = c[0]; rgb[at + 1] = c[1]; rgb[at + 2] = c[2];
        }
        png(path.join(folder, 'thornveld_seed_' + m.seed + '.png'), m.side, rgb);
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
