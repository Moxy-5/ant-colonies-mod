"""The helmeted guineafowl's AI-sheet look as its own workshop animal, so `workshop.py angles helmeted_guineafowl_ai`
and `outline` can lay it beside the AI sheet (the maker itself is tools/helmeted_guineafowl_models.py, look "ai")."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import helmeted_guineafowl_models as base   # noqa: E402
from model_parts import paint_faces, png    # noqa: E402

WORKSHOP_LOOK = "ai"
WORKSHOP_SHAPE = []
WORKSHOP_PARTS = base.WORKSHOP_PARTS


def workshop_look():
    bones, rows, w, h = paint_faces(base.model("ai"), base.TEXELS, base.colour_for("ai"), world_coords=True)
    return bones, png(rows), w, h
