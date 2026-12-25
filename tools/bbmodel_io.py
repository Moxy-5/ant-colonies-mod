"""Strictly read-only Blockbench `.bbmodel` loader (tools/bbmodel_io.py).

Parses any Blockbench `.bbmodel` project (format 4.x inline outliner OR format 5.x separate `groups` + `outliner`,
generic or GeckoLib/Bedrock format, `box_uv` or per-face `faces` UVs) into the exact GeckoLib-compatible geometry,
texture, and animation structures used by `tools/clip_look.py` and `tools/anim_lab.py`.

Coordinate convention (exact inverse of `tools/bbmodel_import.py` and Blockbench's Bedrock/GeckoLib exporter):
- X axis is mirrored (`pivot = [-ox, oy, oz]`, `cube.origin = [-to_x, from_y, from_z]`, `cube.size = to - from`).
- Group and cube rest rotations flip X and Y (`[-rx, -ry, rz]`).
- Animation keyframe values are preserved directly in GeckoLib degrees / pixels / scale units.

This module is strictly read-only: it NEVER writes or modifies `.bbmodel` files.

Public API:
    load_bbmodel(path, texture=None) -> dict
    to_geo_json(bb) -> dict
    to_animations_json(bb) -> dict
"""
import base64
import json
import sys
from pathlib import Path

FACES = ("north", "east", "south", "west", "up", "down")


def _clean_num(v):
    f = float(v)
    return 0.0 if abs(f) < 1e-12 else f


def _clean_vec(vec):
    return [_clean_num(v) for v in vec]


def _mirror(pt):
    return _clean_vec((-float(pt[0]), float(pt[1]), float(pt[2])))


def _flip_rot(rot_deg):
    return _clean_vec((-float(rot_deg[0]), -float(rot_deg[1]), float(rot_deg[2])))


def _is_nonzero_vec(vec, eps=1e-9):
    return any(abs(float(v)) > eps for v in vec)


def _fmt_time(t):
    s = f"{float(t):.4f}".rstrip("0").rstrip(".")
    return s if s and s != "-0" else "0"


def _parse_anim_val(v, default=0.0):
    """Parse a Blockbench keyframe axis value (number, numeric string, empty string, or Molang string)."""
    if v is None:
        return default
    if isinstance(v, (int, float)):
        return _clean_num(v)
    if isinstance(v, str):
        s = v.strip()
        if not s:
            return default
        try:
            return _clean_num(float(s))
        except ValueError:
            return s
    return default


def _convert_cube(el, model_box_uv):
    frm = el["from"]
    to = el["to"]
    size = [float(to[i]) - float(frm[i]) for i in range(3)]
    origin = [-float(to[0]), float(frm[1]), float(frm[2])]
    inflate = _clean_num(el.get("inflate", 0.0) or 0.0)
    pivot = _mirror(el.get("origin", (0.0, 0.0, 0.0)))
    rotation = _flip_rot(el.get("rotation", (0.0, 0.0, 0.0)))

    is_box_uv = bool(el["box_uv"]) if "box_uv" in el else bool(model_box_uv)
    uv = None
    if is_box_uv and el.get("uv_offset") is not None:
        uo = el["uv_offset"]
        uv = [_clean_num(uo[0]), _clean_num(uo[1])]
    elif isinstance(el.get("faces"), dict):
        uv_dict = {}
        for face in FACES:
            fd = el["faces"].get(face)
            if not isinstance(fd, dict):
                continue
            # Blockbench sets `"texture": null` for culled/hidden faces
            if "texture" in fd and fd["texture"] is None:
                continue
            fuv = fd.get("uv")
            if isinstance(fuv, (list, tuple)) and len(fuv) >= 4:
                u0, v0, u1, v1 = (float(fuv[i]) for i in range(4))
                entry = {
                    "uv": [_clean_num(u0), _clean_num(v0)],
                    "uv_size": [_clean_num(u1 - u0), _clean_num(v1 - v0)],
                }
                if fd.get("rotation"):
                    entry["uv_rotation"] = int(fd["rotation"])
                uv_dict[face] = entry
        uv = uv_dict
    else:
        uo = el.get("uv_offset") or (0.0, 0.0)
        uv = [_clean_num(uo[0]), _clean_num(uo[1])]

    cube = {
        "origin": _clean_vec(origin),
        "size": _clean_vec(size),
        "inflate": inflate,
        "pivot": pivot,
        "rotation": rotation,
        "uv": uv,
    }
    if is_box_uv and el.get("mirror_uv"):
        cube["mirror"] = True
    return cube


