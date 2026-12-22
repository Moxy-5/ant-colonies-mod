"""The spotted hyena's hunting clips (2026-12-22, docs/plans/hunt-animations.md): run_bite, feed_tug, cling_pull.

Claude's, built on Neon's rig and maker (tools/spotted_hyena_anims.py, which calls make() here and writes the files).

The pose engine: a pose is a plain dict of body-language words (stance() below), so a clip is written as what the animal
does, not as bone angles. Two things the older clips do not have:
  - the head is set by where it looks in the world (true matrices, not summed angles), so a twisted neck still aims;
  - "jaw_at": the jaw is pinned to a point and the whole body hangs from it (the body is moved so the carry bone's point
    lands there, then the legs reach for the ground). Teeth that hold something never slide on it.

Signs, measured on the rig (model frame: forward is -z, the animal's left is +x): pitch + is nose down, yaw + is nose to
its RIGHT, roll + drops its left side, tail pitch + lifts it back and up, sway + swings it to its right.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import euler, mat_mul, mat_vec, rot, transpose, vadd, vsub  # noqa: E402
from motion_kit import spline, stage_note, stage_to_world, stride, world_to_stage  # noqa: E402

FEET = ("fl", "fr", "bl", "br")


def stance(**kw):
    """A pose in words; anything left out is the standing rest.
    at      [x, y, z] the body's offset           body, chest, hips, neck   [pitch, yaw, roll] each on its parent
    head    [pitch, yaw, roll] in the world (the model frame), whatever the neck does
    jaw     degrees open       ear_back (+ pinned)       ear_l, ear_r (one ear's own twitch)     hackle  1 flat, 1.3 up
    tail    [pitch x 3] + lifts it back and up            sway  [side x 3]
    feet    {"fl": [dx, dy, dz]} offsets from the standing place; toe {"fl": deg}; turn {"fl": deg}
    jaw_at  None or [x, y, z]: the carry point is pinned here ("at" then only says where the body would like to be:
            its x and z are taken over by the pin, and y too unless "sag" is given: see build)"""
    p = {"at": [0, 0, 0], "body": [0, 0, 0], "chest": [0, 0, 0], "hips": [0, 0, 0], "neck": [0, 0, 0], "head": [0, 0, 0],
         "jaw": 4.0, "ear_back": 0.0, "ear_l": 0.0, "ear_r": 0.0, "hackle": 1.0, "tail": [0, 0, 0], "sway": [0, 0, 0],
         "feet": {}, "toe": {}, "turn": {}, "jaw_at": None}
    unknown = set(kw) - set(p)
    if unknown:
        raise SystemExit(f"stance: no such word: {sorted(unknown)}")
    p.update(kw)
    return p


def build(rig, p):
    """A stance as the clip maker's pose ({bone: {"rotation", "position", "scale"}}); the legs solved to their feet."""
    pose = {"root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": list(map(float, p["at"])), "rotation": list(map(float, p["body"]))},
            "chest": {"rotation": list(map(float, p["chest"]))}, "hips": {"rotation": list(map(float, p["hips"]))},
            "neck": {"rotation": list(map(float, p["neck"]))}}
    mats, _ = rig.fk_world(pose, ("root", "body", "chest", "neck"))
    pose["head"] = {"rotation": rot(mat_mul(transpose(mats["neck"]), euler(p["head"])))}
    if p["jaw_at"] is not None:
        got = jaw_point(rig, pose)
        pose["body"]["position"] = vadd(pose["body"]["position"], vsub(p["jaw_at"], got))
    rig.set_face(pose, jaw=p["jaw"], ear_back=p["ear_back"], ear_l_off=p["ear_l"], ear_r_off=p["ear_r"], hackle=p["hackle"])
    for mb in ("mane_neck", "mane_chest", "mane_back"):          # (always written: a clip that starts flat eases up)
        pose.setdefault(mb, {"scale": [1.0, 1.0, 1.0]})
    t, s = p["tail"], p["sway"]
    rig.set_tail(pose, pitch0=t[0], pitch1=t[1], pitch2=t[2], sway0=s[0], sway1=s[1], sway2=s[2])
    targets = {}
    for f in FEET:
        lg = rig.legs[f]
        targets[f] = {"pos": vadd([lg["rest_x"], lg["rest_y"], lg["rest_z"]], p["feet"].get(f, [0, 0, 0])),
                      "toe": p["toe"].get(f, 0.0), "paw_yaw": p["turn"].get(f, 0.0)}
    rig.solve_legs(pose, targets)
    return pose


