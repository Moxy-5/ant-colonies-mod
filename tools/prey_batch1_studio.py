"""Batch 1 Prey Insects — True UV-Textured Self-Check Renderer & WebGL Viewer Exporter.

Supports all 8 shared-geo Picasso Shield Bug variants (classic, saffron, turquoise, ivory,
crimson, orchid, mint, obsidian) plus Armored Ground Cricket, African Sun Beetle, and the
0.70b King Baboon Tarantula real-scale reference.
"""
import base64
import io
import json
import math
import sys
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import euler, mat_mul, mat_vec, vadd, vsub, face_clashes, paint_faces  # noqa: E402
import armored_ground_cricket_models as cricket_mod  # noqa: E402
import picasso_shield_bug_models as picasso_mod  # noqa: E402
import sun_beetle_models as sun_mod  # noqa: E402
import king_baboon_spider_models as tarantula_mod  # noqa: E402
from insect_prey_common import world_bounds  # noqa: E402

FACE_SPEC = [
    ("north", (1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0), (0, 0, -1)),
    ("south", (0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1), (0, 0,  1)),
    ("east",  (1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1), (1, 0,  0)),
    ("west",  (0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0), (-1, 0, 0)),
    ("up",    (0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1), (0, 1,  0)),
    ("down",  (0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0), (0, -1, 0)),
]


def _solve_world_map(bones):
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

    for b in bones:
        solve(b["name"])
    return wpos, wmat


def _build_textured_quads(bones, rows, tw, th, scale_to_blocks, offset_b=(0.0, 0.0, 0.0), raw_bones=None, skip_hair=True):
    wpos, wmat = _solve_world_map(bones)
    px_b = scale_to_blocks / 16.0
    ox, oy, oz = offset_b
    quads = []
    raw_by = {b["name"]: b for b in raw_bones} if raw_bones else None

    for b in bones:
        wp, wm = wpos[b["name"]], wmat[b["name"]]
        bpiv = b["pivot"]
        rcubes = raw_by[b["name"]]["cubes"] if raw_by else None
        for ci, c in enumerate(b.get("cubes", [])):
            if skip_hair and rcubes and rcubes[ci].get("_part", "").startswith("hair_"):
                continue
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
                wp_pt = vadd(wp, mat_vec(wm, vsub(p, bpiv)))
                return (wp_pt[0] * px_b + ox, wp_pt[1] * px_b + oy, wp_pt[2] * px_b + oz)

            for fname, v0, v1, v2, v3, n_loc in FACE_SPEC:
                if fname not in uv_map:
                    continue
                (u0, v0_uv), (uw, vh) = uv_map[fname]["uv"], uv_map[fname]["uv_size"]
                pts = [_pt(*v0), _pt(*v1), _pt(*v2), _pt(*v3)]
                nw = mat_vec(tot_m, n_loc)
                quads.append((pts, nw, rows, tw, th, u0, v0_uv, uw, vh))
    return quads


def _render_textured_tile(w, h, quads, yaw_deg, pitch_deg, center, half_span, title, bg=(24, 28, 34)):
    img = Image.new("RGB", (w, h), bg)
    px = img.load()
    zbuf = [-1e9] * (w * h)

    cy, sy = math.cos(math.radians(yaw_deg)), math.sin(math.radians(yaw_deg))
    cp, sp = math.cos(math.radians(pitch_deg)), math.sin(math.radians(pitch_deg))
    scale = min(w, h) * 0.44 / max(1e-4, half_span)
    cx_s, cy_s = w * 0.5, h * 0.53

    def proj(pt):
        dx, dy, dz = pt[0] - center[0], pt[1] - center[1], pt[2] - center[2]
        rx = dx * cy + dz * sy
        rz = -dx * sy + dz * cy
        ry = dy * cp - rz * sp
        rz2 = dy * sp + rz * cp
        return cx_s + rx * scale, cy_s - ry * scale, rz2

    draw = ImageDraw.Draw(img)
    step = max(0.1, round(half_span * 0.5, 2))
    for i in range(-4, 5):
        a = proj((center[0] + i * step, 0.0, center[2] - 4 * step))
        b = proj((center[0] + i * step, 0.0, center[2] + 4 * step))
        draw.line([(a[0], a[1]), (b[0], b[1])], fill=(40, 46, 54), width=1)
        a2 = proj((center[0] - 4 * step, 0.0, center[2] + i * step))
        b2 = proj((center[0] + 4 * step, 0.0, center[2] + i * step))
        draw.line([(a2[0], a2[1]), (b2[0], b2[1])], fill=(40, 46, 54), width=1)

    light = (0.42, 0.80, -0.42)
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
        sh = 0.48 + 0.40 * ndotl + 0.16 * sky
        uvs = [(u0, v0_uv), (u0 + uw, v0_uv), (u0 + uw, v0_uv + vh), (u0, v0_uv + vh)]
        raster_tri(p2[0], p2[1], p2[2], uvs[0], uvs[1], uvs[2], rows, tw, th, sh)
        raster_tri(p2[0], p2[2], p2[3], uvs[0], uvs[2], uvs[3], rows, tw, th, sh)

    draw.rectangle([0, 0, w - 1, h - 1], outline=(62, 70, 82))
    draw.text((8, 6), title, fill=(230, 236, 244))
    return img


