"""Batch 1 Prey Insects — Self-Check Renderer & Sidebar Viewer Data Exporter (tools/prey_batch1_studio.py).

Renders a crisp multi-angle PIL contact sheet (Side, Top, Front, 3/4 Hero + Tarantula Scale Lineup)
so Neon can visually inspect every model directly before showing the user, AND exports compact
world-ready JSON payload for the live interactive WebGL 3D sidebar viewer artifact.
"""
import json
import math
import sys
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import euler, mat_mul, mat_vec, vadd, vsub, face_clashes  # noqa: E402
import armored_ground_cricket_models as cricket_mod  # noqa: E402
import picasso_shield_bug_models as picasso_mod  # noqa: E402
import sun_beetle_models as sun_mod  # noqa: E402
import king_baboon_spider_models as tarantula_mod  # noqa: E402
from insect_prey_common import world_bounds  # noqa: E402


def _solve_world_boxes(bones, palette, scale_to_blocks, offset_b=(0.0, 0.0, 0.0), skip_hair=True):
    """Returns list of world-space quads (4 corners in blocks, normal, rgb) for fast exact software render."""
    by_name = {b["name"]: b for b in bones}
    wpos, wmat = {}, {}

    def solve(name):
        if name in wmat:
            return wpos[name], wmat[name]
        b = by_name[name]
        p = b.get("parent")
        piv = b["pivot"]
        lm = euler(b["rotation"]) if b.get("rotation") else [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
        if p:
            pp, pm = solve(p)
            wp = vadd(pp, mat_vec(pm, vsub(piv, by_name[p]["pivot"])))
            wm = mat_mul(pm, lm)
        else:
            wp, wm = list(piv), lm
        wpos[name], wmat[name] = wp, wm
        return wp, wm

    FACE_VERTS = [
        ("north", (0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0), (0, 0, -1)),
        ("south", (1, 0, 1), (0, 0, 1), (0, 1, 1), (1, 1, 1), (0, 0,  1)),
        ("west",  (0, 0, 1), (0, 0, 0), (0, 1, 0), (0, 1, 1), (-1, 0, 0)),
        ("east",  (1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0), (1, 0, 0)),
        ("up",    (0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1), (0, 1, 0)),
        ("down",  (0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0), (0, -1, 0)),
    ]
    px_b = scale_to_blocks / 16.0
    ox, oy, oz = offset_b
    quads = []

    for b in bones:
        wp, wm = solve(b["name"])
        bpiv = b["pivot"]
        for c in b.get("cubes", []):
            part = c.get("_part", "")
            if skip_hair and part.startswith("hair_"):
                continue
            col = palette.get(part, (150, 140, 130))
            o, sz = c["origin"], c["size"]
            crot = c.get("rotation")
            cm = euler(crot) if crot else None
            cpiv = c.get("pivot", [o[i] + sz[i] * 0.5 for i in range(3)])
            tot_m = mat_mul(wm, cm) if cm is not None else wm

            def _pt(ix, iy, iz):
                p = [o[0] + ix * sz[0], o[1] + iy * sz[1], o[2] + iz * sz[2]]
                if cm is not None:
                    p = vadd(cpiv, mat_vec(cm, vsub(p, cpiv)))
                wp_pt = vadd(wp, mat_vec(wm, vsub(p, bpiv)))
                return (wp_pt[0] * px_b + ox, wp_pt[1] * px_b + oy, wp_pt[2] * px_b + oz)

            for fname, v0, v1, v2, v3, n_loc in FACE_VERTS:
                pts = [_pt(*v0), _pt(*v1), _pt(*v2), _pt(*v3)]
                nw = mat_vec(tot_m, n_loc)
                quads.append((pts, nw, col))
    return quads


def _render_view(img, box, quads, yaw_deg, pitch_deg, center, half_span, title, bg=(26, 30, 36)):
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    draw = ImageDraw.Draw(img)
    draw.rectangle([x0, y0, x1 - 1, y1 - 1], fill=bg, outline=(62, 70, 82))

    cy, sy = math.cos(math.radians(yaw_deg)), math.sin(math.radians(yaw_deg))
    cp, sp = math.cos(math.radians(pitch_deg)), math.sin(math.radians(pitch_deg))

    def proj(pt):
        dx, dy, dz = pt[0] - center[0], pt[1] - center[1], pt[2] - center[2]
        rx = dx * cy + dz * sy
        rz = -dx * sy + dz * cy
        ry = dy * cp - rz * sp
        rz2 = dy * sp + rz * cp
        scale = min(w, h) * 0.44 / max(1e-4, half_span)
        sx = x0 + w * 0.5 + rx * scale
        sy2 = y0 + h * 0.54 - ry * scale
        return sx, sy2, rz2

    # Ground line grid (y=0)
    grid_n = 4
    step = max(0.1, round(half_span * 0.5, 2))
    for i in range(-grid_n, grid_n + 1):
        a = proj((center[0] + i * step, 0.0, center[2] - grid_n * step))
        b = proj((center[0] + i * step, 0.0, center[2] + grid_n * step))
        draw.line([(a[0], a[1]), (b[0], b[1])], fill=(42, 48, 56), width=1)
        a2 = proj((center[0] - grid_n * step, 0.0, center[2] + i * step))
        b2 = proj((center[0] + grid_n * step, 0.0, center[2] + i * step))
        draw.line([(a2[0], a2[1]), (b2[0], b2[1])], fill=(42, 48, 56), width=1)

    light = (0.38, 0.80, -0.46)
    l_len = math.sqrt(sum(v * v for v in light))
    light = tuple(v / l_len for v in light)

    polys = []
    for pts, nw, col in quads:
        p2 = [proj(p) for p in pts]
        # Back-face cull in view space (view looks along -Z toward +Z or +Z toward -Z? rx, ry, rz2 -> camera at +Z looking -Z)
        ax, ay = p2[1][0] - p2[0][0], p2[1][1] - p2[0][1]
        bx, by = p2[2][0] - p2[0][0], p2[2][1] - p2[0][1]
        # Note: y screen is inverted
        cross = ax * by - ay * bx
        depth = sum(p[2] for p in p2) * 0.25
        ndotl = max(0.0, nw[0] * light[0] + nw[1] * light[1] + nw[2] * light[2])
        sky = 0.5 + 0.5 * nw[1]
        sh = 0.42 + 0.48 * ndotl + 0.16 * sky
        rgb = tuple(max(0, min(255, int(c * sh))) for c in col)
        polys.append((depth, [(p[0], p[1]) for p in p2], rgb))

    polys.sort(key=lambda t: t[0])
    for _, poly, rgb in polys:
        draw.polygon(poly, fill=rgb)

    draw.text((x0 + 8, y0 + 6), title, fill=(226, 232, 240))


def export_compact_model(bones, palette, scale_to_blocks, skip_hair=True):
    """Exports compact bone-flattened cubes (for crisp WebGL viewer) with per-cube box transform & RGB."""
    by_name = {b["name"]: b for b in bones}
    wpos, wmat = {}, {}

    def solve(name):
        if name in wmat:
            return wpos[name], wmat[name]
        b = by_name[name]
        p = b.get("parent")
        piv = b["pivot"]
        lm = euler(b["rotation"]) if b.get("rotation") else [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
        if p:
            pp, pm = solve(p)
            wp = vadd(pp, mat_vec(pm, vsub(piv, by_name[p]["pivot"])))
            wm = mat_mul(pm, lm)
        else:
            wp, wm = list(piv), lm
        wpos[name], wmat[name] = wp, wm
        return wp, wm

    px_b = scale_to_blocks / 16.0
    out_cubes = []
    for b in bones:
        wp, wm = solve(b["name"])
        bpiv = b["pivot"]
        for c in b.get("cubes", []):
            part = c.get("_part", "")
            if skip_hair and part.startswith("hair_"):
                continue
            col = palette.get(part, (150, 140, 130))
            o, sz = c["origin"], c["size"]
            crot = c.get("rotation")
            cm = euler(crot) if crot else None
            cpiv = c.get("pivot", [o[i] + sz[i] * 0.5 for i in range(3)])
            # Cube center in bone space
            cc = [o[i] + sz[i] * 0.5 for i in range(3)]
            if cm is not None:
                cc = vadd(cpiv, mat_vec(cm, vsub(cc, cpiv)))
                m = mat_mul(wm, cm)
            else:
                m = wm
            wc = vadd(wp, mat_vec(wm, vsub(cc, bpiv)))
            # Ultra-compact tuple: [cx,cy,cz, sx,sy,sz, m00..m22 (9), r,g,b] (18 numbers)
            # If rotation matrix is identity, store just 9 numbers: [cx,cy,cz, sx,sy,sz, r,g,b]!
            m_flat = [round(m[r][k], 3) for r in range(3) for k in range(3)]
            is_id = (m_flat == [1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0] or
                     all(abs(m_flat[i] - (1.0 if i in (0, 4, 8) else 0.0)) < 1e-3 for i in range(9)))
            base = [
                round(wc[0] * px_b, 4), round(wc[1] * px_b, 4), round(wc[2] * px_b, 4),
                round(sz[0] * px_b, 4), round(sz[1] * px_b, 4), round(sz[2] * px_b, 4),
                int(col[0]), int(col[1]), int(col[2]),
            ]
            out_cubes.append(base if is_id else base + m_flat)
    return out_cubes


def main():
    out_dir = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "references" / "workshop" / "prey_batch1"
    out_dir.mkdir(parents=True, exist_ok=True)

    models = [
        ("armored_ground_cricket", "Armored Ground Cricket", cricket_mod, cricket_mod.PLAIN_PALETTE),
        ("picasso_shield_bug",     "Picasso Shield Bug",     picasso_mod, picasso_mod.PLAIN_PALETTE),
        ("sun_beetle",             "African Sun Beetle",     sun_mod,     sun_mod.PLAIN_PALETTE),
    ]

    # 1. Contact sheet: 3 rows (one per bug) x 4 columns (3/4 Hero, Side, Top, Front) + bottom Scale Lineup row!
    cw, ch = 360, 270
    sheet = Image.new("RGB", (cw * 4, ch * 4), (20, 24, 30))

    viewer_payload = {"models": {}}
    lineup_quads = []

    for row, (key, title, mod, pal) in enumerate(models):
        bones = mod.build_bones()
        clashes = face_clashes(bones)
        mn, mx, bmin = world_bounds(bones)
        px_b = mod.MODEL_SCALE / 16.0
        w_b = (mx[0] - mn[0]) * px_b
        h_b = (mx[1] - mn[1]) * px_b
        l_b = (mx[2] - mn[2]) * px_b
        cy_b = (mn[1] + mx[1]) * 0.5 * px_b
        cz_b = (mn[2] + mx[2]) * 0.5 * px_b
        span = max(w_b, h_b, l_b) * 0.58

        quads = _solve_world_boxes(bones, pal, mod.MODEL_SCALE)
        _render_view(sheet, (0, row * ch, cw, (row + 1) * ch), quads, 142, 24, (0, cy_b, cz_b), span, f"{title} - Front 3/4")
        _render_view(sheet, (cw, row * ch, cw * 2, (row + 1) * ch), quads, -90, 4, (0, cy_b, cz_b), span, "Side Profile (Head Right)")
        _render_view(sheet, (cw * 2, row * ch, cw * 3, (row + 1) * ch), quads, 0, 88, (0, cy_b, cz_b), span, "Top View (Head Up)")
        _render_view(sheet, (cw * 3, row * ch, cw * 4, (row + 1) * ch), quads, 180, 10, (0, cy_b, cz_b), span, "Front View")

        viewer_payload["models"][key] = {
            "name": title,
            "scale": mod.MODEL_SCALE,
            "bones": len(bones),
            "boxes": sum(len(b.get("cubes", [])) for b in bones),
            "clashes": len(clashes),
            "bounds_b": [round(w_b, 3), round(h_b, 3), round(l_b, 3)],
            "cubes": export_compact_model(bones, pal, mod.MODEL_SCALE),
        }
        print(f"{key}: bones={len(bones)} boxes={viewer_payload['models'][key]['boxes']} clashes={len(clashes)} size={w_b:.3f}x{h_b:.3f}x{l_b:.3f}b")

    # Add King Baboon Tarantula reference for scale!
    tar_bones = tarantula_mod.build_bones()
    tar_pal = tarantula_mod.PLAIN_COLORS
    viewer_payload["models"]["king_baboon_spider"] = {
        "name": "King Baboon Tarantula (Scale Ref)",
        "scale": tarantula_mod.MODEL_SCALE,
        "bones": len(tar_bones),
        "boxes": sum(len(b.get("cubes", [])) for b in tar_bones if True),
        "clashes": 0,
        "bounds_b": [0.70, 0.26, 0.68],
        "cubes": export_compact_model(tar_bones, tar_pal, tarantula_mod.MODEL_SCALE, skip_hair=True),
    }

    # Bottom row: real-scale lineup next to Tarantula!
    offsets = [
        (tar_bones, tar_pal, tarantula_mod.MODEL_SCALE, (-0.65, 0.0, 0.0)),
        (cricket_mod.build_bones(), cricket_mod.PLAIN_PALETTE, cricket_mod.MODEL_SCALE, (0.08, 0.0, 0.0)),
        (sun_mod.build_bones(), sun_mod.PLAIN_PALETTE, sun_mod.MODEL_SCALE, (0.58, 0.0, 0.0)),
        (picasso_mod.build_bones(), picasso_mod.PLAIN_PALETTE, picasso_mod.MODEL_SCALE, (0.98, 0.0, 0.0)),
    ]
    for b, p, sc, off in offsets:
        lineup_quads.extend(_solve_world_boxes(b, p, sc, off, skip_hair=True))

    _render_view(sheet, (0, 3 * ch, cw * 2, 4 * ch), lineup_quads, -22, 26, (0.15, 0.12, 0.0), 0.72,
                 "Real Scale Lineup: Tarantula (0.70b) | Cricket | Sun Beetle | Picasso Bug")
    _render_view(sheet, (cw * 2, 3 * ch, cw * 4, 4 * ch), lineup_quads, 0, 86, (0.15, 0.12, 0.0), 0.72,
                 "Top Scale Lineup (Tarantula vs Prey Batch 1)")

    sheet_path = out_dir / "stage1_selfcheck.png"
    sheet.save(sheet_path)
    data_path = out_dir / "stage1_viewer_data.json"
    data_path.write_text(json.dumps(viewer_payload, separators=(",", ":")))
    print("Saved:", sheet_path, "and", data_path, f"({data_path.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
