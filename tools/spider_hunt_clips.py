"""The king baboon spider's hunting clips: feeling for prey, its quick pivots and its creep (the hunt plan's part B,
docs/plans/spider-hunt.md; 2026-12-04, the user: "start the hunt step"). Made on Neon's leg solver
(king_baboon_spider_anims.py), in the spider's own model frame (forward -z, its left +x, model px).

    python tools/spider_hunt_clips.py game     the clips into the game's clip file and their checks into its body plan
    python tools/spider_hunt_clips.py probe    each clip's feet: lowest, highest, the most a planted foot moves a tick

What a player sees (every number my pick; animals are fun first, inspired by the real thing):
  sense              stopped at a plant patch, feeling for prey (a loop, 2.4 s): it stands a little taller, its front
                     legs held up off the ground and forward, now and then one tapping down, its palps tapping the
                     ground in turn. Real tarantulas hunt by touch: footsteps through the ground and the air on the hairs
                     of their raised front legs.
  sense_turn_left    a quick jerky pivot toward what it felt: 30 degrees in 7 ticks, the front legs held up, the other
  sense_turn_right   six stepping round in two threes; its heading carried by the clip's "arc" note (the game turns the
                     spider by it tick by tick, so its planted feet hold still in the world as its body turns over them)
  creep              the stalk's last 2.5 blocks (a loop, 1.6 s): low and slow, one leg at a time from the back to the
                     front of each side, the front legs lifting high and feeling ahead before they set down, 5.5 model
                     px a second (0.12 blocks a second at its size; the insects' alarm takes no notice under 0.2,
                     PreyInsect.SEEN_MOVING). The game freezes it mid-step when its prey moves (its clip's clock held).
All three start and end in their join pose (sense: its first frame; the pivots: sense's first frame at both ends; the
creep: its feet on the walk's rest spots at its first frame), so the game's 4-tick blends meet the clips where they
stand.
"""
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))

import king_baboon_spider_anims as sa  # noqa: E402
from model_parts import clip as build_clip, dump_json  # noqa: E402
from motion_kit import ease, pulse, stage_to_world, world_to_stage  # noqa: E402

RIG = sa.RIG
LEGS = sa.LEG_KEYS
GAME_FILE = ROOT / "savanna/src/main/resources/assets/antcolonies/animations/entity/king_baboon_spider.animation.json"
PLAN_FILE = ROOT / "savanna/src/main/resources/assets/antcolonies/body_plans/king_baboon_spider.json"
HUNT_CLIPS = ("sense", "sense_turn_left", "sense_turn_right", "creep")

SENSE_LEN = 2.4                # its loop (s)
SENSE_RISE = 0.5               # how much taller it stands (px)
SENSE_PITCH = -3.0             # its front up (degrees about x; minus raises the front)
FRONT_UP = (0.0, 3.2, -2.2)    # where legs I's feet are held against their rest spots (px)
TAPS = {"l1": 0.30, "r1": 0.72}    # when each front foot taps down (share of the loop)
PALP_TAPS = {"l": (0.08, 0.52), "r": (0.30, 0.80)}

TURN_LEN = 0.35                # a pivot (s): 7 ticks
TURN = 30.0                    # degrees
TURN_SPAN = (0.02, 0.30)       # the heading turns between these (s)
TURN_STEPS = {"a": ("r2", "l3", "r4"), "b": ("l2", "r3", "l4")}
TURN_SWING = {"a": (0.00, 0.17), "b": (0.15, 0.33)}   # each three's feet off and down again (s)
TURN_LIFT = 2.2                # how high a stepping foot lifts (px)
TURN_LEAD = 5.0                # the forebody snaps this far ahead into the turn, then settles (degrees)

CREEP_LEN = 1.6                # one stride (s)
CREEP_SPEED = 5.5              # model px a second (0.12 blocks a second at size 1)
CREEP_DUTY = 0.875             # one leg off the ground at a time
CREEP_PHASE = {"l4": 0.000, "l3": 0.125, "l2": 0.250, "l1": 0.375,
               "r4": 0.500, "r3": 0.625, "r2": 0.750, "r1": 0.875}
