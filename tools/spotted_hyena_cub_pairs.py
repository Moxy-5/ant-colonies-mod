"""The hyena cub's idle duets (2026-12-23, docs/plans/idle-moments.md): cub_climb (up on a resting grown one's back) and cub_tug (two cubs, one stick).

Written with the words of tools/spotted_hyena_idle.py on one stage, as the grown ones' duets are (tools/spotted_hyena_meet.py). In cub_climb the cub's
feet stand on things (the ground, her side, her back), and go with them when she breathes, leans or sighs.
"""
import copy
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from idle_duets import off_stage, on_stage  # noqa: E402
from motion_kit import spline  # noqa: E402
from model_parts import blend_turn, cross, euler, from_axes, mat_mul, mat_vec, rot, transpose, turn_y, unit, vadd, vsub  # noqa: E402
from spotted_hyena_cub import _BITES, _SAT_KNEE, _SITS, CUB, FALL, GRIP, LONG, STICK, THICK, _box, stick_at  # noqa: E402
from spotted_hyena_hunt import FEET, _added, rough, track  # noqa: E402
from spotted_hyena_idle import _lowest_leg, aimed, posed, ramp, shaken  # noqa: E402
import spotted_hyena_meet  # noqa: E402
from spotted_hyena_meet import Part, _up  # noqa: E402


def _knees(rig, pose, sat):
    """{hind foot: the way its knee points}: back when it stands; sitting (sat 1), up beside the flank, round by the outside."""
    m, _ = rig.fk_world(pose, ("body",))
    out = {}
    for f in ("bl", "br"):
        s = rig.legs[f]["side"]
        own = [_SAT_KNEE[0] + .7 * math.sin(math.pi * sat), *_SAT_KNEE[1:]]
        up = mat_vec(m["body"], [own[0] * s, *own[1:]])
        out[f] = [a + (b - a) * sat for a, b in zip([.1 * s, 0, 1], up)]
    return out


# --- cub_climb -----------------------------------------------------------------------------------------------------------
# She rests. The cub (b) comes at her flank in two bounds and has both forepaws on her back. Now the rest of it: hind feet scrabble at her side, one slips
# down again, up they come. It turns along her back and stands there: tail up, chest out, king of the hill. It looks left, it looks right. She turns
# her head round and looks up at it; it looks down at her. She turns back and sighs from the bottom of her belly. And leans, only a little. Its
# hind end goes first; down her side it slides, bump, on its bottom. It sits there: what was that? It shakes itself, and she has not moved at all.
CLIMB = 9.6                              # three breaths of her `rest`
ON, SLIP, BUMP = 1.30, 6.92, 7.40     # its paws are on her; it goes; it lands
_CA = [
    (0.00, {}),
    (0.62, dict(ear_l=-8, ear_back=-8)),
    (0.90, dict(ear_l=14, ear_back=-4)),                                                  # she hears it come
    (ON, dict(ear_back=2)),
    (1.42, dict(at=[0, -.2, 0], body=[0, 0, 1.6], chest=[0, 0, 1], neck=[2, 0, 0], head=[3, 0, 0], ear_back=22)),      # its weight
    (1.75, dict(at=[0, -.05, 0], body=[0, 0, 1.2], ear_back=10)),
    (2.60, dict(at=[0, -.05, 0], body=[0, 0, 1.4], head=[2, 0, 0], ear_back=16, ear_l=10)),
    (3.70, dict(at=[0, 0, 0], ear_back=8)),
    (4.30, dict(at=[0, 0, 0], head=[0, 0, 0], ear_back=0)),
    (4.90, dict(at=[0, 0, 0], chest=[0, -5, 0], neck=[-16, -26, 0], head=[-32, -60, 4], ear_back=-8, ear_r=-6)),          # who is that up there?
    (5.62, dict(at=[0, 0, 0], chest=[0, -5, 0], neck=[-16, -27, 0], head=[-33, -62, 8], ear_back=-8, ear_r=-6)),
    (6.04, dict(at=[0, .1, 0], chest=[0, -1, 0], neck=[-2, -6, 0], head=[-4, -12, 0], ear_back=2)),
    (6.32, dict(at=[0, .95, 0], body=[-1.5, 0, 0], chest=[-3, 0, 0], neck=[-7, 0, 0], head=[-8, 0, 0], jaw=0, ear_back=4)),   # she breathes in
    (6.62, dict(at=[0, -.15, 0], body=[.5, 0, 0], neck=[7, 0, 0], head=[9, 0, 0], jaw=11, ear_back=14)),                       # and sighs
    (6.92, dict(at=[-.4, .4, 0], body=[0, 0, 9], chest=[0, 0, 2], hips=[0, 0, 1], neck=[8, 0, -3], head=[10, 0, 3], jaw=5, ear_back=12)),       # and leans
    (7.02, dict(at=[-.5, .5, 0], body=[0, 0, 11.5], chest=[0, 0, 2], hips=[0, 0, 1], neck=[8, 0, -4], head=[10, 0, 4], jaw=3, ear_back=12)),
    (7.22, dict(at=[-.6, .6, 0], body=[0, 0, 13], chest=[0, 0, 2], hips=[0, 0, 1], neck=[8, 0, -5], head=[10, 0, 4], jaw=0, ear_back=10)),
    (7.62, dict(at=[0, 0, 0], body=[0, 0, 0], neck=[6, 0, 0], head=[8, 0, 0], ear_back=4)),
    (8.30, dict(neck=[7, -5, 0], head=[9, -14, 0], ear_back=-4, ear_l=8)),
    (9.00, dict(neck=[3, 0, 0], head=[4, 0, 0], ear_back=2)),
    (CLIMB, {}),
]
# where the cub is and what its trunk does. rise: how high the ground is that it stands on, stage px
_CB_PATH = [(0, 19.5, 11.5, -58), (.50, 19.5, 11.5, -58), (.86, 13.4, 7.6, -58), (.94, 13.4, 7.6, -58), (1.26, 7.6, 2.4, -60), (1.70, 7.4, 2.2, -60), (2.20, 6.4, 1.8, -60), (2.92, 4.7, 1.2, -58),
            (3.30, 2.4, .2, -48), (3.62, 1.0, -.8, -30), (4.05, 0, -2.2, -4), (4.25, 0, -2.4, 0), (6.80, 0, -2.4, 0),
            (7.06, 2.4, -2.2, -20), (7.24, 5.8, -1.7, -34), (BUMP, 8.0, -1.4, -32), (7.50, 9.0, -1.2, -20), (8.50, 9.0, -1.2, -20), (8.96, 10.4, -1.2, -17), (CLIMB, 10.4, -1.2, -17)]
_RISE = [(0, 0), (1.70, 0), (2.92, 4.4), (3.30, 8.2), (3.62, 9.7), (4.05, 9.8), (6.86, 9.8), (7.04, 8.9), (7.14, 6.8), (7.24, 4.0), (7.32, 1.7), (BUMP, .3), (7.46, 0), (CLIMB, 0)]
def _seat(**kw):
    return {**_SITS, **kw}


