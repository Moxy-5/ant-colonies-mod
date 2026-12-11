"""Lays the badger's ready-made climbing clips on the surveyed trees (the honey badger's hive raid, step 2; the plan:
docs/plans/honey-badger-hive-raid.md, "Laid on real trees").

The clips are made once on a plain standard tree (tools/badger_clips.py). A real tree's way up is found as the climb
tool finds it (badger_climb.Way: his own way from the survey's start to its end, over an edge only where the over key
pose fits): up a trunk face, over the edge, along the top of a limb. The whole climb is laid on a standard tree sized
to match (as many hitches as the real face is tall, as many limb steps as its top is long), then moved onto the real
tree by two rules:

1. The bend. Both trees' ways are lines laid the same way (badger_climb.Rail: smoothed, kept clear for his body). A
   point is moved from the standard tree to the real one by keeping where it lies against its line: how far along it
   (scaled between three marks, the face's foot, the edge and the walk's end, so a hitch keeps its length), and how
   far across, out and ahead of it; a turn keeps its turn against the line. His body's frame and every paw move so.
2. The paws planted. A holding paw, moved so, is set on the real wood under it, as high over it as it stood over the
   standard wood, then lifted till no pad is in the wood (a step's edge); it stays there while it holds. A paw between
   two holds swings as the clip swings it, from the one planted hold to the next (the difference eased in). His legs
   are solved to reach them, each knee and elbow bending the way it bent in the clip.

Every tick is then checked on the real tree with the clips' own checks. The page ("The Badger Climbs Real Trees")
shows each tree's whole climb: up, along the limb to where his way leaves its top, a pause, back and down.

Usage (about a minute a tree):
  python tools/badger_lay.py [out.html] [--trees 0,7,...]
"""

import base64
import json
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))

import badger_clips as K  # noqa: E402
import badger_climb as C  # noqa: E402
from badger_clips import (P, PX, LEGS, TAGS, UP, vadd, vsub, sc, dot, cross, mat_mul, mat_vec, transpose,  # noqa: E402
                          smoothstep, vlen)
from model_parts import from_axes  # noqa: E402

OUT = ROOT / "references" / "badger_lay.html"
LEAD = 1.25    # the flat ground before the face both lines start on (blocks): he stands there and lands there
AHEAD = 0.6    # how far ahead of his middle his front paws reach on the limb (blocks): his walk ends this short
PAUSE = 20     # ticks at the end of the walk (the raid's own clips will go there)
REACH_PX = 3   # how far across the wood a holding paw may be moved to find firm wood (px): about a third of a paw
TREES = [0, 7, 3, 5, 6, 9, 10, 11, 13, 15]   # the surveyed trees tried, in the page's order


# --- the two lines ----------------------------------------------------------------------------------------------------
class Line:
    """A way's rail as a line to bend along: at arc length s its point and its frame's columns (across, out, along)."""

    def __init__(self, rail):
        self.rail, self.length = rail, rail.length

    def at(self, s):
        p, n, t = self.rail.at(s)
        return p, from_axes(cross(t, n), n, t)

    def locate(self, p):
        """The arc length of the line's point nearest p."""
        pts, ss = self.rail.pts, self.rail.s
        d2 = lambda q: (q[0] - p[0]) ** 2 + (q[1] - p[1]) ** 2 + (q[2] - p[2]) ** 2
        i = min(range(0, len(pts), 8), key=lambda j: d2(pts[j]))
        i = min(range(max(0, i - 8), min(len(pts), i + 9)), key=lambda j: d2(pts[j]))
        best = (d2(pts[i]), ss[i])
        for j in (i - 1, i):
            if 0 <= j < len(pts) - 1:
                ab = vsub(pts[j + 1], pts[j])
                L2 = dot(ab, ab)
                if L2 < 1e-12:
                    continue
                u = max(0.0, min(1.0, dot(vsub(p, pts[j]), ab) / L2))
                q = vadd(pts[j], sc(ab, u))
                if d2(q) < best[0]:
                    best = (d2(q), ss[j] + u * (ss[j + 1] - ss[j]))
        return best[1]


