"""The page of the spider's moves in its burrow (tools/spider_burrow_clips.py makes the moves; this puts them on the
approved burrow, references/spider_burrow_preview.html's ground and blocks, as one night from day to dawn).

    python tools/spider_burrow_clips.py page     writes references/spider_burrow_life.html
"""
import json
import math
import zipfile
from pathlib import Path

import burrow_viewer
import spider_burrow_clips as sbc
import spider_burrow_preview as sbp
import viewer_page

ROOT = Path(__file__).resolve().parent.parent
WEST, EAST = math.pi / 2, -math.pi / 2          # the page's headings (three.js turns: the model faces -z at 0)
WALK = 14.0                                     # the walk clip's pace (model px a second, king_baboon_spider_anims)


def blocks(v):
    return round(v / sbc.BLK, 4)


CLIP_TURN = 1.0      # a clip's turn in GeckoLib degrees as the page's turn of its frame: the page draws a root
                     # turned -90 facing north from the sit's west, so the frame turns the same way (seen 2026-12-04)


def turned(at, deg):
    """A burrow clip's place and heading on the page with the whole clip turned deg (GeckoLib's way) about the hole's
    middle, as the game turns the place notes by the den's heading: its frame's origin turned round the hole, its
    heading turned with it."""
    a = CLIP_TURN * math.radians(deg)
    return dict(at=[round(at[0] * math.cos(a) + at[2] * math.sin(a), 4), at[1],
                    round(-at[0] * math.sin(a) + at[2] * math.cos(a), 4)], yaw=WEST + a)


