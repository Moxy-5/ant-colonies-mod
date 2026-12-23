"""Black Rhinoceros (Diceros bicornis): the model, from the user's sheet (references/inspiration/black_rhino_sheet.png).

STAGE: the 3D shape with its details in clay colours; only the top of the head is painted in detail (head_top).
No clips, not in the game. Next: the rest of the paint, then clips.

    python tools/black_rhino_models.py                     sizes, box count, face clashes
    python tools/workshop.py angles black_rhino --now      the model beside the picture from the picture's own angles
    python tools/workshop.py versions black_rhino          the 3D page

16 model px = 1 block. x: the animal's left is +, y up, z: the nose points to -z. Numbers below are read off the
sheet's side view (1 px = 2.25 px of the sheet) with the widths from its front and top views.

Every box is made as a centre, three axes and half sizes (Box), so a part can be tilted, mirrored or scaled whole;
`section` builds a body slice whose sides follow a slanted outline exactly, from plain boxes.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_parts import cross, euler, face_clashes, from_axes, mat_vec, paint_faces, png, rot, rot_cube, cube, unit  # noqa: E402

TEXELS = 1.0
HEAD_SIZE = 1.0
HORN_LEN = 1.0
EAR_SIZE = 1.0
HUMP = 1.0            # how far the hump stands over the back

WORKSHOP_SHAPE = [
    ("HEAD_SIZE", "Head size", 0.85, 1.2, 0.02),
    ("HORN_LEN", "Horn length", 0.7, 1.4, 0.05),
    ("EAR_SIZE", "Ear size", 0.7, 1.3, 0.05),
    ("HUMP", "Hump height", 0.0, 2.0, 0.1),
]
WORKSHOP_PARTS = {
    "head": ["head", "eye_left", "eye_right", "ear_left", "ear_right"],
    "horns": ["horn_front", "horn_rear"],
    "jaw": ["jaw"],
    "neck": ["neck"],
    "body": ["chest", "hips"],
    "tail": ["tail_1", "tail_2", "tail_3"],
    "front legs": ["leg_fl_1", "leg_fl_2", "leg_fl_foot", "leg_fr_1", "leg_fr_2", "leg_fr_foot"],
    "hind legs": ["leg_bl_1", "leg_bl_2", "leg_bl_foot", "leg_br_1", "leg_br_2", "leg_br_foot"],
}

CLAY = {
    "hide": (150, 134, 125), "plate": (156, 140, 130), "fold": (138, 122, 114),
    "belly": (132, 117, 109), "horn": (205, 189, 160), "nail": (178, 158, 138), "ear_in": (66, 54, 52),
    "dark": (30, 25, 25), "glint": (236, 236, 236), "tuft": (62, 52, 50),
}
CLAY.update(crown=CLAY["hide"], skull=CLAY["hide"], brow=CLAY["hide"])     # the top of the head: painted in detail
HEAD_TEXELS = 2.0     # texture pixels a model pixel there; everywhere else TEXELS
UPRIGHT = ((1.0, 0.0, 0.0), (0.0, 1.0, 0.0), (0.0, 0.0, 1.0))


class Box:
    """A box: its centre, its three axes (unit vectors) and half its size along each."""

    def __init__(self, centre, half, part, axes=UPRIGHT):
        self.c, self.h, self.part, self.axes = tuple(centre), tuple(half), part, axes

    def mirrored(self):
        flip = lambda v: (-v[0], v[1], v[2])
        x, y, z = (flip(a) for a in self.axes)
        return Box(flip(self.c), self.h, self.part, (tuple(-v for v in x), y, z))

    def turned(self, m, about):
        c = mat_vec(m, [a - b for a, b in zip(self.c, about)])
        return Box([a + b for a, b in zip(c, about)], self.h, self.part, tuple(tuple(mat_vec(m, a)) for a in self.axes))

    def scaled(self, k, about):
        return Box([b + (a - b) * k for a, b in zip(self.c, about)], [v * k for v in self.h], self.part, self.axes)

    def cube(self):
        lo, hi = [a - b for a, b in zip(self.c, self.h)], [a + b for a, b in zip(self.c, self.h)]
        if self.axes == UPRIGHT:
            made = cube(lo, hi, self.part)
        else:
            made = rot_cube(lo, hi, self.part, rotation=rot(from_axes(*self.axes)), pivot=self.c)
        if self.part in ("crown", "skull", "brow"):
            made["_texels"] = HEAD_TEXELS
        return made


def box(x0, x1, y0, y1, z0, z1, part):
    return Box([(x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2], [(x1 - x0) / 2, (y1 - y0) / 2, (z1 - z0) / 2], part)


def tilt(deg):
    """The turn that points the nose down by deg."""
    s, c = math.sin(math.radians(deg)), math.cos(math.radians(deg))
    return from_axes((1, 0, 0), (0, c, -s), (0, s, c))


def yaw(deg):
    """The turn that swings the nose toward the animal's right (-x) by deg."""
    s, c = math.sin(math.radians(deg)), math.cos(math.radians(deg))
    return from_axes((c, 0, -s), (0, 1, 0), (s, 0, c))


def both(boxes):
    return list(boxes) + [b.mirrored() for b in boxes]


def side_slab(p0, p1, z0, z1, thick, part):
    """A slab on the +x side whose outer face runs from p0 (lower) to p1 (upper), both (x, y)."""
    up = unit((p1[0] - p0[0], p1[1] - p0[1], 0.0))
    out = tuple(cross(up, (0.0, 0.0, 1.0)))
    mid = [(p0[0] + p1[0]) / 2 - out[0] * thick / 2, (p0[1] + p1[1]) / 2 - out[1] * thick / 2, (z0 + z1) / 2]
    return Box(mid, [thick / 2, math.dist(p0, p1) / 2, (z1 - z0) / 2], part, (out, tuple(up), (0.0, 0.0, 1.0)))


