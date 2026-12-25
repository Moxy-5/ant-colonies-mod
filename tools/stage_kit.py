"""Unified species-neutral Stage & Score animation authoring kit (tools/stage_kit.py).

Combines the best of hunt_kit.py, cheetah_score.py, spotted_hyena_hunt.py, and motion_kit.py into
one body-plan-driven kit with ZERO hardcoded species names or species-specific rig imports:

1. Math & curves:
   clamp, ss, mixv, near_deg, same_turn, nearest_turn, near_turn, unit, cross,
   quat, qmat, qmul, qinv, qlog, qexp, slerp,
   track (monotone cubic spline), turns (quaternion cubic spline),
   fall (ballistic gravity arc), spring (damped secondary lag), Line (hunt/stage frame).
2. Pose helpers & exact GeckoLib clip sampling:
   copy_pose, add, mix, blend_poses, as_lab, from_lab,
   clip_pose / sample_clip (backed by anim_lab.Clip — honors all easings, catmullrom,
   pre/post dict keys, Molang, loops), thin (RDP thinning), export_clip (shortest-arc
   Euler unwrapping + tolerance thinning).
3. Species-neutral Actor(name, size=1.0, model=None):
   Driven solely by body_plans/<name>.json + geo geometry. Discovers trunk_bone, legs
   (2/3/4-bone chains with rest pivots, lengths, parent trunk bones, anatomical rest poles),
   tail_chain + tip, head_bone, and carry_bone. Provides exact FK, stage transforms,
   aim, look_at, head_world, put, pin_jaw, rope, reach, steer, leg, Feet, and world-pinned
   detached parts (detach_bone, detach_at, DetachedPart).
4. Unified Scoring:
   StageScore (3D stage-space trunk track + quaternion turns + per-bone lag + bake),
   ControlScore (body-language control tracks + anticipation/follow-through LEAD + bake),
   bump, span.

Conventions:
- Stage frame: sixteenths of a block (16 px = 1 block), +X left, +Y up, -Z forward.
- Place: (x, z, yaw_deg), yaw + to the left, 0 faces -Z.
- Pose dict: {bone: {"rotation": [x, y, z], "position": [x, y, z], "scale": [x, y, z]}}.
"""
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
if str(HERE) not in sys.path:
    sys.path.insert(0, str(HERE))

import anim_lab as lab  # noqa: E402
import body_plan  # noqa: E402
import clip_check as cc  # noqa: E402
import motion_kit as mk  # noqa: E402
from model_parts import euler, mat_mul, mat_vec, rot, transpose, vadd, vlen, vsub, world_point  # noqa: E402

IDENT = [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]]
REST = {
    "rotation": (0.0, 0.0, 0.0),
    "position": (0.0, 0.0, 0.0),
    "scale": (1.0, 1.0, 1.0),
}

# Default anticipation / follow-through offsets (seconds) for ControlScore body-language controls:
# negative leads the beat (ears, eyes, brow), positive follows through (chest, waist, hips, tail).
LEAD = {
    "ear_l": -0.13,
    "ear_r": -0.09,
    "look": -0.10,
    "brow": -0.08,
    "blink": 0.0,
    "head": 0.0,
    "mouth": 0.02,
    "jaw": 0.0,
    "chest": 0.09,
    "waist": 0.13,
    "body": 0.12,
    "body_r": 0.14,
    "hips": 0.19,
    "tail": 0.34,
    "tail_up": 0.30,
}

_LEG_ALIASES = {
    "fl": "l1",
    "fr": "r1",
    "bl": "l2",
    "br": "r2",
    "hl": "l2",
    "hr": "r2",
}


# --- 1. Math & curves -------------------------------------------------------------------------------------------------
def clamp(v, lo=0.0, hi=1.0):
    return lo if v < lo else hi if v > hi else v


def ss(a, b, t):
    """0 before a, 1 after b, smoothstep-eased between."""
    if abs(b - a) < 1e-12:
        return 0.0 if t < a else 1.0
    return mk.ease(clamp((t - a) / (b - a)))


def mixv(a, b, w):
    return [x + (y - x) * w for x, y in zip(a, b)]


def unit(v):
    m = math.sqrt(sum(c * c for c in v))
    if m < 1e-12:
        return [0.0] * len(v)
    return [c / m for c in v]


def cross(a, b):
    return [
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0],
    ]


def near_deg(v, ref):
    """v shifted by multiples of 360 deg to lie nearest ref."""
    return [x + 360.0 * round((r - x) / 360.0) for x, r in zip(v, ref)]


def same_turn(e):
    """The alternate Euler triplet that produces the exact same 3D rotation as e."""
    return [e[0] + 180.0, 180.0 - e[1], e[2] + 180.0]


def nearest_turn(e, ref):
    """The same 3D rotation as e written in angles nearest ref (never spins the long way)."""
    a, b = near_deg(e, ref), near_deg(same_turn(e), ref)
    da = sum(abs(x - r) for x, r in zip(a, ref))
    db = sum(abs(x - r) for x, r in zip(b, ref))
    return b if db < da - 1e-6 else a


def near_turn(a, b):
    """The turn b written in Euler angles nearest to reference a (cheetah_score argument order)."""
    return nearest_turn(b, a)


def _aim_mat(a, b):
    """Singularity-safe shortest rotation matrix taking direction a onto direction b."""
    ua, ub = unit(a), unit(b)
    ax = cross(ua, ub)
    k = vlen(ax)
    dot = clamp(sum(p * q for p, q in zip(ua, ub)), -1.0, 1.0)
    if k > 1e-8:
        ang = math.atan2(k, dot)
        return qmat(qexp([c / k * (ang * 0.5) for c in ax]))
    if dot > 0.0:
        return [list(row) for row in IDENT]
    # 180-degree antiparallel fallback: rotate pi around any axis orthogonal to ua
    pick = [1.0, 0.0, 0.0] if abs(ua[0]) < 0.9 else [0.0, 1.0, 0.0]
    orth = unit(cross(ua, pick))
    return qmat(qexp([c * (math.pi * 0.5) for c in orth]))


class track:
    """Monotone cubic (PCHIP) spline through scalar or vector keys ({t: v} or [(t, v), ...]).
    Passes smoothly through keys without stopping unless turning around or held, and never overshoots."""

    def __init__(self, keys):
        items = list(keys.items()) if isinstance(keys, dict) else list(keys)
        if not items:
            raise ValueError("track requires at least one key")
        self.one = not isinstance(items[0][1], (list, tuple))
        ks = sorted((float(t), list(map(float, v)) if isinstance(v, (list, tuple)) else [float(v)]) for t, v in items)
        self.t = [k[0] for k in ks]
        self.v = [k[1] for k in ks]
        n, m = len(ks), len(self.v[0])
        self.m = [[0.0] * m for _ in range(n)]
        if n >= 3:
            h = [max(1e-9, self.t[i + 1] - self.t[i]) for i in range(n - 1)]
            for c in range(m):
                d = [(self.v[i + 1][c] - self.v[i][c]) / h[i] for i in range(n - 1)]
                for i in range(1, n - 1):
                    if d[i - 1] * d[i] > 0.0:
                        w1 = 2.0 * h[i] + h[i - 1]
                        w2 = h[i] + 2.0 * h[i - 1]
                        self.m[i][c] = (w1 + w2) / (w1 / d[i - 1] + w2 / d[i])

    def __call__(self, t):
        T = self.t
        if t <= T[0] or len(T) == 1:
            out = self.v[0]
        elif t >= T[-1]:
            out = self.v[-1]
        else:
            i = 0
            while t > T[i + 1]:
                i += 1
            h = T[i + 1] - T[i]
            if h < 1e-12:
                out = self.v[i + 1]
            else:
                u = (t - T[i]) / h
                a = (1.0 + 2.0 * u) * (1.0 - u) ** 2
                b = u * (1.0 - u) ** 2
                c = u * u * (3.0 - 2.0 * u)
                d = u * u * (u - 1.0)
                out = [
                    a * p + b * h * mp + c * q + d * h * mq
                    for p, mp, q, mq in zip(self.v[i], self.m[i], self.v[i + 1], self.m[i + 1])
                ]
        return out[0] if self.one else list(out)


def fall(t, t0, y0, v0, t1, y1):
    """True ballistic gravity arc from (t0, y0) with initial vertical speed v0 to (t1, y1).
    Fastest right before landing; gravity is solved so it lands on time."""
    if t <= t0:
        return y0
    T = t1 - t0
    if T <= 1e-9:
        return y1
    u = min(t, t1) - t0
    g = 2.0 * (y0 + v0 * T - y1) / (T * T)
    return y0 + v0 * u - 0.5 * g * u * u


def spring(rows, dt, lag, damping=0.6, loop=False):
    """2nd-order damped secondary lag over a sequence of scalars or vectors (tail, ears, mane)."""
    if not rows:
        return []
    return mk.secondary_lag(rows, dt, lag, damping=damping, loop=loop)


# --- Quaternions & smooth 3D rotation splines -------------------------------------------------------------------------
def quat(m):
    """3x3 rotation matrix as a unit quaternion [w, x, y, z]."""
    tr = m[0][0] + m[1][1] + m[2][2]
    if tr > 0.0:
        s = math.sqrt(tr + 1.0) * 2.0
        q = [s * 0.25, (m[2][1] - m[1][2]) / s, (m[0][2] - m[2][0]) / s, (m[1][0] - m[0][1]) / s]
    else:
        i = max(range(3), key=lambda k: m[k][k])
        j, k = (i + 1) % 3, (i + 2) % 3
        s = math.sqrt(max(1e-12, 1.0 + m[i][i] - m[j][j] - m[k][k])) * 2.0
        q = [(m[k][j] - m[j][k]) / s, 0.0, 0.0, 0.0]
        q[1 + i] = s * 0.25
        q[1 + j] = (m[j][i] + m[i][j]) / s
        q[1 + k] = (m[k][i] + m[i][k]) / s
    n = math.sqrt(sum(c * c for c in q))
    return [c / n for c in q]


def qmat(q):
    """Unit quaternion [w, x, y, z] as a 3x3 rotation matrix."""
    w, x, y, z = q
    return [
        [1.0 - 2.0 * (y * y + z * z), 2.0 * (x * y - w * z), 2.0 * (x * z + w * y)],
        [2.0 * (x * y + w * z), 1.0 - 2.0 * (x * x + z * z), 2.0 * (y * z - w * x)],
        [2.0 * (x * z - w * y), 2.0 * (y * z + w * x), 1.0 - 2.0 * (x * x + y * y)],
    ]


def qmul(a, b):
    return [
        a[0] * b[0] - a[1] * b[1] - a[2] * b[2] - a[3] * b[3],
        a[0] * b[1] + a[1] * b[0] + a[2] * b[3] - a[3] * b[2],
        a[0] * b[2] - a[1] * b[3] + a[2] * b[0] + a[3] * b[1],
        a[0] * b[3] + a[1] * b[2] - a[2] * b[1] + a[3] * b[0],
    ]


def qinv(q):
    return [q[0], -q[1], -q[2], -q[3]]


