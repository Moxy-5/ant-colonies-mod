"""African Death's-Head Hawk Moth — Self-Check Renderer & Live Interactive WebGL 3D Artifact Builder.

Reads directly from tools/deaths_head_hawk_moth_models.py (or exported game geo/PNG/animation files in later stages),
renders a multi-angle Pillow self-check contact sheet, builds a self-contained WebGL 3D HTML viewer, and verifies
every embedded base64 PNG decodes cleanly with Pillow.

Run:
    python tools/deaths_head_hawk_moth_viewer.py --stage 1 --out <html_path> --sheet <png_path>
"""
import argparse
import base64
import io
import json
import math
import re
import sys
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import deaths_head_hawk_moth_models as moth_mod  # noqa: E402
from model_parts import (  # noqa: E402
    paint_faces, png, euler, mat_mul, mat_vec, vadd, vsub, face_clashes,
)
from insect_prey_common import world_bounds  # noqa: E402

FACE_SPEC = [
    ("north", (1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0), (0, 0, -1)),
    ("south", (0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1), (0, 0,  1)),
    ("east",  (1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1), (1, 0,  0)),
    ("west",  (0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0), (-1, 0, 0)),
    ("up",    (0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1), (0, 1,  0)),
    ("down",  (0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0), (0, -1, 0)),
]

# Interactive Stage 1-3 preview posture overrides (additive on top of rest bone rotations, matching GeckoLib!)
PREVIEW_POSTURES = {
    "spread_flight": {
        "label": "Spread Flight (0.60b)",
        "desc": "Full 0.60-block stepped-voxel wingspan matching Top View & Hero 3/4 (saffron hindwings + banded abdomen)",
        "bones": {},
    },
    "tented_rest": {
        "label": "Tented Delta Rest",
        "desc": "Sleek A-frame delta tent hiding saffron hindwings underneath while exposing the full 3D thorax skull",
        "bones": {
            "forewing_l":     {"position": [ 0.65,  0.20,  2.15], "rotation": [-10.0, -61.0,  22.0]},
            "forewing_r":     {"position": [-0.65,  0.20,  2.15], "rotation": [-10.0,  61.0, -22.0]},
            "forewing_l_tip": {"rotation": [ -2.0,  -4.0,   4.0]},
            "forewing_r_tip": {"rotation": [ -2.0,   4.0,  -4.0]},
            "hindwing_l":     {"position": [-0.55, -2.20,  1.65], "rotation": [ -8.0, -76.0,  16.0]},
            "hindwing_r":     {"position": [ 0.55, -2.20,  1.65], "rotation": [ -8.0,  76.0, -16.0]},
            "hindwing_l_tip": {"rotation": [  2.0,  -6.0,   6.0]},
            "hindwing_r_tip": {"rotation": [  2.0,   6.0,  -6.0]},
            "antenna_l":      {"rotation": [  8.0, -22.0,  14.0]},
            "antenna_r":      {"rotation": [  8.0,  22.0, -14.0]},
        },
    },
    "bark_perch": {
        "label": "Bark Perch (Vertical)",
        "desc": "Clinging vertically to a tree trunk (bottom-left ref) — sculpted 3D skull badge front & center",
        "bones": {
            "root":           {"position": [ 0.0,  14.0,  0.0], "rotation": [-86.0,  0.0,  0.0]},
            "forewing_l":     {"position": [ 0.65,  0.20,  2.15], "rotation": [-10.0, -61.0,  22.0]},
            "forewing_r":     {"position": [-0.65,  0.20,  2.15], "rotation": [-10.0,  61.0, -22.0]},
            "forewing_l_tip": {"rotation": [ -2.0,  -4.0,   4.0]},
            "forewing_r_tip": {"rotation": [ -2.0,   4.0,  -4.0]},
            "hindwing_l":     {"position": [-0.55, -2.20,  1.65], "rotation": [ -8.0, -76.0,  16.0]},
            "hindwing_r":     {"position": [ 0.55, -2.20,  1.65], "rotation": [ -8.0,  76.0, -16.0]},
            "hindwing_l_tip": {"rotation": [  2.0,  -6.0,   6.0]},
            "hindwing_r_tip": {"rotation": [  2.0,   6.0,  -6.0]},
            "antenna_l":      {"rotation": [  8.0, -22.0,  14.0]},
            "antenna_r":      {"rotation": [  8.0,  22.0, -14.0]},
        },
    },
    "threat_sip": {
        "label": "Threat Flash + Proboscis",
        "desc": "Wing-flash warning display exposing bright saffron hindwings & uncurling the coiled proboscis forward",
        "bones": {
            "body":           {"position": [0.0, 1.2, 0.0], "rotation": [-12.0, 0.0, 0.0]},
            "head":           {"rotation": [10.0, 0.0, 0.0]},
            "abdomen_1":      {"rotation": [10.0, 0.0, 0.0]},
            "abdomen_2":      {"rotation": [ 8.0, 0.0, 0.0]},
            "forewing_l":     {"rotation": [-8.0,   6.0, -22.0]},
            "forewing_r":     {"rotation": [-8.0,  -6.0,  22.0]},
            "forewing_l_tip": {"rotation": [-4.0,   2.0,  -6.0]},
            "forewing_r_tip": {"rotation": [-4.0,  -2.0,   6.0]},
            "hindwing_l":     {"rotation": [-4.0,  -2.0, -12.0]},
            "hindwing_r":     {"rotation": [-4.0,   2.0,  12.0]},
            "proboscis_1":    {"rotation": [-68.0, 0.0, 0.0]},
            "proboscis_2":    {"rotation": [-104.0, 0.0, 0.0]},
            "proboscis_3":    {"rotation": [-108.0, 0.0, 0.0]},
        },
    },
}


