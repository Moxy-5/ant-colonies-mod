"""The spotted hyenas' idle duets (2026-12-23, docs/plans/idle-moments.md): greet (two grown ones) and pester (a cub and a grown one).

Written with the words of tools/spotted_hyena_idle.py ("head": [pitch, yaw, tilt], tilt + : left ear down) on one stage. Both start and end in idle.
"""
import copy
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from idle_duets import carried, off_stage, on_stage, solved, walk  # noqa: E402
from motion_kit import stage_note  # noqa: E402
from spotted_hyena_hunt import Role, layered, track  # noqa: E402
from spotted_hyena_idle import IDLE, _lowest_leg, aimed, posed, ramp, shaken  # noqa: E402

NOSE = [0.0, 16.4, -18.5]             # the tip of her nose at rest
LATE = {"chest": .02, "neck": .03, "head": .05, "ear_back": .02, "hips": .03, "tail": [.05, .10, .15], "sway": [.05, .10, .15]}


class Part(Role):
    """One of the two: a Role whose trunk answers its steps, over idle's own rest."""

    def __init__(self, rig, keys, path, steps, more=None):
        def all_(t):
            st = layered(copy.deepcopy(_ZERO), {**IDLE})
            st = layered(st, carried(steps, t))
            return layered(st, more(t)) if more else st
        super().__init__(rig, keys, path, steps, LATE, all_)

    def at(self, t):
        """(its pose, its place)"""
        return self.stance(t), self.place(t)

    def point(self, st, bone, p):
        """A point of a bone (px of the model at rest) in this animal's own frame."""
        pose = {"body": {"position": st["at"], "rotation": st["body"]}, "chest": {"rotation": st["chest"]}, "hips": {"rotation": st["hips"]},
                "neck": {"rotation": st["neck"]}}
        m, o = self.rig.fk_world(pose, ("root", "body", "chest", "hips", "neck"))
        if bone == "head":
            from model_parts import euler, mat_mul, rot, transpose
            pose["head"] = {"rotation": rot(mat_mul(transpose(m["neck"]), euler(aimed(st["head"]))))}
            m, o = self.rig.fk_world(pose, ("root", "body", "chest", "neck", "head"))
        return self.rig.world_pt(m, o, bone, p)

    def reach(self, st, want, w, p=NOSE, at=0.0):
        """Neck and chest turned a little more, so that a point of her head comes that share (w) of the way to a place (own frame)."""
        if w <= 0:
            return st
        now = self.point(st, "head", p)
        goal = [a + (b - a) * w for a, b in zip(now, want)]

        def put(k):
            out = dict(st, neck=[st["neck"][0] + k[0], st["neck"][1] + k[1], st["neck"][2]], chest=[st["chest"][0] + .25 * k[0], st["chest"][1] + .3 * k[1], st["chest"][2]])
            out["at"] = [st["at"][0] + at * k[2], st["at"][1], st["at"][2] + at * .3 * k[3]]
            return out
        k = solved(lambda q: self.point(put(q), "head", p), [0.0] * 4, goal)
        return put(k)


_ZERO = {"at": [0, 0, 0], "body": [0, 0, 0], "chest": [0, 0, 0], "hips": [0, 0, 0], "neck": [0, 0, 0], "head": [0, 0, 0], "jaw": 0.0, "ear_back": 0.0, "ear_l": 0.0, "ear_r": 0.0,
         "hackle": 0.0, "tail": [0, 0, 0], "sway": [0, 0, 0], "feet": {}, "toe": {}, "turn": {}}


def pulse(t, t0, long):
    """One soft push: 0, 1, 0."""
    u = (t - t0) / long
    return math.sin(math.pi * u) ** 2 if 0 < u < 1 else 0.0


