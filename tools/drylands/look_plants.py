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

    def el(self, f, t, faces, rot=None, part=0.0):
        if rot:
            assert rot[4] in LEGAL, rot
        self.els.append({"f": [round(v, 3) for v in f], "t": [round(v, 3) for v in t],
                         "r": [round(v, 3) if not isinstance(v, str) else v for v in rot] if rot and rot[4] else None,
                         "p": round(part % 360, 2), "q": {k: [round(n, 3) for n in v] for k, v in faces.items()}})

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
def silver_grass_sheet():
    img = sheet(48, 32)
    r = P.rng(9)
    tawny = ((188, 156, 100), (166, 132, 82), (204, 174, 116), (148, 114, 70))
    cream = ((240, 232, 210), (222, 208, 178), (248, 242, 226), (206, 190, 156))

    def tussock(u0, v0, h, stalks, base, lean):
        for x in range(16):                                # the leafy base: blades of uneven height, edge to edge
            top = int(base * r.uniform(0.35, 1.0) * (1 - abs(x - 7.5) / 14))
            for y in range(top):
                if r.random() < 0.82:
                    img.putpixel((u0 + x, v0 + h - 1 - y), r.choice(tawny) + (255,))
        for i in range(stalks):                            # thin stalks fanning out, each ending in a feathery plume
            x = 2.5 + i * 10.0 / max(1, stalks - 1) + r.uniform(-0.7, 0.7)
            ht, fan = r.uniform(h * 0.62, h - 1), (i - (stalks - 1) / 2) * 0.05
            for y in range(int(ht)):
                xx = int(round(x + (lean + fan) * y))
                if not 0 <= xx < 16:
                    continue
                plume = y > ht * 0.6
                img.putpixel((u0 + xx, v0 + h - 1 - y), r.choice(cream if plume else tawny[:3]) + (255,))
                if plume and y % 2 == i % 2:
                    dx = 1 if (y // 2) % 2 else -1
                    if 0 <= xx + dx < 16:
                        img.putpixel((u0 + xx + dx, v0 + h - 1 - y), r.choice(cream[1:]) + (255,))

    tussock(0, 0, 24, 7, 9, 0.16)
    tussock(16, 0, 24, 6, 8, 0.2)
    tussock(32, 0, 12, 3, 7, 0.3)
    tussock(32, 12, 12, 2, 8, 0.36)
    return img


def silver_grass():
    tall, short = Model(), Model()
    tall.card(45, 0, 0, 16, 24, (0, 0, 16, 24))
    tall.card(135, 0, 0, 16, 24, (16, 0, 16, 24))
    tall.card(90, 0, 0, 16, 24, (16, 0, 16, 24), z=-4)
    tall.card(90, 0, 0, 16, 12, (32, 0, 16, 12), z=4)
    short.card(45, 0, 0, 16, 12, (32, 0, 16, 12))
    short.card(135, 0, 0, 16, 12, (32, 12, 16, 12))
    return plant(48, 32, {"dry": silver_grass_sheet()}, {"tall": tall, "short": short},
                 "Silver Bushman grass: cream plumes leaning one way over a tawny base.")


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


def shoots():
    img = sheet(32, 16)
    r = P.rng(64)
    greens = ((132, 147, 67), (112, 130, 56), (152, 166, 82))
    for u0, n in ((0, 9), (16, 6)):
        for _ in range(n):
            x, ht, lean = r.randrange(2, 14), r.randrange(3, 8), r.choice((-0.3, 0, 0.3))
            for y in range(ht):
                xx = int(round(x + lean * y))
                if 0 <= xx < 16:
                    img.putpixel((u0 + xx, 15 - y), r.choice(greens) + (255,))
    a, b = Model(), Model()
    a.card(45, 0, 0, 16, 16, (0, 0, 16, 16))
    a.card(135, 0, 0, 16, 16, (16, 0, 16, 16))
    b.card(45, 0, 0, 16, 16, (16, 0, 16, 16))
    b.card(135, 0, 0, 16, 16, (0, 0, 16, 16), flip=True)
    return plant(32, 16, {"plain": img}, {"a": a, "b": b}, "The first green shoots after rain.")


# --- what the mod already has, drawn from its own files -------------------------------------------------------------
# --- the gold grass (the dry grass remade after Astra's picture) -----------------------------------------------------
GG_TONES = {   # a blade's foot, its shaded, plain and sunlit sides, its tip; a seed head where the grass carries one
    "gold": {"base": (145, 100, 42), "shade": (178, 122, 50), "body": (218, 150, 56), "lit": (241, 172, 67),
             "tip": (251, 203, 107), "head": None},
    "olive": {"base": (84, 86, 38), "shade": (106, 104, 44), "body": (128, 122, 50), "lit": (146, 138, 56),
              "tip": (146, 138, 56), "head": None},
    "green": {"base": (78, 90, 24), "shade": (112, 126, 32), "body": (146, 160, 40), "lit": (172, 184, 50),
              "tip": (202, 208, 88), "head": None},
}
GG_BOX = {"tall_a": (0, 0, 16, 28), "tall_b": (16, 0, 16, 28), "tall_c": (32, 0, 16, 22), "tall_d": (48, 0, 16, 22),
          "mid_a": (0, 28, 16, 18), "mid_b": (16, 28, 16, 18), "short_a": (32, 22, 16, 13), "short_b": (48, 22, 16, 13),
          "low_a": (32, 35, 16, 8), "low_b": (48, 35, 16, 8)}
GG_SPAN = {"tall": (3, 12, 1), "mid": (3, 12, 1), "short": (4, 11, 1), "low": (4, 11, 2)}    # first and last column, step


def gold_grass_sheet(look):
    """Every tuft of the sheet in one look. The blades are the same in every look (one seed a tuft): a look is a
    change of paint. drying: green at the foot, gold from the middle up (the game's grass dries from its tips).
    wood: the woodland's, its foot the olive of Minecraft's savanna grass floor (a tuft's foot is its ground's colour)."""
    img = sheet(64, 64)
    for i, (key, (u0, v0, w, h)) in enumerate(GG_BOX.items()):
        r = P.rng(300 + i)
        x0, x1, step = GG_SPAN[key.split("_")[0]]
        half = (x1 - x0) / 2 + 1
        blades = []
        for x in range(x0, x1 + 1, step):                  # upright blades side by side, a pixel wide, uneven in height
            mid = 1 - abs(x - 7.5) / half
            ht = h * (0.34 + 0.66 * r.random() ** 0.8) * (0.6 + 0.4 * mid)
            if r.random() < 0.16:
                ht *= 0.45                                 # a gap in the comb
            out = (1 if x > 7.5 else -1) if abs(x - 7.5) > half - 3 or r.random() < 0.2 else 0
            blades.append({"x": x, "ht": max(2.0, ht), "out": out,
                           "tone": ("lit", "shade", "body")[(x + i) % 3] if r.random() < 0.75 else r.choice(("lit", "body"))})
        blades.sort(key=lambda b: ("shade", "body", "lit").index(b["tone"]))    # the sunlit blades in front
        for b in blades:
            rows = int(round(b["ht"]))
            for y in range(rows):
                t = y / max(1, rows - 1)
                x = b["x"] + b["out"] * ((t > 0.5) + (t > 0.8 and rows > 7))    # the outer blades lean out near the top
                if not 0 <= x < w:
                    continue
                pal = GG_TONES["green" if look == "green" or (look == "drying" and t < 0.45) else
                               ("olive" if look == "wood" and y < h * (0.16 + 0.16 * ((x * 7 + i) % 5) / 4) else "gold")]
                c = pal[b["tone"]]
                if y < max(1, h * 0.12):                   # the foot a step darker, the blade still showing
                    c = P.mix(c, pal["base"], 0.55)
                if y >= rows - (2 if rows > 9 else 1) and b["tone"] != "shade":
                    c = pal["tip"]
                img.putpixel((u0 + x, v0 + h - 1 - y), c + (255,))
    return img


def gold_grass():
    low, short, mid, tall, thick = Model(), Model(), Model(), Model(), Model()
    for m, a, b in ((low, "low_a", "low_b"), (short, "short_a", "short_b"), (mid, "mid_a", "mid_b"),
                    (tall, "tall_a", "tall_b"), (thick, "tall_a", "tall_b")):
        m.card(45, 0, 0, 16, GG_BOX[a][3], GG_BOX[a])
        m.card(135, 0, 0, 16, GG_BOX[b][3], GG_BOX[b])
    for m, parts in ((tall, (90,)), (thick, (90, 0))):
        for part in parts:
            m.card(part, 0, 0, 16, 22, GG_BOX["tall_c"], z=-4)
            m.card(part, 0, 0, 16, 22, GG_BOX["tall_d"], z=4)
    return plant(64, 64, {look: gold_grass_sheet(look) for look in ("gold", "wood", "drying", "green")},
                 {"low": low, "short": short, "mid": mid, "tall": tall, "thick": thick},
                 "The dry grass remade after Astra's picture: tufts of single blades, dark at the foot and lit at the tip.")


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
        "twigs": twigs(), "shoots": shoots(), "dry_grass": dry_grass(), "gold_grass": gold_grass(),
        "raisin_bush": from_game("raisin_bush", "grown_0_leafy", "grown_0_leafy.png", "The raisin bush, in the game today."),
        "raisin_bush_ripe": from_game("raisin_bush", "grown_1_ripe", "grown_1_ripe.png", "The raisin bush with ripe fruit."),
        "impala_lily": from_game("impala_lily", "grown_0_flowering", "sheet.png", "The impala lily, in the game today."),
    }
