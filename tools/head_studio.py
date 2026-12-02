"""Dedicated Macro Head Studio & Compare Tool (tools/head_studio.py).

Why this exists (2026-12-02, Model Workshop):
Full-body Compare views frame the entire animal (e.g., 2.4-block tall impala), leaving the head
only ~45 px tall — far too small to catch subtle snout slope, orbital eye-to-fur blend, or cheek
bevel flaws. Head Studio isolates the head (+ optional neck/ears, excluding tall horns from camera
framing) and renders 4 tight macro inspection angles side-by-side with the cropped reference head:
  1. Hero 3/4 Face (beside reference head crop)
  2. Front Face (symmetry, eye set, V-nose, brow arch)
  3. Side Profile (forehead-to-snout slope, cheek flow, chin tuck)
  4. Eye & Snout Macro (ultra-close 3/4 zoom on eye socket & nose tip)

Usage:
    python tools/head_studio.py <animal> [--look male] [--horns]
"""
import base64
import copy
import json
import sys
import tempfile
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import viewer_page  # noqa: E402
import viewer_shot  # noqa: E402
import workshop     # noqa: E402

BG_DARK = (41, 34, 34)


def _head_bone_set(bones, include_horns=False, include_neck=True):
    """Collect `head` + all its descendants (optionally excluding `horns` for tight face framing) + top neck."""
    by = {b["name"]: b for b in bones}
    keep = set()

    def has_ancestor(name, target):
        cur = name
        while cur is not None:
            if cur == target:
                return True
            cur = by.get(cur, {}).get("parent")
        return False

    for b in bones:
        bn = b["name"]
        if has_ancestor(bn, "head"):
            if not include_horns and has_ancestor(bn, "horns"):
                continue
            keep.add(bn)
        elif include_neck and bn in ("neck", "neck_mid", "neck_upper"):
            keep.add(bn)
    return keep


def _head_bounds(bones, focus_names):
    """Compute world-space min/max of the focused head bones (head + jaw + eyes, excluding ears/horns)."""
    mn, mx = [1e9, 1e9, 1e9], [-1e9, -1e9, -1e9]
    for b in bones:
        if b["name"] not in focus_names:
            continue
        for c in b.get("cubes", []):
            o, s = c["origin"], c["size"]
            for k in range(3):
                mn[k] = min(mn[k], o[k], o[k] + s[k])
                mx[k] = max(mx[k], o[k], o[k] + s[k])
    return mn, mx


def _shift_bones(bones, dx, dy, dz, keep):
    """Return a clean copy of the kept bones shifted by (dx, dy, dz) so the face sits centered at origin."""
    out = []
    kept_names = set(keep)
    for b in bones:
        if b["name"] not in kept_names:
            continue
        nb = copy.deepcopy(b)
        if nb.get("parent") not in kept_names:
            nb.pop("parent", None)
        nb["pivot"] = [nb["pivot"][0] + dx, nb["pivot"][1] + dy, nb["pivot"][2] + dz]
        for c in nb.get("cubes", []):
            c["origin"] = [c["origin"][0] + dx, c["origin"][1] + dy, c["origin"][2] + dz]
            if "pivot" in c:
                c["pivot"] = [c["pivot"][0] + dx, c["pivot"][1] + dy, c["pivot"][2] + dz]
        out.append(nb)
    return out