_CB = [
    (0.00, {}),
    (0.24, dict(at=[0, .1, .2], neck=[-6, 0, 0], head=[-6, 0, 7], ear_back=-16, tail=[30, 12, 8])),
    (0.46, dict(at=[0, -3.0, 1.8], body=[8, 0, 0], neck=[-8, 0, 0], head=[-8, 0, 0], jaw=4, ear_back=-10, tail=[56, 18, 10])),
    (0.66, dict(at=[0, 1.6, -.6], body=[-12, 0, 0], neck=[-2, 0, 0], head=[-6, 0, 0], jaw=8, ear_back=12, tail=[36, 22, 14])),
    (0.86, dict(at=[0, -2.4, .4], body=[10, 0, 0], neck=[-8, 0, 0], head=[-8, 0, 0], jaw=8, ear_back=-6, tail=[64, 20, 12])),
    (0.95, dict(at=[0, -2.8, 1.2], body=[-4, 0, 0], neck=[-6, 0, 0], head=[-18, 0, 0], jaw=8, ear_back=-8, tail=[54, 14, 8])),
    (1.16, _up(34, -1.0, -.6, neck=[0, 0, 0], head=[-18, 0, 0], jaw=10, ear_back=12, tail=[40, 22, 16])),
    (ON, _up(36, .8, neck=[4, 0, 0], head=[-8, 0, 0], jaw=8, ear_back=16, tail=[62, 20, 10])),
    (1.66, _up(38, .4, neck=[-4, 0, 0], head=[-16, 0, 9], jaw=10, ear_back=-14, tail=[66, 22, 12], sway=[8, 8, 6])),            # and over she looks: what a height
    (1.86, _up(34, 1.6, neck=[6, 0, 0], head=[0, 0, 0], jaw=4, ear_back=4, tail=[76, 18, 8])),
    (2.20, dict(at=[0, 1.6, 0], body=[-32, 0, 3], hips=[-6, 3, 4], neck=[8, 0, 0], head=[-4, 0, -5], jaw=6, ear_back=14, tail=[50, 24, 14], sway=[-8, -8, -6])),
    (2.52, dict(at=[0, .2, 0], body=[-30, 0, -3], hips=[-8, -4, -5], neck=[10, 0, 0], head=[2, 0, 5], jaw=8, ear_back=22, tail=[70, 20, 8], sway=[10, 10, 6])),
    (2.92, dict(at=[0, 1.4, 0], body=[-20, 0, 3], hips=[-10, 3, 4], neck=[10, 0, 0], head=[4, 0, -4], jaw=8, ear_back=18, tail=[48, 24, 14], sway=[-8, -8, -6])),
    (3.30, dict(at=[0, -.6, 0], body=[2, 0, -2], hips=[-10, 0, 0], neck=[6, 0, 0], head=[8, 0, 0], jaw=4, ear_back=10, tail=[40, 20, 12])),
    (3.62, dict(at=[0, -2.0, .2], body=[2, 0, 2], hips=[-6, 0, 0], neck=[2, 0, 0], head=[12, 0, -5], jaw=0, ear_back=10, tail=[36, 24, 16], sway=[10, 10, 8])),   # careful
    (4.05, dict(at=[0, -1.4, 0], body=[1, 0, -1], neck=[-2, 0, 0], head=[4, 0, 3], jaw=0, ear_back=0, tail=[52, 20, 12], sway=[-6, -6, -4])),
    (4.36, dict(at=[0, .1, -.4], body=[-6, 0, 0], chest=[-4, 0, 0], neck=[-16, 0, 0], head=[-14, 0, 0], jaw=3, ear_back=-16, tail=[96, 18, 6])),               # there!
    (4.72, dict(at=[0, .1, -.4], body=[-6, 0, 0], chest=[-4, 0, 0], neck=[-16, 0, 0], head=[-14, 0, 0], jaw=3, ear_back=-16, tail=[98, 18, 6], sway=[4, 4, 4])),
    (4.96, dict(at=[0, 0, -.4], body=[-6, 0, 0], chest=[-4, 4, 0], neck=[-14, 16, 0], head=[-12, 36, 0], jaw=3, ear_back=-14, tail=[98, 18, 6], sway=[-4, -4, -4])),
    (5.22, dict(at=[0, 0, -.4], body=[-6, 0, 0], chest=[-4, 4, 0], neck=[-14, 16, 0], head=[-12, 37, 0], jaw=3, ear_back=-14, tail=[98, 18, 6], sway=[4, 4, 4])),
    (5.46, dict(at=[0, -.5, -.6], body=[-2, 0, 0], chest=[2, -3, 0], neck=[12, -12, 0], head=[34, -26, -6], jaw=6, ear_back=-14, tail=[90, 18, 8], sway=[-10, -8, -6])),        # and she down there
    (5.90, dict(at=[0, -.5, -.6], body=[-2, 0, 0], chest=[2, -3, 0], neck=[12, -12, 0], head=[34, -26, -10], jaw=6, ear_back=-14, tail=[92, 18, 8], sway=[10, 8, 6])),
    (6.20, dict(at=[0, 0, -.4], body=[-6, 0, 0], chest=[-4, 0, 0], neck=[-16, 0, 0], head=[-14, 0, 0], jaw=3, ear_back=-14, tail=[98, 18, 6])),
    (6.80, dict(at=[0, 0, -.4], body=[-6, 0, 0], chest=[-4, 0, 0], neck=[-16, 0, 0], head=[-14, 0, 0], jaw=3, ear_back=-12, tail=[98, 18, 6])),
    (SLIP, dict(at=[.2, -1.6, .2], body=[-2, 0, -6], hips=[-6, -6, 6], neck=[2, 0, 0], head=[4, 0, 8], jaw=6, ear_back=-20, tail=[60, 34, 24], sway=[-20, -16, -10])),     # oh
    (7.06, dict(at=[0, -1.8, .6], body=[-20, 0, 2], hips=[-8, -6, 4], neck=[8, 0, 0], head=[-4, 0, 4], jaw=12, ear_back=10, tail=[70, 38, 26], sway=[-14, -14, -10])),
    (7.24, dict(at=[0, -2.6, 1.8], body=[-44, 0, 2], chest=[4, 0, 0], hips=[-6, 0, 0], neck=[8, 0, 0], head=[-14, 0, 0], jaw=16, ear_back=20, tail=[74, 30, 20])),
    (BUMP, dict(at=[0, -4.3, 1.8], body=[-42, 0, 2], chest=[8, 0, 0], hips=[-8, 0, 0], neck=[14, 0, 0], head=[-8, 0, 3], jaw=16, ear_back=14, tail=[78, 30, 18])),
    (7.49, dict(at=[0, -4.8, 1.6], body=[-32, 0, 2], chest=[16, 0, 0], hips=[-8, 0, 0], neck=[24, 0, 0], head=[14, 0, 4], jaw=8, ear_back=-4, tail=[68, 24, 14])),
    (7.57, _seat(at=[0, -3.5, 1.7], body=[-38, 0, 2], neck=[2, 0, 0], head=[-12, 0, 2], jaw=6, ear_back=12)),                            # (it bounces)
    (7.68, _seat(at=[0, -4.7, 1.6], neck=[13, 0, 0], head=[-2, 0, 6], jaw=4, ear_back=-14)),
    (7.78, _seat(neck=[10, 0, 0], head=[-8, 0, 10], jaw=4, ear_back=-18)),                                                                # ...?
    (8.14, _seat(neck=[10, 0, 0], head=[-9, 0, 14], jaw=3, ear_back=-18)),
    (8.32, _seat(chest=[14, 4, 0], neck=[8, 14, 0], head=[-6, 36, 0], ear_back=-8)),
    (8.50, _seat(chest=[14, 4, 0], neck=[8, 14, 0], head=[-6, 36, 0], ear_back=-8)),
    (8.66, dict(at=[0, -2.4, 1.0], body=[-24, 0, 0], chest=[8, 2, 0], hips=[-4, 0, 0], neck=[4, 6, 0], head=[-4, 16, 0], ear_back=-6, tail=[60, 20, 12])),
    (8.82, dict(at=[0, -1.2, .6], body=[-3, 0, 0], neck=[8, 0, 0], head=[4, 0, 0], ear_back=-4, tail=[44, 14, 8])),
    (8.98, dict(at=[0, -1.1, .2], body=[2, 0, 0], neck=[4, 0, 0], head=[8, 0, 0], ear_back=6, tail=[34, 10, 6])),                         # and shakes it off
    (9.40, dict(at=[0, -.8, .1], body=[1, 0, 0], neck=[2, 0, 0], head=[4, 0, 0], ear_back=2, tail=[26, 8, 4])),
    (CLIMB, {}),
]
# its feet: (foot, from, to, where, lift). where: ("own", dx, dz[, at]) its standing place on the ground, as seen from the path at that time; ("back", x, z)
# and ("side", y, z) her back and her left side, stage px, as she lies at 0.00 s
_CB_FEET = [
    ("fl", .50, .84, ("own", .3, -.5), 2.4), ("fr", .51, .85, ("own", -.3, -.5), 2.4), ("bl", .56, .92, ("own", .2, -.6, 1.0), 2.2), ("br", .57, .93, ("own", -.2, -.6, 1.0), 2.2),
    ("fl", .95, ON - .01, ("back", 2.3, -2.7), 3.4), ("fr", .96, ON + .02, ("back", 2.2, -.3), 3.4), ("bl", 1.00, 1.27, ("own", .6, -.8, 1.4), 1.6), ("br", 1.02, 1.30, ("own", -.6, -.8, 1.4), 1.6),
    ("br", 1.90, 2.06, ("side", 5.4, 3.0), .8), ("br", 2.10, 2.22, ("side", 3.7, 3.2), 0), ("bl", 2.14, 2.32, ("side", 5.6, 1.0), 1.0),
    ("bl", 2.38, 2.50, ("side", 4.2, 1.1), 0), ("br", 2.42, 2.58, ("side", 5.6, 3.2), 1.0), ("bl", 2.64, 2.80, ("side", 6.4, 1.2), 1.0),
    ("br", 2.88, 3.12, ("back", 2.0, 4.2), 2.2), ("fr", 3.02, 3.22, ("back", 1.9, -1.8), 1.4), ("bl", 3.18, 3.40, ("back", 2.2, 2.0), 2.0),
    ("fl", 3.34, 3.52, ("back", 2.0, -4.4), 1.4), ("fr", 3.50, 3.76, ("back", -1.9, -4.4), 2.6), ("br", 3.72, 3.98, ("back", -1.8, 2.2), 2.8), ("fl", 3.92, 4.08, ("back", 1.9, -5.0), 1.0),
    ("bl", 4.02, 4.18, ("back", 1.9, 2.0), 1.0), ("fr", 4.12, 4.28, ("back", -1.9, -5.0), 1.0),
    ("bl", 6.94, 7.38, ("own", .7, -4.8, 7.5), 0), ("br", 6.88, 7.04, ("back", 2.3, 3.6), 1.6), ("br", 7.05, BUMP, ("own", -.7, -4.8, 7.5), .4), ("fr", 6.96, 7.10, ("back", 1.8, -1.6), 1.4),
    ("fl", 7.12, 7.44, ("own", .2, 0, 7.5), 0), ("fr", 7.11, 7.24, ("side", 7.6, -1.2), .4), ("fr", 7.25, 7.50, ("own", -.2, 0, 7.5), 0),
    ("bl", 8.52, 8.76, ("own", 0, 0, 9.0), .9), ("br", 8.68, 8.88, ("own", 0, 0, 9.0), 1.4), ("fl", 8.84, 8.97, ("own", 0, 0, 9.0), .8), ("fr", 8.92, 9.05, ("own", 0, 0, 9.0), .8),
]
ANKLE = 1.36


