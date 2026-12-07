"""Two impala rams spar: the duet impala_spar, made from Neon's horn_butt and spar_lock (2026-12-06; the impala plan's
step 3, part A, docs/plans/impala-game.md, "Step 3, the rams"). Claude made it; Neon is asked only if the clips cannot
be made to meet.

Real impala rams spar face to face: a clash, horns locked, heads down, pushing and twisting, then they break apart;
in a real fight the loser wheels round and runs. Fun first (an animal, not a colony insect): Neon's clips as they are,
put together on one stage.

The stage (tools/duets.py; px, a sixteenth of a block; +x the stage's left, -z its front): A (the winner, the herd ram
in a fight) stands at (-1.25, +25) facing -z, B at (+1.25, -25) facing +z: 50 px between their feet, set sideways by
2.5 px. Measured (python tools/impala_spar.py gap): at 50 px with heads down the horns cross over about two thirds of
their length and touch no head, ear or neck; the 2.5 px sideways puts each ram's horn prongs beside the other's (no
horn through a horn: 10 points within a tenth of a px over the whole clip, against 304 square on). B plays every part
mirrored (left for right): the spar's sway twists both heads the same way in the world, so the locked horns stay
locked.

The parts (ticks at 20 a second; every number my pick):
  butt    horn_butt as Neon made it (17 ticks): both drop their heads at once, the horns clash at tick 4 (beat clash)
  down    spar_lock 0 to 0.4 s: heads down into the lock (beat lock)
  push    spar_lock 0.4 to 2.0 s, its two shoves at 1.0 and 1.8 s (beats shove); played 1 to 3 times, every second one
          mirrored (Neon's 0.4 s pose is the mirror of its 2.0 s one, within 2.2 degrees: eased over 4 ticks), the pair
          rocking ROCK px one way and back with the shoves
  up      spar_lock 2.0 to 2.4 s (mirrored after an even count): both spring back up standing (beat part)
  lose    (impala_spar_lose_n) B wheels away to its right on a TURN px curve at a trot, its legs keeping to its own
          trot's stride, then breaks into its gallop straight away from A (beat flee); A stands (idle) and watches

Duets (A always the winner): impala_spar_1, impala_spar_2 (play: 1 or 2 pushes, both part standing),
impala_spar_lose_1 to _3 (a rival seen off: 1 to 3 pushes, then B runs). The exit clip of B in the lose ones is its
gallop: the game gallops it away from there.

python tools/impala_spar.py gap [G ...]   horns against heads with two locked rams G px apart (and sideways)
python tools/impala_spar.py game          the clips into impala.animation.json, the duets into the body plan; then
                                          python tools/duets.py write impala
python tools/impala_spar.py page          the key poses page, references/impala_spar_viewer.html
"""
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))

import anim_lab as lab  # noqa: E402
from model_parts import dump_json  # noqa: E402

ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
ANIM_FILE = ASSETS / "animations/entity/impala.animation.json"
PLAN_FILE = ASSETS / "body_plans/impala.json"

GAP = 50.0          # px between the two rams' feet, locked
SIDE = 2.5          # px sideways between them (the horn prongs side by side)
ROCK = 1.5          # px the pair rocks each way with a shove
TURN = 16.0         # px: the loser's wheel's radius
TROT, GALLOP = 40.0, 64.0     # px a second: the trot's and the gallop's own ground speed at play speed 1 (the plan's walks)
CLASH = 4           # the butt's tick where the horns meet

_RAW = json.loads(ANIM_FILE.read_text(encoding="utf-8"))["animations"]
_CLIPS = {n: lab.Clip(n, _RAW[n]) for n in ("idle", "horn_butt", "spar_lock", "trot", "gallop")}


# --- poses: {bone: [rot, pos]} ---------------------------------------------------------------------------------------
def _pose(name, t):
    c = _CLIPS[name]
    return {b: [list(r), list(p)] for b, (r, p, _s) in c.pose(t).items()}


def _swap(b):
    for x, y in (("_fl_", "_fr_"), ("_hl_", "_hr_")):
        if x in b:
            return b.replace(x, y)
        if y in b:
            return b.replace(y, x)
    if b.endswith("_l"):
        return b[:-2] + "_r"
    if b.endswith("_r"):
        return b[:-2] + "_l"
    return b


