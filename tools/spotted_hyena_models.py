"""African Spotted Hyena (Crocuta crocuta) — Approved Classic Blocky Voxel Rig & 3 High-Contrast Coats.

Built for antcolonies:spotted_hyena (savanna / Bleached Deadwood Flats, 'upright_four_legs' family):
  - Native 1:1 Minecraft/GeckoLib scale: MODEL_SCALE = 1.0 (16.0 model px = 1.0 block)
  - Bounds: ~0.54 W x 1.46 H (to ear tips; ~1.14b shoulders) x 2.02 L blocks, exact minY = 0.000, 0 face clashes
  - Exact port of the user-approved lean Classic Blocky Spotted Hyena (matched front & hind leg heights,
    sloping predator spine, continuous 11-tuft backward-swept dorsal mane, sculpted pale-rimmed ears,
    white-glint eyes, hinged crimson fanged jaw, dark charcoal muzzle & socks, bushy dark-tipped tail)
  - 3 Shared-Geo 100% Opaque RGB Coats (bold, high-contrast real-life Crocuta crocuta spotting):
      * spotted_hyena.png      (Savuti Ochre — sunlit sandy-gold w/ bold espresso-black blotches & ginger mane)
      * spotted_hyena_ash.png  (Etosha Ash — pale arid-flats silver-buff w/ stark jet-black spots & smoky mane)
      * spotted_hyena_cub.png  (Dark Chocolate Cub — authentic dark espresso young hyena coat for clan breeding)
"""
import base64
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, shade, mix, paint_faces, png, geo,
    write_assets, face_clashes, hash3, fur_grain, smooth, world_point,
)

MODEL_SCALE = 1.00
S = 0.85          # Converts approved simulation units -> exact savanna block scale (1.46 H x 2.02 L blocks)
BACK_TILT = 7.0   # degrees the back falls toward the tail
BACK_FALL = math.tan(math.radians(BACK_TILT))
# The back bends at these joints like a hose, and the mane bends with it (tools/soft_joints.py): the length each bend takes (px), and what rides on what
SOFT = {"chest": 1.6, "hips": 2.4, "neck": 1.7}
RIDES = {"mane_neck": "neck", "mane_chest": "chest", "mane_back": "hips"}
BACK_Y = 17.16    # px, the back line over the model's middle (z = 0)
TEXELS = 3.0      # Crisp 3 texels/px -> clean 512x256 / 512x512 solid RGB pixel-art atlas
COAT_LOOKS = ("savuti", "ash", "cub")

WORKSHOP_PARTS = {
    "head":       ["neck", "head", "carry", "jaw", "ear_l", "ear_r", "mane_neck"],
    "torso":      ["body", "chest", "hips", "mane_chest", "mane_back"],
    "tail":       ["tail_1", "tail_2", "tail_3"],
    "front_legs": ["leg_fl_1", "leg_fl_2", "leg_fl_paw", "leg_fr_1", "leg_fr_2", "leg_fr_paw"],
    "hind_legs":  ["leg_bl_1", "leg_bl_2", "leg_bl_paw", "leg_br_1", "leg_br_2", "leg_br_paw"],
}


ROOTED = 1.5      # px a tuft of the mane is rooted in the back


def _WITHERS(z):
    """How far the shoulders and the neck stand over the back line there (px)."""
    return 0.75 * smooth((-2.0 - z) / 4.0)


def _sbox(piv_world, local_center, size, part, rot_deg=(0.0, 0.0, 0.0)):
    """Build a GeckoLib cube from simulation-space local center & size (auto-converts +Z forward -> -Z forward)."""
    cx = piv_world[0] + local_center[0] * S
    cy = piv_world[1] + local_center[1] * S
    cz = piv_world[2] - local_center[2] * S
    hx = size[0] * S * 0.5
    hy = size[1] * S * 0.5
    hz = size[2] * S * 0.5
    lo = [cx - hx, cy - hy, cz - hz]
    hi = [cx + hx, cy + hy, cz + hz]
    rx, ry, rz = rot_deg
    # GeckoLib euler sign match: rx identical, ry & rz negated
    grot = [rx, -ry, -rz]
    if any(abs(r) > 1e-5 for r in grot):
        return rot_cube(lo, hi, part, rotation=grot, pivot=[cx, cy, cz])
    return cube(lo, hi, part)


