"""An elephant's trunk that reaches a real place (2026-12-23).

The trunk is one smooth curve from the face to the tip, never seven angles picked by hand. Say where the tip goes, which
way it points there and how the trunk leaves the face; the seven bones are laid along the curve, so the tip is always
exactly on its mark (a hand, a fig, the water, a mouth). The game is to do the same sum, so a film made
here is what is seen there.

From motion capture of two African elephants (Dagenais and others 2021, Current Biology 31): the trunk grows longer as it
reaches, by up to 30%, most near the tip; a curl begins at the tip and runs up toward the face; small things are pinched
by the two fingers, only big ones wrapped.

    t = Trunk(raw_bones)
    pose.update(t.reach([x, y, z], tip_dir, leave=None, stretch=1.0))      # all in the HEAD's own frame, model pixels
    t.tip(pose)                                                          # where the tip is, for the check
"""
import math

from model_parts import aim, rot, transpose, unit, vadd, vlen, vsub

BONES = [f'trunk_{i}' for i in range(1, 8)]
MOST = 1.30                       # the longest it grows, of its own length
SHARE = [0.6, 0.8, 1.0, 1.1, 1.15, 1.1]    # how growing and shrinking are shared out, face to tip (the fingers do neither)


def mat_mul(a, b):                                             # (model_parts' own, written out: these run a million times a film)
    (b0, b1, b2), (b3, b4, b5), (b6, b7, b8) = b
    return [[x * b0 + y * b3 + z * b6, x * b1 + y * b4 + z * b7, x * b2 + y * b5 + z * b8] for x, y, z in a]


def mat_vec(m, v):
    x, y, z = v
    return [a * x + b * y + c * z for a, b, c in m]


def euler(r):
    a, b, c = -r[0] * math.pi / 180, r[1] * math.pi / 180, -r[2] * math.pi / 180
    ca, sa, cb, sb, cc, sc = math.cos(a), math.sin(a), math.cos(b), math.sin(b), math.cos(c), math.sin(c)
    return [[cc * cb, cc * sb * sa - sc * ca, cc * sb * ca + sc * sa], [sc * cb, sc * sb * sa + cc * ca, sc * sb * ca - cc * sa], [-sb, cb * sa, cb * ca]]


def _bezier(p0, p1, p2, p3, n=40):
    out = []
    for k in range(n + 1):
        t = k / n
        a, b, c, d = (1 - t) ** 3, 3 * t * (1 - t) ** 2, 3 * t * t * (1 - t), t ** 3
        out.append([a * p0[i] + b * p1[i] + c * p2[i] + d * p3[i] for i in range(3)])
    return out


def _along(pts):
    s = [0.0]
    for a, b in zip(pts, pts[1:]):
        s.append(s[-1] + math.dist(a, b))
    return s


