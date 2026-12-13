// The drylands' map tuner (docs/plans/dry-savanna.md, step 1). Reads the climate dumps the game test
// stressDrylandsClimateDump writes (biome-maps/drylands_seed_<seed>.bin: the climate at every cell of the four biome
// maps and, for a row of table shapes, which biome each cell is) and tries rules for splitting a savanna into woodland,
// open woodland and dry savanna, in seconds, with no game.
//
//   node tools/drylands/tune.js <folder of dumps> shapes            every dumped shape: size, share of land
//   node tools/drylands/tune.js <folder> split <shape index> [k=v]  one shape, the split by the rule, widths, pictures
//
// The rule (the same numbers as worldgen/Drylands, which is the game's): past the floodplain a spot's distance from
// the river is read as its weirdness (0 on the river's line); the woodland reaches `reach` of weirdness past the
// floodplain, more where the land is wetter (humidity), then the open woodland `fade` more, then dry savanna.
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const OCEAN = 0, RIVER = 1, SAVANNA = 3;
const INLAND_EDGES = [-0.19, -0.11, 0.03, 0.12, 0.21, 0.30];
const FLOOD_HALF = [0.15, 0.24, 0.26, 0.22, 0.19, 0.165, 0.15];

function read(file) {
    const b = fs.readFileSync(file);
    let o = 0;
    const side = b.readInt32BE(o); o += 4;
    const step = b.readInt32BE(o); o += 4;
    const count = b.readInt32BE(o); o += 4;
    const shapes = [];
    for (let i = 0; i < count; i++) {
        shapes.push([b.readFloatBE(o), b.readFloatBE(o + 4), b.readFloatBE(o + 8)]);
        o += 12;
    }
    const n = side * side;
    const parts = [];
    for (let p = 0; p < 5; p++) {
        const a = new Float32Array(n);
        for (let c = 0; c < n; c++) {
            a[c] = b.readFloatBE(o); o += 4;
        }
        parts.push(a);
    }
    const codes = [];
    for (let i = 0; i < count; i++) {
        codes.push(new Uint8Array(b.buffer, b.byteOffset + o, n).map(v => v === 8 ? 7 : v)); // (8: the deadwood flats, the dry savanna's heart)
        o += n;
    }
    return {side, step, shapes, temperature: parts[0], humidity: parts[1], inland: parts[2], erosion: parts[3], weirdness: parts[4], codes};
}

/** The biome map's kind of a cell (as gametest/BiomeMaps.kind). */
function kindOf(code) {
    return code >= 16 ? code - 16 : code === 5 ? RIVER : SAVANNA;
}

/** As BiomeMaps.patches: the typical size of a patch of a kind, its share of land, the biggest. */
function patches(kinds, side, step, kind) {
    const n = side * side, seen = new Uint8Array(n), hops = new Uint8Array(n), areas = [];
    let land = 0, total = 0;
    const queue = new Int32Array(n);
    for (let c = 0; c < n; c++) {
        if (kinds[c] !== OCEAN) land++;
        if (kinds[c] !== kind || seen[c]) continue;
        let area = 0, head = 0, tail = 0;
        seen[c] = 1; queue[tail++] = c;
        while (head < tail) {
            const at = queue[head++];
            if (kinds[at] === kind) area++;
            const i = (at / side) | 0, j = at % side;
            for (const [a, b] of [[i + 1, j], [i - 1, j], [i, j + 1], [i, j - 1]]) {
                if (a < 0 || b < 0 || a >= side || b >= side) continue;
                const k = a * side + b;
                if (!seen[k] && (kinds[k] === kind || (kinds[k] === RIVER && (kinds[at] === kind || hops[at] < 3)))) {
                    seen[k] = 1; hops[k] = kinds[k] === kind ? 0 : hops[at] + 1; queue[tail++] = k;
                }
            }
        }
        areas.push(area); total += area;
    }
    areas.sort((a, b) => b - a);
    const across = cells => Math.round(2 * Math.sqrt(cells * step * step / Math.PI));
    let run = 0, typical = 0;
    for (const a of areas) {
        run += a;
        if (run >= total / 2) { typical = across(a); break; }
    }
    return {coverage: total / land, typical, biggest: areas.length ? across(areas[0]) : 0, total};
}