def render_head_sheet(animal, look_name=None, include_horns=False):
    numbers = {"WORKSHOP_LOOK": look_name} if look_name else None
    mod = workshop.maker(animal, numbers)
    bones, png_bytes, tw, th = mod.workshop_look()

    keep = _head_bone_set(bones, include_horns=include_horns, include_neck=True)
    focus = {b["name"] for b in bones if b["name"] in ("head", "jaw", "pupil_l", "pupil_r", "lid_l", "lid_r")}
    mn, mx = _head_bounds(bones, focus)
    cx = 0.5 * (mn[0] + mx[0])
    cy = 0.5 * (mn[1] + mx[1])
    cz = 0.5 * (mn[2] + mx[2])
    # Center the face nicely above ground (Y ~ 6 px) and at X=0, Z=0 so Three.js camera frames ONLY the head!
    shifted = _shift_bones(bones, -cx, -mn[1] + 2.0, -cz, keep)

    shots_dir = ROOT / "references/viewer_shots" / f"{animal}_head_studio"
    shots_dir.mkdir(parents=True, exist_ok=True)
    look_dict = {
        "bones": shifted,
        "w": tw,
        "h": th,
        "texture": "data:image/png;base64," + base64.b64encode(png_bytes).decode("ascii"),
    }
    data = {
        "animal": f"{animal}_head",
        "title": f"{animal.replace('_', ' ').title()} — Head Studio",
        "live": False,
        "port": workshop.PORT,
        "versions": [{
            "key": "head",
            "note": "macro head inspection",
            "date": "",
            "boxes": sum(len(b.get("cubes", [])) for b in shifted),
            "numbers": {},
            "look": look_dict,
        }],
        "shape": [],
        "parts": {},
        "clips": {},
        "clipInfo": {},
        "pictures": [],
    }
    page = viewer_page.build("versions_viewer.template.html", data, shots_dir / "head.html")

    # 4 dedicated macro head angles (yaw: 0=side head-left, 90=front, 128=ref-matched 3/4, 145=macro)
    cams = [
        ("Matched 3/4 Face",  126, 6, 1.78),
        ("Front Face",         90, 4, 1.92),
        ("Side Profile",        0, 2, 1.92),
        ("Eye & Snout Macro", 138, 4, 1.18),
    ]
    tiles = []
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as prof:
        br = viewer_shot.Browser(prof, "760,760")
        try:
            for idx, (label, yaw, pitch, far) in enumerate(cams):
                shot = shots_dir / f"cam_{idx}.png"
                br.view(page, f"cam=free&plain=1&yaw={yaw}&pitch={pitch}&far={far}", shot)
                im = Image.open(shot).convert("RGB")
                # Trim header chrome (top ~130px) & center-crop tight around the model
                cropped = workshop._model_alone(im)
                tiles.append((label, cropped))
        finally:
            br.close()

    # Optional reference head image (<animal>_head.png preferred, else head_box crop from <animal>.png)
    ref_crop = None
    hd_file = ROOT / "references/inspiration" / f"{animal}_head.png"
    vfile = ROOT / "references/inspiration" / f"{animal}.views.json"
    pfile = ROOT / "references/inspiration" / f"{animal}.png"
    if hd_file.exists():
        ref_crop = Image.open(hd_file).convert("RGB")
    elif vfile.exists() and pfile.exists():
        spec = json.loads(vfile.read_text(encoding="utf-8"))
        hbox = spec.get("head_box")
        if hbox:
            ref_crop = Image.open(pfile).convert("RGB").crop(tuple(hbox))

    th_tile = 460
    def fit(im):
        return im.resize((max(1, round(im.width * th_tile / im.height)), th_tile), Image.LANCZOS)

    cards = []
    if ref_crop is not None:
        cards.append(("Reference Head", fit(ref_crop)))
    for label, im in tiles:
        cards.append((label, fit(im)))

    gap, hdr = 16, 30
    cols = 3
    rows_n = (len(cards) + cols - 1) // cols
    row_widths = [
        sum(im.width for _, im in cards[r * cols:(r + 1) * cols]) + gap * (len(cards[r * cols:(r + 1) * cols]) + 1)
        for r in range(rows_n)
    ]
    W = max(row_widths)
    H = rows_n * (th_tile + hdr + gap) + 38
    sheet = Image.new("RGB", (W, H), BG_DARK)
    draw = ImageDraw.Draw(sheet)
    title_look = f" ({look_name})" if look_name else ""
    draw.text((gap, 8), f"Head Studio — {animal.replace('_', ' ').title()}{title_look}: macro 4-angle head sculpture check", fill=(238, 232, 220))
    for i, (label, im) in enumerate(cards):
        r, c = divmod(i, cols)
        y = 32 + r * (th_tile + hdr + gap)
        x = gap + sum(cards[r * cols + k][1].width + gap for k in range(c))
        draw.text((x, y + 6), label, fill=(232, 192, 86))
        sheet.paste(im, (x, y + hdr))

    out_path = ROOT / "references/workshop" / animal / "head_studio.png"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)
    print(f"wrote {out_path.relative_to(ROOT)} ({W}x{H})")
    return out_path


def main():
    if len(sys.argv) < 2:
        raise SystemExit("Usage: python tools/head_studio.py <animal> [--look <name>] [--horns]")
    animal = sys.argv[1]
    look = None
    if "--look" in sys.argv:
        i = sys.argv.index("--look")
        look = sys.argv[i + 1]
    include_horns = "--horns" in sys.argv
    render_head_sheet(animal, look_name=look, include_horns=include_horns)


if __name__ == "__main__":
    main()
