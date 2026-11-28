"""The African bullfrog's model maker (docs/plans/prey-fish-and-frogs.md; the model workshop, stage 2: the plain 3D
shape). Remade 2026-11-20 from the user's two real photos (references/inspiration/bullfrog_photo_side.png and
bullfrog_photo_front.png), at the user's word: the first build (v1 to v4) copied the AI sheet's proportions, a tall box
head with a straight mouth and arms that did not join the body, and patching it kept that wrong start.

    python tools/workshop.py snapshot bullfrog --note "..."   keep this build as the next version
    python tools/workshop.py versions bullfrog                the versions page

Made 40 model pixels long, snout to rump (the sheet's 2.5 blocks), drawn in the game at 0.8 blocks for a male and 0.65
for a female. Units are model pixels (16 a block); the head to -Z, up +Y, left +X, the ground at y 0, the middle line at
x 0. Along the length the numbers use the outline's x, rump 0 to snout 40 (z = 20 - x here).

Read off the side photo on a model-pixel grid (13.9 photo pixels a model pixel):
- **Low and long:** the back rises from the rump (7 high) to its peak behind the eyes (19), half the length; the head
  slopes down from there to a blunt rounded snout (13 high at the tip).
- **The mouth (the user: "all frogs' mouths have this V shape"):** from the snout tip (12.6 high) the mouth line runs
  back and down to its corner under the eardrum (8.4 high, 13 pixels behind the snout); from above the snout is a
  rounded V, the head narrowing from the jaw corners to the tip. The lower jaw and the throat below it are their own
  bones (the gape for the lunge and the bite, the throat for calling).
- **Eyes:** Minecraft style, not from the photos (the user, 2026-11-20; EYE_LOOKS below); a round eardrum behind each
  eye; two small nostrils near the tip.
- **Legs joined and bent:** each is a chain of round pieces turned from joint to joint (the shoulder or hip inside the
  body, so nothing floats). The arm: the upper arm down and back from under the jaw corner to the elbow near the ground,
  the forearm forward to the wrist, the hand flat with four long plain fingers (no webbing on a frog's hand). The hind
  leg folded the way it sits: the thigh forward along the flank from the hip to the knee (the big haunch), the shin
  back under it to the heel, the foot forward again, flat and webbed with five toes (the user's detailed webbed foot
  comes later).
"""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_parts import (cube, curve, disc, profile, paint_faces, png, aim, rot, mat_mul, transpose, vsub,  # noqa: E402
                         vlen)


# --- round pieces, coarser than the monitor's (the frog is small in the game: 0.8 blocks) -----------------------------
# The shared limb() and ball() cut half-pixel slices with quarter-pixel radii (the monitor's legs, 6 blocks long);
# the frog's first remake cost 725 boxes that way. Here a piece is cut in one-pixel slices with radii to half a pixel,
# equal slices joined, and a joint is three slices; the shape is the same at the frog's size.
def limb(cubes, axis, centre, a0, a1, prof, part, lead=0.0):
    n = max(1, round(abs(a1 - a0)))
    runs = []
    for i in range(n):
        r = round(profile(prof, (i + 0.5) / n) * 2) / 2
        s0, s1 = a0 + (a1 - a0) * i / n, a0 + (a1 - a0) * (i + 1) / n
        if runs and runs[-1][0] == r:
            runs[-1][2] = s1
        else:
            runs.append([r, s0, s1])
    if lead:
        runs[0][1] -= lead * (1 if a1 > a0 else -1)
    for r, s0, s1 in runs:
        disc(cubes, axis, centre, r, s0, s1, part)


def ball(cubes, axis, centre, r, part):
    c = centre[axis]
    for r_, a, b in ((r * 0.72, -r, -r * 0.45), (r, -r * 0.45, r * 0.45), (r * 0.72, r * 0.45, r)):
        disc(cubes, axis, centre, round(r_ * 2) / 2, c + a, c + b, part)

# --- shape numbers (model pixels; along the outline's x, rump 0 to snout 40) ------------------------------------------
LENGTH = 40.0
TOP = ((0, 6.5), (3, 7.5), (7, 10.0), (10, 12.0), (15, 14.6), (20, 17.4), (25, 18.6), (30, 19.0), (33, 18.4),
       (36, 17.0), (38, 15.6), (39.3, 14.4), (40, 13.3))
BELLY = ((0, 2.4), (1.5, 1.2), (5, 0.7), (15, 0.4), (24, 0.6), (27, 2.0), (30, 3.4), (33, 4.6), (35, 5.6), (37, 7.0),
         (39, 10.0), (40, 12.0))
HALF_WIDTH = ((0, 5.0), (3, 8.5), (8, 11.0), (14, 12.0), (24, 12.0), (28, 11.5), (31, 10.8), (34, 9.6), (36.5, 7.8),
              (38.5, 5.6), (40, 3.0))          # from above: the head a rounded V from the jaw corners to the snout
MOUTH = ((27, 8.4), (31, 9.5), (34, 10.4), (37, 11.5), (40, 12.6))   # the mouth line, low at its corner
HEAD_FROM = 27.0         # the head and jaw bones start at the mouth's corner
THROAT_BELOW = 6.0       # the throat bone is the jaw below this height
ROUNDNESS = 2.4          # the cross-section's superellipse power: 2 an ellipse, higher squarer
FLAT_BELLY = 0.5         # how much of the lower half keeps its full width
EAR_AT, EAR_HEIGHT, EAR_R = 27.6, 13.2, 1.2
SLICE = 2.0
LAYER = 2.0

# The legs: joints in the outline's x (along), height, and out from the middle line (for the left leg).
ARM = ((29.0, 6.5, 8.0), (27.5, 4.8, 11.6), (32.0, 1.4, 12.6))       # shoulder (inside), elbow at the side under
                                                                    # the jaw corner, wrist forward and down (the front photo)
ARM_R = (((0, 2.2), (1, 1.9)), ((0, 2.0), (1, 1.6)))
LEG = ((5.0, 5.5, 7.5), (14.5, 5.0, 12.5), (4.5, 2.2, 11.8))        # hip (inside), knee, heel
LEG_R = (((0, 4.0), (0.45, 4.6), (1, 3.2)), ((0, 2.6), (1, 2.0)))


def outline_z(x):
    return LENGTH / 2 - x


def at(points, x):
    """The value at x along the length, eased between control points (x, value)."""
    return curve([(p / LENGTH, v) for p, v in points], x / LENGTH)


def half_width_at(x, y):
    """The body's half width at height y in the slice at x: a superellipse, flatter toward the belly."""
    top, belly = at(TOP, x), at(BELLY, x)
    mid, half_h = (top + belly) / 2, (top - belly) / 2
    u = (y - mid) / half_h
    if u < 0:
        u = -max(0.0, (-u - FLAT_BELLY) / (1 - FLAT_BELLY))
    k = max(0.0, 1 - abs(u) ** ROUNDNESS) ** (1 / ROUNDNESS)
    return at(HALF_WIDTH, x) * k


def body_slices(cubes_by_bone):
    """The body, head, jaw and throat as 2-pixel slices along the length, each a stack of layers (one box each); a
    layer that crosses the mouth line is split there so the jaw parts cleanly from the head."""
    for i in range(round(LENGTH / SLICE)):
        x0, x1 = i * SLICE, (i + 1) * SLICE
        xm = (x0 + x1) / 2
        top, belly = at(TOP, xm), at(BELLY, xm)
        in_head = xm >= HEAD_FROM
        mouth = at(MOUTH, xm) if in_head else None
        y = belly
        jaw_top = 0.0           # the half width of the jaw's top layer in this slice
        while y < top - 0.01:
            y1 = min(top, y + LAYER)
            if mouth is not None and y < mouth - 0.01 and mouth < y1 - 0.01:
                y1 = mouth
            ym = (y + y1) / 2
            hw = round(half_width_at(xm, ym) * 4) / 4
            if mouth is not None and abs(y1 - mouth) < 0.01:
                jaw_top = hw
            if mouth is not None and abs(y - mouth) < 0.01:
                # the upper lip: never narrower than the jaw under it, so the mouth's pink floor (the jaw's top face)
                # cannot show as a slit at the sides when the mouth is shut (the user, 2026-11-20)
                hw = max(hw, jaw_top)
            if hw >= 0.5:
                if not in_head:
                    bone, part = 'body', 'skin'
                elif ym >= mouth:
                    bone, part = 'head', 'skin'
                elif ym >= THROAT_BELOW:
                    bone, part = 'jaw', 'jaw'
                else:
                    bone, part = 'throat', 'throat'
                z0, z1 = sorted((outline_z(x0), outline_z(x1)))
                cubes_by_bone[bone].append(cube([-hw, y, z0], [hw, y1, z1], part))
            y = y1


def _box(cubes, x_a, x_b, y0, y1, z0, z1, part):
    """A box between two x values given in either order."""
    lo, hi = sorted((x_a, x_b))
    cubes.append(cube([lo, y0, z0], [hi, y1, z1], part))