class Resting:
    """The grown one: her `rest`, going on breathing, and what she does besides; and places on her hide."""

    def __init__(self, rig, rest, keys):
        self.rig, self.rest, self.keys, self.known = rig, rest, keys, {}
        m, o = rig.fk_world(rest(0.0), ("body", "chest", "hips"))
        self.boxes = []
        for b in ("body", "chest", "hips"):
            for c in rig.by_name[b]["cubes"]:
                turn, p = euler(c.get("rotation") or [0, 0, 0]), c.get("pivot") or [0, 0, 0]
                self.boxes.append((b, mat_mul(m[b], turn), vadd(o[b], mat_vec(m[b], vsub(p, mat_vec(turn, p)))), c["origin"], c["size"], turn, p))

    def pose(self, t):
        if t not in self.known:
            self.known[t] = self._pose(t)
        return self.known[t]

    def _pose(self, t):
        d = _added(t, self.keys, _LATE_A)
        off = 1 - ramp(t, 7.24, 7.70)                                          # her mane lies down under its paws and its belly
        press = {"mane_neck": .40 * ramp(t, ON - .04, 1.9) * off, "mane_chest": .64 * ramp(t, ON - .04, 1.9) * off, "mane_back": (.30 * ramp(t, ON - .04, 1.9) + .20 * ramp(t, 2.8, 3.3)) * off}
        down = {"mane_chest": -.35 * ramp(t, ON - .04, 1.9) * off}             # (so its two halves lie equally deep where they meet)
        d["head"] = d.get("head", [0, 0, 0])

        def add(pose):
            for b in ("body", "chest", "hips", "neck"):
                pose[b]["rotation"] = vadd(pose[b]["rotation"], d.get(b, [0, 0, 0]))
            pose["body"]["position"] = vadd(pose["body"]["position"], d.get("at", [0, 0, 0]))
            if any(abs(v) > 1e-6 for w in ("body", "chest", "neck", "head") for v in d.get(w, [0])):
                was = pose["head"]["rotation"][0] + sum(pose[b]["rotation"][0] - d.get(b, [0, 0, 0])[0] for b in ("body", "chest", "neck"))
                m, _ = self.rig.fk_world(pose, ("neck",))
                pose["head"] = {"rotation": rot(mat_mul(transpose(m["neck"]), aimed_m([was + d["head"][0], *d["head"][1:]])))}
            pose["jaw"]["rotation"][0] = max(0.0, pose["jaw"]["rotation"][0] + d.get("jaw", 0.0))
            for e, s in (("ear_l", 1), ("ear_r", 1)):
                r = pose[e]["rotation"]
                pose[e]["rotation"] = [r[0] - d.get("ear_back", 0.0), r[1], r[2] + s * d.get(e, 0.0)]
            for b, w in press.items():
                pose[b] = {"scale": [1.0, 1 - w, 1.0], "position": [0, down.get(b, 0.0), 0]}
        return self.rest(t, add)

    def hide(self, where):
        """(bone, the place on it in its rest px, the way its outside looks there) of ("back", x, z) or ("side", y, z)."""
        kind, a, z = where
        ray, way = ([a, 24.0, z], [0, -1, 0]) if kind == "back" else ([9.0, a, z], [-1, 0, 0])
        best = None
        for b, m, o, lo, size, turn, p in self.boxes:
            q, w = mat_vec(transpose(m), vsub(ray, o)), mat_vec(transpose(m), way)
            near, far, face = -1e9, 1e9, 0
            for i in range(3):
                if abs(w[i]) < 1e-9:
                    if not lo[i] <= q[i] <= lo[i] + size[i]:
                        near = 1e9
                    continue
                u, v = sorted(((lo[i] - q[i]) / w[i], (lo[i] + size[i] - q[i]) / w[i]))
                if u > near:
                    near, face = u, i
                far = min(far, v)
            if near < far and (best is None or near < best[0]):
                hit = [x + near * y for x, y in zip(q, w)]
                out = [0.0, 0.0, 0.0]
                out[face] = -1.0 if w[face] > 0 else 1.0
                best = (near, b, vadd(p, mat_vec(turn, vsub(hit, p))), mat_vec(turn, out))
        if best is None:
            raise SystemExit(f"cub_climb: nothing of her at {where}")
        return best[1:]

    def at(self, t, bone, q):
        m, o = self.rig.fk_world(self.pose(t), (bone,))
        return self.rig.world_pt(m, o, bone, q), m[bone]


_LATE_A = {"chest": .02, "neck": .03, "head": .05, "ear_back": .02, "hips": .03}


def aimed_m(h):
    return euler(aimed(h))


def _facing(yaw):
    """An animal's own axes on the stage."""
    zero = on_stage((0, 0, yaw), [0, 0, 0])
    return from_axes(*(vsub(on_stage((0, 0, yaw), e), zero) for e in ([1, 0, 0], [0, 1, 0], [0, 0, 1])))