def jaw_point(rig, pose):
    """Where the carry bone's point (what the jaws hold) is in the model frame."""
    mats, origs = rig.fk_world(pose, ("root", "body", "chest", "neck", "head"))
    return rig.world_pt(mats, origs, "head", rig.piv["carry"])


def leg_stretch(rig, pose, targets_from):
    """How far each paw falls short of the place its stance asks for (px; 0 reached)."""
    mats, origs = rig.fk_world(pose, [b for f in FEET for b in (f"leg_{f}_1", f"leg_{f}_2", f"leg_{f}_paw")])
    out = {}
    for f in FEET:
        lg = rig.legs[f]
        want = vadd(lg["pw"], targets_from["feet"].get(f, [0, 0, 0]))
        out[f] = round(math.dist(rig.world_pt(mats, origs, f"leg_{f}_paw", lg["pw"]), want), 2)
    return out


def as_lab(pose):
    """The maker's pose as the checkers draw one: {bone: (rotation, position, scale)}."""
    return {b: (tuple(c.get("rotation", (0, 0, 0))), tuple(c.get("position", (0, 0, 0))), tuple(c.get("scale", (1, 1, 1))))
            for b, c in pose.items()}


def track(t, keys):
    """A word's value at t from its keys [(time, number or list), ...]: smooth through every key, never past one (so an
    accent stays as sharp as its keys are close), at rest at both ends."""
    if isinstance(keys[0][1], (list, tuple)):
        return [spline(t, [(k, v[i]) for k, v in keys]) for i in range(len(keys[0][1]))]
    return spline(t, keys)


def layered(st, d):
    """The stance st with these amounts added (lists number by number; feet by foot)."""
    out = dict(st)
    for k, v in d.items():
        if isinstance(v, dict):
            out[k] = {f: ([a + b for a, b in zip(out[k].get(f, [0, 0, 0]), v[f])] if isinstance(v[f], (list, tuple))
                          else out[k].get(f, 0.0) + v[f]) if f in v else out[k][f] for f in set(out[k]) | set(v)}
        elif isinstance(v, (list, tuple)):
            out[k] = [a + b for a, b in zip(out[k], v)]
        else:
            out[k] = out[k] + v
    return out


def gait_stance(sp, t, rests):
    """A gait of the maker's ladder (its spec sp) at t as a stance: number for number the game's own clip (the maker's
    _build_gait_clip), so a move layered on it keeps the gait's feet. rests: the rig's legs."""
    u = (t / sp["length"]) % 1.0
    w = 2.0 * math.pi * u
    bound = sp["duty_f"] < 0.5
    bob = (-math.cos(2.0 * w) if bound else math.sin(2.0 * w)) * sp["bob_y"]
    pitch = (math.sin(w) if bound else -math.cos(2.0 * w)) * sp["pitch_amp"]
    roll, yaw = math.sin(w) * sp["roll_amp"], math.sin(w) * sp["yaw_amp"]
    sw = math.sin(w) * (4.0 if bound else 6.0)
    feet, toe = {}, {}
    for f in FEET:
        fore = f.startswith("f")
        st_z, up = stride((u + sp["phases"][f]) % 1.0, sp["duty_f"] if fore else sp["duty_h"])
        half = 0.5 * sp["stride_px"] * (sp["duty_f"] if fore else sp["duty_h"])
        feet[f] = [0.0, (sp["lift_f"] if fore else sp["lift_h"]) * up, (-0.35 if fore else 0.20) - st_z * half]
        toe[f] = (18.0 if fore else 22.0) * up
    # (the older clips' head is turned back by the summed angles: its true aim is this small roll and yaw)
    return stance(at=[0.0, sp["drop_y"] + bob, 0.0], body=[pitch, 0.0, roll], chest=[-pitch * 0.35, yaw, 0.0],
                  hips=[pitch * 0.45, -yaw, 0.0], neck=[sp["neck_pitch"] + pitch * 0.3, -yaw * 0.4, 0.0],
                  head=[sp["head_pitch"], 0.0, 0.0], jaw=sp["jaw_base"] + max(0.0, math.sin(w)) * 4.0,
                  ear_back=sp["ear_back"],
                  tail=[sp["tail_up"] + math.cos(w) * (5.0 if bound else 2.5),
                        sp["tail_up"] * 0.35 + math.cos(w - 0.5) * 4.0, sp["tail_up"] * 0.20 + math.cos(w - 1.0) * 4.0],
                  sway=[-sw, -sw * 1.1, -sw * 1.2], feet=feet, toe=toe)


