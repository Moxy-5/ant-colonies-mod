"""The stage of the film "Moving house", opened in a browser with no window (tools/moving_house_page.html, moving_house_stage.js, moving_house_world.js).

    from moving_house_stage_test import Stage
    with Stage(more=['moving_house_story.js']) as s:
        s.eval('STAGE.setWorld(movingHouse())')
        jpg = s.jpeg('STAGE.begin();STAGE.ant({...});STAGE.end();STAGE.light(0);STAGE.look({from:[..],to:[..],fov:40})')     # bytes, 1280 x 720

    python tools/moving_house_stage_test.py OUT [view,view,...] [k,k,...]      still pictures with about 60 ants that stand (all views and 0, .5, 1 when not told)
    python tools/moving_house_stage_test.py OUT time                           how long a frame with 700 ants takes
"""
import base64
import json
import shutil
import subprocess
import sys
import tempfile
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import coat_film as cf  # noqa: E402
import driver_ants as da  # noqa: E402
import driver_ants_curtain_film as cu  # noqa: E402
import viewer_shot  # noqa: E402

TOOLS = Path(__file__).resolve().parent
KINDS = ('small', 'medium', 'soldier', 'queen', 'grub', 'grub_hatchling', 'grub_mature', 'egg', 'pupa_small', 'pupa_medium', 'pupa_soldier')
LONG = {'pupa_small': .11 / 12.54, 'pupa_medium': .17 / 12.05, 'pupa_soldier': .30 / 12.92, 'egg': .42 * cu.UNIT['soldier'], 'grub_hatchling': cu.UNIT['grub']}        # blocks per model unit of what has no size in driver_ants.SIZE
CLIPS = ('walk_slow', 'walk', 'walk_fast', 'idle', 'carry', 'egg_carry', 'guard', 'guard_up', 'guard_hold', 'guard_down', 'guard_ask', 'guard_asked', 'look', 'notice_l', 'notice_r',
         'pick_up', 'lay_down', 'greet_pass', 'flinch_l', 'flinch_r', 'turn_l', 'turn_r')
ROOM = {'small': 420, 'medium': 420, 'soldier': 160, 'queen': 2, 'grub': 80, 'grub_hatchling': 60, 'grub_mature': 60, 'egg': 120, 'pupa_small': 60, 'pupa_medium': 60, 'pupa_soldier': 40}


def model(name):
    b = da.Body(name, size=1.0)
    d = b.data()
    for out, src in zip(d['bones'], b.bones):
        out['pivot'], out['parent'], out['rotation'] = src['pivot'], src.get('parent'), src.get('rotation')
    d['unit'] = cu.UNIT.get(name.replace('callow_', '')) or LONG[name]
    return d


def clips(name, wanted=CLIPS):
    """The game's clips as frames, 60 a second for a walk, 24 for what is slow; loop as the clip has it."""
    f = cu.CLIPS / f'driver_ant_{name}.animation.json'
    if not f.exists():
        return {}
    have, out = json.loads(f.read_text(encoding='utf-8'))['animations'], {}
    for n in wanted:
        if n not in have:
            continue
        c, T = have[n], have[n]['animation_length']
        loop = c.get('loop') is True
        k = max(16, round(T * 60)) if T <= 1 else min(200, round(T * 24))
        fs = []
        for i in range(k):
            p = cf.clip_pose(c, T * i / (k if loop else k - 1))
            fs.append({b: [round(v, 3) for v in (*r, *q)] for b, (r, q, _) in p.items() if any(abs(v) > 5e-4 for v in (*r, *q))})
        out[n] = {'seconds': T, 'loop': loop, 'frames': fs}
    return out


