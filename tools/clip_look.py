"""A clip in the animal's real paint, on ground, with a sun: picture sheets and videos for the eye (2026-12-22, the
hunting animations). clip_check.py finds faults and its strips mark them; this one only shows how a move LOOKS. Nothing
is judged here. Posed by the same rules as the checker (tools/anim_lab.py, GeckoLib's blends as clip_check.Blend).

    python tools/clip_look.py sheet <what> --times 0,0.3,0.6 [--views hero,side] [--out x.png] [--cell 480x360] [--plain]
    python tools/clip_look.py video <what> [--slow 4] [--views hero,side] [--out x.mp4] [--size 1280x720]

  <what>   <animal>:<clip>[+<clip>...]   clips one after another, blended as the game does; a loop plays once round, or
           <clip>*3 three times; <clip>*0.5 half of it. A clip name may leave out the file's prefix (animation.gemsbok.).
  --model gemsbok_female    another model of the animal     --speed 96   the ground's speed (px a second) under every clip
                            (else each clip's own: the plan's walks; a move's own path is always followed)
  views    hero (three quarters from the front), side, other (the far side), front, back, rear (three quarters from
           behind), above, low (a hunter's eye in the grass)
  --plain  no labels      --black  black shapes on white

Needs Edge or Chrome (as tools/viewer_shot.py) and, for a video, ffmpeg.
"""
import base64
import json
import os
import subprocess
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import anim_lab as lab  # noqa: E402
import clip_check as cc  # noqa: E402
import model_parts  # noqa: E402
import viewer_shot  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
BLEND = 0.2
REST = ((0, 0, 0), (0, 0, 0), (1, 1, 1))