class Climber:
    """The cub: a Part whose feet stand on whatever _CB_FEET says."""

    def __init__(self, rig, her):
        self.rig, self.her = rig, her
        self.part = Part(rig, _CB, [(t, x / CUB, z / CUB, yaw) for t, x, z, yaw in _CB_PATH], [], self._lively)
        self.rise = [(t, 0, y, 0) for t, y in _RISE]
        self.feet = {f: [] for f in FEET}
        for f, t0, t1, where, lift in _CB_FEET:
            spot = self._spot(f, t1, where)
            self.feet[f].append((t0, t1, spot, lift, where[0]))
        self.first = {f: self._spot(f, 0.0, ("own", 0, 0)) for f in FEET}

    @staticmethod
    def _lively(t):
        s = [shaken(t, 8.94 + d, 1.0, 6.4, .52) for d in (0, .03, .07, .11)]
        wag = ramp(t, 4.4, 4.7) * (1 - ramp(t, 6.6, 6.9)) * 12 * math.sin(2 * math.pi * 2.2 * t)
        return {"head": [0, 0, 32 * s[0]], "ear_l": 34 * s[1], "ear_r": 34 * s[1], "neck": [0, 0, 9 * s[0]], "body": [0, 0, 10 * s[1]], "hips": [0, 0, 13 * s[2]],
                "sway": [wag + 24 * s[3], wag + 24 * s[3], wag + 14 * s[3]]}

    def place(self, t):
        x, z, yaw = self.part.place(t)
        return x * CUB, z * CUB, yaw

    def _spot(self, f, t1, where):
        """t -> (its ankle, its paw's turn), on the stage."""
        if where[0] == "own":
            at = self.place(where[3] if len(where) > 3 else t1)
            lg = self.rig.legs[f]
            q, m = on_stage(at, [lg["rest_x"] + where[1], ANKLE, lg["rest_z"] + where[2]], CUB), _facing(at[2])
            return lambda t: (q, m)
        bone, q, out = self.her.hide(where)
        ahead = _facing(self.place(t1)[2])
        ahead = [-ahead[i][2] for i in range(3)] if where[0] == "back" else [0, 1, 0]
        m0 = transpose(self.her.at(0.0, bone, q)[1])
        ahead = mat_vec(m0, ahead)
        off = sum(a * b for a, b in zip(ahead, out))
        ahead = [a - off * b for a, b in zip(ahead, out)]
        n = math.sqrt(sum(a * a for a in ahead))
        back = [-a / n for a in ahead]
        side = [out[1] * back[2] - out[2] * back[1], out[2] * back[0] - out[0] * back[2], out[0] * back[1] - out[1] * back[0]]
        flat = from_axes(side, out, back)
        ankle = vadd(q, [ANKLE * CUB * v for v in out])

        def at(t):
            p, m = self.her.at(t, bone, ankle)
            return p, mat_mul(m, flat)
        return at

    def foot(self, f, t):
        """(its ankle, its paw's turn) on the stage."""
        now = self.first[f]
        for t0, t1, spot, lift, kind in self.feet[f]:
            if t <= t0:
                break
            if t >= t1:
                now = spot
                continue
            (p0, m0), (p1, m1) = now(t), spot(t)
            u = (t - t0) / (t1 - t0)
            e = u * u * (3 - 2 * u)
            up = lift * math.sin(math.pi * u ** .85)
            p = [a + (b - a) * e for a, b in zip(p0, p1)]
            p = [p[0] + (.8 * up if kind == "side" else 0), p[1] + (up if kind != "side" else .3 * up), p[2]]
            toe = euler([(22 if kind == "own" else 30) * math.sin(math.pi * u) * min(1.0, lift), 0, 0])
            return p, mat_mul(blend_turn(m0, m1, e), toe)
        return now(t)

    def pose(self, t):
        st, place = self.part.stance(t), self.place(t)
        carried = ramp(t, 2.6, 3.4) * (1 - ramp(t, SLIP, 7.24))                # it goes with her: her breath, her sigh, her lean
        shift = [0.0, 0.0, 0.0]
        if carried:
            q = [0.0, 17.4, place[1]]
            now, was = self.her.at(t, "body", q)[0], self.her.at(0.0, "body", q)[0]
            shift = [carried * (a - b) for a, b in zip(now, was)]
        shift[1] += spline(t, [(a, y) for a, _, y, _ in self.rise])
        own = vsub(off_stage(place, vadd([place[0], 0, place[1]], shift), CUB), off_stage(place, [place[0], 0, place[1]], CUB))
        st["at"] = vadd(st["at"], own)
        mine = transpose(_facing(place[2]))
        spots = {}
        for f in FEET:
            p, m = self.foot(f, t)
            spots[f] = (off_stage(place, p, CUB), mat_mul(mine, m))
        st["feet"] = {f: vsub(spots[f][0], self.rig.legs[f]["pw"]) for f in FEET}

        def held(pose, rest):
            m, _ = self.rig.fk_world(pose, ("body",))
            back = mat_vec(m["body"], [0, 0, 1])
            sat = ramp(t, 6.98, 7.18) * (1 - ramp(t, 8.54, 8.86))
            out, knees = {}, _knees(self.rig, pose, sat) if sat else {}
            for f in FEET:
                s = self.rig.legs[f]["side"]
                paw = spots[f][1]
                out[f] = (spots[f][0], lambda shin, paw=paw: mat_mul(shin, paw), knees.get(f) or vadd([.1 * s, 0, .5], [.5 * v for v in back]))
            return out
        pose = posed(self.rig, st, held)
        return pose, place


def _climb(rig, rest):
    her = Resting(rig, rest, _CA)
    cub = Climber(rig, her)

    def both(t):
        return (her.pose(t), (0.0, 0.0, 0.0)), cub.pose(t)
    return both


