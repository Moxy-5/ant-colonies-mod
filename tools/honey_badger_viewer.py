"""African Honey Badger — Z-Buffered Full-Body Self-Check Renderer.

Renders an 8-panel multi-angle & pose contact sheet matching every view on the user's
inspiration sheet (Hero 3/4, Left Side, Right Side, Dead-On Front, Dead-On Back, Top Mantle,
Claw Detail Close-Up, and Plain Clay 3/4) so proportions, mantle flow, leg stance, claw curves,
and tail drape are visually verified before building the interactive 3D Sidebar HTML viewer!

Run:
    python tools/honey_badger_viewer.py --sheet <png_path>
"""
import argparse
import math
import sys
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import honey_badger_models as hb_mod  # noqa: E402
from model_parts import euler, mat_mul, mat_vec, vadd, vsub  # noqa: E402

FACE_SPEC = [
    ("north", (1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0), (0, 0, -1)),
    ("south", (0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1), (0, 0,  1)),
    ("east",  (1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1), (1, 0,  0)),
    ("west",  (0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0), (-1, 0, 0)),
    ("up",    (0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1), (0, 1,  0)),
    ("down",  (0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0), (0, -1, 0)),
]

# Reference-inspired body & expression poses!
POSES = {
    "rest": {},
    "hero_snarl": {
        "chest":        {"rotation": [ 4.0,  0.0, 0.0]},
        "neck":         {"rotation": [ 5.0, -4.0, 0.0]},
        "head":         {"rotation": [-3.0, -5.0, 0.0]},
        "jaw":          {"rotation": [20.0,  0.0, 0.0]},
        "tongue":       {"rotation": [-5.0,  0.0, 0.0]},
        "brow_l":       {"rotation": [ 2.0,  0.0, -6.0]},
        "brow_r":       {"rotation": [ 2.0,  0.0,  6.0]},
        "leg_fl_upper": {"rotation": [-18.0, 0.0,  0.0]},
        "leg_fl_lower": {"rotation": [ 14.0, 0.0,  0.0]},
        "leg_fl_paw":   {"rotation": [  0.0, 0.0,  0.0]},
        "leg_fr_upper": {"rotation": [ 12.0, 0.0,  0.0]},
        "leg_fr_lower": {"rotation": [-10.0, 0.0,  0.0]},
        "tail_1":       {"rotation": [  6.0, 0.0,  0.0]},
    },
    "wide_roar": {
        "body":         {"position": [0.0, -0.45, 0.0]},
        "chest":        {"rotation": [-5.0, 0.0, 0.0]},
        "neck":         {"rotation": [-6.0, 0.0, 0.0]},
        "head":         {"rotation": [-7.0, 0.0, 0.0]},
        "jaw":          {"rotation": [40.0, 0.0, 0.0]},
        "tongue":       {"rotation": [-10.0, 0.0, 0.0]},
        "brow_l":       {"rotation": [ 3.0, 0.0, -9.0]},
        "brow_r":       {"rotation": [ 3.0, 0.0,  9.0]},
        "tail_1":       {"rotation": [16.0, 0.0, 0.0]},
        "tail_2":       {"rotation": [12.0, 0.0, 0.0]},
    },
    "dig": {
        "body":         {"position": [0.0, -1.1, 0.0], "rotation": [14.0, 0.0, 0.0]},
        "chest":        {"rotation": [12.0, 0.0, 0.0]},
        "neck":         {"rotation": [16.0, 0.0, 0.0]},
        "head":         {"rotation": [ 8.0, 0.0, 0.0]},
        "leg_fl_upper": {"rotation": [-24.0, 0.0,  4.0]},
        "leg_fl_lower": {"rotation": [ 10.0, 0.0, -4.0]},
        "leg_fr_upper": {"rotation": [ -8.0, 0.0, -4.0]},
        "leg_fr_lower": {"rotation": [ 18.0, 0.0,  4.0]},
        "leg_hl_upper": {"rotation": [-12.0, 0.0,  0.0]},
        "leg_hr_upper": {"rotation": [-12.0, 0.0,  0.0]},
    },
}


def _rot_mat(rot_deg):
    return euler(rot_deg)


def _bone_world_transforms(bones, pose):
    by_name = {b["name"]: b for b in bones}
    world = {}

    def solve(name):
        if name in world:
            return world[name]
        b = by_name[name]
        piv = b.get("pivot", [0.0, 0.0, 0.0])
        p = pose.get(name, {})
        rot = p.get("rotation", [0.0, 0.0, 0.0])
        pos = p.get("position", [0.0, 0.0, 0.0])
        R_loc = _rot_mat(rot)
        t_loc = vsub(vadd(piv, pos), mat_vec(R_loc, piv))
        parent = b.get("parent")
        if parent and parent in by_name:
            Rp, tp = solve(parent)
            R = mat_mul(Rp, R_loc)
            t = vadd(mat_vec(Rp, t_loc), tp)
        else:
            R, t = R_loc, t_loc
        world[name] = (R, t)
        return R, t

    for b in bones:
        solve(b["name"])
    return world


