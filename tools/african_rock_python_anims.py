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


def _apply_upright_3d_pose(p, back_pts, fwd_pts, head_dir=None, head_pitch_add=0.0, head_yaw_add=0.0, head_roll_add=0.0, yaw_hint=None):
    p0 = back_pts[0]
    p["body_1"]["position"] = [
        p0[0] - BODY1_REST_PIV[0],
        p0[1] - BODY1_REST_PIV[1],
        p0[2] - BODY1_REST_PIV[2],
    ]

    w_back = [_upright_frame(vsub(back_pts[i + 1], back_pts[i])) for i in range(len(BACK_CHORDS))]
    if yaw_hint is not None:
        # Gimbal-free exact Euler extraction for arbitrary body_1 yaw (-360..+360 deg, zero +-90 deg X/Z flip!)
        bk0 = unit(vsub(back_pts[1], back_pts[0]))
        b1_pitch = math.degrees(math.asin(max(-1.0, min(1.0, bk0[1]))))
        b1_yaw = math.degrees(math.atan2(bk0[0], bk0[2]))
        while b1_yaw - yaw_hint > 180.0:
            b1_yaw -= 360.0
        while b1_yaw - yaw_hint < -180.0:
            b1_yaw += 360.0
        p["body_1"]["rotation"] = [b1_pitch, b1_yaw, 0.0]
    else:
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
# Locomotion Clips (Zero-Skid Hirose Serpenoid + SnakeRail Attitude Overlays & Swim)
# ---------------------------------------------------------------------------
def _make_slither_clip(length, alpha_deg, wavelength, steps=32, head_lift=1.0,
                       brow_pitch=0.0, brow_roll=0.0, pupil_dilate=1.0,
                       flick_at=None, bank_deg=3.2, breath_amp=0.05):
    """Zero-skid Hirose serpenoid ground-track slither with SnakeRail-ready attitude overlays:
      - Keeps exact serpenoid yaw & net_forward speed offline AND layers dorsal-crest banking roll
        (rotZ cancelled cleanly down the chain), living rib-breathing (scaleX only -> RailedBody-safe!),
        distinct gait head carriage, focused brows/pupils, and chemosensory tongue flicks!"""
    ref = serpenoid_slither(0.0, BACK_CHORDS, alpha_deg=alpha_deg, wavelength=wavelength)
    net_fwd = ref["net_forward"]

    def pose_at(t):
        ph = (t / length) % 1.0
        s = serpenoid_slither(ph, BACK_CHORDS, alpha_deg=alpha_deg, wavelength=wavelength)
        p = _empty_pose()
        dx, _, dz = s["root_offset"]
        lead = s["lead_yaw"]

        p["body_1"]["position"] = [dx, 0.0, dz]
        # Subtle muscular banking roll into curves (world roll targets -> exact child-parent delta!)
        ang0 = ph * 2.0 * math.pi
        b1_roll = math.sin(ang0) * bank_deg
        p["body_1"]["rotation"] = [0.0, lead, b1_roll]
        prev_roll = b1_roll
        for idx, (b, dy) in enumerate(zip(BACK_BONES, s["local_yaws"]), start=2):
            # Travelling dorsal crest roll smoothly fading to 0 by midbody (zero accumulation!)
            fade = max(0.0, 1.0 - (idx - 1) / 14.0)
            w_roll = math.sin(ang0 - (idx - 1) * 0.42) * bank_deg * fade
            p[b]["rotation"] = [0.0, dy, w_roll - prev_roll]
            prev_roll = w_roll

        # Distinct gait attitude: prowling sniper-hover vs cruising poise vs fast chase drive
        bob = math.sin(ang0 * 2.0) * (0.9 * head_lift)
        n2_pitch = -8.5 * head_lift - 0.5 * bob
        n1_pitch = -4.2 * head_lift - 0.3 * bob
        hd_pitch = -(n2_pitch + n1_pitch) + (1.8 if head_lift >= 0.9 else 0.8)
        p["neck_2"]["rotation"] = [n2_pitch, -lead * 0.44, -b1_roll * 0.55]
        p["neck_1"]["rotation"] = [n1_pitch, -lead * 0.36, -b1_roll * 0.45]
        p["head"]["rotation"] = [hd_pitch, -lead * 0.14 + math.sin(ang0) * 2.0, 0.0]

        # Living rib-breathing (scaleX only so RailedBody low-roof scaleY never clashes!)
        if breath_amp > 1e-4:
            _apply_rib_breath(
                p,
                lambda tt: 0.5 - 0.5 * math.cos(((tt / length) % 1.0) * 2.0 * math.pi),
                t,
                railed=True,
                max_x=breath_amp,
            )

        _set_eyes(p, dilate=pupil_dilate, brow_pitch=brow_pitch, brow_roll=brow_roll)
        if flick_at is not None:
            _apply_tongue_flick(p, t, flick_at, dur=0.60, reach=6.6, beats=2.0,
                                pitch_bias=-14.0 if head_lift < 0.8 else -6.0)
        return p

    c = build_clip(length, pose_at, steps, loop=True)
    c["timeline"] = {"0": f"stride {net_fwd:.3f}"}
    return c, net_fwd / length


def _make_swim_clip(length=1.8, steps=36):
    z_head = -53.52
    lam = 72.0

    def wave_x(z_ref, ph):
        s = max(0.0, (z_ref - z_head) / 118.0)
        amp = 0.85 + 8.6 * (s ** 1.45)
        return amp * math.sin(2.0 * math.pi * (ph - (z_ref - z_head) / lam))

    def pose_at(t):
        ph = (t / length) % 1.0
        ang0 = ph * 2.0 * math.pi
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
        # Subtle hydrodynamic banking roll (rotZ cancelled smoothly down chain, zero waterline change!)
        b1_roll = math.sin(ang0) * 4.5
        p["body_1"]["position"] = [pts_back[0][0], 0.0, 0.0]
        p["body_1"]["rotation"] = [0.0, lead, b1_roll]
        prev_roll = b1_roll
        for i, b in enumerate(BACK_BONES):
            fade = max(0.0, 1.0 - i / 16.0)
            w_roll = math.sin(ang0 - (i + 1) * 0.36) * 5.2 * fade
            p[b]["rotation"] = [0.0, _wrap180(yaws_back[i + 1] - yaws_back[i]), w_roll - prev_roll]
            prev_roll = w_roll

        # Buoyant waterline head ride (crown & golden eyes skimming cleanly at y = 4.5 px!)
        bob = math.sin(ang0 * 2.0) * 1.4
        p["neck_2"]["rotation"] = [-6.2 - 0.4 * bob, _wrap180(yaws_fwd[0] - lead), -b1_roll * 0.55]
        p["neck_1"]["rotation"] = [-4.2 - 0.3 * bob, _wrap180(yaws_fwd[1] - yaws_fwd[0]), -b1_roll * 0.45]
        p["head"]["rotation"] = [8.6 + 0.7 * bob, _wrap180(yaws_fwd[2] - yaws_fwd[1]), 0.0]
        _set_eyes(p, dilate=1.08, brow_pitch=1.5)
        return p

    return build_clip(length, pose_at, steps, loop=True)


# ---------------------------------------------------------------------------
# Casual Sun-Basking / Pet Lounge (100% Pure Zero-Skid Head-Led coil_in / 9.6s coil_rest / coil_out)
# ---------------------------------------------------------------------------
def _coil_rest_geometry(lift=1.0):
    """Wide, loose, sun-soaking basking oval (~42x35 px, CCW coil, tail enters at North heading West)
    with chin perched lazily atop its own outer flank facing outward forward-left (+64.5 deg)."""
    r0 = 14.4
    b_rate = 10.6 / (2.0 * math.pi)
    th0 = 5.50  # NE outer shoulder; moving forward (decreasing th, CCW) faces WNW (b1_yaw ~ +64.5 deg)!

    def curve_fn(s):
        if s >= 0.0:
            th = th0 + s
            oval = 1.0 + 0.16 * math.cos(2.0 * th - 0.40)
            r = (r0 + b_rate * s) * oval
            if s < 0.85:
                u_s = 1.0 - smooth(s / 0.85)
                return [r * math.cos(th), 2.852 + 1.5 * u_s * lift, r * math.sin(th)]
            return [r * math.cos(th), 2.852, r * math.sin(th)]
        u = -s
        oval0 = 1.0 + 0.16 * math.cos(2.0 * th0 - 0.40)
        x0, z0 = r0 * oval0 * math.cos(th0), r0 * oval0 * math.sin(th0)
        tx, tz = math.sin(th0), -math.cos(th0)
        climb = smooth(u / 0.85) * 4.4 * lift
        return [x0 + u * 12.0 * tx, 2.852 + 1.5 * lift + climb, z0 + u * 12.0 * tz]

    back = _sample_chord_3d(curve_fn, 0.0, BACK_CHORDS, direction=+1.0, step_guess=0.10)
    fwd = _sample_chord_3d(curve_fn, 0.0, FWD_CHORDS, direction=-1.0, step_guess=0.08)
    cx = sum(q[0] for q in back) / len(back)
    cz = sum(q[2] for q in back) / len(back)
    back = [[q[0] - cx, q[1], q[2] - cz] for q in back]
    fwd = [[q[0] - cx, q[1], q[2] - cz] for q in fwd]
    return back, fwd


_COIL_BASE_BACK, _COIL_BASE_FWD = _coil_rest_geometry(lift=1.0)
_COIL_FLAT_BACK, _COIL_FLAT_FWD = _coil_rest_geometry(lift=0.0)
_COIL_BK0 = unit(vsub(_COIL_BASE_BACK[1], _COIL_BASE_BACK[0]))
_COIL_B1_YAW = math.degrees(math.atan2(_COIL_BK0[0], _COIL_BK0[2]))
if _COIL_B1_YAW < 0.0:
    _COIL_B1_YAW += 360.0  # ~ +64.5 deg matching pure zero-skid S-entry coil_in!
_COIL_HD_DIR0 = unit(vsub(_COIL_BASE_FWD[-1], _COIL_BASE_FWD[-2]))
_COIL_HD_AZ0 = math.atan2(_COIL_HD_DIR0[0], _COIL_HD_DIR0[2])


def _coil_breath_curve(t, length=9.6):
    """3 slow, deeply relaxing basking breaths across 9.60 s (zero at t=0 and t=length)."""
    tm = t % length
    b1 = 0.82 * pulse(tm, 0.35, 1.15, 0.45, 1.35)
    b2 = 0.72 * pulse(tm, 3.60, 1.05, 0.40, 1.25)
    b3 = 0.90 * pulse(tm, 6.50, 1.10, 0.45, 1.35)
    return min(1.0, b1 + b2 + b3)