def _solve_world_map(bones, pose_bones=None):
    by_name = {b["name"]: b for b in bones}
    wpos, wmat = {}, {}
    pose_bones = pose_bones or {}

    def solve(name):
        if name in wmat:
            return wpos[name], wmat[name]
        b = by_name[name]
        p = b.get("parent")
        piv = b["pivot"]
        r0 = list(b.get("rotation", [0.0, 0.0, 0.0]))
        po = pose_bones.get(name, {})
        pr = po.get("rotation", [0.0, 0.0, 0.0])
        pp_off = po.get("position", [0.0, 0.0, 0.0])
        rtot = [r0[i] + pr[i] for i in range(3)]
        lm = euler(rtot)
        if p:
            pp, pm = solve(p)
            rel = vsub(piv, by_name[p]["pivot"])
            rel = [rel[i] + pp_off[i] for i in range(3)]
            wp = vadd(pp, mat_vec(pm, rel))
            wm = mat_mul(pm, lm)
        else:
            wp = [piv[i] + pp_off[i] for i in range(3)]
            wm = lm
        wpos[name], wmat[name] = wp, wm
        return wp, wm

    for b in bones:
        solve(b["name"])
    return wpos, wmat


def _build_quads(uv_bones, rows, tw, th, pose_bones=None):
    wpos, wmat = _solve_world_map(uv_bones, pose_bones)
    quads = []
    for b in uv_bones:
        wp, wm = wpos[b["name"]], wmat[b["name"]]
        bpiv = b["pivot"]
        for c in b.get("cubes", []):
            o, sz = c["origin"], c["size"]
            crot = c.get("rotation")
            cm = euler(crot) if crot else None
            cpiv = c.get("pivot", [o[i] + sz[i] * 0.5 for i in range(3)])
            tot_m = mat_mul(wm, cm) if cm is not None else wm
            uv_map = c.get("uv", {})

            def _pt(ix, iy, iz):
                p = [o[0] + ix * sz[0], o[1] + iy * sz[1], o[2] + iz * sz[2]]
                if cm is not None:
                    p = vadd(cpiv, mat_vec(cm, vsub(p, cpiv)))
                return tuple(vadd(wp, mat_vec(wm, vsub(p, bpiv))))

            for fname, v0, v1, v2, v3, n_loc in FACE_SPEC:
                if fname not in uv_map:
                    continue
                (u0, v0_uv), (uw, vh) = uv_map[fname]["uv"], uv_map[fname]["uv_size"]
                pts = [_pt(*v0), _pt(*v1), _pt(*v2), _pt(*v3)]
                nw = mat_vec(tot_m, n_loc)
                quads.append((pts, nw, rows, tw, th, u0, v0_uv, uw, vh))
    return quads


def _render_tile(w, h, quads, yaw_deg, pitch_deg, center, half_span, title, bg=(22, 26, 32)):
    img = Image.new("RGB", (w, h), bg)
    px = img.load()
    zbuf = [-1e9] * (w * h)
    cy, sy = math.cos(math.radians(yaw_deg)), math.sin(math.radians(yaw_deg))
    cp, sp = math.cos(math.radians(pitch_deg)), math.sin(math.radians(pitch_deg))
    scale = min(w, h) * 0.44 / max(1e-4, half_span)
    cx_s, cy_s = w * 0.5, h * 0.54

    def proj(pt):
        dx, dy, dz = pt[0] - center[0], pt[1] - center[1], pt[2] - center[2]
        rx = dx * cy + dz * sy
        rz = -dx * sy + dz * cy
        ry = dy * cp - rz * sp
        rz2 = dy * sp + rz * cp
        return cx_s + rx * scale, cy_s - ry * scale, rz2

    draw = ImageDraw.Draw(img)
    # Subtle ground y=0 grid
    step = 10.0
    for i in range(-4, 5):
        a = proj((i * step, 0.0, -4 * step))
        b = proj((i * step, 0.0, +4 * step))
        draw.line([(a[0], a[1]), (b[0], b[1])], fill=(38, 44, 52), width=1)
        a2 = proj((-4 * step, 0.0, i * step))
        b2 = proj((+4 * step, 0.0, i * step))
        draw.line([(a2[0], a2[1]), (b2[0], b2[1])], fill=(38, 44, 52), width=1)

    light = (0.38, 0.84, -0.39)
    ll = math.sqrt(sum(v * v for v in light))
    light = tuple(v / ll for v in light)

    def raster_tri(p0, p1, p2, uv0, uv1, uv2, rows, tw, th, sh):
        x0, y0, z0 = p0
        x1, y1, z1 = p1
        x2, y2, z2 = p2
        denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
        if abs(denom) < 1e-6:
            return
        inv_d = 1.0 / denom
        min_x = max(0, int(math.floor(min(x0, x1, x2))))
        max_x = min(w - 1, int(math.ceil(max(x0, x1, x2))))
        min_y = max(0, int(math.floor(min(y0, y1, y2))))
        max_y = min(h - 1, int(math.ceil(max(y0, y1, y2))))
        u0, v0 = uv0
        u1, v1 = uv1
        u2, v2 = uv2
        for py_i in range(min_y, max_y + 1):
            py_f = py_i + 0.5
            row_off = py_i * w
            for px_i in range(min_x, max_x + 1):
                px_f = px_i + 0.5
                w0 = ((y1 - y2) * (px_f - x2) + (x2 - x1) * (py_f - y2)) * inv_d
                if w0 < -1e-4:
                    continue
                w1 = ((y2 - y0) * (px_f - x2) + (x0 - x2) * (py_f - y2)) * inv_d
                if w1 < -1e-4:
                    continue
                w2 = 1.0 - w0 - w1
                if w2 < -1e-4:
                    continue
                zz = w0 * z0 + w1 * z1 + w2 * z2
                idx = row_off + px_i
                if zz > zbuf[idx]:
                    tu = max(0, min(tw - 1, int(w0 * u0 + w1 * u1 + w2 * u2)))
                    tv = max(0, min(th - 1, int(w0 * v0 + w1 * v1 + w2 * v2)))
                    r, g, b, a = rows[tv][tu]
                    if a < 128:
                        continue
                    zbuf[idx] = zz
                    px[px_i, py_i] = (
                        min(255, int(r * sh)),
                        min(255, int(g * sh)),
                        min(255, int(b * sh)),
                    )

    for pts, nw, rows, tw, th, u0, v0_uv, uw, vh in quads:
        p2 = [proj(p) for p in pts]
        ndotl = max(0.0, nw[0] * light[0] + nw[1] * light[1] + nw[2] * light[2])
        sky = 0.5 + 0.5 * nw[1]
        sh = 0.50 + 0.38 * ndotl + 0.16 * sky
        uvs = [(u0, v0_uv), (u0 + uw, v0_uv), (u0 + uw, v0_uv + vh), (u0, v0_uv + vh)]
        raster_tri(p2[0], p2[1], p2[2], uvs[0], uvs[1], uvs[2], rows, tw, th, sh)
        raster_tri(p2[0], p2[2], p2[3], uvs[0], uvs[2], uvs[3], rows, tw, th, sh)

    draw.rectangle([0, 0, w - 1, h - 1], outline=(58, 66, 78))
    draw.text((8, 6), title, fill=(232, 238, 246))
    return img