def _extract_bones(bb):
    meta = bb.get("meta") or {}
    model_box_uv = bool(meta.get("box_uv", False))

    elements = bb.get("elements") or []
    elem_by_uuid = {
        el["uuid"]: el
        for el in elements
        if isinstance(el, dict) and "uuid" in el
    }
    grp_by_uuid = {
        g["uuid"]: g
        for g in (bb.get("groups") or [])
        if isinstance(g, dict) and "uuid" in g
    }

    bones = []
    hidden = []
    group_name_by_uuid = {}
    loose_cubes = []

    def walk_group(node, parent_name):
        uid = node.get("uuid")
        grp = grp_by_uuid.get(uid, {}) if uid else {}
        name = node.get("name", grp.get("name", "bone"))
        origin = node.get("origin", grp.get("origin", (0.0, 0.0, 0.0)))
        rotation = node.get("rotation", grp.get("rotation", (0.0, 0.0, 0.0)))
        visible = node.get("visibility", grp.get("visibility", True))

        if uid:
            group_name_by_uuid[uid] = name
        if visible is False:
            hidden.append(name)

        cubes = []
        child_groups = []
        for ch in node.get("children") or ():
            if isinstance(ch, str):
                el = elem_by_uuid.get(ch)
                if (
                    el is not None
                    and el.get("type", "cube") == "cube"
                    and "from" in el
                    and "to" in el
                    and el.get("export", True) is not False
                ):
                    cubes.append(_convert_cube(el, model_box_uv))
            elif isinstance(ch, dict):
                child_groups.append(ch)

        bones.append({
            "name": name,
            "parent": parent_name,
            "pivot": _mirror(origin),
            "rotation": _flip_rot(rotation),
            "cubes": cubes,
        })
        for cg in child_groups:
            walk_group(cg, name)

    for item in bb.get("outliner") or ():
        if isinstance(item, dict):
            walk_group(item, None)
        elif isinstance(item, str):
            el = elem_by_uuid.get(item)
            if (
                el is not None
                and el.get("type", "cube") == "cube"
                and "from" in el
                and "to" in el
                and el.get("export", True) is not False
            ):
                loose_cubes.append(_convert_cube(el, model_box_uv))

    if loose_cubes:
        bones.insert(0, {
            "name": "root",
            "parent": None,
            "pivot": [0.0, 0.0, 0.0],
            "rotation": [0.0, 0.0, 0.0],
            "cubes": loose_cubes,
        })

    return bones, hidden, group_name_by_uuid


def _extract_textures(bb, texture=None):
    raw_textures = bb.get("textures") or []
    parsed = []
    for idx, t in enumerate(raw_textures):
        if not isinstance(t, dict):
            continue
        src = t.get("source") or ""
        if src and not src.startswith("data:"):
            src = "data:image/png;base64," + src
        parsed.append({
            "index": idx,
            "id": str(t.get("id", idx)),
            "name": t.get("name", f"texture_{idx}.png"),
            "width": int(t.get("uv_width") or t.get("width") or 0),
            "height": int(t.get("uv_height") or t.get("height") or 0),
            "png_data_uri": src or None,
        })

    chosen = None
    if parsed:
        if texture is None:
            chosen = next((t for t in parsed if t["png_data_uri"]), parsed[0])
        elif isinstance(texture, int):
            chosen = parsed[texture]
        else:
            want = str(texture)
            want_stem = Path(want).stem
            for t in parsed:
                if t["name"] == want or Path(t["name"]).stem == want_stem or t["id"] == want:
                    chosen = t
                    break
            if chosen is None:
                raise KeyError(f"Texture {texture!r} not found in bbmodel (available: {[t['name'] for t in parsed]})")

    res = bb.get("resolution") or {}
    tw = int(res.get("width") or (chosen["width"] if chosen else 0) or 64)
    th = int(res.get("height") or (chosen["height"] if chosen else 0) or 64)
    png_data_uri = chosen["png_data_uri"] if chosen else None
    return png_data_uri, tw, th, parsed


