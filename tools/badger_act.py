"""How the honey badger's raid clips are put together (tools/badger_raid.py makes them; docs/plans/honey-badger-hive-raid.md,
step 3).

An Act is one move on one shape: his body as smooth curves through key values, each paw's holds and ways, the chunk and
who has hold of it, and the checks on every tick. It is worked out in this order, tick by tick:

  1. his body: where his hips are, his turn, each bone's turn. Each number is its own curve through its keys (flat where
     it turns back, so it never overshoots a key), and small moves laid on top (a sniff, a chew, a pull)
  2. his paws: a paw holds wood (or wax) still in the world, or goes a way through spots given against the shape, his body,
     his chest or his head; between two holds it leaves along the wood's way out and comes down along the next one's
  3. his legs, solved to his paws, and the chunk, carried by whoever has it
  4. the life (tools/badger_life.py): his shoulders, hips, head and tail moving with his paws, as in the climb
  5. the checks

Units: a key's places are in px in the shape's frame (x his left, y out of the wood, z his tail's way, as he stands at the
start); turns are [pitch (nose down +), yaw (to his right +), roll (his right side down -)] for his body, and the model's
own file degrees for his bones.
"""
import copy
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import badger_clips as K  # noqa: E402
import badger_life  # noqa: E402
import model_parts  # noqa: E402
import soft_joints  # noqa: E402
from badger_clips import LEGS, P, PX, TAGS, cross, euler, mat_mul, mat_vec, sc, slerp, smoothstep, transpose, unit, vadd, vlen, vsub  # noqa: E402
from model_parts import rot  # noqa: E402

HIPS = [0.0, 4.0, 6.0]      # the point of him his body's place and turn are told by: between his hips (model px)
FACE = ("jaw", "tongue", "ear_l", "ear_r", "brow_l", "brow_r", "lid_l", "lid_r", "pupil_l", "pupil_r")
SPINE = ("waist", "chest", "hips", "neck", "head", "tail_1", "tail_2", "tail_3")
CURL = 25.0                 # a swinging paw's claws curled mid-swing, degrees (as the climb's)


def quicker():
    """The small sums the checks are made of, written out (the same answers, about twice as fast). For this process only."""
    def dot3(a, b):
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

    def mv(m, v):
        x, y, z = v
        return [r[0] * x + r[1] * y + r[2] * z for r in m]

    def mm(a, b):
        (b00, b01, b02), (b10, b11, b12), (b20, b21, b22) = b
        return [[r[0] * b00 + r[1] * b10 + r[2] * b20, r[0] * b01 + r[1] * b11 + r[2] * b21,
                 r[0] * b02 + r[1] * b12 + r[2] * b22] for r in a]
    rig = sys.modules.get("honey_badger_anims")
    mods = [P, K, K.C, model_parts, soft_joints, sys.modules[__name__]] + ([rig] if rig else [])
    for mod in mods + [m for n, m in sys.modules.items() if n.startswith("badger_")]:
        for name, f in (("dot", dot3), ("mat_vec", mv), ("mat_mul", mm)):
            if hasattr(mod, name):
                setattr(mod, name, f)
    g = P.Badger.inside_any.__globals__
    g["mat_vec"], g["mat_mul"], g["dot"] = mv, mm, dot3


WORKER = None                # a worker process's own badger


def worker():
    """Makes a process ready to work on acts sent to it."""
    global WORKER
    WORKER = K.setup()[1]
    quicker()


def dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


# --- curves -----------------------------------------------------------------------------------------------------------
def pchip(keys, t):
    """The curve through keys [(tick, value)] at t: smooth, flat at a key where it turns back or rests, never past a key."""
    n = len(keys)
    if t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]
    i = 0
    while keys[i + 1][0] < t:
        i += 1

    def slope(j):
        return (keys[j + 1][1] - keys[j][1]) / (keys[j + 1][0] - keys[j][0])

    def way(j):
        if j == 0 or j == n - 1:
            return 0.0
        a, b = slope(j - 1), slope(j)
        if a * b <= 0.0:
            return 0.0
        ha, hb = keys[j][0] - keys[j - 1][0], keys[j + 1][0] - keys[j][0]
        w1, w2 = 2 * hb + ha, hb + 2 * ha
        return (w1 + w2) / (w1 / a + w2 / b)
    h = keys[i + 1][0] - keys[i][0]
    u = (t - keys[i][0]) / h
    a, b = keys[i][1], keys[i + 1][1]
    return ((1 + 2 * u) * (1 - u) ** 2 * a + u * (1 - u) ** 2 * h * way(i) + u * u * (3 - 2 * u) * b
            - u * u * (1 - u) * h * way(i + 1))


def bump(t, a, b):
    """0 outside a to b, a smooth hill to 1 between."""
    return math.sin(math.pi * (t - a) / (b - a)) ** 2 if a < t < b else 0.0


def ramp(t, a, b):
    return smoothstep(a, b, t)