def night(clips):
    """The steps of one night, each {clip, at (blocks), yaw, len, label[, move]}, and the moments to jump to."""
    raw = json.loads((sbp.ASSETS / "animations/entity/king_baboon_spider.animation.json").read_text(encoding="utf-8"))
    chamber = [blocks(sbc.CHAMBER_X), -2.0, 0.0]
    rim = [blocks(sbc.RIM_X), 0.0, 0.0]
    walk_px = 40.0
    far = [blocks(sbc.RIM_X - walk_px), 0.0, 0.0]
    walk_len = round(walk_px / WALK, 3)
    walk_v = blocks(WALK)
    ln = {k: v["animation_length"] for k, v in clips.items()}
    stills = {}

    def still(name, t):
        key = f"{name}@{t}"
        stills[key] = still_clip(clips[name], t)
        return key
    stills["still"] = still
    seq = [
        dict(clip="idle", at=chamber, yaw=WEST, len=3.0, label="By day: resting in its chamber, facing the shaft"),
        dict(clip="shaft_up", at=chamber, yaw=WEST, len=ln["shaft_up"], label="Dusk: up the shaft head first (shaft_up)"),
        dict(clip="mouth_sit", at=chamber, yaw=WEST, len=6.0, label="Sitting in the mouth, watching (mouth_sit)"),
        # an insect moving near: the taps and twists to face it, round past a quarter turn and back (2026-12-04)
        dict(clip="mouth_feel", **turned(chamber, 0), len=ln["mouth_feel"],
             label="An insect moves near: a tap on the silk toward it (mouth_feel)"),
        dict(clip="mouth_turn_left", **turned(chamber, 0), len=ln["mouth_turn_left"],
             label="A twist to face it, its legs rippling round (mouth_turn_left)"),
        dict(clip="mouth_sit_30", **turned(chamber, 0), len=1.0, label="Facing it, 30 degrees round (mouth_sit_30)"),
        dict(clip="mouth_turn_left_30", **turned(chamber, 0), len=ln["mouth_turn_left_30"],
             label="On round (mouth_turn_left_30)"),
        dict(clip="mouth_feel_60", **turned(chamber, 0), len=ln["mouth_feel_60"],
             label="A tap toward it (mouth_feel_60)"),
        dict(clip="mouth_turn_left_60", **turned(chamber, 0), len=ln["mouth_turn_left_60"],
             label="On round, to a quarter turn (mouth_turn_left_60)"),
        dict(clip="mouth_sit", **turned(chamber, -90), len=1.0,
             label="A quarter round: the sit again, turned (mouth_sit)"),
        dict(clip="mouth_turn_right", **turned(chamber, -90), len=ln["mouth_turn_right"],
             label="Back the other way (mouth_turn_right)"),
        dict(clip="mouth_turn_right_60", **turned(chamber, 0), len=ln["mouth_turn_right_60"],
             label="On back (mouth_turn_right_60)"),
        dict(clip="mouth_turn_right_30", **turned(chamber, 0), len=ln["mouth_turn_right_30"],
             label="Facing the burrow's way again (mouth_turn_right_30)"),
        dict(clip="mouth_sit", **turned(chamber, 0), len=1.5, label="Sitting (mouth_sit)"),
        # footsteps near: Neon's warning, turning to keep facing them, and down again (2026-12-04)
        dict(clip="mouth_pop", **turned(chamber, 0), len=ln["mouth_pop"],
             label="Footsteps near: up into its warning, fangs bared (mouth_pop, Neon's)"),
        dict(clip="mouth_threat_hold", **turned(chamber, 0), len=2 * ln["mouth_threat_hold"],
             label="Holding the warning, hissing (mouth_threat_hold, Neon's)"),
        dict(clip="mouth_threat_turn_left", **turned(chamber, 0), len=ln["mouth_threat_turn_left"],
             label="Turning to keep facing them (mouth_threat_turn_left, Neon's)"),
        dict(clip="mouth_threat_hold", **turned(chamber, -30), len=ln["mouth_threat_hold"],
             label="Holding the warning, turned (mouth_threat_hold, Neon's)"),
        dict(clip="mouth_threat_turn_right", **turned(chamber, -30), len=ln["mouth_threat_turn_right"],
             label="Turning back (mouth_threat_turn_right, Neon's)"),
        dict(clip="mouth_threat_hold", **turned(chamber, 0), len=ln["mouth_threat_hold"],
             label="Holding the warning (mouth_threat_hold, Neon's)"),
        dict(clip="mouth_sink", **turned(chamber, 0), len=ln["mouth_sink"],
             label="Gone: settling back into the sit (mouth_sink, Neon's)"),
        dict(clip="mouth_sit", **turned(chamber, 0), len=1.5, label="Sitting (mouth_sit)"),
    ] + strike_steps(chamber, ln, stills) + [
        dict(clip="mouth_climb_out", at=chamber, yaw=WEST, len=ln["mouth_climb_out"],
             label="Hungry: out over the rim (mouth_climb_out)"),
        dict(clip="walk", at=rim, yaw=WEST, len=walk_len, move=[-walk_v, 0.0], label="Off to hunt (walk)"),
        dict(clip="turn_round", at=far, yaw=WEST, len=ln["turn_round"], label="Turning for home (turn_round)"),
        dict(clip="walk", at=far, yaw=EAST, len=walk_len, move=[walk_v, 0.0], label="Back to the burrow (walk)"),
        dict(clip="shaft_down", at=rim, yaw=EAST, len=ln["shaft_down"], label="Home: in head first (shaft_down)"),
        dict(clip="turn_round", at=chamber, yaw=EAST, len=ln["turn_round"],
             label="Turning round in the chamber (turn_round)"),
        dict(clip="shaft_up", at=chamber, yaw=WEST, len=ln["shaft_up"], label="Back up to sit the night out (shaft_up)"),
        dict(clip="mouth_sit", at=chamber, yaw=WEST, len=3.0, label="Sitting in the mouth (mouth_sit)"),
        dict(clip="shaft_back_down", at=chamber, yaw=WEST, len=ln["shaft_back_down"],
             label="Dawn: backing down to its chamber (shaft_back_down)"),
        dict(clip="idle", at=chamber, yaw=WEST, len=3.0, label="Day again: in its chamber"),
    ]
    at = lambda label: next(i for i, st in enumerate(seq) if st["label"].startswith(label))
    scenes = [("Dusk: up the shaft", 1), ("The sit", 2), ("Twists and taps", 3), ("The warning", 14),
              ("The strike", at("The strike")), ("Strikes turned", at("A strike 30")),
              ("The dive", at("The dive")), ("The peek", at("Back up slowly")),
              ("Strike and dive from the warning", at("Footsteps again")), ("A dive turning round", at("Turned a quarter")),
              ("Out to hunt", at("Hungry")), ("Home: in head first", at("Home")),
              ("Turning in the chamber", at("Turning round in")), ("Dawn: back down", at("Dawn"))]
    stills.pop("still")
    all_clips = {k: as_drawn(c) for k, c in {**clips, **stills}.items()}
    all_clips["walk"] = as_drawn(raw["animations"]["walk"])
    all_clips["idle"] = as_drawn(raw["animations"]["idle"])
    return seq, scenes, all_clips