class Stage:
    """The page, open. eval(js): the value of an expression (told with its own words when it fails); jpeg(js): does js, then draws: the picture's bytes."""

    def __init__(self, size=(1280, 720), ss=1.5, more=(), room_for=None, wanted=CLIPS, kinds=KINDS):
        self.size, self.more = size, more
        self.data = {'w': size[0], 'h': size[1], 'ss': ss, 'models': {n: model(n) for n in kinds}, 'poses': {n: clips(n, wanted) for n in kinds}, 'room_for': dict(ROOM, **(room_for or {}))}

    def __enter__(self):
        self.tmp = tempfile.mkdtemp(prefix='moving_house_')
        try:
            return self._open()
        except BaseException:
            self.__exit__()
            raise

    def _open(self):
        def text(n):
            p = Path(n) if Path(n).is_absolute() else TOOLS / n
            return p.read_text(encoding='utf-8') if p.exists() else ''
        parts = {'/*THREE*/': text('vendor/three.min.js'), '/*DATA*/0': json.dumps(self.data, separators=(',', ':')), '/*WORLD*/': text('moving_house_world.js'), '/*MARCH*/': text('march.js'),
                 '/*STAGE*/': text('moving_house_stage.js'), '/*MORE*/': '\n</script><script>\n'.join(text(n) for n in self.more)}
        html = text('moving_house_page.html')
        for tag, t in parts.items():
            a, b = html.split(tag, 1)
            html = a + t + b
        page = Path(self.tmp) / 'stage.html'
        page.write_text(html, encoding='utf-8')
        self.b = viewer_shot.Browser(str(Path(self.tmp) / 'p'), f'{self.size[0]},{self.size[1]}', gpu=True)
        self.b.call('Page.navigate', url=page.as_uri())
        for _ in range(600):
            if self.b.evaluate("!!window.STAGE && document.readyState==='complete'"):
                break
            time.sleep(.05)
        else:
            raise SystemExit('the page did not start: ' + str(self.b.evaluate('window.trouble||""')))
        self.b.call('Runtime.evaluate', expression='window.ready', awaitPromise=True, returnByValue=True)
        trouble = self.b.evaluate('window.trouble||""')
        if trouble:
            raise SystemExit('trouble on the page: ' + trouble)
        return self

    def __exit__(self, *_):
        if hasattr(self, 'b'):
            try:
                self.b.close()
            except subprocess.TimeoutExpired:
                subprocess.run(['taskkill', '/T', '/F', '/PID', str(self.b.proc.pid)], capture_output=True)
        for _ in range(40):
            shutil.rmtree(self.tmp, ignore_errors=True)
            if not Path(self.tmp).exists():
                break
            time.sleep(.25)

    def eval(self, js):
        r = self.b.call('Runtime.evaluate', expression=js, returnByValue=True, awaitPromise=True)
        if 'exceptionDetails' in r:
            e = r['exceptionDetails']
            raise RuntimeError(e.get('exception', {}).get('description') or e.get('text'))
        return r.get('result', {}).get('value')

    def jpeg(self, js='', q=.94):
        return base64.b64decode(self.eval(f'(()=>{{{js};return STAGE.jpeg({q});}})()'))


VIEWS = {'top_old': ([3.4, 3.2, .9], [3.4, 0, .15], 55), 'new_front': ([11.2, .9, .6], [14.2, .6, 0], 60),'wide': ([6.6, 6.2, 11.5], [7.2, -1.0, -1.2], 48), 'above': ([7, 11, 6.5], [7, -.8, 0], 50), 'old_hole': ([3.1, .62, 1.7], [.7, .30, -.1], 46), 'old_low': ([2.4, .16, .55], [.4, .28, 0], 50), 'step': ([7.1, -.35, 1.9], [5.45, -.52, 0], 44),
         'bridge': ([9.3, -.30, 2.1], [8.1, -1.05, 0], 42), 'new_tree': ([10.6, .45, 3.4], [13.6, .1, 0], 46), 'new_hole': ([12.0, -.62, 1.2], [13.4, -.72, 0], 46), 'east': ([1.5, 1.6, .5], [8, -.6, 0], 50), 'west': ([12.0, 1.0, .9], [5, -.6, 0], 50),
         'close': ([3.35, .32, 1.05], [2.95, .03, .35], 34), 'macro': ([10.1, -.86, .22], [10.35, -.95, -.22], 34)}