def section(outline, z0, z1, part, thick=5.0):
    """A slice of the body from z0 to z1 whose half outline is outline: (x, y) points from the bottom's edge up to the
    top's edge. The ends of its boxes are set a hair apart so no two faces share a plane."""
    (xb, yb), (xt, yt) = outline[0], outline[-1]
    core = min(xb, xt) - 0.6
    out = [box(-core, core, yb + 0.4, yt - 0.4, z0 + 0.3, z1 - 0.3, part),
           box(-xb, xb, yb, yb + 4, z0 + 0.2, z1 - 0.2, part), box(-xt, xt, yt - 4, yt, z0, z1, part)]
    for i, (p0, p1) in enumerate(zip(outline, outline[1:])):
        e = 0.05 + 0.05 * i
        out += both([side_slab(p0, p1, z0 + e, z1 - e, thick, part)])
    return out


def taper(c0, h0, c1, h1, part, across=(1.0, 0.0, 0.0), deep=(0.0, 0.0, 1.0)):
    """A smooth tapering block from the end centred on c0 (half width across, half depth) to the end centred on c1:
    four boxes, each with its outer edge along one of the block's four slanted corners."""
    dot = lambda a, b: sum(p * q for p, q in zip(a, b))
    w, d = 2 * min(h0[0], h1[0]), 2 * min(h0[1], h1[1])
    assert w >= max(h0[0], h1[0]) and d >= max(h0[1], h1[1]), "tapers to under half: use two pieces"
    out = []
    for sx in (1, -1):
        for sd in (1, -1):
            if sd < 0 and h0[1] == h1[1] and c0[2] == c1[2]:
                continue                                    # no taper that way: one box is the whole depth
            p, q = ([c[k] + sx * h[0] * across[k] + sd * h[1] * deep[k] for k in range(3)] for c, h in ((c0, h0), (c1, h1)))
            up = unit([b - a for a, b in zip(p, q)])
            x = unit([a - dot(across, up) * u for a, u in zip(across, up)])
            z = tuple(cross(x, up))
            inward = -sd if dot(z, deep) > 0 else sd
            mid = [(p[k] + q[k]) / 2 - sx * x[k] * w / 2 + inward * z[k] * d / 2 for k in range(3)]
            out.append(Box(mid, [w / 2, math.dist(p, q) / 2, d / 2], part, (tuple(x), tuple(up), z)))
    return out


def mean(*points):
    return [sum(v) / len(points) for v in zip(*points)]


def dot(a, b):
    return sum(p * q for p, q in zip(a, b))


def facet(a, b, c, d, middle, part, thick=None, point=False, near=0.0):
    """One flat side of a shape: the four-cornered face a, b (its near edge), c, d (its far edge, c beyond a), made of
    boxes going inward toward middle (thick deep, or all the way). Two boxes, each with one side exactly along an
    edge; one box down its middle when the face is too fine to see its edges, or its two ends differ less than near, or (with near)
    its edges run too far aslant to follow."""
    middle_up = unit([q - p for p, q in zip(mean(a, b), mean(c, d))])
    at = mean(a, b, c, d)
    ab, cd = math.dist(a, b), math.dist(c, d)
    straight = all(dot(unit([q - p for p, q in zip(*edge)]), middle_up) > 0.985 for edge in ((a, c), (b, d)))
    if cd < 0.24 or abs(ab - cd) < near or (near and not straight):
        strips = [(mean(a, b), mean(c, d), 0.0, ab * (0.3 if point else 0.5) + cd * (0.7 if point else 0.5))]
    else:
        w = min(ab, cd)
        strips = [(a, c, 1.0, w), (b, d, -1.0, w - 0.02)]
    out = []
    for n, (foot_at, top_at, way, width) in enumerate(strips):
        up = unit([q - p for p, q in zip(foot_at, top_at)]) if way else middle_up
        side = [q - p for p, q in zip(mean(a, c), mean(b, d))]
        side = unit([v - dot(side, up) * u for v, u in zip(side, up)])
        face = tuple(cross(side, up))
        if dot(face, [p - q for p, q in zip(at, middle)]) < 0:
            face = tuple(-v for v in face)
        sunk = 0.012 * n                                        # the second a hair under the first: no flicker
        deep = max(0.04, dot(face, [p - q for p, q in zip(at, middle)]) - sunk)
        deep = min(deep, thick) if thick else deep
        tall = math.dist(foot_at, top_at) + 0.12                # a hair of overlap, so no light shows at the joints
        centre = mean(foot_at, top_at)
        mid = [p + way * s * width / 2 - f * (deep / 2 + sunk) - u * 0.06
               for p, s, f, u in zip(centre, side, face, up)]
        out.append(Box(mid, [width / 2, tall / 2, deep / 2], part, (tuple(side), tuple(up), tuple(cross(side, up)))))
    return out


def skin(ring0, ring1, part, thick=1.6, sides=None, cap=None, near=None):
    """Skin stretched between two rings, each a half outline of (x, y, z) points from the throat up to the crest and
    mirrored to the other side. sides: which faces to make (0 the lowest); cap: "low", "high" or "both", the faces
    across the middle under the throat and along the crest. near: see facet."""
    middle = (0.0, *mean(*ring0, *ring1)[1:])
    out = []
    for i in sides if sides is not None else range(len(ring0) - 1):
        out += both(facet(ring0[i], ring0[i + 1], ring1[i], ring1[i + 1], middle, part, thick, near=0.3 if near is None else near))
    flip = lambda p: (-p[0], p[1], p[2])
    for end, name in ((0, "low"), (-1, "high")):
        if cap in (name, "both"):
            out += facet(flip(ring0[end]), ring0[end], flip(ring1[end]), ring1[end], middle, part, thick, near=0.6 if near is None else near)
    return out


