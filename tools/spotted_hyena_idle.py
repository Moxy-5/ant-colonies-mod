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
          (2.18, .18, 4.3), (2.36, .165, 4.7), (2.525, .16, 4.9), (2.685, .17, 4.5), (2.855, .38, 4.4),
          (3.40, .16, 1.4)]            # (and one more by itself, when she has long stopped)
_KNEE = (1.1, -.80, 0)            # which way her knee points as she scratches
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
            pole = [p + (q - p) * up for p, q in zip(HOCK, _KNEE)]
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
_GAPE = dict(at=[0, -1.6, -3.9], body=[-9, 0, 0], chest=[-10, 0, 0], hips=[13, 0, 0], neck=[-18, 0, 0], head=[-38, 0, 0], jaw=41, ear_back=34, tail=[20, 12, 12])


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
    (3.00, _of(_GAPE, at=[0, -1.45, -4.1], neck=[-20, 0, 0], head=[-42, 0, -4], jaw=43)),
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
# wriggles, chest one way and hips the other, the legs going where they like. Then she just lies there with her paws folded and her mouth open: she
# breathes, one paw sinks, the tail beats once, her head lolls over. A little rock, and back over the same side, shoulder and hip on the ground all the
# way, onto her folded legs. She lies on her chest for a moment. Forelegs, rump, and the dust shaken out of the coat from nose to tail.
ROLL = 8.5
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
    (4.14, dict(_BACK, body=[0, 0, 160], neck=[-10, 0, 0], head=[-20, 2, 154], jaw=25)),
    (4.40, dict(_BACK, body=[0, 1, 161], chest=[0, -2, -2], neck=[-10, 2, 0], head=[-20, 6, 150], jaw=24, sway=[16, 20, 16])),
    (4.56, dict(_BACK, body=[0, 1, 160], chest=[0, -2, -2], neck=[-9, 6, 0], head=[-18, 14, 141], jaw=23, sway=[-10, -14, -12])),
    (4.80, dict(_BACK, body=[0, 1, 159], chest=[0, -3, -3], neck=[-8, 9, 0], head=[-16, 20, 133], jaw=22, sway=[3, 4, 3])),
    (4.98, dict(_BACK, body=[0, 1, 160], chest=[0, -3, -3], neck=[-8, 9, 0], head=[-15, 20, 133], jaw=20)),
    (5.18, dict(_BACK, body=[0, 0, 173], chest=[0, 3, 5], hips=[0, -3, -5], neck=[-8, 2, 0], head=[-14, 4, 154], jaw=10, ear_back=30, tail=[90, 6, 4])),       # a little rock
    (5.36, dict(_BACK, body=[0, 0, 146], chest=[0, -4, -10], hips=[0, 2, 7], neck=[-2, -4, 0], head=[-4, -8, 122], jaw=6, ear_back=82, ear_l=-10, ear_r=-40, hackle=-.6, tail=[88, 0, 0])),
    (5.57, dict(at=[4.0, -8.6, -.4], body=[0, 0, 98], chest=[1, -4, -12], hips=[-2, 3, 12], neck=[8, -8, 0], head=[4, -12, 74], jaw=2, ear_back=70, ear_l=-25, ear_r=-10, hackle=-.5, tail=[74, 4, 0], sway=[8, 6, 4])),
    (5.81, dict(at=[2.0, -7.05, -.2], body=[0, 0, 52], chest=[0, -3, -4], hips=[-2, 1, -9], neck=[14, -6, 0], head=[8, -10, 32], ear_back=52, ear_l=-20, hackle=-.35, tail=[58, 10, 6], sway=[10, 8, 6])),
    (6.06, dict(at=[0, -7.05, 0], body=[1, 0, 6], chest=[-2, -1, -3], hips=[-2, 0, -4], neck=[16, 0, 0], head=[8, -3, 4], ear_back=20, ear_l=-6, hackle=-.2, tail=[40, 18, 14], sway=[-6, 0, 4])),
    (6.20, dict(at=[0, -7.1, 0], body=[2, 0, -1], chest=[-2, 0, 0], hips=[-2, 0, 0], neck=[14, 0, 0], head=[6, 0, -2], ear_back=4, tail=[32, 18, 14])),
    (6.42, dict(at=[0, -7.1, 0], body=[1, 0, 0], chest=[-2, 0, 0], hips=[-2, 0, 0], neck=[6, 2, 0], head=[-3, 4, 3], ear_back=-6, jaw=3, tail=[28, 18, 14])),          # on her chest, quite pleased
    (6.60, dict(at=[0, -7.1, 0], body=[2, 0, 0], chest=[-2, 0, 0], hips=[-2, 0, 0], neck=[8, 1, 0], head=[0, 3, 2], ear_back=-4, jaw=2, tail=[28, 18, 14])),
    (6.68, dict(at=[0, -7.0, .5], body=[1, 0, 0], chest=[-1, 0, 0], hips=[-4, 0, 0], neck=[18, 0, 0], head=[14, 0, 0], ear_back=6, tail=[34, 16, 12])),
    (6.90, dict(at=[0, -4.6, .9], body=[-16, 0, 1], chest=[2, 0, 0], hips=[-6, 0, 0], neck=[12, 0, 0], head=[2, 0, 0], ear_back=4, tail=[48, 16, 10])),
    (7.16, dict(at=[0, -1.5, -.7], body=[4, 0, 0], chest=[1, 0, 0], hips=[2, 0, 0], neck=[13, 0, 0], head=[13, 0, 0], ear_back=6, tail=[22, 14, 10])),
    (7.32, dict(at=[0, -1.5, -.2], body=[2, 0, 0], neck=[12, 0, 0], head=[16, 0, 0], ear_back=6, tail=[14, 6, 4])),
    (7.96, dict(at=[0, -1.2, 0], body=[1, 0, 0], neck=[7, 0, 0], head=[8, 0, 0], ear_back=2, tail=[6, 2, 0])),
    (8.20, dict(at=[0, -.3, 0], neck=[1, 0, 0], head=[0, 0, 0], ear_back=-3, tail=[3, 0, 0])),
    (ROLL, {}),
]
_ROLL_LATE = {"chest": .02, "neck": .03, "head": .04, "ear_back": .08, "jaw": .03, "tail": [.05, .11, .17], "sway": [.05, .11, .17], "hips": .05}
_ROLL_STEPS = [("fl", 2.5, 2.7, .4, -.15, 0), ("fr", 2.5, 2.7, -.4, -.15, 0), ("bl", 2.5, 2.7, .6, -1.8, 0), ("br", 2.5, 2.7, -.6, -1.8, 0),
               ("br", 6.92, 7.06, -1.3, .4, 1.5), ("bl", 7.04, 7.18, 1.3, .4, 1.5), ("fr", 7.12, 7.25, -1.3, -.4, 1.2), ("fl", 7.22, 7.35, 1.3, -.4, 1.2),       # (a little wide, to shake)
               ("fl", 8.00, 8.13, 0, 0, .9), ("br", 8.09, 8.22, 0, 0, .9), ("fr", 8.18, 8.31, 0, 0, .9), ("bl", 8.25, 8.38, 0, 0, .9)]
