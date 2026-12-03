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


def _unwrap_clip_rotations(clip_data):
    """Unwraps per-bone Euler rotation tracks across consecutive keyframes so no joint can ever
    spin 360 deg across the +-180 deg branch cut during GeckoLib linear keyframe interpolation."""
    for chans in clip_data.get("bones", {}).values():
        rot = chans.get("rotation")
        if not rot or len(rot) < 2:
            continue
        keys = sorted(rot.keys(), key=float)
        prev = list(rot[keys[0]])
        for k in keys[1:]:
            cur = list(rot[k])
            for ax in range(3):
                while cur[ax] - prev[ax] > 180.0:
                    cur[ax] -= 360.0
                while cur[ax] - prev[ax] < -180.0:
                    cur[ax] += 360.0
            rot[k] = [round(v, 3) for v in cur]
            prev = cur
    return clip_data


def _empty_pose():
    """Baseline zero-channel pose across core bones so GeckoLib blends never reset unkeyed channels."""
    p = {
        "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
        "body_1": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0]},
        "neck_2": {"rotation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0]},
        "neck_1": {"rotation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0]},
        "head": {"rotation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0]},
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


def _apply_rib_breath(p, breath_fn, t, railed=False, max_x=0.12, max_y=0.045, throat_flare=0.0):
    """Cascading heavyweight python lung/rib inflation wave down body_1..body_13 (plus optional throat hiss flare)
    using exact child/parent scale ratios so world scale never compounds down the spine and head/body_14..tail_8
    stay strictly 1.000x! In railed clips (alert_hiss), keeps scaleY=1.0 because RailedBody owns scaleY."""
    # Desired WORLD scales for body_1..body_14 (body_14 returns cleanly to 1.000!)
    wx = [1.0] * 15
    wy = [1.0] * 15
    for idx in range(1, 14):
        u = (idx - 1) / 12.0
        env = math.sin(u * math.pi) ** 0.75
        lag_t = t - idx * 0.032
        b = max(0.0, breath_fn(lag_t)) * env
        wx[idx] = 1.0 + max_x * b
        wy[idx] = 1.0 if railed else (1.0 + max_y * b)
    # body_1 is under root (world=1.0); body_2..body_14 divide out their parent's world scale!
    p["body_1"]["scale"] = [wx[1], wy[1], 1.0]
    for idx in range(2, 15):
        p[f"body_{idx}"]["scale"] = [wx[idx] / wx[idx - 1], wy[idx] / wy[idx - 1], 1.0]
    # Forward chain: body_1 -> neck_2 -> neck_1 -> head (head stays strictly 1.000x!)
    wn2_x = 1.0 + 0.11 * throat_flare
    wn2_y = 1.0 if railed else (1.0 + 0.045 * throat_flare)
    wn1_x = 1.0 + 0.08 * throat_flare
    wn1_y = 1.0 if railed else (1.0 + 0.035 * throat_flare)
    p["neck_2"]["scale"] = [wn2_x / wx[1], wn2_y / wy[1], 1.0]
    p["neck_1"]["scale"] = [wn1_x / wn2_x, wn1_y / wn2_y, 1.0]
    p["head"]["scale"] = [1.0 / wn1_x, 1.0 / wn1_y, 1.0]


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
# THREAT 1 (Open Ground): alert_hiss — SnakeRail-Grade Towering S-Hook Hiss & Bluff-Feint!
#   - Built to shine BOTH on Fable 5.2's SnakeRail (railed=True: rail owns body_1..tail_8 yaw,
#     clip owns body_1..3 counter-balanced rear-up pitch, rib-flare scaleX, and full 3-axis
#     cocked S-hook neck_2/neck_1/head!) AND in offline viewers (muscular grounded S-coil).
#   - body_1 pitches up (-11 deg base) while body_2 (+7) & body_3 (+4) cancel pitch back to 0 deg
#     so body_4..tail_8 stay 100% flush with the terrain rail (zero digging, zero bread-slicing!).
#   - 5.60 s non-repetitive 2-beat loop: heavy rib-inflation + explosive bluff-feint hiss at
#     exact tick 26 (1.30 s, syncing with RockPythonEntity CAT_HISS) -> asymmetric hood shift +
#     high-alert tongue flick -> simmering warning puff.
# ---------------------------------------------------------------------------
def _build_hiss_anchor():
    """Precomputes a 100%-flat muscular S-curve for alert_hiss aligned with idle's exact phase
    so idle <-> alert_hiss <-> strike_lunge transitions stay super tight and NEVER cross a yaw flip!"""
    # Exact same phase=0.0 serpenoid as _idle_base_pose (just slightly tighter & bolder for combat!)
    s = serpenoid_slither(0.0, BACK_CHORDS, alpha_deg=34.0, wavelength=74.0)
    dx, _, dz = s["root_offset"]
    p0 = [BODY1_REST_PIV[0] + dx, 2.852, BODY1_REST_PIV[2] + dz]
    pts = [list(p0)]
    cum = s["lead_yaw"]
    for i, L in enumerate(BACK_CHORDS):
        if i > 0:
            cum += s["local_yaws"][i - 1]
        r = math.radians(cum)
        prev = pts[-1]
        pts.append([prev[0] + math.sin(r) * L, 2.852, prev[2] + math.cos(r) * L])
    return pts


_HISS_FLAT_BACK = _build_hiss_anchor()


def _hiss_breath_curve(t, length=5.6):
    """Organic 2-breath rib-inflation cycle over 5.60 s (zero at t=0 and t=length for exact seams!)."""
    tm = t % length
    b1 = pulse(tm, 0.14, 0.86, 0.34, 0.92)
    b2 = 0.68 * pulse(tm, 3.65, 0.72, 0.38, 0.78)
    return min(1.0, b1 + b2)


def _rot_x_mat(deg):
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return ((1.0, 0.0, 0.0), (0.0, c, -s), (0.0, s, c))


def _alert_hiss_pose(fk, ph=0.0, t=0.0, with_feint=True, stance=1.0):
    """SnakeRail-grade open-ground threat (5.60 s living 2-beat loop):
      - Towering elevated forebody rear (+8.2 px head height, 2.5x taller than v10!)
      - Exact 3D matrix-cancelled forebody pitch (w0 -> w1 -> w_flat) so body_3..tail_8 stay
        100.000% flat on y=2.852 (ZERO residual tilt, ZERO ground dip, ZERO tail jump on switch!)
      - Cascading muscular rib-inflation (scaleX up to 1.135x) + throat hiss flare
      - Dynamic asymmetric S-hook neck shifting left/right + explosive bluff-feint at tick 26 (1.30 s)!"""
    L = 5.6
    tm = (t % L) if with_feint else 0.0
    if with_feint:
        cock1 = pulse(tm, 0.20, 0.72, 0.16, 0.30)
        feint = pulse(tm, 1.06, 0.18, 0.14, 0.38)
        hiss1 = pulse(tm, 0.92, 0.24, 0.62, 0.44)
        hook_shift = ramp(tm, [
            (0.00, 1.00), (0.95, 1.18), (1.28, 0.10), (1.72, 0.95),
            (2.55, 0.75), (3.45, -0.78), (4.20, -0.88), (4.75, 0.45), (5.60, 1.00),
        ])
        hiss2 = pulse(tm, 4.18, 0.28, 0.44, 0.42)
        breath = _hiss_breath_curve(tm, L)
        head_tilt = ramp(tm, [
            (0.00, -3.5), (1.00, -6.0), (1.30, -8.5), (1.90, -3.0),
            (2.90, 5.5), (3.65, 7.5), (4.45, -5.0), (5.60, -3.5),
        ])
    else:
        cock1 = feint = hiss1 = hiss2 = breath = 0.0
        hook_shift = 1.0
        head_tilt = -3.5

    # Keep body_1..tail_8 rock-still on the flat muscular S-curve (RailedBody owns body yaw in-game anyway!).
    # Keeping trunk yaw static guarantees 0.0 px tail swing during feints and 0-flag alert_hiss <-> alert_hiss_out blends!
    back_pts = _HISS_FLAT_BACK

    # Exact 3D matrix-cancelled forebody rear-up:
    # body_1 pitches up by rear_b1, body_2 transitions halfway, and body_3..tail_8 return to EXACT
    # world-flat w_back[2..] with ZERO non-commutative Euler tilt!
    p = _empty_pose()
    p0 = back_pts[0]
    p["body_1"]["position"] = [
        p0[0] - BODY1_REST_PIV[0],
        p0[1] - BODY1_REST_PIV[1],
        p0[2] - BODY1_REST_PIV[2],
    ]
    w_back = [_upright_frame(vsub(back_pts[i + 1], back_pts[i])) for i in range(len(BACK_CHORDS))]
    rear_b1 = (-10.0 - 1.8 * cock1 + 3.6 * feint - 0.8 * breath) * stance
    w0 = mat_mul(w_back[0], _rot_x_mat(-rear_b1))
    w1 = mat_mul(w_back[1], _rot_x_mat(-rear_b1 * 0.35))
    w_all = [w0, w1] + w_back[2:]

    p["body_1"]["rotation"] = mat_to_rot(w_all[0])
    for i, bn in enumerate(BACK_BONES):
        p[bn]["rotation"] = mat_to_rot(mat_mul(transpose(w_all[i]), w_all[i + 1]))

    # Sculpted 3-axis cocked S-hook on neck_2 -> neck_1 -> head (100% preserved by RailedBody when stopped!)
    lead = p["body_1"]["rotation"][1]
    n2_rx = (-23.0 - 5.5 * cock1 + 17.0 * feint - 2.0 * breath) * stance + (-4.0) * (1.0 - stance)
    n1_rx = (11.5 + 3.5 * cock1 - 11.0 * feint) * stance + (-2.0) * (1.0 - stance)
    hd_rx = -(rear_b1 + n2_rx + n1_rx) + (5.5 - 10.5 * feint - 3.5 * hiss1 - 2.0 * hiss2) * stance + 6.0 * (1.0 - stance)

    hook_amp = 25.0 * hook_shift * stance
    n2_ry = -lead * 0.44 + hook_amp
    n1_ry = -lead * 0.36 - hook_amp * 1.52
    hd_ry = -lead * 0.20 + hook_amp * 0.52

    p["neck_2"]["rotation"] = [n2_rx, n2_ry, -2.5 * hook_shift * stance]
    p["neck_1"]["rotation"] = [n1_rx, n1_ry, 2.5 * hook_shift * stance]
    p["head"]["rotation"] = [hd_rx, hd_ry, head_tilt * stance]

    # Deep Crimson Vault threat hiss gape & throat flare
    jaw_open = (26.0 * hiss1 + 26.0 * feint + 24.0 * hiss2) * stance
    p["jaw"]["rotation"] = [min(56.0, jaw_open), 0.0, 0.0]

    # Cascading muscular rib-inflation (scaleX only so RailedBody's low-roof scaleY never clashes!)
    if with_feint and stance > 0.01:
        _apply_rib_breath(
            p,
            lambda tt: _hiss_breath_curve(tt, L) * stance,
            tm,
            railed=True,
            max_x=0.135,
            throat_flare=max(hiss1, 0.7 * hiss2) * stance,
        )

    _set_eyes(
        p,
        dilate=1.0 + (0.55 + 0.38 * max(feint, hiss1, 0.6 * hiss2)) * stance,
        brow_pitch=(7.0 + 3.0 * max(hiss1, feint)) * stance,
        brow_roll=(5.0 + 1.5 * max(hiss1, feint)) * stance,
    )
    if with_feint:
        _apply_tongue_flick(p, tm, start=3.05, dur=0.64, reach=7.2, beats=2.5, pitch_bias=-4.0)
    fk.ground(p, target_y=0.06)
    return p


def _make_hiss_in_clip(fk, idle0, hiss_flat, length=1.25, steps=34):
    """Urgent open-ground threat whip-up: snaps forebody into elevated S-hook fast with a sharp
    defensive hiss crack while tightening ground S-coils smoothly underneath."""
    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return idle0
        if u >= 1.0:
            return _alert_hiss_pose(fk, 0.0, 0.0, False, stance=1.0)
        # Rear up rapidly (u=0.05..0.68) while flat coil tightens underneath (u=0..0.75)
        coil_f = ease(min(1.0, u / 0.75))
        stance_f = ease(max(0.0, min(1.0, (u - 0.08) / 0.68)))
        p_flat = _lerp_pose(idle0, hiss_flat, coil_f)
        p_hi = _alert_hiss_pose(fk, 0.0, 0.0, False, stance=stance_f)
        # Blend flat back chain cleanly from idle -> hiss_flat while layering the towering S-hook stance
        p = _lerp_pose(p_flat, p_hi, ease(min(1.0, u / 0.55)))
        # Keep head/neck/body_1..3 strictly driven by stance_f for crisp defensive rear-up
        for bn in ("body_1", "body_2", "body_3", "neck_2", "neck_1", "head"):
            if bn in ("body_1", "body_2", "body_3"):
                p[bn]["rotation"][0] = p_hi[bn]["rotation"][0]
                p[bn]["rotation"][2] = p_hi[bn]["rotation"][2]
            else:
                p[bn]["rotation"] = list(p_hi[bn]["rotation"])
        # Quick initial warning hiss-crack mid-rise
        crack = pulse(t, 0.34, 0.16, 0.22, 0.28)
        p["jaw"]["rotation"] = [18.0 * crack, 0.0, 0.0]
        _set_eyes(p, dilate=1.0 + 0.55 * stance_f + 0.20 * crack,
                  brow_pitch=7.0 * stance_f + 2.0 * crack, brow_roll=5.0 * stance_f)
        fk.ground(p, target_y=0.06)
        return p

    return build_clip(length, pose_at, steps, loop=False)


def _make_hiss_out_clip(fk, idle0, hiss_flat, length=1.30, steps=34):
    """Reluctant watchful stand-down: keeps head elevated & glaring while coils relax, then lowers
    smoothly into idle with a cautious parting tongue flick."""
    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return _alert_hiss_pose(fk, 0.0, 0.0, False, stance=1.0)
        if u >= 1.0:
            return idle0
        stance_f = 1.0 - ease(max(0.0, min(1.0, (u - 0.14) / 0.74)))
        coil_f = 1.0 - ease(min(1.0, u / 0.85))
        p_flat = _lerp_pose(idle0, hiss_flat, coil_f)
        p_hi = _alert_hiss_pose(fk, 0.0, 0.0, False, stance=stance_f)
        p = _lerp_pose(p_flat, p_hi, stance_f)
        for bn in ("body_1", "body_2", "body_3", "neck_2", "neck_1", "head"):
            if bn in ("body_1", "body_2", "body_3"):
                p[bn]["rotation"][0] = p_hi[bn]["rotation"][0]
                p[bn]["rotation"][2] = p_hi[bn]["rotation"][2]
            else:
                p[bn]["rotation"] = list(p_hi[bn]["rotation"])
        _apply_tongue_flick(p, t, start=0.52, dur=0.56, reach=6.4, beats=2.0, pitch_bias=-10.0)
        fk.ground(p, target_y=0.06)
        return p

    return build_clip(length, pose_at, steps, loop=False)


# ---------------------------------------------------------------------------
# THREAT 2 (Coiled Fortress): alert_turret — SnakeRail-Grade Living 8.0 s Fortress Showpiece!
#   - Organic slightly-oval 2-tier heavy fortress ring (100% flat grounded body_8..tail_8)
#   - Towering +11.4 px cocked double-S ambush arch (head hovers ~1.05 blocks high over rim!)
#   - Phase-lagged wave-drawn coiling in alert_turret_in & tail-led unspooling in alert_turret_out
#     (NO mechanical windshield-wiper sweep!)
#   - Non-repetitive 8.00 s 3-beat living performance:
#       Beat 1 (0.00-2.75 s): Heavy lung inflation + fierce 38-deg crimson-vault hiss (peak tick 22!)
#       Beat 2 (2.75-5.20 s): Asymmetric predator stalk-weave + curious head-tilt + stereo tongue flick
#       Beat 3 (5.20-8.00 s): Low target-lock spring compression + explosive 48-deg bluff-strike snap
#                             + watchful recovery tongue flick + subtle agitated tail-tip grip!
# ---------------------------------------------------------------------------
def _turret_ring_geometry(rise_f=1.0):
    """Organic 2-tier defensive fortress geometry parameterized by rise_f in [0, 1]:
      - rise_f = 0.0: 100% FLAT slightly-oval heavy ground ring (every segment y = 2.852)
      - rise_f = 1.0: front 29 px rises +11.4 px into a towering cocked double-S ambush arch
        while body_8..tail_8 remain 100% grounded on y = 2.852!"""
    r0 = 13.5
    b_rate = 10.6 / (2.0 * math.pi)
    th0 = 0.42

    def base_curve(s):
        if s >= 0.0:
            th = th0 + s / 16.0
            # Subtle organic oval settling (+7% wider laterally) so coils feel heavy, not CAD-circular!
            oval = 1.0 + 0.07 * math.cos(2.0 * th - 0.55)
            r_flat = (r0 + b_rate * (s / 16.0)) * oval
            if s < 29.0:
                u = s / 29.0
                inward = 1.0 - smooth(u)
                r = r_flat * (1.0 - 0.56 * inward * rise_f)
                # Towering +11.4 px defensive rise with loaded S-hook pullback (+2.8 px Z, +1.8 px X)
                y = 2.852 + 11.4 * (inward ** 1.08) * rise_f
                z_pull = 2.8 * (inward ** 1.2) * rise_f
                x_hook = 1.8 * math.sin(inward * math.pi) * rise_f
                return [r * math.sin(th) + x_hook, y, -r * math.cos(th) + z_pull]
            return [r_flat * math.sin(th), 2.852, -r_flat * math.cos(th)]
        # Forward cocked S-neck (s < 0): rises over front rim and curves dead-forward (-Z)!
        u = -s
        oval0 = 1.0 + 0.07 * math.cos(2.0 * th0 - 0.55)
        r_start = r0 * oval0 * (1.0 - 0.56 * rise_f)
        x0 = r_start * math.sin(th0)
        z0 = -r_start * math.cos(th0) + 2.8 * rise_f
        y0 = 2.852 + 11.4 * rise_f
        fx = -math.cos(th0) * (1.0 - 0.88 * rise_f)
        fz = -math.sin(th0) * (1.0 - 0.88 * rise_f) - 1.0 * (0.88 * rise_f)
        fl = math.hypot(fx, fz) or 1.0
        fx, fz = fx / fl, fz / fl
        # Subtle predatory lateral S-arch in neck curving back straight toward -Z at head
        s_lat = -1.6 * math.sin(min(1.0, u / 10.0) * math.pi) * rise_f
        y = y0 + 2.5 * smooth(u / 9.5) * rise_f
        return [x0 + fx * u + s_lat, y, z0 + fz * u]

    back = _sample_chord_3d(base_curve, 0.0, BACK_CHORDS, direction=+1.0)
    fwd = _sample_chord_3d(base_curve, 0.0, FWD_CHORDS, direction=-1.0)
    cx = sum(q[0] for q in back[8:]) / len(back[8:])
    cz = sum(q[2] for q in back[8:]) / len(back[8:])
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
    fwd = [list(p0)]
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


def _poly_arclen_2d(pts):
    s = [0.0]
    for i in range(len(pts) - 1):
        s.append(s[-1] + math.hypot(pts[i + 1][0] - pts[i][0], pts[i + 1][1] - pts[i][1]))
    return s


def _poly_at_2d(pts, slen, s):
    if s <= 0.0:
        dx, dz = pts[1][0] - pts[0][0], pts[1][1] - pts[0][1]
        L = math.hypot(dx, dz) or 1e-6
        return [pts[0][0] + dx / L * s, pts[0][1] + dz / L * s]
    if s >= slen[-1]:
        dx, dz = pts[-1][0] - pts[-2][0], pts[-1][1] - pts[-2][1]
        L = math.hypot(dx, dz) or 1e-6
        ds = s - slen[-1]
        return [pts[-1][0] + dx / L * ds, pts[-1][1] + dz / L * ds]
    lo, hi = 0, len(slen) - 1
    while hi - lo > 1:
        mid = (lo + hi) >> 1
        if slen[mid] <= s:
            lo = mid
        else:
            hi = mid
    f = (s - slen[lo]) / max(1e-9, slen[hi] - slen[lo])
    return [pts[lo][0] + (pts[hi][0] - pts[lo][0]) * f, pts[lo][1] + (pts[hi][1] - pts[lo][1]) * f]


def _sample_track_back_chords(pts_2d, slen, s_head, ys):
    """Places 27 snake spine joints backward from s_head along a 2D ground polyline using exact
    3D BACK_CHORDS (accounting for vertical height delta dv so zero segments ever stretch!)."""
    s_cur = s_head
    p0 = _poly_at_2d(pts_2d, slen, s_cur)
    out = [[p0[0], ys[0], p0[1]]]
    for i, L in enumerate(BACK_CHORDS):
        dv = ys[i + 1] - ys[i]
        hl = math.sqrt(max(1e-4, L * L - dv * dv))
        lo, hi = s_cur - hl * 1.6, s_cur
        for _ in range(18):
            mid = 0.5 * (lo + hi)
            pt = _poly_at_2d(pts_2d, slen, mid)
            if math.hypot(pt[0] - out[-1][0], pt[1] - out[-1][2]) > hl:
                lo = mid
            else:
                hi = mid
        s_cur = 0.5 * (lo + hi)
        pt = _poly_at_2d(pts_2d, slen, s_cur)
        out.append([pt[0], ys[i + 1], pt[1]])
    return out


def _build_turret_out_track():
    """Builds the continuous 2D ground rail for Watchful Forward Track-Unspool (alert_turret_out):
    tail_8 -> ... -> body_1 (exact TURRET spiral reversed) smoothly continuing forward out of the
    front of the coil along a cubic Hermite curve straight into IDLE[0]!"""
    turr_xz = [[q[0], q[2]] for q in _TURRET_BASE_BACK]
    idle_xz = [[q[0], q[2]] for q in _IDLE_BACK_PTS]
    p0 = turr_xz[0]
    t0x, t0z = turr_xz[0][0] - turr_xz[1][0], turr_xz[0][1] - turr_xz[1][1]
    t0l = math.hypot(t0x, t0z) or 1.0
    t0x, t0z = t0x / t0l, t0z / t0l
    itx, itz = idle_xz[0][0] - idle_xz[1][0], idle_xz[0][1] - idle_xz[1][1]
    itl = math.hypot(itx, itz) or 1.0
    itx, itz = itx / itl, itz / itl
    D = math.hypot(idle_xz[0][0] - p0[0], idle_xz[0][1] - p0[1])
    fwd_ext = []
    for k in range(1, 37):
        f = k / 36.0
        h00 = 2.0 * f ** 3 - 3.0 * f ** 2 + 1.0
        h10 = f ** 3 - 2.0 * f ** 2 + f
        h01 = -2.0 * f ** 3 + 3.0 * f ** 2
        h11 = f ** 3 - f ** 2
        x = h00 * p0[0] + h10 * t0x * D + h01 * idle_xz[0][0] + h11 * itx * D
        z = h00 * p0[1] + h10 * t0z * D + h01 * idle_xz[0][1] + h11 * itz * D
        fwd_ext.append([x, z])
    rev_turr = list(reversed(turr_xz))
    turr_len = _poly_arclen_2d(rev_turr)[-1]
    full_track = rev_turr + fwd_ext
    full_slen = _poly_arclen_2d(full_track)
    return full_track, full_slen, turr_len


_TURRET_OUT_TRACK, _TURRET_OUT_SLEN, _TURRET_OUT_S0 = _build_turret_out_track()


def _reconstruct_from_anchor(anchor_idx, anchor_xz, seg_yaws, ys):
    """Reconstructs exact 3D 27-point spine both FORWARD (anchor_idx -> 0) and BACKWARD
    (anchor_idx -> 26) around an anchored ground point anchor_xz so anchored coils stay planted!"""
    pts = [None] * (len(BACK_CHORDS) + 1)
    pts[anchor_idx] = [anchor_xz[0], ys[anchor_idx], anchor_xz[1]]
    # Forward: anchor_idx - 1 down to 0
    for i in range(anchor_idx - 1, -1, -1):
        L = BACK_CHORDS[i]
        dv = ys[i] - ys[i + 1]
        hl = math.sqrt(max(1e-4, L * L - dv * dv))
        r = math.radians(seg_yaws[i])
        nxt = pts[i + 1]
        pts[i] = [nxt[0] - math.sin(r) * hl, ys[i], nxt[2] - math.cos(r) * hl]
    # Backward: anchor_idx + 1 up to 26
    for i in range(anchor_idx, len(BACK_CHORDS)):
        L = BACK_CHORDS[i]
        dv = ys[i + 1] - ys[i]
        hl = math.sqrt(max(1e-4, L * L - dv * dv))
        r = math.radians(seg_yaws[i])
        prv = pts[i]
        pts[i + 1] = [prv[0] + math.sin(r) * hl, ys[i + 1], prv[2] + math.cos(r) * hl]
    return pts


def _unwrap_yaws(seg_yaws):
    out = [seg_yaws[0]]
    for a in seg_yaws[1:]:
        d = _wrap180(a - out[-1])
        out.append(out[-1] + d)
    return out


_IDLE_SEG_YAWS = _unwrap_yaws([
    math.degrees(math.atan2(_IDLE_BACK_PTS[i + 1][0] - _IDLE_BACK_PTS[i][0],
                            _IDLE_BACK_PTS[i + 1][2] - _IDLE_BACK_PTS[i][2]))
    for i in range(len(BACK_CHORDS))
])
_TURRET_SEG_YAWS = _unwrap_yaws([
    math.degrees(math.atan2(_TURRET_BASE_BACK[i + 1][0] - _TURRET_BASE_BACK[i][0],
                            _TURRET_BASE_BACK[i + 1][2] - _TURRET_BASE_BACK[i][2]))
    for i in range(len(BACK_CHORDS))
])


def _make_turret_in_clip(fk, idle0, turret0, length=2.4, steps=72):
    """Option 3 — Angry Concertina Recoil + Ground-Track Perimeter Tail-Tuck (ZERO windshield-wiper sweep!):
      - Phase 1 (0.00-0.46): Head snaps UP immediately (+11.4 px) locked onto -Z with a sharp 26-deg
        warning hiss-crack while the front half (body_1..body_12) concertina-recoils sharply BACKWARD
        around anchored midbody body_12 (rear body_13..tail_8 stays heavy & planted on the dirt!).
      - Phase 2 (0.36-1.00): Towering front fortress LOCKS high & glaring while body_13..tail_8 draws
        progressively forward along a tight serpentine perimeter track hugging the left flank of the coil
        (inner rear segments hug the coil first while outer tail trails like a heavy velvet rope!)."""
    anchor_idx = 12
    a_idle = (_IDLE_BACK_PTS[anchor_idx][0], _IDLE_BACK_PTS[anchor_idx][2])
    a_turr = (_TURRET_BASE_BACK[anchor_idx][0], _TURRET_BASE_BACK[anchor_idx][2])
    iys = [q[1] for q in _IDLE_BACK_PTS]
    tys = [q[1] for q in _TURRET_BASE_BACK]
    n_seg = len(BACK_CHORDS)

    # Local relative bends (dyaws) for idle & turret so Phase 2 curls around the coil perimeter tightly
    idle_dy = [_IDLE_SEG_YAWS[i] - _IDLE_SEG_YAWS[i - 1] for i in range(1, n_seg)]
    turr_dy = [_TURRET_SEG_YAWS[i] - _TURRET_SEG_YAWS[i - 1] for i in range(1, n_seg)]

    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return idle0
        if u >= 1.0:
            return turret0

        # 1. Head & front arch snap UP fast (0..0.34), holding menacing fortress height
        rise_f = ease(min(1.0, u / 0.34)) * 0.92 + ease(u) * 0.08
        # 2. Front half (0..11) concertina-recoils sharply back (0.04..0.52) while body_12 anchors gently
        front_f = ease(max(0.0, min(1.0, (u - 0.04) / 0.48)))
        # Anchor slides gently back as front folds, locking solidly by u = 0.56
        anc_f = ease(max(0.0, min(1.0, (u - 0.06) / 0.50)))
        ax = a_idle[0] + (a_turr[0] - a_idle[0]) * anc_f
        az = a_idle[1] + (a_turr[1] - a_idle[1]) * anc_f

        ys = [iys[i] + (tys[i] - iys[i]) * rise_f for i in range(len(tys))]

        # Reconstruct unwrapped absolute yaws outward from anchor_idx (12):
        #   - Forward (11..0): crisp concertina recoil fold into the towering right-hand fortress arch!
        #   - Backward (12..25): stays planted during Phase 1 (0..0.32), then curls progressively
        #     around the left flank with a live serpentine draw-in ripple (ZERO rigid stick sweep!)
        seg_yaws = [0.0] * n_seg
        # Anchor segment yaw (12): synced with front concertina fold so body_1 monotonically rises
        # 2.9 -> 83.0 deg and NEVER overshoots the +90 deg Euler gimbal singularity!
        c_anc = ease(max(0.0, min(1.0, (u - 0.04) / 0.50)))
        anc_delta = _wrap180(_TURRET_SEG_YAWS[anchor_idx] - _IDLE_SEG_YAWS[anchor_idx])
        seg_yaws[anchor_idx] = _IDLE_SEG_YAWS[anchor_idx] + anc_delta * c_anc

        # Forward segments (11 down to 0): rapid concertina compression into the towering fortress arch
        for i in range(anchor_idx - 1, -1, -1):
            frac_f = (anchor_idx - 1 - i) / float(anchor_idx)
            del_f = 0.03 + 0.05 * (1.0 - frac_f)
            cf = ease(max(0.0, min(1.0, (u - del_f) / 0.48)))
            dy = idle_dy[i] + (turr_dy[i] - idle_dy[i]) * cf
            seg_yaws[i] = seg_yaws[i + 1] - dy

        # Backward segments (13..25): planted in Phase 1, then progressive perimeter-hugging rope tuck!
        for i in range(anchor_idx + 1, n_seg):
            k_rel = (i - anchor_idx) / float(n_seg - 1 - anchor_idx)  # 0 at body_14, 1 at tail_8
            # Inner rear segments curl snugly against the coil wall FIRST (u=0.28..0.72),
            # while outer tail segments lag behind and glide smoothly into the front-left tuck (0.50..1.00)!
            del_r = 0.26 + 0.24 * (k_rel ** 1.05)
            span_r = max(0.32, 1.0 - del_r)
            cr = ease(max(0.0, min(1.0, (u - del_r) / span_r)))
            # Subtle serpentine muscular draw-in wave while sliding around the left flank (0 at endpoints!)
            wave_env = math.sin(cr * math.pi) * (0.4 + 0.6 * k_rel)
            serp = math.sin(u * 2.0 * math.pi * 1.5 - k_rel * 3.8) * 7.5 * wave_env
            dy = idle_dy[i - 1] + (turr_dy[i - 1] - idle_dy[i - 1]) * cr + serp
            seg_yaws[i] = seg_yaws[i - 1] + dy

        back_pts = _reconstruct_from_anchor(anchor_idx, (ax, az), seg_yaws, ys)

        # Forward S-neck snaps high & locked straight onto -Z immediately!
        fwd_raw = [list(back_pts[0])]
        for j in range(1, len(FWD_CHORDS) + 1):
            ir = _IDLE_FWD_REL[j]
            tr = _TURRET_FWD_REL[j]
            rx = ir[0] + (tr[0] - ir[0]) * front_f
            ry = ir[1] + (tr[1] - ir[1]) * rise_f
            rz = ir[2] + (tr[2] - ir[2]) * front_f
            fwd_raw.append([back_pts[0][0] + rx, back_pts[0][1] + ry, back_pts[0][2] + rz])
        fwd_pts = [fwd_raw[0]]
        for j, ch_L in enumerate(FWD_CHORDS):
            d = vsub(fwd_raw[j + 1], fwd_pts[-1])
            dl = vlen(d) or 1e-6
            fwd_pts.append([fwd_pts[-1][k] + d[k] * (ch_L / dl) for k in range(3)])

        p = _empty_pose()
        _apply_upright_3d_pose(
            p, back_pts, fwd_pts,
            head_dir=[0.0, -0.05 * rise_f, -1.0],
            head_pitch_add=-3.5 * rise_f * (1.0 - front_f),
        )
        # Sharp defensive warning hiss-crack right as the head snaps up!
        hiss_peek = pulse(t, 0.28, 0.16, 0.36, 0.36)
        p["jaw"]["rotation"] = [26.0 * hiss_peek, 0.0, 0.0]
        _apply_rib_breath(
            p,
            lambda tt: 0.72 * pulse(tt, 0.18, 0.38, 0.50, 0.65),
            t,
            railed=False,
            max_x=0.10,
            max_y=0.04,
            throat_flare=0.75 * hiss_peek,
        )
        _set_eyes(p, dilate=1.0 + 0.65 * rise_f + 0.18 * hiss_peek,
                  brow_pitch=7.0 * rise_f + 2.0 * hiss_peek, brow_roll=5.0 * rise_f)
        fk.ground(p, target_y=0.06)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=False))


def _make_turret_out_clip(fk, idle0, turret0, length=2.6, steps=78):
    """Option 3 — Watchful Forward Track-Unspool (PURE SnakeRail Flow — ZERO sideways broom-sweep!):
      - Phase 1 (0.00-0.50): Raised watchful head glides smoothly FORWARD over the front rim along
        _TURRET_OUT_TRACK while EVERY body segment from body_1 to tail_8 slides FORWARD through the
        exact spiral groove on the dirt (tail_8 literally travels along the spiral curve from front
        around the left flank to the back — 100% spine-tangent gliding!).
      - Phase 2 (0.42-1.00): Now that the front half is out ahead and the tail has cleared the front
        of the coil, the trailing back loop unrolls smoothly into IDLE along a gentle serpentine
        S-wave while the watchful head lowers and flicks its tongue!"""
    iys = [q[1] for q in _IDLE_BACK_PTS]
    tys = [q[1] for q in _TURRET_BASE_BACK]
    max_slide = _TURRET_OUT_SLEN[-1] - _TURRET_OUT_S0  # ~47.7 px forward glide right to IDLE[0]!
    n_seg = len(BACK_CHORDS)

    # Precompute the pure-track-glided pose at full forward slide (s_head = end of _TURRET_OUT_TRACK)
    # so Phase 2 smoothly unrolls ONLY the remaining trailing back curve into exact _IDLE_SEG_YAWS!
    glided_end = _sample_track_back_chords(_TURRET_OUT_TRACK, _TURRET_OUT_SLEN, _TURRET_OUT_SLEN[-1], iys)
    glided_yaws = _unwrap_yaws([
        math.degrees(math.atan2(glided_end[i + 1][0] - glided_end[i][0],
                                glided_end[i + 1][2] - glided_end[i][2]))
        for i in range(n_seg)
    ])
    # Align unwrapped branch of _IDLE_SEG_YAWS to match glided_yaws[0] so zero 360-deg jump!
    idle_aligned = list(_IDLE_SEG_YAWS)
    shift = round((glided_yaws[0] - idle_aligned[0]) / 360.0) * 360.0
    idle_aligned = [a + shift for a in idle_aligned]

    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return turret0
        if u >= 1.0:
            return idle0

        # Head stays elevated & watchful while first gliding out over the rim (0..0.52),
        # then lowers gracefully into grass-level slither/idle stance (0.48..0.94)!
        if u < 0.45:
            rise_f = 1.0 - 0.22 * ease(u / 0.45)
        else:
            rise_f = 0.78 * (1.0 - ease(min(1.0, (u - 0.45) / 0.50)))
        ys = [iys[i] + (tys[i] - iys[i]) * rise_f for i in range(len(tys))]

        # 1. Pure SnakeRail forward slide along _TURRET_OUT_TRACK (0.00 -> 0.88 reaches exact IDLE[0]!)
        slide_f = ease(min(1.0, u / 0.88))
        s_head = _TURRET_OUT_S0 + max_slide * slide_f
        track_pts = _sample_track_back_chords(_TURRET_OUT_TRACK, _TURRET_OUT_SLEN, s_head, ys)
        track_yaws = _unwrap_yaws([
            math.degrees(math.atan2(track_pts[i + 1][0] - track_pts[i][0],
                                    track_pts[i + 1][2] - track_pts[i][2]))
            for i in range(n_seg)
        ])
        # Keep unwrapped yaw continuity with idle_aligned[0]
        sh = round((idle_aligned[0] - track_yaws[0]) / 360.0) * 360.0
        track_yaws = [a + sh for a in track_yaws]

        # 2. Once tail has glided around the left flank (u > 0.36), smoothly unroll the trailing back
        #    curve from track_yaws -> idle_aligned (front aligns early, tail unrolls smoothly last
        #    with a subtle live serpentine S-ripple so it pours naturally onto the ground!)
        seg_yaws = []
        for i in range(n_seg):
            frac = i / float(n_seg - 1)  # 0 = body_1, 1 = tail_8
            # Front already follows track right to IDLE[0]; rear unrolls progressively u=0.34..1.00
            start_u = 0.32 + 0.16 * frac
            unroll_i = ease(max(0.0, min(1.0, (u - start_u) / max(0.28, 1.0 - start_u))))
            serp = math.sin(u * 2.0 * math.pi * 1.4 - frac * 4.2) * 5.5 * math.sin(unroll_i * math.pi) * frac
            seg_yaws.append(track_yaws[i] + (idle_aligned[i] - track_yaws[i]) * unroll_i + serp)

        # Reconstruct exact 3D chords anchored at the gliding head track_pts[0] (moves smoothly to IDLE[0]!)
        back_pts = _reconstruct_from_anchor(0, (track_pts[0][0], track_pts[0][2]), seg_yaws, ys)

        # Forward neck stays poised & forward-looking as it glides out over the coil rim
        fwd_raw = [list(back_pts[0])]
        for j in range(1, len(FWD_CHORDS) + 1):
            ir = _IDLE_FWD_REL[j]
            tr = _TURRET_FWD_REL[j]
            rx = tr[0] + (ir[0] - tr[0]) * slide_f
            ry = ir[1] + (tr[1] - ir[1]) * rise_f
            rz = tr[2] + (ir[2] - tr[2]) * slide_f
            fwd_raw.append([back_pts[0][0] + rx, back_pts[0][1] + ry, back_pts[0][2] + rz])
        fwd_pts = [fwd_raw[0]]
        for j, ch_L in enumerate(FWD_CHORDS):
            d = vsub(fwd_raw[j + 1], fwd_pts[-1])
            dl = vlen(d) or 1e-6
            fwd_pts.append([fwd_pts[-1][k] + d[k] * (ch_L / dl) for k in range(3)])

        p = _empty_pose()
        _apply_upright_3d_pose(
            p, back_pts, fwd_pts,
            head_dir=[0.0, -0.05 * rise_f, -1.0],
            head_pitch_add=-2.0 * rise_f * slide_f,
        )
        _set_eyes(p, dilate=1.0 + 0.65 * rise_f, brow_pitch=7.0 * rise_f, brow_roll=5.0 * rise_f)
        _apply_tongue_flick(p, t, start=1.55, dur=0.62, reach=6.6, beats=2.0, pitch_bias=-8.0)
        fk.ground(p, target_y=0.06)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=False))


