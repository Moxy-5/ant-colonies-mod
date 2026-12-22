"""
The drawing cost of the driver ants' drawn carpet (step 1 of docs/plans/driver-ants.md, a throwaway test): 600 drawn-only
ants and 100 real insects on a bumpy slope, on a 1920 by 1080 picture, everything in view at once ("all") and from among
them ("close"). Films one at a time under the film lock (tools/film_run.py); not while other games or test servers run.

  python tools/driver_carpet_scenes.py          write the scenes into tools/film/driver/
  python tools/driver_carpet_scenes.py film     film them all, then the table (about 4 minutes); the insects
                                                the films' way: always the full model, every pose worked out
  python tools/driver_carpet_scenes.py film -PfarLook=distance -PposeReuse=half
                                                the insects as in play past 7 blocks
  python tools/driver_carpet_scenes.py report   the table again

The scenes are made by this script each time, not by hand, and are not kept in git. The user plays with Sodium and Iris:
copy C:/Ant Mod/run/mods/*.jar into run-film/mods first, or the numbers are not the user's game's.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "tools" / "film" / "driver"
SHOTS = ROOT / "run-film" / "screenshots"

X0, X1, Z0, Z1 = 190, 211, -3, 46
HOME = (200.5, 44.5)          # the swarm sets out from the top and comes down towards the camera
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
    "driver_all_g_3000": (3000, None, 0, "all"),
    "driver_close_a_empty": (0, None, 0, "close"),
    "driver_close_b_600": (600, None, 0, "close"),
    "driver_close_d_600_matabele100": (600, MATABELE, 100, "close"),
    "driver_close_g_3000": (3000, None, 0, "close"),
    "driver_close_z_empty": (0, None, 0, "close"),
    "driver_all_z_empty": (0, None, 0, "all"),          # the first scene again: the same time, or the computer was busy
}
VIEWS = {"all": (200.5, 9.5, 8.0, 0, 34), "close": (200.5, 22.5, 0.0, 0, 34)}   # x, z, feet over the ground, turn, tilt


def height(x, z):
    """Blocks of the slope over the flat floor: 1 up in 5, with bumps."""
    if z < 3:
        return 0
    rise = min(z - 3, 35) / 5
    return max(0, round(rise + 0.55 * math.sin(x * 0.45 + z * 0.3) + 0.35 * math.sin(z * 0.7 - x * 0.25)))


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
        lines.append(f"cmd execute positioned {HOME[0]} {FLOOR + height(200, 44)} {HOME[1]} rotated 180 0 run antcolonies driver_carpet {ants}")
    for i in range(count):
        entity, extra = kinds[i % len(kinds)]
        ix, iz = 195 + i % 12, (24 if view == "close" else 19) + i // 12
        lines.append(f"cmd summon {entity} {ix + 0.5} {FLOOR + height(ix, iz)} {iz + 0.5} "
                     f"{{NoAI:1b,Rotation:[180f,0f]{extra},CustomName:'\"film:walk\"'}}")
    return "\n".join(lines + ["wait 240", "shot view", "quit"]) + "\n"


def write():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, it in SCENES.items():
        (OUT / f"{name}.film").write_text(scene(*it), encoding="utf-8", newline="\n")


def rows():
    path = SHOTS / "driver_carpet.txt"
    return {line.split()[0]: [float(v) for v in line.split()[1:]] for line in path.read_text(encoding="utf-8").splitlines()
            if line and not line.startswith("#")}


def busy():
    """How busy the processor is (percent, the middle of 8 looks a second apart)."""
    import subprocess
    out = subprocess.run(["powershell", "-NoProfile", "-Command", "(Get-Counter '\\Processor(_Total)\\% Processor Time' "
                          "-SampleInterval 1 -MaxSamples 8).CounterSamples.CookedValue"], capture_output=True, text=True).stdout
    looks = sorted(float(v) for v in out.split())
    return looks[len(looks) // 2]


def wait_for_quiet(most=15, minutes=25):
    """Waits until nothing else works the computer (a build or test servers double every number)."""
    import time
    end = time.time() + minutes * 60
    while (now := busy()) > most:
        if time.time() > end:
            sys.exit(f"the computer is still {now:.0f}% busy after {minutes} minutes: nothing measured")
        time.sleep(15)
    print(f"processor {now:.0f}% busy before the film")


def report():
    """draw: the game's own work on a frame; whole: a frame's start to the next one's, no frame limit; pass: the drawn ants alone."""
    all_rows = rows()
    print(f"{'scene':32}{'draw ms':>8}{'- empty':>9}{'whole ms':>9}{'- empty':>9}{'1 in 20':>9}{'- empty':>9}"
          f"{'pass ms':>9}{'1 in 20':>9}{'drawn':>7}{'hidden':>7}{'faces':>7}{'us an ant':>10}")
    for name, (ants, _, _, view) in SCENES.items():
        if name not in all_rows:
            continue
        r, base = all_rows[name], all_rows.get(f"driver_{view}_a_empty")
        line = f"{name:32}{r[1]:8.2f}{r[1] - base[1]:9.2f}{r[2]:9.2f}{r[2] - base[2]:9.2f}{r[3]:9.2f}{r[3] - base[3]:9.2f}"
        if ants:
            line += f"{r[4]:9.2f}{r[5]:9.2f}{r[6]:7.0f}{r[8]:7.0f}{r[9]:7.0f}{r[4] * 1000 / max(1, r[6]):10.2f}"
        print(line)
    for view in VIEWS:
        first, last = (all_rows.get(f"driver_{view}_{n}_empty") for n in "az")
        if first and last:
            print(f"{view}, the empty scene first and last: whole frame {first[2]:.2f} and {last[2]:.2f} ms: "
                  + ("quiet" if abs(first[2] - last[2]) < 0.35 else "NOT quiet, do not use this run"))


if __name__ == "__main__":
    only = [a[5:] for a in sys.argv if a.startswith("only=")]           # only=all_b,close_b: just these scenes
    if only:
        sys.argv = [a for a in sys.argv if not a.startswith("only=")]
        SCENES = {n: it for n, it in SCENES.items() if any(o in n for o in only[0].split(","))}
    what = sys.argv[1] if len(sys.argv) > 1 else "write"
    if what != "report":
        write()
    if what == "film":
        from film_run import run
        wait_for_quiet()
        code, _ = run([f"tools/film/driver/{name}.film" for name in SCENES], ROOT, extra=sys.argv[2:], what="driver_carpet_scenes")
        if code:
            sys.exit(f"the film ended with code {code}")
    if what != "write":
        report()
