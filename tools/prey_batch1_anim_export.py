"""Exports skeletal bone hierarchies + exact UV textures + all 26 animation clips for the
live Animated 3D WebGL Sidebar Viewer (prey_batch1_anim_viewer.html).
"""
import base64
import io
import json
import sys
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import paint_faces  # noqa: E402
import armored_ground_cricket_models as cricket_mod  # noqa: E402
import picasso_shield_bug_models as picasso_mod  # noqa: E402
import sun_beetle_models as sun_mod  # noqa: E402
import king_baboon_spider_models as tarantula_mod  # noqa: E402

FACE_NAMES = ("north", "south", "east", "west", "up", "down")


def _png_b64(rows, tw, th, colors=96, keep_alpha=False):
    if keep_alpha:
        im = Image.new("RGBA", (tw, th))
        px = im.load()
        for y in range(th):
            row = rows[y]
            for x in range(tw):
                px[x, y] = row[x]
        buf = io.BytesIO()
        im.save(buf, format="PNG", optimize=True)
        return base64.b64encode(buf.getvalue()).decode("ascii")
    im = Image.new("RGB", (tw, th))
    px = im.load()
    for y in range(th):
        row = rows[y]
        for x in range(tw):
            r, g, b, _ = row[x]
            px[x, y] = (r, g, b)
    im = im.quantize(colors=colors, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE)
    buf = io.BytesIO()
    im.save(buf, format="PNG", optimize=True)
    return base64.b64encode(buf.getvalue()).decode("ascii")


def _pack_rig_bones(raw_bones, uv_bones, skip_hair=True):
    """Packs hierarchical bones in model-pixel coordinates with exact UV rects for live WebGL skeletal animation."""
    raw_by = {b["name"]: b for b in raw_bones}
    out = []
    for b in uv_bones:
        rb = raw_by[b["name"]]
        rcubes = rb.get("cubes", [])
        cubes = []
        for ci, c in enumerate(b.get("cubes", [])):
            if skip_hair and ci < len(rcubes) and rcubes[ci].get("_part", "").startswith("hair_"):
                continue
            uv_map = c.get("uv", {})
            uvs = []
            for fn in FACE_NAMES:
                ent = uv_map.get(fn, {"uv": [0, 0], "uv_size": [1, 1]})
                uvs.extend([ent["uv"][0], ent["uv"][1], ent["uv_size"][0], ent["uv_size"][1]])
            entry = {
                "o": [round(v, 3) for v in c["origin"]],
                "s": [round(v, 3) for v in c["size"]],
                "u": uvs,
            }
            if c.get("rotation"):
                entry["r"] = [round(v, 3) for v in c["rotation"]]
                entry["p"] = [round(v, 3) for v in c.get("pivot", [0, 0, 0])]
            cubes.append(entry)
        out.append({
            "n": b["name"],
            "p": b.get("parent"),
            "piv": [round(v, 3) for v in b["pivot"]],
            "rot": [round(v, 3) for v in b.get("rotation", [0.0, 0.0, 0.0])],
            "c": cubes,
        })
    return out


def _pack_clips(anim_path, walks):
    raw = json.loads(anim_path.read_text(encoding="utf-8"))["animations"]
    out = {}
    for cname, cdata in raw.items():
        bones_out = {}
        for bname, chans in cdata.get("bones", {}).items():
            bo = {}
            for ch in ("rotation", "position"):
                if ch in chans:
                    ts = sorted(chans[ch].keys(), key=float)
                    bo[ch[0]] = [[round(float(t), 4), [round(v, 2) for v in chans[ch][t]]] for t in ts]
            if bo:
                bones_out[bname] = bo
        entry = {
            "L": cdata["animation_length"],
            "loop": cdata.get("loop", False),
            "b": bones_out,
        }
        if cname in walks:
            entry["speed"] = walks[cname]
        tl = cdata.get("timeline", {})
        if "0" in tl and tl["0"].startswith("step "):
            parts = tl["0"].split()
            entry["step"] = [float(parts[1]), float(parts[2])]
        if "0.05" in tl and tl["0.05"].startswith("path root "):
            nums = [float(x) for x in tl["0.05"].split()[2:]]
            entry["path"] = [[round(nums[i], 4), round(nums[i + 1], 2), round(nums[i + 2], 2)] for i in range(0, len(nums), 3)]
        out[cname] = entry
    return out


def main():
    out_path = Path(sys.argv[1])
    assets = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies"
    payload = {"animals": {}, "picasso_variants": []}

    specs = [
        ("armored_ground_cricket", "1. Armored Ground Cricket", cricket_mod, cricket_mod.paint_cricket_rich, {"walk": 22.0, "walk_fast": 42.0}),
        ("picasso_shield_bug",     "2. Picasso Shield Bug",     picasso_mod, picasso_mod.VARIANT_PAINTERS["classic"], {"walk": 24.0, "walk_fast": 46.0}),
        ("sun_beetle",             "3. African Sun Beetle",     sun_mod,     sun_mod.paint_sun_beetle_rich, {"walk": 22.0, "walk_fast": 40.0}),
    ]
    for key, title, mod, paint_fn, walks in specs:
        rb = mod.build_bones()
        ub, rows, tw, th = paint_faces(rb, mod.TEXELS, paint_fn, world_coords=True)
        entry = {
            "name": title,
            "scale": mod.MODEL_SCALE,
            "tw": tw, "th": th,
            "tex": _png_b64(rows, tw, th, colors=112, keep_alpha=(key == "sun_beetle")),
            "bones": _pack_rig_bones(rb, ub, skip_hair=True),
            "clips": _pack_clips(assets / "animations" / "entity" / f"{key}.animation.json", walks),
        }
        if key == "picasso_shield_bug":
            vmap = {"classic": entry["tex"]}
            for vk, vl, vd in picasso_mod.PICASSO_VARIANTS:
                payload["picasso_variants"].append({"key": vk, "label": vl, "desc": vd})
                if vk != "classic":
                    _, vr, _, _ = paint_faces(rb, mod.TEXELS, picasso_mod.VARIANT_PAINTERS[vk], world_coords=True)
                    vmap[vk] = _png_b64(vr, tw, th, colors=88)
            entry["variants"] = vmap
        payload["animals"][key] = entry

    # Compact static Tarantula reference rig for live scale comparison!
    trb = tarantula_mod.build_bones()
    tub, trows, ttw, tth = paint_faces(trb, tarantula_mod.TEXELS, tarantula_mod.paint_spider_rich)
    payload["tarantula"] = {
        "scale": tarantula_mod.MODEL_SCALE, "tw": ttw, "th": tth,
        "tex": _png_b64(trows, ttw, tth, colors=96),
        "bones": _pack_rig_bones(trb, tub, skip_hair=True),
    }

    out_path.write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
    print(f"Wrote animated viewer data: {out_path} ({out_path.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