class Trunk:
    def __init__(self, raw_bones):
        by = {b['name']: b for b in raw_bones}
        self.piv = [list(by[n]['pivot']) for n in BONES]
        size = vlen(vsub(self.piv[6], self.piv[0]))
        k = size / 40.9
        # the tip: between the two fingers
        self.end = [0.0, self.piv[6][1] - 2.4 * k, self.piv[6][2] + 5.6 * k]
        self.scale = k
        pts = self.piv + [self.end]
        self.bind = [vsub(b, a) for a, b in zip(pts, pts[1:])]
        self.len = [vlen(v) for v in self.bind]
        self.length = sum(self.len)

    def curve(self, target, tip_dir, leave=None, stretch=1.0, belly=0.5):
        """The curve's fine points. belly: where the slack hangs, 0 near the face to 1 near the tip."""
        p0 = self.piv[0]
        d1 = unit(tip_dir)
        d0 = unit(leave) if leave else unit(self.bind[0])
        want = self.length * min(MOST, max(0.85, stretch))
        gap = vlen(vsub(target, p0))
        ahead = max(0.0, min(1.0, (sum(a * b for a, b in zip(unit(vsub(target, p0)), d1)) - .25) / .5))
        want += (min(want, max(.80 * self.length, 1.07 * gap)) - want) * ahead     # reaching ahead it draws its slack in: no elbow
        soft, least = 0.04 * self.length, min(gap * 1.01, self.length * MOST)      # slack runs out gently: a sharp 'at least
        x = (want - least) / soft                                                  # this long' makes the whole trunk snap taut
        want = min(least + soft * (x if x > 30 else math.log1p(math.exp(x))), self.length * MOST * 1.01)
        if gap > self.length * MOST * 0.985:              # out of reach: as far toward it as it goes
            target = vadd(p0, [c * self.length * MOST * 0.985 / gap for c in vsub(target, p0)])
        lo, hi = 0.26 * vlen(vsub(target, p0)), self.length * 3.0      # never less round than this: near straight, the shape flips
        for _ in range(20):                               # handles as long as uses up the trunk's length
            h = 0.5 * (lo + hi)
            pts = _bezier(p0, vadd(p0, [c * h * 2 * (1 - belly) for c in d0]), vsub(target, [c * h * 2 * belly for c in d1]), target)
            if _along(pts)[-1] < want:
                lo = h
            else:
                hi = h
        return pts

    def reach(self, target, tip_dir, leave=None, stretch=1.0, belly=0.5):
        pts = self.curve(target, tip_dir, leave, stretch, belly)
        return self.lay(pts)

    def lay(self, pts):
        """The seven bones along a curve that starts at the face; returns {bone: {'rotation', 'position'}}."""
        s, end, L = _along(pts), pts[-1], self.len[6]
        j = len(pts) - 1
        while j > 1 and vlen(vsub(pts[j - 1], end)) < L:  # walking back from the tip to one finger's length away
            j -= 1
        near, far = vlen(vsub(pts[j], end)), vlen(vsub(pts[j - 1], end))
        f = max(0.0, min(1.0, (L - near) / max(1e-9, far - near)))
        last = s[j] + (s[j - 1] - s[j]) * f
        rest = self.length - L                            # the other six share what is left, growing or shrinking most near the tip
        grow, mean = last / rest - 1.0, sum(a * b for a, b in zip(SHARE, self.len[:6])) / rest
        joints, at, j = [list(pts[0])], 0.0, 0
        for size, w in zip(self.len[:6], SHARE):
            at += size * (1.0 + grow * w / mean)
            while j < len(s) - 2 and s[j + 1] < at:
                j += 1
            f = (at - s[j]) / max(1e-9, s[j + 1] - s[j])
            joints.append([a + (b - a) * f for a, b in zip(pts[j], pts[j + 1])])
        joints.append(list(end))
        pose, R = {}, [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
        slide = [0.0, 0.0, 0.0]                           # how far this bone's joint has moved off its rest place
        for i, name in enumerate(BONES):
            d = vsub(joints[i + 1], joints[i])
            carried = mat_vec(R, self.bind[i])
            Rn = mat_mul(aim(carried, d), R)              # the smallest turn: it never twists about its own length
            pose[name] = {'rotation': rot(mat_mul(transpose(R), Rn)), 'position': [round(c, 3) for c in slide]}
            stretch = vlen(d) / self.len[i] - 1.0
            slide = [c * stretch for c in self.bind[i]]
            R = Rn
        return pose

    def tip(self, pose):
        """Where the tip is in this pose, in the head's frame (the check: compare with the target)."""
        p, R = list(self.piv[0]), [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
        for i, name in enumerate(BONES):
            ch = pose[name]
            if i:
                p = vadd(p, mat_vec(R, vadd(self.bind[i - 1], ch['position'])))
            R = mat_mul(R, euler(ch['rotation']))
        return vadd(p, mat_vec(R, self.bind[6]))

    def bends(self, pose):
        """Each joint's bend in degrees: the most a joint turns says how kinked the trunk is."""
        out = []
        for n in BONES:
            m = euler(pose[n]['rotation'])
            out.append(round(math.degrees(math.acos(max(-1.0, min(1.0, (m[0][0] + m[1][1] + m[2][2] - 1) / 2)))), 1))
        return out
