"""An example: a small one hurries past a soldier. (Not a moment of the film.)"""
import driver_ants as da
import driver_ants_walks as ws

REASON = 'nothing: an example'
TRUE = '-'
PLACE = 'stream'
IN = OUT = {'small': .28}


def scene():
    s, w = da.Ant('soldier'), da.Ant('small')
    ms, mw = ws.Mover(s, (0, 0, 0), [(0, 'stop')]), ws.Mover(w, (12, 30, 0), [(0, 'hurry')])
    return [s, w], lambda t: {'soldier': ms.pose(t), 'small': mw.pose(t)}, 3.0
