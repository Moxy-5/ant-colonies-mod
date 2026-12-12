"""The honey badger's climbing clips (docs/plans/honey-badger-hive-raid.md, step 2, as ready-made clips; the user,
2026-12-11: "yes simpler clips and show me in the viewer of the full animations").

    python tools/badger_clips.py [out.html]      makes every clip on its standard shape, checks each tick, lays them
                                                  end to end into the whole climb, and builds the page "The Badger's
                                                  Climbing Clips" (references/badger_clips.html by default)
    python tools/badger_clips.py --beside [out.html]   the same clips twice, side by side: his back still, as they were
                                                  made, and with the life in it ("The Badger's Back Comes Alive",
                                                  references/badger_life.html)
    (--jobs=n: the ticks checked by n processes at once)

Each move is made once, on a standard shape, from step 1's approved key poses, and kept as a clip: per tick his bones'
turns, his body's place and turn in the shape's own frame, and each paw (holding or not, its wrist, its turn, the
wood's way out under it). The game will lay them end to end along a tree's way, as the page's whole climb does: up a
straight face, over the edge where a limb leaves it, along the limb, and back. The clips:

  stand_to_rear  from standing at the foot, nose to the bark: rears back, hops in to the trunk, steps his hind feet
                 in and slides his front paws up the bark into the rear
  trunk_start    reared, then both hind feet hop up onto the bark and the hitch begins          (the face's foot)
  trunk_up       the hitch up a flat face: front paws reach in turn, hind feet together, push    (a loop)
  haul           over the edge onto the limb: a chain of key poses, each fitted on the edge and checked
  limb_up        a careful walk up the limb, one paw at a time                                   (a loop)
  limb_back      the walk played backward: backing down the limb, facing up it                   (a loop)
  haul_down      the haul played backward: backing off the limb, hind feet first over the edge
  trunk_turn     from the haul's first pose into the hitch down, one paw at a time
  trunk_down     tail first down the face, hind feet one after the other                         (a loop)
  hop_off        low on the bark the front paws let go, he pushes off, falls with his paws hanging loose and lands
                 standing, each paw planted as he touches down

The standard shapes are plain wood (boxes, not quarter blocks): a trunk two blocks square, its west face flat bark, and
a limb three quarters of a block wide leaving its top edge at 30 degrees (the surveyed limbs slope 22 to 37 degrees and
are 2 to 9 quarters wide, mostly 3 or 4). A shape's frame: on the wood under his middle, head along it (up a face, up
the limb), back out of it.

The clips are made with the climb's own gaits (tools/badger_climb.py: the hitch from climb_reach and climb_gather, the
walk from limb_walk), and the haul and the other joins as chains of key poses (Chain): each key a whole pose fitted
till every check passes (tools/badger_pose_fit.py's way: the body's place and turn, the spine, the moving paws' spots
nudged a little at a time), the paws that do not move pinned to their holds; between two keys his body eases from one
to the other while the moving paws swing one at a time. Every tick of every clip is checked with step 1's checks plus a
swinging paw in the wood and a holding paw sliding, on the shape and again where it is laid.

Made that way, his paws climb and his back lies still. The life is put in after (tools/badger_life.py): his shoulders
and hips turning with his paws, his back rounding in the hitch, his head steady, his tail trailing.
"""
import copy
import json
import math
import random
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))
import badger_climb as C  # noqa: E402
from badger_climb import (P, PX, LEGS, UP, TIMING, lerp, lerpv, mix, slerp, smoothstep, vadd, vsub, sc, dot, unit,  # noqa: E402
                          cross, mat_mul, mat_vec, transpose, euler, vlen)

OUT = ROOT / "references" / "badger_clips.html"
TAGS = ("fl", "fr", "hl", "hr")
STANDARD = {"height": 6.0, "angle": 30.0, "width": 0.75, "thick": 0.75, "length": 6.0}   # my picks (see the top)


# --- the standard shapes: plain wood ----------------------------------------------------------------------------------
class Shapes(P.Tree):
    """Wood made of boxes (each a middle, three axes and half sizes, in blocks) and the ground under y 0, answering the
    questions the climb asks of a surveyed tree (solid, cast, depth, height, wood)."""

    def __init__(self, boxes, kind):
        self.boxes = [(list(c), [unit(a) for a in ax], list(h)) for c, ax, h in boxes]
        self.t = {"kind": kind, "stage": "none", "facing": "north", "comb": [0, -9, 0, 0, -9, 0], "cells": [],
                  "roomy": {"path": [[0.0, 0.0, 0.0], [0.0, 0.0, 0.0]]}}
        self.cells, self.combs, self.cache = {}, [], {}

    def box_at(self, p):
        for c, ax, h in self.boxes:
            d = vsub(p, c)
            if all(abs(dot(d, a)) < hh for a, hh in zip(ax, h)):
                return c, ax, h
        return None

    def solid(self, p, comb=False):
        return "wood" if p[1] < 0.0 or self.box_at(p) else None

    def wood(self, qx, qy, qz):
        return bool(self.solid([(qx + 0.5) / 4, (qy + 0.5) / 4, (qz + 0.5) / 4]))

    def normal(self, b):
        """The way out of the wood at a point just inside it: the nearest face of its box (up out of the ground)."""
        box = self.box_at(b)
        if not box:
            return [0.0, 1.0, 0.0]
        c, ax, h = box
        d = vsub(b, c)
        loc = [dot(d, a) for a in ax]
        i = min(range(3), key=lambda k: h[k] - abs(loc[k]))
        return sc(ax[i], 1.0 if loc[i] > 0 else -1.0)

    def cast(self, p, d, reach, comb=False):
        d = unit(d)
        step = 1.0 / 128
        if self.solid(p):
            return None
        for i in range(1, int(reach / step) + 2):
            b = vadd(p, sc(d, i * step))
            if not self.solid(b):
                continue
            a = vadd(p, sc(d, (i - 1) * step))
            for _ in range(14):
                mid = sc(vadd(a, b), 0.5)
                if self.solid(mid):
                    b = mid
                else:
                    a = mid
            return {"at": a, "normal": self.normal(b), "what": "wood"}
        return None

    def page_boxes(self):
        return [[[round(v, 4) for v in c], [[round(v, 5) for v in a] for a in ax], [round(2 * v, 4) for v in h]]
                for c, ax, h in self.boxes]


def standard(height=None, limb=True, length=None):
    """The standard tree: the trunk (x -1 to 1, z -1 to 1, height blocks), and the limb leaving its west top edge
    (x -1, y height) at STANDARD's angle toward +x, its top face starting on that edge (length: its own, if not
    STANDARD's)."""
    s = dict(STANDARD, **({"length": length} if length else {}))
    h = s["height"] if height is None else height
    boxes = [([0.0, h / 2, 0.0], [[1, 0, 0], [0, 1, 0], [0, 0, 1]], [1.0, h / 2, 1.0])]
    if limb:
        a = math.radians(s["angle"])
        d, n = [math.cos(a), math.sin(a), 0.0], [-math.sin(a), math.cos(a), 0.0]
        mid = vadd(vadd([-1.0, h, 0.0], sc(d, s["length"] / 2)), sc(n, -s["thick"] / 2))
        boxes.append((mid, [d, n, [0, 0, 1]], [s["length"] / 2, s["thick"] / 2, s["width"] / 2]))
    return Shapes(boxes, "the standard tree")


def edge(h):
    """The standard tree's edge and the limb's way along its top: (the edge point, the limb's way, its back)."""
    a = math.radians(STANDARD["angle"])
    return [-1.0, h, 0.0], [math.cos(a), math.sin(a), 0.0], [-math.sin(a), math.cos(a), 0.0]


def face_frame(y):
    """The west face's frame at height y: on the bark under his middle, head up, back out (west)."""
    return P.frame([-1.0, y, 0.0], UP, [-1.0, 0.0, 0.0])


def limb_frame(h, s):
    """The limb's frame s blocks along its top from the edge: on the wood, head up the limb, back out of its top."""
    e, d, n = edge(h)
    return P.frame(vadd(e, sc(d, s)), d, n)


def face_rail(tree, gaits, y0, y1):
    """A rail straight up the west face from y0 to y1 (blocks), on the bark under his middle."""
    n = [-1.0, 0.0, 0.0]
    pts = [([-1.0, y0 + k * 0.25, 0.0], n) for k in range(int(round((y1 - y0) / 0.25)) + 1)]
    return C.Rail(tree, pts, lead=0, tube=gaits.tube)


def limb_rail(tree, gaits, h, s0, s1):
    """A rail straight up the limb's top from s0 to s1 blocks past the edge."""
    e, d, n = edge(h)
    pts = [(vadd(e, sc(d, s0 + k * 0.25)), n) for k in range(int(round((s1 - s0) / 0.25)) + 1)]
    return C.Rail(tree, pts, lead=0, tube=gaits.tube)


# --- a run of ticks in the world --------------------------------------------------------------------------------------
def leg_bones():
    return {b for tag in TAGS for b in LEGS[tag]}


