"""The life in the honey badger's climbing clips: what his back, head and tail do while his paws climb
(docs/plans/soft-spine.md, step 4; the user, 2026-12-12: "lets start step 4").

The clips (tools/badger_clips.py) were made with his spine held still: his paws moved and his body slid along over them.
This adds the moves a climbing badger's back makes, read from his own paws, so one rule gives every clip its own:

  the sway     his shoulders turn with the front paw that reaches (that shoulder goes the way its paw goes) and his hips
               with the hind foot that steps, a moment apart, so his middle bends to one side and then the other
  the roll     his shoulder dips over the front paw that reaches (no more than 4 degrees: it lifts the other shoulder, and
               on a limb that front leg is nearly straight already; a bob of his body did the same and is left out)
  the arch     up a trunk his back rounds off the bark as his hind feet come up under him, and straightens in the push
  the head     held steady where the clip had it: his neck takes up what his shoulders do
  the tail     follows his hips a few ticks late, each piece later and wider than the one before

His paws stay exactly where the clip put them: each leg is solved again to its paw from the moved shoulder or hip.
Nothing is pushed past a check: where a move would break one the clip passes today (an elbow folded too far, his belly in
the bark), it is eased off round that tick (eased) till it does not.

A clip played backward (backing down the limb, the haul down) plays this backward too, so his tail goes first: he is
going that way.
"""
import copy
import math

import badger_clips as K
from badger_clips import LEGS, P, PX, TAGS, cross, dot, mat_mul, mat_vec, sc, smoothstep, transpose, vadd, vlen, vsub
from model_parts import euler, rot

# My picks, tuned by eye from the pictures. "cling" up and down the bark, "stand" along a limb; degrees, px and ticks.
LIFE = {
    "cling": {"chest": 8.0, "hips": 7.0, "chest_late": 1.0, "hips_late": 1.0},
    "stand": {"chest": 8.5, "hips": 7.0, "chest_late": 3.0, "hips_late": 1.0},
    "roll": 4.0,
    "round": (4.0, -6.0),   # up a trunk, fully gathered: his chest's and his hips' nod, and his body off the bark (px)
    "lift": 0.6,
    "soft": 1.6,          # each move is smoothed this many ticks (a Gauss curve), so none starts or stops sharply
    "step": 1.5,          # a paw stepping at least this far against his body (px) moves him fully, a small shift less
    "gather": (14.5, 10.5),   # hind feet this far behind the front paws (px): his back straight, and fully rounded
    "head": 0.85,         # how much of his shoulders' move his neck takes up (1: his head does not move at all)
    "neck_most": 20.0,    # and the most it bends for it, degrees
    "tail": ((2.0, 1.2), (4.0, 1.6), (6.0, 2.0)),   # each tail piece: how late, and how far against his hips' turn
    "blend": 8,           # ticks over which a clip's end comes round to the loop it joins
}


# --- reading his paws -------------------------------------------------------------------------------------------------
def rel_z(tk, t):
    """Paw t's place along him (px; his head is -z) at a baked tick."""
    return mat_vec(transpose(tk["m"]), vsub(tk["paws"][t]["wrist"], tk["at"]))[2] / PX


def signals(ticks, ups):
    """What his paws do at each tick of a run of baked ticks (ups: the world's up in each tick's shape frame): the front
    paws' step (left minus right, forward plus), the hind feet's, the front paws' reach (left minus right, either way),
    the gather, and how much he stands (0 on the bark, 1 on a limb)."""
    n = len(ticks)
    z = {t: [rel_z(tk, t) for tk in ticks] for t in TAGS}
    step = {t: [0.0] * n for t in TAGS}
    for t in TAGS:
        up = [not tk["paws"][t]["holds"] and not tk["paws"][t].get("loose") for tk in ticks]
        i = 0
        while i < n:
            if not up[i]:
                i += 1
                continue
            a = i
            while i < n and up[i]:
                i += 1
            b = i   # in the air a to b - 1: lifted at a - 1, down at b
            far = z[t][max(0, a - 1)] - z[t][min(n - 1, b)]
            k = max(-1.0, min(1.0, far / LIFE["step"]))
            for j in range(a, b):
                step[t][j] = k * math.sin(math.pi * (j - a + 1) / (b - a + 1))
    out = []
    for j in range(n):
        s = {t: step[t][j] for t in TAGS}
        d = (z["hl"][j] + z["hr"][j] - z["fl"][j] - z["fr"][j]) / 2
        stand = smoothstep(0.35, 0.75, sum(r[1] * u for r, u in zip(ticks[j]["m"], ups[j])))
        out.append({"front": s["fl"] - s["fr"], "hind": s["hl"] - s["hr"], "reach": abs(s["fl"]) - abs(s["fr"]),
                    "gather": 1.0 - smoothstep(LIFE["gather"][1], LIFE["gather"][0], d), "stand": stand})
    return out