def _turret_breath_curve(t, length=8.0):
    """3 organic asymmetric python breaths across 8.00 s (zero at t=0 and t=length for exact seams!)."""
    tm = t % length
    b1 = 1.00 * pulse(tm, 0.16, 0.72, 0.36, 1.05)   # Deepest threat inflation before tick-22 hiss
    b2 = 0.64 * pulse(tm, 2.85, 0.78, 0.32, 0.95)   # Calm heavy watch breath during stalk-weave
    b3 = 0.88 * pulse(tm, 5.05, 0.68, 0.30, 0.95)   # Loaded compression breath before bluff-strike!
    return min(1.0, b1 + b2 + b3)


def _alert_turret_pose(fk, ph=0.0, t=0.0, with_hiss=True, rise_f=1.0):
    """Living 8.00 s Coiled Fortress Showpiece (ZERO metronome repetition!):
      - Beat 1 (0.00-2.75 s): Heavy lung inflation, tighter S-cock, fierce 38-deg hiss at tick 22 (1.10 s)
      - Beat 2 (2.75-5.20 s): Asymmetric figure-8 predator weave, inquisitive head-tilt, crisp tongue flick
      - Beat 3 (5.20-8.00 s): Low target-lock compression -> lightning 48-deg bluff-strike snap (6.15 s)
                              -> watchful high recovery + follow-up tongue flick + subtle agitated tail grip!"""
    if rise_f < 0.999:
        back_pts, fwd_pts = _turret_ring_geometry(rise_f=rise_f)
        p = _empty_pose()
        fd_flat = unit(vsub(fwd_pts[3], fwd_pts[2]))
        hd_dir = [
            fd_flat[0] * (1.0 - rise_f) + 0.0 * rise_f,
            -0.05 * rise_f,
            fd_flat[2] * (1.0 - rise_f) - 1.0 * rise_f,
        ]
        _apply_upright_3d_pose(p, back_pts, fwd_pts, head_dir=hd_dir)
        _set_eyes(p, dilate=1.0 + 0.65 * rise_f, brow_pitch=7.0 * rise_f, brow_roll=5.0 * rise_f)
        fk.ground(p, target_y=0.02)
        return p

    L = 8.0
    tm = (t % L) if with_hiss else 0.0
    if with_hiss:
        breath = _turret_breath_curve(tm, L)
        # Beat 1: Heavy inhale coil-back -> fierce hiss peak at t = 1.10 s (exact tick 22!)
        cock1 = pulse(tm, 0.22, 0.58, 0.26, 0.44)
        hiss1 = pulse(tm, 0.80, 0.24, 0.66, 0.44)
        # Beat 2: Asymmetric non-repetitive predatory figure-8 weave & head-tilt
        sway_x = ramp(tm, [
            (0.00, 0.00), (0.85, -0.75), (1.45, -0.20), (2.40, 0.55),
            (3.35, 2.35), (4.05, 1.95), (4.85, -1.95), (5.45, -0.60),
            (6.15, 0.45), (7.05, -0.55), (8.00, 0.00),
        ])
        weave_y = ramp(tm, [
            (0.00, 0.00), (0.85, 0.85), (1.35, -0.35), (2.45, 0.20),
            (3.45, 0.65), (4.35, -0.45), (5.05, 0.35), (5.75, -1.75),
            (6.15, -0.95), (6.75, 1.10), (7.45, 0.35), (8.00, 0.00),
        ])
        head_roll = ramp(tm, [
            (0.00, 0.0), (1.10, -5.5), (2.10, -1.5), (3.40, 7.5),
            (4.15, 6.0), (4.95, -5.0), (5.75, 0.0), (6.15, -6.5),
            (6.95, 2.5), (8.00, 0.0),
        ])
        # Beat 3: Low target-lock compression -> explosive short bluff-strike feint (peak 6.18 s!)
        lock3 = pulse(tm, 5.10, 0.52, 0.32, 0.20)
        bluff = pulse(tm, 5.92, 0.20, 0.08, 0.32)
        # Subtle nervous tail-tip pressure grip on the ground during tense inhale & pre-feint lock!
        tail_ag = (pulse(tm, 0.35, 0.35, 0.45, 0.45) - 0.85 * pulse(tm, 5.20, 0.32, 0.45, 0.42))
    else:
        breath = cock1 = hiss1 = sway_x = weave_y = head_roll = lock3 = bluff = tail_ag = 0.0

    # Pin body_8..tail_8 flat on y = 2.852 (zero float!), with living subtle tail-tip grip on tail_4..tail_8
    pin_idx = 7
    anchor_pt = _TURRET_BASE_BACK[pin_idx]
    front_target = []
    for i in range(pin_idx + 1):
        u = 1.0 - (i / float(pin_idx))
        w = u * u * (3.0 - 2.0 * u)
        bx, by, bz = _TURRET_BASE_BACK[i]
        dx_f = sway_x * 1.15 * w
        dy_f = (weave_y + 0.55 * breath + 0.85 * cock1 - 0.45 * bluff) * w
        dz_f = (2.1 * cock1 - 1.5 * hiss1 + 2.6 * lock3 - 4.4 * bluff) * w
        front_target.append([bx + dx_f, max(2.852, by + dy_f), bz + dz_f])

    front_solved = _solve_chain_from_anchor(anchor_pt, pin_idx, front_target, BACK_CHORDS)
    back_pts = front_solved + _TURRET_BASE_BACK[pin_idx + 1:]

    # Forward cocked S-neck responds dynamically with extra whip on bluff-strike feint!
    dp0 = vsub(back_pts[0], _TURRET_BASE_BACK[0])
    fwd_raw = [back_pts[0]]
    for j in range(1, len(_TURRET_BASE_FWD)):
        fj = j / float(len(_TURRET_BASE_FWD) - 1)
        q = _TURRET_BASE_FWD[j]
        fx = q[0] + dp0[0] + sway_x * 0.65 * fj
        fy = q[1] + dp0[1] + (0.45 * hiss1 + 0.35 * breath - 0.85 * lock3 - 0.45 * bluff) * fj
        fz = q[2] + dp0[2] + (0.85 * cock1 - 0.70 * hiss1 + 1.10 * lock3 - 2.40 * bluff) * fj
        fwd_raw.append([fx, fy, fz])
    fwd_pts = [fwd_raw[0]]
    for j, ch_L in enumerate(FWD_CHORDS):
        d = vsub(fwd_raw[j + 1], fwd_pts[-1])
        dl = vlen(d) or 1e-6
        fwd_pts.append([fwd_pts[-1][k] + d[k] * (ch_L / dl) for k in range(3)])

    p = _empty_pose()
    _apply_upright_3d_pose(
        p, back_pts, fwd_pts,
        head_dir=[-sway_x * 0.045, -0.05 + 0.08 * hiss1 + 0.04 * lock3 - 0.06 * bluff, -1.0],
        head_pitch_add=-4.5 * hiss1 - 8.5 * bluff + 2.0 * lock3,
        head_roll_add=head_roll,
    )

    # Living flat-ground tail-tip nervous pressure shift (pure flat Y yaw on tail_4..tail_8 -> ZERO lift!)
    if abs(tail_ag) > 1e-4:
        for k, tb in enumerate(("tail_4", "tail_5", "tail_6", "tail_7", "tail_8")):
            w_t = (k + 1) / 5.0
            p[tb]["rotation"][1] += tail_ag * 4.2 * w_t * (1.0 if k % 2 == 0 else 0.75)

    # Deep Crimson Vault hiss (38 deg at tick 22!) + explosive 48-deg bluff-strike flash (6.15 s!)
    jaw_deg = max(38.0 * hiss1, 48.0 * bluff)
    p["jaw"]["rotation"] = [jaw_deg, 0.0, 0.0]

    # Cascading muscular rib-breathing across the coiled torso + angry throat swell on hiss
    if with_hiss:
        _apply_rib_breath(
            p,
            lambda tt: _turret_breath_curve(tt, L),
            tm,
            railed=False,
            max_x=0.115,
            max_y=0.045,
            throat_flare=max(hiss1, 0.85 * bluff),
        )

    _set_eyes(
        p,
        dilate=1.65 + 0.25 * max(hiss1, lock3, bluff),
        brow_pitch=7.0 + 3.0 * max(hiss1, bluff),
        brow_roll=5.0 + 1.5 * max(hiss1, bluff),
    )
    if with_hiss:
        # Two distinct chemosensory tongue flicks: curious weave taste (3.20 s) + post-feint check (7.00 s)
        _apply_tongue_flick(p, tm, start=3.20, dur=0.68, reach=7.2, beats=3.0, pitch_bias=-2.0)
        _apply_tongue_flick(p, tm, start=7.00, dur=0.58, reach=6.6, beats=2.0, pitch_bias=-4.0)
    fk.ground(p, target_y=0.06)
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