# ants that only stand, for the pictures: on the way and beside it, each foot on the ground under it
CROWD = """
window.crowd=(M,n,seed)=>{const R=(s=>()=>{s=(s*16807)%2147483647;return s/2147483647})(seed),w=M.world,T=M.trail,out=[];const L=[0];for(let i=1;i<T.length;i++)L.push(L[i-1]+Math.hypot(T[i][0]-T[i-1][0],T[i][1]-T[i-1][1]));
 const near=(x,y,z)=>{let b=w.height(x,z,y+.12);return b>-9?b:y;};let tries=0;
 while(out.length<n&&tries++<n*60){const s=R()*L[L.length-1],i=Math.max(1,L.findIndex(v=>v>=s)),k=(s-L[i-1])/(L[i]-L[i-1]),e=T[i-1],f=T[i],dx=f[0]-e[0],dz=f[1]-e[1],l=Math.hypot(dx,dz),q=R(),kind=q<.5?'medium':q<.85?'small':'soldier',on=T[i][0]>7&&T[i][0]<9.3,half=on?.12:.4,d=(R()*2-1)*half;
  const x=e[0]+dx*k-dz/l*d,z=e[1]+dz*k+dx/l*d,yaw=Math.atan2(-dx,-dz)+(R()-.5)*.3,y=w.height(x,z,x<5.5?.05:-.95);if(out.some(o=>Math.hypot(o.pos[0]-x,o.pos[2]-z)<(o.kind==='soldier'||kind==='soldier'?.24:.15)))continue;
  const u=STAGE.unitOf(kind),c=Math.cos(yaw),t=Math.sin(yaw);let ok=true;const feet=STAGE.footOf(kind).map(p=>{const a=x+(p[0]*c+p[2]*t)*u,b=z+(-p[0]*t+p[2]*c)*u,h=near(a,y,b);if(Math.abs(h-y)>.02)ok=false;return [a,h,b];});if(!ok)continue;
  out.push({kind,pos:[x,y,z],quat:[0,Math.sin(yaw/2),0,Math.cos(yaw/2)],feet,clip:'walk',t:R()*2});}return out;};
"""


def pictures(out, views=None, ks=(0, .5, 1), n=60):
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    with Stage() as s:
        s.eval(CROWD)
        print('world ms', s.eval('(()=>{const t=performance.now();window.M=movingHouse();STAGE.setWorld(M);return Math.round(performance.now()-t)})()'))
        print('largest miss', s.eval(f'(()=>{{window.A=crowd(M,{n},5);STAGE.begin();A.forEach(STAGE.ant);STAGE.end();return [A.length,Math.max(...STAGE.miss)]}})()'))
        for v in views or VIEWS:
            f, t, a = VIEWS[v]
            for k in ks:
                (out / f'{v}_{k:g}.jpg').write_bytes(s.jpeg(f"STAGE.begin();A.forEach(STAGE.ant);STAGE.prop('pod',[10.75,-.9,-.3],[0,.3,0,.954]);STAGE.end();STAGE.light({k});STAGE.look({json.dumps({'from': f, 'to': t, 'fov': a})})"))


def speed(n=700):
    with Stage() as s:
        s.eval(CROWD + 'window.M=movingHouse();STAGE.setWorld(M);window.A=crowd(M,60,5);window.B=[];for(let i=0;i<%d;i++){const a=A[i%%A.length],d=(i/A.length|0)*.03;B.push({...a,pos:[a.pos[0],a.pos[1],a.pos[2]+d],feet:a.feet.map(f=>[f[0],f[1],f[2]+d])});}' % n)
        for v in ('wide', 'step', 'close'):
            f, t, a = VIEWS[v]
            js = f"STAGE.begin();B.forEach(STAGE.ant);STAGE.end();STAGE.light(0);STAGE.look({json.dumps({'from': f, 'to': t, 'fov': a})})"
            s.jpeg(js)
            t0 = time.time()
            for _ in range(10):
                s.jpeg(js)
            print(v, n, 'ants:', round((time.time() - t0) * 100), 'ms a frame with the jpeg; the poses alone', s.eval('(()=>{const t=performance.now();for(let i=0;i<10;i++){STAGE.begin();B.forEach(STAGE.ant);STAGE.end();}return Math.round(performance.now()-t)/10})()'))


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[2] == 'time':
        speed()
    elif len(sys.argv) > 1:
        pictures(sys.argv[1], sys.argv[2].split(',') if len(sys.argv) > 2 and sys.argv[2] != 'all' else None, [float(k) for k in sys.argv[3].split(',')] if len(sys.argv) > 3 else (0, .5, 1))
    else:
        raise SystemExit(__doc__)