# --- greet ---------------------------------------------------------------------------------------------------------------
# The lower one (b) sees the boss (a) and comes up to her, low in front, ears back, tail tucked. Noses nearly touch, and for a moment neither does
# anything. Then b goes on past her and they stand head to tail. Up goes b's near hind leg, first, because it is the lower one; a stretches her nose to
# its flank: two sniffs. All right. She lifts hers, more briefly; b sniffs, quickly. Tails are up all the while. They walk apart, b flapping its ears.
GREET = 7.6
_GA = [
    (0.00, {}),
    (0.45, dict(at=[.3, .1, .2], neck=[-9, 3, 0], head=[-3, 4, 0], ear_back=-12, tail=[10, 4, 2])),
    (1.05, dict(at=[-.3, .1, 0], neck=[-8, -2, 0], head=[2, -3, 0], ear_back=-10, hackle=.12, tail=[26, 10, 6], sway=[6, 5, 4])),
    (1.50, dict(at=[0, -.2, -.9], body=[1, 0, 0], neck=[6, 0, 0], head=[9, 0, 0], ear_back=-8, hackle=.18, tail=[46, 16, 8])),
    (1.98, dict(at=[0, -.2, -.8], body=[1, 0, 0], neck=[6, 0, 0], head=[8, -2, 0], ear_back=-8, hackle=.18, tail=[52, 18, 10], sway=[-4, -4, -3])),
    (2.50, dict(at=[0, 0, 0], chest=[0, -6, 0], neck=[-2, -26, 0], head=[8, -52, 0], ear_back=-4, hackle=.2, tail=[66, 20, 10])),
    (3.20, dict(at=[0, 0, 0], chest=[0, -10, 0], neck=[4, -40, 0], head=[14, -78, 0], ear_back=-6, hackle=.24, tail=[88, 22, 10])),
    (3.58, dict(at=[.4, -.4, -.3], chest=[1, -14, 0], neck=[14, -46, 0], head=[14, -84, 4], ear_back=-10, hackle=.24, tail=[96, 20, 6])),
    (4.30, dict(at=[.4, -.4, -.3], chest=[1, -14, 0], neck=[14, -46, 0], head=[14, -84, 4], ear_back=-4, hackle=.24, tail=[98, 20, 6], sway=[5, 6, 6])),
    (4.62, dict(at=[-.4, 0, 0], body=[0, 0, -1], chest=[0, -8, 0], neck=[-6, -20, 0], head=[2, -40, 0], ear_back=0, hackle=.24, tail=[100, 22, 10], sway=[-4, -4, -4])),
    (4.92, dict(at=[-1.3, .2, 0], body=[0, 0, -3], chest=[0, -6, 2], hips=[0, 5, -10], neck=[-8, -12, 0], head=[0, -26, 0], ear_back=4, hackle=.22, tail=[104, 22, 10], sway=[-10, -8, -6])),
    (5.42, dict(at=[-1.3, .2, 0], body=[0, 0, -3], chest=[0, -6, 2], hips=[0, 5, -10], neck=[-8, -14, 0], head=[1, -30, 0], ear_back=2, hackle=.2, tail=[102, 22, 12], sway=[-8, -6, -4])),
    (5.80, dict(at=[0, 0, 0], neck=[-4, -4, 0], head=[2, -8, 0], ear_back=-4, hackle=.1, tail=[70, 18, 10])),
    (6.70, dict(at=[0, 0, 0], neck=[-3, 0, 0], head=[2, 0, 0], ear_back=-4, tail=[20, 8, 6], sway=[4, 4, 4])),
    (GREET, {}),
]
_GB = [
    (0.00, {}),
    (0.32, dict(at=[0, -.5, -.3], body=[2, 0, 0], neck=[10, 0, 0], head=[8, 0, 0], ear_back=30, tail=[-10, -6, -4])),
    (1.00, dict(at=[0, -1.5, -.2], body=[6, 0, 0], hips=[-3, 0, 0], neck=[14, 0, 0], head=[8, 3, 0], ear_back=44, hackle=-.2, tail=[-22, -14, -8])),
    (1.55, dict(at=[0, -2.3, -.6], body=[8, 0, 0], hips=[-4, 0, 0], neck=[10, 0, 0], head=[-6, 0, 5], ear_back=52, hackle=-.25, tail=[-26, -16, -8])),
    (1.98, dict(at=[0, -2.4, -.5], body=[8, 0, 0], hips=[-4, 0, 0], neck=[10, 0, 0], head=[-7, 0, 6], ear_back=54, hackle=-.25, tail=[-24, -14, -6])),
    (2.60, dict(at=[0, -1.3, 0], body=[4, 0, 0], neck=[12, -10, 0], head=[8, -24, 0], ear_back=40, hackle=0, tail=[24, 4, 0])),
    (3.24, dict(at=[0, -.4, 0], body=[1, 0, 0], neck=[4, -14, 0], head=[8, -30, 0], ear_back=34, hackle=.1, tail=[70, 14, 6])),
    (3.58, dict(at=[-1.6, .1, 0], body=[0, 0, -4], chest=[0, -4, 2], hips=[0, 6, -12], neck=[2, -10, 0], head=[8, -20, 0], ear_back=40, hackle=.14, tail=[92, 18, 8], sway=[-12, -10, -6])),
    (4.36, dict(at=[-1.6, .1, 0], body=[0, 0, -4], chest=[0, -4, 2], hips=[0, 6, -12], neck=[1, -12, 0], head=[7, -26, 0], ear_back=36, hackle=.14, tail=[94, 18, 8], sway=[-10, -8, -4])),
    (4.70, dict(at=[0, -.2, 0], chest=[0, -8, 0], neck=[4, -34, 0], head=[12, -66, 0], ear_back=24, hackle=.14, tail=[90, 18, 8])),
    (5.00, dict(at=[.4, -.5, -.2], chest=[1, -14, 0], neck=[14, -46, 0], head=[14, -84, 4], ear_back=18, hackle=.14, tail=[92, 18, 8])),
    (5.36, dict(at=[.4, -.5, -.2], chest=[1, -14, 0], neck=[14, -46, 0], head=[14, -84, 4], ear_back=16, hackle=.12, tail=[90, 18, 8], sway=[6, 6, 6])),
    (5.80, dict(at=[0, -.2, 0], neck=[4, -10, 0], head=[8, -16, 0], ear_back=16, tail=[60, 14, 6])),
    (6.56, dict(at=[0, 0, 0], neck=[3, 0, 0], head=[3, 0, 0], ear_back=2, tail=[18, 6, 4], sway=[6, 6, 6])),
    (6.90, dict(at=[0, .1, 0], chest=[0, -5, 0], neck=[0, -20, 0], head=[2, -44, 0], ear_back=-8, tail=[12, 5, 3])),              # one look back at her
    (7.12, dict(at=[0, .1, 0], chest=[0, -5, 0], neck=[0, -20, 0], head=[2, -45, 2], ear_back=-8, tail=[10, 4, 2])),
    (GREET, {}),
]
_GA_PATH = [(0, 0, 20, 0), (2.05, 0, 20, 0), (3.10, -2.5, 13.5, 0), (5.70, -2.5, 13.5, 0), (6.95, -5.5, 3.5, 2), (GREET, -5.5, 3.5, 2)]
_GB_PATH = [(0, 0, -44, 180), (.22, 0, -44, 180), (1.50, 0, -18.6, 180), (2.02, 0, -18.6, 180), (2.40, 5.5, -11.5, 146), (2.85, 12, 0, 172), (3.26, 12.5, 5, 180), (5.62, 12.5, 5, 180),
            (6.95, 16.5, 17, 178), (GREET, 16.5, 17, 178)]
