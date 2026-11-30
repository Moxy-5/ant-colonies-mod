"""The helmeted guineafowl's model maker (the model workshop: the 3D shape with its detail and a first paint, 2026-11-30).
Made by Claude (the user: "I'm actually gonna have you make this one"). Two looks from one maker, so the user can set
them side by side on the versions page and mix their parts:
  - "photo": built from the user's photo of a real bird (references/inspiration/helmeted_guineafowl.png and the outline
    references/outlines/helmeted_guineafowl.json): the small head, the small pale beak, the wattles at the corners of
    the mouth, a small tuft on the nape, the slim legs. The widths are my picks (the photo is a side view only).
  - "ai": built from the user's AI sheet (helmeted_guineafowl_ai.png, outline helmeted_guineafowl_ai.json): the big
    head and red hooked beak, the wattle under the chin, a fan of spikes behind the head, the wider body, thick legs
    and long toes; its widths measured from the sheet's front view.
Both at the same length, 0.94 blocks beak to tail, drawn at their real game size (no scale in the renderer).

    python tools/helmeted_guineafowl_models.py                    boxes and bones of both looks, face clashes
    python tools/workshop.py snapshot helmeted_guineafowl --note "..."                   keep the photo look
    python tools/workshop.py snapshot helmeted_guineafowl --set WORKSHOP_LOOK=ai --note "..."   keep the AI look
    python tools/workshop.py versions helmeted_guineafowl         the versions page (A beside B, parts mixed, Compare)

Units are Minecraft model pixels (16 a block), the head to -Z, up +Y, left +X, as every maker. Shapes are written
along the body as s, the distance back from the beak tip (0) to the tail's tip (15.04): z = s - 7.52. The bird's own
cube is half a model pixel (32 a block), one texture pixel each. A turn is (pitch, yaw, roll) in degrees about a pivot;
mirrored boxes flip yaw and roll.

How it is built: the trunk is slices along the body, each a rounded section (a middle column and two columns a side
stepping down, never overlapping, so no two faces lie in one plane); the folded wings are slabs on its sides; the
drooping tail more slices on its own bone; the neck two pieces; the head a rounded box with the horn, beak, wattles,
eyes and the nape's feathers on it; the legs a feathered thigh, a bare shank and four toes.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from model_parts import face_clashes, hash3, paint_faces, png, rot_cube   # noqa: E402

BASE_LENGTH = 15.04
LENGTH = BASE_LENGTH                         # the look being built's (its SIZE times the base)
# Each look's size against the outlines (0.94 blocks long at 1): the photo's bird made bigger and rounder at the user's
# word (2026-11-30, "make it bigger more rotund"; my pick 1.2: 1.13 blocks long, about 1.05 tall to the horn tip).
SIZE = {"photo": 1.2, "ai": 1.0}
UNSCALED = {"pitch", "roll", "splay", "spread", "count", "fan", "round", "tail_step", "patch", "hang"}
TEXELS = 2                                   # texture pixels a model pixel: one a bird pixel
WORKSHOP_LOOK = "photo"


def z_of(s):
    return s - LENGTH / 2


def snap(v, q=0.25):
    return round(v / q) * q


def box(x0, x1, y0, y1, s0, s1, part, turn=None, about=None):
    """A box across x0..x1, up y0..y1, along s0..s1 (back from the beak tip); turn (pitch, yaw, roll) about the point
    `about` (x, y, s), its own middle when left out."""
    lo, hi = [x0, y0, z_of(s0)], [x1, y1, z_of(s1)]
    pivot = [about[0], about[1], z_of(about[2])] if about else None
    return rot_cube(lo, hi, part, rotation=list(turn) if turn else None, pivot=pivot)


def mirrored(c):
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


def section(cubes, s0, s1, bottom, top, hw, part, columns=(0.5, 0.82), round_=3.0, nudge=0.0):
    """One rounded slice of a body: a middle column the full height and columns a side stepping down, their heights
    from a superellipse (round_ 2 an ellipse, higher squarer); never overlapping. nudge moves every side and top off
    the quarter-pixel grid by that much, for a piece sunk into another (the neck into the breast), so no two faces lie
    in one plane."""
    yc, b = (bottom + top) / 2, (top - bottom) / 2
    edges = [0.0] + [snap(hw * f) + nudge for f in columns] + [snap(hw) + nudge]
    edges = sorted(set(edges))
    for i in range(len(edges) - 1):
        a, e = edges[i], edges[i + 1]
        if e - a < 0.2:
            continue
        mid = (a + e) / 2 / hw
        h = b * (1 - min(mid, 0.999) ** round_) ** (1 / round_)
        y0, y1 = snap(yc - h) - nudge, snap(yc + h) + nudge
        if i == 0:
            cubes.append(box(-e, e, y0, y1, s0, s1, part))
        else:
            cubes.append(box(a, e, y0, y1, s0, s1, part))
            cubes.append(box(-e, -a, y0, y1, s0, s1, part))


def profile(points, s):
    """(bottom, top, hw) at s, straight between the control points."""
    if s <= points[0][0]:
        return points[0][1:]
    for p, q in zip(points, points[1:]):
        if s <= q[0]:
            t = (s - p[0]) / (q[0] - p[0])
            return tuple(a + (b - a) * t for a, b in zip(p[1:], q[1:]))
    return points[-1][1:]


def sliced(cubes, cuts, points, part, **kw):
    for s0, s1 in zip(cuts, cuts[1:]):
        bottom, top, hw = profile(points, (s0 + s1) / 2)
        section(cubes, s0, s1, bottom, top, hw, part, **kw)


def pixel_body(cubes, s_from, s_to, points, part, step=0.5, round_=3.0, px=0.5):
    """A round body in whole bird pixels, as pixel art draws one: cut into slices `step` long, each slice's section
    a superellipse (round_ 2 an ellipse, higher squarer) filled in strips one bird pixel wide, every edge on the bird
    pixel grid; strips of one height joined across, and the same box in slice after slice joined along, so the body
    steps only where the shape does (the first build's quarter-pixel steps in every slice read as stacked plates)."""
    runs, out = {}, []
    n = int(round((s_to - s_from) / step))
    for i in range(n + 1):
        keys = set()
        if i < n:
            sa = s_from + i * step
            bottom, top, hw = profile(points, sa + step / 2)
            yc, b, hw = (bottom + top) / 2, (top - bottom) / 2, max(px, snap(hw, px))
            strips = []
            k = 0
            while (k + 1) * px <= hw + 1e-6:
                m = min(((k + 0.5) * px) / hw, 0.999)
                h = b * (1 - m ** round_) ** (1 / round_)
                strips.append((k * px, (k + 1) * px, snap(yc - h, px), snap(yc + h, px)))
                k += 1
            cols = []
            for a, e, y0, y1 in strips:                           # join neighbouring strips of one height
                if cols and cols[-1][2:] == (y0, y1):
                    cols[-1] = (cols[-1][0], e, y0, y1)
                else:
                    cols.append((a, e, y0, y1))
            for a, e, y0, y1 in cols:
                if y1 - y0 >= px:
                    keys.add((a, e, y0, y1))
        for key in list(runs):                                      # a box that does not go on: finish it
            if key not in keys:
                out.append((key, runs.pop(key), s_from + i * step))
        for key in keys:
            runs.setdefault(key, s_from + i * step)
    for (a, e, y0, y1), sa, sb in out:
        sb = min(sb, s_to)
        if a == 0.0:
            cubes.append(box(-e, e, y0, y1, sa, sb, part))
        else:
            cubes.append(box(a, e, y0, y1, sa, sb, part))
            cubes.append(box(-e, -a, y0, y1, sa, sb, part))
    return s_from + n * step


# --- the two looks' shapes (model pixels; s back from the beak tip) ------------------------------------------------------
# trunk: (s, bottom, top, half width) control points; the slices are cut at `cuts`
SHAPES = {
    "photo": {
        # rounder (the user, 2026-11-30): wider, the belly lower and the back higher, the breast and rump fuller
        "trunk": [(2.6, 6.2, 9.9, 1.8), (3.4, 5.0, 10.3, 2.5), (4.4, 4.3, 10.6, 2.9), (5.4, 3.9, 10.75, 3.05),
                  (6.6, 3.7, 10.8, 3.1), (8.0, 3.6, 10.75, 3.1), (9.4, 3.6, 10.55, 3.0), (10.6, 3.6, 10.15, 2.8),
                  (11.6, 3.6, 9.5, 2.4), (12.3, 3.55, 8.9, 2.0)],
        "cuts": [2.6, 3.1, 3.6, 4.3, 5.2, 6.4, 7.8, 9.2, 10.3, 11.1, 11.7, 12.3],
        "tail": [(12.3, 3.5, 8.7, 1.9), (13.3, 3.4, 7.2, 1.55), (14.3, 3.3, 5.8, 1.15), (15.04, 3.3, 4.8, 0.75)],
        "tail_cuts": [12.3, 13.0, 13.7, 14.4, 15.04], "round": 2.3, "tail_step": 0.5,
        "wing": dict(s0=4.0, s1=10.2, y0=5.8, y1=9.8, x0=2.8, x1=3.3, roll=-8.0,
                     tip=dict(s0=9.5, s1=12.6, y0=5.3, y1=8.6, x0=2.4, x1=2.9, pitch=-8.0)),
        "neck_lower": [dict(s0=2.0, s1=3.0, y0=7.2, y1=10.4, hw=1.2), dict(s0=1.6, s1=2.0, y0=8.6, y1=10.6, hw=0.85)],
        "neck_upper": dict(s0=1.55, s1=2.45, y0=10.3, y1=11.5, hw=0.6),
        "head": dict(s0=0.85, s1=2.5, y0=11.1, y1=12.85, hw=0.8, cut=0.25),
        "beak": dict(s0=0.15, s1=0.9, y0=11.95, y1=12.35, hw=0.35, tip_s=0.3, tip_y0=11.8, tip_y1=12.2, tip_hw=0.22,
                     jaw_s0=0.25, jaw_y0=11.75, jaw_y1=11.95, jaw_hw=0.28),
        "cere": dict(s0=0.65, s1=1.0, y0=12.25, y1=12.55, hw=0.3),
        "casque": [dict(s0=0.95, s1=1.75, y0=12.85, y1=13.45, hw=0.35, pitch=-16.0),
                   dict(s0=1.15, s1=1.65, y0=13.45, y1=14.1, hw=0.25)],
        "wattle": dict(s0=0.6, s1=1.1, y0=11.3, y1=11.95, x0=0.55, x1=0.75, roll=-28.0, hang="corner"),
        "eye": dict(s0=0.8, s1=2.05, y0=11.55, y1=12.8, inset=0.15, patch=1.0),     # the AI sheet's (the user)
        "bristles": dict(s=2.42, y=11.4, count=3, length=0.75, thick=0.12, pitch=-60.0, spread=24.0, fan=0.0),
        "hip": (0.95, 5.0, 7.45),
        "thigh": dict(s0=6.95, s1=8.0, y0=2.35, y1=4.6, hw=0.45),
        "shank": dict(y0=0.3, y1=2.45, half=0.25),
        "toes": dict(mid=1.3, side=1.05, back=0.55, wide=0.3, tall=0.25, splay=28.0),
    },
    "ai": {
        "trunk": [(2.6, 6.0, 8.2, 1.6), (3.4, 4.8, 8.6, 2.3), (4.4, 4.1, 9.3, 2.8), (5.6, 3.8, 10.2, 3.0),
                  (7.2, 3.6, 10.55, 3.0), (8.8, 3.5, 10.45, 3.0), (10.2, 3.45, 10.1, 2.9), (11.2, 3.4, 9.6, 2.7),
                  (12.0, 3.2, 9.0, 2.4)],
        "cuts": [2.6, 3.1, 3.6, 4.3, 5.2, 6.4, 7.8, 9.2, 10.3, 11.1, 12.0],
        "tail": [(12.0, 3.0, 8.8, 2.4), (13.0, 2.6, 7.7, 1.7), (14.0, 2.2, 6.6, 1.15), (15.04, 2.0, 5.4, 0.7)],
        "tail_cuts": [12.0, 12.8, 13.6, 14.35, 15.04], "round": 2.4, "tail_step": 0.75,
        "wing": dict(s0=4.5, s1=10.5, y0=5.5, y1=9.5, x0=2.75, x1=3.5, roll=-8.0,
                     tip=dict(s0=10.0, s1=13.0, y0=5.0, y1=8.5, x0=2.4, x1=3.1, pitch=-10.0)),
        "neck_lower": [dict(s0=2.45, s1=4.05, y0=7.4, y1=10.8, hw=1.05)],
        "neck_upper": dict(s0=2.55, s1=3.95, y0=10.6, y1=11.5, hw=0.9),
        "head": dict(s0=1.15, s1=3.85, y0=11.2, y1=13.3, hw=1.1, cut=0.5),
        "beak": dict(s0=0.25, s1=1.2, y0=11.9, y1=12.65, hw=0.57, tip_s=0.45, tip_y0=11.5, tip_y1=12.3, tip_hw=0.45,
                     jaw_s0=0.45, jaw_y0=11.6, jaw_y1=11.9, jaw_hw=0.45),
        "cere": None,
        "casque": [dict(s0=2.0, s1=3.7, y0=13.3, y1=14.3, hw=0.55, pitch=-14.0),
                   dict(s0=2.5, s1=3.4, y0=14.3, y1=14.85, hw=0.42), dict(s0=2.75, s1=3.3, y0=14.85, y1=15.3, hw=0.3)],
        "wattle": dict(s0=1.6, s1=2.4, y0=10.45, y1=11.6, x0=0.15, x1=0.7, roll=0.0, hang="chin"),
        "eye": dict(s0=1.6, s1=3.1, y0=11.85, y1=13.35, inset=0.15, patch=1.0),
        "bristles": dict(s=3.6, y=12.45, count=5, length=1.8, thick=0.12, pitch=0.0, spread=0.0, fan=1.0),
        "hip": (0.85, 4.8, 8.45),
        "thigh": dict(s0=7.3, s1=9.25, y0=2.5, y1=4.5, hw=0.55),
        "shank": dict(y0=0.45, y1=2.6, half=0.45),
        "toes": dict(mid=3.4, side=2.6, back=0.9, wide=0.5, tall=0.5, splay=22.0),
    },
}


def scaled(v, k, key=None):
    """The shape numbers times k (angles, counts and flags left as they are)."""
    if key in UNSCALED:
        return v
    if isinstance(v, dict):
        return {kk: scaled(vv, k, kk) for kk, vv in v.items()}
    if isinstance(v, (list, tuple)):
        return type(v)(scaled(x, k, key) for x in v)
    if isinstance(v, (int, float)) and not isinstance(v, bool):
        return v * k
    return v


def model(look=None):
    global LENGTH
    look = look or WORKSHOP_LOOK
    LENGTH = BASE_LENGTH * SIZE[look]
    S = scaled(SHAPES[look], SIZE[look])

    # --- the trunk and the tail ---------------------------------------------------------------------------------------
    body, tail = [], []
    trunk_end = pixel_body(body, S["trunk"][0][0], S["trunk"][-1][0], S["trunk"], "plume", round_=S["round"])
    pixel_body(tail, trunk_end, LENGTH, S["tail"], "tail", round_=2.4, step=S["tail_step"])

    # --- the folded wings: a slab over each side from the shoulder back, the flight feathers lower toward the tail -------
    W = S["wing"]
    wing, tip = {}, {}
    both(wing, box(W["x0"], W["x1"], W["y0"], W["y1"], W["s0"], W["s1"], "wing", (0, 0, W["roll"]),
                   (W["x0"], W["y1"], W["s0"])))
    T = W["tip"]
    both(tip, box(T["x0"], T["x1"], T["y0"], T["y1"], T["s0"], T["s1"], "primaries", (T["pitch"], 0, W["roll"]),
                  (T["x0"], T["y1"], T["s0"])))
    shoulder = (W["x0"], W["y1"] - 0.5, W["s0"] + 0.4)
    elbow = (T["x0"], T["y1"] - 0.5, T["s0"] + 0.3)

    # --- the neck: the feathered lower neck flowing into the breast, the bare upper neck --------------------------------
    neck_lower = []
    for n in S["neck_lower"]:
        section(neck_lower, n["s0"], n["s1"], n["y0"], n["y1"], n["hw"], "neck", columns=(0.6,), round_=2.4, nudge=0.07)
    nu = S["neck_upper"]
    neck_upper = []
    section(neck_upper, nu["s0"], nu["s1"], nu["y0"], nu["y1"], nu["hw"], "skin", columns=(0.6,), round_=2.4,
            nudge=-0.04)

    # --- the head: a rounded box, the bare face; the horn, the beak, the red skin, the wattles, the eyes, the nape ------
    H = S["head"]
    head, c = [], H["cut"]
    head.append(box(-(H["hw"] - c), H["hw"] - c, H["y0"], H["y1"], H["s0"], H["s1"], "face"))
    for a, e in ((H["hw"] - c, H["hw"]), (-H["hw"], -(H["hw"] - c))):
        head.append(box(a, e, H["y0"] + c * 0.5, H["y1"] - c, H["s0"] + c * 0.5, H["s1"] - c * 0.5, "face"))
    B = S["beak"]
    head.append(box(-B["hw"], B["hw"], B["y0"], B["y1"], B["tip_s"], B["s1"], "beak"))
    head.append(box(-B["tip_hw"], B["tip_hw"], B["tip_y0"], B["tip_y1"], 0.0, B["tip_s"], "beak_tip"))
    if S["cere"]:
        C = S["cere"]
        head.append(box(-C["hw"], C["hw"], C["y0"], C["y1"], C["s0"], C["s1"], "cere"))
    k0 = S["casque"][0]                               # the horn's pieces lean back together, about its base
    lean_about = (0.0, k0["y0"], (k0["s0"] + k0["s1"]) / 2)
    for k in S["casque"]:
        head.append(box(-k["hw"], k["hw"], k["y0"], k["y1"], k["s0"], k["s1"], "casque", (k0["pitch"], 0, 0),
                        lean_about))
    eyes = {}
    E = S["eye"]
    hw = H["hw"]
    both(eyes, box(hw - E["inset"], hw + 0.05, E["y0"], E["y1"], E["s0"], E["s1"], "eye"))
    for side in ("left", "right"):
        for e in eyes[side]:
            e["_mid"] = ((E["y0"] + E["y1"]) / 2, z_of((E["s0"] + E["s1"]) / 2))
            e["_patch"] = E["patch"]
    head += eyes["left"] + eyes["right"]

    jaw = [box(-B["jaw_hw"], B["jaw_hw"], B["jaw_y0"], B["jaw_y1"], B["jaw_s0"], B["s1"], "beak")]

    Wt = S["wattle"]
    wattles = {}
    both(wattles, box(Wt["x0"], Wt["x1"], Wt["y0"], Wt["y1"], Wt["s0"], Wt["s1"], "wattle", (0, 0, Wt["roll"]),
                      (Wt["x0"], Wt["y1"], (Wt["s0"] + Wt["s1"]) / 2)))
    wattle_at = (Wt["x0"], Wt["y1"], (Wt["s0"] + Wt["s1"]) / 2)

    # the feathers on the nape: the photo's few short hairs lying back; the AI sheet's fan of spikes
    Br = S["bristles"]
    if Br["fan"]:                                    # spikes back and out from behind the eyes, fanned up and down
        bristles = {}
        made = []
        for i in range(Br["count"]):
            f = i / max(1, Br["count"] - 1) - 0.5                      # -0.5 (lowest) .. 0.5 (highest)
            y = Br["y"] - 0.9 + i * 1.8 / max(1, Br["count"] - 1)
            long_ = Br["length"] * (0.8 + 0.2 * math.cos(f * math.pi))
            made.append(box(0.3, 0.3 + Br["thick"], y, y + Br["thick"], Br["s"], Br["s"] + long_, "bristle",
                            (f * 70.0, 35.0 + abs(f) * 25.0, 0), (0.3, y, Br["s"])))
        both(bristles, *made)
        head += bristles["left"] + bristles["right"]
    else:                                            # a few hairs up from the nape's middle, lying back
        for i in range(Br["count"]):
            f = i / max(1, Br["count"] - 1) - 0.5
            x = f * 0.45 - Br["thick"] / 2
            head.append(box(x, x + Br["thick"], Br["y"], Br["y"] + Br["length"] * (1 - 0.3 * abs(f)),
                            Br["s"] - Br["thick"] / 2, Br["s"] + Br["thick"] / 2, "bristle",
                            (Br["pitch"] + abs(f) * 12.0, 0, -f * Br["spread"]), (x, Br["y"], Br["s"])))

    # --- the legs: the feathered thigh down to the ankle, the bare shank, three toes forward and one back ---------------
    hx, hy, hs = S["hip"]
    Th, Sh, To = S["thigh"], S["shank"], S["toes"]
    ankle = (hx, Sh["y1"], hs)
    foot_at = (hx, Sh["y0"], hs)
    thigh, shank, foot = {}, {}, {}
    both(thigh, box(hx - Th["hw"], hx + Th["hw"], Th["y0"], Th["y1"], Th["s0"], Th["s1"], "thigh"))
    both(shank, box(hx - Sh["half"], hx + Sh["half"], Sh["y0"], Sh["y1"] + 0.1, hs - Sh["half"], hs + Sh["half"],
                    "shank"))
    w, t = To["wide"] / 2, To["tall"]
    # (each a hair off the others' heights where they cross at the foot, so no two faces lie in one plane)
    toes = [box(hx - w, hx + w, 0.0, t, hs - To["mid"], hs, "toe"),
            box(hx - w, hx + w, 0.02, t - 0.03, hs - To["side"], hs, "toe", (0, To["splay"], 0), (hx, 0.0, hs)),
            box(hx - w, hx + w, 0.03, t - 0.05, hs - To["side"], hs, "toe", (0, -To["splay"], 0), (hx, 0.0, hs)),
            box(hx - w * 0.8, hx + w * 0.8, 0.01, t * 0.8, hs, hs + To["back"], "toe"),
            box(hx - Sh["half"] - 0.05, hx + Sh["half"] + 0.05, 0.04, Sh["y0"] + 0.07, hs - Sh["half"] - 0.05,
                hs + Sh["half"] + 0.05, "shank")]                           # the foot's pad under the shank
    both(foot, *toes)

    def at(p, s=1):
        return [s * p[0], p[1], z_of(p[2])]

    def side_bones(side, s):
        return [
            {"name": f"wing_{side}", "parent": "body", "pivot": at(shoulder, s), "cubes": wing[side]},
            {"name": f"wing_{side}_tip", "parent": f"wing_{side}", "pivot": at(elbow, s), "cubes": tip[side]},
            {"name": f"wattle_{side}", "parent": "head", "pivot": at(wattle_at, s), "cubes": wattles[side]},
            {"name": f"thigh_{side}", "parent": "body", "pivot": at((hx, hy, hs), s), "cubes": thigh[side]},
            {"name": f"shank_{side}", "parent": f"thigh_{side}", "pivot": at(ankle, s), "cubes": shank[side]},
            {"name": f"foot_{side}", "parent": f"shank_{side}", "pivot": at(foot_at, s), "cubes": foot[side]},
        ]
    nl, n0 = S["neck_lower"][0], S["neck_upper"]
    return [
        {"name": "root", "pivot": [0, 0, 0], "cubes": []},
        {"name": "body", "parent": "root", "pivot": at((0.0, hy + 1.0, hs)), "cubes": body},
        {"name": "tail", "parent": "body", "pivot": at((0.0, (S["tail"][0][1] + S["tail"][0][2]) / 2,
                                                         S["tail"][0][0])), "cubes": tail},
        {"name": "neck_lower", "parent": "body", "pivot": at((0.0, nl["y0"] + 1.0, (nl["s0"] + nl["s1"]) / 2)),
         "cubes": neck_lower},
        {"name": "neck_upper", "parent": "neck_lower", "pivot": at((0.0, n0["y0"], (n0["s0"] + n0["s1"]) / 2)),
         "cubes": neck_upper},
        {"name": "head", "parent": "neck_upper", "pivot": at((0.0, H["y0"], (H["s0"] + H["s1"]) / 2)), "cubes": head},
        {"name": "jaw", "parent": "head", "pivot": at((0.0, B["jaw_y1"], B["s1"])), "cubes": jaw},
        *side_bones("left", 1), *side_bones("right", -1),
    ]


# --- paint (a first paint, both looks) -------------------------------------------------------------------------------
def blend(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(p + (q - p) * t for p, q in zip(a, b))


def grain(col, x, y, z, k=0.06, seed=0):
    h = hash3(math.floor(x * 2 + 0.01) + seed, math.floor(y * 2 + 0.01) + 7 * seed, math.floor(z * 2 + 0.01) + 3)
    f = 1 + k * (2 * h - 1)
    return tuple(min(255, v * f) for v in col)


_BOX = [None]


def texel_axes(face, x, y, z):
    """The texture pixel's two counts across the face it is on (the box's own, unturned coordinates), offset by where
    the box starts on the bird pixel grid, so a pattern runs on from box to box: exact, one count a texture pixel
    (counting from the model's coordinates instead put two pixels in one count on a turned or odd-sized box)."""
    c = _BOX[0]
    (ox, oy, oz), (sx, sy, sz) = c["origin"], c["size"]

    def idx(p, o, size):
        n = max(1, round(size * TEXELS))
        k = int((p - o) / size * n) if size > 0 else 0
        return min(n - 1, max(0, k)) + round(o * TEXELS)
    if face in ("east", "west"):
        return idx(z, oz, sz), idx(y, oy, sy)
    if face in ("up", "down"):
        return idx(x, ox, sx), idx(z, oz, sz)
    return idx(x, ox, sx), idx(y, oy, sy)


def spot(face, x, y, z, cell=3, seed=0):
    """A polka dot: one pixel in each cell of cell x cell pixels, at a fixed scattered place in the cell's first two
    rows and columns, so two dots never touch."""
    u, v = texel_axes(face, x, y, z)
    cu, cv = u // cell, v // cell
    h = hash3(cu + 31 * seed, cv + 17, 5 + seed)
    ou, ov = int(h * 4) % 2, int(h * 8) % 2
    if cell > 3:
        ou, ov = int(h * 16) % (cell - 1), int(h * 64) % (cell - 1)
    return (u - cu * cell, v - cv * cell) == (ou, ov)


PHOTO = {
    "back": (70, 74, 86), "side": (56, 59, 70), "belly": (42, 44, 53),
    "dot": (214, 220, 232), "dot_dim": (150, 156, 170), "streak": (172, 178, 192),
    "bar_pale": (104, 106, 116), "bar_dark": (56, 58, 66),
    "blue": (58, 122, 206), "blue_dark": (38, 66, 118), "blue_pale": (112, 164, 222), "eye_skin": (30, 40, 62),
    "crown": (118, 66, 48),
    "horn_base": (170, 100, 52), "horn_tip": (226, 208, 164),
    "beak": (212, 194, 156), "beak_tip": (160, 140, 108),
    "red": (196, 46, 44), "red_dark": (148, 30, 32),
    "eye": (26, 18, 14), "white": (226, 236, 246),
    "bristle": (30, 30, 34),
    "leg": (64, 66, 74), "leg_dark": (50, 52, 58),
}
AI = {
    "back": (88, 72, 92), "side": (72, 58, 76), "belly": (54, 43, 57),
    "dot": (236, 232, 226), "dot_dim": (196, 190, 186), "edge": (40, 32, 44),
    "neck": (100, 84, 104), "neck_dark": (78, 64, 82),
    "blue": (84, 138, 214), "blue_pale": (130, 178, 232), "blue_dark": (60, 104, 180),
    "white": (226, 236, 246),
    "horn_base": (178, 110, 48), "horn_tip": (236, 196, 104),
    "beak": (222, 72, 52), "beak_tip": (172, 46, 36),
    "red": (204, 42, 40), "red_dark": (160, 28, 30),
    "eye": (16, 16, 22),
    "bristle": (40, 40, 46),
    "leg": (124, 102, 90), "leg_dark": (98, 80, 70),
}


def plumage(P, c, face, x, y, z, look):
    """The spotted body, wings, tail and thigh: slate (purple-black on the AI sheet), lighter on the back, darker
    underneath, a white dot in every cell; the wing's lower edge in rows of white streaks (the photo's flight
    feathers); the AI sheet's wings in layered rows."""
    part = c["_part"]
    yu = y / SIZE[look]
    if face == "up":
        base = P["back"]
    elif face == "down":
        base = P["belly"]
    else:
        base = blend(P["side"], P["back"], (yu - 7.0) / 3.0) if yu > 7.0 else blend(P["side"], P["belly"], (6.0 - yu) / 2.0)
    base = grain(base, x, y, z, 0.07)
    u, v = texel_axes(face, x, y, z)
    if look == "photo" and part in ("wing", "primaries") and face in ("east", "west"):
        lo = c["origin"][1]
        if y < lo + (1.0 if part == "wing" else 1.6):                 # the flight feathers: rows of short streaks
            if v % 2 == 0 and (u + v // 2) % 4 < 2:
                return grain(P["streak"], x, y, z, 0.05)
            return base
    if look == "ai" and part in ("wing", "primaries", "tail") and face in ("east", "west"):
        if v % 4 == 0:                                                # the sheet's layered feather rows
            return grain(P["edge"], x, y, z, 0.05)
    dotted = speckle(face, x, y, z) if look == "photo" else spot(face, x, y, z, cell=3, seed=1 if part == "tail" else 0)
    if dotted:
        return grain(P["dot_dim"] if face == "down" else P["dot"], x, y, z, 0.04)
    return base


def speckle(face, x, y, z, seed=0):
    """The photo's dense small dots: every other pixel in every other row, the rows staggered, a few left out."""
    u, v = texel_axes(face, x, y, z)
    if v % 2 or (u + (v // 2) % 2) % 2:
        return False
    return hash3(u + 7 * seed, v, 11) > 0.12


def colour_for(look):
    P = PHOTO if look == "photo" else AI

    def colour(c, face, x, y, z):
        _BOX[0] = c
        part = c["_part"]
        k = SIZE[look]
        s = (z + LENGTH / 2) / k                                      # where along and how high on the bird at size 1
        yu = y / k
        if part in ("plume", "wing", "primaries", "tail", "thigh"):
            return plumage(P, c, face, x, y, z, look)
        if part == "neck":
            if look == "photo":                                       # finely barred grey, no dots
                u, v = texel_axes(face, x, y, z)
                return grain(P["bar_pale"] if v % 2 == 0 else P["bar_dark"], x, y, z, 0.08)
            return grain(P["neck_dark"] if face in ("south", "up") else P["neck"], x, y, z, 0.07)
        if part in ("skin", "face"):
            if look == "photo":
                if face == "up" and part == "face":
                    return grain(P["crown"], x, y, z, 0.08)
                if face == "south" or (face in ("east", "west") and s > 2.2):
                    return grain(P["blue_dark"], x, y, z, 0.08)        # the dark nape
                if part == "face" and (face == "north" or (face in ("east", "west") and s < 0.95)) and yu < 12.35:
                    return grain(P["red"], x, y, z, 0.05)             # the red skin at the beak's base, down to the gape
                u, v = texel_axes(face, x, y, z)
                h = hash3(u, v + 3, 1)
                return grain(P["blue_pale"] if h > 0.82 else P["blue"], x, y, z, 0.06)
            u, v = texel_axes(face, x, y, z)                           # the AI sheet's chequered blues
            if face == "up" and part == "face":
                return grain(P["blue_dark"], x, y, z, 0.05)
            return P["blue_pale"] if (u + v) % 2 == 0 and hash3(u, v, 3) > 0.35 else P["blue"]
        if part == "casque":
            t = (yu - 12.8) / 1.3 if look == "photo" else (yu - 13.2) / 1.85
            return grain(blend(P["horn_base"], P["horn_tip"], t), x, y, z, 0.06)
        if part == "beak":
            return grain(P["beak"], x, y, z, 0.04)
        if part == "beak_tip":
            return grain(P["beak_tip"] if s < 0.12 or face == "down" else P["beak"], x, y, z, 0.04)
        if part == "cere":
            return grain(P["red"], x, y, z, 0.05)
        if part == "wattle":
            return grain(P["red_dark"] if y < c["origin"][1] + 0.3 else P["red"], x, y, z, 0.05)
        if part == "eye":
            if not c["_patch"]:
                return P["eye"]
            my, mz = c["_mid"]                                         # the AI sheet's pale ring round a black eye
            if abs(y - my) < 0.26 and abs(z - mz) < 0.26:
                return P["eye"]
            return P["white"]
        if part == "bristle":
            return P["bristle"]
        if part in ("shank", "toe"):
            u, v = texel_axes(face, x, y, z)                           # scaled: darker every other row
            return grain(P["leg_dark"] if v % 2 else P["leg"], x, y, z, 0.05)
        return (255, 0, 255)
    return colour


WORKSHOP_SHAPE = []
WORKSHOP_PARTS = {"head": ["neck_upper", "head", "jaw", "wattle_left", "wattle_right"],
                  "neck": ["neck_lower"], "body": ["body"], "tail": ["tail"],
                  "wings": ["wing_left", "wing_left_tip", "wing_right", "wing_right_tip"],
                  "legs": [f"{p}_{s}" for p in ("thigh", "shank", "foot") for s in ("left", "right")]}


def workshop_look():
    bones, rows, w, h = paint_faces(model(WORKSHOP_LOOK), TEXELS, colour_for(WORKSHOP_LOOK))
    return bones, png(rows), w, h


if __name__ == "__main__":
    for look in SHAPES:
        bones = model(look)
        n = sum(len(b["cubes"]) for b in bones)
        clashes = face_clashes(bones)
        print(f"{look}: {len(bones)} bones, {n} boxes (budget 150), face clashes: {len(clashes)}")
        for cl in clashes[:8]:
            print("   ", cl)