def smoothed(v, i, late=0.0):
    """The run of numbers v at tick i - late, smoothed (its ends held)."""
    s, x = LIFE["soft"], i - late
    lo, hi = math.floor(x - 4 * s), math.ceil(x + 4 * s)
    tot = acc = 0.0
    for j in range(lo, hi + 1):
        w = math.exp(-0.5 * ((j - x) / s) ** 2)
        acc += w * v[max(0, min(len(v) - 1, j))]
        tot += w
    return acc / tot


def moves(sig, i, unit):
    """What his body does at tick i of a run of signals: his chest's and hips' turn to the side and his chest's roll
    (degrees), how far his back is rounded (0 to 1) and how far his body is lifted (px). unit: the smoothed size of a
    limb step's signal (so LIFE's degrees are what the limb walk reaches)."""
    get = lambda k, late=0.0: smoothed([s[k] for s in sig], i, late)
    st = get("stand")
    c, s = LIFE["cling"], LIFE["stand"]
    mix = lambda k: c[k] + (s[k] - c[k]) * st
    g = get("gather") * (1.0 - st)
    return {"chest": mix("chest") * get("front", mix("chest_late")) / unit,
            "hips": mix("hips") * get("hind", mix("hips_late")) / unit,
            "roll": LIFE["roll"] * get("reach") / unit, "round": g, "lift": LIFE["lift"] * g}


KEYS = ("chest", "hips", "roll", "round", "lift", "t1", "t2", "t3", "r1", "r2", "r3")


def curve(sig, unit):
    """moves at every tick, with his hips' own turn and rounding as each tail piece takes it later (t1 to t3 the turns,
    r1 to r3 the rounding)."""
    ms = [moves(sig, i, unit) for i in range(len(sig))]

    def at(k, x):   # between two ticks, the ends held
        x = max(0.0, min(len(ms) - 1.0, x))
        a = min(int(x), len(ms) - 2) if len(ms) > 1 else 0
        b = min(a + 1, len(ms) - 1)
        return ms[a][k] + (ms[b][k] - ms[a][k]) * (x - a)
    for i, m in enumerate(ms):
        for j, (late, wide) in enumerate(LIFE["tail"]):
            m["t%d" % (j + 1)] = wide * at("hips", i - late)
            m["r%d" % (j + 1)] = at("round", i - late)
    return ms


# --- moving him -------------------------------------------------------------------------------------------------------
def least_turn(a, b, most):
    """The least turn taking way a to way b, at most most degrees."""
    c = cross(a, b)
    if vlen(c) < 1e-9:
        return euler([0.0, 0.0, 0.0])
    return K.euler_axis(c, min(most, math.degrees(math.atan2(vlen(c), dot(a, b)))))


def turn_to(D, pose, bone, under):
    """The bone's own turn (file degrees) that gives it the turn D (a matrix in his frame) on a bone turned under."""
    pose[bone] = dict(pose.get(bone, {}), rotation=rot(mat_mul(transpose(under), D)))


