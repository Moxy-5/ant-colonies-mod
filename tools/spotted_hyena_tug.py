"""feed_tug, the hyenas' tug of war over one leg of meat (2026-12-22, docs/plans/hyena-hunting-clips.md): a duet and the leg.

"She giggled." A is young and eager, B is old and bored, and both have the same leg in their teeth. B sits back and A is
yanked flat. A long strain; A sneaks her hind feet under her. B lifts one foot, only to set it better, and A throws herself
back: the old one is towed along the ground like a rug. A has it! Up goes her tail, up goes her head, and she giggles, and you
cannot giggle with your mouth shut. The leg falls out, there is nothing left to pull on, and she sits down hard. B tosses the
leg up and swallows it. A looks for it under her own belly. Then she goes and smells B's breath.

Written with the poses of spotted_hyena_hunt.py. The leg is stiff: while both hold it their mouths are always its length
apart, so what one does goes through the other. Whoever is being pulled at that moment is the one moved to fit (_PULLED).
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import rot  # noqa: E402
from motion_kit import spline, stage_note, stage_to_world  # noqa: E402
from spotted_hyena_hunt import FEET, Role, build, jaw_point, rough, track  # noqa: E402

LENGTH = 8.4
LEG = 10.4                           # between the two mouths on the leg (carcass_chunk_leg: 13 px long, the hoof at its +x end)
A_AT, B_AT = (0.0, 22.0, 0.0), (0.0, -22.0, 180.0)
OPENS = 4.24                         # her mouth opens on the giggle: the leg is B's
GONE = 5.62                          # swallowed

# who is late at a moment (s): the one who heaves leads with her hips, the one who is yanked with her head
HEAVES = {"hips": 0.0, "at": .01, "body": .01, "chest": .03, "neck": .06, "head": .07, "ear_back": .05, "tail": [.05, .09, .13]}
YANKED = {"head": 0.0, "neck": .02, "chest": .05, "at": .05, "body": .07, "hips": .11, "ear_back": .03, "tail": [.10, .15, .20]}

_A = [
    (0.00, dict(at=[0, -.6, 0], neck=[2, 0, 0], head=[2, 0, 0], jaw=8, ear_back=4)),
    (0.30, dict(at=[0, -2, 0], body=[5, 0, 0], neck=[10, 0, 0], head=[4, 0, -6], jaw=8, ear_back=16, tail=[15, 5, 0])),
    (0.42, dict(at=[0, -2.2, 1.6], body=[3, 0, 0], neck=[6, 0, 0], head=[0, 0, -8], jaw=8, ear_back=20, tail=[20, 8, 0])),   # a test tug
    (0.58, dict(at=[0, -2, .2], body=[5, 0, 0], neck=[9, 0, 0], head=[4, 0, -5], jaw=8, ear_back=14, tail=[15, 5, 0])),
    (0.88, dict(at=[0, -4.4, -4], body=[17, 0, 0], neck=[-12, 0, 0], head=[-10, 0, -9], jaw=10, ear_back=24, hackle=.2, tail=[80, 25, 10]), YANKED),
    (1.12, dict(at=[0, -4.6, -3.2], body=[13, 0, 0], neck=[-8, 0, 0], head=[-8, 0, -8], jaw=9, ear_back=24, hackle=.2, tail=[52, 18, 8])),
    (1.55, dict(at=[0, -5.0, -2.2], body=[10, 0, 2], neck=[-5, 0, 0], head=[-9, 0, -10], jaw=8, ear_back=24, hackle=.2, tail=[36, 12, 8], sway=[0, 4, 8])),
    (2.00, dict(at=[0, -5.2, -1.6], body=[6, 0, -2], neck=[-1, 0, 0], head=[-9, 0, -9], jaw=8, ear_back=22, hackle=.2, tail=[30, 14, 14], sway=[0, -4, -8])),
    (2.46, dict(at=[0, -5.6, 1.0], body=[0, 0, 0], neck=[4, 0, 0], head=[-8, 0, -10], jaw=8, ear_back=16, hackle=.26, tail=[38, 24, 24])),
    (2.60, dict(at=[0, -5.7, .4], body=[-1, 0, 0], neck=[6, 0, 0], head=[-7, 0, -13], jaw=8, ear_back=-8, ear_r=16, hackle=.3, tail=[46, 34, 36])),   # she has seen it
    (2.78, dict(at=[0, -6.0, -.6], body=[2, 0, 0], neck=[8, 0, 0], head=[-6, 0, -13], jaw=8, ear_back=-8, ear_r=4, hackle=.32, tail=[50, 36, 44])),
    (3.05, dict(at=[0, -2.2, 7.0], body=[-36, 0, 0], neck=[2, 0, 0], head=[-10, 0, 0], jaw=9, ear_back=24, hackle=.34, tail=[72, 20, 10]), HEAVES),
    (3.22, dict(at=[0, -1.9, 6.0], body=[-28, 0, 3], neck=[0, 0, 0], head=[-10, 0, 3], jaw=9, ear_back=16, hackle=.34, tail=[84, 20, 6])),
    (3.46, dict(at=[0, -1.4, 7.4], body=[-19, 0, -3], neck=[-3, 0, 0], head=[-9, 0, -3], jaw=8, ear_back=2, hackle=.34, tail=[108, 16, 4], sway=[6, 4, 0])),
    (3.80, dict(at=[0, -1.5, 8.4], body=[-13, 0, 2], neck=[-10, 0, 0], head=[-10, 0, 3], jaw=8, ear_back=-8, hackle=.34, tail=[150, 15, 5], sway=[-5, -4, 0])),
    (4.10, dict(at=[0, -1.7, 8.6], body=[-13, 0, 0], neck=[-9, 0, 0], head=[-9, 0, 0], jaw=8, ear_back=-8, hackle=.34, tail=[158, 18, 8])),
    (4.23, dict(at=[0, -1.6, 9.0], body=[-17, 0, 0], neck=[-22, 0, 0], head=[-40, 0, 8], jaw=26, ear_back=2, hackle=.34, tail=[164, 24, 10])),
    (4.30, dict(at=[0, -1.4, 9.0], body=[-18, 0, 0], neck=[-22, 0, 0], head=[-48, 0, 10], jaw=36, ear_back=4, hackle=.34, tail=[165, 25, 10])),
    (4.36, dict(at=[0, -2.2, 9.2], body=[-18, 0, 0], neck=[-20, 0, 0], head=[-39, 0, 8], jaw=22, ear_back=4, hackle=.34, tail=[163, 20, 6])),
    (4.42, dict(at=[0, -1.7, 9.8], body=[-21, 0, 0], neck=[-20, 0, 0], head=[-48, 0, 6], jaw=36, ear_back=4, hackle=.34, tail=[160, 26, 12])),
    (4.60, dict(at=[0, -5.4, 14], body=[-55, 0, 0], neck=[10, 0, 0], head=[-34, 0, -8], jaw=30, ear_back=2, hackle=.3, tail=[118, 34, 26])),
    (4.67, dict(at=[0, -4.3, 14.2], body=[-51, 0, 0], neck=[17, 0, 0], head=[-14, 0, -6], jaw=34, ear_back=-2, hackle=.25, tail=[112, 24, 14])),
    (4.80, dict(at=[0, -4.8, 14], body=[-48, 0, 0], neck=[22, 0, 0], head=[-2, 0, -2], jaw=32, ear_back=-6, hackle=.2, tail=[111, 9, 0])),
    (5.05, dict(at=[0, -4.6, 14], body=[-46, 0, 0], neck=[24, 0, 0], head=[-2, 0, 5], jaw=30, ear_back=-6, hackle=.1, tail=[111, 8, 0])),
    (5.66, dict(at=[0, -4.6, 14], body=[-46, 0, 0], neck=[26, 0, 0], head=[3, 0, 27], jaw=22, ear_back=-6, tail=[111, 8, 0])),
    (5.74, dict(at=[0, -4.6, 14], body=[-46, 0, 0], neck=[25, 0, 0], head=[1, 0, 24], jaw=0, ear_back=2, ear_l=14, tail=[111, 8, 0])),      # clack
    (5.84, dict(at=[0, -4.4, 13.6], body=[-42, 0, 0], neck=[34, 0, 0], head=[34, 0, 16], jaw=1, ear_back=-6, tail=[112, 8, -4])),
    (6.06, dict(at=[0, -2.1, 8], body=[17, 0, 0], neck=[46, 0, 0], head=[112, 0, 12], jaw=2, ear_back=-6, tail=[104, 10, -30])),
    (6.18, dict(at=[0, -2.3, 8.3], body=[18, 0, 0], neck=[47, 0, 0], head=[117, 0, 10], jaw=2, ear_back=-6, tail=[104, 14, -10], sway=[0, 5, 10])),
    (6.27, dict(at=[0, -2.0, 8], body=[17, 0, 0], neck=[46, 0, 0], head=[110, 6, 9], jaw=2, ear_back=-6, tail=[104, 12, -24], sway=[0, -5, -10])),
    (6.36, dict(at=[0, -2.3, 8.3], body=[18, 0, 0], neck=[47, 0, 0], head=[116, -5, 9], jaw=2, ear_back=-6, tail=[102, 14, -14])),
    (6.52, dict(at=[0, -1.2, 6.5], body=[-2, 0, 0], neck=[4, 0, 0], head=[-4, 0, 6], jaw=0, ear_back=-10, tail=[70, 10, -4])),               # she looks at B
    (6.70, dict(at=[0, -1.3, 6.2], body=[-2, 0, 0], neck=[4, 0, 0], head=[-4, 0, 7], jaw=0, ear_back=-10, tail=[56, 4, -6])),               # and works it out
    (6.98, dict(at=[0, -3.2, 2.4], body=[2, 0, 0], neck=[8, 0, 0], head=[-6, 0, 8], jaw=1, ear_back=10, tail=[10, -10, -8])),
    (7.40, dict(at=[0, -4, -2.4], body=[-1, 0, 0], neck=[6, 0, 0], head=[-14, 0, 13], jaw=1, ear_back=20, tail=[-18, -20, -10])),
    (7.48, dict(at=[0, -4, -3.0], body=[-1, 0, 0], neck=[7, 0, 0], head=[-17, 0, 14], jaw=3, ear_back=18, tail=[-18, -20, -10])),
    (7.56, dict(at=[0, -4, -2.4], body=[-1, 0, 0], neck=[6, 0, 0], head=[-14, 0, 13], jaw=1, ear_back=20, tail=[-18, -20, -10])),
    (7.64, dict(at=[0, -4, -3.1], body=[-1, 0, 0], neck=[7, 0, 0], head=[-17, 0, 15], jaw=3, ear_back=18, tail=[-18, -20, -10])),
    (7.86, dict(at=[0, -3.2, -1.4], body=[1, 0, 0], neck=[8, 0, 0], head=[8, 0, 6], jaw=0, ear_back=22, tail=[-14, -14, -8])),
    (8.40, dict(at=[0, -.22, 0], neck=[2.5, 0, 0], head=[-2, 0, 0])),
]
_A_FEET = [
    ("fl", .08, .28, 1, -3, 1.6), ("fl", .60, .92, 1, -9, 0), ("fl", 1.80, 1.96, 1, -7.5, 1.4),
    ("fl", [(2.80, 1, 0, -7.5), (2.94, 1, 4, -4), (3.06, 1, 6, 0), (3.34, 1, 4, 2.5), (3.56, 1, 0, 4)]),
    ("fl", [(4.44, 1, 0, 4), (4.54, 1.5, 5, 4), (4.64, 2, 9, 4), (4.76, 1.6, 6, 6), (4.92, 1, 0, 9.5)]),
    ("fl", 6.62, 6.78, 1, 0, 2), ("fl", 7.08, 7.24, 1, -7, 1.8), ("fl", 7.84, 8.02, 0, 0, 1.6),
    ("fr", .30, .46, -1, 0, 1.2), ("fr", .60, .92, -1, -6, 0),
    ("fr", [(2.78, -1, 0, -6), (2.92, -1, 3.4, -4), (3.06, -1, 3, -1), (3.40, -1, 2.5, 1), (3.70, -1, 5.5, 3), (3.86, -1, 5.5, 4), (3.98, -1, 0, 6)]),
    ("fr", [(4.43, -1, 0, 6), (4.55, -1.5, 5, 5), (4.66, -2, 7.5, 5), (4.80, -1, 0, 11.5)]),
    ("fr", 6.80, 6.96, -1, -3, 2), ("fr", 8.04, 8.22, 0, 0, 1.6),
    ("bl", .05, .20, .8, 1, 1.2), ("bl", 2.06, 2.22, .8, -3, 1.0), ("bl", 3.18, 3.34, .8, 6, 2.4),
    ("bl", [(4.46, .8, 0, 6), (4.56, 2.4, 3, 5), (4.61, 2.8, 4.5, 3.5), (4.70, 2.4, .4, -1)]),
    ("bl", 5.84, 5.98, .8, 5, 2), ("bl", 6.92, 7.08, .8, -2, 1.8), ("bl", 7.94, 8.12, 0, 0, 1.4),
    ("br", .40, .54, -.8, -2, 1.0), ("br", [(.68, -.8, 0, -2), (.84, -1, 4, 5), (.95, -1, 6, 7), (1.06, -1, 4, 6), (1.16, -.8, 0, 3)]),
    ("br", 2.30, 2.44, -.8, 0, 1.0), ("br", 3.40, 3.56, -.8, 9, 2.4),
    ("br", [(4.47, -.8, 0, 9), (4.60, -3, 6.5, 6), (4.76, -2.4, .4, 1.5)]),
    ("br", 5.72, 5.86, -.8, 9, 2), ("br", 6.70, 6.84, -.8, 5, 2), ("br", 7.20, 7.34, -.8, 3, 1.4), ("br", 8.14, 8.30, 0, 0, 1.2),
]
_B = [
    (0.00, dict(at=[0, -.4, 0], neck=[2, 0, 0], head=[4, 0, 0], jaw=7, ear_back=2)),
    (0.30, dict(at=[0, -.5, -1], body=[-5, 0, 0], neck=[2, 0, 0], head=[10, 0, 0], jaw=7, ear_back=4)),
    (0.60, dict(at=[0, -.7, -1], body=[-6, 0, 0], neck=[2, 0, 0], head=[10, 0, 0], jaw=7, ear_back=8, ear_l=10)),
    (0.88, dict(at=[0, -4.6, -1.2], body=[-27, 0, 0], neck=[-4, 0, 0], head=[5, 0, 0], jaw=7, ear_back=20, tail=[63, 14, 5]), HEAVES),
    (1.08, dict(at=[0, -4.4, -1.6], body=[-25, 0, 0], neck=[-4, 0, 0], head=[7, 0, 0], jaw=7, ear_back=18, tail=[60, 12, 5])),
    (1.60, dict(at=[0, -4.7, -1.4], body=[-26, 0, -1], neck=[-3, 0, 0], head=[9, 0, 3], jaw=7, ear_back=16, ear_l=0, tail=[61, 12, 5])),
    (2.10, dict(at=[0, -4.2, -2], body=[-23, 0, 1], neck=[-4, 0, 0], head=[8, 0, 2], jaw=7, ear_back=14, tail=[56, 12, 5])),
    (2.52, dict(at=[0, -1.6, -3.2], body=[5, 0, 6], neck=[-6, 0, 0], head=[17, 0, 0], jaw=7, ear_back=8, tail=[25, 5, 0])),
    (2.78, dict(at=[0, -1.2, -3.4], body=[7, 0, 6], neck=[-6, 0, 0], head=[18, 0, 0], jaw=7, ear_back=8, tail=[25, 5, 0])),
    (3.05, dict(at=[0, -2, -13.4], body=[12, 0, 0], neck=[-22, 0, 0], head=[-16, 0, 8], jaw=10, ear_back=26, hackle=.2, tail=[80, 10, 0]), YANKED),
    (3.36, dict(at=[0, -5.2, -13.0], body=[8, 0, 2], neck=[-15, 0, 0], head=[-13, 0, 4], jaw=9, ear_back=26, hackle=.1, tail=[60, 6, 0])),
    (3.80, dict(at=[0, -6.8, -14], body=[3, 0, 0], neck=[-10, 0, 0], head=[-10, 0, 0], jaw=8, ear_back=26, tail=[46, 0, 0])),
    (4.22, dict(at=[0, -6.8, -14], body=[3, 0, 0], neck=[-7, 0, 0], head=[-7, 0, 0], jaw=7, ear_back=20, tail=[45, 0, 0])),
    (4.34, dict(at=[0, -6.8, -13.8], body=[3, 0, 0], neck=[-6, 0, 0], head=[-8, 0, 0], jaw=7, ear_back=-8, ear_r=8, tail=[45, 0, 0])),          # oh, really?
    (4.44, dict(at=[0, -6.6, -13.6], body=[3, 0, 0], neck=[-6, 0, 0], head=[-8, 0, 0], jaw=7, ear_back=-8, tail=[45, 0, 0])),
    (4.64, dict(at=[0, -2.8, -8], body=[-24, 0, 0], neck=[-8, 0, 0], head=[-22, 0, 0], jaw=8, ear_back=14, tail=[66, 10, 0])),
    (4.88, dict(at=[0, -1.8, -7.6], body=[-13, 0, 0], neck=[4, 0, 0], head=[6, 0, 0], jaw=8, ear_back=10, tail=[40, 4, 0])),                 # dips to toss
    (5.06, dict(at=[0, -1.4, -7], body=[-16, 0, 0], neck=[-30, 0, 0], head=[-70, 0, 0], jaw=26, ear_back=14, tail=[34, 0, 0])),
    (5.26, dict(at=[0, -1.7, -7], body=[-14, 0, 0], neck=[-30, 0, 0], head=[-78, 0, 0], jaw=30, ear_back=14, tail=[30, 0, 0])),
    (5.34, dict(at=[0, -2.2, -7.4], body=[-12, 0, 0], neck=[-25, 0, 0], head=[-66, 0, 0], jaw=18, ear_back=16, tail=[30, 0, 0])),
    (5.44, dict(at=[0, -1.5, -7], body=[-15, 0, 0], neck=[-31, 0, 0], head=[-78, 0, 0], jaw=30, ear_back=14, tail=[32, 4, 0])),
    (5.54, dict(at=[0, -2.2, -7.4], body=[-12, 0, 0], neck=[-24, 0, 0], head=[-62, 0, 0], jaw=14, ear_back=14, tail=[30, 0, 0])),
    (5.68, dict(at=[0, -1.3, -7], body=[-9, 0, 0], neck=[-20, 0, 0], head=[-30, 0, 0], jaw=0, ear_back=4, tail=[20, 0, 0])),
    (5.92, dict(at=[0, -1, -7], body=[-5, 0, 0], neck=[-10, 0, 0], head=[4, 0, 0], jaw=2, ear_back=-6, tail=[12, 0, 0])),
    (6.10, dict(at=[0, -1, -7], body=[-5, 0, 0], neck=[-9, 0, 0], head=[7, 0, 9], jaw=9, ear_back=-6, tail=[10, 0, 0])),                     # licks her chops, watching
    (6.22, dict(at=[0, -1, -7], body=[-5, 0, 0], neck=[-9, 0, 0], head=[7, 0, 11], jaw=0, ear_back=-6, tail=[10, 0, 0])),
    (6.34, dict(at=[0, -1, -7], body=[-5, 0, 0], neck=[-9, 0, 0], head=[7, 0, 11], jaw=8, ear_back=-6, tail=[10, 4, 0])),
    (6.46, dict(at=[0, -1, -7], body=[-5, 0, 0], neck=[-9, 0, 0], head=[6, 0, 10], jaw=0, ear_back=-6, tail=[12, 6, 0])),
    (7.02, dict(at=[0, -1.1, -7], body=[-6, 0, 0], neck=[-10, 0, 0], head=[2, 0, 3], jaw=0, ear_back=-2, tail=[20, 8, 0])),
    (7.24, dict(at=[0, -1.4, -6.6], body=[-10, 0, 0], neck=[-20, 30, 0], head=[-18, 58, 0], jaw=0, ear_back=-4, tail=[60, 14, 6])),           # what leg?
    (7.42, dict(at=[0, -1.4, -6.4], body=[-10, 0, 0], neck=[-20, 31, 0], head=[-20, 62, 0], jaw=0, ear_back=-4, tail=[96, 20, 10])),
    (7.74, dict(at=[0, -1.4, -6.4], body=[-10, 0, 0], neck=[-20, 31, 0], head=[-20, 62, 0], jaw=0, ear_back=-4, ear_l=12, tail=[95, 20, 10])),
    (8.40, dict(at=[0, -.22, 0], neck=[2.5, 0, 0], head=[-2, 0, 0], tail=[4, 0, 0])),
]
_END = 8.4                           # (B ends her scene a little further in: her last steps are told from there)
_B_FEET = [
    ("fl", .46, .60, 1, -3, 1.2), ("fl", 2.84, 3.06, 1, -14, 0), ("fl", 3.18, 3.33, 1, -17.5, 0), ("fl", 3.42, 3.57, 1, -20.5, 0), ("fl", 3.78, 3.94, 1, -23, 0),
    ("fl", 4.46, 4.60, 1, -12, 2.6), ("fl", 4.92, 5.04, 1, -11, 1), ("fl", 7.80, 7.96, 0, 0, 1.6, _END),
    ("fr", .22, .36, -1, -1, 1.0), ("fr", 2.84, 3.06, -1, -17, 0), ("fr", 3.18, 3.33, -1, -19, 0), ("fr", 3.42, 3.57, -1, -20.5, 0), ("fr", 3.78, 3.94, -1, -22, 0),
    ("fr", [(4.50, -1, 0, -22), (4.58, -1, 3.6, -18), (4.66, -1, 4.6, -13.5), (4.78, -1, 0, -9)]), ("fr", 8.00, 8.16, 0, 0, 1.4, _END),
    ("bl", .10, .24, .8, 2, 1.0), ("bl", 2.18, 2.34, .8, 0, 1.2), ("bl", 2.88, 3.08, .8, -7, 0), ("bl", 3.42, 3.57, .8, -8, 0), ("bl", 7.90, 8.06, 0, 0, 1.4, _END),
    ("br", .34, .46, -.8, -1, .8),
    ("br", [(2.45, -.8, 0, -1), (2.58, -1.5, 5.5, -4.6), (2.76, -1.5, 7, -5), (2.92, -1.3, 7, -4), (3.06, -1, 6, -3), (3.16, -1, 3.6, -4), (3.27, -.8, 0, -5)]),
    ("br", 8.12, 8.28, 0, 0, 1.2, _END),
]
_B_PATH = [(0.0, *B_AT), (7.70, *B_AT), (8.30, 0.0, B_AT[1] + 5.0, 180.0), (_END, 0.0, B_AT[1] + 5.0, 180.0)]
# how much of the fitting of the two to the leg is done by B (0: A is the one who gives way, 1: B is)
_PULLED = [(0.0, .5), (.58, .5), (.70, 0.0), (1.2, 0.0), (2.0, .3), (2.70, .5), (2.84, 1.0), (4.24, 1.0)]
# the leg once it is B's alone: how steep (deg over level, from her mouth to its free end) and how much of it is swallowed
_LEG_UP = [(OPENS, None), (4.33, 24), (4.41, 34), (4.48, 27), (4.66, 46), (4.78, 30), (4.92, 14), (5.08, 82), (5.16, 97), (5.26, 84), (5.40, 84), (5.62, 80)]
_LEG_IN = [(5.24, 0.0), (5.34, 3.2), (5.42, 3.4), (5.54, 8.0), (GONE, 11.5)]


def _strain(role):
    """Trembling: two swells in the long hold, nothing at all in the moment before the heave, never the two in step."""
    k = 1.0 if role == "a" else 0.55
    seed = 1.0 if role == "a" else 5.0

    def more(t):
        s = k * track(t, [(.90, 0.0), (1.12, .9), (1.45, .35), (1.85, 1.0), (2.36, .5), (2.46, 0.0), (3.05, 0.0), (3.15, .5), (3.75, .2), (3.9, 0.0)])
        b = math.sin(2 * math.pi * t / (2.9 if role == "a" else 3.7) + seed)                      # (breath)
        return dict(at=[s * .22 * rough(t, seed + 3), .10 * b + s * .20 * rough(t, seed), 0.0], chest=[.6 * b, 0.0, s * .5 * rough(t, seed + 7)],
                    head=[s * .8 * rough(t, seed + 1), 0.0, s * 1.1 * rough(t, seed + 2)])
    return more


class Tug:
    """The scene at any moment: both poses and the leg."""

    def __init__(self, rig):
        self.rig = rig
        self.a = Role(rig, _A, [(0.0, *A_AT), (_END, *A_AT)], _A_FEET, late={"tail": [.02, .06, .10]}, more=_strain("a"))
        self.b = Role(rig, _B, _B_PATH, _B_FEET, late={"tail": [.02, .06, .10]}, more=_strain("b"))
        held = self._mouths(self.a.stance(OPENS), self.b.stance(OPENS), OPENS)
        self.up0 = math.degrees(math.atan2(held[0][1] - held[1][1], abs(held[0][2] - held[1][2])))

    def _mouth(self, role, st, t):
        x, z, yaw = role.place(t)
        return stage_to_world((x, z), yaw, jaw_point(self.rig, build(self.rig, st)))

    def _mouths(self, sa, sb, t):
        return self._mouth(self.a, sa, t), self._mouth(self.b, sb, t)

    def stances(self, t):
        sa, sb = self.a.stance(t), self.b.stance(t)
        if t <= OPENS + .08:
            w = spline(t, _PULLED)
            k = min(1.0, max(0.0, (OPENS + .08 - t) / .08))              # (let go, they spring back to where they lean)
            for _ in range(5):
                ja, jb = self._mouths(sa, sb, t)
                near = math.sqrt(max(1.0, LEG ** 2 - (ja[1] - jb[1]) ** 2 - (ja[0] - jb[0]) ** 2))
                off = (ja[2] - jb[2]) - near                              # + : too far apart
                sa["at"] = [sa["at"][0], sa["at"][1], sa["at"][2] - off * (1 - w) * k]
                sb["at"] = [sb["at"][0], sb["at"][1], sb["at"][2] - off * w * k]
                if k < 1.0:
                    break
        return sa, sb

    def leg(self, t, sa, sb):
        """(the leg's middle, the way from its meaty end to its hoof, how much of it is left 0..1)"""
        ja, jb = self._mouths(sa, sb, t)
        if t <= OPENS:
            return [(p + q) / 2 for p, q in zip(ja, jb)], [q - p for p, q in zip(ja, jb)], 1.0
        up = math.radians(spline(t, [(OPENS, self.up0)] + _LEG_UP[1:]))
        inn = spline(t, _LEG_IN)
        out = (0.0, math.sin(up), math.cos(up))                          # from B's mouth toward A
        left = 1.0 if t < 5.34 else max(0.0, 1.0 - .75 * (t - 5.34) / (GONE - 5.34))
        mid = [p + o * (LEG / 2 * left - inn * left) for p, o in zip(jb, out)]
        return mid, [-o for o in out], (left if t < GONE else 0.0)

    def leg_pose(self, t):
        """The leg as a pose of its model (bone "chunk") on the stage."""
        sa, sb = self.stances(t)
        mid, along, left = self.leg(t, sa, sb)
        n = math.sqrt(sum(v * v for v in along)) or 1.0
        x = [v / n for v in along]
        flat = math.sqrt(x[0] ** 2 + x[2] ** 2) or 1e-6
        z = [-x[2] / flat, 0.0, x[0] / flat]
        y = [z[1] * x[2] - z[2] * x[1], z[2] * x[0] - z[0] * x[2], z[0] * x[1] - z[1] * x[0]]
        m = [[x[i], y[i], z[i]] for i in range(3)]
        return {"chunk": {"position": list(mid), "rotation": rot(m), "scale": [max(left, .001)] * 3}}


def make(rig, bake):
    """The two clips, and the leg's own (on the stage, for the carcass_chunk_leg model)."""
    tug = Tug(rig)
    steps = round(LENGTH * 40)
    clips = {}
    for i, role in enumerate((tug.a, tug.b)):
        name = "feed_tug_ab"[:9] + "ab"[i]
        made = bake(rig, name, LENGTH, steps, lambda t, i=i: build(rig, tug.stances(t)[i]), loop=False)
        made["timeline"] = {"0.0": stage_note(LENGTH, role.place)}
        clips[name] = made
    clips["feed_tug_a"]["timeline"]["4.22"] = "laugh"
    clips["feed_tug_b"]["timeline"]["5.44"] = "crunch"
    leg = bake(rig, "feed_tug_leg", LENGTH, steps, tug.leg_pose, loop=False)
    return clips, leg


def into_plan(plan):
    c = plan["checks"]
    for n in ("feed_tug_a", "feed_tug_b"):
        c["feet_free"].append(n)
        c["tuck_ok"].append(n)
    plan["duets"] = {
        "about": "Two hyenas in one scene, written together on one stage (tools/spotted_hyena_tug.py).",
        "feed_tug": {
            "about": "A tug of war over one leg of meat: A has all but won it, giggles, and it falls out of her mouth; B swallows it.",
            "partner": "spotted_hyena", "clip_a": "feed_tug_a", "clip_b": "feed_tug_b", "size_a": 1.0, "size_b": 1.0,
            "arena_radius": 44.0, "water_ok": False, "entry_clip": "idle", "exit_clip": "idle", "soft_bones": [],
            "beats": [{"t": .74, "name": "yank", "kind": "event"}, {"t": 2.86, "name": "heave", "kind": "event"},
                      {"t": OPENS, "name": "giggle", "kind": "event"}, {"t": 4.60, "name": "sits", "kind": "event"},
                      {"t": GONE, "name": "swallowed", "kind": "event"}],
        },
    }
    return plan