PAGE = r"""<!DOCTYPE html><meta charset="utf-8"><style>body{margin:0;background:#000}canvas{display:block}</style>
<canvas id="out"></canvas><script>%THREE%</script><script>
const D = %DATA%;
const FACES = ['east','west','up','down','south','north'];
function box(c, tw, th) {
  const g = new THREE.BoxGeometry(...c.size.map(v => Math.max(v, 0.02))), uv = g.attributes.uv;
  FACES.forEach((f, i) => { const face = c.uv[f]; if (!face) return;
    const [u0, v0] = face.uv, [w, h] = face.uv_size;
    for (let j = i * 4; j < i * 4 + 4; j++) uv.setXY(j, (u0 + uv.getX(j) * w) / tw, 1 - (v0 + (1 - uv.getY(j)) * h) / th); });
  return g;
}
const rad = v => v * Math.PI / 180, turn = (o, r) => o.rotation.set(rad(-r[0]), rad(r[1]), rad(-r[2]), 'ZYX');
const gl = document.createElement('canvas');
const R = new THREE.WebGLRenderer({canvas: gl, antialias: true, preserveDrawingBuffer: true});
R.shadowMap.enabled = true; R.shadowMap.type = THREE.PCFSoftShadowMap;
const S = new THREE.Scene(), SKY = new THREE.Color(D.black ? '#ffffff' : '#bcd3df');
S.background = SKY; if (!D.black) S.fog = new THREE.Fog(SKY, 26, 60);
S.add(new THREE.HemisphereLight('#fff6e2', '#8a7650', 0.78));
const sun = new THREE.DirectionalLight('#fff1cf', 0.72); sun.castShadow = true; sun.shadow.mapSize.set(2048, 2048);
sun.shadow.bias = -0.0006; Object.assign(sun.shadow.camera, {left: -6, right: 6, top: 6, bottom: -6, near: 0.5, far: 40});
S.add(sun); S.add(sun.target);
let seed = 7; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
function earth(base, spread) { const c = document.createElement('canvas'); c.width = c.height = 128; const x = c.getContext('2d');
  for (let j = 0; j < 128; j++) for (let i = 0; i < 128; i++) { const k = 1 + (rnd() - 0.5) * spread, d = (i >> 4) + (j >> 4) & 1 ? 0.965 : 1;
    x.fillStyle = `rgb(${base.map(v => Math.round(v * k * d)).join()})`; x.fillRect(i, j, 1, 1); }
  const t = new THREE.CanvasTexture(c); t.magFilter = THREE.NearestFilter; t.wrapS = t.wrapT = THREE.RepeatWrapping; return t; }
if (!D.black) {
  const top = earth([150, 138, 98], 0.16), side = earth([139, 103, 70], 0.22);
  const slab = (x0, x1, y0, y1, z0, z1) => { const g = new THREE.BoxGeometry(x1 - x0, y1 - y0, z1 - z0), uv = g.attributes.uv, p = g.attributes.position;
    for (let i = 0; i < 24; i++) { const f = i >> 2, X = p.getX(i) + (x0 + x1) / 2, Y = p.getY(i) + (y0 + y1) / 2, Z = p.getZ(i) + (z0 + z1) / 2;
      uv.setXY(i, ...(f < 2 ? [Z / 8, Y / 8] : f < 4 ? [X / 8, Z / 8] : [X / 8, Y / 8])); }
    const a = new THREE.MeshLambertMaterial({map: top}), b = new THREE.MeshLambertMaterial({map: side});
    const m = new THREE.Mesh(g, [b, b, a, b, b, b]); m.position.set((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2); m.receiveShadow = true; m.castShadow = true; S.add(m); };
  if (D.step) { const [z, h] = D.step.map(v => v / 16);
    slab(-40, 40, -3, h > 0 ? 0 : 0, z, 60); slab(-40, 40, -3, h, -60, z); } else slab(-80, 80, -3, 0, -80, 80);
}
const actors = D.actors.map(a => {
  const img = new Image(); img.src = a.texture; const t = new THREE.Texture(img); t.magFilter = t.minFilter = THREE.NearestFilter;
  img.onload = () => { t.needsUpdate = true; window.loaded = (window.loaded || 0) + 1; };
  const mat = D.black ? new THREE.MeshBasicMaterial({color: '#000'}) : new THREE.MeshLambertMaterial({map: t, alphaTest: 0.5, side: THREE.DoubleSide});
  const root = new THREE.Group(), groups = {}; root.scale.set(-1 / 16, 1 / 16, 1 / 16); S.add(root);
  a.bones.forEach(b => { const g = new THREE.Group(); g.matrixAutoUpdate = false; groups[b.name] = g; root.add(g);
    (b.cubes || []).forEach(c => { const m = new THREE.Mesh(box(c, a.w, a.h), mat); m.castShadow = m.receiveShadow = true;
      const mid = [0, 1, 2].map(i => c.origin[i] + c.size[i] / 2);
      if (c.rotation) { const h = new THREE.Group(), p = c.pivot || [0, 0, 0]; h.position.set(...p); turn(h, c.rotation);
        m.position.set(...mid.map((v, i) => v - p[i])); h.add(m); g.add(h); } else { m.position.set(...mid); g.add(m); } }); });
  return {a, groups};
});
const VIEWS = {hero: [-38, 14], side: [-90, 5], other: [90, 5], front: [0, 8], back: [180, 12], rear: [-140, 16], above: [-90, 62], low: [-52, -1]};
const cam = new THREE.PerspectiveCamera(26, 1, 0.05, 200);
const out = document.getElementById('out'), ctx = out.getContext('2d');
// draws moment i seen from a view into a cell of the picture
function draw(i, view, x, y, w, h, label) {
  const f = D.frames[i];
  actors.forEach((k, n) => { const names = k.a.bones; f.m[n].forEach((m, j) => { const g = k.groups[names[j].name];
    g.matrix.set(m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11], 0, 0, 0, 1); g.matrixWorldNeedsUpdate = true; }); });
  const [yaw, pitch] = VIEWS[view], fit = D.fit, at = new THREE.Vector3(fit.x + f.at[0], fit.y, fit.z + f.at[1]);
  const half = Math.tan(rad(13)), far = Math.max(fit.h / 2 / half, fit.r / (half * w / h)) * 1.0 + fit.r * 0.3;
  const a = rad(yaw), p = rad(pitch);
  cam.aspect = w / h; cam.position.set(at.x + Math.sin(a) * Math.cos(p) * far, Math.max(0.12, at.y + Math.sin(p) * far), at.z - Math.cos(a) * Math.cos(p) * far);
  cam.lookAt(at); cam.updateProjectionMatrix();
  sun.position.set(at.x - 5, at.y + 11, at.z - 6); sun.target.position.copy(at); sun.target.updateMatrixWorld();
  if (gl.width !== w || gl.height !== h) R.setSize(w, h, false);
  R.render(S, cam); ctx.drawImage(gl, x, y, w, h);
  if (label) { ctx.font = '600 15px Segoe UI, sans-serif'; ctx.fillStyle = 'rgba(20,16,10,.62)'; const tw = ctx.measureText(label).width;
    ctx.fillRect(x, y, tw + 16, 24); ctx.fillStyle = '#fff'; ctx.fillText(label, x + 8, y + 17); }
}
function sheet(cells, w, h, kind) { out.width = w; out.height = h; ctx.fillStyle = '#fff'; ctx.fillRect(0, 0, w, h);
  cells.forEach(c => draw(...c)); return out.toDataURL(kind || 'image/png', 0.93); }
</script>"""


