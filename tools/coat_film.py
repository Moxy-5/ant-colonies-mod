"""Clips in their real coats, offline: the game's own models with their own textures, side by side on the plain, as
picture sheets and videos (2026-12-22, the cheetah's meal and its panting; docs/plans/hunt-animations.md).

clip_check.py's pictures and videos are for finding faults: flat colours, marks, foot bars. This one is for judging
looks, and for showing the user: the coat, the eyes, the open mouth, light and shadow, and a body the animal eats from.
Any animal of the savanna mod works; nothing here knows a species.

    from coat_film import Actor, Stage
    c = Actor('cheetah', size=0.9)                       # its geo and texture; at=(x, z), yaw: where it stands
    k = Actor('remains_impala_meaty', at=(0, -20), yaw=90, hidden=['piece_hide_haunch'])
    with Stage([c, k], cams=['side', 'close']) as s:
        s.sheet([{'cheetah': pose0}, {'cheetah': pose1}], 'out.png', cols=3)          # poses: {bone: {rotation, position}}
        s.film(lambda t: {'cheetah': pose_at(t)}, seconds, 'out.mp4', slow=3)

Units: sixteenths of a block (stage px), +x the stage's left, +y up, -z forward; a yaw in degrees, + to the right. A bone is placed by anim_lab.Model (GeckoLib's rules), its faces are painted by GeckoLib 4's own rule
(BakedModelFactory, GeoQuad.build; see model_parts.game_faces). black=True: plain black shapes on paper (the first actor black, the others grey).
Drawn by the browser already on the computer, with tools/viewer_shot.Browser; ffmpeg makes the mp4.
"""
import base64
import io
import json
import math
import subprocess
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw, ImageFont  # noqa: E402

import anim_lab as lab  # noqa: E402
import viewer_shot  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / 'savanna/src/main/resources/assets/antcolonies'

# each camera: where it stands and looks (stage px from the scene's middle), and its angle of view
CAMS = {
    'side':   {'from': (150, 26, 0), 'to': (0, 9, 0), 'fov': 20},
    'right':  {'from': (-150, 26, 0), 'to': (0, 9, 0), 'fov': 20},
    'three':  {'from': (88, 46, -92), 'to': (0, 8, 0), 'fov': 24},
    'back':   {'from': (84, 56, 98), 'to': (0, 8, 0), 'fov': 24},
    'front':  {'from': (18, 30, -140), 'to': (0, 9, 0), 'fov': 20},
    'above':  {'from': (0.1, 170, 0), 'to': (0, 0, 0), 'fov': 20},
}


class Actor:
    def __init__(self, name, size=1.0, at=(0.0, 0.0), yaw=0.0, lift=0.0, texture=None, hidden=(), label=None):
        self.name, self.label = name, label or name
        self.size, self.at, self.yaw, self.lift = size, at, yaw, lift
        geo = json.loads((ASSETS / f'geo/entity/{name}.geo.json').read_text(encoding='utf-8'))['minecraft:geometry'][0]
        self.bones = geo['bones']
        self.tw, self.th = geo['description']['texture_width'], geo['description']['texture_height']
        self.texture = ASSETS / f'textures/entity/{texture or name}.png'
        self.model = lab.Model(name, bones=self.bones)
        self.hidden = set(hidden)

    def data(self):
        out = []
        for b in self.bones:
            cubes = []
            for c in b.get('cubes', []):
                inf = c.get('inflate', 0)
                o, s = [v - inf for v in c['origin']], [v + 2 * inf for v in c['size']]
                cs = [[o[0] + (k >> 2 & 1) * s[0], o[1] + (k >> 1 & 1) * s[1], o[2] + (k & 1) * s[2]] for k in range(8)]
                if 'rotation' in c:
                    piv = c.get('pivot', [0, 0, 0])
                    cs = [[q + v for q, v in zip(piv, lab.turn(tuple(a - q for a, q in zip(p, piv)), c['rotation']))] for p in cs]
                uv = c.get('uv')
                if not isinstance(uv, dict):
                    uv = {f: {'uv': r[:2], 'uv_size': r[2:]} for f, r in lab.box_uv_faces(uv or [0, 0], c['size']).items()}
                cubes.append({'c': cs, 'uv': {f: [*r['uv'], *r['uv_size']] for f, r in uv.items()}})
            out.append({'name': b['name'], 'cubes': cubes})
        png = base64.b64encode(self.texture.read_bytes()).decode()
        return {'label': self.label, 'bones': out, 'tw': self.tw, 'th': self.th, 'png': 'data:image/png;base64,' + png}

    def world(self, bone, point, pose):
        """Where a point of a bone is on the stage in this pose."""
        return self.place(self.model.world(bone, tuple(point), as_lab(pose)))

    def place(self, p):
        a = math.radians(self.yaw)
        x, y, z = (v * self.size for v in p)
        return (self.at[0] + x * math.cos(a) + z * math.sin(a), y + self.lift, self.at[1] - x * math.sin(a) + z * math.cos(a))

    def matrices(self, pose, hidden=None):
        pose, hidden = as_lab(pose), self.hidden if hidden is None else set(hidden)
        xf = self.model.transforms(pose)
        out = []
        for b in self.bones:
            if hidden and any(n in hidden for n in self.model.chain(b['name'])):
                out.append(None)
                continue
            steps = self.model._steps(b['name'], xf)
            o = self.place(lab.place(steps, (0, 0, 0)))
            cols = [[q - r for q, r in zip(self.place(lab.place(steps, e)), o)] for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))]
            out.append([round(v, 5) for v in (*cols[0], *cols[1], *cols[2], *o)])
        return out