def mirror(p):
    """Left for right: the left bones' moves on the right ones, every turn about the up and front axes the other way."""
    return {_swap(b): [[r[0], -r[1], -r[2]], [-q[0], q[1], q[2]]] for b, (r, q) in p.items()}


def _mix(p, q, w):
    """p eased toward q by w (0 to 1), channel by channel (small differences only: Euler angles mixed straight)."""
    out = {}
    for b in set(p) | set(q):
        a = p.get(b, q.get(b))
        c = q.get(b, p.get(b))
        out[b] = [[x + (y - x) * w for x, y in zip(a[i], c[i])] for i in range(2)]
    return out


def _ease(f):
    f = max(0.0, min(1.0, f))
    return f * f * (3 - 2 * f)


def _offset(p, d, w):
    """p plus the difference d (a pose minus a pose) times w."""
    return {b: [[x + y * w for x, y in zip(v[i], d.get(b, [[0, 0, 0], [0, 0, 0]])[i])] for i in range(2)] for b, v in p.items()}


def _diff(p, q):
    return {b: [[x - y for x, y in zip(p[b][i], q[b][i])] for i in range(2)] for b in p if b in q}


# --- the spar, tick by tick ------------------------------------------------------------------------------------------
def spar(pushes, lose=False):
    """A's frames and the pair's rock (stage z shift) a tick, and the beats: ([pose], [shift], {tick: name}, up_end)."""
    frames, shift, beats = [], [], {}
    for k in range(17):                                       # the butt
        frames.append(_pose("horn_butt", k / 20.0))
        shift.append(0.0)
    beats[CLASH] = "clash"
    for k in range(9):                                        # down into the lock (its 0 is the butt's standing end)
        p = _pose("spar_lock", k / 20.0)
        frames.append(p)
        shift.append(0.0)
    beats[len(frames) - 1] = "lock"
    s0 = 0.0
    for i in range(pushes):
        flip = i % 2 == 1
        last = lose and i == pushes - 1
        first = _pose("spar_lock", 0.4)
        first = mirror(first) if flip else first
        seam = _diff(frames[-1], first)                       # (Neon's 0.4 s pose against its 2.0 s one's mirror)
        a, b = (ROCK, -ROCK) if flip else (-ROCK, ROCK)       # (the first shove: the even pushes A's, the odd B's)
        if last:
            a, b = ROCK, -2 * ROCK                            # the last push of a fight: B shoves, A drives him back
        for k in range(1, 33):
            u = k / 20.0
            p = _pose("spar_lock", 0.4 + u)
            p = mirror(p) if flip else p
            frames.append(_offset(p, seam, 1.0 - _ease(k / 4.0)))
            if u <= 0.6:
                s = s0 + (a - s0) * _ease(u / 0.6)
            elif u <= 1.4:
                s = a + (b - a) * _ease((u - 0.6) / 0.8)
            else:
                s = b + ((b if last else 0.0) - b) * _ease((u - 1.4) / 0.2)
            shift.append(s)
            if k in (12, 28):
                beats[len(frames) - 1] = "shove"
        s0 = shift[-1]
    flip = pushes % 2 == 0
    beats[len(frames) - 1] = "part"
    for k in range(1, 9):                                     # up, standing
        p = _pose("spar_lock", 2.0 + k / 20.0)
        frames.append(mirror(p) if flip else p)
        shift.append(s0)
    return frames, shift, beats


def _legs_gap(p, q):
    """How far apart two poses' legs are (the largest turn difference, degrees)."""
    return max(abs(x - y) for b in p if b.startswith("leg_") and b in q for x, y in zip(p[b][0], q[b][0]))


