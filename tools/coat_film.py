"""Clips in their real coats, offline: multi-actor stage sheets and videos (2026-12-22; unified 2026-12-25).

Thin backwards-compatible facade over tools/clip_look.py so every existing caller keeps working unchanged:

    from coat_film import Actor, Stage
    c = Actor('cheetah', size=0.9)                       # its geo and texture; at=(x, z), yaw (+ right): where it stands
    k = Actor('remains_impala_meaty', at=(0, -20), yaw=90, hidden=['piece_hide_haunch'])
    with Stage([c, k], cams=['side', 'three']) as s:
        s.sheet([{'cheetah': pose0}, {'cheetah': pose1}], 'out.png', cols=3)
        s.film(lambda t: {'cheetah': pose_at(t)}, seconds, 'out.mp4', slow=3)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import clip_look as _cl  # noqa: E402

ROOT = _cl.ROOT
ASSETS = _cl.ASSETS
CAMS = _cl.STAGE_CAMS
as_lab = _cl.as_lab
font = _cl.font
clip_pose = _cl.clip_pose
Stage = _cl.Stage


class Actor(_cl.Actor):
    """Static/stage-posed actor with coat_film's exact signature and yaw (+ right) convention."""

    def __init__(self, name, size=1.0, at=(0.0, 0.0), yaw=0.0, lift=0.0, texture=None, hidden=(), label=None):
        super().__init__(name, plays=None, size=size, at=at, yaw=yaw, lift=lift,
                         texture=texture, hidden=hidden, label=label, yaw_right=True)

    def place(self, p):
        return self.to_stage(p)
