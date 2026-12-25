"""Films and stills of several animals on one stage in their real coats, no game (2026-12-22; unified 2026-12-25).

Thin backwards-compatible facade over tools/clip_look.py so every existing caller
(lion_cub_copies_duet.py, lioness_impala_duet.py, spotted_hyena_hunt.py, etc.) keeps working unchanged:

    import hunt_film as hf
    a = hf.Actor('spotted_hyena', lambda t: boxes)            # boxes: [(bone, 8 stage-px corners, colours)]
    a = hf.of_clip('spotted_hyena', 'sprint', path)           # a clip of the game's files; path(t) -> (x, z, yaw)
    hf.duet('spotted_hyena', 'feed_tug', out)                 # a duet of a body plan, filmed
    hf.film([a, b], seconds, 'x.mp4', cams=('side', 'three'), slow=3, follow=False)
    hf.stills([a, b], [0, .2, .4], 'x.png', cams=('side', 'three'), black=False)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import clip_look as _cl  # noqa: E402

ROOT = _cl.ROOT
CAMS = _cl.CAMS


class Actor(_cl.Actor):
    """Callback-posed stage actor: Actor(model, boxes_at, look=None)."""

    def __init__(self, model, boxes_at, look=None):
        super().__init__(model, boxes_at, look=look)


Soft = _cl.Soft
Prop = _cl.Prop
of_clip = _cl.of_clip
on_stage = _cl.on_stage
stills = _cl.stills
film = _cl.film
duet_actors = _cl.duet_actors
duet = _cl.duet
_shape = _cl._shape
_zoom = _cl._zoom