LIFT_B, LIFT_A = (3.30, 3.56, 4.36, 4.60), (4.70, 4.92, 5.40, 5.62)
SNIFF_A, SNIFF_B = (3.68, 4.00), (5.06, 5.24)
_FLANK = [3.3, 12.6, 3.0]             # just in front of the near (left) thigh


def _leg_up(t, when):
    """Her near hind leg: off the ground sideways, like a dog's, but modestly."""
    a, b, c, d = when
    u = ramp(t, a, b) * (1 - ramp(t, c, d))
    return dict(feet={"bl": [3.4 * u, 5.0 * u, 1.6 * u]}, toe={"bl": 30.0 * u})


def _greet(rig):
    walks_a = walk(2.05, 3.10, 1, first="fl") + walk(5.66, 6.95, 1, first="fr")
    walks_b = walk(.22, 1.50, 2) + walk(2.0, 3.26, 2) + walk(5.62, 6.95, 1, first="fl")
    a = Part(rig, _GA, _GA_PATH, walks_a, lambda t: _leg_up(t, LIFT_A))

    def flap(t):
        w = shaken(t, 6.15, 1.0, rate=6.0, long=.55)
        return {**_leg_up(t, LIFT_B), "ear_l": 26 * w, "ear_r": 26 * shaken(t, 6.18, 1.0, rate=6.0, long=.55), "head": [0, 0, 11 * w]}
    b = Part(rig, _GB, _GB_PATH, walks_b, flap)

    def both(t):
        sa, sb = a.stance(t), b.stance(t)
        pa, pb = a.place(t), b.place(t)
        # the noses: at her flank, just off the hair, and into it a little with each sniff
        for me, my, it, its, st, other, (t0, t1), sniffs in ((a, pa, b, pb, sa, sb, (3.34, 4.56), SNIFF_A), (b, pb, a, pa, sb, sa, (4.74, 5.66), SNIFF_B)):
            w = ramp(t, t0, t0 + .28) * (1 - ramp(t, t1 - .26, t1))
            if w:
                q = it.point(other, "hips", _FLANK)
                q[0] += 1.5 - 1.3 * sum(pulse(t, s, .20) for s in sniffs)
                if me is a:                                  # her nose bobs as she takes it in
                    q[1] += .8 * math.sin(2 * math.pi * (t - 3.62) / .22) * ramp(t, 3.62, 3.72) * (1 - ramp(t, 4.16, 4.28)) if 3.62 < t < 4.28 else 0.0
                new = me.reach(st, off_stage(my, on_stage(its, q)), w, at=1.0)
                st.update(new)
        return (posed(rig, sa), pa), (posed(rig, sb), pb)
    return both


# --- pester --------------------------------------------------------------------------------------------------------------
# The cub (b) wants to play and she does not. It bows and slaps the ground; she looks the other way. It hops closer, goes up on her neck with both
# forepaws and has the edge of her ear: one tug, and a better one. She shakes her head and it lands on its rump, surprised. It comes straight back,
# so she lays her heavy chin on it, and that is that: flat, only the tail and the hind end still wriggle. It gets out backwards, sits, shakes itself,
# and gives her one last small hop. She looks at it, ears forward.
PESTER = 8.8
CUB = .55
TUG_1, TUG_2, SHAKEN = 3.05, 3.52, 4.02
PRESSED, OUT = 5.42, 6.26


def _up(deg, crouch=1.2, dz=0.0, **kw):
    """Standing on her hind legs, trunk raised that much: her hips stay over her hind feet."""
    c, n = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return dict(at=[0, -1.7 + 1.7 * c + 6.63 * n - crouch, 6.63 - 6.63 * c + 1.7 * n + dz], body=[-deg, 0, 0], **kw)


