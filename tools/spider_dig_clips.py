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


if __name__ == "__main__":
    what = sys.argv[1] if len(sys.argv) > 1 else "check"
    if what == "check":
        sys.exit(1 if check() else 0)
    elif what == "page":
        import spider_dig_preview
        spider_dig_preview.main()