CREEP_LOW = -1.0               # the body lowered (px)
CREEP_PITCH = 1.5              # its front down a little (degrees)
CREEP_LIFT = {"1": 3.6, "2": 1.8, "3": 1.6, "4": 1.4}   # how high each pair lifts (px): the front legs feel ahead


def _foot0(key):
    return RIG["legs"][key]["foot0"]


def _sense_body(p, u):
    w1 = math.sin(u * 2.0 * math.pi)
    p["body"]["position"] = [0.0, SENSE_RISE + 0.10 * w1, 0.0]
    p["body"]["rotation"] = [SENSE_PITCH - 0.5 * w1, 0.0, 0.0]
    p["abdomen"]["rotation"] = [1.2 * w1, 0.0, 0.0]
    p["spinneret_left"]["rotation"] = [1.5 * w1, 2.5, 0.0]
    p["spinneret_right"]["rotation"] = [1.5 * w1, -2.5, 0.0]


def _front_held(key, u, taps=True):
    """A front foot's spot in the sense: held up and forward, a slow quiver, tapping down once a loop."""
    f0 = _foot0(key)
    side = 0.0 if key == "l1" else 0.5
    quiver = 0.35 * math.sin((u + side) * 6.0 * math.pi)
    tap = pulse(u, TAPS[key] - 0.06, 0.06, 0.04, 0.08) if taps else 0.0
    up = (FRONT_UP[1] + quiver) * (1.0 - tap)
    return [f0[0] + FRONT_UP[0], up, f0[2] + FRONT_UP[2] - 0.8 * tap]


def _sense_palps(p, u):
    for side, (a, b) in PALP_TAPS.items():
        tap = max(pulse(u, a, 0.06, 0.05, 0.07), pulse(u, b, 0.06, 0.05, 0.07))
        sa._set_palp_fk(p, side, 3.0, 4.0 + 10.0 * (1.0 - tap) - 6.0 * tap, -4.0 - 6.0 * tap)


def sense_pose(t):
    u = (t % SENSE_LEN) / SENSE_LEN
    p = sa._empty_pose()
    _sense_body(p, u)
    _sense_palps(p, u)
    for key in LEGS:
        if key in ("l1", "r1"):
            sa._solve_leg_ik(p, key, _front_held(key, u), a3_bias=-6.0)
        else:
            sa._solve_leg_ik(p, key, _foot0(key))
    p["chelicera_left"]["rotation"] = [-1.5, 0.0, 0.0]
    p["chelicera_right"]["rotation"] = [-1.5, 0.0, 0.0]
    return p


def heading(t, sign):
    """The pivot's heading at t (degrees, + left)."""
    a, b = TURN_SPAN
    return sign * TURN * ease(min(1.0, max(0.0, (t - a) / (b - a))))


def turn_pose(t, sign):
    """A pivot (sign +1 left, -1 right): sense's first frame at both ends, the body turning over the planted feet."""
    psi = heading(t, sign)
    p = sa._empty_pose()
    _sense_body(p, 0.0)
    lead = TURN_LEAD * math.sin(math.pi * min(1.0, max(0.0, t / TURN_LEN))) ** 2
    p["body"]["rotation"][1] = -sign * lead          # a bone's own y turn for a left turn is negative
    _sense_palps(p, 0.0)
    for key in ("l1", "r1"):
        sa._solve_leg_ik(p, key, _front_held(key, 0.0, taps=False), a3_bias=-6.0)
    for three, keys in TURN_STEPS.items():
        a, b = TURN_SWING[three]
        sw = min(1.0, max(0.0, (t - a) / (b - a)))
        for key in keys:
            w0 = _foot0(key)                                       # in the world: where it stood (start frame)
            w1 = stage_to_world((0.0, 0.0), sign * TURN, w0)       # where it stands once turned
            w = [x + (y - x) * ease(sw) for x, y in zip(w0, w1)]
            w[1] = TURN_LIFT * math.sin(math.pi * sw) ** 1.2 if 0.0 < sw < 1.0 else 0.0
            q = world_to_stage((0.0, 0.0), psi, w)
            sa._solve_leg_ik(p, key, [q[0], w[1], q[2]], a3_bias=5.0 * math.sin(math.pi * sw))
    p["chelicera_left"]["rotation"] = [-1.5, 0.0, 0.0]
    p["chelicera_right"]["rotation"] = [-1.5, 0.0, 0.0]
    return p


