"""The gemsbok's idle duet (2026-12-23, docs/plans/idle-moments.md): nudge, "move over".

Written with the gemsbok's rig (tools/gemsbok_rig.py) on one stage; its hooves stand and step as the hyenas' feet do (tools/idle_duets.py). Both
animals are on the bull's model; both start and end in idle.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gemsbok_idle import ramp, slapped, tail_from_idle  # noqa: E402
from gemsbok_rig import TAGS, bake, clamp, key, ring  # noqa: E402
from idle_duets import carried, off_stage, on_stage, walk  # noqa: E402
from model_parts import euler, mat_mul, rot, transpose, turn_x, turn_y, turn_z  # noqa: E402
from motion_kit import stage_note  # noqa: E402
from spotted_hyena_hunt import Role  # noqa: E402

MUZZLE = [0.0, 27.0, -20.1]           # the front of its nose at rest


class Hooves(Role):
    """Its hooves on the stage: only the feet of a Role."""

    def __init__(self, rig, path, steps):
        class Legs:
            legs = {f: {"rest_x": rig.leg[f]["toe"][0], "rest_z": rig.leg[f]["toe"][2]} for f in TAGS}
        super().__init__(Legs, [], path, steps)
        self.herd, self.told = rig, steps

    def stand(self, pose, t):
        """The pose with its legs."""
        here, places = self.place(t), {}
        for f in TAGS:
            (x, z, yaw), up, heel = self.foot(f, t)
            p = off_stage(here, [x, 0.0, z])
            r = self.rig.legs[f]
            places[f] = self.herd.stand(f, dx=p[0] - r["rest_x"], dz=p[2] - r["rest_z"], lift=up, heel=heel, yaw=here[2] - yaw)
        return self.herd.legs(pose, places)


def facing(rig, pose, h, w=1.0):
    """The head's own way in the world: [pitch, yaw, tilt] (nose down +, to its right +, left ear down +), whatever the neck does."""
    if w <= 0:
        return pose
    m = rig.frames(pose, ["neck_mid"])["neck_mid"][1]
    want = rot(mat_mul(transpose(m), mat_mul(mat_mul(turn_y(h[1]), turn_x(-h[0])), turn_z(-h[2]))))
    have = pose["head"]["rotation"]
    pose["head"]["rotation"] = [a + ((b - a + 180) % 360 - 180) * w for a, b in zip(have, want)]
    return pose


def lean_to(rig, pose, want, w, most=3.0):
    """The trunk leans so far that the muzzle comes that share (w) of the way to a place (own frame): along and across, never up or down, never far."""
    now = rig.world(pose, "head", MUZZLE)
    at = pose["body"]["position"]
    for i in (0, 2):
        at[i] += w * most * math.tanh((want[i] - now[i]) / most)
    return pose


# --- nudge ---------------------------------------------------------------------------------------------------------------
# b stands and dozes. a comes up from behind and beside it and wants that place: muzzle against the shoulder, a small push. One ear, no more. So a
# puts its weight into it, neck and shoulders behind the nose, and b has to go: it leans, a foreleg catches it, the others come after. And b throws
# its head up so that both horns look back at a over its shoulder. Quite still, for a beat. a has just seen something interesting over there. Then
# they stand side by side, as if it had never been about anything, two tails out of step.
NUDGE = 7.2
PUSH_1, PUSH_2 = 1.95, 2.95
_MID = (-9.0, -9.0)                     # (the scene's middle is the stage's)
_A_PATH = [(t, x + _MID[0], z + _MID[1], yaw) for t, x, z, yaw in (
    (0, 30, 34, -22), (.15, 30, 34, -22), (1.80, 21.0, 13.5, -36), (2.62, 21.0, 13.5, -36), (3.42, 16.6, 11.4, -37), (3.58, 16.6, 11.4, -37), (4.22, 20.0, 15.0, -30), (4.95, 20.0, 15.0, -30),
    (6.30, 18.0, 1.5, 0), (NUDGE, 18.0, 1.5, 0))]
_B_PATH = [(t, x + _MID[0], z + _MID[1], yaw) for t, x, z, yaw in ((0, 0, 0, 0), (2.92, 0, 0, 0), (3.66, -5.5, -1.0, 3), (NUDGE, -5.5, -1.0, 3))]
_A_STEPS = [*walk(.15, 1.84, 2, 1.8), ("fr", 2.90, 3.14, 0, -1, 1.4, 3.4), ("fl", 3.16, 3.42, 0, -1, 1.4, 3.4), ("bl", 3.26, 3.50, 0, 0, 1.4, 3.5), ("br", 3.46, 3.70, 0, 0, 1.4, 3.7),
            *walk(3.72, 4.34, 1, 1.4, first="fl"), *walk(5.0, 6.36, 2, 1.6, first="fl")]
