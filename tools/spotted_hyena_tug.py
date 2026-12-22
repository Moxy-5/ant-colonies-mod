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

LENGTH = 9.2
LEG = 10.4                           # between the two mouths on the leg (carcass_chunk_leg: 13 px long, the hoof at its +x end)
_END = LENGTH                        # (B ends the scene a little further in: the last steps are told from there)
A_AT, B_AT = (0.0, 22.0, 0.0), (0.0, -22.0, 180.0)
OPENS = 4.54                         # her mouth opens on the giggle: the leg is B's
GONE = 6.02                          # swallowed

# who is late at a moment (s): the one who heaves leads with her hips, the one who is yanked with her head
HEAVES = {"hips": 0.0, "at": .01, "body": .01, "chest": .03, "neck": .06, "head": .07, "ear_back": .05, "tail": [.05, .09, .13]}
YANKED = {"head": 0.0, "neck": .02, "chest": .05, "at": .05, "body": .07, "hips": .11, "ear_back": .03, "tail": [.10, .15, .20]}

_A = [
    (0.00, dict(at=[0, -.6, 0], neck=[2, 0, 0], head=[2, 0, 0], jaw=8, ear_back=4)),
    (0.30, dict(at=[0, -2, 0], body=[5, 0, 0], neck=[10, 0, 0], head=[4, 0, -6], jaw=8, ear_back=16, tail=[15, 5, 0])),
    (0.42, dict(at=[0, -2.2, 1.6], body=[3, 0, 0], neck=[6, 0, 0], head=[0, 0, -8], jaw=8, ear_back=20, tail=[20, 8, 0])),   # a test tug
    (0.65, dict(at=[0, -2, 0.2], body=[5, 0, 0], neck=[9, 0, 0], head=[4, 0, -5], jaw=8, ear_back=14, tail=[15, 5, 0])),
    (0.87, dict(at=[0, -4.4, -6.5], body=[17, 0, 0], neck=[-12, 0, 0], head=[-10, 0, -9], jaw=10, ear_back=24, hackle=.2, tail=[80, 25, 10]), YANKED),
    (1.12, dict(at=[0, -4.6, -5.6], body=[13, 0, 0], neck=[-8, 0, 0], head=[-8, 0, -8], jaw=9, ear_back=24, hackle=.2, tail=[52, 18, 8])),
    (1.55, dict(at=[0, -5.0, -4], body=[10, 0, 2], neck=[-5, 0, 0], head=[-9, 0, -10], jaw=8, ear_back=24, hackle=.2, tail=[36, 12, 8], sway=[0, 4, 8])),
    (2.00, dict(at=[0, -5.2, -2.6], body=[6, 0, -2], neck=[-1, 0, 0], head=[-9, 0, -9], jaw=8, ear_back=22, hackle=.2, tail=[30, 14, 14], sway=[0, -4, -8])),
    (2.46, dict(at=[0, -5.6, 1], body=[0, 0, 0], neck=[4, 0, 0], head=[-8, 0, -10], jaw=8, ear_back=16, hackle=.26, tail=[38, 24, 24])),
    (2.60, dict(at=[0, -5.7, 0.4], body=[-1, 0, 0], neck=[6, 0, 0], head=[-7, 0, -13], jaw=8, ear_back=-8, ear_r=16, hackle=.3, tail=[46, 34, 36])),   # she has seen it
    (2.78, dict(at=[0, -6.0, -0.6], body=[2, 0, 0], neck=[8, 0, 0], head=[-6, 0, -13], jaw=8, ear_back=-8, ear_r=4, hackle=.32, tail=[50, 36, 44])),
    (3.05, dict(at=[0, -2.2, 7], body=[-36, 0, 0], neck=[2, 0, 0], head=[-10, 0, 0], jaw=9, ear_back=24, hackle=.34, tail=[72, 20, 10]), HEAVES),
    (3.22, dict(at=[0, -1.9, 6], body=[-28, 0, 3], neck=[0, 0, 0], head=[-10, 0, 3], jaw=9, ear_back=16, hackle=.34, tail=[84, 20, 6])),
    (3.46, dict(at=[0, -1.4, 8.4], body=[-19, 0, -3], neck=[-3, 0, 0], head=[-9, 0, -3], jaw=8, ear_back=2, hackle=.34, tail=[108, 16, 4], sway=[6, 4, 0])),
    (3.80, dict(at=[0, -1.5, 10.9], body=[-13, 0, 2], neck=[-10, 0, 0], head=[-10, 0, 3], jaw=8, ear_back=-8, hackle=.34, tail=[150, 15, 5], sway=[-5, -4, 0])),
    (4.16, dict(at=[0, -1.3, 11.6], body=[-14, 0, -2], neck=[-10, 0, 0], head=[-10, 0, -3], jaw=8, ear_back=-8, hackle=.34, tail=[156, 16, 6], sway=[6, 5, 0])),
    (4.50, dict(at=[0, -1.7, 13.6], body=[-13, 0, 0], neck=[-9, 0, 0], head=[-9, 0, 0], jaw=8, ear_back=-8, hackle=.34, tail=[158, 18, 8])),
    (4.55, dict(at=[0, -1.8, 13.7], body=[-13, 0, 0], neck=[-10, 0, 0], head=[-12, 0, 2], jaw=21, ear_back=-4, hackle=.34, tail=[160, 20, 9])),   # her smile lets go of it
    (4.63, dict(at=[0, -1.6, 14], body=[-17, 0, 0], neck=[-22, 0, 0], head=[-40, 0, 8], jaw=30, ear_back=2, hackle=.34, tail=[164, 24, 10])),
    (4.70, dict(at=[0, -1.4, 14], body=[-18, 0, 0], neck=[-22, 0, 0], head=[-48, 0, 10], jaw=36, ear_back=4, hackle=.34, tail=[165, 25, 10])),
    (4.76, dict(at=[0, -2.2, 14.2], body=[-18, 0, 0], neck=[-20, 0, 0], head=[-39, 0, 8], jaw=22, ear_back=4, hackle=.34, tail=[163, 20, 6])),
    (4.82, dict(at=[0, -1.7, 14.8], body=[-21, 0, 0], neck=[-20, 0, 0], head=[-48, 0, 6], jaw=36, ear_back=4, hackle=.34, tail=[160, 26, 12])),
    (4.93, dict(at=[0, -2.5, 16.4], body=[-33, 0, 0], neck=[-12, 0, 0], head=[-45, 0, 2], jaw=34, ear_back=4, hackle=.33, tail=[145, 30, 18])),
    (5.00, dict(at=[0, -4.9, 19], body=[-55, 0, 0], neck=[10, 0, 0], head=[-34, 0, -8], jaw=30, ear_back=2, hackle=.3, tail=[118, 34, 26])),
    (5.07, dict(at=[0, -4.3, 19.2], body=[-51, 0, 0], neck=[17, 0, 0], head=[-14, 0, -6], jaw=34, ear_back=-2, hackle=.25, tail=[112, 24, 14])),
    (5.20, dict(at=[0, -4.8, 19], body=[-48, 0, 0], neck=[22, 0, 0], head=[-2, 0, -2], jaw=32, ear_back=-6, hackle=.2, tail=[111, 9, 0])),
    (5.45, dict(at=[0, -4.6, 19], body=[-46, 0, 0], neck=[24, 0, 0], head=[-2, 0, 5], jaw=30, ear_back=-6, hackle=.1, tail=[111, 8, 0])),
    (6.06, dict(at=[0, -4.6, 19], body=[-46, 0, 0], neck=[26, 0, 0], head=[3, 0, 27], jaw=22, ear_back=-6, tail=[111, 8, 0])),
    (6.14, dict(at=[0, -4.6, 19], body=[-46, 0, 0], neck=[25, 0, 0], head=[1, 0, 24], jaw=0, ear_back=2, ear_l=14, tail=[111, 8, 0])),      # clack
    (6.24, dict(at=[0, -3.7, 18.2], body=[-42, 0, 0], neck=[34, 0, 0], head=[34, 0, 16], jaw=1, ear_back=-6, tail=[112, 8, -4])),
    (6.46, dict(at=[0, -2.1, 13], body=[17, 0, 0], neck=[38, 0, 0], head=[112, 0, 12], jaw=2, ear_back=-6, hackle=-.4, tail=[104, 10, -30])),
    (6.58, dict(at=[0, -2.3, 13.3], body=[18, 0, 0], neck=[38, 0, 0], head=[117, 0, 10], jaw=2, ear_back=-6, hackle=-.4, tail=[104, 14, -10], sway=[0, 5, 10])),
    (6.67, dict(at=[0, -2.0, 13], body=[17, 0, 0], neck=[38, 0, 0], head=[110, 6, 9], jaw=2, ear_back=-6, hackle=-.4, tail=[104, 12, -24], sway=[0, -5, -10])),
    (6.76, dict(at=[0, -2.3, 13.3], body=[18, 0, 0], neck=[38, 0, 0], head=[116, -5, 9], jaw=2, ear_back=-6, hackle=-.4, tail=[102, 14, -14])),
    (6.92, dict(at=[0, -1.2, 11.5], body=[-2, 0, 0], neck=[4, 0, 0], head=[-4, 0, 6], jaw=0, ear_back=-10, tail=[70, 10, -4])),               # she looks at B
    (7.10, dict(at=[0, -1.3, 11.2], body=[-2, 0, 0], neck=[4, 0, 0], head=[-4, 0, 7], jaw=0, ear_back=-10, tail=[56, 4, -6])),               # and works it out
    (7.38, dict(at=[0, -3.2, 5], body=[2, 0, 0], neck=[8, 0, 0], head=[-6, 0, 8], jaw=1, ear_back=10, tail=[10, -10, -8])),
    (7.80, dict(at=[0, -4, -2.6], body=[-1, 0, 0], neck=[6, 0, 0], head=[-14, 0, 13], jaw=1, ear_back=20, tail=[-18, -20, -10])),
    (7.88, dict(at=[0, -4, -3.3], body=[-1, 0, 0], neck=[7, 0, 0], head=[-17, 0, 14], jaw=3, ear_back=18, tail=[-18, -20, -10])),
    (7.96, dict(at=[0, -4, -2.6], body=[-1, 0, 0], neck=[6, 0, 0], head=[-14, 0, 13], jaw=1, ear_back=20, tail=[-18, -20, -10])),
    (8.04, dict(at=[0, -4, -3.4], body=[-1, 0, 0], neck=[7, 0, 0], head=[-17, 0, 15], jaw=3, ear_back=18, tail=[-18, -20, -10])),
    (8.26, dict(at=[0, -3.2, 0], body=[1, 0, 0], neck=[8, 0, 0], head=[8, 0, 6], jaw=0, ear_back=22, tail=[-14, -14, -8])),
    (8.62, dict(at=[0, -2.2, 0], body=[1, 0, 0], neck=[7, 0, 0], head=[10, 0, 2], jaw=0, ear_back=14, tail=[-6, -6, -4])),
    (9.20, dict(at=[0, -.22, 0], neck=[2.5, 0, 0], head=[-2, 0, 0])),
]
_A_FEET = [
    ("fl", .08, .28, 1, -3, 1.6), ("fl", .69, .92, 1, -11, 0), ("fl", 1.80, 1.96, 1, -7.5, 1.4),
    ("fl", [(2.80, 1, 0, -7.5), (2.94, 1, 4, -4), (3.06, 1, 6, 0), (3.34, 1, 4, 3.5), (3.56, 1, 0, 7.5)]), ("fl", 4.02, 4.22, 1, 12, 3.4),
    ("fl", [(4.84, 1, 0, 12), (4.94, 1.5, 5, 9), (5.04, 2, 9, 9), (5.16, 1.6, 6, 11), (5.32, 1, 0, 16)]),
    ("fl", 6.72, 6.90, 1, 9, 2), ("fl", 7.10, 7.26, 1, 0, 2), ("fl", 7.52, 7.68, 1, -7.5, 1.8), ("fl", 8.26, 8.46, 0, 0, 1.6, _END),
    ("fr", .30, .46, -1, 0, 1.2), ("fr", .69, .90, -1, -8, 0),
    ("fr", [(2.78, -1, 0, -6), (2.92, -1, 3.4, -4), (3.06, -1, 3, -1), (3.40, -1, 2.5, 2), (3.70, -1, 5.5, 5), (3.84, -1, 5.5, 7), (3.96, -1, 0, 9)]),
    ("fr", 4.28, 4.46, -1, 11, 2.6),
    ("fr", [(4.83, -1, 0, 11), (4.95, -1.5, 5, 10), (5.06, -2, 7.5, 10), (5.20, -1, 0, 17.5)]),
    ("fr", 6.90, 7.06, -1, 8, 2), ("fr", 7.30, 7.46, -1, -4, 2), ("fr", 8.54, 8.74, 0, 0, 1.6, _END),
    ("bl", .05, .20, .8, 1, 1.2), ("bl", 2.06, 2.22, .8, -3, 1.0), ("bl", 3.18, 3.34, .8, 6, 2.4), ("bl", 3.84, 4.00, .8, 12, 2.4),
    ("bl", [(4.86, .8, 0, 12), (4.94, 2, 2.4, 9), (5.01, 2.8, 4.5, 4), (5.10, 2.4, .4, 4)]),
    ("bl", 6.22, 6.38, .8, 10, 2), ("bl", 7.02, 7.18, .8, 4, 1.8), ("bl", 7.42, 7.58, .8, -2, 1.6), ("bl", 8.42, 8.60, 0, 0, 1.4, _END),
    ("br", .40, .54, -.8, -2, 1.0), ("br", [(.68, -.8, 0, -2), (.84, -1, 4, 5), (.95, -1, 6, 7), (1.06, -1, 4, 6), (1.16, -.8, 0, 3)]),
    ("br", 2.30, 2.44, -.8, 0, 1.0), ("br", 3.46, 3.64, -.8, 10, 2.4), ("br", 4.20, 4.36, -.8, 14.5, 2.2),
    ("br", [(4.87, -.8, 0, 14.5), (4.95, -2, 2.4, 12), (5.03, -3, 6, 6), (5.16, -2.4, .4, 6.5)]),
    ("br", 6.08, 6.24, -.8, 13, 2), ("br", 7.20, 7.36, -.8, 3, 2), ("br", 7.68, 7.82, -.8, 1, 1.2), ("br", 8.76, 8.92, 0, 0, 1.2, _END),
]
_B = [
    (0.00, dict(at=[0, -.4, 0], neck=[2, 0, 0], head=[4, 0, 0], jaw=7, ear_back=2)),
    (0.30, dict(at=[0, -.5, -1], body=[-5, 0, 0], neck=[2, 0, 0], head=[10, 0, 0], jaw=7, ear_back=4)),
    (0.66, dict(at=[0, -.7, -1.4], body=[-6, 0, 0], neck=[2, 0, 0], head=[10, 0, 0], jaw=7, ear_back=8, ear_l=10)),
    (0.86, dict(at=[0, -4.6, 0.4], body=[-28, 0, 0], neck=[-4, 0, 0], head=[5, 0, 0], jaw=7, ear_back=20, tail=[63, 14, 5]), dict(HEAVES, tail=0.0)),
    (1.08, dict(at=[0, -4.4, 0], body=[-25, 0, 0], neck=[-4, 0, 0], head=[7, 0, 0], jaw=7, ear_back=18, tail=[60, 12, 5])),
    (1.60, dict(at=[0, -4.7, -.4], body=[-26, 0, -1], neck=[-3, 0, 0], head=[9, 0, 3], jaw=7, ear_back=16, ear_l=0, tail=[61, 12, 5])),
    (2.10, dict(at=[0, -4.2, -2], body=[-23, 0, 1], neck=[-4, 0, 0], head=[8, 0, 2], jaw=7, ear_back=14, tail=[56, 12, 5])),
    (2.52, dict(at=[0, -1.6, -3.2], body=[5, 0, 6], neck=[-6, 0, 0], head=[17, 0, 0], jaw=7, ear_back=8, tail=[25, 5, 0])),
    (2.78, dict(at=[0, -1.2, -3.4], body=[7, 0, 6], neck=[-6, 0, 0], head=[18, 0, 0], jaw=7, ear_back=8, tail=[25, 5, 0])),
    (3.05, dict(at=[0, -2, -13.4], body=[12, 0, 0], neck=[-22, 0, 0], head=[-16, 0, 8], jaw=10, ear_back=26, hackle=.2, tail=[80, 10, 0]), YANKED),
    (3.36, dict(at=[0, -5.2, -13], body=[8, 0, 2], neck=[-15, 0, 0], head=[-13, 0, 4], jaw=9, ear_back=26, hackle=.1, tail=[60, 6, 0])),
    (3.80, dict(at=[0, -5.9, -16], body=[3, 0, 0], neck=[-10, 0, 0], head=[-10, 0, 0], jaw=8, ear_back=26, tail=[46, 0, 0])),
    (4.62, dict(at=[0, -5.9, -19], body=[3, 0, 0], neck=[-7, 0, 0], head=[-7, 0, 0], jaw=7, ear_back=20, tail=[45, 0, 0])),
    (4.74, dict(at=[0, -5.9, -18.8], body=[3, 0, 0], neck=[-6, 0, 0], head=[-8, 0, 0], jaw=7, ear_back=-8, ear_r=8, tail=[45, 0, 0])),          # oh, really?
    (4.84, dict(at=[0, -5.9, -18.6], body=[3, 0, 0], neck=[-6, 0, 0], head=[-8, 0, 0], jaw=7, ear_back=-8, tail=[45, 0, 0])),
    (5.04, dict(at=[0, -2.8, -13], body=[-24, 0, 0], neck=[-8, 0, 0], head=[-22, 0, 0], jaw=8, ear_back=14, tail=[66, 10, 0])),
    (5.28, dict(at=[0, -1.8, -12.6], body=[-13, 0, 0], neck=[4, 0, 0], head=[6, 0, 0], jaw=8, ear_back=10, tail=[40, 4, 0])),                 # dips to toss
    (5.46, dict(at=[0, -1.4, -12], body=[-16, 0, 0], neck=[-30, 0, 0], head=[-70, 0, 0], jaw=26, ear_back=14, tail=[34, 0, 0])),
    (5.66, dict(at=[0, -1.7, -12], body=[-14, 0, 0], neck=[-30, 0, 0], head=[-78, 0, 0], jaw=30, ear_back=14, tail=[30, 0, 0])),
    (5.74, dict(at=[0, -2.2, -12.4], body=[-12, 0, 0], neck=[-25, 0, 0], head=[-66, 0, 0], jaw=18, ear_back=16, tail=[30, 0, 0])),
    (5.84, dict(at=[0, -1.5, -12], body=[-15, 0, 0], neck=[-31, 0, 0], head=[-78, 0, 0], jaw=30, ear_back=14, tail=[32, 4, 0])),
    (5.94, dict(at=[0, -2.2, -12.4], body=[-12, 0, 0], neck=[-24, 0, 0], head=[-62, 0, 0], jaw=14, ear_back=14, tail=[30, 0, 0])),
    (6.08, dict(at=[0, -1.3, -12], body=[-9, 0, 0], neck=[-20, 0, 0], head=[-30, 0, 0], jaw=0, ear_back=4, tail=[20, 0, 0])),
    (6.32, dict(at=[0, -1, -12], body=[-5, 0, 0], neck=[-10, 0, 0], head=[4, 0, 0], jaw=2, ear_back=-6, tail=[12, 0, 0])),
    (6.50, dict(at=[0, -1, -12], body=[-5, 0, 0], neck=[-9, 0, 0], head=[7, 0, 9], jaw=9, ear_back=-6, tail=[10, 0, 0])),                     # licks her chops, watching
    (6.62, dict(at=[0, -1, -12], body=[-5, 0, 0], neck=[-9, 0, 0], head=[7, 0, 11], jaw=0, ear_back=-6, tail=[10, 0, 0])),
    (6.74, dict(at=[0, -1, -12], body=[-5, 0, 0], neck=[-9, 0, 0], head=[7, 0, 11], jaw=8, ear_back=-6, tail=[10, 4, 0])),
    (6.86, dict(at=[0, -1, -12], body=[-5, 0, 0], neck=[-9, 0, 0], head=[6, 0, 10], jaw=0, ear_back=-6, tail=[12, 6, 0])),
    (7.42, dict(at=[0, -1.1, -12], body=[-6, 0, 0], neck=[-10, 0, 0], head=[2, 0, 3], jaw=0, ear_back=-2, tail=[20, 8, 0])),
    (7.64, dict(at=[0, -1.4, -11.6], body=[-10, 0, 0], neck=[-20, 30, 0], head=[-18, 58, 0], jaw=0, ear_back=-4, tail=[60, 14, 6])),           # what leg?
    (7.82, dict(at=[0, -1.4, -11.4], body=[-10, 0, 0], neck=[-20, 31, 0], head=[-20, 62, 0], jaw=0, ear_back=-4, tail=[96, 20, 10])),
    (8.14, dict(at=[0, -1.4, -11.4], body=[-10, 0, 0], neck=[-20, 31, 0], head=[-20, 62, 0], jaw=0, ear_back=-4, ear_l=12, tail=[95, 20, 10])),
    (8.54, dict(at=[0, -1.0, -3.6], body=[-5, 0, 0], neck=[-9, 14, 0], head=[-9, 26, 0], jaw=0, ear_back=-2, tail=[60, 12, 4])),
    (9.20, dict(at=[0, -.22, 0], neck=[2.5, 0, 0], head=[-2, 0, 0], tail=[4, 0, 0])),
]
_B_FEET = [
    ("fl", .46, .60, 1, -3, 1.2), ("fl", 2.84, 3.06, 1, -14, 0), ("fl", 3.18, 3.33, 1, -17.5, 0), ("fl", 3.46, 3.62, 1, -21, 0),
    ("fl", 3.84, 4.00, 1, -25, 0), ("fl", 4.20, 4.36, 1, -28, 0),
    ("fl", 4.86, 5.00, 1, -17, 2.6), ("fl", 5.32, 5.44, 1, -16, 1), ("fl", 8.33, 8.50, 0, 0, 1.6, _END),
    ("fr", .22, .36, -1, -1, 1.0), ("fr", 2.84, 3.06, -1, -17, 0), ("fr", 3.18, 3.33, -1, -19, 0), ("fr", 3.46, 3.62, -1, -21, 0),
    ("fr", 3.84, 4.00, -1, -24, 0), ("fr", 4.20, 4.36, -1, -27, 0),
    ("fr", [(4.90, -1, 0, -27), (4.98, -1, 3.6, -23), (5.06, -1, 4.6, -18.5), (5.18, -1, 0, -14)]), ("fr", 8.16, 8.32, 0, 0, 1.4, _END),
    ("bl", .10, .24, .8, 2, 1.0), ("bl", 2.18, 2.34, .8, 0, 1.2), ("bl", 2.86, 3.06, .8, -9, 0), ("bl", 3.46, 3.62, .8, -10.5, 0),
    ("bl", 3.84, 4.00, .8, -13, 0), ("bl", 4.20, 4.36, .8, -15, 0), ("bl", 8.38, 8.56, 0, 0, 1.4, _END),
    ("br", .34, .46, -.8, -1, .8),
    ("br", [(2.45, -.8, 0, -1), (2.58, -1.5, 5.5, -4.6), (2.76, -1.5, 7, -5), (2.92, -1.3, 7, -4), (3.06, -1, 6, -3), (3.16, -1, 3.6, -5.5), (3.27, -.8, 0, -8)]),
    ("br", 3.62, 3.76, -.8, -11, 1.0), ("br", 4.20, 4.36, -.8, -13, 0), ("br", 8.68, 8.84, 0, 0, 1.2, _END),
]
_A_PATH = [(0.0, *A_AT), (_END, *A_AT)]
_B_PATH = [(0.0, *B_AT), (8.10, *B_AT), (8.84, 0.0, B_AT[1] + 5.0, 180.0), (_END, 0.0, B_AT[1] + 5.0, 180.0)]
# how much of the fitting of the two to the leg is done by B (0: A is the one who gives way, 1: B is)
_PULLED = [(0.0, .5), (.62, .5), (.70, 0.0), (1.2, 0.0), (2.0, .3), (2.70, .5), (2.84, 1.0), (5.0, 1.0)]
# the leg once it is B's alone: how steep (deg over level, from her mouth to its free end) and how much of it is swallowed
_LEG_UP = [(OPENS, None), (4.67, 8), (4.75, 17), (4.83, 11), (5.05, 46), (5.18, 30), (5.32, 14), (5.48, 82), (5.56, 97), (5.66, 84), (5.80, 84), (6.02, 80)]
_LEG_IN = [(5.64, 0.0), (5.74, 3.2), (5.82, 3.4), (5.94, 8.0), (GONE, 11.5)]