def _coil_rest_pose(fk, ph=0.0, t=0.0, with_flick=True, lift=1.0):
    """Living 9.60 s Awake Pet & Sun-Basking Lounge Loop (wide loose oval, chin pillowed outward!):
      - Beat 1 (0.00-3.40 s): Relaxed sun-basking chin-pillow rest with deep calm lung breaths
      - Beat 2 (3.40-6.40 s): Curious awake pet peek (+2.2 px chin lift), friendly head-tilt
                              looking left/right at owner/savanna, lazy stereo tongue flick (4.30 s)
      - Beat 3 (6.40-9.60 s): Content basking sigh, shoulder snuggle, faint tail-tip shift."""
    if lift < 0.999 or not with_flick:
        back_pts, fwd_pts = _coil_rest_geometry(lift=lift)
        p = _empty_pose()
        _apply_upright_3d_pose(
            p, back_pts, fwd_pts,
            head_dir=[math.sin(_COIL_HD_AZ0), -0.05 * lift, math.cos(_COIL_HD_AZ0)],
            yaw_hint=_COIL_B1_YAW,
        )
        _set_eyes(p, dilate=0.92)
        fk.ground(p, target_y=0.06)
        return p

    L = 9.6
    tm = t % L
    breath = _coil_breath_curve(tm, L)
    peek = pulse(tm, 3.35, 0.75, 1.65, 0.85)
    look_yaw = ramp(tm, [
        (0.00, 0.0), (1.80, -3.5), (3.10, 0.0), (4.10, 16.0),
        (5.15, 12.0), (5.95, -11.0), (6.90, -2.5), (8.20, 2.0), (9.60, 0.0),
    ])
    head_tilt = ramp(tm, [
        (0.00, 0.0), (2.00, -2.0), (3.50, 0.0), (4.25, 7.5),
        (5.10, 5.5), (5.95, -5.0), (6.95, -1.5), (9.60, 0.0),
    ])
    snuggle = pulse(tm, 6.75, 0.65, 0.95, 0.95)
    tail_curl = pulse(tm, 7.10, 0.55, 0.65, 0.75)

    # Pin body_7..tail_8 rock-still flat on y=2.852; gentle basking heave + peek lift on forebody
    pin_idx = 6
    anchor_pt = _COIL_BASE_BACK[pin_idx]
    side_x, side_z = -math.cos(_COIL_HD_AZ0), math.sin(_COIL_HD_AZ0)
    fwd_x, fwd_z = math.sin(_COIL_HD_AZ0), math.cos(_COIL_HD_AZ0)
    front_target = []
    for i in range(pin_idx + 1):
        u = 1.0 - (i / float(pin_idx))
        w = u * u * (3.0 - 2.0 * u)
        bx, by, bz = _COIL_BASE_BACK[i]
        dy = (0.32 * breath + 1.05 * peek - 0.30 * snuggle) * w
        lat = 0.55 * math.sin(math.radians(look_yaw)) * w
        front_target.append([bx + side_x * lat, max(2.852, by + dy), bz + side_z * lat])
    front_solved = _solve_chain_from_anchor(anchor_pt, pin_idx, front_target, BACK_CHORDS)
    back_pts = front_solved + _COIL_BASE_BACK[pin_idx + 1:]

    dp0 = vsub(back_pts[0], _COIL_BASE_BACK[0])
    fwd_raw = [back_pts[0]]
    for j in range(1, len(_COIL_BASE_FWD)):
        fj = j / float(len(_COIL_BASE_FWD) - 1)
        q = _COIL_BASE_FWD[j]
        lat_f = 0.90 * math.sin(math.radians(look_yaw)) * fj
        fwd_raw.append([
            q[0] + dp0[0] + side_x * lat_f + fwd_x * 0.45 * peek * fj,
            q[1] + dp0[1] + (0.38 * breath + 1.65 * peek - 0.42 * snuggle) * fj,
            q[2] + dp0[2] + side_z * lat_f + fwd_z * 0.45 * peek * fj,
        ])
    fwd_pts = [fwd_raw[0]]
    for j, ch_L in enumerate(FWD_CHORDS):
        d = vsub(fwd_raw[j + 1], fwd_pts[-1])
        dl = vlen(d) or 1e-6
        fwd_pts.append([fwd_pts[-1][k] + d[k] * (ch_L / dl) for k in range(3)])

    p = _empty_pose()
    az = _COIL_HD_AZ0 + math.radians(look_yaw)
    _apply_upright_3d_pose(
        p, back_pts, fwd_pts,
        head_dir=[math.sin(az), -0.05 + 0.07 * peek - 0.03 * snuggle, math.cos(az)],
        head_pitch_add=-2.5 * peek + 2.0 * snuggle,
        head_roll_add=head_tilt,
        yaw_hint=_COIL_B1_YAW,
    )
    if tail_curl > 1e-4:
        for k, tb in enumerate(("tail_5", "tail_6", "tail_7", "tail_8")):
            p[tb]["rotation"][1] += tail_curl * 2.8 * ((k + 1) / 4.0)

    _apply_rib_breath(p, lambda tt: _coil_breath_curve(tt, L), tm, railed=False, max_x=0.095, max_y=0.04)
    _set_eyes(p, dilate=0.92 + 0.22 * peek - 0.06 * snuggle, brow_pitch=-1.5 * peek)
    _apply_tongue_flick(p, tm, start=4.30, dur=0.70, reach=6.6, beats=2.5, pitch_bias=-4.0)
    fk.ground(p, target_y=0.06)
    return p


# ---------------------------------------------------------------------------
# Deep Cinnamon-Roll Sleep (Head-Led Right-Turn sleep_in / 10.0s Tucked sleep / Over-Coil sleep_out)
# ---------------------------------------------------------------------------
def _sleep_geometry():
    """Compact, tight ~1.35-turn round cinnamon-roll spiral (~34 px diameter, CW coil, tail enters
    at North heading East) with the head tucked DEAD FLAT inside the warm center pocket (-136.5 deg)."""
    r0 = 9.9
    b_rate = 9.2 / (2.0 * math.pi)
    th0 = -0.80  # NE inner loop; moving forward (increasing th, CW) faces SE (b1_yaw ~ -136.5 deg)!
    tuck_in = 5.6

    def curve_fn(s):
        if s >= 0.0:
            th = th0 - s
            r = r0 + b_rate * s
            return [r * math.cos(th), 2.852, r * math.sin(th)]
        a_fwd = -s
        th = th0 + a_fwd
        r = max(1.5, r0 - tuck_in * a_fwd)
        return [r * math.cos(th), 2.852, r * math.sin(th)]

    back = _sample_chord_3d(curve_fn, 0.0, BACK_CHORDS, direction=+1.0, step_guess=0.12)
    fwd = _sample_chord_3d(curve_fn, 0.0, FWD_CHORDS, direction=-1.0, step_guess=0.12)
    cx = sum(q[0] for q in back) / len(back)
    cz = sum(q[2] for q in back) / len(back)
    back = [[q[0] - cx, q[1], q[2] - cz] for q in back]
    fwd = [[q[0] - cx, q[1], q[2] - cz] for q in fwd]
    return back, fwd


_SLEEP_BASE_BACK, _SLEEP_BASE_FWD = _sleep_geometry()
_SLEEP_BK0 = unit(vsub(_SLEEP_BASE_BACK[1], _SLEEP_BASE_BACK[0]))
_SLEEP_B1_YAW = math.degrees(math.atan2(_SLEEP_BK0[0], _SLEEP_BK0[2]))
if _SLEEP_B1_YAW > 0.0:
    _SLEEP_B1_YAW -= 360.0  # Negative CW branch (~ -242.5 deg) matching RIGHT-turning head-led sleep_in!


def _sleep_breath_curve(t, length=10.0):
    """3 very slow, heavy, deeply asleep belly breaths across 10.0 s (zero at t=0 and t=length)."""
    tm = t % length
    b1 = 0.92 * pulse(tm, 0.45, 1.35, 0.55, 1.45)
    b2 = 0.85 * pulse(tm, 3.85, 1.25, 0.50, 1.40)
    b3 = 1.00 * pulse(tm, 6.85, 1.25, 0.55, 1.35)
    return min(1.0, b1 + b2 + b3)


def _sleep_pose(fk, t=0.0, living=True):
    """Deeply Asleep Cinnamon-Roll Loop (10.0 s — ZERO watchfulness, ZERO tongue flicks, ZERO peeks!):
      - Head rests completely dead-flat inside the warm center pocket
      - Narrow calm slit pupils (scaleZ = 0.55 — the unmistakable reptile sleep cue without eyelids!)
      - Slow, heavy, visible lung/rib inflation wave pulsing around the entire compact bun
      - Subtle dead-weight chin sigh & one faint sleepy tail-tip relax curl."""
    L = 10.0
    tm = (t % L) if living else 0.0
    breath = _sleep_breath_curve(tm, L) if living else 0.0
    sigh = pulse(tm, 5.20, 0.90, 0.60, 1.10) if living else 0.0
    tail_relax = pulse(tm, 7.60, 0.65, 0.55, 0.90) if living else 0.0

    p = _empty_pose()
    _apply_upright_3d_pose(
        p, _SLEEP_BASE_BACK, _SLEEP_BASE_FWD,
        head_pitch_add=1.2 + 0.8 * sigh - 0.5 * breath,
        head_yaw_add=-12.0 - 1.2 * sigh,
        head_roll_add=-1.8 * sigh,
        yaw_hint=_SLEEP_B1_YAW,
    )
    # Subtle dead-weight neck settle on deep exhale
    if living:
        p["neck_2"]["rotation"][0] += -0.6 * breath + 0.4 * sigh
        p["neck_1"]["rotation"][0] += 0.6 * breath - 0.4 * sigh
        if tail_relax > 1e-4:
            for k, tb in enumerate(("tail_5", "tail_6", "tail_7", "tail_8")):
                p[tb]["rotation"][1] += tail_relax * 2.2 * ((k + 1) / 4.0)
        _apply_rib_breath(p, lambda tt: _sleep_breath_curve(tt, L), tm, railed=False, max_x=0.105, max_y=0.042)

    # Narrow relaxed sleep slit pupils (snakes have no eyelids, so calm narrow slits + limp flat chin = asleep!)
    _set_eyes(p, dilate=0.55, brow_pitch=-1.0)
    fk.ground(p, target_y=0.06)
    return p


# ---------------------------------------------------------------------------
# Predatory Tight 2-Tier Saddle Constriction (Bite-Anchor Whip-Wrap In /
# Living 6.0s Multi-Beat Muscular Squeeze / SnakeRail Forward Track-Unspool Out)
# ---------------------------------------------------------------------------
def _constrict_geometry(squeeze=0.0):
    """Tight, muscular 2-tier body-hugging saddle constriction coil with anchored counterbalance tail
    and inward-clamping bite grip (zero head-body overlap!)."""
    r_base = 11.4 - 1.25 * squeeze

    def curve_fn(s):
        th = s / r_base
        if s >= 0.0:
            desc = smooth((s - 30.0) / 28.0)
            y = 2.852 + (7.25 - 0.60 * squeeze) * (1.0 - desc)
            tail_brace = 3.8 * smooth((s - 72.0) / 34.0)
            r = r_base + 1.0 * desc + tail_brace
            return [r * math.sin(th), y, -r * math.cos(th)]
        u = -s
        t_in = smooth(u / 10.5)
        # Keep forward neck azimuth anchored at r=11.4 so head yaw never crosses the +-180 deg branch cut on squeeze!
        th_f = s / 11.4
        r_f = r_base * (1.0 - 0.36 * t_in)
        y_f = 2.852 + (7.25 - 0.60 * squeeze) + (1.75 - 0.15 * squeeze) * t_in
        return [r_f * math.sin(th_f), y_f, -r_f * math.cos(th_f)]

    back_pts = _sample_chord_3d(curve_fn, 0.0, BACK_CHORDS, direction=+1.0)
    fwd_pts = _sample_chord_3d(curve_fn, 0.0, FWD_CHORDS, direction=-1.0)
    return back_pts, fwd_pts


_CONSTR_BASE_BACK, _CONSTR_BASE_FWD = _constrict_geometry(squeeze=0.0)
_CONSTR_BK0 = unit(vsub(_CONSTR_BASE_BACK[1], _CONSTR_BASE_BACK[0]))
_CONSTR_B1_YAW = math.degrees(math.atan2(_CONSTR_BK0[0], _CONSTR_BK0[2]))


def _constrict_squeeze_curve(t, length=6.0):
    """Non-repetitive 3-beat predatory exhale-cinch squeeze envelope across 6.00 s (0 at t=0 and t=length!):
      - Beat 1 (0.20-2.05 s): Fast muscular exhale-cinch squeeze (0.85) + tense hold
      - Beat 2 (2.05-3.95 s): Partial prey-breath sense relax -> grip readjustment pulse (0.38)
      - Beat 3 (3.95-6.00 s): Deepest crushing lock cinch (1.00) -> smooth return to baseline tension!"""
    tm = t % length
    s1 = 0.85 * pulse(tm, 0.18, 0.34, 0.72, 0.76)
    s2 = 0.38 * pulse(tm, 2.25, 0.38, 0.45, 0.70)
    s3 = 1.00 * pulse(tm, 3.92, 0.32, 0.82, 0.84)
    return min(1.0, s1 + s2 + s3)