_B_STEPS = [("fr", 2.98, 3.22, .3, 0, 1.8, 3.66), ("br", 3.12, 3.38, 0, 0, 1.6, 3.66), ("fl", 3.34, 3.58, 0, 0, 1.6, 3.66), ("bl", 3.48, 3.74, 0, 0, 1.5, 3.66)]
_O = [0, 0, 0]
_KA = {
    'front': [(0, 0), (1.75, 0), (PUSH_1, -.3), (2.25, 0), (2.60, .2), (3.10, -1.8), (3.42, -1.5), (3.75, -.3), (4.20, .3), (4.9, 0), (NUDGE, 0)],
    'rear': [(0, 0), (2.60, 0), (3.10, -.9), (3.42, -.7), (3.8, 0), (NUDGE, 0)],
    'z': [(0, 0), (1.72, 0), (PUSH_1, -1.0), (2.22, 0), (2.60, .9), (3.08, -2.6), (3.40, -1.2), (3.80, .3), (4.2, 0), (NUDGE, 0)],
    'roll': [(0, 0), (2.66, 0), (3.10, -2.0), (3.6, 0), (NUDGE, 0)],
    'neck': [(0, _O), (.4, [4, 0, 0]), (1.15, [6, 1, 0]), (1.76, [25, 0, 0]), (2.6, [23, 0, 0]), (3.0, [27, 0, 0]), (3.46, [25, 0, 0]), (4.20, [-7, -8, 0]), (4.90, [-6, -13, 0]), (5.5, [0, -5, 0]), (6.4, [2, 0, 0]), (NUDGE, _O)],
    'neck2': [(0, _O), (.4, [3, 0, 0]), (1.15, [4, 1, 0]), (1.80, [10, 0, 0]), (3.46, [10, 0, 0]), (4.22, [-6, -10, 0]), (4.92, [-5, -17, 0]), (5.55, [0, -7, 0]), (6.45, [2, 0, 0]), (NUDGE, _O)],
    'head': [(0, _O), (1.4, [2, 0, 0]), (4.0, [0, 0, 0]), (4.26, [-6, -16, 0]), (4.94, [-3, -30, 5]), (5.6, [0, -12, 0]), (6.5, [4, 0, 0]), (NUDGE, _O)],
    'lids': [(0, 0), (1.84, 0), (PUSH_1, .5), (2.2, .1), (2.90, .2), (3.08, .8), (3.38, .4), (3.7, 0), (4.6, 0), (4.68, 1), (4.80, 0), (6.6, 0), (6.68, 1), (6.82, 0), (NUDGE, 0)],
    'ears': [(0, _O[:2]), (.5, [-8, -8]), (1.6, [6, 4]), (PUSH_1, [18, 14]), (2.35, [-4, 6]), (3.05, [34, 30]), (3.6, [20, 18]), (3.92, [-14, -14], 'out'), (4.3, [22, 26]), (4.9, [-10, 14]), (5.5, [0, 0]), (6.6, [0, 0]), (6.68, [30, 0], 'out'), (6.80, [0, 0]), (NUDGE, [0, 0])],
}
_KB = {
    'front': [(0, 0), (1.72, 0), (2.16, .6), (2.62, -.2), (2.8, 0), (3.12, -.9), (3.40, .2), (3.7, 0), (4.06, .5), (4.7, .4), (5.2, 0), (NUDGE, 0)],
    'x': [(0, 0), (1.80, 0), (PUSH_1 + .06, -.5), (2.3, .1), (2.72, 0), (3.04, -1.5), (3.3, -.9), (3.6, .4), (3.9, 0), (NUDGE, 0)],
    'roll': [(0, 0), (1.82, 0), (PUSH_1 + .08, -1.0), (2.32, .2), (2.78, 0), (3.08, -5.0), (3.40, -1.0), (3.66, 1.6), (3.95, 0), (NUDGE, 0)],
    'chest': [(0, _O), (2.8, _O), (3.10, [0, 3, -3]), (3.5, _O), (3.76, _O), (4.06, [0, -3, 0]), (4.74, [0, -3, 0]), (5.2, _O), (NUDGE, _O)],
    'neck': [(0, _O), (.7, [2, 0, 0]), (1.8, [3, 0, 0]), (3.0, [3, -4, 3]), (3.35, [-3, 2, -3]), (3.72, [4, 3, 0]), (4.02, [-9, 2, 0], 'out'), (4.76, [-9, 3, 0]), (5.35, [2, 0, 0]), (6.5, [2, 0, 0]), (NUDGE, _O)],
    'neck2': [(0, _O), (.7, [2, 0, 0]), (1.8, [3, 0, 0]), (3.04, [3, -4, 3]), (3.38, [-3, 2, -3]), (3.75, [4, 4, 0]), (4.05, [-13, 3, 0], 'out'), (4.78, [-13, 4, 0]), (5.40, [2, 0, 0]), (6.5, [2, 0, 0]), (NUDGE, _O)],
    'head': [(0, _O), (.7, [3, 0, 0]), (1.8, [4, 0, 0]), (2.2, [1, 0, 0]), (2.64, [6, 0, 0]), (3.06, [2, -4, 5]), (3.40, [-2, 2, -5]), (3.78, [6, 5, 0]), (4.09, [-31, 24, 6], 'out'), (4.80, [-30, 24, 5]), (5.45, [3, 0, 0]), (6.5, [3, 0, 0]), (NUDGE, _O)],
    'lids': [(0, 0), (.5, .3), (1.86, .35), (PUSH_1 + .06, .1), (2.4, .35), (2.92, .3), (3.02, 0), (4.3, 0), (4.9, .1), (5.6, 0), (5.68, 1), (5.80, .1), (NUDGE, 0)],
    'ears': [(0, _O[:2]), (.9, [6, 6]), (1.88, [6, 6]), (PUSH_1 + .04, [46, 4], 'out'), (2.10, [20, 6]), (2.20, [40, 6], 'out'), (2.34, [30, 6]), (2.96, [34, 4]), (3.10, [44, 26], 'out'), (3.7, [40, 20]),
             (4.10, [48, 30]), (4.76, [46, 28]), (5.4, [4, 4]), (6.0, [0, 0]), (6.08, [0, 32], 'out'), (6.2, [0, 0]), (NUDGE, [0, 0])],
}


