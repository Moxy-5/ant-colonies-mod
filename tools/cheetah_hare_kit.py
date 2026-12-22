"""The cheetah and the scrub hare posed together on one stage in body language, for tools/cheetah_hare_duet.py (2026-12-22,
docs/ANIMATION-GUIDE.md). It stands on tools/hunt_kit.py (Actor: where things are, turns in space; Score, Feet, stage) and adds
these two bodies: their legs' own two-bone sums, a neck that carries a mouth to a place, a tail pointed in the world, a stride
that leans into its turn. It holds ways of building only, no story.

The stage: sixteenths of a block, +x its left, +y up, -z its front. Headings in degrees, + to the left; 0 faces -z.
A place is (x, z, heading): where the game has the animal. A pose is {bone: {rotation, position, scale}}.

    C, H = Cat(), Hare()                                           # sizes 0.9 and 1.0, as the game draws them
    p = C.pose(place, nose=(0, 0, -1), up=(0, 1, 0), at=(x, y, z), ...)     every way and point is on the STAGE
    p = C.run(place, u, lean=20, curve=15, low=1)                  the sprint (the hare: its run) at u of its stride (0..1)
    board([(label, [(C, p, place), (H, q, place2)]), ...], 'x.png', black=False, cams=('side', 'three'))

pose(place, ...):
  nose, up       the way the rump half of the trunk points and the way its back faces
  at             where the trunk's joint lies (the cat's "body" joint: the middle of its belly, 12.8 model px up standing, so
                 y about 11.5 on the stage; the hare's "hips": 5.5 up). low=y instead of a height: settled so its lowest trunk
                 box is y over the ground
  bend           {bone: (pitch, yaw, roll)}: + pitch nose down, + yaw to its RIGHT for a front part... see BEND below
  legs           {tag: spec}  tags fl fr bl br (hare: fl fr hl hr). spec is one of
                   (x, z)              flat on the ground there
                   (x, y, z)           the foot joint over that ground point, y px up, the foot hanging
                   {'to': (x, y, z), 'toe': deg heel up, 'yaw': deg, 'pole': body way the knee points, 'hock': deg, 'flat': 0..1}
                   {'fk': (a, b, c[, d])}   joints by hand (degrees; see AIR for ready ones), a name of AIR also works
  face           (stage way) which way its face points; look=(x, y, z): at that point instead; crown: the way its crown points
  mouth          (x, y, z): the mouth goes there, the neck reaching (with face or look)
  neck           {bone: turn} by hand instead (no mouth)
  tail           (yaw, curl, lift, rise): yaw from straight behind (+ to its left), curl more a piece, lift over the level,
                 rise more a piece. The cat's never goes under the ground
  tail_from      a heading the tail's yaw counts from (else straight behind the rump)
  ears, jaw, brow, blink, look_eyes, claws (cat); ears, spread, fold, jaw (hare): ears 0 up, 1 laid back flat
"""
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import anim_lab as lab  # noqa: E402
import clip_check as cc  # noqa: E402
import hunt_kit as hk  # noqa: E402
import motion_kit as mk  # noqa: E402
from cheetah_anims import CheetahRig  # noqa: E402
from hunt_kit import cross, unit  # noqa: E402
from model_parts import aim, euler, mat_mul, mat_vec, rot, transpose, vadd, vlen, vsub  # noqa: E402

UP = (0.0, 1.0, 0.0)


def way(yaw, pitch=0.0):
    """The stage direction of a heading, pitch degrees over the level."""
    d, _ = mk.stage_vectors(yaw)
    c = math.cos(math.radians(pitch))
    return [d[0] * c, math.sin(math.radians(pitch)), d[1] * c]


def heading(v):
    """The heading of a stage direction."""
    return math.degrees(math.atan2(v[0], -v[2]))


def frame(fwd, up):
    """The turn on the stage of a part whose nose points along fwd and whose top faces up."""
    b = [-c for c in unit(fwd)]
    k = sum(a * c for a, c in zip(up, b))
    u = [a - k * c for a, c in zip(up, b)]
    if vlen(u) < 1e-6:
        u = [0.0, 0.0, 1.0] if abs(b[2]) < 0.9 else [0.0, 1.0, 0.0]
    u = unit(u)
    x = cross(u, b)
    return [[x[i], u[i], b[i]] for i in range(3)]