def log_turn(M):
    """A turn as its axis times its angle (radians)."""
    c = max(-1.0, min(1.0, (M[0][0] + M[1][1] + M[2][2] - 1.0) / 2.0))
    a = math.acos(c)
    w = [M[2][1] - M[1][2], M[0][2] - M[2][0], M[1][0] - M[0][1]]
    s = vlen(w)
    return [0.0, 0.0, 0.0] if s < 1e-12 else sc(w, a / s)


def exp_turn(w):
    a = vlen(w)
    return [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]] if a < 1e-12 else K.euler_axis(w, math.degrees(a))


def body_turn(pyr):
    """His body's turn from [pitch, yaw, roll]: yaw about the shape's way out, then his own pitch, then his own roll."""
    return mat_mul(mat_mul(euler([0.0, pyr[1], 0.0]), euler([pyr[0], 0.0, 0.0])), euler([0.0, 0.0, pyr[2]]))


def pyr_of(M):
    """[pitch, yaw, roll] of a body turn (body_turn's way back)."""
    best = None
    # solved by a few steps from the file degrees (small pitches: one answer)
    r = [0.0, 0.0, 0.0]
    z = [M[0][2], M[1][2], M[2][2]]          # his tail's way
    # in body_turn the tail's way is Ry(y) Rx(p) (0,0,1); read yaw and pitch off it by trying both signs
    for sy in (1.0, -1.0):
        for sp in (1.0, -1.0):
            y = sy * math.degrees(math.atan2(z[0], z[2]))
            p = sp * math.degrees(math.asin(max(-1.0, min(1.0, z[1]))))
            B = body_turn([p, y, 0.0])
            e = vlen(vsub([B[0][2], B[1][2], B[2][2]], z))
            if best is None or e < best[0]:
                best = (e, p, y)
    _, p, y = best
    L = mat_mul(transpose(body_turn([p, y, 0.0])), M)
    for s in (1.0, -1.0):
        a = s * math.degrees(math.atan2(L[1][0], L[0][0]))
        B = euler([0.0, 0.0, a])
        if abs(B[1][0] - L[1][0]) < 1e-6:
            r = [p, y, a]
    return r


# --- the chunk --------------------------------------------------------------------------------------------------------
class Chunk:
    """A piece of comb about the size of his fist: its boxes in its own frame (px), fewer at each bite (bites: how many
    are gone). He bites it from its top and front, so what is in his claws (its underside, its back) goes last."""
    # (box low corner, high corner, the comb's paint, gone after this many bites)
    BOXES = [
        ([-1.7, -1.2, -1.1], [1.7, 0.1, 1.5], "capped_honey", 4),
        ([-1.3, -1.05, -1.5], [1.1, 0.0, -1.1], "fresh_wax_rim", 2),
        ([-1.5, 0.1, -0.2], [0.2, 0.9, 1.3], "capped_honey", 3),
        ([0.2, 0.1, -0.9], [1.5, 1.2, 0.9], "pollen_band", 2),
        ([-1.2, 0.1, -1.4], [0.2, 1.1, -0.2], "fresh_wax_rim", 1),
        ([0.1, 0.1, 0.9], [1.1, 0.7, 1.4], "honey_drip", 1),
        ([-0.9, -1.7, 0.2], [-0.4, -1.2, 0.8], "honey_drip", 3),
        ([0.6, -1.9, -0.6], [1.1, -1.2, 0.0], "honey_drip", 2),
    ]
    LAST = 4

    @classmethod
    def boxes(cls, bites):
        return [(lo, hi, c) for lo, hi, c, gone in cls.BOXES if bites < gone]

    @classmethod
    def hull(cls, bites):
        """The box round what is left: (its middle, its size), for the checks. The drips are left out."""
        bs = [(lo, hi) for lo, hi, c in cls.boxes(bites) if c != "honey_drip"]
        lo = [min(b[0][i] for b in bs) for i in range(3)]
        hi = [max(b[1][i] for b in bs) for i in range(3)]
        return [(a + b) / 2 for a, b in zip(lo, hi)], [b - a for a, b in zip(lo, hi)]