def _cube_world_verts(c, Rb, tb):
    ox, oy, oz = c["origin"]
    sx, sy, sz = c["size"]
    R_c = _rot_mat(c["rotation"]) if "rotation" in c else ((1, 0, 0), (0, 1, 0), (0, 0, 1))
    piv_c = c.get("pivot", [ox + sx * 0.5, oy + sy * 0.5, oz + sz * 0.5])
    t_c = vsub(piv_c, mat_vec(R_c, piv_c))
    R = mat_mul(Rb, R_c)
    t = vadd(mat_vec(Rb, t_c), tb)

    verts = {}
    for ix in (0, 1):
        for iy in (0, 1):
            for iz in (0, 1):
                p = (ox + ix * sx, oy + iy * sy, oz + iz * sz)
                verts[(ix, iy, iz)] = vadd(mat_vec(R, p), t)
    return verts, R


def render_view(model, width, height, yaw_deg, pitch_deg, pose_name="rest",
                zoom=9.5, target=(0.0, 5.8, 0.2), bg=(34, 38, 44)):
    bones = model["bones"]
    rows = model["rows"]
    tex_w = model["tex_w"]
    tex_h = model["tex_h"]
    pose = POSES.get(pose_name, {})
    world = _bone_world_transforms(bones, pose)

    yr = math.radians(yaw_deg)
    pr = math.radians(pitch_deg)
    cam_dir = (
        math.sin(yr) * math.cos(pr),
        math.sin(pr),
        math.cos(yr) * math.cos(pr),
    )
    rx, ry, rz = cam_dir[2], 0.0, -cam_dir[0]
    rl = math.hypot(rx, rz)
    right = (1.0, 0.0, 0.0) if rl < 1e-6 else (rx / rl, 0.0, rz / rl)
    up = (
        cam_dir[1] * right[2] - cam_dir[2] * right[1],
        cam_dir[2] * right[0] - cam_dir[0] * right[2],
        cam_dir[0] * right[1] - cam_dir[1] * right[0],
    )

    l_raw = (0.45, 0.78, -0.52)
    ll = math.sqrt(sum(v * v for v in l_raw))
    light = tuple(v / ll for v in l_raw)
    l2_raw = (-0.55, 0.28, 0.45)
    l2l = math.sqrt(sum(v * v for v in l2_raw))
    light2 = tuple(v / l2l for v in l2_raw)

    img = Image.new("RGB", (width, height), bg)
    pix = img.load()
    zbuf = [[-1e9] * width for _ in range(height)]

    cx_scr = width * 0.5
    cy_scr = height * 0.5

    def project(p):
        dx = p[0] - target[0]
        dy = p[1] - target[1]
        dz = p[2] - target[2]
        px = dx * right[0] + dy * right[1] + dz * right[2]
        py = dx * up[0] + dy * up[1] + dz * up[2]
        pz = dx * cam_dir[0] + dy * cam_dir[1] + dz * cam_dir[2]
        dist = 72.0
        persp = dist / max(10.0, dist - pz)
        sx = cx_scr + px * zoom * persp
        sy = cy_scr - py * zoom * persp
        return sx, sy, pz

    for b in bones:
        Rb, tb = world[b["name"]]
        for c in b.get("cubes", []):
            verts, Rc = _cube_world_verts(c, Rb, tb)
            uvs = c.get("uv", {})
            for fname, c0, c1, c2, c3, n_loc in FACE_SPEC:
                if fname not in uvs:
                    continue
                nw = mat_vec(Rc, n_loc)
                ndc = nw[0] * cam_dir[0] + nw[1] * cam_dir[1] + nw[2] * cam_dir[2]
                if ndc <= -0.02:
                    continue
                lit = (
                    0.46
                    + 0.44 * max(0.0, nw[0] * light[0] + nw[1] * light[1] + nw[2] * light[2])
                    + 0.16 * max(0.0, nw[0] * light2[0] + nw[1] * light2[1] + nw[2] * light2[2])
                )
                u0, v0 = uvs[fname]["uv"]
                uw, vh = uvs[fname]["uv_size"]

                p0 = project(verts[c0])
                p1 = project(verts[c1])
                p2 = project(verts[c2])
                p3 = project(verts[c3])

                for (a, bpt, cpt, ua, va, ub, vb, uc, vc) in (
                    (p0, p1, p2, 0.0, 0.0, 1.0, 0.0, 1.0, 1.0),
                    (p0, p2, p3, 0.0, 0.0, 1.0, 1.0, 0.0, 1.0),
                ):
                    minx = max(0, int(math.floor(min(a[0], bpt[0], cpt[0]))))
                    maxx = min(width - 1, int(math.ceil(max(a[0], bpt[0], cpt[0]))))
                    miny = max(0, int(math.floor(min(a[1], bpt[1], cpt[1]))))
                    maxy = min(height - 1, int(math.ceil(max(a[1], bpt[1], cpt[1]))))
                    denom = (bpt[1] - cpt[1]) * (a[0] - cpt[0]) + (cpt[0] - bpt[0]) * (a[1] - cpt[1])
                    if abs(denom) < 1e-6:
                        continue
                    inv_d = 1.0 / denom
                    for y in range(miny, maxy + 1):
                        py_c = y + 0.5
                        zrow = zbuf[y]
                        for x in range(minx, maxx + 1):
                            px_c = x + 0.5
                            w0 = ((bpt[1] - cpt[1]) * (px_c - cpt[0]) + (cpt[0] - bpt[0]) * (py_c - cpt[1])) * inv_d
                            if w0 < -1e-4:
                                continue
                            w1 = ((cpt[1] - a[1]) * (px_c - cpt[0]) + (a[0] - cpt[0]) * (py_c - cpt[1])) * inv_d
                            if w1 < -1e-4:
                                continue
                            w2 = 1.0 - w0 - w1
                            if w2 < -1e-4:
                                continue
                            zz = w0 * a[2] + w1 * bpt[2] + w2 * cpt[2]
                            if zz <= zrow[x]:
                                continue
                            tu = int(min(tex_w - 1, max(0, math.floor(u0 + (w0 * ua + w1 * ub + w2 * uc) * uw))))
                            tv = int(min(tex_h - 1, max(0, math.floor(v0 + (w0 * va + w1 * vb + w2 * vc) * vh))))
                            r, g, bl, al = rows[tv][tu]
                            if al < 128:
                                continue
                            zrow[x] = zz
                            pix[x, y] = (
                                min(255, int(r * lit)),
                                min(255, int(g * lit)),
                                min(255, int(bl * lit)),
                            )
    return img


