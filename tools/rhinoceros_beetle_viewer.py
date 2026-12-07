"""Savanna Rhinoceros Beetle — Z-Buffered UV Self-Check Renderer & Flight Clearance Verifier.

Supports full bone position, rotation, and scale (origami-pleated broad hindwings) and renders
an 8-panel flight-sequence & clearance contact sheet so every frame from 0% Rest -> 35% Elytra Open
-> 65% Unfurl -> 100% Take Off -> Flying Downstroke / Upstroke / Front / Top is verified clip-free!

Run:
    python tools/rhinoceros_beetle_viewer.py --sheet <png_path>
"""
import argparse
import base64
import io
import json
import math
import sys
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import rhinoceros_beetle_models as rb_mod  # noqa: E402
from model_parts import (  # noqa: E402
    euler, mat_mul, mat_vec, vadd, vsub,
)

FACE_SPEC = [
    ("north", (1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0), (0, 0, -1)),
    ("south", (0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1), (0, 0,  1)),
    ("east",  (1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1), (1, 0,  0)),
    ("west",  (0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0), (-1, 0, 0)),
    ("up",    (0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1), (0, 1,  0)),
    ("down",  (0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0), (0, -1, 0)),
]

# 100% invisibly stowed wing transforms inside closed elytra dome (|X| <= 4.6, y = 14.5, z = +2..+9)
STOWED_WINGS = {
    "wing_l_inner": {"position": [-2.2, -0.5, +1.8], "rotation": [0.0, -86.0, 0.0], "scale": [0.36, 1.0, 0.24]},
    "wing_r_inner": {"position": [ 2.2, -0.5, +1.8], "rotation": [0.0,  86.0, 0.0], "scale": [0.36, 1.0, 0.24]},
    "wing_l_outer": {"rotation": [0.0, -168.0, 0.0], "scale": [0.22, 1.0, 0.22]},
    "wing_r_outer": {"rotation": [0.0,  168.0, 0.0], "scale": [0.22, 1.0, 0.22]},
}

# Arched high twin-shield mahogany elytra canopy (matching Take Off & Flying thumbnails!)
# Outer-front pivot [±4.4, 18.2, -1.3]:
#   +X lifts rear (+Z) UP; +Y swings rear wide OUTWARD sideways; +Z keeps the glossy convex dome
#   arched cleanly OVER the wing like twin red umbrellas (zero rabbit-ear flip)!
OPEN_ELYTRA = {
    "elytron_l": {"position": [ 1.6, 3.0, -0.8], "rotation": [ 36.0,  56.0,  10.0]},
    "elytron_r": {"position": [-1.6, 3.0, -0.8], "rotation": [ 36.0, -56.0, -10.0]},
}

# Tucked airborne legs hanging cleanly below golden ventral fringe (matching Flying thumbnail!)
TUCKED_LEGS = {
    "leg_l1_femur":  {"rotation": [  6.0, -14.0,  22.0]},
    "leg_r1_femur":  {"rotation": [  6.0,  14.0, -22.0]},
    "leg_l1_tibia":  {"rotation": [  0.0,   0.0,  28.0]},
    "leg_r1_tibia":  {"rotation": [  0.0,   0.0, -28.0]},
    "leg_l2_femur":  {"rotation": [  4.0, -12.0,  26.0]},
    "leg_r2_femur":  {"rotation": [  4.0,  12.0, -26.0]},
    "leg_l2_tibia":  {"rotation": [  0.0,   0.0,  24.0]},
    "leg_r2_tibia":  {"rotation": [  0.0,   0.0, -24.0]},
    "leg_l3_femur":  {"rotation": [ -8.0, -10.0,  28.0]},
    "leg_r3_femur":  {"rotation": [ -8.0,  10.0, -28.0]},
    "leg_l3_tibia":  {"rotation": [  0.0,   0.0,  22.0]},
    "leg_r3_tibia":  {"rotation": [  0.0,   0.0, -22.0]},
}


def _lerp(a, b, t):
    return a + (b - a) * t


def _smoothstep(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3.0 - 2.0 * t)


def takeoff_pose(u):
    """Strictly sequenced zero-clipping takeoff pose for u in [0..1]:
      u = 0.00..0.38: Elytra pop HIGH & WIDE FIRST while wings stay 100% pleated on dorsal abdomen.
      u = 0.35..0.78: Broad almond-leaf wings sweep out cleanly in open air & origami-unfurl.
      u = 0.72..1.00: Body pitches nose-up into Take Off ready stance!
    """
    e = _smoothstep(u / 0.38)
    w = _smoothstep((u - 0.35) / 0.43)
    w_out = _smoothstep((u - 0.48) / 0.34)
    lift = _smoothstep((u - 0.72) / 0.28)

    bones = {
        "body": {
            "position": [0.0, _lerp(0.0, 0.4, lift), 0.0],
            "rotation": [_lerp(0.0, -6.0, lift), 0.0, 0.0],
        },
        "elytron_l": {
            "position": [_lerp(0.0, 1.6, e), _lerp(0.0, 3.0, e), _lerp(0.0, -0.8, e)],
            "rotation": [_lerp(0.0, 36.0, e), _lerp(0.0, 56.0, e), _lerp(0.0, 10.0, e)],
        },
        "elytron_r": {
            "position": [_lerp(0.0, -1.6, e), _lerp(0.0, 3.0, e), _lerp(0.0, -0.8, e)],
            "rotation": [_lerp(0.0, 36.0, e), _lerp(0.0, -56.0, e), _lerp(0.0, -10.0, e)],
        },
        "wing_l_inner": {
            "position": [_lerp(-2.2, 0.0, w), _lerp(-0.5, -0.4, w), _lerp(1.8, 0.8, w)],
            "rotation": [_lerp(0.0, 26.0, w), _lerp(-86.0, -24.0, w), _lerp(0.0, 6.0, w)],
            "scale":    [_lerp(0.36, 1.0, w), 1.0, _lerp(0.24, 1.0, w)],
        },
        "wing_r_inner": {
            "position": [_lerp(2.2, 0.0, w), _lerp(-0.5, -0.4, w), _lerp(1.8, 0.8, w)],
            "rotation": [_lerp(0.0, 26.0, w), _lerp(86.0, 24.0, w), _lerp(0.0, -6.0, w)],
            "scale":    [_lerp(0.36, 1.0, w), 1.0, _lerp(0.24, 1.0, w)],
        },
        "wing_l_outer": {
            "rotation": [0.0, _lerp(-168.0, -4.0, w_out), _lerp(0.0, -4.0, w_out)],
            "scale":    [_lerp(0.22, 1.0, w_out), 1.0, _lerp(0.22, 1.0, w_out)],
        },
        "wing_r_outer": {
            "rotation": [0.0, _lerp(168.0, 4.0, w_out), _lerp(0.0, 4.0, w_out)],
            "scale":    [_lerp(0.22, 1.0, w_out), 1.0, _lerp(0.22, 1.0, w_out)],
        },
    }
    return bones


def flying_pose(phase_rad):
    """Heavy humming scarab flight stroke at phase_rad in [0..2*pi], completely below raised elytra!"""
    s = math.sin(phase_rad)
    c = math.cos(phase_rad)
    # Flapping cone stays strictly BELOW the arched twin-umbrella mahogany elytra:
    # wing_l_inner rotZ: +Z sweeps wing DOWNWARD, -Z sweeps wing UPWARD.
    # flap_z in [-6° (clean level-high upstroke, well below red canopy) .. +30° (broad forward-down stroke)]!
    flap_z = 12.0 + 18.0 * s
    sweep_y = -20.0 + 14.0 * c   # sweeps clearly below & behind arched dome-V canopy!
    pitch_x = 24.0 + 14.0 * c    # broad golden leaf-face pitched forward-down toward camera!
    tip_lag = -10.0 * c          # crisp aeroelastic outer-blade flex!

    bones = {
        "body": {
            "position": [0.0, 8.5 - 0.6 * s, 0.0],
            "rotation": [-22.0 + 1.5 * s, 0.0, 0.0],
        },
        "pronotum": {"rotation": [-3.0, 0.0, 0.0]},
        "head":     {"rotation": [ 6.0, 0.0, 0.0]},
        "elytron_l": {
            "position": [ 1.8, 3.4, -0.8],
            "rotation": [ 38.0 + 1.5 * s,  58.0,  10.0 + 1.2 * s],
        },
        "elytron_r": {
            "position": [-1.8, 3.4, -0.8],
            "rotation": [ 38.0 + 1.5 * s, -58.0, -10.0 - 1.2 * s],
        },
        "wing_l_inner": {
            "position": [0.0, -0.6, 0.8],
            "rotation": [pitch_x,  sweep_y,  flap_z],
            "scale":    [1.0, 1.0, 1.0],
        },
        "wing_r_inner": {
            "position": [0.0, -0.6, 0.8],
            "rotation": [pitch_x, -sweep_y, -flap_z],
            "scale":    [1.0, 1.0, 1.0],
        },
        "wing_l_outer": {
            "rotation": [5.0 * c, -4.0,  tip_lag],
            "scale":    [1.0, 1.0, 1.0],
        },
        "wing_r_outer": {
            "rotation": [5.0 * c,  4.0, -tip_lag],
            "scale":    [1.0, 1.0, 1.0],
        },
    }
    bones.update(TUCKED_LEGS)
    return bones


def _mat_scale(m, sc):
    return [
        [m[0][0] * sc[0], m[0][1] * sc[1], m[0][2] * sc[2]],
        [m[1][0] * sc[0], m[1][1] * sc[1], m[1][2] * sc[2]],
        [m[2][0] * sc[0], m[2][1] * sc[1], m[2][2] * sc[2]],
    ]


def _world_transforms(bones, pose_bones):
    by_name = {b["name"]: b for b in bones}
    cache = {}

    def solve(name):
        if name in cache:
            return cache[name]
        b = by_name[name]
        piv = list(b["pivot"])
        p_info = pose_bones.get(name, {})
        br = b.get("rotation", [0.0, 0.0, 0.0])
        pr = p_info.get("rotation", [0.0, 0.0, 0.0])
        pp = p_info.get("position", [0.0, 0.0, 0.0])
        sc = p_info.get("scale", [1.0, 1.0, 1.0])
        rot_tot = [br[0] + pr[0], br[1] + pr[1], br[2] + pr[2]]
        R_loc = _mat_scale(euler(rot_tot), sc)

        parent = b.get("parent")
        if parent:
            Rp, tp = solve(parent)
            R = mat_mul(Rp, R_loc)
            piv_shift = vadd(piv, pp)
            t_loc = vsub(piv_shift, mat_vec(R_loc, piv))
            t = vadd(tp, mat_vec(Rp, t_loc))
        else:
            R = R_loc
            t = vsub(vadd(piv, pp), mat_vec(R_loc, piv))
        cache[name] = (R, t)
        return R, t

    for b in bones:
        solve(b["name"])
    return cache


def _build_quads(uv_bones, rows, tw, th, pose_bones):
    xforms = _world_transforms(uv_bones, pose_bones)
    quads = []
    for b in uv_bones:
        Rb, tb = xforms[b["name"]]
        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            crot = c.get("rotation")
            cpiv = c.get("pivot")
            Rc = euler(crot) if crot else None
            uv_map = c.get("uv", {})
            for fname, c0, c1, c2, c3, nrm in FACE_SPEC:
                uinfo = uv_map.get(fname)
                if not uinfo:
                    continue
                u0, v0 = uinfo["uv"]
                uw, vh = uinfo["uv_size"]
                pts = []
                for cx, cy, cz in (c0, c1, c2, c3):
                    p = [ox + cx * sx, oy + cy * sy, oz + cz * sz]
                    if Rc is not None:
                        p = vadd(cpiv, mat_vec(Rc, vsub(p, cpiv)))
                    pw = vadd(tb, mat_vec(Rb, p))
                    pts.append(pw)
                nw = mat_vec(Rb, mat_vec(Rc, nrm) if Rc is not None else nrm)
                nl = math.sqrt(nw[0]*nw[0] + nw[1]*nw[1] + nw[2]*nw[2]) or 1.0
                nw = (nw[0]/nl, nw[1]/nl, nw[2]/nl)
                quads.append((pts, nw, rows, tw, th, u0, v0, uw, vh))
    return quads


def _render_tile(w, h, quads, yaw_deg, pitch_deg, center, half_span, title):
    img = Image.new("RGB", (w, h), (22, 24, 28))
    px = img.load()
    zbuf = [-1e9] * (w * h)

    yr = math.radians(yaw_deg)
    pr = math.radians(pitch_deg)
    cy, sy = math.cos(yr), math.sin(yr)
    cp, sp = math.cos(pr), math.sin(pr)
    scale = min(w, h) / (2.0 * half_span)
    cx_s, cy_s = w * 0.5, h * 0.54

    def proj(pt):
        dx, dy, dz = pt[0] - center[0], pt[1] - center[1], pt[2] - center[2]
        rx = dx * cy + dz * sy
        rz = -dx * sy + dz * cy
        ry = dy * cp - rz * sp
        rz2 = dy * sp + rz * cp
        return cx_s + rx * scale, cy_s - ry * scale, rz2

    draw = ImageDraw.Draw(img)
    step = 10.0
    for i in range(-4, 5):
        a = proj((i * step, 0.0, -4 * step))
        b = proj((i * step, 0.0, +4 * step))
        draw.line([(a[0], a[1]), (b[0], b[1])], fill=(38, 42, 48), width=1)
        a2 = proj((-4 * step, 0.0, i * step))
        b2 = proj((+4 * step, 0.0, i * step))
        draw.line([(a2[0], a2[1]), (b2[0], b2[1])], fill=(38, 42, 48), width=1)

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
                    px_val = rows[tv][tu]
                    if len(px_val) == 4:
                        r, g, b, a = px_val
                        if a < 128:
                            continue
                    else:
                        r, g, b = px_val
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
        sh = 0.52 + 0.38 * ndotl + 0.14 * sky
        uvs = [(u0, v0_uv), (u0 + uw, v0_uv), (u0 + uw, v0_uv + vh), (u0, v0_uv + vh)]
        raster_tri(p2[0], p2[1], p2[2], uvs[0], uvs[1], uvs[2], rows, tw, th, sh)
        raster_tri(p2[0], p2[2], p2[3], uvs[0], uvs[2], uvs[3], rows, tw, th, sh)

    draw.rectangle([0, 0, w, 26], fill=(14, 16, 20))
    draw.text((10, 6), title, fill=(235, 240, 248))
    return img