class Nudge:
    def __init__(self, rig):
        self.rig = rig
        self.a, self.b = Hooves(rig, _A_PATH, _A_STEPS), Hooves(rig, _B_PATH, _B_STEPS)

    def trunk(self, who, keys, t):
        v = {n: key(t, q) for n, q in keys.items()}
        c = carried(who.told, t)
        v = {'front': 0.0, 'rear': 0.0, 'x': 0.0, 'z': 0.0, 'roll': 0.0, 'chest': _O, **v}
        neck = [v['neck'][0] + c['neck'][0], *v['neck'][1:]]
        return self.rig.pose(self.rig.trunk(v['front'] + c['at'][1], v['rear'] + c['at'][1], v['x'] + c['at'][0], v['z'], 0, v['roll'] + c['body'][2]), neck, v['neck2'], v['head'], 0,
                             v['lids'], v['ears'], (.12 * v['ears'][0], .12 * v['ears'][1]), chest=v['chest'], hips=[0, 0, .6 * c['hips'][2]])

    def pose_b(self, t):
        p = self.trunk(self.b, _KB, t)
        slapped(self.rig, p, key(t, [(0, 0), (.8, 0), (1.05, .4), (1.5, -.3), (1.9, 0), (4.9, 0), (5.3, .45), (5.8, -.35), (6.3, .2), (6.8, 0), (NUDGE, 0)]))
        return self.b.stand(p, t)

    def pose_a(self, t):
        p = self.trunk(self.a, _KA, t)
        facing(self.rig, p, [-10, 0, 0], ramp(t, 1.2, 1.75) * (1 - ramp(t, 3.60, 4.05)))
        w = ramp(t, 1.60, 1.90) * (1 - ramp(t, 3.42, 3.70))
        if w:                                                # its muzzle on b's shoulder: b's hide is what it follows
            q = self.rig.world(self.trunk(self.b, _KB, t), 'chest', [4.3, 20.0, -8.6])
            q = off_stage(self.a.place(t), on_stage(self.b.place(t), q))
            q[2] += key(t, [(1.6, 4.0), (PUSH_1 - .06, 1.8), (PUSH_1, 1.4), (2.2, 2.2), (2.6, 3.4), (2.90, 1.4), (3.42, 1.4), (3.70, 4.0)])
            lean_to(self.rig, p, q, w)
        slapped(self.rig, p, key(t, [(0, 0), (5.2, 0), (5.6, -.4), (6.05, .4), (6.55, -.25), (6.9, 0), (NUDGE, 0)]))
        return self.a.stand(p, t)


def one(rig, name):
    """One of the two clips."""
    n = Nudge(rig)
    frame, who = (n.pose_a, n.a) if name == 'nudge_a' else (n.pose_b, n.b)
    clip = tail_from_idle(bake(rig, NUDGE, frame, name=name, tail=dict(hold=26.0, drag=22.0, high=.6)), .3, .5)
    clip['timeline'] = {'0.0': stage_note(NUDGE, who.place)}
    return clip


MAKERS = {n: ('gemsbok', lambda rig, n=n: one(rig, n)) for n in ('nudge_a', 'nudge_b')}
