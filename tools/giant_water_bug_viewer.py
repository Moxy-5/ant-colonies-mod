"""African Giant Water Bug (Lethocerus cordofanus) — Z-Buffered Self-Check Sheet & WebGL Payload Exporter.

Renders an 8-panel multi-angle + multi-pose inspection sheet (Top, Side, Front, 3/4 Hero,
Underside/Beak, Hang Ambush, Wings Open Flight, Play Dead Tucked) so every angle and proportion
is visually checked before presenting the live 3D sidebar viewer.

Run:
    python tools/giant_water_bug_viewer.py --sheet <png_path> --payload <json_path>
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

import giant_water_bug_models as gwb_mod  # noqa: E402
from model_parts import euler, mat_mul, mat_vec, vadd, vsub  # noqa: E402

FACE_SPEC = [
    ("north", (1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0), (0, 0, -1)),
    ("south", (0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1), (0, 0,  1)),
    ("east",  (1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1), (1, 0,  0)),
    ("west",  (0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0), (-1, 0, 0)),
    ("up",    (0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1), (0, 1,  0)),
    ("down",  (0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0), (0, -1, 0)),
]

STOWED_WINGS = gwb_mod.STOWED_WINGS


def get_pose_presets():
    """Stage 1 silhouette-check poses matching real Lethocerus cordofanus behaviors."""
    # 1. Rest (Grounded y = 0.000, wings 100% stowed cleanly beneath X-crossing hemelytra)
    rest = dict(STOWED_WINGS)
    rest["siphon_l"] = {"position": [0.0, 0.0, -1.8]}
    rest["siphon_r"] = {"position": [0.0, 0.0, -1.8]}

    # 2. Hang Ambush (Head-down at water surface: siphons extended out tail, raptorial arms wide open!)
    hang = dict(STOWED_WINGS)
    hang.update({
        "body":          {"position": [0.0, 18.0, 0.0], "rotation": [48.0, 0.0, 0.0]},
        "siphon_l":      {"position": [0.0, 0.0,  1.2]},
        "siphon_r":      {"position": [0.0, 0.0,  1.2]},
        "rostrum_base":  {"rotation": [-24.0, 0.0, 0.0]},
        "leg_l1_femur":  {"rotation": [0.0, -24.0,  8.0]},
        "leg_r1_femur":  {"rotation": [0.0,  24.0, -8.0]},
        "leg_l1_tibia":  {"rotation": [0.0, -34.0,  0.0]},
        "leg_r1_tibia":  {"rotation": [0.0,  34.0,  0.0]},
        "leg_l2_femur":  {"rotation": [0.0,  14.0,  6.0]},
        "leg_r2_femur":  {"rotation": [0.0, -14.0, -6.0]},
        "leg_l3_femur":  {"rotation": [0.0,  16.0, 10.0]},
        "leg_r3_femur":  {"rotation": [0.0, -16.0, -10.0]},
    })

    # 3. Wings Open (Flight preview: raised forward dome-V hemelytra + clear milky fan hindwings behind + amber tergites!)
    wings_open = {
        "body":           {"position": [0.0, 12.0, 0.0], "rotation": [-18.0, 0.0, 0.0]},
        "siphon_l":       {"position": [0.0, 0.0, -3.2]},
        "siphon_r":       {"position": [0.0, 0.0, -3.2]},
        "forewing_l":     {"position": [ 1.0, 2.8, -1.2], "rotation": [ 38.0,  76.0,  22.0]},
        "forewing_r":     {"position": [-1.0, 2.8, -1.2], "rotation": [ 38.0, -76.0, -22.0]},
        "hindwing_l_in":  {"position": [ 0.0, 0.2,  2.2], "rotation": [ 12.0, -24.0,  -4.0], "scale": [1.0, 1.0, 1.0]},
        "hindwing_r_in":  {"position": [ 0.0, 0.2,  2.2], "rotation": [ 12.0,  24.0,   4.0], "scale": [1.0, 1.0, 1.0]},
        "hindwing_l_out": {"rotation": [ 0.0,  -6.0,  -4.0], "scale": [1.0, 1.0, 1.0]},
        "hindwing_r_out": {"rotation": [ 0.0,   6.0,   4.0], "scale": [1.0, 1.0, 1.0]},
        "leg_l1_femur":   {"rotation": [ 8.0,  10.0,  18.0]},
        "leg_r1_femur":   {"rotation": [ 8.0, -10.0, -18.0]},
        "leg_l1_tibia":   {"rotation": [ 0.0,  18.0,   0.0]},
        "leg_r1_tibia":   {"rotation": [ 0.0, -18.0,   0.0]},
        "leg_l2_femur":   {"rotation": [ 0.0,  18.0,  28.0]},
        "leg_r2_femur":   {"rotation": [ 0.0, -18.0, -28.0]},
        "leg_l3_femur":   {"rotation": [ 0.0,  16.0,  26.0]},
        "leg_r3_femur":   {"rotation": [ 0.0, -16.0, -26.0]},
    }

    # 4. Play Dead (Dead-leaf freeze: forelegs jackknifed under chin, oars folded flush along flanks!)
    play_dead = dict(STOWED_WINGS)
    play_dead.update({
        "body":          {"position": [0.0, -1.6, 0.0], "rotation": [0.0, 0.0, 0.0]},
        "siphon_l":      {"position": [0.0, 0.0, -3.4]},
        "siphon_r":      {"position": [0.0, 0.0, -3.4]},
        "leg_l1_femur":  {"rotation": [0.0,  22.0, -4.0]},
        "leg_r1_femur":  {"rotation": [0.0, -22.0,  4.0]},
        "leg_l1_tibia":  {"rotation": [0.0,  42.0,  4.0]},
        "leg_r1_tibia":  {"rotation": [0.0, -42.0, -4.0]},
        "leg_l2_femur":  {"rotation": [0.0,  36.0, -6.0]},
        "leg_r2_femur":  {"rotation": [0.0, -36.0,  6.0]},
        "leg_l2_tibia":  {"rotation": [0.0,  18.0,  0.0]},
        "leg_r2_tibia":  {"rotation": [0.0, -18.0,  0.0]},
        "leg_l3_femur":  {"rotation": [0.0,  26.0, -6.0]},
        "leg_r3_femur":  {"rotation": [0.0, -26.0,  6.0]},
        "leg_l3_tibia":  {"rotation": [0.0,  14.0,  0.0]},
        "leg_r3_tibia":  {"rotation": [0.0, -14.0,  0.0]},
    })

    # 5. Beak Jab / Strike (Front rears slightly, rostrum swings straight forward, claws snap shut!)
    strike = dict(STOWED_WINGS)
    strike.update({
        "body":          {"position": [0.0, 2.2, 0.0], "rotation": [-12.0, 0.0, 0.0]},
        "pronotum":      {"rotation": [-4.0, 0.0, 0.0]},
        "head":          {"rotation": [-6.0, 0.0, 0.0]},
        "rostrum_base":  {"rotation": [-88.0, 0.0, 0.0]},
        "rostrum_tip":   {"rotation": [-14.0, 0.0, 0.0]},
        "siphon_l":      {"position": [0.0, 0.0, -1.8]},
        "siphon_r":      {"position": [0.0, 0.0, -1.8]},
        "leg_l1_femur":  {"rotation": [0.0,  16.0, -12.0]},
        "leg_r1_femur":  {"rotation": [0.0, -16.0,  12.0]},
        "leg_l1_tibia":  {"rotation": [0.0,  28.0,   4.0]},
        "leg_r1_tibia":  {"rotation": [0.0, -28.0,  -4.0]},
        "leg_l1_tarsus": {"rotation": [0.0,  16.0,   0.0]},
        "leg_r1_tarsus": {"rotation": [0.0, -16.0,   0.0]},
    })

    return {
        "rest":       {"label": "Rest (Grounded)", "pose": rest},
        "hang":       {"label": "Hang Ambush",     "pose": hang},
        "wings_open": {"label": "Wings Open",      "pose": wings_open},
        "play_dead":  {"label": "Play Dead",       "pose": play_dead},
        "strike":     {"label": "Beak Strike",     "pose": strike},
    }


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
        is_trans = b["name"].startswith("hindwing_")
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
                quads.append((pts, nw, rows, tw, th, u0, v0, uw, vh, is_trans))
    # Draw opaque first, translucent hindwings last
    quads.sort(key=lambda q: 1 if q[9] else 0)
    return quads


def _render_tile(w, h, quads, yaw_deg, pitch_deg, center, half_span, title):
    img = Image.new("RGB", (w, h), (22, 26, 32))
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
        draw.line([(a[0], a[1]), (b[0], b[1])], fill=(38, 44, 52), width=1)
        a2 = proj((-4 * step, 0.0, i * step))
        b2 = proj((+4 * step, 0.0, i * step))
        draw.line([(a2[0], a2[1]), (b2[0], b2[1])], fill=(38, 44, 52), width=1)

    light = (0.36, 0.85, -0.38)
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
                    r, g, b = px_val[0], px_val[1], px_val[2]
                    a = px_val[3] if len(px_val) == 4 else 255
                    if a < 16:
                        continue
                    sr = min(255, int(r * sh))
                    sg = min(255, int(g * sh))
                    sb = min(255, int(b * sh))
                    if a >= 240:
                        zbuf[idx] = zz
                        px[px_i, py_i] = (sr, sg, sb)
                    else:
                        br, bg, bb = px[px_i, py_i]
                        af = a / 255.0
                        px[px_i, py_i] = (
                            int(sr * af + br * (1.0 - af)),
                            int(sg * af + bg * (1.0 - af)),
                            int(sb * af + bb * (1.0 - af)),
                        )

    for pts, nw, rows, tw, th, u0, v0_uv, uw, vh, _ in quads:
        p2 = [proj(p) for p in pts]
        ndotl = max(0.0, nw[0] * light[0] + nw[1] * light[1] + nw[2] * light[2])
        sky = 0.5 + 0.5 * nw[1]
        sh = 0.50 + 0.40 * ndotl + 0.14 * sky
        uvs = [(u0, v0_uv), (u0 + uw, v0_uv), (u0 + uw, v0_uv + vh), (u0, v0_uv + vh)]
        raster_tri(p2[0], p2[1], p2[2], uvs[0], uvs[1], uvs[2], rows, tw, th, sh)
        raster_tri(p2[0], p2[2], p2[3], uvs[0], uvs[2], uvs[3], rows, tw, th, sh)

    draw.rectangle([0, 0, w, 26], fill=(14, 17, 22))
    draw.text((10, 6), title, fill=(235, 240, 248))
    return img


def render_stage1_sheet(sheet_path):
    uv_bones, rows, tw, th, st = gwb_mod.build_model()
    presets = get_pose_presets()
    q_rest  = _build_quads(uv_bones, rows, tw, th, presets["rest"]["pose"])
    q_hang  = _build_quads(uv_bones, rows, tw, th, presets["hang"]["pose"])
    q_open  = _build_quads(uv_bones, rows, tw, th, presets["wings_open"]["pose"])
    q_dead  = _build_quads(uv_bones, rows, tw, th, presets["play_dead"]["pose"])
    q_stab  = _build_quads(uv_bones, rows, tw, th, presets["strike"]["pose"])

    tw_p, th_p = 440, 340
    panels = [
        _render_tile(tw_p, th_p, q_rest,  180,  88, (0.0,  5.0, -2.0), 34.0, f"1. Top Dorsal ({st['hull_length_b']:.3f}b x {st['hull_width_b']:.3f}b, {st['boxes']} boxes)"),
        _render_tile(tw_p, th_p, q_rest,  135,  24, (0.0,  5.5, -2.0), 31.0, f"2. Hero 3/4 Rest ({st['bones']} bones, {st['clashes']} clashes)"),
        _render_tile(tw_p, th_p, q_rest,   90,   6, (0.0,  5.0, -2.0), 34.0, f"3. Side Profile (Flatness {st['hull_height_b']:.3f}b, minY={st['min_y_px']:.2f}px)"),
        _render_tile(tw_p, th_p, q_rest,  180,  10, (0.0,  5.0,-18.0), 17.5, "4. Front Close-Up: Bulbous Eyes, Folded Beak & Raptorial Claws"),
        _render_tile(tw_p, th_p, q_rest,  145, -44, (0.0,  4.0, -2.0), 30.0, "5. Underside Keeled Hull & Tucked Rostrum"),
        _render_tile(tw_p, th_p, q_hang,  120,  14, (0.0, 17.0,  0.0), 34.0, "6. Hang Ambush (Head-Down, Siphons Out, Arms Open)"),
        _render_tile(tw_p, th_p, q_open,  142,  28, (0.0, 16.0,  0.0), 42.0, "7. Wings Open Flight (Dome-V + Milky Hindwings + Amber Back)"),
        _render_tile(tw_p, th_p, q_stab,  132,  16, (0.0,  6.5,-10.0), 26.0, "8. Beak Jab Strike (Rostrum Extended + Claws Clamped)"),
    ]
    sheet = Image.new("RGB", (tw_p * 4, th_p * 2), (14, 17, 22))
    for i, im in enumerate(panels):
        sheet.paste(im, ((i % 4) * tw_p, (i // 4) * th_p))
    Path(sheet_path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(sheet_path)
    print(f"Saved Stage 1 sheet: {sheet_path} (bones={st['bones']} boxes={st['boxes']} clashes={st['clashes']})")


def _rows_to_b64_png(rows, tw, th):
    im = Image.new("RGBA", (tw, th))
    flat = [tuple(p) if len(p) == 4 else (p[0], p[1], p[2], 255) for row in rows for p in row]
    im.putdata(flat)
    buf = io.BytesIO()
    im.save(buf, format="PNG", optimize=True)
    return base64.b64encode(buf.getvalue()).decode("ascii")


def _compact_bones(uv_bones):
    out = []
    for b in uv_bones:
        item = {
            "n": b["name"],
            "p": b.get("parent"),
            "piv": [round(v, 3) for v in b["pivot"]],
        }
        if b.get("rotation"):
            item["rot"] = [round(v, 3) for v in b["rotation"]]
        cubes = []
        for c in b.get("cubes", []):
            cu = {
                "o": [round(v, 3) for v in c["origin"]],
                "s": [round(v, 3) for v in c["size"]],
                "u": {},
            }
            if c.get("rotation"):
                cu["r"] = [round(v, 3) for v in c["rotation"]]
                cu["pv"] = [round(v, 3) for v in c["pivot"]]
            for fn, ui in c.get("uv", {}).items():
                cu["u"][fn[0]] = [ui["uv"][0], ui["uv"][1], ui["uv_size"][0], ui["uv_size"][1]]
            cubes.append(cu)
        item["c"] = cubes
        out.append(item)
    return out


def export_webgl_payload(payload_path):
    uv_bones, rows, tw, th, st = gwb_mod.build_model()
    payload = {
        "name": "African Giant Water Bug (Lethocerus cordofanus)",
        "stage": "Stage 1 — Plain 3D Shape & Proportions",
        "scale": gwb_mod.MODEL_SCALE,
        "texW": tw,
        "texH": th,
        "texB64": _rows_to_b64_png(rows, tw, th),
        "bones": _compact_bones(uv_bones),
        "presets": get_pose_presets(),
        "stats": {
            "bones": st["bones"],
            "boxes": st["boxes"],
            "clashes": st["clashes"],
            "hull_length_b": round(st["hull_length_b"], 3),
            "hull_width_b": round(st["hull_width_b"], 3),
            "hull_height_b": round(st["hull_height_b"], 3),
            "reach_length_b": round(st["reach_length_b"], 3),
            "stance_width_b": round(st["stance_width_b"], 3),
            "wingspan_b": round(st["wingspan_b"], 3),
            "min_y_px": round(st["min_y_px"], 3),
        },
    }
    txt = json.dumps(payload, separators=(",", ":"))
    Path(payload_path).parent.mkdir(parents=True, exist_ok=True)
    Path(payload_path).write_text(txt, encoding="utf-8")
    print(f"Exported WebGL payload: {payload_path} ({len(txt)//1024} KB)")
    return txt


def render_paint_sheet(sheet_path):
    """8-panel Stage 3 Dual-Coat Pixel-Art verification sheet (Dead-Leaf Olive-Tan & Dark River Mahogany)."""
    presets = get_pose_presets()
    uv_o, rows_o, tw_o, th_o, st_o = gwb_mod.build_model(coat="olive_tan", look="painted")
    uv_m, rows_m, tw_m, th_m, st_m = gwb_mod.build_model(coat="mahogany", look="painted")

    qo_rest = _build_quads(uv_o, rows_o, tw_o, th_o, presets["rest"]["pose"])
    qo_open = _build_quads(uv_o, rows_o, tw_o, th_o, presets["wings_open"]["pose"])
    qo_stab = _build_quads(uv_o, rows_o, tw_o, th_o, presets["strike"]["pose"])

    qm_rest = _build_quads(uv_m, rows_m, tw_m, th_m, presets["rest"]["pose"])
    qm_open = _build_quads(uv_m, rows_m, tw_m, th_m, presets["wings_open"]["pose"])
    qm_hang = _build_quads(uv_m, rows_m, tw_m, th_m, presets["hang"]["pose"])

    tw_p, th_p = 440, 340
    panels = [
        _render_tile(tw_p, th_p, qo_rest, 180,  88, (0.0,  5.0, -2.0), 34.0, f"1. Olive-Tan Top Dorsal ({tw_o}x{th_o}, {st_o['clashes']} clashes)"),
        _render_tile(tw_p, th_p, qo_rest, 136,  24, (0.0,  5.5, -2.0), 30.0, "2. Olive-Tan Hero 3/4 (Dead-Leaf Camo & Banded Legs)"),
        _render_tile(tw_p, th_p, qo_open, 142,  28, (0.0, 16.0,  0.0), 42.0, "3. Olive-Tan Wings Open (Milky Veined Hindwings + Amber Back)"),
        _render_tile(tw_p, th_p, qo_stab, 162,  14, (0.0,  5.2,-20.0), 17.5, "4. Olive-Tan Face Close-Up (Glossy Eyes & Amber Needle Beak)"),
        _render_tile(tw_p, th_p, qm_rest, 180,  88, (0.0,  5.0, -2.0), 34.0, f"5. River Mahogany Top Dorsal ({tw_m}x{th_m}, Tanzania Morph)"),
        _render_tile(tw_p, th_p, qm_rest, 136,  24, (0.0,  5.5, -2.0), 30.0, "6. River Mahogany Hero 3/4 (Bronze Armor & Chestnut Bands)"),
        _render_tile(tw_p, th_p, qm_open, 142,  28, (0.0, 16.0,  0.0), 42.0, "7. River Mahogany Wings Open (Champagne Wings + Molten Copper)"),
        _render_tile(tw_p, th_p, qm_hang, 128, -32, (0.0, 16.0,  0.0), 32.0, "8. River Mahogany Underside & Hang Ambush (Sternites & Siphons)"),
    ]
    sheet = Image.new("RGB", (tw_p * 4, th_p * 2), (14, 17, 22))
    for i, im in enumerate(panels):
        sheet.paste(im, ((i % 4) * tw_p, (i // 4) * th_p))
    Path(sheet_path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(sheet_path)
    print(f"Saved Stage 3 paint sheet: {sheet_path} (tex={tw_o}x{th_o}, clashes={st_o['clashes']})")


def export_dual_coat_payload(payload_path):
    """Exports shared UV-mapped bone geometry + BOTH lossless RGBA PNG coats (base64)."""
    uv_o, rows_o, tw_o, th_o, st_o = gwb_mod.build_model(coat="olive_tan", look="painted")
    _,    rows_m, tw_m, th_m, _    = gwb_mod.build_model(coat="mahogany",  look="painted")
    b64_o = _rows_to_b64_png(rows_o, tw_o, th_o)
    b64_m = _rows_to_b64_png(rows_m, tw_m, th_m)
    payload = {
        "name": "African Giant Water Bug (Lethocerus cordofanus)",
        "stage": "Stage 3 — Dual-Coat Pixel-Art Paint",
        "scale": gwb_mod.MODEL_SCALE,
        "texW": tw_o,
        "texH": th_o,
        "coats": {
            "olive_tan": {"label": "Dead-Leaf Olive-Tan", "texB64": b64_o},
            "mahogany":  {"label": "Dark River Mahogany", "texB64": b64_m},
        },
        "bones": _compact_bones(uv_o),
        "presets": get_pose_presets(),
        "stats": {
            "bones": st_o["bones"],
            "boxes": st_o["boxes"],
            "clashes": st_o["clashes"],
            "hull_length_b": round(st_o["hull_length_b"], 3),
            "hull_width_b": round(st_o["hull_width_b"], 3),
            "hull_height_b": round(st_o["hull_height_b"], 3),
            "wingspan_b": round(st_o["wingspan_b"], 3),
            "min_y_px": round(st_o["min_y_px"], 3),
        },
    }
    txt = json.dumps(payload, separators=(",", ":"))
    Path(payload_path).parent.mkdir(parents=True, exist_ok=True)
    Path(payload_path).write_text(txt, encoding="utf-8")
    print(f"Exported dual-coat payload: {payload_path} ({len(txt)//1024} KB; olive={len(b64_o)//1024}KB, mahogany={len(b64_m)//1024}KB)")
    return txt


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", default="")
    ap.add_argument("--mode", default="detail", choices=["detail", "paint"])
    ap.add_argument("--payload", default="")
    args = ap.parse_args()
    if args.sheet:
        if args.mode == "paint":
            render_paint_sheet(args.sheet)
        else:
            render_stage1_sheet(args.sheet)
    if args.payload:
        if args.mode == "paint":
            export_dual_coat_payload(args.payload)
        else:
            export_webgl_payload(args.payload)


if __name__ == "__main__":
    main()
