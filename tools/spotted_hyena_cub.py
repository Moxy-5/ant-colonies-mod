"""The hyena cub's own idle moments (2026-12-23, docs/plans/idle-moments.md, "The cub's own"): cub_shy, cub_doze, cub_whoop, cub_stick.

Written with the words of tools/spotted_hyena_idle.py ("head": [pitch, yaw, tilt], tilt + : left ear down), in the model's own px (the game draws the
cub at 0.55 of it). Each starts and ends in idle at 0.00 s. A baby: quick, bouncy, clumsy, the head and the tail too big for the rest.
The stick of cub_stick is no part of the model: stick_at(rig)(t) says where it is (centre, turn), in the mouth or free; prop() draws it.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import blend_turn, euler, mat_mul, mat_vec, rot, transpose, turn_x, turn_y, vadd, vsub  # noqa: E402
from spotted_hyena_hunt import FEET, track  # noqa: E402
from spotted_hyena_idle import _FLAT, _settled, _spots, _tail_lies, posed, ramp, shaken  # noqa: E402
from spotted_hyena_meet import Part, pulse  # noqa: E402

CUB = .55
FALL = 9.81 * 16 / CUB               # what falls beside it, falls as fast as anything else (its own px a second, squared)
STILL = [(0.0, 0, 0, 0), (1.0, 0, 0, 0)]


def sniffed(t, *at):
    """Quick little pulls of the nose."""
    return sum(pulse(t, a, .13) for a in at)


# --- cub_shy -------------------------------------------------------------------------------------------------------------
# The grass waves. Somebody! Ears flat, it makes itself small and bows, twice quickly and once very deep, as one does before one's elders. No answer.
# One ear comes up, then a paw goes forward, and it stretches its neck as far as it goes to smell who that is. The wind blows: back it goes with all four
# feet at once, and stands there stiff. Still nothing. Oh well: chest out, tail up, a snort. It has seen that one off, and walks back to its place.
SHY = 5.6
GUSTS = [(.05, 1.3, 1.0), (3.06, 1.1, 1.5)]            # the wind in the grass: when, how long, how strong
_SHY = [
    (0.00, {}),
    (0.24, dict(at=[0, .1, .5], body=[-2, 0, 0], neck=[-14, 0, 0], head=[2, 0, 0], ear_back=-16, tail=[4, 0, 0])),
    (0.58, dict(at=[0, .1, .5], body=[-2, 0, 0], neck=[-14, 0, 0], head=[2, 0, 9], ear_back=-18, tail=[2, 0, 0])),
    (0.86, dict(at=[0, -3.4, 1.8], body=[7, 0, 0], chest=[2, 0, 0], hips=[-9, 0, 0], neck=[14, 0, 0], head=[-8, 0, 0], ear_back=58, hackle=-.3, tail=[-20, -14, -8])),
    (1.02, dict(at=[0, -3.5, 1.8], body=[8, 0, 0], chest=[2, 0, 0], hips=[-9, 0, 0], neck=[12, 0, 0], head=[-10, 0, 0], ear_back=58, hackle=-.3, tail=[-22, -14, -8])),
    (1.14, dict(at=[0, -3.9, 1.4], body=[11, 0, 0], chest=[6, 0, 0], hips=[-10, 0, 0], neck=[32, 0, 0], head=[30, 0, 0], ear_back=54, hackle=-.3, tail=[-18, -14, -8])),
    (1.28, dict(at=[0, -3.3, 1.8], body=[7, 0, 0], chest=[1, 0, 0], hips=[-9, 0, 0], neck=[8, 0, 0], head=[-12, 0, 0], ear_back=58, hackle=-.3, tail=[-22, -14, -8])),
    (1.41, dict(at=[0, -3.9, 1.4], body=[11, 0, 0], chest=[6, 0, 0], hips=[-10, 0, 0], neck=[33, 0, 0], head=[32, 0, 0], ear_back=54, hackle=-.3, tail=[-18, -14, -8])),
    (1.55, dict(at=[0, -3.3, 1.8], body=[7, 0, 0], chest=[1, 0, 0], hips=[-9, 0, 0], neck=[8, 0, 0], head=[-12, 0, 0], ear_back=58, hackle=-.3, tail=[-22, -14, -8])),
    (1.78, dict(at=[0, -4.4, 1.0], body=[15, 0, 0], chest=[7, 0, 0], hips=[-12, 0, 0], neck=[31, 0, 0], head=[34, 0, 0], ear_back=50, hackle=-.3, tail=[-12, -12, -8])),
    (2.00, dict(at=[0, -4.4, 1.0], body=[15, 0, 0], chest=[7, 0, 0], hips=[-12, 0, 0], neck=[31, 0, 0], head=[34, 0, 0], ear_back=50, hackle=-.3, tail=[-12, -12, -8])),
    (2.22, dict(at=[0, -3.6, 1.6], body=[8, 0, 0], chest=[2, 0, 0], hips=[-9, 0, 0], neck=[14, 0, 0], head=[-6, 0, 7], ear_back=40, ear_l=0, hackle=-.2, tail=[-14, -10, -4])),
    (2.50, dict(at=[0, -3.5, 1.5], body=[8, 0, 0], chest=[2, 0, 0], hips=[-9, 0, 0], neck=[14, 0, 0], head=[-6, 0, 10], ear_back=18, hackle=-.1, tail=[-8, -6, 0])),
    (2.86, dict(at=[0, -3.0, -3.2], body=[5, 0, 0], chest=[2, 0, 0], hips=[-4, 0, 0], neck=[8, 0, 0], head=[-2, 0, 0], ear_back=20, tail=[8, 0, 0])),
    (3.18, dict(at=[0, -3.0, -4.6], body=[5, 0, 0], chest=[3, 0, 0], hips=[-3, 0, 0], neck=[8, 0, 0], head=[-4, 0, 0], ear_back=14, tail=[14, 2, 0])),
    (3.24, dict(at=[0, -4.2, -2.6], body=[3, 0, 0], chest=[0, 0, 0], hips=[-8, 0, 0], neck=[4, 0, 0], head=[-4, 0, 0], ear_back=44, tail=[24, 4, 0])),
    (3.36, dict(at=[0, .6, 2.2], body=[-7, 0, 0], chest=[-3, 0, 0], hips=[6, 0, 0], neck=[-14, 0, 0], head=[-2, 0, 0], jaw=8, ear_back=40, hackle=.2, tail=[52, 22, 10])),
    (3.50, dict(at=[0, -2.4, 5.4], body=[-5, 0, 0], chest=[0, 0, 0], hips=[-5, 0, 0], neck=[-8, 0, 0], head=[4, 0, 0], jaw=6, ear_back=6, hackle=.28, tail=[70, 26, 14])),
    (3.62, dict(at=[0, -1.4, 5.0], body=[-3, 0, 0], chest=[0, 0, 0], hips=[-3, 0, 0], neck=[-14, 0, 0], head=[2, 0, 0], jaw=2, ear_back=-20, hackle=.28, tail=[72, 26, 14])),
    (4.02, dict(at=[0, -1.4, 5.0], body=[-3, 0, 0], chest=[0, 0, 0], hips=[-3, 0, 0], neck=[-14, 0, 0], head=[3, 0, 0], jaw=2, ear_back=-20, hackle=.28, tail=[72, 26, 14])),
    (4.28, dict(at=[0, -.35, 4.6], body=[-5, 0, 0], chest=[-4, 0, 0], hips=[4, 0, 0], neck=[-27, 0, 0], head=[-10, 0, 0], ear_back=-12, hackle=.16, tail=[84, 14, 4])),
    (4.44, dict(at=[0, -.5, 4.4], body=[-4, 0, 0], chest=[-3, 0, 0], hips=[4, 0, 0], neck=[-20, 0, 0], head=[6, 0, 0], jaw=2, ear_back=-8, hackle=.16, tail=[88, 14, 4])),
    (4.60, dict(at=[0, -.35, 4.4], body=[-5, 0, 0], chest=[-4, 0, 0], hips=[4, 0, 0], neck=[-27, 0, 0], head=[-14, 0, 0], ear_back=-12, hackle=.1, tail=[86, 14, 4], sway=[12, 10, 8])),
    (5.14, dict(at=[0, .1, .4], body=[-1, 0, 0], chest=[-2, 0, 0], neck=[-12, 0, 0], head=[-6, 0, 0], ear_back=-8, tail=[58, 12, 4], sway=[-12, -10, -6])),
    (SHY, {}),
]
_SHY_STEPS = [("fr", 2.52, 2.76, -.2, -3.4, 1.6),
              ("fr", 3.25, 3.47, -.8, 4.2, 2.6), ("fl", 3.25, 3.48, .8, 4.6, 2.8), ("bl", 3.27, 3.50, .7, 4.6, 2.2), ("br", 3.27, 3.49, -.7, 4.2, 2.2),
              ("fl", 4.62, 4.80, 0, 0, 2.2), ("br", 4.72, 4.90, 0, 0, 2.0), ("fr", 4.86, 5.04, 0, 0, 2.2), ("bl", 4.98, 5.16, 0, 0, 2.0)]


def cub_shy(rig):
    def more(t):
        n = sniffed(t, 2.90, 3.03)
        return {"at": [0, 0, -.5 * n], "head": [-5 * n, 0, 0], "jaw": 3 * n, "ear_l": 6 * n}
    p = Part(rig, _SHY, STILL, _SHY_STEPS, more)
    return lambda t: posed(rig, p.stance(t))


# --- cub_doze ------------------------------------------------------------------------------------------------------------
# It sits down, just for a moment. The head sinks, the ears hang, it breathes slower and slower: up with a jerk, wide awake. Not for long. This time all
# of it leans, a little back, further, and over it goes on its side, softly, legs out. That wakes it. Up at once, and a look round: did anybody see that?
DOZE = 7.4
_SITS = dict(at=[0, -4.4, 1.6], body=[-34, 0, 0], chest=[14, 0, 0], hips=[-8, 0, 0], neck=[13, 0, 0], head=[0, 0, 0], tail=[70, 24, 14])
_LIES = dict(at=[10.4, -9.4, .6], body=[0, 0, 88], chest=[2, 0, 2], hips=[-3, 0, 2], neck=[6, 0, 0], head=[8, 0, 84], jaw=2, ear_back=10, hackle=-.4, tail=[40, 4, 0])


def _of(pose, **kw):
    return {**pose, **kw}


_DOZE = [
    (0.00, {}),
    (0.16, dict(at=[0, -.5, -.4], body=[3, 0, 0], neck=[5, 0, 0], head=[6, 0, 0])),
    (0.46, _of(_SITS, at=[0, -4.7, 1.5])),
    (0.60, _SITS),
    (0.80, _of(_SITS, head=[-3, 0, 0], ear_back=-4)),
    (1.70, _of(_SITS, at=[0, -4.8, 1.2], body=[-31, 0, 2], chest=[20, 0, 0], neck=[38, 0, 0], head=[44, 0, 6], ear_back=8, ear_l=26, ear_r=-26, tail=[62, 26, 16])),
    (1.92, _of(_SITS, at=[0, -5.0, 1.2], body=[-31, 0, 2], chest=[21, 0, 0], neck=[41, 0, 0], head=[50, 0, 7], ear_back=8, ear_l=28, ear_r=-28, tail=[62, 26, 16])),
    (2.02, _of(_SITS, at=[0, -3.8, 1.5], body=[-37, 0, 0], chest=[9, 0, 0], neck=[-6, 0, 0], head=[-15, 0, 0], jaw=3, ear_back=-20)),
    (2.12, _of(_SITS, at=[0, -4.2, 1.3], chest=[12, 0, 0], neck=[4, 0, 0], head=[-5, 0, 0], ear_back=-18)),
    (2.50, _of(_SITS, chest=[12, 0, 0], neck=[4, 0, 0], head=[-4, 0, 0], ear_back=-14)),
    (3.20, _of(_SITS, at=[.7, -4.8, 1.2], body=[-31, 0, 7], chest=[17, 0, 3], neck=[30, 0, 0], head=[32, 0, 20], ear_back=6, ear_l=22, ear_r=-20, tail=[62, 26, 16])),
    (3.42, _of(_SITS, at=[.5, -4.7, 1.2], body=[-31, 0, 5], chest=[17, 0, 2], neck=[28, 0, 0], head=[28, 0, 14], ear_back=6, ear_l=24, ear_r=-22, tail=[62, 26, 16])),
    (3.90, _of(_SITS, at=[1.9, -5.3, 1.0], body=[-28, 0, 21], chest=[19, 0, 6], neck=[36, 0, 0], head=[38, 0, 44], ear_back=8, ear_l=28, ear_r=-28, tail=[60, 26, 16])),
    (4.18, _of(_LIES, at=[9.9, -8.8, .8], body=[-4, 0, 86], neck=[14, 0, 0], head=[16, 0, 76])),
    (4.26, _LIES),
    (4.62, _LIES),
    (4.72, _of(_LIES, neck=[-4, 0, -14], head=[-6, 0, 42], ear_back=-14, tail=[48, 4, 0])),
    (4.98, _of(_LIES, neck=[-4, 0, -14], head=[-4, 0, 36], ear_back=-16, tail=[48, 4, 0])),
    (5.18, dict(at=[5.4, -6.4, .2], body=[0, 0, 52], chest=[0, 0, -4], hips=[-2, 0, -9], neck=[4, 0, 0], head=[2, 0, 18], ear_back=4, hackle=-.3, tail=[48, 10, 6])),
    (5.36, dict(at=[.6, -6.0, .3], body=[-2, 0, 7], chest=[0, 0, 0], hips=[-3, 0, -3], neck=[8, 0, 0], head=[4, 0, 2], ear_back=2, hackle=-.1, tail=[44, 14, 8])),
    (5.56, dict(at=[0, -4.4, .8], body=[-13, 0, 0], hips=[-5, 0, 0], neck=[6, 0, 0], head=[0, 0, 0], tail=[48, 14, 8])),
    (5.76, dict(at=[0, .1, -.3], body=[1, 0, 0], neck=[-8, 0, 0], head=[-4, 0, 0], ear_back=-14, tail=[30, 10, 6])),
    (5.92, dict(at=[.2, 0, 0], chest=[0, 8, 0], neck=[-12, 34, 0], head=[-4, 62, 0], ear_back=-18, tail=[20, 6, 4])),
    (6.34, dict(at=[.2, 0, 0], chest=[0, 8, 0], neck=[-12, 34, 0], head=[-4, 64, 0], ear_back=-18, tail=[18, 6, 4])),
    (6.52, dict(at=[-.2, 0, 0], chest=[0, -8, 0], neck=[-12, -34, 0], head=[-4, -62, 0], ear_back=-18, tail=[18, 6, 4])),
    (6.92, dict(at=[-.2, 0, 0], chest=[0, -8, 0], neck=[-12, -34, 0], head=[-4, -64, 0], ear_back=-18, tail=[18, 6, 4])),
    (DOZE, {}),
]
_DOZE_STEPS = [("br", .10, .28, -.5, -4.8, 1.4), ("bl", .24, .42, .5, -4.8, 1.4),
               ("br", 4.3, 4.4, 0, 0, 0), ("bl", 4.3, 4.4, 0, 0, 0)]      # (the last two while it lies: from there on their ways are told below)
# It tips over its left feet: they stay where they are, and the legs end straight out from the belly, the right ones on top. Up again the hind paws go down
# on the belly's side first, and the trunk comes up over them; the forelegs are folded under it meanwhile. [(t, place of the ankle)], stage px
_DOZE_FEET = {
    "fl": [(3.80, None), (4.16, [.4, 1.9, -8.0]), (5.04, [.4, 1.9, -8.0]), (5.20, None)],
    "fr": [(3.72, None), (3.94, [-1.4, 5.4, -7.2]), (4.18, [.4, 4.3, -8.6]), (5.04, [.4, 4.3, -8.6]), (5.20, None)],
    "bl": [(3.80, None), (4.16, [-.4, 1.9, 2.6]), (4.76, [-.4, 1.9, 2.6]), (4.90, [1.6, 2.4, 4.8]), (5.04, [3.0, 1.36, 6.2]), (5.62, [3.0, 1.36, 6.2]), (5.70, [2.8, 2.4, 7.2]), (5.78, None)],
    "br": [(3.72, None), (3.94, [-3.0, 3.6, 1.4]), (4.18, [-.4, 4.3, 2.6]), (4.80, [-.4, 4.3, 2.6]), (5.02, [-.8, 3.4, 4.8]), (5.22, [-3.1, 1.36, 6.2]), (5.46, [-3.1, 1.36, 6.2]), (5.54, [-2.8, 2.4, 7.2]), (5.62, None)],
}
# which way a hind knee points, as the body sees it: up beside the flank when it sits, forward as it falls; while the leg lies out straight, where nobody
# can see it, it changes over to backwards, the way it stands
_SAT_KNEE, _LAIN_KNEE = [.42, 1.0, -.6], [.05, .55, -1.0]


def cub_doze(rig):
    def more(t):
        slow = ramp(t, .6, 1.0) * (1 - ramp(t, 4.0, 4.2))
        b = slow * math.sin(2 * math.pi * (1.05 * t - .06 * t * t))          # breath, slower and slower
        return {"at": [0, .16 * b, 0], "chest": [1.6 * b, 0, 0], "neck": [-1.0 * b, 0, 0]}
    p = Part(rig, _DOZE, STILL, _DOZE_STEPS, more)

    def knee(f, t, m):
        side = rig.legs[f]["side"]
        if f[0] == "f" or t > 4.6:
            return [.1 * side, 0, 1]
        sat, lain = ramp(t, .16, .44) * (1 - ramp(t, 4.18, 4.58)), ramp(t, 3.72, 4.05)
        own = [a + (b - a) * lain for a, b in zip(_SAT_KNEE, _LAIN_KNEE)]
        own[0] += (-.7 if t > 4 and f == "bl" else .7) * math.sin(math.pi * sat)     # (it goes round the outside; the leg it lies on, the inside)
        return [a + (b - a) * sat for a, b in zip([.1 * side, 0, 1], mat_vec(m, [own[0] * side, *own[1:]]))]

    def at(t):
        st = p.stance(t)
        lean = euler(st["body"])
        pose = posed(rig, st, lambda _, rest: {f: (rest[f][0], lambda shin, f=f: mat_mul(shin, rest[f][1]), knee(f, t, lean)) for f in ("bl", "br")})
        if not 3.7 < t < 5.9:
            return pose
        own = {f: vadd(rig.legs[f]["pw"], st["feet"].get(f, [0, 0, 0])) for f in FEET}
        lies = ramp(t, 3.95, 4.18) * (1 - ramp(t, 5.02, 5.24))
        rolled = ramp(t, 3.85, 4.15) * (1 - ramp(t, 4.78, 5.10))        # the paws hang as the body lies
        for _ in range(2):
            if lies:
                _settled(rig, pose, lies, legs=False)
            m, _o = rig.fk_world(pose, ("body",))
            targets = {}
            for f in FEET:
                keys = [(k, q or own[f]) for k, q in _DOZE_FEET[f]]
                targets[f] = {"pos": track(t, keys) if keys[0][0] < t < keys[-1][0] else own[f], "pole": knee(f, t, m["body"])}
            rig.solve_legs(pose, targets)
            low = min(q[1] for q, _b, _q in _spots(rig, pose, [f"leg_{f}_1" for f in FEET]))
            if low >= .02 or not lies:
                break
            pose["body"]["position"][1] += (.03 - low) * lies
            lies = 0                                         # (the thigh it lies on bears it)
        for f in FEET:
            mats, _o = rig.fk_world(pose, (f"leg_{f}_2",))
            toe = 24 * pulse(t, _DOZE_FEET[f][-3][0], _DOZE_FEET[f][-1][0] - _DOZE_FEET[f][-3][0]) if f[0] == "b" else 0.0
            paw = blend_turn(euler([toe, 0, 0]), mat_mul(m["body"], euler([14, 0, 0])), rolled)
            pose[f"leg_{f}_paw"] = {"rotation": rot(mat_mul(transpose(mats[f"leg_{f}_2"]), paw))}
        for f, a in (("fl", 5.22), ("fr", 5.30)):
            k = ramp(t, a - .58, a - .20) * (1 - ramp(t, a, a + .20))
            for b, flat in zip((f"leg_{f}_1", f"leg_{f}_2", f"leg_{f}_paw"), _FLAT):
                pose[b] = {"rotation": rot(blend_turn(euler(pose[b]["rotation"]), euler(flat), k))}
        return _tail_lies(rig, pose, st)
    return at


# --- cub_whoop -----------------------------------------------------------------------------------------------------------
# The big ones call so that all the land hears it. That it can do too. Nose down to the ground as they do it, a breath that fills it to the tail, and up
# comes the head: a call so small, and so much push in it, that it takes its own forefeet off the ground. It is down again and stands stock-still. Who was
# that? A look over one shoulder, over the other. It listens after it, head on one side.
WHOOP = 5.6
_WHOOP = [
    (0.00, {}),
    (0.28, dict(at=[0, .2, .4], body=[-2, 0, 0], neck=[-12, 0, 0], head=[-6, 0, 0], ear_back=-14, tail=[14, 4, 0])),
    (0.50, dict(at=[0, .2, .4], body=[-2, 0, 0], neck=[-12, 0, 0], head=[-6, 0, 0], ear_back=-14, tail=[16, 4, 0])),
    (0.86, dict(at=[0, -2.0, -.4], body=[12, 0, 0], chest=[7, 0, 0], hips=[-8, 0, 0], neck=[34, 0, 0], head=[44, 0, 0], ear_back=8, tail=[30, 10, 4])),
    (1.06, dict(at=[0, -2.2, -.3], body=[13, 0, 0], chest=[7, 0, 0], hips=[-8, 0, 0], neck=[35, 0, 0], head=[46, 0, 0], ear_back=10, tail=[32, 10, 4])),
    (1.48, dict(at=[0, -1.0, .9], body=[10, 0, 0], chest=[-2, 0, 0], hips=[-12, 0, 0], neck=[42, 0, 0], head=[50, 0, 0], jaw=3, ear_back=20, hackle=.2, tail=[46, 16, 8])),
    (1.66, dict(at=[0, -2.8, 1.2], body=[9, 0, 0], chest=[0, 0, 0], hips=[-12, 0, 0], neck=[42, 0, 0], head=[48, 0, 0], jaw=2, ear_back=28, hackle=.2, tail=[48, 16, 8])),
    (1.86, dict(at=[0, .2, .6], body=[-12, 0, 0], chest=[-9, 0, 0], hips=[4, 0, 0], neck=[-16, 0, 0], head=[-34, 0, 0], jaw=24, ear_back=44, hackle=.24, tail=[60, 26, 18])),
    (2.00, dict(at=[0, 1.6, 1.4], body=[-20, 0, 0], chest=[-9, 0, 0], hips=[8, 0, 0], neck=[-20, 0, 0], head=[-46, 0, 0], jaw=32, ear_back=48, hackle=.24, tail=[68, 30, 22])),
    (2.26, dict(at=[0, 1.5, 1.4], body=[-19, 0, 0], chest=[-9, 0, 0], hips=[8, 0, 0], neck=[-20, 0, 0], head=[-44, 0, 0], jaw=30, ear_back=46, hackle=.22, tail=[66, 30, 22])),
    (2.42, dict(at=[0, -1.9, -.3], body=[4, 0, 0], chest=[2, 0, 0], hips=[-3, 0, 0], neck=[6, 0, 0], head=[8, 0, 0], jaw=6, ear_back=24, hackle=.1, tail=[44, 18, 12])),
    (2.56, dict(at=[0, -.6, .2], body=[0, 0, 0], neck=[-10, 0, 0], head=[0, 0, 0], jaw=-2, ear_back=-20, tail=[30, 12, 8])),
    (3.02, dict(at=[0, -.6, .2], body=[0, 0, 0], neck=[-10, 0, 0], head=[0, 0, 0], jaw=-2, ear_back=-20, tail=[28, 12, 8])),
    (3.18, dict(at=[.4, -.5, .2], body=[0, 0, 1], chest=[0, 12, 0], neck=[-10, 42, 0], head=[-2, 84, 0], jaw=-2, ear_back=-16, tail=[26, 10, 6], sway=[-6, -4, -2])),
    (3.58, dict(at=[.4, -.5, .2], body=[0, 0, 1], chest=[0, 12, 0], neck=[-10, 42, 0], head=[-2, 86, 0], jaw=-2, ear_back=-16, tail=[26, 10, 6], sway=[-6, -4, -2])),
    (3.80, dict(at=[-.4, -.5, .2], body=[0, 0, -1], chest=[0, -12, 0], neck=[-10, -42, 0], head=[-2, -84, 0], jaw=-2, ear_back=-16, tail=[26, 10, 6], sway=[6, 4, 2])),
    (4.18, dict(at=[-.4, -.5, .2], body=[0, 0, -1], chest=[0, -12, 0], neck=[-10, -42, 0], head=[-2, -86, 0], jaw=-2, ear_back=-16, tail=[26, 10, 6], sway=[6, 4, 2])),
    (4.44, dict(at=[0, .1, 0], neck=[-12, 0, 0], head=[-2, 0, 24], jaw=0, ear_back=-20, tail=[30, 10, 6])),
    (4.98, dict(at=[0, .1, 0], neck=[-12, 0, 0], head=[-2, 0, 27], jaw=0, ear_back=-20, tail=[34, 10, 6])),
    (WHOOP, {}),
]
_WHOOP_STEPS = [("fl", .54, .72, .8, -1.2, 1.2), ("fr", .66, .84, -.8, -1.2, 1.2), ("fl", 1.84, 2.38, .3, -.4, 6.6), ("fr", 1.87, 2.41, -.3, -.4, 6.2),
                ("fl", 5.02, 5.18, 0, 0, 1.2), ("fr", 5.14, 5.30, 0, 0, 1.2)]


def cub_whoop(rig):
    def more(t):
        full = ramp(t, 1.1, 1.5) * (1 - ramp(t, 1.7, 1.84))
        call = ramp(t, 1.90, 2.0) * (1 - ramp(t, 2.24, 2.34))
        q = math.sin(2 * math.pi * 11 * t)
        return {"at": [0, .12 * full * q, 0], "head": [1.5 * call * q, 0, 0], "jaw": 3 * call * q, "chest": [.6 * full * q, 0, 0]}
    p = Part(rig, _WHOOP, STILL, _WHOOP_STEPS, more)
    return lambda t: posed(rig, p.stance(t))


# --- cub_stick -----------------------------------------------------------------------------------------------------------
# Its stick. It shakes it dead, and hops with it, very proud. Then it must be thrown, too: up it goes, and where is it? On its nose. The cub does not
# move, squinting at it. It slides off and lies there. They look at each other. The rump goes up, wiggles: a pounce, both paws and the mouth, and it is
# its stick again.
STICK = 6.6
LONG, THICK = 9.0, .8                 # the stick
GRIP = [0, 14.75, -17.05]             # where it is in the mouth (the head at rest), crosswise in the front teeth
TOSS, ONNOSE, OFF, GONE, TAKEN = 2.14, 2.78, 3.26, 3.44, 5.02     # it lets go; on the nose; starts to slide; over the tip; in its teeth again
_STICK = [
    (0.00, {}),
    (0.16, dict(at=[0, -.6, .4], body=[2, 0, 0], neck=[6, 0, 0], head=[6, 0, 0], jaw=13, ear_back=8, tail=[20, 6, 0])),
    (0.30, dict(at=[0, -2.0, 1.4], body=[6, 0, 0], hips=[-6, 0, 0], neck=[10, 0, 0], head=[10, 0, 0], jaw=14, ear_back=30, tail=[48, 14, 6])),
    (1.02, dict(at=[0, -2.0, 1.4], body=[6, 0, 0], hips=[-6, 0, 0], neck=[10, 0, 0], head=[10, 0, 0], jaw=14, ear_back=30, tail=[52, 14, 6])),
    (1.14, dict(at=[0, -1.6, .9], body=[2, 0, 0], neck=[-6, 0, 0], head=[-4, 0, 0], jaw=14, ear_back=-4, tail=[62, 16, 8])),
    (1.26, dict(at=[0, .9, .4], body=[-10, 0, 0], chest=[-2, 0, 0], neck=[-14, 0, 0], head=[-14, 0, 0], jaw=14, ear_back=14, tail=[66, 24, 14])),
    (1.42, dict(at=[0, .3, -.4], body=[8, 0, 0], chest=[0, 0, 0], neck=[-14, 0, 0], head=[-2, 0, 0], jaw=14, ear_back=-20, tail=[80, 8, 0])),
    (1.55, dict(at=[0, -1.4, .3], body=[1, 0, 0], neck=[-8, 0, 0], head=[-4, 0, 0], jaw=14, ear_back=0, tail=[70, 18, 10])),
    (1.68, dict(at=[0, 1.2, .3], body=[-12, 0, 0], chest=[-2, 0, 0], neck=[-14, 0, 0], head=[-16, 0, 0], jaw=14, ear_back=14, tail=[68, 26, 16])),
    (1.84, dict(at=[0, .4, -.4], body=[9, 0, 0], chest=[0, 0, 0], neck=[-14, 0, 0], head=[-2, 0, 0], jaw=14, ear_back=-20, tail=[84, 8, 0])),
    (2.02, dict(at=[0, -2.4, .4], body=[7, 0, 0], chest=[3, 0, 0], hips=[-6, 0, 0], neck=[16, 0, 0], head=[22, 0, 0], jaw=14, ear_back=10, tail=[60, 14, 8])),
    (TOSS, dict(at=[0, .3, .4], body=[-6, 0, 0], chest=[-5, 0, 0], neck=[-16, 0, 0], head=[-26, 0, 0], jaw=26, ear_back=20, tail=[50, 20, 14])),
    (2.32, dict(at=[0, .2, 1.2], body=[-7, 0, 0], chest=[-5, 0, 0], neck=[-18, 0, 0], head=[-34, 0, 0], jaw=22, ear_back=10, tail=[48, 20, 14])),
    (2.62, dict(at=[0, .1, 1.2], body=[-6, 0, 0], chest=[-4, 0, 0], neck=[-16, 0, 0], head=[-18, 0, 0], jaw=14, ear_back=-4, tail=[46, 20, 14])),
    (ONNOSE, dict(at=[0, 0, .8], body=[-4, 0, 0], chest=[-3, 0, 0], neck=[-12, 0, 0], head=[-8, 0, 0], jaw=6, ear_back=6, tail=[44, 18, 12])),
    (2.86, dict(at=[0, -1.4, .8], body=[-1, 0, 0], chest=[0, 0, 0], neck=[-4, 0, 0], head=[-3, 0, 0], jaw=-3, ear_back=44, tail=[30, 10, 6])),
    (3.00, dict(at=[0, -1.0, .8], body=[-2, 0, 0], chest=[0, 0, 0], neck=[-6, 0, 0], head=[-6, 0, 0], jaw=-2, ear_back=-14, tail=[28, 10, 6])),
    (OFF, dict(at=[0, -1.0, .8], body=[-2, 0, 0], chest=[0, 0, 0], neck=[-6, 0, 0], head=[-5, 0, 0], jaw=-2, ear_back=-16, tail=[28, 10, 6])),
    (GONE, dict(at=[0, -1.2, 1.0], body=[1, 0, 0], chest=[1, 0, 0], neck=[2, 0, 0], head=[22, 0, 0], jaw=-2, ear_back=-14, tail=[26, 10, 6])),
    (3.70, dict(at=[0, -1.3, 1.6], body=[2, 0, 0], chest=[2, 0, 0], neck=[6, 0, 0], head=[40, 0, 0], jaw=0, ear_back=-16, tail=[24, 10, 6])),
    (4.06, dict(at=[0, -1.3, 1.6], body=[2, 0, 0], chest=[2, 0, 0], neck=[6, 0, 0], head=[40, 0, 16], jaw=0, ear_back=-18, tail=[28, 10, 6])),
    (4.28, dict(at=[0, -4.2, 2.8], body=[27, 0, 0], chest=[-5, 0, 0], hips=[-9, 0, 0], neck=[-12, 0, 0], head=[16, 0, 0], jaw=8, ear_back=-14, tail=[70, 24, 14])),
    (4.66, dict(at=[0, -4.5, 3.4], body=[29, 0, 0], chest=[-5, 0, 0], hips=[-9, 0, 0], neck=[-12, 0, 0], head=[16, 0, 0], jaw=8, ear_back=-14, tail=[76, 24, 14])),
    (4.82, dict(at=[0, .4, -.8], body=[-8, 0, 0], chest=[2, 0, 0], hips=[4, 0, 0], neck=[12, 0, 0], head=[34, 0, 0], jaw=20, ear_back=6, tail=[50, 26, 18])),
    (4.94, dict(at=[0, -3.0, -4.0], body=[14, 0, 0], chest=[8, 0, 0], hips=[-6, 0, 0], neck=[36, 0, 0], head=[58, 0, 0], jaw=24, ear_back=20, tail=[56, 20, 10])),
    (TAKEN, dict(at=[0, -3.2, -4.0], body=[15, 0, 0], chest=[8, 0, 0], hips=[-7, 0, 0], neck=[38, 0, 0], head=[66, 0, 0], jaw=15, ear_back=24, tail=[60, 18, 8])),
    (5.22, dict(at=[0, -3.2, -3.8], body=[14, 0, 0], chest=[8, 0, 0], hips=[-7, 0, 0], neck=[38, 0, 0], head=[62, 0, 0], jaw=13, ear_back=24, tail=[66, 18, 8])),
    (5.46, dict(at=[0, -.7, -3.6], body=[-3, 0, 0], chest=[-4, 0, 0], neck=[-22, 0, 0], head=[-14, 0, 0], jaw=13, ear_back=-8, tail=[82, 16, 6])),
    (5.80, dict(at=[0, -.6, -3.2], body=[-3, 0, 0], chest=[-4, 0, 0], neck=[-22, 0, 0], head=[-14, 0, 0], jaw=13, ear_back=-8, tail=[84, 16, 6], sway=[8, 8, 6])),
    (6.02, dict(at=[0, -.5, -1.5], body=[-2, 0, 0], chest=[-3, 0, 0], neck=[-18, 0, 0], head=[-12, 0, 0], jaw=13, ear_back=-8, tail=[76, 14, 6], sway=[-8, -8, -6])),
    (6.30, dict(at=[0, 0, -.2], neck=[-6, 0, 0], head=[-6, 0, 0], jaw=9, ear_back=-4, tail=[40, 10, 4])),
    (STICK, {}),
]
_STICK_STEPS = [("fl", 1.16, 1.36, .4, -.3, 4.0), ("fr", 1.17, 1.37, -.4, -.3, 4.0), ("bl", 1.35, 1.51, 0, 0, 2.6), ("br", 1.36, 1.52, 0, 0, 2.6),
                ("fl", 1.57, 1.78, .4, 0, 4.6), ("fr", 1.58, 1.79, -.4, 0, 4.6), ("bl", 1.77, 1.93, 0, 0, 2.8), ("br", 1.78, 1.94, 0, 0, 2.8),
                ("fl", 4.08, 4.24, .6, -4.6, 1.2), ("fr", 4.14, 4.30, -.6, -4.6, 1.2),
                ("fl", 4.68, 4.96, 1.2, -6.6, 4.4), ("fr", 4.68, 4.97, -1.2, -6.6, 4.4), ("bl", 4.86, 5.04, 0, -2.6, 1.4), ("br", 4.90, 5.08, 0, -2.6, 1.4),
                ("fl", 5.72, 5.89, 0, 0, 1.8), ("br", 5.84, 6.00, 0, 0, 1.6), ("fr", 5.94, 6.11, 0, 0, 1.8), ("bl", 6.08, 6.24, 0, 0, 1.6)]
_DEAD = (.30, .78, 5.2)                # the shaking: when, how long, how often a second


def _stick_part(rig):
    def more(t):
        a, long, rate = _DEAD
        u = (t - a) / long
        big = math.sin(math.pi * u) ** .6 if 0 < u < 1 else 0.0
        w, v, x = (big * math.sin(2 * math.pi * (rate * (t - a) - late)) for late in (0, .10, .22))
        wag = ramp(t, 4.2, 4.3) * (1 - ramp(t, 4.6, 4.7)) * math.sin(2 * math.pi * 4.6 * t)
        return {"neck": [0, 16 * v, 0], "head": [0, 34 * w, 16 * v], "chest": [0, 6 * x, 4 * x], "hips": [0, -5 * x + 7 * wag, -4 * x + 5 * wag], "ear_l": 20 * v, "ear_r": 20 * v,
                "sway": [12 * x + 16 * wag, 10 * x + 14 * wag, 8 * x], "at": [.5 * v + .5 * wag, 0, 0]}
    return Part(rig, _STICK, STILL, _STICK_STEPS, more)


def _in_mouth(t):
    """Where it is held, on the head at rest; flung, it slips out over the front teeth before it flies: past the nose, not through it."""
    u = min(1.0, max(0.0, (t - TOSS + .06) / .06)) if t <= TOSS else 0.0
    return [GRIP[0], GRIP[1] - .25 * u, GRIP[2] - 2.15 * u * u]


def _top_of_nose(z):
    """The bridge of its nose under the stick, z px along the head."""
    return [0, 17.95 - .16 * (-z - 16.2) + THICK / 2, z]


def _flight(rig):
    """t -> (the middle of the stick, its turn) while it is out of the mouth, and where it lies in the end. Thrown it flies, on the nose it stays put, off
    the tip of the nose it falls: nothing but its weight moves it."""
    p = _stick_part(rig)

    def head(t):
        m, o = rig.fk_world(posed(rig, p.stance(t)), ("head",))
        return m["head"], lambda q: rig.world_pt(m, o, "head", q)

    def on_nose(t):
        u = max(0.0, (t - OFF) / (GONE - OFF))
        m, put = head(t)
        return put(_top_of_nose(-16.9 - 1.9 * u * u)), m
    r0, put0 = head(TOSS)
    p0, p1 = put0(_in_mouth(TOSS)), on_nose(ONNOSE)[0]
    T = ONNOSE - TOSS
    v0 = [(b - a) / T for a, b in zip(p0, p1)]
    v0[1] += .5 * FALL * T
    p2, r2 = on_nose(GONE)
    before = on_nose(GONE - .02)[0]
    v2 = [0.0, (p2[1] - before[1]) / .02, .3 * (p2[2] - before[2]) / .02]
    drop = p2[1] - THICK / 2
    T2 = (v2[1] + math.sqrt(v2[1] ** 2 + 2 * FALL * drop)) / FALL
    lands = [0.0, THICK / 2, p2[2] + v2[2] * T2]
    jump = 1.5                                              # it jumps once more, a little
    T3 = 2 * math.sqrt(2 * jump / FALL)
    end = [0.0, THICK / 2, lands[2] - .5]

    def at(t):
        if t < ONNOSE:
            s = t - TOSS
            turn = mat_mul(turn_y(26 * math.sin(math.pi * s / T)), turn_x(360 * s / T))
            return [p0[0] + v0[0] * s, p0[1] + v0[1] * s - .5 * FALL * s * s, p0[2] + v0[2] * s], mat_mul(blend_turn(r0, on_nose(ONNOSE)[1], s / T), turn)
        if t < GONE:
            return on_nose(t)
        s = t - GONE
        askew = euler([0, 9, 0])
        if s < T2:
            return [0.0, p2[1] + v2[1] * s - .5 * FALL * s * s, p2[2] + v2[2] * s], blend_turn(r2, askew, s / T2)
        s -= T2
        k = min(1.0, s / T3)
        up = 4 * jump * k * (1 - k)
        m = mat_mul(askew, euler([0, 0, 9 * math.sin(math.pi * k)]))        # (one end first)
        return [0.0, THICK / 2 + up + LONG / 2 * abs(m[1][0]), lands[2] + (end[2] - lands[2]) * k], blend_turn(m, euler([0, 0, 0]), ramp(t, TAKEN - .1, TAKEN))
    return at, end


def cub_stick(rig):
    p, (_, lies) = _stick_part(rig), _flight(rig)

    def at(t):
        st = p.stance(t)
        w = ramp(t, TAKEN - .16, TAKEN) * (1 - ramp(t, TAKEN + .06, TAKEN + .34))      # its teeth come down exactly on the stick
        return posed(rig, p.reach(st, lies, w, GRIP, at=1.0))
    return at


def stick_at(rig):
    """t -> (the middle of the stick, its turn), in the cub's own frame and px: the one place that says where it is."""
    pose, (free, _) = cub_stick(rig), _flight(rig)

    def at(t):
        if TOSS < t < TAKEN:
            return free(t)
        m, o = rig.fk_world(pose(t), ("head",))
        return rig.world_pt(m, o, "head", _in_mouth(t)), m["head"]
    return at