def _constrict_pose(fk, t=0.0, living=True):
    """Living 6.00 s Muscular 2-Tier Saddle Constriction Loop (ZERO robotic metronome!):
      - Keeps the approved tight 2-tier saddle coil, inward-clamping crimson bite grip & flat anchor tail
      - Layers 3 distinct asymmetric exhale-cinch squeezes, cascading muscular rib/coil tension flare
        (_apply_rib_breath), subtle head-tug bite readjustments, and grounded tail-tip anchor pressure!"""
    L = 6.0
    tm = (t % L) if living else 0.0
    squeeze = _constrict_squeeze_curve(tm, L) if living else 0.0

    # Living head-tug & muscular strain micro-shudder during deepest cinch (0 at endpoints!)
    if living:
        head_roll = ramp(tm, [
            (0.00, 0.0), (0.65, 6.2), (1.30, 5.0), (2.10, -1.5),
            (2.85, -5.8), (3.55, -2.5), (4.45, 7.2), (5.10, 4.5), (6.00, 0.0),
        ])
        strain_env = pulse(tm, 4.25, 0.22, 0.55, 0.30)
        head_roll += math.sin(tm * 26.0) * 1.35 * strain_env
        head_yaw_tug = ramp(tm, [
            (0.00, 0.0), (0.75, -3.5), (1.75, -1.0), (2.90, 4.2),
            (3.75, 1.0), (4.55, -4.5), (5.35, -1.5), (6.00, 0.0),
        ])
        tail_brace_ag = (
            pulse(tm, 0.35, 0.35, 0.55, 0.55)
            - 0.65 * pulse(tm, 2.55, 0.35, 0.40, 0.45)
            + 0.90 * pulse(tm, 4.10, 0.30, 0.65, 0.55)
        )
    else:
        head_roll = 0.0
        head_yaw_tug = 0.0
        tail_brace_ag = 0.0

    back_pts, fwd_pts = _constrict_geometry(squeeze=squeeze)
    h_pt = fwd_pts[-1]
    aim_u = unit([-h_pt[0], -1.6 - 0.35 * squeeze, -h_pt[2]])

    p = _empty_pose()
    _apply_upright_3d_pose(
        p, back_pts, fwd_pts,
        head_dir=aim_u,
        head_pitch_add=4.0 * squeeze,
        head_yaw_add=head_yaw_tug,
        head_roll_add=head_roll,
        yaw_hint=_CONSTR_B1_YAW,
    )

    # Subtle flat-ground counterbalance tail-tip pressure grip (pure Y yaw -> ZERO ground float!)
    if abs(tail_brace_ag) > 1e-4:
        for k, tb in enumerate(("tail_4", "tail_5", "tail_6", "tail_7", "tail_8")):
            w_t = (k + 1) / 5.0
            p[tb]["rotation"][1] += tail_brace_ag * 3.8 * w_t

    # Inward-clamping bite grip tightens on every exhale-cinch squeeze
    p["jaw"]["rotation"] = [26.0 + 7.5 * squeeze, 0.0, 0.0]

    # Cascading muscular coil tension & heavy lung effort rippling down body_1..body_13
    if living:
        _apply_rib_breath(
            p,
            lambda tt: _constrict_squeeze_curve(tt, L),
            tm,
            railed=False,
            max_x=0.135,
            max_y=0.050,
            throat_flare=0.45 * squeeze,
        )

    _set_eyes(
        p,
        dilate=1.90,
        brow_pitch=7.5 + 2.5 * squeeze,
        brow_roll=5.5 + 1.5 * squeeze,
    )
    fk.ground(p, target_y=0.06)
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


def _hermite_2d(a0, ta0, a1, ta1, s0_k=1.0, s1_k=1.0, n=28):
    """C1-smooth 2D cubic Hermite segment from a0 (tangent ta0) to a1 (tangent ta1)."""
    D = math.hypot(a1[0] - a0[0], a1[1] - a0[1])
    out = []
    for k in range(1, n + 1):
        f = k / float(n)
        h00 = 2.0 * f ** 3 - 3.0 * f ** 2 + 1.0
        h10 = f ** 3 - 2.0 * f ** 2 + f
        h01 = -2.0 * f ** 3 + 3.0 * f ** 2
        h11 = f ** 3 - f ** 2
        out.append([
            h00 * a0[0] + h10 * ta0[0] * D * s0_k + h01 * a1[0] + h11 * ta1[0] * D * s1_k,
            h00 * a0[1] + h10 * ta0[1] * D * s0_k + h01 * a1[1] + h11 * ta1[1] * D * s1_k,
        ])
    return out


def _sample_track_back_chords_yfn(pts_2d, slen, s_head, y_of_s_and_i):
    """Places 27 spine joints backward from s_head along a 2D polyline with exact 3D BACK_CHORDS,
    evaluating per-joint height y_of_s_and_i(s_val, joint_idx) so joints can smoothly arch over a coil!"""
    s_cur = s_head
    p0 = _poly_at_2d(pts_2d, slen, s_cur)
    y0 = y_of_s_and_i(s_cur, 0)
    out = [[p0[0], y0, p0[1]]]
    s_list = [s_cur]
    for i, L in enumerate(BACK_CHORDS):
        lo, hi = s_cur - L * 1.6, s_cur
        for _ in range(18):
            mid = 0.5 * (lo + hi)
            pt = _poly_at_2d(pts_2d, slen, mid)
            ym = y_of_s_and_i(mid, i + 1)
            dist3 = math.sqrt((pt[0] - out[-1][0]) ** 2 + (ym - out[-1][1]) ** 2 + (pt[1] - out[-1][2]) ** 2)
            if dist3 > L:
                lo = mid
            else:
                hi = mid
        s_cur = 0.5 * (lo + hi)
        pt = _poly_at_2d(pts_2d, slen, s_cur)
        out.append([pt[0], y_of_s_and_i(s_cur, i + 1), pt[1]])
        s_list.append(s_cur)
    return out, s_list


def _sample_track_fwd_chords_yfn(pts_2d, slen, s_head, p0_3d, y_of_s_and_j):
    """Places 4 forward neck/head joints (body_1 -> neck_2 -> neck_1 -> head) AHEAD of s_head along
    a 2D polyline so the head genuinely LEADS every corner and climbs smoothly over any outer coil!"""
    s_cur = s_head
    out = [list(p0_3d)]
    for j, L in enumerate(FWD_CHORDS):
        lo, hi = s_cur, min(slen[-1], s_cur + L * 1.6)
        if hi <= lo + 1e-5:
            # Extrapolate straight ahead past track end using end tangent
            p_end = pts_2d[-1]
            p_prv = pts_2d[-2]
            tx, tz = p_end[0] - p_prv[0], p_end[1] - p_prv[1]
            tl = math.hypot(tx, tz) or 1.0
            tx, tz = tx / tl, tz / tl
            yn = y_of_s_and_j(s_cur + L, j + 1)
            dv = yn - out[-1][1]
            hl = math.sqrt(max(1e-4, L * L - dv * dv))
            out.append([out[-1][0] + tx * hl, yn, out[-1][2] + tz * hl])
            continue
        for _ in range(18):
            mid = 0.5 * (lo + hi)
            pt = _poly_at_2d(pts_2d, slen, mid)
            ym = y_of_s_and_j(mid, j + 1)
            dist3 = math.sqrt((pt[0] - out[-1][0]) ** 2 + (ym - out[-1][1]) ** 2 + (pt[1] - out[-1][2]) ** 2)
            if dist3 < L:
                lo = mid
            else:
                hi = mid
        s_cur = 0.5 * (lo + hi)
        pt = _poly_at_2d(pts_2d, slen, s_cur)
        yn = y_of_s_and_j(s_cur, j + 1)
        # Re-normalize exact 3D chord length in case track ended early
        d = [pt[0] - out[-1][0], yn - out[-1][1], pt[1] - out[-1][2]]
        dl = vlen(d) or 1e-6
        out.append([out[-1][k] + d[k] * (L / dl) for k in range(3)])
    return out


def _precompute_track_b1_yaws(pts_2d, slen, s_anchor, yaw_at_anchor):
    """Precomputes exact continuous unwrapped body_1 back-vector yaw along a 2D rail track so any
    S-inflection or >360-deg spiral stays 100% stateless and gimbal-free."""
    n = len(pts_2d)
    raw = []
    for i in range(n - 1):
        # Back vector points OPPOSITE forward travel (pts[i] - pts[i+1])
        bx, bz = pts_2d[i][0] - pts_2d[i + 1][0], pts_2d[i][1] - pts_2d[i + 1][1]
        if math.hypot(bx, bz) < 1e-6:
            raw.append(raw[-1] if raw else 0.0)
        else:
            raw.append(math.degrees(math.atan2(bx, bz)))
    raw.append(raw[-1])
    unw = _unwrap_yaws(raw)
    # Find value at s_anchor and shift whole curve to match yaw_at_anchor
    lo, hi = 0, len(slen) - 1
    while hi - lo > 1:
        mid = (lo + hi) >> 1
        if slen[mid] <= s_anchor:
            lo = mid
        else:
            hi = mid
    span = max(1e-6, slen[hi] - slen[lo])
    f = max(0.0, min(1.0, (s_anchor - slen[lo]) / span))
    y_anc = unw[lo] + (unw[hi] - unw[lo]) * f
    shift = round((yaw_at_anchor - y_anc) / 360.0) * 360.0
    return [a + shift for a in unw]


def _yaw_at_s(unw_yaws, slen, s_val):
    if s_val <= slen[0]:
        return unw_yaws[0]
    if s_val >= slen[-1]:
        return unw_yaws[-1]
    lo, hi = 0, len(slen) - 1
    while hi - lo > 1:
        mid = (lo + hi) >> 1
        if slen[mid] <= s_val:
            lo = mid
        else:
            hi = mid
    span = max(1e-6, slen[hi] - slen[lo])
    f = (s_val - slen[lo]) / span
    return unw_yaws[lo] + (unw_yaws[hi] - unw_yaws[lo]) * f


