"""Auto-generates seamless 3D-projected mud coat masks for any GeckoLib animal model.

Reads `<animal>.geo.json` and `<animal>.png`, transforms every cube face into true
rest-pose 3D space, samples seamless 3D organic splatter/clot noise, excludes eyes,
pupils, mouth, tongue, tusks, whiskers and carried sockets, and writes two greyscale
alpha masks:
  - `<animal>_mud_low.png`  (wading coat: feet, legs, lower belly, tail underside)
  - `<animal>_mud_full.png` (full wallow coat: heavy mottled coverage, eyes/mouth clean)

At runtime `MudCoatLayer` draws the active mask via `RenderType.entityTranslucent`
tinted dynamically by regional soil colour (olive, Kenya red, golden, pale) and
wetness/dryness — zero hand-painting per animal and zero custom GLSL shaders.

Step masks (the warthog's, 2026-12-03): `--steps` writes `<animal>_mud_1.png` to `_mud_7.png`, one crisp mask per mud
step (see "Step masks" below), which `MudCoatLayer` draws in place of the two others when a model has them.

Usage:
  python tools/mud_masks.py hippo crocodile bullfrog otter
  python tools/mud_masks.py --steps --game warthog warthog_sow warthog_piglet
  python tools/mud_masks.py --steps --thrown --game african_elephant african_elephant_cow african_elephant_tusker african_elephant_calf
  python tools/mud_masks.py --all --game   # export directly into mod textures/entity/
"""
from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
from PIL import Image

import mod_paths

# Bone name substrings that never receive mud (keeps faces & expressive moving eyes readable).
CLEAN_BONE_KEYS = (
    "eye", "pupil", "iris", "sclera", "lid", "tongue", "mouth", "tooth", "teeth",
    "tusk", "whisker", "carry", "carried", "claw",
)
EYE_HALO_KEYS = ("eye", "pupil", "iris")

FACES = ("east", "west", "up", "down", "south", "north")


def _rot_zyx(rx_deg: float, ry_deg: float, rz_deg: float):
    """Bedrock/GeckoLib bone rotation matrix: x and z flipped, applied Z then Y then X."""
    rx = math.radians(-rx_deg)
    ry = math.radians(ry_deg)
    rz = math.radians(-rz_deg)
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    # R = Rx * Ry * Rz
    return (
        (cy * cz, -cy * sz, sy),
        (cx * sz + sx * sy * cz, cx * cz - sx * sy * sz, -sx * cy),
        (sx * sz - cx * sy * cz, sx * cz + cx * sy * sz, cx * cy),
    )


def _mat_mul3(a, b):
    return tuple(
        tuple(sum(a[r][k] * b[k][c] for k in range(3)) for c in range(3))
        for r in range(3)
    )


def _mat_vec3(m, v):
    return (
        m[0][0] * v[0] + m[0][1] * v[1] + m[0][2] * v[2],
        m[1][0] * v[0] + m[1][1] * v[1] + m[1][2] * v[2],
        m[2][0] * v[0] + m[2][1] * v[1] + m[2][2] * v[2],
    )


def _bone_transforms(bones):
    """Return {bone_name: (R3x3, t3)} mapping rest-model-space coords into posed rest space."""
    by_name = {b["name"]: b for b in bones}
    cache = {}
    I = ((1.0, 0.0, 0.0), (0.0, 1.0, 0.0), (0.0, 0.0, 1.0))

    def get(name):
        if name in cache:
            return cache[name]
        b = by_name[name]
        p = b.get("pivot", [0.0, 0.0, 0.0])
        r = b.get("rotation", [0.0, 0.0, 0.0])
        R_loc = _rot_zyx(r[0], r[1], r[2]) if any(r) else I
        # Local transform around pivot p: v' = R_loc*(v - p) + p
        rp = _mat_vec3(R_loc, p)
        t_loc = (p[0] - rp[0], p[1] - rp[1], p[2] - rp[2])
        parent = b.get("parent")
        if parent and parent in by_name:
            Rp, tp = get(parent)
            R = _mat_mul3(Rp, R_loc)
            rt = _mat_vec3(Rp, t_loc)
            t = (tp[0] + rt[0], tp[1] + rt[1], tp[2] + rt[2])
        else:
            R, t = R_loc, t_loc
        cache[name] = (R, t)
        return R, t

    for b in bones:
        get(b["name"])
    return cache