# --- an act -----------------------------------------------------------------------------------------------------------
class Act:
    """One move on one shape (see the top)."""

    def __init__(self, name, badger, shape, S, start):
        """start: a tick of a climb clip, in shape frame S's terms (baked): where the move begins."""
        self.name, self.badger, self.shape, self.S = name, badger, shape, S
        self.rig = badger.rig
        self.body = {}        # channel: [[tick, value], ...]
        self.over = []        # small moves on top: functions (tick) -> {channel: added}
        self.paws = {t: [] for t in TAGS}
        self.poles = {t: [] for t in TAGS}
        self.chunk = []       # who has it: [from tick, holder bone, its place in the holder's frame, blend ticks]
        self.bites = []       # ticks a bite is taken
        self.marks = {}       # tick: what happens (hit, bite, lick_r ...)
        self.honey = []       # (tick, part, amount 0 to 1): the honey on his paws and muzzle from then on
        self.says = []        # (tick, what he does)
        self.licks = []       # (from, to, paw)
        self.tooth = []       # (from, to): the chunk at his mouth
        self.claws = []       # (from, to, paw): claws in the wax
        self.sits = []        # (from, to): lying or sitting: two paws holding are enough
        self.both = []        # (from, to, paw): a second paw on the chunk
        self.length = 0
        self.tight = False    # while a key is fitted: the claws well inside their line
        self.life = {}        # tick: (the moves the life makes, how much of them)
        self.start = start
        self.begin(start)

    def __getstate__(self):       # sent to another process without the badger: that one has its own (worker)
        return {k: v for k, v in self.__dict__.items() if k not in ("badger", "rig")}

    def __setstate__(self, d):
        self.__dict__.update(d, badger=WORKER, rig=WORKER and WORKER.rig)

    # his body's keys --------------------------------------------------------------------------------------------------
    def set(self, t, to=None, **ch):
        """Keys at tick t (held to `to` if given): at=[x, y, z] where his hips are (px in the shape), turn=[pitch, yaw,
        roll], any bone=[x, y, z]; None in a list leaves that number's curve alone."""
        for name, v in ch.items():
            for i, x in enumerate(v):
                if x is None:
                    continue
                ks = self.body.setdefault((name, i), [])
                for tt in ([t] if to is None else [t, to]):
                    ks[:] = [k for k in ks if abs(k[0] - tt) > 1e-6]
                    ks.append([tt, float(x)])
                ks.sort(key=lambda k: k[0])

    def read(self, t):
        """Every channel at tick t: {name: [x, y, z]}."""
        out = {}
        for (name, i), ks in self.body.items():
            out.setdefault(name, [0.0, 0.0, 0.0])[i] = pchip(ks, t)
        for f in self.over:
            for name, d in f(t).items():
                v = out.setdefault(name, [0.0, 0.0, 0.0])
                out[name] = [a + b for a, b in zip(v, d)]
        return out

    def keys_of(self, tk):
        """A baked climb tick as body keys: {at, turn, bone: [...]}."""
        M = tk["m"]
        hips = vadd(sc(tk["at"], 16.0), mat_vec(M, HIPS))
        out = {"at": hips, "turn": pyr_of(M)}
        for b, c in tk["pose"].items():
            if b in SPINE or b in ("jaw", "tongue", "ear_l", "ear_r", "brow_l", "brow_r"):
                out[b] = list(c.get("rotation", [0.0, 0.0, 0.0]))
            elif b in ("lid_l", "lid_r", "pupil_l", "pupil_r"):
                out[b] = list(c.get("position", [0.0, 0.0, 0.0]))
        out["tongue_out"] = [0.0]
        return out

    def begin(self, tk):
        self.set(0, **self.keys_of(tk))
        for t in TAGS:
            p = tk["paws"][t]
            S = self.S
            self.paws[t].append({"t": 0, "to": 0, "wood": {"wrist": K.to_world(S, p["wrist"]), "R": mat_mul(S.m, p["R"]),
                                                          "n": mat_vec(S.m, p["n"])}})
            self.poles[t].append([0, list(tk["poles"][t])])

    def finish(self, t, tk, steps=None):
        """The act ends at tick t on a climb clip's tick (its paws stepped there: steps {paw: (lift tick, down tick)})."""
        self.set(t, **self.keys_of(tk))
        S = self.S
        for tag, (a, b) in (steps or {}).items():
            p = tk["paws"][tag]
            self.paws[tag][-1]["to"] = a
            self.paws[tag].append({"t": b, "to": t, "wood": {"wrist": K.to_world(S, p["wrist"]), "R": mat_mul(S.m, p["R"]),
                                                             "n": mat_vec(S.m, p["n"])}})
        for tag in TAGS:
            self.paws[tag][-1]["to"] = t
            if tag in (steps or {}):          # (his elbows and knees stay as they are till the paw steps)
                self.poles[tag].append([steps[tag][0], list(self.poles[tag][-1][1])])
            self.poles[tag].append([t, list(tk["poles"][tag])])
        self.length = t

    # his paws' keys --------------------------------------------------------------------------------------------------
    def hold(self, tag, t, to, at, onto=(0.0, -1.0, 0.0), toe=(0.0, 0.0, -1.0), splay=8.0, hook=18.0, lay=None, comb=False,
             **more):
        """Paw tag holds the wood under `at` (px in the shape) from tick t to `to`, its toes toward toe (in the shape)."""
        S = self.S
        d = unit(mat_vec(S.m, list(onto)))
        w = S.world(list(at))
        hit = self.shape.cast(vadd(w, sc(d, -5 * PX)), d, 0.8, comb)
        if not hit:
            raise ValueError("%s: no wood for %s at %s" % (self.name, tag, at))
        fr = P.Frame(S.at, *[list(c) for c in zip(*S.m)])
        g = K.seat(self.badger, self.shape, fr, tag, hit, mat_vec(S.m, list(toe)), splay, hook,
                   mat_vec(S.m, list(lay)) if lay else None)
        if g is None:
            raise ValueError("%s: %s at %s had to be lifted too far" % (self.name, tag, at))
        e = dict({"t": t, "to": to, "wood": g, "what": hit["what"]}, **more)
        e["asked"] = {"at": list(at), "onto": list(onto), "toe": list(toe), "splay": splay, "hook": hook, "lay": lay}
        self.paws[tag].append(e)
        return e

    def go(self, tag, t, on, at, R=None, flex=None, to=None, stop=False, sole=None, toe=None, hook=0.0):
        """Paw tag passes `at` at tick t (stays till `to`): on "shape" (px in the shape), "me" (his own frame), "chest"
        or "head" (that bone's own rest px, carried by it). Its turn: R (in that frame), flex (the paw's own three turns
        off its forearm) or sole and toe ways (in that frame)."""
        if sole is not None:
            R = P.paw_turn(sc(list(sole), -1.0), list(toe), hook=hook)
        self.paws[tag].append({"t": t, "to": t if to is None else to, "on": on, "at": list(at), "R": R, "flex": flex,
                               "stop": stop or to is not None})

    def pole(self, tag, t, v):
        self.poles[tag].append([t, list(v)])

    # one tick --------------------------------------------------------------------------------------------------------
    def frame(self, ch):
        M = mat_mul(self.S.m, body_turn(ch["turn"]))
        at = vsub(self.S.world(ch["at"]), sc(mat_vec(M, HIPS), PX))
        return P.Frame(at, *[list(c) for c in zip(*M)])

    def bones(self, ch):
        pose = {}
        for b in SPINE + ("jaw", "tongue", "ear_l", "ear_r", "brow_l", "brow_r"):
            pose[b] = {"rotation": [round(v, 4) for v in ch.get(b, [0.0, 0.0, 0.0])]}
        for b in ("lid_l", "lid_r", "pupil_l", "pupil_r"):
            pose[b] = {"position": list(ch.get(b, [0.0, 0.0, 0.0])), "rotation": [0.0, 0.0, 0.0]}
        out = ch.get("tongue_out", [0.0])[0]
        if out > 1e-3:
            pose["tongue"]["position"] = [0.0, 0.0, -out]
        return pose

    def spot(self, tag, e, fr, pose, pole):
        """Where a paw's key is now: (its wrist, its turn), in his own frame."""
        if "wood" in e:
            return fr.model(e["wood"]["wrist"]), mat_mul(fr.mt, e["wood"]["R"])
        if e["on"] == "shape":
            p, base = fr.model(self.S.world(e["at"])), mat_mul(fr.mt, self.S.m)
        elif e["on"] == "me":
            p, base = list(e["at"]), None
        else:
            B, Rb = self.rig.bone_world(pose, e["on"])
            p = vadd(B, mat_vec(Rb, vsub(e["at"], self.badger.bones[e["on"]]["pivot"])))
            base = Rb
        if e.get("flex") is not None:
            q = {b: c for b, c in pose.items()}
            self.rig.solve_leg_exact(q, tag, p, pole=pole)
            q[LEGS[tag][2]] = {"rotation": list(e["flex"])}
            return p, self.rig.bone_world(q, LEGS[tag][2])[1]
        R = e["R"] or euler([0.0, 0.0, 0.0])
        return p, (mat_mul(base, R) if base else R)

    def paw(self, tag, t, fr, pose, pole):
        """Paw tag at tick t: {wrist, R, n (world), holds, loose}, and whether it swings to or from a hold."""
        es = self.paws[tag]
        i = 0
        while i + 1 < len(es) and es[i + 1]["t"] <= t:
            i += 1
        e = es[i]
        if t <= e["to"] or i == len(es) - 1:
            if "wood" in e:
                return dict(e["wood"], holds=e.get("what", "wood"), loose=False)
            p, R = self.spot(tag, e, fr, pose, pole)
            return {"wrist": fr.world(p), "R": mat_mul(fr.m, R), "n": fr.to_world([0.0, 1.0, 0.0]), "holds": False,
                    "loose": True}
        f = es[i + 1]
        h = f["t"] - e["to"]
        u = (t - e["to"]) / h
        p0, R0 = self.spot(tag, e, fr, pose, pole)
        p1, R1 = self.spot(tag, f, fr, pose, pole)
        side = 1.0 if tag[1] == "l" else -1.0
        curl = 0.0
        if "wood" in e and "wood" in f:      # from hold to hold: out along the one's way out, in along the other's
            na, nb = fr.to_model(e["wood"]["n"]), fr.to_model(f["wood"]["n"])
            c = max(f.get("lift", K.LIFT), 0.45 * vlen(vsub(p1, p0)))
            w = smoothstep(0.0, 1.0, u)
            b = [(1 - w) ** 3, 3 * (1 - w) ** 2 * w, 3 * (1 - w) * w * w, w ** 3]
            q1, q2 = vadd(p0, sc(na, c)), vadd(p1, sc(nb, c))
            p = [b[0] * p0[k] + b[1] * q1[k] + b[2] * q2[k] + b[3] * p1[k] for k in range(3)]
            p[0] += side * f.get("out", 0.0) * math.sin(math.pi * u)
            R = slerp(R0, R1, w)
            curl = CURL * math.sin(math.pi * u)
            n = unit(vadd(e["wood"]["n"], f["wood"]["n"]))
        else:
            def way(j, p_j):                  # how he passes key j (px a tick, his frame): still at a stop or a hold
                if "wood" in es[j]:
                    g = f if j == i + 1 else e
                    nn = fr.to_model(es[j]["wood"]["n"])
                    s = es[j].get("off", 1.2) if j == i else -es[j].get("on_to", 1.2)
                    return sc(nn, s * 3.0 / h)
                if es[j].get("stop") or j == 0 or j == len(es) - 1:
                    return [0.0, 0.0, 0.0]
                a, _ = self.spot(tag, es[j - 1], fr, pose, pole)
                b, _ = self.spot(tag, es[j + 1], fr, pose, pole)
                return sc(vsub(b, a), 1.0 / (es[j + 1]["t"] - es[j - 1]["to"]))
            rest0 = "wood" in e or e.get("stop")
            rest1 = "wood" in f or f.get("stop")
            s0, s1 = 0.0 if rest0 else 1.0, 0.0 if rest1 else 1.0
            w = u + (s0 - 1) * u * (1 - u) ** 2 - (s1 - 1) * u * u * (1 - u)   # 0 to 1, starting and ending still
            m0, m1 = sc(way(i, p0), h), sc(way(i + 1, p1), h)
            p = [(1 + 2 * w) * (1 - w) ** 2 * p0[k] + w * (1 - w) ** 2 * m0[k] + w * w * (3 - 2 * w) * p1[k]
                 - w * w * (1 - w) * m1[k] for k in range(3)]
            R = slerp(R0, R1, w)
            n = e["wood"]["n"] if "wood" in e else (f["wood"]["n"] if "wood" in f else fr.to_world([0.0, 1.0, 0.0]))
        if curl:
            R = mat_mul(R, euler([-curl, 0.0, 0.0]))
        return {"wrist": fr.world(p), "R": mat_mul(fr.m, R), "n": list(n), "holds": False, "loose": False,
                "free": not ("wood" in e and "wood" in f)}

    def tick(self, t):
        """His whole self at tick t (a whole tick or between): a world tick as the clips' checks read it."""
        ch = self.read(t)
        fr, pose = self.frame(ch), self.bones(ch)
        paws, poles, swinging = {}, {}, []
        for tag in TAGS:
            ks = self.poles[tag]
            poles[tag] = [pchip([(k[0], k[1][i]) for k in ks], t) for i in range(3)]
        for tag in TAGS:
            paws[tag] = self.paw(tag, t, fr, pose, poles[tag])
        out = self.solve({"frame": fr, "paws": paws, "poles": poles, "bones": pose, "what": self.said(t), "air": False})
        m = self.life.get(t) if self.life else None
        return self.alive(out, *m) if m and m[1] > 0.0 else out

    def alive(self, tk, m, gain):
        """The tick with the life in it (badger_life.lively: his shoulders, hips, head and tail moved by m, gain of it),
        every paw kept where it was."""
        fr = tk["frame"]
        paws = {g: dict(p, loose=False) for g, p in tk["paws"].items()}
        was = badger_life.LIFE["head"]
        badger_life.LIFE["head"] = 1.0       # (his head quite still here: there is a chunk at his mouth or a paw under his tongue)
        try:
            new = badger_life.lively(self.badger, {"at": fr.at, "m": fr.m, "pose": tk["pose"], "paws": paws,
                                                   "poles": tk["poles"]}, m, gain)
        finally:
            badger_life.LIFE["head"] = was
        tk["frame"], tk["pose"] = P.Frame(new["at"], *[list(c) for c in zip(*fr.m)]), new["pose"]
        return tk

    def solve(self, tk):
        """His legs solved to his paws."""
        swinging = [g for g in TAGS if not tk["paws"][g]["holds"]]
        tk["pose"] = K.pose_on(self.badger, tk["frame"], tk["bones"], tk["paws"], tk["poles"], swinging)
        return tk

    def said(self, t):
        what = ""
        for a, s in self.says:
            if a <= t:
                what = s
        return what

    # the chunk -------------------------------------------------------------------------------------------------------
    def eaten(self, t):
        return sum(1 for b in self.bites if b <= t)

    def carried(self, ticks):
        """The chunk at every tick (its middle and turn in the world, how many bites are gone), or None: held by a paw or
        his jaws; taken over by another, it goes on from where it was and settles into the new hold over some ticks."""
        out = [None] * len(ticks)
        if not self.chunk:
            return out
        for j, (t0, bone, local, blend) in enumerate(self.chunk):
            t1 = self.chunk[j + 1][0] if j + 1 < len(self.chunk) else len(ticks)
            if bone is None:
                continue
            at, turn = local
            off = None
            for t in range(t0, min(t1, len(ticks))):
                if self.eaten(t) >= Chunk.LAST:
                    break
                tk = ticks[t]
                B, Rb = self.rig.bone_world(tk["pose"], bone)
                want_p, want_R = vadd(B, mat_vec(Rb, vsub(at, self.badger.bones[bone]["pivot"]))), mat_mul(Rb, euler(turn))
                if t == t0 and t > 0 and out[t - 1]:   # taken over: where it is now, in the new hold's frame
                    prev = out[t - 1]
                    was = ticks[t - 1]
                    B0, Rb0 = self.rig.bone_world(was["pose"], bone)
                    p_m, R_m = was["frame"].model(prev["at"]), mat_mul(was["frame"].mt, prev["m"])
                    off = (mat_vec(transpose(Rb0), vsub(p_m, B0)), mat_mul(transpose(Rb0), R_m))
                if off and blend and t < t0 + blend:
                    w = 1.0 - smoothstep(0.0, 1.0, (t - t0 + 1) / (blend + 1))
                    p_l = K.lerpv(vsub(at, self.badger.bones[bone]["pivot"]), off[0], w)
                    R_l = slerp(euler(turn), off[1], w)
                    want_p, want_R = vadd(B, mat_vec(Rb, p_l)), mat_mul(Rb, R_l)
                out[t] = {"at": tk["frame"].world(want_p), "m": mat_mul(tk["frame"].m, want_R), "bites": self.eaten(t),
                          "by": bone}
        return out

    def one(self, t):
        """Tick t alone, with the chunk where its holder has it, checked (for fitting a key)."""
        tk = self.tick(t)
        tk["honey"], tk["mark"], tk["chunk"] = {}, None, None
        has = [c for c in self.chunk if c[0] <= t]
        if has and has[-1][1] and self.eaten(t) < Chunk.LAST:
            _, bone, (at, turn), _ = has[-1]
            B, Rb = self.rig.bone_world(tk["pose"], bone)
            tk["chunk"] = {"at": tk["frame"].world(vadd(B, mat_vec(Rb, vsub(at, self.badger.bones[bone]["pivot"])))),
                           "m": mat_mul(tk["frame"].m, mat_mul(Rb, euler(turn))), "bites": self.eaten(t), "by": bone}
        self.shape.stage(self.comb_stage(t))
        tk["rows"] = check(self, t, tk, {})
        return tk

    def honeyed(self, t):
        """The honey on his paws and muzzle at tick t: {fr, fl, face: 0 to 1}."""
        out = {"fr": 0.0, "fl": 0.0, "face": 0.0}
        for a, part, v in sorted(self.honey):
            if a <= t:
                out[part] = v
        return out

    def working(self, tag, t):
        """Whether a free paw has something to be at: the wax, the chunk, his tongue."""
        return any(len(e) > 2 and e[2] == tag for e in (self.within(x, t) for x in (self.claws, self.both, self.licks)) if e)

    def within(self, spans, t):
        return next((s for s in spans if s[0] <= t <= s[1]), None)

    # every tick, with the life, checked ------------------------------------------------------------------------------
    def run(self):
        return [self.tick(t) for t in range(self.length + 1)]

    def judge(self, ticks, rows=True, only=None):
        """Every tick's checks (rows), the comb raided from the tear on."""
        ch = self.carried(ticks)
        last = {}
        for t, tk in enumerate(ticks):
            tk["chunk"], tk["honey"], tk["mark"] = ch[t], self.honeyed(t), self.marks.get(t)
            if only is not None and t not in only:
                continue
            self.shape.stage(self.comb_stage(t))
            tk["rows"] = check(self, t, tk, last if only is None else {})
        return ticks

    def tear(self):
        """The tick the chunk comes off (far past the end when none does)."""
        return next((k for k, v in self.marks.items() if v == "tear"), 10 ** 6)

    def comb_stage(self, t):
        names = list(self.shape.stages)
        return None if not names else (names[-1] if t >= self.tear() else names[0])