def arc_note(sign):
    rows = [f"{k / 20:.4f} 0.000 0.000 {heading(k / 20, sign):.3f}" for k in range(round(TURN_LEN * 20) + 1)]
    return "arc root " + " ".join(rows)


def creep_pose(t):
    u = (t % CREEP_LEN) / CREEP_LEN
    stroke = CREEP_SPEED * CREEP_LEN * CREEP_DUTY
    w1 = math.sin(u * 2.0 * math.pi)
    w4 = math.sin(u * 8.0 * math.pi)
    p = sa._empty_pose()
    p["body"]["position"] = [0.12 * w1, CREEP_LOW + 0.06 * w4, 0.0]
    p["body"]["rotation"] = [CREEP_PITCH + 0.3 * w4, 0.8 * math.cos(u * 2.0 * math.pi), 0.0]
    p["abdomen"]["rotation"] = [-1.5 + 0.6 * w1, -1.0 * math.cos(u * 2.0 * math.pi), 0.0]
    p["spinneret_left"]["rotation"] = [1.0 * w1, 2.0, 0.0]
    p["spinneret_right"]["rotation"] = [1.0 * w1, -2.0, 0.0]
    # the palps low and forward, sweeping slowly in turn
    sa._set_palp_fk(p, "l", 4.0 + 4.0 * w1, 12.0 + 3.0 * w1, -4.0)
    sa._set_palp_fk(p, "r", 4.0 - 4.0 * w1, 12.0 - 3.0 * w1, -4.0)
    p["chelicera_left"]["rotation"] = [-2.5, 0.0, 0.0]
    p["chelicera_right"]["rotation"] = [-2.5, 0.0, 0.0]
    for key in LEGS:
        f0 = _foot0(key)
        ph = (u - CREEP_PHASE[key]) % 1.0
        if ph < CREEP_DUTY:
            s = ph / CREEP_DUTY                    # 0 just set down (front) to 1 lifting (back)
            dz = (s - 0.5) * stroke
            dy = 0.0
            bias = -2.0 * (s - 0.5)
        else:
            sw = (ph - CREEP_DUTY) / (1.0 - CREEP_DUTY)
            # a front leg reaches past its spot and feels down onto it; the others step straight
            reach = 1.2 * math.sin(math.pi * min(1.0, sw * 1.25)) if key[1] == "1" else 0.0
            dz = (0.5 - ease(sw)) * stroke - reach
            dy = CREEP_LIFT[key[1]] * math.sin(math.pi * sw) ** (0.8 if key[1] == "1" else 1.1)
            bias = 6.0 * math.sin(math.pi * sw)
        sa._solve_leg_ik(p, key, [f0[0], dy, f0[2] + dz], a3_bias=bias)
    return p


def build():
    clips = {
        "sense": build_clip(SENSE_LEN, sense_pose, round(SENSE_LEN * 20), loop=True),
        "sense_turn_left": build_clip(TURN_LEN, lambda t: turn_pose(t, 1.0), round(TURN_LEN * 20), loop=False),
        "sense_turn_right": build_clip(TURN_LEN, lambda t: turn_pose(t, -1.0), round(TURN_LEN * 20), loop=False),
        "creep": build_clip(CREEP_LEN, creep_pose, round(CREEP_LEN * 20), loop=True),
    }
    clips["sense_turn_left"]["timeline"] = {"0": arc_note(1.0)}
    clips["sense_turn_right"]["timeline"] = {"0": arc_note(-1.0)}
    return clips