def spike(foot, length, lean, wide, deep, part, pieces=9, start=0.0, end=1.0, flat=0.5):
    """A curved horn closing to a point, eight-sided. foot: where its middle line starts (y, z); lean: how far it leans
    forward (toward -z) at the foot and at the tip, in degrees, turning smoothly between; wide, deep: its half width and
    half depth at a share t of its length (functions). start, end: only that stretch of it (a collar round its foot).
    Each side of each piece is one or two boxes whose outer face lies along the horn's skin; flat: how much of each broad side
    stays flat (0.41 is an even eight sides, more is blockier)."""
    steps, y, z, line = 240, foot[0], foot[1], []
    for i in range(steps + 1):
        t = i / steps
        a = math.radians(lean[0] + (lean[1] - lean[0]) * t)
        line.append((y, z, a))
        y, z = y + math.cos(a) * length / steps, z - math.sin(a) * length / steps

    def ring(t):
        y, z, a = line[round(t * steps)]
        w, d = wide(t), deep(t)
        ahead = (0.0, -math.sin(a), -math.cos(a))               # across the horn, toward the nose
        shape = [(1, -flat), (1, flat), (flat, 1), (-flat, 1), (-1, flat), (-1, -flat), (-flat, -1), (flat, -1)]
        return [(u * w, y + v * d * ahead[1], z + v * d * ahead[2]) for u, v in shape], (0.0, y, z)

    out = []
    marks = [start + (end - start) * i / pieces for i in range(pieces + 1)]
    if end == 1.0:                                              # the last piece split finer and finer, to a true point
        last = marks[-1] - marks[-2]
        marks[-1:] = [1.0 - last * 0.5, 1.0 - last * 0.18, 1.0]
    for t0, t1 in zip(marks, marks[1:]):
        (low, c0), (high, c1) = ring(t0), ring(t1)
        middle = mean(c0, c1)
        for k in range(8):
            a, b, c, d = low[k], low[(k + 1) % 8], high[k], high[(k + 1) % 8]
            out += facet(a, b, c, d, middle, part, point=t1 >= 0.999)     # the last piece is a needle, slim as its end
    return out


def ring(outline, z, back, belly, drawn):
    """The half outline at z with each of its edges moved straight inward by its own amount (drawn), and cut off level at
    the belly's and the back's height. Every edge keeps its direction, so two such rings are joined by truly flat panels."""
    lines = []
    for (p, q), by in zip(zip(outline, outline[1:]), drawn):
        n = math.dist(p, q)
        way = ((q[0] - p[0]) / n, (q[1] - p[1]) / n)
        lines.append(((p[0] - way[1] * by, p[1] + way[0] * by), way))

    def level(line, y):
        (px, py), (wx, wy) = line
        return (px + wx * (y - py) / wy, y, z)

    out = [level(lines[0], belly)]
    for ((px, py), (wx, wy)), ((qx, qy), (vx, vy)) in zip(lines, lines[1:]):
        k = ((qx - px) * vy - (qy - py) * vx) / (wx * vy - wy * vx)
        out.append((px + wx * k, py + wy * k, z))
    out.append(level(lines[-1], back))
    assert all(p[1] < q[1] for p, q in zip(out, out[1:])), f"the ring at z {z} crosses itself: {out}"
    return out


def panel(a, b, c, d, part, thick, inside):
    """A flat panel filling the four corners a, b (one ring) and c, d (the next ring, c beyond a): one big box as wide as
    the narrower end, and along an edge that slants a strip that follows it, so it meets the next panel exactly."""
    sub = lambda p, q: [v - w for v, w in zip(p, q)]
    up = unit([v + w for v, w in zip(unit(sub(b, a)), unit(sub(d, c)))])
    line = sub(mean(c, d), mean(a, b))
    along = unit([v - dot(line, up) * w for v, w in zip(line, up)])
    face = tuple(cross(up, along))
    if dot(face, sub(mean(a, b, c, d), inside)) < 0:
        face = tuple(-v for v in face)
    at = mean(a, b, c, d)
    u = [dot(sub(p, at), up) for p in (a, b, c, d)]
    v = [dot(sub(p, at), along) for p in (a, b, c, d)]

    def lay(low, high, start, end, lean, sunk):
        """A box over low..high up the panel and start..end along it, turned by lean about (low or high, middle)."""
        long = unit([p + lean * q for p, q in zip(along, up)])
        wide = unit([q - lean * p for p, q in zip(along, up)])
        mid = [m + (low + high) / 2 * w + (start + end) / 2 * l - f * (thick / 2 + sunk) for m, w, l, f in zip(at, wide, long, face)]
        return Box(mid, [thick / 2, (high - low) / 2, (end - start) / 2], part, (face, tuple(wide), tuple(cross(face, wide))))

    start, end = (v[0] + v[1]) / 2, (v[2] + v[3]) / 2
    out = [lay(max(u[0], u[2]), min(u[1], u[3]), start - 0.06, end + 0.06, 0.0, 0.0)]
    for near, far, way in ((u[0], u[2], 1), (u[1], u[3], -1)):
        if abs(near - far) < 0.06:
            continue
        # the three-cornered rest beside the big box: boxes in stairs, and one narrow strip over them along the slant
        lean = (far - near) / (end - start)
        k = math.hypot(1.0, lean)
        steps = min(8, max(1, math.ceil(abs(near - far) * abs(lean) / 0.1)))
        wide_first = (far - near) * way > 0                                 # the panel is wide at its start, not its end
        wide, narrow = (near, far) if wide_first else (far, near)
        for i in range(1, steps):
            y0, y1 = (wide + (narrow - wide) * t / steps for t in (i, i + 1))
            meet = start + (y0 - near) / lean                               # where the slant crosses this stair
            lo, hi = (start - 0.06, meet) if wide_first else (meet, end + 0.06)
            out.append(lay(min(y0, y1), max(y0, y1), lo, hi, 0.0, 0.0))
        edge = (near - lean * start) / k                                    # how far the slant passes from the middle
        s0, s1 = (start + lean * near) / k, (end + lean * far) / k          # where along it the panel starts and ends
        w = abs(near - far) / steps + (0.4 if steps == 1 else 0.12)
        low, high = sorted((edge, edge + way * w))
        out.append(lay(low, high, s0, s1, lean, 0.03 if way > 0 else 0.045))
    return out


