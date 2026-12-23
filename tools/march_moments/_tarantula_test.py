import _tarantula as T


class act:
    def __init__(self):
        self.s = T.Spider()
        self.a = [T.Bug('small', 'a'), T.Bug('medium', 'b'), T.Bug('soldier', 'c'), T.Bug('small', 'd')]
        self.w = T.Walker(self.a[0], T.way([(-1, .5), (-.4, .55), (.3, .5)], 0, 5), 0, 6)
        self.actors = [self.s, *self.a]

    def pose_at(self, t):
        up = T.ease(t, 0, 1)
        p = self.s.pose(h=170, clip=('threat_hold', t)) if t > 3 else self.s.pose(h=170, pitch=10 * up, up=up, feet={'l1': self.s.reach('l1', 12, 18, h=170, up=10 * up)})
        self.s.set(p)
        q, al, out = self.s.on_leg('r1', 'tarsus', .3, 90)
        q2, al2, out2 = self.s.on_leg('l2', 'tibia', .5, 0)
        return {'spider': p, 'a': self.w.pose(t), 'b': self.a[1].bite(q, T.unit((-q[0] + .1, 0, -.4)), jaws=10), 'c': self.a[2].stand((.8, 0, .3), T.ahead(-60), jaws=30),
                'd': self.a[3].stand(q2, T.mul(al2, -1), out2)}