_PB = [
    (0.00, {}),
    (0.22, dict(at=[0, .2, .4], body=[-2, 0, 0], neck=[-4, 0, 0], head=[-8, 0, 6], ear_back=-14, tail=[40, 14, 8], sway=[8, 6, 4])),
    (0.46, dict(at=[0, -4.4, 2.6], body=[30, 0, 0], chest=[-6, 0, 0], neck=[-14, 0, 0], head=[-6, 0, 10], jaw=14, ear_back=-10, tail=[84, 20, 10], sway=[-14, -12, -10])),
    (0.80, dict(at=[0, -4.5, 2.7], body=[31, 0, 0], chest=[-6, 0, 0], hips=[0, 5, 0], neck=[-14, 0, 0], head=[-8, 0, -12], jaw=18, ear_back=-12, tail=[88, 20, 10], sway=[16, 14, 12])),
    (0.96, dict(at=[0, -2.0, .6], body=[8, 0, 0], neck=[-4, 0, 0], head=[-4, 0, 0], jaw=10, ear_back=-4, tail=[60, 16, 8])),
    (1.10, dict(at=[0, 2.4, -.4], body=[-14, 0, 0], neck=[-2, 0, 0], head=[-4, 0, 0], jaw=8, ear_back=10, tail=[40, 24, 16])),
    (1.26, dict(at=[0, -3.4, 0], body=[14, 0, 0], neck=[-6, 0, 0], head=[-4, 0, 8], jaw=16, ear_back=-8, tail=[80, 24, 14], sway=[-14, -12, -8])),
    (1.56, dict(at=[0, -2.6, .4], body=[12, 0, 0], neck=[-10, 0, 0], head=[-12, 0, -10], jaw=12, ear_back=-14, tail=[72, 20, 12], sway=[14, 14, 10])),
    (1.74, dict(at=[0, -2.2, .4], body=[6, 0, 0], neck=[-4, 0, 0], head=[-8, 0, 0], jaw=8, ear_back=-6, tail=[56, 18, 10])),
    (1.90, dict(at=[0, 2.0, -.2], body=[-12, 0, 0], neck=[-2, 0, 0], head=[-8, 0, 0], jaw=8, ear_back=8, tail=[40, 20, 12])),
    (2.06, dict(at=[0, -2.8, .6], body=[4, 0, 0], neck=[-8, 0, 0], head=[-20, 0, 0], jaw=8, ear_back=-8, tail=[62, 18, 10])),
    (2.20, dict(at=[0, -3.0, 1.2], body=[-6, 0, 0], neck=[-6, 0, 0], head=[-28, 0, 0], jaw=8, ear_back=-10, tail=[50, 14, 8])),
    (2.52, _up(44, neck=[4, 0, 0], head=[-34, 0, 0], jaw=12, ear_back=-6, tail=[62, 20, 10])),
    (2.86, _up(50, 1.7, neck=[10, 0, 0], head=[-22, 0, 8], jaw=16, ear_back=4, tail=[66, 24, 14], sway=[8, 8, 8])),
    (2.96, _up(49, 1.7, neck=[12, 0, 0], head=[-20, 0, 8], jaw=5, ear_back=16, tail=[66, 24, 14], sway=[4, 6, 8])),
    (TUG_1 + .10, _up(45, 2.6, 1.2, neck=[6, 0, 0], head=[-26, 0, 16], jaw=5, ear_back=26, tail=[74, 20, 8], sway=[-10, -6, 0])),
    (3.36, _up(50, 1.8, neck=[12, 0, 0], head=[-20, 0, 6], jaw=5, ear_back=14, tail=[64, 24, 14], sway=[8, 2, -4])),
    (TUG_2 + .12, _up(43, 3.6, 1.2, neck=[4, 0, 0], head=[-28, 0, -14], jaw=5, ear_back=30, tail=[80, 18, 4], sway=[12, 10, 4])),
    (3.86, _up(48, 2.2, .4, neck=[10, 0, 0], head=[-22, 0, -4], jaw=5, ear_back=18, tail=[70, 22, 12], sway=[-6, 0, 6])),
    (SHAKEN + .02, _up(49, 1.9, .4, neck=[4, 0, 0], head=[-26, 0, -8], jaw=14, ear_back=10, tail=[64, 26, 18])),
    (4.18, dict(at=[0, .8, 3.2], body=[-34, 0, 1], neck=[8, 0, 0], head=[-14, 0, -6], jaw=20, ear_back=4, tail=[70, 28, 18])),                # its paws slide off her
    (4.33, dict(at=[0, -2.2, 3.4], body=[-24, 0, 0], neck=[14, 0, 0], head=[0, 0, 0], jaw=12, ear_back=0, tail=[96, 22, 12])),               # and are down; then it sits
    (4.48, dict(at=[0, -4.7, 5.4], body=[-40, 0, 2], neck=[24, 0, 0], head=[8, 0, 4], jaw=8, ear_back=-6, tail=[108, 14, 4])),
    (4.58, dict(at=[0, -4.5, 5.4], body=[-43, 0, 1], neck=[20, 0, 0], head=[-4, 0, 6], jaw=4, ear_back=-16, tail=[108, 8, 0])),
    (4.76, dict(at=[0, -4.5, 5.4], body=[-43, 0, 1], neck=[18, 0, 0], head=[-8, 0, 12], jaw=2, ear_back=-18, tail=[108, 8, 0])),
    (4.91, dict(at=[0, -3.4, 1.6], body=[-10, 0, 0], neck=[6, 0, 0], head=[-6, 0, 0], jaw=8, ear_back=-8, tail=[70, 16, 8])),
    (5.06, dict(at=[0, -1.6, 0], body=[6, 0, 0], neck=[-2, 0, 0], head=[-2, 0, 0], jaw=14, ear_back=-4, tail=[62, 20, 12], sway=[10, 10, 8])),
    (5.26, dict(at=[0, -4.6, 0], body=[4, 0, 0], neck=[14, 0, 0], head=[6, 0, 0], jaw=8, ear_back=34, tail=[56, 18, 10])),
    (PRESSED, dict(at=[0, -8.4, 0], body=[1, 0, 0], neck=[22, 0, 0], head=[8, 0, 0], jaw=0, ear_back=34, tail=[84, 10, 4])),
    (5.90, dict(at=[0, -8.2, .2], body=[4, 0, 0], neck=[20, 0, 0], head=[4, 0, 8], jaw=2, ear_back=30, tail=[86, 14, 6])),
    (6.10, dict(at=[0, -6.6, 1.2], body=[9, 0, 0], neck=[14, 0, 0], head=[8, 0, 0], jaw=4, ear_back=40, tail=[70, 16, 8])),
    (6.40, dict(at=[0, -4.0, 1.8], body=[13, 0, 0], neck=[-4, 0, 0], head=[2, 0, 0], jaw=4, ear_back=30, tail=[60, 18, 10])),
    (6.62, dict(at=[0, -3.0, 3.6], body=[-24, 0, 0], neck=[16, 0, 0], head=[2, 0, 0], jaw=6, ear_back=8, tail=[90, 16, 8])),
    (6.78, dict(at=[0, -4.6, 5.4], body=[-41, 0, 1], neck=[22, 0, 0], head=[2, 0, 5], jaw=8, ear_back=-6, tail=[108, 8, 0])),
    (7.10, dict(at=[0, -4.5, 5.4], body=[-43, 0, 1], neck=[18, 0, 0], head=[-6, 0, 10], jaw=6, ear_back=-14, tail=[108, 8, 0])),
    (7.34, dict(at=[0, -1.6, .6], body=[2, 0, 0], neck=[8, 0, 0], head=[8, 0, 0], jaw=0, ear_back=8, tail=[36, 10, 6])),
    (7.72, dict(at=[0, -1.8, .4], body=[4, 0, 0], neck=[2, 0, 0], head=[0, 0, 0], jaw=8, ear_back=-8, tail=[52, 16, 8])),
    (7.88, dict(at=[0, 1.6, 0], body=[-10, 0, 0], neck=[-2, 0, 0], head=[-6, 0, 0], jaw=10, ear_back=6, tail=[36, 18, 12])),
    (8.06, dict(at=[0, -4.0, 2.2], body=[26, 0, 0], chest=[-5, 0, 0], neck=[-14, 0, 0], head=[-4, 0, 6], jaw=12, ear_back=-12, tail=[80, 20, 10], sway=[12, 12, 8])),    # play?
    (8.30, dict(at=[0, -4.2, 2.4], body=[28, 0, 0], chest=[-5, 0, 0], neck=[-14, 0, 0], head=[-6, 0, 12], jaw=12, ear_back=-14, tail=[84, 20, 10], sway=[-12, -10, -8])),
    (8.54, dict(at=[0, -.9, .4], body=[5, 0, 0], neck=[-4, 0, 0], head=[-6, 0, 4], jaw=4, ear_back=-8, tail=[34, 12, 8], sway=[6, 6, 4])),
    (PESTER, {}),
]
_PA = [
    (0.00, {}),
    (0.50, dict(neck=[6, -12, 0], head=[14, -26, 0], ear_back=-8, ear_l=-6)),
    (0.95, dict(at=[-.2, 0, 0], neck=[5, -11, 0], head=[13, -25, 3], ear_back=-6)),
    (1.45, dict(at=[.6, .1, .1], body=[0, 0, 1], hips=[0, 0, 3], chest=[0, 5, 0], neck=[-7, 20, 0], head=[-8, 40, 0], ear_back=8, tail=[4, 0, 0])),
    (2.05, dict(at=[-.7, 0, .1], body=[0, 0, -1], hips=[0, 0, -3], chest=[0, 5, 0], neck=[-3, 19, 0], head=[-4, 38, 3], ear_back=6, ear_l=12)),
    (2.45, dict(at=[-.4, -.6, -.2], body=[3, 0, 0], chest=[2, 3, 0], neck=[14, 9, 0], head=[14, 18, 0], ear_back=10, ear_l=6)),
    (2.80, dict(at=[-.6, -1.6, -.2], body=[6, 0, -1], chest=[3, 2, 0], neck=[24, 3, 0], head=[18, 8, 3], ear_back=14, hackle=-.1)),
    (TUG_1, dict(at=[-.6, -1.6, -.2], body=[6, 0, -1], chest=[3, 2, 0], neck=[24, 3, 0], head=[18, 8, 3], ear_back=16, hackle=-.1)),
    (TUG_1 + .12, dict(at=[-.2, -1.3, -.2], body=[5, 0, 1], chest=[3, 0, 1], neck=[23, -3, 0], head=[19, -2, 16], ear_back=18, hackle=-.1)),
    (3.38, dict(at=[-.6, -1.6, -.2], body=[6, 0, -1], chest=[3, 2, 0], neck=[24, 2, 0], head=[18, 7, 2], ear_back=14, hackle=-.1)),
    (TUG_2, dict(at=[-.6, -1.6, -.2], body=[6, 0, -1], chest=[3, 2, 0], neck=[24, 2, 0], head=[18, 7, 2], ear_back=16, hackle=-.1)),
    (TUG_2 + .14, dict(at=[.2, -1.5, -.2], body=[5, 0, 2], chest=[3, -2, 2], neck=[24, -7, 0], head=[20, -8, 24], ear_back=22, hackle=-.1)),
    (3.86, dict(at=[-.5, -1.5, -.2], body=[5, 0, -1], chest=[3, 2, 0], neck=[23, 4, 0], head=[16, 10, 0], ear_back=26, hackle=.1)),
    (4.32, dict(at=[-.6, -.2, 0], body=[0, 0, 0], neck=[-2, 2, 0], head=[4, 2, 0], ear_back=10, hackle=.05)),
    (4.66, dict(at=[-.3, 0, 0], chest=[0, -4, 0], neck=[4, -14, 0], head=[16, -28, 0], ear_back=-4)),
    (5.16, dict(at=[0, .2, .2], chest=[-2, -6, 0], neck=[-6, -20, 0], head=[8, -42, 0], ear_back=4)),
    (PRESSED, dict(at=[.6, -3.0, -1.4], body=[12, -3, 2], chest=[8, -8, 0], neck=[28, -26, 0], head=[20, -48, 0], ear_back=8, tail=[8, 2, 0])),
    (5.86, dict(at=[.6, -3.1, -1.4], body=[12, -3, 2], chest=[8, -8, 0], neck=[28, -26, 0], head=[20, -48, 0], ear_back=2, tail=[8, 2, 0])),
    (6.12, dict(at=[.2, -.8, -.4], body=[2, -1, 0], chest=[0, -8, 0], neck=[2, -23, 0], head=[14, -45, 0], ear_back=-4)),
    (6.95, dict(at=[0, -.3, 0], chest=[0, -6, 0], neck=[4, -22, 0], head=[14, -44, 0], ear_back=-10)),
    (7.70, dict(at=[0, -.2, 0], chest=[0, -6, 0], neck=[4, -23, 0], head=[15, -46, 5], ear_back=-14)),
    (8.06, dict(at=[0, .2, 0], chest=[-2, -6, 0], neck=[-1, -21, 0], head=[8, -43, 5], ear_back=-12)),               # she breathes in, and sighs
    (8.42, dict(at=[0, -.6, 0], body=[1, 0, 0], chest=[2, -3, 0], neck=[8, -10, 0], head=[12, -20, 2], jaw=3, ear_back=8)),
    (PESTER, {}),
]
_PA_PATH = [(0, 0, 0, 0), (PESTER, 0, 0, 0)]
NEAR = 8.4                               # how near it must stand to have her ear with its hind feet on the ground
_PB_PATH = [(0, 28, -19, -72), (.92, 28, -19, -72), (1.20, 22, -17, -76), (1.80, 22, -17, -76), (2.02, 14.6, -14.4, -88), (2.22, 14.6, -14.4, -88), (2.80, NEAR, -14.4, -88), (4.02, NEAR, -14.4, -88), (4.42, 15.4, -14.4, -88), (4.86, 15.4, -14.4, -88),
            (5.20, 11.5, -16.5, -88), (6.04, 11.5, -16.5, -88), (6.56, 21, -16.5, -86), (7.70, 21, -16.5, -86), (7.98, 19, -16, -82), (8.2, 19, -16, -82), (PESTER, 19, -16, -82)]