def build_bones():
    """Construct the exact 28-bone Spotted Hyena hierarchy (0 face clashes, minY = 0.000)."""
    # Compute exact world pivots (converted from approved simulation units * S, z negated)
    piv = {}

    def set_piv(name, parent, sim_rel):
        if parent is None:
            piv[name] = [sim_rel[0] * S, sim_rel[1] * S, -sim_rel[2] * S]
        else:
            p = piv[parent]
            piv[name] = [p[0] + sim_rel[0] * S, p[1] + sim_rel[1] * S, p[2] - sim_rel[2] * S]

    set_piv("root",  None,    (0.0, 0.0, 0.0))
    set_piv("body",  "root",  (0.0, 16.2, -0.5))
    set_piv("chest", "body",  (0.0, 0.1, 5.2))
    set_piv("hips",  "body",  (0.0, -0.3, -6.0))

    set_piv("neck",  "chest", (0.0, 1.5, 3.8))
    set_piv("head",  "neck",  (0.0, 1.9, 5.4))
    set_piv("carry", "head",  (0.0, -1.2, 5.6))   # Mouth carry socket (bones / meat!)
    set_piv("jaw",   "head",  (0.0, -1.45, 2.3))
    set_piv("ear_l", "head",  (2.8, 3.3, -0.3))
    set_piv("ear_r", "head",  (-2.8, 3.3, -0.3))

    set_piv("mane_neck",  "neck",  (0.0, 3.1, 0.8))
    set_piv("mane_chest", "chest", (0.0, 5.2, 0.2))
    set_piv("mane_back",  "hips",  (0.0, 4.0, 2.0))

    set_piv("tail_1", "hips",   (0.0, 1.2, -4.6))
    set_piv("tail_2", "tail_1", (0.0, -3.7, -2.0))
    set_piv("tail_3", "tail_2", (0.0, -3.7, -1.4))

    # Forelegs (shortened & matched to hindleg height, exact paw bottom y = 0.000!)
    for tag, sx in (("fl", 1.0), ("fr", -1.0)):
        set_piv(f"leg_{tag}_1",   "chest",        (sx * 3.2, -2.7, 1.5))
        set_piv(f"leg_{tag}_2",   f"leg_{tag}_1", (0.0, -6.0, -0.5))
        set_piv(f"leg_{tag}_paw", f"leg_{tag}_2", (0.0, -6.0, -0.2))

    # Hindlegs (lean Z-angled rear hocks, exact paw bottom y = 0.000!)
    for tag, sx in (("bl", 1.0), ("br", -1.0)):
        set_piv(f"leg_{tag}_1",   "hips",         (sx * 3.0, -1.7, -1.8))
        set_piv(f"leg_{tag}_2",   f"leg_{tag}_1", (0.0, -6.2, -1.9))
        set_piv(f"leg_{tag}_paw", f"leg_{tag}_2", (0.0, -6.4, 0.8))

    bones_map = {}

    def mk_bone(name, parent, cubes=None):
        b = {
            "name": name,
            "pivot": [round(v, 3) for v in piv[name]],
            "cubes": cubes if cubes is not None else [],
        }
        if parent is not None:
            b["parent"] = parent
        bones_map[name] = b
        return b

    # 1 to 3. The trunk: chest, waist and rump under one straight back line (24 December 2026: each box had a slope of its own, so the back and the
    # belly went in steps, and sky showed under the mane). The back falls BACK_FALL px a px toward the tail; each box hangs from that line.
    def trunk(owner, z, high, wide, long, part, drop=0.0, tilt=BACK_TILT):
        """A box in px whose top lies on the back line (drop px under it) at its middle z."""
        c = math.cos(math.radians(tilt))
        y = BACK_Y - BACK_FALL * z - drop - high / 2 / c
        q = piv[owner]
        return _sbox(q, (0.0, (y - q[1]) / S, -(z - q[2]) / S), (wide / S, high / S, long / S), part, (-tilt, 0.0, 0.0))

    mk_bone("root", None, [])
    mk_bone("body", "root", [
        trunk("body", 0.80, 6.05, 6.85, 7.60, "flank", drop=0.04),                # (each a hair under the one before it: two tops in one plane flicker)
        trunk("body", 0.65, 1.50, 6.72, 7.90, "flank", drop=5.24, tilt=-2.0),     # the belly line, level where the boxes above it slant
    ])
    mk_bone("chest", "body", [
        trunk("chest", -4.35, 6.70, 6.92, 7.20, "shoulder"),
        trunk("chest", -4.75, 1.20, 6.86, 6.30, "shoulder", drop=-0.42, tilt=14.0),   # the withers, run out into the back
        trunk("chest", -4.25, 1.50, 6.80, 6.60, "shoulder", drop=5.92, tilt=0.5),     # the breast, level too
    ])
    mk_bone("hips", "body", [
        trunk("hips", 6.05, 5.50, 6.78, 7.10, "flank", drop=0.08),
        trunk("hips", 9.20, 4.42, 5.10, 2.55, "flank", drop=0.55, tilt=16.0),
    ])

    # 4. Forward-Projecting Muscular Neck
    mk_bone("neck", "chest", [
        _sbox(piv["neck"], (0.0, 0.9, 2.2), (5.8, 6.0, 7.6), "neck", (-16.0, 0.0, 0.0)),
        _sbox(piv["neck"], (0.0, 0.45, 0.9), (7.0, 6.6, 3.3), "neck", (-14.0, 0.0, 0.0)),      # its thick base, between the neck's width and the chest's
        _sbox(piv["neck"], (0.0, -1.8, 2.5), (4.86, 1.5, 5.36), "neck", (-8.0, 0.0, 0.0)),
    ])

    # 5. Angular Blocky Head, White-Glint Eyes, Dark Charcoal Snout & Sharp Upper Fangs
    mk_bone("head", "neck", [
        _sbox(piv["head"], (0.0, 0.60, 0.40), (6.8, 6.0, 6.0), "head"),
        _sbox(piv["head"], (0.0, 3.65, 0.00), (5.36, 1.0, 4.76), "head_crown", (4.0, 0.0, 0.0)),
        # Dark charcoal upper muzzle + bridge + black nose pad
        _sbox(piv["head"], (0.0, -0.45, 4.90), (3.9, 2.8, 4.8), "muzzle", (4.0, 0.0, 0.0)),
        _sbox(piv["head"], (0.0, 1.10, 4.00), (2.96, 1.1, 3.76), "muzzle", (14.0, 0.0, 0.0)),
        _sbox(piv["head"], (0.0, 0.15, 7.34), (2.5, 1.55, 0.94), "nose"),
        # Deep crimson upper palate & inner throat cavity (zero gaps when roaring!)
        _sbox(piv["head"], (0.0, -1.45, 3.80), (2.88, 0.94, 3.36), "mouth"),
        _sbox(piv["head"], (0.0, -1.65, 2.81), (2.98, 1.88, 1.06), "mouth"),     # (ends where the jaw does: behind it, it showed red under a shut mouth)
        # Crisp white upper canine fangs + incisors + premolars
        _sbox(piv["head"], (1.16, -2.25, 6.10), (0.50, 1.18, 0.50), "fang", (5.0, 0.0, 0.0)),
        _sbox(piv["head"], (-1.16, -2.25, 6.10), (0.50, 1.18, 0.50), "fang", (5.0, 0.0, 0.0)),
        _sbox(piv["head"], (0.0, -1.88, 6.46), (1.64, 0.50, 0.36), "fang"),
        _sbox(piv["head"], (1.24, -1.88, 4.75), (0.34, 0.56, 1.24), "fang"),
        _sbox(piv["head"], (-1.24, -1.88, 4.75), (0.34, 0.56, 1.24), "fang"),
    ])

    mk_bone("carry", "head", [])

    # 6. Hinged Lower Jaw, Pink Tongue & Lower Fangs
    mk_bone("jaw", "head", [
        _sbox(piv["jaw"], (0.0, -0.78, 2.20), (3.45, 1.35, 4.40), "jaw"),
        _sbox(piv["jaw"], (0.0, -1.42, 1.60), (2.84, 0.64, 2.86), "muzzle"),
        _sbox(piv["jaw"], (0.0, 0.02, 2.30), (1.90, 0.52, 2.86), "tongue", (-4.0, 0.0, 0.0)),
        _sbox(piv["jaw"], (1.00, 0.36, 3.65), (0.48, 1.02, 0.48), "fang", (-8.0, 0.0, 0.0)),
        _sbox(piv["jaw"], (-1.00, 0.36, 3.65), (0.48, 1.02, 0.48), "fang", (-8.0, 0.0, 0.0)),
        _sbox(piv["jaw"], (0.0, 0.14, 3.92), (1.38, 0.44, 0.32), "fang"),
        _sbox(piv["jaw"], (1.08, 0.14, 2.40), (0.32, 0.50, 1.04), "fang"),
        _sbox(piv["jaw"], (-1.08, 0.14, 2.40), (0.32, 0.50, 1.04), "fang"),
    ])

    # 7. Crisp Rounded Hyena Ears (pale cream rim + dark recessed inner bowl)
    for tag, sx in (("l", 1.0), ("r", -1.0)):
        mk_bone(f"ear_{tag}", "head", [
            _sbox(piv[f"ear_{tag}"], (sx * 0.38, 1.85, 0.00), (2.60, 3.50, 0.95), "ear", (6.0, sx * 12.0, -sx * 12.0)),
            _sbox(piv[f"ear_{tag}"], (sx * 0.70, 3.70, 0.08), (1.74, 1.04, 0.80), "ear_tip", (8.0, sx * 12.0, -sx * 12.0)),
            _sbox(piv[f"ear_{tag}"], (sx * 1.66, 1.65, 0.10), (0.54, 2.38, 0.82), "ear_rim", (6.0, sx * 14.0, -sx * 12.0)),
        ])

    # 8. The mane: 11 tufts swept back, each rooted in the back, slightly varied in width (0 clashes)
    def tuft(owner, z, tip, wide, long, lean, under=0.0):
        """A tuft whose root sits ROOTED px under the back line at z and whose blunt tip stands tip px over it (px along its own lean). It reaches
        under px farther back, inside the next one: where the back bends down hard, there is fur behind the fur, not sky."""
        k = math.radians(lean)
        top = BACK_Y - BACK_FALL * z + _WITHERS(z)
        high = tip + ROOTED
        mid = (tip - ROOTED) / 2
        q = piv[owner]
        y, zz = top + mid * math.cos(k) - under / 2 * math.sin(k), z + mid * math.sin(k) + under / 2 * math.cos(k)
        long += under
        return _sbox(q, (0.0, (y - q[1]) / S, -(zz - q[2]) / S), (wide / S, high / S, long / S), "mane", (-lean, 0.0, 0.0))

    mk_bone("mane_neck", "neck", [
        tuft("mane_neck", -10.35, 1.85, 1.700, 1.955, 26.0, under=1.6),
        tuft("mane_neck", -8.75, 2.35, 1.853, 2.125, 28.0, under=1.8),
        tuft("mane_neck", -7.05, 2.75, 1.955, 2.295, 30.0, under=1.8),
    ])
    mk_bone("mane_chest", "chest", [
        tuft("mane_chest", -5.45, 3.00, 2.023, 2.295, 30.0, under=1.2),
        tuft("mane_chest", -3.75, 3.05, 2.057, 2.380, 32.0, under=0.8),
        tuft("mane_chest", -1.95, 2.90, 1.972, 2.380, 34.0, under=0.6),
        tuft("mane_chest", -0.10, 2.65, 1.870, 2.295, 36.0, under=1.0),
    ])
    mk_bone("mane_back", "hips", [
        tuft("mane_back", 1.70, 2.35, 1.785, 2.210, 36.0, under=1.0),
        tuft("mane_back", 3.55, 2.00, 1.683, 2.125, 38.0, under=0.8),
        tuft("mane_back", 5.35, 1.60, 1.530, 2.040, 40.0, under=0.8),
        tuft("mane_back", 7.05, 1.15, 1.360, 1.870, 42.0),
    ])

    # 9. Slender Bushy 3-Segment Drooping Tail (ginger base -> dark charcoal brush tip)
    mk_bone("tail_1", "hips", [
        _sbox(piv["tail_1"], (0.0, -1.8, -0.95), (2.50, 4.5, 2.50), "tail_base", (26.0, 0.0, 0.0)),
        _sbox(piv["tail_1"], (0.0, -0.8, -0.12), (1.96, 1.9, 1.96), "mane",      (22.0, 0.0, 0.0)),
    ])
    mk_bone("tail_2", "tail_1", [
        _sbox(piv["tail_2"], (0.0, -1.8, -0.70), (2.60, 4.4, 2.60), "tail_mid", (18.0, 0.0, 0.0)),
        _sbox(piv["tail_2"], (0.0, -1.1, -1.45), (1.88, 2.9, 1.40), "tail_tip", (20.0, 0.0, 0.0)),
    ])
    mk_bone("tail_3", "tail_2", [
        _sbox(piv["tail_3"], (0.0, -1.6, -0.40), (2.10, 3.8, 2.10), "tail_tip", (12.0, 0.0, 0.0)),
        _sbox(piv["tail_3"], (0.0, -3.4, -0.60), (1.38, 1.7, 1.38), "tail_tip", (10.0, 0.0, 0.0)),
    ])

    # 10. Forelegs (matched to hindleg height, paws flush at y = 0.000)
    for tag in ("fl", "fr"):
        mk_bone(f"leg_{tag}_1", "chest", [
            _sbox(piv[f"leg_{tag}_1"], (0.0, -2.9, -0.25), (2.95, 6.4, 3.20), "leg_upper", (5.0, 0.0, 0.0)),
        ])
        mk_bone(f"leg_{tag}_2", f"leg_{tag}_1", [
            _sbox(piv[f"leg_{tag}_2"], (0.0, -3.0, -0.10), (2.40, 6.4, 2.55), "leg_sock", (2.0, 0.0, 0.0)),
        ])
        mk_bone(f"leg_{tag}_paw", f"leg_{tag}_2", [
            _sbox(piv[f"leg_{tag}_paw"], (0.0, -0.80, 0.55), (2.70, 1.60, 3.50), "paw"),
            _sbox(piv[f"leg_{tag}_paw"], (0.0, -0.98, 2.28), (2.36, 1.12, 0.80), "paw"),
        ])

    # 11. Hindlegs (lean Z-angled rear hocks, paws flush at y = 0.000)
    for tag in ("bl", "br"):
        mk_bone(f"leg_{tag}_1", "hips", [
            _sbox(piv[f"leg_{tag}_1"], (0.0, -3.0, -0.90), (2.95, 7.0, 4.00), "leg_upper", (16.0, 0.0, 0.0)),
        ])
        mk_bone(f"leg_{tag}_2", f"leg_{tag}_1", [
            _sbox(piv[f"leg_{tag}_2"], (0.0, -3.2, 0.40), (2.30, 6.9, 2.55), "leg_sock", (-6.0, 0.0, 0.0)),
            _sbox(piv[f"leg_{tag}_2"], (0.0, -0.4, -0.82), (2.02, 2.0, 1.44), "leg_sock", (8.0, 0.0, 0.0)),
        ])
        mk_bone(f"leg_{tag}_paw", f"leg_{tag}_2", [
            _sbox(piv[f"leg_{tag}_paw"], (0.0, -0.80, 0.50), (2.60, 1.60, 3.30), "paw"),
            _sbox(piv[f"leg_{tag}_paw"], (0.0, -0.98, 2.12), (2.26, 1.12, 0.76), "paw"),
        ])

    return list(bones_map.values())


