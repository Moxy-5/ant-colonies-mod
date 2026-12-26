"""The film of the soldiers who guard their waiting queen while the others dig (docs/plans/driver-ants-game/clips.md, "On guard"), played from
the clip files as the game plays them; the places are such as DriverGuardGoal picks.

    python tools/driver_ants_queen_guard.py film OUT.mp4             all round the queen, then one guard close by
    python tools/driver_ants_queen_guard.py sheet ring|near OUT.png [n [from to]]
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants_nest_films as nf  # noqa: E402

B, Actor, Way = nf.B, nf.Actor, nf.Way
# (the light of the drawing tool falls on the middle of the stage only: here it has to reach all round the ring)
PAGE = nf.da.cf.PAGE
nf.da.cf.PAGE = PAGE.replace('s.left=-90;s.right=90;s.top=90;s.bottom=-90;', 's.left=-200;s.right=200;s.top=200;s.bottom=-200;').replace('mapSize.set(2048,2048)', 'mapSize.set(4096,4096)')
# her clip, where she stands (blocks from the queen's middle), how far off straight outward she looks, and where in her loop she is
GUARDS = (('guard', (1.75, -.95), 8, 3.0), ('guard_b', (-1.95, -.35), -12, 7.4), ('guard_c', (.55, 1.95), 10, 1.0))


def scene():
    q = nf.queen()
    court = [nf.presser(*a, label=f'c{i}', shift=i * 1.3) for i, a in enumerate((('small', .30, 1, [(3.0, 'press_feel')]), ('medium', .45, 1, [(1.2, 'press_clean')]), ('small', .66, 1, []),
                                                                                  ('medium', .38, -1, []), ('small', .56, -1, [(5.2, 'press_foot')])))]
    guards = []
    for n, (clip, (x, z), off, at) in enumerate(GUARDS):
        yaw = math.degrees(math.atan2(-x, -z)) + off
        guards.append(Actor('soldier', [(0, clip, (x * B, nf.at_queen(z)), yaw)], label=f'g{n}', shift=at))
    # two of the others: one comes out of the hole with a load of soil, one goes back to it
    busy = [Actor('medium', [(0, Way('medium', [(-150, 39), (-122, 42), (-108, 75), (-112, 140), (-90, 230)]), 'carry')], label='b0'),
            Actor('small', [(0, Way('small', [(-60, 210), (-88, 130), (-100, 70), (-125, 39), (-190, 39)]))], label='b1')]
    return [q, *court, *guards, *busy]


def part(title, seconds, d, at, near, size=(1120, 560), fov=17):
    def make():
        import driver_ants_waiting_place as wp      # (it draws this scene too)
        actors = scene()
        carrier = next(a for a in actors if a.a.label == 'b0')
        soil = nf.ride(carrier, nf.dc.FIT['medium'][0], None, label='soil')
        return nf.Part(title, seconds, [nf.eye(d, at, near, fov)], actors, [*wp.setting(), soil], slow=None, size=size)
    return make


SHOTS = {'ring': part('the soldiers guard their queen while the others dig', 12.0, (36, 58, -60), (4, 0, nf.at_queen(-.1)), 2.75, fov=47),
         'near': part('one of them, close by', 10.8, (62, 24, 30), (GUARDS[0][1][0] * B, 3, nf.at_queen(GUARDS[0][1][1])), 1.35)}
nf.PARTS.update(SHOTS)

if __name__ == '__main__':
    if sys.argv[1] == 'sheet':
        nf.sheet(sys.argv[2], sys.argv[3], *(int(v) if i == 0 else float(v) for i, v in enumerate(sys.argv[4:])))
    else:
        nf.film(list(SHOTS), sys.argv[2], 2)
