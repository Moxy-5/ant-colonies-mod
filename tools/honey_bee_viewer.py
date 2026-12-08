"""East African Honeybee — Z-Buffered RGBA UV Self-Check Renderer & Pose Contact Sheet.

Renders crisp pixel-accurate multi-angle orthographic + 3/4 hero + pose contact sheets directly
from honey_bee_models.py (exact GeckoLib bone hierarchy, cube rotations, UV rects, alpha-cutout
fur fins/antennae, and alpha-blended frosted veined wings) so every angle can be checked visually
against references/inspiration/honey_bee.png before showing the user!

Run:
    python tools/honey_bee_viewer.py --sheet <output.png>
"""
import argparse
import math
import sys
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import honey_bee_models as bee_mod  # noqa: E402
from model_parts import euler, mat_mul, mat_vec, vadd, vsub  # noqa: E402

FACE_SPEC = [
    ("north", (1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0), (0, 0, -1)),
    ("south", (0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1), (0, 0,  1)),
    ("east",  (1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1), (1, 0,  0)),
    ("west",  (0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0), (-1, 0, 0)),
    ("up",    (0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1), (0, 1,  0)),
    ("down",  (0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0), (0, -1, 0)),
]

# Key expressive poses matching references/inspiration/honey_bee.png!
POSES = {
    "rest": {},
    "hover": {
        "body": {"position": [0.0, 2.2, 0.0], "rotation": [-8.0, 0.0, 0.0]},
        "head": {"rotation": [6.0, 0.0, 0.0]},
        "wing_l": {"rotation": [5.0, 12.0, -6.0]},
        "wing_r": {"rotation": [5.0, -12.0, 6.0]},
        "leg_l1_femur": {"rotation": [12.0, 0.0, 14.0]},
        "leg_r1_femur": {"rotation": [12.0, 0.0, -14.0]},
        "leg_l2_femur": {"rotation": [14.0, 0.0, 16.0]},
        "leg_r2_femur": {"rotation": [14.0, 0.0, -16.0]},
        "leg_l3_femur": {"rotation": [20.0, 0.0, 12.0]},
        "leg_r3_femur": {"rotation": [20.0, 0.0, -12.0]},
    },
    "curtain": {
        "wing_l": {"rotation": [-10.0, -13.0, 12.0]},
        "wing_r": {"rotation": [-10.0,  13.0, -12.0]},
        "abdomen_1": {"rotation": [3.0, 0.0, 0.0]},
        "abdomen_2": {"rotation": [4.0, 0.0, 0.0]},
    },
    "pollinate": {
        "body": {"position": [0.0, -0.4, 0.0], "rotation": [-18.0, 0.0, 0.0]},
        "head": {"rotation": [26.0, 0.0, 0.0]},
        "ant_l": {"rotation": [22.0, -8.0, 0.0]},
        "ant_r": {"rotation": [22.0,  8.0, 0.0]},
        "wing_l": {"rotation": [14.0, 14.0, -10.0]},
        "wing_r": {"rotation": [14.0, -14.0, 10.0]},
    },
    "sting": {
        "body": {"position": [0.0, 2.5, 0.0], "rotation": [12.0, 0.0, 0.0]},
        "abdomen_1": {"rotation": [-20.0, 0.0, 0.0]},
        "abdomen_2": {"rotation": [-26.0, 0.0, 0.0]},
        "abdomen_3": {"rotation": [-24.0, 0.0, 0.0]},
        "stinger":   {"position": [0.0, -0.25, 3.25], "rotation": [-6.0, 0.0, 0.0]},
        "wing_l": {"rotation": [12.0, 22.0, -14.0]},
        "wing_r": {"rotation": [12.0, -22.0, 14.0]},
        "leg_l1_femur": {"rotation": [-20.0, 0.0, 10.0]},
        "leg_r1_femur": {"rotation": [-20.0, 0.0, -10.0]},
        "leg_l3_femur": {"rotation": [18.0, 0.0, 14.0]},
        "leg_r3_femur": {"rotation": [18.0, 0.0, -14.0]},
    },
}