def _build_head_led_tracks():
    """Builds 4 100%-PURE ZERO-SKID 2D SnakeRail tracks (ZERO angle-blending, ZERO floor sliding!):
      - SLEEP_IN : rev(IDLE) -> lazy LEFT S-sweep -> rev(SLEEP) [all 27 joints land EXACTLY on SLEEP!]
      - SLEEP_OUT: rev(SLEEP) -> over-coil bridge & CCW exit -> rev(IDLE) [all 27 joints land EXACTLY on IDLE!]
      - COIL_IN  : rev(IDLE) -> lazy RIGHT S-sweep -> rev(COIL) [all 27 joints land EXACTLY on COIL!]
      - COIL_OUT : rev(COIL) -> shoulder slide-off & CW exit -> rev(IDLE) [all 27 joints land EXACTLY on IDLE!]."""
    p_i0 = [_IDLE_BACK_PTS[0][0], _IDLE_BACK_PTS[0][2]]
    t_i0 = unit([-(_IDLE_BACK_PTS[1][0] - _IDLE_BACK_PTS[0][0]), 0.0, -(_IDLE_BACK_PTS[1][2] - _IDLE_BACK_PTS[0][2])])
    t_i0 = [t_i0[0], t_i0[2]]
    p_i26 = [_IDLE_BACK_PTS[-1][0], _IDLE_BACK_PTS[-1][2]]
    t_i26 = unit([_IDLE_BACK_PTS[-2][0] - _IDLE_BACK_PTS[-1][0], 0.0, _IDLE_BACK_PTS[-2][2] - _IDLE_BACK_PTS[-1][2]])
    t_i26 = [t_i26[0], t_i26[2]]
    rev_idle = [[q[0], q[2]] for q in reversed(_IDLE_BACK_PTS)]
    s0_idle = _poly_arclen_2d(rev_idle)[-1]
    idle_fwd_ext = (
        [[q[0], q[2]] for q in _IDLE_FWD_PTS[1:]]
        + [[_IDLE_FWD_PTS[-1][0] + t_i0[0] * 14.0, _IDLE_FWD_PTS[-1][2] + t_i0[1] * 14.0]]
    )

    # 1. SLEEP_IN: rev(IDLE) -> smooth LEFT S-sweep onto SLEEP[26] (-4.0,-18.6) -> full rev(SLEEP) -> SLEEP_FWD!
    rev_sleep = [[q[0], q[2]] for q in reversed(_SLEEP_BASE_BACK)]
    s0_sleep = _poly_arclen_2d(rev_sleep)[-1]
    p_s26 = [_SLEEP_BASE_BACK[-1][0], _SLEEP_BASE_BACK[-1][2]]
    t_s26 = unit([_SLEEP_BASE_BACK[-2][0] - _SLEEP_BASE_BACK[-1][0], 0.0, _SLEEP_BASE_BACK[-2][2] - _SLEEP_BASE_BACK[-1][2]])
    t_s26 = [t_s26[0], t_s26[2]]
    sw1, stw1 = [-22.0, -56.0], [-0.95, 0.31]
    sw2, stw2 = [-29.0, -28.0], [0.55, 0.84]
    sin_body = (
        rev_idle
        + _hermite_2d(p_i0, t_i0, sw1, stw1, 1.05, 1.05, 22)
        + _hermite_2d(sw1, stw1, sw2, stw2, 1.0, 1.0, 22)
        + _hermite_2d(sw2, stw2, p_s26, t_s26, 0.90, 0.90, 24)
        + rev_sleep[1:]
    )
    sin_s1 = _poly_arclen_2d(sin_body)[-1]
    sin_track = sin_body + [[q[0], q[2]] for q in _SLEEP_BASE_FWD[1:]]
    sin_slen = _poly_arclen_2d(sin_track)
    sin_yaws = _precompute_track_b1_yaws(sin_track, sin_slen, s0_idle, _IDLE_SEG_YAWS[0])

    # 2. SLEEP_OUT: rev(SLEEP) -> drape UP & OVER outer coil -> smooth CCW loop onto IDLE[26] -> full rev(IDLE)!
    p_s0 = [_SLEEP_BASE_BACK[0][0], _SLEEP_BASE_BACK[0][2]]
    t_s0 = [-_SLEEP_BK0[0], -_SLEEP_BK0[2]]
    ts0l = math.hypot(t_s0[0], t_s0[1]) or 1.0
    t_s0 = [t_s0[0] / ts0l, t_s0[1] / ts0l]
    so0, sot0 = [p_s0[0] + t_s0[0] * 16.0, p_s0[1] + t_s0[1] * 16.0], [0.25, 0.97]
    so1, sot1 = [-16.0, 56.0], [-0.25, 0.97]
    so2, sot2 = [-4.0, 84.0], [0.98, 0.20]
    so3, sot3 = [8.5, 72.0], [-0.15, -0.99]
    sout_body = (
        rev_sleep
        + _hermite_2d(p_s0, t_s0, so0, sot0, 0.9, 0.9, 16)
        + _hermite_2d(so0, sot0, so1, sot1, 0.95, 0.95, 24)
        + _hermite_2d(so1, sot1, so2, sot2, 1.05, 1.05, 22)
        + _hermite_2d(so2, sot2, so3, sot3, 1.0, 1.0, 22)
        + _hermite_2d(so3, sot3, p_i26, t_i26, 0.9, 0.9, 16)
        + rev_idle[1:]
    )
    sout_s1 = _poly_arclen_2d(sout_body)[-1]
    sout_track = sout_body + idle_fwd_ext
    sout_slen = _poly_arclen_2d(sout_track)
    sout_yaws = _precompute_track_b1_yaws(sout_track, sout_slen, s0_sleep, _SLEEP_B1_YAW)

    # 3. COIL_IN: rev(IDLE) -> smooth RIGHT S-sweep onto COIL[26] (+2.2,-20.3) -> full rev(COIL) -> COIL_FWD!
    rev_coil = [[q[0], q[2]] for q in reversed(_COIL_BASE_BACK)]
    s0_coil = _poly_arclen_2d(rev_coil)[-1]
    p_c26 = [_COIL_BASE_BACK[-1][0], _COIL_BASE_BACK[-1][2]]
    t_c26 = unit([_COIL_BASE_BACK[-2][0] - _COIL_BASE_BACK[-1][0], 0.0, _COIL_BASE_BACK[-2][2] - _COIL_BASE_BACK[-1][2]])
    t_c26 = [t_c26[0], t_c26[2]]
    cw1, ctw1 = [12.0, -56.0], [0.95, 0.31]
    cw2, ctw2 = [24.0, -30.0], [-0.45, 0.89]
    cin_body = (
        rev_idle
        + _hermite_2d(p_i0, t_i0, cw1, ctw1, 1.05, 1.05, 22)
        + _hermite_2d(cw1, ctw1, cw2, ctw2, 1.0, 1.0, 22)
        + _hermite_2d(cw2, ctw2, p_c26, t_c26, 0.90, 0.90, 24)
        + rev_coil[1:]
    )
    cin_s1 = _poly_arclen_2d(cin_body)[-1]
    cin_track = cin_body + [[q[0], q[2]] for q in _COIL_BASE_FWD[1:]]
    cin_slen = _poly_arclen_2d(cin_track)
    cin_yaws = _precompute_track_b1_yaws(cin_track, cin_slen, s0_idle, _IDLE_SEG_YAWS[0])

    # 4. COIL_OUT: rev(COIL) -> lazy shoulder slide-off & CW loop onto IDLE[26] -> full rev(IDLE)!
    p_c0 = [_COIL_BASE_BACK[0][0], _COIL_BASE_BACK[0][2]]
    t_c0 = [-_COIL_BK0[0], -_COIL_BK0[2]]
    tc0l = math.hypot(t_c0[0], t_c0[1]) or 1.0
    t_c0 = [t_c0[0] / tc0l, t_c0[1] / tc0l]
    co0, cot0 = [-6.0, -2.0], [-0.25, 0.97]
    co1, cot1 = [28.0, 50.0], [0.25, 0.97]
    co2, cot2 = [21.0, 86.0], [-0.96, 0.28]
    co3, cot3 = [6.5, 74.0], [-0.12, -0.99]
    cout_body = (
        rev_coil
        + _hermite_2d(p_c0, t_c0, co0, cot0, 0.95, 0.95, 20)
        + _hermite_2d(co0, cot0, co1, cot1, 0.95, 0.95, 26)
        + _hermite_2d(co1, cot1, co2, cot2, 1.05, 1.05, 22)
        + _hermite_2d(co2, cot2, co3, cot3, 1.0, 1.0, 22)
        + _hermite_2d(co3, cot3, p_i26, t_i26, 0.9, 0.9, 16)
        + rev_idle[1:]
    )
    cout_s1 = _poly_arclen_2d(cout_body)[-1]
    cout_track = cout_body + idle_fwd_ext
    cout_slen = _poly_arclen_2d(cout_track)
    cout_yaws = _precompute_track_b1_yaws(cout_track, cout_slen, s0_coil, _COIL_B1_YAW)

    return (
        (sin_track, sin_slen, sin_yaws, s0_idle, sin_s1),
        (sout_track, sout_slen, sout_yaws, s0_sleep, sout_s1),
        (cin_track, cin_slen, cin_yaws, s0_idle, cin_s1),
        (cout_track, cout_slen, cout_yaws, s0_coil, cout_s1),
    )


(
    (_SLEEP_IN_TRACK, _SLEEP_IN_SLEN, _SLEEP_IN_YAWS, _SLEEP_IN_S0, _SLEEP_IN_S1),
    (_SLEEP_OUT_TRACK, _SLEEP_OUT_SLEN, _SLEEP_OUT_YAWS, _SLEEP_OUT_S0, _SLEEP_OUT_S1),
    (_COIL_IN_TRACK, _COIL_IN_SLEN, _COIL_IN_YAWS, _COIL_IN_S0, _COIL_IN_S1),
    (_COIL_OUT_TRACK, _COIL_OUT_SLEN, _COIL_OUT_YAWS, _COIL_OUT_S0, _COIL_OUT_S1),
) = _build_head_led_tracks()


def _make_sleep_in_clip(fk, idle0, sleep0, length=4.4, steps=132):
    """100% Pure Zero-Skid Head-Led Cinnamon-Roll Sleep Entry (ZERO angle-blending, ZERO floor slide!):
      - Every bone from nose to tail_8 glides strictly tangent along _SLEEP_IN_TRACK!
      - Head tastes the dirt, sweeps smoothly into the outer cinnamon-roll rim, and walks the entire
        tight spiral inward until it tucks dead-flat inside the cozy center pocket with calm sleep slits."""
    max_slide = _SLEEP_IN_S1 - _SLEEP_IN_S0

    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return idle0
        if u >= 1.0:
            return sleep0

        slide_f = ease(min(1.0, u / 0.94))
        s_head = _SLEEP_IN_S0 + max_slide * slide_f
        back_pts, _ = _sample_track_back_chords_yfn(
            _SLEEP_IN_TRACK, _SLEEP_IN_SLEN, s_head, lambda _s, _i: 2.852
        )
        fwd_track = _sample_track_fwd_chords_yfn(
            _SLEEP_IN_TRACK, _SLEEP_IN_SLEN, s_head, back_pts[0], lambda _s, _j: 2.852
        )
        start_f = ease(min(1.0, u / 0.12))
        tuck_f = ease(max(0.0, min(1.0, (u - 0.80) / 0.20)))
        fwd_pts = [back_pts[0]]
        for j in range(1, len(FWD_CHORDS) + 1):
            fi = [back_pts[0][k] + (_IDLE_FWD_PTS[j][k] - _IDLE_FWD_PTS[0][k]) for k in range(3)]
            ft = fwd_track[j]
            fs = [back_pts[0][k] + (_SLEEP_BASE_FWD[j][k] - _SLEEP_BASE_FWD[0][k]) for k in range(3)]
            mid = [fi[k] + (ft[k] - fi[k]) * start_f for k in range(3)]
            raw = [mid[k] + (fs[k] - mid[k]) * tuck_f for k in range(3)]
            d = vsub(raw, fwd_pts[-1])
            dl = vlen(d) or 1e-6
            fwd_pts.append([fwd_pts[-1][k] + d[k] * (FWD_CHORDS[j - 1] / dl) for k in range(3)])

        p = _empty_pose()
        _apply_upright_3d_pose(
            p, back_pts, fwd_pts,
            head_pitch_add=1.2 * tuck_f,
            head_yaw_add=-12.0 * tuck_f,
            yaw_hint=_yaw_at_s(_SLEEP_IN_YAWS, _SLEEP_IN_SLEN, s_head),
        )
        _apply_tongue_flick(p, t, start=0.45, dur=0.62, reach=6.2, beats=2.0, pitch_bias=-12.0)
        _apply_rib_breath(p, lambda tt: 0.65 * pulse(tt, 3.40, 0.45, 0.22, 0.32), t, railed=False, max_x=0.075, max_y=0.03)
        _set_eyes(p, dilate=1.0 - 0.45 * ease(max(0.0, min(1.0, (u - 0.70) / 0.30))), brow_pitch=-1.0 * tuck_f)
        fk.ground(p, target_y=0.06)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=False))