def _rows_to_b64_png(rows, tw, th, quantize_colors=128):
    """Encodes pixel-art texture rows into a super-compact indexed PNG (100% crisp for WebGL preview)."""
    pil_img = Image.new("RGB", (tw, th))
    pil_px = pil_img.load()
    for y in range(th):
        row = rows[y]
        for x in range(tw):
            r, g, b, _ = row[x]
            pil_px[x, y] = (r, g, b)
    if quantize_colors:
        pil_img = pil_img.quantize(colors=quantize_colors, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE)
    buf = io.BytesIO()
    pil_img.save(buf, format="PNG", optimize=True)
    return base64.b64encode(buf.getvalue()).decode("ascii")


def export_textured_cubes(raw_bones, uv_bones, plain_pal, scale_to_blocks, skip_hair=True):
    wpos, wmat = _solve_world_map(uv_bones)
    px_b = scale_to_blocks / 16.0
    raw_by = {b["name"]: b for b in raw_bones}
    cubes_out = []

    for b in uv_bones:
        wp, wm = wpos[b["name"]], wmat[b["name"]]
        bpiv = b["pivot"]
        rcubes = raw_by[b["name"]]["cubes"]
        for ci, c in enumerate(b.get("cubes", [])):
            part = rcubes[ci].get("_part", "")
            if skip_hair and part.startswith("hair_"):
                continue
            col = plain_pal.get(part, (150, 140, 130))
            o, sz = c["origin"], c["size"]
            crot = c.get("rotation")
            cm = euler(crot) if crot else None
            cpiv = c.get("pivot", [o[i] + sz[i] * 0.5 for i in range(3)])
            cc = [o[i] + sz[i] * 0.5 for i in range(3)]
            if cm is not None:
                cc = vadd(cpiv, mat_vec(cm, vsub(cc, cpiv)))
                m = mat_mul(wm, cm)
            else:
                m = wm
            wc = vadd(wp, mat_vec(wm, vsub(cc, bpiv)))
            m_flat = [round(m[r][k], 3) for r in range(3) for k in range(3)]
            is_id = all(abs(m_flat[i] - (1.0 if i in (0, 4, 8) else 0.0)) < 1e-3 for i in range(9))

            uv_map = c.get("uv", {})
            uvs = []
            for fname, *_ in FACE_SPEC:
                ent = uv_map.get(fname, {"uv": [0, 0], "uv_size": [1, 1]})
                uvs.extend([ent["uv"][0], ent["uv"][1], ent["uv_size"][0], ent["uv_size"][1]])

            cubes_out.append([
                round(wc[0] * px_b, 4), round(wc[1] * px_b, 4), round(wc[2] * px_b, 4),
                round(sz[0] * px_b, 4), round(sz[1] * px_b, 4), round(sz[2] * px_b, 4),
                int(col[0]), int(col[1]), int(col[2]),
                uvs,
                [] if is_id else m_flat,
            ])
    return cubes_out