# --- the eyes: Minecraft style (the user, 2026-11-20: "throw out all realism, I want them to look good in Minecraft";
# every earlier eye try deleted, nothing taken from it or from any picture). Straight square boxes on whole model
# pixels, never tilted, and the eye painted on their flat faces as pixel art, the way Minecraft's own mobs have them.
# Each eye is still its own bone, so it can blink later. A look is: the box (x from the middle line out, y, z with the
# snout to -z, all whole pixels; for the left eye, mirrored for the right), the pixel art on its front face and on
# its outer face, or one 'strip' running from the front face round the corner onto the outer face (rows from the box's top; 'g' skin, 'w' white, 'k' black, 'h' glint, 'd' dark lid, 'l' light lid; anything outside the art is skin), and
# extra skin boxes (a brow).
EYE_LOOKS = {
    # A, pop-up cubes: a cube standing up on top of the head at each front corner, a green lid on top.
    'cubes': {'box': ((2, 8), (15, 22), (-15, -9)),
              'front': ('gggggg', 'wwwwww', 'wwkkww', 'wwkkww', 'wwwwww'),
              'outer': ('gggggg', 'wwwwww', 'wkkwww', 'wkkwww', 'wwwwww'),
              'extra': ()},
    # B, side cubes: a cube poking straight out of each side of the head, its top level with the head's top, so the
    # head reads wide and flat from ahead.
    'sides': {'box': ((6, 12), (13, 19), (-15, -9)),
              'front': ('gggggg', 'wwwwww', 'wwwkkw', 'wwwkkw', 'wwwwww', 'gggggg'),
              'outer': ('gggggg', 'wwwwww', 'wkkwww', 'wkkwww', 'wwwwww', 'gggggg'),
              'extra': ()},
    # C, painted on: a flat plate set into each upper corner of the head, standing a pixel or two proud, the eye
    # painted on it the way a Minecraft cow's or pig's is (a white square and a black one), the black wrapping round
    # the front corner so it reads from ahead and from the side, under a square brow.
    'painted': {'box': ((6, 11), (12, 18), (-16, -8)),
                'front': ('ggggg', 'ggwkk', 'ggwkk', 'ggwkk', 'ggggg'),
                'outer': ('gggggggg', 'kkkwwwgg', 'kkkwwwgg', 'kkkwwwgg', 'gggggggg'),
                'extra': (((5, 12), (18, 19), (-17, -8)),)},
    # C2, painted on with more life (the user, 2026-11-20: "C is perfect, just edit it", less blocky, more detail;
    # C itself kept as v16). The eye is ONE eye wrapping round the plate's front outer corner (the user: the first C2
    # painted the front and the side each as its own eye, two glints, lids starting over at the corner): its art is
    # one strip, the front face's columns (from the inner edge to the corner) running straight on into the outer
    # face's (from the corner back). One pupil across the corner, one glint sitting on the corner itself (so it shows from ahead,
    # from the side and between), a dark upper lid line and a lighter lower
    # lid running unbroken round the corner and rounding the eye's ends; the brow tapers at its outer edge.
    'painted_detail': {'box': ((6, 11), (12, 18), (-16, -8)),
                       'strip': ('ggddd' 'ddddddgg',
                                 'ggwkh' 'hkkwwwdg',
                                 'ggwkk' 'kkkwwwwg',
                                 'gglkk' 'kkkwwllg',
                                 'gggll' 'llllllgg'),
                       'extra': (((5, 11), (18, 19), (-17, -8)), ((11, 12), (18, 18.5), (-16, -8)))},
}
EYE_LOOK = 'painted_detail'        # approved by the user 2026-11-20 ("YES that's perfect", v17)


def eye_bones(s):
    """One eye's bone (s = 1 left, -1 right), untilted, its boxes and pixel art from EYE_LOOKS[EYE_LOOK]."""
    look = EYE_LOOKS[EYE_LOOK]
    (x0, x1), (y0, y1), (z0, z1) = look['box']
    xa, xb = sorted((s * x0, s * x1))
    if 'strip' in look:                    # one eye round the corner: the front face's columns, then the side's
        w = x1 - x0
        front, outer = [r[:w] for r in look['strip']], [r[w:] for r in look['strip']]
    else:
        front, outer = look['front'], look['outer']
    info = {'s': s, 'x_in': s * x0, 'y1': y1, 'z0': z0, 'front': front, 'outer': outer}
    eye = cube([xa, y0, z0], [xb, y1, z1], 'eye')
    eye['_eye'] = info
    c = [eye]
    for (ex0, ex1), (ey0, ey1), (ez0, ez1) in look['extra']:
        ea, eb = sorted((s * ex0, s * ex1))
        c.append(cube([ea, ey0, ez0], [eb, ey1, ez1], 'skin'))
    name = 'eye_left' if s > 0 else 'eye_right'
    return {'name': name, 'parent': 'head', 'pivot': [s * (x0 + x1) / 2, y0, (z0 + z1) / 2], 'cubes': c}


# The blink (the bullfrog polish, 2026-11-20; docs/plans/bullfrog-polish.md, step 2). A real frog blinks by pulling its
# eyes down while a lower lid rises over them; the eye dipping alone read in the game as the eye ducking, never shutting.
# So each eye gets a lower lid, in two pieces, standing a hair in front of the eye plate (LID_PROUD), at rest exactly
# over the eye art's light lower-lid row so the approved look is unchanged:
#   lid_<side>      the lid itself, the skin's colour, one pixel high, its pivot on its bottom edge: a blink stretches it
#                   up LID_RISE pixels over the white and the pupil (scale, as the monitor's approved lids);
#   lid_rim_<side>  the lid's light edge, painted from that lower-lid row, a hair in front of the lid: a blink slides it
#                   up with the lid's top edge (stretched, a one-row lid read as a blank patch: the first film).
# Shut, the eye reads brow, dark upper lid line, light lid edge, skin: a closed eye. Both are children of the eye (they
# ride the swallow's eye pull) and are moved by the blink clip only (a layer of its own in the game, in every pose).
LID_ROW, LID_FROM, LID_SIDE_TO, LID_PROUD, LID_RISE = 4, 2, 7, 0.1, 3.0


def lid_bones(s):
    """One eye's lower lid and its rim (s = 1 left, -1 right): from front column LID_FROM round the corner to side
    column LID_SIDE_TO of the art's lower-lid row, a pixel high."""
    look = EYE_LOOKS[EYE_LOOK]
    (x0, x1), (y0, y1), (z0, z1) = look['box']
    w = x1 - x0
    row = look['strip'][LID_ROW]
    top = y1 - LID_ROW                                     # the row's top edge (rows count down from the plate's top)
    side = 'left' if s > 0 else 'right'
    pivot = [s * (x0 + x1) / 2, top - 1, (z0 + z1) / 2]
    bones = []
    for name, proud, art in ((f'lid_{side}', LID_PROUD, 'g' * len(row)), (f'lid_rim_{side}', 2 * LID_PROUD, row)):
        xa, xb = sorted((s * (x0 + LID_FROM), s * (x1 + proud)))
        c = cube([xa, top - 1, z0 - proud], [xb, top, z0 + LID_SIDE_TO], 'eye')
        c['_eye'] = {'s': s, 'x_in': s * x0, 'y1': top, 'z0': z0, 'front': (art[:w],), 'outer': (art[w:],)}
        bones.append({'name': name, 'parent': f'eye_{side}', 'pivot': pivot, 'cubes': [c]})
    return bones


ART = {'g': 'skin', 'w': 'eye_white', 'k': 'pupil', 'h': 'glint', 'd': 'lid_dark', 'l': 'lid_light'}


def eye_colour(c, face_, x, y, z):
    """An eye box's face, pixel by pixel, from its pixel art: the front face's columns counted from the inner edge,
    the outer face's from the front edge; rows from the top."""
    e = c['_eye']
    outer = 'east' if e['s'] > 0 else 'west'
    if face_ == 'north':
        art, col = e['front'], int((x - e['x_in']) * e['s'])
    elif face_ == outer:
        art, col = e['outer'], int(z - e['z0'])
    else:
        return PLAIN['skin']
    row = int(e['y1'] - y)
    if 0 <= row < len(art) and 0 <= col < len(art[row]):
        return PLAIN[ART[art[row][col]]]
    return PLAIN['skin']


def face(cubes):
    """The eardrum behind and below each eye and the nostrils on the snout's upper sides (the eyes are their own
    bones, eye_bones)."""
    for s in (1, -1):
        ez = outline_z(EAR_AT)
        side = half_width_at(EAR_AT, EAR_HEIGHT)
        _box(cubes, s * (side - 0.2), s * (side + 0.15), EAR_HEIGHT - EAR_R, EAR_HEIGHT + EAR_R, ez - EAR_R, ez + EAR_R,
             'ear')
        nz, ny = outline_z(37.2), at(TOP, 37.2)
        _box(cubes, s * 2.0, s * 2.8, ny - 0.4, ny + 0.1, nz - 0.35, nz + 0.35, 'pupil')                  # nostril


# --- the inside of the mouth and the tongue (the animations stage, 2026-11-20; the user: "the iconic tongue ... make the
# tongue actually detailed" and "smooth out the inside of the mouth a little") ----------------------------------------
# The inside of the mouth was the tops and bottoms of the 2-pixel body slices, stepping up toward the snout. It is now
# lined with flat plates: a floor on the jaw and a roof on the head, each its own bone tilted along the mouth line
# (nearly straight, MOUTH_SLOPE), standing a little proud of the steps and inset from the skin, so the open mouth shows
# one smooth surface and the shut mouth hides it. The tongue lies folded back on the floor as a real frog's does, fixed
# at the front of the mouth, its free end with the sticky pad toward the throat: three bones (root, middle, pad) so it
# can flip out over the jaw, stretch and curl.
# The user, 2026-11-20 (looks over realism): no white flecks in the mouth, no bony points on the jaw (the real
# odontoids, my addition, taken out), and the tongue coming out from further back in the mouth: its root now near the
# mouth's corner, the tongue lying forward along the floor with its pad at the front, shooting straight out of the mouth
# (a real frog's is fixed at the front and flips over).
MOUTH_SLOPE = math.degrees(math.atan2(MOUTH[-1][1] - MOUTH[0][1], MOUTH[-1][0] - MOUTH[0][0]))
MOUTH_LONG = (MOUTH[-1][0] - MOUTH[0][0]) / math.cos(math.radians(MOUTH_SLOPE))   # the line's length, corner to tip
FLOOR_UP, ROOF_DOWN, MOUTH_INSET = 0.4, 0.65, 1.3      # how far the plates stand past the slices' steps, the inset
TONGUE_AT = 2.5          # the tongue's root: this far along the mouth line from the corner (at the back: the user)
TONGUE = ((3.5, 1.5, 0.9), (3.0, 2.0, 1.0))            # the root piece and the middle: length, half width, thickness
PAD = (3.2, 2.6, 1.3)                                   # the sticky pad at the free end


def _mouth_along(d):
    """The outline's x of a point d along the mouth line from its corner."""
    return HEAD_FROM + d * math.cos(math.radians(MOUTH_SLOPE))