def compute_bounds(bones):
    mn = [1e9, 1e9, 1e9]
    mx = [-1e9, -1e9, -1e9]
    n_cubes = 0
    for b in bones:
        for c in b.get("cubes", []):
            n_cubes += 1
            o, s = c["origin"], c["size"]
            for ix in (0, 1):
                for iy in (0, 1):
                    for iz in (0, 1):
                        px, py, pz = world_point(c, o[0] + ix * s[0], o[1] + iy * s[1], o[2] + iz * s[2])
                        mn[0], mx[0] = min(mn[0], px), max(mx[0], px)
                        mn[1], mx[1] = min(mn[1], py), max(mx[1], py)
                        mn[2], mx[2] = min(mn[2], pz), max(mx[2], pz)
    return n_cubes, mn, mx


# ==============================================================================
# HIGH-CONTRAST REAL SPOTTED HYENA PAINTERS (SAVUTI OCHRE, ETOSHA ASH & CUB)
# ==============================================================================
def _hex(h):
    v = int(h.lstrip("#"), 16)
    return float((v >> 16) & 255), float((v >> 8) & 255), float(v & 255)


PALETTES = {
    "savuti": {
        "tan_light":   _hex("#E4BF84"),
        "tan_mid":     _hex("#D5A866"),
        "tan_warm":    _hex("#C28F4C"),
        "tan_deep":    _hex("#A3723A"),
        "belly":       _hex("#F0DFBD"),
        "spot_dark":   _hex("#1D140F"),
        "spot_mid":    _hex("#2E2017"),
        "spot_rim":    _hex("#4C3827"),
        "mane_tip":    _hex("#E69B4A"),
        "mane_mid":    _hex("#C87028"),
        "mane_root":   _hex("#542C12"),
        "char_light":  _hex("#4B3D34"),
        "char_mid":    _hex("#302621"),
        "char_dark":   _hex("#201916"),
        "char_black":  _hex("#14100E"),
        "ear_rim":     _hex("#ECDCB8"),
        "ear_inner":   _hex("#231A16"),
        "ear_inner_hi": _hex("#3A2C24"),
        "spot_strength": 1.0,
    },
    "ash": {
        "tan_light":   _hex("#DBD2C0"),
        "tan_mid":     _hex("#C8BCA6"),
        "tan_warm":    _hex("#B4A68F"),
        "tan_deep":    _hex("#928470"),
        "belly":       _hex("#ECE6D8"),
        "spot_dark":   _hex("#151312"),
        "spot_mid":    _hex("#272320"),
        "spot_rim":    _hex("#48413A"),
        "mane_tip":    _hex("#B6A792"),
        "mane_mid":    _hex("#837464"),
        "mane_root":   _hex("#302A25"),
        "char_light":  _hex("#45403B"),
        "char_mid":    _hex("#2B2724"),
        "char_dark":   _hex("#1C1918"),
        "char_black":  _hex("#110F0E"),
        "ear_rim":     _hex("#E8E1D3"),
        "ear_inner":   _hex("#1E1B19"),
        "ear_inner_hi": _hex("#342F2B"),
        "spot_strength": 1.0,
    },
    "cub": {
        # Authentic newborn/young Spotted Hyena cub: velvety dark espresso-chocolate w/ faint emerging spots!
        "tan_light":   _hex("#3E2E24"),
        "tan_mid":     _hex("#31241C"),
        "tan_warm":    _hex("#281D17"),
        "tan_deep":    _hex("#201712"),
        "belly":       _hex("#49372B"),
        "spot_dark":   _hex("#150F0C"),
        "spot_mid":    _hex("#1E1612"),
        "spot_rim":    _hex("#2B201A"),
        "mane_tip":    _hex("#533D2E"),
        "mane_mid":    _hex("#38281E"),
        "mane_root":   _hex("#1E1510"),
        "char_light":  _hex("#2C221D"),
        "char_mid":    _hex("#201815"),
        "char_dark":   _hex("#171210"),
        "char_black":  _hex("#100C0B"),
        "ear_rim":     _hex("#564133"),
        "ear_inner":   _hex("#191310"),
        "ear_inner_hi": _hex("#29201B"),
        "spot_strength": 0.48,
    },
}

