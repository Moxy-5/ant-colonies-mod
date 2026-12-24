"""The spotted hyena's idle moments (2026-12-23, docs/plans/idle-moments.md): small things she does while you watch.

Written with the poses of spotted_hyena_hunt.py (its words and signs), but for "head": [pitch, yaw, tilt] here, turned in that order, so a head
that looks to the side can still be tilted about its own nose (tilt + : her left ear down). Every clip starts and ends in `idle` at 0.00 s, at
rest there, and no bone goes half way round from it, so it may be broken off at any moment.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import blend_turn, cross, euler, from_axes, mat_mul, mat_vec, rot, transpose, turn_x, turn_y, turn_z, unit, vadd, vsub  # noqa: E402
from spotted_hyena_hunt import FEET, Role, build, rough, track  # noqa: E402

# idle at 0.00 s, over the standing rest (tools/spotted_hyena_anims.py _build_idle): what every key is added to
IDLE = dict(at=[0, -.22, 0], neck=[2.5, 0, 0], head=[-2, 0, 0], tail=[2, 0, 0], sway=[0, -6 * math.sin(.5), -6 * math.sin(1.0)])
HOCK = [.1, 0, 1]                    # the way a hind leg's joint points when it stands (the rig's own)

_TAIL_END = [[x, y, z] for x in (-.89, .89) for y, z in ((4.63, 12.25), (4.63, 13.42), (5.27, 13.56))]


def aimed(h):
    return rot(mat_mul(mat_mul(turn_y(h[1]), turn_x(-h[0])), turn_z(-h[2])))


def ramp(t, a, b):
    """0 to 1 from a to b, softly."""
    u = min(1.0, max(0.0, (t - a) / (b - a)))
    return u * u * (3 - 2 * u)


def posed(rig, st, held=None):
    """The stance as a pose. held(pose, rest) -> {foot: (its ankle's place, shin -> its turn on the shin, the way its joint points)}: feet that are somewhere else than
    where the stance has them, told once the body stands (rest: every foot's own (place, turn))."""
    st = dict(st, head=aimed(st["head"]))
    pose = build(rig, st)
    way = 1 if abs(st["body"][2]) < 50 else -1 if abs(st["body"][2]) > 120 else 0
    for _ in range(60 * abs(way)):                                  # (the tail lies on the ground, never in it)
        mats, origs = rig.fk_world(pose, ("tail_3",))
        if min(rig.world_pt(mats, origs, "tail_3", q)[1] for q in _TAIL_END) >= 0.05:
            break
        st["tail"] = [st["tail"][0] + way, st["tail"][1] + .3 * way, st["tail"][2]]
        t, s = st["tail"], st["sway"]
        rig.set_tail(pose, pitch0=t[0], pitch1=t[1], pitch2=t[2], sway0=s[0], sway1=s[1], sway2=s[2])
    if held:
        targets = {f: {"pos": vadd(rig.legs[f]["pw"], st["feet"].get(f, [0, 0, 0])), "toe": st["toe"].get(f, 0.0),
                       "paw_yaw": st["turn"].get(f, 0.0)} for f in FEET}
        got = held(pose, {f: (s["pos"], euler([s["toe"], s["paw_yaw"], 0.0])) for f, s in targets.items()})
        for f, (pos, _, pole) in got.items():
            targets[f].update(pos=pos, pole=pole)
        rig.solve_legs(pose, targets)
        for f, (_, m, _) in got.items():
            mats, _ = rig.fk_world(pose, (f"leg_{f}_2",))
            shin = transpose(mats[f"leg_{f}_2"])
            pose[f"leg_{f}_paw"] = {"rotation": rot(m(shin))}
    return pose


# --- scratch_ear ---------------------------------------------------------------------------------------------------------
# An itch behind the left ear. The ear flicks at it twice and that does not help; she drops onto her haunches, lays her head over to
# her left hind foot and kicks away at it. A burst, and every kick shakes all of her; she stops and leans her head in harder; a second one, bigger; its
# last stroke is a slow drag. Then nothing at all: the foot is still up, her jaw hangs a little, bliss. She remembers herself, foot down, up, and flaps
# her ears. The foot reaches because she comes to it: trunk curled to the left, weight on the right haunch, the other three limbs under her.
SCRATCH = 4.7
_SAT = dict(at=[-.6, -2.9, .3], body=[-26, -.4, -7], chest=[16, -36, 2], hips=[-21, 14.6, 3.3], neck=[24, -50, 0], hackle=-.45, tail=[62, 20, 10], sway=[-14, -8, -4])


def _sat(**kw):
    return {**_SAT, **kw}


_SCRATCH_KEYS = [
    (0.00, {}),
    (0.09, dict(ear_l=26, ear_back=2, head=[1, -3, 3])),
    (0.17, dict(ear_l=-4, head=[1, -3, 3])),
    (0.25, dict(at=[0, -.1, 0], ear_l=34, ear_back=6, head=[3, -8, 8], neck=[1, -3, 0])),
    (0.35, dict(at=[-.3, -.5, -.5], body=[3, 0, -1], neck=[3, -7, 0], head=[8, -16, 14], ear_l=2, ear_back=12, tail=[8, 0, 0])),
    (0.52, dict(at=[-.5, -1.0, -.6], body=[-3, -1, -3], chest=[2, -8, 0], hips=[-8, 5, 1], neck=[8, -18, 0], head=[10, -26, 20], ear_back=14,
                tail=[16, 4, 0], sway=[-4, 0, 0])),
    (0.78, _sat(at=[-.6, -3.0, .4], body=[-27, 0, -8], chest=[10, -24, 1], neck=[15, -36, 0], head=[8, -44, 34], ear_back=16, jaw=1, tail=[70, 26, 20])),
    (0.88, _sat(at=[-.6, -2.7, .2], body=[-25, 0, -7], chest=[14, -31, 2], neck=[21, -45, 0], head=[6, -50, 44], ear_back=15, ear_r=-12, tail=[56, 10, 2])),
    (1.04, _sat(head=[4, -54, 50], jaw=0, ear_back=13, ear_r=-24)),
    (1.68, _sat(head=[4, -54, 50], jaw=2, ear_back=13, ear_r=-24)),
    (1.88, _sat(at=[-.5, -2.95, .3], chest=[19, -37, 3], neck=[27, -54, 0], head=[8, -54, 62], jaw=5, ear_back=14, ear_r=-26)),
    (2.12, _sat(at=[-.5, -2.9, .3], chest=[18, -37, 3], neck=[27, -53, 0], head=[7, -54, 60], jaw=5, ear_back=14, ear_r=-26)),
    (2.84, _sat(at=[-.5, -2.9, .3], chest=[18, -37, 3], neck=[27, -53, 0], head=[7, -54, 59], jaw=5, ear_back=14, ear_r=-26)),
    (3.20, _sat(at=[-.6, -2.95, .4], chest=[19, -37, 3], neck=[28, -54, 0], head=[3, -54, 63], jaw=8, ear_back=13, ear_r=-28)),
    (3.52, _sat(at=[-.6, -3.0, .4], chest=[19, -37, 3], neck=[28, -54, 0], head=[2, -54, 64], jaw=9, ear_back=12, ear_r=-28)),
    (3.71, _sat(at=[-.5, -2.9, 0], body=[-24, 0, -5], chest=[10, -20, 1], neck=[17, -30, 0], head=[5, -38, 26], jaw=4, ear_back=4, ear_r=-8, tail=[56, 16, 8])),
    (3.96, dict(at=[-.2, -1.1, -.9], body=[-3, 0, -2], chest=[3, -5, 0], hips=[-4, 3, 0], neck=[6, -8, 0], head=[7, -12, 4], jaw=0, ear_back=2,
                tail=[24, 16, 12], sway=[-4, -4, -4])),
    (4.12, dict(at=[.15, -.5, -.2], body=[2, 0, 1], chest=[0, 0, 1], neck=[6, 3, 0], head=[8, 4, -15], ear_back=6, ear_l=-22, ear_r=-20, tail=[8, 8, 10], sway=[5, 0, -4])),
    (4.22, dict(at=[-.15, -.5, 0], body=[1, 0, -1], chest=[0, 0, -1.5], neck=[6, -3, 0], head=[9, -5, 20], ear_back=8, ear_l=27, ear_r=25, tail=[8, 4, 4], sway=[-7, -4, 2])),
    (4.32, dict(at=[.1, -.4, 0], body=[1, 0, .8], chest=[0, 0, 1], neck=[4, 2, 0], head=[7, 4, -14], ear_back=5, ear_l=-18, ear_r=-20, tail=[5, 2, 2], sway=[6, 6, -4])),
    (4.42, dict(at=[0, -.2, 0], neck=[2, 0, 0], head=[3, -1, 6], ear_back=2, ear_l=8, ear_r=10, tail=[2, 1, 1], sway=[-2, -5, 4])),
    (SCRATCH, {}),
]
_SCRATCH_LATE = {"chest": .02, "neck": .03, "head": .04, "jaw": .05, "ear_back": .05, "ear_l": .02, "ear_r": .03, "tail": [.03, .08, .13], "sway": [.03, .08, .13]}
_SCRATCH_STEPS = [("br", .28, .46, 0, -3.6, 1.1), ("bl", .48, .64, .8, -3.0, 1.1), ("br", 3.85, 4.05, 0, 0, 1.0),
                  ("bl", 3.59, 3.79, 0, 0, 0)]      # (the last while that foot is in the air)
# every kick: when it starts, how long it is, how far it rakes (px). Never two the same; the last is a slow drag.
_KICKS = [(1.06, .18, 3.4), (1.24, .165, 4.5), (1.405, .16, 4.8), (1.565, .17, 3.6),
          (2.18, .18, 4.6), (2.36, .165, 5.4), (2.525, .16, 5.7), (2.685, .17, 5.2), (2.855, .38, 4.4),
          (3.40, .16, 1.4)]            # (and one more by itself, when she has long stopped)
_BEHIND_EAR = [3.6, 20.6, -10.8]    # where her toes work (the model at rest)


def scratch_ear(rig):
    def shook(t):
        return sum(_jolt(t - t0, long) * min(1.4, far / 4.5) for t0, long, far in _KICKS)

    def more(t):
        k, a, b, c = shook(t), shook(t - .03), shook(t - .055), shook(t - .085)         # the head is knocked, the shoulders, the rump, the tail
        return {**IDLE, "at": [.55 * a, -.22 - .5 * b, .3 * a], "body": [1.4 * a, 0, 3.0 * a], "chest": [-2.0 * a, 2.0 * a, 3.0 * a], "hips": [1.5 * b, -2.5 * b, 4.0 * b],
                "neck": [2.5 + 3.0 * a, 3.0 * a, 0], "head": [-2 - 5.0 * k, 3.5 * a, -9.0 * k], "ear_l": 24 * shook(t - .015), "ear_r": -16 * b,
                "jaw": 2.5 * k, "tail": [2 + 5 * b, 7 * c, 10 * shook(t - .11)], "sway": [8 * b, IDLE["sway"][1] + 9 * c, IDLE["sway"][2] + 9 * shook(t - .115)]}
    role = Role(rig, _SCRATCH_KEYS, [(0.0, 0, 0, 0), (1.0, 0, 0, 0)], _SCRATCH_STEPS, _SCRATCH_LATE, more)

    def held(t):
        def feet(pose, rest):
            up = ramp(t, .74, 1.07) * (1 - ramp(t, 3.55, 3.95))
            pos, turned = rest["bl"]
            if up <= 0:
                return {"bl": (pos, lambda shin: mat_mul(shin, turned), HOCK)}
            m, o = rig.fk_world(pose, ("head",))
            side, crown, nose = ([m["head"][i][j] * s for i in range(3)] for j, s in ((0, 1), (1, 1), (2, -1)))
            down, off = _claws(t)
            a, f = math.radians(25), math.radians(-10)
            way = [c * math.cos(f) + n * math.sin(f) for c, n in zip(crown, nose)]
            toes = [c * math.cos(a) - s * math.sin(a) for c, s in zip(way, side)]       # the foot points up at the crown, its claws in
            back = [s * math.cos(a) + c * math.sin(a) for c, s in zip(way, side)]
            heel = [-v for v in toes]
            paw = from_axes(cross(back, heel), back, heel)
            at = rig.world_pt(m, o, "head", vadd(_BEHIND_EAR, [off, -down, 0]))
            ankle = vsub(at, mat_vec(paw, [0, -1.2, -2.4]))
            arc = math.sin(math.pi * up)
            pos = [p + (q - p) * up + b for p, q, b in zip(pos, ankle, (2.4 * arc, -.6 * arc, -.6 * arc))]
            pole = [p + (q - p) * up for p, q in zip(HOCK, (1.1, -.30, -.40))]
            pole = [pole[0] + .8 * arc, pole[1] - .3 * arc, pole[2]]

            def foot(shin):                              # flat on the ground, hanging from the leg, claws to the hide
                hung = blend_turn(mat_mul(shin, turned), euler([28, 0, 0]), ramp(up, 0, .3))
                return blend_turn(hung, mat_mul(shin, paw), ramp(up, .25, .95))
            return {"bl": (pos, foot, pole)}
        return feet
    return lambda t: posed(rig, role.stance(t), held(t))


def _jolt(s, long):
    """What one kick does to her, s seconds after it starts: pushed as the claws dig, back as they lift."""
    if s <= 0 or s >= long:
        return 0.0
    u = s / long
    return -.5 * math.sin(math.pi * u / .38) if u < .38 else math.sin(math.pi * (u - .38) / .62)


def _claws(t):
    """How far down their stroke the claws are, and how far off the hide (px): dug in high, raked down, flung wide on the way back up."""
    keys, off = [(_KICKS[0][0], 0.0)], 0.0
    for t0, long, far in _KICKS:
        keys += [(t0 + .44 * long, -.68 * far), (t0 + long, .32 * far)]
        u = (t - t0) / (.62 * long)
        if 0 < u < 1:
            off = .42 * far * math.sin(math.pi * u) ** 2
    return track(t, keys), off


# --- yawn_stretch --------------------------------------------------------------------------------------------------------
# She has stood about too long. Weight back, the forepaws go out one after the other, the chest sinks between them and the rump stays up: held, and
# it trembles. It does not end there: the stretch runs on through her, forward over her forelegs and up into a huge yawn, one hind leg left behind on
# its toes; at its widest she shakes with it, and it snaps shut. A nod, a small shake, the feet come home.
YAWN = 4.4
_BOW = dict(at=[0, -4.95, 3.2], body=[35.5, 0, 0], chest=[-7, 0, 0], hips=[-10, 0, 0], neck=[-21, 0, 0], head=[-3, 0, 0], jaw=-3, ear_back=16, tail=[62, 26, 18])
_GAPE = dict(at=[0, -1.6, -3.9], body=[-9, 0, 0], chest=[-10, 0, 0], hips=[13, 0, 0], neck=[-18, 0, 0], head=[-38, 0, 0], jaw=46, ear_back=34, tail=[20, 12, 12])


def _of(pose, **kw):
    return {**pose, **kw}


_YAWN_KEYS = [
    (0.00, {}),
    (0.24, dict(at=[0, -.5, 1.0], body=[1, 0, -1], neck=[5, 0, 0], head=[5, 3, 0], ear_back=5, tail=[6, 0, 0])),
    (0.52, dict(at=[.3, -1.6, 2.4], body=[9, 0, 2], chest=[1, 0, 0], hips=[-2, 0, 0], neck=[6, 0, 0], head=[13, 0, 2], jaw=-1, ear_back=12, tail=[22, 4, 0])),
    (0.96, _of(_BOW, at=[0, -4.6, 2.8], body=[33, 0, 1], neck=[-8, 0, 0], head=[12, 0, 0])),
    (1.22, _BOW),
    (1.56, _of(_BOW, at=[0, -5.0, 3.3], body=[36.5, 0, 0], chest=[-9, 0, 0], neck=[-25, 0, 0], head=[-10, 0, 0], jaw=0, ear_back=20, tail=[74, 34, 26])),
    (1.80, _of(_BOW, at=[0, -2.9, 1.5], body=[22, 0, -1], chest=[-7, 0, 0], hips=[-4, 0, 0], neck=[-20, 0, 0], head=[-4, 0, -1], jaw=3, ear_back=18, tail=[56, 26, 22])),
    (2.10, dict(at=[0, -2.2, -2.4], body=[2, 0, 0], chest=[-3, 0, 0], hips=[8, 0, 0], neck=[4, 0, 0], head=[2, 0, 0], jaw=11, ear_back=16, tail=[30, 18, 16])),
    (2.50, _of(_GAPE, at=[0, -1.7, -3.4], jaw=36, neck=[-13, 0, 0], head=[-27, 0, 2])),
    (2.74, _GAPE),
    (3.00, _of(_GAPE, at=[0, -1.45, -4.1], neck=[-20, 0, 0], head=[-42, 0, -4], jaw=49)),
    (3.10, _of(_GAPE, at=[0, -1.8, -3.2], body=[-4, 0, 0], chest=[-4, 0, 0], neck=[-6, 0, 0], head=[-9, 0, -2], jaw=-4, ear_back=20)),
    (3.20, dict(at=[0, -1.7, -2.8], body=[0, 0, 0], neck=[6, 0, 0], head=[7, 0, 0], jaw=0, ear_back=8, tail=[12, 8, 6])),
    (3.42, dict(at=[.2, -1.0, -1.6], neck=[3, 0, 0], head=[3, 0, 0], jaw=-2, ear_back=4, tail=[6, 2, 0])),
    (3.56, dict(at=[.2, -.6, -1.0], body=[1, 0, 1], chest=[0, 0, 1], neck=[5, 3, 0], head=[7, 4, -13], ear_back=7, ear_l=-18, ear_r=-18, jaw=-3, tail=[6, 2, 0], sway=[4, 0, 0])),
    (3.67, dict(at=[-.2, -.6, -.6], body=[1, 0, -1], chest=[0, 0, -1], neck=[5, -3, 0], head=[8, -4, 16], ear_back=8, ear_l=22, ear_r=22, jaw=-3, tail=[5, 2, 0], sway=[-6, -3, 2])),
    (3.78, dict(at=[0, -.5, -.3], body=[.5, 0, .5], neck=[3, 2, 0], head=[5, 3, -8], ear_back=5, ear_l=-12, ear_r=-13, jaw=-2, tail=[3, 1, 0], sway=[5, 4, -3])),
    (3.92, dict(at=[0, -.25, 0], neck=[1, 0, 0], head=[2, 0, 3], ear_back=2, ear_l=4, ear_r=5, tail=[1, 0, 0], sway=[-1, -2, 2])),
    (YAWN, {}),
]
_YAWN_STEPS = [("fl", .26, .52, 1.3, -4.9, .9), ("fr", .50, .78, -1.4, -5.35, .9), ("br", 1.98, 2.18, 0, -1.4, .8), ("bl", 1.86, 2.36, .3, 3.6, .5),
               ("bl", 3.20, 3.42, 0, 0, 1.6), ("fr", 3.38, 3.56, 0, 0, 1.2), ("fl", 3.58, 3.76, 0, 0, 1.2), ("br", 3.82, 3.98, 0, 0, .9)]
_YAWN_LATE = {"chest": .03, "neck": .05, "head": .07, "ear_back": .06, "ear_l": .02, "ear_r": .03, "tail": [.04, .10, .16], "sway": [.03, .08, .13]}


def yawn_stretch(rig):
    def more(t):
        pull = track(t, [(1.05, 0.0), (1.4, 1.0), (1.62, .6), (1.76, 0.0)])            # the tremble of a good stretch
        gape = track(t, [(2.45, 0.0), (2.75, .7), (2.98, 1.0), (3.05, 0.0)])
        q, r = rough(t, 1.0, 13.0), rough(t, 2.6, 13.0)
        toes = track(t, [(1.9, 0.0), (2.4, 1.0), (3.2, 1.0), (3.4, 0.0)])               # the foot left behind rolls up on its toes
        return {**IDLE, "at": [0, -.22 + .12 * pull * q, 0], "body": [0, 0, .5 * pull * r], "hips": [0, 0, .9 * pull * q],
                "head": [-2 + 1.0 * gape * q, 0, 1.6 * gape * r], "jaw": 1.6 * gape * r, "ear_l": 5 * gape * q, "ear_r": -5 * gape * r,
                "feet": {"bl": [0, .9 * toes, 0]}, "toe": {"bl": 34.0 * toes}, "tail": [2, 0, 3 * pull * q]}
    role = Role(rig, _YAWN_KEYS, [(0.0, 0, 0, 0), (1.0, 0, 0, 0)], _YAWN_STEPS, _YAWN_LATE, more)
    return lambda t: posed(rig, role.stance(t))


# --- roll_back -----------------------------------------------------------------------------------------------------------
# Something in the dust smells wonderful. She goes over it twice with her nose, and then she must have it on her: the forelegs fold, the left cheek
# and shoulder go down into it and are pushed along by the hind legs, the rump stands a moment longer and topples after. Over onto her back; she
# wriggles, chest one way and hips the other, the legs going where they like. Then she just lies there with her paws folded and her mouth open. Back
# over the same side, onto her chest, forelegs, rump, and the dust shaken out of the coat from nose to tail.
ROLL = 7.4
_BACK = dict(at=[7.0, -9, -.6], body=[0, 0, 160], neck=[-8, 0, 0], head=[-14, 0, 150], jaw=8, ear_back=10, ear_l=96, ear_r=-64, hackle=-.72, tail=[98, -8, -8])
_ROLL_KEYS = [
    (0.00, {}),
    (0.30, dict(at=[0, -.9, -.4], body=[8, 0, 0], chest=[5, 4, 0], hips=[-5, 0, 0], neck=[32, 8, 0], head=[46, 12, 0], ear_back=-8, tail=[4, 0, 0])),
    (0.44, dict(at=[0, -1.3, -.6], body=[10, 0, 0], chest=[6, 3, 0], hips=[-6, 0, 0], neck=[37, 6, 0], head=[54, 9, 0], ear_back=-12, tail=[8, 0, 0])),
    (0.62, dict(at=[0, -1.4, -.6], body=[10, 0, 0], chest=[6, -4, 0], hips=[-6, 0, 0], neck=[36, -8, 0], head=[53, -12, 0], ear_back=-12, tail=[14, 4, 0])),
    (0.74, dict(at=[0, -1.3, -.6], body=[10, 0, 0], chest=[6, -4, 0], hips=[-6, 0, 0], neck=[34, -8, 0], head=[50, -10, 0], ear_back=-14, tail=[24, 10, 6])),
    (0.84, dict(at=[0, -1.5, -.7], body=[11, 0, 0], chest=[6, -4, 0], hips=[-6, 0, 0], neck=[37, -8, 0], head=[55, -10, 0], ear_back=-14, tail=[30, 14, 8])),
    (1.02, dict(at=[.2, -1.9, -.6], body=[12, 0, 3], chest=[6, -4, 2], hips=[-6, 0, -2], neck=[34, -8, 4], head=[47, -12, 16], ear_back=-4, tail=[36, 16, 10])),
    (1.34, dict(at=[1.2, -5.0, -1.4], body=[27, 0, 20], chest=[7, -8, 14], hips=[-12, 2, -14], neck=[14, -8, 10], head=[34, -14, 66], ear_back=16, tail=[44, 14, 8])),
    (1.66, dict(at=[2.6, -6.0, -3.0], body=[30, -4, 42], chest=[8, -10, 22], hips=[-14, 4, -28], neck=[4, -8, 8], head=[14, -16, 92], jaw=4, ear_back=24, ear_l=-24, tail=[52, 14, 6])),
    (1.86, dict(at=[3.2, -6.6, -3.4], body=[27, -4, 58], chest=[6, -8, 22], hips=[-12, 4, -26], neck=[0, -6, 6], head=[6, -14, 104], jaw=8, ear_back=30, ear_l=-26, hackle=-.4, tail=[58, 10, 4])),
    (2.14, dict(at=[5.2, -8.4, -1.6], body=[8, -2, 112], chest=[2, -4, 10], hips=[-4, 2, -16], neck=[-4, 0, 0], head=[-4, -6, 130], jaw=14, ear_back=82, ear_l=-20, ear_r=-30, hackle=-.72, tail=[80, 0, 0], sway=[6, 8, 6])),
    (2.27, dict(_BACK, at=[6.4, -8.8, -.9], body=[2, -1, 146], chest=[1, 0, 7], hips=[-1, 0, -10], neck=[-7, 0, 0], head=[-9, 0, 146], jaw=15, ear_back=82, ear_l=50)),
    (2.40, dict(_BACK, body=[-1, 0, 165], chest=[0, 3, 5], hips=[0, -3, -3], head=[-12, 4, 156], jaw=16)),
    (2.60, dict(_BACK, body=[0, 0, 156], chest=[0, 8, 6], hips=[0, -8, -6], head=[-14, 8, 148], jaw=12, sway=[-8, -8, -6])),
    (2.80, dict(_BACK, body=[0, 3, 164], chest=[0, -16, -12], hips=[0, 15, 11], neck=[-8, -10, 0], head=[-16, -14, 160], jaw=16, sway=[16, 16, 10])),
    (3.00, dict(_BACK, body=[0, -3, 154], chest=[0, 14, 11], hips=[0, -15, -11], neck=[-8, 9, 0], head=[-14, 12, 144], jaw=12, sway=[-16, -18, -12])),
    (3.26, dict(_BACK, body=[0, 5, 166], chest=[0, -20, -14], hips=[0, 19, 13], neck=[-9, -13, 0], head=[-18, -18, 164], jaw=20, sway=[18, 20, 14])),
    (3.42, dict(_BACK, body=[0, -2, 157], chest=[0, 10, 8], hips=[0, -11, -8], neck=[-8, 7, 0], head=[-14, 9, 146], jaw=14, sway=[-12, -16, -12])),
    (3.58, dict(_BACK, body=[0, 3, 163], chest=[0, -12, -8], hips=[0, 12, 8], neck=[-8, -8, 0], head=[-15, -10, 157], jaw=16, sway=[10, 14, 10])),
    (3.86, dict(_BACK, body=[0, -1, 158], chest=[0, 6, 4], hips=[0, -6, -4], neck=[-8, 4, 0], head=[-15, 6, 150], jaw=18, sway=[-5, -8, -6])),
    (4.16, dict(_BACK, body=[0, 0, 160], neck=[-10, 0, 0], head=[-20, 2, 152], jaw=25)),
    (4.96, dict(_BACK, body=[0, 0, 160], neck=[-10, 0, 0], head=[-21, 3, 153], jaw=26, sway=[4, 5, 4])),
    (5.16, dict(_BACK, body=[0, 0, 152], chest=[0, -4, -8], hips=[0, 2, 4], neck=[-2, -6, 0], head=[-4, -10, 126], jaw=8, ear_back=80, ear_l=60, ear_r=-50)),
    (5.28, dict(_BACK, at=[5.8, -8.8, -.5], body=[2, 0, 122], chest=[1, -5, -12], hips=[-2, 3, 10], neck=[3, -7, 0], head=[1, -12, 94], jaw=4, ear_back=80, ear_l=-20, ear_r=-20, hackle=-.55, tail=[84, 0, 0])),
    (5.42, dict(at=[4.0, -8.6, -.4], body=[4, 0, 84], chest=[2, -6, -14], hips=[-4, 4, 14], neck=[8, -8, 0], head=[6, -14, 56], jaw=0, ear_back=20, hackle=-.4, tail=[70, 6, 4], sway=[10, 8, 4])),
    (5.66, dict(at=[.4, -7.4, 0], body=[4, 0, 6], chest=[0, -2, -4], hips=[-2, 0, 6], neck=[14, 0, 0], head=[14, -4, 8], ear_back=6, tail=[40, 20, 14])),
    (5.80, dict(at=[0, -7.2, 0], body=[1, 0, -2], chest=[-2, 0, 0], neck=[8, 0, 0], head=[4, 0, 0], ear_back=2, tail=[30, 20, 14])),
    (6.02, dict(at=[0, -4.4, .8], body=[-17, 0, 1], chest=[2, 0, 0], hips=[-8, 0, 0], neck=[16, 0, 0], head=[8, 0, 0], ear_back=4, tail=[48, 18, 10])),
    (6.30, dict(at=[0, -1.4, -.8], body=[5, 0, 0], chest=[2, 0, 0], hips=[2, 0, 0], neck=[12, 0, 0], head=[14, 0, 0], ear_back=6, tail=[20, 16, 12])),
    (6.44, dict(at=[0, -1.2, -.2], body=[2, 0, 0], neck=[10, 0, 0], head=[14, 0, 0], ear_back=6, tail=[10, 4, 4])),
    (7.00, dict(at=[0, -.5, 0], body=[.5, 0, 0], neck=[4, 0, 0], head=[4, 0, 0], ear_back=0, tail=[3, 0, 0])),
    (ROLL, {}),
]
_ROLL_LATE = {"chest": .02, "neck": .03, "head": .04, "ear_back": .08, "jaw": .03, "tail": [.05, .11, .17], "sway": [.05, .11, .17], "hips": .05}
_ROLL_STEPS = [("fl", 2.5, 2.7, .3, -.5, 0), ("fr", 2.5, 2.7, -.3, -.5, 0), ("bl", 2.5, 2.7, .6, -1.8, 0), ("br", 2.5, 2.7, -.6, -1.8, 0),
               ("fl", 5.88, 6.02, 0, 0, .8), ("fr", 5.95, 6.10, 0, 0, .8), ("br", 6.10, 6.26, 0, 0, 1.6), ("bl", 6.20, 6.38, 0, 0, 1.6)]
_LIFTED = {"fl": (1.00, 1.79), "fr": (1.34, 1.90), "bl": (1.92, 2.26), "br": (1.78, 2.16)}
# going down, a foreleg folds past her trunk, not through it and not through the ground: (how far back its foot swings, its joint pushed out to her left, up)
_AROUND = {"fl": (6.4, 4.5, -.6), "fr": (-5.7, -1.4, -.5), "bl": (0, 0, 0), "br": (0, 0, 0)}
HEAD = ("neck", "head", "jaw")
_FOLDED = {"fl": [.8, 4.6, -2.6, 118], "fr": [-1.5, 5.4, -1.6, 132], "bl": [1.9, 4.2, -2.4, 62], "br": [-1.7, 2.8, -3.8, 84]}     # (on the body: place, paw)


def _lowest(rig, st, bones=("body", "chest", "hips")):
    """The lowest corner of these bones' boxes."""
    pose = {"body": {"position": st["at"], "rotation": st["body"]}, "chest": {"rotation": st["chest"]}, "hips": {"rotation": st["hips"]}, "neck": {"rotation": st["neck"]}}
    if "head" in bones:
        m, _ = rig.fk_world(pose, ("neck",))
        pose["head"] = {"rotation": rot(mat_mul(transpose(m["neck"]), euler(aimed(st["head"]))))}
        pose["jaw"] = {"rotation": [st["jaw"], 0, 0]}
    mats, origs = rig.fk_world(pose, bones)
    return min(rig.world_pt(mats, origs, b, q)[1] for b in bones for q in _corners(rig, b))


def _lowest_leg(rig, pose):
    bones = [f"leg_{f}_{k}" for f in FEET for k in ("1", "2", "paw")]
    mats, origs = rig.fk_world(pose, bones)
    return min(rig.world_pt(mats, origs, b, q)[1] for b in bones for q in _corners(rig, b))


def _corners(rig, b):
    out = []
    for c in rig.by_name[b]["cubes"]:
        m, p = euler(c.get("rotation", [0, 0, 0])), c.get("pivot", [0, 0, 0])
        for k in range(8):
            q = [o + n * (k >> i & 1) for i, (o, n) in enumerate(zip(c["origin"], c["size"]))]
            out.append(vadd(p, mat_vec(m, vsub(q, p))))
    return out


def _head_laid(rig, st, k):
    """Her head on the ground, not in it: the neck lifts it as much as it needs (k: how much of that is asked for)."""
    m, _ = rig.fk_world({"body": {"position": st["at"], "rotation": st["body"]}, "chest": {"rotation": st["chest"]}}, ("chest",))
    neck, up = mat_mul(m["chest"], euler(st["neck"])), [0, 1, 0]
    along = [-neck[i][2] for i in range(3)]
    axis = unit(cross(along, up))

    def lifted(a):
        c, n = math.cos(math.radians(a)), math.sin(math.radians(a))      # (a turn about the level line across the neck)
        frame = from_axes(axis, up, cross(axis, up))
        tilt = mat_mul(mat_mul(frame, [[1, 0, 0], [0, c, -n], [0, n, c]]), transpose(frame))
        return dict(st, neck=rot(mat_mul(transpose(m["chest"]), mat_mul(tilt, neck))))
    way = 1 if _lowest(rig, lifted(5), HEAD) > _lowest(rig, lifted(-5), HEAD) else -1
    lo, hi = 0.0, 80.0
    if _lowest(rig, st, HEAD) >= 0:
        return st
    for _ in range(14):
        mid = (lo + hi) / 2
        lo, hi = (lo, mid) if _lowest(rig, lifted(way * mid), HEAD) >= 0 else (mid, hi)
    return lifted(way * hi * k)


def shaken(t, t0, amp, rate=5.6, long=.62):
    """A shake that begins at t0, dies away and ends."""
    u = (t - t0) / long
    return amp * math.sin(2 * math.pi * rate * (t - t0)) * math.sin(math.pi * u ** .7) if 0 < u < 1 else 0.0


def roll_back(rig):
    def more(t):
        lies = ramp(t, 2.1, 2.5) * (1 - ramp(t, 5.0, 5.2))
        b = lies * math.sin(2 * math.pi * (t - 4.1) / .84) * ramp(t, 3.9, 4.2)           # breathing hard, quite happy
        w = [shaken(t, 6.42 + d, 1.0) for d in (0, .05, .10, .16, .22, .28, .34)]
        return {**IDLE, "at": [0, -.22 * (1 - lies), 0], "chest": [0, 0, 6 * w[2]], "body": [1.2 * b, 0, 3.0 * w[3]], "hips": [0, 0, 7 * w[4]], "neck": [2.5, 0, 6 * w[1]],
                "head": [-2 + 2 * b, 4 * w[1], 15 * w[0]], "jaw": 3 * b, "ear_l": 26 * w[1], "ear_r": 26 * w[1], "sway": [0 + 14 * w[4], IDLE["sway"][1] + 16 * w[5], IDLE["sway"][2] + 16 * w[6]]}
    role = Role(rig, _ROLL_KEYS, [(0.0, 0, 0, 0), (1.0, 0, 0, 0)], _ROLL_STEPS, _ROLL_LATE, more)

    def stance_at(t):
        st = role.stance(t)
        down = ramp(t, 1.2, 1.6) * (1 - ramp(t, 5.28, 5.54))            # she lies on the ground, neither over it nor in it
        if down:
            st["at"] = [st["at"][0], st["at"][1] + down * (.06 - _lowest(rig, st)), st["at"][2]]
        return _head_laid(rig, st, ramp(t, 1.05, 1.25) * (1 - ramp(t, 5.5, 5.8)))

    def held(t):
        def feet(pose, rest):
            out = {}
            for f, (a, b) in _LIFTED.items():
                up = ramp(t, a, b) if t < 5 else 1.0 * (t < 5.84)
                if up <= 0:
                    continue
                par, side = rig.legs[f]["parent"], rig.legs[f]["side"]
                m, o = rig.fk_world(pose, (par,))
                late = .07 if f[0] == "f" else .11
                now, then = role.stance(t), role.stance(max(0.0, t - late))
                word = "chest" if f[0] == "f" else "hips"
                lag = [(p - q) for p, q in zip(then[word], now[word])]                # the leg is still where the body was
                dx, dy, dz, curl = _FOLDED[f]
                paddle = ramp(t, 2.3, 2.7) * (1 - ramp(t, 3.7, 4.1)) * math.sin(2 * math.pi * 2.1 * t + {"fl": 0, "fr": 2.4, "bl": 1.3, "br": 4.0}[f])
                spot = vadd(rig.legs[f]["pw"], [dx - .12 * lag[2], dy + .9 * paddle, dz + .10 * lag[1] * side - 1.2 * paddle])
                pos = [p + (q - p) * up for p, q in zip(rest[f][0], rig.world_pt(m, o, par, spot))]
                far, out_, high = _AROUND[f]
                arc = math.sin(math.pi * up)
                pos[2] += far * arc
                if t < 5:
                    pos[1] = max(pos[1], 1.36 + 1.4 * ramp(up, 0, .2))
                pole = [p + (q - p) * up for p, q in zip(HOCK, mat_vec(m[par], [side * .1, 0, 1]))]
                pole = [pole[0] + out_ * arc, pole[1] + high * arc, pole[2]]
                out[f] = (pos, lambda shin, up=up, f=f, c=curl + 14 * paddle: blend_turn(blend_turn(mat_mul(shin, rest[f][1]), euler([45, 0, 0]), ramp(up, 0, .5)),
                                                                                             euler([c, 0, 0]), ramp(up, .3, 1)), pole)
            return out
        return feet

    legs = [f"leg_{f}_{k}" for f in FEET for k in ("1", "2", "paw")]
    under = posed(rig, stance_at(5.80))                                                  # her legs as she has them under her, lying on her chest

    def at(t):
        st = stance_at(t)
        pose = posed(rig, st, held(t))
        if 5.0 < t < 5.84:                       # still on her side she draws them in, then she rolls onto them, and they take her weight
            stood = posed(rig, st)
            for b in legs:
                a = .04 * ("b" in b[4:5]) + .03 * (b[5] == "r")
                turn = blend_turn(euler(pose[b]["rotation"]), euler(under[b]["rotation"]), ramp(t, 5.04 + a, 5.40 + a))
                pose[b] = {"rotation": rot(blend_turn(turn, euler(stood[b]["rotation"]), ramp(t, 5.62, 5.80)))}
            low = min(_lowest(rig, st), _lowest_leg(rig, pose))                         # (always lying on whatever of her is lowest)
            x, y, z = pose["body"]["position"]
            pose["body"]["position"] = [x, y - low * ramp(t, 5.04, 5.2) * (1 - ramp(t, 5.64, 5.82)), z]
        return pose
    return at


CLIPS = {"scratch_ear": (SCRATCH, scratch_ear), "yawn_stretch": (YAWN, yawn_stretch), "roll_back": (ROLL, roll_back)}


# --- into the maker ------------------------------------------------------------------------------------------------------
def make(rig, bake):
    """{name: clip} of the idle moments; bake is the maker's _bake_clip."""
    return {n: bake(rig, n, long, round(long * 40), story(rig), loop=False) for n, (long, story) in CLIPS.items()}


def into_plan(plan):
    """What the body plan must know of them."""
    c = plan["checks"]
    for n in CLIPS:
        c["feet_free"].append(n)
        c["tuck_ok"].append(n)
        c["switches"] += [["idle", n], [n, "idle"]]
    c["feet_up_ok"].update(scratch_ear=["l2"], roll_back="*")    # (at her ear; on her back)
    return plan
