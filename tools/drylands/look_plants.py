"""The drylands' look, part 2: the small plants (looks only, nothing in the game yet).

Every plant is built the way the game's plants are (docs/PLANT-MAKER-ENGINE.md): boxes and flat cutout cards, a pixel
of paint to a pixel of model, each tilted about one axis by 22.5 or 45 degrees, in parts turned about the block's
middle. So what the page shows can be written out as game models later without a remake.

A plant here is {"w", "h", "sheets": {look: picture}, "forms": {form: [elements]}}. An element is
{"f": from, "t": to, "r": [ox, oy, oz, axis, degrees] or None, "p": the part's turn, "q": {face: 8 numbers}}; the 8
numbers are the sheet pixels at the face's top left, top right, bottom right and bottom left corners.

Placing, inside one part (an upright plane through the block's middle, turned by the part's angle): r is how far out
from the middle, y how high, z how far to the side of the plane, all in pixels.
"""
import json
import math
from pathlib import Path

from PIL import Image

from . import look_paint as P

ROOT = Path(__file__).resolve().parent.parent.parent
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
LEGAL = (-45.0, -22.5, 0.0, 22.5, 45.0)


def rect(u, v, w, h):
    return [u, v, u + w, v, u + w, v + h, u, v + h]


class Model:
    def __init__(self):
        self.els = []

    def el(self, f, t, faces, rot=None, part=0.0, shade=True):
        """shade False: drawn at its painted colour on every side (a model element's "shade": false)."""
        if rot:
            assert rot[4] in LEGAL, rot
        self.els.append({"f": [round(v, 3) for v in f], "t": [round(v, 3) for v in t],
                         "r": [round(v, 3) if not isinstance(v, str) else v for v in rot] if rot and rot[4] else None,
                         "p": round(part % 360, 2), "q": {k: [round(n, 3) for n in v] for k, v in faces.items()}})
        if not shade:
            self.els[-1]["s"] = 0

    def stick(self, part, r, y, phi, ln, t, w, skin, edge=None, under=None, z=0.0, cap=None):
        """A straight piece from (r, y) heading phi degrees up from flat-and-outward, ln long, t thick in the part's
        plane, w wide across it. skin: top left of the strip (its tip end up) for the faces w wide; edge: for the
        faces t wide; under: the far broad face's strip; cap: a region for its tip's end face. Returns its end."""
        phi = round(phi % 360, 1)
        edge = edge or skin
        under = under or skin
        x, zc = 8 + r, 8 + z
        if 45 < phi <= 135:
            f, to = (x - t / 2, y, zc - w / 2), (x + t / 2, y + ln, zc + w / 2)
            faces = {"west": rect(skin[0], skin[1], w, ln), "east": rect(under[0], under[1], w, ln),
                     "north": rect(edge[0], edge[1], t, ln), "south": rect(edge[0], edge[1], t, ln),
                     "up": rect(*cap) if cap else rect(skin[0], skin[1], 1, 1)}
            self.el(f, to, faces, (x, y, zc, "z", phi - 90), part)
        else:
            a = phi if phi <= 45 else phi - 360
            assert -45 <= a <= 45, phi
            f, to = (x, y - t / 2, zc - w / 2), (x + ln, y + t / 2, zc + w / 2)
            u, v = skin
            uu, vu = under
            ue, ve = edge
            faces = {"up": [u, v + ln, u, v, u + w, v, u + w, v + ln],
                     "down": [uu + w, vu + ln, uu + w, vu, uu, vu, uu, vu + ln],
                     "south": [ue, ve + ln, ue, ve, ue + t, ve, ue + t, ve + ln],
                     "north": [ue, ve, ue, ve + ln, ue + t, ve + ln, ue + t, ve],
                     "east": rect(*cap) if cap else rect(skin[0], skin[1], 1, 1)}
            self.el(f, to, faces, (x, y, zc, "z", a), part)
        return r + ln * math.cos(math.radians(phi)), y + ln * math.sin(math.radians(phi))

    def card(self, part, r, y, w, h, box, tilt=0.0, across=False, z=0.0, flip=False):
        """An upright cutout card standing on (r, y): in the part's plane, or across it (then tilt leans it along the
        part). box: its picture on the sheet (u, v, w, h)."""
        x, zc = 8 + r, 8 + z
        q = rect(*box)
        if flip:
            q = [q[2], q[3], q[0], q[1], q[6], q[7], q[4], q[5]]
        rot = (x, y, zc, "z", tilt)
        if across:
            self.el((x, y, zc - w / 2), (x, y + h, zc + w / 2), {"east": q}, rot, part)
        else:
            self.el((x - w / 2, y, zc), (x + w / 2, y + h, zc), {"south": q}, rot, part)

    def tuft(self, part, r, y, box, tilt=0.0, z=0.0):
        """Two cards crossed on one spot: a spray seen from every side."""
        self.card(part, r, y, box[2], box[3], box, tilt, False, z)
        self.card(part, r, y, box[2], box[3], box, tilt, True, z, flip=True)

    def flat(self, part, r, y, w, d, box, z=0.0, tilt=0.0, axis="z"):
        """A card lying flat (or tilted) at height y, w along the part and d across it."""
        x, zc = 8 + r, 8 + z
        self.el((x - w / 2, y, zc - d / 2), (x + w / 2, y, zc + d / 2), {"up": rect(*box)}, (x, y, zc, axis, tilt), part)

    def box(self, part, r, y, w, h, d, side, cap=None, z=0.0, tilt=0.0):
        """A plain box standing on (r, y): the same picture on its four sides, cap on top and bottom."""
        x, zc = 8 + r, 8 + z
        cap = cap or (side[0], side[1], min(side[2], w), min(side[3], d))
        faces = {k: rect(*side) for k in ("north", "south", "west", "east")}
        faces["up"] = rect(*cap)
        faces["down"] = rect(*cap)
        self.el((x - w / 2, y, zc - d / 2), (x + w / 2, y + h, zc + d / 2), faces, (x, y, zc, "z", tilt), part)