CRIMSON    = _hex("#8D272B")
CRIMSON_DK = _hex("#571519")
TONGUE     = _hex("#D05E64")
TONGUE_HI  = _hex("#E07A80")
IVORY      = _hex("#F8F4EC")
IVORY_SH   = _hex("#DDD5C4")
EYE_BLACK  = _hex("#0E0B0A")
EYE_WHITE  = _hex("#FAF8F2")


def _cell_spot(u, v, cell_u, cell_v, r_min, r_max, seed=0.0, keep_prob=0.88, oval_v=1.12):
    """Crisp, well-spaced organic Spotted Hyena blotch evaluator (jittered Voronoi-cell blotches)."""
    iu = math.floor(u / cell_u)
    iv = math.floor(v / cell_v)
    best = 0.0
    for du in (-1, 0, 1):
        for dv in (-1, 0, 1):
            cu, cv = int(iu + du), int(iv + dv)
            sd = int(seed)
            if hash3(cu + sd, cv * 3 - sd, sd * 7 + 13) > keep_prob:
                continue
            jx = 0.20 + 0.60 * hash3(cu * 2 + sd, cv * 5 + 3, 17 + sd)
            jy = 0.20 + 0.60 * hash3(cu * 7 + 1, cv * 3 + sd, 53 + sd)
            cx = (cu + jx) * cell_u
            cy = (cv + jy) * cell_v
            rad = r_min + (r_max - r_min) * hash3(cu * 11, cv * 13, 91 + sd)
            # Slight organic squarish-oval hyena blotch distortion
            dx = (u - cx)
            dy = (v - cy) / oval_v
            ang = math.atan2(dy, dx)
            wob = 1.0 + 0.14 * math.sin(ang * 2.0 + seed + cu) + 0.09 * math.cos(ang * 3.0 - cv)
            d = math.hypot(dx, dy) / (rad * wob)
            if d < 1.0:
                val = smooth(1.0 - d)
                if val > best:
                    best = val
    return best