_LIFTED = {"fl": (1.00, 1.79), "fr": (1.34, 1.90), "bl": (1.92, 2.26), "br": (1.78, 2.16)}
# going down, a foreleg folds past her trunk, not through it and not through the ground: (how far back its foot swings, its joint pushed out to her left, up)
_AROUND = {"fl": (6.4, 4.5, -.6), "fr": (-5.7, -1.4, -.5), "bl": (0, 0, 0), "br": (0, 0, 0)}
HEAD = ("neck", "head", "jaw")
_FOLDED = {"fl": [.6, 7.2, -1.4, 142], "fr": [-1.2, 7.8, -.8, 146], "bl": [1.9, 6.9, -3.0, 104], "br": [-1.7, 6.2, -3.8, 112]}     # (on the body: place, paw)
# the forelegs folded as flat as they go, to roll over: the paws come to lie where they will stand
_FLAT = ([75, 0, 0], [-155, 0, 0], [75, 0, 0])
_DRAWN_IN = {"fl": (5.22, 5.46), "fr": (5.36, 5.66)}
_UNDER_HER = {"fl": (6.10, 6.30), "fr": (6.24, 6.44)}
# the hind legs open towards her belly's side, the paws clear of her; the lower one is down first. There they stand, and she comes upright over them.
_OPENS = {"bl": (5.20, 5.54, 2.2), "br": (5.24, 5.72, 3.4)}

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


def _wave(t, t0, long, rate, late):
    """A shake as it reaches a part that is late by so much (of a swing): it swells, is there, and dies away."""
    u = (t - t0 - late / rate) / long
    return math.sin(2 * math.pi * rate * (t - t0) - 2 * math.pi * late) * min(1.0, u / .22) * min(1.0, (1 - u) / .45) if 0 < u < 1 else 0.0


_FRONT, _HIND = ("chest", "leg_fl_1", "leg_fl_2", "leg_fl_paw", "leg_fr_1", "leg_fr_2", "leg_fr_paw"), ("hips", "leg_bl_1", "leg_bl_2", "leg_bl_paw", "leg_br_1", "leg_br_2", "leg_br_paw")