# --- cub_tug -------------------------------------------------------------------------------------------------------------
# One cub (a) has a stick and the other (b) knows it. a turns its head away with it: mine; so the end of it points straight at b. b has it. Neither
# moves. Then a hauls and b comes along a step on stiff legs; then b hauls. a shakes it like something dead, b shakes it back. They lean on it with all
# they have, rumps on the ground, trembling; a wants a better grip and opens its mouth. b sits down hard, a stands there with its mouth open. b has
# not understood; then it squints down its nose: it has the stick! It throws it up and has it across the middle: up it stands, tail in the air. a has
# looked for the stick on the ground, left and right; there it is. Its ears go down and it sinks a little, and looks after b, who hops away with it.
TUG = 9.4
TUG_LONG, BITE = 14.0, 1.5                # this stick, and how much of an end is in a mouth (the cubs' px)
TAKE, LET = 1.22, 5.00
TOSSES, CATCH = 6.74, 7.20              # b throws it up, and has it across the middle
_TA = [
    (0.00, dict(jaw=_BITES)),
    (0.30, dict(at=[0, .1, .2], neck=[-6, 0, 0], head=[-6, 0, 5], jaw=16, ear_back=-14, tail=[24, 10, 6])),
    (0.62, dict(at=[-.4, -.3, .5], body=[0, 0, -1], chest=[0, 6, 0], neck=[-4, 16, 0], head=[-6, 34, 0], jaw=16, ear_back=8, tail=[44, 14, 8], sway=[6, 6, 4])),       # mine
    (TAKE, dict(at=[-.3, -.7, .5], body=[0, 0, -1], chest=[0, 7, 0], neck=[0, 18, 0], head=[0, 42, 0], jaw=16, ear_back=10, tail=[50, 14, 8], sway=[-4, -4, -4])),
    (1.56, dict(at=[0, -1.6, .4], body=[-3, 0, 0], neck=[4, 0, 0], head=[4, 4, -4], jaw=16, ear_back=16, tail=[56, 12, 6])),
    (1.84, dict(at=[0, -4.4, 2.4], body=[-27, 0, 0], neck=[-2, 0, 0], head=[4, 0, 4], jaw=16, ear_back=28, tail=[74, 18, 8])),                      # it hauls
    (2.08, dict(at=[0, -4.0, 1.6], body=[-22, 0, 0], neck=[-3, 0, 0], head=[4, 0, 2], jaw=16, ear_back=20, tail=[62, 14, 6])),
    (2.36, dict(at=[0, -3.0, -2.6], body=[12, 0, 0], neck=[-8, 0, 0], head=[-8, 0, -4], jaw=16, ear_back=30, tail=[84, 22, 10])),                      # is hauled
    (2.62, dict(at=[0, -3.8, .4], body=[-16, 0, 0], neck=[-2, 0, 0], head=[2, 0, 0], jaw=16, ear_back=18, tail=[60, 14, 6])),
    (3.30, dict(at=[0, -4.2, 1.4], body=[-22, 0, 0], neck=[-2, 0, 0], head=[2, 0, 0], jaw=16, ear_back=24, tail=[70, 16, 8])),
    (3.62, dict(at=[0, -4.4, 1.6], body=[-24, 0, 0], neck=[-2, 0, 0], head=[3, 0, 3], jaw=16, ear_back=20, tail=[64, 14, 6])),
    (4.24, dict(at=[0, -3.4, 1.0], body=[-20, 0, 0], neck=[-2, 0, 0], head=[2, 0, 0], jaw=16, ear_back=24, tail=[66, 14, 6])),
    (4.56, dict(at=[0, -4.4, 3.2], body=[-33, 0, 0], neck=[2, 0, 0], head=[4, 0, -5], jaw=16, ear_back=32, tail=[88, 18, 8])),                       # with all it has
    (4.86, dict(at=[0, -4.5, 3.4], body=[-33, 0, 0], neck=[2, 0, 0], head=[3, 0, -4], jaw=16, ear_back=26, tail=[86, 18, 8])),
    (LET, dict(at=[0, -4.6, 4.0], body=[-34, 0, 0], neck=[-2, 0, 0], head=[-10, 0, 0], jaw=34, ear_back=8, tail=[82, 22, 12])),                       # a better grip...
    (5.16, dict(at=[0, -3.6, 5.0], body=[-30, 0, 0], neck=[-6, 0, 0], head=[-26, 0, 0], jaw=30, ear_back=2, tail=[70, 30, 20])),
    (5.34, dict(at=[0, -2.0, 2.0], body=[-4, 0, 0], neck=[6, 0, 0], head=[6, 0, 0], jaw=26, ear_back=-8, tail=[40, 14, 8])),
    (5.72, dict(at=[0, -1.6, 1.2], body=[-2, 0, 0], neck=[4, 0, 0], head=[2, 0, 0], jaw=24, ear_back=-14, tail=[30, 10, 6])),                          # it is gone
    (6.12, dict(at=[0, -1.6, 1.0], body=[-1, 0, 0], neck=[4, 0, 0], head=[2, 0, 5], jaw=22, ear_back=-14, tail=[28, 10, 6])),
    (6.32, dict(at=[0, -2.2, .2], body=[5, 0, 0], chest=[3, -5, 0], neck=[34, -10, 0], head=[44, -20, 0], jaw=8, ear_back=-14, tail=[26, 10, 6])),       # it must be here
    (6.54, dict(at=[0, -2.2, .2], body=[5, 0, 0], chest=[3, -5, 0], neck=[34, -10, 0], head=[45, -22, -5], jaw=2, ear_back=-12, tail=[26, 10, 6])),
    (6.74, dict(at=[0, -2.2, .2], body=[5, 0, 0], chest=[3, 5, 0], neck=[34, 10, 0], head=[44, 22, 0], jaw=0, ear_back=-12, tail=[26, 10, 6])),
    (6.94, dict(at=[0, -2.2, .2], body=[5, 0, 0], chest=[3, 5, 0], neck=[34, 10, 0], head=[45, 23, 6], jaw=0, ear_back=-12, tail=[26, 10, 6])),
    (7.18, dict(at=[0, -1.0, .8], body=[-2, 0, 0], neck=[-6, 0, 0], head=[-8, 0, 0], jaw=3, ear_back=-18, tail=[30, 10, 6])),                            # there it is
    (7.52, dict(at=[0, -1.0, .8], body=[-2, 0, 0], neck=[-6, 0, 0], head=[-6, 0, 5], jaw=2, ear_back=-16, tail=[28, 10, 6])),
    (7.92, dict(at=[0, -3.6, 1.6], body=[-9, 0, 0], chest=[5, 0, 0], hips=[-6, 0, 0], neck=[14, 0, 0], head=[8, 0, 8], jaw=0, ear_back=34, ear_l=16, ear_r=-16, tail=[-6, -6, -4])),    # oh
    (8.30, dict(at=[0, -3.8, 1.6], body=[-9, 0, 0], chest=[5, -3, 0], hips=[-6, 0, 0], neck=[14, -8, 0], head=[8, -20, 8], jaw=0, ear_back=36, ear_l=16, ear_r=-16, tail=[-8, -6, -4])),
    (8.72, dict(at=[0, -3.8, 1.6], body=[-9, 0, 0], chest=[5, -5, 0], hips=[-6, 0, 0], neck=[14, -14, 0], head=[8, -34, 8], jaw=0, ear_back=36, ear_l=16, ear_r=-16, tail=[-8, -6, -4])),
    (9.10, dict(at=[0, -1.2, .5], body=[-2, 0, 0], neck=[4, -6, 0], head=[4, -14, 3], jaw=0, ear_back=14, tail=[2, 0, 0])),
    (TUG, {}),
]
_TB = [
    (0.00, {}),
    (0.16, dict(at=[0, .1, .2], neck=[-6, 0, 0], head=[-6, 0, -7], ear_back=-16, tail=[30, 12, 8])),
    (0.38, dict(at=[0, -4.2, 2.4], body=[28, 0, 0], chest=[-6, 0, 0], neck=[-14, 0, 0], head=[-6, 0, 9], jaw=16, ear_back=-12, tail=[84, 20, 10], sway=[-12, -10, -8])),
    (0.60, dict(at=[0, -4.3, 2.5], body=[29, 0, 0], chest=[-6, 0, 0], neck=[-14, 0, 0], head=[-8, 0, -8], jaw=16, ear_back=-12, tail=[86, 20, 10], sway=[14, 12, 10])),
    (0.80, dict(at=[0, .7, -.6], body=[-12, 0, 0], neck=[-4, 0, 0], head=[-6, 0, 0], jaw=10, ear_back=12, tail=[50, 24, 16])),
    (1.02, dict(at=[0, -2.0, 0], body=[7, 0, 0], neck=[4, 0, 0], head=[2, 0, 0], jaw=26, ear_back=4, tail=[62, 18, 10])),
    (TAKE, dict(at=[0, -1.6, -.4], body=[2, 0, 0], neck=[4, -6, 0], head=[4, -20, 0], jaw=20, ear_back=8, tail=[56, 14, 8])),
    (1.56, dict(at=[0, -1.8, 0], body=[-2, 0, 0], neck=[4, 0, 0], head=[4, 0, 4], jaw=16, ear_back=10, tail=[58, 14, 8])),
    (1.84, dict(at=[0, -3.0, -2.6], body=[13, 0, 0], neck=[-8, 0, 0], head=[-8, 0, -4], jaw=16, ear_back=32, tail=[84, 22, 10])),                      # is hauled
    (2.08, dict(at=[0, -4.0, .6], body=[-14, 0, 0], neck=[-4, 0, 0], head=[2, 0, 0], jaw=16, ear_back=18, tail=[60, 14, 6])),
    (2.24, dict(at=[0, -3.0, 1.7], body=[-22, 0, 0], neck=[-3, 0, 0], head=[3, 0, -2], jaw=16, ear_back=23, tail=[70, 16, 7])),
    (2.36, dict(at=[0, -4.6, 2.8], body=[-30, 0, 0], neck=[-1, 0, 0], head=[4, 0, -4], jaw=16, ear_back=28, tail=[80, 18, 8])),                      # it hauls
    (2.62, dict(at=[0, -4.2, 2.0], body=[-24, 0, 0], neck=[-2, 0, 0], head=[4, 0, 0], jaw=16, ear_back=18, tail=[64, 14, 6])),
    (3.30, dict(at=[0, -4.0, .8], body=[-18, 0, 0], neck=[-3, 0, 0], head=[2, 0, 0], jaw=16, ear_back=26, tail=[66, 14, 6])),
    (3.62, dict(at=[0, -3.8, -.4], body=[-12, 0, 0], neck=[-4, 0, 0], head=[0, 0, 0], jaw=16, ear_back=22, tail=[60, 14, 6])),
    (4.24, dict(at=[0, -3.4, 1.6], body=[-24, 0, 0], neck=[-2, 0, 0], head=[3, 0, 0], jaw=16, ear_back=24, tail=[72, 16, 8])),
    (4.56, dict(at=[0, -4.4, 3.4], body=[-34, 0, 0], neck=[2, 0, 0], head=[4, 0, 5], jaw=16, ear_back=32, tail=[90, 18, 8])),
    (LET, dict(at=[0, -4.5, 3.8], body=[-36, 0, 0], neck=[2, 0, 0], head=[2, 0, 4], jaw=16, ear_back=30, tail=[90, 18, 8])),
    (5.13, dict(at=[0, -.6, 3.2], body=[-46, 0, 0], chest=[2, 0, 0], neck=[-2, 0, 0], head=[-30, 0, 0], jaw=16, ear_back=8, tail=[84, 26, 16])),                    # over it goes
    (5.30, dict(at=[0, -4.2, 2.2], body=[-48, 0, 0], chest=[6, 0, 0], hips=[-8, 0, 0], neck=[8, 0, 0], head=[-32, 0, 0], jaw=16, ear_back=4, tail=[82, 28, 16])),
    (5.42, dict(at=[0, -4.8, 1.6], body=[-31, 0, 0], chest=[16, 0, 0], hips=[-8, 0, 0], neck=[26, 0, 0], head=[12, 0, 0], jaw=16, ear_back=-2, tail=[66, 24, 14])),                     # bump
    (5.58, _seat(neck=[10, 0, 0], head=[-7, 0, 0], jaw=16, ear_back=-14)),
    (6.00, _seat(neck=[10, 0, 0], head=[-7, 0, 0], jaw=16, ear_back=-14)),                    # what?
    (6.18, _seat(neck=[26, 0, 0], head=[26, 0, 0], jaw=16, ear_back=-20)),                     # the stick!
    (6.46, _seat(neck=[26, 0, 0], head=[27, 0, 10], jaw=16, ear_back=-20)),
    (6.60, _seat(at=[0, -5.0, 1.4], chest=[18, 0, 0], neck=[32, 0, 0], head=[30, 0, 0], jaw=16, ear_back=10)),                      # and...
    (TOSSES, _seat(at=[0, -3.9, 1.8], body=[-38, 0, 0], chest=[6, 0, 0], neck=[-16, 0, 0], head=[-54, 0, 0], jaw=40, ear_back=24)),   # up!
    (6.84, _seat(at=[0, -4.6, 1.8], body=[-37, 0, 0], chest=[8, 0, 0], neck=[-10, 0, 0], head=[-58, 0, 0], jaw=36, ear_back=4)),
    (7.04, _seat(at=[0, -4.6, 1.8], body=[-37, 0, 0], chest=[8, 0, 0], neck=[-10, 0, 0], head=[-50, 0, 0], jaw=36, ear_back=-14)),
    (CATCH, _seat(at=[0, -4.2, 1.4], body=[-32, 0, 0], chest=[12, 0, 0], neck=[6, 0, 0], head=[-16, 0, 0], jaw=26, ear_back=14)),      # snap
    (7.30, _seat(at=[0, -4.9, 1.4], body=[-31, 0, 0], chest=[17, 0, 0], neck=[24, 0, 0], head=[14, 0, 0], jaw=16, ear_back=10)),
    (7.44, _seat(at=[0, -4.3, 1.5], neck=[4, 0, 0], head=[-10, 0, 0], jaw=16, ear_back=-10)),
    (7.56, dict(at=[0, -2.6, 1.0], body=[-24, 0, 0], chest=[8, 0, 0], hips=[-4, 0, 0], neck=[2, 0, 0], head=[-10, 0, 0], jaw=16, ear_back=-8, tail=[80, 20, 10])),
    (7.74, dict(at=[0, 0, -.4], body=[-7, 0, 0], chest=[-4, 0, 0], neck=[-18, 0, 0], head=[-18, 0, 0], jaw=16, ear_back=-14, tail=[98, 18, 6], sway=[-12, -10, -6])),       # its moment
    (7.90, dict(at=[0, 0, -.4], body=[-7, 0, 0], chest=[-4, 0, 0], neck=[-18, 0, 0], head=[-18, 0, 0], jaw=16, ear_back=-14, tail=[98, 18, 6], sway=[12, 10, 6])),
    (8.04, dict(at=[0, -2.0, .6], body=[-1, 0, 0], neck=[-8, 0, 0], head=[-10, 0, 0], jaw=16, ear_back=0, tail=[80, 16, 8])),
    (8.17, dict(at=[0, .9, .2], body=[-11, 0, 0], chest=[-2, 0, 0], neck=[-14, 0, 0], head=[-14, 0, 0], jaw=16, ear_back=14, tail=[66, 24, 14])),       # away with it
    (8.32, dict(at=[0, .1, -.4], body=[8, 0, 0], neck=[-14, 0, 0], head=[-4, 0, 0], jaw=16, ear_back=-18, tail=[82, 10, 2])),
    (8.42, dict(at=[0, -1.5, .3], body=[1, 0, 0], neck=[-8, 0, 0], head=[-6, 0, 0], jaw=16, ear_back=0, tail=[72, 18, 10])),
    (8.56, dict(at=[0, 1.2, .2], body=[-12, 0, 0], chest=[-2, 0, 0], neck=[-14, 0, 0], head=[-16, 0, 0], jaw=16, ear_back=14, tail=[68, 26, 16])),
    (8.71, dict(at=[0, .1, -.2], body=[7, 0, 0], neck=[-14, 0, 0], head=[-4, 0, 0], jaw=16, ear_back=-18, tail=[84, 10, 2])),
    (8.83, dict(at=[0, -1.4, .2], body=[0, 0, 0], neck=[-8, 0, 0], head=[-8, 0, 0], jaw=16, ear_back=-6, tail=[78, 16, 8], sway=[8, 8, 6])),
    (9.06, dict(at=[0, -.1, 0], body=[-1, 0, 0], neck=[-12, 0, 0], head=[-12, 0, 0], jaw=16, ear_back=-10, tail=[64, 14, 6], sway=[-8, -8, -6])),
    (TUG, dict(jaw=_BITES)),
]
_TA_PATH = [(0, 0, 14.15, 0), (1.52, 0, 14.15, 0), (1.90, 0, 18.15, 0), (2.10, 0, 18.15, 0), (2.42, 0, 12.15, 0), (3.30, 0, 12.15, 0), (3.60, 0, 14.55, 0), (4.30, 0, 13.95, 0), (4.60, 0, 14.95, 0), (LET, 0, 14.95, 0),
            (5.40, 0, 16.55, 0), (8.72, 0, 16.55, 0), (9.24, 0, 15.15, -8), (TUG, 0, 15.15, -8)]