def _make_hyena_painter(look):
    P = PALETTES[look]
    seed_off = 0.0 if look == "savuti" else (31.0 if look == "ash" else 67.0)

    def colour(c, face, x, y, z):
        part = c.get("_part", "flank")
        # Subtle crisp fur grain (kept gentle so bold dark spots pop cleanly!)
        grain = (fur_grain(x * 1.5, y * 1.5, z * 1.5) - 0.5) * 0.10
        fine = (hash3(math.floor(x * 3.0), math.floor(y * 3.0), math.floor(z * 3.0)) - 0.5) * 0.05

        # Face-angle directional shading hint
        ao = 1.04 if face == "up" else (0.86 if face == "down" else 0.99)

        # --- SPECIAL ANATOMICAL PARTS ---
        if part == "fang":
            t = smooth((15.5 - y) / 1.5)
            return shade(mix(IVORY, IVORY_SH, t * 0.45), ao)

        if part == "mouth":
            t = smooth((16.5 - y) / 2.2)
            return shade(mix(CRIMSON, CRIMSON_DK, t), ao + fine)

        if part == "tongue":
            groove = 0.25 if abs(x) < 0.22 else 0.0
            col = mix(TONGUE_HI, TONGUE, smooth((z + 17.5) / 3.0))
            return shade(mix(col, CRIMSON, groove), ao + fine)

        if part == "nose":
            # Crisp nostrils on north (front) face
            if face == "north" and 16.4 <= y <= 17.25 and (0.28 <= abs(x) <= 0.72):
                return (10.0, 9.0, 9.0)
            t = smooth((17.5 - y) / 1.4)
            col = mix(P["char_mid"], P["char_black"], t)
            return shade(col, ao + fine)

        if part in ("muzzle", "jaw"):
            if part == "jaw" and face == "up":
                return shade(CRIMSON, 0.92 + fine)
            # Deep charcoal-brown carnivore muzzle mask
            t = smooth((-z - 13.5) / 5.5)
            col = mix(P["char_light"], P["char_dark"], 0.35 + 0.55 * t)
            if y < 15.8 and hash3(math.floor(x * 4), math.floor(y * 4), math.floor(z * 4)) < 0.09:
                col = P["char_black"]  # subtle whisker pores
            return shade(col, ao + grain * 0.7 + fine)

        if part in ("ear", "ear_tip", "ear_rim"):
            # Crisp pale-cream outer rim framing recessed dark-charcoal inner ear bowl on front (north) face!
            if face == "north":
                o, sz = c["origin"], c["size"]
                # Normalized local u, v inside ear box
                u = (x - o[0]) / max(0.01, sz[0])
                v = (y - o[1]) / max(0.01, sz[1])
                if part == "ear":
                    in_bowl = (0.18 <= u <= 0.82) and (0.14 <= v <= 0.86)
                    if in_bowl:
                        col = mix(P["ear_inner_hi"], P["ear_inner"], smooth(1.0 - v))
                        if v < 0.28 and (u < 0.36 or u > 0.64):
                            col = P["tan_mid"]  # inner ear hair tufts
                    else:
                        col = P["ear_rim"]
                elif part == "ear_tip":
                    col = P["ear_rim"] if v > 0.45 else P["ear_inner_hi"]
                else:
                    col = P["ear_rim"]
                return shade(col, ao + grain * 0.6 + fine)
            # Warm tan ear back darkening subtly toward upper tip
            t = smooth((y - 19.5) / 3.8)
            col = mix(P["tan_mid"], P["char_mid"], 0.12 + 0.32 * t)
            return shade(col, ao + grain + fine)

        if part == "mane":
            # Sunlit fiery ginger-ochre (Savuti) or smoky taupe-silver (Ash) tips -> dark root base!
            # Local spine crest height rises slightly from rump (+Z) to chest (-Z)
            spine_y = 17.5 + smooth((6.0 - z) / 14.0) * 2.2
            h_frac = smooth((y - spine_y) / 3.4)
            col = mix(P["mane_root"], P["mane_mid"], smooth(h_frac * 1.4))
            if h_frac > 0.42:
                col = mix(col, P["mane_tip"], smooth((h_frac - 0.42) / 0.58))
            streak = 0.06 if (math.floor(z * 2.4) % 2 == 0) else -0.05
            return shade(col, ao + grain + streak + fine)

        if part in ("tail_base", "tail_mid", "tail_tip"):
            if part == "tail_tip":
                t = smooth((9.5 - y) / 5.0)
                return shade(mix(P["char_mid"], P["char_black"], t), ao + grain + fine)
            t = smooth((15.0 - y) / 7.5)
            col = mix(P["mane_mid"], P["spot_rim"], smooth(t * 1.3))
            if t > 0.45:
                col = mix(col, P["char_dark"], smooth((t - 0.45) / 0.55))
            return shade(col, ao + grain + fine)

        if part == "paw":
            t = smooth((1.4 - y) / 1.4)
            col = mix(P["char_mid"], P["char_black"], 0.35 + 0.55 * t)
            # Subtle toe-divider shadow lines on front of paw
            if face == "north" and y < 0.75:
                lx = abs(abs(x) - 2.65)
                if 0.25 <= lx <= 0.45:
                    col = P["char_black"]
            return shade(col, ao + fine)

        # --- HEAD FRONT FACE (CRISP BLACK EYES + BRIGHT 1PX WHITE INNER-TOP GLINTS!) ---
        if part in ("head", "head_crown"):
            if part == "head" and face == "north":
                o, sz = c["origin"], c["size"]
                u = (x - o[0]) / max(0.01, sz[0])   # 0 (right) .. 1 (left)
                v = (y - o[1]) / max(0.01, sz[1])   # 0 (bottom) .. 1 (top)
                col = mix(P["tan_mid"], P["tan_light"], smooth(v))
                # Subtle darker forehead center line & dark cheek-to-muzzle bridge
                if v > 0.62 and 0.38 <= u <= 0.62:
                    col = mix(col, P["tan_deep"], 0.34)
                if v < 0.42 and 0.25 <= u <= 0.75:
                    col = mix(col, P["char_mid"], 0.52)
                # Left eye (u in 0.72..0.91) & right eye (u in 0.09..0.28), v in 0.52..0.72
                in_r_eye = (0.08 <= u <= 0.27) and (0.52 <= v <= 0.72)
                in_l_eye = (0.73 <= u <= 0.92) and (0.52 <= v <= 0.72)
                if in_r_eye or in_l_eye:
                    col = EYE_BLACK
                    # Bright crisp white specular glint on inner-top corner of each eye!
                    if (0.20 <= u <= 0.27 and 0.64 <= v <= 0.72) or (0.73 <= u <= 0.80 and 0.64 <= v <= 0.72):
                        col = EYE_WHITE
                    elif v < 0.57:
                        col = P["char_dark"]
                elif (0.72 <= v <= 0.78) and ((0.08 <= u <= 0.27) or (0.73 <= u <= 0.92)):
                    col = mix(P["tan_deep"], P["char_mid"], 0.45)  # brow accent
                return shade(col, ao + grain * 0.5 + fine)

            # Head sides & crown: clean warm fur with subtle jaw/cheek spots
            col = mix(P["tan_mid"], P["tan_light"], smooth((y - 14.5) / 5.0))
            if part == "head" and y < 17.5 and z > -13.0:
                sp = _cell_spot(z, y, 2.0, 2.0, 0.42, 0.62, seed=19.0 + seed_off, keep_prob=0.55)
                if sp > 0.15:
                    col = mix(col, P["spot_mid"], min(1.0, sp * 0.85 * P["spot_strength"]))
            return shade(col, ao + grain + fine)

        # --- MAIN BODY, SHOULDERS, NECK & LEGS (BOLD HIGH-CONTRAST SPOTTED HYENA COAT!) ---
        # Vertical gradient from sunlit dorsal tan -> warm flank -> creamy underbelly
        if part == "belly":
            base = mix(P["belly"], P["tan_mid"], smooth((y - 10.5) / 3.5) * 0.45)
        elif part == "leg_sock":
            # Smooth transition from spotted upper shin into dark charcoal-brown sock
            sock_t = smooth((6.0 - y) / 4.2)
            base = mix(P["tan_warm"], P["char_dark"], sock_t)
        elif part == "leg_upper":
            base = mix(P["tan_warm"], P["tan_light"], smooth((y - 6.0) / 7.0))
        elif part == "neck":
            base = mix(P["tan_deep"], P["tan_light"], smooth((y - 13.0) / 6.0))
        else:
            # Flank / shoulder
            y_frac = smooth((y - 11.5) / 7.5)
            base = mix(P["tan_warm"], P["tan_light"], y_frac)
            if y < 12.2:
                base = mix(base, P["belly"], smooth((12.2 - y) / 1.8) * 0.65)

        # Continuous crisp 2D face-aligned world-space spotting (zero radial pinwheels, bold real hyena blotches!)
        sp = 0.0
        if part in ("flank", "shoulder"):
            if face in ("east", "west"):
                su, sv = z, y
            elif face in ("up", "down"):
                su, sv = z, x
            else:
                su, sv = x, y
            # Bold real Spotted Hyena blotches (large, unmistakable, well-spaced!)
            sp = _cell_spot(su, sv, 2.35, 2.25, 0.64, 0.96, seed=11.0 + seed_off, keep_prob=0.88, oval_v=1.08)
            # Fade spots lightly on lowest belly edge
            if y < 11.8:
                sp *= smooth((y - 10.6) / 1.2)
        elif part == "neck":
            su, sv = (z, y) if face in ("east", "west") else ((z, x) if face in ("up", "down") else (x, y))
            sp = _cell_spot(su, sv, 2.15, 2.05, 0.48, 0.76, seed=27.0 + seed_off, keep_prob=0.80, oval_v=1.14)
        elif part == "leg_upper":
            su, sv = (z, y) if face in ("east", "west") else ((z, x) if face in ("up", "down") else (x, y))
            sp = _cell_spot(su, sv, 2.05, 2.00, 0.52, 0.80, seed=43.0 + seed_off, keep_prob=0.86, oval_v=1.05)
        elif part == "leg_sock":
            if y > 4.2:
                su, sv = (z, y) if face in ("east", "west") else ((z, x) if face in ("up", "down") else (x, y))
                sp = _cell_spot(su, sv, 1.90, 1.85, 0.44, 0.68, seed=59.0 + seed_off, keep_prob=0.78)
                sp *= smooth((y - 4.2) / 2.2)
        elif part == "belly":
            sp = _cell_spot(z, x, 2.8, 2.8, 0.40, 0.60, seed=71.0 + seed_off, keep_prob=0.28) * 0.45

        sp *= P["spot_strength"]
        col = base
        if sp > 0.08:
            # Crisp high-contrast spot edge -> deep espresso/jet core!
            col = mix(col, P["spot_rim"], min(1.0, smooth(sp * 1.45)))
            if sp > 0.30:
                col = mix(col, P["spot_dark"], smooth((sp - 0.30) / 0.45))

        return shade(col, ao + grain + fine)

    return colour