def still_clip(clip, t):
    """A clip's pose at t held still (a key pose to look at)."""
    bones = {b: {ch: {"0": [round(v, 4) for v in sbc.sample(frames, t)]} for ch, frames in chans.items()}
             for b, chans in clip["bones"].items()}
    return {"animation_length": 0.05, "loop": "hold_on_last_frame", "bones": bones}


def strike_steps(chamber, ln, stills):
    """The strike, the dive and the peek (the clips plan's step 2), with their key poses held still first."""
    still = stills["still"]
    here = turned(chamber, 0)
    return [
        dict(clip=still("mouth_lunge", 0.05), **here, len=1.8,
             label="The strike, key pose 1: an insect walks onto the silk in front; it gathers, body dipped, jaws up"),
        dict(clip=still("mouth_lunge", 0.15), **here, len=1.8,
             label="Key pose 2: thrown out over the rim, fangs opened wide, front legs coming down"),
        dict(clip=still("mouth_lunge", 0.2), **here, len=2.4,
             label="Key pose 3, tick 4: the strike: legs I and II slammed down round it, fangs stabbing down and back"),
        dict(clip=still("mouth_lunge", 0.33), **here, len=1.8,
             label="Key pose 4: pulled back into the mouth, the fangs folding"),
        dict(clip="mouth_lunge", **here, len=ln["mouth_lunge"] + 0.5,
             label="The whole strike, half a second (mouth_lunge)"),
        dict(clip="mouth_sit", **here, len=1.0, label="Sitting (mouth_sit)"),
        dict(clip="mouth_turn_left", **here, len=ln["mouth_turn_left"], label="A twist toward the next one (mouth_turn_left)"),
        dict(clip="mouth_lunge_30", **here, len=ln["mouth_lunge_30"] + 0.5,
             label="A strike 30 degrees round (mouth_lunge_30)"),
        dict(clip="mouth_turn_left_30", **here, len=ln["mouth_turn_left_30"], label="On round (mouth_turn_left_30)"),
        dict(clip="mouth_lunge_60", **here, len=ln["mouth_lunge_60"] + 0.5,
             label="A strike 60 degrees round (mouth_lunge_60)"),
        dict(clip="mouth_turn_right_60", **here, len=ln["mouth_turn_right_60"], label="Back (mouth_turn_right_60)"),
        dict(clip="mouth_turn_right_30", **here, len=ln["mouth_turn_right_30"], label="Back (mouth_turn_right_30)"),
        dict(clip="mouth_sit", **here, len=1.0, label="Sitting (mouth_sit)"),
        dict(clip=still("mouth_bolt", 0.08), **here, len=1.8,
             label="The dive, key pose 5: something big comes near; it drops rear first, its front feet the last off the silk"),
        dict(clip=still("mouth_bolt", 0.17), **here, len=1.8,
             label="Key pose 6: falling, the legs letting go back to front, the palps drawn up to its face"),
        dict(clip=still("mouth_bolt", 0.3), **here, len=2.2,
             label="Key pose 7: at the bottom, a block down, its feet braced on the walls"),
        dict(clip="mouth_bolt", **here, len=ln["mouth_bolt"] + 0.4, label="The whole dive, a third of a second (mouth_bolt)"),
        dict(clip=still("mouth_bolt", ln["mouth_bolt"]), **here, len=3.0,
             label="Hiding (the game holds the dive's last frame as long as it waits)"),
        dict(clip="mouth_peek", **here, len=ln["mouth_peek"],
             label="Back up slowly: its front legs over the rim first, a wait, then the head, then the sit (mouth_peek)"),
        dict(clip="mouth_sit", **here, len=1.0, label="Sitting (mouth_sit)"),
        dict(clip="mouth_pop", **here, len=ln["mouth_pop"], label="Footsteps again: up into its warning (mouth_pop, Neon's)"),
        dict(clip="mouth_threat_hold", **here, len=ln["mouth_threat_hold"], label="The warning (mouth_threat_hold, Neon's)"),
        dict(clip=still("mouth_threat_lunge", 0.16), **here, len=1.8,
             label="From the warning, key pose 8: it throws itself forward over the rim, fangs raised"),
        dict(clip=still("mouth_threat_lunge", 0.2), **here, len=2.2,
             label="Key pose 9, tick 4: the strike from the warning"),
        dict(clip="mouth_threat_lunge", **here, len=ln["mouth_threat_lunge"] + 0.4,
             label="The whole strike from the warning (mouth_threat_lunge), and back up into it"),
        dict(clip="mouth_threat_hold", **here, len=ln["mouth_threat_hold"], label="The warning (mouth_threat_hold, Neon's)"),
        dict(clip=still("mouth_threat_bolt", 0.1), **here, len=1.8,
             label="Key pose 10: from the warning, straight down: the body dropped, the fangs folding"),
        dict(clip="mouth_threat_bolt", **here, len=ln["mouth_threat_bolt"] + 0.4,
             label="The dive from the warning (mouth_threat_bolt)"),
        dict(clip=still("mouth_threat_bolt", ln["mouth_threat_bolt"]), **here, len=1.5, label="Hiding"),
        dict(clip="mouth_peek", **here, len=ln["mouth_peek"], label="Back up slowly (mouth_peek)"),
        dict(clip="mouth_sit", **here, len=1.0, label="Sitting (mouth_sit)"),
        dict(clip="mouth_turn_left", **here, len=ln["mouth_turn_left"], label="Turning (mouth_turn_left)"),
        dict(clip="mouth_turn_left_30", **here, len=ln["mouth_turn_left_30"], label="Turning (mouth_turn_left_30)"),
        dict(clip="mouth_turn_left_60", **here, len=ln["mouth_turn_left_60"], label="Turning (mouth_turn_left_60)"),
        dict(clip="mouth_sit", **turned(chamber, -90), len=1.0, label="Turned a quarter round (mouth_sit)"),
        dict(clip="mouth_bolt_90", **here, len=ln["mouth_bolt_90"] + 0.4,
             label="A dive from a quarter round: it twists back square as it drops, the shaft below being open on "
                   "its chamber side (mouth_bolt_90)"),
        dict(clip=still("mouth_bolt_90", ln["mouth_bolt_90"]), **here, len=1.5, label="Hiding"),
        dict(clip="mouth_peek", **here, len=ln["mouth_peek"], label="Back up slowly (mouth_peek)"),
        dict(clip="mouth_sit", **here, len=1.5, label="Sitting (mouth_sit)"),
    ]


