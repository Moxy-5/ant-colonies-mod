"""Turns a model and its clips from Neon's gemsbok turning convention into the game's (2026-12-19).

Neon's gemsbok files (geo and animation) were written with every turn about x and z the other way round from the
Bedrock convention GeckoLib reads: in the game every tilted box was flipped and the graze clip lifted the head.
This negates x and z of every box's and bone's rotation in the geo files, and of every rotation key in the clips.

It also turns each box's painted faces for the game (model_parts.game_faces, which every animal made by our own tools
goes through on writing): Neon's files come as the viewers draw them, and without this step the game puts each box's
left paint on its right and draws every picture back to front (the gemsbok's face mask was scrambled, 2026-12-21).

Run it ONCE on files freshly copied from neon/studio. A geo file whose faces are turned already is refused, and nothing
is written; clips cannot be told apart, and running them twice turns them back:

    python tools/neon_turns.py gemsbok gemsbok_female gemsbok_baby --clips gemsbok

--faces-only leaves the rotations and turns the faces alone (for a geo file turned before this step was here).
"""
import argparse
import json
import pathlib

import model_parts

ASSETS = pathlib.Path(__file__).resolve().parent.parent / "savanna/src/main/resources/assets/antcolonies"


def flip(v):
    """x and z negated in a [x, y, z] of numbers (a Molang string is left alone and reported)."""
    if isinstance(v, list) and len(v) == 3 and all(isinstance(n, (int, float)) for n in v):
        return [-v[0] + 0.0, v[1], -v[2] + 0.0]
    raise SystemExit(f"cannot turn {v!r}")


def flip_keys(channel):
    if isinstance(channel, list):
        return flip(channel)
    if isinstance(channel, dict):
        if "post" in channel or "pre" in channel:
            return {k: (flip(v) if k in ("pre", "post") else v) for k, v in channel.items()}
        return {t: flip_keys(v) for t, v in channel.items()}
    raise SystemExit(f"cannot turn {channel!r}")


def faces_turned(data):
    """Whether any box's faces are laid out for the game already (its side faces read their pictures backwards)."""
    return any(cube["uv"][face]["uv_size"][0] < 0
               for geo in data["minecraft:geometry"] for bone in geo["bones"] for cube in bone.get("cubes", [])
               if isinstance(cube.get("uv"), dict)
               for face in ("north", "south", "east", "west") if face in cube["uv"])


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("geos", nargs="*")
    ap.add_argument("--clips", nargs="*", default=[])
    ap.add_argument("--faces-only", action="store_true")
    args = ap.parse_args()
    if args.faces_only and args.clips:
        raise SystemExit("--faces-only turns no clips")
    geos = {}
    for name in args.geos:
        path = ASSETS / "geo/entity" / f"{name}.geo.json"
        geos[path] = json.loads(path.read_text(encoding="utf-8"))
        if faces_turned(geos[path]):
            raise SystemExit(f"{path.name}: its faces are turned for the game already; nothing written")
    for path, data in geos.items():
        n = 0
        for geo in data["minecraft:geometry"] if not args.faces_only else []:
            for bone in geo["bones"]:
                if "rotation" in bone:
                    bone["rotation"] = flip(bone["rotation"])
                    n += 1
                for cube in bone.get("cubes", []):
                    if "rotation" in cube:
                        cube["rotation"] = flip(cube["rotation"])
                        n += 1
        data = model_parts._game_geo(data)
        path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8", newline="\n")
        print(f"{path.name}: {n} turns, faces turned for the game")
    for name in args.clips:
        path = ASSETS / "animations/entity" / f"{name}.animation.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        n = 0
        for clip in data["animations"].values():
            for bone in clip.get("bones", {}).values():
                if "rotation" in bone:
                    bone["rotation"] = flip_keys(bone["rotation"])
                    n += 1
        path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8", newline="\n")
        print(f"{name}.animation.json: {n} rotation channels")


if __name__ == "__main__":
    main()
