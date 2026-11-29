"""The scrub hare's model maker (the model workshop, step 3: the plain 3D shape, 2026-11-28). Built from the outline the
user approved ("Ears look good", references/outlines/scrub_hare.json) and the brief (references/inspiration/
scrub_hare.brief.md): the hare sitting at rest, 0.81 blocks nose to tail, 0.91 to the ear tips, drawn at its real game
size (no scale in the renderer).

    python tools/scrub_hare_models.py                        boxes and bones
    python tools/workshop.py snapshot scrub_hare --note "..." keep this build as the next version
    python tools/workshop.py versions scrub_hare             the versions page with Compare against the pictures

Units are Minecraft model pixels (16 a block), the head to -Z, up +Y, left +X, as every maker. The outline's x (the
tail tip 0 to the snout 13) is z = 6.5 - x here, its y is y, its z (across) is x. The hare's own cube is half a model
pixel (the brief: 32 a block), so every box is a whole number of hare pixels; the ears alone go to half a hare pixel
(the user, 2026-11-28: "the ears specifically needs alot more detail"). The texture has 4 texture pixels a model pixel,
so even the ears' finest faces get whole texture pixels; the paint stage paints the body by hare pixels (2 x 2).

The shape is the outline's boxes, each made solid, every one on its bone (the outline's parts are named for them),
except the ears: each ear is a thin cup, as a real hare's (a rolled leaf of skin and cartilage), not a solid block.
Each slice of the outline's ear is a back wall (the ear's back, across its whole width) and an inner wall (the edge
toward the head, along its whole depth), open toward the front and the outside, so its pink inside shows from the
side and from the front as in picture 2; the rolled base and the rounded tip are solid. Plain colours here; the fur,
the white bib and the ears' colours come at the paint stage.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from model_parts import cube, paint_faces, png   # noqa: E402
import workshop                                    # noqa: E402

OUTLINE = workshop.load_outline("scrub_hare")
LENGTH = OUTLINE["length_px"]             # 13: the sitting hare, the tail tip to the nose
TEXELS = 4                                # texture pixels a model pixel (a quarter pixel each: the ears' finest step)

# --- shape numbers (the workshop's sliders) ---------------------------------------------------------------------------
EAR_WALL = 0.5          # the ear's back wall, front to back (one hare pixel)
EAR_INNER = 0.25        # the ear's inner wall, across (half a hare pixel: the thin rolled edge)
EAR_CUP_FROM = 10.0     # the ear is a solid rolled tube below this (its base) ...
EAR_CUP_TO = 14.0       # ... and a solid rounded tip above this
EYE_BULGE = 0.25        # how far the eye stands out of the side of the head (a hare's big bulging eye)

# which bone each outline part goes on (mirrored parts get _left / _right)
BONE_OF = {"tail": "tail", "rump": "hips", "hips": "hips", "loin": "hips", "waist": "chest", "ribs": "chest",
           "chest": "chest", "neck": "neck", "skull": "head", "brow": "head", "face": "head", "muzzle": "head",
           "nose": "nose", "jaw": "jaw", "thigh": "thigh", "shin": "shin", "hind foot": "foot",
           "front upper": "front_upper", "front lower": "front_lower", "front paw": "front_paw"}


def z_of(x):
    return LENGTH / 2 - x


def box(x0, x1, y0, y1, a0, a1, part):
    """A box from the outline's numbers: along x0..x1 (tail tip to snout), up y0..y1, across a0..a1."""
    z0, z1 = sorted((z_of(x0), z_of(x1)))
    return cube([a0, y0, z0], [a1, y1, z1], part)


# --- the bones' joints (model space: across, up, along) ---------------------------------------------------------------
# The trunk bends at the waist (the bound arches and stretches the back); the neck sits on the chest, the head on the
# neck; each ear turns at its base and bends half way (the brief); the legs fold at their real joints, read off the
# sitting outline: the hip at the top front of the haunch, the knee at its front foot, the heel (hock) behind, where
# the long foot starts; the shoulder inside the chest, the elbow, the wrist.
WAIST = (0.0, 5.5, z_of(6.0))
NECK = (0.0, 6.75, z_of(8.75))
HEAD = (0.0, 8.0, z_of(9.25))
JAW = (0.0, 7.0, z_of(10.75))
NOSE = (0.0, 7.5, z_of(12.75))
TAIL = (0.0, 3.0, z_of(1.25))
HIP = (1.5, 5.0, z_of(4.25))
KNEE = (1.5, 2.0, z_of(4.75))
HOCK = (1.5, 1.0, z_of(2.25))
SHOULDER = (1.0, 5.0, z_of(8.75))
ELBOW = (1.0, 3.0, z_of(8.75))
WRIST = (1.0, 0.5, z_of(8.75))
EAR_BEND = 11.5                           # where the ear's tip bone starts (the outline's ear tip slices)