def build_painted_assets(write_files=True, draft=False):
    base_bones = build_bones()
    n_cubes, mn, mx = compute_bounds(base_bones)
    clashes = face_clashes(base_bones)
    assert len(clashes) == 0, f"Spotted hyena has {len(clashes)} face clashes: {clashes[:5]}"
    assert abs(mn[1]) < 0.01, f"Expected minY=0.000, got {mn[1]:.4f}"

    tex_bytes = {}
    uv_bones = None
    tw = th = 0
    for look in COAT_LOOKS:
        painted_bones, rows, w, h = paint_faces(
            base_bones, TEXELS, _make_hyena_painter(look), world_coords=True
        )
        # Fill unused atlas padding with solid opaque base coat (100% opaque RGB PNG, zero alpha halos!)
        bg_c = tuple(int(v) for v in PALETTES[look]["tan_mid"]) + (255,)
        for r in rows:
            for ix in range(w):
                if r[ix][3] == 0:
                    r[ix] = bg_c
        if uv_bones is None:
            uv_bones, tw, th = painted_bones, w, h
        tex_bytes[look] = png(rows)
        print(
            f"Painted [spotted_hyena / {look:6s}] {w}x{h} PNG ({len(tex_bytes[look]):,} bytes) | "
            f"{n_cubes} cubes | {len(uv_bones)} bones | minY={mn[1]:.3f} | 0 clashes"
        )

    bw = round((mx[2] - mn[2]) / 16.0 + 0.5, 2)
    bh = round((mx[1] - mn[1]) / 16.0 + 0.5, 2)
    geo_data = geo("spotted_hyena", uv_bones, tw, th, (bw, bh, [0.0, round(bh * 0.5, 2), 0.0]))

    if write_files:
        write_assets({
            "geo/entity/spotted_hyena.geo.json": geo_data,
            "textures/entity/spotted_hyena.png": tex_bytes["savuti"],
            "textures/entity/spotted_hyena_ash.png": tex_bytes["ash"],
            "textures/entity/spotted_hyena_cub.png": tex_bytes["cub"],
        }, mod="savanna", faces=True, draft=draft)

    bundle = {
        "name": "African Spotted Hyena (Crocuta crocuta)",
        "scale": MODEL_SCALE,
        "cube_count": n_cubes,
        "bone_count": len(uv_bones),
        "clashes": len(clashes),
        "bounds_px": {"min": [round(v, 3) for v in mn], "max": [round(v, 3) for v in mx]},
        "bounds_blocks": {
            "w": round((mx[0] - mn[0]) / 16.0, 2),
            "h": round((mx[1] - mn[1]) / 16.0, 2),
            "l": round((mx[2] - mn[2]) / 16.0, 2),
        },
        "tex_w": tw,
        "tex_h": th,
        "bones": uv_bones,
        "textures": {
            look: "data:image/png;base64," + base64.b64encode(tex_bytes[look]).decode("ascii")
            for look in COAT_LOOKS
        },
        "looks_meta": {
            "savuti": {
                "label": "Savuti Ochre",
                "tag": "Primary Adult Coat · Sunlit Sandy-Gold & Bold Espresso Blotches",
            },
            "ash": {
                "label": "Etosha Ash",
                "tag": "Arid-Flats Variant · Pale Silver-Buff & Stark Jet-Black Spots",
            },
            "cub": {
                "label": "Dark Chocolate Cub",
                "tag": "Young Clan Cub (~0.55x scale) · Velvety Dark Espresso Coat",
            },
        },
    }
    out_bundle = ROOT / "references" / "workshop" / "spotted_hyena" / "painted_bundle.json"
    out_bundle.parent.mkdir(parents=True, exist_ok=True)
    out_bundle.write_text(json.dumps(bundle, separators=(",", ":")), encoding="utf-8")
    print(
        f"Bounds: {bundle['bounds_blocks']['w']}W x {bundle['bounds_blocks']['h']}H x {bundle['bounds_blocks']['l']}L blocks "
        f"| Bundle -> {out_bundle} ({out_bundle.stat().st_size:,} bytes)"
    )
    return bundle


if __name__ == "__main__":
    draft = ("game" not in sys.argv[1:])
    build_painted_assets(write_files=True, draft=draft)