def lean_up(yaw, lean):
    """The way a back faces that leans lean degrees to the left of heading yaw."""
    _, left = mk.stage_vectors(yaw)
    r = math.radians(lean)
    return [left[0] * math.sin(r), math.cos(r), left[1] * math.sin(r)]


class Beast(hk.Actor):
    TRUNK, CLIP, CHAIN = None, None, ()

    def __init__(self, name, size):
        self.name, self.size = name, size
        self.animal = cc.Animal(name)
        self.model = lab.Model(name)
        self.da = self.animal.drawn_ahead()
        import json
        geo = json.loads((hk.ASSETS / f"geo/entity/{name}.geo.json").read_text(encoding="utf-8"))
        self.bones = geo["minecraft:geometry"][0]["bones"]
        self.piv = {b["name"]: list(map(float, b["pivot"])) for b in self.bones}
        self.parent = {b["name"]: b.get("parent") for b in self.bones}
        self.anims = json.loads((hk.ASSETS / f"animations/entity/{name}.animation.json").read_text(encoding="utf-8"))["animations"]
        self.cat = name == "cheetah"
        self._chains = {}
        self.setup()
        self.home = {t: self.piv[s[-1]] for t, s in self.seg.items()}
        self.trunk = {t: self.parent[s[0]] for t, s in self.seg.items()}

    trunk_bone = property(lambda self: self.TRUNK)

    def put(self, pose, place, bone, q, at):
        d = vsub(self.to_local(place, at), self.local(pose, bone, q))
        hk.add(pose, self.TRUNK, position=d)

    # --- a leg ------------------------------------------------------------------------------------------------------------
    def foot(self, p, place, tag, spec):
        """Puts one leg (see the file's top). Returns how far the foot missed its place."""
        if isinstance(spec, str):
            spec = self.AIR[spec]
        if isinstance(spec, dict) and "fk" in spec:
            fk = spec["fk"]
            fk = self.AIR[fk] if isinstance(fk, str) else fk
            fk = fk["fk"] if isinstance(fk, dict) else fk
            for b, r in zip(self.seg[tag], fk):
                p[b] = {"rotation": list(map(float, r)) if isinstance(r, (list, tuple)) else [float(r), 0.0, 0.0]}
            if "to" not in spec:
                return 0.0
        o = spec if isinstance(spec, dict) else {}
        to = o.get("to", spec)
        if len(to) == 2:
            to, flat = (to[0], 0.0, to[1]), o.get("flat", 1.0)
        else:
            flat = o.get("flat", 0.0 if to[1] > 0.6 else 1.0)
        toe = o.get("toe", 0.0)
        want = [to[0], to[1] + self.home[tag][1] * self.size, to[2]]
        # in the trunk part's own frame, as if it stood at rest, so knees always bend the right way
        P, R = self.fk(p, self.trunk[tag])
        t0 = self.piv[self.trunk[tag]]
        local = vadd(t0, mat_vec(transpose(R), vsub(self.to_local(place, want), P)))
        turns = self.limb(tag, local, o.get("pole"), o.get("hock"), toe)
        for b, r in zip(self.seg[tag], turns):
            p[b] = {"rotation": list(r)}
        seg = self.seg[tag]
        par = mat_mul(self.facing(place), self.fk(p, seg[-2])[1])
        yaw = o.get("yaw", None)
        nose = self.way(p, place, self.TRUNK, [0.0, 0.0, -1.0])
        if yaw is None:
            yaw = heading(nose) if math.hypot(nose[0], nose[2]) > 0.35 else place[2]
        flatm = mat_mul(frame(way(yaw), UP), euler([toe, 0.0, 0.0]))
        q = hk.quat(mat_mul(transpose(par), flatm))
        an = 2.0 * vlen(hk.qlog(q))
        q = hk.slerp((1.0, 0.0, 0.0, 0.0), q, min(1.0, math.radians(100.0) / max(1e-6, an)))
        free = hk.quat(euler(self.HANG[tag[0]]))
        p[seg[-1]] = {"rotation": list(rot(hk.qmat(hk.slerp(free, q, flat))))}
        return math.dist(self.point(p, place, seg[-1]), want)

    # --- the whole animal ---------------------------------------------------------------------------------------------------
    def pose(self, place, nose, up=UP, at=None, low=None, bend=None, legs=None, tail=None, tail_from=None, head=None, **kw):
        p = {}
        for b, r in (bend or {}).items():
            p[b] = {"rotation": [float(v) for v in r]}
        p.setdefault(self.TRUNK, {})
        self.turn_to(p, place, self.TRUNK, frame(nose, up))
        if at is not None:
            self.put(p, place, self.TRUNK, None, at)
        if low is not None:
            only = self.BODY
            hk.add(p, self.TRUNK, position=[0.0, (low - self.low(p, place, only)[0]) / self.size, 0.0])
        self.miss = {}
        for tag in self.seg:
            spec = (legs or {}).get(tag)
            if spec is not None:
                self.miss[tag] = self.foot(p, place, tag, spec)
        self.head_and_neck(p, place, kw)
        if tail is not None:
            self.tail(p, place, *tail, frm=tail_from)
        self.face(p, **kw)
        return p

    def clip(self, name, t):
        """A clip of the game at t seconds, everything the root does given to the trunk (the root stays at rest)."""
        p = hk.clip_pose(self.anims, name, t)
        return self.unroot(p)

    def unroot(self, p):
        r = p.pop("root", None)
        if r:
            R = euler(r.get("rotation", [0.0] * 3))
            tp, piv = p.get(self.TRUNK, {}), self.piv[self.TRUNK]
            where = vadd(r.get("position", [0.0] * 3), mat_vec(R, vadd(piv, tp.get("position", [0.0] * 3))))
            p[self.TRUNK] = {"rotation": list(rot(mat_mul(R, euler(tp.get("rotation", [0.0] * 3))))), "position": vsub(where, piv)}
        return p

    def leaned(self, p, lean, pitch=0.0, up=0.0):
        """The whole animal, legs and all, tipped lean degrees to its left (+) about the ground under it."""
        R = mat_mul(euler([0.0, 0.0, lean]), euler([pitch, 0.0, 0.0]))
        b, piv = p.setdefault(self.TRUNK, {}), self.piv[self.TRUNK]
        where = vadd(mat_vec(R, vadd(piv, b.get("position", [0.0] * 3))), [0.0, up, 0.0])
        b["rotation"] = hk.nearest_turn(list(rot(mat_mul(R, euler(b.get("rotation", [0.0] * 3))))), b.get("rotation", [0.0] * 3))
        b["position"] = vsub(where, piv)
        return p

    def aim_head(self, p, place, face, crown=UP, share=0.5, most=75.0):
        """The head turned to face a way in the world, the neck going share of the way with it; never more than most degrees
        off the chest's own way."""
        fwd = unit(face)
        ch = self.way(p, place, "chest", [0.0, 0.0, -1.0])
        dot = max(-1.0, min(1.0, sum(a * b for a, b in zip(fwd, ch))))
        an = math.degrees(math.acos(dot))
        if an > most:
            k = hk.qexp([c * math.radians(most) / 2 for c in unit(cross(ch, fwd))]) if an < 179.0 else (1.0, 0.0, 0.0, 0.0)
            fwd = mat_vec(hk.qmat(k), ch)
        for i, b in enumerate(self.NECK):
            self.aim(p, place, b, [0.0, 0.0, -1.0], fwd, share * (i + 1) / len(self.NECK) * 0.9)
        self.turn_to(p, place, "head", frame(fwd, crown))

    def head_and_neck(self, p, place, kw):
        for b, r in (kw.get("neck") or {}).items():
            p[b] = {"rotation": [float(v) for v in r]}
        fwd = kw.get("face")
        if kw.get("look") is not None:
            fwd = vsub(kw["look"], self.point(p, place, "head"))
        if fwd is None:
            return
        crown = kw.get("crown", UP)
        if kw.get("mouth") is not None:
            self.mouth_miss = self.mouth_to(p, place, kw["mouth"], fwd, crown)
        else:
            self.aim_head(p, place, fwd, crown, kw.get("share", 0.5))

    def mouth_to(self, p, place, at, fwd, crown=UP):
        """The mouth at a stage point with the head facing fwd, the two (the hare: one) neck pieces reaching for it."""
        M = frame(fwd, crown)
        head_at = vsub(at, [self.size * c for c in mat_vec(M, vsub(self.MOUTH, self.piv["head"]))])
        a, b = self.NECK
        root = self.point(p, place, a)
        v1, v2 = vsub(self.piv[b], self.piv[a]), vsub(self.piv["head"], self.piv[b])
        mc = self.turned(p, place, self.parent[a])
        j, e, _ = mk.two_bone(root, vlen(v1) * self.size, vlen(v2) * self.size, head_at, mat_vec(mc, [0.0, 1.0, 0.15]))
        self.turn_to(p, place, a, mat_mul(mc, aim(v1, mat_vec(transpose(mc), vsub(j, root)))))
        m1 = self.turned(p, place, a)
        self.turn_to(p, place, b, mat_mul(m1, aim(v2, mat_vec(transpose(m1), vsub(e, j)))))
        self.turn_to(p, place, "head", M)
        return math.dist(self.point(p, place, "head", self.MOUTH), at)


