"""Turns a model and its clips from Neon's gemsbok turning convention into the game's (2026-12-19).

Neon's gemsbok files (geo and animation) were written with every turn about x and z the other way round from the
Bedrock convention GeckoLib reads: in the game every tilted box was flipped and the graze clip lifted the head.
This negates x and z of every box's and bone's rotation in the geo files, and of every rotation key in the clips.
Run it ONCE on files freshly copied from neon/studio (running it twice turns them back):

    python tools/neon_turns.py gemsbok gemsbok_female gemsbok_baby --clips gemsbok
"""
import argparse
import json
import pathlib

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


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("geos", nargs="*")
    ap.add_argument("--clips", nargs="*", default=[])
    args = ap.parse_args()
    for name in args.geos:
        path = ASSETS / "geo/entity" / f"{name}.geo.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        n = 0
        for geo in data["minecraft:geometry"]:
            for bone in geo["bones"]:
                if "rotation" in bone:
                    bone["rotation"] = flip(bone["rotation"])
                    n += 1
                for cube in bone.get("cubes", []):
                    if "rotation" in cube:
                        cube["rotation"] = flip(cube["rotation"])
                        n += 1
        path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8", newline="\n")
        print(f"{name}.geo.json: {n} turns")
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
