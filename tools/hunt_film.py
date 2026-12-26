"""Films and stills of several animals on one stage in their real coats, no game (2026-12-22, the hunting animations).

clip_check.py --video draws a film to be checked (one colour, foot marks); this draws one to be looked at: the game's own
model and texture files, mirrored left for right as GeckoLib draws them, on plain ground with shadows, for the user and
for a critic who judges pictures. A tool for makers, called from Python:

    import hunt_film as hf
    a = hf.Actor('spotted_hyena', lambda t: boxes)            # boxes: clip_check's posed boxes [(bone, 8 corners, colours)],
                                                              # on the stage (px, +x stage left, forward -z), at t seconds
    a = hf.of_clip('spotted_hyena', 'sprint', path)           # a clip of the game's files; path(t) -> (x, z, yaw)
    hf.duet('spotted_hyena', 'feed_tug', out)                 # a duet of a body plan, filmed
    hf.film([a, b], seconds, 'x.mp4', cams=('side', 'three'), slow=3, follow=False)
    hf.stills([a, b], [0, .2, .4], 'x.png', cams=('side', 'three'), black=False)

look: a texture by name (textures/entity/<look>.png; default the model's). Cameras: side, side2 (its other side), three, three2, front,
back, top. The film plays at the game's speed (60 pictures a second), then `slow` times slower (30 a second).
"""
import base64
import json
import math
import struct
import subprocess
import tempfile
from pathlib import Path

import anim_lab as lab
import clip_check as cc
import model_parts as mp
import motion_kit as mk
import viewer_shot

ROOT = Path(__file__).resolve().parent.parent
CAMS = {'side': (1, 0.12, 0), 'side2': (-1, 0.12, 0), 'three': (0.8, 0.45, -0.75), 'three2': (-0.8, 0.45, -0.75),
        'front': (0, 0.15, -1), 'back': (0.25, 0.3, 1), 'back2': (-0.6, 0.4, 0.8), 'top': (0.001, 1, 0.02)}


class Actor:
    def __init__(self, model, boxes_at, look=None):
        self.model, self.boxes_at, self.look = model, boxes_at, look or model


def of_clip(animal, clip, path=lambda t: (0.0, 0.0, 0.0), look=None, size=1.0, start=0.0):
    a = cc.Animal(animal)
    pl = cc.Played(a, clip)
    loop = a.data[clip].get('loop') is True

    def boxes_at(t):
        t += start
        x, z, yaw = path(t - start)
        at = t % pl.length if loop else min(t, pl.length)
        return on_stage(a.model.posed(pl.pose(at)), x, z, yaw, size)
    return Actor(a.model_name, boxes_at, look)


