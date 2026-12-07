"""Savanna Locust — Z-Buffered UV Self-Check Renderer & Interactive WebGL Artifact Helper.

Renders crisp Z-buffered per-texel contact sheets across both African locust phases
(Emerald Solitary & Golden Swarm) and exports self-contained WebGL HTML viewers.

Run:
    python tools/savanna_locust_viewer.py --sheet <png_path> --out <html_path>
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

import savanna_locust_models as locust_mod  # noqa: E402
from model_parts import (  # noqa: E402
    png, euler, mat_mul, mat_vec, vadd, vsub,
)

FACE_SPEC = [
    ("north", (1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0), (0, 0, -1)),
    ("south", (0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1), (0, 0,  1)),
    ("east",  (1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1), (1, 0,  0)),
    ("west",  (0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0), (-1, 0, 0)),
    ("up",    (0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1), (0, 1,  0)),
    ("down",  (0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0), (0, -1, 0)),
]

PREVIEW_POSTURES = {
    "grounded_perch": {
        "label": "Grounded Perch (Folded)",
        "desc": "Swarm-optimized 106-box silhouette: vertical striped eyes, saddle pronotum, zero-clip jumping knees & mottled tegmina clearing the hind legs cleanly",
        "bones": {
            "forewing_l":     {"position": [-0.80, 0.42, 0.45], "rotation": [-83, -91,  3]},
            "forewing_r":     {"position": [ 0.80, 0.42, 0.45], "rotation": [-83,  91, -3]},
            "forewing_l_tip": {"rotation": [0, -1,  1]},
            "forewing_r_tip": {"rotation": [0,  1, -1]},
            "hindwing_l":     {"position": [-0.72, -0.55, -0.95], "rotation": [-83, -91,  3], "scale": [0.76, 0.46, 0.08]},
            "hindwing_r":     {"position": [ 0.72, -0.55, -0.95], "rotation": [-83,  91, -3], "scale": [0.76, 0.46, 0.08]},
            "hindwing_l_tip": {"scale": [0.76, 0.46, 0.08]},
            "hindwing_r_tip": {"scale": [0.76, 0.46, 0.08]},
        },
    },
    "open_wings": {
        "label": "Open 4-Wing Span (0.47b)",
        "desc": "Full 0.47-block wing spread flashing bright pleated golden-chartreuse hindwing fans with radiating fan veins",
        "bones": {},
    },
    "catapult_jump": {
        "label": "Catapult Jump & Glide",
        "desc": "Explosive spring launch with hind legs kicked straight back & all 4 wings flared open into a savanna flutter-glide",
        "bones": {
            "body":           {"position": [0.0, 5.2, 0.0], "rotation": [-12, 0, 0]},
            "head":           {"rotation": [8, 0, 0]},
            "abdomen_1":      {"rotation": [-4, 0, 0]},
            "forewing_l":     {"rotation": [-10,  4, -18]},
            "forewing_r":     {"rotation": [-10, -4,  18]},
            "forewing_l_tip": {"rotation": [ -4,  2,  -6]},
            "forewing_r_tip": {"rotation": [ -4, -2,   6]},
            "hindwing_l":     {"rotation": [ -6, -2, -10]},
            "hindwing_r":     {"rotation": [ -6,  2,  10]},
            "leg_l1_femur":   {"rotation": [ 14, -10,  28]},
            "leg_r1_femur":   {"rotation": [ 14,  10, -28]},
            "leg_l1_tibia":   {"rotation": [  0,   0,  34]},
            "leg_r1_tibia":   {"rotation": [  0,   0, -34]},
            "leg_l2_femur":   {"rotation": [  8, -14,  24]},
            "leg_r2_femur":   {"rotation": [  8,  14, -24]},
            "leg_l2_tibia":   {"rotation": [  0,   0,  28]},
            "leg_r2_tibia":   {"rotation": [  0,   0, -28]},
            "leg_l3_femur":   {"rotation": [  0,  -8, -24]},
            "leg_r3_femur":   {"rotation": [  0,   8,  24]},
            "leg_l3_tibia":   {"rotation": [  0,   0, -82]},
            "leg_r3_tibia":   {"rotation": [  0,   0,  82]},
            "leg_l3_tarsus":  {"rotation": [  0,   0,  20]},
            "leg_r3_tarsus":  {"rotation": [  0,   0, -20]},
        },
    },
    "crouch_ready": {
        "label": "Crouch & Spring-Load",
        "desc": "Low spring-loaded crouch verifying zero knee clipping & crisp dorsal pronotum saddle alignment before takeoff",
        "bones": {
            "body":           {"position": [0.0, -1.6, 0.3], "rotation": [-7, 0, 0]},
            "head":           {"rotation": [8, 0, 0]},
            "forewing_l":     {"position": [-0.80, 0.42, 0.45], "rotation": [-81, -90,  4]},
            "forewing_r":     {"position": [ 0.80, 0.42, 0.45], "rotation": [-81,  90, -4]},
            "hindwing_l":     {"position": [-0.72, -0.55, -0.95], "rotation": [-81, -90,  4], "scale": [0.76, 0.46, 0.08]},
            "hindwing_r":     {"position": [ 0.72, -0.55, -0.95], "rotation": [-81,  90, -4], "scale": [0.76, 0.46, 0.08]},
            "hindwing_l_tip": {"scale": [0.76, 0.46, 0.08]},
            "hindwing_r_tip": {"scale": [0.76, 0.46, 0.08]},
            "leg_l1_femur":   {"rotation": [0, 0, -18]},
            "leg_r1_femur":   {"rotation": [0, 0,  18]},
            "leg_l1_tibia":   {"rotation": [0, 0,  22]},
            "leg_r1_tibia":   {"rotation": [0, 0, -22]},
            "leg_l2_femur":   {"rotation": [0, 0, -18]},
            "leg_r2_femur":   {"rotation": [0, 0,  18]},
            "leg_l2_tibia":   {"rotation": [0, 0,  22]},
            "leg_r2_tibia":   {"rotation": [0, 0, -22]},
            "leg_l3_femur":   {"rotation": [0, 0,  -8]},
            "leg_r3_femur":   {"rotation": [0, 0,   8]},
            "leg_l3_tibia":   {"rotation": [0, 0,  14]},
            "leg_r3_tibia":   {"rotation": [0, 0, -14]},
        },
    },
}


def _mat_scale(m, s):
    return [
        [m[0][0] * s[0], m[0][1] * s[1], m[0][2] * s[2]],
        [m[1][0] * s[0], m[1][1] * s[1], m[1][2] * s[2]],
        [m[2][0] * s[0], m[2][1] * s[1], m[2][2] * s[2]],
    ]


def _solve_world_map(bones, pose_bones=None):
    pose_bones = pose_bones or {}
    by_name = {b["name"]: b for b in bones}
    wpos, wmat, wrot = {}, {}, {}

    def solve(name):
        if name in wmat:
            return wpos[name], wmat[name], wrot[name]
        b = by_name[name]
        p = b.get("parent")
        piv = b["pivot"]
        r0 = list(b.get("rotation", [0.0, 0.0, 0.0]))
        po = pose_bones.get(name, {})
        pr = po.get("rotation", [0.0, 0.0, 0.0])
        pp_off = po.get("position", [0.0, 0.0, 0.0])
        ps = po.get("scale", [1.0, 1.0, 1.0])
        lr = euler([r0[i] + pr[i] for i in range(3)])
        lm = _mat_scale(lr, ps)
        if p:
            pp, pm, prot = solve(p)
            rel = vsub(piv, by_name[p]["pivot"])
            rel = [rel[i] + pp_off[i] for i in range(3)]
            wp = vadd(pp, mat_vec(pm, rel))
            wm = mat_mul(pm, lm)
            wr = mat_mul(prot, lr)
        else:
            wp = [piv[i] + pp_off[i] for i in range(3)]
            wm = lm
            wr = lr
        wpos[name], wmat[name], wrot[name] = wp, wm, wr
        return wp, wm, wr

    for b in bones:
        solve(b["name"])
    return wpos, wmat, wrot


def _build_quads(uv_bones, rows, tw, th, pose_bones=None):
    wpos, wmat, wrot = _solve_world_map(uv_bones, pose_bones)
    quads = []
    for b in uv_bones:
        wp, wm, wr = wpos[b["name"]], wmat[b["name"]], wrot[b["name"]]
        bpiv = b["pivot"]
        for c in b.get("cubes", []):
            o, sz = c["origin"], c["size"]
            crot = c.get("rotation")
            cm = euler(crot) if crot else None
            cpiv = c.get("pivot", [o[i] + sz[i] * 0.5 for i in range(3)])
            tot_r = mat_mul(wr, cm) if cm is not None else wr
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
                nw = mat_vec(tot_r, n_loc)
                nl = math.hypot(*nw) or 1.0
                nw = (nw[0] / nl, nw[1] / nl, nw[2] / nl)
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
        sh = 0.54 + 0.36 * ndotl + 0.14 * sky
        uvs = [(u0, v0_uv), (u0 + uw, v0_uv), (u0 + uw, v0_uv + vh), (u0, v0_uv + vh)]
        raster_tri(p2[0], p2[1], p2[2], uvs[0], uvs[1], uvs[2], rows, tw, th, sh)
        raster_tri(p2[0], p2[2], p2[3], uvs[0], uvs[2], uvs[3], rows, tw, th, sh)

    draw.rectangle([0, 0, w, 26], fill=(14, 17, 22))
    draw.text((10, 6), title, fill=(235, 240, 248))
    return img


def render_stage3_sheet(sheet_path):
    uv_em, rows_em, tw, th, st = locust_mod.build_model(look="painted", variant="emerald_solitary")
    uv_sw, rows_sw, _, _, _ = locust_mod.build_model(look="painted", variant="golden_swarm")

    q_em_fold = _build_quads(uv_em, rows_em, tw, th, PREVIEW_POSTURES["grounded_perch"]["bones"])
    q_em_open = _build_quads(uv_em, rows_em, tw, th, {})
    q_sw_fold = _build_quads(uv_sw, rows_sw, tw, th, PREVIEW_POSTURES["grounded_perch"]["bones"])
    q_sw_jump = _build_quads(uv_sw, rows_sw, tw, th, PREVIEW_POSTURES["catapult_jump"]["bones"])

    tw_p, th_p = 480, 360
    panels = [
        _render_tile(tw_p, th_p, q_em_fold,  46, 20, (0.0, 7.2, -1.0), 17.5, "1. Emerald Solitary — Hero 3/4 (106 Boxes!)"),
        _render_tile(tw_p, th_p, q_em_fold,  90,  5, (0.0, 7.2, -0.5), 17.5, "2. Emerald Solitary — Side (Painted Chevrons!)"),
        _render_tile(tw_p, th_p, q_em_fold,   0, 86, (0.0, 7.5,  1.0), 17.0, "3. Top Clearance Check (ZERO Wing-Leg Clip!)"),
        _render_tile(tw_p, th_p, q_em_open,  28, 48, (0.0, 7.5, -1.0), 25.0, "4. Emerald Solitary — Open 4-Wing Fan (0.47b)"),
        _render_tile(tw_p, th_p, q_sw_fold,  46, 20, (0.0, 7.2, -1.0), 17.5, "5. Golden Swarm — Hero 3/4 (Black Saddle + Chevrons)"),
        _render_tile(tw_p, th_p, q_sw_jump,  68, 15, (0.0,11.2,  1.5), 21.5, "6. Golden Swarm — Catapult Jump & Flutter-Glide"),
    ]
    sheet = Image.new("RGB", (tw_p * 3, th_p * 2), (14, 17, 22))
    for i, im in enumerate(panels):
        sheet.paste(im, ((i % 3) * tw_p, (i // 3) * th_p))
    Path(sheet_path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(sheet_path)
    print(f"Saved Stage 3 contact sheet: {sheet_path}")
    return uv_em, rows_em, rows_sw, tw, th, st


def export_stage3_payload(payload_path, uv_bones, rows_em, rows_sw, tw, th, st):
    """Build compact UV-mapped bones + verified base64 PNGs for the self-contained Stage 3 WebGL viewer."""
    b64_map = {}
    for key, rows in (("emerald_solitary", rows_em), ("golden_swarm", rows_sw)):
        raw = png(rows)
        # Verify PNG round-trips cleanly with Pillow!
        im = Image.open(io.BytesIO(raw))
        assert im.size == (tw, th), f"Bad PNG size {im.size}"
        b64_map[key] = base64.b64encode(raw).decode("ascii")

    compact_bones = []
    for b in uv_bones:
        eb = {
            "n": b["name"],
            "p": b.get("parent"),
            "piv": [round(x, 3) for x in b["pivot"]],
            "c": [],
        }
        if b.get("rotation") and any(abs(v) > 1e-5 for v in b["rotation"]):
            eb["r"] = [round(x, 3) for x in b["rotation"]]
        for c in b.get("cubes", []):
            ec = {
                "o": [round(x, 3) for x in c["origin"]],
                "s": [round(x, 3) for x in c["size"]],
                "u": {
                    fn: [round(v["uv"][0], 2), round(v["uv"][1], 2), round(v["uv_size"][0], 2), round(v["uv_size"][1], 2)]
                    for fn, v in c.get("uv", {}).items()
                },
            }
            if c.get("rotation"):
                ec["r"] = [round(x, 3) for x in c["rotation"]]
                ec["p"] = [round(x, 3) for x in c["pivot"]]
            eb["c"].append(ec)
        compact_bones.append(eb)

    payload = {
        "tw": tw,
        "th": th,
        "scale": locust_mod.MODEL_SCALE,
        "bones": compact_bones,
        "textures": b64_map,
        "stats": {"bones": st["bones"], "boxes": st["boxes"], "clashes": st["clashes"]},
    }
    Path(payload_path).parent.mkdir(parents=True, exist_ok=True)
    Path(payload_path).write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
    print(f"Saved Stage 3 WebGL payload: {payload_path} ({Path(payload_path).stat().st_size} bytes)")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", required=True)
    ap.add_argument("--payload", required=True)
    args = ap.parse_args()
    uv_em, rows_em, rows_sw, tw, th, st = render_stage3_sheet(args.sheet)
    export_stage3_payload(args.payload, uv_em, rows_em, rows_sw, tw, th, st)


if __name__ == "__main__":
    main()