def flow(ring0, ring1, part, thick=4.5):
    """One stretch of a smooth body between two rings (half outlines of (x, y, z) points, belly to back)."""
    inside = (0.0, *mean(*ring0, *ring1)[1:])
    flip = lambda p: (-p[0], p[1], p[2])
    out = []
    for a, b, c, d in zip(ring0, ring0[1:], ring1, ring1[1:]):
        out += both(panel(a, b, c, d, part, thick, inside))
    for k in (0, -1):
        out += panel(flip(ring0[k]), ring0[k], flip(ring1[k]), ring1[k], part, thick, inside)
    return out


def bone(name, parent, pivot, boxes=()):
    b = {"name": name, "pivot": [round(v, 3) for v in pivot], "cubes": [x.cube() for x in boxes]}
    if parent:
        b["parent"] = parent
    return b


# --- the head: made level, nose at -z, then tipped down -----------------------------------------------------------
HEAD = (0.0, 25.0, -31.0)       # the joint at the back of the skull
NOD = 14.0                      # how far the head hangs nose down in the picture


def hbox(x0, x1, up0, up1, fwd0, fwd1, part):
    """A box in the level head: up and forward from the joint."""
    return box(x0, x1, HEAD[1] + up0, HEAD[1] + up1, HEAD[2] - fwd1, HEAD[2] - fwd0, part)


def head_parts():
    m = tilt(NOD)
    place = lambda boxes: [b.turned(m, HEAD).scaled(HEAD_SIZE, HEAD) for b in boxes]
    swing = math.degrees(math.atan2(2.2, 16.0))             # the face narrows from 7 to 4.8 half wide
    side = lambda fwd: 7.0 - (fwd - 5.0) * 2.2 / 16.0       # the face's half width that far forward
    cheek = yaw(swing)
    face = taper((0, HEAD[1] - 1.05, HEAD[2] - 5.0), (7.0, 5.75), (0, HEAD[1] - 3.05, HEAD[2] - 21.0), (4.8, 3.5),
                 "brow", deep=(0.0, 1.0, 0.0))

    def on_face(up0, up1, fwd0, fwd1, sunk, proud, part, dip=0):
        """A flat piece lying on the side of the face, its front end dipping by dip degrees."""
        mid = (fwd0 + fwd1) / 2
        b = hbox(side(mid) - sunk, side(mid) + proud, up0, up1, fwd0, fwd1, part)
        b = b.turned(tilt(dip), b.c) if dip else b
        return b.turned(cheek, (side(mid), HEAD[1], HEAD[2] - mid))

    skull = face + [
        hbox(-7.0, 7.0, -8.6, 4.9, -1.5, 6.4, "skull"),                    # back of the head and the jaw's root
        hbox(-6.3, 6.3, 3.5, 9.4, -2.2, 4.7, "crown"),                     # the crown, a step above the face
        hbox(-4.9, 4.9, -6.4, 1.0, 13.5, 21.4, "plate"),                  # the blunt nose under the front horn
        hbox(-1.5, 1.5, -8.5, -5.0, 18.9, 21.2, "plate"),                 # the upper lip: under the nose it narrows to
        hbox(-4.0, 4.0, -7.0, -6.0, 6.0, 18.4, "dark"),                   # the mouth's roof
    ]
    lip = side_slab((1.5, HEAD[1] - 8.5), (4.6, HEAD[1] - 6.0), HEAD[2] - 21.15, HEAD[2] - 18.95, 1.8, "plate")
    skull += both([lip])                                                    # a hanging, grasping point
    skull += both([
        on_face(1.2, 2.1, 8.7, 12.9, 1.5, 0.62, "hide", 7),                 # the brow, low toward the nose
        on_face(-1.85, -1.2, 9.2, 12.3, 1.0, 0.4, "hide", -4),              # the lower lid
        on_face(-5.0, -2.3, 17.5, 19.7, 1.0, 0.15, "dark"),                 # the nostril, sunk in a thick rim
        on_face(-2.45, -1.6, 16.8, 20.2, 1.2, 0.8, "plate", 5),
        on_face(-5.6, -4.8, 17.0, 20.1, 1.2, 0.5, "plate"),
        on_face(-5.2, -2.0, 16.9, 17.65, 1.2, 0.55, "plate"),
        on_face(-5.2, -2.0, 19.5, 20.2, 1.2, 0.6, "plate")])
    jaw = [hbox(-6.0, 6.0, -9.3, -5.8, 0.5, 9.5, "fold"),
           hbox(-4.6, 4.6, -9.0, -6.9, 9.0, 16.8, "fold"),
           hbox(-3.5, 3.5, -8.75, -7.0, 16.0, 18.6, "fold")]                # the lower lip, tucked behind the upper
    eye = [on_face(-1.3, 1.1, 9.5, 12.1, 1.0, 0.18, "dark"), on_face(0.0, 0.8, 10.6, 11.4, 0.5, 0.3, "glint")]

    # The horns, from real black rhinos: the front one swells from a broad foot, pushes forward, then sweeps up to a
    # needle point; the rear one is a slimmer spike on a long, blade-like foot. Each stands in a low collar of skin.
    flare = lambda t, at: max(0.0, 1.0 - t / at) ** 2
    front_at, front_long, front_lean = (HEAD[1] - 0.4, HEAD[2] - 16.7), 17.4 * HORN_LEN, (31.0, -9.0)
    front_w = lambda t: 2.35 * (1.0 - t) ** 0.88 + 0.60 * flare(t, 0.24) + 0.012
    front_d = lambda t: 2.80 * (1.0 - t) ** 0.94 + 0.85 * flare(t, 0.24) + 0.012
    front = spike(front_at, front_long, front_lean, front_w, front_d, "horn", 9)
    front += spike(front_at, front_long, front_lean, lambda t: front_w(0.07) + 0.45 - 1.6 * t, lambda t: front_d(0.07) + 0.45 - 1.6 * t,
                   "hide", 1, 0.0, 0.13)
    rear_at, rear_long, rear_lean = (HEAD[1] + 2.3, HEAD[2] - 10.4), 9.6 * HORN_LEN, (20.0, -6.0)
    rear_w = lambda t: 1.75 * (1.0 - t) ** 0.92 + 0.45 * flare(t, 0.35) + 0.012
    rear_d = lambda t: 2.40 * (1.0 - t) ** 1.05 + 1.05 * flare(t, 0.4) + 0.012
    rear = spike(rear_at, rear_long, rear_lean, rear_w, rear_d, "horn", 5)
    rear += spike(rear_at, rear_long, rear_lean, lambda t: rear_w(0.12) + 0.45 - 1.0 * t, lambda t: rear_d(0.12) + 0.5 - 1.0 * t,
                  "hide", 1, 0.0, 0.2)
    joint = lambda fwd, up: Box((0, HEAD[1] + up, HEAD[2] - fwd), (1, 1, 1), "").turned(m, HEAD).scaled(HEAD_SIZE, HEAD).c
    return {"skull": place(skull), "jaw": place(jaw), "eye": place(eye), "front": place(front), "rear": place(rear),
            "jaw_at": joint(1.5, -6.4), "eye_at": tuple(place(eye)[0].c), "front_at": joint(17.1, 0.3),
            "rear_at": joint(11.1, 2.0)}