def from_climb(cl, ticks):
    """A climb's ticks as world ticks: frame, pose, paws (wrist, turn, normal, holding), checks, what he does."""
    out = []
    for tk in ticks:
        out.append({"frame": tk["frame"], "pose": tk["pose"], "rows": tk["rows"], "what": C.doing(cl, tk["tick"]),
                    "paws": {t: {"wrist": list(p["wrist"]), "R": [list(r) for r in p["R"]], "n": list(p["n"]),
                                 "holds": bool(p["holds"])} for t, p in tk["paws"].items()},
                    "poles": {t: list(cl.pole(t, tk["tick"])) for t in TAGS}, "s": tk["s"]})
    return out


def check_tick(tree, badger, fr, pose, paws, last, air=False):
    """Step 1's checks on a tick (each holding paw on the wood along its normal), plus a swinging paw in the wood and a
    holding paw sliding (last: each paw's place and holding the tick before; updated)."""
    rig = badger.rig
    grips = {}
    for tag, p in paws.items():   # the reach check: the paw where it was asked to be (its leg long enough)
        wm = fr.model(p["wrist"]) if p.get("asked", True) else rig.bone_world(pose, LEGS[tag][2])[0]
        g = {"holds": "wood" if p["holds"] else None, "wrist": wm, "R": None}
        if p["holds"]:
            g.update(hit={"what": "wood"}, n=p["n"])
        grips[tag] = g
    made = {"pose": pose, "grips": grips, "chunk": None}
    spec = {"frame": fr, "push": not paws["hl"]["holds"] and not paws["hr"]["holds"]}
    rows = [r for r in P.check(spec, made, tree, badger) if not (air and r["what"] == "paws holding")]
    for tag, p in paws.items():
        paw = LEGS[tag][2]
        pts = [fr.world(q) for q, k in badger.points(pose, paw)]
        if not p["holds"]:
            d = max(tree.depth(q) for q in pts)
            rows.append({"what": "swinging paw in the wood", "paw": tag, "value": round(d, 2), "line": "0.3 px",
                         "ok": d <= 0.3})
        got = fr.world(rig.bone_world(pose, paw)[0])
        prev = last.get(tag)
        if prev and prev[1] and p["holds"]:
            sl = vlen(vsub(got, prev[0])) / PX
            rows.append({"what": "slides", "paw": tag, "value": round(sl, 2), "line": "0.15 px a tick", "ok": sl <= 0.15})
        last[tag] = (got, p["holds"])
    return rows


# --- clips: ticks kept in a shape's own frame -------------------------------------------------------------------------
def to_rel(S, p):
    return mat_vec(S.mt, vsub(p, S.at))


def to_world(S, p):
    return vadd(S.at, mat_vec(S.m, p))


def bake(name, ticks, S, loop=False, advance=None, about=""):
    """World ticks as a clip in shape frame S: each tick's frame (place, turn), bones, paws; advance: the shape frame
    of the next loop, in S's terms (place, turn)."""
    out = []
    for tk in ticks:
        out.append({"at": to_rel(S, tk["frame"].at), "m": mat_mul(S.mt, tk["frame"].m), "pose": copy.deepcopy(tk["pose"]),
                    "what": tk.get("what", ""), "air": tk.get("air", False),
                    "poles": {t: list(v) for t, v in tk.get("poles", {}).items()},
                    "paws": {t: {"holds": p["holds"], "wrist": to_rel(S, p["wrist"]), "R": mat_mul(S.mt, p["R"]),
                                 "n": mat_vec(S.mt, p["n"]), "loose": p.get("loose", False)}
                             for t, p in tk["paws"].items()}})
    return {"name": name, "loop": loop, "about": about, "ticks": out, "advance": advance}


def frame_after(S, adv):
    """The shape frame one loop on: S moved by advance (place and turn in S's terms)."""
    at, m = adv
    return P.Frame(to_world(S, at), *[list(c) for c in zip(*mat_mul(S.m, m))])


def lay(clip, S, scale=1.0, reverse=False):
    """A clip laid at shape frame S (a loop's stride scaled by scale): world ticks (not yet checked)."""
    ticks = clip["ticks"][::-1] if reverse else clip["ticks"]
    out = []
    adv = clip["advance"][0] if clip.get("advance") else None
    for i, tk in enumerate(ticks):
        at = tk["at"]
        if adv and scale != 1.0:   # a loop stretched along its stride: each tick's place moved by its share of it
            k = (len(ticks) - 1 - i if reverse else i) / len(clip["ticks"])
            at = vadd(at, sc(adv, (scale - 1.0) * k))
        fr = P.Frame(to_world(S, at), *[list(c) for c in zip(*mat_mul(S.m, tk["m"]))])
        paws = {t: {"holds": p["holds"], "wrist": to_world(S, p["wrist"]), "R": mat_mul(S.m, p["R"]),
                    "n": mat_vec(S.m, p["n"]), "loose": p.get("loose", False)} for t, p in tk["paws"].items()}
        out.append({"frame": fr, "pose": tk["pose"], "paws": paws, "what": tk["what"], "clip": clip["name"],
                    "air": tk.get("air", False), "poles": tk.get("poles", {})})
    return out


def steady(ticks, period, start):
    """The first cycle from start on whose pose repeats the cycle before's (within 0.05 degrees): its first tick."""
    for t0 in range(start, len(ticks) - 2 * period, period):
        if max(diff(ticks[t0 + k], ticks[t0 + period + k]) for k in range(period)) < 0.05:
            return t0
    return None


def diff(a, b):
    """How far two ticks' poses are apart: the largest bone turn difference (degrees)."""
    worst = 0.0
    for bone, ch in a["pose"].items():
        r, r2 = ch.get("rotation"), b["pose"].get(bone, {}).get("rotation")
        if r and r2:
            worst = max(worst, max(abs(x - y) for x, y in zip(r, r2)))
    return worst


def setup():
    geo = json.loads((P.model_home() / P.GEO).read_text(encoding="utf-8"))["minecraft:geometry"][0]
    badger = P.Badger(geo["bones"], P.load_rig_class()(geo["bones"]))
    return geo, badger, C.Gaits(badger)


# --- chains of key poses ----------------------------------------------------------------------------------------------
CURL = 25.0        # a swinging paw's claws curled in mid-swing, degrees (as the climb's)
LIFT = 1.5         # a swinging paw's lift off the wood at the middle of its swing, px (at least)
WRIST = (85.0, 45.0, 50.0)   # a swinging paw hangs from its forearm inside these


class Key:
    """A whole pose: his frame; his bones but the legs (spine, tail, face: {bone: channels}); each paw a hold on the
    wood ({wrist, R, n}, world) or free ({free: wrist, R_m: turn}, in his own frame, px); each leg's pole."""

    def __init__(self, frame, bones, paws, poles, what=""):
        self.frame, self.bones, self.paws, self.poles, self.what = frame, bones, paws, poles, what


def key_of(tk, poles):
    """A world tick (from a climb or a laid clip) as a key."""
    legs = leg_bones()
    fr = tk["frame"]
    paws = {}
    for t, p in tk["paws"].items():
        if p["holds"]:
            paws[t] = {"wrist": list(p["wrist"]), "R": p["R"], "n": list(p["n"])}
        else:
            paws[t] = {"free": fr.model(p["wrist"]), "R_m": mat_mul(fr.mt, p["R"])}
    return Key(fr, {b: copy.deepcopy(ch) for b, ch in tk["pose"].items() if b not in legs}, paws, dict(poles),
               tk.get("what", ""))


def mix_bones(a, b, t):
    out = {}
    for bone in set(a) | set(b):
        x, y = a.get(bone, {}), b.get(bone, {})
        ch = {}
        for k in ("rotation", "position"):
            if k in x or k in y:
                ch[k] = lerpv(x.get(k, [0.0, 0.0, 0.0]), y.get(k, [0.0, 0.0, 0.0]), t)
        out[bone] = ch
    return out


def blend_frame(a, b, t):
    return P.Frame(lerpv(a.at, b.at, t), *[list(c) for c in zip(*slerp(a.m, b.m, t))])


def pose_on(badger, fr, bones, paws, poles, swinging=()):
    """His pose: the bones as given, each leg solved to put its paw's wrist where paws has it (world, or free in his
    frame) with its turn; a swinging paw hangs inside WRIST."""
    rig = badger.rig
    pose = copy.deepcopy(bones)
    for tag in TAGS:
        p = paws[tag]
        wm = fr.model(p["wrist"])
        rig.solve_leg_exact(pose, tag, wm, pole=poles[tag])
        P.set_paw(rig, pose, tag, mat_mul(fr.mt, p["R"]))
        if tag in swinging:
            w = pose[LEGS[tag][2]]["rotation"]
            pose[LEGS[tag][2]]["rotation"] = [max(-m, min(m, v)) for v, m in zip(w, WRIST)]
    return pose


def world_paw(p, fr):
    """A key's paw in the world at frame fr: {wrist, R, n} (a free paw's n: his back)."""
    if "free" in p:
        return {"wrist": fr.world(p["free"]), "R": mat_mul(fr.m, p["R_m"]), "n": fr.to_world([0.0, 1.0, 0.0])}
    return p