def sheet(w, h):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def strip(img, u, v, w, h, tones, seed, tip=None):
    r = P.rng(seed)
    for y in range(h):
        for x in range(w):
            img.putpixel((u + x, v + y), r.choice(tones) + (255,))
    if tip:
        for x in range(w):
            img.putpixel((u + x, v), tip + (255,))


def plant(w, h, sheets, forms, about):
    return {"w": w, "h": h, "sheets": {k: P.uri(v) for k, v in sheets.items()},
            "forms": {k: m.els for k, m in forms.items()}, "about": about}


# --- black thorn --------------------------------------------------------------------------------------------------
BT_BARK, BT_DEAD = (0, 0), (4, 0)
BT_A, BT_B, BT_DA, BT_DB = (8, 0, 24, 24), (32, 0, 24, 24), (8, 24, 24, 24), (32, 24, 24, 24)
BT_C, BT_D, BT_DC = (8, 48, 16, 16), (24, 48, 16, 16), (40, 48, 16, 16)


def black_thorn_sheet(look):
    img = sheet(64, 64)
    wood, thin = ((58, 44, 36), (42, 32, 27)), ((72, 56, 44), (50, 38, 32))
    grey, greythin = ((126, 114, 102), (100, 90, 80)), ((140, 128, 114), (112, 102, 92))
    leaf = ((112, 126, 92), (92, 106, 76), (128, 138, 104))
    leafy = {"leafy": 0.32, "bare": 0.08, "flower": 0.26}[look]
    flower = ((246, 238, 204), (228, 216, 164)) if look == "flower" else None
    tips = ((128, 136, 70), (110, 120, 62)) if look != "bare" else None
    strip(img, 0, 0, 3, 32, [(58, 44, 36), (48, 36, 30), (70, 54, 42), (42, 32, 27)], 1)
    strip(img, 4, 0, 3, 32, [(126, 114, 102), (108, 98, 88), (142, 130, 116)], 2)
    for box, seed, lean in ((BT_A, 101, 0), (BT_B, 102, 6), (BT_C, 103, -5), (BT_D, 104, 4)):
        P.spray(img, box, seed, wood, thin, leaf, (236, 226, 198), tips, flower, lean, leafy, zig=34, stout=0.7)
    for box, seed in ((BT_DA, 101), (BT_DB, 102), (BT_DC, 103)):
        P.spray(img, box, seed, grey, greythin, (), (214, 206, 186), None, None, 0, 0, zig=34)
    return img


def black_thorn():
    def arm(m, part, segs, start=(1.5, 0.0), dead=False):
        bark = BT_DEAD if dead else BT_BARK
        p, joints = start, []
        for phi, ln, t in segs:
            p = m.stick(part, p[0], p[1], phi, ln, t, t, bark)
            joints.append(p)
        return joints

    fan = Model()
    for i, part in enumerate((8, 60, 114, 168, 226, 286, 334)):
        j = arm(fan, part, ((45, 7, 2.5), (22.5, 8, 2)))
        fan.tuft(part, j[0][0], j[0][1] - 1, BT_A if i % 2 else BT_B, -22.5)
        fan.tuft(part, j[1][0], j[1][1] - 1, BT_C if i % 2 else BT_D, -45)
    fan.tuft(30, 0, 1, BT_B)
    fan.tuft(120, -2, 0, BT_C, 22.5)

    fork = Model()
    j = arm(fork, 20, ((90, 7, 3), (67.5, 8, 2.5), (112.5, 6, 2)), (0, 0))
    fork.tuft(20, j[0][0], j[0][1] - 1, BT_C, -45)
    fork.tuft(20, j[1][0], j[1][1] - 2, BT_A, -22.5)
    fork.tuft(20, j[2][0], j[2][1] - 1, BT_D, 22.5)
    fork.tuft(110, 0.5, j[2][1] - 6, BT_B, 0)
    j = arm(fork, 200, ((67.5, 8, 2.5), (45, 7, 2), (90, 5, 1.5)), (1, 0))
    fork.tuft(200, j[0][0], j[0][1] - 1, BT_D, -45)
    fork.tuft(200, j[1][0], j[1][1] - 2, BT_B, -22.5)
    fork.tuft(200, j[2][0], j[2][1] - 1, BT_C, -22.5)
    for part, box in ((100, BT_C), (282, BT_D), (334, BT_C)):
        j = arm(fork, part, ((45, 7, 2), (22.5, 5, 1.5)))
        fork.tuft(part, j[0][0], j[0][1] - 1, box, -22.5)
        fork.tuft(part, j[1][0], j[1][1] - 1, BT_C, -45)

    dead = Model()
    for i, part in enumerate((14, 66, 118, 172, 230, 292, 338)):
        gone = 150 < part < 320
        j = arm(dead, part, ((45, 7, 2.5), (22.5, 8, 2)), dead=gone)
        if gone:
            if i % 2:
                dead.tuft(part, j[0][0], j[0][1] - 1, BT_DA, -22.5)
            dead.tuft(part, j[1][0], j[1][1] - 1, BT_DC, -45)
        else:
            dead.tuft(part, j[0][0], j[0][1] - 1, BT_A if i % 2 else BT_B, -22.5)
            dead.tuft(part, j[1][0], j[1][1] - 1, BT_C if i % 2 else BT_D, -45)
    j = arm(dead, 60, ((90, 7, 2.5), (67.5, 7, 2)), (0, 0))
    dead.tuft(60, j[1][0], j[1][1] - 2, BT_A, -22.5)
    dead.tuft(250, 1, 2, BT_DB, -22.5)
    return plant(64, 64, {k: black_thorn_sheet(k) for k in ("leafy", "bare", "flower")},
                 {"fan": fan, "fork": fork, "dead": dead},
                 "Black thorn: dark zigzag twigs, sparse grey-green leaflets, ivory hooks, olive tips.")


