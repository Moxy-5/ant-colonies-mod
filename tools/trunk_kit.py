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

from model_parts import aim, euler, mat_mul, mat_vec, rot, transpose, unit, vadd, vlen, vsub

BONES = [f'trunk_{i}' for i in range(1, 8)]
MOST = 1.30                       # the longest it grows, of its own length
SHARE = [0.4, 0.6, 0.8, 1.0, 1.2, 1.4, 0.0]      # how the growing is shared out, face to tip (the fingers do not)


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
        s.append(s[-1] + vlen(vsub(b, a)))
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
        mean = sum(a * b for a, b in zip(SHARE, self.len)) / self.length
        lo, hi = -0.45, 0.60                              # how much it grows so that its last joint is on the curve's end
        for _ in range(18):
            g = 0.5 * (lo + hi)
            joints, over = self._march(pts, [L * (1.0 + g * w / mean) for L, w in zip(self.len, SHARE)])
            if over:
                hi = g
            else:
                lo = g
        joints[7] = list(pts[-1])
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

    @staticmethod
    def _march(pts, pieces):
        """Joints set on the curve, each a piece's straight length from the one before; whether they run past its end."""
        out, i, frm = [list(pts[0])], 0, 0.0
        for L in pieces:
            c = out[-1]
            while i < len(pts) - 1:
                ab, ca = vsub(pts[i + 1], pts[i]), vsub(pts[i], c)
                A, B, C = sum(x * x for x in ab), 2 * sum(x * y for x, y in zip(ab, ca)), sum(x * x for x in ca) - L * L
                disc = B * B - 4 * A * C
                f = (-B + math.sqrt(disc)) / (2 * A) if A > 1e-12 and disc >= 0 else -1.0
                if frm - 1e-9 <= f <= 1.0:
                    frm = f
                    out.append([a + b * f for a, b in zip(pts[i], ab)])
                    break
                i, frm = i + 1, 0.0
            else:
                way = unit(vsub(pts[-1], pts[-2]))
                while len(out) < len(pieces) + 1:
                    out.append(vadd(out[-1], [x * 5.0 for x in way]))
                return out, True
        return out, False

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
