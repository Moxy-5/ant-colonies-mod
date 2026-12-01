"""The helmeted guineafowl's model maker, remade from scratch from the user's AI picture (2026-11-30).

The user threw the first models out ("start from scratch... the wide white eyes are wrong, the shape of the comb is wrong
and many other things... I don't care about the model limit"). This one is built the way the AI picture is drawn: out of
small cubes, a third of a model pixel each (48 a block), one texture pixel to a cube face. The side, front and back views
of the sheet (references/inspiration/helmeted_guineafowl.png) were read onto that grid by colour, and the tables below are
those readings, smoothed by hand: the trunk's runs in the side view row by row, its widths from the front view, and the
head, beak and horn cube by cube. What the three looks over the picture found is in the brief
(references/inspiration/helmeted_guineafowl.brief.md).

    python tools/helmeted_guineafowl_models.py                 bones, boxes, texture size, face clashes
    python tools/workshop.py snapshot helmeted_guineafowl --note "..."     keep it as the next version
    python tools/workshop.py angles helmeted_guineafowl --now  the maker beside the picture from its own angles

Grid: a cube (i, j, k) spans x from i/3 to (i+1)/3 (the bird's left +X), y from j/3 up, and along the body k from the beak
tip (k = 0) to the tail tip (k = 53): z = k/3 - 9, the head to -Z as every maker. The bird is 54 cubes (18 model pixels,
1.125 blocks) long and about 53 tall to the horn's tip. Every part is a set of cubes with a material; each bone's cubes are
merged into the fewest boxes, and the paint looks up the cube under each texture pixel, so a box can hold many colours.

How it is built:
  - the trunk (neck, body, tail) is carved row by row: each row's run in the side view becomes a rounded slice (a
    superellipse, fuller toward the breast) as wide as the front view at that height, so its outline is the picture's;
  - the folded wings are the trunk's two outer layers in the picture's wing panel, one cube proud of the body;
  - the feathers lie in tiers like roof tiles: two of every three rows lose their outer cube, so each tier's lower edge
    stands out one cube, and a row of cream spots runs along every tier's edge, three cubes apart;
  - the head is a boxy rounded block, the black eyes set one cube into it in a thin pale ring; the coral beak (Neon's
    eagle-style curve filled with cubes), the lower beak and the horn, an upside-down tooth of cubes half the size (the AI picture's fan of quills behind the head and its red wattles
    taken off at the user's word, 2026-11-30);
  - the legs: the feathered thigh in the belly's skirt, a bare banded shank, three long toes forward and one back, the
    whole foot turned out a little (TOE_OUT) so the two feet never touch.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from model_parts import (animations, bird_beak, clip, euler, face_clashes, geo, hash3, paint_faces,  # noqa: E402
                         png, rot_cube, write_assets)

V = 1.0 / 3.0                 # one cube: a third of a model pixel
TEXELS = 3                    # texture pixels a model pixel: one a cube
HALF = 9.0                    # half the length (54 cubes = 18 px): z = k * V - HALF
WORKSHOP_LOOK = "ai"


def r3(v):
    return round(v, 3)


def zk(k):
    """z at the front of cube row k."""
    return k * V - HALF


def vox_box(lo, hi, part="vox"):
    """Cubes lo..hi (i, j, k, both ends kept) as one box."""
    a = [r3(lo[0] * V), r3(lo[1] * V), r3(zk(lo[2]))]
    b = [r3((hi[0] + 1) * V), r3((hi[1] + 1) * V), r3(zk(hi[2] + 1))]
    return rot_cube(a, b, part)


def box(x0, x1, y0, y1, z0, z1, part, turn=None, about=None):
    """A free box in model pixels (not on the cube grid), turned (pitch, yaw, roll) about `about`."""
    return rot_cube([r3(x0), r3(y0), r3(z0)], [r3(x1), r3(y1), r3(z1)], part, rotation=list(turn) if turn else None,
                    pivot=list(about) if about else None)


def mirrored(c):
    """The same box on the bird's other side."""
    m = {k: (list(v) if isinstance(v, list) else v) for k, v in c.items()}
    m["origin"][0] = r3(-(c["origin"][0] + c["size"][0]))
    if "rotation" in c:
        m["rotation"] = [c["rotation"][0], -c["rotation"][1], -c["rotation"][2]]
        m["pivot"] = [-c["pivot"][0], c["pivot"][1], c["pivot"][2]]
    return m


# --- merging cubes into boxes --------------------------------------------------------------------------------------
def _span(lo, hi):
    for i in range(lo[0], hi[0] + 1):
        for j in range(lo[1], hi[1] + 1):
            for k in range(lo[2], hi[2] + 1):
                yield (i, j, k)


def merge(cells):
    """The fewest boxes (lo, hi, both ends kept) covering a set of cubes: each grown greedily, every axis order tried."""
    best = None
    for order in ((0, 2, 1), (2, 0, 1), (0, 1, 2), (1, 0, 2), (2, 1, 0), (1, 2, 0)):
        left = set(cells)
        boxes = []
        for c in sorted(cells, key=lambda c: (c[order[2]], c[order[1]], c[order[0]])):
            if c not in left:
                continue
            lo, hi = list(c), list(c)
            for ax in order:
                while True:
                    hi[ax] += 1
                    a = list(lo)
                    a[ax] = hi[ax]
                    if not all(p in left for p in _span(a, hi)):
                        hi[ax] -= 1
                        break
            for p in _span(lo, hi):
                left.discard(p)
            boxes.append((tuple(lo), tuple(hi)))
        if best is None or len(boxes) < len(best):
            best = boxes
    return best