def tongue_tip(badger):
    """The corners and middles of the front 1.2 px of his tongue, at rest (model px)."""
    cs = badger.bones["tongue"]["cubes"]
    front = min(c["origin"][2] for c in cs)
    out = []
    for c in cs:
        o, s = c["origin"], c["size"]
        if o[2] > front + 1.2:
            continue
        out += [[o[0] + s[0] * i, o[1] + s[1] * j, z] for i in (0, 0.5, 1) for j in (0, 1) for z in (o[2], min(o[2] + s[2], front + 1.2))]
    return out


def ch_out(pose):
    """How far his tongue is out (px)."""
    return -pose["tongue"].get("position", [0.0, 0.0, 0.0])[2]


def box_gap(c, q):
    """A point's distance from a model box (less than 0 inside, how deep), both at rest (px)."""
    r = c.get("rotation")
    if r and any(abs(v) > 1e-6 for v in r):
        q = vadd(c["pivot"], mat_vec(transpose(euler(r)), vsub(q, c["pivot"])))
    d = [max(c["origin"][i] - q[i], q[i] - c["origin"][i] - c["size"][i]) for i in range(3)]
    return vlen([max(v, 0.0) for v in d]) if max(d) > 0 else max(d)


# points inside his muzzle and head, the chunk never round them (model px)
MUZZLE = [[0.0, 6.1, -13.0], [0.0, 6.3, -12.2], [1.1, 6.2, -11.6], [-1.1, 6.2, -11.6], [0.0, 7.2, -10.6], [0.0, 5.0, -10.4],
          [1.8, 6.4, -10.0], [-1.8, 6.4, -10.0]]