# --- aloe ---------------------------------------------------------------------------------------------------------
AL_TOP, AL_UNDER, AL_EDGE, AL_DRY = (0, 0), (6, 0), (12, 0), (0, 16)
AL_STEM, AL_HEAD = (15, 0), (18, 0)


def aloe_sheet(look):
    img = sheet(32, 32)
    r = P.rng(5)
    body, pale, dark, amber, rust = (98, 138, 122), (124, 162, 140), (76, 112, 102), (206, 150, 64), (172, 100, 60)
    for v in range(14):                                    # a leaf, tip up: blue-green, paler flecks, amber teeth
        for u in range(5):
            edge = u in (0, 4)
            c = P.mul(body, 0.9) if edge else r.choice((body, body, body, pale))
            if edge and v % 3 == 1:
                c = amber
            if v < 2:
                c = P.mix(c, rust, 0.8 if v == 0 else 0.3)
            img.putpixel((u, v), c + (255,))
            cu = amber if edge and v % 3 == 1 else P.mul(dark, r.choice((0.94, 1.0, 1.05)))
            img.putpixel((6 + u, v), (P.mul(rust, 0.85) if v == 0 else cu) + (255,))
        for u in range(2):
            img.putpixel((12 + u, v), (amber if v % 3 == 1 and u == 0 else P.mul(dark, 1.06)) + (255,))
    strip(img, 0, 16, 5, 10, [(172, 130, 86), (150, 106, 68), (190, 152, 106)], 7)       # an old dry leaf
    if look in ("torch", "spent"):
        spent = look == "spent"
        strip(img, 15, 0, 1, 24, [(84, 60, 42), (100, 74, 50)] if spent else [(150, 118, 66), (170, 122, 64), (136, 126, 70)], 8)
        ramp = [(206, 52, 38), (216, 66, 38), (226, 84, 38), (232, 104, 40), (238, 124, 42), (242, 146, 48),
                (244, 166, 54), (246, 186, 62), (246, 200, 76), (238, 204, 98), (214, 196, 104), (180, 176, 96)]
        for v in range(12):                                # the torch: red tip, orange, yellow, green-yellow foot
            for u in range(4):
                c = P.mul(ramp[v], 0.88 if (u + v) % 2 else 1.04)
                if spent:
                    c = P.mul((94, 68, 48), 0.78 if (u + v) % 2 else 1.08)
                img.putpixel((18 + u, v), c + (255,))
    return img


def aloe():
    def leaf(m, part, phi1, l1, phi2, l2, wide, start):
        off = (5 - wide) // 2
        p = m.stick(part, start[0], start[1], phi1, l1, 2, wide, (AL_TOP[0] + off, 14 - l1), AL_EDGE, (AL_UNDER[0] + off, 14 - l1))
        m.stick(part, p[0], p[1], phi2, l2, 1, 2, (AL_TOP[0] + 1, 0), AL_EDGE, (AL_UNDER[0] + 1, 0))

    def rosette(m, size, turn=0.0):
        k = {"small": 0.65, "big": 1.0}[size]
        wide = 5 if size == "big" else 4
        n1, n2, n3 = (5, 4, 3) if size == "small" else (6, 5, 4)
        for i in range(n1):
            leaf(m, turn + i * 360 / n1, 22.5, round(8 * k), 0, round(4 * k), wide, (1.5, 1.2))
        for i in range(n2):
            leaf(m, turn + 36 + i * 360 / n2, 45, round(8 * k), 22.5, round(4 * k), wide, (1.0, 2.0))
        for i in range(n3):
            leaf(m, turn + 12 + i * 360 / n3, 67.5, round(7 * k), 45, round(3 * k), 4, (0.5, 3.0))
        m.stick(turn, 0, 2, 90, round(8 * k), 3, 3, (AL_TOP[0] + 1, 4), AL_EDGE)
        for i in range(3):                                 # last year's leaves lying dry at its foot
            m.stick(turn + 70 + i * 115, 3, 0.6, 0, round(7 * k), 1, 4, AL_DRY, AL_DRY)

    def torch(m, part, r, top, lean):
        p = m.stick(part, r, 8, 90, top - 12, 1, 1, AL_STEM)
        if lean:
            p = m.stick(part, p[0], p[1], 67.5, 3, 1, 1, AL_STEM)
        u, v = AL_HEAD
        m.box(part, p[0], p[1] - 1, 4, 4, 4, (u, v + 8, 4, 4), (u, v + 10, 4, 2))
        m.box(part, p[0], p[1] + 3, 3, 4, 3, (u, v + 4, 3, 4), (u, v + 5, 3, 3))
        m.box(part, p[0], p[1] + 7, 2, 3, 2, (u + 1, v + 1, 2, 3), (u + 1, v, 2, 2))
        m.box(part, p[0], p[1] + 10, 1, 1, 1, (u + 1, v, 1, 1))

    small, big, one, two, spent = Model(), Model(), Model(), Model(), Model()
    rosette(small, "small")
    rosette(big, "big", 10)
    rosette(one, "big", 25)
    torch(one, 40, 0.5, 30, False)
    rosette(two, "big", 50)
    torch(two, 0, 0.5, 32, True)
    torch(two, 170, 1.0, 26, True)
    rosette(spent, "big", 70)
    torch(spent, 200, 0.5, 28, True)
    return plant(32, 32, {"plain": aloe_sheet("plain"), "torch": aloe_sheet("torch"), "spent": aloe_sheet("spent")},
                 {"small": small, "big": big, "one_torch": one, "two_torches": two, "spent": spent},
                 "Aloe: a chunky blue-green rosette, amber teeth on the leaf edges, an orange-red torch.")


