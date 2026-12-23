"""feed_tug, the hyenas' tug of war over one leg of meat (2026-12-22, docs/plans/hyena-hunting-clips.md): a duet and the leg.

"She giggled." A is young and eager, B is old and bored, and both have the same leg in their teeth. B sits back and A is
yanked flat. A long strain; A sneaks her hind feet under her. B lifts one foot, only to set it better, and A throws herself
back: the old one is towed along the ground like a rug. A has it! She hangs her whole weight on it, and it slips through
her teeth a notch at a time until it is gone, and she sits down hard. She finds it all very funny, until B tosses the leg up and swallows it. A looks for it under her own belly. Then she goes and smells B's breath.

Written with the poses of spotted_hyena_hunt.py. The leg is stiff: while both hold it their mouths are always its length
apart, so what one does goes through the other. Whoever is being pulled at that moment is the one moved to fit (_PULLED).
"""
import copy
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import rot  # noqa: E402
from motion_kit import spline, stage_note, stage_to_world  # noqa: E402
from spotted_hyena_hunt import FEET, Role, build, rough, track  # noqa: E402

LENGTH = 11.34
LEG = 10.4                           # between the two mouths on the leg (carcass_chunk_leg: 13 px long, the hoof at its +x end)
_END = LENGTH                        # (B ends the scene a little further in: the last steps are told from there)
A_AT, B_AT = (0.0, 22.0, 0.0), (0.0, -22.0, 180.0)
OPENS = 4.89                         # it slips out of her teeth: the leg is B's
GONE = 7.12                          # swallowed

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
    (1.34, dict(at=[0, -4.4, -4.6], body=[10, 0, 1], neck=[-5, 0, 0], head=[-9, 0, -9], jaw=8, ear_back=20, hackle=.2, tail=[36, 14, 8])),
    (1.50, dict(at=[0, -4.3, -8], body=[18, 0, -4], neck=[-13, 0, 0], head=[-10, 0, -6], jaw=10, ear_back=28, hackle=.2, tail=[78, 10, 0]), YANKED),
    (1.70, dict(at=[0, -4.6, -6], body=[10, 0, 2], neck=[-5, 0, 0], head=[-9, 0, -10], jaw=8, ear_back=24, hackle=.2, tail=[38, 12, 8], sway=[0, 4, 8])),
    (1.84, dict(at=[0, -5.0, -5], body=[8, 0, 0], neck=[-4, 0, 0], head=[-9, 0, -8], jaw=8, ear_back=22, hackle=.2, tail=[34, 10, 0])),
    (1.92, dict(at=[-1.2, -5.0, -5], body=[9, 5, -5], neck=[-5, 9, 0], head=[-9, 10, 13], jaw=9, ear_back=28, hackle=.2, tail=[44, -14, -10])),       # is shaken with it
    (2.01, dict(at=[1.2, -5.0, -4.6], body=[9, -5, 5], neck=[-5, -9, 0], head=[-9, -10, -19], jaw=9, ear_back=28, hackle=.2, tail=[46, 14, 14])),
    (2.10, dict(at=[-.6, -5.1, -4], body=[8, 3, -3], neck=[-4, 5, 0], head=[-9, 5, 4], jaw=8, ear_back=24, hackle=.2, tail=[40, -8, -12])),
    (2.22, dict(at=[0, -5.2, -2.6], body=[6, 0, -1], neck=[-1, 0, 0], head=[-9, 0, -9], jaw=8, ear_back=20, hackle=.2, tail=[32, 14, 10])),
    (2.46, dict(at=[0, -5.6, 1], body=[0, 0, 0], neck=[4, 0, 0], head=[-8, 0, -10], jaw=8, ear_back=16, hackle=.26, tail=[38, 24, 24])),
    (2.60, dict(at=[0, -5.7, 0.4], body=[-1, 0, 0], neck=[6, 0, 0], head=[-7, 0, -13], jaw=8, ear_back=-8, ear_r=16, hackle=.3, tail=[46, 34, 36])),   # she has seen it
    (2.78, dict(at=[0, -6.0, -0.6], body=[2, 0, 0], neck=[8, 0, 0], head=[-6, 0, -13], jaw=8, ear_back=-8, ear_r=4, hackle=.32, tail=[50, 36, 44])),
    (3.05, dict(at=[0, -2.2, 7], body=[-36, 0, 0], neck=[2, 0, 0], head=[-10, 0, 0], jaw=9, ear_back=24, hackle=.34, tail=[72, 20, 10]), HEAVES),
    (3.18, dict(at=[0, -2.0, 6.4], body=[-30, 0, 2], neck=[1, 0, 0], head=[-10, 0, 2], jaw=9, ear_back=20, hackle=.34, tail=[84, 20, 6])),
    (3.32, dict(at=[0, -2.9, 6.8], body=[-17, 0, 3], neck=[0, 0, 0], head=[-5, 0, 3], jaw=9, ear_back=14, hackle=.34, tail=[98, 20, 6], sway=[6, 4, 0])),       # her forefeet land
    (3.42, dict(at=[0, -1.9, 7.4], body=[-19, 0, 0], neck=[-3, 0, 0], head=[-9, 0, 0], jaw=8, ear_back=8, hackle=.34, tail=[100, 16, 4], sway=[4, 4, 0])),
    (3.56, dict(at=[0, -2.6, 10.4], body=[-26, 0, -4], neck=[1, 0, 0], head=[-7, 0, -4], jaw=9, ear_back=18, hackle=.34, tail=[108, 10, -4], sway=[-6, 2, 4]), HEAVES),   # a pull
    (3.76, dict(at=[0, -1.3, 10.2], body=[-14, 0, 2], neck=[-10, 0, 0], head=[-11, 0, 3], jaw=8, ear_back=-4, hackle=.34, tail=[140, 16, 6], sway=[-8, -6, 0])),
    (4.00, dict(at=[0, -1.8, 9.8], body=[-15, 0, 1], neck=[-7, 0, 0], head=[-1, 0, 2], jaw=13, ear_back=8, hackle=.34, tail=[148, 12, 0], sway=[2, 0, 0])),        # stuck
    (4.20, dict(at=[0, -2.9, 14.2], body=[-30, 0, 4], neck=[2, 0, 0], head=[0, 0, 5], jaw=13, ear_back=20, hackle=.34, tail=[128, 8, -8], sway=[8, 4, -4]), HEAVES),
    (4.36, dict(at=[0, -2.6, 13.4], body=[-26, 0, 3], neck=[-1, 0, 0], head=[-1, 0, 4], jaw=12, ear_back=4, hackle=.34, tail=[142, 14, 6], sway=[4, 4, 0])),   # her whole weight on it: hers!
    (4.44, dict(at=[0, -2.5, 13.4], body=[-26, 0, 2], neck=[-1, 0, 0], head=[-1, 0, 3], jaw=13, ear_back=0, hackle=.34, tail=[146, 12, 4])),
    (4.50, dict(at=[0, -4.0, 15.4], body=[-35, 0, -4], neck=[3, 0, 0], head=[-19, 0, -8], jaw=17, ear_back=28, hackle=.34, tail=[122, -8, -14])),                 # it slips
    (4.61, dict(at=[0, -3.5, 15.2], body=[-32, 0, -2], neck=[2, 0, 0], head=[-4, 0, -4], jaw=13, ear_back=12, hackle=.34, tail=[130, 4, -4])),
    (4.67, dict(at=[0, -5.0, 17.0], body=[-41, 0, 5], neck=[6, 0, 0], head=[-23, 0, 10], jaw=22, ear_back=30, hackle=.34, tail=[112, 22, 18])),                   # and slips
    (4.77, dict(at=[0, -4.5, 16.8], body=[-38, 0, 3], neck=[4, 0, 0], head=[-13, 0, 6], jaw=15, ear_back=18, hackle=.34, tail=[120, 14, 8])),
    (4.83, dict(at=[0, -4.8, 17.8], body=[-41, 0, 0], neck=[0, 0, 0], head=[-28, 0, 0], jaw=29, ear_back=22, hackle=.34, tail=[122, 14, 10])),
    (4.90, dict(at=[0, -4.0, 18.4], body=[-41, 0, 0], neck=[-7, 0, 0], head=[-40, 0, -3], jaw=38, ear_back=6, hackle=.34, tail=[128, 24, 16])),                   # gone
    (4.98, dict(at=[0, -2.4, 19.8], body=[-46, 0, 0], neck=[-12, 0, 0], head=[-50, 0, -4], jaw=40, ear_back=4, hackle=.34, tail=[132, 32, 22])),
    (5.06, dict(at=[0, -1.7, 21.2], body=[-54, 0, 0], neck=[-2, 0, 0], head=[-46, 0, 0], jaw=36, ear_back=4, hackle=.32, tail=[126, 34, 24])),
    (5.15, dict(at=[0, -4.4, 22], body=[-60, 0, 0], neck=[12, 0, 0], head=[-32, 0, -7], jaw=30, ear_back=2, hackle=.3, tail=[116, 34, 26])),                      # her rump is down
    (5.24, dict(at=[0, -4.7, 21.6], body=[-42, 0, 2], neck=[26, 0, 0], head=[14, 0, -4], jaw=12, ear_back=4, hackle=.2, tail=[110, 16, 6])),                      # the rest of her follows
    (5.36, dict(at=[0, -4.6, 21.6], body=[-44, 0, 2], neck=[24, 0, 0], head=[5, 0, -3], jaw=14, ear_back=2, hackle=.2, tail=[110, 8, 0])),                       # nothing. she just sits there
    (5.50, dict(at=[0, -4.6, 21.6], body=[-44, 0, 2], neck=[24, 0, 0], head=[6, 0, -2], jaw=12, ear_back=-2, ear_l=12, hackle=.2, tail=[110, 6, -4])),
    (5.58, dict(at=[0, -4.4, 22.2], body=[-54, 0, 3], neck=[8, 0, 0], head=[-34, 0, 6], jaw=40, ear_back=-8, hackle=.2, tail=[116, -10, -14])),                   # HA
    (5.66, dict(at=[0, -4.6, 21.8], body=[-44, 0, 1], neck=[20, 0, 0], head=[-10, 0, 3], jaw=20, ear_back=2, hackle=.2, tail=[110, 10, 10])),
    (5.75, dict(at=[0, -4.4, 22.2], body=[-53, 0, -4], neck=[9, 0, 0], head=[-33, 0, -9], jaw=40, ear_back=-8, hackle=.2, tail=[116, 14, 16])),                   # HA
    (5.84, dict(at=[0, -4.6, 21.8], body=[-45, 0, -1], neck=[19, 0, 0], head=[-11, 0, -4], jaw=22, ear_back=2, hackle=.15, tail=[110, -6, -10])),
    (5.93, dict(at=[0, -4.4, 22], body=[-50, 0, 1], neck=[12, 0, 0], head=[-25, 0, 3], jaw=35, ear_back=-6, hackle=.1, tail=[113, 6, 6])),                       # ha...
    (6.04, dict(at=[0, -4.5, 22], body=[-47, 0, 0], neck=[17, 0, 0], head=[-7, 0, 4], jaw=5, ear_back=-14, tail=[111, 6, 0])),                                  # ...? her mouth shuts
    (6.17, dict(at=[0, -4.2, 22], body=[-50, 0, 0], neck=[4, 0, 0], head=[-36, 0, 4], jaw=9, ear_back=-14, tail=[112, 6, 0])),                                 # it goes up
    (6.30, dict(at=[0, -4.6, 21.8], body=[-41, 0, 1], neck=[13, 0, 0], head=[-19, 0, 10], jaw=17, ear_back=-4, tail=[110, 6, 0])),                              # one gulp: she leans after it
    (6.48, dict(at=[0, -4.6, 21.6], body=[-37, 0, 1], neck=[9, 0, 0], head=[-28, 0, 8], jaw=19, ear_back=-12, tail=[108, 10, 6])),
    (6.62, dict(at=[0, -4.8, 21.4], body=[-32, 0, 0], neck=[12, 0, 0], head=[-22, 0, -8], jaw=26, ear_back=0, tail=[106, 12, 10])),                             # two
    (6.82, dict(at=[0, -4.2, 22], body=[-50, 0, -2], neck=[7, 0, 0], head=[-29, 0, -14], jaw=8, ear_back=-14, tail=[112, -6, -14])),                             # it is stuck! perhaps...
    (7.04, dict(at=[0, -4.7, 21.6], body=[-37, 0, 0], neck=[26, 0, 0], head=[8, 0, 10], jaw=30, ear_back=12, tail=[108, 8, 0])),                                 # no
    (7.14, dict(at=[0, -4.7, 21.6], body=[-37, 0, 0], neck=[25, 0, 0], head=[5, 0, 12], jaw=28, ear_back=8, tail=[108, 8, 0])),
    (7.18, dict(at=[0, -4.6, 22], body=[-41, 0, 0], neck=[25, 0, 0], head=[1, 0, 15], jaw=0, ear_back=4, ear_l=14, tail=[111, 8, 0])),                              # clack
    (7.25, dict(at=[0, -4.6, 21.8], body=[-39, 0, 0], neck=[27, 0, 0], head=[10, 0, 12], jaw=0, ear_back=2, tail=[111, 8, 0])),
    (7.42, dict(at=[0, -4.6, 19.8], body=[-27, 0, 5], neck=[34, 0, 0], head=[56, -14, 14], jaw=2, ear_back=16, hackle=-.4, tail=[96, 14, 10])),                     # is it under me?
    (7.51, dict(at=[0, -4.8, 19.6], body=[-25, 0, 5], neck=[36, 0, 0], head=[63, -10, 12], jaw=2, ear_back=14, hackle=-.4, tail=[95, 14, 18])),
    (7.59, dict(at=[0, -4.6, 19.8], body=[-26, 0, 4], neck=[34, 0, 0], head=[55, 8, 4], jaw=2, ear_back=16, ear_r=-14, hackle=-.4, tail=[95, 12, 4])),
    (7.68, dict(at=[0, -4.8, 19.6], body=[-25, 0, 4], neck=[36, 0, 0], head=[62, 14, 2], jaw=2, ear_back=14, hackle=-.4, tail=[96, 10, -4])),
    (7.84, dict(at=[0, -4.6, 21.6], body=[-37, 0, 2], neck=[20, 0, 0], head=[-9, 0, 5], jaw=0, ear_back=-10, tail=[108, 12, 8])),                                  # she looks at B, sunk down
    (7.94, dict(at=[0, -4.6, 21.6], body=[-37, 0, 2], neck=[20, 0, 0], head=[-8, 0, 7], jaw=0, ear_back=-10, tail=[108, 12, 6])),
    (8.03, dict(at=[0, -4.5, 22.4], body=[-47, 0, 0], neck=[14, 0, 0], head=[-14, 0, 4], jaw=0, ear_back=16, hackle=.1, tail=[112, 16, 10])),                       # what was THAT
    (8.19, dict(at=[0, -4.6, 21.8], body=[-40, 0, 0], neck=[24, 0, 0], head=[-2, 0, 20], jaw=0, ear_back=-10, tail=[109, 6, 0])),                                  # and works it out
    (8.36, dict(at=[0, -3.6, 19.4], body=[-28, 0, 2], neck=[24, 0, 0], head=[24, 0, 8], jaw=0, ear_back=2, hackle=-.2, tail=[96, 8, 0])),                           # weight onto the forelegs
    (8.52, dict(at=[0, -4.2, 16.8], body=[-14, 0, 4], neck=[19, 0, 0], head=[26, 0, 3], jaw=0, ear_back=4, hackle=-.2, tail=[80, 14, 6])),
    (8.74, dict(at=[0, -.9, 14.4], body=[8, 0, -3], neck=[6, 0, 0], head=[8, 0, 0], jaw=0, ear_back=-4, tail=[50, 26, 18])),                                       # the rump comes up last
    (8.88, dict(at=[0, -1.9, 12.8], body=[0, 0, 0], neck=[6, 0, 0], head=[-3, 0, 4], jaw=0, ear_back=2, tail=[22, 2, 6])),
    (9.12, dict(at=[0, -3.2, 6.4], body=[2, 0, 0], neck=[6, 0, 0], head=[-6, 0, 8], jaw=0, ear_back=10, tail=[4, -10, -8])),
    (9.32, dict(at=[0, -3.4, 5.4], body=[3, 0, 0], neck=[2, 0, 0], head=[-10, 0, 10], jaw=0, ear_back=-4, tail=[0, -14, -8])),                                     # may I?
    (9.68, dict(at=[0, -3.0, 0.1], body=[-3, 0, 0], neck=[-4, 0, 0], head=[-25, 0, 13], jaw=1, ear_back=20, tail=[-14, -20, -10])),
    (9.76, dict(at=[0, -3.0, -0.7], body=[-3, 0, 0], neck=[-3, 0, 0], head=[-28, 0, 14], jaw=4, ear_back=18, tail=[-14, -20, -10])),
    (9.84, dict(at=[0, -3.0, 0.0], body=[-3, 0, 0], neck=[-4, 0, 0], head=[-25, 0, 13], jaw=1, ear_back=20, tail=[-14, -20, -10])),
    (9.92, dict(at=[0, -2.4, 3.6], body=[-9, 0, 0], neck=[-14, 0, 0], head=[-22, 4, -12], jaw=6, ear_back=30, tail=[-14, -18, -10])),                               # phew!
    (10.01, dict(at=[0, -2.7, 3.2], body=[-6, 0, 2], neck=[-8, 6, 0], head=[-8, 8, 16], jaw=0, ear_back=30, tail=[-14, 6, 10])),                                     # shakes it out of her nose
    (10.09, dict(at=[0, -2.8, 3.0], body=[-5, 0, -2], neck=[-6, -6, 0], head=[-6, -8, -16], jaw=0, ear_back=28, tail=[-14, -8, -10])),
    (10.32, dict(at=[0, -3.8, .6], body=[7, 0, 0], neck=[27, 0, 0], head=[43, 0, 4], jaw=0, ear_back=22, hackle=-.4, tail=[-20, -10, -4])),                          # oh well
    (10.60, dict(at=[0, -3.5, .4], body=[7, 0, 0], neck=[26, 0, 0], head=[45, 0, 1], jaw=0, ear_back=20, hackle=-.4, tail=[-18, -8, -4])),
    (11.34, dict(at=[0, -.22, 0], neck=[2.5, 0, 0], head=[-2, 0, 0])),
]
_A_FEET = [
    ("fl", 0.08, 0.28, 1, -3, 1.6), ("fl", 0.69, 0.92, 1, -11, 0), ("fl", 1.41, 1.52, 1, -14.5, 0), ("fl", 1.66, 1.79, 1, -12, 1.4), ("fl", 2.27, 2.40, 1, -8, 1.2),
    ("fl", [(2.80, 1, 0, -8), (2.94, 1, 4, -4), (3.06, 1, 6, 0), (3.18, 1, 4, 4), (3.29, 1, 0, 6.5)]), ("fl", 3.72, 3.88, 1, 10, 3.6), ("fl", 4.45, 4.51, 1, 11.2, 0),
    ("fl", 4.63, 4.69, 1, 12.6, 0), ("fl", [(4.88, 1, 0, 12.6), (4.98, 1.5, 4.5, 11), (5.10, 2, 9, 12), (5.22, 1.8, 7, 14), (5.56, 1, 0, 19)]),
    ("fl", [(6.68, 1, 0, 19), (6.78, 1.4, 3.2, 17.5), (6.92, 1.4, 3.4, 17.5), (7.04, 1.2, 0, 18.4)]), ("fl", 7.28, 7.42, 3, 18.8, 1.4),
    ("fl", 8.18, 8.32, 1.5, 15, 1.6), ("fl", 8.80, 8.94, 1, 7, 2), ("fl", 9.36, 9.50, 1, .5, 1.6), ("fl", 10.70, 10.86, 0, 0, 1.4, _END),
    ("fr", 0.30, 0.46, -1, 0, 1.2), ("fr", 0.69, 0.90, -1, -12, 0), ("fr", 1.41, 1.52, -1, -15, 0), ("fr", 1.94, 2.06, -1.6, -12, 1.6), ("fr", 2.46, 2.59, -1, -8.8, 1.2),
    ("fr", [(2.78, -1, 0, -8.8), (2.92, -1, 3.4, -5), (3.06, -1, 4, -1), (3.22, -1, 3.4, 4), (3.37, -1, 0, 7)]), ("fr", 3.86, 4.00, -1, 10.5, 2.4),
    ("fr", 4.46, 4.52, -1, 11.8, 0), ("fr", 4.64, 4.70, -1, 13.4, 0), ("fr", [(4.90, -1, 0, 13.4), (5.00, -1.5, 5, 12), (5.12, -2, 8, 14), (5.25, -1, 0, 20.5)]),
    ("fr", [(7.26, -1, 0, 20.5), (7.38, -3.5, 3.6, 18.5), (7.62, -3.5, 3.2, 18.5), (7.78, -1, 0, 19.5)]), ("fr", 8.32, 8.46, -1, 14, 1.6),
    ("fr", [(8.98, -1, 0, 14), (9.12, -1, 3.4, 4), (9.30, -1, 3.6, 2), (9.40, -1, 0, -1)]), ("fr", 10.36, 10.50, 0, 0, 1.0, _END),
    ("bl", 0.05, 0.20, .8, 1, 1.2), ("bl", 1.36, 1.47, .8, -3.5, 0), ("bl", 2.10, 2.25, .8, -3, 1.0), ("bl", 3.18, 3.34, .8, 6, 2.4), ("bl", 4.04, 4.18, .8, 13, 2.4),
    ("bl", [(5.03, .8, 0, 13), (5.11, 1.2, 3.6, 9.5), (5.20, 1.6, 4.6, 6.5), (5.56, 1.6, .4, 6.5)]), ("bl", 8.28, 8.41, .8, 13, 1.6),
    ("bl", 8.90, 9.05, .8, 5.5, 1.8), ("bl", 9.48, 9.64, .8, 0, 1.6), ("bl", 10.74, 10.88, 0, 0, 1.0, _END),
    ("br", 0.40, 0.54, -.8, -2, 1.0), ("br", [(0.68, -.8, 0, -2), (0.84, -1, 4, 2), (0.95, -1, 6, 3), (1.06, -1, 4, 1), (1.16, -.8, 0, -2)]),
    ("br", 1.37, 1.48, -.8, -5.5, 0), ("br", 2.34, 2.47, -.8, 0, 1.0), ("br", 3.42, 3.57, -.8, 10.5, 2.4), ("br", 4.12, 4.26, -.8, 14, 2.2),
    ("br", 4.94, 5.05, -.8, 17, 1.6), ("br", [(5.12, -.8, 0, 17), (5.19, -1.2, 1.4, 13), (5.26, -1.8, 5.5, 8), (5.62, -1.6, .4, 8)]),
    ("br", 8.64, 8.78, -.8, 13.5, 1.8), ("br", 9.04, 9.20, -.8, 7, 1.8), ("br", 9.56, 9.70, -.8, 2, 1.4), ("br", 10.88, 11.02, 0, 0, 1.0, _END),
]
_B = [
    (0.00, dict(at=[0, -.4, 0], neck=[2, 0, 0], head=[4, 0, 0], jaw=7, ear_back=2)),
    (0.30, dict(at=[0, -.5, -1], body=[-5, 0, 0], neck=[2, 0, 0], head=[10, 0, 0], jaw=7, ear_back=4)),
    (0.66, dict(at=[0, -.7, -1.4], body=[-6, 0, 0], neck=[2, 0, 0], head=[10, 0, 0], jaw=7, ear_back=8, ear_l=10)),
    (0.86, dict(at=[0, -4.6, 1.8], body=[-28, 0, 0], neck=[-4, 0, 0], head=[5, 0, 0], jaw=7, ear_back=20, tail=[63, 14, 5]), dict(HEAVES, tail=0.0)),
    (1.08, dict(at=[0, -4.4, 1.4], body=[-25, 0, 0], neck=[-4, 0, 0], head=[7, 0, 0], jaw=7, ear_back=18, tail=[60, 12, 5])),
    (1.28, dict(at=[0, -4.0, -1.8], body=[-19, 0, -1], neck=[-6, 0, 0], head=[8, 0, 2], jaw=7, ear_back=8, tail=[52, 12, 5])),                  # gives a little...
    (1.42, dict(at=[0, -3.7, 4.4], body=[-35, 0, 3], neck=[3, 0, 0], head=[7, 0, -4], jaw=9, ear_back=30, tail=[76, 20, 10]), HEAVES),          # ...and hauls
    (1.60, dict(at=[0, -4.2, 3.6], body=[-28, 0, -1], neck=[-3, 0, 0], head=[9, 0, 3], jaw=7, ear_back=16, tail=[60, 10, 5])),
    (1.80, dict(at=[0, -4.6, 1.6], body=[-26, 0, 0], neck=[-3, 0, 0], head=[9, 0, 3], jaw=7, ear_back=16, tail=[60, 10, 5])),
    (1.89, dict(at=[1.2, -4.6, 2.2], body=[-28, 4, 6], neck=[0, -11, 0], head=[8, -10, -17], jaw=9, ear_back=24, tail=[72, -16, -12])),         # shakes it, like a dog
    (1.98, dict(at=[-1.2, -4.6, 2], body=[-28, -4, -6], neck=[0, 11, 0], head=[8, 10, 17], jaw=9, ear_back=24, tail=[78, 16, 14])),
    (2.07, dict(at=[.7, -4.5, 1.6], body=[-27, 2, 3], neck=[-1, -6, 0], head=[8, -6, -10], jaw=8, ear_back=20, tail=[76, -8, -12])),
    (2.20, dict(at=[0, -4.4, 0], body=[-25, 0, 0], neck=[-3, 0, 0], head=[8, 0, 2], jaw=7, ear_back=12, tail=[62, 6, 5])),
    (2.44, dict(at=[0, -4.0, -0.8], body=[-22, 0, 1], neck=[-4, 0, 0], head=[9, 0, 2], jaw=7, ear_back=6, tail=[54, 6, 5])),
    (2.66, dict(at=[0, -1.9, -3.4], body=[2, 0, 6], neck=[-6, 0, 0], head=[16, 0, 0], jaw=7, ear_back=6, tail=[30, 5, 0])),                    # up, to set a foot better
    (2.80, dict(at=[0, -1.6, -3.0], body=[4, 0, 6], neck=[-6, 0, 0], head=[17, 0, 0], jaw=7, ear_back=8, tail=[27, 5, 0])),
    (3.05, dict(at=[0, -2, -13.4], body=[12, 0, 0], neck=[-22, 0, 0], head=[-16, 0, 8], jaw=10, ear_back=26, hackle=.2, tail=[80, 10, 0]), YANKED),
    (3.32, dict(at=[0, -5.0, -13], body=[4, 0, 2], neck=[-13, 0, 0], head=[-10, 0, 4], jaw=9, ear_back=26, hackle=.1, tail=[60, 6, 0])),
    (3.56, dict(at=[0, -4.4, -15.6], body=[9, 0, -3], neck=[-20, 0, 0], head=[-17, 0, -5], jaw=10, ear_back=28, hackle=.1, tail=[70, 8, 0]), YANKED),
    (3.80, dict(at=[0, -5.6, -15.6], body=[0, 0, 0], neck=[-10, 0, 0], head=[-8, 0, 0], jaw=8, ear_back=24, tail=[52, 4, 0])),
    (4.02, dict(at=[0, -5.2, -14.6], body=[-9, 0, 2], neck=[-4, 0, 0], head=[2, 0, 4], jaw=8, ear_back=26, tail=[62, 8, 0])),                   # digs in: no further
    (4.22, dict(at=[0, -4.6, -18.6], body=[10, 0, 4], neck=[-22, 0, 0], head=[-19, 0, 6], jaw=10, ear_back=28, hackle=.1, tail=[74, 10, 0]), YANKED),
    (4.38, dict(at=[0, -5.0, -19.2], body=[6, 0, 2], neck=[-13, 0, 0], head=[-14, 0, 4], jaw=8, ear_back=28, tail=[62, 5, 0])),
    (4.52, dict(at=[0, -4.4, -18.2], body=[-5, 0, -4], neck=[-9, 0, 0], head=[-9, 0, -6], jaw=9, ear_back=-4, tail=[50, 10, 8])),              # it gives?
    (4.62, dict(at=[0, -5.0, -18.4], body=[-2, 0, -2], neck=[-12, 0, 0], head=[-14, 0, -2], jaw=8, ear_back=22, tail=[56, 4, 0])),
    (4.70, dict(at=[0, -4.6, -17.2], body=[-10, 0, 4], neck=[-9, 0, 0], head=[-9, 0, 6], jaw=9, ear_back=0, tail=[62, -10, -10])),
    (4.80, dict(at=[0, -5.0, -17.4], body=[-7, 0, 2], neck=[-13, 0, 0], head=[-15, 0, 2], jaw=8, ear_back=24, tail=[60, -2, 0])),
    (4.89, dict(at=[0, -4.6, -17.0], body=[-11, 0, 0], neck=[-13, 0, 0], head=[-16, 0, 0], jaw=7, ear_back=22, tail=[60, 0, 0])),
    (4.99, dict(at=[0, -3.4, -9.6], body=[-31, 0, 0], neck=[-2, 0, 0], head=[-26, 0, 5], jaw=9, ear_back=0, tail=[86, 16, 6]),                  # nobody at the other end!
     {"hips": 0.0, "at": 0.0, "body": 0.0, "neck": .03, "head": .04, "ear_back": .02, "tail": [.0, .04, .08]}),
    (5.07, dict(at=[0, -2.6, -5.8], body=[-39, 0, -5], neck=[-4, 0, 0], head=[-24, 0, -9], jaw=9, ear_back=2, tail=[100, 22, 16])),                # her hind feet run after her...
    (5.16, dict(at=[0, -4.9, -5.8], body=[-27, 0, 2], neck=[2, 0, 0], head=[-14, 0, 4], jaw=8, ear_back=8, tail=[84, 10, 0])),
    (5.25, dict(at=[0, -5.6, -7.2], body=[-11, 0, 3], neck=[6, 0, 0], head=[-4, 0, 6], jaw=8, ear_back=12, tail=[66, 4, 0])),                  # ...and she comes down on her forefeet
    (5.44, dict(at=[0, -3.4, -9], body=[-13, 0, 1], neck=[-6, 0, 0], head=[-16, 0, 3], jaw=8, ear_back=0, tail=[54, 4, 0])),
    (5.65, dict(at=[0, -2.5, -9.4], body=[-15, 0, 0], neck=[-7, 0, 0], head=[-14, 0, 7], jaw=8, ear_back=-8, ear_r=8, tail=[50, 4, 0])),          # oh, really?
    (5.77, dict(at=[0, -2.4, -9.6], body=[-9, 0, 0], neck=[6, 0, 0], head=[9, 0, 0], jaw=8, ear_back=10, tail=[40, 4, 0])),                     # dips to toss
    (5.94, dict(at=[0, -1.4, -9], body=[-17, 0, 0], neck=[-28, 0, 0], head=[-52, 0, 0], jaw=16, ear_back=14, tail=[34, 0, 0])),
    (6.10, dict(at=[0, -1.7, -9], body=[-15, 0, 0], neck=[-28, 0, 0], head=[-57, 0, 0], jaw=26, ear_back=14, tail=[30, 0, 0])),
    (6.19, dict(at=[0, -.9, -8.6], body=[-20, 0, 0], neck=[-31, 0, 0], head=[-60, 0, 0], jaw=39, ear_back=10, tail=[36, 6, 0])),                # throws it up...
    (6.29, dict(at=[0, -1.7, -9.8], body=[-14, 0, 0], neck=[-12, 0, 0], head=[-38, 0, 0], jaw=30, ear_back=20, tail=[28, 0, 0])),               # ...and catches it deeper
    (6.44, dict(at=[0, -1.5, -9.4], body=[-14, 0, 0], neck=[-19, 0, 0], head=[-44, 0, 2], jaw=29, ear_back=14, tail=[28, 0, 0])),
    (6.52, dict(at=[0, -1.1, -8.8], body=[-17, 0, 0], neck=[-29, 0, 0], head=[-56, 0, 0], jaw=39, ear_back=12, tail=[32, 5, 0])),
    (6.60, dict(at=[0, -1.5, -9.6], body=[-14, 0, 0], neck=[-17, 0, 0], head=[-42, 0, 0], jaw=33, ear_back=16, tail=[28, 0, 0])),
    (6.73, dict(at=[0, -.7, -9], body=[-18, 0, 1], neck=[-33, 0, 0], head=[-50, 0, 4], jaw=34, ear_back=20, tail=[36, 0, 0])),                  # stuck: the neck gets long
    (6.86, dict(at=[0, -.6, -9], body=[-18, 0, -1], neck=[-34, 0, 0], head=[-52, 0, -4], jaw=42, ear_back=24, tail=[38, 0, 0])),
    (6.94, dict(at=[0, -1.6, -9.6], body=[-12, 0, 0], neck=[-24, 0, 0], head=[-46, 0, 0], jaw=44, ear_back=26, tail=[28, 0, 0])),                # the last hard gulp
    (7.07, dict(at=[0, -3.0, -10.3], body=[-4, 0, 0], neck=[-9, 0, 0], head=[-34, 0, 0], jaw=16, ear_back=28, tail=[22, 0, 0])),
    (7.18, dict(at=[0, -1.2, -9], body=[-12, 0, 0], neck=[-29, 0, 0], head=[-34, 0, 0], jaw=0, ear_back=6, tail=[30, 6, 0])),
    (7.30, dict(at=[0, -2.2, -9.6], body=[-4, 0, 0], neck=[4, 0, 0], head=[8, 0, 0], jaw=0, ear_back=8, tail=[18, 0, 0])),
    (7.44, dict(at=[0, -1, -9.0], body=[-5, 0, 0], neck=[-8, 0, 0], head=[9, 0, 13], jaw=13, ear_back=-6, tail=[10, 0, 0], sway=[4, 6, 4])),       # licks her chops
    (7.54, dict(at=[0, -1, -9.0], body=[-5, 0, 0], neck=[-9, 0, 0], head=[7, 0, 6], jaw=0, ear_back=-6, tail=[10, 0, 0], sway=[7, 10, 10])),
    (7.64, dict(at=[.3, -1.1, -9.0], body=[-5, 0, 1], neck=[-8, 0, 0], head=[9, 0, -11], jaw=12, ear_back=-6, tail=[11, 4, 0], sway=[2, 8, 12])),
    (7.74, dict(at=[.4, -1.2, -9.0], body=[-4, 0, 1], neck=[-7, 0, 0], head=[6, 0, -4], jaw=0, ear_back=-4, tail=[13, 6, 0], sway=[-6, -2, 6])),
    (7.86, dict(at=[0, -3.8, -9.4], body=[3, 0, 0], neck=[12, 0, 0], head=[22, 0, 0], jaw=0, ear_back=10, tail=[16, 6, 0], sway=[-10, -10, 0])),  # something comes up...
    (7.97, dict(at=[0, -.4, -8.6], body=[-12, 0, 0], neck=[-23, 0, 0], head=[-34, 0, 0], jaw=42, ear_back=18, tail=[40, 14, 4], sway=[-4, -8, -8])),   # a burp
    (8.10, dict(at=[0, -.8, -8.8], body=[-10, 0, 0], neck=[-20, 0, 0], head=[-30, 0, 3], jaw=36, ear_back=14, tail=[34, 16, 10])),
    (8.22, dict(at=[0, -1.4, -9], body=[-5, 0, 0], neck=[-4, 0, 0], head=[8, 0, 5], jaw=0, ear_back=-8, tail=[20, 8, 4])),
    (8.36, dict(at=[1.2, -1.6, -8.6], body=[-5, 0, 4], neck=[0, 0, 0], head=[15, -6, -20], jaw=0, ear_back=-10, ear_l=10, tail=[16, 10, 4], sway=[-6, -12, -14])),  # watches her get up
    (8.54, dict(at=[1.0, -1.5, -8.6], body=[-5, 0, 3], neck=[-2, 0, 0], head=[13, 0, -8], jaw=15, ear_back=-2, tail=[14, 0, 0], sway=[2, -4, -10])),   # licks her chops once more
    (8.66, dict(at=[-.4, -1.3, -8.6], body=[-6, 0, -2], neck=[-5, 0, 0], head=[8, 0, 11], jaw=0, ear_back=-6, tail=[16, 4, 0], sway=[10, 10, 6])),
    (8.92, dict(at=[-.6, -2.4, -10.2], body=[0, 0, -2], neck=[12, 0, 0], head=[26, 0, 6], jaw=0, ear_back=-12, hackle=-.2, tail=[24, 6, 0], sway=[4, 10, 10])),   # looks down at her: what now?
    (9.18, dict(at=[0, -1.9, -9.4], body=[-5, 0, 0], neck=[-2, 0, 0], head=[18, 0, 0], jaw=0, ear_back=4, tail=[40, 6, 4])),
    (9.40, dict(at=[0, -1.4, -7.2], body=[-13, 0, 0], neck=[-20, 0, 0], head=[0, 2, 0], jaw=0, ear_back=10, tail=[60, 10, 4])),                 # chin up, leaning away
    (9.78, dict(at=[0, -1.5, -7.8], body=[-9, 0, 0], neck=[-17, 4, 0], head=[-4, 8, 0], jaw=0, ear_back=2, tail=[54, 12, 4])),
    (9.94, dict(at=[0, -1.8, -7.6], body=[-11, 7, 3], neck=[-20, 33, 0], head=[-18, 58, 0], jaw=0, ear_back=-4, tail=[84, 16, 8])),              # what leg?
    (10.10, dict(at=[0, -1.8, -7.4], body=[-11, 8, 3], neck=[-19, 34, 0], head=[-21, 62, 0], jaw=0, ear_back=-4, tail=[97, 20, 10])),
    (10.28, dict(at=[0, -1.8, -7.0], body=[-10, 7, 2], neck=[-17, 32, 0], head=[-17, 56, 3], jaw=0, ear_back=-4, ear_l=14, tail=[95, 20, 10])),
    (10.66, dict(at=[0, -.9, -2.4], body=[-4, 0, 0], neck=[-7, 6, 0], head=[-2, 10, 4], jaw=0, ear_back=-4, tail=[52, 12, 4])),
    (11.34, dict(at=[0, -.22, 0], neck=[2.5, 0, 0], head=[-2, 0, 0], tail=[4, 0, 0])),
]
_B_FEET = [
    ("fl", 0.46, 0.60, 1, -3, 1.2), ("fl", 1.35, 1.45, 1, .5, 0), ("fl", 1.62, 1.75, 1, -3, 1.4), ("fl", 2.84, 3.06, 1, -14, 0), ("fl", 3.18, 3.33, 1, -17.5, 0),
    ("fl", 3.47, 3.62, 1, -22, 0), ("fl", 4.08, 4.27, 1, -28, 0), ("fl", [(4.90, 1, 0, -28), (4.98, 1, 3.6, -20), (5.07, 1.4, 5, -13), (5.17, 1, 0, -12)]),
    ("fl", 10.31, 10.48, 0, 0, 1.6, _END),
    ("fr", 0.22, 0.36, -1, -1, 1.0), ("fr", 1.36, 1.46, -1, 2, 0), ("fr", 2.22, 2.35, -1, -1, 1.2), ("fr", 2.84, 3.06, -1, -17, 0), ("fr", 3.18, 3.33, -1, -19, 0),
    ("fr", 3.50, 3.65, -1, -21, 0), ("fr", 4.10, 4.29, -1, -27, 0), ("fr", [(4.92, -1, 0, -27), (5.01, -1, 5, -18), (5.11, -1.6, 6, -12), (5.22, -1, 0, -10)]),
    ("fr", 10.14, 10.30, 0, 0, 1.4, _END),
    ("bl", 0.10, 0.24, .8, 2, 1.0), ("bl", 2.30, 2.44, .8, 0, 1.0), ("bl", 2.86, 3.06, .8, -9, 0), ("bl", 3.64, 3.76, .8, -12, 1.4), ("bl", 4.28, 4.38, .8, -15, 1.4),
    ("bl", 4.95, 5.07, 1.2, -7.5, 1.2), ("bl", 5.60, 5.72, 1, -8.5, 1.4), ("bl", 8.30, 8.44, .8, -7, 1.6), ("bl", 10.44, 10.60, 0, 0, 1.4, _END),
    ("br", 0.34, 0.46, -.8, -1, .8),
    ("br", [(2.56, -.8, 0, -1), (2.68, -1.5, 5.5, -4), (2.80, -1.5, 4.6, 1), (2.91, -1.3, 3.4, 0), (3.02, -1, 1.8, -6), (3.12, -.8, 0, -7.5), (3.30, -.8, 0, -9.5)]),
    ("br", 3.80, 3.92, -.8, -11.5, 1.2), ("br", 4.34, 4.66, -.8, -13.5, 1.2), ("br", 5.03, 5.17, -1.4, -4.5, 1.2), ("br", 5.68, 5.81, -1, -6, 1.6),
    ("br", 9.28, 9.42, -.8, -4.5, 1.4), ("br", 10.64, 10.80, 0, 0, 1.2, _END),
]
_A_PATH = [(0.0, *A_AT), (_END, *A_AT)]
_B_PATH = [(0.00, *B_AT), (10.11, *B_AT), (10.81, 0.0, B_AT[1] + 5.0, 180.0), (_END, 0.0, B_AT[1] + 5.0, 180.0)]
# how much of the fitting of the two to the leg is done by B (0: A is the one who gives way, 1: B is)
_PULLED = [(0.0, .5), (.62, .5), (.70, 0.0), (1.2, 0.0), (2.0, .3), (2.70, .5), (2.84, 1.0), (4.24, 1.0), (4.40, 0.0), (5.3, 0.0)]
# the leg once it is B's alone. It lies between her open jaws and turns with her head, so it slides in and never through her:
# its line runs from her throat out between the jaws; a little of its own swing on top (deg, + up)
_SWING = [(OPENS, 0.0), (4.98, -3), (5.09, 5), (5.20, -3), (5.32, 0.0), (5.77, -3), (5.88, -7), (5.98, 4), (6.10, 0.0), (GONE, 0.0)]
# how far its hoof is past the throat (px, - : still in the mouth). Two gulps take the thin bone in; the thick meat stops at her
# lips, and there it sticks. The hoof never goes further than her head can hide (_ROOM): past that the leg gets shorter.
_DEEP = [(OPENS, -.9), (6.19, -.9), (6.27, 1.6), (6.52, 1.6), (6.60, 3.0), (6.79, 2.8), (6.90, 6.6), (6.96, 7.0), (7.07, 12.4), (GONE, 13.2)]
_ROOM, _LONG, _HOOF = 4.0, 13.0, 7.0                 # (the model: 13 px long, the hoof's end at its x +7)
_THROAT = [0.0, 15.5, -13.9]
_GRIP = [0.0, 15.2, -16.57]                         # where the leg lies in a mouth: between the teeth, not up in the nose
_BITE = 14.0                                        # how far the jaws must be apart to have the bone between them (deg)
# how far apart the two mouths are on it: it slips through her teeth, a notch at a time
_APART = [(0.0, 11.3), (4.43, 11.3), (4.48, 11.7), (4.60, 11.7), (4.65, 12.1), (4.77, 12.1), (4.83, 12.4), (OPENS, 12.5)]