def _extract_animations(bb, group_name_by_uuid):
    anims_out = {}
    for anim in bb.get("animations") or ():
        if not isinstance(anim, dict):
            continue
        name = anim.get("name") or "animation"
        length = float(anim.get("length", 0.0) or 0.0)
        loop_raw = anim.get("loop", "once")

        bones_out = {}
        timeline_out = {}
        for uid, animator in (anim.get("animators") or {}).items():
            if not isinstance(animator, dict):
                continue
            atype = animator.get("type", "bone")
            kfs = animator.get("keyframes") or ()
            if atype == "effect":
                for kf in sorted(kfs, key=lambda k: float(k.get("time", 0.0))):
                    if kf.get("channel") == "timeline":
                        dps = kf.get("data_points") or ()
                        script = dps[0].get("script", "") if dps and isinstance(dps[0], dict) else ""
                        if script:
                            timeline_out[_fmt_time(kf.get("time", 0.0))] = script
                continue
            if atype != "bone":
                continue

            bname = animator.get("name") or group_name_by_uuid.get(uid)
            if not bname:
                continue

            by_chan = {}
            for kf in kfs:
                ch = kf.get("channel")
                if ch in ("rotation", "position", "scale"):
                    by_chan.setdefault(ch, []).append(kf)

            for ch, ckfs in by_chan.items():
                default_val = 1.0 if ch == "scale" else 0.0
                track_dict = {}
                for kf in sorted(ckfs, key=lambda k: float(k.get("time", 0.0))):
                    t_str = _fmt_time(kf.get("time", 0.0))
                    raw_dps = kf.get("data_points") or ()
                    dps = [
                        [_parse_anim_val(dp.get(ax, default_val), default_val) for ax in ("x", "y", "z")]
                        for dp in raw_dps
                        if isinstance(dp, dict)
                    ]
                    if not dps:
                        dps = [[default_val, default_val, default_val]]
                    interp = (kf.get("interpolation") or "linear").lower()
                    easing = kf.get("easing")

                    if len(dps) >= 2:
                        val = {"pre": dps[0], "post": dps[1]}
                        if interp == "catmullrom":
                            val["lerp_mode"] = "catmullrom"
                        elif interp == "step":
                            val["easing"] = "step"
                        if easing and easing != "linear":
                            val["easing"] = easing
                    else:
                        vec = dps[0]
                        if interp == "catmullrom":
                            val = {"vector": vec, "lerp_mode": "catmullrom"}
                            if easing and easing != "linear":
                                val["easing"] = easing
                        elif interp == "step":
                            val = {"vector": vec, "easing": "step"}
                        elif easing and easing != "linear":
                            val = {"vector": vec, "easing": easing}
                        else:
                            val = vec
                    track_dict[t_str] = val
                if track_dict:
                    bones_out.setdefault(bname, {})[ch] = track_dict

        clip = {"animation_length": round(length, 4), "bones": bones_out}
        if loop_raw in ("loop", True):
            clip["loop"] = True
        elif loop_raw in ("hold", "hold_on_last_frame"):
            clip["loop"] = "hold_on_last_frame"
        if timeline_out:
            clip["timeline"] = timeline_out
        anims_out[name] = clip
    return anims_out


def load_bbmodel(path, texture=None):
    """Read-only parse of a Blockbench `.bbmodel` file into GeckoLib-compatible geometry, texture, and animations.

    Returns a dict with keys:
      name, model_identifier, bones, hidden, tw, th, png_data_uri, textures, animations, visible_box, meta.
    """
    p = Path(path)
    with p.open("r", encoding="utf-8") as f:
        bb = json.load(f)

    name = bb.get("name") or bb.get("model_identifier") or p.stem
    model_id = bb.get("model_identifier") or name
    bones, hidden, group_name_by_uuid = _extract_bones(bb)
    png_data_uri, tw, th, textures = _extract_textures(bb, texture=texture)
    animations = _extract_animations(bb, group_name_by_uuid)
    vb = bb.get("visible_box") or [1, 1, 0]

    return {
        "name": name,
        "model_identifier": model_id,
        "bones": bones,
        "hidden": hidden,
        "tw": tw,
        "th": th,
        "png_data_uri": png_data_uri,
        "textures": textures,
        "animations": animations,
        "visible_box": list(vb),
        "meta": dict(bb.get("meta") or {}),
    }