class Soft(Actor):
    """An actor whose back bends at soft joints instead of hinging (tools/soft_joints.py, the rule the game draws by): joints {bone: blend px}, ride
    {bone: the back's bone it hangs on} for a mane or a crest, which bends with the back under it. Give it the plain actor."""

    def __init__(self, actor, joints, ride=None):
        import soft_joints as sj
        super().__init__(actor.model, self._boxes, actor.look)
        self.plain, self.ride = actor.boxes_at, ride or {}
        g = json.load(open(lab.model_file(actor.model, 'geo', 'entity', f'{actor.model}.geo.json'), encoding='utf-8'))['minecraft:geometry'][0]
        self.bones = g['bones']
        self.soft = sj.SoftBody(self.bones, joints)
        self.rest, self.cuts = [], []                      # each box's rest corners; its slices: None, or [[(rest point, weights)] x 8]
        for b in self.bones:
            for c in b.get('cubes', []):
                o, s = c['origin'], c['size']
                at = lambda u, c=c, o=o, s=s: mp.world_point(c, *[o[i] + s[i] * u[i] for i in range(3)])
                self.rest.append([at([k >> 2 & 1, k >> 1 & 1, k & 1]) for k in range(8)])
                self.cuts.append(self._cut(b['name'], at, s[2]))

    def _cut(self, bone, at, long):
        host = self.ride.get(bone)
        if not host and bone not in self.soft.soft:
            return None
        if host:                                           # a tuft keeps its shape: all of it goes as the spot it is rooted in
            w = self.soft.riding(host, at([.5, 0, .5]))
            return [[(at([k >> 2 & 1, k >> 1 & 1, k & 1]), w) for k in range(8)]]
        n = max(1, math.ceil(long / 0.4))
        w = lambda p: self.soft.weights(bone, p)
        rows = [[(p, w(p)) for p in (at([k >> 2 & 1, k >> 1 & 1, (i + (k & 1)) / n]) for k in range(8))] for i in range(n)]
        return None if all(len(q) == 1 and q[0][0] == bone for r in rows for _, q in r) else rows

    def _boxes(self, t):
        posed, out, frames = self.plain(t), [], {}
        for (b, cs, _), rest in zip(posed, self.rest):     # each bone's way from the model at rest to the stage
            if b not in frames:
                r = [[rest[k][i] - rest[0][i] for k in (4, 2, 1)] for i in range(3)]
                q = [[cs[k][i] - cs[0][i] for k in (4, 2, 1)] for i in range(3)]
                m = _mul(q, _inv(r))
                frames[b] = m, [cs[0][i] - sum(m[i][j] * rest[0][j] for j in range(3)) for i in range(3)]
        joints = {j.child: _Bend(frames[j.parent], frames[j.child], j.pivot) for j in self.soft.joints}
        for (b, cs, col), cut in zip(posed, self.cuts):
            if cut is None:
                out.append((b, cs, col))
                continue
            host = self.ride.get(b)
            own = _back(frames[host], frames[b]) if host else None
            for row in cut:
                pts = []
                for p, w in row:
                    p = _go(own, p) if own else p
                    pts.append(_go(frames[w[0][0]], p) if len(w) == 1 else _go(frames[w[1][0]], joints[w[0][0]].at(p, w[0][1])))
                out.append((b, pts, col))
        return out

    def shape(self):
        whole = _shape(self.model, self.look)
        cubes = []
        for faces, cut in zip(whole['cubes'], self.cuts):
            if cut is None:
                cubes.append(faces)
                continue
            n = len(cut)
            for i in range(n):
                part = []
                for f in faces:
                    ends = {q[0] & 1 for q in f}           # (the corner's lowest bit: low or high along the slices)
                    if len(ends) == 1:
                        if (i == 0 and ends == {0}) or (i == n - 1 and ends == {1}):
                            part.append(f)
                        continue
                    lo = {q[0] & 6: q for q in f if not q[0] & 1}
                    hi = {q[0] & 6: q for q in f if q[0] & 1}
                    part.append([[q[0]] + [lo[q[0] & 6][m] + (hi[q[0] & 6][m] - lo[q[0] & 6][m]) * (i + (q[0] & 1)) / n for m in (1, 2)] for q in f])
                cubes.append(part)
        return {'cubes': cubes, 'tex': whole['tex']}


class _Bend:
    """A joint's own turn and shift, taken part way: the child against the parent, both from the model at rest."""

    def __init__(self, parent, child, pivot):
        m, t = _back(parent, child)
        self.pivot = pivot
        self.shift = [v - p for v, p in zip(_go((m, t), pivot), pivot)]
        self.grow = [math.sqrt(sum(m[i][j] ** 2 for i in range(3))) for j in range(3)]
        r = [[m[i][j] / self.grow[j] for j in range(3)] for i in range(3)]
        self.angle = math.acos(max(-1.0, min(1.0, (r[0][0] + r[1][1] + r[2][2] - 1) / 2)))
        ax = [r[2][1] - r[1][2], r[0][2] - r[2][0], r[1][0] - r[0][1]]
        n = math.sqrt(sum(x * x for x in ax))
        self.axis = [x / n for x in ax] if n > 1e-9 else None

    def at(self, p, w):
        v = [(p[i] - self.pivot[i]) * (1 + w * (self.grow[i] - 1)) for i in range(3)]
        if self.axis:
            a, x = self.axis, w * self.angle
            c, s, k = math.cos(x), math.sin(x), sum(a[i] * v[i] for i in range(3))
            cr = [a[1] * v[2] - a[2] * v[1], a[2] * v[0] - a[0] * v[2], a[0] * v[1] - a[1] * v[0]]
            v = [v[i] * c + cr[i] * s + a[i] * k * (1 - c) for i in range(3)]
        return [self.pivot[i] + w * self.shift[i] + v[i] for i in range(3)]


