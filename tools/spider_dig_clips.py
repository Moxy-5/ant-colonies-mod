"""The king baboon spider digs its own burrow: the key poses (the dig plan's step 2, docs/plans/spider-dig.md; 2026-12-05,
the user: "Looks good, step 2"). Made on the burrow clips' machinery (spider_burrow_clips.py: Neon's leg solver, the
palps raised till clear, the parts-in-the-earth check), against the dig's own blocks at each pose's stage.

    python tools/spider_dig_clips.py check     every key pose against its stage's blocks: no part in the earth, every
                                               planted foot on its hold, the ball clear of the earth
    python tools/spider_dig_clips.py page      the dig's look page with the key poses (references/spider_dig_look.html,
                                               written by spider_dig_preview.py)

The reference (read muted, frame by frame, 2026-12-05; the plan's "References"): a keeper's video of a big female king
baboon at a fresh hole. It digs head down in the mouth for minutes at a time with only its abdomen showing, sticking up
out of the hole and rocking, its back legs braced on the rim and the ground outside; it comes up rear first, abdomen
out first, its back legs feeling for the rim behind; out on top its legs I and palps are held up and forward with their
tips curled down round the load in front of its jaws. No flick was filmed: the flick is the wolf spiders' and trapdoor
spiders' (a quick kick of legs I and the palps throws the pellet away from the entrance).

Everything is in the spider's model px about the hole's middle at the ground (x east, y up, z south), as in
spider_burrow_clips.py. Every number is my pick.
"""
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))

import spider_burrow_blocks as sbb  # noqa: E402
import spider_burrow_clips as sbc  # noqa: E402
from model_parts import clip as build_clip, euler, mat_vec, vsub  # noqa: E402

sa, MODEL, lab = sbc.sa, sbc.MODEL, sbc.lab
SCALE, GP, BLK, HALF = sbc.SCALE, sbc.GP, sbc.BLK, sbc.HALF
RIG, LEGS = sbc.RIG, sbc.LEGS
LEG_BONES = {n for k in LEGS for n in RIG["legs"][k]["names"]}


# --- the dig's blocks at a stage (the look page's cellAt, as solid ground) ------------------------------------------
def dug_solid(stage):
    """Whether the ground is solid at a point at a stage of the dig (0 the spot, 1 to 13 the trips done, then the
    lining and threads): the mouth's block dug 4 px a trip and through at 4, the shaft's block the same (5 to 8), its
    side opened into the chamber at 9, the chamber's tunnel 4, 8, 12 px in (10 to 12) and hollowed at 13. The pits and
    the shaft have the finished opening's shape (8 px across, the corners stepped in a pixel)."""
    s = stage

    def solid(x, y, z):
        gx, gy, gz = x * SCALE, y * SCALE, z * SCALE
        if gy >= 0.0:
            return False
        if gy >= -32.0 and -8.0 <= gx < 8.0 and -8.0 <= gz < 8.0:
            cx, cz = int(math.floor(gx + 8.0)), int(math.floor(gz + 8.0))
            if gy >= -16.0:
                return not (sbb.opening(cx, cz) and gy >= -4.0 * min(s, 4))
            if s < 5:
                return True
            if s < 9:
                return not (sbb.opening(cx, cz) and gy >= -16.0 - 4.0 * (s - 4))
            return not sbb.opening(cx, cz, lower=True)
        if 8.0 <= gx < 24.0 and -8.0 <= gz < 8.0 and -32.0 <= gy < -16.0:
            if s < 10:
                return True
            if s < 13:
                return not (gx < 8.0 + 4.0 * (s - 9) and -4.0 <= gz < 4.0)
            return False
        return True
    return solid


def use_stage(stage):
    """Every check of spider_burrow_clips (depth_in, check_clip, clear_palp) reads its module's solid(): the stage's."""
    sbc.solid = dug_solid(stage)


class at_stage:
    """The blocks at a stage while a cached step is worked out, the caller's put back after (2026-12-05: the dig's
    stance, first worked out inside a later trip's planning, left stage 1's blocks under that trip's legs, so a trip
    planned in a fresh process differed from one planned after trip 1)."""

    def __init__(self, stage):
        self.stage = stage

    def __enter__(self):
        self.before = sbc.solid
        use_stage(self.stage)

    def __exit__(self, *exc):
        sbc.solid = self.before


def floor_at(stage):
    """The dug floor's height under the hole's middle (model px): the face the trip digs."""
    s = min(stage, 8)
    return -4.0 * GP * s


class Shape:
    """A stand-in for a move's profile where only its frame is read (clear_palp)."""

    def __init__(self, frame):
        self.frame = frame


# --- a pose ------------------------------------------------------------------------------------------------------------
def pitched(pitch, bend, roll=0.0):
    """A pose at rest with its body pitched about the waist (body_pose's way: + puts the head down) and the abdomen
    bent at the waist."""
    p = sa._empty_pose()
    m = euler([pitch, 0.0, roll])
    rel = vsub(sbc.PEDICEL, sbc.BODY_PIV)
    t = mat_vec(m, rel)
    p["body"]["position"] = [rel[0] - t[0], rel[1] - t[1], rel[2] - t[2]]
    p["body"]["rotation"] = [pitch, 0.0, roll]
    p["abdomen"]["rotation"] = [bend, 0.0, 0.0]
    return p


def fang_point(p):
    """The fang tips' middle (each fang's corner farthest from its pivot), in the model's own coordinates."""
    lp = sbc.lab_pose(p)
    tips = []
    for bone, corners, _ in MODEL.posed(lp):
        if bone in ("fang_left", "fang_right"):
            piv = MODEL.world(bone, tuple(MODEL.by[bone].get("pivot", (0.0, 0.0, 0.0))), lp)
            tips.append(max(corners, key=lambda c: math.dist(c, piv)))
    return [sum(c[j] for c in tips) / len(tips) for j in range(3)]


def jaw_point(p, ahead=0.0, down=0.0):
    """A point in front of and under the jaws, in the body's own way (ahead along its -z, down along its -y), in the
    model's coordinates: where the ball is held."""
    base = fang_point(sa._empty_pose())
    local = (base[0], base[1] - down, base[2] - ahead)
    return MODEL.world("body", local, sbc.lab_pose(p))


def body_depth(p, fr):
    """How deep the body, abdomen, jaws and the rest go into the ground (the legs and palps left out: they are solved
    and cleared after)."""
    worst = 0.0
    for bone, corners, _ in MODEL.posed(sbc.lab_pose(p)):
        if bone in LEG_BONES or bone.startswith("pedipalp_"):
            continue
        for q in sbc.sample_points(corners):
            worst = max(worst, sbc.depth_in(fr.to_world(q)))
    return worst


def place_body(fr, pitch, bend, at, by="fangs"):
    """A pose pitched and bent, its root moved so that its fang tips (by="fangs") or its waist (by="waist") are at
    the burrow point at."""
    p = pitched(pitch, bend)
    here = fang_point(p) if by == "fangs" else list(sbc.PEDICEL)
    want = sbc.to_frame(fr, at)
    p["root"]["position"] = [want[i] - here[i] for i in range(3)]
    if by == "fangs":                  # then down till its lowest part (the jaws' front, its face) rests on at's height
        low = min(c[1] for bone, corners, _ in MODEL.posed(sbc.lab_pose(p))
                  if not (bone in LEG_BONES or bone.startswith("pedipalp_")) for c in corners)
        p["root"]["position"][1] += want[1] - low
    return p


def fit_body(fr, at, pitch0, bend0, by="fangs", pitches=24.0, bends=(-30.0, 20.0)):
    """The pitch and bend nearest the wanted ones (pitch first) whose body is clear of the earth."""
    best = None
    for dp in [0.0] + [s * k * 2.5 for k in range(1, int(pitches / 2.5) + 1) for s in (1, -1)]:
        for bend in sorted([bends[0] + 5.0 * i for i in range(int((bends[1] - bends[0]) / 5.0) + 1)],
                           key=lambda b: abs(b - bend0)):
            p = place_body(fr, pitch0 + dp, bend, at, by)
            if body_depth(p, fr) <= 0.3:
                cost = abs(dp) + 0.3 * abs(bend - bend0)
                if best is None or cost < best[0]:
                    best = (cost, pitch0 + dp, bend)
                break
        if best is not None and best[0] <= abs(dp):
            break
    if best is None:
        raise ValueError(f"no body fits at {at} near pitch {pitch0}")
    return place_body(fr, best[1], best[2], at, by), best[1], best[2]


# --- the feet's holds on the dug ground --------------------------------------------------------------------------------
def surface_spots(solid, near, radius, step=1.0):
    """Points on the ground's faces within radius of near (burrow model px), each with its face's normal (out of the
    ground), on the blocks' own pixel grid."""
    out = {}
    n = int(radius / step)
    for i in range(-n, n + 1):
        for j in range(-n, n + 1):
            for k in range(-n, n + 1):
                p = [near[0] + i * step, near[1] + j * step, near[2] + k * step]
                if math.dist(p, near) > radius or solid(*p):
                    continue
                for ax in range(3):
                    for sg in (1.0, -1.0):
                        q = list(p)
                        q[ax] -= sg * step
                        if not solid(*q):
                            continue
                        g = p[ax] * SCALE
                        spot = list(p)
                        spot[ax] = (math.floor(g) if sg > 0 else math.ceil(g)) / SCALE
                        nrm = [0.0, 0.0, 0.0]
                        nrm[ax] = sg
                        out[tuple(round(v, 2) for v in spot) + tuple(nrm)] = (spot, nrm)
    return list(out.values())


def leg_fit(p, fr, key, target, normal, a3=0.0):
    """One leg sent to a burrow point (its face's normal): how deep the leg goes into the earth past what its hairs and
    pads may, and how far its pad falls short of the point."""
    tgt = sbc.to_frame(fr, target)
    sa._solve_leg_ik_climb(p, key, tgt, normal_w=tuple(sbc.turn_to_frame(fr, normal)), a3_bias=a3)
    lp = sbc.lab_pose(p)
    xf = MODEL.transforms(lp)
    names = RIG["legs"][key]["names"]
    worst = 0.0
    for i, (bone, corners, _) in enumerate(MODEL.cubes):
        if bone not in names:
            continue
        allow = sbc.HAIR_DEPTH if sbc.PARTS[i] == "hair_leg" else 0.35
        for q in sbc.sample_points([lab.place(MODEL._steps(bone, xf), c) for c in corners]):
            worst = max(worst, sbc.depth_in(fr.to_world(q)) - allow)
    return max(0.0, worst), math.dist(sbc.foot_tip(p, key, xf), tgt)


def find_hold(p, fr, key, want, radius=7.0, faces=None):
    """The foothold nearest the wanted burrow point where the leg is clear of the earth and reaches (within 1 px);
    faces: the normals allowed (else any)."""
    best = None
    for spot, n in surface_spots(sbc.solid, want, radius):
        if faces and tuple(n) not in faces:
            continue
        d = math.dist(spot, want)
        if best is not None and d >= best[0]:
            continue
        deep, miss = leg_fit(p, fr, key, spot, n)
        if deep <= 0.1 and miss <= sbc.REACH_SLACK:
            best = (d, spot, n)
    if best is None:
        raise ValueError(f"no hold for {key} near {[round(v, 1) for v in want]}")
    return best[1], best[2]


UP_N, DOWN_N = (0.0, 1.0, 0.0), (0.0, -1.0, 0.0)
NORTH_WALL, SOUTH_WALL = (0.0, 0.0, 1.0), (0.0, 0.0, -1.0)    # the faces of the hole's north and south walls


def side(key, fr):
    """Which way a leg's side lies in the burrow (z): left legs (+x in the model) south when facing east."""
    left = key[0] == "l"
    return (1.0 if left else -1.0) * (1.0 if fr.facing == "east" else -1.0)


# --- the four key poses ------------------------------------------------------------------------------------------------
class Key:
    """A key pose: its pose, frame, stage, the ball (a burrow point or None), its holds, what the page says."""

    def __init__(self, name, stage, fr, pose, holds, ball, label, cam):
        self.name, self.stage, self.fr, self.pose, self.holds = name, stage, fr, pose, holds
        self.ball, self.label, self.cam = ball, label, cam


def _legs(p, fr, wants, curls=None):
    """Each leg onto its hold nearest its wanted point (wants: key -> (point, faces)), or curled to a point in the air
    (curls: key -> (point, normal))."""
    holds = {}
    for key in LEGS:
        if curls and key in curls:
            pt, n = curls[key]
            sa._solve_leg_ik_climb(p, key, sbc.to_frame(fr, pt), normal_w=tuple(sbc.turn_to_frame(fr, n)), a3_bias=0.0)
            continue
        pt, faces = wants[key]
        holds[key] = find_hold(p, fr, key, pt, faces=faces)
    for key, (spot, n) in holds.items():
        sa._solve_leg_ik_climb(p, key, sbc.to_frame(fr, spot), normal_w=tuple(sbc.turn_to_frame(fr, n)), a3_bias=0.0)
    return holds


def _palps(p, fr, yaw, lift, bend):
    for s in "lr":
        sbc.clear_palp(p, Shape(fr), s, yaw, lift, bend)


def _jaws(p, chel, fang=0.0):
    for s in ("left", "right"):
        p[f"chelicera_{s}"]["rotation"] = [chel, 0.0, 0.0]
        p[f"fang_{s}"]["rotation"] = [fang, 0.0, 0.0]


def shallow_bite():
    """Trip 2 (the mouth dug 4 px): head down in the shallow pit, its jaws in the floor's middle, its abdomen sticking
    up out of the hole over the west rim; legs I raking on the pit's floor beside the jaws, II braced on the pit's side
    walls, III and IV on the ground outside (the reference's minutes of digging with only the abdomen showing)."""
    stage = 1
    use_stage(stage)
    fr = sbc.Frame(0.0, 0.0, "east")
    f = floor_at(stage)
    p, pitch, bend = fit_body(fr, [1.5, f + 0.3, 0.0], 55.0, -10.0)
    _jaws(p, 10.0)
    _palps(p, fr, 10.0, 50.0, 30.0)      # forward along the floor, the tips curled down onto it
    wants = {}
    for key in LEGS:
        z = side(key, fr)
        wall = {SOUTH_WALL} if z > 0 else {NORTH_WALL}
        wants[key] = {"1": ([4.0, f, 7.0 * z], {UP_N}),
                      "2": ([-1.0, -7.0, 11.4 * z], wall),
                      "3": ([-4.0, 0.0, 14.0 * z], {UP_N}),
                      "4": ([-15.0, 0.0, 9.0 * z], {UP_N})}[key[1]]
    holds = _legs(p, fr, wants)
    return Key("dig_key_shallow_bite", stage, fr, p, holds, None,
               "The shallow bite (trip 2): head down in the pit, its abdomen up out of the hole, the back legs braced "
               "outside; the jaws work the floor, legs I rake it back", (pitch, bend))


