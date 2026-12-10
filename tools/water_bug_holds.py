"""How the giant water bug holds its prey in its claws (2026-12-10, docs/plans/giant-water-bug-game.md step 0).

Neon's card gives the bug an empty `prey_socket` bone in its claw cradle (the user's pick, Option A: no duet per prey).
It does not say how each prey lies there. This works it out offline and checks it, the same numbers the game reads:

    python tools/water_bug_holds.py check    the table and pictures (references/water_bug_holds/)
    python tools/water_bug_holds.py write    the holds file the game reads (assets/antcolonies/holds/giant_water_bug.json)

The hold (my picks): every prey lies across the claws, head to the bug's left, upright in the bug's frame, its left flank
against the bug's beak with the beak stabbed GRIP_IN px into its side at the middle of its length (real water bugs stab
the prey's side and suck it out). Held by its flank, not its middle, so a thin tadpole and a fat froglet both touch the
beak and neither sinks into the bug's head; the prey reaches out in front of the bug as far as it is thick. It is rigid in
the frame of the `prey_socket` bone (a still child of the body), so it follows the body through `strike` and `hold_feed`
and the hang's tilt; the claws close on it in the clips.

Each prey is held in its own clip (the game's): a tadpole and a barb `struggle`, a tilapia fry `caught`, a snail `hide`
(in its shell), a young bullfrog `puff` then `death` (it has no held clip; my pick). Sizes: the smallest and the largest
each kind is taken at (the plan's limit: drawn no longer than 0.35 blocks).

Checked for each, over `hold_feed`'s loop and `strike` from its hold mark, a looping prey clip running along and a
one-shot at its end (held there for the meal; the frog's second going limp is not judged): the prey buried in the bug's head, body or wings
(flagged past 1 px), the beak tip inside the prey (the stab; flagged when out of it), and how near each front claw comes
to the prey (flagged when a claw is more than 3 px off: held in thin air). Model pixels of the bug (0.01 blocks each).
"""
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import anim_lab as lab  # noqa: E402

ROOT = HERE.parent
HOLD_FILE = ROOT / "savanna/src/main/resources/assets/antcolonies/holds/giant_water_bug.json"
OUT = ROOT / "references/water_bug_holds"

BUG = "giant_water_bug"
BONE = "prey_socket"
BUG_BLOCKS_PER_PX = 0.16 / 16          # Neon's MODEL_SCALE 0.160 over the geo's 16 px a unit
LONGEST = 0.35                         # the plan: prey drawn no longer than this (blocks)
GRIP_IN = 1.0                          # how far the beak goes into the prey's side (bug px)

# Each prey: blocks per model px at size 1 (its renderer's SCALE over 16), its held clip(s), the sizes it is taken at
# (the smallest; the largest is worked out from LONGEST) and the pose it is gripped by (its first clip's first frame, or
# the one it is held in longest: a young bullfrog puffs 2 s, then hangs limp in its death pose). The renderers: TadpoleRenderer, BarbRenderer, TilapiaRenderer,
# SnailEntity.MODEL_SCALE, BullfrogRenderer.
PREY = {
    "tadpole": {"bpx": 0.15 / 1.125 / 16, "clips": ["struggle"], "sizes": [1.0, 1.0]},
    "barb": {"bpx": 0.25 / 1.875 / 16, "clips": ["struggle"], "sizes": [0.85, 1.15]},
    "tilapia": {"bpx": 0.6 / 1.725 / 16, "clips": ["caught"], "sizes": [0.22, None]},
    "snail": {"bpx": 0.88 / 16, "clips": ["hide"], "sizes": [0.25, None]},
    "bullfrog": {"bpx": 0.8 / 2.5 / 16, "clips": ["puff", "death"], "sizes": [0.32, None], "grip": ("death", "end")},
}
SOLID = ("body", "pronotum", "head", "forewing_l", "forewing_r", "hindwing_l_in", "hindwing_l_out", "hindwing_r_in",
         "hindwing_r_out", "siphon_l", "siphon_r")
CLAWS = {"l1": ("leg_l1_tibia", "leg_l1_tarsus"), "r1": ("leg_r1_tibia", "leg_r1_tarsus")}
BEAK = "rostrum_tip"
# Prey across the claws: its forward (-z) to the bug's left (+x, the geo frame), its up the bug's up, so its left flank
# (+x: its own +x goes to the bone's +z, toward the bug) faces the bug's beak. Rows of a turn, the prey's own axes as the columns.
TURN = [[0.0, 0.0, -1.0], [0.0, 1.0, 0.0], [1.0, 0.0, 0.0]]
FLAGS = {"buried": 1.0, "beak_out": 0.0, "claw_off": 3.0}