def swing_path(a, b, u, lift, out):
    """A swinging paw at u (0 lifted, 1 set down) from a to b (world {wrist, n}): a curve leaving a along its wood's
    way out and coming down onto b along its own (so over an edge it goes out and over, never through the corner),
    lifted at least lift blocks, and out round his side along out (blocks at the middle of the swing)."""
    pa, pb, na, nb = a["wrist"], b["wrist"], a["n"], b["n"]
    c = max(lift, 0.45 * vlen(vsub(pb, pa)))
    p1, p2 = vadd(pa, sc(na, c)), vadd(pb, sc(nb, c))
    e = smoothstep(0.0, 1.0, u)
    w = [(1 - e) ** 3, 3 * (1 - e) ** 2 * e, 3 * (1 - e) * e * e, e ** 3]
    p = [w[0] * pa[i] + w[1] * p1[i] + w[2] * p2[i] + w[3] * pb[i] for i in range(3)]
    return vadd(p, sc(out, math.sin(math.pi * u)))


class Chain:
    """Key poses one after another on a shape: between two keys his body eases from one to the next (over the body
    window), each paw that changes hold swings (in its own window, one at a time unless said), the rest stay put.
    run() gives the world ticks, each checked."""

    def __init__(self, tree, badger, start):
        self.tree, self.badger = tree, badger
        self.keys = [start]
        self.segs = []

    def to(self, key, ticks, body=(0.0, 1.0), swings=None, out=None, what="", air=False, lift=None):
        """The next key, reached in ticks: body (start, end) as parts of the segment; swings {paw: (start, end)}
        (default: every paw whose hold changes, one after another); out {paw: px} round his side mid-swing; lift
        {paw: px} off the wood mid-swing (LIFT if not given: a paw slid up the bark with its claws close to it lifts
        less)."""
        a = self.keys[-1]
        moving = [t for t in TAGS if self.changed(a.paws[t], key.paws[t])]
        if swings is None:
            k = len(moving)
            swings = {t: (i / k, (i + 1) / k) for i, t in enumerate(moving)}
        self.keys.append(key)
        self.segs.append({"ticks": ticks, "body": body, "swings": swings, "out": out or {}, "what": what,
                          "air": air, "lift": lift or {}})
        return key

    @staticmethod
    def changed(p, q):
        if ("free" in p) != ("free" in q):
            return True
        if "free" in p:
            return vlen(vsub(p["free"], q["free"])) > 1e-6
        return vlen(vsub(p["wrist"], q["wrist"])) > 1e-6

    def run(self, last=None):
        """Every tick from the first key to the last (the first key's own tick included): frame, pose, paws, checks."""
        tree, badger = self.tree, self.badger
        last = {} if last is None else last
        out = []
        k0 = self.keys[0]
        out.append(self.tick(k0.frame, k0.bones, {t: world_paw(p, k0.frame) for t, p in k0.paws.items()},
                             {t: "free" not in p for t, p in k0.paws.items()}, k0.poles, (), k0.what, last, False))
        for i, sg in enumerate(self.segs):
            a, b = self.keys[i], self.keys[i + 1]
            n = sg["ticks"]
            for j in range(1, n + 1):
                f = j / n
                e = smoothstep(sg["body"][0], sg["body"][1], f) if sg["body"][1] > sg["body"][0] else float(f >= sg["body"][0])
                fr = blend_frame(a.frame, b.frame, e)
                bones = mix_bones(a.bones, b.bones, e)
                poles = {t: mix(a.poles[t], b.poles[t], e) for t in TAGS}
                paws, holds, swinging = {}, {}, []
                for t in TAGS:
                    qa, qb = a.paws[t], b.paws[t]
                    pa, pb = world_paw(qa, fr), world_paw(qb, fr)
                    w = sg["swings"].get(t)
                    if w:   # on whole ticks: a paw is up or down, never 0.02 of a swing
                        w = (round(w[0] * n) / n, round(w[1] * n) / n)
                    if w and w[0] < f < w[1]:   # swinging from its hold in a to its hold in b
                        u = (f - w[0]) / (w[1] - w[0])
                        side = 1.0 if t[1] == "l" else -1.0
                        o = fr.to_world([side * sg["out"].get(t, 0.0) * PX, 0.0, 0.0])
                        wrist = swing_path(pa, pb, u, sg["lift"].get(t, LIFT) * PX, o)
                        R = mat_mul(slerp(pa["R"], pb["R"], smoothstep(0.0, 1.0, u)),
                                    euler([-CURL * math.sin(math.pi * u), 0.0, 0.0]))
                        paws[t] = {"wrist": wrist, "R": R, "n": unit(vadd(pa["n"], pb["n"]))}
                        holds[t] = False
                        swinging.append(t)
                    elif "free" in qa and "free" in qb:   # free in both: carried with him, eased between the two
                        fm = {"free": lerpv(qa["free"], qb["free"], e), "R_m": slerp(qa["R_m"], qb["R_m"], e)}
                        paws[t] = dict(world_paw(fm, fr), loose=True)
                        holds[t] = False
                    else:
                        after = w is not None and f >= w[1]
                        paws[t] = pb if after else pa
                        holds[t] = "free" not in (qb if after else qa)
                        if not holds[t]:   # off the wood, not yet swinging to a hold (or swung free): hanging loose
                            paws[t] = dict(paws[t], loose=True)
                out.append(self.tick(fr, bones, paws, holds, poles, swinging, sg["what"] or b.what, last, sg["air"]))
        return out

    def tick(self, fr, bones, paws, holds, poles, swinging, what, last, air):
        pose = pose_on(self.badger, fr, bones, paws, poles, swinging)
        wp = {t: {"wrist": list(paws[t]["wrist"]), "R": paws[t]["R"], "n": list(paws[t]["n"]), "holds": holds[t]}
              for t in TAGS}
        for t in TAGS:   # a paw hanging loose (no hold, no swing to one): where its leg puts it, nothing to reach
            if paws[t].get("loose"):
                wp[t]["wrist"] = fr.world(self.badger.rig.bone_world(pose, LEGS[t][2])[0])
                wp[t]["loose"] = True
        rows = check_tick(self.tree, self.badger, fr, pose, wp, last, air)
        return {"frame": fr, "pose": pose, "paws": wp, "rows": rows, "what": what, "poles": dict(poles), "air": air}


# --- fitting a key till every check passes ----------------------------------------------------------------------------
def excess(r):
    """How far a failing check is past its line (as tools/badger_pose_fit.py scores them)."""
    import re
    if r["ok"]:
        return 0.0
    w, v = r["what"], r["value"]
    num = lambda s: [float(x) for x in re.findall(r"-?\d+(?:\.\d+)?", str(s))]
    if w == "reach":
        return v - 0.05
    if w in ("elbow", "knee"):
        return max(0.0, num(v)[0] - 150) / 10 + (3.0 if "FORWARD" in v else 0.0)
    if w in ("wrist", "ankle"):
        a, b, c = num(v)
        return (max(0, abs(a) - 90) + max(0, abs(b) - 50) + max(0, abs(c) - 55)) / 10
    if w == "touching":
        return 10.0 if v == "no wood" else v - 0.5
    if w == "pads in":
        return v - 0.1
    if w == "claws in":
        return v - 0.9
    if w == "in himself":
        return 0.5 * v
    if w == "paws holding":
        return 3.0 * (num(r["line"])[0] - v)
    if w in ("body in the wood", "swinging paw in the wood"):
        return v
    return 1.0


def seat(badger, tree, fr, tag, hit, toe_w, splay, hook, lay=None):
    """A paw set on the wood where a cast hit it, its sole on the hit's face (or square to lay: a paw hooked over an
    edge lies across the corner), toes toward toe_w, splayed and hooked (as step 1's grips), lifted till no pad is in
    the wood: its hold {wrist, R, n} in the world, or None where it had to be lifted more than 3 px."""
    n_w = unit(lay) if lay else hit["normal"]
    n_m, toe_m = fr.to_model(n_w), fr.to_model(toe_w)
    side = 1.0 if tag[1] == "l" else -1.0
    R_m = P.paw_turn(n_m, toe_m, splay=side * splay, hook=hook)
    piv = badger.bones[LEGS[tag][2]]["pivot"]
    rel = [(mat_vec(R_m, vsub(q, piv)), k) for q, k in badger.pts[LEGS[tag][2]]]
    lows = [(dot(r, n_m), k) for r, k in rel]
    pad = min(v for v, k in lows if k == "pad")
    claw = min([v for v, k in lows if k == "claw"] + [pad])
    wrist = vadd(fr.model(hit["at"]), sc(n_m, max(-pad, -claw - 0.6)))
    lifted = 0.0
    for _ in range(16):
        ins = [(tree.depth(fr.world(vadd(wrist, r)), n_w), k) for r, k in rel]
        lift = max([d - 0.05 for d, k in ins if k == "pad"] + [d - 0.6 for d, k in ins if k == "claw"] + [0.0])
        if lift <= 0.0:
            break
        wrist = vadd(wrist, sc(n_m, lift + 0.02))
        lifted += lift + 0.02
        if lifted > 3.0:
            return None
    return {"wrist": fr.world(wrist), "R": mat_mul(fr.m, R_m), "n": list(n_w)}