def deep_bite():
    """Trip 8 (the shaft dug 12 px): all the way in, head down at the shaft's floor, its belly to the west wall it
    came down; legs I raking on the floor, II, III and IV braced on the side walls one above the other."""
    stage = 7
    use_stage(stage)
    fr = sbc.Frame(0.0, 0.0, "east")
    f = floor_at(stage)
    p, pitch, bend = fit_body(fr, [1.0, f + 0.3, 0.0], 80.0, -5.0)
    _jaws(p, 10.0)
    _palps(p, fr, -10.0, 0.0, -30.0)     # down beside the jaws, the tips turned onto the floor
    wants = {}
    for key in LEGS:
        z = side(key, fr)
        wall = {SOUTH_WALL} if z > 0 else {NORTH_WALL}
        wants[key] = {"1": ([4.0, f, 7.0 * z], {UP_N}),
                      "2": ([1.0, f + 8.0, 11.4 * z], wall),
                      "3": ([-1.0, f + 16.0, 11.4 * z], wall),
                      "4": ([-3.0, f + 25.0, 11.4 * z], wall)}[key[1]]
    holds = _legs(p, fr, wants)
    return Key("dig_key_deep_bite", stage, fr, p, holds, None,
               "The deep bite (trip 8): all the way down, head first at the shaft's floor, its feet braced on the side "
               "walls one above the other", (pitch, bend))


BALL_AHEAD, BALL_DOWN = 2.0, 2.6           # the ball's middle in front of and under the fang tips (model px)


def haul_up():
    """Trip 8's haul (the shaft dug through): rear first up the shaft and out over the west rim, the ball held in the
    jaws and palps, legs I curled down round it (the reference, 21.5 to 24 s); II and III braced on the side walls,
    IV reaching back over the rim for the ground behind it."""
    stage = 8
    use_stage(stage)
    fr = sbc.Frame(0.0, 0.0, "east")
    p, pitch, bend = fit_body(fr, [-3.0, -9.0, 0.0], 72.0, -14.0, by="waist")
    _jaws(p, -4.0)
    ball = jaw_point(p, BALL_AHEAD, BALL_DOWN)
    _palps(p, fr, 8.0, -28.0, -12.0)
    bw = fr.to_world(ball)
    curls = {}
    for key in ("l1", "r1"):
        z = side(key, fr)
        curls[key] = ([bw[0] + 1.5, bw[1] - 1.0, bw[2] + 3.6 * z], (0.0, 0.0, z))
    wants = {}
    for key in ("l2", "r2", "l3", "r3", "l4", "r4"):
        z = side(key, fr)
        wall = {SOUTH_WALL} if z > 0 else {NORTH_WALL}
        wants[key] = {"2": ([1.0, -24.0, 11.4 * z], wall),
                      "3": ([-2.0, -14.0, 11.4 * z], wall),
                      "4": ([-15.0, 0.0, 9.0 * z], {UP_N})}[key[1]]
    holds = _legs(p, fr, wants, curls)
    return Key("dig_key_haul_up", stage, fr, p, holds, bw,
               "The haul (trip 8): rear first up the shaft and over the rim, the ball of soil in its jaws and palps, "
               "legs I curled round it; the back legs feel for the ground behind", (pitch, bend))


FLICK_AHEAD, FLICK_UP, FLICK_SPREAD = 10.0, 3.0, 4.0   # the ball just let go: ahead of and above the fang tips (px)
FLICK_N = (1.0, 0.0, 0.0)                              # legs I's pads turned to the ball (the way back, facing west)


def flick():
    """Out on the ground west of the hole, turned half round (facing west, away from the hole): its front raised, legs
    I and the palps thrown forward and up, the ball just let go a little ahead of its jaws, on its way to land 2
    blocks out past where the silk will lie."""
    stage = 8
    use_stage(stage)
    fr = sbc.Frame(0.0, 0.0, "west")
    p = pitched(-20.0, 8.0)
    waist = [-36.0, sbc.HEIGHT + 1.6, 0.0]
    want = sbc.to_frame(fr, waist)
    p["root"]["position"] = [want[i] - sbc.PEDICEL[i] for i in range(3)]
    _jaws(p, -12.0, -6.0)
    _palps(p, fr, -8.0, 34.0, -16.0)
    ball = jaw_point(p, FLICK_AHEAD, -FLICK_UP)
    bw = fr.to_world(ball)
    curls = {}
    for key in ("l1", "r1"):                 # legs I swung forward and up, their tips just behind the ball's sides
        s_ = 1.0 if key[0] == "l" else -1.0
        base = fang_point(sa._empty_pose())
        tip = fr.to_world(MODEL.world("body", (base[0] + s_ * FLICK_SPREAD, base[1] + FLICK_UP + 1.0,
                                               base[2] - FLICK_AHEAD + 3.0), sbc.lab_pose(p)))
        curls[key] = (tip, FLICK_N)
    wants = {}
    for key in ("l2", "r2", "l3", "r3", "l4", "r4"):
        z = side(key, fr)
        wants[key] = {"2": ([-48.0, 0.0, 15.5 * z], {UP_N}),
                      "3": ([-35.0, 0.0, 17.0 * z], {UP_N}),
                      "4": ([-21.5, 0.0, 13.5 * z], {UP_N})}[key[1]]
    holds = _legs(p, fr, wants, curls)
    return Key("dig_key_flick", stage, fr, p, holds, bw,
               "The flick: out on the ground, turned away from the hole, its front thrown up; legs I and the palps "
               "kick the ball away to land 2 blocks out", (-20.0, 8.0))


def keys():
    return [shallow_bite(), deep_bite(), haul_up(), flick()]


# --- checks ------------------------------------------------------------------------------------------------------------
BALL_HALF = (1.0 * GP, 1.05 * GP)            # the held clod's half width and half height (2 by 2.1 game px with its lump)


def ball_depth(bw):
    worst = 0.0
    hw, hh = BALL_HALF
    for dx in (-hw, 0.0, hw):
        for dy in (-hh, 0.0, hh):
            for dz in (-hw, 0.0, hw):
                worst = max(worst, sbc.depth_in([bw[0] + dx, bw[1] + dy, bw[2] + dz]))
    return worst


def still(p):
    return build_clip(0.05, lambda t: p, 1, loop="hold")


def check():
    bad = 0
    made = []
    for make in (shallow_bite, deep_bite, haul_up, flick):
        try:
            made.append(make())
        except ValueError as e:
            print(f"{make.__name__}: {e}")
            bad += 1
    for k in made:
        use_stage(k.stage)
        faults = sbc.check_clip(k.name, still(k.pose), k.fr, quiet=True)
        xf = MODEL.transforms(sbc.lab_pose(k.pose))
        misses = {key: round(math.dist(sbc.foot_tip(k.pose, key, xf), sbc.to_frame(k.fr, spot)), 2)
                  for key, (spot, n) in k.holds.items()}
        far = {key: m for key, m in misses.items() if m > sbc.REACH_SLACK}
        bd = ball_depth(k.ball) if k.ball else 0.0
        print(f"{k.name} (stage {k.stage}, pitch {k.cam[0]:.1f}, bend {k.cam[1]:.1f}): "
              f"{len(faults)} parts in the earth" + (f" (worst {max(f[2] for f in faults)} px, "
                                                      + ", ".join(sorted({f[1] for f in faults})) + ")" if faults else "")
              + f"; feet {'all on their holds' if not far else 'off: ' + str(far)} (worst {max(misses.values())} px)"
              + (f"; the ball {'clear' if bd <= 0.3 else f'{bd:.2f} px in the earth'}" if k.ball else ""))
        bad += len(faults) + len(far) + (bd > 0.3)
    print("all clear" if not bad else f"{bad} faults")
    return bad


# --- the page's data -----------------------------------------------------------------------------------------------------
def page_data():
    """What the look page needs for each key pose: its stage, where the spider stands and faces (blocks, the page's
    turn), its pose as a still clip (written for the shared viewer), the ball's middle (blocks) and the camera."""
    import spider_burrow_life_page as life
    cams = {"dig_key_shallow_bite": ([-0.6, 0.3, -1.25], [-0.1, -0.12, 0.0]),
            "dig_key_deep_bite": ([0.3, -1.1, -1.0], [0.0, -1.5, 0.0]),
            "dig_key_haul_up": ([0.35, -0.15, -1.3], [-0.1, -0.3, 0.0]),
            "dig_key_flick": ([-1.6, 0.45, -0.7], [-0.85, 0.08, 0.0])}
    out = []
    for k in keys():
        out.append({"name": k.name, "label": k.label, "stage": k.stage,
                    "at": [k.fr.x / BLK, k.fr.y / BLK, 0.0],
                    "yaw": life.WEST if k.fr.facing == "west" else life.EAST,
                    "clip": life.as_drawn(still(k.pose)),
                    "ball": [v / BLK for v in k.ball] if k.ball else None,
                    "spoil": k.stage if k.ball is None else k.stage - 1,     # balls on the ground (the held one not yet)
                    "cam": {"pos": cams[k.name][0], "at": cams[k.name][1]},
                    "cut": k.name != "dig_key_flick"})
    return out


# =====================================================================================================================
# Step 3, the clips (2026-12-05, the user: "Step 3"). Every trip is made on the burrow clips' tracks (a profile of the
# dug ground as it stands at that trip, the waist riding the line its height off it), as shaft_down is, from the dig's
# stance: shaft_down's own start, the root on the silk west of the hole facing east (RIM_X). Every number my pick.
# =====================================================================================================================
from model_parts import transpose  # noqa: E402
from motion_kit import ease, pulse, spline  # noqa: E402

DIG_FR = sbc.DOWN.frame                    # the dig's stance: shaft_down's start (the root at RIM_X, facing east)
LIP_Z = sbc.DOWN.pts[1][1]                 # the west lip in that frame (-18.6)
TRIPS = 13
SIDEWAYS = 8                               # from this trip on it digs the shaft's east side and the chamber (sideways)


FLAT_Z = -200.0                            # the flat spot's profile corner (stage 0)


def stance_in(prof, holds):
    """Holds (s, across) on the dig's stance's profile, as on another's: the flat spot's s counts from its far corner."""
    shift = (FLAT_Z - LIP_Z) if prof.stage == 0 else 0.0
    return {k: (h[0] + shift, h[1]) for k, h in holds.items()}


def face_x(stage):
    """The east face's x (model px about the hole's middle) on a sideways trip: the shaft's east wall (8), then the
    chamber's tunnel 4, 8, 12 game px in (9 to 11), its last 4 (12)."""
    return (4.0 + 4.0 * (stage - SIDEWAYS)) * GP


class DigProfile(sbc.Profile):
    """The ground a trip at a stage goes over, in the dig's frame: the ground west of the hole, the west wall down to the
    dug floor, the floor east to the face (the pit's or the shaft's east wall, the tunnel's end); at stage 0 the flat
    spot. Its room across: the pit, the shaft and the tunnel are all 8 game px wide."""

    def __init__(self, stage):
        fr = DIG_FR
        if stage == 0:                          # all one piece of ground (its corners far off, past any foot)
            pts = [(0.0, 30.0), (0.0, FLAT_Z), (0.0, FLAT_Z - 0.01), (0.0, FLAT_Z - 60.0)]
            normals = [(1.0, 0.0)] * 3
        else:
            d = -floor_at(stage)
            end = HALF if stage <= SIDEWAYS else face_x(stage)
            pts = [(0.0, 30.0), (0.0, LIP_Z), (-d, LIP_Z), (-d, fr.x - end)]
            normals = [(1.0, 0.0), (0.0, -1.0), (1.0, 0.0)]
        super().__init__(fr, pts, normals)
        self.stage = stage

    def nudge(self, s):
        return s if self.stage == 0 else super().nudge(s)

    def room(self, s):
        if self.stage == 0:
            return 99.0
        (y, z), _ = self.surf(s)
        wx, wy, _ = self.frame.to_world((0.0, y, z))
        if wy < -0.5 and wx >= BLK / 2.0:
            return sbc.SHAFT_ROOM
        return super().room(s)


def dig_track(prof, height=sbc.HEIGHT):
    if prof.stage == 0:                    # the flat spot: from where shaft_down's starts to past the spot
        shift = FLAT_Z - LIP_Z
        return sbc.Track(prof, shift - 40.0, shift + 80.0, lip_lift=0.0, height=height)
    return sbc.Track(prof, -40.0, prof.len[1] + prof.len[2] + 30.0, height=height)


HEAD_PARTS = ("body", "chelicera_left", "chelicera_right", "fang_left", "fang_right")


def at_sigma(mv, sg):
    """The body's pose on a move's track at sigma (still: no sway)."""
    keys = mv.keys
    mv.keys = ((0.0, sg),)
    try:
        return sbc.body_pose(mv, 0.0)[0]
    finally:
        mv.keys = keys


def forward(p):
    """The body's way ahead (its -z turned by its pitch) in the move's frame."""
    return mat_vec(euler([p["body"]["rotation"][0], 0.0, 0.0]), [0.0, 0.0, -1.0])


def in_face(stage, w):
    """Whether a burrow point is in the face a trip digs: under the floor (the trips down), in the east face (sideways)."""
    if stage < SIDEWAYS:
        return w[1] < floor_at(stage) + 0.01
    return w[0] > face_x(stage) - 0.01 and w[1] > -sbc.H


def touches(p, fr, gap, ball=None, stage=None, down=0.0):
    """Whether the head's parts (and the held ball, a model point), moved gap px on along the body's way (and down px
    straight down), touch the face (or any ground, stage None)."""
    f = forward(p)
    f = [f[0] * gap, f[1] * gap - down, f[2] * gap]
    pts = []
    for bone, corners, _ in MODEL.posed(sbc.lab_pose(p)):
        if bone in HEAD_PARTS:
            pts += sbc.sample_points(corners)
    if ball is not None:
        hw, hh = BALL_HALF
        pts += [(ball[0] + dx, ball[1] + dy, ball[2] + dz) for dx in (-hw, hw) for dy in (-hh, hh) for dz in (-hw, hw)]
    for q in pts:
        w = fr.to_world([q[i] + f[i] for i in range(3)])
        if sbc.solid(*w) and (stage is None or in_face(stage, w)):
            return True
    return False


def reach_face(mv, start, gap=0.5, ball=None):
    """The first sigma on from start where the head (or the ball held under its jaws) comes gap px from the face."""
    sg = start
    end = mv.track.sig[-1] - sbc.AHEAD
    while sg < end:
        p = at_sigma(mv, sg)
        if touches(p, mv.prof.frame, gap, jaw_point(p, BALL_AHEAD, BALL_DOWN) if ball else None, mv.prof.stage):
            return sg - 0.1
        sg += 0.1
    raise ValueError("never reaches the face")