def _sub(a, b):
    return tuple(x - y for x, y in zip(a, b))


def _dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def _mat(m, v):
    return tuple(sum(m[r][c] * v[c] for c in range(3)) for r in range(3))


class Box:
    """A posed cube: corner 0 and its three edges (the lab's corner order: +x is corner 4, +y corner 2, +z corner 1)."""
    def __init__(self, corners):
        self.o = corners[0]
        self.e = [_sub(corners[4], self.o), _sub(corners[2], self.o), _sub(corners[1], self.o)]
        self.n = [math.sqrt(_dot(e, e)) for e in self.e]

    def depth(self, p):
        """How deep a point is inside (0 outside or on a flat box)."""
        d = _sub(p, self.o)
        least = float("inf")
        for e, n in zip(self.e, self.n):
            if n < 1e-6:
                return 0.0
            a = _dot(d, e) / n
            if a <= 0 or a >= n:
                return 0.0
            least = min(least, a, n - a)
        return least

    def gap(self, p):
        """How far a point is outside (0 inside)."""
        d = _sub(p, self.o)
        s = 0.0
        for e, n in zip(self.e, self.n):
            a = _dot(d, e) / n if n > 1e-6 else 0.0
            out = -a if a < 0 else (a - n if a > n else 0.0)
            s += out * out
        return math.sqrt(s)


def _samples(corners):
    """A box's corners, face middles and middle (where a box buried in another shows)."""
    b = Box(corners)
    pts = list(corners)
    for i in range(3):
        for s in (0.0, 1.0):
            w = [0.5, 0.5, 0.5]
            w[i] = s
            pts.append(tuple(b.o[k] + sum(w[j] * b.e[j][k] for j in range(3)) for k in range(3)))
    pts.append(tuple(b.o[k] + 0.5 * sum(b.e[j][k] for j in range(3)) for k in range(3)))
    return pts


_MODELS, _CLIPS = {}, {}


def model(name):
    if name not in _MODELS:
        _MODELS[name] = lab.Model(name)
        _CLIPS[name] = lab.load_clips(name, _MODELS[name])
    return _MODELS[name]


def clip(name, c):
    model(name)
    return _CLIPS[name][c]


def socket_point():
    return tuple(model(BUG).by[BONE]["pivot"])


def length_px(name):
    pts = [p for _, cs, _ in model(name).cubes for p in cs]
    return max(p[2] for p in pts) - min(p[2] for p in pts)


def sizes(name):
    spec = PREY[name]
    small, big = spec["sizes"]
    if big is None:
        big = round(LONGEST / (length_px(name) * spec["bpx"]) - 0.005, 2)
    return [small] if big == small else [small, big]


def prey_grip(name):
    """The prey's grip in its own px: its left flank (the most x of its body: the side the turn puts against the beak), at
    the middle of its length and height, in the pose it is gripped by."""
    m = model(name)
    c_name, at = PREY[name].get("grip", (PREY[name]["clips"][0], 0.0))
    c = clip(name, c_name)
    cubes = m.posed(c.pose(c.length if at == "end" else at))
    pts = [p for _, cs, _ in cubes for p in cs]
    zs = [p[2] for p in pts]
    ys = [p[1] for p in pts]
    zmid, ymid = (min(zs) + max(zs)) / 2, (min(ys) + max(ys)) / 2
    # the flank: the most x of the boxes that cross the middle of its length and height (not a fin sticking out)
    near = [cs for _, cs, _ in cubes
            if min(p[2] for p in cs) <= zmid <= max(p[2] for p in cs) and min(p[1] for p in cs) <= ymid <= max(p[1] for p in cs)]
    x = max(p[0] for cs in (near or [c2 for _, c2, _ in cubes]) for p in cs)
    return (x, ymid, zmid)


def beak_tip_in_bone():
    """The beak's tip (its foremost point in hold_feed's first frame) in the socket bone's rest frame, GRIP_IN px back
    into the prey: where the grip goes."""
    bug = model(BUG)
    pose = clip(BUG, "hold_feed").pose(0.0)
    tip = _beak_tip(bug.posed(pose))
    o = bug.world(BONE, (0.0, 0.0, 0.0), pose)
    cols = [_sub(bug.world(BONE, e, pose), o) for e in ((1.0, 0, 0), (0, 1.0, 0), (0, 0, 1.0))]
    # the bone's turn is a rotation (no scale in the clips): back into its frame by the transpose
    v = _sub(tip, o)
    rest = tuple(_dot(v, cols[i]) for i in range(3))
    return (rest[0], rest[1], rest[2] + GRIP_IN)