def render_contact_sheet(uv_bones, rows, tw, th, out_png: Path):
    q_rest   = _build_quads(uv_bones, rows, tw, th, PREVIEW_POSTURES["tented_rest"]["bones"])
    q_spread = _build_quads(uv_bones, rows, tw, th, PREVIEW_POSTURES["spread_flight"]["bones"])
    q_threat = _build_quads(uv_bones, rows, tw, th, PREVIEW_POSTURES["threat_sip"]["bones"])

    tw_tile, th_tile = 420, 340
    tiles = [
        _render_tile(tw_tile, th_tile, q_spread,   0,  88, (0, 6.5,  1.5), 34.0, "1. Spread Flight (0.60b) - Top"),
        _render_tile(tw_tile, th_tile, q_spread, 142,  28, (0, 6.5,  0.5), 31.0, "2. Spread Flight - Hero 3/4"),
        _render_tile(tw_tile, th_tile, q_rest,     0,  88, (0, 6.5,  2.0), 25.0, "3. Tented Delta Rest - Top"),
        _render_tile(tw_tile, th_tile, q_spread,  90,  10, (0, 6.5,  1.0), 24.0, "4. Spread Flight - Side (y=0.000)"),
        _render_tile(tw_tile, th_tile, q_spread, 180,  16, (0, 6.5, -2.0), 28.0, "5. Spread Flight - Front (Clean Face)"),
        _render_tile(tw_tile, th_tile, q_threat, 138,  28, (0, 7.5, -1.5), 31.0, "6. Threat Flash + Uncurled Proboscis"),
    ]
    sheet = Image.new("RGB", (tw_tile * 3, th_tile * 2), (18, 20, 26))
    for idx, tile in enumerate(tiles):
        sheet.paste(tile, ((idx % 3) * tw_tile, (idx // 3) * th_tile))
    out_png.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_png)
    print(f"Saved contact sheet: {out_png} ({sheet.size[0]}x{sheet.size[1]})")


def encode_verified_png_b64(png_bytes: bytes, expected_w: int, expected_h: int) -> str:
    im_in = Image.open(io.BytesIO(png_bytes))
    im_in.load()
    buf = io.BytesIO()
    im_in.save(buf, format="PNG", optimize=True, compress_level=9)
    b64 = base64.b64encode(buf.getvalue()).decode("ascii")
    raw = base64.b64decode(b64)
    im = Image.open(io.BytesIO(raw))
    im.load()
    assert im.size == (expected_w, expected_h), f"PNG decode mismatch: {im.size} vs {(expected_w, expected_h)}"
    return b64


def pack_bones_for_webgl(uv_bones):
    """Exports exact bone hierarchy + per-face UVs in viewer coordinates (matching GeckoLib Z-Y-X Euler)."""
    out = []
    for b in uv_bones:
        cubes = []
        for c in b.get("cubes", []):
            uv_map = c.get("uv", {})
            uvs = []
            for fname, *_ in FACE_SPEC:
                ent = uv_map.get(fname, {"uv": [0, 0], "uv_size": [1, 1]})
                uvs.extend([ent["uv"][0], ent["uv"][1], ent["uv_size"][0], ent["uv_size"][1]])
            c_rec = {
                "o": c["origin"],
                "s": c["size"],
                "uv": uvs,
            }
            if c.get("rotation"):
                c_rec["r"] = c["rotation"]
                c_rec["p"] = c.get("pivot", [c["origin"][i] + c["size"][i] * 0.5 for i in range(3)])
            cubes.append(c_rec)
        b_rec = {
            "n": b["name"],
            "p": b.get("parent"),
            "piv": b["pivot"],
            "c": cubes,
        }
        if b.get("rotation"):
            b_rec["r"] = b["rotation"]
        out.append(b_rec)
    return out


HTML_TEMPLATE = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>__TITLE__</title>
<script src="https://www.gstatic.com/antigravity/web/dev/tailwindcss.min.js"></script>
<style>
  html, body { height: 100%; margin: 0; padding: 0; overflow: hidden; }
  canvas { display: block; width: 100%; height: 100%; cursor: grab; touch-action: none; }
  canvas:active { cursor: grabbing; }
  .btn-pill {
    transition: all 120ms ease;
    border: 1px solid var(--border);
    background: var(--card);
    color: var(--foreground);
  }
  .btn-pill:hover { border-color: var(--primary); }
  .btn-pill.active {
    background: var(--primary);
    color: var(--primary-foreground);
    border-color: var(--primary);
  }
</style>
</head>
<body class="bg-[var(--background)] text-[var(--foreground)] antialiased flex flex-col h-full">
  <!-- Compact Top Header -->
  <header class="shrink-0 px-3 py-2 border-b border-[var(--border)] bg-[var(--card)] flex flex-wrap items-center justify-between gap-2">
    <div class="min-w-0">
      <div class="flex items-center gap-2">
        <h1 class="text-sm font-semibold truncate">__HEADER__</h1>
        <span class="text-xs px-1.5 py-0.5 rounded bg-[var(--secondary)] text-[var(--secondary-foreground)] font-mono">__BADGE__</span>
      </div>
      <p id="postureDesc" class="text-xs text-[var(--muted-foreground)] truncate mt-0.5"></p>
    </div>
    <div class="flex items-center gap-2 text-xs font-mono text-[var(--muted-foreground)]">
      <span>__STATS__</span>
    </div>
  </header>

  <!-- Control Strip -->
  <div class="shrink-0 px-3 py-2 border-b border-[var(--border)] bg-[var(--content)] flex flex-wrap items-center gap-2 text-xs">
    <div class="flex items-center gap-1 flex-wrap" id="postureBtns"></div>
    <div class="h-4 w-px bg-[var(--border)] mx-1 hidden sm:block"></div>
    <div class="flex items-center gap-1 flex-wrap" id="coatBtns"></div>
    <div class="h-4 w-px bg-[var(--border)] mx-1 hidden sm:block"></div>
    <div class="flex items-center gap-1 flex-wrap" id="camBtns">
      <button class="btn-pill px-2 py-1 rounded font-semibold" data-cam="skull">Skull Close-Up</button>
      <button class="btn-pill px-2 py-1 rounded" data-cam="hero">3/4 Hero</button>
      <button class="btn-pill px-2 py-1 rounded" data-cam="top">Top</button>
      <button class="btn-pill px-2 py-1 rounded" data-cam="bottom">Underside</button>
      <button class="btn-pill px-2 py-1 rounded" data-cam="side">Side</button>
      <button class="btn-pill px-2 py-1 rounded" data-cam="front">Front</button>
      <button class="btn-pill px-2 py-1 rounded" data-cam="back">Rear</button>
      <button class="btn-pill px-2 py-1 rounded" id="btnGrid">Grid: On</button>
      <button class="btn-pill px-2 py-1 rounded" id="btnTurntable">Spin: Off</button>
      <button class="btn-pill px-2 py-1 rounded" id="btnRef">Ref Image: Off</button>
    </div>
  </div>

  <!-- Live WebGL 3D Viewport -->
  <main class="relative flex-1 min-h-0 bg-[var(--background)]">
    <canvas id="glCanvas"></canvas>
    <div id="refPanel" class="hidden absolute top-3 right-3 w-72 sm:w-96 rounded-lg overflow-hidden border border-[var(--border)] bg-[var(--card)] shadow-xl z-10">
      <div class="px-2.5 py-1.5 border-b border-[var(--border)] flex items-center justify-between text-xs">
        <span class="font-medium text-[var(--foreground)]">Inspiration Reference</span>
        <button id="btnRefClose" class="text-[var(--muted-foreground)] hover:text-[var(--foreground)] px-1">✕</button>
      </div>
      <img id="refImg" alt="Inspiration reference" class="w-full h-auto block" />
    </div>
    <div class="pointer-events-none absolute bottom-2 left-3 text-xs font-mono px-2 py-1 rounded bg-[var(--card)]/85 border border-[var(--border)] text-[var(--muted-foreground)]">
      Drag: Orbit · Shift+Drag / Right-Drag: Pan · Wheel: Zoom · 1 Grid Sq = 0.10 b (Outer = 1.00 b)
    </div>
  </main>

<script>
const MODEL_DATA = __DATA_JSON__;

// ============================================================================
// EXACT GECKOLIB / MODEL_PARTS MATRIX MATH (Rz(-rz) * Ry(ry) * Rx(-rx))
// ============================================================================
function deg2rad(d) { return d * Math.PI / 180; }
function mat3Mul(a, b) {
  const o = new Float32Array(9);
  for (let i = 0; i < 3; i++)
    for (let j = 0; j < 3; j++)
      o[i*3+j] = a[i*3]*b[j] + a[i*3+1]*b[3+j] + a[i*3+2]*b[6+j];
  return o;
}
function mat3Vec(m, v) {
  return [
    m[0]*v[0] + m[1]*v[1] + m[2]*v[2],
    m[3]*v[0] + m[4]*v[1] + m[5]*v[2],
    m[6]*v[0] + m[7]*v[1] + m[8]*v[2],
  ];
}
function eulerMat3(r) {
  const rx = deg2rad(-r[0]), ry = deg2rad(r[1]), rz = deg2rad(-r[2]);
  const cx = Math.cos(rx), sx = Math.sin(rx);
  const cy = Math.cos(ry), sy = Math.sin(ry);
  const cz = Math.cos(rz), sz = Math.sin(rz);
  const mx = [1,0,0, 0,cx,-sx, 0,sx,cx];
  const my = [cy,0,sy, 0,1,0, -sy,0,cy];
  const mz = [cz,-sz,0, sz,cz,0, 0,0,1];
  return mat3Mul(mat3Mul(mz, my), mx);
}

// ============================================================================
// WEBGL ENGINE (Nearest-neighbor crisp pixel art + alpha-cutout double-sided!)
// ============================================================================
const canvas = document.getElementById("glCanvas");
const gl = canvas.getContext("webgl", { antialias: true, alpha: false, preserveDrawingBuffer: true });

const VS = `
  attribute vec3 aPos;
  attribute vec3 aNorm;
  attribute vec2 aUV;
  uniform mat4 uMVP;
  varying vec3 vNorm;
  varying vec2 vUV;
  void main() {
    gl_Position = uMVP * vec4(aPos, 1.0);
    vNorm = aNorm;
    vUV = aUV;
  }
`;
const FS = `
  precision mediump float;
  uniform sampler2D uTex;
  uniform int uMode;
  uniform vec4 uFlatCol;
  varying vec3 vNorm;
  varying vec2 vUV;
  void main() {
    if (uMode == 1) {
      gl_FragColor = uFlatCol;
      return;
    }
    vec4 tex = texture2D(uTex, vUV);
    if (tex.a < 0.5) discard;
    vec3 n = normalize(vNorm);
    if (!gl_FrontFacing) n = -n;
    vec3 l1 = normalize(vec3(0.42, 0.82, -0.38));
    vec3 l2 = normalize(vec3(-0.55, 0.40, 0.65));
    float diff = max(dot(n, l1), 0.0) * 0.44 + max(dot(n, l2), 0.0) * 0.16;
    float hemi = (n.y * 0.5 + 0.5) * 0.16 + 0.46;
    float sh = clamp(hemi + diff, 0.40, 1.18);
    gl_FragColor = vec4(tex.rgb * sh, tex.a);
  }
`;

function compileShader(type, src) {
  const s = gl.createShader(type);
  gl.shaderSource(s, src);
  gl.compileShader(s);
  if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s));
  return s;
}
const prog = gl.createProgram();
gl.attachShader(prog, compileShader(gl.VERTEX_SHADER, VS));
gl.attachShader(prog, compileShader(gl.FRAGMENT_SHADER, FS));
gl.linkProgram(prog);
gl.useProgram(prog);