def fit_key(tree, badger, spec, evals=240, scale=0.05, seed=7, say=None):
    """A key fitted till every check passes: spec {frame, bones, poles, pins {paw: hold}, new {paw: {aim (world),
    onto, toe, splay, hook}}, free {paw: {free, R_m}}, move (bones the search may turn), air}. Nudges the frame's place
    and turn, those bones and each new hold's aim a little at a time, keeping what lowers the faults. Returns (key,
    faults left)."""
    rng = random.Random(seed)
    moves = spec.get("move", ("waist", "chest", "hips", "neck", "head"))

    def build(par):
        fr0 = spec["frame"]
        x, y, z = [list(c) for c in zip(*fr0.m)]
        for ang, ax in ((par["rot"][0], [0, 1, 0]), (par["rot"][1], x), (par["rot"][2], z)):
            if ang:
                R = euler_axis(ax, ang)
                x, y, z = mat_vec(R, x), mat_vec(R, y), mat_vec(R, z)
        fr = P.Frame(vadd(fr0.at, par["at"]), x, y, z)
        bones = copy.deepcopy(spec["bones"])
        for b, d in par["bones"].items():
            ch = bones.setdefault(b, {})
            ch["rotation"] = vadd(ch.get("rotation", [0.0, 0.0, 0.0]), d)
        paws = {}
        miss = 0.0
        for t in TAGS:
            if t in spec.get("pins", {}):
                paws[t] = spec["pins"][t]
            elif t in spec.get("new", {}):
                g = spec["new"][t]
                aim = vadd(g["aim"], par["aim"][t])
                onto = unit(g["onto"])
                hit = tree.cast(vadd(aim, sc(onto, -4 * PX)), onto, 0.5)
                h = seat(badger, tree, fr, t, hit, g["toe"], g.get("splay", 0.0), g.get("hook", 0.0),
                         g.get("lay")) if hit else None
                if not h:
                    miss += 10.0
                    h = {"wrist": aim, "R": fr.m, "n": [-v for v in onto]}
                paws[t] = h
            else:
                paws[t] = spec["free"][t]
        key = Key(fr, bones, paws, spec["poles"], spec.get("what", ""))
        wp = {t: world_paw(p, fr) for t, p in paws.items()}
        holds = {t: "free" not in p for t, p in paws.items()}
        pose = pose_on(badger, fr, bones, wp, spec["poles"])
        rows = check_tick(tree, badger, fr, pose, {t: dict(wp[t], holds=holds[t]) for t in TAGS}, {}, spec.get("air"))
        bad = [r for r in rows if not r["ok"]]
        # a small pull back toward the picture, so a clean pose stays near what was asked
        drift = vlen(par["at"]) * 4 + sum(abs(v) for v in par["rot"]) / 60 + sum(
            abs(v) for d in par["bones"].values() for v in d) / 120
        return key, bad, sum(excess(r) for r in bad) + len(bad) + miss, drift

    par = {"at": [0.0, 0.0, 0.0], "rot": [0.0, 0.0, 0.0], "bones": {b: [0.0, 0.0, 0.0] for b in moves},
           "aim": {t: [0.0, 0.0, 0.0] for t in spec.get("new", {})}}
    key, bad, score, drift = build(par)
    best = (score, drift)
    step = scale
    for i in range(evals):
        if best[0] == 0 and i > evals // 3:
            break
        cand = copy.deepcopy(par)
        r = rng.random()
        if r < 0.3:
            cand["at"] = [v + rng.gauss(0, step) for v in cand["at"]]
        elif r < 0.45:
            cand["rot"][rng.randrange(3)] += rng.gauss(0, step * 60)
        elif r < 0.7 and moves:
            b = rng.choice(list(moves))
            cand["bones"][b][rng.randrange(3)] += rng.gauss(0, step * 120)
        elif cand["aim"]:
            t = rng.choice(list(cand["aim"]))
            cand["aim"][t] = [v + rng.gauss(0, step) for v in cand["aim"][t]]
        else:
            continue
        k2, b2, s2, d2 = build(cand)
        if s2 < best[0] - 1e-6 or (s2 == 0 and best[0] == 0 and d2 < best[1] - 1e-6):
            par, key, bad, best = cand, k2, b2, (s2, d2)
            if say:
                say("   %3d  %.2f  %d faults" % (i, s2, len(b2)))
        if i % 60 == 59:
            step *= 0.7
    return key, bad


def euler_axis(axis, deg):
    """A turn of deg degrees about axis (world)."""
    a = math.radians(deg)
    k = unit(axis)
    c, s = math.cos(a), math.sin(a)
    x, y, z = k
    return [[c + x * x * (1 - c), x * y * (1 - c) - z * s, x * z * (1 - c) + y * s],
            [y * x * (1 - c) + z * s, c + y * y * (1 - c), y * z * (1 - c) - x * s],
            [z * x * (1 - c) - y * s, z * y * (1 - c) + x * s, c + z * z * (1 - c)]]


# --- moving keys and ticks between shape frames -----------------------------------------------------------------------
def carried(S_from, S_to):
    """How a world thing at S_from goes to the same place at S_to: (point map, turn map)."""
    M = mat_mul(S_to.m, S_from.mt)
    return (lambda p: vadd(S_to.at, mat_vec(M, vsub(p, S_from.at)))), (lambda m: mat_mul(M, m)), M


def moved_key(key, S_from, S_to):
    pt, tm, M = carried(S_from, S_to)
    fr = P.Frame(pt(key.frame.at), *[list(c) for c in zip(*tm(key.frame.m))])
    paws = {}
    for t, p in key.paws.items():
        paws[t] = dict(p) if "free" in p else {"wrist": pt(p["wrist"]), "R": tm(p["R"]), "n": mat_vec(M, p["n"])}
    return Key(fr, copy.deepcopy(key.bones), paws, dict(key.poles), key.what)


def spine_bones(badger, sp):
    """A key pose's spine, tail and face (step 1's form) as bones."""
    pose = {b: {"rotation": list(r)} for b, r in sp.get("spine", {}).items()}
    for i, r in enumerate(sp.get("tail", ())):
        pose["tail_%d" % (i + 1)] = {"rotation": list(r)}
    if sp.get("face"):
        badger.rig.set_face(pose, **sp["face"])
    return pose


def shifted(fr, d):
    """A frame moved by d (world, blocks), its turn kept."""
    return P.Frame(vadd(fr.at, d), *[list(c) for c in zip(*fr.m)])


def plain(v):
    """A spec, key or frame as plain numbers (for the fitted keys' file and its fingerprints)."""
    if isinstance(v, P.Frame):
        return {"at": plain(v.at), "m": plain(v.m)}
    if isinstance(v, Key):
        return {"frame": plain(v.frame), "bones": plain(v.bones), "paws": plain(v.paws), "poles": plain(v.poles),
                "what": v.what}
    if isinstance(v, dict):
        return {str(k): plain(x) for k, x in v.items()}
    if isinstance(v, (list, tuple)):
        return [plain(x) for x in v]
    if isinstance(v, float):
        return round(v, 6)
    return v


def key_back(d):
    fr = P.Frame(d["frame"]["at"], *[list(c) for c in zip(*d["frame"]["m"])])
    return Key(fr, d["bones"], d["paws"], d["poles"], d.get("what", ""))


# --- making every clip ------------------------------------------------------------------------------------------------
KEYS_FILE = HERE / "badger_clips_keys.json"   # the fitted keys (as step 1 keeps its fitted numbers): refit when a
CACHE = ROOT / "build" / "badger_clips"        # key's ask changes; the climbs' ticks are kept here between runs
UP_LOOP, LIMB_LOOP, DOWN_LOOP = 48, 56, 35      # each loop's first tick in its climb (the steady cycle; the down one
#                                                 starts where its holds lie nearest the haul's first pose)