class DigMove(sbc.Move):
    """A move on a stage's track with a pitch of its own at the end: from t0 to t1 the body's pitch goes from the
    track's to a set one (head down at the floor, or the flat spot's front tipped down) and is held there."""

    def __init__(self, prof, track, keys):
        super().__init__(prof, track, keys)
        self.hold = None                        # (t0, t1, degrees, "set" or "add")
        self.bend_hold = None                   # (t0, t1, degrees): the abdomen's bend going to this by the end

    def pitch_at(self, t):
        if not self.hold:
            return 0.0
        t0, t1, deg, how = self.hold
        u = ease(max(0.0, min(1.0, (t - t0) / (t1 - t0))))
        if how == "add":
            return deg * u
        track_pitch = sbc.body_on(self.track, self.sigma(t))[1] + self.pitch_add
        return (deg - track_pitch) * u


def _bend_to(mv, p, t):
    if mv.bend_hold:
        t0, t1, deg = mv.bend_hold
        a = p["abdomen"]["rotation"]
        a[0] += (deg - a[0]) * ease(max(0.0, min(1.0, (t - t0) / (t1 - t0))))


DigMove.body_from = _bend_to


def set_body(p, rot):
    """The body turned (pitch, yaw, roll) about the waist (the body's position keeps the waist where it is)."""
    rel = vsub(sbc.PEDICEL, sbc.BODY_PIV)
    t = mat_vec(euler(rot), rel)
    p["body"]["rotation"] = list(rot)
    p["body"]["position"] = [rel[0] - t[0], rel[1] - t[1], rel[2] - t[2]]


def nearest_sigma(track, yz, lo=None):
    """The sigma on from lo where the track comes nearest a waist's place (y, z)."""
    best, sg = None, track.sig[0] if lo is None else lo
    while sg < track.sig[-1]:
        y, z, _ = track.at(sg)
        d = math.hypot(y - yz[0], z - yz[1])
        if best is None or d < best[0]:
            best = (d, sg)
        sg += 0.1
    return best[1]


# --- how the head meets the face: the trips down the pit and the shaft (1 to 7) go head down onto the floor at a
# pitch of their own (the key poses': 55 degrees in the shallow pit to 80 in the shaft, the body tipped off the west
# wall a little), the track's own pitch turning the head along the floor before its jaws could reach it ----------------
BITE_PITCH = {1: 55.0, 2: 62.0, 3: 70.0}           # 4 to 7: 80
DIP_PITCH = 16.0                # stage 0: on the flat spot it tips its front down, its jaws onto the ground (degrees)


def bite_pitch(stage):
    return BITE_PITCH.get(stage, 80.0)


def reach_floor(mv, start, pitch, gap=0.5, ball=False):
    """The first sigma on from start where, pitched as given, the head (or the ball under its jaws) comes gap px from
    the floor."""
    sg = start
    while sg < mv.track.sig[-1] - sbc.AHEAD:
        p = at_sigma(mv, sg)
        set_body(p, [pitch, 0.0, 0.0])
        if touches(p, mv.prof.frame, 0.0, jaw_point(p, BALL_AHEAD, BALL_DOWN) if ball else None, mv.prof.stage,
                   down=gap):
            return sg - 0.1
        sg += 0.1
    raise ValueError("never reaches the floor")


_DOWNS = {}


def down_move(stage):
    """dig_down_N's move: from the dig's stance in head first to the face, as shaft_down goes (off, up to the rim, the
    head and legs I in over the lip slowly, down the west wall, onto the floor, along it). On the flat spot (stage 0) a
    few steps on and the front tipped down, its jaws onto the ground; down the pit and the shaft (1 to 7) its head held
    down at the bite's pitch till its jaws come to the floor; sideways (8 to 12) along the floor till its jaws come to
    the face."""
    if stage in _DOWNS:
        return _DOWNS[stage]
    use_stage(stage)
    prof = DigProfile(stage)
    track = dig_track(prof)
    start = track.find(lambda y, z: z <= sbc.PEDICEL[2])
    mv = DigMove(prof, track, ((0.0, start),))
    if stage == 0:
        ahead = sbc.PEDICEL[2] - fang_point(pitched(DIP_PITCH, 0.0))[2]     # its fangs ahead of its waist, tipped
        stop = track.find(lambda y, z: z <= DIG_FR.x + ahead)                # over the spot's middle
    elif stage < SIDEWAYS:
        stop = reach_floor(mv, start, bite_pitch(stage))
    else:
        stop = reach_face(mv, start)
    dist = stop - start
    to_lip = track.find(lambda y, z: z <= LIP_Z + 3.0) - start
    if stage == 0 or dist < to_lip:
        legs = [(2.5, 7.0), (dist - 5.0, sbc.PACE), (2.5, 6.0)]
    else:
        legs = [(2.5, 7.0), (to_lip - 4.5, sbc.PACE)]
        rest = dist - to_lip + 2.0
        if rest > 11.0 + 6.0:
            legs += [(11.0, 9.0), (rest - 11.0 - 4.0, sbc.PACE), (4.0, 6.0)]
        else:                                       # a shallow pit: over the lip slowly all the way
            legs += [(rest, 8.0)]
    mv.keys = sbc.timed(start, legs)
    L = mv.keys[-1][0]
    if stage == 0:
        mv.hold = (L - 0.9, L + 0.5, DIP_PITCH, "add")
        L += 0.5
        mv.keys = mv.keys + ((L, stop),)
    elif stage < SIDEWAYS:
        mv.hold = (max(0.0, L - 1.6), L, bite_pitch(stage), "set")
    mv.legs = sbc.plan_legs(mv, 0.0, L, starts=stance_in(prof, dig_stance()))
    _DOWNS[stage] = (mv, L)
    return mv, L


_STANCE = []


def dig_stance():
    """The dig's stance, where every trip starts and ends: shaft_down's own first holds (the same ground west of the
    hole at every stage)."""
    if not _STANCE:
        with at_stage(1):
            prof = DigProfile(1)
            track = dig_track(prof)
            mv = sbc.Move(prof, track, ((0.0, track.find(lambda y, z: z <= sbc.PEDICEL[2])),))
            plans = sbc.plan_legs(mv, 0.0, 0.5)
            _STANCE.append({k: plans[k].holds[0] for k in LEGS})
    return dict(_STANCE[0])


def bite_palps(stage):
    """The palps in the bite (yaw, lift, bend): forward along the floor beside the jaws, their tips curled onto it
    (the shallow pit), down beside the jaws (the deep shaft), forward onto the ground or the floor (the spot, sideways)."""
    if stage == 0:
        return (8.0, 30.0, 10.0)
    if stage <= 2:
        return (10.0, 50.0, 30.0)
    if stage < SIDEWAYS:
        return (-10.0, 0.0, -30.0)
    return (10.0, 40.0, 20.0)


def bite_weight(mv, stage, t, L):
    """How far into the bite's own touches the body is at t on its way down (0 walking, 1 at the face)."""
    if mv.hold:
        t0, t1 = mv.hold[:2]
    else:
        t0, t1 = L - 0.6, L
    return ease(max(0.0, min(1.0, (t - t0) / (t1 - t0))))


def down_touch(mv, stage, L):
    """dig_down's own touch: the palps going into the bite's as the body does."""
    bp = bite_palps(stage)

    def extra(p, t, palps):
        u = bite_weight(mv, stage, t, L)
        for side in "lr":
            palps[side] = [palps[side][i] + (bp[i] - palps[side][i]) * u for i in range(3)]
        return {}
    return extra


def make_down(stage):
    mv, L = down_move(stage)
    use_stage(stage)
    touch = down_touch(mv, stage, L)
    return build_clip(L, lambda t: sbc.pose_on(mv, t, touch), int(round(L * sbc.KEYS)), loop="hold"), L


def end_targets(mv, L):
    """Each leg's foot at a move's end (a point and normal in its frame)."""
    return {k: tuple(sbc.leg_target(mv, k, L)[:2]) for k in LEGS}


# --- the bite (dig_bite_N, a loop at the down's end) --------------------------------------------------------------------
# The jaws work into the soil one then the other (their big base segments, the fangs folded: Hembree's lab tarantulas);
# the body rocks with them and backs off a hair between bites; legs I rake the loose soil back under it, one then the
# other; the palps sweep it in to the jaws. Two bites a loop, my picks.
BITE_LEN = 1.2
BITE_JAW = 14.0                 # each jaw's stroke (degrees, down and back)
BITE_ROCK = 2.5                 # the body's roll with each bite (degrees)
BITE_SWAY = 5.0                 # the abdomen's sway (degrees, the reference's rocking abdomen)
BITE_BACK = 0.8                 # the body backs off along its way between bites (px)
RAKE = 2.6                      # legs I drag back this far (px) and come forward again lifted
BITES = (0.25, 0.85)            # the jaws' strokes peak (s): the game throws bits of the dug block's earth there


class StillMove(DigMove):
    """A move held at a sigma (the bite, the take): keys still, the end's pitch held whole."""

    def __init__(self, mv, L):
        super().__init__(mv.prof, mv.track, ((0.0, mv.sigma(L)),))
        self.q0 = mv.q0
        self.pitch_add, self.bend_add = mv.pitch_add, mv.bend_add
        if mv.hold:
            t0, t1, deg, how = mv.hold
            self.hold = (-2.0, -1.0, deg, how)
        self.sway = False
        self.bend_hold = (-2.0, -1.0, mv.bend_hold[2]) if mv.bend_hold else None


_BITE_MOVES = {}


def bite_move(stage):
    if stage not in _BITE_MOVES:
        mv, L = down_move(stage)
        bm = StillMove(mv, L)
        bm.legs = {k: sbc.HeldLeg((v[0], v[1], 0.0)) for k, v in end_targets(mv, L).items()}
        _BITE_MOVES[stage] = bm
    return _BITE_MOVES[stage]


def bite_touch(stage):
    bp = bite_palps(stage)

    def extra(p, t, palps):
        u = (t % BITE_LEN) / BITE_LEN
        jl = math.sin(math.pi * min(1.0, u / 0.5)) ** 2 if u < 0.5 else 0.0          # the left jaw's stroke
        jr = math.sin(math.pi * min(1.0, (u - 0.5) / 0.5)) ** 2 if u >= 0.5 else 0.0  # then the right's
        p["chelicera_left"]["rotation"][0] += BITE_JAW * jl
        p["chelicera_right"]["rotation"][0] += BITE_JAW * jr
        rock = jl - jr
        rot = p["body"]["rotation"]
        set_body(p, [rot[0], rot[1], rot[2] + BITE_ROCK * rock])
        p["abdomen"]["rotation"][1] += BITE_SWAY * rock
        p["abdomen"]["rotation"][0] += 2.0 * math.sin(2.0 * math.pi * u)
        back = BITE_BACK * (math.sin(2.0 * math.pi * u)) ** 2                         # off between the bites
        f = forward(p)
        r = p["root"]["position"]
        p["root"]["position"] = [r[i] - f[i] * back for i in range(3)]
        for side, sg in (("l", 1.0), ("r", -1.0)):
            sweep = jl if side == "l" else jr
            palps[side] = [bp[0] - 10.0 * sweep, bp[1] + 6.0 * sweep, bp[2] + 8.0 * sweep]
        lifts = {}
        for key, u0 in (("l1", 0.0), ("r1", 0.5)):
            v = (u - u0) % 1.0
            if v < 0.3:                          # dragged back along the ground
                lifts[key] = (0.0, RAKE * ease(v / 0.3), 0.0)
            elif v < 0.5:                        # lifted and forward again
                w = (v - 0.3) / 0.2
                lifts[key] = (2.2 * math.sin(math.pi * w), RAKE * (1.0 - ease(w)), 6.0 * math.sin(math.pi * w))
        return lifts
    return extra


def make_bite(stage):
    bm = bite_move(stage)
    use_stage(stage)
    touch = bite_touch(stage)
    return build_clip(BITE_LEN, lambda t: sbc.pose_on(bm, t, touch), int(round(BITE_LEN * sbc.KEYS)), loop=True)


# --- the haul up (dig_up_N): the take, then rear first up and out with the ball ---------------------------------------
# At the take the jaws and palps close round the loosened soil, legs I curl down round it (the reference, 21.5 to 24 s)
# and the floor (or the face) is a quarter block on; the body lifts into the carry's hold (the cricket's carry: its waist
# higher, its front up) and it backs up the way it came, rear first, at the carry's pace, onto the dig's stance.
TAKE_LEN = 0.5
CARRY_LIFT = 12.0               # the head up off the face at the take (degrees)
CURL = (3.6, 0.6, 0.8)          # legs I's tips beside the ball (out, up, back of its middle, the body's px)


def ball_local():
    """The ball's middle in the body's own coordinates: under and in front of the fang tips."""
    base = fang_point(sa._empty_pose())
    return (base[0], base[1] - BALL_DOWN, base[2] - BALL_AHEAD)


class CurlLeg:
    """Leg I curled down round the ball held under the jaws (its tip on the ball's side, the pad turned in)."""

    def __init__(self, mv, key):
        self.mv, self.s = mv, (1.0 if key[0] == "l" else -1.0)

    def at_pose(self, p):
        b = ball_local()
        tip = MODEL.world("body", (b[0] + self.s * CURL[0], b[1] + CURL[1], b[2] + CURL[2]), sbc.lab_pose(p))
        rot = p["body"]["rotation"]
        n = mat_vec(euler(rot), [-self.s, 0.0, 0.0])
        return list(tip), n, 0.0

    def target(self, t):
        return self.at_pose(sbc.body_pose(self.mv, t)[0])

    def planted(self, t):
        return False


def stays(down_prof, hold, stage):
    """Whether a foot's hold at the down's end still has ground under it once the trip's soil is out (stage on)."""
    tgt, n, _ = sbc.stance_target(down_prof, hold[0], hold[1])
    w = down_prof.frame.to_world([tgt[i] - n[i] * 1.0 for i in range(3)])
    return dug_solid(stage)(*w)


_CARRIES = {}