/** Distance (blocks) from every cell to the nearest cell where from[c] is set (a two-pass chamfer). */
function distance(from, side, step) {
    const n = side * side, d = new Float32Array(n).fill(1e9), D = 1.41421356;
    for (let c = 0; c < n; c++) if (from[c]) d[c] = 0;
    for (let i = 0; i < side; i++) for (let j = 0; j < side; j++) {
        const c = i * side + j; let v = d[c];
        if (i > 0) { v = Math.min(v, d[c - side] + 1); if (j > 0) v = Math.min(v, d[c - side - 1] + D); if (j < side - 1) v = Math.min(v, d[c - side + 1] + D); }
        if (j > 0) v = Math.min(v, d[c - 1] + 1);
        d[c] = v;
    }
    for (let i = side - 1; i >= 0; i--) for (let j = side - 1; j >= 0; j--) {
        const c = i * side + j; let v = d[c];
        if (i < side - 1) { v = Math.min(v, d[c + side] + 1); if (j > 0) v = Math.min(v, d[c + side - 1] + D); if (j < side - 1) v = Math.min(v, d[c + side + 1] + D); }
        if (j < side - 1) v = Math.min(v, d[c + 1] + 1);
        d[c] = v;
    }
    for (let c = 0; c < n; c++) d[c] *= step;
    return d;
}

function quantiles(values, qs = [0.1, 0.25, 0.5, 0.75, 0.9]) {
    if (!values.length) return 'none';
    const s = Float64Array.from(values).sort();
    return qs.map(q => Math.round(s[Math.min(s.length - 1, Math.floor(q * s.length))])).join(' / ') + ` (n ${s.length})`;
}

function floodHalf(inland) {
    let slice = 0;
    while (slice < INLAND_EDGES.length && inland >= INLAND_EDGES[slice]) slice++;
    return FLOOD_HALF[slice];
}

/** The rule's numbers; every one can be set on the command line (k=v). */
const RULE = {
    hDry: -0.45, hWet: 0.25,   // humidity of the driest and the wettest savanna (the wetness runs 0 to 1 between)
    reachDry: 0.02, reachWet: 0.45,  // the woodland's reach past the floodplain, in weirdness, at wetness 0 and 1
    fadeDry: 0.10, fadeWet: 0.20,   // the open woodland's width past it
    curve: 1.5,                 // the reach grows with wetness to this power (over 1: long dry stretches, a short wet side)
    slices: 0,                  // 0: the smooth rule; n: the wetness cut into n steps, as the biome table has it
};

const WOOD = 0, OPEN = 1, DRY = 2;
function landOf(rule, h, w, inland) {
    let u = Math.max(0, Math.min(1, (h - rule.hDry) / (rule.hWet - rule.hDry)));
    if (rule.slices > 0) u = (Math.min(rule.slices - 1, Math.floor(u * rule.slices)) + 0.5) / rule.slices;
    const t = Math.pow(u, rule.curve);
    const past = Math.abs(w) - floodHalf(inland);
    const reach = rule.reachDry + t * (rule.reachWet - rule.reachDry);
    const fade = rule.fadeDry + u * (rule.fadeWet - rule.fadeDry);
    return past < reach ? WOOD : past < reach + fade ? OPEN : DRY;
}

function png(file, side, rgb) {
    const raw = Buffer.alloc(side * (1 + side * 3));
    for (let y = 0; y < side; y++) {
        raw[y * (1 + side * 3)] = 0;
        for (let x = 0; x < side; x++) {
            const v = rgb[x * side + y], o = y * (1 + side * 3) + 1 + x * 3;
            raw[o] = v >> 16; raw[o + 1] = (v >> 8) & 255; raw[o + 2] = v & 255;
        }
    }
    const chunk = (type, data) => {
        const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
        const body = Buffer.concat([Buffer.from(type), data]);
        const crc = Buffer.alloc(4); crc.writeUInt32BE(zlib.crc32(body) >>> 0);
        return Buffer.concat([len, body, crc]);
    };
    const head = Buffer.alloc(13); head.writeUInt32BE(side, 0); head.writeUInt32BE(side, 4); head[8] = 8; head[9] = 2;
    fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head),
        chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
}

const COLOURS = {ocean: 0x2f5fa8, river: 0x6fa8e8, flood: 0x3f9a4a, wood: 0x7c9a3c, open: 0xb3ad4c, dry: 0xe2c25a,
    high: 0xb9935a, desert: 0xf2e3a6, forest: 0x2f6a35, jungle: 0x1f5a1a, cold: 0xe8eef0, hills: 0x8a8a80, badlands: 0xc8642c,
    plains: 0x9cc56a, land: 0x8fae6a};