def _strain(role):
    """Trembling: two swells in the long hold, nothing at all in the moment before the heave, never the two in step."""
    k = 1.0 if role == "a" else 0.55
    seed = 1.0 if role == "a" else 5.0

    def more(t):
        s = k * track(t, [(.90, 0.0), (1.12, .9), (1.45, .35), (1.85, 1.0), (2.36, .5), (2.46, 0.0), (3.05, 0.0), (3.15, .4), (3.7, .3), (3.98, 1.0), (4.12, .3), (4.36, 0.0)])
        b = math.sin(2 * math.pi * t / (2.9 if role == "a" else 3.7) + seed)                      # (breath)
        pant = track(t, [(5.9, 0.0), (6.1, .7), (6.9, .8), (7.15, 0.0)]) if role == "a" else 0.0            # (out of breath, mouth open)
        b += pant * .9 * math.sin(2 * math.pi * 2.6 * t)
        return dict(at=[s * .22 * rough(t, seed + 3), .10 * b + s * .20 * rough(t, seed), 0.0], jaw=pant * 2.5 * math.sin(2 * math.pi * 2.6 * t - .8), chest=[.6 * b, 0.0, s * .5 * rough(t, seed + 7)],
                    head=[s * .8 * rough(t, seed + 1), 0.0, s * 1.1 * rough(t, seed + 2)])
    return more


