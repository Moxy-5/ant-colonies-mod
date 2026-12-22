"""The pose kit of the python and the scrub hare (2026-12-22, tools/python_hare_duet.py; docs/plans/python-hunt.md).

It holds ways of building only, no story: how a python's body lies along a line on the ground (and over itself, and over
a hare), how a hare sits, lies, hangs from a mouth, and pictures and films of the two in their real coats with a camera
that stays close (the python is eight blocks long and the hare not one: a camera that takes in both shows neither).

The stage: sixteenths of a block (px), +x the stage's left, +y up, -z its front. A place is (x, z, yaw), yaw in degrees,
+ to the left; 0 faces -z. Both animals are drawn at size 1 here.

THE PYTHON is a chain of stiff pieces from the snout back: the head (10.5 px), then 28 pieces of about 4.2 px, 128 px in
all. It is 6 px wide at the neck, 9 in the middle (about 7.5 high), 3 at the tail. It is laid with

    S = Snake()
    line = through([[x, z], [x, z], ...])            a smooth line on the ground from the snout back
    sp = S.along(line, lift=lambda s: 0.0)           the body on it; lift: how far the belly is off the ground, s px back
                                                     from the snout (or a list of (s, px) keys)
    sp = S.bent(yaws, at=(joint, x, z), lift=...)    the same from each piece's own heading (28 + the head's; degrees,
                                                     0 pointing -z, + to the left), one joint standing at a place
    sp = S.blend(sp, sq, w, anchor=joint)            between two layings, by the headings (so it never shrinks or cuts
                                                     across itself), that joint keeping its own straight way
    pose = S.pose(sp, place, jaw=0, pitch=0, yaw=0, roll=0, fat=[(s, amount, wide)], eyes=0..1, brow=0, tongue=0..1, dip=0)
        jaw: degrees open. pitch, yaw, roll: the head's own turn on its neck (+ pitch: nose down; + yaw: to its left).
        fat: a swallowed lump: s px back from the snout, amount 0.6 = 60 % thicker, wide: how long it is (px)
        tongue: how far out (0 to 1); dip: the fork's turn (+ down). place: the model's root (a number for the game, any
        place will do: the body lies where sp says)
    S.mouth(pose, place, back=6.0)                   the middle of its mouth, back px in from the snout; (point, turn)

Joint numbers: 0 the snout, 1 the skull's joint, 2 .. 28 the pieces' joints, 29 the tail's tip; S.s[j] px from the snout.

THE HARE is the hare maker's own pose maker (tools/scrub_hare_models.py: _idle(t), _rest(t), _flat(t), _graze(t),
_bound(u, HOP or RUN), _body, _stand, _leg, _ears ...), 13 px long, 4.5 wide, 8 high and 13.5 to the ear tips, with

    H = Hare()
    p = H.sit(dy=, pitch=, flex=, neck=(x, y, z), head=(x, y, z), ears=back, left=(turn, lean), right=.., fold=,
              front=, hind=, nose=, jaw=)            standing on its feet. pitch + nose down; ears 0 upright, 86 flat back;
                                                     front, hind: those feet that far ahead of where they sit
    p = H.loose(back=, neck=, head=, ears=, fore=(a, b, c), rear=(a, b, c), spread=)   legs hung by their joints' turns:
                                                     no ground. fore, rear: - swings a piece's foot end forward
    H.set(p, place, at=[x, y, z], turn=matrix, hold=(bone, point))   the whole body so that a point of it (at rest) is at a
                                                     place with that turn: held in a mouth, lying on its side
    turn = facing(yaw, pitch, roll)                  + pitch nose down, + roll onto its left side; matrices multiply

PICTURES (the stage in the game's own coats and light):
    board([(label, [(S, pose, place), (H, pose, place)]), ...], "x.png", eye=[x, y, z], wide=30, cams=("side", "three"),
          black=False)                               wide: half the width seen, px; eye: what the camera looks at
                                                     (a list: one for all; or a function of the row's number)
    clip_board / film: the same of two clips in time (python_hare_duet.py shows the use)
Cameras (hunt_film.CAMS): side (looks from the stage's right, from -x), side2 (from +x), three, three2, front, back, back2, top, or any (x, y, z).
python tools/python_hare_kit.py out.png              a try of everything
"""
import base64
import io
import json
import math
import subprocess
import sys
import tempfile
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import clip_check as cc  # noqa: E402
import hunt_film as hf  # noqa: E402
import hunt_kit as hk  # noqa: E402
import motion_kit as mk  # noqa: E402
import scrub_hare_models as hm  # noqa: E402
import viewer_shot  # noqa: E402
import anim_lab as lab  # noqa: E402
from model_parts import euler, from_axes, mat_mul, mat_vec, rot, transpose, vadd, vlen, vsub  # noqa: E402
from hunt_kit import clamp, cross, mixv, nearest_turn, ss, track, unit  # noqa: E402,F401