# --- what the picture says, on the cube grid -----------------------------------------------------------------------
# The trunk's runs in the side view, row by row (j: the row's height in cubes; (k0, k1): its first and last cube along
# the body). The neck's own runs are the ones ending at k 16 or before, above the shoulders.
SIDE = {
    37: [(8, 13)],
    36: [(7, 13), (25, 35)],
    35: [(8, 13), (20, 34)],
    34: [(8, 14), (17, 40)],
    33: [(8, 41)], 32: [(8, 42)], 31: [(8, 45)], 30: [(8, 46)], 29: [(8, 46)], 28: [(8, 47)], 27: [(8, 48)],
    26: [(8, 48)], 25: [(8, 48)], 24: [(8, 49)], 23: [(8, 50)], 22: [(9, 50)], 21: [(9, 51)], 20: [(10, 51)],
    19: [(11, 51)], 18: [(12, 51)], 17: [(13, 51)], 16: [(13, 51)], 15: [(15, 51)], 14: [(16, 51)],
    13: [(18, 51)], 12: [(20, 52)], 11: [(23, 52)],
    10: [(24, 33), (42, 53)], 9: [(45, 53)], 8: [(47, 53)], 7: [(49, 53)], 6: [(51, 53)],
}
# Half the trunk's width at each row (cubes), from the front view (the back view below the belly, for the tail), less
# about half a cube where the wings stand one cube proud of it.
WIDE = {37: 3.0, 36: 4.4, 35: 6.8, 34: 8.3, 33: 8.6, 32: 9.4, 31: 10.0, 30: 10.5, 29: 10.8, 28: 11.0, 27: 11.1, 26: 11.1, 25: 11.1, 24: 11.1, 23: 11.1, 22: 11.1, 21: 11.1, 20: 11.1, 19: 11.0, 18: 10.8, 17: 10.6, 16: 10.3, 15: 9.9, 14: 9.4, 13: 9.6, 12: 8.8, 11: 7.0, 10: 6.0, 9: 5.2, 8: 4.6, 7: 4.0, 6: 3.4}
NECK_WIDE = {37: 3.0, 36: 3.0, 35: 3.1, 34: 3.2, 33: 3.4, 32: 3.6, 31: 3.8, 30: 4.0, 29: 4.3, 28: 4.6, 27: 5.0,
             26: 5.4}             # the neck's column, 6 cubes across under the head, widening into the breast
NECK_K = (8, 14)                  # the neck's column along the body (its front is the breast's front line)
BREAST = {33: 18, 32: 17, 31: 16, 30: 15, 29: 13, 28: 11, 27: 10, 26: 9}   # the body's own slice starts behind the neck

# The folded wing's panel in the side view (k, j), the picture's: a straight front edge down from the shoulder, the
# lower edge sloping back, the hand's end over the tail's base.
WING = [(19, 33), (19, 18), (28, 15), (40, 14), (47, 15), (49, 20), (47, 26), (40, 31), (30, 34)]
WING_TIP_K = 38               # the hand (wing tip bone) from here back

# The head: a boxy rounded block (cubes i -4..3, j 38..46, k 4..13), its lower front cut away for the mouth.
HEAD = dict(i=(-4, 3), j=(38, 46), k=(4, 13), power=6)
EYE = dict(j=(42, 44), k=(5, 7))                       # 3 by 3 cubes, set one cube in, in the face's front upper third
# The pupil (the user, 2026-11-30: "adding a white pupil", then "make it so the eyes can move around and are in the
# middle of their eye"): one white cube on the black eye, its own bone in each eye, resting in the eye's middle; it slides
# one cube up, down, forward or back to look round (9 places). First a painted glint in the top row (v15); moved to the
# middle and made a bone at the user's word. It is a thin plate just in front of the eye's black, inside the eye's
# hollow, so the shut lids cover it wherever it looks.
PUPIL = (43, 6)                                         # (j, k) of its resting cube: the eye's middle
PUPIL_REACH = 1                                         # cubes it may slide each way (the eye is 3 across)
PUPIL_THICK = 0.06                                      # px it stands in front of the black
# The eyelids (the user, 2026-11-30: "eye lids for blinking"): an upper and a lower lid to each eye, their own bones under
# the head, of the pale blue skin round the eye. Open, each lies hidden inside the head just above or below the eye (the
# eye is set one cube in, so a lid as thick as that fits in the head's own cubes there); the blink slides them over the
# eye until they meet. The lower lid is the bigger one (two of the eye's three rows, the upper one row), as in real birds,
# which close the eye mostly with the lower lid; the head's rounded top also leaves room for only one row above the eye
# at its front.
LID_ROWS = dict(upper=1, lower=2)       # the eye's rows (cubes) each lid covers when shut: together the eye's three
LID_GAP = 0.005                         # px each lid stands in from the head's faces, so no two faces share a plane
# The beak (cube_beak below): Neon's curved eagle-style beak with a fowl's numbers (short, deep, a small hook), filled
# with the head's own cubes, a third of a pixel each, so it is built like the rest of the head: a fleshy base with
# nostril slits, the coral beak curving down to the hook, the lower beak its own bone (to open). Of four beaks tried on
# 2026-11-30 the user first picked v8 (a few big boxes), then changed to this one, v6 ("do the version 6 beak").
NEON_BEAK = dict(length=1.8, width=1.4, height=1.4, arch=0.3, hook_drop=0.3, hook_pow=2.0, keel_ratio=0.72,
                 cere_frac=0.22, festoon=0.0, segments=5, tip_w_frac=0.45, jaw_drop=0.06, hook_curl=0.06)
BEAK_Y = 41 * V               # its cutting edge, the mouth line: the bottom of row j 41
# The horn (casque): the guineafowl's bony helmet, an upside-down tooth (the user, 2026-11-30, with a photo of a real
# bird's head: "I want it to look like a boney fang or like an upside down shark tooth like the image"). Built of cubes
# half the head's (a sixth of a pixel, one texture pixel a cube face), filled from a smooth shape: its side view is two
# curves from the crown up to the tip (the front edge and the back edge, each bowed out or in), the tip rounded; across,
# it is a lens as thick as `thick` at the crown, narrowing with the side view toward the tip (`taper`), thickest at `keel`
# (-1 the front edge, 0 the middle). Measures in model pixels: the head runs from z -7.67 (front) to -4.33 (back), its
# crown at y 15.67, 3 px tall, the eye's middle at z -6.83. The photo's shape: the base from just in front of the eye to
# the back of the crown, a long front edge bowed out, a short back edge, the tip leaning back over the nape, blunt and
# rounded, as tall as the head. The user picked it (v9) from five tried (the others, kept as v10 to v13 and in git: a
# great white's tooth, a tiger shark's, a fang, a tall blade), "a little thicker": 1.33 px across at the crown (v14).
F = 1.0 / 6.0                 # the horn's cubes: half the head's
CROWN = 47 * V                # the head's top, where the horn rises
CASQUE = dict(front=-7.05, back=-4.70, tip=(-3.70, 3.0), bow_front=0.30, bow_back=-0.12, round=0.32,
              thick=0.62, taper=0.55, edge=2.0, keel=-0.15)
LEG_I = (2, 4)                # the left shank's cubes across (the right: -5..-3): 1 model pixel square
LEG_K = (27, 29)
SHANK_J = (2, 9)
# The feet turned out (the user, 2026-11-30: "the feet clip into one another so that will need to be fixed before
# walking"): with the toes splayed 30 degrees either side of straight ahead from legs 2.33 px apart, each foot's inner toe
# reached 0.38 px past the middle line and crossed the other foot's. The AI picture's front view keeps the legs where they
# are and turns each foot out, its inner toes stopping short of the middle; a real guineafowl stands so too, a little
# toed out, its back toe pointing back and a little in. So the whole foot (the three front toes and the back toe) is
# turned out this much about the leg: the inner toe then 15 degrees in, the middle one 15 out, the outer one 45 out; the
# feet 0.47 px apart at the closest (the picture's front view: about 0.43), whatever one foot's place ahead of the other.
TOE_OUT = 15.0


