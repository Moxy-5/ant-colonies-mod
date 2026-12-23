"""Puts the spider's moves (_tarantula_spider.py), the ants we know (_tarantula_ants.py) and the crowd (_tarantula_crowd.py) together, shot by shot.

Each of the three has MOVES = {shot: maker}. The clock is the shot's own: t seconds since the shot began (a little less than 0 and a little more than its length may be asked too).
    spider:  maker(s, t) -> pose            s is the tk.Spider; return s.pose(...)
    ants:    maker(boss) -> f(t) -> {label: (actor, pose)}
    crowd:   the same
boss.at(t) is the spider as it is at t, ready to be asked (on_leg, on_back, tip, fang ...); boss.s without a time is whatever was asked last. In a shot without a spider boss.at gives None.
What the crowd must not run into: ants may give their maker's function an attribute `room`: f(t) -> [(x, z, radius)]."""
import importlib

import _tarantula as T


class Boss:
    def __init__(self, shot):
        self.shot, self.s, self.seen, self.now = shot, None, {}, None
        self.move = importlib.import_module('_tarantula_spider').MOVES.get(shot)
        if self.move:
            self.s = T.Spider()

    def at(self, t):
        if not self.move:
            return None
        k = round(t, 5)
        if k != self.now:
            if k not in self.seen:
                if len(self.seen) > 6000:
                    self.seen.clear()
                p = self.move(self.s, t)
                self.seen[k] = (p, self.s.at, self.s.yaw, self.s.lift, dict(self.s.missed))
            p, self.s.at, self.s.yaw, self.s.lift, self.s.missed = self.seen[k]
            self.s.set(p)
            self.now = k
        return self.s


class act:
    def __init__(self):
        self.shot, self.actors = None, []

    def open(self, shot):
        if shot == self.shot:
            return
        self.shot, self.boss, self.parts, self.pool = shot, Boss(shot), [], {}
        for m in ('_tarantula_ants', '_tarantula_crowd'):
            f = importlib.import_module(m).MOVES.get(shot)
            if f:
                self.parts.append(f(self.boss))
                self.boss.room = getattr(self.parts[-1], 'room', None)

    def pose_at(self, t):
        out = {}
        for f in self.parts:
            for label, (a, p) in f(t).items():
                if label in out:
                    raise ValueError(f'two with the name {label} in {self.shot}')
                self.pool[label], out[label] = a, p
                a.label = label
        s = self.boss.at(t)
        if s:
            self.pool['spider'], out['spider'] = s, s.now
        self.actors = list(self.pool.values())
        return out