# --- silver Bushman grass -----------------------------------------------------------------------------------------
# --- sansevieria --------------------------------------------------------------------------------------------------
def sansevieria_sheet():
    img = sheet(16, 16)
    r = P.rng(13)
    for s in range(2):
        for v in range(16):
            band = r.random() < 0.42
            for u in range(3):
                c = (44, 86, 52) if u == 1 else (36, 72, 46)
                if band and r.random() < 0.8:
                    c = r.choice(((136, 164, 106), (166, 186, 128), (112, 144, 92)))
                if v < 2:
                    c = P.mix(c, (176, 172, 98), 0.6)
                img.putpixel((s * 4 + u, v), c + (255,))
    strip(img, 8, 0, 1, 16, [(40, 78, 48), (150, 150, 84), (40, 78, 48)], 14)
    return img


def sansevieria():
    def fan(m, part, z, heights, shift=0.0):
        n = len(heights)
        for i, ht in enumerate(heights):
            r = (i - (n - 1) / 2) * 2.3 + shift
            phi = 112.5 if r < -1.6 else (67.5 if r > 1.6 else 90)
            skin = (4 * (i % 2), 16 - ht)
            p = m.stick(part, r, 0, phi, ht - 2, 3, 1, (8, 0), skin, z=z)
            m.stick(part, p[0], p[1], phi, 2, 1, 1, (8, 0), (skin[0] + 1, 0), z=z)

    one, two, three = Model(), Model(), Model()
    fan(one, 20, 0, (9, 13, 15, 12, 8))
    fan(two, 0, -2.5, (8, 12, 14, 10))
    fan(two, 75, 2.5, (10, 15, 11, 7), 1)
    fan(three, 10, -3, (9, 14, 12, 8), -1)
    fan(three, 70, 3, (7, 12, 16, 11))
    fan(three, 130, 0.5, (10, 13, 8), 4)
    return plant(16, 16, {"plain": sansevieria_sheet()}, {"one_fan": one, "two_fans": two, "three_fans": three},
                 "Sansevieria: stiff upright blades, dark green with pale broken bands.")


# --- sickle bush --------------------------------------------------------------------------------------------------
SB_BARK = (0, 0)
SB_A, SB_B, SB_C, SB_D = (8, 0, 24, 24), (32, 0, 24, 24), (8, 24, 16, 16), (24, 24, 16, 16)
SB_PINK, SB_YELLOW, SB_POD = (56, 0, 3, 3), (56, 3, 3, 3), (40, 24, 8, 8)


def sickle_bush_sheet(look):
    img = sheet(64, 64)
    wood, thin = ((112, 92, 72), (90, 72, 56)), ((128, 108, 84), (100, 84, 64))
    leaf = ((112, 142, 70), (88, 118, 56), (132, 158, 84))
    if look == "pods":
        leaf = ((132, 142, 74), (110, 120, 60), (150, 150, 84))
    strip(img, 0, 0, 3, 32, [(112, 92, 72), (96, 78, 60), (128, 106, 82)], 3)
    for box, seed, lean in ((SB_A, 201, 0), (SB_B, 202, 5), (SB_C, 203, -4), (SB_D, 204, 4)):
        P.spray(img, box, seed, wood, thin, leaf, None, ((140, 164, 88), (120, 146, 74)), None, lean,
                0.62 if look != "pods" else 0.4, zig=22, feather=True, stout=0.25)
    if look == "flower":                                   # the lantern: pink sterile half above, yellow below
        strip(img, 56, 0, 3, 3, [(226, 132, 178), (240, 162, 200), (206, 108, 160)], 4)
        strip(img, 56, 3, 3, 3, [(244, 212, 70), (232, 190, 52), (250, 228, 110)], 5)
    if look == "pods":                                     # a knot of flat pods curled on themselves
        r = P.rng(6)
        for a in range(0, 360, 12):
            for rad, c in ((3.2, (96, 62, 40)), (2.2, (124, 84, 52)), (1.2, (80, 50, 34))):
                if r.random() < 0.85:
                    x, y = 4 + rad * math.cos(math.radians(a)), 4 + rad * 0.85 * math.sin(math.radians(a))
                    img.putpixel((40 + int(x), 24 + int(y)), P.mul(c, r.choice((0.9, 1.0, 1.1))) + (255,))
    return img