const locPos  = gl.getAttribLocation(prog, "aPos");
const locNorm = gl.getAttribLocation(prog, "aNorm");
const locUV   = gl.getAttribLocation(prog, "aUV");
const uMVP    = gl.getUniformLocation(prog, "uMVP");
const uTex    = gl.getUniformLocation(prog, "uTex");
const uMode   = gl.getUniformLocation(prog, "uMode");
const uFlat   = gl.getUniformLocation(prog, "uFlatCol");

const FACE_DEF = [
  [[1,1,0],[0,1,0],[0,0,0],[1,0,0],[0,0,-1]], // north
  [[0,1,1],[1,1,1],[1,0,1],[0,0,1],[0,0, 1]], // south
  [[1,1,1],[1,1,0],[1,0,0],[1,0,1],[1,0, 0]], // east
  [[0,1,0],[0,1,1],[0,0,1],[0,0,0],[-1,0,0]], // west
  [[0,1,0],[1,1,0],[1,1,1],[0,1,1],[0,1, 0]], // up
  [[0,0,1],[1,0,1],[1,0,0],[0,0,0],[0,-1,0]], // down
];

const modelBuf = gl.createBuffer();
let modelVertCount = 0;

function rebuildMesh(poseBones) {
  const bones = MODEL_DATA.bones;
  const byName = {};
  for (const b of bones) byName[b.n] = b;
  const wpos = {}, wmat = {};
  function solve(name) {
    if (wmat[name]) return [wpos[name], wmat[name]];
    const b = byName[name];
    const r0 = b.r || [0,0,0];
    const po = (poseBones && poseBones[name]) || {};
    const pr = po.rotation || [0,0,0];
    const pOff = po.position || [0,0,0];
    const lm = eulerMat3([r0[0]+pr[0], r0[1]+pr[1], r0[2]+pr[2]]);
    let wp, wm;
    if (b.p) {
      const [pp, pm] = solve(b.p);
      const pv = byName[b.p].piv;
      const rel = [b.piv[0]-pv[0]+pOff[0], b.piv[1]-pv[1]+pOff[1], b.piv[2]-pv[2]+pOff[2]];
      const tr = mat3Vec(pm, rel);
      wp = [pp[0]+tr[0], pp[1]+tr[1], pp[2]+tr[2]];
      wm = mat3Mul(pm, lm);
    } else {
      wp = [b.piv[0]+pOff[0], b.piv[1]+pOff[1], b.piv[2]+pOff[2]];
      wm = lm;
    }
    wpos[name] = wp; wmat[name] = wm;
    return [wp, wm];
  }
  for (const b of bones) solve(b.n);

  const pxB = MODEL_DATA.scale / 16.0;
  const tw = MODEL_DATA.texW, th = MODEL_DATA.texH;
  const verts = [];

  for (const b of bones) {
    const wp = wpos[b.n], wm = wmat[b.n], bpiv = b.piv;
    for (const c of b.c) {
      const o = c.o, sz = c.s;
      const cm = c.r ? eulerMat3(c.r) : null;
      const cpiv = c.p || [o[0]+sz[0]*0.5, o[1]+sz[1]*0.5, o[2]+sz[2]*0.5];
      const tm = cm ? mat3Mul(wm, cm) : wm;
      function pt(ix, iy, iz) {
        let p = [o[0]+ix*sz[0], o[1]+iy*sz[1], o[2]+iz*sz[2]];
        if (cm) {
          const d = mat3Vec(cm, [p[0]-cpiv[0], p[1]-cpiv[1], p[2]-cpiv[2]]);
          p = [cpiv[0]+d[0], cpiv[1]+d[1], cpiv[2]+d[2]];
        }
        const d2 = mat3Vec(wm, [p[0]-bpiv[0], p[1]-bpiv[1], p[2]-bpiv[2]]);
        return [(wp[0]+d2[0])*pxB, (wp[1]+d2[1])*pxB, (wp[2]+d2[2])*pxB];
      }
      for (let f = 0; f < 6; f++) {
        const fd = FACE_DEF[f];
        const u0 = c.uv[f*4] / tw, v0 = c.uv[f*4+1] / th;
        const uw = c.uv[f*4+2] / tw, vh = c.uv[f*4+3] / th;
        const n = mat3Vec(tm, fd[4]);
        const p0 = pt(...fd[0]), p1 = pt(...fd[1]), p2 = pt(...fd[2]), p3 = pt(...fd[3]);
        const uv0 = [u0, v0], uv1 = [u0+uw, v0], uv2 = [u0+uw, v0+vh], uv3 = [u0, v0+vh];
        const tris = [[p0,uv0],[p1,uv1],[p2,uv2],[p0,uv0],[p2,uv2],[p3,uv3]];
        for (const [vp, vt] of tris) {
          verts.push(vp[0], vp[1], vp[2], n[0], n[1], n[2], vt[0], vt[1]);
        }
      }
    }
  }
  const arr = new Float32Array(verts);
  gl.bindBuffer(gl.ARRAY_BUFFER, modelBuf);
  gl.bufferData(gl.ARRAY_BUFFER, arr, gl.DYNAMIC_DRAW);
  modelVertCount = verts.length / 8;
}