def as_drawn(clip):
    """A clip with every bone's x move written the other way for the shared viewer, which draws a bone's x move the
    other way from its turns and its boxes (viewer_common.js, its pose(); BUGS 578): the tools and the game agree (the
    game draws the tools' frame as one mirror image, pose_match.py), so without this a clip moving its root across (the
    sit's twists turning it about the hole's middle) slid the wrong way on this page only."""
    out = json.loads(json.dumps(clip))
    for chans in out.get("bones", {}).values():
        for k, v in (chans.get("position") or {}).items():
            if isinstance(v, list):
                chans["position"][k] = [-v[0], v[1], v[2]]
            elif isinstance(v, dict) and isinstance(v.get("vector"), list):
                v["vector"] = [-v["vector"][0], v["vector"][1], v["vector"][2]]
    return out


def main(clips, versions=None, out="spider_burrow_life.html"):
    """The page of one night; versions [(label, note, clips), ...] to compare (the first shown first, `clips` the shared
    ones under them)."""
    tex = {}
    with zipfile.ZipFile(burrow_viewer.game_jar()) as jar:
        for name in sbp.VANILLA:
            tex[name] = sbp._uri(jar.read(f"assets/minecraft/textures/block/{name}.png"))
    for name in sbp.OURS:
        tex[name] = sbp._uri((sbp.ASSETS / f"textures/block/{name}.png").read_bytes())
    seq, scenes, all_clips = night(clips)
    data = {
        "tex": tex,
        "spider": {"look": sbp.look("king_baboon_spider"), "scale": sbc.SCALE, "clips": all_clips},
        "open": 4, "step": 1,
        "seq": seq, "scenes": scenes,
    }
    if versions:
        data["versions"] = []
        for label, note, vclips in versions:
            vseq = night(vclips)[0]
            own = {k: as_drawn(c) for k, c in vclips.items()
                   if json.dumps(as_drawn(c), sort_keys=True) != json.dumps(all_clips.get(k), sort_keys=True)}
            data["versions"].append({"label": label, "note": note, "seq": vseq, "clips": own})
    viewer_page.build("spider_burrow_life.template.html", data, ROOT / "references" / out)
