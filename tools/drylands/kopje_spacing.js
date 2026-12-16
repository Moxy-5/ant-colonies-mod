// How far apart the rocky steppe's kopjes should stand (docs/plans/rocky-steppe.md, "The kopjes' spacing"): lays every
// layout of kopje_layout.js on the steppes of the real climate maps and stands a player all over them.
//
//   node tools/drylands/kopje_spacing.js <folder of dumps> [render distance in blocks, 256]
//
// A kopje is IN VIEW when at least half of its width shows over the kopjes in front of it, at least 3 degrees of it
// high, inside the render distance. Ahead = in the 102 degrees a wide screen shows at the normal field of view.
const fs = require('fs'), path = require('path'), vm = require('vm');
const {LAYOUTS, within, random, columns, view} = require('./kopje_layout.js');
const AHEAD = 51, DRAWN = +(process.argv[3] || 256), PLACES = 2500;

// Neon's real shapes: their page's own code, run as it is; each kept as its skyline from the side, worked out from blocks.
const page = fs.readFileSync(path.join(__dirname, '../../references/rocky_steppe/neon_kopjes_v2_studio.html'), 'utf8');
const code = page.slice(page.indexOf('  const LUM_SOIL'), page.indexOf('  // 5. Fast WebGL Mesh Builder'));
const neon = vm.runInNewContext('(() => {' + code + '\n return {specs: KOPJE_SPECS, make: generateKopjeBlocks}; })()', {Math, Uint8Array, console});
const SHAPES = {};
for (const key of Object.keys(neon.specs)) {
    SHAPES[key] = columns(neon.make(key, 42, {useDetailShapes: true, useGradient: true, pools: true}));
}

function read(file) {
    const b = fs.readFileSync(file), side = b.readInt32BE(0), step = b.readInt32BE(4), count = b.readInt32BE(8), n = side * side, at = 12 + count * 12, parts = [];
    for (let p = 0; p < 3; p++) { const a = new Float32Array(n); for (let c = 0; c < n; c++) a[c] = b.readFloatBE(at + 4 * (p * n + c)); parts.push(a); }
    return {side, step, t: parts[0], h: parts[1], c: parts[2], codes: new Uint8Array(b.buffer, b.byteOffset + at + 20 * n, n)};
}
function steppe(m) { // inside the steppe at a block: the built rules on the climate between the map's cells
    const mix = (a, i, j, u, v) => (a[i * m.side + j] * (1 - v) + a[i * m.side + j + 1] * v) * (1 - u) + (a[(i + 1) * m.side + j] * (1 - v) + a[(i + 1) * m.side + j + 1] * v) * u;
    return (x, z) => {
        const i = Math.floor(x / m.step), j = Math.floor(z / m.step);
        if (i < 0 || j < 0 || i >= m.side - 1 || j >= m.side - 1) return false;
        const u = x / m.step - i, v = z / m.step - j;
        if (m.codes[(i + (u > 0.5 ? 1 : 0)) * m.side + j + (v > 0.5 ? 1 : 0)] !== 7) return false;
        return mix(m.c, i, j, u, v) > 0.40 && !(mix(m.t, i, j, u, v) > 0.30 && mix(m.h, i, j, u, v) > -0.24);
    };
}
const ring = (inside, x, z, far) => { for (let k = 0; k < 8; k++) if (!inside(x + far * Math.cos(k * Math.PI / 4), z + far * Math.sin(k * Math.PI / 4))) return false; return true; };

const mid = (a, p = 0.5) => a.sort((x, y) => x - y)[Math.min(a.length - 1, Math.floor(p * a.length))];
const pc = v => (100 * v).toFixed(0).padStart(3) + '%';