def wheel():
    """The loser's run (B's frames in its own sense, its stage path from where it stands facing +z, its yaw): a trot
    round to its right on a TURN px curve, its legs at the trot's own stride, then its gallop straight on, from the
    gallop's moment nearest the trot's legs then."""
    frames, path = [], []
    x, z, yaw, dist = 0.0, 0.0, 180.0, 0.0
    up = _pose("spar_lock", 2.4)                              # (standing: the spar's end, either way round)
    k, since, phase, at = 0, None, 0.0, 0.0
    while since is None or k - since <= 6:
        t = k / 20.0
        trot = _pose("trot", (dist / (TROT * 0.65) % 1.0) * 0.65)
        if since is None:
            v = TROT * _ease(t / 0.35)
            p = _mix(up, trot, _ease(t / 0.25))
        else:
            v = TROT + (GALLOP - TROT) * _ease((k - since) / 6.0)
            gal = _pose("gallop", ((phase + (dist - at) / (GALLOP * 0.6)) % 1.0) * 0.6)
            p = _mix(trot, gal, _ease((k - since) / 4.0))
        frames.append(p)
        path.append((x, z, yaw))
        if since is None:
            yaw = max(0.0, yaw - math.degrees(v * 0.05 / TURN))
        r = math.radians(yaw)
        x += math.sin(r) * v * 0.05
        z += -math.cos(r) * v * 0.05
        dist += v * 0.05
        k += 1
        if since is None and yaw <= 5.0:
            since, at = k, dist
            now = _pose("trot", (dist / (TROT * 0.65) % 1.0) * 0.65)
            phase = min((i / 60.0 for i in range(60)), key=lambda f: _legs_gap(now, _pose("gallop", f * 0.6)))
    return frames, path


# --- the duets -------------------------------------------------------------------------------------------------------
def duet(pushes, lose):
    """(A's frames, A's track, B's frames, B's track, beats {tick: name})."""
    frames, shift, beats = spar(pushes, lose)
    ax, az, bx, bz = -SIDE / 2, GAP / 2, SIDE / 2, -GAP / 2
    fa = list(frames)
    fb = [mirror(p) for p in frames]
    ta = [(ax, az + s, 0.0) for s in shift]
    tb = [(bx, bz + s, 180.0) for s in shift]
    if lose:
        wf, wp = wheel()
        beats[len(fa)] = "flee"
        x0, z0 = tb[-1][0], tb[-1][1]
        idle_at = 0.0
        for p, (x, z, yaw) in zip(wf[1:], wp[1:]):
            fb.append(p)
            tb.append((x0 + x, z0 + z, yaw))
            fa.append(_mix(frames[-1], _pose("idle", idle_at), _ease(idle_at / 0.25)))
            idle_at += 0.05
            ta.append(ta[-1])
    return fa, ta, fb, tb, beats


DUETS = {"impala_spar_1": (1, False), "impala_spar_2": (2, False),
         "impala_spar_lose_1": (1, True), "impala_spar_lose_2": (2, True), "impala_spar_lose_3": (3, True)}


def _clip(frames, track):
    n = len(frames) - 1
    length = n / 20.0
    bones = {}
    for k, p in enumerate(frames):
        key = f"{k / 20.0:.4f}".rstrip("0").rstrip(".") or "0"
        for b, (r, q) in p.items():
            ch = bones.setdefault(b, {})
            ch.setdefault("rotation", {})[key] = [round(v, 3) for v in r]
            if any(abs(v) > 1e-6 for v in q) or "position" in _RAW["spar_lock"]["bones"].get(b, {}):
                ch.setdefault("position", {})[key] = [round(v, 3) for v in q]
    rows = " ".join(f"{k / 20.0:.4f} {x:.3f} {z:.3f} {yaw:.3f}" for k, (x, z, yaw) in enumerate(track))
    return {"animation_length": round(length, 4), "bones": bones, "timeline": {"0": f"stage root {rows}"}}


def clip_names(name):
    tail = name[len("impala_spar_"):]
    return f"spar_a_{tail}", f"spar_b_{tail}"