def _hash3(ix: int, iy: int, iz: int, seed: int) -> float:
    h = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 1274126177) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    h ^= h >> 16
    return (h & 0xFFFFFF) / float(0x1000000)


def _noise3(x: float, y: float, z: float, seed: int) -> float:
    ix, iy, iz = math.floor(x), math.floor(y), math.floor(z)
    fx, fy, fz = x - ix, y - iy, z - iz
    ux = fx * fx * (3.0 - 2.0 * fx)
    uy = fy * fy * (3.0 - 2.0 * fy)
    uz = fz * fz * (3.0 - 2.0 * fz)
    c000 = _hash3(ix, iy, iz, seed)
    c100 = _hash3(ix + 1, iy, iz, seed)
    c010 = _hash3(ix, iy + 1, iz, seed)
    c110 = _hash3(ix + 1, iy + 1, iz, seed)
    c001 = _hash3(ix, iy, iz + 1, seed)
    c101 = _hash3(ix + 1, iy, iz + 1, seed)
    c011 = _hash3(ix, iy + 1, iz + 1, seed)
    c111 = _hash3(ix + 1, iy + 1, iz + 1, seed)
    x00 = c000 + (c100 - c000) * ux
    x10 = c010 + (c110 - c010) * ux
    x01 = c001 + (c101 - c001) * ux
    x11 = c011 + (c111 - c011) * ux
    y0 = x00 + (x10 - x00) * uy
    y1 = x01 + (x11 - x01) * uy
    return y0 + (y1 - y0) * uz


def _fbm3(x: float, y: float, z: float, seed: int) -> float:
    return (
        0.55 * _noise3(x, y, z, seed)
        + 0.30 * _noise3(x * 2.13, y * 2.13, z * 2.13, seed + 17)
        + 0.15 * _noise3(x * 4.7, y * 4.7, z * 4.7, seed + 53)
    )


def _is_clean_bone(bone_name: str) -> bool:
    low = bone_name.lower()
    return any(k in low for k in CLEAN_BONE_KEYS)


def _box_uv_faces(cube):
    """Normalize either per-face dict UV or Bedrock box UV [u, v] to {face: (u0, v0, uw, vh)}."""
    uv = cube.get("uv")
    if isinstance(uv, dict):
        out = {}
        for f in FACES:
            spec = uv.get(f)
            if spec:
                u0, v0 = spec["uv"]
                uw, vh = spec["uv_size"]
                out[f] = (float(u0), float(v0), float(uw), float(vh))
        return out
    if isinstance(uv, (list, tuple)) and len(uv) >= 2:
        u, v = float(uv[0]), float(uv[1])
        w, h, d = (math.floor(cube["size"][0]), math.floor(cube["size"][1]), math.floor(cube["size"][2]))
        return {
            "north": (u + d, v + d, w, h),
            "south": (u + d + w + d, v + d, w, h),
            "west": (u, v + d, d, h),
            "east": (u + d + w, v + d, d, h),
            "up": (u + d, v, w, d),
            "down": (u + d + w, v, w, d),
        }
    return {}