def ear():
    """The left ear: a cup, narrow at its root and wide above, open to the front and outward, its outer tip highest."""
    root = (6.9, 32.6, -32.4)
    lean, turn = math.radians(20), math.radians(36)
    up = unit((math.sin(lean), math.cos(lean), -0.14))
    ahead = (math.sin(turn), 0.0, -math.cos(turn))
    wide = unit(cross(up, tuple(-v for v in ahead)))        # toward the animal's left
    back = tuple(cross(wide, up))                           # away from the opening
    # made upright at the origin (x across, y up the ear, z to its back), then set on the head
    cup = taper((0.0, -1.6, 0.4), (1.5, 1.1), (0.1, 4.2, 1.2), (2.9, 0.6), "hide")
    cup += taper((0.1, 4.0, 1.2), (2.9, 0.6), (0.2, 8.2, 1.2), (2.7, 0.5), "hide")
    cup += taper((0.0, 0.6, 0.4), (1.3, 0.3), (0.1, 4.3, 0.55), (2.4, 0.3), "ear_in")
    cup += taper((0.1, 4.1, 0.55), (2.4, 0.3), (0.2, 7.95, 0.55), (2.3, 0.3), "ear_in")
    for low, high in (((1.5, 0.2), (3.15, 4.4)), ((3.15, 4.2), (3.0, 8.7))):
        cup.append(side_slab(low, high, -1.5, 1.6, 0.95, "fold"))
    for low, high in (((1.5, 0.2), (3.0, 4.2)), ((3.0, 4.0), (2.6, 7.6))):
        cup.append(side_slab(low, high, -1.4, 1.5, 0.95, "fold").mirrored())
    cup += [Box((0.0, 0.3, 0.0), (1.4, 0.7, 1.3), "fold"),
            Box((0.2, 8.2, 0.09), (2.78, 0.5, 1.62), "fold").turned(from_axes((0.985, 0.174, 0), (-0.174, 0.985, 0), (0, 0, 1)), (0.2, 8.2, 0.09))]
    m = from_axes(wide, up, back)
    at = tuple(b + (a - b) * HEAD_SIZE for a, b in zip(root, HEAD))
    out = []
    for b in cup:
        b = b.turned(m, (0.0, 0.0, 0.0)).scaled(HEAD_SIZE * EAR_SIZE, (0.0, 0.0, 0.0))
        b.c = tuple(a + q for a, q in zip(b.c, at))
        out.append(b)
    return out, at