def carry_move(stage):
    """The haul's way, planned going down (played backwards): the carry's track at the next stage (the soil out), the
    body set as the carry holds it, to where its waist is by the down's end, its head up off the face; the legs that
    stay at the take end on the down's last holds, legs I curled round the ball throughout."""
    if stage in _CARRIES:
        return _CARRIES[stage]
    down, Ld = down_move(stage)
    # the blocks it goes back over (the soil it carries is out); trip 1's on the spot as it was dug (its legs II, planned
    # on the 4 px pit, stood in the pit's side wall; on the spot it ends 1.1 degrees of pitch and 2 of a leg's tip off
    # the flick's start, the one seam left over 0.05: 2026-12-05)
    plan_stage = stage if stage == 0 else stage + 1
    use_stage(plan_stage)
    prof = DigProfile(plan_stage)
    waist, pitch, bend, _ = sbc.carry_shape()
    track = dig_track(prof, height=waist)
    start = track.find(lambda y, z: z <= sbc.PEDICEL[2])
    mv = DigMove(prof, track, ((0.0, start),))
    mv.q0 = (sbc.HEIGHT, sbc.PEDICEL[2])            # its waist drawn where the track has it (raised off the ground)
    mv.pitch_add, mv.bend_add = pitch, bend
    p_end = sbc.body_pose(down, Ld)[0]
    r = p_end["root"]["position"]
    stop = nearest_sigma(track, (r[1] + sbc.PEDICEL[1], r[2] + sbc.PEDICEL[2]), start)
    dist = stop - start
    to_lip = track.find(lambda y, z: z <= LIP_Z + 3.0) - start
    speed = sbc.CARRY_PACE
    if stage == 0 or dist < to_lip:
        legs = [(2.5, 6.0), (dist - 5.0, speed), (2.5, 5.0)]
    else:
        legs = [(2.5, 6.0), (to_lip - 4.5, speed)]
        rest = dist - to_lip + 2.0
        if rest > 11.0 + 6.0:
            legs += [(11.0, 7.5), (rest - 11.0 - 4.0, speed), (4.0, 5.0)]
        else:
            legs += [(rest, 7.0)]
    mv.keys = sbc.timed(start, legs)
    L = mv.keys[-1][0]
    face_pitch = p_end["body"]["rotation"][0] - CARRY_LIFT
    mv.hold = (max(0.0, L - 1.6), L, face_pitch, "set")
    # at the face its abdomen where the bite had it (clear of the rim): the body's pitch and the bend summing the same
    mv.bend_hold = (max(0.0, L - 1.6), L, p_end["body"]["rotation"][0] + p_end["abdomen"]["rotation"][0] - face_pitch)
    # legs I curl round the ball; digging sideways legs II stand by the face and step back with the body as it lifts
    moving = "1" if stage < SIDEWAYS else "12"
    held = {k: h for k in LEGS if k[1] not in moving for h in [down.legs[k].holds[-1]] if stays(down.prof, h, stage + 1)}
    mv.legs = sbc.plan_legs(mv, 0.0, L, starts=stance_in(prof, dig_stance()), fixed_end=held,
                            stride=sbc.CARRY_STRIDE)
    for k, h in held.items():
        mv.legs[k].holds[-1] = h
    for k in ("l1", "r1"):
        mv.legs[k] = CurlLeg(mv, k)
    mv.held = held
    _CARRIES[stage] = (mv, L)
    return mv, L


def carry_touch(chew=0.0):
    return sbc._carry_jaws(chew)


class TakeLeg:
    """A leg going at the take from its hold at the down's end to where the carry has it (a swing; b a hold, or a
    function of t: legs I's curl round the ball as the body lifts)."""

    def __init__(self, a, b, t0, t1, lift=3.0, lands=True):
        self.a, self.b, self.t0, self.t1, self.lift, self.lands = a, b, t0, t1, lift, lands

    def target(self, t):
        u = max(0.0, min(1.0, (t - self.t0) / (self.t1 - self.t0)))
        b = self.b(t)[:2] if callable(self.b) else self.b
        if u <= 0.0:
            return self.a[0], self.a[1], 0.0
        if u >= 1.0:
            return b[0], b[1], 0.0
        return sbc.swing_point(self.a, b, u, self.lift)

    def planted(self, t):
        return self.lands and t >= self.t1    # off its hold from the take's start (that floor is dug out)


_TAKES = {}


def take_move(stage):
    """The take: held at the down's end, the body going into the carry's end (its head up off the face), legs I from
    the floor up round the ball, a leg whose floor is gone stepping to the carry's hold for it."""
    if stage not in _TAKES:
        down, Ld = down_move(stage)
        cm, Lc = carry_move(stage)
        tm = StillMove(down, Ld)
        end = sbc.body_pose(cm, Lc)[0]
        tm.end_pose = end

        def body_from(p, t, end=end):
            u = ease(max(0.0, min(1.0, t / TAKE_LEN)))
            for ch in ("position",):
                p["root"][ch] = [p["root"][ch][i] + (end["root"][ch][i] - p["root"][ch][i]) * u for i in range(3)]
            p["abdomen"]["rotation"] = [p["abdomen"]["rotation"][i] + (end["abdomen"]["rotation"][i]
                                                                      - p["abdomen"]["rotation"][i]) * u for i in range(3)]
            set_body(p, [p["body"]["rotation"][i] + (end["body"]["rotation"][i] - p["body"]["rotation"][i]) * u
                         for i in range(3)])
        tm.body_from = body_from
        a = end_targets(down, Ld)
        b = {k: tuple(sbc.leg_target(cm, k, Lc)[:2]) for k in LEGS}
        legs = {}
        for k in LEGS:
            if k[1] == "1":
                legs[k] = TakeLeg(a[k], CurlLeg(tm, k).target, 0.0, TAKE_LEN * 0.8, lift=2.0, lands=False)
            elif k in cm.held:
                legs[k] = sbc.HeldLeg((a[k][0], a[k][1], 0.0))
            else:
                legs[k] = TakeLeg(a[k], b[k], 0.0, 0.4)
        tm.legs = legs
        _TAKES[stage] = tm
    return _TAKES[stage]


_CLEARED = {}


def bite_palps_cleared(stage):
    """The bite's palps (yaw, lift, bend) as its clip draws them at its loop's end, raised clear of the soil at the face
    (clear_palp): read back from the pose, the tip's curl telling how far each was raised. The take starts from these:
    the soil they rested on is gone at the take (the next stage's blocks), and started from the bite's own asks they
    dropped up to 53 degrees in one frame (the seams check, 2026-12-05)."""
    if stage not in _CLEARED:
        with at_stage(stage):
            p = sbc.pose_on(bite_move(stage), BITE_LEN, bite_touch(stage))
        bp = bite_palps(stage)
        out = {}
        for side in "lr":
            pl = RIG["palps"][side]
            bend = -p[pl["names"][1]]["rotation"][2] / pl["s"]
            out[side] = (bp[0], bp[1] + 2.0 * (bp[2] - bend), bend)
        _CLEARED[stage] = out
    return _CLEARED[stage]


def take_touch(stage):
    """The palps and jaws closing round the soil: from the bite's to the carry's."""
    start = bite_palps_cleared(stage)
    carry = carry_touch()

    def extra(p, t, palps):
        u = ease(max(0.0, min(1.0, t / TAKE_LEN)))
        q = json.loads(json.dumps(p))
        cp = {"l": list(palps["l"]), "r": list(palps["r"])}
        carry(q, t, cp)
        for b_ in ("chelicera_left", "chelicera_right", "fang_left", "fang_right"):
            p[b_]["rotation"] = [p[b_]["rotation"][i] + (q[b_]["rotation"][i] - p[b_]["rotation"][i]) * u for i in range(3)]
        for side in "lr":
            palps[side] = [start[side][i] + (cp[side][i] - start[side][i]) * u for i in range(3)]
        return {}
    return extra


def up_pose(stage):
    """dig_up_N's pose at t: the take, then the carry's way played backwards."""
    tm = take_move(stage)
    cm, Lc = carry_move(stage)
    take, carry = take_touch(stage), carry_touch()

    def at(t):
        if t < TAKE_LEN:
            return sbc.pose_on(tm, t, take)
        return sbc.pose_on(cm, Lc - (t - TAKE_LEN), carry)
    return at, TAKE_LEN + Lc


def make_up(stage):
    at, L = up_pose(stage)
    use_stage(stage + 1)
    return build_clip(L, at, int(round(L * sbc.KEYS)), loop="hold"), L


def check_downs(stages):
    for s in stages:
        mv, L = down_move(s)
        use_stage(s)
        clip, _ = make_down(s)
        faults = sbc.check_clip(f"dig_down_{s}", clip, DIG_FR, quiet=True)
        print(f"dig_down_{s}: {L:.2f} s, {len(faults)} part-moments in the earth"
              + (" (worst " + ", ".join(f"{b} {d} at {tt}" for tt, b, d in sorted(faults, key=lambda f: -f[2])[:4]) + ")"
                 if faults else ""))
        sbc.check_feet(f"dig_down_{s}", mv, L)


# --- the toss (dig_toss_straight, _right, _left): out on the stance it turns half round with the ball, flicks it away
# with legs I and the palps (the wolf and trapdoor spiders' quick kick), and turns back to the hole ---------------------
# It flicks toward whichever of the three blocks 2 out west of the hole has the fewest balls (its doorstep kept clear):
# straight west, or to the north-west (its right, facing west) or south-west (its left). my picks.
TOSSES = {"straight": 0, "right": -1, "left": 1}       # the landing block's z (blocks) 2 west of the hole's middle
TURN_OUT = 2.0                  # the turn with the ball (s)
WIND = (2.0, 2.3)               # the front lowered, the ball drawn in
FLICK = (2.3, 2.45)             # the front thrown up, legs I and the palps kicked forward and up
RELEASE = 2.38                  # the ball let go
FLY = 0.45                      # its flight (s)
SETTLE_END = 3.0                # legs I down, the body at rest
TOSS_LEN = 5.2                  # the turn back ends it on the dig's stance
TOSS_STEPS = 4
BALL_G = 731.0                  # the ball's fall (model px a second squared: Minecraft's 0.04 blocks a tick squared)
FLICK_TIP = (4.0, 4.0, -7.0)    # legs I's tips at the kick (out, up, ahead of the fangs' middle, the body's px)


def yaw_rot(v, deg):
    return mat_vec(euler([0.0, deg, 0.0]), v)


def heading_yaw(kind):
    """The root's turn (degrees) that faces the spider from the stance at its toss's landing block (half round, the
    side ones a little less)."""
    tgt = (-2.0 * BLK, TOSS_LANDING_Y, TOSSES[kind] * BLK)
    want = sbc.to_frame(DIG_FR, tgt)
    ang = math.atan2(-want[0], -want[2])                          # from the model's way ahead (-z), as euler turns it
    best = None
    for k in range(-360, 361):
        f = yaw_rot([0.0, 0.0, -1.0], float(k))
        d = math.atan2(f[0], f[2]) - math.atan2(want[0], want[2])
        d = abs((d + math.pi) % (2 * math.pi) - math.pi)
        if 90 <= abs(k) <= 270 and k > 0 and (best is None or d < best[0]):
            best = (d, float(k))
    return best[1]


TOSS_LANDING_Y = 1.05 * GP      # where the ball's middle comes down: on the ground (its half height up)


class TurnLeg:
    """A leg stepping round the root as it turns: its holds its home place (in the frame, the root at its middle)
    turned by each angle, swings straight from one to the next lifted off the ground."""

    def __init__(self, home, angles, swings, lift=2.4, ends=None):
        self.home, self.angles, self.swings, self.lift, self.ends = home, angles, swings, lift, ends or {}

    def hold(self, i):
        if i in self.ends:
            return self.ends[i]
        return (yaw_rot(self.home[0], self.angles[i]), [0.0, 1.0, 0.0])

    def target(self, t):
        for i, (tl, td) in enumerate(self.swings):
            if t < tl:
                h = self.hold(i)
                return h[0], h[1], 0.0
            if t <= td:
                return sbc.swing_point(self.hold(i), self.hold(i + 1), (t - tl) / (td - tl), self.lift)
        h = self.hold(len(self.swings))
        return h[0], h[1], 0.0

    def planted(self, t):
        return not any(tl < t < td for tl, td in self.swings)


def turn_steps(t0, t1, a0, a1, yaw_of, key):
    """A leg's swings and hold angles turning from a0 to a1 between t0 and t1: TOSS_STEPS steps in the walk's
    alternating fours, each hold where the body will be a little on."""
    off = 0.08 + 0.8 * sa.TETRA_PHASE[key]
    span = t1 - t0 - 0.3
    angles, swings = [a0], []
    for i in range(TOSS_STEPS):
        tl = t0 + 0.1 + (i + off) / TOSS_STEPS * span
        td = min(tl + 0.28, t1 - 0.05)
        angles.append(a1 if i == TOSS_STEPS - 1 else yaw_of(min(t1, td + 0.3)))
        swings.append((tl, td))
    return angles, swings


_TOSS = {}


def toss_parts(kind):
    """The toss's turn, its legs and its start and end bodies."""
    if kind in _TOSS:
        return _TOSS[kind]
    cm, _ = carry_move(1)
    start = sbc.body_pose(cm, 0.0)[0]
    psi = heading_yaw(kind)

    def yaw(t):
        if t <= TURN_OUT:
            return psi * ease(max(0.0, min(1.0, (t - 0.1) / (TURN_OUT - 0.2))))
        if t <= SETTLE_END:
            return psi
        return psi * (1.0 - ease(max(0.0, min(1.0, (t - SETTLE_END - 0.1) / (TOSS_LEN - SETTLE_END - 0.3)))))

    use_stage(1)
    prof = DigProfile(1)
    homes = {k: sbc.stance_target(prof, *dig_stance()[k])[:2] for k in LEGS}
    legs = {}
    for k in LEGS:
        a_out, s_out = ([], []) if k[1] == "1" else turn_steps(0.0, TURN_OUT, 0.0, psi, yaw, k)
        a_back, s_back = turn_steps(SETTLE_END, TOSS_LEN, psi, 0.0, yaw, k)
        if k[1] == "1":
            legs[k] = (a_back, s_back)
        else:
            legs[k] = (a_out + a_back[1:], s_out + s_back)
    _TOSS[kind] = (start, psi, yaw, homes, legs)
    return _TOSS[kind]


def toss_body(kind, t):
    """The root, body and abdomen at t: the carry's hold through the turn, the wind-up and the kick, then down to rest
    as legs I come down, at rest through the turn back."""
    start, psi, yaw, _, _ = toss_parts(kind)
    pitch0, bend0 = start["body"]["rotation"][0], start["abdomen"]["rotation"][0]
    wind = ease(max(0.0, min(1.0, (t - WIND[0]) / (WIND[1] - WIND[0]))))
    kick = math.sin(math.pi * max(0.0, min(1.0, (t - FLICK[0]) / (FLICK[1] - FLICK[0] + 0.25))))
    rest = ease(max(0.0, min(1.0, (t - FLICK[1]) / (SETTLE_END - FLICK[1]))))
    end = sbc.body_pose(down_move(1)[0], 0.0)[0]        # the trip down's first body (the lip lifts its front a hair)
    pitch = (pitch0 + 10.0 * wind - 20.0 * kick) * (1.0 - rest) + end["body"]["rotation"][0] * rest
    bend = bend0 * (1.0 - rest) + end["abdomen"]["rotation"][0] * rest + 6.0 * kick
    p = sa._empty_pose()
    r0, r1 = start["root"]["position"], end["root"]["position"]
    p["root"]["position"] = [r0[i] + (r1[i] - r0[i]) * rest for i in range(3)]
    p["root"]["rotation"] = [0.0, yaw(t), 0.0]
    going = 0.0
    for a, b in ((0.1, TURN_OUT - 0.1), (SETTLE_END + 0.1, TOSS_LEN - 0.2)):
        if a < t < b:
            going = math.sin(math.pi * (t - a) / (b - a))
    w = math.sin(2.0 * math.pi * 1.6 * t)
    set_body(p, [pitch, 1.5 * w * going, 1.2 * w * going])
    p["abdomen"]["rotation"] = [bend, -4.0 * going, -1.0 * w * going]
    return p, w, going