def _face_corners_local(ox: float, oy: float, oz: float, sx: float, sy: float, sz: float, face: str):
    """Return (origin3, du3, dv3, normal3) matching Three.js/GeckoLib BoxGeometry UV orientation."""
    x0, x1 = ox, ox + sx
    y0, y1 = oy, oy + sy
    z0, z1 = oz, oz + sz
    if face == "east":    # +X, u: z1 -> z0, v: y1 -> y0
        return (x1, y1, z1), (0, 0, -sz), (0, -sy, 0), (1, 0, 0)
    if face == "west":    # -X, u: z0 -> z1, v: y1 -> y0
        return (x0, y1, z0), (0, 0, sz), (0, -sy, 0), (-1, 0, 0)
    if face == "up":      # +Y, u: x0 -> x1, v: z0 -> z1
        return (x0, y1, z0), (sx, 0, 0), (0, 0, sz), (0, 1, 0)
    if face == "down":    # -Y, u: x0 -> x1, v: z1 -> z0
        return (x0, y0, z1), (sx, 0, 0), (0, 0, -sz), (0, -1, 0)
    if face == "south":   # +Z, u: x0 -> x1, v: y1 -> y0
        return (x0, y1, z1), (sx, 0, 0), (0, -sy, 0), (0, 0, 1)
    # north (-Z), u: x1 -> x0, v: y1 -> y0
    return (x1, y1, z0), (-sx, 0, 0), (0, -sy, 0), (0, 0, -1)