def ear_boxes(p, s):
    """One outline ear slice as model boxes on side s (+1 left, -1 right): a solid piece at the rolled base and the
    rounded tip, else the cup: the back wall across the ear's whole width, the inner wall along its whole depth."""
    x0, x1, y0, y1 = p["side"]
    a0, a1 = p["front"][:2]                              # across, the left ear's (inner edge, outer edge)

    def across(b0, b1):
        return (b0, b1) if s > 0 else (-b1, -b0)
    if y1 <= EAR_CUP_FROM + 1e-9 or y0 >= EAR_CUP_TO - 1e-9:
        return [box(x0, x1, y0, y1, *across(a0, a1), "ear")]
    return [box(x0, x0 + EAR_WALL, y0, y1, *across(a0, a1), "ear_back"),
            box(x0, x1, y0, y1, *across(a0, a0 + EAR_INNER), "ear_inner")]


def merged(boxes):
    """Boxes stacked straight on top of each other with the same footprint joined into one (fewer boxes)."""
    out = []
    for c in sorted(boxes, key=lambda c: (c["_part"], c["origin"][0], c["size"][0], c["origin"][2], c["size"][2],
                                          c["origin"][1])):
        last = out[-1] if out else None
        if (last and last["_part"] == c["_part"] and last["origin"][0] == c["origin"][0]
                and last["size"][0] == c["size"][0] and last["origin"][2] == c["origin"][2]
                and last["size"][2] == c["size"][2]
                and abs(last["origin"][1] + last["size"][1] - c["origin"][1]) < 1e-9):
            last["size"][1] = round(last["size"][1] + c["size"][1], 3)
        else:
            out.append({"origin": list(c["origin"]), "size": list(c["size"]), "_part": c["_part"]})
    return out


def model():
    cubes = {}

    def add(bone, c):
        cubes.setdefault(bone, []).append(c)
    for p in OUTLINE["parts"]:
        name = p["name"]
        if name.startswith("ear "):
            for s, side in ((1, "left"), (-1, "right")):
                bone = f"ear_{side}" + ("_tip" if p["side"][2] >= EAR_BEND - 1e-9 else "")
                for c in ear_boxes(p, s):
                    add(bone, c)
            continue
        x0, x1, y0, y1 = p["side"]
        bone = BONE_OF[name]
        part = "tail" if name == "tail" else "paw" if name in ("front paw", "hind foot") else \
            "nose" if name == "nose" else "fur"
        if p.get("mirror"):
            a0, a1 = p["front"][:2]
            add(f"{bone}_left", box(x0, x1, y0, y1, a0, a1, part))
            add(f"{bone}_right", box(x0, x1, y0, y1, -a1, -a0, part))
        else:
            hw = p["half_width"]
            add(bone, box(x0, x1, y0, y1, -hw, hw, part))
    # the eyes: from the outline's eye mark, set into the head and standing out of its side
    eye = next(m for m in OUTLINE["marks"] if m["name"] == "eye")
    ex0, ex1, ey0, ey1 = eye["side"]
    head_hw = next(p for p in OUTLINE["parts"] if p["name"] == "skull")["half_width"]
    for s in (1, -1):
        a0, a1 = head_hw - 0.5, head_hw + EYE_BULGE
        add("head", box(ex0, ex1, ey0, ey1, *((a0, a1) if s > 0 else (-a1, -a0)), "eye"))
    for bone in [b for b in cubes if b.startswith("ear_")]:
        cubes[bone] = merged(cubes[bone])

    def leg(side, s):
        def at(j):
            return [s * j[0], j[1], j[2]]
        return [
            {"name": f"thigh_{side}", "parent": "hips", "pivot": at(HIP), "cubes": cubes[f"thigh_{side}"]},
            {"name": f"shin_{side}", "parent": f"thigh_{side}", "pivot": at(KNEE), "cubes": cubes[f"shin_{side}"]},
            {"name": f"foot_{side}", "parent": f"shin_{side}", "pivot": at(HOCK), "cubes": cubes[f"foot_{side}"]},
            {"name": f"front_upper_{side}", "parent": "chest", "pivot": at(SHOULDER),
             "cubes": cubes[f"front_upper_{side}"]},
            {"name": f"front_lower_{side}", "parent": f"front_upper_{side}", "pivot": at(ELBOW),
             "cubes": cubes[f"front_lower_{side}"]},
            {"name": f"front_paw_{side}", "parent": f"front_lower_{side}", "pivot": at(WRIST),
             "cubes": cubes[f"front_paw_{side}"]},
        ]

    def ear(side, s):
        base = next(p for p in OUTLINE["parts"] if p["name"] == "ear base 1")
        tip = next(p for p in OUTLINE["parts"] if p["name"] == "ear tip 1")
        bx, tx = sum(base["side"][:2]) / 2, sum(tip["side"][:2]) / 2
        ba, ta = sum(base["front"][:2]) / 2, sum(tip["front"][:2]) / 2
        return [
            {"name": f"ear_{side}", "parent": "head", "pivot": [s * ba, 9.25, z_of(bx)], "cubes": cubes[f"ear_{side}"]},
            {"name": f"ear_{side}_tip", "parent": f"ear_{side}", "pivot": [s * ta, EAR_BEND, z_of(tx)],
             "cubes": cubes[f"ear_{side}_tip"]},
        ]
    bones = [
        {"name": "root", "pivot": [0, 0, 0], "cubes": []},
        {"name": "hips", "parent": "root", "pivot": list(WAIST), "cubes": cubes["hips"]},
        {"name": "chest", "parent": "hips", "pivot": list(WAIST), "cubes": cubes["chest"]},
        {"name": "neck", "parent": "chest", "pivot": list(NECK), "cubes": cubes["neck"]},
        {"name": "head", "parent": "neck", "pivot": list(HEAD), "cubes": cubes["head"]},
        {"name": "jaw", "parent": "head", "pivot": list(JAW), "cubes": cubes["jaw"]},
        {"name": "nose", "parent": "head", "pivot": list(NOSE), "cubes": cubes["nose"]},
        *ear("left", 1), *ear("right", -1),
        {"name": "tail", "parent": "hips", "pivot": list(TAIL), "cubes": cubes["tail"]},
        *leg("left", 1), *leg("right", -1),
    ]
    return bones