class Bend:
    """Moves points and turns from the standard tree onto the real one (rule 1 at the top). marks: [(s on the
    standard line, s on the real line)], in order: between two marks the length is scaled, outside them kept."""

    def __init__(self, std, real, marks):
        self.std, self.real, self.marks = std, real, marks

    def s(self, s0):
        m = self.marks
        if s0 <= m[0][0]:
            return m[0][1] + s0 - m[0][0]
        for (a0, a1), (b0, b1) in zip(m, m[1:]):
            if s0 <= b0:
                return a1 + (s0 - a0) * (b1 - a1) / (b0 - a0)
        return m[-1][1] + s0 - m[-1][0]

    def put(self, p):
        """p moved onto the real tree, and the turn that moves a direction at p there."""
        s0 = self.std.locate(p)
        q0, A = self.std.at(s0)
        c = mat_vec(transpose(A), vsub(p, q0))
        q1, B = self.real.at(self.s(s0))
        return vadd(q1, mat_vec(B, c)), mat_mul(B, transpose(A))


def std_line(tree, gaits, H2, limb_to=None):
    """The standard tree's line, laid as a real tree's is: the flat ground before the west face (as Rail's lead lays
    it out from the way's last quarter on the ground, at the face's foot), up the face's middle at the quarters'
    middles, then (limb_to blocks) up the limb's top."""
    pts = []
    for j in range(8, 0, -1):
        d = (LEAD + 0.5) * j / 8
        if d <= LEAD:
            pts.append(([-1.125 - d, 0.0, 0.0], list(UP)))
    pts.append(([-1.125, 0.0, 0.0], list(UP)))
    y = 0.375
    while y < H2:
        pts.append(([-1.0, y, 0.0], [-1.0, 0.0, 0.0]))
        y += 0.25
    if limb_to:
        e, d, n = K.edge(H2)
        s = 0.125
        while s < limb_to:
            pts.append((vadd(e, sc(d, s)), n))
            s += 0.25
    return Line(C.Rail(tree, pts, lead=0, tube=gaits.tube))


def real_way(tree, gaits):
    """A surveyed tree's way for the clips: (its line, the foot's point, the edge's point, a word on its shape) or
    (None, ..., why not). The way must start at the foot of a face on flat ground, go up it, over one edge and along
    a limb's top at least two blocks: the climb ends where the way leaves that top (onto a limb's side, a fork)."""
    if not tree.t.get("roomy"):
        return None, None, None, "the survey found no way up it"
    path = tree.t["roomy"]["path"]
    way = C.Way(tree, path[0], path[-1], fit=lambda q, f: gaits.over_at(tree, q, f))
    if not way.nodes:
        return None, None, None, "no way up"
    nodes, pts = way.nodes, way.points()
    k = next((i for i, (q, f) in enumerate(nodes) if not (f == "up" and way.on_ground(q))), 0)
    if not way.overs:
        return None, None, None, "his way clings to a face all the way up (no edge onto a limb's top)"
    i, fit = way.overs[0]
    if any(f == "up" for q, f in nodes[k:i + 1]):
        return None, None, None, "a ledge on the way up the face"
    j = i + 1
    while j < len(nodes) and nodes[j][1] == "up":
        j += 1
    if j - (i + 1) < 8:
        return None, None, None, "a root ledge at the foot (the top over its edge is under two blocks long)"
    if k == 0 or not way.on_ground(nodes[k - 1][0]):
        return None, None, None, "his way does not start on the ground at the face's foot"
    rail = C.Rail(tree, pts[k - 1:j], lead=LEAD, tube=gaits.tube)
    if rail.at(0.0)[1][1] < 0.7:
        return None, None, None, "no flat ground at the face's foot"
    return Line(rail), pts[k][0], fit["edge"], "%d quarters up the face, %d along the top" % (i + 1 - k, j - i - 1)


