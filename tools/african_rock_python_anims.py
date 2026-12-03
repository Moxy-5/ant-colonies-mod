"""African Rock Python (Python sebae) — Stage 5 Animation Suite & Legless Body Plan.

21 biologically grounded clips for the 28-segment (39-bone) Hero Heavy constrictor:
  Locomotion (4):      slither, slither_prowl, slither_fast, swim
  Rest & Sense (5):    idle, coil_in, coil_rest, coil_out, tongue_flick
  Threat Open (3):     alert_hiss_in, alert_hiss, alert_hiss_out       (Low S-Coil Hiss & Mock-Strike Feint)
  Threat Coiled (3):   alert_turret_in, alert_turret, alert_turret_out (Center-Coil Fortress Turret Hiss)
  Hunt & Yawn (5):     strike_lunge, constrict_in, constrict, constrict_out, gape_yawn
  Terminal (1):        death

Key kinematic guarantees:
  - Exact bank-free 3D upright bone solver (_apply_upright_3d_pose) keeping world-up = +Y on every bone.
  - 2-phase ground-glued transitions (alert_turret_in/out, coil_in/out, constrict_in/out):
      Phase 1 coils the entire body 100% FLAT on y = 0.0 along the ground (zero floating, zero Euler-lerp tilt!);
      Phase 2 lifts ONLY the forebody/neck smoothly into the reared turret / upper coil while the rear stays glued on y = 0.0!
  - C2-smooth, tangent-continuous alert_hiss (max |rx| <= 7 deg, max |ry| <= 18 deg on thick midbody -> ZERO joint cutting!).
  - Rock-still ground-anchored rear body/tail in alert_hiss & alert_turret (zero tail pulsation!).
  - Zero mouth/jaw self-clipping against body coils in coil_rest, constrict, alert_hiss, and alert_turret.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (
    clip as build_clip, smooth,
    vsub, vlen, unit, cross, from_axes, transpose, mat_mul, rot as mat_to_rot,
)
from motion_kit import ease, pulse, ramp, serpenoid_slither

# ---------------------------------------------------------------------------
# Exact 28-Segment Spine Geometry Constants (matches african_rock_python_models.py)
# ---------------------------------------------------------------------------
BACK_BONES = [f"body_{i}" for i in range(2, 19)] + [f"tail_{i}" for i in range(1, 9)]  # 25 bones
ALL_SPINE_BACK = ["body_1"] + BACK_BONES                                               # 26 bones
CHAIN_HEAD_TO_TAIL = ["head", "neck_1", "neck_2", "body_1"] + BACK_BONES               # 29 chain bones

BACK_CHORDS = [2.10] + [4.20] * 17 + [4.25] * 8  # 26 chords, sum = 107.50 px exactly!
FWD_CHORDS = [2.10, 4.20, 3.72]                  # body_1 (-43.5) -> neck_2 (-45.6) -> neck_1 (-49.8) -> head (-53.52)
BODY1_REST_PIV = [0.0, 2.852, -43.5]


def _wrap180(a):
    return ((a + 180.0) % 360.0) - 180.0


def _empty_pose():
    """Baseline zero-channel pose across core bones so GeckoLib blends never reset unkeyed channels."""
    p = {
        "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
        "body_1": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
        "neck_2": {"rotation": [0.0, 0.0, 0.0]},
        "neck_1": {"rotation": [0.0, 0.0, 0.0]},
        "head": {"rotation": [0.0, 0.0, 0.0]},
        "jaw": {"rotation": [0.0, 0.0, 0.0]},
        "tongue_base": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
        "tongue_fork": {"rotation": [0.0, 0.0, 0.0]},
        "tongue_tip_left": {"rotation": [0.0, 0.0, 0.0]},
        "tongue_tip_right": {"rotation": [0.0, 0.0, 0.0]},
        "brow_left": {"rotation": [0.0, 0.0, 0.0]},
        "brow_right": {"rotation": [0.0, 0.0, 0.0]},
        "pupil_left": {"scale": [1.0, 1.0, 1.0]},
        "pupil_right": {"scale": [1.0, 1.0, 1.0]},
    }
    for b in BACK_BONES:
        p[b] = {"rotation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0]}
    return p


def _lerp_pose(pa, pb, f):
    """Smoothly interpolates every bone channel between two flat poses (used ONLY when both poses share flat y=0)."""
    out = _empty_pose()
    keys = set(pa) | set(pb)
    for bn in keys:
        ca, cb = pa.get(bn, {}), pb.get(bn, {})
        bo = out.setdefault(bn, {})
        for ch, dflt in (("position", (0.0, 0.0, 0.0)), ("rotation", (0.0, 0.0, 0.0)), ("scale", (1.0, 1.0, 1.0))):
            if ch in ca or ch in cb or ch in bo:
                va = ca.get(ch, dflt)
                vb = cb.get(ch, dflt)
                bo[ch] = [va[i] + (vb[i] - va[i]) * f for i in range(3)]
    return out


def _apply_tongue_flick(p, t, start, dur=0.58, reach=6.8, beats=2.5, pitch_bias=0.0):
    """Real Python sebae chemosensory tongue flick:
      - Razor-fast dart out (~0.08 s) with fork tips pinched narrow through the rostral notch
      - Wide downward-first ground-taste dip + crisp upward sky-snatch arcs with phase-lagged
        S-wave whip (tongue_base -> tongue_fork -> tongue_tip_left/right)
      - Live stereo fork splay (+26..33 deg V-spread at peak extension, zipping shut on retract!)
      - Lightning-fast snap retract (~0.08 s) cleanly back inside the glottis sheath."""
    if t < start or t > start + dur:
        return
    u = (t - start) / dur
    if u < 0.14:
        ext = ease(u / 0.14)
    elif u < 0.85:
        v_hold = (u - 0.14) / 0.71
        ext = 1.0 - 0.06 * (0.5 - 0.5 * math.cos(v_hold * 2.0 * math.pi))
    else:
        ext = 1.0 - ease((u - 0.85) / 0.15)

    # Smooth envelope so whip & fork splay are strictly 0 while passing through the narrow rostral notch!
    env = smooth(u / 0.17) * smooth((1.0 - u) / 0.16)
    v = max(0.0, min(1.0, (u - 0.10) / 0.80))
    ang = v * 2.0 * math.pi * beats

    # Phase-lagged flexible whip wave (+rx dips downward to taste ground scent, -rx whips up above snout!)
    w_base = math.sin(ang)
    w_fork = math.sin(ang - 0.65)
    w_tip  = math.sin(ang - 1.25)

    # Slight downward dip on lifted head (or pitch_bias upward when head rests near grass -> 0.0 px ground clip!)
    dip_bias = (3.5 + pitch_bias) * math.sin(v * math.pi)
    yaw_weave = math.sin(v * 2.0 * math.pi) * 8.5 * env

    # Live stereo V-fork splay: tips spread wide (+25..32 deg on top of bind +/-9 deg) then zip shut!
    splay = (25.0 + 7.0 * math.sin(ang + 0.35)) * env
    tip_curl = (w_tip * 18.0) * env

    p["tongue_base"]["position"] = [0.0, 0.0, -reach * ext]
    p["tongue_base"]["rotation"] = [(w_base * 12.0 + dip_bias * 0.45) * env, yaw_weave * 0.25, 0.0]
    p["tongue_fork"]["rotation"] = [(w_fork * 30.0 + dip_bias * 0.55) * env, yaw_weave * 0.75, 0.0]
    p["tongue_tip_left"]["rotation"] = [tip_curl, splay, 0.0]
    p["tongue_tip_right"]["rotation"] = [tip_curl, -splay, 0.0]


def _set_eyes(p, dilate=1.0, brow_pitch=0.0, brow_roll=0.0):
    p["pupil_left"]["scale"] = [1.0, 1.0, dilate]
    p["pupil_right"]["scale"] = [1.0, 1.0, dilate]
    p["brow_left"]["rotation"] = [brow_pitch, 0.0, brow_roll]
    p["brow_right"]["rotation"] = [brow_pitch, 0.0, -brow_roll]


# ---------------------------------------------------------------------------
# Exact Bank-Free 3D Upright Bone Solver (ZERO Sideways Banana-Roll / Saucer-Tilt!)
# ---------------------------------------------------------------------------
def _upright_frame(z_dir, fallback_x=(1.0, 0.0, 0.0)):
    z = unit(z_dir)
    x = cross([0.0, 1.0, 0.0], z)
    if vlen(x) < 1e-5:
        x = list(fallback_x)
    else:
        x = unit(x)
    y = unit(cross(z, x))
    return from_axes(x, y, z)


def _sample_chord_3d(curve_fn, s0, chords, direction=1.0, step_guess=1.0):
    s = s0
    pts = [list(curve_fn(s))]
    for L in chords:
        ax, ay, az = pts[-1]
        d_lo = 0.0
        d_hi = L * step_guess
        for _ in range(12):
            mx, my, mz = curve_fn(s + direction * d_hi)
            if math.dist((mx, my, mz), (ax, ay, az)) >= L:
                break
            d_hi *= 1.45
        for _ in range(20):
            mid = 0.5 * (d_lo + d_hi)
            mx, my, mz = curve_fn(s + direction * mid)
            if math.dist((mx, my, mz), (ax, ay, az)) < L:
                d_lo = mid
            else:
                d_hi = mid
        s = s + direction * 0.5 * (d_lo + d_hi)
        pts.append(list(curve_fn(s)))
    return pts


def _solve_chain_from_anchor(anchor_pt, anchor_idx, target_front_pts, back_chords):
    """Pins joint anchor_idx..26 motionless while solving exact chords on joints 0..anchor_idx."""
    pts = [list(q) for q in target_front_pts]
    n = anchor_idx
    chords = back_chords[:n]
    tip_goal = list(pts[0])
    for _ in range(12):
        pts[0] = list(tip_goal)
        for i in range(n):
            d = vsub(pts[i + 1], pts[i])
            L = vlen(d) or 1e-6
            pts[i + 1] = [pts[i][k] + d[k] * (chords[i] / L) for k in range(3)]
        pts[n] = list(anchor_pt)
        for i in range(n - 1, -1, -1):
            d = vsub(pts[i], pts[i + 1])
            L = vlen(d) or 1e-6
            pts[i] = [pts[i + 1][k] + d[k] * (chords[i] / L) for k in range(3)]
            if pts[i][1] < 2.852:
                pts[i][1] = 2.852
    return pts


def _apply_upright_3d_pose(p, back_pts, fwd_pts, head_dir=None, head_pitch_add=0.0, head_yaw_add=0.0, head_roll_add=0.0):
    p0 = back_pts[0]
    p["body_1"]["position"] = [
        p0[0] - BODY1_REST_PIV[0],
        p0[1] - BODY1_REST_PIV[1],
        p0[2] - BODY1_REST_PIV[2],
    ]

    w_back = [_upright_frame(vsub(back_pts[i + 1], back_pts[i])) for i in range(len(BACK_CHORDS))]
    p["body_1"]["rotation"] = mat_to_rot(w_back[0])
    for i, bn in enumerate(BACK_BONES):
        m_loc = mat_mul(transpose(w_back[i]), w_back[i + 1])
        p[bn]["rotation"] = mat_to_rot(m_loc)

    w_n2 = _upright_frame(vsub(fwd_pts[0], fwd_pts[1]))
    w_n1 = _upright_frame(vsub(fwd_pts[1], fwd_pts[2]))
    if head_dir is not None:
        w_hd = _upright_frame([-head_dir[0], -head_dir[1], -head_dir[2]])
    else:
        fd = vsub(fwd_pts[3], fwd_pts[2])
        w_hd = _upright_frame([-fd[0], 0.0, -fd[2]])

    p["neck_2"]["rotation"] = mat_to_rot(mat_mul(transpose(w_back[0]), w_n2))
    p["neck_1"]["rotation"] = mat_to_rot(mat_mul(transpose(w_n2), w_n1))
    hd_r = mat_to_rot(mat_mul(transpose(w_n1), w_hd))
    p["head"]["rotation"] = [hd_r[0] + head_pitch_add, hd_r[1] + head_yaw_add, hd_r[2] + head_roll_add]


# ---------------------------------------------------------------------------
# Exact Forward-Kinematics Ground Leveler & Self-Clearance Checker
# ---------------------------------------------------------------------------
class _FKGrounder:
    def __init__(self, bones):
        self.by = {b["name"]: b for b in bones}
        self.chains = {}
        for b in bones:
            ch = []
            cur = b["name"]
            while cur:
                ch.append(cur)
                cur = self.by[cur].get("parent")
            self.chains[b["name"]] = ch
        self.cubes = []
        for b in bones:
            for c in b.get("cubes", []):
                (ox, oy, oz), (sx, sy, sz) = c["origin"], c["size"]
                cs = [(ox + (k >> 2 & 1) * sx, oy + (k >> 1 & 1) * sy, oz + (k & 1) * sz) for k in range(8)]
                if "rotation" in c:
                    piv = c.get("pivot", [0.0, 0.0, 0.0])
                    cs = [self._rot_pt(pt, piv, c["rotation"]) for pt in cs]
                self.cubes.append((b["name"], cs))

    @staticmethod
    def _rot_pt(p, piv, rot):
        x, y, z = p[0] - piv[0], p[1] - piv[1], p[2] - piv[2]
        rx, ry, rz = (math.radians(v) for v in rot)
        if rx:
            c, s = math.cos(-rx), math.sin(-rx)
            y, z = y * c - z * s, y * s + z * c
        if ry:
            c, s = math.cos(ry), math.sin(ry)
            x, z = x * c + z * s, -x * s + z * c
        if rz:
            c, s = math.cos(-rz), math.sin(-rz)
            x, y = x * c - y * s, x * s + y * c
        return (x + piv[0], y + piv[1], z + piv[2])

    def _steps(self, pose):
        xf = {}
        for name, b in self.by.items():
            piv = b.get("pivot", [0.0, 0.0, 0.0])
            ch = pose.get(name, {})
            rot = ch.get("rotation", (0.0, 0.0, 0.0))
            pos = ch.get("position", (0.0, 0.0, 0.0))
            scl = ch.get("scale", (1.0, 1.0, 1.0))
            rest = b.get("rotation")
            if rest:
                rot = (rot[0] + rest[0], rot[1] + rest[1], rot[2] + rest[2])
            rx, ry, rz = (math.radians(v) for v in rot)
            xf[name] = (
                piv[0], piv[1], piv[2], scl[0], scl[1], scl[2],
                (math.cos(-rx), math.sin(-rx)) if rx else None,
                (math.cos(ry), math.sin(ry)) if ry else None,
                (math.cos(-rz), math.sin(-rz)) if rz else None,
                pos[0], pos[1], pos[2],
            )
        return xf

    @staticmethod
    def _place(steps, p):
        x, y, z = p
        for c0, c1, c2, s0, s1, s2, rx, ry, rz, d0, d1, d2 in steps:
            x, y, z = (x - c0) * s0, (y - c1) * s1, (z - c2) * s2
            if rx:
                c, s = rx
                y, z = y * c - z * s, y * s + z * c
            if ry:
                c, s = ry
                x, z = x * c + z * s, -x * s + z * c
            if rz:
                c, s = rz
                x, y = x * c - y * s, x * s + y * c
            x, y, z = x + c0 + d0, y + c1 + d1, z + c2 + d2
        return (x, y, z)

    def min_y(self, pose, only_bones=None):
        xf = self._steps(pose)
        lo = 1e9
        for bname, pts in self.cubes:
            if only_bones is not None and bname not in only_bones:
                continue
            steps = [xf[n] for n in self.chains[bname]]
            for pt in pts:
                wy = self._place(steps, pt)[1]
                if wy < lo:
                    lo = wy
        return lo

    def ground(self, pose, target_y=0.02, bone="root"):
        lo = self.min_y(pose)
        pos = list(pose.get(bone, {}).get("position", [0.0, 0.0, 0.0]))
        pos[1] += (target_y - lo)
        pose.setdefault(bone, {})["position"] = pos
        return pose

    def head_body_overlap(self, pose):
        xf = self._steps(pose)
        head_pts = []
        body_boxes = []
        for bname, cs in self.cubes:
            steps = [xf[n] for n in self.chains[bname]]
            wcs = [self._place(steps, pt) for pt in cs]
            if bname in ("head", "jaw"):
                head_pts.extend(wcs)
            elif bname in BACK_BONES:
                body_boxes.append((bname, wcs))

        worst = (-99.0, "")
        for bname, cs in body_boxes:
            o = cs[0]
            axes = []
            for k in (4, 2, 1):
                e = (cs[k][0] - o[0], cs[k][1] - o[1], cs[k][2] - o[2])
                L = math.sqrt(e[0] * e[0] + e[1] * e[1] + e[2] * e[2]) or 1e-9
                axes.append((e[0] / L, e[1] / L, e[2] / L, L))
            for pt in head_pts:
                dx, dy, dz = pt[0] - o[0], pt[1] - o[1], pt[2] - o[2]
                best = 1e9
                for ex, ey, ez, L in axes:
                    s = dx * ex + dy * ey + dz * ez
                    best = min(best, s, L - s)
                if best > worst[0]:
                    worst = (best, bname)
        return worst


# ---------------------------------------------------------------------------
# Canonical Standing Anchor Pose (Aligned to phase=0 of slither gaits!)
# ---------------------------------------------------------------------------
def _apply_idle_s_curve(p):
    s = serpenoid_slither(0.0, BACK_CHORDS, alpha_deg=32.0, wavelength=72.0)
    dx, _, dz = s["root_offset"]
    p["body_1"]["position"] = [dx, 0.0, dz]
    p["body_1"]["rotation"] = [0.0, s["lead_yaw"], 0.0]
    for b, dy in zip(BACK_BONES, s["local_yaws"]):
        p[b]["rotation"] = [0.0, dy, 0.0]
    lead = s["lead_yaw"]
    p["neck_2"]["rotation"] = [-4.0, -lead * 0.44, 0.0]
    p["neck_1"]["rotation"] = [-2.0, -lead * 0.36, 0.0]
    p["head"]["rotation"] = [6.0, -lead * 0.20, 0.0]


def _idle_base_pose():
    p = _empty_pose()
    _apply_idle_s_curve(p)
    _set_eyes(p, dilate=1.0)
    return p


# ---------------------------------------------------------------------------
# Locomotion Clips (Zero-Skid Hirose Serpenoid + Hydrodynamic Swim)
# ---------------------------------------------------------------------------
def _make_slither_clip(length, alpha_deg, wavelength, steps=32, head_lift=1.0,
                       brow_pitch=0.0, pupil_dilate=1.0, flick_at=None):
    ref = serpenoid_slither(0.0, BACK_CHORDS, alpha_deg=alpha_deg, wavelength=wavelength)
    net_fwd = ref["net_forward"]

    def pose_at(t):
        ph = (t / length) % 1.0
        s = serpenoid_slither(ph, BACK_CHORDS, alpha_deg=alpha_deg, wavelength=wavelength)
        p = _empty_pose()
        dx, _, dz = s["root_offset"]
        lead = s["lead_yaw"]

        p["body_1"]["position"] = [dx, 0.0, dz]
        p["body_1"]["rotation"] = [0.0, lead, 0.0]
        for b, dy in zip(BACK_BONES, s["local_yaws"]):
            p[b]["rotation"] = [0.0, dy, 0.0]

        n2_pitch = -8.0 * head_lift
        n1_pitch = -4.0 * head_lift
        hd_pitch = -(n2_pitch + n1_pitch) + 1.5
        p["neck_2"]["rotation"] = [n2_pitch, -lead * 0.44, 0.0]
        p["neck_1"]["rotation"] = [n1_pitch, -lead * 0.36, 0.0]
        p["head"]["rotation"] = [hd_pitch, -lead * 0.14 + math.sin(ph * 2.0 * math.pi) * 2.2, 0.0]

        _set_eyes(p, dilate=pupil_dilate, brow_pitch=brow_pitch)
        if flick_at is not None:
            _apply_tongue_flick(p, t, flick_at, dur=0.58, reach=6.2, beats=2.0,
                                pitch_bias=-14.0 if head_lift < 0.8 else -6.0)
        return p

    c = build_clip(length, pose_at, steps, loop=True)
    c["timeline"] = {"0": f"stride {net_fwd:.3f}"}
    return c, net_fwd / length


def _make_swim_clip(length=1.8, steps=32):
    z_head = -53.52
    lam = 72.0

    def wave_x(z_ref, ph):
        s = max(0.0, (z_ref - z_head) / 118.0)
        amp = 0.85 + 8.6 * (s ** 1.45)
        return amp * math.sin(2.0 * math.pi * (ph - (z_ref - z_head) / lam))

    def pose_at(t):
        ph = (t / length) % 1.0
        p = _empty_pose()
        z_cur = -43.5
        x_cur = wave_x(z_cur, ph)
        pts_back = [(x_cur, z_cur)]
        for L in BACK_CHORDS:
            lo, hi = z_cur + L * 0.55, z_cur + L
            for _ in range(16):
                mid = 0.5 * (lo + hi)
                mx = wave_x(mid, ph)
                if math.hypot(mx - x_cur, mid - z_cur) > L:
                    hi = mid
                else:
                    lo = mid
            z_cur = 0.5 * (lo + hi)
            x_cur = wave_x(z_cur, ph)
            pts_back.append((x_cur, z_cur))

        yaws_back = [math.degrees(math.atan2(b[0] - a[0], b[1] - a[1])) for a, b in zip(pts_back, pts_back[1:])]
        lead = yaws_back[0]

        zf, xf = -43.5, pts_back[0][0]
        pts_fwd = [(xf, zf)]
        for L in FWD_CHORDS:
            lo, hi = zf - L, zf - L * 0.65
            for _ in range(16):
                mid = 0.5 * (lo + hi)
                mx = wave_x(mid, ph)
                if math.hypot(mx - xf, mid - zf) > L:
                    lo = mid
                else:
                    hi = mid
            zf = 0.5 * (lo + hi)
            xf = wave_x(zf, ph)
            pts_fwd.append((xf, zf))

        yaws_fwd = [math.degrees(math.atan2(a[0] - b[0], a[1] - b[1])) for a, b in zip(pts_fwd, pts_fwd[1:])]
        p["body_1"]["position"] = [pts_back[0][0], 0.0, 0.0]
        p["body_1"]["rotation"] = [0.0, lead, 0.0]
        for i, b in enumerate(BACK_BONES):
            p[b]["rotation"] = [0.0, _wrap180(yaws_back[i + 1] - yaws_back[i]), 0.0]

        p["neck_2"]["rotation"] = [-6.0, _wrap180(yaws_fwd[0] - lead), 0.0]
        p["neck_1"]["rotation"] = [-4.0, _wrap180(yaws_fwd[1] - yaws_fwd[0]), 0.0]
        p["head"]["rotation"] = [8.5, _wrap180(yaws_fwd[2] - yaws_fwd[1]), 0.0]
        _set_eyes(p, dilate=1.05)
        return p

    return build_clip(length, pose_at, steps, loop=True)


# ---------------------------------------------------------------------------
# Coil Rest & 2-Tier Constrict (With 2-Phase Ground-Glued Transitions -> ZERO FLOAT!)
# ---------------------------------------------------------------------------
def _coil_rest_pose(fk, ph=0.0, t=0.0, with_flick=True, lift=1.0):
    """Flat Archimedean basking spiral. lift=0 gives pure flat ground spiral; lift=1 perches chin cleanly atop rim."""
    r0 = 12.2
    b_rate = 11.4 / (2.0 * math.pi)
    th0 = 0.42

    def curve_fn(s):
        if s >= 0.0:
            th = th0 + s / 15.5
            r = r0 + b_rate * (s / 15.5)
            return [r * math.sin(th), 2.852, -r * math.cos(th)]
        u = -s
        climb = smooth(u / 10.0) * 5.2 * lift
        x0, z0 = r0 * math.sin(th0), -r0 * math.cos(th0)
        return [x0 - u * 0.48, 2.852 + climb, z0 - u * 0.78]

    back_pts = _sample_chord_3d(curve_fn, 0.0, BACK_CHORDS, direction=+1.0)
    fwd_pts = _sample_chord_3d(curve_fn, 0.0, FWD_CHORDS, direction=-1.0)
    cx = sum(q[0] for q in back_pts) / len(back_pts)
    cz = sum(q[2] for q in back_pts) / len(back_pts)
    back_pts = [[q[0] - cx, q[1], q[2] - cz] for q in back_pts]
    fwd_pts = [[q[0] - cx, q[1], q[2] - cz] for q in fwd_pts]

    scan = math.sin(ph * 2.0 * math.pi) if with_flick else 0.0
    p = _empty_pose()
    _apply_upright_3d_pose(
        p, back_pts, fwd_pts,
        head_dir=[math.sin(math.radians(-18.0 + scan * 7.0)), -0.04 * lift, -math.cos(math.radians(-18.0 + scan * 7.0))],
        head_pitch_add=math.sin(ph * 4.0 * math.pi) * 1.4 if with_flick else 0.0,
    )
    _set_eyes(p, dilate=0.90 + 0.14 * (0.5 + 0.5 * scan))
    if with_flick:
        _apply_tongue_flick(p, t, start=2.35, dur=0.64, reach=6.4, beats=2.5)
    fk.ground(p, target_y=0.02)
    return p


def _constrict_pose(fk, ph=0.0, climb_f=1.0):
    """Tight, muscular 2-tier body-hugging saddle constriction coil with anchored counterbalance tail
    and inward-clamping bite grip. climb_f=0 spirals cleanly flat on y=0; climb_f=1 stacks the upper
    muscular saddle loop snugly over the lower loop with rhythmic exhale-cinch squeezes."""
    # Asymmetric muscular exhale-cinch squeeze pulse (fast cinch, slow tense hold, slight breath release)
    sq_raw = 0.5 - 0.5 * math.cos(ph * 4.0 * math.pi)
    squeeze = (sq_raw ** 0.72) if climb_f > 0.99 else 0.0
    r_base = 11.4 - 0.85 * squeeze

    def curve_fn(s):
        th = s / r_base
        if s >= 0.0:
            desc = smooth((s - 30.0) / 28.0)
            y = 2.852 + 7.25 * (1.0 - desc) * climb_f
            # Flat intermediate spirals gently outward to avoid self-overlap; stacked coil cinches tight!
            flat_spread = 5.4 * smooth((s - 42.0) / 32.0) * (1.0 - climb_f)
            tail_brace = 3.8 * smooth((s - 72.0) / 34.0) * climb_f
            r = r_base + 1.0 * desc + flat_spread + tail_brace
            return [r * math.sin(th), y, -r * math.cos(th)]
        u = -s
        t_in = smooth(u / 10.5)
        # Keep forward neck azimuth anchored at r=11.4 so head yaw never crosses the +-180 deg branch cut on squeeze!
        th_f = s / 11.4
        r_f = r_base * (1.0 - 0.36 * t_in * climb_f)
        y_f = 2.852 + (7.25 + 1.75 * t_in) * climb_f
        return [r_f * math.sin(th_f), y_f, -r_f * math.cos(th_f)]

    back_pts = _sample_chord_3d(curve_fn, 0.0, BACK_CHORDS, direction=+1.0)
    fwd_pts = _sample_chord_3d(curve_fn, 0.0, FWD_CHORDS, direction=-1.0)
    h_pt = fwd_pts[-1]
    fd_flat = unit(vsub(fwd_pts[3], fwd_pts[2]))
    aim_u = unit([-h_pt[0], -1.6, -h_pt[2]])
    head_dir = [
        fd_flat[0] * (1.0 - climb_f) + aim_u[0] * climb_f,
        0.0 * (1.0 - climb_f) + aim_u[1] * climb_f,
        fd_flat[2] * (1.0 - climb_f) + aim_u[2] * climb_f,
    ]

    p = _empty_pose()
    _apply_upright_3d_pose(
        p, back_pts, fwd_pts,
        head_dir=head_dir,
        head_pitch_add=3.5 * squeeze,
        head_roll_add=3.0 * math.sin(ph * 2.0 * math.pi) * climb_f,
    )
    p["jaw"]["rotation"] = [(26.0 + 5.0 * squeeze) * climb_f, 0.0, 0.0]
    _set_eyes(p, dilate=1.0 + 0.90 * climb_f, brow_pitch=7.5 * climb_f, brow_roll=5.5 * climb_f)
    fk.ground(p, target_y=0.02)
    return p


# ---------------------------------------------------------------------------
# THREAT 1 (Open Ground): alert_hiss — 100% Flat-Belly S-Coil Hiss & Mock-Strike Feint!
#   - EVERY trunk segment (body_1..tail_8) stays 100% FLAT on y = 2.852 (rx == 0 on ALL body bones!)
#     so NO thick body segment EVER pitches/cuts open like a sliced loaf of bread!
#   - Only the flexible front neck (neck_2, neck_1, head) lifts & snaps forward in a fast feint + hiss!
#   - Rear body_7..tail_8 stay 100% ROCK-STILL on y = 0 (zero pulsation, zero drift!).
# ---------------------------------------------------------------------------
def _build_hiss_anchor():
    """Precomputes the 100%-flat muscular S-curve for alert_hiss (rx == 0 on ALL body bones!)."""
    # Exact Hirose serpenoid (alpha=34 deg, wavelength=92 px) -> smooth muscular bend <= 14.5 deg/segment!
    s = serpenoid_slither(0.0, BACK_CHORDS, alpha_deg=34.0, wavelength=92.0)
    # Convert 2D points (x, z) into 3D flat points on exact y = 2.852
    pts = [[pt[0], 2.852, pt[1] - 43.5] for pt in s["points"]]
    return pts


_HISS_FLAT_BACK = _build_hiss_anchor()


def _alert_hiss_pose(fk, ph=0.0, t=0.0, with_feint=True, stance=1.0):
    """Open-ground warning hiss & mock-strike feint:
      - ALL 26 body/tail bones stay 100.0% FLAT on y = 2.852 (zero pitch cut-open, max yaw <= 16 deg!)
      - Rear body_7..tail_8 stay 100% ROCK-STILL on the ground!
      - Front shoulders slide smoothly along a tangent-continuous flat S-curve while the raised neck
        & triangular head weave, hiss wide with fangs, and fire a crisp mock-strike feint!"""
    feint = pulse(t, 1.00, 0.22, 0.10, 0.36) if with_feint else 0.0
    hiss = pulse(t, 0.65, 0.25, 0.95, 0.35) if with_feint else 0.0
    sway = math.sin(ph * 2.0 * math.pi) if with_feint else 0.0

    # Pin body_7..tail_8 completely flat & motionless!
    # Keep ALL body_1..body_6 strictly at y = 2.852 (rx = 0!) so zero vertical hinge can EVER open a seam!
    pin_idx = 6
    anchor_pt = _HISS_FLAT_BACK[pin_idx]
    # Smooth C2 horizontal pull on body_1..body_6 (zero vertical Y change -> pure smooth yaw!)
    front_target = []
    for i in range(pin_idx + 1):
        # Smooth cubic fade (zero slope at anchor_idx -> C1 tangent continuity into body_7!)
        u = 1.0 - (i / float(pin_idx))
        w = u * u * (3.0 - 2.0 * u) * u  # ultra-smooth fade to 0 at body_7!
        bx, _, bz = _HISS_FLAT_BACK[i]
        nx = bx * (1.0 - 0.18 * feint * w) + sway * 1.4 * w
        nz = bz - 2.6 * feint * w
        front_target.append([nx, 2.852, nz])

    front_solved = _solve_chain_from_anchor(anchor_pt, pin_idx, front_target, BACK_CHORDS)
    # Enforce exact y = 2.852 on every single body/tail joint (ZERO pitch on thick midbody!)
    back_pts = [[q[0], 2.852, q[2]] for q in front_solved] + _HISS_FLAT_BACK[pin_idx + 1:]

    # Smooth forward neck rises cleanly off the ground (neck_2 -> neck_1 -> head) and lunges forward on feint!
    p0 = back_pts[0]
    def fwd_curve(u):
        t_u = smooth(u / 10.0)
        # Neck lifts gracefully ~3.4 px (head chin clear & menacing, lunging forward on feint!)
        lift_y = (3.4 + 0.8 * feint) * stance * t_u
        x = p0[0] + sway * 1.6 * t_u - 1.6 * (1.0 - 0.8 * feint) * math.sin(t_u * math.pi * 0.5) * stance
        z = p0[2] - u * (0.88 + 0.10 * feint)
        return [x, 2.852 + lift_y, z]

    fwd_pts = _sample_chord_3d(fwd_curve, 0.0, FWD_CHORDS, direction=+1.0)

    p = _empty_pose()
    _apply_upright_3d_pose(
        p, back_pts, fwd_pts,
        head_dir=[sway * 0.06, 0.06 * feint * stance, -1.0],
        head_pitch_add=(-7.0 * feint - 3.5 * hiss) * stance,
    )
    p["jaw"]["rotation"] = [(22.0 * hiss + 26.0 * feint) * stance, 0.0, 0.0]
    _set_eyes(p, dilate=1.0 + (0.50 + 0.45 * feint) * stance,
              brow_pitch=(6.0 + 3.0 * hiss) * stance, brow_roll=4.5 * stance)
    fk.ground(p, target_y=0.02)
    return p


# ---------------------------------------------------------------------------
# THREAT 2 (Coiled Fortress): alert_turret — Revamped 2-Phase Ground-Glued Turret!
#   - Phase 1 of alert_turret_in: entire 28-segment snake stays 100% FLAT on y = 0.0 while coiling
#     smoothly from idle into the tight ground fortress ring (ZERO floating, ZERO tilting!).
#   - Phase 2 of alert_turret_in: ground ring locks 100% flat & motionless on y = 0.0 while ONLY
#     the front shoulders & S-neck rise smoothly up into the center fortress turret!
# ---------------------------------------------------------------------------
def _turret_ring_geometry(rise_f=1.0):
    """Exact bank-free 3D spiral-turret curve parameterized smoothly by rise_f in [0, 1]:
      - rise_f = 0.0: 100% FLAT ground fortress spiral (EVERY segment at y = 2.852 -> ZERO float!)
      - rise_f = 1.0: front 24 px spirals smoothly INWARD & UP (+8.6 px) into the center turret
        while body_7..tail_8 stay 100% FIXED & FLAT on y = 2.852 (zero hairpin kink, max_rx <= 16 deg!)."""
    r0 = 14.0
    b_rate = 10.8 / (2.0 * math.pi)
    th0 = 0.42  # body_1 starts facing forward-right (|yaw| < 75 deg -> ZERO Euler flip!)

    def base_curve(s):
        if s >= 0.0:
            th = th0 + s / 16.5
            r_flat = r0 + b_rate * (s / 16.5)
            if s < 28.0:
                u = s / 28.0
                # Smoothly spiral inward toward center (r * 0.48) and rise +8.6 px as rise_f -> 1!
                inward = 1.0 - smooth(u)
                r = r_flat * (1.0 - 0.52 * inward * rise_f)
                y = 2.852 + 8.6 * inward * rise_f
                return [r * math.sin(th), y, -r * math.cos(th)]
            # Ground fortress ring (s >= 28): 100% FIXED & FLAT on y = 2.852 for ALL rise_f!
            return [r_flat * math.sin(th), 2.852, -r_flat * math.cos(th)]
        # Forward neck (s < 0): extends smoothly forward & slightly up over the front rim!
        u = -s  # 0..10 px
        r_start = r0 * (1.0 - 0.52 * rise_f)
        x0, z0 = r_start * math.sin(th0), -r_start * math.cos(th0)
        y0 = 2.852 + 8.6 * rise_f
        # Flat tangent at th0 points (-cos(th0), -sin(th0)) forward; as rise_f -> 1 turns smoothly toward -Z!
        fx = -math.cos(th0) * (1.0 - 0.85 * rise_f)
        fz = -math.sin(th0) * (1.0 - 0.85 * rise_f) - 1.0 * (0.85 * rise_f)
        fl = math.hypot(fx, fz) or 1.0
        fx, fz = fx / fl, fz / fl
        y = y0 + 2.2 * smooth(u / 9.5) * rise_f
        return [x0 + fx * u, y, z0 + fz * u]

    back = _sample_chord_3d(base_curve, 0.0, BACK_CHORDS, direction=+1.0)
    fwd = _sample_chord_3d(base_curve, 0.0, FWD_CHORDS, direction=-1.0)
    # Center using the static ground ring (back[7:]) so the ring NEVER shifts horizontally during rise!
    cx = sum(q[0] for q in back[7:]) / len(back[7:])
    cz = sum(q[2] for q in back[7:]) / len(back[7:])
    back = [[q[0] - cx, q[1], q[2] - cz] for q in back]
    fwd = [[q[0] - cx, q[1], q[2] - cz] for q in fwd]
    return back, fwd


_TURRET_BASE_BACK, _TURRET_BASE_FWD = _turret_ring_geometry(rise_f=1.0)
_TURRET_FLAT_BACK, _TURRET_FLAT_FWD = _turret_ring_geometry(rise_f=0.0)


def _extract_horiz_plan(back_pts):
    """Extracts exact (p0_xz, lead_yaw, local_dyaws, ys) from any 3D back-chain so horizontal yaw
    interpolation reconstructs exact 3D chords with rear segments 100% locked flat on y = 2.852!"""
    seg_yaws = [
        math.degrees(math.atan2(back_pts[i + 1][0] - back_pts[i][0],
                                back_pts[i + 1][2] - back_pts[i][2]))
        for i in range(len(BACK_CHORDS))
    ]
    lead = seg_yaws[0]
    dyaws = [_wrap180(seg_yaws[i + 1] - seg_yaws[i]) for i in range(len(seg_yaws) - 1)]
    ys = [q[1] for q in back_pts]
    return (back_pts[0][0], back_pts[0][2]), lead, dyaws, ys


def _idle_3d_points():
    """Exact 3D spine & forward-neck points of _idle_base_pose() for seamless bit-for-bit turret blending."""
    s = serpenoid_slither(0.0, BACK_CHORDS, alpha_deg=32.0, wavelength=72.0)
    dx, _, dz = s["root_offset"]
    lead = s["lead_yaw"]
    p0 = [BODY1_REST_PIV[0] + dx, BODY1_REST_PIV[1], BODY1_REST_PIV[2] + dz]
    back = [list(p0)]
    cum = lead
    for i, L in enumerate(BACK_CHORDS):
        if i > 0:
            cum += s["local_yaws"][i - 1]
        r = math.radians(cum)
        prev = back[-1]
        back.append([prev[0] + math.sin(r) * L, BODY1_REST_PIV[1], prev[2] + math.cos(r) * L])
    # Forward neck points of idle0 (neck_2=-4 deg, neck_1=-2 deg, extending toward -Z)
    fwd = [list(p0)]
    cur_y = p0[1]
    cur_yaw = lead
    # Exact idle0 forward pitches: neck_2 = -4 deg (lifts +y), neck_1 = -6 deg total, head base = 0 deg
    n_yaws = [lead * 0.56, lead * 0.20, 0.0]
    n_ups = [4.0, 6.0, 0.0]
    for L, ny, nu in zip(FWD_CHORDS, n_yaws, n_ups):
        prev = fwd[-1]
        ry = math.radians(ny)
        ru = math.radians(nu)
        ch = math.cos(ru) * L
        fwd.append([prev[0] - math.sin(ry) * ch, prev[1] + math.sin(ru) * L, prev[2] - math.cos(ry) * ch])
    return back, fwd


_IDLE_BACK_PTS, _IDLE_FWD_PTS = _idle_3d_points()
_IDLE_PLAN = _extract_horiz_plan(_IDLE_BACK_PTS)
_TURRET_PLAN = _extract_horiz_plan(_TURRET_BASE_BACK)
_IDLE_FWD_REL = [vsub(q, _IDLE_FWD_PTS[0]) for q in _IDLE_FWD_PTS]
_TURRET_FWD_REL = [vsub(q, _TURRET_BASE_FWD[0]) for q in _TURRET_BASE_FWD]


def _turret_transition_pose(fk, coil_f, rise_f):
    """Unified decoupled defensive turret solver parameterized by:
      - coil_f in [0, 1]: 0 = relaxed idle S-curve, 1 = tight coiled fortress ring
      - rise_f in [0, 1]: 0 = head/shoulders low on ground, 1 = head & S-neck reared high watching -Z!
    Mathematically guarantees body_8..tail_8 remain 100% FLAT on y = 2.852 (ZERO floating!) for ALL
    combinations of (coil_f, rise_f), while keeping the raised head locked onto the threat (-Z)!"""
    (ix0, iz0), ilead, idyaws, iys = _IDLE_PLAN
    (tx0, tz0), tlead, tdyaws, tys = _TURRET_PLAN

    # Smoothly interpolate vertical rise ONLY on forebody (body_1..body_7); body_8..tail_8 ALWAYS flat at 2.852!
    ys = [iys[i] + (tys[i] - iys[i]) * rise_f for i in range(len(tys))]

    # Smoothly interpolate horizontal root position and segment-by-segment horizontal curvature!
    p0x = ix0 + (tx0 - ix0) * coil_f
    p0z = iz0 + (tz0 - iz0) * coil_f
    lead = ilead + _wrap180(tlead - ilead) * coil_f

    back_pts = [[p0x, ys[0], p0z]]
    cum = lead
    for i, L in enumerate(BACK_CHORDS):
        if i > 0:
            dy = idyaws[i - 1] + (tdyaws[i - 1] - idyaws[i - 1]) * coil_f
            cum += dy
        dv = ys[i + 1] - ys[i]
        hl = math.sqrt(max(1e-4, L * L - dv * dv))
        r = math.radians(cum)
        prev = back_pts[-1]
        back_pts.append([prev[0] + math.sin(r) * hl, ys[i + 1], prev[2] + math.cos(r) * hl])

    # Forward neck extends smoothly from back_pts[0], lifting by rise_f & aligning horizontally by coil_f!
    fwd_raw = [list(back_pts[0])]
    for j in range(1, len(FWD_CHORDS) + 1):
        ir = _IDLE_FWD_REL[j]
        tr = _TURRET_FWD_REL[j]
        rx = ir[0] + (tr[0] - ir[0]) * coil_f
        ry = ir[1] + (tr[1] - ir[1]) * rise_f
        rz = ir[2] + (tr[2] - ir[2]) * coil_f
        fwd_raw.append([back_pts[0][0] + rx, back_pts[0][1] + ry, back_pts[0][2] + rz])
    fwd_pts = [fwd_raw[0]]
    for j, L in enumerate(FWD_CHORDS):
        d = vsub(fwd_raw[j + 1], fwd_pts[-1])
        dl = vlen(d) or 1e-6
        fwd_pts.append([fwd_pts[-1][k] + d[k] * (L / dl) for k in range(3)])

    p = _empty_pose()
    # Head stays locked forward watching the approaching threat (-Z) throughout the ENTIRE transition!
    _apply_upright_3d_pose(
        p, back_pts, fwd_pts,
        head_dir=[0.0, -0.04 * rise_f, -1.0],
        head_pitch_add=-2.0 * rise_f * (1.0 - coil_f),
    )
    _set_eyes(p, dilate=1.0 + 0.60 * rise_f, brow_pitch=6.5 * rise_f, brow_roll=4.5 * rise_f)
    fk.ground(p, target_y=0.02)
    return p


def _make_turret_in_clip(fk, idle0, turret0, length=2.0, steps=44):
    """Defensive Head-First Coiling:
      - Head & shoulders rear UP FIRST (0..0.38) locking eyes on the approaching threat (-Z)!
      - While the raised head stays high & watchful, the body & tail slide smoothly underneath
        into the 100% ground-glued defensive fortress ring (0.18..1.0)!"""
    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return idle0
        if u >= 1.0:
            return turret0
        # Head rears up FIRST (fast responsive defensive lift!), finishes gently into full turret height
        rise_f = ease(min(1.0, u / 0.42)) * 0.90 + ease(u) * 0.10
        # Body begins coiling slightly after head lifts so the head clearly leads defensively!
        coil_f = ease(max(0.0, (u - 0.14) / 0.86))
        p = _turret_transition_pose(fk, coil_f, rise_f)
        # Subtle protective threat hiss crack mid-coil as it settles into fortress stance
        hiss_peek = pulse(t, 0.45, 0.25, 0.35, 0.35)
        p["jaw"]["rotation"] = [14.0 * hiss_peek, 0.0, 0.0]
        return p

    return build_clip(length, pose_at, steps, loop=False)


def _make_turret_out_clip(fk, idle0, turret0, length=2.0, steps=44):
    """Watchful Defensive Retreat:
      - Raised defensive head STAYS UP watching the threat while the tail & rear body smoothly
        uncurl flat along the ground behind it (0..0.72) — NEVER drops into a flat coil first!
      - Once the body has unspooled back into the relaxed S-curve, the head smoothly lowers
        down into idle (0.62..1.0)."""
    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return turret0
        if u >= 1.0:
            return idle0
        # Rear body & tail unspool smoothly along the ground FIRST while head stays raised & watchful!
        coil_f = 1.0 - ease(min(1.0, u / 0.76))
        # Head stays high (1.0 -> 0.85) watching threat during uncoil, then lowers smoothly once safe!
        if u < 0.60:
            rise_f = 1.0 - 0.15 * ease(u / 0.60)
        else:
            rise_f = 0.85 * (1.0 - ease((u - 0.60) / 0.40))
        return _turret_transition_pose(fk, coil_f, rise_f)

    return build_clip(length, pose_at, steps, loop=False)


def _alert_turret_pose(fk, ph=0.0, t=0.0, with_hiss=True, rise_f=1.0):
    """Coiled fortress turret threat (100% grounded ring, rock-still tail, hypnotic turret weave + hiss)."""
    if rise_f < 0.999:
        back_pts, fwd_pts = _turret_ring_geometry(rise_f=rise_f)
        p = _empty_pose()
        fd_flat = unit(vsub(fwd_pts[3], fwd_pts[2]))
        hd_dir = [
            fd_flat[0] * (1.0 - rise_f) + 0.0 * rise_f,
            -0.04 * rise_f,
            fd_flat[2] * (1.0 - rise_f) - 1.0 * rise_f,
        ]
        _apply_upright_3d_pose(p, back_pts, fwd_pts, head_dir=hd_dir)
        _set_eyes(p, dilate=1.0 + 0.60 * rise_f, brow_pitch=6.5 * rise_f, brow_roll=4.5 * rise_f)
        fk.ground(p, target_y=0.02)
        return p

    sway = math.sin(ph * 2.0 * math.pi) if with_hiss else 0.0
    hiss = pulse(t, 0.85, 0.25, 0.70, 0.35) if with_hiss else 0.0

    # Pin body_8..tail_8 100% ROCK-STILL on the ground!
    pin_idx = 7
    anchor_pt = _TURRET_BASE_BACK[pin_idx]
    front_target = []
    for i in range(pin_idx + 1):
        u = 1.0 - (i / float(pin_idx))
        w = u * u * (3.0 - 2.0 * u)
        bx, by, bz = _TURRET_BASE_BACK[i]
        front_target.append([bx + sway * 1.8 * w, by + 0.4 * hiss * w, bz - 0.9 * hiss * w])

    front_solved = _solve_chain_from_anchor(anchor_pt, pin_idx, front_target, BACK_CHORDS)
    back_pts = front_solved + _TURRET_BASE_BACK[pin_idx + 1:]

    # Offset _TURRET_BASE_FWD cleanly from solved body_1 so sway=0, hiss=0 matches rise_f=1.0 BIT-FOR-BIT!
    dp0 = vsub(back_pts[0], _TURRET_BASE_BACK[0])
    fwd_raw = [back_pts[0]]
    for j in range(1, len(_TURRET_BASE_FWD)):
        fj = j / float(len(_TURRET_BASE_FWD) - 1)
        q = _TURRET_BASE_FWD[j]
        fwd_raw.append([q[0] + dp0[0] + sway * 0.7 * fj, q[1] + dp0[1] + 0.4 * hiss * fj, q[2] + dp0[2] - 0.4 * hiss * fj])
    # Re-enforce exact forward chord lengths from back_pts[0]
    fwd_pts = [fwd_raw[0]]
    for j, L in enumerate(FWD_CHORDS):
        d = vsub(fwd_raw[j + 1], fwd_pts[-1])
        dl = vlen(d) or 1e-6
        fwd_pts.append([fwd_pts[-1][k] + d[k] * (L / dl) for k in range(3)])

    p = _empty_pose()
    _apply_upright_3d_pose(
        p, back_pts, fwd_pts,
        head_dir=[-sway * 0.07, -0.04 + 0.08 * hiss, -1.0],
        head_pitch_add=-4.5 * hiss,
    )
    p["jaw"]["rotation"] = [30.0 * hiss, 0.0, 0.0]
    _set_eyes(p, dilate=1.60 + 0.25 * hiss, brow_pitch=6.5 + 2.5 * hiss, brow_roll=4.5)
    if with_hiss:
        _apply_tongue_flick(p, t, start=2.15, dur=0.62, reach=6.4, beats=2)
    fk.ground(p, target_y=0.02)
    return p


# ---------------------------------------------------------------------------
# Two-Phase Ground-Glued Transition Builder (ZERO Floating Mid-Transition!)
# ---------------------------------------------------------------------------
def _make_two_phase_in(fk, flat_start_pose, flat_mid_pose, lift_pose_fn,
                       length=2.2, split=0.60, steps=44):
    """Phase 1 (0..split): coils 100% FLAT on y = 0.0 from flat_start_pose -> flat_mid_pose (pure Y yaw, ZERO float!).
    Phase 2 (split..1): rear ring stays glued flat on y = 0.0 while lift_pose_fn(u) raises forebody upright!"""
    def pose_at(t):
        u = t / length
        if u <= split:
            f = ease(u / split)
            p = _lerp_pose(flat_start_pose, flat_mid_pose, f)
            fk.ground(p, target_y=0.02)
            return p
        f = ease((u - split) / (1.0 - split))
        return lift_pose_fn(f)

    return build_clip(length, pose_at, steps, loop=False)


def _make_two_phase_out(fk, flat_end_pose, flat_mid_pose, lift_pose_fn,
                        length=2.2, split=0.40, steps=44):
    """Exact reverse: Phase 1 (0..split) lowers forebody cleanly onto the flat ground ring;
    Phase 2 (split..1) unspools 100% FLAT on y = 0.0 back into flat_end_pose!"""
    def pose_at(t):
        u = t / length
        if u <= split:
            f = 1.0 - ease(u / split)
            return lift_pose_fn(f)
        f = ease((u - split) / (1.0 - split))
        p = _lerp_pose(flat_mid_pose, flat_end_pose, f)
        fk.ground(p, target_y=0.02)
        return p

    return build_clip(length, pose_at, steps, loop=False)


# ---------------------------------------------------------------------------
# Rest, Sense, Strike, Yawn & Death Clips
# ---------------------------------------------------------------------------
def _make_idle_clip(length=4.0, steps=64):
    def pose_at(t):
        ph = (t / length) % 1.0
        p = _idle_base_pose()
        scan = math.sin(ph * 2.0 * math.pi)
        p["head"]["rotation"][1] += scan * 4.5
        p["head"]["rotation"][0] += math.sin(ph * 4.0 * math.pi) * 1.2
        p["neck_1"]["rotation"][1] += scan * 2.5
        _set_eyes(p, dilate=1.0 + 0.12 * math.sin(ph * 2.0 * math.pi))
        _apply_tongue_flick(p, t, start=1.55, dur=0.62, reach=6.4, beats=2.5, pitch_bias=-16.0)
        return p

    return build_clip(length, pose_at, steps, loop=True)


def _make_tongue_flick_clip(length=0.95, steps=38):
    def pose_at(t):
        u = t / length
        p = _idle_base_pose()
        lift = pulse(t, 0.04, 0.18, 0.50, 0.22)
        tilt = math.sin(u * math.pi * 2.0) * lift
        p["neck_2"]["rotation"][0] -= 6.0 * lift
        p["neck_1"]["rotation"][0] -= 4.5 * lift
        p["head"]["rotation"][0] += 8.5 * lift
        p["head"]["rotation"][1] += tilt * 6.0
        p["head"]["rotation"][2] += tilt * 4.0
        _set_eyes(p, dilate=1.18 * lift + (1.0 - lift))
        _apply_tongue_flick(p, t, start=0.14, dur=0.62, reach=7.0, beats=2.5)
        return p

    return build_clip(length, pose_at, steps, loop=False)


def _make_strike_lunge_clip(fk, length=1.25, steps=36):
    def pose_at(t):
        p = _idle_base_pose()
        coil = ramp(t, [(0.0, 0.0), (0.30, 1.0), (0.46, 0.0), (1.25, 0.0)])
        lunge = ramp(t, [(0.0, 0.0), (0.28, 0.0), (0.50, 1.0), (0.66, 0.85), (1.25, 0.0)])
        gape = ramp(t, [(0.0, 0.0), (0.28, 0.0), (0.46, 1.0), (0.56, 0.12), (0.76, 0.0), (1.25, 0.0)])
        recoil_h = ramp(t, [(0.0, 0.0), (0.26, 1.0), (0.52, 0.70), (1.20, 0.0)])

        p1 = -22.0 * coil - 12.0 * lunge
        p2 = -12.0 * coil - 6.0 * lunge
        p3 = 14.0 * coil + 8.0 * lunge
        p4 = 20.0 * coil + 10.0 * lunge

        b1_pos = list(p["body_1"]["position"])
        b1_pos[2] += 11.0 * coil - 14.5 * lunge
        p["body_1"]["position"] = b1_pos
        p["body_1"]["rotation"][0] = p1
        p["body_1"]["rotation"][1] = p["body_1"]["rotation"][1] * (1.0 - 0.75 * lunge) + 20.0 * coil

        for i, pitch in enumerate((p2, p3, p4)):
            b = BACK_BONES[i]
            p[b]["rotation"][0] = pitch
            p[b]["rotation"][1] *= (1.0 - 0.65 * lunge)
            if i == 0:
                p[b]["rotation"][1] -= 24.0 * coil
            elif i == 1:
                p[b]["rotation"][1] += 20.0 * coil

        lead = p["body_1"]["rotation"][1]
        p["neck_2"]["rotation"] = [10.0 * coil - 6.0 * lunge, -lead * 0.45 - 18.0 * coil, 0.0]
        p["neck_1"]["rotation"] = [-16.0 * coil - 4.0 * lunge, -lead * 0.35 + 16.0 * coil, 0.0]
        head_rx = -(p1 + p["neck_2"]["rotation"][0] + p["neck_1"]["rotation"][0]) - 10.0 * gape
        p["head"]["rotation"] = [head_rx, -lead * 0.20, 0.0]
        p["jaw"]["rotation"] = [64.0 * gape, 0.0, 0.0]

        _set_eyes(p, dilate=1.0 + 1.0 * max(coil, lunge), brow_pitch=7.0 * recoil_h, brow_roll=5.0 * recoil_h)
        fk.ground(p, target_y=0.02)
        return p

    c = build_clip(length, pose_at, steps, loop=False)
    c["timeline"] = {"0.5": "hit"}
    return c


def _make_gape_yawn_clip(fk, length=2.4, steps=36):
    def pose_at(t):
        p = _idle_base_pose()
        lift = pulse(t, 0.12, 0.45, 0.90, 0.45)
        yawn = pulse(t, 0.35, 0.45, 0.55, 0.42)
        realign = math.sin(max(0.0, (t - 0.55) / 0.95) * math.pi * 2.0) * yawn

        p["body_1"]["rotation"][0] = -10.0 * lift
        p["body_2"]["rotation"][0] = 4.0 * lift
        p["body_3"]["rotation"][0] = 6.0 * lift

        p["neck_2"]["rotation"][0] -= 10.0 * lift
        p["neck_1"]["rotation"][0] -= 8.0 * lift
        p["head"]["rotation"][0] += 10.0 * lift - 12.0 * yawn
        p["jaw"]["rotation"] = [66.0 * yawn, 4.0 * realign, 0.0]

        _set_eyes(p, dilate=1.0 + 0.35 * yawn, brow_pitch=-2.0 * yawn)
        _apply_tongue_flick(p, t, start=1.82, dur=0.52, reach=6.4, beats=2)
        fk.ground(p, target_y=0.02)
        return p

    return build_clip(length, pose_at, steps, loop=False)


def _make_death_clip(fk, length=1.8, steps=30):
    def pose_at(t):
        p = _idle_base_pose()
        spasm = pulse(t, 0.0, 0.16, 0.12, 0.25)
        slump = ramp(t, [(0.0, 0.0), (0.35, 0.15), (1.35, 1.0), (1.8, 1.0)])

        p["body_1"]["rotation"][0] = -8.0 * spasm
        p["body_2"]["rotation"][0] = 8.0 * spasm
        p["neck_2"]["rotation"][0] = -8.0 * spasm + 4.0 * slump
        p["neck_1"]["rotation"][0] = -6.0 * spasm + 2.0 * slump
        p["neck_1"]["rotation"][1] += 12.0 * slump
        p["head"]["rotation"][0] = 6.0 * spasm + 4.0 * slump
        p["head"]["rotation"][1] += 14.0 * slump
        p["head"]["rotation"][2] = 24.0 * slump
        p["jaw"]["rotation"] = [28.0 * spasm + 16.0 * slump, 0.0, 0.0]
        p["tongue_base"]["position"] = [0.0, 0.0, -4.4 * slump]
        p["tongue_base"]["rotation"] = [12.0 * slump, 6.0 * slump, 0.0]
        p["tongue_fork"]["rotation"] = [18.0 * slump, 10.0 * slump, 0.0]
        p["tongue_tip_left"]["rotation"] = [16.0 * slump, 16.0 * slump, 0.0]
        p["tongue_tip_right"]["rotation"] = [20.0 * slump, -12.0 * slump, 0.0]
        _set_eyes(p, dilate=1.9 * slump + (1.0 - slump))
        fk.ground(p, target_y=0.02)
        return p

    return build_clip(length, pose_at, steps, loop="hold")


def build_all_clips(bones):
    """Builds all 21 African Rock Python clips and returns (clips_dict, gait_speeds_px_per_sec)."""
    fk = _FKGrounder(bones)
    clips = {}
    speeds = {}

    idle0 = _idle_base_pose()
    coil_flat = _coil_rest_pose(fk, ph=0.0, t=0.0, with_flick=False, lift=0.0)
    coil0 = _coil_rest_pose(fk, ph=0.0, t=0.0, with_flick=False, lift=1.0)
    constrict_flat = _constrict_pose(fk, ph=0.0, climb_f=0.0)
    constrict0 = _constrict_pose(fk, ph=0.0, climb_f=1.0)
    hiss_flat = _alert_hiss_pose(fk, ph=0.0, t=0.0, with_feint=False, stance=0.0)
    hiss0 = _alert_hiss_pose(fk, ph=0.0, t=0.0, with_feint=False, stance=1.0)
    turret_flat = _alert_turret_pose(fk, ph=0.0, t=0.0, with_hiss=False, rise_f=0.0)
    turret0 = _alert_turret_pose(fk, ph=0.0, t=0.0, with_hiss=False, rise_f=1.0)

    for lbl, pose in (("coil_rest", coil0), ("constrict", constrict0),
                      ("alert_hiss", hiss0), ("alert_turret", turret0)):
        ov, bname = fk.head_body_overlap(pose)
        max_ry = max(abs(pose[f"body_{i}"]["rotation"][1]) for i in range(2, 17))
        max_rx = max(abs(pose[f"body_{i}"]["rotation"][0]) for i in range(2, 17))
        print(f"  check [{lbl:12s}]: head_ov={ov:+.2f} px ({bname or 'none'}), max_mid_ry={max_ry:.1f} deg, max_mid_rx={max_rx:.1f} deg")

    # Core rest & sensing (2-phase ground-glued coil_in / coil_out -> ZERO floating!)
    clips["idle"] = _make_idle_clip()
    clips["coil_in"] = _make_two_phase_in(
        fk, idle0, coil_flat, lambda f: _coil_rest_pose(fk, 0.0, 0.0, False, lift=f),
        length=2.0, split=0.72, steps=40,
    )
    clips["coil_rest"] = build_clip(4.8, lambda t: _coil_rest_pose(fk, (t / 4.8) % 1.0, t, True, 1.0), 64, loop=True)
    clips["coil_out"] = _make_two_phase_out(
        fk, idle0, coil_flat, lambda f: _coil_rest_pose(fk, 0.0, 0.0, False, lift=f),
        length=2.0, split=0.28, steps=40,
    )
    clips["tongue_flick"] = _make_tongue_flick_clip()

    # Locomotion (3 serpenoid ground-track gaits + hydrodynamic surface swim)
    clips["slither"], speeds["slither"] = _make_slither_clip(
        length=2.0, alpha_deg=38.0, wavelength=72.0, steps=44,
        head_lift=1.0, brow_pitch=0.0, pupil_dilate=1.0, flick_at=0.72,
    )
    clips["slither_prowl"], speeds["slither_prowl"] = _make_slither_clip(
        length=2.8, alpha_deg=26.0, wavelength=72.0, steps=48,
        head_lift=0.55, brow_pitch=4.5, pupil_dilate=1.35, flick_at=1.20,
    )
    clips["slither_fast"], speeds["slither_fast"] = _make_slither_clip(
        length=1.25, alpha_deg=48.0, wavelength=72.0, steps=28,
        head_lift=1.35, brow_pitch=3.0, pupil_dilate=1.25, flick_at=None,
    )
    clips["swim"] = _make_swim_clip()

    # Threat 1 (Open Ground): 100%-flat trunk S-Coil Hiss & Mock-Strike Feint (ZERO joint cut-open!)
    clips["alert_hiss_in"] = _make_two_phase_in(
        fk, idle0, hiss_flat, lambda f: _alert_hiss_pose(fk, 0.0, 0.0, False, stance=f),
        length=1.4, split=0.55, steps=32,
    )
    clips["alert_hiss"] = build_clip(2.8, lambda t: _alert_hiss_pose(fk, (t / 2.8) % 1.0, t, True, 1.0), 42, loop=True)
    clips["alert_hiss_out"] = _make_two_phase_out(
        fk, idle0, hiss_flat, lambda f: _alert_hiss_pose(fk, 0.0, 0.0, False, stance=f),
        length=1.4, split=0.45, steps=32,
    )

    # Threat 2 (Coiled Fortress): Head-First Defensive Turret In & Watchful Uncoil-First Turret Out!
    clips["alert_turret_in"] = _make_turret_in_clip(fk, idle0, turret0, length=2.0, steps=44)
    clips["alert_turret"] = build_clip(3.0, lambda t: _alert_turret_pose(fk, (t / 3.0) % 1.0, t, True, 1.0), 38, loop=True)
    clips["alert_turret_out"] = _make_turret_out_clip(fk, idle0, turret0, length=2.0, steps=44)

    # Predation & jaw stretch (2-phase ground-glued constrict_in / constrict_out -> ZERO floating!)
    clips["strike_lunge"] = _make_strike_lunge_clip(fk)
    clips["constrict_in"] = _make_two_phase_in(
        fk, idle0, constrict_flat, lambda f: _constrict_pose(fk, 0.0, climb_f=f),
        length=2.2, split=0.55, steps=44,
    )
    clips["constrict"] = build_clip(2.6, lambda t: _constrict_pose(fk, (t / 2.6) % 1.0, 1.0), 36, loop=True)
    clips["constrict_out"] = _make_two_phase_out(
        fk, idle0, constrict_flat, lambda f: _constrict_pose(fk, 0.0, climb_f=f),
        length=2.2, split=0.45, steps=44,
    )
    clips["gape_yawn"] = _make_gape_yawn_clip(fk)

    # Terminal
    clips["death"] = _make_death_clip(fk)
    return clips, speeds


def build_body_plan(bones, speeds):
    bone_map = {b["name"]: b["name"] for b in bones}
    body_bones = [f"body_{i}" for i in range(1, 19)]
    return {
        "model": "african_rock_python",
        "about": (
            "African Rock Python (Python sebae) body plan (legless family; first snake). "
            "Base 1.0x = 8.0 blocks (128.0 px at 16 px = 1 block), Hero Heavy (~14.5:1) 28-segment constrictor "
            "scaling in-game from 4.0b (0.50x juvenile) through 6-9b (adults) up to 12.0b (1.50x ancient giant). "
            "Includes both approved threat postures: alert_hiss (open-ground S-coil feint) and alert_turret (coiled fortress)."
        ),
        "family": "legless",
        "root": "root",
        "forebody": "body_1",
        "head": {
            "bone": "head",
            "jaws": ["jaw"],
        },
        "chain": CHAIN_HEAD_TO_TAIL,
        "legs": {},
        "bones": bone_map,
        "postures": {
            "about": "Posture state machine (ClipMap): 2-phase ground-glued transitions across coiled, open hiss-feint, turret coil, and constriction.",
            "standing": {"hold": "idle"},
            "coiled": {"hold": "coil_rest", "down": "coil_in", "up": ["coil_out"]},
            "alert_hiss": {"hold": "alert_hiss", "down": "alert_hiss_in", "up": ["alert_hiss_out"]},
            "alert_turret": {"hold": "alert_turret", "down": "alert_turret_in", "up": ["alert_turret_out"]},
            "constricting": {"hold": "constrict", "down": "constrict_in", "up": ["constrict_out"]},
        },
        "gaits": {
            "about": "Zero-skid Hirose serpenoid ground-track gaits (model px/s at 1.0x = 8b; 16 px = 1 block).",
            "order": ["slither_prowl", "slither", "slither_fast"],
            "slither_prowl": {"speed": round(speeds["slither_prowl"] / 16.0, 3)},
            "slither": {"speed": round(speeds["slither"] / 16.0, 3)},
            "slither_fast": {"speed": round(speeds["slither_fast"] / 16.0, 3)},
        },
        "checks": {
            "about": "Offline checks for tools/clip_check.py (blend 12 ticks = 0.60 s natural for an 8-block giant python).",
            "px": 0.0625,
            "blend": 12,
            "water": ["swim"],
            "surface": 4.5,
            "surface_marks": [
                {"label": "snout", "bone": "head", "at": [0.0, 3.0, -64.0]},
                {"label": "midbody", "bone": "body_8", "at": [0.0, 7.5, -14.0]},
                {"label": "tail", "bone": "tail_8", "at": [0.0, 0.9, 64.0]},
            ],
            "wave": ["swim"],
            "walks": {k: round(v, 3) for k, v in speeds.items()},
            "walk_clips": ["slither", "slither_prowl", "slither_fast"],
            "body_bones": body_bones,
            "hide_in": ["head", "jaw"],
            "hidden_at_rest": ["tongue_base", "tongue_fork", "tongue_tip_left", "tongue_tip_right"],
            "jaw": {"bone": "jaw", "flag_below": -0.5},
            "reach": [
                {
                    "clip": "tongue_flick",
                    "bone": "tongue_tip_left",
                    "past_z": -64.0,
                    "past_label": "snout",
                    "label": "forked tongue",
                }
            ],
            "switches": [
                ["idle", "slither"],
                ["slither", "idle"],
                ["idle", "slither_prowl"],
                ["slither_prowl", "idle"],
                ["slither_prowl", "slither"],
                ["slither", "slither_prowl"],
                ["slither", "slither_fast"],
                ["slither_fast", "slither"],
                ["idle", "tongue_flick"],
                ["tongue_flick", "idle"],
                ["idle", "strike_lunge"],
                ["strike_lunge", "idle"],
                ["strike_lunge", "constrict_in"],
                ["idle", "gape_yawn"],
                ["gape_yawn", "idle"],
                ["slither", "swim"],
                ["swim", "slither"],
                ["idle", "death"],
            ],
        },
    }