def qlog(q):
    """Shortest-arc quaternion log: axis * (angle / 2)."""
    if q[0] < 0.0:
        q = [-c for c in q]
    n = math.sqrt(q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
    k = math.atan2(n, q[0]) / n if n > 1e-9 else 1.0
    return [c * k for c in q[1:]]


def qexp(v):
    """Quaternion exponential of axis * (angle / 2)."""
    n = math.sqrt(sum(c * c for c in v))
    k = math.sin(n) / n if n > 1e-9 else 1.0
    return [math.cos(n), v[0] * k, v[1] * k, v[2] * k]


def slerp(a, b, w):
    """Shortest-arc spherical linear interpolation between unit quaternions a and b."""
    return qmul(a, qexp([c * w for c in qlog(qmul(qinv(a), b))]))


class turns:
    """Quaternion cubic spline through {t: matrix} (or {t: euler_deg}) with zero gimbal lock or long-way flips."""

    def __init__(self, keys):
        items = list(keys.items()) if isinstance(keys, dict) else list(keys)
        if not items:
            raise ValueError("turns requires at least one key")

        def _as_quat(m):
            if isinstance(m[0], (int, float)):
                return quat(euler(m))
            return quat(m)

        ks = sorted((float(t), _as_quat(m)) for t, m in items)
        self.t = [k[0] for k in ks]
        self.q = [k[1] for k in ks]
        n = len(ks)
        self.r = [qlog(qmul(qinv(self.q[i]), self.q[i + 1])) for i in range(n - 1)]
        h = [max(1e-9, self.t[i + 1] - self.t[i]) for i in range(n - 1)]
        self.m = [[0.0] * 3 for _ in range(n)]
        for i in range(1, n - 1):
            for c in range(3):
                a = self.r[i - 1][c] / h[i - 1]
                b = self.r[i][c] / h[i]
                if a * b > 0.0:
                    w1 = 2.0 * h[i] + h[i - 1]
                    w2 = h[i] + 2.0 * h[i - 1]
                    self.m[i][c] = (w1 + w2) / (w1 / a + w2 / b)

    def __call__(self, t):
        T = self.t
        if t <= T[0] or len(T) == 1:
            return qmat(self.q[0])
        if t >= T[-1]:
            return qmat(self.q[-1])
        i = 0
        while t > T[i + 1]:
            i += 1
        h = T[i + 1] - T[i]
        if h < 1e-12:
            return qmat(self.q[i + 1])
        u = (t - T[i]) / h
        b1 = [c * h / 3.0 for c in self.m[i]]
        b3 = [c * h / 3.0 for c in self.m[i + 1]]
        b2 = qlog(qmul(qmul(qinv(qexp(b1)), qexp(self.r[i])), qinv(qexp(b3))))
        q = self.q[i]
        for b, w in ((b1, 1.0 - (1.0 - u) ** 3), (b2, u * u * (3.0 - 2.0 * u)), (b3, u ** 3)):
            q = qmul(q, qexp([c * w for c in b]))
        return qmat(q)


class Line:
    """An interaction/hunt line frame: s px along heading yaw (+ left, 0 faces -Z), y up, n to its left."""

    def __init__(self, yaw=0.0, x=0.0, z=0.0):
        self.yaw = float(yaw)
        self.o = (float(x), float(z))
        self.r = math.radians(self.yaw)
        self.d, self.left = mk.stage_vectors(self.yaw)

    def __call__(self, s, y, n=0.0):
        return [
            self.o[0] + self.d[0] * s + self.left[0] * n,
            float(y),
            self.o[1] + self.d[1] * s + self.left[1] * n,
        ]

    def way(self, v):
        return [
            self.d[0] * v[0] + self.left[0] * v[2],
            float(v[1]),
            self.d[1] * v[0] + self.left[1] * v[2],
        ]

    def of(self, p):
        a, b = p[0] - self.o[0], p[2] - self.o[1]
        return [a * self.d[0] + b * self.d[1], float(p[1]), a * self.left[0] + b * self.left[1]]

    def place(self, s, n, yaw):
        p = self(s, 0.0, n)
        return (p[0], p[2], self.yaw + yaw)

    def at(self, p, ds=0.0, dy=0.0, dn=0.0):
        s, y, n = self.of(p)
        return self(s + ds, y + dy, n + dn)

    def matrix(self, fwd, up):
        """Stage rotation matrix for a body whose nose points along fwd and back faces up (both in (s, y, n))."""
        b = [-c for c in unit(self.way(fwd))]
        u = unit(self.way(up))
        k = sum(x * y for x, y in zip(u, b))
        u = unit([x - k * y for x, y in zip(u, b)])
        x = cross(u, b)
        return [[x[i], u[i], b[i]] for i in range(3)]


# --- 2. Pose helpers & exact GeckoLib clip sampling -------------------------------------------------------------------
def copy_pose(p):
    return {b: {c: list(v) for c, v in chans.items()} for b, chans in p.items()}


def add(pose, bone, rotation=None, position=None, scale=None):
    e = pose.setdefault(bone, {})
    if rotation is not None:
        e["rotation"] = [a + b for a, b in zip(e.get("rotation", [0.0, 0.0, 0.0]), rotation)]
    if position is not None:
        e["position"] = [a + b for a, b in zip(e.get("position", [0.0, 0.0, 0.0]), position)]
    if scale is not None:
        e["scale"] = [a * b for a, b in zip(e.get("scale", [1.0, 1.0, 1.0]), scale)]


def mix(p, q, w):
    """Blend two poses joint by joint along the shortest rotation arc."""
    if w <= 0.0:
        return copy_pose(p)
    if w >= 1.0:
        return copy_pose(q)
    out = {}
    for b in list(p) + [b for b in q if b not in p]:
        a, c, e = p.get(b, {}), q.get(b, {}), {}
        for ch, rest in (("rotation", REST["rotation"]), ("position", REST["position"]), ("scale", REST["scale"])):
            if ch in a or ch in c:
                u, v = a.get(ch, rest), c.get(ch, rest)
                e[ch] = mixv(u, nearest_turn(v, u) if ch == "rotation" else v, w)
        if e:
            out[b] = e
    return out


def blend_poses(p, q, w):
    """Blend two poses joint by joint along the shortest rotation arc (alias of mix)."""
    return mix(p, q, w)


def as_lab(pose):
    """Convert pose dict to anim_lab tuple format: {bone: (rot, pos, scale)}."""
    return {
        b: (
            tuple(c.get("rotation", REST["rotation"])),
            tuple(c.get("position", REST["position"])),
            tuple(c.get("scale", REST["scale"])),
        )
        for b, c in pose.items()
    }


def from_lab(lab_pose, bone_channels=None):
    """Convert anim_lab tuple pose {bone: (rot, pos, scale)} back to pose dict."""
    out = {}
    for b, (r, p, s) in lab_pose.items():
        chans = bone_channels.get(b, {}) if bone_channels is not None else None
        e = {}
        if (chans is not None and "rotation" in chans) or any(abs(x) > 1e-12 for x in r):
            e["rotation"] = [float(x) for x in r]
        if (chans is not None and "position" in chans) or any(abs(x) > 1e-12 for x in p):
            e["position"] = [float(x) for x in p]
        if (chans is not None and "scale" in chans) or any(abs(x - 1.0) > 1e-12 for x in s):
            e["scale"] = [float(x) for x in s]
        if e or (chans is not None):
            out[b] = e
    return out


def sample_clip(clip_or_anims, name_or_t, t=None):
    """Sample a GeckoLib clip accurately via anim_lab.Clip.

    Honors ALL GeckoLib easings (easeInOutSine, easeOutCubic, step, ...), catmullrom,
    pre/post dict keyframes, Molang expressions, loops, and path/arc notes.

    Call forms:
      sample_clip(anims_dict, name, t)   # anims_dict is {name: clip_data} or {"animations": {...}}
      sample_clip(lab_clip, t)           # pre-parsed anim_lab.Clip
      sample_clip(clip_dict, t)          # single GeckoLib clip dict
    """
    if isinstance(clip_or_anims, lab.Clip):
        clip = clip_or_anims
        when = float(name_or_t if t is None else t)
    elif t is None:
        clip = lab.Clip("clip", clip_or_anims)
        when = float(name_or_t)
    else:
        src = clip_or_anims.get("animations", clip_or_anims) if isinstance(clip_or_anims, dict) else clip_or_anims
        clip = lab.Clip(str(name_or_t), src[name_or_t])
        when = float(t)
    return from_lab(clip.pose(when), bone_channels=clip.bones)


def clip_pose(anims, name, t):
    """Sample anims[name] at time t using exact GeckoLib evaluation (anim_lab.Clip)."""
    return sample_clip(anims, name, t)


def thin(rows, tol):
    """Ramer-Douglas-Peucker thinning: indices to keep so straight lines between them stay within tol."""
    n = len(rows)
    if n <= 2:
        return list(range(n))
    keep = {0, n - 1}
    stack = [(0, n - 1)]
    dim = len(rows[0])
    while stack:
        a, b = stack.pop()
        worst, at = tol, None
        span_k = b - a
        for k in range(a + 1, b):
            f = (k - a) / span_k
            d = max(abs(rows[k][i] - (rows[a][i] + (rows[b][i] - rows[a][i]) * f)) for i in range(dim))
            if d > worst:
                worst, at = d, k
        if at is not None:
            keep.add(at)
            stack.append((a, at))
            stack.append((at, b))
    return sorted(keep)


def export_clip(frames, length, loop=False, slack=(0.12, 0.012, 0.002), timeline=None):
    """Export sampled frames to a thinned GeckoLib clip dict with shortest-arc Euler unwrapping."""
    if not frames:
        raise ValueError("export_clip requires at least one frame")
    n = len(frames) - 1
    bones = {}
    seen_bones = []
    seen_set = set()
    for f in frames:
        for b in f:
            if b not in seen_set:
                seen_set.add(b)
                seen_bones.append(b)
    for b in seen_bones:
        for ch, tol in zip(("rotation", "position", "scale"), slack):
            if not any(ch in f.get(b, {}) for f in frames):
                continue
            rest = REST[ch]
            rows = [list(f.get(b, {}).get(ch, rest)) for f in frames]
            if ch == "rotation":
                rows[0] = near_turn((0.0, 0.0, 0.0), rows[0])
                for k in range(1, n + 1):
                    rows[k] = near_turn(rows[k - 1], rows[k])
            keep = thin(rows, tol)
            if len(keep) <= 2 and max(abs(x - y) for x, y in zip(rows[0], rows[n])) < tol:
                if max(abs(x - y) for x, y in zip(rows[0], rest)) < 1e-3:
                    continue
                keep = [0]
            track_dict = {}
            for k in keep:
                tk = "0" if n == 0 else (f"{length * k / n:.4f}".rstrip("0").rstrip(".") or "0")
                track_dict[tk] = [round(x, 3) for x in rows[k]]
            bones.setdefault(b, {})[ch] = track_dict
    out = {"animation_length": round(float(length), 4), "bones": bones}
    if loop is True:
        out["loop"] = True
    elif loop in ("hold", "hold_on_last_frame"):
        out["loop"] = "hold_on_last_frame"
    if timeline:
        out["timeline"] = dict(timeline)
    return out


# --- 3. Species-neutral body-plan-driven Actor ------------------------------------------------------------------------
class _LegMap(dict):
    """Dict keyed by canonical body-plan leg keys (l1/r1/l2/r2/...) that also accepts fl/fr/bl/br/hl/hr aliases."""

    def _key(self, k):
        if super().__contains__(k):
            return k
        alias = _LEG_ALIASES.get(k)
        if alias and super().__contains__(alias):
            return alias
        return k

    def __getitem__(self, k):
        return super().__getitem__(self._key(k))

    def __contains__(self, k):
        return super().__contains__(self._key(k))

    def get(self, k, default=None):
        return super().get(self._key(k), default)


def solve(A, b):
    """Small dense linear system solver (Gaussian elimination with partial pivoting)."""
    n = len(b)
    M = [list(r) + [v] for r, v in zip(A, b)]
    for c in range(n):
        p = max(range(c, n), key=lambda i: abs(M[i][c]))
        M[c], M[p] = M[p], M[c]
        if abs(M[c][c]) < 1e-12:
            continue
        for i in range(n):
            if i != c:
                f = M[i][c] / M[c][c]
                M[i] = [a - f * k for a, k in zip(M[i], M[c])]
    return [M[i][n] / M[i][i] if abs(M[i][i]) > 1e-12 else 0.0 for i in range(n)]


class Actor:
    """Species-neutral animal actor driven purely by body_plans/<name>.json and geo geometry."""

    def __init__(self, name, size=1.0, model=None):
        self.name = name
        self.size = float(size)
        self.plan = body_plan.load(name)
        if self.plan is None:
            raise FileNotFoundError(f"No body plan found for '{name}'")
        self.animal = cc.Animal(name, model=model, size=self.size)
        self.model_name = model or self.animal.model_name
        self.model = lab.Model(self.model_name)
        self.da = self.animal.drawn_ahead()
        self.px = self.animal.px
        self.anims = self.animal.data

        self.bones = self.model.bones
        self.by_name = {b["name"]: b for b in self.bones}
        self.piv = {b["name"]: list(b["pivot"]) for b in self.bones}
        self.rest_rot = {b["name"]: list(b.get("rotation", [0.0, 0.0, 0.0])) for b in self.bones}
        self.parent = {b["name"]: b.get("parent") for b in self.bones}
        self.children = {b["name"]: [] for b in self.bones}
        for b in self.bones:
            par = b.get("parent")
            if par in self.children:
                self.children[par].append(b["name"])
        self._chains = {}

        # Discover root, trunk, body_bones, head, carry, tail, legs purely from plan + geo
        self.root_bone = self._discover_root()
        self.trunk_bone = self._discover_trunk()
        checks = self.plan.data.get("checks") or {}
        plan_body = [b for b in checks.get("body_bones", []) if b in self.piv]
        self.body_bones = tuple(plan_body) if plan_body else (self.trunk_bone,)
        self.head_bone = self.plan.head if self.plan.head in self.piv else ("head" if "head" in self.piv else None)
        self.carry_bone = self._discover_carry()
        self.tail_chain = self._discover_tail()
        self.tail_tip_local = self._discover_tail_tip()

        self.legs = _LegMap()
        self.seg = _LegMap()
        self.home = _LegMap()
        self.trunk = _LegMap()
        self._discover_legs()

    def _discover_root(self):
        if self.plan.root in self.piv:
            return self.plan.root
        for b in self.bones:
            if not b.get("parent"):
                return b["name"]
        return self.bones[0]["name"]

    def _discover_trunk(self):
        rb = self.root_bone
        # If the plan's root already has a parent, it is itself a movable trunk bone.
        if self.parent.get(rb) is not None:
            return rb
        # If root is a wrapper bone named "root", pick its primary non-leg trunk child.
        if rb == "root":
            non_leg = [c for c in self.children.get(rb, []) if self.plan.leg_of(c) is None]
            if len(non_leg) == 1:
                return non_leg[0]
            if non_leg:
                checks = self.plan.data.get("checks") or {}
                body_set = set(checks.get("body_bones", []))
                chain_set = set(self.plan.data.get("chain", []))
                for pref in ("body", "waist", "hips", "shell", "torso", "chest"):
                    if pref in non_leg:
                        return pref
                for c in non_leg:
                    if c in body_set:
                        return c
                for c in non_leg:
                    if c in chain_set:
                        return c
                return non_leg[0]
        return rb

    def _discover_carry(self):
        checks = self.plan.data.get("checks") or {}
        candidates = [
            (checks.get("carry") or {}).get("bone"),
            (self.plan.data.get("carry") or {}).get("bone") if isinstance(self.plan.data.get("carry"), dict) else None,
            self.plan.sockets.get("carry"),
            "carry",
            self.head_bone,
        ]
        for c in candidates:
            if c and c in self.piv:
                return c
        return self.trunk_bone

    def _discover_tail(self):
        chain = self.plan.data.get("chain") or []
        from_chain = [b for b in chain if b.startswith("tail") and b in self.piv]
        if from_chain:
            return tuple(from_chain)
        tails = [b["name"] for b in self.bones if b["name"].startswith("tail")]
        # Sort by depth in bone tree so parent always precedes child
        tails.sort(key=lambda b: len(self.chain(b)))
        return tuple(tails)

    def _discover_tail_tip(self):
        if not self.tail_chain:
            return None
        last = self.tail_chain[-1]
        piv = self.piv[last]
        if len(self.tail_chain) >= 2:
            prev_piv = self.piv[self.tail_chain[-2]]
            d = vsub(piv, prev_piv)
            out_dir = unit(d) if vlen(d) > 1e-6 else [0.0, 0.0, 1.0]
            fallback_len = max(2.0, vlen(d))
        else:
            out_dir = [0.0, 0.0, 1.0]
            fallback_len = 4.0
        cubes = self.by_name[last].get("cubes", [])
        if cubes:
            best_s = 0.0
            for c in cubes:
                (ox, oy, oz), (sx, sy, sz) = c["origin"], c["size"]
                for k in range(8):
                    pt = world_point(c, ox + (k >> 2 & 1) * sx, oy + (k >> 1 & 1) * sy, oz + (k & 1) * sz)
                    s = sum((pt[i] - piv[i]) * out_dir[i] for i in range(3))
                    if s > best_s:
                        best_s = s
            if best_s > 0.25:
                return vadd(piv, [c * best_s for c in out_dir])
        return vadd(piv, [c * fallback_len for c in out_dir])

    def _discover_legs(self):
        for tag, raw_chain in self.plan.legs.items():
            names = tuple(b for b in raw_chain if b in self.piv)
            if len(names) < 2:
                continue
            pivots = [list(self.piv[b]) for b in names]
            vecs = [vsub(pivots[i + 1], pivots[i]) for i in range(len(names) - 1)]
            lengths = [vlen(v) for v in vecs]
            par = self.parent[names[0]] or self.trunk_bone
            side = 1 if tag.startswith("l") else (-1 if tag.startswith("r") else (1 if pivots[0][0] >= 0.0 else -1))
            pair = int(tag[1:]) if len(tag) > 1 and tag[1:].isdigit() else 1

            def _perp_pole(p_a, p_b, p_c, default):
                d = vsub(p_c, p_a)
                dn = unit(d)
                v = vsub(p_b, p_a)
                proj = sum(x * y for x, y in zip(v, dn))
                perp = [v[i] - proj * dn[i] for i in range(3)]
                return unit(perp) if vlen(perp) > 0.05 else unit(default)

            info = {
                "tag": tag,
                "names": names,
                "parent": par,
                "pivots": pivots,
                "vecs": vecs,
                "lengths": lengths,
                "home": list(pivots[-1]),
                "side": side,
                "pair": pair,
                "kind": f"{len(names)}_bone",
                "pole": unit([side * 0.2, 0.0, 1.0 if pair == 1 else -1.0]),
                "pole2": unit([side * 0.2, 0.0, -1.0 if pair == 1 else 1.0]),
                "rest_hock": 0.0,
            }
            if len(names) == 3:
                info["kind"] = "two_segment"
                info["pole"] = _perp_pole(pivots[0], pivots[1], pivots[2], [side * 0.25, 0.0, 1.0 if pair == 1 else -1.0])
            elif len(names) >= 4:
                p1 = _perp_pole(pivots[0], pivots[1], pivots[2], [side * 0.22, 0.0, 1.0 if pair == 1 else -1.0])
                p2 = _perp_pole(pivots[1], pivots[2], pivots[3], [side * 0.22, 0.0, -1.0 if pair == 1 else 1.0])
                info["pole"] = p1
                info["pole2"] = p2
                if p1[2] < 0.0:
                    info["kind"] = "digitigrade"
                    v_meta = vecs[2]
                    info["rest_hock"] = math.degrees(math.atan2(-v_meta[2], max(0.01, -v_meta[1])))
                else:
                    info["kind"] = "ungulate_fore"

            self.legs[tag] = info
            self.seg[tag] = names
            self.home[tag] = self.local({}, names[-1])
            self.trunk[tag] = par

    def resolve_leg(self, tag):
        """Resolve canonical leg key (l1/r1/l2/r2/...) or friendly quadruped alias (fl/fr/bl/br/hl/hr)."""
        if tag in self.legs:
            return self.legs._key(tag)
        raise KeyError(f"{self.name}: unknown leg '{tag}' (available: {list(self.legs)})")

    # --- Forward kinematics & stage transforms ---
    def chain(self, bone):
        c = self._chains.get(bone)
        if c is None:
            c, b = [], bone
            while b:
                c.append(b)
                b = self.parent[b]
            c.reverse()
            self._chains[bone] = c
        return c

    def fk(self, pose, bone):
        """(pivot_position, orientation_matrix) of bone in the animal's local frame."""
        R, P, prev = IDENT, [0.0, 0.0, 0.0], [0.0, 0.0, 0.0]
        for b in self.chain(bone):
            piv = self.piv[b]
            tf = pose.get(b)
            d = vsub(piv, prev)
            if tf and "position" in tf:
                d = vadd(d, tf["position"])
            P = vadd(P, mat_vec(R, d))
            rr = self.rest_rot[b]
            ar = tf.get("rotation") if tf else None
            if ar is not None:
                tot = [rr[0] + ar[0], rr[1] + ar[1], rr[2] + ar[2]]
            else:
                tot = rr
            if abs(tot[0]) > 1e-9 or abs(tot[1]) > 1e-9 or abs(tot[2]) > 1e-9:
                R = mat_mul(R, euler(tot))
            prev = piv
        return P, R

    def local(self, pose, bone, q=None):
        """Point q (rest model coords; None = bone's pivot) in the animal's local frame."""
        P, R = self.fk(pose, bone)
        return P if q is None else vadd(P, mat_vec(R, vsub(q, self.piv[bone])))

    def to_stage(self, place, p):
        return mk.stage_to_world(place[:2], place[2], p, self.size, self.da)

    def to_local(self, place, q):
        return mk.world_to_stage(place[:2], place[2], q, self.size, self.da)

    def point(self, pose, place, bone, q=None):
        """Point q of bone (None = its pivot) in stage coordinates."""
        return self.to_stage(place, self.local(pose, bone, q))

    def way(self, pose, place, bone, v):
        """Stage-space direction of bone-local direction v (e.g. [0, 0, -1] forward, [0, 1, 0] up)."""
        o = self.to_stage(place, [0.0, 0.0, 0.0])
        w = vsub(self.to_stage(place, mat_vec(self.fk(pose, bone)[1], v)), o)
        return [c / self.size for c in w]

    def facing(self, place):
        """3x3 stage orientation matrix for an animal standing at place = (x, z, yaw)."""
        o = self.to_stage(place, [0.0, 0.0, 0.0])
        cols = [
            [c / self.size for c in vsub(self.to_stage(place, v), o)]
            for v in ([1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0])
        ]
        return [[cols[j][i] for j in range(3)] for i in range(3)]

    def turned(self, pose, place, bone):
        """3x3 stage orientation matrix of bone."""
        return mat_mul(self.facing(place), self.fk(pose, bone)[1])

    def turn_to(self, pose, place, bone, m):
        """Set bone's local rotation so its stage orientation matches 3x3 matrix m, whatever carries it."""
        par = self.parent[bone]
        P = mat_mul(self.facing(place), self.fk(pose, par)[1]) if par else self.facing(place)
        r = list(rot(mat_mul(transpose(P), m)))
        rr = self.rest_rot[bone]
        r = [r[i] - rr[i] for i in range(3)]
        pose.setdefault(bone, {})["rotation"] = nearest_turn(r, pose.get(bone, {}).get("rotation", [0.0, 0.0, 0.0]))

    def boxes(self, pose, place):
        """Posed boxes of the model in stage coordinates: [(bone, [8 stage corners], face_colours), ...]."""
        tup = {
            b: (
                tuple(c.get("rotation", REST["rotation"])),
                tuple(c.get("position", REST["position"])),
                tuple(c.get("scale", REST["scale"])),
            )
            for b, c in pose.items()
            if b in self.model.by
        }
        d, left = mk.stage_vectors(place[2])
        return [
            (bn, [cc.place_point(place[:2], d, left, self.size, self.da, p) for p in cs], col)
            for bn, cs, col in self.model.posed(tup)
        ]

    def low(self, pose, place, only=None, skip=()):
        """Lowest point of the posed body (stage Y px, bone_name)."""
        return min(
            (min(p[1] for p in cs), bn)
            for bn, cs, _ in self.boxes(pose, place)
            if (only is None or bn in only) and not any(bn.startswith(s) for s in skip)
        )

    def settle(self, pose, place, sink=0.3, skip=()):
        """Vertical shift (model px) needed so the lowest point rests sink px into the ground."""
        return -(self.low(pose, place, skip=skip)[0] + sink) / self.size

    def drop(self, pose, place, sink=0.4, only=None):
        """Shift trunk vertically so its body bones rest on the ground (sink px into grass)."""
        only = only or self.body_bones
        add(pose, self.trunk_bone, position=[0.0, -(self.low(pose, place, only=only)[0] + sink) / self.size, 0.0])

    # --- Body-language constraints ---
    def aim(self, pose, place, bone, way, to, w=1.0):
        """Turn bone by the shortest arc so its local direction way points along stage direction to (weight w)."""
        if w <= 0.0:
            return
        m = self.turned(pose, place, bone)
        fr, tgt = unit(mat_vec(m, way)), unit(to)
        if vlen(fr) < 1e-9 or vlen(tgt) < 1e-9:
            return
        ax = cross(fr, tgt)
        k = vlen(ax)
        dot = clamp(sum(p * q for p, q in zip(fr, tgt)), -1.0, 1.0)
        if k > 1e-6:
            an = math.atan2(k, dot) * w
            dm = qmat(qexp([c / k * (an * 0.5) for c in ax]))
            self.turn_to(pose, place, bone, mat_mul(dm, m))
        elif dot < 0.0:
            pick = [0.0, 1.0, 0.0] if abs(fr[1]) < 0.9 else [1.0, 0.0, 0.0]
            orth = unit(cross(fr, pick))
            dm = qmat(qexp([c * (math.pi * 0.5 * w) for c in orth]))
            self.turn_to(pose, place, bone, mat_mul(dm, m))

    def look_at(self, pose, place, target, bone=None, w=1.0, up=(0.0, 1.0, 0.0), forward=(0.0, 0.0, -1.0)):
        """Aim head (or named bone) at a 3D stage target using true world-space matrices regardless of spine/neck twist."""
        bone = bone or self.head_bone
        if not bone or w <= 0.0:
            return
        origin = self.point(pose, place, bone)
        to = vsub(target, origin)
        if vlen(to) < 1e-6:
            return
        if up is None:
            self.aim(pose, place, bone, forward, to, w=w)
            return
        # Build orthonormal target basis where local -Z points along `to` and local +Y aligns with `up`
        fwd = unit(to)
        b_col = [-c for c in fwd]
        u = unit(up)
        dot = sum(x * y for x, y in zip(u, b_col))
        u_orth = [x - dot * y for x, y in zip(u, b_col)]
        if vlen(u_orth) < 1e-5:
            # Looking straight up or down: keep current bone up projected orthogonal to look direction
            cur_u = self.way(pose, place, bone, [0.0, 1.0, 0.0])
            dot2 = sum(x * y for x, y in zip(cur_u, b_col))
            u_orth = [x - dot2 * y for x, y in zip(cur_u, b_col)]
            if vlen(u_orth) < 1e-5:
                u_orth = cross(b_col, [1.0, 0.0, 0.0])
        u_col = unit(u_orth)
        x_col = cross(u_col, b_col)
        want = [[x_col[i], u_col[i], b_col[i]] for i in range(3)]
        if w < 1.0:
            cur = self.turned(pose, place, bone)
            want = qmat(slerp(quat(cur), quat(want), w))
        self.turn_to(pose, place, bone, want)

    def head_world(self, pose, place, rot_deg, bone=None, stage=False):
        """Set head (or named bone) to exact world-space orientation rot_deg [pitch, yaw, roll]
        regardless of body/chest/neck twist. stage=False uses the animal's heading frame; stage=True uses stage axes."""
        bone = bone or self.head_bone
        if not bone:
            return
        want = euler(rot_deg)
        if not stage:
            want = mat_mul(self.facing(place), want)
        self.turn_to(pose, place, bone, want)

    def put(self, pose, place, bone, q, at):
        """Shift trunk_bone so point q of bone (None = its pivot) lands exactly on stage point at."""
        d = vsub(self.to_local(place, at), self.local(pose, bone, q))
        par = self.parent.get(self.trunk_bone)
        if par is not None:
            _, Rp = self.fk(pose, par)
            d = mat_vec(transpose(Rp), d)
        add(pose, self.trunk_bone, position=d)

    def pin_jaw(self, pose, place, at, q=None, bone=None):
        """Pin the animal's carry/jaw point to stage point at and hang the body from it (held bites never slide)."""
        target_bone = bone or self.carry_bone
        self.put(pose, place, target_bone, q, at)
        return vlen(vsub(at, self.point(pose, place, target_bone, q)))

    def rope(self, pose, place, floor=1.6, side=(0.0, 0.0, 0.0), bones=None, tip=None):
        """Ground-conforming tail for any animal's tail chain: segments that dip below floor lift smoothly onto it."""
        names = list(bones) if bones is not None else list(self.tail_chain)
        if not names:
            return
        if isinstance(floor, (int, float)):
            floors = [float(floor)] * len(names)
        else:
            floors = [float(x) for x in floor]
            if len(floors) < len(names):
                floors.extend([floors[-1]] * (len(names) - len(floors)))
        end_tip = list(tip) if tip is not None else (list(self.tail_tip_local) if self.tail_tip_local is not None else None)
        was = [self.turned(pose, place, b) for b in names]
        last_idx = len(names) - 1
        for i, b in enumerate(names):
            self.turn_to(pose, place, b, was[i])
            a = self.point(pose, place, b)
            if i < last_idx:
                e = self.point(pose, place, names[i + 1])
            elif end_tip is not None:
                e = self.point(pose, place, b, end_tip)
            else:
                e = vadd(a, [c * 3.0 * self.size for c in self.way(pose, place, b, [0.0, 0.0, 1.0])])
            if e[1] >= floors[i]:
                continue
            v = vsub(e, a)
            n = vlen(v)
            if n < 1e-6:
                continue
            rise = math.asin(clamp((floors[i] - a[1]) / n, -1.0, 1.0))
            w = clamp((rise - math.asin(clamp(v[1] / n, -1.0, 1.0))) / 0.7)
            h = [v[0] / n + side[0] * w, v[2] / n + side[2] * w]
            m = math.hypot(*h)
            if m < 1e-6:
                h = [side[0] if abs(side[0]) > 1e-6 else 0.0, side[2] if abs(side[2]) > 1e-6 else 1.0]
                m = math.hypot(*h) or 1.0
            to = [h[0] / m * math.cos(rise), math.sin(rise), h[1] / m * math.cos(rise)]
            fr = [c / n for c in v]
            ax = cross(fr, to)
            k = vlen(ax)
            dot = clamp(sum(p * q for p, q in zip(fr, to)), -1.0, 1.0)
            if k > 1e-6:
                an = math.atan2(k, dot)
                self.turn_to(pose, place, b, mat_mul(qmat(qexp([c / k * (an * 0.5) for c in ax])), was[i]))
            elif dot < 0.0:
                self.turn_to(pose, place, b, mat_mul(_aim_mat(fr, to), was[i]))

    def reach(self, pose, place, bone, q, target, dofs, rounds=12, aim_at=None):
        """Damped least-squares Jacobian IK turning dofs [(bone, chan, axis, ease, limit), ...]
        so point q of bone meets stage target. Returns residual miss (stage px)."""
        base = [pose.setdefault(b, {}).setdefault(ch, [0.0, 0.0, 0.0])[ax] for b, ch, ax, _, _ in dofs]
        x = [0.0] * len(dofs)

        def put():
            for (b, ch, ax, _, _), b0, v in zip(dofs, base, x):
                pose[b][ch][ax] = b0 + v

        def err():
            e = vsub(target, self.point(pose, place, bone, q))
            if aim_at:
                w = self.way(pose, place, bone, aim_at[0])
                e = e + [aim_at[2] * (a - b) for a, b in zip(aim_at[1], w)]
            return e

        for _ in range(rounds):
            put()
            e0 = err()
            if vlen(e0[:3]) < 0.015 and not aim_at:
                break
            J = []
            for i, d in enumerate(dofs):
                x[i] += 0.05
                put()
                J.append([(a - b) / 0.05 * d[3] for a, b in zip(e0, err())])
                x[i] -= 0.05
            m = len(e0)
            lam = max(1e-4, 0.003 * min(1.0, vlen(e0[:3])))
            A = [[sum(j[r] * j[c] for j in J) + (lam if r == c else 0.0) for c in range(m)] for r in range(m)]
            y = solve(A, e0)
            for i, d in enumerate(dofs):
                step = d[3] * sum(J[i][r] * y[r] for r in range(m))
                x[i] = clamp(x[i] + clamp(step, -14.0, 14.0), -d[4], d[4])
        put()
        return vlen(vsub(target, self.point(pose, place, bone, q)))

    def _level_foot(self, pose, seg, level, toe, yaw, clamp_deg=90.0):
        if level <= 0.0 or len(seg) < 2:
            return
        _, Rp = self.fk(pose, seg[-2])
        b_foot = seg[-1]
        rr = self.rest_rot[b_foot]
        old = pose.get(b_foot, {}).get("rotation", [0.0, 0.0, 0.0])
        old_tot = [old[i] + rr[i] for i in range(3)]
        flat = mat_mul(transpose(Rp), euler([-toe, yaw, 0.0]))
        if clamp_deg is not None:
            qf = quat(flat)
            an = 2.0 * vlen(qlog(qf))
            qf = slerp((1.0, 0.0, 0.0, 0.0), qf, min(1.0, math.radians(clamp_deg) / max(1e-6, an)))
            r_tot = list(rot(qmat(slerp(quat(euler(old_tot)), qf, level))))
        else:
            r_flat = list(rot(flat))
            r_tot = mixv(old_tot, nearest_turn(r_flat, old_tot), level)
        r_anim = [r_tot[i] - rr[i] for i in range(3)]
        pose[b_foot] = {"rotation": nearest_turn(r_anim, old)}

    def steer(self, pose, place, tag, at, level=0.0, toe=0.0, yaw=0.0, blend=1.0, rounds=9):
        """Anti-flip incremental foot solver starting from the current pose (works on any 2/3/4-bone leg).
        Keeps the leg's existing bend direction so knees never snap between frames. Returns miss (stage px)."""
        key = self.resolve_leg(tag)
        info = self.legs[key]
        seg = info["names"]
        old = {b: list(pose.get(b, {}).get("rotation", [0.0, 0.0, 0.0])) for b in seg}
        want = mixv(self.point(pose, place, seg[-1]), at, blend) if blend < 1.0 else list(at)
        dofs = [
            (seg[0], "rotation", 0, 1.0, 120.0),
            (seg[0], "rotation", 1, 0.25, 60.0),
            (seg[0], "rotation", 2, 0.45, 70.0),
        ]
        dofs += [(b, "rotation", 0, 1.0, 120.0) for b in seg[1:-1]]
        if len(seg) == 2:
            dofs = [
                (seg[0], "rotation", 0, 1.0, 120.0),
                (seg[0], "rotation", 1, 0.35, 70.0),
                (seg[0], "rotation", 2, 0.75, 100.0),
            ]
        short = self.reach(pose, place, seg[-1], None, want, dofs, rounds=rounds)
        # If a nearly-straight limb stalled in a singular rest line, give a tiny bend along its anatomical pole and finish
        if short > 0.12 and len(seg) >= 3:
            bend_sign = -1.0 if info["pole"][2] >= 0.0 else 1.0
            add(pose, seg[1], rotation=[bend_sign * 4.0, 0.0, 0.0])
            short = self.reach(pose, place, seg[-1], None, want, dofs, rounds=rounds)
        for b in seg[:-1]:
            if b in pose and "rotation" in pose[b]:
                pose[b]["rotation"] = nearest_turn(pose[b]["rotation"], old[b])
        if level > 0.0:
            self._level_foot(pose, seg, level, toe, yaw, clamp_deg=90.0)
        return short

    def leg(self, pose, place, tag, at=None, level=0.0, toe=0.0, yaw=0.0, fk=None, blend=1.0, tip=None,
            pole=None, hock=None, upper=None):
        """Species-neutral analytical + Jacobian-refined foot solver for 2-, 3-, and 4-bone legs.

        Solves in the leg's parent trunk bone frame (so knees bend right even when the body rolls),
        using motion_kit.two_bone / digitigrade_leg + steer refinement when needed.
        Returns residual foot miss (stage px) when at is given with blend >= 1.
        """
        key = self.resolve_leg(tag)
        info = self.legs[key]
        seg = info["names"]
        n = len(seg)
        old = {b: list(pose.get(b, {}).get("rotation", [0.0, 0.0, 0.0])) for b in seg}

        free = None
        if fk is not None:
            free = {
                b: list(r) if isinstance(r, (list, tuple)) else [float(r), 0.0, 0.0]
                for b, r in zip(seg, fk)
            }

        got = None
        if at is not None and blend > 0.0:
            P_tr, R_tr = self.fk(pose, info["parent"])
            want = vadd(self.piv[info["parent"]], mat_vec(transpose(R_tr), vsub(self.to_local(place, at), P_tr)))
            p0 = info["pivots"][0]
            vecs, lens = info["vecs"], info["lengths"]

            if n == 2:
                r0 = list(rot(_aim_mat(vecs[0], vsub(want, p0))))
                got = {seg[0]: r0, seg[1]: [0.0, 0.0, 0.0]}
            elif n == 3:
                use_pole = pole if pole is not None else info["pole"]
                j1, end, _ = mk.two_bone(p0, lens[0], lens[1], want, use_pole, reach=0.992)
                r0 = list(rot(_aim_mat(vecs[0], vsub(j1, p0))))
                m0 = euler(r0)
                r1 = list(rot(_aim_mat(vecs[1], mat_vec(transpose(m0), vsub(end, j1)))))
                got = {seg[0]: r0, seg[1]: r1, seg[2]: [0.0, 0.0, 0.0]}
            else:
                # 4-bone leg: digitigrade hind (knee forward -Z, hock back +Z) or ungulate fore (elbow back +Z, carpus forward -Z)
                if info["kind"] == "digitigrade":
                    use_pole = pole if pole is not None else info["pole"]
                    use_hock = info["rest_hock"] if hock is None else float(hock)
                    pts, _ = mk.digitigrade_leg(
                        p0, (lens[0], lens[1], lens[2]), want,
                        pole=use_pole, hock_deg=use_hock, reach=0.992,
                    )
                    _, j1, j2, end = pts
                    r0 = list(rot(_aim_mat(vecs[0], vsub(j1, p0))))
                    m0 = euler(r0)
                    r1 = list(rot(_aim_mat(vecs[1], mat_vec(transpose(m0), vsub(j2, j1)))))
                    m1 = mat_mul(m0, euler(r1))
                    r2 = list(rot(_aim_mat(vecs[2], mat_vec(transpose(m1), vsub(end, j2)))))
                    got = {seg[0]: r0, seg[1]: r1, seg[2]: r2, seg[3]: [0.0, 0.0, 0.0]}
                else:
                    use_pole2 = pole if pole is not None else info["pole2"]
                    p3 = info["pivots"][3]

                    def _solve_u(u_rx):
                        m0 = euler([u_rx, 0.0, 0.0])
                        p1_r = vadd(p0, mat_vec(m0, vecs[0]))
                        j2, end, _ = mk.two_bone(p1_r, lens[1], lens[2], want, use_pole2, reach=0.994)
                        r1 = list(rot(_aim_mat(vecs[1], mat_vec(transpose(m0), vsub(j2, p1_r)))))
                        m1 = mat_mul(m0, euler(r1))
                        r2 = list(rot(_aim_mat(vecs[2], mat_vec(transpose(m1), vsub(end, j2)))))
                        return ([u_rx, 0.0, 0.0], r1, r2), math.dist(end, want)

                    if upper is not None:
                        u0 = float(upper)
                    else:
                        dz_shift = (want[2] - p0[2]) - (p3[2] - p0[2])
                        dy_lift = max(0.0, want[1] - p3[1])
                        u0 = clamp(dz_shift * 2.4 - dy_lift * 1.4, -35.0, 35.0)
                    (r0, r1, r2), miss = _solve_u(u0)
                    if upper is None and miss > 0.04:
                        step = 4.0 if _solve_u(clamp(u0 + 1.0, -75.0, 75.0))[1] < miss else -4.0
                        while abs(step) > 0.2 and miss > 0.04:
                            cand = clamp(u0 + step, -75.0, 75.0)
                            res, k = _solve_u(cand)
                            if k < miss - 1e-6:
                                u0, (r0, r1, r2), miss = cand, res, k
                            else:
                                step *= 0.4
                    got = {seg[0]: r0, seg[1]: r1, seg[2]: r2, seg[3]: [0.0, 0.0, 0.0]}

            if tip is not None:
                got[seg[-1]] = list(tip)
            else:
                got = {b: [got[b][i] - self.rest_rot[b][i] for i in range(3)] for b in seg}
                # (tip is already in animation degrees when explicitly supplied)
            if tip is not None:
                for b in seg[:-1]:
                    got[b] = [got[b][i] - self.rest_rot[b][i] for i in range(3)]

        if got is None:
            if free is None:
                return 0.0
            chosen = free
        elif free is None or blend >= 1.0:
            chosen = got
        else:
            chosen = {b: mixv(free[b], nearest_turn(got[b], free[b]), blend) for b in seg}

        for b in seg:
            pose[b] = {"rotation": list(chosen[b])}

        # Refine analytically seeded leg with damped Jacobian IK if within reach and residual > 0.04 px
        if at is not None and blend >= 1.0 and n >= 3:
            res_miss = vlen(vsub(at, self.point(pose, place, seg[-1])))
            max_reach = sum(info["lengths"]) * self.size
            dist_from_root = vlen(vsub(at, self.point(pose, place, seg[0])))
            if res_miss > 0.04 and dist_from_root < max_reach * 0.995:
                self.steer(pose, place, key, at, level=0.0, rounds=8)

        if level > 0.0:
            self._level_foot(pose, seg, level, toe, yaw, clamp_deg=None)

        for b in seg:
            pose[b]["rotation"] = nearest_turn(pose[b]["rotation"], old[b])

        return math.dist(self.point(pose, place, seg[-1]), at) if (at is not None and blend >= 1.0) else 0.0


# --- Stage-space Feet & path helpers ----------------------------------------------------------------------------------
def stage_line(path, t):
    """Sample path(t) the way the game interpolates a 20 Hz stage note (linear between game ticks)."""
    k = math.floor(t * 20.0 + 1e-6)
    a, b, f = path(k / 20.0), path((k + 1) / 20.0), t * 20.0 - k
    return [x + (y - x) * f for x, y in zip(a, b)]


class Feet:
    """Declarative stage-space foot scheduler: {leg_tag: [(from, to, kind, ...), ...]}.
    kind:
      "ground", (x, y, z), {toe, yaw, lift, fold}
      "hide", bone, q, {level, tip, sole}
      "free"
    """

    def __init__(self, actor, script):
        self.a = actor
        self.s = {actor.resolve_leg(k): v for k, v in script.items()}

    def spot(self, tag, st, other):
        if st[2] == "ground":
            x, y, z = st[3]
            return [x, self.a.home[tag][1] * self.a.size + y, z], 1.0, (st[4] if len(st) > 4 else {})
        if st[2] == "hide":
            o = st[5] if len(st) > 5 else {}
            actor, pose, place = other
            return actor.point(pose, place, st[3], st[4]), o.get("level", 0.0), o
        return None, 0.0, {}

    def down(self, t, tag):
        tag = self.a.resolve_leg(tag)
        rows, i = self.s[tag], 0
        while i + 1 < len(rows) and t >= rows[i + 1][0]:
            i += 1
        a = float(rows[i][2] == "ground")
        if t <= rows[i][1] or i + 1 >= len(rows):
            return a
        b = float(rows[i + 1][2] == "ground")
        return a + (b - a) * mk.ease(clamp((t - rows[i][1]) / max(1e-6, rows[i + 1][0] - rows[i][1])))

    def palm(self, pose, place, tag, st, other, w):
        o = st[5] if st[2] == "hide" and len(st) > 5 else {}
        if "sole" not in o or w <= 0.0:
            return
        actor, p2, pl2 = other
        up = unit(mat_vec(actor.turned(p2, pl2, st[3]), o["sole"]))
        seg = self.a.seg[tag]
        to = vsub(self.a.point(pose, place, seg[-1]), self.a.point(pose, place, seg[-2]))
        k = sum(a * b for a, b in zip(to, up))
        to = unit([a - k * b for a, b in zip(to, up)])
        b = [-c for c in to]
        x = cross(up, b)
        want = [[x[i], up[i], b[i]] for i in range(3)]
        par = mat_mul(self.a.facing(place), self.a.fk(pose, seg[-2])[1])
        q = quat(mat_mul(transpose(par), want))
        an = 2.0 * vlen(qlog(q))
        q = slerp((1.0, 0.0, 0.0, 0.0), q, min(1.0, math.radians(70.0) / max(1e-6, an)))
        old = pose.get(seg[-1], {}).get("rotation", [0.0, 0.0, 0.0])
        pose[seg[-1]] = {"rotation": nearest_turn(list(rot(qmat(slerp(quat(euler(old)), q, w)))), old)}

    def put(self, t, pose, place, other=None, notes=None):
        for tag, rows in self.s.items():
            i = 0
            while i + 1 < len(rows) and t >= rows[i + 1][0]:
                i += 1
            here, nxt, w = rows[i], None, 0.0
            if t > here[1] and i + 1 < len(rows):
                nxt = rows[i + 1]
                w = clamp((t - here[1]) / max(1e-6, nxt[0] - here[1]))
            p, lv, o = self.spot(tag, here, other)
            if nxt is None:
                if p is not None:
                    miss = self.a.steer(pose, place, tag, p, lv, o.get("toe", 0.0), o.get("yaw", 0.0))
                    if notes is not None and miss > 0.6:
                        notes.append((round(t, 3), tag, round(miss, 1)))
                self.palm(pose, place, tag, here, other, 1.0)
                continue
            e = mk.ease(w)
            q, lv2, o2 = self.spot(tag, nxt, other)
            if p is None and q is None:
                continue
            toe = o.get("toe", 0.0) + (o2.get("toe", 0.0) - o.get("toe", 0.0)) * e
            yaw = o.get("yaw", 0.0) + (o2.get("yaw", 0.0) - o.get("yaw", 0.0)) * e
            if p is None or q is None:
                k = e if p is None else 1.0 - e
                tgt = q if p is None else p
                lv_use = (lv2 if p is None else lv) * clamp(2.0 * k - 1.0)
                self.a.steer(pose, place, tag, tgt, lv_use, toe, yaw, blend=k)
            else:
                at = mixv(p, q, e)
                lift = o2.get("lift", 0.0)
                at[1] += lift * math.sin(math.pi * w)
                fold = o2.get("fold", 6.0 * lift) * math.sin(math.pi * clamp(1.5 * w)) if w < 0.667 else 0.0
                self.a.steer(pose, place, tag, at, lv + (lv2 - lv) * e, toe - fold, yaw)
            self.palm(pose, place, tag, here, other, 1.0 - e)
            self.palm(pose, place, tag, nxt, other, e)


# --- World-pinned detached parts (shed wings, dropped prey, torn chunks) ---------------------------------------------
def _as_mat3(m):
    """Accept a 3x3 rotation matrix or an [rx, ry, rz] Euler triplet (degrees) and return a 3x3 matrix."""
    if m is None:
        return None
    if isinstance(m[0], (int, float)):
        return euler(m)
    return [[float(c) for c in row] for row in m]


def detach_bone(actor, pose, place, bone, world_pos, world_mat=None, prev_rot=None):
    """Counter-transform bone's local position and rotation relative to its moving parent so its pivot stays pinned
    at stage-space `world_pos` and (optionally) stage-space orientation `world_mat` (3x3 matrix or Euler deg).

    Works for any bone in the hierarchy (including nonzero rest rotations, actor.size != 1, or actor.da != 0).
    Modifies `pose[bone]` in place and returns `pose[bone]`.
    """
    local_pos = actor.to_local(place, world_pos)
    par = actor.parent[bone]
    if par is not None:
        P_par, R_par = actor.fk(pose, par)
        piv_par = actor.piv[par]
    else:
        P_par, R_par = [0.0, 0.0, 0.0], IDENT
        piv_par = [0.0, 0.0, 0.0]

    # actor.fk places bone pivot at: P_par + R_par * ((piv[bone] - piv_par) + pos_anim)
    rel_local = mat_vec(transpose(R_par), vsub(local_pos, P_par))
    rest_offset = vsub(actor.piv[bone], piv_par)
    pos_anim = vsub(rel_local, rest_offset)

    entry = pose.setdefault(bone, {})
    entry["position"] = [float(c) for c in pos_anim]

    if world_mat is not None:
        m = _as_mat3(world_mat)
        P_stage = mat_mul(actor.facing(place), R_par) if par is not None else actor.facing(place)
        r_tot = list(rot(mat_mul(transpose(P_stage), m)))
        rr = actor.rest_rot[bone]
        ref_anim = prev_rot if prev_rot is not None else entry.get("rotation", [0.0, 0.0, 0.0])
        ref_tot = [ref_anim[i] + rr[i] for i in range(3)]
        tot = nearest_turn(r_tot, ref_tot)
        entry["rotation"] = [tot[i] - rr[i] for i in range(3)]

    return entry


class DetachedPart:
    """Stateful world-pinned bone detachment with optional ballistic gravity drop and landing orientation settle.

    - For t < detach_t: does nothing (part stays naturally attached to its parent bone).
    - At t == detach_t (or explicit capture(pose, place)): records exact stage-space pivot `p0` and matrix `R0`.
    - For t >= detach_t: pins the bone in stage space (drift < 0.001 px) even as the actor walks, turns, or shakes;
      if `land_y` is given and `fall_s > 0`, drops along `fall(t, detach_t, p0[1], init_vy, detach_t + fall_s, land_y)`
      and optionally slerps orientation toward `rest_mat` as it settles.
    """

    def __init__(self, actor, bone, detach_t, land_y=None, fall_s=0.0, init_vy=0.0, rest_mat=None):
        self.actor = actor
        self.bone = bone
        self.detach_t = float(detach_t)
        self.land_y = None if land_y is None else float(land_y)
        self.fall_s = float(fall_s)
        self.init_vy = float(init_vy)
        self.rest_mat = _as_mat3(rest_mat)
        self.p0 = None
        self.R0 = None
        self._last_rot = None

    def reset(self):
        """Clear captured detachment world transform so this DetachedPart can be reused cleanly."""
        self.p0 = None
        self.R0 = None
        self._last_rot = None
        return self

    def capture(self, pose, place):
        """Record the bone's exact stage-space pivot position `p0` and orientation matrix `R0`."""
        self.p0 = [float(c) for c in self.actor.point(pose, place, self.bone)]
        self.R0 = [[float(c) for c in row] for row in self.actor.turned(pose, place, self.bone)]
        self._last_rot = list(pose.get(self.bone, {}).get("rotation", [0.0, 0.0, 0.0]))
        return self.p0, self.R0

    def state_at(self, t):
        """Return `(world_pos, world_mat)` for time `t >= detach_t` (requires capture() first)."""
        if self.p0 is None or self.R0 is None:
            raise RuntimeError(f"DetachedPart({self.bone!r}) has not captured its detachment transform yet")
        pos = list(self.p0)
        mat = self.R0
        if self.land_y is not None and self.fall_s > 0.0:
            pos[1] = fall(t, self.detach_t, self.p0[1], self.init_vy, self.detach_t + self.fall_s, self.land_y)
        if self.rest_mat is not None and self.fall_s > 0.0:
            w = ss(self.detach_t, self.detach_t + self.fall_s, t)
            mat = qmat(slerp(quat(self.R0), quat(self.rest_mat), w))
        return pos, mat

    def apply(self, pose, place, t):
        """Apply world-pinning (and optional gravity fall) at time `t`. Returns True once detached, else False."""
        if t < self.detach_t - 1e-9:
            return False
        if self.p0 is None:
            self.capture(pose, place)
        world_pos, world_mat = self.state_at(t)
        detach_bone(self.actor, pose, place, self.bone, world_pos, world_mat, prev_rot=self._last_rot)
        self._last_rot = list(pose[self.bone]["rotation"])
        return True


def detach_at(actor, bone, detach_t, land_y=None, fall_s=0.0, init_vy=0.0, rest_mat=None):
    """Convenience constructor returning a `DetachedPart` for `bone` detaching at `detach_t`."""
    return DetachedPart(actor, bone, detach_t, land_y=land_y, fall_s=fall_s, init_vy=init_vy, rest_mat=rest_mat)


# --- 4. Unified Scoring -----------------------------------------------------------------------------------------------
class StageScore:
    """3D stage-space motion score: trunk moves smoothly through keys in stage space (track + quaternion turns),
    every other joint follows its own quaternion/vector spline with optional per-bone lag, and bake() outputs
    a thinned GeckoLib clip with a stage_note timeline."""

    def __init__(self, actor, keys, path, lag=None, anchor=None, detached=None):
        self.a = actor
        self.path = path if callable(path) else track(path)
        self.lag = dict(lag or {})
        self.tb = actor.trunk_bone
        self.anchor = anchor or self.tb
        self.detached = list(detached or [])
        self.pos = track({t: actor.point(p, pl, self.anchor) for t, (p, pl) in keys.items()})
        self.turn = turns({t: actor.turned(p, pl, self.tb) for t, (p, pl) in keys.items()})
        bones = {b for p, _ in keys.values() for b in p}
        self.rot = {}
        self.off = {}
        self.scl = {}
        for b in bones:
            if b == self.tb or b == actor.root_bone:
                continue
            rs = {t: p.get(b, {}).get("rotation", [0.0, 0.0, 0.0]) for t, (p, _) in keys.items()}
            if any(any(abs(v) > 1e-6 for v in r) for r in rs.values()):
                self.rot[b] = turns({t: euler(r) for t, r in rs.items()})
            os_ = {t: p.get(b, {}).get("position", [0.0, 0.0, 0.0]) for t, (p, _) in keys.items()}
            if any(any(abs(v) > 1e-6 for v in r) for r in os_.values()):
                self.off[b] = track(os_)
            sc_ = {t: p.get(b, {}).get("scale", [1.0, 1.0, 1.0]) for t, (p, _) in keys.items()}
            if any(any(abs(v - 1.0) > 1e-6 for v in r) for r in sc_.values()):
                self.scl[b] = track(sc_)
        self.late = {b: max([v for k, v in self.lag.items() if b.startswith(k)] or [0.0]) for b in bones}

    def place(self, t):
        return tuple(self.path(t))

    def pose(self, t, place=None, extra=None, detached=None):
        """Pose at time t; extra {bone: [rx, ry, rz] or {"rotation": ...}} adds secondary motion before anchoring.
        Optional `detached` (list of DetachedPart; defaults to self.detached) pins detached bones in stage space."""
        if place is None:
            place = self.place(t)
        p = {}
        for b, tr in self.rot.items():
            p[b] = {"rotation": list(rot(tr(t - self.late[b])))}
        for b, tr in self.off.items():
            p.setdefault(b, {})["position"] = tr(t - self.late[b])
        for b, tr in self.scl.items():
            p.setdefault(b, {})["scale"] = tr(t - self.late[b])
        extra_rot = {b: (r["rotation"] if isinstance(r, dict) else r) for b, r in (extra or {}).items()}
        for b, r in extra_rot.items():
            if b != self.tb:
                add(p, b, rotation=r)
        m = self.turn(t)
        if self.tb in extra_rot:
            m = mat_mul(m, euler(extra_rot[self.tb]))
        p[self.tb] = {"rotation": list(rot(mat_mul(transpose(self.a.facing(place)), m)))}
        self.a.put(p, place, self.anchor, None, self.pos(t))
        parts = self.detached if detached is None else detached
        for part in parts:
            if t >= part.detach_t - 1e-9:
                if part.p0 is None and abs(t - part.detach_t) > 1e-6:
                    pl_det = self.place(part.detach_t)
                    p_det = self.pose(part.detach_t, pl_det, extra=extra, detached=())
                    part.capture(p_det, pl_det)
                part.apply(p, place, t)
        return p

    def bake(self, length=None, rate=30, loop=False, slack=(0.12, 0.012, 0.002), post=None,
             extra=None, stage_root=None, tick_snap=False, detached=None):
        """Sample the score and export a thinned GeckoLib clip dict with its stage_note timeline."""
        L = float(self.pos.t[-1] if length is None else length)
        n = max(1, round(L * rate))
        parts = list(self.detached if detached is None else detached)
        for part in parts:
            if part.p0 is None:
                dt_t = part.detach_t
                pl_det = tuple(stage_line(self.place, dt_t)) if tick_snap else self.place(dt_t)
                ex_det = extra(dt_t) if callable(extra) else extra
                p_det = self.pose(dt_t, pl_det, extra=ex_det, detached=())
                if post is not None:
                    post(dt_t, p_det, pl_det)
                part.capture(p_det, pl_det)
        frames = []
        for k in range(n + 1):
            t = L * k / n
            pl = tuple(stage_line(self.place, t)) if tick_snap else self.place(t)
            ex = extra(t) if callable(extra) else extra
            p = self.pose(t, pl, extra=ex, detached=())
            if post is not None:
                post(t, p, pl)
            for part in parts:
                part.apply(p, pl, t)
            frames.append(p)
        if loop:
            frames[-1] = copy_pose(frames[0])
        root_name = stage_root or self.a.root_bone
        timeline = {"0.0": mk.stage_note(L, self.place, root=root_name)}
        return export_clip(frames, L, loop=loop, slack=slack, timeline=timeline)


class ControlScore:
    """Body-language control score: each control moves on its own staggered monotone spline (LEAD anticipation
    and follow-through), plus composable additive layer callbacks, baked via export_clip."""

    def __init__(self, length, loop=False, lead=None):
        self.length = float(length)
        self.loop = bool(loop)
        self.lead = dict(LEAD) if lead is None else dict(lead)
        self.keys = {}
        self.layers = []
        self._lines = {}

    def key(self, t, lag=1.0, **controls):
        for name, v in controls.items():
            if v is None:
                continue
            self.keys.setdefault(name, []).append((t + self.lead.get(name, 0.0) * lag, v))
        self._lines = {}
        return self

    def add(self, fn):
        self.layers.append(fn)
        return self

    def _line(self, name):
        got = self._lines.get(name)
        if got is None:
            keys, last = [], None
            for t, v in sorted(self.keys[name], key=lambda k: k[0]):
                if last is not None and t - last < 0.03:
                    t = last + 0.03
                keys.append((t, v))
                last = t
            if self.loop:
                L = self.length
                keys = [(t - L, v) for t, v in keys] + keys + [(t + L, v) for t, v in keys]
            v0 = keys[0][1]
            parts = len(v0) if isinstance(v0, (tuple, list)) else 0
            got = self._lines[name] = (
                parts,
                [[(t, v[i]) for t, v in keys] for i in range(parts)] if parts else keys,
            )
        return got

    def at(self, t):
        c = {}
        for name in self.keys:
            parts, line = self._line(name)
            c[name] = tuple(mk.spline(t, ln) for ln in line) if parts else mk.spline(t, line)
        for fn in self.layers:
            fn(t, c)
        return c

    def frames(self, kit, rate=30):
        self._lines = {}
        n = max(1, round(self.length * rate))
        pose_fn = kit.pose if hasattr(kit, "pose") else kit
        out = [pose_fn(**self.at(self.length * k / n)) for k in range(n + 1)]
        if self.loop:
            out[-1] = copy_pose(out[0])
        return out

    def bake(self, kit, name, rate=30, start=None, end=None, join=0.2, tail_join=None,
             slack=(0.12, 0.012, 0.002), timeline=None):
        """Bake control score into a thinned GeckoLib clip dict, optionally easing into/out of start/end poses."""
        mk.clip_now(name)
        frames = self.frames(kit, rate=rate)
        n = len(frames) - 1
        slow = join if tail_join is None else tail_join
        for pose, near in (
            (start, lambda k: self.length * k / n),
            (end, lambda k: self.length * (n - k) / n),
        ):
            if pose is None:
                continue
            for k in range(n + 1):
                for is_tail, over in ((False, join), (True, slow)):
                    if over <= 1e-9:
                        continue
                    w = 1.0 - mk.ease(min(1.0, near(k) / over))
                    if w > 0.0:
                        mine = {b: v for b, v in frames[k].items() if b.startswith("tail") == is_tail}
                        theirs = {b: v for b, v in pose.items() if b.startswith("tail") == is_tail}
                        frames[k].update(blend_poses(mine, theirs, w))
        return export_clip(frames, self.length, loop=self.loop, slack=slack, timeline=timeline)


def bump(c, name, *d):
    """Add delta d to control c[name] (scalar or tuple/list)."""
    v = c[name]
    c[name] = tuple(a + b for a, b in zip(v, d)) if isinstance(v, (tuple, list)) else v + d[0]


def span(t, a, b, rise=0.15, fall=0.15):
    """1 between a and b, eased up over rise from a and down over fall to b, 0 outside."""
    if t <= a or t >= b:
        return 0.0
    r = 1.0 if rise <= 1e-9 else mk.ease((t - a) / rise)
    f = 1.0 if fall <= 1e-9 else mk.ease((b - t) / fall)
    return min(r, f)


# --- 5. Self-test across 5 real species -------------------------------------------------------------------------------
def _self_test():
    species = ("lioness", "cheetah", "spotted_hyena", "impala", "warthog")
    print(f"stage_kit self-test across {len(species)} species: {', '.join(species)}")

    # 1) Math & curve sanity checks
    tr = track({0.0: [0.0, 0.0], 0.5: [10.0, 5.0], 1.0: [20.0, 0.0]})
    assert max(abs(a - b) for a, b in zip(tr(0.5), [10.0, 5.0])) < 1e-9
    assert tr(0.25)[1] <= 5.0 and tr(0.75)[1] <= 5.0  # monotone: zero overshoot
    tn = turns({0.0: euler([0, 0, 0]), 0.5: euler([30, -45, 15]), 1.0: euler([-20, 60, -10])})
    m_mid = tn(0.5)
    m_exp = euler([30, -45, 15])
    assert max(abs(m_mid[i][j] - m_exp[i][j]) for i in range(3) for j in range(3)) < 1e-6
    assert abs(fall(0.0, 0.0, 10.0, 5.0, 1.0, 0.0) - 10.0) < 1e-9
    assert abs(fall(1.0, 0.0, 10.0, 5.0, 1.0, 0.0) - 0.0) < 1e-9
    v_early = fall(0.1, 0.0, 10.0, 5.0, 1.0, 0.0) - fall(0.0, 0.0, 10.0, 5.0, 1.0, 0.0)
    v_late = fall(1.0, 0.0, 10.0, 5.0, 1.0, 0.0) - fall(0.9, 0.0, 10.0, 5.0, 1.0, 0.0)
    assert v_late < v_early  # accelerating downward: fastest right before landing
    sp = spring([0.0, 0.0, 10.0, 10.0, 10.0, 10.0], dt=0.05, lag=0.12, damping=0.6, loop=False)
    assert len(sp) == 6 and 0.0 < sp[2] < 10.0
    ln = Line(yaw=35.0, x=12.0, z=-8.0)
    pt = ln(15.0, 6.0, -4.0)
    assert max(abs(a - b) for a, b in zip(ln.of(pt), [15.0, 6.0, -4.0])) < 1e-9
    print("  [PASS] Math & curves (track, turns, quat, fall, spring, Line)")

    # 2) Exact GeckoLib clip sampling (easings, catmullrom, pre/post, Molang, loops)
    synth_clip = {
        "animation_length": 2.0,
        "loop": True,
        "bones": {
            "head": {
                "rotation": {
                    "0.0": {"post": [0.0, 0.0, 0.0], "easing": "easeInOutSine"},
                    "0.5": {"pre": [20.0, -15.0, 5.0], "post": [25.0, -10.0, 0.0], "easing": "easeInOutSine"},
                    "1.2": {"vector": [-10.0, 30.0, -8.0], "lerp_mode": "catmullrom"},
                    "2.0": {"vector": [0.0, 0.0, 0.0], "lerp_mode": "catmullrom"},
                },
                "position": {
                    "0.0": ["math.sin(q.anim_time * 180) * 2.0", 0.0, 0.0],
                    "2.0": ["math.sin(q.anim_time * 180) * 2.0", 0.0, 0.0],
                },
            }
        },
    }
    ref_clip = lab.Clip("synth", synth_clip)
    for t_sample in (0.0, 0.17, 0.5, 0.78, 1.2, 1.65, 2.35):
        got_lab = as_lab(clip_pose({"synth": synth_clip}, "synth", t_sample))
        exp_lab = ref_clip.pose(t_sample)
        assert set(got_lab) == set(exp_lab)
        for b in exp_lab:
            for ch_i in range(3):
                assert max(abs(a - b_) for a, b_ in zip(got_lab[b][ch_i], exp_lab[b][ch_i])) < 1e-9
    print("  [PASS] clip_pose / sample_clip matches anim_lab.Clip.pose on eased/catmullrom/pre-post/Molang/loop keys")

    # 3) Multi-species Actor verification across 5 real animals
    actors = {}
    for name in species:
        act = Actor(name, size=0.95)
        actors[name] = act
        assert act.trunk_bone in act.piv
        assert act.head_bone in act.piv
        assert act.carry_bone in act.piv
        assert len(act.tail_chain) >= 2
        assert len(act.legs) == 4
        # Verify both canonical and alias leg keys resolve cleanly
        for alias, canon in (("fl", "l1"), ("fr", "r1"), ("bl", "l2"), ("br", "r2")):
            assert act.seg[alias] == act.seg[canon]
            assert act.home[alias] == act.home[canon]

        # Real clip sampling check against anim_lab.Clip
        clip_name = "walk" if "walk" in act.anims else next(iter(act.anims))
        real_ref = lab.Clip(clip_name, act.anims[clip_name])
        t_mid = real_ref.length * 0.37
        real_got = as_lab(clip_pose(act.anims, clip_name, t_mid))
        real_exp = real_ref.pose(t_mid)
        for b in real_exp:
            for ch_i in range(3):
                assert max(abs(a - b_) for a, b_ in zip(real_got[b][ch_i], real_exp[b][ch_i])) < 1e-9

        place = (18.0, -12.0, 32.0)

        # pin_jaw accuracy (< 0.01 px) under pitched/rolled body + twisted neck
        p_jaw = {}
        p_jaw[act.trunk_bone] = {"rotation": [-18.0, 22.0, 14.0], "position": [1.5, -1.0, 0.8]}
        for b in act.chain(act.head_bone):
            if b.startswith("neck"):
                p_jaw[b] = {"rotation": [12.0, -25.0, 8.0]}
        target_jaw = [24.0, 10.5, -26.0]
        jaw_err = act.pin_jaw(p_jaw, place, target_jaw)
        assert jaw_err < 0.01, f"{name}: pin_jaw err {jaw_err}"

        # look_at & head_world accuracy under twisted spine + neck
        p_look = copy_pose(p_jaw)
        look_target = [38.0, 16.0, -45.0]
        act.look_at(p_look, place, look_target)
        fwd_got = unit(act.way(p_look, place, act.head_bone, [0.0, 0.0, -1.0]))
        fwd_exp = unit(vsub(look_target, act.point(p_look, place, act.head_bone)))
        ang_err = math.degrees(math.acos(clamp(sum(a * b for a, b in zip(fwd_got, fwd_exp)), -1.0, 1.0)))
        assert ang_err < 0.15, f"{name}: look_at angle err {ang_err}"

        p_hw = copy_pose(p_jaw)
        want_rot = [14.0, -28.0, 9.0]
        act.head_world(p_hw, place, want_rot)
        got_m = act.fk(p_hw, act.head_bone)[1]
        exp_m = euler(want_rot)
        hw_err = max(abs(got_m[i][j] - exp_m[i][j]) for i in range(3) for j in range(3))
        assert hw_err < 1e-3, f"{name}: head_world matrix err {hw_err}"

        # leg() and steer() accuracy (< 0.15 px) across EVERY leg (2/3/4-bone)
        p_leg = {}
        p_leg[act.trunk_bone] = {"rotation": [-6.0, 5.0, 3.0], "position": [0.0, -1.2, 0.0]}
        max_leg_err = 0.0
        max_steer_err = 0.0
        for tag in act.legs:
            rest_stage = act.to_stage(place, act.home[tag])
            tgt = [rest_stage[0] + 0.8, rest_stage[1] + 1.1, rest_stage[2] - 1.4]
            err_l = act.leg(p_leg, place, tag, at=tgt, level=1.0)
            max_leg_err = max(max_leg_err, err_l)
            assert err_l < 0.15, f"{name} {tag}: leg() err {err_l}"
            # Now steer incrementally from that pose to a nearby target without flipping
            before = {b: list(p_leg[b]["rotation"]) for b in act.seg[tag]}
            tgt2 = [tgt[0] - 0.5, tgt[1] + 0.6, tgt[2] + 1.2]
            err_s = act.steer(p_leg, place, tag, at=tgt2, level=1.0)
            max_steer_err = max(max_steer_err, err_s)
            assert err_s < 0.15, f"{name} {tag}: steer() err {err_s}"
            for b in act.seg[tag]:
                jump = max(abs(a - b_) for a, b_ in zip(p_leg[b]["rotation"], before[b]))
                assert jump < 65.0, f"{name} {tag} {b}: steer jumped {jump} deg"

        # rope() lifts a ground-clipping tail above floor
        p_tail = {}
        p_tail[act.trunk_bone] = {"position": [0.0, -act.piv[act.tail_chain[0]][1] * 0.55, 0.0]}
        for tb in act.tail_chain:
            p_tail[tb] = {"rotation": [-35.0, 0.0, 0.0]}
        floor_y = 2.0
        act.rope(p_tail, (0.0, 0.0, 0.0), floor=floor_y)
        for i, tb in enumerate(act.tail_chain):
            end_pt = (
                act.point(p_tail, (0.0, 0.0, 0.0), act.tail_chain[i + 1])
                if i + 1 < len(act.tail_chain)
                else act.point(p_tail, (0.0, 0.0, 0.0), tb, act.tail_tip_local)
            )
            assert end_pt[1] >= floor_y - 0.25, f"{name} {tb}: rope left tail at y={end_pt[1]:.2f} < {floor_y}"

        print(
            f"  [PASS] {name:14s} trunk={act.trunk_bone:5s} carry={act.carry_bone:5s} "
            f"tail={len(act.tail_chain)} legs={[len(act.seg[k]) for k in act.legs]} "
            f"jaw={jaw_err:.4f}px look={ang_err:.3f}deg leg={max_leg_err:.3f}px steer={max_steer_err:.3f}px"
        )

    # 4) StageScore + export_clip thinning, tolerance & zero 360-deg flip verification
    lion = actors["lioness"]
    p0 = {}
    p1 = {lion.trunk_bone: {"rotation": [-12.0, 175.0, 4.0], "position": [0.0, 2.0, 0.0]},
          lion.head_bone: {"rotation": [10.0, -25.0, 0.0]}}
    p2 = {lion.trunk_bone: {"rotation": [-4.0, -170.0, -2.0], "position": [0.0, 0.5, 0.0]},
          lion.head_bone: {"rotation": [-5.0, 20.0, 0.0]}}
    keys = {0.0: (p0, (0.0, 0.0, 0.0)), 0.6: (p1, (10.0, -15.0, 25.0)), 1.2: (p2, (22.0, -28.0, 45.0))}
    path = {0.0: [0.0, 0.0, 0.0], 0.6: [10.0, -15.0, 25.0], 1.2: [22.0, -28.0, 45.0]}
    ss_score = StageScore(lion, keys, path, lag={"head": 0.06})
    slack = (0.12, 0.012, 0.002)
    stage_clip = ss_score.bake(length=1.2, rate=30, loop=False, slack=slack)
    assert "stage " in stage_clip["timeline"]["0.0"]
    # Verify thinning reduced keyframe count and zero >180-deg flips exist
    raw_frames = 37
    total_keys = 0
    max_step_deg = 0.0
    for b, chs in stage_clip["bones"].items():
        if "rotation" in chs:
            ks = sorted((float(k), v) for k, v in chs["rotation"].items())
            total_keys += len(ks)
            for (_, a), (_, b_) in zip(ks, ks[1:]):
                max_step_deg = max(max_step_deg, max(abs(x - y) for x, y in zip(a, b_)))
    assert max_step_deg < 180.0, f"StageScore had Euler flip: {max_step_deg} deg"
    # Round-trip StageScore clip via anim_lab.Clip vs dense frames
    parsed_stage = lab.Clip("stage_test", stage_clip)
    dense_stage = [ss_score.pose(1.2 * k / 36) for k in range(37)]
    max_rot_err = 0.0
    max_pos_err = 0.0
    for k in range(37):
        t = 1.2 * k / 36
        rt = parsed_stage.pose(t)
        for b, chs in dense_stage[k].items():
            if b not in rt:
                continue
            if "rotation" in chs:
                got_r = rt[b][0]
                exp_r = nearest_turn(chs["rotation"], got_r)
                max_rot_err = max(max_rot_err, max(abs(x - y) for x, y in zip(got_r, exp_r)))
            if "position" in chs:
                got_p = rt[b][1]
                max_pos_err = max(max_pos_err, max(abs(x - y) for x, y in zip(got_p, chs["position"])))
    assert max_rot_err <= slack[0] + 0.02, f"StageScore rot error {max_rot_err} > {slack[0]}"
    assert max_pos_err <= slack[1] + 0.005, f"StageScore pos error {max_pos_err} > {slack[1]}"
    print(
        f"  [PASS] StageScore bake+thin: rot_keys={total_keys} (vs {raw_frames * len(stage_clip['bones'])} raw), "
        f"max_rot_err={max_rot_err:.4f}deg, max_pos_err={max_pos_err:.4f}px, max_step={max_step_deg:.1f}deg"
    )

    # 5) ControlScore + bump + span + export_clip verification
    class _MiniKit:
        def pose(self, head=(0.0, 0.0, 0.0), chest=(0.0, 0.0, 0.0), tail=0.0):
            return {
                "head": {"rotation": list(head)},
                "chest": {"rotation": list(chest)},
                "tail_1": {"rotation": [tail, 0.0, 0.0]},
            }

    cs = ControlScore(length=2.0, loop=True)
    cs.key(0.0, head=(0.0, 0.0, 0.0), chest=(0.0, 0.0, 0.0), tail=0.0)
    cs.key(0.8, head=(12.0, -20.0, 4.0), chest=(5.0, -8.0, 0.0), tail=18.0)
    cs.key(1.5, head=(-6.0, 15.0, -3.0), chest=(-3.0, 6.0, 0.0), tail=-10.0)
    cs.add(lambda t, c: bump(c, "head", 4.0 * span(t, 0.4, 1.2), 0.0, 0.0))
    ctrl_clip = cs.bake(_MiniKit(), "ctrl_test", rate=30, slack=slack)
    assert ctrl_clip["loop"] is True
    ctrl_raw = cs.frames(_MiniKit(), rate=30)
    ctrl_keys = sum(len(chs["rotation"]) for chs in ctrl_clip["bones"].values() if "rotation" in chs)
    assert ctrl_keys < len(ctrl_raw) * 3  # thinned significantly
    parsed_ctrl = lab.Clip("ctrl_test", ctrl_clip)
    max_ctrl_err = 0.0
    for k in range(len(ctrl_raw)):
        t = 2.0 * k / (len(ctrl_raw) - 1)
        rt = parsed_ctrl.pose(t)
        for b in ("head", "chest", "tail_1"):
            got_r = rt[b][0]
            exp_r = nearest_turn(ctrl_raw[k][b]["rotation"], got_r)
            max_ctrl_err = max(max_ctrl_err, max(abs(x - y) for x, y in zip(got_r, exp_r)))
    assert max_ctrl_err <= slack[0] + 0.01, f"ControlScore rot error {max_ctrl_err} > {slack[0]}"
    print(
        f"  [PASS] ControlScore bake+thin: {ctrl_keys} keys (vs {len(ctrl_raw) * 3} raw, "
        f"{100.0 * (1.0 - ctrl_keys / (len(ctrl_raw) * 3)):.1f}% smaller), max_err={max_ctrl_err:.4f}deg"
    )

    # 6) World-pinned DetachedPart / detach_bone verification (stationary hold + ballistic drop + StageScore)
    det_bone = lion.tail_chain[0]
    det_static = detach_at(lion, det_bone, detach_t=0.2)
    max_pos_drift = 0.0
    max_ang_drift = 0.0
    p0_ref, R0_ref = None, None
    for k in range(21):
        t = k * 0.05  # 0.0 .. 1.0
        # Walk forward 15 px (along -Z) and turn 45 deg, with body pitch/roll shake
        frac = t / 1.0
        pl = (4.0 * frac, -15.0 * frac, 45.0 * frac)
        pose_d = {
            lion.trunk_bone: {
                "rotation": [12.0 * math.sin(t * 6.0), -18.0 * frac, 9.0 * math.cos(t * 5.0)],
                "position": [0.8 * frac, 1.5 * math.sin(t * 4.0), -0.6 * frac],
            },
            det_bone: {"rotation": [8.0, -14.0, 5.0]},
        }
        attached = not det_static.apply(pose_d, pl, t)
        if t < 0.2 - 1e-9:
            assert attached, f"DetachedPart triggered early at t={t}"
            continue
        cur_p = lion.point(pose_d, pl, det_bone)
        cur_R = lion.turned(pose_d, pl, det_bone)
        if p0_ref is None:
            p0_ref, R0_ref = list(cur_p), [list(row) for row in cur_R]
        pos_err = vlen(vsub(cur_p, p0_ref))
        # Geodesic rotation angle error via trace((R0^T R))
        dR = mat_mul(transpose(R0_ref), cur_R)
        tr = clamp((dR[0][0] + dR[1][1] + dR[2][2] - 1.0) * 0.5, -1.0, 1.0)
        ang_err = math.degrees(math.acos(tr))
        max_pos_drift = max(max_pos_drift, pos_err)
        max_ang_drift = max(max_ang_drift, ang_err)
        # Also verify exact match against anim_lab.Model.world (GeckoLib forward transform)
        lab_p = lion.to_stage(pl, list(lion.model.world(det_bone, tuple(lion.piv[det_bone]), as_lab(pose_d))))
        assert vlen(vsub(lab_p, p0_ref)) < 1e-3, f"anim_lab world drift {vlen(vsub(lab_p, p0_ref))}"
    assert max_pos_drift < 1e-3, f"DetachedPart position drift {max_pos_drift} >= 0.001 px"
    assert max_ang_drift < 1e-2, f"DetachedPart orientation drift {max_ang_drift} >= 0.01 deg"

    # Ballistic drop test: land_y=0.5, fall_s=0.3 + rest_mat settle + StageScore.bake(detached=[...])
    rest_flat = euler([0.0, 20.0, 0.0])
    det_drop = DetachedPart(lion, det_bone, detach_t=0.2, land_y=0.5, fall_s=0.3, init_vy=2.0, rest_mat=rest_flat)
    drop_ys = []
    drop_xz_drift = 0.0
    for k in range(21):
        t = k * 0.05
        pl = (0.0, -15.0 * t, 45.0 * t)
        pose_d = {lion.trunk_bone: {"rotation": [8.0 * t, -15.0 * t, 4.0 * t], "position": [0.0, 1.0, 0.0]}}
        if det_drop.apply(pose_d, pl, t):
            cur_p = lion.point(pose_d, pl, det_bone)
            exp_y = fall(t, 0.2, det_drop.p0[1], 2.0, 0.5, 0.5)
            assert abs(cur_p[1] - exp_y) < 1e-3, f"drop y mismatch at t={t}: {cur_p[1]} vs {exp_y}"
            drop_xz_drift = max(drop_xz_drift, math.hypot(cur_p[0] - det_drop.p0[0], cur_p[2] - det_drop.p0[2]))
            drop_ys.append((t, cur_p[1]))
            if t >= 0.5 - 1e-9:
                assert abs(cur_p[1] - 0.5) < 1e-3, f"rest y != 0.5 at t={t}: {cur_p[1]}"
                cur_R = lion.turned(pose_d, pl, det_bone)
                dR = mat_mul(transpose(rest_flat), cur_R)
                ang = math.degrees(math.acos(clamp((dR[0][0] + dR[1][1] + dR[2][2] - 1.0) * 0.5, -1.0, 1.0)))
                assert ang < 1e-2, f"rest_mat angle err {ang}"
    assert drop_xz_drift < 1e-3, f"drop horizontal drift {drop_xz_drift}"
    # Verify StageScore.pose(..., detached=...) and StageScore.bake(..., detached=...)
    ss_det = detach_at(lion, det_bone, detach_t=0.3, land_y=0.5, fall_s=0.3)
    det_clip = ss_score.bake(length=1.2, rate=30, detached=[ss_det])
    assert det_bone in det_clip["bones"] and "position" in det_clip["bones"][det_bone]
    p_at_end = ss_score.pose(1.0, detached=[ss_det])
    assert abs(lion.point(p_at_end, ss_score.place(1.0), det_bone)[1] - 0.5) < 1e-3
    print(
        f"  [PASS] DetachedPart hold+drop+StageScore: pos_drift={max_pos_drift:.6f}px, "
        f"ang_drift={max_ang_drift:.5f}deg, drop_xz_drift={drop_xz_drift:.6f}px, landed_y={drop_ys[-1][1]:.4f}"
    )
    print("ALL STAGE_KIT SELF-TESTS PASSED!")


if __name__ == "__main__":
    _self_test()