def _surface(model_name: str) -> dict:
    """
    The model's painted surface in its rest pose, shared by every mask maker: each texel a cube face shows (not a clean
    bone's, not see-through in the texture), in the order the faces are walked, as
    (px, py, wx, wy, wz, ny, bone, eye_fade, eye_near): its place in model space, its face's up-ness (+1 top, -1
    underside), its bone, the wading masks' fade near an eye and how far the nearest eye is (model pixels). A texel two
    faces share comes once for each.
    """
    base = mod_paths.model_assets(model_name)
    geo_path = base / f"geo/entity/{model_name}.geo.json"
    tex_path = base / f"textures/entity/{model_name}.png"
    geo = json.loads(geo_path.read_text(encoding="utf-8"))["minecraft:geometry"][0]
    desc = geo["description"]
    tw, th = float(desc["texture_width"]), float(desc["texture_height"])
    bones = geo["bones"]
    transforms = _bone_transforms(bones)

    src_img = Image.open(tex_path).convert("RGBA")
    iw, ih = src_img.size
    sx_uv, sy_uv = iw / tw, ih / th
    src_px = src_img.load()

    # Pass 1: find true 3D bounding box, reserve UV pixels of clean bones, and locate eye sockets for clean halos.
    y_min, y_max = 1e9, -1e9
    eye_centers: list[tuple[float, float, float, float]] = []  # (cx, cy, cz, radius)
    reserved_uv: set[tuple[int, int]] = set()

    for b in bones:
        bname = b["name"]
        low_name = bname.lower()
        is_clean = _is_clean_bone(bname)
        is_eye = any(k in low_name for k in EYE_HALO_KEYS)
        R, t = transforms[bname]
        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            c_rot = c.get("rotation")
            c_piv = c.get("pivot", [ox + sx / 2, oy + sy / 2, oz + sz / 2])
            Rc = _rot_zyx(*c_rot) if c_rot and any(c_rot) else None

            if is_clean:
                # Reserve every texel used by eyes, pupils, lids, tongue, mouth so mud can never bleed onto them.
                for _, (u0, v0, uw, vh) in _box_uv_faces(c).items():
                    if abs(uw) < 1e-4 or abs(vh) < 1e-4:
                        continue
                    x_a, x_b = u0 * sx_uv, (u0 + uw) * sx_uv
                    y_a, y_b = v0 * sy_uv, (v0 + vh) * sy_uv
                    px0 = max(0, math.floor(min(x_a, x_b)))
                    px1 = min(iw - 1, math.ceil(max(x_a, x_b)) - 1)
                    py0 = max(0, math.floor(min(y_a, y_b)))
                    py1 = min(ih - 1, math.ceil(max(y_a, y_b)) - 1)
                    for py in range(py0, py1 + 1):
                        for px in range(px0, px1 + 1):
                            reserved_uv.add((px, py))
                if is_eye:
                    mx, my, mz = ox + sx * 0.5, oy + sy * 0.5, oz + sz * 0.5
                    if Rc:
                        dv = _mat_vec3(Rc, (mx - c_piv[0], my - c_piv[1], mz - c_piv[2]))
                        mx, my, mz = c_piv[0] + dv[0], c_piv[1] + dv[1], c_piv[2] + dv[2]
                    wx, wy, wz = _mat_vec3(R, (mx, my, mz))
                    rad = max(sx, sy, sz) * 0.65
                    eye_centers.append((wx + t[0], wy + t[1], wz + t[2], max(rad, 1.2)))
                continue

            for dx in (0.0, sx):
                for dy in (0.0, sy):
                    for dz in (0.0, sz):
                        vx, vy, vz = ox + dx, oy + dy, oz + dz
                        if Rc:
                            dv = _mat_vec3(Rc, (vx - c_piv[0], vy - c_piv[1], vz - c_piv[2]))
                            vx, vy, vz = c_piv[0] + dv[0], c_piv[1] + dv[1], c_piv[2] + dv[2]
                        wx, wy, wz = _mat_vec3(R, (vx, vy, vz))
                        wy += t[1]
                        if wy < y_min:
                            y_min = wy
                        if wy > y_max:
                            y_max = wy

    height = max(y_max - y_min, 1.0)
    seed = sum(ord(ch) * (i + 1) for i, ch in enumerate(model_name))

    texels = []

    # Pass 2: rasterize each cube face into UV space using seamless 3D world coords.
    for b in bones:
        bname = b["name"]
        if _is_clean_bone(bname):
            continue
        R, t = transforms[bname]
        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            c_rot = c.get("rotation")
            c_piv = c.get("pivot", [ox + sx / 2, oy + sy / 2, oz + sz / 2])
            Rc = _rot_zyx(*c_rot) if c_rot and any(c_rot) else None
            faces = _box_uv_faces(c)
            for fname, (u0, v0, uw, vh) in faces.items():
                if abs(uw) < 1e-4 or abs(vh) < 1e-4:
                    continue
                p0, du, dv, nloc = _face_corners_local(ox, oy, oz, sx, sy, sz, fname)
                if Rc:
                    nloc = _mat_vec3(Rc, nloc)
                nw = _mat_vec3(R, nloc)
                ny = nw[1]  # +1 top, -1 underside, 0 side

                # Pixel bounds in image coordinates
                x_a, x_b = u0 * sx_uv, (u0 + uw) * sx_uv
                y_a, y_b = v0 * sy_uv, (v0 + vh) * sy_uv
                px0 = max(0, math.floor(min(x_a, x_b)))
                px1 = min(iw - 1, math.ceil(max(x_a, x_b)) - 1)
                py0 = max(0, math.floor(min(y_a, y_b)))
                py1 = min(ih - 1, math.ceil(max(y_a, y_b)) - 1)
                if px1 < px0 or py1 < py0:
                    continue

                for py in range(py0, py1 + 1):
                    tv = ((py + 0.5) - y_a) / (y_b - y_a) if abs(y_b - y_a) > 1e-5 else 0.5
                    tv = max(0.0, min(1.0, tv))
                    for px in range(px0, px1 + 1):
                        if (px, py) in reserved_uv or src_px[px, py][3] < 20:
                            continue
                        tu = ((px + 0.5) - x_a) / (x_b - x_a) if abs(x_b - x_a) > 1e-5 else 0.5
                        tu = max(0.0, min(1.0, tu))
                        lx = p0[0] + du[0] * tu + dv[0] * tv
                        ly = p0[1] + du[1] * tu + dv[1] * tv
                        lz = p0[2] + du[2] * tu + dv[2] * tv
                        if Rc:
                            rel = _mat_vec3(Rc, (lx - c_piv[0], ly - c_piv[1], lz - c_piv[2]))
                            lx, ly, lz = c_piv[0] + rel[0], c_piv[1] + rel[1], c_piv[2] + rel[2]
                        wx, wy, wz = _mat_vec3(R, (lx, ly, lz))
                        wx += t[0]
                        wy += t[1]
                        wz += t[2]

                        # Natural blink-wiped clean halo around expressive moving eyes/pupils
                        eye_fade = 1.0
                        eye_near = 1e9
                        for ex, ey, ez, erad in eye_centers:
                            eye_near = min(eye_near, math.sqrt((wx - ex) ** 2 + (wy - ey) ** 2 + (wz - ez) ** 2))
                        if eye_centers:
                            for ex, ey, ez, erad in eye_centers:
                                d_eye = math.sqrt((wx - ex) ** 2 + (wy - ey) ** 2 + (wz - ez) ** 2)
                                if d_eye < erad * 1.15:
                                    eye_fade = 0.0
                                    break
                                if d_eye < erad * 2.15:
                                    f = (d_eye - erad * 1.15) / erad
                                    if f < eye_fade:
                                        eye_fade = f

                        texels.append((px, py, wx, wy, wz, ny, bname, eye_fade, eye_near))

    return {"base": base, "size": (iw, ih), "texels": texels, "y_min": y_min, "height": height, "seed": seed,
            "reserved": reserved_uv}