def _bone_transforms(bones, pose):
    by_name = {b["name"]: b for b in bones}
    out = {}

    def solve(name):
        if name in out:
            return out[name]
        b = by_name[name]
        piv = list(b.get("pivot", [0.0, 0.0, 0.0]))
        rest_r = list(b.get("rotation", [0.0, 0.0, 0.0]))
        ch = pose.get(name, {})
        pr = ch.get("rotation", [0.0, 0.0, 0.0])
        pp = ch.get("position", [0.0, 0.0, 0.0])
        rm = euler([rest_r[i] + pr[i] for i in range(3)])
        parent = b.get("parent")
        if parent and parent in by_name:
            pm, pt = solve(parent)
            M = mat_mul(pm, rm)
            inner = vsub(vadd(piv, pp), mat_vec(rm, piv))
            T = vadd(mat_vec(pm, inner), pt)
        else:
            M = rm
            T = vsub(vadd(piv, pp), mat_vec(rm, piv))
        out[name] = (M, T)
        return M, T

    for b in bones:
        solve(b["name"])
    return out


def _camera_basis(yaw_deg, pitch_deg):
    # Camera looks from direction (sin(yaw)cos(pitch), sin(pitch), cos(yaw)cos(pitch)) toward origin
    yr = math.radians(yaw_deg)
    pr = math.radians(pitch_deg)
    fwd = (-math.sin(yr) * math.cos(pr), -math.sin(pr), -math.cos(yr) * math.cos(pr))
    up0 = (0.0, 1.0, 0.0) if abs(pitch_deg) < 85 else (0.0, 0.0, -1.0 if pitch_deg > 0 else 1.0)
    # right = fwd x up0
    rx = fwd[1] * up0[2] - fwd[2] * up0[1]
    ry = fwd[2] * up0[0] - fwd[0] * up0[2]
    rz = fwd[0] * up0[1] - fwd[1] * up0[0]
    rl = math.hypot(rx, ry, rz) or 1.0
    right = (rx / rl, ry / rl, rz / rl)
    # up = right x fwd
    ux = right[1] * fwd[2] - right[2] * fwd[1]
    uy = right[2] * fwd[0] - right[0] * fwd[2]
    uz = right[0] * fwd[1] - right[1] * fwd[0]
    return right, (ux, uy, uz), fwd