_TB_PATH = [(0, 2, -25.55, 180), (.62, 2, -25.55, 180), (1.00, .8, -13.95, 180), (1.20, .6, -12.15, 180), (1.52, .4, -12.15, 180), (1.90, 0, -8.15, 180), (2.10, 0, -8.15, 180), (2.42, 0, -14.15, 180), (3.30, 0, -14.15, 180), (3.60, 0, -11.75, 180),
            (4.30, 0, -13.55, 180), (4.60, 0, -14.95, 180), (LET, 0, -14.95, 180), (5.36, 0, -19.15, 180), (8.02, 0, -19.15, 180), (8.36, 4.4, -22.05, 126), (8.42, 4.4, -22.05, 126), (8.74, 13.0, -26.55, 84),
            (TUG, 13.0, -26.55, 84)]


def _hop(t, lands, up=2.8):
    """All four: forefeet, then hind feet. lands: the time at which it is where they come down."""
    return [("fl", t, t + .20, 0, 0, up + 1, lands), ("fr", t + .01, t + .21, 0, 0, up + 1, lands), ("bl", t + .10, t + .29, 0, 0, up, lands), ("br", t + .11, t + .30, 0, 0, up, lands)]


_TA_STEPS = [("bl", 1.44, 1.58, .8, -1.0, 1.2, 1.9), ("br", 1.60, 1.74, -.8, -1.0, 1.2, 1.9), ("fl", 1.56, 1.72, .8, -3.4, 1.2, 1.9), ("fr", 1.74, 1.90, -.8, -3.4, 1.2, 1.9),
             ("fl", 2.12, 2.38, .8, -4.0, 0, 2.42), ("fr", 2.12, 2.36, -.8, -4.6, 0, 2.42), ("bl", 2.18, 2.32, .8, -2.0, 1.4, 2.42), ("br", 2.32, 2.54, -.8, -1.6, .8, 2.42),
             ("br", 3.30, 3.44, -.9, -1.6, 1.2, 3.60), ("bl", 3.46, 3.60, .9, -1.6, 1.2, 3.60), ("fl", 3.34, 3.50, .8, -4.2, 1.0, 3.60), ("fr", 3.52, 3.66, -.8, -4.2, 1.0, 3.60),
             ("fl", 4.30, 4.44, .9, -5.0, 1.0, 4.60), ("bl", 4.42, 4.56, 1.1, -2.6, 1.0, 4.60), ("br", 4.66, 4.80, -1.1, -2.6, .8, 4.60),
             ("bl", 5.12, 5.30, 1.0, -.6, 1.6, 5.4), ("br", 5.26, 5.42, -1.0, -.6, 1.6, 5.4), ("fl", 5.03, 5.37, .3, -.6, 2.6, 5.4), ("fr", 5.10, 5.44, -.3, -.4, 2.4, 5.4),
             ("fr", 8.74, 8.90, 0, 0, 1.4, 9.3), ("bl", 8.86, 9.02, 0, 0, 1.2, 9.3), ("fl", 8.98, 9.14, 0, 0, 1.4, 9.3), ("br", 9.10, 9.26, 0, 0, 1.2, 9.3)]