def foot(x0, x1, z0, z1, leg_z0):
    """A round pad flaring out from the leg, with three broad nails: one in front, one on each front corner, set back so
    the toes stand in a curve."""
    mid = (x0 + x1) / 2
    third = (x1 - x0) * 0.2
    low, high = (3.35, z0 + 0.7), (6.6, leg_z0 - 0.05)      # the slope from the leg down to the nails, (up, z)
    up = unit((0.0, high[0] - low[0], high[1] - low[1]))
    slope_at = (mid, (low[0] + high[0]) / 2 - up[2] * 1.5, (low[1] + high[1]) / 2 + up[1] * 1.5)

    return [box(x0, x1, 0.0, 3.5, z0 + 1.5, z1 - 1.0, "hide"),
            box(x0 + 1.1, x1 - 1.1, 0.01, 3.45, z0 + 0.7, z1, "hide"),      # the heel's corners taken off
            box(mid - third, mid + third, 0.02, 3.1, z0, z0 + 2.4, "nail"),
            box(x0 - 0.3, mid - third - 0.55, 0.02, 2.75, z0 + 0.8, z0 + 4.8, "nail"),
            box(mid + third + 0.55, x1 + 0.3, 0.02, 2.75, z0 + 0.8, z0 + 4.8, "nail"),
            Box(slope_at, [mid - x0 - 0.35, math.dist(low, high) / 2, 1.5], "hide",
                ((1.0, 0.0, 0.0), tuple(up), tuple(cross((1.0, 0.0, 0.0), up)))),
            box(x0 + 0.3, x1 - 0.3, 3.0, 4.6, leg_z0 + 0.1, z1 - 0.25, "hide")]


