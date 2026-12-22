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

LENGTH = 10.4
LEG = 10.4                           # between the two mouths on the leg (carcass_chunk_leg: 13 px long, the hoof at its +x end)
_END = LENGTH                        # (B ends the scene a little further in: the last steps are told from there)
A_AT, B_AT = (0.0, 22.0, 0.0), (0.0, -22.0, 180.0)
OPENS = 4.67                         # her mouth opens on the giggle: the leg is B's
GONE = 6.17                          # swallowed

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
    (3.18, dict(at=[0, -2.0, 6.4], body=[-30, 0, 2], neck=[1, 0, 0], head=[-10, 0, 2], jaw=9, ear_back=20, hackle=.34, tail=[84, 20, 6])),
    (3.32, dict(at=[0, -2.9, 6.8], body=[-17, 0, 3], neck=[0, 0, 0], head=[-5, 0, 3], jaw=9, ear_back=14, hackle=.34, tail=[98, 20, 6], sway=[6, 4, 0])),       # her forefeet land
    (3.42, dict(at=[0, -1.9, 7.4], body=[-19, 0, 0], neck=[-3, 0, 0], head=[-9, 0, 0], jaw=8, ear_back=8, hackle=.34, tail=[100, 16, 4], sway=[4, 4, 0])),
    (3.56, dict(at=[0, -2.6, 10.4], body=[-26, 0, -4], neck=[1, 0, 0], head=[-7, 0, -4], jaw=9, ear_back=18, hackle=.34, tail=[108, 10, -4], sway=[-6, 2, 4]), HEAVES),   # a pull
    (3.76, dict(at=[0, -1.3, 10.2], body=[-14, 0, 2], neck=[-10, 0, 0], head=[-11, 0, 3], jaw=8, ear_back=-4, hackle=.34, tail=[140, 16, 6], sway=[-8, -6, 0])),
    (4.00, dict(at=[0, -1.8, 9.8], body=[-15, 0, 1], neck=[-7, 0, 0], head=[-9, 0, 2], jaw=8, ear_back=8, hackle=.34, tail=[148, 12, 0], sway=[2, 0, 0])),        # stuck
    (4.20, dict(at=[0, -2.9, 14.2], body=[-30, 0, 4], neck=[2, 0, 0], head=[-7, 0, 5], jaw=9, ear_back=20, hackle=.34, tail=[128, 8, -8], sway=[8, 4, -4]), HEAVES),
    (4.36, dict(at=[0, -2.6, 13.8], body=[-27, 0, 2], neck=[-2, 0, 0], head=[-11, 0, 2], jaw=8, ear_back=-4, hackle=.34, tail=[146, 16, 6], sway=[4, 4, 0])),     # her whole weight on it: hers!
    (4.43, dict(at=[0, -2.2, 13.9], body=[-26, 0, 1], neck=[-4, 0, 0], head=[-17, 0, 4], jaw=17, ear_back=-6, hackle=.34, tail=[152, 20, 10])),                    # hee
    (4.49, dict(at=[0, -2.9, 14.2], body=[-28, 0, 1], neck=[-1, 0, 0], head=[-10, 0, 5], jaw=9, ear_back=-2, hackle=.34, tail=[150, 14, 2])),
    (4.55, dict(at=[0, -2.2, 14.3], body=[-27, 0, 0], neck=[-5, 0, 0], head=[-20, 0, 2], jaw=22, ear_back=-4, hackle=.34, tail=[156, 24, 14])),                    # hee
    (4.61, dict(at=[0, -3.0, 14.7], body=[-29, 0, 0], neck=[-2, 0, 0], head=[-13, 0, -2], jaw=13, ear_back=0, hackle=.34, tail=[152, 16, 4])),
    (4.68, dict(at=[0, -2.4, 15.2], body=[-29, 0, 0], neck=[-9, 0, 0], head=[-28, 0, -5], jaw=34, ear_back=2, hackle=.34, tail=[156, 26, 14])),                    # HA: and it is gone
    (4.76, dict(at=[0, -2.5, 16.9], body=[-34, 0, 0], neck=[-16, 0, 0], head=[-50, 0, -4], jaw=39, ear_back=4, hackle=.34, tail=[152, 32, 20])),
    (4.83, dict(at=[0, -2.7, 18.4], body=[-39, 0, 0], neck=[-10, 0, 0], head=[-41, 0, 0], jaw=24, ear_back=4, hackle=.34, tail=[146, 34, 22])),
    (4.91, dict(at=[0, -2.4, 20.0], body=[-45, 0, 0], neck=[-7, 0, 0], head=[-49, 0, 3], jaw=38, ear_back=4, hackle=.33, tail=[136, 34, 22])),
    (5.00, dict(at=[0, -4.9, 22], body=[-56, 0, 0], neck=[10, 0, 0], head=[-34, 0, -8], jaw=30, ear_back=2, hackle=.3, tail=[118, 34, 26])),
    (5.07, dict(at=[0, -4.0, 22.2], body=[-51, 0, 0], neck=[20, 0, 0], head=[-4, 0, -6], jaw=30, ear_back=-2, hackle=.25, tail=[112, 24, 14])),
    (5.17, dict(at=[0, -4.8, 22], body=[-46, 0, 0], neck=[27, 0, 0], head=[10, 0, -3], jaw=20, ear_back=0, hackle=.2, tail=[111, 9, 0])),
    (5.28, dict(at=[0, -4.5, 22], body=[-48, 0, 0], neck=[20, 0, 0], head=[-9, 0, 0], jaw=35, ear_back=-4, hackle=.2, tail=[111, 8, 0])),                         # one last ha
    (5.42, dict(at=[0, -4.6, 22], body=[-46, 0, 0], neck=[22, 0, 0], head=[-4, 0, 2], jaw=31, ear_back=-8, hackle=.1, tail=[111, 8, 0])),
    (5.60, dict(at=[0, -4.5, 22], body=[-47, 0, 0], neck=[8, 0, 0], head=[-33, 0, 5], jaw=30, ear_back=-8, tail=[111, 8, 0])),                                     # follows it up
    (5.80, dict(at=[0, -4.6, 22], body=[-46, 0, 0], neck=[10, 0, 0], head=[-29, 0, 8], jaw=28, ear_back=-8, tail=[111, 8, 0])),
    (5.90, dict(at=[0, -4.6, 22], body=[-46, 0, 0], neck=[14, 0, 0], head=[-21, 0, 11], jaw=28, ear_back=-8, tail=[111, 8, 0])),
    (6.02, dict(at=[0, -4.6, 22], body=[-46, 0, 0], neck=[15, 0, 0], head=[-19, 0, 14], jaw=26, ear_back=-8, tail=[111, 8, 0])),
    (6.20, dict(at=[0, -4.6, 22], body=[-45, 0, 0], neck=[26, 0, 0], head=[4, 0, 26], jaw=24, ear_back=-6, tail=[111, 8, 0])),                                     # and down
    (6.32, dict(at=[0, -4.6, 22], body=[-45, 0, 0], neck=[25, 0, 0], head=[2, 0, 24], jaw=22, ear_back=-6, tail=[111, 8, 0])),
    (6.39, dict(at=[0, -4.6, 22], body=[-45, 0, 0], neck=[25, 0, 0], head=[1, 0, 21], jaw=0, ear_back=2, ear_l=14, tail=[111, 8, 0])),                              # clack
    (6.48, dict(at=[0, -4.6, 21.8], body=[-43, 0, 0], neck=[27, 0, 0], head=[10, 0, 16], jaw=0, ear_back=2, tail=[111, 8, 0])),
    (6.66, dict(at=[0, -4.6, 19.8], body=[-27, 0, 5], neck=[34, 0, 0], head=[56, -14, 14], jaw=2, ear_back=16, hackle=-.4, tail=[96, 14, 10])),                     # is it under me?
    (6.75, dict(at=[0, -4.8, 19.6], body=[-25, 0, 5], neck=[36, 0, 0], head=[63, -10, 12], jaw=2, ear_back=14, hackle=-.4, tail=[95, 14, 18])),
    (6.83, dict(at=[0, -4.6, 19.8], body=[-26, 0, 4], neck=[34, 0, 0], head=[55, 8, 4], jaw=2, ear_back=16, ear_r=-14, hackle=-.4, tail=[95, 12, 4])),
    (6.92, dict(at=[0, -4.8, 19.6], body=[-25, 0, 4], neck=[36, 0, 0], head=[62, 14, 2], jaw=2, ear_back=14, hackle=-.4, tail=[96, 10, -4])),
    (7.07, dict(at=[0, -4.6, 22], body=[-45, 0, 0], neck=[22, 0, 0], head=[-5, 0, 5], jaw=0, ear_back=-10, tail=[111, 8, 0])),                                     # she looks at B
    (7.19, dict(at=[0, -4.6, 22], body=[-45, 0, 0], neck=[22, 0, 0], head=[-4, 0, 6], jaw=0, ear_back=-10, tail=[111, 8, 0])),
    (7.27, dict(at=[0, -4.5, 22.4], body=[-48, 0, 0], neck=[15, 0, 0], head=[-13, 0, 4], jaw=0, ear_back=14, hackle=.1, tail=[112, 10, 6])),                             # what was THAT
    (7.42, dict(at=[0, -4.6, 22], body=[-45, 0, 0], neck=[24, 0, 0], head=[1, 0, 19], jaw=0, ear_back=-10, tail=[111, 8, 0])),                                    # and works it out
    (7.60, dict(at=[0, -4.7, 19.4], body=[-28, 0, 2], neck=[24, 0, 0], head=[26, 0, 6], jaw=0, ear_back=2, hackle=-.2, tail=[96, 8, 0])),                           # weight onto the forelegs
    (7.74, dict(at=[0, -3.8, 17.0], body=[-13, 0, 3], neck=[18, 0, 0], head=[24, 0, 3], jaw=0, ear_back=2, hackle=-.2, tail=[78, 14, 6])),
    (7.92, dict(at=[0, -.9, 14.4], body=[8, 0, -3], neck=[6, 0, 0], head=[8, 0, 0], jaw=0, ear_back=-4, tail=[50, 26, 18])),                                       # the rump comes up last
    (8.06, dict(at=[0, -1.9, 13.4], body=[0, 0, 0], neck=[6, 0, 0], head=[-3, 0, 4], jaw=0, ear_back=2, tail=[22, 2, 6])),
    (8.36, dict(at=[0, -3.2, 6.4], body=[2, 0, 0], neck=[6, 0, 0], head=[-6, 0, 8], jaw=0, ear_back=10, tail=[4, -10, -8])),
    (8.56, dict(at=[0, -3.4, 5.4], body=[3, 0, 0], neck=[2, 0, 0], head=[-10, 0, 10], jaw=0, ear_back=-4, tail=[0, -14, -8])),                                     # may I?
    (8.92, dict(at=[0, -3.0, 1.7], body=[-3, 0, 0], neck=[-4, 0, 0], head=[-25, 0, 13], jaw=1, ear_back=20, tail=[-14, -20, -10])),
    (9.00, dict(at=[0, -3.0, .9], body=[-3, 0, 0], neck=[-3, 0, 0], head=[-28, 0, 14], jaw=4, ear_back=18, tail=[-14, -20, -10])),
    (9.08, dict(at=[0, -3.0, 1.6], body=[-3, 0, 0], neck=[-4, 0, 0], head=[-25, 0, 13], jaw=1, ear_back=20, tail=[-14, -20, -10])),
    (9.18, dict(at=[0, -2.9, -1.4], body=[-3, 0, 0], neck=[-5, -6, 0], head=[-30, -12, 14], jaw=4, ear_back=18, tail=[-14, -18, -10])),                            # the nose goes after it
    (9.32, dict(at=[0, -2.9, -1.0], body=[-2, 0, 0], neck=[-3, -5, 0], head=[-24, -10, 10], jaw=0, ear_back=12, tail=[-14, -18, -10])),
    (9.54, dict(at=[0, -2.8, 0], body=[4, 0, 0], neck=[16, 0, 0], head=[36, 0, 4], jaw=0, ear_back=18, hackle=-.2, tail=[-18, -16, -10])),                          # oh well
    (9.80, dict(at=[0, -2.5, 0], body=[4, 0, 0], neck=[16, 0, 0], head=[38, 0, 2], jaw=0, ear_back=16, hackle=-.2, tail=[-14, -14, -8])),
    (10.4, dict(at=[0, -.22, 0], neck=[2.5, 0, 0], head=[-2, 0, 0])),
]
_A_FEET = [
    ("fl", .08, .28, 1, -3, 1.6), ("fl", .69, .92, 1, -11, 0), ("fl", 1.62, 1.76, 1, -8, 1.4),
    ("fl", [(2.80, 1, 0, -8), (2.94, 1, 4, -4), (3.06, 1, 6, 0), (3.18, 1, 4, 4), (3.29, 1, 0, 6.5)]), ("fl", 3.72, 3.88, 1, 10, 3.6),
    ("fl", [(4.76, 1, 0, 10), (4.88, 1.5, 4.5, 10), (5.01, 2, 9, 12), (5.16, 1.6, 6, 14), (5.32, 1, 0, 19)]), ("fl", 6.52, 6.66, 3, 18.8, 1.4),
    ("fl", 7.42, 7.56, 1.5, 15, 1.6), ("fl", 8.04, 8.18, 1, 7, 2), ("fl", 8.60, 8.74, 1, .5, 1.6), ("fl", 9.94, 10.10, 0, 0, 1.4, _END),
    ("fr", .30, .46, -1, 0, 1.2), ("fr", .69, .90, -1, -8, 0), ("fr", 1.38, 1.50, -1, -8.8, 0),
    ("fr", [(2.78, -1, 0, -8.8), (2.92, -1, 3.4, -5), (3.06, -1, 4, -1), (3.22, -1, 3.4, 4), (3.37, -1, 0, 7)]), ("fr", 3.86, 4.00, -1, 10.5, 2.4),
    ("fr", [(4.80, -1, 0, 10.5), (4.92, -1.5, 5, 12), (5.05, -2, 7.5, 14), (5.20, -1, 0, 20.5)]),
    ("fr", [(6.50, -1, 0, 20.5), (6.62, -3.5, 3.6, 18.5), (6.86, -3.5, 3.2, 18.5), (7.02, -1, 0, 19.5)]), ("fr", 7.56, 7.70, -1, 14, 1.6),
    ("fr", [(8.22, -1, 0, 14), (8.36, -1, 3.4, 4), (8.54, -1, 3.6, 2), (8.64, -1, 0, -1)]), ("fr", 9.60, 9.74, 0, 0, 1.0, _END),
    ("bl", .05, .20, .8, 1, 1.2), ("bl", 2.06, 2.22, .8, -3, 1.0), ("bl", 3.18, 3.34, .8, 6, 2.4), ("bl", 4.04, 4.18, .8, 13, 2.4),
    ("bl", [(4.88, .8, 0, 13), (4.96, 1.2, 1.2, 11), (5.02, 1.6, 4, 7), (5.10, 1.6, .4, 6.5)]), ("bl", 7.68, 7.82, .8, 13, 1.6), ("bl", 8.12, 8.28, .8, 5.5, 1.8),
    ("bl", 8.72, 8.88, .8, 0, 1.6), ("bl", 9.98, 10.12, 0, 0, 1.0, _END),
    ("br", .40, .54, -.8, -2, 1.0), ("br", [(.68, -.8, 0, -2), (.84, -1, 4, 2), (.95, -1, 6, 3), (1.06, -1, 4, 1), (1.16, -.8, 0, -2)]),
    ("br", 2.30, 2.44, -.8, 0, 1.0), ("br", 3.42, 3.57, -.8, 10.5, 2.4), ("br", 4.12, 4.26, -.8, 14, 2.2), ("br", 4.72, 4.83, -.8, 17, 1.6),
    ("br", [(4.90, -.8, 0, 17), (4.97, -1.2, 1.4, 13), (5.04, -1.8, 5.5, 8), (5.16, -1.6, .4, 8)]), ("br", 7.80, 7.94, -.8, 13.5, 1.8),
    ("br", 8.28, 8.44, -.8, 7, 1.8), ("br", 8.80, 8.94, -.8, 2, 1.4), ("br", 10.12, 10.26, 0, 0, 1.0, _END),
]
_B = [
    (0.00, dict(at=[0, -.4, 0], neck=[2, 0, 0], head=[4, 0, 0], jaw=7, ear_back=2)),
    (0.30, dict(at=[0, -.5, -1], body=[-5, 0, 0], neck=[2, 0, 0], head=[10, 0, 0], jaw=7, ear_back=4)),
    (0.66, dict(at=[0, -.7, -1.4], body=[-6, 0, 0], neck=[2, 0, 0], head=[10, 0, 0], jaw=7, ear_back=8, ear_l=10)),
    (0.86, dict(at=[0, -4.6, 0.4], body=[-28, 0, 0], neck=[-4, 0, 0], head=[5, 0, 0], jaw=7, ear_back=20, tail=[63, 14, 5]), dict(HEAVES, tail=0.0)),
    (1.08, dict(at=[0, -4.4, 0], body=[-25, 0, 0], neck=[-4, 0, 0], head=[7, 0, 0], jaw=7, ear_back=18, tail=[60, 12, 5])),
    (1.30, dict(at=[0, -4.6, -.2], body=[-25, 0, -1], neck=[-4, 0, 0], head=[8, 0, 2], jaw=7, ear_back=18, tail=[60, 12, 5])),
    (1.40, dict(at=[0, -5.0, 2.6], body=[-32, 0, 2], neck=[1, 0, 0], head=[7, 0, -3], jaw=8, ear_back=22, tail=[68, 16, 8]), HEAVES),          # a tug
    (1.56, dict(at=[0, -4.6, .4], body=[-27, 0, -1], neck=[-3, 0, 0], head=[9, 0, 3], jaw=7, ear_back=16, tail=[62, 12, 5])),
    (1.80, dict(at=[0, -4.6, 0], body=[-26, 0, 0], neck=[-3, 0, 0], head=[9, 0, 3], jaw=7, ear_back=16, tail=[60, 10, 5])),
    (1.89, dict(at=[0, -4.9, 1.7], body=[-30, 0, 2], neck=[0, 0, 0], head=[8, 0, 0], jaw=8, ear_back=20, tail=[65, 14, 5]), HEAVES),           # half a one
    (2.12, dict(at=[0, -4.2, -1.8], body=[-23, 0, 1], neck=[-4, 0, 0], head=[8, 0, 2], jaw=7, ear_back=14, tail=[56, 12, 5])),
    (2.52, dict(at=[0, -1.6, -3.2], body=[5, 0, 6], neck=[-6, 0, 0], head=[17, 0, 0], jaw=7, ear_back=8, tail=[25, 5, 0])),
    (2.78, dict(at=[0, -1.2, -3.4], body=[7, 0, 6], neck=[-6, 0, 0], head=[18, 0, 0], jaw=7, ear_back=8, tail=[25, 5, 0])),
    (3.05, dict(at=[0, -2, -13.4], body=[12, 0, 0], neck=[-22, 0, 0], head=[-16, 0, 8], jaw=10, ear_back=26, hackle=.2, tail=[80, 10, 0]), YANKED),
    (3.32, dict(at=[0, -5.0, -13], body=[4, 0, 2], neck=[-13, 0, 0], head=[-10, 0, 4], jaw=9, ear_back=26, hackle=.1, tail=[60, 6, 0])),
    (3.56, dict(at=[0, -4.4, -15.6], body=[9, 0, -3], neck=[-20, 0, 0], head=[-17, 0, -5], jaw=10, ear_back=28, hackle=.1, tail=[70, 8, 0]), YANKED),
    (3.80, dict(at=[0, -5.6, -15.6], body=[0, 0, 0], neck=[-10, 0, 0], head=[-8, 0, 0], jaw=8, ear_back=24, tail=[52, 4, 0])),
    (4.02, dict(at=[0, -5.2, -14.6], body=[-9, 0, 2], neck=[-4, 0, 0], head=[2, 0, 4], jaw=8, ear_back=26, tail=[62, 8, 0])),                   # digs in: no further
    (4.22, dict(at=[0, -4.2, -19], body=[10, 0, 4], neck=[-22, 0, 0], head=[-19, 0, 6], jaw=10, ear_back=28, hackle=.1, tail=[74, 10, 0]), YANKED),
    (4.46, dict(at=[0, -5.2, -19], body=[4, 0, 0], neck=[-11, 0, 0], head=[-11, 0, 0], jaw=8, ear_back=26, tail=[50, 0, 0])),
    (4.67, dict(at=[0, -4.6, -18.6], body=[-5, 0, 0], neck=[-16, 0, 0], head=[-18, 0, 0], jaw=7, ear_back=14, tail=[50, 0, 0])),
    (4.83, dict(at=[0, -3.7, -10.6], body=[-33, 0, 0], neck=[-2, 0, 0], head=[-26, 0, 5], jaw=9, ear_back=0, tail=[80, 16, 6]),                 # nobody at the other end!
     {"hips": 0.0, "at": 0.0, "body": 0.0, "neck": .03, "head": .04, "ear_back": .02, "tail": [.0, .04, .08]}),
    (5.00, dict(at=[0, -3.4, -12.8], body=[-24, 0, 0], neck=[-4, 0, 0], head=[-4, 0, -3], jaw=8, ear_back=-8, tail=[62, 6, 0])),
    (5.15, dict(at=[0, -2.4, -12.8], body=[-18, 0, 0], neck=[-3, 0, 0], head=[-1, 0, 6], jaw=8, ear_back=-8, ear_r=8, tail=[48, 4, 0])),         # oh, really?
    (5.31, dict(at=[0, -1.8, -12.6], body=[-12, 0, 0], neck=[5, 0, 0], head=[8, 0, 0], jaw=8, ear_back=10, tail=[40, 4, 0])),                   # dips to toss
    (5.48, dict(at=[0, -1.4, -12], body=[-16, 0, 0], neck=[-28, 0, 0], head=[-52, 0, 0], jaw=26, ear_back=14, tail=[34, 0, 0])),
    (5.64, dict(at=[0, -1.7, -12], body=[-14, 0, 0], neck=[-28, 0, 0], head=[-59, 0, 0], jaw=33, ear_back=14, tail=[30, 0, 0])),
    (5.74, dict(at=[0, -2.5, -12.6], body=[-11, 0, 0], neck=[-21, 0, 0], head=[-46, 0, 0], jaw=16, ear_back=16, tail=[30, 0, 0])),
    (5.86, dict(at=[0, -1.4, -12], body=[-15, 0, 0], neck=[-29, 0, 0], head=[-60, 0, 0], jaw=38, ear_back=14, tail=[34, 6, 0])),
    (5.96, dict(at=[0, -2.5, -12.6], body=[-11, 0, 0], neck=[-20, 0, 0], head=[-45, 0, 0], jaw=18, ear_back=16, tail=[30, 0, 0])),
    (6.07, dict(at=[0, -1.3, -12], body=[-15, 0, 0], neck=[-30, 0, 0], head=[-60, 0, 0], jaw=30, ear_back=14, tail=[34, 6, 0])),
    (6.17, dict(at=[0, -2.2, -12.4], body=[-11, 0, 0], neck=[-22, 0, 0], head=[-45, 0, 0], jaw=0, ear_back=10, tail=[30, 0, 0])),
    (6.30, dict(at=[0, -.9, -12], body=[-15, 0, 0], neck=[-32, 0, 0], head=[-44, 0, 0], jaw=0, ear_back=6, tail=[30, 4, 0])),                    # down it goes
    (6.44, dict(at=[0, -2.4, -12.8], body=[-4, 0, 0], neck=[6, 0, 0], head=[8, 0, 0], jaw=0, ear_back=10, tail=[18, 0, 0])),
    (6.58, dict(at=[0, -1, -12], body=[-5, 0, 0], neck=[-9, 0, 0], head=[2, 0, 0], jaw=1, ear_back=-6, tail=[12, 0, 0])),
    (6.68, dict(at=[0, -1, -12], body=[-5, 0, 0], neck=[-8, 0, 0], head=[9, 0, 13], jaw=13, ear_back=-6, tail=[10, 0, 0], sway=[4, 6, 4])),       # licks her chops
    (6.78, dict(at=[0, -1, -12], body=[-5, 0, 0], neck=[-9, 0, 0], head=[7, 0, 6], jaw=0, ear_back=-6, tail=[10, 0, 0], sway=[7, 10, 10])),
    (6.88, dict(at=[.3, -1.1, -12], body=[-5, 0, 1], neck=[-8, 0, 0], head=[9, 0, -11], jaw=12, ear_back=-6, tail=[11, 4, 0], sway=[2, 8, 12])),
    (6.98, dict(at=[.4, -1.2, -12], body=[-4, 0, 1], neck=[-7, 0, 0], head=[6, 0, -4], jaw=0, ear_back=-4, tail=[13, 6, 0], sway=[-6, -2, 6])),
    (7.12, dict(at=[0, -2.4, -12.2], body=[-1, 0, 0], neck=[4, 0, 0], head=[14, 0, 0], jaw=0, ear_back=8, tail=[16, 6, 0], sway=[-10, -10, 0])),  # something comes up...
    (7.21, dict(at=[0, -.5, -11.8], body=[-9, 0, 0], neck=[-19, 0, 0], head=[-27, 0, 0], jaw=36, ear_back=16, tail=[34, 14, 4], sway=[-4, -8, -8])),   # a burp
    (7.32, dict(at=[0, -.9, -12], body=[-7, 0, 0], neck=[-15, 0, 0], head=[-20, 0, 3], jaw=27, ear_back=12, tail=[28, 16, 10])),
    (7.42, dict(at=[0, -1.2, -12], body=[-5, 0, 0], neck=[-9, 0, 0], head=[2, 0, 4], jaw=0, ear_back=-8, tail=[18, 8, 4])),
    (7.72, dict(at=[.8, -1.3, -11.4], body=[-6, 0, 3], neck=[-8, 0, 0], head=[11, 0, -5], jaw=0, ear_back=-8, ear_l=8, tail=[16, 6, 0], sway=[-6, -10, -10])),  # watches her get up
    (8.00, dict(at=[0, -.9, -11.0], body=[-7, 0, 0], neck=[-13, 0, 0], head=[3, 0, -3], jaw=0, ear_back=-8, tail=[20, 6, 0], sway=[4, 2, -6])),
    (8.40, dict(at=[0, -1.3, -11.2], body=[-8, 0, 0], neck=[-14, 0, 0], head=[8, 0, 2], jaw=0, ear_back=-8, tail=[30, 8, 0], sway=[2, 4, 4])),     # stiffens: she is coming over
    (8.80, dict(at=[0, -1.4, -11.0], body=[-9, 0, 0], neck=[-16, 0, 0], head=[2, 3, 0], jaw=0, ear_back=-4, tail=[44, 10, 4])),
    (9.02, dict(at=[0, -1.5, -10.8], body=[-9, 0, 0], neck=[-17, 4, 0], head=[-4, 8, 0], jaw=0, ear_back=2, tail=[54, 12, 4])),
    (9.18, dict(at=[0, -1.8, -10.6], body=[-10, 0, 0], neck=[-21, 26, 0], head=[-20, 48, 0], jaw=0, ear_back=-4, tail=[84, 16, 8])),              # what leg?
    (9.34, dict(at=[0, -1.8, -10.4], body=[-10, 0, 0], neck=[-20, 27, 0], head=[-23, 52, 0], jaw=0, ear_back=-4, tail=[97, 20, 10])),
    (9.52, dict(at=[0, -1.8, -10.0], body=[-9, 0, 0], neck=[-18, 25, 0], head=[-19, 47, 3], jaw=0, ear_back=-4, ear_l=14, tail=[95, 20, 10])),
    (9.90, dict(at=[0, -.9, -2.4], body=[-4, 0, 0], neck=[-7, 6, 0], head=[-2, 10, 4], jaw=0, ear_back=-4, tail=[52, 12, 4])),
    (10.4, dict(at=[0, -.22, 0], neck=[2.5, 0, 0], head=[-2, 0, 0], tail=[4, 0, 0])),
]
_B_FEET = [
    ("fl", .46, .60, 1, -3, 1.2), ("fl", 2.84, 3.06, 1, -14, 0), ("fl", 3.18, 3.33, 1, -17.5, 0), ("fl", 3.47, 3.62, 1, -22, 0), ("fl", 4.08, 4.27, 1, -28, 0),
    ("fl", [(4.69, 1, 0, -28), (4.77, 1, 3.4, -23), (4.87, 1, 2.6, -18), (4.95, 1, 0, -16)]), ("fl", 9.55, 9.72, 0, 0, 1.6, _END),
    ("fr", .22, .36, -1, -1, 1.0), ("fr", 2.84, 3.06, -1, -17, 0), ("fr", 3.18, 3.33, -1, -19, 0), ("fr", 3.50, 3.65, -1, -21, 0), ("fr", 4.10, 4.29, -1, -27, 0),
    ("fr", [(4.71, -1, 0, -27), (4.81, -1, 5, -21), (4.93, -1, 4.4, -16.5), (5.05, -1, 0, -14)]), ("fr", 9.38, 9.54, 0, 0, 1.4, _END),
    ("bl", .10, .24, .8, 2, 1.0), ("bl", 2.18, 2.34, .8, 0, 1.2), ("bl", 2.86, 3.06, .8, -9, 0), ("bl", 3.64, 3.76, .8, -12, 1.4), ("bl", 4.28, 4.38, .8, -15, 1.4),
    ("bl", 7.56, 7.70, .8, -11.5, 1.6), ("bl", 9.68, 9.84, 0, 0, 1.4, _END),
    ("br", .34, .46, -.8, -1, .8),
    ("br", [(2.45, -.8, 0, -1), (2.58, -1.5, 5.5, -4.6), (2.76, -1.5, 7, -5), (2.92, -1.3, 7, -4), (3.06, -1, 6, -3), (3.16, -1, 3.6, -5.5), (3.27, -.8, 0, -8)]),
    ("br", 3.80, 3.92, -.8, -11.5, 1.2), ("br", 4.34, 4.44, -.8, -13.5, 1.2), ("br", 7.80, 7.95, -.8, -9.5, 1.6), ("br", 9.88, 10.04, 0, 0, 1.2, _END),
]
_A_PATH = [(0.0, *A_AT), (_END, *A_AT)]
_B_PATH = [(0.0, *B_AT), (9.35, *B_AT), (10.05, 0.0, B_AT[1] + 5.0, 180.0), (_END, 0.0, B_AT[1] + 5.0, 180.0)]
# how much of the fitting of the two to the leg is done by B (0: A is the one who gives way, 1: B is)
_PULLED = [(0.0, .5), (.62, .5), (.70, 0.0), (1.2, 0.0), (2.0, .3), (2.70, .5), (2.84, 1.0), (5.0, 1.0)]
# the leg once it is B's alone: how steep (deg over level, from her mouth to its free end) and how much of it is swallowed
_LEG_UP = [(OPENS, None), (4.74, 26), (4.85, 66), (4.95, 40), (5.05, 47), (5.17, 34), (5.31, 14), (5.49, 58), (5.57, 74), (5.67, 62), (GONE, 62)]
_LEG_IN = [(5.65, 0.0), (5.75, 2.4), (5.86, 2.6), (5.97, 5.4), (6.07, 5.6), (GONE, 11.5)]