def _make_sleep_out_clip(fk, idle0, sleep0, length=5.0, steps=150):
    """100% Pure Zero-Skid Center-Pocket Wake-Up (ZERO angle-blending, ZERO floor slide!):
      - Pupils widen awake, chin lifts out of center pocket with a waking tongue flick,
      - Head drapes smoothly UP & OVER its own outer coil (+5.4 px bridge arch!) while EVERY spine
        segment flows purely along _SLEEP_OUT_TRACK straight onto IDLE[26..0] with 0 px sideways skid!"""
    max_slide = _SLEEP_OUT_S1 - _SLEEP_OUT_S0
    s_cross = _SLEEP_OUT_S0 + 18.0  # Exact crossing over outer loop SLEEP[16..22]

    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return sleep0
        if u >= 1.0:
            return idle0

        wake_f = ease(min(1.0, u / 0.14))
        slide_f = ease(max(0.0, min(1.0, (u - 0.06) / 0.90)))
        s_head = _SLEEP_OUT_S0 + max_slide * slide_f

        # Over-coil bridge arch active while outer loop still lies underneath s_cross, collapses flat once tail clears!
        bridge_live = smooth(slide_f / 0.08) * (1.0 - smooth((slide_f - 0.32) / 0.14))

        def y_at_s(s_val, _idx):
            ds = (s_val - s_cross) / 14.0
            hump = math.exp(-ds * ds * 1.45) if abs(ds) < 2.2 else 0.0
            wake_bump = 1.6 * wake_f * (1.0 - smooth(slide_f / 0.16)) * (1.0 if s_val >= s_head - 6.0 else 0.0)
            return 2.852 + 5.4 * hump * bridge_live + wake_bump

        back_pts, _ = _sample_track_back_chords_yfn(_SLEEP_OUT_TRACK, _SLEEP_OUT_SLEN, s_head, y_at_s)
        fwd_track = _sample_track_fwd_chords_yfn(_SLEEP_OUT_TRACK, _SLEEP_OUT_SLEN, s_head, back_pts[0], y_at_s)

        untuck_f = ease(min(1.0, u / 0.14))
        end_f = ease(max(0.0, min(1.0, (u - 0.86) / 0.14)))
        fwd_pts = [back_pts[0]]
        for j in range(1, len(FWD_CHORDS) + 1):
            fs = [back_pts[0][k] + (_SLEEP_BASE_FWD[j][k] - _SLEEP_BASE_FWD[0][k]) for k in range(3)]
            ft = fwd_track[j]
            fi = [back_pts[0][k] + (_IDLE_FWD_PTS[j][k] - _IDLE_FWD_PTS[0][k]) for k in range(3)]
            mid = [fs[k] + (ft[k] - fs[k]) * untuck_f for k in range(3)]
            raw = [mid[k] + (fi[k] - mid[k]) * end_f for k in range(3)]
            d = vsub(raw, fwd_pts[-1])
            dl = vlen(d) or 1e-6
            fwd_pts.append([fwd_pts[-1][k] + d[k] * (FWD_CHORDS[j - 1] / dl) for k in range(3)])

        p = _empty_pose()
        _apply_upright_3d_pose(
            p, back_pts, fwd_pts,
            head_pitch_add=1.2 * (1.0 - untuck_f),
            head_yaw_add=-12.0 * (1.0 - untuck_f),
            yaw_hint=_yaw_at_s(_SLEEP_OUT_YAWS, _SLEEP_OUT_SLEN, s_head),
        )
        _set_eyes(p, dilate=0.55 + 0.45 * wake_f, brow_pitch=-1.0 * (1.0 - wake_f))
        _apply_tongue_flick(p, t, start=0.25, dur=0.64, reach=6.4, beats=2.0, pitch_bias=-10.0)
        fk.ground(p, target_y=0.06)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=False))


def _make_coil_in_clip(fk, idle0, coil0, length=4.4, steps=132):
    """100% Pure Zero-Skid Head-Led Casual Sun-Basking Entry (ZERO angle-blending, ZERO floor slide!):
      - Every bone from nose to tail_8 flows strictly tangent along _COIL_IN_TRACK!
      - Head tastes the warm spot, sweeps lazily into the wide sun-basking oval, and finishes by
        resting its chin casually atop its own outer shoulder facing outward forward-left!"""
    max_slide = _COIL_IN_S1 - _COIL_IN_S0
    cys = [q[1] for q in _COIL_BASE_BACK]

    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return idle0
        if u >= 1.0:
            return coil0

        slide_f = ease(min(1.0, u / 0.92))
        lift_f = ease(max(0.0, min(1.0, (u - 0.78) / 0.22)))
        s_head = _COIL_IN_S0 + max_slide * slide_f

        back_pts, _ = _sample_track_back_chords_yfn(
            _COIL_IN_TRACK, _COIL_IN_SLEN, s_head,
            lambda _s, idx: 2.852 + (cys[idx] - 2.852) * lift_f,
        )
        fwd_track = _sample_track_fwd_chords_yfn(
            _COIL_IN_TRACK, _COIL_IN_SLEN, s_head, back_pts[0],
            lambda _s, j: 2.852 + (_COIL_BASE_FWD[j][1] - 2.852) * lift_f,
        )
        start_f = ease(min(1.0, u / 0.12))
        fwd_pts = [back_pts[0]]
        for j in range(1, len(FWD_CHORDS) + 1):
            fi = [back_pts[0][k] + (_IDLE_FWD_PTS[j][k] - _IDLE_FWD_PTS[0][k]) for k in range(3)]
            ft = fwd_track[j]
            fc = [back_pts[0][k] + (_COIL_BASE_FWD[j][k] - _COIL_BASE_FWD[0][k]) for k in range(3)]
            mid = [fi[k] + (ft[k] - fi[k]) * start_f for k in range(3)]
            raw = [mid[k] + (fc[k] - mid[k]) * lift_f for k in range(3)]
            d = vsub(raw, fwd_pts[-1])
            dl = vlen(d) or 1e-6
            fwd_pts.append([fwd_pts[-1][k] + d[k] * (FWD_CHORDS[j - 1] / dl) for k in range(3)])

        p = _empty_pose()
        fd_live = unit(vsub(fwd_pts[-1], fwd_pts[-2]))
        hd_dir = [
            fd_live[0] * (1.0 - lift_f) + math.sin(_COIL_HD_AZ0) * lift_f,
            -0.05 * lift_f,
            fd_live[2] * (1.0 - lift_f) + math.cos(_COIL_HD_AZ0) * lift_f,
        ]
        _apply_upright_3d_pose(
            p, back_pts, fwd_pts,
            head_dir=hd_dir,
            yaw_hint=_yaw_at_s(_COIL_IN_YAWS, _COIL_IN_SLEN, s_head),
        )
        _apply_rib_breath(p, lambda tt: 0.55 * pulse(tt, 3.25, 0.45, 0.25, 0.35), t, railed=False, max_x=0.065, max_y=0.025)
        _set_eyes(p, dilate=1.0 - 0.08 * lift_f)
        _apply_tongue_flick(p, t, start=0.45, dur=0.62, reach=6.4, beats=2.0, pitch_bias=-12.0)
        fk.ground(p, target_y=0.06)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=False))


def _make_coil_out_clip(fk, idle0, coil0, length=5.2, steps=156):
    """100% Pure Zero-Skid Casual Sun-Basking Exit (ZERO angle-blending, ZERO floor slide!):
      - Head lifts lazily off its outer shoulder with a waking tongue flick, glides smoothly over its
        own South rim (+5.0 px bridge drape while tail clears!) and streams straight onto IDLE[26..0]!"""
    max_slide = _COIL_OUT_S1 - _COIL_OUT_S0
    cys = [q[1] for q in _COIL_BASE_BACK]
    s_cross = _COIL_OUT_S0 + 36.0  # Crossing over South rim of basking oval

    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return coil0
        if u >= 1.0:
            return idle0

        lift_f = 1.0 - ease(min(1.0, u / 0.24))
        slide_f = ease(max(0.0, min(1.0, (u - 0.05) / 0.91)))
        s_head = _COIL_OUT_S0 + max_slide * slide_f
        bridge_live = smooth(slide_f / 0.10) * (1.0 - smooth((slide_f - 0.36) / 0.14))

        def y_at_s(s_val, idx):
            ds = (s_val - s_cross) / 14.5
            hump = math.exp(-ds * ds * 1.45) if abs(ds) < 2.2 else 0.0
            base_y = 2.852 + (cys[idx] - 2.852) * lift_f if idx < len(cys) else 2.852
            return max(base_y, 2.852 + 5.0 * hump * bridge_live)

        back_pts, _ = _sample_track_back_chords_yfn(_COIL_OUT_TRACK, _COIL_OUT_SLEN, s_head, y_at_s)
        fwd_track = _sample_track_fwd_chords_yfn(
            _COIL_OUT_TRACK, _COIL_OUT_SLEN, s_head, back_pts[0],
            lambda s_val, j: max(
                2.852 + (_COIL_BASE_FWD[j][1] - 2.852) * lift_f,
                2.852 + 5.0 * (math.exp(-(((s_val - s_cross) / 14.5) ** 2) * 1.45) if abs((s_val - s_cross) / 14.5) < 2.2 else 0.0) * bridge_live,
            ),
        )
        end_f = ease(max(0.0, min(1.0, (u - 0.86) / 0.14)))
        fwd_pts = [back_pts[0]]
        for j in range(1, len(FWD_CHORDS) + 1):
            fc = [back_pts[0][k] + (_COIL_BASE_FWD[j][k] - _COIL_BASE_FWD[0][k]) for k in range(3)]
            ft = fwd_track[j]
            fi = [back_pts[0][k] + (_IDLE_FWD_PTS[j][k] - _IDLE_FWD_PTS[0][k]) for k in range(3)]
            mid = [fc[k] + (ft[k] - fc[k]) * (1.0 - lift_f) for k in range(3)]
            raw = [mid[k] + (fi[k] - mid[k]) * end_f for k in range(3)]
            d = vsub(raw, fwd_pts[-1])
            dl = vlen(d) or 1e-6
            fwd_pts.append([fwd_pts[-1][k] + d[k] * (FWD_CHORDS[j - 1] / dl) for k in range(3)])

        p = _empty_pose()
        fd_live = unit(vsub(fwd_pts[-1], fwd_pts[-2]))
        hd_dir = [
            math.sin(_COIL_HD_AZ0) * lift_f + fd_live[0] * (1.0 - lift_f),
            -0.05 * lift_f,
            math.cos(_COIL_HD_AZ0) * lift_f + fd_live[2] * (1.0 - lift_f),
        ]
        _apply_upright_3d_pose(
            p, back_pts, fwd_pts,
            head_dir=hd_dir,
            yaw_hint=_yaw_at_s(_COIL_OUT_YAWS, _COIL_OUT_SLEN, s_head),
        )
        _set_eyes(p, dilate=0.92 + 0.08 * slide_f)
        _apply_tongue_flick(p, t, start=0.22, dur=0.62, reach=6.6, beats=2.0, pitch_bias=-8.0)
        fk.ground(p, target_y=0.06)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=False))


