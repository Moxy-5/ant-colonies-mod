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

from model_parts import (animations, clip, euler, face_clashes, geo, hash3, mat_mul, mat_vec, paint_faces,   # noqa: E402
                         png, rot_cube, vadd, vsub, world_point, write_assets)
from motion_kit import TurnPath, arc_note, ease, path_note, pulse, spline, travel   # noqa: E402

LENGTH = 13.0
TEXELS = 2                                # texture pixels a model pixel: one a hare pixel

# --- shape numbers (the workshop's sliders) ---------------------------------------------------------------------------
HEAD_TILT = 8.0         # the head box, nose down (degrees)
BRIDGE = 43.0           # the nose bridge's slope
FACE_TAPER = 13.0       # how fast the face closes in from the eyes to the nose, seen from above
EAR_RAKE = 8.0          # the ears leaning back
EAR_SPLAY = 9.0         # the ears leaning out
EAR_TURN = 22.0         # the ears' open side turned from straight out toward the front
THIGH_TILT = 22.0       # the thigh slab, its front end down (the picture's: 21 to 27)
BELLY_TILT = 27.0       # the pale belly before the thighs
LEG_LEAN = 12.0         # the front legs, feet forward of the shoulders
HAUNCH = 2.25           # how far out the thigh slab's outside lies (half the width over the haunches)
HAUNCH_THICK = 1.3      # the slab's thickness (the picture's leg seen from behind: 1.45)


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
SPINE = (0.0, 8.0, 8.0)                   # where the back bends: on top, at the seam of chest and hips
NECK = (0.0, 6.75, 5.0)
HEAD = (0.0, 8.0, 4.0)
JAW = (0.0, 6.9, 2.75)
NOSE = (0.0, 7.5, 0.4)
TAIL = (0.0, 3.0, 12.25)
SHOULDER = (0.75, 5.3, 5.2)
# the hind leg, measured on the picture's side view (model pixels, s back from the snout, sitting):
SLAB = (3.0, 3.2)                         # the haunch slab, along and tall (the picture's: 3.0 by 3.1)
KNEE_TOP = (0.0, 4.2, 7.0)                # its top front corner (the picture's: s 7.0, 4.15 up)
HIP = (1.75, 5.0, 9.75)                   # the hip, inside the slab's top back corner
KNEE = (1.6, 3.55, 7.75)                  # the knee, inside its front
ANKLE = (1.6, 1.15, 10.15)                # the ankle, over the heel
SHIN_THICK = 1.1
FOOT_WIDE = 1.3                           # the hind foot across (the picture's heel from behind: 1.45)
HEEL = 10.55                              # the heel's back (s; the picture's: 10.4)
HIND_TOES = 5.4                           # where the hind toes end (s), sitting (the picture's: 5.35)
TOE_LONG = 0.55                           # the toes, a little lower than the foot
FRONT_TOES = 2.7                          # and the front toes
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
    # a plug inside the seam (hidden at rest): when the back bends there the gap shows fur, never the inside
    trunk(chest, 7.6, 8.6, 4.06, 7.94, 1.69)
    trunk(hips, 9.5, 10.5, 2.0, 7.5, 1.75)
    trunk(hips, 10.5, 11.0, 1.5, 7.0, 1.75)
    trunk(hips, 11.0, 11.5, 1.5, 6.5, 1.75)
    trunk(hips, 11.5, 12.0, 1.5, 6.0, 1.75)
    trunk(hips, 12.0, 12.5, 2.0, 5.5, 1.5)
    # the pale belly hanging to the knees, in front of the thighs and tilted as they are
    # (its bottom at 2.9, so it ends where the picture's does, at the slab's front and 2 up: lower it showed as a pale
    # slab of its own once the haunch was made the picture's size)
    hips.append(box(-1.25, 1.25, 2.9, 4.4, 7.0, 9.0, "belly", (BELLY_TILT, 0, 0), (0.0, 3.25, 9.35)))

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

    # --- the hind legs (remade again 2026-11-28, measured on the picture's sitting hare) --------------------------------
    # The haunch a squarish slab tilted from the knee up to the hip; the shin folded under it from the knee back down
    # to the ankle, hidden but for its lower end; the long foot flat on the ground, a thick heel standing on its back
    # end behind the ankle, so the haunch, hock and heel read as one solid leg down to the ground (the picture's). The
    # first remake showed a long slender shin under the slab and a narrow plank of a foot sticking out under the tail.
    thigh, shin, foot = {}, {}, {}
    inner = HAUNCH - HAUNCH_THICK
    slab, top = (THIGH_TILT, 0, 0), (0.0, KNEE_TOP[1], KNEE_TOP[2])           # turned about its top front corner
    ks, ky = KNEE_TOP[2], KNEE_TOP[1]
    both(thigh, box(inner, HAUNCH, ky - SLAB[1], ky, ks, ks + SLAB[0], "fur", slab, top))
    run, fall = ANKLE[2] - KNEE[2], KNEE[1] - ANKLE[1]
    slope, long_ = math.degrees(math.atan2(fall, run)), math.hypot(run, fall)
    both(shin, box(inner + 0.1, HAUNCH - 0.1, KNEE[1] - SHIN_THICK / 2, KNEE[1] + SHIN_THICK / 2,
                   KNEE[2], KNEE[2] + long_ + 0.2, "leg", (-slope, 0, 0), (0.0, KNEE[1], KNEE[2])))
    w0, w1 = HAUNCH - FOOT_WIDE - 0.03, HAUNCH + 0.03                        # the foot a little wider than the slab
    both(foot, box(w0, w1, 0.0, 1.0, HIND_TOES + TOE_LONG, HEEL, "paw"),
         box(inner + 0.05, HAUNCH - 0.05, 1.0, 2.2, HEEL - 0.8, HEEL - 0.07, "heel"),     # the heel, up behind the ankle
         box(w0 + 0.05, (w0 + w1) / 2 - 0.05, 0.0, 0.75, HIND_TOES, HIND_TOES + TOE_LONG, "paw"),  # the toes, two
         box((w0 + w1) / 2 + 0.05, w1 - 0.05, 0.0, 0.75, HIND_TOES, HIND_TOES + TOE_LONG, "paw"))  # stubby blocks

    # --- the front legs: long slender posts leaning a little, feet forward, the paws flat with two toe blocks ---------
    # (the upper half mostly inside the chest at rest: it comes out as the leg swings, like a shoulder)
    upper, lower, paw = {}, {}, {}
    lean, top = (-LEG_LEAN, 0, 0), (0.0, SHOULDER[1], SHOULDER[2])
    half = (SHOULDER[1] - 0.7) / 2.0 / math.cos(math.radians(LEG_LEAN))
    post = box(0.25, 1.25, SHOULDER[1] - half, SHOULDER[1] + 0.2, SHOULDER[2] - 0.55, SHOULDER[2] + 0.55, "fur", lean, top)
    fore = box(0.25, 1.25, SHOULDER[1] - 2 * half, SHOULDER[1] - half, SHOULDER[2] - 0.55, SHOULDER[2] + 0.55, "leg",
               lean, top)
    both(upper, post)
    both(lower, fore)
    elbow = point(post, SHOULDER[0], SHOULDER[1] - half, SHOULDER[2])
    wrist = point(fore, SHOULDER[0], SHOULDER[1] - 2 * half, SHOULDER[2])
    ws = 6.5 + wrist[2]
    both(paw, box(0.2, 1.3, 0.0, 0.7, FRONT_TOES + 0.25, ws + 0.6, "paw"),
         box(0.2, 0.65, 0.0, 0.5, FRONT_TOES, FRONT_TOES + 0.25, "paw"),                 # the toes, two blocks
         box(0.85, 1.3, 0.0, 0.5, FRONT_TOES, FRONT_TOES + 0.25, "paw"))

    def leg(side, s):
        def j(pt):
            return [s * pt[0], pt[1], pt[2]]
        return [
            {"name": f"thigh_{side}", "parent": "hips", "pivot": at(HIP, s), "cubes": thigh[side]},
            {"name": f"shin_{side}", "parent": f"thigh_{side}", "pivot": at(KNEE, s), "cubes": shin[side]},
            {"name": f"foot_{side}", "parent": f"shin_{side}", "pivot": at(ANKLE, s), "cubes": foot[side]},
            {"name": f"front_upper_{side}", "parent": "chest", "pivot": at(SHOULDER, s), "cubes": upper[side]},
            {"name": f"front_lower_{side}", "parent": f"front_upper_{side}", "pivot": j(elbow), "cubes": lower[side]},
            {"name": f"front_paw_{side}", "parent": f"front_lower_{side}", "pivot": j(wrist), "cubes": paw[side]},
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
        {"name": "chest", "parent": "hips", "pivot": at(SPINE), "cubes": chest},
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
    if bone.startswith("foot"):
        # the hind foot tan as the leg, as the picture's (it read as a pale plank), the toes and sole pale, the heel's
        # end the hock's darker fur
        if part == "heel" or s > HEEL - 1.0 + scatter * 0.5:
            return fleck("low", x, y, z)
        return fleck("paw" if face in ("down", "north") else "leg", x, y, z)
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
    if bone.startswith("shin") or part == "heel":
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


# --- the clips (the animations stage, 2026-11-28) ---------------------------------------------------------------------
# The sheet's six poses first: sitting alert (idle), crouched with the ears laid back (rest), and the hop's start, air
# and landing and the run (hop and run, both loops of one bound: the front paws land, the long hind feet swing up past
# them and push, a flight with the body stretched out). Fun first, a real hare's ideas: the back hunches as the hind
# feet come under and stretches in the flight, the head rides level, the ears lie back in the air a beat late, the white
# tail flashes up. Every number is my pick, judged on the strips (python tools/clip_check.py scrub_hare --times ...).
# The legs are solved in the body's side plane (every body turn here is a pitch, so the turns of a leg's pieces add
# up): the toe is put on its spot, the foot turned heel up as asked, the two pieces above it bent to reach.
CENTRE = (5.5, 1.5)                # the body's middle (up, z): it rises, falls and pitches about here
HIND_TOE = z_of(HIND_TOES)              # the toes' ends at rest (z)
FRONT_TOE = z_of(FRONT_TOES)
LEGS = {   # leg: (the bone it hangs from, its three pieces, which way its middle joint bends: +1 forward, -1 back)
    "hind_left": ("hips", ("thigh_left", "shin_left", "foot_left"), 1, HIND_TOE),
    "hind_right": ("hips", ("thigh_right", "shin_right", "foot_right"), 1, HIND_TOE),
    "front_left": ("chest", ("front_upper_left", "front_lower_left", "front_paw_left"), -1, FRONT_TOE),
    "front_right": ("chest", ("front_upper_right", "front_lower_right", "front_paw_right"), -1, FRONT_TOE),
}
_BY = {}
MISSES = {}                        # clip -> the furthest a toe fell short of its spot (px)
_NOW = [""]


def _by():
    if not _BY:
        _BY.update({b["name"]: b for b in model()})
    return _BY


def _fk(pose, name):
    """Where a bone's joint is and how it is turned under a pose (the viewer's and the checker's own sums)."""
    by, chain = _by(), []
    while name:
        chain.append(name)
        name = by[name].get("parent")
    wp, wm, prev = [0.0, 0.0, 0.0], euler([0, 0, 0]), [0.0, 0.0, 0.0]
    for n in reversed(chain):
        ch = pose.get(n, {})
        dp = ch.get("position", [0.0, 0.0, 0.0])
        wp = vadd(wp, mat_vec(wm, [by[n]["pivot"][i] - prev[i] + dp[i] for i in range(3)]))
        wm = mat_mul(wm, euler(ch.get("rotation", [0.0, 0.0, 0.0])))
        prev = by[n]["pivot"]
    return wp, wm


def _angle(dy, dz):
    """A piece's direction in the side plane: degrees from straight down, + toward the head."""
    return math.degrees(math.atan2(-dz, -dy))


def _near(a):
    return (a + 180.0) % 360.0 - 180.0


def _leg(pose, leg, y, z, heel=0.0):
    """Puts a leg's toe end at (y up, z) with the foot turned heel up by `heel` degrees (0 flat), the two pieces above
    bent to reach. The body's own bones must be posed first."""
    parent, (b1, b2, b3), bend, toe_z = LEGS[leg]
    by = _by()
    p1, p2, p3 = (by[b]["pivot"] for b in (b1, b2, b3))
    pp, pm = _fk(pose, parent)
    start = vadd(pp, mat_vec(pm, vsub(p1, by[parent]["pivot"])))
    down = mat_vec(pm, [0.0, -1.0, 0.0])
    body = -_angle(down[1], down[2])                                   # the parent's own pitch
    off = mat_vec(euler([heel, 0, 0]), [0.0, -p3[1], toe_z - p3[2]])   # the joint to the toe end, the foot turned
    ty, tz = y - off[1], z - off[2]
    l1, l2 = math.hypot(p2[1] - p1[1], p2[2] - p1[2]), math.hypot(p3[1] - p2[1], p3[2] - p2[2])
    far = math.hypot(ty - start[1], tz - start[2])
    d = max(abs(l1 - l2) + 0.02, min((l1 + l2) * 0.999, far))
    if y == 0.0 and abs(far - d) > MISSES.get(_NOW[0], 0.0):          # only a planted foot's miss counts
        MISSES[_NOW[0]] = abs(far - d)
    line = _angle(ty - start[1], tz - start[2])
    a1 = line + bend * math.degrees(math.acos(max(-1.0, min(1.0, (l1 * l1 + d * d - l2 * l2) / (2 * l1 * d)))))
    ky, kz = start[1] - l1 * math.cos(math.radians(a1)), start[2] - l1 * math.sin(math.radians(a1))
    ey, ez = start[1] - d * math.cos(math.radians(line)), start[2] - d * math.sin(math.radians(line))
    a2 = _angle(ey - ky, ez - kz)
    r1 = -_near(a1 - _angle(p2[1] - p1[1], p2[2] - p1[2]))
    r2 = -_near(a2 - _angle(p3[1] - p2[1], p3[2] - p2[2]))
    pose[b1] = {"rotation": [_near(r1 - body), 0.0, 0.0]}
    pose[b2] = {"rotation": [_near(r2 - r1), 0.0, 0.0]}
    pose[b3] = {"rotation": [_near(heel - r2), 0.0, 0.0]}


def _body(pose, dy=0.0, dz=0.0, pitch=0.0, flex=0.0, about=CENTRE[1]):
    """The whole body raised, moved and pitched (pitch + nose down) about its middle, or about the point `about` along
    it (the shoulders: the rump then rises as the nose goes down), the back hunched by flex."""
    at = mat_vec(euler([pitch, 0, 0]), [0.0, CENTRE[0], about])
    pose["root"] = {"position": [0.0, CENTRE[0] + dy - at[1], about + dz - at[2]], "rotation": [pitch, 0.0, 0.0]}
    pose["chest"] = {"rotation": [flex, 0.0, 0.0]}


def _ears(pose, back=0.0, left=(0.0, 0.0), right=(0.0, 0.0), fold=0.0):
    """The ears laid back by `back` degrees, each turned (yaw, + its open side forward) and leaned out (roll) by its
    own pair, the tips folded further back by `fold`."""
    pose["ear_left"] = {"rotation": [-back, left[0], left[1]]}
    pose["ear_right"] = {"rotation": [-back, -right[0], -right[1]]}
    pose["ear_left_tip"] = {"rotation": [-fold, 0.0, 0.0]}
    pose["ear_right_tip"] = {"rotation": [-fold, 0.0, 0.0]}


def _nose(pose, twitch):
    """The nose's wiggle (twitch -1..1): the pad up and down, the whiskers swinging with it."""
    pose["nose"] = {"position": [0.0, 0.1 * twitch, 0.0]}
    pose["whiskers_left"] = {"rotation": [0.0, 5.0 * twitch, 3.0 * twitch]}
    pose["whiskers_right"] = {"rotation": [0.0, -5.0 * twitch, -3.0 * twitch]}


def _stand(pose, front=0.0, hind=0.0):
    """All four feet flat on their own spots (front and hind moved that far ahead, px)."""
    for leg, (_, _, _, toe) in LEGS.items():
        _leg(pose, leg, 0.0, toe - (hind if leg.startswith("hind") else front))


IDLE_LEN = 4.0


def _idle(t):
    """Sitting alert: breathing, the nose never still, one ear turning to a sound and then the other, a look round."""
    w = 2.0 * math.pi * t / IDLE_LEN
    breath = math.sin(w)
    look = pulse(t, 1.9, 0.35, 0.9, 0.45)
    p = {}
    _body(p, dy=-0.05 + 0.05 * breath, flex=0.5 * breath)
    p["neck"] = {"rotation": [-0.8 * breath - 2.0 * look, 7.0 * look, 0.0]}
    p["head"] = {"rotation": [0.6 * breath, 11.0 * look, 3.0 * look]}
    hark_l, hark_r = pulse(t, 0.5, 0.15, 0.7, 0.3), pulse(t, 2.9, 0.15, 0.5, 0.3)
    _ears(p, back=1.5 * breath, left=(30.0 * hark_l, 4.0 * hark_l), right=(30.0 * hark_r, 4.0 * hark_r))
    _nose(p, math.sin(w * 14.0) * (0.45 + 0.55 * pulse(t, 0.2, 0.3, 1.2, 0.5)))
    p["tail"] = {"rotation": [6.0 * pulse(t, 3.3, 0.1, 0.05, 0.25), 0.0, 0.0]}
    _stand(p)
    return p


REST_LEN = 4.0


def _rest(t):
    """Crouched and at ease (the sheet's relaxed idle): the belly down, the paws out in front, the head drawn in, the
    ears laid along the back; slow breaths, an ear flicking a fly off once."""
    w = 2.0 * math.pi * t / REST_LEN
    breath = math.sin(w)
    flick = pulse(t, 2.2, 0.08, 0.04, 0.2)
    p = {}
    _body(p, dy=-1.35 + 0.08 * breath, dz=0.3, pitch=9.0, flex=5.0 + 0.8 * breath)
    p["neck"] = {"rotation": [12.0, 0.0, 0.0]}
    p["head"] = {"rotation": [-20.0 - 0.6 * breath, 0.0, 0.0]}
    _ears(p, back=74.0 - 2.0 * breath, left=(0.0, -6.0), right=(0.0, -6.0 + 22.0 * flick), fold=8.0)
    _nose(p, 0.5 * math.sin(w * 8.0))
    p["tail"] = {"rotation": [-4.0, 0.0, 0.0]}
    _stand(p, front=1.3)
    return p


def _on(pose, bone, y, s, x=0.0):
    """Where a rest point (x, y, s along) on a bone is under a pose (model space)."""
    wp, wm = _fk(pose, bone)
    piv = _by()[bone]["pivot"]
    return vadd(wp, mat_vec(wm, [x - piv[0], y - piv[1], z_of(s) - piv[2]]))


def _chew(pose, t, open_=0.0, rate=3.2):
    """The jaw chewing (a hare grinds side to side, fast): open by `open_` degrees more at a bite."""
    c = 2.0 * math.pi * rate * t
    pose["jaw"] = {"rotation": [2.5 + 2.5 * math.sin(c) + open_, 2.5 * math.cos(c), 0.0]}


GRAZE_LEN = 5.0
GRAZE_NIPS = (0.35, 0.95, 1.55, 2.15, 4.7)     # each nip of a blade of grass (s)


def _graze(t):
    """Grazing (a hare feeds at dusk and by night, crouched, nipping the grass short and chewing as it goes): the
    forebody down and forward over the front paws (a short step back under the chest, so the head reaches the grass in
    front of them), the back rounded, the nose at the grass taking one blade at a time with a nip and a tug, the jaw
    grinding all through; once a loop the head comes up, ears high and turning, to look round while it chews."""
    up = pulse(t, 2.55, 0.4, 1.15, 0.45)                                   # the look round, 2.95 to 4.1
    g = 1.0 - up
    bite = sum(pulse(t, n, 0.07, 0.03, 0.08) for n in GRAZE_NIPS) * g
    tug = sum(pulse(t, n + 0.12, 0.06, 0.02, 0.15) for n in GRAZE_NIPS) * g
    w = 2.0 * math.pi * t / GRAZE_LEN
    look = math.sin(2.0 * math.pi * (t - 2.95) / 1.15) * up                # left, then right, while up
    p = {}
    _body(p, dy=-0.8 * g - 0.1 * up + 0.03 * math.sin(2 * w), dz=-1.1, pitch=28.0 * g + 4.0 * up,
          flex=4.0 * g + 0.3 * math.sin(2 * w), about=z_of(10.0))
    p["neck"] = {"rotation": [-4.0 * up - 1.5 * tug, 9.0 * look, 0.0]}
    p["head"] = {"rotation": [24.0 * g - 4.0 * up + 5.0 * bite - 4.0 * tug, 12.0 * look, 4.0 * look]}
    _chew(p, t, open_=7.0 * bite)
    # the ears half back while it feeds, each turning on its own to a sound; up and forward when it looks round
    _ears(p, back=24.0 * g + 2.0 * up,
          left=(18.0 * math.sin(w * 2.0 + 0.6) * g + 26.0 * up, 3.0), right=(16.0 * math.sin(w * 3.0 + 2.0) * g + 26.0 * up, 3.0))
    _nose(p, math.sin(w * 18.0) * (0.3 + 0.5 * up))
    p["tail"] = {"rotation": [-3.0 * g, 0.0, 0.0]}
    _stand(p, front=-0.5)
    return p


WASH_LEN = 3.8
# where the front paws' tips go, on the head (y up, s back from the snout at rest), at each moment (s): lifted before
# the chest, licked at the mouth, three wipes (each up off the face in front, then down over it from the brow to the
# nose, the head nodding into it), held on the brow while the ears are pulled down through them, back before the chest
WASH_PAWS = [(0.4, 4.8, 2.2), (0.6, 6.2, 0.9), (0.85, 6.2, 0.9),
             (1.0, 8.6, -0.2), (1.12, 9.1, 1.0), (1.36, 6.9, -0.3),
             (1.5, 8.6, -0.2), (1.62, 9.1, 1.0), (1.86, 6.9, -0.3),
             (2.0, 8.6, -0.2), (2.12, 9.1, 1.0), (2.36, 6.9, -0.3),
             (2.55, 10.2, 1.0), (3.05, 10.2, 1.0), (3.3, 4.8, 2.2)]
WASH_WIPES = (1.12, 1.62, 2.12)                                        # each wipe's start (it takes 0.24 s)


def _wash(t):
    """Washing its face, once (a hare washes often, sitting up): it sits up on its haunches, licks its front paws,
    wipes them down over its face three times from the brow to the nose, then pulls both ears forward and down and
    strokes them through its paws, and sits back down as in its idle. Starts and ends on idle's first pose."""
    e = pulse(t, 0.0, 0.45, WASH_LEN - 0.45 - 0.55, 0.55)                 # sat up
    lick = pulse(t, 0.5, 0.12, 0.25, 0.15)
    ears = pulse(t, 2.4, 0.2, 0.6, 0.25)
    nod = sum(pulse(t, w0, 0.1, 0.06, 0.14) for w0 in WASH_WIPES)        # the head dips into each wipe
    p = {}
    _body(p, dy=-0.05 + 0.45 * e, dz=0.6 * e, pitch=-15.0 * e, flex=-5.0 * e, about=z_of(10.0))
    p["neck"] = {"rotation": [(22.0 * lick + 8.0 * ears + 4.0 * nod) * e, 0.0, 0.0]}
    p["head"] = {"rotation": [(12.0 * lick + 24.0 * ears + 9.0 * nod) * e, 0.0, 0.0]}
    _chew(p, t, open_=6.0 * lick, rate=5.0)
    # the ears pulled forward and down and let slide back up through the paws, twice
    pull = ears * (0.65 + 0.35 * math.cos(2.0 * math.pi * (t - 2.6) / 0.4))
    _ears(p, back=-62.0 * pull, left=(-8.0 * pull, -5.0 * pull), right=(-8.0 * pull, -5.0 * pull), fold=-12.0 * pull)
    _nose(p, 0.4 * math.sin(t * 40.0) * (1.0 - e))
    p["tail"] = {"rotation": [0.0, 0.0, 0.0]}
    for leg in ("hind_left", "hind_right") if e > 0.0 else LEGS:
        _leg(p, leg, 0.0, LEGS[leg][3])
    if e > 0.0:
        y = spline(t, [(k, a) for k, a, _ in WASH_PAWS])
        s = spline(t, [(k, b) for k, _, b in WASH_PAWS])
        held = _on(p, "head", y, s)
        up = ease(min(1.0, e * 1.6))                                       # how far off the ground
        for leg in ("front_left", "front_right"):
            toe = LEGS[leg][3]
            _leg(p, leg, held[1] * up, toe + (held[2] - toe) * up, heel=-95.0 * up)
    return p


FLAT_LEN = 4.0


def _flat(t):
    """Pressed flat in its scrape (a hare lies up by day in a shallow form, trusting its colour, and does not move
    till the last moment): lower than at rest, the belly and chin on the ground, the head stretched out along it, the
    ears laid flat down the back, the hind feet drawn under, the front paws tucked; only slow shallow breaths, the
    nose still, and once an ear tip quivers. Eyes open (it watches)."""
    w = 2.0 * math.pi * t / FLAT_LEN
    breath = math.sin(w)
    quiver = pulse(t, 2.6, 0.05, 0.25, 0.1) * math.sin(t * 70.0)
    p = {}
    _body(p, dy=-1.85 + 0.05 * breath, dz=0.0, pitch=10.0, flex=3.0 + 0.4 * breath)
    p["neck"] = {"rotation": [42.0, 0.0, 0.0]}                            # stretched out low, the chin over the paws
    p["head"] = {"rotation": [-20.0, 0.0, 0.0]}
    _ears(p, back=86.0, left=(0.0, -10.0), right=(0.0, -10.0 + 2.0 * quiver), fold=-4.0)
    _nose(p, 0.08 * math.sin(w * 3.0))
    p["tail"] = {"rotation": [-10.0, 0.0, 0.0]}
    _stand(p, front=1.2, hind=0.3)
    return p


DEATH_LEN = 1.6


def _death(t):
    """Death, falling onto its right side: a last kick of the hind legs, the body rolling over the right feet' outer
    edge onto its side, the head lolling to the ground, the ears flopping, a final twitch, then still."""
    kick = pulse(t, 0.0, 0.2, 0.05, 0.35)
    fall = ease(min(1.0, max(0.0, (t - 0.15) / 0.55)))
    settle = pulse(t, 0.7, 0.08, 0.0, 0.25)                              # the bump as it lands
    twitch = pulse(t, 1.05, 0.05, 0.0, 0.15)
    p = _death_base(kick, fall, twitch)
    # the roll onto the right side, about the right feet' outer edge on the ground, then the bump of landing
    _roll(p, -88.0 * fall + 3.0 * settle, DEATH_EDGE)
    return p


DEATH_EDGE = -(HAUNCH + 0.03)      # the line on the ground it rolls over (the right hind foot's outer edge)


def _death_base(kick, fall, twitch):
    """Death's pose before the roll onto its side (the eagle's catch, tools/eagle_hare_duet.py, adds its struggle to
    it): kick the hind legs' last push (0 to 1), fall how far it has gone slack (0 to 1), twitch the last jerk."""
    p = {}
    _body(p, dy=-0.4 * fall, pitch=-6.0 * kick + 4.0 * fall)
    p["neck"] = {"rotation": [-8.0 * kick + 10.0 * fall, 0.0, -18.0 * fall]}
    p["head"] = {"rotation": [-6.0 * kick + 6.0 * fall, 0.0, -14.0 * fall]}
    _chew(p, 0.0, open_=6.0 * fall - 2.5)
    # (the ears laid back along the neck; the lower one rolled in toward the body, so it lies on the ground, not in it)
    _ears(p, back=10.0 * kick + 58.0 * fall, left=(0.0, -16.0 * fall), right=(0.0, -14.0 * fall), fold=-8.0 * fall)
    p["ear_right"] = {"rotation": [-(10.0 * kick + 90.0 * fall), 0.0, 0.0]}    # the lower ear down the neck,
    p["ear_right_tip"] = {"rotation": [-25.0 * fall, 0.0, 0.0]}                # its tip lifted off the ground
    _nose(p, 0.0)
    p["tail"] = {"rotation": [10.0 * kick - 6.0 * fall, 0.0, 0.0]}
    # the legs: the hind feet kick, pushing back heel up off the ground, then every leg goes slack and straightens a
    # little as it falls
    for leg, (_, _, _, toe) in LEGS.items():
        back = leg.startswith("hind")
        _leg(p, leg, 0.0, toe + (1.0 * kick if back else 0.0), heel=(35.0 * kick if back else 0.0))
    for leg, (_, bones, _, _) in LEGS.items():
        lie = (-28.0, 22.0, 30.0) if leg.startswith("hind") else (26.0, -14.0, -18.0)
        for j, b in enumerate(bones):
            r = p[b]["rotation"][0]
            p[b] = {"rotation": [r * (1.0 - fall) + lie[j] * fall, 0.0,
                                 (6.0 if leg.endswith("left") else 0.0) * fall * (j == 0)]}
    p[LEGS["hind_left"][1][2]]["rotation"][0] += 25.0 * twitch
    return p


def _roll(pose, roll, edge_x):
    """The whole body, as posed, rolled about a line along it on the ground at x = edge_x (+ roll: the top to the left).
    The file's turn is (pitch, yaw, roll) taken roll last, so the roll goes on after the pose's own pitch."""
    root = pose["root"]
    edge = [edge_x, 0.0, 0.0]
    r = euler([0.0, 0.0, roll])
    pose["root"] = {"position": vadd(mat_vec(r, root["position"]), vsub(edge, mat_vec(r, edge))),
                    "rotation": [root["rotation"][0], root["rotation"][1], roll]}


# The bound, one stride (u 0 to 1): the front paws land at 0, the hind feet swing up past them, land and push, then the
# flight with the body stretched out. Each number is its own for the hop and the run:
#   speed px a second, len seconds a stride; front and hind: (lands at u, planted share, the toes' z as they land)
#   pitch, height, hunch: the body's pitch (+ nose down, about the shoulders: the rump rises), its rise and the back's
#     hunch through the stride, as (u, value) keys joined in a smooth loop
#   ears (least laid back, more in the air); push: the hind heels' rise as they push off; lead: one side ahead (u)
#   front_air, hind_air: the legs in the air, as (share of the swing, (the three pieces' directions)) keys: each
#     direction in degrees from straight down, + toward the head, against the body. Hind: the heel thrown up as the
#     toes leave (the long foot must clear the ground), trailing in one line, then folded under the rump, the foot
#     level, on the way forward. Front: tucked under the chest, then reaching.
# Two lessons, both measured (2026-11-28). The hips must be low over the hind feet as they land, the legs folded, and
# rise as they push (the rump high all through had the legs straight at landing and folding at the push). And a leg in
# the air is not steered to a spot: solving it to a moving toe spot took it through its folded-up point and spun its
# joints (up to 147 degrees a tick, after four retimings); in the air the joints just fold and stretch, from the pose
# the leg left the ground in to the pose it lands in, as a real leg does. Planted feet are still solved to their spots.
HOP = {"speed": 28.0, "len": 0.7, "front": (0.0, 0.21, -5.0), "hind": (0.30, 0.30, -1.6),
       "pitch": [(0.0, 14.0), (0.14, 19.0), (0.3, 13.0), (0.58, 24.0), (0.72, 10.0), (0.86, -2.0)],
       "height": [(0.0, -0.5), (0.14, -0.6), (0.32, -1.0), (0.58, 0.4), (0.72, 0.9), (0.88, 0.8)],
       "hunch": [(0.05, 2.0), (0.28, 9.0), (0.6, -2.0), (0.82, -5.0)],
       "ears": (12.0, 30.0), "push": 60.0, "lead": 0.03,
       "front_air": [(0.3, (-25.0, 45.0, 20.0)), (0.75, (45.0, 55.0, 70.0))],
       "hind_air": [(0.25, (-50.0, -95.0, -15.0)), (0.45, (-60.0, -72.0, -75.0)), (0.62, (0.0, -112.0, -30.0)),
                    (0.8, (45.0, -115.0, 72.0))]}
RUN = {"speed": 64.0, "len": 0.6, "front": (0.0, 0.12, -5.0), "hind": (0.22, 0.18, -1.8),
       "pitch": [(0.0, 8.0), (0.12, 11.0), (0.22, 8.0), (0.4, 18.0), (0.55, 5.0), (0.8, -3.0)],
       "height": [(0.0, -0.7), (0.12, -0.9), (0.24, -1.2), (0.4, 0.3), (0.55, 0.5), (0.82, 0.3)],
       "hunch": [(0.05, 3.0), (0.22, 11.0), (0.45, 0.0), (0.8, -6.0)],
       "ears": (48.0, 24.0), "push": 60.0, "lead": 0.07,
       "front_air": [(0.3, (-40.0, 35.0, 10.0)), (0.72, (58.0, 64.0, 78.0))],
       "hind_air": [(0.25, (-55.0, -98.0, -20.0)), (0.45, (-68.0, -78.0, -82.0)), (0.62, (0.0, -115.0, -35.0)),
                    (0.8, (50.0, -118.0, 75.0))]}
SHOULDERS = -0.5                   # the bound pitches about here (z): the rump rises as the hind feet push


def _loop(u, keys):
    """A value through its (u, value) keys, joined smoothly and going round (u 0 to 1)."""
    n = len(keys)
    u %= 1.0
    for i in range(n):
        (u0, v0), (u1, v1) = keys[i], keys[(i + 1) % n]
        span = (u1 - u0) % 1.0 or 1.0
        f = ((u - u0) % 1.0) / span
        if f <= 1.0 and (i < n - 1 or u >= u0 or u <= u1):
            (ub, vb), (ua, va) = keys[i - 1], keys[(i + 2) % n]
            m0 = (v1 - vb) / (span + ((u0 - ub) % 1.0 or 1.0))
            m1 = (va - v0) / (span + ((ua - u1) % 1.0 or 1.0))
            return (v0 * (2 * f ** 3 - 3 * f ** 2 + 1) + m0 * span * (f ** 3 - 2 * f ** 2 + f)
                    + v1 * (-2 * f ** 3 + 3 * f ** 2) + m1 * span * (f ** 3 - f ** 2))
    return keys[0][1]


def _trunk(u, g):
    """The body's own bones at u of the stride (no legs)."""
    pitch, dy, hunch = _loop(u, g["pitch"]), _loop(u, g["height"]), _loop(u, g["hunch"])
    air = 0.5 - 0.5 * math.cos(2.0 * math.pi * (u - 0.92))                          # the ears and tail, a beat late
    p = {}
    _body(p, dy=dy, pitch=pitch + 0.4 * hunch, flex=hunch, about=SHOULDERS)
    p["hips"] = {"rotation": [-0.6 * hunch, 0.0, 0.0]}
    p["neck"] = {"rotation": [-0.45 * pitch - 0.3 * hunch, 0.0, 0.0]}
    p["head"] = {"rotation": [-0.35 * pitch - 0.1 * hunch + 3.0, 0.0, 0.0]}
    _ears(p, back=g["ears"][0] + g["ears"][1] * air, left=(0.0, 3.0), right=(0.0, 3.0), fold=6.0 + 10.0 * air)
    _nose(p, 0.0)
    p["tail"] = {"rotation": [8.0 + 26.0 * air, 0.0, 0.0]}
    return p


def _turns(leg, dirs):
    """A leg's three joint turns for its pieces pointing the ways given (degrees from down, + to the head, against
    the bone the leg hangs from)."""
    _, (b1, b2, b3), _, toe_z = LEGS[leg]
    p1, p2, p3 = (_by()[b]["pivot"] for b in (b1, b2, b3))
    rest = (_angle(p2[1] - p1[1], p2[2] - p1[2]), _angle(p3[1] - p2[1], p3[2] - p2[2]), _angle(-p3[1], toe_z - p3[2]))
    r = [-(d - r0) for d, r0 in zip(dirs, rest)]                                     # each piece's own turn
    return [r[0], r[1] - r[0], r[2] - r[1]]


def _planted(u, g, leg, lands, share, z0, down, heel):
    """A planted leg's three joint turns at u (down: 0 as it lands to 1 as it leaves)."""
    p = _trunk(u, g)
    _leg(p, leg, 0.0, z0 + g["speed"] * g["len"] * share * down, heel=heel)
    return [p[b]["rotation"][0] for b in LEGS[leg][1]]


def _bound(u, g):
    p = _trunk(u, g)
    for leg in LEGS:
        side = g["lead"] if leg.endswith("left") else -g["lead"]
        front = leg.startswith("front")
        lands, share, z0 = g["front"] if front else g["hind"]
        lands += (0.5 if front else 0.2) * side
        push = 24.0 if front else g["push"]
        ph = (u - lands) % 1.0
        if ph < share:
            down = ph / share
            heel = push * (max(0.0, down - 0.6) / 0.4 if front else ease(max(0.0, down - 0.35) / 0.65))
            _leg(p, leg, 0.0, z0 + g["speed"] * g["len"] * share * down, heel=heel)
            continue
        up = (ph - share) / (1.0 - share)
        keys = [(0.0, _planted(lands + share, g, leg, lands, share, z0, 1.0, push))]
        keys += [(k, _turns(leg, dirs)) for k, dirs in g["front_air" if front else "hind_air"]]
        keys.append((1.0, _planted(lands, g, leg, lands, share, z0, 0.0, 0.0)))
        for i in range(1, len(keys)):                                                # no key the long way round
            keys[i] = (keys[i][0], [b + _near(a - b) for a, b in zip(keys[i][1], keys[i - 1][1])])
        for j, bone in enumerate(LEGS[leg][1]):
            p[bone] = {"rotation": [spline(up, [(k, v[j]) for k, v in keys]), 0.0, 0.0]}
    return p


def _clip(name, length, pose_at, steps, loop=True):
    _NOW[0] = name
    return clip(length, pose_at, steps, loop=loop)


def _unwrap(made):
    """Each joint's turns written so no two frames next to each other are over half a turn apart (the game goes
    straight from one frame's number to the next: 350 after -5 would spin the joint right round)."""
    for chans in made["bones"].values():
        keys, last = chans.get("rotation"), None
        for t in sorted(keys or (), key=float):
            if last is not None:
                keys[t] = [round(b + _near(a - b), 3) for a, b in zip(keys[t], last)]
            last = keys[t]
    return made


def _bound_clip(name, g, steps):
    out = _unwrap(_clip(name, g["len"], lambda t: _bound((t / g["len"]) % 1.0, g), steps))
    out["timeline"] = {"0": f"stride {g['speed']:.3f}"}
    return out


def clips():
    return {
        "idle": _clip("idle", IDLE_LEN, _idle, 80),
        "rest": _clip("rest", REST_LEN, _rest, 80),
        "hop": _bound_clip("hop", HOP, 28),
        "run": _bound_clip("run", RUN, 24),
        "graze": _clip("graze", GRAZE_LEN, _graze, 100),
        "wash": _clip("wash", WASH_LEN, _wash, 76, loop=False),
        "flat": _clip("flat", FLAT_LEN, _flat, 80),
        "death": _unwrap(_clip("death", DEATH_LEN, _death, 32, loop="hold")),
        **_catch_clips(),
        "stop": _stop_clip(),
        "jink_left": _jink_clip(1), "jink_right": _jink_clip(-1),
        "turn_left": _spot_turn_clip(1), "turn_right": _spot_turn_clip(-1),
        "sit_up": _clip("sit_up", SIT_UP_LEN, _sit_up, 72, loop=False),
        "scratch_left": _scratch_clip(1), "scratch_right": _scratch_clip(-1),
    }


def _catch_clips():
    """The martial eagle's catch (the hare's part of the duet; both parts are made in tools/eagle_hare_duet.py) and the
    hare left dead after it."""
    import eagle_hare_duet as duet
    _NOW[0] = "duet_snatched"
    return {"duet_snatched": duet.hare_clip(), "dead": duet.hare_dead_clip()}


# --- the rest of the clips (2026-11-28): the stop, the jinks, the turns on the spot, sitting up, the scratch ---------
# One rule for every turn (my pick): the heading turns only while all four feet are off the ground, so no planted foot
# is ever turned under the body (the legs are solved in the body's side plane, as above). A turn that carries the hare
# has its way in an "arc root" note (motion_kit.arc_note: the game hands the hare its heading from it, as it does the
# lioness's), the stop its braking in a "path root" note (the game moves it so far, a tick at a time). Each is played
# once and starts and ends on the first frame of the clip it comes from or goes to (the hop's, the run's, idle's), so
# the blends into and out of them have nothing to close; the game leaves a gait for one in its flight, all four feet
# up (the plan's gaits.hop.change and turns). Nothing above is changed for them: the eagle's duet uses those.
def _mix(a, b, f):
    """Two poses mixed bone by bone (f 0: a, 1: b), each angle the short way round."""
    out = {}
    for bone in set(a) | set(b):
        ca, cb = a.get(bone, {}), b.get(bone, {})
        out[bone] = {}
        for ch in set(ca) | set(cb):
            va, vb = ca.get(ch, [0.0, 0.0, 0.0]), cb.get(ch, [0.0, 0.0, 0.0])
            turn = ch == "rotation"
            out[bone][ch] = [x + (_near(y - x) if turn else y - x) * f for x, y in zip(va, vb)]
    return out


def _lean(pose, roll, height):
    """The whole body, as posed, leaned (+ roll: the top to the left) about a line along it `height` px up."""
    root = pose["root"]
    c = [0.0, height, 0.0]
    r = euler([0.0, 0.0, roll])
    pose["root"] = {"position": vadd(mat_vec(r, root["position"]), vsub(c, mat_vec(r, c))),
                    "rotation": [root["rotation"][0], root["rotation"][1], roll]}


def _solved(pose, leg, y, z, heel=0.0):
    """A leg's three joint turns with its toe end put at (y, z) under a pose of the body (the pose is not changed)."""
    q = dict(pose)
    _leg(q, leg, y, z, heel)
    return [q[b]["rotation"][0] for b in LEGS[leg][1]]


def _set(pose, leg, turns):
    for b, r in zip(LEGS[leg][1], turns):
        pose[b] = {"rotation": [r, 0.0, 0.0]}


def _phase(g, leg):
    """A leg's timing in a bound, as _bound times it: (lands at u, its planted share, the toes' z as it lands, push)."""
    side = g["lead"] if leg.endswith("left") else -g["lead"]
    front = leg.startswith("front")
    lands, share, z0 = g["front"] if front else g["hind"]
    return lands + (0.5 if front else 0.2) * side, share, z0, (24.0 if front else g["push"])


def _swing_keys(g, leg, landing):
    """A leg's joint turns through its swing in a bound (up 0 to 1, as _bound swings it), landing in `landing`."""
    lands, share, z0, push = _phase(g, leg)
    keys = [(0.0, _planted(lands + share, g, leg, lands, share, z0, 1.0, push))]
    keys += [(k, _turns(leg, dirs)) for k, dirs in g["front_air" if leg.startswith("front") else "hind_air"]]
    keys.append((1.0, landing))
    for i in range(1, len(keys)):
        keys[i] = (keys[i][0], [b + _near(a - b) for a, b in zip(keys[i][1], keys[i - 1][1])])
    return keys


# The stop (a hare hopping about pulls up and sits, ears up, to listen): it starts on the hop's first frame (the front
# paws coming down, the hind feet in the air), the hop's own moves going on under it for a moment so it takes the hop's
# speed; it brakes low over its front paws, the hind feet swing on and land on their places for sitting, the body
# rocks back up onto its haunches a little past sitting, each front paw takes a small step up to its place, the ears
# come up and forward and the nose starts working; it ends on idle's first pose. The game leaves the hop for it 4 ticks
# before the hop's stride ends (in its flight: the plan's gaits.hop.change.stop).
STOP_LEN = 0.85
STOP_BRAKE = 0.13      # from the hop's speed to still (s): it goes on 1.8 px, half its speed's worth
STOP_INTO = 0.12       # the hop's own moves go on under the stop's this long (s)
# the body (s, the bound's pitch, height, hunch), after the hop's own at 0: braking low over the front paws, the hind
# feet landing under the rump, rocking back up, a touch past sitting, then sitting as in idle
STOP_TRUNK = [(0.1, 19.0, -0.85, 5.0), (0.21, 12.0, -0.95, 7.0), (0.36, 2.0, -0.35, 2.0), (0.5, -1.5, 0.0, -0.5),
              (STOP_LEN, 0.0, -0.05, 0.0)]
STOP_STEPS = {"front_left": (0.34, 0.5), "front_right": (0.44, 0.6)}     # each front paw's step up to its place (s)


def _stop_gone(t):
    """How far the stop has gone on (px): the hop's speed eased to still (before 0, the hop's own)."""
    return HOP["speed"] * t if t < 0.0 else travel(t, HOP["speed"], 0.0, 0.0, 0.0, STOP_BRAKE)


def _stop_trunk(t):
    """The stop's own body, head, ears and tail (no legs)."""
    keys = [(0.0, _loop(0.0, HOP["pitch"]), _loop(0.0, HOP["height"]), _loop(0.0, HOP["hunch"]))] + STOP_TRUNK
    pitch, dy, hunch = (spline(t, [(k[0], k[i]) for k in keys]) for i in (1, 2, 3))
    g = ease(min(1.0, max(0.0, (t - 0.12) / 0.5)))           # the bound's carriage giving way to sitting's
    air0 = 0.5 - 0.5 * math.cos(2.0 * math.pi * -0.92)         # the hop's ears and tail as its front paws land
    prick = pulse(t, 0.3, 0.15, 0.1, 0.3)                      # the ears up and forward as it sits: it listens
    p = {}
    _body(p, dy=dy, pitch=pitch + 0.4 * hunch, flex=hunch, about=SHOULDERS)
    p["hips"] = {"rotation": [-0.6 * hunch, 0.0, 0.0]}
    p["neck"] = {"rotation": [-0.45 * pitch - 0.3 * hunch, 0.0, 0.0]}
    p["head"] = {"rotation": [-0.35 * pitch - 0.1 * hunch + 3.0 * (1.0 - g), 0.0, 0.0]}
    _ears(p, back=(HOP["ears"][0] + HOP["ears"][1] * air0) * (1.0 - g) - 8.0 * prick,
          left=(12.0 * prick, 3.0 * (1.0 - g)), right=(12.0 * prick, 3.0 * (1.0 - g)), fold=(6.0 + 10.0 * air0) * (1.0 - g))
    _nose(p, 0.4 * math.sin(2.0 * math.pi * 8.0 * (t - STOP_LEN)) * pulse(t, 0.4, 0.15, 0.1, 0.2))
    p["tail"] = {"rotation": [(8.0 + 26.0 * air0) * (1.0 - g), 0.0, 0.0]}
    return p


def _stop_own(t):
    """The stop's own pose: its body, and its hind legs swinging on as the hop swings them to land where it sits."""
    p = _stop_trunk(t)
    for leg in ("hind_left", "hind_right"):
        lands, share, _, _ = _phase(HOP, leg)
        down = lands * HOP["len"]
        if t < down:
            land = _solved(_stop_trunk(down), leg, 0.0, LEGS[leg][3])
            keys = _swing_keys(HOP, leg, land)
            up = ((t / HOP["len"] - lands - share) % 1.0) / (1.0 - share)
            _set(p, leg, [spline(up, [(k, v[j]) for k, v in keys]) for j in range(3)])
    return p


def _stop(t):
    """The stop (one pose): the hop going on, mixed over into the stop's own, its planted feet on their places."""
    hop = _bound((t / HOP["len"]) % 1.0, HOP)
    p = _mix(hop, _stop_own(t), ease(min(1.0, t / STOP_INTO)))
    gone = _stop_gone(t)
    for leg in LEGS:
        lands, _, z0, _ = _phase(HOP, leg)
        if leg.startswith("hind"):
            if t >= lands * HOP["len"]:
                _leg(p, leg, 0.0, LEGS[leg][3])
            continue
        down = (lands if lands < 0.5 else lands - 1.0) * HOP["len"]      # when it lands (s): the right a hair before 0
        if t < down:
            for b in LEGS[leg][1]:
                p[b] = hop[b]                                              # (still in the air, as the hop has it)
            continue
        a, b = STOP_STEPS[leg]
        k = ease(min(1.0, max(0.0, (t - a) / (b - a))))
        arc = math.sin(math.pi * k) ** 2         # (set down gently: the leg is near straight on its place, where a
        z_from = z0 + _stop_gone(min(t, a)) - _stop_gone(down)   # hair of height turns its elbow a lot)
        _leg(p, leg, 0.5 * arc, z_from + (LEGS[leg][3] - z_from) * k, heel=15.0 * arc)
    return p


def _stop_clip():
    out = _unwrap(_clip("stop", STOP_LEN, _stop, 34, loop="hold"))
    out["timeline"] = {"0": path_note(STOP_LEN, _stop_gone)}
    return out


# The jinks (a hare chased zigzags, cutting aside so suddenly a dog or a jackal overshoots): one stride of the run with
# its heading turned in the flight, the head looking into the turn first and the tail trailing, the body leaning in,
# the white tail thrown up as it turns. Starts and ends on the run's first frame; the game plays one from the run's
# flight (the plan's turns.run) and back to back for a zigzag.
JINK = 45.0                     # the degrees a jink turns (my pick: two the other way round make a zigzag of 90)
JINK_TURN = (0.42, 0.85)        # the share of the stride its heading turns over: the hind feet off to before the
                                # front paws come down
JINK_LEAN = 16.0                # the lean into it at its sharpest (degrees, my pick)
JINK_BOW = {"neck": 4.0, "head": 7.0, "tail": -5.0}   # how far along the curve each piece looks (px, + ahead)


def _jink_path(side):
    way = RUN["speed"] * RUN["len"]
    return TurnPath(side * JINK, JINK_TURN[0] * way, JINK_TURN[1] * way)


def _jink(u, side):
    """A jink at u of its stride (side +1 to the left, -1 to the right)."""
    path = _jink_path(side)
    s = RUN["speed"] * RUN["len"] * u
    p = _bound(u, RUN)
    h = path.heading(s)
    look = {k: path.heading(max(0.0, s + b)) - h for k, b in JINK_BOW.items()}
    x = min(1.0, max(0.0, (s - path.s0) / (path.s1 - path.s0)))
    sharp = 4.0 * x * (1.0 - x)                                    # 0 going straight, 1 at the turn's sharpest
    p["neck"]["rotation"][1] = -look["neck"]                        # (a bone's own turn to the left is negative)
    p["head"]["rotation"][1] = -(look["head"] - look["neck"])
    p["tail"]["rotation"][0] += 16.0 * sharp
    p["tail"]["rotation"][1] = -look["tail"]
    _lean(p, side * JINK_LEAN * sharp, CENTRE[0] + p["root"]["position"][1])
    return p


def _jink_clip(side):
    name = "jink_left" if side > 0 else "jink_right"
    # (48 keys, twice the run's: between the run's 24 the game's straight blend of each joint lets a planted toe drift
    # 0.1 to 0.25 px a tick; at 48 it holds to 0.001)
    out = _unwrap(_clip(name, RUN["len"], lambda t: _jink(t / RUN["len"], side), 48, loop="hold"))
    out["timeline"] = {"0": arc_note(RUN["len"], _jink_path(side), RUN["speed"])}
    return out


# Turning on the spot (a hare sitting turns itself round in small hops): one little hop round, the head looking the new
# way first, the heading turned while all four feet are up, landing front paws first; the game hops again for more.
# Starts and ends on idle's first pose. The body pitches about the ground under its middle (the root kept at the
# animal's own place across), so the game's turning of the animal and the clip's agree.
SPOT_TURN = 45.0                # the degrees one hop round turns (my pick)
SPOT_LEN = 0.75
SPOT_AIR = (0.21, 0.45)         # the heading turns over these seconds, all four feet off the ground
# (s, height, pitch + nose down, the back's hunch): idle's, gathered, the front up first as it pushes off, the top of
# the little hop, the front paws down, the hind feet down taking its weight, idle's again
SPOT_TRUNK = [(0.0, -0.05, 0.0, 0.0), (0.13, -0.5, 3.0, 3.0), (0.2, 0.1, -5.0, 0.0), (0.33, 1.05, 0.0, -1.5),
              (0.46, 0.15, 5.0, 1.0), (0.55, -0.45, 2.0, 3.0), (SPOT_LEN, -0.05, 0.0, 0.0)]
SPOT_FEET = {"front": (0.14, 0.46, 1.4, 12.0), "hind": (0.2, 0.5, 1.3, 18.0)}   # each pair off and down (s), its
                                                                                # toes' lift (px), its push on the toes


def _spot_heading(t, side):
    a, b = SPOT_AIR
    return side * SPOT_TURN * ease(min(1.0, max(0.0, (t - a) / (b - a))))


def _spot_turn(t, side):
    """Turning on the spot at t (side +1 to the left, -1 to the right)."""
    dy, pitch, flex = (spline(t, [(k[0], k[i]) for k in SPOT_TRUNK]) for i in (1, 2, 3))
    h = _spot_heading(t, side)
    neck = _spot_heading(t + 0.08, side) - h
    head = _spot_heading(t + 0.15, side) - h - neck
    hop = pulse(t, 0.08, 0.12, 0.3, 0.2)                          # the ears back and the tail up for the hop
    p = {"root": {"position": [0.0, dy, 0.0], "rotation": [pitch, 0.0, 0.0]}, "chest": {"rotation": [flex, 0.0, 0.0]}}
    p["neck"] = {"rotation": [-0.4 * pitch, -neck, 0.0]}
    p["head"] = {"rotation": [-0.3 * pitch, -head, 0.0]}
    _ears(p, back=14.0 * hop, left=(0.0, 3.0 * hop), right=(0.0, 3.0 * hop), fold=5.0 * hop)
    _nose(p, 0.0)
    p["tail"] = {"rotation": [12.0 * hop, 0.0, 0.0]}
    for leg in LEGS:
        front = leg.startswith("front")
        off, on, lift, push = SPOT_FEET["front" if front else "hind"]
        k = min(1.0, max(0.0, (t - off) / (on - off)))
        arc = math.sin(math.pi * k)
        if t < off:
            heel = push * ease(min(1.0, max(0.0, (t - off + 0.08) / 0.08)))     # up on its toes as it pushes
        else:
            heel = push * (1.0 - ease(k)) + (12.0 * arc if front else 0.0)
        _leg(p, leg, lift * arc, LEGS[leg][3] + (0.4 if front else -0.3) * arc, heel=heel)
    return p


def _spot_turn_clip(side):
    name = "turn_left" if side > 0 else "turn_right"
    out = _unwrap(_clip(name, SPOT_LEN, lambda t: _spot_turn(t, side), 30, loop="hold"))
    out["timeline"] = {"0": "arc root " + " ".join(f"{k / 20:.4f} 0.000 0.000 {_spot_heading(k / 20, side):.3f}"
                                                   for k in range(round(SPOT_LEN * 20) + 1))}
    return out


SIT_UP_LEN = 3.6


def _sit_up(t):
    """Sitting up tall to look round (a hare uneasy or curious rises on its haunches, its forepaws off the ground,
    ears high): up in half a second, once a moment stretching its neck up to see over the grass, the head turning one
    way then the other, each ear swivelling on its own, the nose busy at the air; then down again. Its hind feet stay
    flat (up on its toes its long feet stood out like stilts). Starts and ends on idle's first pose."""
    up = pulse(t, 0.0, 0.55, 2.35, 0.7)
    tall = pulse(t, 1.1, 0.25, 0.8, 0.3)
    look = math.sin(2.0 * math.pi * (t - 0.8) / 1.8) * pulse(t, 0.6, 0.3, 1.6, 0.4)
    hark_l, hark_r = pulse(t, 0.7, 0.15, 0.6, 0.3), pulse(t, 1.9, 0.15, 0.5, 0.3)
    p = {}
    _body(p, dy=-0.05 + 0.8 * up + 0.15 * tall, dz=0.3 * up, pitch=-52.0 * up, flex=-6.0 * up, about=z_of(10.5))
    p["neck"] = {"rotation": [26.0 * up - 10.0 * tall, 22.0 * look, 0.0]}
    p["head"] = {"rotation": [20.0 * up + 8.0 * tall, 14.0 * look, 4.0 * look]}
    _ears(p, back=-6.0 * up, left=(32.0 * hark_l, 3.0 * hark_l), right=(32.0 * hark_r, 3.0 * hark_r))
    _nose(p, 0.7 * up * math.sin(2.0 * math.pi * 7.0 * t))
    p["tail"] = {"rotation": [0.0, 0.0, 0.0]}
    for leg in ("hind_left", "hind_right"):
        _leg(p, leg, 0.0, LEGS[leg][3])
    # the front paws off the ground, hanging loose under the shoulders, the wrists bent
    w = ease(min(1.0, up * 1.5))
    for leg in ("front_left", "front_right"):
        toe = LEGS[leg][3]
        sh = _fk(p, LEGS[leg][1][0])[0]
        hang = (sh[1] - 4.4, sh[2] - 0.9)
        _leg(p, leg, hang[0] * w, toe + (hang[1] - toe) * w, heel=75.0 * w)
    return p


SCRATCH_LEN = 2.6
SCRATCH_AT = (8.4, 4.6, 0.9)    # where the scratching toes go: behind the ear (rest place on the head: y up, s back,
                                # x out to the foot's side)
SCRATCH_OUT = 16.0              # the leg turned out about the hip, to clear the shoulder and neck (degrees)
SCRATCH_HOCK = (1.3, 5.5)       # where the hock would sit (y up, s back): low, forward under the belly, so the long
                                # foot points up to the ear and the thigh reaches forward, as a rabbit's does


def _scratch(t, side):
    """A scratch behind the ear with a hind foot (side +1 the left, -1 the right; a hare grooms often): the weight onto
    the other three feet, the head turned down and round to the foot, the foot brought forward beside the body, its
    hock low and the long foot pointing up to the back of the ear, five strokes a second for a second and a half, the
    ear on that side laid back out of the way; then the foot down again. Starts and ends on idle's first pose."""
    e = pulse(t, 0.05, 0.4, 1.55, 0.55)
    rub = math.sin(2.0 * math.pi * 5.0 * (t - 0.45)) * pulse(t, 0.4, 0.1, 1.45, 0.1)
    p = {}
    _body(p, dy=-0.2 * e, dz=-0.2 * e, pitch=5.0 * e, flex=4.0 * e)
    # the head down and round to the foot's side, that ear tipped down to it (a turn to the left is negative)
    p["neck"] = {"rotation": [20.0 * e, -side * 30.0 * e, side * 18.0 * e]}
    p["head"] = {"rotation": [10.0 * e + 2.0 * rub, -side * 12.0 * e, side * 14.0 * e]}
    for ear in ("ear_left", "ear_right"):
        near = (side > 0) == ear.endswith("left")
        sign = 1.0 if ear.endswith("left") else -1.0
        back = (35.0 + 6.0 * rub) * e if near else 12.0 * e
        p[ear] = {"rotation": [-back, 0.0, sign * (10.0 if near else 0.0) * e]}
        p[ear + "_tip"] = {"rotation": [-(14.0 if near else 4.0) * e, 0.0, 0.0]}
    _nose(p, 0.0)
    p["tail"] = {"rotation": [0.0, 0.0, 0.0]}
    foot = "hind_left" if side > 0 else "hind_right"
    for leg in LEGS:
        if leg != foot:
            _leg(p, leg, 0.0, LEGS[leg][3])
    at = _on(p, "head", SCRATCH_AT[0] + 0.5 * rub, SCRATCH_AT[1], side * SCRATCH_AT[2])
    hock = (SCRATCH_HOCK[0], z_of(SCRATCH_HOCK[1]))
    flat = math.degrees(math.atan2(1.15, HEEL - HIND_TOES - 0.4))        # the foot at rest, toes below the hock
    up = math.degrees(math.atan2(at[1] - hock[0], hock[1] - at[2]))      # the foot from the hock up to the ear
    down = _solved(p, foot, 0.0, LEGS[foot][3])
    raised = _solved(p, foot, at[1], at[2], heel=-(up + flat))
    _set(p, foot, [a + _near(b - a) * e for a, b in zip(down, raised)])
    # the leg swung out past the shoulder: the whole leg turned out about the hip (a lean out at the hip would bring the
    # toes, above it, in through the shoulder), and leaned out a little to keep the hock off the belly
    p[LEGS[foot][1][0]]["rotation"][1] = -side * SCRATCH_OUT * e
    p[LEGS[foot][1][0]]["rotation"][2] = -side * 6.0 * e
    return p


def _scratch_clip(side):
    name = "scratch_left" if side > 0 else "scratch_right"
    return _unwrap(_clip(name, SCRATCH_LEN, lambda t: _scratch(t, side), 104, loop=False))


WORKSHOP_CLIPS = clips
WORKSHOP_CLIP_INFO = {"notes": {
    "idle": "Sitting alert: the nose never still, one ear turning to a sound, then the other, a look round.",
    "rest": "Crouched and at ease, the ears laid along the back; an ear flicks once.",
    "hop": f"The slow hop it moves about with ({HOP['speed'] / 16:.2f} blocks a second): the sheet's start, air and landing.",
    "run": f"The run ({RUN['speed'] / 16:.1f} blocks a second): the same bound stretched long and low, the ears back.",
    "graze": "Grazing: the head down at the grass nipping blade by blade and chewing; once a loop it looks round.",
    "wash": "Washing its face once: sits up, licks its paws, wipes its face three times, strokes its ears through.",
    "flat": "Pressed flat in its scrape: belly and chin down, ears flat on the back, still but for its breath.",
    "death": "Death: a last kick, rolling onto its right side, the head lolling; held on the last frame.",
    "duet_snatched": "Caught by the martial eagle (the hare's part of the duet): grazing, it hears the wings, bolts one "
                     "bound, is struck and knocked onto its side, kicks and screams, goes still.",
    "dead": "Dead: death's last frame held (the hare left after the eagle's catch).",
    "stop": "Pulling up from the hop: brakes over its front paws, the hind feet land where it sits, it rocks back up, "
            "the ears come up; ends as idle starts.",
    "jink_left": f"The jink to the left: one stride of the run turning {JINK:.0f} degrees in the air, leaning in, the "
                 "white tail up.",
    "jink_right": f"The jink to the right: one stride of the run turning {JINK:.0f} degrees in the air, leaning in, the "
                  "white tail up.",
    "turn_left": f"Turning on the spot to the left: one small hop round of {SPOT_TURN:.0f} degrees, the head first.",
    "turn_right": f"Turning on the spot to the right: one small hop round of {SPOT_TURN:.0f} degrees, the head first.",
    "sit_up": "Sitting up tall on its haunches to look round, the forepaws hanging, once up on its toes; then down.",
    "scratch_left": "Scratching behind the left ear with the left hind foot, the head tipped to it.",
    "scratch_right": "Scratching behind the right ear with the right hind foot, the head tipped to it.",
}}


def export_game():
    """The game's files: the model, its texture and its clips (savanna assets)."""
    bones, png_bytes, w, h = workshop_look()
    write_assets({
        "geo/entity/scrub_hare.geo.json": geo("scrub_hare", bones, w, h, (2.0, 2.0, [0, 0.5, 0])),
        "textures/entity/scrub_hare.png": png_bytes,
        "animations/entity/scrub_hare.animation.json": animations(clips()),
    }, mod="savanna")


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
    made = clips()
    print(f"clips: {', '.join(made)}")
    for name, miss in MISSES.items():
        if miss > 0.05:
            print(f"  {name}: a toe fell {miss:.2f} px short of its spot")


if __name__ == "__main__":
    if "game" in sys.argv[1:]:
        export_game()
    else:
        main()
