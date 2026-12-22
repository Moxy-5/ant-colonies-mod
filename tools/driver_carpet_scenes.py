"""
The drawing cost of the driver ants' drawn carpet (step 1 of docs/plans/driver-ants.md, a throwaway test): 600 drawn-only
ants and 100 real insects on a bumpy slope, on a 1920 by 1080 picture, everything in view at once ("all") and from among
them ("close"). Films one at a time under the film lock (tools/film_run.py); not while other games or test servers run.

  python tools/driver_carpet_scenes.py          write the scenes into tools/film/driver/
  python tools/driver_carpet_scenes.py film     film them all, then the table (about 4 minutes)
  python tools/driver_carpet_scenes.py report   the table again

The scenes are made by this script, not by hand.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "tools" / "film" / "driver"
SHOTS = ROOT / "run-film" / "screenshots"

X0, X1, Z0, Z1 = 190, 211, -3, 46
HOME = (200.5, 0.5)
FLOOR = -60

MATABELE = [("antcolonies:matabele_major", ",BodyLength:15f"), ("antcolonies:matabele_minor", ",BodyLength:7.5f")]
TERMITES = [("antcolonies:termite_worker", "")]
# name -> (drawn ants, real insects, how many, view)
SCENES = {
    "driver_all_a_empty": (0, None, 0, "all"),
    "driver_all_b_600": (600, None, 0, "all"),
    "driver_all_c_matabele100": (0, MATABELE, 100, "all"),
    "driver_all_d_600_matabele100": (600, MATABELE, 100, "all"),
    "driver_all_e_600_termites100": (600, TERMITES, 100, "all"),
    "driver_all_f_1200": (1200, None, 0, "all"),
    "driver_close_a_empty": (0, None, 0, "close"),
    "driver_close_b_600": (600, None, 0, "close"),
    "driver_close_d_600_matabele100": (600, MATABELE, 100, "close"),
}
VIEWS = {"all": (200.5, 37.5, 2.0, 180, 30), "close": (200.5, 27.5, 0.0, 180, 38)}   # x, z, feet over the ground, turn, tilt


def height(x, z):
    """Blocks of the slope over the flat floor: 1 up in 3, with bumps and a dip."""
    if z < 3:
        return 0
    rise = min(z - 3, 27) / 3
    return max(0, round(rise + 0.9 * math.sin(x * 0.7 + z * 0.35) + 0.6 * math.sin(z * 0.9 - x * 0.3)))


def land():
    lines = [f"cmd fill {X0} {FLOOR} {Z0} {X1} {FLOOR + 16} {Z1} air"]
    for z in range(Z0, Z1 + 1):
        x = X0
        while x <= X1:
            h, first = height(x, z), x
            while x <= X1 and height(x, z) == h:
                x += 1
            if h > 1:
                lines.append(f"cmd fill {first} {FLOOR} {z} {x - 1} {FLOOR + h - 2} {z} dirt")
            if h > 0:
                lines.append(f"cmd fill {first} {FLOOR + h - 1} {z} {x - 1} {FLOOR + h - 1} {z} grass_block")
    return lines


def scene(ants, kinds, count, view):
    x, z, over, turn, tilt = VIEWS[view]
    y = FLOOR + height(int(x), int(z)) + over
    lines = ["# Drawing-cost scene (made by tools/driver_carpet_scenes.py, do not edit by hand).",
             "cmd time set noon", "cmd weather clear", "view 8", "lens 70", f"camera {x} {y} {z} {turn} {tilt}", "wait 40"]
    lines += land()
    if ants:
        lines.append(f"cmd execute positioned {HOME[0]} {FLOOR} {HOME[1]} rotated 0 0 run antcolonies driver_carpet {ants}")
    for i in range(count):
        entity, extra = kinds[i % len(kinds)]
        ix, iz = 195 + i % 12, 17 + i // 12
        lines.append(f"cmd summon {entity} {ix + 0.5} {FLOOR + height(ix, iz)} {iz + 0.5} "
                     f"{{NoAI:1b,Rotation:[0f,0f]{extra},CustomName:'\"film:walk\"'}}")
    return "\n".join(lines + ["wait 240", "shot view", "quit"]) + "\n"


def write():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, it in SCENES.items():
        (OUT / f"{name}.film").write_text(scene(*it), encoding="utf-8", newline="\n")


def rows(name):
    path = SHOTS / name
    if not path.exists():
        return {}
    return {line.split()[0]: [float(v) for v in line.split()[1:]] for line in path.read_text(encoding="utf-8").splitlines()
            if line and not line.startswith("#")}


def report():
    frames, passes = rows("frames.txt"), rows("driver_carpet.txt")
    print(f"{'scene':32}{'draw ms':>8}{'over empty':>11}{'whole ms':>9}{'over empty':>11}"
          f"{'pass ms':>9}{'1 in 20':>8}{'drawn':>6}{'faces':>7}{'us an ant':>10}")
    for name, (ants, _, _, view) in SCENES.items():
        if name not in frames:
            continue
        f, base = frames[name], frames.get(f"driver_{view}_a_empty")
        line = f"{name:32}{f[4]:8.2f}{f[4] - base[4]:11.2f}{f[5]:9.2f}{f[5] - base[5]:11.2f}"
        if name in passes:
            p = passes[name]
            line += f"{p[1]:9.2f}{p[2]:8.2f}{p[4]:6.0f}{p[7]:7.0f}{p[1] * 1000 / max(1, p[4]):10.2f}   picture {p[8]:.0f} high"
        print(line)


if __name__ == "__main__":
    what = sys.argv[1] if len(sys.argv) > 1 else "write"
    if what != "report":
        write()
    if what == "film":
        from film_run import run
        code, _ = run([f"tools/film/driver/{name}.film" for name in SCENES], ROOT, what="driver_carpet_scenes")
        if code:
            sys.exit(f"the film ended with code {code}")
    if what != "write":
        report()