# --- rule 2: the paws planted -----------------------------------------------------------------------------------------
def plant(tree, std, badger, tag, w0, n0, w, R, n):
    """A holding paw moved onto the real tree (wrist w, turn R, the wood's way out n) set on the real wood nearest
    where it lands (footholds first): spots within REACH_PX across n are each dropped along n onto the wood, as high
    over it as the paw stood over the standard wood (w0, n0); the one that moves the paw least is taken and lifted
    till no pad is in the wood (claws up to 0.6 px). On flat bark that is the spot itself; on a limb's steps, a step's
    edge. (wrist, px lifted), or None where there is no wood under it."""
    hit0 = std.cast(vadd(w0, sc(n0, 6 * PX)), sc(n0, -1.0), 0.75)
    if not hit0:
        return None
    d0 = dot(vsub(w0, hit0["at"]), n0)
    e1 = C.unit(cross(n, [1.0, 0.0, 0.0] if abs(n[0]) < 0.9 else [0.0, 0.0, 1.0]))
    e2 = cross(n, e1)
    tries = []
    for a in range(-REACH_PX, REACH_PX + 1):
        for b in range(-REACH_PX, REACH_PX + 1):
            if a * a + b * b > REACH_PX * REACH_PX:
                continue
            p = vadd(w, vadd(sc(e1, a * PX), sc(e2, b * PX)))
            hit = tree.cast(vadd(p, sc(n, 6 * PX)), sc(n, -1.0), 0.75)
            if hit:
                c = vadd(hit["at"], sc(n, d0))
                tries.append((vlen(vsub(c, w)), c))
    if not tries:
        return None
    best = None
    paw = LEGS[tag][2]
    piv = badger.bones[paw]["pivot"]
    rel = [(sc(mat_vec(R, vsub(q, piv)), PX), k) for q, k in badger.pts[paw]]
    for _, wr in sorted(tries, key=lambda t: t[0])[:4]:   # the nearest few, each seated: the least moved kept
        lifted = 0.0
        for _ in range(16):
            ins = [(tree.depth(vadd(wr, r), n), k) for r, k in rel]
            lift = max([d - 0.05 for d, k in ins if k == "pad"] + [d - 0.6 for d, k in ins if k == "claw"] + [0.0])
            if lift <= 0.0 or lifted > 4.0:
                break
            wr = vadd(wr, sc(n, (lift + 0.02) * PX))
            lifted += lift + 0.02
        moved = vlen(vsub(wr, w))
        if best is None or moved < best[0]:
            best = (moved, wr, lifted)
    return best[1], best[2]


def holds_of(ticks, tag):
    """Each hold of a paw: (its first tick, its last tick)."""
    out, start = [], None
    for i, tk in enumerate(ticks):
        h = tk["paws"][tag]["holds"]
        if h and start is None:
            start = i
        if not h and start is not None:
            out.append((start, i - 1))
            start = None
    if start is not None:
        out.append((start, len(ticks) - 1))
    return out