CLIPS = {"cub_shy": (SHY, cub_shy), "cub_doze": (DOZE, cub_doze), "cub_whoop": (WHOOP, cub_whoop), "cub_stick": (STICK, cub_stick)}


# --- into the maker ------------------------------------------------------------------------------------------------------
def make(rig, bake):
    """{name: clip} of the cub's moments; bake is the maker's _bake_clip."""
    return {n: bake(rig, n, long, round(long * 40), story(rig), loop=False) for n, (long, story) in CLIPS.items()}


def into_plan(plan):
    """What the body plan must know of them."""
    c = plan["checks"]
    for n in CLIPS:
        c["feet_free"].append(n)
        c["tuck_ok"].append(n)
        c["switches"] += [["idle", n], [n, "idle"]]
    c["feet_up_ok"].update(cub_doze="*")                 # (on its side)
    return plan


# --- to look at them -----------------------------------------------------------------------------------------------------
def _box(lo, hi):
    return [[(lo, hi)[k >> 2 & 1][0], (lo, hi)[k >> 1 & 1][1], (lo, hi)[k & 1][2]] for k in range(8)]


def grass_at(t):
    """The tuft of cub_shy, for the films only: thin blades that bend in the wind, each a stack of three boxes (the cub's px, its own frame)."""
    out = []
    for i, (x, z, tall, lean) in enumerate([(-2.2, 0, 8, -9), (-1.0, 1.1, 11, -3), (.1, -.4, 13, 2), (1.2, .9, 10, 6), (2.3, -.2, 7.5, 12), (.4, 1.8, 8.5, -6)]):
        wind = 5 * math.sin(2 * math.pi * .45 * t + i)
        for a, long, k in GUSTS:
            u = (t - a) / long
            if 0 < u < 1:
                wind += k * 26 * math.sin(math.pi * u) ** .7 * math.sin(2 * math.pi * 2.1 * (t - a) + .35 * i)
        at, piece = [x, 0, -32.5 + z], tall / 3
        for j in range(3):
            m = euler([.35 * wind * (j + 1) / 3, 0, (lean + wind) * (j + 1) / 3])
            w = .55 - .12 * j
            out.append([vadd(at, mat_vec(m, q)) for q in _box([-w, 0, -w], [w, piece, w])])
            at = vadd(at, mat_vec(m, [0, piece, 0]))
    return out


def stick_boxes(rig):
    """t -> the stick's one box as eight corners (the cub's px, its own frame)."""
    at, h = stick_at(rig), THICK / 2

    def boxes(t):
        p, m = at(t)
        return [[vadd(p, mat_vec(m, q)) for q in _box([-LONG / 2, -h, -h], [LONG / 2, h, h])]]
    return boxes
