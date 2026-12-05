"""Measures the rock python's body in a film of the real game, as the offline stress test measures it
(docs/plans/python-rail.md, "Into the game", step 4; 2026-12-02).

    python tools/snake_rail_game.py run-film/screenshots/python_course_gap1_straight [more scene folders]

Reads each scene's recording (body.jsonl.gz, "record on 1 all" in its .film) and its checks.txt: where every joint of
the body was really drawn at every recorded moment, in the world. Prints, a scene a line: parts drawn inside blocks
(the film's own check), the sharpest bend between two body pieces and at the neck, the share of joints bent past 30
degrees, and the biggest jump (a joint whose speed changes in one tick by this many times the snake's own pace, less the
head box's own change of speed that tick; the offline test's "pop"). The film's own "jump" notes are measured against the head's box, which hops a block at a
step, so they do not fit a body laid in the world; this measures in the world.
"""
import gzip
import json
import math
import re
import sys
from pathlib import Path

CHAIN = ["head", "neck_1", "neck_2", "body_1"] + ["body_%d" % i for i in range(2, 19)] + ["tail_%d" % i for i in range(1, 9)]


def joints(header, moment):
    """The body's joints in the world: each chain bone's pivot as drawn (the head's is its rear, the neck bones' too)."""
    index = {b["name"]: i for i, b in enumerate(header["bones"])}
    out = []
    px, py, pz = moment["pos"]
    for name in CHAIN:
        if name == "body_1":
            continue                                   # (its pivot lies inside the piece, not at a joint)
        i = index[name]
        m = moment["b"][i]
        p = header["bones"][i]["pivot"]
        out.append((m[0] * p[0] + m[1] * p[1] + m[2] * p[2] + m[3] + px,
                    m[4] * p[0] + m[5] * p[1] + m[6] * p[2] + m[7] + py,
                    m[8] * p[0] + m[9] * p[1] + m[10] * p[2] + m[11] + pz))
    return out


def angle(a, b, c):
    u = [b[k] - a[k] for k in range(3)]
    v = [c[k] - b[k] for k in range(3)]
    lu = math.sqrt(sum(x * x for x in u))
    lv = math.sqrt(sum(x * x for x in v))
    if lu < 1e-9 or lv < 1e-9:
        return 0.0
    d = max(-1.0, min(1.0, sum(u[k] * v[k] for k in range(3)) / (lu * lv)))
    return math.degrees(math.acos(d))


def measure(folder):
    folder = Path(folder)
    lines = gzip.open(folder / "body.jsonl.gz", "rt", encoding="utf-8").read().splitlines()
    header = None
    rows = []
    for line in lines:
        d = json.loads(line)
        if "header" in d:
            if d.get("entity", "").endswith("african_rock_python"):
                header = d
            continue
        if header is None or "b" not in d or len(d["b"]) != len(header["bones"]):
            continue
        rows.append(d)
    # one moment a game tick (the first drawn of each)
    seen = {}
    for d in rows:
        seen.setdefault(d["t"], d)
    ticks = sorted(seen)
    js = [joints(header, seen[t]) for t in ticks]
    bend = neck = 0.0
    over = count = 0
    where = None
    for n, j in enumerate(js):
        for i in range(1, len(j) - 1):
            a = angle(j[i - 1], j[i], j[i + 1])
            if i <= 2:
                neck = max(neck, a)
            else:
                count += 1
                over += a > 30.0
                if a > bend:
                    bend, where = a, (ticks[n], i)
    pop = 0.0
    pop_at = None
    speeds = []
    for n in range(1, len(js)):
        if ticks[n] - ticks[n - 1] == 1:
            a, b = seen[ticks[n - 1]]["pos"], seen[ticks[n]]["pos"]
            speeds.append(math.hypot(b[0] - a[0], b[2] - a[2]))
    moving = [v for v in speeds if v > 0.01]
    pace = max(0.05, sum(moving) / len(moving) if moving else 0.1)
    for n in range(2, len(js)):
        if ticks[n] - ticks[n - 1] != 1 or ticks[n - 1] - ticks[n - 2] != 1:
            continue
        # (less the head box's own change of speed: a film steps the game, and the box then moves in fits on the screen)
        p0, p1, p2 = seen[ticks[n - 2]]["pos"], seen[ticks[n - 1]]["pos"], seen[ticks[n]]["pos"]
        box = math.sqrt(sum((p2[k] - 2 * p1[k] + p0[k]) ** 2 for k in (0, 2)))
        for i in range(len(js[n])):
            acc = math.sqrt(sum((js[n][i][k] - 2 * js[n - 1][i][k] + js[n - 2][i][k]) ** 2 for k in range(3))) - box
            if acc / pace > pop:
                pop, pop_at = acc / pace, (ticks[n], i)
    inside = "?"
    checks = folder / "checks.txt"
    if checks.exists():
        m = re.search(r"(\d+) part\(s\) inside blocks \(worst ([^)]*)\)", checks.read_text(encoding="utf-8"))
        if m:
            inside = m.group(1) + (" (worst " + m.group(2) + ")" if m.group(1) != "0" else "")
    clips = sorted({c.split(" ")[0] for d in rows for c in d.get("clips", {}).values()})
    cost = rows[-1].get("facts", {}).get("rail_us", "") if rows else ""
    print("%-40s %4d ticks  in blocks %-28s body bend %5.1f (tick %s)  neck %5.1f  past 30: %5.2f%%  jump %4.1f paces (tick %s)  pace %.3f  %s%s"
          % (folder.name, len(ticks), inside, bend, where, neck, 100.0 * over / max(1, count), pop, pop_at, pace, ",".join(clips),
             "  rail cost (microseconds a tick): " + cost if cost else ""))


if __name__ == "__main__":
    for f in sys.argv[1:]:
        measure(f)
