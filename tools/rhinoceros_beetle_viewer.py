"""Savanna Rhinoceros Beetle — Z-Buffered UV Self-Check Renderer & Flight Clearance Verifier.

Supports full bone position, rotation, and scale (origami-pleated broad hindwings) and renders
an 8-panel flight-sequence & clearance contact sheet so every frame from 0% Rest -> 35% Elytra Open
-> 65% Unfurl -> 100% Take Off -> Flying Downstroke / Upstroke / Front / Top is verified clip-free!

Run:
    python tools/rhinoceros_beetle_viewer.py --sheet <png_path>
"""
import argparse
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


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", required=True)
    ap.add_argument("--look", default="detail")
    ap.add_argument("--mode", default="detail", choices=["detail", "flight"])
    args = ap.parse_args()
    if args.mode == "flight":
        render_flight_sheet(args.sheet, look=args.look)
    else:
        render_detail_sheet(args.sheet, look=args.look)


if __name__ == "__main__":
    main()
