"""The honey badger's soft middle, before and after (docs/plans/soft-spine.md, step 1): builds
references/badger_soft_joints.html ("The Badger's Soft Middle").

Two badgers side by side doing the same thing: on the left his boxes hinged at the joints as today, on the right with
soft joints (tools/soft_joints.py, drawn by tools/viewer_common.js). What they do: the climb's haul over the edge (the
clip that bends his chest 31 degrees against his waist, where the user saw him crack in two), three of Neon's own clips
that bend his middle (lying curled up, the raid swipe, the shake-off; read from Neon's folder, never changed), and his
chest and hips swept through their nods, side bends and twists. The notch each makes in his outline is measured with
the same quads the page draws (tools/soft_joints.py) and given in the page's notes.

Usage:  python tools/badger_soft.py [out.html]
"""

import base64
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))

import badger_clips as K  # noqa: E402
import badger_raid_poses as P  # noqa: E402
import soft_joints as SJ  # noqa: E402

OUT = ROOT / "references" / "badger_soft_joints.html"
ANIMS = "animations/entity/honey_badger.animation.json"
NEON_CLIPS = [("rest", "Lying curled up", "Neon's rest: his chest turned 16 degrees to the side against his waist, his "
               "hips 12 the other way."),
              ("hive_raid_swipe", "The raid swipe", "Neon's swipe at a comb: his chest swings up to 21 degrees to the "
               "side."),
              ("shake_off", "The shake-off", "Neon's shake: his chest and hips twist 11 and 14 degrees.")]
SWEEPS = [("chest", 0, "His chest nods"), ("chest", 1, "His chest bends sideways"), ("chest", 2, "His chest twists"),
          ("hips", 0, "His hips nod"), ("hips", 1, "His hips bend sideways"), ("hips", 2, "His hips twist")]
SWEEP_DEG = 40


def _notch(sb, bones, part, r):
    """The deepest notch the bend r of part makes in his outline at its joint, px over his rest, on each side (the top
    and belly for a nod, his left and right for a side bend), measured on the quads the page draws (sb: hinged or
    soft)."""
    piv = {b["name"]: b["pivot"] for b in bones}
    eye = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]

    def tris(rr):
        def world(b):
            return piv[b], SJ._turn(rr) if b == part else eye
        out = []
        for b in ("waist", "chest", "hips"):
            for q in sb.quads(b):
                pts = [sb.place(p, w, world) for p, w in q]
                out += [(pts[0], pts[1], pts[2]), (pts[0], pts[2], pts[3])]
        return out

    return notch_of(tris([0, 0, 0]), tris(r), piv[part], r)


def notch_of(rest, bent, pivot, r):
    """The same on any drawing of it: the triangles at rest and bent (file px), the joint's place, the turn."""
    def line(ts, across, c0, c1):   # where a line along y (across 0) or x (across 1) meets the triangles
        hit = []
        for A, B, C in ts:
            i, j = (0, 2) if across == 0 else (1, 2)
            h = 1 if across == 0 else 0
            pa, pb, pc = (A[i], A[j]), (B[i], B[j]), (C[i], C[j])
            det = (pb[1] - pc[1]) * (pa[0] - pc[0]) + (pc[0] - pb[0]) * (pa[1] - pc[1])
            if abs(det) < 1e-12:
                continue
            l1 = ((pb[1] - pc[1]) * (c0 - pc[0]) + (pc[0] - pb[0]) * (c1 - pc[1])) / det
            l2 = ((pc[1] - pa[1]) * (c0 - pc[0]) + (pa[0] - pc[0]) * (c1 - pc[1])) / det
            if min(l1, l2, 1 - l1 - l2) >= -1e-9:
                hit.append(l1 * A[h] + l2 * B[h] + (1 - l1 - l2) * C[h])
        return hit

    def worst(ts, across, side):
        z0 = pivot[2]
        prof = []
        for k in range(-60, 61):
            hs = line(ts, across, 0.0 if across == 0 else 7.0, z0 + 0.05 * k)
            prof.append(None if not hs else (max(hs) if side > 0 else -min(hs)))
        w = 0.0
        for i, h in enumerate(prof):
            if h is None:
                continue
            left = [v for v in prof[max(0, i - 30):i] if v is not None]
            right = [v for v in prof[i + 1:i + 31] if v is not None]
            if left and right:
                w = max(w, min(max(left), max(right)) - h)
        return w
    across = 0 if abs(r[0]) >= abs(r[1]) else 1
    return [worst(bent, across, s) - worst(rest, across, s) for s in (1, -1)]