_TB_STEPS = [("fl", .24, .38, .3, -3.4, 1.4), ("fr", .26, .40, -.3, -3.4, 1.4), ("fl", .64, .96, .3, -.4, 3.4), ("fr", .65, .97, -.3, -.4, 3.4), ("bl", .72, 1.04, 0, 0, 2.8, 1.1), ("br", .73, 1.05, 0, 0, 2.8, 1.1),
             ("fr", 1.06, 1.18, -.4, -.6, 1.2, 1.2), ("fl", 1.30, 1.42, .5, -1.6, 1.0),
             ("fl", 1.58, 1.86, .8, -4.0, 0, 1.9), ("fr", 1.58, 1.84, -.8, -4.6, 0, 1.9), ("bl", 1.64, 1.78, .8, -2.0, 1.4, 1.9), ("br", 1.76, 2.00, -.8, -2.6, .7, 1.9),
             ("bl", 2.06, 2.22, .9, -1.6, .8, 2.42), ("br", 2.22, 2.42, -.9, -1.6, .8, 2.42), ("fl", 2.12, 2.28, .8, -4.0, 1.2, 2.42), ("fr", 2.28, 2.46, -.8, -4.0, .8, 2.42),
             ("fl", 3.32, 3.58, .8, -4.2, 0, 3.60), ("fr", 3.32, 3.60, -.8, -4.6, 0, 3.60), ("bl", 3.38, 3.52, .9, -2.0, 1.2, 3.60), ("br", 3.54, 3.68, -.9, -2.0, 1.2, 3.60),
             ("bl", 4.26, 4.40, 1.1, -2.6, 1.2, 4.60), ("br", 4.42, 4.56, -1.1, -2.6, 1.2, 4.60), ("fl", 4.34, 4.50, .9, -5.0, 1.0, 4.60), ("fr", 4.52, 4.66, -.9, -5.0, 1.0, 4.60),
             ("bl", 5.02, 5.20, .7, -4.8, 1.6, 5.40), ("br", 5.08, 5.28, -.7, -4.8, 1.6, 5.40), ("fl", 5.02, 5.42, .3, 0, 7.0, 5.40), ("fr", 5.06, 5.48, -.3, 0, 5.6, 5.40),
             ("bl", 7.44, 7.62, .2, -.4, 1.4, 7.5), ("br", 7.54, 7.72, -.2, -.4, 1.4, 7.5), *_hop(8.08, 8.38), *_hop(8.46, TUG)]
# the stick while both have it: its middle, stage px, and which way it points from a's mouth to b's (degrees to b's own left, and up)
_HOLD = [(TAKE, 0, 7.6, 1.6, 0, 0), (1.52, 0, 7.4, 1.6, 0, 0), (1.90, 0, 6.6, 5.6, 0, -4), (2.10, 0, 6.6, 5.2, 0, -2), (2.42, 0, 6.6, -1.2, 0, 4), (2.64, 0, 6.8, -.6, 0, 2), (3.30, 0, 6.8, -.6, 0, 0), (3.60, 0, 6.6, 1.8, 0, -2),
         (4.30, 0, 6.8, 0, 0, 0), (4.60, 0, 6.8, 0, 0, 0), (LET, 0, 6.8, -.2, 0, 0)]
TURNS = 180.0                             # how far it spins in the air besides
SHAKE_A, SHAKE_B = (2.60, .74, 3.8), (3.62, .70, 4.1)     # when, how long, how often a second
_LEAVES = 62.0                            # how far to the side it sticks out of a's mouth at first


def _swing(t, shake, late=0.0):
    a, long, rate = shake
    u = (t - a) / long
    return math.sin(math.pi * u) ** .7 * math.sin(2 * math.pi * (rate * (t - a) - late)) if 0 < u < 1 else 0.0


def _along(d):
    """The turn of a stick that points that way (its length is its own x)."""
    d = unit(d)
    z = unit(cross(d, [0, 1, 0]))
    return from_axes(d, cross(z, d), z)


class Tug:
    """Both cubs and their stick. While one mouth has it, it goes with that head; while both have it, it leads and both heads come to its ends."""
    HALF = (TUG_LONG / 2 - BITE) * CUB        # from its middle to a mouth, stage px

    def __init__(self, rig):
        self.rig, self.known = rig, {}

        def live(mine, other, sign):
            def more(t):
                w, x, y, z = (sign * _swing(t, mine, k) for k in (0, .10, .20, .30))
                v, q = -sign * _swing(t, other, .22), -sign * _swing(t, other, .34)       # it is shaken: the head first, too
                pull = ramp(t, 4.40, 4.60) * (1 - ramp(t, 4.92, LET))
                wag = 12 * math.sin(2 * math.pi * 3 * t) * (ramp(t, .15, .3) * (1 - ramp(t, .75, .95)) if sign < 0 else 0)
                return {"head": [0, 16 * w + 9 * v, 20 * w + 13 * v], "neck": [0, 8 * x + 5 * v, 0], "chest": [0, 5 * y, 4 * y + 3 * q], "hips": [0, -5 * z, -4 * z], "body": [0, 0, 3 * y + 2 * q],
                        "ear_l": 16 * x + 14 * q, "ear_r": 16 * x + 14 * q, "sway": [10 * z + 8 * q + wag, 10 * z + 8 * q + wag, 6 * z + wag], "at": [.35 * pull * rough(t, 3 + sign), 0, .35 * pull * rough(t, 7 + sign)]}
            return more
        path = lambda p: [(t, x / CUB, z / CUB, yaw) for t, x, z, yaw in p]  # noqa: E731
        self.a = Part(rig, _TA, path(_TA_PATH), _TA_STEPS, live(SHAKE_A, SHAKE_B, 1))
        self.b = Part(rig, _TB, path(_TB_PATH), _TB_STEPS, live(SHAKE_B, SHAKE_A, -1))

    def place(self, who, t):
        x, z, yaw = who.place(t)
        return x * CUB, z * CUB, yaw

    def _head(self, who, st, t):
        """(its head's turn, its grip's place) on the stage."""
        at = self.place(who, t)
        m, _ = self.rig.fk_world({"body": {"rotation": st["body"]}, "chest": {"rotation": st["chest"]}, "neck": {"rotation": st["neck"]}}, ("body",))
        return mat_mul(_facing(at[2]), aimed_m(st["head"])), on_stage(at, who.point(st, "head", GRIP), CUB)

    def _out(self, head, deg):
        m, p = head
        return p, mat_vec(m, [math.sin(math.radians(deg)), 0, -math.cos(math.radians(deg))])

    def held(self, t):
        """While both have it: (its middle, the way it points from a to b)."""
        _, x, y, z, yaw, up = [t, *track(t, [(k[0], k[1:]) for k in _HOLD])]
        w = _swing(t, SHAKE_A) - _swing(t, SHAKE_B)
        x += 1.1 * w
        yaw += 13 * (_swing(t, SHAKE_A) + _swing(t, SHAKE_B))
        c = math.cos(math.radians(up))
        d = [c * math.sin(math.radians(yaw)), math.sin(math.radians(up)), -c * math.cos(math.radians(yaw))]
        k = ramp(t, TAKE, TAKE + .34)
        if k < 1:
            p, d0 = self._out(self._head(self.a, self.a.stance(t), t), _LEAVES * (1 - .5 * k))
            d = unit([a + (b - a) * k for a, b in zip(d0, d)])
            mid = vadd(p, [self.HALF * v for v in d0])
            return [a + (b - a) * k for a, b in zip(mid, (x, y, z))], d
        return [x, y, z], d

    def _comes(self, who, st, t, goal, w):
        """That share of the way to its end of the stick: the whole trunk first, then neck and chest."""
        own = off_stage(self.place(who, t), goal, CUB)
        now = who.point(st, "head", GRIP)
        st = dict(st, at=[st["at"][0] + .5 * w * (own[0] - now[0]), st["at"][1] + .4 * w * max(0.0, own[1] - now[1]), st["at"][2] + .8 * w * (own[2] - now[2])])
        now2 = who.point(st, "head", GRIP)
        rest = [n2 + (n + w * (o - n) - n2) for n, n2, o in zip(now, now2, own)]
        return who.reach(st, rest, 1.0, GRIP, at=1.0)

    def at(self, t):
        """(a's stance, b's stance, the stick's middle, the way it points)"""
        if t in self.known:
            return self.known[t]
        sa, sb = self.a.stance(t), self.b.stance(t)
        if t < TAKE - .26:
            p, d = self._out(self._head(self.a, sa, t), _LEAVES)
            mid = vadd(p, [self.HALF * v for v in d])
        else:
            mid, d = self.held(min(max(t, TAKE), LET))
            wa, wb = ramp(t, TAKE - .001, TAKE) * (1 - ramp(t, LET - .04, LET + .24)), ramp(t, TAKE - .26, TAKE) * (1 - ramp(t, LET, LET + .22))
            if t < TAKE:
                p, d = self._out(self._head(self.a, sa, t), _LEAVES)
                mid = vadd(p, [self.HALF * v for v in d])
            if wa:
                sa = self._comes(self.a, sa, t, vsub(mid, [self.HALF * v for v in d]), wa)
            if wb:
                sb = self._comes(self.b, sb, t, vadd(mid, [self.HALF * v for v in d]), wb)
            if t > LET:                                      # b's: it goes with b's head, up it goes, and it goes with b's head again
                if TOSSES < t < CATCH:
                    sb = self._snaps(sb, t)
                if t <= TOSSES:
                    m, p = self._head(self.b, sb, t)
                    d = [-v for v in mat_vec(m, self._leaves_b())]
                    mid = vsub(p, [self.HALF * v for v in d])
                elif t < CATCH:
                    mid, d = self._flies(t)
                else:
                    m, mid = self._head(self.b, sb, t)
                    d = mat_vec(m, [1, 0, 0])
        self.known[t] = sa, sb, mid, d
        return self.known[t]

    def _flies(self, t):
        """Out of b's mouth and into it again: nothing but its weight moves it, and it turns over on the way."""
        if not hasattr(self, "_way"):
            _, _, p0, d0 = self.at(TOSSES)
            m1, p1 = self._head(self.b, self.b.stance(CATCH), CATCH)
            self._way = p0, _along(d0), p1, _along(mat_vec(m1, [1, 0, 0]))
        p0, r0, p1, r1 = self._way
        long, s, g = CATCH - TOSSES, t - TOSSES, FALL * CUB
        q = [a + (b - a) * s / long for a, b in zip(p0, p1)]
        q[1] += .5 * g * s * (long - s)
        m = mat_mul(turn_y(TURNS * s / long), blend_turn(r0, r1, s / long))
        return q, [m[i][0] for i in range(3)]

    def _snaps(self, sb, t):
        """The mouth comes over the stick from behind it, open, and is there when it is."""
        w, u = ramp(t, CATCH - .12, CATCH - .04), 1 - ramp(t, CATCH - .04, CATCH)
        if not w:
            return sb
        mid, _ = self._flies(t)
        return self.b.reach(sb, off_stage(self.place(self.b, t), mid, CUB), w, [GRIP[0], GRIP[1], GRIP[2] - 1.8 * u], at=1.0)

    def _leaves_b(self):
        """Which way it sticks out of b's mouth when a lets go (b's head's own frame)."""
        if not hasattr(self, "_was"):
            _, sb, _, d = self.at(LET)
            self._was = mat_vec(transpose(self._head(self.b, sb, LET)[0]), [-v for v in d])
        return self._was

    def stand(self, st, sat=0.0):
        def held(pose, rest):
            return {f: (*rest_of(rest[f]), way) for f, way in _knees(self.rig, pose, sat).items()}

        def rest_of(r):
            return r[0], lambda shin, turned=r[1]: mat_mul(shin, turned)
        pose = posed(self.rig, st, held if sat else None)
        for _ in range(3):                                   # (folded, its shins lie on the ground, not in it)
            low = _lowest_leg(self.rig, pose) * (1 - sat)
            if low > -.06:
                break
            st["at"] = [st["at"][0], st["at"][1] - low, st["at"][2]]
            pose = posed(self.rig, st, held if sat else None)
        return pose

    def both(self, t):
        sa, sb, _, _ = self.at(t)
        sat = ramp(t, 5.00, 5.26) * (1 - ramp(t, 7.42, 7.72))
        return (self.stand(dict(sa)), self.place(self.a, t)), (self.stand(dict(sb), sat), self.place(self.b, t))