def _mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def _inv(m):
    (a, b, c), (d, e, f), (g, h, i) = m
    k = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)
    return [[(e * i - f * h) / k, (c * h - b * i) / k, (b * f - c * e) / k], [(f * g - d * i) / k, (a * i - c * g) / k, (c * d - a * f) / k],
            [(d * h - e * g) / k, (b * g - a * h) / k, (a * e - b * d) / k]]


def _go(frame, p):
    m, t = frame
    return [sum(m[i][j] * p[j] for j in range(3)) + t[i] for i in range(3)]


def _back(a, b):
    """b's way seen from a: a undone after b."""
    inv = _inv(a[0])
    return _mul(inv, b[0]), [sum(inv[i][j] * (b[1][j] - a[1][j]) for j in range(3)) for i in range(3)]


class Prop(Actor):
    """Plain coloured boxes beside the animals (a stick, a tuft of grass): corners_at(t) -> [eight corners of a box, ...], the corner k at the low or
    high x, y, z by its bits 4, 2, 1; colour (r, g, b), its faces shaded a little by place."""

    def __init__(self, corners_at, colour, size=1.0):
        self.corners_at, self.colour, self.size = corners_at, colour, size
        self.count = len(corners_at(0.0))

    def boxes_at(self, t):
        return on_stage([('prop', cs, None) for cs in self.corners_at(t)], 0.0, 0.0, 0.0, self.size)

    def shape(self):
        import io
        from PIL import Image
        im = Image.new('RGB', (4, 4))
        for x in range(4):
            for y in range(4):
                k = (1.0, .86, .94, .8)[(x + 2 * y) % 4]
                im.putpixel((x, y), tuple(round(c * k) for c in self.colour))
        f = io.BytesIO()
        im.save(f, 'PNG')
        quads = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
        faces = [[[k, u, v] for k, (u, v) in zip(q, ((0, 0), (1, 0), (1, 1), (0, 1)))] for q in quads]
        return {'cubes': [faces] * self.count, 'tex': 'data:image/png;base64,' + base64.b64encode(f.getvalue()).decode()}


def on_stage(boxes, x, z, yaw, size=1.0):
    return [(b, [mk.stage_to_world((x, z), yaw, p, size) for p in cs], c) for b, cs, c in boxes]


def _shape(model, look):
    """Each box's six faces as (corner numbers of the lab's box, the texture places), and the texture."""
    g = json.load(open(lab.model_file(model, 'geo', 'entity', f'{model}.geo.json'), encoding='utf-8'))['minecraft:geometry'][0]
    tw, th = g['description']['texture_width'], g['description']['texture_height']
    out = []
    for b in mp.game_faces(g['bones']):                    # (turned once more: back to the paint as the maker laid it)
        for c in b.get('cubes', []):
            o, s = c['origin'], c['size']
            faces = []
            for f, uv in (c['uv'] if isinstance(c.get('uv'), dict) else {}).items():
                (x, y), (w, h) = uv['uv'], uv.get('uv_size', [1, 1])
                quad = []
                for u, v in ((0, 0), (1, 0), (1, 1), (0, 1)):
                    p = mp.face_point(c, f, u, v)
                    k = sum((1 << (2 - i)) for i in range(3) if s[i] and abs(p[i] - o[i] - s[i]) < 1e-6)
                    quad.append([k, (x + w * u) / tw, (y + h * v) / th])
                faces.append(quad)
            out.append(faces)
    tex = lab.model_file(look, 'textures', 'entity', f'{look}.png')
    return {'cubes': out, 'tex': 'data:image/png;base64,' + base64.b64encode(open(tex, 'rb').read()).decode()}