def _make_strike_lunge_clip(fk, length=1.45, steps=58):
    """SnakeRail-grade Giant Constrictor Ambush Strike (exact hit at t = 0.50 s = tick 10!):
      - Anchor-forward spring kinematics from fixed body_15..tail_8 (0.00 px tail skid, ZERO
        FABRIK buckling, ZERO Euler flips — exact chord lengths by trigonometry!).
      - Phase 1 (0.00-0.34 s): Compresses the natural S-wave of body_1..body_14 tighter (2.05x
        curvature!) pulling the head tightly back like a loaded steel spring while rearing slightly.
      - Phase 2 (0.34-0.50 s): Releases the spring dead-straight (0.12x curvature) in 0.16 s,
        catapulting the head +1.25 blocks forward into a 68-deg Deep Crimson Vault gape & brutal
        jaw-snap clamp at EXACT t = 0.50 s (tick 10!).
      - Phase 3 (0.50-0.86 s): Predatory bite-yank recoil (heavy sideways-back pull + head roll!)
      - Phase 4 (0.86-1.45 s): Wary elevated guard draw-back settling smoothly into idle(0)."""
    pin_idx = 14
    idle0 = _idle_base_pose()
    # Extract exact segment yaws of _IDLE_BACK_PTS[0..pin_idx] so we reconstruct forward from anchor_pt!
    idle_seg_yaws = [
        math.degrees(math.atan2(_IDLE_BACK_PTS[i + 1][0] - _IDLE_BACK_PTS[i][0],
                                _IDLE_BACK_PTS[i + 1][2] - _IDLE_BACK_PTS[i][2]))
        for i in range(len(BACK_CHORDS))
    ]
    anchor_pt = list(_IDLE_BACK_PTS[pin_idx])

    def pose_at(t):
        if t <= 0.0 or t >= length:
            return idle0

        coil = ramp(t, [(0.00, 0.0), (0.14, 0.45), (0.30, 1.00), (0.35, 0.94), (0.46, 0.0), (1.45, 0.0)])
        lunge = ramp(t, [(0.00, 0.0), (0.32, 0.0), (0.41, 0.48), (0.50, 1.00), (0.57, 0.92), (0.84, 0.18), (1.20, 0.0), (1.45, 0.0)])
        yank = pulse(t, 0.50, 0.10, 0.14, 0.26)
        gape = ramp(t, [(0.00, 0.0), (0.30, 0.0), (0.39, 0.65), (0.46, 1.00), (0.50, 0.72), (0.54, 0.10), (0.76, 0.08), (0.96, 0.0), (1.45, 0.0)])
        guard = pulse(t, 0.78, 0.18, 0.18, 0.30)
        fierce = ramp(t, [(0.00, 0.0), (0.20, 0.85), (0.50, 1.00), (0.92, 0.75), (1.45, 0.0)])

        # Spring compression factor on body_1..body_14:
        #   1.00 = idle S-curve
        #   2.05 = tightly coiled ambush spring (pulls head cleanly back ~11 px!)
        #   0.12 = arrow-straight catapult strike (shoots head cleanly forward ~9 px past idle = ~20 px throw!)
        #   0.62 = muscular bite-yank pullback
        spring_k = 1.0 + 1.05 * coil - 0.88 * lunge + 0.32 * yank

        # Vertical lift on the front third (body_1..body_6); body_7..tail_8 stay 100% flat on y=2.852!
        ys = [2.852] * (pin_idx + 1)
        for i in range(pin_idx):
            u = 1.0 - (i / float(pin_idx))
            w_lift = (max(0.0, (u - 0.48) / 0.52)) ** 1.45
            ys[i] = 2.852 + (4.2 * coil + 6.0 * lunge - 0.7 * yank + 3.2 * guard) * w_lift

        # Reconstruct exact 3D points FORWARD from fixed anchor_pt = _IDLE_BACK_PTS[pin_idx]!
        # Guarantees 0.00 px movement on body_15..tail_8 AND exact chord lengths with ZERO folding!
        front_pts = [None] * (pin_idx + 1)
        front_pts[pin_idx] = list(anchor_pt)
        for i in range(pin_idx - 1, -1, -1):
            u = 1.0 - (i / float(pin_idx))
            w_s = u * u * (3.0 - 2.0 * u)
            # Smoothly scale segment yaw around 0 deg by spring_k (weighted smoothly to 1.0 at anchor!)
            k_i = 1.0 + (spring_k - 1.0) * w_s
            seg_yaw = idle_seg_yaws[i] * k_i - 6.0 * yank * (u ** 1.4)
            seg_yaw = max(-68.0, min(68.0, seg_yaw))
            L = BACK_CHORDS[i]
            dv = ys[i] - ys[i + 1]
            hl = math.sqrt(max(1e-4, L * L - dv * dv))
            r = math.radians(seg_yaw)
            nxt = front_pts[i + 1]
            # Vector from front_pts[i] -> front_pts[i+1] has yaw seg_yaw (+Z), so stepping backward (-i) subtracts!
            front_pts[i] = [nxt[0] - math.sin(r) * hl, ys[i], nxt[2] - math.cos(r) * hl]

        back_pts = front_pts + _IDLE_BACK_PTS[pin_idx + 1:]

        # Forward neck & head: cocked S-neck on coil -> arrow-straight whip lunge -> sharp bite-tug!
        p0 = back_pts[0]
        fwd_raw = [list(p0)]
        for j in range(1, len(FWD_CHORDS) + 1):
            fj = j / float(len(FWD_CHORDS))
            ir = _IDLE_FWD_REL[j]
            lat_s = -1.6 * math.sin(fj * math.pi) * coil - 1.4 * fj * yank
            lift_f = (1.6 * coil + 1.5 * lunge + 2.4 * guard) * fj
            reach_z = -sum(FWD_CHORDS[:j])
            blend_active = min(1.0, coil + lunge + yank + guard)
            rx = ir[0] * (1.0 - blend_active) + lat_s
            ry = ir[1] * (1.0 - blend_active) + lift_f
            rz = ir[2] * (1.0 - blend_active) + reach_z * blend_active
            fwd_raw.append([p0[0] + rx, p0[1] + ry, p0[2] + rz])
        fwd_pts = [fwd_raw[0]]
        for j, ch_L in enumerate(FWD_CHORDS):
            d = vsub(fwd_raw[j + 1], fwd_pts[-1])
            dl = vlen(d) or 1e-6
            fwd_pts.append([fwd_pts[-1][k] + d[k] * (ch_L / dl) for k in range(3)])

        p = _empty_pose()
        _apply_upright_3d_pose(
            p, back_pts, fwd_pts,
            head_dir=[-0.10 * yank, 0.05 * lunge - 0.04 * guard, -1.0],
            head_pitch_add=-13.0 * gape + 6.5 * yank - 3.5 * guard,
            head_roll_add=12.5 * yank - 3.5 * coil,
        )
        p["jaw"]["rotation"] = [68.0 * gape, 0.0, 0.0]

        _apply_rib_breath(
            p,
            lambda tt: 0.75 * pulse(tt, 0.08, 0.22, 0.42, 0.35),
            t,
            railed=False,
            max_x=0.10,
            max_y=0.04,
            throat_flare=0.8 * gape,
        )
        _set_eyes(
            p,
            dilate=1.0 + 0.95 * fierce,
            brow_pitch=9.0 * fierce,
            brow_roll=6.0 * fierce,
        )
        fk.ground(p, target_y=0.04)
        return p

    c = _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=False))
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

    # Threat 1 (Open Ground): SnakeRail-grade towering S-hook hiss & bluff-feint (5.60 s living loop!)
    clips["alert_hiss_in"] = _unwrap_clip_rotations(_make_hiss_in_clip(fk, idle0, hiss_flat, length=1.25, steps=34))
    clips["alert_hiss"] = _unwrap_clip_rotations(build_clip(5.6, lambda t: _alert_hiss_pose(fk, (t / 5.6) % 1.0, t, True, 1.0), 112, loop=True))
    clips["alert_hiss_out"] = _unwrap_clip_rotations(_make_hiss_out_clip(fk, idle0, hiss_flat, length=1.30, steps=34))

    # Threat 2 (Coiled Fortress): Option 3 — Concertina Recoil In + Forward Track-Unspool Out + 8.0s Showpiece!
    clips["alert_turret_in"] = _make_turret_in_clip(fk, idle0, turret0, length=2.4, steps=72)
    clips["alert_turret"] = _unwrap_clip_rotations(build_clip(8.0, lambda t: _alert_turret_pose(fk, (t / 8.0) % 1.0, t, True, 1.0), 160, loop=True))
    clips["alert_turret_out"] = _make_turret_out_clip(fk, idle0, turret0, length=2.6, steps=78)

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
                ["alert_hiss", "strike_lunge"],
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