def crack(bones, part, r):
    """(hinged, soft) notch on the side the hinge cracks (the bend's outside), then (hinged, soft) on the other side
    (the bend's inside: there the model's own small steps at the shoulder and rump dip a little)."""
    h = _notch(SJ.SoftBody(bones, {}), bones, part, r)
    s = _notch(SJ.SoftBody(bones, P.SOFT), bones, part, r)
    k = 0 if h[0] >= h[1] else 1
    z = lambda v: max(0.0, v)
    return z(h[k]), z(s[k]), z(h[1 - k]), z(s[1 - k])


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    out = Path(args[0]) if args else OUT
    m = K.Maker()
    clips = m.make_clips()
    geo = m.geo
    names = [b["name"] for b in geo["bones"]]
    r2 = lambda v: [round(x, 2) for x in v]
    haul = clips["haul"]["ticks"]
    frames = [[r2(tk["pose"].get(b, {}).get("rotation", [0, 0, 0])) for b in names] for tk in haul]
    peak = max(range(len(haul)), key=lambda i: haul[i]["pose"].get("chest", {}).get("rotation", [0, 0, 0])[0])
    pk = haul[peak]["pose"]
    hinge, soft, in_h, in_s = crack(geo["bones"], "chest", pk["chest"]["rotation"])
    moves = [{"key": "haul", "label": "The haul", "kind": "ticks", "frames": frames, "peak": peak,
              "note": "The climb's haul over the edge onto a limb, his body held level here (on a tree it tips from "
                      "upright to the limb's slope). At its most bent (tick %d of %d) his chest is turned %.0f degrees "
                      "against his waist: hinged, his back cracks open %.1f px deep at the joint; soft, %.2f px. (On "
                      "the bend's inside, where the model's own step between chest and waist is, it dips %.2f px hinged and %.2f px "
                      "soft.)" % (peak, len(haul), pk["chest"]["rotation"][0], hinge, soft, in_h, in_s)}]
    neon = json.loads((P.model_home() / ANIMS).read_text(encoding="utf-8"))["animations"]
    raw = {}
    for key, label, note in NEON_CLIPS:
        if key in neon:
            raw[key] = neon[key]
            moves.append({"key": key, "label": label, "kind": "clip", "note": note + " Played as Neon made it."})
    for bone, axis, label in SWEEPS:
        r = [0.0, 0.0, 0.0]
        r[axis] = 31.0
        if axis < 2:
            got = [crack(geo["bones"], bone, [sign * x for x in r]) for sign in (1, -1)]
            say = (" At 31 degrees the bend's outside cracks open up to %.1f px hinged, %.2f px soft; the inside, at "
                   "the model's own step at the %s, dips up to %.2f px hinged and %.2f px soft."
                   % (max(g[0] for g in got), max(g[1] for g in got), "shoulder" if bone == "chest" else "rump",
                      max(g[2] for g in got), max(g[3] for g in got)))
        else:
            say = " A twist shows on his sides and belly rather than in his outline from the side."
        moves.append({"key": "%s_%d" % (bone, axis), "label": label, "kind": "sweep", "bone": bone, "axis": axis,
                      "amp": SWEEP_DEG, "note": "Swept %d degrees each way and back, every 4 seconds.%s" % (SWEEP_DEG, say)})
        print(label, say, flush=True)
    tex = "data:image/png;base64," + base64.b64encode((P.model_home() / P.TEX).read_bytes()).decode()
    data = {"badger": {"bones": geo["bones"], "w": geo["description"]["texture_width"],
                       "h": geo["description"]["texture_height"], "texture": tex, "soft": P.SOFT},
            "names": names, "moves": moves, "neon": raw}
    P.build("badger_soft.template.html", data, out)


if __name__ == "__main__":
    main()