def as_lab(pose):
    """A maker's pose ({bone: {rotation, position, scale}}) as anim_lab's ({bone: (rotation, position, scale)})."""
    return {b: v if isinstance(v, tuple) else (tuple(v.get('rotation', (0, 0, 0))), tuple(v.get('position', (0, 0, 0))),
                                               tuple(v.get('scale', (1, 1, 1)))) for b, v in pose.items()}


PAGE = r"""<!doctype html><meta charset=utf-8><body style="margin:0;background:#000"><script>/*THREE*/</script><script>
const W=/*W*/0,H=/*H*/0,BLACK=/*BLACK*/false,GPX=/*GPX*/1,DATA=/*DATA*/0;
const r=new THREE.WebGLRenderer({antialias:true,preserveDrawingBuffer:true});r.setSize(W,H);r.setPixelRatio(1);
document.body.appendChild(r.domElement);r.outputEncoding=THREE.LinearEncoding;
const scene=new THREE.Scene();scene.background=new THREE.Color(BLACK?0xf6f3ec:0xbfd4dc);
const root=new THREE.Group();root.scale.x=-1;scene.add(root);
if(!BLACK){scene.fog=new THREE.Fog(0xcfd6cc,260,900);
 r.shadowMap.enabled=true;r.shadowMap.type=THREE.PCFSoftShadowMap;
 scene.add(new THREE.HemisphereLight(0xfdf6ea,0x9c8c66,GPX>1?0.9:0.66));
 const sun=new THREE.DirectionalLight(0xffefd4,0.50);sun.position.set(-90,150,-70);sun.castShadow=true;
 const s=sun.shadow.camera;s.left=-90;s.right=90;s.top=90;s.bottom=-90;s.near=10;s.far=400;sun.shadow.mapSize.set(2048,2048);sun.shadow.bias=-0.002;scene.add(sun);
 let seed=7;const rnd=()=>{seed=(seed*16807)%2147483647;return seed/2147483647};
 const cv=document.createElement('canvas');cv.width=cv.height=64;const g=cv.getContext('2d');
 for(let y=0;y<64;y++)for(let x=0;x<64;x++){const k=rnd(),e=(x%16==0||y%16==0)?-7:0;const b=k<.2?[170,156,104]:k<.55?[186,170,118]:k<.85?[197,181,129]:[178,166,108];
  g.fillStyle=`rgb(${b.map(v=>v+e).join()})`;g.fillRect(x,y,1,1);}
 const gt=new THREE.CanvasTexture(cv);gt.magFilter=THREE.NearestFilter;gt.wrapS=gt.wrapT=THREE.RepeatWrapping;gt.repeat.set(40/GPX,40/GPX);gt.anisotropy=GPX>1?1:8;
 const gr=new THREE.Mesh(new THREE.PlaneGeometry(2560,2560),new THREE.MeshLambertMaterial({map:gt,color:GPX>1?0xc4c0b8:0xffffff}));gr.rotation.x=-Math.PI/2;gr.receiveShadow=true;gr.position.y=-0.02;scene.add(gr);
}
const waits=[];
const FV={west:[[1,1,1],[1,1,0],[1,0,0],[1,0,1]],east:[[0,1,0],[0,1,1],[0,0,1],[0,0,0]],north:[[1,1,0],[0,1,0],[0,0,0],[1,0,0]],
 south:[[0,1,1],[1,1,1],[1,0,1],[0,0,1]],up:[[1,1,1],[0,1,1],[0,1,0],[1,1,0]],down:[[1,0,0],[0,0,0],[0,0,1],[1,0,1]]};
const actors=DATA.map((a,ai)=>{
 const im=new Image();const tex=new THREE.Texture(im);tex.magFilter=tex.minFilter=THREE.NearestFilter;tex.generateMipmaps=false;
 waits.push(new Promise(ok=>{im.onload=()=>{tex.needsUpdate=true;ok()}}));im.src=a.png;
 const mat=BLACK?new THREE.MeshBasicMaterial({color:ai?0x9a9488:0x0c0c0c,side:THREE.DoubleSide}):new THREE.MeshLambertMaterial({map:tex,side:THREE.DoubleSide,alphaTest:0.1});
 return a.bones.map(b=>{const P=[],N=[],U=[];
  for(const q of b.cubes)for(const f in FV){const uv=q.uv[f];if(!uv)continue;const [u,v,us,vs]=uv;
   const p=FV[f].map(([x,y,z])=>q.c[x*4+y*2+z]);const t=[[u+us,v],[u,v],[u,v+vs],[u+us,v+vs]];
   const mid=[0,1,2].map(i=>q.c.reduce((s,c)=>s+c[i],0)/8),fm=[0,1,2].map(i=>p.reduce((s,c)=>s+c[i],0)/4);
   const e1=[0,1,2].map(i=>p[1][i]-p[0][i]),e2=[0,1,2].map(i=>p[3][i]-p[0][i]);
   let n=[e1[1]*e2[2]-e1[2]*e2[1],e1[2]*e2[0]-e1[0]*e2[2],e1[0]*e2[1]-e1[1]*e2[0]];const l=Math.hypot(...n)||1;
   const s=(n[0]*(fm[0]-mid[0])+n[1]*(fm[1]-mid[1])+n[2]*(fm[2]-mid[2]))<0?-1:1;n=n.map(v=>v*s/l);
   for(const i of (s>0?[0,1,2,0,2,3]:[0,2,1,0,3,2])){P.push(...p[i]);N.push(...n);U.push(t[i][0]/a.tw,1-t[i][1]/a.th);}}
  if(!P.length)return null;
  const g=new THREE.BufferGeometry();g.setAttribute('position',new THREE.Float32BufferAttribute(P,3));g.setAttribute('normal',new THREE.Float32BufferAttribute(N,3));g.setAttribute('uv',new THREE.Float32BufferAttribute(U,2));
  const m=new THREE.Mesh(g,mat);m.matrixAutoUpdate=false;m.frustumCulled=false;m.castShadow=m.receiveShadow=!BLACK;root.add(m);return m;});});
const cam=new THREE.PerspectiveCamera(30,W/H,1,2000);
window.ready=Promise.all(waits).then(()=>1);
window.shot=(mats,cams)=>{mats.forEach((ms,i)=>ms&&ms.forEach((m,j)=>{const o=actors[i][j];if(!o)return;o.visible=!!m;if(m){
  o.matrix.set(m[0],m[3],m[6],m[9],m[1],m[4],m[7],m[10],m[2],m[5],m[8],m[11],0,0,0,1);}}));
 return cams.map(c=>{cam.fov=c.fov;cam.position.set(-c.from[0],c.from[1],c.from[2]);cam.lookAt(-c.to[0],c.to[1],c.to[2]);cam.updateProjectionMatrix();r.render(scene,cam);return r.domElement.toDataURL('image/jpeg',0.93).slice(23);});};
</script>"""