# --- run_bite ------------------------------------------------------------------------------------------------------------
# The story. She has run level with the leg for a stride. Ears up, she marks it; her hind legs throw her front up and she
# spends that height: head first, jaws wide, she drops on the hock just as the forefoot under her lands to catch her. The
# leg kicks on and takes her head with it, up and forward, until it tears out of her teeth. The next push of the hind legs
# has her head up again; she shakes the sting off in one stride, ears up: again.
# Chosen from three (weight and ground / the hunter's / the prey's): the weight version's bones, because the bite falls on
# a foot that is there to take it (fl is down 0.56 to 0.75, so the bite goes to her LEFT; for the other side the whole clip
# is mirrored, gait and all); the hunter's "mark" and "again" (without them she bites like a machine, for no reason); the
# prey's long drag (the leg moves her, not she the leg) and its shake.
RUN_BITE = 1.68                      # three strides of the sprint: it starts and ends in step with it
RUN_BITE_AT = 0.58                   # the teeth close
HELD = 0.86                          # the last moment she has it
_RUN_BITE = [
    (0.00, {}),
    (0.20, dict(at=[0, -.5, .3], body=[1, 0, 0], neck=[4, -6, 0], head=[7, -14, 3], jaw=-12, ear_back=-22, tail=[8, 10, 12])),
    (0.37, dict(at=[-.8, .6, .9], body=[-4, 4, -4], chest=[-4, 5, 0], hips=[5, -3, 0], neck=[-22, -12, 0], head=[17, -22, 5],
                jaw=-6, ear_back=-20, tail=[2, -6, -4], sway=[-8, -8, -6])),
    (0.44, dict(at=[.1, .7, .6], body=[-1.5, -2, 0], chest=[-3.5, -5, 2], hips=[4, 1, -1], neck=[-17, -19, 0], head=[10, -26, 9],
                jaw=18, ear_back=6, hackle=.06, tail=[8, 2, 0], sway=[0, -2, -3])),
    (0.49, dict(at=[.8, .4, .2], body=[1.2, -6, 4], chest=[-3, -14, 4], hips=[4, 6, -2], neck=[-10, -26, 0], head=[4, -30, 14],
                jaw=22, ear_back=32, hackle=.12, tail=[14, 8, 2], sway=[10, 6, 2])),
    (0.58, dict(at=[1.4, -.9, -2.6], body=[9, -11, 10], chest=[1, -14, 6], hips=[-4, 15, -12], neck=[-2, -24, 0],
                head=[9, -24, 12], jaw=-8, ear_back=32, hackle=.2, tail=[45, 30, 20], sway=[22, 16, 10])),
    (0.65, dict(at=[1.2, -2.0, -2.6], body=[12, -10, 9], chest=[1, -13, 6], hips=[-7, 14, -11], neck=[-8, -22, 0],
                head=[-6, -26, 10], jaw=-11, ear_back=34, hackle=.18, tail=[50, 40, 30], sway=[28, 28, 24])),
    (0.74, dict(at=[1.2, -1.2, -3.0], body=[-2, -9, -1], chest=[-3, -12, -2], hips=[5, 11, -4], neck=[13, -24, 0],
                head=[-14, -19, 32], jaw=-8, ear_back=34, hackle=-.15, tail=[26, 34, 40], sway=[10, 24, 30])),
    (HELD, dict(at=[1.4, -1.9, -6.0], body=[5, -7, -4], chest=[1, -8, -3], hips=[-3, 5, 3], neck=[27, -18, 0],
                head=[-7, -15, 6], jaw=-11, ear_back=36, hackle=-.4, tail=[-8, 8, 24], sway=[2, 12, 24])),
    (0.945, dict(at=[.3, -.6, -.8], body=[-1, 0, -5], chest=[-4, 0, -5], hips=[1, 0, 3], neck=[-17, 4, 0],
                 head=[-38, 6, -24], jaw=20, ear_back=-4, hackle=.12, tail=[-14, -4, 18], sway=[-16, -4, 14])),
    (1.03, dict(at=[-.4, -.6, .8], body=[1, 4, -3], chest=[0, 5, -2], hips=[0, -3, 0], neck=[-9, 12, 0],
                head=[-14, 18, -10], jaw=2, ear_back=-12, tail=[14, 2, 0], sway=[-18, -18, -10])),
    (1.11, dict(at=[.3, -1.9, .3], body=[4, 0, 2], chest=[1, -5, 6], hips=[-2, 2, -2], neck=[3, -11, 0], head=[12, -20, 38],
                jaw=-9, ear_back=4, ear_l=-14, tail=[22, 18, 14], sway=[12, 4, -8])),
    (1.21, dict(at=[-.3, -1.1, .3], body=[2, 0, -1], chest=[0, 6, -6], hips=[0, -2, 2], neck=[2, 12, 0], head=[9, 20, -36],
                jaw=-5, ear_back=6, ear_r=-14, tail=[8, 12, 14], sway=[-14, -12, -2])),
    (1.31, dict(at=[.1, -.3, .2], chest=[-1, -2, 2], neck=[-2, -5, 0], head=[6, -9, 15], jaw=-10, ear_back=-8, ear_l=-6,
                tail=[10, 10, 8], sway=[5, 9, 10])),
    (1.45, dict(at=[0, 0, .3], body=[-1, 0, 0], chest=[-3, -1, 0], neck=[-9, -7, 0], head=[9, -14, 0], jaw=-12, ear_back=-22,
                tail=[14, 14, 12])),
    (1.68, {}),
]
# While she has it, her teeth are on the leg and the leg is what moves (the impala's own gallop, its near hind shank from
# 0.22 s of that clip on; model px): low, kicked up, then swung forward under it once her forefeet are off the ground, which
# is when it can really pull her out long. (The first idea let go at 0.77, with a foot still down: nothing could stretch.)
_LEG_HELD = [(0.55, [8.4, 8.6, -16.6]), (0.58, [8.4, 8.2, -17.0]), (0.64, [8.2, 8.5, -16.7]), (0.70, [8.1, 9.8, -17.1]),
             (0.76, [8.0, 10.7, -18.4]), (0.82, [8.0, 8.9, -20.3]), (0.90, [8.0, 7.7, -23.4])]