def _spots(rig, pose, bones):
    """Every corner of these bones' boxes: (its place, bone, corner). A mane that lies flat is as thin as it lies."""
    mats, origs = rig.fk_world(pose, bones)
    out = []
    for b in bones:
        thin, piv = pose.get(b, {}).get("scale", [1, 1, 1])[1], rig.piv[b][1]
        for q in _corners(rig, b):
            q = [q[0], piv + (q[1] - piv) * thin, q[2]]
            out.append((rig.world_pt(mats, origs, b, q), b, q))
    return out


def _settled(rig, pose, w, legs=True):
    """Shoulders and hips both lie on the ground (that much of it, w): her height and her slope follow from it, legs and manes and all as they are."""
    front, hind = _FRONT + ("mane_chest",), (_HIND if legs else ("hips",)) + ("mane_back",)
    body, slope = pose["body"], 0.0
    y0, r0 = body["position"][1], euler(body["rotation"])
    for k in range(9):
        a, b = (min(p[0][1] for p in _spots(rig, pose, part)) for part in (front, hind))
        if k < 8:                                           # (a level turn across the world: it means the same whichever side of her is up)
            slope += .8 * max(-6.0, min(6.0, math.degrees(math.atan2(a - b, 11.0))))
        body["rotation"] = rot(mat_mul(euler([slope if k < 8 else slope * w, 0, 0]), r0))
        body["position"] = [body["position"][0], body["position"][1] + .02 - min(a, b), body["position"][2]]
    low = min(p[0][1] for p in _spots(rig, pose, front + hind))
    body["position"][1] = y0 + (body["position"][1] - y0) * w if w < 1 else body["position"][1] + .02 - low
    return pose


def _off_ground(rig, pose, bone, bones, along, lean=None, most=100.0, clear=.03):
    """That bone (a tail, an ear) is bent up until nothing of it is in the ground, whichever way she lies. along: the way it points, by itself; lean: the way
    it gives when it points straight down (none: always up behind her)."""
    par = rig.parent[bone]
    mats, _ = rig.fk_world(pose, (par,))
    own = euler(pose.get(bone, {}).get("rotation", [0, 0, 0]))
    world = mat_mul(mats[par], own)
    away = vadd(mat_vec(world, along), list(lean)) if lean else [0, 0, 1]
    axis = unit(cross(away, [0, 1, 0]))
    frame = from_axes(axis, [0, 1, 0], cross(axis, [0, 1, 0]))

    def low(a):
        c, n = math.cos(math.radians(a)), math.sin(math.radians(a))
        tilt = mat_mul(mat_mul(frame, [[1, 0, 0], [0, c, -n], [0, n, c]]), transpose(frame))
        pose[bone] = dict(pose.get(bone, {}), rotation=rot(mat_mul(transpose(mats[par]), mat_mul(tilt, world))))
        return min(p[0][1] for p in _spots(rig, pose, bones))
    if low(0) >= clear:
        return pose
    way = 1                                                 # (cross(away, up) as the axis: + lifts what points away)
    lo, hi = 0.0, 4.0                                       # (the first angle that clears it: farther round it may be in the ground again)
    while hi < most and low(way * hi) < clear:
        lo, hi = hi, min(most, hi + 4.0)
    for _ in range(12):
        mid = (lo + hi) / 2
        lo, hi = (lo, mid) if low(way * mid) >= clear else (mid, hi)
    low(way * hi)
    return pose


def _tail_lies(rig, pose, st):
    """The tail lies on the ground, never in it; no more does the ear she lies on."""
    _off_ground(rig, pose, "tail_1", ("tail_1", "tail_2", "tail_3"), [0, 0, 1])
    for ear in ("ear_l", "ear_r"):
        _off_ground(rig, pose, ear, (ear,), [0, 1, 0], (0, 0, .35))
    return pose