class Cat(Beast):
    TRUNK, CLIP = "body", "sprint"
    BODY = ("belly", "ribs", "chest", "hips", "waist")
    NECK = ("neck_base", "neck_upper")
    MOUTH = [0.0, 15.95, -14.9]
    HANG = {"f": (28.0, 0.0, 0.0), "b": (22.0, 0.0, 0.0)}
    # legs in the air, by their joints. Fore: shoulder (- forward), elbow (- folds), wrist. Hind: hip (- forward), knee, hock, paw.
    AIR = {"reach": {"fk": (-62, 12, 18)}, "tuck": {"fk": (12, -84, 46)}, "trail": {"fk": (54, -36, 40)},
           "kick": {"fk": (66, -50, 36, 20)}, "fold": {"fk": (-24, 40, -26, 18)}, "under": {"fk": (-40, 24, -24, 10)},
           "loose": {"fk": (-14, -30, 40)}, "loose_hind": {"fk": (14, 20, -20, 24)}}

    def __init__(self, size=0.9):
        super().__init__("cheetah", size)

    def setup(self):
        self.rig = CheetahRig(self.bones)
        self.seg = {t: tuple(f"leg_{t}_{k}" for k in ("1", "2", "paw")) for t in ("fl", "fr")}
        self.seg.update({t: tuple(f"leg_{t}_{k}" for k in ("1", "2", "3", "paw")) for t in ("bl", "br")})

    def limb(self, tag, at, pole, hock, toe):
        s = {"pos": at}
        if pole:
            s["pole"] = list(pole)
        if hock is not None:
            s["hock"] = hock
        elif tag[0] == "b":
            s["hock"] = 18.0 + toe * 0.5
        q = {}
        rest = {t: {"fk": ([0.0] * 3,) * 4} for t in self.seg if t != tag}
        self.rig.solve_legs(q, {**rest, tag: s})
        return [q[b]["rotation"] for b in self.seg[tag]]

    def tail(self, p, place, yaw=0.0, curl=0.0, lift=0.0, rise=0.0, frm=None, w=1.0):
        if frm is None:
            b = self.way(p, place, "hips", [0.0, 0.0, 1.0])
            frm = heading(b) if math.hypot(b[0], b[2]) > 0.3 else place[2] + 180.0
        ends = [self.piv[f"tail_{i}"] for i in range(2, 7)] + [[0.0, 4.9, 29.4]]
        for i in range(6):
            b = f"tail_{i + 1}"
            a = self.point(p, place, b)
            n = vlen(vsub(ends[i], self.piv[b])) * self.size
            floor = math.degrees(math.asin(max(-1.0, min(1.0, ((1.25 - 0.05 * i) * self.size - a[1]) / n))))
            e = max(floor, max(-85.0, min(88.0, lift + rise * i)))
            self.aim(p, place, b, unit(vsub(ends[i], self.piv[b])), way(frm - yaw - curl * i, e), w)

    def face(self, p, ears=0.0, ear_l=None, ear_r=None, jaw=0.0, brow=0.0, blink=0.0, look_eyes=(0.0, 0.0), claws=0.0, breath=0.0, tongue=0.0, **_):
        for s, e, k in (("l", ear_l, 1), ("r", ear_r, -1)):
            e = ears if e is None else e
            back, out = (e if isinstance(e, (tuple, list)) else (32.0 * e, 24.0 * e))
            p[f"ear_{s}"] = {"rotation": [back, -k * out * 0.4, k * out]}
            p[f"lid_{s}"] = {"position": [0.0, -0.64 * blink, 0.0]}
            p[f"pupil_{s}"] = {"position": [max(-0.18, min(0.18, look_eyes[0])), max(-0.1, min(0.1, look_eyes[1])), 0.09 if blink > 0.6 else 0.0]}
            p[f"brow_{s}"] = {"position": [0.0, -0.1 * brow, 0.0], "rotation": [0.0, 0.0, -k * 6.0 * brow]}
        p["jaw"] = {"rotation": [max(0.0, jaw), 0.0, 0.0]}
        p["tongue"] = {"rotation": [-max(0.0, jaw - 10.0) * 0.18, 0.0, 0.0], "position": [0.0, 0.0, -0.75 * tongue]}
        p["ribs"] = {"scale": [1 + 0.075 * breath, 1 + 0.045 * breath, 1.0]}
        p["belly"] = {"scale": [1 + 0.05 * breath, 1 + 0.04 * breath, 1.0]}
        c = claws if isinstance(claws, (tuple, list)) else (claws,) * 4
        self.rig.set_claws(p, *c)

    def run(self, place, u, lean=0.0, curve=0.0, low=0.0, pitch=0.0, reach=0.0, tail=None):
        """The sprint at u of its stride: lean degrees to its left, its spine bowed curve degrees to its left, low px nearer
        the ground."""
        p = self.clip("sprint", u * 0.58)
        for b, k in (("waist", 0.35), ("chest", 0.35), ("hips", -0.5), ("neck_base", 0.2), ("neck_upper", 0.2)):
            hk.add(p, b, rotation=[0.0, -curve * k, 0.0])
        if low:
            hk.add(p, "body", position=[0.0, -low, 0.0])
        self.leaned(p, lean, pitch)
        if tail is not None:
            self.tail(p, place, *tail)
        return p