def full_name(animal, clip):
    if clip in animal.data:
        return clip
    hits = [k for k in animal.data if k.endswith('.' + clip)]
    if not hits:
        raise SystemExit(f'{animal.name} has no clip {clip}')
    return hits[0]


class Actor:
    """An animal and what it plays: posed(t) at any moment, over(t) how far the ground has gone under it (px, x and z)."""

    def __init__(self, animal, plays, model=None, speed=None, place=(0.0, 0.0, 0.0)):
        self.animal = cc.Animal(animal, model=model) if isinstance(animal, str) else animal
        self.place = place                                  # where it stands: x, z (px) and its heading (degrees)
        self.plays, t = [], 0.0
        for k, (name, much) in enumerate(plays):
            name = full_name(self.animal, name)
            played = cc.Played(self.animal, name)
            if k:
                t += BLEND
            long = played.length * much if played.clip.loop else min(played.length, played.length * much)
            v = speed if speed is not None else cc.ground_speed(self.animal, name, played.clip) or 0.0
            self.plays.append((t, long, played, v))
            t += long
        self.length = t
        self.scene = next((p.scene for _, _, p, _ in self.plays if p.scene.step), None)

    def base(self, k):
        """How far the ground has gone when play k starts."""
        z = 0.0
        for (t0, long, p, v), (t1, _, _, w) in zip(self.plays[:k], self.plays[1:k + 1]):
            z -= v * long - (p.clip.travel(long)[1] if p.clip.path else 0.0) + (v + w) / 2 * (t1 - t0 - long)
        return z

    def pose(self, t):
        k = max(i for i, p in enumerate(self.plays) if p[0] <= t + 1e-9 or i == 0)
        t0, long, played, v = self.plays[k]
        if t <= t0 + long or k == len(self.plays) - 1:
            u = min(t - t0, long)
            pose = played.clip.pose(u if u < played.length or not played.clip.loop else u % played.length)
            if played.clip.path:
                pose = self.unpathed(played, pose, u)
                return pose, self.base(k) - v * u + played.clip.travel(u)[1], played.clip.travel(u)[0]
            return pose, self.base(k) - v * u, 0.0
        _, _, nxt, w = self.plays[k + 1]
        f = min(1.0, (t - t0 - long) / BLEND)
        a, b = played.clip.pose(long if not played.clip.loop else long % played.length), nxt.clip.pose(0.0)
        if played.clip.path:
            a = self.unpathed(played, a, long)
        if nxt.clip.path:
            b = self.unpathed(nxt, b, 0.0)
        out = {}
        for n in set(a) | set(b):
            out[n] = tuple(tuple(x + (y - x) * f for x, y in zip(p, q)) for p, q in zip(a.get(n, REST), b.get(n, REST)))
        end = played.clip.travel(long) if played.clip.path else (0.0, 0.0)
        s = f * BLEND
        return out, self.base(k) - v * long + end[1] - (v * s + (w - v) * s * s / 2 / BLEND), end[0]

    @staticmethod
    def unpathed(played, pose, u):
        dy, dz = played.clip.travel(u)
        root = played.clip.path[0]
        r, p, s = pose[root]
        return dict(pose, **{root: (r, (p[0], p[1] - dy, p[2] - dz), s)})

    def matrices(self, t):
        pose, along, up = self.pose(min(t, self.length))
        m = self.animal.model
        import math
        x0, z0, yaw = self.place
        c, s = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
        xf, out, k = m.transforms(pose), [], self.animal.size

        def put(p):
            x, y, z = p[0] * k, p[1] * k + up, p[2] * k + along
            return (x0 + x * c - z * s, y, z0 + x * s + z * c)

        for b in m.bones:
            o = put(m.world(b['name'], (0, 0, 0), pose, xf))
            axes = [put(m.world(b['name'], e, pose, xf)) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))]
            row = []
            for i in range(3):
                row += [round(a[i] - o[i], 5) for a in axes] + [round(o[i], 4)]
            out.append(row)
        return out, (x0 - along * s, z0 + along * c), up

    def data(self):
        m = self.animal.model
        name = m.name
        geo = json.load(open(lab.model_file(name, 'geo', 'entity', f'{name}.geo.json'), encoding='utf-8'))['minecraft:geometry'][0]
        path = Path(lab.model_file(name, 'textures', 'entity', f'{name}.png'))
        if not path.exists():
            path = next(iter(path.parent.glob(f'*/{name}.png')))
        by = {b['name']: b for b in model_parts.game_faces(geo['bones'])}     # turned back, as the viewers draw them
        names = self.animal.model.plan.to_bone if self.animal.model.plan else {}
        bones = [{'name': b['name'], 'cubes': by[names.get(b['name'], b['name'])].get('cubes', [])} for b in m.bones]
        return {'bones': bones, 'w': geo['description']['texture_width'], 'h': geo['description']['texture_height'],
                'texture': 'data:image/png;base64,' + base64.b64encode(path.read_bytes()).decode()}