def render_view(model, width, height, yaw_deg, pitch_deg, pose_name="rest",
                zoom=8.5, target=(0.0, 7.5, -0.5), bg=(28, 30, 36)):
    bones = model["bones"]
    rows = model["rows"]
    tw, th = model["tex_w"], model["tex_h"]
    pose = POSES.get(pose_name, {})
    xforms = _bone_transforms(bones, pose)
    right, up, fwd = _camera_basis(yaw_deg, pitch_deg)

    sun = (0.48, 0.78, -0.40)
    sl = math.hypot(*sun)
    sun = tuple(v / sl for v in sun)

    buf = [bg] * (width * height)
    zbuf = [-1e9] * (width * height)
    trans_tris = []

    def proj(p):
        dx, dy, dz = p[0] - target[0], p[1] - target[1], p[2] - target[2]
        cx = dx * right[0] + dy * right[1] + dz * right[2]
        cy = dx * up[0] + dy * up[1] + dz * up[2]
        cz = -(dx * fwd[0] + dy * fwd[1] + dz * fwd[2])  # larger cz = closer to camera
        return (width * 0.5 + cx * zoom, height * 0.52 - cy * zoom, cz)

    def raster_tri(p0, p1, p2, uv0, uv1, uv2, shade_k, alpha_blend=False):
        x0, y0, z0 = p0
        x1, y1, z1 = p1
        x2, y2, z2 = p2
        area = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0)
        if abs(area) < 1e-4:
            return
        minx = max(0, int(math.floor(min(x0, x1, x2))))
        maxx = min(width - 1, int(math.ceil(max(x0, x1, x2))))
        miny = max(0, int(math.floor(min(y0, y1, y2))))
        maxy = min(height - 1, int(math.ceil(max(y0, y1, y2))))
        inv_a = 1.0 / area
        for py in range(miny, maxy + 1):
            cy = py + 0.5
            for px in range(minx, maxx + 1):
                cx = px + 0.5
                w0 = ((x1 - cx) * (y2 - cy) - (y1 - cy) * (x2 - cx)) * inv_a
                w1 = ((x2 - cx) * (y0 - cy) - (y2 - cy) * (x0 - cx)) * inv_a
                w2 = 1.0 - w0 - w1
                if w0 < -1e-4 or w1 < -1e-4 or w2 < -1e-4:
                    continue
                zz = w0 * z0 + w1 * z1 + w2 * z2
                idx = py * width + px
                if zz <= zbuf[idx]:
                    continue
                u = w0 * uv0[0] + w1 * uv1[0] + w2 * uv2[0]
                v = w0 * uv0[1] + w1 * uv1[1] + w2 * uv2[1]
                tx = max(0, min(tw - 1, int(math.floor(u))))
                ty = max(0, min(th - 1, int(math.floor(v))))
                r, g, b, a = rows[ty][tx]
                if a < 10:
                    continue
                sr = min(255, int(r * shade_k))
                sg = min(255, int(g * shade_k))
                sb = min(255, int(b * shade_k))
                if alpha_blend and a < 250:
                    af = a / 255.0
                    br, bgc, bb = buf[idx]
                    buf[idx] = (
                        int(sr * af + br * (1.0 - af)),
                        int(sg * af + bgc * (1.0 - af)),
                        int(sb * af + bb * (1.0 - af)),
                    )
                else:
                    zbuf[idx] = zz
                    buf[idx] = (sr, sg, sb)

    # Collect & draw opaque first, then translucent wings back-to-front
    for b in bones:
        M, T = xforms[b["name"]]
        is_wing = b["name"].startswith("wing_")
        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            crot = c.get("rotation")
            cpiv = c.get("pivot", [0.0, 0.0, 0.0])
            cm = euler(crot) if crot and any(abs(r) > 1e-6 for r in crot) else None
            uv_map = c.get("uv", {})
            for fname, v0, v1, v2, v3, nloc in FACE_SPEC:
                if fname not in uv_map:
                    continue
                u0, v0t = uv_map[fname]["uv"]
                uw, vh = uv_map[fname]["uv_size"]
                uvs = [(u0, v0t), (u0 + uw, v0t), (u0 + uw, v0t + vh), (u0, v0t + vh)]
                pts = []
                for vx, vy, vz in (v0, v1, v2, v3):
                    p = [ox + vx * sx, oy + vy * sy, oz + vz * sz]
                    if cm is not None:
                        p = vadd(cpiv, mat_vec(cm, vsub(p, cpiv)))
                    wp = vadd(mat_vec(M, p), T)
                    pts.append(proj(wp))
                wn = mat_vec(M, mat_vec(cm, nloc) if cm is not None else nloc)
                nl = math.hypot(*wn) or 1.0
                wn = tuple(v / nl for v in wn)
                # Double-sided lighting for thin alpha-cutout cards!
                ndl = abs(wn[0] * sun[0] + wn[1] * sun[1] + wn[2] * sun[2]) if (is_wing or min(sx, sy, sz) < 0.25) else max(0.0, wn[0] * sun[0] + wn[1] * sun[1] + wn[2] * sun[2])
                shade_k = 0.56 + 0.50 * ndl + 0.10 * max(0.0, wn[1])
                if is_wing:
                    zc = 0.25 * (pts[0][2] + pts[1][2] + pts[2][2] + pts[3][2])
                    trans_tris.append((zc, pts[0], pts[1], pts[2], uvs[0], uvs[1], uvs[2], shade_k))
                    trans_tris.append((zc, pts[0], pts[2], pts[3], uvs[0], uvs[2], uvs[3], shade_k))
                else:
                    raster_tri(pts[0], pts[1], pts[2], uvs[0], uvs[1], uvs[2], shade_k, alpha_blend=False)
                    raster_tri(pts[0], pts[2], pts[3], uvs[0], uvs[2], uvs[3], shade_k, alpha_blend=False)

    # Sort translucent triangles back-to-front
    trans_tris.sort(key=lambda item: item[0])
    for _, p0, p1, p2, uv0, uv1, uv2, sk in trans_tris:
        raster_tri(p0, p1, p2, uv0, uv1, uv2, sk, alpha_blend=True)

    im = Image.new("RGB", (width, height))
    im.putdata(buf)
    return im