def build():
    # The body is one flowing surface, stretched between these rings from the neck to the tail: each stretch starts at
    # exactly the height and width where the one before it ended, so there is no wall, peak or cut anywhere (the user).
    # Every ring is the one outline drawn in or let out all round, so each panel between two rings is truly flat.
    outline = [(9.2, 12.6), (14.4, 17.0), (14.7, 26.5), (11.2, 35.0), (5.9, 39.8)]
    hump = 1.6 * (HUMP - 1.0)                                               # the hump's own height
    rings = [ring(outline, *r) for r in (
        # z, the back's height, the belly's, and how far the belly's edge, the lower side, the upper side and the back's
        # edge are drawn in: small where a muscle swells, larger between them
        (-22.8, 37.6, 14.8, (2.7, 2.7, 2.1, 0.9)),                          # over the neck's end, one soft fold
        (-18.4, 39.7 + hump, 12.9, (0.3, 0.0, 0.1, 0.1)),                   # the shoulder and the hump
        (-12.5, 39.8 + hump, 12.6, (0.0, -0.4, -0.2, 0.0)),
        (-6.5, 38.4, 12.5, (0.4, 2.2, 2.1, 1.0)),                           # the ribs, and the dip of the back
        (4.0, 37.3, 12.4, (0.4, 1.9, 2.1, 1.3)),
        (12.0, 37.4, 12.9, (0.3, -0.3, 0.0, 0.8)),                           # the haunch and the hips
        (17.5, 36.7, 13.6, (0.6, 0.0, 0.3, 1.0)),
        (21.8, 34.9, 15.0, (2.6, 2.4, 2.7, 2.6)),                           # the rump, rounding in to the tail
        (24.4, 32.8, 17.0, (5.4, 5.2, 5.4, 5.4)),
        (25.4, 31.0, 18.8, (8.0, 8.0, 8.0, 8.0)))]
    body = [flow(a, b, "hide") for a, b in zip(rings, rings[1:])]
    end = [((-x, y, z), (x, y, z)) for x, y, z in rings[-1]]                # the rump's flat end, behind the tail
    body += [panel(*a, *b, "hide", 4.5, (0.0, 25.0, 0.0)) for a, b in zip(end, end[1:])]
    chest, hips = sum(body[:3], []), sum(body[3:], [])
    # When the back bends, the seam behind the shoulders must not open into a cut: each half goes on a little way under
    # the other's skin, just inside it.
    under = lambda z, back, belly, *drawn: ring(outline, z, back - 0.3, belly + 0.3, [d + 0.3 for d in drawn])
    seam = under(-6.5, 38.4, 12.5, 0.4, 2.2, 2.1, 1.0)
    chest += flow(seam, under(-2.0, 37.9, 12.5, 0.4, 2.1, 2.1, 1.2), "hide", 3.0)
    hips += flow(under(-10.5, 39.1, 12.6, 0.3, 1.1, 1.1, 0.7), seam, "hide", 3.0)
    chest += [box(-8.4, 8.4, 15.5, 35.0, -21.0, -2.5, "hide")]
    hips += [box(-8.8, 8.8, 15.3, 33.0, -9.0, 19.0, "hide")]

    # the neck: one solid block widening from the head into the shoulders, with no slits in it (strips with dark gaps
    # between looked like gills to the user). Its half outline inside the head and inside the shoulders; each edge of the
    # one runs the same way as the other's, so every side of the neck is truly flat and the corners meet cleanly.
    by_head = [(4.2, 16.2, -32.0), (6.8, 18.6, -32.0), (6.8, 28.6, -32.0), (4.6, 34.0, -32.0)]
    by_chest = [(6.6, 14.1, -21.0), (11.0, 18.2, -21.0), (11.0, 28.6, -21.0), (7.2, 37.9, -21.0)]
    neck = skin(by_head, by_chest, "hide", 4.0, cap="both", near=0.0)
    neck += [box(-4.0, 4.0, 18.0, 32.5, -31.0, -21.4, "hide")]
    # and on under the hump, so that no gap opens over the shoulders when it goes down
    neck += flow([(11.0, 22.0, -21.0), *by_chest[2:]], [(9.2, 22.0, -15.0), (9.2, 28.0, -15.0), (6.3, 35.1, -15.0)], "hide", 3.0)
    # the nape, hidden in the head and the hump at rest: it fills the gap that opens when the head goes down to graze
    neck += [box(-4.6, 4.6, 21.0, 31.8, -34.2, -27.0, "hide"), box(-3.7, 3.7, 24.0, 33.5, -33.4, -25.8, "hide")]
    chest += [box(-5.0, 5.0, 24.0, 36.0, -24.6, -19.8, "hide")]
    # The one fold is the shoulders themselves lying over the end of the neck in a single thick step, like a sleeve: no
    # collar between the two, a second line beside the first starts to look like gills again.
    # loose skin sagging under the throat
    sag = section([(2.8, 12.7), (5.0, 14.7), (5.6, 19.0)], -30.0, -21.6, "hide", thick=3.0)
    neck += [b.turned(tilt(-13), (0.0, 13.0, -21.6)) for b in sag]

    h = head_parts()
    ear_boxes, ear_at = ear()
    mir = lambda p: (-p[0], p[1], p[2])
    bones = [
        bone("root", None, (0, 0, 0)),
        bone("hips", "root", (0, 24.0, 14.0), hips),
        bone("chest", "hips", (0, 25.0, -7.0), chest),
        bone("neck", "chest", (0, 25.0, -23.5), neck),
        bone("head", "neck", HEAD, h["skull"]),
        bone("jaw", "head", h["jaw_at"], h["jaw"]),
        bone("horn_front", "head", h["front_at"], h["front"]),
        bone("horn_rear", "head", h["rear_at"], h["rear"]),
        bone("eye_left", "head", h["eye_at"], h["eye"]),
        bone("eye_right", "head", mir(h["eye_at"]), [b.mirrored() for b in h["eye"]]),
        bone("ear_left", "head", ear_at, ear_boxes),
        bone("ear_right", "head", mir(ear_at), [b.mirrored() for b in ear_boxes]),
    ]
    # the tail: out from the rump, then hanging, slimmer piece by piece to a flat brush of dark bristles
    def tail_piece(p, q, w, part, x=0.0, deep=None):
        up = unit((0.0, p[0] - q[0], p[1] - q[1]))
        return Box((x, (p[0] + q[0]) / 2, (p[1] + q[1]) / 2), (w, math.dist(p, q) / 2, deep or w), part,
                   ((1.0, 0.0, 0.0), tuple(up), tuple(cross((1.0, 0.0, 0.0), up))))
    brush = [tail_piece((17.9, 28.2), (13.0, 28.35), 0.75, "tuft", 0.0, 0.8)]
    brush += both([tail_piece((17.0, 28.2), (13.9, 28.3), 0.42, "tuft", 1.1, 0.62)])
    brush += both([tail_piece((16.0, 28.2), (12.3, 28.3), 0.3, "tuft", 0.45, 0.5)])
    bones += [bone("tail_1", "hips", (0, 33.6, 23.6), [tail_piece((34.6, 23.1), (30.2, 25.1), 1.85, "hide", 0.0, 1.6),
                                                       tail_piece((31.2, 24.7), (24.4, 27.8), 1.45, "hide")]),
              bone("tail_2", "tail_1", (0, 24.8, 27.6), [tail_piece((25.2, 27.55), (17.2, 28.2), 1.05, "hide")]),
              bone("tail_3", "tail_2", (0, 17.4, 28.2), brush)]

    # the legs: thick with muscle above, narrowing to the joint, then the flat round foot
    front_leg = {
        1: ((8.0, 21.0, -14.7), taper((8.0, 8.4, -14.75), (4.05, 4.45), (8.0, 20.0, -14.6), (4.9, 5.3), "hide")),
        2: ((8.0, 9.0, -14.7), [box(4.15, 11.85, 3.4, 9.8, -19.05, -10.45, "hide")]),
        "foot": ((8.0, 3.6, -14.7), foot(3.4, 12.6, -21.9, -10.0, -19.4)),
    }
    hind_leg = {
        1: ((8.0, 22.0, 14.5), taper((8.0, 8.6, 15.2), (4.05, 4.5), (8.0, 19.0, 14.4), (4.6, 5.2), "hide")),
        2: ((8.0, 9.4, 15.6), [box(4.15, 11.85, 3.4, 10.0, 10.95, 19.5, "hide")]),
        "foot": ((8.0, 3.6, 15.4), foot(3.5, 12.5, 8.6, 20.2, 10.6)),
    }
    for legs, letter, parent in ((front_leg, "f", "chest"), (hind_leg, "b", "hips")):
        for side in "lr":
            above = parent
            for key, (at, boxes) in legs.items():
                name = f"leg_{letter}{side}_{key}"
                bones.append(bone(name, above, at if side == "l" else mir(at),
                                  boxes if side == "l" else [b.mirrored() for b in boxes]))
                above = name
    return bones


def chance(*cell):
    """A steady random number 0..1 for a cell (whole numbers)."""
    n = 2166136261
    for v in cell:
        n = ((n ^ (int(v) & 0xFFFF)) * 16777619) & 0xFFFFFFFF
    n ^= n >> 15
    n = (n * 2246822519) & 0xFFFFFFFF
    return ((n ^ (n >> 13)) & 0xFFFF) / 65535.0


def patches(size, seed, *at):
    """Soft patches about this many pixels across: 0..1, running smoothly from one to the next."""
    low = [math.floor(v / size) for v in at]
    ease = [t * t * (3.0 - 2.0 * t) for t in (v / size - n for v, n in zip(at, low))]
    total = 0.0
    for i in range(8):
        corner = [i >> k & 1 for k in range(3)]
        total += math.prod(e if c else 1.0 - e for c, e in zip(corner, ease)) * chance(*(n + c for n, c in zip(low, corner)), seed)
    return total