def mouth_bones():
    """The mouth's floor (on the jaw) with the tongue on it, and the roof (on the head). Each plate's bone
    is turned along the mouth line, so in its own space the line runs straight forward (to -z) from the corner at the
    pivot, level at the corner's height."""
    corner = outline_z(HEAD_FROM)
    y0 = at(MOUTH, HEAD_FROM)
    floor, roof = [], []
    d, step = 0.3, 1.0
    while d < MOUTH_LONG - 1.4:
        d1 = min(MOUTH_LONG - 1.4, d + step)
        a0, a1 = _mouth_along(d), _mouth_along(d1)
        hw = min(half_width_at(a, at(MOUTH, a) - 0.2) for a in (a0, (a0 + a1) / 2, a1)) - MOUTH_INSET
        if hw >= 0.5:
            hw = round(hw * 2) / 2
            floor.append(cube([-hw, y0 - 0.6, corner - d1], [hw, y0 + FLOOR_UP, corner - d], 'floor'))
            roof.append(cube([-hw, y0 - ROOF_DOWN, corner - d1], [hw, y0 + 0.35, corner - d], 'roof'))
        d = d1
    tilt = [-round(MOUTH_SLOPE, 3), 0.0, 0.0]
    bones = [{'name': 'mouth_floor', 'parent': 'jaw', 'pivot': [0, y0, corner], 'rotation': tilt, 'cubes': floor},
             {'name': 'mouth_roof', 'parent': 'head', 'pivot': [0, y0, corner], 'rotation': tilt, 'cubes': roof}]
    # the tongue, lying forward along the floor from its root at the back (built along -z, toward the snout)
    top = y0 + FLOOR_UP
    z = corner - TONGUE_AT
    parent = 'mouth_floor'
    for i, (ln, hw, th) in enumerate(TONGUE):
        c = [cube([-hw, top, z - ln], [hw, top + th, z + 0.3], 'tongue'),
             cube([-hw + 0.5, top + th, z - ln], [hw - 0.5, top + th + 0.25, z], 'tongue')]   # rounded on top
        name = f'tongue_{i + 1}'
        bones.append({'name': name, 'parent': parent, 'pivot': [0, top, round(z, 3)], 'cubes': c})
        parent, z = name, z - ln
    ln, hw, th = PAD                                         # the pad: wide and thick, rounded, notched at its end
    pad = [cube([-hw, top, z - ln + 0.7], [hw, top + th, z + 0.3], 'pad'),
           cube([-hw + 0.6, top, z - ln], [-0.45, top + th - 0.15, z - ln + 0.7], 'pad'),
           cube([0.45, top, z - ln], [hw - 0.6, top + th - 0.15, z - ln + 0.7], 'pad'),
           cube([-hw + 0.5, top + th, z - ln + 0.9], [hw - 0.5, top + th + 0.3, z - 0.2], 'pad')]
    bones.append({'name': 'tongue_pad', 'parent': parent, 'pivot': [0, top, round(z, 3)], 'cubes': pad})
    return bones


def chain(prefix, parent, joints, profiles, part):
    """A bent limb: one round piece from each joint to the next, each its own bone turned to point at the next joint
    (built straight down from its joint and turned, as tools/model_parts.round_leg does), with a round ball at each
    joint so the bend shows no gap. Returns the bones, the last joint's place before the turns and the last turn."""
    bones = []
    place = list(joints[0])
    turn_before = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
    for i, (a, b) in enumerate(zip(joints, joints[1:])):
        length = vlen(vsub(b, a))
        turn = aim((0, -1, 0), vsub(b, a))
        cubes = []
        limb(cubes, 1, place, place[1], place[1] - length, profiles[i], part, lead=0.5)
        ball(cubes, 1, place, profiles[i][0][1] + 0.2, part)
        name = f'{prefix}{i + 1}'
        bones.append({'name': name, 'parent': parent, 'pivot': [round(v, 3) for v in place],
                      'rotation': rot(mat_mul(transpose(turn_before), turn)), 'cubes': cubes})
        parent, turn_before = name, turn
        place = [place[0], place[1] - length, place[2]]
    return bones, place, turn_before


def world(x, y, out, s):
    """A joint from the outline's x, height and the distance out to one side (s = 1 left, -1 right)."""
    return [s * out, y, outline_z(x)]


def front_leg(s):
    name = 'left' if s > 0 else 'right'
    joints = [world(x, y, o, s) for x, y, o in ARM]
    bones, place, last = chain(f'arm_{name}_', 'body', joints, ARM_R, 'leg')
    # The hand: its own bone turned back square to the world, flat on the ground, four long plain fingers forward,
    # spread (no webbing on a frog's hand), knobbed at the tips.
    wx, wy, wz = place
    g = wy - joints[-1][1]                                     # the ground, in the hand's own unturned space
    hand = [cube([wx - 1.5, g, wz - 1.2], [wx + 1.5, g + 1.1, wz + 1.2], 'leg')]
    for off, ln in ((-1.6, 3.0), (-0.5, 3.6), (0.6, 3.4), (1.6, 2.6)):
        fx = wx + s * off
        hand.append(cube([fx - 0.45, g, wz - 1.2 - ln], [fx + 0.45, g + 0.8, wz - 1.0], 'leg'))
        hand.append(cube([fx - 0.55, g, wz - 1.4 - ln], [fx + 0.55, g + 0.9, wz - 0.6 - ln], 'toe'))
    bones.append({'name': f'hand_{name}', 'parent': bones[-1]['name'], 'pivot': [round(v, 3) for v in place],
                  'rotation': rot(transpose(last)), 'cubes': hand})
    return bones


def hind_leg(s):
    name = 'left' if s > 0 else 'right'
    joints = [world(x, y, o, s) for x, y, o in LEG]
    bones, place, last = chain(f'leg_{name}_', 'body', joints, LEG_R, 'leg')
    # The foot: flat, forward from the heel, webbed between five toes (one plate for now, wider at the front).
    hx, hy, hz = place
    g = hy - joints[-1][1]
    foot = [cube([hx - 1.6, g, hz - 5.0], [hx + 1.6, g + 1.2, hz + 1.0], 'leg'),
            cube([hx - 2.8, g, hz - 9.0], [hx + 2.8, g + 0.8, hz - 4.6], 'web')]
    for off, ln in ((-2.6, 2.0), (-1.3, 3.0), (0.0, 3.8), (1.3, 4.4), (2.6, 3.2)):
        fx = hx + s * off
        foot.append(cube([fx - 0.4, g, hz - 9.0 - ln], [fx + 0.4, g + 0.8, hz - 8.6], 'toe'))
    bones.append({'name': f'foot_{name}', 'parent': bones[-1]['name'], 'pivot': [round(v, 3) for v in place],
                  'rotation': rot(transpose(last)), 'cubes': foot})
    return bones


def model():
    cubes = {'body': [], 'head': [], 'jaw': [], 'throat': []}
    body_slices(cubes)
    face(cubes['head'])
    corner = outline_z(HEAD_FROM)
    bones = [
        {'name': 'root', 'pivot': [0, 0, 0], 'cubes': []},
        {'name': 'body', 'parent': 'root', 'pivot': [0, 6.0, 0], 'cubes': cubes['body']},
        {'name': 'head', 'parent': 'body', 'pivot': [0, at(MOUTH, HEAD_FROM), corner], 'cubes': cubes['head']},
        {'name': 'jaw', 'parent': 'head', 'pivot': [0, at(MOUTH, HEAD_FROM), corner], 'cubes': cubes['jaw']},
        {'name': 'throat', 'parent': 'jaw', 'pivot': [0, THROAT_BELOW, corner], 'cubes': cubes['throat']},
    ]
    for s in (1, -1):
        bones.append(eye_bones(s))
        bones += lid_bones(s)
    bones += mouth_bones()
    for s in (1, -1):
        bones += front_leg(s) + hind_leg(s)
    return bones


# --- plain colours (shape only; the pattern comes in the paint stage) --------------------------------------------------
PLAIN = {
    'skin': (92, 112, 52),        # olive green back
    'leg': (100, 116, 56),
    'jaw': (196, 190, 92),        # yellow-green lip and lower jaw
    'throat': (226, 206, 112),    # pale yellow throat
    'eye_white': (238, 236, 222),
    'pupil': (20, 18, 16),
    'glint': (255, 255, 255),     # the shine in the pupil
    'lid_dark': (58, 72, 32),     # the upper lid line under the brow
    'lid_light': (130, 148, 72),  # the lower lid
    'ear': (74, 88, 46),          # the eardrum, a shade darker
    'toe': (176, 168, 110),
    'web': (110, 122, 64),
}


def plain_colour(c, face_, x, y, z):
    if '_eye' in c:
        return eye_colour(c, face_, x, y, z)
    col = PLAIN[c['_part']]
    if c['_part'] in ('jaw', 'skin') and c['_bone'] in ('head', 'jaw'):
        mouth = at(MOUTH, max(HEAD_FROM, LENGTH / 2 - z))
        if abs(y - mouth) < 0.45:
            return (58, 46, 28)                                         # the dark mouth line round the face
    if c['_part'] == 'skin' and c['_bone'] == 'body' and y < 6.0:      # yellow low on the flanks
        f = max(0.0, min(1.0, (6.0 - y) / 3.0))
        col = tuple(a + (b - a) * f for a, b in zip(col, (196, 182, 70)))
    return col


# --- the paint (the workshop's stage 4, 2026-11-20): read off the user's side photo, Minecraft style -------------------
# Every texture pixel (one a model pixel) is coloured from where it lies on the model, in its own bone's unturned
# space, so a mark carries on across the overlapping boxes of the sliced body. A little noise on every pixel, as
# Minecraft's own textures have. The eyes keep their approved pixel art (eye_colour). All colours my picks from the
# photo; fun first.
PAINT = {
    'back': (66, 88, 34),         # dark olive green
    'head': (66, 92, 34),         # the head barely greener than the back: its top is one flat face that catches
    'snout': (66, 92, 34),        # the light, so it reads lighter than the stepped back in the same colour
    'dash': (30, 40, 18),         # the dark dashes along the back and flanks
    'wart': (118, 128, 58),       # pale warts
    'flank': (176, 168, 58),      # yellow-green low on the sides
    'yellow': (220, 190, 60),     # the yellow edge along the belly
    'orange': (232, 128, 36),     # behind the arm and in the groin
    'belly': (232, 214, 140),     # cream
    'lip': (196, 196, 72),        # the yellow line along the upper lip
    'mouth': (52, 40, 24),
    'inside': (196, 112, 104),    # the inside of the mouth, seen only in the gape (the animations stage)
    'floor': (186, 100, 98),      # the smooth floor of the mouth, a little darker than the roof
    'roof': (214, 140, 134),
    'tongue': (232, 128, 138),    # the tongue: pink, a darker groove down its middle, paler edges
    'groove': (190, 84, 100),
    'edge': (246, 168, 172),
    'pad': (214, 86, 106),        # the sticky pad: deeper rose
    'throat': (226, 204, 96),     # the yellow throat
    'blotch': (150, 156, 66),     # its olive mottling
    'leg': (74, 96, 38),
    'bar': (48, 62, 26),          # dark bars on the legs
    'toe': (196, 182, 112),
    'web': (128, 136, 70),
    'ear': (120, 104, 62),        # the eardrum, tan
    'nostril': (24, 20, 14),
}