def lay_on(ticks, bend, std, tree, badger):
    """The standard climb's ticks moved onto the real tree: frames bent, paws planted, legs solved, every tick checked."""
    out = []
    for tk in ticks:
        at, M = bend.put(tk["frame"].at)
        m = mat_mul(M, tk["frame"].m)
        out.append({"frame": P.Frame(at, *[list(c) for c in zip(*m)]), "paws": {}, "clip": tk.get("clip", ""),
                    "what": tk.get("what", ""), "air": tk.get("air", False)})
    unplanted = 0
    lifts = []
    for tag in TAGS:
        moved = []
        for tk in ticks:
            p = tk["paws"][tag]
            w, M = bend.put(p["wrist"])
            moved.append((w, mat_mul(M, p["R"]), mat_vec(M, p["n"])))
        hs = holds_of(ticks, tag)
        fixes = []   # each hold: (first, last, wrist planted, its correction)
        for a, b in hs:
            w, R, n = moved[a]
            got = plant(tree, std, badger, tag, ticks[a]["paws"][tag]["wrist"], ticks[a]["paws"][tag]["n"], w, R, n)
            if got is None:
                unplanted += 1
                got = (w, 0.0)
            lifts.append(got[1])
            fixes.append((a, b, got[0], vsub(got[0], w)))
        for i, tk in enumerate(ticks):
            w, R, n = moved[i]
            p = tk["paws"][tag]
            inside = next((f for f in fixes if f[0] <= i <= f[1]), None)
            if inside:
                a, b, wr, _ = inside
                wrist, R, n = wr, moved[a][1], moved[a][2]
            else:
                before = [f for f in fixes if f[1] < i]
                after = [f for f in fixes if f[0] > i]
                if before and after:
                    fa, fb = before[-1], after[0]
                    e = smoothstep(0.0, 1.0, (i - fa[1]) / (fb[0] - fa[1]))
                    wrist = vadd(w, vadd(sc(fa[3], 1.0 - e), sc(fb[3], e)))
                else:
                    f = (before[-1] if before else after[0]) if fixes else None
                    wrist = vadd(w, f[3]) if f else w
            out[i]["paws"][tag] = {"wrist": wrist, "R": R, "n": n, "holds": p["holds"], "loose": p.get("loose", False)}
    last = {}
    for tk0, tk in zip(ticks, out):
        fr = tk["frame"]
        poles = tk0.get("poles") or {}
        if len(poles) < 4:   # a pole from the knee as the clip bent it
            rig = badger.rig
            poles = {t: vsub(rig.bone_world(tk0["pose"], LEGS[t][1])[0], rig.bone_world(tk0["pose"], LEGS[t][0])[0])
                     for t in TAGS}
        paws = tk["paws"]
        swinging = [t for t in TAGS if not paws[t]["holds"]]
        pose = K.pose_on(badger, fr, tk0["pose"], paws, poles, swinging)
        for t in TAGS:
            if paws[t]["loose"]:   # hanging loose: judged where his leg puts it (it has nothing to reach)
                paws[t] = dict(paws[t], wrist=fr.world(badger.rig.bone_world(pose, LEGS[t][2])[0]), asked=False)
        tk["pose"] = pose
        tk["rows"] = K.check_tick(tree, badger, fr, pose, paws, last, tk["air"])
    return out, {"unplanted": unplanted, "lift_max": max(lifts) if lifts else 0.0,
                 "lifted": sum(1 for v in lifts if v > 0.05), "holds": len(lifts)}


# --- one tree ---------------------------------------------------------------------------------------------------------
def climb_tree(m, clips, tree):
    """The whole climb laid on a surveyed tree: (the laid ticks, what is known about it) or (None, why not)."""
    gaits = m.gaits
    real, foot, E, shape = real_way(tree, gaits)
    if real is None:
        return None, shape
    s_foot, s_edge = real.locate(foot), real.locate(E)
    s_end = real.length - AHEAD
    l0 = m.climbs["limb"][K.LIMB_LOOP]["s"]
    adv = vlen(clips["limb_up"]["advance"][0])
    n_limb = max(0, round((s_end - s_edge - l0) / adv))
    H = 0.375 + (s_edge - s_foot)
    ticks, std, H2, n_up, n_dn = m.whole(clips, H, n_limb, PAUSE, True, check=False)
    S_top = K.limb_frame(H2, l0)
    for _ in range(n_limb):
        S_top = K.frame_after(S_top, clips["limb_up"]["advance"])
    top_s = vlen(vsub(S_top.at, K.edge(H2)[0]))
    line = std_line(std, gaits, H2, limb_to=top_s + 1.2)
    marks = [(line.locate([-1.0, 0.375, 0.0]), s_foot), (line.locate(K.edge(H2)[0]), s_edge),
             (line.locate(S_top.at), s_end)]
    bend = Bend(line, real, marks)
    laid, planted = lay_on(ticks, bend, std, tree, m.badger)
    info = dict(planted, shape=shape, H2=H2, n_up=n_up, n_dn=n_dn, n_limb=n_limb,
                scale=[(b[1] - a[1]) / (b[0] - a[0]) for a, b in zip(marks, marks[1:])],
                face=s_edge - s_foot, top=real.length - s_edge, out=[r[1] for r in real.at(s_foot + 0.5)[1]])
    return laid, info