# Skin creases on the top of the head: (from x, to x, where, how much it bows). Few, short, uneven and broken, and never
# side by side: long lines beside each other look like gills (the user, on the neck).
CROWN_FRONT = [(-4.6, 1.2, 7.7, 0.5), (0.4, 5.2, 5.9, -0.4), (-5.4, -2.6, 5.1, 0.3)]     # where = up
CROWN_TOP = [(-1.4, 4.6, 2.6, 0.7), (-4.8, 0.2, 0.4, -0.5)]                              # where = forward
FOREHEAD = [(-5.0, -1.6, 7.4, 0.6), (2.2, 5.4, 8.6, -0.5)]                               # where = forward


def crease(lines, x, at, seed):
    """-1 on a crease, +1 on the lit lip beside it, 0 elsewhere."""
    for k, (x0, x1, where, bow) in enumerate(lines):
        if x0 <= x <= x1:
            t = (x - x0) / (x1 - x0)
            gap = at - (where + bow * 4.0 * t * (1.0 - t))
            if chance(math.floor(x * 2), k, seed) < 0.14:                   # broken here and there
                continue
            if -0.25 <= gap < 0.25:
                return -1
            if 0.25 <= gap < 0.75 and chance(math.floor(x), k, seed + 1) < 0.6:
                return 1
    return 0


def head_top(part, face, x, y, z):
    """The hide on the top of the head, pixel by pixel: patches of a few shades, a worn pale edge, dark skin at the foot
    of the crown and round the rear horn, and a few creases. It fades out toward the nose and down the cheeks."""
    base = CLAY[part]
    p = mat_vec(tilt(-NOD), [(a - b) / HEAD_SIZE for a, b in zip((x, y, z), HEAD)])
    side, up, fwd = p[0], p[1], -p[2]
    if part == "crown":
        much = 1.0
    elif face == "up":
        much = min(1.0, max(0.0, (19.0 - fwd) / 7.0))
    else:
        much = min(1.0, max(0.0, (up - 0.5) / 3.5)) * min(1.0, max(0.0, (13.0 - fwd) / 6.0))
    cell = lambda size, seed: chance(*(math.floor(v / size + 0.37) for v in (side, up, fwd)), seed)
    tone = 0.75 * (patches(3.6, 1, side, up, fwd) - 0.5) + 0.30 * (cell(1.0, 2) - 0.5)
    speck = cell(0.5, 3)
    tone += 0.14 if speck > 0.93 else -0.16 if speck < 0.07 else 0.0        # a few single pixels
    if part == "crown":
        foot, edge = (up - 3.5) / 5.9, min(9.4 - up, 4.7 - fwd) if face in ("up", "north") else 9.4 - up
        if face == "up":
            tone += 0.04
            if abs(side) > 5.2:
                tone -= 0.12                                                # toward the ears
            fold = crease(CROWN_TOP, side, fwd, 11)
            near_edge = 4.7 - fwd
        else:
            tone += 0.12 + 0.36 * (foot - 0.45)                             # dark at its foot, so it grows out of the face
            if abs(side) > 5.4 and face == "north":
                tone -= 0.08
            fold = crease(CROWN_FRONT, side, up, 12) if face == "north" else 0
            near_edge = 9.4 - up
        if near_edge < 0.5 and cell(1.0, 5) < 0.72:
            tone += 0.20                                                    # the worn edge, in broken bits
    else:
        fold = crease(FOREHEAD, side, fwd, 13) if face == "up" else 0
        if face == "up":
            tone -= 0.22 * max(0.0, 1.0 - abs(fwd - 5.2) / 1.6)             # under the crown's step
            ring = math.hypot(side / 0.8, fwd - 10.6)
            if 2.4 < ring < 4.6 and cell(1.0, 6) < 0.6:
                tone -= 0.16                                                # rough skin round the rear horn
    tone += {-1: -0.42, 0: 0.0, 1: 0.16}[fold]
    tone = max(-0.6, min(0.5, tone)) * much
    step = round(tone / 0.12) * 0.12                                        # a few clear shades, not a blur
    warm = 0.03 * step
    return tuple(max(0, min(255, round(v * (1.0 + 0.42 * step + w)))) for v, w in zip(base, (warm, 0.0, -warm)))


def paint(c, face, x, y, z):
    part = c["_part"]
    return head_top(part, face, x, y, z) if part in ("crown", "skull", "brow") else CLAY[part]


def workshop_look():
    bones, rows, w, h = paint_faces(build(), TEXELS, paint, world_coords=True)
    return bones, png(rows), w, h


def bounds(bones):
    pts = []
    for b in bones:
        for c in b["cubes"]:
            m, p = euler(c.get("rotation", (0, 0, 0))), c.get("pivot", (0, 0, 0))
            for i in range(8):
                v = [c["origin"][k] + c["size"][k] * (i >> k & 1) - p[k] for k in range(3)]
                pts.append([a + q for a, q in zip(mat_vec(m, v), p)])
    return [min(p[k] for p in pts) for k in range(3)], [max(p[k] for p in pts) for k in range(3)]


def main():
    bones = build()
    lo, hi = bounds(bones)
    clashes = face_clashes(bones)
    print(f"{sum(len(b['cubes']) for b in bones)} boxes, {len(bones)} bones; blocks: "
          f"{(hi[0] - lo[0]) / 16:.2f} wide, {hi[1] / 16:.2f} tall, {(hi[2] - lo[2]) / 16:.2f} long; lowest {lo[1]:.2f} px; "
          f"{len(clashes)} face clashes")
    for c in clashes:
        print("  ", c)


if __name__ == "__main__":
    main()