# how far behind the head's time each part answers (s): the head leads, the tail's tip is last
_LATE = {"chest": [.012] * 3, "hips": [.02] * 3, "ear_back": .015, "ear_l": .04, "ear_r": .04, "hackle": .05, "tail": [.02, .045, .07], "sway": [.025, .05, .08]}


def _added(t, keys, late, drop=None):
    """The amounts at t of the keys [(time, words)]; drop (a, b): between these two keys the fall speeds up all the way
    (no soft landing), as a weight does."""
    zero = stance()
    end = keys[-1][0]
    own = {k[0]: k[2] for k in keys if len(k) > 2}      # (a key may say who is late at that moment: {word: s or [s, s, s]})
    keys = [k[:2] for k in keys]
    out = {}
    for w in sorted({w for _, k in keys for w in k}):
        many = isinstance(zero[w], list)

        def value(i):
            def lag(by):
                d = by.get(w, 0.0)
                return d[i] if isinstance(d, list) else d
            ks = [(k + (lag(own.get(k, late)) if keys[0][0] < k < end else 0.0), (v.get(w, [0, 0, 0])[i] if many else v.get(w, 0.0))) for k, v in keys]
            if drop:
                a, b = (next(j for j, (k, _) in enumerate(keys) if k == x) for x in drop)
                (t0, v0), (t1, v1) = ks[a], ks[b]
                if t0 <= t <= t1:
                    return v0 + (v1 - v0) * ((t - t0) / (t1 - t0)) ** 1.45
            return spline(t, ks)
        out[w] = [value(i) for i in range(3)] if many else value(0)
    return out