def _beak_tip(cubes):
    """The beak's tip: the middle of its four foremost corners."""
    corners = sorted((p for bn, cs, _ in cubes if bn == BEAK for p in cs), key=lambda p: p[2])[:4]
    return tuple(sum(p[i] for p in corners) / 4 for i in range(3))


def hold_spec(name):
    """A prey's hold, and for the game its size: 'bpx' (blocks a model px at size 1, its renderer's scale) and 'length'
    (blocks drawn at size 1), so the bug takes only prey drawn no longer than the file's 'longest' (the sizes checked here)."""
    return {"tips": [round(v, 4) for v in beak_tip_in_bone()], "turn": TURN, "grip": [round(v, 4) for v in prey_grip(name)],
            "bpx": round(PREY[name]["bpx"], 8), "length": round(length_px(name) * PREY[name]["bpx"], 4)}


def placed(name, size, bug_pose, prey_pose, spec):
    """The prey's posed cubes in the bug's model frame, as the game draws it."""
    bug, prey = model(BUG), model(name)
    k = PREY[name]["bpx"] * size / BUG_BLOCKS_PER_PX
    tips, grip = spec["tips"], spec["grip"]
    out = []
    for bn, cs, colours in prey.posed(prey_pose):
        world = []
        for p in cs:
            q = _mat(TURN, tuple(k * v for v in _sub(p, grip)))
            world.append(bug.world(BONE, tuple(t + v for t, v in zip(tips, q)), bug_pose))
        out.append((bn, world, colours))
    return out


def judge(name, size, bug_clip, t, prey_clip, pt, spec):
    bug = model(BUG)
    bug_pose = clip(BUG, bug_clip).pose(t)
    prey_pose = clip(name, prey_clip).pose(pt)
    bug_cubes = bug.posed(bug_pose)
    prey_cubes = placed(name, size, bug_pose, prey_pose, spec)
    prey_boxes = [Box(cs) for _, cs, _ in prey_cubes]
    buried, where = 0.0, ""
    for bn, cs, _ in bug_cubes:
        if bn not in SOLID:
            continue
        box = Box(cs)
        for _, pcs, _ in prey_cubes:
            for p in _samples(pcs):
                d = box.depth(p)
                if d > buried:
                    buried, where = d, bn
    beak = 0.0
    tip = _beak_tip(bug_cubes)
    for bn, cs, _ in bug_cubes:
        if bn == BEAK:
            for p in cs:
                beak = max(beak, max(b.depth(p) for b in prey_boxes))
    claws = {}
    for key, bones in CLAWS.items():
        claws[key] = min(b.gap(p) for bn, cs, _ in bug_cubes if bn in bones for p in _samples(cs) for b in prey_boxes)
    return {"buried": buried, "where": where, "beak": beak, "claws": claws, "bug": bug_cubes, "prey": prey_cubes,
            "tip": tip}


def runs():
    for name, spec in PREY.items():
        for size in sizes(name):
            yield name, size


def times():
    for t in [i * 0.2 for i in range(12)]:
        yield "hold_feed", round(t, 2)
    for t in (0.2, 0.3, 0.4, 0.45):
        yield "strike", t