_PB_STEPS = [("fl", .30, .46, .3, -3.4, 1.4), ("fr", .34, .50, -.3, -3.4, 1.4),
             *(q for t0, t1 in ((.96, 1.24), (1.76, 2.04)) for q in (("fl", t0, t1 - .02, .2, -.5, 3.0), ("fr", t0 + .01, t1, -.2, -.5, 3.0), ("bl", t0 + .05, t1 + .06, 0, 0, 2.6), ("br", t0 + .06, t1 + .07, 0, 0, 2.6))),
             ("bl", 2.24, 2.37, .5, -.6, 1.2, 2.50), ("br", 2.38, 2.51, -.5, -.6, 1.2, 2.66), ("bl", 2.52, 2.65, .7, -.4, 1.4, 2.90), ("br", 2.67, 2.80, -.7, -.2, 1.4, 2.90),
             ("bl", 3.19, 3.29, 1.3, .6, 1.5), ("bl", 3.31, 3.40, .7, -.2, 1.2), ("br", 3.66, 3.76, -1.4, .8, 1.6), ("br", 3.78, 3.87, -.7, 0, 1.2),        # (scrabbling, a foot at a time)
             ("fl", 2.22, 2.46, 0, -4, 3), ("fr", 2.26, 2.50, 0, -4, 3),
             ("bl", 4.08, 4.20, 1.2, -3.0, 1.2, 4.42), ("fl", 4.02, 4.28, 0, 2.6, 0, 4.42), ("fr", 4.06, 4.32, 0, 2.6, 0, 4.42), ("br", 4.22, 4.34, -1.2, -3.0, 1.2, 4.42),
             ("fl", 4.80, 4.98, 0, 0, 1.6), ("fr", 4.84, 5.02, 0, 0, 1.6), ("bl", 4.92, 5.10, 0, 0, 1.8), ("br", 4.94, 5.12, 0, 0, 1.8), ("fl", 5.04, 5.20, .3, -.6, 1.4), ("fr", 5.08, 5.24, -.3, -.6, 1.4),
             ("bl", 6.02, 6.14, .3, 1.0, 1.2), ("br", 6.10, 6.22, -.3, 1.0, 1.2), ("fl", 6.14, 6.26, 0, -1.6, 1.2), ("fr", 6.22, 6.34, 0, -1.6, 1.2), ("bl", 6.24, 6.38, 1.0, .4, 1.4), ("br", 6.32, 6.46, -1.0, .4, 1.4),
             ("fl", 6.36, 6.50, 0, 0, 1.2), ("fr", 6.44, 6.58, 0, 0, 1.2), ("bl", 6.52, 6.66, 1.2, -3.0, 1.0), ("br", 6.58, 6.72, -1.2, -3.0, 1.0), ("fl", 6.60, 6.76, 0, 2.6, .8), ("fr", 6.66, 6.82, 0, 2.6, .8),
             ("fl", 7.14, 7.28, 0, 0, 1.0), ("fr", 7.20, 7.34, 0, 0, 1.0), ("bl", 7.22, 7.36, 0, 0, 1.0), ("br", 7.28, 7.42, 0, 0, 1.0),
             ("fl", 7.76, 7.98, .3, -3.0, 2.6), ("fr", 7.77, 7.99, -.3, -3.0, 2.6), ("bl", 7.80, 8.03, 0, 0, 2.2), ("br", 7.81, 8.04, 0, 0, 2.2),
             ("fl", 8.36, 8.52, 0, 0, 1.2), ("fr", 8.44, 8.60, 0, 0, 1.2)]