def render_contact_sheet(out_path):
    worker = bee_mod.build_model("worker", pollen=False, plain=False)
    worker_pollen = bee_mod.build_model("worker", pollen=True, plain=False)
    worker_plain = bee_mod.build_model("worker", pollen=False, plain=True)
    drone = bee_mod.build_model("drone", pollen=False, plain=False)
    queen = bee_mod.build_model("queen", pollen=False, plain=False)

    pw, ph = 300, 260
    panels = [
        ("Front (Worker 26c)",   render_view(worker, pw, ph, 180,  4, "rest", zoom=9.2, target=(0, 7.2, -1.5))),
        ("Side (Worker 26c)",    render_view(worker, pw, ph, -90,  4, "rest", zoom=7.8, target=(0, 7.2, -1.0))),
        ("Back (Worker 26c)",    render_view(worker, pw, ph,   0,  8, "rest", zoom=9.2, target=(0, 7.2,  1.0))),
        ("Top (Worker 26c)",     render_view(worker, pw, ph, 180, 88, "rest", zoom=7.6, target=(0, 7.2, -1.0))),

        ("3/4 Hero Hover",       render_view(worker, pw, ph, -132, 16, "hover", zoom=8.0, target=(0, 8.6, -1.5), bg=(82, 124, 186))),
        ("Plain 3D Shape (26c)", render_view(worker_plain, pw, ph, -132, 16, "rest", zoom=8.2, target=(0, 7.2, -1.2))),
        ("Forager + Pollen (28c)", render_view(worker_pollen, pw, ph, -135, 14, "pollinate", zoom=8.0, target=(0, 6.8, -1.5))),
        ("Stinging Pose",        render_view(worker, pw, ph, -125, 12, "sting", zoom=7.8, target=(0, 8.8, -0.5))),

        ("Curtain Cling Pose",   render_view(worker, pw, ph, -138, 22, "curtain", zoom=8.4, target=(0, 7.2, -1.0))),
        ("Drone (26c, 0.28b)",   render_view(drone,  pw, ph, -135, 16, "rest", zoom=6.8, target=(0, 8.2, -1.0))),
        ("Queen (27c, 0.34b)",   render_view(queen,  pw, ph, -132, 16, "rest", zoom=6.2, target=(0, 8.0,  0.5))),
        ("Bottom (Worker 26c)",  render_view(worker, pw, ph, 180, -88, "rest", zoom=7.6, target=(0, 7.2, -1.0))),
    ]

    cols, rows_n = 4, 3
    sheet = Image.new("RGB", (cols * pw, rows_n * ph), (20, 22, 26))
    draw = ImageDraw.Draw(sheet)
    for idx, (label, img) in enumerate(panels):
        cx = (idx % cols) * pw
        cy = (idx // cols) * ph
        sheet.paste(img, (cx, cy))
        draw.rectangle([cx, cy, cx + pw - 1, cy + ph - 1], outline=(55, 60, 72))
        draw.rectangle([cx + 6, cy + 6, cx + 195, cy + 24], fill=(16, 18, 22))
        draw.text((cx + 12, cy + 9), label, fill=(245, 220, 140))

    Path(out_path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)
    print(f"Saved contact sheet: {out_path} ({sheet.size[0]}x{sheet.size[1]})")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", required=True)
    args = ap.parse_args()
    render_contact_sheet(args.sheet)