# ---------------------------------------------------------------------------
# Predatory Zero-Skid SnakeRail Constriction Entry & Exit
# (Continuous 3D Spiral Climb-Wrap In & Gravity-Settling Forward Track-Unspool Out!)
# ---------------------------------------------------------------------------
def _build_constrict_tracks():
    """Builds 2 100%-PURE ZERO-SKID 3D SnakeRail tracks for constrict_in & constrict_out:
      - CONSTR_IN : rev(IDLE) -> brisk predatory East-South S-sweep -> rev(CONSTR) climbing smoothly
                    onto the 2nd saddle tier over its own lower ring! (end_yaw = +84.7 deg exact!)
      - CONSTR_OUT: rev(CONSTR) -> front-left rim descent & smooth CW return loop -> rev(IDLE)
                    with every spine segment pouring strictly tangent along the groove! (end_yaw = +2.9 deg!)"""
    p_i0 = [_IDLE_BACK_PTS[0][0], _IDLE_BACK_PTS[0][2]]
    t_i0 = unit([-(_IDLE_BACK_PTS[1][0] - _IDLE_BACK_PTS[0][0]), 0.0, -(_IDLE_BACK_PTS[1][2] - _IDLE_BACK_PTS[0][2])])
    t_i0 = [t_i0[0], t_i0[2]]
    p_i26 = [_IDLE_BACK_PTS[-1][0], _IDLE_BACK_PTS[-1][2]]
    t_i26 = unit([_IDLE_BACK_PTS[-2][0] - _IDLE_BACK_PTS[-1][0], 0.0, _IDLE_BACK_PTS[-2][2] - _IDLE_BACK_PTS[-1][2]])
    t_i26 = [t_i26[0], t_i26[2]]
    rev_idle = [[q[0], q[2]] for q in reversed(_IDLE_BACK_PTS)]
    s0_idle = _poly_arclen_2d(rev_idle)[-1]
    idle_fwd_ext = (
        [[q[0], q[2]] for q in _IDLE_FWD_PTS[1:]]
        + [[_IDLE_FWD_PTS[-1][0] + t_i0[0] * 14.0, _IDLE_FWD_PTS[-1][2] + t_i0[1] * 14.0]]
    )

    rev_constr = [[q[0], q[2]] for q in reversed(_CONSTR_BASE_BACK)]
    rev_constr_ys = [q[1] for q in reversed(_CONSTR_BASE_BACK)]
    rev_constr_slen = _poly_arclen_2d(rev_constr)
    s0_constr = rev_constr_slen[-1]

    p_c26 = [_CONSTR_BASE_BACK[-1][0], _CONSTR_BASE_BACK[-1][2]]
    t_c26 = unit([_CONSTR_BASE_BACK[-2][0] - _CONSTR_BASE_BACK[-1][0], 0.0, _CONSTR_BASE_BACK[-2][2] - _CONSTR_BASE_BACK[-1][2]])
    t_c26 = [t_c26[0], t_c26[2]]
    p_c0 = [_CONSTR_BASE_BACK[0][0], _CONSTR_BASE_BACK[0][2]]
    t_c0 = unit([_CONSTR_BASE_BACK[0][0] - _CONSTR_BASE_BACK[1][0], 0.0, _CONSTR_BASE_BACK[0][2] - _CONSTR_BASE_BACK[1][2]])
    t_c0 = [t_c0[0], t_c0[2]]

    # 1. CONSTR_IN: brisk predatory sweep around East -> South -> NE entry into CONSTR[26] -> full rev(CONSTR)!
    # Tail vacates IDLE completely before head crosses South, so ZERO ground self-crossing!
    cin_entry = (
        rev_idle
        + _hermite_2d(p_i0, t_i0, [13.0, -56.0], [0.95, 0.31], 1.0, 1.0, 22)
        + _hermite_2d([13.0, -56.0], [0.95, 0.31], [30.0, -16.0], [0.05, 0.998], 0.95, 0.95, 24)
        + _hermite_2d([30.0, -16.0], [0.05, 0.998], [16.0, 42.0], [-0.99, 0.14], 0.95, 0.95, 26)
        + _hermite_2d([16.0, 42.0], [-0.99, 0.14], [-6.0, 32.0], [0.05, -0.998], 0.95, 0.95, 24)
        + _hermite_2d([-6.0, 32.0], [0.05, -0.998], p_c26, t_c26, 0.95, 0.95, 22)
    )
    cin_coil_start = _poly_arclen_2d(cin_entry)[-1]
    cin_body = cin_entry + rev_constr[1:]
    cin_s1 = _poly_arclen_2d(cin_body)[-1]
    cin_track = cin_body + [[q[0], q[2]] for q in _CONSTR_BASE_FWD[1:]]
    cin_slen = _poly_arclen_2d(cin_track)
    cin_yaws = _precompute_track_b1_yaws(cin_track, cin_slen, s0_idle, _IDLE_SEG_YAWS[0])

    # 2. CONSTR_OUT: rev(CONSTR) -> smooth West-rim descent -> wide CW loop onto IDLE[26] -> full rev(IDLE)!
    cout_body = (
        rev_constr
        + _hermite_2d(p_c0, t_c0, [-20.0, -1.0], [-0.28, 0.96], 0.95, 0.95, 22)
        + _hermite_2d([-20.0, -1.0], [-0.28, 0.96], [2.0, 30.0], [0.80, 0.60], 0.95, 0.95, 24)
        + _hermite_2d([2.0, 30.0], [0.80, 0.60], [34.0, 62.0], [0.05, 0.998], 0.95, 0.95, 24)
        + _hermite_2d([34.0, 62.0], [0.05, 0.998], [20.0, 96.0], [-0.99, 0.14], 1.0, 1.0, 24)
        + _hermite_2d([20.0, 96.0], [-0.99, 0.14], [6.0, 78.0], [-0.08, -0.997], 0.95, 0.95, 22)
        + _hermite_2d([6.0, 78.0], [-0.08, -0.997], p_i26, t_i26, 0.9, 0.9, 18)
        + rev_idle[1:]
    )
    cout_s1 = _poly_arclen_2d(cout_body)[-1]
    cout_track = cout_body + idle_fwd_ext
    cout_slen = _poly_arclen_2d(cout_track)
    cout_yaws = _precompute_track_b1_yaws(cout_track, cout_slen, s0_constr, _CONSTR_B1_YAW)

    return (
        (cin_track, cin_slen, cin_yaws, s0_idle, cin_s1, cin_coil_start),
        (cout_track, cout_slen, cout_yaws, s0_constr, cout_s1),
        (rev_constr_slen, rev_constr_ys),
    )


(
    (_CONSTR_IN_TRACK, _CONSTR_IN_SLEN, _CONSTR_IN_YAWS, _CONSTR_IN_S0, _CONSTR_IN_S1, _CONSTR_IN_COIL_S),
    (_CONSTR_OUT_TRACK, _CONSTR_OUT_SLEN, _CONSTR_OUT_YAWS, _CONSTR_OUT_S0, _CONSTR_OUT_S1),
    (_CONSTR_REV_SLEN, _CONSTR_REV_YS),
) = _build_constrict_tracks()


def _interp_1d(xs, ys, x):
    if x <= xs[0]:
        return ys[0]
    if x >= xs[-1]:
        return ys[-1]
    lo, hi = 0, len(xs) - 1
    while hi - lo > 1:
        mid = (lo + hi) >> 1
        if xs[mid] <= x:
            lo = mid
        else:
            hi = mid
    span = max(1e-6, xs[hi] - xs[lo])
    f = (x - xs[lo]) / span
    return ys[lo] + (ys[hi] - ys[lo]) * f


def _make_constrict_in_clip(fk, idle0, constrict0, length=4.0, steps=120):
    """100% Pure Zero-Skid Head-Led 3D Spiral Constriction Wrap (ZERO broom-sweep, ZERO elevator stop!):
      - Every spine bone glides strictly tangent along _CONSTR_IN_TRACK with zero sideways floor skid!
      - Head surges briskly around the prey, lays the heavy flat lower anchor ring on y = 2.852, then
        climbs continuously UP the 3D West spiral ramp (2.852 -> 10.10 px) directly over its own lower
        coil onto the upper muscular saddle tier, flashing a 56-deg Deep Crimson Vault bite-open as it
        crests the top rim before clamping hard inward (26 deg) into the prey cavity!"""
    max_slide = _CONSTR_IN_S1 - _CONSTR_IN_S0
    h_end = _CONSTR_BASE_FWD[-1]
    aim_end = unit([-h_end[0], -1.6, -h_end[2]])

    def y_at_s(s_val, _idx):
        if s_val <= _CONSTR_IN_COIL_S:
            return 2.852
        return _interp_1d(_CONSTR_REV_SLEN, _CONSTR_REV_YS, s_val - _CONSTR_IN_COIL_S)

    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return idle0
        if u >= 1.0:
            return constrict0

        # Brisk predatory acceleration into wrap, settling smoothly into the locked saddle coil
        slide_f = ease(min(1.0, u / 0.96))
        s_head = _CONSTR_IN_S0 + max_slide * slide_f

        back_pts, _ = _sample_track_back_chords_yfn(_CONSTR_IN_TRACK, _CONSTR_IN_SLEN, s_head, y_at_s)
        fwd_track = _sample_track_fwd_chords_yfn(
            _CONSTR_IN_TRACK, _CONSTR_IN_SLEN, s_head, back_pts[0],
            lambda s_v, j: y_at_s(s_v, 0) + (1.75 * (j / 3.0) if s_v > _CONSTR_IN_S1 - 8.0 else 0.0),
        )

        start_f = ease(min(1.0, u / 0.10))
        lock_f = ease(max(0.0, min(1.0, (u - 0.80) / 0.20)))
        fwd_pts = [back_pts[0]]
        for j in range(1, len(FWD_CHORDS) + 1):
            fi = [back_pts[0][k] + (_IDLE_FWD_PTS[j][k] - _IDLE_FWD_PTS[0][k]) for k in range(3)]
            ft = fwd_track[j]
            fc = [back_pts[0][k] + (_CONSTR_BASE_FWD[j][k] - _CONSTR_BASE_FWD[0][k]) for k in range(3)]
            mid = [fi[k] + (ft[k] - fi[k]) * start_f for k in range(3)]
            raw = [mid[k] + (fc[k] - mid[k]) * lock_f for k in range(3)]
            d = vsub(raw, fwd_pts[-1])
            dl = vlen(d) or 1e-6
            fwd_pts.append([fwd_pts[-1][k] + d[k] * (FWD_CHORDS[j - 1] / dl) for k in range(3)])

        p = _empty_pose()
        fd_live = unit(vsub(fwd_pts[-1], fwd_pts[-2]))
        # Shortest-arc azimuth interpolation into inward prey aim (NEVER passes through [0,0,0]!)
        az_live = math.degrees(math.atan2(fd_live[0], fd_live[2]))
        az_end = math.degrees(math.atan2(aim_end[0], aim_end[2]))
        az_cur = math.radians(az_live + _wrap180(az_end - az_live) * lock_f)
        hy = fd_live[1] * (1.0 - lock_f) + aim_end[1] * lock_f
        h_horiz = math.sqrt(max(1e-4, 1.0 - hy * hy))
        hd_dir = [math.sin(az_cur) * h_horiz, hy, math.cos(az_cur) * h_horiz]
        _apply_upright_3d_pose(
            p, back_pts, fwd_pts,
            head_dir=hd_dir,
            head_roll_add=4.5 * pulse(u, 0.72, 0.10, 0.08, 0.10),
            yaw_hint=_yaw_at_s(_CONSTR_IN_YAWS, _CONSTR_IN_SLEN, s_head),
        )

        # Predatory bite-open flash as head crests the top saddle rim (u=0.72..0.90), clamping down to exact 26 deg!
        bite_flash = pulse(u, 0.68, 0.12, 0.08, 0.12)
        clamp_hold = ease(max(0.0, min(1.0, (u - 0.78) / 0.18)))
        p["jaw"]["rotation"] = [max(52.0 * bite_flash, 26.0 * clamp_hold), 0.0, 0.0]

        # Muscular tension swell as the upper coil locks over the lower ring
        _apply_rib_breath(
            p,
            lambda tt: 0.75 * pulse(tt / length, 0.62, 0.16, 0.10, 0.12),
            t,
            railed=False,
            max_x=0.10,
            max_y=0.04,
            throat_flare=0.60 * bite_flash,
        )
        fierce = ease(min(1.0, u / 0.30))
        _set_eyes(p, dilate=1.0 + 0.90 * fierce, brow_pitch=7.5 * fierce, brow_roll=5.5 * fierce)
        fk.ground(p, target_y=0.06)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=False))