class Maker:
    """Every clip on the standard tree, each tick checked."""

    def __init__(self, say=print, refit=False):
        import hashlib
        self.say, self.refit = say, refit
        self.geo, self.badger, self.gaits = setup()
        self.tree = standard()
        self.H = STANDARD["height"]
        self.E, self.D, self.N = edge(self.H)
        self.store = json.loads(KEYS_FILE.read_text(encoding="utf-8")) if KEYS_FILE.exists() else {}
        self.hash = lambda v: hashlib.sha1(json.dumps(plain(v), sort_keys=True).encode()).hexdigest()[:16]
        src = (HERE / "badger_climb.py").read_text(encoding="utf-8") + json.dumps(STANDARD)
        self.src = hashlib.sha1(src.encode()).hexdigest()[:16]
        self.climbs = {}
        for which in ("up", "down", "limb"):
            self.climbs[which] = self.climb(which)

    def climb(self, which):
        """The climb up the face, down it, or up the limb on the standard tree: its world ticks (kept in CACHE)."""
        import pickle
        CACHE.mkdir(parents=True, exist_ok=True)
        f = CACHE / ("climb_%s_%s.pkl" % (which, self.src))
        if f.exists():
            return pickle.loads(f.read_bytes())
        self.say("working out the climb %s (a minute or two)" % which)
        tree, gaits = self.tree, self.gaits
        rail = face_rail(tree, gaits, 0.125, self.H - 0.5) if which != "limb" else limb_rail(tree, gaits, self.H, 0.0, 4.5)
        cl = C.Climb(tree, self.badger, rail, gaits, down=which == "down")
        ticks = from_climb(cl, cl.run())
        f.write_bytes(pickle.dumps(ticks))
        return ticks

    def fit(self, name, spec, evals=300):
        """A key fitted from its ask (kept in KEYS_FILE while the ask is the same)."""
        h = self.hash(spec)
        got = self.store.get(name)
        if got and got["ask"] == h and not self.refit:
            return key_back(got["key"])
        self.say("fitting the key %s" % name)
        key, bad = fit_key(self.tree, self.badger, spec, evals=evals)
        for r in bad:
            self.say("   %s: %s %s %s left" % (name, r["what"], r.get("paw") or "", r["value"]))
        self.store[name] = {"ask": h, "key": plain(key), "faults": len(bad)}
        KEYS_FILE.write_text(json.dumps(self.store, indent=1), encoding="utf-8")
        return key_back(self.store[name]["key"])   # as kept (rounded), so the keys after it ask the same each run

    # the loops ---------------------------------------------------------------------------------------------------------
    def loop(self, name, which, t0, period, shape, about):
        ticks = self.climbs[which]
        S0, S1 = shape(ticks[t0]["s"]), shape(ticks[t0 + period]["s"])
        clip = bake(name, ticks[t0:t0 + period], S0, loop=True, about=about,
                    advance=(to_rel(S0, S1.at), mat_mul(S0.mt, S1.m)))
        clip["shape"] = "face" if which != "limb" else "limb"
        clip["S"] = S0
        return clip

    def face_at(self, s):
        return face_frame(0.125 + s)

    def limb_at(self, s):
        return limb_frame(self.H, s)

    # the haul ----------------------------------------------------------------------------------------------------------
    def haul_keys(self):
        """The haul's keys at the standard edge, from the trunk loop's first pose to the limb loop's (each fitted)."""
        if getattr(self, "_haul", None):
            return self._haul
        self._haul = self.make_haul_keys()
        return self._haul

    def make_haul_keys(self):
        b, tree, gaits = self.badger, self.tree, self.gaits
        up, limb = self.climbs["up"], self.climbs["limb"]
        E, D, N = self.E, self.D, self.N
        tk0 = up[UP_LOOP]
        S_up = self.face_at(tk0["s"])
        top = max(tk0["frame"].world(q)[1] for t in ("fl", "fr") for q, k in b.points(tk0["pose"], LEGS[t][2]))
        y0 = self.H - (top - S_up.at[1]) - 0.5 * PX   # the front paws' toes half a pixel under the edge
        k0 = moved_key(key_of(tk0, tk0["poles"]), S_up, face_frame(y0))
        lk = limb[LIMB_LOOP]
        kend = key_of(lk, lk["poles"])
        legs = leg_bones()
        reach = {bn: ch for bn, ch in up[UP_LOOP + 7]["pose"].items() if bn not in legs}    # the hitch pushed up
        arched = {bn: ch for bn, ch in tk0["pose"].items() if bn not in legs}               # the hitch gathered
        over = spine_bones(b, gaits.over_spine)
        top_n = [-v for v in N]
        corner = unit(vadd([-1.0, 0.0, 0.0], N))   # a paw hooked over the edge lies across the corner
        side = lambda t, w: [0, 0, w if t[1] == "l" else -w]
        k = {"k0": k0, "end": kend}
        k["k1"] = self.fit("haul_1", {   # pushed up a stride, the front paws hooked over the edge
            "frame": shifted(k0.frame, [0, 4.4 * PX, 0]), "bones": reach, "poles": k0.poles,
            "pins": {t: k0.paws[t] for t in ("hl", "hr")},
            "new": {t: {"aim": vadd(E, side(t, 0.19)), "onto": sc(corner, -1.0), "lay": corner, "toe": UP, "splay": 8,
                        "hook": 28} for t in ("fl", "fr")}})
        k1 = k["k1"]
        k["k2"] = self.fit("haul_2", {   # the gather: both hind feet up a stride, the back arched
            "frame": k1.frame, "bones": arched, "poles": k0.poles, "pins": {t: k1.paws[t] for t in ("fl", "fr")},
            "new": {t: {"aim": vadd(k1.paws[t]["wrist"], [0, 4.4 * PX, 0]), "onto": [1, 0, 0], "toe": UP, "splay": 30,
                        "hook": 18} for t in ("hl", "hr")}})
        k2 = k["k2"]
        k["k3"] = self.fit("haul_3", {   # the pull-up on the hooked claws: the edge at his chest
            "frame": shifted(k2.frame, [0, 4.4 * PX, 0]), "bones": reach, "poles": k0.poles,
            "pins": {t: (k1.paws[t] if t[0] == "f" else k2.paws[t]) for t in TAGS}, "new": {}})
        k3 = k["k3"]
        k["k4"] = self.fit("haul_4", {   # the front paws onto the top, his chest leaning over the edge
            "frame": k3.frame, "bones": mix_bones(reach, over, 0.6), "poles": k0.poles,
            "pins": {t: k3.paws[t] for t in ("hl", "hr")},
            "new": {t: {"aim": vadd(vadd(E, sc(D, 0.28)), side(t, 0.104)), "onto": top_n, "toe": D, "splay": 6,
                        "hook": 20} for t in ("fl", "fr")}})
        k4 = k["k4"]
        k["k5"] = self.fit("haul_5", {   # the second gather: the hind feet just under the edge
            "frame": k4.frame, "bones": mix_bones(arched, over, 0.6), "poles": k0.poles,
            "pins": {t: k4.paws[t] for t in ("fl", "fr")},
            "new": {t: {"aim": vadd(k4.paws[t]["wrist"], [0, 4.4 * PX, 0]), "onto": [1, 0, 0], "toe": UP, "splay": 22,
                        "hook": 18} for t in ("hl", "hr")}})
        k5 = k["k5"]
        k["k6"] = self.fit("haul_6", {   # the front paws a step on up the limb, his chest tipping onto it
            "frame": blend_frame(k5.frame, kend.frame, 0.35), "bones": mix_bones(over, kend.bones, 0.35),
            "poles": {t: mix(k0.poles[t], kend.poles[t], 0.35) for t in TAGS},
            "pins": {t: k5.paws[t] for t in ("hl", "hr")},
            "new": {t: {"aim": vadd(vadd(E, sc(D, 0.5)), side(t, 0.104)), "onto": top_n, "toe": D, "splay": 6,
                        "hook": 20} for t in ("fl", "fr")}})
        k6 = k["k6"]
        k["k7"] = self.fit("haul_7", {   # both hind feet over the edge onto the limb walk's hind holds
            "frame": blend_frame(k6.frame, kend.frame, 0.7), "bones": mix_bones(k6.bones, kend.bones, 0.7),
            "poles": {t: mix(k6.poles[t], kend.poles[t], 0.7) for t in TAGS},
            "pins": {t: (k6.paws[t] if t[0] == "f" else kend.paws[t]) for t in TAGS}, "new": {}})
        k["k5a"] = self.step("haul_5a", k5, "fr", k6.paws["fr"], k6)   # breakdowns: one paw a move
        k["k7a"] = self.step("haul_7a", k["k7"], "fl", kend.paws["fl"], kend)
        return k

    def step(self, name, prev, tag, hold, target, f=0.5, move=None, evals=300):
        """A breakdown key: prev with one paw moved to hold, his body fitted from part way (f) toward target (move: the
        bones the fitter may turn, if not the spine's)."""
        return self.fit(name, dict({"move": move} if move else {}, **{"frame": blend_frame(prev.frame, target.frame, f),
                               "bones": mix_bones(prev.bones, target.bones, f),
                               "poles": {t: mix(prev.poles[t], target.poles[t], f) for t in TAGS},
                               "pins": {t: (hold if t == tag else prev.paws[t]) for t in TAGS}, "new": {}}),
                        evals=evals)

    def haul(self):
        k = self.haul_keys()
        ch = Chain(self.tree, self.badger, k["k0"])
        ch.to(k["k1"], 16, body=(0.0, 0.4), swings={"fl": (0.35, 0.62), "fr": (0.62, 0.9)}, out={"fl": 1.5, "fr": 1.5},
              what="the haul: a push, then the front claws hooked over the edge")
        ch.to(k["k2"], 6, swings={"hl": (0.0, 1.0), "hr": (0.0, 1.0)}, what="the haul: both hind feet brought up")
        ch.to(k["k3"], 8, swings={}, what="the haul: pulling up on the hooked claws")
        ch.to(k["k4"], 14, body=(0.0, 0.5), swings={"fl": (0.2, 0.55), "fr": (0.6, 0.95)}, out={"fl": 0.5, "fr": 0.5},
              what="the haul: the front paws onto the top")
        ch.to(k["k5"], 6, swings={"hl": (0.0, 1.0), "hr": (0.0, 1.0)}, what="the haul: the hind feet up under the edge")
        ch.to(k["k5a"], 8, swings={"fr": (0.15, 0.85)}, out={"fr": 0.8}, what="the haul: a front paw up the limb")
        ch.to(k["k6"], 8, swings={"fl": (0.15, 0.85)}, out={"fl": 0.8}, what="the haul: the other front paw up the limb")
        ch.to(k["k7"], 10, body=(0.1, 0.9), swings={"hl": (0.1, 0.8), "hr": (0.2, 0.9)}, out={"hl": 2.0, "hr": 1.0},
              what="the haul: both hind feet scramble over the edge")
        ch.to(k["k7a"], 7, swings={"fl": (0.15, 0.85)}, out={"fl": 0.5}, what="the haul: into the limb walk")
        ch.to(k["end"], 7, swings={"fr": (0.15, 0.85)}, out={"fr": 0.5}, what="the haul: into the limb walk")
        ticks = ch.run()
        S = face_frame(self.H)
        clip = bake("haul", ticks[:-1], S, about="over the edge onto the limb")   # its last tick is the limb walk's first
        clip["shape"], clip["start"], clip["end"] = "edge", k["k0"], k["end"]
        return clip, ticks

    # the way down from the haul and off the bottom ---------------------------------------------------------------------
    def down_at(self, k0):
        """Where the down loop's first pose lies nearest the haul's first pose k0: its shape frame."""
        dn = self.climbs["down"][DOWN_LOOP]
        rel = lambda fr, w: fr.model(w)
        dz = sum(rel(dn["frame"], dn["paws"][t]["wrist"])[2] - rel(k0.frame, k0.paws[t]["wrist"])[2] for t in TAGS) / 4
        S_dn = self.face_at(dn["s"])
        y = S_dn.at[1] + (k0.frame.at[1] + dz * PX - dn["frame"].at[1])
        return face_frame(y)

    def trunk_turn(self, k0):
        """From the haul's first pose into the hitch down: each paw re-gripped in the down order (under a pixel)."""
        dn = self.climbs["down"][DOWN_LOOP]
        S = self.down_at(k0)
        kd = moved_key(key_of(dn, dn["poles"]), self.face_at(dn["s"]), S)
        ch = Chain(self.tree, self.badger, k0)
        ch.to(kd, 16, swings={"hl": (0.0, 0.25), "hr": (0.25, 0.5), "fl": (0.5, 0.75), "fr": (0.75, 1.0)},
              out={t: 1.0 for t in TAGS},
              what="turning to go down: each paw takes a new grip")
        ticks = ch.run()
        clip = bake("trunk_turn", ticks[:-1], face_frame(self.H), about="from the haul's first pose into the hitch down")
        clip["shape"] = "edge"
        return clip, S

    # standing to reared at the foot, and the hop off at the bottom ----------------------------------------------------
    def stand_key(self, name, x, bones, pins=None):
        """Standing on the ground facing the trunk (+x), his middle at x: each paw not pinned set on the ground at its
        resting spot (fitted)."""
        rig = self.badger.rig
        fr = P.frame([x, 0.0, 0.0], [1.0, 0.0, 0.0], UP)
        pins = pins or {}
        new = {t: {"aim": fr.world(rig.legs[t]["p2"]), "onto": [0, -1, 0], "toe": [1, 0, 0], "splay": 0, "hook": 0}
               for t in TAGS if t not in pins}
        return self.fit(name, {"frame": fr, "bones": bones, "poles": {t: list(rig.legs[t]["pole"]) for t in TAGS},
                               "pins": pins, "new": new})

    def stand_to_rear(self):
        """From standing at the foot, nose to the bark, to the rear the climb starts from. Standing, his hind feet are a
        block behind where the rear has them and his front paws can not reach the bark, so he goes up as a badger
        does: the front paws lift off the ground as he rears back on his hind legs, he hops in to the trunk landing
        with the front paws low on the bark, then steps each hind foot in and walks each front paw up into the rear."""
        b = self.badger
        up = self.climbs["up"]
        krear = key_of(up[0], up[0]["poles"])
        sniff = spine_bones(b, {"spine": {"neck": [-35, 0, 0], "head": [-15, 0, 0]},
                                "face": {"brow_rx": 1.0, "brow_rz": 1.0, "gaze_y": 0.8}})
        kstand = self.stand_key("rear_0", -1.95, sniff)   # his nose a pixel or two off the bark
        hind = sc(vadd(kstand.paws["hl"]["wrist"], kstand.paws["hr"]["wrist"]), 0.5)
        R = euler_axis([0.0, 0.0, 1.0], 35.0)   # reared back on the hind feet, his head up 35 degrees
        x, y, z = [mat_vec(R, list(c)) for c in zip(*kstand.frame.m)]
        up_fr = P.Frame(vadd(hind, mat_vec(R, vsub(kstand.frame.at, hind))), x, y, z)
        tucked = {t: {"free": [2.9 if t == "fl" else -2.9, 3.0, -5.4], "R_m": euler([-20, 0, 0])} for t in ("fl", "fr")}
        k1 = self.fit("rear_1", {"frame": up_fr, "bones": mix_bones(sniff, krear.bones, 0.3), "air": True,
                                 "poles": {t: mix(kstand.poles[t], krear.poles[t], 0.3) for t in TAGS},
                                 "pins": {t: kstand.paws[t] for t in ("hl", "hr")}, "new": {}, "free": tucked})
        f = 0.6   # the hop: his hind feet land 0.6 of the way in, the front paws low on the bark
        k2 = self.fit("rear_2", {
            "frame": blend_frame(k1.frame, krear.frame, f), "bones": mix_bones(k1.bones, krear.bones, f),
            "poles": {t: mix(k1.poles[t], krear.poles[t], f) for t in TAGS}, "pins": {},
            "new": dict({t: {"aim": lerpv(kstand.paws[t]["wrist"], krear.paws[t]["wrist"], f), "onto": [0, -1, 0],
                             "toe": [1, 0, 0], "splay": 0, "hook": 0} for t in ("hl", "hr")},
                        **{t: {"aim": [-1.0, 0.62, 0.2 if t == "fl" else -0.2], "onto": [1, 0, 0], "toe": UP,
                               "splay": 0, "hook": 22} for t in ("fl", "fr")})})
        low = ("waist", "chest", "hips", "neck", "head", "tail_1", "tail_2", "tail_3")   # by the ground: tail lifts
        k3 = self.step("rear_3", k2, "hl", krear.paws["hl"], krear, move=low, evals=600)
        k4 = self.step("rear_4", k3, "hr", krear.paws["hr"], krear, move=low, evals=600)
        k5 = self.step("rear_5", k4, "fl", krear.paws["fl"], krear, move=low, evals=600)
        ch = Chain(self.tree, b, kstand)
        ch.to(k1, 10, body=(0.35, 1.0), swings={"fl": (0.0, 0.45), "fr": (0.1, 0.55)}, air=True,
              what="rearing back on his hind legs, front paws off the ground")
        ch.to(k2, 8, body=(0.0, 1.0), swings={"hl": (0.15, 0.75), "hr": (0.15, 0.75), "fl": (0.75, 1.0),
                                              "fr": (0.75, 1.0)}, air=True, what="a hop in to the trunk")
        ch.to(k3, 8, swings={"hl": (0.15, 0.85)}, what="a hind foot stepped in")
        ch.to(k4, 8, swings={"hr": (0.15, 0.85)}, what="the other hind foot stepped in")
        # reared close against the bark, a front paw slides up it, claws near it (lifted off it, it would go into
        # his chest)
        ch.to(k5, 8, swings={"fl": (0.15, 0.85)}, out={"fl": 1.5}, lift={"fl": 0.4}, what="a front paw up the bark")
        ch.to(krear, 8, swings={"fr": (0.15, 0.85)}, out={"fr": 1.5}, lift={"fr": 0.4},
              what="reared: the other front paw up the bark")
        ticks = ch.run()
        clip = bake("stand_to_rear", ticks[:-1], face_frame(0.0),   # its last tick is the climb's first
                    about="from standing at the foot to reared against it")
        clip["shape"] = "foot"
        return clip, ticks

    def hop_off(self, S_b):
        """Low on the bark (the down loop's shape frame S_b): the front paws let go and push him off (step 1's hop off
        key pose, fitted on the down loop's hind holds), he drops back through the air turning level, and lands on all
        four facing the trunk."""
        b = self.badger
        dn = self.climbs["down"][DOWN_LOOP]
        kb = moved_key(key_of(dn, dn["poles"]), self.face_at(dn["s"]), S_b)
        trees = [P.Tree(x) for x in [json.loads(P.SAMPLES.read_text(encoding="utf-8"))[i] for i in P.PICKED]]
        sp = next(x for x in P.specs(trees) if x["name"] == "hop_off")
        fr = kb.frame   # step 1's hop off clings as the down loop does (head up, back out); its spine and front paws
        hop_bones = spine_bones(b, sp)
        poles = {t: list(sp["paws"][t].get("pole", b.rig.legs[t]["pole"])) for t in TAGS}
        free = {t: {"free": list(sp["paws"][t]["free"]), "R_m": euler(sp["paws"][t].get("turn", [0, 0, 0]))}
                for t in ("fl", "fr")}
        khop = self.fit("hop_1", {"frame": fr, "bones": hop_bones, "poles": poles, "air": True,   # pushing off: on
                                  "pins": {t: kb.paws[t] for t in ("hl", "hr")}, "new": {}, "free": free})   # 2 paws
        kland = self.stand_key("hop_3", -1.98, {})
        rest = {t: {"free": list(b.rig.legs[t]["p2"]), "R_m": euler([0, 0, 0])} for t in TAGS}
        mid = blend_frame(khop.frame, kland.frame, 0.55)
        kair = Key(shifted(mid, [0, 0.12, 0]), mix_bones(hop_bones, kland.bones, 0.5), rest,
                   {t: mix(poles[t], kland.poles[t], 0.5) for t in TAGS}, "dropping off the bark")
        ch = Chain(self.tree, b, kb)
        ch.to(khop, 10, swings={"fl": (0.1, 0.6), "fr": (0.3, 0.8)}, out={"fl": 1.0, "fr": 1.0}, air=True,   # pushing
              what="the hop off: the front paws let go")
        ch.to(kair, 6, swings={"hl": (0.0, 0.5), "hr": (0.0, 0.5)}, air=True, what="the hop off: pushing off the bark")
        # his paws hang loose as he falls and plant only as he touches down (a leg can not reach for the ground
        # while his body is still above it)
        ch.to(kland, 6, swings={"hl": (0.67, 1.0), "hr": (0.67, 1.0), "fl": (0.67, 1.0), "fr": (0.67, 1.0)}, air=True,
              what="the hop off: landing on all four")
        ticks = ch.run()
        clip = bake("hop_off", ticks, S_b, about="the front paws let go, he pushes off and lands standing")
        clip["shape"] = "face"
        return clip, ticks, S_b

    # every clip, and the whole climb laid from them ------------------------------------------------------------------
    def make_clips(self, life=True):
        """Every clip on its standard shape (kept in CACHE while this file, the climb's, the life's and the keys are the
        same): {name: clip}, with each clip's shape frame S. life: with the moves his back, head and tail make
        (badger_life), or as the clips are first made, his back still."""
        import hashlib
        import pickle
        src = "".join((HERE / f).read_text(encoding="utf-8")
                      for f in ("badger_clips.py", "badger_climb.py") + (("badger_life.py",) if life else ()))
        src += KEYS_FILE.read_text(encoding="utf-8") if KEYS_FILE.exists() else ""
        f = CACHE / ("%s_%s.pkl" % ("clips" if life else "still", hashlib.sha1(src.encode()).hexdigest()[:16]))
        if f.exists() and not self.refit:
            return pickle.loads(f.read_bytes())
        if life:
            import badger_life
            clips = badger_life.enliven(self.make_clips(life=False), self.tree, self.badger, self.say)
            f.write_bytes(pickle.dumps(clips))
            return clips
        cyc = lambda g: TIMING[g]["cycle"]
        F0 = face_frame(0.0)
        up = self.climbs["up"]
        clips = {}
        clips["stand_to_rear"], _ = self.stand_to_rear()
        clips["stand_to_rear"].update(shape="foot", S=F0)
        clips["trunk_start"] = dict(bake("trunk_start", up[:UP_LOOP], F0,
                                         about="reared, the hind feet hop up onto the bark and the hitch begins"),
                                    shape="foot", S=F0)
        clips["trunk_up"] = self.loop("trunk_up", "up", UP_LOOP, cyc("cling"), self.face_at,
                                      "the hitch up a flat face")
        clips["haul"], _ = self.haul()
        clips["haul"]["S"] = face_frame(self.H)
        clips["limb_up"] = self.loop("limb_up", "limb", LIMB_LOOP, cyc("stand"), self.limb_at,
                                     "a careful walk up the limb, one paw at a time")
        k0 = clips["haul"]["start"]
        clips["trunk_turn"], S_turn = self.trunk_turn(k0)
        clips["trunk_turn"]["S"] = face_frame(self.H)
        clips["trunk_turn"]["down_from"] = S_turn   # the first down loop's shape on the standard tree
        clips["trunk_down"] = self.loop("trunk_down", "down", DOWN_LOOP, cyc("cling"), self.face_at,
                                        "tail first down the face, hind feet one after the other")
        # the hop off, made once where the down loops of the standard tree end: its middle about a block and a quarter
        # up (step 1's hop off); on another tree the down loops are stretched a little to end there
        n_up, lift = self.hitches(clips, self.H)
        dn = self.climbs["down"][DOWN_LOOP]
        S_dn = shifted(S_turn, [0.0, lift, 0.0])
        drop = frame_after(S_dn, clips["trunk_down"]["advance"]).at[1] - S_dn.at[1]
        off = dn["frame"].at[1] - self.face_at(dn["s"]).at[1]
        n_dn = max(1, round((S_dn.at[1] + off - 1.29) / -drop))
        S_b = S_dn
        for _ in range(n_dn):
            S_b = frame_after(S_b, clips["trunk_down"]["advance"])
        clips["hop_off"], _, _ = self.hop_off(S_b)
        clips["hop_off"]["S"] = S_b
        clips["limb_back"] = dict(clips["limb_up"], name="limb_back", reverse=True,
                                  about="the walk played backward: backing down the limb, facing up it")
        clips["haul_down"] = dict(clips["haul"], name="haul_down", reverse=True,
                                  about="the haul played backward: backing off the limb, hind feet first over the edge")
        f.write_bytes(pickle.dumps(clips))
        return clips

    def hitches(self, clips, H):
        """How many hitches up a tree about H blocks to the edge takes, and how much taller it must be for them to end
        exactly at the haul's first pose (the haul's first pose is the loop's first pose moved up the face)."""
        S_up = clips["trunk_up"]["S"]
        stride = frame_after(S_up, clips["trunk_up"]["advance"]).at[1] - S_up.at[1]
        y48 = self.climbs["up"][UP_LOOP]["frame"].at[1]
        yk0 = clips["haul"]["start"].frame.at[1] + (H - self.H)
        n_up = max(0, round((yk0 - y48) / stride))
        return n_up, y48 + n_up * stride - yk0

    def whole(self, clips, height=None, limb_loops=8, pause=20, limb=True, check=True):
        """The whole climb laid end to end from the clips on a standard tree about height blocks to the edge (a little
        taller, so the hitches meet the haul), every tick checked where it is laid. With limb False the tree has no
        limb: up the face to the haul's first pose, the pause, the turn and down. Returns (the laid ticks, the tree, its
        height to the edge, the hitches up and down)."""
        H = self.H if height is None else height
        n_up, lift = self.hitches(clips, H)
        H2 = H + lift
        dH = H2 - self.H   # what was made at the standard tree's edge is laid this much higher
        S_l0 = limb_frame(H2, self.climbs["limb"][LIMB_LOOP]["s"])
        S = S_l0
        shapes = []
        for _ in range(limb_loops if limb else 0):
            shapes.append(S)
            S = frame_after(S, clips["limb_up"]["advance"])
        S_top = S
        if limb:
            length = vlen(vsub(S_top.at, edge(H2)[0])) + 1.5
            tree = standard(H2, limb=True, length=length)
        else:
            tree = standard(H2, limb=False)
        # the way down: from the turn's end, stretched a little so the last loop ends where the hop off was made
        S_dn = shifted(clips["trunk_turn"]["down_from"], [0.0, dH, 0.0])
        S_b = clips["hop_off"]["S"]
        adv_at, adv_m = clips["trunk_down"]["advance"]
        drop = frame_after(S_dn, (adv_at, adv_m)).at[1] - S_dn.at[1]
        n_dn = max(1, round((S_b.at[1] - S_dn.at[1]) / drop))
        scale = (S_b.at[1] - S_dn.at[1]) / (n_dn * drop)
        plan = [("stand_to_rear", face_frame(0.0), 1), ("trunk_start", face_frame(0.0), 1)]
        S = clips["trunk_up"]["S"]
        for _ in range(n_up):
            plan.append(("trunk_up", S, 1))
            S = frame_after(S, clips["trunk_up"]["advance"])
        if limb:
            plan.append(("haul", face_frame(H2), 1))
            for Sk in shapes:
                plan.append(("limb_up", Sk, 1))
            plan.append(("pause", S_top, pause))
            for Sk in reversed(shapes):
                plan.append(("limb_back", Sk, 1))
            plan.append(("haul_down", face_frame(H2), 1))
        else:
            plan.append(("pause", face_frame(H2), pause))
        plan.append(("trunk_turn", face_frame(H2), 1))
        S = S_dn
        for _ in range(n_dn):
            plan.append(("trunk_down", S, scale))
            S = frame_after(S, (sc(adv_at, scale), adv_m))
        plan.append(("hop_off", S_b, 1))
        ticks = []
        for name, S, k in plan:
            if name == "pause":   # at the comb (or the face's top): still (the raid's own clips go here)
                t0 = (lay(clips["limb_up"], S)[0] if limb else lay(clips["haul"], S)[0])
                for _ in range(k):
                    ticks.append(dict(t0, clip="pause", what="at the comb: the raid's own clips will go here"))
                continue
            c = clips[name]
            laid = lay(c, S, scale=k if name == "trunk_down" else 1.0, reverse=c.get("reverse", False))
            if name == "trunk_turn":
                laid = laid[1:]   # its first tick is the haul's first pose, where the haul down ended
            for tk in laid:
                tk["clip"] = name
            ticks += laid
        if check:
            check_all(tree, self.badger, ticks)
        return ticks, tree, H2, n_up, n_dn

    def make(self, limb_loops=8, pause=20, life=True, jobs=1):
        """Every clip on its standard shape, then the whole climb on one standard tree laid end to end from them, every
        tick checked where it is laid. Returns (clips {name: clip}, the whole climb's laid ticks, its tree, its height)."""
        clips = self.make_clips(life)
        ticks, whole, H2, n_up, n_dn = self.whole(clips, None, limb_loops, pause, check=False)
        check_all(whole, self.badger, ticks, jobs)
        self.say("whole climb: %d ticks (%.1f s), %d with a fault; tree %.3f blocks to the limb, %d hitches up, "
                 "%d limb steps, %d hitches down" % (len(ticks), len(ticks) / 20, sum(1 for t in ticks if bad_rows(t)),
                                                     H2, n_up, limb_loops, n_dn))
        return clips, ticks, whole, H2