{
    for (const [k, s] of Object.entries(SHAPES)) console.log(`${k}: ${s.tall} tall, ${s.reach.toFixed(0)} out`);
    const folder = process.argv[2], maps = fs.readdirSync(folder).filter(f => /^drylands_seed_.*\.bin$/.test(f)).map(f => read(path.join(folder, f)));
    for (const [name, layout] of Object.entries(LAYOUTS)) {
        const r = random(5, 6, 7), all = {n: 0, round1: 0, round2: 0, a1: 0, a2: 0, looks: 0, rock: 0}, edge = {n: 0, a1: 0, round1: 0, looks: 0}, near = [], gaps = [], per = [], walks = [];
        for (const [which, m] of maps.entries()) {
            const inside = steppe(m), size = m.side * m.step, squares = new Map(), side = 512;
            const local = (x, z) => { // (the kopjes round a place, kept by squares)
                const out = [];
                for (let i = Math.floor((x - DRAWN) / side); i <= (x + DRAWN) / side; i++) for (let j = Math.floor((z - DRAWN) / side); j <= (z + DRAWN) / side; j++) {
                    const key = i + ',' + j;
                    if (!squares.has(key)) squares.set(key, within(layout, 1000 + which, i * side, j * side, i * side + side - 1, j * side + side - 1, (a, b) => inside(a, b) && ring(inside, a, b, 28)));
                    out.push(...squares.get(key));
                }
                return out;
            };
            for (let got = 0, tries = 0; got < PLACES / maps.length && tries < 400000; tries++) {
                const x = r() * size, z = r() * size;
                if (!inside(x, z)) continue;
                const kopjes = local(x, z), closest = Math.min(999, ...kopjes.map(k => Math.hypot(k.x - x, k.z - z) - SHAPES[k.shape].reach));
                if (closest < 2) { all.rock++; continue; }
                got++;
                const deep = ring(inside, x, z, 100), seen = view(kopjes, SHAPES, x, z, DRAWN), into = deep ? all : edge;
                into.n++;
                if (!deep && seen.length) edge.round1++;
                if (deep) { near.push(closest); if (seen.length >= 1) all.round1++; if (new Set(seen.map(s => s.group)).size >= 2) all.round2++; }
                for (let look = 0; look < 360; look += 30) {
                    const ahead = seen.filter(s => Math.abs(((s.way - look + 540) % 360) - 180) < AHEAD).length;
                    into.looks++; if (ahead >= 1) into.a1++; if (ahead >= 2 && deep) all.a2++;
                }
                if (deep && got % 5 === 0) { // a straight walk: how long between one kopje passed within 25 blocks and the next
                    const way = r() * 2 * Math.PI; let since = 0, first = true;
                    for (let s = 0; s < 1500; s += 4) {
                        const px = x + s * Math.cos(way), pz = z + s * Math.sin(way);
                        if (!inside(px, pz)) break;
                        if (local(px, pz).some(k => Math.hypot(k.x - px, k.z - pz) - SHAPES[k.shape].reach < 25)) { if (since > 0 && !first) walks.push(since); since = 0; first = false; } else since += 4;
                    }
                }
            }
        }
        // what a typical steppe holds: 500 across
        const disc = within(layout, 77, -2500, -2500, 2500, 2500), area = 5000 * 5000, share = Math.PI * 250 * 250 / area;
        const mids = [...new Map([...disc].reverse().map(k => [k.group, k])).values()]; // (a group's first kopje is its middle)
        for (const g of mids) gaps.push(Math.min(...mids.filter(o => o !== g && Math.abs(o.x - g.x) < 400 && Math.abs(o.z - g.z) < 400).map(o => Math.hypot(o.x - g.x, o.z - g.z))));
        console.log(`${name.padEnd(22)} groups every ${16 * layout.spacing}, never under ${16 * (layout.separation + 1)}; next group ${mid(gaps).toFixed(0)} off (${mid(gaps, 0.1).toFixed(0)} to ${mid(gaps, 0.9).toFixed(0)}); a 500 steppe ${(disc.filter(k => k.hero).length * share).toFixed(0)} heroes ${(disc.filter(k => !k.hero).length * share).toFixed(0)} tors | `
            + `turning round: one ${pc(all.round1 / all.n)}, two places ${pc(all.round2 / all.n)} | ahead: one ${pc(all.a1 / all.looks)}, two ${pc(all.a2 / all.looks)} | at the land's edge, turning round ${pc(edge.round1 / edge.n)} | nearest rock ${mid(near).toFixed(0)} (up to ${mid(near, 0.95).toFixed(0)}) | open walk between kopjes ${mid(walks).toFixed(0)} (${mid(walks, 0.9).toFixed(0)})`);
    }
}