def sickle_bush():
    m = Model()
    hang = []
    for i, part in enumerate((15, 85, 160, 230, 300)):
        p1 = m.stick(part, 1.5, 0, 67.5, 8, 2, 2, SB_BARK)
        p2 = m.stick(part, p1[0], p1[1], 90, 7, 1.5, 1.5, SB_BARK)
        p3 = m.stick(part, p2[0], p2[1], 45, 6, 1, 1, SB_BARK)
        m.tuft(part, p1[0], p1[1] - 1, SB_C if i % 2 else SB_D, -45)
        m.tuft(part, p2[0], p2[1] - 2, SB_A if i % 2 else SB_B, -22.5)
        m.tuft(part, p3[0], p3[1] - 1, SB_D if i % 2 else SB_C, -45)
        hang += [(part, p3[0] + 3, p3[1] + 1, 0), (part, p2[0] + 5, p2[1] + 6, 2 * (i % 2) - 1), (part + 20, p1[0] + 6, p1[1] + 3, 0)]
    m.tuft(50, 0, 6, SB_B)
    for part, r, y, z in hang:                             # flowers and pods hang from the same spots: only the
        m.box(part, r, y - 3, 2.5, 3, 2.5, SB_PINK, z=z)   # flowering sheet has paint for the lanterns, only the
        m.box(part, r, y - 6, 2, 3, 2, SB_YELLOW, z=z)     # pod sheet for the pods
        m.card(part, r, y - 9, 8, 8, SB_POD, z=z)
        m.card(part, r, y - 9, 8, 8, SB_POD, across=True, z=z)
    return plant(64, 64, {k: sickle_bush_sheet(k) for k in ("leafy", "flower", "pods")}, {"vase": m},
                 "Sickle bush: an airy vase, feathery leaves, pink-over-yellow lanterns, curled pods.")


# --- devil's claw -------------------------------------------------------------------------------------------------
def devils_claw_sheet(look):
    img = sheet(32, 32)
    r = P.rng(17)
    cells = {}
    leafc = ((124, 138, 104), (104, 120, 90), (142, 154, 118))
    for a in (10, 80, 150, 215, 290):                      # stems creeping out from the middle, leaves in pairs
        x, y = 12.0, 12.0
        ang = math.radians(a)
        for step in range(10):
            ang += r.uniform(-0.35, 0.35)
            nx, ny = x + math.cos(ang) * 1.2, y + math.sin(ang) * 1.2
            P.line(cells, x, y, nx, ny, (120, 96, 84))
            x, y = nx, ny
            if step % 2 == 1:
                for s in (1, -1):
                    lx, ly = x + math.cos(ang + s * 1.4) * 2, y + math.sin(ang + s * 1.4) * 2
                    for dx, dy in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1)):      # a lobed leaf
                        if r.random() < 0.85:
                            cells[(int(round(lx)) + dx, int(round(ly)) + dy)] = r.choice(leafc)
    for (x, y), c in cells.items():
        if 0 <= x < 24 and 0 <= y < 24:
            img.putpixel((x, y), c + (255,))
    for v in range(6):                                     # a little raised sprig of leaves
        for u in range(8):
            if abs(u - 3.5) < 1 + v * 0.6 and r.random() < 0.75:
                img.putpixel((24 + u, v), r.choice(leafc) + (255,))
    if look == "bloom":                                    # the trumpet: magenta, a yellow throat
        strip(img, 24, 8, 3, 4, [(196, 70, 150), (214, 96, 170), (176, 54, 132)], 18)
        strip(img, 27, 8, 3, 3, [(214, 96, 170), (228, 120, 186)], 19)
        img.putpixel((28, 9), (246, 214, 90, 255))
    if look == "pod":                                      # the woody pod: a dark body with long hooked arms
        cells = {}
        for a, ln in ((200, 4), (340, 4), (250, 3.5), (290, 3.5)):
            P.line(cells, 4, 3.5, 4 + math.cos(math.radians(a)) * ln, 3.5 + math.sin(math.radians(a)) * ln * 0.8, (74, 54, 40))
        for q in ((3, 3), (4, 3), (3, 4), (4, 4), (5, 3)):
            cells[q] = (98, 72, 50)
        cells[(0, 1)] = cells[(7, 1)] = (60, 44, 34)
        for (x, y), c in cells.items():
            if 0 <= x < 8 and 0 <= y < 5:
                img.putpixel((24 + x, 16 + y), c + (255,))
    return img


def devils_claw():
    m = Model()
    m.flat(0, 0, 0.4, 24, 24, (0, 0, 24, 24))
    for part, r in ((30, 5), (140, 6), (250, 4), (320, 7)):
        m.card(part, r, 0.4, 8, 6, (24, 0, 8, 6), -45, across=True)
    for part, r in ((75, 5), (200, 6)):                    # blooms: painted only on the blooming sheet
        m.stick(part, r, 1.5, 45, 4, 3, 3, (24, 8), cap=(27, 8, 3, 3))
    for part, r in ((110, 7), (290, 6)):                   # pods: only on the pod sheet
        m.card(part, r, 0.4, 8, 5, (24, 16, 8, 5))
        m.card(part, r, 0.4, 8, 5, (24, 16, 8, 5), across=True)
    return plant(32, 32, {k: devils_claw_sheet(k) for k in ("leaves", "bloom", "pod")}, {"mat": m},
                 "Devil's claw: a low mat of creeping stems, a trumpet bloom, a hooked woody pod.")