// Reference 1.0-block Minecraft floor grid (0.10b minor, 1.00b bold outer square)
const gridBuf = gl.createBuffer();
const gridVerts = [];
for (let i = -5; i <= 5; i++) {
  const x = i * 0.1;
  gridVerts.push(x, 0, -0.5, 0,1,0, 0,0,  x, 0, 0.5, 0,1,0, 0,0);
  gridVerts.push(-0.5, 0, x, 0,1,0, 0,0,  0.5, 0, x, 0,1,0, 0,0);
}
gl.bindBuffer(gl.ARRAY_BUFFER, gridBuf);
gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(gridVerts), gl.STATIC_DRAW);
const gridVertCount = gridVerts.length / 8;

// Load verified base64 PNG coats
const textures = {};
let activeCoat = MODEL_DATA.coats[0].id;
for (const coat of MODEL_DATA.coats) {
  const tex = gl.createTexture();
  const img = new Image();
  img.onload = () => {
    gl.bindTexture(gl.TEXTURE_2D, tex);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, img);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    draw();
  };
  img.src = "data:image/png;base64," + coat.png;
  textures[coat.id] = tex;
}

// Camera & Orbit Controls
const cam = { yaw: 0.62, pitch: 0.48, dist: 0.72, tx: 0.0, ty: 0.06, tz: 0.0 };
let showGrid = true;
let turntable = false;