def bad_rows(tk):
    return [r for r in tk["rows"] if not r["ok"]]


def check_all(tree, badger, ticks, jobs=1):
    """Every laid tick checked on the tree it is laid on (a paw sliding across a join between clips too); jobs: shared
    out over this many processes."""
    if jobs > 1 and len(ticks) > 40:
        from concurrent.futures import ProcessPoolExecutor
        k = math.ceil(len(ticks) / jobs)
        parts = [(tree, ticks[max(0, a - 1):a + k], a > 0) for a in range(0, len(ticks), k)]
        with ProcessPoolExecutor(jobs) as pool:
            rows = [r for part in pool.map(_check_part, parts) for r in part]
        for tk, r in zip(ticks, rows):
            tk["rows"] = r
        return ticks
    last = {}
    for tk in ticks:
        tk["rows"] = check_tick(tree, badger, tk["frame"], tk["pose"], tk["paws"], last, tk.get("air", False))
    return ticks


def _check_part(part):
    """A stretch of ticks' rows, in another process (its first tick only for what came before, where led is true)."""
    tree, ticks, led = part
    rows = [tk["rows"] for tk in check_all(tree, setup()[1], ticks)]
    return rows[1:] if led else rows


def shown(clip, tree, badger, loops=3, jobs=1):
    """A clip alone on its shape for the page: a loop laid loops times end to end (a backward one backing down from
    the last), anything else once."""
    shapes = [clip["S"]]
    for _ in range((loops if clip.get("loop") else 1) - 1):
        shapes.append(frame_after(shapes[-1], clip["advance"]))
    if clip.get("reverse"):
        shapes = shapes[::-1]
    ticks = []
    for S in shapes:
        ticks += lay(clip, S, reverse=clip.get("reverse", False))
    return check_all(tree, badger, ticks, jobs)