const KIND_COLOURS = [COLOURS.ocean, 0x8fb8e0, COLOURS.land, COLOURS.wood, COLOURS.desert, COLOURS.forest, COLOURS.jungle, COLOURS.cold,
    COLOURS.hills, COLOURS.badlands, COLOURS.plains];

const [folder, mode, ...rest] = process.argv.slice(2);
const files = fs.readdirSync(folder).filter(f => /^drylands_seed_.*\.bin$/.test(f)).sort();
const maps = files.map(f => ({seed: f.replace(/^drylands_seed_|\.bin$/g, ''), ...read(path.join(folder, f))}));

if (mode === 'shapes') {
    const shapes = maps[0].shapes;
    console.log('shape (warmFrom, warmTo, dryTo)   typical by seed   middle   biggest   savanna share of land   forest  jungle  desert  plains');
    shapes.forEach((shape, s) => {
        const typical = [], kindShare = new Array(11).fill(0);
        let biggest = 0, coverage = 0, cells = 0;
        for (const m of maps) {
            const kinds = Uint8Array.from(m.codes[s], kindOf);
            const p = patches(kinds, m.side, m.step, SAVANNA);
            typical.push(p.typical); biggest = Math.max(biggest, p.biggest); coverage += p.coverage / maps.length;
            for (const k of kinds) kindShare[k]++;
            cells += kinds.length;
        }
        const sorted = [...typical].sort((a, b) => a - b);
        const middle = Math.round((sorted[sorted.length / 2 - 1] + sorted[sorted.length / 2]) / 2);
        const pct = k => (100 * kindShare[k] / cells).toFixed(1);
        console.log(`${s}: (${shape.map(v => v.toFixed(2)).join(', ')})   ${typical.join(' ')}   ${middle}   ${biggest}   ${(100 * coverage).toFixed(1)}%   `
            + `${pct(5)}  ${pct(6)}  ${pct(4)}  ${pct(10)}`);
    });
} else if (mode === 'split') {
    const s = parseInt(rest[0] || '0', 10);
    const rule = {...RULE};
    for (const kv of rest.slice(1)) {
        const [k, v] = kv.split('=');
        rule[k] = parseFloat(v);
    }
    console.log('shape', maps[0].shapes[s].map(v => v.toFixed(2)).join(', '), 'rule', JSON.stringify(rule));
    const sum = {river: 0, flood: 0, wood: 0, open: 0, dry: 0, high: 0};
    const reachWet = [], reachDry = [], fadeWidth = [], core = [], gaps = [], coreDrySide = [];
    for (const m of maps) {
        const n = m.side * m.side, codes = m.codes[s];
        const land = new Uint8Array(n).fill(255);
        const here = {river: 0, flood: 0, wood: 0, open: 0, dry: 0, high: 0};
        for (let c = 0; c < n; c++) {
            const code = codes[c];
            if (code === 5) here.river++;
            else if (code === 4) here.flood++;
            else if (code === 2 || code === 3) here.high++;
            else if (code === 1) {
                land[c] = landOf(rule, m.humidity[c], m.weirdness[c], m.inland[c]);
                here[['wood', 'open', 'dry'][land[c]]]++;
            }
        }
        const all = Object.values(here).reduce((a, b) => a + b, 0);
        console.log(`seed ${m.seed}: ` + Object.entries(here).map(([k, v]) => `${k} ${(100 * v / all).toFixed(1)}%`).join(', '));
        for (const k in here) sum[k] += here[k];
        // widths, in blocks: from the river, from the woodland, into the dry land
        const system = c => codes[c] >= 1 && codes[c] <= 5;
        const fromRiver = distance(Uint8Array.from(codes, v => v === 5 ? 1 : 0), m.side, m.step);
        const fromWood = distance(Uint8Array.from(land, (v, c) => v === WOOD || codes[c] === 4 || codes[c] === 5 ? 1 : 0), m.side, m.step);
        const intoDry = distance(Uint8Array.from(land, v => v === DRY ? 0 : 1), m.side, m.step);
        const side = m.side;
        for (let i = 1; i < side - 1; i++) for (let j = 1; j < side - 1; j++) {
            const c = i * side + j;
            if (!system(c)) continue;
            const around = [c - 1, c + 1, c - side, c + side, c - side - 1, c - side + 1, c + side - 1, c + side + 1];
            if (land[c] === WOOD && around.some(k => land[k] === OPEN || land[k] === DRY)) {
                (m.humidity[c] > (rule.hDry + rule.hWet) / 2 ? reachWet : reachDry).push(fromRiver[c]);
            }
            if (land[c] === OPEN && around.some(k => land[k] === DRY)) fadeWidth.push(fromWood[c]);
            if (land[c] === DRY && intoDry[c] >= m.step && around.every(k => intoDry[k] <= intoDry[c])) {
                core.push(2 * intoDry[c]);
                if (m.humidity[c] < (rule.hDry + rule.hWet) / 2) coreDrySide.push(2 * intoDry[c]);
            }
            if (fromRiver[c] >= 2 * m.step && around.every(k => system(k) && fromRiver[k] <= fromRiver[c])) gaps.push(2 * fromRiver[c]);
        }
        const rgb = new Int32Array(n);
        for (let c = 0; c < n; c++) {
            const code = codes[c];
            rgb[c] = code === 5 ? COLOURS.river : code === 4 ? COLOURS.flood : code === 2 || code === 3 ? COLOURS.high
                : code === 1 ? [COLOURS.wood, COLOURS.open, COLOURS.dry][land[c]] : KIND_COLOURS[code - 16];
        }
        const out = path.join(folder, `drylands_map_${m.seed}.png`);
        png(out, side, rgb);
    }
    const all = Object.values(sum).reduce((a, b) => a + b, 0);
    console.log('ALL: ' + Object.entries(sum).map(([k, v]) => `${k} ${(100 * v / all).toFixed(1)}%`).join(', '));
    console.log('quantiles 10 / 25 / 50 / 75 / 90, blocks:');
    console.log('  river to the woodland\'s outer edge, wetter half:', quantiles(reachWet));
    console.log('  river to the woodland\'s outer edge, drier half: ', quantiles(reachDry));
    console.log('  the fade (woodland edge to dry land):            ', quantiles(fadeWidth));
    console.log('  dry land across (at its widest places):          ', quantiles(core));
    console.log('  the same on the drier half:                      ', quantiles(coreDrySide));
    console.log('  river to river (at the middles between rivers):  ', quantiles(gaps));
} else if (mode === 'ends') {
    // The rivers end where the land turns dry: wet side (rivers, floodplain, woodland between them), a fade where the
    // rivers narrow to nothing (open woodland), then dry savanna with no river at all. All by the humidity.
    const s = parseInt(rest[0] || '0', 10);
    // The game's own rule (worldgen/Drylands): the land's valleys are scaled by the wetness t (0 at humidity endAt or
    // less, 1 at fullAt or more, a smooth step between, as the land's spline), so a river whose edge is at weirdness r
    // on wet land has its edge at (1 - (1 - 3r) / t) / 3, and is gone once t is 1 - 3r or less. The names of the land
    // (dry savanna, open woodland, woodland) are cut by the humidity: dry under dryTo, woodland from woodFrom.
    // The first try (the rivers' width simply times t, 0 at dryAt - fade, 1 at dryAt + fade) with linear=1.
    // built=1: the dump is of the game with its rivers ended (2026-12-12 on), so the lands are read from its biomes.
    const rule = {endAt: -0.02, fullAt: 0.12, dryTo: 0.02, woodFrom: 0.14, linear: 0, dryAt: 0.08, fade: 0.06, built: 0};
    for (const kv of rest.slice(1)) {
        const [k, v] = kv.split('=');
        rule[k] = parseFloat(v);
    }
    const narrowed = (r, t) => t <= 0 ? 0 : Math.max(0, (1 - (1 - 3 * r) / t) / 3);
    const RIVER_HALF = [0.05, 0.15, 0.17, 0.125, 0.10, 0.07, 0.05];
    const sum = {river: 0, flood: 0, wood: 0, open: 0, dry: 0, high: 0};
    const fadeWidth = [], dryAcross = [], typicalDry = [], before = [], after = [];
    for (const m of maps) {
        const n = m.side * m.side, codes = m.codes[s], side = m.side;
        const cls = new Uint8Array(n).fill(255); // 0 river 1 flood 2 wood 3 open 4 dry 5 high
        for (let c = 0; c < n; c++) {
            const code = codes[c];
            if (code < 1 || code > 7) continue;
            if (code === 2 || code === 3) { cls[c] = 5; continue; }
            if (rule.built) { cls[c] = code === 5 ? 0 : code === 4 ? 1 : code === 1 ? 2 : code === 6 ? 3 : 4; continue; }
            let slice = 0;
            while (slice < INLAND_EDGES.length && m.inland[c] >= INLAND_EDGES[slice]) slice++;
            const w = Math.abs(m.weirdness[c]), h = m.humidity[c];
            if (rule.linear) {
                const t = Math.max(0, Math.min(1, (h - (rule.dryAt - rule.fade)) / (2 * rule.fade)));
                cls[c] = t <= 0 ? 4 : w < RIVER_HALF[slice] * t ? 0 : w < FLOOD_HALF[slice] * t ? 1 : t >= 1 ? 2 : 3;
            } else {
                const x = Math.max(0, Math.min(1, (h - rule.endAt) / (rule.fullAt - rule.endAt)));
                const t = x * x * (3 - 2 * x);
                cls[c] = w < narrowed(RIVER_HALF[slice], t) ? 0 : w < narrowed(FLOOD_HALF[slice], t) ? 1
                    : h < rule.dryTo ? 4 : h < rule.woodFrom ? 3 : 2;
            }
        }
        const names = ['river', 'flood', 'wood', 'open', 'dry', 'high'];
        const here = {river: 0, flood: 0, wood: 0, open: 0, dry: 0, high: 0};
        for (let c = 0; c < n; c++) if (cls[c] !== 255) here[names[cls[c]]]++;
        const all = Object.values(here).reduce((a, b) => a + b, 0);
        console.log(`seed ${m.seed}: ` + Object.entries(here).map(([k, v]) => `${k} ${(100 * v / all).toFixed(1)}%`).join(', '));
        for (const k in here) sum[k] += here[k];
        const fromWet = distance(Uint8Array.from(cls, v => v <= 2 ? 1 : 0), side, m.step);
        const intoDry = distance(Uint8Array.from(cls, v => v === 4 ? 0 : 1), side, m.step);
        for (let i = 1; i < side - 1; i++) for (let j = 1; j < side - 1; j++) {
            const c = i * side + j;
            const around = [c - 1, c + 1, c - side, c + side, c - side - 1, c - side + 1, c + side - 1, c + side + 1];
            if (cls[c] === 3 && around.some(k => cls[k] === 4)) fadeWidth.push(fromWet[c]);
            if (cls[c] === 4 && intoDry[c] >= 2 * m.step && around.every(k => intoDry[k] <= intoDry[c])) dryAcross.push(2 * intoDry[c]);
        }
        const kinds = Uint8Array.from(cls, v => v === 4 ? SAVANNA : v === 255 ? OCEAN : 2);
        typicalDry.push(patches(kinds, side, m.step, SAVANNA).typical);
        // BiomeMaps counts floodplain and both woodland types toward savanna area. Only surviving
        // rivers can bridge patches without adding area. Preserve the surrounding biomes.
        const original = Uint8Array.from(codes, kindOf);
        const finalMap = Uint8Array.from(cls, (v, c) => v === 255 ? original[c] : v === 0 ? RIVER : SAVANNA);
        before.push(patches(original, side, m.step, SAVANNA));
        after.push(patches(finalMap, side, m.step, SAVANNA));
        const rgb = new Int32Array(n);
        const col = [COLOURS.river, COLOURS.flood, COLOURS.wood, COLOURS.open, COLOURS.dry, COLOURS.high];
        for (let c = 0; c < n; c++) rgb[c] = cls[c] !== 255 ? col[cls[c]] : KIND_COLOURS[codes[c] - 16];
        png(path.join(folder, `drylands_ends_${m.seed}.png`), side, rgb);
    }
    const all = Object.values(sum).reduce((a, b) => a + b, 0);
    console.log('rule', JSON.stringify(rule));
    console.log('ALL: ' + Object.entries(sum).map(([k, v]) => `${k} ${(100 * v / all).toFixed(1)}%`).join(', '));
    console.log('  the fade, wet land to dry land (10/25/50/75/90):', quantiles(fadeWidth));
    console.log('  dry land across at its widest places:          ', quantiles(dryAcross));
    console.log('  typical dry stretch (as a round patch) by seed:', typicalDry.join(' '));
    for (const [label, results] of [['before', before], ['after', after]]) {
        const widths = results.map(p => p.typical);
        const sorted = [...widths].sort((a, b) => a - b);
        const mid = Math.floor(sorted.length / 2);
        const typical = Math.floor((sorted[mid] + sorted[sorted.length - 1 - mid]) / 2);
        const coverage = results.reduce((sum, p) => sum + p.coverage, 0) / results.length;
        console.log(`  ${label} ends: savanna by seed ${widths.join(' ')}, typical ${typical}, mean land share ${(100 * coverage).toFixed(2)}%`);
    }
} else {
    console.log('modes: shapes | split <shape index> [k=v ...]');
}