def generate_masks(model_name: str, out_dir: Path | None = None, game: bool = False) -> tuple[Path, Path]:
    """Generate `<model>_mud_low.png` and `<model>_mud_full.png` and return their paths."""
    s = _surface(model_name)
    base, (iw, ih), y_min, height, seed = s["base"], s["size"], s["y_min"], s["height"], s["seed"]
    # Spatial noise scale normalized to body height so big hippos and tiny frogs get crisp clots.
    noise_scale = 3.2 / max(height * 0.25, 1.0)

    low_img = Image.new("RGBA", (iw, ih), (0, 0, 0, 0))
    full_img = Image.new("RGBA", (iw, ih), (0, 0, 0, 0))
    low_px = low_img.load()
    full_px = full_img.load()

    for px, py, wx, wy, wz, ny, bname, eye_fade, _ in s["texels"]:
        if eye_fade <= 0.02:
            continue
        is_head = any(k in bname.lower() for k in ("head", "snout", "jaw", "ear"))
        y_norm = (wy - y_min) / height  # 0 at feet, 1 at back/crown
        n_macro = _fbm3(wx * noise_scale, wy * noise_scale * 1.15, wz * noise_scale, seed)
        n_splat = _noise3(wx * noise_scale * 3.1, wy * noise_scale * 2.7, wz * noise_scale * 3.1, seed + 101)
        n_grain = _noise3(wx * noise_scale * 6.5, wy * noise_scale * 6.5, wz * noise_scale * 6.5, seed + 211)
        # Crackle ridge for authentic mud clots & drying lines
        ridge = abs(n_splat - 0.5) * 2.0  # 0 near crack lines, 1 inside plates
        lum = int(max(165, min(255, 195 + (n_grain - 0.5) * 44 + (ridge - 0.45) * 32)))

        # --- LOW MASK: wading mud on feet, legs, lower belly & splash droplets ---
        under_bonus = max(0.0, -ny) * 0.16
        low_cutoff = 0.27 + under_bonus + (n_macro - 0.48) * 0.34
        if is_head:
            low_cutoff -= 0.16  # heads stay cleaner during shallow wading
        low_margin = low_cutoff - y_norm
        if low_margin > 0.0:
            a_low = min(1.0, low_margin / 0.10) * (0.80 + 0.20 * n_grain)
        elif low_margin > -0.14 and n_splat > 0.72:
            # Organic mud splashes flicked slightly higher on legs/belly
            a_low = ((n_splat - 0.72) / 0.28) * 0.78
        else:
            a_low = 0.0

        a_low *= eye_fade
        if a_low > 0.06:
            alpha_i = int(max(0, min(255, round(a_low * 245))))
            if alpha_i > low_px[px, py][3]:
                low_px[px, py] = (lum, lum, lum, alpha_i)

        # --- FULL MASK: heavy wallow coat with organic bare-skin patches ---
        # Undersides & flanks get thick caked mud; top of back/head shows mottled patches
        top_penalty = max(0.0, ny) * 0.15
        head_penalty = 0.17 if is_head else 0.0
        full_score = 0.88 - y_norm * 0.22 - top_penalty - head_penalty + (n_macro - 0.5) * 0.68
        # Crisp organic edge transition
        if full_score > 0.42:
            a_full = min(1.0, (full_score - 0.42) / 0.14)
            # Keep slight natural texture variation across thick mud
            a_full *= (0.86 + 0.14 * ridge)
        elif full_score > 0.30 and n_splat > 0.68:
            a_full = ((n_splat - 0.68) / 0.32) * 0.75
        else:
            a_full = 0.0

        a_full *= eye_fade
        if a_full > 0.06:
            alpha_i = int(max(0, min(255, round(a_full * 248))))
            if alpha_i > full_px[px, py][3]:
                full_px[px, py] = (lum, lum, lum, alpha_i)

    target_dir = (base / "textures/entity") if game else (out_dir or (mod_paths.PROJECT / "references/mud_preview"))
    target_dir.mkdir(parents=True, exist_ok=True)
    low_path = target_dir / f"{model_name}_mud_low.png"
    full_path = target_dir / f"{model_name}_mud_full.png"
    low_img.save(low_path)
    full_img.save(full_path)
    return low_path, full_path