def in_polygon(x, y, pts):
    inside = False
    for (x1, y1), (x2, y2) in zip(pts, pts[1:] + pts[:1]):
        if (y1 > y) != (y2 > y) and x < x1 + (y - y1) * (x2 - x1) / (y2 - y1):
            inside = not inside
    return inside


def row_slice(j, k0, k1, w, power=2.5, front=0.45):
    """One row's run as a rounded slice: its middle `front` of the way back, as wide as w (a half width) there."""
    c = k0 + front * (k1 + 1 - k0)
    lf, lb = c - k0, k1 + 1 - c
    out = set()
    for k in range(k0, k1 + 1):
        u = (k + 0.5 - c) / (lf if k + 0.5 < c else lb)
        hw = max(0.6, w * max(0.0, 1 - abs(u) ** power) ** (1 / power))
        for i in range(-16, 16):
            if abs(i + 0.5) < hw:
                out.add((i, j, k))
    return out


def smoothed(cells, sigma=1.25, level=0.5):
    """The cells softened in 3D: blurred over sigma cubes (a Gaussian, one axis at a time) and cut at level, so jogs and
    single-cube bumps go while the outline and the volume stay."""
    r = 3
    lo = [min(c[a] for c in cells) - r - 1 for a in range(3)]
    n = [max(c[a] for c in cells) + r + 2 - lo[a] for a in range(3)]
    kern = [math.exp(-d * d / (2 * sigma * sigma)) for d in range(-r, r + 1)]
    total = sum(kern)
    kern = [w / total for w in kern]
    grid = [0.0] * (n[0] * n[1] * n[2])
    def at(i, j, k):
        return (i * n[1] + j) * n[2] + k
    for c in cells:
        grid[at(c[0] - lo[0], c[1] - lo[1], c[2] - lo[2])] = 1.0
    stride = (n[1] * n[2], n[2], 1)
    for axis in range(3):
        out = [0.0] * len(grid)
        st, size = stride[axis], n[axis]
        for idx, val in enumerate(grid):
            if val == 0.0:
                continue
            pos = (idx // st) % size
            for d, w in zip(range(-r, r + 1), kern):
                if 0 <= pos + d < size:
                    out[idx + d * st] += val * w
        grid = out
    return {(i + lo[0], j + lo[1], k + lo[2]) for i in range(n[0]) for j in range(n[1]) for k in range(n[2])
            if grid[at(i, j, k)] >= level}


def body_top(k):
    """The trunk's highest row at column k, the neck left out."""
    return max((j for j, runs in SIDE.items() for k0, k1 in runs if k0 <= k <= k1 and not (k1 <= 16 and j >= 34)),
               default=33)


_TOP = {k: body_top(k) for k in range(5, 56)}
TOP = {k: sum(_TOP[min(55, max(5, k + d))] for d in (-2, -1, 0, 1, 2)) / 5 for k in range(7, 54)}   # the back's line, smoothed


def tier(j, k):
    """(the tier, the row in it 0..2): the feathers' tiers follow the back's line, stepping down the rump; row 2 is
    each tier's lower edge, standing out."""
    f = (TOP.get(k, 33.0) - j) + 0.35 * max(0, k - 26)
    return int(f // 3), int(math.floor(f)) % 3


def plain(j, k):
    """The unspotted feathers of the front: "neck", the dark neck column down to the shoulders; "bib", the lighter mauve
    breast under it (the picture: spots begin at the wing's front edge and low on the breast); None, spotted."""
    if j >= 29 and k <= NECK_K[1] + 1:
        return "neck"
    if j >= 34 and k <= 16:
        return "neck"
    if k <= 17 and 19 + 0.5 * (k - 8) <= j <= 31:
        return "bib"
    return None


MAT = {}                      # every cube's material, all bones: (i, j, k) -> name


def model(look=None):
    MAT.clear()

    # --- the trunk -------------------------------------------------------------------------------------------------
    trunk = set()
    for j, runs in SIDE.items():
        for k0, k1 in runs:
            if k1 <= 16 and j >= 34:                          # the neck alone, above the shoulders
                trunk |= row_slice(j, k0, k1, NECK_WIDE[j], power=2.2)
                continue
            if j in BREAST and k0 <= NECK_K[0]:               # the neck in front, the shoulders behind it
                trunk |= row_slice(j, k0, NECK_K[1], NECK_WIDE[j], power=2.2, front=0.5)
                k0 = BREAST[j]
            trunk |= row_slice(j, k0, k1, WIDE[j], power=2.5)
    for v in trunk:
        MAT[v] = plain(v[1], v[2]) or "plume"

    def part_of(v):
        i, j, k = v
        if k <= 16 and j >= 34:
            return "neck_upper"
        if k <= 16 and j >= 26 + 0.6 * (k - 8):
            return "neck_lower"
        if k >= 44:
            return "tail"
        if j <= 12 and LEG_K[0] - 3 <= k <= LEG_K[1] + 4:
            if 1 <= i <= 6:
                return "thigh_left"
            if -7 <= i <= -2:
                return "thigh_right"
        return "body"

    # the neck stays as carved; the body (with its tail, thighs and wings) is the carve softened in 3D, so the slices'
    # jogs and bumps are gone but its outline stays the picture's
    neck = {"neck_upper", "neck_lower"}
    soft = smoothed(trunk)
    for v in trunk - soft:
        if part_of(v) not in neck:
            MAT.pop(v, None)
    for v in soft - trunk:
        if part_of(v) not in neck:
            MAT[v] = plain(v[1], v[2]) or "plume"
    parts = {}
    for v in trunk | soft:
        p = part_of(v)
        if (p in neck and v in trunk) or (p not in neck and v in soft):
            parts.setdefault(p, set()).add(v)

    # --- the folded wings: the body's two outer layers in the wing's panel, and one more cube outside ----------------
    rows = {}
    for (i, j, k) in parts["body"]:
        lo, hi = rows.get((j, k), (i, i))
        rows[(j, k)] = (min(lo, i), max(hi, i))
    for side, sign in (("left", 1), ("right", -1)):
        wing, tip = set(), set()
        for (j, k), (lo, hi) in rows.items():
            edge = hi if sign > 0 else lo
            if abs(edge + 0.5) < 4 or not in_polygon(k + 0.5, j + 0.5, WING):
                continue
            for n in (-2, -1, 0, 1):                         # two layers of the body, two more standing out
                v = (edge - sign * n, j, k)
                (tip if k >= WING_TIP_K else wing).add(v)
                MAT[v] = "plume"
        parts["body"] -= wing | tip
        parts[f"wing_{side}"], parts[f"wing_{side}_tip"] = wing, tip
    wings = set().union(*(parts[p] for p in parts if p.startswith("wing_")))
    WING_CELLS.clear()
    WING_CELLS.update(wings)
    UNDER_WING.clear()
    UNDER_WING.update(v for v in parts["body"] if any((v[0] + a, v[1] + b, v[2]) in wings
                                                      for a in (-1, 0, 1) for b in (1, 2)))

    # --- the feathers' tiers are painted, not cut (the user, 2026-11-30: "smooth out the body"): the row under each
    # tier's edge in shadow, the edge lighter, a spot on the edge every four cubes, each tier's set off from the last --
    feathered = [p for p in parts if p == "body" or p == "tail" or p.startswith(("wing_", "thigh_"))]
    solid = set().union(*parts.values())
    spots = []
    for p in feathered:
        for v in parts[p]:
            if MAT[v] != "plume":
                continue
            i, j, k = v
            t, row = tier(j, k)
            if row != 2:
                continue
            side = (i + 1, j, k) not in solid or (i - 1, j, k) not in solid
            if not side and all(n in solid for n in ((i, j + 1, k), (i, j - 1, k), (i, j, k - 1), (i, j, k + 1))):
                continue
            if not side and tier(j, k + 1)[1] != 0:
                continue                                     # on the back: only the tier's lip, where the next begins
            along = k if side else i
            if (along + 2 * t) % 4 == 0:
                spots.append(v)
    kept = set()                                             # never two spots touching, not even corner to corner
    for v in sorted(spots, key=lambda v: (v[2], v[1], v[0])):
        if not any((v[0] + a, v[1] + b, v[2] + c) in kept for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1)):
            kept.add(v)
            MAT[v] = "spot"

    # --- the head ----------------------------------------------------------------------------------------------------
    H = HEAD
    head, pit = set(), set()
    ci, cj, ck = 0.0, (H["j"][0] + H["j"][1] + 1) / 2, (H["k"][0] + H["k"][1] + 1) / 2
    ri, rj, rk = 4.0, (H["j"][1] + 1 - H["j"][0]) / 2, (H["k"][1] + 1 - H["k"][0]) / 2
    for i in range(H["i"][0], H["i"][1] + 1):
        for j in range(H["j"][0], H["j"][1] + 1):
            for k in range(H["k"][0], H["k"][1] + 1):
                d = sum(abs(q) ** H["power"] for q in ((i + 0.5 - ci) / ri, (j + 0.5 - cj) / rj, (k + 0.5 - ck) / rk))
                if d > 1 or (k <= 7 and j <= 39):                       # the chin set back under the lower beak
                    continue
                head.add((i, j, k))
                MAT[(i, j, k)] = "nape" if k == H["k"][1] and abs(i + 0.5) <= 1.5 and j <= 45 else "face"
    for j in range(EYE["j"][0], EYE["j"][1] + 1):            # the eyes: one cube in, black, in a pale ring
        for k in range(EYE["k"][0], EYE["k"][1] + 1):
            for outer, inner in ((3, 2), (-4, -3)):
                head.discard((outer, j, k))
                MAT.pop((outer, j, k), None)
                pit.add((outer, j, k))
                MAT[(inner, j, k)] = "eye"
    lids = eyelids(head) + pupils()                           # before the beak: the lids hide in the head's own cubes
    beak, low, jaw_pivot, tongue_pivot = cube_beak(zk(H["k"][0]), head)    # the beak on the face's front, of cubes
    for v, m in beak.items():
        head.add(v)
        MAT[v] = m
    MAT.update(low)
    PIT.clear()
    PIT.update(pit)

    # --- the legs ----------------------------------------------------------------------------------------------------
    shank = set()
    for i in range(LEG_I[0], LEG_I[1] + 1):
        for j in range(SHANK_J[0], SHANK_J[1] + 1):
            for k in range(LEG_K[0], LEG_K[1] + 1):
                shank.add((i, j, k))
                MAT[(i, j, k)] = "shank"
    pad = set()
    for i in range(LEG_I[0], LEG_I[1] + 1):
        for j in (0, 1):
            for k in range(LEG_K[0], LEG_K[1] + 1):
                pad.add((i, j, k))
                MAT[(i, j, k)] = "shank"
    lx = (LEG_I[0] + LEG_I[1] + 1) / 2 * V                    # the leg's middle across: 1.17 px
    toe_z = zk(LEG_K[0])                                     # the toes start at the pad's front
    toes = []
    for yaw, long_, lift in ((0.0, 9, 0.0), (30.0, 8, 0.01), (-30.0, 8, 0.02)):   # three forward: long, splayed
        turn = (0.0, yaw - TOE_OUT, 0.0)                     # (+ turns a toe toward the middle line; the foot turned out)
        about = (lx, 0.0, toe_z)
        toes.append(box(lx - V, lx + V, lift, 2 * V - lift, toe_z - (long_ - 2) * V, toe_z, "toe", turn, about))
        toes.append(box(lx - 0.75 * V, lx + 0.75 * V, lift, 1.5 * V - lift, toe_z - long_ * V, toe_z - (long_ - 2) * V,
                        "toe_tip", turn, about))
    back = zk(LEG_K[1] + 1)
    toes.append(box(lx - 0.75 * V, lx + 0.75 * V, 0.03, 1.2 * V, back, back + 3 * V, "hallux", (0.0, -TOE_OUT, 0.0),
                    (lx, 0.0, back)))                        # the back toe, turned with the foot: back and a little in

    # --- the bones -----------------------------------------------------------------------------------------------------
    def cubes(cells):
        return [vox_box(lo, hi) for lo, hi in merge(cells)]

    def flip(cells):
        return {(-1 - i, j, k) for i, j, k in cells}

    for v in list(MAT):
        if v in shank or v in pad:
            MAT[(-1 - v[0], v[1], v[2])] = MAT[v]

    def at(x, j, k):
        return [r3(x), r3(j * V), r3(zk(k))]

    bones = [
        {"name": "root", "pivot": [0, 0, 0], "cubes": []},
        {"name": "body", "parent": "root", "pivot": at(0, 22, 30), "cubes": cubes(parts["body"])},
        {"name": "tail", "parent": "body", "pivot": at(0, 24, 44), "cubes": cubes(parts["tail"])},
        {"name": "neck_lower", "parent": "body", "pivot": at(0, 27, 12), "cubes": cubes(parts["neck_lower"])},
        {"name": "neck_upper", "parent": "neck_lower", "pivot": at(0, 34, 11.5), "cubes": cubes(parts["neck_upper"])},
        {"name": "head", "parent": "neck_upper", "pivot": at(0, 38, 11),
         "cubes": cubes(head) + fine_boxes(casque(head), "casque")},
        {"name": "jaw", "parent": "head", "pivot": [r3(v) for v in jaw_pivot], "cubes": cubes(set(low))},
        {"name": "tongue", "parent": "jaw", "pivot": [r3(v) for v in tongue_pivot], "cubes": []},   # for clips later
    ] + lids
    for side, s in (("left", 1), ("right", -1)):
        leg = shank if s > 0 else flip(shank)
        foot = pad if s > 0 else flip(pad)
        bones += [
            {"name": f"wing_{side}", "parent": "body", "pivot": at(s * 3.0, 32, 20), "cubes": cubes(parts[f"wing_{side}"])},
            {"name": f"wing_{side}_tip", "parent": f"wing_{side}", "pivot": at(s * 3.7, 24, WING_TIP_K),
             "cubes": cubes(parts[f"wing_{side}_tip"])},
            {"name": f"thigh_{side}", "parent": "body", "pivot": at(s * lx, 14, 28.5), "cubes": cubes(parts[f"thigh_{side}"])},
            {"name": f"shank_{side}", "parent": f"thigh_{side}", "pivot": at(s * lx, 10, 28.5), "cubes": cubes(leg)},
            {"name": f"foot_{side}", "parent": f"shank_{side}", "pivot": at(s * lx, 2, 28.5),
             "cubes": cubes(foot) + (toes if s > 0 else [mirrored(t) for t in toes])},
        ]
    return bones


# --- the eyelids (LID_ROWS above) ---------------------------------------------------------------------------------------
def lid_move(which):
    """How far a lid slides (px, up +) from open to shut: its rows and its gap, so the two lids meet exactly on the line
    between the eye's rows."""
    return (-1 if which == "upper" else 1) * (LID_ROWS[which] * V + LID_GAP)


def eyelids(head):
    """The four lid bones: each lid a box as wide and deep as the eye's hollow, lying open inside the head's cubes just
    above (the upper) or below (the lower) the eye, a gap in from every face of them."""
    g = LID_GAP
    k0, k1 = EYE["k"]
    rows = {"upper": (EYE["j"][1] + 1, EYE["j"][1] + LID_ROWS["upper"]),
            "lower": (EYE["j"][0] - LID_ROWS["lower"], EYE["j"][0] - 1)}
    out = []
    for which, (j0, j1) in rows.items():
        for j in range(j0, j1 + 1):
            for k in range(k0, k1 + 1):
                if (3, j, k) not in head:
                    raise ValueError(f"the {which} lid would show while open: no head cube at (3, {j}, {k}) to hide it in")
        lid = box(3 * V + g, 4 * V - g, j0 * V + g, (j1 + 1) * V - g, zk(k0) + g, zk(k1 + 1) - g, f"lid_{which}")
        pivot = [r3(4 * V), r3((EYE["j"][0] + EYE["j"][1] + 1) / 2 * V), r3(zk((k0 + k1 + 1) / 2))]
        for side, sign in (("left", 1), ("right", -1)):
            out.append({"name": f"lid_{which}_{side}", "parent": "head", "pivot": [sign * pivot[0], pivot[1], pivot[2]],
                        "cubes": [lid if sign > 0 else mirrored(lid)]})
    return out


def pupils():
    """The two pupil bones: a white plate one cube square on the eye's black at its middle (PUPIL), its pivot there."""
    g = LID_GAP
    j, k = PUPIL
    plate = box(3 * V + 0.002, 3 * V + PUPIL_THICK, j * V + g, (j + 1) * V - g, zk(k) + g, zk(k + 1) - g, "pupil")
    pivot = [r3(3 * V), r3((j + 0.5) * V), r3(zk(k + 0.5))]
    return [{"name": f"pupil_{side}", "parent": "head", "pivot": [sign * pivot[0], pivot[1], pivot[2]],
             "cubes": [plate if sign > 0 else mirrored(plate)]} for side, sign in (("left", 1), ("right", -1))]


def pupils_pose(up, ahead):
    """Both pupils looking `up` cubes up (- down) and `ahead` cubes toward the beak (- toward the tail), each within
    PUPIL_REACH. (The game's position z runs toward the tail, as the model's: ahead is -z.)"""
    up = max(-PUPIL_REACH, min(PUPIL_REACH, up))
    ahead = max(-PUPIL_REACH, min(PUPIL_REACH, ahead))
    return {f"pupil_{side}": {"position": [0.0, up * V, -ahead * V]} for side in ("left", "right")}


# the scan (my pick): the bird watching round it, its pupils darting (a real eye moves in quick darts, a tick each, and
# holds) ahead, back to the middle, behind it, up ahead, down, and home; looped. In the game it will play while the bird
# is alert (watching for danger: a guineafowl's flock is ever on the lookout), and later the pupils can follow what it
# watches (the player, a hunter).
SCAN = [(0.0, 0, 0), (0.3, 0, 0), (0.35, 0, 1), (1.0, 0, 1), (1.05, 0, 0), (1.4, 0, 0), (1.45, 0, -1), (2.1, 0, -1),
        (2.15, 1, 1), (2.7, 1, 1), (2.75, -1, 0), (3.2, -1, 0), (3.25, 0, 0), (3.6, 0, 0)]


def scan_at(t):
    for (t0, u0, a0), (t1, u1, a1) in zip(SCAN, SCAN[1:]):
        if t <= t1:
            f = max(0.0, (t - t0) / (t1 - t0))
            return u0 + (u1 - u0) * f, a0 + (a1 - a0) * f
    return SCAN[-1][1], SCAN[-1][2]


# the blink: shut by this much (0 open, 1 shut) at these clip seconds: quick to shut (two ticks), held a tick, a little
# slower to open (three ticks), as a real blink
BLINK = [(0.0, 0.0), (0.05, 0.6), (0.10, 1.0), (0.15, 1.0), (0.20, 0.65), (0.25, 0.25), (0.30, 0.0)]


def shut_at(t, keys=BLINK):
    for (t0, a), (t1, b) in zip(keys, keys[1:]):
        if t <= t1:
            return a + (b - a) * max(0.0, (t - t0) / (t1 - t0))
    return keys[-1][1]


def lids_pose(f):
    """Both eyes' lids shut by f (0 open, 1 shut)."""
    return {f"lid_{which}_{side}": {"position": [0.0, lid_move(which) * f, 0.0]}
            for which in ("upper", "lower") for side in ("left", "right")}


def clips():
    """The game clips (the workshop's animations stage): the blink and the pupils' scan so far."""
    return {"blink": clip(BLINK[-1][0], lambda t: lids_pose(shut_at(t)), round(BLINK[-1][0] / 0.05), loop=False),
            "scan": clip(SCAN[-1][0], lambda t: pupils_pose(*scan_at(t)), round(SCAN[-1][0] / 0.05), loop=True)}


def WORKSHOP_CLIPS():
    return clips()


# --- the beak ------------------------------------------------------------------------------------------------------------
def neon_beak(cfg, zf):
    """Neon's beak maker (the parts library's bird_beak, its seed-eater style with a fowl's numbers): the curve the cube
    beak is filled from."""
    beak, jaw, tongue = [], [], []
    jp, tp = bird_beak(beak, jaw, tongue, cx=0.0, y_base=BEAK_Y, z_base=zf, style="conical_seed", **cfg)
    return beak, jaw, jp, tp


def inside(c, p):
    """Whether point p lies in box c (turned about its pivot if it is turned)."""
    if "rotation" in c:
        m, piv = euler(c["rotation"]), c["pivot"]
        d = [p[a] - piv[a] for a in range(3)]
        p = [piv[a] + sum(m[b][a] * d[b] for b in range(3)) for a in range(3)]     # turned back: the transpose
    return all(c["origin"][a] <= p[a] <= c["origin"][a] + c["size"][a] for a in range(3))


def cube_beak(zf, head):
    """The beak: Neon's curved beak filled with the head's cubes: a cube is kept where a third of it lies inside the
    beak (its middle and eight points round it, three of the nine), so the thin keel and the base's corners still fill
    out; the outermost cube on each side at a nostril's place is the nostril. Returns (the upper beak's cubes, the lower
    beak's cubes, the jaw's pivot, the tongue's pivot)."""
    beak, jaw, jp, tp = neon_beak(NEON_BEAK, zf)
    up, low = {}, {}
    for i in range(-4, 4):
        for j in range(36, 48):
            for k in range(-4, 8):
                if (i, j, k) in head:
                    continue
                mid = ((i + 0.5) * V, (j + 0.5) * V, zk(k) + V / 2)
                pts = [mid] + [(mid[0] + a * V * 0.3, mid[1] + b * V * 0.3, mid[2] + c * V * 0.3)
                               for a in (-1, 1) for b in (-1, 1) for c in (-1, 1)]
                horn = sum(any(c["_part"] in ("beak", "beak_tip") and inside(c, q) for c in beak) for q in pts)
                base = sum(any(c["_part"] == "cere" and inside(c, q) for c in beak) for q in pts)
                lower = sum(any(c["_part"] in ("beak", "beak_tip") and inside(c, q) for c in jaw) for q in pts)
                if horn + base >= 3:
                    up[(i, j, k)] = "beak" if horn >= base else "cere"
                elif lower >= 3:
                    low[(i, j, k)] = "jaw"
    for c in beak:
        if c["_part"] == "nostril":
            j = math.floor((c["origin"][1] + c["size"][1] / 2) / V)
            k = math.floor((c["origin"][2] + c["size"][2] / 2 + HALF) / V)
            row = [v for v in up if v[1] == j and v[2] == k]
            if row:
                up[max(row) if c["origin"][0] > 0 else min(row)] = "nostril"
    return up, low, jp, tp


# --- the horn (CASQUE above) ------------------------------------------------------------------------------------------
CASQUE_CELLS = {}             # the horn's cubes (a, b, c), a sixth of a pixel each -> (height 0..1 up it, -1..1 front to back)


def bowed(p0, p2, bow, n=48):
    """The curve from p0 to p2 ((z, y) each) bowed `bow` px out at its middle (to the left going p0 to p2: out of the
    horn, as the outline runs crown-front, tip, crown-back); a negative bow cuts in."""
    dz, dy = p2[0] - p0[0], p2[1] - p0[1]
    ln = math.hypot(dz, dy)
    ctrl = ((p0[0] + p2[0]) / 2 - 2 * bow * dy / ln, (p0[1] + p2[1]) / 2 + 2 * bow * dz / ln)
    return [((1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * ctrl[0] + t * t * p2[0],
             (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * ctrl[1] + t * t * p2[1]) for t in (i / n for i in range(n + 1))]


def _edge_dist(p, pts):
    best = 1e9
    for (z1, y1), (z2, y2) in zip(pts, pts[1:] + pts[:1]):
        dz, dy = z2 - z1, y2 - y1
        t = max(0.0, min(1.0, ((p[0] - z1) * dz + (p[1] - y1) * dy) / max(1e-12, dz * dz + dy * dy)))
        best = min(best, math.hypot(p[0] - z1 - t * dz, p[1] - y1 - t * dy))
    return best


def casque(head):
    """The horn's cubes, set on the head's crown and down into it: the side view's outline (rounded at
    the tip: every point a disc of radius `round` inside the outline reaches), each row's run as the chord, the lens
    across. Fills CASQUE_CELLS and returns the cells."""
    cfg = CASQUE
    y0 = CROWN
    tip = (cfg["tip"][0], y0 + cfg["tip"][1])
    sink = 1.0                                                # down into the head, so no gap where the crown rounds
    outline = (bowed((cfg["front"], y0), tip, cfg["bow_front"]) + bowed(tip, (cfg["back"], y0), cfg["bow_back"])[1:]
               + [(cfg["back"], y0 - sink), (cfg["front"], y0 - sink)])
    zs = [q[0] for q in outline]
    ys = [q[1] for q in outline]
    r = cfg["round"]
    step = F / 2                                              # the discs' middles, on a grid twice as fine
    middles = []
    for a in range(int(min(zs) / step) - 1, int(max(zs) / step) + 2):
        for b in range(int(min(ys) / step) - 1, int(max(ys) / step) + 2):
            q = (a * step, b * step)
            if in_polygon(q[0], q[1], outline) and _edge_dist(q, outline) >= r:
                middles.append(q)
    side = set()                                              # (b, c): the side view's cells
    for c in range(int((min(zs) + HALF) / F) - 1, int((max(zs) + HALF) / F) + 2):
        for b in range(int(min(ys) / F) - 1, int(max(ys) / F) + 2):
            q = ((c + 0.5) * F - HALF, (b + 0.5) * F)
            if not in_polygon(q[0], q[1], outline):
                continue
            if r <= 0 or any((q[0] - m[0]) ** 2 + (q[1] - m[1]) ** 2 <= (r + F * 0.35) ** 2 for m in middles):
                side.add((b, c))
    top = max(b for b, _ in side)
    y_top = (top + 1) * F
    row0 = round(y0 / F)
    runs = {}
    for b, c in side:
        lo, hi = runs.get(b, (c, c))
        runs[b] = (min(lo, c), max(hi, c))
    half0 = (runs[row0][1] + 1 - runs[row0][0]) / 2
    under = {(i, k) for (i, j, k) in head}                    # the head's columns (i, k)
    CASQUE_CELLS.clear()
    for b, c in side:
        lo, hi = runs[b]
        half = (hi + 1 - lo) / 2
        u = ((c + 0.5) - (lo + hi + 1) / 2) / half
        t = max(-0.2, min(1.0, ((b + 0.5) * F - y0) / (y_top - y0)))
        k0 = cfg["keel"]
        q = (u - k0) / (1 + k0) if u < k0 else (u - k0) / (1 - k0)
        lens = max(0.0, 1 - abs(q) ** cfg["edge"]) ** (1 / cfg["edge"])
        hw = max(0.09, cfg["thick"] * min(1.0, half / half0) ** cfg["taper"] * lens)
        for a in range(-12, 12):
            if abs((a + 0.5) * F) >= hw:
                continue
            if (a // 2, b // 2, c // 2) in head:
                continue                                      # inside the head
            if (b + 0.5) * F < y0 and (a // 2, c // 2) not in under:
                continue                                      # below the crown with no head under it
            CASQUE_CELLS[(a, b, c)] = (t, u)
    return set(CASQUE_CELLS)


def fine_boxes(cells, part):
    """The horn's cubes merged into boxes, each painted a texture pixel a cube face."""
    out = []
    for lo, hi in merge(cells):
        c = rot_cube([r3(lo[0] * F), r3(lo[1] * F), r3(lo[2] * F - HALF)],
                     [r3((hi[0] + 1) * F), r3((hi[1] + 1) * F), r3((hi[2] + 1) * F - HALF)], part)
        c["_texels"] = 6
        out.append(c)
    return out


PIT = set()                   # the cubes taken out for the eyes
UNDER_WING = set()            # body cubes just under a wing's lower edge
WING_CELLS = set()            # the folded wings' cubes


# --- paint -----------------------------------------------------------------------------------------------------------
FACE = [(50, 94, 170), (72, 126, 208), (98, 150, 226), (128, 174, 238), (176, 204, 246)]   # dark .. pale
NAPE = [(46, 42, 54), (58, 52, 66)]
EYE_BLACK = (18, 16, 22)
EYE_WHITE = (236, 240, 246)                                        # the pupil
LID_RIM = FACE[0]                                                  # the lids' edges
BEAK_C = [(122, 34, 30), (168, 52, 42), (206, 76, 60), (232, 104, 82), (248, 136, 110), (255, 170, 144)]   # deep .. pale
CERE_C = [(176, 58, 48), (194, 68, 56), (212, 82, 66)]
NOSTRIL = (64, 18, 20)
PLUME = [(42, 36, 50), (56, 48, 66), (70, 61, 82), (84, 75, 98), (100, 91, 116)]               # deep .. high
SPOT = [(250, 244, 236), (232, 222, 212)]
BIB = [(58, 44, 64), (74, 58, 82), (90, 72, 98), (104, 86, 112), (118, 100, 126)]
NECK = [(40, 31, 46), (52, 41, 60), (64, 51, 74), (78, 63, 88)]
LEG = [(108, 84, 76), (128, 102, 92), (148, 120, 108), (166, 138, 124)]
CLAW = (58, 44, 40)

NORMAL = {"east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0), "south": (0, 0, 1),
          "north": (0, 0, -1)}


def pick(levels, i, weights, h):
    """A colour from `levels` around index i, by the hash h: weights for (one darker, i, one lighter)."""
    lo, mid, _ = weights
    step = -1 if h < lo else (0 if h < lo + mid else 1)
    return levels[max(0, min(len(levels) - 1, i + step))]


def paint(c, face, x, y, z):
    part = c["_part"]
    if part != "vox":
        return paint_free(part, face, x, y, z, c)
    n = NORMAL[face]
    v = (math.floor((x - n[0] * V / 2) / V + 1e-6), math.floor((y - n[1] * V / 2) / V + 1e-6),
         math.floor((z + HALF - n[2] * V / 2) / V + 1e-6))
    m = MAT.get(v, "plume")
    i, j, k = v
    h = hash3(i * 3 + 101, j * 5 + 7, k * 7 + 13)
    out = (v[0] + n[0], v[1] + n[1], v[2] + n[2])
    if m == "face":
        if out in PIT:
            return EYE_BLACK
        if face in ("east", "west") and any((i + n[0], j + a, k + b) in PIT for a in (-1, 0, 1) for b in (-1, 0, 1)):
            return FACE[4] if h < 0.8 else FACE[3]                      # the thin pale ring round the eye
        if face == "north" or j >= 44:
            base = 3
        elif j >= 41:
            base = 3 if h < 0.5 else 2
        elif j >= 39:
            base = 2
        else:
            base = 1
        if k >= 12 and face != "north":
            base -= 1
        if face == "down":
            base -= 1
        return pick(FACE, max(0, base), (0.15, 0.6, 0.25), hash3(i + 31, j + 17, k + 5 + len(face)))
    if m == "eye":
        return EYE_BLACK
    if m == "nape":
        return NAPE[0] if h < 0.5 else NAPE[1]
    if m in ("beak", "cere", "nostril", "jaw"):              # the coral beak, of cubes
        if m == "nostril" and face in ("east", "west"):
            return NOSTRIL
        if m in ("cere", "nostril"):
            return pick(CERE_C, 2 if face == "up" else (0 if face == "down" else 1), (0.2, 0.6, 0.2), h)
        base = 2 + (k <= 1) + (face == "up") - (face == "down") - (m == "jaw")
        return pick(BEAK_C, max(0, min(len(BEAK_C) - 1, base)), (0.15, 0.7, 0.15), h)
    if m == "shank":
        if j % 3 == 0:
            return LEG[0]
        return LEG[3] if face == "north" and h < 0.5 else (LEG[2] if h < 0.6 else LEG[1])
    if m == "bib":
        return pick(BIB, 3 if face == "north" else 2, (0.25, 0.5, 0.25), h)
    if m == "neck":
        return pick(NECK, 1 if j >= 35 else 2, (0.3, 0.45, 0.25), h)
    if m == "spot":
        return SPOT[0] if h < 0.65 else SPOT[1]
    # the spotted plumage: noise, the row under each tier's edge in its shadow, darker toward the belly
    t, row = tier(j, k)
    base = 2
    if row == 0:
        base = 0 if h < 0.35 else 1                            # in the shadow of the tier above
    elif row == 2:
        base = 3 if h < 0.6 else 2                             # the tier's lip catching the light
    if v in UNDER_WING:
        base = 0                                               # the shadow under the folded wing's edge
    elif v in WING_CELLS and ((i, j, k - 1) not in WING_CELLS or (i, j + 1, k) not in WING_CELLS):
        base = min(4, base + 1)                                # the wing's front and top edges catch the light
    if j <= 15:
        base -= 1
    if face == "down":
        base -= 1
    return pick(PLUME, max(0, base), (0.12, 0.76, 0.12), hash3(i + 3, j + 11, k + 29))


# the horn's colours up its height, from the photo: deep red where it meets the skin, orange-brown, tan, pale bone at
# the tip (height, colour)
CASQUE_RAMP = [(-0.2, (148, 50, 40)), (0.04, (170, 72, 48)), (0.2, (188, 104, 60)), (0.45, (204, 136, 80)),
               (0.7, (222, 170, 116)), (0.88, (238, 204, 160)), (1.0, (246, 226, 194))]


def casque_colour(v, face):
    """A horn cube's face: the ramp up its height, fine darker streaks running up it to the tip (as the photo's horny
    sheath), the front edge's ridge a touch paler and the back edge darker, the light on the top and the front."""
    t, u = CASQUE_CELLS.get(v, (0.5, 0.0))
    for (t0, c0), (t1, c1) in zip(CASQUE_RAMP, CASQUE_RAMP[1:]):
        if t <= t1:
            f = max(0.0, (t - t0) / (t1 - t0))
            col = [c0[n] + (c1[n] - c0[n]) * f for n in range(3)]
            break
    else:
        col = list(CASQUE_RAMP[-1][1])
    a, b, c = v
    stripe = int((u + 1) * 6 + (a if face in ("north", "south", "up") else 0) * 0.5)
    m = 1.0
    if hash3(stripe + 71, 13, 29) < 0.35 and t < 0.92:
        m *= 0.9                                              # a streak up the sheath
    m *= 0.96 + 0.08 * hash3(a + 40, b + 7, c + 19)            # the grain
    if u < -0.75:
        m *= 1.05                                             # the front ridge catching the light
    elif u > 0.8:
        m *= 0.93
    m *= {"up": 1.06, "north": 1.03, "south": 0.92, "down": 0.82}.get(face, 1.0)
    return tuple(max(0, min(255, int(round(x * m)))) for x in col)


def paint_free(part, face, x, y, z, c):
    h = hash3(int(x * 3 + 50), int(y * 3 + 50), int(z * 3 + 50))
    if part == "casque":
        n = NORMAL[face]
        return casque_colour((math.floor((x - n[0] * F / 2) / F + 1e-6), math.floor((y - n[1] * F / 2) / F + 1e-6),
                              math.floor((z + HALF - n[2] * F / 2) / F + 1e-6)), face)
    if part in ("lid_upper", "lid_lower"):
        if face in ("up", "down", "north", "south"):
            return LID_RIM                                        # the lid's edges, seen in the eye as it slides
        row = math.floor((y - c["origin"][1]) / V)               # 0 the lid's bottom row
        if part == "lid_lower" and row == round(c["size"][1] / V) - 1:
            return LID_RIM                                        # the lower lid's rim, the line where the lids meet
        return FACE[4] if hash3(int(z * 3 + 50), row, 7 if part == "lid_upper" else 3) < 0.7 else FACE[3]
    if part == "pupil":
        return EYE_WHITE
    if part == "toe":
        return LEG[3] if face == "up" else (LEG[2] if h < 0.6 else LEG[1])
    if part == "toe_tip":
        front = z - c["origin"][2] < c["size"][2] * 0.5
        return CLAW if front else (LEG[3] if face == "up" else LEG[2])
    if part == "hallux":                                     # the back toe: its claw at its back end, the last cube
        tip = z - c["origin"][2] > c["size"][2] - V
        return CLAW if tip else (LEG[3] if face == "up" else LEG[2])
    return (255, 0, 255)


WORKSHOP_SHAPE = []
WORKSHOP_PARTS = {"head": ["neck_upper", "head", "jaw", "tongue"] + [f"lid_{w}_{s}" for w in ("upper", "lower")
                                                                         for s in ("left", "right")]
                          + ["pupil_left", "pupil_right"],
                  "neck": ["neck_lower"], "body": ["body"], "tail": ["tail"],
                  "wings": ["wing_left", "wing_left_tip", "wing_right", "wing_right_tip"],
                  "legs": [f"{p}_{s}" for p in ("thigh", "shank", "foot") for s in ("left", "right")]}


def feet_gap(bones):
    """How far apart the two feet are at the closest across (px), in the rest pose: the left foot's innermost corner
    against the right's. The walking clips keep it (each foot steps in its own lane, so this holds at any place one
    foot is ahead of the other)."""
    def xs(name):
        out = []
        for b in bones:
            if b["name"] != name:
                continue
            for c in b["cubes"]:
                o, sz = c["origin"], c["size"]
                for a in (0, 1):
                    for bb in (0, 1):
                        for d in (0, 1):
                            q = [o[0] + a * sz[0], o[1] + bb * sz[1], o[2] + d * sz[2]]
                            if "rotation" in c:
                                m, piv = euler(c["rotation"]), c["pivot"]
                                q = [piv[i] + sum(m[i][jj] * (q[jj] - piv[jj]) for jj in range(3)) for i in range(3)]
                            out.append(q[0])
        return out
    return min(xs("foot_left")) - max(xs("foot_right"))


def workshop_look():
    bones, rows, w, h = paint_faces(model(), TEXELS, paint)
    return bones, png(rows), w, h


def export_draft():
    """The bird's game files (model, texture, clips) into drafts/savanna (tools/mod_paths.py): the clip tools read them as
    the game would, while the game never sees them (the guineafowl is not in the game yet)."""
    bones, png_bytes, w, h = workshop_look()
    write_assets({"geo/entity/helmeted_guineafowl.geo.json": geo("helmeted_guineafowl", bones, w, h, (1.4, 1.4, [0, 0.6, 0])),
                  "textures/entity/helmeted_guineafowl.png": png_bytes,
                  "animations/entity/helmeted_guineafowl.animation.json": animations(clips())}, mod="savanna", draft=True)


if __name__ == "__main__":
    if "game" in sys.argv[1:]:
        export_draft()
        sys.exit()
    bones = model()
    n = sum(len(b["cubes"]) for b in bones)
    _, _, w, h = paint_faces(bones, TEXELS, paint)
    clashes = face_clashes(bones)
    print(f"{len(bones)} bones, {n} boxes, texture {w}x{h}, face clashes: {len(clashes)}, "
          f"feet {feet_gap(bones):.2f} px apart at the closest")
    for b in bones:
        print(f"   {b['name']:16s} {len(b['cubes']):4d}")
    for cl in clashes[:10]:
        print("   clash", cl)