class Hare(Beast):
    TRUNK, CLIP = "hips", "run"
    BODY = ("hips", "chest")
    NECK = ("neck",)
    MOUTH = [0.0, 6.9, -5.6]
    HANG = {"f": (20.0, 0.0, 0.0), "h": (30.0, 0.0, 0.0)}
    # Fore: shoulder (- forward), elbow, paw. Hind: thigh (- the knee up and forward), shin, foot.
    AIR = {"reach": {"fk": (-64, 8, 20)}, "tuck": {"fk": (30, -70, 30)}, "loose": {"fk": (-20, -20, 30)},
           "kick": {"fk": (64, 42, 44)}, "fold": {"fk": (-10, 6, 22)}, "loose_hind": {"fk": (30, 14, 34)}, "back": {"fk": (90, 40, 30)}}

    def __init__(self, size=1.0):
        super().__init__("scrub_hare", size)

    def setup(self):
        self.seg = {f"f{s[0]}": (f"front_upper_{s}", f"front_lower_{s}", f"front_paw_{s}") for s in ("left", "right")}
        self.seg.update({f"h{s[0]}": (f"thigh_{s}", f"shin_{s}", f"foot_{s}") for s in ("left", "right")})

    def limb(self, tag, at, pole, hock, toe):
        a, b, c = (self.piv[n] for n in self.seg[tag])
        v1, v2 = vsub(b, a), vsub(c, b)
        side = 1.0 if tag[1] == "l" else -1.0
        pole = pole or ([side * 0.06, 0.0, 1.0] if tag[0] == "f" else [side * 0.1, 0.25, -1.0])
        j, e, _ = mk.two_bone(a, vlen(v1), vlen(v2), at, list(pole))
        r1 = rot(aim(v1, vsub(j, a)))
        r2 = rot(aim(v2, mat_vec(transpose(euler(r1)), vsub(e, j))))
        return [r1, r2, [0.0, 0.0, 0.0]]

    def mouth_to(self, p, place, at, fwd, crown=UP):
        raise ValueError("the hare's mouth holds nothing")

    def tail(self, p, place, yaw=0.0, curl=0.0, lift=0.0, rise=0.0, frm=None):
        p["tail"] = {"rotation": [lift, yaw, 0.0]}

    def face(self, p, ears=0.0, ear_l=None, ear_r=None, spread=0.0, fold=0.0, jaw=0.0, **_):
        for s, e, k in (("left", ear_l, 1), ("right", ear_r, -1)):
            e = ears if e is None else e
            back, turn, out = e if isinstance(e, (tuple, list)) else (86.0 * e, 0.0, 0.0)
            p[f"ear_{s}"] = {"rotation": [-back, k * turn, k * (out - 14.0 * spread)]}
            p[f"ear_{s}_tip"] = {"rotation": [-fold, 0.0, 0.0]}
        p["jaw"] = {"rotation": [max(0.0, jaw), 0.0, 0.0]}

    def run(self, place, u, lean=0.0, curve=0.0, low=0.0, pitch=0.0, reach=0.0, tail=None):
        p = self.clip("run", u * 0.6)
        hk.add(p, "chest", rotation=[0.0, -curve * 0.7, 0.0])
        hk.add(p, "neck", rotation=[0.0, -curve * 0.3, 0.0])
        if low:
            hk.add(p, "hips", position=[0.0, -low, 0.0])
        return self.leaned(p, lean, pitch)