PAGE = """<!doctype html><body style="margin:0;background:#000"><script>%(three)s</script><script>
const D=%(data)s,W=%(w)d,H=%(h)d;
const R=new THREE.WebGLRenderer({antialias:true,preserveDrawingBuffer:true});R.setSize(W,H);R.shadowMap.enabled=true;
R.shadowMap.type=THREE.PCFSoftShadowMap;document.body.appendChild(R.domElement);
const S=new THREE.Scene();S.background=new THREE.Color(D.black?'#f4f1ea':'#a9c4d6');
if(!D.black)S.fog=new THREE.Fog('#a9c4d6',220,700);
S.add(new THREE.AmbientLight('#ffffff',D.black?1:.62));const sun=new THREE.DirectionalLight('#fff4dd',.62);
sun.castShadow=true;sun.shadow.mapSize.set(2048,2048);const sc=sun.shadow.camera;sc.left=sc.bottom=-70;sc.right=sc.top=70;sc.far=400;
sun.shadow.bias=-.0015;S.add(sun);S.add(sun.target);
const gc=document.createElement('canvas');gc.width=gc.height=256;{const x=gc.getContext('2d');let s=7;const r=()=>(s=(s*16807)%%2147483647)/2147483647;
for(let i=0;i<16;i++)for(let j=0;j<16;j++){const k=r(),b=(Math.floor(i/8)+Math.floor(j/8))%%2?.965:1;x.fillStyle=`rgb(${(196+k*22)*b|0},${(170+k*18)*b|0},${(104+k*16)*b|0})`;x.fillRect(i*16,j*16,16,16)}}
const gt=new THREE.CanvasTexture(gc);gt.wrapS=gt.wrapT=THREE.RepeatWrapping;gt.repeat.set(60,60);gt.magFilter=THREE.NearestFilter;gt.anisotropy=8;
const G=new THREE.Mesh(new THREE.PlaneGeometry(1920,1920),D.black?new THREE.MeshBasicMaterial({color:'#e3ddd0'}):new THREE.MeshLambertMaterial({map:gt}));
G.rotation.x=-Math.PI/2;G.receiveShadow=!D.black;S.add(G);
const A=D.actors.map(a=>{const im=new Image();const t=new THREE.Texture(im);im.onload=()=>{t.needsUpdate=true;window.n=(window.n||0)+1};im.src=a.tex;
t.magFilter=t.minFilter=THREE.NearestFilter;t.generateMipmaps=false;const uv=[],ix=[];a.cubes.forEach((fs,c)=>fs.forEach(q=>[0,1,2,0,2,3].forEach(i=>{ix.push(c*8+q[i][0]);uv.push(q[i][1],1-q[i][2])})));
const g=new THREE.BufferGeometry(),P=new Float32Array(ix.length*3);g.setAttribute('position',new THREE.BufferAttribute(P,3));g.setAttribute('uv',new THREE.Float32BufferAttribute(uv,2));
const m=new THREE.Mesh(g,D.black?new THREE.MeshBasicMaterial({color:'#0c0c0c',side:2}):new THREE.MeshLambertMaterial({map:t,side:2,alphaTest:.5}));m.castShadow=m.receiveShadow=!D.black;m.frustumCulled=false;S.add(m);
const raw=Uint8Array.from(atob(a.at),c=>c.charCodeAt(0));return{g,P,ix,v:new Float32Array(raw.buffer),n:a.cubes.length*24}});
const C=new THREE.PerspectiveCamera(D.fov,W/H,1,2000);
function pose(f){A.forEach(a=>{const o=f*a.n;for(let i=0;i<a.ix.length;i++){const k=o+a.ix[i]*3;a.P[i*3]=-a.v[k];a.P[i*3+1]=a.v[k+1];a.P[i*3+2]=a.v[k+2]}a.g.attributes.position.needsUpdate=true;a.g.computeVertexNormals()})}
function shot(f,cam,r){const t=D.at[f];pose(f);const T=new THREE.Vector3(-t[0],t[1],t[2]),d=new THREE.Vector3(...cam).normalize();
C.position.copy(T).addScaledVector(d,r/Math.tan(D.fov*Math.PI/360));C.lookAt(T);sun.position.set(T.x+55,110,T.z-70);sun.target.position.set(T.x,0,T.z);
R.render(S,C);return R.domElement.toDataURL('image/jpeg',.93)}
</script>"""