# --- Step masks (the warthog's wallow coat, 2026-12-03) -------------------------------------------------------------
# One crisp mask per mud step (`<model>_mud_1.png` ... `_mud_7.png`), drawn whole by `MudCoatLayer` in place of the
# low and full masks: mud comes on patch by patch where a wallowing animal gets it first (hooves and legs, the belly,
# the snout and chin it pushes into the mud, the flanks it rolls on, last the back and mane in clumps, skin still
# showing between them) and flakes off the same way back. Each texel has one rank, 0 (first on, last off) to 1; a step
# shows every texel ranked under its top. The grey holds the mud's relief: cracked plates of crust, darker cracks,
# wet glints on top. My picks, judged in the game's own pictures (`tools/film/warthog_mud.film`).

#: The rank each step shows up to, steps 1 to 7.
STEP_TOPS = (0.10, 0.22, 0.35, 0.48, 0.62, 0.77, 0.93)
#: Texels this far over a step's top show as a thin smear (this see-through), so a patch's edge is not a hard cut.
SMEAR, SMEAR_ALPHA = 0.025, 120
#: No mud within this share of the model's height of an eye (it blinks it away): about a pixel on a piglet, two on a
#: boar (an eye's own size would leave a piglet's small head clean).
EYE_CLEAN = 0.11
#: The crust's plates (model pixels across) and how thin a crack between two plates is.
PLATE, CRACK = 1.3, 0.2


def _part(bone: str) -> str:
    low = bone.lower()
    for key, part in (("leg", "leg"), ("hoof", "leg"), ("foot", "leg"), ("mane", "mane"), ("tail", "tail"),
                      ("ear", "ear"), ("head", "head"), ("jaw", "head"), ("snout", "head"), ("brow", "head")):
        if key in low:
            return part
    return "body"