# --- the page ---------------------------------------------------------------------------------------------------------
ORDER = [("whole", "The whole climb"), ("stand_to_rear", "Stand to rear"), ("trunk_start", "Trunk start"),
         ("trunk_up", "Trunk up (loop)"), ("haul", "The haul"), ("limb_up", "Limb up (loop)"),
         ("limb_back", "Limb back (loop)"), ("haul_down", "Haul down"), ("trunk_turn", "Turn to go down"),
         ("trunk_down", "Trunk down (loop)"), ("hop_off", "Hop off")]
SAYS = {"stand_to_rear": "Standing at the foot, he sniffs up the trunk, puts his front paws on the bark and walks his "
                         "hind feet in under him till he is reared.",
        "trunk_start": "Reared, both hind feet hop up onto the bark and the hitch begins.",
        "trunk_up": "The hitch: the front paws reach up in turn, both hind feet come up together, and they push him up. "
                    "Shown three times end to end; the game lays it as many times as the face is tall.",
        "haul": "Over the edge where the limb leaves the trunk: he hooks his front claws over the edge, brings his hind "
                "feet up, pulls up, gets his front paws onto the top one at a time, brings his hind feet up under the "
                "edge, steps his front paws up the limb, scrambles his hind feet over, and walks on.",
        "limb_up": "A careful walk up the limb, one paw at a time. Shown three times.",
        "limb_back": "The walk played backward: he backs down the limb facing up it. Shown three times.",
        "haul_down": "The haul played backward: he backs off the limb, hind feet first over the edge, and ends clinging "
                     "head up under it.",
        "trunk_turn": "Under the edge, each paw takes a new grip, one at a time, ready to go down tail first.",
        "trunk_down": "Tail first down the face, hind feet one after the other, then the front paws. Shown three times.",
        "hop_off": "Low on the bark the front paws let go and push him off; he drops back, turning level, and lands on all "
                   "four facing the trunk."}