def _page(actors, times, w, h, black, follow, fov):
    every, packed = [], []
    for a in actors:
        rows = [a.boxes_at(t) for t in times]
        every.append([[p for _, cs, _ in bx for p in cs] for bx in rows])
        packed.append(base64.b64encode(b''.join(struct.pack(f'<{3 * len(ps)}f', *[v for p in ps for v in p])
                                                for ps in every[-1])).decode())
    mid = []
    for k in range(len(times)):
        ps = [p for rows in every for p in rows[k]]
        mid.append([(min(p[i] for p in ps) + max(p[i] for p in ps)) / 2 for i in range(3)])
    if follow:                                             # (the camera glides: the middle's own straight way)
        a, b = mid[0], mid[-1]
        n = max(1, len(mid) - 1)
        T = (times[-1] - times[0]) or 1.0
        at = [[a[i] + (b[i] - a[i]) * (times[k] - times[0]) / T for i in range(3)] for k in range(len(mid))]
    else:
        ps = [p for rows in every for r in rows for p in r]
        c = [(min(p[i] for p in ps) + max(p[i] for p in ps)) / 2 for i in range(3)]
        at = [c] * len(mid)
    data = {'black': black, 'fov': fov, 'at': at,
            'actors': [{**(a.shape() if isinstance(a, (Prop, Soft)) else _shape(a.model, a.look)), 'at': p} for a, p in zip(actors, packed)]}
    seen = [[max(abs(p[i] - at[k][i]) for rows in every for p in rows[k]) for i in range(3)] for k in range(len(times))]
    return (PAGE % {'three': (ROOT / 'tools/vendor/three.min.js').read_text(encoding='utf-8'), 'data': json.dumps(data), 'w': w, 'h': h},
            [max(s[i] for s in seen) for i in range(3)])


def _zoom(half, cam, aspect):
    """The half height the camera must see to take in a box of these half sizes from this direction."""
    d = lab.normalize(cam)
    right = lab.normalize(lab.cross((0, 1, 0), d))
    up = lab.cross(d, right)
    wide = sum(abs(right[i]) * half[i] for i in range(3))
    high = sum(abs(up[i]) * half[i] for i in range(3))
    return max(high, wide / aspect) * 1.08 + 0.12 * sum(abs(d[i]) * half[i] for i in range(3))


def _shots(actors, times, cams, w, h, black, follow, out, zoom=1.0, fov=22):
    page, half = _page(actors, times, w, h, black, follow, fov)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as work:
        html = Path(work) / 'film.html'
        html.write_text(page, encoding='utf-8')
        b = viewer_shot.Browser(str(Path(work) / 'profile'), f'{w},{h}', gpu=True)
        try:
            b.call('Page.navigate', url=html.as_uri())
            import time
            for _ in range(200):
                try:
                    if b.evaluate(f'(window.n||0)>={len(actors)}'):
                        break
                except RuntimeError:
                    pass
                time.sleep(0.05)
            else:
                raise SystemExit('the film page did not load')
            for k in range(len(times)):
                for cam in cams:
                    d = CAMS[cam] if isinstance(cam, str) else cam
                    data = b.evaluate(f'shot({k},{json.dumps(d)},{_zoom(half, d, w / h) / zoom:.3f})')
                    out(k, cam, base64.b64decode(data.split(',', 1)[1]))
        finally:
            b.close()