def run_bite(rig, sprint, t):
    """run_bite at t: the sprint's own feet, the bite laid over it; while the teeth hold, the body hangs from them."""
    def laid(t):
        return layered(gait_stance(sprint, t, rig.legs), _added(t, _RUN_BITE, _LATE, drop=(0.49, RUN_BITE_AT)))
    st = laid(t)
    held = track(t, [(RUN_BITE_AT - .05, 0.0), (RUN_BITE_AT, 1.0), (HELD, 1.0), (HELD + .11, 0.0)])
    if held:                                             # (torn loose, she springs back from where the leg had pulled her to)
        k = min(t, HELD)
        off = vsub(track(k, _LEG_HELD), jaw_point(rig, build(rig, laid(k))))
        st["at"] = [a + held * o for a, o in zip(st["at"], off)]
        lead = min(0.0, st["at"][2] + 2.0)               # forefeet in the air are carried on with her, and hang low
        low = 1.0 - 0.72 * min(1.0, -lead / 2.5)          # (a leg folded into a body this low flips); one down stays
        st["feet"] = {f: ([x, y * low, z + min(1.0, y / 2.5) * lead * 0.8] if f in ("fl", "fr") else [x, y, z])
                      for f, (x, y, z) in st["feet"].items()}
    return st


# --- a scene on a stage --------------------------------------------------------------------------------------------------
# (stage px; a hyena's own frame there: its place x, z and its yaw, + to its left; facing stage -z at yaw 0.)
def rough(t, seed, rate=9.0):
    """An uneven shiver between about -1 and 1, never the same twice in a clip: muscles under strain."""
    w = 2.0 * math.pi * rate * t
    return (0.5 * math.sin(w + seed * 1.7) + 0.33 * math.sin(w * 1.37 + seed * 4.1) + 0.27 * math.sin(w * 0.61 + seed * 2.3))