function mat4Perspective(fov, aspect, near, far) {
  const f = 1.0 / Math.tan(fov / 2), nf = 1 / (near - far);
  return new Float32Array([f/aspect,0,0,0, 0,f,0,0, 0,0,(far+near)*nf,-1, 0,0,2*far*near*nf,0]);
}
function mat4LookAt(eye, tgt, up) {
  let zx = eye[0]-tgt[0], zy = eye[1]-tgt[1], zz = eye[2]-tgt[2];
  let zl = Math.hypot(zx, zy, zz) || 1; zx/=zl; zy/=zl; zz/=zl;
  let xx = up[1]*zz - up[2]*zy, xy = up[2]*zx - up[0]*zz, xz = up[0]*zy - up[1]*zx;
  let xl = Math.hypot(xx, xy, xz) || 1; xx/=xl; xy/=xl; xz/=xl;
  let yx = zy*xz - zz*xy, yy = zz*xx - zx*xz, yz = zx*xy - zy*xx;
  return new Float32Array([
    xx, yx, zx, 0,
    xy, yy, zy, 0,
    xz, yz, zz, 0,
    -(xx*eye[0]+xy*eye[1]+xz*eye[2]),
    -(yx*eye[0]+yy*eye[1]+yz*eye[2]),
    -(zx*eye[0]+zy*eye[1]+zz*eye[2]),
    1,
  ]);
}
function mat4Mul(a, b) {
  const o = new Float32Array(16);
  for (let i = 0; i < 4; i++)
    for (let j = 0; j < 4; j++)
      o[j*4+i] = a[i]*b[j*4] + a[4+i]*b[j*4+1] + a[8+i]*b[j*4+2] + a[12+i]*b[j*4+3];
  return o;
}

function getBgRgb() {
  const isLight = document.documentElement.classList.contains("light");
  return isLight ? [0.93, 0.94, 0.96] : [0.09, 0.11, 0.14];
}