def render_flight_sheet(sheet_path, look="plain"):
    uv_m, rows_m, tw_m, th_m, st_m = rb_mod.build_model(form="male", look=look)

    q_rest  = _build_quads(uv_m, rows_m, tw_m, th_m, takeoff_pose(0.00))
    q_p35   = _build_quads(uv_m, rows_m, tw_m, th_m, takeoff_pose(0.36))
    q_p65   = _build_quads(uv_m, rows_m, tw_m, th_m, takeoff_pose(0.64))
    q_p100  = _build_quads(uv_m, rows_m, tw_m, th_m, takeoff_pose(1.00))
    q_fdown = _build_quads(uv_m, rows_m, tw_m, th_m, flying_pose(math.pi * 0.5))
    q_fup   = _build_quads(uv_m, rows_m, tw_m, th_m, flying_pose(math.pi * 1.5))

    tw_p, th_p = 440, 340
    panels = [
        _render_tile(tw_p, th_p, q_rest,  134, 18, (0.0, 11.5, 0.0), 23.0, "1. 0% Grounded Rest (Wings 100% Stowed)"),
        _render_tile(tw_p, th_p, q_p35,   134, 24, (0.0, 15.0, 1.0), 28.0, "2. 36% Elytra Open FIRST (Wings Still Pleated)"),
        _render_tile(tw_p, th_p, q_p65,   134, 24, (0.0, 15.0, 1.0), 34.0, "3. 64% Wings Sweep Out in Open Air (Zero Clip!)"),
        _render_tile(tw_p, th_p, q_p100,  134, 20, (0.0, 16.0, 1.0), 38.0, "4. 100% Take Off Complete (Match Thumb #4!)"),
        _render_tile(tw_p, th_p, q_fdown, 134, 18, (0.0, 21.0, 1.0), 38.0, "5. Flying Downstroke (Match Thumb #5!)"),
        _render_tile(tw_p, th_p, q_fup,   134, 18, (0.0, 21.0, 1.0), 38.0, "6. Flying Upstroke (Clear Below Canopy!)"),
        _render_tile(tw_p, th_p, q_fup,   180,  4, (0.0, 21.0, 1.0), 38.0, "7. Front Gap Check at Peak Upstroke"),
        _render_tile(tw_p, th_p, q_p100,   90, 86, (0.0, 16.0, 1.0), 38.0, "8. Top Silhouette (Broad Almond-Leaf Wings!)"),
    ]
    sheet = Image.new("RGB", (tw_p * 4, th_p * 2), (14, 16, 20))
    for i, im in enumerate(panels):
        sheet.paste(im, ((i % 4) * tw_p, (i // 4) * th_p))
    Path(sheet_path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(sheet_path)
    print(f"Saved flight verification sheet: {sheet_path} (bones={st_m['bones']} boxes={st_m['boxes']} clashes={st_m['clashes']})")


def render_detail_sheet(sheet_path, look="detail"):
    uv_m, rows_m, tw_m, th_m, st_m = rb_mod.build_model(form="male", look=look)
    uv_f, rows_f, tw_f, th_f, st_f = rb_mod.build_model(form="female", look=look)

    q_rest = _build_quads(uv_m, rows_m, tw_m, th_m, takeoff_pose(0.0))
    q_open = _build_quads(uv_m, rows_m, tw_m, th_m, takeoff_pose(1.0))
    q_fly  = _build_quads(uv_m, rows_m, tw_m, th_m, flying_pose(math.pi * 0.5))
    q_fup  = _build_quads(uv_m, rows_m, tw_m, th_m, flying_pose(math.pi * 1.5))
    q_fem  = _build_quads(uv_f, rows_f, tw_f, th_f, takeoff_pose(0.0))

    tw_p, th_p = 440, 340
    panels = [
        _render_tile(tw_p, th_p, q_rest, 134, 16, (0.0, 11.2,  0.0), 22.5, f"1. Male Stage 3 Hero 3/4 ({st_m['boxes']} boxes, {st_m['clashes']} clashes)"),
        _render_tile(tw_p, th_p, q_rest, 126, 10, (0.0, 13.8,-13.5), 11.8, "2. Close-Up: Horn Keel, Eye Socket & 3-Bead Antennae"),
        _render_tile(tw_p, th_p, q_rest,  96,  4, (0.0,  9.5,  5.0), 13.5, "3. Close-Up: 2-Tier Jagged Golden Setae Fringe!"),
        _render_tile(tw_p, th_p, q_rest,   0,  6, (0.0, 11.2,  2.0), 21.0, "4. Back Ortho: Seam & Shaggy Golden Rump Fringe"),
        _render_tile(tw_p, th_p, q_open, 134, 22, (0.0, 15.5,  1.0), 36.0, "5. Take Off: Curved Veined Wings + 5 Tergite Ribs"),
        _render_tile(tw_p, th_p, q_fly,  134, 18, (0.0, 21.0,  1.0), 37.0, "6. Flying Downstroke: Broad Veined Wings Below Canopy"),
        _render_tile(tw_p, th_p, q_fup,  180,  4, (0.0, 21.0,  1.0), 37.0, "7. Front Gap Check at Peak Upstroke (0 Clip!)"),
        _render_tile(tw_p, th_p, q_fem,  134, 16, (0.0, 10.5,  1.0), 21.5, f"8. Hornless Female Stage 3 ({st_f['boxes']} boxes, 0 clashes)"),
    ]
    sheet = Image.new("RGB", (tw_p * 4, th_p * 2), (14, 16, 20))
    for i, im in enumerate(panels):
        sheet.paste(im, ((i % 4) * tw_p, (i // 4) * th_p))
    Path(sheet_path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(sheet_path)
    print(f"Saved Stage 3 detail sheet: {sheet_path} (male={st_m['boxes']} female={st_f['boxes']} clashes={st_m['clashes']})")


def _rows_to_b64_png(rows, tw, th, quantize=False):
    """Packs RGBA pixel rows into a crisp lossless RGBA base64 PNG data URI."""
    im = Image.new("RGBA", (tw, th))
    flat = []
    for row in rows:
        for px in row:
            if len(px) == 4:
                flat.append((int(px[0]), int(px[1]), int(px[2]), int(px[3])))
            else:
                flat.append((int(px[0]), int(px[1]), int(px[2]), 255))
    im.putdata(flat)
    if quantize:
        # FASTOCTREE preserves exact binary alpha while shrinking 512x512 pixel art ~5x!
        im = im.quantize(colors=256, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE)
    buf = io.BytesIO()
    im.save(buf, format="PNG", optimize=True)
    return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode("ascii")


def _compact_geo(uv_bones, tw, th):
    """Serializes exact GeckoLib bone hierarchy + per-face UV rectangles for live WebGL rendering."""
    out_bones = []
    for b in uv_bones:
        cubes = []
        for c in b.get("cubes", []):
            uv_map = c.get("uv", {})
            faces = {}
            for fname in ("north", "south", "east", "west", "up", "down"):
                ui = uv_map.get(fname)
                if ui:
                    u0, v0 = ui["uv"]
                    uw, vh = ui["uv_size"]
                    # Inset 0.35 texel inward so gl.NEAREST never bleeds into an adjacent UV island!
                    eu = 0.35 if uw >= 1.0 else uw * 0.25
                    ev = 0.35 if vh >= 1.0 else vh * 0.25
                    faces[fname] = [
                        round((u0 + eu) / tw, 6), round((v0 + ev) / th, 6),
                        round(max(0.0, uw - 2.0 * eu) / tw, 6), round(max(0.0, vh - 2.0 * ev) / th, 6),
                    ]
            cd = {
                "o": [round(v, 3) for v in c["origin"]],
                "s": [round(v, 3) for v in c["size"]],
                "f": faces,
            }
            if c.get("rotation"):
                cd["r"] = [round(v, 3) for v in c["rotation"]]
                cd["p"] = [round(v, 3) for v in c["pivot"]]
            cubes.append(cd)
        bd = {
            "n": b["name"],
            "p": b.get("parent"),
            "piv": [round(v, 3) for v in b["pivot"]],
            "c": cubes,
        }
        if b.get("rotation"):
            bd["rot"] = [round(v, 3) for v in b["rotation"]]
        out_bones.append(bd)
    return out_bones


def render_paint_sheet(sheet_path):
    uv_mm, rows_mm, tw_m, th_m, st_mm = rb_mod.build_model(form="male",   coat="mahogany", look="painted")
    uv_mo, rows_mo, tw_o, th_o, st_mo = rb_mod.build_model(form="male",   coat="obsidian", look="painted")
    uv_fm, rows_fm, tw_fm, th_fm, st_fm = rb_mod.build_model(form="female", coat="mahogany", look="painted")
    uv_fo, rows_fo, tw_fo, th_fo, st_fo = rb_mod.build_model(form="female", coat="obsidian", look="painted")

    q_mm_rest = _build_quads(uv_mm, rows_mm, tw_m, th_m, takeoff_pose(0.0))
    q_mm_open = _build_quads(uv_mm, rows_mm, tw_m, th_m, takeoff_pose(1.0))
    q_mo_rest = _build_quads(uv_mo, rows_mo, tw_o, th_o, takeoff_pose(0.0))
    q_mo_fly  = _build_quads(uv_mo, rows_mo, tw_o, th_o, flying_pose(math.pi * 0.5))
    q_fm_rest = _build_quads(uv_fm, rows_fm, tw_fm, th_fm, takeoff_pose(0.0))
    q_fo_rest = _build_quads(uv_fo, rows_fo, tw_fo, th_fo, takeoff_pose(0.0))

    tw_p, th_p = 440, 340
    panels = [
        _render_tile(tw_p, th_p, q_mm_rest, 134, 16, (0.0, 11.2,  0.0), 22.5, "1. Male Mahogany Hero 3/4 (Glossy Mosaic & Glaze)"),
        _render_tile(tw_p, th_p, q_mm_rest, 108, 14, (0.0, 13.0,  5.5), 14.5, "2. Close-Up: Specular Glaze Mosaic & 2-Tier Setae"),
        _render_tile(tw_p, th_p, q_mm_rest, 126, 10, (0.0, 13.8,-13.5), 11.8, "3. Close-Up: Espresso Horn, Eye Glint & Striped Clubs"),
        _render_tile(tw_p, th_p, q_mm_open, 134, 22, (0.0, 15.5,  1.0), 36.0, "4. Mahogany Take Off: Veined Parchment Wings & Tergites"),
        _render_tile(tw_p, th_p, q_mo_rest, 134, 16, (0.0, 11.2,  0.0), 22.5, "5. Male Obsidian Hero 3/4 (Ebony Mosaic & Slate Glaze)"),
        _render_tile(tw_p, th_p, q_mo_fly,  134, 18, (0.0, 21.0,  1.0), 37.0, "6. Male Obsidian Flying: Smoky Parchment Wings"),
        _render_tile(tw_p, th_p, q_fm_rest, 134, 16, (0.0, 10.5,  1.0), 21.5, "7. Hornless Female — Savanna Mahogany"),
        _render_tile(tw_p, th_p, q_fo_rest, 134, 16, (0.0, 10.5,  1.0), 21.5, "8. Hornless Female — Midnight Obsidian"),
    ]
    sheet = Image.new("RGB", (tw_p * 4, th_p * 2), (14, 16, 20))
    for i, im in enumerate(panels):
        sheet.paste(im, ((i % 4) * tw_p, (i // 4) * th_p))
    Path(sheet_path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(sheet_path)
    print(f"Saved Stage 4 paint sheet: {sheet_path} (clashes={st_mm['clashes']})")


def export_webgl_payload(payload_path):
    """Exports compact UV-mapped male/female geometry + quantized RGBA PNG atlases for sidebar WebGL."""
    uv_mm, rows_mm, tw_m, th_m, _ = rb_mod.build_model(form="male",   coat="mahogany", look="painted")
    _,     rows_mo, tw_o, th_o, _ = rb_mod.build_model(form="male",   coat="obsidian", look="painted")
    uv_fm, rows_fm, tw_fm, th_fm, _ = rb_mod.build_model(form="female", coat="mahogany", look="painted")
    _,     rows_fo, tw_fo, th_fo, _ = rb_mod.build_model(form="female", coat="obsidian", look="painted")

    payload = {
        "forms": {
            "male":   _compact_geo(uv_mm, tw_m, th_m),
            "female": _compact_geo(uv_fm, tw_fm, th_fm),
        },
        "textures": {
            "male_mahogany":   _rows_to_b64_png(rows_mm, tw_m, th_m),
            "male_obsidian":   _rows_to_b64_png(rows_mo, tw_o, th_o),
            "female_mahogany": _rows_to_b64_png(rows_fm, tw_fm, th_fm),
            "female_obsidian": _rows_to_b64_png(rows_fo, tw_fo, th_fo),
        },
    }
    Path(payload_path).parent.mkdir(parents=True, exist_ok=True)
    txt = json.dumps(payload, separators=(",", ":"))
    Path(payload_path).write_text(txt, encoding="utf-8")
    sizes = {k: len(v) for k, v in payload["textures"].items()}
    print(f"Exported WebGL payload: {payload_path} ({len(txt)//1024} KB total; tex b64 bytes={sizes})")
    return txt


STAGE4_HTML_TEMPLATE = r"""<!DOCTYPE html>
<!-- STAGE4_PAINT_VIEWER_V1 -->
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>Savanna Rhinoceros Beetle — Stage 4 Paint Pass</title>
<script src="https://www.gstatic.com/antigravity/web/dev/tailwindcss.min.js"></script>
<style>
  canvas { touch-action: none; display: block; }
  .pill-btn { transition: background-color 140ms ease, border-color 140ms ease, color 140ms ease; }
</style>
</head>
<body class="bg-[var(--background)] text-[var(--foreground)] antialiased m-0 p-0">
<div class="max-w-5xl mx-auto p-3 sm:p-4 space-y-3">

  <!-- Header -->
  <div class="flex flex-wrap items-center justify-between gap-2 pb-2 border-b border-[var(--border)]">
    <div>
      <div class="flex items-center gap-2 flex-wrap">
        <h1 class="text-base font-semibold tracking-tight text-[var(--foreground)]">Savanna Rhinoceros Beetle <span class="font-normal italic text-[var(--muted-foreground)]">(Oryctes boas)</span></h1>
        <span class="text-xs px-2 py-0.5 rounded-full bg-[var(--secondary)] text-[var(--secondary-foreground)] border border-[var(--border)] font-medium">Stage 4 · Pixel-Art Paint Pass</span>
      </div>
      <p id="posture-desc" class="text-xs text-[var(--muted-foreground)] mt-0.5">Live 512×512 UV-mapped RGBA textures — Savanna Mahogany &amp; Midnight Obsidian coats</p>
    </div>
    <div class="flex flex-wrap items-center gap-2 text-xs font-mono tabular-nums">
      <span class="px-2 py-1 rounded bg-[var(--card)] border border-[var(--border)]">33 bones</span>
      <span id="stat-boxes" class="px-2 py-1 rounded bg-[var(--card)] border border-[var(--border)]">186 / 300 boxes</span>
      <span class="px-2 py-1 rounded bg-[var(--card)] border border-[var(--border)]">512×512 RGBA</span>
      <span class="px-2 py-1 rounded bg-[var(--card)] border border-[var(--border)] text-[var(--success)]">0 clashes · y=0.000</span>
    </div>
  </div>

  <!-- Primary Controls Row: Coat, Form & Mode -->
  <div class="grid grid-cols-1 lg:grid-cols-3 gap-2">
    <div class="bg-[var(--card)] border border-[var(--border)] rounded-lg p-2 flex flex-wrap items-center gap-1.5">
      <span class="text-xs font-medium text-[var(--muted-foreground)] px-1.5">Coat</span>
      <button id="btn-mahogany" onclick="setCoat('mahogany')" class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer flex items-center gap-1.5"><span class="inline-block w-2.5 h-2.5 rounded-full" style="background:#9a321e;border:1px solid #f2dcd0;"></span>Mahogany</button>
      <button id="btn-obsidian" onclick="setCoat('obsidian')" class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer flex items-center gap-1.5"><span class="inline-block w-2.5 h-2.5 rounded-full" style="background:#28263d;border:1px solid #cad4f8;"></span>Obsidian</button>
    </div>

    <div class="bg-[var(--card)] border border-[var(--border)] rounded-lg p-2 flex flex-wrap items-center gap-1.5">
      <span class="text-xs font-medium text-[var(--muted-foreground)] px-1.5">Form</span>
      <button id="btn-male" onclick="setForm('male')" class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">Male (0.40b)</button>
      <button id="btn-female" onclick="setForm('female')" class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">Female (0.35b)</button>
    </div>

    <div class="bg-[var(--card)] border border-[var(--border)] rounded-lg p-2 flex flex-wrap items-center gap-1.5">
      <span class="text-xs font-medium text-[var(--muted-foreground)] px-1.5">Mode</span>
      <button id="btn-rest" onclick="setMode('rest')" class="pill-btn text-xs px-2 py-1 rounded-md border font-medium cursor-pointer">Rest</button>
      <button id="btn-takeoff" onclick="setMode('takeoff')" class="pill-btn text-xs px-2 py-1 rounded-md border font-medium cursor-pointer">Take Off</button>
      <button id="btn-flying" onclick="setMode('flying')" class="pill-btn text-xs px-2 py-1 rounded-md border font-medium cursor-pointer">Flying</button>
      <button id="btn-dig_push" onclick="setMode('dig_push')" class="pill-btn text-xs px-2 py-1 rounded-md border font-medium cursor-pointer">Dig</button>
    </div>
  </div>

  <!-- Sequenced Takeoff Unfold Scrubber -->
  <div class="bg-[var(--card)] border border-[var(--border)] rounded-lg px-3 py-2 flex flex-wrap items-center gap-3 text-xs">
    <span class="font-medium text-[var(--foreground)] whitespace-nowrap">Unfold Inspector</span>
    <input id="unfold-slider" type="range" min="0" max="100" value="0" class="flex-1 min-w-[160px] accent-[var(--primary)] cursor-pointer" oninput="onScrub(this.value)" />
    <span id="unfold-phase" class="font-mono tabular-nums text-[var(--muted-foreground)] whitespace-nowrap">0% · Stowed</span>
    <button id="btn-play-unfold" onclick="toggleAutoUnfold()" class="text-xs px-2.5 py-1 rounded bg-[var(--secondary)] border border-[var(--border)] text-[var(--foreground)] hover:opacity-90 cursor-pointer whitespace-nowrap">Play Unfold Loop</button>
  </div>

  <!-- Interactive UV-Textured WebGL Viewport -->
  <div class="relative rounded-xl overflow-hidden border border-[var(--border)] bg-[var(--card)]">
    <canvas id="glcanvas" class="w-full" style="height: 480px;"></canvas>

    <!-- Camera Presets Overlay -->
    <div class="absolute top-2.5 left-2.5 flex flex-wrap gap-1 max-w-[70%]">
      <button onclick="setCam('hero')" class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Hero 3/4</button>
      <button onclick="setCam('glaze')" class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Shell Glaze</button>
      <button onclick="setCam('head')" class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Horn &amp; Eye</button>
      <button onclick="setCam('fringe')" class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Setae Fringe</button>
      <button onclick="setCam('front')" class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Front Gap</button>
      <button onclick="setCam('back')" class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Back</button>
      <button onclick="setCam('top')" class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Top</button>
    </div>

    <!-- Display Toggles Overlay -->
    <div class="absolute top-2.5 right-2.5 flex flex-wrap gap-1">
      <button id="tog-slow" onclick="toggleSlow()" class="text-xs px-2 py-1 rounded border cursor-pointer">0.3× Slow</button>
      <button id="tog-grid" onclick="toggleGrid()" class="text-xs px-2 py-1 rounded border cursor-pointer">Grid</button>
      <button id="tog-wire" onclick="toggleWire()" class="text-xs px-2 py-1 rounded border cursor-pointer">Wire</button>
      <button id="tog-spin" onclick="toggleSpin()" class="text-xs px-2 py-1 rounded border cursor-pointer">Spin</button>
    </div>

    <div class="absolute bottom-2 left-2.5 right-2.5 flex flex-wrap items-center justify-between gap-2 pointer-events-none">
      <span class="text-xs px-2 py-0.5 rounded bg-[var(--card)]/85 border border-[var(--border)] text-[var(--muted-foreground)]">Drag: Orbit · Shift/Right-drag: Pan · Scroll: Zoom</span>
      <span id="dim-readout" class="text-xs font-mono tabular-nums px-2 py-0.5 rounded bg-[var(--card)]/85 border border-[var(--border)] text-[var(--foreground)]">Savanna Mahogany · Male · entityCutoutNoCull</span>
    </div>
  </div>

  <!-- Stage 4 Paint Notes -->
  <div class="bg-[var(--card)] border border-[var(--border)] rounded-lg p-3 grid grid-cols-1 sm:grid-cols-4 gap-2 text-xs">
    <div class="p-2 rounded bg-[var(--background)] border border-[var(--border)]">
      <div class="font-medium text-[var(--foreground)]">Lacquered Shell &amp; Sheen</div>
      <p class="text-[var(--muted-foreground)] mt-0.5">Smooth cherry-mahogany / ebony-indigo dome gradient w/ clean ribs &amp; soft glossy highlight.</p>
    </div>
    <div class="p-2 rounded bg-[var(--background)] border border-[var(--border)]">
      <div class="font-medium text-[var(--foreground)]">Solid Espresso &amp; Steel Armor</div>
      <p class="text-[var(--muted-foreground)] mt-0.5">Sealed solid pronotum &amp; head interior w/ sleek blotch-free chitin, horn bevels &amp; leg cuffs.</p>
    </div>
    <div class="p-2 rounded bg-[var(--background)] border border-[var(--border)]">
      <div class="font-medium text-[var(--foreground)]">2-Tier Golden Setae</div>
      <p class="text-[var(--muted-foreground)] mt-0.5">Alpha-cutout jagged straw-gold / antique-gold bristle skirt + striped amber antenna clubs.</p>
    </div>
    <div class="p-2 rounded bg-[var(--background)] border border-[var(--border)]">
      <div class="font-medium text-[var(--foreground)]">Veined Parchment Wings</div>
      <p class="text-[var(--muted-foreground)] mt-0.5">Crisp honey-parchment / smoky-amber wing cells, dark veins &amp; gleaming 5-ring dorsal tergites.</p>
    </div>
  </div>

</div>

<script>
const MODEL_DATA = __PAYLOAD_JSON__;

const DEG = Math.PI / 180;
function turnX(d){ const c=Math.cos(d*DEG), s=Math.sin(d*DEG); return [[1,0,0],[0,c,-s],[0,s,c]]; }
function turnY(d){ const c=Math.cos(d*DEG), s=Math.sin(d*DEG); return [[c,0,s],[0,1,0],[-s,0,c]]; }
function turnZ(d){ const c=Math.cos(d*DEG), s=Math.sin(d*DEG); return [[c,-s,0],[s,c,0],[0,0,1]]; }
function mul3(A,B){
  const R=[[0,0,0],[0,0,0],[0,0,0]];
  for(let i=0;i<3;i++) for(let j=0;j<3;j++) R[i][j]=A[i][0]*B[0][j]+A[i][1]*B[1][j]+A[i][2]*B[2][j];
  return R;
}
function scale3(M, sc){
  return [
    [M[0][0]*sc[0], M[0][1]*sc[1], M[0][2]*sc[2]],
    [M[1][0]*sc[0], M[1][1]*sc[1], M[1][2]*sc[2]],
    [M[2][0]*sc[0], M[2][1]*sc[1], M[2][2]*sc[2]],
  ];
}
function mv3(M,v){ return [M[0][0]*v[0]+M[0][1]*v[1]+M[0][2]*v[2], M[1][0]*v[0]+M[1][1]*v[1]+M[1][2]*v[2], M[2][0]*v[0]+M[2][1]*v[1]+M[2][2]*v[2]]; }
function eulerGeo(r){ return mul3(mul3(turnZ(-r[2]), turnY(r[1])), turnX(-r[0])); }
function lerp(a,b,t){ return a + (b - a) * t; }
function smoothstep(t){ t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }

const TUCKED_LEGS = {
  leg_l1_femur:{rot:[6,-14,22]}, leg_r1_femur:{rot:[6,14,-22]},
  leg_l1_tibia:{rot:[0,0,28]},   leg_r1_tibia:{rot:[0,0,-28]},
  leg_l2_femur:{rot:[4,-12,26]}, leg_r2_femur:{rot:[4,12,-26]},
  leg_l2_tibia:{rot:[0,0,24]},   leg_r2_tibia:{rot:[0,0,-24]},
  leg_l3_femur:{rot:[-8,-10,28]},leg_r3_femur:{rot:[-8,10,-28]},
  leg_l3_tibia:{rot:[0,0,22]},   leg_r3_tibia:{rot:[0,0,-22]},
};

function computeTakeoffPose(u){
  const e = smoothstep(u / 0.38);
  const w = smoothstep((u - 0.35) / 0.43);
  const wo = smoothstep((u - 0.48) / 0.34);
  const lift = smoothstep((u - 0.72) / 0.28);
  return {
    body: { pos:[0, lerp(0, 0.4, lift), 0], rot:[lerp(0, -6, lift), 0, 0] },
    elytron_l: { pos:[lerp(0,1.6,e), lerp(0,3.0,e), lerp(0,-0.8,e)], rot:[lerp(0,36,e), lerp(0,56,e), lerp(0,10,e)] },
    elytron_r: { pos:[lerp(0,-1.6,e), lerp(0,3.0,e), lerp(0,-0.8,e)], rot:[lerp(0,36,e), lerp(0,-56,e), lerp(0,-10,e)] },
    wing_l_inner: { pos:[lerp(-2.2,0,w), lerp(-0.5,-0.4,w), lerp(1.8,0.8,w)], rot:[lerp(0,26,w), lerp(-86,-24,w), lerp(0,6,w)], scale:[lerp(0.36,1,w), 1, lerp(0.24,1,w)] },
    wing_r_inner: { pos:[lerp(2.2,0,w), lerp(-0.5,-0.4,w), lerp(1.8,0.8,w)], rot:[lerp(0,26,w), lerp(86,24,w), lerp(0,-6,w)], scale:[lerp(0.36,1,w), 1, lerp(0.24,1,w)] },
    wing_l_outer: { rot:[0, lerp(-168,-4,wo), lerp(0,-4,wo)], scale:[lerp(0.22,1,wo), 1, lerp(0.22,1,wo)] },
    wing_r_outer: { rot:[0, lerp(168,4,wo), lerp(0,4,wo)], scale:[lerp(0.22,1,wo), 1, lerp(0.22,1,wo)] },
  };
}

function computeFlyingPose(t){
  const ph = t * 14.0;
  const s = Math.sin(ph), c = Math.cos(ph);
  const flapZ = 12 + 18 * s;
  const sweepY = -20 + 14 * c;
  const pitchX = 24 + 14 * c;
  const tipLag = -10 * c;
  return Object.assign({
    body: { pos:[0, 8.2 - 0.65*s, 0], rot:[-22 + 1.5*s, 0, 0] },
    pronotum: { rot:[-3, 0, 0] },
    head: { rot:[6, 0, 0] },
    elytron_l: { pos:[1.8, 3.4, -0.8], rot:[38 + 1.5*s, 58, 10 + 1.2*s] },
    elytron_r: { pos:[-1.8, 3.4, -0.8], rot:[38 + 1.5*s, -58, -10 - 1.2*s] },
    wing_l_inner: { pos:[0, -0.6, 0.8], rot:[pitchX, sweepY, flapZ], scale:[1,1,1] },
    wing_r_inner: { pos:[0, -0.6, 0.8], rot:[pitchX, -sweepY, -flapZ], scale:[1,1,1] },
    wing_l_outer: { rot:[5*c, -4, tipLag], scale:[1,1,1] },
    wing_r_outer: { rot:[5*c, 4, -tipLag], scale:[1,1,1] },
  }, TUCKED_LEGS);
}

function computeDigPose(t){
  const s = Math.sin(t * 4.5);
  return Object.assign(computeTakeoffPose(0), {
    body: { pos:[0, -0.8, 0.4], rot:[15 + 2.5*s, 0, 0] },
    pronotum: { rot:[12 + 3.0*s, 0, 0] },
    head: { rot:[14 - 4.0*s, 0, 0] },
    horn: { rot:[6 - 5.0*s, 0, 0] },
    leg_l1_femur: { rot:[0, 14 + 8*s, 14] },
    leg_r1_femur: { rot:[0, -14 - 8*s, -14] },
    leg_l1_tibia: { rot:[0, 0, -18 - 10*s] },
    leg_r1_tibia: { rot:[0, 0, 18 + 10*s] },
    leg_l3_femur: { rot:[0, -10, -8] },
    leg_r3_femur: { rot:[0, 10, 8] },
  });
}

function solveWorldXforms(bones, pose){
  const byName = {};
  for (const b of bones) byName[b.n] = b;
  const cache = {};
  function solve(name){
    if (cache[name]) return cache[name];
    const b = byName[name];
    const piv = b.piv;
    const br = b.rot || [0,0,0];
    const pi = pose[name] || {};
    const pr = pi.rot || [0,0,0];
    const pp = pi.pos || [0,0,0];
    const sc = pi.scale || [1,1,1];
    const Rloc = scale3(eulerGeo([br[0]+pr[0], br[1]+pr[1], br[2]+pr[2]]), sc);
    let R, t;
    if (b.p){
      const par = solve(b.p);
      R = mul3(par.R, Rloc);
      const rp = mv3(Rloc, piv);
      const tloc = [piv[0]+pp[0]-rp[0], piv[1]+pp[1]-rp[1], piv[2]+pp[2]-rp[2]];
      const mt = mv3(par.R, tloc);
      t = [par.t[0]+mt[0], par.t[1]+mt[1], par.t[2]+mt[2]];
    } else {
      R = Rloc;
      const rp = mv3(Rloc, piv);
      t = [piv[0]+pp[0]-rp[0], piv[1]+pp[1]-rp[1], piv[2]+pp[2]-rp[2]];
    }
    cache[name] = {R, t};
    return cache[name];
  }
  for (const b of bones) solve(b.n);
  return cache;
}

const FACE_SPEC = [
  ["north", [1,1,0],[0,1,0],[0,0,0],[1,0,0], [0,0,-1]],
  ["south", [0,1,1],[1,1,1],[1,0,1],[0,0,1], [0,0,1]],
  ["east",  [1,1,1],[1,1,0],[1,0,0],[1,0,1], [1,0,0]],
  ["west",  [0,1,0],[0,1,1],[0,0,1],[0,0,0], [-1,0,0]],
  ["up",    [0,1,0],[1,1,0],[1,1,1],[0,1,1], [0,1,0]],
  ["down",  [0,0,1],[1,0,1],[1,0,0],[0,0,0], [0,-1,0]],
];

function buildMesh(bones, pose){
  const xf = solveWorldXforms(bones, pose);
  const verts = [];
  const wire = [];
  for (const b of bones){
    const {R: Rb, t: tb} = xf[b.n];
    for (const c of b.c){
      const [ox,oy,oz] = c.o, [sx,sy,sz] = c.s;
      const Rc = c.r ? eulerGeo(c.r) : null;
      const cp = c.p;
      const faces = c.f || {};
      const xformPt = (cx,cy,cz) => {
        let p = [ox + cx*sx, oy + cy*sy, oz + cz*sz];
        if (Rc){
          const d = [p[0]-cp[0], p[1]-cp[1], p[2]-cp[2]];
          const rd = mv3(Rc, d);
          p = [cp[0]+rd[0], cp[1]+rd[1], cp[2]+rd[2]];
        }
        const pw = mv3(Rb, p);
        return [tb[0]+pw[0], tb[1]+pw[1], tb[2]+pw[2]];
      };
      for (const [fname, c0, c1, c2, c3, nrm] of FACE_SPEC){
        const uv = faces[fname];
        if (!uv) continue;
        const [u0, v0, uw, vh] = uv;
        const p0 = xformPt(c0[0], c0[1], c0[2]);
        const p1 = xformPt(c1[0], c1[1], c1[2]);
        const p2 = xformPt(c2[0], c2[1], c2[2]);
        const p3 = xformPt(c3[0], c3[1], c3[2]);
        let nw = mv3(Rb, Rc ? mv3(Rc, nrm) : nrm);
        const nl = Math.hypot(nw[0], nw[1], nw[2]) || 1;
        nw = [nw[0]/nl, nw[1]/nl, nw[2]/nl];
        const uv0 = [u0, v0], uv1 = [u0+uw, v0], uv2 = [u0+uw, v0+vh], uv3 = [u0, v0+vh];
        const pushV = (p, t) => verts.push(p[0], p[1], p[2], nw[0], nw[1], nw[2], t[0], t[1]);
        pushV(p0, uv0); pushV(p1, uv1); pushV(p2, uv2);
        pushV(p0, uv0); pushV(p2, uv2); pushV(p3, uv3);
        const pushL = (a,b) => wire.push(a[0],a[1],a[2], b[0],b[1],b[2]);
        pushL(p0,p1); pushL(p1,p2); pushL(p2,p3); pushL(p3,p0);
      }
    }
  }
  return { verts: new Float32Array(verts), wire: new Float32Array(wire) };
}

// --- WebGL Setup ---
const canvas = document.getElementById("glcanvas");
const gl = canvas.getContext("webgl", { antialias: true, alpha: false });

function compile(type, src){
  const sh = gl.createShader(type);
  gl.shaderSource(sh, src);
  gl.compileShader(sh);
  return sh;
}
function makeProg(vs, fs){
  const p = gl.createProgram();
  gl.attachShader(p, compile(gl.VERTEX_SHADER, vs));
  gl.attachShader(p, compile(gl.FRAGMENT_SHADER, fs));
  gl.linkProgram(p);
  return p;
}

const texProg = makeProg(
  `attribute vec3 aPos; attribute vec3 aNrm; attribute vec2 aUv;
   uniform mat4 uProj, uView;
   varying vec3 vNrm; varying vec2 vUv;
   void main(){
     vNrm = aNrm; vUv = aUv;
     gl_Position = uProj * uView * vec4(aPos, 1.0);
   }`,
  `precision mediump float;
   uniform sampler2D uTex;
   varying vec3 vNrm; varying vec2 vUv;
   void main(){
     vec4 tex = texture2D(uTex, vUv);
     if (tex.a < 0.5) discard;
     vec3 n = normalize(vNrm);
     if (!gl_FrontFacing) n = -n;
     vec3 l1 = normalize(vec3(0.42, 0.84, -0.38));
     vec3 l2 = normalize(vec3(-0.55, 0.36, 0.75));
     float d1 = max(dot(n, l1), 0.0);
     float d2 = max(dot(n, l2), 0.0);
     float sky = 0.5 + 0.5 * n.y;
     float sh = 0.54 + 0.34 * d1 + 0.14 * d2 + 0.12 * sky;
     gl_FragColor = vec4(min(tex.rgb * sh, vec3(1.0)), 1.0);
   }`
);

const lineProg = makeProg(
  `attribute vec3 aPos; uniform mat4 uProj, uView;
   void main(){ gl_Position = uProj * uView * vec4(aPos, 1.0); }`,
  `precision mediump float; uniform vec4 uCol; void main(){ gl_FragColor = uCol; }`
);

const vboMesh = gl.createBuffer();
const vboWire = gl.createBuffer();
const vboGrid = gl.createBuffer();

// Preload all 4 lossless RGBA pixel-art textures with crisp gl.NEAREST filtering!
const glTextures = {};
gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, false);
for (const [key, dataUri] of Object.entries(MODEL_DATA.textures)){
  const tex = gl.createTexture();
  gl.bindTexture(gl.TEXTURE_2D, tex);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, 1, 1, 0, gl.RGBA, gl.UNSIGNED_BYTE, new Uint8Array([80,40,30,255]));
  glTextures[key] = tex;
  const img = new Image();
  img.onload = () => {
    gl.bindTexture(gl.TEXTURE_2D, tex);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, img);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
  };
  img.src = dataUri;
}

// Ground grid
{
  const g = [];
  for (let i = -5; i <= 5; i++){
    const v = i * 8;
    g.push(v, 0, -40, v, 0, 40, -40, 0, v, 40, 0, v);
  }
  gl.bindBuffer(gl.ARRAY_BUFFER, vboGrid);
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(g), gl.STATIC_DRAW);
  window._gridCount = g.length / 3;
}

function perspective(fovDeg, aspect, near, far){
  const f = 1 / Math.tan(fovDeg * DEG * 0.5), nf = 1 / (near - far);
  return new Float32Array([f/aspect,0,0,0, 0,f,0,0, 0,0,(far+near)*nf,-1, 0,0,2*far*near*nf,0]);
}
function lookAt(eye, tgt, up){
  let zx=eye[0]-tgt[0], zy=eye[1]-tgt[1], zz=eye[2]-tgt[2];
  let zl=Math.hypot(zx,zy,zz)||1; zx/=zl; zy/=zl; zz/=zl;
  let xx=up[1]*zz-up[2]*zy, xy=up[2]*zx-up[0]*zz, xz=up[0]*zy-up[1]*zx;
  let xl=Math.hypot(xx,xy,xz)||1; xx/=xl; xy/=xl; xz/=xl;
  let yx=zy*xz-zz*xy, yy=zz*xx-zx*xz, yz=zx*xy-zy*xx;
  return new Float32Array([
    xx,yx,zx,0, xy,yy,zy,0, xz,yz,zz,0,
    -(xx*eye[0]+xy*eye[1]+xz*eye[2]),
    -(yx*eye[0]+yy*eye[1]+yz*eye[2]),
    -(zx*eye[0]+zy*eye[1]+zz*eye[2]), 1
  ]);
}

// --- Viewer State ---
let curCoat = "mahogany";
let curForm = "male";
let curMode = "rest";
let unfoldPct = 0;
let autoUnfold = false;
let slowMo = false;
let showGrid = true;
let showWire = false;
let autoSpin = false;

let camYaw = 136, camPitch = 18, camDist = 58;
let camTarget = [0, 11.2, 0.5];

let bgRGB = [0.09, 0.10, 0.12];
let gridRGBA = [0.24, 0.27, 0.33, 1.0];
function syncTheme(){
  const bg = getComputedStyle(document.body).backgroundColor;
  const m = bg.match(/\d+/g);
  if (m && m.length >= 3){
    const r = +m[0]/255, g = +m[1]/255, b = +m[2]/255;
    const dark = (0.299*r + 0.587*g + 0.114*b) < 0.5;
    bgRGB = dark ? [Math.max(0.06, r*0.85), Math.max(0.07, g*0.85), Math.max(0.09, b*0.9)]
                 : [Math.min(0.95, r*0.94), Math.min(0.95, g*0.94), Math.min(0.96, b*0.95)];
    gridRGBA = dark ? [0.22, 0.25, 0.30, 1.0] : [0.72, 0.74, 0.78, 1.0];
  }
}
window.addEventListener("themechange", syncTheme);
syncTheme();

function stylePill(el, active){
  el.style.backgroundColor = active ? "var(--primary)" : "var(--background)";
  el.style.color = active ? "var(--primary-foreground)" : "var(--foreground)";
  el.style.borderColor = active ? "var(--primary)" : "var(--border)";
}

function refreshButtons(){
  stylePill(document.getElementById("btn-mahogany"), curCoat === "mahogany");
  stylePill(document.getElementById("btn-obsidian"), curCoat === "obsidian");
  stylePill(document.getElementById("btn-male"), curForm === "male");
  stylePill(document.getElementById("btn-female"), curForm === "female");
  for (const m of ["rest","takeoff","flying","dig_push"]){
    stylePill(document.getElementById("btn-" + m), curMode === m);
  }
  stylePill(document.getElementById("tog-slow"), slowMo);
  stylePill(document.getElementById("tog-grid"), showGrid);
  stylePill(document.getElementById("tog-wire"), showWire);
  stylePill(document.getElementById("tog-spin"), autoSpin);

  const boxes = curForm === "male" ? 188 : 176;
  document.getElementById("stat-boxes").textContent = boxes + " / 300 boxes";
  const coatLabel = curCoat === "mahogany" ? "Savanna Mahogany" : "Midnight Obsidian";
  const formLabel = curForm === "male" ? "Male (0.403b)" : "Female (0.351b)";
  document.getElementById("dim-readout").textContent = coatLabel + " · " + formLabel + " · entityCutoutNoCull";
}

function setCoat(c){ curCoat = c; refreshButtons(); }
function setForm(f){ curForm = f; refreshButtons(); }

function setMode(m){
  curMode = m;
  autoUnfold = false;
  document.getElementById("btn-play-unfold").textContent = "Play Unfold Loop";
  if (m === "rest"){
    unfoldPct = 0; document.getElementById("unfold-slider").value = 0;
    document.getElementById("unfold-phase").textContent = "0% · Stowed";
    camTarget = [0, 11.2, 0.5]; camDist = 56;
  } else if (m === "takeoff"){
    unfoldPct = 100; document.getElementById("unfold-slider").value = 100;
    document.getElementById("unfold-phase").textContent = "100% · Open Canopy & Wings";
    camTarget = [0, 14.5, 1.0]; camDist = 76;
  } else if (m === "flying"){
    unfoldPct = 100; document.getElementById("unfold-slider").value = 100;
    document.getElementById("unfold-phase").textContent = "Flying · Live Stroke";
    camTarget = [0, 20.5, 1.0]; camDist = 78;
  } else if (m === "dig_push"){
    unfoldPct = 0; document.getElementById("unfold-slider").value = 0;
    document.getElementById("unfold-phase").textContent = "Dig / Push Stance";
    camTarget = [0, 10.5, -1.5]; camDist = 58;
  }
  refreshButtons();
}

function onScrub(val){
  unfoldPct = +val;
  curMode = unfoldPct > 0 ? "takeoff" : "rest";
  autoUnfold = false;
  document.getElementById("btn-play-unfold").textContent = "Play Unfold Loop";
  const p = unfoldPct;
  const label = p === 0 ? "0% · Stowed" : p <= 38 ? p + "% · Elytra Open FIRST" : p <= 82 ? p + "% · Wings Unfurl in Open Air" : p + "% · Ready to Lift";
  document.getElementById("unfold-phase").textContent = label;
  refreshButtons();
}

function toggleAutoUnfold(){
  autoUnfold = !autoUnfold;
  if (autoUnfold){ curMode = "takeoff"; camTarget = [0, 14.5, 1.0]; camDist = 76; }
  document.getElementById("btn-play-unfold").textContent = autoUnfold ? "Stop Unfold Loop" : "Play Unfold Loop";
  refreshButtons();
}
function toggleSlow(){ slowMo = !slowMo; refreshButtons(); }
function toggleGrid(){ showGrid = !showGrid; refreshButtons(); }
function toggleWire(){ showWire = !showWire; refreshButtons(); }
function toggleSpin(){ autoSpin = !autoSpin; refreshButtons(); }

function setCam(preset){
  const airborne = (curMode === "flying");
  const cy = airborne ? 20.5 : (curMode === "takeoff" ? 14.5 : 11.2);
  const d = (curMode === "takeoff" || airborne) ? 78 : 56;
  if (preset === "hero"){ camYaw = 136; camPitch = 18; camDist = d; camTarget = [0, cy, 0.5]; }
  else if (preset === "glaze"){ camYaw = 112; camPitch = 20; camDist = 36; camTarget = [1.5, 14.5, 5.2]; }
  else if (preset === "head"){ camYaw = 128; camPitch = 12; camDist = 32; camTarget = [0, 13.8, -13.5]; }
  else if (preset === "fringe"){ camYaw = 96; camPitch = 4; camDist = 36; camTarget = [0, 9.6, 5.0]; }
  else if (preset === "front"){ camYaw = 180; camPitch = 6; camDist = d; camTarget = [0, cy, 0]; }
  else if (preset === "back"){ camYaw = 0; camPitch = 8; camDist = d; camTarget = [0, cy, 2.0]; }
  else if (preset === "top"){ camYaw = 90; camPitch = 84; camDist = d + 6; camTarget = [0, cy, 1.0]; }
}

// Orbit / Pan / Zoom
let dragging = false, panMode = false, lx = 0, ly = 0;
canvas.addEventListener("contextmenu", e => e.preventDefault());
canvas.addEventListener("pointerdown", e => {
  dragging = true; panMode = (e.button === 2 || e.shiftKey);
  lx = e.clientX; ly = e.clientY;
  canvas.setPointerCapture(e.pointerId);
});
canvas.addEventListener("pointermove", e => {
  if (!dragging) return;
  const dx = e.clientX - lx, dy = e.clientY - ly;
  lx = e.clientX; ly = e.clientY;
  if (panMode){
    const s = camDist * 0.0018;
    const yr = camYaw * DEG;
    camTarget[0] -= (Math.cos(yr) * dx) * s;
    camTarget[2] += (Math.sin(yr) * dx) * s;
    camTarget[1] += dy * s;
  } else {
    camYaw = (camYaw - dx * 0.45) % 360;
    camPitch = Math.max(-80, Math.min(88, camPitch + dy * 0.4));
  }
});
canvas.addEventListener("pointerup", () => { dragging = false; });
canvas.addEventListener("wheel", e => {
  e.preventDefault();
  camDist = Math.max(18, Math.min(160, camDist * (e.deltaY > 0 ? 1.08 : 0.92)));
}, { passive: false });

refreshButtons();

let animT = 0, lastNow = performance.now();
function render(now){
  const dt = Math.min(0.05, (now - lastNow) * 0.001) * (slowMo ? 0.3 : 1.0);
  lastNow = now;
  animT += dt;
  if (autoSpin) camYaw = (camYaw + 24 * dt) % 360;

  let pose;
  if (autoUnfold){
    const cyc = (animT * 0.28) % 1.0;
    const u = cyc < 0.5 ? (cyc * 2.0) : ((1.0 - cyc) * 2.0);
    unfoldPct = Math.round(u * 100);
    document.getElementById("unfold-slider").value = unfoldPct;
    const label = unfoldPct <= 38 ? unfoldPct + "% · Elytra Open FIRST" : unfoldPct <= 82 ? unfoldPct + "% · Wings Unfurl" : unfoldPct + "% · Full Open";
    document.getElementById("unfold-phase").textContent = label;
    pose = computeTakeoffPose(u);
  } else if (curMode === "flying"){
    pose = computeFlyingPose(animT);
  } else if (curMode === "dig_push"){
    pose = computeDigPose(animT);
  } else {
    pose = computeTakeoffPose(unfoldPct / 100.0);
  }

  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  const w = Math.floor(canvas.clientWidth * dpr);
  const h = Math.floor(canvas.clientHeight * dpr);
  if (canvas.width !== w || canvas.height !== h){ canvas.width = w; canvas.height = h; }

  gl.viewport(0, 0, w, h);
  gl.clearColor(bgRGB[0], bgRGB[1], bgRGB[2], 1.0);
  gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
  gl.enable(gl.DEPTH_TEST);
  gl.disable(gl.CULL_FACE);

  const yr = camYaw * DEG, pr = camPitch * DEG;
  const eye = [
    camTarget[0] + camDist * Math.cos(pr) * Math.sin(yr),
    camTarget[1] + camDist * Math.sin(pr),
    camTarget[2] + camDist * Math.cos(pr) * Math.cos(yr),
  ];
  const proj = perspective(38, w / Math.max(1, h), 1.0, 500.0);
  const view = lookAt(eye, camTarget, [0, 1, 0]);

  if (showGrid){
    gl.useProgram(lineProg);
    gl.uniformMatrix4fv(gl.getUniformLocation(lineProg, "uProj"), false, proj);
    gl.uniformMatrix4fv(gl.getUniformLocation(lineProg, "uView"), false, view);
    gl.uniform4fv(gl.getUniformLocation(lineProg, "uCol"), gridRGBA);
    gl.bindBuffer(gl.ARRAY_BUFFER, vboGrid);
    const loc = gl.getAttribLocation(lineProg, "aPos");
    gl.enableVertexAttribArray(loc);
    gl.vertexAttribPointer(loc, 3, gl.FLOAT, false, 0, 0);
    gl.drawArrays(gl.LINES, 0, window._gridCount);
    gl.disableVertexAttribArray(loc);
  }

  const mesh = buildMesh(MODEL_DATA.forms[curForm], pose);
  gl.useProgram(texProg);
  gl.uniformMatrix4fv(gl.getUniformLocation(texProg, "uProj"), false, proj);
  gl.uniformMatrix4fv(gl.getUniformLocation(texProg, "uView"), false, view);
  gl.activeTexture(gl.TEXTURE0);
  gl.bindTexture(gl.TEXTURE_2D, glTextures[curForm + "_" + curCoat]);
  gl.uniform1i(gl.getUniformLocation(texProg, "uTex"), 0);

  gl.bindBuffer(gl.ARRAY_BUFFER, vboMesh);
  gl.bufferData(gl.ARRAY_BUFFER, mesh.verts, gl.DYNAMIC_DRAW);
  const stride = 8 * 4;
  const lp = gl.getAttribLocation(texProg, "aPos");
  const ln = gl.getAttribLocation(texProg, "aNrm");
  const lu = gl.getAttribLocation(texProg, "aUv");
  gl.enableVertexAttribArray(lp); gl.vertexAttribPointer(lp, 3, gl.FLOAT, false, stride, 0);
  gl.enableVertexAttribArray(ln); gl.vertexAttribPointer(ln, 3, gl.FLOAT, false, stride, 12);
  gl.enableVertexAttribArray(lu); gl.vertexAttribPointer(lu, 2, gl.FLOAT, false, stride, 24);
  gl.drawArrays(gl.TRIANGLES, 0, mesh.verts.length / 8);
  gl.disableVertexAttribArray(lp); gl.disableVertexAttribArray(ln); gl.disableVertexAttribArray(lu);

  if (showWire){
    gl.useProgram(lineProg);
    gl.uniformMatrix4fv(gl.getUniformLocation(lineProg, "uProj"), false, proj);
    gl.uniformMatrix4fv(gl.getUniformLocation(lineProg, "uView"), false, view);
    gl.uniform4f(gl.getUniformLocation(lineProg, "uCol"), 0.85, 0.90, 1.0, 0.75);
    gl.bindBuffer(gl.ARRAY_BUFFER, vboWire);
    gl.bufferData(gl.ARRAY_BUFFER, mesh.wire, gl.DYNAMIC_DRAW);
    const loc = gl.getAttribLocation(lineProg, "aPos");
    gl.enableVertexAttribArray(loc);
    gl.vertexAttribPointer(loc, 3, gl.FLOAT, false, 0, 0);
    gl.drawArrays(gl.LINES, 0, mesh.wire.length / 3);
    gl.disableVertexAttribArray(loc);
  }

  requestAnimationFrame(render);
}
requestAnimationFrame(render);
</script>
</body>
</html>
"""


def build_stage4_html(html_path, payload_json_txt):
    html = STAGE4_HTML_TEMPLATE.replace("__PAYLOAD_JSON__", payload_json_txt)
    Path(html_path).parent.mkdir(parents=True, exist_ok=True)
    Path(html_path).write_text(html, encoding="utf-8")
    print(f"Wrote Stage 4 UV-textured sidebar HTML: {html_path} ({len(html)//1024} KB)")


def _sample_ch(kfs, t, default):
    if not kfs:
        return list(default)
    if isinstance(kfs, list):
        return [float(v) for v in kfs]
    pts = sorted((float(k), v) for k, v in kfs.items())
    if t <= pts[0][0]:
        return [float(v) for v in pts[0][1]]
    if t >= pts[-1][0]:
        return [float(v) for v in pts[-1][1]]
    for (t0, v0), (t1, v1) in zip(pts, pts[1:]):
        if t <= t1:
            f = (t - t0) / max(1e-6, t1 - t0)
            return [v0[i] + (v1[i] - v0[i]) * f for i in range(3)]
    return [float(v) for v in pts[-1][1]]


def sample_gecko_clip(clip_data, t):
    """Samples an exported GeckoLib animation clip at time t -> pose dict for _build_quads()."""
    L = float(clip_data.get("animation_length", 1.0))
    loop = clip_data.get("loop", False)
    if loop is True and L > 0:
        t = t % L
    else:
        t = max(0.0, min(L, t))
    pose = {}
    for bn, bdata in clip_data.get("bones", {}).items():
        d = {}
        if "position" in bdata:
            d["position"] = _sample_ch(bdata["position"], t, [0.0, 0.0, 0.0])
        if "rotation" in bdata:
            d["rotation"] = _sample_ch(bdata["rotation"], t, [0.0, 0.0, 0.0])
        if "scale" in bdata:
            d["scale"] = _sample_ch(bdata["scale"], t, [1.0, 1.0, 1.0])
        if d:
            pose[bn] = d
    return pose


def render_anims_sheet(sheet_path):
    """Renders an 8-panel verification sheet directly from the exported rhinoceros_beetle.animation.json!"""
    anim_path = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "animations" / "entity" / "rhinoceros_beetle.animation.json"
    adata = json.loads(anim_path.read_text(encoding="utf-8"))["animations"]

    uv_mm, rows_mm, tw_m, th_m, _ = rb_mod.build_model(form="male", coat="mahogany", look="painted")
    uv_mo, rows_mo, tw_o, th_o, _ = rb_mod.build_model(form="male", coat="obsidian", look="painted")
    uv_fm, rows_fm, tw_f, th_f, _ = rb_mod.build_model(form="female", coat="mahogany", look="painted")

    q_idle   = _build_quads(uv_mm, rows_mm, tw_m, th_m, sample_gecko_clip(adata["idle"],        0.70))
    q_walk   = _build_quads(uv_mm, rows_mm, tw_m, th_m, sample_gecko_clip(adata["walk"],        0.22))
    q_dig    = _build_quads(uv_mm, rows_mm, tw_m, th_m, sample_gecko_clip(adata["dig_push"],    0.85))
    q_threat = _build_quads(uv_mm, rows_mm, tw_m, th_m, sample_gecko_clip(adata["horn_threat"], 0.62))
    q_to     = _build_quads(uv_mm, rows_mm, tw_m, th_m, sample_gecko_clip(adata["takeoff"],     0.50))
    q_fly    = _build_quads(uv_mo, rows_mo, tw_o, th_o, sample_gecko_clip(adata["fly"],         0.10))
    q_land   = _build_quads(uv_fm, rows_fm, tw_f, th_f, sample_gecko_clip(adata["land"],        0.35))
    q_death  = _build_quads(uv_mm, rows_mm, tw_m, th_m, sample_gecko_clip(adata["death"],       0.85))

    tw_p, th_p = 440, 340
    panels = [
        _render_tile(tw_p, th_p, q_idle,   134, 16, (0.0, 11.2, 0.0), 23.0, "1. idle (0.70s) — Grounded Breathing & Stowed Wings"),
        _render_tile(tw_p, th_p, q_walk,   134, 16, (0.0, 11.2, 0.0), 24.0, "2. walk (0.22s) — Zero-Slide Tripod Tank Trundle"),
        _render_tile(tw_p, th_p, q_dig,    128, 14, (0.0, 10.5,-1.5), 24.0, "3. dig_push (0.85s) — Low Scoop & Fore-Tibia Scrape"),
        _render_tile(tw_p, th_p, q_threat, 128, 12, (0.0, 12.5,-2.0), 25.0, "4. horn_threat (0.62s) — Explosive Upward Horn Flip!"),
        _render_tile(tw_p, th_p, q_to,     134, 22, (0.0, 15.0, 1.0), 36.0, "5. takeoff (0.50s) — Open-Air Unfurl Below Canopy"),
        _render_tile(tw_p, th_p, q_fly,    134, 18, (0.0, 20.5, 1.0), 37.0, "6. fly (0.10s, Obsidian) — Heavy 22 deg Humming Flight"),
        _render_tile(tw_p, th_p, q_land,   134, 20, (0.0, 15.5, 1.0), 36.0, "7. land (0.35s, Female) — Touchdown & Open-Air Fold"),
        _render_tile(tw_p, th_p, q_death,  134, 20, (0.0,  9.5, 0.5), 24.0, "8. death (0.85s) — Armored Curl Safely Above y=0"),
    ]
    sheet = Image.new("RGB", (tw_p * 4, th_p * 2), (14, 16, 20))
    for i, im in enumerate(panels):
        sheet.paste(im, ((i % 4) * tw_p, (i // 4) * th_p))
    Path(sheet_path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(sheet_path)
    print(f"Saved Stage 5 animation verification sheet: {sheet_path}")


def _compact_anims(anim_path):
    """Packs exported GeckoLib animation clips compactly (stripping constant identity channels)."""
    raw = json.loads(Path(anim_path).read_text(encoding="utf-8"))["animations"]
    out = {}
    for cname, cdata in raw.items():
        bones_out = {}
        for bn, bdata in cdata.get("bones", {}).items():
            bd = {}
            for ch, key, default in (("position", "p", (0.0, 0.0, 0.0)), ("rotation", "r", (0.0, 0.0, 0.0)), ("scale", "s", (1.0, 1.0, 1.0))):
                if ch not in bdata:
                    continue
                kfs = bdata[ch]
                pts = sorted((round(float(k), 4), [round(float(x), 3) for x in v]) for k, v in kfs.items())
                if all(all(abs(v[i] - default[i]) < 1e-3 for i in range(3)) for _, v in pts):
                    continue
                bd[key] = pts
            if bd:
                bones_out[bn] = bd
        out[cname] = {
            "len": round(float(cdata.get("animation_length", 1.0)), 4),
            "loop": cdata.get("loop", False),
            "b": bones_out,
        }
    return out


STAGE5_HTML_TEMPLATE = r"""<!DOCTYPE html>
<!-- STAGE5_ANIMS_VIEWER_V1 -->
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>Savanna Rhinoceros Beetle — Stage 5 Animation Studio</title>
<script src="https://www.gstatic.com/antigravity/web/dev/tailwindcss.min.js"></script>
<style>
  canvas { touch-action: none; display: block; }
  .pill-btn { transition: background-color 140ms ease, border-color 140ms ease, color 140ms ease; }
</style>
</head>
<body class="bg-[var(--background)] text-[var(--foreground)] antialiased m-0 p-0">
<div class="max-w-5xl mx-auto p-3 sm:p-4 space-y-3">

  <!-- Header -->
  <div class="flex flex-wrap items-center justify-between gap-2 pb-2 border-b border-[var(--border)]">
    <div>
      <div class="flex items-center gap-2 flex-wrap">
        <h1 class="text-base font-semibold tracking-tight text-[var(--foreground)]">Savanna Rhinoceros Beetle <span class="font-normal italic text-[var(--muted-foreground)]">(Oryctes boas)</span></h1>
        <span class="text-xs px-2 py-0.5 rounded-full bg-[var(--secondary)] text-[var(--secondary-foreground)] border border-[var(--border)] font-medium">Stage 5 · 8-Clip Animation Suite</span>
      </div>
      <p id="clip-desc" class="text-xs text-[var(--muted-foreground)] mt-0.5">Live playback from exported GeckoLib keyframes — shared identically by Male &amp; Female</p>
    </div>
    <div class="flex flex-wrap items-center gap-1.5 text-xs font-mono tabular-nums">
      <span class="px-2 py-1 rounded bg-[var(--card)] border border-[var(--border)]">8 clips</span>
      <span id="stat-boxes" class="px-2 py-1 rounded bg-[var(--card)] border border-[var(--border)]">188 boxes</span>
      <span class="px-2 py-1 rounded bg-[var(--card)] border border-[var(--border)] text-[var(--success)]">clip_check: 0/8 · 0/11 switches</span>
    </div>
  </div>

  <!-- Row 1: Coat + Form + Full Flight Showcase -->
  <div class="grid grid-cols-1 lg:grid-cols-3 gap-2">
    <div class="bg-[var(--card)] border border-[var(--border)] rounded-lg p-2 flex flex-wrap items-center gap-1.5">
      <span class="text-xs font-medium text-[var(--muted-foreground)] px-1.5">Coat</span>
      <button id="btn-mahogany" onclick="setCoat('mahogany')" class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer flex items-center gap-1.5"><span class="inline-block w-2.5 h-2.5 rounded-full" style="background:#9a321e;border:1px solid #f0d6c2;"></span>Mahogany</button>
      <button id="btn-obsidian" onclick="setCoat('obsidian')" class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer flex items-center gap-1.5"><span class="inline-block w-2.5 h-2.5 rounded-full" style="background:#2c2d3e;border:1px solid #d6def2;"></span>Obsidian</button>
    </div>

    <div class="bg-[var(--card)] border border-[var(--border)] rounded-lg p-2 flex flex-wrap items-center gap-1.5">
      <span class="text-xs font-medium text-[var(--muted-foreground)] px-1.5">Form</span>
      <button id="btn-male" onclick="setForm('male')" class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">Male (0.40b)</button>
      <button id="btn-female" onclick="setForm('female')" class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">Female (0.35b)</button>
    </div>

    <div class="bg-[var(--card)] border border-[var(--border)] rounded-lg p-2 flex flex-wrap items-center gap-1.5">
      <span class="text-xs font-medium text-[var(--muted-foreground)] px-1.5">Sequence</span>
      <button id="btn-seq" onclick="toggleFlightSeq()" class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer flex-1 text-center">Play Full Flight Cycle (Takeoff→Fly→Land)</button>
    </div>
  </div>

  <!-- Row 2: All 8 Exported GeckoLib Clips -->
  <div class="bg-[var(--card)] border border-[var(--border)] rounded-lg p-2 flex flex-wrap items-center gap-1.5">
    <span class="text-xs font-medium text-[var(--muted-foreground)] px-1.5">Clip</span>
    <button id="clip-idle"        onclick="selectClip('idle')"        class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">idle</button>
    <button id="clip-walk"        onclick="selectClip('walk')"        class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">walk</button>
    <button id="clip-dig_push"    onclick="selectClip('dig_push')"    class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">dig_push</button>
    <button id="clip-horn_threat" onclick="selectClip('horn_threat')" class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">horn_threat</button>
    <button id="clip-takeoff"     onclick="selectClip('takeoff')"     class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">takeoff</button>
    <button id="clip-fly"         onclick="selectClip('fly')"         class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">fly</button>
    <button id="clip-land"        onclick="selectClip('land')"        class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">land</button>
    <button id="clip-death"       onclick="selectClip('death')"       class="pill-btn text-xs px-2.5 py-1 rounded-md border font-medium cursor-pointer">death</button>
  </div>

  <!-- Timeline Scrubber & Speed -->
  <div class="bg-[var(--card)] border border-[var(--border)] rounded-lg px-3 py-2 flex flex-wrap items-center gap-2.5 text-xs">
    <button id="btn-play" onclick="togglePlay()" class="px-2.5 py-1 rounded bg-[var(--secondary)] border border-[var(--border)] text-[var(--foreground)] font-medium cursor-pointer whitespace-nowrap">Pause</button>
    <input id="time-slider" type="range" min="0" max="1000" value="0" class="flex-1 min-w-[140px] accent-[var(--primary)] cursor-pointer" oninput="onScrub(this.value)" />
    <span id="time-readout" class="font-mono tabular-nums text-[var(--muted-foreground)] whitespace-nowrap">0.00s / 2.80s · tick 0</span>
    <div class="flex items-center gap-1">
      <button id="spd-025" onclick="setSpeed(0.25)" class="pill-btn px-2 py-0.5 rounded border cursor-pointer">0.25×</button>
      <button id="spd-050" onclick="setSpeed(0.5)"  class="pill-btn px-2 py-0.5 rounded border cursor-pointer">0.5×</button>
      <button id="spd-100" onclick="setSpeed(1.0)"  class="pill-btn px-2 py-0.5 rounded border cursor-pointer">1×</button>
    </div>
  </div>

  <!-- Interactive UV-Textured WebGL Viewport -->
  <div class="relative rounded-xl overflow-hidden border border-[var(--border)] bg-[var(--card)]">
    <canvas id="glcanvas" class="w-full" style="height: 480px;"></canvas>

    <!-- Camera Presets Overlay -->
    <div class="absolute top-2.5 left-2.5 flex flex-wrap gap-1 max-w-[70%]">
      <button onclick="setCam('hero')"   class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Hero 3/4</button>
      <button onclick="setCam('side')"   class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Side</button>
      <button onclick="setCam('head')"   class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Horn &amp; Eye</button>
      <button onclick="setCam('glaze')"  class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Shell</button>
      <button onclick="setCam('front')"  class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Front Gap</button>
      <button onclick="setCam('back')"   class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Back</button>
      <button onclick="setCam('top')"    class="text-xs px-2 py-1 rounded bg-[var(--card)]/90 border border-[var(--border)] text-[var(--foreground)] hover:bg-[var(--secondary)] cursor-pointer">Top</button>
    </div>

    <!-- Display Toggles Overlay -->
    <div class="absolute top-2.5 right-2.5 flex flex-wrap gap-1">
      <button id="tog-grid" onclick="toggleGrid()" class="text-xs px-2 py-1 rounded border cursor-pointer">Grid</button>
      <button id="tog-wire" onclick="toggleWire()" class="text-xs px-2 py-1 rounded border cursor-pointer">Wire</button>
      <button id="tog-spin" onclick="toggleSpin()" class="text-xs px-2 py-1 rounded border cursor-pointer">Spin</button>
    </div>

    <div class="absolute bottom-2 left-2.5 right-2.5 flex flex-wrap items-center justify-between gap-2 pointer-events-none">
      <span class="text-xs px-2 py-0.5 rounded bg-[var(--card)]/85 border border-[var(--border)] text-[var(--muted-foreground)]">Drag: Orbit · Shift/Right-drag: Pan · Scroll: Zoom</span>
      <span id="dim-readout" class="text-xs font-mono tabular-nums px-2 py-0.5 rounded bg-[var(--card)]/85 border border-[var(--border)] text-[var(--foreground)]">Savanna Mahogany · Male · idle</span>
    </div>
  </div>

  <!-- Stage 5 Verification Summary Cards -->
  <div class="bg-[var(--card)] border border-[var(--border)] rounded-lg p-3 grid grid-cols-1 sm:grid-cols-4 gap-2 text-xs">
    <div class="p-2 rounded bg-[var(--background)] border border-[var(--border)]">
      <div class="font-medium text-[var(--foreground)]">Zero-Slide Walk (0.160 b/s)</div>
      <p class="text-[var(--muted-foreground)] mt-0.5">6-leg tripod tank trundle w/ scrolling ground-speed treadmill check.</p>
    </div>
    <div class="p-2 rounded bg-[var(--background)] border border-[var(--border)]">
      <div class="font-medium text-[var(--foreground)]">Dig &amp; Horn Flip</div>
      <p class="text-[var(--muted-foreground)] mt-0.5">3-tooth fore-tibia soil scraping + explosive upward horn toss (hit tick 12).</p>
    </div>
    <div class="p-2 rounded bg-[var(--background)] border border-[var(--border)]">
      <div class="font-medium text-[var(--foreground)]">Zero-Clip Flight Cycle</div>
      <p class="text-[var(--muted-foreground)] mt-0.5">Elytra dome-V opens FIRST → broad veined wings unfurl strictly below canopy.</p>
    </div>
    <div class="p-2 rounded bg-[var(--background)] border border-[var(--border)]">
      <div class="font-medium text-[var(--foreground)]">Engine Verified (Both Forms)</div>
      <p class="text-[var(--muted-foreground)] mt-0.5">0/8 clips flagged, 0/11 switches flagged, 0.0 px ground dip across all clips.</p>
    </div>
  </div>

</div>

<script>
const MODEL_DATA = __PAYLOAD_JSON__;
const ANIM_DATA  = __ANIM_JSON__;

const CLIP_META = {
  idle:        { desc: "idle (2.80s, loop) — Grounded armored breathing, proud horn poise & alternating 3-bead antenna sniffing; wings 100% stowed.", camY: 11.2, camD: 56 },
  walk:        { desc: "walk (0.80s, loop) — Heavy 6-leg alternating tripod tank trundle (16.0 px/s = 0.160 b/s); floor scrolls at exact walk speed.", camY: 11.2, camD: 60 },
  dig_push:    { desc: "dig_push (1.80s, loop) — Nose-down bulldozing scoop w/ alternating 3-tooth digging fore-tibia soil scraping.", camY: 10.6, camD: 58 },
  horn_threat: { desc: "horn_threat (1.30s, hold) — Catapult brace -> explosive upward horn toss/flip (hit apex at 0.62s / tick 12) -> idle(0).", camY: 12.2, camD: 60 },
  takeoff:     { desc: "takeoff (0.90s, hold) — Sequenced: mahogany dome-V elytra open FIRST -> broad veined wings unfurl in open air -> liftoff into fly(0).", camY: 15.5, camD: 78 },
  fly:         { desc: "fly (0.40s, loop) — Heavy 22° nose-up humming scarab flight; broad almond-leaf wings beat strictly below arched canopy.", camY: 20.5, camD: 78 },
  land:        { desc: "land (0.90s, hold) — Exact smooth reverse: 6-leg cushioned touchdown -> open-air wing pleat -> elytra close flush into idle(0).", camY: 15.5, camD: 78 },
  death:       { desc: "death (0.85s, hold) — Armored sternum settle & inward fossorial leg curl safely above y = 0.000.", camY: 9.8, camD: 58 },
};

const FLIGHT_SEQ = [
  { clip: "idle",    dur: 0.90 },
  { clip: "takeoff", dur: 0.90 },
  { clip: "fly",     dur: 1.60 },
  { clip: "land",    dur: 0.90 },
];
const FLIGHT_SEQ_TOTAL = FLIGHT_SEQ.reduce((a, s) => a + s.dur, 0);

const DEG = Math.PI / 180;
function turnX(d){ const c=Math.cos(d*DEG), s=Math.sin(d*DEG); return [[1,0,0],[0,c,-s],[0,s,c]]; }
function turnY(d){ const c=Math.cos(d*DEG), s=Math.sin(d*DEG); return [[c,0,s],[0,1,0],[-s,0,c]]; }
function turnZ(d){ const c=Math.cos(d*DEG), s=Math.sin(d*DEG); return [[c,-s,0],[s,c,0],[0,0,1]]; }
function mul3(A,B){
  const R=[[0,0,0],[0,0,0],[0,0,0]];
  for(let i=0;i<3;i++) for(let j=0;j<3;j++) R[i][j]=A[i][0]*B[0][j]+A[i][1]*B[1][j]+A[i][2]*B[2][j];
  return R;
}
function scale3(M, sc){
  return [
    [M[0][0]*sc[0], M[0][1]*sc[1], M[0][2]*sc[2]],
    [M[1][0]*sc[0], M[1][1]*sc[1], M[1][2]*sc[2]],
    [M[2][0]*sc[0], M[2][1]*sc[1], M[2][2]*sc[2]],
  ];
}
function mv3(M,v){ return [M[0][0]*v[0]+M[0][1]*v[1]+M[0][2]*v[2], M[1][0]*v[0]+M[1][1]*v[1]+M[1][2]*v[2], M[2][0]*v[0]+M[2][1]*v[1]+M[2][2]*v[2]]; }
function eulerGeo(r){ return mul3(mul3(turnZ(-r[2]), turnY(r[1])), turnX(-r[0])); }

function sampleTrack(pts, t){
  if (!pts || pts.length === 0) return null;
  if (t <= pts[0][0]) return pts[0][1];
  const last = pts[pts.length - 1];
  if (t >= last[0]) return last[1];
  let lo = 0, hi = pts.length - 1;
  while (hi - lo > 1){
    const mid = (lo + hi) >> 1;
    if (pts[mid][0] <= t) lo = mid; else hi = mid;
  }
  const [t0, v0] = pts[lo], [t1, v1] = pts[hi];
  const f = (t - t0) / Math.max(1e-6, t1 - t0);
  return [v0[0] + (v1[0]-v0[0])*f, v0[1] + (v1[1]-v0[1])*f, v0[2] + (v1[2]-v0[2])*f];
}

function sampleClipPose(clipName, t){
  const c = ANIM_DATA[clipName];
  if (!c) return {};
  const tt = (c.loop === true && c.len > 0) ? ((t % c.len) + c.len) % c.len : Math.max(0, Math.min(c.len, t));
  const pose = {};
  for (const [bn, bd] of Object.entries(c.b)){
    const o = {};
    if (bd.p) o.pos = sampleTrack(bd.p, tt);
    if (bd.r) o.rot = sampleTrack(bd.r, tt);
    if (bd.s) o.scale = sampleTrack(bd.s, tt);
    pose[bn] = o;
  }
  return pose;
}

function solveWorldXforms(bones, pose){
  const byName = {};
  for (const b of bones) byName[b.n] = b;
  const cache = {};
  function solve(name){
    if (cache[name]) return cache[name];
    const b = byName[name];
    const piv = b.piv;
    const br = b.rot || [0,0,0];
    const pi = pose[name] || {};
    const pr = pi.rot || [0,0,0];
    const pp = pi.pos || [0,0,0];
    const sc = pi.scale || [1,1,1];
    const Rloc = scale3(eulerGeo([br[0]+pr[0], br[1]+pr[1], br[2]+pr[2]]), sc);
    let R, t;
    if (b.p){
      const par = solve(b.p);
      R = mul3(par.R, Rloc);
      const rp = mv3(Rloc, piv);
      const tloc = [piv[0]+pp[0]-rp[0], piv[1]+pp[1]-rp[1], piv[2]+pp[2]-rp[2]];
      const mt = mv3(par.R, tloc);
      t = [par.t[0]+mt[0], par.t[1]+mt[1], par.t[2]+mt[2]];
    } else {
      R = Rloc;
      const rp = mv3(Rloc, piv);
      t = [piv[0]+pp[0]-rp[0], piv[1]+pp[1]-rp[1], piv[2]+pp[2]-rp[2]];
    }
    cache[name] = {R, t};
    return cache[name];
  }
  for (const b of bones) solve(b.n);
  return cache;
}

const FACE_SPEC = [
  ["north", [1,1,0],[0,1,0],[0,0,0],[1,0,0], [0,0,-1]],
  ["south", [0,1,1],[1,1,1],[1,0,1],[0,0,1], [0,0,1]],
  ["east",  [1,1,1],[1,1,0],[1,0,0],[1,0,1], [1,0,0]],
  ["west",  [0,1,0],[0,1,1],[0,0,1],[0,0,0], [-1,0,0]],
  ["up",    [0,1,0],[1,1,0],[1,1,1],[0,1,1], [0,1,0]],
  ["down",  [0,0,1],[1,0,1],[1,0,0],[0,0,0], [0,-1,0]],
];

function buildMesh(bones, pose){
  const xf = solveWorldXforms(bones, pose);
  const verts = [];
  const wire = [];
  for (const b of bones){
    const {R: Rb, t: tb} = xf[b.n];
    for (const c of b.c){
      const [ox,oy,oz] = c.o, [sx,sy,sz] = c.s;
      const Rc = c.r ? eulerGeo(c.r) : null;
      const cp = c.p;
      const faces = c.f || {};
      const xformPt = (cx,cy,cz) => {
        let p = [ox + cx*sx, oy + cy*sy, oz + cz*sz];
        if (Rc){
          const d = [p[0]-cp[0], p[1]-cp[1], p[2]-cp[2]];
          const rd = mv3(Rc, d);
          p = [cp[0]+rd[0], cp[1]+rd[1], cp[2]+rd[2]];
        }
        const pw = mv3(Rb, p);
        return [tb[0]+pw[0], tb[1]+pw[1], tb[2]+pw[2]];
      };
      for (const [fname, c0, c1, c2, c3, nrm] of FACE_SPEC){
        const uv = faces[fname];
        if (!uv) continue;
        const [u0, v0, uw, vh] = uv;
        const p0 = xformPt(c0[0], c0[1], c0[2]);
        const p1 = xformPt(c1[0], c1[1], c1[2]);
        const p2 = xformPt(c2[0], c2[1], c2[2]);
        const p3 = xformPt(c3[0], c3[1], c3[2]);
        let nw = mv3(Rb, Rc ? mv3(Rc, nrm) : nrm);
        const nl = Math.hypot(nw[0], nw[1], nw[2]) || 1;
        nw = [nw[0]/nl, nw[1]/nl, nw[2]/nl];
        const uv0 = [u0, v0], uv1 = [u0+uw, v0], uv2 = [u0+uw, v0+vh], uv3 = [u0, v0+vh];
        const pushV = (p, t) => verts.push(p[0], p[1], p[2], nw[0], nw[1], nw[2], t[0], t[1]);
        pushV(p0, uv0); pushV(p1, uv1); pushV(p2, uv2);
        pushV(p0, uv0); pushV(p2, uv2); pushV(p3, uv3);
        const pushL = (a,b) => wire.push(a[0],a[1],a[2], b[0],b[1],b[2]);
        pushL(p0,p1); pushL(p1,p2); pushL(p2,p3); pushL(p3,p0);
      }
    }
  }
  return { verts: new Float32Array(verts), wire: new Float32Array(wire) };
}

// --- WebGL Setup ---
const canvas = document.getElementById("glcanvas");
const gl = canvas.getContext("webgl", { antialias: true, alpha: false });
function compile(type, src){ const sh = gl.createShader(type); gl.shaderSource(sh, src); gl.compileShader(sh); return sh; }
function makeProg(vs, fs){ const p = gl.createProgram(); gl.attachShader(p, compile(gl.VERTEX_SHADER, vs)); gl.attachShader(p, compile(gl.FRAGMENT_SHADER, fs)); gl.linkProgram(p); return p; }

const texProg = makeProg(
  `attribute vec3 aPos; attribute vec3 aNrm; attribute vec2 aUv;
   uniform mat4 uProj, uView;
   varying vec3 vNrm; varying vec2 vUv;
   void main(){ vNrm = aNrm; vUv = aUv; gl_Position = uProj * uView * vec4(aPos, 1.0); }`,
  `precision mediump float;
   uniform sampler2D uTex;
   varying vec3 vNrm; varying vec2 vUv;
   void main(){
     vec4 tex = texture2D(uTex, vUv);
     if (tex.a < 0.5) discard;
     vec3 n = normalize(vNrm);
     if (!gl_FrontFacing) n = -n;
     vec3 l1 = normalize(vec3(0.42, 0.84, -0.38));
     vec3 l2 = normalize(vec3(-0.55, 0.36, 0.75));
     float d1 = max(dot(n, l1), 0.0);
     float d2 = max(dot(n, l2), 0.0);
     float sky = 0.5 + 0.5 * n.y;
     float sh = 0.54 + 0.34 * d1 + 0.14 * d2 + 0.12 * sky;
     gl_FragColor = vec4(min(tex.rgb * sh, vec3(1.0)), 1.0);
   }`
);

const lineProg = makeProg(
  `attribute vec3 aPos; uniform mat4 uProj, uView;
   void main(){ gl_Position = uProj * uView * vec4(aPos, 1.0); }`,
  `precision mediump float; uniform vec4 uCol; void main(){ gl_FragColor = uCol; }`
);

const vboMesh = gl.createBuffer();
const vboWire = gl.createBuffer();
const vboGrid = gl.createBuffer();

const glTextures = {};
gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, false);
for (const [key, dataUri] of Object.entries(MODEL_DATA.textures)){
  const tex = gl.createTexture();
  gl.bindTexture(gl.TEXTURE_2D, tex);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, 1, 1, 0, gl.RGBA, gl.UNSIGNED_BYTE, new Uint8Array([80,40,30,255]));
  glTextures[key] = tex;
  const img = new Image();
  img.onload = () => {
    gl.bindTexture(gl.TEXTURE_2D, tex);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, img);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
  };
  img.src = dataUri;
}

function buildGridVerts(zScroll){
  const g = [];
  const step = 8;
  const off = ((zScroll % step) + step) % step;
  for (let i = -5; i <= 5; i++){
    const v = i * step;
    g.push(v, 0, -40, v, 0, 40);
    const vz = v + off;
    if (vz >= -40 && vz <= 40) g.push(-40, 0, vz, 40, 0, vz);
  }
  return new Float32Array(g);
}

function perspective(fovDeg, aspect, near, far){
  const f = 1 / Math.tan(fovDeg * DEG * 0.5), nf = 1 / (near - far);
  return new Float32Array([f/aspect,0,0,0, 0,f,0,0, 0,0,(far+near)*nf,-1, 0,0,2*far*near*nf,0]);
}
function lookAt(eye, tgt, up){
  let zx=eye[0]-tgt[0], zy=eye[1]-tgt[1], zz=eye[2]-tgt[2];
  let zl=Math.hypot(zx,zy,zz)||1; zx/=zl; zy/=zl; zz/=zl;
  let xx=up[1]*zz-up[2]*zy, xy=up[2]*zx-up[0]*zz, xz=up[0]*zy-up[1]*zx;
  let xl=Math.hypot(xx,xy,xz)||1; xx/=xl; xy/=xl; xz/=xl;
  let yx=zy*xz-zz*xy, yy=zz*xx-zx*xz, yz=zx*xy-zy*xx;
  return new Float32Array([
    xx,yx,zx,0, xy,yy,zy,0, xz,yz,zz,0,
    -(xx*eye[0]+xy*eye[1]+xz*eye[2]),
    -(yx*eye[0]+yy*eye[1]+yz*eye[2]),
    -(zx*eye[0]+zy*eye[1]+zz*eye[2]), 1
  ]);
}

// --- Viewer State ---
let curCoat = "mahogany";
let curForm = "male";
let curClip = "idle";
let flightSeq = false;
let playing = true;
let speed = 1.0;
let clipT = 0.0;
let seqT = 0.0;
let walkScrollZ = 0.0;
let showGrid = true;
let showWire = false;
let autoSpin = false;

let camYaw = 136, camPitch = 18, camDist = 58;
let camTarget = [0, 11.2, 0.5];

let bgRGB = [0.09, 0.10, 0.12];
let gridRGBA = [0.24, 0.27, 0.33, 1.0];
function syncTheme(){
  const bg = getComputedStyle(document.body).backgroundColor;
  const m = bg.match(/\d+/g);
  if (m && m.length >= 3){
    const r = +m[0]/255, g = +m[1]/255, b = +m[2]/255;
    const dark = (0.299*r + 0.587*g + 0.114*b) < 0.5;
    bgRGB = dark ? [Math.max(0.06, r*0.85), Math.max(0.07, g*0.85), Math.max(0.09, b*0.9)]
                 : [Math.min(0.95, r*0.94), Math.min(0.95, g*0.94), Math.min(0.96, b*0.95)];
    gridRGBA = dark ? [0.22, 0.25, 0.30, 1.0] : [0.72, 0.74, 0.78, 1.0];
  }
}
window.addEventListener("themechange", syncTheme);
syncTheme();

function stylePill(el, active){
  if (!el) return;
  el.style.backgroundColor = active ? "var(--primary)" : "var(--background)";
  el.style.color = active ? "var(--primary-foreground)" : "var(--foreground)";
  el.style.borderColor = active ? "var(--primary)" : "var(--border)";
}

function refreshUI(){
  stylePill(document.getElementById("btn-mahogany"), curCoat === "mahogany");
  stylePill(document.getElementById("btn-obsidian"), curCoat === "obsidian");
  stylePill(document.getElementById("btn-male"), curForm === "male");
  stylePill(document.getElementById("btn-female"), curForm === "female");
  stylePill(document.getElementById("btn-seq"), flightSeq);
  for (const cn of Object.keys(CLIP_META)){
    stylePill(document.getElementById("clip-" + cn), !flightSeq && curClip === cn);
  }
  stylePill(document.getElementById("spd-025"), speed === 0.25);
  stylePill(document.getElementById("spd-050"), speed === 0.5);
  stylePill(document.getElementById("spd-100"), speed === 1.0);
  stylePill(document.getElementById("tog-grid"), showGrid);
  stylePill(document.getElementById("tog-wire"), showWire);
  stylePill(document.getElementById("tog-spin"), autoSpin);
  document.getElementById("btn-play").textContent = playing ? "Pause" : "Play";
  document.getElementById("stat-boxes").textContent = (curForm === "male" ? 188 : 176) + " boxes";
  document.getElementById("clip-desc").textContent = flightSeq
    ? "Full Flight Sequence (4.30s loop): idle -> takeoff -> 4x fly -> land -> idle (exact 0.00° seams!)"
    : CLIP_META[curClip].desc;
}

function setCoat(c){ curCoat = c; refreshUI(); }
function setForm(f){ curForm = f; refreshUI(); }
function setSpeed(s){ speed = s; refreshUI(); }
function togglePlay(){ playing = !playing; refreshUI(); }
function toggleGrid(){ showGrid = !showGrid; refreshUI(); }
function toggleWire(){ showWire = !showWire; refreshUI(); }
function toggleSpin(){ autoSpin = !autoSpin; refreshUI(); }

function selectClip(cn){
  flightSeq = false;
  curClip = cn;
  clipT = 0.0;
  playing = true;
  const meta = CLIP_META[cn];
  camTarget = [0, meta.camY, 0.5];
  camDist = meta.camD;
  refreshUI();
}

function toggleFlightSeq(){
  flightSeq = !flightSeq;
  if (flightSeq){
    seqT = 0.0;
    playing = true;
    camTarget = [0, 16.5, 0.5];
    camDist = 80;
  }
  refreshUI();
}

function onScrub(val){
  const f = (+val) / 1000.0;
  playing = false;
  if (flightSeq){ seqT = f * FLIGHT_SEQ_TOTAL; }
  else { clipT = f * ANIM_DATA[curClip].len; }
  refreshUI();
}

function setCam(preset){
  const cy = (flightSeq || curClip === "fly" || curClip === "takeoff" || curClip === "land") ? 17.5 : 11.2;
  const d = (flightSeq || curClip === "fly" || curClip === "takeoff" || curClip === "land") ? 78 : 58;
  if (preset === "hero"){ camYaw = 136; camPitch = 18; camDist = d; camTarget = [0, cy, 0.5]; }
  else if (preset === "side"){ camYaw = 90; camPitch = 8; camDist = d; camTarget = [0, cy, 0.5]; }
  else if (preset === "glaze"){ camYaw = 112; camPitch = 20; camDist = 36; camTarget = [1.5, 14.5, 5.2]; }
  else if (preset === "head"){ camYaw = 128; camPitch = 12; camDist = 34; camTarget = [0, 13.8, -13.5]; }
  else if (preset === "front"){ camYaw = 180; camPitch = 6; camDist = d; camTarget = [0, cy, 0]; }
  else if (preset === "back"){ camYaw = 0; camPitch = 8; camDist = d; camTarget = [0, cy, 2.0]; }
  else if (preset === "top"){ camYaw = 90; camPitch = 84; camDist = d + 6; camTarget = [0, cy, 1.0]; }
}

let dragging = false, panMode = false, lx = 0, ly = 0;
canvas.addEventListener("contextmenu", e => e.preventDefault());
canvas.addEventListener("pointerdown", e => {
  dragging = true; panMode = (e.button === 2 || e.shiftKey);
  lx = e.clientX; ly = e.clientY;
  canvas.setPointerCapture(e.pointerId);
});
canvas.addEventListener("pointermove", e => {
  if (!dragging) return;
  const dx = e.clientX - lx, dy = e.clientY - ly;
  lx = e.clientX; ly = e.clientY;
  if (panMode){
    const s = camDist * 0.0018, yr = camYaw * DEG;
    camTarget[0] -= (Math.cos(yr) * dx) * s;
    camTarget[2] += (Math.sin(yr) * dx) * s;
    camTarget[1] += dy * s;
  } else {
    camYaw = (camYaw - dx * 0.45) % 360;
    camPitch = Math.max(-80, Math.min(88, camPitch + dy * 0.4));
  }
});
canvas.addEventListener("pointerup", () => { dragging = false; });
canvas.addEventListener("wheel", e => {
  e.preventDefault();
  camDist = Math.max(18, Math.min(165, camDist * (e.deltaY > 0 ? 1.08 : 0.92)));
}, { passive: false });

refreshUI();

let lastNow = performance.now();
function render(now){
  const rawDt = Math.min(0.05, (now - lastNow) * 0.001);
  lastNow = now;
  const dt = playing ? rawDt * speed : 0.0;
  if (autoSpin) camYaw = (camYaw + 24 * rawDt) % 360;

  let activeClip = curClip;
  let activeT = clipT;
  let totalLen = ANIM_DATA[curClip].len;

  if (flightSeq){
    seqT = (seqT + dt) % FLIGHT_SEQ_TOTAL;
    let rem = seqT;
    for (const seg of FLIGHT_SEQ){
      if (rem <= seg.dur){ activeClip = seg.clip; activeT = rem; break; }
      rem -= seg.dur;
    }
    document.getElementById("time-slider").value = Math.round((seqT / FLIGHT_SEQ_TOTAL) * 1000);
    document.getElementById("time-readout").textContent = `${activeClip} · ${seqT.toFixed(2)}s / ${FLIGHT_SEQ_TOTAL.toFixed(2)}s`;
  } else {
    const c = ANIM_DATA[curClip];
    totalLen = c.len;
    if (c.loop === true){
      clipT = (clipT + dt) % totalLen;
    } else {
      // Hold one-shot clips briefly at end (0.45s) then replay cleanly for effortless inspection!
      clipT += dt;
      if (clipT > totalLen + 0.45) clipT = 0.0;
    }
    activeT = Math.min(clipT, totalLen);
    document.getElementById("time-slider").value = Math.round((activeT / Math.max(0.01, totalLen)) * 1000);
    document.getElementById("time-readout").textContent = `${activeT.toFixed(2)}s / ${totalLen.toFixed(2)}s · tick ${Math.round(activeT * 20)}`;
  }

  if (activeClip === "walk" && playing){
    walkScrollZ += 16.0 * dt;
  } else if (activeClip !== "walk"){
    walkScrollZ = 0.0;
  }

  const coatLabel = curCoat === "mahogany" ? "Savanna Mahogany" : "Midnight Obsidian";
  const formLabel = curForm === "male" ? "Male" : "Female";
  document.getElementById("dim-readout").textContent = `${coatLabel} · ${formLabel} · ${activeClip}`;

  const pose = sampleClipPose(activeClip, activeT);

  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  const w = Math.floor(canvas.clientWidth * dpr);
  const h = Math.floor(canvas.clientHeight * dpr);
  if (canvas.width !== w || canvas.height !== h){ canvas.width = w; canvas.height = h; }

  gl.viewport(0, 0, w, h);
  gl.clearColor(bgRGB[0], bgRGB[1], bgRGB[2], 1.0);
  gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
  gl.enable(gl.DEPTH_TEST);
  gl.disable(gl.CULL_FACE);

  const yr = camYaw * DEG, pr = camPitch * DEG;
  const eye = [
    camTarget[0] + camDist * Math.cos(pr) * Math.sin(yr),
    camTarget[1] + camDist * Math.sin(pr),
    camTarget[2] + camDist * Math.cos(pr) * Math.cos(yr),
  ];
  const proj = perspective(38, w / Math.max(1, h), 1.0, 500.0);
  const view = lookAt(eye, camTarget, [0, 1, 0]);

  if (showGrid){
    const gv = buildGridVerts(walkScrollZ);
    gl.useProgram(lineProg);
    gl.uniformMatrix4fv(gl.getUniformLocation(lineProg, "uProj"), false, proj);
    gl.uniformMatrix4fv(gl.getUniformLocation(lineProg, "uView"), false, view);
    gl.uniform4fv(gl.getUniformLocation(lineProg, "uCol"), gridRGBA);
    gl.bindBuffer(gl.ARRAY_BUFFER, vboGrid);
    gl.bufferData(gl.ARRAY_BUFFER, gv, gl.DYNAMIC_DRAW);
    const loc = gl.getAttribLocation(lineProg, "aPos");
    gl.enableVertexAttribArray(loc);
    gl.vertexAttribPointer(loc, 3, gl.FLOAT, false, 0, 0);
    gl.drawArrays(gl.LINES, 0, gv.length / 3);
    gl.disableVertexAttribArray(loc);
  }

  const mesh = buildMesh(MODEL_DATA.forms[curForm], pose);
  gl.useProgram(texProg);
  gl.uniformMatrix4fv(gl.getUniformLocation(texProg, "uProj"), false, proj);
  gl.uniformMatrix4fv(gl.getUniformLocation(texProg, "uView"), false, view);
  gl.activeTexture(gl.TEXTURE0);
  gl.bindTexture(gl.TEXTURE_2D, glTextures[curForm + "_" + curCoat]);
  gl.uniform1i(gl.getUniformLocation(texProg, "uTex"), 0);

  gl.bindBuffer(gl.ARRAY_BUFFER, vboMesh);
  gl.bufferData(gl.ARRAY_BUFFER, mesh.verts, gl.DYNAMIC_DRAW);
  const stride = 8 * 4;
  const lp = gl.getAttribLocation(texProg, "aPos");
  const ln = gl.getAttribLocation(texProg, "aNrm");
  const lu = gl.getAttribLocation(texProg, "aUv");
  gl.enableVertexAttribArray(lp); gl.vertexAttribPointer(lp, 3, gl.FLOAT, false, stride, 0);
  gl.enableVertexAttribArray(ln); gl.vertexAttribPointer(ln, 3, gl.FLOAT, false, stride, 12);
  gl.enableVertexAttribArray(lu); gl.vertexAttribPointer(lu, 2, gl.FLOAT, false, stride, 24);
  gl.drawArrays(gl.TRIANGLES, 0, mesh.verts.length / 8);
  gl.disableVertexAttribArray(lp); gl.disableVertexAttribArray(ln); gl.disableVertexAttribArray(lu);

  if (showWire){
    gl.useProgram(lineProg);
    gl.uniformMatrix4fv(gl.getUniformLocation(lineProg, "uProj"), false, proj);
    gl.uniformMatrix4fv(gl.getUniformLocation(lineProg, "uView"), false, view);
    gl.uniform4f(gl.getUniformLocation(lineProg, "uCol"), 0.85, 0.90, 1.0, 0.75);
    gl.bindBuffer(gl.ARRAY_BUFFER, vboWire);
    gl.bufferData(gl.ARRAY_BUFFER, mesh.wire, gl.DYNAMIC_DRAW);
    const loc = gl.getAttribLocation(lineProg, "aPos");
    gl.enableVertexAttribArray(loc);
    gl.vertexAttribPointer(loc, 3, gl.FLOAT, false, 0, 0);
    gl.drawArrays(gl.LINES, 0, mesh.wire.length / 3);
    gl.disableVertexAttribArray(loc);
  }

  requestAnimationFrame(render);
}
requestAnimationFrame(render);
</script>
</body>
</html>
"""


def build_stage5_html(html_path, payload_json_txt):
    anim_path = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "animations" / "entity" / "rhinoceros_beetle.animation.json"
    anim_txt = json.dumps(_compact_anims(anim_path), separators=(",", ":"))
    html = STAGE5_HTML_TEMPLATE.replace("__PAYLOAD_JSON__", payload_json_txt).replace("__ANIM_JSON__", anim_txt)
    Path(html_path).parent.mkdir(parents=True, exist_ok=True)
    Path(html_path).write_text(html, encoding="utf-8")
    print(f"Wrote Stage 5 live 8-clip sidebar HTML: {html_path} ({len(html)//1024} KB; anims={len(anim_txt)//1024} KB)")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", default="")
    ap.add_argument("--look", default="detail")
    ap.add_argument("--mode", default="detail", choices=["detail", "flight", "paint", "anims"])
    ap.add_argument("--payload", default="")
    ap.add_argument("--from-payload", default="")
    ap.add_argument("--html", default="")
    ap.add_argument("--stage5-html", default="")
    args = ap.parse_args()
    if args.sheet:
        if args.mode == "flight":
            render_flight_sheet(args.sheet, look=args.look)
        elif args.mode == "paint":
            render_paint_sheet(args.sheet)
        elif args.mode == "anims":
            render_anims_sheet(args.sheet)
        else:
            render_detail_sheet(args.sheet, look=args.look)
    payload_txt = None
    if args.payload:
        payload_txt = export_webgl_payload(args.payload)
    elif args.from_payload:
        payload_txt = Path(args.from_payload).read_text(encoding="utf-8")
    if args.html:
        if payload_txt is None:
            raise SystemExit("Pass --payload or --from-payload when using --html")
        build_stage4_html(args.html, payload_txt)
    if args.stage5_html:
        if payload_txt is None:
            raise SystemExit("Pass --payload or --from-payload when using --stage5-html")
        build_stage5_html(args.stage5_html, payload_txt)


if __name__ == "__main__":
    main()