def _make_constrict_out_clip(fk, idle0, constrict0, length=4.4, steps=132):
    """100% Pure Zero-Skid SnakeRail Constriction Release (ZERO elevator-drop, ZERO tail broom-sweep!):
      - Jaws unclamp cleanly out of the prey cavity with a watchful check-for-life tongue flick
      - Head glides forward off the upper West rim down onto the dirt while EVERY spine segment pours
        strictly tangent along _CONSTR_OUT_TRACK as the upper tier settles smoothly under gravity once
        the lower coil slides out from beneath it -> lands bit-for-bit on idle(0)!"""
    max_slide = _CONSTR_OUT_S1 - _CONSTR_OUT_S0
    h_start = _CONSTR_BASE_FWD[-1]
    aim_start = unit([-h_start[0], -1.6, -h_start[2]])

    def pose_at(t):
        u = t / length
        if u <= 0.0:
            return constrict0
        if u >= 1.0:
            return idle0

        # Brief unclamp & watchful head lift (0..0.14), then continuous SnakeRail glide onto IDLE
        unclamp_f = ease(min(1.0, u / 0.16))
        slide_f = ease(max(0.0, min(1.0, (u - 0.05) / 0.91)))
        slide_px = max_slide * slide_f
        s_head = _CONSTR_OUT_S0 + slide_px

        # Gravity-aware 2-tier settle: upper loop rides solidly on top of lower loop while lower loop is
        # still underneath, then settles smoothly onto y=2.852 as the lower loop slides out from beneath!
        tier_live = 1.0 - smooth((slide_px - 18.0) / 36.0)

        def y_at_s(s_val, _idx):
            if s_val <= _CONSTR_OUT_S0:
                base_h = _interp_1d(_CONSTR_REV_SLEN, _CONSTR_REV_YS, s_val) - 2.852
                return 2.852 + base_h * tier_live
            # Smooth nose-down ramp off the upper West rim onto the savanna floor!
            rim_h = (_CONSTR_REV_YS[-1] - 2.852) * tier_live
            ramp_down = 1.0 - smooth((s_val - _CONSTR_OUT_S0) / 24.0)
            return 2.852 + rim_h * ramp_down

        back_pts, _ = _sample_track_back_chords_yfn(_CONSTR_OUT_TRACK, _CONSTR_OUT_SLEN, s_head, y_at_s)
        fwd_track = _sample_track_fwd_chords_yfn(_CONSTR_OUT_TRACK, _CONSTR_OUT_SLEN, s_head, back_pts[0], y_at_s)

        end_f = ease(max(0.0, min(1.0, (u - 0.86) / 0.14)))
        fwd_pts = [back_pts[0]]
        for j in range(1, len(FWD_CHORDS) + 1):
            fc = [back_pts[0][k] + (_CONSTR_BASE_FWD[j][k] - _CONSTR_BASE_FWD[0][k]) for k in range(3)]
            ft = fwd_track[j]
            fi = [back_pts[0][k] + (_IDLE_FWD_PTS[j][k] - _IDLE_FWD_PTS[0][k]) for k in range(3)]
            mid = [fc[k] + (ft[k] - fc[k]) * unclamp_f for k in range(3)]
            raw = [mid[k] + (fi[k] - mid[k]) * end_f for k in range(3)]
            d = vsub(raw, fwd_pts[-1])
            dl = vlen(d) or 1e-6
            fwd_pts.append([fwd_pts[-1][k] + d[k] * (FWD_CHORDS[j - 1] / dl) for k in range(3)])

        p = _empty_pose()
        fd_live = unit(vsub(fwd_pts[-1], fwd_pts[-2]))
        hd_dir = unit([
            aim_start[0] * (1.0 - unclamp_f) + fd_live[0] * unclamp_f,
            aim_start[1] * (1.0 - unclamp_f) + fd_live[1] * unclamp_f,
            aim_start[2] * (1.0 - unclamp_f) + fd_live[2] * unclamp_f,
        ])
        _apply_upright_3d_pose(
            p, back_pts, fwd_pts,
            head_dir=hd_dir,
            yaw_hint=_yaw_at_s(_CONSTR_OUT_YAWS, _CONSTR_OUT_SLEN, s_head),
        )
        p["jaw"]["rotation"] = [26.0 * (1.0 - unclamp_f), 0.0, 0.0]
        calm = ease(min(1.0, u / 0.65))
        _set_eyes(
            p,
            dilate=1.90 - 0.90 * calm,
            brow_pitch=7.5 * (1.0 - calm),
            brow_roll=5.5 * (1.0 - calm),
        )
        # Check-for-life tongue flick right after unclamping, plus cautious settle flick near idle!
        _apply_tongue_flick(p, t, start=0.72, dur=0.60, reach=6.6, beats=2.0, pitch_bias=-6.0)
        _apply_tongue_flick(p, t, start=3.35, dur=0.56, reach=6.2, beats=2.0, pitch_bias=-12.0)
        fk.ground(p, target_y=0.06)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=False))


# ---------------------------------------------------------------------------
# Living Idle, Curious Tongue Flick, Asymmetric Jaw-Walk Yawn & Cascading-Roll Death
# (All RailedBody-safe: exact 3D matrix-cancelled forebody pitch + scaleX breathing!)
# ---------------------------------------------------------------------------
def _apply_cancelled_forebody_pitch(p, pitch_deg):
    """Applies forebody lift/pitch on body_1..body_3 via exact 3D rotation matrices on top of
    _IDLE_BACK_PTS so body_4..tail_8 keep 0.000 deg residual tilt (ZERO tail dip on SnakeRail or land!)."""
    if abs(pitch_deg) < 1e-4:
        return
    w_back = [_upright_frame(vsub(_IDLE_BACK_PTS[i + 1], _IDLE_BACK_PTS[i])) for i in range(len(BACK_CHORDS))]
    w0 = mat_mul(w_back[0], _rot_x_mat(-pitch_deg))
    w1 = mat_mul(w_back[1], _rot_x_mat(-pitch_deg * 0.35))
    w_all = [w0, w1] + w_back[2:]
    p["body_1"]["rotation"] = mat_to_rot(w_all[0])
    for i in range(3):  # body_2, body_3, body_4
        bn = BACK_BONES[i]
        p[bn]["rotation"] = mat_to_rot(mat_mul(transpose(w_all[i]), w_all[i + 1]))


def _idle_breath_curve(t, length=7.2):
    tm = t % length
    b1 = 0.85 * pulse(tm, 0.30, 1.05, 0.40, 1.25)
    b2 = 0.72 * pulse(tm, 3.85, 0.95, 0.35, 1.15)
    return min(1.0, b1 + b2)


def _make_idle_clip(fk, length=7.2, steps=108):
    """Living 7.20 s 2-Beat Resting/Watchful Idle (100% RailedBody-safe, exact _idle_base_pose at t=0!):
      - Continuous slow heavy lung breathing (scaleX up to 1.085x) rippling down body_1..body_13
      - Beat 1 (0.00-3.80 s): Curious ground scent-dip, slow left scan with head-tilt, crisp forked
                              tongue flick (1.55-2.20 s), proud alert neck lift
      - Beat 2 (3.80-7.20 s): Calm right horizon scan, subtle second curiosity taste flick (5.15-5.68 s),
                              smooth settle back to exact _idle_base_pose()!"""
    idle0 = _idle_base_pose()

    def pose_at(t):
        tm = t % length
        if tm <= 1e-5 or abs(tm - length) <= 1e-5:
            return idle0
        p = _idle_base_pose()
        breath = _idle_breath_curve(tm, length)

        # Asymmetric curious head scan (zero sine-wave monotony!)
        scan_yaw = ramp(tm, [
            (0.00, 0.0), (1.10, 7.5), (1.95, 11.0), (2.95, 3.5),
            (4.10, -10.5), (5.35, -13.0), (6.30, -4.5), (7.20, 0.0),
        ])
        scan_pitch = ramp(tm, [
            (0.00, 0.0), (1.20, 3.5), (2.15, 2.0), (3.10, -5.0),
            (4.30, -2.5), (5.40, 2.5), (6.45, -1.5), (7.20, 0.0),
        ])
        head_tilt = ramp(tm, [
            (0.00, 0.0), (1.25, 4.5), (2.20, 3.5), (3.30, -1.5),
            (4.45, -5.0), (5.55, -3.5), (6.50, 0.5), (7.20, 0.0),
        ])
        poise = pulse(tm, 2.35, 0.65, 0.70, 0.75)

        p["neck_2"]["rotation"][0] -= 2.8 * poise + 1.0 * breath
        p["neck_2"]["rotation"][1] += scan_yaw * 0.25
        p["neck_1"]["rotation"][0] -= 2.2 * poise + 0.6 * breath
        p["neck_1"]["rotation"][1] += scan_yaw * 0.35
        p["head"]["rotation"][0] += 4.2 * poise + scan_pitch
        p["head"]["rotation"][1] += scan_yaw * 0.40
        p["head"]["rotation"][2] += head_tilt

        _apply_rib_breath(p, lambda tt: _idle_breath_curve(tt, length), tm, railed=True, max_x=0.085)
        _set_eyes(p, dilate=1.0 + 0.14 * poise + 0.08 * breath)
        _apply_tongue_flick(p, tm, start=1.55, dur=0.64, reach=6.6, beats=2.5, pitch_bias=-14.0)
        _apply_tongue_flick(p, tm, start=5.15, dur=0.52, reach=6.0, beats=2.0, pitch_bias=-15.0)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=True))


def _make_tongue_flick_clip(fk, length=1.35, steps=48):
    """Expressive Curious Stereo Scent-Check (1.35 s, 100% RailedBody-safe):
      - Graceful alert neck lift + inquisitive left-to-right pet head-tilt comparing stereo fork tips
      - Wide 7.4 px forked tongue reach (3 downward-ground + upward-air whip beats!) + slight lung inhale."""
    idle0 = _idle_base_pose()

    def pose_at(t):
        if t <= 0.0 or t >= length:
            return idle0
        u = t / length
        p = _idle_base_pose()
        lift = pulse(t, 0.05, 0.22, 0.66, 0.32)
        sweep = ramp(t, [(0.00, 0.0), (0.30, 1.0), (0.72, -0.85), (1.05, 0.20), (1.35, 0.0)])

        _apply_cancelled_forebody_pitch(p, -3.8 * lift)
        p["neck_2"]["rotation"][0] -= 9.5 * lift
        p["neck_2"]["rotation"][1] += sweep * 5.0
        p["neck_1"]["rotation"][0] -= 5.5 * lift
        p["neck_1"]["rotation"][1] += sweep * 6.5
        p["head"]["rotation"][0] += 15.5 * lift - 2.0 * abs(sweep)
        p["head"]["rotation"][1] += sweep * 7.5
        p["head"]["rotation"][2] += sweep * 7.5

        _apply_rib_breath(p, lambda tt: 0.65 * pulse(tt, 0.08, 0.28, 0.48, 0.35), t, railed=True, max_x=0.075)
        _set_eyes(p, dilate=1.0 + 0.24 * lift, brow_pitch=-1.5 * lift)
        _apply_tongue_flick(p, t, start=0.18, dur=0.76, reach=7.4, beats=3.0, pitch_bias=-4.0)
        fk.ground(p, target_y=0.06)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=False))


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

        spring_k = 1.0 + 1.05 * coil - 0.88 * lunge + 0.32 * yank

        ys = [2.852] * (pin_idx + 1)
        for i in range(pin_idx):
            u = 1.0 - (i / float(pin_idx))
            w_lift = (max(0.0, (u - 0.48) / 0.52)) ** 1.45
            ys[i] = 2.852 + (4.2 * coil + 6.0 * lunge - 0.7 * yank + 3.2 * guard) * w_lift

        front_pts = [None] * (pin_idx + 1)
        front_pts[pin_idx] = list(anchor_pt)
        for i in range(pin_idx - 1, -1, -1):
            u = 1.0 - (i / float(pin_idx))
            w_s = u * u * (3.0 - 2.0 * u)
            k_i = 1.0 + (spring_k - 1.0) * w_s
            seg_yaw = idle_seg_yaws[i] * k_i - 6.0 * yank * (u ** 1.4)
            seg_yaw = max(-68.0, min(68.0, seg_yaw))
            L = BACK_CHORDS[i]
            dv = ys[i] - ys[i + 1]
            hl = math.sqrt(max(1e-4, L * L - dv * dv))
            r = math.radians(seg_yaw)
            nxt = front_pts[i + 1]
            front_pts[i] = [nxt[0] - math.sin(r) * hl, ys[i], nxt[2] - math.cos(r) * hl]

        back_pts = front_pts + _IDLE_BACK_PTS[pin_idx + 1:]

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