function draw() {
  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  const w = Math.max(1, Math.floor(canvas.clientWidth * dpr));
  const h = Math.max(1, Math.floor(canvas.clientHeight * dpr));
  if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
  gl.viewport(0, 0, w, h);
  const bg = getBgRgb();
  gl.clearColor(bg[0], bg[1], bg[2], 1.0);
  gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
  gl.enable(gl.DEPTH_TEST);
  gl.disable(gl.CULL_FACE);

  const cp = Math.cos(cam.pitch), sp = Math.sin(cam.pitch);
  const cy = Math.cos(cam.yaw),   sy = Math.sin(cam.yaw);
  const eye = [cam.tx + cam.dist*cp*sy, cam.ty + cam.dist*sp, cam.tz - cam.dist*cp*cy];
  const proj = mat4Perspective(36 * Math.PI / 180, w / h, 0.01, 20.0);
  const view = mat4LookAt(eye, [cam.tx, cam.ty, cam.tz], [0, 1, 0]);
  const mvp = mat4Mul(proj, view);
  gl.uniformMatrix4fv(uMVP, false, mvp);

  const stride = 32;
  gl.enableVertexAttribArray(locPos);
  gl.enableVertexAttribArray(locNorm);
  gl.enableVertexAttribArray(locUV);

  if (showGrid) {
    gl.bindBuffer(gl.ARRAY_BUFFER, gridBuf);
    gl.vertexAttribPointer(locPos,  3, gl.FLOAT, false, stride, 0);
    gl.vertexAttribPointer(locNorm, 3, gl.FLOAT, false, stride, 12);
    gl.vertexAttribPointer(locUV,   2, gl.FLOAT, false, stride, 24);
    gl.uniform1i(uMode, 1);
    const isLight = document.documentElement.classList.contains("light");
    gl.uniform4f(uFlat, isLight ? 0.72 : 0.25, isLight ? 0.75 : 0.29, isLight ? 0.80 : 0.36, 1.0);
    gl.drawArrays(gl.LINES, 0, gridVertCount);
  }

  if (textures[activeCoat] && modelVertCount > 0) {
    gl.bindBuffer(gl.ARRAY_BUFFER, modelBuf);
    gl.vertexAttribPointer(locPos,  3, gl.FLOAT, false, stride, 0);
    gl.vertexAttribPointer(locNorm, 3, gl.FLOAT, false, stride, 12);
    gl.vertexAttribPointer(locUV,   2, gl.FLOAT, false, stride, 24);
    gl.activeTexture(gl.TEXTURE0);
    gl.bindTexture(gl.TEXTURE_2D, textures[activeCoat]);
    gl.uniform1i(uTex, 0);
    gl.uniform1i(uMode, 0);
    gl.drawArrays(gl.TRIANGLES, 0, modelVertCount);
  }
}

// Mouse / Pointer Orbit + Pan + Zoom
let dragMode = null, lastX = 0, lastY = 0;
canvas.addEventListener("contextmenu", e => e.preventDefault());
canvas.addEventListener("pointerdown", e => {
  dragMode = (e.button === 2 || e.shiftKey) ? "pan" : "orbit";
  lastX = e.clientX; lastY = e.clientY;
  canvas.setPointerCapture(e.pointerId);
});
canvas.addEventListener("pointermove", e => {
  if (!dragMode) return;
  const dx = e.clientX - lastX, dy = e.clientY - lastY;
  lastX = e.clientX; lastY = e.clientY;
  if (dragMode === "orbit") {
    cam.yaw -= dx * 0.008;
    cam.pitch = Math.max(-1.48, Math.min(1.52, cam.pitch + dy * 0.008));
  } else {
    const sc = cam.dist * 0.0014;
    const cy = Math.cos(cam.yaw), sy = Math.sin(cam.yaw);
    cam.tx -= (dx * cy) * sc;
    cam.tz -= (dx * sy) * sc;
    cam.ty += dy * sc;
  }
  draw();
});
canvas.addEventListener("pointerup", () => { dragMode = null; });
canvas.addEventListener("wheel", e => {
  e.preventDefault();
  cam.dist = Math.max(0.20, Math.min(3.0, cam.dist * (e.deltaY > 0 ? 1.09 : 0.91)));
  draw();
}, { passive: false });

// UI Wiring: Postures, Coats, Camera Presets
let activePosture = Object.keys(MODEL_DATA.postures)[0];
const postureWrap = document.getElementById("postureBtns");
const descEl = document.getElementById("postureDesc");

function setPosture(pid) {
  activePosture = pid;
  const p = MODEL_DATA.postures[pid];
  descEl.textContent = p.desc;
  rebuildMesh(p.bones);
  for (const btn of postureWrap.children) {
    btn.classList.toggle("active", btn.dataset.pid === pid);
  }
  draw();
}

for (const [pid, p] of Object.entries(MODEL_DATA.postures)) {
  const b = document.createElement("button");
  b.className = "btn-pill px-2.5 py-1 rounded font-medium";
  b.textContent = p.label;
  b.dataset.pid = pid;
  b.onclick = () => setPosture(pid);
  postureWrap.appendChild(b);
}

const coatWrap = document.getElementById("coatBtns");
if (MODEL_DATA.coats.length > 1) {
  for (const c of MODEL_DATA.coats) {
    const b = document.createElement("button");
    b.className = "btn-pill px-2.5 py-1 rounded font-medium";
    b.textContent = c.label;
    b.dataset.cid = c.id;
    b.onclick = () => {
      activeCoat = c.id;
      for (const el of coatWrap.children) el.classList.toggle("active", el.dataset.cid === c.id);
      draw();
    };
    coatWrap.appendChild(b);
  }
  coatWrap.children[0].classList.add("active");
} else {
  coatWrap.style.display = "none";
}