def spec(name, pushes, lose, beats):
    ca, cb = clip_names(name)
    out = {
        "about": (f"Two rams spar: the clash, {pushes} push{'es' if pushes > 1 else ''} locked, and they part"
                  + ("; then B wheels away at a trot into its gallop (a rival seen off: A, the herd ram, always wins)"
                     if lose else " standing (play)") + ". Made by tools/impala_spar.py from Neon's horn_butt and spar_lock."),
        "partner": "impala",
        "clip_a": ca,
        "clip_b": cb,
        "size_a": 1.0,
        "size_b": 1.0,
        "arena_radius": 76.0 if lose else 48.0,
        "water_ok": False,
        "entry_clip": "idle",
        "exit_clip": "idle",
        "soft_bones": [],
        "beats": [],
    }
    if lose:
        out["exit_clip_b"] = "gallop"
    for tick, b in sorted(beats.items()):
        if b == "clash":
            out["beats"].append({"t": tick / 20.0, "name": b, "kind": "contact", "bone_a": "horns", "bone_b": "horns",
                                 "max_gap": 1.0})
        else:
            out["beats"].append({"t": tick / 20.0, "name": b, "kind": "event"})
    return out


def game():
    data = json.loads(ANIM_FILE.read_text(encoding="utf-8"))
    plan = json.loads(PLAN_FILE.read_text(encoding="utf-8"))
    duets = plan.setdefault("duets", {})
    duets["about"] = ("Two rams sparring (docs/plans/impala-game.md, step 3): play spars between rams of one herd, and the "
                      "herd ram seeing off a rival, made by tools/impala_spar.py from Neon's horn_butt and spar_lock.")
    for name, (pushes, lose) in DUETS.items():
        fa, ta, fb, tb, beats = duet(pushes, lose)
        ca, cb = clip_names(name)
        data["animations"][ca] = _clip(fa, ta)
        data["animations"][cb] = _clip(fb, tb)
        duets[name] = spec(name, pushes, lose, beats)
        print(f"{name}: {len(fa) - 1} ticks, beats {sorted(beats.items())}")
    dump_json(ANIM_FILE, data)
    with open(PLAN_FILE, "w", encoding="utf-8", newline="\n") as f:
        json.dump(plan, f, indent=1)
        f.write("\n")
    print("now: python tools/duets.py write impala; python tools/clip_check.py impala --duet 'impala_spar*'")


# --- measuring the gap -----------------------------------------------------------------------------------------------
def gap(gs):
    import clip_check as cc
    import motion_kit as mk
    a = cc.Animal("impala")
    model = a.model

    def placed(pose, feet, yaw):
        d, left = mk.stage_vectors(yaw)
        tup = {b: (tuple(r), tuple(q), (1, 1, 1)) for b, (r, q) in pose.items()}
        return [(bn, [cc.place_point(feet, d, left, 1.0, 0.0, p) for p in cs], c) for bn, cs, c in model.posed(tup)]

    for g in gs:
        for side in (0.0, SIDE):
            worst, n = {}, 0
            for k in range(0, 49, 2):
                p = _pose("spar_lock", k / 20.0)
                pa = placed(p, (-side / 2, g / 2), 0.0)
                pb = cc.Boxes(placed(mirror(p), (side / 2, -g / 2), 180.0))
                for bn, q in cc.with_edges_all(pa):
                    d, hit = pb.where(q)
                    if hit and d > 0.1:
                        n += 1
                        worst[f"{bn} in {hit}"] = max(worst.get(f"{bn} in {hit}", 0.0), round(d, 2))
            print(f"gap {g:g} px, sideways {side:g}: {n} points in the other ram; {worst or 'none'}")


def page():
    import viewer_page
    from fang_compare import look
    import base64
    golden = dict(look("impala"))
    golden["texture"] = "data:image/png;base64," + base64.b64encode((ASSETS / "textures/entity/impala_golden.png").read_bytes()).decode()
    data = {"look": look("impala"), "lookB": golden, "idle": _RAW["idle"], "duets": {}}
    for name, (pushes, lose) in DUETS.items():
        fa, ta, fb, tb, beats = duet(pushes, lose)
        data["duets"][name] = {"a": _clip(fa, ta), "b": _clip(fb, tb), "ta": ta, "tb": tb,
                               "beats": [{"t": k / 20.0, "name": b} for k, b in sorted(beats.items())],
                               "len": (len(fa) - 1) / 20.0}
    viewer_page.build("impala_spar.template.html", data, ROOT / "references/impala_spar_viewer.html")


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "gap"
    if cmd == "game":
        game()
    elif cmd == "page":
        page()
    else:
        gap([float(a) for a in sys.argv[2:]] or [GAP])