def _make_gape_yawn_clip(fk, length=3.40, steps=84):
    """Iconic Real-Python Asymmetric Pterygoid Jaw-Realignment Yawn (3.40 s, 100% RailedBody-safe):
      - Graceful forebody arch (-9.5 deg matrix-cancelled!) + deep lung inflation (1.12x scaleX)
      - Full 70-deg Deep Crimson Vault stretch exposing all 6 gum rows & glottis breathing tube
      - Authentic asymmetric side-to-side lower-jaw walk (yaw +/-7.5 deg, roll +/-5.5 deg) realigning
        the skull, followed by a satisfied throat-swallow nod & cleanup forked tongue flick!"""
    idle0 = _idle_base_pose()

    def pose_at(t):
        if t <= 0.0 or t >= length:
            return idle0
        p = _idle_base_pose()
        lift = pulse(t, 0.14, 0.52, 1.55, 0.72)
        yawn = pulse(t, 0.42, 0.56, 0.85, 0.58)
        swallow = pulse(t, 2.28, 0.18, 0.10, 0.28)
        # Authentic asymmetric left-right pterygoid jaw-walk during peak yawn (0.70..2.10 s)
        walk_env = pulse(t, 0.65, 0.25, 0.90, 0.35)
        jaw_walk = math.sin(max(0.0, (t - 0.65) / 0.65) * math.pi * 2.0) * walk_env

        _apply_cancelled_forebody_pitch(p, -9.5 * lift)
        p["neck_2"]["rotation"][0] -= 13.0 * lift + 2.5 * yawn
        p["neck_1"]["rotation"][0] -= 8.5 * lift - 4.0 * swallow
        p["head"]["rotation"][0] += 18.0 * lift - 14.0 * yawn + 6.5 * swallow
        p["head"]["rotation"][1] += -3.5 * jaw_walk
        p["head"]["rotation"][2] += 6.0 * jaw_walk

        # Massive 70-deg yawn with asymmetric pterygoid jaw-walk yaw & roll!
        p["jaw"]["rotation"] = [70.0 * yawn + 4.0 * swallow, 7.5 * jaw_walk, 5.0 * jaw_walk]

        _apply_rib_breath(
            p,
            lambda tt: 0.95 * pulse(tt, 0.20, 0.65, 1.05, 0.85),
            t,
            railed=True,
            max_x=0.12,
            throat_flare=0.90 * yawn + 0.35 * swallow,
        )
        _set_eyes(p, dilate=1.0 + 0.40 * yawn, brow_pitch=-3.0 * yawn)
        _apply_tongue_flick(p, t, start=2.55, dur=0.62, reach=6.8, beats=2.0, pitch_bias=-8.0)
        fk.ground(p, target_y=0.06)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop=False))


def _make_death_clip(fk, length=2.20, steps=64):
    """Heavyweight Giant-Constrictor Collapse & Cascading Belly/Side Roll (2.20 s hold, RailedBody-safe!):
      - Phase 1 (0.00-0.48 s): Sharp convulsive forebody arch + 42-deg crimson gasp
      - Phase 2 (0.38-1.75 s): Cascading dead-weight side roll (rotZ) flowing from head (+68 deg cheek slump)
                               down neck -> forebody (+46 deg flank roll!) -> tapering along midbody so
                               pale ventral scales roll sideways visibly even on top of SnakeRail!
      - Phase 3 (1.65-2.20 s): Slack half-open jaw, fully dilated pupils, limply lolling dark forked tongue."""
    def pose_at(t):
        p = _idle_base_pose()
        spasm = pulse(t, 0.00, 0.16, 0.14, 0.32)
        slump = ramp(t, [(0.00, 0.0), (0.34, 0.08), (1.15, 0.82), (1.72, 1.00), (2.20, 1.00)])

        # Phase 1 convulsive arch (exact 3D matrix-cancelled so rear tail never dips under floor!)
        _apply_cancelled_forebody_pitch(p, -12.5 * spasm)

        # Phase 2 cascading gravity side-roll down body_1..body_12 (world target -> child-parent deltas!)
        b1_roll_f = ramp(t, [(0.00, 0.0), (0.42, 0.0), (1.28, 0.85), (1.78, 1.0), (2.20, 1.0)])
        b1_roll = 44.0 * b1_roll_f
        p["body_1"]["rotation"][2] += b1_roll
        prev_roll = b1_roll
        for idx in range(2, 19):
            # Cascade roll smoothly down to body_14 (+44 deg -> +6 deg), leaving tail settled heavy
            lag = 0.035 * (idx - 1)
            f_i = ramp(t, [(0.0, 0.0), (0.42 + lag, 0.0), (1.30 + lag * 0.8, 0.85), (min(2.15, 1.78 + lag * 0.5), 1.0), (2.20, 1.0)])
            fade = max(0.0, 1.0 - (idx - 1) / 14.0)
            w_roll = (44.0 * (0.14 + 0.86 * fade)) * f_i
            p[f"body_{idx}"]["rotation"][2] += (w_roll - prev_roll)
            prev_roll = w_roll

        # Head & neck throw back in gasp then slump heavily sideways onto cheek
        p["neck_2"]["rotation"][0] += -10.0 * spasm + 5.0 * slump
        p["neck_2"]["rotation"][1] += 8.0 * slump
        p["neck_2"]["rotation"][2] += 10.0 * slump
        p["neck_1"]["rotation"][0] += -7.0 * spasm + 4.0 * slump
        p["neck_1"]["rotation"][1] += 14.0 * slump
        p["neck_1"]["rotation"][2] += 8.0 * slump
        p["head"]["rotation"][0] += 8.0 * spasm + 5.0 * slump
        p["head"]["rotation"][1] += 16.0 * slump
        p["head"]["rotation"][2] += 12.0 * slump  # Total head world roll ~74 deg onto side cheek!

        p["jaw"]["rotation"] = [42.0 * spasm + 22.0 * slump, 3.0 * slump, 0.0]
        # Dark forked tongue lolls limply sideways over the cheek (angled slightly up/side -> 0.0 px ground clip!)
        t_out = ramp(t, [(0.00, 0.0), (0.55, 0.0), (1.35, 1.0), (2.20, 1.0)])
        p["tongue_base"]["position"] = [0.0, 0.0, -4.6 * t_out]
        p["tongue_base"]["rotation"] = [-4.0 * t_out, 14.0 * t_out, 0.0]
        p["tongue_fork"]["rotation"] = [-6.0 * t_out, 18.0 * t_out, 0.0]
        p["tongue_tip_left"]["rotation"] = [-4.0 * t_out, 22.0 * t_out, 0.0]
        p["tongue_tip_right"]["rotation"] = [-6.0 * t_out, -10.0 * t_out, 0.0]

        _set_eyes(p, dilate=1.0 + 0.95 * slump, brow_pitch=-2.0 * slump)
        fk.ground(p, target_y=0.06)
        return p

    return _unwrap_clip_rotations(build_clip(length, pose_at, steps, loop="hold"))


def build_all_clips(bones):
    """Builds all 24 African Rock Python clips and returns (clips_dict, gait_speeds_px_per_sec)."""
    fk = _FKGrounder(bones)
    clips = {}
    speeds = {}

    idle0 = _idle_base_pose()
    coil0 = _coil_rest_pose(fk, ph=0.0, t=0.0, with_flick=False, lift=1.0)
    sleep0 = _sleep_pose(fk, t=0.0, living=False)
    constrict0 = _constrict_pose(fk, t=0.0, living=False)
    hiss_flat = _alert_hiss_pose(fk, ph=0.0, t=0.0, with_feint=False, stance=0.0)
    hiss0 = _alert_hiss_pose(fk, ph=0.0, t=0.0, with_feint=False, stance=1.0)
    turret0 = _alert_turret_pose(fk, ph=0.0, t=0.0, with_hiss=False, rise_f=1.0)

    for lbl, pose in (("coil_rest", coil0), ("sleep", sleep0), ("constrict", constrict0),
                      ("alert_hiss", hiss0), ("alert_turret", turret0)):
        ov, bname = fk.head_body_overlap(pose)
        max_ry = max(abs(pose[f"body_{i}"]["rotation"][1]) for i in range(2, 17))
        max_rx = max(abs(pose[f"body_{i}"]["rotation"][0]) for i in range(2, 17))
        print(f"  check [{lbl:12s}]: head_ov={ov:+.2f} px ({bname or 'none'}), max_mid_ry={max_ry:.1f} deg, max_mid_rx={max_rx:.1f} deg")

    # Core rest, sleep & sensing:
    # - Living 7.2s idle & 1.35s stereo tongue_flick
    # - Rebuilt Casual Sun-Bask / Pet Lounge (HEAD-LED Left-Turn coil_in / 9.6s awake coil_rest / coil_out)
    # - Deep Cinnamon-Roll Sleep (HEAD-LED Right-Turn sleep_in / 10.0s tucked sleep / over-coil bridge sleep_out)
    clips["idle"] = _make_idle_clip(fk, length=7.2, steps=108)
    clips["coil_in"] = _make_coil_in_clip(fk, idle0, coil0, length=4.4, steps=132)
    clips["coil_rest"] = _unwrap_clip_rotations(build_clip(9.6, lambda t: _coil_rest_pose(fk, (t / 9.6) % 1.0, t, True, 1.0), 160, loop=True))
    clips["coil_out"] = _make_coil_out_clip(fk, idle0, coil0, length=5.2, steps=156)
    clips["sleep_in"] = _make_sleep_in_clip(fk, idle0, sleep0, length=4.4, steps=132)
    clips["sleep"] = _unwrap_clip_rotations(build_clip(10.0, lambda t: _sleep_pose(fk, t, living=True), 160, loop=True))
    clips["sleep_out"] = _make_sleep_out_clip(fk, idle0, sleep0, length=5.0, steps=150)
    clips["tongue_flick"] = _make_tongue_flick_clip(fk, length=1.35, steps=48)

    # Locomotion (3 serpenoid ground-track gaits w/ SnakeRail attitude overlays + hydrodynamic surface swim)
    clips["slither"], speeds["slither"] = _make_slither_clip(
        length=2.0, alpha_deg=38.0, wavelength=72.0, steps=44,
        head_lift=1.0, brow_pitch=0.0, brow_roll=0.0, pupil_dilate=1.0,
        flick_at=0.68, bank_deg=3.2, breath_amp=0.055,
    )
    clips["slither_prowl"], speeds["slither_prowl"] = _make_slither_clip(
        length=2.8, alpha_deg=26.0, wavelength=72.0, steps=48,
        head_lift=0.55, brow_pitch=5.5, brow_roll=3.0, pupil_dilate=1.50,
        flick_at=1.05, bank_deg=2.0, breath_amp=0.065,
    )
    clips["slither_fast"], speeds["slither_fast"] = _make_slither_clip(
        length=1.25, alpha_deg=48.0, wavelength=72.0, steps=32,
        head_lift=1.38, brow_pitch=4.5, brow_roll=2.5, pupil_dilate=1.40,
        flick_at=None, bank_deg=5.8, breath_amp=0.075,
    )
    clips["swim"] = _make_swim_clip(length=1.8, steps=36)

    # Threat 1 (Open Ground): SnakeRail-grade towering S-hook hiss & bluff-feint (5.60 s living loop!)
    clips["alert_hiss_in"] = _unwrap_clip_rotations(_make_hiss_in_clip(fk, idle0, hiss_flat, length=1.25, steps=34))
    clips["alert_hiss"] = _unwrap_clip_rotations(build_clip(5.6, lambda t: _alert_hiss_pose(fk, (t / 5.6) % 1.0, t, True, 1.0), 112, loop=True))
    clips["alert_hiss_out"] = _unwrap_clip_rotations(_make_hiss_out_clip(fk, idle0, hiss_flat, length=1.30, steps=34))

    # Threat 2 (Coiled Fortress): Option 3 — Concertina Recoil In + Forward Track-Unspool Out + 8.0s Showpiece!
    clips["alert_turret_in"] = _make_turret_in_clip(fk, idle0, turret0, length=2.4, steps=72)
    clips["alert_turret"] = _unwrap_clip_rotations(build_clip(8.0, lambda t: _alert_turret_pose(fk, (t / 8.0) % 1.0, t, True, 1.0), 160, loop=True))
    clips["alert_turret_out"] = _make_turret_out_clip(fk, idle0, turret0, length=2.6, steps=78)

    # Predation & jaw stretch (Zero-skid SnakeRail 3D spiral constrict_in / 6.0s living constrict / track-unspool constrict_out!)
    clips["strike_lunge"] = _make_strike_lunge_clip(fk)
    clips["constrict_in"] = _make_constrict_in_clip(fk, idle0, constrict0, length=4.0, steps=128)
    clips["constrict"] = _unwrap_clip_rotations(build_clip(6.0, lambda t: _constrict_pose(fk, t, living=True), 120, loop=True))
    clips["constrict_out"] = _make_constrict_out_clip(fk, idle0, constrict0, length=4.8, steps=144)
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
            "about": "Posture state machine (ClipMap): head-led transitions for casual coiled lounge and deep cinnamon-roll sleep, plus hiss-feint, turret fortress, and constriction.",
            "standing": {"hold": "idle"},
            "coiled": {"hold": "coil_rest", "down": "coil_in", "up": ["coil_out"]},
            "sleeping": {"hold": "sleep", "down": "sleep_in", "up": ["sleep_out"]},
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