# --- tsamma melon -------------------------------------------------------------------------------------------------
def tsamma_sheet():
    img = sheet(48, 32)
    r = P.rng(23)
    leafc = ((128, 146, 112), (106, 126, 96), (146, 160, 126), (92, 112, 86))

    def vine(u0, ends):
        cells = {}
        x, y = 0.0, 12.0
        for step in range(16 if not ends else 9):
            ny = max(8, min(16, y + r.uniform(-1.3, 1.3)))
            P.line(cells, x, y, x + 1, ny, (96, 116, 78))
            x, y = x + 1, ny
            if step % 3 == 1:
                s = 1 if (step // 3) % 2 else -1
                lx, ly = x, y + s * r.uniform(3, 5)
                P.line(cells, x, y, lx, ly, (104, 122, 84))
                for dx in range(-2, 3):                    # a deeply cut leaf: fingers with gaps between
                    for dy in range(-2, 3):
                        if (dx + dy) % 2 == 0 and abs(dx) + abs(dy) < 4 and r.random() < 0.9:
                            cells[(int(lx) + dx, int(ly) + dy * s)] = r.choice(leafc)
            elif step % 3 == 0 and r.random() < 0.5:       # a curled tendril
                cells[(int(x), int(y) - 2)] = cells[(int(x) + 1, int(y) - 3)] = (150, 164, 110)
        for (cx, cy), c in cells.items():
            if 0 <= cx < 16 and 0 <= cy < 24:
                img.putpixel((u0 + cx, cy), c + (255,))

    vine(0, False)
    vine(16, True)
    for v in range(6):                                     # the melon: pale green, darker broken stripes
        for u in range(6):
            stripe = u % 2 == 0 and r.random() < 0.8
            c = (120, 150, 96) if stripe else r.choice(((196, 208, 150), (182, 196, 138), (208, 218, 166)))
            img.putpixel((32 + u, v), c + (255,))
            img.putpixel((38 + u, v), ((150, 172, 112) if (u + v) % 3 == 0 else (200, 212, 156)) + (255,))
    for v in range(8):                                     # a leaf held up off the sand
        for u in range(10):
            if (u + v) % 2 == 0 and abs(u - 4.5) + abs(v - 4) < 5.5 and r.random() < 0.9:
                img.putpixel((32 + u, 8 + v), r.choice(leafc) + (255,))
    return img


def tsamma():
    def piece(end, fruit):
        m = Model()
        m.flat(0, 0, 0.4, 16, 24, (16 if end else 0, 0, 16, 24))
        for r, z, part in ((-3, 5, 0), (3, -5, 180)) if not end else ((-3, -5, 180),):
            m.card(part, r if part == 0 else -r, 0.4, 10, 8, (32, 8, 10, 8), 45 if part == 0 else -45, across=True, z=z if part == 0 else -z)
        if fruit:
            m.box(0, 2 if end else -1, 0, 5, 5, 5, (32, 0, 5, 5), (38, 0, 5, 5), z=4 if end else -5)
            m.box(0, 2 if end else -1, 5, 3, 1, 3, (33, 0, 3, 1), (39, 1, 3, 3), z=4 if end else -5)
        return m

    return plant(48, 32, {"plain": tsamma_sheet()},
                 {"run": piece(False, False), "run_fruit": piece(False, True), "end": piece(True, False),
                  "end_fruit": piece(True, True)},
                 "Tsamma melon: a trailing vine, grey-green cut leaves, round pale striped fruit.")


# --- small things on the ground -----------------------------------------------------------------------------------
def stones():
    img = sheet(16, 16)
    img.paste(P.ground((152, 142, 126), 61, 0.09, (((120, 112, 100), 8, 2), ((182, 172, 152), 7, 1), ((170, 132, 100), 4, 1))))
    forms = {}
    for name, lumps in (("a", ((0, -2, 4, 2, 3, 20), (40, 4, 2, 1, 2, 0), (200, 5, 3, 2, 2, 0))),
                        ("b", ((70, 1, 5, 3, 4, 0), (150, 5, 2, 1, 2, 0), (300, 6, 2, 1, 1, 0), (10, 6, 1, 1, 1, 0))),
                        ("c", ((120, 3, 2, 1, 2, 0), (250, 4, 3, 1, 2, 0), (20, 5, 1, 1, 1, 0)))):
        m = Model()
        for i, (part, r, w, h, d, _) in enumerate(lumps):
            m.box(part, r, 0, w, h, d, (i * 5 % 11, i * 3 % 11, w, h), (i * 4 % 11, 5 + i, w, d))
        forms[name] = m
    return plant(16, 16, {"plain": img}, forms, "Small stones lying on the soil.")


def twigs():
    img = sheet(16, 16)
    strip(img, 0, 0, 2, 16, [(112, 92, 72), (92, 74, 58), (134, 114, 92), (78, 62, 50)], 62)
    strip(img, 2, 0, 2, 16, [(150, 140, 126), (126, 116, 104), (166, 156, 140)], 63)
    forms = {}
    for name, skin in (("brown", (0, 0)), ("grey", (2, 0))):
        m = Model()
        p = m.stick(20, -6, 0.6, 0, 9, 1.2, 1.2, skin)
        m.stick(20, p[0], p[1], 22.5, 4, 1, 1, skin)
        m.stick(20, -1, 0.6, 0, 5, 1, 1, skin, z=0.3)
        m.stick(75, 1, 0.5, 0, 5, 1, 1, skin, z=-2)
        m.stick(230, 2, 0.5, 0, 6, 1, 1, skin, z=3)
        forms[name] = m
    return plant(16, 16, {"plain": img}, forms, "Dead twigs dropped under the thorn bushes.")


# --- what the mod already has, drawn from its own files -------------------------------------------------------------
# --- the grass of Astra's picture (ground-seasons.png) ----------------------------------------------------------------
# A tuft there is a handful of upright posts a pixel square, standing apart with turf showing between them, uneven in
# height, flat in colour with a lit front and a darker side, many ending in a pale pixel set off to one side. So each
# blade is a box a pixel square and each tip a pixel cube; their light is painted on (elements with "shade": false:
# sunlit to the south, half lit east and west, shaded north), so a tuft keeps the picture's colours in the game.
# The sheet (32 x 32) has a column of paint a tone: column = family * 4 + (0 sunlit, 1 half lit, 2 shaded, 3 tip).
GR_FAMILIES = ("gold", "amber", "blond", "rust", "plume")
GR_PAINT = {   # per family: sunlit, half lit, shaded, tip, foot (the lowest two pixels of a blade)
    "dry": {"gold": ((247, 182, 62), (222, 152, 50), (188, 124, 44), (255, 224, 122), (158, 86, 42)),
            "amber": ((228, 150, 54), (200, 126, 46), (170, 102, 40), (250, 200, 104), (140, 68, 36)),
            "blond": ((252, 212, 108), (232, 186, 88), (200, 154, 70), (255, 240, 176), (176, 112, 56)),
            "rust": ((212, 120, 56), (184, 98, 46), (152, 78, 40), (242, 172, 98), (118, 54, 34)),
            "plume": ((252, 238, 204), (234, 212, 172), (204, 178, 140), (255, 250, 232), (214, 176, 112))},
    "green": {"gold": ((188, 176, 38), (156, 148, 30), (124, 116, 24), (216, 206, 76), (80, 78, 16)),      # the picture's
              "amber": ((170, 160, 32), (140, 132, 26), (110, 104, 22), (200, 190, 62), (72, 70, 14)),      # shoots
              "blond": ((204, 194, 56), (172, 164, 44), (138, 130, 34), (228, 220, 98), (90, 88, 22)),
              "rust": ((160, 150, 30), (132, 124, 26), (104, 98, 22), (190, 180, 58), (68, 66, 14)),
              "plume": ((252, 238, 204), (234, 212, 172), (204, 178, 140), (255, 250, 232), (150, 160, 60))},
}
GR_FORMS = {   # blades, how far from the middle they stand (pixels), lowest and highest blade, colour family
    "low_a": (3, 2.2, 3, 5, "gold"), "low_b": (3, 2.4, 2, 5, "blond"), "low_c": (4, 2.6, 3, 6, "amber"),
    "short_a": (6, 3.2, 3, 9, "gold"), "short_b": (5, 3.0, 4, 9, "amber"), "short_c": (6, 3.4, 3, 8, "blond"),
    "short_d": (7, 3.6, 3, 10, "gold"),
    "mid_a": (9, 4.0, 4, 14, "gold"), "mid_b": (8, 3.8, 5, 13, "blond"), "mid_c": (9, 4.2, 4, 15, "amber"),
    "mid_d": (10, 4.4, 4, 14, "gold"),
    "tall_a": (11, 4.6, 7, 26, "gold"), "tall_b": (10, 4.4, 8, 24, "amber"), "tall_c": (12, 4.8, 6, 27, "blond"),
    "low_d": (4, 2.4, 2, 5, "rust"), "short_e": (6, 3.2, 3, 9, "rust"), "mid_e": (9, 4.0, 4, 13, "rust"),
}
GR_PLUMES = {"tall": (9, 4.6, 8, 20, "gold", 5), "short": (5, 3.4, 4, 9, "blond", 2)}   # the last: plumed stalks


def grass_sheet(look):
    """The grass's paint in one look. drying: the lowest five pixels of every blade still green (the game's grass
    dries from its tips)."""
    img = sheet(32, 32)
    for f, fam in enumerate(GR_FAMILIES):
        for k in range(4):
            for v in range(32):
                up = 31 - v                                # pixels above the ground
                tones = GR_PAINT["green" if look == "green" or (look == "drying" and up < 5) else "dry"][fam]
                c = tones[k]
                if up < 5 and k < 3:                       # the foot red-brown, in the tuft's own shade
                    c = P.mix(c, tones[4], (0.85, 0.7, 0.5, 0.3, 0.12)[up])
                img.putpixel((f * 4 + k, v), c + (255,))
    return img


def grass_tuft(seed, n, spread, low, high, fam, plumes=0):
    """One tuft: n blades on their own pixels round the block's middle, the taller toward the middle, most with a tip
    pixel set off outward; plumes: that many of the tallest end in a feathery head of pale pixels instead."""
    r = P.rng(seed)
    m, taken, blades = Model(), {}, []
    tries = 0
    while len(blades) < n and tries < 400:
        tries += 1
        x, z = int(round(7.5 + r.gauss(0, spread * 0.55) - 0.5)), int(round(7.5 + r.gauss(0, spread * 0.55) - 0.5))
        d = math.hypot(x - 7, z - 7)
        if (x, z) in taken or d > spread or not (1 <= x <= 14 and 1 <= z <= 14):
            continue
        beside = sum((x + dx, z + dz) in taken for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if beside and r.random() < 0.75:
            continue                                       # the blades stand apart, the turf showing between them
        h = int(round(low + (high - low) * r.random() ** 0.9 * (1 - 0.45 * d / spread)))
        taken[(x, z)] = h
        blades.append((x, z, max(2, h), fam if r.random() < 0.78 else r.choice(GR_FAMILIES[:4]), r.random() < 0.4))
    blades.sort(key=lambda b: -b[2])

    def post(x, y, z, h, fam, tip=False, dim=False):
        """dim: a blade standing in the others' shade, every side a tone darker."""
        u = GR_FAMILIES.index(fam) * 4
        side = lambda k: rect(u + (3 if tip else min(2, k + dim)), 32 - y - h, 1, h)
        m.el((x, y, z), (x + 1, y + h, z + 1),
             {"south": side(0), "east": side(1), "west": side(1), "north": side(2), "up": rect(u + (3 if tip else 0 + dim), 32 - y - h, 1, 1)},
             shade=False)

    for i, (x, z, h, f, dim) in enumerate(blades):
        post(x, 0, z, h, f, dim=dim)
        ox, oz = (1 if x >= 7 else -1), (1 if z >= 7 else -1)
        way = r.choice(((ox, 0), (0, oz), (ox, 0), (-ox, 0)))
        if i < plumes:                                     # a feathery head: a pale stem with pixels to either side
            head = r.randrange(5, 8) if h > 12 else 3
            post(x, h, z, head, "plume")
            for k in range(1, head, 2):
                sx, sz = (way[0], way[1]) if (k // 2) % 2 == 0 else (-way[0], -way[1])
                if taken.get((x + sx, z + sz), 0) <= h + k:
                    post(x + sx, h + k, z + sz, 1, "plume", tip=True)
        elif r.random() < 0.62 and taken.get((x + way[0], z + way[1]), 0) < h:
            post(x + way[0], h, z + way[1], 1, f, tip=True)   # the tip: a pale pixel set off to one side
        else:
            post(x, h, z, 1, f, tip=True) if r.random() < 0.5 else None
    return m


def gold_grass():
    forms = {key: grass_tuft(500 + i, *spec) for i, (key, spec) in enumerate(GR_FORMS.items())}
    return plant(32, 32, {look: grass_sheet(look) for look in ("dry", "drying", "green")}, forms,
                 "The dry grass remade from Astra's picture: tufts of upright blades a pixel square, with pale tips.")


def silver_grass():
    forms = {key: grass_tuft(540 + i, *spec[:5], plumes=spec[5]) for i, (key, spec) in enumerate(GR_PLUMES.items())}
    return plant(32, 32, {"dry": grass_sheet("dry")}, forms,
                 "Silver Bushman grass: the same blades, the tallest ending in pale feathery heads.")


def dry_grass():
    tex = ASSETS / "textures/block"
    sheets = {}
    for look in ("dry", "drying", "green"):
        img = sheet(32, 32)
        img.paste(Image.open(tex / ("tall_dry_grass_top_%s.png" % look)).convert("RGBA"), (0, 0))
        img.paste(Image.open(tex / ("tall_dry_grass_bottom_%s.png" % look)).convert("RGBA"), (0, 16))
        img.paste(Image.open(tex / ("dry_grass_%s.png" % look)).convert("RGBA"), (16, 0))
        sheets[look] = img
    short, tall = Model(), Model()
    for part in (45, 135):
        short.card(part, 0, 0, 16, 16, (16, 0, 16, 16))
        tall.card(part, 0, 0, 16, 32, (0, 0, 16, 32))
    return plant(32, 32, sheets, {"short": short, "tall": tall}, "The mod's dry grass, as it is in the game today.")


def from_game(folder, name, sheet_file, about):
    """One of the mod's own plant models (a neoforge:composite model and its parts), as this page's elements."""
    models = ASSETS / "models/block"
    top = json.loads((models / folder / (name + ".json")).read_text(encoding="utf-8"))
    img = Image.open(ASSETS / "textures/block" / folder / sheet_file).convert("RGBA")
    w, h = img.size
    m = Model()
    for child in top["children"].values():
        part = json.loads((models / (child["parent"].split("block/", 1)[1] + ".json")).read_text(encoding="utf-8"))
        turn = child.get("transform", {}).get("rotation", {}).get("y", 0.0)
        for e in part["elements"]:
            faces = {}
            for face, spec in e["faces"].items():
                u0, v0, u1, v1 = [spec["uv"][i] * (w if i % 2 == 0 else h) / 16 for i in range(4)]
                c = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
                k = spec.get("rotation", 0) // 90
                faces[face] = [n for i in range(4) for n in c[(i - k) % 4]]
            rot = e.get("rotation")
            m.els.append({"f": e["from"], "t": e["to"],
                          "r": [*rot["origin"], rot["axis"], rot["angle"]] if rot else None, "p": turn, "q": faces})
    return {"w": w, "h": h, "sheets": {"plain": P.uri(img)}, "forms": {"grown": m.els}, "about": about}


def all_plants():
    return {
        "black_thorn": black_thorn(), "aloe": aloe(), "silver_grass": silver_grass(), "sansevieria": sansevieria(),
        "sickle_bush": sickle_bush(), "devils_claw": devils_claw(), "tsamma": tsamma(), "stones": stones(),
        "twigs": twigs(), "dry_grass": dry_grass(), "gold_grass": gold_grass(),
        "raisin_bush": from_game("raisin_bush", "grown_0_leafy", "grown_0_leafy.png", "The raisin bush, in the game today."),
        "raisin_bush_ripe": from_game("raisin_bush", "grown_1_ripe", "grown_1_ripe.png", "The raisin bush with ripe fruit."),
        "impala_lily": from_game("impala_lily", "grown_0_flowering", "sheet.png", "The impala lily, in the game today."),
    }