PLAN_CHECKS = {
    "walks": {"creep": CREEP_SPEED, "carry_walk": 12.0},      # (carry_walk: tools/spider_cricket_duet.py CARRY_SPEED)
    "feet_up_ok": {"sense": ["l1", "r1"], "sense_turn_*": ["l1", "r1"]},
    "switches": [["walk", "sense"], ["sense", "walk"], ["idle", "sense"], ["sense", "idle"],
                 ["sense", "sense_turn_left"], ["sense_turn_left", "sense"],
                 ["sense", "sense_turn_right"], ["sense_turn_right", "sense"],
                 ["sense_turn_left", "sense_turn_right"], ["sense_turn_right", "sense_turn_left"],
                 ["sense", "creep"], ["walk", "creep"], ["creep", "walk"], ["creep", "idle"], ["idle", "creep"],
                 # (its quick pivots in the creep, when its way bends more than a creep turns: the hunt, 2026-12-04)
                 ["creep", "sense_turn_left"], ["sense_turn_left", "creep"],
                 ["creep", "sense_turn_right"], ["sense_turn_right", "creep"],
                 ["carry_hold", "carry_walk"], ["carry_walk", "carry_hold"]],
}


# The clips the hunt's tools make into each animal's clip file (this one, tools/spider_burrow_clips.py and
# tools/spider_cricket_duet.py): the model makers (king_baboon_spider_anims.py, prey_batch1_anims.py) keep them when they
# rewrite the file (keep_made_elsewhere).
CATCH_BAKES = ("", "_small", "_big")          # tools/spider_cricket_duet.py BAKES
# the dig's 45 clips (tools/spider_dig_clips.py game, 2026-12-05: docs/plans/spider-dig.md step 4 part B)
DIG_CLIPS = tuple(f"dig_{w}_{n}" for n in range(13) for w in ("down", "bite", "up")) \
    + ("dig_toss_straight", "dig_toss_right", "dig_toss_left", "dig_pluck", "line_mouth", "lay_threads")
MADE_ELSEWHERE = {
    "king_baboon_spider": HUNT_CLIPS + tuple(f"duet_take_cricket{b}" for b in CATCH_BAKES) + ("carry_hold", "carry_walk")
    + DIG_CLIPS,
    "armored_ground_cricket": tuple(f"duet_taken{b}" for b in CATCH_BAKES) + ("in_fangs",),
}


def keep_made_elsewhere(animal, clips, also=()):
    """Copies into a maker's clips (name -> clip) the clips the hunt's tools made into the animal's game file, as they
    stand there (also: more names a maker keeps, the burrow's)."""
    path = GAME_FILE.parent / f"{animal}.animation.json"
    if not path.exists():
        return clips
    old = json.loads(path.read_text(encoding="utf-8"))["animations"]
    for name in MADE_ELSEWHERE.get(animal, ()) + tuple(also):
        if name in old and name not in clips:
            clips[name] = old[name]
    return clips


HUNT_GAITS = {"creep": {"min": 0.4, "max": 1.6}, "carry_walk": {"min": 0.4, "max": 1.6}}


def write_game():
    """Writes the hunting clips into the spider's clip file (the others kept) and their checks into its body plan."""
    clips = build()
    game = json.loads(GAME_FILE.read_text(encoding="utf-8"))
    for name in HUNT_CLIPS:
        game["animations"][name] = clips[name]
    dump_json(GAME_FILE, game)
    plan = json.loads(PLAN_FILE.read_text(encoding="utf-8"))
    checks = plan["checks"]
    checks.setdefault("walks", {}).update(PLAN_CHECKS["walks"])
    checks.setdefault("feet_up_ok", {}).update(PLAN_CHECKS["feet_up_ok"])
    have = checks.setdefault("switches", [])
    for pair in PLAN_CHECKS["switches"]:
        if pair not in have:
            have.append(pair)
    # the gaits the game plays by name, not by speed (Gaits.read: listed outside the order): the creep its hunt picks,
    # the carry walk while it carries (their play speeds' limits my picks, as its walk's)
    plan.setdefault("gaits", {}).update(HUNT_GAITS)
    with open(PLAN_FILE, "w", encoding="utf-8", newline="\n") as f:
        json.dump(plan, f, indent=1)
        f.write("\n")
    for name in HUNT_CLIPS:
        print(f"{name:18s} {clips[name]['animation_length']:5.2f} s  loop {clips[name].get('loop', False)}")
    print(f"wrote {len(HUNT_CLIPS)} clips into {GAME_FILE.relative_to(ROOT)}; checks into {PLAN_FILE.relative_to(ROOT)}")


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "game"
    if cmd == "game":
        write_game()
    else:
        print(__doc__)