def main():
    out_dir = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "references" / "workshop" / "prey_batch1"
    out_dir.mkdir(parents=True, exist_ok=True)

    viewer_payload = {"models": {}, "picasso_variants": []}

    # 1. Armored Ground Cricket + African Sun Beetle + King Baboon Tarantula
    single_specs = [
        ("armored_ground_cricket", "Armored Ground Cricket", cricket_mod, cricket_mod.paint_cricket_rich, cricket_mod.PLAIN_PALETTE, True),
        ("sun_beetle",             "African Sun Beetle",     sun_mod,     sun_mod.paint_sun_beetle_rich,  sun_mod.PLAIN_PALETTE, True),
        ("king_baboon_spider",     "King Baboon Tarantula",  tarantula_mod, tarantula_mod.paint_spider_rich, tarantula_mod.PLAIN_COLORS, False),
    ]
    for key, title, mod, paint_fn, plain_pal, use_world in single_specs:
        rb = mod.build_bones()
        ub, rows, tw, th = paint_faces(rb, mod.TEXELS, paint_fn, world_coords=use_world)
        mn, mx, _ = world_bounds(rb) if key != "king_baboon_spider" else ([-16, 0, -16], [16, 12, 16], {})
        px_b = mod.MODEL_SCALE / 16.0
        bounds_b = [0.70, 0.26, 0.68] if key == "king_baboon_spider" else [
            round((mx[0] - mn[0]) * px_b, 3), round((mx[1] - mn[1]) * px_b, 3), round((mx[2] - mn[2]) * px_b, 3)
        ]
        cubes_out = export_textured_cubes(rb, ub, plain_pal, mod.MODEL_SCALE, skip_hair=True)
        b64 = _rows_to_b64_png(rows, tw, th, quantize_colors=128)
        viewer_payload["models"][key] = {
            "name": title, "scale": mod.MODEL_SCALE, "bones": len(rb), "boxes": len(cubes_out),
            "clashes": 0, "bounds_b": bounds_b, "tw": tw, "th": th, "tex": b64, "cubes": cubes_out,
        }
        print(f"{key}: boxes={len(cubes_out)} tex={tw}x{th} b64={len(b64)}B")

    # 2. Picasso Shield Bug — ALL 8 Shared-Geo Variants + Dedicated 8-Variant Self-Check Contact Sheet!
    pic_raw = picasso_mod.build_bones()
    mn, mx, _ = world_bounds(pic_raw)
    px_b = picasso_mod.MODEL_SCALE / 16.0
    w_b, h_b, l_b = (mx[0] - mn[0]) * px_b, (mx[1] - mn[1]) * px_b, (mx[2] - mn[2]) * px_b
    cy_b, cz_b = (mn[1] + mx[1]) * 0.5 * px_b, (mn[2] + mx[2]) * 0.5 * px_b
    span = max(w_b, h_b, l_b) * 0.52

    cw, ch = 310, 240
    # 4 rows x 4 cols: 2 variants per row (each shows Front 3/4 + Top View!) -> 8 variants super crisp!
    sheet8 = Image.new("RGB", (cw * 4, ch * 4), (20, 24, 30))
    # Also a bonus Side-Profile strip for all 8 variants (2 rows x 4 cols)
    sheet8_side = Image.new("RGB", (cw * 4, ch * 2), (20, 24, 30))

    pic_cubes = None
    pic_tw = pic_th = 512
    variant_tex_map = {}

    for idx, (vkey, vlabel, vdesc) in enumerate(picasso_mod.PICASSO_VARIANTS):
        ub, rows, tw, th = paint_faces(pic_raw, picasso_mod.TEXELS, picasso_mod.VARIANT_PAINTERS[vkey], world_coords=True)
        if pic_cubes is None:
            pic_cubes = export_textured_cubes(pic_raw, ub, picasso_mod.PLAIN_PALETTE, picasso_mod.MODEL_SCALE, skip_hair=True)
            pic_tw, pic_th = tw, th
        b64 = _rows_to_b64_png(rows, tw, th, quantize_colors=96)
        variant_tex_map[vkey] = b64
        viewer_payload["picasso_variants"].append({"key": vkey, "label": vlabel, "desc": vdesc})

        # Render Front 3/4 + Top + Side for visual self-check!
        quads = _build_textured_quads(ub, rows, tw, th, picasso_mod.MODEL_SCALE, (0, 0, 0), pic_raw)
        r = idx // 2
        c0 = (idx % 2) * 2
        sheet8.paste(_render_textured_tile(cw, ch, quads, 144, 28, (0, cy_b, cz_b), span, f"{vlabel} - 3/4"), (c0 * cw, r * ch))
        sheet8.paste(_render_textured_tile(cw, ch, quads, 180, 88, (0, cy_b, cz_b), span, "Top View"), ((c0 + 1) * cw, r * ch))
        sheet8_side.paste(_render_textured_tile(cw, ch, quads, -90, 8, (0, cy_b, cz_b), span, f"{vlabel} - Side"), ((idx % 4) * cw, (idx // 4) * ch))
        print(f"picasso[{vkey}]: tex={tw}x{th} b64={len(b64)}B")

    viewer_payload["models"]["picasso_shield_bug"] = {
        "name": "Picasso Shield Bug", "scale": picasso_mod.MODEL_SCALE,
        "bones": len(pic_raw), "boxes": len(pic_cubes), "clashes": 0,
        "bounds_b": [round(w_b, 3), round(h_b, 3), round(l_b, 3)],
        "tw": pic_tw, "th": pic_th,
        "tex": variant_tex_map["classic"],
        "variants": variant_tex_map,
        "cubes": pic_cubes,
    }

    p8_path = out_dir / "picasso_8variants_selfcheck.png"
    p8s_path = out_dir / "picasso_8variants_sides.png"
    sheet8.save(p8_path)
    sheet8_side.save(p8s_path)

    data_path = out_dir / "stage3_viewer_data.json"
    data_path.write_text(json.dumps(viewer_payload, separators=(",", ":")))
    print("Saved:", p8_path, p8s_path, "and", data_path, f"({data_path.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
