// Where the rocky steppe's kopjes stand (docs/plans/rocky-steppe.md, "The kopjes' spacing"): the rule the measuring
// (kopje_spacing.js) and the walk-through page share. Minecraft's own structure grid: one group in every square of
// `spacing` chunks, put down at random in the first `spacing - separation` chunks of it each way, so two
// neighbours stand more than `separation` chunks apart and no square is left empty.
//
// A group is a hero kopje with tors trailing off it, or tors alone. The tors trail along the land's grain (one
// direction for the whole steppe, bent a little a group): granite breaks along its joints, so real kopjes run in lines.
(function (root, make) { if (typeof module === 'object') module.exports = make(); else root.KopjeLayout = make(); })(this, () => {
    const HEROES = ['CASTLE_KOPJE', 'SENTINEL_PROMONTORY', 'WHALEBACK_CROWN'], TORS = ['BALANCING_TOR', 'SPLIT_CLEFT_TOR', 'TERRACE_OVERHANG'];
    const LAYOUTS = { // heroes: how many squares in all hold a hero kopje; tors, alone: the weights of 0, 1, 2, 3 tors more, round a hero or round a tor
        'far apart': {spacing: 11, separation: 6, heroes: 0.6, tors: [1, 2, 1, 0], alone: [2, 2, 0]},
        'all heroes': {spacing: 8, separation: 4, heroes: 1, tors: [1, 1, 1, 1], alone: [1, 0, 0]}, // (the plan's first guess)
        'a little wider': {spacing: 9, separation: 5, heroes: 0.8, tors: [1, 2, 2, 1], alone: [1, 2, 1]},
        'my pick': {spacing: 8, separation: 4, heroes: 0.75, tors: [1, 2, 2, 1], alone: [1, 2, 1]},
        'a little closer': {spacing: 7, separation: 4, heroes: 0.6, tors: [2, 2, 1, 0], alone: [1, 2, 1]},
        'close together': {spacing: 6, separation: 3, heroes: 0.5, tors: [1, 2, 1, 0], alone: [2, 2, 0]},
    };
    function random(a, b, seed) { // (mulberry32 on the square)
        let s = Math.imul(a, 374761393) ^ Math.imul(b, 668265263) ^ Math.imul(seed, 1442695041);
        s = Math.imul(s ^ (s >>> 13), 1274126177) ^ (s >>> 16);
        return () => { s = (s + 0x6D2B79F5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };
    }
    function pick(weights, r) { let at = r() * weights.reduce((a, b) => a + b, 0); for (let i = 0; i < weights.length; i++) { at -= weights[i]; if (at < 0) return i; } return 0; }
    /** One square's group: [{shape, x, z, turn, hero, group}], the first the group's middle. */
    function group(layout, i, j, seed) {
        const r = random(i, j, seed), side = 16 * layout.spacing, room = layout.spacing - layout.separation;
        const x = i * side + 16 * Math.floor(r() * room) + 8, z = j * side + 16 * Math.floor(r() * room) + 8;
        const grain = random(seed, 7, 99)() * Math.PI + (r() - 0.5) * 0.9, hero = r() < layout.heroes, out = [];
        const put = (shape, px, pz) => out.push({shape, x: Math.round(px), z: Math.round(pz), turn: Math.floor(r() * 4), mirror: r() < 0.5, hero: HEROES.includes(shape), group: i + ',' + j});
        put(hero ? HEROES[Math.floor(r() * 3)] : TORS[Math.floor(r() * 3)], x, z);
        const more = hero ? pick(layout.tors, r) : pick(layout.alone, r);
        for (let n = 0; n < more; n++) for (let tries = 0; tries < 12; tries++) {
            const way = grain + (r() < 0.5 ? 0 : Math.PI) + (r() - 0.5) * 1.3, far = (hero ? 27 : 20) + 15 * r();
            const px = x + far * Math.cos(way), pz = z + far * Math.sin(way);
            if (out.some((k, at) => Math.hypot(k.x - px, k.z - pz) < (k.hero ? 26 : 19))) continue;
            put(TORS[Math.floor(r() * 3)], px, pz); break;
        }
        return out;
    }
    function within(layout, seed, x0, z0, x1, z1, stands = () => true) {
        const side = 16 * layout.spacing, out = [];
        for (let i = Math.floor(x0 / side) - 1; i <= x1 / side + 1; i++) for (let j = Math.floor(z0 / side) - 1; j <= z1 / side + 1; j++) {
            const g = group(layout, i, j, seed);
            for (const k of g) if (k.x >= x0 && k.x <= x1 && k.z >= z0 && k.z <= z1 && stands(k.x, k.z, k.hero)) out.push(k);
        }
        return out;
    }
    /** A shape's columns: [x, z, the rock's top] from Neon's grid, and how far out it reaches. */
    function columns(g) {
        const tops = [];
        for (let x = -g.rx; x < g.rx; x++) for (let z = -g.rz; z < g.rz; z++) {
            let top = 0;
            for (let y = 0; y < g.wY; y++) if (g.shape[g.idx(x, y, z)] !== 0) top = y + 1;
            if (top) tops.push([x, z, top]);
        }
        const out = tops.map(t => Math.hypot(t[0], t[1])).sort((a, b) => b - a);
        return {tops, tall: Math.max(...tops.map(t => t[2])), reach: out[Math.floor(out.length * 0.03)]};
    }
    /** A column's place in the world: turned by quarters, some mirrored. */
    function placed(k, bx, bz) {
        let px = k.mirror ? -bx - 0.5 : bx + 0.5, pz = bz + 0.5;
        for (let t = 0; t < k.turn; t++) [px, pz] = [-pz, px];
        return [k.x + px, k.z + pz];
    }
    /** The kopjes in view from a place: at least half of one's width over the kopjes before it, 3 degrees of it high or more. */
    function view(kopjes, shapes, x, z, drawn = 256, eye = 1.62, tall = 3) {
        const near = kopjes.map(k => ({k, d: Math.hypot(k.x - x, k.z - z)})).filter(o => o.d < drawn).sort((a, b) => a.d - b.d), sky = new Float32Array(720), seen = [];
        for (const {k, d} of near) {
            const own = new Map();
            for (const [bx, bz, top] of shapes[k.shape].tops) {
                const [wx, wz] = placed(k, bx, bz), far = Math.max(0.7, Math.hypot(wx - x, wz - z)), up = Math.atan((top - eye) / far) * 180 / Math.PI;
                const mid = Math.atan2(wz - z, wx - x) * 360 / Math.PI, half = Math.atan(0.5 / far) * 360 / Math.PI;
                for (let b = Math.floor(mid - half); b <= mid + half; b++) { const at = (b + 1440) % 720; if (!(own.get(at) >= up)) own.set(at, up); }
            }
            let shows = 0, best = 0;
            for (const [at, up] of own) if (up > sky[at] + 0.5) { shows++; best = Math.max(best, up - Math.max(sky[at], -Math.atan(eye / d) * 57.3)); }
            if (shows >= own.size / 2 && best >= tall) seen.push({way: Math.atan2(k.z - z, k.x - x) * 180 / Math.PI, group: k.group, d, k});
            for (const [at, up] of own) sky[at] = Math.max(sky[at], up);
        }
        return seen;
    }
    return {columns, placed, view, LAYOUTS, HEROES, TORS, group, within, random};
});