def _strain(role):
    """Trembling: two swells in the long hold, nothing at all in the moment before the heave, never the two in step."""
    k = 1.0 if role == "a" else 0.55
    seed = 1.0 if role == "a" else 5.0

    def more(t):
        s = k * track(t, [(.90, 0.0), (1.12, .9), (1.45, .35), (1.85, 1.0), (2.36, .5), (2.46, 0.0), (3.05, 0.0), (3.15, .4), (3.7, .3), (3.98, 1.0), (4.12, .3), (4.36, 0.0)])
        b = math.sin(2 * math.pi * t / (2.9 if role == "a" else 3.7) + seed)                      # (breath)
        pant = track(t, [(4.9, 0.0), (5.3, 1.0), (6.1, .8), (6.4, 0.0)]) if role == "a" else 0.0            # (out of breath, mouth open)
        b += pant * .9 * math.sin(2 * math.pi * 2.6 * t)
        return dict(at=[s * .22 * rough(t, seed + 3), .10 * b + s * .20 * rough(t, seed), 0.0], jaw=pant * 2.5 * math.sin(2 * math.pi * 2.6 * t - .8), chest=[.6 * b, 0.0, s * .5 * rough(t, seed + 7)],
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
        left = 1.0 if t < 6.07 else max(0.0, 1.0 - .75 * (t - 6.07) / (GONE - 6.07))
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
    clips["feed_tug_a"]["timeline"]["4.41"] = "laugh"
    clips["feed_tug_b"]["timeline"]["5.96"] = "crunch"
    clips["feed_tug_b"]["timeline"]["7.17"] = "burp"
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
            "arena_radius": 63.0, "water_ok": False, "entry_clip": "idle", "exit_clip": "idle", "soft_bones": [],
            "beats": [{"t": .74, "name": "yank", "kind": "event"}, {"t": 2.86, "name": "heave", "kind": "event"},
                      {"t": OPENS, "name": "giggle", "kind": "event"}, {"t": 5.00, "name": "sits", "kind": "event"},
                      {"t": GONE, "name": "swallowed", "kind": "event"}],
        },
    }
    return plan