def check():
    OUT.mkdir(parents=True, exist_ok=True)
    flagged = 0
    print(f"the beak's tip in the socket bone's frame (bug px, {GRIP_IN} px into the prey): "
          f"{[round(v, 2) for v in beak_tip_in_bone()]}; the socket {socket_point()}")
    for name, size in runs():
        spec = hold_spec(name)
        long_b = length_px(name) * PREY[name]["bpx"] * size
        worst = {"buried": (0.0, "", ""), "beak": (9.0, ""), "claws": {k: (0.0, "") for k in CLAWS}}
        for prey_clip in PREY[name]["clips"]:
            pc = clip(name, prey_clip)
            for bug_clip, t in times():
                pt = (t * 1.3) % pc.length if pc.loop else pc.length    # a one-shot is held at its end
                r = judge(name, size, bug_clip, t, prey_clip, pt, spec)
                at = f"{bug_clip} {t:.2f} ({prey_clip})"
                if r["buried"] > worst["buried"][0]:
                    worst["buried"] = (r["buried"], r["where"], at)
                if r["beak"] < worst["beak"][0]:
                    worst["beak"] = (r["beak"], at)
                for k, g in r["claws"].items():
                    if g > worst["claws"][k][0]:
                        worst["claws"][k] = (g, at)
        bad = []
        if worst["buried"][0] > FLAGS["buried"]:
            bad.append("buried")
        if worst["beak"][0] <= FLAGS["beak_out"]:
            bad.append("beak out")
        for k, (g, _) in worst["claws"].items():
            if g > FLAGS["claw_off"]:
                bad.append(f"claw {k} off")
        flagged += bool(bad)
        print(f"{name} size {size:.2f} ({long_b:.2f} blocks long): buried in the bug {worst['buried'][0]:.1f} px "
              f"({worst['buried'][1] or '-'}, {worst['buried'][2] or '-'}); beak in it at least {worst['beak'][0]:.1f} px "
              f"({worst['beak'][1]}); claws farthest off "
              + ", ".join(f"{k} {g:.1f} px ({a})" for k, (g, a) in worst["claws"].items())
              + (f"  FLAGGED: {', '.join(bad)}" if bad else ""))
        picture(name, size, spec)
    print(f"water_bug_holds: {flagged} hold(s) flagged; pictures in {OUT.relative_to(ROOT)}")
    return flagged


def picture(name, size, spec):
    views = [lab.VIEWS["side"], lab.VIEWS["front"], lab.VIEWS["three"], lab.VIEWS["top"]]
    moments = [("strike", 0.2), ("hold_feed", 0.0), ("hold_feed", 1.2)]
    cell = 260
    canvas = lab.Canvas(cell * len(views), cell * len(moments) + 30)
    canvas.text(6, 6, f"{name} {size:.2f} held by the water bug", scale=2)
    prey_clip = PREY[name].get("grip", (PREY[name]["clips"][0],))[0]     # the pose it is held in longest
    pc = clip(name, prey_clip)
    for row, (bug_clip, t) in enumerate(moments):
        r = judge(name, size, bug_clip, t, prey_clip, (t * 1.3) % pc.length if pc.loop else pc.length, spec)
        cubes = r["bug"] + r["prey"]
        for col, view in enumerate(views):
            # frame the head, the claws and the prey: the oars' far tips left out of the fit
            near = [view.project(p) for bn, cs, _ in cubes if not bn.startswith(("leg_l2", "leg_r2", "leg_l3", "leg_r3"))
                    for p in cs]
            bounds = ((min(a for a, _, _ in near), max(a for a, _, _ in near)),
                      (min(b for _, b, _ in near), max(b for _, b, _ in near)))
            frame = lab.Frame(canvas, (col * cell, 30 + row * cell, cell, cell), view, bounds)
            frame.boxes(r["bug"])
            frame.boxes(r["prey"], tint=(200, 60, 40))
            canvas.text(col * cell + 4, 30 + row * cell + 4, f"{view.title} {bug_clip} {t:.1f}", scale=1)
    canvas.save(str(OUT / f"hold_{name}_{size:.2f}.png"))


def write():
    data = {"about": ("How the giant water bug holds its prey in its claws (tools/water_bug_holds.py write, never by hand): "
                      "each prey rigid in the frame of the bug's '" + BONE + "' bone, its 'grip' (prey px, its left "
                      "flank at the middle of its length) at 'tips' (bug px, the beak's tip " + str(GRIP_IN) + " px into "
                      "it), turned by 'turn' (rows; the prey's own axes as the columns: across the claws, head to the "
                      "bug's left). Geo frame (x to the animal's left), model px at size 1. 'bpx' and 'length' say each prey's drawn "
                      "size (blocks a px, blocks long at size 1); the bug takes none drawn longer than 'longest' blocks."),
            "bone": BONE, "longest": LONGEST, "prey": {name: hold_spec(name) for name in PREY}}
    HOLD_FILE.parent.mkdir(parents=True, exist_ok=True)
    with open(HOLD_FILE, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=1)
        f.write("\n")
    print(f"wrote {HOLD_FILE.relative_to(ROOT)}")


if __name__ == "__main__":
    what = sys.argv[1] if len(sys.argv) > 1 else "check"
    if what == "write":
        write()
    else:
        sys.exit(1 if check() else 0)