def boxes(who):
    return [b for a, p, q in who for b in a.boxes(p, q)]


def board(rows, path, cams=("side", "three"), black=False, cols=None, w=480, h=340, zoom=1.0, size=None):
    """Pictures of any poses, each framed on its own animals, in the real coats or as plain black shapes. rows: (label, [(actor,
    pose, place), ...]) with the same animals in the same order in every row. size: the half height in px the camera takes in
    (the same in every picture, so sizes can be compared); else what the largest picture needs."""
    import hunt_film as hf
    n = len(rows[0][1])
    actors = [hf.Actor(rows[0][1][i][0].name, (lambda i: lambda k: rows[int(k)][1][i][0].boxes(*rows[int(k)][1][i][1:]))(i)) for i in range(n)]
    return hf.stills(actors, list(range(len(rows))), path, cams=cams, black=black, cols=cols or min(4, len(rows)), w=w, h=h, follow="each",
                     zoom=zoom, labels=[r[0] for r in rows], half=size)


def deep(rows, most=1.0):
    """How deep the two are in each other and in the ground in each picture: {label: {...}} (px, only what is over most)."""
    got = hk.depths([(r[0], r[1][0][0].boxes(*r[1][0][1:]), r[1][1][0].boxes(*r[1][1][1:])) for r in rows])
    return {k: ({f"{a}/{b}": round(v, 1) for (a, b), v in sorted(d.items(), key=lambda i: -i[1])[:6] if v > most},
                [(round(v, 1), b) for v, b in low if v < -0.6]) for k, (d, low) in got.items()}


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "cheetah_hare_kit.png"
    C, H = Cat(), Hare()
    rows = []
    pl, hp = (0.0, 0.0, 0.0), (0.0, -26.0, 0.0)
    rows.append(("run", [(C, C.run(pl, 0.38), pl), (H, H.run(hp, 0.7), hp)]))
    rows.append(("run, leaning", [(C, C.run(pl, 0.38, lean=28, curve=25, low=1.5, tail=(-50, -8, 20, 8)), pl), (H, H.run(hp, 0.2, lean=30, curve=40), hp)]))
    # sat down into a turn, forelegs braced, the tail straight up
    p = C.pose(pl, way(20, 14), lean_up(20, 24), at=(0, 8.6, 0), bend={"waist": (6, -14, 0), "chest": (-6, -16, 0), "hips": (-18, 10, 0)},
               legs={"fl": (6, -14), "fr": (-3, -15), "bl": (8, -1), "br": (-3, -4)}, look=(16, 4, -8), tail=(-20, 0, 40, 9), ears=0.6, claws=1, jaw=6)
    hp = (16.0, -8.0, 150.0)
    rows.append(("sat into a turn", [(C, p, pl), (H, H.run(hp, 0.6, lean=-20), hp)]))
    print("feet miss", C.miss)
    hp = (0.0, -22.0, 0.0)
    q = H.pose(hp, way(0, 80), way(180, 10), at=(0, 20, -22), bend={"chest": (-14, 20, 0)}, legs={"fl": "reach", "fr": "loose", "hl": "kick", "hr": "loose_hind"},
               look=(0, 10, 0), ears=0.3, jaw=8)
    p = C.pose(pl, way(0, -20), at=(0, 11, 0), bend={"chest": (10, 0, 0), "hips": (-10, 0, 0)}, legs={"fl": (3, -17), "fr": (-3, -14), "bl": (3, 6), "br": (-3, 4)},
               face=way(0, -10), tail=(0, 0, 60, 6), ears=0.3)
    rows.append(("it springs", [(C, p, pl), (H, q, hp)]))
    board(rows, out)
    board(rows, out.replace(".png", "_black.png"), black=True)
    print(deep(rows))
