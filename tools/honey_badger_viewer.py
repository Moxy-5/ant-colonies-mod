"""African Honey Badger — Z-Buffered Self-Check Renderer & Head Shape Studio Exporter.

Renders an 8-panel multi-angle + pose contact sheet (Hero 3/4, Head Detail Side, Front,
Top Crown, Hero Half-Snarl, Wide Defensive Roar, Plain Clay Sculpt, Under-Jaw Seal Check)
so every contour, brow scowl, nostril, tiny C-ridge ear, and closed-mouth tooth seal is
visually verified before presenting the interactive 3D Sidebar HTML viewer!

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

# Jaw & expression poses matching the inspiration sheet!
# Reminder: GeckoLib +rx pitches -Z front DOWNWARD -> opening the lower jaw uses +rx!
POSES = {
    "closed": {},
    "half_snarl": {
        "jaw":    {"rotation": [18.0, 0.0, 0.0]},
        "tongue": {"rotation": [-4.0, 0.0, 0.0]},
        "brow_l": {"rotation": [ 2.0, 0.0, -5.0]},
        "brow_r": {"rotation": [ 2.0, 0.0,  5.0]},
        "head":   {"rotation": [ 4.0, 0.0,  0.0]},
    },
    "wide_roar": {
        "jaw":    {"rotation": [40.0, 0.0, 0.0]},
        "tongue": {"rotation": [-10.0, 0.0, 0.0]},
        "brow_l": {"rotation": [ 3.0, 0.0, -9.0]},
        "brow_r": {"rotation": [ 3.0, 0.0,  9.0]},
        "head":   {"rotation": [-6.0, 0.0,  0.0]},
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
        # x' = R_loc (x - piv) + piv + pos = R_loc x + (piv + pos - R_loc piv)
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


def render_view(model, width, height, yaw_deg, pitch_deg, pose_name="closed",
                zoom=24.0, target=(0.0, 7.6, -10.5), bg=(34, 38, 44)):
    bones = model["bones"]
    rows = model["rows"]
    tex_w = model["tex_w"]
    tex_h = model["tex_h"]
    pose = POSES.get(pose_name, {})
    world = _bone_world_transforms(bones, pose)

    # Camera basis: yaw around Y (0 looks from +Z toward -Z; -132 looks at front-right 3/4)
    yr = math.radians(yaw_deg)
    pr = math.radians(pitch_deg)
    cam_dir = (
        math.sin(yr) * math.cos(pr),
        math.sin(pr),
        math.cos(yr) * math.cos(pr),
    )
    # Right vector = cross((0,1,0), cam_dir)
    rx, ry, rz = cam_dir[2], 0.0, -cam_dir[0]
    rl = math.hypot(rx, rz)
    if rl < 1e-6:
        right = (1.0, 0.0, 0.0)
    else:
        right = (rx / rl, 0.0, rz / rl)
    # Up = cross(cam_dir, right)
    up = (
        cam_dir[1] * right[2] - cam_dir[2] * right[1],
        cam_dir[2] * right[0] - cam_dir[0] * right[2],
        cam_dir[0] * right[1] - cam_dir[1] * right[0],
    )

    # Key light from front-upper-left
    l_raw = (0.45, 0.78, -0.52)
    ll = math.sqrt(sum(v * v for v in l_raw))
    light = tuple(v / ll for v in l_raw)
    l2_raw = (-0.55, 0.25, 0.40)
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
        # Mild perspective so it reads like our WebGL viewer & Minecraft
        dist = 52.0
        persp = dist / max(8.0, dist - pz)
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
                # Backface cull against camera look direction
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

                # Rasterize 2 triangles: (p0,p1,p2) and (p0,p2,p3)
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
    m_mantle = hb_mod.build_model(plain=False, include_neck=True)
    m_plain  = hb_mod.build_model(plain=True,  include_neck=True)

    pw, ph = 320, 260
    tgt = (0.0, 7.8, -10.2)
    panels = [
        ("1. Hero 3/4 (Half-Snarl)",   render_view(m_mantle, pw, ph, -142, 10, "half_snarl", zoom=26.5, target=tgt, bg=(42, 52, 60))),
        ("2. Head Detail Side (Calm)", render_view(m_mantle, pw, ph, -106,  5, "closed",     zoom=25.5, target=tgt, bg=(36, 39, 43))),
        ("3. Dead-On Front (Calm)",    render_view(m_mantle, pw, ph,  180,  4, "closed",     zoom=27.5, target=(0.0, 7.8, -10.8), bg=(36, 39, 43))),
        ("4. Wide Defensive Roar",     render_view(m_mantle, pw, ph, -146,  6, "wide_roar",  zoom=26.0, target=(0.0, 7.4, -10.5), bg=(42, 52, 60))),

        ("5. Plain Clay Sculpt 3/4",   render_view(m_plain,  pw, ph, -138, 12, "closed",     zoom=25.5, target=tgt, bg=(34, 37, 42))),
        ("6. True Side Profile",       render_view(m_mantle, pw, ph,  -90,  0, "closed",     zoom=24.0, target=(0.0, 7.8, -9.8), bg=(36, 39, 43))),
        ("7. Top-Down Crown Mantle",   render_view(m_mantle, pw, ph,  180, 82, "closed",     zoom=23.0, target=(0.0, 7.8, -9.8), bg=(36, 39, 43))),
        ("8. Under-Jaw Seal Check",    render_view(m_mantle, pw, ph, -155, -24, "closed",    zoom=26.5, target=(0.0, 6.8, -11.0), bg=(36, 39, 43))),
    ]

    cols, rows_n = 4, 2
    sheet = Image.new("RGB", (cols * pw, rows_n * ph), (20, 22, 26))
    draw = ImageDraw.Draw(sheet)
    for idx, (label, im) in enumerate(panels):
        cx = (idx % cols) * pw
        cy = (idx // cols) * ph
        sheet.paste(im, (cx, cy))
        draw.rectangle([cx, cy, cx + pw - 1, cy + ph - 1], outline=(58, 64, 76))
        draw.rectangle([cx + 6, cy + 6, cx + 215, cy + 24], fill=(16, 18, 22))
        draw.text((cx + 12, cy + 9), label, fill=(240, 232, 200))

    Path(out_path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)
    print(f"Saved Honey Badger Stage 1 head sheet: {out_path} ({sheet.size[0]}x{sheet.size[1]})")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", required=True)
    args = ap.parse_args()
    render_contact_sheet(args.sheet)