_MOUTH = [0.0, 15.6, -17.0]                              # where the cub's front teeth meet
_EDGE = [4.0, 21.6, -11.5]                               # the outer edge of her left ear
_CHIN = [0.0, 13.95, -16.2]                              # the underside of her jaw
_PAWS = {"fl": [3.0, 16.4, -9.9], "fr": [3.0, 16.0, -7.3]}     # where its forepaws stand on her neck


def _pester(rig):
    def flick(t, t0):                                        # her tail, once, annoyed
        return math.sin(math.pi * (t - t0) / .62) ** 2 if t0 < t < t0 + .62 else 0.0

    def lash(t, t0):
        return math.sin(2 * math.pi * (t - t0) / .62) * math.sin(math.pi * (t - t0) / .62) if t0 < t < t0 + .62 else 0.0

    a = Part(rig, _PA, _PA_PATH, [], lambda t: {"head": [0, 10 * shaken(t, 3.92, 1.0, 6.2, .50), 24 * shaken(t, 3.92, 1.0, 6.2, .50)], "neck": [0, 0, 7 * shaken(t, 3.89, 1.0, 6.2, .50)],
                                                "ear_l": 24 * shaken(t, 3.98, 1.0, 6.2, .50), "ear_r": 24 * shaken(t, 3.98, 1.0, 6.2, .50),
                                                "tail": [26 * flick(t, 1.02), 14 * flick(t, 1.08), 10 * flick(t, 1.14)], "sway": [34 * lash(t, 1.02), 30 * lash(t, 1.08), 26 * lash(t, 1.14)]})

    def lively(t):
        pinned = ramp(t, PRESSED, PRESSED + .15) * (1 - ramp(t, 5.94, 6.10))
        w = pinned * math.sin(2 * math.pi * 3.3 * t)
        s = [shaken(t, 7.36 + d, 1.0, 6.6, .40) for d in (0, .03, .07, .11)]
        wag = ramp(t, .3, .5) * (1 - ramp(t, 2.0, 2.3)) * 12 * math.sin(2 * math.pi * 3.0 * t)
        return {"hips": [0, 9 * w, 7 * w + 8 * s[2]], "at": [.4 * w, 0, 0], "body": [0, 0, 4 * s[1]], "head": [0, 0, 16 * s[0]], "ear_l": 20 * s[1], "ear_r": 20 * s[1],
                "sway": [wag + 24 * w + 10 * s[3], wag + 20 * w + 10 * s[3], wag + 16 * w]}
    path = [(t, x / CUB, z / CUB, yaw) for t, x, z, yaw in _PB_PATH]
    b = Part(rig, _PB, path, _PB_STEPS, lively)

    def on(me, pose, bone, p):
        m, o = rig.fk_world(pose, (bone,))
        return rig.world_pt(m, o, bone, p)

    def both(t):
        sa, sb = a.stance(t), b.stance(t)
        pa, pb = a.place(t), b.place(t)
        own = lambda q: [v / CUB for v in off_stage((pb[0] * CUB, pb[1] * CUB, pb[2]), on_stage(pa, q))]  # noqa: E731
        lies = ramp(t, PRESSED - .24, PRESSED - .04) * (1 - ramp(t, 5.94, 6.12))
        if lies:                                             # her chin on its back
            q = b.point(sb, "body", [0.0, 17.9, -.6])
            q = on_stage((pb[0] * CUB, pb[1] * CUB, pb[2]), q, CUB)
            sa = a.reach(sa, off_stage(pa, [q[0], q[1] + .2 + 2.6 * (1 - ramp(t, PRESSED - .14, PRESSED + .02)) + 5.0 * ramp(t, 5.88, 6.08), q[2]]), lies, _CHIN)
        pose = posed(rig, sa)
        has = ramp(t, 2.60, 2.90) * (1 - ramp(t, SHAKEN - .06, SHAKEN + .12))
        if has:                                              # the edge of her ear between its teeth
            sb = b.reach(sb, own(on(a, pose, "ear_l", _EDGE)), has, _MOUTH, at=1.0)
        up = ramp(t, 2.36, 2.60) * (1 - ramp(t, SHAKEN - .02, SHAKEN + .28))
        if up:                                               # its forepaws on her neck
            for f, p in _PAWS.items():
                q = own(on(a, pose, "neck", p))
                lg = rig.legs[f]
                to = [q[0] - lg["rest_x"], q[1] - lg["rest_y"], q[2] + 1.4 - lg["rest_z"]]
                sb["feet"][f] = [u + (v - u) * up for u, v in zip(sb["feet"][f], to)]
                sb["toe"][f] = sb["toe"].get(f, 0.0) * (1 - up) - 62.0 * up
        x, z, yaw = pb
        small = posed(rig, sb)
        for _ in range(3):                                   # (folded, its shins lie on the ground, not in it)
            low = _lowest_leg(rig, small)
            if low > -.06:
                break
            sb["at"] = [sb["at"][0], sb["at"][1] - low, sb["at"][2]]
            small = posed(rig, sb)
        return (pose, pa), (small, (x * CUB, z * CUB, yaw))
    return both


