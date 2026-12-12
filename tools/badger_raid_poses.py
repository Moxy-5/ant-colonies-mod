"""The honey badger's hive raid, step 1: the key poses, offline (docs/plans/honey-badger-hive-raid.md).

    ./gradlew :savanna:test --tests com.antcolonies.savanna.worldgen.BadgerHiveReachTest   (the trees, once)
    python tools/badger_raid_poses.py [out.html]      the page "The Badger's Raid: Key Poses", every pose checked
    python tools/badger_raid_poses.py --check         the checks only, as a table (exit 1 on any fault)

Every pose stands on a real tree from the survey (step 0). Grips before bodies (the plan's "Keeping the paws right"):
the body is set on the bark first (a frame: where it is, which way the head points, which way the back faces), then
each paw's grip is found on the tree's real wood (a ray from where the paw wants to be, onto the quarter-block wood
the game has), the paw turned flat to that surface with its claws hooked in, and only then the leg solved to put the
paw there (Neon's HoneyBadgerRig, read from neon-studio, read only, until the badger is merged; the shared
model_parts and motion_kit from tools/). Then the checks run on every paw:

  touching   a holding paw's nearest point within 0.5 px of the wood (no floating)
  pads       its pads no deeper than 0.1 px in the wood (only the claws go in)
  claws      its claws no deeper than 0.9 px (about a claw's length)
  reach      the wrist where it was asked to be, within 0.05 px (the leg did not run out)
  joints     elbows and knees bend backward or outward, never forward, and not past 150 degrees; wrists inside
             90 degrees up or down, 50 sideways, 55 rolled
  holding    at least 3 paws hold (2 when the pose says the hind pair pushes, or he sits)
  self       no paw point more than 1 px inside his own body or head
  body       nothing of him but claws more than 0.3 px in the wood (a forearm on the bark 0.5)
  chunk      paws holding the chunk touch it (0.5 px), the jaws on it when he bites or holds it (0.5 px), the chunk
             itself never more than 0.3 px in the wood, the tongue on the paw it licks (0.6 px)
  rake       a paw raking the comb: its claws 0.2 to 1.2 px into the wax, its pads out of it

The numbers in the poses were found by a small search (tools/badger_pose_fit.py): from my picture of each pose it
nudges the body's place and turn, each paw's spot and the neck and head a little at a time, keeping what lowers the
faults, till every check passes; the search's best is copied into the pose here.

Coordinates: the tree in blocks from its foot (the survey's); the model in its own pixels (16 a block), head toward
-z, its left (the fl, hl legs) toward +x, feet at y 0. A frame puts the model's origin at a world point and its axes
along world directions. Check the page with
    python tools/viewer_shot.py <out.html> --hash "pose=climb_reach&cam=badger"
"""
import base64
import importlib.util
import json
import math
import sys
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
sys.path.insert(0, str(TOOLS))
import motion_kit  # noqa: E402,F401  (loaded first, so Neon's script uses the shared one)
from model_parts import cross, euler, from_axes, mat_mul, mat_vec, rot, transpose, turn_y, unit, vadd, vlen, vsub  # noqa: E402
from viewer_page import build  # noqa: E402
from soft_joints import SoftBody  # noqa: E402

A = "savanna/src/main/resources/assets/antcolonies/"
NEON = Path(r"C:/Ant Mod/neon-studio")
GEO = "geo/entity/honey_badger.geo.json"
TEX = "textures/entity/honey_badger.png"
SAMPLES = ROOT / "savanna/build/minecraft-junit/build/badger_hive_samples.json"
PICKED = [0, 8]                   # sample index of each tree the poses use (A on the first, B on the second)
MOUTH = [0.0, 5.2, -12.6]         # the gap between his jaw and snout at rest, model px (the jaw runs z -11.15 to -13.18)
PX = 1.0 / 16.0
# his soft joints (docs/plans/soft-spine.md), from his body plan as the game reads them: chest and hips against the
# waist, neck against the chest, blend px
SOFT = json.loads((ROOT / A / "body_plans/honey_badger.json").read_text(encoding="utf-8"))["soft"]

LEGS = {"fl": ("leg_fl_upper", "leg_fl_lower", "leg_fl_paw"), "fr": ("leg_fr_upper", "leg_fr_lower", "leg_fr_paw"),
        "hl": ("leg_hl_upper", "leg_hl_lower", "leg_hl_paw"), "hr": ("leg_hr_upper", "leg_hr_lower", "leg_hr_paw")}
SAY = {"fl": "left front", "fr": "right front", "hl": "left hind", "hr": "right hind"}
TORSO = ("waist", "chest", "hips", "neck", "head", "jaw")


def dot(a, b):
    return sum(x * y for x, y in zip(a, b))


def sc(v, s):
    return [x * s for x in v]


def model_home():
    for base in (ROOT / A, NEON / A):
        if (base / GEO).exists():
            return base
    sys.exit("No honey badger model: neither the savanna mod's assets nor neon-studio has " + GEO)


def load_rig_class():
    own = TOOLS / "honey_badger_anims.py"
    f = own if own.exists() else NEON / "tools/honey_badger_anims.py"
    before = list(sys.path)
    spec = importlib.util.spec_from_file_location("honey_badger_anims", f)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    sys.path[:] = before
    return mod.HoneyBadgerRig


# --- the tree: the survey's quarter-block wood, the ground under y 0, and the comb's wax sheets ------------------------
COMB_COLOURS = {"capped_honey": "#d79a2b", "honey_drip": "#e7a52c", "brood_heart": "#9b6a2c", "burr_wax": "#e6cf78",
                "pollen_band": "#e2b845", "fresh_wax_rim": "#efe0a0"}