class Tug:
    """The scene at any moment: both poses and the leg."""

    def __init__(self, rig):
        self.rig = rig
        self._known = {}
        self.a = Role(rig, _A, _A_PATH, _A_FEET, late={"tail": [.02, .06, .10]}, more=_strain("a"))
        self.b = Role(rig, _B, _B_PATH, _B_FEET, late={"tail": [.02, .06, .10]}, more=_strain("b"))
        sa, sb = self.stances(OPENS)
        turn = self.turn
        self.gave = [s["at"][2] - r.stance(OPENS)["at"][2] for s, r in ((sa, self.a), (sb, self.b))]
        held = self._mouths(sa, sb, OPENS)
        self.turn = turn
        self.up0 = math.degrees(math.atan2(held[0][1] - held[1][1], abs(held[0][2] - held[1][2])))

    def _mouth(self, role, st, t):
        m, o, put = self._head(role, st, t)
        return put(self.rig.world_pt(m, o, "head", _GRIP))

    def _head(self, role, st, t):
        """(the head's matrices, from the model to the stage)"""
        x, z, yaw = role.place(t)
        m, o = self.rig.fk_world(build(self.rig, st), ("root", "body", "chest", "neck", "head"))
        return m, o, lambda p: stage_to_world((x, z), yaw, p)

    def _axes(self, role, st, t):
        """The head's own left, up and back on the stage."""
        m, o, put = self._head(role, st, t)
        c = put(self.rig.world_pt(m, o, "head", _GRIP))
        return [[p - q for p, q in zip(put(self.rig.world_pt(m, o, "head", [g + (k == i) for k, g in enumerate(_GRIP)])), c)] for i in range(3)]

    def _mouths(self, sa, sb, t):
        return self._mouth(self.a, sa, t), self._mouth(self.b, sb, t)

    def _turn(self, role, st, t, out, had):
        """The head goes along with a leg that points out of the mouth: how far it must turn (down, right) from its own pose."""
        ax = self._axes(role, st, t)
        x, y, z = (sum(p * q for p, q in zip(a, out)) for a in ax)
        off = (-math.degrees(math.atan2(y, -z)) - st["jaw"] / 2, -math.degrees(math.atan2(x, -z)))
        ease = (7.0, 5.0)                                                 # (this much it may stand crooked in the teeth)
        full = [a + b for a, b in zip(off, had)]
        return [f - e * math.tanh(f / e) for f, e in zip(full, ease)]

    @staticmethod
    def _turned(st, by):
        up = min(by[0], 0.0) * .35                                        # (looking up the neck helps; down it would tear the mane)
        out = dict(st)
        out["neck"] = [st["neck"][0] + up, st["neck"][1], st["neck"][2]]
        out["head"] = [st["head"][0] + by[0] - up, st["head"][1] + by[1], st["head"][2]]
        return out

    def stances(self, t):
        """Both poses at a moment (worked out once: the two clips, the leg and its roll all ask for the same ones)."""
        if t not in self._known:
            self._known[t] = self._stances(t)
        return tuple(copy.deepcopy(st) for st in self._known[t])

    def _stances(self, t):
        sa, sb = self.a.stance(t), self.b.stance(t)
        bite = _BITE * track(t, [(0.0, .6), (.15, 1.0), (5.9, 1.0), (6.0, 0.0)])
        sb["jaw"] = max(sb["jaw"], bite)
        if t < OPENS:
            sa["jaw"] = max(sa["jaw"], bite)
        if t < OPENS + .1:
            w = spline(t, _PULLED)
            if t > OPENS:                                                 # (let go, they spring back to where they lean)
                k = (OPENS + .1 - t) / .1
                sa["at"][2] += k * self.gave[0]
                sb["at"][2] += k * self.gave[1]
                return self._turned(sa, [k * v for v in self.turn[0]]), self._turned(sb, [k * v for v in self.turn[1]])
            ta, tb = [0.0, 0.0], [0.0, 0.0]
            pa, pb = sa, sb
            for _ in range(7):
                ja, jb = self._mouths(pa, pb, t)
                near = math.sqrt(max(1.0, track(t, _APART) ** 2 - (ja[1] - jb[1]) ** 2 - (ja[0] - jb[0]) ** 2))
                off = (ja[2] - jb[2]) - near                              # + : too far apart
                sa["at"] = [sa["at"][0], sa["at"][1], sa["at"][2] - off * (1 - w)]
                sb["at"] = [sb["at"][0], sb["at"][1], sb["at"][2] - off * w]
                pa, pb = self._turned(sa, ta), self._turned(sb, tb)
                ja, jb = self._mouths(pa, pb, t)
                n = math.dist(ja, jb)
                out = [(q - p) / n for p, q in zip(ja, jb)]
                ta, tb = self._turn(self.a, pa, t, out, ta), self._turn(self.b, pb, t, [-v for v in out], tb)
                pa, pb = self._turned(sa, ta), self._turned(sb, tb)
            if t == OPENS:
                self.turn = (ta, tb)
            return pa, pb
        return sa, sb

    def leg(self, t, sa, sb):
        """(the leg's middle, the way from its meaty end to its hoof, how much of it is left 0..1)"""
        ja, jb = self._mouths(sa, sb, t)
        if t <= OPENS:
            k = LEG / 2 / math.sqrt(sum((p - q) ** 2 for p, q in zip(ja, jb)))                    # (it is fast in B's mouth)
            return [q + (p - q) * k for p, q in zip(ja, jb)], [q - p for p, q in zip(ja, jb)], 1.0
        throat, way = self._mouth_line(sb, t)
        deep = spline(t, _DEEP)
        inside = min(deep, _ROOM)
        size = max(.02, (_LONG - (deep - inside)) / _LONG)                 # (what is past her head is not there any more)
        mid = [h + w * (_HOOF * size - inside) for h, w in zip(throat, way)]
        out = way
        if t < OPENS + .1:                                                # (out of the pull and into her mouth's own line)
            e = (t - OPENS) / .1
            e = e * e * (3 - 2 * e)
            old = (0.0, math.sin(math.radians(self.up0)), math.cos(math.radians(self.up0)))
            out = [a + (b - a) * e for a, b in zip(old, way)]
            n = math.sqrt(sum(v * v for v in out))
            out = [v / n for v in out]
            mid = [a + (b - a) * e for a, b in zip([p + o * LEG / 2 for p, o in zip(jb, old)], mid)]
        squeezed = track(deep, [(6.6, 1.0), (9.0, .75), (12.0, .55), (13.2, .3)])        # (thinner only once the meat is inside)
        return mid, [-o for o in out], ([size, squeezed, squeezed * track(deep, [(2.8, 1.0), (4.0, .9)])] if t < GONE else 0.0)

    def _mouth_line(self, sb, t):
        """(B's throat on the stage, the way out between her jaws)"""
        mats, origs = self.rig.fk_world(build(self.rig, sb), ("root", "body", "chest", "neck", "head"))
        x, z, yaw = self.b.place(t)
        a = math.radians(-sb["jaw"] / 2 + spline(t, _SWING))
        ends = (_THROAT, [0.0, _THROAT[1] + 10 * math.sin(a), _THROAT[2] - 10 * math.cos(a)])
        h, o = (stage_to_world((x, z), yaw, self.rig.world_pt(mats, origs, "head", p)) for p in ends)
        return h, [(q - p) / 10 for p, q in zip(h, o)]

    def leg_pose(self, t):
        """The leg as a pose of its model (bone "chunk") on the stage."""
        sa, sb = self.stances(t)
        mid, along, left = self.leg(t, sa, sb)
        n = math.sqrt(sum(v * v for v in along)) or 1.0
        x = [v / n for v in along]
        w = track(t, [(4.4, .5), (OPENS + .05, 0.0)])                      # (it rolls with the heads that hold it)
        side = [(w * p if w else 0.0) - (1 - w) * q for p, q in zip(self._axes(self.a, sa, t)[0], self._axes(self.b, sb, t)[0])]
        lean = sum(p * q for p, q in zip(side, x))
        z = [p - lean * q for p, q in zip(side, x)]
        n = math.sqrt(sum(v * v for v in z))
        z = [v / n for v in z]
        y = [z[1] * x[2] - z[2] * x[1], z[2] * x[0] - z[0] * x[2], z[0] * x[1] - z[1] * x[0]]
        m = [[x[i], y[i], z[i]] for i in range(3)]
        return {"chunk": {"position": list(mid), "rotation": rot(m), "scale": left if isinstance(left, list) else [max(left, .001)] * 3}}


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
    clips["feed_tug_a"]["timeline"]["5.54"] = "laugh"
    clips["feed_tug_b"]["timeline"]["6.27"] = "crunch"
    clips["feed_tug_b"]["timeline"]["7.93"] = "burp"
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
            "about": "A tug of war over one leg of meat: A has all but won it, it slips out of her teeth, she laughs, and B swallows it.",
            "partner": "spotted_hyena", "clip_a": "feed_tug_a", "clip_b": "feed_tug_b", "size_a": 1.0, "size_b": 1.0,
            "arena_radius": 63.0, "water_ok": False, "entry_clip": "idle", "exit_clip": "idle", "soft_bones": [],
            "beats": [{"t": .74, "name": "yank", "kind": "event"}, {"t": 2.86, "name": "heave", "kind": "event"},
                      {"t": OPENS, "name": "slips", "kind": "event"}, {"t": 5.15, "name": "sits", "kind": "event"},
                      {"t": GONE, "name": "swallowed", "kind": "event"}],
        },
    }
    return plan