def page_ticks(ticks):
    r = lambda v, k: [round(c, k) for c in v]
    out, faults = [], 0
    for tk in ticks:
        fr, pose = tk["frame"], tk["pose"]
        bad = bad_rows(tk)
        faults += bool(bad)
        out.append({"at": r(fr.at, 4), "m": [r(row, 5) for row in fr.m],
                    "r": [r(pose.get(b, {}).get("rotation", [0, 0, 0]), 2) for b in BONES_SHOWN],
                    "paws": [{"at": r(tk["paws"][t]["wrist"], 4), "holds": tk["paws"][t]["holds"],
                              "ok": all(x["ok"] for x in tk["rows"] if x.get("paw") == t)} for t in TAGS],
                    "bad": ["%s %s %s" % (x["what"], C.SAY.get(x.get("paw"), x.get("paw") or ""), x["value"]) for x in bad],
                    "what": tk.get("what", ""), "clip": tk.get("clip", "")})
    return out, faults


BONES_SHOWN = []


def items_of(m, clips, ticks, whole, H2, jobs=1):
    """The page's items: the whole climb, then each clip alone on the standard tree."""
    wt, wf = page_ticks(ticks)
    marks, prev = [], None
    for i, tk in enumerate(ticks):
        if tk["clip"] != prev:
            marks.append([i, tk["clip"]])
            prev = tk["clip"]
    items = [{"name": "whole", "label": "The whole climb", "faults": wf, "title": "The whole climb",
              "note": "Every clip laid end to end on one standard tree (its limb %.2f blocks up): %.1f seconds; %d of "
                      "%d ticks have a fault." % (H2, len(wt) / 20, wf, len(wt)),
              "boxes": whole.page_boxes(), "ticks": wt, "marks": marks}]
    tree = m.tree
    for name, label in ORDER[1:]:
        c = clips[name]
        pt, pf = page_ticks(shown(c, tree, m.badger, jobs=jobs))
        items.append({"name": name, "label": label, "faults": pf, "title": label,
                      "note": SAYS[name] + " %d ticks a time through (%.1f s); %d of %d shown ticks have a fault." % (
                          len(c["ticks"]), len(c["ticks"]) / 20, pf, len(pt)),
                      "boxes": tree.page_boxes(), "ticks": pt, "marks": [[0, name]]})
        m.say("%-14s %3d ticks, %d shown with a fault" % (name, len(c["ticks"]), pf))
    return items


BESIDE = {"title": "The Badger's Back Comes Alive", "h1": "The badger's back comes alive",
          "p": "The same climb twice: first with his back still, as the clips were made, then with the life in it. His "
               "shoulders swing and dip with the front paw that reaches, his hips with the hind foot that steps, his "
               "back rounds off the bark as he gathers for each push, his head stays steady and his tail trails behind. "
               "His paws land on the same spots in both. The limb walk seen from over his back shows it best; pick "
               "another clip or camera, drag either view to turn both, scroll to zoom. A green ball is a holding paw "
               "that passes every check, red a fault."}


def main():
    import base64
    import time
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    beside = "--beside" in sys.argv
    jobs = next((int(a.split("=", 1)[1]) for a in sys.argv if a.startswith("--jobs=")), 1)
    out = Path(args[0]) if args else (ROOT / "references" / "badger_life.html" if beside else OUT)
    t = time.time()
    m = Maker(refit="--refit" in sys.argv)
    geo = m.geo
    BONES_SHOWN[:] = [b["name"] for b in geo["bones"]]
    items = items_of(m, *m.make(jobs=jobs), jobs=jobs)
    base = P.model_home()
    tex = "data:image/png;base64," + base64.b64encode((base / P.TEX).read_bytes()).decode()
    data = {"badger": {"bones": geo["bones"], "w": geo["description"]["texture_width"],
                       "h": geo["description"]["texture_height"], "texture": tex, "soft": P.SOFT},
            "bones": BONES_SHOWN, "clips": items}
    if beside:
        m.say("his back still:")
        still = {it["name"]: it for it in items_of(m, *m.make(life=False, jobs=jobs), jobs=jobs)}
        for it in items:
            was = still[it["name"]]
            it["was"] = [{k: tk[k] for k in ("at", "m", "r", "paws")} for tk in was["ticks"]]
            it["note"] += " (%d with his back still.)" % was["faults"]
        data.update(head=BESIDE, beside={"was": "was", "labels": ["His back still", "With the life in it"]},
                    start={"tree": "limb_up", "cam": "back", "play": "1"})
    P.build("badger_clips.template.html", data, out)
    if beside:
        page = out.read_text(encoding="utf-8")
        page = page.replace("<title>The Badger's Climbing Clips</title>", "<title>%s</title>" % BESIDE["title"], 1)
        page = page.replace('<meta name="claude:search" content="A honey badger', '<meta name="claude:search" content="'
                            "A before and after: the honey badger's back, head and tail moving as he climbs, beside the same "
                            "climb with his back still. A honey badger", 1)
        out.write_text(page, encoding="utf-8")
    m.say("wrote %s (%.0f s)" % (out, time.time() - t))


if __name__ == "__main__":   # run as the module the others import, so what is kept (pickled) is the same for all
    import badger_clips
    badger_clips.main()
