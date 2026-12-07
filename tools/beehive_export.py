"""East African Honeybee — Phase 3 Minecraft Block, Texture, Blockstate & Curtain Slot Exporter.

Consumes tools/beehive_models.py as single source of truth and exports validated Minecraft 1.21
resource files into savanna/src/main/resources/assets/antcolonies/:
  1. textures/block/beehive_<tile>.png       (15 crisp 32x32 pixel-art PNG textures)
  2. models/block/hanging_beehive_<stage>_{upper,lower}.json  (10 strictly additive Type A stages)
  3. models/block/cavity_beehive_{acacia,baobab}_<stage>_{upper,lower}.json (7 Type B stages, cutaway/open)
  4. models/block/cavity_beehive_{acacia,baobab}_closed_{upper,lower}.json  (Type B flush exterior bark + propolis entrance)
  5. models/block/beehive_empty.json         (safe zero-element lower half for single-block stages 0..2)
  6. models/item/{hanging_beehive,cavity_beehive_acacia,cavity_beehive_baobab}.json
  7. blockstates/{hanging_beehive,cavity_beehive_acacia,cavity_beehive_baobab}.json
  8. beehive/curtain_slots.json              (exact per-stage surface slots & angry-swarm launch ranks for Claude)

Run:
    python tools/beehive_export.py
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import png  # noqa: E402
from beehive_models import (  # noqa: E402
    ATLAS_TILES,
    CAVITY_STAGES,
    HANGING_STAGES,
    build_cavity_stage,
    build_hanging_stage,
    build_hive_atlas,
)

ASSETS = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies"
TEX_DIR = ASSETS / "textures" / "block"
MODEL_BLOCK_DIR = ASSETS / "models" / "block"
MODEL_ITEM_DIR = ASSETS / "models" / "item"
BLOCKSTATE_DIR = ASSETS / "blockstates"
CURTAIN_DIR = ASSETS / "beehive"

EXPORT_TILES = [k for k in ATLAS_TILES.keys() if k != "savanna_leaf"]


def _r2(v):
    return round(float(v), 2)


def _export_textures():
    """Slices the 128x128 beehive pixel-art atlas into 15 standalone 32x32 crisp PNG block textures."""
    TEX_DIR.mkdir(parents=True, exist_ok=True)
    rows, _, _ = build_hive_atlas()
    written = []
    for name in EXPORT_TILES:
        tx, ty = ATLAS_TILES[name]
        x0, y0 = tx * 32, ty * 32
        tile_rows = [rows[y0 + j][x0:x0 + 32] for j in range(32)]
        out_path = TEX_DIR / f"beehive_{name}.png"
        out_path.write_bytes(png(tile_rows))
        written.append(out_path)
    return written


def _box_to_mc_elements_split(boxes, y_shift_top_flush=False, normalize_cavity=False):
    """Converts beehive_models boxes [cx, cy, cz, sx, sy, sz, tile] into Minecraft [from, to] elements
    cleanly split at y = 0.0 into:
      - upper_elems: y in [0.0, 1.0]  -> Y_mc in [0.0, 16.0]
      - lower_elems: y in [-1.0, 0.0] -> Y_mc in [0.0, 16.0] (shifted +16.0)
    """
    upper_elems = []
    lower_elems = []

    def clamp_uv(u0, v0, u1, v1):
        u0 = max(0.0, min(16.0, u0))
        v0 = max(0.0, min(16.0, v0))
        u1 = max(0.0, min(16.0, u1))
        v1 = max(0.0, min(16.0, v1))
        if abs(u1 - u0) < 0.25:
            u1 = min(16.0, u0 + 0.5)
        if abs(v1 - v0) < 0.25:
            v1 = min(16.0, v0 + 0.5)
        return [_r2(u0), _r2(v0), _r2(u1), _r2(v1)]

    def make_elem(x0, y0, z0, x1, y1, z1, tile):
        if (x1 - x0) < 0.05 or (y1 - y0) < 0.05 or (z1 - z0) < 0.05:
            return None
        tref = f"#{tile}"
        dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
        # Proportional UVs mapped cleanly inside [0..16] so hex cells never stretch!
        u_xy = clamp_uv(0.0, 0.0, min(16.0, max(2.0, dx)), min(16.0, max(2.0, dy)))
        u_zy = clamp_uv(0.0, 0.0, min(16.0, max(2.0, dz)), min(16.0, max(2.0, dy)))
        u_xz = clamp_uv(0.0, 0.0, min(16.0, max(2.0, dx)), min(16.0, max(2.0, dz)))
        return {
            "from": [_r2(x0), _r2(y0), _r2(z0)],
            "to":   [_r2(x1), _r2(y1), _r2(z1)],
            "faces": {
                "north": {"uv": u_xy, "texture": tref},
                "south": {"uv": u_xy, "texture": tref},
                "east":  {"uv": u_zy, "texture": tref},
                "west":  {"uv": u_zy, "texture": tref},
                "up":    {"uv": u_xz, "texture": tref},
                "down":  {"uv": u_xz, "texture": tref},
            },
        }

    # Cavity normalization maps viewer trunk shell [-0.62..+0.62] flush onto standard Minecraft [0..16] log
    # so cavity hives tile seamlessly into Acacia / Baobab trunks while keeping propolis & landing apron proud!
    cav_s = 0.50 / 0.62 if normalize_cavity else 1.0

    for cx, cy, cz, sx, sy, sz, tile in boxes:
        if normalize_cavity:
            # Keep proud entrance relief (z > 0.55) projecting slightly outside z=16 (up to ~17.5 px)
            cx_s = cx * cav_s
            sx_s = sx * cav_s
            if cz > 0.55:
                cz_s = 0.50 + (cz - 0.58) * 0.90
                sz_s = sz * 0.85
            else:
                cz_s = cz * cav_s
                sz_s = sz * cav_s
            # Clamp trunk shell Y cleanly into [-1.0..+1.0]
            cy_s = cy
            sy_s = sy
            bx0, bx1 = 8.0 + (cx_s - sx_s * 0.5) * 16.0, 8.0 + (cx_s + sx_s * 0.5) * 16.0
            bz0, bz1 = 8.0 + (cz_s - sz_s * 0.5) * 16.0, 8.0 + (cz_s + sz_s * 0.5) * 16.0
            by0, by1 = max(-16.0, (cy_s - sy_s * 0.5) * 16.0), min(16.0, (cy_s + sy_s * 0.5) * 16.0)
        else:
            bx0, bx1 = 8.0 + (cx - sx * 0.5) * 16.0, 8.0 + (cx + sx * 0.5) * 16.0
            bz0, bz1 = 8.0 + (cz - sz * 0.5) * 16.0, 8.0 + (cz + sz * 0.5) * 16.0
            y_off = 0.04 if y_shift_top_flush else 0.0
            by0, by1 = (cy + y_off - sy * 0.5) * 16.0, (cy + y_off + sy * 0.5) * 16.0
            if tile == "propolis_collar" and by1 > 14.5:
                by1 = 16.0  # weld propolis collar dead flush to the underside of the overhead limb!

        # Clamp strictly within Minecraft legal [-16, 32] element limits
        bx0, bx1 = max(-16.0, bx0), min(32.0, bx1)
        bz0, bz1 = max(-16.0, bz0), min(32.0, bz1)

        # Slice cleanly across y = 0.0 between upper [0..16] and lower [-16..0] -> [0..16]
        if by1 > 0.0:
            uy0 = max(0.0, by0)
            uy1 = min(16.0, by1)
            el = make_elem(bx0, uy0, bz0, bx1, uy1, bz1, tile)
            if el:
                upper_elems.append(el)
        if by0 < 0.0:
            ly0 = max(0.0, by0 + 16.0)
            ly1 = min(16.0, by1 + 16.0)
            el = make_elem(bx0, ly0, bz0, bx1, ly1, bz1, tile)
            if el:
                lower_elems.append(el)

    return upper_elems, lower_elems


def _write_block_model(path, elements, particle_tile):
    used_tiles = sorted({f["texture"][1:] for e in elements for f in e["faces"].values()})
    textures = {"particle": f"antcolonies:block/beehive_{particle_tile}"}
    for t in used_tiles:
        textures[t] = f"antcolonies:block/beehive_{t}"
    doc = {
        "parent": "minecraft:block/block",
        "ambientocclusion": True,
        "textures": textures,
        "elements": elements,
    }
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(doc, indent=2) + "\n", encoding="utf-8")


def _export_all():
    MODEL_BLOCK_DIR.mkdir(parents=True, exist_ok=True)
    MODEL_ITEM_DIR.mkdir(parents=True, exist_ok=True)
    BLOCKSTATE_DIR.mkdir(parents=True, exist_ok=True)
    CURTAIN_DIR.mkdir(parents=True, exist_ok=True)

    # 1. Crisp 32x32 block textures
    tex_files = _export_textures()

    # Empty lower-half placeholder model for single-block early hanging stages (stage_0..stage_2)
    empty_model = MODEL_BLOCK_DIR / "beehive_empty.json"
    _write_block_model(empty_model, [], "propolis_collar")

    curtain_data = {
        "format_version": 1,
        "bee_model": {
            "worker_geo": "antcolonies:geo/entity/honey_bee.geo.json",
            "worker_texture": "antcolonies:textures/entity/honey_bee.png",
            "queen_geo": "antcolonies:geo/entity/honey_bee_queen.geo.json",
            "queen_texture": "antcolonies:textures/entity/honey_bee_queen.png",
            "drone_geo": "antcolonies:geo/entity/honey_bee_drone.geo.json",
            "drone_texture": "antcolonies:textures/entity/honey_bee_drone.png",
            "model_scale": 0.142,
            "blocks_per_pixel": 0.008875,
            "calm_hidden_bones": ["stinger", "pollen_l", "pollen_r"],
            "attack_stinger_bone": "stinger",
            "forager_pollen_bones": ["pollen_l", "pollen_r"],
            "curtain_shingle_pitch_rad": 0.16,
            "angry_vortex_min_radius_blocks": 0.68,
            "smoked_keep_ratio": 0.34,
            "angry_peel_ratio": 0.52,
            "angry_peel_cap": 120,
            "anchor_origin_note": "All slot coordinates are relative to the center-bottom of the UPPER hive block: [blockX + 0.5, blockY + 0.0, blockZ + 0.5], with Y in [-1.0..+1.0].",
        },
        "hanging": {},
        "cavity": {},
    }

    # 2. Type A — Exposed Hanging Open Parallel Combs (10 strictly additive stages!)
    hanging_variants = {}
    hanging_models_count = 0
    for sid, label, desc, bee_count in HANGING_STAGES:
        st = build_hanging_stage(sid)
        # Strip the 4 viewer-only overhead context acacia limb boxes (in Minecraft the hive hangs beneath a real tree limb!)
        hive_boxes = [b for b in st["boxes"] if b[6] != "acacia_bark"]
        upper_el, lower_el = _box_to_mc_elements_split(hive_boxes, y_shift_top_flush=True, normalize_cavity=False)

        particle = "abandoned_wax" if sid == "abandoned" else ("propolis_collar" if sid == "stage_0" else "capped_honey")
        up_name = f"hanging_beehive_{sid}_upper"
        _write_block_model(MODEL_BLOCK_DIR / f"{up_name}.json", upper_el, particle)
        hanging_models_count += 1

        if lower_el:
            lo_name = f"hanging_beehive_{sid}_lower"
            _write_block_model(MODEL_BLOCK_DIR / f"{lo_name}.json", lower_el, particle)
            hanging_models_count += 1
        else:
            lo_name = "beehive_empty"

        # 4 horizontal orientations so colonies can hang along E-W or N-S branches naturally!
        for facing, y_rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            u_entry = {"model": f"antcolonies:block/{up_name}"}
            l_entry = {"model": f"antcolonies:block/{lo_name}"}
            if y_rot:
                u_entry["y"] = y_rot
                l_entry["y"] = y_rot
            hanging_variants[f"facing={facing},half=upper,stage={sid}"] = u_entry
            hanging_variants[f"facing={facing},half=lower,stage={sid}"] = l_entry

        curtain_data["hanging"][sid] = {
            "label": label,
            "uses_lower_block": bool(lower_el),
            "bee_count": bee_count,
            "upper_elements": len(upper_el),
            "lower_elements": len(lower_el),
            "slots": st["curtain_slots"],
        }

    (BLOCKSTATE_DIR / "hanging_beehive.json").write_text(
        json.dumps({"variants": hanging_variants}, indent=2) + "\n", encoding="utf-8"
    )

    # 3. Type B — Hollow Tree Cavity Hive (Acacia & Baobab, closed bark exterior + 7 open/cutaway stages!)
    cavity_models_count = 0
    cav_s = 0.50 / 0.62
    for bark in ("acacia", "baobab"):
        cav_variants = {}
        bark_tile = f"{bark}_bark"

        # Closed exterior bark entrance block (shared geometry for intact tree trunks; stage changes only bee bearding/slots!)
        ref_closed = build_cavity_stage("stage_6", bark=bark)
        closed_boxes = [b for b in ref_closed["boxes"] if b[6] in (bark_tile, "hollow_heartwood", "bark_cut_rim")] + ref_closed["exterior_front_boxes"]
        cl_up, cl_lo = _box_to_mc_elements_split(closed_boxes, normalize_cavity=True)
        cl_up_name = f"cavity_beehive_{bark}_closed_upper"
        cl_lo_name = f"cavity_beehive_{bark}_closed_lower"
        _write_block_model(MODEL_BLOCK_DIR / f"{cl_up_name}.json", cl_up, bark_tile)
        _write_block_model(MODEL_BLOCK_DIR / f"{cl_lo_name}.json", cl_lo, bark_tile)
        cavity_models_count += 2

        for sid, label, desc, bee_count in CAVITY_STAGES:
            st = build_cavity_stage(sid, bark=bark)
            op_up, op_lo = _box_to_mc_elements_split(st["boxes"], normalize_cavity=True)
            op_up_name = f"cavity_beehive_{bark}_{sid}_upper"
            op_lo_name = f"cavity_beehive_{bark}_{sid}_lower"
            _write_block_model(MODEL_BLOCK_DIR / f"{op_up_name}.json", op_up, bark_tile)
            _write_block_model(MODEL_BLOCK_DIR / f"{op_lo_name}.json", op_lo, bark_tile)
            cavity_models_count += 2

            # Note: entrance faces +Z ("south") in source coordinates, so facing=south -> y=0, west -> 90, north -> 180, east -> 270
            for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
                for opened, u_m, l_m in (
                    ("false", cl_up_name, cl_lo_name),
                    ("true",  op_up_name, op_lo_name),
                ):
                    ue = {"model": f"antcolonies:block/{u_m}"}
                    le = {"model": f"antcolonies:block/{l_m}"}
                    if y_rot:
                        ue["y"] = y_rot
                        le["y"] = y_rot
                    cav_variants[f"facing={facing},half=upper,opened={opened},stage={sid}"] = ue
                    cav_variants[f"facing={facing},half=lower,opened={opened},stage={sid}"] = le

            # Store normalized cavity slots once (shared geometry across Acacia/Baobab)
            if bark == "acacia":
                ext_norm = []
                for s in st["exterior_slots"]:
                    px, py, pz = s["pos"]
                    ext_norm.append({
                        **s,
                        "pos": [round(px * cav_s, 4), round(py, 4), round(0.50 + (pz - 0.58) * 0.90, 4)],
                    })
                int_norm = []
                for s in st["interior_slots"]:
                    px, py, pz = s["pos"]
                    int_norm.append({
                        **s,
                        "pos": [round(px * cav_s, 4), round(py, 4), round(pz * cav_s, 4)],
                    })
                curtain_data["cavity"][sid] = {
                    "label": label,
                    "bee_count": bee_count,
                    "has_queen": st["has_queen"],
                    "queen_perch": [0.02, 0.02, round(0.345 * cav_s, 4)] if st["has_queen"] else None,
                    "exterior_slots": ext_norm,
                    "interior_slots": int_norm,
                }

        (BLOCKSTATE_DIR / f"cavity_beehive_{bark}.json").write_text(
            json.dumps({"variants": cav_variants}, indent=2) + "\n", encoding="utf-8"
        )

    # 4. Item models (point cleanly to Mature Stage 6 upper / closed models for inventory & creative tabs)
    (MODEL_ITEM_DIR / "hanging_beehive.json").write_text(
        json.dumps({"parent": "antcolonies:block/hanging_beehive_stage_6_upper"}, indent=2) + "\n", encoding="utf-8"
    )
    for bark in ("acacia", "baobab"):
        (MODEL_ITEM_DIR / f"cavity_beehive_{bark}.json").write_text(
            json.dumps({"parent": f"antcolonies:block/cavity_beehive_{bark}_closed_upper"}, indent=2) + "\n", encoding="utf-8"
        )

    # 5. Curtain & swarm slot metadata for Claude's chunk-baked living wall + AngryBeeSwarmEntity
    slots_path = CURTAIN_DIR / "curtain_slots.json"
    slots_path.write_text(json.dumps(curtain_data, indent=2) + "\n", encoding="utf-8")

    print(f"Exported {len(tex_files)} block textures -> {TEX_DIR}")
    print(f"Exported {hanging_models_count} hanging block models + {cavity_models_count} cavity block models + 1 empty placeholder -> {MODEL_BLOCK_DIR}")
    print(f"Exported 3 blockstates + 3 item models")
    print(f"Exported curtain slot data -> {slots_path} ({slots_path.stat().st_size:,} bytes)")


def validate_exports():
    """Automated Minecraft resource validation: checks JSON syntax, [-16..32] element bounds,
    positive element dimensions, valid texture PNG existence, and every blockstate/item model ref!
    """
    errors = []
    checked_models = 0
    checked_elems = 0
    checked_variants = 0

    def check_model_ref(ref, source):
        if not ref.startswith("antcolonies:"):
            errors.append(f"{source}: unexpected namespace in {ref}")
            return
        rel = ref.split(":", 1)[1]
        p = ASSETS / "models" / f"{rel}.json"
        if not p.exists():
            errors.append(f"{source}: missing referenced model {p}")

    # Check all blockstates we exported
    for bs_name in ("hanging_beehive.json", "cavity_beehive_acacia.json", "cavity_beehive_baobab.json"):
        bs_path = BLOCKSTATE_DIR / bs_name
        doc = json.loads(bs_path.read_text(encoding="utf-8"))
        for k, v in doc["variants"].items():
            checked_variants += 1
            check_model_ref(v["model"], f"{bs_name}[{k}]")

    # Check all item models we exported
    for item_name in ("hanging_beehive.json", "cavity_beehive_acacia.json", "cavity_beehive_baobab.json"):
        ip = MODEL_ITEM_DIR / item_name
        doc = json.loads(ip.read_text(encoding="utf-8"))
        check_model_ref(doc["parent"], f"item/{item_name}")

    # Check all block models we exported
    for mp in sorted(MODEL_BLOCK_DIR.glob("*beehive*.json")):
        checked_models += 1
        doc = json.loads(mp.read_text(encoding="utf-8"))
        tex = doc.get("textures", {})
        for tk, tv in tex.items():
            if not tv.startswith("antcolonies:"):
                errors.append(f"{mp.name}: unexpected texture ref {tv}")
                continue
            tp = ASSETS / "textures" / (tv.split(":", 1)[1] + ".png")
            if not tp.exists():
                errors.append(f"{mp.name}: missing texture PNG {tp}")
        for idx, el in enumerate(doc.get("elements", [])):
            checked_elems += 1
            f_pt, t_pt = el["from"], el["to"]
            for axis in range(3):
                if f_pt[axis] < -16.0 or t_pt[axis] > 32.0:
                    errors.append(f"{mp.name}[{idx}]: out of Minecraft [-16..32] bounds: {f_pt}..{t_pt}")
                if t_pt[axis] <= f_pt[axis]:
                    errors.append(f"{mp.name}[{idx}]: non-positive dimension on axis {axis}: {f_pt}..{t_pt}")
            for fname, fd in el["faces"].items():
                tkey = fd["texture"].lstrip("#")
                if tkey not in tex:
                    errors.append(f"{mp.name}[{idx}].{fname}: undefined texture key {fd['texture']}")
                u0, v0, u1, v1 = fd["uv"]
                if not (0.0 <= u0 <= 16.0 and 0.0 <= v0 <= 16.0 and 0.0 <= u1 <= 16.0 and 0.0 <= v1 <= 16.0):
                    errors.append(f"{mp.name}[{idx}].{fname}: UV out of [0..16]: {fd['uv']}")

    # Check curtain_slots.json
    cs_path = CURTAIN_DIR / "curtain_slots.json"
    cs = json.loads(cs_path.read_text(encoding="utf-8"))
    total_slots = 0
    for sid, st in cs["hanging"].items():
        if len(st["slots"]) != st["bee_count"]:
            errors.append(f"curtain_slots hanging[{sid}]: slot count {len(st['slots'])} != bee_count {st['bee_count']}")
        total_slots += len(st["slots"])
    for sid, st in cs["cavity"].items():
        n_s = len(st["exterior_slots"]) + len(st["interior_slots"])
        if n_s != st["bee_count"]:
            errors.append(f"curtain_slots cavity[{sid}]: slot count {n_s} != bee_count {st['bee_count']}")
        total_slots += n_s

    print(f"Validation: {checked_models} block models, {checked_elems} elements, {checked_variants} blockstate variants, {total_slots} bee curtain slots -> {len(errors)} errors")
    if errors:
        for e in errors[:20]:
            print("  ERROR:", e)
        sys.exit(1)


if __name__ == "__main__":
    _export_all()
    validate_exports()