# --- the checks -------------------------------------------------------------------------------------------------------
def check(act, t, tk, last):
    """The climb's checks on a tick (K.check_tick), and the raid's: a paw on the wax, claws raking it, a free paw out of
    the wax, the chunk touching what holds it, at his mouth when he bites, never in the wood, the tongue on the paw it
    licks."""
    badger, shape, fr, pose = act.badger, act.shape, tk["frame"], tk["pose"]
    rig = badger.rig
    paws = {}
    for tag, p in tk["paws"].items():
        # (a paw going through the air has nothing to reach: it is where its leg puts it)
        q = dict(p, asked=bool(p["holds"]) or not p.get("free", p.get("loose")) or act.working(tag, t))
        if p["holds"] == "comb":      # judged below, against the wax
            q["holds"] = False
        paws[tag] = q
    waxed = [tag for tag, p in tk["paws"].items() if p["holds"] == "comb"]
    rows = K.check_tick(shape, badger, fr, pose, paws, last, tk.get("air", False))
    need = 2 if act.within(act.sits, t) else 3
    out = []
    for r in rows:
        if r["what"] == "paws holding":
            n = r["value"] + len(waxed)
            if tk.get("air"):
                continue
            r = dict(r, value=n, line="at least %d" % need, ok=n >= need)
        out.append(r)
    rows = out

    def row(what, paw, value, line, ok):
        rows.append({"what": what, "paw": paw, "value": value, "line": line, "ok": bool(ok)})
    claw = act.within(act.claws, t)
    for tag, p in tk["paws"].items():
        if p["holds"] == "wood" or p["holds"] is True:
            continue
        pts = [(fr.world(q), k) for q, k in badger.points(pose, LEGS[tag][2])]
        if not shape.combs or not any(shape.near_comb(q, 0.1) for q, k in pts[::9]):
            if claw and claw[2] == tag:     # not in yet: how far off the nearest claw is (minus, px)
                off = 16.0 * min(P.box_distance(b, q) for q, k in pts if k == "claw" for b in shape.combs)
                row("claws in the comb", tag, round(-off, 2), "0.2 to 1.2 px", False)
            continue
        pad = max([shape.depth(q, comb=True) for q, k in pts if k == "pad"] + [0.0])
        cl = max([shape.depth(q, comb=True) for q, k in pts if k == "claw"] + [0.0])
        if claw and claw[2] == tag:
            if cl <= 0.0:
                cl = -16.0 * min(P.box_distance(b, q) for q, k in pts if k == "claw" for b in shape.combs)
            row("claws in the comb", tag, round(cl, 2), "0.2 to 1.2 px", (0.35 <= cl <= 1.05) if act.tight else 0.195 <= cl <= 1.205)
            row("pads in", tag, round(pad, 2), "0.1 px", pad <= 0.1)
        elif any(a - 1 <= t <= b + 1 and g == tag for a, b, g in act.claws):     # the tick they go in, or come out
            row("claws in the comb", tag, round(cl, 2), "0 to 1.2 px", cl <= 1.205)
            row("pads in", tag, round(pad, 2), "0.1 px", pad <= 0.1)
        else:
            row("paw in the comb", tag, round(max(pad, cl), 2), "0.3 px", max(pad, cl) <= 0.3)
        if claw and claw[2] == tag:      # and his wrist really turns as far as the hold asks (it stops short at its limits)
            W, Rw = rig.bone_world(pose, LEGS[tag][2])
            end = [0.0, -0.95, -2.9]
            off = vlen(vsub(vadd(W, mat_vec(Rw, end)), vadd(fr.model(p["wrist"]), mat_vec(mat_mul(fr.mt, p["R"]), end))))
            row("claws off their hold", tag, round(off, 2), "0.6 px", off <= (0.25 if act.tight else 0.6))
    lick = act.within(act.licks, t)
    if lick:
        # the end of his tongue (its front 1.2 px) on the paw's fur or pads, seen: out past his lips, not through the paw
        tip = tongue_tip(badger)
        B, Rb = rig.bone_world(pose, "tongue")
        out = ch_out(pose)
        at = [vadd(B, mat_vec(Rb, vsub(vadd(q, [0.0, 0.0, -out]), badger.bones["tongue"]["pivot"]))) for q in tip]
        W, Rw = rig.bone_world(pose, LEGS[lick[2]][2])
        piv = badger.bones[LEGS[lick[2]][2]]["pivot"]
        pts = [vadd(piv, mat_vec(transpose(Rw), vsub(q, W))) for q in at]     # in the paw's own rest place
        gaps = [min(box_gap(c, q) for c in badger.bones[LEGS[lick[2]][2]]["cubes"]) for q in pts]
        row("tongue on the paw", lick[2], round(max(min(gaps), 0.0), 2), "0.5 px", min(gaps) <= (0.3 if act.tight else 0.5))
        deep = -min(gaps)
        row("tongue in the paw", lick[2], round(max(deep, 0.0), 2), "0.4 px", deep <= 0.4)
    ch = tk.get("chunk")
    if ch:
        mid, size = Chunk.hull(ch["bites"])
        box = {"at": fr.model(vadd(ch["at"], sc(mat_vec(ch["m"], mid), PX))), "R": mat_mul(fr.mt, ch["m"]), "size": size}
        B, Rb = rig.bone_world(pose, "head")
        mouth = vadd(B, mat_vec(Rb, vsub(P.MOUTH, badger.bones["head"]["pivot"])))
        at_mouth = max(0.0, P.chunk_distance(box, mouth))
        at_paw = min(max(0.0, P.chunk_distance(box, q)) for tag in ("fl", "fr") if not tk["paws"][tag]["holds"]
                     for q, k in badger.points(pose, LEGS[tag][2])) if any(
                         not tk["paws"][tag]["holds"] for tag in ("fl", "fr")) else 9.0
        if ch["by"] == "jaw":
            row("chunk in the jaws", "", round(at_mouth, 2), "1 px from his mouth", at_mouth <= 1.0)
        else:
            row("on the chunk", "", round(at_paw, 2), "0.5 px", at_paw <= 0.5)
            if act.within(act.tooth, t):
                row("chunk in the jaws", "", round(at_mouth, 2), "1 px from his mouth", at_mouth <= 1.0)
        two = act.within(act.both, t)
        if two:
            pts = [(P.chunk_distance(box, q), k) for q, k in badger.points(pose, LEGS[two[2]][2])]
            row("on the chunk", two[2], round(max(0.0, min(d for d, k in pts)), 2), "0.5 px", min(d for d, k in pts) <= 0.5)
            d = max(-min([d for d, k in pts if k == "pad"]), 0.0)
            row("paw in the chunk", two[2], round(d, 2), "0.4 px", d <= 0.4)
        # its corners, a little drawn in, never inside him but for his mouth (the jaw, and the lips when he has it there)
        at = [vadd(box["at"], mat_vec(box["R"], [a * size[0] * 0.4, b * size[1] * 0.4, c * size[2] * 0.4]))
              for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1)]
        near = act.within(act.tooth, t) or ch["by"] == "jaw"
        got = badger.inside_any(pose, ["head", "neck", "chest"], at, 1.2 if near else 0.4)
        n = len([q for q in got if vlen(vsub(q, mouth)) > (2.6 if near else 0.0)])
        core = [vadd(B, mat_vec(Rb, vsub(q, badger.bones["head"]["pivot"]))) for q in MUZZLE]   # nor round his muzzle
        n += len([q for q in core if P.chunk_distance(box, q) < -0.2])
        row("chunk in himself", "", n, "0 points", n == 0)
        h = [v / 2 for v in size]
        pts = [fr.world(vadd(box["at"], mat_vec(box["R"], [a * h[0], b * h[1], c * h[2]])))
               for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1)]
        d = max(shape.depth(q, comb=t - act.tear() > 6) for q in pts)
        row("chunk in the wood", "", round(d, 2), "0.3 px", d <= 0.3)
    return rows


def excess(r):
    """How far a failing check is past its line (K.excess, and the raid's own)."""
    if r["ok"]:
        return 0.0
    w, v = r["what"], r["value"]
    if w == "claws in the comb":
        return (0.35 - v) * 3 if v < 0.35 else v - 1.05
    if w == "paw in the comb":
        return v - 0.3
    if w == "claws off their hold":
        return v - 0.2
    if w == "tongue on the paw":
        return v - 0.3
    if w == "tongue in the paw":
        return v - 0.4
    if w == "chunk in the jaws":
        return v - 1.0
    if w == "on the chunk":
        return v - 0.5
    if w == "chunk in the wood":
        return v - 0.3
    if w == "paw in the chunk":
        return v - 0.4
    if w == "chunk in himself":
        return 0.4 * v
    if w == "slides":
        return v
    return K.excess(r)