def render_contact_sheet(out_path):
    m_mantle = hb_mod.build_model(plain=False, head_only=False)
    m_plain  = hb_mod.build_model(plain=True,  head_only=False)

    pw, ph = 340, 260
    tgt = (0.0, 5.8, 0.2)
    panels = [
        ("1. Hero 3/4 (Snarl Stance)",  render_view(m_mantle, pw, ph, -134, 12, "hero_snarl", zoom=10.5, target=tgt, bg=(46, 56, 66))),
        ("2. True Side Profile (Rest)", render_view(m_mantle, pw, ph,  -90,  0, "rest",       zoom=9.8,  target=tgt, bg=(36, 39, 43))),
        ("3. Dead-On Front (Rest)",     render_view(m_mantle, pw, ph,  180,  3, "rest",       zoom=14.0, target=(0.0, 5.8, -4.0), bg=(36, 39, 43))),
        ("4. Dead-On Back (Rest)",      render_view(m_mantle, pw, ph,    0,  4, "rest",       zoom=14.0, target=(0.0, 5.8,  4.0), bg=(36, 39, 43))),

        ("5. Plain Clay Sculpt 3/4",    render_view(m_plain,  pw, ph, -134, 14, "rest",       zoom=10.4, target=tgt, bg=(34, 37, 42))),
        ("6. Top-Down Mantle Cape",     render_view(m_mantle, pw, ph,  180, 82, "rest",       zoom=9.6,  target=(0.0, 6.0,  0.4), bg=(36, 39, 43))),
        ("7. Claw Detail Close-Up",     render_view(m_mantle, pw, ph, -142, 18, "rest",       zoom=34.0, target=(-3.3, 1.0, -5.6), bg=(36, 39, 43))),
        ("8. Rear 3/4 & Tail Flow",     render_view(m_mantle, pw, ph,  -46, 14, "rest",       zoom=10.4, target=tgt, bg=(42, 50, 58))),
    ]

    cols, rows_n = 4, 2
    sheet = Image.new("RGB", (cols * pw, rows_n * ph), (20, 22, 26))
    draw = ImageDraw.Draw(sheet)
    for idx, (label, im) in enumerate(panels):
        cx = (idx % cols) * pw
        cy = (idx // cols) * ph
        sheet.paste(im, (cx, cy))
        draw.rectangle([cx, cy, cx + pw - 1, cy + ph - 1], outline=(58, 64, 76))
        draw.rectangle([cx + 6, cy + 6, cx + 225, cy + 24], fill=(16, 18, 22))
        draw.text((cx + 12, cy + 9), label, fill=(240, 232, 200))

    Path(out_path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)
    print(f"Saved Honey Badger Stage 2 full-body sheet: {out_path} ({sheet.size[0]}x{sheet.size[1]})")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", required=True)
    args = ap.parse_args()
    render_contact_sheet(args.sheet)