SCENES = {"greet": (GREET, _greet, 1.0), "pester": (PESTER, _pester, CUB)}


# --- into the maker ------------------------------------------------------------------------------------------------------
def make(rig, bake, scenes=None):
    """{name: clip} of the duets' parts; bake is the maker's _bake_clip."""
    out = {}
    for n, (long, scene, _) in (scenes or SCENES).items():
        both, known = scene(rig), {}

        def at(t, i, both=both, known=known):
            if t not in known:
                known[t] = both(t)
            return known[t][i]
        for i in (0, 1):
            clip = bake(rig, f"{n}_{'ab'[i]}", long, round(long * 40), lambda t, i=i: at(t, i)[0], loop=False)
            clip["timeline"] = {"0.0": stage_note(long, lambda t, i=i: at(t, i)[1])}
            out[f"{n}_{'ab'[i]}"] = clip
    return out


def into_plan(plan):
    c = plan["checks"]
    for n in SCENES:
        for k in "ab":
            c["feet_free"].append(f"{n}_{k}")
            c["tuck_ok"].append(f"{n}_{k}")
    same = {"water_ok": False, "entry_clip": "idle", "exit_clip": "idle"}
    plan["duets"]["greet"] = {
        "about": "Two hyenas greet: the lower one (b) comes up to the other, they stand head to tail, each lifts its near hind leg and is sniffed, b first.",
        "partner": "spotted_hyena", "clip_a": "greet_a", "clip_b": "greet_b", "size_a": 1.0, "size_b": 1.0, "arena_radius": 63.0, **same, "soft_bones": ["head"],
        "beats": [{"t": 1.75, "name": "noses", "kind": "event"},
                  {"t": round(SNIFF_A[0] + .1, 2), "name": "sniff_a", "kind": "contact", "bone_a": "head", "bone_b": "hips", "max_gap": 1.5},
                  {"t": round(SNIFF_B[0] + .1, 2), "name": "sniff_b", "kind": "contact", "bone_a": "hips", "bone_b": "head", "max_gap": 1.5}]}
    plan["duets"]["pester"] = {
        "about": "A cub (b, drawn at size_b) plays at a patient grown one: it has her ear, is shaken off, is pressed flat under her chin, and gets out backwards.",
        "partner": "spotted_hyena", "clip_a": "pester_a", "clip_b": "pester_b", "size_a": 1.0, "size_b": CUB, "arena_radius": 44.0, **same,
        "soft_bones": ["leg_fl_paw", "leg_fr_paw", "head"],
        "beats": [{"t": TUG_1, "name": "tug", "kind": "contact", "bone_a": "ear_l", "bone_b": "head", "max_gap": 1.0},
                  {"t": TUG_2, "name": "tug_again", "kind": "contact", "bone_a": "ear_l", "bone_b": "head", "max_gap": 1.0},
                  {"t": SHAKEN, "name": "shaken_off", "kind": "event"},
                  {"t": PRESSED + .2, "name": "pressed", "kind": "contact", "bone_a": "jaw", "bone_b": "body", "max_gap": 1.0}]}
    return plan