def roll_back(rig):
    def more(t):
        lies = ramp(t, 2.1, 2.5) * (1 - ramp(t, 5.0, 5.2))
        b = lies * math.sin(2 * math.pi * (t - 4.1) / .84) * ramp(t, 3.7, 4.1)           # breathing hard, quite happy
        w = {n: _wave(t, 7.34, .60, 5.0, late) for n, late in (("head", 0), ("neck", .15), ("chest", .33), ("body", .63), ("hips", .95), ("tail", 1.25))}
        barrel = 11 * w["body"]
        return {"at": [.6 * w["body"], -.22 * (1 - lies), 0], "chest": [2.6 * b, 0, 11 * w["chest"] - barrel], "body": [0, 0, barrel], "hips": [-2.0 * b, 0, 15 * w["hips"] - barrel],
                "neck": [2.5 + 1.5 * b, 0, 6 * w["neck"]], "head": [-2 + 2 * b, 5 * w["head"], 14 * w["head"]], "jaw": 3 * b, "ear_l": 26 * w["neck"], "ear_r": 26 * w["neck"], "tail": [2, 0, 0],
                "sway": [16 * w["tail"], IDLE["sway"][1] + 18 * w["tail"], IDLE["sway"][2] + 18 * w["tail"]]}
    role = Role(rig, _ROLL_KEYS, [(0.0, 0, 0, 0), (1.0, 0, 0, 0)], _ROLL_STEPS, _ROLL_LATE, more)

    def stance_at(t):
        st = role.stance(t)
        down = ramp(t, 1.2, 1.6) * (1 - ramp(t, 5.60, 5.84))            # she lies on the ground, neither over it nor in it
        if down:
            st["at"] = [st["at"][0], st["at"][1] + down * (.06 - _lowest(rig, st)), st["at"][2]]
        return _head_laid(rig, st, ramp(t, 1.05, 1.25) * (1 - ramp(t, 5.6, 5.9)))

    def held(t):
        def feet(pose, rest):
            out = {}
            for f, (a, b) in _LIFTED.items():
                up = ramp(t, a, b)
                if up <= 0:
                    continue
                par, side = rig.legs[f]["parent"], rig.legs[f]["side"]
                m, o = rig.fk_world(pose, (par,))
                late = .07 if f[0] == "f" else .11
                now, then = role.stance(t), role.stance(max(0.0, t - late))
                word = "chest" if f[0] == "f" else "hips"
                lag = [(p - q) for p, q in zip(then[word], now[word])]                # the leg is still where the body was
                dx, dy, dz, curl = _FOLDED[f]
                if f == "fr":                                     # (this one slowly sinks while she lies there)
                    sinks = ramp(t, 4.2, 4.95)
                    dy, dz, curl = dy - 1.6 * sinks, dz - 1.2 * sinks, curl - 34 * sinks
                paddle = ramp(t, 2.3, 2.7) * (1 - ramp(t, 3.7, 4.1)) * math.sin(2 * math.pi * 2.1 * t + {"fl": 0, "fr": 2.4, "bl": 1.3, "br": 4.0}[f])
                spot = vadd(rig.legs[f]["pw"], [dx - .12 * lag[2], dy + .9 * paddle, dz + .10 * lag[1] * side - 1.2 * paddle])
                pos = [p + (q - p) * up for p, q in zip(rest[f][0], rig.world_pt(m, o, par, spot))]
                far, out_, high = _AROUND[f]
                arc = math.sin(math.pi * up)
                pos[2] += far * arc
                pos[1] = max(pos[1], 1.36 + 1.4 * ramp(up, 0, .2))
                pole = [p + (q - p) * up for p, q in zip(HOCK, mat_vec(m[par], [side * .1, 0, 1]))]
                pole = [pole[0] + out_ * arc, pole[1] + high * arc, pole[2]]
                out[f] = (pos, lambda shin, up=up, f=f, c=curl + 14 * paddle: blend_turn(blend_turn(mat_mul(shin, rest[f][1]), euler([45, 0, 0]), ramp(up, 0, .5)),
                                                                                             euler([c, 0, 0]), ramp(up, .3, 1)), pole)
            return out
        return feet

    def lying(t):
        """The pose, but for how far she has rolled to the side."""
        st = stance_at(t)
        if t < 5.2:
            pose = posed(rig, st, held(t))
            return _tail_lies(rig, _settled(rig, pose, ramp(t, 2.0, 2.36)) if t > 2.0 else pose, st) if t > 1.5 else pose
        pose = posed(rig, st, held(5.2)) if t < UPRIGHT else posed(rig, st)
        for f in ("fl", "fr"):
            fold, out = ramp(t, *_DRAWN_IN[f]), ramp(t, *_UNDER_HER[f])
            for b, flat in zip((f"leg_{f}_1", f"leg_{f}_2", f"leg_{f}_paw"), _FLAT):
                own = euler(pose[b]["rotation"])
                pose[b] = {"rotation": rot(blend_turn(euler(flat), own, out) if out else blend_turn(own, euler(flat), fold))}
        w = 1 - ramp(t, 5.64, 5.90)                         # (from there on her feet bear her: she comes up, and does not go down again)
        if w:
            _settled(rig, pose, w, legs=False)
        return _tail_lies(rig, pose, st) if t < 6.5 else pose

    def hind(t, pose):
        """The hind paws go by their own way over the ground, from where they were over her belly to where they stand."""
        m, o = rig.fk_world(pose, ("hips",))
        aims = {}
        for f, (a, b, wide) in _OPENS.items():
            side, k = rig.legs[f]["side"], ramp(t, a, b)
            ground = vadd(rig.legs[f]["pw"], [.6 * side, 0, -1.8])
            spot, turned = above[f]
            at = rig.world_pt(m, o, "hips", spot)
            arc = math.sin(math.pi * k)
            belly = mat_vec(m["hips"], [0, -1, 0])
            pos = [p + (q - p) * k + wide * arc * c for p, q, c in zip(at, ground, belly)]
            pos[1] = max(pos[1], 1.36)
            aims[f] = (pos, blend_turn(mat_mul(m["hips"], turned), euler([0, 0, 0]), k))
        fore = {b: pose[b] for b in pose if b[:5] == "leg_f"}
        poles = {"bl": [.1, 0, 1], "br": [-.1, 0, 1]}
        rig.solve_legs(pose, {f: {"pos": q, "pole": poles[f]} for f, (q, _) in aims.items()})
        pose.update(fore)
        for f, (_, paw) in aims.items():
            mats, _ = rig.fk_world(pose, (f"leg_{f}_2",))
            pose[f"leg_{f}_paw"] = {"rotation": rot(mat_mul(transpose(mats[f"leg_{f}_2"]), paw))}
        return pose
    UPRIGHT = 6.10
    first = _settled(rig, posed(rig, stance_at(5.2), held(5.2)), 1.0, legs=False)
    m0, o0 = rig.fk_world(first, ("hips", "leg_bl_paw", "leg_br_paw"))
    above = {f: (mat_vec(transpose(m0["hips"]), vsub(rig.world_pt(m0, o0, f"leg_{f}_paw", rig.piv[f"leg_{f}_paw"]), o0["hips"])),
                 mat_mul(transpose(m0["hips"]), m0[f"leg_{f}_paw"])) for f in ("bl", "br")}

    # over her side she rolls, she does not slide: what lies on the ground stays where it is, there and back
    step = 1 / 120

    def rolled(a, b):
        xs, last = [0.0], None
        for i in range(round((b - a) / step) + 1):
            pose = lying(a + i * step)
            pose["body"]["position"][0] = 0.0
            if last:
                now = [min(_spots(rig, pose, part), key=lambda p: p[0][1]) for part in (_FRONT + ("mane_chest",), ("hips", "mane_back"))]
                if a < 2:
                    now = now[:1]                           # (going down it is the shoulder she rolls over)
                elif now[1][0][1] > .4:                     # (her rump is up already)
                    now = now[:1]
                xs.append(xs[-1] + sum(rig.world_pt(*last, n, q)[0] - p[0] for p, n, q in now) / len(now))
            last = rig.fk_world(pose, _FRONT + _HIND + ("mane_chest", "mane_back"))
        n = len(xs) - 1
        return [sum(xs[max(0, min(n, i + k))] for k in range(-4, 5)) / 9 for i in range(n + 1)]
    DOWN, UP = (1.70, 2.42), (5.18, 6.20)
    down, up = rolled(*DOWN), rolled(*UP)
    x0 = role.stance(DOWN[0])["at"][0]
    there = x0 + down[-1] - down[0] + 3.0
    rest = there + up[-1] - up[0]                          # what is left over is given back little by little on the way
    print("she rolls to x", round(there, 2), "and back to", round(rest, 2))

    def at(t):
        pose = lying(t)
        x = pose["body"]["position"][0]
        for (a, b), xs, start in ((DOWN, down, x0), (UP, up, there)):
            if a <= t <= b:
                i = (t - a) / step
                k = min(len(xs) - 2, int(i))
                x = start + xs[k] + (xs[k + 1] - xs[k]) * (i - k) - xs[0]
                if start == x0:
                    x += 3.0 * ramp(t, a, b)
                else:
                    x -= rest * ramp(t, a, 5.66)
        if 5.46 < t < 5.95:                                 # (the ear she lay on opens slowly)
            pose["ear_l"] = {"rotation": rot(blend_turn(euler(lying(5.46)["ear_l"]["rotation"]), euler(pose["ear_l"]["rotation"]), ramp(t, 5.46, 5.95)))}
        if DOWN[1] < t < UP[0]:
            x = there + (role.stance(t)["at"][0] - 7.0)
        pose["body"]["position"][0] = x
        return hind(t, pose) if 5.2 <= t < 6.62 else pose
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