def lively(badger, tk, m, gain=1.0):
    """A baked tick with his body moved by m (moves), gain of it: its frame, his bones and each leg solved again to its
    paw (a paw hanging loose swings with his body). A new tick."""
    rig = badger.rig
    v = {k: gain * m[k] for k in KEYS}
    cols = [list(c) for c in zip(*tk["m"])]
    fr0 = P.Frame(list(tk["at"]), *cols)
    fr = P.Frame(vadd(fr0.at, sc(fr0.to_world([0.0, 1.0, 0.0]), v["lift"] * PX)), *cols)
    pose0, pose = tk["pose"], copy.deepcopy(tk["pose"])
    own = lambda b: pose0.get(b, {}).get("rotation", [0.0, 0.0, 0.0])
    # his chest and hips turned against his waist, about the joints: the round as much as the pose has not already
    to_c, to_h = LIFE["round"]
    nod_c, nod_h = v["round"] * max(0.0, to_c - own("chest")[0]), v["round"] * min(0.0, to_h - own("hips")[0])
    pose["chest"] = dict(pose.get("chest", {}), rotation=rot(mat_mul(euler([nod_c, v["chest"], v["roll"]]),
                                                                     euler(own("chest")))))
    pose["hips"] = dict(pose.get("hips", {}), rotation=rot(mat_mul(euler([nod_h, v["hips"], 0.0]), euler(own("hips")))))
    # his head steady: the neck aims it back at where the clip had it, the head keeps the turn it had there
    k = LIFE["head"]
    H0, RH0 = rig.bone_world(pose0, "head")
    N0, RN0 = rig.bone_world(pose0, "neck")
    N1, RN1 = rig.bone_world(pose, "neck")
    way = vsub(H0, N0)   # from his neck's joint to his head's: as the clip had it, and to where his head was, from where
    want = vsub(vsub(H0, [0.0, v["lift"], 0.0]), N1)   # the joint is now (his frame lifted under it)
    D = least_turn(way, vadd(sc(way, 1.0 - k), sc(want, k)), LIFE["neck_most"])
    turn_to(mat_mul(D, K.slerp(RN1, RN0, k)), pose, "neck", rig.bone_world(pose, "chest")[1])
    now = rig.bone_world(pose, "neck")[1]
    carried = mat_mul(now, euler(own("head")))
    turn_to(K.slerp(carried, RH0, k), pose, "head", now)
    # his tail: each piece turned to the side by what his hips were turned a few ticks ago
    last_y, last_r = v["hips"], nod_h
    for j, b in enumerate(("tail_1", "tail_2", "tail_3")):
        y, r = v["t%d" % (j + 1)], (nod_h / v["round"] if v["round"] > 1e-6 else 0.0) * v["r%d" % (j + 1)]
        pose[b] = dict(pose.get(b, {}), rotation=rot(mat_mul(euler([r - last_r, y - last_y, 0.0]), euler(own(b)))))
        last_y, last_r = y, r
    # his legs: each solved to its paw again from where its shoulder or hip now is
    paws = {t: dict(p) for t, p in tk["paws"].items()}
    legs = K.leg_bones()
    loose = [t for t in TAGS if paws[t].get("loose")]
    bones = {b: ch for b, ch in pose.items() if b not in legs}
    swinging = [t for t in TAGS if not paws[t]["holds"] and t not in loose]
    solved = K.pose_on(badger, fr, bones, paws, tk["poles"], swinging)
    for t in loose:
        for b in LEGS[t]:
            solved[b] = copy.deepcopy(pose0[b])
        w, R = rig.bone_world(solved, LEGS[t][2])
        paws[t].update(wrist=fr.world(w), R=mat_mul(fr.m, R))
    return dict(tk, at=fr.at, pose=solved, paws=paws)


# --- every clip -------------------------------------------------------------------------------------------------------
def faults(tree, badger, S, tk):
    """A baked tick's failing checks on the standard tree where its clip was made: {(check, paw): how far past}."""
    one = K.lay({"name": "", "ticks": [tk], "advance": None}, S)[0]
    rows = K.check_tick(tree, badger, one["frame"], one["pose"], one["paws"], {}, one["air"])
    return {(r["what"], r.get("paw") if r["what"] != "body in the wood" else ""): K.excess(r) for r in rows if not r["ok"]}


def eased(tree, badger, S, ticks, ms, loop, name):
    """The clip's ticks with their moves, eased off round each tick where a check the clip passes today would fail:
    (the new ticks, how much of the moves each kept, what there is to say)."""
    n, said = len(ticks), []
    was = [faults(tree, badger, S, tk) for tk in ticks]
    gain = [1.0] * n
    made = [lively(badger, tk, m) for tk, m in zip(ticks, ms)]
    todo = set(range(n))
    for turn in range(36):
        bad = {}
        for i in sorted(todo):
            got = faults(tree, badger, S, made[i])
            new = {k: v for k, v in got.items() if v > was[i].get(k, 0.0) + 0.02 or k not in was[i]}
            if new:
                bad[i] = new
        if turn == 0 and bad:
            kinds = {}
            for new in bad.values():
                for k in new:
                    kinds[k] = kinds.get(k, 0) + 1
            said.append("   %s: %d of %d ticks would fail a check they pass (%s)" % (
                name, len(bad), n, ", ".join("%s %s %d" % (k[0], k[1], c) for k, c in sorted(kinds.items()))))
        if not bad:
            break
        old = list(gain)
        for i in bad:
            for d in range(-6, 7):
                j = (i + d) % n if loop else i + d
                if 0 <= j < n:
                    gain[j] = min(gain[j], old[j] * (1.0 - 0.12 * math.exp(-0.5 * (d / 2.5) ** 2)))
        todo = {j for j in range(n) if gain[j] < old[j]}
        for j in todo:
            made[j] = lively(badger, ticks[j], ms[j], gain[j])
    else:
        said.append("   %s: %d ticks still fail a check they pass today: %s" % (name, len(bad), bad))
    if min(gain) < 0.999:
        said.append("   %s keeps %.0f to 100 in 100 of its moves (%.0f on average)" % (name, 100 * min(gain),
                                                                                      100 * sum(gain) / n))
    return made, gain, said