const CAM_PRESETS = {
  skull:  { yaw: 0.48, pitch: 0.68, dist: 0.34, tx: 0.0, ty: 0.12, tz: -0.055 },
  hero:   { yaw: 0.62, pitch: 0.48, dist: 0.78, tx: 0.0, ty: 0.07, tz: 0.01 },
  top:    { yaw: 0.00, pitch: 1.51, dist: 0.80, tx: 0.0, ty: 0.07, tz: 0.01 },
  bottom: { yaw: 0.00, pitch:-1.51, dist: 0.80, tx: 0.0, ty: 0.07, tz: 0.01 },
  side:   { yaw: 1.57, pitch: 0.10, dist: 0.70, tx: 0.0, ty: 0.07, tz: 0.01 },
  front:  { yaw: 0.00, pitch: 0.18, dist: 0.68, tx: 0.0, ty: 0.07, tz: 0.00 },
  back:   { yaw: 3.14, pitch: 0.34, dist: 0.74, tx: 0.0, ty: 0.07, tz: 0.01 },
};
for (const btn of document.querySelectorAll("[data-cam]")) {
  btn.onclick = () => { Object.assign(cam, CAM_PRESETS[btn.dataset.cam]); draw(); };
}
document.getElementById("btnGrid").onclick = (e) => {
  showGrid = !showGrid;
  e.target.textContent = "Grid: " + (showGrid ? "On" : "Off");
  draw();
};
document.getElementById("btnTurntable").onclick = (e) => {
  turntable = !turntable;
  e.target.textContent = "Spin: " + (turntable ? "On" : "Off");
  e.target.classList.toggle("active", turntable);
};
const refPanel = document.getElementById("refPanel");
const btnRef = document.getElementById("btnRef");
const refImg = document.getElementById("refImg");
if (MODEL_DATA.refJpg) {
  refImg.src = "data:image/jpeg;base64," + MODEL_DATA.refJpg;
  const toggleRef = (open) => {
    refPanel.classList.toggle("hidden", !open);
    btnRef.textContent = "Ref Image: " + (open ? "On" : "Off");
    btnRef.classList.toggle("active", open);
  };
  btnRef.onclick = () => toggleRef(refPanel.classList.contains("hidden"));
  document.getElementById("btnRefClose").onclick = () => toggleRef(false);
} else {
  btnRef.style.display = "none";
}

function tick() {
  if (turntable) { cam.yaw += 0.010; draw(); }
  requestAnimationFrame(tick);
}

window.addEventListener("resize", draw);
window.addEventListener("themechange", draw);
setPosture(activePosture);
requestAnimationFrame(tick);
</script>
</body>
</html>
"""


def build_viewer_html(stage_label: str, out_html: Path, out_sheet: Path | None = None):
    raw_bones = moth_mod.build_bones()
    clashes = face_clashes(raw_bones)
    mn, mx, _ = world_bounds(raw_bones)
    n_boxes = sum(len(b.get("cubes", [])) for b in raw_bones)
    w_b = (mx[0] - mn[0]) * moth_mod.MODEL_SCALE / 16.0
    l_b = (mx[2] - mn[2]) * moth_mod.MODEL_SCALE / 16.0

    coats = []
    uv_bones = None
    first_rows = None
    tw = th = 0
    for vid, vlabel, _vdesc in moth_mod.MOTH_VARIANTS:
        uv_b, r_b, tw_b, th_b = paint_faces(raw_bones, moth_mod.TEXELS, moth_mod.make_paint_moth(vid), world_coords=False)
        if uv_bones is None:
            uv_bones, first_rows, tw, th = uv_b, r_b, tw_b, th_b
        b64 = encode_verified_png_b64(png(r_b), tw_b, th_b)
        coats.append({"id": vid, "label": vlabel, "png": b64})

    if out_sheet is not None:
        render_contact_sheet(uv_bones, first_rows, tw, th, out_sheet)

    ref_jpg_b64 = ""
    ref_path = ROOT / "references" / "inspiration" / "deaths_head_hawk_moth.png"
    if ref_path.exists():
        rim = Image.open(ref_path).convert("RGB")
        rim.thumbnail((560, 320), Image.Resampling.LANCZOS)
        buf = io.BytesIO()
        rim.save(buf, format="JPEG", quality=72, optimize=True)
        ref_jpg_b64 = base64.b64encode(buf.getvalue()).decode("ascii")

    data = {
        "scale": moth_mod.MODEL_SCALE,
        "texW": tw,
        "texH": th,
        "bones": pack_bones_for_webgl(uv_bones),
        "coats": coats,
        "postures": PREVIEW_POSTURES,
        "refJpg": ref_jpg_b64,
    }

    html = (
        HTML_TEMPLATE
        .replace("__TITLE__", f"Death's-Head Hawk Moth — {stage_label}")
        .replace("__HEADER__", "African Death's-Head Hawk Moth (Acherontia atropos)")
        .replace("__BADGE__", stage_label)
        .replace("__STATS__", f"{len(raw_bones)} bones · {n_boxes}/300 boxes · {len(clashes)} clashes · {w_b:.2f}b span · {tw}×{th}")
        .replace("__DATA_JSON__", json.dumps(data, separators=(",", ":")))
    )
    out_html.parent.mkdir(parents=True, exist_ok=True)
    out_html.write_text(html, encoding="utf-8")

    # Round-trip verification: extract every embedded base64 PNG from the written HTML and verify with Pillow!
    written = out_html.read_text(encoding="utf-8")
    m = re.search(r'"png":"([A-Za-z0-9+/=]+)"', written)
    assert m is not None, "No embedded PNG found in generated HTML!"
    dec = Image.open(io.BytesIO(base64.b64decode(m.group(1))))
    dec.load()
    assert dec.size == (tw, th), f"Round-trip PNG size mismatch: {dec.size} != {(tw, th)}"
    print(f"Verified HTML artifact: {out_html} ({len(written):,} bytes, embedded PNG {dec.size[0]}x{dec.size[1]} OK!)")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--stage", default="Stage 1 · Plain 3D Shape")
    ap.add_argument("--out", required=True)
    ap.add_argument("--sheet", default=None)
    args = ap.parse_args()
    build_viewer_html(args.stage, Path(args.out), Path(args.sheet) if args.sheet else None)


if __name__ == "__main__":
    main()
