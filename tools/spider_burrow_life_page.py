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
    seq = [
        dict(clip="idle", at=chamber, yaw=WEST, len=3.0, label="By day: resting in its chamber, facing the shaft"),
        dict(clip="shaft_up", at=chamber, yaw=WEST, len=ln["shaft_up"], label="Dusk: up the shaft head first (shaft_up)"),
        dict(clip="mouth_sit", at=chamber, yaw=WEST, len=6.0, label="Sitting in the mouth, watching (mouth_sit)"),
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
    scenes = [("Dusk: up the shaft", 1), ("The sit", 2), ("Out to hunt", 3), ("Home: in head first", 6),
              ("Turning in the chamber", 8), ("Dawn: back down", 10)]
    all_clips = dict(clips)
    all_clips["walk"] = raw["animations"]["walk"]
    all_clips["idle"] = raw["animations"]["idle"]
    return seq, scenes, all_clips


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
            own = {k: c for k, c in vclips.items() if json.dumps(c, sort_keys=True) != json.dumps(all_clips.get(k), sort_keys=True)}
            data["versions"].append({"label": label, "note": note, "seq": vseq, "clips": own})
    viewer_page.build("spider_burrow_life.template.html", data, ROOT / "references" / out)