def _plates(x: float, y: float, z: float, seed: int) -> tuple[float, float]:
    """The crust's plate at a point: (its own shade 0 to 1, how near a crack it lies in model pixels)."""
    gx, gy, gz = x / PLATE, y / PLATE, z / PLATE
    ix, iy, iz = math.floor(gx), math.floor(gy), math.floor(gz)
    d1 = d2 = 1e9
    shade = 0.5
    for ox in (-1, 0, 1):
        for oy in (-1, 0, 1):
            for oz in (-1, 0, 1):
                cx, cy, cz = ix + ox, iy + oy, iz + oz
                fx = cx + _hash3(cx, cy, cz, seed)
                fy = cy + _hash3(cx, cy, cz, seed + 1)
                fz = cz + _hash3(cx, cy, cz, seed + 2)
                d = math.sqrt((gx - fx) ** 2 + (gy - fy) ** 2 + (gz - fz) ** 2)
                if d < d1:
                    d1, d2 = d, d1
                    shade = _hash3(cx, cy, cz, seed + 3)
                elif d < d2:
                    d2 = d
    return shade, (d2 - d1) * PLATE


def _thrown(part: str, bone: str, up: float, ny: float) -> float:
    """The rank of a place on an animal that throws its mud (the elephant, 2026-12-23): its back and the top of its head
    first, then down its sides, its feet from standing in it; its belly last. up: 0 to 1, how high on its part."""
    if "trunk" in bone.lower():
        return 0.62
    if part == "body":
        return 0.97 if ny < -0.5 else 0.10 if ny > 0.5 else 0.16 + 0.62 * (1.0 - up)
    if part == "head":
        return 0.24 + 0.55 * (1.0 - up)
    if part == "ear":
        return 0.42 + 0.40 * (1.0 - up)
    if part == "leg":
        return 0.40 + 0.55 * up if up < 0.6 else 0.74
    return 0.70


def _step_ranks(model_name: str, thrown: bool = False):
    """The step masks' rank and grey of each texel the mud can reach: ({(px, py): rank}, {(px, py): grey}, surface)."""
    s = _surface(model_name)
    base, (iw, ih), y_min, height, seed = s["base"], s["size"], s["y_min"], s["height"], s["seed"]
    texels = s["texels"]

    def span(part, axis):
        vals = [t[2 + axis] for t in texels if _part(t[6]) == part]
        return (min(vals), max(vals)) if vals else (0.0, 1.0)

    leg_lo, leg_hi = y_min, span("leg", 1)[1]
    body_lo, body_hi = span("body", 1)
    head_ylo, head_yhi = span("head", 1)
    head_zlo, head_zhi = span("head", 2)
    mane_lo, mane_hi = span("mane", 1)
    tail_zlo, tail_zhi = span("tail", 2)

    def frac(v, lo, hi):
        return max(0.0, min(1.0, (v - lo) / (hi - lo))) if hi > lo else 0.5

    span_of = {"ear": span("ear", 1)}
    big = max(1.0, height / 34.0) if thrown else 1.0      # blotches as big on a bull as he is
    rank: dict[tuple[int, int], float] = {}
    shade: dict[tuple[int, int], int] = {}
    for px, py, wx, wy, wz, ny, bone, _, eye_near in texels:
        if eye_near < EYE_CLEAN * height:
            continue
        part = _part(bone)
        if part == "leg":
            r = 0.02 + 0.40 * frac(wy, leg_lo, leg_hi) ** 1.3
        elif part == "body":
            f = frac(wy, body_lo, body_hi)
            r = 0.18 + 0.08 * f if ny < -0.5 else 0.28 + 0.56 * f + (0.06 if ny > 0.5 else 0.0)
        elif part == "head":
            # the snout and chin it pushes into the mud first, the forehead last
            r = 0.30 + 0.32 * frac(wy, head_ylo, head_yhi) + 0.22 * frac(wz, head_zlo, head_zhi)
            if ny < -0.5:
                r -= 0.08
        elif part == "ear":
            r = 0.86
        elif part == "mane":
            r = 0.62 + 0.22 * frac(wy, mane_lo, mane_hi)
        else:  # the tail: its tuft swished through the mud first
            r = 0.74 - 0.22 * frac(wz, tail_zlo, tail_zhi)
        if thrown:
            lo, hi = {"leg": (leg_lo, leg_hi), "head": (head_ylo, head_yhi), "ear": span_of["ear"]}.get(part, (body_lo, body_hi))
            r = _thrown(part, bone, frac(wy, lo, hi), ny)
        r += (_fbm3(wx / 3.4 / big, wy / 3.0 / big, wz / 3.4 / big, seed + 301) - 0.5) * 0.9      # blotches
        r += (_noise3(wx / 0.55, wy / 0.55, wz / 0.55, seed + 307) - 0.5) * 0.12  # a ragged edge
        if abs(ny) < 0.5 and part in ("body", "leg", "head"):
            run = _noise3(wx / 1.1 / big, wy / 7.0 / big, wz / 1.1 / big, seed + 311)             # runs down the sides
            if run > 0.58:
                r -= (run - 0.58) / 0.42 * 0.18
        key = (px, py)
        if key in rank and rank[key] <= r:
            continue
        rank[key] = r
        if part == "mane":
            lum = 196 + (_noise3(wx / 0.8, wy / 0.8, wz / 0.8, seed + 313) - 0.5) * 50
        else:
            plate, crack = _plates(wx, wy, wz, seed + 317)
            lum = 156 if crack < CRACK else 214 + (plate - 0.5) * 34
            if crack >= CRACK and ny > -0.1 and _hash3(px, py, 0, seed + 401) > 0.9:
                lum = 255                                                       # a glint
        if ny < -0.5:
            lum *= 0.9
        shade[key] = int(max(0, min(255, round(lum))))
    return rank, shade, s