class Stage:
    """The actors before the cameras. middle: what the named cameras look at (stage px). ground: how many stage px a
    pixel of the ground is (insects are filmed enlarged, so theirs is more than 1)."""

    def __init__(self, actors, cams=('side',), size=(640, 420), middle=(0, 0, 0), black=False, near=1.0, ground=1.0):
        self.actors, self.size, self.black, self.ground = actors, size, black, ground
        self.cams = [self._cam(c, middle, near) for c in cams]

    @staticmethod
    def _cam(c, m, near):
        c = dict(CAMS[c]) if isinstance(c, str) else dict(c)
        if not c.pop('fixed', False):
            c['from'] = [c['to'][i] * 0 + (c['from'][i] - c['to'][i]) * near + c['to'][i] + m[i] for i in range(3)]
            c['to'] = [c['to'][i] + m[i] for i in range(3)]
        return {'from': list(c['from']), 'to': list(c['to']), 'fov': c['fov']}

    def __enter__(self):
        self.tmp = tempfile.TemporaryDirectory(ignore_cleanup_errors=True)
        w, h = self.size
        page = Path(self.tmp.name) / 'stage.html'
        html = (PAGE.replace('/*THREE*/', (ROOT / 'tools/vendor/three.min.js').read_text(encoding='utf-8'))
                .replace('/*W*/0', str(w)).replace('/*H*/0', str(h)).replace('/*BLACK*/false', json.dumps(self.black))
                .replace('/*GPX*/1', str(self.ground))
                .replace('/*DATA*/0', json.dumps([a.data() for a in self.actors])))
        page.write_text(html, encoding='utf-8')
        self.b = viewer_shot.Browser(str(Path(self.tmp.name) / 'p'), f'{w},{h}', gpu=True)
        self.b.call('Page.navigate', url=page.as_uri())
        import time
        for _ in range(200):
            if self.b.evaluate("typeof window.shot==='function' && document.readyState==='complete'"):
                break
            time.sleep(0.05)
        self.b.call('Runtime.evaluate', expression='window.ready', awaitPromise=True, returnByValue=True)
        return self

    def __exit__(self, *_):
        self.b.close()
        self.tmp.cleanup()

    def jpegs(self, poses, cams=None, hidden=None):
        """One moment from each camera: poses {actor's label: pose}; an actor left out lies as its model is made."""
        ms = [a.matrices(poses.get(a.label, {}), (hidden or {}).get(a.label)) for a in self.actors]
        got = self.b.evaluate(f'shot({json.dumps(ms, separators=(",", ":"))},{json.dumps(cams or self.cams)})')
        return [base64.b64decode(s) for s in got]

    def pictures(self, poses, cams=None, hidden=None):
        return [Image.open(io.BytesIO(j)).convert('RGB') for j in self.jpegs(poses, cams, hidden)]

    def sheet(self, moments, out, cols=4, titles=None, scale=1.0, hidden=None):
        """A picture sheet: a row of cameras' pictures per moment block; titles: a line under each moment (none: none)."""
        w, h = (round(v * scale) for v in self.size)
        n, k = len(moments), len(self.cams)
        rows = (n + cols - 1) // cols
        im = Image.new('RGB', (w * cols, h * rows * k), (246, 243, 236))
        d, f = ImageDraw.Draw(im), font(max(13, h // 20))
        for i, m in enumerate(moments):
            hid = hidden(i) if callable(hidden) else hidden
            for c, p in enumerate(self.pictures(m, hidden=hid)):
                x, y = w * (i % cols), h * (i // cols * k + c)
                im.paste(p.resize((w, h), Image.LANCZOS) if scale != 1 else p, (x, y))
                if titles and c == 0:
                    t = titles[i]
                    d.rectangle([x + 4, y + 4, x + 12 + d.textlength(t, font=f), y + 8 + h // 18], fill=(28, 26, 24))
                    d.text((x + 8, y + 4), t, font=f, fill=(240, 236, 228))
                d.rectangle([x, y, x + w - 1, y + h - 1], outline=(120, 112, 98))
        Path(out).parent.mkdir(parents=True, exist_ok=True)
        im.save(out)
        return out

    def film(self, pose_at, seconds, out, slow=3.0, fps=60, title='', hidden_at=None, slow_span=None):
        """The mp4: the cameras side by side at the game's speed, then slow times slower (slow_span: only these seconds)."""
        w, h = self.size
        k = len(self.cams)
        out = Path(out)
        out.parent.mkdir(parents=True, exist_ok=True)
        ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', str(fps), '-i', '-',
                               '-c:v', 'libx264', '-crf', '20', '-preset', 'veryfast', '-pix_fmt', 'yuv420p', '-movflags', '+faststart',
                               str(out)], stdin=subprocess.PIPE)
        f = font(18)
        passes = [(1.0, 0.0, seconds)] + ([(slow, *(slow_span or (0.0, seconds)))] if slow and slow != 1 else [])
        for sl, a, b in passes:
            word = title if slow in (None, 1) else title + ('   real speed' if sl == 1 else f'   {sl:g} times slower')
            for i in range(round((b - a) * sl * fps)):
                t = a + i / fps / sl
                im = Image.new('RGB', (w * k, h))
                for c, p in enumerate(self.pictures(pose_at(t), hidden=hidden_at(t) if hidden_at else None)):
                    im.paste(p, (c * w, 0))
                d = ImageDraw.Draw(im)
                d.rectangle([0, h - 28, 22 + d.textlength(word, font=f), h], fill=(28, 26, 24))
                d.text((10, h - 26), word, font=f, fill=(240, 236, 228))
                buf = io.BytesIO()
                im.save(buf, 'JPEG', quality=93)
                ff.stdin.write(buf.getvalue())
        ff.stdin.close()
        if ff.wait():
            raise SystemExit('ffmpeg could not make the video')
        return out


def font(size):
    for name in ('arial.ttf', 'segoeui.ttf'):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            pass
    return ImageFont.load_default()


def clip_pose(clip, t):
    """A clip file's pose at t (GeckoLib's keys, straight between them), the clip held at its end or looped."""
    length = float(clip.get('animation_length', 1.0))
    return lab.Clip('x', clip).pose(t % length if clip.get('loop') is True else min(t, length))