def toss_ball(kind, p, t):
    """The ball's middle (the frame's px) held under the jaws to the release, then flying to its block."""
    if t <= RELEASE:
        return list(MODEL.world("body", ball_local(), sbc.lab_pose(p)))
    p0, v = toss_flight(kind)
    u = min(t, RELEASE + FLY) - RELEASE
    return [p0[0] + v[0] * u, p0[1] + v[1] * u - 0.5 * BALL_G * u * u, p0[2] + v[2] * u]


_FLIGHTS = {}


def toss_flight(kind):
    """Where the ball is let go (the frame's px) and its speed, to come down on its block's middle in FLY s."""
    if kind not in _FLIGHTS:
        p = toss_pose(kind)(RELEASE)
        p0 = list(MODEL.world("body", ball_local(), sbc.lab_pose(p)))
        tgt = sbc.to_frame(DIG_FR, (-2.0 * BLK, TOSS_LANDING_Y, TOSSES[kind] * BLK))
        v = [(tgt[i] - p0[i]) / FLY for i in range(3)]
        v[1] += 0.5 * BALL_G * FLY
        _FLIGHTS[kind] = (p0, v)
    return _FLIGHTS[kind]


def toss_pose(kind):
    """dig_toss_<kind>'s pose at t."""
    start, psi, yaw, homes, legs = toss_parts(kind)
    carry = carry_touch()
    shape = Shape(DIG_FR)
    use_stage(1)

    def at(t):
        p, w, going = toss_body(kind, t)
        wind = ease(max(0.0, min(1.0, (t - WIND[0]) / (WIND[1] - WIND[0]))))
        kick = ease(max(0.0, min(1.0, (t - FLICK[0]) / (FLICK[1] - FLICK[0]))))
        rest = ease(max(0.0, min(1.0, (t - FLICK[1]) / (SETTLE_END - FLICK[1]))))
        # the jaws and palps: the carry's hold, thrown open and up at the kick, then at rest
        cp = {"l": [0.0, 0.0, 0.0], "r": [0.0, 0.0, 0.0]}
        q = sa._empty_pose()
        carry(q, t, cp)
        open_ = kick * (1.0 - rest)
        for b_ in ("chelicera_left", "chelicera_right", "fang_left", "fang_right"):
            held = q[b_]["rotation"]
            thrown = [-12.0, 0.0, 0.0] if b_.startswith("chel") else [-6.0, 0.0, 0.0]
            at_rest = [-2.0, 0.0, 0.0] if b_.startswith("chel") else [0.0, 0.0, 0.0]
            mid = [held[i] + (thrown[i] - held[i]) * kick for i in range(3)]
            p[b_]["rotation"] = [mid[i] + (at_rest[i] - mid[i]) * rest for i in range(3)]
        p["spinneret_left"]["rotation"] = [2.0, 2.5 * w * going, 0.0]
        p["spinneret_right"]["rotation"] = [2.0, -2.5 * w * going, 0.0]
        for side in "lr":
            held = list(sbc.CARRY_PALP)
            thrown = [-8.0, 34.0, -16.0]
            mid = [held[i] + (thrown[i] - held[i]) * kick for i in range(3)]
            walk = [3.0 + (4.0 if side == "l" else -4.0) * w * going, 14.0 + (6.0 if side == "l" else -6.0) * w * going,
                    -8.0]
            sbc.clear_palp(p, shape, side, *[mid[i] + (walk[i] - mid[i]) * rest for i in range(3)])
        for k in LEGS:
            if k[1] == "1" and t < FLICK[1]:
                curl = CurlLeg(None, k).at_pose(p)
                b = ball_local()
                tip_l = (b[0] + (1.0 if k[0] == "l" else -1.0) * FLICK_TIP[0], b[1] + BALL_DOWN + FLICK_TIP[1],
                         b[2] + BALL_AHEAD + FLICK_TIP[2])
                tip = MODEL.world("body", tip_l, sbc.lab_pose(p))
                n = mat_vec(euler(p["body"]["rotation"]), [0.0, 0.0, 1.0])
                f = ease(max(0.0, min(1.0, (t - WIND[1]) / (FLICK[1] - WIND[1]))))
                tgt = [curl[0][i] + (tip[i] - curl[0][i]) * f for i in range(3)]
                n = [curl[1][i] + (n[i] - curl[1][i]) * f for i in range(3)]
                sa._solve_leg_ik_climb(p, k, tgt, normal_w=tuple(n), a3_bias=0.0)
                continue
            angles, swings = legs[k]
            if k[1] == "1":
                # from the kick down onto the ground ahead (its home turned the toss's way), then the turn back
                kick_end = toss_pose_cache(kind, k)
                tl = TurnLeg(homes[k], angles, [(FLICK[1], SETTLE_END - 0.1)] + swings, ends={0: kick_end})
                tl.angles = [None] + angles
                tgt, n, a3 = tl.target(t)
            else:
                tgt, n, a3 = TurnLeg(homes[k], angles, swings).target(t)
            sa._solve_leg_ik_climb(p, k, tgt, normal_w=tuple(n), a3_bias=a3)
        return p
    return at


_KICK_END = {}


def toss_pose_cache(kind, k):
    """Leg I's tip at the kick's end (where it comes down from)."""
    if (kind, k) not in _KICK_END:
        p = toss_pose(kind)(FLICK[1] - 1e-4)
        xf = MODEL.transforms(sbc.lab_pose(p))
        _KICK_END[(kind, k)] = (list(sbc.foot_tip(p, k, xf)), list(mat_vec(euler(p["body"]["rotation"]), [0.0, 0.0, 1.0])))
    return _KICK_END[(kind, k)]


def make_toss(kind):
    toss_pose(kind)
    use_stage(1)
    return build_clip(TOSS_LEN, toss_pose(kind), int(round(TOSS_LEN * sbc.KEYS)), loop="hold")


# --- the pluck (dig_pluck): at the spot, before its first bite, it pulls the grass tuft out by its base -------------
# The plan had it before dig_down_0; played after it (at the spot, from the bite's pose) it needs no walk there and back
# (my pick). The tuft breaks at the "pluck" mark with its own bits and sound.
PLUCK_LEN = 1.6
PLUCK_AT = 0.7


def pluck_touch():
    bite = bite_touch(0)

    def extra(p, t, palps):
        grip = pulse(t, 0.05, 0.3, 0.6, 0.45)                 # the jaws open onto the tuft and close on it
        yank = pulse(t, 0.5, 0.2, 0.15, 0.6)                  # pulled up and back
        shake = math.sin(2.0 * math.pi * 6.0 * t) * pulse(t, 0.75, 0.1, 0.2, 0.3)
        for s_ in ("left", "right"):
            p[f"chelicera_{s_}"]["rotation"][0] += -10.0 * grip + 8.0 * yank
            p[f"fang_{s_}"]["rotation"][0] += -16.0 * grip * (1.0 - yank)
        rot = p["body"]["rotation"]
        set_body(p, [rot[0] - 10.0 * yank, rot[1] + 3.0 * shake, rot[2] + 2.0 * shake])
        p["abdomen"]["rotation"][0] += 6.0 * yank
        f = forward(p)
        r = p["root"]["position"]
        p["root"]["position"] = [r[i] - f[i] * 2.5 * yank for i in range(3)]
        bp = bite_palps(0)
        for side in "lr":
            palps[side] = [bp[0] - 6.0 * grip, bp[1] + 10.0 * yank, bp[2] + 10.0 * grip]
        return {}
    return extra


def make_pluck():
    bm = bite_move(0)
    use_stage(0)
    touch = pluck_touch()
    return build_clip(PLUCK_LEN, lambda t: sbc.pose_on(bm, t, touch), int(round(PLUCK_LEN * sbc.KEYS)), loop="hold")


# --- the lining (line_mouth): once the chamber is hollowed, back down head first to the shaft's foot and slowly up
# rear first, its spinnerets brushing the walls; the lining appears as they pass the mouth (the "lined" mark) -----------
LINED = 13                       # the stage it lines at (the chamber hollowed)
LINE_SLOW = 0.7                  # the way up at this share of the way down's pace
LINE_PAUSE = 0.5
_LINE = []


def line_move():
    if not _LINE:
        use_stage(LINED)
        prof = DigProfile(LINED)
        track = dig_track(prof)
        start = track.find(lambda y, z: z <= sbc.PEDICEL[2])
        mv = DigMove(prof, track, ((0.0, start),))
        sg = start                               # down the shaft till its jaws come to the floor's level (80 degrees)
        while True:
            p = at_sigma(mv, sg)
            set_body(p, [80.0, 0.0, 0.0])
            lowest = min(DIG_FR.to_world(c)[1] for bone, corners, _ in MODEL.posed(sbc.lab_pose(p))
                         if bone in HEAD_PARTS for c in corners)
            if lowest < -sbc.H + 1.0:
                break
            sg += 0.1
        stop = sg - 0.1
        to_lip = track.find(lambda y, z: z <= LIP_Z + 3.0) - start
        rest = stop - start - to_lip + 2.0
        mv.keys = sbc.timed(start, [(2.5, 7.0), (to_lip - 4.5, sbc.PACE), (11.0, 9.0), (rest - 15.0, sbc.PACE),
                                    (4.0, 6.0)])
        L = mv.keys[-1][0]
        mv.hold = (max(0.0, L - 1.6), L, 80.0, "set")
        mv.legs = sbc.plan_legs(mv, 0.0, L, starts=stance_in(prof, dig_stance()))
        _LINE.append((mv, L))
    return _LINE[0]


def line_pose():
    mv, Ld = line_move()
    up = Ld / LINE_SLOW
    L = Ld + LINE_PAUSE + up

    def brush(p, t, palps):
        k = pulse(t, Ld + LINE_PAUSE, 0.4, up - 0.8, 0.4)
        w = math.sin(2.0 * math.pi * 2.2 * t)
        p["spinneret_left"]["rotation"] = [2.0 + 10.0 * k, 12.0 * w * k, 0.0]
        p["spinneret_right"]["rotation"] = [2.0 + 10.0 * k, -12.0 * w * k, 0.0]
        p["abdomen"]["rotation"][1] += 6.0 * w * k
        p["abdomen"]["rotation"][0] += 4.0 * k
        return {}

    palps = down_touch(mv, 7, Ld)              # the palps down beside the jaws at the bottom, as the deep bite's

    def at(t):
        if t <= Ld:
            return sbc.pose_on(mv, t, palps)
        if t <= Ld + LINE_PAUSE:
            return sbc.pose_on(mv, Ld, palps)
        tt = max(0.0, Ld - (t - Ld - LINE_PAUSE) * LINE_SLOW)

        def both(p, t_, pa):
            palps(p, tt, pa)
            return brush(p, t, pa)
        return sbc.pose_on(mv, tt, both)
    return at, L


def spinneret_point(p, fr=DIG_FR):
    """The spinnerets' tips' middle in the burrow."""
    lp = sbc.lab_pose(p)
    tips = []
    for bone, corners, _ in MODEL.posed(lp):
        if bone in ("spinneret_left", "spinneret_right"):
            piv = MODEL.world(bone, tuple(MODEL.by[bone].get("pivot", (0.0, 0.0, 0.0))), lp)
            tips.append(max(corners, key=lambda c: math.dist(c, piv)))
    m = [sum(c[j] for c in tips) / len(tips) for j in range(3)]
    return fr.to_world(m)


def lined_at():
    """When the spinnerets come up past the mouth's middle on the way up (the lining's mark)."""
    at, L = line_pose()
    mv, Ld = line_move()
    t = Ld + LINE_PAUSE
    while t < L:
        if spinneret_point(at(t))[1] > -BLK / 2.0:
            return round(t, 2)
        t += 0.05
    return round(L, 2)


def make_line():
    at, L = line_pose()
    use_stage(LINED)
    return build_clip(L, at, int(round(L * sbc.KEYS)), loop="hold"), L


# --- the threads (lay_threads): out on the stance it turns to face along the ring, walks once round the hole slowly,
# its abdomen dipping as its spinnerets pass each of the 8 blocks round the mouth, and turns back to the hole ------------
RING_START = -DIG_FR.x           # the stance's way from the hole's middle (30 px)
RING_R = 38.0                    # the root's circle round it (its inner feet 20 px out, clear of the mouth)
RING_PACE = 9.0                  # slowly (px a second; the walk's 14)
RING_TURN = 1.4                  # each quarter turn on the spot (s)
NEIGHBOURS = [(-1, 0), (-1, -1), (0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1)]   # (x, z) blocks, round its way


def ring_path():
    """(position (x, z) in the frame, yaw) at t: a quarter turn on the spot to face north along the ring, once round
    the hole's middle (at the frame's z -30), easing out from the stance's 30 px to RING_R and back in (its inner feet
    clear of the mouth), a quarter turn back to the hole."""
    walk = 2.0 * math.pi * RING_R / RING_PACE
    L = RING_TURN + walk + RING_TURN

    def ring(u):
        phi = -2.0 * math.pi * (u * u * (3.0 - 2.0 * u) * 0.15 + u * 0.85)    # eased in and out a little
        out = ease(min(1.0, u / 0.12)) - ease(max(0.0, (u - 0.88) / 0.12))
        r = RING_START + (RING_R - RING_START) * out
        return phi, (r * math.sin(phi), -RING_START + r * math.cos(phi))

    def at(t):
        if t <= RING_TURN:
            return (0.0, 0.0), 90.0 * ease(t / RING_TURN)
        if t <= RING_TURN + walk:
            u = (t - RING_TURN) / walk
            phi, pos = ring(u)
            a, b = ring(max(0.0, u - 0.002))[1], ring(min(1.0, u + 0.002))[1]
            yaw = math.degrees(math.atan2(-(b[0] - a[0]), -(b[1] - a[1])))
            base = 90.0 - math.degrees(phi)
            yaw += 360.0 * round((base - yaw) / 360.0)
            return pos, yaw
        u = (t - RING_TURN - walk) / RING_TURN
        return (0.0, 0.0), 450.0 - 90.0 * ease(min(1.0, u))
    return at, L