def to_geo_json(bb):
    """Convert a `load_bbmodel()` result dict into a standard GeckoLib 1.12.0 `.geo.json` dict."""
    vb = bb.get("visible_box") or [1, 1, 0]
    bw = float(vb[0]) if len(vb) > 0 else 1.0
    bh = float(vb[1]) if len(vb) > 1 else 1.0
    by_off = float(vb[2]) if len(vb) > 2 else 0.0

    geo_bones = []
    for b in bb["bones"]:
        gb = {"name": b["name"], "pivot": list(b["pivot"])}
        if b.get("parent") is not None:
            gb["parent"] = b["parent"]
        if b.get("rotation") and _is_nonzero_vec(b["rotation"]):
            gb["rotation"] = list(b["rotation"])
        cubes = []
        for c in b.get("cubes", ()):
            gc = {"origin": list(c["origin"]), "size": list(c["size"]), "uv": c["uv"]}
            if c.get("inflate"):
                gc["inflate"] = c["inflate"]
            if c.get("rotation") and _is_nonzero_vec(c["rotation"]):
                gc["pivot"] = list(c["pivot"])
                gc["rotation"] = list(c["rotation"])
            if c.get("mirror"):
                gc["mirror"] = True
            cubes.append(gc)
        if cubes:
            gb["cubes"] = cubes
        geo_bones.append(gb)

    ident = bb.get("model_identifier") or bb["name"]
    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": f"geometry.{ident}",
                    "texture_width": int(bb["tw"]),
                    "texture_height": int(bb["th"]),
                    "visible_bounds_width": bw,
                    "visible_bounds_height": bh,
                    "visible_bounds_offset": [0.0, by_off, 0.0],
                },
                "bones": geo_bones,
            }
        ],
    }


def to_animations_json(bb):
    """Convert a `load_bbmodel()` result dict into a standard GeckoLib 1.8.0 `.animation.json` dict."""
    return {"format_version": "1.8.0", "animations": bb.get("animations", {})}


