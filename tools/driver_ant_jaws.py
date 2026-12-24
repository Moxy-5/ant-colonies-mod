"""Where a driver ant's closed jaws are while she bites, hangs on and lets go, read from her own clips: the table in
savanna client/HeldLegs.java, by which a held cricket's leg is drawn to her jaws. Run it again when one of the three clips changes.

    python tools/driver_ant_jaws.py        prints the table: every 0.1 s, thousandths of her length ahead of her middle, and up
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import clip_check as cc  # noqa: E402

for ant in ('small', 'medium', 'soldier'):
    animal = cc.Animal('driver_ant_' + ant)
    along = [p[2] for bone, corners, _ in animal.model.posed({}) for p in corners if 'antenna' not in bone and 'leg' not in bone]
    length = max(along) - min(along)
    for clip in ('bite', 'clamp_hold', 'let_go'):
        played = cc.Played(animal, clip)
        ahead, up = [], []
        for i in range(int(played.length * 10 + 1e-6) + 1):
            tips = []
            for jaw in ('mandible_l', 'mandible_r'):
                points = [p for bone, corners, _ in played.posed(i / 10) if bone == jaw for p in corners]
                front = min(p[2] for p in points)
                tip = [p for p in points if p[2] < front + 0.6]
                tips.append([sum(p[k] for p in tip) / len(tip) for k in (1, 2)])
            up.append(round(500 * (tips[0][0] + tips[1][0]) / length))
            ahead.append(round(-500 * (tips[0][1] + tips[1][1]) / length))
        print(ant, clip)
        print('   {' + ', '.join(map(str, ahead)) + '}, {' + ', '.join(map(str, up)) + '}')
