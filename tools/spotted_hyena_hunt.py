"""The spotted hyena's hunting clips (2026-12-22, docs/plans/hunt-animations.md): run_bite, feed_tug, cling_pull.

Claude's, built on Neon's rig and maker (tools/spotted_hyena_anims.py, which calls make() here and writes the files).

The pose engine: a pose is a plain dict of body-language words (stance() below), so a clip is written as what the animal
does, not as bone angles. Two things the older clips do not have:
  - the head is set by where it looks in the world (true matrices, not summed angles), so a twisted neck still aims;
  - "jaw_at": the jaw is pinned to a point and the whole body hangs from it (the body is moved so the carry bone's point
    lands there, then the legs reach for the ground). Teeth that hold something never slide on it.

Signs, measured on the rig (model frame: forward is -z, the animal's left is +x): pitch + is nose down, yaw + is nose to
its RIGHT, roll + drops its left side, tail pitch + lifts it back and up, sway + swings it to its right.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import euler, mat_mul, mat_vec, rot, transpose, vadd, vsub  # noqa: E402

FEET = ("fl", "fr", "bl", "br")


def stance(**kw):
    """A pose in words; anything left out is the standing rest.
    at      [x, y, z] the body's offset           body, chest, hips, neck   [pitch, yaw, roll] each on its parent
    head    [pitch, yaw, roll] in the world (the model frame), whatever the neck does
    jaw     degrees open       ear_back (+ pinned)       ear_l, ear_r (one ear's own twitch)     hackle  1 flat, 1.3 up
    tail    [pitch x 3] + lifts it back and up            sway  [side x 3]
    feet    {"fl": [dx, dy, dz]} offsets from the standing place; toe {"fl": deg}; turn {"fl": deg}
    jaw_at  None or [x, y, z]: the carry point is pinned here ("at" then only says where the body would like to be:
            its x and z are taken over by the pin, and y too unless "sag" is given: see build)"""
    p = {"at": [0, 0, 0], "body": [0, 0, 0], "chest": [0, 0, 0], "hips": [0, 0, 0], "neck": [0, 0, 0], "head": [0, 0, 0],
         "jaw": 4.0, "ear_back": 0.0, "ear_l": 0.0, "ear_r": 0.0, "hackle": 1.0, "tail": [0, 0, 0], "sway": [0, 0, 0],
         "feet": {}, "toe": {}, "turn": {}, "jaw_at": None}
    unknown = set(kw) - set(p)
    if unknown:
        raise SystemExit(f"stance: no such word: {sorted(unknown)}")
    p.update(kw)
    return p


def build(rig, p):
    """A stance as the clip maker's pose ({bone: {"rotation", "position", "scale"}}); the legs solved to their feet."""
    pose = {"root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": list(map(float, p["at"])), "rotation": list(map(float, p["body"]))},
            "chest": {"rotation": list(map(float, p["chest"]))}, "hips": {"rotation": list(map(float, p["hips"]))},
            "neck": {"rotation": list(map(float, p["neck"]))}}
    mats, _ = rig.fk_world(pose, ("root", "body", "chest", "neck"))
    pose["head"] = {"rotation": rot(mat_mul(transpose(mats["neck"]), euler(p["head"])))}
    if p["jaw_at"] is not None:
        got = jaw_point(rig, pose)
        pose["body"]["position"] = vadd(pose["body"]["position"], vsub(p["jaw_at"], got))
    rig.set_face(pose, jaw=p["jaw"], ear_back=p["ear_back"], ear_l_off=p["ear_l"], ear_r_off=p["ear_r"], hackle=p["hackle"])
    for mb in ("mane_neck", "mane_chest", "mane_back"):          # (always written: a clip that starts flat eases up)
        pose.setdefault(mb, {"scale": [1.0, 1.0, 1.0]})
    t, s = p["tail"], p["sway"]
    rig.set_tail(pose, pitch0=t[0], pitch1=t[1], pitch2=t[2], sway0=s[0], sway1=s[1], sway2=s[2])
    targets = {}
    for f in FEET:
        lg = rig.legs[f]
        targets[f] = {"pos": vadd([lg["rest_x"], lg["rest_y"], lg["rest_z"]], p["feet"].get(f, [0, 0, 0])),
                      "toe": p["toe"].get(f, 0.0), "paw_yaw": p["turn"].get(f, 0.0)}
    rig.solve_legs(pose, targets)
    return pose