def fixed_view(laid, back):
    """The whole tree's still camera: well out from the face he climbs (back: its way out, at its foot), a little to
    its side, looking at the climb."""
    ats = [tk["frame"].at for tk in laid]
    mid = [sum(a[i] for a in ats) / len(ats) for i in range(3)]
    out = C.unit([back[0], 0.0, back[2]])
    side = cross(UP, out)
    span = max(max(a[1] for a in ats) - min(a[1] for a in ats), 4.0)
    eye = vadd(mid, vadd(sc(out, 0.9 * span + 4.0), vadd(sc(side, 0.45 * span), [0.0, 1.0, 0.0])))
    return [[round(v, 3) for v in eye], [round(v, 3) for v in mid]]


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    out = Path(args[0]) if args else OUT
    which = TREES
    for a in sys.argv[1:]:
        if a.startswith("--trees="):
            which = [int(v) for v in a.split("=", 1)[1].split(",")]
    t0 = time.time()
    m = K.Maker()
    clips = m.make_clips()
    samples = json.loads(P.SAMPLES.read_text(encoding="utf-8"))
    geo = m.geo
    K.BONES_SHOWN[:] = [b["name"] for b in geo["bones"]]
    items, skipped = [], []
    for i in which:
        t = time.time()
        tree = P.Tree(samples[i])
        laid, info = climb_tree(m, clips, tree)
        name = "Tree %d" % (i + 1)
        if laid is None:
            skipped.append([name, info])
            m.say("%s: not laid: %s" % (name, info))
            continue
        pt, pf = K.page_ticks(laid)
        marks, prev = [], None
        for j, tk in enumerate(laid):
            if tk["clip"] != prev:
                marks.append([j, tk["clip"]])
                prev = tk["clip"]
        bad_by = {}
        for tk in laid:
            for r in K.bad_rows(tk):
                key = "%s %s" % (r["what"], C.SAY.get(r.get("paw"), r.get("paw") or ""))
                bad_by[key] = bad_by.get(key, 0) + 1
        m.say("%s (%s, %.0f s): %d ticks, %d with a fault; %s; %.2f blocks of face, %.2f "
              "of top; %d hitches, %d limb steps; scales %s; holds %d, %d lifted off an edge (most %.2f px), %d with "
              "no wood under them" % (name, tree.t["kind"], time.time() - t, len(laid), pf,
                                      info["shape"], info["face"], info["top"], info["n_up"], info["n_limb"],
                                      ", ".join("%.4f" % v for v in info["scale"]), info["holds"], info["lifted"],
                                      info["lift_max"], info["unplanted"]))
        for key, n in sorted(bad_by.items(), key=lambda kv: -kv[1]):
            m.say("    %4d  %s" % (n, key))
        items.append({"name": "tree%d" % i, "label": name, "faults": pf, "title": name,
                      "note": "%s, %s: %.1f blocks of face to the edge, %.1f along the top; %d hitches up, %d limb "
                              "steps; %.1f seconds; %d of %d ticks have a fault." % (
                                  name, tree.t["kind"].replace("_v2", "").replace("_", " "), info["face"],
                                  info["top"], info["n_up"], info["n_limb"], len(pt) / 20, pf, len(pt)),
                      "cells": tree.t["cells"], "combs": tree.combs, "fixed": fixed_view(laid, info["out"]),
                      "ticks": pt, "marks": marks})
    base = P.model_home()
    tex = "data:image/png;base64," + base64.b64encode((base / P.TEX).read_bytes()).decode()
    head = {"title": "The Badger Climbs Real Trees",
            "h1": "The badger climbs real trees",
            "p": "The ready-made clips laid on surveyed acacias: his way up each tree's real face, over its real edge and "
                 "along its real limb, every holding paw set on the real bark where it lands. A green ball is a holding "
                 "paw that passes every check, red a fault; the strip under the timeline is red where a tick has a "
                 "fault. Drag to turn, scroll to zoom."}
    data = {"badger": {"bones": geo["bones"], "w": geo["description"]["texture_width"],
                       "h": geo["description"]["texture_height"], "texture": tex},
            "bones": K.BONES_SHOWN, "clips": items, "head": head, "skipped": skipped}
    P.build("badger_clips.template.html", data, out)
    m.say("wrote %s (%.0f s)" % (out, time.time() - t0))


if __name__ == "__main__":
    main()