def ring_legs(path, L, homes):
    """Each leg's steps along a flat path (its holds its home place turned and carried with the body, where the body
    will be a little on), the walk's alternating fours, stepped by how far the body goes and turns."""
    n_s = 600
    times = [L * i / n_s for i in range(n_s + 1)]
    m = [0.0]
    for a, b in zip(times, times[1:]):
        (pa, ya), (pb, yb) = path(a), path(b)
        m.append(m[-1] + math.dist(pa, pb) + abs(yb - ya) * math.pi / 180.0 * 12.0)

    def t_of(mm):
        for i in range(1, len(m)):
            if m[i] >= mm:
                f = (mm - m[i - 1]) / ((m[i] - m[i - 1]) or 1.0)
                return times[i - 1] + (times[i] - times[i - 1]) * f
        return L

    def place(home, t):
        (x, z), yaw = path(t)
        q = yaw_rot(home, yaw)
        return [q[0] + x, q[1], q[2] + z]

    total = m[-1]
    n = max(1, int(math.ceil(total / sbc.STRIDE)))
    dm = total / n
    legs = {}
    for k in LEGS:
        off = 0.08 + 0.8 * sa.TETRA_PHASE[k]
        holds = [(place(homes[k], 0.0), [0.0, 1.0, 0.0])]
        swings = []
        for i in range(n):
            tl = t_of((i + off) * dm)
            td = min(max(t_of((i + off + sbc.SWING_SHARE) * dm), tl + 0.15), tl + 0.45, L - 0.02)
            aim = L if i == n - 1 else t_of(min(total, (i + off + 0.88) * dm))
            holds.append((place(homes[k], aim), [0.0, 1.0, 0.0]))
            swings.append((tl, td, 2.6))
        legs[k] = sbc.FreeLeg(holds, swings)
    return legs


_RING = []


def ring_parts():
    if not _RING:
        path, L = ring_path()
        use_stage(1)
        prof = DigProfile(1)
        homes = {k: sbc.stance_target(prof, *dig_stance()[k])[0] for k in LEGS}
        legs = ring_legs(path, L, homes)
        _RING.append((path, L, legs))
    return _RING[0]


THREAD_DIP = -22.0               # the abdomen dipped onto the ground as its spinnerets pass a block (degrees)
THREAD_DAB = -10.0               # the spinnerets bent down at the dip: their tips 0.2 px over the ground, a dab
# (2026-12-05, found as the silk was drawn: the dip was +14 and +8, which lifted the spinnerets 3 px at each block)


def ring_pose(dips=None):
    path, L, legs = ring_parts()
    end = sbc.body_pose(down_move(1)[0], 0.0)[0]
    shape = Shape(DIG_FR)

    def at(t):
        (x, z), yaw = path(t)
        p = sa._empty_pose()
        r = end["root"]["position"]
        p["root"]["position"] = [r[0] + x, r[1], r[2] + z]
        p["root"]["rotation"] = [0.0, yaw, 0.0]
        going = min(1.0, (math.dist(path(t + 0.05)[0], path(t - 0.05)[0]) / 0.9
                          + abs(path(t + 0.05)[1] - path(t - 0.05)[1]) / 9.0)) if 0.05 < t < L - 0.05 else 0.0
        w = math.sin(2.0 * math.pi * 1.6 * t)
        dip = sum(pulse(t, td - 0.25, 0.2, 0.15, 0.25) for td in (dips or []))
        set_body(p, [end["body"]["rotation"][0], 1.2 * w * going, 1.4 * w * going])
        p["abdomen"]["rotation"] = [end["abdomen"]["rotation"][0] + THREAD_DIP * dip, -1.6 * w * going,
                                    -0.8 * w * going]
        p["spinneret_left"]["rotation"] = [2.0 + THREAD_DAB * dip, 2.5 * w * going, 0.0]
        p["spinneret_right"]["rotation"] = [2.0 + THREAD_DAB * dip, -2.5 * w * going, 0.0]
        p["chelicera_left"]["rotation"] = [-2.0, 0.0, 0.0]
        p["chelicera_right"]["rotation"] = [-2.0, 0.0, 0.0]
        for side, sg in (("l", 1.0), ("r", -1.0)):
            sbc.clear_palp(p, shape, side, 3.0 + sg * 4.0 * w * going, 14.0 + sg * 6.0 * w * going, -8.0)
        for k in LEGS:
            tgt, n, a3 = legs[k].target(t)
            sa._solve_leg_ik_climb(p, k, tgt, normal_w=tuple(n), a3_bias=a3)
        return p
    return at, L


_THREADS = []


def thread_marks():
    """When the spinnerets pass each block round the mouth (its middle's way from the hole's middle), going round."""
    if not _THREADS:
        at, L = ring_pose()
        marks = []
        want = [math.atan2(dz, dx) for dx, dz in NEIGHBOURS]
        prev = None
        t = RING_TURN
        i = 0
        while t < L - RING_TURN and i < len(want):
            sp = spinneret_point(at(t))
            a = math.atan2(sp[2], sp[0])
            if prev is not None:
                d0 = (prev - want[i] + math.pi) % (2 * math.pi) - math.pi
                d1 = (a - want[i] + math.pi) % (2 * math.pi) - math.pi
                if d0 * d1 <= 0 and abs(d0 - d1) < math.pi:
                    marks.append((round(t, 2), NEIGHBOURS[i]))
                    i += 1
            prev = a
            t += 0.05
        _THREADS.append(marks)
    return _THREADS[0]


def make_threads():
    at, L = ring_pose([t for t, _ in thread_marks()])
    use_stage(1)
    return build_clip(L, at, int(round(L * sbc.KEYS)), loop="hold"), L


# --- the silk drawn out (2026-12-05, the user: "add the silk strands for me to judge them in the artifact and make 3
# variants"): where each spinneret's silk sticks as it lines the mouth and lays the threads, for the page's three looks
# (fine threads, silk bands, spun out) and later the game's. A beat is a dab of the spinnerets: on the walk round the
# hole each dip (both tips touch the ground); on the way up the shaft each sweep's outermost point of a tip. The shaft is
# 23 px across and the sweeps 3 px, so the tips never reach its walls: their silk is drawn out to the wall beside each
# tip, and out of the shaft to the ground under it. Every number is my pick.
SILK_REACH = 14.0                # how far a tip's silk reaches to stick (px)
SILK_OFF = 0.15                  # the silk's points this far off the face they stick to (px)
SPUN_REACH = 34.0                # how far a flicked strand flies at most (px)
SPUN_FAN = 3                     # strands flicked out of each tip at a beat
SPUN_FLY = 0.18                  # a flicked strand's flight (s)
SPUN_HOLD = 0.7                  # held to its tip after landing, then let go to lie on the earth (s)


def spinneret_tips(p, fr=DIG_FR):
    """{"l": (tip, pivot), "r": (tip, pivot)}: each spinneret's tip (its corner farthest from its pivot) and pivot."""
    lp = sbc.lab_pose(p)
    out = {}
    for bone, corners, _ in MODEL.posed(lp):
        if bone in ("spinneret_left", "spinneret_right"):
            piv = MODEL.world(bone, tuple(MODEL.by[bone].get("pivot", (0.0, 0.0, 0.0))), lp)
            out[bone[10]] = (fr.to_world(max(corners, key=lambda c: math.dist(c, piv))), fr.to_world(piv))
    return out


def ray_hit(solid, q, d, reach, step=0.1):
    """Where a ray from q along d (a unit vector) first meets the earth within reach: (the point SILK_OFF off the face,
    the face's way out), else None."""
    if solid(*q):
        return None
    prev, s = list(q), step
    while s <= reach + 1e-9:
        h = [q[i] + d[i] * s for i in range(3)]
        if solid(*h):
            a, b = prev, h
            for _ in range(10):                  # the face between the last point in the air and the first in the earth
                m = [(a[i] + b[i]) / 2.0 for i in range(3)]
                a, b = (a, m) if solid(*m) else (m, b)
            n = [0, 0, 0]
            for ax in range(3):
                test = list(a)
                test[ax] = b[ax] + (b[ax] - a[ax]) * 4.0
                if solid(*test):
                    n[ax] = -1 if d[ax] > 0 else 1
                    break
            if not any(n):
                ax = max(range(3), key=lambda i: abs(d[i]))
                n[ax] = -1 if d[ax] > 0 else 1
            return [a[i] + n[i] * SILK_OFF for i in range(3)], n
        prev, s = h, s + step
    return None


DOWN_RAY = (0.0, -1.0, 0.0)


def stick(solid, tip, out=None, reach=SILK_REACH):
    """Where a tip's silk sticks: the wall beside it (out: the horizontal way out from the abdomen's middle on its side),
    else the earth under it."""
    return (ray_hit(solid, tip, out, reach) if out else None) or ray_hit(solid, tip, DOWN_RAY, reach)


def side_ways(tips):
    """Each tip's horizontal way out from the abdomen's middle (from the spinnerets' pivots) and the way back along
    the body (horizontal, square to it)."""
    (_, pl), (_, pr) = tips["l"], tips["r"]
    ax = [pl[0] - pr[0], 0.0, pl[2] - pr[2]]
    n = math.hypot(ax[0], ax[2]) or 1.0
    ax = [ax[0] / n, 0.0, ax[2] / n]
    return {"l": ax, "r": [-ax[0], 0.0, -ax[2]]}


def turned(base, aside, a_deg, pitch_deg):
    """base turned a_deg toward aside (both horizontal, square), then pitched pitch_deg (down when negative)."""
    a, pt = math.radians(a_deg), math.radians(pitch_deg)
    h = [math.cos(a) * base[i] + math.sin(a) * aside[i] for i in range(3)]
    n = math.hypot(h[0], h[2]) or 1.0
    return [math.cos(pt) * h[0] / n, math.sin(pt), math.cos(pt) * h[2] / n]


def seg_clear(solid, a, b, step=0.3):
    n = max(1, int(math.dist(a, b) / step))
    return not any(solid(*[a[i] + (b[i] - a[i]) * k / n for i in range(3)]) for k in range(1, n))


def silk_of(at, beats, window, solid, lateral, seed):
    """The silk's data for one clip: at(t) its pose, beats [(t, "l"/"r")], window (when the silk is drawn out),
    lateral whether a tip's silk goes to the wall beside it (the shaft) or the earth under it (the ring)."""
    import random
    rnd = random.Random(seed)
    page = lambda q: [round(v / BLK, 4) for v in q]                 # noqa: E731
    rows = {"l": [], "r": []}
    shots = []
    last = {"l": None, "r": None}
    for t, k in beats + [(window[1], "l"), (window[1], "r")]:
        tips = spinneret_tips(at(t))
        ways = side_ways(tips)
        tip, piv = tips[k]
        got = stick(solid, tip, ways[k] if lateral else None)
        if got:
            q, n = got
            clear = bool(last[k] and seg_clear(solid, last[k], q))
            rows[k].append([round(t, 3)] + page(q) + n + [1 if clear else 0])
            last[k] = q
        if t >= window[1]:
            continue
        # the spun-out look: a fan of strands flicked out of the tip, each where it lands and where its root lies when
        # let go (the earth beside or under the tip then)
        back = [tip[0] - piv[0], 0.0, tip[2] - piv[2]]
        nb = math.hypot(back[0], back[2]) or 1.0
        back = [back[0] / nb, 0.0, back[2] / nb]
        out = ways[k]
        later = spinneret_tips(at(min(window[1], t + SPUN_FLY + SPUN_HOLD)))
        drop = stick(solid, later[k][0], side_ways(later)[k] if lateral else None)
        for i in range(SPUN_FAN):
            u = i / (SPUN_FAN - 1) if SPUN_FAN > 1 else 0.5
            if lateral:              # out to the wall beside it, spread along the wall
                along = [-out[2], 0.0, out[0]]
                d = turned(out, along, 56.0 * (u - 0.5) + rnd.uniform(-6.0, 6.0), rnd.uniform(-22.0, 8.0))
            else:                    # back and out to its side, down onto the ground
                d = turned(back, out, 15.0 + 60.0 * u + rnd.uniform(-8.0, 8.0), -rnd.uniform(9.0, 20.0))
            land = ray_hit(solid, tip, d, SPUN_REACH)
            if land:
                shots.append([round(t, 3), k, page(land[0]), land[1], page(drop[0]) if drop else None])
    return {"window": [round(window[0], 3), round(window[1], 3)], "beats": rows, "shots": shots,
            "fly": SPUN_FLY, "hold": SPUN_HOLD}


def line_silk():
    """The lining's silk: a beat at each sweep's outermost point of each tip, while the spinnerets sweep."""
    at, L = line_pose()
    mv, Ld = line_move()
    w0, w1 = Ld + LINE_PAUSE + 0.2, L - 0.2               # the sweep more than half on (line_pose's brush)
    ts = [w0 + 0.02 * i for i in range(int((w1 - w0) / 0.02) + 1)]
    offs = {"l": [], "r": []}
    for t in ts:
        tips = spinneret_tips(at(t))
        ways = side_ways(tips)
        mid = [(tips["l"][1][i] + tips["r"][1][i]) / 2.0 for i in range(3)]
        for k in "lr":
            offs[k].append(sum((tips[k][0][i] - mid[i]) * ways[k][i] for i in (0, 2)))
    beats = []
    W = 10                                                  # a sweep's top: the most out within 0.2 s each way
    for k in "lr":
        o = offs[k]
        beats += [(ts[i], k) for i in range(W, len(o) - W) if o[i] >= max(o[i - W:i + W + 1])
                  and o[i] > max(o[i - W:i])]
    beats.sort()
    return silk_of(at, beats, (w0, w1), dug_solid(LINED), True, "line_mouth")


def ring_silk():
    """The threads' silk: a beat at each dip's lowest (both tips touch the ground), drawn out till the walk ends."""
    marks = [t for t, _ in thread_marks()]
    at, L = ring_pose(marks)
    beats = []
    for td in marks:
        low = min((min(q[0][1] for q in spinneret_tips(at(td + 0.01 * i)).values()), td + 0.01 * i)
                  for i in range(-30, 31))
        beats += [(low[1], "l"), (low[1], "r")]
    end = L - RING_TURN                                     # the walk round done, before the quarter turn back
    return silk_of(at, beats, (beats[0][0], end), dug_solid(LINED), False, "lay_threads")


def silk_data():
    return {"line_mouth": line_silk(), "lay_threads": ring_silk()}


def report_silk(silk):
    for name, s in silk.items():
        b = s["beats"]
        gaps = [r[2] for k in "lr" for r in b[k]]
        print(f"{name}: drawn out {s['window'][0]:.2f} to {s['window'][1]:.2f} s; sticks {len(b['l'])} left, "
              f"{len(b['r'])} right ({sum(r[7] for k in 'lr' for r in b[k])} joined clear); "
              f"{len(s['shots'])} strands flicked ({sum(1 for x in s['shots'] if x[4] is None)} let go with no earth "
              f"under them); lowest stick {min(gaps):.3f}, highest {max(gaps):.3f} blocks")