# --- Self-test --------------------------------------------------------------------------------------------------------
def _self_test():
    import tempfile

    here = Path(__file__).resolve().parent
    if str(here) not in sys.path:
        sys.path.insert(0, str(here))
    import anim_lab as lab  # noqa: E402
    import clip_look  # noqa: E402

    # Tiny valid 1x1 PNG (RGBA)
    tiny_png_b64 = (
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    )
    tiny_uri = "data:image/png;base64," + tiny_png_b64

    # 1) Synthetic .bbmodel testing: box_uv + per-face UV + 4.x inline outliner + hierarchy + inflate + rotation +
    #    visibility:false + embedded PNG + embedded animation (linear, catmullrom, easing, pre/post, Molang, loop)
    synth = {
        "meta": {"format_version": "4.10", "model_format": "geckolib_model", "box_uv": False},
        "name": "synth_bug",
        "model_identifier": "synth_bug",
        "visible_box": [2, 2, 0.5],
        "resolution": {"width": 64, "height": 64},
        "elements": [
            {
                "name": "body_cube",
                "type": "cube",
                "uuid": "c-body",
                "box_uv": True,
                "uv_offset": [0, 0],
                "mirror_uv": True,
                "from": [-2.0, 1.0, -3.0],
                "to": [2.0, 4.0, 3.0],
                "inflate": 0.25,
                "origin": [0.0, 2.5, 0.0],
                "rotation": [0.0, 0.0, 0.0],
            },
            {
                "name": "wing_l_cube",
                "type": "cube",
                "uuid": "c-wing",
                "box_uv": False,
                "from": [-5.0, 3.0, -1.0],
                "to": [-1.0, 3.5, 5.0],
                "inflate": 0.0,
                "origin": [-1.0, 3.25, -1.0],
                "rotation": [-15.0, 10.0, 5.0],
                "faces": {
                    "north": {"uv": [0, 16, 4, 17], "texture": 0},
                    "south": {"uv": [4, 16, 8, 17], "texture": 0},
                    "east": {"uv": [8, 16, 14, 17], "texture": 0},
                    "west": {"uv": [14, 16, 20, 17], "texture": 0},
                    "up": {"uv": [0, 20, 4, 26], "texture": 0},
                    "down": {"uv": [0, 26, 4, 20], "texture": 0},
                },
            },
            {
                "name": "hidden_scar",
                "type": "cube",
                "uuid": "c-scar",
                "box_uv": True,
                "uv_offset": [16, 0],
                "from": [-1.0, 3.0, -1.0],
                "to": [0.0, 3.5, 0.0],
                "origin": [0.0, 3.0, 0.0],
                "rotation": [0.0, 0.0, 0.0],
            },
        ],
        "outliner": [
            {
                "name": "body",
                "uuid": "g-body",
                "origin": [0.0, 2.0, 0.0],
                "rotation": [0.0, 0.0, 0.0],
                "visibility": True,
                "children": [
                    "c-body",
                    {
                        "name": "wing_l",
                        "uuid": "g-wing",
                        "origin": [-1.0, 3.25, -1.0],
                        "rotation": [0.0, 2.5, 0.0],
                        "visibility": True,
                        "children": ["c-wing"],
                    },
                    {
                        "name": "scar_l",
                        "uuid": "g-scar",
                        "origin": [-0.5, 3.0, -0.5],
                        "rotation": [0.0, 0.0, 0.0],
                        "visibility": False,
                        "children": ["c-scar"],
                    },
                ],
            }
        ],
        "textures": [
            {"name": "synth_bug.png", "id": "0", "width": 64, "height": 64, "source": tiny_uri},
        ],
        "animations": [
            {
                "name": "flutter",
                "length": 1.0,
                "loop": "loop",
                "animators": {
                    "g-wing": {
                        "name": "wing_l",
                        "type": "bone",
                        "keyframes": [
                            {
                                "channel": "rotation",
                                "time": 0.0,
                                "interpolation": "linear",
                                "data_points": [{"x": "0", "y": "0", "z": "0"}],
                            },
                            {
                                "channel": "rotation",
                                "time": 0.5,
                                "interpolation": "linear",
                                "easing": "easeInOutSine",
                                "data_points": [{"x": 0, "y": 0, "z": -35}],
                            },
                            {
                                "channel": "rotation",
                                "time": 1.0,
                                "interpolation": "catmullrom",
                                "data_points": [{"x": 0, "y": 0, "z": 0}],
                            },
                            {
                                "channel": "position",
                                "time": 0.0,
                                "interpolation": "linear",
                                "data_points": [{"x": 0, "y": "math.sin(q.anim_time * 360) * 0.5", "z": 0}],
                            },
                        ],
                    }
                },
            }
        ],
    }

    with tempfile.TemporaryDirectory() as td:
        sp = Path(td) / "synth_bug.bbmodel"
        sp.write_text(json.dumps(synth), encoding="utf-8")
        bb = load_bbmodel(sp)

    assert bb["name"] == "synth_bug"
    assert bb["tw"] == 64 and bb["th"] == 64
    assert bb["png_data_uri"] == tiny_uri
    assert bb["hidden"] == ["scar_l"]
    assert len(bb["bones"]) == 3
    by = {b["name"]: b for b in bb["bones"]}
    assert by["body"]["parent"] is None
    assert by["wing_l"]["parent"] == "body"
    assert by["wing_l"]["pivot"] == [1.0, 3.25, -1.0]
    assert by["wing_l"]["rotation"] == [0.0, -2.5, 0.0]

    # Box UV cube checks
    bc = by["body"]["cubes"][0]
    assert bc["origin"] == [-2.0, 1.0, -3.0] and bc["size"] == [4.0, 3.0, 6.0]
    assert bc["inflate"] == 0.25 and bc["uv"] == [0.0, 0.0] and bc.get("mirror") is True

    # Per-face UV + X-mirror + rotation flip checks
    wc = by["wing_l"]["cubes"][0]
    assert wc["origin"] == [1.0, 3.0, -1.0] and wc["size"] == [4.0, 0.5, 6.0]
    assert wc["pivot"] == [1.0, 3.25, -1.0]
    assert wc["rotation"] == [15.0, -10.0, 5.0]
    assert wc["uv"]["up"] == {"uv": [0.0, 20.0], "uv_size": [4.0, 6.0]}
    assert wc["uv"]["down"] == {"uv": [0.0, 26.0], "uv_size": [4.0, -6.0]}

    # Geo JSON + anim_lab.Model + anim_lab.Clip + clip_look._prepare_cubes compatibility
    geo = to_geo_json(bb)
    assert geo["format_version"] == "1.12.0"
    geo_bones = geo["minecraft:geometry"][0]["bones"]
    m = lab.Model("synth_bug", bones=geo_bones)
    assert len(m.cubes) == 3
    prepared = clip_look._prepare_cubes(geo_bones)
    assert set(prepared) == {"body", "wing_l", "scar_l"}

    assert "flutter" in bb["animations"]
    fl = bb["animations"]["flutter"]
    assert fl["loop"] is True and fl["animation_length"] == 1.0
    clip = lab.Clip("flutter", fl)
    pose_mid = clip.pose(0.5)
    assert abs(pose_mid["wing_l"][0][2] - (-35.0)) < 1e-6
    print("  [PASS] Synthetic .bbmodel (box_uv, per-face UV, hierarchy, hidden, PNG, animation, anim_lab + clip_look)")

    # 2) Read-only test on Termite.bbmodel inside neon-studio (Blockbench 5.0 format)
    termite_path = here.parent / "Blockbench" / "Termite.bbmodel"
    if termite_path.exists():
        tbb = load_bbmodel(termite_path)
        tcubes = sum(len(b["cubes"]) for b in tbb["bones"])
        assert len(tbb["bones"]) == 30 and tcubes == 65
        assert tbb["png_data_uri"] and tbb["png_data_uri"].startswith("data:image/png;base64,")
        assert len(tbb["animations"]) >= 1
        tgeo = to_geo_json(tbb)
        tm = lab.Model("termite_bb_test", bones=tgeo["minecraft:geometry"][0]["bones"])
        assert len(tm.cubes) == tcubes
        print(
            f"  [PASS] Termite.bbmodel (BB 5.0): {len(tbb['bones'])} bones, {tcubes} cubes, "
            f"{tbb['tw']}x{tbb['th']} PNG, {len(tbb['animations'])} animations"
        )

    # 3) Strictly read-only parse test on Ember.bbmodel (if present & readable)
    ember_path = Path(
        r"C:\Users\jfena\.codex\worktrees\astra-colonies\Ant Mod\Blockbench\Phase-8C\Flying-king\Ember\Ember.bbmodel"
    )
    if ember_path.exists():
        try:
            ebb = load_bbmodel(ember_path)
        except PermissionError:
            print(f"  [SKIP] Ember.bbmodel exists but read blocked by sandbox: {ember_path}")
        else:
            ecubes = sum(len(b["cubes"]) for b in ebb["bones"])
            assert len(ebb["bones"]) >= 30, f"Expected >= 30 bones in Ember, got {len(ebb['bones'])}"
            assert ecubes >= 243, f"Expected >= 243 cubes in Ember, got {ecubes}"
            assert ebb["png_data_uri"] and ebb["png_data_uri"].startswith("data:image/png;base64,")
            png_raw = base64.b64decode(ebb["png_data_uri"].split(",", 1)[1])
            assert png_raw[:8] == b"\x89PNG\r\n\x1a\n"
            egeo = to_geo_json(ebb)
            em = lab.Model("ember_bb_test", bones=egeo["minecraft:geometry"][0]["bones"])
            assert len(em.cubes) == ecubes
            clip_look._prepare_cubes(egeo["minecraft:geometry"][0]["bones"])
            print(
                f"  [PASS] Ember.bbmodel (read-only): {len(ebb['bones'])} bones, {ecubes} cubes, "
                f"{ebb['tw']}x{ebb['th']} PNG ({len(png_raw)} bytes), hidden={ebb['hidden']}"
            )
    else:
        print(f"  [SKIP] Ember.bbmodel not found at {ember_path}")

    print("ALL BBMODEL_IO SELF-TESTS PASSED!")


if __name__ == "__main__":
    _self_test()