def jaw_point(rig, pose):
    """Where the carry bone's point (what the jaws hold) is in the model frame."""
    mats, origs = rig.fk_world(pose, ("root", "body", "chest", "neck", "head"))
    return rig.world_pt(mats, origs, "head", rig.piv["carry"])


def leg_stretch(rig, pose, targets_from):
    """How far each paw falls short of the place its stance asks for (px; 0 reached)."""
    mats, origs = rig.fk_world(pose, [b for f in FEET for b in (f"leg_{f}_1", f"leg_{f}_2", f"leg_{f}_paw")])
    out = {}
    for f in FEET:
        lg = rig.legs[f]
        want = vadd(lg["pw"], targets_from["feet"].get(f, [0, 0, 0]))
        out[f] = round(math.dist(rig.world_pt(mats, origs, f"leg_{f}_paw", lg["pw"]), want), 2)
    return out


def as_lab(pose):
    """The maker's pose as the checkers draw one: {bone: (rotation, position, scale)}."""
    return {b: (tuple(c.get("rotation", (0, 0, 0))), tuple(c.get("position", (0, 0, 0))), tuple(c.get("scale", (1, 1, 1))))
            for b, c in pose.items()}


def gait_stance(sp, t, rests):
    """A gait of the maker's ladder (its spec sp) at t as a stance: number for number the game's own clip (the maker's
    _build_gait_clip), so a move layered on it keeps the gait's feet. rests: the rig's legs."""
    from motion_kit import stride
    u = (t / sp["length"]) % 1.0
    w = 2.0 * math.pi * u
    bound = sp["duty_f"] < 0.5
    bob = (-math.cos(2.0 * w) if bound else math.sin(2.0 * w)) * sp["bob_y"]
    pitch = (math.sin(w) if bound else -math.cos(2.0 * w)) * sp["pitch_amp"]
    roll, yaw = math.sin(w) * sp["roll_amp"], math.sin(w) * sp["yaw_amp"]
    sw = math.sin(w) * (4.0 if bound else 6.0)
    feet, toe = {}, {}
    for f in FEET:
        fore = f.startswith("f")
        st_z, up = stride((u + sp["phases"][f]) % 1.0, sp["duty_f"] if fore else sp["duty_h"])
        half = 0.5 * sp["stride_px"] * (sp["duty_f"] if fore else sp["duty_h"])
        feet[f] = [0.0, (sp["lift_f"] if fore else sp["lift_h"]) * up, (-0.35 if fore else 0.20) - st_z * half]
        toe[f] = (18.0 if fore else 22.0) * up
    # (the older clips' head is turned back by the summed angles: its true aim is this small roll and yaw)
    return stance(at=[0.0, sp["drop_y"] + bob, 0.0], body=[pitch, 0.0, roll], chest=[-pitch * 0.35, yaw, 0.0],
                  hips=[pitch * 0.45, -yaw, 0.0], neck=[sp["neck_pitch"] + pitch * 0.3, -yaw * 0.4, 0.0],
                  head=[sp["head_pitch"], 0.0, 0.0], jaw=sp["jaw_base"] + max(0.0, math.sin(w)) * 4.0,
                  ear_back=sp["ear_back"],
                  tail=[sp["tail_up"] + math.cos(w) * (5.0 if bound else 2.5),
                        sp["tail_up"] * 0.35 + math.cos(w - 0.5) * 4.0, sp["tail_up"] * 0.20 + math.cos(w - 1.0) * 4.0],
                  sway=[-sw, -sw * 1.1, -sw * 1.2], feet=feet, toe=toe)