# --- plain colours (the paint stage comes later: the grizzled fur, the ginger nape, the white bib) ---------------------
PLAIN = {
    "fur": (146, 110, 82),         # warm grizzled brown, the back and sides
    "under": (234, 224, 208),      # the white chin, throat, chest and belly
    "paw": (206, 186, 164),        # the pale feet
    "pink": (207, 143, 128),       # inside the ears
    "tip": (51, 38, 31),           # the dark ear tips
    "eye": (44, 24, 14),
    "nose": (70, 48, 40),
    "scut": (242, 238, 230),       # the tail's white
    "scut_top": (58, 46, 40),      # black on top (the brief's real detail)
}
OUTWARD = {"left": "east", "right": "west"}       # an ear's outside face (left is +X)


def plain_colour(c, face, x, y, z):
    part, bone = c["_part"], c["_bone"]
    if part in ("ear", "ear_back", "ear_inner"):
        if y >= 13.5:
            return PLAIN["tip"]
        side = "left" if "left" in bone else "right"
        if part == "ear_back" and face == "north":
            return PLAIN["pink"]                   # the inside seen from the front
        if part == "ear_inner" and face == OUTWARD[side]:
            return PLAIN["pink"]                   # the inside seen from the side
        return PLAIN["fur"]
    if part in ("eye", "nose", "paw"):
        return PLAIN[part]
    if part == "tail":
        return PLAIN["scut_top"] if face == "up" else PLAIN["scut"]
    if bone == "jaw" or face == "down" and bone in ("chest", "hips", "neck", "head"):
        return PLAIN["under"]
    if face == "north" and bone in ("chest", "neck") or bone == "neck" and y < 7.5 and face != "up":
        return PLAIN["under"]
    return PLAIN["fur"]


LOOKS = {"plain": plain_colour}
WORKSHOP_LOOK = "plain"
WORKSHOP_SHAPE = [
    ("EAR_WALL", "Ear back wall, front to back (model pixels)", 0.25, 1.0, 0.25),
    ("EAR_INNER", "Ear inner wall, across (model pixels)", 0.25, 0.75, 0.25),
    ("EYE_BULGE", "How far the eye stands out (model pixels)", 0.0, 0.5, 0.25),
]
WORKSHOP_PARTS = {"head": ["neck", "head", "jaw", "nose"],
                  "ears": ["ear_left", "ear_left_tip", "ear_right", "ear_right_tip"],
                  "body": ["hips", "chest"], "tail": ["tail"],
                  "front legs": [f"front_{p}_{s}" for p in ("upper", "lower", "paw") for s in ("left", "right")],
                  "hind legs": [f"{p}_{s}" for p in ("thigh", "shin", "foot") for s in ("left", "right")]}


def workshop_look():
    bones, rows, w, h = paint_faces(model(), TEXELS, LOOKS[WORKSHOP_LOOK])
    return bones, png(rows), w, h


def main():
    bones = model()
    n = sum(len(b["cubes"]) for b in bones)
    print(f"scrub hare: {n} boxes on {len(bones)} bones (budget 150, small animal)")
    for b in bones:
        print(f"  {b['name']:18} {len(b['cubes']):3} boxes  parent {b.get('parent', '-'):16} pivot {b['pivot']}")
    _, _, w, h = paint_faces(bones, TEXELS, plain_colour)
    print(f"texture {w} x {h}")


if __name__ == "__main__":
    main()