def _tug(rig, rest):
    return Tug(rig).both


def tug_stick(rig):
    """t -> (the middle of cub_tug's stick, its turn), stage px: the one place that says where it is."""
    tug = Tug(rig)

    def at(t):
        _, _, mid, d = tug.at(t)
        return mid, _along(d)
    return at


def tug_boxes(rig):
    """t -> the stick's one box as eight corners, stage px (to look at it in a film)."""
    at, h, half = tug_stick(rig), THICK / 2 * CUB, TUG_LONG / 2 * CUB

    def boxes(t):
        p, m = at(t)
        return [[vadd(p, mat_vec(m, q)) for q in _box([-half, -h, -h], [half, h, h])]]
    return boxes


def make_stick(rig, bake):
    """The stick's own clips, for its model spotted_hyena_stick (one box, LONG px long along x, its middle at 0): cub_stick in the cub's own frame, cub_tug
    on the stage. The game draws it by these while the cubs' clips play, and else across the mouth of the one that holds it."""
    alone, pulled = stick_at(rig), tug_stick(rig)

    def pose(where, scale):
        def at(t):
            p, m = where(t)
            return {"stick": {"position": list(p), "rotation": rot(m), "scale": scale}}
        return at
    return {"cub_stick": bake(rig, "cub_stick", STICK, round(STICK * 40), pose(alone, [1, 1, 1]), loop=False),
            "cub_tug": bake(rig, "cub_tug", TUG, round(TUG * 40), pose(pulled, [CUB * TUG_LONG / LONG, CUB, CUB]), loop=False),
            "held": bake(rig, "held", 1.0, 1, pose(lambda t: ([0, 0, 0], turn_y(0)), [1, 1, 1]), loop=False),
            "held_long": bake(rig, "held_long", 1.0, 1, pose(lambda t: ([0, 0, 0], turn_y(0)), [TUG_LONG / LONG, 1, 1]), loop=False)}


SCENES = {"cub_climb": (CLIMB, _climb, 1.0), "cub_tug": (TUG, _tug, CUB)}


# --- into the maker ------------------------------------------------------------------------------------------------------
def make(rig, bake, rest):
    """{name: clip} of both duets' parts; rest(t, add): the maker's own resting pose, with something done to it before its legs are told."""
    out = spotted_hyena_meet.make(rig, bake, {n: (long, lambda rig, scene=scene: scene(rig, rest), size) for n, (long, scene, size) in SCENES.items()})
    idle, feet = posed(rig, Part(rig, [(0.0, {}), (1.0, {})], [(0.0, 0, 0, 0), (1.0, 0, 0, 0)], []).stance(0.0)), [f"leg_{f}_paw" for f in FEET]
    for n, (long, scene, _) in SCENES.items():               # (whoever ends in idle ends on idle, each foot under it: clip_check's seam does not see that)
        for who, (pose, _) in zip("ab", scene(rig, rest)(long)):
            if (n, who) == ("cub_climb", "a"):
                continue
            (m0, o0), (m1, o1) = (rig.fk_world(q, feet) for q in (idle, pose))
            off = max(math.dist(rig.world_pt(m0, o0, b, rig.piv[b]), rig.world_pt(m1, o1, b, rig.piv[b])) for b in feet)
            if off > .05:
                raise SystemExit(f"{n}_{who}: a foot ends {off:.2f} px off idle")
    return out


def into_plan(plan):
    c = plan["checks"]
    for n in SCENES:
        for k in "ab":
            c["feet_free"].append(f"{n}_{k}")
            c["tuck_ok"].append(f"{n}_{k}")
    c["feet_up_ok"].update(cub_climb_b="*", cub_tug_b=["l1", "r1"])              # (on her back, and off the ground in the pounce: the duet's own check sees to it)
    same = {"partner": "spotted_hyena", "size_b": CUB, "water_ok": False, "entry_clip": "idle", "exit_clip": "idle"}
    paws = ["leg_fl_paw", "leg_fr_paw", "leg_bl_paw", "leg_br_paw"]
    plan["duets"]["cub_climb"] = {
        "about": "A cub (b, drawn at size_b) climbs onto a resting grown one's back and stands there, until she sighs and leans and it slides off onto its bottom.",
        "clip_a": "cub_climb_a", "clip_b": "cub_climb_b", "size_a": 1.0, "arena_radius": 38.0, **same, "entry_clip_a": "rest", "exit_clip_a": "rest", "soft_bones": paws,
        "beats": [{"t": ON + .1, "name": "paws_on_her", "kind": "contact", "bone_a": "chest", "bone_b": "leg_fl_paw", "max_gap": 1.0},
                  {"t": 4.6, "name": "king", "kind": "contact", "bone_a": "body", "bone_b": "leg_bl_paw", "max_gap": 1.0},
                  {"t": SLIP, "name": "leans", "kind": "event"}, {"t": BUMP, "name": "bump", "kind": "event"}]}
    plan["duets"]["cub_tug"] = {
        "about": "Two cubs (both drawn at the same small size) pull at one stick; a opens its mouth for a better grip, b sits down with it and hops off.",
        "clip_a": "cub_tug_a", "clip_b": "cub_tug_b", "size_a": CUB, "arena_radius": 44.0, **same, "soft_bones": ["head"],
        "beats": [{"t": TAKE, "name": "takes_the_other_end", "kind": "event"}, {"t": LET, "name": "lets_go", "kind": "event"}]}
    return plan