def comb_boxes(t):
    """The comb's elements as world boxes [x0, y0, z0, x1, y1, z1, colour], turned by its facing."""
    models = ROOT / A / "models/block"
    states = json.loads((ROOT / A / "blockstates/hanging_beehive.json").read_text(encoding="utf-8"))["variants"]
    out = []
    c = t["comb"]
    halves = [("upper", c[0:3])]
    if c[4] != c[1]:
        halves.append(("lower", c[3:6]))
    for half, at in halves:
        key = "facing=%s,half=%s,stage=%s" % (t["facing"], half, t["stage"])
        v = states.get(key)
        if not v:
            continue
        m = json.loads((models / (v["model"].split("/")[-1] + ".json")).read_text(encoding="utf-8"))
        turns = (v.get("y", 0) // 90) % 4
        for e in m.get("elements", []):
            lo, hi = list(e["from"]), list(e["to"])
            for _ in range(turns):   # Minecraft's y 90: (x, z) -> (16 - z, x)
                lo, hi = [16 - hi[2], lo[1], lo[0]], [16 - lo[2], hi[1], hi[0]]
            tex = next(iter(e.get("faces", {}).values()), {}).get("texture", "#").lstrip("#")
            out.append([at[0] + lo[0] / 16, at[1] + lo[1] / 16, at[2] + lo[2] / 16,
                        at[0] + hi[0] / 16, at[1] + hi[1] / 16, at[2] + hi[2] / 16, COMB_COLOURS.get(tex, "#d8b250")])
    return out


class Tree:
    def __init__(self, t):
        self.t = t
        self.cells = {(c[0], c[1], c[2]): c for c in t["cells"]}
        self.combs = comb_boxes(t)
        self.cache = {}

    def wood(self, qx, qy, qz):
        if qy < 0:
            return True
        k = (qx, qy, qz)
        hit = self.cache.get(k)
        if hit is None:
            x, y, z = qx // 4, qy // 4, qz // 4
            c = self.cells.get((x, y, z))
            hit = False
            if c and c[3] in (1, 5):
                hit = True
            elif c and c[3] in (2, 4):
                if len(c) < 5:
                    hit = (qx - 4 * x, qy - 4 * y, qz - 4 * z) == (1, 1, 1)
                else:
                    b = ((qy - 4 * y) << 4) | ((qz - 4 * z) << 2) | (qx - 4 * x)
                    hit = (int(c[4], 16) >> b) & 1 == 1
            self.cache[k] = hit
        return hit

    def in_comb_block(self, qx, qy, qz):
        c = self.t["comb"]
        return qx // 4 == c[0] and qz // 4 == c[2] and c[4] <= qy // 4 <= c[1]

    def in_comb(self, p):
        for b in self.combs:
            if b[0] <= p[0] <= b[3] and b[1] <= p[1] <= b[4] and b[2] <= p[2] <= b[5]:
                return b
        return None

    def solid(self, p, comb=False):
        if self.wood(math.floor(p[0] * 4), math.floor(p[1] * 4), math.floor(p[2] * 4)):
            return "wood"
        if comb and self.in_comb(p):
            return "comb"
        return None

    def cast(self, p, d, reach, comb=False):
        """The first wood (or comb) from p along d within reach blocks: {at, normal, what} or None."""
        d = unit(d)
        step = 1.0 / 128
        if self.solid(p, comb):
            return None
        for i in range(1, int(reach / step) + 2):
            b = vadd(p, sc(d, i * step))
            what = self.solid(b, comb)
            if not what:
                continue
            a = vadd(p, sc(d, (i - 1) * step))
            for _ in range(12):
                mid = sc(vadd(a, b), 0.5)
                if self.solid(mid, comb):
                    b = mid
                else:
                    a = mid
            normal = [0.0, 0.0, 0.0]
            if what == "wood":
                qa = [math.floor(v * 4) for v in a]
                qb = [math.floor(v * 4) for v in b]
                axes = [i for i in range(3) if qa[i] != qb[i]] or [max(range(3), key=lambda i: abs(d[i]))]
                ax = max(axes, key=lambda i: abs(d[i]))
                normal[ax] = 1.0 if qa[ax] > qb[ax] else -1.0
            else:
                box = self.in_comb(b)
                ax = max(range(3), key=lambda i: abs(d[i]))
                for i in range(3):
                    if a[i] < box[i] or a[i] > box[i + 3]:
                        ax = i
                normal[ax] = -1.0 if d[ax] > 0 else 1.0
            return {"at": a, "normal": normal, "what": what}
        return None

    def depth(self, p, n=None, comb=False):
        """How deep p lies in the wood, in px (0 when outside): along -n's way out if n is given, else the shortest way."""
        if not self.solid(p, comb):
            return 0.0
        dirs = [n] if n else [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]
        best = 4.0
        for d in dirs:
            for i in range(1, 65):
                if not self.solid(vadd(p, sc(d, i / 256)), comb):
                    best = min(best, i / 16)
                    break
        return best

    def height(self, p, n, comb=False):
        """How far p lies off the wood below it along -n, in px (up to 3; inside gives minus its depth)."""
        if self.solid(p, comb):
            return -self.depth(p, n, comb)
        for i in range(1, 49):
            if self.solid(vadd(p, sc(n, -i / 256)), comb):
                return i / 16
        return 3.0


def wax(tree):
    """The comb's wax as one box (its block model's own pieces): [x0, y0, z0, x1, y1, z1] in blocks."""
    c = tree.combs
    return [min(b[k] for b in c) for k in range(3)] + [max(b[k + 3] for b in c) for k in range(3)]


def box_distance(b, p):
    d = [max(0.0, b[i] - p[i], p[i] - b[i + 3]) for i in range(3)]
    return vlen(d)


def spots(tree, n=6):
    """The spots near the comb where his paw reaches the wax best, by the survey's estimate (lean from on top, hang over
    the side by his hind claws, cling beside): [(shortfall, kind, spot middle in blocks, the wood's direction)]."""
    w = wax(tree)
    c = tree.t["comb"]
    leafy = {(x, y, z) for (x, y, z), cell in tree.cells.items() if cell[3] == 3}
    found = []
    q0 = [4 * (c[0] - 3), 4 * (c[4] - 3), 4 * (c[2] - 3)]
    for qx in range(q0[0], q0[0] + 28):
        for qy in range(q0[1], q0[1] + 32):
            for qz in range(q0[2], q0[2] + 28):
                if tree.wood(qx, qy, qz) or (qx // 4, qy // 4, qz // 4) in leafy or tree.in_comb_block(qx, qy, qz):
                    continue
                p = [(qx + 0.5) / 4, (qy + 0.5) / 4, (qz + 0.5) / 4]
                if box_distance(w, p) > 2.0:
                    continue
                opn = lambda a, b, cc: not tree.wood(a, b, cc) and (a // 4, b // 4, cc // 4) not in leafy
                if tree.wood(qx, qy - 1, qz):
                    if opn(qx, qy + 1, qz) and opn(qx, qy + 2, qz):
                        lean = box_distance(w, vadd(p, [0, 0.1, 0])) - 0.8
                        hang = min(box_distance(w, vadd(p, [0, -k / 8, 0])) for k in range(8)) - 0.8
                        found.append((round(lean, 3), "lean", p, [0, -1, 0]))
                        found.append((round(hang, 3), "hang", p, [0, -1, 0]))
                    continue
                for d in ([1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1]):
                    if tree.wood(qx + d[0], qy, qz + d[2]) and opn(qx - d[0], qy, qz - d[2]) and opn(qx - 2 * d[0], qy, qz - 2 * d[2]):
                        found.append((round(box_distance(w, p) - 0.8, 3), "cling", p, d))
                        break
    out = []
    for kind in ("lean", "hang", "cling"):
        out += sorted([f for f in found if f[1] == kind])[:n]
    return out


# --- the badger: his bones, a frame in the world, points on his parts --------------------------------------------------
class Frame:
    """The model's origin at a world point (blocks), its x, y, z axes along world directions."""

    def __init__(self, at, x, y, z):
        self.at, self.m = list(at), from_axes(x, y, z)
        self.mt = transpose(self.m)

    def world(self, p):
        return vadd(self.at, sc(mat_vec(self.m, p), PX))

    def model(self, p):
        return sc(mat_vec(self.mt, vsub(p, self.at)), 16.0)

    def to_model(self, d):
        return mat_vec(self.mt, d)

    def to_world(self, d):
        return mat_vec(self.m, d)


def frame(at, fwd, back, pin=None):
    """The model at world point at (its feet's middle), its head toward fwd, its back toward back. With pin (a model
    point, px) the frame is moved so that point lands on at instead."""
    f = unit(fwd)
    y = unit(vsub(back, sc(f, dot(back, f))))
    z = sc(f, -1.0)
    fr = Frame(at, cross(y, z), y, z)
    if pin:
        fr = Frame(vsub(at, sc(mat_vec(fr.m, pin), PX)), cross(y, z), y, z)
    return fr


class Badger:
    """His bones, his rig and the points the checks judge. His middle bends at soft joints (SOFT, tools/soft_joints.py):
    the waist's, chest's and hips' points near a joint (each slice's corners) are placed as the pages draw them;
    inside_any still takes his boxes whole (near a joint a point may be judged up to about half a pixel off)."""

    def __init__(self, bones, rig, soft=None):
        self.bones = {b["name"]: b for b in bones}
        self.rig = rig
        self.soft = SoftBody(bones, SOFT if soft is None else soft)
        self.wts = {}   # a soft bone's points' weights, beside self.pts
        self.pts = {}
        for b in bones:
            pts = []
            for c in b.get("cubes", []):
                o, s = c["origin"], c["size"]
                r = c.get("rotation")
                claw = b["name"].endswith("_paw") and r and r[0] >= 20
                kind = "claw" if claw else ("pad" if b["name"].endswith("_paw") else "body")
                # a paw's cubes are sampled over their whole faces (a step's edge can touch a sole between its corners)
                steps = (0, 0.5, 1) if b["name"].endswith("_paw") else (0, 1)
                corners = [[o[0] + s[0] * i, o[1] + s[1] * j, o[2] + s[2] * k] for i in steps for j in steps for k in steps
                           if i in (0, 1) or j in (0, 1) or k in (0, 1)]
                corners.append([o[0] + s[0] / 2, o[1] + s[1] / 2, o[2] + s[2] / 2])
                if r and any(abs(v) > 1e-6 for v in r):
                    cp, rm = c.get("pivot", [0, 0, 0]), euler(r)
                    corners = [vadd(cp, mat_vec(rm, vsub(q, cp))) for q in corners]
                pts += [(q, kind) for q in corners]
            self.pts[b["name"]] = pts
            if b["name"] in self.soft.soft:
                got = self.soft.points(b["name"])
                self.pts[b["name"]] = [(q, "body") for q, w in got]
                self.wts[b["name"]] = [w for q, w in got]

    def points(self, pose, bone):
        """(model point, kind) of every corner and centre of the bone's cubes in this pose (a soft bone's slices too)."""
        if bone in self.wts:
            seen = {}

            def world(b):
                if b not in seen:
                    seen[b] = self.rig.bone_world(pose, b)
                return seen[b]
            return [(self.soft.place(q, w, world), k) for (q, k), w in zip(self.pts[bone], self.wts[bone])]
        P, R = self.rig.bone_world(pose, bone)
        piv = self.bones[bone]["pivot"]
        return [(vadd(P, mat_vec(R, vsub(q, piv))), k) for q, k in self.pts[bone]]

    def inside_any(self, pose, bones, pts, shrink):
        """The model points lying inside any cube of the bones (each shrunk by shrink px on every side)."""
        groups = []   # each bone once: its turn, and its cubes with a box round them all (in the bone's own frame)
        for bone in bones:
            P, R = self.rig.bone_world(pose, bone)
            Rt, piv = transpose(R), self.bones[bone]["pivot"]
            cubes = []
            for c in self.bones[bone].get("cubes", []):
                r = c.get("rotation")
                turned = r and any(abs(v) > 1e-6 for v in r)
                cubes.append((c["origin"], c["size"], c.get("pivot", [0, 0, 0]), transpose(euler(r)) if turned else None))
            if cubes:
                lo, hi = [1e9] * 3, [-1e9] * 3
                for o, s, cp, ct in cubes:   # a turned cube can lie anywhere within its corners' reach of its pivot
                    if ct is None:
                        a, b = o, [o[i] + s[i] for i in range(3)]
                    else:
                        r = max(vlen(vsub([o[0] + s[0] * i, o[1] + s[1] * j, o[2] + s[2] * k], cp))
                                for i in (0, 1) for j in (0, 1) for k in (0, 1))
                        a, b = [cp[i] - r for i in range(3)], [cp[i] + r for i in range(3)]
                    lo = [min(lo[i], a[i]) for i in range(3)]
                    hi = [max(hi[i], b[i]) for i in range(3)]
                groups.append((P, Rt, piv, cubes, lo, hi))
        out = []
        for p in pts:
            hit = False
            for P, Rt, piv, cubes, lo, hi in groups:
                d = vsub(p, P)
                q = [piv[i] + Rt[i][0] * d[0] + Rt[i][1] * d[1] + Rt[i][2] * d[2] for i in range(3)]
                if not all(lo[i] + shrink < q[i] < hi[i] - shrink for i in range(3)):
                    continue
                for o, s, cp, ct in cubes:
                    qq = vadd(cp, mat_vec(ct, vsub(q, cp))) if ct is not None else q
                    if all(o[i] + shrink < qq[i] < o[i] + s[i] - shrink for i in range(3)):
                        hit = True
                        break
                if hit:
                    break
            if hit:
                out.append(p)
        return out

    def inside(self, pose, bone, p, shrink):
        """Whether model point p lies inside one of the bone's cubes shrunk by shrink px on every side."""
        P, R = self.rig.bone_world(pose, bone)
        piv = self.bones[bone]["pivot"]
        q = vadd(piv, mat_vec(transpose(R), vsub(p, P)))
        for c in self.bones[bone].get("cubes", []):
            o, s, r = c["origin"], c["size"], c.get("rotation")
            qq = q
            if r and any(abs(v) > 1e-6 for v in r):
                cp = c.get("pivot", [0, 0, 0])
                qq = vadd(cp, mat_vec(transpose(euler(r)), vsub(q, cp)))
            if all(o[i] + shrink < qq[i] < o[i] + s[i] - shrink for i in range(3)):
                return True
        return False


def paw_turn(n_m, toe_m, splay=0.0, hook=0.0):
    """A paw's turn in the model's frame: its sole on a surface of normal n_m, toes toward toe_m, turned splay degrees
    about the normal (outward for a positive splay on the left side), its claws hooked hook degrees down into it."""
    y = unit(n_m)
    t = unit(vsub(toe_m, sc(y, dot(toe_m, y))))
    z = sc(t, -1.0)
    base = from_axes(cross(y, z), y, z)
    return mat_mul(mat_mul(base, turn_y(splay)), euler([hook, 0.0, 0.0]))


def set_paw(rig, pose, tag, R_des):
    f_n = LEGS[tag][2]
    pose.pop(f_n, None)
    _, Rp = rig.bone_world(pose, f_n)
    pose[f_n] = {"rotation": rot(mat_mul(transpose(Rp), R_des))}


# --- one pose: built from its spec, then checked ----------------------------------------------------------------------
def pose_of(spec, tree, badger):
    """Builds the pose a spec asks for. With settle (px), the frame is first moved along his back till the gripping
    paws' wrists sit that high on average in it (on a limb's steps the wood under his middle is not where his paws
    rest): the spec's frame is replaced by the settled one."""
    made = build_pose(spec, tree, badger)
    if spec.get("settle") is not None:
        for _ in range(3):
            ys = [g["wrist"][1] for g in made["grips"].values() if "hit" in g]
            fr = spec["frame"]
            shift = (sum(ys) / len(ys) - spec["settle"]) * PX
            if abs(shift) < 0.002:
                break
            spec["frame"] = Frame(vadd(fr.at, sc(fr.to_world([0.0, 1.0, 0.0]), shift)), *[list(c) for c in zip(*fr.m)])
            made = build_pose(spec, tree, badger)
    return made


def build_pose(spec, tree, badger):
    """Builds the pose a spec asks for: the bone rotations, the grips, the chunk."""
    rig = badger.rig
    fr = spec["frame"]
    pose = {}
    for bone, r in spec.get("spine", {}).items():
        pose[bone] = {"rotation": list(r)}
    face = dict(spec.get("face", {}))
    if face:
        rig.set_face(pose, **face)
    if spec.get("tongue_out"):
        pose["tongue"]["position"] = [0.0, 0.0, -spec["tongue_out"]]
    for i, r in enumerate(spec.get("tail", ())):
        pose["tail_%d" % (i + 1)] = {"rotation": list(r)}
    grips = {}
    for tag, g in spec["paws"].items():
        upper, lower, paw = LEGS[tag]
        side = 1.0 if tag[1] == "l" else -1.0
        pole = g.get("pole", rig.legs[tag]["pole"])
        if "free_w" in g:
            g = dict(g, free=fr.model(g["free_w"]))
        for k in ("sole", "toe", "onto", "lay"):
            if k + "_w" in g:
                g = dict(g, **{k: fr.to_model(g[k + "_w"])})
        if "at_w" in g:
            g = dict(g, at=fr.model(g["at_w"]))
        if "free" in g:   # a paw in the air or holding: its wrist and turn given in the model's frame
            if "sole" in g:   # its sole toward a way, toes toward another
                R_des = paw_turn(sc(g["sole"], -1.0), g.get("toe", [0.0, 0.0, -1.0]), hook=g.get("hook", 0.0))
            else:
                R_des = g.get("turn_m") or euler(g.get("turn", [0, 0, 0]))
            rig.solve_leg_exact(pose, tag, g["free"], pole=pole)
            if "flex" in g:   # a relaxed paw: bent only so far from its forearm (a number, or the wrist's three turns)
                fx = g["flex"]
                pose[paw] = {"rotation": list(fx) if isinstance(fx, (list, tuple)) else [fx, 0.0, 0.0]}
            else:
                set_paw(rig, pose, tag, R_des)
            grips[tag] = {"holds": g.get("holds"), "wrist": list(g["free"]), "R": R_des, "rakes": g.get("rakes")}
            continue
        # a grip: from where the paw wants to be, down onto the wood along the back's way down
        home = g["at"]
        down = fr.to_world(sc(g.get("onto", [0.0, -1.0, 0.0]), 1.0))
        start = fr.world(vadd(home, sc(fr.to_model(down), -4.0)))
        hit = tree.cast(start, down, g.get("reach", 1.0), comb=g.get("comb", False))
        if not hit:   # no wood under it: left where it wanted to be, a fault
            R_des = euler([0, 0, 0])
            rig.solve_leg_exact(pose, tag, home, pole=pole)
            set_paw(rig, pose, tag, R_des)
            grips[tag] = {"holds": None, "wrist": list(home), "R": R_des, "nowood": True}
            continue
        n_m = unit(g["lay"]) if g.get("lay") else fr.to_model(hit["normal"])   # lay: flat along a way (a slope)
        toe = g.get("toe", [0.0, 0.0, -1.0])
        R_des = paw_turn(n_m, toe, splay=side * g.get("splay", 0.0), hook=g.get("hook", 0.0))
        piv = badger.bones[paw]["pivot"]
        rel = [(mat_vec(R_des, vsub(q, piv)), k) for q, k in badger.pts[paw]]
        lows = [(dot(r, n_m), k) for r, k in rel]
        pad = min(v for v, k in lows if k == "pad")
        claw = min([v for v, k in lows if k == "claw"] + [pad])
        h = max(-pad, -claw - 0.6)   # pads flat on it, the claws in up to 0.6 px (lifted if they would go deeper)
        wrist = vadd(fr.model(hit["at"]), sc(n_m, h))
        n_w = fr.to_world(n_m)
        on_comb = hit["what"] == "comb"
        lifted = 0.0
        for _ in range(12):   # stepped wood (a limb's quarter steps): lifted till no pad is in it, no claw deeper than 0.6
            ins = [(tree.depth(fr.world(vadd(wrist, r)), n_w, on_comb), k) for r, k in rel]
            lift = max([d - 0.05 for d, k in ins if k == "pad"] + [d - 0.6 for d, k in ins if k == "claw"] + [0.0])
            if lift <= 0.0 or lifted > 3.0:   # (never more than 3 px: past that the paw is wrongly placed, a fault)
                break
            wrist = vadd(wrist, sc(n_m, lift + 0.02))
            lifted += lift + 0.02
        rig.solve_leg_exact(pose, tag, wrist, pole=pole)
        set_paw(rig, pose, tag, R_des)
        grips[tag] = {"holds": hit["what"], "wrist": wrist, "R": R_des, "hit": hit, "n": n_w}
    made = {"pose": pose, "grips": grips, "chunk": None}
    ch = spec.get("chunk")
    if ch:   # a piece of comb: a box in the model's frame, or held in the jaws (placed from the jaw bone)
        if ch.get("in"):
            P, R = rig.bone_world(pose, ch["in"])
            at = vadd(P, mat_vec(R, vsub(ch["at"], badger.bones[ch["in"]]["pivot"])))
            made["chunk"] = {"at": at, "R": mat_mul(R, euler(ch.get("turn", [0, 0, 0]))), "size": ch["size"]}
        else:
            made["chunk"] = {"at": list(ch["at"]), "R": euler(ch.get("turn", [0, 0, 0])), "size": ch["size"]}
    return made


def leg_angles(rig, pose, tag):
    upper, lower, paw = LEGS[tag]
    P0, Rpar = rig.bone_world(pose, rig.legs[tag]["parent"])
    P1, _ = rig.bone_world(pose, upper)
    P2, _ = rig.bone_world(pose, lower)
    P3, _ = rig.bone_world(pose, paw)
    a, b = unit(vsub(P2, P1)), unit(vsub(P3, P2))
    flex = math.degrees(math.acos(max(-1.0, min(1.0, dot(a, b)))))
    line = vsub(P3, P1)
    off = vsub(vsub(P2, P1), sc(unit(line), dot(vsub(P2, P1), unit(line))))
    off_par = mat_vec(transpose(Rpar), off)   # in the chest's or hips' own frame: +z is backward
    bend = off_par[2] / (vlen(off_par) or 1.0)
    return flex, bend, vlen(off_par), P3


def check(spec, made, tree, badger):
    rig, pose, fr = badger.rig, made["pose"], spec["frame"]
    rows = []

    def row(what, paw, value, line, ok):
        rows.append({"what": what, "paw": paw, "value": value, "line": line, "ok": bool(ok)})

    holding = 0
    for tag, g in made["grips"].items():
        upper, lower, paw = LEGS[tag]
        got = rig.bone_world(pose, paw)[0]
        miss = vlen(vsub(got, g["wrist"]))
        row("reach", tag, round(miss, 3), "0.05 px", miss <= 0.05)
        flex, bend, off, _ = leg_angles(rig, pose, tag)
        ok = flex <= 150.0 and (off < 0.3 or bend >= -0.25)
        row("elbow" if tag[0] == "f" else "knee", tag, "%d deg, %s" % (round(flex), "back" if bend > 0.25 else
            ("out" if bend >= -0.25 else "FORWARD")), "150 deg, never forward", ok)
        w = pose[paw]["rotation"]
        row("wrist" if tag[0] == "f" else "ankle", tag, "%d / %d / %d" % tuple(round(v) for v in w), "90 / 50 / 55",
            abs(w[0]) <= 90.5 and abs(w[1]) <= 50 and abs(w[2]) <= 55)
        pts = badger.points(pose, paw)
        if g.get("nowood"):
            row("touching", tag, "no wood", "0.5 px", False)
        if "hit" in g:
            n = g["n"]
            comb = g["hit"]["what"] == "comb"
            hts = [(tree.height(fr.world(q), n, comb), k) for q, k in pts]
            near = min(h for h, _ in hts)
            pad = max([-h for h, k in hts if k == "pad"] + [0.0])
            claw = max([-h for h, k in hts if k == "claw"] + [0.0])
            row("touching", tag, round(max(near, 0.0), 2), "0.5 px", near <= 0.5)
            row("pads in", tag, round(pad, 2), "0.1 px", pad <= 0.1)
            row("claws in", tag, round(claw, 2), "0.9 px", claw <= 0.9)
            holding += 1
        elif g.get("holds") == "chunk" and made.get("chunk"):
            ch = made["chunk"]
            d = min(chunk_distance(ch, q) for q, _ in pts)
            row("on the chunk", tag, round(max(d, 0.0), 2), "0.5 px", d <= 0.5)
        if g.get("rakes"):   # a paw raking the comb: its claws in the wax, its pads out of it
            ds = [(tree.depth(fr.world(q), comb=True), k) for q, k in pts]
            claw = max([d for d, k in ds if k == "claw"] + [0.0])
            pad = max([d for d, k in ds if k == "pad"] + [0.0])
            if claw <= 0.0:   # not in yet: how far the nearest claw is from the wax (minus), px
                claw = -16.0 * min(box_distance(wax(tree), fr.world(q)) for q, k in pts if k == "claw")
            row("claws in the comb", tag, round(claw, 2), "0.2 to 1.2 px", 0.2 <= claw <= 1.2)
            row("pads in", tag, round(pad, 2), "0.1 px", pad <= 0.1)
        hits = badger.inside_any(pose, TORSO, [q for q, k in pts], 1.0)
        row("in himself", tag, len(hits), "none", not hits)
    lick = spec.get("licks")
    if lick:
        paw_pts = [q for q, k in badger.points(pose, LEGS[lick][2])]
        tongue = [q for q, _ in badger.points(pose, "tongue")]
        d = min(vlen(vsub(a, b)) for a in tongue for b in paw_pts)
        row("tongue on the paw", lick, round(d, 2), "0.6 px", d <= 0.6)
    if made.get("chunk") and (spec["chunk"].get("in") == "jaw" or spec.get("bites")):
        # at his mouth: the gap between the jaw and the snout, well forward (touching his head anywhere is not enough)
        P, R = rig.bone_world(pose, "head")
        mouth = vadd(P, mat_vec(R, vsub(MOUTH, badger.bones["head"]["pivot"])))
        d = chunk_distance(made["chunk"], mouth)
        row("chunk in the jaws", "", round(max(d, 0.0), 2), "1 px from his mouth", d <= 1.0)
    if made.get("chunk"):   # the chunk itself never in the wood
        ch = made["chunk"]
        h = [v / 2 for v in ch["size"]]
        pts = [vadd(ch["at"], mat_vec(ch["R"], [a * h[0], b * h[1], c * h[2]]))
               for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1)]
        d = max(tree.depth(fr.world(q), comb=True) for q in pts)
        row("chunk in the wood", "", round(d, 2), "0.3 px", d <= 0.3)
    need = 2 if spec.get("push") or spec.get("sits") else 3
    row("paws holding", "", holding, "at least %d" % need, holding >= need)
    deep = 0.0
    worst = ""
    for b in badger.bones:
        if b.endswith("_paw") or b in ("root", "body"):
            continue
        allow = 0.5 if b.endswith("_lower") else 0.3
        for q, _ in badger.points(pose, b):
            dd = tree.depth(fr.world(q), comb=True)
            if dd - allow > deep:
                deep, worst = dd - allow, b
    row("body in the wood", worst, round(deep, 2), "0 px past its allowance", deep <= 0.0)
    return rows


def chunk_out(fr, ch):
    """The chunk for the page: its middle in the world and its turn (the frame's turn times its own), its size."""
    if not ch:
        return None
    return {"at": [round(c, 4) for c in fr.world(ch["at"])], "size": [round(v * PX, 4) for v in ch["size"]],
            "m": [[round(v, 6) for v in r] for r in mat_mul(fr.m, ch["R"])]}


def chunk_distance(ch, q):
    """How far model point q lies from the chunk's box (minus inside it), px."""
    rel = mat_vec(transpose(ch["R"]), vsub(q, ch["at"]))
    out = [abs(rel[i]) - ch["size"][i] / 2 for i in range(3)]
    if all(v < 0 for v in out):
        return max(out)
    return vlen([max(v, 0.0) for v in out])


def ground(tree, x, z, y):
    """The wood's top under (x, z), cast down from height y (blocks)."""
    hit = tree.cast([x, y, z], [0.0, -1.0, 0.0], 3.0)
    return hit["at"] if hit else [x, y - 3.0, z]


def slope_frame(tree, hind, front, mid=None, lift=0.0, roll=0.0, pitch=0.0):
    """The model on wood sloping from the ground under hind to the ground under front (blocks): its head up the slope,
    its back square to it, the origin over the ground under mid (or halfway) moved lift px along his back; roll degrees
    turns his back about his length (his right side down for a positive roll), pitch tips his nose down."""
    ga, gb = ground(tree, hind[0], hind[2], hind[1] + 0.4), ground(tree, front[0], front[2], front[1] + 0.4)
    fwd = unit(vsub(gb, ga))
    back = unit(vsub([0.0, 1.0, 0.0], sc(fwd, fwd[1])))
    if pitch:
        a = math.radians(pitch)
        fwd, back = unit(vsub(sc(fwd, math.cos(a)), sc(back, math.sin(a)))), unit(vadd(sc(back, math.cos(a)), sc(fwd, math.sin(a))))
    if roll:
        a = math.radians(roll)
        back = unit(vadd(sc(back, math.cos(a)), sc(cross(fwd, back), math.sin(a))))
    m = ground(tree, mid[0], mid[2], mid[1] + 0.4) if mid else sc(vadd(ga, gb), 0.5)
    return frame(vadd(m, sc(back, lift * PX)), fwd, back)


# --- the poses ---------------------------------------------------------------------------------------------------------
def specs(trees):
    """The key poses, my picks inside the plan's picture; each names its tree and is posed on its real wood."""
    W = [-1.0, 0.0, 0.0]          # west
    UP = [0.0, 1.0, 0.0]
    out = []
    # A, the climb, on tree 0's trunk: its west face (x = -1) is clear bark one block wide (z -1 to 0) from 3 to 7
    # blocks up (a limb stub beside it at 6.5, limbs over it from 7)
    belly = -2.4                  # the model's y 0 this far (px) behind the bark: the belly about 1.5 px off it
    on_west = lambda y, z: [-1.0 - belly * PX, y, z]
    climb_pole_f = lambda s: [s * 1.0, 0.55, 0.35]
    climb_pole_h = lambda s: [s * 1.0, 0.45, 0.6]
    out.append({
        "name": "climb_reach", "group": "A, up", "title": "Up the trunk: reaching",
        "note": "Front paws stretched up the bark, claws hooked in; the hind feet pushed down low; belly close to the "
                "bark, elbows and knees out to the sides as the zoo badger on the palm trunk does.",
        "tree": 0, "frame": frame(on_west(5.6, -0.5), UP, W),
        "spine": {"chest": [-4, 0, 0], "hips": [3, 0, 0], "neck": [-14, 0, 0], "head": [-8, 0, 0]},
        "tail": ([6, 0, 0], [3, 0, 0], [1, 0, 0]),
        "face": {"brow_rx": 2.0, "brow_rz": 2.0, "gaze_y": 0.6},
        "paws": {
            "fl": {"at": [3.0, 0, -8.0], "hook": 28, "splay": 8, "pole": climb_pole_f(1)},
            "fr": {"at": [-3.0, 0, -7.4], "hook": 28, "splay": 8, "pole": climb_pole_f(-1)},
            "hl": {"at": [3.6, 0, 7.4], "hook": 18, "splay": 22, "pole": climb_pole_h(1)},
            "hr": {"at": [-3.6, 0, 7.6], "hook": 18, "splay": 22, "pole": climb_pole_h(-1)},
        },
    })
    out.append({
        "name": "climb_gather", "group": "A, up", "title": "Up the trunk: the hind feet brought up",
        "note": "The hitch: front paws hold high while both hind feet come up together under the belly, the back "
                "arched off the bark, ready to push.",
        "tree": 0, "frame": frame(on_west(5.85, -0.5), UP, W), "push": True,
        "spine": {"waist": [6, 0, 0], "chest": [-6, 0, 0], "hips": [10, 0, 0], "neck": [-12, 0, 0], "head": [-6, 0, 0]},
        "tail": ([2, 0, 0], [3, 0, 0], [1, 0, 0]),
        "face": {"brow_rx": 2.0, "brow_rz": 2.0, "gaze_y": 0.6},
        "paws": {
            "fl": {"at": [3.0, 0, -7.4], "hook": 28, "splay": 8, "pole": climb_pole_f(1)},
            "fr": {"at": [-3.0, 0, -7.6], "hook": 24, "splay": 8, "pole": climb_pole_f(-1)},
            "hl": {"at": [4.2, 0, 3.0], "hook": 18, "splay": 30, "pole": climb_pole_h(1)},
            "hr": {"at": [-4.2, 0, 3.2], "hook": 18, "splay": 30, "pole": climb_pole_h(-1)},
        },
    })
    # the rear at the foot: hind feet on the ground west of the trunk (z 0 to 1 is clear of roots there), front paws
    # on its west face (x = -1, three blocks tall), the back toward the open west
    rear = frame([-0.911, 0.561, 0.502], [0.359, 0.933, 0.0], [-0.933, 0.359, 0.0])   # (his hips at the trunk's foot)
    into_bark = unit(rear.to_model([1.0, 0.0, 0.0]))
    out.append({
        "name": "rear", "group": "A, up", "title": "At the foot: reared up, sniffing",
        "note": "Standing on his hind feet against the trunk, front paws on the bark at shoulder height, nose up "
                "toward the comb's smell (the PBS badger does this at the post's foot before climbing).",
        "tree": 0, "frame": rear,
        "spine": {"chest": [-2, 0, 0], "neck": [-18, 0, 0], "head": [-12, 0, 0]},
        "tail": ([68, 0, 0], [24, 0, 0], [12, 0, 0]),
        "face": {"brow_rx": 1.0, "brow_rz": 1.0, "gaze_y": 0.8, "ear_l": (4.0, 0.0, 0.0)},
        "paws": {
            "fl": {"at": [3.2, 2.1, -10.0], "onto": into_bark, "hook": 22, "reach": 1.2, "pole": [0.6, 0.3, 1.0]},
            "fr": {"at": [-3.2, 2.0, -9.7], "onto": into_bark, "hook": 22, "reach": 1.2, "pole": [-0.6, 0.3, 1.0]},
            "hl": {"at": [2.6, 3.7, 9.6], "onto": rear.to_model([0, -1, 0]), "toe": rear.to_model([1.0, 0.0, 0.0]),
                   "splay": 10, "reach": 1.2},
            "hr": {"at": [-2.6, 3.7, 9.6], "onto": rear.to_model([0, -1, 0]), "toe": rear.to_model([1.0, 0.0, 0.0]),
                   "splay": 10, "reach": 1.2},
        },
    })
    # over the top: tree 0's trunk is bare on its north face (z = -2) from x -1 to -0.3 up to its top at 9 blocks, an
    # open ledge a block deep behind it; hind feet on the face, chest over the edge, front paws on the top
    north = frame([-0.702, 9.108, -1.757], [-0.001, 0.998, 0.069], [0.116, 0.068, -0.991])   # the north face's top
    out.append({
        "name": "over", "group": "A, up", "title": "Over the top: hauling up",
        "note": "Where the bark turns over, the front paws are on top and pull while the hind feet push on the face "
                "below, the back bent over the edge (my pick for the move onto the fork; the climb's ways are fitted to "
                "each tree in step 2).",
        "tree": 0, "frame": north, "push": True,
        "spine": {"waist": [22, 0, 0], "chest": [38, 0, 0], "neck": [8, 0, 0], "head": [-6, 0, 0]},
        "tail": ([8, 0, 0], [4, 0, 0], [2, 0, 0]),
        "face": {"brow_rx": 2.0, "brow_rz": 2.0, "gaze_y": -0.3},
        "paws": {
            "fl": {"at_w": [-0.735, 8.888, -1.764], "onto_w": [0, -1, 0], "toe_w": [0, 0, 1], "hook": 24, "splay": 10,
                   "reach": 0.5, "pole": [0.6, 1.0, 0.0]},
            "fr": {"at_w": [-0.457, 9.026, -1.73], "onto_w": [0, -1, 0], "toe_w": [0, 0, 1], "hook": 24, "splay": 10,
                   "reach": 0.5, "pole": [-0.6, 1.0, 0.0]},
            "hl": {"at": [3.4, 0, 6.4], "hook": 18, "splay": 22, "pole": climb_pole_h(1)},
            "hr": {"at": [-3.4, 0, 6.6], "hook": 18, "splay": 22, "pole": climb_pole_h(-1)},
        },
    })
    # up the limb: tree 0's comb limb, his way's own spots (about 38 degrees steep here)
    path = trees[0].t["roomy"]["path"]
    walk = frame([0.188, 9.848, -5.453], [0.011, 0.581, -0.814], [-0.008, 0.814, 0.581])   # path[40] to [47], settled
    out.append({
        "name": "limb_walk", "group": "A, up", "title": "Up the limb: a careful steep walk",
        "note": "Belly low, claws gripping each step of the limb, one front paw reaching for the next hold while the "
                "other three hold; the tail low behind for balance.",
        "tree": 0, "frame": walk, "settle": 1.6,
        "spine": {"chest": [-3, 0, 0], "neck": [-4, 0, 0], "head": [4, 0, 0]},
        "tail": ([10, 0, 0], [2, 0, 0], [1, 0, 0]),
        "face": {"brow_rx": 2.0, "brow_rz": 2.0, "gaze_y": 0.2},
        "paws": {
            "fl": {"free": [2.6, 2.4, -6.4], "turn": [30, 0, 0], "pole": [0.4, 0.2, 1.0]},
            "fr": {"at": [-1.67, 0.628, -4.262], "onto_w": [0, -1, 0], "lay": [0, 1, 0], "hook": 20, "splay": 6},
            "hl": {"at": [0.692, -0.483, 4.895], "onto_w": [0, -1, 0], "lay": [0, 1, 0], "hook": 14, "splay": 10},
            "hr": {"at": [-2.5, 0, 7.0], "onto_w": [0, -1, 0], "lay": [0, 1, 0], "hook": 14, "splay": 10},
        },
    })
    # the swipe at tree 0's comb: it hangs ahead of the limb's end, its top plate ending at z -11.09 a third of a block
    # below the limb's top; a slot a quarter wide is open between it and the limb's end at x 0.25 to 0.5, the air open
    # west of x 0.25. He lies flat on the end, reaches over it and hooks the plate's edge with his right front claws.
    hook = frame([0.18, 13.07, -10.785], [-0.035, -0.18, -0.983], [0.2, 0.963, -0.183])
    out.append({
        "name": "hook", "group": "A, the raid", "title": "The swipe: reaching over, claws in the comb",
        "note": "Flat on the limb's end, the hind claws dug in, he leans out over it and hooks his right front claws over "
                "the comb's top edge, the left front paw lifted clear of the limb rising ahead.",
        "tree": 0, "frame": hook,
        "spine": {"chest": [-4, 0, 0], "neck": [0, 0, 0], "head": [18, 0, 0]},
        "tail": ([10, 0, 0], [4, 0, 0], [2, 0, 0]),
        "face": {"brow_rx": 3.0, "brow_rz": 3.0, "jaw": 6.0, "gaze_y": -0.8, "gaze_x": -0.4},
        "paws": {
            "fr": {"at_w": [0.17, 13.0, -11.15], "onto_w": [0, -1, 0], "toe_w": [0, -0.3, -1], "hook": 44, "comb": True,
                   "reach": 0.5, "pole": [-1.0, 0.6, 0.4]},
            "fl": {"free": [2.0, 3.4, -6.6], "flex": 30, "pole": [0.1, 0.5, 1.0]},
            "hl": {"at_w": [0.419, 13.343, -10.202], "onto_w": [0, -1, 0], "lay_w": [0, 1, 0], "hook": 20, "splay": 24,
                   "pole": [1.0, 0.3, 0.6]},
            "hr": {"at_w": [0.3, 13.424, -10.36], "onto_w": [0, -1, 0], "lay_w": [-0.45, 1, 0], "hook": 24, "splay": 14},
        },
    })
    tear = frame([0.423, 13.201, -10.353], [0.162, 0.568, -0.807], [0.12, 0.8, 0.588])   # rolled toward the comb's side
    out.append({
        "name": "tear", "group": "A, the raid", "title": "The tear: a chunk ripped off",
        "note": "The paw pulled back up over the limb's edge with a chunk of comb in its claws (wax and honey, about a "
                "third of a block); the comb's block turns raided at this moment.",
        "tree": 0, "frame": tear,
        "spine": {"waist": [4, 0, 0], "chest": [6, 0, -4], "neck": [2, 0, 0], "head": [6, 0, 0]},
        "tail": ([14, 0, 0], [4, 0, 0], [2, 0, 0]),
        "face": {"brow_rx": 3.0, "brow_rz": 3.0, "jaw": 10.0, "gaze_y": -0.6, "gaze_x": -0.6},
        "chunk": {"in": "leg_fr_paw", "at": [-2.4, -1.1, -5.4], "size": [3.4, 2.4, 3.0], "turn": [0, 10, 0]},
        "paws": {
            "fr": {"free_w": [0.215, 13.543, -10.511], "sole_w": [0.2, -1.0, -0.4], "toe_w": [0, 0, -1], "hook": 30,
                   "holds": "chunk", "pole": [-1.0, 0.6, 0.6]},
            "fl": {"at_w": [0.792, 13.639, -10.591], "onto_w": [0, -1, 0], "lay": [0, 1, 0], "hook": 20, "splay": 12},
            "hl": {"at_w": [0.66, 13.4, -9.9], "onto_w": [0, -1, 0], "lay": [0, 1, 0], "hook": 20, "splay": 14},
            "hr": {"at_w": [0.34, 13.4, -9.9], "onto_w": [0, -1, 0], "lay": [0, 1, 0], "hook": 20, "splay": 14},
        },
    })
    # eating on the limb's end: the top there is flat (13.25) a block across and half a block deep, the limb stepping
    # down behind it a quarter at a time and up a quarter ahead of it; he lies with his chest on the flat, hind feet on
    # the steps behind, head held up over the step ahead (bowed low, it would go into it). Each pose's place was fitted
    # (tools/badger_pose_fit.py); they differ by a pixel or two, as a body shifts while it eats.
    hind_lie = lambda s: {"at": [s * 3.2, 0, 7.4], "onto_w": [0, -1, 0], "lay_w": [0, 1, 0], "hook": 18, "splay": 22,
                          "pole": [s * 1.0, 0.3, 0.6]}
    bite = frame([0.525, 13.384, -10.323], [0.007, 0.28, -0.96], [-0.015, 0.96, 0.28])
    out.append({
        "name": "to_mouth", "group": "A, the raid", "title": "Chunk to mouth",
        "note": "Lying along the limb's end, hind claws holding, he brings the chunk up in his right front claws and "
                "turns his head down to it, jaws open (my pick: lying, as a badger eats on the ground, not sitting up; "
                "the leaves are three quarters of a block over the limb here; the left paw stays braced, as the end "
                "is narrow and stepped).",
        "tree": 0, "frame": bite, "sits": True, "bites": True,
        "spine": {"waist": [2, 0, 0], "chest": [-2.5, 0.6, 0], "neck": [24.2, -1.9, -1.0], "head": [23.2, 0.3, -6]},
        "tail": ([12, 0, 0], [4, 0, 0], [2, 0, 0]),
        "face": {"brow_rx": 1.0, "brow_rz": 1.0, "jaw": 16.0, "gaze_y": -0.9},
        "chunk": {"in": "leg_fr_paw", "at": [-2.4, -1.1, -5.4], "size": [3.4, 2.4, 3.0], "turn": [0, 10, 0]},
        "paws": {
            "fr": {"free": [-3.122, 4.026, -7.247], "flex": [43.1, 15.7, 0], "holds": "chunk", "pole": [-1.0, 0.2, 1.0]},
            "fl": {"at": [3.819, 1.669, -3.257], "onto_w": [0, -1, 0], "lay_w": [0, 1, 0], "hook": 18, "splay": 10},
            "hl": dict(hind_lie(1.0), at=[3.345, -0.414, 7.326]), "hr": hind_lie(-1.0),
        },
    })
    out.append({
        "name": "chew", "group": "A, the raid", "title": "Chewing",
        "note": "The chunk in his jaws, head tipped to chew on the side teeth, the front paws back on the limb; the "
                "chunk is smaller at each bite (a size step in the duet).",
        "tree": 0, "frame": frame([0.537, 13.255, -10.365], [-0.004, 0.281, -0.96], [-0.055, 0.958, 0.281]),
        "spine": {"waist": [2, 0, 0], "chest": [2, 4.1, 0], "neck": [-4, 6, 0], "head": [2, 19.2, 14]},
        "tail": ([12, 0, 0], [4, 0, 0], [2, 0, 0]),
        "face": {"brow_rx": 1.0, "brow_rz": 1.0, "jaw": 9.0, "blink": 0.4, "gaze_y": -0.5},
        "chunk": {"in": "jaw", "at": [0.0, 4.6, -12.2], "size": [2.8, 2.0, 2.4], "turn": [0, 20, 0]},
        "paws": {
            "fl": {"at": [4.988, 2.638, -4.288], "onto_w": [0, -1, 0], "lay_w": [0, 1, 0], "hook": 18, "splay": 10},
            "fr": {"at": [-2.003, 1.321, -2.146], "onto_w": [0, -1, 0], "lay_w": [0, 1, 0], "hook": 18, "splay": 10},
            "hl": hind_lie(1.0), "hr": hind_lie(-1.0),
        },
    })
    # the licks: lying, the paw reaches forward low with its pads turned up and the head comes down over it (a paw lifted
    # under his chin cannot meet his mouth: the mouth is 6.6 px ahead of the neck's joint, such a paw 3 px from it)
    # each lick fitted on its own (the limb's end is not the same on both sides); the left one a mirror of the right
    licks = {
        "fr": {"frame": [0.553, 13.359, -10.367], "chest": [0.46, -3.72, 0], "neck": [20.81, 35.68, 0],
               "head": [14.69, 31.71, 10], "free": [-4.249, 3.314, -7.481], "flex": [-20.9, 18.72, 0],
               "other": [3.819, 1.669, -3.257]},
        "fl": {"frame": [0.611, 13.242, -10.376], "axes": ([0.051, 0.274, -0.96], [-0.068, 0.96, 0.27]), "chest": [0.46, 3.72, 0], "neck": [20.81, -35.68, 0],
               "head": [11.0, -31.71, -10], "free": [4.249, 3.314, -7.481], "flex": [-20.9, -18.72, 0],
               "other": [-3.639, 1.603, -3.174]},
    }
    for side, tag, other, s in (("left", "fl", "fr", 1.0), ("right", "fr", "fl", -1.0)):
        k = licks[tag]
        out.append({
            "name": "lick_" + tag[1], "group": "A, the raid", "title": "Licking the %s paw" % side,
            "note": "The %s front paw reached forward with its pads turned up, his head turned down to it and the tongue "
                    "out on its sticky pads; the honey on it less with each lick (a layer drawn on the paw, Neon's model "
                    "untouched)." % side,
            "tree": 0, "frame": frame(k["frame"], *k.get("axes", ([0.007, 0.272, -0.962], [-0.015, 0.962, 0.272]))), "sits": True,
            "licks": tag, "tongue_out": 2.2,
            "spine": {"waist": [2, 0, 0], "chest": k["chest"], "neck": k["neck"], "head": k["head"]},
            "tail": ([12, 0, 0], [4, 0, 0], [2, 0, 0]),
            "face": {"brow_rx": 1.0, "brow_rz": 1.0, "jaw": 12.0, "tongue": -10.0, "blink": 0.5, "gaze_y": -0.8},
            "paws": {
                tag: {"free": k["free"], "flex": k["flex"], "pole": [s * 1.0, 0.2, 1.0]},
                other: {"at": k["other"], "onto_w": [0, -1, 0], "lay_w": [0, 1, 0], "hook": 18, "splay": 10},
                "hl": hind_lie(1.0), "hr": hind_lie(-1.0),
            },
        })
    # down: backing down the limb the way he came (facing up it), then tail first down the trunk, then the hop off
    back = frame([0.188, 9.358, -4.695], [0.0, 0.629, -0.777], [0.0, 0.777, 0.629])   # path[37] to [44], settled
    out.append({
        "name": "limb_back", "group": "A, down", "title": "Backing down the limb",
        "note": "Facing up the limb, he feels back and down for the next hold with a hind paw while the other three hold "
                "(turning round on a steep limb would look wrong); head low, looking back over his shoulder.",
        "tree": 0, "frame": back, "settle": 1.6,
        "spine": {"chest": [4, 0, 0], "neck": [6, -10, 0], "head": [8, -16, -6]},
        "tail": ([4, 0, 0], [2, 0, 0], [1, 0, 0]),
        "face": {"brow_rx": 2.0, "brow_rz": 2.0, "gaze_x": -0.8, "gaze_y": -0.2},
        "paws": {
            "fl": {"at": [2.123, -1.062, -4.593], "onto_w": [0, -1, 0], "lay": [0, 1, 0], "hook": 24, "splay": 6},
            "fr": {"at": [-2.5, 0, -4.0], "onto_w": [0, -1, 0], "lay": [0, 1, 0], "hook": 24, "splay": 6},
            "hl": {"at": [2.5, 0, 5.6], "onto_w": [0, -1, 0], "lay": [0, 1, 0], "hook": 14, "splay": 10},
            "hr": {"free": [-2.6, 2.6, 8.8], "turn": [-30, 0, 0], "pole": [-0.4, 0.2, 1.0]},
        },
    })
    out.append({
        "name": "trunk_down", "group": "A, down", "title": "Tail first down the trunk",
        "note": "Head up as on the way up, the front claws hooked high, one hind foot stretched down feeling for the "
                "bark below, the tail hanging down ahead of him (my pick: tail first; unsure what real ones do most).",
        "tree": 0, "frame": frame([-0.923, 4.441, -0.467], [-0.06, 0.998, 0.0], [-0.998, -0.06, -0.013]),
        "spine": {"chest": [-2, 0, 0], "hips": [6, 0, 0], "neck": [-10, 0, 0], "head": [10, 0, 0]},
        "tail": ([4, 0, 0], [2, 0, 0], [1, 0, 0]),
        "face": {"brow_rx": 2.0, "brow_rz": 2.0, "gaze_y": -0.9},
        "paws": {
            "fl": {"at": [3.0, 0, -6.6], "hook": 30, "splay": 8, "pole": climb_pole_f(1)},
            "fr": {"at": [-3.0, 0, -6.4], "hook": 30, "splay": 8, "pole": climb_pole_f(-1)},
            "hl": {"at": [3.6, 0, 6.2], "hook": 18, "splay": 22, "pole": climb_pole_h(1)},
            "hr": {"free": [-3.967, 2.843, 7.944], "turn": [-40, 0, 0], "pole": climb_pole_h(-1)},
        },
    })
    low = frame([-0.923, 1.291, 0.533], [0.044, 0.999, 0.0], [-0.999, 0.044, 0.0])   # a block and a quarter up the west face
    out.append({
        "name": "hop_off", "group": "A, down", "title": "The hop off",
        "note": "A block off the ground the front paws let go and push him back off the bark; he twists to look down at "
                "where he lands, hind feet last to leave.",
        "tree": 0, "frame": low, "push": True,
        "spine": {"waist": [-8, 0, 0], "chest": [-18, 0, 0], "neck": [-6, -14, 0], "head": [10, -20, -8]},
        "tail": ([2, 0, 0], [1, 0, 0], [0, 0, 0]),
        "face": {"brow_rx": 2.0, "brow_rz": 2.0, "gaze_x": -0.6, "gaze_y": -0.9},
        "paws": {
            "fl": {"free": [3.502, 3.188, -5.644], "turn": [-20, 0, 0], "pole": climb_pole_f(1)},
            "fr": {"free": [-2.909, 2.372, -4.738], "turn": [-20, 0, 0], "pole": climb_pole_f(-1)},
            "hl": {"at": [3.4, 0, 6.0], "hook": 12, "splay": 22, "pole": climb_pole_h(1)},
            "hr": {"at": [-3.4, 0, 6.2], "hook": 12, "splay": 22, "pole": climb_pole_h(-1)},
        },
    })
    # B, from the bark, on tree 8: its comb hangs against the trunk's north face (x -1 to 0, 8.25 to 10 blocks up);
    # the face beside it (x 0 to 1, z = 0) is bare bark from 8 to 10 blocks up. He clings there head up, his back to
    # the north, so the comb is on his left.
    NORTH = [0.0, 0.0, -1.0]
    cling = frame([0.36, 8.95, -belly * PX], UP, NORTH)
    rip = frame([0.416, 8.905, 0.142], [0.0, 1.0, 0.0], [0.038, 0.0, -0.999])   # fitted
    into = [0.0, 0.0, 1.0]
    out.append({
        "name": "b_rip", "group": "B, the raid", "title": "B: clinging beside the comb, ripping it",
        "note": "Hanging on the bark by his hind claws and his right front paw, he rakes the comb's side with his left "
                "front claws, head turned to it, eyes half shut (the bees are on him by now).",
        "tree": 1, "frame": rip,
        "spine": {"chest": [-5.7, 4.2, 0], "neck": [-6, 12, 0], "head": [-4, 14, 6]},
        "tail": ([6, 0, 0], [3, 0, 0], [1, 0, 0]),
        "face": {"brow_rx": 3.0, "brow_rz": 3.0, "jaw": 6.0, "blink": 0.5, "gaze_x": 0.6},
        "paws": {
            "fl": {"free_w": [0.054, 9.307, -0.316], "flex": [75, -30, -30], "rakes": True,
                   "pole": [1.0, 0.4, 0.2]},
            "fr": {"at_w": [0.58, 9.38, 0.0], "onto_w": into, "toe_w": [0, 1, 0], "hook": 28, "splay": 8,
                   "pole": climb_pole_f(-1)},
            "hl": {"at_w": [0.12, 8.5, 0.0], "onto_w": into, "toe_w": [0, 1, 0], "hook": 18, "splay": 22,
                   "pole": climb_pole_h(1)},
            "hr": {"at_w": [0.6, 8.52, 0.0], "onto_w": into, "toe_w": [0, 1, 0], "hook": 18, "splay": 22,
                   "pole": climb_pole_h(-1)},
        },
    })
    out.append({
        "name": "b_jaws", "group": "B, the raid", "title": "B: the chunk in his jaws",
        "note": "The chunk torn off and taken in his jaws, all four paws back on the bark, ready to climb down with it "
                "and eat at the tree's foot (lying there as in A's eating poses).",
        "tree": 1, "frame": cling,
        "spine": {"chest": [-2, 2, 0], "neck": [-8, 6, 0], "head": [-6, 8, 0]},
        "tail": ([6, 0, 0], [3, 0, 0], [1, 0, 0]),
        "face": {"brow_rx": 2.0, "brow_rz": 2.0, "jaw": 9.0, "blink": 0.3, "gaze_y": -0.4},
        "chunk": {"in": "jaw", "at": [0.0, 4.6, -12.2], "size": [2.8, 2.0, 2.4], "turn": [0, 20, 0]},
        "paws": {
            "fl": {"at_w": [0.14, 9.36, 0.0], "onto_w": into, "toe_w": [0, 1, 0], "hook": 28, "splay": 8,
                   "pole": climb_pole_f(1)},
            "fr": {"at_w": [0.58, 9.38, 0.0], "onto_w": into, "toe_w": [0, 1, 0], "hook": 28, "splay": 8,
                   "pole": climb_pole_f(-1)},
            "hl": {"at_w": [0.12, 8.5, 0.0], "onto_w": into, "toe_w": [0, 1, 0], "hook": 18, "splay": 22,
                   "pole": climb_pole_h(1)},
            "hr": {"at_w": [0.6, 8.52, 0.0], "onto_w": into, "toe_w": [0, 1, 0], "hook": 18, "splay": 22,
                   "pole": climb_pole_h(-1)},
        },
    })
    return out


def views(spec, made, badger):
    """Cameras: the badger whole, the paws close, from his other side, the whole tree."""
    fr = spec["frame"]
    mid = fr.world(badger.rig.bone_world(made["pose"], "waist")[0])
    x, y, z = [list(col) for col in zip(*fr.m)]
    up = [0.0, 1.0, 0.0]
    paws = [fr.world(g["wrist"]) for g in made["grips"].values()]
    pm = sc([sum(c) for c in zip(*paws)], 1.0 / len(paws))
    eye = lambda c, a, b, cz, h: vadd(c, vadd(vadd(sc(x, a), sc(y, b)), vadd(sc(z, cz), sc(up, h))))
    r3 = lambda v: [round(c, 3) for c in v]
    head = fr.world(badger.rig.bone_world(made["pose"], "head")[0])
    return {
        "comb": [r3(eye(head, -1.5, 0.5, -0.9, 0.5)), r3(head)],   # his head and paws at work, from his right front
        "badger": [r3(eye(mid, 1.6, 3.0, -0.2, 0.4)), r3(mid)],
        "paws": [r3(eye(pm, 2.4, 1.1, 0.0, 0.2)), r3(pm)],
        "other": [r3(eye(mid, -2.8, 1.3, 0.0, 0.2)), r3(mid)],
        "tree": [r3(vadd(mid, [-9.0 * (1 if mid[0] <= 0 else -1), 3.0, 7.0])), r3(vadd(mid, [0, 1.5, 0]))],
    }


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    if not SAMPLES.exists():
        sys.exit("No survey: run ./gradlew :savanna:test --tests com.antcolonies.savanna.worldgen.BadgerHiveReachTest")
    samples = json.loads(SAMPLES.read_text(encoding="utf-8"))
    picked = PICKED
    trees = [Tree(samples[i]) for i in picked]
    base = model_home()
    geo = json.loads((base / GEO).read_text(encoding="utf-8"))["minecraft:geometry"][0]
    badger = Badger(geo["bones"], load_rig_class()(geo["bones"]))
    poses, faults = [], 0
    for spec in specs(trees):
        tree = trees[spec["tree"]]
        made = pose_of(spec, tree, badger)
        rows = check(spec, made, tree, badger)
        bad = [r for r in rows if not r["ok"]]
        faults += len(bad)
        print("%-14s %s" % (spec["name"], "clean" if not bad else "%d faults" % len(bad)))
        for r in bad:
            print("      %-16s %-11s %-14s line %s" % (r["what"], SAY.get(r["paw"], r["paw"]), r["value"], r["line"]))
        fr = spec["frame"]
        bones = {b: v["rotation"] for b, v in made["pose"].items() if "rotation" in v}
        pos = {b: v["position"] for b, v in made["pose"].items() if v.get("position")}
        grips = [{"paw": SAY[t], "at": [round(c, 4) for c in fr.world(g["wrist"])],
                  "ok": all(r["ok"] for r in rows if r["paw"] == t)} for t, g in made["grips"].items()]
        poses.append({"name": spec["name"], "group": spec["group"], "title": spec["title"], "note": spec["note"],
                      "tree": spec["tree"], "at": [round(c, 5) for c in fr.at],
                      "m": [[round(fr.m[i][j], 6) for j in range(3)] for i in range(3)],
                      "bones": {b: [round(v, 3) for v in r] for b, r in bones.items()},
                      "pos": pos, "grips": grips, "checks": rows, "views": views(spec, made, badger),
                      "chunk": chunk_out(fr, made["chunk"])})
    if "--check" in sys.argv:
        sys.exit(1 if faults else 0)
    tex = "data:image/png;base64," + base64.b64encode((base / TEX).read_bytes()).decode()
    data = {
        "trees": [{"cells": tr.t["cells"], "comb": tr.t["comb"], "combs": tr.combs, "kind": tr.t["kind"],
                   "label": "tree %d" % (i + 1)} for i, tr in enumerate(trees)],
        "badger": {"bones": geo["bones"], "w": geo["description"]["texture_width"],
                   "h": geo["description"]["texture_height"], "texture": tex, "soft": SOFT},
        "poses": poses,
    }
    out = Path(args[0]) if args else ROOT / "references/badger_raid_poses.html"
    build(str(TOOLS / "badger_raid_poses.template.html"), data, out)
    print("faults: %d; page: %s" % (faults, out))


if __name__ == "__main__":
    main()