def _strain(role):
    """Trembling: two swells in the long hold, nothing at all in the moment before the heave, never the two in step."""
    k = 1.0 if role == "a" else 0.55
    seed = 1.0 if role == "a" else 5.0

    def more(t):
        s = k * track(t, [(.90, 0.0), (1.12, .9), (1.45, .35), (1.85, 1.0), (2.36, .5), (2.46, 0.0), (3.05, 0.0), (3.15, .5), (4.1, .25), (4.4, 0.0)])
        b = math.sin(2 * math.pi * t / (2.9 if role == "a" else 3.7) + seed)                      # (breath)
        return dict(at=[s * .22 * rough(t, seed + 3), .10 * b + s * .20 * rough(t, seed), 0.0], chest=[.6 * b, 0.0, s * .5 * rough(t, seed + 7)],
                    head=[s * .8 * rough(t, seed + 1), 0.0, s * 1.1 * rough(t, seed + 2)])
    return more


class Tug:
    """The scene at any moment: both poses and the leg."""

    def __init__(self, rig):
        self.rig = rig
        self.a = Role(rig, _A, _A_PATH, _A_FEET, late={"tail": [.02, .06, .10]}, more=_strain("a"))
        self.b = Role(rig, _B, _B_PATH, _B_FEET, late={"tail": [.02, .06, .10]}, more=_strain("b"))
        sa, sb = self.stances(OPENS)
        self.gave = [s["at"][2] - r.stance(OPENS)["at"][2] for s, r in ((sa, self.a), (sb, self.b))]
        held = self._mouths(sa, sb, OPENS)
        self.up0 = math.degrees(math.atan2(held[0][1] - held[1][1], abs(held[0][2] - held[1][2])))

    def _mouth(self, role, st, t):
        x, z, yaw = role.place(t)
        return stage_to_world((x, z), yaw, jaw_point(self.rig, build(self.rig, st)))

    def _mouths(self, sa, sb, t):
        return self._mouth(self.a, sa, t), self._mouth(self.b, sb, t)

    def stances(self, t):
        sa, sb = self.a.stance(t), self.b.stance(t)
        if t < OPENS + .1:
            w = spline(t, _PULLED)
            if t > OPENS:                                                 # (let go, they spring back to where they lean)
                k = (OPENS + .1 - t) / .1
                sa["at"][2] += k * self.gave[0]
                sb["at"][2] += k * self.gave[1]
                return sa, sb
            for _ in range(5):
                ja, jb = self._mouths(sa, sb, t)
                near = math.sqrt(max(1.0, LEG ** 2 - (ja[1] - jb[1]) ** 2 - (ja[0] - jb[0]) ** 2))
                off = (ja[2] - jb[2]) - near                              # + : too far apart
                sa["at"] = [sa["at"][0], sa["at"][1], sa["at"][2] - off * (1 - w)]
                sb["at"] = [sb["at"][0], sb["at"][1], sb["at"][2] - off * w]
        return sa, sb

    def leg(self, t, sa, sb):
        """(the leg's middle, the way from its meaty end to its hoof, how much of it is left 0..1)"""
        ja, jb = self._mouths(sa, sb, t)
        if t <= OPENS:
            return [(p + q) / 2 for p, q in zip(ja, jb)], [q - p for p, q in zip(ja, jb)], 1.0
        up = math.radians(spline(t, [(OPENS, self.up0)] + _LEG_UP[1:]))
        inn = spline(t, _LEG_IN)
        out = (0.0, math.sin(up), math.cos(up))                          # from B's mouth toward A
        left = 1.0 if t < 5.74 else max(0.0, 1.0 - .75 * (t - 5.74) / (GONE - 5.74))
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
    """The two clips."""
    tug = Tug(rig)
    steps = round(LENGTH * 40)
    clips = {}
    for i, role in enumerate((tug.a, tug.b)):
        name = "feed_tug_" + "ab"[i]
        made = bake(rig, name, LENGTH, steps, lambda t, i=i: build(rig, tug.stances(t)[i]), loop=False)
        made["timeline"] = {"0.0": stage_note(LENGTH, role.place)}
        clips[name] = made
    clips["feed_tug_a"]["timeline"]["4.55"] = "laugh"
    clips["feed_tug_b"]["timeline"]["5.84"] = "crunch"
    return clips


def make_leg(rig, bake):
    """The leg of meat's own clip, on the stage, for the carcass_chunk_leg model (its root at the scene's middle, yaw 0)."""
    return {"feed_tug": bake(rig, "feed_tug", LENGTH, round(LENGTH * 40), Tug(rig).leg_pose, loop=False)}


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
            "arena_radius": 60.0, "water_ok": False, "entry_clip": "idle", "exit_clip": "idle", "soft_bones": [],
            "beats": [{"t": .74, "name": "yank", "kind": "event"}, {"t": 2.86, "name": "heave", "kind": "event"},
                      {"t": OPENS, "name": "giggle", "kind": "event"}, {"t": 5.00, "name": "sits", "kind": "event"},
                      {"t": GONE, "name": "swallowed", "kind": "event"}],
        },
    }
    return plan