def stills(actors, times, path, cams=('side', 'three'), black=False, cols=None, w=480, h=340, label=True, follow=False, zoom=1.0):
    import io
    from PIL import Image, ImageDraw
    cols = cols or min(len(times), 4)
    rows = (len(times) + cols - 1) // cols
    sheet = Image.new('RGB', (w * cols, h * rows * len(cams)))

    def out(k, cam, jpg):
        im = Image.open(io.BytesIO(jpg)).convert('RGB')
        if label and not black:
            d = ImageDraw.Draw(im)
            d.text((9, 7), f'{times[k]:.2f} s', fill=(20, 20, 20), font_size=17)
        sheet.paste(im, (w * (k % cols), h * (k // cols + rows * list(cams).index(cam))))
    _shots(actors, times, cams, w, h, black, follow, out, zoom)
    d = ImageDraw.Draw(sheet)
    for x in range(1, cols):
        d.line([(w * x, 0), (w * x, sheet.height)], fill=(250, 250, 250), width=2)
    for y in range(1, rows * len(cams)):
        d.line([(0, h * y), (sheet.width, h * y)], fill=(250, 250, 250), width=2)
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path)
    print('wrote', path)
    return path


def film(actors, seconds, path, cams=('side', 'three'), slow=3, follow=False, w=640, h=480, title='', zoom=1.0, plays=1, fps=60):
    from PIL import Image, ImageDraw
    import io
    path = Path(path).resolve()
    path.parent.mkdir(parents=True, exist_ok=True)
    real = [k / fps for k in range(round(seconds * fps))]      # (30: half the pictures to draw)
    slowed = [k / (30 * slow) for k in range(round(seconds * 30 * slow))] if slow > 1 else []
    times = sorted(set(real + slowed))
    index = {t: k for k, t in enumerate(times)}
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as work:
        parts = {}

        def out(k, cam, jpg):
            parts.setdefault(k, {})[cam] = Image.open(io.BytesIO(jpg)).convert('RGB')
            if len(parts[k]) == len(cams):
                im = Image.new('RGB', (w * len(cams), h))
                for i, c in enumerate(cams):
                    im.paste(parts[k][c], (w * i, 0))
                for name in ('real', 'slow'):
                    v = im.copy()
                    d = ImageDraw.Draw(v)
                    d.text((12, 9), f'{title}   {times[k]:.1f} s   ' + ('normal speed' if name == 'real' else f'{slow} times slower'),
                           fill=(25, 25, 25), font_size=18)
                    v.save(Path(work) / f'{name}_{k:05d}.jpg', quality=92)
                del parts[k]
        _shots(actors, times, cams, w, h, False, follow, out, zoom)
        order = [f'real_{index[t]:05d}.jpg' for _ in range(plays) for t in real for _ in range(60 // fps)]
        order += [order[-1]] * 20 + [f'slow_{index[t]:05d}.jpg' for t in slowed for _ in range(2)]
        for i, n in enumerate(order):
            (Path(work) / f'v{i:06d}.jpg').write_bytes((Path(work) / n).read_bytes())
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-framerate', '60', '-i', str(Path(work) / 'v%06d.jpg'), '-c:v', 'libx264',
                        '-crf', '20', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(path)], check=True)
    print(f'wrote {path} ({len(order) / 60:.1f} s, {path.stat().st_size // 1024} KB)')
    return path


def duet_actors(animal, name, looks=(None, None)):
    a = cc.Animal(animal)
    d = cc.Duet(a, name, a.plan_data['duets'][name])
    return d, [Actor(d.a.model_name, lambda t: d.posed('a', min(t, d.length))[0], looks[0]),
               Actor(d.b.model_name, lambda t: d.posed('b', min(t, d.length))[0], looks[1])]


def duet(animal, name, path, looks=(None, None), more=(), **kw):
    d, actors = duet_actors(animal, name, looks)
    return film([*actors, *more], d.length, path, **kw)