def generate_steps(model_name: str, out_dir: Path | None = None, game: bool = False, thrown: bool = False) -> list[Path]:
    """Generate `<model>_mud_1.png` to `<model>_mud_7.png` (see the step masks' note above) and return their paths."""
    rank, shade, s = _step_ranks(model_name, thrown)
    base, (iw, ih) = s["base"], s["size"]
    target_dir = (base / "textures/entity") if game else (out_dir or (mod_paths.PROJECT / "references/mud_preview"))
    target_dir.mkdir(parents=True, exist_ok=True)
    paths = []
    for step, top in enumerate(STEP_TOPS, start=1):
        img = Image.new("RGBA", (iw, ih), (0, 0, 0, 0))
        pix = img.load()
        for key, r in rank.items():
            if r <= top:
                pix[key] = (shade[key],) * 3 + (255,)
            elif r <= top + SMEAR:
                pix[key] = (shade[key],) * 3 + (SMEAR_ALPHA,)
        path = target_dir / f"{model_name}_mud_{step}.png"
        img.save(path)
        paths.append(path)
    return paths


def main():
    ap = argparse.ArgumentParser(description="Auto-generate 3D-projected mud coat masks for animal models.")
    ap.add_argument("models", nargs="*", help="Model names (e.g. hippo crocodile bullfrog otter)")
    ap.add_argument("--all", action="store_true", help="Generate masks for all savanna animal models")
    ap.add_argument("--game", action="store_true", help="Write directly into mod textures/entity/ instead of references/mud_preview/")
    ap.add_argument("--steps", action="store_true", help="The step masks (<model>_mud_1 to _7) in place of the low and full ones")
    ap.add_argument("--thrown", action="store_true", help="With --steps: mud thrown over the back, so from the top down (the elephants)")
    args = ap.parse_args()
    names = args.models
    if args.all and not names:
        names = [
            "hippo", "crocodile", "crocodile_teen", "bullfrog", "monitor", "otter",
            "crab", "crab_male", "crab_female", "crab_berried",
        ]
    if not names:
        names = ["hippo", "crocodile", "bullfrog", "otter"]
    for name in names:
        if args.steps:
            for p in generate_steps(name, game=args.game, thrown=args.thrown):
                print(f"generated {p.relative_to(mod_paths.PROJECT)}")
            continue
        low_p, full_p = generate_masks(name, game=args.game)
        print(f"generated {low_p.relative_to(mod_paths.PROJECT)} & {full_p.relative_to(mod_paths.PROJECT)}")


if __name__ == "__main__":
    main()