ASSETS = hk.ASSETS


def facing(yaw=0.0, pitch=0.0, roll=0.0):
    """A body's turn on the stage: turned to yaw (+ left), then nose down by pitch, then rolled onto its left by roll."""
    d, left = mk.stage_vectors(yaw)
    # the body's own axes at that yaw: x its left, y up, z its back
    m = from_axes([left[0], 0.0, left[1]], [0.0, 1.0, 0.0], [-d[0], 0.0, -d[1]])
    return mat_mul(mat_mul(m, euler([pitch, 0.0, 0.0])), euler([0.0, 0.0, roll]))


def _inverse(m):
    (a, b, c), (d, e, f), (g, h, i) = m
    A, B, C = e * i - f * h, f * g - d * i, d * h - e * g
    k = 1.0 / (a * A + b * B + c * C)
    return [[A * k, (c * h - b * i) * k, (b * f - c * e) * k], [B * k, (a * i - c * g) * k, (c * d - a * f) * k],
            [C * k, (b * g - a * h) * k, (a * e - b * d) * k]]


class Kit(hk.Actor):
    """hunt_kit's Actor for an animal that has no hoofed or clawed rig: where its points are, and its boxes."""

    def __init__(self, name):
        self.name, self.size = name, 1.0
        self.animal = cc.Animal(name)
        self.model = lab.Model(name)
        self.da = self.animal.drawn_ahead()
        geo = json.loads((ASSETS / f"geo/entity/{name}.geo.json").read_text(encoding="utf-8"))
        self.bones = geo["minecraft:geometry"][0]["bones"]
        self.piv = {b["name"]: list(b["pivot"]) for b in self.bones}
        self.parent = {b["name"]: b.get("parent") for b in self.bones}
        self.anims = json.loads((ASSETS / f"animations/entity/{name}.animation.json").read_text(encoding="utf-8"))["animations"]
        self.cat, self._chains = False, {}


# --- lines on the ground ----------------------------------------------------------------------------------------------
class through:
    """A smooth line through points (x, z), its length measured, going on straight past both ends."""

    def __init__(self, pts, step=0.4):
        n = len(pts)
        ext = [[2 * pts[0][i] - pts[1][i] for i in (0, 1)], *pts, [2 * pts[-1][i] - pts[-2][i] for i in (0, 1)]]
        out = [list(pts[0])]
        for k in range(n - 1):
            p0, p1, p2, p3 = ext[k:k + 4]
            d = [max(1e-6, math.dist(a, b)) ** 0.5 for a, b in ((p0, p1), (p1, p2), (p2, p3))]
            m = max(2, int(math.dist(p1, p2) / step))
            m1 = [(p1[i] - p0[i]) / d[0] - (p2[i] - p0[i]) / (d[0] + d[1]) + (p2[i] - p1[i]) / d[1] for i in (0, 1)]
            m2 = [(p2[i] - p1[i]) / d[1] - (p3[i] - p1[i]) / (d[1] + d[2]) + (p3[i] - p2[i]) / d[2] for i in (0, 1)]
            for j in range(1, m + 1):
                u = j / m
                a, b, c, e = 2 * u ** 3 - 3 * u * u + 1, u ** 3 - 2 * u * u + u, 3 * u * u - 2 * u ** 3, u ** 3 - u * u
                out.append([a * p1[i] + b * d[1] * m1[i] + c * p2[i] + e * d[1] * m2[i] for i in (0, 1)])
        self.p, self.s = out, [0.0]
        for a, b in zip(out, out[1:]):
            self.s.append(self.s[-1] + math.dist(a, b))
        self.length = self.s[-1]

    def __call__(self, s):
        P, S = self.p, self.s
        if s <= 0.0 or s >= S[-1]:
            a, b, s0 = (P[0], P[1], 0.0) if s <= 0.0 else (P[-2], P[-1], S[-1])
            e, L = (P[0] if s <= 0.0 else P[-1]), max(1e-9, math.dist(a, b))
            return [e[i] + (b[i] - a[i]) / L * (s - s0) for i in (0, 1)]
        lo, hi = 0, len(S) - 1
        while hi - lo > 1:
            m = (lo + hi) // 2
            lo, hi = (m, hi) if S[m] <= s else (lo, m)
        f = (s - S[lo]) / max(1e-9, S[hi] - S[lo])
        return [P[lo][i] + (P[hi][i] - P[lo][i]) * f for i in (0, 1)]


