
(() => {
  'use strict';

  function mulberry32(seed) {
    let a = seed >>> 0;
    return function () {
      a |= 0; a = (a + 0x6D2B79F5) | 0;
      let t = Math.imul(a ^ (a >>> 15), 1 | a);
      t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }
  function hash3(x, y, z, s) {
    let h = Math.imul(x|0, 374761393) ^ Math.imul(y|0, 668265263) ^ Math.imul(z|0, 2147483647) ^ Math.imul(s|0, 1274126177);
    h = Math.imul(h ^ (h >>> 13), 1274126177);
    return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
  }
  function clamp(v, lo, hi) { return v < lo ? lo : v > hi ? hi : v; }
  function lerp(a, b, t) { return a + (b - a) * t; }
  function sm(t) { return t*t*(3-2*t); }
  function vnoise3(x, y, z, s) {
    const xi = Math.floor(x), yi = Math.floor(y), zi = Math.floor(z);
    const fx = sm(x - xi), fy = sm(y - yi), fz = sm(z - zi);
    let v = 0;
    for (let i = 0; i < 8; i++) {
      const dx = i & 1, dy = (i >> 1) & 1, dz = (i >> 2) & 1;
      v += hash3(xi+dx, yi+dy, zi+dz, s) * (dx?fx:1-fx) * (dy?fy:1-fy) * (dz?fz:1-fz);
    }
    return v;
  }

  const add = (a, b) => [a[0]+b[0], a[1]+b[1], a[2]+b[2]];
  const sub = (a, b) => [a[0]-b[0], a[1]-b[1], a[2]-b[2]];
  const mul = (a, s) => [a[0]*s, a[1]*s, a[2]*s];
  const dot = (a, b) => a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
  const cross = (a, b) => [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]];
  const len = (a) => Math.hypot(a[0], a[1], a[2]);
  const norm = (a) => { const l = len(a); return l > 1e-7 ? [a[0]/l, a[1]/l, a[2]/l] : [0,1,0]; };
  const mix3 = (a, b, t) => [lerp(a[0],b[0],t), lerp(a[1],b[1],t), lerp(a[2],b[2],t)];
  const deg = (d) => d * Math.PI / 180;

  function mId() { const o = new Float32Array(16); o[0]=o[5]=o[10]=o[15]=1; return o; }
  function mMul(a, b) {
    const o = new Float32Array(16);
    for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++)
      o[c*4+r] = a[r]*b[c*4] + a[4+r]*b[c*4+1] + a[8+r]*b[c*4+2] + a[12+r]*b[c*4+3];
    return o;
  }
  function mT(x, y, z) { const o = mId(); o[12]=x; o[13]=y; o[14]=z; return o; }
  function mS(x, y, z) { const o = mId(); o[0]=x; o[5]=y; o[10]=z; return o; }
  function mRx(a) { const o=mId(),c=Math.cos(a),s=Math.sin(a); o[5]=c;o[6]=s;o[9]=-s;o[10]=c; return o; }
  function mRy(a) { const o=mId(),c=Math.cos(a),s=Math.sin(a); o[0]=c;o[2]=-s;o[8]=s;o[10]=c; return o; }
  function mRz(a) { const o=mId(),c=Math.cos(a),s=Math.sin(a); o[0]=c;o[1]=s;o[4]=-s;o[5]=c; return o; }
  function mBedrockRot(r) { return mMul(mRz(deg(-r[2])), mMul(mRy(deg(r[1])), mRx(deg(-r[0])))); }
  function tPt(m, p) { return [m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12], m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13], m[2]*p[0]+m[6]*p[1]+m[10]*p[2]+m[14]]; }
  function tNrm(m, n) { return norm([m[0]*n[0]+m[4]*n[1]+m[8]*n[2], m[1]*n[0]+m[5]*n[1]+m[9]*n[2], m[2]*n[0]+m[6]*n[1]+m[10]*n[2]]); }

  // ==================== UNIFIED 16x16 PIXEL-ART TEXTURE ATLAS (8x6 = 48 TILES) ====================
  const TILE_COLS = 8, TILE_ROWS = 6, TILE_SZ = 16;
  const T = {
    UMB_BARK0: 0, UMB_BARK1: 1, UMB_BARK2: 2, UMB_TWIG: 3,
    CAM_BARK0: 4, CAM_BARK1: 5, CAM_BARK2: 6, CAM_TWIG: 7,
    UMB_LEAF0: 8, UMB_LEAF1: 9, UMB_LEAF2: 10, UMB_FRINGE: 11,
    CAM_LEAF0: 12, CAM_LEAF1: 13, CAM_LEAF2: 14, CAM_FRINGE: 15,
    UMB_WISP: 16, CAM_WISP: 17, THORN: 18, POD: 19,
    DEAD_SILVER: 20, DEAD_PEEL: 21, ROTTEN: 22, FRASS: 23,
    GRASS: 24, DIRT: 25, STEVE_BODY: 26, STEVE_HEAD: 27,
    WOOD_END: 28, MUD_CRUST: 29, MUD_DRY: 30, GRID: 31,
    STRAW_WARM: 32, STRAW_DEEP: 33, LEAF_FRESH: 34, DOWN_SNOW: 35,
    DOWN_CREAM: 36, EGG_BASE: 37, EGG_CAP: 38, CHICK_BEAK: 39,
    CHICK_EYE: 40, TERMITE: 41, BARK_WARM: 42
  };

  function buildAtlasCanvas() {
    const canvas = document.createElement('canvas');
    canvas.width = TILE_COLS * TILE_SZ; canvas.height = TILE_ROWS * TILE_SZ;
    const ctx = canvas.getContext('2d');
    const img = ctx.createImageData(canvas.width, canvas.height);
    const data = img.data;

    function setPx(tile, x, y, r, g, b, a = 255) {
      if (x < 0 || x >= 16 || y < 0 || y >= 16) return;
      const idx = ((Math.floor(tile/TILE_COLS)*16 + y)*canvas.width + (tile%TILE_COLS)*16 + x) * 4;
      data[idx] = clamp(Math.round(r),0,255); data[idx+1] = clamp(Math.round(g),0,255);
      data[idx+2] = clamp(Math.round(b),0,255); data[idx+3] = clamp(Math.round(a),0,255);
    }
    const shade = (c, f) => [c[0]*f, c[1]*f, c[2]*f];
    const mixc  = (a, b, t) => [lerp(a[0],b[0],t), lerp(a[1],b[1],t), lerp(a[2],b[2],t)];

    function paintBark(tile, base, dark, warm, pale, seed, fissures, deep) {
      const r = mulberry32(seed);
      const g = Array.from({ length: 16 }, () => Array(16));
      for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
        const n = vnoise3(x/3.5, y/5.5, 0.5, seed);
        let c = shade(base, 0.86 + 0.28 * n);
        if (n > 0.72) c = mixc(c, pale, (n - 0.72) * 1.4);
        g[y][x] = c;
      }
      for (let f = 0; f < fissures; f++) {
        let fx = r() * 16;
        for (let y = 0; y < 16; y++) {
          fx = (fx + (r() < 0.35 ? (r() < 0.5 ? -0.6 : 0.6) : 0) + 16) % 16;
          const xi = Math.floor(fx);
          g[y][xi] = mixc(g[y][xi], dark, deep ? 0.84 : 0.72);
          if (r() < 0.55) g[y][(xi+1)%16] = mixc(g[y][(xi+1)%16], warm, 0.52);
          if (deep && r() < 0.45) g[y][(xi+15)%16] = mixc(g[y][(xi+15)%16], pale, 0.35);
        }
      }
      for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
        const c = shade(g[y][x], 1 + (r()-0.5)*0.09);
        setPx(tile, x, y, c[0], c[1], c[2], 255);
      }
    }

    paintBark(T.UMB_BARK0, [94,80,68],  [40,32,26], [122,76,56], [130,118,106], 101, 5, false);
    paintBark(T.UMB_BARK1, [110,98,86], [52,44,38], [134,86,62], [156,146,134], 102, 4, false);
    paintBark(T.UMB_BARK2, [82,66,54],  [34,26,20], [116,68,48], [118,104,92],  103, 5, false);
    paintBark(T.UMB_TWIG,  [76,62,48],  [34,26,20], [108,72,50], [112,98,82],   104, 3, false);
    paintBark(T.BARK_WARM, [118,86,58], [56,38,24], [148,96,58], [154,130,100], 105, 4, false);

    paintBark(T.CAM_BARK0, [78,72,68],  [26,23,22], [90,64,52],  [118,114,108], 201, 6, true);
    paintBark(T.CAM_BARK1, [96,92,86],  [34,32,30], [92,74,62],  [148,144,136], 202, 5, true);
    paintBark(T.CAM_BARK2, [68,60,56],  [22,19,18], [98,62,46],  [104,98,92],   203, 7, true);
    paintBark(T.CAM_TWIG,  [72,64,58],  [30,26,24], [88,66,52],  [108,102,94],  204, 4, true);

    paintBark(T.DEAD_SILVER,[152,148,140],[96,92,86],[134,128,118],[184,180,172],251,5,true);
    paintBark(T.DEAD_PEEL,  [114,106,98], [54,48,44],[156,150,140],[166,160,150],252,6,true);
    paintBark(T.ROTTEN,     [86,56,40],   [42,26,18],[112,74,50],  [102,72,54],  253,4,true);
    paintBark(T.FRASS,      [128,92,58],  [86,58,36],[152,116,74], [164,132,88], 254,2,false);

    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const d = Math.hypot(x-7.5, y-7.5);
      const c = d > 5.8 ? [88,74,62] : shade([178,146,108], 0.92 + Math.sin(d*2.4)*0.1);
      setPx(T.WOOD_END, x, y, c[0], c[1], c[2], 255);
    }

    function paintLeaves(tile, hi, mid, lo, seed, density, feathery) {
      const r = mulberry32(seed);
      const g = Array.from({ length: 16 }, () => Array(16).fill(null));
      for (let s = 0; s < (feathery ? 24 : 30); s++) {
        const cx = Math.floor(r()*16), cy = Math.floor(r()*16), horiz = r() < 0.72;
        const span = feathery ? (3 + Math.floor(r()*4)) : (2 + Math.floor(r()*3));
        const tone = r() < 0.28 ? hi : r() < 0.74 ? mid : lo;
        for (let k = -span; k <= span; k++) {
          const x = (cx + (horiz ? k : 0) + 16) % 16, y = (cy + (horiz ? 0 : k) + 16) % 16;
          if (r() < density) g[y][x] = shade(tone, 0.93 + r()*0.14);
          if (k % 2 === 0 && r() < density * 0.85) {
            const ox = horiz ? x : (x + (r()<0.5?1:15)) % 16, oy = horiz ? (y + (r()<0.5?1:15)) % 16 : y;
            g[oy][ox] = shade(r()<0.35 ? hi : tone, 0.92 + r()*0.15);
          }
        }
      }
      for (let i = 0; i < (feathery ? 5 : 4); i++) g[Math.floor(r()*16)][Math.floor(r()*16)] = shade(lo, 0.76);
      for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
        const c = g[y][x];
        if (c) setPx(tile, x, y, c[0], c[1], c[2], 255); else setPx(tile, x, y, 0,0,0,0);
      }
    }
    // Mellowed 3-tone foliage (user-approved!)
    paintLeaves(T.UMB_LEAF0,  [138,146,72], [116,126,58], [92,102,48], 301, 0.82, true);
    paintLeaves(T.UMB_LEAF1,  [118,128,60], [98,110,50],  [76,86,40],  302, 0.84, true);
    paintLeaves(T.UMB_LEAF2,  [96,106,50],  [78,88,42],   [60,70,34],  303, 0.80, true);
    paintLeaves(T.UMB_FRINGE, [126,134,64], [102,114,52], [76,86,40],  304, 0.62, true);
    paintLeaves(T.LEAF_FRESH, [142,154,76], [116,130,60], [88,100,46], 305, 0.88, true);

    paintLeaves(T.CAM_LEAF0,  [120,134,88], [100,116,74], [80,96,62],  401, 0.88, false);
    paintLeaves(T.CAM_LEAF1,  [104,118,78], [86,102,66],  [66,82,52],  402, 0.90, false);
    paintLeaves(T.CAM_LEAF2,  [86,100,66],  [68,84,54],   [52,66,44],  403, 0.86, false);
    paintLeaves(T.CAM_FRINGE, [110,124,82], [88,104,68],  [64,78,52],  404, 0.68, false);

    function paintWisp(tile, hi, lo, twig, seed) {
      const r = mulberry32(seed);
      for (const [x0, lenY] of [[3,9],[8,13],[13,8]]) {
        let fx = x0;
        for (let y = 0; y < lenY; y++) {
          const xi = clamp(Math.round(fx), 1, 14);
          setPx(tile, xi, y, twig[0], twig[1], twig[2], 255);
          if (y > 0) for (const s of [-1, 1]) {
            const c = r()<0.45 ? hi : lo;
            setPx(tile, xi+s, y, c[0], c[1], c[2], 255);
            if (r()<0.65) setPx(tile, xi+s*2, y, c[0]*0.94, c[1]*0.94, c[2]*0.94, 255);
          }
          fx += (r()-0.5)*0.55;
        }
      }
    }
    paintWisp(T.UMB_WISP, [108,118,54], [76,86,40], [68,54,40], 501);
    paintWisp(T.CAM_WISP, [92,108,70],  [64,78,52], [58,52,46], 502);

    function fillSolid(tile, base, hi, lo, seed) {
      const r = mulberry32(seed);
      for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
        const n = vnoise3(x/4, y/4, 0.2, seed);
        const c = n > 0.6 ? mixc(base, hi, (n-0.6)*1.5) : mixc(base, lo, (0.6-n)*0.7);
        const sp = 0.95 + r()*0.1;
        setPx(tile, x, y, c[0]*sp, c[1]*sp, c[2]*sp, 255);
      }
    }
    fillSolid(T.THORN,      [224,218,200],[248,244,232],[176,166,146], 601);
    fillSolid(T.POD,        [134,130,118],[166,160,146],[94,90,80],    602);
    fillSolid(T.GRASS,      [182,158,92], [208,184,112],[146,126,72],  603);
    fillSolid(T.DIRT,       [150,118,82], [174,140,98], [118,90,62],   604);
    fillSolid(T.STEVE_BODY, [52,138,158], [68,160,180], [38,108,128],  605);
    fillSolid(T.STEVE_HEAD, [198,154,124],[218,174,142],[168,126,98],  606);
    fillSolid(T.MUD_CRUST,  [172,112,68], [204,138,88], [122,74,42],   607);
    fillSolid(T.MUD_DRY,    [186,136,88], [216,164,112],[138,94,56],   608);
    fillSolid(T.STRAW_WARM, [196,162,96], [222,190,122],[148,116,64],  609);
    fillSolid(T.STRAW_DEEP, [166,132,76], [192,158,96], [120,90,48],   610);
    fillSolid(T.DOWN_SNOW,  [244,242,236],[255,254,250],[214,208,198], 611);
    fillSolid(T.DOWN_CREAM, [236,230,214],[250,245,232],[198,188,170], 612);
    fillSolid(T.CHICK_BEAK, [62,58,66],   [88,84,94],   [36,34,40],    613);
    fillSolid(T.CHICK_EYE,  [26,18,16],   [48,32,26],   [12,8,8],      614);
    fillSolid(T.TERMITE,    [198,144,96], [224,174,124],[144,96,58],   615);

    // Style A speckled egg tiles
    function paintEgg(tile, seed, heavy) {
      const r = mulberry32(seed);
      const base = [238,234,218], ruf = [152,92,58], sien = [180,126,84];
      for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
        const sp = 0.96 + r()*0.07;
        setPx(tile, x, y, base[0]*sp, base[1]*sp, base[2]*sp, 255);
      }
      for (let i = 0; i < (heavy ? 18 : 10); i++) {
        const x = Math.floor(r()*16), y = Math.floor(r()*16), col = r() < 0.5 ? ruf : sien;
        setPx(tile, x, y, col[0], col[1], col[2], 255);
      }
    }
    paintEgg(T.EGG_BASE, 701, false);
    paintEgg(T.EGG_CAP,  702, true);

    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const c = (x===0||y===0) ? [136,118,68] : [182,158,92];
      setPx(T.GRID, x, y, c[0], c[1], c[2], 255);
    }

    ctx.putImageData(img, 0, 0);
    return canvas;
  }

  // ==================== 3 APPROVED REALISTIC FORMS PER SPECIES ====================
  function generateSkeleton(species, form, seedNum) {
    const isUmb = species === 'umbrella';
    const formSalt = form === 'A' ? 101 : form === 'B' ? 409 : 827;
    const r = mulberry32((isUmb ? 7193 : 19421) + seedNum * 9973 + formSalt * 31);

    let height, crownR, forkY, trunkRBase, trunkRWaist, trunkRFork, leanD, swayAmt;
    if (isUmb) {
      if (form === 'A') {
        height = 18.2 + r() * 1.8; crownR = 19.6 + r() * 1.8; forkY = height * (0.45 + r() * 0.05);
        trunkRBase = 1.56 + r() * 0.16; trunkRWaist = 1.02 + r() * 0.12; trunkRFork = 1.15 + r() * 0.12;
        leanD = 1.2 + r() * 0.85; swayAmt = 0.28 + r() * 0.18;
      } else if (form === 'B') {
        height = 18.6 + r() * 2.0; crownR = 20.6 + r() * 2.0; forkY = height * (0.24 + r() * 0.06);
        trunkRBase = 1.72 + r() * 0.18; trunkRWaist = 1.24 + r() * 0.14; trunkRFork = 1.38 + r() * 0.14;
        leanD = 0.25 + r() * 0.35; swayAmt = 0.10;
      } else {
        height = 20.2 + r() * 1.8; crownR = 18.8 + r() * 1.8; forkY = height * (0.54 + r() * 0.05);
        trunkRBase = 1.62 + r() * 0.16; trunkRWaist = 1.08 + r() * 0.12; trunkRFork = 1.12 + r() * 0.12;
        leanD = 0.55 + r() * 0.50; swayAmt = 0.18;
      }
    } else {
      if (form === 'A') {
        height = 18.4 + r() * 2.0; crownR = 15.6 + r() * 1.6; forkY = height * (0.31 + r() * 0.06);
        trunkRBase = 2.08 + r() * 0.20; trunkRWaist = 1.42 + r() * 0.15; trunkRFork = 1.56 + r() * 0.15;
        leanD = 0.85 + r() * 0.75; swayAmt = 0.26;
      } else if (form === 'B') {
        height = 20.8 + r() * 2.0; crownR = 14.2 + r() * 1.5; forkY = height * (0.43 + r() * 0.06);
        trunkRBase = 2.15 + r() * 0.20; trunkRWaist = 1.50 + r() * 0.15; trunkRFork = 1.58 + r() * 0.15;
        leanD = 0.20 + r() * 0.30; swayAmt = 0.10;
      } else {
        height = 18.6 + r() * 1.8; crownR = 17.6 + r() * 1.8; forkY = 2.6 + r() * 0.8;
        trunkRBase = 2.45 + r() * 0.22; trunkRWaist = 1.88 + r() * 0.16; trunkRFork = 1.92 + r() * 0.16;
        leanD = 0.25; swayAmt = 0.08;
      }
    }

    const twistRate = (isUmb ? (form === 'A' ? 0.55 : 0.38) : 0.26) * (r() < 0.5 ? 1 : -1);
    const leanAz = r() * Math.PI * 2;
    const forkPt = [Math.cos(leanAz) * leanD, forkY, Math.sin(leanAz) * leanD];

    const trunkPts = [];
    const trunkSteps = Math.max(4, Math.round(forkY * 1.0));
    const perpAz = leanAz + (r() < 0.5 ? 1 : -1) * (Math.PI * 0.45);
    let trunkLen = 0;
    for (let i = 0; i <= trunkSteps; i++) {
      const t = i / trunkSteps, y = lerp(-0.4, forkY, t);
      const curve = Math.sin(t * Math.PI) * swayAmt;
      const x = forkPt[0] * Math.pow(t, 1.15) + Math.cos(perpAz) * curve;
      const z = forkPt[2] * Math.pow(t, 1.15) + Math.sin(perpAz) * curve;
      const flare = Math.exp(-Math.max(0, y) / 1.8) * (trunkRBase - trunkRWaist);
      const neck = Math.pow(clamp((t - 0.65) / 0.35, 0, 1), 1.6) * (trunkRFork - trunkRWaist);
      const p = [x, y, z];
      if (i > 0) trunkLen += len(sub(p, trunkPts[i - 1].p));
      trunkPts.push({ p, r: trunkRWaist + flare + neck, t, dist: trunkLen });
    }

    const roots = [];
    const rootCount = isUmb ? (4 + Math.floor(r() * 2)) : (5 + Math.floor(r() * 3));
    const rootPhase = r() * Math.PI * 2;
    for (let i = 0; i < rootCount; i++) {
      const az = rootPhase + (i / rootCount) * Math.PI * 2 + (r() - 0.5) * 0.45;
      const reach = (isUmb ? 3.2 : 4.3) + r() * 1.5;
      const startY = Math.min(forkY * 0.7, (isUmb ? 1.8 : 2.5) + r() * 0.7);
      const pts = [];
      for (let s = 0; s <= 4; s++) {
        const f = s / 4, d = lerp(trunkRBase * 0.45, reach, f);
        pts.push({ p: [Math.cos(az)*d, lerp(startY, -0.35, Math.pow(f, 0.72)), Math.sin(az)*d], r: lerp(trunkRBase*0.44, 0.24, f) });
      }
      roots.push({ pts, az });
    }

    function canopyTop(dist) {
      const q = clamp(dist / crownR, 0, 1.15);
      if (isUmb) return form === 'B' ? (height - 1.5 * q * q) : (height - 2.2 * q * q);
      return form === 'B' ? (height + 1.4 - 5.4 * q * q) : (height + 0.6 - 4.0 * q * q);
    }
    function canopyUnder(dist) {
      const q = clamp(dist / crownR, 0, 1.15);
      if (isUmb) return canopyTop(dist) - lerp(2.45, 0.95, Math.pow(q, 1.45));
      if (form === 'B') return canopyTop(dist) - lerp(4.6, 1.6, Math.pow(q, 1.25));
      return canopyTop(dist) - lerp(3.7, 1.4, Math.pow(q, 1.2));
    }

    const branches = [], pads = [], thorns = [], pods = [];
    function sampleCubic(p0, p1, p2, p3, t) {
      const u = 1 - t;
      return [
        u*u*u*p0[0]+3*u*u*t*p1[0]+3*u*t*t*p2[0]+t*t*t*p3[0],
        u*u*u*p0[1]+3*u*u*t*p1[1]+3*u*t*t*p2[1]+t*t*t*p3[1],
        u*u*u*p0[2]+3*u*u*t*p1[2]+3*u*t*t*p2[2]+t*t*t*p3[2]
      ];
    }
    function annotateDist(pts, startDist) {
      let acc = startDist;
      for (let i = 0; i < pts.length; i++) { if (i > 0) acc += len(sub(pts[i].p, pts[i-1].p)); pts[i].dist = acc; }
      return acc;
    }
    function addThornsAlong(pts, count, scale, primaryId) {
      for (let k = 0; k < count; k++) {
        const idx = 1 + Math.floor(r() * Math.max(1, pts.length - 1));
        const a = pts[Math.max(0, idx - 1)], b = pts[Math.min(pts.length - 1, idx)];
        const f = 0.25 + r() * 0.55, pos = mix3(a.p, b.p, f), dir = norm(sub(b.p, a.p));
        const side = norm(cross(dir, [0,1,0])), up = norm(cross(side, dir));
        const ang = r()*Math.PI*2, out = norm(add(mul(side, Math.cos(ang)), mul(up, Math.sin(ang))));
        const baseP = add(pos, mul(out, lerp(a.r, b.r, f) * 0.95)), dist = lerp(a.dist, b.dist, f);
        thorns.push({ p: baseP, d: norm(add(mul(out,0.82), add(mul(dir,0.35), mul(up,0.22)))), len: scale*(0.44+r()*0.24), r: 0.044*scale, dist, primaryId });
        thorns.push({ p: baseP, d: norm(add(mul(out,0.82), add(mul(dir,-0.20), mul(side,0.38)))), len: scale*(0.38+r()*0.22), r: 0.040*scale, dist, primaryId });
      }
    }

    let maxReach = trunkLen;
    const phase = r() * Math.PI * 2;

    function growSubCrown(pts1, primaryId, az, tierOffset, targetCrownR, roofShiftY = 0, secCountOverride = null) {
      const steps1 = pts1.length - 1;
      const nSec = secCountOverride ?? (isUmb ? 3 : (2 + (r() < 0.6 ? 1 : 0)));
      for (let j = 0; j < nSec; j++) {
        const splitIdx = j === 0 ? Math.max(2, Math.floor(steps1 * 0.52)) : (steps1 - (j === 1 ? 1 : 0));
        const origin = pts1[splitIdx];
        const sideSign = j === 0 ? (primaryId % 2 === 0 ? 1 : -1) : (j === 1 ? -1 : 1);
        const spread = j === 0 ? (0.56 + r()*0.32) : (0.22 + r()*0.34);
        const az2 = az + sideSign * spread;
        const reach2 = targetCrownR * (isUmb ? (0.76 + r()*0.15) : (0.72 + r()*0.17));
        const ex2 = Math.cos(az2)*reach2, ez2 = Math.sin(az2)*reach2;
        const ey2 = canopyUnder(Math.hypot(ex2, ez2)) + roofShiftY + tierOffset*0.8 + (isUmb ? 0.15 : 0.25) + (r()-0.5)*0.5;
        const q0 = origin.p, q3 = [ex2, ey2, ez2];
        const q1 = mix3(q0, q3, 0.34); q1[1] += isUmb ? (0.20 - r()*0.45) : (0.4 + r()*0.5);
        const q2 = mix3(q0, q3, 0.70); q2[1] -= isUmb ? (0.30 + r()*0.40) : (0.1 + r()*0.35);
        const perp2 = [-Math.sin(az2), 0, Math.cos(az2)], bend2 = (r()-0.5)*(isUmb ? 1.3 : 1.5);
        q2[0] += perp2[0]*bend2; q2[2] += perp2[2]*bend2;

        const rStart2 = Math.min(origin.r * 0.86, isUmb ? 0.50 : 0.58), rEnd2 = isUmb ? 0.22 : 0.28;
        const steps2 = 5, pts2 = [];
        for (let s = 0; s <= steps2; s++) {
          const t = s / steps2, pt = sampleCubic(q0, q1, q2, q3, t);
          if (s > 0 && s < steps2) { pt[0]+=(r()-0.5)*0.26; pt[1]+=(r()-0.5)*0.20; pt[2]+=(r()-0.5)*0.26; }
          pts2.push({ p: pt, r: lerp(rStart2, rEnd2, Math.pow(t, 0.85)) });
        }
        const endD2 = annotateDist(pts2, origin.dist);
        maxReach = Math.max(maxReach, endD2);
        branches.push({ level: 2, primaryId, pts: pts2, startDist: origin.dist, endDist: endD2, brkFrac: 0.25 + r()*0.45 });
        addThornsAlong(pts2, isUmb ? 2 : 3, isUmb ? 0.85 : 1.05, primaryId);

        const mid2 = pts2[3];
        pads.push({
          p: [mid2.p[0], canopyUnder(Math.hypot(mid2.p[0], mid2.p[2])) + roofShiftY + tierOffset*0.6, mid2.p[2]],
          r: isUmb ? (4.4 + r()*1.3) : (4.3 + r()*1.2),
          h: isUmb ? 2.1 : (form === 'B' ? 3.8 : 3.1),
          tierOffset: tierOffset + roofShiftY, dist: mid2.dist, primaryId
        });

        const nTer = isUmb ? 3 : 2;
        for (let k = 0; k < nTer; k++) {
          const o3 = pts2[k === 0 ? 3 : steps2];
          const az3 = az2 + (k - (nTer-1)/2)*(0.54 + r()*0.26) + (r()-0.5)*0.24;
          const outLen = (isUmb ? 3.1 : 2.7) + r()*(isUmb ? 2.6 : 2.2);
          let tx = o3.p[0] + Math.cos(az3)*outLen, tz = o3.p[2] + Math.sin(az3)*outLen;
          const td = Math.hypot(tx, tz), maxD = targetCrownR * 0.96;
          if (td > maxD) { tx *= maxD/td; tz *= maxD/td; }
          const fd = Math.hypot(tx, tz);
          const ty = canopyUnder(fd) + roofShiftY + tierOffset*0.5 + (isUmb ? 0.45 : 0.7) + (r()-0.5)*0.4;
          const mid3 = mix3(o3.p, [tx, ty, tz], 0.52);
          mid3[0]+=(r()-0.5)*0.7; mid3[1]-=0.25+r()*0.32; mid3[2]+=(r()-0.5)*0.7;
          const pts3 = [{ p: o3.p, r: o3.r*0.82 }, { p: mid3, r: lerp(o3.r*0.82, 0.12, 0.55) }, { p: [tx, ty, tz], r: isUmb ? 0.10 : 0.13 }];
          const endD3 = annotateDist(pts3, o3.dist);
          maxReach = Math.max(maxReach, endD3);
          branches.push({ level: 3, primaryId, pts: pts3, startDist: o3.dist, endDist: endD3, brkFrac: 0.2 });
          addThornsAlong(pts3, 2, isUmb ? 0.78 : 0.95, primaryId);
          pads.push({
            p: [tx, canopyUnder(fd) + roofShiftY + tierOffset*0.45, tz],
            r: isUmb ? (3.7 + r()*1.4) : (3.5 + r()*1.3),
            h: isUmb ? lerp(2.0, 1.15, clamp(fd/targetCrownR,0,1)) : lerp(form==='B'?3.9:3.3, 1.9, clamp(fd/targetCrownR,0,1)),
            tierOffset: tierOffset + roofShiftY, dist: endD3, primaryId
          });

          if (!isUmb && r() < 0.72) {
            pods.push({ p: [mid3[0], mid3[1]-0.35, mid3[2]], yaw: r()*Math.PI*2, dist: pts3[1].dist, primaryId });
            if (r() < 0.5) pods.push({ p: [tx*0.94, ty-0.55, tz*0.94], yaw: r()*Math.PI*2, dist: endD3, primaryId });
          }

          for (let w = 0; w < 2; w++) {
            const twAz = az3 + (w===0 ? -0.55 : 0.55) + (r()-0.5)*0.3, twLen = 1.6 + r()*1.3;
            const twEnd = [mid3[0]+Math.cos(twAz)*twLen, mid3[1]+(isUmb?0.25:0.45)+(r()-0.5)*0.4, mid3[2]+Math.sin(twAz)*twLen];
            const pts4 = [{ p: mid3, r: 0.11 }, { p: twEnd, r: 0.06 }];
            const endD4 = annotateDist(pts4, pts3[1].dist);
            maxReach = Math.max(maxReach, endD4);
            branches.push({ level: 4, primaryId, pts: pts4, startDist: pts3[1].dist, endDist: endD4, brkFrac: 0 });
          }
        }
      }
    }

    if (!isUmb && form === 'C') {
      const twinPhase = phase;
      for (let tIdx = 0; tIdx < 2; tIdx++) {
        const tAz = twinPhase + tIdx * Math.PI + (r() - 0.5) * 0.45;
        const subForkR = 4.0 + r() * 1.4, subForkY = 8.2 + r() * 1.6 + (tIdx === 1 ? -1.1 : 0.4);
        const subFork = [Math.cos(tAz)*subForkR, subForkY, Math.sin(tAz)*subForkR];
        const p0 = add(forkPt, [Math.cos(tAz)*0.7, -0.3, Math.sin(tAz)*0.7]);
        const p1 = mix3(p0, subFork, 0.38); p1[1] += 1.0;
        const p2 = mix3(p0, subFork, 0.72); p2[0] += (r()-0.5)*0.8; p2[2] += (r()-0.5)*0.8;
        const twinPts = [];
        for (let s = 0; s <= 6; s++) twinPts.push({ p: sampleCubic(p0, p1, p2, subFork, s/6), r: lerp(trunkRFork*0.68, 1.05, s/6) });
        const twinEndD = annotateDist(twinPts, trunkLen);
        maxReach = Math.max(maxReach, twinEndD);
        branches.push({ level: 1, primaryId: tIdx * 3, pts: twinPts, startDist: trunkLen, endDist: twinEndD, brkFrac: 0.65 });

        for (let b = 0; b < 3; b++) {
          const bId = tIdx * 3 + b, bAz = tAz + (b - 1) * 0.85 + (r() - 0.5) * 0.25;
          const reach1 = crownR * (0.55 + r() * 0.14);
          const ex = Math.cos(bAz)*reach1, ez = Math.sin(bAz)*reach1;
          const ey = canopyUnder(Math.hypot(ex, ez)) + (tIdx === 1 ? -0.9 : 0.5) - 0.6;
          const bp1 = mix3(subFork, [ex, ey, ez], 0.35); bp1[1] += 1.4;
          const bp2 = mix3(subFork, [ex, ey, ez], 0.72); bp2[1] -= 0.3;
          const pts1 = [];
          for (let s = 0; s <= 6; s++) {
            const t = s / 6, pt = sampleCubic(subFork, bp1, bp2, [ex, ey, ez], t);
            if (s > 0 && s < 6) { pt[0]+=(r()-0.5)*0.35; pt[2]+=(r()-0.5)*0.35; }
            pts1.push({ p: pt, r: lerp(0.86, 0.48, Math.pow(t, 0.85)) });
          }
          const eD = annotateDist(pts1, twinEndD);
          maxReach = Math.max(maxReach, eD);
          branches.push({ level: 1, primaryId: bId, pts: pts1, startDist: twinEndD, endDist: eD, brkFrac: 0.45 });
          growSubCrown(pts1, bId, bAz, tIdx === 1 ? -0.8 : 0.4, crownR, 0, 2);
        }
      }
      pads.push({ p: [0, canopyUnder(2.0), 0], r: 5.0, h: 3.4, tierOffset: 0.2, dist: trunkLen + 8, primaryId: -1 });
    } else {
      const isVase = isUmb && form === 'B', isTiered = isUmb && form === 'C', isDome = !isUmb && form === 'B';
      if (isTiered) {
        const lowerIdx = Math.max(2, Math.floor(trunkPts.length * 0.66)), lowerOrigin = trunkPts[lowerIdx];
        const shelfAzBase = phase + 0.5;
        for (let sIdx = 0; sIdx < 2; sIdx++) {
          const saz = shelfAzBase + sIdx * (Math.PI * 0.88) + (r() - 0.5) * 0.35, sReach = crownR * (0.58 + r() * 0.12);
          const sex = lowerOrigin.p[0] + Math.cos(saz)*sReach, sez = lowerOrigin.p[2] + Math.sin(saz)*sReach, sey = lowerOrigin.p[1] + 3.4 + r() * 0.9;
          const sp0 = lowerOrigin.p, sp1 = mix3(sp0, [sex, sey, sez], 0.38); sp1[1] += 0.9;
          const sp2 = mix3(sp0, [sex, sey, sez], 0.72); sp2[1] -= 0.55;
          const sPts = [];
          for (let s = 0; s <= 6; s++) sPts.push({ p: sampleCubic(sp0, sp1, sp2, [sex, sey, sez], s/6), r: lerp(lowerOrigin.r*0.58, 0.34, s/6) });
          const eD = annotateDist(sPts, lowerOrigin.dist);
          maxReach = Math.max(maxReach, eD);
          const pId = 10 + sIdx;
          branches.push({ level: 1, primaryId: pId, pts: sPts, startDist: lowerOrigin.dist, endDist: eD, brkFrac: 0.45 });
          growSubCrown(sPts, pId, saz, 0, crownR * 0.86, -5.0, 2);
        }
      }

      const nPrimary = isVase ? 4 : isTiered ? 4 : isDome ? 5 : (4 + (r() < 0.4 ? 1 : 0));
      for (let i = 0; i < nPrimary; i++) {
        const az = phase + (i / nPrimary) * Math.PI * 2 + (r() - 0.5) * (isVase ? 0.30 : 0.42);
        const tierOffset = isUmb
          ? (isVase ? ((r() - 0.5) * 0.35) : ((i % 3 === 0 ? 0.5 : i % 3 === 1 ? -0.35 : 0.1) + (r() - 0.5) * 0.35))
          : (isDome ? ((i % 2 === 0 ? 1.2 : -0.4) + (r() - 0.5) * 0.7) : ((i % 3 === 0 ? 1.0 : i % 3 === 1 ? -1.3 : -0.2) + (r() - 0.5) * 0.8));
        const p0 = add(forkPt, [Math.cos(az)*trunkRFork*0.34, -0.3, Math.sin(az)*trunkRFork*0.34]);
        const reach1 = crownR * (isVase ? (0.56 + r()*0.10) : isDome ? (0.45 + r()*0.12) : (0.50 + r()*0.12));
        const endX = forkPt[0]*0.3 + Math.cos(az)*reach1, endZ = forkPt[2]*0.3 + Math.sin(az)*reach1;
        const endY = canopyUnder(Math.hypot(endX, endZ)) + tierOffset + (isUmb ? -0.45 : -0.8);
        const p3 = [endX, endY, endZ];

        const riseAng = isVase ? (0.72 + r()*0.14) : isDome ? (0.68 + r()*0.18) : isUmb ? (0.28 + r()*0.20) : (0.45 + r()*0.25);
        const span1 = Math.hypot(endX - p0[0], endZ - p0[2]);
        const p1 = [p0[0] + Math.cos(az)*span1*0.36, Math.min(endY - 1.2, p0[1] + Math.tan(riseAng)*span1*0.36), p0[2] + Math.sin(az)*span1*0.36];
        const kinkAz = az + (r() - 0.5) * (isUmb ? 0.20 : 0.38);
        const sag = isVase ? 0.15 : isDome ? -0.35 : isUmb ? (0.40 + r()*0.50) : (0.15 + r()*0.55);
        const p2 = [
          lerp(p0[0], p3[0], 0.70) + Math.cos(kinkAz + Math.PI/2)*(r()-0.5)*(isUmb ? 0.9 : 1.3),
          lerp(p0[1], p3[1], 0.70) - sag,
          lerp(p0[2], p3[2], 0.70) + Math.sin(kinkAz + Math.PI/2)*(r()-0.5)*(isUmb ? 0.9 : 1.3)
        ];

        const rStart1 = trunkRFork * (isVase ? (0.66 + r()*0.08) : isUmb ? (0.62 + r()*0.10) : (0.64 + r()*0.10));
        const rEnd1 = isUmb ? (0.46 + r()*0.08) : (0.54 + r()*0.09);
        const steps1 = isVase ? 9 : 7, pts1 = [];
        for (let s = 0; s <= steps1; s++) {
          const t = s / steps1, pt = sampleCubic(p0, p1, p2, p3, t);
          if (s > 0 && s < steps1) { const g = isUmb ? 0.20 : 0.36; pt[0]+=(r()-0.5)*g; pt[1]+=(r()-0.5)*g*0.6; pt[2]+=(r()-0.5)*g; }
          pts1.push({ p: pt, r: lerp(rStart1, rEnd1, Math.pow(t, 0.85)) });
        }
        const endD1 = annotateDist(pts1, trunkLen);
        maxReach = Math.max(maxReach, endD1);
        branches.push({ level: 1, primaryId: i, pts: pts1, startDist: trunkLen, endDist: endD1, brkFrac: 0.35 + r()*0.40 });
        growSubCrown(pts1, i, az, tierOffset, crownR, 0);
      }

      const cEnd = [forkPt[0]*0.5, canopyUnder(1.2) + (isDome ? 1.2 : 0.35), forkPt[2]*0.5];
      const cMid = mix3(forkPt, cEnd, 0.5); cMid[0]+=(r()-0.5)*0.7; cMid[2]+=(r()-0.5)*0.7;
      const cPts = [{ p: forkPt, r: trunkRFork*0.48 }, { p: cMid, r: trunkRFork*0.34 }, { p: cEnd, r: 0.26 }];
      const cEndD = annotateDist(cPts, trunkLen);
      branches.push({ level: 1, primaryId: -1, pts: cPts, startDist: trunkLen, endDist: cEndD, brkFrac: 0.5 });
      for (let c = 0; c < 3; c++) {
        const ca = phase + c*(Math.PI*2/3) + 0.4, cr = crownR*0.26;
        const cp = [cEnd[0]+Math.cos(ca)*cr, canopyUnder(cr)+(isDome?0.8:0.35), cEnd[2]+Math.sin(ca)*cr];
        const sp = [{ p: cEnd, r: 0.24 }, { p: cp, r: 0.12 }];
        const sd = annotateDist(sp, cEndD);
        branches.push({ level: 2, primaryId: -1, pts: sp, startDist: cEndD, endDist: sd, brkFrac: 0.3 });
        pads.push({ p: [cp[0], canopyUnder(cr)+(isDome?0.6:0), cp[2]], r: isUmb ? 5.5 : 4.9, h: isUmb ? 2.4 : (isDome?4.2:3.5), tierOffset: 0.25, dist: sd, primaryId: -1 });
      }
      pads.push({ p: [cEnd[0], canopyUnder(1.0)+(isDome?0.8:0), cEnd[2]], r: isUmb ? 5.7 : 5.2, h: isUmb ? 2.6 : (isDome?4.6:3.8), tierOffset: 0.35, dist: cEndD, primaryId: -1 });
    }

    return {
      species, form, isUmb, seedNum, height, crownR, forkY, forkPt, trunkLen, maxReach,
      trunkPts, trunkRBase, trunkRFork, twistRate, roots, fallAz: leanAz + (r()-0.5)*0.6,
      branches, pads, thorns, pods, canopyTop, canopyUnder
    };
  }

  // ==================== MESH BUILDER & MICRO-VOXEL GRID ====================
  class MeshBuf {
    constructor() { this.pos = []; this.nrm = []; this.uv = []; this.col = []; this.quadCount = 0; }
    tileUV(tile, u0 = 0, v0 = 0, u1 = 1, v1 = 1) {
      const tx = tile % TILE_COLS, ty = Math.floor(tile / TILE_COLS), eps = 0.0015;
      return [(tx+u0+eps)/TILE_COLS, (ty+v0+eps)/TILE_ROWS, (tx+u1-eps)/TILE_COLS, (ty+v1-eps)/TILE_ROWS];
    }
    rawQuad(tl, tr, bl, br, n, uL, vT, uR, vB, shadeVal = 1.0) {
      const dirShade = n[1] > 0.5 ? 1.0 : n[1] < -0.5 ? 0.64 : (Math.abs(n[0]) > Math.abs(n[2]) ? 0.86 : 0.79);
      const s = clamp(shadeVal * dirShade, 0.30, 1.14);
      const verts = [bl, br, tr, bl, tr, tl];
      const uvs   = [[uL, vB], [uR, vB], [uR, vT], [uL, vB], [uR, vT], [uL, vT]];
      for (let i = 0; i < 6; i++) {
        this.pos.push(verts[i][0], verts[i][1], verts[i][2]);
        this.nrm.push(n[0], n[1], n[2]);
        this.uv.push(uvs[i][0], uvs[i][1]);
        this.col.push(s, s, s);
      }
      this.quadCount++;
    }
    quad(a, b, c, d, n, tile, shadeVal = 1.0, u0 = 0, v0 = 0, u1 = 1, v1 = 1) {
      const [tu0, tv0, tu1, tv1] = this.tileUV(tile, u0, v0, u1, v1);
      this.rawQuad(d, c, a, b, n, tu0, tv0, tu1, tv1, shadeVal);
    }
    box(x0, y0, z0, x1, y1, z1, tile, ao = 1.0, mask = 63) {
      const w = clamp(x1-x0, 0.10, 1), h = clamp(y1-y0, 0.10, 1), d = clamp(z1-z0, 0.10, 1);
      if (mask & 1)  this.quad([x1,y0,z1],[x1,y0,z0],[x1,y1,z0],[x1,y1,z1],[ 1,0,0], tile, ao, 0,0,d,h);
      if (mask & 2)  this.quad([x0,y0,z0],[x0,y0,z1],[x0,y1,z1],[x0,y1,z0],[-1,0,0], tile, ao, 0,0,d,h);
      if (mask & 4)  this.quad([x0,y1,z1],[x1,y1,z1],[x1,y1,z0],[x0,y1,z0],[0, 1,0], tile, ao, 0,0,w,d);
      if (mask & 8)  this.quad([x0,y0,z0],[x1,y0,z0],[x1,y0,z1],[x0,y0,z1],[0,-1,0], tile, ao, 0,0,w,d);
      if (mask & 16) this.quad([x0,y0,z1],[x1,y0,z1],[x1,y1,z1],[x0,y1,z1],[0,0, 1], tile, ao, 0,0,w,h);
      if (mask & 32) this.quad([x1,y0,z0],[x0,y0,z0],[x0,y1,z0],[x1,y1,z0],[0,0,-1], tile, ao, 0,0,w,h);
    }
    xformBox(M, x0, y0, z0, x1, y1, z1, tile, ao = 1.0, uvScale = 2.0) {
      const w = clamp((x1-x0)*uvScale, 0.14, 1), h = clamp((y1-y0)*uvScale, 0.14, 1), d = clamp((z1-z0)*uvScale, 0.14, 1);
      const faces = [
        [[x1,y0,z1],[x1,y0,z0],[x1,y1,z0],[x1,y1,z1],[ 1,0,0], d, h],
        [[x0,y0,z0],[x0,y0,z1],[x0,y1,z1],[x0,y1,z0],[-1,0,0], d, h],
        [[x0,y1,z1],[x1,y1,z1],[x1,y1,z0],[x0,y1,z0],[0, 1,0], w, d],
        [[x0,y0,z0],[x1,y0,z0],[x1,y0,z1],[x0,y0,z1],[0,-1,0], w, d],
        [[x0,y0,z1],[x1,y0,z1],[x1,y1,z1],[x0,y1,z1],[0,0, 1], w, h],
        [[x1,y0,z0],[x0,y0,z0],[x0,y1,z0],[x1,y1,z0],[0,0,-1], w, h]
      ];
      for (const [a,b,c,dPt,n,uw,vh] of faces) this.quad(tPt(M,a), tPt(M,b), tPt(M,c), tPt(M,dPt), tNrm(M,n), tile, ao, 0, 0, uw, vh);
    }
    stick(p0, p1, r0, r1, tile, ao = 1.0, endTile = null, capStart = true, capEnd = true) {
      const seg = sub(p1, p0), L = len(seg); if (L < 1e-4) return;
      const axis = mul(seg, 1/L), ref = Math.abs(axis[1]) > 0.92 ? [1,0,0] : [0,1,0];
      const u = norm(cross(ref, axis)), v = norm(cross(axis, u));
      const ring = (c, rad) => [0,1,2,3].map(i => { const a = Math.PI*0.25+i*Math.PI*0.5; return add(c, add(mul(u, Math.cos(a)*rad*1.25), mul(v, Math.sin(a)*rad*1.25))); });
      const c0 = ring(p0, r0), c1 = ring(p1, r1), uS = clamp((r0+r1)*1.4,0.16,0.85), vS = clamp(L*0.85,0.18,1.0);
      for (let i = 0; i < 4; i++) { const j = (i+1)%4; this.quad(c0[i],c0[j],c1[j],c1[i], norm(cross(sub(c0[j],c0[i]), sub(c1[i],c0[i]))), tile, ao, 0,0,uS,vS); }
      const et = endTile !== null ? endTile : tile;
      if (capStart) this.quad(c0[3],c0[2],c0[1],c0[0], mul(axis,-1), et, ao*0.92, 0.1,0.1,0.9,0.9);
      if (capEnd)   this.quad(c1[0],c1[1],c1[2],c1[3], axis,         et, ao*0.95, 0.1,0.1,0.9,0.9);
    }
    taperedBeam(p0, r0, p1, r1, tile, ao0, ao1, capEnd = true) {
      this.stick(p0, p1, r0, r1, tile, (ao0+ao1)*0.5, tile, false, capEnd);
    }
    leafCard(center, dir, w, l, tile, ao = 1.0) {
      const f = norm(dir), ref = Math.abs(f[1]) > 0.9 ? [1,0,0] : [0,1,0];
      const side = norm(cross(f, ref)), up = norm(cross(side, f));
      const hw = mul(side, w*0.5), hl = mul(f, l*0.5);
      const p0 = sub(sub(center,hw),hl), p1 = sub(add(center,hw),hl), p2 = add(add(center,hw),hl), p3 = add(sub(center,hw),hl);
      this.quad(p0,p1,p2,p3, up, tile, ao); this.quad(p1,p0,p3,p2, mul(up,-1), tile, ao*0.88);
    }
    crossPlane(cx, cy, cz, w, h, tile, ao = 1.0, yaw = 0) {
      const hw = w * 0.5;
      for (const ang of [yaw + Math.PI*0.25, yaw + Math.PI*0.75]) {
        const dx = Math.cos(ang)*hw, dz = Math.sin(ang)*hw;
        const p0=[cx-dx,cy,cz-dz], p1=[cx+dx,cy,cz+dz], p2=[cx+dx,cy+h,cz+dz], p3=[cx-dx,cy+h,cz-dz];
        this.quad(p0,p1,p2,p3, norm([-dz,0.2,dx]), tile, ao);
        this.quad(p1,p0,p3,p2, norm([dz,0.2,-dx]), tile, ao);
      }
    }
  }

  function makeVoxelGrid(S, tileFn, aoFn, offX = 0, offZ = 0) {
    const vox = new Map();
    const k3 = (x, y, z) => (x + 512) * 1048576 + (y + 64) * 1024 + (z + 512);
    return {
      S, vox,
      put(x, y, z, flag) {
        if (y < 0) return;
        const kk = k3(x, y, z);
        if (!vox.has(kk)) vox.set(kk, { x, y, z, tile: tileFn(x/S, y/S, z/S, flag) });
      },
      carve(x, y, z) { vox.delete(k3(x, y, z)); },
      sphere(p, rad, flag, minSr = 0.55) {
        const cx = p[0]*S, cy = p[1]*S, cz = p[2]*S, sr = Math.max(minSr, rad*S);
        for (let x = Math.floor(cx-sr); x <= Math.ceil(cx+sr); x++)
          for (let y = Math.max(0, Math.floor(cy-sr)); y <= Math.ceil(cy+sr); y++)
            for (let z = Math.floor(cz-sr); z <= Math.ceil(cz+sr); z++)
              if (Math.hypot(x-cx, y-cy, z-cz) <= sr) this.put(x, y, z, flag);
      },
      line(a, b, flag) {
        let px = Math.round(a[0]*S), py = Math.max(0, Math.round(a[1]*S)), pz = Math.round(a[2]*S);
        const qx = Math.round(b[0]*S), qy = Math.max(0, Math.round(b[1]*S)), qz = Math.round(b[2]*S);
        this.put(px, py, pz, flag);
        let guard = 240;
        while ((px !== qx || py !== qy || pz !== qz) && guard-- > 0) {
          const dx = Math.abs(qx-px), dy = Math.abs(qy-py), dz = Math.abs(qz-pz);
          if (dx >= dy && dx >= dz) px += Math.sign(qx-px);
          else if (dy >= dx && dy >= dz) py += Math.sign(qy-py);
          else pz += Math.sign(qz-pz);
          this.put(px, py, pz, flag);
        }
      },
      poly(pts, flag, minSr = 0.55) {
        for (let i = 0; i + 1 < pts.length; i++) {
          const a = pts[i], b = pts[i+1];
          if (Math.max(a.r, b.r)*S < 0.72) { this.line(a.p, b.p, flag); continue; }
          const n = Math.max(2, Math.ceil(len(sub(b.p, a.p))*S*1.45));
          for (let s = 0; s <= n; s++) this.sphere(mix3(a.p, b.p, s/n), lerp(a.r, b.r, s/n), flag, minSr);
        }
      },
      emit(mesh) {
        const inv = 1/S;
        const dirs = [[1,0,0,1],[-1,0,0,2],[0,1,0,4],[0,-1,0,8],[0,0,1,16],[0,0,-1,32]];
        for (const c of vox.values()) {
          let mask = 0;
          for (const [dx, dy, dz, bit] of dirs) if (!vox.has(k3(c.x+dx, c.y+dy, c.z+dz))) mask |= bit;
          if (c.y === 0) mask &= ~8;
          if (mask) {
            const wx = c.x*inv + offX, wy = c.y*inv, wz = c.z*inv + offZ;
            mesh.box(wx, wy, wz, wx+inv, wy+inv, wz+inv, c.tile, aoFn([c.x*inv, wy, c.z*inv]), mask);
          }
        }
      }
    };
  }

  // ==================== NEW REMADE FallenBranchBlock + 4 NEW GROUND EAGLE STICKS ====================
  // Exact FallenBranchBlock termite dimensions (BASE 5px, MIDDLE 4px, TIP 3px, eaten 0..3) stamped anywhere in world!
  function stampRemadeFallenBranch(solid, cx, cz, yaw, eaten = 0) {
    const px = 1 / 16;
    const thBase = Math.max(2, 5 - eaten) * px;
    const thMid  = Math.max(2, 4 - eaten) * px;
    const thTip  = Math.max(2, 3 - eaten) * px;
    const woodTile = eaten === 0 ? T.DEAD_SILVER : eaten === 1 ? T.DEAD_PEEL : eaten === 2 ? T.UMB_BARK2 : T.ROTTEN;
    const M = mMul(mT(cx, 0, cz), mRy(yaw));
    const st = (a, b, r0, r1, tile, ao = 0.98, endT = T.WOOD_END, c0 = true, c1 = true) =>
      solid.stick(tPt(M, a), tPt(M, b), r0, r1, tile, ao, endT, c0, c1);

    // BASE block (-1.5 .. -0.5)
    {
      const r = thBase * 0.5;
      st([-1.42, r, -0.08], [-1.10, r*1.04, 0.06], r*1.05, r, woodTile, 0.98, T.WOOD_END, true, false);
      st([-1.10, r*1.04, 0.06], [-0.76, r*0.96, 0.04], r, r*0.92, eaten===0?T.DEAD_PEEL:woodTile, 0.98, T.WOOD_END, false, false);
      st([-0.76, r*0.96, 0.04], [-0.50, thMid*0.5, 0], r*0.92, thMid*0.5, woodTile, 0.98, T.WOOD_END, false, false);
      if (eaten <= 2) {
        st([-1.40, r*1.35, -0.04], [-1.52, r*1.55, -0.10], r*0.42, r*0.14, T.WOOD_END, 1.02);
        st([-1.38, r*0.55, -0.14], [-1.50, r*0.42, -0.16], r*0.36, r*0.12, woodTile, 0.94);
      }
      if (eaten <= 1) {
        const stubR = r * 0.62;
        st([-1.12, r*0.95, 0.06], [-0.94, r*1.45, 0.34], stubR, stubR*0.55, T.UMB_BARK2, 0.98);
        st([-0.96, r*1.35, 0.30], [-0.88, r*1.90, 0.42], stubR*0.45, stubR*0.22, T.DEAD_SILVER, 1.0);
      }
    }
    // MIDDLE block (-0.5 .. +0.5)
    {
      const r = thMid * 0.5;
      st([-0.50, r, 0], [-0.14, r*0.95, -0.10], r, r*0.96, woodTile, 0.98, T.WOOD_END, false, false);
      st([-0.14, r*0.95, -0.10], [0.20, r*1.05, -0.05], r*0.96, r*0.92, eaten<=1?T.DEAD_SILVER:woodTile, 0.98, T.WOOD_END, false, false);
      st([0.20, r*1.05, -0.05], [0.50, thTip*0.5, 0], r*0.92, thTip*0.5, woodTile, 0.98, T.WOOD_END, false, false);
      if (eaten <= 1) {
        st([-0.14, r*0.9, -0.10], [0.10, r*1.25, -0.40], r*0.56, r*0.28, T.BARK_WARM, 0.98);
        if (eaten === 0) {
          st([0.02, r*1.15, -0.28], [0.14, r*2.35, -0.36], 0.30*px, 0.07*px, T.THORN, 1.04);
          st([0.02, r*1.15, -0.28], [-0.08, r*2.10, -0.44], 0.28*px, 0.07*px, T.THORN, 1.04);
        }
      }
    }
    // TIP block (+0.5 .. +1.5)
    {
      const r = thTip * 0.5;
      const p1 = [0.88, r*0.92, 0.08], p2 = [1.28, r*0.72, -0.06];
      st([0.50, r, 0], p1, r, r*0.88, woodTile, 0.98, T.WOOD_END, false, false);
      st(p1, p2, r*0.88, r*0.65, woodTile, 0.98, T.WOOD_END, false, false);
      if (eaten <= 2) st(p2, [1.48, r*0.55, -0.16], r*0.65, r*0.36, T.UMB_BARK2, 0.96, T.WOOD_END, false, true);
      if (eaten <= 1) {
        st(p1, [1.22, r*1.95, 0.34], r*0.68, r*0.30, T.BARK_WARM, 0.98);
        st([1.06, r*1.48, 0.22], [1.34, r*2.45, 0.14], r*0.42, r*0.18, T.UMB_BARK2, 0.98);
        st(p2, [1.44, r*1.10, 0.22], r*0.45, r*0.20, T.DEAD_SILVER, 1.0);
        st(p1, [0.96, r*2.75, -0.08], 0.30*px, 0.06*px, T.THORN, 1.04);
        st(p1, [0.82, r*2.45,  0.26], 0.28*px, 0.06*px, T.THORN, 1.04);
      }
    }
    // Progressive Macrotermes termite ochre mud-casing (eaten=1..3)!
    if (eaten >= 1) {
      for (const [mx, mz, mw, mh, md, minE, mt] of [
        [-1.18,0.04,0.36,thBase*0.72,thBase*1.24,1,T.MUD_CRUST],[-0.22,-0.06,0.34,thMid*0.75,thMid*1.28,1,T.MUD_CRUST],[0.76,0.04,0.28,thTip*0.78,thTip*1.25,1,T.MUD_DRY],
        [-0.86,0.05,0.42,thBase*1.12,thBase*1.34,2,T.MUD_DRY],[-0.48,0,0.38,thMid*1.16,thMid*1.38,2,T.MUD_CRUST],[0.16,-0.04,0.40,thMid*1.18,thMid*1.34,2,T.MUD_DRY],[1.05,0.02,0.36,thTip*1.22,thTip*1.35,2,T.MUD_CRUST],
        [-1.08,0.04,0.46,thBase*1.32,thBase*1.48,3,T.MUD_DRY],[-0.08,-0.08,0.44,thMid*1.34,thMid*1.46,3,T.MUD_DRY],[0.88,0.06,0.38,thTip*1.32,thTip*1.46,3,T.MUD_DRY]
      ]) if (eaten >= minE) solid.xformBox(M, mx-mw*0.5, 0, mz-md*0.5, mx+mw*0.5, mh, mz+md*0.5, mt, 0.96, 1.8);
    }
  }

  function stampGroundEagleStick(solid, foliage, type, ox, oz, yaw) {
    const px = 1 / 16, M = mMul(mT(ox, 0, oz), mRy(yaw));
    const st = (a, b, r0, r1, tile, ao = 0.98) => solid.stick(tPt(M, a), tPt(M, b), r0, r1, tile, ao, T.WOOD_END);
    if (type === 'fork') {
      st([-7*px, 1.3*px, -1.5*px], [-1*px, 1.5*px, 0.5*px], 1.4*px, 1.25*px, T.BARK_WARM, 1.0);
      st([-1*px, 1.5*px, 0.5*px],  [6.5*px, 1.2*px, -1.8*px], 1.25*px, 0.85*px, T.BARK_WARM, 1.0);
      st([-0.5*px, 1.4*px, 0.4*px],[4.8*px, 2.2*px, 5.2*px], 1.05*px, 0.65*px, T.UMB_BARK2, 0.98);
      st([2.4*px, 1.4*px, -0.4*px],[3.2*px, 3.2*px, -2.1*px], 0.32*px, 0.08*px, T.THORN, 1.04);
      st([2.4*px, 1.4*px, -0.4*px],[1.4*px, 2.8*px, -2.4*px], 0.30*px, 0.08*px, T.THORN, 1.04);
    } else if (type === 'thorn') {
      const pts = [[-6.8*px,1*px,2.2*px],[-2.4*px,1.2*px,-1.4*px],[2.2*px,1.6*px,1.8*px],[6.6*px,1*px,-1.2*px]];
      for (let i=0; i<3; i++) st(pts[i], pts[i+1], (1.05-i*0.18)*px, (0.88-i*0.18)*px, T.UMB_BARK2, 0.98);
      for (let i=0; i<2; i++) {
        const n = pts[i+1], s = i===0 ? -1 : 1;
        st(n, [n[0]+0.8*px, n[1]+2.6*px, n[2]+s*2.4*px], 0.32*px, 0.07*px, T.THORN, 1.05);
        st(n, [n[0]-1.4*px, n[1]+2.1*px, n[2]+s*2.2*px], 0.30*px, 0.07*px, T.THORN, 1.05);
      }
    } else if (type === 'green') {
      st([-5.8*px, 0.9*px, 0.5*px], [0.2*px, 1.3*px, -0.4*px], 0.85*px, 0.65*px, T.BARK_WARM, 0.98);
      st([0.2*px, 1.3*px, -0.4*px], [5.6*px, 1.6*px, 1.2*px],  0.65*px, 0.38*px, T.BARK_WARM, 0.98);
      st([-0.6*px, 1.2*px, -0.2*px],[3.8*px, 1.8*px, -4.4*px], 0.55*px, 0.32*px, T.BARK_WARM, 0.98);
      foliage.leafCard(tPt(M, [4.2*px, 1.8*px, 0.9*px]),  tNrm(M, [0.9,0.2,0.3]),  5.5*px, 7.0*px, T.LEAF_FRESH, 1.02);
      foliage.leafCard(tPt(M, [2.8*px, 1.9*px, -3.2*px]), tNrm(M, [0.6,0.2,-0.8]), 5.0*px, 6.2*px, T.LEAF_FRESH, 1.00);
    } else {
      st([-6.2*px, 0.9*px, -3.6*px], [5.8*px, 0.9*px, 2.4*px], 0.95*px, 0.65*px, T.DEAD_SILVER, 1.00);
      st([-3.8*px, 2.0*px,  4.8*px], [4.6*px, 1.1*px,-4.2*px], 0.85*px, 0.58*px, T.BARK_WARM,   0.98);
      st([-5.5*px, 0.7*px,  3.2*px], [1.2*px, 0.8*px, 5.8*px], 0.65*px, 0.42*px, T.UMB_BARK2,   0.95);
    }
  }

  // ==================== COZY MARTIAL EAGLE EYRIE + STYLE A EGG + BABY CHICK IN THE CROWN! ====================
  function stampCozyEyrie(solid, foliage, pos) {
    const [ox, oy, oz] = pos;
    const r = mulberry32(4219);
    const outerRTop = 1.32, innerRCup = 0.76, cupFloorY = oy + 0.78, nestTopY = oy + 1.14, nestBaseY = oy - 0.14;
    for (let i = 0; i < 6; i++) {
      const f = i/5, y = lerp(nestBaseY+0.06, cupFloorY+0.02, f), rad = lerp(outerRTop*0.44, outerRTop*0.86, Math.pow(f,0.65));
      for (let s = 0; s < 9; s++) {
        const a0 = (s/9)*Math.PI*2+i*0.31, a1 = ((s+1.35)/9)*Math.PI*2+i*0.31;
        solid.stick([ox+Math.cos(a0)*rad,y,oz+Math.sin(a0)*rad],[ox+Math.cos(a1)*rad,y+0.03,oz+Math.sin(a1)*rad],0.11,0.10,s%2===0?T.UMB_BARK2:T.BARK_WARM,lerp(0.68,0.88,f));
      }
    }
    for (let layer = 0; layer < 14; layer++) {
      const f = layer/13, y = lerp(nestBaseY, nestTopY, f), lipRound = f>0.82?(1-(f-0.82)*0.45):1;
      const ringR = lerp(outerRTop*0.48, outerRTop*0.96, Math.pow(f,0.58))*lipRound, count = Math.round(lerp(8,14,f));
      for (let k = 0; k < count; k++) {
        const ang = (k/count)*Math.PI*2 + layer*0.41 + (r()-0.5)*0.25, chordHalf = ringR*(f>0.7?(0.48+r()*0.26):(0.60+r()*0.32));
        const radial = lerp(innerRCup*0.92, ringR, f>0.72?(0.55+r()*0.45):(0.35+r()*0.65));
        const cx = ox+Math.cos(ang)*radial, cz = oz+Math.sin(ang)*radial, tx = -Math.sin(ang), tz = Math.cos(ang), tiltY = (r()-0.5)*(f>0.75?0.10:0.16);
        const thick = lerp(0.072,0.044,f)*(0.85+r()*0.35), tile = r()<0.44?T.UMB_BARK2:r()<0.82?T.BARK_WARM:T.DEAD_SILVER;
        solid.stick([cx-tx*chordHalf,y-tiltY,cz-tz*chordHalf],[cx+tx*chordHalf,y+tiltY,cz+tz*chordHalf],thick,thick*0.78,tile,lerp(0.70,1.02,f),T.WOOD_END);
      }
    }
    // Golden braided grass cup + fresh green sprigs
    for (let gr = 0; gr < 4; gr++) {
      const gf = gr/3, rad = lerp(0.16, innerRCup*0.96, gf), y = cupFloorY + Math.pow(gf,1.7)*(nestTopY-cupFloorY-0.06), segs = Math.max(8, Math.round(rad*16));
      for (let s = 0; s < segs; s++) {
        const a0=(s/segs)*Math.PI*2+gr*0.4, a1=((s+1.5)/segs)*Math.PI*2+gr*0.4;
        solid.stick([ox+Math.cos(a0)*rad,y,oz+Math.sin(a0)*rad],[ox+Math.cos(a1)*rad,y,oz+Math.sin(a1)*rad],0.055,0.048,(s+gr)%3===0?T.STRAW_DEEP:T.STRAW_WARM,lerp(0.88,1.02,gf));
      }
    }
    for (let s = 0; s < 22; s++) {
      const a=(s/22)*Math.PI*2+(r()-0.5)*0.25, dist=lerp(innerRCup*0.70,innerRCup*1.16,r());
      const yOff = lerp(0.08, nestTopY-cupFloorY+0.04, clamp((dist-innerRCup*0.65)/(innerRCup*0.52),0,1));
      foliage.leafCard([ox+Math.cos(a)*dist,cupFloorY+yOff,oz+Math.sin(a)*dist],[Math.cos(a+0.55),0.18,Math.sin(a+0.55)],0.34,0.46,T.LEAF_FRESH,1.00);
    }
    // Locked-in Style A Egg nestled in the straw!
    const epx = 1 / 16;
    const EM = mMul(mT(ox - 0.24, cupFloorY + 0.04, oz + 0.14), mMul(mRy(0.45), mRz(deg(28))));
    for (const [hw, y0, y1, tile] of [[2.1*epx,0,1*epx,T.EGG_CAP],[2.7*epx,1*epx,3.1*epx,T.EGG_CAP],[2.4*epx,3.1*epx,4.9*epx,T.EGG_BASE],[1.8*epx,4.9*epx,6.1*epx,T.EGG_BASE],[1.1*epx,6.1*epx,6.9*epx,T.EGG_BASE]])
      solid.xformBox(EM, -hw, y0, -hw, hw, y1, hw, tile, 1.02, 2.4);
    // Cute Snowy-White Stage 1 Downy Hatchling peeking up from the cozy cup!
    const cpx = 1 / 32, CM = mMul(mT(ox + 0.14, cupFloorY + 0.05, oz - 0.04), mRy(-Math.PI * 0.56));
    solid.xformBox(CM, -4.0*cpx, 0.8*cpx, -4.0*cpx, 4.0*cpx, 7.6*cpx, 4.0*cpx, T.DOWN_CREAM, 1.02, 3.0);
    solid.xformBox(CM, -3.1*cpx, 7.4*cpx, -3.6*cpx, 3.1*cpx, 13.0*cpx, 2.6*cpx, T.DOWN_SNOW, 1.05, 3.0);
    solid.xformBox(CM, -1.0*cpx, 9.2*cpx, -6.2*cpx, 1.0*cpx, 10.8*cpx, -3.4*cpx, T.CHICK_BEAK, 1.00, 3.0);
    solid.xformBox(CM, -3.3*cpx, 9.6*cpx, -2.9*cpx, -2.7*cpx, 11.2*cpx, -1.3*cpx, T.CHICK_EYE, 1.05, 3.0);
    solid.xformBox(CM,  2.7*cpx, 9.6*cpx, -2.9*cpx,  3.3*cpx, 11.2*cpx, -1.3*cpx, T.CHICK_EYE, 1.05, 3.0);

    return { pos: [ox + outerRTop * 0.72, nestTopY - 0.02, oz + 0.22], yaw: Math.PI * 0.56, center: [ox, nestTopY + 0.1, oz] };
  }

  // ==================== REAL IN-GAME MARTIAL EAGLE EVALUATOR ====================
  const EAGLE_BUNDLE = window.__EAGLE_BUNDLE__;
  let eagleBoneMap = null, eagleClip = null;
  if (EAGLE_BUNDLE) {
    eagleBoneMap = Object.fromEntries(EAGLE_BUNDLE.bones.map(b => [b.name, b]));
    eagleClip = { length: EAGLE_BUNDLE.clip.length, bones: {} };
    for (const [bn, chs] of Object.entries(EAGLE_BUNDLE.clip.bones)) {
      eagleClip.bones[bn] = {};
      for (const [k, keys] of Object.entries(chs)) eagleClip.bones[bn][k] = Object.entries(keys).map(([t,v])=>[parseFloat(t),v]).sort((a,b)=>a[0]-b[0]);
    }
  }
  function sampleTrack(list, t) {
    if (!list || !list.length) return null;
    if (t <= list[0][0]) return list[0][1];
    for (let i = 1; i < list.length; i++) if (t <= list[i][0]) {
      const [t0, a] = list[i-1], [t1, b] = list[i], f = (t - t0)/Math.max(1e-5, t1-t0);
      return [a[0]+(b[0]-a[0])*f, a[1]+(b[1]-a[1])*f, a[2]+(b[2]-a[2])*f];
    }
    return list[list.length - 1][1];
  }
  function buildAdultEagle(t, worldPos, yawRad) {
    const mb = new MeshBuf(); if (!EAGLE_BUNDLE) return mb;
    const tw = EAGLE_BUNDLE.tw, th = EAGLE_BUNDLE.th, pxScale = 0.52 / 16.0;
    const rootMat = mMul(mT(worldPos[0], worldPos[1], worldPos[2]), mMul(mRy(yawRad), mS(pxScale, pxScale, pxScale)));
    const ct = t % eagleClip.length, world = {};
    function evalBone(name) {
      if (world[name]) return world[name];
      const b = eagleBoneMap[name], pm = b.parent ? evalBone(b.parent) : rootMat, pp = b.parent ? eagleBoneMap[b.parent].pivot : [0,0,0];
      const ch = eagleClip.bones[name] || {}, ar = sampleTrack(ch.rotation, ct)||[0,0,0], ap = sampleTrack(ch.position, ct)||[0,0,0], as = sampleTrack(ch.scale, ct)||[1,1,1];
      const br = b.rotation || [0,0,0], loc = [b.pivot[0]-pp[0]-ap[0], b.pivot[1]-pp[1]+ap[1], b.pivot[2]-pp[2]+ap[2]];
      return (world[name] = mMul(pm, mMul(mT(loc[0],loc[1],loc[2]), mMul(mBedrockRot([br[0]+ar[0],br[1]+ar[1],br[2]+ar[2]]), mS(as[0],as[1],as[2])))));
    }
    const FACE_DEFS = [
      { key: 'east',  n: [ 1,0,0], c: (x0,y0,z0,x1,y1,z1) => [[x1,y1,z1],[x1,y1,z0],[x1,y0,z1],[x1,y0,z0]] },
      { key: 'west',  n: [-1,0,0], c: (x0,y0,z0,x1,y1,z1) => [[x0,y1,z0],[x0,y1,z1],[x0,y0,z0],[x0,y0,z1]] },
      { key: 'up',    n: [0, 1,0], c: (x0,y0,z0,x1,y1,z1) => [[x0,y1,z0],[x1,y1,z0],[x0,y1,z1],[x1,y1,z1]] },
      { key: 'down',  n: [0,-1,0], c: (x0,y0,z0,x1,y1,z1) => [[x0,y0,z1],[x1,y0,z1],[x0,y0,z0],[x1,y0,z0]] },
      { key: 'south', n: [0,0, 1], c: (x0,y0,z0,x1,y1,z1) => [[x0,y1,z1],[x1,y1,z1],[x0,y0,z1],[x1,y0,z1]] },
      { key: 'north', n: [0,0,-1], c: (x0,y0,z0,x1,y1,z1) => [[x1,y1,z0],[x0,y1,z0],[x1,y0,z0],[x0,y0,z0]] }
    ];
    for (const b of EAGLE_BUNDLE.bones) {
      const M = evalBone(b.name); if (Math.hypot(M[0],M[1],M[2]) < 1e-6) continue;
      for (const c of (b.cubes || [])) {
        let cm; const cx = c.origin[0]+c.size[0]*0.5, cy = c.origin[1]+c.size[1]*0.5, cz = c.origin[2]+c.size[2]*0.5;
        if (c.rotation && c.rotation.some(v => Math.abs(v) > 1e-6)) {
          const cp = c.pivot || [0,0,0];
          cm = mMul(M, mMul(mT(cp[0]-b.pivot[0], cp[1]-b.pivot[1], cp[2]-b.pivot[2]), mMul(mBedrockRot(c.rotation), mT(cx-cp[0], cy-cp[1], cz-cp[2]))));
        } else cm = mMul(M, mT(cx-b.pivot[0], cy-b.pivot[1], cz-b.pivot[2]));
        const hx = Math.max(c.size[0],0.02)*0.5, hy = Math.max(c.size[1],0.02)*0.5, hz = Math.max(c.size[2],0.02)*0.5;
        for (const fd of FACE_DEFS) {
          const uvf = c.uv && c.uv[fd.key]; if (!uvf) continue;
          const [u0, v0] = uvf.uv, [uw, uh] = uvf.uv_size;
          const pts = fd.c(-hx,-hy,-hz,hx,hy,hz).map(p => tPt(cm, p));
          mb.rawQuad(pts[0], pts[1], pts[2], pts[3], tNrm(cm, fd.n), u0/tw, v0/th, (u0+uw)/tw, (v0+uh)/th, 1.0);
        }
      }
    }
    return mb;
  }

  function slicePoly(pts, limitDist, thickScale, oldAmt) {
    const out = [];
    for (let i = 0; i < pts.length; i++) {
      const cur = pts[i];
      const agedP = (p) => {
        if (oldAmt <= 0) return p;
        const h = Math.hypot(p[0], p[2]), scaleOut = h > 2.0 ? (1 + 0.08 * oldAmt) : 1;
        return [p[0]*scaleOut, p[1] + 0.9*oldAmt*clamp(p[1]/14, 0, 1), p[2]*scaleOut];
      };
      if (cur.dist <= limitDist) out.push({ p: agedP(cur.p), r: Math.max(0.06, cur.r*thickScale + 0.16*oldAmt) });
      else if (i > 0 && pts[i-1].dist < limitDist) {
        const prev = pts[i-1], f = clamp((limitDist - prev.dist)/Math.max(1e-5, cur.dist - prev.dist), 0, 1);
        out.push({ p: agedP(mix3(prev.p, cur.p, f)), r: Math.max(0.06, lerp(prev.r, cur.r, f)*thickScale + 0.16*oldAmt) });
        break;
      } else break;
    }
    return out;
  }

  function stampTree(skel, stage, opts, wood, leaves, extras, offX = 0, offZ = 0) {
    const isUmb = skel.isUmb;
    const barkTiles = isUmb ? [T.UMB_BARK0, T.UMB_BARK1, T.UMB_BARK2, T.UMB_TWIG] : [T.CAM_BARK0, T.CAM_BARK1, T.CAM_BARK2, T.CAM_TWIG];
    const leafTiles = isUmb ? [T.UMB_LEAF0, T.UMB_LEAF1, T.UMB_LEAF2, T.UMB_FRINGE, T.UMB_WISP] : [T.CAM_LEAF0, T.CAM_LEAF1, T.CAM_LEAF2, T.CAM_FRINGE, T.CAM_WISP];

    const STAGE_CFG = {
      seedling: { age: 0.04, living: true,  dead: false, old: 0.0 },
      sapling:  { age: 0.24, living: true,  dead: false, old: 0.0 },
      young:    { age: 0.50, living: true,  dead: false, old: 0.0 },
      mature:   { age: 0.78, living: true,  dead: false, old: 0.0 },
      grown:    { age: 1.00, living: true,  dead: false, old: 0.0 },
      ancient:  { age: 1.25, living: true,  dead: false, old: 1.0 },
      snag:     { age: 1.00, living: false, dead: true,  old: 0.2 },
      shed:     { age: 1.00, living: false, dead: true,  old: 0.2 },
      fallen:   { age: 1.00, living: false, dead: true,  old: 0.3 }
    };
    const cfg = STAGE_CFG[stage];
    const g = clamp(cfg.age, 0, 1), old = cfg.old, k = Math.pow(g, 1.35);
    const reachLimit = cfg.age >= 1 ? skel.maxReach + 5 : skel.maxReach * k;
    const thickScale = lerp(0.24, 1.0, Math.pow(g, 0.72));

    function tileFor(x, y, z, flag) {
      if (flag === 'rotten') return T.ROTTEN;
      if (flag === 'frass')  return T.FRASS;
      if (flag === 'dead')   return vnoise3(x/2.0, y/2.4, z/2.0, skel.seedNum*31 + 7) < 0.36 ? T.DEAD_PEEL : T.DEAD_SILVER;
      if (flag === 'thin')   return barkTiles[3];
      const n = vnoise3(x/2.2, y/2.6, z/2.2, skel.seedNum*17 + 3);
      // Only use the pale greyish bark tile (barkTiles[1]) on Ancient trees;
      // all stages before Ancient use only the natural bark tones the rest of the tree is built from!
      if (stage === 'ancient') {
        return n > 0.64 ? barkTiles[2] : n < 0.34 ? barkTiles[1] : barkTiles[0];
      }
      return n > 0.56 ? barkTiles[2] : barkTiles[0];
    }
    function woodAO(p) {
      if (!cfg.living || !opts.showCanopy) return lerp(0.88, 1.0, clamp(p[1]/5.0, 0, 1));
      const d = Math.hypot(p[0], p[2]), under = skel.canopyUnder(d) * Math.max(0.45, k);
      const distBelow = under - p[1];
      if (d < skel.crownR*Math.max(0.3, k) && distBelow > -2.5 && distBelow < 7.0)
        return lerp(0.98, 0.70, clamp(1 - Math.abs(distBelow - 0.5)/6.2, 0, 1) * 0.85);
      return lerp(0.88, 1.0, clamp(p[1]/5.0, 0, 1));
    }

    if (stage === 'seedling') {
      const g5 = makeVoxelGrid(5, tileFor, woodAO, offX, offZ);
      g5.line([0,0,0],[0.08,0.85,0.05],'thin'); g5.line([0.04,0.45,0.02],[0.35,0.72,0.25],'thin'); g5.line([0.04,0.55,0.02],[-0.32,0.82,-0.18],'thin');
      g5.emit(wood);
      leaves.crossPlane(offX+0.18, 0.55, offZ+0.14, 0.62, 0.52, leafTiles[0], 1.0, 0.4);
      leaves.crossPlane(offX-0.18, 0.62, offZ-0.10, 0.58, 0.48, leafTiles[1], 0.96, 1.3);
      leaves.crossPlane(offX+0.04, 0.72, offZ+0.02, 0.55, 0.45, leafTiles[0], 1.02, 2.2);
      return;
    }

    if (stage === 'fallen') {
      const S = isUmb ? 3 : 2;
      const gW = makeVoxelGrid(S, tileFor, woodAO, offX, offZ);
      const r0 = skel.trunkRBase * 0.95, stumpH = 3.2;
      for (const tp of skel.trunkPts) { if (tp.p[1] > stumpH + 0.8) break; gW.sphere(tp.p, tp.r*1.04, 'dead'); }
      for (const rt of skel.roots) gW.poly(rt.pts, 'dead');
      for (let y = 0; y <= Math.ceil((stumpH+1)*S); y++) {
        const wy = y / S;
        for (let x = -Math.ceil(r0*S); x <= Math.ceil(r0*S); x++) for (let z = -Math.ceil(r0*S); z <= Math.ceil(r0*S); z++) {
          const d = Math.hypot(x/S, z/S);
          if (wy > stumpH - 0.3 + 0.7*Math.cos(Math.atan2(z,x)*2 + skel.seedNum)) gW.carve(x,y,z);
          else if (d < r0*0.48) { if (wy < 0.45) gW.put(x,y,z,'frass'); else gW.carve(x,y,z); }
          else if (d < r0*0.64) { const cell = gW.vox.get((x+512)*1048576+(y+64)*1024+(z+512)); if (cell) cell.tile = T.ROTTEN; }
        }
      }
      const fa = skel.fallAz, fx = Math.cos(fa), fz = Math.sin(fa), logStart = 3.2, logLen = Math.max(7.5, skel.forkY * 1.15), logRad = skel.trunkRFork * 1.02;
      for (let s = 0; s <= Math.ceil(logLen*S*1.3); s++) {
        const dA = logStart + (s/(logLen*S*1.3))*logLen;
        gW.sphere([fx*dA, logRad*0.85, fz*dA], logRad, 'dead');
      }
      for (let s = 0; s <= Math.ceil((logLen+1)*S*1.4); s++) {
        const dA = logStart - 0.4 + (s/((logLen+1)*S*1.4))*(logLen+0.8), hr = logRad*0.46;
        for (let dx=-Math.ceil(hr*S); dx<=Math.ceil(hr*S); dx++) for (let dy=-Math.ceil(hr*S); dy<=Math.ceil(hr*S); dy++) for (let dz=-Math.ceil(hr*S); dz<=Math.ceil(hr*S); dz++)
          if (Math.hypot(dx,dy,dz)<=hr*S) gW.carve(Math.round(fx*dA*S)+dx, Math.round(logRad*0.88*S)+dy, Math.round(fz*dA*S)+dz);
      }
      const tipX = fx*(logStart+logLen), tipZ = fz*(logStart+logLen);
      for (let b = 0; b < 3; b++) {
        const ba = fa + (b-1)*0.72, bl = 3.5 + (b%2)*1.6;
        gW.poly([{ p:[tipX, logRad*0.9, tipZ], r:0.62 }, { p:[tipX+Math.cos(ba)*bl, b===1?2.4:0.7, tipZ+Math.sin(ba)*bl], r:0.34 }], 'dead');
      }
      gW.emit(wood);
      return;
    }

    const grids = isUmb
      ? { core: makeVoxelGrid(3, tileFor, woodAO, offX, offZ), l1: null, l2: null, l3: null }
      : {
          core: makeVoxelGrid(1, tileFor, woodAO, offX, offZ),
          l1:   makeVoxelGrid(2, tileFor, woodAO, offX, offZ),
          l2:   makeVoxelGrid(3, tileFor, woodAO, offX, offZ),
          l3:   makeVoxelGrid(5, tileFor, woodAO, offX, offZ)
        };
    if (isUmb) { grids.l1 = grids.core; grids.l2 = grids.core; grids.l3 = grids.core; }

    const trunkSlice = slicePoly(skel.trunkPts, Math.min(reachLimit, skel.trunkLen + 0.5), thickScale, old);
    const trunkFlag = cfg.dead ? 'dead' : 'live', flutes = isUmb ? 4 : 5;

    if (trunkSlice.length >= 2) {
      for (let i = 0; i + 1 < trunkSlice.length; i++) {
        const a = trunkSlice[i], b = trunkSlice[i + 1], steps = isUmb ? 8 : 5;
        for (let s = 0; s <= steps; s++) {
          const f = s / steps, p = mix3(a.p, b.p, f), rad = lerp(a.r, b.r, f);
          if (isUmb) {
            grids.core.sphere(p, rad*0.92, trunkFlag);
            if (g >= 0.35) for (let fl = 0; fl < flutes; fl++) {
              const ang = (fl/flutes)*Math.PI*2 + p[1]*skel.twistRate*0.9;
              grids.core.sphere([p[0]+Math.cos(ang)*rad*0.55, p[1], p[2]+Math.sin(ang)*rad*0.55], rad*0.48, trunkFlag);
            }
          } else {
            if (rad >= 0.65) grids.core.sphere([p[0]-0.5, p[1], p[2]-0.5], Math.max(0.65, rad*0.86), trunkFlag, 0.5);
            else grids.l1.sphere(p, Math.max(0.28, rad), trunkFlag, 0.5);
            if (g >= 0.35) for (let fl = 0; fl < flutes; fl++) {
              const ang = (fl/flutes)*Math.PI*2 + p[1]*skel.twistRate*0.88;
              grids.l1.sphere([p[0]+Math.cos(ang)*rad*0.72, p[1], p[2]+Math.sin(ang)*rad*0.72], rad*0.42, trunkFlag, 0.5);
            }
          }
        }
      }
    }

    if (g >= 0.35) {
      const rootF = clamp((g - 0.30)/0.65, 0.25, 1.15);
      for (const rt of skel.roots)
        grids.l1.poly(rt.pts.map(pt => ({ p: [pt.p[0]*rootF, pt.p[1], pt.p[2]*rootF], r: pt.r*thickScale + 0.12*old })), trunkFlag, 0.52);
    }

    const activePads = [];
    if (cfg.living && reachLimit <= skel.trunkLen + 1.5 && trunkSlice.length >= 2) {
      const tip = trunkSlice[trunkSlice.length-1].p, baseP = trunkSlice[Math.max(0, trunkSlice.length-3)].p, rc = isUmb ? 2.8 : 2.5;
      for (let b = 0; b < 4; b++) {
        const ba = b*Math.PI*0.5 + skel.seedNum;
        const endP = [tip[0]+Math.cos(ba)*rc*0.85, tip[1]+0.65, tip[2]+Math.sin(ba)*rc*0.85];
        grids.l2.poly([{ p: baseP, r: 0.16 }, { p: endP, r: 0.08 }], 'thin', 0.48);
        activePads.push({ p: [endP[0], endP[1]-0.3, endP[2]], r: 2.1, h: isUmb ? 1.2 : 1.8, tierOffset: 0 });
      }
      activePads.push({ p: [tip[0], tip[1]-0.1, tip[2]], r: rc, h: isUmb ? 1.5 : 2.3, tierOffset: 0 });
    }

    for (const br of skel.branches) {
      const ancientDead = stage === 'ancient' && br.primaryId === 0;
      const isDeadBr = cfg.dead || ancientDead;
      if (stage === 'snag' && br.level === 4) continue;
      if (stage === 'shed' && br.level >= 3) continue;
      if (ancientDead && br.level === 4) continue;

      let lim = reachLimit;
      if (stage === 'shed') {
        if (br.level === 1) lim = lerp(br.startDist, br.endDist, br.brkFrac + 0.25);
        else if (br.level === 2) { if (br.primaryId % 2 === 0) continue; lim = lerp(br.startDist, br.endDist, br.brkFrac); }
      } else if (stage === 'snag' && br.level === 3) lim = lerp(br.startDist, br.endDist, 0.62);
      else if (ancientDead && br.level === 3) lim = lerp(br.startDist, br.endDist, 0.55);

      const sliced = slicePoly(br.pts, lim, thickScale, old);
      if (sliced.length < 2) continue;

      const targetGrid = br.level === 1 ? grids.l1 : br.level === 2 ? grids.l2 : grids.l3;
      targetGrid.poly(sliced, isDeadBr ? 'dead' : (br.level >= 3 ? 'thin' : 'live'), br.level >= 3 ? 0.48 : 0.52);

      if (cfg.living && !isDeadBr && reachLimit < br.endDist + 1.5 && br.level <= 2) {
        const tip = sliced[sliced.length-1].p;
        activePads.push({ p: [tip[0], tip[1]-0.2, tip[2]], r: lerp(2.2, 4.2, k), h: isUmb ? 1.7 : 2.5, tierOffset: 0 });
      }
    }

    for (const gObj of new Set([grids.core, grids.l1, grids.l2, grids.l3])) gObj.emit(wood);

    if (cfg.living && opts.showCanopy) {
      for (const pad of skel.pads) {
        if (stage === 'ancient' && pad.primaryId === 0) continue;
        if (pad.dist <= reachLimit + 1.2) {
          const sc = old > 0 ? (1 + 0.08*old) : 1;
          activePads.push({ p: [pad.p[0]*sc, pad.p[1]+0.9*old, pad.p[2]*sc], r: pad.r*lerp(0.65,1.0,k)*(1+0.06*old), h: pad.h*lerp(0.75,1.0,k), tierOffset: pad.tierOffset });
        }
      }
      const stepY = isUmb ? 1.0 : 0.5;
      const leafMap = new Map(), key = (x, y, z) => `${x},${y},${z}`;
      const ns = skel.seedNum*37 + (isUmb ? 11 : 73), effCrownR = skel.crownR * (1 + 0.09*old);

      for (const pad of activePads) {
        const y0 = Math.round(pad.p[1]/stepY)*stepY, span = Math.ceil(pad.r*1.25);
        for (let x = Math.floor(pad.p[0]-span); x <= Math.ceil(pad.p[0]+span); x++) {
          for (let z = Math.floor(pad.p[2]-span); z <= Math.ceil(pad.p[2]+span); z++) {
            const hd = Math.hypot(x, z);
            if (hd > effCrownR*(0.96 + 0.08*hash3(x,1,z,ns+9))) continue;
            const dx = x - pad.p[0], dz = z - pad.p[2], d = Math.hypot(dx, dz), th = Math.atan2(dz, dx);
            const edge = pad.r*(0.76 + 0.44*vnoise3(Math.cos(th)*1.4 + pad.p[0]*0.27, 0.5, Math.sin(th)*1.4 + pad.p[2]*0.27, ns+3));
            if (d > edge) continue;
            const q = d/edge, lump = 0.62 + 0.72*vnoise3(x/2.6+11.3, y0*0.25, z/2.6-7.1, ns+5), rim = d > edge - 1.45;
            if (rim && hash3(x, Math.round(y0*2), z, ns+6) < (isUmb ? 0.24 : 0.16)) continue;
            const topH = Math.max(0, Math.round((pad.h*Math.sqrt(Math.max(0, 1-q*q))*lump)/stepY));
            const maxY = Math.round(((g >= 0.75 ? skel.canopyTop(hd)+0.9*old : y0+pad.h+1) + pad.tierOffset*0.55 + (hash3(x,2,z,ns+8)<0.28?stepY:0))/stepY);
            const fromDy = rim && hash3(x, Math.round(y0*2), z, ns+7) < 0.45 ? 1 : 0;
            for (let dy = fromDy; dy <= topH; dy++) {
              const yi = Math.round(y0/stepY) + dy;
              if (yi > maxY || yi*stepY < 1.5) continue;
              if (isUmb && dy === 0 && !rim && hash3(x, yi, z, ns+14) < 0.10) continue;
              const kk = key(x, yi, z);
              if (!leafMap.has(kk)) leafMap.set(kk, { x, yi, z, rim: rim && dy === topH });
            }
          }
        }
      }

      const dirs = [[1,0,0,1],[-1,0,0,2],[0,1,0,4],[0,-1,0,8],[0,0,1,16],[0,0,-1,32]];
      for (const lf of leafMap.values()) {
        const hasUp = leafMap.has(key(lf.x, lf.yi+1, lf.z)), hasDn = leafMap.has(key(lf.x, lf.yi-1, lf.z));
        const bn = vnoise3(lf.x/3.2, lf.yi*0.5, lf.z/3.2, ns+41);
        const toneTile = !hasUp ? (bn > 0.42 ? leafTiles[0] : leafTiles[1]) : !hasDn ? (bn < 0.62 ? leafTiles[2] : leafTiles[1]) : leafTiles[1];
        const ao = !hasUp ? lerp(0.95, 1.01, bn) : !hasDn ? lerp(0.80, 0.87, bn) : 0.90;
        const wy = lf.yi * stepY, wx = lf.x + offX, wz = lf.z + offZ;

        if (lf.rim && !hasUp && !hasDn && isUmb) {
          leaves.box(wx-0.5, wy+0.15, wz-0.5, wx+0.5, wy+0.65, wz+0.5, leafTiles[3], 0.96, 63);
        } else {
          let mask = 0;
          for (const [dx, dy, dz, bit] of dirs) if (!leafMap.has(key(lf.x+dx, lf.yi+dy, lf.z+dz))) mask |= bit;
          if (!hasUp) mask |= 4; if (!hasDn) mask |= 8;
          if (mask) leaves.box(wx-0.5, wy, wz-0.5, wx+0.5, wy+stepY, wz+0.5, toneTile, ao, mask);
        }

        if (!hasDn) {
          const hd = Math.hypot(lf.x, lf.z);
          if (hash3(lf.x, lf.yi, lf.z, ns+33) < (hd > effCrownR*0.55*Math.max(0.4, k) ? (isUmb?0.24:0.19) : 0.05))
            leaves.crossPlane(wx, wy - 0.85, wz, 0.92, 0.90, leafTiles[4], 0.84, hash3(lf.x, 7, lf.z, ns)*Math.PI);
        }
      }
    }

    if (cfg.living && opts.showDetails) {
      const sc = old > 0 ? (1 + 0.08*old) : 1;
      for (const th of skel.thorns) {
        if (th.dist > reachLimit || (stage === 'ancient' && th.primaryId === 0)) continue;
        const bp = [th.p[0]*sc + offX, th.p[1]+0.9*old, th.p[2]*sc + offZ];
        extras.taperedBeam(bp, th.r, add(bp, mul(th.d, th.len)), th.r*0.18, T.THORN, 1.0, 1.04, true);
      }
      if (!isUmb && g >= 0.72) for (const pd of skel.pods) {
        if (pd.dist > reachLimit || (stage === 'ancient' && pd.primaryId === 0)) continue;
        const c = Math.cos(pd.yaw), s = Math.sin(pd.yaw);
        const p0 = [pd.p[0]*sc + offX, pd.p[1]+0.9*old, pd.p[2]*sc + offZ];
        const p1 = [p0[0]+c*0.16, p0[1]-0.26, p0[2]+s*0.16], p2 = [p0[0]+c*0.42, p0[1]-0.36, p0[2]+s*0.42], p3 = [p0[0]+c*0.56, p0[1]-0.20, p0[2]+s*0.56];
        extras.taperedBeam(p0, 0.08, p1, 0.15, T.POD, 0.84, 0.87, false);
        extras.taperedBeam(p1, 0.15, p2, 0.14, T.POD, 0.87, 0.90, false);
        extras.taperedBeam(p2, 0.14, p3, 0.07, T.POD, 0.90, 0.92, true);
      }
    }
  }

  // Scatter our NEW remade FallenBranchBlock multi-block logs & 4 new ground eagle sticks beneath each tree!
  function scatterNewBranchesUnderTree(extras, leaves, ox, oz, crownR, seedSalt, isDense) {
    const r = mulberry32(seedSalt);
    let branchCount = 0;
    // Always place 1 clean showcase cluster right on the front-right side (+Z/+X) for easy close-up inspection!
    const showcaseYaws = [0.22, -0.58, 1.15, 2.30];
    const nBranches = isDense ? 6 : 4;
    for (let i = 0; i < nBranches; i++) {
      let bx, bz, yaw, eaten;
      if (i === 0) { bx = ox + 3.2; bz = oz + 4.8; yaw = 0.28; eaten = 0; }      // Fresh weathered branch
      else if (i === 1) { bx = ox - 2.6; bz = oz + 5.6; yaw = -0.45; eaten = 2; } // Half-cased by Macrotermes mud!
      else if (i === 2) { bx = ox + 5.8; bz = oz + 1.8; yaw = 1.25; eaten = 1; }  // Lightly mud-crusted
      else {
        const ang = (i / nBranches) * Math.PI * 2 + r() * 0.8;
        const rad = lerp(4.2, Math.min(13.5, crownR * 0.72), r());
        bx = ox + Math.cos(ang) * rad;
        bz = oz + Math.sin(ang) * rad;
        yaw = r() * Math.PI * 2;
        eaten = i % 4;
      }
      stampRemadeFallenBranch(extras, bx, bz, yaw, eaten);
      branchCount++;
    }

    // Scatter all 4 new ground eagle nest-building sticks right near the branches!
    const stickTypes = ['fork', 'thorn', 'green', 'scatter'];
    const showcaseSticks = [
      [ox + 1.4, oz + 5.8, 0.4,  'fork'],
      [ox + 4.4, oz + 6.3, -0.3, 'thorn'],
      [ox - 0.6, oz + 6.4, 0.8,  'green'],
      [ox + 2.6, oz + 7.2, 1.4,  'scatter']
    ];
    for (const [sx, sz, syaw, stype] of showcaseSticks) {
      stampGroundEagleStick(extras, leaves, stype, sx, sz, syaw);
    }
    const extraSticks = isDense ? 10 : 6;
    for (let k = 0; k < extraSticks; k++) {
      const ang = r() * Math.PI * 2, rad = lerp(3.4, Math.min(14.5, crownR * 0.80), r());
      stampGroundEagleStick(extras, leaves, stickTypes[k % 4], ox + Math.cos(ang)*rad, oz + Math.sin(ang)*rad, r()*Math.PI*2);
    }
    return { branchCount, stickCount: 4 + extraSticks };
  }

  function buildScene(state) {
    const wood = new MeshBuf(), leaves = new MeshBuf(), extras = new MeshBuf(), ground = new MeshBuf();
    const placements = [];

    if (state.species === 'both6') {
      // ALL 6 APPROVED TREES TOGETHER: Back row = 3 Umbrella Thorns (A, B, C), Front row = 3 Camel Thorns (A, B, C)!
      const umbGap = 44, camGap = 38;
      const uA = generateSkeleton('umbrella', 'A', state.seed);
      const uB = generateSkeleton('umbrella', 'B', state.seed + 1);
      const uC = generateSkeleton('umbrella', 'C', state.seed + 2);
      const cA = generateSkeleton('camel',    'A', state.seed + 10);
      const cB = generateSkeleton('camel',    'B', state.seed + 11);
      const cC = generateSkeleton('camel',    'C', state.seed + 12);
      const items = [
        { sk: uA, x: -umbGap, z: -20 }, { sk: uB, x: 0, z: -24 }, { sk: uC, x: umbGap, z: -18 },
        { sk: cA, x: -camGap, z:  20 }, { sk: cB, x: 0, z:  18 }, { sk: cC, x: camGap, z:  22 }
      ];
      for (const it of items) {
        stampTree(it.sk, state.stage, state, wood, leaves, extras, it.x, it.z);
        placements.push(it);
      }
    } else if (state.form === 'grove') {
      const gap = state.species === 'umbrella' ? 46 : 38;
      const skA = generateSkeleton(state.species, 'A', state.seed);
      const skB = generateSkeleton(state.species, 'B', state.seed + 1);
      const skC = generateSkeleton(state.species, 'C', state.seed + 2);
      for (const it of [{ sk: skA, x: -gap, z: 2 }, { sk: skB, x: 0, z: -4 }, { sk: skC, x: gap, z: 3 }]) {
        stampTree(it.sk, state.stage, state, wood, leaves, extras, it.x, it.z);
        placements.push(it);
      }
    } else {
      const sk = generateSkeleton(state.species, state.form, state.seed);
      stampTree(sk, state.stage, state, wood, leaves, extras, 0, 0);
      placements.push({ sk, x: 0, z: 0 });
    }

    // Scatter our NEW remade FallenBranchBlock logs + 4 ground eagle sticks under every mature/grown/ancient/dead tree!
    let totalFallen = 0, totalSticks = 0;
    const isDenseFallen = state.stage === 'shed' || state.stage === 'fallen' || state.stage === 'ancient';
    if (state.showFallen && state.stage !== 'seedling') {
      for (let i = 0; i < placements.length; i++) {
        const pl = placements[i];
        const res = scatterNewBranchesUnderTree(extras, leaves, pl.x, pl.z, pl.sk.crownR, state.seed * 97 + i * 313 + 7, isDenseFallen);
        totalFallen += res.branchCount; totalSticks += res.stickCount;
      }
    }

    // Place the Cozy Martial Eagle Eyrie + Style A Egg + Hatchling + Real Adult Eagle in the hero tree's upper fork!
    let eagleAnchor = null, eyrieFocus = null;
    const canHoldEyrie = ['mature', 'grown', 'ancient', 'snag'].includes(state.stage);
    if (state.showEyrie && canHoldEyrie) {
      const heroPl = placements.length === 6 ? placements[1] : (placements.length === 3 ? placements[1] : placements[0]);
      const br0 = heroPl.sk.branches.find(b => b.level === 1 && b.pts.length >= 4) || heroPl.sk.branches[0];
      const forkSpot = br0 ? br0.pts[Math.min(2, br0.pts.length - 1)].p : heroPl.sk.forkPt;
      const ePos = [heroPl.x + forkSpot[0], forkSpot[1] + 0.15, heroPl.z + forkSpot[2]];
      eagleAnchor = stampCozyEyrie(extras, leaves, ePos);
      eyrieFocus = eagleAnchor.center;
    }

    // Focus point for "New Branches & Sticks" camera (front of center/hero tree!)
    const heroPl = placements.length === 6 ? placements[4] : (placements.length === 3 ? placements[1] : placements[0]);
    const branchFocus = [heroPl.x + 1.8, 0.35, heroPl.z + 5.6];

    // Ground plane with canopy shade pools
    const isWide = placements.length > 1;
    const gX = state.species === 'both6' ? 80 : isWide ? 78 : Math.ceil(placements[0].sk.crownR + 10);
    const gZ = state.species === 'both6' ? 54 : isWide ? 42 : gX;
    const step = isWide ? 4 : 2;
    const tileG = state.showRefs ? T.GRID : T.GRASS;
    for (let x = -gX; x <= gX; x += step) {
      for (let z = -gZ; z <= gZ; z += step) {
        if (!isWide && Math.hypot(x+1, z+1) > gX) continue;
        let ao = 0.98, isDirt = false;
        for (const pl of placements) {
          const d = Math.hypot((x + step*0.5) - pl.x, (z + step*0.5) - pl.z);
          if (d < pl.sk.trunkRBase + 1.8) isDirt = true;
          if (state.showCanopy && !['snag','shed','fallen','seedling'].includes(state.stage) && d < pl.sk.crownR * 0.95)
            ao = Math.min(ao, lerp(0.95, 0.62, clamp(1 - Math.pow(d / pl.sk.crownR, 2.2), 0, 1)));
        }
        ground.quad([x,0,z+step],[x+step,0,z+step],[x+step,0,z],[x,0,z],[0,1,0], isDirt ? T.DIRT : tileG, ao, 0,0,1,1);
      }
    }

    // 2-block Minecraft player scale silhouette standing right beside the new fallen branches!
    if (state.showRefs) {
      const sx = heroPl.x - 0.8, sz = heroPl.z + 4.4;
      extras.box(sx-0.24, 0.0,  sz-0.13, sx+0.24, 0.72, sz+0.13, T.STEVE_BODY, 0.82, 63);
      extras.box(sx-0.28, 0.72, sz-0.15, sx+0.28, 1.40, sz+0.15, T.STEVE_BODY, 1.00, 63);
      extras.box(sx-0.44, 0.72, sz-0.12, sx-0.28, 1.38, sz+0.12, T.STEVE_BODY, 0.95, 63);
      extras.box(sx+0.28, 0.72, sz-0.12, sx+0.44, 1.38, sz+0.12, T.STEVE_BODY, 0.95, 63);
      extras.box(sx-0.25, 1.40, sz-0.25, sx+0.25, 1.90, sz+0.25, T.STEVE_HEAD, 1.02, 63);
    }

    const titleMap = {
      both6: 'All 6 Approved Savanna Acacias + New Fallen Branches, Sticks & Eagle Eyrie',
      umbrella: state.form === 'grove' ? 'Umbrella Thorn (V1 Micro-Voxel) · All 3 Forms + New Fallen Wood' : `Umbrella Thorn · Form ${state.form} (V1 Uniform 1/3-Block)`,
      camel:    state.form === 'grove' ? 'Camel Thorn (V3 Adaptive Taper) · All 3 Forms + New Fallen Wood' : `Camel Thorn · Form ${state.form} (V3 Adaptive Taper)`
    };
    const descMap = {
      both6: 'Back row: Umbrella Thorn Forms A/B/C (normal olive leaves + rim wisps). Front row: Camel Thorn Forms A/B/C (half-block sage leaves + pods). Scattered below: new remade termite-safe FallenBranchBlock logs & 4 eagle sticks.',
      umbrella: 'Uniform 1/3-block sculpted wood + mellowed normal 1-block olive canopy + feathered rim half-plates & wisps — paired with the remade FallenBranchBlock logs, 4 ground eagle sticks & Cozy Eyrie in the fork.',
      camel: 'Adaptive Taper (1b core → 8px flutes → 5.3px limbs → 3.2px twigs) + half-block dusty-sage canopy + velvety grey pods — paired with the remade FallenBranchBlock logs & 4 ground eagle sticks.'
    };

    return {
      wood, leaves, extras, ground, eagleAnchor, eyrieFocus, branchFocus, heroPl, placements,
      totalFallen, totalSticks,
      title: titleMap[state.species], desc: descMap[state.species],
      dim: state.species === 'both6' ? '6 trees · ~18–22b tall' : (state.form === 'grove' ? '3 forms · ~18–22b tall' : `~${placements[0].sk.height.toFixed(1)}b tall × ~${(placements[0].sk.crownR*2).toFixed(0)}b wide`)
    };
  }

  // ==================== WEBGL RENDERER ====================
  const canvas = document.getElementById('glcanvas');
  const gl = canvas.getContext('webgl', { antialias: true, alpha: false });
  if (!gl) { document.body.innerHTML = '<div class="p-6 text-sm">WebGL unavailable.</div>'; return; }

  const VS = `
    attribute vec3 aPos; attribute vec3 aNrm; attribute vec2 aUv; attribute vec3 aCol;
    uniform mat4 uMVP;
    varying vec3 vNrm; varying vec2 vUv; varying vec3 vCol;
    void main() { vNrm = aNrm; vUv = aUv; vCol = aCol; gl_Position = uMVP * vec4(aPos, 1.0); }
  `;
  const FS = `
    precision mediump float;
    uniform sampler2D uTex;
    uniform vec3 uSunDir; uniform vec3 uSunCol; uniform vec3 uSkyCol; uniform vec3 uGroundCol;
    uniform float uAlphaCut;
    varying vec3 vNrm; varying vec2 vUv; varying vec3 vCol;
    void main() {
      vec4 tex = texture2D(uTex, vUv);
      if (uAlphaCut > 0.5 && tex.a < 0.45) discard;
      vec3 n = normalize(vNrm);
      float sun = max(dot(n, normalize(uSunDir)), 0.0);
      vec3 ambient = mix(uGroundCol, uSkyCol, n.y * 0.5 + 0.5);
      gl_FragColor = vec4(tex.rgb * vCol * (ambient + uSunCol * sun), 1.0);
    }
  `;

  function comp(type, src) {
    const sh = gl.createShader(type); gl.shaderSource(sh, src); gl.compileShader(sh);
    if (!gl.getShaderParameter(sh, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(sh));
    return sh;
  }
  const prog = gl.createProgram();
  gl.attachShader(prog, comp(gl.VERTEX_SHADER, VS)); gl.attachShader(prog, comp(gl.FRAGMENT_SHADER, FS));
  gl.linkProgram(prog); gl.useProgram(prog);

  const loc = {
    aPos: gl.getAttribLocation(prog,'aPos'), aNrm: gl.getAttribLocation(prog,'aNrm'),
    aUv: gl.getAttribLocation(prog,'aUv'),   aCol: gl.getAttribLocation(prog,'aCol'),
    uMVP: gl.getUniformLocation(prog,'uMVP'), uSunDir: gl.getUniformLocation(prog,'uSunDir'),
    uSunCol: gl.getUniformLocation(prog,'uSunCol'), uSkyCol: gl.getUniformLocation(prog,'uSkyCol'),
    uGroundCol: gl.getUniformLocation(prog,'uGroundCol'), uAlphaCut: gl.getUniformLocation(prog,'uAlphaCut')
  };

  function makeTex(src) {
    const t = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, t);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, src);
    return t;
  }
  const atlasTex = makeTex(buildAtlasCanvas());
  let eagleTex = null;
  if (EAGLE_BUNDLE && EAGLE_BUNDLE.pngDataUri) {
    const im = new Image(); im.onload = () => { eagleTex = makeTex(im); render(); }; im.src = EAGLE_BUNDLE.pngDataUri;
  }

  function upBuf(mb) {
    const mk = (arr) => { const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(arr), gl.STATIC_DRAW); return b; };
    return { pos: mk(mb.pos), nrm: mk(mb.nrm), uv: mk(mb.uv), col: mk(mb.col), count: mb.pos.length / 3 };
  }
  function freeBuf(b) { if (!b) return; gl.deleteBuffer(b.pos); gl.deleteBuffer(b.nrm); gl.deleteBuffer(b.uv); gl.deleteBuffer(b.col); }
  function drawBuf(b, texObj, alpha) {
    if (!b || !b.count || !texObj) return;
    gl.bindTexture(gl.TEXTURE_2D, texObj);
    gl.uniform1f(loc.uAlphaCut, alpha ? 1.0 : 0.0);
    gl.bindBuffer(gl.ARRAY_BUFFER, b.pos); gl.enableVertexAttribArray(loc.aPos); gl.vertexAttribPointer(loc.aPos, 3, gl.FLOAT, false, 0, 0);
    gl.bindBuffer(gl.ARRAY_BUFFER, b.nrm); gl.enableVertexAttribArray(loc.aNrm); gl.vertexAttribPointer(loc.aNrm, 3, gl.FLOAT, false, 0, 0);
    gl.bindBuffer(gl.ARRAY_BUFFER, b.uv);  gl.enableVertexAttribArray(loc.aUv);  gl.vertexAttribPointer(loc.aUv,  2, gl.FLOAT, false, 0, 0);
    gl.bindBuffer(gl.ARRAY_BUFFER, b.col); gl.enableVertexAttribArray(loc.aCol); gl.vertexAttribPointer(loc.aCol, 3, gl.FLOAT, false, 0, 0);
    gl.drawArrays(gl.TRIANGLES, 0, b.count);
  }
  function mat4Persp(fovy, asp, near, far) {
    const f = 1/Math.tan(fovy/2), nf = 1/(near-far), o = new Float32Array(16);
    o[0] = f/asp; o[5] = f; o[10] = (far+near)*nf; o[11] = -1; o[14] = 2*far*near*nf; return o;
  }
  function mat4LookAt(eye, tgt, up) {
    const z = norm(sub(eye, tgt)), x = norm(cross(up, z)), y = cross(z, x), o = new Float32Array(16);
    o[0]=x[0]; o[4]=x[1]; o[8]=x[2];  o[12]=-dot(x,eye);
    o[1]=y[0]; o[5]=y[1]; o[9]=y[2];  o[13]=-dot(y,eye);
    o[2]=z[0]; o[6]=z[1]; o[10]=z[2]; o[14]=-dot(z,eye);
    o[15]=1; return o;
  }

  // ==================== STATE, CAMERAS & LOOP ====================
  const LIGHTS = {
    noon:   { sky: [0.56,0.77,0.94], sunDir: [0.55,0.88,0.42], sunCol: [0.72,0.70,0.64], ambSky: [0.48,0.55,0.62], ambGnd: [0.38,0.32,0.24] },
    golden: { sky: [0.89,0.71,0.52], sunDir: [0.85,0.32,0.38], sunCol: [0.88,0.64,0.38], ambSky: [0.46,0.42,0.50], ambGnd: [0.40,0.28,0.18] },
    shade:  { sky: [0.72,0.79,0.85], sunDir: [0.35,0.92,0.25], sunCol: [0.44,0.46,0.48], ambSky: [0.60,0.64,0.68], ambGnd: [0.44,0.40,0.34] }
  };

  const state = { species: 'umbrella', form: 'grove', stage: 'grown', seed: 1, showFallen: true, showEyrie: true, showCanopy: true, showDetails: true, showRefs: true, light: 'noon' };
  const cam = { yaw: 0.22, pitch: 0.22, dist: 108, target: [0, 9.5, 0] };
  let meta = null, gpu = { wood: null, leaves: null, extras: null, ground: null, eagle: null };
  let animTime = 0, lastFrame = performance.now();

  function fitCam(p) {
    const isBoth6 = state.species === 'both6', isGrove = state.form === 'grove';
    const hp = meta ? meta.heroPl : { x: 0, z: 0 };
    if (p === 'hero') {
      if (isBoth6) return { yaw: 0.36, pitch: 0.28, dist: 126, target: [0, 9.0, 2] };
      if (isGrove) return { yaw: 0.18, pitch: 0.22, dist: state.species === 'umbrella' ? 112 : 98, target: [0, 9.5, 0] };
      return { yaw: 0.58, pitch: 0.24, dist: state.species === 'umbrella' ? 48 : 42, target: [0, 9.5, 0] };
    }
    if (p === 'branches') {
      const bf = meta ? meta.branchFocus : [1.8, 0.35, 5.6];
      return { yaw: 0.42, pitch: 0.36, dist: 8.8, target: bf.slice() };
    }
    if (p === 'under') return { yaw: 0.48, pitch: -0.06, dist: 16.5, target: [hp.x, 6.2, hp.z] };
    if (p === 'eyrie') {
      if (meta && meta.eyrieFocus) return { yaw: 0.52, pitch: 0.34, dist: 4.6, target: meta.eyrieFocus.slice() };
      return { yaw: 0.52, pitch: 0.28, dist: 16, target: [hp.x, 12, hp.z] };
    }
    if (p === 'top') return { yaw: 0.0, pitch: 1.44, dist: (isBoth6 ? 132 : isGrove ? 116 : 56), target: [0, 6, 0] };
  }

  function rebuild(autoFrame = false) {
    document.getElementById('form-group').style.display = state.species === 'both6' ? 'none' : 'flex';
    const sc = buildScene(state);
    meta = sc;
    for (const k of ['wood', 'leaves', 'extras', 'ground']) { freeBuf(gpu[k]); gpu[k] = upBuf(sc[k]); }
    freeBuf(gpu.eagle);
    gpu.eagle = (sc.eagleAnchor && EAGLE_BUNDLE) ? upBuf(buildAdultEagle(animTime, sc.eagleAnchor.pos, sc.eagleAnchor.yaw)) : null;

    document.getElementById('info-title').textContent = sc.title;
    document.getElementById('info-desc').textContent  = sc.desc;
    document.getElementById('m-dim').textContent      = sc.dim;
    document.getElementById('m-wood').textContent     = `${sc.wood.quadCount.toLocaleString()} wood faces`;
    document.getElementById('m-branches').textContent = `${sc.totalFallen} fallen branches · ${sc.totalSticks} eagle sticks`;
    document.getElementById('m-seed').textContent     = `seed #${state.seed}`;

    if (autoFrame) {
      const p = fitCam('hero');
      cam.yaw = p.yaw; cam.pitch = p.pitch; cam.dist = p.dist; cam.target = p.target.slice();
      document.querySelectorAll('#cam-group button').forEach(b => b.classList.toggle('active', b.getAttribute('data-cam') === 'hero'));
    }
    render();
  }

  function resize() {
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const w = Math.max(1, Math.floor(canvas.clientWidth * dpr)), h = Math.max(1, Math.floor(canvas.clientHeight * dpr));
    if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
    gl.viewport(0, 0, canvas.width, canvas.height);
  }

  function render() {
    resize();
    const L = LIGHTS[state.light];
    gl.clearColor(L.sky[0], L.sky[1], L.sky[2], 1.0);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    gl.enable(gl.DEPTH_TEST); gl.disable(gl.CULL_FACE);

    const cp = Math.cos(cam.pitch), sp = Math.sin(cam.pitch), cy = Math.cos(cam.yaw), sy = Math.sin(cam.yaw);
    const eye = [cam.target[0]+cam.dist*cp*sy, cam.target[1]+cam.dist*sp, cam.target[2]+cam.dist*cp*cy];
    const mvp = mMul(mat4Persp(45*Math.PI/180, canvas.width/canvas.height, 0.08, 420), mat4LookAt(eye, cam.target, [0,1,0]));

    gl.uniformMatrix4fv(loc.uMVP, false, mvp);
    gl.uniform3fv(loc.uSunDir, L.sunDir); gl.uniform3fv(loc.uSunCol, L.sunCol);
    gl.uniform3fv(loc.uSkyCol, L.ambSky); gl.uniform3fv(loc.uGroundCol, L.ambGnd);

    drawBuf(gpu.ground, atlasTex, false);
    drawBuf(gpu.wood,   atlasTex, false);
    drawBuf(gpu.extras, atlasTex, false);
    if (gpu.eagle && eagleTex) drawBuf(gpu.eagle, eagleTex, true);
    drawBuf(gpu.leaves, atlasTex, true);
  }

  function tick(now) {
    const dt = Math.min(0.05, (now - lastFrame) / 1000); lastFrame = now;
    if (meta && meta.eagleAnchor && EAGLE_BUNDLE && cam.dist < 32) {
      animTime += dt;
      freeBuf(gpu.eagle);
      gpu.eagle = upBuf(buildAdultEagle(animTime, meta.eagleAnchor.pos, meta.eagleAnchor.yaw));
      render();
    }
    requestAnimationFrame(tick);
  }

  let dragMode = null, lx = 0, ly = 0;
  canvas.addEventListener('contextmenu', e => e.preventDefault());
  canvas.addEventListener('pointerdown', e => { canvas.setPointerCapture(e.pointerId); dragMode = (e.button===2||e.shiftKey)?'pan':'orbit'; lx=e.clientX; ly=e.clientY; });
  canvas.addEventListener('pointerup', () => { dragMode = null; });
  canvas.addEventListener('pointermove', e => {
    if (!dragMode) return;
    const dx = e.clientX - lx, dy = e.clientY - ly; lx = e.clientX; ly = e.clientY;
    if (dragMode === 'orbit') { cam.yaw -= dx*0.007; cam.pitch = clamp(cam.pitch + dy*0.006, -0.45, 1.48); }
    else { const s = cam.dist*0.0018, r = [Math.cos(cam.yaw),0,-Math.sin(cam.yaw)]; cam.target[0]-=r[0]*dx*s; cam.target[2]-=r[2]*dx*s; cam.target[1]+=dy*s; }
    render();
  });
  canvas.addEventListener('wheel', e => { e.preventDefault(); cam.dist = clamp(cam.dist * Math.exp(e.deltaY*0.0012), 1.8, 220); render(); }, { passive: false });

  function bindGroup(id, attr, cb) {
    const el = document.getElementById(id);
    el.addEventListener('click', e => {
      const btn = e.target.closest('button'); if (!btn || !btn.hasAttribute(attr)) return;
      el.querySelectorAll('button').forEach(b => b.classList.remove('active'));
      btn.classList.add('active'); cb(btn.getAttribute(attr));
    });
  }

  bindGroup('species-group', 'data-species', v => { state.species = v; rebuild(true); });
  bindGroup('form-group',    'data-form',    v => { state.form = v; rebuild(true); });
  bindGroup('stage-group',   'data-stage',   v => { state.stage = v; rebuild(false); });
  bindGroup('light-group',   'data-light',   v => { state.light = v; render(); });
  bindGroup('cam-group',     'data-cam',     v => { const p = fitCam(v); cam.yaw=p.yaw; cam.pitch=p.pitch; cam.dist=p.dist; cam.target=p.target.slice(); render(); });

  document.getElementById('btn-seed').addEventListener('click', () => { state.seed++; rebuild(false); });
  document.getElementById('tog-fallen').addEventListener('change',  e => { state.showFallen  = e.target.checked; rebuild(false); });
  document.getElementById('tog-eyrie').addEventListener('change',   e => { state.showEyrie   = e.target.checked; rebuild(false); });
  document.getElementById('tog-canopy').addEventListener('change',  e => { state.showCanopy  = e.target.checked; rebuild(false); });
  document.getElementById('tog-details').addEventListener('change', e => { state.showDetails = e.target.checked; rebuild(false); });
  document.getElementById('tog-refs').addEventListener('change',    e => { state.showRefs    = e.target.checked; rebuild(false); });

  window.addEventListener('resize', render);
  window.addEventListener('themechange', render);

  rebuild(true);
  requestAnimationFrame(tick);
})();
