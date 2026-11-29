"""The scrub hare's model maker (the model workshop, the 3D shape and its detail; the restart, 2026-11-28). Built from the
user's one picture (references/inspiration/scrub_hare.png) and the brief beside it: the hare sitting at rest, 0.81
blocks nose to tail, 0.84 to the ear tips, drawn at its real game size (no scale in the renderer).

    python tools/scrub_hare_models.py                        boxes and bones
    python tools/workshop.py snapshot scrub_hare --note "..." keep this build as the next version
    python tools/workshop.py angles scrub_hare               the model beside the picture from the picture's own angles
    python tools/workshop.py versions scrub_hare             the versions page with Compare against the picture

Why it is built this way (the first try, deleted 2026-11-28, was the flat side outline pushed sideways in upright
stair steps, and looked like a block): the picture's hare is a few big boxes, many of them TURNED. So here the thigh
is one slab tilted over the long foot, the front legs lean, the head is a tilted box with a sloping nose bridge, the
ears are thin cups raked back and splayed; only the trunk is upright boxes, its back stepping down to the rump in hare
pixels and its top edges cut in, as the picture's is.

Units are Minecraft model pixels (16 a block), the head to -Z, up +Y, left +X, as every maker. Shapes are written
along the body as s, the distance back from the snout tip (0) to the tail's end (13): z = s - 6.5. The hare's own cube
is half a model pixel (32 a block), one texture pixel each. A turn is (pitch, yaw, roll) in degrees: pitch over 0
tips the nose end down (a box's top leans to the head), roll over 0 leans the top to the left; mirrored for the right.
Plain colours with a faint grain a hare pixel big; the fur's pattern is the paint stage.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from model_parts import face_clashes, hash3, paint_faces, png, rot_cube, world_point   # noqa: E402

LENGTH = 13.0
TEXELS = 2                                # texture pixels a model pixel: one a hare pixel

# --- shape numbers (the workshop's sliders) ---------------------------------------------------------------------------
HEAD_TILT = 8.0         # the head box, nose down (degrees)
BRIDGE = 43.0           # the nose bridge's slope
FACE_TAPER = 13.0       # how fast the face closes in from the eyes to the nose, seen from above
EAR_RAKE = 8.0          # the ears leaning back
EAR_SPLAY = 9.0         # the ears leaning out
EAR_TURN = 22.0         # the ears' open side turned from straight out toward the front
THIGH_TILT = 22.0       # the thigh slab, its front end down
LEG_LEAN = 21.0         # the front legs, feet forward of the shoulders
HAUNCH = 2.25           # how far out the thigh slab's outside lies (half the width over the haunches)


def z_of(s):
    return s - LENGTH / 2


def box(x0, x1, y0, y1, s0, s1, part, turn=None, about=None):
    """A box across x0..x1, up y0..y1, along s0..s1 (back from the snout); turn (pitch, yaw, roll) about the point
    `about` (x, y, s), its own middle when left out."""
    lo, hi = [x0, y0, z_of(s0)], [x1, y1, z_of(s1)]
    pivot = [about[0], about[1], z_of(about[2])] if about else None
    return rot_cube(lo, hi, part, rotation=list(turn) if turn else None, pivot=pivot)


def wedge(x0, x1, y0, y1, s0, s1, part, pitch, pitch_about, yaw, yaw_about):
    """A box pitched about one point and then swung (yaw) about an upright line through another: a side of the head,
    sloping with the nose bridge and closing in toward the nose. A box has one turning point, so it is slid first
    to where the pitch about its own point would have put it."""
    c = [pitch_about[0], pitch_about[1], z_of(pitch_about[2])]
    p = [yaw_about[0], yaw_about[1], z_of(yaw_about[2])]
    v = [a - b for a, b in zip(c, p)]
    back = world_point({"rotation": [-pitch, 0, 0], "pivot": [0, 0, 0]}, *v)
    d = [a - b for a, b in zip(back, v)]
    lo = [x0 + d[0], y0 + d[1], z_of(s0) + d[2]]
    hi = [x1 + d[0], y1 + d[1], z_of(s1) + d[2]]
    return rot_cube(lo, hi, part, rotation=[pitch, yaw, 0], pivot=p)


def mirrored(c):
    """The same box on the right side."""
    m = {k: (list(v) if isinstance(v, list) else v) for k, v in c.items()}
    m["origin"][0] = round(-(c["origin"][0] + c["size"][0]), 3)
    if "rotation" in c:
        rx, ry, rz = c["rotation"]
        m["rotation"] = [rx, -ry, -rz]
        m["pivot"][0] = -c["pivot"][0]
    m["_side"] = "right"
    return m


def both(cubes, *made):
    """Adds left boxes and their mirrors: {side: [boxes]}."""
    for c in made:
        c["_side"] = "left"
        cubes.setdefault("left", []).append(c)
        cubes.setdefault("right", []).append(mirrored(c))


def trunk(cubes, s0, s1, bottom, top, hw, part="fur", cut=0.5):
    """A piece of the trunk with its top and bottom edges cut in by a hare pixel (the picture's rounded back)."""
    cubes.append(box(-(hw - cut), hw - cut, bottom, top, s0, s1, part))
    for a, b in ((hw - cut, hw), (-hw, -(hw - cut))):                # the two sides, beside the middle (never over it:
        cubes.append(box(a, b, bottom + cut, top - cut, s0, s1, part))  # faces in one plane would flicker)


def point(c, x, y, s):
    """Where a point of a turned box ends up (model space)."""
    return list(world_point(c, x, y, z_of(s)))


# --- the bones' joints (model space: across, up, s along) -------------------------------------------------------------
WAIST = (0.0, 5.5, 8.0)
NECK = (0.0, 6.75, 5.0)
HEAD = (0.0, 8.0, 4.0)
JAW = (0.0, 6.9, 2.75)
NOSE = (0.0, 7.5, 0.4)
TAIL = (0.0, 3.0, 12.25)
HIP = (1.75, 4.75, 9.75)
KNEE = (1.75, 1.5, 8.5)
HOCK = (1.75, 0.75, 10.75)
SHOULDER = (0.9, 4.5, 5.35)
WRIST = (0.9, 0.75, 4.0)
EAR = (0.6, 9.3, 3.5)                     # an ear's base (left)
EAR_BEND = 11.3                           # where the ear's tip bone starts, before the ear is raked and splayed


def at(j, s=1):
    return [s * j[0], j[1], z_of(j[2])]


def model():
    # --- the trunk: upright boxes, the back level from the shoulders, stepping down to the rump ----------------------
    chest, hips = [], []
    # (one width from the shoulders to the rump: steps in width read as armour plates; the haunches make the rear wide)
    trunk(chest, 4.75, 5.5, 3.5, 7.5, 1.75)
    trunk(chest, 5.5, 8.0, 4.0, 8.0, 1.75)
    chest.append(box(-1.0, 1.0, 3.25, 4.5, 4.85, 6.5, "belly"))                      # the brisket between the legs
    # the bib: the chest's front, a slab leaning with the throat
    chest.append(box(-1.25, 1.25, 3.9, 7.0, 3.1, 4.85, "bib", (19, 0, 0)))
    trunk(hips, 8.0, 9.5, 3.0, 8.0, 1.75)
    trunk(hips, 9.5, 10.5, 2.0, 7.5, 1.75)
    trunk(hips, 10.5, 11.0, 1.5, 7.0, 1.75)
    trunk(hips, 11.0, 11.5, 1.5, 6.5, 1.75)
    trunk(hips, 11.5, 12.0, 1.5, 6.0, 1.75)
    trunk(hips, 12.0, 12.5, 2.0, 5.5, 1.5)
    # the pale belly hanging to the knees, in front of the thighs and tilted as they are
    hips.append(box(-1.25, 1.25, 2.2, 4.4, 7.0, 9.0, "belly", (THIGH_TILT, 0, 0), (0.0, 3.25, 9.35)))

    neck = [box(-1.0, 1.0, 6.25, 7.9, 3.25, 5.6, "fur")]

    # --- the head: a box tilted nose down, the muzzle under a sloping bridge -------------------------------------------
    tilt, mid = (HEAD_TILT, 0, 0), (0.0, 8.1, 3.2)
    head = [box(-1.25, 1.25, 6.9, 9.35, 1.9, 4.5, "fur", tilt, mid),
            box(-0.75, 0.75, 6.65, 7.75, 0.3, 2.25, "muzzle"),
            box(-0.75, 0.75, 7.6, 8.6, 0.35, 2.6, "fur", (BRIDGE, 0, 0))]
    # the face closes in from the eyes to the nose (a wedge seen from above): each side a slab of the bridge and a
    # cheek plate under it, both swung in toward the nose
    sides = {}
    both(sides, wedge(0.5, 1.25, 7.6, 8.6, 0.35, 2.6, "fur", BRIDGE, (0.0, 8.1, 1.475), FACE_TAPER, (1.25, 8.1, 2.4)),
         box(0.75, 1.25, 6.7, 7.9, 0.5, 2.4, "cheek", (0, FACE_TAPER, 0), (1.25, 7.3, 2.4)),
         # the brow: a ridge over the eye, running down toward the nose, the eye in its shade
         box(1.05, 1.4, 8.9, 9.2, 1.75, 3.25, "brow", (28, 0, 0)))
    head += sides["left"] + sides["right"]
    # the whiskers: three a side, fanned up, level and down and swept back, on their own bones to twitch
    whiskers = {}
    root = (0.75, 7.2, 0.8)
    both(whiskers, *[box(0.75, 2.4, 7.15, 7.25, 0.75, 0.85, "whisker", (0, -18, roll), root) for roll in (-16, 2, 20)])
    for s in (1, -1):                                                   # the eye on the head box
        a, b = (1.0, 1.3) if s > 0 else (-1.3, -1.0)
        eye = box(a, b, 7.9, 8.9, 1.95, 2.95, "eye", tilt, mid)
        spot = world_point(eye, a, 8.65, z_of(2.2))                      # the eye's upper front hare pixel
        eye["_glint"] = lambda x, y, z, spot=spot: abs(y - spot[1]) < 0.26 and abs(z - spot[2]) < 0.26
        eye["_mid"] = world_point(eye, a, 8.4, z_of(2.45))
        head.append(eye)
    nose = [box(-0.4, 0.4, 7.25, 7.7, 0.15, 0.4, "nose")]
    jaw = [box(-0.6, 0.6, 6.5, 7.0, 0.5, 2.75, "chin")]

    # --- the ears: thin cups, built upright with the open side out, then turned, raked back and splayed ---------------
    ears = {}
    ear_turn = (-EAR_RAKE, EAR_TURN, EAR_SPLAY)
    # the blade widens up its length (to the back), then its front corner is cut away to the tip, as the picture's
    # (shape detail: the cup's two rims stand a little off the inside, the front one pale, the back one dark)
    for bone, made in (("ear", [box(0.35, 0.85, 9.2, 10.25, 2.75, 4.3, "ear"),
                                box(0.35, 0.85, 10.25, EAR_BEND, 2.7, 4.6, "ear"),
                                box(0.85, 1.1, 9.2, 10.0, 3.0, 4.0, "ear_roll"),                # the rolled base
                                box(0.85, 1.0, 10.0, EAR_BEND, 2.7, 3.0, "ear_rim"),
                                box(0.85, 1.0, 10.0, EAR_BEND, 4.3, 4.6, "ear_rim")]),
                       ("ear_tip", [box(0.35, 0.85, EAR_BEND, 12.5, 2.6, 4.9, "ear"),
                                    box(0.35, 0.85, 12.5, 13.2, 2.6, 5.0, "ear"),
                                    box(0.35, 0.85, 13.2, 13.7, 3.4, 5.0, "ear"),
                                    box(0.85, 1.0, EAR_BEND, 13.2, 2.6, 2.9, "ear_rim"),
                                    box(0.85, 1.0, EAR_BEND, 13.2, 4.6, 4.9, "ear_rim")])):
        cubes = {}
        for c in made:
            c["rotation"] = [round(v, 3) for v in ear_turn]
            c["pivot"] = [EAR[0], EAR[1], z_of(EAR[2])]
        both(cubes, *made)
        ears[bone] = cubes
    bend_at = point(ears["ear"]["left"][0], 0.6, EAR_BEND, 3.5)          # the tip bone's joint, on the turned ear

    tail = [box(-0.875, 0.875, 1.75, 3.5, 11.75, 12.75, "tail"),
            box(-0.625, 0.625, 2.25, 3.25, 12.75, 13.0, "tail")]

    # --- the hind legs: the thigh a tilted slab over the shin and the long foot ---------------------------------------
    thigh, shin, foot = {}, {}, {}
    slab = (THIGH_TILT, 0, 0)
    mid = (0.0, 3.25, 9.35)
    both(thigh, box(HAUNCH - 1.0, HAUNCH, 1.5, 5.0, 7.6, 11.1, "fur", slab, mid))
    both(shin, box(1.3, 2.0, 1.25, 1.6, 8.5, 10.75, "fur"))
    both(foot, box(1.25, 2.25, 0.0, 1.25, 6.5, 10.75, "paw"),
         box(1.25, 2.25, 0.0, 0.75, 6.0, 6.5, "paw"))                                   # the toes

    # --- the front legs: leaning posts, the paws flat ------------------------------------------------------------------
    upper, lower, paw = {}, {}, {}
    lean, elbow = (-LEG_LEAN, 0, 0), (0.875, 2.65, 4.62)
    both(upper, box(0.5, 1.25, 2.65, 4.55, 4.0, 5.25, "fur", lean, elbow))
    both(lower, box(0.5, 1.25, 0.75, 2.65, 4.0, 5.25, "fur", lean, elbow))
    both(paw, box(0.375, 1.375, 0.0, 0.75, 3.0, 4.6, "paw"),
         box(0.375, 1.375, 0.0, 0.5, 2.8, 3.0, "paw"))                                   # the toes

    def leg(side, s):
        return [
            {"name": f"thigh_{side}", "parent": "hips", "pivot": at(HIP, s), "cubes": thigh[side]},
            {"name": f"shin_{side}", "parent": f"thigh_{side}", "pivot": at(KNEE, s), "cubes": shin[side]},
            {"name": f"foot_{side}", "parent": f"shin_{side}", "pivot": at(HOCK, s), "cubes": foot[side]},
            {"name": f"front_upper_{side}", "parent": "chest", "pivot": at(SHOULDER, s), "cubes": upper[side]},
            {"name": f"front_lower_{side}", "parent": f"front_upper_{side}",
             "pivot": [s * elbow[0], elbow[1], z_of(elbow[2])], "cubes": lower[side]},
            {"name": f"front_paw_{side}", "parent": f"front_lower_{side}", "pivot": at(WRIST, s), "cubes": paw[side]},
        ]

    def ear(side, s):
        return [
            {"name": f"ear_{side}", "parent": "head", "pivot": at(EAR, s), "cubes": ears["ear"][side]},
            {"name": f"ear_{side}_tip", "parent": f"ear_{side}", "pivot": [s * bend_at[0], bend_at[1], bend_at[2]],
             "cubes": ears["ear_tip"][side]},
        ]
    return [
        {"name": "root", "pivot": [0, 0, 0], "cubes": []},
        {"name": "hips", "parent": "root", "pivot": at(WAIST), "cubes": hips},
        {"name": "chest", "parent": "hips", "pivot": at(WAIST), "cubes": chest},
        {"name": "neck", "parent": "chest", "pivot": at(NECK), "cubes": neck},
        {"name": "head", "parent": "neck", "pivot": at(HEAD), "cubes": head},
        {"name": "jaw", "parent": "head", "pivot": at(JAW), "cubes": jaw},
        {"name": "nose", "parent": "head", "pivot": at(NOSE), "cubes": nose},
        {"name": "whiskers_left", "parent": "head", "pivot": [root[0], root[1], z_of(root[2])],
         "cubes": whiskers["left"]},
        {"name": "whiskers_right", "parent": "head", "pivot": [-root[0], root[1], z_of(root[2])],
         "cubes": whiskers["right"]},
        *ear("left", 1), *ear("right", -1),
        {"name": "tail", "parent": "hips", "pivot": at(TAIL), "cubes": tail},
        *leg("left", 1), *leg("right", -1),
    ]


# --- plain colours (the paint stage comes later: the grizzled fur, the ginger nape, the black on the tail) ------------
PLAIN = {
    "fur": (152, 113, 80),         # warm brown, the back and sides
    "top": (120, 90, 68),          # the darker back, seen from above
    "under": (226, 214, 196),      # the pale chin, bib and belly
    "paw": (196, 168, 136),        # the pale feet
    "muzzle": (186, 150, 116),
    "pink": (200, 132, 112),       # inside the ears
    "tip": (58, 42, 34),           # the dark ear tips
    "eye": (40, 22, 14),
    "glint": (236, 232, 222),      # the light in the eye, one hare pixel, up and to the front
    "brow": (104, 76, 56),
    "nose": (62, 42, 34),
    "tail": (236, 230, 220),
    "whisker": (240, 236, 226),
    "rim_front": (176, 142, 110),  # the ear's pale front rim
    "rim_back": (84, 60, 46),      # and its dark back rim
}
EAR_DARK_FROM = 12.6               # the ears' dark tips start here (model y)
GRAIN = 0.07                       # how far a hare pixel's shade strays from its colour


def plain_colour(c, face, x, y, z):
    part, bone = c["_part"], c["_bone"]
    if part in ("ear", "ear_rim", "ear_roll"):
        outward = "east" if c.get("_side") == "left" else "west"
        if y >= EAR_DARK_FROM:
            base = PLAIN["tip"]
        elif part == "ear" and face == outward:
            base = PLAIN["pink"]                    # the cup's inside
        elif part == "ear_rim":
            base = PLAIN["rim_front"] if c["size"][2] and c["origin"][2] < z_of(3.5) else PLAIN["rim_back"]
        else:
            base = PLAIN["fur"]
    elif part == "cheek":
        base = PLAIN["muzzle"] if z < z_of(1.6) else PLAIN["fur"]
    elif part in ("eye", "nose", "paw", "tail", "muzzle", "brow", "whisker"):
        base = PLAIN[part]
    elif part in ("bib", "belly", "chin"):
        base = PLAIN["under"] if face != "up" else PLAIN["fur"]
        if part == "bib" and face in ("east", "west", "south"):
            base = PLAIN["fur"]
    elif face == "down" and bone in ("chest", "hips", "neck", "head"):
        base = PLAIN["under"]
    elif face == "up" and bone in ("chest", "hips", "neck"):
        base = PLAIN["top"]
    else:
        base = PLAIN["fur"]
    if part == "eye":
        lit = face in ("east", "west") and c["_glint"](x, y, z)
        return PLAIN["glint"] if lit else base
    if part in ("nose", "whisker"):
        return base
    k = 1 + GRAIN * (2 * hash3(math.floor(x * 2 + 0.01), math.floor(y * 2 + 0.01), math.floor(z * 2 + 0.01)) - 1)
    return tuple(min(255, v * k) for v in base)


# --- the paint (the workshop's paint stage): the picture's grizzled fur, one texture pixel a hare pixel ---------------
# Each hare pixel takes its place's colour and is then nudged, or swapped for a dark or a pale fleck, by a fixed
# scatter (the same pixel always the same), in single pixels and in soft patches two or three pixels wide, as the
# picture's fur is. Places: the back dark and heavily flecked, the sides warm brown, the lower sides and legs paler
# tan, the chin, bib and belly off-white; a ginger nape behind the ears and black on top of the tail (the brief's two
# real details); the ears pink inside with a pale front rim, a dark back rim and dark tips.
FUR = {
    "back": ((100, 73, 56), (58, 42, 34), (150, 112, 82), 0.32, 0.22),      # colour, its darkest, its palest, how
    "side": ((142, 101, 72), (84, 60, 46), (182, 142, 106), 0.26, 0.24),    # far a pixel may go to each (times 3)
    "low": ((164, 130, 98), (120, 90, 66), (196, 166, 134), 0.16, 0.24),
    "leg": ((168, 134, 100), (128, 98, 72), (198, 170, 138), 0.16, 0.22),
    "pale": ((234, 224, 210), (208, 194, 176), (246, 240, 230), 0.12, 0.20),
    "paw": ((204, 176, 142), (176, 146, 112), (224, 202, 172), 0.10, 0.18),
    "muzzle": ((192, 154, 118), (160, 122, 90), (214, 184, 150), 0.10, 0.18),
    "nape": ((158, 108, 70), (112, 76, 52), (184, 134, 92), 0.18, 0.18),
    "ear": ((138, 102, 74), (96, 70, 52), (166, 126, 92), 0.18, 0.14),
    "pink": ((204, 138, 118), (182, 114, 98), (220, 160, 138), 0.14, 0.20),
    "tip": ((56, 40, 33), (40, 28, 24), (78, 56, 44), 0.20, 0.12),
    "tail": ((238, 232, 222), (216, 206, 192), (246, 242, 234), 0.10, 0.20),
    "tail_top": ((52, 40, 36), (36, 28, 26), (74, 56, 46), 0.15, 0.10),
}


def fleck(place, x, y, z):
    base, dark, pale, p_dark, p_pale = FUR[place]
    ix, iy, iz = (math.floor(v * 2 + 0.01) for v in (x, y, z))
    one = hash3(ix, iy, iz)                                   # this pixel
    patch = hash3(ix // 2 + 91, iy // 2 + 17, iz // 3 + 53)   # its patch (longer along the body, as fur lies)
    v = round((0.72 * one + 0.28 * patch) * 6) / 6            # seven shades from darkest to palest, the middle commonest
    if v < 0.5:
        return blend(base, dark, (0.5 - v) * 2 * min(1.0, p_dark * 3))
    return blend(base, pale, (v - 0.5) * 2 * min(1.0, p_pale * 3))


def blend(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(p + (q - p) * t for p, q in zip(a, b))


def trunk_place(face, y, scatter):
    """The trunk's fur by height: the dark back over the top and down the upper sides, warm sides, paler low down;
    the borders ragged (scatter 0 to 1 moves them by a hare pixel)."""
    if face == "up":
        return "back"
    edge = (scatter - 0.5) * 1.0
    if y > 6.6 + edge:
        return "back"
    if y > 4.4 + edge:
        return "side"
    return "low"


def painted_colour(c, face, x, y, z):
    part, bone, s = c["_part"], c["_bone"], z + LENGTH / 2
    scatter = hash3(math.floor(x * 2) + 31, math.floor(y * 2) + 5, math.floor(z * 2) + 11)
    if part == "eye":
        if face in ("east", "west"):
            if c["_glint"](x, y, z):
                return PLAIN["glint"]
            low_back = y < c["_mid"][1] and z > c["_mid"][2]
            return (112, 66, 34) if low_back else (38, 20, 12)      # the amber-brown iris showing at the lower back
        return (38, 20, 12)
    if part == "nose":
        return (58, 38, 32)
    if part == "whisker":
        return PLAIN["whisker"]
    if part == "brow":
        return fleck("tip", x, y, z) if face != "down" else (50, 36, 30)
    if part in ("ear", "ear_rim", "ear_roll"):
        outward = "east" if c.get("_side") == "left" else "west"
        if y >= EAR_DARK_FROM + (scatter - 0.5) * 0.5:
            return fleck("tip", x, y, z)
        if part == "ear_rim":
            return fleck("muzzle" if c["origin"][2] < z_of(3.5) else "tip", x, y, z)
        if part == "ear" and face == outward:
            return fleck("pink", x, y, z)
        if part == "ear_roll":
            return fleck("muzzle", x, y, z)
        return fleck("ear", x, y, z)
    if part == "tail":
        return fleck("tail_top" if face == "up" else "tail", x, y, z)
    if part == "paw":
        return fleck("paw", x, y, z)
    if part == "chin":
        return fleck("pale", x, y, z)
    if part == "muzzle":
        if face == "north" or s < 0.9:                     # round the nose: pale
            return fleck("pale" if y < 7.3 or abs(x) > 0.4 else "muzzle", x, y, z)
        return fleck("muzzle" if face != "down" else "pale", x, y, z)
    if part == "cheek":
        return fleck("muzzle" if s < 1.4 + scatter * 0.6 else "side", x, y, z)
    if part == "bib":
        if face == "north":
            return fleck("pale" if abs(x) < 0.9 + scatter * 0.3 else "low", x, y, z)   # ragged edges into the fur
        if face == "down":
            return fleck("pale", x, y, z)
        return fleck("low" if y < 6.0 else "side", x, y, z)
    if part == "belly":
        return fleck("pale" if face != "up" else "low", x, y, z)
    if bone == "head":
        if face == "up" or y > 8.9:
            return fleck("nape" if s > 4.1 else "back", x, y, z)
        if face == "down":
            return fleck("pale", x, y, z)
        if face == "south":
            return fleck("nape" if y > 8.2 else "side", x, y, z)
        # a pale ring before and under the eye, as the picture's
        if face in ("east", "west") and 1.2 < s < 2.0 and 7.6 < y < 8.8:
            return fleck("muzzle", x, y, z)
        return fleck("side" if y > 7.4 + (scatter - 0.5) * 0.5 else "low", x, y, z)
    if bone == "neck":
        return fleck("nape" if face == "up" else "side", x, y, z)
    if bone in ("chest", "hips"):
        if face == "down":
            return fleck("pale", x, y, z)
        return fleck(trunk_place(face, y, scatter), x, y, z)
    if bone.startswith("thigh"):
        if face == "down":
            return fleck("pale", x, y, z)
        return fleck("side" if y > 2.6 + (scatter - 0.5) * 1.2 else "low", x, y, z)
    if bone.startswith("shin"):
        return fleck("low", x, y, z)
    if bone.startswith("front_"):
        return fleck("leg" if y > 1.6 + (scatter - 0.5) else "paw", x, y, z)
    return fleck("side", x, y, z)


LOOKS = {"plain": plain_colour, "painted": painted_colour}
WORKSHOP_LOOK = "painted"
WORKSHOP_SHAPE = [
    ("HEAD_TILT", "Head tilt, nose down (degrees)", 0.0, 30.0, 1.0),
    ("BRIDGE", "Nose bridge slope (degrees)", 20.0, 50.0, 1.0),
    ("FACE_TAPER", "Face closing in to the nose (degrees)", 0.0, 20.0, 1.0),
    ("EAR_RAKE", "Ears leaning back (degrees)", 0.0, 30.0, 1.0),
    ("EAR_SPLAY", "Ears leaning out (degrees)", 0.0, 30.0, 1.0),
    ("EAR_TURN", "Ears' open side turned to the front (degrees)", 0.0, 90.0, 2.0),
    ("THIGH_TILT", "Thigh slab tilt (degrees)", 0.0, 40.0, 1.0),
    ("LEG_LEAN", "Front legs' lean (degrees)", 0.0, 35.0, 1.0),
    ("HAUNCH", "Haunches, half width (model pixels)", 1.75, 2.75, 0.25),
]
WORKSHOP_PARTS = {"head": ["neck", "head", "jaw", "nose", "whiskers_left", "whiskers_right"],
                  "ears": ["ear_left", "ear_left_tip", "ear_right", "ear_right_tip"],
                  "body": ["hips", "chest"], "tail": ["tail"],
                  "front legs": [f"front_{p}_{s}" for p in ("upper", "lower", "paw") for s in ("left", "right")],
                  "hind legs": [f"{p}_{s}" for p in ("thigh", "shin", "foot") for s in ("left", "right")]}


def workshop_look():
    bones, rows, w, h = paint_faces(model(), TEXELS, LOOKS[WORKSHOP_LOOK], world_coords=True)
    return bones, png(rows), w, h


def main():
    bones = model()
    n = sum(len(b["cubes"]) for b in bones)
    turned = sum(1 for b in bones for c in b["cubes"] if "rotation" in c)
    print(f"scrub hare: {n} boxes ({turned} turned) on {len(bones)} bones (budget 150, small animal)")
    for b in bones:
        print(f"  {b['name']:18} {len(b['cubes']):3} boxes  parent {b.get('parent', '-'):16} pivot "
              f"{[round(v, 2) for v in b['pivot']]}")
    _, _, w, h = paint_faces(bones, TEXELS, LOOKS[WORKSHOP_LOOK], world_coords=True)
    print(f"texture {w} x {h}")
    clashes = face_clashes(bones)
    print(f"faces in one plane (would flicker): {len(clashes)}")
    for a, b, face, where in clashes:
        print(f"  {a} / {b}: {face} at {where}")


if __name__ == "__main__":
    main()