def pose_gap(a, b):
    """The biggest difference between two poses: the parts' turns (degrees) and the root's place (px)."""
    deg = max(abs(a[k]["rotation"][i] - b[k]["rotation"][i]) for k in a if k != "root" for i in range(3)
              if "rotation" in a[k] and "rotation" in b[k])
    px = max(abs(a[k]["position"][i] - b[k]["position"][i]) for k in ("root", "body") for i in range(3))
    yaw = abs(a["root"]["rotation"][1] - b["root"]["rotation"][1])
    return deg, px, yaw


def check_toss(kind, stage=8):
    """A toss against the ground (the mouth dug through): parts in the earth, each planted foot on the ground, the
    ball clear till it lands, its joins to the haul before and the trip down after."""
    use_stage(stage)
    clip = make_toss(kind)
    name = f"dig_toss_{kind}"
    faults = sbc.check_clip(name, clip, DIG_FR, quiet=True)
    at = toss_pose(kind)
    _, psi, yaw, homes, legs = toss_parts(kind)
    worst_ball = (0.0, None)
    t = 0.0
    while t <= RELEASE + FLY - 0.05:
        p = at(t)
        bd = ball_depth(DIG_FR.to_world(toss_ball(kind, p, t)))
        if bd > worst_ball[0]:
            worst_ball = (bd, round(t, 2))
        t += 0.05
    up_end = up_pose(1)[0](up_pose(1)[1])
    down0 = sbc.pose_on(down_move(1)[0], 0.0, down_touch(down_move(1)[0], 1, down_move(1)[1]))
    g0 = pose_gap(at(0.0), up_end)
    g1 = pose_gap(at(TOSS_LEN), down0)
    print(f"{name} (turned {psi:.0f} degrees, {TOSS_LEN} s): {len(faults)} part-moments in the earth"
          + (" (worst " + ", ".join(f"{b} {d} at {tt}" for tt, b, d in sorted(faults, key=lambda f: -f[2])[:4]) + ")"
             if faults else "")
          + f"; the ball {worst_ball[0]:.2f} px in the earth at most" + (f" at {worst_ball[1]} s" if worst_ball[1] else "")
          + f"; joins: from the haul {g0[0]:.2f} deg {g0[1]:.2f} px, into the trip down {g1[0]:.2f} deg {g1[1]:.2f} px "
            f"{g1[2]:.2f} deg turned")
    return len(faults) + (worst_ball[0] > 0.3) + (max(g0[:2]) > 0.05) + (max(g1[:2]) > 0.05)


def feet_on_ground(name, clip, stage, mv_of, every=0.05):
    """Each planted foot's pad against the ground at the clip's stage: how far it stands off it (a foot left in the air
    when the floor it stood on was dug)."""
    c = lab.Clip(name, clip)
    worst = (0.0, None, None)
    t = 0.0
    while t <= c.length + 1e-6:
        mv, tt = mv_of(t)
        if mv is not None:
            for key in LEGS:
                if not sbc.leg_planted(mv, key, tt):
                    continue
                tgt, n, _ = sbc.leg_target(mv, key, tt)
                d = 0.0
                while d < 6.0 and not sbc.solid(*mv.prof.frame.to_world([tgt[j] - n[j] * (sbc.OFF_N + d)
                                                                             for j in range(3)])):
                    d += 0.2
                if d > worst[0]:
                    worst = (d, key, round(t, 2))
        t += every
    return worst


def check_clip_at(name, clip, stage, mv_of=None):
    """A clip against its stage's blocks: parts in the earth, and (given its moves) planted feet off the ground."""
    use_stage(stage)
    faults = sbc.check_clip(name, clip, DIG_FR, quiet=True)
    line = f"{name} (stage {stage}, {clip['animation_length']:.2f} s): {len(faults)} part-moments in the earth" + (
        " (worst " + ", ".join(f"{b} {d} at {tt}" for tt, b, d in sorted(faults, key=lambda f: -f[2])[:4]) + ")"
        if faults else "")
    off = None
    if mv_of:
        off = feet_on_ground(name, clip, stage, mv_of)
        line += f"; planted feet off the ground at most {off[0]:.1f} px" + (f" ({off[1]} at {off[2]} s)" if off[1] else "")
    print(line)
    return len(faults) + (1 if off and off[0] > 0.6 else 0)


def check_trip(stage, keep=None):
    """A trip's three clips against their stages (keep: a dict the made clips are put in, by name)."""
    bad = 0
    keep = {} if keep is None else keep
    down, Ld = down_move(stage)
    clip, _ = make_down(stage)
    keep[f"dig_down_{stage}"] = clip
    bad += check_clip_at(f"dig_down_{stage}", clip, stage, lambda t: (down, t))
    bm = bite_move(stage)
    clip = make_bite(stage)
    keep[f"dig_bite_{stage}"] = clip
    bad += check_clip_at(f"dig_bite_{stage}", clip, stage, lambda t: (bm, t))
    tm = take_move(stage)
    cm, Lc = carry_move(stage)
    clip, L = make_up(stage)
    keep[f"dig_up_{stage}"] = clip
    bad += check_clip_at(f"dig_up_{stage}", clip, stage + 1,
                         lambda t: (tm, t) if t < TAKE_LEN else (cm, Lc - (t - TAKE_LEN)))
    return bad


class LegsOnly:
    """Free legs as a move for the feet checks (their targets in the dig's frame)."""

    def __init__(self, legs):
        self.legs, self.prof = legs, Shape(DIG_FR)


def check_ends():
    """The pluck, the lining and the threads, each against its stage."""
    bad = 0
    bm = bite_move(0)
    bad += check_clip_at("dig_pluck", make_pluck(), 0, lambda t: (bm, t))
    mv, Ld = line_move()
    clip, L = make_line()
    bad += check_clip_at("line_mouth", clip, LINED,
                         lambda t: (mv, t) if t <= Ld else (mv, Ld) if t <= Ld + LINE_PAUSE
                         else (mv, max(0.0, Ld - (t - Ld - LINE_PAUSE) * LINE_SLOW)))
    print(f"  the lining's mark at {lined_at()} s")
    _, _, legs = ring_parts()
    clip, L = make_threads()
    bad += check_clip_at("lay_threads", clip, 14, lambda t: (LegsOnly(legs), t))
    marks = thread_marks()
    print(f"  {len(marks)} thread marks: " + ", ".join(f"{t} s {b}" for t, b in marks))
    bad += len(marks) != 8
    return bad



# --- the whole dig, baked: every clip in the burrow frame (as the game will hold them), the ball's path, the marks -----
BAKED = ROOT / "build/spider_dig/clips.json"
TOSS_ORDER = ("straight", "right", "left")      # ball 1 to the middle block, 2 to its right, 3 to its left, and round


def bites_of(trip):
    """How many times the bite loop plays before the haul (two bites a loop): twice in the mouth's loose topsoil, three
    times below where the earth is packed (my pick)."""
    return 2 if trip < 4 else 3


def to_page(q, fr=DIG_FR):
    """A point in a frame's px as the page's blocks (x east, z south, the ground's top at 0, the hole's middle at 0)."""
    return [round(v / BLK, 4) for v in fr.to_world(q)]


def ball_rows(where, t0, t1, every=0.05):
    """[t, x, y, z] rows (s, the page's blocks) of the ball's middle from where(t) (the frame's px)."""
    rows, t = [], t0
    while t <= t1 + 1e-6:
        rows.append([round(t - t0, 3)] + to_page(where(t)))
        t += every
    return rows


def held_ball(p):
    return list(MODEL.world("body", ball_local(), sbc.lab_pose(p)))


def game_clip(clip, fr=DIG_FR):
    """The clip as the game will hold it: in the burrow frame (sbc.in_burrow_frame), its place note dropped (the page)."""
    c = sbc.in_burrow_frame(clip, fr)
    c.pop("timeline", None)
    return c


def bake_trip(trip):
    """One trip's clips (dig_down_N, dig_bite_N, dig_up_N) made and checked, in the burrow frame, the ball's path
    through the haul."""
    made = {}
    bad = check_trip(trip, made)
    at, Lu = up_pose(trip)
    use_stage(trip + 1)
    return {"clips": {k: game_clip(c) for k, c in made.items()}, "bad": bad,
            "balls": {f"dig_up_{trip}": ball_rows(lambda t: held_ball(at(t)), 0.0, Lu)}}


def bake_tosses():
    out = {"clips": {}, "balls": {}, "marks": {}, "bad": 0}
    for kind in TOSSES:
        name = f"dig_toss_{kind}"
        out["bad"] += check_toss(kind)
        out["clips"][name] = game_clip(make_toss(kind))
        at = toss_pose(kind)
        out["balls"][name] = ball_rows(lambda t: toss_ball(kind, at(t), t), 0.0, RELEASE + FLY)
        out["marks"][name] = [[RELEASE, "flick"], [round(RELEASE + FLY, 2), "land", TOSSES[kind]]]
    return out


def bake_ends():
    out = {"clips": {"dig_pluck": game_clip(make_pluck())}, "marks": {"dig_pluck": [[PLUCK_AT, "pluck"]]}}
    out["bad"] = check_ends()
    clip, _ = make_line()
    out["clips"]["line_mouth"] = game_clip(clip)
    out["marks"]["line_mouth"] = [[lined_at(), "lined"]]
    clip, _ = make_threads()
    out["clips"]["lay_threads"] = game_clip(clip)
    out["marks"]["lay_threads"] = [[t, "thread", b[0], b[1]] for t, b in thread_marks()]
    out["silk"] = silk_data()
    report_silk(out["silk"])
    return out


def _bake_job(job):
    import io
    from contextlib import redirect_stdout
    buf = io.StringIO()
    with redirect_stdout(buf):
        out = bake_tosses() if job == "tosses" else bake_ends() if job == "ends" else bake_trip(job)
    out["report"] = buf.getvalue()
    return out


def bake(jobs=6):
    """Every dig clip built once (in parallel), written to build/spider_dig/clips.json for the page and the checks."""
    import multiprocessing
    work = ["tosses", "ends"] + sorted(range(TRIPS), key=lambda n: -n)     # the long deep trips first
    with multiprocessing.Pool(jobs) as pool:
        parts = pool.map(_bake_job, work, chunksize=1)
    out = {"clips": {}, "balls": {}, "marks": {}, "silk": {}}
    bad = 0
    for part in sorted(parts, key=lambda p_: min(p_["clips"])):
        for k in out:
            out[k].update(part.get(k, {}))
        bad += part["bad"]
    for job, part in sorted(zip(work, parts), key=lambda jp: (isinstance(jp[0], str), str(jp[0]).zfill(3))):
        print(part["report"], end="")
    print("the checks: " + ("all clear" if not bad else f"{bad} faults"))
    for trip in range(TRIPS):
        out["marks"][f"dig_bite_{trip}"] = [[t, "bite"] for t in BITES]
        out["marks"][f"dig_up_{trip}"] = [[0.0, "take"]]
    BAKED.parent.mkdir(parents=True, exist_ok=True)
    BAKED.write_text(json.dumps(out, separators=(",", ":")), encoding="utf-8")
    print(f"baked {len(out['clips'])} clips into {BAKED.relative_to(ROOT)} ({BAKED.stat().st_size // 1024} KB)")
    return out


def baked():
    return json.loads(BAKED.read_text(encoding="utf-8"))


HOME_CLIPS = ("shaft_down", "turn_round", "shaft_up", "mouth_sit")       # the burrow's own clips, home at the end
BURROW_FR = sbc.Frame(0.0, 0.0, "west")            # the burrow frame the game holds every clip in


def dig_order():
    """The whole dig's clips in the order they play: (clip, trip or None, times played)."""
    out = []
    for trip in range(TRIPS):
        out.append((f"dig_down_{trip}", trip, 1))
        if trip == 0:
            out.append(("dig_pluck", 0, 1))
        out += [(f"dig_bite_{trip}", trip, bites_of(trip)), (f"dig_up_{trip}", trip, 1),
                (f"dig_toss_{TOSS_ORDER[trip % 3]}", trip, 1)]
    return out + [("line_mouth", None, 1), ("lay_threads", None, 1)] + [(n, None, 1) for n in HOME_CLIPS]


def stage_of(name):
    """The blocks a clip plays against (the trips' own; a toss on the ground at the most earth, the pit 4 px deep)."""
    if name.startswith("dig_toss") or name == "dig_pluck":
        return 1 if name.startswith("dig_toss") else 0
    if name == "line_mouth":
        return LINED
    if name == "lay_threads":
        return 14
    n = int(name.rsplit("_", 1)[1])
    return n + 1 if name.startswith("dig_up") else n


def all_clips():
    clips = dict(baked()["clips"])
    game = json.loads(sbc.GAME_FILE.read_text(encoding="utf-8"))["animations"]
    for n in HOME_CLIPS:
        clips[n] = game[n]
    return clips


def clip_pose(clip, t):
    return {b: {ch: sbc.sample(frames, t) for ch, frames in chans.items()} for b, chans in clip["bones"].items()}


def seam_gap(a, b):
    """The biggest difference between two clip poses (degrees, px), a bone with no channel standing at rest."""
    deg = px = 0.0
    for bone in set(a) | set(b):
        for ch in ("rotation", "position"):
            va = a.get(bone, {}).get(ch, [0.0, 0.0, 0.0])
            vb = b.get(bone, {}).get(ch, [0.0, 0.0, 0.0])
            d = max(abs(va[i] - vb[i]) for i in range(3))
            if bone == "root" and ch == "rotation":          # a whole turn on is the same heading
                d = max(abs((va[i] - vb[i] + 180.0) % 360.0 - 180.0) for i in range(3))
            if ch == "rotation":
                deg = max(deg, d)
            else:
                px = max(px, d)
    return deg, px


def check_seams():
    """Every join of the whole dig: each clip's last pose against the next one's first, and each bite loop's end
    against its start (played again)."""
    clips = all_clips()
    order = dig_order()
    bad = 0
    worst = (0.0, 0.0, None)
    for (a, _, ra), (b, _, _) in zip(order, order[1:]):
        ca, cb = clips[a], clips[b]
        d = seam_gap(clip_pose(ca, ca["animation_length"]), clip_pose(cb, 0.0))
        if max(d) > 0.05:
            print(f"  {a} -> {b}: {d[0]:.2f} deg, {d[1]:.2f} px")
            bad += 1
        if max(d) > max(worst[:2]):
            worst = (d[0], d[1], f"{a} -> {b}")
    loops = 0
    for name, _, reps in order:
        if reps > 1:
            c = clips[name]
            d = seam_gap(clip_pose(c, c["animation_length"]), clip_pose(c, 0.0))
            if max(d) > 0.05:
                print(f"  {name} looped: {d[0]:.2f} deg, {d[1]:.2f} px")
                bad += 1
            loops += 1
    print(f"{len(order) - 1} joins and {loops} bite loops: {bad} over 0.05 (the worst join {worst[0]:.2f} deg "
          f"{worst[1]:.2f} px, {worst[2]})")
    return bad