def keys(lift):
    """A height along the body from a number, a list of (s, px) keys (smooth between them) or a function."""
    if callable(lift):
        return lift
    if isinstance(lift, (int, float)):
        return lambda s: float(lift)
    return track({s: v for s, v in lift})


# --- the python -------------------------------------------------------------------------------------------------------
class Snake(Kit):
    BONES = ["head", "neck_1", "neck_2", "body_1"] + [f"body_{i}" for i in range(2, 19)] + [f"tail_{i}" for i in range(1, 9)]
    N = 30                                                                      # its joints, snout and tail's tip counted

    def __init__(self):
        super().__init__("african_rock_python")
        pv = self.piv
        self.J = [[0.0, 2.34, -64.0], pv["head"], pv["neck_1"], pv["neck_2"], pv["body_2"]]
        self.J += [pv[f"body_{i}"] for i in range(3, 19)] + [pv[f"tail_{i}"] for i in range(1, 9)] + [[0.0, 0.487, 64.0]]
        self.s = [j[2] + 64.0 for j in self.J]
        self.L = [b - a for a, b in zip(self.s, self.s[1:])]
        self.rest = [self._upright(vsub(b, a), 0.0) for a, b in zip(self.J, self.J[1:])]
        half = {b: max(abs(c["origin"][0]) for c in v["cubes"]) for v in self.bones for b in [v["name"]] if v.get("cubes")}
        self.half = [half[b] for b in self.BONES]                               # half its width, each piece
        self.idle = self.of_pose(hk.clip_pose(self.anims, "idle", 0.0), (0.0, 0.0, 0.0))

    @staticmethod
    def _upright(back, roll):
        z = unit(back)
        x = unit(cross([0.0, 1.0, 0.0], z))
        m = from_axes(x, cross(z, x), z)
        return mat_mul(m, euler([0.0, 0.0, roll])) if roll else m

    # layings: {"yaw": each piece's heading (degrees, 0 pointing -z, + to the left), "y": each joint's lift, "at": (joint, x, z)}
    def along(self, line, lift=0.0, start=0.0):
        """The body on a line (its snout `start` px along it)."""
        h, pts, s = keys(lift), [line(start)], start
        y = [h(v) for v in self.s]
        for k, L in enumerate(self.L):
            dy = y[k + 1] - y[k] + self.J[k + 1][1] - self.J[k][1]
            r = math.sqrt(max(0.09 * L * L, L * L + (self.J[k + 1][1] - self.J[k][1]) ** 2 - dy * dy))
            lo, hi = s, s + r
            for _ in range(40):
                if math.dist(line(hi), pts[-1]) >= r:
                    break
                hi += 0.25 * r
            for _ in range(22):
                m = (lo + hi) / 2
                lo, hi = (m, hi) if math.dist(line(m), pts[-1]) < r else (lo, m)
            s = (lo + hi) / 2
            pts.append(line(s))
        yaw = []
        for a, b in zip(pts, pts[1:]):
            v = math.degrees(math.atan2(a[0] - b[0], -(a[1] - b[1])))
            yaw.append(v + (360.0 * round((yaw[-1] - v) / 360.0) if yaw else 0.0))
        return {"yaw": yaw, "y": y, "at": (0, *pts[0])}

    def bent(self, yaws, at, lift=0.0):
        h = keys(lift)
        return {"yaw": list(yaws), "y": [h(v) for v in self.s], "at": tuple(at)}

    def joints(self, sp):
        """Each joint's place on the stage [x, y, z]."""
        out = [[0.0, 0.0, 0.0]]
        y = [sp["y"][k] + self.J[k][1] for k in range(self.N)]
        for k, L in enumerate(self.L):
            r = math.sqrt(max(0.09 * L * L, L * L + (self.J[k + 1][1] - self.J[k][1]) ** 2 - (y[k + 1] - y[k]) ** 2))
            a = math.radians(sp["yaw"][k])
            out.append([out[-1][0] - math.sin(a) * r, 0.0, out[-1][2] + math.cos(a) * r])
        j, x, z = sp["at"]
        dx, dz = x - out[j][0], z - out[j][2]
        return [[p[0] + dx, y[k], p[2] + dz] for k, p in enumerate(out)]

    def moved(self, sp, joint):
        """The same laying told from another joint."""
        p = self.joints(sp)[joint]
        return {**sp, "at": (joint, p[0], p[2])}

    def blend(self, a, b, w, anchor=29):
        """w: 0 to 1, or a function of the piece's number (the head end can be ahead of the rest)."""
        f = w if callable(w) else (lambda k: w)
        n = 360.0 * round((a["yaw"][-1] - b["yaw"][-1]) / 360.0) if anchor > 14 else 360.0 * round((a["yaw"][0] - b["yaw"][0]) / 360.0)
        pa, pb = self.joints(a)[anchor], self.joints(b)[anchor]
        g = f(min(anchor, 28))
        return {"yaw": [p + (q + n - p) * f(k) for k, (p, q) in enumerate(zip(a["yaw"], b["yaw"]))],
                "y": [p + (q - p) * f(min(k, 28)) for k, (p, q) in enumerate(zip(a["y"], b["y"]))],
                "at": (anchor, pa[0] + (pb[0] - pa[0]) * g, pa[2] + (pb[2] - pa[2]) * g)}

    def turned_to(self, sp, place):
        """A laying told on the model's own frame, put at a place."""
        P = [self.to_stage(place, q) for q in self.joints(sp)]
        return {"yaw": [v + place[2] for v in sp["yaw"]], "y": list(sp["y"]), "at": (0, P[0][0], P[0][2])}

    def of_pose(self, pose, place):
        """The laying a clip's pose has."""
        P = [self.point(pose, place, "head", self.J[0])]
        P += [self.point(pose, place, b) for b in ("head", "neck_1", "neck_2", "body_2")]
        P += [self.point(pose, place, f"body_{i}") for i in range(3, 19)] + [self.point(pose, place, f"tail_{i}") for i in range(1, 9)]
        P.append(self.point(pose, place, "tail_8", self.J[-1]))
        yaw = []
        for a, b in zip(P, P[1:]):
            v = math.degrees(math.atan2(a[0] - b[0], -(a[2] - b[2])))
            yaw.append(v + (360.0 * round((yaw[-1] - v) / 360.0) if yaw else 0.0))
        return {"yaw": yaw, "y": [p[1] - j[1] for p, j in zip(P, self.J)], "at": (0, P[0][0], P[0][2])}

    def pose(self, sp, place=(0.0, 0.0, 0.0), jaw=0.0, pitch=0.0, yaw=0.0, roll=0.0, fat=(), eyes=0.0, brow=0.0, tongue=0.0,
             dip=0.0, jaw_side=0.0, rolls=None, breath=None):
        P = self.joints(sp)
        F = transpose(self.facing(place))
        L = [self.to_local(place, q) for q in P]
        W = [mat_mul(F, mat_mul(self._upright(vsub(b, a), rolls[k] if rolls else 0.0), transpose(self.rest[k])))
             for k, (a, b) in enumerate(zip(P, P[1:]))]
        # its girth, each piece as thick on the stage as asked, whatever the piece it hangs from has
        big = []
        for k in range(29):
            mid = (self.s[k] + self.s[k + 1]) / 2
            w = sum(a * math.exp(-0.5 * ((mid - s) / (0.5 * wide)) ** 2) for s, a, wide in fat)
            br = breath(mid) if breath else 0.0
            big.append((1.0 + w + br, 1.0 + 0.8 * w + 0.4 * br))
        big[0] = (1.0, 1.0)
        p = {"root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]}}
        b1 = vadd(L[3], mat_vec(W[3], vsub(self.piv["body_1"], self.J[3])))
        p["body_1"] = {"position": vsub(b1, self.piv["body_1"]), "rotation": list(rot(W[3])), "scale": [*big[3], 1.0]}
        first = mat_mul(W[3], [[big[3][0], 0, 0], [0, big[3][1], 0], [0, 0, 1.0]])
        # each next piece worked out through the real matrices, the thickness of the piece before it (and the skew that
        # gives a turned one) taken out, and aimed at where its far joint should be, so that no error adds up on the way
        for way in ((2, 1, 0), range(4, 29)):
            M, at, piv = first, b1, self.piv["body_1"]
            for k in way:
                bone = self.BONES[k]
                near, far = (k + 1, k) if k < 3 else (k, k + 1)
                at = vadd(at, mat_vec(M, vsub(self.J[near], piv)))
                piv = self.J[near]
                inv = _inverse(M)
                rest = unit(vsub(self.J[far], self.J[near]))
                z = unit(mat_vec(inv, vsub(L[far], at)))
                x0 = mat_vec(inv, mat_vec(W[k], [1.0, 0.0, 0.0]))
                d = sum(a * b for a, b in zip(x0, z))
                x = unit([a - d * b for a, b in zip(x0, z)])
                x1 = [1.0, 0.0, 0.0]                                             # (the chord at rest has no sideways part)
                R = mat_mul(from_axes(x, cross(z, x), z), transpose(from_axes(x1, cross(rest, x1), rest)))
                MR = mat_mul(M, R)
                n = [math.sqrt(sum(MR[r][c] ** 2 for r in range(3))) for c in range(3)]
                sc = [big[k][0] / n[0], big[k][1] / n[1], 1.0 / n[2]]
                p[bone] = {"rotation": list(rot(R)), "scale": sc}
                M = [[MR[r][c] * sc[c] for c in range(3)] for r in range(3)]
        r = p["head"]["rotation"]
        p["head"]["rotation"] = [r[0] + pitch, r[1] + yaw, r[2] + roll]
        p["jaw"] = {"rotation": [jaw, jaw_side, 0.0]}
        for side, s in (("left", 1), ("right", -1)):
            p[f"pupil_{side}"] = {"scale": [1.0, 1.0, 1.0 + 0.9 * eyes]}
            p[f"brow_{side}"] = {"rotation": [brow, 0.0, 0.7 * s * brow]}
        p["tongue_base"] = {"position": [0.0, 0.0, -6.6 * tongue], "rotation": [dip * 0.4 * tongue, 0.0, 0.0]}
        p["tongue_fork"] = {"rotation": [dip * tongue, 0.0, 0.0]}
        for side, s in (("left", 1), ("right", -1)):
            p[f"tongue_tip_{side}"] = {"rotation": [dip * 0.6 * tongue, 26.0 * s * tongue, 0.0]}
        return p

    def fk(self, pose, bone):
        """As the game does it, each piece's thickness handed on to the next."""
        M, at, prev = [[1.0, 0, 0], [0, 1.0, 0], [0, 0, 1.0]], [0.0] * 3, [0.0] * 3
        for b in self.chain(bone):
            tf, piv = pose.get(b, {}), self.piv[b]
            at = vadd(at, mat_vec(M, vadd(vsub(piv, prev), tf.get("position", [0.0] * 3))))
            M = mat_mul(M, euler(tf.get("rotation", [0.0] * 3)))
            sc = tf.get("scale", (1.0, 1.0, 1.0))
            M = [[M[r][c] * sc[c] for c in range(3)] for r in range(3)]
            prev = piv
        return at, M

    def lift_fat(self, sp, fat):
        """A lump lies on the ground: the body's joints up by what it is thicker there."""
        y = list(sp["y"])
        for j in range(1, self.N):
            # as thick as the thicker of the two pieces that meet in this joint
            w = max(sum(a * math.exp(-0.5 * (((self.s[i] + self.s[i + 1]) / 2 - s) / (0.5 * wide)) ** 2) for s, a, wide in fat)
                    for i in (j - 1, j) if i + 1 < len(self.s))
            y[j] += w * self.J[j][1]
        return {**sp, "y": y}

    def mouth(self, pose, place=(0.0, 0.0, 0.0), back=6.0, up=0.0):
        """The middle of its mouth back px from the snout, on the stage, and the head's turn."""
        m = self.turned(pose, place, "head")
        z = unit([m[i][2] for i in range(3)])
        x = unit([m[i][0] for i in range(3)])
        return self.point(pose, place, "head", [0.0, 2.2 + up, -64.0 + back]), from_axes(x, unit(cross(z, x)), z)

    def crowding(self, sp, gap=0.8):
        """Where the body is inside itself: [(piece, piece, px)], by its real boxes' widths."""
        P, out = self.joints(sp), []
        M = [[(a[i] + b[i]) / 2 for i in range(3)] for a, b in zip(P, P[1:])]
        for i in range(29):
            for j in range(i + 3, 29):
                flat, up = math.hypot(M[i][0] - M[j][0], M[i][2] - M[j][2]), abs(M[i][1] - M[j][1])
                w, h = self.half[i] + self.half[j], 0.84 * (self.half[i] + self.half[j])
                d = min(w - flat, h - up)
                if d > gap:
                    out.append((self.BONES[i], self.BONES[j], round(d, 1)))
        return out


# --- the hare ---------------------------------------------------------------------------------------------------------
class Hare(Kit):
    def __init__(self):
        super().__init__("scrub_hare")

    @staticmethod
    def sit(dy=0.0, dz=0.0, pitch=0.0, flex=0.0, about=hm.CENTRE[1], neck=(0, 0, 0), head=(0, 0, 0), ears=0.0, left=(0, 0),
            right=(0, 0), fold=0.0, nose=0.0, jaw=0.0, tail=0.0, front=0.0, hind=0.0):
        p = {}
        hm._body(p, dy=dy, dz=dz, pitch=pitch, flex=flex, about=about)
        p["neck"], p["head"] = {"rotation": list(map(float, neck))}, {"rotation": list(map(float, head))}
        hm._ears(p, back=ears, left=left, right=right, fold=fold)
        hm._nose(p, nose)
        p["jaw"], p["tail"] = {"rotation": [jaw, 0.0, 0.0]}, {"rotation": [tail, 0.0, 0.0]}
        hm._stand(p, front=front, hind=hind)
        return p

    @staticmethod
    def loose(back=0.0, neck=(0, 0, 0), head=(0, 0, 0), ears=40.0, left=(0, 0), right=(0, 0), fold=0.0, jaw=0.0, tail=0.0,
              fore=(20.0, -10.0, -10.0), rear=(-20.0, 20.0, 25.0), spread=0.0, side=0.0):
        """No ground under it. back: the back hunched (+); side: bent sideways."""
        p = {"root": {"position": [0.0] * 3, "rotation": [0.0] * 3}, "chest": {"rotation": [back, side, 0.0]}}
        p["neck"], p["head"] = {"rotation": list(map(float, neck))}, {"rotation": list(map(float, head))}
        hm._ears(p, back=ears, left=left, right=right, fold=fold)
        hm._nose(p, 0.0)
        p["jaw"], p["tail"] = {"rotation": [jaw, 0.0, 0.0]}, {"rotation": [tail, 0.0, 0.0]}
        for leg, (_, bones, _, _) in hm.LEGS.items():
            r, s = (rear if leg.startswith("hind") else fore), (1 if leg.endswith("left") else -1)
            for i, b in enumerate(bones):
                p[b] = {"rotation": [float(r[i]), 0.0, spread * s * (i == 0)]}
        return p

    def set(self, p, place, at, turn, hold=("chest", [0.0, 6.0, -0.5])):
        """The whole body turned to `turn` on the stage with a point of it at `at`."""
        p["root"] = {"position": [0.0] * 3, "rotation": list(rot(mat_mul(transpose(self.facing(place)), turn)))}
        d = vsub(self.to_local(place, at), self.local(p, hold[0], hold[1]))
        p["root"]["position"] = [float(v) for v in d]
        return p


# --- pictures ---------------------------------------------------------------------------------------------------------
def _run(actors, times, shots, black, w, h, out, fov=22):
    """shots(k) -> [(camera, eye, wide), ...] of the k-th moment; out(k, i, jpg)."""
    page, _ = hf._page(actors, times, w, h, black, False, fov)
    for turn in range(3):
        with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as work:
            html = Path(work) / "film.html"
            html.write_text(page, encoding="utf-8")
            b = viewer_shot.Browser(str(Path(work) / "profile"), f"{w},{h}", gpu=True)
            try:
                b.call("Page.navigate", url=html.as_uri())
                ok = False
                for _ in range(300):
                    try:
                        ok = b.evaluate(f"(window.n||0)>={len(actors)}")
                    except RuntimeError:
                        ok = False
                    if ok:
                        break
                    time.sleep(0.05)
                if not ok:
                    if turn < 2:
                        continue
                    raise SystemExit("the film page did not load")
                for k in range(len(times)):
                    for i, (cam, eye, wide) in enumerate(shots(k)):
                        d = hf.CAMS[cam] if isinstance(cam, str) else cam
                        js = f"(D.at[{k}]={json.dumps([round(v, 3) for v in eye])},shot({k},{json.dumps(list(d))},{wide * h / w:.3f}))"
                        out(k, i, base64.b64decode(b.evaluate(js).split(",", 1)[1]))
                return
            finally:
                b.close()


def board(rows, path, eye=(0.0, 4.0, 0.0), wide=30.0, cams=("side", "three"), black=False, cols=None, cell=(480, 340)):
    """Key poses as pictures. A row: (label, [(actor, pose, place), ...])."""
    from PIL import Image, ImageDraw
    times = [float(k) for k in range(len(rows))]
    posed = [[a.boxes(p, pl) for a, p, pl in who] for _, who in rows]
    actors = [hf.Actor(a.name, lambda t, i=i: posed[int(t)][i]) for i, (a, _, _) in enumerate(rows[0][1])]
    cols = cols or min(len(rows), 4)
    per, (w, h) = (len(rows) + cols - 1) // cols, cell
    im = Image.new("RGB", (w * cols, h * per * len(cams)), (250, 250, 250))

    def shots(k):
        e, wd = (eye(k) if callable(eye) else eye), (wide(k) if callable(wide) else wide)
        return [(c, e, wd) for c in cams]

    def out(k, i, jpg):
        pic = Image.open(io.BytesIO(jpg)).convert("RGB")
        if not black:
            ImageDraw.Draw(pic).text((9, 7), rows[k][0], fill=(20, 20, 20), font_size=17)
        im.paste(pic.crop((0, 0, w - 2, h - 2)), (w * (k % cols), h * (k // cols + per * i)))
    _run(actors, times, shots, black, w, h, out)
    im.save(path)
    print("wrote", path)
    return path


def clip_board(actors, times, path, eye, wide=30.0, cams=("side", "three"), black=False, cols=6, cell=(400, 290)):
    """Moments of two clips. actors: hunt_film's (boxes at t seconds); eye(t), wide(t) or fixed."""
    from PIL import Image, ImageDraw
    cols = min(cols, len(times))
    per, (w, h) = (len(times) + cols - 1) // cols, cell
    im = Image.new("RGB", (w * cols, h * per * len(cams)), (250, 250, 250))

    def shots(k):
        t = times[k]
        return [(c, eye(t) if callable(eye) else eye, wide(t) if callable(wide) else wide) for c in cams]

    def out(k, i, jpg):
        pic = Image.open(io.BytesIO(jpg)).convert("RGB")
        if not black:
            ImageDraw.Draw(pic).text((9, 7), f"{times[k]:.2f} s", fill=(20, 20, 20), font_size=16)
        im.paste(pic.crop((0, 0, w - 2, h - 2)), (w * (k % cols), h * (k // cols + per * i)))
    _run(actors, list(times), shots, black, w, h, out)
    im.save(path)
    print("wrote", path)
    return path


def film(actors, seconds, path, eye, wide, cam=("three",), slow=1, w=800, h=560, title="", start=0.0):
    """A film at 30 pictures a second (slow: that many times slower). eye(t), wide(t); cam: the cameras side by side, each a
    name, an (x, y, z) or a function of the time."""
    from PIL import Image, ImageDraw
    path = Path(path).resolve()
    n = round((seconds - start) * 30 * slow)
    times = [start + k / (30 * slow) for k in range(n + 1)]
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as work:
        got = {}

        def shots(k):
            t = times[k]
            return [(c(t) if callable(c) else c, eye(t), wide(t)) for c in cam]

        def out(k, i, jpg):
            got[i] = Image.open(io.BytesIO(jpg)).convert("RGB")
            if len(got) == len(cam):
                im = Image.new("RGB", (w * len(cam), h))
                for j, pic in got.items():
                    im.paste(pic, (w * j, 0))
                if title:
                    ImageDraw.Draw(im).text((12, 9), title, fill=(25, 25, 25), font_size=18)
                im.save(Path(work) / f"v{k:06d}.jpg", quality=92)
                got.clear()
        _run(actors, times, shots, False, w, h, out)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-framerate", "30", "-i", str(Path(work) / "v%06d.jpg"), "-c:v", "libx264",
                        "-crf", "20", "-pix_fmt", "yuv420p", "-movflags", "+faststart", str(path)], check=True)
    print(f"wrote {path} ({n / 30:.1f} s, {path.stat().st_size // 1024} KB)")
    return path


if __name__ == "__main__":
    S, H = Snake(), Hare()
    o = (0.0, 0.0, 0.0)
    rows = []
    # it lies as in its idle; the hare sits before it
    rows.append(("idle", [(S, S.pose(S.idle, o), o), (H, H.sit(), (0.0, -72.0, 90.0))]))
    # a strike: the front S gone straight, the mouth on the hare's shoulder
    line = through([[0, -72], [0, -50], [6, -36], [-6, -18], [6, 2], [0, 30], [0, 60]])
    sp = S.along(line, lift=[(0, 4), (12, 3), (30, 0), (128, 0)])
    pl = (-3.0, -70.0, 90.0)
    rows.append(("strike", [(S, S.pose(sp, o, jaw=60, pitch=-14, eyes=1, brow=8), o),
                            (H, H.sit(dy=0.6, pitch=-12, ears=60, left=(0, 20), right=(0, 20), jaw=16), pl)]))
    # one round of coil about a hare on its side, its ears out of the top; the head on its shoulder
    ring = [[9.0 * math.sin(a), 9.0 * math.cos(a) - 40.0] for a in [math.radians(v) for v in range(-60, 330, 30)]]
    line = through([*ring, [-16, -20], [-6, 0], [4, 20], [0, 50]])
    sp = S.along(line, lift=[(0, 5.5), (16, 6.5), (45, 6.5), (66, 0), (128, 0)])
    hp = H.set(H.loose(back=12, ears=20, fore=(30, -20, -10), rear=(-60, 40, 20)), o, [0, 6, -40], facing(0, -80, 0))
    rows.append(("coil", [(S, S.pose(sp, o, jaw=20), o), (H, hp, o)]))
    # a lump half way down
    fat = [(40.0, 0.7, 14.0)]
    rows.append(("lump", [(S, S.pose(S.lift_fat(S.idle, fat), o, tongue=1, dip=20, fat=fat), o), (H, H.sit(ears=86, dy=-1.8, pitch=10), (20, -60, 40))]))
    print("coil crowding", S.crowding(sp))
    board(rows, sys.argv[1] if len(sys.argv) > 1 else "python_hare_kit.png", eye=lambda k: (0, 4, [-62, -62, -40, -30][k]),
          wide=lambda k: [28, 28, 28, 45][k], cams=("side", "three", "top"))