class Still(Actor):
    """Poses that are in no file yet ({bone: {'rotation', 'position'}}, a clip's own form), one a whole second: for
    trying key poses out. board() draws them."""

    def __init__(self, animal, poses, model=None, place=(0.0, 0.0, 0.0), along=None):
        self.animal = cc.Animal(animal, model=model) if isinstance(animal, str) else animal
        self.place, self.scene, self.length = place, None, max(0.0, len(poses) - 1.0)
        self.along = along or [0.0] * len(poses)            # how far it has come (px, - is forward), if that is to show
        self.poses = [{b: (tuple(c.get('rotation', (0, 0, 0))), tuple(c.get('position', (0, 0, 0))), tuple(c.get('scale', (1, 1, 1))))
                       for b, c in p.items()} for p in poses]

    def pose(self, t):
        return self.poses[round(t)], self.along[round(t)], 0.0


def board(out, animal, poses, labels=None, model=None, views=('side', 'hero'), black=False, cell=(420, 340), cols=None):
    """A picture of key poses side by side, a row a view."""
    return sheet([Still(animal, poses, model)], list(range(len(poses))), views, out, cell, cols, not labels, black, labels)


class Look:
    """The page open in a browser with these actors posed at these moments."""

    def __init__(self, actors, times, black=False, size=(1280, 720), follow=0):
        frames, lo, hi = [], [9e9] * 3, [-9e9] * 3
        for t in times:
            got = [a.matrices(t) for a in actors]
            at = got[follow][1]
            frames.append({'m': [g[0] for g in got], 'at': [-at[0] / 16, at[1] / 16]})
        step = max(1, len(times) // 24)
        for i in range(0, len(times), step):
            for a, rows in zip(actors, frames[i]['m']):
                index = {b['name']: r for b, r in zip(a.animal.model.bones, rows)}
                for bone, corners, _ in a.animal.model.cubes:
                    r = index[bone]
                    for p in (corners[0], corners[7]):
                        q = [r[4 * j] * p[0] + r[4 * j + 1] * p[1] + r[4 * j + 2] * p[2] + r[4 * j + 3] for j in range(3)]
                        q = [-q[0] / 16 - frames[i]['at'][0], q[1] / 16, q[2] / 16 - frames[i]['at'][1]]
                        lo, hi = [min(a_, b_) for a_, b_ in zip(lo, q)], [max(a_, b_) for a_, b_ in zip(hi, q)]
        low = min(0.0, lo[1])
        fit = {'x': (lo[0] + hi[0]) / 2, 'y': (low + hi[1]) / 2, 'z': (lo[2] + hi[2]) / 2, 'h': hi[1] - low + 0.3,
               'r': max(hi[2] - lo[2], hi[0] - lo[0]) / 2 + 0.15}
        scene = next((a.scene for a in actors if a.scene), None)
        data = {'actors': [a.data() for a in actors], 'frames': frames, 'fit': fit, 'black': black,
                'step': list(scene.step) if scene and scene.step else None}
        self.work = tempfile.TemporaryDirectory(ignore_cleanup_errors=True)
        page = Path(self.work.name) / 'look.html'
        three = (ROOT / 'tools/vendor/three.min.js').read_text(encoding='utf-8')
        page.write_text(PAGE.replace('%THREE%', three).replace('%DATA%', json.dumps(data)), encoding='utf-8')
        self.browser = viewer_shot.Browser(os.path.join(self.work.name, 'profile'), '%d,%d' % size, gpu=True)
        self.browser.call('Page.navigate', url=page.resolve().as_uri())
        import time
        for _ in range(200):
            if self.browser.evaluate(f'(window.loaded || 0) >= {len(actors)}'):
                break
            time.sleep(0.05)
        else:
            raise SystemExit('the picture page did not load')

    def picture(self, cells, w, h, kind='image/png'):
        return base64.b64decode(self.browser.evaluate(f'sheet({json.dumps(cells)},{w},{h},"{kind}")').split(',', 1)[1])

    def close(self):
        self.browser.close()
        self.work.cleanup()


def sheet(actors, times, views=('hero',), out='look.png', cell=(480, 360), cols=None, plain=False, black=False, labels=None):
    look = Look(actors, times, black)
    try:
        cols = cols or min(len(times), 4 if len(views) == 1 else len(times))
        cells, rows = [], (len(times) + cols - 1) // cols
        for v, view in enumerate(views):
            for i, t in enumerate(times):
                words = '' if plain else (labels[i] if labels else f'{t:.2f} s')
                cells.append([i, view, (i % cols) * cell[0], (v * rows + i // cols) * cell[1], *cell, words])
        Path(out).parent.mkdir(parents=True, exist_ok=True)
        Path(out).write_bytes(look.picture(cells, cols * cell[0], rows * len(views) * cell[1]))
    finally:
        look.close()
    return out


def video(actors, views=('hero', 'side'), out='look.mp4', size=(1280, 720), slow=4.0, name=''):
    """The move at the game's speed, then slowed: the first view large, the others beside it."""
    length = max(a.length for a in actors)
    fps, times = 60, []
    for rate in ([1.0, slow] if slow > 1 else [1.0]):
        times += [(min(length, k / fps / rate), rate) for k in range(int(length * rate * fps) + 1 + int(0.35 * fps))]
    look = Look(actors, [t for t, _ in times])
    w, h = size
    main = w if len(views) == 1 else int(w * 0.64) // 2 * 2
    Path(out).parent.mkdir(parents=True, exist_ok=True)
    pipe = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-framerate', str(fps), '-c:v', 'mjpeg', '-i', '-',
                             '-c:v', 'libx264', '-crf', '19', '-preset', 'veryfast', '-pix_fmt', 'yuv420p', str(out)], stdin=subprocess.PIPE)
    try:
        for i, (t, rate) in enumerate(times):
            words = (name + '   ' if name else '') + ('normal speed' if rate == 1 else f'{rate:g} times slower') + f'   {t:.2f} s'
            cells = [[i, views[0], 0, 0, main, h, words]]
            for k, v in enumerate(views[1:]):
                each = h // (len(views) - 1)
                cells.append([i, v, main, k * each, w - main, each, ''])
            pipe.stdin.write(look.picture(cells, w, h, 'image/jpeg'))
    finally:
        pipe.stdin.close()
        look.close()
    if pipe.wait():
        raise SystemExit('ffmpeg could not make the video')
    return out


def actor_of(words, model=None, speed=None):
    animal, plays = words.split(':', 1)
    out = []
    for p in plays.split('+'):
        name, _, much = p.partition('*')
        out.append((name, float(much) if much else 1.0))
    return Actor(animal, out, model, speed)


def main(argv):
    if len(argv) < 2 or argv[0] not in ('sheet', 'video'):
        print(__doc__)
        return 1
    opt, i = {}, 2
    while i < len(argv):
        if argv[i] in ('--plain', '--black'):
            opt[argv[i][2:]] = True
            i += 1
        else:
            opt[argv[i][2:]] = argv[i + 1]
            i += 2
    who = actor_of(argv[1], opt.get('model'), float(opt['speed']) if 'speed' in opt else None)
    pair = lambda s: tuple(int(v) for v in s.split('x'))  # noqa: E731
    if argv[0] == 'sheet':
        times = [float(v) for v in opt['times'].split(',')] if 'times' in opt else [who.length * k / 7 for k in range(8)]
        print(sheet([who], times, opt.get('views', 'hero').split(','), opt.get('out', 'look.png'), pair(opt.get('cell', '480x360')),
                    int(opt['cols']) if 'cols' in opt else None, opt.get('plain', False), opt.get('black', False)))
    else:
        print(video([who], opt.get('views', 'hero,side').split(','), opt.get('out', 'look.mp4'), pair(opt.get('size', '1280x720')),
                    float(opt.get('slow', 4)), opt.get('name', '')))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