class Role:
    """One animal's part in a scene: its poses as keys, its place and heading, and its steps. Feet stand on the stage and
    stay there until a step takes them; the body moves over them.
    keys   [(t, words)], each a whole pose laid over the standing rest (a word left out is at rest)
    path   [(t, x, z, yaw)]   where the animal itself is (the game moves it so)
    steps  [(foot, t0, t1, dx, dz, lift[, turn])]   the foot goes to its standing place + (dx to its left, dz back), as
           seen from the path at t1 (or, with a 7th number, at that time of the path)
           with lift 0 the paw stays on the ground: ploughed along, on purpose
           or (foot, [(t, dx, up, dz), ...])   a way through the air, given point by point (as seen from the path at 0)"""

    def __init__(self, rig, keys, path, steps, late=None, more=None):
        self.rig, self.keys, self.path, self.late, self.more = rig, keys, path, late or {}, more
        self.steps = {f: [] for f in FEET}
        for st in steps:
            self.steps[st[0]].append(tuple(st[1:]) if len(st) > 2 else (st[1][0][0], st[1][-1][0], st[1]))
        for f in FEET:
            self.steps[f].sort(key=lambda q: q[0])
            for a, b in zip(self.steps[f], self.steps[f][1:]):
                if b[0] < a[1] - 1e-9:
                    raise SystemExit(f"{f}: a step starts at {b[0]} before the last one ends at {a[1]}")

    def place(self, t):
        return tuple(spline(t, [(k[0], k[i]) for k in self.path]) for i in (1, 2, 3))

    def _stands(self, f, t, dx, dz):
        lg = self.rig.legs[f]
        x, z, yaw = self.place(t)
        q = stage_to_world((x, z), yaw, (lg["rest_x"] + dx, 0.0, lg["rest_z"] + dz))
        return [q[0], q[2], yaw]

    def foot(self, f, t):
        """[x, z, yaw] on the stage, and how high it is lifted (0..1 of its lift, px)."""
        here, up, toe = self._stands(f, 0.0, 0.0, 0.0), 0.0, 0.0
        for step in self.steps[f]:
            t0, t1 = step[:2]
            if t < t0:
                break
            if len(step) == 3:
                k = min(t, t1)
                dx, up, dz = (spline(k, [(q[0], q[i]) for q in step[2]]) for i in (1, 2, 3))
                here, toe = self._stands(f, 0.0, dx, dz), min(1.0, up / 4.0) * 30.0
                continue
            dx, dz, lift, *at = step[2:]
            to = self._stands(f, at[0] if at else t1, dx, dz)
            if t >= t1:
                here = to
                continue
            u = (t - t0) / (t1 - t0)
            e = u * u * (3 - 2 * u)
            here = [a + (b - a) * e for a, b in zip(here, to)]
            up = lift * math.sin(math.pi * u ** 0.85)    # (up quickly, down onto it)
            toe = 24.0 * math.sin(math.pi * u) * min(1.0, lift / 2.0)
        return here, up, toe

    def stance(self, t):
        st = layered(stance(), _added(t, self.keys, self.late))
        if self.more:
            st = layered(st, self.more(t))
        x, z, yaw = self.place(t)
        feet, toes, turn = {}, {}, {}
        for f in FEET:
            lg = self.rig.legs[f]
            (fx, fz, fyaw), up, toe = self.foot(f, t)
            p = world_to_stage((x, z), yaw, (fx, 0.0, fz))
            feet[f] = [p[0] - lg["rest_x"], up, p[2] - lg["rest_z"]]
            toes[f] = toe
            turn[f] = -(fyaw - yaw)                      # (the model's yaw + is to the right)
        for f, (dx, dy, dz) in st["feet"].items():
            feet[f] = [feet[f][0] + dx, feet[f][1] + dy, feet[f][2] + dz]
        st.update(feet=feet, toe={f: toes[f] + st["toe"].get(f, 0.0) for f in FEET}, turn=turn)
        return st

    def mine(self, t, q):
        """A stage point in this animal's own frame."""
        x, z, yaw = self.place(t)
        return world_to_stage((x, z), yaw, q)


class Loop(Role):
    """A part that goes round and round without a seam: the keys and steps of one round (0 to length, the start not said
    again at the end), each foot ending where it began. at_jaw(t) (own frame): where the teeth hold, the body hanging from them."""

    def __init__(self, rig, length, keys, steps, late=None, more=None, at_jaw=None):
        def round_(k, n):
            return (round(k[0] + n * length, 4), *k[1:])

        def step(st, n):
            d = n * length
            if isinstance(st[1], list):
                return (st[0], [(q[0] + d, *q[1:]) for q in st[1]])
            return (st[0], st[1] + d, st[2] + d, *st[3:])
        super().__init__(rig, [round_(k, n) for n in (-2, -1, 0, 1, 2) for k in keys], [(0.0, 0.0, 0.0, 0.0), (1.0, 0.0, 0.0, 0.0)],
                         [step(st, n) for n in (-1, 0, 1) for st in steps], late, more)
        self.length, self.at_jaw = length, at_jaw

    def stance(self, t):
        t %= self.length
        st = super().stance(t)
        if self.at_jaw:
            st["jaw_at"] = self.at_jaw(t)
        return st


# --- into the maker ------------------------------------------------------------------------------------------------------
def make(rig, sprint, bake):
    """{name: clip} of the hunting clips; bake is the maker's _bake_clip, sprint its gallop's numbers."""
    clips = {"run_bite": bake(rig, "run_bite", RUN_BITE, 66, lambda t: build(rig, run_bite(rig, sprint, t)), loop=False)}
    clips["run_bite"]["timeline"] = {"0.44": "bite", f"{RUN_BITE_AT:.2f}": "hit"}
    return clips


def into_plan(plan, walks):
    """What the body plan must know of them."""
    c = plan["checks"]
    walks["run_bite"] = walks["sprint"]                  # (its feet are the sprint's: judged and filmed at that speed)
    c["feet_free"].append("run_bite")
    c["tuck_ok"].append("run_bite")
    c["switches"] += [["sprint", "run_bite"], ["run_bite", "sprint"]]
    return plan