def _eased(job):
    """eased in another process (its own badger)."""
    tree, S, ticks, ms, loop, name = job
    return eased(tree, K.setup()[1], S, ticks, ms, loop, name)


def enliven(clips, tree, badger, say=print, easing=True):
    """Every clip with the life in it (new clips; the old ones untouched): the three loops first, each read going round
    and round; then the others, read with what they join on to at each end and brought round over their last ticks to
    the loop there, so nothing jumps where two clips meet."""
    up_of = {n: mat_vec(c["S"].mt, [0.0, 1.0, 0.0]) for n, c in clips.items()}

    def read(name, times=1, back=False):
        ticks = clips[name]["ticks"][::-1 if back else 1] * times
        return signals(ticks, [up_of[name]] * len(ticks))
    n = len(clips["limb_up"]["ticks"])
    limb = read("limb_up", 5)
    unit = max(abs(smoothed([s["front"] for s in limb], i)) for i in range(2 * n, 3 * n))
    made = {}
    for name in ("trunk_up", "limb_up", "trunk_down"):
        n = len(clips[name]["ticks"])
        made[name] = curve(read(name, 5), unit)[2 * n:3 * n]
    loops = set(made)
    on = lambda name, way=1, start=0: lambda k: made[name][(start + way * k) % len(made[name])]   # a loop's ticks from
    # start on, k ticks in from the join
    still = lambda sig: [dict(sig, front=0.0, hind=0.0, reach=0.0)] * 20

    def join(name, before, after, start=None, end=None, rounds=True):
        """A once-through clip's moves, read between the signals before and after it; start, end: the loop each end is
        brought round to; rounds: whether his back rounds in it (not while he rears up, or drops)."""
        own = read(name)
        ms = curve(before + own + after, unit)[len(before):len(before) + len(own)]
        for i, m in enumerate(ms):
            if not rounds:
                m.update({k: 0.0 for k in ("round", "lift", "r1", "r2", "r3")})
            for loop, k in ((start, i), (end, len(ms) - 1 - i)):
                if loop is not None and k < LIFE["blend"]:
                    w, got = 1.0 - smoothstep(0.0, LIFE["blend"], k), loop(k)
                    m.update({key: m[key] + (got[key] - m[key]) * w for key in KEYS})
        made[name] = ms
    stood, landed = read("stand_to_rear")[0], read("hop_off")[-1]
    join("stand_to_rear", still(stood), read("trunk_start"), rounds=False)
    join("trunk_start", read("stand_to_rear"), read("trunk_up", 2), end=on("trunk_up", -1, -1))
    join("haul", read("trunk_up", 2), read("limb_up", 2), start=on("trunk_up"), end=on("limb_up", -1, -1))
    # (he comes to the turn from the haul played backward, so from the trunk loop's first tick and the ones before it)
    join("trunk_turn", read("haul", back=True), read("trunk_down", 2), start=on("trunk_up", -1),
         end=on("trunk_down", -1, -1))
    join("hop_off", read("trunk_down", 2), still(landed), start=on("trunk_down"), rounds=False)
    if easing:
        from concurrent.futures import ProcessPoolExecutor
        jobs = [(tree, clips[k]["S"], clips[k]["ticks"], ms, k in loops, k) for k, ms in made.items()]
        with ProcessPoolExecutor(len(jobs)) as pool:
            got = dict(zip(made, pool.map(_eased, jobs)))
        for ticks, gain, said in got.values():
            for line in said:
                say(line)
        out = {k: dict(clips[k], ticks=got[k][0]) for k in made}
    else:
        out = {k: dict(clips[k], ticks=[lively(badger, tk, m) for tk, m in zip(clips[k]["ticks"], ms)])
               for k, ms in made.items()}
    for name, of in (("limb_back", "limb_up"), ("haul_down", "haul")):
        out[name] = dict(clips[name], ticks=out[of]["ticks"])
    return {k: out[k] for k in clips}