def _hash(*v):
    """A steady random number 0 to 1 for whole-number coordinates (the same pixel always gets the same)."""
    h = 2166136261
    for n in v:
        h = ((h ^ (int(n) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 13
    h = (h * 0x5bd1e995) & 0xFFFFFFFF
    return (h ^ (h >> 15)) / 0xFFFFFFFF


def _noise(col, *v, amount=7):
    d = (_hash(*v, 99) - 0.5) * 2 * amount
    return tuple(max(0, min(255, c + d)) for c in col)


def _dash(along, across, chance, seed):
    """True where a dark dash lies: the skin is cut into cells 5 along and 3 across, and in some cells a dash 3 to 5
    long and 1 wide sits at a steady random place, stepping a pixel up or down along the way in some (the photo's dark
    wavy marks running front to back)."""
    ca, cc = along // 5, across // 3
    if _hash(ca, cc, seed) > chance:
        return False
    a0 = ca * 5 + int(_hash(ca, cc, seed, 1) * 2)
    length = 3 + int(_hash(ca, cc, seed, 3) * 3)
    c0 = cc * 3 + int(_hash(ca, cc, seed, 2) * 3)
    if not a0 <= along < a0 + length:
        return False
    wave = 1 if _hash(ca, cc, seed, 4) < 0.4 and along >= a0 + 2 else 0
    return across == c0 + wave


def _top_skin(along):
    """The back's colour blending into the head's over the shoulders (the outline's x 22 to 34), and how likely a
    dark mark is there (fading out onto the head): one rule for the body, the head and the brows, so there is no edge
    where the head's bone begins (the user, 2026-11-20: the change from dark to light green looked odd)."""
    from model_parts import smooth
    f = smooth((along - 22) / 12)
    base = tuple(a + (b - a) * f for a, b in zip(PAINT['back'], PAINT['head']))
    return base, 0.8 * (1 - smooth((along - 24) / 10))


def paint_colour(c, face_, x, y, z):
    part, bone = c['_part'], c['_bone']
    ix, iy, iz = int(x // 1), int(y // 1), int(z // 1)
    along = int((LENGTH / 2 - z) // 1)                         # the outline's x: rump 0 to snout 40
    across = ix if face_ in ('up', 'down') else iy             # the second direction on the skin
    if '_eye' in c:                                            # the approved eye art; its skin in the painted skin
        col = eye_colour(c, face_, x, y, z)
        if col != PLAIN['skin']:
            return col
        base, _ = _top_skin(along)
        return _noise(base, ix, iy, iz, amount=5)
    if part in ('floor', 'roof'):                              # the inside of the mouth: smooth, plain pink
        return _noise(PAINT[part], ix, iy, iz, amount=5)
    if part in ('tongue', 'pad'):                              # the groove down the middle, paler edges
        col = PAINT[part]
        if face_ in ('up', 'down'):
            ax = abs(x)
            if ax < 0.5:
                col = PAINT['groove']
            elif ax > (2.0 if part == 'pad' else 1.1):
                col = PAINT['edge']
        return _noise(col, ix, iy, iz, amount=5)
    if part == 'pupil':                                        # the nostrils
        return PAINT['nostril']
    if part == 'ear':
        return _noise(PAINT['ear'], ix, iy, iz, amount=5)
    if part in ('toe',):
        return _noise(PAINT['toe'], ix, iy, iz, amount=6)
    if part == 'web':
        return _noise(PAINT['web'], ix, iy, iz)
    if part == 'leg':
        # dark bars across the leg along its own length (each leg piece is built straight down in its own space)
        if bone.startswith(('arm', 'leg')) and int(y // 1.5) % 3 == 0 and _hash(ix, int(y // 1.5), iz) < 0.8:
            return _noise(PAINT['bar'], ix, iy, iz, amount=5)
        if _hash(ix, iy, iz, 7) < 0.02:
            return PAINT['wart']
        return _noise(PAINT['leg'], ix, iy, iz)
    if bone.startswith('eye'):                                 # the brow over each eye: the head's skin
        base, chance = _top_skin(along)
        if _dash(along, across, chance, 31):
            return _noise(PAINT['dash'], ix, iy, iz, amount=4)
        return _noise(base, ix, iy, iz, amount=5)
    if bone in ('head', 'jaw', 'throat'):
        # The mouth follows each slice's own jaw edge (the boxes step down slice by slice; a smooth painted line
        # crossed the steps and showed twice): the dark line along the top of the jaw's boxes, the yellow lip along
        # the bottom of the head's lowest boxes.
        (ox, oy, oz), (sx, sy, sz) = c['origin'], c['size']
        mid = LENGTH / 2 - (oz + sz / 2)
        mouth = at(MOUTH, mid)
        if bone == 'jaw' and abs(oy + sy - mouth) < 0.05 and face_ == 'up':
            return _noise(PAINT['inside'], ix, iy, iz, amount=6)          # the floor of the mouth, seen in the gape
        if bone == 'head' and abs(oy - mouth) < 0.05 and face_ == 'down':
            return _noise(PAINT['inside'], ix, iy, iz, amount=6)          # the roof of the mouth
        if bone == 'jaw' and abs(oy + sy - mouth) < 0.05 and y > oy + sy - 0.6:
            return PAINT['mouth']
        if bone == 'head' and abs(oy - mouth) < 0.05 and y < oy + 0.9:
            return _noise(PAINT['lip'], ix, iy, iz, amount=5)
        if bone in ('jaw', 'throat'):                          # the jaw and throat: yellow, mottled with olive
            if face_ == 'down' and y < 4:
                return _noise(PAINT['belly'], ix, iy, iz, amount=5)
            blot = _hash(ix // 2, iy // 2, iz // 2, 3) < 0.28
            return _noise(PAINT['blotch'] if blot else PAINT['throat'], ix, iy, iz, amount=6)
        base, chance = _top_skin(along)
        if _dash(along, across, chance, 31):
            return _noise(PAINT['dash'], ix, iy, iz, amount=4)
        return _noise(base, ix, iy, iz)
    # the body
    if face_ == 'down' or y < 1.2:
        return _noise(PAINT['belly'], ix, iy, iz, amount=5)
    if y < 3.0:                                                # the yellow edge, orange behind the arm and in the groin
        if 24 <= along <= 28 or 2 <= along <= 7:
            return _noise(PAINT['orange'], ix, iy, iz, amount=8)
        return _noise(PAINT['yellow'], ix, iy, iz, amount=6)
    if y < 5.5:
        if 24 <= along <= 28 and y < 4.5:
            return _noise(PAINT['orange'], ix, iy, iz, amount=8)
        if _dash(along, across, 0.5, 21):
            return _noise(PAINT['dash'], ix, iy, iz, amount=4)
        return _noise(PAINT['flank'], ix, iy, iz)
    base, chance = _top_skin(along)
    if _dash(along, across, chance, 31):
        return _noise(PAINT['dash'], ix, iy, iz, amount=4)
    if _hash(ix, iy, iz, 5) < 0.025:
        return PAINT['wart']
    return _noise(base, ix, iy, iz)


# The female (2026-11-20, my pick, inspired by the real bullfrog: females are smaller (the game draws her 0.65 blocks to
# his 0.8) and duller, olive-brown with a cream throat; the male's throat is yellow, brighter in the rains). Same model,
# same marks (the noise and dashes fall in the same places), only these colours changed.
FEMALE = {
    'back': (84, 82, 44), 'head': (86, 86, 46), 'snout': (86, 86, 46), 'dash': (44, 38, 20), 'wart': (130, 124, 76),
    'flank': (164, 150, 90), 'yellow': (200, 178, 108), 'orange': (204, 148, 86), 'belly': (234, 222, 176),
    'lip': (182, 174, 112), 'throat': (228, 216, 172), 'blotch': (156, 146, 98), 'leg': (88, 86, 48),
    'bar': (54, 50, 28), 'web': (128, 126, 80),
}


def female_colour(c, face_, x, y, z):
    global PAINT
    male = PAINT
    PAINT = dict(male, **FEMALE)
    try:
        return paint_colour(c, face_, x, y, z)
    finally:
        PAINT = male


LOOKS = {'painted': paint_colour, 'female': female_colour, 'plain': plain_colour}
GAME_LOOK = 'painted'


WORKSHOP_SHAPE = [
    ('ROUNDNESS', 'Cross-section squareness (2 round, 4 boxy)', 2.0, 4.0, 0.1),
    ('FLAT_BELLY', 'Flat belly (0 round, 1 flat)', 0.0, 0.9, 0.05),
]
WORKSHOP_PARTS = {'head': ['head'], 'eyes': ['eye_left', 'eye_right'], 'body': ['body'], 'front legs': ['arm_left_1', 'arm_right_1'],
                  'hind legs': ['leg_left_1', 'leg_right_1']}


WORKSHOP_LOOK = GAME_LOOK


def workshop_look():
    bones, rows, w, h = paint_faces(model(), 1, LOOKS[WORKSHOP_LOOK])
    return bones, png(rows), w, h


# --- the clips (the workshop's stage 5, 2026-11-20; the user: "Start animations") -----------------------------------
# Worked out pose by pose, as the monitor's are (tools/monitor_models.py): each hand and foot is put where it should be
# (on the ground, or where the move wants it) and its leg is bent to reach it, the elbow or knee bending the way it
# does at rest; a clip's value for a bone is its turn ADDED to the bone's rest turn, in the file's degrees. Fun first,
# inspired by the real bullfrog (docs/plans/prey-fish-and-frogs.md); every length and size my pick.
#   idle     sitting: the throat pumping (frogs breathe by pumping the floor of the mouth), a blink now and then (a frog
#            blinks by pulling its eyes down into its head), a small shift of weight.
#   walk     the heavy crawl: one leg at a time, hind left, front left, hind right, front right, the body rocking.
#   hop      a short hop: crouch, the hind legs kick out straight, the body flies stretched with the front legs
#            reaching, lands on its hands and folds up. The game throws the body; it stretches the clip to the flight.
#   leap     the long leap into the water from danger: a bigger kick, stretched long in the air, then nose down into
#            the water, arms forward; holds its last pose (the swim takes over).
#   swim     the frog kick: both hind legs together, kick, glide, draw up; the arms along the sides.
#   float    resting at the surface, legs spread out, a slow bob.
#   call     the deep whoop: the body lifts, the throat swells big and yellow, holds with a tremble, sinks.
#   puff     its threat at a player or anything big coming near: blown up, risen on straight front legs, mouth a
#            little open (the game holds it while the threat lasts).
#   attack   the ambush lunge and bite: a lurch forward with a huge gape, snapped shut, then the hands push the food in
#            while the eyes pull down to help swallow.
#   death    rolls onto its back, legs spread.
#   dig_in   shuffles backward into the mud or sand, the hind feet scraping in turn, the body rocking, sinking until
#            only the back and eyes show; holds there.
#   dug      dug in: still, only the throat and eyes moving.
#   dig_out  pushes up out of the ground and shakes off.
from model_parts import (clip as _sample, smooth, turn_x, turn_y, turn_z, mat_vec, vadd, unit, blend_turn, cross,  # noqa: E402
                         from_axes, align_turns,
                         animations, geo, game_faces, write_assets)

BODY_PIVOT = (0.0, 6.0, 0.0)
IDLE_LEN, WALK_LEN, HOP_LEN, LEAP_LEN, SWIM_LEN, FLOAT_LEN = 6.0, 1.4, 0.8, 1.1, 1.0, 3.0
TONGUE_LEN, TONGUE_FLIP, TONGUE_STRETCH, TONGUE_GAPE, TONGUE_LEAN = 0.7, -3.5, 3.9, 38.0, 4.0
CALL_LEN, PUFF_LEN, ATTACK_LEN, DEATH_LEN, DIG_LEN, DUG_LEN, DIG_OUT_LEN = 3.0, 2.0, 0.8, 1.0, 3.0, 6.0, 1.2
# the clasp (the male on the female's back; model pixels at his size, the clip's ground her back's top): his body's pitch
# and lift, his wrists (along the outline, below the ground, out to the side) and how far they turn in to grip, his heels
CLASP_LEN, CLASP_PITCH, CLASP_LIFT = 2.4, -6.0, 0.0
CLASP_HAND_AT, CLASP_GRIP, CLASP_HAND_OUT, CLASP_HAND_TURN = 27.0, 6.0, 8.5, 60.0
CLASP_HEEL_AT, CLASP_HEEL_DOWN, CLASP_HEEL_OUT, CLASP_FOOT_TURN = 8.0, 2.5, 11.5, 25.0
STALK_LEN, STALK_SWEEP, STALK_DUTY, STALK_LIFT = 1.0, 5.0, 0.75, -0.4   # the creep: long time down, body low; planted feet
# slide back 5.0 px in 0.75 s = 6.7 px/s, 0.0067 blocks a tick for a male (BullfrogEntity.STALK_CLIP_PACE; my picks)
WALK_SWEEP, WALK_DUTY, WALK_LIFT = 5.0, 0.7, 1.4       # each foot's sweep under the body, the time down, the body raised
KNEE_OUT, ELBOW_OUT, KNEE_EASE = 1.6, 1.0, 2.5                         # knees and elbows pushed out, fully once a foot is 2.5 px from its rest (my picks, measured)
BLINK_UP, BLINK_HOLD, BLINK_DOWN = 0.08, 0.06, 0.14       # the lids up, held shut, down (s; my picks: quick, a
                                                        # touch slower opening, as the crocodile's)
L_OUT = 1.0              # the climb's pulling hands a little out from the chest (the elbows clear of it)
CLIMB_LEN = 0.8           # the climb out of the water (BullfrogEntity.CLIMB_TICKS: 16)
BLINK_LEN = BLINK_UP + BLINK_HOLD + BLINK_DOWN + 0.02
DUG_DEPTH = 10.0                                        # how deep it sits dug in: the back and the eyes out


def _pulse(t, start, rise, hold, fall):
    """0 before start, easing up to 1 over rise, held, easing back to 0 over fall."""
    if t < start:
        return 0.0
    if t < start + rise:
        return smooth((t - start) / rise)
    if t < start + rise + hold:
        return 1.0
    return 1.0 - smooth((t - start - rise - hold) / fall)


def _ramp(t, keys):
    """A value easing from key to key ((time, value), ...); held before the first and after the last."""
    if t <= keys[0][0]:
        return keys[0][1]
    for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
        if t <= t1:
            return v0 + (v1 - v0) * smooth((t - t0) / (t1 - t0))
    return keys[-1][1]


def _bend_way(pole, dh):
    k = sum(x * y for x, y in zip(pole, dh))
    return unit([x - k * y for x, y in zip(pole, dh)])


SIDES = ((1, 'left'), (-1, 'right'))


def _frame(along, hinge):
    """A turn whose first axis lies along a limb piece and whose second along the hinge line (square to it)."""
    a = unit(along)
    k = sum(x * y for x, y in zip(hinge, a))
    b = unit([x - k * y for x, y in zip(hinge, a)])
    return from_axes(a, b, cross(a, b))


class _Poser:
    """Turns wanted bone turns into clip values, places the body, and bends each leg to reach a wanted hand or foot
    place (its wrist or heel, given on the ground's axes or the body's)."""

    def __init__(self):
        bones = model()
        self.rest = {b['name']: b.get('rotation', [0.0, 0.0, 0.0]) for b in bones}
        self.last = {}
        self.limbs = {}
        for s, side in SIDES:
            for kind, joints, prefix, end in (('arm', ARM, f'arm_{side}_', f'hand_{side}'),
                                              ('leg', LEG, f'leg_{side}_', f'foot_{side}')):
                S, E, W = [world(x, y, o, s) for x, y, o in joints]
                self.limbs[kind, side] = {'s': s, 'prefix': prefix, 'end': end, 'S': S, 'E': E, 'W': W,
                                          'l1': vlen(vsub(E, S)), 'l2': vlen(vsub(W, E)),
                                          'T1': aim((0, -1, 0), vsub(E, S)), 'T2': aim((0, -1, 0), vsub(W, E))}
                L = self.limbs[kind, side]
                dh = unit(vsub(W, S))
                hinge = cross(dh, _bend_way(vsub(E, S), dh))
                L['H1'] = _frame(vsub(E, S), hinge)
                # how far a knee is pushed out to the side, beyond bending the way it does at rest (bending only as
                # at rest swung the knees into the flank as a foot came forward or up: the user, 2026-11-20; a real
                # frog's knees point outward)
                L['out'] = (KNEE_OUT if kind == 'leg' else ELBOW_OUT) * vlen(vsub(E, S))
                L['H2'] = _frame(vsub(W, E), hinge)
        self.body()

    def value(self, name, m):
        """The clip value for a bone whose wanted turn against its parent is m: the difference from rest, kept within
        half a turn of the last value so the keys never spin round the long way. Every turn has two sets of three
        angles (x - 180, 180 - y, z - 180 is the same turn); the one nearer the last value is kept, so a hand turning
        past pointing straight up or down does not jump to the other set between two keys (the game blends the
        angles straight between keys, and a jump there spins the part round for a frame)."""
        r, rest = rot(m), self.rest[name]
        last = self.last.get(name, [0.0, 0.0, 0.0])
        best = None
        for cand in (r, [r[0] - 180.0, 180.0 - r[1], r[2] - 180.0]):
            v = []
            for a, b, l in zip(cand, rest, last):
                d = a - b
                d += 360.0 * round((l - d) / 360.0)
                v.append(round(d, 3))
            far = max(abs(x - l) for x, l in zip(v, last))
            if best is None or far < best[0]:
                best = (far, v)
        self.last[name] = best[1]
        return best[1]

    def body(self, p=None, pitch=0.0, roll=0.0, yaw=0.0, lift=0.0, fwd=0.0, scale=None):
        """Places the body: pitch raises the snout, roll lifts the left side, yaw turns the snout to the right, lift
        and fwd move it up and forward, scale blows it up (everything on it grows with it)."""
        self.B = mat_mul(mat_mul(turn_y(yaw), turn_x(pitch)), turn_z(roll))
        self.d = [0.0, lift, -fwd]
        self.sc = scale or [1.0, 1.0, 1.0]
        if p is not None:
            p['body'] = {'rotation': self.value('body', self.B), 'position': [0.0, round(lift, 3), round(-fwd, 3)]}
            if scale:
                p['body']['scale'] = [round(v, 4) for v in scale]

    def to_body(self, w):
        q = mat_vec(transpose(self.B), vsub(vsub(w, self.d), BODY_PIVOT))
        return [BODY_PIVOT[i] + q[i] / self.sc[i] for i in range(3)]

    def rest_end(self, kind, side):
        """Where the wrist or heel is at rest (the ground's axes)."""
        return list(self.limbs[kind, side]['W'])

    def limb(self, p, kind, side, W=None, F=None, in_body=False, way=None):
        """Bends the limb so its wrist or heel is at W and its hand or foot turned F (both on the ground's axes, or
        the body's if in_body); W and F default to rest. The elbow or knee bends out the way it does at rest, or
        toward way."""
        L = self.limbs[kind, side]
        S = list(L['S'])
        if W is None and not in_body:
            W = self.planted(kind, side)
        F = F or [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
        if in_body:
            Wb, Fb = list(W), F
        else:
            Wb, Fb = self.to_body(W), mat_mul(transpose(self.B), F)
        d = vsub(Wb, S)
        D = vlen(d)
        reach = 0.985 * (L['l1'] + L['l2'])
        if D > reach:
            d = [c * reach / D for c in d]
            Wb, D = vadd(S, d), reach
        D = max(D, abs(L['l1'] - L['l2']) * 1.02 + 0.01)
        dh = [c / D for c in d]
        a = (L['l1'] ** 2 - L['l2'] ** 2 + D * D) / (2 * D)
        h = math.sqrt(max(0.0, L['l1'] ** 2 - a * a))
        if way is None:                 # as at rest while the foot is where it rests; pushed out as the foot moves
            k = min(1.0, vlen(vsub(Wb, L['W'])) / KNEE_EASE) if L['out'] else 0.0
            way = vadd(vsub(L['E'], S), [L['s'] * L['out'] * k, 0.0, 0.0])
        pole = _bend_way(way, dh)
        E = [S[i] + a * dh[i] + h * pole[i] for i in range(3)]
        # both pieces turned in the plane of the bend, the joint a real hinge: each piece's frame (its length and the
        # hinge line) now, against the same at rest (aiming each piece on its own spun the forearm round its length
        # when it pointed back against its rest way, and the hand flipped with it)
        hinge = cross(dh, pole)
        T1 = mat_mul(mat_mul(_frame(vsub(E, S), hinge), transpose(L['H1'])), L['T1'])
        T2 = mat_mul(mat_mul(_frame(vsub(Wb, E), hinge), transpose(L['H2'])), L['T2'])
        pre = L['prefix']
        p[pre + '1'] = {'rotation': self.value(pre + '1', T1)}
        p[pre + '2'] = {'rotation': self.value(pre + '2', mat_mul(transpose(T1), T2))}
        p[L['end']] = {'rotation': self.value(L['end'], mat_mul(transpose(T2), Fb))}

    def limb_blend(self, p, kind, side, down, W, F, way=None):
        """A limb part way (down, 0 to 1) between planted (on the ground where it rests, turned flat) and free (W and F
        against the body)."""
        if down >= 0.999:
            return self.limb(p, kind, side)
        if way is not None:                         # the joint's way eased from its rest way as the limb lifts
            L = self.limbs[kind, side]
            rest_way = vsub(L['E'], L['S'])
            way = [rest_way[i] * down + way[i] * (1 - down) * vlen(rest_way) for i in range(3)]
        if down > 0.001:
            Wp = self.to_body(self.planted(kind, side))
            W = [Wp[i] + (W[i] - Wp[i]) * (1 - down) for i in range(3)]
            F = blend_turn(transpose(self.B), F, 1 - down)
        self.limb(p, kind, side, W, F, in_body=True, way=way)

    def planted(self, kind, side):
        """Where the wrist or heel goes for the hand or foot to lie flat on the ground at rest, the body blown up as it
        is (the sole lies further under a bigger limb)."""
        W = self.rest_end(kind, side)
        W[1] *= self.sc[1]
        return W

    def all_rest(self, p):
        """Every limb at its rest place on the ground (under the body as it is placed now)."""
        for s, side in SIDES:
            for kind in ('arm', 'leg'):
                self.limb(p, kind, side)


def _face(p, t, pump=0.0, blink=0.0, jaw=0.0, gape=0.0, throat=None):
    """The head's small parts: the throat (pump 0 to 1 a breath; or throat, a full scale), the eyes pulled down
    (blink 0 to 1), the jaw open (degrees) and the head tipped up (gape, degrees)."""
    sc = throat or [1.0 + 0.04 * pump, 1.0 + 0.16 * pump, 1.0 + 0.03 * pump]
    p['throat'] = {'scale': [round(v, 4) for v in sc]}
    p['jaw'] = {'rotation': [round(jaw, 3), 0.0, 0.0]}
    p['head'] = {'rotation': [round(-gape, 3), 0.0, 0.0]}
    for s, side in SIDES:
        p[f'eye_{side}'] = {'position': [0.0, round(-1.8 * blink, 3), round(0.4 * blink, 3)]}


def _breath(t, period=0.55):
    """The throat's quick pumping (frogs pump air in with the floor of the mouth, about two a second)."""
    return 0.5 - 0.5 * math.cos(2 * math.pi * t / period)


def _blink(t, at, length=0.32):
    return _pulse(t, at, length * 0.35, length * 0.15, length * 0.5)


def clips():
    out = {}

    def make(name, length, pose_at, steps_per_s=20, loop=True):
        out[name] = _sample(length, pose_at, max(4, round(length * steps_per_s)), loop)

    # idle: sitting, the throat pumping, a blink at 2.2 s, a slow small shift of weight
    P = _Poser()

    def idle(t):
        p = {}
        w = 2 * math.pi * t / IDLE_LEN
        P.body(p, pitch=0.8 * math.sin(w), roll=0.6 * math.sin(w + 1.0), lift=0.15 * math.sin(2 * w))
        P.all_rest(p)
        _face(p, t, pump=_breath(t))      # its blinks are the lids' own layer (the blink clip)
        return p
    make('idle', IDLE_LEN, idle)

    # walk: the crawl, one leg at a time (hind left, front left, hind right, front right), each foot down 0.7 of the
    # stride; in the body's frame a planted foot slides back at the walking speed (the game moves the frog forward at
    # it: WALK_SWEEP / (WALK_DUTY x WALK_LEN) model pixels a second)
    P = _Poser()
    order = {('leg', 'left'): 0.0, ('arm', 'left'): 0.25, ('leg', 'right'): 0.5, ('arm', 'right'): 0.75}

    def walk(t):
        p = {}
        u0 = t / WALK_LEN
        w = 2 * math.pi * u0
        P.body(p, pitch=1.5 + 0.8 * math.sin(2 * w), roll=2.5 * math.sin(w - 0.6), yaw=2.0 * math.sin(w + 0.9),
               lift=WALK_LIFT + 0.35 * math.sin(2 * w + 0.5))
        for (kind, side), ph in order.items():
            u = (u0 - ph) % 1.0
            W = P.rest_end(kind, side)
            if u < WALK_DUTY:                           # down: sliding back under the body
                W[2] += WALK_SWEEP * (u / WALK_DUTY - 0.5)
                F = None
            else:                                       # lifted and swung forward
                b = (u - WALK_DUTY) / (1 - WALK_DUTY)
                W[2] += WALK_SWEEP * (0.5 - smooth(b))
                W[1] += (2.4 if kind == 'leg' else 2.0) * math.sin(math.pi * b)
                F = turn_x((8 if kind == 'leg' else -12) * math.sin(math.pi * b))   # toes clear of the ground
            P.limb(p, kind, side, W, F)
        _face(p, t, pump=0.4 * _breath(t, 0.7))
        p['head']['rotation'][1] = round(-1.6 * math.sin(w + 0.9), 3)
        return p
    make('walk', WALK_LEN, walk, 30)

    # stalk (the polish's step 4, 2026-11-20): prey seen just out of reach gets a slow creep before the lunge, as real
    # frogs do. The walk's gait made low and careful: the body pressed down and nose a touch down, short slow steps
    # with the feet barely lifted, little rocking, the head steady and the throat still (no breathing pumps: all eyes).
    def stalk(t):
        p = {}
        u0 = t / STALK_LEN
        w = 2 * math.pi * u0
        P.body(p, pitch=-1.5 + 0.3 * math.sin(2 * w), roll=1.0 * math.sin(w - 0.6), lift=STALK_LIFT + 0.12 * math.sin(2 * w + 0.5))
        for (kind, side), ph in order.items():
            u = (u0 - ph) % 1.0
            W = P.rest_end(kind, side)
            if u < STALK_DUTY:
                W[2] += STALK_SWEEP * (u / STALK_DUTY - 0.5)
                F = None
            else:
                b = (u - STALK_DUTY) / (1 - STALK_DUTY)
                W[2] += STALK_SWEEP * (0.5 - smooth(b))
                W[1] += 1.2 * math.sin(math.pi * b)
                F = turn_x((5 if kind == 'leg' else -8) * math.sin(math.pi * b))
            P.limb(p, kind, side, W, F)
        _face(p, t, gape=-2.0)
        return p
    make('stalk', STALK_LEN, stalk, 30)

    def jump(t, length, air_from, air_to, land_to, dive):
        """The hop and the leap: crouch, kick, fly stretched, land (the hop on its hands, then folding up; the leap nose
        down into the water, arms forward, held). Times in parts of the clip. Each limb is either planted (on the
        ground under the frog as at rest) or free (placed against the body), blended over a few frames at take-off and
        landing, so nothing snaps as the frog leaves the ground."""
        u = t / length
        crouch = _pulse(u, 0.0, 0.12, 0.0, 0.08) if u < 0.2 else 0.0
        kick = smooth(min(1.0, max(0.0, (u - 0.12) / (air_from - 0.12))))
        fold_from = (air_from + air_to) / 2 + 0.05             # the hind legs drawn in from late in the flight
        fold = 0.0 if dive else smooth(min(1.0, max(0.0, (u - fold_from) / (land_to - fold_from))))
        if dive:
            pitch = _ramp(u, ((0.0, 0.0), (0.12, 4.0), (air_from, 30.0), ((air_from + air_to) / 2, 0.0), (air_to, -34.0)))
        else:
            pitch = _ramp(u, ((0.0, 0.0), (0.12, 4.0), (air_from, 26.0), ((air_from + air_to) / 2, 2.0),
                              (air_to, -12.0), (land_to, -5.0), (1.0, 0.0)))
        r = math.radians(pitch)
        # the hips stay up as the snout rises (the frog tips about its hind end), the chest as it falls (onto its hands)
        lift = -0.4 * crouch + 4.0 * kick * (1 - fold) + 15.0 * math.sin(max(0.0, r)) * 0.9             + (0.0 if dive else 11.0 * math.sin(max(0.0, -r)))
        p = {}
        P.body(p, pitch=pitch, lift=lift)
        ext = kick * (1 - fold)                                 # how straight the hind legs are
        hind_down = 1.0 - smooth(min(1.0, max(0.0, (u - 0.12) / 0.08)))
        if not dive:
            hind_down = max(hind_down, smooth(min(1.0, max(0.0, (u - land_to) / (1.0 - land_to)))))
        sweep = _ramp(u, ((0.1, 0.0), (air_from, 1.0), ((air_from + air_to) / 2, 0.0), (air_to, -1.0),
                          (1.0, -1.0 if dive else 0.0)))
        hands_down = 1.0 - smooth(min(1.0, max(0.0, (u - 0.1) / 0.1)))
        if not dive:
            hands_down = max(hands_down, smooth(min(1.0, max(0.0, (u - air_to + 0.05) / 0.07))))
        for s, side in SIDES:
            L = P.limbs['leg', side]
            R = L['l1'] + L['l2']
            rest = list(L['W'])
            back = [L['S'][i] + c * 0.97 * R for i, c in enumerate(unit([s * 3.0 / R, -0.3, 0.95]))]
            free = [rest[i] + (back[i] - rest[i]) * ext for i in range(3)]
            if fold > 0:                                        # drawn in: the heel kept high enough for the toes,
                a = math.radians(165 * ext)                     # pointing down as they pass, to clear the ground
                heel = mat_vec(P.B, vsub(free, BODY_PIVOT))[1] + BODY_PIVOT[1] + P.d[1]
                free[1] += max(0.0, 13.5 * math.sin(a) + 1.0 - heel) * smooth(min(1.0, fold * 4))
            # the foot opens out behind as the leg straightens (toes passing down: pushing off on their tips), and
            # folds back the same way as the legs are drawn in at the end of the flight
            P.limb_blend(p, 'leg', side, hind_down, free, turn_x(-165 * ext))
            ar = list(P.limbs['arm', side]['W'])
            if sweep >= 0:                                      # swept back along the flank, fingers trailing
                Wa = [ar[0] - s * 2.0 * sweep, ar[1] + 3.0 * sweep, ar[2] + 9.0 * sweep]
                Fa = turn_x(110 * sweep)
            else:                                               # reaching forward (and down, to land)
                k = -sweep
                Wa = [ar[0] - s * (2.5 if dive else 0.0) * k, ar[1] + (2.5 if dive else -0.5) * k,
                      ar[2] - (10.0 if dive else 5.0) * k]
                Fa = turn_x(-20 * k)
            P.limb_blend(p, 'arm', side, hands_down, Wa, Fa, way=[s * 1.0, 0.3, 0.0])   # the elbow out to the side
        _face(p, t, blink=_pulse(u, air_to - 0.08, 0.05, 0.05, 0.1) if dive else 0.0)
        return p

    P = _Poser()
    make('hop', HOP_LEN, lambda t: jump(t, HOP_LEN, 0.3, 0.6, 0.8, False), 40, False)
    # hop_dive (the polish's step 5, 2026-11-20): a hop whose landing is water dives instead of landing on its hands:
    # the same kick and flight, then nose down, arms forward, legs trailing (the leap's dive at a hop's size); holds its
    # last pose until the water takes it (the float or the swim blends in)
    P = _Poser()
    make('hop_dive', HOP_LEN, lambda t: jump(t, HOP_LEN, 0.3, 0.6, 0.8, True), 40, 'hold')
    P = _Poser()
    make('leap', LEAP_LEN, lambda t: jump(t, LEAP_LEN, 0.25, 0.7, 0.85, True), 40, 'hold')

    # swim: the frog kick, both hind legs together; the arms along the sides
    P = _Poser()

    def swim(t):
        u = t / SWIM_LEN
        kick = _ramp(u, ((0.0, 0.0), (0.25, 1.0), (0.55, 1.0), (0.95, 0.0), (1.0, 0.0)))
        p = {}
        P.body(p, pitch=4.0 - 3.0 * kick, lift=0.0, fwd=0.6 * math.sin(2 * math.pi * u))
        for s, side in SIDES:
            L = P.limbs['leg', side]
            folded = [s * 13.0, 6.5, 12.0]                       # drawn up beside the hips, feet turned out
            straight = [s * 9.0, 4.0, L['S'][2] + 0.97 * (L['l1'] + L['l2']) - 1.0]
            W = [folded[i] + (straight[i] - folded[i]) * kick for i in range(3)]
            F = turn_y(-s * (130 + 50 * kick)) if kick < 0.999 else turn_y(-s * 180)
            P.limb(p, 'leg', side, W, F, in_body=True)
            ar = P.rest_end('arm', side)
            P.limb(p, 'arm', side, [ar[0] - s * 1.5, 4.5, ar[2] + 7.0], turn_x(60), in_body=True)
        _face(p, t)
        return p
    make('swim', SWIM_LEN, swim, 30)

    # climb_out (the polish's step 5, 2026-11-20): out of the water onto a bank up to a block above it, a move of its
    # own (the game carries the frog up, then forward onto the bank, over the clip's 0.8 s: BullfrogEntity.CLIMB_*). The
    # arms reach up and forward onto the bank, the body tips up, the arms pull as the body comes up over them, the hind
    # legs drawn up from the swim kick it on, then it folds into sitting.
    P = _Poser()

    def climb_out(t):
        u = t / CLIMB_LEN
        p = {}
        pitch = _ramp(u, ((0.0, 4.0), (0.25, 26.0), (0.55, 20.0), (0.8, 5.0), (1.0, 0.0)))
        P.body(p, pitch=pitch, lift=_ramp(u, ((0.0, 0.0), (0.6, 1.0), (1.0, 0.0))))
        reach = _ramp(u, ((0.0, 0.0), (0.22, 1.0), (0.35, 1.0), (0.62, 0.0)))    # hands up and forward onto the bank
        pull = _ramp(u, ((0.25, 0.0), (0.6, 1.0), (0.9, 0.0)))                  # and back under the chest
        kick = _ramp(u, ((0.36, 0.0), (0.68, 1.0), (0.76, 1.0), (0.97, 0.0)))
        sit = _ramp(u, ((0.74, 0.0), (1.0, 1.0)))
        for s, side in SIDES:
            ar = P.rest_end('arm', side)
            W = [ar[0] + L_OUT * pull * (1 if s > 0 else -1), ar[1] + 9.0 * reach - 1.0 * pull, ar[2] - 7.0 * reach + 2.5 * pull]
            P.limb(p, 'arm', side, W, turn_x(-30 * reach), in_body=True)
            L = P.limbs['leg', side]
            folded = [s * 13.0, 6.5, 12.0]                       # the swim's drawn-up legs
            straight = [s * 9.0, 4.0, L['S'][2] + 0.97 * (L['l1'] + L['l2']) - 1.0]
            rest = P.rest_end('leg', side)
            swum = [folded[i] + (straight[i] - folded[i]) * kick for i in range(3)]
            W = [swum[i] + (rest[i] - swum[i]) * sit for i in range(3)]
            F = turn_y(-s * (130 + 50 * kick) * (1 - sit)) if sit < 0.999 else None
            P.limb(p, 'leg', side, W, F, in_body=sit < 0.999)
        _face(p, t, gape=-4.0 * reach)
        return p
    make('climb_out', CLIMB_LEN, climb_out, 40, 'hold')

    # float: at the surface, the legs spread out, a slow bob
    P = _Poser()

    def float_(t):
        w = 2 * math.pi * t / FLOAT_LEN
        p = {}
        P.body(p, pitch=2.0 + 1.0 * math.sin(w), roll=1.0 * math.sin(w + 1.3), lift=0.4 * math.sin(w))
        for s, side in SIDES:
            drift = 0.6 * math.sin(w + (0 if s > 0 else 1.5))
            P.limb(p, 'leg', side, [s * (19.0 + drift), 3.0 + drift * 0.5, 26.0], turn_y(-s * 150), in_body=True)
            P.limb(p, 'arm', side, [s * (16.0 + drift * 0.5), 3.0, -12.0], turn_y(s * 30), in_body=True)
        _face(p, t, pump=_breath(t, 1.0))
        return p
    make('float', FLOAT_LEN, float_)

    # call: the body lifts, the throat swells big, holds with a tremble, sinks
    P = _Poser()

    def call(t):
        swell = _pulse(t, 0.25, 0.3, 0.9, 0.45)
        up = _pulse(t, 0.0, 0.3, 1.3, 0.5)
        tremble = 0.06 * math.sin(2 * math.pi * 12 * t) * _pulse(t, 0.55, 0.05, 0.85, 0.05)
        p = {}
        P.body(p, pitch=7.0 * up, lift=1.2 * up, scale=[1.0 - 0.03 * swell, 1.0 - 0.02 * swell, 1.0])
        P.all_rest(p)
        _face(p, t, pump=0.0 if swell > 0.01 else _breath(t, 0.6),
              throat=[1.0 + 0.08 * swell + tremble, 1.0 + 1.0 * swell + tremble, 1.0 + 0.35 * swell])   # down under the chin
        return p
    make('call', CALL_LEN, call, 30, loop=False)   # the game plays it once (R12-32)

    # puff: blown up, risen on straight front legs, the mouth a little open, rocking toward the threat
    P = _Poser()

    def puff(t):
        w = 2 * math.pi * t / PUFF_LEN
        p = {}
        P.body(p, pitch=10.0 + 1.5 * math.sin(w), lift=2.6 + 0.4 * math.sin(w), fwd=0.5 * math.sin(w),
               scale=[1.14, 1.12, 1.06])
        P.all_rest(p)
        _face(p, t, jaw=10.0 + 3.0 * math.sin(w), gape=3.0, throat=[1.2, 1.5, 1.15])
        return p
    make('puff', PUFF_LEN, puff)

    # clasp (the river tie-up part B, 2026-11-23): the male on the female's back, the game setting him on her (her back's
    # top under his feet, the clip's ground). He lies along her, snout a touch up, his arms down round her waist just
    # behind her arms (the hands on her flanks, CLASP_GRIP below the clip's ground, turned in to grip), his hind legs
    # folded down along her hips; a slow squeeze now and then, the throat pumping.
    P = _Poser()

    def clasp(t):
        w = 2 * math.pi * t / CLASP_LEN
        squeeze = _pulse(t / CLASP_LEN, 0.35, 0.12, 0.18, 0.2)
        p = {}
        P.body(p, pitch=CLASP_PITCH + 1.0 * squeeze, lift=CLASP_LIFT - 0.3 * squeeze, fwd=0.0, roll=0.6 * math.sin(w))
        for s, side in SIDES:
            W = world(CLASP_HAND_AT, -CLASP_GRIP, CLASP_HAND_OUT - 0.4 * squeeze, s)
            P.limb(p, 'arm', side, W, turn_z(s * CLASP_HAND_TURN))
            H = world(CLASP_HEEL_AT, -CLASP_HEEL_DOWN, CLASP_HEEL_OUT, s)
            P.limb(p, 'leg', side, H, turn_z(s * CLASP_FOOT_TURN))
        _face(p, t, pump=0.6 * _breath(t, 0.8))
        return p
    make('clasp', CLASP_LEN, clasp)

    # attack: the lunge, a huge gape, snapped shut, the hands pushing the food in, the eyes pulled down to swallow
    P = _Poser()

    def attack(t):
        lunge = _ramp(t, ((0.0, 0.0), (0.07, -0.15), (0.2, 1.0), (0.32, 1.0), (0.62, 0.0)))
        gape = _ramp(t, ((0.06, 0.0), (0.17, 1.0), (0.22, 1.0), (0.26, 0.0)))
        swallow = _pulse(t, 0.3, 0.08, 0.18, 0.12)
        p = {}
        P.body(p, pitch=-7.0 * max(0.0, lunge) + 4.0 * swallow, fwd=6.0 * lunge,
               lift=2.6 * max(0.0, lunge) + 15.0 * math.sin(math.radians(4.0 * swallow)))   # hips up as it swallows
        for s, side in SIDES:
            P.limb(p, 'leg', side)
            ar = P.rest_end('arm', side)
            reach = max(0.0, lunge) * (1 - swallow)
            push = _pulse(t, 0.3 + (0.0 if s > 0 else 0.08), 0.08, 0.06, 0.1)   # one hand, then the other
            W = [ar[0], ar[1] + 1.5 * reach, ar[2] - 7.0 * reach]
            W = [W[0] - s * 3.0 * push, W[1] + 4.0 * push, W[2] - 4.0 * push]
            P.limb(p, 'arm', side, W, turn_x(-20 * reach + 35 * push) if (reach or push) else None,
                   way=[s * 1.0, 0.0, 0.6])                    # the elbow out and back as the hand comes up
        _face(p, t, jaw=38.0 * gape, gape=12.0 * gape, blink=swallow)
        return p
    make('attack', ATTACK_LEN, attack, 40, False)

    # tongue: the flick for small prey close by (the user, 2026-11-20: "the iconic tongue"): the mouth opens wide, the
    # tongue shoots straight out from the back of the mouth along its floor, stretching, the pad dipping onto the prey
    # and slapping down, holds a moment, snaps back in with it, the mouth shuts and the eyes pull down to swallow
    P = _Poser()

    def tongue(t):
        opened = _ramp(t, ((0.0, 0.0), (0.06, 1.0), (0.34, 1.0), (0.4, 0.0)))
        flip = _ramp(t, ((0.05, 0.0), (0.14, 1.0), (0.23, 1.0), (0.34, 0.0)))     # how far out
        lag = _pulse(t, 0.05, 0.04, 0.0, 0.06) - _pulse(t, 0.23, 0.04, 0.0, 0.07)   # the outer half trailing
        press = _pulse(t, 0.14, 0.03, 0.05, 0.04)                                     # the pad slapped down
        swallow = _pulse(t, 0.4, 0.06, 0.1, 0.12)
        lean = _ramp(t, ((0.0, 0.0), (0.12, 1.0), (0.3, 1.0), (0.5, 0.0)))
        p = {}
        P.body(p, pitch=-TONGUE_LEAN * lean + 3.0 * swallow, lift=15.0 * math.sin(math.radians(3.0 * swallow)))
        P.all_rest(p)
        _face(p, t, jaw=TONGUE_GAPE * opened, gape=6.0 * opened, blink=swallow)
        stretch = 1.0 + (TONGUE_STRETCH - 1.0) * flip
        p['tongue_1'] = {'rotation': [round(TONGUE_FLIP * flip, 3), 0.0, 0.0],      # aimed a little down to the prey
                         'scale': [1.0, 1.0, round(stretch, 4)]}              # longer, still fat and fleshy
        p['tongue_2'] = {'rotation': [round(-8.0 * lag, 3), 0.0, 0.0]}
        p['tongue_pad'] = {'rotation': [round(30.0 * press + 10.0 * lag, 3), 0.0, 0.0],
                           'scale': [round(1.0 + 0.25 * press, 4), round(1.0 - 0.3 * press, 4), round(1.0 / stretch, 4)]}
        return p
    make('tongue', TONGUE_LEN, tongue, 60, False)

    # death: rolls onto its back, the legs spread out and up
    P = _Poser()

    def death(t):
        """Rolls onto its back. The body is lifted by how far its side would reach under the ground at each angle of
        the roll (its cross-section, with the big haunch drawn in beside it, about 14 pixels to the side of the middle, 0.4 to 19 high round the pivot at 6),
        so it rolls on its side instead of through the ground or floating, and every leg is drawn in close to the body
        while it rolls, then spread out and up once it lies on its back."""
        f = smooth(min(1.0, t / 0.7))
        th = math.radians(180.0 * f)
        low = BODY_PIVOT[1] - 14.0 * abs(math.sin(th)) + min((0.4 - BODY_PIVOT[1]) * math.cos(th),
                                                              (19.0 - BODY_PIVOT[1]) * math.cos(th))
        p = {}
        P.body(p, roll=180.0 * f, lift=max(0.0, -low))
        tuck = math.sin(math.pi * f)                           # drawn in during the roll
        spread = smooth(max(0.0, (f - 0.6) / 0.4))             # spread out on its back
        for s, side in SIDES:
            rest_b = P.rest_end('leg', side)
            P.limb(p, 'leg', side, [rest_b[0] + s * (6.0 * spread - 4.0 * tuck), rest_b[1] + 3.0 * spread + 4.0 * tuck,
                                    rest_b[2] + 6.0 * spread], turn_x(-30 * spread), in_body=True,
                   way=vsub(P.limbs['leg', side]['E'], P.limbs['leg', side]['S']))   # limp: no knee pushed out
            ra = P.rest_end('arm', side)
            P.limb(p, 'arm', side, [ra[0] + s * (3.0 * spread - 3.5 * tuck), ra[1] + 2.0 * spread + 3.0 * tuck,
                                    ra[2] - 1.0 * spread + 2.0 * tuck], None, in_body=True,
                   way=vsub(P.limbs['arm', side]['E'], P.limbs['arm', side]['S']))
        _face(p, t, jaw=8.0 * f, blink=f)
        return p
    make('death', DEATH_LEN, death, 30, 'hold')

    # dig_in: backward into the ground, the hind feet scraping in turn, rocking, sinking until the back and eyes show
    P = _Poser()

    def dig_pose(p, t, sink, scrape_amount):
        w = 2 * math.pi * t / 0.75
        P.body(p, pitch=5.0 * math.sin(math.pi * min(1.0, sink)) + 1.0, roll=5.0 * math.sin(w) * scrape_amount,
               lift=-DUG_DEPTH * sink, fwd=0.0)
        for s, side in SIDES:
            rest_b = list(P.limbs['leg', side]['W'])
            sc = max(0.0, math.sin(w + (0 if s > 0 else math.pi))) * scrape_amount   # each foot in turn
            P.limb(p, 'leg', side, [rest_b[0] + s * 2.5 * sc, rest_b[1] + 0.5 * sc, rest_b[2] + 3.5 * sc],
                   turn_y(-s * 30 * sc), in_body=True)
            ra = P.limbs['arm', side]['W']
            P.limb(p, 'arm', side, [ra[0] - s * 1.5 * sink, ra[1] + 1.0 * sink, ra[2] + 2.0 * sink], None, in_body=True)

    def dig_in(t):
        p = {}
        sink = smooth(min(1.0, t / (DIG_LEN * 0.9)))
        dig_pose(p, t, sink, 1.0 - smooth(max(0.0, (t - DIG_LEN * 0.8) / (DIG_LEN * 0.2))))
        _face(p, t, pump=_breath(t))
        return p
    make('dig_in', DIG_LEN, dig_in, 30, 'hold')

    P = _Poser()

    def dug(t):
        p = {}
        dig_pose(p, t, 1.0, 0.0)
        _face(p, t, pump=0.6 * _breath(t, 0.8))
        return p
    make('dug', DUG_LEN, dug)

    P = _Poser()

    def dig_out(t):
        p = {}
        rise = 1.0 - smooth(min(1.0, t / (DIG_OUT_LEN * 0.6)))
        shake = math.sin(2 * math.pi * t / 0.18) * _pulse(t, DIG_OUT_LEN * 0.55, 0.08, 0.15, 0.15)
        dig_pose(p, t, rise, 0.0)
        p['body']['rotation'][2] = round(p['body']['rotation'][2] + 7.0 * shake, 3)
        _face(p, t, blink=_pulse(t, DIG_OUT_LEN * 0.5, 0.08, 0.2, 0.1))
        return p
    make('dig_out', DIG_OUT_LEN, dig_out, 30, False)

    # blink: the lower lids (and their light rims) rise over the eyes and drop again (2026-11-20, the polish's step 2). Only the lids move, so
    # the game plays it on a layer of its own over any other clip (BullfrogEntity's blink controller, every 4 to 10 s).
    def blink(t):
        shut = _pulse(t, 0.0, BLINK_UP, BLINK_HOLD, BLINK_DOWN)
        p = {}
        for _, side in SIDES:
            p[f'lid_{side}'] = {'scale': [1.0, round(1.0 + LID_RISE * shut, 3), 1.0]}
            p[f'lid_rim_{side}'] = {'position': [0.0, round(LID_RISE * shut, 3), 0.0]}
        return p
    make('blink', BLINK_LEN, blink, 60, False)
    # one pose written one way at every clip change the game makes (BUGS 427, 2026-11-28): each clip's numbers are
    # smooth from its own start, so the climb out ended its feet a whole turn on from the idle, and the swim's and the
    # float's feet were 360 apart; the turns are rewritten (the poses unchanged) the way that wastes least turning over
    # the plan's clip changes. The hind foot truly goes once round over into the water, swim, climb out, sit (in over
    # its toes, out round the side), so one turn is left: on the changes into the swim, the leap's and the hop's dive
    # (a 153-degree roll of the foot taken the other way round, 70 further) and the clasp's (rare).
    plan = json.loads((Path(__file__).resolve().parent.parent / 'savanna/src/main/resources/assets/antcolonies/body_plans'
                       / 'bullfrog.json').read_text(encoding='utf-8'))
    rest = {b['name']: b.get('rotation', [0.0, 0.0, 0.0]) for b in model()}
    return align_turns(out, rest, [tuple(p) for p in plan['checks']['switches']])


def WORKSHOP_CLIPS():
    return clips()


# For the versions page's clip player: the game's arc for the thrown clips (launch and landing as parts of the clip,
# as tools/frog_check.py), the made size against the game's (a male drawn at 0.32), the water clips and their surface
# (blocks at made size: the back and the eyes out), and a line about each clip.
WORKSHOP_CLIP_INFO = {
    'flight': {'hop': [0.12, 0.6], 'hop_dive': [0.12, 0.6], 'leap': [0.12, 0.7]}, 'scale': 0.32, 'water': ['swim', 'float'], 'surface': 0.7,
    'notes': {
        'idle': 'Sitting: the throat pumping, a slow shift of weight (its blinks are the blink clip, played over any pose).',
        'blink': 'The blink: the lower lids rise over the eyes and drop. The game plays it over every pose, every 4 to 10 s.',
        'walk': 'The heavy crawl, one leg at a time; the game slides it forward so planted feet stay put.',
        'stalk': 'The creep toward prey seen just out of reach: body pressed low, slow short steps, throat still.',
        'hop': 'A short hop: crouch, kick, fly stretched, land on its hands, fold up. The game throws it on this arc.',
        'hop_dive': 'A hop into the water: the same kick, then nose down, arms forward, legs trailing; the float takes over.',
        'leap': 'The long leap into the water from danger, nose down, arms forward; holds (the swim takes over).',
        'swim': 'The frog kick: both hind legs together, glide, draw up.',
        'climb_out': 'Out of the water onto a bank: arms reach onto it, it tips up and pulls, the hind legs kick it on, it sits.',
        'float': 'Resting at the surface, legs spread, a slow bob.',
        'call': 'The deep whoop: it lifts, the throat swells big, holds with a tremble, sinks.',
        'puff': 'Its threat: blown up and risen on straight front legs, mouth a little open.',
        'tongue': 'The flick for small prey close by: the tongue shoots out from the back of the mouth, slaps its pad down, snaps back.',
        'attack': 'The ambush lunge: huge gape, snapped shut, hands push the food in, eyes pulled down to swallow.',
        'death': 'Rolls onto its back, legs spread.',
        'dig_in': 'Shuffles backward into the mud, hind feet scraping in turn, until only the back and eyes show.',
        'dug': 'Dug in: only the throat and eyes move (the ground hides the rest in the game).',
        'dig_out': 'Pushes up out of the ground and shakes off.',
        'clasp': "The male on the female's back (the game sets him there): arms round her waist, hind legs down her hips, a slow squeeze.",
    }}


def write_game():
    """Writes the bullfrog's model, texture and clips into the savanna mod. The texture is the approved one byte for
    byte; the model's faces go through model_parts.game_faces, so the game draws them as the viewer does (2026-11-20:
    without it the eyes' art was on the faces inside the head, the outer sides plain green, the front turned over)."""
    bones, rows, w, h = paint_faces(model(), 1, LOOKS[GAME_LOOK])
    write_assets({'textures/entity/bullfrog.png': png(rows),
                  'geo/entity/bullfrog.geo.json': geo('bullfrog', game_faces(bones), w, h, (3, 2, [0, 0.6, 0])),
                  'animations/entity/bullfrog.animation.json': animations(clips())})


if __name__ == '__main__':
    if sys.argv[1:] == ['game']:
        write_game()
        sys.exit()
    bones = model()
    print(sum(len(b['cubes']) for b in bones), 'boxes,', len(bones), 'bones')