SIZES = (0.75, 1.1)


def size_faults(name, clip, stage, ss, every=0.05):
    """A clip drawn at size ss (scaled about its root, as the game draws a smaller or bigger spider) against its stage:
    the parts in the earth."""
    use_stage(stage)
    c = lab.Clip(name, clip)
    faults = []
    t = 0.0
    while t <= c.length + 1e-6:
        lp = c.pose(t)
        root = lp["root"][1] if "root" in lp else (0.0, 0.0, 0.0)
        worst = {}
        for i, (bone, corners, _) in enumerate(MODEL.posed(lp)):
            allow = sbc.HAIR_DEPTH if sbc.PARTS[i] == "hair_leg" else 0.5
            sc = [[root[j] + ss * (q[j] - root[j]) for j in range(3)] for q in corners]
            for q in sbc.sample_points(sc):
                d = sbc.depth_in(BURROW_FR.to_world(q))
                if d > allow and d > worst.get(bone, 0.0):
                    worst[bone] = d
        faults += [(round(t, 2), b, round(d, 2)) for b, d in worst.items()]
        t += every
    return faults


def _size_job(job):
    name, ss = job
    clip = all_clips()[name] if name in HOME_CLIPS else baked()["clips"][name]
    return name, ss, size_faults(name, clip, stage_of(name), ss)


def check_sizes(jobs=8):
    """Every dig clip at sizes 0.75 and 1.1 against its stage's blocks (the parts in the earth), in parallel."""
    import multiprocessing
    names = [n for n, _, _ in dig_order() if n not in HOME_CLIPS]
    names = sorted(set(names), key=names.index)
    work = [(n, ss) for n in names for ss in SIZES]
    with multiprocessing.Pool(jobs) as pool:
        res = pool.map(_size_job, work, chunksize=1)
    bad = 0
    for name, ss, faults in res:
        if faults:
            bad += len(faults)
            top = sorted(faults, key=lambda f: -f[2])[:3]
            print(f"  {name} at {ss}: {len(faults)} part-moments in the earth (worst "
                  + ", ".join(f"{b} {d} at {t}" for t, b, d in top) + ")")
    print(f"{len(names)} clips at sizes {SIZES}: " + ("all clear" if not bad else f"{bad} part-moments in the earth"))
    return bad


def measure_size():
    """The spider's clip file with the dig's clips in it (each with its place note, as the game's burrow clips carry
    one): its size as written, all keys and thinned (keys GeckoLib draws within 0.1 degree and 0.02 px dropped)."""
    import spider_dig_preview as page
    text = sbc.GAME_FILE.read_text(encoding="utf-8")
    game = json.loads(text)
    base = len(json.dumps(game, indent=1).encode())
    clips = baked()["clips"]

    def noted(c):
        c = json.loads(json.dumps(c))
        c["timeline"] = {"0": sbc.place_note(c)}
        return c
    full = {k: noted(c) for k, c in clips.items()}
    slim = {k: noted(page.thin(c)) for k, c in clips.items()}
    rows = []
    for label, add in (("all keys", full), ("thinned", slim)):
        g = json.loads(text)
        g["animations"].update(add)
        size = len(json.dumps(g, indent=1).encode())
        rows.append((label, size))
        keys = sum(len(f) for c in add.values() for ch in c["bones"].values() for f in ch.values())
        print(f"{label}: {len(add)} dig clips, {keys} keys; the file {base / 2**20:.1f} MB -> {size / 2**20:.1f} MB "
              f"(+{(size - base) / 2**20:.1f} MB)")
    return rows

# --- the game's copy (the plan's step 4 part B, 2026-12-05) --------------------------------------------------------
# The baked clips (already in the burrow frame, as the game holds the burrow's) go into the spider's clip file thinned
# (keys GeckoLib draws within a quarter degree and 0.05 px dropped: nothing a player could see at the spider's size, my
# pick), each with its place note and its marks, the file written without its indenting spaces (model_parts.dump_json).
# A mark's point is in the burrow frame (model px: x to the spider's left, y up, z back from the hole's middle at the
# ground), the frame its place note and the den's world() use: a point of a baked clip as posed is in that frame already.
DIG_CLIPS = tuple(f"dig_{w}_{n}" for n in range(TRIPS) for w in ("down", "bite", "up")) \
    + tuple(f"dig_toss_{k}" for k in TOSS_ORDER) + ("dig_pluck", "line_mouth", "lay_threads")
GAME_DEG, GAME_PX = 0.25, 0.05


def posed(clip, t):
    """A baked clip's lab pose at t (seconds), as the checks pose the game's clips."""
    return lab.Clip("dig", clip).pose(t)


def fangs_at(clip, t):
    """The fang tips' middle at t (the burrow frame, model px at size 1)."""
    lp = posed(clip, t)
    tips = []
    for bone, corners, _ in MODEL.posed(lp):
        if bone in ("fang_left", "fang_right"):
            piv = MODEL.world(bone, tuple(MODEL.by[bone].get("pivot", (0.0, 0.0, 0.0))), lp)
            tips.append(max(corners, key=lambda c: math.dist(c, piv)))
    return [sum(c[j] for c in tips) / len(tips) for j in range(3)]


def ball_at(clip, t):
    """The held ball's middle at t (the burrow frame), where the game draws it: the body bone's ball_local."""
    return list(MODEL.world("body", ball_local(), posed(clip, t)))


def spinnerets_at(clip, t):
    lp = posed(clip, t)
    tips = []
    for bone, corners, _ in MODEL.posed(lp):
        if bone in ("spinneret_left", "spinneret_right"):
            piv = MODEL.world(bone, tuple(MODEL.by[bone].get("pivot", (0.0, 0.0, 0.0))), lp)
            tips.append(max(corners, key=lambda c: math.dist(c, piv)))
    return [sum(c[j] for c in tips) / len(tips) for j in range(3)]


def world_of(q):
    """A burrow frame point in the page's blocks (the baked ball rows' frame)."""
    return [v / BLK for v in BURROW_FR.to_world(q)]


def game_marks(bake):
    """Every dig clip's marks: {clip: [(seconds, name, (x, y, z))]}, and the self-checks of their frame against the
    baked page data (the ball rows, the threads' blocks): the worst gaps, in blocks."""
    clips, balls, marks = bake["clips"], bake["balls"], bake["marks"]
    out, worst = {}, {"ball": 0.0, "thread": 0.0}
    for trip in range(TRIPS):
        bite = clips[f"dig_bite_{trip}"]
        out[f"dig_bite_{trip}"] = [(t, f"bite_{i + 1}", fangs_at(bite, t)) for i, t in enumerate(BITES)]
        up = clips[f"dig_up_{trip}"]
        q = ball_at(up, 0.0)
        out[f"dig_up_{trip}"] = [(0.0, "take", q)]
        row = balls[f"dig_up_{trip}"][0]
        worst["ball"] = max(worst["ball"], math.dist(world_of(q), row[1:4]))
    for kind in TOSS_ORDER:
        name = f"dig_toss_{kind}"
        c = clips[name]
        q = ball_at(c, RELEASE)
        land = [-TOSSES[kind] * BLK, TOSS_LANDING_Y, -2.0 * BLK]   # the page's (-2, y, z) blocks in the burrow frame
        out[name] = [(RELEASE, "flick", q), (round(RELEASE + FLY, 2), "land", land)]
        held = [r for r in balls[name] if r[0] <= RELEASE][-1]       # its last baked place still held (not across the let go)
        target = [-2.0, TOSS_LANDING_Y / BLK, float(TOSSES[kind])]   # toss_flight's own (the page's blocks)
        worst["ball"] = max(worst["ball"], math.dist(world_of(ball_at(c, held[0])), held[1:4]),
                            math.dist(world_of(land), target))
    out["dig_pluck"] = [(PLUCK_AT, "pluck", fangs_at(clips["dig_pluck"], PLUCK_AT))]
    lined = marks["line_mouth"][0][0]
    out["line_mouth"] = [(lined, "lined", spinnerets_at(clips["line_mouth"], lined))]
    threads = []
    for i, (t, _, bx, bz) in enumerate(marks["lay_threads"]):
        block = [-bz * BLK, 0.0, bx * BLK]                         # the block's middle at the ground (the burrow frame)
        threads.append((t, f"thread_{i + 1}", block))
        sp = world_of(spinnerets_at(clips["lay_threads"], t))
        worst["thread"] = max(worst["thread"], math.hypot(sp[0] - bx, sp[2] - bz))
    out["lay_threads"] = threads
    return out, worst


def root_unwrapped(clip):
    """The clip with its root's turns written without their wraps past 180 degrees (each key moved by whole turns to
    the nearest of the key before it): the bake writes each frame's yaw from -180 to 180, which the page, drawing whole
    frames, never shows, but the game draws straight lines between keys (and its place note is sampled from them), so a
    wrap is a whole turn of the spider between two frames (lay_threads at 8.4 and 20.95 s, found by clip_check
    2026-12-05). Only the root: the game draws it from the place note, never blended into the next clip, so its ends
    need not match anything; a leg's ends must stay as written for the hand-ons between clips."""
    out = dict(clip)
    out["bones"] = dict(clip["bones"])
    root = dict(clip["bones"].get("root", {}))
    turns = root.get("rotation")
    if isinstance(turns, dict):
        ks = sorted(turns, key=float)
        fixed, prev = {}, None
        for k in ks:
            v = list(turns[k])
            if prev is not None:
                v = [v[j] + 360.0 * round((prev[j] - v[j]) / 360.0) for j in range(3)]
            fixed[k] = [round(x, 3) for x in v]
            prev = v
        root["rotation"] = fixed
        out["bones"]["root"] = root
    return out


def game_clip_of(name, clip, marks):
    """The baked clip as the game file holds it: thinned, the bite loops looping, its place note and its marks."""
    import spider_dig_preview as page
    c = page.thin(root_unwrapped(clip), GAME_DEG, GAME_PX)
    c["loop"] = True if name.startswith("dig_bite_") else "hold_on_last_frame"
    timeline = {"0": sbc.place_note(c)}
    for t, mark, q in marks.get(name, ()):
        key = sbc.key_time(max(t, 0.0001))                        # (a mark at 0 beside the place note: a hair after it)
        assert key not in timeline, (name, key)
        timeline[key] = f"mark {mark} {q[0]:.3f} {q[1]:.3f} {q[2]:.3f}"
    c["timeline"] = timeline
    return c


def game():
    """Writes the dig's 45 clips into the spider's clip file (the others kept as they are, the whole file without its
    indenting spaces) and the held ball into its holds file (from the last bake: run bake first)."""
    from model_parts import dump_json
    bake = baked()
    marks, worst = game_marks(bake)
    print(f"the marks' frame against the page: the ball within {worst['ball'] * 16:.2f} game px of its baked path, "
          f"the spinnerets within {worst['thread']:.2f} blocks of each thread's block's middle")
    if worst["ball"] > 0.02 or worst["thread"] > 0.75:
        raise SystemExit("the marks' frame does not match the page's: nothing written")
    text = sbc.GAME_FILE.read_text(encoding="utf-8")
    before = len(text.encode())
    game_file = json.loads(text)
    keys = 0
    for name in DIG_CLIPS:
        c = game_clip_of(name, bake["clips"][name], marks)
        keys += sum(len(f) for ch in c["bones"].values() for f in ch.values())
        game_file["animations"][name] = c
    dump_json(sbc.GAME_FILE, game_file)
    after = sbc.GAME_FILE.stat().st_size
    print(f"wrote {len(DIG_CLIPS)} dig clips ({keys} keys) into {sbc.GAME_FILE.relative_to(ROOT)}: "
          f"{before / 2**20:.1f} MB -> {after / 2**20:.1f} MB")
    holds = json.loads(sbc.HOLDS_FILE.read_text(encoding="utf-8"))
    holds["ball"] = {"about": "The ball of soil held in its jaws as it digs (tools/spider_dig_clips.py game): its middle "
                              "in the body bone's frame, geo frame, model px at size 1.",
                     "at": [round(v, 4) for v in ball_local()]}
    with open(sbc.HOLDS_FILE, "w", encoding="utf-8", newline="\n") as f:
        json.dump(holds, f, indent=1)
        f.write("\n")
    print(f"the held ball into {sbc.HOLDS_FILE.relative_to(ROOT)}")
    # the spider's duet table is fingerprinted on its whole clip file (the build's checkDuetTables): refreshed with it
    import subprocess
    subprocess.run([sys.executable, str(ROOT / "tools" / "duets.py"), "write", "king_baboon_spider"], check=True)


if __name__ == "__main__":
    what = sys.argv[1] if len(sys.argv) > 1 else "check"
    if what == "game":
        game()
        sys.exit(0)
    if what == "trips":
        bad = sum(check_trip(int(a)) for a in (sys.argv[2:] or range(TRIPS)))
        print("all clear" if not bad else f"{bad} faults")
        sys.exit(0)
    if what == "ends":
        bad = check_ends()
        print("all clear" if not bad else f"{bad} faults")
        sys.exit(0)
    if what == "tosses":
        bad = sum(check_toss(k) for k in (sys.argv[2:] or TOSSES))
        print("all clear" if not bad else f"{bad} faults")
        sys.exit(0)
    if what == "downs":
        check_downs([int(a) for a in sys.argv[2:]] or range(TRIPS))
        sys.exit(0)
    if what == "size":
        measure_size()
        sys.exit(0)
    if what == "seams":
        sys.exit(1 if check_seams() else 0)
    if what == "sizes":
        sys.exit(1 if check_sizes(int(sys.argv[2]) if len(sys.argv) > 2 else 8) else 0)
    if what == "silk":                      # the silk alone; "silk write" puts it into the baked file (the clips as baked)
        silk = silk_data()
        report_silk(silk)
        if sys.argv[2:3] == ["write"]:
            out = baked()
            out["silk"] = silk
            BAKED.write_text(json.dumps(out, separators=(",", ":")), encoding="utf-8")
            print(f"the silk written into {BAKED.relative_to(ROOT)}")
        sys.exit(0)
    if what == "bake":
        bake(int(sys.argv[2]) if len(sys.argv) > 2 else 6)
        sys.exit(0)
    if what == "check":
        sys.exit(1 if check() else 0)
    elif what == "page":
        import spider_dig_preview
        spider_dig_preview.main()
